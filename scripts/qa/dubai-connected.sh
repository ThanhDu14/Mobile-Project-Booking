#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../.."
case ${1:-fake} in
  fake|live) mode=${1:-fake} ;;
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
unset GEMINI_API_KEY
permissions=FIREBASE_PROJECT_ID,FIRESTORE_EMULATOR_HOST,FIREBASE_AUTH_EMULATOR_HOST,DUBAI_TEST_SESSION
hosts=127.0.0.1:18180,127.0.0.1:19199,127.0.0.1:18423
extra=()
if [[ $mode == live ]]; then
  permissions+=,GEMINI_API_KEY
  hosts+=,generativelanguage.googleapis.com:443
  extra+=(--env-file=supabase/.env.dubai-local)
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
adb reverse --no-rebind tcp:18423 tcp:18423
forwarded=yes
bash scripts/qa/dubai-device.sh
[[ $(grep -c '"source":"GENERATED"' "$log") == 4 ]]
