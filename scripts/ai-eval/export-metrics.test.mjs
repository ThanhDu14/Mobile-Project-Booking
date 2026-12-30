import { test } from "node:test";
import assert from "node:assert/strict";
import { createRequire } from "node:module";
import { execFileSync } from "node:child_process";
import { mkdtemp, readFile, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";

const require = createRequire(new URL("../seed/package.json", import.meta.url));
const { initializeApp, deleteApp } = require("firebase-admin/app");
const { getFirestore } = require("firebase-admin/firestore");

test("022 export includes both boundaries, handles absent fields, excludes identifiers and arbitrary input", async () => {
  assert.match(
    process.env.FIRESTORE_EMULATOR_HOST ?? "",
    /^127[.]0[.]0[.]1:[0-9]+$/,
  );
  const folder = await mkdtemp(join(tmpdir(), "metrics022-"));
  const app = initializeApp({ projectId: "demo-smashnow" });
  const db = getFirestore(app);
  const collection = db.collection("aiMetrics");
  const refs = [];
  try {
    for (
      const [day, outcome, latencyMs] of [["20011001", "PARSED", 100], [
        "20011002",
        "CACHED",
        20,
      ], ["20011003", "ERROR", 500]]
    ) {
      refs.push(
        await collection.add({
          day,
          outcome,
          latencyMs,
          intent: "search",
          uid: "private",
          query: "private",
          dropped: ["INVALID_PRICE", "=private"],
          fallbackUsed: false,
          ...(outcome === "PARSED"
            ? { inputTokens: 50, outputTokens: 15 }
            : {}),
        }),
      );
    }
    execFileSync(process.execPath, [
      fileURLToPath(new URL("./export-metrics.mjs", import.meta.url)),
      "--emulator",
      "--from=20011001",
      "--to=20011002",
      "--out=" + folder,
    ]);
    const csv = await readFile(join(folder, "metrics.csv"), "utf8");
    const summary = await readFile(join(folder, "summary.md"), "utf8");
    assert.equal(csv.trim().split("\n").length, 3);
    assert.doesNotMatch(csv + summary, /private|20011003/);
    assert.match(summary, /50\.0%/);
    assert.match(summary, /20\/100/);
    assert.match(summary, /Token trung bình 65/);
    assert.match(summary, /LLM p50\/p90 \(ms\) N\/A/);
  } finally {
    await Promise.all(refs.map((ref) => ref.delete()));
    await deleteApp(app);
    await rm(folder, { recursive: true, force: true });
  }
});
