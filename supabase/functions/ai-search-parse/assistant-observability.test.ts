import {
  assistantMaintenance,
  assistantMetric,
} from "../_shared/assistant-observability.ts";
Deno.test("023 logs only bounded events and numeric data", () => {
  const rows: string[] = [];
  const info = console.info;
  try {
    console.info = (line) => rows.push(line);
    const trace = {
      supportId: "PRIVATE",
      source: "PRIVATE",
      stage: "PRIVATE",
      diagnostic: "PRIVATE",
      prompt: "PRIVATE",
      tokens: 42,
    };
    assistantMetric("PRIVATE", 12.4, { count: 1, generate: 0 }, trace);
    assistantMetric("REQUEST_LEDGER_LIMIT", 3, { count: 0, generate: 0 });
    assistantMaintenance("PRIVATE", 1);
    assistantMaintenance("DELETE_BATCH", 4);
    assistantMaintenance("CIRCUIT_OPEN", 1);
    assistantMaintenance("LEDGER_RECLAIM", 2);
  } finally {
    console.info = info;
  }
  const first = JSON.parse(rows[0]);
  if (
    rows.length !== 5 || rows.join("").includes("PRIVATE") ||
    first.tokens !== 42 || first.countRequests !== 1 ||
    first.generations !== 0 ||
    JSON.parse(rows[1]).outcome !== "REQUEST_LEDGER_LIMIT"
  ) throw Error("Unexpected metric fields");
});
