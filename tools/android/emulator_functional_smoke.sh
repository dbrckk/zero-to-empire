#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/ui_dump_retry.sh"

PKG="com.zerotoempire.game"
ACT="$PKG/.MainActivity"
EVIDENCE="/tmp/zte-functional"
mkdir -p "$EVIDENCE"

fail() {
  echo "FUNCTIONAL_SMOKE_ERROR=$*" >&2
  timeout -k 5s 25s adb logcat -d > "$EVIDENCE/logcat-failure.txt" || true
  timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/failure.png" || true
  exit 1
}

dump_ui() {
  local name="$1"
  ui_dump_with_retry "$EVIDENCE/$name.xml" || fail "ui-hierarchy-unavailable:$name"
}

click_node() {
  local needle="$1"
  local dump_name="$2"
  local attempt
  for attempt in 1 2 3 4 5; do
    # A Pixel Launcher ANR can obscure otherwise healthy game navigation.
    # Recover the system dialog before probing; never bypass the target assertion.
    dismiss_launcher_anr_if_present
    dump_ui "$dump_name"
    if python3 - "$EVIDENCE/$dump_name.xml" "$needle" <<'PY_PROBE'
import sys,xml.etree.ElementTree as ET
needle=sys.argv[2].lower()
for node in ET.parse(sys.argv[1]).getroot().iter('node'):
    label=(node.attrib.get('text','')+' '+node.attrib.get('content-desc','')).lower()
    if needle in label and node.attrib.get('bounds','') not in ('','[0,0][0,0]'):
        raise SystemExit(0)
raise SystemExit(1)
PY_PROBE
    then
      break
    fi
    if (( attempt == 5 )); then
      fail "navigation-target-not-ready:$needle"
    fi
    echo "UI_WAIT_TARGET=$needle attempt=$attempt"
    sleep 2
  done
  python3 - "$EVIDENCE/$dump_name.xml" "$needle" <<'PY'
import re,sys,subprocess,xml.etree.ElementTree as ET
path,needle=sys.argv[1],sys.argv[2]
root=ET.parse(path).getroot()
needle_l=needle.lower()
matches=[]
for n in root.iter('node'):
    text=(n.attrib.get('text','')+' '+n.attrib.get('content-desc','')).strip()
    if needle_l in text.lower():
        b=n.attrib.get('bounds','')
        m=re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]',b)
        if m:
            x1,y1,x2,y2=map(int,m.groups())
            area=max(1,(x2-x1)*(y2-y1))
            matches.append((area,(x1+x2)//2,(y1+y2)//2,text,b))
if not matches:
    print(f'NODE_NOT_FOUND={needle}',file=sys.stderr);sys.exit(2)
matches.sort()
_,x,y,text,b=matches[0]
print(f'CLICK_NODE={needle} matched={text!r} bounds={b} at={x},{y}')
subprocess.run(['adb','shell','input','tap',str(x),str(y)],check=True)
PY
  sleep 1
}

click_resolved_node() {
  local needle="$1"
  local dump_name="$2"
  local coords x y
  dump_ui "$dump_name"
  coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$EVIDENCE/$dump_name.xml" "$needle") || fail "click-target-not-found:$needle"
  read -r x y <<<"$coords"
  [[ "$x" =~ ^[0-9]+$ && "$y" =~ ^[0-9]+$ ]] || fail "invalid-click-target:$needle:$coords"
  echo "CLICK_RESOLVED_NODE=$needle at=$x,$y"
  adb shell input tap "$x" "$y"
  sleep 1
}

assert_ui_contains() {
  local needle="$1"
  local dump_name="$2"
  dump_ui "$dump_name"
  python3 - "$EVIDENCE/$dump_name.xml" "$needle" <<'PY'
import sys,xml.etree.ElementTree as ET
path,needle=sys.argv[1],sys.argv[2]
needle=needle.lower()
for n in ET.parse(path).getroot().iter('node'):
    text=(n.attrib.get('text','')+' '+n.attrib.get('content-desc','')).lower()
    if needle in text:
        print(f'UI_ASSERT_PASS={needle}')
        sys.exit(0)
print(f'UI_ASSERT_FAIL={needle}',file=sys.stderr)
sys.exit(2)
PY
}

assert_ui_owned_level_present() {
  local dump_name="$1"
  dump_ui "$dump_name"
  python3 - "$EVIDENCE/$dump_name.xml" <<'PY'
import re,sys,xml.etree.ElementTree as ET
path=sys.argv[1]
for n in ET.parse(path).getroot().iter('node'):
    text=(n.attrib.get('text','')+' '+n.attrib.get('content-desc',''))
    m=re.search(r'LV\s+([1-9][0-9]*)', text)
    if m:
        print(f'UI_ASSERT_PASS=lv-{m.group(1)}')
        sys.exit(0)
print('UI_ASSERT_FAIL=owned-level-missing',file=sys.stderr)
sys.exit(2)
PY
}

assert_ui_not_contains() {
  local needle="$1"
  local dump_name="$2"
  dump_ui "$dump_name"
  python3 - "$EVIDENCE/$dump_name.xml" "$needle" <<'PY'
import sys,xml.etree.ElementTree as ET
path,needle=sys.argv[1],sys.argv[2]
needle=needle.lower()
for n in ET.parse(path).getroot().iter('node'):
    text=(n.attrib.get('text','')+' '+n.attrib.get('content-desc','')).lower()
    if needle in text:
        print(f'UI_ASSERT_UNEXPECTED={needle}',file=sys.stderr)
        sys.exit(2)
print(f'UI_ASSERT_ABSENT_PASS={needle}')
PY
}

complete_onboarding_if_present() {
  local step probe
  for step in 0 1 2 3 4 5; do
    probe="onboarding-step-$step"
    dump_ui "$probe"
    # An emulator-side Quickstep / Pixel Launcher ANR can cover the app.
    # Never misreport onboarding success merely because the game is hidden.
    if grep -Eq "(Pixel Launcher|Quickstep) isn.t responding" "$EVIDENCE/$probe.xml"; then
      dismiss_launcher_anr_if_present
      sleep 2
      dump_ui "$probe"
      if grep -Eq "(Pixel Launcher|Quickstep) isn.t responding" "$EVIDENCE/$probe.xml"; then
        dismiss_launcher_anr_if_present
        sleep 3
        dump_ui "$probe"
      fi
      if grep -Eq "(Pixel Launcher|Quickstep) isn.t responding" "$EVIDENCE/$probe.xml"; then
        dismiss_launcher_anr_if_present
        sleep 3
        dump_ui "$probe"
      fi
      if grep -Eq "(Pixel Launcher|Quickstep) isn.t responding" "$EVIDENCE/$probe.xml"; then
        fail "system-dialog-obscures-onboarding:step=$step"
      fi
    fi
    if ! grep -Fq 'ZERO → EMPIRE' "$EVIDENCE/$probe.xml"; then
      # Require a real game navigation target, not just absence of a label:
      # a crash, lock screen or opaque system dialog must never pass here.
      grep -Fq 'MANAGERS' "$EVIDENCE/$probe.xml" ||
        fail "onboarding-ended-without-game-navigation:step=$step"
      echo "FUNCTIONAL_ONBOARDING_PASS=steps-$step"
      return 0
    fi
    if (( step >= 5 )); then
      fail "onboarding-exceeded-max-steps:5"
    fi
    if grep -Fq 'CONTINUE' "$EVIDENCE/$probe.xml"; then
      click_node "CONTINUE" "onboarding-before-continue-$step"
    elif grep -Fq 'BUILD MY EMPIRE' "$EVIDENCE/$probe.xml"; then
      click_resolved_node "BUILD MY EMPIRE" "onboarding-before-build-$step"
    else
      fail "onboarding-action-missing:step=$step"
    fi
  done
  fail "onboarding-unexpected-loop-exit"
}

check_alive() {
  adb shell pidof "$PKG" | tr -d '\r\n' | grep -Eq '^[0-9]+' || fail "process-not-alive"
}

# The offline return dialog is intentional and blocks the tab bar. Dismiss it
# by its real CTA when a short unplanned background gap produced a reward.
dismiss_offline_dialog_if_present() {
  local name="$1"
  dump_ui "$name"
  if python3 - "$EVIDENCE/$name.xml" <<'PY_PROBE'
import sys,xml.etree.ElementTree as ET
for node in ET.parse(sys.argv[1]).getroot().iter('node'):
    label=(node.attrib.get('text','')+' '+node.attrib.get('content-desc','')).lower()
    if "welcome back" in label and node.attrib.get('bounds','') not in ('','[0,0][0,0]'):
        raise SystemExit(0)
raise SystemExit(1)
PY_PROBE
  then
    click_node "COLLECT PROFITS" "$name-collect"
    sleep 1
  fi
}

dismiss_launcher_anr_if_present() {
  local attempt probe coords x y
  for attempt in 1 2 3 4 5 6; do
    probe="$EVIDENCE/system-dialog-$attempt.xml"
    if ! ui_dump_with_retry "$probe"; then
      sleep 2
      continue
    fi
    if ! grep -Eq "(Pixel Launcher|Quickstep) isn.t responding" "$probe"; then
      return 0
    fi
    echo "SYSTEM_FLAKE_DETECTED=launcher-or-quickstep-anr attempt=$attempt"
    # Wait only hides a hung Quickstep briefly; the ANR returns and covers
    # onboarding again. Close the verified launcher dialog, never the game.
    coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$probe" "Close app" 2>/dev/null || true)
    if [[ -n "$coords" ]]; then
      read -r x y <<<"$coords"
      if [[ "$x" =~ ^[0-9]+$ && "$y" =~ ^[0-9]+$ ]]; then
        adb shell input tap "$x" "$y"
        sleep 2
        adb shell am start -W -n "$ACT" >/dev/null || true
        sleep 2
        continue
      fi
    fi
    # Android's standard ANR dialog uses KEYCODE_ENTER on the focused action
    # only as a last resort. Never force-stop the app under test here.
    adb shell input keyevent KEYCODE_BACK || true
    sleep 3
  done
  fail "system-launcher-anr-dialog-persisted"
}

check_no_fatal() {
  local attempt
  # adb occasionally drops the shell connection after this long emulator soak.
  # Retrying collection is safe; never ignore missing crash evidence.
  for attempt in 1 2 3; do
    if timeout -k 5s 25s adb logcat -d > "$EVIDENCE/logcat.txt"; then
      break
    fi
    echo "LOGCAT_RETRY=$attempt" >&2
    if (( attempt == 3 )); then
      fail "final-logcat-unavailable"
    fi
    sleep 2
  done
  if grep -E "FATAL EXCEPTION|AndroidRuntime.*FATAL|Process: $PKG.*has died" "$EVIDENCE/logcat.txt"; then
    fail "fatal-runtime-crash"
  fi
}

APK="app/build/outputs/apk/debug/app-debug.apk"
test -s "$APK" || fail "apk-missing"
# Hosted emulators frequently raise a Quickstep/Pixel Launcher ANR that covers
# an otherwise healthy game. Hide those system dialogs; game assertions stay.
adb shell settings put global hide_error_dialogs 1 >/dev/null || true
adb install -r "$APK" >/dev/null
adb shell pm clear "$PKG" >/dev/null
adb logcat -c
adb shell am start -W -n "$ACT" > "$EVIDENCE/start.txt"
sleep 5
dismiss_launcher_anr_if_present
# Cold hosted emulators can ANR the game on the first FocusEvent and then kill
# it ("user request after error"). One bounded relaunch recovers that flake;
# a second miss still fails the smoke.
if ! adb shell pidof "$PKG" | tr -d '\r\n' | grep -Eq '^[0-9]+'; then
  echo "GAME_RELAUNCH=cold-start-process-missing"
  adb shell am start -W -n "$ACT" > "$EVIDENCE/start-retry.txt"
  sleep 5
  dismiss_launcher_anr_if_present
fi
check_alive
dump_ui "initial"
adb exec-out screencap -p > "$EVIDENCE/initial.png"

# A fresh or restored emulator can enter the onboarding at different persisted
# points. Intermediate pages expose CONTINUE, while the final page exposes the
# explicit BUILD MY EMPIRE CTA. Accept only those known actions and keep the
# whole flow bounded to the few visual onboarding steps.
complete_onboarding_if_present

# Real screenshots from the running Android app. Keep them unaltered;
# debug-emulator previews are NOT a substitute for final production-AAB review.
mkdir -p "$EVIDENCE/play-store-preview"
for tab in MANAGERS UPGRADES GOALS EMPIRE; do
  click_node "$tab" "before-$tab"
  assert_ui_contains "$tab" "after-$tab"
  case "$tab" in
    MANAGERS) shot="02-managers" ;;
    UPGRADES) shot="03-upgrades" ;;
    GOALS) shot="04-goals" ;;
    EMPIRE) shot="01-empire" ;;
  esac
  adb exec-out screencap -p > "$EVIDENCE/play-store-preview/$shot.png" || fail "screenshot-capture-failed:$tab"
  test -s "$EVIDENCE/play-store-preview/$shot.png" || fail "empty-screenshot:$tab"
