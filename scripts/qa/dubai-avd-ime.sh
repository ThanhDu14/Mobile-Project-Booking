#!/usr/bin/env bash
# Run the Android keyboard test at four real window configurations on a test AVD.
set -euo pipefail
cd "$(dirname "$0")/../.."
: "${DUBAI_QA_APK_PAIR:?Build and pin the isolated APKs first}"
[[ ${ANDROID_SERIAL:-} =~ ^emulator-[0-9]+$ ]]
[[ $(adb shell getprop ro.kernel.qemu | tr -d '\r') == 1 ]]
[[ $(adb shell wm density | tr -d '\r') == "Physical density: 160" ]]
[[ $(adb shell wm size | tr -d '\r') != *Override* ]]
old=$(adb shell cmd uimode night | tr -d '\r' | awk '{print $NF}')
[[ $old == yes || $old == no || $old == auto ]]
cleanup() {
  adb shell wm size reset || true
  adb shell cmd uimode night "$old" || true
}
trap cleanup EXIT
for width in 360 600; do
  adb shell wm size "${width}x960"
  for night in no yes; do
    adb shell cmd uimode night "$night"
    ready=no
    for _ in {1..20}; do
      sleep .5
      config=$(adb shell am get-config | sed -n '1p' | tr -d '\r')
      [[ $config == *"-w${width}dp-"* ]] || continue
      if [[ $night == yes ]]; then
        [[ $config == *-night-* ]] || continue
      else
        [[ $config != *-night-* ]] || continue
      fi
      ready=yes
      break
    done
    echo "$config"
    [[ $ready == yes ]]
    bash scripts/qa/dubai-device.sh keyboard
    adb logcat -d -v raw -s DuBaiQA:I | grep -E '^(T051 imeTop=|imeToStableCardMs=)' | tail -3
  done
done
