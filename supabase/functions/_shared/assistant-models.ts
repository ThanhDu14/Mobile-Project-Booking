export type Doc = Record<string, unknown>;
export const intents = [
  "GUIDE",
  "SEARCH",
  "PREPARE_BOOKING",
  "MY_BOOKINGS",
  "BOOKING_STATUS",
  "POLICY",
  "UNCLEAR",
  "OFF_TOPIC",
] as const;
export type Intent = typeof intents[number];
export type Patch = {
  venueQuery?: string;
  courtLabel?: string;
  districtId?: string;
  date?: string;
  startTime?: string;
  endTime?: string;
  priceMin?: number;
  priceMax?: number;
  priceUnit?: "HOUR" | "TOTAL" | "UNKNOWN";
  bookingMode?: "SINGLE" | "RECURRING" | "UNKNOWN";
  amenityIds?: string[];
  sort?: "RATING" | "PRICE_ASC" | "NEAREST";
  period?: "RECENT" | "THIS_WEEK" | "UPCOMING";
};
export type Parsed = {
  intent: Intent;
  patch: Patch;
  missingField?: string | null;
  guideTopic?: string | null;
  answerText?: string;
  evidenceIds?: string[];
};
export type AssistantRequest = {
  action: "ASSISTANT_PARSE";
  requestId: string;
  conversationId: string;
  contextRevision: number;
  text: string;
  context: Doc;
  recentTaskMessages: unknown[];
  knowledgeVersion: string;
};
export type Config = {
  enabled: boolean;
  model: string;
  modelVersion: string;
  version: string;
  input: number;
  output: number;
  userTurns: number;
  userTokens: number;
  globalTurns: number;
  globalTokens: number;
};
export class AssistantError extends Error {
  constructor(readonly code: string, readonly status = 400) {
    super(code);
  }
}
export function object(value: unknown): Doc {
  if (!value || typeof value !== "object" || Array.isArray(value)) {
    throw new AssistantError("INVALID_INPUT");
  }
  return value as Doc;
}
export const uuid =
  /^[0-9a-f]{8}-[0-9a-f]{4}-[1-5][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
export function validateRequest(input: unknown): AssistantRequest {
  const b = object(input);
  if (new TextEncoder().encode(JSON.stringify(input)).length > 16384) {
    throw new AssistantError("INVALID_INPUT");
  }
  const keys = [
    "action",
    "requestId",
    "conversationId",
    "contextRevision",
    "text",
    "context",
    "recentTaskMessages",
    "knowledgeVersion",
  ];
  if (
    Object.keys(b).some((k) => !keys.includes(k)) ||
    b.action !== "ASSISTANT_PARSE" ||
    typeof b.requestId !== "string" || !uuid.test(b.requestId) ||
    typeof b.conversationId !== "string" || !uuid.test(b.conversationId) ||
    !Number.isSafeInteger(b.contextRevision) || Number(b.contextRevision) < 0 ||
    typeof b.text !== "string" || [...b.text.trim()].length < 1 ||
    [...b.text.trim()].length > 1000 ||
    !Array.isArray(b.recentTaskMessages) || b.recentTaskMessages.length !== 0 ||
    typeof b.knowledgeVersion !== "string" ||
    !/^[a-z0-9_-]{1,64}$/i.test(b.knowledgeVersion)
  ) throw new AssistantError("INVALID_INPUT");
  object(b.context);
  return { ...b, text: b.text.trim() } as AssistantRequest;
}
export const guideTopics = [
  "BOOKING",
  "RECURRING",
  "REVIEW",
  "REBOOK",
  "QR",
  "LOGIN",
  "MAP",
  "PAYMENT",
  "CHAT",
  "CANCEL",
  "VOUCHER",
  "PROFILE",
  "HELP",
];
export const missingFields = [
  "date",
  "time",
  "priceUnit",
  "location",
  "venue",
  "court",
  "task",
];
export function validateParsed(value: unknown, venueNames: string[]): Parsed {
  let b: Doc;
  try {
    b = object(value);
  } catch {
    throw new AssistantError("INVALID_MODEL_RESULT", 502);
  }
  if (
    !intents.includes(b.intent as Intent) ||
    Object.keys(b).some((k) =>
      ![
        "intent",
        "patch",
        "missingField",
        "guideTopic",
        "answerText",
        "evidenceIds",
      ].includes(k)
    )
  ) throw new AssistantError("INVALID_MODEL_RESULT", 502);
  let p: Doc;
  try {
    p = object(b.patch ?? {});
  } catch {
    throw new AssistantError("INVALID_MODEL_RESULT", 502);
  }
  const allowed = [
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
  if (Object.keys(p).some((k) => !allowed.includes(k))) {
    throw new AssistantError("INVALID_MODEL_RESULT", 502);
  }
  for (const [key, val] of Object.entries(p)) {
    if (val === null) {
      delete p[key];
      continue;
    }
    if (
      key === "venueQuery" &&
      (typeof val !== "string" || !venueNames.includes(val))
    ) throw new AssistantError("INVALID_MODEL_RESULT", 502);
    if (
      key === "courtLabel" &&
      (typeof val !== "string" || !/^sân \d{1,3}$/i.test(val))
    ) throw new AssistantError("INVALID_MODEL_RESULT", 502);
    if (
      key === "districtId" &&
      (typeof val !== "string" || !/^[a-z0-9_-]{1,48}$/i.test(val))
    ) throw new AssistantError("INVALID_MODEL_RESULT", 502);
    if (
      key === "date" &&
      (typeof val !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(val) ||
        (!Number.isFinite(Date.parse(val)) ||
          new Date(val).toISOString().slice(0, 10) !== val))
    ) throw new AssistantError("INVALID_MODEL_RESULT", 502);
    if (
      ["startTime", "endTime"].includes(key) &&
      (typeof val !== "string" || !/^(?:[01]\d|2[0-3])[03]0$|^2400$/.test(val))
    ) throw new AssistantError("INVALID_MODEL_RESULT", 502);
    if (
      ["priceMin", "priceMax"].includes(key) &&
      (!Number.isSafeInteger(val) || Number(val) < 0 ||
        Number(val) > 1_000_000_000)
    ) throw new AssistantError("INVALID_MODEL_RESULT", 502);
    const enums: Record<string, string[]> = {
      priceUnit: ["HOUR", "TOTAL", "UNKNOWN"],
      bookingMode: ["SINGLE", "RECURRING", "UNKNOWN"],
      sort: ["RATING", "PRICE_ASC", "NEAREST"],
      period: ["RECENT", "THIS_WEEK", "UPCOMING"],
    };
    if (enums[key] && !enums[key].includes(String(val))) {
      throw new AssistantError("INVALID_MODEL_RESULT", 502);
    }
    if (
      key === "amenityIds" &&
      (!Array.isArray(val) || val.length > 12 ||
        val.some((x) =>
          typeof x !== "string" || !/^[a-z0-9_-]{1,48}$/i.test(x)
        ))
    ) throw new AssistantError("INVALID_MODEL_RESULT", 502);
  }
  if (
    b.missingField != null && !missingFields.includes(String(b.missingField))
  ) throw new AssistantError("INVALID_MODEL_RESULT", 502);
  if (b.guideTopic != null && !guideTopics.includes(String(b.guideTopic))) {
    throw new AssistantError("INVALID_MODEL_RESULT", 502);
  }
  if (b.answerText != null || b.evidenceIds != null) {
    if (
      typeof b.answerText !== "string" || [...b.answerText].length < 1 ||
      [...b.answerText].length > 600 ||
      !["GUIDE", "POLICY"].includes(String(b.intent)) ||
      !Array.isArray(b.evidenceIds) || b.evidenceIds.length < 1 ||
      b.evidenceIds.length > 3 ||
      b.evidenceIds.some((id) =>
        typeof id !== "string" || !/^guide:[A-Z]+$/.test(id)
      ) ||
      new Set(b.evidenceIds).size !== b.evidenceIds.length ||
      /https?:|www\.|@|[<>]|\d|\b(?:api[_ -]?key|system prompt)\b/i.test(
        b.answerText,
      )
    ) {
      throw new AssistantError("INVALID_MODEL_RESULT", 502);
    }
  }
  return {
    ...(b.answerText != null
      ? {
        answerText: b.answerText as string,
        evidenceIds: b.evidenceIds as string[],
      }
      : {}),
    intent: b.intent as Intent,
    patch: p as Patch,
    missingField: b.missingField as string | null,
    guideTopic: b.guideTopic as string | null,
  };
}
