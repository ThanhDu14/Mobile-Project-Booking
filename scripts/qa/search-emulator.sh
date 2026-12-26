#!/usr/bin/env bash
# Requires the two isolated debug APKs described in specs/020-court-search/validation.md.
set -euo pipefail
cd "$(dirname "$0")/../.."
if [[ ${1:-} == --inside ]]; then
  [[ $FIRESTORE_EMULATOR_HOST == 127.0.0.1:18744 ]]
  today=$(TZ=Asia/Ho_Chi_Minh date +%Y%m%d)
  suites=(VenueSearchEngineEmulatorTest)
  if [[ "$SEARCH_MAP" == true ]]; then
    node scripts/seed/seed.mjs --emulator --with-map-demo
    suites=(VenueCardFormatterTest MapFlowTest)
    if [[ "$SEARCH_LTE" == true ]]; then suites=(MapPerformanceTest); fi
  elif [[ "$SEARCH_HOME" == true ]]; then
    [[ $FIREBASE_AUTH_EMULATOR_HOST == 127.0.0.1:18745 ]]
    node scripts/seed/seed.mjs --emulator
    (cd scripts/seed && node --input-type=module <<'NODE'
import { initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
const auth = getAuth(initializeApp({ projectId: 'demo-smashnow' }));
const uid = 'demo020-player';
await auth.createUser({ uid, email: 'player020@example.test', password: 'demo-local-020', emailVerified: true });
await auth.setCustomUserClaims(uid, { appRole: 'PLAYER' });
if (process.env.SEARCH_AI === 'true') {
  const other = await auth.createUser({ uid: 'demo022-policy', email: 'policy022@example.test', password: 'demo-local-020', emailVerified: true });
  await auth.setCustomUserClaims(other.uid, { appRole: 'PLAYER' });
  if (process.env.SEARCH_AI_AVD === 'true') {
    for (const mode of ["quota", "airplane", "stopped", "guest", "rotate"]) {
      const user = await auth.createUser({ uid: 'demo022-' + mode, email: mode + '022@example.test',
        password: 'demo-local-020', emailVerified: true });
      await auth.setCustomUserClaims(user.uid, { appRole: 'PLAYER' });
    }
  }
}
NODE
    )
    suites=(SearchFlowTest)
    if [[ "$SEARCH_AI" == true ]]; then
      suites=(AiSearchFlowTest:search AiSearchFlowTest:policy AiSearchFlowTest:resume)
      if [[ "$SEARCH_AI_AVD" == true ]]; then
        suites+=(AiSearchFlowTest:guest AiSearchFlowTest:quota AiSearchFlowTest:rotate AiSearchFlowTest:airplane AiSearchFlowTest:stopped)
      fi
      FIREBASE_PROJECT_ID=demo-smashnow deno run --no-lock --allow-env --allow-net=127.0.0.1 --allow-read scripts/qa/search-ai-device.ts &
      server=$!
      trap 'kill "$server" 2>/dev/null || true' EXIT
      for _ in {1..40}; do
        kill -0 "$server"
        if curl --noproxy '*' -fs --max-time 2 -d '{"warmup":true}' http://127.0.0.1:18747; then break; fi
        sleep .25
      done
      curl --noproxy '*' -fsS --max-time 2 -d '{"warmup":true}' http://127.0.0.1:18747
    fi
  elif [[ "$SEARCH_STRESS" == true ]]; then
    node scripts/seed/seed.mjs --emulator --search-demo --today="$today" --stress
  else
    node scripts/seed/seed.mjs --emulator --search-demo --today="$today"
    suites+=(SearchLayoutTest SearchFlowTest)
  fi
  expected=$(base64 -w0 scripts/seed/search-demo.expected.json)
  status=0
  for suite in "${suites[@]}"; do
    if [[ $suite == AiSearchFlowTest:stopped ]]; then
      kill "$server"
      wait "$server" || true
      trap - EXIT
      if curl --noproxy '*' -s --max-time 2 http://127.0.0.1:18747; then exit 1; fi
    fi
    echo "Running $suite"
    result=$(adb shell am instrument --user 0 -w -r -e searchDemo true -e mapDemo "$SEARCH_MAP" -e mapLte "$SEARCH_LTE" -e today "$today" \
      -e aiAvd "$SEARCH_AI_AVD" -e aiScenario "${suite#*:}" -e aiDemo "$SEARCH_AI" -e home "$SEARCH_HOME" -e stress "$SEARCH_STRESS" -e expected "$expected" -e class "com.example.booking_app.feature.search.${suite%%:*}" \
      com.example.booking_app.assistantstorage.test/com.example.booking_app.feature.notification.NotificationTestRunner)
    printf '%s\n' "$result"
    if [[ "$result" != *"OK (1 test)"* || "$result" == *"INSTRUMENTATION_STATUS_CODE: -"* ]]; then
      status=1
    fi
  done
  if [[ "$SEARCH_AI_AVD" == true ]]; then
    # Check the database directly after K22 because the local HTTP handler is offline.
    (cd scripts/seed && node --input-type=module <<'NODE'
import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
const db = getFirestore(initializeApp({ projectId: 'demo-smashnow' }));
try {
  const usage = await db.collection('users/demo022-stopped/aiUsage').get();
  if (!usage.empty) throw Error('Unexpected usage after K22');
  console.log('K22 verified: no usage documents');
} finally {
  await db.terminate();
}
NODE
    )
  fi
  if [[ "$SEARCH_LTE" == true ]]; then adb logcat -d -v raw -s MapBench:D MapReads:D; fi
  exit "$status"
fi
export SEARCH_AI_AVD=false SEARCH_AI=false SEARCH_STRESS=false SEARCH_HOME=false SEARCH_MAP=false SEARCH_LTE=false
if [[ ${1:-} == --map ]]; then export SEARCH_MAP=true; fi
if [[ ${1:-} == --ai ]]; then export SEARCH_HOME=true SEARCH_AI=true; fi
if [[ ${1:-} == --ai-avd ]]; then
  [[ ${ANDROID_SERIAL:-} == emulator-* ]]
  name=$(adb -s "$ANDROID_SERIAL" emu avd name | sed -n '1p' | tr -d '\r')
  [[ "$name" =~ ^SearchQa[0-9]+$ && "$name" == "${SEARCH_QA_AVD_NAME:-}" ]]
  export SEARCH_AI_AVD=true SEARCH_HOME=true SEARCH_AI=true
fi
if [[ ${1:-} == --home ]]; then export SEARCH_HOME=true; fi
if [[ ${1:-} == --stress ]]; then export SEARCH_STRESS=true; fi
if [[ ${1:-} == --lte ]]; then
  [[ ${ANDROID_SERIAL:-} == emulator-* ]] || exit 1
  export SEARCH_MAP=true SEARCH_LTE=true
fi
adb get-state | grep -qx device
cfg=$(mktemp "$PWD/.search020.XXXXXX")
trap 'rm -f "$cfg"' EXIT
if [[ "$SEARCH_LTE" != true ]]; then
  adb reverse --no-rebind tcp:18744 tcp:18744
  trap 'adb reverse --remove tcp:18744; rm -f "$cfg"' EXIT
fi
services=firestore
if [[ "$SEARCH_HOME" == true ]]; then
  adb reverse --no-rebind tcp:18745 tcp:18745
  trap 'adb reverse --remove tcp:18745; adb reverse --remove tcp:18744; rm -f "$cfg"' EXIT
  if [[ "$SEARCH_AI" == true ]]; then
    adb reverse --no-rebind tcp:18747 tcp:18747
    trap 'adb reverse --remove tcp:18747; adb reverse --remove tcp:18745; adb reverse --remove tcp:18744; rm -f "$cfg"' EXIT
  fi
  services=auth,firestore
fi
python3 - "$cfg" <<'PY'
import json,sys
d=json.load(open('firebase.json'));d['emulators']={'auth':{'port':18745},'firestore':{'port':18744},'hub':{'port':18442},'ui':{'enabled':False},'logging':{'port':18445}}
json.dump(d,open(sys.argv[1],'w'))
PY
JAVA_TOOL_OPTIONS="-Xmx500m -XX:ActiveProcessorCount=2" firebase emulators:exec --config "$cfg" \
  --project demo-smashnow --only "$services" 'bash scripts/qa/search-emulator.sh --inside'
