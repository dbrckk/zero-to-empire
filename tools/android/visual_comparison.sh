#!/usr/bin/env bash
# Compare two debug APKs on a disposable API 35 AVD with no existing game installation.
set -euo pipefail
baseline=${1:?Supply the baseline APK}
candidate=${2:?Supply the candidate APK}
out=${3:?Supply a new evidence directory}
pkg=com.zerotoempire.game
dir=$(dirname "$0")
source "$dir/ui_dump_retry.sh"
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

tap_label() {
  local name=$1
  local path=$2
  local coordinates x y
  ui_dump_with_retry "$path"
  coordinates=$(python3 "$dir/ui_click_target.py" "$path" "$name")
  read -r x y <<<"$coordinates"
  adb shell input tap "$x" "$y"
  sleep 1
}

capture_game() {
  local scenario=$1 cash=$2
  local dest="$out/$build/$language-$screen-$scale-$scenario"
  mkdir -p "$dest"
  adb shell am force-stop "$pkg"
  adb shell pm clear "$pkg" >/dev/null
  local seed_args=()
  case "$scenario" in
    asterra) seed_args=(--ez expedition true --ei expeditionStages 17) ;;
    ferrum) seed_args=(--ez expedition true --ei expeditionStages 35) ;;
    nebulis) seed_args=(--ez expedition true --ei expeditionStages 53) ;;
  esac
  adb shell am broadcast --include-stopped-packages -n "$pkg/.SmokeSeedReceiver" \
    -a "$pkg.DEBUG_SMOKE_SEED" --es cashText "$cash" "${seed_args[@]}" > "$dest/seed.txt"
  adb shell am force-stop "$pkg"
  adb shell run-as "$pkg" mkdir -p shared_prefs
  adb shell -T "run-as $pkg sh -c 'cat > shared_prefs/zero_empire_settings.xml'" <<XML
<map><string name="language">$language</string></map>
XML
  adb shell am start -W -n "$pkg/.MainActivity" > "$dest/start.txt"
  sleep 3

  local dynasty=Dynasty next='Next business' expeditions=Expeditions wonders=Wonders
  if [[ $language == fr ]]; then
    dynasty=Dynastie
    next='Commerce suivant'
    expeditions=Expéditions
    wonders=Merveilles
  fi
  local title=CAPITAL
  case "$scenario" in
    industrial) title='Industrial Age|Ère industrielle' ;;
    wonder)
      tap_label "$dynasty" "$dest/city.xml"
      tap_label "$wonders" "$dest/dynasty.xml"
      title="$wonders ·"
      ;;
    asterra|ferrum|nebulis)
      tap_label "$dynasty" "$dest/city.xml"
      tap_label "$expeditions" "$dest/dynasty.xml"
      case "$scenario" in
        asterra) title='Asterra.*17/54' ;;
        ferrum) title='Ferrum.*35/54' ;;
        nebulis) title='Nébulis.*53/54' ;;
      esac
      ;;
  esac
  ui_dump_with_retry "$dest/screen.xml"
  grep -Ei "$title" "$dest/screen.xml" >/dev/null
  adb exec-out screencap -p > "$dest/screen.png"
  test -s "$dest/screen.png"

  # Capture idle rendering separately from repeated district interaction.
  adb shell dumpsys gfxinfo "$pkg" reset >/dev/null
  sleep 5
  adb shell dumpsys gfxinfo "$pkg" framestats > "$dest/frames.txt"
  adb shell dumpsys meminfo "$pkg" > "$dest/memory.txt"
  python3 "$dir/parse_emulator_performance.py" --gfxinfo "$dest/frames.txt" \
    --meminfo "$dest/memory.txt" --output "$dest/performance.json"

  if [[ $scenario == industrial ]]; then
    local coordinates x y
    coordinates=$(python3 "$dir/ui_click_target.py" "$dest/screen.xml" "$next")
    read -r x y <<<"$coordinates"
    adb shell dumpsys gfxinfo "$pkg" reset >/dev/null
    for _ in {1..10}; do
      adb shell input tap "$x" "$y"
    done
    adb shell dumpsys gfxinfo "$pkg" framestats > "$dest/district-frames.txt"
    adb shell dumpsys meminfo "$pkg" > "$dest/district-memory.txt"
    python3 "$dir/parse_emulator_performance.py" --gfxinfo "$dest/district-frames.txt" \
      --meminfo "$dest/district-memory.txt" --output "$dest/district-performance.json"

    local open='Open +1' buy='Buy +1'
    if [[ $language == fr ]]; then
      open='Ouvrir +1'
      buy='Acheter +1'
    fi
    adb shell dumpsys gfxinfo "$pkg" reset >/dev/null
    tap_label "$open" "$dest/purchase-first.xml"
    # Keep the sample below the first milestone, so the offered action stays in the city.
    ui_dump_with_retry "$dest/after-purchase.xml"
    coordinates=$(python3 "$dir/ui_click_target.py" "$dest/after-purchase.xml" "$buy")
    read -r x y <<<"$coordinates"
    for _ in {1..5}; do
      adb shell input tap "$x" "$y"
      sleep 0.3
    done
    adb shell dumpsys gfxinfo "$pkg" framestats > "$dest/purchase-frames.txt"
    adb shell dumpsys meminfo "$pkg" > "$dest/purchase-memory.txt"
    python3 "$dir/parse_emulator_performance.py" --gfxinfo "$dest/purchase-frames.txt" \
      --meminfo "$dest/purchase-memory.txt" --output "$dest/purchase-performance.json"
  fi
}

for build in baseline candidate; do
  apk=$baseline
  if [[ $build == candidate ]]; then apk=$candidate; fi
  adb install -r "$apk"
  adb shell wm density 320
  for screen in 640x1136 824x1830 1200x1920; do
    adb shell wm size "$screen"
    for language in en fr; do
      for scale in 1.0 1.3 2.0; do
        adb shell settings put system font_scale "$scale"
        capture_game opening 10
        if [[ $scale == 1.0 ]]; then
          capture_game industrial 1e6
          capture_game wonder 1e37
          capture_game asterra 1e37
          if [[ $build == candidate ]]; then
            capture_game ferrum 1e37
            capture_game nebulis 1e37
          fi
        fi
      done
    done
  done
  adb uninstall "$pkg"
done
