// Only fixed public probes. Optional Wi-Fi uses a short-lived pinned TLS certificate and one paired client.
import { handleAiSearch } from "../../supabase/functions/ai-search-parse/handler.ts";
import { runtimeDoc } from "../../supabase/functions/ai-search-parse/assistant-test-fixtures.ts";
import { AssistantProvider } from "../../supabase/functions/ai-search-parse/assistant-provider.ts";
import { requireUser } from "../../supabase/functions/_shared/auth.ts";
import * as fs from "../../supabase/functions/_shared/firestore.ts";
import { setCustomClaims } from "../../supabase/functions/_shared/identity.ts";
import {
  signInEmail,
  signUpEmail,
} from "../../supabase/functions/_shared/testing.ts";
import probes from "../testdata/assistant/v2-probes.json" with { type: "json" };
import domain from "../testdata/assistant/v2-domain.json" with { type: "json" };

const env = Deno.env;
const wifi = Deno.args[0] === "wifi";
const fullSample = wifi || Deno.args[0] === "loopback50";
const live = fullSample || Deno.args[0] === "live";
const host = wifi ? env.get("DUBAI_WIFI_HOST")! : "127.0.0.1";
const client = wifi ? env.get("DUBAI_WIFI_CLIENT")! : "";
if (
  wifi && ![host, client].every((x) => /^192\.168\.\d{1,3}\.\d{1,3}$/.test(x))
) throw Error("Expected private Wi-Fi addresses");
const session = env.get("DUBAI_TEST_SESSION");
const key = live ? env.get("GEMINI_API_KEY")?.trim() : "";
if (
  !session || !/^[a-f0-9]{64}$/.test(session) || (live && !key) ||
  fs.projectId() !== "demo-smashnow" ||
  env.get("FIREBASE_AUTH_EMULATOR_HOST") !== "127.0.0.1:19199" ||
  env.get("FIRESTORE_EMULATOR_HOST") !== "127.0.0.1:18180"
) throw Error("Unsafe test environment");
const model = "gemini-3.5-flash-lite";
const secret = crypto.randomUUID();
const accounts = new Map<string, string>();
const tokens: string[] = [];
for (const account of domain.accounts) {
  const email = account + "@example.invalid";
  const { uid } = await signUpEmail(email);
  accounts.set(account, uid);
  await setCustomClaims(uid, { appRole: "PLAYER" });
  tokens.push((await (await signInEmail(email)).json()).idToken);
}
await fs.commit([
  ...Array.from(
    accounts.values(),
    (uid) =>
      fs.createWrite("users/" + uid, {
        accountStatus: "ACTIVE",
        appRole: "PLAYER",
      }),
  ),
  ...domain.venues.map((v) =>
    fs.createWrite("venues/" + v.id, { ...v, status: "ACTIVE" })
  ),
  ...domain.orders.map((o) =>
    fs.createWrite("bookings/" + o.id, { ...o, owner: accounts.get(o.owner)! })
  ),
  fs.createWrite("districts/q12", { name: "Quận 12", isActive: true }),
  fs.createWrite("districts/q10", { name: "Quận 10", isActive: true }),
  fs.createWrite("assistantRuntime/config", {
    ...runtimeDoc,
    approvedModelId: model,
    capability: { ...runtimeDoc.capability, modelVersion: model },
  }),
]);
const authenticate = async (req: Request) => {
  const user = await requireUser(req);
  if (
    user.appRole !== "PLAYER" ||
    !Array.from(accounts.values()).includes(user.uid)
  ) throw Error("Unexpected role");
  return { uid: user.uid, authScope: "PLAYER:ACTIVE" };
};
const ids = new Set<string>();
let index = 0;
Deno.serve({
  hostname: host,
  ...(wifi
    ? { cert: env.get("DUBAI_TLS_CERT")!, key: env.get("DUBAI_TLS_KEY")! }
    : {}),
  port: 18423,
  onListen: () => console.log("DUBAI_READY"),
}, async (req, info) => {
  const deny = () => new Response(null, { status: 403 });
  if (
    (wifi &&
      (info.remoteAddr.transport !== "tcp" ||
        info.remoteAddr.hostname !== client)) ||
    req.method !== "POST" || req.headers.get("x-test-session") !== session ||
    req.headers.get("x-assistant-version") !== "2" ||
    new URL(req.url).pathname !== "/functions/v1/ai-search-parse" ||
    !(Number(req.headers.get("content-length")) > 0 &&
      Number(req.headers.get("content-length")) <= 4096)
  ) return deny();
  const body = await req.json().catch(() => null);
  if (body?.action === "TEST_VENUES") {
    const rows = await Promise.all(
      domain.venues.map((v) => fs.get("venues/" + v.id)),
    );
    return Response.json(
      rows.filter((row) => row?.status === "ACTIVE").map((row) => ({
        id: row!.id,
        districtId: row!.districtId,
        price: row!.price,
        rating: row!.rating,
        name: row!.name,
      })),
    );
  }
  // Five independent rounds of G1/S1/G2/S2. Alternate test players every five generations.
  const probe = probes[fullSample ? index % 4 : index];
  const token = tokens[fullSample ? Math.floor(index / 5) % 2 : 0];
  if (fullSample && index >= 20) return deny();
  const parse = body?.action === "ASSISTANT_PARSE";
  if (parse) {
    if (
      !probe || body.text !== probe.text ||
      body.context?.intent !== "UNCLEAR" ||
      Object.keys(body.context).length !== 1 ||
      body.knowledgeVersion !== "assistant-guide-2"
    ) return deny();
    index++;
  } else if (body?.action !== "ASSISTANT_USAGE") return deny();
  const request = new Request(req.url, {
    method: "POST",
    headers: { Authorization: "Bearer " + token, "X-Assistant-Version": "2" },
    body: JSON.stringify(body),
  });
  const now = () => new Date();
  let valid = false;
  const result = await handleAiSearch(request, {
    db: fs,
    authenticate,
    providers: [],
    now,
    assistant: {
      db: fs,
      authenticate,
      now,
      secret,
      env: { AI_CHAT_ENABLED: "true", AI_CHAT_MODEL: model },
      provider: (cfg, deadline) =>
        live ? new AssistantProvider(cfg, key!, fetch, deadline) : {
          count: async () => 500,
          generate: async () => ({
            usage: 600,
            finishReason: "STOP",
            output: probe.topic
              ? {
                intent: "GUIDE",
                patch: {},
                guideTopic: probe.topic,
                evidenceIds: ["guide:" + probe.topic],
                answerText: probe.topic === "QR"
                  ? "Mở mã check-in trong lịch đặt."
                  : "Mở bản đồ trong Tìm sân.",
              }
              : {
                intent: "SEARCH",
                patch: {
                  sort: "RATING",
                  ...(probe.districtId ? { districtId: probe.districtId } : {}),
                },
              },
          }),
        },
      metric: (outcome, ms, calls, trace) => {
        console.log(
          JSON.stringify({
            live,
            link: wifi ? "wifi" : "loopback",
            probe: parse ? probe.id : "USAGE",
            outcome,
            ms: Math.round(ms),
            ...calls,
            ...trace,
          }),
        );
        if (
          parse && trace?.source === "GENERATED" &&
          trace.stage === "VALIDATE" && calls.count === 1 &&
          calls.generate === 1 && !ids.has(trace.supportId)
        ) {
          ids.add(trace.supportId);
          valid = true;
        }
      },
    },
  });
  if (!fullSample && parse && !valid && result.ok) return deny();
  return result;
});
