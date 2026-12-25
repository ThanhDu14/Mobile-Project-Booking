#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
case ${1:-fake} in
  fake|live|wifi|loopback50) mode=${1:-fake} ;;
  *) exit 2 ;;
esac
export FIREBASE_PROJECT_ID=demo-smashnow
if [[ ${2:-} != bridge ]]; then
  cfg=$(mktemp -d)
  trap 'rm -f "$cfg/firebase.json" "$cfg/firestore.rules"; rmdir "$cfg"' EXIT
  echo 'rules_version = "2"; service cloud.firestore { match /databases/{database}/documents { match /{doc=**} { allow read, write: if false; } } }' >"$cfg/firestore.rules"
  cat >"$cfg/firebase.json" <<'JSON'
{"firestore":{"rules":"firestore.rules"},"emulators":{"auth":{"host":"127.0.0.1","port":19199},"firestore":{"host":"127.0.0.1","port":18180},"ui":{"enabled":false}}}
JSON
  firebase emulators:exec --config "$cfg/firebase.json" --project demo-smashnow --only auth,firestore "bash scripts/qa/dubai-connected.sh $mode bridge"
  exit
fi
[[ $FIRESTORE_EMULATOR_HOST == 127.0.0.1:18180 && $FIREBASE_AUTH_EMULATOR_HOST == 127.0.0.1:19199 ]]
adb get-state | grep -qx device
export DUBAI_TEST_SESSION=$(openssl rand -hex 32)
unset GEMINI_API_KEY DUBAI_WIFI_HOST DUBAI_WIFI_CLIENT DUBAI_WIFI_CERT DUBAI_LOOPBACK_50
permissions=FIREBASE_PROJECT_ID,FIRESTORE_EMULATOR_HOST,FIREBASE_AUTH_EMULATOR_HOST,DUBAI_TEST_SESSION
hosts=127.0.0.1:18180,127.0.0.1:19199,127.0.0.1:18423
extra=()
if [[ $mode != fake ]]; then
  permissions+=,GEMINI_API_KEY
  hosts+=,generativelanguage.googleapis.com:443
  extra+=(--env-file=supabase/.env.dubai-local)
fi
if [[ $mode == loopback50 ]]; then
  export DUBAI_LOOPBACK_50=1
elif [[ $mode == wifi ]]; then
  DUBAI_WIFI_CLIENT=$(adb shell ip -4 route show dev wlan0 | awk '/src / {print $NF; exit}' | tr -d '\r')
  [[ $DUBAI_WIFI_CLIENT =~ ^192\.168\.[0-9]+\.[0-9]+$ ]]
  DUBAI_WIFI_HOST=$(ip -4 route get "$DUBAI_WIFI_CLIENT" | awk '{for(i=1;i<=NF;i++) if ($i=="src") {print $(i+1); exit}}')
  [[ $DUBAI_WIFI_HOST =~ ^192\.168\.[0-9]+\.[0-9]+$ ]]
  tmp=$(mktemp -d)
  trap 'rm -f "$tmp/key" "$tmp/cert"; rmdir "$tmp"' EXIT
  openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:P-256 -nodes -days 1 -subj /CN=dubai-test \
    -addext "subjectAltName=IP:$DUBAI_WIFI_HOST" -keyout "$tmp/key" -out "$tmp/cert" 2>/dev/null
  DUBAI_TLS_KEY=$(cat "$tmp/key")
  DUBAI_TLS_CERT=$(cat "$tmp/cert")
  DUBAI_WIFI_CERT=$(openssl x509 -in "$tmp/cert" -outform DER | openssl base64 -A)
  rm -f "$tmp/key" "$tmp/cert"
  rmdir "$tmp"
  trap - EXIT
  export DUBAI_WIFI_HOST DUBAI_WIFI_CLIENT DUBAI_TLS_KEY DUBAI_TLS_CERT DUBAI_WIFI_CERT
  permissions+=,DUBAI_WIFI_HOST,DUBAI_WIFI_CLIENT,DUBAI_TLS_CERT,DUBAI_TLS_KEY
  hosts+=,$DUBAI_WIFI_HOST:18423
fi
log=$(mktemp)
cleanup() {
  if [[ ${forwarded:-} == yes ]]; then adb reverse --remove tcp:18423 || true; fi
  kill "$server" 2>/dev/null || true
  wait "$server" || true
  grep '^{' "$log" || true
  rm -f "$log"
}
deno run --no-prompt --allow-env="$permissions" --allow-net="$hosts" "${extra[@]}" scripts/qa/dubai-bridge.ts "$mode" >"$log" &
server=$!
trap cleanup EXIT
for _ in {1..100}; do
  kill -0 "$server"
  if grep -qx DUBAI_READY "$log"; then break; fi
  sleep .2
done
grep -qx DUBAI_READY "$log"
unset DUBAI_TLS_KEY DUBAI_TLS_CERT
if [[ $mode != wifi ]]; then
  adb reverse --no-rebind tcp:18423 tcp:18423
  forwarded=yes
fi
bash scripts/qa/dubai-device.sh
expected=4
if [[ $mode == wifi || $mode == loopback50 ]]; then expected=20; fi
[[ $(grep -c '"source":"GENERATED"' "$log") == "$expected" ]]
