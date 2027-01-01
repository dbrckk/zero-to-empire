#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
source "$SCRIPT_DIR/ui_dump_retry.sh"

PKG="com.zerotoempire.game"
ACT="$PKG/.MainActivity"
MODE="${1:-journey}"
case "$MODE" in
  journey) EVIDENCE="/tmp/zte-functional" ;;
  first-session)
    EVIDENCE="$(mktemp -d /tmp/zte-first-session.XXXXXX)"
    # This mode installs a debug APK and clears its data. Reject any handset.
    adb_serial="$(adb get-serialno)"
    if [[ ! "$adb_serial" =~ ^emulator-[0-9]+$ ]] ||
       [[ "$(adb -s "$adb_serial" shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]]; then
      echo "First-session timing requires an isolated Android emulator." >&2
      exit 2
    fi
    export ANDROID_SERIAL="$adb_serial"
    PACE_ROUTE="${ZTE_FIRST_SESSION_ROUTE:-guided}"
    case "$PACE_ROUTE" in
      guided|stand-only|guided-fast) ;;
      *) echo "Unsupported first-session route: $PACE_ROUTE" >&2; exit 2 ;;
    esac
    ;;

  progression) EVIDENCE="/tmp/zte-functional/progression" ;;
  rewards|postcard)
    EVIDENCE="/tmp/zte-functional/$MODE"
    adb_serial="$(adb get-serialno)"
    if [[ ! "$adb_serial" =~ ^emulator-[0-9]+$ ]] ||
       [[ "$(adb -s "$adb_serial" shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]]; then
      echo "This replay requires an isolated Android emulator." >&2
      exit 2
    fi
    export ANDROID_SERIAL="$adb_serial"
    ;;
  districts|districts-base|noah-choice|late-frontier|districts-tail|districts-expansion) EVIDENCE="/tmp/zte-functional/$MODE" ;;
  investment) EVIDENCE="/tmp/zte-functional/investment" ;;
  *) echo "Unsupported smoke mode: $MODE" >&2; exit 2 ;;
esac
mkdir -p "$EVIDENCE"
if [[ "$MODE" == districts-tail || "$MODE" == noah-choice || "$MODE" == late-frontier ]]; then
  adb_serial="$(adb get-serialno)"
  if [[ ! "$adb_serial" =~ ^emulator-[0-9]+$ ]] ||
     [[ "$(adb -s "$adb_serial" shell getprop ro.kernel.qemu | tr -d '\r')" != 1 ]]; then
    echo "District replay requires an isolated Android emulator." >&2
    exit 2
  fi
  export ANDROID_SERIAL="$adb_serial"
fi

fail() {
  echo "FUNCTIONAL_SMOKE_ERROR=$*" >&2
  # A disconnected emulator cannot supply an app screenshot. Preserve host
  # evidence before the workflow stops or replaces that emulator.
  if [[ "$(timeout -k 2s 6s adb get-state 2>/dev/null || true)" != device ]]; then
    {
      timeout -k 2s 6s adb devices -l || true
      free -m || true
      ps -C qemu-system-x86_64,emulator,adb -o pid,etimes,stat,rss,comm || true
      if [[ -r /sys/fs/cgroup/memory.events ]]; then cat /sys/fs/cgroup/memory.events; fi
    } > "$EVIDENCE/transport-failure.txt" 2>&1
    exit 1
  fi
  timeout -k 5s 25s adb logcat -d > "$EVIDENCE/logcat-failure.txt" || true
  timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/failure.png" || true
  exit 1
}

dump_ui() {
  local name="$1"
  if ! ui_dump_with_retry "$EVIDENCE/$name.xml"; then
    local device_state
    device_state=$(timeout -k 2s 6s adb get-state 2>/dev/null || true)
    [[ "$device_state" == device ]] || fail "emulator-transport-unavailable:$name"
    fail "ui-hierarchy-unavailable:$name"
  fi
}

# Both paths start in the actual City list. Search from a fresh hierarchy
# after each gesture so a dock or moving card cannot intercept a stale tap.
seek_city_ascension() {
  local mode="$1" prefix="$2"
  local attempt action
  local -a gesture
  for attempt in {1..9}; do
    dump_ui "$prefix-$attempt"
    action=$(python3 - "$EVIDENCE/$prefix-$attempt.xml" "$PKG" "$mode" <<'PY_ASCENSION'
import re, sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()

def rect(node):
    m = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    return tuple(map(int, m.groups())) if m else (0, 0, 0, 0)

views = [n for n in root.iter("node") if n.get("scrollable") == "true" and n.get("package") == sys.argv[2]]
if not views:
    sys.exit(2)
viewport = max(views, key=lambda n: (rect(n)[2] - rect(n)[0]) * (rect(n)[3] - rect(n)[1]))
x1, y1, x2, y2 = rect(viewport)
height = y2 - y1
if height <= 0 or x2 <= x1:
    sys.exit(2)
mode = sys.argv[3]
for node in viewport.iter("node"):
    if mode in ("card", "postcard"):
        expected = "Rebuild. Return stronger." if mode == "card" else "Preview my city card"
        if node.get("text") == expected:
            _, top, _, bottom = rect(node)
            if y1 <= top < bottom <= y2 and bottom - top >= height * .02:
                print("found")
                sys.exit(0)
        continue
    if node.get("clickable") != "true" or node.get("enabled") != "true":
        continue
    if not any(n.get("text") == "Ascension progress" for n in node.iter("node")):
        continue
    left, top, right, bottom = rect(node)
    cx, cy = (left + right) // 2, (top + bottom) // 2
    if right > left and bottom > top and x1 < cx < x2 and y1 + height * .08 < cy < y2 - height * .12:
        print("tap", cx, cy)
        sys.exit(0)
# Scroll from the quiet side of the list, outside most buttons and the
# central city controls. Coordinates follow the measured dock-safe viewport.
x = x1 + (x2 - x1) * 6 // 100
print("swipe", x, y1 + height * 83 // 100, x, y1 + height * 25 // 100, 450)
PY_ASCENSION
    ) || fail "$prefix-city-viewport-not-found"
    read -r -a gesture <<<"$action"
    case "${gesture[0]}" in
      found)
        cp "$EVIDENCE/$prefix-$attempt.xml" "$EVIDENCE/$prefix.xml"
        return
        ;;
      tap)
        adb shell input "${gesture[@]}"
        return
        ;;
      swipe)
        (( attempt < 9 )) || fail "$prefix-not-visible"
        adb shell input "${gesture[@]}"
        sleep 1
        ;;
      *) fail "$prefix-invalid-gesture" ;;
    esac
  done
}

click_node() {
  local needle="$1"
  local dump_name="$2"
  local attempt
  for attempt in 1 2 3 4 5; do
    # Inspect the same hierarchy for both the system dialog and the target.
    dump_ui_with_launcher_recovery "$dump_name"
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
            if x2 <= x1 or y2 <= y1 or n.get("enabled") != "true":
                continue
            area=(x2-x1)*(y2-y1)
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
  shift 2
  dump_ui "$dump_name"
  coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$EVIDENCE/$dump_name.xml" "$needle" "$@") || fail "click-target-not-found:$needle"
  read -r x y <<<"$coords"
  [[ "$x" =~ ^[0-9]+$ && "$y" =~ ^[0-9]+$ ]] || fail "invalid-click-target:$needle:$coords"
  echo "CLICK_RESOLVED_NODE=$needle at=$x,$y"
  adb shell input tap "$x" "$y"
  sleep 1
}

# Labels that should coexist use one UI hierarchy dump, without dropping any
# assertion or the individual evidence names used when diagnosing a failure.
assert_ui_snapshot() {
  local name="$1"
  shift
  dump_ui "$name"
  python3 - "$EVIDENCE/$name.xml" "$@" <<'PY_SNAPSHOT'
import pathlib, shutil, sys, xml.etree.ElementTree as ET
snapshot = pathlib.Path(sys.argv[1])
labels = [
    (node.get("text", "") + " " + node.get("content-desc", "")).lower()
    for node in ET.parse(snapshot).iter("node")
]
pairs = sys.argv[2:]
if not pairs or len(pairs) % 2:
    raise SystemExit("expected pairs of assertion text and evidence name")
for needle, name in zip(pairs[::2], pairs[1::2]):
    target = snapshot.with_name(name + ".xml")
    if target != snapshot:
        shutil.copyfile(snapshot, target)
    if not any(needle.lower() in label for label in labels):
        print(f"UI_ASSERT_FAIL={needle.lower()}", file=sys.stderr)
        raise SystemExit(2)
    print(f"UI_ASSERT_PASS={needle.lower()}")
PY_SNAPSHOT
}

