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
./gradlew -PadminLocalAppId=true -PassistantStorageDeviceTest=true \
  -PadminTestRunner="$runner" assembleDebug assembleDebugAndroidTest --max-workers=2 --console=plain
apk=app/build/outputs/apk/debug/app-debug.apk
tests=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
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
method=directQuestionsSurviveAnOutage
args=()
if [[ -n ${DUBAI_TEST_SESSION:-} ]]; then
  [[ $DUBAI_TEST_SESSION =~ ^[0-9a-f]{64}$ ]]
  method=localProvider
  args=(-e dubaiSession "$DUBAI_TEST_SESSION")
  if [[ -n ${DUBAI_WIFI_HOST:-} ]]; then
    method=wifiSample
    args+=(-e dubaiWifi "$DUBAI_WIFI_HOST" -e dubaiCert "$DUBAI_WIFI_CERT")
  fi
fi
result=$(adb shell am instrument -w -e assistantStorageChecks true \
  "${args[@]}" -e class "com.example.booking_app.feature.assistant.AssistantV2Test#$method" "$testapp/$runner")
echo "$result"
grep -Fq 'OK (1 test)' <<<"$result"
