import * as fs from "./firestore.ts";
import { effectiveConfig, vietnamDay } from "./assistant-config.ts";
import {
  AssistantError,
  type AssistantRequest,
  type Config,
  type Doc,
  type Parsed,
} from "./assistant-models.ts";
export type AssistantDb = Pick<typeof fs, "get" | "query" | "runTransaction">;
const terminal = new Set([
  "FIXED_DONE",
  "SETTLED",
  "UNKNOWN_CHARGED",
  "REJECTED_PRE_DISPATCH",
]);
const preDispatch = new Set(["RESERVED", "COUNTING", "COUNTED"]);
function number(doc: Doc, key: string): number {
  const n = doc[key] ?? 0;
  if (typeof n !== "number" || !Number.isSafeInteger(n) || n < 0) {
    throw new AssistantError("SERVICE_UNAVAILABLE", 503);
  }
  return n;
}
function write(
  tx: fs.FirestoreTransaction,
  path: string,
  old: Doc | null,
  fields: Doc,
) {
  const clean = JSON.parse(JSON.stringify({ ...old, ...fields }));
  // JSON turns Dates into strings, but the retention sweep and the Firestore TTL need a timestamp.
  // Parsing the string also repairs rows written before this fix.
  const expiresAt = new Date(clean.expiresAt);
  if (!Number.isNaN(expiresAt.getTime())) clean.expiresAt = expiresAt;
  tx.write(old ? fs.updateWrite(path, clean) : fs.createWrite(path, clean));
}
function paths(uid: string, id: string, day: string) {
  return {
    req: `users/${uid}/assistantRequests/${id}`,
    user: `users/${uid}/assistantUsage/${day}`,
    global: `assistantBudgets/${day}`,
    control: `users/${uid}/assistantControl/current`,
  };
}
/** States that hold shared budget, or (RECEIVED) can still start holding it. */
export const openStates = [
  "RECEIVED",
  "RESERVED",
  "COUNTING",
  "COUNTED",
  "DISPATCHED",
];
/**
 * Account deletion: deletes one request and settles its share of the global budget in the same
 * transaction, so a retry can never refund twice. A dispatched generation keeps its turn and is
 * charged its full reservation, as in `finish` with unknown usage. The user's own usage and control
 * documents are left alone because the caller deletes them next.
 */
