import { assertEquals, assertNotEquals } from "../_shared/asserts.ts";
import {
  lookupIntent,
  requestIdentity,
  semanticKey,
} from "../_shared/assistant-cache.ts";
import { effectiveConfig } from "../_shared/assistant-config.ts";
import {
  fixtureDb,
  fixtureEnv,
  message,
  runtimeDoc,
} from "./assistant-test-fixtures.ts";
const secret = "fixture-digest-secret-never-a-production-key";
const now = new Date("2026-12-05T03:00:00Z");
Deno.test("assistant cache: transport revision changes identity, not semantic intent key", async () => {
  const a = message(),
    b = { ...a, requestId: crypto.randomUUID(), contextRevision: 2 };
  const cfg = await effectiveConfig(fixtureEnv, runtimeDoc);
  const key = (uid: string, r = a, ctx = {}) =>
    semanticKey(uid, r, "tim san q10", ctx, cfg, "PLAYER", now, secret);
  assertNotEquals(
    await requestIdentity(a, secret),
    await requestIdentity(b, secret),
  );
  assertEquals(await key("a", a), await key("a", b));
  assertNotEquals(await key("a"), await key("b"));
  assertNotEquals(
    await key("a"),
    await key("a", { ...a, conversationId: crypto.randomUUID() }),
  );
  assertNotEquals(await key("a"), await key("a", a, { districtId: "q3" }));
});
Deno.test("assistant cache: return value only and reject errors/out-of-scope", async () => {
  const { db, fake } = fixtureDb();
  fake.seed("users/a/assistantRequests/old", {
    semanticCacheKey: "key",
    cacheableSuccess: true,
    cachedIntent: { intent: "SEARCH", patch: { districtId: "q10" } },
    response: { requestId: "old", contextRevision: 1 },
  });
  assertEquals(await lookupIntent(db, "a", "key", []), {
    intent: "SEARCH",
    patch: { districtId: "q10" },
    missingField: undefined,
    guideTopic: undefined,
  });
  assertEquals(await lookupIntent(db, "b", "key", []), null);
  fake.seed("users/a/assistantRequests/old", {
    semanticCacheKey: "key",
    cacheableSuccess: true,
    cachedIntent: { intent: "OFF_TOPIC", patch: {} },
  });
  assertEquals(await lookupIntent(db, "a", "key", []), null);
});
Deno.test("assistant cache: missing optional index degrades to a cache miss", async () => {
  const { FirestoreError } = await import("../_shared/firestore.ts");
  const { db } = fixtureDb();
  const broken = {
    ...db,
    query: () =>
      Promise.reject(
        new FirestoreError("FAILED_PRECONDITION", 400, "index required"),
      ),
  };
  assertEquals(await lookupIntent(broken, "a", "key", []), null);
});
