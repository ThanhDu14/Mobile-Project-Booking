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
NODE
    )
    suites=(SearchFlowTest)
  elif [[ "$SEARCH_STRESS" == true ]]; then
    node scripts/seed/seed.mjs --emulator --search-demo --today="$today" --stress
  else
    node scripts/seed/seed.mjs --emulator --search-demo --today="$today"
    suites+=(SearchLayoutTest SearchFlowTest)
  fi
  expected=$(base64 -w0 scripts/seed/search-demo.expected.json)
  for suite in "${suites[@]}"; do
    result=$(adb shell am instrument --user 0 -w -r -e searchDemo true -e mapDemo "$SEARCH_MAP" -e mapLte "$SEARCH_LTE" -e today "$today" \
      -e home "$SEARCH_HOME" -e stress "$SEARCH_STRESS" -e expected "$expected" -e class "com.example.booking_app.feature.search.$suite" \
      com.example.booking_app.assistantstorage.test/com.example.booking_app.feature.notification.NotificationTestRunner)
    printf '%s\n' "$result"
    [[ "$result" == *"OK (1 test)"* && "$result" != *"INSTRUMENTATION_STATUS_CODE: -"* ]]
  done
  if [[ "$SEARCH_LTE" == true ]]; then adb logcat -d -v raw -s MapBench:D MapReads:D; fi
  exit
fi
export SEARCH_STRESS=false SEARCH_HOME=false SEARCH_MAP=false SEARCH_LTE=false
if [[ ${1:-} == --map ]]; then export SEARCH_MAP=true; fi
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
  services=auth,firestore
fi
python3 - "$cfg" <<'PY'
import json,sys
d=json.load(open('firebase.json'));d['emulators']={'auth':{'port':18745},'firestore':{'port':18744},'hub':{'port':18442},'ui':{'enabled':False},'logging':{'port':18445}}
json.dump(d,open(sys.argv[1],'w'))
PY
JAVA_TOOL_OPTIONS="-Xmx500m -XX:ActiveProcessorCount=2" firebase emulators:exec --config "$cfg" \
  --project demo-smashnow --only "$services" 'bash scripts/qa/search-emulator.sh --inside'
