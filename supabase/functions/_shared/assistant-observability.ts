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
  console.info(
    JSON.stringify({
      feature: "023",
      ...trace,
      outcome: /^[A-Z_]{1,48}$/.test(outcome) ? outcome : "INTERNAL",
      durationMs: Math.max(0, Math.round(durationMs)),
      countRequests: counts.count,
      generations: counts.generate,
    }),
  );
}
