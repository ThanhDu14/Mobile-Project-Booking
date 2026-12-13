import { assertEquals, assertRejects } from "jsr:@std/assert@1";
import { AssistantProvider, buildPayload } from "./assistant-provider.ts";
import { effectiveConfig } from "../_shared/assistant-config.ts";
import { fixtureEnv, runtimeDoc } from "./assistant-test-fixtures.ts";
Deno.test("assistant provider: one exact count and generation with fixed schema and output cap", async () => {
  const cfg = await effectiveConfig(fixtureEnv, runtimeDoc);
  const calls: { url: string; body: unknown }[] = [];
  const fake: typeof fetch = async (url, options) => {
    calls.push({ url: String(url), body: JSON.parse(String(options?.body)) });
    return new Response(
      JSON.stringify(
        String(url).endsWith(":countTokens") ? { totalTokens: 100 } : {
          modelVersion: "fixture-model-v1",
          usageMetadata: {
            promptTokenCount: 100,
            candidatesTokenCount: 20,
            totalTokenCount: 120,
          },
          candidates: [{
            finishReason: "STOP",
            content: { parts: [{ text: '{"intent":"SEARCH","patch":{}}' }] },
          }],
        },
      ),
    );
  };
  const p = new AssistantProvider(cfg, "fixture-key", fake);
  const payload = buildPayload(
    "tim san q10",
    {},
    cfg,
    [],
    [],
    [],
    new Date("2026-12-05T03:00:00Z"),
  );
  assertEquals(await p.count(payload), 100);
  const result = await p.generate(payload, 100);
  assertEquals(result.usage, 120);
  assertEquals(calls.length, 2);
  assertEquals(
    (calls[0].body as Record<string, unknown>).generateContentRequest,
    {
      ...calls[1].body as Record<string, unknown>,
      model: `models/${cfg.model}`,
    },
  );
  assertEquals(
    (payload.generationConfig as Record<string, unknown>).maxOutputTokens,
    384,
  );
});
Deno.test("assistant provider: mismatched model or token usage fails closed without retry", async () => {
  const cfg = await effectiveConfig(fixtureEnv, runtimeDoc);
  let calls = 0;
  const fake: typeof fetch = async () => {
    calls++;
    return new Response(
      JSON.stringify({
        modelVersion: "unapproved",
        usageMetadata: { promptTokenCount: 100, totalTokenCount: 9999 },
        candidates: [],
      }),
    );
  };
  const p = new AssistantProvider(cfg, "fixture-key", fake);
  await assertRejects(() =>
    p.generate(buildPayload("tim san", {}, cfg, [], [], [], new Date()), 100)
  );
  assertEquals(calls, 1);
});
Deno.test("assistant provider: truncated output retains trustworthy usage for billing", async () => {
  const cfg = await effectiveConfig(fixtureEnv, runtimeDoc);
  const fake: typeof fetch = async () =>
    new Response(JSON.stringify({
      modelVersion: cfg.modelVersion,
      usageMetadata: { promptTokenCount: 100, totalTokenCount: 484 },
      candidates: [{
        finishReason: "MAX_TOKENS",
        content: { parts: [{ text: '{"intent":' }] },
      }],
    }));
  const p = new AssistantProvider(cfg, "fixture-key", fake);
  const result = await p.generate(
    buildPayload("tim san", {}, cfg, [], [], [], new Date()),
    100,
  );
  assertEquals(result.usage, 484);
  assertEquals(result.output, null);
});
Deno.test("RAG provider: help questions do not send business catalogs or task extraction schema", async () => {
  const { retrieveAppKnowledge } = await import(
    "../_shared/assistant-knowledge.ts"
  );
  const cfg = await effectiveConfig(fixtureEnv, runtimeDoc);
  const knowledge = retrieveAppKnowledge(
    "Không tìm thấy mã check-in trong app thì làm thế nào?",
  );
  const payload = buildPayload(
    knowledge.safeQuestion,
    {},
    cfg,
    ["Public Venue Sentinel"],
    [{ id: "q1", name: "District Sentinel" }],
    [],
    new Date(),
    knowledge.chunks,
  );
  const serialized = JSON.stringify(payload);
  assertEquals(serialized.includes("Sentinel"), false);
  assertEquals(serialized.includes("priceMax"), false);
});

import failures from "../../../scripts/testdata/assistant/v2-failures.json" with {
  type: "json",
};
Deno.test("v2 classifies sanitized errors at both provider stages without retaining raw details", async () => {
  const cfg = await effectiveConfig(fixtureEnv, runtimeDoc);
  for (const [status, reason, expected] of failures) {
    for (const stage of ["COUNT", "GENERATE"]) {
      const provider = new AssistantProvider(
        cfg,
        "dummy",
        async () =>
          new Response(
            JSON.stringify({
              error: { message: "raw-private", details: [{ reason }] },
            }),
            { status: Number(status) },
          ),
      );
      const e = await assertRejects(async () =>
        stage === "COUNT"
          ? await provider.count({})
          : await provider.generate({}, 10)
      );
      assertEquals(Reflect.get(e as Error, "diagnostic"), expected);
      assertEquals(Reflect.get(e as Error, "stage"), stage);
      assertEquals(JSON.stringify(e).includes("raw-private"), false);
    }
  }
});
