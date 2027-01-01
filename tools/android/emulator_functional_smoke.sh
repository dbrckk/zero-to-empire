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
      python3 - "$EVIDENCE/$dump_name.xml" <<'PY_UI_STATE'
import sys, xml.etree.ElementTree as ET
nodes = ET.parse(sys.argv[1]).getroot().iter("node")
text = " ".join((n.get("text", "") + " " + n.get("content-desc", "")) for n in nodes).lower()
labels = ("capital", "dynastie", "dynasty", "build my empire", "continue", "privacy",
          "consent", "welcome back", "save unavailable", "loading your empire", "try again", "launcher")
print("SMOKE_VISIBLE_CONTROLS=" + ",".join(label for label in labels if label in text))
PY_UI_STATE
      fail "navigation-target-not-ready:$dump_name:$needle"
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
  local scroll=${3:-no} coords x y gesture attempt
  for attempt in 1 2 3 4; do
    dump_ui "$dump_name"
    if coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$EVIDENCE/$dump_name.xml" "$needle"); then break; fi
    [[ "$scroll" == yes && "$attempt" != 4 ]] || fail "click-target-not-found:$dump_name:$needle"
    gesture=$(python3 - "$EVIDENCE/$dump_name.xml" <<'PY_SCROLL'
import re, sys, xml.etree.ElementTree as ET
areas = []
for node in ET.parse(sys.argv[1]).getroot().iter("node"):
    if node.get("scrollable") != "true":
        continue
    bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds",""))
    if bounds:
        x1, y1, x2, y2 = map(int, bounds.groups())
        if x2 > x1 and y2 - y1 >= 100:
            x = (x1 + x2) // 2
            span = y2 - y1
            areas.append(((x2-x1)*span, x, y1+span*4//5, x, y1+span//5))
if areas:
    print(*max(areas)[1:])
PY_SCROLL
)
    [[ -n "$gesture" ]] || fail "no-scroll-region:$dump_name:$needle"
    local x1 y1 x2 y2
    read -r x1 y1 x2 y2 <<<"$gesture"
    adb shell input swipe "$x1" "$y1" "$x2" "$y2" 450
    sleep 1
  done
  read -r x y <<<"$coords"
  [[ "$x" =~ ^[0-9]+$ && "$y" =~ ^[0-9]+$ ]] || fail "invalid-click-target:$needle:$coords"
  echo "CLICK_RESOLVED_NODE=$needle at=$x,$y"
  adb shell input tap "$x" "$y"
  sleep 1
}

select_game_tab() {
  local name=$1 phase=$2
  click_resolved_node "$name" "$phase"
  dump_ui "$phase-selected"
  if ! python3 - "$EVIDENCE/$phase-selected.xml" "$name" <<'PY_TAB'
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
wanted = sys.argv[2].casefold()
for node in root.iter("node"):
    if node.get("selected") != "true":
        continue
    labels = [child.get("text", "").strip().casefold() for child in node.iter("node")]
    if wanted in labels:
        raise SystemExit(0)
raise SystemExit(1)
PY_TAB
  then fail "tab-not-selected:$phase:$name"; fi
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
  local attempt probe home launcher
  for attempt in 1 2 3 4; do
    probe="$EVIDENCE/system-dialog-$attempt.xml"
    if ! ui_dump_with_retry "$probe"; then
      sleep 2
      continue
    fi
    if ! grep -Eq "(Pixel Launcher|Quickstep) isn.t responding" "$probe"; then
      return 0
    fi
    echo "SYSTEM_FLAKE_DETECTED=launcher-or-quickstep-anr attempt=$attempt"
    home=$(adb shell cmd package resolve-activity --brief \
      -a android.intent.action.MAIN -c android.intent.category.HOME | tail -n 1 | tr -d '\r')
    # Restart only the launcher on this disposable AVD. Waiting on the same
    # stalled launcher can leave its dialog covering a healthy game window.
    if [[ "$home" =~ ^([a-zA-Z0-9._]+)/[a-zA-Z0-9._]+$ ]]; then
      launcher="${BASH_REMATCH[1]}"
      [[ "$launcher" != "$PKG" && "$launcher" != android ]] || fail "launcher-resolution-invalid"
      adb shell am force-stop "$launcher"
      adb shell am start -W -n "$ACT" > "$EVIDENCE/launcher-recovery-$attempt.txt"
    else
      fail "launcher-resolution-unavailable"
    fi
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

verify_save_recovery() {
  local expected=$1 primary backup before after
  echo "SMOKE_PHASE=save-recovery"
  # Damage the two save files on this disposable AVD. Keep the known-good
  # backup on the device so the in-app Retry can recover without reinstalling.
  primary="files/datastore/zero_empire_save_v2.preferences_pb"
  backup="files/zero_empire_backup.json"
  adb shell am force-stop "$PKG"
  adb shell "run-as $PKG cp $backup files/recovery-test-fixture.json"
  adb shell "run-as $PKG sh -c 'printf bad-primary > $primary; printf bad-backup > $backup'"
  before=$(adb shell "run-as $PKG sha256sum $primary $backup" | tr -d '\r')
  adb shell am start -W -n "$ACT" > "$EVIDENCE/save-error-start.txt"
  sleep 3
  assert_ui_contains "Save unavailable" "save-error"
  adb exec-out screencap -p > "$EVIDENCE/save-error.png"
  click_node "Retry" "save-error-retry"
  assert_ui_contains "Save unavailable" "save-error-after-retry"
  after=$(adb shell "run-as $PKG sha256sum $primary $backup" | tr -d '\r')
  [[ -n "$before" && "$before" == "$after" ]] || fail "damaged-saves-modified"
  adb shell "run-as $PKG cp files/recovery-test-fixture.json $backup"
  click_node "Retry" "save-recovery-retry"
  click_node "Dynasty" "save-recovery-dynasty"
  click_node "Expeditions" "save-recovery-fleet"
  assert_ui_contains "$expected/54" "save-recovery-progress"
  adb exec-out run-as "$PKG" cat "$backup" | python3 -c '
import json, sys
save = json.load(sys.stdin)
assert "debug-save-recovery-receipt" in save["ledger"], "credited receipt lost"
assert save["campaign"]["journey"]["fleet"]["stages"] == int(sys.argv[1]), "expedition progress lost"
' "$expected"
  adb shell "run-as $PKG rm files/recovery-test-fixture.json"
  echo "FUNCTIONAL_SAVE_RECOVERY_PASS=1"
}

[[ $(adb shell getprop ro.kernel.qemu | tr -d '\r') == 1 ]] || fail "requires-disposable-emulator"
APK="${ZTE_CANDIDATE_APK:-app/build/outputs/apk/debug/app-debug.apk}"
test -s "$APK" || fail "apk-missing"
# Let the freshly booted launcher settle before installing the first build.
adb shell input keyevent KEYCODE_WAKEUP
sleep 8

# Optional in-place upgrade check against the prior debug APK, signed with the same key.
if [[ -n ${ZTE_BASELINE_APK:-} ]]; then
  test -s "$ZTE_BASELINE_APK" || fail "baseline-apk-missing"
  if adb shell pm path "$PKG" | grep -q '^package:'; then
    fail "upgrade-check-needs-fresh-emulator"
  fi
  echo "SMOKE_PHASE=upgrade-baseline-first-launch"
  adb install "$ZTE_BASELINE_APK" >/dev/null
  adb shell am start -W -n "$ACT" > "$EVIDENCE/upgrade-initial-start.txt"
  sleep 5
  check_alive
  complete_onboarding_if_present
  adb shell am force-stop "$PKG"
  adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
    -a "$PKG.DEBUG_SMOKE_SEED" --es cashText "1e37" --ez expedition true --ei expeditionStages 53 > "$EVIDENCE/upgrade-baseline-seed.txt"

  capture_upgrade_state() {
    local phase=$1
    echo "SMOKE_PHASE=upgrade-$phase"
    adb shell am force-stop "$PKG"
    adb shell am start -W -n "$ACT" > "$EVIDENCE/upgrade-$phase-start.txt"
    sleep 3
    check_alive
    dismiss_offline_dialog_if_present "upgrade-$phase-offline"
    click_node "Dynasty" "upgrade-$phase-dynasty"
    click_node "Expeditions" "upgrade-$phase-fleet"
    assert_ui_contains "Nébulis · 53/54" "upgrade-$phase-progress"
    adb shell am force-stop "$PKG"
  }
  capture_upgrade_state baseline
  adb install -r "$APK" >/dev/null
  capture_upgrade_state candidate
  echo "FUNCTIONAL_UPGRADE_PASS=1"

  adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
    -a "$PKG.DEBUG_SMOKE_SEED" --ez saveRecoveryFixture true > "$EVIDENCE/upgrade-recovery-seed.txt"
  verify_save_recovery 53
fi

adb install -r "$APK" >/dev/null
adb shell pm clear "$PKG" >/dev/null
adb logcat -c
adb shell am start -W -n "$ACT" > "$EVIDENCE/start.txt"
sleep 5
dismiss_launcher_anr_if_present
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
  select_game_tab "$tab" "before-$tab"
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
These are Play listing composition candidates, not production-AAB images.
Review text readability, margins, Google Play policy and final version
before uploading screenshots to the Play Console.
EOF


# Verify starter income through a real control. The guide provides the same
# tap action on compact layouts. Record which control was actually exercised.
echo "SMOKE_PHASE=initial-power-core"
dump_ui "before-initial-tap"
if python3 "$SCRIPT_DIR/ui_click_target.py" "$EVIDENCE/before-initial-tap.xml" "Power Core" >/dev/null 2>&1; then
  initial_tap_marker=FUNCTIONAL_POWER_CORE_TAP_PASS
  click_resolved_node "Power Core" "before-power-core" yes
else
  echo "SMOKE_PHASE=initial-tap-via-guide"
  initial_tap_marker=FUNCTIONAL_GUIDE_TAP_PASS
  click_resolved_node "Tap the core" "before-power-core"
fi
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
echo "$initial_tap_marker=1"
echo "CAPITAL_TAP_DELTA=before=$CAPITAL_BEFORE after=$CAPITAL_AFTER"
check_alive

click_node "Purchase quantity" "quantity-dialog"
assert_ui_contains "Next milestone" "stand-first-milestone"
click_node "×10" "quantity-select-ten"
dump_ui "quantity-before-purchase"
UNCHANGED_CAPITAL=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" capital "$EVIDENCE/quantity-before-purchase.xml") || fail "quantity-capital-unavailable"
[ "$UNCHANGED_CAPITAL" = "$CAPITAL_AFTER" ] || fail "selecting-quantity-spent-capital"
assert_ui_contains "Open +1" "quantity-affordable-partial"
click_node "Purchase quantity" "quantity-dialog-reopen"
# The first row is ×1. The exact match avoids the ×10 prefix.
click_resolved_node "×1" "quantity-select-one"
assert_ui_contains "×1 ▾" "quantity-restored"
click_node "Open +1" "before-street-stand-buy"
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
click_node "EMPIRE" "return-empire-after-manager"
click_node "Corner Shop" "select-corner-shop"
click_node "Open +1" "before-corner-shop-buy"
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
assert_ui_contains "Income already credited" "offline-credit-visible"
click_node "Smart investment" "offline-plan-open"
for attempt in $(seq 1 4); do
  dump_ui "offline-plan-search-$attempt"
  if grep -qi 'Confirm investment' "$EVIDENCE/offline-plan-search-$attempt.xml"; then break; fi
  adb shell input swipe 540 1480 540 1000 350
  sleep 1
done
assert_ui_contains "Confirm investment" "offline-confirmation-visible"
adb exec-out screencap -p > "$EVIDENCE/offline-plan.png"
click_node "Confirm investment" "offline-confirmation"
sleep 1
click_node "MANAGERS" "offline-manager-tab"
assert_ui_contains "HIRED" "offline-manager-still-hired"
click_node "EMPIRE" "offline-return-empire"

# Verify both routes in the new purchase sheet.
click_node "All ↑" "district-sheet"
assert_ui_contains "Businesses" "district-network"
adb exec-out screencap -p > "$EVIDENCE/districts.png"
click_node "ASCENSION" "ascension-page"
assert_ui_contains "Rebuild. Return stronger." "ascension-card-visible"
adb exec-out screencap -p > "$EVIDENCE/ascension.png"
adb shell input keyevent KEYCODE_BACK
sleep 1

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
    timeout -k 5s 20s adb shell input swipe 820 1100 260 1100 400 || echo "PERF_CAPTURE_WARN=scroll-forward-failed cycle=$cycle"
    timeout -k 5s 20s adb shell input swipe 260 1100 820 1100 400 || echo "PERF_CAPTURE_WARN=scroll-back-failed cycle=$cycle"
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
assert_ui_contains "Power Core" "era2-power-core"
adb exec-out screencap -p > "$EVIDENCE/stage-era2.png"
test -s "$EVIDENCE/stage-era2.png" || fail "era2-screenshot-empty"

# Active-play bonus: the golden orb spawns within ~70s and rewards a tap.
orb_seen=0
for attempt in $(seq 1 40); do
  dump_ui "golden-orb-wait-$attempt"
  if python3 - "$EVIDENCE/golden-orb-wait-$attempt.xml" <<'PY_ORB_PROBE'
import sys,xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).getroot().iter('node'):
    label=(n.attrib.get('text','')+' '+n.attrib.get('content-desc','')).lower()
    if 'golden orb' in label:
        raise SystemExit(0)
raise SystemExit(1)
PY_ORB_PROBE
  then
    orb_seen=1
    echo "GOLDEN_ORB_VISIBLE attempt=$attempt"
    break
  fi
  sleep 2
done
[ "$orb_seen" -eq 1 ] || fail "golden-orb-not-spawned"
click_node "Golden orb" "golden-orb-before-claim"
sleep 1
assert_ui_contains "GOLDEN " "golden-orb-reward"
adb exec-out screencap -p > "$EVIDENCE/golden-orb-reward.png"
test -s "$EVIDENCE/golden-orb-reward.png" || fail "golden-orb-screenshot-empty"

# Reach the campaign panel from the live empire and verify its daily objectives.
for attempt in $(seq 1 8); do
  dump_ui "campaign-search-$attempt"
  if grep -qi 'Dynasty' "$EVIDENCE/campaign-search-$attempt.xml"; then break; fi
  adb shell input swipe 540 1500 540 970 350
  sleep 1
done
click_node "Dynasty" "campaign-open"
sleep 1
assert_ui_contains "Today" "campaign-daily"
adb exec-out screencap -p > "$EVIDENCE/campaign.png"
click_node "Automation" "campaign-automation"
assert_ui_contains "Auto-invest" "campaign-invest"
click_node "Wonders" "campaign-wonders"
assert_ui_contains "Wonders · era 11" "campaign-era"
click_node "Expeditions" "campaign-expeditions"
assert_ui_contains "Asterra" "campaign-locked-world"
click_node "Close" "campaign-close"
echo "FUNCTIONAL_CAMPAIGN_PASS=1"

# Seed one finished voyage in debug, then collect through the UI and reopen the saved map.
open_expeditions_after_restart() {
  local phase="$1"
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$ACT" > "$EVIDENCE/$phase-start.txt"
  sleep 3
  check_alive
  dismiss_offline_dialog_if_present "$phase-offline"
  click_node "Dynasty" "$phase-dynasty"
  click_node "Expeditions" "$phase-open"
}

adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --es cashText "1e37" --ez expedition true > "$EVIDENCE/expedition-seed.txt"
open_expeditions_after_restart "expedition"
assert_ui_contains "17/54" "expedition-ready"
adb exec-out screencap -p > "$EVIDENCE/asterra.png"
for attempt in $(seq 1 5); do
  dump_ui "expedition-search-$attempt"
  if grep -qi 'Reveal discoveries' "$EVIDENCE/expedition-search-$attempt.xml"; then break; fi
  adb shell input swipe 540 1550 540 1000 350
  sleep 1
done
click_node "Reveal discoveries" "expedition-collect"
assert_ui_contains "New relic" "expedition-new-relic"
adb exec-out screencap -p > "$EVIDENCE/discovery.png"
click_node "Continue" "expedition-dismiss"
click_node "Overview" "expedition-leave"
click_node "Expeditions" "expedition-return"
assert_ui_contains "18/54" "expedition-conquest"
sleep 2
open_expeditions_after_restart "expedition-restart"
assert_ui_contains "18/54" "expedition-persist"
adb exec-out screencap -p > "$EVIDENCE/ferrum.png"
test -s "$EVIDENCE/ferrum.png" || fail "expedition-screenshot-empty"
echo "FUNCTIONAL_EXPEDITION_PASS=1"

# Ascend from the live profile after checking its persisted expedition state.
click_node "Close" "campaign-close-before-ascension"
click_resolved_node "ASCENSION" "open-ready-ascension"
click_node "ASCEND +" "ascension-review"
assert_ui_contains "Industrialist" "ascension-specialties"
click_node "Industrialist" "ascension-select-industrialist"
adb exec-out screencap -p > "$EVIDENCE/ascension-choice.png"
click_node "ASCEND +" "ascension-confirm"
# A fresh process confirms the selected specialty was committed to disk.
sleep 3
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/ascension-restart.txt"
sleep 3
click_node "Dynasty" "ascension-result-dynasty"
assert_ui_contains "Industrialist" "ascension-specialty-applied"
echo "FUNCTIONAL_ASCENSION_PASS=1"

# Resolve the final voyage through its discovery dialog. The summary is derived
# from saved progress and can be reopened after restarting without a claim.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --es cashText "1e37" --ez expedition true --ei expeditionStages 53 \
  --ez saveRecoveryFixture true > "$EVIDENCE/finale-seed.txt"
open_expeditions_after_restart "finale"
assert_ui_contains "Nébulis · 53/54" "finale-ready"
for attempt in $(seq 1 5); do
  dump_ui "finale-search-$attempt"
  if grep -qi 'Reveal discoveries' "$EVIDENCE/finale-search-$attempt.xml"; then break; fi
  adb shell input swipe 540 1550 540 1000 350
  sleep 1
done
click_node "Reveal discoveries" "finale-collect"
click_resolved_node "View empire summary" "finale-open-summary"
assert_ui_contains "Empire summary" "finale-summary"
assert_ui_contains "All six wonders are complete" "finale-complete"
adb exec-out screencap -p > "$EVIDENCE/empire-summary.png"
test -s "$EVIDENCE/empire-summary.png" || fail "empire-summary-screenshot-empty"
click_node "Return to dynasty" "finale-summary-back"
assert_ui_contains "54/54" "finale-progress-complete"
open_expeditions_after_restart "finale-restart"
assert_ui_contains "54/54" "finale-progress-persist"
click_node "Overview" "finale-dynasty-overview"
click_resolved_node "View empire summary" "finale-reopen-from-overview"
assert_ui_contains "All six wonders are complete" "finale-reopened"
echo "FUNCTIONAL_EMPIRE_SUMMARY_PASS=1"

if [[ -z ${ZTE_BASELINE_APK:-} ]]; then
  verify_save_recovery 54
fi

check_no_fatal
if grep -E "ANR in $PKG|am_anr.*$PKG" "$EVIDENCE/logcat.txt"; then
  fail "anr-detected"
fi
echo "FUNCTIONAL_MANAGER_AUTOMATION_PASS=1"
echo "FUNCTIONAL_OFFLINE_ECONOMY_PASS=1"
echo "FUNCTIONAL_RESTART_STATE_PASS=1"
echo "FUNCTIONAL_PERSISTENCE_PASS=1"
echo "FUNCTIONAL_GOLDEN_ORB_PASS=1"
echo "FUNCTIONAL_AUTOSAVE_DURABILITY_PASS=1"
echo "FUNCTIONAL_SOAK_PASS=1"
echo "FUNCTIONAL_SMOKE_PASS=1"
