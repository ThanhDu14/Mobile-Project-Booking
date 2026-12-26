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
name=MapTest$$
port=${MAP_AVD_PORT:-5582}
[[ $port =~ ^[0-9]{4}$ ]]
export ANDROID_SERIAL=emulator-$port
if adb -s "$ANDROID_SERIAL" get-state >/dev/null 2>&1; then exit 1; fi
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
hw.lcd.width=800
hw.lcd.height=1280
hw.lcd.density=160
hw.ramSize=1024
disk.dataPartition.size=3G
image.sysdir.1=system-images/android-34/default/x86_64/
tag.id=default
tag.display=Default
CONFIG
"$ANDROID_HOME/emulator/emulator" -avd "$name" -port "$port" -no-window -no-audio -no-snapshot -no-boot-anim -gpu swiftshader_indirect -feature -Vulkan -memory 1024 -skin 800x1280 -netspeed lte -netdelay lte >"$dir/boot.log" 2>&1 &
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
adb -s "$ANDROID_SERIAL" shell wm size 800x1280
adb shell am get-config | grep sw800dp
adb -s "$ANDROID_SERIAL" emu network status
adb shell cmd uimode night no
sleep 2
adb shell am get-config | grep -v -- "-night-"
status=0
bash scripts/qa/search-emulator.sh --map || status=1
if [[ -n ${MAP_OUTPUT_DIR:-} ]]; then
  mkdir -p "$MAP_OUTPUT_DIR"
  for label in T1 K3 K5; do
    adb exec-out run-as "$pkg" cat "cache/map-$label.png" > "$MAP_OUTPUT_DIR/tablet-$label.png" || status=1
  done
fi
adb shell svc wifi disable
adb shell svc data enable
adb logcat -G 8M
adb logcat -c
sleep 3
bash scripts/qa/search-emulator.sh --lte
exit "$status"