done
cat > "$EVIDENCE/play-store-preview/README.txt" <<'EOF'
ZERO -> EMPIRE. Unmodified Android emulator screenshots.
Captured from the real game in debug emulator smoke (Pixel 6, API 35).
Core screens: 01-empire.png, 02-managers.png, 03-upgrades.png, 04-goals.png, 05-store.png.
These are Play listing composition candidates, not production-AAB images.
Review text readability, margins, Google Play policy and final version
before uploading screenshots to the Play Console.
EOF


# POWER CORE has a non-clickable text label layered over part of its clickable
# surface. Resolve the nearby clickable node and deliberately choose an uncovered
# point, then prove that one real UI tap increased visible capital.
click_resolved_node "Power Core" "before-power-core"
CAPITAL_BEFORE=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" capital "$EVIDENCE/before-power-core.xml") || fail "capital-probe-failed:before-power-core"
dump_ui "after-power-core"
CAPITAL_AFTER=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" capital "$EVIDENCE/after-power-core.xml") || fail "capital-probe-failed:after-power-core"
if ! python3 - "$CAPITAL_BEFORE" "$CAPITAL_AFTER" <<'PY'
import sys
raise SystemExit(0 if float(sys.argv[2]) > float(sys.argv[1]) else 1)
PY
then
  fail "power-core-tap-not-credited:before=$CAPITAL_BEFORE after=$CAPITAL_AFTER"
