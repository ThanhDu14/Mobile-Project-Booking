#!/usr/bin/env bash
# Requires the two isolated debug APKs described in specs/020-court-search/validation.md.
set -euo pipefail
cd "$(dirname "$0")/../.."
if [[ ${1:-} == --inside ]]; then
  [[ $FIRESTORE_EMULATOR_HOST == 127.0.0.1:18744 ]]
  today=$(TZ=Asia/Ho_Chi_Minh date +%Y%m%d)
  suites=(VenueSearchEngineEmulatorTest)
  if [[ "$SEARCH_EMPTY" == true ]]; then
    # N5 needs only the ten base venues. The map demo would put courts inside the 5 km radius.
    node scripts/seed/seed.mjs --emulator
    suites=(MapFlowTest)
  elif [[ "$SEARCH_MAP" == true ]]; then
    node scripts/seed/seed.mjs --emulator --with-map-demo
    if [[ "$SEARCH_LTE" != true ]]; then
      # Keep contact details embedded in venue posters out of the screenshot fixtures.
      (cd scripts/seed && node --input-type=module <<'NODE'
import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
const db = getFirestore(initializeApp({ projectId: 'demo-smashnow' }));
try {
  const batch = db.batch();
  for (const doc of (await db.collection('venues').get()).docs) {
    if (doc.id.startsWith('demo-')) batch.update(doc.ref, { photoPaths: [] });
  }
  await batch.commit();
} finally {
  await db.terminate();
}
NODE
      )
    fi
    suites=(VenueCardFormatterTest MapFlowTest)
    if [[ "$SEARCH_LTE" == true ]]; then suites=(MapPerformanceTest); fi
    if [[ "$SEARCH_MAP_SYSTEM" == true || "$SEARCH_COLD" == true ]]; then suites=(MapFlowTest); fi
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
  if (process.env.SEARCH_LISTEN === 'true') {
    const user = await auth.createUser({ uid: 'demo022-listen', email: 'listen022@example.test',
      password: 'demo-local-020', emailVerified: true });
    await auth.setCustomUserClaims(user.uid, { appRole: 'PLAYER' });
    const { getFirestore } = await import('firebase-admin/firestore');
    const db = getFirestore();
    await db.doc('venues/demo-nu-cuoi').update({ amenityIds: ['parking'] });
    await db.terminate();
  }
  if (process.env.SEARCH_AI_AVD === 'true' || process.env.SEARCH_AI_PHONE === 'true') {
    for (const mode of ["quota", "airplane", "stopped", "guest", "rotate", "filters", "dropin", "voice", "deny", "spoken", "tablet"]) {
      const user = await auth.createUser({ uid: 'demo022-' + mode, email: mode + '022@example.test',
        password: 'demo-local-020', emailVerified: true });
      await auth.setCustomUserClaims(user.uid, { appRole: 'PLAYER' });
    }
    // K28: only one Q10 venue, parking, 120k for any day of the week.
    const { getFirestore } = await import('firebase-admin/firestore');
    const db = getFirestore();
    const venue = db.doc('venues/demo022-price');
    const batch = db.batch();
    if (process.env.SEARCH_AI_AVD === 'true' && process.env.AI_TABLET === 'true') {
      const q3 = db.doc('venues/demo022-q3');
      const { GeoPoint } = await import('firebase-admin/firestore');
      batch.create(q3, {
        name: 'Sân mẫu Quận 3', nameKeywords: ['mau'], status: 'ACTIVE',
        districtId: 'q3', address: 'Quận 3', amenityIds: [], photoPaths: [],
        location: new GeoPoint(10.784, 106.686), ownerId: 'demo-owner-1',
        openTime: '0500', closeTime: '2300', minPricePerHour: 100000,
        courtCount: 1, ratingAvg: 0, ratingCount: 0,
      });
      batch.create(q3.collection('courts').doc('court-01'), {
        name: 'Sân 1', surfaceType: 'PU', isActive: true, sortOrder: 1,
      });
      batch.create(q3.collection('priceRules').doc('rule-01'), {
        daysOfWeek: [1, 2, 3, 4, 5, 6, 7], startTime: '0500', endTime: '2300', pricePerHour: 100000,
      });
    }
    batch.create(venue, {
      name: 'Sân mẫu Hòa Bình', nameKeywords: ['hoa', 'binh'], status: 'ACTIVE',
      districtId: 'q10', address: 'Quận 10', amenityIds: ['parking'], photoPaths: [],
      ownerId: 'demo-owner-1', openTime: '0500', closeTime: '2300',
      minPricePerHour: 120000, courtCount: 1, ratingAvg: 0, ratingCount: 0,
    });
    batch.create(venue.collection('courts').doc('court-01'), {
      name: 'Sân 1', surfaceType: 'PU', isActive: true, sortOrder: 1,
    });
    batch.create(venue.collection('priceRules').doc('rule-01'), {
      daysOfWeek: [1, 2, 3, 4, 5, 6, 7], startTime: '0500', endTime: '2300', pricePerHour: 120000,
    });
    await batch.commit();
    await db.terminate();
  }
}
NODE
    )
    suites=(SearchFlowTest)
    if [[ "$SEARCH_AI" == true ]]; then
      suites=(AiSearchFlowTest:search AiSearchFlowTest:policy AiSearchFlowTest:resume)
      if [[ "$SEARCH_AI_AVD" == true || "$SEARCH_AI_PHONE" == true ]]; then
        suites+=(AiSearchFlowTest:guest AiSearchFlowTest:filters AiSearchFlowTest:quota AiSearchFlowTest:rotate AiSearchFlowTest:dropin)
      fi
      if [[ "$SEARCH_AI_AVD" == true ]]; then
        if [[ ${AI_TABLET:-false} == true ]]; then
          suites=(AiSearchFlowTest:tablet)
        else
          suites+=(AiSearchFlowTest:deny AiSearchFlowTest:spoken AiSearchFlowTest:airplane AiSearchFlowTest:stopped)
        fi
      fi
      if [[ "$SEARCH_VOICE" == true ]]; then suites=(AiSearchFlowTest:voice); fi
      if [[ "$SEARCH_LISTEN" == true ]]; then suites=(MapFlowTest AiSearchFlowTest:listen); fi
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
    result=$(adb shell am instrument --user 0 -w -r -e searchDemo true -e mapDemo "$SEARCH_MAP" -e mapCold "$SEARCH_COLD" -e mapSystem "$SEARCH_MAP_SYSTEM" -e mapLte "$SEARCH_LTE" -e today "$today" \
      -e cluster "$SEARCH_CLUSTER" -e audit "$SEARCH_AUDIT" -e manualVoice "$SEARCH_VOICE" -e nearbyEmpty "$SEARCH_EMPTY" -e listen "$SEARCH_LISTEN" -e aiPhone "$SEARCH_AI_PHONE" -e aiAvd "$SEARCH_AI_AVD" -e aiScenario "${suite#*:}" -e aiDemo "$SEARCH_AI" -e home "$SEARCH_HOME" -e stress "$SEARCH_STRESS" -e expected "$expected" -e class "com.example.booking_app.feature.search.${suite%%:*}" \
      com.example.booking_app.assistantstorage.test/com.example.booking_app.feature.notification.NotificationTestRunner)
    printf '%s\n' "$result"
    if [[ "$result" != *"OK (1 test)"* || "$result" == *"INSTRUMENTATION_STATUS_CODE: -"* ]]; then
      status=1
    fi
  done
  if [[ "$SEARCH_AI_AVD" == true && ${AI_TABLET:-false} != true ]]; then
    # Check the database directly after K22 because the local HTTP handler is offline.
    (cd scripts/seed && node --input-type=module <<'NODE'
import { initializeApp } from 'firebase-admin/app';
import { getFirestore } from 'firebase-admin/firestore';
const db = getFirestore(initializeApp({ projectId: 'demo-smashnow' }));
try {
  const usage = await db.collection('users/demo022-stopped/aiUsage').get();
  if (!usage.empty) throw Error('Unexpected usage after K22');
  console.log('K22 verified: no usage documents');
  const metrics = await db.collection('aiMetrics').get();
  if (metrics.empty || metrics.docs.some(doc => /0912[ .-]*345[ .-]*678/.test(JSON.stringify(doc.data())))) {
    throw Error('Missing AI metrics or unmasked K27 test contact');
  }
  console.log('K27 verified: no test contact in', metrics.size, 'metrics');
} finally {
  await db.terminate();
}
NODE
    )
  fi
  if [[ "$SEARCH_LTE" == true ]]; then adb logcat -d -v raw -s MapBench:D MapReads:D; fi
  exit "$status"
