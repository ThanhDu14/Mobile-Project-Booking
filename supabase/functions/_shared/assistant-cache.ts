import { digest, vietnamDay } from "./assistant-config.ts";
import {
  type AssistantRequest,
  type Config,
  type Doc,
  type Parsed,
  validateParsed,
} from "./assistant-models.ts";
import type { AssistantDb } from "./assistant-budget.ts";
/** Transport identity deliberately excludes mutable server configuration and clocks. */
export function requestIdentity(
  request: AssistantRequest,
  secret: string,
): Promise<string> {
  return digest({ identityVersion: 1, request }, secret);
}
export function semanticKey(
  uid: string,
  request: AssistantRequest,
  canonicalText: string,
  context: Doc,
  cfg: Config,
  authScope: string,
  now: Date,
  secret: string,
): Promise<string> {
  // Build a semantic object, never serialize loading/revision/UUID/transport fields into it.
  const allowed = [
    "intent",
    "pendingField",
    "venueQuery",
    "courtLabel",
    "districtId",
    "date",
    "startTime",
    "endTime",
    "priceMin",
    "priceMax",
    "priceUnit",
    "bookingMode",
    "amenityIds",
    "sort",
    "period",
  ];
  const taskContext = Object.fromEntries(
    allowed.filter((k) => context[k] != null).map((k) => [k, context[k]]),
  );
  return digest({
    uid,
    conversationId: request.conversationId,
    day: vietnamDay(now),
    authScope,
    knowledgeVersion: request.knowledgeVersion,
    canonicalizerVersion: 1,
    configVersion: cfg.version,
    canonicalText,
    taskContext,
  }, secret);
}
export async function lookupIntent(
  db: AssistantDb,
  uid: string,
  key: string,
  venueNames: string[],
): Promise<Parsed | null> {
  const rows = await db.query("assistantRequests", [{
    field: "semanticCacheKey",
    op: "EQUAL",
    value: key,
  }, { field: "cacheableSuccess", op: "EQUAL", value: true }], {
    parent: `users/${uid}`,
    limit: 1,
  });
  if (!rows.length) return null;
  try {
    const result = validateParsed(rows[0].data.cachedIntent, venueNames);
    return ["OFF_TOPIC", "UNCLEAR"].includes(result.intent) ? null : result;
  } catch {
    return null;
  }
}