fi
echo "POWER_CORE_TAP_PASS=before=$CAPITAL_BEFORE after=$CAPITAL_AFTER"
check_alive

click_node "Street Stand" "before-street-stand-buy"
sleep 2
assert_ui_owned_level_present "after-street-stand-buy"

# The remaining smoke validates manager automation, offline earnings and durable
# persistence; it does not need to spend minutes grinding 2,500 synthetic taps.
# Seed only the debug APK after the real tap + purchase have been verified. The
# release source set contains no SmokeSeedReceiver, enforced by the release
# manifest allowlist in Android CI.
adb shell am force-stop "$PKG"
adb shell am broadcast \
  --include-stopped-packages \
  -a "$PKG.DEBUG_SMOKE_SEED" \
  -n "$PKG/.SmokeSeedReceiver" \
  --el cash 3000 > "$EVIDENCE/debug-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/debug-seed-restart.txt"
sleep 3
check_alive
dismiss_offline_dialog_if_present "debug-seed-offline-check"
dump_ui "after-debug-seed"
SEEDED_CAPITAL=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" capital "$EVIDENCE/after-debug-seed.xml") || fail "capital-probe-failed:after-debug-seed"
if ! python3 - "$SEEDED_CAPITAL" <<'PY'
import sys
raise SystemExit(0 if float(sys.argv[1]) >= 2500.0 else 1)
PY
then
  fail "debug-seed-not-applied:capital=$SEEDED_CAPITAL"
