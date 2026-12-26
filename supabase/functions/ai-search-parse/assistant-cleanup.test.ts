import { assertEquals, assertRejects } from "../_shared/asserts.ts";
import { AssistantLedger } from "../_shared/assistant-budget.ts";
import { reclaimStuckAssistantRequests } from "../_shared/assistant-cleanup.ts";
import { fixtureDb, fixtureEnv, message } from "./assistant-test-fixtures.ts";

Deno.test("assistant cleanup: a stuck reservation is refunded once; dispatched and live requests are untouched, expired ones are deleted", async () => {
  const { fake, db } = fixtureDb();
  const now = new Date("2026-12-05T03:00:00Z");
  const reserved = { reservedTurns: 1, reservedTokens: 4480 };
  fake.seed("users/a/assistantUsage/20261205", reserved);
  fake.seed("assistantBudgets/20261205", reserved);
  const row = (state: string, ageMs: number) => ({
    state,
    deadline: now.getTime() - ageMs,
    dateKey: "20261205",
    fence: 1,
    reservedTokens: state === "DISPATCHED" ? 0 : 4480,
    conversationId: "c",
    contextRevision: 1,
  });
  fake.seed("users/a/assistantRequests/stuck", row("RESERVED", 120_000));
  fake.seed("users/a/assistantRequests/dispatched", row("DISPATCHED", 120_000));
  fake.seed("users/a/assistantRequests/live", row("RESERVED", 1_000));
  fake.seed("users/a/assistantRequests/old", {
    ...row("REPLIED", 8 * 86400000),
    expiresAt: new Date(now.getTime() - 86400000),
  });
  fake.seed("users/a/assistantRequests/fresh", {
    ...row("REPLIED", 1_000),
    expiresAt: new Date(now.getTime() + 86400000),
  });

  assertEquals(await reclaimStuckAssistantRequests(db, now, fixtureEnv), 1);
  assertEquals(
    fake.read("users/a/assistantRequests/stuck")?.state,
    "REJECTED_PRE_DISPATCH",
  );
  assertEquals(
    fake.read("users/a/assistantRequests/dispatched")?.state,
    "DISPATCHED",
  );
  assertEquals(fake.read("users/a/assistantRequests/live")?.state, "RESERVED");
  // Retention: past expiresAt is deleted, the rest stays.
  assertEquals(fake.read("users/a/assistantRequests/old"), null);
  assertEquals(fake.read("users/a/assistantRequests/fresh")?.state, "REPLIED");
  for (
    const path of [
      "users/a/assistantUsage/20261205",
      "assistantBudgets/20261205",
    ]
  ) {
    assertEquals([
      fake.read(path)?.reservedTurns,
      fake.read(path)?.reservedTokens,
    ], [0, 0]);
  }
  // A second sweep finds nothing left to refund.
  assertEquals(await reclaimStuckAssistantRequests(db, now, fixtureEnv), 0);
});

Deno.test("023: sweeping COUNTING fences late workers while expired DISPATCHED keeps its charge", async () => {
  const { db, fake } = fixtureDb();
  let now = new Date("2026-12-05T03:00:00Z");
  const ledger = new AssistantLedger(db, fixtureEnv, () => now);
  const a = message(), b = message();
  async function counting(uid: string, r: ReturnType<typeof message>) {
    await ledger.receive(uid, r, r.requestId);
    const fence = Number((await ledger.reserve(uid, r.requestId)).fence);
    await ledger.markCounting(uid, r.requestId, fence);
    return fence;
  }
  const late = await counting("a", a);
  const sent = await counting("b", b);
  await ledger.counted("b", b.requestId, 100, sent);
  await ledger.dispatch("b", b.requestId, sent);
  const path = "users/a/assistantRequests/" + a.requestId;
  assertEquals(fake.read(path)?.state, "COUNTING");
  now = new Date(+now + 120_000);
  assertEquals(await reclaimStuckAssistantRequests(db, now, fixtureEnv), 1);
  assertEquals(fake.read(path)?.fence, late + 1);
  await assertRejects(() => ledger.counted("a", a.requestId, 100, late));
  await assertRejects(() => ledger.dispatch("a", a.requestId, late));
  assertEquals(await reclaimStuckAssistantRequests(db, now, fixtureEnv), 0);
  const released = await ledger.usage("a");
  assertEquals([
    released.turnsUsed,
    released.reservedTurns,
    released.reservedTokens,
  ], [0, 0, 0]);
  assertEquals(
    fake.read("users/b/assistantRequests/" + b.requestId)?.state,
    "DISPATCHED",
  );
  await ledger.fail("b", b.requestId, "MODEL_TIMEOUT", null);
  const charged = await ledger.usage("b");
  assertEquals([charged.turnsUsed, charged.tokensUsed], [1, 484]);
  now = new Date(+now + 8 * 86_400_000);
  await reclaimStuckAssistantRequests(db, now, fixtureEnv);
  assertEquals(fake.read("users/b/assistantRequests/" + b.requestId), null);
  const budget = fake.read("assistantBudgets/20261205");
  assertEquals([
    budget?.reservedTokens,
    budget?.usedTurns,
    budget?.settledTokens,
  ], [0, 1, 484]);
});
