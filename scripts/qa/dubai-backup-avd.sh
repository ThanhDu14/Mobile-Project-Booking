#!/usr/bin/env bash
# Only runs on a newly created, disposable API 34 AVD. Never targets the connected phone.
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${ANDROID_HOME:?Android SDK required}"
pkg=com.example.booking_app.adminlocal
apk=app/build/outputs/apk/debug/app-debug.apk
tests=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
grep -Fq "\"applicationId\": \"$pkg\"" "$(dirname "$apk")/output-metadata.json"
grep -Fq 'com.example.booking_app.assistantstorage.test' "$(dirname "$tests")/output-metadata.json"
export ANDROID_AVD_HOME
ANDROID_AVD_HOME=$(mktemp -d)
name=DuBaiBackup$$
port=${DUBAI_AVD_PORT:-5582}
[[ $port =~ ^[0-9]{4}$ ]]
export ANDROID_SERIAL=emulator-$port
if adb get-state >/dev/null 2>&1; then exit 1; fi
cleanup() {
  if [[ -n ${pid:-} ]]; then
    if [[ -f "$dir/boot.log" ]]; then tail -4 "$dir/boot.log"; fi
    kill "$pid" 2>/dev/null || true
    wait "$pid" || true
  fi
  rm -rf "$ANDROID_AVD_HOME"
}
trap cleanup EXIT
dir="$ANDROID_AVD_HOME/$name.avd"
mkdir "$dir"
printf 'avd.ini.encoding=UTF-8\npath=%s\ntarget=android-34\n' "$dir" > "$ANDROID_AVD_HOME/$name.ini"
cat > "$dir/config.ini" <<CONFIG
AvdId=$name
avd.ini.displayname=$name
abi.type=x86_64
hw.cpu.arch=x86_64
hw.cpu.ncore=2
hw.lcd.width=480
hw.lcd.height=800
hw.lcd.density=160
hw.ramSize=1024
disk.dataPartition.size=3G
image.sysdir.1=system-images/android-34/default/x86_64/
tag.id=default
tag.display=Default
CONFIG
"$ANDROID_HOME/emulator/emulator" -avd "$name" -port "$port" -no-window -no-audio -no-snapshot -no-boot-anim -gpu swiftshader_indirect -feature -Vulkan -memory 1024 -skin 480x800 >"$dir/boot.log" 2>&1 &
pid=$!
for _ in {1..120}; do
  kill -0 "$pid" 2>/dev/null || { tail "$dir/boot.log"; exit 1; }
  if [[ $(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r') == 1 ]]; then break; fi
  sleep 2
done
[[ $(adb shell getprop sys.boot_completed | tr -d '\r') == 1 ]]
[[ $(adb -s "$ANDROID_SERIAL" emu avd name | sed -n "1p" | tr -d '\r') == "$name" ]]
echo "Ready $name"
adb install -t "$apk"
adb install -t "$tests"
adb shell bmgr enable true
transport=com.android.localtransport/.LocalTransport
adb shell bmgr transport "$transport" | grep -F 'Selected transport'
adb shell bmgr autorestore false
adb shell bmgr list transports
runner=com.example.booking_app.assistantstorage.test/com.example.booking_app.feature.assistant.AssistantStorageTestRunner
instrument() {
  local log
  log=$(adb shell am instrument -w -r -e assistantStorageChecks true -e assistantRunId "$id" \
    -e assistantBackupPhase "$2" -e class "com.example.booking_app.feature.assistant.$1" "$runner")
  if ! grep -q 'OK (' <<<"$log" || grep -q 'STATUS_CODE: -' <<<"$log"; then
    printf '%s\n' "$log" >&2
    exit 1
  fi
  echo "$1 $2 $(grep 'OK (' <<<"$log")"
}
id=$(cat /proc/sys/kernel/random/uuid)
instrument AssistantHistoryFlowTest history
instrument AssistantHistoryRestartTest#writeBeforeProcessExit before
adb shell am force-stop "$pkg"
instrument AssistantHistoryRestartTest#readAfterProcessRestartAndClear after
for transfer in false true; do
  id=$(cat /proc/sys/kernel/random/uuid)
  echo "LocalTransport is_device_transfer=$transfer"
  adb shell settings put secure backup_local_transport_parameters "is_device_transfer=$transfer"
  sleep 2
  [[ $(adb shell settings get secure backup_local_transport_parameters | tr -d '\r') == "is_device_transfer=$transfer" ]]
  instrument AssistantBackupTest seed
  adb shell bmgr backupnow "$pkg" | tee "$dir/result"
  grep -Fq "Package $pkg with result: Success" "$dir/result"
  adb shell bmgr list sets
  [[ $(adb -s "$ANDROID_SERIAL" emu avd name | sed -n "1p" | tr -d '\r') == "$name" ]]
  adb uninstall "$pkg"
  adb install -t "$apk"
  instrument AssistantBackupTest clean
  adb shell bmgr restore 1 "$pkg"
  instrument AssistantBackupTest restored
done
