/** Deliberately no uid, request text, order data, key or provider exception. */
export function assistantMetric(
  outcome: string,
  durationMs: number,
  counts: { count: number; generate: number },
): void {
  console.info(
    JSON.stringify({
      feature: "023",
      outcome: /^[A-Z_]{1,48}$/.test(outcome) ? outcome : "INTERNAL",
      durationMs: Math.max(0, Math.round(durationMs)),
      countRequests: counts.count,
      generations: counts.generate,
    }),
  );
}