assert_ui_contains() {
  assert_ui_snapshot "$2" "$1" "$2"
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

check_alive() {
  adb shell pidof "$PKG" | tr -d '\r\n' | grep -Eq '^[0-9]+' || fail "process-not-alive"
}

# The offline return dialog is intentional and blocks the tab bar. Dismiss it
# by its real CTA when a short unplanned background gap produced a reward.
dismiss_offline_dialog_if_present() {
  local name="$1" title="${2:-WELCOME BACK}" action="${3:-CONTINUE TO EMPIRE}"
  dump_ui "$name"
  if python3 - "$EVIDENCE/$name.xml" "$title" <<'PY_PROBE'
import sys,xml.etree.ElementTree as ET
for node in ET.parse(sys.argv[1]).getroot().iter('node'):
    label=(node.attrib.get('text','')+' '+node.attrib.get('content-desc','')).lower()
    if sys.argv[2].lower() in label and node.attrib.get('bounds','') not in ('','[0,0][0,0]'):
        raise SystemExit(0)
raise SystemExit(1)
PY_PROBE
  then
    click_node "$action" "$name-collect"
    sleep 1
  fi
}

is_launcher_anr() {
  grep -Eq "(Pixel Launcher|Quickstep) isn.t responding" "$1"
}

dump_ui_with_launcher_recovery() {
  local name="$1"
  local captured="$EVIDENCE/$name.xml"
  dump_ui "$name"
  if is_launcher_anr "$captured"; then
    dismiss_launcher_anr_if_present "$captured"
    dump_ui "$name"
  fi
}

dismiss_launcher_anr_if_present() {
  local first_probe="$1"
  local attempt probe coords x y
  for attempt in 1 2 3 4 5 6; do
    probe="$EVIDENCE/system-dialog-$attempt.xml"
    if (( attempt == 1 )); then
      cp "$first_probe" "$probe"
    elif ! ui_dump_with_retry "$probe"; then
      sleep 2
      continue
    fi
    if ! is_launcher_anr "$probe"; then
      return 0
    fi
    # Waiting repeatedly opens the same emulator launcher ANR. Only close a
    # confirmed Android-owned launcher dialog, never a game or unrelated ANR.
    if ! coords=$(python3 - "$probe" <<'PY_LAUNCHER'
import re, sys, xml.etree.ElementTree as ET
nodes = list(ET.parse(sys.argv[1]).iter("node"))
titles = {"Quickstep isn't responding", "Pixel Launcher isn't responding"}
if not any(n.get("package") == "android" and n.get("resource-id") == "android:id/alertTitle"
           and n.get("text") in titles for n in nodes):
    raise SystemExit(1)
for n in nodes:
    if n.get("package") != "android" or n.get("resource-id") != "android:id/aerr_close":
        continue
    match = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
    if match:
        x1, y1, x2, y2 = map(int, match.groups())
        if x2 > x1 and y2 > y1:
            print((x1 + x2) // 2, (y1 + y2) // 2)
            raise SystemExit(0)
raise SystemExit(2)
PY_LAUNCHER
); then
      fail "launcher-anr-close-unavailable"
    fi
    read -r x y <<<"$coords"
    echo "SYSTEM_FLAKE_RECOVERY=close-emulator-launcher attempt=$attempt"
    adb shell input tap "$x" "$y" || fail "launcher-anr-close-tap-failed"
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

purchase_mode_radio() {
  python3 - "$1" "$2" "${3:-MAX}" "${4:-300}" <<'PY_MODE'
import re, sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
for radio in root.iter("node"):
    if radio.get("checkable") != "true" or not any(
        n.get("text") == sys.argv[3] for n in radio.iter("node")
    ):
        continue
    if sys.argv[2] == "checked":
        raise SystemExit(0 if radio.get("checked") == "true" else 1)
    bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", radio.get("bounds", ""))
    if bounds and radio.get("clickable") == "true":
        x1, y1, x2, y2 = map(int, bounds.groups())
        # Keep the whole control clear of the lower overlay and viewport edge.
        if x2 > x1 and y2 - y1 >= 90 and int(sys.argv[4]) < y1 < y2 < 1740:
            print((x1 + x2) // 2, (y1 + y2) // 2)
            raise SystemExit(0)
raise SystemExit(1)
PY_MODE
}

# The first hierarchy after a swipe can describe a button while the list
# is still moving. Scroll only during discovery, then tap one stable quote.
stable_investment_target() {
  local prefix="$1" label="$2" previous="" current="" attempt y
  for attempt in {1..7}; do
    dump_ui "$prefix-stable-$attempt"
    if current=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$EVIDENCE/$prefix-stable-$attempt.xml" "$label" --visible-button-prefix 2>/dev/null); then
      read -r _ y <<<"$current"
      # Scroll before, never after, resolving the single paid tap.
      # Keep the offer interior clear of the sticky controls.
      if (( y > 1550 )); then
        previous=""
        adb shell input swipe 64 1470 64 1130 480
        continue
      elif (( y < 360 )); then
        previous=""
        adb shell input swipe 64 1020 64 1270 480
        continue
      fi
      if [[ "$current" == "$previous" ]]; then
        cp "$EVIDENCE/$prefix-stable-$attempt.xml" "$EVIDENCE/$prefix-confirmed.xml"
        printf '%s\n' "$current"
        return
      fi
      previous="$current"
    else
      previous=""
    fi
    sleep 0.3
  done
  return 1
}

check_expired_daily_streak() {
# Seed a missed day at a 30-day record. A real shortcut tap restarts the
# calendar, but the earned 14- and 30-day achievements must still pay after a cold launch.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez expiredDailyStreak true > "$EVIDENCE/expired-streak-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/expired-streak-start.txt" || fail "expired-streak-start"
click_node "OBJECTIFS" "expired-streak-goals"
click_resolved_node "BONUS DU JOUR · +5 GEMMES" "expired-streak-claim-day-one" --visible-button-prefix
sleep 3
assert_ui_contains "Demain : +7 gemmes" "expired-streak-restarted-calendar"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/expired-streak-after-daily.json"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/expired-streak-cold-start.txt" || fail "expired-streak-cold-start"
click_node "OBJECTIFS" "expired-streak-goals-reopened"
click_resolved_node "TOUT RÉCUPÉRER (3) · +65 GEMMES" "expired-streak-claim-earned" --visible-button-prefix
sleep 2
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/expired-streak-after-batch.json"
python3 - "$EVIDENCE" <<'PY_STREAK' || fail "expired-streak-checkpoint-mismatch"
import json, sys
from pathlib import Path
folder = Path(sys.argv[1])
def read(step):
    return json.loads(json.loads((folder / f"expired-streak-after-{step}.json").read_text())["progress"])
daily, batch = read("daily"), read("batch")
assert daily["gems"] == 5 and batch["gems"] == 70
for snapshot in (daily, batch):
    assert snapshot["meta"]["streakDays"] == 1
    assert snapshot["meta"]["bestDailyStreakDays"] == 30
    assert not any(snapshot["businessLevels"]) and not snapshot["hiredManagerIds"]
assert daily["meta"]["lastDailyClaimEpochDay"] == batch["meta"]["lastDailyClaimEpochDay"]
assert daily["meta"]["claimedAchievementIds"] == []
assert set(batch["meta"]["claimedAchievementIds"]) == {"streak_14", "streak_30"}
assert batch["meta"]["claimedMissionIds"] == ["tap_50"]
PY_STREAK
echo "FUNCTIONAL_DAILY_STREAK_RECORD_AND_EARNED_REWARDS_PASS=1"
}

share_cache_contents() {
  adb shell "run-as '$PKG' sh -c 'test ! -d cache/share || ls -1 cache/share'" | tr -d '\r' | sort
}
postcard_gallery_names() {
  adb shell 'dir="/sdcard/Pictures/Zero to Empire"; if [ -d "$dir" ]; then cd "$dir" && ls -1; fi' |
    tr -d '\r' | sort
}
postcard_featured() {
  python3 - "$1" <<'PY_POSTCARD_FEATURED'
import sys
import xml.etree.ElementTree as ET

for node in ET.parse(sys.argv[1]).iter("node"):
    description = node.get("content-desc", "")
    if "Featured district: " in description:
        print(description.rsplit("Featured district: ", 1)[1])
        break
else:
    raise SystemExit(1)
PY_POSTCARD_FEATURED
}

check_city_postcard() {
  local attempt snapshot alternate_snapshot initial_landmark alternate_landmark alternate_target
  local cache_before
  local -a new_cards
  cache_before=$(share_cache_contents)
  postcard_gallery_names > "$EVIDENCE/city-postcard-gallery-before.txt"
  click_resolved_node "Preview my city card" "city-postcard-preview-tap" --owned-label
  for attempt in {1..5}; do
    dump_ui "city-postcard-preview-$attempt"
    snapshot="$EVIDENCE/city-postcard-preview-$attempt.xml"
    if grep -Fq 'My city card' "$snapshot" &&
       grep -Eiq 'content-desc="[^"]+districts[^"]+Featured district: [^"]+' "$snapshot" &&
       python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "Share my before & after" --owned-label >/dev/null 2>&1; then
      break
    fi
    (( attempt < 5 )) || fail "city-postcard-preview-image-not-visible"
    sleep 1
  done
  timeout -k 3s 15s adb exec-out screencap -p > "$EVIDENCE/city-postcard-preview.png" || fail "city-postcard-preview-capture"
  test -s "$EVIDENCE/city-postcard-preview.png" || fail "city-postcard-preview-empty"
  # Keep both screenshots for visual review. The label alone cannot prove
  # that the selected building was actually drawn.
  if grep -Eq 'Districts built: ([2-9]|[1-9][0-9]+)/' "$snapshot"; then
    initial_landmark=$(postcard_featured "$snapshot") || fail "city-postcard-first-landmark-missing"
    printf '%s\n' "$initial_landmark" > "$EVIDENCE/city-postcard-initial-landmark.txt"
    if [[ "$MODE" == postcard && "$initial_landmark" != "Corner Shop." ]]; then
      fail "city-postcard-receipt-featured-wrong-district"
    fi
    click_resolved_node "Choose featured district" "city-postcard-open-selector" --owned-label
    alternate_target="Street Stand"
    if [[ "$initial_landmark" == "Street Stand." ]]; then alternate_target="Corner Shop"; fi
    click_resolved_node "$alternate_target" "city-postcard-choose-landmark" --owned-label
    for attempt in {1..5}; do
      dump_ui "city-postcard-alternate-$attempt"
      alternate_snapshot="$EVIDENCE/city-postcard-alternate-$attempt.xml"
      if alternate_landmark=$(postcard_featured "$alternate_snapshot") &&
         [[ "$alternate_landmark" == "$alternate_target." ]] &&
         python3 "$SCRIPT_DIR/ui_click_target.py" "$alternate_snapshot" "Share my before & after" --owned-label >/dev/null 2>&1; then
        break
      fi
      (( attempt < 5 )) || fail "city-postcard-alternate-not-visible"
      sleep 1
    done
    timeout -k 3s 15s adb exec-out screencap -p > "$EVIDENCE/city-postcard-alternate.png" || fail "city-postcard-alternate-capture"
    test -s "$EVIDENCE/city-postcard-alternate.png" || fail "city-postcard-alternate-empty"
    printf '%s\n' "$alternate_landmark" > "$EVIDENCE/city-postcard-export-landmark.txt"
    echo "FUNCTIONAL_CITY_POSTCARD_LANDMARK_SWITCH_PASS=1"
  elif [[ "$MODE" == postcard ]]; then
    fail "city-postcard-fixture-needs-two-districts"
  fi
  postcard_gallery_names > "$EVIDENCE/city-postcard-gallery-after-preview.txt"
  cmp -s "$EVIDENCE/city-postcard-gallery-before.txt" "$EVIDENCE/city-postcard-gallery-after-preview.txt" ||
    fail "city-postcard-preview-wrote-to-gallery"
  # On a disposable Android 10+ emulator the gallery action must produce one
  # complete full-size PNG, outside the chooser cache. Check the real file.
  if [[ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 29 ]]; then
    click_resolved_node "Save image" "city-postcard-save-gallery" --owned-label
    assert_ui_contains "Image saved in Pictures / Zero to Empire." "city-postcard-gallery-success"
    postcard_gallery_names > "$EVIDENCE/city-postcard-gallery-after.txt"
    comm -13 "$EVIDENCE/city-postcard-gallery-before.txt" "$EVIDENCE/city-postcard-gallery-after.txt" > "$EVIDENCE/city-postcard-gallery-added.txt"
    mapfile -t new_cards < "$EVIDENCE/city-postcard-gallery-added.txt"
    [[ -z "$(comm -23 "$EVIDENCE/city-postcard-gallery-before.txt" "$EVIDENCE/city-postcard-gallery-after.txt")" ]] ||
      fail "city-postcard-gallery-existing-file-removed"
    [[ "${#new_cards[@]}" -eq 1 && "${new_cards[0]}" =~ ^zero_to_empire_[0-9]+\.png$ ]] ||
      fail "city-postcard-gallery-file-count-or-name"
    timeout -k 3s 15s adb exec-out "cat '/sdcard/Pictures/Zero to Empire/${new_cards[0]}'" > "$EVIDENCE/city-postcard-gallery-export.png" ||
      fail "city-postcard-gallery-copy"
    python3 - "$EVIDENCE/city-postcard-gallery-export.png" <<'PY_POSTCARD_PNG'
import struct
import sys
from pathlib import Path

png = Path(sys.argv[1]).read_bytes()
assert png.startswith(b"\x89PNG\r\n\x1a\n\x00\x00\x00\x0dIHDR")
assert struct.unpack(">II", png[16:24]) == (1080, 1350)
assert png.endswith(b"\x00\x00\x00\x00IEND\xaeB`\x82")
PY_POSTCARD_PNG
    echo "FUNCTIONAL_CITY_POSTCARD_GALLERY_PNG_PASS=1"
  fi
  click_resolved_node "Close preview" "city-postcard-preview-close" --owned-label
  assert_ui_not_contains "Close preview" "city-postcard-preview-dismissed"
  [[ "$cache_before" == "$(share_cache_contents)" ]] || fail "city-postcard-preview-wrote-a-share-file"
  echo "FUNCTIONAL_CITY_POSTCARD_PREVIEW_LOCAL_PASS=1"
}

APK="app/build/outputs/apk/debug/app-debug.apk"
test -s "$APK" || fail "apk-missing"
adb install -r "$APK" >/dev/null
adb shell pm clear "$PKG" >/dev/null
adb logcat -c
if [[ "$MODE" == postcard ]]; then
  original_font_scale=$(adb shell settings get system font_scale | tr -d '\r')
  restore_postcard_font() {
    if [[ -z "$original_font_scale" || "$original_font_scale" == null ]]; then
      adb shell settings delete system font_scale >/dev/null
    else
      adb shell settings put system font_scale "$original_font_scale"
    fi
  }
  trap restore_postcard_font EXIT
  adb shell settings put system font_scale 1.2
  [[ "$(adb shell settings get system font_scale | tr -d '\r')" == 1.2 ]] || fail "postcard-font-scale-not-applied"
  [[ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 29 ]] || fail "postcard-gallery-requires-android-10"
  adb shell am broadcast --include-stopped-packages -a "$PKG.DEBUG_SMOKE_SEED" \
    -n "$PKG/.SmokeSeedReceiver" --ez firstExpansion true > "$EVIDENCE/postcard-seed.txt"
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$ACT" > "$EVIDENCE/postcard-start.txt"
  check_alive
  dismiss_offline_dialog_if_present "postcard-offline"
  click_resolved_node "Inspect plot: Corner Shop" "postcard-inspect-shop" --owned-label
  assert_ui_snapshot "postcard-shop-quote" "Construction price: 120" "postcard-one-shop-price"
  click_resolved_node "Build level 1 · 120" "postcard-build-shop" --owned-label
  assert_ui_snapshot "postcard-shop-receipt" "Current level: 1" "postcard-shop-level" "Construction paid: 120" "postcard-paid"
  check_city_postcard
  assert_ui_snapshot "postcard-original-receipt-restored" \
    "Current level: 1" "postcard-restored-level" \
    "Construction paid: 120" "postcard-restored-paid" \
    "In-game base +" "postcard-restored-income"
  adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/postcard-checkpoint.json"
  python3 - "$EVIDENCE/postcard-checkpoint.json" <<'PY_POSTCARD_SPEND' || fail "postcard-receipt-not-single-debit"
import json, math, sys
from pathlib import Path

state = json.loads(json.loads(Path(sys.argv[1]).read_text())["progress"])
levels = state["businessLevels"]
assert levels[:2] == [9, 1] and not any(levels[2:]), levels
assert state["hiredManagerIds"] == [0], state["hiredManagerIds"]
assert state["meta"]["totalPurchases"] == 10, state["meta"]["totalPurchases"]
assert math.isclose(state["lifetimeCash"] - state["cash"], 120.0, rel_tol=0, abs_tol=.01)
PY_POSTCARD_SPEND
  check_no_fatal
  echo "FUNCTIONAL_CITY_POSTCARD_SMOKE_PASS=1 font_scale=1.2 debit=120"
  exit 0
fi

if [[ "$MODE" == rewards ]]; then
  adb shell am start -W -n "$ACT" > "$EVIDENCE/rewards-locale-start.txt"
  click_node "SETTINGS" "rewards-settings"
  click_node "LANGUAGE" "rewards-open-language"
  click_node "FRANÇAIS" "rewards-choose-french"
  click_node "FERMER" "rewards-close-settings"
  check_expired_daily_streak
  check_no_fatal
  if grep -E "ANR in $PKG|am_anr.*$PKG" "$EVIDENCE/logcat.txt"; then
    fail "rewards-anr-detected"
  fi
  echo "FUNCTIONAL_REWARDS_REPLAY_PASS=1"
  exit 0
fi
if [[ "$MODE" == investment ]]; then
  # The second emulator is fresh. Use the same real language picker
  # rather than depending on preferences left by the main journey.
  adb shell am start -W -n "$ACT" > "$EVIDENCE/start.txt"
  sleep 5
  click_node "SETTINGS" "investment-settings"
  click_node "LANGUAGE" "investment-open-language"
  click_node "FRANÇAIS" "investment-select-french"
  click_node "FERMER" "investment-close-settings"

# The final fixture buys the better-value offer at French 120% text.
# The shorter payback is visible before a single exact debit is persisted.
(
  original_font_scale=$(adb shell settings get system font_scale | tr -d '\r')
  restore_font_scale() {
    if [[ -z "$original_font_scale" || "$original_font_scale" == "null" ]]; then
      adb shell settings delete system font_scale >/dev/null
    else
      adb shell settings put system font_scale "$original_font_scale"
    fi
  }
  trap restore_font_scale EXIT
  adb shell am force-stop "$PKG"
  adb shell settings put system font_scale 1.2
  [[ "$(adb shell settings get system font_scale | tr -d '\r')" == "1.2" ]] || fail "investment-font-scale-not-applied"
  adb shell am broadcast --include-stopped-packages -a "$PKG.DEBUG_SMOKE_SEED" \
    -n "$PKG/.SmokeSeedReceiver" --ez investmentReturn true > "$EVIDENCE/investment-return-seed.txt"
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$ACT" > "$EVIDENCE/investment-return-start.txt" || fail "investment-return-start"
  sleep 3
  dismiss_offline_dialog_if_present "investment-return-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
  primary_seen=false
  alternative_seen=false
  for attempt in {1..9}; do
    dump_ui "investment-return-find-$attempt"
    offer_ui="$EVIDENCE/investment-return-find-$attempt.xml"
    if grep -Fq 'NIV 14 → 15' "$offer_ui" &&
       grep -Fq 'Amorti en 31 s aux revenus de base' "$offer_ui"; then
      primary_seen=true
    fi
    if grep -Fq 'AMORTI PLUS VITE' "$offer_ui" &&
       grep -Fq 'Amorti en 15 s aux revenus de base' "$offer_ui" &&
       grep -Fq 'En jeu (base) +' "$offer_ui" &&
       grep -Fq 'Hors ligne (base) +' "$offer_ui"; then
      alternative_seen=true
    fi
    if "$primary_seen" && "$alternative_seen" &&
       coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$offer_ui" "Améliorer : Épicerie de quartier ·" --visible-button-prefix 2>/dev/null); then
      cp "$offer_ui" "$EVIDENCE/investment-return-offer.xml"
      break
    fi
    (( attempt < 9 )) || fail "investment-return-comparison-not-visible:primary=$primary_seen:alternative=$alternative_seen"
    if "$primary_seen"; then
      adb shell input swipe 64 1510 64 1060 420
    else
      adb shell input swipe 64 1510 64 810 400
    fi
  done
  coords=$(stable_investment_target investment-return "Améliorer : Épicerie de quartier ·") ||
    fail "investment-return-quote-did-not-settle"
  read -r offer_x offer_y <<<"$coords"
  echo "FUNCTIONAL_INVESTMENT_SINGLE_TAP=$offer_x,$offer_y"
  adb shell input tap "$offer_x" "$offer_y" || fail "investment-return-tap-failed"
  for attempt in {1..6}; do
    if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p = json.loads(json.load(sys.stdin)["progress"])
levels, purchases, debit = p["businessLevels"][:2], p["meta"]["totalPurchases"], p["lifetimeCash"] - p["cash"]
assert levels == [14, 2], levels
assert set(p["hiredManagerIds"]) == {0, 1} and purchases == 16, purchases
assert math.isclose(debit, 138.0, rel_tol=0.0, abs_tol=.001), debit
'; then break; fi
    if (( attempt == 6 )); then
      dump_ui "investment-return-after-single-tap"
      fail "investment-return-single-debit-mismatch"
    fi
    sleep 1
  done
  echo "FUNCTIONAL_INVESTMENT_RETURN_PASS=1"

  # Reuse the two districts and larger text. Fund a complete pack on both,
  # select ×10 in the real UI, then buy just the quoted milestone-crossing pack.
  adb shell am force-stop "$PKG"
  adb shell am broadcast --include-stopped-packages -a "$PKG.DEBUG_SMOKE_SEED" \
    -n "$PKG/.SmokeSeedReceiver" --ez investmentReturn true --ez investmentPack true > "$EVIDENCE/investment-pack-seed.txt"
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$ACT" > "$EVIDENCE/investment-pack-start.txt" || fail "investment-pack-start"
  sleep 3
  dismiss_offline_dialog_if_present "investment-pack-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
  for attempt in {1..9}; do
    dump_ui "investment-pack-mode-$attempt"
    if pack_coords=$(purchase_mode_radio "$EVIDENCE/investment-pack-mode-$attempt.xml" coords "×10"); then break; fi
    (( attempt < 9 )) || fail "investment-pack-mode-not-visible"
    adb shell input swipe 560 1550 560 1110 430
  done
  read -r pack_x pack_y <<<"$pack_coords"
  adb shell input tap "$pack_x" "$pack_y"
  dump_ui "investment-pack-mode-selected"
  purchase_mode_radio "$EVIDENCE/investment-pack-mode-selected.xml" checked "×10" || fail "investment-pack-mode-not-selected"
  grep -Fq 'Quantité à améliorer' "$EVIDENCE/investment-pack-mode-selected.xml" ||
    fail "investment-pack-mode-heading-missing"
  echo "FUNCTIONAL_CITY_PURCHASE_MODE_BEFORE_QUOTES_PASS=1"
  for attempt in {1..10}; do
    dump_ui "investment-pack-offer-$attempt"
    pack_ui="$EVIDENCE/investment-pack-offer-$attempt.xml"
    if grep -Fq 'Bonus de palier ×2' "$pack_ui" &&
       grep -Fq 'Aperçu du bâtiment. NIV 1 → 11' "$pack_ui" &&
       grep -Fq 'Amorti en 14 s aux revenus de base' "$pack_ui" &&
       pack_coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$pack_ui" "Acheter 10 niveaux : Épicerie de quartier ·" --visible-button-prefix 2>/dev/null); then
      read -r pack_x pack_y <<<"$pack_coords"
      if (( pack_y >= 300 && pack_y <= 1740 )); then
        cp "$pack_ui" "$EVIDENCE/investment-pack-offer.xml"
        break
      fi
      if (( pack_y < 300 && attempt < 10 )); then
        adb shell input swipe 560 1000 560 1220 420
        continue
      fi
    fi
    (( attempt < 10 )) || fail "investment-pack-milestone-offer-not-visible"
    adb shell input swipe 560 1240 560 970 420
  done
  pack_coords=$(stable_investment_target investment-pack "Acheter 10 niveaux : Épicerie de quartier ·") ||
    fail "investment-pack-quote-did-not-settle"
  read -r pack_x pack_y <<<"$pack_coords"
  (( pack_y >= 300 && pack_y <= 1740 )) || fail "investment-pack-settled-outside-tap-region"
  echo "FUNCTIONAL_INVESTMENT_PACK_TAP=$pack_x,$pack_y"
  adb shell input tap "$pack_x" "$pack_y" || fail "investment-pack-tap-failed"
  for attempt in {1..6}; do
    if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p = json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][:2] == [14, 11]
assert p["businessLevels"][2] == 0
assert set(p["hiredManagerIds"]) == {0, 1} and p["meta"]["totalPurchases"] == 25
assert math.isclose(p["lifetimeCash"] - p["cash"], 138 * (1.15 ** 10 - 1) / .15, rel_tol=0.0, abs_tol=.001)
'; then break; fi
    (( attempt < 6 )) || fail "investment-pack-exact-debit-mismatch"
    sleep 1
  done
  echo "FUNCTIONAL_INVESTMENT_PACK_PASS=1"
  echo "FUNCTIONAL_DISTRICT_GROWTH_PREVIEW_PASS=1"
)


  check_no_fatal
  if grep -E "ANR in $PKG|am_anr.*$PKG" "$EVIDENCE/logcat.txt"; then
    fail "investment-anr-detected"
  fi
  echo "FUNCTIONAL_INVESTMENT_SMOKE_PASS=1"
  exit 0
fi

if [[ "$MODE" == journey || "$MODE" == first-session ]]; then
adb shell am start -W -n "$ACT" > "$EVIDENCE/start.txt"
sleep 5
# Quickstep can reappear between recovery and the next UI dump. Accept
# only a single hierarchy from the game proving all first-screen checks.
for attempt in 1 2 3 4 5; do
  check_alive
  dump_ui_with_launcher_recovery "initial"
  if python3 - "$EVIDENCE/initial.xml" "$PKG" <<'PY_STARTUP'
import sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1])
labels = [
    (node.get("text", "") + " " + node.get("content-desc", "")).lower()
    for node in root.iter("node")
    if node.get("package") == sys.argv[2] and node.get("bounds") not in ("", "[0,0][0,0]", None)
]
ready = (
    any("managers" in label for label in labels)
    and any("open your first stand" in label for label in labels)
    and not any("build my empire" in label for label in labels)
)
sys.exit(0 if ready else 1)
PY_STARTUP
  then
    break
  fi
  if (( attempt == 5 )); then
    fail "first-steps-live-city-not-visible"
  fi
  cp "$EVIDENCE/initial.xml" "$EVIDENCE/first-steps-retry-$attempt.xml"
  echo "UI_WAIT_FIRST_CITY attempt=$attempt"
  sleep 2
done
timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/initial.png" || fail "initial-screenshot-unavailable"
echo "FUNCTIONAL_ONBOARDING_PASS=direct-city"
fi

if [[ "$MODE" == first-session ]]; then
  # The clock starts on the first playable frame we can inspect, not on APK installation.
  # Use only real UI purchases and foreground production, without Power Core taps.
  # Calendar events and earned milestone boosts may still apply.
  first_seconds=$SECONDS
  adb shell date > "$EVIDENCE/emulator-date.txt"
  printf 'route,event,elapsed_seconds,capital\n' > "$EVIDENCE/timing.csv"
  echo "FIRST_SESSION_EVIDENCE=$EVIDENCE route=$PACE_ROUTE"
  snapshot="initial"
  stand_verified=0
  # Continue on the same fresh save after Maya, with no fixture or debug grant.
  # The stand-only control still ends at Maya. The guided route spends only
  # on opening the shop if needed, then uses the game's own saving control.
  measure_noah() {
    local maya_elapsed="$1" started=$SECONDS step ui coords label label_candidate cash x y elapsed attempt
    local fast_clicked=false fast_searches=0 target
    local saw_goal=false pause_requested=false paused=false saw_ready=false scrolls=0
    local maya_shop_level since_maya shortfall
    local horizon="${ZTE_NOAH_HORIZON_SECONDS:-480}" checkpoint_index=0
    local checkpoints=(120 300 450 600)
    [[ "$horizon" =~ ^(480|660)$ ]] || fail "invalid-noah-observation-horizon"
    maya_shop_level=$(python3 -c 'import json,sys; print(json.loads(json.load(open(sys.argv[1]))["progress"])["businessLevels"][1])' "$EVIDENCE/maya-save.json")
    printf '%s,Shop level at Maya: %s,%d,\n' "$PACE_ROUTE" "$maya_shop_level" "$maya_elapsed" >> "$EVIDENCE/noah-timing.csv"
    for ((step = 0; SECONDS - started < horizon; step++)); do
      dump_ui "noah-timing"
      ui="$EVIDENCE/noah-timing.xml"
      cp "$ui" "$EVIDENCE/last-ui.xml"
      label=""
      if grep -Fq 'NEXT HIRE: NOAH' "$ui"; then
        saw_goal=true
      fi
      if "$saw_goal" && grep -Fq "READY TO HIRE" "$ui"; then
        saw_ready=true
      fi
      if grep -Fq 'Automatic upgrades paused across the empire' "$ui" ||
         grep -Fq 'Resume automatic upgrades' "$ui"; then
        if ! "$paused"; then
          printf '%s,%s,%d,\n' "$PACE_ROUTE" "Saving paused and confirmed" "$((SECONDS - first_seconds))" >> "$EVIDENCE/noah-timing.csv"
        fi
        paused=true
      fi
      since_maya=$((SECONDS - first_seconds - maya_elapsed))
      if "$paused" && (( checkpoint_index < ${#checkpoints[@]} )) &&
         (( since_maya >= checkpoints[checkpoint_index] )) &&
         shortfall=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" noah-shortfall "$ui" 2>/dev/null); then
        printf '%s,%s,%d,%d,%s\n' "$PACE_ROUTE" "${checkpoints[checkpoint_index]}" "$since_maya" "$((SECONDS - first_seconds))" "$shortfall" >> "$EVIDENCE/noah-shortfall.csv"
        echo "FIRST_SESSION_NOAH_SHORTFALL route=$PACE_ROUTE target_seconds_after_maya=${checkpoints[checkpoint_index]} actual_seconds_after_maya=$since_maya shown_cash_missing=$shortfall"
        ((checkpoint_index += 1))
      fi
      for label_candidate in "Recruit Noah ·" "Save for Noah" "Open the Corner Shop ·"; do
        if [[ "$label_candidate" == "Save for Noah" ]] && "$pause_requested"; then continue; fi
        if coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$ui" "$label_candidate" --visible-button-prefix 2>/dev/null); then
          label="$label_candidate"
          break
        fi
      done
      if [[ "$PACE_ROUTE" == guided-fast ]] && "$paused" && ! "$fast_clicked" && [[ -z "$label" ]]; then
        target=$(python3 - "$ui" <<'PY_NOAH_LABEL'
import re, sys, xml.etree.ElementTree as ET
matches = {
    node.get("text", "").strip()
    for node in ET.parse(sys.argv[1]).iter("node")
    if node.get("enabled") == "true"
    and re.fullmatch(r"Upgrade (Street Stand|Corner Shop) to level [0-9]+\s*·\s*.+", node.get("text", "").strip())
}
if len(matches) == 1:
    print(matches.pop())
PY_NOAH_LABEL
)
        if [[ -n "$target" ]] &&
           coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$ui" "$target" --owned-label 2>/dev/null); then
          label="noah-fast-investment"
        elif (( fast_searches < 3 )); then
          adb shell input swipe 560 1510 560 1260 420 || fail "first-session-noah-fast-scroll-failed"
          ((fast_searches += 1))
          continue
        fi
      fi
      if [[ -n "$label" ]]; then
        cash=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" capital "$ui" 2>/dev/null) || cash=""
        read -r x y <<<"$coords"
        elapsed=$((SECONDS - first_seconds))
        printf '%s,%s,%d,%s\n' "$PACE_ROUTE" "$label" "$elapsed" "$cash" >> "$EVIDENCE/noah-timing.csv"
        if [[ "$label" == "noah-fast-investment" ]]; then
          adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/noah-before-fast.json" ||
            fail "first-session-noah-fast-baseline-missing"
          adb shell input tap "$x" "$y" || fail "first-session-noah-fast-tap-failed"
          for attempt in 1 2 3 4 5 6 7 8; do
            if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/noah-after-fast.json" &&
               python3 - "$target" "$EVIDENCE/noah-before-fast.json" "$EVIDENCE/noah-after-fast.json" <<'PY_NOAH_DEBIT'
import json, math, re, sys

match = re.fullmatch(r"Upgrade (Street Stand|Corner Shop) to level ([0-9]+)\s*·\s*.+", sys.argv[1])
assert match is not None
i = 0 if match[1] == "Street Stand" else 1
goal = int(match[2])
def progress(path):
    with open(path) as f:
        return json.loads(json.load(f)["progress"])
before, after = map(progress, sys.argv[2:])
old = before["businessLevels"]
new = after["businessLevels"]
assert 0 < old[i] < goal == new[i] and old[:i] + old[i+1:] == new[:i] + new[i+1:]
assert before["hiredManagerIds"] == after["hiredManagerIds"] == [0]
assert before["meta"]["totalTaps"] == after["meta"]["totalTaps"] == 0
assert after["meta"]["totalPurchases"] - before["meta"]["totalPurchases"] == goal - old[i]
price = math.fsum((10.0, 120.0)[i] * 1.15 ** level for level in range(old[i], goal))
debit = (after["lifetimeCash"] - after["cash"]) - (before["lifetimeCash"] - before["cash"])
assert math.isclose(price, debit, rel_tol=0.0, abs_tol=.01), (price, debit)
print(f"FIRST_SESSION_NOAH_FAST_EXACT_DEBIT={price:.8f} from={old[i]} to={goal} business={i}")
PY_NOAH_DEBIT
            then
              fast_clicked=true
              printf '%s,%s,%d,%s\n' "$PACE_ROUTE" "$target" "$elapsed" "$cash" >> "$EVIDENCE/noah-timing.csv"
              echo "FUNCTIONAL_FIRST_SESSION_NOAH_FAST_PURCHASE_PASS=1"
              adb shell input swipe 560 1030 560 1375 420 || fail "first-session-noah-fast-return-scroll-failed"
              break
            fi
            sleep 2
          done
          "$fast_clicked" || fail "first-session-noah-fast-purchase-not-saved"
          continue
        fi
        adb shell input tap "$x" "$y" || fail "first-session-noah-tap-failed:$label"
        if [[ "$label" == "Save for Noah" ]]; then
          pause_requested=true
        elif [[ "$label" == "Recruit Noah ·" ]]; then
          [[ "$PACE_ROUTE" != guided-fast ]] || "$fast_clicked" || fail "first-session-noah-fast-was-not-used"
          for attempt in 1 2 3 4 5; do
            if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/noah-save.json" &&
               python3 -c 'import json,sys; p=json.loads(json.load(open(sys.argv[1]))["progress"]); assert set(p["hiredManagerIds"]) == {0, 1} and p["businessLevels"][1] >= 1 and not any(p["businessLevels"][2:]) and p["meta"]["totalTaps"] == 0' "$EVIDENCE/noah-save.json"; then
              echo "FIRST_SESSION_NOAH_SECONDS=$elapsed"
              echo "FIRST_SESSION_MAYA_TO_NOAH_SECONDS=$((elapsed - maya_elapsed))"
              echo "FUNCTIONAL_FIRST_SESSION_NOAH_PASS=1"
              return
            fi
            sleep 1
          done
          fail "first-session-noah-not-saved"
        fi
      elif (( scrolls < 6 )) && { ! "$saw_goal" || ! "$paused" || "$saw_ready"; }; then
        adb shell input swipe 560 1510 560 1160 420 || fail "first-session-noah-scroll-failed"
        ((scrolls += 1))
      else
        sleep 2
      fi
    done
    echo "FIRST_SESSION_NOAH_NOT_REACHED_SECONDS=$((SECONDS - first_seconds)) goal_visible=$saw_goal saving_confirmed=$paused"
    "$saw_goal" || fail "first-session-noah-goal-not-found"
    "$paused" || fail "first-session-noah-saving-not-confirmed"
    [[ "$PACE_ROUTE" != guided-fast ]] || "$fast_clicked" || fail "first-session-noah-fast-offer-not-purchased"
    ! "$saw_ready" || fail "first-session-noah-ready-but-target-unreachable"
    if shortfall=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" noah-shortfall "$ui" 2>/dev/null); then
      printf '%s,cap,%d,%d,%s\n' "$PACE_ROUTE" "$since_maya" "$((since_maya + maya_elapsed))" "$shortfall" >> "$EVIDENCE/noah-shortfall.csv"
      echo "FIRST_SESSION_NOAH_CAP_SHORTFALL route=$PACE_ROUTE actual_seconds_after_maya=$since_maya shown_cash_missing=$shortfall"
    fi
    # This is a timed observation, not a harness failure or a hire time.
    printf '%s,%s,%d,\n' "$PACE_ROUTE" "Noah not reached before cap" "$((SECONDS - first_seconds))" >> "$EVIDENCE/noah-timing.csv"
  }
  for ((step = 0; SECONDS - first_seconds < 360; step++)); do
    ui="$EVIDENCE/$snapshot.xml"
    cp "$ui" "$EVIDENCE/last-ui.xml"
    label=""
    coords=""
    for target in "Open your first stand" "Recruit Maya" "Buy to level " "Upgrade the stand"; do
      selector=--owned-label
      [[ "$target" == "Buy to level " ]] && selector=--visible-button-prefix
      if coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$ui" "$target" "$selector" 2>/dev/null); then
        label="$target"
        break
      fi
    done
    if [[ -z "$label" && "$PACE_ROUTE" != stand-only ]]; then
      for target in "Open Corner Shop · " "Upgrade Corner Shop · " "Stand to level " "Upgrade stand · "; do
        if coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$ui" "$target" --visible-button-prefix 2>/dev/null); then
          label="$target"
          break
        fi
      done
    fi
    if [[ -n "$label" ]]; then
      cash=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" capital "$ui") || fail "first-session-capital:$snapshot"
      read -r x y <<<"$coords"
      adb shell input tap "$x" "$y"
      elapsed=$((SECONDS - first_seconds))
      printf '%s,%s,%d,%s\n' "$PACE_ROUTE" "$label" "$elapsed" "$cash" >> "$EVIDENCE/timing.csv"
      if [[ "$label" == "Open your first stand" ]]; then
        assert_ui_contains "Stand: 1/10" "first-session-stand-open"
        stand_verified=1
        echo "FIRST_SESSION_STAND_SECONDS=$elapsed"
      elif [[ "$label" == "Recruit Maya" ]]; then
        [[ "$stand_verified" -eq 1 ]] || fail "first-session-stand-not-confirmed"
        for attempt in 1 2 3; do
          if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/maya-save.json" &&
             python3 -c 'import json,sys; p=json.loads(json.load(open(sys.argv[1]))["progress"]); assert 0 in p["hiredManagerIds"] and p["businessLevels"][0] > 0 and p["meta"]["onboardingCompleted"] and p["meta"]["totalTaps"] == 0' "$EVIDENCE/maya-save.json"; then
            echo "FIRST_SESSION_MAYA_SECONDS=$elapsed"
            if [[ "$PACE_ROUTE" == guided-fast || "${ZTE_MEASURE_NOAH:-0}" == 1 ]]; then
              printf 'route,event,elapsed_seconds,capital\n' > "$EVIDENCE/noah-timing.csv"
              printf 'route,checkpoint_seconds_after_maya,observed_seconds_after_maya,observed_seconds_from_city,shown_cash_missing\n' > "$EVIDENCE/noah-shortfall.csv"
              measure_noah "$elapsed"
            fi
            check_no_fatal
            echo "FUNCTIONAL_FIRST_SESSION_NATURAL_PASS=1"
            exit 0
          fi
          sleep 1
        done
        fail "first-session-maya-not-saved"
      fi
    else
      sleep 2
    fi
    snapshot="timing-$step"
    dump_ui "$snapshot"
  done
  echo "FIRST_SESSION_MAYA_NOT_REACHED_SECONDS=$((SECONDS - first_seconds))"
  fail "first-session-maya-time-budget"
fi

if [[ "$MODE" == journey ]]; then
# Real screenshots from the running Android app. Keep them unaltered;
# debug-emulator previews are NOT a substitute for final production-AAB review.
mkdir -p "$EVIDENCE/play-store-preview"
for tab in MANAGERS UPGRADES GOALS EMPIRE; do
  click_node "$tab" "before-$tab"
  assert_ui_contains "$tab" "after-$tab"
  case "$tab" in
    MANAGERS) shot="02-managers" ;;
    UPGRADES) shot="03-upgrades" ;;
    GOALS)
      shot="04-goals"
      dump_ui "goals-first-action"
      if grep -Fq 'NEXT CAMPAIGN MISSION' "$EVIDENCE/goals-first-action.xml"; then
        grep -Fq 'Progress:' "$EVIDENCE/goals-first-action.xml" || fail "mission-counter-not-visible"
        echo "FUNCTIONAL_MISSION_COUNTER_PASS=1"
      fi
      if ! grep -Eq 'NEXT CAMPAIGN MISSION|MISSION REWARD READY' "$EVIDENCE/goals-first-action.xml"; then
        fail "campaign-focus-missing"
      fi
      ;;
    EMPIRE) shot="01-empire" ;;
  esac
  adb exec-out screencap -p > "$EVIDENCE/play-store-preview/$shot.png" || fail "screenshot-capture-failed:$tab"
  test -s "$EVIDENCE/play-store-preview/$shot.png" || fail "empty-screenshot:$tab"
  if [[ "$tab" == GOALS ]]; then
    click_resolved_node "Go to the Power Core" "focus-mission-go-to-core"
    assert_ui_contains "Power Core" "focus-mission-core-visible"
    assert_ui_not_contains "NEXT CAMPAIGN MISSION" "focus-mission-left-goals"
    echo "FUNCTIONAL_FOCUSED_MISSION_ROUTE_PASS=1"
    click_node "GOALS" "focus-mission-return-to-goals"
  fi
done
cat > "$EVIDENCE/play-store-preview/README.txt" <<'EOF'
ZERO -> EMPIRE. Unmodified Android emulator screenshots.
Captured from the real game in debug emulator smoke (Pixel 6, API 35).
These are Play listing composition candidates, not production-AAB images.
Review text readability, margins, Google Play policy and final version
before uploading screenshots to the Play Console.
EOF


# The first locked map lot previews the earning threshold and the separate
# build price. Inspecting it and pressing Android Back must not spend or earn.
# Compose emits the description as a non-clickable child covering its button.
click_resolved_node "Unlock details: Corner Shop" "before-locked-district-details" --owned-label
DETAILS_CASH_BEFORE=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" capital "$EVIDENCE/before-locked-district-details.xml")
assert_ui_snapshot "locked-district-details" \
  "Unlock target: 40.0 in total earnings" "locked-district-earning-target" \
  "Opening price after unlock: 120." "locked-district-build-price" \
  "Back to the city" "locked-district-dismiss-action"
! grep -Fq 'Build level 1 ·' "$EVIDENCE/locked-district-details.xml" ||
  fail "locked-district-build-action-visible"
adb shell input keyevent 4
dump_ui "after-locked-district-details"
DETAILS_CASH_AFTER=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" capital "$EVIDENCE/after-locked-district-details.xml")
[[ "$DETAILS_CASH_BEFORE" == "$DETAILS_CASH_AFTER" ]] || fail "locked-district-details-changed-cash"
grep -Fq 'Open your first stand' "$EVIDENCE/after-locked-district-details.xml" || fail "locked-district-details-changed-first-stand"
! grep -Fq 'Unlock target:' "$EVIDENCE/after-locked-district-details.xml" || fail "locked-district-details-back-dismissal"
echo "FUNCTIONAL_CITY_LOCKED_DISTRICT_PREVIEW_PASS=1"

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

# The guide's earn button must stay an earn-only control even with enough money
# to open the stand. There is no passive income before the first opening.
click_resolved_node "per tap" "first-guide-earn-before"
GUIDE_CASH_BEFORE=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" capital "$EVIDENCE/first-guide-earn-before.xml")
dump_ui "first-guide-earn-after"
GUIDE_CASH_AFTER=$(python3 "$SCRIPT_DIR/ui_economy_probe.py" capital "$EVIDENCE/first-guide-earn-after.xml")
if ! python3 - "$GUIDE_CASH_BEFORE" "$GUIDE_CASH_AFTER" <<'PY'
import sys
raise SystemExit(0 if float(sys.argv[2]) > float(sys.argv[1]) else 1)
PY
then
  fail "first-guide-earn-did-not-increase-capital"
fi
assert_ui_snapshot "first-guide-earn-did-not-buy" \
  "Open your first stand" "first-guide-earn-did-not-buy" \
  "Level 10: stand income ×2" "first-guide-milestone-value"
echo "FUNCTIONAL_FIRST_GUIDE_EARN_ONLY_PASS=1"

