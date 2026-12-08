/** Operator-only capability gate. Firebase user/anon tokens cannot configure or probe models. */
import * as fs from "../_shared/firestore.ts";
import { type AssistantDb } from "../_shared/assistant-budget.ts";
import {
  assistantEnvironment,
  effectiveConfig,
} from "../_shared/assistant-config.ts";
import {
  AssistantError,
  type Doc,
  validateParsed,
} from "../_shared/assistant-models.ts";
import {
  knowledgeIdentity,
  retrieveAppKnowledge,
  validateGrounding,
} from "../_shared/assistant-knowledge.ts";
import { handleAssistant } from "./assistant-handler.ts";
import { AssistantProvider, buildPayload } from "./assistant-provider.ts";
export interface AdminDeps {
  db: AssistantDb;
  operatorKey: string;
  env: Record<string, string | undefined>;
  now(): Date;
  flow?(): Promise<Doc>;
  probe(
    model: string,
  ): Promise<{ modelVersion: string; counted: number; used: number }>;
}
const caps = {
  input: 4096,
  output: 384,
  userTurns: 20,
  userTokens: 20000,
  globalTurns: 200,
  globalTokens: 200000,
};
async function sameSecret(a: string, b: string) {
  const hash = (s: string) =>
    crypto.subtle.digest("SHA-256", new TextEncoder().encode(s));
  const [x, y] = await Promise.all([hash(a), hash(b)]);
  let difference = 0;
  const u = new Uint8Array(x), v = new Uint8Array(y);
  for (let i = 0; i < u.length; i++) difference |= u[i] ^ v[i];
  return difference === 0 && a.length > 0 && b.length > 0;
}
async function probe(model: string) {
  // Only the explicitly selected small model is permitted; minimal thinking shares the verified output cap.
  if (model !== "gemini-3.5-flash-lite") {
    throw new AssistantError("MODEL_UNAVAILABLE", 503);
  }
  const cfg = {
    enabled: true,
    model,
    modelVersion: "",
    version: "probe",
    ...caps,
  };
  const provider = new AssistantProvider(
    cfg,
    Deno.env.get("GEMINI_API_KEY") ?? "",
  );
  const knowledge = retrieveAppKnowledge(
    "Không tìm thấy mã check-in trong app thì làm thế nào?",
  );
  const payload = buildPayload(
    `app_question=${knowledge.safeQuestion}`,
    {},
    cfg,
    [],
    [],
    [],
    new Date(),
    knowledge.chunks,
  );
  const counted = await provider.count(payload);
  const generated = await provider.generate(payload, counted);
  const parsed = validateGrounding(
    validateParsed(generated.output, []),
    knowledge.chunks,
  );
  if (parsed.intent !== "GUIDE" || !parsed.answerText) {
    throw new AssistantError("INVALID_MODEL_RESULT", 502);
  }
  if (generated.finishReason !== "STOP" || !generated.modelVersion) {
    throw new AssistantError("INVALID_MODEL_RESULT", 502);
  }
  return {
    modelVersion: generated.modelVersion,
    counted,
    used: generated.usage,
  };
}
/** Fixed public question through the real ledger/provider. No Firebase user impersonation or business reads. */
async function checkFlow(): Promise<Doc> {
  let diagnostic: Doc | null = null;
  async function trace<T>(stage: string, work: () => Promise<T>): Promise<T> {
    try {
      return await work();
    } catch (error) {
      diagnostic = {
        stage,
        code:
          error instanceof AssistantError || error instanceof fs.FirestoreError
            ? error.code
            : "UNEXPECTED",
        ...(error instanceof fs.FirestoreError ? { status: error.status } : {}),
      };
      throw error;
    }
  }
  const response = await handleAssistant(
    new Request("https://local/probe", { method: "POST" }),
    {
      action: "ASSISTANT_PARSE",
      requestId: crypto.randomUUID(),
      conversationId: crypto.randomUUID(),
      contextRevision: 1,
      text: "Nếu bản đồ không tải thì tôi nên làm gì?",
      context: {},
      recentTaskMessages: [],
      knowledgeVersion: "assistant-guide-1",
    },
    {
      db: {
        get: (path) => trace("READ", () => fs.get(path)),
        query: (...args) => trace("CACHE_QUERY", () => fs.query(...args)),
        runTransaction: (work) =>
          trace("TRANSACTION", () => fs.runTransaction(work)),
      },
      env: assistantEnvironment(),
      secret: Deno.env.get("AI_CHAT_DIGEST_SECRET") ?? "",
      now: () => new Date(),
      authenticate: async () => ({
        uid: "_dubai_capability_probe_",
        authScope: "SYSTEM_PUBLIC_PROBE",
      }),
      provider: (cfg) => {
        const p = new AssistantProvider(
          cfg,
          Deno.env.get("GEMINI_API_KEY") ?? "",
        );
        return {
          count: (payload) => trace("COUNT", () => p.count(payload)),
          generate: (payload, count) =>
            trace("GENERATE", () => p.generate(payload, count)),
        };
      },
    },
  );
  const body = await response.json();
  return {
    status: response.status,
    outcome: body.error?.code ?? body.status,
    diagnostic,
    ...(typeof body.answerText === "string"
      ? { answerText: body.answerText, evidenceIds: body.evidenceIds }
      : {}),
  };
}
export async function handleAssistantAdmin(
  req: Request,
  input: unknown,
  dependencies?: AdminDeps,
): Promise<Response> {
  const deps = dependencies ??
    {
      db: fs,
      operatorKey: Deno.env.get("AI_CHAT_OPERATOR_TOKEN") ?? "",
      env: assistantEnvironment(),
      now: () => new Date(),
      probe,
      flow: checkFlow,
    };
  const reply = (body: Doc, status = 200) =>
    new Response(JSON.stringify(body), {
      status,
      headers: {
        "Content-Type": "application/json",
        "Cache-Control": "no-store",
      },
    });
  if (
    !await sameSecret(
      req.headers.get("authorization")?.replace(/^Bearer /, "") ?? "",
      deps.operatorKey,
    )
  ) return reply({ error: { code: "UNAUTHENTICATED" } }, 401);
  if (
    req.method !== "POST" || !input || typeof input !== "object" ||
    Array.isArray(input)
  ) return reply({ error: { code: "INVALID_INPUT" } }, 400);
  const body = input as Doc;
  if (
    Object.keys(body).some((k) => !["action", "mode"].includes(k)) ||
    body.action !== "ASSISTANT_ADMIN" ||
    !["STATUS", "CHECK_ENABLE", "DISABLE", "CHECK_FLOW"].includes(
      String(body.mode),
    )
  ) return reply({ error: { code: "INVALID_INPUT" } }, 400);
  const path = "assistantRuntime/config";
  const checkId = crypto.randomUUID();
  try {
    if (body.mode === "CHECK_FLOW") {
      const health = "assistantRuntime/diagnostics";
      await deps.db.runTransaction(async (tx) => {
        const old = await tx.get(health);
        if (
          old?.lastCheckedAt &&
          deps.now().getTime() - Number(old.lastCheckedAt) < 60000
        ) throw new AssistantError("RATE_LIMITED", 429);
        const data = { lastCheckedAt: deps.now().getTime() };
        tx.write(
          old ? fs.updateWrite(health, data) : fs.createWrite(health, data),
        );
      });
      if (!deps.flow) throw new AssistantError("MODEL_UNAVAILABLE", 503);
      return reply({ flow: await deps.flow() });
    }
    if (body.mode === "STATUS") {
      const runtime = await deps.db.get(path);
      const cfg = await effectiveConfig(deps.env, runtime);
      return reply({
        enabled: cfg.enabled,
        model: cfg.model,
        modelVersion: cfg.modelVersion,
        caps,
        knowledgeIdentity: await knowledgeIdentity,
        capability: runtime?.capability ?? null,
      });
    }
    if (body.mode === "DISABLE") {
      await deps.db.runTransaction(async (tx) => {
        const old = await tx.get(path);
        tx.write(
          old
            ? fs.updateWrite(path, {
              enabled: false,
              checking: false,
              checkId: null,
            })
            : fs.createWrite(path, { enabled: false }),
        );
      });
      return reply({ enabled: false });
    }
    if (
      deps.env.AI_CHAT_ENABLED !== "true" ||
      deps.env.AI_CHAT_MODEL !== "gemini-3.5-flash-lite"
    ) throw new AssistantError("MODEL_UNAVAILABLE", 503);
    await deps.db.runTransaction(async (tx) => {
      const old = await tx.get(path);
      if (
        old?.lastProbeAt &&
        deps.now().getTime() - Number(old.lastProbeAt) < 60000
      ) throw new AssistantError("RATE_LIMITED", 429);
      const values = {
        enabled: false,
        checking: true,
        checkId,
        lastProbeAt: deps.now().getTime(),
      };
      tx.write(
        old ? fs.updateWrite(path, values) : fs.createWrite(path, values),
      );
    });
    const result = await deps.probe(deps.env.AI_CHAT_MODEL);
    if (
      !result.modelVersion || !Number.isSafeInteger(result.counted) ||
      result.counted < 1 || result.counted > caps.input ||
      !Number.isSafeInteger(result.used) || result.used < result.counted ||
      result.used > result.counted + caps.output
    ) throw new AssistantError("MODEL_CAPABILITY_CHANGED", 503);
    await deps.db.runTransaction(async (tx) => {
      const old = await tx.get(path);
      if (old?.checkId !== checkId || !old.checking) {
        throw new AssistantError("REQUEST_CONFLICT", 409);
      }
      tx.write(
        fs.updateWrite(path, {
          enabled: true,
          checking: false,
          approvedModelId: deps.env.AI_CHAT_MODEL,
          caps,
          configVersion: `rag-${await knowledgeIdentity}`,
          capability: {
            verified: true,
            countTokens: true,
            structured: true,
            combinedOutputCap: true,
            modelVersion: result.modelVersion,
            verifiedAt: deps.now().toISOString(),
          },
        }),
      );
    });
    return reply({
      enabled: true,
      model: deps.env.AI_CHAT_MODEL,
      ...result,
      caps,
      knowledgeIdentity: await knowledgeIdentity,
    });
  } catch (error) {
    // A concurrent DISABLE/new probe wins. Never overwrite it from a late completion.
    await deps.db.runTransaction(async (tx) => {
      const old = await tx.get(path);
      if (old?.checkId === checkId) {
        tx.write(fs.updateWrite(path, { enabled: false, checking: false }));
      }
    }).catch(() => undefined);
    const code = error instanceof AssistantError
      ? error.code
      : "MODEL_UNAVAILABLE";
    return reply(
      { error: { code } },
      code === "RATE_LIMITED" ? 429 : code === "REQUEST_CONFLICT" ? 409 : 503,
    );
  }
}
