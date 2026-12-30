import { assertEquals, assertNotEquals } from "../_shared/asserts.ts";
import { effectiveConfig } from "../_shared/assistant-config.ts";
const env = { AI_CHAT_ENABLED: "true", AI_CHAT_MODEL: "fake-model" };
const doc = {
  enabled: true,
  approvedModelId: "fake-model",
  configVersion: "fixture-1",
  caps: {
    input: 4096,
    output: 384,
    userTurns: 20,
    userTokens: 20000,
    globalTurns: 200,
    globalTokens: 200000,
  },
  capability: {
    verified: true,
    modelVersion: "fixture-model-v1",
    countTokens: true,
    structured: true,
    combinedOutputCap: true,
  },
};
Deno.test("assistant config: all three gates required, minimum caps prevail", async () => {
  assertEquals((await effectiveConfig(env, doc)).enabled, true);
  assertEquals(
    (await effectiveConfig({ ...env, AI_CHAT_ENABLED: "false" }, doc)).enabled,
    false,
  );
  assertEquals((await effectiveConfig(env, null)).enabled, false);
  assertEquals(
    (await effectiveConfig(env, { ...doc, enabled: false })).enabled,
    false,
  );
  assertEquals(
    (await effectiveConfig(env, { ...doc, approvedModelId: "other" })).enabled,
    false,
  );
  assertEquals(
    (await effectiveConfig(env, { ...doc, capability: {} })).enabled,
    false,
  );
  assertEquals(
    (await effectiveConfig(env, {
      ...doc,
      caps: { ...doc.caps, userTurns: 10 },
    })).userTurns,
    10,
  );
  assertEquals(
    (await effectiveConfig(env, { ...doc, caps: { ...doc.caps, output: -1 } }))
      .enabled,
    false,
  );
  assertNotEquals(
    (await effectiveConfig(env, doc)).version,
    (await effectiveConfig(env, { ...doc, configVersion: "fixture-2" }))
      .version,
  );
});
Deno.test("assistant config: malformed types do not enable inference", async () => {
  assertEquals(
    (await effectiveConfig(env, {
      ...doc,
      caps: { ...doc.caps, userTurns: "20" },
    })).enabled,
    false,
  );
});