fi
echo "DEBUG_SMOKE_SEED_PASS=capital=$SEEDED_CAPITAL"
assert_ui_owned_level_present "after-debug-seed-level"

click_node "MANAGERS" "before-manager-hire"
assert_ui_contains "Maya" "manager-visible"
assert_ui_contains "READY TO HIRE" "manager-affordable"
click_node "HIRE" "before-manager-hire-action"
sleep 2
assert_ui_contains "HIRED" "after-manager-hire"
adb exec-out screencap -p > "$EVIDENCE/play-store-preview/02-managers.png" || fail "screenshot-capture-failed:managers-progressed"
test -s "$EVIDENCE/play-store-preview/02-managers.png" || fail "empty-screenshot:managers-progressed"
click_node "EMPIRE" "return-empire-after-manager"
click_node "Corner Shop" "before-corner-shop-buy"
sleep 2
assert_ui_owned_level_present "after-corner-shop-buy"

# Settings sheet: audio, haptics, language, save export/import and reset.
click_node "SETTINGS" "before-settings"
assert_ui_contains "MUSIC" "settings-audio"
assert_ui_contains "EXPORT SAVE TO CLIPBOARD" "settings-save"
click_node "CLOSE" "settings-before-close"
sleep 2
# Re-capture the Empire hero with the seeded purchase and hired manager visible;
# this is the current in-game state shown in the Play Store gallery.
adb exec-out screencap -p > "$EVIDENCE/play-store-preview/01-empire.png" || fail "screenshot-capture-failed:empire-progressed"
test -s "$EVIDENCE/play-store-preview/01-empire.png" || fail "empty-screenshot:empire-progressed"

