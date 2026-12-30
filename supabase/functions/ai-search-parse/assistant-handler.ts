import { assistantMaintenance } from "../_shared/assistant-observability.ts";
import { directTask, numberedDistrict } from "./assistant-direct.ts";
import {
  chooseSlot,
  type Keys,
  markExhausted,
  type Slot,
} from "./assistant-quota.ts";
import { ProviderFailure } from "./assistant-failure.ts";
import { HttpError, requireUser } from "../_shared/auth.ts";
import * as fs from "../_shared/firestore.ts";
import {
  type AssistantDb,
  AssistantLedger,
} from "../_shared/assistant-budget.ts";
import {
  assistantEnvironment,
  assistantGeminiKey,
  effectiveConfig,
  vietnamDateIso,
} from "../_shared/assistant-config.ts";
import {
  lookupIntent,
  requestIdentity,
  semanticKey,
} from "../_shared/assistant-cache.ts";
import {
  analyzeVietnameseTimeWindow,
  appPart,
  canonicalize,
  defaultRecommendation,
  explicitToday,
  explicitTomorrow,
  hasUnconflictedCheapestPreference,
  isPersonalLandmarkQuery,
  normalize,
  rankingOnly,
  rejectsRating,
  safeContext,
  scope,
  simpleRanking,
} from "../_shared/assistant-scope.ts";
import {
  AssistantError,
  type Config,
  type Doc,
  guideTopics,
  object,
  type Parsed,
  uuid,
  validateParsed,
  validateRequest,
} from "../_shared/assistant-models.ts";
import { assistantMetric } from "../_shared/assistant-observability.ts";
import {
  AssistantProvider,
  buildPayload,
  type Generation,
} from "./assistant-provider.ts";
import {
  isFixedAppGuide,
  retrieveAppKnowledge,
  validateGrounding,
} from "../_shared/assistant-knowledge.ts";
function deepFreeze<T>(value: T): T {
  if (value && typeof value === "object") {
    Object.freeze(value);
    for (const nested of Object.values(value)) deepFreeze(nested);
  }
  return value;
}
export interface AssistantDeps {
  db: AssistantDb;
  authenticate(req: Request): Promise<{ uid: string; authScope: string }>;
  env: Record<string, string | undefined>;
  secret: string;
  now(): Date;
  monotonicMs?(): number;
  keys?: Keys;
  provider?(
    cfg: Config,
    deadline?: number,
    slot?: Slot,
  ): {
    prepareConnection?(): Promise<void>;
    readonly generationBudget?: number;
    readonly generationHeadersMs?: number;
    count(payload: Doc): Promise<number>;
    generate(payload: Doc, counted: number): Promise<Generation>;
  };
  metric?(
    outcome: string,
    duration: number,
    counts: { count: number; generate: number },
    trace?: Parameters<typeof assistantMetric>[3],
  ): void;
}
function defaults(): AssistantDeps {
  const primary = assistantGeminiKey();
  const backup = Deno.env.get("AI_CHAT_GEMINI_API_KEY_2")?.trim();
  const keys: Keys = [primary, backup ?? ""];
  return {
    keys: backup && backup !== primary &&
        Deno.env.get("AI_CHAT_GEMINI_API_KEY")?.trim()
      ? keys
      : undefined,
    db: fs,
    env: assistantEnvironment(),
    secret: Deno.env.get("AI_CHAT_DIGEST_SECRET") ?? "",
    now: () => new Date(),
    authenticate: async (request) => {
      const user = await requireUser(request);
      return {
        uid: user.uid,
        authScope: `${user.appRole}:${user.profile?.accountStatus ?? "ACTIVE"}`,
      };
    },
    provider: (cfg, deadline, slot) =>
      new AssistantProvider(
        cfg,
        slot === "backup" ? keys[1] : primary,
        fetch,
        deadline,
      ),
    metric: assistantMetric,
  };
}
const codes = new Set([
  "INVALID_INPUT",
  "UNAUTHENTICATED",
  "ACCOUNT_LOCKED",
  "ACCOUNT_DELETING",
  "NOT_INITIALIZED",
  "REQUEST_CONFLICT",
  "OFF_TOPIC_LOCKED",
  "RATE_LIMITED",
  "DAILY_TURN_LIMIT",
  "TOKEN_BUDGET_LIMIT",
  "REQUEST_LEDGER_LIMIT",
  "MODEL_UNAVAILABLE",
  "SERVICE_BUDGET_LIMIT",
  "MODEL_TIMEOUT",
  "INVALID_MODEL_RESULT",
  "MODEL_CAPABILITY_CHANGED",
  "SERVICE_UNAVAILABLE",
]);
function status(code: string): number {
  if (code === "INVALID_INPUT") return 400;
  if (code === "UNAUTHENTICATED") return 401;
  if (
    ["ACCOUNT_LOCKED", "ACCOUNT_DELETING", "NOT_INITIALIZED"].includes(code)
  ) return 403;
  if (code === "REQUEST_CONFLICT") return 409;
  if (
    [
      "OFF_TOPIC_LOCKED",
      "RATE_LIMITED",
      "DAILY_TURN_LIMIT",
      "TOKEN_BUDGET_LIMIT",
      "REQUEST_LEDGER_LIMIT",
    ].includes(code)
  ) return 429;
  if (code === "MODEL_TIMEOUT") return 504;
  if (code === "INVALID_MODEL_RESULT") return 502;
  return 503;
}
function jsonResponse(body: Doc): Response {
  const err = body.error as Doc | undefined;
  return new Response(JSON.stringify(body), {
    status: err ? status(String(err.code)) : 200,
    headers: {
      "Content-Type": "application/json",
      "Cache-Control": "no-store",
    },
  });
}
function safeError(error: unknown): string {
  const code = error instanceof AssistantError || error instanceof HttpError
    ? error.code
    : "SERVICE_UNAVAILABLE";
  if (/^MODEL_HTTP_[0-9]{3}$/.test(code)) return "MODEL_UNAVAILABLE";
  return codes.has(code) ? code : "SERVICE_UNAVAILABLE";
}
const catalogCache = new WeakMap<
  AssistantDb,
  {
    expires: number;
    venues: string[];
    districts: { id: string; name: string }[];
    amenities: { id: string; name: string }[];
  }