# Android AtomicFile writes the checkpoint into a sibling .new before
# renaming it. Make only that temporary path unavailable on this disposable
# emulator; leave the last good checkpoint and the primary save intact.
(
  interrupted_path="files/zero_empire_backup.json.new"
  adb_serial="$(adb get-serialno)"
  [[ "$adb_serial" =~ ^emulator-[0-9]+$ ]] || fail "save-retry-requires-emulator"
  for attempt in 1 2 3 4; do
    if adb shell run-as "$PKG" mkdir "$interrupted_path" 2>/dev/null; then break; fi
    (( attempt < 4 )) || fail "save-retry-fixture-unavailable"
    sleep 1
  done
  trap 'adb shell run-as "$PKG" rmdir "$interrupted_path" >/dev/null 2>&1 || true' EXIT
  adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/save-retry-original.json"
  click_node "Open your first stand" "before-street-stand-buy"
  assert_ui_snapshot "save-retry-warning" \
    "Save not confirmed" "save-retry-visible" \
    "Retry saving" "save-retry-action"
  adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/save-retry-while-blocked.json"
  cmp -s "$EVIDENCE/save-retry-original.json" "$EVIDENCE/save-retry-while-blocked.json" ||
    fail "save-retry-good-checkpoint-changed"
  retry_coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$EVIDENCE/save-retry-warning.xml" "Retry saving" --owned-label) ||
    fail "save-retry-target-not-resolved"
  read -r retry_x retry_y <<<"$retry_coords"
  adb shell "run-as $PKG rmdir $interrupted_path && input tap $retry_x $retry_y"
  assert_ui_not_contains "Save not confirmed" "save-retry-cleared"
  timeout 8s adb logcat -d -s ZeroEmpireSave:D > "$EVIDENCE/save-retry-log.txt"
  grep -Fq 'MANUAL_SAVE_RETRY_REQUESTED' "$EVIDENCE/save-retry-log.txt" || fail "manual-save-retry-not-invoked"
  adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/save-retry-recovered.json"
  python3 - "$EVIDENCE/save-retry-original.json" "$EVIDENCE/save-retry-recovered.json" <<'PY_RETRY' ||
import json, math, sys
from pathlib import Path
before, after = [json.loads(Path(path).read_text()) for path in sys.argv[1:]]
a, b = [json.loads(row["progress"]) for row in (before, after)]
assert a["businessLevels"][0] == 0 and b["businessLevels"][0] == 1
assert b["businessLevels"][1:] == a["businessLevels"][1:]
assert b["meta"]["totalPurchases"] == a["meta"]["totalPurchases"] + 1
assert math.isclose((b["lifetimeCash"] - b["cash"]) - (a["lifetimeCash"] - a["cash"]), 10.0, abs_tol=.01)
assert b["gems"] == a["gems"] and set(after["creditedPurchases"]) == set(before["creditedPurchases"])
PY_RETRY
    fail "save-retry-replayed-purchase-or-changed-ledger"
)
echo "FUNCTIONAL_SAVE_WARNING_RETRY_PASS=1"
assert_ui_owned_level_present "after-street-stand-buy"
assert_ui_contains "Stand: 1/10" "first-steps-milestone-progress"
dump_ui "first-steps-budget"
if ! grep -Eq 'Stand: 1/10 · (cost |[^·"]+ still needed)' "$EVIDENCE/first-steps-budget.xml"; then
  fail "first-steps-stand-budget-not-visible"
fi
timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/first-stand.png" || fail "first-stand-screenshot-unavailable"
test -s "$EVIDENCE/first-stand.png" || fail "first-stand-screenshot-empty"

# Hiding the first guide is reversible until Maya is hired.
click_node "Hide guide" "first-guide-hide"
assert_ui_not_contains "Hide guide" "first-guide-hidden"
click_node "SETTINGS" "first-guide-settings"
click_node "Restore first empire guide" "first-guide-restore"
assert_ui_contains "Stand: 1/10" "first-guide-restored-progress"
assert_ui_owned_level_present "first-guide-restored-owned"
echo "FUNCTIONAL_FIRST_GUIDE_RESTORE_PASS=1"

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
  --el cash 3000 --ez keepGuide true > "$EVIDENCE/debug-seed.txt"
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
assert_ui_snapshot "manager-visible" \
  "Maya" "manager-visible" \
  "READY TO HIRE" "manager-affordable"
click_node "EMPIRE" "return-for-guided-hire"
assert_ui_snapshot "first-steps-maya-action" \
  "Recruit Maya" "first-steps-maya-action" \
  "After hiring: +" "first-steps-maya-offline-preview"
echo "FUNCTIONAL_FIRST_GUIDE_MAYA_PREVIEW_PASS=1"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/maya-checkpoint-before.json"
click_node "Recruit Maya" "before-guided-maya-hire"
# Confirm the same snapshot contains the new manager, price debit and guide completion.
for attempt in 1 2 3; do
  adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/maya-checkpoint-after.json"
  if python3 - "$EVIDENCE/maya-checkpoint-before.json" "$EVIDENCE/maya-checkpoint-after.json" <<'PY_MAYA_CHECKPOINT'
import json, math, sys
with open(sys.argv[1]) as f: before = json.load(f)
with open(sys.argv[2]) as f: after = json.load(f)
a, b = json.loads(before["progress"]), json.loads(after["progress"])
assert 0 not in a["hiredManagerIds"]
assert b["hiredManagerIds"] == [0] and b["businessLevels"][0] > 0
assert b["meta"]["onboardingCompleted"] is True
assert set(before["creditedPurchases"]) == set(after["creditedPurchases"])
# Passive production affects both counters equally. Reinvestment may already
# have bought stand levels, but cannot open or change a different business.
old_level, new_level = a["businessLevels"][0], b["businessLevels"][0]
assert 1 <= old_level <= new_level <= 10
assert a["businessLevels"][1:] == b["businessLevels"][1:]
assert b["meta"]["totalPurchases"] - a["meta"]["totalPurchases"] == new_level - old_level
reinvested = math.fsum(10.0 * 1.15**level for level in range(old_level, new_level))
charged = (b["lifetimeCash"] - b["cash"]) - (a["lifetimeCash"] - a["cash"]) - reinvested
assert math.isclose(charged, 2500.0, rel_tol=0.0, abs_tol=.01), charged
PY_MAYA_CHECKPOINT
  then break; fi
  (( attempt < 3 )) || fail "maya-hire-not-in-recovery-checkpoint"
  sleep 1
done
# Cold restart without leaving normally, then verify the restored manager and guide.
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/maya-checkpoint-cold-start.txt" || fail "maya-checkpoint-cold-start"
sleep 2
dismiss_offline_dialog_if_present "maya-checkpoint-offline"
assert_ui_not_contains "Hide guide" "guide-ends-after-maya"
click_node "MANAGERS" "check-hired-manager"
assert_ui_snapshot "after-manager-hire" \
  "HIRED" "after-manager-hire" \
  "Base while away:" "manager-offline-rate"
echo "FUNCTIONAL_FRESH_MAYA_CHECKPOINT_PASS=1"
click_node "EMPIRE" "return-empire-after-manager"
# Empty map tiles deliberately inspect before buying. The next steps need
# the shop actually opened, so confirm the separate level-one price explicitly.
click_resolved_node "Inspect plot: Corner Shop" "before-corner-shop-preview" --owned-label
assert_ui_snapshot "corner-shop-preview" \
  "Construction price: 120" "corner-shop-level-one-price" \
  "Build level 1 · 120" "corner-shop-build-action"
click_resolved_node "Build level 1 · 120" "before-corner-shop-buy" --owned-label
assert_ui_snapshot "corner-shop-built" \
  "Current level: 1" "corner-shop-built-level-one" \
  "Construction paid: 120" "corner-shop-paid-exact" \
  "In-game base +" "corner-shop-actual-base-gain"
# Inspect the actual new building without leaving or replaying the receipt.
corner_shop_share_cache() {
  adb shell "run-as '$PKG' sh -c 'test ! -d cache/share || ls -1 cache/share'" | tr -d '\r' | sort
}
CORNER_SHOP_SHARE_CACHE_BEFORE=$(corner_shop_share_cache)
click_resolved_node "Preview my city card" "corner-shop-open-postcard" --owned-label
for attempt in {1..5}; do
  dump_ui "corner-shop-postcard-$attempt"
  snapshot="$EVIDENCE/corner-shop-postcard-$attempt.xml"
  if grep -Fq 'Featured district: Corner Shop.' "$snapshot"; then break; fi
  (( attempt < 5 )) || fail "corner-shop-postcard-not-featured"
  sleep 1
done
click_resolved_node "Close preview" "corner-shop-close-postcard" --owned-label
assert_ui_snapshot "corner-shop-receipt-restored" \
  "Current level: 1" "corner-shop-postcard-level-unchanged" \
  "Construction paid: 120" "corner-shop-postcard-restored-receipt" \
  "In-game base +" "corner-shop-postcard-restored-gain"
[[ "$CORNER_SHOP_SHARE_CACHE_BEFORE" == "$(corner_shop_share_cache)" ]] || fail "corner-shop-postcard-wrote-a-share-file"
echo "FUNCTIONAL_CITY_POSTCARD_FROM_RECEIPT_PASS=1"
click_resolved_node "Back to the city" "corner-shop-close" --owned-label
assert_ui_owned_level_present "after-corner-shop-buy"
assert_ui_contains "NEXT HIRE: NOAH" "corner-shop-map-handoff-to-noah"
echo "FUNCTIONAL_CITY_MAP_SHOP_HANDOFF_PASS=1"

# The map purchase correctly lands on Noah below the city header. Navigate to
# the real Settings button instead of repeatedly polling the old viewport.
for attempt in {1..5}; do
  dump_ui "before-settings-$attempt"
  snapshot="$EVIDENCE/before-settings-$attempt.xml"
  if point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "SETTINGS" --owned-label 2>/dev/null); then
    read -r settings_x settings_y <<<"$point"
    adb shell input tap "$settings_x" "$settings_y"
    break
  fi
  (( attempt < 5 )) || fail "settings-header-not-reachable-after-shop-handoff"
  adb shell input swipe 560 460 560 1540 430
done
# Settings sheet: audio, haptics, language, save export/import and reset.
assert_ui_contains "MUSIC" "settings-audio"
assert_ui_not_contains "Restore first empire guide" "first-guide-not-offered-after-maya"
click_resolved_node "Backups" "settings-open-backups-for-clipboard" --owned-label
assert_ui_snapshot "settings-backups-actions" \
  "EXPORT SAVE TO CLIPBOARD" "settings-backups-export-visible" \
  "IMPORT SAVE FROM CLIPBOARD" "settings-backups-import-visible"
assert_ui_not_contains "SFX VOLUME" "settings-backups-no-audio-sliders"
click_node "EXPORT SAVE TO CLIPBOARD" "settings-export-current"
# Review the genuine clipboard export; cancel without replacing any progress.
click_node "IMPORT SAVE FROM CLIPBOARD" "settings-open-import-review"
assert_ui_snapshot "settings-import-review-title" \
  "Review the saved empire" "settings-import-review-title" \
  "Cash:" "settings-import-review-capital" \
  "Gems:" "settings-import-review-wallet" \
  "Replace local progress" "settings-import-review-actions"
if grep -Fq 'Empire controls' "$EVIDENCE/settings-import-review-title.xml"; then
  fail "clipboard-review-overlays-settings"
fi
click_node "Copy current save to clipboard" "settings-import-copy-current"
assert_ui_snapshot "settings-import-backup-copied" \
  "SAVE COPIED TO CLIPBOARD" "settings-import-backup-copied" \
  "Review the saved empire" "settings-import-review-stays-open"
timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/save-import-review.png" || fail "save-import-review-screenshot"
test -s "$EVIDENCE/save-import-review.png" || fail "save-import-review-screenshot-empty"
click_node "CANCEL" "settings-import-cancel"
assert_ui_contains "IMPORT SAVE FROM CLIPBOARD" "settings-return-after-cancel"
# Import the synthetic checkpoint we just copied. A success notice must
# correspond to a real stored snapshot, not merely an in-memory replacement.
click_node "IMPORT SAVE FROM CLIPBOARD" "settings-import-confirm-from-clipboard"
click_node "Replace local progress" "settings-import-apply-reviewed"
for attempt in 1 2 3; do
  dump_ui "settings-import-durable-ack"
  if grep -Fq 'SAVE IMPORTED' "$EVIDENCE/settings-import-durable-ack.xml"; then break; fi
  (( attempt < 3 )) || fail "settings-import-no-durable-confirmation"
  sleep 1
done
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p = json.loads(json.load(sys.stdin)["progress"])
assert 0 in p["hiredManagerIds"] and p["businessLevels"][0] > 0
' || fail "settings-import-checkpoint-lost-manager"
echo "FUNCTIONAL_SAVE_IMPORT_DURABLE_ACK_PASS=1"
echo "FUNCTIONAL_BACKUPS_PORTAL_PASS=1"
# System document picker should be reachable in both directions. Exercise
# cancellation without touching shared storage or replacing the current save.
assert_ui_snapshot "settings-save-files-pinned" \
  "Backups" "settings-save-files-footer" \
  "LANGUAGE" "settings-language-footer" \
  "CLOSE" "settings-close-footer"
click_resolved_node "Backups" "settings-open-save-files" --owned-label
for picker_action in "Export save as a file" "Open a save file"; do
  click_node "$picker_action" "settings-open-document-picker"
  for attempt in 1 2 3; do
    dump_ui "settings-document-picker-$attempt"
    if grep -Eiq 'package="(com\.android|com\.google\.android)\.documentsui"' "$EVIDENCE/settings-document-picker-$attempt.xml"; then break; fi
    (( attempt < 3 )) || fail "settings-system-picker-not-visible:$picker_action"
    sleep 1
  done
  # Back may first dismiss the filename keyboard; stop as soon as the
  # file dialog is back so a second press never closes the game dialog.
  for back_attempt in 1 2; do
    adb shell input keyevent KEYCODE_BACK
    dump_ui "settings-document-back-$back_attempt"
    if ! grep -Eiq 'package="(com\.android|com\.google\.android)\.documentsui"' "$EVIDENCE/settings-document-back-$back_attempt.xml"; then
      break
    fi
  done
  assert_ui_snapshot "settings-return-from-picker" \
    "Export save as a file" "settings-file-export-restored" \
    "Open a save file" "settings-file-import-restored"
  assert_ui_not_contains "Save file written." "settings-picker-cancel-no-write"
  assert_ui_not_contains "Review the saved empire" "settings-picker-cancel-no-import"
done
# Close the nested dialog by its own name before closing Settings.
click_node "Back to settings" "settings-close-save-files"
click_node "CLOSE" "settings-before-close"
echo "FUNCTIONAL_SAVE_DOCUMENT_PICKER_CANCEL_PASS=1"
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

# A short background visit must credit/save income without taking over the screen.
brief_before=$(adb logcat -d -s ZeroEmpireOffline:D | grep -c 'BRIEF_OFFLINE_CREDIT_SAVED' || true)
adb shell input keyevent KEYCODE_HOME
sleep 7
adb shell am start -W -n "$ACT" > "$EVIDENCE/brief-offline-return.txt"
sleep 2
assert_ui_snapshot "brief-offline-strip" \
  "Earned while away: +" "brief-offline-credit-visible" \
  "GOALS" "brief-offline-navigation-visible"
assert_ui_not_contains "WELCOME BACK" "brief-offline-no-dialog"
adb logcat -d -s ZeroEmpireOffline:D > "$EVIDENCE/brief-offline-credit.txt"
brief_after=$(grep -c 'BRIEF_OFFLINE_CREDIT_SAVED' "$EVIDENCE/brief-offline-credit.txt" || true)
(( brief_after > brief_before )) || fail "brief-offline-credit-not-saved"
echo "FUNCTIONAL_BRIEF_OFFLINE_CREDIT_PASS=1"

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
assert_ui_snapshot "offline-welcome-dialog" \
  "WELCOME BACK" "offline-welcome-dialog" \
  "CONTINUE TO EMPIRE" "offline-collect-cta" \
  "Already added to your capital" "offline-credited-copy" \
  "Time paid:" "offline-paid-duration" \
  "1 manager-run business" "offline-producing-businesses"
echo "FUNCTIONAL_OFFLINE_SOURCE_PASS=1"
timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/offline-return-receipt.png" || fail "offline-return-receipt-capture"
test -s "$EVIDENCE/offline-return-receipt.png" || fail "offline-return-receipt-empty"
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
click_resolved_node "Show income breakdown" "offline-expand-business-rates"
assert_ui_contains "before temporary boosts" "offline-unboosted-rate-label"
dump_ui "offline-business-rates"
grep -Eq 'Street Stand: [^"]+/min' "$EVIDENCE/offline-business-rates.xml" || fail "offline-stand-rate-not-visible"
click_resolved_node "Hide income breakdown" "offline-collapse-business-rates"
assert_ui_not_contains "before temporary boosts" "offline-breakdown-collapsed"
echo "FUNCTIONAL_OFFLINE_BUSINESS_BREAKDOWN_PASS=1"
# Background again before dismissing. The still-open receipt must retain its
# original duration and display new capital separately, rather than replacing it.
adb shell input keyevent KEYCODE_HOME
sleep 43
adb shell am start -W -n "$ACT" > "$EVIDENCE/second-offline-return.txt"
sleep 3
assert_ui_snapshot "second-offline-receipt" \
  "WELCOME BACK" "second-offline-receipt-open" \
  "Total offline credited:" "second-offline-cumulative-credit" \
  "Also credited since this receipt opened: +" "second-offline-credit-visible" \
  "1 later return" "second-offline-credited-duration"
python3 - "$EVIDENCE/offline-welcome-dialog.xml" "$EVIDENCE/second-offline-receipt.xml" <<'PYTHON'
import sys
import xml.etree.ElementTree as ET

def duration(path):
    return next(
        (node.get("text") for node in ET.parse(path).iter("node")
         if node.get("text", "").startswith("Time paid:")),
        None,
    )

original, resumed = map(duration, sys.argv[1:])
if not original or resumed != original:
    raise SystemExit(f"Original offline duration changed: {original!r} -> {resumed!r}")
PYTHON
echo "FUNCTIONAL_OFFLINE_REPEAT_RECEIPT_PASS=1"
click_node "VIEW MY MANAGERS" "offline-to-managers"
sleep 1
assert_ui_not_contains "WELCOME BACK" "offline-receipt-closed"
assert_ui_snapshot "offline-manager-still-hired" \
  "HIRED" "offline-manager-still-hired" \
  "Base while away:" "offline-manager-rate-after-shortcut"
echo "FUNCTIONAL_OFFLINE_RECEIPT_PASS=1"
echo "FUNCTIONAL_OFFLINE_MANAGERS_SHORTCUT_PASS=1"
click_node "GOALS" "offline-history-goals"
for attempt in 1 2 3 4 5; do
  dump_ui "offline-history-find-$attempt"
  grep -Fq 'View last offline report' "$EVIDENCE/offline-history-find-$attempt.xml" && break
  (( attempt < 5 )) || fail "offline-history-not-found"
  adb shell input swipe 530 1550 530 1080 450
  sleep 1
done
click_resolved_node "View last offline report" "offline-history-open" --owned-label
assert_ui_snapshot "offline-history-view" \
  "LAST OFFLINE REPORT" "offline-history-title" \
  "Viewing this report does not collect it again" "offline-history-read-only"
assert_ui_not_contains "WATCH AD" "offline-history-no-rewarded-action"
python3 - "$EVIDENCE/second-offline-receipt.xml" "$EVIDENCE/offline-history-view.xml" <<'PY_OFFLINE_HISTORY'
import sys, xml.etree.ElementTree as ET
def line(path, prefix):
    return next(
        (text for n in ET.parse(path).iter("node")
         if (text := n.get("text", "")).startswith(prefix)),
        "",
    ).removeprefix(prefix).strip()

live, report = sys.argv[1:]
original = line(live, "Total offline credited:")
assert original and line(report, "Total offline credited:") == original
later = line(live, "Also credited since this receipt opened:")
assert later.startswith("+") and line(report, "Later returns:") == later
assert line(report, "First return:").startswith("+")
PY_OFFLINE_HISTORY
adb shell input keyevent KEYCODE_BACK
assert_ui_not_contains "LAST OFFLINE REPORT" "offline-history-closed"
echo "FUNCTIONAL_OFFLINE_HISTORY_READ_ONLY_PASS=1"
click_node "EMPIRE" "offline-return-empire"

# Prove the actual card is reachable by scrolling after returning from the
# managers; wait for its title rather than assuming a fixed gesture count.
seek_city_ascension card "ascension-card-visible"
echo "FUNCTIONAL_ASCENSION_SCROLL_REACHABLE_PASS=1"

click_node "STORE" "before-store"
assert_ui_snapshot "store-open" \
  "EMPIRE STORE" "store-open" \
  "RESTORE PURCHASES" "store-contents"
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
assert_ui_snapshot "character-qa-open" \
  "Animation QA" "character-qa-open" \
  "Pause" "character-qa-playing"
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
assert_ui_snapshot "performance-scene-core" \
  "Power Core" "performance-scene-core" \
  "CAPITAL" "performance-scene-capital"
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
# The ascension banner pushes the stage fold down at this era; scroll once to reveal the core.
adb shell input swipe 540 1700 540 800 300
sleep 1
assert_ui_contains "Power Core" "era2-power-core"
adb exec-out screencap -p > "$EVIDENCE/stage-era2.png"
test -s "$EVIDENCE/stage-era2.png" || fail "era2-screenshot-empty"

# Active-play bonus: confirm the same orb survives longer than its full
# visible lifetime under the store, then claim it through the real scene.
golden_orb_target() {
  python3 - "$1" <<'PY_ORB_TARGET'
import re,sys,xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).getroot().iter('node'):
    if n.get('content-desc','').strip().lower() != 'golden orb: tap for a bonus':
        continue
    match=re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', n.get('bounds',''))
    if match is None:
        continue
    x1,y1,x2,y2=map(int,match.groups())
    if x2 > x1 and y2 > y1:
        print((x1+x2)//2, y1+(y2-y1)//3)
        break
else:
    raise SystemExit(1)
PY_ORB_TARGET
}
orb_seen=0
for attempt in $(seq 1 40); do
  dump_ui "golden-orb-wait-$attempt"
  snapshot="$EVIDENCE/golden-orb-wait-$attempt.xml"
  if orb_before=$(golden_orb_target "$snapshot"); then
    # Use the same observed tree for the Store dock control: no extra
    # hierarchy round trip burns the visible countdown before the modal.
    store_target=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "STORE" --owned-label) || fail "golden-orb-store-target"
    read -r store_x store_y <<<"$store_target"
    adb shell input tap "$store_x" "$store_y"
    assert_ui_contains "EMPIRE STORE" "golden-orb-store-open"
    sleep 16
    click_node "CLOSE" "golden-orb-store-close"
    dump_ui "golden-orb-resumed"
    coords=$(golden_orb_target "$EVIDENCE/golden-orb-resumed.xml") || fail "golden-orb-did-not-resume"
    [[ "$coords" == "$orb_before" ]] || fail "golden-orb-resumed-at-different-spot"
    read -r orb_x orb_y <<<"$coords"
    # Timestamp before the tap so a previous claim cannot satisfy this check.
    orb_log_since=$(adb shell 'date "+%m-%d %H:%M:%S.000"' | tr -d '\r')
    adb shell input tap "$orb_x" "$orb_y"
    orb_seen=1
    echo "GOLDEN_ORB_VISIBLE attempt=$attempt"
    echo "FUNCTIONAL_GOLDEN_ORB_MODAL_PAUSE_PASS=1"
    break
  fi
  sleep 2
done
[ "$orb_seen" -eq 1 ] || fail "golden-orb-not-spawned"
sleep 1
dump_ui "golden-orb-reward"
# A missing receipt is still a failure, but must not prevent independent
# checks later in this journey from recording their own evidence.
orb_receipt_missing=0
if ! python3 - "$EVIDENCE/golden-orb-reward.xml" <<'PY_ORB_RECEIPT'
import sys,xml.etree.ElementTree as ET
labels=('GOLDEN SURGE','GOLDEN BOOST','GOLDEN CACHE')
for n in ET.parse(sys.argv[1]).getroot().iter('node'):
    for text in (n.get('text',''), n.get('content-desc','')):
        if text.strip().startswith(labels):
            print('GOLDEN_ORB_RECEIPT='+text.strip())
            raise SystemExit(0)
raise SystemExit(1)
PY_ORB_RECEIPT
then
  orb_receipt_missing=1
  echo "FUNCTIONAL_GOLDEN_ORB_RECEIPT_MISSING=1; continuing independent checks"
  timeout -k 2s 10s adb logcat -d -s ZeroEmpireOrb:D > "$EVIDENCE/golden-orb-claim-log.txt" 2>&1 || true
  timeout -k 2s 10s adb exec-out screencap -p > "$EVIDENCE/golden-orb-receipt-missing.png" || true
else
  adb exec-out screencap -p > "$EVIDENCE/golden-orb-reward.png"
  test -s "$EVIDENCE/golden-orb-reward.png" || fail "golden-orb-screenshot-empty"
fi

# Require the checkpoint for this actual tap, after capturing its short-lived receipt.
if (( ! orb_receipt_missing )); then
  for attempt in 1 2 3; do
    adb logcat -d -T "$orb_log_since" -s ZeroEmpireOrb:D > "$EVIDENCE/golden-orb-checkpoint.txt"
    if python3 - "$EVIDENCE/golden-orb-checkpoint.txt" <<'PY_ORB_CHECKPOINT'
import re, sys
from pathlib import Path
log = Path(sys.argv[1]).read_text()
credited = re.findall(r"CLAIM_CREDITED id=(\d+) kind=(\w+)", log)
saved = re.findall(r"CLAIM_CHECKPOINT_SAVED id=(\d+) kind=(\w+)", log)
raise SystemExit(0 if len(credited) == 1 and saved == credited else 1)
PY_ORB_CHECKPOINT
    then
      echo "FUNCTIONAL_GOLDEN_ORB_CHECKPOINT_PASS=1"
      break
    fi
    (( attempt < 3 )) || fail "golden-orb-checkpoint-not-confirmed"
    sleep 1
  done
fi

# Require both amounts in the same readable viewport. The management goal
# between the map and advisor makes the old fixed swipe budget insufficient.
for attempt in {1..9}; do
  dump_ui "era2-investment-reveal-$attempt"
  snapshot="$EVIDENCE/era2-investment-reveal-$attempt.xml"
  if python3 - "$snapshot" <<'PY_INVESTMENT_READOUT'
import re, sys, xml.etree.ElementTree as ET
nodes = list(ET.parse(sys.argv[1]).iter("node"))
def height(node):
    rect = re.findall(r"\d+", node.get("bounds", ""))
    return int(rect[3]) - int(rect[1]) if len(rect) == 4 else 0
labels = [node.get("text", "") for node in nodes if height(node) >= 44]
assert any(text.startswith("In-game base +") for text in labels)
assert any(text.startswith(("Offline base +", "No extra offline income")) for text in labels)
PY_INVESTMENT_READOUT
  then
    cp "$snapshot" "$EVIDENCE/era2-investment-base-gain.xml"
    break
  fi
  (( attempt < 9 )) || fail "era2-investment-offline-preview-missing"
  # Stay clear of the Power Core and only shorten the swipe once the
  # investment card is in view, even if its income labels are still clipped.
  if grep -Fq 'NEXT INVESTMENT' "$snapshot"; then
    adb shell input swipe 64 1540 64 1120 460
  else
    adb shell input swipe 64 1610 64 900 440
  fi
done
echo "FUNCTIONAL_CITY_INCOME_SPLIT_PASS=1"
adb exec-out screencap -p > "$EVIDENCE/investment-preview.png"
test -s "$EVIDENCE/investment-preview.png" || fail "investment-preview-screenshot-empty"

# Capture the actual City entry point, then retain the independent Goals export.
seek_city_ascension "postcard" "city-progress-postcard"
timeout -k 3s 15s adb exec-out screencap -p > "$EVIDENCE/city-progress-postcard.png" || fail "city-postcard-capture-failed"
test -s "$EVIDENCE/city-progress-postcard.png" || fail "city-postcard-capture-empty"
echo "FUNCTIONAL_CITY_POSTCARD_ENTRY_PASS=1"
check_city_postcard

# The industrial fixture has earned Legacy. Inspect the preview and cancel;
# this route must never spend or reset the prepared state.
for attempt in 1 2 3 4; do
  adb shell input swipe 540 1700 540 380 350
  sleep 1
done
click_node "REVIEW +" "before-ascension-preview"
assert_ui_snapshot "ascension-resets-preview" \
  "RESET THIS RUN" "ascension-resets-preview" \
  "KEPT FOR NEXT RUN" "ascension-keeps-preview" \
  "Permanent Legacy multiplier" "ascension-legacy-preview"
adb exec-out screencap -p > "$EVIDENCE/ascension-preview.png"
test -s "$EVIDENCE/ascension-preview.png" || fail "ascension-preview-screenshot-empty"
click_node "CANCEL" "ascension-preview-cancel"
assert_ui_not_contains "CONFIRM ASCENSION" "ascension-preview-closed"

