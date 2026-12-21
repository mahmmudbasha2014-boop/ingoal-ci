#!/bin/bash
# Walks every screen on the emulator, screenshots each one, and fails on a crash.
set -uo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
PKG=app.mahmoud.kora
SHOTS=$ROOT/shots
mkdir -p "$SHOTS"
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb install -r "$ROOT/build/ingoal-ci.apk" || exit 1
adb logcat -c || true
adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1
sleep 12
adb exec-out screencap -p > "$SHOTS/01_home.png"
adb shell input swipe 540 1400 540 500 300
sleep 2
adb exec-out screencap -p > "$SHOTS/02_home_scrolled.png"

tap_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  XY=$(python3 - "$1" <<'PY'
import re, sys
want = sys.argv[1]
try:
    s = open('/tmp/ui.xml', encoding='utf-8', errors='replace').read()
except Exception:
    sys.exit(0)
for tag in re.findall(r'<node[^>]*>', s):
    mt = re.search(r'text="([^"]*)"', tag)
    mb = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', tag)
    if not mt or not mb:
        continue
    if mt.group(1).strip() == want:
        x = (int(mb.group(1)) + int(mb.group(3))) // 2
        y = (int(mb.group(2)) + int(mb.group(4))) // 2
        print(x, y)
        break
PY
)
  if [ -n "$XY" ]; then adb shell input tap $XY; return 0; fi
  return 1
}

tap_text "المباريات"; sleep 8
adb exec-out screencap -p > "$SHOTS/03_matches.png"
adb shell input tap 540 420; sleep 8
adb exec-out screencap -p > "$SHOTS/04_match.png"
tap_text "الأرقام" && sleep 4 && adb exec-out screencap -p > "$SHOTS/05_match_stats.png"
tap_text "المعلومات" && sleep 2 && adb exec-out screencap -p > "$SHOTS/06_match_info.png"
adb shell input keyevent KEYCODE_BACK; sleep 2

tap_text "الترتيب"; sleep 8
adb exec-out screencap -p > "$SHOTS/07_table.png"
tap_text "الدوري الإنجليزي"; sleep 6
adb exec-out screencap -p > "$SHOTS/08_table_epl.png"

tap_text "الانتقالات"; sleep 7
adb exec-out screencap -p > "$SHOTS/09_transfers.png"

tap_text "فريقي"; sleep 5
adb exec-out screencap -p > "$SHOTS/10_myteam.png"

tap_text "الرئيسية"; sleep 5
adb shell input tap 980 150; sleep 3
adb shell input text "%%s" >/dev/null 2>&1 || true
adb exec-out screencap -p > "$SHOTS/11_search.png"

adb shell dumpsys activity activities | grep -i "mResumedActivity" > "$SHOTS/resumed.txt" || true
adb logcat -d > "$SHOTS/logcat.txt" || true
CRASH=$(grep -c "FATAL EXCEPTION" "$SHOTS/logcat.txt" || true)
echo "CRASHES=$CRASH"
grep -A 12 "FATAL EXCEPTION" "$SHOTS/logcat.txt" | head -40 || true
ls -l "$SHOTS"
if [ "$CRASH" != "0" ]; then exit 1; fi
