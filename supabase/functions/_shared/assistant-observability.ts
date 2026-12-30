/** Deliberately no uid, request text, order data, key or provider exception. */
export function assistantMetric(
  outcome: string,
  durationMs: number,
  counts: { count: number; generate: number },
  trace?: {
    supportId: string;
    source: string;
    stage: string;
    diagnostic: string;
    httpStatus?: number;
    tokens?: number;
    connectMs?: number;
    countMs?: number;
    generateMs?: number;
    generateBudgetMs?: number;
    generateHeadersMs?: number;
  },
): void {
  const numeric = (value: number | undefined) =>
    typeof value === "number" && Number.isFinite(value) && value >= 0
      ? Math.round(value)
      : undefined;
  console.info(JSON.stringify({
    feature: "023",
    outcome: allowed.has(outcome) ? outcome : "INTERNAL",
    durationMs: numeric(durationMs),
    countRequests: numeric(counts.count),
    generations: numeric(counts.generate),
    tokens: numeric(trace?.tokens),
    connectMs: numeric(trace?.connectMs),
    countMs: numeric(trace?.countMs),
    generateMs: numeric(trace?.generateMs),
    generateHeadersMs: numeric(trace?.generateHeadersMs),
    generateBudgetMs: numeric(trace?.generateBudgetMs),
  }));
}

const allowed = new Set(
  `
USAGE DUPLICATE CACHE_HIT LOCAL_SEARCH FIXED BOOKING_STATUS POLICY GUIDE ASK_TASK CHECK_TASK MY_BOOKINGS
PREPARE_BOOKING SEARCH UNCLEAR OFF_TOPIC OFF_TOPIC_LOCKED ACCOUNT_DELETING ACCOUNT_LOCKED NOT_INITIALIZED
AUTH_REQUIRED BUSY CONFIG_MISSING CONFIG_OFF DAILY_TURN_LIMIT INVALID_INPUT INVALID_MODEL_RESULT
MODEL_CAPABILITY_CHANGED MODEL_TIMEOUT MODEL_UNAVAILABLE MODEL_UNSUPPORTED QUOTA_WRITE_FAILED
RATE_LIMITED REQUEST_CONFLICT REQUEST_LEDGER_LIMIT SERVICE_BUDGET_LIMIT SERVICE_UNAVAILABLE
TOKEN_BUDGET_LIMIT UNAUTHENTICATED
`.trim().split(/\s+/),
);

const events = new Set([
  "DELETE_BATCH",
  "LEDGER_RECLAIM",
  "LEDGER_ERROR",
  "CIRCUIT_OPEN",
  "CIRCUIT_ERROR",
]);
export function assistantMaintenance(outcome: string, count: number) {
  if (events.has(outcome) && Number.isSafeInteger(count) && count >= 0) {
    console.info(JSON.stringify({ feature: "023", outcome, count }));
  }
}
