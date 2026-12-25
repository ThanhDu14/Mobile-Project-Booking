// Execute the real assistant handler in process with disposable Firestore and fixed public questions.
// This checks the provider path only. Device rendering and deployed secrets must be checked separately.
import probes from "../testdata/assistant/v2-probes.json" with { type: "json" };
import domain from "../testdata/assistant/v2-domain.json" with { type: "json" };
import {
  fixtureDb,
  fixtureEnv,
  message,
  runtimeDoc,
} from "../../supabase/functions/ai-search-parse/assistant-test-fixtures.ts";
import { handleAssistant } from "../../supabase/functions/ai-search-parse/assistant-handler.ts";
import { AssistantProvider } from "../../supabase/functions/ai-search-parse/assistant-provider.ts";

const backup = Deno.args[0] === "backup";
const live = backup || Deno.args[0] === "live";
const key = live ? Deno.env.get(backup ? "AI_CHAT_GEMINI_API_KEY_2" : "GEMINI_API_KEY")?.trim() : "";
if (live && !key) throw Error("GEMINI_API_KEY chưa được cấu hình");
const model = "gemini-3.5-flash-lite";
const { db, fake } = fixtureDb();
fake.seed("assistantRuntime/config", {
  ...runtimeDoc,
  approvedModelId: model,
  capability: { ...runtimeDoc.capability, modelVersion: model },
});
for (const v of domain.venues) {
  fake.seed("venues/" + v.id, { name: v.name, status: "ACTIVE" });
}
fake.seed("districts/q12", { name: "Quận 12" });
const ids = new Set<string>();
const secret = crypto.randomUUID();
for (const test of backup ? probes.slice(0, 1) : probes) {
  let generated = 0, counted = 0;
  const response = await handleAssistant(
    new Request("http://localhost", {
      method: "POST",
      headers: { "X-Assistant-Version": "2" },
    }),
    { ...message(), text: test.text },
    {
      db,
      env: { ...fixtureEnv, AI_CHAT_MODEL: model },
      secret,
      now: () => new Date(),
      authenticate: async () => ({
        uid: domain.accounts[0],
        authScope: "PLAYER",
      }),
      provider: (cfg, deadline) =>
        live ? new AssistantProvider(cfg, key!, fetch, deadline) : {
          count: async () => 500,
          generate: async () => ({
            output: test.topic
              ? {
                intent: "GUIDE",
                guideTopic: test.topic,
                answerText: test.topic === "QR"
                  ? "Mở lịch đặt và chọn mã check-in."
                  : "Chọn bản đồ trong Tìm sân.",
                evidenceIds: ["guide:" + test.topic],
                patch: {},
              }
              : {
                intent: "SEARCH",
                patch: {
                  sort: "RATING",
                  ...(test.districtId ? { districtId: test.districtId } : {}),
                },
              },
            usage: 600,
            finishReason: "STOP",
          }),
        },
      metric: (outcome, ms, calls, trace) => {
        generated = calls.generate;
        counted = calls.count;
        console.log({
          mode: backup ? "backup" : live ? "live" : "fake",
          id: test.id,
          outcome,
          ms: Math.round(ms),
          ...calls,
          tokens: trace?.tokens,
          countMs: trace?.countMs,
          generateMs: trace?.generateMs,
        });
      },
    },
  );
  const body = await response.json();
  const valid = response.ok && body.source === "GENERATED" &&
    body.intent === test.intent && counted === 1 && generated === 1 &&
    body.supportId && !ids.has(body.supportId) &&
    (test.topic
      ? body.guideTopic === test.topic &&
        body.evidenceIds?.includes("guide:" + test.topic)
      : body.patch?.sort === test.sort &&
        (!test.districtId || body.patch.districtId === test.districtId));
  if (!valid) {
    console.error("Không đạt", test.id, {
      districtMatch: body.patch?.districtId === test.districtId,
      sortMatch: body.patch?.sort === test.sort,
    });
    Deno.exit(1);
  }
  ids.add(body.supportId);
}
