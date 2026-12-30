import { assertEquals, assertRejects } from "../_shared/asserts.ts";
import { AssistantLedger } from "../_shared/assistant-budget.ts";
import {
  fixtureDb,
  fixtureEnv,
  message,
  runtimeDoc,
} from "./assistant-test-fixtures.ts";
const now = new Date("2026-12-05T03:00:00Z");
Deno.test("assistant budgets: atomic reservation caps concurrent devices", async () => {
  const { fake, db } = fixtureDb(true);
  fake.seed("assistantRuntime/config", {
    ...runtimeDoc,
    caps: { ...runtimeDoc.caps, userTurns: 2 },
  });
  const ledger = new AssistantLedger(db, fixtureEnv, () => now);
  const messages = [message(), message(), message()];
  for (const request of messages) {
    await ledger.receive("a", request, request.requestId);
  }
  const results = await Promise.allSettled(
    messages.map((r) => ledger.reserve("a", r.requestId)),
  );
  assertEquals(results.filter((x) => x.status === "fulfilled").length, 2);
  assertEquals(fake.read("users/a/assistantUsage/20261205")?.reservedTurns, 2);
  assertEquals(fake.read("assistantBudgets/20261205")?.reservedTokens, 8960);
});
Deno.test("assistant budgets: count rejection releases undispatched reservation, not message rate", async () => {
  const { fake, db } = fixtureDb();
  const ledger = new AssistantLedger(db, fixtureEnv, () => now);
  const r = message();
  await ledger.receive("a", r, "digest");
  await ledger.reserve("a", r.requestId);
  await ledger.fail("a", r.requestId, "INVALID_MODEL_RESULT");
  assertEquals(fake.read("users/a/assistantUsage/20261205")?.reservedTokens, 0);
  assertEquals(fake.read("users/a/assistantUsage/20261205")?.usedTurns ?? 0, 0);
  assertEquals(
    fake.read("users/a/assistantControl/current")?.messagesInWindow,
    1,
  );
});
Deno.test("assistant budgets: unknown usage after dispatch charged once and old day preserved", async () => {
  const { fake, db } = fixtureDb();
  let clock = now;
  const ledger = new AssistantLedger(db, fixtureEnv, () => clock);
  const r = message();
  await ledger.receive("a", r, "digest");
  const reserved = await ledger.reserve("a", r.requestId);
  await ledger.markCounting("a", r.requestId, Number(reserved.fence));
  await ledger.counted("a", r.requestId, 100, Number(reserved.fence));
  await ledger.dispatch("a", r.requestId, Number(reserved.fence));
  clock = new Date("2026-12-05T17:00:01Z");
  await ledger.fail("a", r.requestId, "MODEL_TIMEOUT");
  await ledger.fail("a", r.requestId, "MODEL_TIMEOUT");
  const usage = fake.read("users/a/assistantUsage/20261205");
  assertEquals(usage?.usedTurns, 1);
  assertEquals(usage?.settledTokens, 484);
  assertEquals(fake.read("users/a/assistantUsage/20261206"), null);
  await assertRejects(() =>
    ledger.dispatch("a", r.requestId, Number(reserved.fence))
  );
});
Deno.test("assistant budgets: global cap shared by different users", async () => {
  const { fake, db } = fixtureDb(true);
  fake.seed("assistantRuntime/config", {
    ...runtimeDoc,
    caps: { ...runtimeDoc.caps, globalTurns: 1, globalTokens: 4480 },
  });
  const ledger = new AssistantLedger(db, fixtureEnv, () => now);
  const a = message(), b = message();
  await ledger.receive("a", a, "a");
  await ledger.receive("b", b, "b");
  const results = await Promise.allSettled([
    ledger.reserve("a", a.requestId),
    ledger.reserve("b", b.requestId),
  ]);
  assertEquals(results.filter((r) => r.status === "fulfilled").length, 1);
  assertEquals(fake.read("assistantBudgets/20261205")?.reservedTokens, 4480);
});
Deno.test("assistant budgets: generation and all-message rate windows separate", async () => {
  const { db } = fixtureDb();
  const ledger = new AssistantLedger(db, fixtureEnv, () => now);
  for (let i = 0; i < 5; i++) {
    const r = message();
    await ledger.receive("a", r, r.requestId);
    const x = await ledger.reserve("a", r.requestId);
    await ledger.markCounting("a", r.requestId, Number(x.fence));
    await ledger.counted("a", r.requestId, 10, Number(x.fence));
    await ledger.dispatch("a", r.requestId, Number(x.fence));
    await ledger.settle("a", r.requestId, { intent: "SEARCH", patch: {} }, 20);
  }
  const six = message();
  await ledger.receive("a", six, "six");
  await assertRejects(() => ledger.reserve("a", six.requestId));
  for (let i = 0; i < 4; i++) {
    const r = message();
    await ledger.receive("a", r, r.requestId);
    await ledger.finishFixed("a", r.requestId, {
      intent: "GUIDE",
      guideTopic: "HELP",
      patch: {},
    });
  }
  await assertRejects(() => ledger.receive("a", message(), "eleven"));
});

Deno.test("concurrent replay accepts a single digest, rejects a different payload and preserves reservations", async () => {
  const { fake, db } = fixtureDb(true);
  const ledger = new AssistantLedger(db, fixtureEnv, () => now);
  const r = message();
  const received = await Promise.all([
    ledger.receive("a", r, "digest"),
    ledger.receive("a", r, "digest"),
  ]);
  assertEquals(received.filter((x) => x.fresh).length, 1);
  await ledger.reserve("a", r.requestId);
  await assertRejects(
    () => ledger.receive("a", { ...r, text: "other" }, "different"),
    Error,
    "REQUEST_CONFLICT",
  );
  assertEquals(fake.read("users/a/assistantUsage/20261205")?.reservedTurns, 1);
  await ledger.fail("a", r.requestId, "MODEL_TIMEOUT");
  assertEquals(fake.read("assistantBudgets/20261205")?.reservedTokens, 0);
});

Deno.test("both daily token limits are checked before calling the model", async () => {
  for (
    const [path, settledTokens, expected] of [
      ["users/a/assistantUsage/20261205", 15521, "TOKEN_BUDGET_LIMIT"],
      ["assistantBudgets/20261205", 195521, "SERVICE_BUDGET_LIMIT"],
    ] as const
  ) {
    const { fake, db } = fixtureDb();
    fake.seed(path, { settledTokens });
    const ledger = new AssistantLedger(db, fixtureEnv, () => now);
    const request = message();
    await ledger.receive("a", request, "digest");
    await assertRejects(
      () => ledger.reserve("a", request.requestId),
      Error,
      expected,
    );
    assertEquals(fake.read(path)?.settledTokens, settledTokens);
    assertEquals(fake.read(path)?.reservedTokens ?? 0, 0);
  }
});