# Exercise the real exporter in the industrial save without sharing to any app.
click_node "GOALS" "before-city-share"
click_node "SHARE MILESTONE" "before-city-share-tap"
# The completed PNG must be handed to the real system chooser. Wait for it
# before reading the private file; no app receives or posts shared content.
chooser_started=0
for attempt in 1 2 3 4 5 6; do
  timeout -k 3s 10s adb shell dumpsys activity activities > "$EVIDENCE/city-share-chooser-activity.txt" || true
  if grep -Ei '([[:alpha:]]*ResumedActivity)[^[:cntrl:]]*(ChooserActivity(Launcher)?|ResolverActivity)([ }]|$)' "$EVIDENCE/city-share-chooser-activity.txt"; then
    chooser_started=1
    break
  fi
  sleep 1
done
[[ "$chooser_started" -eq 1 ]] || fail "share-chooser-not-resumed"
SHARE_PNG=$(adb shell run-as "$PKG" ls -t cache/share | tr -d '\r' | sed -n '/^zero_to_empire_[0-9][0-9]*\.png$/p' | sed -n '1p')
[[ -n "$SHARE_PNG" ]] || fail "share-image-not-produced"
adb exec-out run-as "$PKG" cat "cache/share/$SHARE_PNG" > "$EVIDENCE/city-share.png"
python3 - "$EVIDENCE/city-share.png" <<'PY_SHARE'
import struct
import sys
import zlib
from pathlib import Path

p = Path(sys.argv[1]).read_bytes()
assert p[:8] == b"\x89PNG\r\n\x1a\n" and p[12:16] == b"IHDR", "not a PNG"
assert struct.unpack(">II", p[16:24]) == (1080, 1350), "unexpected card size"
i = 8
seen_idat = False
while i + 12 <= len(p):
    size = struct.unpack_from(">I", p, i)[0]
    end = i + 12 + size
    assert end <= len(p), "truncated PNG chunk"
    name = p[i + 4:i + 8]
    crc = struct.unpack_from(">I", p, end - 4)[0]
    assert zlib.crc32(p[i + 4:end - 4]) == crc, "bad PNG checksum"
    seen_idat |= name == b"IDAT"
    i = end
    if name == b"IEND":
        assert size == 0 and i == len(p) and seen_idat, "invalid PNG ending"
        break
else:
    raise AssertionError("PNG end not found")
PY_SHARE
sleep 1
timeout -k 3s 15s adb exec-out screencap -p > "$EVIDENCE/city-share-chooser.png" || fail "share-chooser-capture-failed"
test -s "$EVIDENCE/city-share-chooser.png" || fail "share-chooser-capture-empty"
adb shell input keyevent KEYCODE_BACK
sleep 1
assert_ui_contains "COMMAND CENTER" "goals-after-share-cancel"
echo "FUNCTIONAL_CITY_SHARE_PASS=1"

# In the seeded Industrial Age run, multiple campaign missions are already
# complete. Exercise the real grouped payout, not the debug seeder.
read_lab_gem_balance() {
  local name="$1"
  dump_ui "$name"
  python3 - "$EVIDENCE/$name.xml" "$PKG" <<'PY_GEM_BALANCE'
import re, sys, xml.etree.ElementTree as ET
nodes = [n for n in ET.parse(sys.argv[1]).iter('node') if n.get('package') == sys.argv[2]]
assert any(n.get('text') == 'PERMANENT LAB' for n in nodes), 'wrong screen for gem balance'
matches = [int(m[1]) for n in nodes if (m := re.fullmatch(r'(\d+) GEMS', n.get('text', '')))]
assert matches, 'missing lab gem balance'
# Upgrade cards use "0/15 GEMS", not the exact balance format.
print(matches[0])
PY_GEM_BALANCE
}
click_node "UPGRADES" "claim-batch-before-lab"
gems_before=$(read_lab_gem_balance "claim-batch-starting-gems") || fail "claim-batch-starting-balance"
click_node "GOALS" "claim-batch-open-goals"
assert_ui_contains "MISSION REWARD READY" "claim-batch-mission-ready"
batch_quote=$(python3 - "$EVIDENCE/claim-batch-mission-ready.xml" <<'PY_BATCH_COUNT'
import re, sys, xml.etree.ElementTree as ET
for node in ET.parse(sys.argv[1]).iter('node'):
    m = re.fullmatch(r'COLLECT ALL GOALS \((\d+)\) · \+(\d+) GEMS', node.get('text', '').strip())
    if m and int(m[1]) >= 2:
        print(m[1], m[2])
        break
else:
    raise SystemExit('cross-category claim control not visible')
PY_BATCH_COUNT
) || fail "claim-batch-button-not-visible"
read -r batch_count quoted_gems <<<"$batch_quote"
click_node "COLLECT ALL GOALS ($batch_count)" "claim-batch-tap"
dump_ui "claim-batch-receipt"
credited_gems=$(python3 - "$EVIDENCE/claim-batch-receipt.xml" "$batch_count" <<'PY_BATCH_RECEIPT'
import re, sys, xml.etree.ElementTree as ET
for node in ET.parse(sys.argv[1]).iter('node'):
    label = node.get('content-desc', '')
    m = re.fullmatch(r'REWARDS CLAIMED\. Goals: (\d+) · Gems: \+(\d+)', label)
    if m and m[1] == sys.argv[2] and int(m[2]) > 0:
        print(m[2])
        break
else:
    raise SystemExit('incorrect or missing grouped receipt')
PY_BATCH_RECEIPT
) || fail "claim-batch-receipt-mismatch"
(( quoted_gems == credited_gems )) || fail "claim-batch-quote-mismatch:$quoted_gems:$credited_gems"
assert_ui_not_contains "MISSION REWARD READY" "claim-batch-missions-collected"
click_node "UPGRADES" "claim-batch-after-lab"
gems_after=$(read_lab_gem_balance "claim-batch-final-gems") || fail "claim-batch-final-balance"
(( gems_after - gems_before == credited_gems )) || fail "claim-batch-gem-delta:$gems_before:$gems_after:$credited_gems"
click_node "GOALS" "claim-batch-reopen-goals"
assert_ui_not_contains "MISSION REWARD READY" "claim-batch-no-repeat"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/claim-batch-restart.txt" || fail "claim-batch-restart"
sleep 3
dismiss_offline_dialog_if_present "claim-batch-restart-offline"
click_node "UPGRADES" "claim-batch-restored-lab"
gems_restored=$(read_lab_gem_balance "claim-batch-restored-gems") || fail "claim-batch-restored-balance"
(( gems_restored == gems_after )) || fail "claim-batch-persisted-gem-balance:$gems_after:$gems_restored"
click_node "GOALS" "claim-batch-restored-goals"
assert_ui_not_contains "MISSION REWARD READY" "claim-batch-no-repeat-after-restart"
echo "FUNCTIONAL_GOAL_BATCH_PASS=1 count=$batch_count credited=$credited_gems quoted=$quoted_gems persisted=$gems_restored"
echo "FUNCTIONAL_CROSS_CATEGORY_GOALS_PASS=1"

# Check the actual Managers tab with Android's enlarged system font.
(
  original_font_scale=$(adb shell settings get system font_scale | tr -d '\r')
  restore_font_scale() {
    if [[ -z "$original_font_scale" || "$original_font_scale" == "null" ]]; then
      adb shell settings delete system font_scale >/dev/null
    else
      adb shell settings put system font_scale "$original_font_scale"
    fi
  }
  trap restore_font_scale EXIT
  adb shell settings put system font_scale 1.2
  sleep 3
  [[ "$(adb shell settings get system font_scale | tr -d '\r')" == "1.2" ]] || fail "large-font-scale-not-applied"
  dismiss_offline_dialog_if_present "managers-large-font-offline"
  click_node "MANAGERS" "managers-large-font-open"
  assert_ui_snapshot "managers-large-font-yield" \
    "Maya" "managers-large-font-hired-card" \
    "Base while away:" "managers-large-font-yield" \
    "Automatic reinvestment" "managers-large-font-control"
  grep -Eq 'Base while away: \+\$?[1-9]' "$EVIDENCE/managers-large-font-yield.xml" ||
    fail "managers-large-font-yield-not-positive"
  timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/managers-large-font.png" || fail "managers-large-font-screenshot"
  test -s "$EVIDENCE/managers-large-font.png" || fail "managers-large-font-screenshot-empty"

  click_node "Automatic reinvestment" "managers-auto-pause"
  assert_ui_contains "Income continues. No automatic purchases." "managers-auto-paused-savings"
  click_node "EMPIRE" "city-saving-open"
  # The large-font city can have an era/ascension card above the investment area.
  # Approach quickly, then scroll in small steps so the note and button coexist.
  for attempt in {1..9}; do
    dump_ui "city-saving-find-$attempt"
    saving_ui="$EVIDENCE/city-saving-find-$attempt.xml"
    if grep -Fq 'Resume automatic purchases' "$saving_ui" &&
       grep -Fq 'Income continues. No automatic purchases.' "$saving_ui"; then
      break
    fi
    (( attempt < 9 )) || fail "city-saving-control-not-visible"
    if grep -Eq 'NEXT INVESTMENT|Income continues\. No automatic purchases\.' "$saving_ui"; then
      adb shell input swipe 560 1550 560 1190 450
    else
      adb shell input swipe 560 1550 560 900 450
    fi
    sleep 1
  done
  click_node "Resume automatic purchases" "city-saving-resume"
  # In the later-era city, distinguish the unlock earnings from the opening price.
  # At 120% text both values must be visible together before recording the proof.
  for attempt in {1..9}; do
    dump_ui "city-next-district-$attempt"
    district_ui="$EVIDENCE/city-next-district-$attempt.xml"
    if grep -Fq 'Next district:' "$district_ui" &&
       grep -Fq 'more this run to unlock it.' "$district_ui" &&
       grep -Fq 'Opening price after unlock:' "$district_ui"; then
      break
    fi
    (( attempt < 9 )) || fail "city-next-district-two-amounts-not-visible"
    if grep -Fq 'Next district:' "$district_ui"; then
      adb shell input swipe 560 1550 560 1160 430
    else
      adb shell input swipe 560 1550 560 760 440
    fi
    sleep 1
  done
  echo "FUNCTIONAL_CITY_NEXT_DISTRICT_PASS=1"
  for attempt in {1..5}; do
    dump_ui "city-next-era-$attempt"
    if grep -Fq 'Next era:' "$EVIDENCE/city-next-era-$attempt.xml" &&
       grep -Fq 'more this run to reach the next era.' "$EVIDENCE/city-next-era-$attempt.xml"; then
      break
    fi
    (( attempt < 5 )) || fail "city-next-era-projection-missing"
    adb shell input swipe 560 1550 560 1180 430
    sleep 1
  done
  echo "FUNCTIONAL_CITY_NEXT_ERA_PASS=1"
  for attempt in {1..5}; do
    dump_ui "city-next-era-art-find-$attempt"
    if next_era_point=$(python3 "$SCRIPT_DIR/ui_click_target.py" \
       "$EVIDENCE/city-next-era-art-find-$attempt.xml" "Preview the next era" --visible-button-prefix 2>/dev/null); then break; fi
    (( attempt < 5 )) || fail "city-next-era-art-entry-not-visible"
    adb shell input swipe 560 1540 560 1190 420
  done
  read -r next_era_x next_era_y <<<"$next_era_point"
  adb shell input tap "$next_era_x" "$next_era_y"
  assert_ui_snapshot "city-next-era-art" \
    "Skyline preview:" "city-next-era-art-description" \
    "Era unlocked at" "city-next-era-art-threshold" \
    "Back to the city" "city-next-era-art-return"
  timeout -k 3s 15s adb exec-out screencap -p > "$EVIDENCE/city-next-era-art.png" || fail "city-next-era-art-capture"
  test -s "$EVIDENCE/city-next-era-art.png" || fail "city-next-era-art-empty"
  click_node "Before" "city-era-compare-before-tap"
  assert_ui_snapshot "city-era-compare-before" \
    "Previous skyline:" "city-era-before-distinct-art" \
    "Era unlocked at" "city-era-before-same-target"
  timeout -k 3s 15s adb exec-out screencap -p > "$EVIDENCE/city-era-compare-before.png" || fail "city-era-before-capture"
  test -s "$EVIDENCE/city-era-compare-before.png" || fail "city-era-before-empty"
  click_node "After" "city-era-compare-after-tap"
  assert_ui_snapshot "city-era-compare-after" \
    "Skyline preview:" "city-era-after-distinct-art" \
    "Era unlocked at" "city-era-after-same-target"
  echo "FUNCTIONAL_CITY_ERA_BEFORE_AFTER_PASS=1"
  click_node "Back to the city" "city-next-era-art-closed"
  echo "FUNCTIONAL_CITY_NEXT_ERA_ART_PASS=1"
  click_node "MANAGERS" "managers-after-city-saving"
  assert_ui_contains "Managers reinvest surplus automatically." "managers-auto-resumed"
  echo "FUNCTIONAL_CITY_SAVING_CONTROL_PASS=1"
  echo "FUNCTIONAL_MANAGER_SAVING_SWITCH_PASS=1"

  click_node "GOALS" "daily-large-font-open"
  dump_ui "daily-first-screen-120"
  claim_point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$EVIDENCE/daily-first-screen-120.xml" \
    "CLAIM DAILY BONUS · +5 GEMS" --visible-button-prefix) || fail "daily-claim-requires-scroll"
  echo "FUNCTIONAL_DAILY_FIRST_SCREEN_LARGE_FONT_PASS=1"
  adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/daily-claim-before.json"
  read -r claim_x claim_y <<<"$claim_point"
  adb shell input tap "$claim_x" "$claim_y"
  sleep 3
  assert_ui_snapshot "daily-claim-next-day" \
    "Today's reward secured. Tomorrow: +7 gems" "daily-claimed-state-and-tomorrow"
  adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/daily-claim-after.json"
  python3 - "$EVIDENCE/daily-claim-before.json" "$EVIDENCE/daily-claim-after.json" <<'PY_DAILY' ||
import json, sys
from pathlib import Path
a, b = [json.loads(json.loads(Path(path).read_text())["progress"]) for path in sys.argv[1:]]
assert b["gems"] == a["gems"] + 5
assert b["meta"]["streakDays"] == 1
assert b["meta"]["lastDailyClaimEpochDay"] > a["meta"]["lastDailyClaimEpochDay"]
PY_DAILY
    fail "daily-claim-checkpoint-mismatch"
  echo "FUNCTIONAL_DAILY_CLAIM_AND_TOMORROW_PASS=1"
  # The detailed seven-day streak remains reachable after claiming from the shortcut.
  for attempt in 1 2 3 4 5; do
    dump_ui "daily-large-font-find-$attempt"
    if grep -Fq 'Day 7.' "$EVIDENCE/daily-large-font-find-$attempt.xml"; then
      break
    fi
    (( attempt < 5 )) || fail "daily-calendar-day-seven-missing"
    adb shell input swipe 530 1600 530 1090 400
    sleep 1
  done
  assert_ui_snapshot "daily-large-font-calendar" \
    "Day 1." "daily-large-font-day-one" \
    "Day 7." "daily-large-font-day-seven"
  timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/daily-large-font.png" || fail "daily-large-font-screenshot"
  test -s "$EVIDENCE/daily-large-font.png" || fail "daily-large-font-screenshot-empty"

)
echo "FUNCTIONAL_DAILY_CALENDAR_LARGE_FONT_PASS=1"
echo "FUNCTIONAL_MANAGERS_LARGE_FONT_PASS=1"

check_no_fatal
if grep -E "ANR in $PKG|am_anr.*$PKG" "$EVIDENCE/logcat.txt"; then
  fail "journey-anr-detected"
fi
echo "FUNCTIONAL_POWER_CORE_TAP_PASS=1"
echo "FUNCTIONAL_MANAGER_AUTOMATION_PASS=1"
echo "FUNCTIONAL_OFFLINE_ECONOMY_PASS=1"
echo "FUNCTIONAL_RESTART_STATE_PASS=1"
echo "FUNCTIONAL_PERSISTENCE_PASS=1"
if (( ! orb_receipt_missing )); then echo "FUNCTIONAL_GOLDEN_ORB_PASS=1"; fi
echo "FUNCTIONAL_AUTOSAVE_DURABILITY_PASS=1"
echo "FUNCTIONAL_SAVE_IMPORT_REVIEW_CANCEL_PASS=1"
echo "FUNCTIONAL_SAVE_IMPORT_COPY_CURRENT_PASS=1"
echo "FUNCTIONAL_SOAK_PASS=1"
(( ! orb_receipt_missing )) || fail "golden-orb-receipt-not-observed"
echo "FUNCTIONAL_EARLY_JOURNEY_PASS=1"
exit 0
fi

# No timing-only execution may silently fall through to a seeded fixture.
case "$MODE" in
  progression|districts|districts-base|noah-choice|late-frontier|districts-tail|districts-expansion) ;;
  *) fail "unexpected-progression-mode:$MODE" ;;
esac
if [[ "$MODE" == progression ]]; then

# Progression mode starts from authored debug fixtures. It does not depend on
# saved state, language or screenshots from the earlier emulator session.
# Hold the loaded snapshot at cold start, let the real lifecycle background
# the game, then release the debug-only gate while the launcher is still up.
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez offlineCap true > "$EVIDENCE/offline-interrupted-seed.txt"
adb shell am force-stop "$PKG"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/offline-interrupted-before.json"
adb shell run-as "$PKG" touch files/smoke-hold-loaded-save
adb logcat -c
adb shell am start -n "$ACT" > "$EVIDENCE/offline-interrupted-start.txt" || fail "offline-interrupted-start"
wait_for_startup_smoke_marker() {
  local needle="$1"
  local attempt
  for attempt in {1..10}; do
    if timeout 4s adb logcat -d -s ZteStartupSmoke:D > "$EVIDENCE/offline-interrupted-timeline.txt" &&
       grep -Fq "$needle" "$EVIDENCE/offline-interrupted-timeline.txt"; then
      return 0
    fi
    sleep 1
  done
  fail "startup-smoke-marker-missing:$needle"
}
wait_for_startup_smoke_marker OFFLINE_LOAD_HELD
adb shell input keyevent KEYCODE_HOME
sleep 3
adb shell run-as "$PKG" rm -f files/smoke-hold-loaded-save
wait_for_startup_smoke_marker OFFLINE_LOAD_COMPLETED_BACKGROUND=true
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/offline-interrupted-background.json"
cmp -s "$EVIDENCE/offline-interrupted-before.json" "$EVIDENCE/offline-interrupted-background.json" ||
  fail "offline-interrupted-saved-before-return"
adb shell am start -W -n "$ACT" > "$EVIDENCE/offline-interrupted-resume.txt" || fail "offline-interrupted-resume"
assert_ui_snapshot "offline-interrupted-one-receipt" \
  "WELCOME BACK" "offline-interrupted-receipt" \
  "Time paid: 10h 00m out of 12h" "offline-interrupted-single-cap"
assert_ui_not_contains "Also credited since this receipt opened:" "offline-interrupted-no-overlap"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/offline-interrupted-after.json"
python3 - "$EVIDENCE/offline-interrupted-before.json" "$EVIDENCE/offline-interrupted-after.json" <<'PY_INTERRUPTED' ||
import json, sys
from pathlib import Path
a, b = [json.loads(Path(path).read_text()) for path in sys.argv[1:]]
old, new = (json.loads(item["progress"]) for item in (a, b))
assert b["lastSeenMillis"] > a["lastSeenMillis"]
assert new["cash"] > old["cash"] and new["gems"] == old["gems"] == 20
assert new["upgradeRanks"] == old["upgradeRanks"] and new["hiredManagerIds"] == old["hiredManagerIds"]
assert set(b["creditedPurchases"]) == set(a["creditedPurchases"])
PY_INTERRUPTED
  fail "offline-interrupted-checkpoint-mismatch"
echo "FUNCTIONAL_OFFLINE_INTERRUPTED_COLD_LOAD_PASS=1"
adb shell am force-stop "$PKG"

# The receipt can lead to the same campaign goal as the Objectives tab,
# without claiming gems or applying the offline cap upgrade.
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez offlineCap true > "$EVIDENCE/offline-objective-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/offline-objective-start.txt" || fail "offline-objective-start"
# The dialog can translate while the startup window insets settle. Resolve
# the button anew if a tap left the same receipt open; never repeat a purchase
# or reward claim. Once the receipt closes, only assert the destination.
objective_tapped=false
for attempt in {1..5}; do
  dump_ui_with_launcher_recovery "offline-objective-$attempt"
  objective_ui="$EVIDENCE/offline-objective-$attempt.xml"
  if ! grep -Fq 'WELCOME BACK' "$objective_ui"; then
    if "$objective_tapped"; then break; fi
    sleep 1
    continue
  fi
  if grep -Fq 'Earn 100K total cash' "$objective_ui" &&
     objective_point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$objective_ui" "VIEW OBJECTIVES" --visible-button-prefix 2>/dev/null); then
    read -r objective_x objective_y <<<"$objective_point"
    echo "OFFLINE_OBJECTIVE_TAP attempt=$attempt x=$objective_x y=$objective_y"
    adb shell input tap "$objective_x" "$objective_y"
    objective_tapped=true
  else
    adb shell input swipe 560 1435 560 1025 380
  fi
  sleep 1
done
"$objective_tapped" || fail "offline-objective-missing"
assert_ui_snapshot "offline-objective-direct" \
  "COMMAND CENTER" "offline-objective-open" \
  "Earn 100K total cash" "offline-objective-same-mission-visible" ||
  fail "offline-objective-wrong-destination"
assert_ui_not_contains "WELCOME BACK" "offline-objective-receipt-dismissed"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["gems"] == 20 and p["upgradeRanks"]["offline"] == 2
assert not p["meta"]["claimedMissionIds"]
' || fail "offline-objective-spent-or-claimed"
adb shell input keyevent KEYCODE_BACK
assert_ui_contains "Power Core" "offline-objective-system-back-to-city"
echo "FUNCTIONAL_OFFLINE_OBJECTIVE_EXACT_FOCUS_PASS=1"
echo "FUNCTIONAL_OFFLINE_OBJECTIVE_HANDOFF_PASS=1"
adb shell am force-stop "$PKG"

# Twelve hours away with rank 2 are capped at ten hours. Follow the
# shortcut and verify the actual next upgrade without paying for it.
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez offlineCap true > "$EVIDENCE/offline-cap-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/offline-cap-start.txt" || fail "offline-cap-start"
sleep 3
assert_ui_snapshot "offline-cap-receipt" \
  "Time paid: 10h 00m out of 12h" "offline-cap-credits-ten-hours" \
  "See the next upgrade · 11 h cap" "offline-cap-next-upgrade"
click_node "See the next upgrade" "offline-cap-open-upgrade"
assert_ui_snapshot "offline-cap-upgrade-card" \
  "Deep Automation" "offline-cap-upgrade-name" \
  "Offline cap: 10 h → 11 h" "offline-cap-rank-forecast"
assert_ui_not_contains "WELCOME BACK" "offline-cap-receipt-dismissed"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p = json.loads(json.load(sys.stdin)["progress"])
assert p["gems"] == 20 and p["upgradeRanks"]["offline"] == 2 and p["cash"] > 100.0
' || fail "offline-cap-shortcut-spent-or-lost-progress"
echo "FUNCTIONAL_OFFLINE_CAP_UPGRADE_ROUTE_PASS=1"
click_resolved_node "INVEST • 20 GEMS" "offline-cap-buy-exact-rank" --owned-label
assert_ui_snapshot "offline-cap-rank-purchased" \
  "Offline cap: 11 h → 12 h" "offline-cap-purchased-rank" \
  "EARN 20 GEMS" "offline-cap-free-gem-route"
click_resolved_node "EARN 20 GEMS" "upgrade-shortfall-open-objectives" --owned-label
assert_ui_snapshot "upgrade-shortfall-objectives-visible" \
  "COMMAND CENTER" "upgrade-shortfall-command-center" \
  "Upgrade target: Deep Automation" "upgrade-shortfall-keeps-card" \
  "20 more gems needed" "upgrade-shortfall-exact-missing" \
  "Return to upgrade" "upgrade-shortfall-return-available"
assert_ui_not_contains "EMPIRE STORE" "upgrade-shortfall-did-not-open-store"
click_resolved_node "Return to upgrade" "upgrade-shortfall-return-card" --owned-label
assert_ui_snapshot "upgrade-shortfall-return-confirmed" \
  "Deep Automation" "upgrade-shortfall-same-upgrade" \
  "Offline cap: 11 h → 12 h" "upgrade-shortfall-same-forecast"
click_resolved_node "EARN 20 GEMS" "upgrade-shortfall-reopen-objectives" --owned-label
assert_ui_contains "Upgrade target: Deep Automation" "upgrade-shortfall-back-target"
adb shell input keyevent KEYCODE_BACK
assert_ui_contains "Offline cap: 11 h → 12 h" "upgrade-shortfall-system-back"
echo "FUNCTIONAL_UPGRADE_GOALS_ROUNDTRIP_PASS=1"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p = json.loads(json.load(sys.stdin)["progress"])
assert p["gems"] == 0 and p["upgradeRanks"]["offline"] == 3
' || fail "offline-cap-rank-exact-debit"
echo "FUNCTIONAL_UPGRADE_QUOTE_AND_FREE_GEMS_PASS=1"

# A persisted target is a reminder, not a forced startup page or synthetic Back stack.
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p = json.loads(json.load(sys.stdin)["progress"])
assert p["meta"]["trackedUpgradeId"] == "offline" and p["gems"] == 0
' || fail "upgrade-target-durable"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/upgrade-target-restart.txt" || fail "upgrade-target-restart"
dismiss_offline_dialog_if_present "upgrade-target-restart-offline"
click_node "GOALS" "upgrade-target-reopen-after-restart"
assert_ui_snapshot "upgrade-target-retained" \
  "Upgrade target: Deep Automation" "upgrade-target-restored" \
  "20 more gems needed" "upgrade-target-no-auto-credit"
adb shell input keyevent KEYCODE_BACK
assert_ui_not_contains "COMMAND CENTER" "upgrade-target-normal-system-back"
assert_ui_not_contains "Deep Automation" "upgrade-target-no-forced-lab"
click_node "GOALS" "upgrade-target-open-to-stop"
click_resolved_node "Stop tracking" "upgrade-target-stop" --owned-label
assert_ui_not_contains "Upgrade target: Deep Automation" "upgrade-target-stopped"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p = json.loads(json.load(sys.stdin)["progress"])
assert "trackedUpgradeId" not in p["meta"] and p["gems"] == 0 and p["upgradeRanks"]["offline"] == 3
' || fail "upgrade-target-stop-durable-no-debit"
echo "FUNCTIONAL_UPGRADE_TARGET_PERSISTENCE_PASS=1"

# The pinned goal can fund itself from two earned sources, but does not buy the rank.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez trackedUpgradeFunding true > "$EVIDENCE/upgrade-funding-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/upgrade-funding-launch.txt" || fail "upgrade-funding-launch"
click_node "GOALS" "upgrade-funding-open"
assert_ui_snapshot "upgrade-funding-quote" \
  "Upgrade target: Deep Automation" "upgrade-funding-target" \
  "17 more gems needed" "upgrade-funding-shortfall" \
  "ADD 25 GEMS TO WALLET" "upgrade-funding-exact-credit"
