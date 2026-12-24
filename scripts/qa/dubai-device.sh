#!/usr/bin/env bash
# Use a separate no-launcher APK. Refuse to replace anything on the device.
set -euo pipefail
cd "$(dirname "$0")/../.."
runner=com.example.booking_app.feature.assistant.AssistantStorageTestRunner
app=com.example.booking_app.adminlocal
testapp=com.example.booking_app.assistantstorage.test
adb get-state | grep -qx device
user=$(adb shell am get-current-user | tr -d '\r')
[[ $user == 0 ]]
installed=$(adb shell pm list packages --user 0 | tr -d '\r')
for pkg in "$app" "$testapp"; do
  if grep -Fxq "package:$pkg" <<<"$installed"; then
    echo "Package already present: $pkg" >&2
    exit 1
  fi
done
apk=app/build/outputs/apk/debug/app-debug.apk
tests=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
# A prebuilt pair lets constrained machines finish Gradle before starting Firebase.
# Pin both files and still check package IDs and isolation before installation.
if [[ -n ${DUBAI_QA_APK_PAIR:-} ]]; then
  [[ $DUBAI_QA_APK_PAIR =~ ^[0-9a-f]{64}$ ]]
  actual=$(sha256sum "$apk" "$tests" | sha256sum | cut -d' ' -f1)
  [[ $actual == "$DUBAI_QA_APK_PAIR" ]] || { echo "DuBai QA APK pair changed" >&2; exit 1; }
else
  ./gradlew -PadminLocalAppId=true -PassistantStorageDeviceTest=true \
    -PadminTestRunner="$runner" assembleDebug assembleDebugAndroidTest --max-workers=1 --console=plain
fi
[[ $(apkanalyzer manifest application-id "$apk") == "$app" ]]
[[ $(apkanalyzer manifest application-id "$tests") == "$testapp" ]]
manifest=$(apkanalyzer manifest print "$apk")
[[ $manifest != *FirebaseInitProvider* && $manifest != *android.intent.category.LAUNCHER* ]]
cleanup() {
  if [[ ${testsInstalled:-} == yes ]]; then adb uninstall "$testapp" || true; fi
  adb uninstall "$app" || true
}
adb install --user 0 -t --no-incremental "$apk"
trap cleanup EXIT
adb install --user 0 -t --no-incremental "$tests"
testsInstalled=yes
if [[ ${1:-} == rehearsal ]]; then
  result=$(adb shell am instrument -w -e assistantStorageChecks true \
    -e class 'com.example.booking_app.feature.assistant.AssistantV2Test#rehearseFiveSessions' "$testapp/$runner")
  echo "$result"
  grep -Fq 'OK (1 test)' <<<"$result"
  exit 0
fi
if [[ ${1:-} == keyboard ]]; then
  result=$(adb shell am instrument -w -e assistantStorageChecks true \
    -e class 'com.example.booking_app.feature.assistant.AssistantV2Test#keyboardSendAndCardLeadToTheRequestedGrid' "$testapp/$runner")
  echo "$result"
  grep -Fq 'OK (1 test)' <<<"$result"
  exit 0
fi
if [[ ${1:-} == v22 ]]; then
  result=$(adb shell am instrument -w -e assistantStorageChecks true \
    -e class com.example.booking_app.feature.assistant.AssistantV22DeviceTest "$testapp/$runner")
  echo "$result"
  grep -Fq 'OK (3 tests)' <<<"$result"
  exit 0
fi
if [[ ${1:-} == screens || ${1:-} == t051 ]]; then
  dir=${2:?Expected a new evidence directory}
  mkdir "$dir"
  suite=com.example.booking_app.feature.assistant
  cases="$suite.AssistantScreensUiTest,$suite.AssistantV2Test#directQuestionsSurviveAnOutage"
  cases+=",$suite.AssistantV2Test#switchingAccountPreventsCrossUserBookingsAndWritesNothing"
  expected=3
  if [[ $1 == t051 ]]; then
    cases+=",$suite.AssistantV2Test#keyboardSendAndCardLeadToTheRequestedGrid,$suite.AssistantV22DeviceTest"
    expected=7
  fi
  result=$(adb shell am instrument -w -e assistantStorageChecks true -e dubaiCapture true \
    -e class "$cases" "$testapp/$runner")
  echo "$result"
  grep -Fq "OK ($expected tests)" <<<"$result"
  for name in dubai-{360,600}-{light,dark}{,-loading,-timeout,-result}.png; do
    adb exec-out run-as "$app" cat "files/$name" >"$dir/$name"
    test -s "$dir/$name"
  done
  exit 0
fi
method=directQuestionsSurviveAnOutage
args=()
if [[ -n ${DUBAI_TEST_SESSION:-} ]]; then
  [[ $DUBAI_TEST_SESSION =~ ^[0-9a-f]{64}$ ]]
  method=localProvider
  args=(-e dubaiSession "$DUBAI_TEST_SESSION")
  if [[ ${DUBAI_LOOPBACK_50:-} == 1 ]]; then
    [[ -z ${DUBAI_WIFI_HOST:-} ]]
    method=loopbackSample
    args+=(-e dubaiLoopback50 true)
  elif [[ -n ${DUBAI_WIFI_HOST:-} ]]; then
    method=wifiSample
    args+=(-e dubaiWifi "$DUBAI_WIFI_HOST" -e dubaiCert "$DUBAI_WIFI_CERT")
  fi
fi
result=$(adb shell am instrument -w -e assistantStorageChecks true \
  "${args[@]}" -e class "com.example.booking_app.feature.assistant.AssistantV2Test#$method" "$testapp/$runner")
echo "$result"
grep -Fq 'OK (1 test)' <<<"$result"
