#!/usr/bin/env bash
# Only runs on a newly created, disposable API 34 AVD. Never targets the connected phone.
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${ANDROID_HOME:?Android SDK required}"
# --ai uses the same disposable AVD but does not run map timing or access real providers.
ai=false
audit=false
if [[ ${1:-} == --audit || ${1:-} == --manual || ${1:-} == --system ]]; then audit=true; fi
if [[ ${1:-} == --ai || ${1:-} == --review ]]; then ai=true; fi
if [[ ${1:-} == --review ]]; then audit=true; fi
pkg=com.example.booking_app.adminlocal
apk=app/build/outputs/apk/debug/app-debug.apk
tests=app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
grep -Fq "\"applicationId\": \"$pkg\"" "$(dirname "$apk")/output-metadata.json"
grep -Fq 'com.example.booking_app.assistantstorage.test' "$(dirname "$tests")/output-metadata.json"
export ANDROID_AVD_HOME
ANDROID_AVD_HOME=$(mktemp -d)
name=MapTest$$
width=800
height=1280
# SearchFlowTest exercises single-pane navigation. On tablets a card selects a marker.
if [[ ${1:-} == --search ]]; then width=480; height=960; fi
if [[ "$ai" == true || "$audit" == true ]]; then
  name=SearchQa$$
  if [[ ${AI_TABLET:-false} != true ]]; then width=480; height=960; fi
  export SEARCH_QA_AVD_NAME="$name"
fi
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
hw.lcd.width=$width
hw.lcd.height=$height
hw.lcd.density=160
hw.ramSize=1024
disk.dataPartition.size=3G
image.sysdir.1=system-images/android-34/default/x86_64/
tag.id=default
tag.display=Default
CONFIG
"$ANDROID_HOME/emulator/emulator" -avd "$name" -port "$port" -no-window -no-audio -no-snapshot -no-boot-anim -gpu swiftshader_indirect -feature -Vulkan -memory 1024 -skin "${width}x${height}" -netspeed lte -netdelay lte >"$dir/boot.log" 2>&1 &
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
if [[ ${1:-} == --search ]]; then
  bash scripts/qa/search-emulator.sh --stress
  bash scripts/qa/search-emulator.sh
  exit 0
fi
if [[ "$ai" == true || "$audit" == true ]]; then
  # A freshly booted API 34 AVD can have a SIM but no default data route.
  # K21 must reach the host over the virtual radio, not through adb reverse.
  if ! adb shell ip route get 10.0.2.2 >/dev/null 2>&1; then
    adb -s "$ANDROID_SERIAL" emu gsm data home
    adb shell cmd connectivity airplane-mode enable
    sleep 2
    adb shell cmd connectivity airplane-mode disable
    adb shell svc wifi enable
    adb shell svc data enable
  fi
  for _ in {1..30}; do
    if adb shell ip route get 10.0.2.2 >/dev/null 2>&1; then break; fi
    sleep 1
  done
  adb shell ip route get 10.0.2.2 >/dev/null
  adb shell cmd uimode night "${AI_NIGHT:-no}"
  adb shell settings put system screen_off_timeout 600000
  adb shell settings put global window_animation_scale 0
  adb shell settings put global transition_animation_scale 0
  adb shell settings put global animator_duration_scale 0
  sleep 2
  config=$(adb shell am get-config | sed -n '1p')
  echo "$config"
  if [[ ${AI_TABLET:-false} == true ]]; then [[ "$config" == *sw800dp* ]]; fi
  if [[ ${AI_NIGHT:-no} == yes ]]; then [[ "$config" == *-night-* ]]; fi
  status=0
  # Cold test must run first. The AVD and its application cache are fresh.
  if [[ "$audit" == true && ${AI_TABLET:-false} != true && ${AI_NIGHT:-no} == no ]]; then
    bash scripts/qa/search-emulator.sh --map-cold || status=1
  fi
  # Interactive verification starts at the Q10 cluster. Only the operator ends the pause.
  if [[ ${1:-} == --system || ${1:-} == --manual ]]; then
    [[ ${AI_TABLET:-false} == false && ${AI_NIGHT:-no} == no ]]
    bash scripts/qa/search-emulator.sh --map-system || status=1
    if [[ $1 == --manual ]]; then
      bash scripts/qa/search-emulator.sh --map-manual || status=1
    fi
    exit "$status"
  fi
  if [[ "$audit" == true ]]; then
    bash scripts/qa/search-emulator.sh --map-audit || status=1
    if [[ ${AI_TABLET:-false} != true ]]; then
      bash scripts/qa/search-emulator.sh --nearby-empty || status=1
      if [[ ${AI_NIGHT:-no} == no ]]; then
        bash scripts/qa/search-emulator.sh --map-system || status=1
      fi
    fi
    if [[ "$ai" != true ]]; then exit "$status"; fi
  fi
  bash scripts/qa/search-emulator.sh --ai-avd || status=1
  if [[ -n ${AI_OUTPUT_DIR:-} ]]; then
    mkdir -p "$AI_OUTPUT_DIR"
    labels=(K2 K9 K13 K18 K25 K26)
    if [[ ${AI_TABLET:-false} == true ]]; then labels=(K30); fi
    for label in "${labels[@]}"; do
      if adb shell run-as "$pkg" test -s "cache/ai-$label.png"; then
        adb exec-out run-as "$pkg" cat "cache/ai-$label.png" >"$AI_OUTPUT_DIR/022-$label.png"
      else
        echo "Missing capture $label" >&2
        status=1
      fi
    done
  fi
  exit "$status"
fi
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