click_resolved_node "ADD 25 GEMS TO WALLET" "upgrade-funding-collect" --owned-label
assert_ui_contains "Enough gems for this rank." "upgrade-funding-enough"
assert_ui_not_contains "ADD 25 GEMS TO WALLET" "upgrade-funding-no-repeat"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p = json.loads(json.load(sys.stdin)["progress"])
m = p["meta"]
assert p["gems"] == 28 and p["upgradeRanks"]["offline"] == 2 and m["trackedUpgradeId"] == "offline"
assert m["claimedMissionIds"] == ["tap_50"] and m["unclaimedPastChallengeIds"] == []
assert len(m["claimedChallengeIds"]) == 1 and m["claimedChallengeIds"][0].endswith(":tap")
' || fail "upgrade-funding-durable-without-purchase"
click_resolved_node "Return to upgrade" "upgrade-funding-return" --owned-label
click_resolved_node "INVEST • 20 GEMS" "upgrade-funding-explicit-purchase" --owned-label
assert_ui_contains "Offline cap: 11 h → 12 h" "upgrade-funding-purchased-rank"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p = json.loads(json.load(sys.stdin)["progress"])
assert p["gems"] == 8 and p["upgradeRanks"]["offline"] == 3 and "trackedUpgradeId" not in p["meta"]
' || fail "upgrade-funding-purchase-clears-target"
echo "FUNCTIONAL_UPGRADE_FUNDING_WALLET_ONLY_PASS=1"

# A locked branch tells the player what it needs and jumps to an investable card.
click_node "GOALS" "upgrade-prerequisite-leave-lab"
click_node "UPGRADES" "upgrade-prerequisite-fresh-lab"
assert_ui_snapshot "upgrade-prerequisite-explained" \
  "Compound Engine" "upgrade-prerequisite-locked-card" \
  "Requires 1 rank in Golden Touch" "upgrade-prerequisite-explicit-name"
click_resolved_node "View Golden Touch" "upgrade-prerequisite-open" --owned-label
assert_ui_contains "Golden Touch" "upgrade-prerequisite-visible"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p = json.loads(json.load(sys.stdin)["progress"])
assert p["gems"] == 8 and p["upgradeRanks"]["tap"] == 0 and p["upgradeRanks"]["income"] == 0
' || fail "upgrade-prerequisite-navigation-must-not-spend"
echo "FUNCTIONAL_UPGRADE_PREREQUISITE_ROUTE_PASS=1"

# Simulate a cold Monday return with one earned and one unfinished old challenge.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez weeklyCarryover true > "$EVIDENCE/weekly-carryover-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/weekly-carryover-launch.txt" || fail "weekly-carryover-launch"
click_node "GOALS" "weekly-carryover-goals"
assert_ui_contains "20 gems saved from completed challenges in past weeks." "weekly-carryover-only-earned"
click_resolved_node "COLLECT 20 GEMS" "weekly-carryover-collect" --owned-label
assert_ui_not_contains "Unclaimed weekly rewards" "weekly-carryover-reward-cleared"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p = json.loads(json.load(sys.stdin)["progress"])
m = p["meta"]
assert p["gems"] == 23 and m["unclaimedPastChallengeIds"] == []
assert m["challengeWeekTapBase"] == 502 and m["challengeWeekPurchaseBase"] == 149
assert len(m["claimedChallengeIds"]) == 1 and m["claimedChallengeIds"][0].endswith(":tap")
assert not m["claimedChallengeIds"][0].startswith(m["challengeWeekKey"] + ":")
' || fail "weekly-carryover-durable-exact-credit"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/weekly-carryover-repeat.txt" || fail "weekly-carryover-repeat-launch"
click_node "GOALS" "weekly-carryover-repeat-goals"
assert_ui_not_contains "Unclaimed weekly rewards" "weekly-carryover-no-duplicate"
echo "FUNCTIONAL_WEEKLY_REWARD_CARRYOVER_PASS=1"

# Restore an isolated debug save shaped like a run after ascension.
# The already-collected wealth goal must not become the next goal.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez weeklyAfterAscension true > "$EVIDENCE/weekly-seed.txt"
sleep 1
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/weekly-restart.txt" || fail "weekly-restart"
sleep 3
dismiss_offline_dialog_if_present "weekly-restart-offline"
click_node "GOALS" "weekly-open-goals"
for attempt in 1 2 3 4 5; do
  dump_ui "weekly-summary-$attempt"
  if grep -Fq 'WEEKLY COMMAND' "$EVIDENCE/weekly-summary-$attempt.xml" &&
     grep -Fq 'Next: Tap Storm · 350 / 500' "$EVIDENCE/weekly-summary-$attempt.xml" &&
     grep -Fq '1/4 objectives complete' "$EVIDENCE/weekly-summary-$attempt.xml"; then
    cp "$EVIDENCE/weekly-summary-$attempt.xml" "$EVIDENCE/weekly-summary.xml"
    break
  fi
  (( attempt < 5 )) || fail "weekly-summary-missing-claimed-or-focus"
  adb shell input swipe 530 1550 530 1080 450
  sleep 1
done
timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/weekly-summary.png" || fail "weekly-summary-capture"
test -s "$EVIDENCE/weekly-summary.png" || fail "weekly-summary-empty"
echo "FUNCTIONAL_WEEKLY_ASCENSION_FIXTURE_PASS=1 completed=1/4 focus=tap progress=350/500"
click_resolved_node "WEEKLY COMMAND" "weekly-open-command" --owned-label
click_resolved_node "Go to the Power Core" "weekly-route-to-core" --owned-label
assert_ui_snapshot "weekly-core-destination" \
  "Power Core: collect" "weekly-core-visible" \
  "Inspect plot: Street Stand" "weekly-city-visible"
assert_ui_not_contains "Go to the Power Core" "weekly-dialog-closed-on-navigation"
echo "FUNCTIONAL_WEEKLY_ACTION_ROUTE_PASS=1"

# Claim two whole weekly rewards while the third cannot fit, then restart.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez weeklyLimitedWallet true > "$EVIDENCE/weekly-limited-wallet-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/weekly-limited-wallet-launch.txt" || fail "weekly-limited-wallet-launch"
dismiss_offline_dialog_if_present "weekly-limited-wallet-offline"
click_node "GOALS" "weekly-limited-wallet-goals"
for attempt in 1 2 3 4 5; do
  dump_ui "weekly-limited-wallet-find-$attempt"
  weekly_dock="$EVIDENCE/weekly-limited-wallet-find-$attempt.xml"
  if grep -Fq 'WEEKLY COMMAND' "$weekly_dock" &&
     grep -Fq '2 CLAIM' "$weekly_dock" &&
     grep -Fq '1 reward waiting for wallet space' "$weekly_dock"; then
    echo "FUNCTIONAL_WEEKLY_DOCK_WALLET_QUOTE_PASS=1"
    break
  fi
  (( attempt < 5 )) || fail "weekly-limited-wallet-missing-dock-or-quote"
  adb shell input swipe 530 1550 530 1080 450
  sleep 1
done
click_resolved_node "WEEKLY COMMAND" "weekly-limited-wallet-open" --owned-label
click_resolved_node "COLLECT 2 REWARDS · +50 GEMS" "weekly-limited-wallet-collect" --owned-label
assert_ui_contains "REWARDS CLAIMED. Goals: 2 · Gems: +50" "weekly-limited-wallet-exact-receipt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/weekly-limited-wallet-restart.txt" || fail "weekly-limited-wallet-restart"
dismiss_offline_dialog_if_present "weekly-limited-wallet-restart-offline"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p = json.loads(json.load(sys.stdin)["progress"])
m = p["meta"]
assert p["gems"] == 2**31 - 1 - 5
assert set(m["claimedChallengeIds"]) == {m["challengeWeekKey"] + ":" + key for key in ("tap", "scale")}
assert p["lifetimeCash"] >= 10_000_000
' || fail "weekly-limited-wallet-durable-rewards"
echo "FUNCTIONAL_WEEKLY_PARTIAL_WALLET_CLAIM_PASS=1"

# Reuse the constrained wallet from a clean fixture, through the main Goals button.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez weeklyLimitedWallet true > "$EVIDENCE/campaign-limited-wallet-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/campaign-limited-wallet-launch.txt" || fail "campaign-limited-wallet-launch"
dismiss_offline_dialog_if_present "campaign-limited-wallet-offline"
click_node "GOALS" "campaign-limited-wallet-goals"
assert_ui_contains "gems will remain unclaimed." "campaign-limited-wallet-remainder"
campaign_quote=$(python3 - "$EVIDENCE/campaign-limited-wallet-remainder.xml" <<'PY_CAMPAIGN_QUOTE'
import re, sys, xml.etree.ElementTree as ET
for node in ET.parse(sys.argv[1]).iter("node"):
    label = node.get("text", "") + " " + node.get("content-desc", "")
    match = re.search(r"COLLECT AVAILABLE \((\d+)\) · \+(\d+) GEMS", label)
    if match:
        print(match[1], match[2])
        break
else:
    raise SystemExit("partial campaign quote not visible")
PY_CAMPAIGN_QUOTE
) || fail "campaign-limited-wallet-quote"
read -r campaign_count campaign_gems <<< "$campaign_quote"
(( campaign_count > 1 && campaign_gems > 0 && campaign_gems <= 55 )) || fail "campaign-limited-wallet-invalid-quote"
click_resolved_node "COLLECT AVAILABLE ($campaign_count) · +$campaign_gems GEMS" "campaign-limited-wallet-collect" --owned-label
assert_ui_contains "REWARDS CLAIMED. Goals: $campaign_count · Gems: +$campaign_gems" "campaign-limited-wallet-exact-receipt"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p = json.loads(json.load(sys.stdin)["progress"])
m = p["meta"]
count = sum(len(m.get(k, [])) for k in ("claimedMissionIds", "claimedAchievementIds", "claimedChallengeIds"))
assert count == int(sys.argv[1]) and p["gems"] == 2**31 - 1 - 55 + int(sys.argv[2])
assert m["challengeWeekKey"] + ":wealth" not in m.get("claimedChallengeIds", [])
' "$campaign_count" "$campaign_gems" || fail "campaign-limited-wallet-durable-rewards"
echo "FUNCTIONAL_GOALS_PARTIAL_WALLET_CLAIM_PASS=1"

# Verify the multiplier preview and the actual purchase on the same quoted level.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez investmentMilestone true > "$EVIDENCE/investment-milestone-seed.txt"
sleep 1
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/investment-milestone-restart.txt" || fail "investment-milestone-restart"
sleep 3
dismiss_offline_dialog_if_present "investment-milestone-offline"
for attempt in 1 2 3 4 5; do
  dump_ui "investment-milestone-find-$attempt"
  if grep -Fq 'Milestone bonus ×2' "$EVIDENCE/investment-milestone-find-$attempt.xml" &&
     grep -Fq 'LV 9 → 10' "$EVIDENCE/investment-milestone-find-$attempt.xml" &&
     grep -Fq 'Buy 1 level for' "$EVIDENCE/investment-milestone-find-$attempt.xml" &&
     grep -Fq 'Pays for itself' "$EVIDENCE/investment-milestone-find-$attempt.xml"; then
    cp "$EVIDENCE/investment-milestone-find-$attempt.xml" "$EVIDENCE/investment-milestone-quote.xml"
    break
  fi
  (( attempt < 5 )) || fail "investment-milestone-quote-missing"
  adb shell input swipe 530 1550 530 1150 450
  sleep 1
done
click_node "Milestone bonus ×2" "investment-milestone-read-forecast"
assert_ui_contains "LV 9 → 10" "investment-milestone-no-preview-charge"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/investment-milestone-before.json"
click_resolved_node "Buy 1 level for" "investment-milestone-buy" --visible-button-prefix
sleep 3
for attempt in 1 2 3 4; do
  dump_ui "investment-milestone-owned-$attempt"
  if grep -Eq 'LV 10([^0-9]|$)' "$EVIDENCE/investment-milestone-owned-$attempt.xml"; then
    break
  fi
  (( attempt < 4 )) || fail "investment-milestone-not-purchased"
  sleep 1
done
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys, time
old = json.loads(json.load(open(sys.argv[1]))["progress"])
new = json.loads(json.load(sys.stdin)["progress"])
assert old["boostEndsAtMillis"] > int(time.time() * 1000)
assert new["boostEndsAtMillis"] - old["boostEndsAtMillis"] == 300_000
assert new["gems"] - old["gems"] == 5
' "$EVIDENCE/investment-milestone-before.json" || fail "investment-milestone-boost-must-extend"
echo "FUNCTIONAL_MILESTONE_BOOST_EXTENSION_PASS=1"
echo "FUNCTIONAL_CITY_MILESTONE_PREVIEW_PASS=1 from=9 to=10 factor=2"

# A hired manager with a closed business should become productive via the real
# OPEN BUSINESS control, without requiring the player to leave the roster.
click_node "MANAGERS" "dormant-manager-open-roster"
assert_ui_snapshot "dormant-manager-noah" \
  "Noah" "dormant-manager-noah" \
  "Managers reinvest surplus automatically." "dormant-manager-auto-on" \
  "AWAITING BUSINESS OPENING" "dormant-manager-before-opening" \
  "OPEN BUSINESS ·" "dormant-manager-manual-opening-available"
echo "FUNCTIONAL_MANAGER_MANUAL_OPENING_REQUIRED_PASS=1"
click_resolved_node "OPEN BUSINESS ·" "dormant-manager-open-business"
assert_ui_not_contains "AWAITING BUSINESS OPENING" "dormant-manager-now-active"
assert_ui_not_contains "OPEN BUSINESS ·" "dormant-manager-no-repeat-opening"
assert_ui_contains "Base while away:" "dormant-manager-producing"
grep -Eq 'Base while away: \+\$?[1-9]' "$EVIDENCE/dormant-manager-producing.xml" || fail "dormant-manager-offline-income-not-positive"
echo "FUNCTIONAL_MANAGER_OPEN_BUSINESS_PASS=1"
click_node "EMPIRE" "back-after-dormant-manager"

# Independently verify the District Network shortcut in a later seeded run.
seek_city_ascension shortcut "ascension-shortcut"
# The shortcut must reveal the real early-game requirement, without opening
# the destructive confirmation UI or changing any progress.
for attempt in {1..4}; do
  dump_ui "ascension-target-$attempt"
  if grep -Fq 'Run capital:' "$EVIDENCE/ascension-target-$attempt.xml" &&
     grep -Fq 'to next Legacy point' "$EVIDENCE/ascension-target-$attempt.xml" &&
     grep -Fq 'BUILD MORE CAPITAL' "$EVIDENCE/ascension-target-$attempt.xml" &&
     ! grep -Fq 'CONFIRM ASCENSION' "$EVIDENCE/ascension-target-$attempt.xml"; then
    cp "$EVIDENCE/ascension-target-$attempt.xml" "$EVIDENCE/ascension-target.xml"
    break
  fi
  (( attempt < 4 )) || fail "ascension-locked-target-not-visible"
  sleep 1
done
echo "FUNCTIONAL_ASCENSION_LOCKED_TARGET_PASS=1"
# Noah stops immediately before level 10. The forecast must not spend and
# the manual button must cross the milestone through the normal purchase path.
click_node "MANAGERS" "manager-milestone-roster"
click_resolved_node "VIEW NEXT MANUAL MILESTONE" "manager-milestone-shortcut"
assert_ui_snapshot "manager-milestone-shortcut-target" \
  "Noah" "manager-milestone-shortcut-manager" \
  "Buy milestone level 10" "manager-milestone-shortcut-still-unpaid"
echo "FUNCTIONAL_MANAGER_MILESTONE_SHORTCUT_PASS=1"
assert_ui_contains "Base offline after milestone:" "manager-milestone-forecast"
click_node "Base offline after milestone:" "manager-milestone-tap-forecast"
assert_ui_contains "Buy milestone level 10" "manager-milestone-still-ready"
click_resolved_node "Buy milestone level 10" "manager-milestone-buy"
sleep 3
assert_ui_contains "REINVESTS SURPLUS" "manager-milestone-reinvestment-ready"
assert_ui_not_contains "Buy milestone level 10" "manager-milestone-no-repeat"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][1] >= 10 and 1 in p["hiredManagerIds"]
' || fail "manager-milestone-not-persisted"
echo "FUNCTIONAL_MANAGER_MILESTONE_PASS=1 business=1 minimum_level=10"

# Isolate the featured district from the earlier save. There is enough cash
# for multiple levels, so MAX would expose a mismatch between quote and action.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez districtOpening true > "$EVIDENCE/district-opening-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/district-opening-restart.txt" || fail "district-opening-restart"
sleep 3
dismiss_offline_dialog_if_present "district-opening-offline"
# The mode label is a non-clickable child of the radio hit area.
for attempt in {1..8}; do
  dump_ui "district-max-find-$attempt"
  if max_coords=$(purchase_mode_radio "$EVIDENCE/district-max-find-$attempt.xml" coords); then break; fi
  (( attempt < 8 )) || fail "district-max-selector-missing"
  adb shell input swipe 560 1550 560 1110 430
done
read -r max_x max_y <<<"$max_coords"
adb shell input tap "$max_x" "$max_y"
sleep 1
dump_ui "district-max-selected"
purchase_mode_radio "$EVIDENCE/district-max-selected.xml" checked || fail "district-max-radio-not-selected"

# MAX now sits before the advisor. Continue past the advisor and the
# network header to reach the independent district card and its forecast.
for attempt in {1..12}; do
  dump_ui "district-open-find-$attempt"
  district_open_ui="$EVIDENCE/district-open-find-$attempt.xml"
  if grep -Fq 'To earn offline from this district' "$district_open_ui" &&
     grep -Fq 'Opening + hiring:' "$district_open_ui" &&
     grep -Eq 'Opening alone pays back in .+ at base earnings, game open\.' "$district_open_ui" &&
     grep -Eq 'If you build now: [0-9][0-9.,]*[KMBT]? left in cash and [0-9][0-9.,]*[KMBT]? more to hire Nova\.' "$district_open_ui" &&
     grep -Eq 'This district earns [1-9][0-9.]*[KMB]?/min offline' "$district_open_ui" &&
     grep -Fq 'OPEN BUSINESS · 500K' "$district_open_ui"; then break; fi
  (( attempt < 12 )) || fail "district-opening-forecast-or-quote-missing"
  adb shell input swipe 560 1570 560 1150 450
done
# Tap forecast text itself, not the nearby purchase control.
click_node "To earn offline from this district" "district-tap-forecast"
assert_ui_contains "OPEN BUSINESS · 500K" "district-still-closed"
click_node "OPEN BUSINESS · 500K" "district-buy-one"
dump_ui "district-opening-receipt"
grep -Eq 'Open · [1-9][0-9.]*[KMB]?/s base' "$EVIDENCE/district-opening-receipt.xml" ||
  fail "district-opening-receipt-missing"
echo "FUNCTIONAL_CITY_OPENING_RECEIPT_PASS=1"
for attempt in {1..4}; do
  dump_ui "district-manager-find-$attempt"
  if grep -Fq 'View Nova · hiring cost' "$EVIDENCE/district-manager-find-$attempt.xml"; then break; fi
  (( attempt < 4 )) || fail "district-manager-cta-missing"
  adb shell input swipe 560 1540 560 1230 420
done
click_node "View Nova · hiring cost" "district-open-nova"
for attempt in {1..4}; do
  dump_ui "district-nova-card-$attempt"
  roster="$EVIDENCE/district-nova-card-$attempt.xml"
  if grep -Fq 'text="District: Tech Company"' "$roster"; then break; fi
  # The focused route must reveal the actual card without a player scroll.
  (( attempt < 4 )) || fail "district-nova-direct-card-missing"
  sleep 1
done
python3 - "$roster" <<'PY_NOVA'
import sys, xml.etree.ElementTree as ET
names = {"Maya", "Noah", "Ava", "Leo", "Nova"}
visible = [n.get("text") for n in ET.parse(sys.argv[1]).iter("node") if n.get("text") in names]
if not visible or visible[0] != "Nova":
    raise SystemExit(f"expected Nova first, got {visible}")
PY_NOVA
echo "FUNCTIONAL_MANAGER_ROUTE_DIRECT_PASS=1"

# Inspect only the isolated debug fixture's own checkpoint. Cash and lifetime
# grow together as soon as the district earns, so their difference is the debit.
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p = json.loads(json.load(sys.stdin)["progress"])
if p["businessLevels"][:5] != [0, 0, 0, 0, 1]:
    raise SystemExit("not a single Tech Company level")
if p["hiredManagerIds"]:
    raise SystemExit("opening the roster charged for a manager")
if not math.isclose(p["lifetimeCash"] - p["cash"], 500_000, rel_tol=0, abs_tol=.01):
    raise SystemExit("district opening did not debit the displayed price")
' || fail "district-opening-checkpoint-mismatch"
click_node "Back to district" "district-return-from-nova"
assert_ui_contains "View Nova · hiring cost" "district-return-restored"
echo "FUNCTIONAL_CITY_DISTRICT_OPENING_AND_MANAGER_PASS=1 mode=MAX level=1 debit=500000 manager=Nova"

# The isolated Tech Company fixture has earned its first Legacy point. Perform
# one actual ascension, go back to the top without swiping, and reopen the stand.
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/ascension-before.json"
click_node "GOALS" "ascension-restart-away-from-city"
click_node "EMPIRE" "ascension-restart-back-to-top"
click_resolved_node "ASCENSION READY" "ascension-restart-quick-link"
click_resolved_node "REVIEW +" "ascension-restart-review"
for attempt in 1 2 3; do
  dump_ui "ascension-risk-find-$attempt"
  if grep -Fq 'GEMS BEFORE ASCENDING' "$EVIDENCE/ascension-risk-find-$attempt.xml"; then break; fi
  (( attempt < 3 )) || fail "ascension-reward-rescue-missing"
  adb shell input swipe 530 1250 530 740 350
  sleep 1
done
# While the fixture has unclaimed rewards, the visible confirm button must
# not offer an enabled action. Never tap it in this negative scenario.
risk_ui="$EVIDENCE/ascension-risk-find-$attempt.xml"
grep -Fq 'ASCEND +' "$risk_ui" || fail "ascension-risk-confirm-not-visible"
if python3 "$SCRIPT_DIR/ui_click_target.py" "$risk_ui" "ASCEND +" --visible-button-prefix >/dev/null 2>&1; then
  fail "ascension-risk-confirm-enabled-without-acknowledgment"
fi
echo "FUNCTIONAL_ASCENSION_UNCLAIMED_CONFIRM_BLOCKED_PASS=1"
rescue_quote=$(python3 - "$risk_ui" <<'PY_ASCENSION_QUOTE'
import re, sys, xml.etree.ElementTree as ET
for node in ET.parse(sys.argv[1]).iter("node"):
    label = node.get("text", "") + " " + node.get("content-desc", "")
    match = re.search(r"COLLECT \+(\d+) GEMS BEFORE ASCENDING", label)
    if match:
        print(match[1])
        break
else:
    raise SystemExit("ascension rescue quote not visible")
PY_ASCENSION_QUOTE
) || fail "ascension-rescue-quote-not-readable"
click_resolved_node "GEMS BEFORE ASCENDING" "ascension-collect-at-risk"
assert_ui_contains "Ascension is still pending" "ascension-rewards-credited-before-reset"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
previous = json.loads(json.load(open(sys.argv[1]))["progress"])
current = json.loads(json.load(sys.stdin)["progress"])
assert current["gems"] - previous["gems"] == int(sys.argv[2])
assert current["meta"].get("prestigeCount", 0) == previous["meta"].get("prestigeCount", 0)
assert current["businessLevels"] == previous["businessLevels"]
' "$EVIDENCE/ascension-before.json" "$rescue_quote" || fail "ascension-rescue-must-credit-only-the-quote"
# Read both forecast lines on one real preview before changing the save.
seek_ascension_restart_forecast() {
  local preview_attempt snapshot
  for preview_attempt in {1..5}; do
    dump_ui "ascension-forecast-find-$preview_attempt"
    snapshot="$EVIDENCE/ascension-forecast-find-$preview_attempt.xml"
    if grep -Fq 'Your starting cash covers reopening the stand for ' "$snapshot" &&
       grep -Fq 'Once open:' "$snapshot"; then
      cp "$snapshot" "$EVIDENCE/ascension-forecast-before.xml"
      return
    fi
    adb shell input swipe 530 1250 530 740 350 || fail "ascension-forecast-scroll"
    sleep 1
  done
  fail "ascension-restart-forecast-not-visible"
}
seek_ascension_restart_forecast
click_resolved_node "ASCEND +" "ascension-restart-confirm" --visible-button-prefix
# Allow the celebration and normal save debounce to finish without touching either.
sleep 4
assert_ui_contains "A new run begins" "ascension-restart-at-top"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/ascension-after.json"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/ascension-cold-start.txt" || fail "ascension-cold-start"
dismiss_offline_dialog_if_present "ascension-cold-start-offline"
assert_ui_contains "A new run begins" "ascension-cold-start-new-run"
dump_ui "ascension-forecast-after"
python3 - "$EVIDENCE/ascension-forecast-before.xml" "$EVIDENCE/ascension-forecast-after.xml" <<'PY_ASCENSION_FORECAST' || fail "ascension-forecast-changed-after-restart"
import sys, xml.etree.ElementTree as ET

def forecast(path):
    lines = {n.get("text", "").strip() for n in ET.parse(path).iter("node")}
    amount = {line for line in lines if line.startswith("Once open:") and "/s in-game" in line}
    assert len(amount) == 1, (path, sorted(amount))
    return amount.pop()

a, b = map(forecast, sys.argv[1:])
assert a == b, (a, b)
PY_ASCENSION_FORECAST
echo "FUNCTIONAL_ASCENSION_FORECAST_MATCHES_RESTART_PASS=1"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/ascension-restarted.json"
click_resolved_node "Reopen the stand" "ascension-restart-reopen-stand"
assert_ui_not_contains "Reopen the stand" "ascension-restart-card-completed"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$EVIDENCE/ascension-reopened.json"
python3 - "$EVIDENCE" <<'PY_ASCENSION_RESTART' || fail "ascension-restart-checkpoint-mismatch"
import json, sys
from pathlib import Path
folder = Path(sys.argv[1])
checkpoints = {
    step: json.loads((folder / f"ascension-{step}.json").read_text())
    for step in ("before", "after", "restarted", "reopened")
}
before, reset, restarted, reopened = (
    json.loads(checkpoints[step]["progress"])
    for step in ("before", "after", "restarted", "reopened")
)
for field in ("prestigePoints", "businessLevels", "hiredManagerIds", "gems", "cash", "lifetimeCash", "allTimeCash", "upgradeRanks"):
    assert restarted[field] == reset[field], field
for field in ("claimedMissionIds", "claimedAchievementIds", "claimedChallengeIds", "unclaimedPastChallengeIds"):
    assert set(restarted["meta"][field]) == set(reset["meta"][field]), field
assert restarted["meta"]["prestigeCount"] == reset["meta"]["prestigeCount"] == before["meta"]["prestigeCount"] + 1
assert all(
    set(checkpoint["creditedPurchases"]) == set(checkpoints["before"]["creditedPurchases"])
    for checkpoint in checkpoints.values()
)
assert before["prestigePoints"] == 0 and before["businessLevels"][4] == 1
assert reset["prestigePoints"] == reopened["prestigePoints"] == 1
assert not any(reset["businessLevels"]) and not reset["hiredManagerIds"]
assert reset["cash"] == 10.0 and reset["lifetimeCash"] == 10.0
assert reset["allTimeCash"] >= before["allTimeCash"] >= 1_000_000.0
assert reset["gems"] == reopened["gems"] and reset["gems"] >= before["gems"] + 15
assert reopened["businessLevels"][0] == 1 and not any(reopened["businessLevels"][1:])
PY_ASCENSION_RESTART
echo "FUNCTIONAL_ASCENSION_REWARDS_RESCUED_PASS=1"
echo "FUNCTIONAL_ASCENSION_RESTART_PASS=1 legacy=1 stand=1"
echo "FUNCTIONAL_ASCENSION_COLD_RESTART_PASS=1"