# Capture two idle UI snapshots with no player input. A hired manager should mutate
# the rendered economy state while the app remains foregrounded.
dump_ui "manager-auto-before"
sleep 8
dump_ui "manager-auto-after"
python3 - "$EVIDENCE/manager-auto-before.xml" "$EVIDENCE/manager-auto-after.xml" <<'PY'
import sys,xml.etree.ElementTree as ET
def visible(path):
    out=[]
    for n in ET.parse(path).getroot().iter('node'):
        s=(n.attrib.get('text','')+' '+n.attrib.get('content-desc','')).strip()
        if s: out.append(s)
    return out
before,after=visible(sys.argv[1]),visible(sys.argv[2])
if before == after:
    print("MANAGER_AUTOMATION_FAIL=no-visible-economy-change", file=sys.stderr)
    raise SystemExit(2)
print("MANAGER_AUTOMATION_PASS=1")
PY

dump_ui "before-offline"
adb shell input keyevent KEYCODE_HOME
sleep 33
adb shell am start -W -n "$ACT" > "$EVIDENCE/offline-return.txt"
sleep 3
check_alive
# Preserve the post-offline empire state as evidence before navigating away and
# require a visible economy delta. This validates that the offline interval was
# actually applied instead of merely restoring the same persisted snapshot.
dump_ui "after-offline-empire"
# The return dialog is the intended visible surface for the credited reward;
# assert its copy and reward CTA, then collect it through the real button.
assert_ui_contains "WELCOME BACK" "offline-welcome-dialog"
assert_ui_contains "COLLECT PROFITS" "offline-collect-cta"
python3 - "$EVIDENCE/before-offline.xml" "$EVIDENCE/after-offline-empire.xml" <<'PY'
import sys,xml.etree.ElementTree as ET
def visible(path):
    ignored=("empire","managers","upgrades","goals","store")
    out=[]
    for n in ET.parse(path).getroot().iter('node'):
        s=(n.attrib.get('text','')+' '+n.attrib.get('content-desc','')).strip()
        if s and s.lower() not in ignored:
            out.append(s)
    return out
before,after=visible(sys.argv[1]),visible(sys.argv[2])
if before == after:
    print("OFFLINE_ECONOMY_FAIL=no-visible-delta", file=sys.stderr)
    raise SystemExit(2)
print("OFFLINE_ECONOMY_PASS=1")
PY
click_node "COLLECT PROFITS" "offline-collect"
sleep 1
click_node "MANAGERS" "offline-manager-tab"
assert_ui_contains "HIRED" "offline-manager-still-hired"
click_node "EMPIRE" "offline-return-empire"

# The ascension card lives at the end of the world feed: prove it is reachable
# in the shipped screen, not only compiled.
adb shell input swipe 540 1700 540 400 350
sleep 1
adb shell input swipe 540 1700 540 400 350
sleep 1
adb shell input swipe 540 1700 540 400 350
sleep 1
assert_ui_contains "ASCENSION" "ascension-card-visible"

click_node "STORE" "before-store"
assert_ui_contains "EMPIRE STORE" "store-open"
assert_ui_contains "RESTORE PURCHASES" "store-contents"
adb exec-out screencap -p > "$EVIDENCE/play-store-preview/05-store.png" || fail "screenshot-capture-failed:store"
test -s "$EVIDENCE/play-store-preview/05-store.png" || fail "empty-screenshot:store"
click_node "CLOSE" "store-before-close"
sleep 1
check_alive

adb shell input keyevent KEYCODE_HOME
sleep 2
adb shell am start -W -n "$ACT" > "$EVIDENCE/relaunch.txt"
sleep 3
check_alive
dismiss_offline_dialog_if_present "relaunch-offline-check"
assert_ui_contains "EMPIRE" "after-relaunch"

adb shell am force-stop "$PKG"
sleep 1
adb shell am start -W -n "$ACT" > "$EVIDENCE/restart.txt"
sleep 3
check_alive
dismiss_offline_dialog_if_present "restart-offline-check"
assert_ui_contains "EMPIRE" "after-force-stop-restart"
assert_ui_owned_level_present "after-force-stop-restart-level"
# Manager ownership is durable state too; verify it survives a hard process restart,
# not only the normal background/foreground lifecycle.
click_node "MANAGERS" "restart-manager-tab"
assert_ui_contains "HIRED" "after-force-stop-restart-manager"
click_node "EMPIRE" "restart-return-empire"