>();
async function catalog(deps: Pick<AssistantDeps, "db" | "now">) {
  const cached = catalogCache.get(deps.db);
  if (cached && cached.expires > deps.now().getTime()) return cached;
  const [venues, districts, amenities] = await Promise.all([
    deps.db.query(
      "venues",
      [{ field: "status", op: "EQUAL", value: "ACTIVE" }],
      { limit: 150, select: ["name"] },
    ),
    deps.db.query("districts", [], { limit: 64, select: ["name"] }),
    deps.db.query("amenities", [], { limit: 64, select: ["name"] }),
  ]);
  const safeName = (v: unknown): v is string =>
    typeof v === "string" && v.length <= 100 &&
    /^[\p{L}\p{N} .()/-]+$/u.test(v) && !/\d{7,}/.test(v);
  const named = (rows: fs.QueryDocument[]) =>
    rows.filter((d) =>
      /^[a-z0-9_-]{1,48}$/i.test(d.id) && safeName(d.data.name)
    ).map((d) => ({ id: d.id, name: String(d.data.name) }));
  const result = {
    expires: deps.now().getTime() + 30000,
    venues: [...new Set(venues.map((v) => v.data.name).filter(safeName))],
    districts: named(districts),
    amenities: named(amenities),
  };
  catalogCache.set(deps.db, result);
  return result;
}
async function pollGate(deps: AssistantDeps, uid: string) {
  await deps.db.runTransaction(async (tx) => {
    const path = `users/${uid}/assistantControl/current`;
    const c = await tx.get(path);
    const second = Math.floor(deps.now().getTime() / 1000);
    if (c?.pollSecond === second) throw new AssistantError("RATE_LIMITED", 429);
    tx.write(
      c
        ? fs.updateWrite(path, { pollSecond: second })
        : fs.createWrite(path, { pollSecond: second }),
    );
  });
}
async function disableModel(deps: AssistantDeps, version: string) {
  const changed = await deps.db.runTransaction(async (tx) => {
    const doc = await tx.get("assistantRuntime/config");
    if (doc && (await effectiveConfig(deps.env, doc)).version === version) {
      tx.write(fs.updateWrite("assistantRuntime/config", { enabled: false }));
      return true;
    }
    return false;
  });
  if (changed) assistantMaintenance("CIRCUIT_OPEN", 1);
}
export async function handleAssistant(
  req: Request,
  input: unknown,
  dependencies?: AssistantDeps,
): Promise<Response> {
  const deps = dependencies ?? defaults();
  const clock = deps.monotonicMs ?? (() => performance.now());
  const started = clock();
  const calls = { count: 0, generate: 0 };
  // Include rejected calls and body reads. Omit stages that were never dispatched.
  const timings: {
    connectMs?: number;
    countMs?: number;
    generateMs?: number;
    generateBudgetMs?: number;
    generateHeadersMs?: number;
  } = {};
  async function measure<T>(
    stage: keyof typeof timings,
    operation: () => Promise<T>,
  ): Promise<T> {
    const start = clock();
    try {
      return await operation();
    } finally {
      timings[stage] = Math.max(0, Math.round(clock() - start));
    }
  }
  let outcome = "INTERNAL",
    uid = "",
    id = "",
    received = false,
    generationUsage: number | null = null,
    timedOut = false;
  const supportId = crypto.randomUUID();
  const v2 = req.headers.get("X-Assistant-Version") === "2";
  let stage = "AUTH", diagnostic = "", source = "FAILED", version = "";
  let slot: Slot = "primary";
  let dispatchedAt: Date | undefined;
  let providerError: ProviderFailure | undefined;
  function response(body: Doc): Response {
    const error = body.error as Doc | undefined;
    source = outcome === "DUPLICATE"
      ? "REPLAY"
      : error
      ? "FAILED"
      : outcome === "CACHE_HIT"
      ? "CACHE"
      : calls.generate
      ? "GENERATED"
      : "FIXED";
    if (!v2) return jsonResponse(body);
    if (!error) return jsonResponse({ ...body, supportId, source });
    const code = String(error.code);
    const reason = code === "UNAUTHENTICATED"
      ? "AUTH_REQUIRED"
      : ["DAILY_TURN_LIMIT", "TOKEN_BUDGET_LIMIT"].includes(code)
      ? "PERSONAL_LIMIT"
      : code === "SERVICE_BUDGET_LIMIT" || diagnostic === "PROVIDER_QUOTA" ||
          (diagnostic === "DAILY_QUOTA" && (!deps.keys || slot === "backup"))
      ? "SERVICE_LIMIT"
      : providerError?.httpStatus === 429 ||
          ["SERVICE_DOWN", "RATE"].includes(diagnostic) ||
          code === "RATE_LIMITED"
      ? "BUSY"
      : code === "MODEL_TIMEOUT"
      ? "TIMEOUT"
      : code === "MODEL_UNAVAILABLE"
      ? "UNAVAILABLE"
      : "UNKNOWN";
    return jsonResponse({
      ...body,
      error: {
        ...error,
        reason,
        supportId,
        source,
        retryAfterSeconds: diagnostic === "DAILY_QUOTA"
          ? undefined
          : providerError?.retryAfterSeconds,
      },
    });
  }
  const ledger = new AssistantLedger(deps.db, deps.env, deps.now);
  const alive = () => {
    if (timedOut || clock() - started >= 8000) {
      throw new AssistantError("MODEL_TIMEOUT", 504);
    }
  };
  const work = async (): Promise<Response> => {
    try {
      if (req.method !== "POST") throw new AssistantError("INVALID_INPUT");
      const user = await deps.authenticate(req);
      uid = user.uid;
      alive();
      stage = "CONFIG";
      const raw = object(input);
      if (new TextEncoder().encode(JSON.stringify(raw)).length > 16384) {
        throw new AssistantError("INVALID_INPUT");
      }
      if (raw.action === "ASSISTANT_USAGE") {
        if (
          Object.keys(raw).some((k) => !["action", "requestId"].includes(k)) ||
          (raw.requestId != null &&
            (typeof raw.requestId !== "string" || !uuid.test(raw.requestId)))
        ) throw new AssistantError("INVALID_INPUT");
        await pollGate(deps, uid);
        let result: Doc = {};
        if (raw.requestId) {
          const old = await deps.db.get(
            `users/${uid}/assistantRequests/${raw.requestId}`,
          );
          if (old) {
            // A worker may have stopped without recording its result. Only the
            // server ledger deadline can end PENDING. finish() rechecks the row
            // transactionally and preserves a concurrent settlement.
            const expired = Number(old.deadline) <= deps.now().getTime();
            result = (old.response ?? (expired
              ? await ledger.fail(uid, raw.requestId, "MODEL_TIMEOUT")
              : {
                status: "PENDING",
                requestId: old.requestId,
                conversationId: old.conversationId,
                contextRevision: old.contextRevision,
              })) as Doc;
          }
        }
        outcome = raw.requestId && result.requestId ? "DUPLICATE" : "USAGE";
        return response({
          ...result,
          usage: await ledger.usage(uid),
          serverNow: deps.now().toISOString(),
        });
      }
      const request = validateRequest(raw);
      id = request.requestId;
      if (deps.secret.length < 32) {
        diagnostic = "CONFIG_MISSING";
        throw new AssistantError("MODEL_UNAVAILABLE", 503);
      }
      stage = "BUDGET";
      const incoming = await ledger.receive(
        uid,
        request,
        await requestIdentity(request, deps.secret),
      );
      if (!incoming.fresh) {
        outcome = "DUPLICATE";
        return response({
          ...(incoming.request.response ??
            {
              status: "PENDING",
              requestId: id,
              conversationId: request.conversationId,
              contextRevision: request.contextRevision,
            }) as Doc,
          usage: await ledger.usage(uid),
        });
      }
      received = true;
      alive();
      const appText = appPart(request.text);
      const resultScope = scope(appText, request.context);
      // Refusals must reach scopeControl before any location shortcut.
      const fixed: Parsed | null = resultScope.kind === "OFF_TOPIC"
        ? { intent: "OFF_TOPIC", patch: {} }
        : isPersonalLandmarkQuery(appText)
        ? { intent: "SEARCH", patch: {}, missingField: "location" }
        : defaultRecommendation(appText);
      if (fixed) {
        outcome = fixed.intent === "SEARCH" && !fixed.missingField
          ? "LOCAL_SEARCH"
          : fixed.intent;
        return response({
          ...await ledger.finishFixed(uid, id, fixed),
          usage: await ledger.usage(uid),
        });
      }
      const topic = guideTopics.includes(String(request.context.guideTopic))
        ? String(request.context.guideTopic)
        : undefined;
      const knowledge = resultScope.kind !== "TASK" && !isFixedAppGuide(appText)
        ? retrieveAppKnowledge(appText, topic)
        : null;
      const rag = knowledge != null && knowledge.chunks.length > 0;
      if (resultScope.kind !== "TASK" && !rag) {
        const parsed: Parsed = {
          intent: resultScope.kind === "GUIDE" ? "GUIDE" : "UNCLEAR",
          patch: {},
          guideTopic: resultScope.topic ?? null,
        };
        outcome = parsed.intent;
        return response({
          ...await ledger.finishFixed(uid, id, parsed),
          usage: await ledger.usage(uid),
        });
      }
      const [cat, runtime] = await Promise.all([
        rag ? { venues: [], districts: [], amenities: [] } : catalog(deps),
        deps.db.get("assistantRuntime/config"),
      ]);
      alive();
      let context: Doc;
      try {
        context = rag
          ? { intent: "GUIDE", ...(topic ? { guideTopic: topic } : {}) }
          : safeContext(request.context, cat.venues);
      } catch {
        throw new AssistantError("INVALID_INPUT");
      }
      if (!rag) {
        const direct = directTask(appText, context, cat.districts, deps.now());
        if (direct) {
          outcome = direct.intent;
          return response({
            ...await ledger.finishFixed(
              uid,
              id,
              validateParsed(direct, cat.venues),
            ),
            usage: await ledger.usage(uid),
          });
        }
      }
      const canonical = rag
        ? `app_question=${knowledge.safeQuestion}`
        : canonicalize(appText, context, cat.venues);
      if (!canonical.trim()) {
        outcome = "UNCLEAR";
        // Without usage the client decodes serviceAvailable=false and stops calling AI for the session.
        return response({
          ...await ledger.finishFixed(uid, id, {
            intent: "UNCLEAR",
            patch: {},
            missingField: "task",
          }),
          usage: await ledger.usage(uid),
        });
      }
      stage = "CONFIG";
      const cfg = await effectiveConfig(deps.env, runtime);
      const key = await semanticKey(
        uid,
        request,
        canonical,
        context,
        cfg,
        user.authScope,
        deps.now(),
        deps.secret,
      );
      const cached = await lookupIntent(
        deps.db,
        uid,
        key,
        cat.venues,
        rag ? knowledge.chunks : [],
      );
      alive();
      if (cached) {
        outcome = "CACHE_HIT";
        return response({
          ...await ledger.finishFixed(uid, id, cached, key),
          usage: await ledger.usage(uid),
        });
      }
      if (!cfg.enabled) {
        diagnostic =
          deps.env.AI_CHAT_ENABLED === "false" || runtime?.enabled === false
            ? "CONFIG_OFF"
            : runtime?.approvedModelId && deps.env.AI_CHAT_MODEL &&
                runtime.approvedModelId !== deps.env.AI_CHAT_MODEL
            ? "MODEL_MISMATCH"
            : "CONFIG_MISSING";
        throw new AssistantError("MODEL_UNAVAILABLE", 503);
      }
      stage = "BUDGET";
      if (deps.keys) {
        dispatchedAt = deps.now();
        slot = await chooseSlot(deps.db, deps.keys, dispatchedAt);
        alive();
      }
      const reserved = await ledger.reserve(uid, id);
      alive();
      const providerConfig = reserved.config as Config;
      version = providerConfig.version;
      const provider = deps.provider
        ? deps.provider(providerConfig, started + 8000, slot)
        : new AssistantProvider(providerConfig, "");
      const payload = buildPayload(
        canonical,
        context,
        providerConfig,
        cat.venues,
        cat.districts,
        cat.amenities,
        deps.now(),
        rag ? knowledge.chunks : [],
        !rag && simpleRanking(appText, context),
      );
      // Freeze the serialized payload so count/generate cannot observe different contents.
      const frozen: Doc = deepFreeze(JSON.parse(JSON.stringify(payload)));
      // Only the credential-free HEAD may overlap the reservation check.
      // Neither a failed transaction nor a late warmup may reach countTokens.
      await Promise.all([
        ledger.markCounting(uid, id, Number(reserved.fence)),
        provider.prepareConnection &&
        measure("connectMs", () => provider.prepareConnection!()),
      ]);
      alive();
      stage = "COUNT";
      calls.count++;
      const counted = await measure("countMs", () => provider.count(frozen));
      alive();
      stage = "BUDGET";
      await ledger.counted(uid, id, counted, Number(reserved.fence));
      alive();
      // Do not spend a turn when COUNT and storage have already exhausted the
      // window. The pre-dispatch failure releases the reservation.
      if (started + 8000 - clock() <= 700) {
        throw new AssistantError("MODEL_TIMEOUT", 504);
      }
      await ledger.dispatch(uid, id, Number(reserved.fence));
      alive();
      stage = "GENERATE";
      calls.generate++;
      let generated: Generation;
      try {
        generated = await measure(
          "generateMs",
          () => provider.generate(frozen, counted),
        );
      } finally {
        timings.generateBudgetMs = provider.generationBudget;
        timings.generateHeadersMs = provider.generationHeadersMs;
      }
      // Once dispatched, always settle the original ID. A late result remains
      // available through ASSISTANT_USAGE even after the HTTP deadline.
      generationUsage = generated.usage;
      stage = "VALIDATE";
      const parsed = validateGrounding(
        validateParsed(generated.output, cat.venues),
        rag ? knowledge.chunks : [],
      );
      if (
        parsed.patch.districtId &&
        !cat.districts.some((d) => d.id === parsed.patch.districtId)
      ) throw new AssistantError("INVALID_MODEL_RESULT", 502);
      if (
        parsed.patch.amenityIds?.some((a) =>
          !cat.amenities.some((d) => d.id === a)
        )
      ) throw new AssistantError("INVALID_MODEL_RESULT", 502);
      if (parsed.patch.amenityIds?.length) {
        const normText = normalize(appText);
        const synonymMap: Record<string, RegExp> = {
          parking: /\b(?:gui xe|giu xe|do xe|bai xe|dau xe|cho de xe)\b/,
          shower: /\b(?:phong tam|nha tam|tam rua)\b/,
          water: /\b(?:nuoc uong|ban nuoc|tra da)\b/,
          racket_rental: /\b(?:thue vot|cho thue vot|muon vot)\b/,
        };
        const groundedAmenities = parsed.patch.amenityIds.filter((id) => {
          const item = cat.amenities.find((d) => d.id === id);
          if (!item) return false;
          const normName = normalize(item.name);
          if (normName && normText.includes(normName)) return true;
          const syn = synonymMap[id.toLowerCase()];
          return syn ? syn.test(normText) : false;
        });
        if (groundedAmenities.length) {
          parsed.patch.amenityIds = groundedAmenities;
        } else {
          delete parsed.patch.amenityIds;
        }
      }
      if (
        parsed.intent === "SEARCH" &&
        !rankingOnly(appText) &&
        parsed.patch.priceMin == null &&
        parsed.patch.priceMax == null
      ) {
        const minCanon = /\b(?:priceMin|suggested_priceMin)=(\d+)/.exec(
          canonical,
        );
        const maxCanon = /\b(?:priceMax|suggested_priceMax)=(\d+)/.exec(
          canonical,
        );
        if (minCanon || maxCanon) {
          if (minCanon) parsed.patch.priceMin = Number(minCanon[1]);
          if (maxCanon) parsed.patch.priceMax = Number(maxCanon[1]);
          if (/\bhourly_(?:lt|lte|gt|gte)=/.test(canonical)) {
            parsed.patch.priceUnit ??= "HOUR";
          }
        }
      }
      // Recover explicit preferences only after validating the model's IDs.
      const explicitDistrictMatch = (() => {
        const numbers = new Set(
          Array.from(canonical.matchAll(/\bq(\d{1,2})\b/g), (m) => m[1]),
        );
        if (numbers.size !== 1) return null;
        return numberedDistrict(cat.districts, [...numbers][0]);
      })();
      if (
        parsed.intent === "SEARCH" && parsed.patch.sort === "PRICE_ASC" &&
        canonical.includes("khong can gia re")
      ) {
        delete parsed.patch.sort;
      }
      if (parsed.intent === "SEARCH" && rejectsRating(appText)) {
        if (parsed.patch.sort === "RATING") delete parsed.patch.sort;
      } else if (
        parsed.intent === "SEARCH" && canonical.includes("danh gia tot")
      ) {
        parsed.patch.sort ??= "RATING";
        if (explicitDistrictMatch) {
          parsed.patch.districtId = explicitDistrictMatch;
          if (rankingOnly(appText)) {
            parsed.patch = {
              districtId: explicitDistrictMatch,
              sort: "RATING",
            };
            delete parsed.missingField;
          }
        }
      }
      if (
        parsed.intent === "SEARCH" &&
        hasUnconflictedCheapestPreference(appText)
      ) {
        parsed.patch.sort = "PRICE_ASC";
        if (!parsed.patch.districtId && explicitDistrictMatch) {
          parsed.patch.districtId = explicitDistrictMatch;
        }
      }
      if (
        parsed.intent === "SEARCH" &&
        typeof context.districtId === "string" &&
        parsed.patch.districtId &&
        parsed.patch.districtId !== context.districtId
      ) {
        // Compare literal names. Bare quantities and hours are not district numbers.
        const words = normalize(appText).replace(
          /\b(?:quan|q\.?)\s*(?=\d)/g,
          "q",
        )
          .replace(/[^a-z0-9]+/g, " ").trim();
        const mentionsRequestedDistrict = cat.districts.some((d) => {
          if (d.id !== parsed.patch.districtId) return false;
          const name = normalize(d.name).replace(
            /^(?:(?:quan|huyen|thanh pho|tp)\s+|q\.?\s*(?=\d))/,
            "",
          )
            .replace(/[^a-z0-9]+/g, " ").trim();
          const token = /^\d+$/.test(name) ? "q" + name : name;
          return token.length > 0 &&
            (" " + words + " ").includes(" " + token + " ");
        });
        if (!mentionsRequestedDistrict) {
          parsed.patch.districtId = String(context.districtId);
        }
      }
      // The client excludes previously shown venues. Keep the existing
      // filters only for a complete, unqualified request for another venue.
      if (
        parsed.intent === "SEARCH" && context.intent === "SEARCH" &&
        !context.venueQuery && !context.courtLabel &&
        typeof context.districtId === "string" &&
        cat.districts.some((d) => d.id === context.districtId) &&
        /^(?:cung tieu chi (?:do|cu)|giu (?:nguyen )?tieu chi(?: cu)?),? (?:nhung )?(?:doi|tim|chon) (?:cho|san|co so) khac(?: giup (?:minh|toi|tui))?[.?!]*$/
          .test(normalize(appText))
      ) {
        parsed.patch = { districtId: context.districtId };
        if (
          parsed.missingField === "location" || parsed.missingField === "venue"
        ) {
          delete parsed.missingField;
        }
      }
      if (["SEARCH", "PREPARE_BOOKING"].includes(parsed.intent)) {
        const timeWindow = analyzeVietnameseTimeWindow(appText);
        if (timeWindow.kind === "WINDOW") {
          parsed.patch.startTime = timeWindow.startTime;
          parsed.patch.endTime = timeWindow.endTime;
          if (parsed.missingField === "time") delete parsed.missingField;
          // Only anchor an affirmative, single-district request followed
          // entirely by time cues. A negation or alternative needs interpretation.
          const dayAndArea =
            /^(hom nay|ngay mai|mai) (?:muon )?(?:danh|choi) cau(?: long)? (?:o |tai )?(?:quan |q\.? *)(?:[1-9]|1[0-2]) (?:[0-9h:.,?! –-]|\b(?:tu|den|luc|trong|tieng|gio|phut|sang|chieu|toi|xong|ket|thuc|mot|hai|ba|bon|nam|sau|bay|tam|chin|muoi|ruoi)\b)+$/
              .exec(normalize(appText));
          if (dayAndArea && explicitDistrictMatch) {
            parsed.patch.districtId = explicitDistrictMatch;
            const offset = dayAndArea[1] === "hom nay" ? 0 : 86_400_000;
            parsed.patch.date = vietnamDateIso(
              new Date(deps.now().getTime() + offset),
            );
            if (
              parsed.missingField === "date" ||
              parsed.missingField === "location"
            ) {
              delete parsed.missingField;
            }
          } else if (explicitTomorrow(appText) && !parsed.patch.date) {
            parsed.patch.date = vietnamDateIso(
              new Date(deps.now().getTime() + 86_400_000),
            );
            if (parsed.missingField === "date") delete parsed.missingField;
          }
        } else if (timeWindow.kind === "MISSING_TIME") {
          delete parsed.patch.startTime;
          delete parsed.patch.endTime;
          parsed.missingField = "time";
        } else if (explicitToday(appText) && !parsed.patch.date) {
          parsed.patch.date = vietnamDateIso(deps.now());
          if (parsed.missingField === "date") delete parsed.missingField;
        }
        if (
          parsed.patch.startTime &&
          parsed.patch.endTime &&
          !parsed.patch.date &&
          explicitToday(appText)
        ) {
          parsed.patch.date = vietnamDateIso(deps.now());
          if (parsed.missingField === "date") delete parsed.missingField;
        }
        if (
          parsed.intent === "PREPARE_BOOKING" &&
          parsed.missingField === "venue" &&
          !parsed.patch.venueQuery &&
          !parsed.patch.courtLabel &&
          parsed.patch.date &&
          parsed.patch.startTime &&
          parsed.patch.endTime
        ) {
          parsed.intent = "SEARCH";
          delete parsed.missingField;
        }
        if (
          parsed.intent === "SEARCH" &&
          parsed.missingField === "time" &&
          timeWindow.kind === "NONE" &&
          (parsed.patch.priceMin != null || parsed.patch.priceMax != null) &&
          !/\b(?:con trong|con cho|trong khong|slot|con san|check slot)\b/.test(
            normalize(appText),
          )
        ) {
          delete parsed.missingField;
        }
      }
      if (
        parsed.intent === "MY_BOOKINGS" &&
        explicitToday(appText) &&
        !parsed.patch.date
      ) {
        parsed.patch.date = vietnamDateIso(deps.now());
      }
      outcome = parsed.intent;
      return response({
        ...await ledger.settle(uid, id, parsed, generated.usage, key),
        usage: await ledger.usage(uid),
      });
    } catch (error) {
      const code = safeError(error);
      outcome = code;
      providerError = error instanceof ProviderFailure ? error : undefined;
      const diagnostics: Record<string, string> = {
        UNAUTHENTICATED: "AUTH",
        DAILY_TURN_LIMIT: "USER_TURNS",
        TOKEN_BUDGET_LIMIT: "USER_TOKENS",
        SERVICE_BUDGET_LIMIT: "GLOBAL_BUDGET",
        MODEL_TIMEOUT: "TIMEOUT",
        INVALID_MODEL_RESULT: "INVALID_RESULT",
        MODEL_CAPABILITY_CHANGED: "CAPABILITY_CHANGED",
      };
      diagnostic ||= providerError?.diagnostic ?? diagnostics[code] ?? code;
      if (
        slot === "primary" && version &&
        (code === "MODEL_CAPABILITY_CHANGED" ||
          ["PROVIDER_AUTH", "PROVIDER_PERMISSION", "MODEL_UNSUPPORTED"]
            .includes(diagnostic))
      ) {
        await disableModel(deps, version).catch(() =>
          assistantMaintenance("CIRCUIT_ERROR", 1)
        );
      }
      const failure = received
        ? await ledger.fail(uid, id, code, generationUsage).catch(() => null)
        : null;
      if (
        dispatchedAt && providerError?.httpStatus === 429 &&
        diagnostic === "DAILY_QUOTA"
      ) {
        await markExhausted(deps.db, slot, dispatchedAt).catch(() => {
          diagnostic = "QUOTA_WRITE_FAILED";
        });
      }
      return response(
        failure ??
          {
            error: {
              code,
              message:
                "Trợ lý chưa thể xử lý. Bạn vẫn có thể dùng chức năng trong app.",
            },
          },
      );
    }
  };
  let timer: ReturnType<typeof setTimeout> | undefined;
  const pending = work();
  try {
    return await Promise.race([
      pending,
      new Promise<Response>((resolve) => {
        timer = setTimeout(() => {
          timedOut = true;
          outcome = "MODEL_TIMEOUT";
          resolve(
            response({
              error: {
                code: "MODEL_TIMEOUT",
                message:
                  "Yêu cầu đã hết thời gian. Bạn có thể thử lại hoặc dùng chức năng trong app.",
              },
            }),
          );
        }, 8000);
      }),
    ]);
  } finally {
    clearTimeout(timer);
    deps.metric?.(outcome, clock() - started, calls, {
      supportId,
      stage,
      source,
      diagnostic,
      httpStatus: providerError?.httpStatus,
      tokens: generationUsage ?? undefined,
      ...timings,
    });
    if (timedOut) {
      const runtime = (globalThis as unknown as {
        EdgeRuntime?: { waitUntil(p: Promise<unknown>): void };
      }).EdgeRuntime;
      runtime?.waitUntil(pending);
    }
  }
}