# Check the reverse onboarding order: Maya already hired, stand still closed.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez mayaBeforeStand true > "$EVIDENCE/maya-before-stand-seed.txt"
sleep 1
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/maya-before-stand-restart.txt" || fail "maya-before-stand-restart"
sleep 3
dismiss_offline_dialog_if_present "maya-before-stand-offline"
click_node "SETTINGS" "maya-before-stand-settings"
click_node "Restore first empire guide" "maya-before-stand-restore"
assert_ui_contains "Open your first stand" "maya-before-stand-guide"
click_resolved_node "Open your first stand" "maya-before-stand-open"
assert_ui_not_contains "Hide guide" "maya-before-stand-guide-completed"
assert_ui_owned_level_present "maya-before-stand-owned"
click_node "MANAGERS" "maya-before-stand-roster"
assert_ui_contains "Base while away:" "maya-before-stand-positive-income"
grep -Eq 'Base while away: \+\$?[1-9]' "$EVIDENCE/maya-before-stand-positive-income.xml" ||
  fail "maya-before-stand-offline-income-not-positive"
echo "FUNCTIONAL_FIRST_GUIDE_MAYA_BEFORE_STAND_PASS=1"

# Re-anchor the list at the top so the settings gear is visible for the locale check.
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/post-investment-restart.txt" || fail "post-investment-restart"
sleep 3
dismiss_offline_dialog_if_present "post-investment-restart-offline"

# Check the real in-game locale preference on a fresh Activity.
click_node "EMPIRE" "french-locale-empire"
click_node "SETTINGS" "french-locale-settings"
# Language is reachable directly, without crossing audio sliders or reset controls.
click_node "LANGUAGE" "french-locale-open-picker"
click_node "FRANÇAIS" "french-locale-select"
# The settings dialog stays open when the Activity relaunches. Verify the
# French control, then close it explicitly before asserting the city labels.
click_node "FERMER" "french-locale-close-settings"
dismiss_offline_dialog_if_present "french-first-return" "BON RETOUR" "RETOURNER À MON EMPIRE"
assert_ui_contains "NIV " "french-city-labels"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/french-locale-restart.txt" || fail "french-locale-restart-failed"
sleep 3
dismiss_offline_dialog_if_present "french-restart-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
assert_ui_contains "NIV " "french-city-labels-after-restart"
grep -Eq '×[0-9]+,[0-9]+' "$EVIDENCE/french-city-labels-after-restart.xml" ||
  fail "french-decimal-multiplier-not-localized"
echo "FUNCTIONAL_FRENCH_DECIMAL_PASS=1"
timeout -k 5s 25s adb exec-out screencap -p > "$EVIDENCE/french-city.png" || fail "french-city-capture"
test -s "$EVIDENCE/french-city.png" || fail "french-city-capture-empty"
echo "FUNCTIONAL_FRENCH_CITY_RESTART_PASS=1"

# End-of-run, isolated debug emulator: prove a broken save cannot become a
# fresh empire, then restore this fixture's own valid checkpoint and retry.
adb shell am force-stop "$PKG"
valid_checkpoint=$(mktemp)
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json > "$valid_checkpoint" || fail "recovery-checkpoint-capture"
test -s "$valid_checkpoint" || fail "recovery-checkpoint-empty"
adb shell "run-as $PKG sh -c 'printf \"\\377\" > files/datastore/zero_empire_save_v2.preferences_pb; printf invalid > files/zero_empire_backup.json'" ||
  fail "recovery-fixture-write"
adb shell am start -W -n "$ACT" > "$EVIDENCE/save-recovery-start.txt" || fail "recovery-start"
sleep 3
assert_ui_contains "Impossible d’ouvrir ta sauvegarde" "save-recovery-blocks-fresh-empire"
test "$(adb exec-out run-as "$PKG" cat files/zero_empire_backup.json)" = invalid || fail "save-recovery-overwrote-checkpoint"
adb shell -T "run-as $PKG sh -c 'cat > files/zero_empire_backup.json'" < "$valid_checkpoint" || fail "recovery-fixture-restore"
click_node "RÉESSAYER" "save-recovery-retry"
dismiss_offline_dialog_if_present "save-recovery-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
assert_ui_contains "NIV " "save-recovery-reopened-city"
# A level label alone could come from a fresh empire. Read only the
# synthetic fixture and verify the restored manager, stand and ledger.
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
with open(sys.argv[1]) as f:
    before = json.load(f)
after = json.load(sys.stdin)
old, new = (json.loads(item["progress"]) for item in (before, after))
assert 0 in old["hiredManagerIds"] and old["businessLevels"][0] > 0
assert new["hiredManagerIds"] == old["hiredManagerIds"]
assert new["businessLevels"][0] >= old["businessLevels"][0]
assert new["gems"] == old["gems"] and new["prestigePoints"] == old["prestigePoints"]
assert sorted(after["creditedPurchases"]) == sorted(before["creditedPurchases"])
' "$valid_checkpoint" || fail "save-recovery-restored-checkpoint-mismatch"
rm -f "$valid_checkpoint"
echo "FUNCTIONAL_SAVE_RECOVERY_RETRY_PASS=1"

# Real round trip through AOSP DocumentsUI on the isolated smoke emulator.
# Only inspect/delete the new synthetic document created by this scenario.
portable_name="Zero-to-Empire.json"
portable_path="/sdcard/Download/$portable_name"
adb shell test ! -e "$portable_path" || fail "portable-export-fixture-already-exists"
click_document_node() {
  local label="$1" evidence="$2"
  local attempt coords x y
  for attempt in 1 2 3; do
    dump_ui "$evidence-$attempt"
    if coords=$(python3 - "$EVIDENCE/$evidence-$attempt.xml" "$label" <<'PY_DOCUMENT'
import re, sys, xml.etree.ElementTree as ET
root = ET.parse(sys.argv[1]).getroot()
label = sys.argv[2].casefold()
packages = {"com.android.documentsui", "com.google.android.documentsui"}
def resource(node):
    return node.get("resource-id", "").rsplit("/", 1)[-1]

# The drawer and the obscured toolbar can both expose "Downloads".
# Only the drawer's root entry actually changes location and closes it.
roots = next((node for node in root.iter("node") if resource(node) == "roots_list"
              and node.get("package") in packages), None)
if label == "downloads":
    if roots is None:
        raise SystemExit(1)
    nodes = roots.iter("node")
else:
    if roots is not None:
        raise SystemExit(1)
    nodes = root.iter("node")
found = []
for node in nodes:
    if node.get("package") not in packages:
        continue
    if label not in {node.get("text", "").strip().casefold(),
                     node.get("content-desc", "").strip().casefold()} or node.get("enabled") != "true":
        continue
    if label == "save" and (resource(node) != "button1" or node.get("clickable") != "true"):
        continue
    bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", ""))
    if bounds:
        x1, y1, x2, y2 = map(int, bounds.groups())
        if x1 < x2 and y1 < y2:
            found.append(((x2-x1)*(y2-y1), (x1+x2)//2, (y1+y2)//2))
if not found:
    raise SystemExit(1)
_, x, y = min(found)
print(x, y)
PY_DOCUMENT
); then
      read -r x y <<<"$coords"
      adb shell input tap "$x" "$y" || fail "documentsui-tap-failed:$label"
      sleep 1
      return
    fi
    sleep 1
  done
  fail "documentsui-control-not-found:$label"
}

open_french_save_files() {
  click_node "RÉGLAGES" "$1-settings"
  click_resolved_node "Sauvegardes" "$1-save-files" --owned-label
}

open_french_save_files "portable-export"
click_node "Exporter la sauvegarde en fichier" "portable-export-picker"
click_document_node "Show roots" "portable-export-roots"
click_document_node "Downloads" "portable-export-downloads"
click_document_node "Save" "portable-export-write"
assert_ui_contains "Fichier de sauvegarde enregistré : $portable_name" "portable-export-ack"
adb exec-out cat "$portable_path" > "$EVIDENCE/portable-export.json" || fail "portable-export-readback"
python3 - "$EVIDENCE/portable-export.json" <<'PY_PORTABLE_EXPORT' || fail "portable-export-invalid"
import json, sys
with open(sys.argv[1], encoding="utf-8") as f:
    data = json.load(f)
assert data["version"] == 1
assert data["businessLevels"][0] > 0 and 0 in data["hiredManagerIds"]
assert isinstance(data["meta"]["totalTaps"], int)
assert not {"creditedPurchases","privateBackupVersion","lastSeenMillis"} & data.keys()
PY_PORTABLE_EXPORT
echo "FUNCTIONAL_SAVE_DOCUMENT_EXPORT_PASS=1"

# Use distinct labels so a stale hierarchy cannot tap the backup dialog twice.
click_node "Retour aux réglages" "portable-export-close-files"
click_node "FERMER" "portable-export-close-settings"
click_node "Cœur de puissance" "portable-change-progress"
open_french_save_files "portable-import"
click_node "Ouvrir un fichier de sauvegarde" "portable-import-picker"
click_document_node "Show roots" "portable-import-roots"
click_document_node "Downloads" "portable-import-downloads"
click_document_node "$portable_name" "portable-import-select"
assert_ui_snapshot "portable-import-review" \
  "Vérifier la sauvegarde" "portable-import-review" \
  "Fichier : $portable_name" "portable-import-review-file" \
  "Gemmes :" "portable-import-review-gems"
if grep -Fq 'Exporter la sauvegarde en fichier' "$EVIDENCE/portable-import-review.xml"; then
  fail "file-review-overlays-file-controls"
fi
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
with open(sys.argv[1], encoding="utf-8") as f:
    exported = json.load(f)
current = json.loads(json.load(sys.stdin)["progress"])
assert current["meta"]["totalTaps"] == exported["meta"]["totalTaps"] + 1
' "$EVIDENCE/portable-export.json" || fail "portable-preview-changed-live-progress"
click_node "Remplacer la progression" "portable-confirm-import"
for attempt in 1 2 3; do
  dump_ui "portable-import-saved"
  if grep -Fq 'SAUVEGARDE IMPORTÉE' "$EVIDENCE/portable-import-saved.xml"; then break; fi
  (( attempt < 3 )) || fail "portable-import-no-durable-confirmation"
  sleep 1
done
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
with open(sys.argv[1], encoding="utf-8") as f:
    exported = json.load(f)
restored = json.loads(json.load(sys.stdin)["progress"])
assert restored["meta"]["totalTaps"] == exported["meta"]["totalTaps"]
assert restored["hiredManagerIds"] == exported["hiredManagerIds"]
assert restored["gems"] == exported["gems"] and restored["prestigePoints"] == exported["prestigePoints"]
assert restored["businessLevels"][0] >= exported["businessLevels"][0]
' "$EVIDENCE/portable-export.json" || fail "portable-import-checkpoint-mismatch"
adb shell rm -- "$portable_path" || fail "portable-fixture-cleanup"
echo "FUNCTIONAL_SAVE_DOCUMENT_ROUNDTRIP_PASS=1"

check_expired_daily_streak

check_no_fatal
if grep -E "ANR in $PKG|am_anr.*$PKG" "$EVIDENCE/logcat.txt"; then
  fail "anr-detected"
fi
echo "FUNCTIONAL_PROGRESSION_SMOKE_PASS=1"
exit 0
fi

# Districts runs on a separate fresh emulator so the price and lifecycle
# checks do not wait behind the earlier save, lab and ascension fixtures.
adb shell am start -W -n "$ACT" > "$EVIDENCE/districts-locale-start.txt"
sleep 3
click_node "SETTINGS" "districts-open-settings"
click_node "LANGUAGE" "districts-open-language"
click_node "FRANÇAIS" "districts-choose-french"
click_node "FERMER" "districts-close-settings"

assert_auto_invest_setting() {
  local expected="$1" attempt
  for attempt in {1..5}; do
    if adb exec-out run-as "$PKG" cat shared_prefs/zero_empire_settings.xml |
       grep -Fq "name=\"auto_invest_enabled\" value=\"$expected\""; then return; fi
    sleep 1
  done
  fail "auto-invest-not-$expected"
}

# The two scopes share setup, not emulator state. The latter starts at its
# own paid-construction fixture below, so a stopped emulator cannot erase it.
if [[ "$MODE" != districts-expansion && "$MODE" != late-frontier ]]; then
if [[ "$MODE" != districts-tail ]]; then
if [[ "$MODE" != noah-choice ]]; then
# Seed an exact priced level-10 guide independently of the save suite.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -a "$PKG.DEBUG_SMOKE_SEED" \
  -n "$PKG/.SmokeSeedReceiver" --ez guideMilestone true > "$EVIDENCE/guide-milestone-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/guide-milestone-start.txt" || fail "guide-milestone-start"
sleep 3
dismiss_offline_dialog_if_present "guide-milestone-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
assert_ui_snapshot "guide-milestone-before" \
  "Stand : 1/10" "guide-milestone-stand-one" \
  "Atteindre le niv. 10" "guide-milestone-visible"
click_resolved_node "Atteindre le niv. 10" "guide-milestone-accept"
assert_ui_contains "pour recruter Maya" "guide-milestone-next-maya"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p = json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][0] == 10 and not p["hiredManagerIds"]
assert p["meta"]["totalPurchases"] == 10
expected = math.fsum(10.0 * 1.15**level for level in range(1, 10))
assert math.isclose(p["lifetimeCash"] - p["cash"], expected, rel_tol=0.0, abs_tol=.001)
' || fail "guide-milestone-quote-not-applied-exactly"
echo "FUNCTIONAL_FIRST_GUIDE_EXACT_MILESTONE_PASS=1"
assert_ui_snapshot "guide-shop-before" \
  "Ouvrir l’épicerie" "guide-shop-offer" \
  "/s en jeu (base)" "guide-shop-active-forecast" \
  "plus tôt" "guide-shop-maya-time-saved" \
  "pour recruter Maya" "guide-shop-main-goal" \
  "jeu ouvert." "guide-maya-funding-foreground"
echo "FUNCTIONAL_FIRST_GUIDE_FUNDING_FOREGROUND_PASS=1"
python3 - "$EVIDENCE/guide-shop-before.xml" <<'PY_GUIDE_VIEWPORT'
import re, sys, xml.etree.ElementTree as ET
nodes = list(ET.parse(sys.argv[1]).iter("node"))
def bounds(node):
    coordinates = re.findall(r"\d+", node.get("bounds", ""))
    return tuple(map(int, coordinates)) if len(coordinates) == 4 else (0, 0, 0, 0)
scrolling = [bounds(n) for n in nodes if n.get("scrollable") == "true"
             and n.get("package") == "com.zerotoempire.game"]
guide = [bounds(n) for n in nodes if n.get("text", "").startswith("Gagne +")]
assert scrolling and guide, "city viewport or guide earn control missing"
viewport = max(scrolling, key=lambda b: (b[2] - b[0]) * (b[3] - b[1]))
assert all(b[1] >= viewport[3] for b in guide), (viewport, guide)
PY_GUIDE_VIEWPORT
echo "FUNCTIONAL_FIRST_GUIDE_CLEAR_VIEWPORT_PASS=1"
click_resolved_node "Ouvrir l’épicerie" "guide-shop-accept"
assert_ui_not_contains "Ouvrir l’épicerie" "guide-shop-no-repeat"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p = json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][:2] == [10, 1] and not p["hiredManagerIds"]
assert p["meta"]["totalPurchases"] == 11
expected = math.fsum(10.0 * 1.15**level for level in range(1, 10)) + 120.0
assert math.isclose(p["lifetimeCash"] - p["cash"], expected, rel_tol=0.0, abs_tol=.001)
' || fail "guide-shop-quote-not-applied-exactly"
echo "FUNCTIONAL_FIRST_GUIDE_SHOP_BEFORE_MAYA_PASS=1"
fi

# Isolated late scenario: Maya is working, but the shop and Noah are untouched.
# Make the real UI select MAX, then make sure the offered opening never buys a
# bundle, and that following the manager shortcut doesn't make another purchase.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -a "$PKG.DEBUG_SMOKE_SEED" \
  -n "$PKG/.SmokeSeedReceiver" --ez firstExpansion true > "$EVIDENCE/first-expansion-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/first-expansion-start.txt" || fail "first-expansion-start"
sleep 3
dismiss_offline_dialog_if_present "first-expansion-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
for attempt in {1..8}; do
  dump_ui "first-expansion-max-$attempt"
  if max_coords=$(purchase_mode_radio "$EVIDENCE/first-expansion-max-$attempt.xml" coords); then break; fi
  (( attempt < 8 )) || fail "first-expansion-max-not-visible"
  adb shell input swipe 560 1550 560 1110 430
done
read -r max_x max_y <<<"$max_coords"
adb shell input tap "$max_x" "$max_y"
dump_ui "first-expansion-max-selected"
purchase_mode_radio "$EVIDENCE/first-expansion-max-selected.xml" checked || fail "first-expansion-max-not-selected"
# Require one owned purchase button well inside the playable viewport, then
# tap those same coordinates once. A clipped text node is not a usable CTA.
for attempt in {1..8}; do
  dump_ui "first-expansion-offer-$attempt"
  snapshot="$EVIDENCE/first-expansion-offer-$attempt.xml"
  if offer_coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "Ouvrir l’épicerie ·" --visible-button-prefix 2>/dev/null); then
    read -r offer_x offer_y <<<"$offer_coords"
    if (( offer_y >= 300 && offer_y <= 1680 )) &&
       grep -Fq 'Construction + recrutement :' "$snapshot" &&
       grep -Fq 'Pour que ce quartier rapporte hors ligne' "$snapshot"; then break; fi
    if (( offer_y < 300 && attempt < 8 )); then
      adb shell input swipe 560 1000 560 1250 430
      continue
    fi
  fi
  (( attempt < 8 )) || fail "first-expansion-offer-not-safely-visible"
  adb shell input swipe 560 1500 560 1220 430
done
echo "FUNCTIONAL_FIRST_EXPANSION_AUTOMATION_QUOTE_PASS=1"
echo "CLICK_RESOLVED_NODE=Ouvrir l’épicerie · at=$offer_x,$offer_y"
adb shell input tap "$offer_x" "$offer_y"
for attempt in {1..6}; do
  dump_ui "first-expansion-handoff-$attempt"
  handoff="$EVIDENCE/first-expansion-handoff-$attempt.xml"
  if grep -Fq 'PROCHAIN RECRUTEMENT : NOAH' "$handoff" &&
     grep -Fq 'content-desc="Budget de recrutement de Noah"' "$handoff" &&
     grep -Fq 'pour recruter Noah' "$handoff" &&
     grep -Fq 'Après embauche :' "$handoff" &&
     grep -Fq 'Voir Noah · recrutement à' "$handoff"; then break; fi
  (( attempt < 6 )) || fail "first-expansion-manager-handoff-not-revealed-on-opening"
  # Noah's card is above the advisor. After opening, the new card can be
  # just above the fold if we first had to scroll to the purchase button.
  adb shell input swipe 560 1020 560 1260 430
  sleep 1
done
# Use coordinates from the same hierarchy that proved the target is safely
# above the dock. A clipped label can exist in XML even when its button
# midpoint is outside the scroll viewport; never retry the toggle blindly.
tap_noah_savings_control() {
  local label="$1" key="$2" match_mode="${3:---owned-label}" attempt snapshot coords x y
  for attempt in {1..7}; do
    dump_ui "$key-$attempt"
    snapshot="$EVIDENCE/$key-$attempt.xml"
    if coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "$label" "$match_mode" 2>/dev/null); then
      read -r x y <<<"$coords"
      if (( y >= 300 && y <= 1680 )); then
        echo "CLICK_RESOLVED_NODE=$label at=$x,$y"
        adb shell input tap "$x" "$y"
        return
      fi
      if (( y < 300 )); then
        adb shell input swipe 560 1000 560 1290 430
        continue
      fi
    fi
    if [[ "$match_mode" == --visible-button-prefix ]] &&
       ! grep -Fq "Budget de recrutement de Noah" "$snapshot"; then
      adb shell input swipe 560 1540 560 630 440
    else
      adb shell input swipe 560 1500 560 1150 430
    fi
  done
  fail "$key-not-safely-visible"
}

tap_noah_savings_control "Économiser pour Noah" "noah-save-click"
assert_auto_invest_setting false
for attempt in {1..5}; do
  dump_ui "noah-saving-estimate-$attempt"
  snapshot="$EVIDENCE/noah-saving-estimate-$attempt.xml"
  if grep -Fq 'sans nouvel achat' "$snapshot" &&
     grep -Fq 'Les revenus continuent.' "$snapshot"; then break; fi
  (( attempt < 5 )) || fail "noah-saving-estimate-not-visible"
  adb shell input swipe 560 1500 560 1280 430
done
# Read the optional priced investment before resuming; the later exact
# save assertion still proves viewing this quote did not spend anything.
for attempt in {1..5}; do
  dump_ui "noah-optional-quote-$attempt"
  snapshot="$EVIDENCE/noah-optional-quote-$attempt.xml"
  if { grep -Fq 'Facultatif : environ' "$snapshot" && grep -Fq 'Améliorer ' "$snapshot"; } ||
     { { grep -Fq 'pour un palier plus rentable' "$snapshot" || grep -Fq 'Facultatif : encore' "$snapshot"; } && grep -Fq 'Aucun achat automatique.' "$snapshot"; }; then
    if grep -Fq 'au niveau ' "$snapshot"; then
      if [[ "$MODE" != noah-choice ]] ||
         { grep -Fq 'Gains pour l’empire :' "$snapshot" &&
           grep -Fq 'Après cet achat :' "$snapshot"; } ||
         { grep -Fq 'En attendant puis en achetant ce palier :' "$snapshot" &&
           grep -Fq 'Aucun achat automatique.' "$snapshot"; }; then
        break
      fi
    fi
  fi
  (( attempt < 5 )) || fail "noah-optional-investment-not-visible"
  adb shell input swipe 560 1500 560 1270 430
done
echo "FUNCTIONAL_NOAH_OPTIONAL_INVESTMENT_QUOTE_PASS=1"
if [[ "$MODE" == noah-choice ]]; then echo "FUNCTIONAL_NOAH_OUTLOOK_DETAILS_PASS=1"; fi
# Move back to the savings control before exercising resume.
adb shell input swipe 560 1090 560 1310 420
tap_noah_savings_control "Relancer les achats automatiques" "noah-resume-click"
assert_auto_invest_setting true
echo "FUNCTIONAL_FIRST_EXPANSION_SAVING_PASS=1"
echo "FUNCTIONAL_NOAH_NAMED_PROGRESS_PASS=1"
for attempt in {1..5}; do
  dump_ui "noah-route-after-saving-$attempt"
  if grep -Fq 'Voir Noah · recrutement à' "$EVIDENCE/noah-route-after-saving-$attempt.xml"; then break; fi
  (( attempt < 5 )) || fail "noah-route-after-saving-not-visible"
  adb shell input swipe 560 990 560 1230 400
done
click_resolved_node "Voir Noah · recrutement à" "first-expansion-view-noah"
for attempt in {1..4}; do
  dump_ui "first-expansion-noah-card-$attempt"
  roster="$EVIDENCE/first-expansion-noah-card-$attempt.xml"
  if grep -Fq 'text="Noah"' "$roster" &&
     grep -Fq 'Retour au quartier' "$roster" &&
     grep -Fq 'Après embauche :' "$roster"; then break; fi
  (( attempt < 4 )) || fail "first-expansion-noah-card-not-focused"
  sleep 1
done
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p = json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][:2] == [9, 1]
assert p["hiredManagerIds"] == [0] and p["meta"]["totalPurchases"] == 10
assert math.isclose(p["lifetimeCash"] - p["cash"], 120.0, rel_tol=0.0, abs_tol=.001)
' || fail "first-expansion-single-debit-or-noah-preview-mismatch"
# Android Back from the focused manager returns to the same city goal.
adb shell input keyevent KEYCODE_BACK
for attempt in {1..4}; do
  dump_ui "noah-system-back-$attempt"
  returned="$EVIDENCE/noah-system-back-$attempt.xml"
  # The city restores its scroll position, so its recruiting title can be
  # above the viewport. The priced City-only action proves the same goal.
  if ! grep -Fq 'Retour au quartier' "$returned" &&
     python3 "$SCRIPT_DIR/ui_click_target.py" "$returned" "Voir Noah · recrutement à" --visible-button-prefix >/dev/null 2>&1; then
    break
  fi
  (( attempt < 4 )) || fail "noah-android-back-did-not-return-to-city"
  sleep 1
done
echo "FUNCTIONAL_NOAH_SYSTEM_BACK_PASS=1"
echo "FUNCTIONAL_FIRST_EXPANSION_MAX_AND_NOAH_PASS=1"

# Separate priced purchase from the no-debit consultation above.
assert_ui_not_contains "Recruter Noah ·" "noah-city-cannot-hire-under-budget"
# Verify an intermediate offer through the actual city button and checkpoint.
# A novel shortcut is not valid if tapping it buys a different pack.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez noahIntermediatePack true > "$EVIDENCE/noah-pack-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/noah-pack-start.txt" || fail "noah-pack-start"
assert_auto_invest_setting false
pack_label="Améliorer Épicerie de quartier au niveau"
pack_target=""
previous_point=""
for attempt in {1..10}; do
  dump_ui_with_launcher_recovery "noah-pack-panel-$attempt"
  snapshot="$EVIDENCE/noah-pack-panel-$attempt.xml"
  if point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "$pack_label" --visible-button-prefix 2>/dev/null); then
    read -r x y <<<"$point"
    if (( y >= 300 && y <= 1680 )); then
      # Re-read without scrolling so an in-flight swipe cannot redirect this tap.
      if [[ "$point" != "$previous_point" ]]; then
        previous_point="$point"
        sleep 0.3
        continue
      fi
      pack_target=$(python3 - "$snapshot" "$pack_label" <<'PY_PACK'
import re, sys, xml.etree.ElementTree as ET
for node in ET.parse(sys.argv[1]).iter("node"):
    label = node.get("text", "")
    if label.startswith(sys.argv[2]):
        match = re.search(r"au niveau (\d+) · ", label)
        if match and 12 <= int(match[1]) < 25:
            print(match[1])
            break
else:
    raise SystemExit(2)
PY_PACK
      ) || fail "noah-pack-not-intermediate"
      assert_auto_invest_setting false
      adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][:3] == [23, 10, 0]
assert p["hiredManagerIds"] == [0] and p["meta"]["totalPurchases"] == 33
assert math.isclose(p["lifetimeCash"] - p["cash"], 0.0, rel_tol=0, abs_tol=.01)
' || fail "noah-pack-already-spent-before-input"
      echo "NOAH_PACK_TAP target=$pack_target at=$x,$y snapshot=noah-pack-panel-$attempt.xml"
      adb shell input tap "$x" "$y"
      break
    elif (( y < 300 )); then
      previous_point=""
      lane=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" --scroll-lane 960 1230) || fail "noah-pack-no-safe-scroll-start"
      adb shell input swipe "$lane" 960 "$lane" 1230 420
      continue
    fi
  fi
  previous_point=""
  # The city map can occupy more than one viewport. Move to the goal
  # briskly, then take smaller steps once its recruitment region appears.
  if grep -Fq "Budget de recrutement de Noah" "$snapshot"; then
    lane=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" --scroll-lane 1530 1060) || fail "noah-pack-no-safe-scroll-start"
    adb shell input swipe "$lane" 1530 "$lane" 1060 420
  else
    lane=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" --scroll-lane 1540 630) || fail "noah-pack-no-safe-scroll-start"
    adb shell input swipe "$lane" 1540 "$lane" 630 440
  fi
done
[[ -n "$pack_target" ]] || fail "noah-pack-button-not-stable"
assert_auto_invest_setting false
adb shell input keyevent KEYCODE_HOME
for attempt in {1..5}; do
  if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