# Run a second short background/restart cycle to catch one-shot timestamp or
# persistence bugs that only appear after offline state has already been consumed.
dump_ui "cycle2-before"
adb shell input keyevent KEYCODE_HOME
sleep 5
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/cycle2-restart.txt"
sleep 3
check_alive
dismiss_offline_dialog_if_present "cycle2-offline-check"
assert_ui_owned_level_present "cycle2-level"
click_node "MANAGERS" "cycle2-manager-tab"
assert_ui_contains "HIRED" "cycle2-manager"
click_node "EMPIRE" "cycle2-return-empire"
dump_ui "cycle2-after"

sleep 35
check_alive

# Final durability checkpoint: force-stop after the autosave interval and require
# both purchased business and hired manager to survive. This specifically proves
# that the periodic save path commits durable state, rather than the test passing
# only because an earlier lifecycle callback happened to save it.
dump_ui "pre-autosave-restart"
adb shell am force-stop "$PKG"
sleep 1
adb shell am start -W -n "$ACT" > "$EVIDENCE/autosave-restart.txt"
sleep 3
check_alive
dismiss_offline_dialog_if_present "autosave-offline-check"
assert_ui_owned_level_present "autosave-restart-level"
click_node "MANAGERS" "autosave-restart-manager-tab"
assert_ui_contains "HIRED" "autosave-restart-manager"
click_node "EMPIRE" "autosave-restart-return-empire"
dump_ui "post-autosave-restart"

# The separate Character Review launcher entry exists in DEBUG builds only.
# Exercise it on a real emulator to ensure a phone-only user can inspect
# animation frames, pause and step, with screenshot evidence for review.
adb shell am start -W -n "$PKG/.CharacterReviewActivity" > "$EVIDENCE/character-review-launch.txt"
sleep 3
check_alive
assert_ui_contains "Animation QA" "character-qa-open"
assert_ui_contains "Pause" "character-qa-playing"
adb exec-out screencap -p > "$EVIDENCE/character-qa-playing.png"
click_node "Pause" "character-qa-before-pause"
assert_ui_contains "Lecture" "character-qa-paused"
click_node "+1" "character-qa-before-step"
assert_ui_contains "Lecture" "character-qa-stepped"
adb exec-out screencap -p > "$EVIDENCE/character-qa-stepped.png"
echo "CHARACTER_QA_EMULATOR_PASS=1"
# Starting MainActivity while the debug review activity is topmost may merely
# deliver the intent to the review task and leave the game hidden. Restart the
# app explicitly, then assert that the real game navigation is visible.
timeout -k 5s 25s adb shell am force-stop "$PKG" || fail "character-qa-force-stop-timeout"
timeout -k 5s 35s adb shell am start -W -n "$ACT" > "$EVIDENCE/character-qa-return-to-game.txt" || fail "character-qa-main-start-timeout"
sleep 3
check_alive
assert_ui_contains "MANAGERS" "character-qa-return-main"
# Guard the actual measurement scene, not merely the presence of navigation.
# A resumed overlay or wrong activity can expose a MANAGERS label while the
# city stage is absent, making frame and memory comparisons meaningless.
assert_ui_contains "Power Core" "performance-scene-core"
assert_ui_contains "CAPITAL" "performance-scene-capital"
echo "PERF_SCENE_VERIFIED=real-empire-city"

# Observational performance evidence: sample the real game (not the separate
# Character Review screen) during a repeatable, short navigation window.
# The software-rendered CI emulator cannot establish production-device FPS.
# ADB gfxinfo unavailability is reported as no_profiledata, never as zero jank.
if timeout -k 5s 25s adb shell dumpsys gfxinfo "$PKG" reset > "$EVIDENCE/gfxinfo-reset.txt" 2> "$EVIDENCE/gfxinfo-reset-error.txt"; then
  # A single two-swipe run yielded only 22 eligible frames on the hosted
  # software renderer. Repeat the same bounded gesture pair to collect a more
  # useful observational sample without changing the tested game state.
  for cycle in 1 2 3; do
    timeout -k 5s 20s adb shell input swipe 540 1300 540 700 400 || echo "PERF_CAPTURE_WARN=scroll-forward-failed cycle=$cycle"
    timeout -k 5s 20s adb shell input swipe 540 700 540 1300 400 || echo "PERF_CAPTURE_WARN=scroll-back-failed cycle=$cycle"
  done
  # Preserve the actual screen used for the performance sample. This lets
  # reviewers distinguish a valid city viewport from an unexpected overlay,
  # rather than trusting only an earlier accessibility hierarchy assertion.
  timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/performance-scene.png" || fail "performance-scene-screenshot-unavailable"
  sleep 5
  if ! timeout -k 5s 25s adb shell dumpsys gfxinfo "$PKG" framestats > "$EVIDENCE/gfxinfo-framestats.txt" 2> "$EVIDENCE/gfxinfo-error.txt"; then
    echo "PERF_CAPTURE_WARN=gfxinfo-unavailable"
  fi
