#!/usr/bin/env bash
# Linux + Docker. Run inside firebase emulators:exec, on a disposable demo project.
set -euo pipefail
cd "$(dirname "$0")/../.."
[[ ${FIREBASE_PROJECT_ID:-} == demo-smashnow ]]
[[ ${FIRESTORE_EMULATOR_HOST:-} =~ ^127\.0\.0\.1:([0-9]+)$ ]]
port=${BASH_REMATCH[1]}
[[ ${FIREBASE_AUTH_EMULATOR_HOST:-} =~ ^127\.0\.0\.1:[0-9]+$ ]]
for cmd in deno supabase docker socat curl jq; do command -v "$cmd" >/dev/null; done

tmp=$(mktemp -d)
qa="smashnow-022-$$"
fn="$tmp/supabase/functions/ai-search-parse"
mkdir -p "$fn"
cleanup() {
  if [[ -n ${serve:-} ]]; then kill "$serve" 2>/dev/null || true; fi
  if [[ -n ${relay:-} ]]; then kill "$relay" 2>/dev/null || true; fi
  if [[ -n ${started:-} ]]; then
    (cd "$tmp" && supabase stop --no-backup --project-id "$qa") || return 1
  fi
  rm -rf -- "$tmp"
}
trap cleanup EXIT
# No linked project, migrations, credentials or .env from the developer's checkout.
cat > "$tmp/supabase/config.toml" <<EOF
project_id = "$qa"
[api]
port = 15421
[db]
port = 15422
shadow_port = 15420
[edge_runtime]
inspector_port = 15428
[functions.ai-search-parse]
verify_jwt = false
EOF
deno bundle --platform deno --no-lock supabase/functions/ai-search-parse/index.ts -o "$tmp/handler.js"
# Intercept only the model in the disposable copy. Refuse every non-emulator URL.
cat > "$fn/index.ts" <<'JS'
{
  const send = globalThis.fetch.bind(globalThis);
  globalThis.fetch = (resource, init) => {
    const url = new URL(resource instanceof Request ? resource.url : resource);
    if (url.origin === "http://" + Deno.env.get("FIRESTORE_EMULATOR_HOST")) return send(resource, init);
    if (url.origin !== "https://generativelanguage.googleapis.com") throw Error("Unexpected origin");
    const input = JSON.parse(init.body).contents[0].parts[0].text;
    const result = input.includes("kể chuyện") ? { intent: "off_topic" } :
      { intent: "search", dayKind: "TOMORROW", partOfDay: "EVENING", priceMax: 100000 };
    return Promise.resolve(Response.json({ candidates: [{ content: { parts: [{ text: JSON.stringify(result) }] } }] }));
  };
}
JS
cat "$tmp/handler.js" >> "$fn/index.ts"
deno eval --no-lock '
  import { signUpEmail, signInEmail } from "./supabase/functions/_shared/testing.ts";
  import { setCustomClaims } from "./supabase/functions/_shared/identity.ts";
  import { commit, createWrite } from "./supabase/functions/_shared/firestore.ts";
  const email = crypto.randomUUID() + "@test.local";
  const { uid } = await signUpEmail(email);
  await setCustomClaims(uid, {appRole:"PLAYER"});
  await commit([createWrite("users/" + uid, {accountStatus:"ACTIVE"})]);
  const { idToken } = await (await signInEmail(email)).json();
  if (!idToken) throw Error("Missing emulator token");
  console.log("Authorization: Bearer " + idToken);
' > "$tmp/header"
cd "$tmp"
started=true
supabase start --exclude logflare,vector,studio,realtime,imgproxy,edge-runtime,mailpit,postgres-meta,supavisor >start.log 2>&1 || {
  grep -Ei 'error|failed|unhealthy|invalid' start.log | tail -5
  exit 1
}
network="supabase_network_$qa"
gateway=$(docker network inspect -f '{{(index .IPAM.Config 0).Gateway}}' "$network")
subnet=$(docker network inspect -f '{{(index .IPAM.Config 0).Subnet}}' "$network")
# Relay only the temporary bridge, never bind an unauthenticated emulator to the LAN.
socat "TCP4-LISTEN:18746,bind=$gateway,range=$subnet,reuseaddr,fork" "TCP4:127.0.0.1:$port" &
relay=$!
cat > edge.env <<EOF
FIREBASE_PROJECT_ID=demo-smashnow
FIRESTORE_EMULATOR_HOST=$gateway:18746
FIREBASE_AUTH_EMULATOR_HOST=$FIREBASE_AUTH_EMULATOR_HOST
GEMINI_API_KEY=local-fixture
EOF
supabase functions serve ai-search-parse --env-file edge.env >serve.log 2>&1 &
serve=$!
url=http://127.0.0.1:15421/functions/v1/ai-search-parse
post() {
  curl --noproxy '*' -sS --max-time 12 -o response -w '%{http_code}' -H 'Content-Type: application/json' "$@" "$url"
}
auth=(-H "@$tmp/header")
for _ in {1..40}; do
  kill -0 "$serve" "$relay" || break
  status=$(post "${auth[@]}" -d '{"warmup":true}' || true)
  [[ "$status" == 204 ]] && break
  sleep 1
done
if [[ ${status:-} != 204 ]]; then
  echo "Warmup failed: HTTP ${status:-unavailable}" >&2
  grep -Ei 'error|failed|invalid|unavailable' serve.log | tail -5
  exit 1
fi
[[ $(post -d '{"query":"tìm sân"}') == 401 ]]
request=$(jq -nc --arg query "tìm sân tối mai dưới 100k $qa" '{query:$query}')
[[ $(post "${auth[@]}" -d "$request") == 200 ]]
jq -e '.result.intent=="search" and .result.filter.priceMax==100000 and .result.filter.start=="1800" and .usage.used==1' response >/dev/null
[[ $(post "${auth[@]}" -d "$request") == 200 ]]
jq -e '.cached==true and .usage.used==1' response >/dev/null
[[ $(post "${auth[@]}" -d '{"query":"kể chuyện"}') == 200 ]]
jq -e '.result.intent=="off_topic"' response >/dev/null
echo "PASS 022 Supabase serve: warmup, guest, search, cache, off-topic"
