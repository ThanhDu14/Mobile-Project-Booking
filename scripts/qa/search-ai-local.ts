// HTTP probe using real 022 handler, Firebase Emulator and a deterministic provider.
import { requireUser } from "../../supabase/functions/_shared/auth.ts";
import * as db from "../../supabase/functions/_shared/firestore.ts";
import { emulatorToken } from "../../supabase/functions/_shared/testing.ts";
import {
  type AiSearchDeps,
  handleAiSearch,
} from "../../supabase/functions/ai-search-parse/handler.ts";
import { assertEquals } from "jsr:@std/assert@1";

for (const host of ["FIREBASE_AUTH_EMULATOR_HOST", "FIRESTORE_EMULATOR_HOST"]) {
  if (
    !/^127[.]0[.]0[.]1:[0-9]+$/.test(Deno.env.get(host) ?? "") ||
    db.projectId() !== "demo-smashnow"
  ) throw Error("Emulator only");
}
const uid = crypto.randomUUID();
const token = emulatorToken({ sub: uid, user_id: uid, appRole: "PLAYER" });
await db.commit([db.createWrite("users/" + uid, { accountStatus: "ACTIVE" })]);
let calls = 0;
// Keep the probe isolated even if other local tests are recording metrics.
const metricPaths: string[] = [];
const deps: AiSearchDeps = {
  db: {
    ...db,
    async commit(writes, transaction) {
      await db.commit(writes, transaction);
      for (const write of writes) {
        const path = write.update?.name.split("/documents/")[1];
        if (path?.startsWith("aiMetrics/")) metricPaths.push(path);
      }
    },
  },
  authenticate: requireUser,
  now: () => new Date("2026-10-05T09:00:00Z"),
  providers: [{
    name: "gemini",
    generate: (_prompt, input) => {
      calls++;
      if (/0912[ .-]*345[ .-]*678/.test(input)) throw Error("Contact leaked");
      if (calls === 1 && !JSON.parse(input).query.includes("[phone]")) {
        throw Error("Missing phone redaction");
      }
      return Promise.resolve(
        input.includes("kể chuyện") ? { intent: "off_topic" } : {
          intent: "search",
          dayKind: "TOMORROW",
          partOfDay: "EVENING",
          priceMax: 100000,
        },
      );
    },
  }],
};
const server = Deno.serve({
  hostname: "127.0.0.1",
  port: 0,
  onListen: () => {},
}, (req) => handleAiSearch(req, deps));
const ask = (body: object, auth = true) =>
  fetch(
    "http://127.0.0.1:" + server.addr.port + "/functions/v1/ai-search-parse",
    {
      method: "POST",
      headers: auth ? { Authorization: "Bearer " + token } : {},
      body: JSON.stringify(body),
    },
  );
try {
  assertEquals((await ask({ warmup: true })).status, 204);
  const guest = await ask({ query: "tìm sân" }, false);
  assertEquals(guest.status, 401);
  await guest.body?.cancel();
  const request = "tối mai sân q10 dưới 100k, sđt mình 0912 345 678 " + uid;
  const result = await (await ask({ query: request })).json();
  assertEquals(result.result.intent, "search");
  assertEquals(result.result.filter.date, "20261006");
  assertEquals(result.usage.used, 1);
  const cached = await (await ask({
    query: "   " + request.replace("0912 345 678", "0912345678").toUpperCase(),
  })).json();
  assertEquals(cached.cached, true);
  assertEquals(cached.usage.used, 1);
  const other = await (await ask({ query: "kể chuyện " + uid })).json();
  assertEquals(other.result.intent, "off_topic");
  assertEquals(calls, 2);
  const metrics = await Promise.all(metricPaths.map((path) => db.get(path)));
  assertEquals(metrics.map((m) => m?.outcome), ["PARSED", "CACHED", "PARSED"]);
  assertEquals(metrics[0]?.piiDetected, true);
  for (const metric of metrics) {
    const raw = JSON.stringify(metric);
    assertEquals(/0912[ .-]*345[ .-]*678/.test(raw), false);
    assertEquals(raw.includes(uid), false);
    assertEquals(raw.toLowerCase().includes("sđt mình"), false);
    assertEquals(Object.hasOwn(metric!, "query"), false);
  }
  console.log(
    "PASS 022 local HTTP warmup, guest, search, masked cache hit, K27 metrics, off-topic",
  );
} finally {
  await server.shutdown();
  await db.commit([
    db.deleteWrite("users/" + uid + "/aiUsage/20261005", false),
    db.deleteWrite("users/" + uid, false),
    ...metricPaths.map((path) => db.deleteWrite(path, false)),
  ]);
}
