import { assertEquals, assertRejects } from "../_shared/asserts.ts";
import { AssistantLedger } from "../_shared/assistant-budget.ts";
import {
  fixtureDb,
  fixtureEnv,
  message,
  runtimeDoc,
} from "./assistant-test-fixtures.ts";
Deno.test("assistant ledger: retry same request is idempotent, different payload conflicts", async () => {
  const { db } = fixtureDb();
  const ledger = new AssistantLedger(
    db,
    fixtureEnv,
    () => new Date("2026-12-05T03:00:00Z"),
  );
  const r = message();
  assertEquals((await ledger.receive("a", r, "original")).fresh, true);
  assertEquals((await ledger.receive("a", r, "original")).fresh, false);
  await assertRejects(() =>
    ledger.receive("a", { ...r, contextRevision: 2 }, "other")
  );
});
Deno.test("assistant ledger: late count cannot dispatch after reclaimed fence or config change", async () => {
  const { db, fake } = fixtureDb();
  let now = new Date("2026-12-05T03:00:00Z");
  const ledger = new AssistantLedger(db, fixtureEnv, () => now);
  const a = message();
  await ledger.receive("a", a, "one");
  const reserve = await ledger.reserve("a", a.requestId);
  now = new Date(now.getTime() + 20000);
  await ledger.reclaim("a", a.requestId);
  await assertRejects(() =>
    ledger.counted("a", a.requestId, 10, Number(reserve.fence))
  );
  const b = message();
  await ledger.receive("a", b, "two");
  const reserve2 = await ledger.reserve("a", b.requestId);
  await ledger.markCounting("a", b.requestId, Number(reserve2.fence));
  await ledger.counted("a", b.requestId, 10, Number(reserve2.fence));
  fake.seed("assistantRuntime/config", { ...runtimeDoc, enabled: false });
  await assertRejects(() =>
    ledger.dispatch("a", b.requestId, Number(reserve2.fence))
  );
});
Deno.test("assistant off-topic: fixed and generated outcomes counted exactly once", async () => {
  const { fake, db } = fixtureDb();
  const ledger = new AssistantLedger(
    db,
    fixtureEnv,
    () => new Date("2026-12-05T03:00:00Z"),
  );
  for (let i = 0; i < 3; i++) {
    const r = message();
    await ledger.receive("a", r, r.requestId);
    if (i === 1) {
      const x = await ledger.reserve("a", r.requestId);
      await ledger.markCounting("a", r.requestId, Number(x.fence));
      await ledger.counted("a", r.requestId, 10, Number(x.fence));
      await ledger.dispatch("a", r.requestId, Number(x.fence));
      await ledger.settle(
        "a",
        r.requestId,
        { intent: "OFF_TOPIC", patch: {} },
        15,
      );
    } else {await ledger.finishFixed("a", r.requestId, {
        intent: "OFF_TOPIC",
        patch: {},
      });}
    await ledger.finishFixed("a", r.requestId, {
      intent: "OFF_TOPIC",
      patch: {},
    });
  }
  assertEquals(fake.read("users/a/assistantControl/current")?.streak, 3);
  await assertRejects(() => ledger.receive("a", message(), "blocked"));
});