target=int(sys.argv[1])
cost=math.fsum(120.0 * 1.15**n for n in range(10, target))
levels=p["businessLevels"][:3]
managers=p["hiredManagerIds"]
purchases=p["meta"]["totalPurchases"]
debit=p["lifetimeCash"]-p["cash"]
print(f"NOAH_CHECKPOINT target={target} levels={levels} managers={managers} purchases={purchases} debit={debit:.2f} expected={cost:.2f}")
assert levels == [23,target,0] and managers == [0]
assert purchases == 23+target
assert math.isclose(debit, cost, rel_tol=0, abs_tol=.01)
' "$pack_target" >>"$EVIDENCE/noah-pack-checkpoint.txt" 2>&1; then break; fi
  if (( attempt == 5 )); then
    if app_pid=$(adb shell pidof -s "$PKG" | tr -d '\r') && [[ "$app_pid" =~ ^[0-9]+$ ]]; then
      adb logcat -d --pid="$app_pid" -s ZeroEmpireBuy:D '*:S' |
        tail -n 12 > "$EVIDENCE/noah-pack-input-trace.txt" || true
      cat "$EVIDENCE/noah-pack-input-trace.txt"
    fi
    tail -n 8 "$EVIDENCE/noah-pack-checkpoint.txt"
    fail "noah-pack-exact-debit-not-saved"
  fi
  sleep 1
done
echo "FUNCTIONAL_NOAH_INTERMEDIATE_EXACT_DEBIT_PASS=1"

# The focused profile must offer the same savings choice without hiring
# Noah, and reveal a real estimate while the running income continues.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez noahProfileSaving true > "$EVIDENCE/noah-profile-saving-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/noah-profile-saving-start.txt" || fail "noah-profile-saving-start"
assert_auto_invest_setting true
# Reuse the same save: inspect the built shop, pause from its map preview,
# then resume explicitly there before checking the separate profile route.
tap_noah_savings_control "Inspecter le commerce : Épicerie de quartier" "noah-map-open"
assert_ui_contains "Retour à la ville" "noah-map-dialog-open"
tap_noah_savings_control "Économiser pour Noah" "noah-map-pause"
assert_auto_invest_setting false
tap_noah_savings_control "Reprendre les achats automatiques" "noah-map-resume"
assert_auto_invest_setting true
assert_ui_contains "Retour à la ville" "noah-map-resume-keeps-dialog"
click_resolved_node "Retour à la ville" "noah-map-close"
echo "FUNCTIONAL_CITY_MAP_REINVESTMENT_ROUNDTRIP_PASS=1"

tap_noah_savings_control "Voir Noah · recrutement à" "noah-profile-open" --visible-button-prefix
assert_ui_contains "Retour au quartier" "noah-profile-opened"
assert_ui_snapshot "noah-profile-savings-choice" \
  "Retour au quartier" "noah-profile-focused" \
  "Mets-les en pause sans couper les revenus." "noah-profile-real-competition"
assert_ui_not_contains "Embauche possible dans environ" "noah-profile-no-eta-while-competing"
tap_noah_savings_control "Économiser pour Noah" "noah-profile-pause"
assert_auto_invest_setting false
assert_ui_snapshot "noah-profile-after-pause" \
  "Retour au quartier" "noah-profile-still-focused" \
  "Embauche possible dans environ" "noah-profile-eta-after-pause"
# The roster's global switch has a different label. This exercises the
# explicit inverse action on Noah's card and then restores savings mode.
tap_noah_savings_control "Reprendre les achats automatiques" "noah-profile-resume"
assert_auto_invest_setting true
tap_noah_savings_control "Économiser pour Noah" "noah-profile-pause-again"
assert_auto_invest_setting false
echo "FUNCTIONAL_FOCUSED_MANAGER_REINVESTMENT_ROUNDTRIP_PASS=1"
adb shell input keyevent KEYCODE_HOME
for attempt in {1..5}; do
  if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["cash"] > 600 and p["cash"] < 35_000
assert p["hiredManagerIds"] == [0] and p["businessLevels"][1:3] == [1, 0]
assert p["meta"]["totalPurchases"] == p["businessLevels"][0] + 1
# If Maya upgraded her stand on a slow device before we paused her,
# that is the only allowed debit; the profile itself never spends.
spent=math.fsum(10.0 * 1.15**n for n in range(45, p["businessLevels"][0]))
assert math.isclose(p["lifetimeCash"] - p["cash"], spent, rel_tol=0, abs_tol=.01)
' 2>/dev/null; then break; fi
  (( attempt < 5 )) || fail "noah-profile-pause-not-free-or-income-stopped"
  sleep 1
done
echo "FUNCTIONAL_FOCUSED_MANAGER_SAVING_ETA_PASS=1"

if [[ "$MODE" == noah-choice ]]; then
  check_no_fatal
  echo "FUNCTIONAL_NOAH_CHOICE_REPLAY_PASS=1"
  exit 0
fi
fi
# The funded route has its own save, so replay can start here on a fresh emulator.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez noahCityHire true > "$EVIDENCE/noah-city-hire-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/noah-city-hire-start.txt" || fail "noah-city-hire-start"
dismiss_offline_dialog_if_present "noah-city-hire-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
for attempt in {1..6}; do
  dump_ui "noah-city-hire-$attempt"
  hire_snapshot="$EVIDENCE/noah-city-hire-$attempt.xml"
  if grep -Fq 'Voir Noah · recrutement à' "$hire_snapshot" &&
     hire_point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$hire_snapshot" "Recruter Noah ·" --visible-button-prefix 2>/dev/null); then
    break
  fi
  (( attempt < 6 )) || fail "noah-city-hire-target-not-visible"
  adb shell input swipe 560 1560 560 1120 420
done
read -r hire_x hire_y <<<"$hire_point"
adb shell input tap "$hire_x" "$hire_y"
assert_ui_not_contains "Recruter Noah ·" "noah-city-hire-completed"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert set(p["hiredManagerIds"]) == {0, 1}
assert p["businessLevels"][:3] == [9, 1, 0]
assert math.isclose(p["lifetimeCash"] - p["cash"], 35000.0, rel_tol=0, abs_tol=.01)
' || fail "noah-city-hire-wrong-debit-or-progress"
echo "FUNCTIONAL_NOAH_CITY_HIRE_EXACT_DEBIT_PASS=1"

# This preview is the next step after hiring; it may never spend capital
# or open the workshop. The existing debit verification remains unchanged.
for attempt in {1..5}; do
  dump_ui "noah-next-district-$attempt"
  snapshot="$EVIDENCE/noah-next-district-$attempt.xml"
  if grep -Fq 'NOAH GÈRE L’ÉPICERIE' "$snapshot" &&
     grep -Fq 'hors ligne (base)' "$snapshot" &&
     grep -Fq 'Prix de construction : 1,50K' "$snapshot" &&
     grep -Fq 'Capital encore nécessaire :' "$snapshot" &&
     preview_point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "Voir le prochain quartier : Atelier" --visible-button-prefix 2>/dev/null); then
    break
  fi
  (( attempt < 5 )) || fail "noah-next-district-preview-not-visible"
  adb shell input swipe 560 1540 560 1130 400
done
read -r preview_x preview_y <<<"$preview_point"
adb shell input tap "$preview_x" "$preview_y"
assert_ui_snapshot "noah-workshop-preview" \
  "Atelier" "noah-workshop-title" \
  "Prix de construction :" "noah-workshop-price" \
  "Aperçu du bâtiment" "noah-workshop-building" \
  "En jeu (base)" "noah-workshop-base-output" \
  "Ouverture seule amortie" "noah-workshop-payback"
if python3 "$SCRIPT_DIR/ui_click_target.py" "$EVIDENCE/noah-workshop-preview.xml" "Construire le niveau 1 ·" --visible-button-prefix >/dev/null 2>&1; then
  fail "under-budget-workshop-build-enabled"
fi
# Forecast text is in the scrollable body, not the pinned build controls.
assert_workshop_funding_stage() {
  local stage="$1" needle="$2" attempt
  for attempt in {1..4}; do
    dump_ui "$stage-$attempt"
    if grep -Fq "$needle" "$EVIDENCE/$stage-$attempt.xml"; then return; fi
    adb shell input swipe 540 1370 540 940 390
  done
  fail "$stage-not-visible"
}
assert_workshop_funding_stage "noah-workshop-underfunded-stage" "pour construire. Le recrutement de Ava coûte"
click_resolved_node "Retour à la ville" "noah-workshop-back"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][2] == 0 and p["meta"]["totalPurchases"] == 10
assert math.isclose(p["lifetimeCash"] - p["cash"], 35000.0, rel_tol=0, abs_tol=.01)
' || fail "noah-workshop-consultation-charged"
echo "FUNCTIONAL_NOAH_NEXT_DISTRICT_PREVIEW_PASS=1"
echo "FUNCTIONAL_NOAH_WORKSHOP_FUNDING_READOUT_PASS=1"

# With the required budget, the new button can buy one level only and
# leaves the manager roster untouched. Use a disposable seeded emulator.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez fundedWorkshopPreview true > "$EVIDENCE/workshop-build-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/workshop-build-start.txt" || fail "workshop-build-start"
dismiss_offline_dialog_if_present "workshop-build-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
# Establish that this fixture is isolated before observing the map action.
assert_auto_invest_setting false
# Inspect the map tile even though its whole construction cost is available.
# Opening a plot's details must never invoke the bulk or one-level buy path.
for attempt in {1..5}; do
  dump_ui "workshop-build-route-$attempt"
  if point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$EVIDENCE/workshop-build-route-$attempt.xml" "Inspecter le terrain : Atelier" --owned-label 2>/dev/null); then
    break
  fi
  (( attempt < 5 )) || fail "workshop-map-plot-not-visible"
  adb shell input swipe 560 1510 560 1180 400
done
read -r x y <<<"$point"
adb shell input tap "$x" "$y"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p=json.loads(json.load(sys.stdin)["progress"])
levels, purchases = p["businessLevels"][:3], p["meta"]["totalPurchases"]
print(f"WORKSHOP_MAP_INSPECTION_STATE=levels:{levels};purchases:{purchases}")
assert levels == [9, 1, 0] and purchases == 10
' || fail "workshop-map-inspection-spent"
echo "FUNCTIONAL_CITY_MAP_EMPTY_LOT_INSPECTS_PASS=1"
assert_workshop_funding_stage "workshop-construction-only-funded-stage" "Si tu construis maintenant :"
echo "FUNCTIONAL_WORKSHOP_SPLIT_FUNDING_READOUT_PASS=1"
dump_ui "workshop-build-exact-quote"
build_label=$(python3 - "$EVIDENCE/workshop-build-exact-quote.xml" <<'PY_QUOTE'
import re, sys, xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).iter('node'):
    label = n.get("text", "").strip()
    if label.startswith("Construire le niveau 1 ·"):
        assert re.search(r"1[.,]5(?:0+)?\s*[kK]|1[ \u00a0\u202f]?500", label), label
        print(label)
        break
else:
    raise SystemExit("Missing priced workshop action")
PY_QUOTE
) || fail "workshop-build-price-wrong"
click_resolved_node "$build_label" "workshop-build-buy" --visible-button-prefix
assert_ui_snapshot "workshop-build-complete" \
  "Ouvert ·" "workshop-level-one-feedback" \
  "Construction payée : 1,50K" "workshop-shows-exact-price-paid" \
  "Retour à la ville" "workshop-build-close-stays-visible"
timeout -k 3s 15s adb exec-out screencap -p > "$EVIDENCE/workshop-built-portrait.png" ||
  fail "workshop-built-portrait-capture"
test -s "$EVIDENCE/workshop-built-portrait.png" || fail "workshop-built-portrait-empty"
! grep -Fq 'Construire le niveau 1 ·' "$EVIDENCE/workshop-build-complete.xml" ||
  fail "workshop-build-action-repeated"
for attempt in {1..5}; do
  if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][:3] == [9, 1, 1]
assert p["meta"]["totalPurchases"] == 11 and set(p["hiredManagerIds"]) == {0, 1}
assert math.isclose(p["lifetimeCash"] - p["cash"], 35000.0, rel_tol=0, abs_tol=.01)
' 2>/dev/null; then break; fi
  (( attempt < 5 )) || fail "workshop-build-not-exactly-one-debit"
  sleep 1
done
echo "FUNCTIONAL_WORKSHOP_PREVIEW_BUILD_ONCE_PASS=1"

click_resolved_node "Voir Ava · recrutement à" "workshop-view-ava"
for attempt in {1..5}; do
  dump_ui "workshop-ava-$attempt"
  snapshot="$EVIDENCE/workshop-ava-$attempt.xml"
  if grep -Fq 'text="Ava"' "$snapshot" &&
     grep -Fq 'Retour au quartier' "$snapshot" &&
     grep -Fq 'Après embauche :' "$snapshot"; then break; fi
  (( attempt < 5 )) || fail "workshop-manager-preview-wrong-target"
  sleep 1
done
adb shell input keyevent KEYCODE_BACK
for attempt in {1..5}; do
  dump_ui "workshop-manager-back-$attempt"
  snapshot="$EVIDENCE/workshop-manager-back-$attempt.xml"
  if grep -Fq 'Ouvert ·' "$snapshot" &&
     grep -Fq 'Voir Ava · recrutement à' "$snapshot" &&
     grep -Fq 'Retour à la ville' "$snapshot"; then break; fi
  (( attempt < 5 )) || fail "workshop-manager-back-did-not-restore-preview"
  sleep 1
done
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][2] == 1 and set(p["hiredManagerIds"]) == {0, 1}
assert math.isclose(p["lifetimeCash"] - p["cash"], 35000.0, rel_tol=0, abs_tol=.01)
' || fail "workshop-manager-preview-charged"
echo "FUNCTIONAL_WORKSHOP_MANAGER_RETURN_PASS=1"

# Reopen the completed building directly from its artwork, not its upgrade price.
click_resolved_node "Retour à la ville" "workshop-manager-preview-close"
assert_ui_snapshot "workshop-return-hiring-goal" \
  "GÉRANTE DE L’ATELIER : Ava" "workshop-return-reveals-exact-goal" \
  "Après embauche :" "workshop-return-keeps-offline-forecast"
echo "FUNCTIONAL_WORKSHOP_RETURN_REVEALS_AVA_PASS=1"
for attempt in {1..4}; do
  dump_ui "workshop-ava-savings-$attempt"
  snapshot="$EVIDENCE/workshop-ava-savings-$attempt.xml"
  if grep -Fq "sans nouvel achat" "$snapshot" &&
     grep -Fq "Reprendre les achats automatiques" "$snapshot"; then break; fi
  (( attempt < 4 )) || fail "workshop-ava-saving-eta-not-visible"
  adb shell input swipe 560 1540 560 1320 420
done
echo "FUNCTIONAL_WORKSHOP_AVA_BASE_SAVING_ETA_PASS=1"

for attempt in {1..7}; do
  dump_ui "workshop-built-map-$attempt"
  if point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$EVIDENCE/workshop-built-map-$attempt.xml" "Inspecter le commerce : Atelier" --owned-label 2>/dev/null); then
    read -r x y <<<"$point"
    # The artwork can exist in XML above the playable area, under the status
    # bar. Wait for the same owned map target in the content viewport.
    if (( y >= 300 && y <= 1680 )); then break; fi
    if (( y > 1680 && attempt < 7 )); then
      adb shell input swipe 560 1500 560 1240 420
      continue
    fi
  fi
  (( attempt < 7 )) || fail "workshop-map-built-details-missing"
  adb shell input swipe 560 1000 560 1400 400
done
read -r x y <<<"$point"
adb shell input tap "$x" "$y"
assert_ui_snapshot "workshop-built-details" \
  "Niveau actuel : 1" "workshop-map-reopened-level" \
  "Voir Ava · recrutement à" "workshop-map-reopened-manager"
! grep -Fq 'Construction payée :' "$EVIDENCE/workshop-built-details.xml" ||
  fail "workshop-old-construction-receipt-replayed"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][2] == 1 and p["meta"]["totalPurchases"] == 11
assert math.isclose(p["lifetimeCash"] - p["cash"], 35000.0, rel_tol=0, abs_tol=.01)
' || fail "workshop-map-built-inspection-charged"
echo "FUNCTIONAL_CITY_MAP_BUILT_LOT_INSPECTS_PASS=1"

# The workshop is still level one. Expand its real, read-only level-ten
# forecast; its displayed price and art must not buy another level.
click_resolved_node "Voir le palier niveau 10" "workshop-milestone-expand" --owned-label
for attempt in {1..5}; do
  dump_ui "workshop-milestone-outlook-$attempt"
  snapshot="$EVIDENCE/workshop-milestone-outlook-$attempt.xml"
  if grep -Fq 'Coût total pour atteindre ce palier :' "$snapshot" &&
     grep -Fq 'Bonus de palier ×2' "$snapshot" &&
     grep -Fq 'Aperçu du bâtiment. NIV 1 → 10' "$snapshot"; then break; fi
  (( attempt < 5 )) || fail "workshop-milestone-outlook-missing"
  adb shell input swipe 560 1540 560 1230 400
done
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][2] == 1 and p["meta"]["totalPurchases"] == 11
assert math.isclose(p["lifetimeCash"] - p["cash"], 35000.0, rel_tol=0, abs_tol=.01)
' || fail "workshop-milestone-outlook-spent"
echo "FUNCTIONAL_WORKSHOP_MILESTONE_OUTLOOK_PASS=1"
click_node "Retour à la ville" "workshop-milestone-close"
for attempt in {1..5}; do
  dump_ui "workshop-city-ava-goal-$attempt"
  snapshot="$EVIDENCE/workshop-city-ava-goal-$attempt.xml"
  if grep -Fq 'GÉRANTE DE L’ATELIER : Ava' "$snapshot" &&
     grep -Fq 'Après embauche :' "$snapshot" &&
     ava_point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "Voir Ava · recrutement à" --visible-button-prefix 2>/dev/null); then
    break
  fi
  (( attempt < 5 )) || fail "workshop-city-ava-goal-missing"
  adb shell input swipe 560 1540 560 1170 420
done
read -r ava_x ava_y <<<"$ava_point"
adb shell input tap "$ava_x" "$ava_y"
assert_ui_snapshot "workshop-city-ava-profile" \
  "Ava" "workshop-city-ava-name" \
  "Après embauche :" "workshop-city-ava-forecast"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][2] == 1 and p["meta"]["totalPurchases"] == 11
assert set(p["hiredManagerIds"]) == {0, 1}
assert math.isclose(p["lifetimeCash"] - p["cash"], 35000.0, rel_tol=0, abs_tol=.01)
' || fail "workshop-city-ava-preview-charged"
echo "FUNCTIONAL_WORKSHOP_CITY_AVA_HANDOFF_PASS=1"



# Fully funded is a separate fixture: the existing profile visit above
# remains a no-debit check and the under-budget workshop remains intact.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez fundedAvaCityHire true > "$EVIDENCE/ava-funded-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/ava-funded-start.txt" || fail "ava-funded-start"
dismiss_offline_dialog_if_present "ava-funded-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
click_node "OBJECTIFS" "ava-funding-open-goals"
click_node "Ouvrir le conseiller d’investissement" "ava-funding-investment-mission-route"
assert_ui_snapshot "ava-funding-investment-mission-target" \
  "Quantité à améliorer" "mission-quantity-selector" \
  "PROCHAIN INVESTISSEMENT" "mission-investment-advisor" \
  "Progression de la mission : 11 / 25" "mission-investment-current-levels" \
  "Après cet achat : 12 / 25" "mission-investment-projected-levels"
if grep -Fq 'GÉRANTE DE L’ATELIER : Ava' "$EVIDENCE/ava-funding-investment-mission-target.xml"; then
  fail "mission-landed-on-ava-instead-of-the-advisor"
fi
echo "FUNCTIONAL_MISSION_INVESTMENT_EXACT_ROUTE_PASS=1"
click_resolved_node "Retour aux objectifs" "ava-funding-return-goals" --owned-label
assert_ui_snapshot "investment-mission-return-retains-task" \
  "MISSION REPRISE" "investment-mission-resumed-exact-focus" \
  "Ouvrir le conseiller d’investissement" "investment-mission-return-action"
click_node "Ouvrir le conseiller d’investissement" "ava-funding-mission-repeat"
assert_ui_contains "Retour aux objectifs" "investment-mission-second-visit"
adb shell input keyevent KEYCODE_BACK
assert_ui_contains "Ouvrir le conseiller d’investissement" "investment-mission-system-back"
echo "FUNCTIONAL_INVESTMENT_MISSION_ROUNDTRIP_PASS=1"
# Normal navigation is independent from the mission route: begin at the city.
click_node "EMPIRE" "ava-funded-return-empire"

for attempt in {1..8}; do
  dump_ui "ava-funded-offer-$attempt"
  snapshot="$EVIDENCE/ava-funded-offer-$attempt.xml"
  if point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "Recruter Ava ·" --visible-button-prefix 2>/dev/null); then
    read -r ava_hire_x ava_hire_y <<<"$point"
    if (( ava_hire_y >= 300 && ava_hire_y <= 1680 )); then break; fi
    if (( ava_hire_y < 300 && attempt < 8 )); then
      adb shell input swipe 560 1000 560 1260 430
      continue
    fi
  fi
  (( attempt < 8 )) || fail "ava-priced-hire-not-safely-visible"
  adb shell input swipe 560 1500 560 1230 430
done
adb shell input tap "$ava_hire_x" "$ava_hire_y"
for attempt in {1..6}; do
  if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][:3] == [9, 1, 1]
assert p["meta"]["totalPurchases"] == 11 and set(p["hiredManagerIds"]) == {0, 1, 2}
assert math.isclose(p["lifetimeCash"] - p["cash"], 500000.0, rel_tol=0, abs_tol=.01)
' 2>/dev/null; then break; fi
  (( attempt < 6 )) || fail "ava-city-hire-exact-debit-not-persisted"
  sleep 1
done
echo "FUNCTIONAL_AVA_CITY_HIRE_EXACT_DEBIT_PASS=1"
for attempt in {1..5}; do
  dump_ui "ava-next-lot-$attempt"
  snapshot="$EVIDENCE/ava-next-lot-$attempt.xml"
  if grep -Fq 'Avec Ava, l’atelier rapporte' "$snapshot" &&
     grep -Fq 'Usine' "$snapshot" &&
     point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "Voir le prochain quartier" --visible-button-prefix 2>/dev/null); then
    read -r lot_x lot_y <<<"$point"
    if (( lot_y >= 300 && lot_y <= 1740 )); then break; fi
    if (( lot_y < 300 && attempt < 5 )); then
      adb shell input swipe 560 1010 560 1240 420
      continue
    fi
  fi
  (( attempt < 5 )) || fail "ava-next-district-not-visible"
  adb shell input swipe 560 1520 560 1260 420
done
adb shell input tap "$lot_x" "$lot_y"
assert_ui_snapshot "ava-next-lot-inspected" \
  "Usine" "ava-next-exact-district" \
  "Consulter cet aperçu ne coûte rien" "ava-next-read-only"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][:4] == [9, 1, 1, 0]
assert p["meta"]["totalPurchases"] == 11 and set(p["hiredManagerIds"]) == {0, 1, 2}
assert math.isclose(p["lifetimeCash"] - p["cash"], 500000.0, rel_tol=0, abs_tol=.01)
' || fail "ava-next-district-preview-spent"
echo "FUNCTIONAL_AVA_FACTORY_PREVIEW_PASS=1"
click_resolved_node "Retour à la ville" "ava-factory-close" --owned-label
for attempt in {1..5}; do
  dump_ui "ava-factory-budget-$attempt"
  snapshot="$EVIDENCE/ava-factory-budget-$attempt.xml"
  if grep -Fq 'aux revenus de base, jeu ouvert' "$snapshot" &&
     grep -Fq 'Reprendre les achats automatiques' "$snapshot"; then break; fi
  (( attempt < 5 )) || fail "ava-factory-base-savings-not-visible"
  adb shell input swipe 560 1500 560 1220 430
done
echo "FUNCTIONAL_FACTORY_BUDGET_AND_ETA_PASS=1"



check_no_fatal
if grep -E "ANR in $PKG|am_anr.*$PKG" "$EVIDENCE/logcat.txt"; then
  fail "districts-base-anr-detected"
fi
if [[ "$MODE" == districts-tail ]]; then
  echo "FUNCTIONAL_DISTRICTS_TAIL_REPLAY_PASS=1"
  exit 0
fi
echo "FUNCTIONAL_DISTRICTS_BASE_PASS=1"
if [[ "$MODE" == districts-base ]]; then exit 0; fi
fi

tap_industrial_goal() {
  local label="$1" key="$2" attempt snapshot coords x y start_y end_y duration
  for attempt in {1..10}; do
    dump_ui "$key-$attempt"
    snapshot="$EVIDENCE/$key-$attempt.xml"
    if coords=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "$label" --visible-button-prefix 2>/dev/null); then
      read -r x y <<<"$coords"
      if (( y >= 300 && y <= 1830 )); then
        adb shell input tap "$x" "$y"
        return
      fi

    fi
    if [[ -n ${coords:-} ]] && (( y < 300 )); then
      start_y=1010 end_y=1260 duration=420
    elif grep -Fq 'Prochain quartier :' "$snapshot" || grep -Fq 'Budget de recrutement' "$snapshot"; then
      start_y=1540 end_y=1180 duration=450
    else
      start_y=1540 end_y=980 duration=440
    fi
    # The former fixed start (64,1540) overlapped a paid Stand button
    # in the Factory fixture. Do not start a navigation gesture on a button.
    x=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" --scroll-lane "$start_y" "$end_y") ||
      fail "$key-no-safe-scroll-start"
    echo "SCROLL_RESOLVED=$key at=$x,$start_y to=$end_y"
    adb shell input swipe "$x" "$start_y" "$x" "$end_y" "$duration"
  done
  fail "$key-not-visible"
}
# Same Mars goal, same old shop reserve, different real automatic spending.
# Check the construction guidance before later district routes can fail.
if [[ "$MODE" == districts-expansion || "$MODE" == districts || "$MODE" == late-frontier ]]; then
  for competing in false true; do
    adb shell am force-stop "$PKG"
    adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
      -a "$PKG.DEBUG_SMOKE_SEED" --ez marsConstructionBudget true \
      --ez competingReinvestment "$competing" > "$EVIDENCE/mars-budget-seed-$competing.txt"
    adb shell am force-stop "$PKG"
    adb shell am start -W -n "$ACT" > "$EVIDENCE/mars-budget-start-$competing.txt" || fail "mars-budget-start"
    assert_auto_invest_setting true
    if [[ "$competing" == true ]]; then
      expected="Les achats automatiques peuvent utiliser ce capital"
    else
      expected="Les achats automatiques actuels ne freinent pas"
    fi
    for attempt in {1..7}; do
      dump_ui_with_launcher_recovery "mars-budget-$competing-$attempt"
      snapshot="$EVIDENCE/mars-budget-$competing-$attempt.xml"
      if grep -Fq "$expected" "$snapshot" &&
         grep -Fq "Capital encore nécessaire" "$snapshot" &&
         { [[ "$competing" == true ]] || grep -Fq "aux revenus de base, jeu ouvert" "$snapshot"; }; then
        break
      fi
      (( attempt < 7 )) || fail "mars-budget-note-$competing"
      if grep -Fq "Prochain quartier : Empire martien" "$snapshot"; then
        adb shell input swipe 560 1540 560 1110 420
      else
        adb shell input swipe 560 1540 560 720 440
      fi
    done
    if [[ "$competing" == true ]]; then
      ! grep -Fq "aux revenus de base, jeu ouvert" "$snapshot" || fail "mars-budget-eta-despite-spending"
      tap_industrial_goal "Économiser pour le prochain quartier" "mars-budget-pause"
      assert_auto_invest_setting false
      assert_ui_contains "aux revenus de base, jeu ouvert" "mars-budget-eta-after-pause"
    else
      grep -Fq "aux revenus de base, jeu ouvert" "$snapshot" || fail "mars-budget-eta-missing-without-spending"
      ! grep -Fq "Économiser pour le prochain quartier" "$snapshot" || fail "mars-budget-unnecessary-pause"
      assert_auto_invest_setting true
    fi
    adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][7] == 0 and set(p["hiredManagerIds"]) == {0, 6}
