import { FirestoreError } from "./firestore.ts";
import { digest, vietnamDay } from "./assistant-config.ts";
import {
  type AssistantRequest,
  type Config,
  type Doc,
  type Parsed,
  validateParsed,
} from "./assistant-models.ts";
import {
  type KnowledgeChunk,
  knowledgeIdentity,
  validateGrounding,
} from "./assistant-knowledge.ts";
import type { AssistantDb } from "./assistant-budget.ts";
/** Transport identity deliberately excludes mutable server configuration and clocks. */
export function requestIdentity(
  request: AssistantRequest,
  secret: string,
): Promise<string> {
  return digest({ identityVersion: 1, request }, secret);
}
export async function semanticKey(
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
    "guideTopic",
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
    mode: "PLAYER",
    conversationId: request.conversationId,
    day: vietnamDay(now),
    authScope,
    knowledgeVersion: request.knowledgeVersion,
    serverKnowledge: await knowledgeIdentity,
    canonicalizerVersion: 3,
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
  chunks: KnowledgeChunk[] = [],
): Promise<Parsed | null> {
  const rows = await db.query("assistantRequests", [{
    field: "semanticCacheKey",
    op: "EQUAL",
    value: key,
  }, { field: "cacheableSuccess", op: "EQUAL", value: true }], {
    parent: `users/${uid}`,
    limit: 1,
  }).catch((error) => {
    // Optional optimization: a still-building index cannot disable bounded inference.
    if (
      error instanceof FirestoreError && error.code === "FAILED_PRECONDITION"
    ) return [];
    throw error;
  });
  if (!rows.length) return null;
  try {
    const result = validateGrounding(
      validateParsed(rows[0].data.cachedIntent, venueNames),
      chunks,
    );
    return ["OFF_TOPIC", "UNCLEAR"].includes(result.intent) ? null : result;
  } catch {
    return null;
  }
}
