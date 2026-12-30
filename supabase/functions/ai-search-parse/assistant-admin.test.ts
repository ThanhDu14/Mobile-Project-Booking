import { assert, assertEquals } from "../_shared/asserts.ts";
import { type AdminDeps, handleAssistantAdmin } from "./assistant-admin.ts";
import { fixtureDb } from "./assistant-test-fixtures.ts";

function setup() {
  const { fake, db } = fixtureDb();
  let calls = 0;
  const deps: AdminDeps = {
    db,
    operatorKey: "test-operator-token",
    env: { AI_CHAT_ENABLED: "true", AI_CHAT_MODEL: "gemini-3.5-flash-lite" },
    now: () => new Date("2026-12-05T03:00:00Z"),
    probe: () =>
      Promise.try(() => {
        calls++;
        return {
          modelVersion: "gemini-3.5-flash-lite",
          counted: 1000,
          used: 1100,
        };
      }),
  };
  const send = (mode: string, token = deps.operatorKey) =>
    handleAssistantAdmin(
      new Request("http://local", {
        method: "POST",
        headers: { authorization: `Bearer ${token}` },
      }),
      { action: "ASSISTANT_ADMIN", mode },
      deps,
    );
  return { deps, fake, send, calls: () => calls };
}
Deno.test("assistant operator: normal user cannot read/configure model or consume probe tokens", async () => {
  const h = setup();
  for (const token of ["", "firebase-user-token", "supabase-anon-key"]) {
    const response = await h.send("CHECK_ENABLE", token);
    assertEquals(response.status, 401);
    await response.body?.cancel();
  }
  assertEquals(h.calls(), 0);
  assertEquals(
    h.fake.read("assistantRuntime/config")?.approvedModelId,
    "fake-model",
  );
});
Deno.test("assistant operator: enables only a verified bounded model and status never calls Gemini", async () => {
  const h = setup();
  const response = await h.send("CHECK_ENABLE");
  assertEquals(response.status, 200);
  const body = await response.json();
  assertEquals(body.enabled, true);
  assertEquals(
    h.fake.read("assistantRuntime/config")?.approvedModelId,
    "gemini-3.5-flash-lite",
  );
  const status = await h.send("STATUS");
  await status.body?.cancel();
  assertEquals(h.calls(), 1);
  const again = await h.send("CHECK_ENABLE");
  assertEquals(again.status, 429);
  await again.body?.cancel();
  const disabled = await h.send("DISABLE");
  assertEquals((await disabled.json()).enabled, false);
});
Deno.test("assistant operator: failed provider probe cannot leave model enabled or reveal key/errors", async () => {
  const h = setup();
  h.deps.probe = () => Promise.reject(Error("secret-key-value"));
  const response = await h.send("CHECK_ENABLE");
  assertEquals(response.status, 503);
  const text = await response.text();
  assert(!text.includes("secret-key-value"));
  assertEquals(h.fake.read("assistantRuntime/config")?.enabled, false);
});
Deno.test("assistant operator: concurrent disable wins over a late capability success", async () => {
  const h = setup();
  let release!: () => void, entered!: () => void;
  const waiting = new Promise<void>((resolve) => {
    release = resolve;
  });
  const started = new Promise<void>((resolve) => {
    entered = resolve;
  });
  h.deps.probe = async () => {
    entered();
    await waiting;
    return { modelVersion: "gemini-3.5-flash-lite", counted: 1000, used: 1100 };
  };
  const checking = h.send("CHECK_ENABLE");
  await started;
  const disabled = await h.send("DISABLE");
  await disabled.body?.cancel();
  release();
  const late = await checking;
  assertEquals(late.status, 409);
  await late.body?.cancel();
  assertEquals(h.fake.read("assistantRuntime/config")?.enabled, false);
});
Deno.test("assistant operator: flow diagnostic is fixed, authenticated, throttled and never changes enablement", async () => {
  const h = setup();
  let calls = 0;
  h.deps.flow = () =>
    Promise.try(() => {
      calls++;
      return { status: 200, outcome: "GROUNDED" };
    });
  const unauthorized = await h.send("CHECK_FLOW", "firebase-user-token");
  assertEquals(unauthorized.status, 401);
  await unauthorized.body?.cancel();
  const injected = await handleAssistantAdmin(
    new Request("http://local", {
      method: "POST",
      headers: { authorization: `Bearer ${h.deps.operatorKey}` },
    }),
    {
      action: "ASSISTANT_ADMIN",
      mode: "CHECK_FLOW",
      text: "arbitrary query",
      uid: "victim",
    },
    h.deps,
  );
  assertEquals(injected.status, 400);
  await injected.body?.cancel();
  const response = await h.send("CHECK_FLOW");
  assertEquals(response.status, 200);
  assertEquals((await response.json()).flow.status, 200);
  const again = await h.send("CHECK_FLOW");
  assertEquals(again.status, 429);
  await again.body?.cancel();
  assertEquals(calls, 1);
  assertEquals(h.fake.read("assistantRuntime/config")?.enabled, true);
});

Deno.test("CHECK_ONLY probes without changing disabled runtime and shares throttle", async () => {
  const h = setup();
  await (await h.send("DISABLE")).json();
  h.fake.seed("assistantRuntime/config", {
    ...h.fake.read("assistantRuntime/config"),
    approvedModelId: "gemini-3.5-flash-lite",
  });
  const old = h.fake.read("assistantRuntime/config");
  assertEquals((await h.send("CHECK_ONLY", "wrong")).status, 401);
  const r = await h.send("CHECK_ONLY");
  assertEquals(r.status, 200);
  assertEquals((await r.json()).enabled, false);
  assertEquals(h.calls(), 1);
  assertEquals(h.fake.read("assistantRuntime/config"), old);
  assertEquals((await h.send("CHECK_ENABLE")).status, 429);
  assertEquals((await h.send("CHECK_FLOW")).status, 429);
});
Deno.test("CHECK_ONLY respects environment kill switch and service budget", async () => {
  const h = setup();
  h.deps.env.AI_CHAT_ENABLED = "false";
  assertEquals((await h.send("CHECK_ONLY")).status, 503);
  h.deps.env.AI_CHAT_ENABLED = "true";
  h.fake.seed("assistantRuntime/config", {
    ...h.fake.read("assistantRuntime/config"),
    approvedModelId: "gemini-3.5-flash-lite",
  });
  h.fake.seed("assistantBudgets/20261205", { usedTurns: 200 });
  assertEquals(
    (await (await h.send("CHECK_ONLY")).json()).error.code,
    "SERVICE_BUDGET_LIMIT",
  );
  assertEquals(h.calls(), 0);
});
