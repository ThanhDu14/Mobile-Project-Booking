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
  for (const stage of ["COUNT", "GENERATE"]) {
    async function check(
      fetcher: typeof fetch,
      diagnostic: string,
      deadline = Infinity,
      key = "dummy",
    ) {
      const provider = new AssistantProvider(cfg, key, fetcher, deadline);
      const e = await assertRejects(async () =>
        stage === "COUNT"
          ? await provider.count({})
          : await provider.generate({}, 10)
      );
      assertEquals(Reflect.get(e as Error, "diagnostic"), diagnostic);
      assertEquals(Reflect.get(e as Error, "stage"), stage);
      assertEquals(JSON.stringify(e).includes("raw-private"), false);
    }
    for (const [status, reason, expected] of failures.http) {
      const send = (details: unknown[]) => async () =>
        Response.json({
          error: { message: "raw-private", details },
        }, { status: Number(status) });
      const signal = {
        reason,
        ...(reason === "INVALID_ARGUMENT"
          ? { fieldViolations: [{ field: "contents" }] }
          : {}),
      };
      await check(send([signal]), String(expected));
      await check(send([]), "UNKNOWN");
      await check(send([signal, { reason: "CONFLICT" }]), "UNKNOWN");
    }
    for (const body of [...failures.invalid, "x".repeat(65537)]) {
      await check(async () => new Response(body), "INVALID_RESULT");
    }
    await check(async () => {
      throw new TypeError("raw-private");
    }, failures.noResponse[1]);
    await check(async () => {
      throw new Error("raw-private");
    }, failures.noResponse[2]);
    await check(async () => new Response(), failures.noResponse[0], 0);
    await check(async () => new Response(), "CONFIG_MISSING", Infinity, " ");
    await check(
      async () =>
        Response.json({ error: { status: "INVALID_ARGUMENT" } }, {
          status: 400,
        }),
      "UNKNOWN",
    );
    await check(
      async () =>
        Response.json({
          error: { code: 429, details: [{ reason: "API_KEY_INVALID" }] },
        }, { status: 403 }),
      "UNKNOWN",
    );
  }
});

import { assistantGeminiKey } from "../_shared/assistant-config.ts";
Deno.test("023 uses a dedicated key without consulting 022 when configured", () => {
  for (const override of [" dedicated ", " ", undefined]) {
    const names: string[] = [];
    const value = assistantGeminiKey((name) => {
      names.push(name);
      return name === "AI_CHAT_GEMINI_API_KEY" ? override : "shared";
    });
    assertEquals(value, override === undefined ? "shared" : override.trim());
    assertEquals(
      names,
      override === undefined
        ? ["AI_CHAT_GEMINI_API_KEY", "GEMINI_API_KEY"]
        : ["AI_CHAT_GEMINI_API_KEY"],
    );
  }
});

Deno.test("023 cold connection coalesces HEAD without a model path, body, cookies or key", async () => {
  const cfg = await effectiveConfig(fixtureEnv, runtimeDoc);
  const calls: string[] = [];
  let head: RequestInit | undefined;
  const transport: typeof fetch = async (url, init) => {
    calls.push(String(url));
    if (init?.method === "HEAD") {
      head = init;
      return new Response(null, { status: 404 });
    }
    return Response.json({ totalTokens: 117 });
  };
  const first = new AssistantProvider(cfg, "first", transport);
  const second = new AssistantProvider(cfg, "second", transport);
  await Promise.all([first.prepareConnection(), second.prepareConnection()]);
  await second.prepareConnection();
  assertEquals(calls, ["https://generativelanguage.googleapis.com/"]);
  assertEquals(head?.headers, undefined);
  assertEquals(head?.body, undefined);
  assertEquals(head?.credentials, "omit");
  assertEquals(head?.redirect, "error");
  assertEquals(await first.count({}), 117);
  assertEquals(calls.length, 2);
  assertEquals(calls[1].endsWith(":countTokens"), true);
});

Deno.test("023 skips preparation for missing credentials, disabled model or short budget and never retries COUNT", async () => {
  const cfg = await effectiveConfig(fixtureEnv, runtimeDoc);
  const calls: string[] = [];
  const transport: typeof fetch = async (_, init) => {
    calls.push(init!.method!);
    throw new TypeError("offline");
  };
  await new AssistantProvider(cfg, "", transport).prepareConnection();
  await new AssistantProvider({ ...cfg, enabled: false }, "key", transport)
    .prepareConnection();
  await new AssistantProvider(cfg, "key", transport, performance.now() + 4900)
    .prepareConnection();
  assertEquals(calls, []);
  const provider = new AssistantProvider(cfg, "key", transport);
  await provider.prepareConnection();
  await assertRejects(() => provider.count({}));
  assertEquals(calls, ["HEAD", "POST"]);
});