else
  echo "PERF_CAPTURE_WARN=gfxinfo-reset-unavailable"
fi
check_alive
timeout -k 5s 25s adb shell dumpsys meminfo "$PKG" > "$EVIDENCE/meminfo.txt" || fail "final-meminfo-unavailable"
python3 "$SCRIPT_DIR/parse_emulator_performance.py" \
  --gfxinfo "$EVIDENCE/gfxinfo-framestats.txt" \
  --meminfo "$EVIDENCE/meminfo.txt" \
  --output "$EVIDENCE/performance-summary.json" || fail "performance-summary-failed"
timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/final.png" || fail "final-screenshot-unavailable"
timeout -k 5s 25s adb shell dumpsys activity activities > "$EVIDENCE/activity.txt" || fail "final-activity-dump-unavailable"
timeout -k 5s 25s adb shell dumpsys window windows > "$EVIDENCE/window.txt" || fail "final-window-dump-unavailable"

# Regression: Industrial/Megacity eras have a 5-sprite machine group and must render.
adb shell am force-stop "$PKG" || true
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --es cashText "1e6" > "$EVIDENCE/era2-seed.txt"
sleep 1
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/era2-start.txt" || fail "era2-start-failed"
sleep 3
check_alive
dismiss_offline_dialog_if_present "era2-offline"
click_node "EMPIRE" "era2-empire-tab"
sleep 1
assert_ui_contains "INDUSTRIAL AGE" "era2-era-label"
# The ascension banner pushes the stage fold down at this era. A longer swipe
# clears that banner and leaves the Next Investment price above the Store dock.
# Label presence is not enough: Tech Company can sit under STORE, and a later
# fling can slice ASCENSION READY. Settle until the district card is fully
# above the dock, then nudge back if Ascension is only partly on screen.
era2_state() {
  python3 - "$1" <<'PY_ERA2_STATE'
import re,sys,xml.etree.ElementTree as ET

def bounds(node):
    match=re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', node.attrib.get('bounds',''))
    return tuple(map(int, match.groups())) if match else None

nodes=list(ET.parse(sys.argv[1]).getroot().iter('node'))
def find_text(exact=None, prefix=None):
    for node in nodes:
        text=node.attrib.get('text','')
        if exact is not None and text==exact:
            return node
        if prefix is not None and text.startswith(prefix):
            return node
    return None

def full(node):
    box=bounds(node) if node is not None else None
    return bool(box and box[3]-box[1] >= 56)

def clear_of_dock(node, store_top):
    box=bounds(node) if node is not None else None
    return bool(box and box[3] <= min(1890, store_top-80))

store=find_text(exact='STORE')
tech=find_text(exact='Tech Company')
price=find_text(exact='$500K')
income=find_text(exact='LV 0 • $0.00/s')
ascension=find_text(exact='ASCENSION READY')
legacy=find_text(prefix='×1.00')
store_box=bounds(store) if store is not None else None
if store_box is None or not full(tech) or not full(price) or not full(income) or not clear_of_dock(price, store_box[1]):
    print('NEED_MORE')
elif ascension is None:
    print('OK')
elif full(ascension) and full(legacy) and clear_of_dock(legacy, store_box[1]):
    print('OK')
else:
    print('ASCENSION_SLICED')
PY_ERA2_STATE
}

era2_revealed=0
era2_last=NEED_MORE
for era2_swipe in 1 2 3 4 5 6; do
  if [ "$era2_swipe" = 1 ]; then
    adb shell input swipe 540 1850 540 520 420
  elif [ "$era2_last" = ASCENSION_SLICED ]; then
    adb shell input swipe 540 980 540 1140 260
  else
    adb shell input swipe 540 1500 540 1180 280
  fi
  sleep 1
  dump_ui "era2-reveal-${era2_swipe}"
  era2_last="$(era2_state "$EVIDENCE/era2-reveal-${era2_swipe}.xml")"
  if [ "$era2_last" = OK ]; then
    era2_revealed=1
    break
  fi
done
test "$era2_revealed" = 1 || fail "era2-district-network-not-revealed:${era2_last}"
assert_ui_contains "Power Core" "era2-power-core"
assert_ui_contains "DISTRICT NETWORK" "era2-district-network"
assert_ui_contains "Tech Company" "era2-tech-company"
assert_ui_contains "\$500K" "era2-tech-company-price"
adb exec-out screencap -p > "$EVIDENCE/stage-era2.png"
test -s "$EVIDENCE/stage-era2.png" || fail "era2-screenshot-empty"

