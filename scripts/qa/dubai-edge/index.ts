// Local Supabase Edge Runtime only. The incoming body is deliberately ignored.
import {
  fixtureDb,
  fixtureEnv,
  message,
} from "../../../supabase/functions/ai-search-parse/assistant-test-fixtures.ts";
import { handleAssistant } from "../../../supabase/functions/ai-search-parse/assistant-handler.ts";
import { AssistantProvider } from "../../../supabase/functions/ai-search-parse/assistant-provider.ts";
import probes from "../../testdata/assistant/v2-probes.json" with {
  type: "json",
};
const local: typeof fetch = (url, init) =>
  fetch("http://fake:9000" + new URL(String(url)).pathname, init);
Deno.serve(async () => {
  const { db } = fixtureDb();
  let ok = false;
  const res = await handleAssistant(
    new Request("http://localhost", {
      method: "POST",
      headers: { "X-Assistant-Version": "2" },
    }),
    { ...message(), text: probes[0].text },
    {
      db,
      env: fixtureEnv,
      secret: crypto.randomUUID(),
      now: () => new Date(),
      authenticate: async () => ({ uid: "demo-player", authScope: "PLAYER" }),
      provider: (cfg, deadline) =>
        new AssistantProvider(cfg, "fake", local, deadline),
      metric: (outcome, _ms, calls) => {
        ok = outcome === "GUIDE" && calls.count === 1 && calls.generate === 1;
        console.info(outcome, calls.count, calls.generate);
      },
    },
  );
  const body = await res.json();
  return new Response(
    ok && body.source === "GENERATED" && body.guideTopic === "QR"
      ? "PASS"
      : "FAIL",
  );
});
