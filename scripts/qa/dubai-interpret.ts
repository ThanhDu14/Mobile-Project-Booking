// Explicit live smoke run. Only the ten frozen public interpretation prompts reach Gemini.
import questions from "../testdata/assistant/v2-questions.json" with {
  type: "json",
};
import {
  fixtureDb,
  fixtureEnv,
  message,
  runtimeDoc,
} from "../../supabase/functions/ai-search-parse/assistant-test-fixtures.ts";
import { handleAssistant } from "../../supabase/functions/ai-search-parse/assistant-handler.ts";
import { AssistantProvider } from "../../supabase/functions/ai-search-parse/assistant-provider.ts";
const key = Deno.env.get("GEMINI_API_KEY")?.trim();
const cases = questions.filter((q) => q.route === "GEMINI");
if (Deno.args[0] !== "live" || !key || cases.length !== 10) {
  throw Error("Requires explicit live mode and test credentials");
}
const { db, fake } = fixtureDb();
const model = "gemini-3.5-flash-lite";
fake.seed("assistantRuntime/config", {
  ...runtimeDoc,
  approvedModelId: model,
  capability: { ...runtimeDoc.capability, modelVersion: model },
});
for (const n of [10, 12]) {
  fake.seed("districts/q" + n, { name: "Quận " + n, isActive: true });
}
const secret = crypto.randomUUID();
let passed = 0;
for (const [i, row] of cases.entries()) {
  const context = row.previous
    ? {
      intent: "SEARCH",
      districtId: row.previous.districtId,
      priceMax: row.previous.priceMax,
      priceUnit: "HOUR",
    }
    : { intent: "UNCLEAR" };
  const response = await handleAssistant(
    new Request("http://localhost", {
      method: "POST",
      headers: { "X-Assistant-Version": "2" },
    }),
    {
      ...message(),
      context,
      text: row.text,
      knowledgeVersion: "assistant-guide-2",
    },
    {
      db,
      env: { ...fixtureEnv, AI_CHAT_MODEL: model },
      secret,
      now: () => new Date(),
      authenticate: async () => ({
        uid: "fixture" + (i % 2),
        authScope: "PLAYER",
      }),
      provider: (cfg, deadline) =>
        new AssistantProvider(cfg, key, fetch, deadline),
    },
  );
  const result = await response.json();
  const p = result.patch ?? {};
  const ok = result.source === "GENERATED" &&
    ["SEARCH", "PREPARE_BOOKING"].includes(result.intent) &&
    !result.missingField &&
    row.expected.split(" ").every((token) => {
      if (token.startsWith("q")) {
        return (p.districtId ?? context.districtId) === token;
      }
      if (token === "rating") return p.sort === "RATING";
      if (token === "priceAsc" || token === "cheaper") {
        return p.sort === "PRICE_ASC";
      }
      if (token === "other") return !p.venueQuery;
      if (token === "tomorrow") {
        return p.date ===
          new Intl.DateTimeFormat("sv-SE", { timeZone: "Asia/Ho_Chi_Minh" })
            .format(new Date(Date.now() + 86400000));
      }
      return p.startTime === token || p.endTime === token;
    });
  if (ok) passed++;
  console.log(
    row.id,
    ok ? "PASS" : "MISS",
    result.source ?? result.error?.reason,
    result.intent ?? "-",
    p.sort ?? "-",
    p.districtId ?? "-",
    p.startTime ?? "-",
    p.endTime ?? "-",
    result.missingField ?? "-",
  );
  if (i < cases.length - 1) await new Promise((r) => setTimeout(r, 1800));
}
console.log("Passed", passed, "of", cases.length);
if (passed !== cases.length) Deno.exit(1);
