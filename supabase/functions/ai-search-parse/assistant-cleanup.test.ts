import { assertEquals } from "jsr:@std/assert@1";
import { reclaimStuckAssistantRequests } from "../_shared/assistant-cleanup.ts";
import { fixtureDb, fixtureEnv } from "./assistant-test-fixtures.ts";

Deno.test("assistant cleanup: a stuck reservation is refunded once; dispatched and live requests are untouched, expired ones are deleted", async () => {
  const { fake, db } = fixtureDb();
  const now = new Date("2026-12-05T03:00:00Z");
  const reserved = { reservedTurns: 1, reservedTokens: 4480 };
  fake.seed("users/a/assistantUsage/20261205", reserved);
  fake.seed("assistantBudgets/20261205", reserved);
  const row = (state: string, ageMs: number) => ({
    state, deadline: now.getTime() - ageMs, dateKey: "20261205", fence: 1,
    reservedTokens: state === "DISPATCHED" ? 0 : 4480, conversationId: "c", contextRevision: 1,
  });
  fake.seed("users/a/assistantRequests/stuck", row("RESERVED", 120_000));
  fake.seed("users/a/assistantRequests/dispatched", row("DISPATCHED", 120_000));
  fake.seed("users/a/assistantRequests/live", row("RESERVED", 1_000));
  fake.seed("users/a/assistantRequests/old", {
    ...row("REPLIED", 8 * 86400000), expiresAt: new Date(now.getTime() - 86400000),
  });
  fake.seed("users/a/assistantRequests/fresh", {
    ...row("REPLIED", 1_000), expiresAt: new Date(now.getTime() + 86400000),
  });

  assertEquals(await reclaimStuckAssistantRequests(db, now, fixtureEnv), 1);
  assertEquals(fake.read("users/a/assistantRequests/stuck")?.state, "REJECTED_PRE_DISPATCH");
  assertEquals(fake.read("users/a/assistantRequests/dispatched")?.state, "DISPATCHED");
  assertEquals(fake.read("users/a/assistantRequests/live")?.state, "RESERVED");
  // Retention: past expiresAt is deleted, the rest stays.
  assertEquals(fake.read("users/a/assistantRequests/old"), null);
  assertEquals(fake.read("users/a/assistantRequests/fresh")?.state, "REPLIED");
  for (const path of ["users/a/assistantUsage/20261205", "assistantBudgets/20261205"]) {
    assertEquals([fake.read(path)?.reservedTurns, fake.read(path)?.reservedTokens], [0, 0]);
  }
  // A second sweep finds nothing left to refund.
  assertEquals(await reclaimStuckAssistantRequests(db, now, fixtureEnv), 0);
});
