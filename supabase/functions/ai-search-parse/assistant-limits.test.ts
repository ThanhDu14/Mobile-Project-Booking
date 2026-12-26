import { assertEquals, assertRejects } from "../_shared/asserts.ts";
import { AssistantLedger } from "../_shared/assistant-budget.ts";
import { AssistantError } from "../_shared/assistant-models.ts";
import { fixtureDb, fixtureEnv, message } from "./assistant-test-fixtures.ts";

Deno.test("023: three off-topic turns lock exactly five minutes across sessions, errors and unclear do not count", async () => {
  const { db, fake } = fixtureDb();
  let now = Date.parse("2026-12-05T03:00:00Z");
  const open = () => new AssistantLedger(db, fixtureEnv, () => new Date(now));
  async function complete(intent: "OFF_TOPIC" | "UNCLEAR" | "ERROR") {
    const ledger = open();
    const r = message();
    await ledger.receive("a", r, r.requestId);
    if (intent === "ERROR") {
      await ledger.fail("a", r.requestId, "MODEL_TIMEOUT");
    } else {
      await ledger.finishFixed("a", r.requestId, { intent, patch: {} });
    }
    return fake.read("users/a/assistantControl/current")?.streak;
  }
  assertEquals(await complete("OFF_TOPIC"), 1);
  assertEquals(await complete("UNCLEAR"), 1);
  assertEquals(await complete("ERROR"), 1);
  assertEquals(await complete("OFF_TOPIC"), 2);
  now += 299_999;
  assertEquals(await complete("OFF_TOPIC"), 3);
  assertEquals((await open().usage("a")).lockedUntil, now + 300_000);
  now += 299_999;
  await assertRejects(
    () => open().receive("a", message(), "blocked"),
    AssistantError,
    "OFF_TOPIC_LOCKED",
  );
  assertEquals((await open().receive("b", message(), "other")).fresh, true);
  now++;
  assertEquals(await complete("OFF_TOPIC"), 1);
});

Deno.test("023: at five minutes a new streak starts, a new conversation cannot reset usage or unlock another turn", async () => {
  const { db, fake } = fixtureDb();
  let now = Date.parse("2026-12-05T03:00:00Z");
  const open = () => new AssistantLedger(db, fixtureEnv, () => new Date(now));
  for (const offset of [0, 1, 299_999]) {
    now += offset;
    const r = message();
    await open().receive("a", r, r.requestId);
    await open().finishFixed("a", r.requestId, {
      intent: "OFF_TOPIC",
      patch: {},
    });
  }
  assertEquals(fake.read("users/a/assistantControl/current")?.streak, 1);
  const r = message();
  const ledger = open();
  await ledger.receive("a", r, r.requestId);
  const fence = Number((await ledger.reserve("a", r.requestId)).fence);
  await ledger.markCounting("a", r.requestId, fence);
  await ledger.counted("a", r.requestId, 10, fence);
  await ledger.dispatch("a", r.requestId, fence);
  await ledger.settle("a", r.requestId, { intent: "OFF_TOPIC", patch: {} }, 15);
  await open().settle("a", r.requestId, { intent: "OFF_TOPIC", patch: {} }, 15);
  const next = message();
  await open().receive("a", next, next.requestId);
  assertEquals(fake.read("users/a/assistantControl/current")?.streak, 2);
  for (let i = 0; i < 2; i++) {
    const usage = await open().usage("a");
    assertEquals([usage.turnsUsed, usage.tokensUsed], [1, 15]);
  }
  assertEquals((await open().usage("b")).turnsUsed, 0);
});
