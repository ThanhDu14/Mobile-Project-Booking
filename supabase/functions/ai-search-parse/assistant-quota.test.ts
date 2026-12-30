import { assertEquals, assertRejects } from "../_shared/asserts.ts";
import { fixtureDb, fixtureEnv, message } from "./assistant-test-fixtures.ts";
import { type AssistantDeps, handleAssistant } from "./assistant-handler.ts";
import { classifyHttp, ProviderFailure } from "./assistant-failure.ts";
import { chooseSlot, markExhausted } from "./assistant-quota.ts";

Deno.test("daily Gemini quota requires a structured daily violation, not just a 429", () => {
  const quota = (id: string, reason?: string) =>
    classifyHttp(429, {
      error: {
        status: "RESOURCE_EXHAUSTED",
        details: [
          {
            "@type": "type.googleapis.com/google.rpc.QuotaFailure",
            violations: [{ quotaId: id }],
          },
          ...(reason ? [{ reason }] : []),
        ],
      },
    });
  assertEquals(
    quota("GenerateRequestsPerDayPerProjectPerModel-FreeTier"),
    "DAILY_QUOTA",
  );
  assertEquals(quota("GenerateRequestsPerMinutePerProjectPerModel"), "UNKNOWN");
  assertEquals(
    quota("GenerateRequestsPerDayPerProjectPerModel", "API_KEY_INVALID"),
    "UNKNOWN",
  );
  assertEquals(
    classifyHttp(429, { error: { message: "daily quota" } }),
    "UNKNOWN",
  );
});

Deno.test("the alternate slot is selected only for subsequent requests until midnight Pacific", async () => {
  const { db } = fixtureDb(true);
  const now = new Date("2026-12-13T07:59:55Z");
  const slots = ["first", "second"] as const;
  assertEquals(await chooseSlot(db, slots, now), "primary");
  await markExhausted(db, "primary", now);
  assertEquals(await chooseSlot(db, slots, now), "backup");
  await assertRejects(() => chooseSlot(db, ["same", "same"], now));
  await assertRejects(() => chooseSlot(db, ["first", ""], now));
  await markExhausted(db, "backup", now);
  await assertRejects(() => chooseSlot(db, slots, now));
  assertEquals(
    await chooseSlot(db, slots, new Date("2026-12-13T08:00:00Z")),
    "primary",
  );
});

Deno.test("023 quota failover does not resend, double-charge, or fall back on ordinary throttling", async () => {
  for (
    const diagnostic of [
      "DAILY_QUOTA",
      "RATE",
      "UNKNOWN",
      "SERVICE_DOWN",
      "PROVIDER_QUOTA",
    ]
  ) {
    const { db, fake } = fixtureDb();
    const calls: string[] = [];
    const deps: AssistantDeps = {
      db,
      env: fixtureEnv,
      secret: "a".repeat(36),
      now: () => new Date("2026-12-13T09:30:00Z"),
      authenticate: () =>
        Promise.resolve({ uid: "player", authScope: "PLAYER" }),
      keys: ["first", "second"],
      provider: (_cfg, _deadline, slot) => ({
        count: () =>
          Promise.try(() => {
            calls.push("count-" + slot);
            return 100;
          }),
        generate: () =>
          Promise.try(() => {
            calls.push("gen-" + slot);
            if (calls.length === 2) {
              throw new ProviderFailure(
                "GENERATE",
                diagnostic,
                diagnostic === "SERVICE_DOWN" ? 503 : 429,
              );
            }
            return {
              output: { intent: "SEARCH", patch: { sort: "RATING" } },
              usage: 120,
              finishReason: "STOP",
            };
          }),
      }),
    };
    const send = (body: unknown) =>
      handleAssistant(
        new Request("http://local", {
          method: "POST",
          headers: { "X-Assistant-Version": "2" },
        }),
        body,
        deps,
      );
    const first = message();
    assertEquals((await (await send(first)).json()).error.source, "FAILED");
    await (await send(first)).text();
    assertEquals(calls, ["count-primary", "gen-primary"]);
    assertEquals(
      fake.read("users/player/assistantUsage/20261213")?.usedTurns,
      1,
    );
    assertEquals((await send(message())).status, 200);
    const selected = diagnostic === "DAILY_QUOTA" ? "backup" : "primary";
    assertEquals(calls.slice(2), ["count-" + selected, "gen-" + selected]);
    assertEquals(
      fake.read("users/player/assistantUsage/20261213")?.usedTurns,
      2,
    );
  }
});

Deno.test("both slots exhausted at COUNT stop before billing and recover on a new provider day", async () => {
  const { db, fake } = fixtureDb();
  let now = new Date("2026-12-13T07:58:00Z");
  const calls: string[] = [];
  const deps: AssistantDeps = {
    db,
    env: fixtureEnv,
    secret: "a".repeat(36),
    now: () => now,
    authenticate: () => Promise.resolve({ uid: "player", authScope: "PLAYER" }),
    keys: ["first", "second"],
    provider: (_config, _deadline, slot) => ({
      count: () =>
        Promise.try(() => {
          calls.push(String(slot));
          throw new ProviderFailure("COUNT", "DAILY_QUOTA", 429);
        }),
      generate: () => Promise.reject(Error("unexpected generation")),
    }),
  };
  const send = async () => {
    const r = await handleAssistant(
      new Request("http://local", {
        method: "POST",
        headers: { "X-Assistant-Version": "2" },
      }),
      message(),
      deps,
    );
    return (await r.json()).error.reason;
  };
  assertEquals(await send(), "BUSY");
  assertEquals(await send(), "SERVICE_LIMIT");
  assertEquals(await send(), "SERVICE_LIMIT");
  assertEquals(calls, ["primary", "backup"]);
  assertEquals(
    fake.read("users/player/assistantUsage/20261213")?.usedTurns ?? 0,
    0,
  );
  assertEquals(
    fake.read("users/player/assistantUsage/20261213")?.reservedTurns ?? 0,
    0,
  );
  now = new Date("2026-12-13T08:01:00Z");
  assertEquals(await send(), "BUSY");
  assertEquals(calls, ["primary", "backup", "primary"]);
});