' || fail "mars-budget-guidance-built-or-hired"
  done
  echo "FUNCTIONAL_CITY_CONSTRUCTION_BUDGET_PRESSURE_PASS=1"
fi

if [[ "$MODE" == late-frontier ]]; then
  adb shell am force-stop "$PKG"
  adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
    -a "$PKG.DEBUG_SMOKE_SEED" --ez fundedAtlasCityHire true > "$EVIDENCE/atlas-funded-seed.txt"
  adb shell am force-stop "$PKG"
  adb shell am start -W -n "$ACT" > "$EVIDENCE/atlas-funded-start.txt" || fail "atlas-funded-start"
  dismiss_offline_dialog_if_present "atlas-funded-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
  verify_atlas_checkpoint() {
    local phase="$1" attempt
    for attempt in {1..5}; do
      if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
built=sys.argv[1] != "preview"
hired=sys.argv[1] == "hired"
assert p["businessLevels"][:7] == [9,1,1,1,1,int(built),0]
assert p["meta"]["totalPurchases"] == 13 + int(built)
assert set(p["hiredManagerIds"]) == set(range(5 + int(hired)))
expected = 15_000_000.0 * int(built) + 5_000_000_000.0 * int(hired)
assert math.isclose(p["lifetimeCash"] - p["cash"], expected, rel_tol=0, abs_tol=.01)
' "$phase" 2>/dev/null; then return; fi
      sleep 1
    done
    fail "atlas-checkpoint-mismatch:$phase"
  }
  tap_industrial_goal "Voir le prochain quartier" "atlas-open-megacity-preview"
  assert_ui_snapshot "atlas-megacity-preview" "Mégacité" "atlas-megacity-name" \
    "Consulter cet aperçu ne coûte rien" "atlas-megacity-no-debit"
  verify_atlas_checkpoint preview
  click_resolved_node "Construire le niveau 1 ·" "atlas-megacity-build" --visible-button-prefix
  assert_ui_contains "Construction payée" "atlas-megacity-opening-receipt"
  verify_atlas_checkpoint built
  click_resolved_node "Retour à la ville" "atlas-megacity-back" --owned-label
  assert_ui_snapshot "atlas-city-handoff" "Recrutement : Atlas" "atlas-city-direct-goal" \
    "Budget de recrutement" "atlas-city-budget"
  tap_industrial_goal "Recruter Atlas ·" "atlas-hire-from-city"
  tap_industrial_goal "Voir le prochain quartier" "atlas-open-moon-preview"
  assert_ui_snapshot "atlas-moon-preview" "Colonie lunaire" "atlas-next-district" \
    "Consulter cet aperçu ne coûte rien" "atlas-moon-no-debit"
  verify_atlas_checkpoint hired
  check_no_fatal
  echo "FUNCTIONAL_MEGACITY_ATLAS_MOON_PASS=1"
  exit 0
fi
# The first industrial handoff continues from paid construction to Leo,
# then to a read-only technology preview. Only explicit actions debit.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez fundedLeoCityHire true > "$EVIDENCE/leo-funded-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/leo-funded-start.txt" || fail "leo-funded-start"
dismiss_offline_dialog_if_present "leo-funded-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
tap_industrial_goal "Voir le prochain quartier" "leo-open-factory-preview"
assert_ui_snapshot "leo-factory-preview" \
  "Usine" "leo-factory-name" \
  "Consulter cet aperçu ne coûte rien" "leo-factory-no-spend"
assert_auto_invest_setting false
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][:5] == [9, 1, 1, 0, 0]
assert p["meta"]["totalPurchases"] == 11 and sorted(p["hiredManagerIds"]) == [0, 1, 2]
assert math.isclose(p["lifetimeCash"] - p["cash"], 0.0, rel_tol=0, abs_tol=.01)
' || fail "leo-factory-navigation-spent-before-construction"
click_resolved_node "Construire le niveau 1 ·" "leo-factory-build" --visible-button-prefix
assert_ui_contains "Construction payée" "leo-factory-opening-receipt"
click_resolved_node "Retour à la ville" "leo-factory-back" --owned-label
for attempt in {1..5}; do
  dump_ui "leo-city-handoff-$attempt"
  snapshot="$EVIDENCE/leo-city-handoff-$attempt.xml"
  if grep -Fq 'GÉRANT DE L’USINE : Leo' "$snapshot" &&
     grep -Fq 'Recruter Leo ·' "$snapshot"; then break; fi
  (( attempt < 5 )) || fail "factory-opening-did-not-focus-leo"
  sleep 1
done
# Appearance of Leo's card does not prove the asynchronous write finished.
# Re-read the same purchase; do not tap again or relax the expected debit.
for attempt in {1..5}; do
  if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
levels=p["businessLevels"][:5]
managers=sorted(p["hiredManagerIds"])
purchases=p["meta"]["totalPurchases"]
debit=p["lifetimeCash"]-p["cash"]
print(f"FACTORY_CHECKPOINT levels={levels} managers={managers} purchases={purchases} debit={debit:.2f} expected=25000.00")
assert levels == [9, 1, 1, 1, 0]
assert purchases == 12 and managers == [0, 1, 2]
assert math.isclose(debit, 25000.0, rel_tol=0, abs_tol=.01)
' >>"$EVIDENCE/leo-factory-checkpoint.txt" 2>&1; then break; fi
  if (( attempt == 5 )); then
    tail -n 8 "$EVIDENCE/leo-factory-checkpoint.txt"
    fail "leo-factory-opening-not-exact"
  fi
  sleep 1
done
echo "FUNCTIONAL_FACTORY_OPENING_LEO_HANDOFF_PASS=1"
tap_industrial_goal "Recruter Leo ·" "leo-hire-from-city"
assert_ui_contains "hors ligne avec Leo" "leo-production-confirmed"
tap_industrial_goal "Voir le prochain quartier" "leo-open-tech-preview"
assert_ui_snapshot "leo-tech-preview" \
  "Entreprise tech" "leo-tech-name" \
  "Consulter cet aperçu ne coûte rien" "leo-tech-no-spend"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][:5] == [9, 1, 1, 1, 0]
assert p["meta"]["totalPurchases"] == 12 and set(p["hiredManagerIds"]) == {0, 1, 2, 3}
assert math.isclose(p["lifetimeCash"] - p["cash"], 8025000.0, rel_tol=0, abs_tol=.01)
' || fail "leo-hire-debit-or-tech-preview"
echo "FUNCTIONAL_LEO_HIRE_AND_TECH_PREVIEW_PASS=1"

# Separate fully funded fixture: construction, manager preview, and recruitment
# are distinct transactions, and the Mégacité preview must never build anything.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez fundedNovaCityHire true > "$EVIDENCE/nova-funded-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/nova-funded-start.txt" || fail "nova-funded-start"
dismiss_offline_dialog_if_present "nova-funded-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
tap_industrial_goal "Voir le prochain quartier" "nova-open-tech-preview"
assert_ui_snapshot "nova-tech-preview" \
  "Entreprise tech" "nova-tech-name" \
  "Consulter cet aperçu ne coûte rien" "nova-tech-no-spend"
click_resolved_node "Construire le niveau 1 ·" "nova-tech-build" --visible-button-prefix
assert_ui_contains "Construction payée" "nova-tech-opening-receipt"
click_resolved_node "Retour à la ville" "nova-tech-back" --owned-label
assert_ui_snapshot "nova-city-handoff" \
  "Automatise le quartier technologique avec Nova" "nova-city-direct-goal" \
  "Budget de recrutement de Nova" "nova-city-named-progress"
tap_industrial_goal "Voir Nova ·" "nova-profile-open"
assert_ui_snapshot "nova-profile" \
  "Nova" "nova-profile-name" \
  "Après embauche :" "nova-profile-forecast"
verify_nova_checkpoint() {
  local phase="$1" attempt
  for attempt in {1..5}; do
    if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
hired=sys.argv[1] == "hired"
expected={0, 1, 2, 3, 4} if hired else {0, 1, 2, 3}
debit=180_500_000.0 if hired else 500_000.0
assert p["businessLevels"][:6] == [9, 1, 1, 1, 1, 0], p["businessLevels"][:6]
assert p["meta"]["totalPurchases"] == 13, p["meta"]["totalPurchases"]
assert set(p["hiredManagerIds"]) == expected, p["hiredManagerIds"]
assert math.isclose(p["lifetimeCash"] - p["cash"], debit, rel_tol=0, abs_tol=.01), p["lifetimeCash"] - p["cash"]
' "$phase"; then return; fi
    sleep 1
  done
  fail "nova-checkpoint-mismatch:$phase"
}
verify_nova_checkpoint preview
echo "FUNCTIONAL_TECH_OPENING_NOVA_PREVIEW_NO_DEBIT_PASS=1"
click_resolved_node "Retour au quartier" "nova-profile-return" --owned-label
tap_industrial_goal "Recruter Nova ·" "nova-hire-from-city"
assert_ui_contains "Quartier technologique :" "nova-offline-production"
tap_industrial_goal "Voir le prochain quartier" "nova-open-megacity-preview"
assert_ui_snapshot "nova-megacity-preview" \
  "Mégacité" "nova-next-district" \
  "Consulter cet aperçu ne coûte rien" "nova-megacity-no-spend"
verify_nova_checkpoint hired
echo "FUNCTIONAL_NOVA_HIRE_AND_MEGACITY_PREVIEW_PASS=1"

# Offer only the final level of a purchase mission instead of forcing the
# selected ×10 pack. Keep this debit isolated from the Ava recruitment fixture.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez fundedAvaCityHire true --ez finishPurchaseMission true > "$EVIDENCE/mission-exact-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/mission-exact-start.txt" || fail "mission-exact-start"
dismiss_offline_dialog_if_present "mission-exact-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
click_node "OBJECTIFS" "mission-exact-open-goals"
click_node "Ouvrir le conseiller d’investissement" "mission-exact-open-advisor"
# The mission routes directly to the top of the purchase rail, unlike
# the manual city journey. Its real radio can start at y=268, above the
# generic search band but well clear of the status bar and sticky dock.
for attempt in {1..4}; do
  dump_ui "mission-exact-mode-$attempt"
  snapshot="$EVIDENCE/mission-exact-mode-$attempt.xml"
  if point=$(purchase_mode_radio "$snapshot" coords "×10" 180); then break; fi
  (( attempt < 4 )) || fail "mission-exact-ten-mode-not-visible"
  if grep -Fq 'Retour aux objectifs' "$snapshot" || grep -Fq 'PROCHAIN INVESTISSEMENT' "$snapshot"; then
    # Move the purchase rail down, rather than scrolling it off the top.
    adb shell input swipe 560 1050 560 1310 420
  fi
done
read -r mode_x mode_y <<<"$point"
adb shell input tap "$mode_x" "$mode_y"
dump_ui "mission-exact-ten-mode-selected"
purchase_mode_radio "$EVIDENCE/mission-exact-ten-mode-selected.xml" checked "×10" || fail "mission-exact-ten-mode-not-selected"
for attempt in {1..7}; do
  dump_ui "mission-exact-offer-$attempt"
  snapshot="$EVIDENCE/mission-exact-offer-$attempt.xml"
  if point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "Acheter exactement 1 niveau ·" --visible-button-prefix 2>/dev/null); then
    read -r exact_x exact_y <<<"$point"
    if (( exact_y >= 300 && exact_y <= 1740 )); then break; fi
  fi
  (( attempt < 7 )) || fail "mission-exact-priced-option-not-visible"
  adb shell input swipe 560 1500 560 1270 420
done
adb shell input tap "$exact_x" "$exact_y"
for attempt in {1..6}; do
  if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
initial=[22, 1, 1]
deltas=[a-b for a,b in zip(p["businessLevels"][:3],initial)]
assert sorted(deltas)==[0,0,1] and not any(p["businessLevels"][3:])
id=deltas.index(1)
price=(10,120,1500)[id] * 1.15 ** initial[id]
assert p["meta"]["totalPurchases"]==25
assert "buy_25" not in p["meta"]["claimedMissionIds"]
assert math.isclose(p["lifetimeCash"]-p["cash"],price,rel_tol=0,abs_tol=.01)
' 2>/dev/null; then break; fi
  (( attempt < 6 )) || fail "mission-exact-one-level-debit-not-persisted"
  sleep 1
done
echo "FUNCTIONAL_MISSION_EXACT_LEVEL_DEBIT_PASS=1"

# Career income missions distinguish the best lifetime total from the
# remaining earnings in the current run.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez fundedAvaCityHire true --ez careerIncomeMission true > "$EVIDENCE/career-income-mission-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/career-income-mission-start.txt" || fail "career-income-mission-start"
dismiss_offline_dialog_if_present "career-income-mission-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
click_node "OBJECTIFS" "career-income-open-goals"
for attempt in {1..5}; do
  dump_ui "career-income-readout-$attempt"
  snapshot="$EVIDENCE/career-income-readout-$attempt.xml"
  if grep -Fq 'Ton record est conservé' "$snapshot" &&
     grep -Fq 'Jeu ouvert : environ' "$snapshot" &&
     grep -Fq 'Hors ligne : environ' "$snapshot"; then break; fi
  (( attempt < 5 )) || fail "career-income-estimates-missing"
  adb shell input swipe 560 1510 560 1250 420
done
echo "FUNCTIONAL_CAREER_INCOME_MISSION_ETA_PASS=1"

# A real cold-start offline credit can fund the next lot, but its receipt
# and drilldown cannot build it or debit the wallet without another tap.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez overnightWorkshopPreview true --ez splitWorkshopCredit true > "$EVIDENCE/workshop-offline-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/workshop-offline-start.txt" || fail "workshop-offline-start"
assert_ui_contains "BON RETOUR" "workshop-first-offline-receipt"
assert_ui_not_contains "Voir le quartier financé hors ligne : Atelier" "workshop-not-funded-on-first-return"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert 0 < p["cash"] < 1500 and p["businessLevels"][2] == 0
' || fail "workshop-first-credit-not-below-construction-cost"
adb shell input keyevent KEYCODE_HOME
sleep 95
adb shell am start -W -n "$ACT" > "$EVIDENCE/workshop-offline-second-return.txt" || fail "workshop-offline-second-return"
assert_ui_contains "BON RETOUR" "workshop-original-receipt-retained"

for attempt in {1..5}; do
  dump_ui_with_launcher_recovery "workshop-offline-receipt-$attempt"
  snapshot="$EVIDENCE/workshop-offline-receipt-$attempt.xml"
  if ! grep -Fq 'BON RETOUR' "$snapshot"; then
    if [[ "${offline_workshop_tapped:-false}" == true ]]; then break; fi
  elif point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "Voir le quartier financé hors ligne : Atelier" --visible-button-prefix 2>/dev/null); then
    read -r x y <<<"$point"
    adb shell input tap "$x" "$y"
    offline_workshop_tapped=true
  else
    adb shell input swipe 560 1510 560 1110 420
  fi
  sleep 1
done
[[ "${offline_workshop_tapped:-false}" == true ]] || fail "workshop-offline-route-missing"
assert_ui_snapshot "workshop-offline-preview" \
  "Atelier" "workshop-offline-opened-right-preview" \
  "Prix de construction :" "workshop-offline-price"
assert_ui_not_contains "BON RETOUR" "workshop-offline-receipt-closed"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["cash"] >= 1500 and p["businessLevels"][:3] == [9, 1, 0]
assert p["meta"]["totalPurchases"] == 10 and set(p["hiredManagerIds"]) == {0, 1}
assert math.isclose(p["lifetimeCash"] - p["cash"], 35000.0, rel_tol=0, abs_tol=.01)
' || fail "workshop-offline-preview-spent"
echo "FUNCTIONAL_OFFLINE_FUNDED_DISTRICT_PREVIEW_PASS=1"
echo "FUNCTIONAL_OFFLINE_SECOND_RETURN_FUNDS_WORKSHOP_PASS=1"

# Cold-start offline gains should fund Noah for the already-open shop.
# Viewing his focused priced profile must not hire him or debit anything.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez offlineFundsNoah true > "$EVIDENCE/noah-offline-budget-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/noah-offline-budget-start.txt" || fail "noah-offline-budget-start"
assert_ui_snapshot "noah-offline-budget-receipt" \
  "BON RETOUR" "noah-offline-budget-receipt-open" \
  "Aucune pub nécessaire" "noah-offline-budget-already-credited" \
  "FINANCÉ PENDANT TON ABSENCE" "noah-offline-budget-action-group" \
  "Après recrutement :" "noah-offline-budget-base-rate"
for attempt in {1..5}; do
  dump_ui_with_launcher_recovery "noah-offline-budget-action-$attempt"
  snapshot="$EVIDENCE/noah-offline-budget-action-$attempt.xml"
  if point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$snapshot" "Voir Noah · recrutement à" --visible-button-prefix 2>/dev/null); then
    read -r ready_x ready_y <<<"$point"
    if (( ready_y >= 300 && ready_y <= 1740 )); then break; fi
  fi
  (( attempt < 5 )) || fail "noah-offline-priced-profile-not-visible"
  adb shell input swipe 560 1500 560 1220 430
done
adb shell input tap "$ready_x" "$ready_y"
assert_ui_snapshot "noah-offline-budget-profile" \
  "Noah" "noah-offline-profile-exact" \
  "PRÊT À EMBAUCHER" "noah-offline-profile-funded" \
  "Retour à la ville" "noah-offline-returns-to-city"
assert_ui_not_contains "BON RETOUR" "noah-offline-budget-receipt-closed"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["cash"] >= 35000 and p["businessLevels"][:3] == [9, 1, 0]
assert p["meta"]["totalPurchases"] == 10 and set(p["hiredManagerIds"]) == {0}
assert math.isclose(p["lifetimeCash"] - p["cash"], 100.0, rel_tol=0, abs_tol=.01)
' || fail "noah-offline-profile-spent"
echo "FUNCTIONAL_OFFLINE_FUNDED_MANAGER_PREVIEW_PASS=1"

# A non-linear city can fund Mars overnight even with an older lot skipped.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez offlineFundsMars true > "$EVIDENCE/mars-offline-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/mars-offline-start.txt" || fail "mars-offline-start"
assert_ui_snapshot "mars-offline-receipt" \
  "BON RETOUR" "mars-offline-dialog" \
  "Voir le quartier financé hors ligne : Empire martien" "mars-offline-primary" \
  "Voir Atlas · recrutement à" "mars-offline-secondary"
python3 - "$EVIDENCE/mars-offline-receipt.xml" <<'PY_ORDER' || fail "mars-offline-construction-not-first"
import re, sys, xml.etree.ElementTree as ET
nodes = list(ET.parse(sys.argv[1]).iter("node"))
def top(prefix):
    node = next(n for n in nodes if n.get("text", "").startswith(prefix))
    return int(re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.get("bounds", "")).group(2))
assert top("Voir le quartier financé hors ligne : Empire martien") < top("Voir Atlas · recrutement à")
PY_ORDER
tap_industrial_goal "Voir le quartier financé hors ligne : Empire martien · construction à" "mars-offline-priced-action"
assert_ui_snapshot "mars-offline-preview" \
  "Empire martien" "mars-offline-exact-district" \
  "Prix de construction :" "mars-offline-price"
assert_ui_not_contains "BON RETOUR" "mars-offline-receipt-closed"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["cash"] >= 75_000_000_000 and p["businessLevels"][:8] == [1, 0, 0, 0, 0, 1, 1, 0]
assert p["meta"]["totalPurchases"] == 3 and set(p["hiredManagerIds"]) == {0, 6}
assert math.isclose(p["lifetimeCash"]-p["cash"], 96_000_000_000.0, rel_tol=0, abs_tol=.1)
' || fail "mars-offline-preview-spent"
echo "FUNCTIONAL_OFFLINE_LATE_FRONTIER_PREVIEW_PASS=1"

# There is no first-run expansion guide after ascension. An already affordable
# skipped shop must not hide a workshop actually funded during this absence.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez offlineAfterAscension true > "$EVIDENCE/legacy-offline-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/legacy-offline-start.txt" || fail "legacy-offline-start"
assert_ui_contains "BON RETOUR" "legacy-offline-receipt"
tap_industrial_goal "Voir le quartier financé hors ligne : Atelier · construction à" "legacy-workshop-priced-action"
assert_ui_snapshot "legacy-workshop-preview" \
  "Atelier" "legacy-workshop-exact-district" \
  "Consulter cet aperçu ne coûte rien" "legacy-workshop-free-preview"
assert_ui_not_contains "BON RETOUR" "legacy-workshop-receipt-closed"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["cash"] >= 1500 and p["businessLevels"][:3] == [9, 0, 0]
assert p["prestigePoints"] == 1 and p["allTimeCash"] >= 1_000_000
assert p["meta"]["totalPurchases"] == 9 and set(p["hiredManagerIds"]) == {0}
spent = sum(10 * 1.15 ** i for i in range(9)) + 2500
assert math.isclose(p["lifetimeCash"] - p["cash"], spent, rel_tol=0, abs_tol=.01)
' || fail "legacy-workshop-preview-spent"
echo "FUNCTIONAL_OFFLINE_AFTER_ASCENSION_PREVIEW_PASS=1"

# A second credit unlocks Tech without replacing the active Factory shortcut.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez offlineRepeatFrontier true > "$EVIDENCE/repeat-frontier-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/repeat-frontier-start.txt" || fail "repeat-frontier-start"
assert_ui_snapshot "repeat-frontier-first" \
  "BON RETOUR" "repeat-frontier-dialog" \
  "Voir le quartier financé hors ligne : Usine" "repeat-frontier-first-factory"
adb shell input keyevent KEYCODE_HOME
sleep 160
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert 25_000 <= p["cash"] < 500_000 and p["businessLevels"][3:5] == [0, 0]
' || fail "repeat-frontier-tech-already-funded-before-return"
adb shell am start -W -n "$ACT" > "$EVIDENCE/repeat-frontier-resume.txt" || fail "repeat-frontier-resume"
assert_ui_snapshot "repeat-frontier-second" \
  "Autres gains ajoutés depuis" "repeat-frontier-separate-credit" \
  "Voir le quartier financé hors ligne : Usine" "repeat-frontier-kept-factory"
tap_industrial_goal "Voir le quartier financé hors ligne : Usine · construction à" "repeat-frontier-free-action"
assert_ui_snapshot "repeat-frontier-factory-preview" \
  "Usine" "repeat-frontier-factory-title" \
  "Consulter cet aperçu ne coûte rien" "repeat-frontier-free-preview"
assert_ui_not_contains "BON RETOUR" "repeat-frontier-receipt-closed"
adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, math, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["cash"] >= 500_000 and p["businessLevels"][3:5] == [0, 0]
assert p["meta"]["totalPurchases"] == sum(p["businessLevels"])
assert set(p["hiredManagerIds"]) == {0, 1, 2}
assert math.isclose(p["lifetimeCash"] - p["cash"], 4_980_000.0, rel_tol=0, abs_tol=.01)
' || fail "repeat-frontier-credit-or-guard"
echo "FUNCTIONAL_OFFLINE_REPEAT_KEEPS_CITY_GOAL_PASS=1"

# Maya reinvests after the real return. The receipt must stop promising
# available funding but still allow the exact free district preview.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez offlineBudgetDrops true > "$EVIDENCE/offline-budget-drop-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/offline-budget-drop-start.txt" || fail "offline-budget-drop-start"
for attempt in {1..5}; do
  dump_ui_with_launcher_recovery "offline-budget-drop-$attempt"
  snapshot="$EVIDENCE/offline-budget-drop-$attempt.xml"
  if grep -Fq "Budget actuel : encore" "$snapshot" &&
     grep -Fq "Voir Usine · construction à" "$snapshot" &&
     ! grep -Fq "Voir le quartier financé hors ligne : Usine" "$snapshot"; then break; fi
  (( attempt < 5 )) || fail "offline-budget-drop-no-current-shortfall"
  sleep 1
done
tap_industrial_goal "Voir Usine · construction à" "offline-budget-drop-free-action"
assert_ui_snapshot "offline-budget-drop-preview" \
  "Usine" "offline-budget-drop-factory-title" \
  "Consulter cet aperçu ne coûte rien" "offline-budget-drop-free-preview"
assert_ui_not_contains "BON RETOUR" "offline-budget-drop-receipt-closed"
adb shell input keyevent KEYCODE_HOME
for attempt in {1..5}; do
  if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["businessLevels"][0] > 45 and p["businessLevels"][3] == 0
assert p["meta"]["totalPurchases"] == p["businessLevels"][0] and set(p["hiredManagerIds"]) == {0}
' 2>/dev/null; then break; fi
  (( attempt < 5 )) || fail "offline-budget-drop-reinvestment-not-saved"
  sleep 1
done
echo "FUNCTIONAL_OFFLINE_BUDGET_DROP_PREVIEW_PASS=1"

# Cross the era naturally with two real taps; the notice must not turn
# underlying controls off or duplicate itself after a cold start.
adb shell am force-stop "$PKG"
adb shell am broadcast --include-stopped-packages -n "$PKG/.SmokeSeedReceiver" \
  -a "$PKG.DEBUG_SMOKE_SEED" --ez eraArrival true > "$EVIDENCE/era-arrival-seed.txt"
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/era-arrival-start.txt" || fail "era-arrival-start"
dismiss_offline_dialog_if_present "era-arrival-offline" "BON RETOUR" "RETOURNER À MON EMPIRE"
for attempt in {1..5}; do
  dump_ui "era-arrival-core-$attempt"
  if core_point=$(python3 "$SCRIPT_DIR/ui_click_target.py" "$EVIDENCE/era-arrival-core-$attempt.xml" "Cœur de puissance" 2>/dev/null); then
    break
  fi
  (( attempt < 5 )) || fail "era-arrival-core-not-visible"
  adb shell input swipe 560 1510 560 1190 420
done
read -r core_x core_y <<<"$core_point"
adb shell "input tap $core_x $core_y; input tap $core_x $core_y"
timeout -k 3s 15s adb exec-out screencap -p > "$EVIDENCE/era-arrival.png" || fail "era-arrival-capture-failed"
assert_ui_snapshot "era-arrival-visible" \
  "NOUVELLE ÈRE DÉBLOQUÉE" "era-arrival-notice" \
  "AMBITION LOCALE" "era-arrival-localization"
for attempt in {1..4}; do
  if adb exec-out run-as "$PKG" cat files/zero_empire_backup.json | python3 -c '
import json, sys
p=json.loads(json.load(sys.stdin)["progress"])
assert p["meta"]["highestEraSeen"] == 1 and p["meta"]["totalTaps"] == 2, p["meta"]
assert p["lifetimeCash"] >= 1001 and all(n == 0 for n in p["businessLevels"])
'; then break; fi
  (( attempt < 4 )) || fail "era-arrival-two-taps-not-persisted"
  sleep 1
done
adb shell am force-stop "$PKG"
adb shell am start -W -n "$ACT" > "$EVIDENCE/era-arrival-restart.txt" || fail "era-arrival-restart"
assert_ui_contains "AMBITION LOCALE" "era-arrival-restart-era"
assert_ui_not_contains "NOUVELLE ÈRE DÉBLOQUÉE" "era-arrival-not-replayed"
echo "FUNCTIONAL_CITY_ERA_ARRIVAL_PASS=1"





check_no_fatal
if grep -E "ANR in $PKG|am_anr.*$PKG" "$EVIDENCE/logcat.txt"; then
  fail "anr-detected"
fi
echo "FUNCTIONAL_DISTRICTS_EXPANSION_PASS=1"
if [[ "$MODE" == districts ]]; then
  echo "FUNCTIONAL_DISTRICTS_SMOKE_PASS=1"
fi
