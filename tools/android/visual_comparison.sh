#!/usr/bin/env bash
# Run with two debug APKs on a disposable API 35 AVD with no existing game installation.
set -euo pipefail
baseline=${1:?Supply the v5 APK}
candidate=${2:?Supply the v6 APK}
out=${3:?Supply an empty evidence directory}
pkg=com.zerotoempire.game
dir=$(dirname "$0")
[[ -s $baseline && -s $candidate ]]
[[ $(adb shell getprop ro.kernel.qemu | tr -d '\r') == 1 ]]
[[ $(adb shell getprop ro.build.version.sdk | tr -d '\r') == 35 ]]
if adb shell pm path "$pkg" | grep -q '^package:'; then
  echo 'Use a fresh AVD without an installed game.' >&2
  exit 1
fi
mkdir "$out"
original_scale=$(adb shell settings get system font_scale | tr -d '\r')
original_size=$(adb shell wm size | tr -d '\r' | awk '/Override/ {print $NF}')
original_density=$(adb shell wm density | tr -d '\r' | awk '/Override/ {print $NF}')
restore_screen() {
  adb shell wm size "${original_size:-reset}"
  adb shell wm density "${original_density:-reset}"
  if [[ $original_scale == null ]]; then
    adb shell settings delete system font_scale
  else
    adb shell settings put system font_scale "$original_scale"
  fi
}
trap restore_screen EXIT

capture_city() {
  local scenario=$1 cash=$2
  local dest="$out/$build/$language-$screen-$scale-$scenario"
  mkdir -p "$dest"
  adb shell am force-stop "$pkg"
  adb shell pm clear "$pkg" >/dev/null
  adb shell am broadcast --include-stopped-packages -n "$pkg/.SmokeSeedReceiver" \
    -a "$pkg.DEBUG_SMOKE_SEED" --es cashText "$cash" --ez expedition "$([[ $scenario == colony ]] && echo true || echo false)" > "$dest/seed.txt"
  adb shell am force-stop "$pkg"
  adb shell run-as "$pkg" mkdir -p shared_prefs
  # The OS locale can differ from the language selected within the game.
  adb shell -T "run-as $pkg sh -c 'cat > shared_prefs/zero_empire_settings.xml'" <<XML
<map><string name="language">$language</string></map>
XML
  adb shell am start -W -n "$pkg/.MainActivity" > "$dest/start.txt"
  sleep 4
  adb shell uiautomator dump /sdcard/empire.xml >/dev/null
  adb exec-out cat /sdcard/empire.xml > "$dest/screen.xml"
  grep -q 'CAPITAL' "$dest/screen.xml"
  if [[ $language == fr ]]; then
    grep -qi 'Dynastie' "$dest/screen.xml"
  else
    grep -qi 'Dynasty' "$dest/screen.xml"
  fi
  adb exec-out screencap -p > "$dest/screen.png"
  adb shell dumpsys gfxinfo "$pkg" reset >/dev/null
  sleep 5
  adb shell dumpsys gfxinfo "$pkg" framestats > "$dest/frames.txt"
  adb shell dumpsys meminfo "$pkg" > "$dest/memory.txt"
  python3 "$dir/parse_emulator_performance.py" --gfxinfo "$dest/frames.txt" \
    --meminfo "$dest/memory.txt" --output "$dest/performance.json"
}

for build in v5 v6; do
  apk=$baseline
  if [[ $build == v6 ]]; then apk=$candidate; fi
  adb install -r "$apk"
  adb shell wm density 320
  for screen in 640x1136 720x1600 824x1830 1200x1920; do
    adb shell wm size "$screen"
    for language in en fr; do
      for scale in 1.0 1.3 1.5; do
        adb shell settings put system font_scale "$scale"
        capture_city opening 10
        if [[ $scale == 1.0 ]]; then
          capture_city industrial 1e6
          capture_city colony 1e37
        fi
      done
    done
  done
done