fi
export SEARCH_COLD=false SEARCH_MAP_SYSTEM=false SEARCH_CLUSTER=false SEARCH_AUDIT=false SEARCH_VOICE=false SEARCH_EMPTY=false SEARCH_LISTEN=false SEARCH_AI_PHONE=false SEARCH_AI_AVD=false SEARCH_AI=false SEARCH_STRESS=false SEARCH_HOME=false SEARCH_MAP=false SEARCH_LTE=false
if [[ ${1:-} == --nearby-empty ]]; then export SEARCH_EMPTY=true; fi
if [[ ${1:-} == --map ]]; then export SEARCH_MAP=true; fi
if [[ ${1:-} == --map-audit ]]; then export SEARCH_MAP=true SEARCH_AUDIT=true; fi
if [[ ${1:-} == --cluster-phone ]]; then
  [[ -n ${ANDROID_SERIAL:-} && $ANDROID_SERIAL != emulator-* ]]
  export SEARCH_MAP=true SEARCH_CLUSTER=true
fi
if [[ ${1:-} == --ai ]]; then export SEARCH_HOME=true SEARCH_AI=true; fi
if [[ ${1:-} == --voice-phone || ${1:-} == --ai-phone || ${1:-} == --talkback ]]; then
  [[ -n ${ANDROID_SERIAL:-} && $ANDROID_SERIAL != emulator-* ]]
  # K8 exercises the disclosure only. Never fetch the phone's location or alter permissions.
  permissions=$(adb shell dumpsys package com.example.booking_app.adminlocal)
  if grep -Eq 'ACCESS_(COARSE|FINE)_LOCATION: granted=true' <<<"$permissions"; then
    echo "K8 requires the isolated debug app to have no location grant." >&2
    exit 1
  fi
  export SEARCH_HOME=true SEARCH_AI=true
  if [[ $1 == --voice-phone ]]; then export SEARCH_VOICE=true; fi
  if [[ $1 == --talkback ]]; then export SEARCH_LISTEN=true; else export SEARCH_AI_PHONE=true; fi
fi
if [[ ${1:-} == --ai-avd || ${1:-} == --map-cold || ${1:-} == --map-system || ${1:-} == --map-manual ]]; then
  [[ ${ANDROID_SERIAL:-} == emulator-* ]]
  name=$(adb -s "$ANDROID_SERIAL" emu avd name | sed -n '1p' | tr -d '\r')
  [[ "$name" =~ ^SearchQa[0-9]+$ && "$name" == "${SEARCH_QA_AVD_NAME:-}" ]]
  if [[ $1 == --map-cold ]]; then
    export SEARCH_MAP=true SEARCH_COLD=true
  elif [[ $1 == --map-manual ]]; then
    export SEARCH_MAP=true SEARCH_CLUSTER=true
  elif [[ $1 == --map-system ]]; then
    export SEARCH_MAP=true SEARCH_MAP_SYSTEM=true
  else
    export SEARCH_AI_AVD=true SEARCH_HOME=true SEARCH_AI=true
  fi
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
