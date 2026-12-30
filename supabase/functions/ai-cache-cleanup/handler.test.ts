// deno-lint-ignore no-import-prefix
import { assertEquals } from "jsr:@std/assert@1";
import { cleanup, handleCleanup } from "./handler.ts";
import * as db from "../_shared/firestore.ts";

Deno.test("022 cleanup fails closed without matching cron secret", async () => {
  const req = (method: string, token: string) =>
    new Request("http://localhost", {
      method,
      headers: { "x-cron-secret": token },
    });
  let calls = 0;
  const run = () => {
    calls++;
    return Promise.resolve({ aiUsage: 1 });
  };
  for (
    const [method, secret, key, status] of [
      ["GET", "ok", "ok", 405],
      ["POST", "", "", 401],
      ["POST", "ok", "bad", 401],
      ["POST", "ok", "ok", 200],
    ] as const
  ) {
    assertEquals(
      (await handleCleanup(req(method, key), secret, run)).status,
      status,
    );
  }
  assertEquals(calls, 1);
});
Deno.test({
  name:
    "022 cleanup 301 expired cache rows, TTL boundaries, users and unrelated scopes",
  ignore: !Deno.env.get("FIRESTORE_EMULATOR_HOST"),
  async fn() {
    if (
      !/^127[.]0[.]0[.]1:[0-9]+$/.test(
        Deno.env.get("FIRESTORE_EMULATOR_HOST")!,
      ) || !db.projectId().startsWith("demo-")
    ) throw Error("Emulator only");
    const now = new Date("2001-01-02T00:00:00Z"), before = new Date(+now - 1);
    const root = crypto.randomUUID();
    const expired = [
      ...Array.from({ length: 301 }, (_, i) => "aiSearchCache/" + root + i),
      "users/" + root + "/aiUsage/20010101",
      "aiMetrics/" + root,
    ];
    const keep = [
      "aiSearchCache/" + root,
      "aiMetrics/" + root + "future",
      "other/" + root + "/aiUsage/old",
      "users/" + root + "/assistantRequests/old",
    ];
    await db.commit([
      ...expired.map((path) => db.createWrite(path, { expiresAt: before })),
      ...keep.map((path, i) =>
        db.createWrite(path, {
          expiresAt: i === 0 ? now : i === 1 ? new Date(+now + 1) : before,
        })
      ),
    ]);
    try {
      assertEquals(await cleanup(now), {
        aiUsage: 1,
        aiMetrics: 1,
        aiSearchCache: 301,
      });
      assertEquals(await cleanup(now), {
        aiUsage: 0,
        aiMetrics: 0,
        aiSearchCache: 0,
      });
      for (const path of keep) assertEquals(!!await db.get(path), true);
      for (const path of expired.slice(-3)) {
        assertEquals(await db.get(path), null);
      }
    } finally {
      await db.commit(
        [...keep, ...expired].map((path) => db.deleteWrite(path, false)),
      );
    }
  },
});