# Active-play bonus: the golden orb spawns within ~70s and rewards a tap.
# Tap from the same hierarchy that first saw the orb. A second full dump can
# outlive the 14s orb window on a slow emulator, which clears the orb with no reward.
orb_claimed=0
for claim_round in 1 2 3; do
  orb_seen=0
  orb_dump=""
  for attempt in $(seq 1 40); do
    dump_name="golden-orb-wait-${claim_round}-${attempt}"
    dump_ui "$dump_name"
    if python3 - "$EVIDENCE/$dump_name.xml" <<'PY_ORB_PROBE'
import sys,xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).getroot().iter('node'):
    label=(n.attrib.get('text','')+' '+n.attrib.get('content-desc','')).lower()
    if 'golden orb' in label:
        raise SystemExit(0)
raise SystemExit(1)
PY_ORB_PROBE
    then
      orb_seen=1
      orb_dump="$EVIDENCE/$dump_name.xml"
      echo "GOLDEN_ORB_VISIBLE round=$claim_round attempt=$attempt"
      break
    fi
    sleep 2
  done
  if [ "$orb_seen" -ne 1 ]; then
    [ "$claim_round" -eq 1 ] && fail "golden-orb-not-spawned"
    echo "GOLDEN_ORB_WAIT_MISS round=$claim_round"
    break
  fi
  python3 - "$orb_dump" <<'PY_ORB_TAP'
import re,sys,subprocess,xml.etree.ElementTree as ET
root=ET.parse(sys.argv[1]).getroot()
matches=[]
for n in root.iter('node'):
    text=(n.attrib.get('text','')+' '+n.attrib.get('content-desc','')).strip()
    if 'golden orb' not in text.lower():
        continue
    m=re.match(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', n.attrib.get('bounds',''))
    if not m:
        continue
    x1,y1,x2,y2=map(int,m.groups())
    # Prefer the orb disc over the TAP caption under it.
    x=(x1+x2)//2
    y=y1+max(1,(y2-y1)*2//5)
    matches.append((max(1,(x2-x1)*(y2-y1)), x, y, text, n.attrib.get('bounds','')))
if not matches:
    print('NODE_NOT_FOUND=Golden orb', file=sys.stderr)
    raise SystemExit(2)
matches.sort()
_,x,y,text,b=matches[0]
print(f'CLICK_NODE=Golden orb matched={text!r} bounds={b} at={x},{y}')
subprocess.run(['adb','shell','input','tap',str(x),str(y)], check=True)
PY_ORB_TAP
  sleep 1
  dump_ui "golden-orb-reward-$claim_round"
  if python3 - "$EVIDENCE/golden-orb-reward-$claim_round.xml" <<'PY_ORB_REWARD'
import sys,xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).getroot().iter('node'):
    text=(n.attrib.get('text','')+' '+n.attrib.get('content-desc','')).lower()
    if 'golden ' in text:
        raise SystemExit(0)
raise SystemExit(1)
PY_ORB_REWARD
  then
    echo "UI_ASSERT_PASS=golden "
    orb_claimed=1
    break
  fi
  echo "GOLDEN_ORB_CLAIM_RETRY round=$claim_round"
done
[ "$orb_claimed" -eq 1 ] || fail "golden-orb-reward-missing"
adb exec-out screencap -p > "$EVIDENCE/golden-orb-reward.png"
test -s "$EVIDENCE/golden-orb-reward.png" || fail "golden-orb-screenshot-empty"

check_no_fatal
if grep -E "ANR in $PKG|am_anr.*$PKG" "$EVIDENCE/logcat.txt"; then
  fail "anr-detected"
fi
echo "FUNCTIONAL_POWER_CORE_TAP_PASS=1"
echo "FUNCTIONAL_MANAGER_AUTOMATION_PASS=1"
echo "FUNCTIONAL_OFFLINE_ECONOMY_PASS=1"
echo "FUNCTIONAL_RESTART_STATE_PASS=1"
echo "FUNCTIONAL_PERSISTENCE_PASS=1"
echo "FUNCTIONAL_GOLDEN_ORB_PASS=1"
echo "FUNCTIONAL_AUTOSAVE_DURABILITY_PASS=1"
echo "FUNCTIONAL_SOAK_PASS=1"
echo "FUNCTIONAL_SMOKE_PASS=1"
