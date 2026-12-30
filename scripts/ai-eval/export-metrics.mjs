// Read-only 022 metrics. Reuse scripts/seed dependencies, never export free text or document ids.
import { createRequire } from "node:module";
import { mkdir, writeFile } from "node:fs/promises";
import { join } from "node:path";
import { parseArgs } from "node:util";

const require = createRequire(new URL("../seed/package.json", import.meta.url));
const { initializeApp, deleteApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");
const { values: { project, from, to, out, emulator } } = parseArgs({
  options: {
    project: { type: "string" },
    from: { type: "string" },
    to: { type: "string" },
    out: { type: "string" },
    emulator: { type: "boolean" },
  },
});
function valid(day) {
  if (!/^[0-9]{8}$/.test(day)) return false;
  const date = new Date(
    day.slice(0, 4) + "-" + day.slice(4, 6) + "-" + day.slice(6) + "T00:00:00Z",
  );
  return Number.isFinite(+date) &&
    date.toISOString().slice(0, 10).replaceAll("-", "") === day;
}
if (
  !out || !valid(from) || !valid(to) || from > to || (!project && !emulator)
) {
  throw Error(
    "Expected --from=YYYYMMDD --to=YYYYMMDD --out=DIR --project=ID or --emulator",
  );
}
if (emulator) {
  process.env.FIRESTORE_EMULATOR_HOST ??= "127.0.0.1:8080";
  if (
    !/^127[.]0[.]0[.]1:[0-9]{1,5}$/.test(process.env.FIRESTORE_EMULATOR_HOST) ||
    (project && !project.startsWith("demo-"))
  ) throw Error("Local demo project required");
} else if (process.env.FIRESTORE_EMULATOR_HOST) {
  throw Error("Specify --emulator explicitly");
}

const number = (v) => Number.isSafeInteger(v) && v >= 0 ? v : "";
const bool = (v) => typeof v === "boolean" ? v : "";
const label = (v) =>
  typeof v === "string" && /^[A-Z_]{1,48}$/.test(v) ? v : "OTHER";
function sanitize(d) {
  const reasons = d.dropped ?? d.droppedFields;
  const total = d.totalTokens ??
    (number(d.inputTokens) !== "" && number(d.outputTokens) !== ""
      ? d.inputTokens + d.outputTokens
      : undefined);
  return {
    day: typeof d.day === "string" && valid(d.day) ? d.day : "",
    outcome: label(d.outcome),
    intent: ["search", "unclear", "faq", "off_topic"].includes(d.intent)
      ? d.intent
      : "",
    latencyMs: number(d.latencyMs),
    llmLatencyMs: number(d.llmLatencyMs),
    fallbackUsed: bool(d.fallbackUsed),
    schemaValid: bool(d.schemaValid),
    tokens: number(total),
    refundFailed: bool(d.refundFailed),
    dropped: Array.isArray(reasons) ? reasons.map(label).join("|") : "",
  };
}
const app = initializeApp({ projectId: project ?? "demo-smashnow" });
const rows = [];
try {
  const stream = getFirestore(app).collection("aiMetrics").where(
    "day",
    ">=",
    from,
  ).where("day", "<=", to)
    .select(
      ...Object.keys(sanitize({})),
      "totalTokens",
      "inputTokens",
      "outputTokens",
      "droppedFields",
    ).stream();
  for await (const snap of stream) rows.push(sanitize(snap.data()));
} finally {
  await deleteApp(app);
}

const ratio = (n, d) => d ? (100 * n / d).toFixed(1) + "%" : "N/A";
const counts = (list) =>
  [...new Set(list)].map((k) => k + " " + list.filter((x) => x === k).length)
    .join(", ") || "N/A";
const values = (key) => rows.map((r) => r[key]).filter((x) => x !== "");
const count = (key) => values(key).filter(Boolean).length;
const pct = (key) => {
  const arr = values(key).sort((a, b) => a - b);
  return arr.length
    ? [0.5, 0.9].map((p) => arr[Math.ceil(arr.length * p) - 1]).join("/")
    : "N/A";
};
const tokens = values("tokens");
const intents = values("intent");
const summary = [
  "# aiMetrics " + from + " – " + to,
  "",
  "Tổng " + rows.length,
  "Kết quả " + counts(values("outcome")),
  ...[...new Set(intents)].map((k) =>
    k + " " + ratio(intents.filter((x) => x === k).length, intents.length)
  ),
  "Schema hợp lệ " + ratio(count("schemaValid"), values("schemaValid").length),
  "Cache trúng trên lượt phân tích thành công " +
  ratio(
    rows.filter((r) => r.outcome === "CACHED").length,
    rows.filter((r) => ["CACHED", "PARSED"].includes(r.outcome)).length,
  ),
  "Lý do bỏ " + counts(values("dropped").flatMap((x) => x.split("|"))),
  "p50/p90 (ms) " + pct("latencyMs"),
  "LLM p50/p90 (ms) " + pct("llmLatencyMs"),
  "Token trung bình " +
  (tokens.length ? tokens.reduce((a, b) => a + b, 0) / tokens.length : "N/A"),
  ...["fallbackUsed", "refundFailed"].map((k) =>
    k + " " + (values(k).length ? count(k) : "N/A")
  ),
];
await mkdir(out, { recursive: true });
const csv = [Object.keys(sanitize({})), ...rows.map(Object.values)].map((row) =>
  row.join(",")
).join("\n");
await writeFile(join(out, "metrics.csv"), csv + "\n");
await writeFile(join(out, "summary.md"), summary.join("\n\n") + "\n");