export async function discardRequest(
  db: Pick<AssistantDb, "runTransaction">,
  uid: string,
  id: string,
): Promise<void> {
  await db.runTransaction(async (tx) => {
    const path = `users/${uid}/assistantRequests/${id}`;
    const req = await tx.get(path);
    if (!req) return;
    const dispatched = req.state === "DISPATCHED";
    if (dispatched || preDispatch.has(String(req.state))) {
      const target = paths(uid, id, String(req.dateKey)).global;
      const global = await tx.get(target);
      const reserved = number(req, "reservedTokens");
      if (global) {
        write(tx, target, global, {
          reservedTokens: number(global, "reservedTokens") - reserved,
          reservedTurns: number(global, "reservedTurns") - (dispatched ? 0 : 1),
          settledTokens: number(global, "settledTokens") +
            (dispatched ? reserved : 0),
        });
      }
    }
    tx.write(fs.deleteWrite(path, false));
  });
}
function usageOf(user: Doc, now: Date) {
  return {
    turnsUsed: number(user, "usedTurns"),
    reservedTurns: number(user, "reservedTurns"),
    turnLimit: 20,
    tokensUsed: number(user, "settledTokens"),
    reservedTokens: number(user, "reservedTokens"),
    tokenLimit: 20000,
    resetAt: new Date(
      Date.parse(
        `${
          new Date(now.getTime() + 7 * 3600000).toISOString().slice(0, 10)
        }T00:00:00+07:00`,
      ) + 86400000,
    ).toISOString(),
  };
}
function body(req: Doc, parsed: Parsed, now: Date, usage: Doc): Doc {
  return {
    requestId: req.requestId,
    conversationId: req.conversationId,
    contextRevision: req.contextRevision,
    status: parsed.answerText
      ? "GROUNDED"
      : parsed.intent === "OFF_TOPIC"
      ? "OFF_TOPIC"
      : parsed.intent === "UNCLEAR"
      ? "UNCLEAR"
      : parsed.intent === "GUIDE"
      ? "FIXED"
      : "PARSED",
    ...parsed,
    templateId: parsed.guideTopic ??
      (parsed.intent === "OFF_TOPIC"
        ? "OFF_TOPIC"
        : parsed.intent === "UNCLEAR"
        ? "ASK_TASK"
        : "CHECK_TASK"),
    serverNow: now.toISOString(),
    configVersion: req.configVersion ?? "fixed",
    usage,
  };
}
function scopeControl(old: Doc, parsed: Parsed, now: number): Doc {
  if (parsed.intent === "OFF_TOPIC") {
    const start = number(old, "streakStartedAt");
    const streak = start > 0 && now - start < 300000
      ? number(old, "streak") + 1
      : 1;
    return {
      ...old,
      streak,
      streakStartedAt: streak === 1 ? now : start,
      lockedUntil: streak >= 3 ? now + 300000 : 0,
    };
  }
  if (parsed.intent !== "UNCLEAR") {
    return { ...old, streak: 0, streakStartedAt: 0 };
  }
  return old;
}
export class AssistantLedger {
  constructor(
    readonly db: AssistantDb,
    readonly env: Record<string, string | undefined>,
    readonly now: () => Date,
  ) {}
  async receive(
    uid: string,
    r: AssistantRequest,
    payloadDigest: string,
  ): Promise<{ fresh: boolean; request: Doc }> {
    const now = this.now();
    const day = vietnamDay(now);
    const p = paths(uid, r.requestId, day);
    return await this.db.runTransaction(async (tx) => {
      const old = await tx.get(p.req);
      if (old) {
        if (old.payloadDigest !== payloadDigest) {
          throw new AssistantError("REQUEST_CONFLICT", 409);
        }
        return { fresh: false, request: old };
      }
      const [control, user] = await Promise.all([
        tx.get(p.control),
        tx.get(p.user),
      ]);
      const c = control ?? {};
      const u = user ?? {};
      const minute = Math.floor(now.getTime() / 60000);
      if (number(c, "lockedUntil") > now.getTime()) {
        throw new AssistantError("OFF_TOPIC_LOCKED", 429);
      }
      const messages = c.minute === minute ? number(c, "messagesInWindow") : 0;
      if (messages >= 10) throw new AssistantError("RATE_LIMITED", 429);
      if (number(u, "requests") >= 100) {
        throw new AssistantError("REQUEST_LEDGER_LIMIT", 429);
      }
      const request = {
        requestId: r.requestId,
        conversationId: r.conversationId,
        contextRevision: r.contextRevision,
        payloadDigest,
        dateKey: day,
        state: "RECEIVED",
        fence: 1,
        deadline: now.getTime() + 13000,
        createdAt: now.getTime(),
        expiresAt: new Date(now.getTime() + 7 * 86400000),
      };
      write(tx, p.control, control, { minute, messagesInWindow: messages + 1 });
      write(tx, p.user, user, { requests: number(u, "requests") + 1 });
      write(tx, p.req, null, request);
      return { fresh: true, request };
    });
  }
  async reserve(uid: string, id: string): Promise<Doc> {
    const now = this.now();
    const rp = `users/${uid}/assistantRequests/${id}`;
    return await this.db.runTransaction(async (tx) => {
      const req = await tx.get(rp);
      if (!req || req.state !== "RECEIVED") {
        throw new AssistantError("REQUEST_CONFLICT", 409);
      }
      const p = paths(uid, id, String(req.dateKey));
      const [user, global, control, configDoc] = await Promise.all([
        tx.get(p.user),
        tx.get(p.global),
        tx.get(p.control),
        tx.get("assistantRuntime/config"),
      ]);
      const cfg = await effectiveConfig(this.env, configDoc);
      if (!cfg.enabled) throw new AssistantError("MODEL_UNAVAILABLE", 503);
      const u = user ?? {}, g = global ?? {}, c = control ?? {};
      const tokens = cfg.input + cfg.output;
      if (
        number(u, "usedTurns") + number(u, "reservedTurns") >= cfg.userTurns
      ) throw new AssistantError("DAILY_TURN_LIMIT", 429);
      if (
        number(u, "settledTokens") + number(u, "reservedTokens") + tokens >
          cfg.userTokens
      ) throw new AssistantError("TOKEN_BUDGET_LIMIT", 429);
      if (
        number(g, "usedTurns") + number(g, "reservedTurns") >=
          cfg.globalTurns ||
        number(g, "settledTokens") + number(g, "reservedTokens") + tokens >
          cfg.globalTokens
      ) throw new AssistantError("SERVICE_BUDGET_LIMIT", 503);
      const minute = Math.floor(now.getTime() / 60000);
      const generations = c.generationMinute === minute
        ? number(c, "generationsInWindow")
        : 0;
      if (generations >= 5) throw new AssistantError("RATE_LIMITED", 429);
      if (Number(req.deadline) <= now.getTime()) {
        throw new AssistantError("MODEL_TIMEOUT", 504);
      }
      const next = {
        ...req,
        state: "RESERVED",
        reservedTokens: tokens,
        configVersion: cfg.version,
        config: cfg,
        generationMinute: minute,
      };
      write(tx, p.req, req, next);
      write(tx, p.user, user, {
        reservedTurns: number(u, "reservedTurns") + 1,
        reservedTokens: number(u, "reservedTokens") + tokens,
      });
      write(tx, p.global, global, {
        reservedTurns: number(g, "reservedTurns") + 1,
        reservedTokens: number(g, "reservedTokens") + tokens,
      });
      write(tx, p.control, control, {
        generationMinute: minute,
        generationsInWindow: generations + 1,
      });
      return next;
    });
  }
  async markCounting(uid: string, id: string, fence: number): Promise<void> {
    await this.db.runTransaction(async (tx) => {
      const path = `users/${uid}/assistantRequests/${id}`;
      const req = await tx.get(path);
      const config = await effectiveConfig(
        this.env,
        await tx.get("assistantRuntime/config"),
      );
      if (
        !req || req.state !== "RESERVED" || req.fence !== fence ||
        Number(req.deadline) <= this.now().getTime()
      ) throw new AssistantError("REQUEST_CONFLICT", 409);
      if (!config.enabled || config.version !== req.configVersion) {
        throw new AssistantError("MODEL_UNAVAILABLE", 503);
      }
      write(tx, path, req, { state: "COUNTING" });
    });
  }
  async counted(
    uid: string,
    id: string,
    input: number,
    fence: number,
  ): Promise<void> {
    await this.db.runTransaction(async (tx) => {
      const req = await tx.get(`users/${uid}/assistantRequests/${id}`);
      if (
        !req || req.state !== "COUNTING" || req.fence !== fence ||
        Number(req.deadline) <= this.now().getTime()
      ) throw new AssistantError("REQUEST_CONFLICT", 409);
      const p = paths(uid, id, String(req.dateKey));
      const [user, global, configDoc] = await Promise.all([
        tx.get(p.user),
        tx.get(p.global),
        tx.get("assistantRuntime/config"),
      ]);
      const cfg = await effectiveConfig(this.env, configDoc);
      if (!cfg.enabled || cfg.version !== req.configVersion) {
        throw new AssistantError("MODEL_UNAVAILABLE", 503);
      }
      if (!Number.isSafeInteger(input) || input < 1 || input > cfg.input) {
        throw new AssistantError("INVALID_MODEL_RESULT", 502);
      }
      const newReserve = input + cfg.output;
      const delta = Number(req.reservedTokens) - newReserve;
      write(tx, p.req, req, {
        state: "COUNTED",
        inputTokens: input,
        reservedTokens: newReserve,
      });
      write(tx, p.user, user, {
        reservedTokens: number(user ?? {}, "reservedTokens") - delta,
      });
      write(tx, p.global, global, {
        reservedTokens: number(global ?? {}, "reservedTokens") - delta,
      });
    });
  }
  async dispatch(uid: string, id: string, fence: number): Promise<Config> {
    return await this.db.runTransaction(async (tx) => {
      const req = await tx.get(`users/${uid}/assistantRequests/${id}`);
      if (
        !req || req.state !== "COUNTED" || req.fence !== fence ||
        Number(req.deadline) <= this.now().getTime()
      ) throw new AssistantError("REQUEST_CONFLICT", 409);
      const p = paths(uid, id, String(req.dateKey));
      const [user, global, configDoc] = await Promise.all([
        tx.get(p.user),
        tx.get(p.global),
        tx.get("assistantRuntime/config"),
      ]);
      const cfg = await effectiveConfig(this.env, configDoc);
      if (!cfg.enabled || cfg.version !== req.configVersion) {
        throw new AssistantError("MODEL_UNAVAILABLE", 503);
      }
      write(tx, p.req, req, {
        state: "DISPATCHED",
        dispatchAt: this.now().getTime(),
      });
      for (const [path, old] of [[p.user, user], [p.global, global]] as const) {
        write(tx, path, old, {
          reservedTurns: number(old ?? {}, "reservedTurns") - 1,
          usedTurns: number(old ?? {}, "usedTurns") + 1,
        });
      }
      return cfg;
    });
  }
  async finishFixed(
    uid: string,
    id: string,
    parsed: Parsed,
    semanticCacheKey?: string,
  ): Promise<Doc> {
    return await this.finish(uid, id, parsed, 0, undefined, semanticCacheKey);
  }
  async settle(
    uid: string,
    id: string,
    parsed: Parsed,
    used: number | null,
    semanticCacheKey?: string,
  ): Promise<Doc> {
    return await this.finish(
      uid,
      id,
      parsed,
      used,
      undefined,
      semanticCacheKey,
    );
  }
  async fail(
    uid: string,
    id: string,
    code: string,
    used: number | null = null,
  ): Promise<Doc> {
    return await this.finish(uid, id, null, used, code);
  }
  private async finish(
    uid: string,
    id: string,
    parsed: Parsed | null,
    used: number | null,
    error?: string,
    semanticCacheKey?: string,
  ): Promise<Doc> {
    const now = this.now();
    return await this.db.runTransaction(async (tx) => {
      const req = await tx.get(`users/${uid}/assistantRequests/${id}`);
      if (!req) throw new AssistantError("REQUEST_CONFLICT", 409);
      if (terminal.has(String(req.state))) return req.response as Doc;
      const p = paths(uid, id, String(req.dateKey));
      const [user, global, control] = await Promise.all([
        tx.get(p.user),
        tx.get(p.global),
        tx.get(p.control),
      ]);
      let u = user ?? {}, g = global ?? {};
      let c = control ?? {};
      const reserved = number(req, "reservedTokens");
      const dispatched = req.state === "DISPATCHED";
      const hadReservation = ["RESERVED", "COUNTING", "COUNTED"].includes(
        String(req.state),
      );
      const known = used !== null && Number.isSafeInteger(used) && used >= 0 &&
        used <= reserved;
      const charge = dispatched ? (known ? used! : reserved) : 0;
      if (hadReservation || dispatched) {
        const next = (old: Doc): Doc => ({
          ...old,
          reservedTokens: number(old, "reservedTokens") - reserved,
          reservedTurns: number(old, "reservedTurns") -
            (hadReservation ? 1 : 0),
          settledTokens: number(old, "settledTokens") + charge,
        });
        u = next(u);
        g = next(g);
        if (hadReservation && c.generationMinute === req.generationMinute) {
          c = {
            ...c,
            generationsInWindow: Math.max(
              0,
              number(c, "generationsInWindow") - 1,
            ),
          };
        }
      }
      if (parsed) c = scopeControl(c, parsed, now.getTime());
      const response = error
        ? {
          requestId: id,
          conversationId: req.conversationId,
          contextRevision: req.contextRevision,
          error: {
            code: error,
            message:
              "Trợ lý chưa thể xử lý. Bạn vẫn có thể dùng các chức năng trong app.",
          },
        }
        : body(req, parsed!, now, {
          ...usageOf(u, now),
          lockedUntil: Number(c.lockedUntil ?? 0) || null,
        });
      const cacheableSuccess = !!parsed &&
        !["OFF_TOPIC", "UNCLEAR"].includes(parsed.intent);
      write(tx, p.req, req, {
        state: dispatched
          ? (known ? "SETTLED" : "UNKNOWN_CHARGED")
          : hadReservation
          ? "REJECTED_PRE_DISPATCH"
          : "FIXED_DONE",
        response,
        reservedTokens: 0,
        fence: number(req, "fence") + 1,
        scopeOutcomeApplied: !!parsed,
        cacheableSuccess,
        ...(cacheableSuccess && semanticCacheKey
          ? { semanticCacheKey, cachedIntent: parsed }
          : {}),
      });
      write(tx, p.user, user, u);
      if (hadReservation || dispatched) write(tx, p.global, global, g);
      write(tx, p.control, control, c);
      return response;
    });
  }
  async reclaim(uid: string, id: string): Promise<void> {
    const path = `users/${uid}/assistantRequests/${id}`;
    const row = await this.db.get(path);
    if (
      !row || Number(row.deadline) > this.now().getTime() ||
      !["RECEIVED", "RESERVED", "COUNTING", "COUNTED"].includes(
        String(row.state),
      )
    ) return;
    // finish rechecks state inside a transaction; it never refunds a dispatched generation.
    await this.db.runTransaction(async (tx) => {
      const req = await tx.get(path);
      if (
        !req || Number(req.deadline) > this.now().getTime() ||
        !["RECEIVED", "RESERVED", "COUNTING", "COUNTED"].includes(
          String(req.state),
        )
      ) return;
      const p = paths(uid, id, String(req.dateKey));
      const [user, global, control] = await Promise.all([
        tx.get(p.user),
        tx.get(p.global),
        tx.get(p.control),
      ]);
      const reserved = number(req, "reservedTokens");
      const had = req.state !== "RECEIVED";
      if (had) {
        for (
          const [target, old] of [[p.user, user], [p.global, global]] as const
        ) {
          write(tx, target, old, {
            reservedTokens: number(old ?? {}, "reservedTokens") - reserved,
            reservedTurns: number(old ?? {}, "reservedTurns") - 1,
          });
        }
      }
      if (had && control?.generationMinute === req.generationMinute) {
        write(tx, p.control, control, {
          generationsInWindow: Math.max(
            0,
            number(control ?? {}, "generationsInWindow") - 1,
          ),
        });
      }
      write(tx, path, req, {
        state: "REJECTED_PRE_DISPATCH",
        fence: number(req, "fence") + 1,
        reservedTokens: 0,
        response: {
          requestId: id,
          conversationId: req.conversationId,
          contextRevision: req.contextRevision,
          error: {
            code: "MODEL_TIMEOUT",
            message: "Yêu cầu đã hết thời gian. Vui lòng thử lại.",
          },
        },
      });
    });
  }
  async usage(uid: string): Promise<Doc> {
    const now = this.now();
    const day = vietnamDay(now);
    const [user, control, configDoc] = await Promise.all([
      this.db.get(`users/${uid}/assistantUsage/${day}`),
      this.db.get(`users/${uid}/assistantControl/current`),
      this.db.get("assistantRuntime/config"),
    ]);
    const cfg = await effectiveConfig(this.env, configDoc);
    return {
      ...usageOf(user ?? {}, now),
      turnLimit: cfg.userTurns,
      tokenLimit: cfg.userTokens,
      lockedUntil: Number(control?.lockedUntil ?? 0) || null,
      serviceAvailable: cfg.enabled,
    };
  }
}
