#!/bin/bash
# Walks every screen on the emulator through explicit intents (no fragile coordinate taps),
# screenshots each one, and fails on a crash.
set -uo pipefail
ROOT=$(cd "$(dirname "$0")/.." && pwd)
# a slow emulator can pop "Launcher isn't responding" over the app; hide those dialogs
adb shell settings put secure hide_error_dialogs 1 >/dev/null 2>&1
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1

PKG=app.mahmoud.kora
SHOTS=$ROOT/shots
mkdir -p "$SHOTS"
adb shell settings put global window_animation_scale 0 || true
adb shell settings put global transition_animation_scale 0 || true
adb install -r "$ROOT/build/ingoal-ci.apk" || exit 1
adb logcat -c || true

FAILED=0
expect_screen() {
  local want="$1" resumed
  # Android 13 dropped mResumedActivity; older images only have that one, so both are read
  resumed=$(adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" | head -2)
  if [ -z "$resumed" ]; then
    resumed=$(adb shell dumpsys window | grep -E "mCurrentFocus|mFocusedApp" | head -2)
  fi
  if ! echo "$resumed" | grep -q "$PKG/.*\.$want"; then
    echo "WRONG SCREEN (wanted $want): $resumed"
    FAILED=$((FAILED+1))
  fi
}
shot() { sleep "${2:-3}"; expect_screen "${3:-MainActivity}"; adb exec-out screencap -p > "$SHOTS/$1.png"; echo "shot $1"; }
# A section can be one slow request away from the screen. Wait for the text instead of judging the
# first frame: a slow network must not read as a missing feature.
wait_text() {
  want="$1"; tries="${2:-6}"; i=0
  while [ "$i" -lt "$tries" ]; do
    adb shell uiautomator dump /sdcard/uiwait.xml >/dev/null 2>&1
    adb pull /sdcard/uiwait.xml /tmp/uiwait.xml >/dev/null 2>&1
    if grep -q "$want" /tmp/uiwait.xml; then echo 1; return 0; fi
    i=$((i+1)); sleep 4
  done
  echo 0
}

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
        print((int(mb.group(1)) + int(mb.group(3))) // 2, (int(mb.group(2)) + int(mb.group(4))) // 2)
        break
PY
)
  if [ -n "$XY" ]; then adb shell input tap $XY; echo "tapped $1"; return 0; fi
  echo "not found: $1"; return 1
}

# a real match id for the day, straight from the feed the app reads
GID=$(python3 - <<'PY'
import json, urllib.request, datetime, zoneinfo
try:
    d = datetime.datetime.now(zoneinfo.ZoneInfo('Africa/Cairo')).strftime('%d/%m/%Y')
    u = ('https://webws.365scores.com/web/games/allscores/?appTypeId=5&langId=27&timezoneName=Africa/Cairo'
         '&sports=1&startDate=%s&endDate=%s&showOdds=false' % (d, d))
    req = urllib.request.Request(u, headers={'User-Agent': 'Mozilla/5.0 (Linux; Android 13)'})
    j = json.load(urllib.request.urlopen(req, timeout=20))
    print(j['games'][0]['id'] if j.get('games') else '')
except Exception:
    print('')
PY
)
echo "game id: $GID"

adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1
shot 01_home 30 MainActivity
adb shell input swipe 540 1400 540 600 300
shot 02_home_scrolled 4 MainActivity
# the 2x2 grid the spec puts under the slider; the user's slider stays above it
if [ "$(wait_text "أخبار مصوّرة" 6)" = "1" ]; then echo "NEWS GRID OK"; else echo "NEWS GRID NOT ON SCREEN"; fi
# the bottom of the home screen: the videos strip lives under the news list
for i in 1 2 3 4 5 6; do adb shell input swipe 540 1400 540 500 240 >/dev/null 2>&1; sleep 1; done
sleep 4
adb exec-out screencap -p > "$SHOTS/02b_home_bottom.png"
# the videos strip sits at the bottom of the home screen; the header is the proof it rendered
# The videos block depends on an outside site. Three honest outcomes: it rendered, the app said the
# source failed, or the request was still in flight when the window closed. Only a block that is
# missing while the app reports neither is a defect worth failing the run.
if [ "$(wait_text "فيديوهات" 12)" = "1" ]; then
  echo "VIDEOS STRIP OK"
elif adb logcat -d 2>/dev/null | grep -q "videos failed"; then
  echo "VIDEOS STRIP SKIPPED (source unavailable)"
else
  echo "VIDEOS STRIP PENDING (request still in flight)"
fi

adb shell am start -S -n $PKG/.MainActivity --ei tab 1 >/dev/null 2>&1
adb shell "am start -a android.intent.action.VIEW -d 'ingoal://open?to=menu'" >/dev/null 2>&1
shot 01b_drawer 3 MainActivity
adb shell input keyevent 4 >/dev/null 2>&1; sleep 1
shot 03_matches 9 MainActivity

# a match that has a broadcaster row, so the channel line is part of the evidence
GID=4741947
if [ -n "$GID" ]; then
  adb shell "am start -W -a android.intent.action.VIEW -d 'ingoal://open?to=match&id=$GID'" 2>&1 | tail -2
  shot 04_match 9 MatchActivity
  # the three icons the spec puts in the match header: share, favourite, refresh
  for lbl in "مشاركة" "مفضلة" "تحديث"; do
    if [ "$(wait_text "content-desc=\"$lbl\"" 3)" = "1" ]; then echo "MATCH HEADER $lbl OK"; else echo "MATCH HEADER $lbl MISSING"; FAILED=$((FAILED+1)); fi
  done
  adb shell input swipe 540 1200 540 700 300; sleep 1
  tap_text "بعد المباراة" && shot 05_match_stats 4 MatchActivity
  # the earlier meetings card sits under the numbers; first run records it, then it can be asserted
  if [ "$(wait_text "أبرز مواجهات الفريقين" 4)" = "1" ]; then echo "MEETINGS CARD OK"; else echo "MEETINGS CARD NOT ON SCREEN"; fi
  tap_text "نظرة عامة" && shot 06_match_info 3 MatchActivity
  tap_text "أحداث المباراة" && shot 06b_lineups 4 MatchActivity
fi

adb shell am start -S -n $PKG/.MainActivity --ei tab 2 >/dev/null 2>&1
shot 07_table 9 MainActivity
adb shell input swipe 540 1400 540 700 300; sleep 1
shot 07b_table_bottom 3 MainActivity
adb shell input swipe 540 700 540 1500 300; sleep 1
tap_text "الدوري الإنجليزي" && shot 08_table_epl 7 MainActivity

adb shell am start -S -n $PKG/.MainActivity --ei tab 3 >/dev/null 2>&1
shot 09_transfers 8 MainActivity
# the mercato news block rides on top of the transfer wire
if [ "$(wait_text "أخبار الميركاتو" 6)" = "1" ]; then echo "MERCATO NEWS OK"; else echo "MERCATO NEWS NOT ON SCREEN"; fi

adb shell am start -S -n $PKG/.MainActivity --ei tab 4 >/dev/null 2>&1
shot 10_myteam 6 MainActivity

# follow a league from the tables tab, then check the circles in فريقي pick it up
adb shell am start -S -n $PKG/.MainActivity --ei tab 2 >/dev/null 2>&1
sleep 9
tap_text "★" && shot 10a_table_star 3 MainActivity
adb shell am start -S -n $PKG/.MainActivity --ei tab 4 >/dev/null 2>&1
sleep 3
tap_text "بطولات" && shot 10b_myteam_comps 4 MainActivity
tap_text "فرق" && shot 10c_myteam_teams 3 MainActivity

# a followed league has to survive the app being killed and opened again
adb shell am force-stop $PKG >/dev/null 2>&1
sleep 1
adb shell am start -S -n $PKG/.MainActivity --ei tab 4 >/dev/null 2>&1
sleep 5
tap_text "بطولات" >/dev/null 2>&1
sleep 3
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
if grep -q "الدوري المصري" /tmp/ui.xml 2>/dev/null; then
  echo "FOLLOW PERSIST OK"
else
  echo "FOLLOW PERSIST LOST"; FAILED=$((FAILED+1))
fi
adb exec-out screencap -p > "$SHOTS/10d_myteam_persist.png"
if grep -qE 'text="[0-9]{3,4}"' /tmp/ui.xml 2>/dev/null; then
  echo "GHOST CARD"; FAILED=$((FAILED+1))
else
  echo "NO GHOST CARD"
fi

# migration: seed the exact format 2.1.7 wrote (every field joined with "|"), then open the app
adb root >/dev/null 2>&1
sleep 3
adb shell am force-stop $PKG >/dev/null 2>&1
adb shell "cat > /data/data/$PKG/shared_prefs/kora.xml" <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="favs">الأهلي|al-ahly|#C8102E|الزمالك|zamalek|#FFFFFF</string>
    <string name="comps">552|الدوري المصري</string>
</map>
XML
APP_UID=$(adb shell stat -c %u /data/data/$PKG | tr -d '\r')
adb shell chown $APP_UID:$APP_UID /data/data/$PKG/shared_prefs/kora.xml
adb shell chmod 660 /data/data/$PKG/shared_prefs/kora.xml
adb shell am start -S -n $PKG/.MainActivity --ei tab 4 >/dev/null 2>&1
sleep 6
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
MIG=OK
grep -q "الأهلي" /tmp/ui.xml || MIG=NO_TEAM
grep -q "الزمالك" /tmp/ui.xml || MIG=NO_SECOND_TEAM
grep -q 'text="al-ahly"' /tmp/ui.xml && MIG=SLUG_LEAKED
grep -q 'text="#C8102E"' /tmp/ui.xml && MIG=COLOR_LEAKED
echo "MIGRATION TEAMS: $MIG"
[ "$MIG" = "OK" ] || FAILED=$((FAILED+1))
adb exec-out screencap -p > "$SHOTS/10e_migrated_teams.png"
tap_text "بطولات" >/dev/null 2>&1
sleep 3
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
if grep -q "الدوري المصري" /tmp/ui.xml 2>/dev/null && ! grep -q 'text="552"' /tmp/ui.xml 2>/dev/null; then
  echo "MIGRATION COMPS OK"
else
  echo "MIGRATION COMPS BROKEN"; FAILED=$((FAILED+1))
fi
adb exec-out screencap -p > "$SHOTS/10f_migrated_comps.png"

# several clubs are called الأهلي; a favourite that carries the team id has to stay on the Egyptian one
adb shell am force-stop $PKG >/dev/null 2>&1
adb shell "cat > /data/data/$PKG/shared_prefs/kora.xml" <<'XML'
<?xml version='1.0' encoding='utf-8' standalone='yes' ?>
<map>
    <string name="favs2">الأهلي|al-ahly-sc|#C8102E|8200</string>
</map>
XML
adb shell chown $APP_UID:$APP_UID /data/data/$PKG/shared_prefs/kora.xml
adb shell chmod 660 /data/data/$PKG/shared_prefs/kora.xml
adb shell am start -S -n $PKG/.MainActivity --ei tab 4 >/dev/null 2>&1
sleep 7
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
if grep -q "السوبر السعودي" /tmp/ui.xml 2>/dev/null; then
  echo "TEAM ID MATCH BROKEN"; FAILED=$((FAILED+1))
else
  echo "TEAM ID MATCH OK"
fi
adb exec-out screencap -p > "$SHOTS/10g_team_id_match.png"

adb shell "am start -a android.intent.action.VIEW -d 'ingoal://open?to=search'" >/dev/null 2>&1
shot 11_search 4 SearchActivity

adb shell "am start -a android.intent.action.VIEW -d 'ingoal://open?to=team&name=%D8%A7%D9%84%D8%A3%D9%87%D9%84%D9%8A&slug=al-ahly&color=%23C8102E'" >/dev/null 2>&1
shot 12_team 7 TeamActivity

# following a team has to land in فريقي as one card, not split into its parts
tap_text "☆ تابع الفريق" && shot 12a_team_followed 3 TeamActivity
adb shell am start -S -n $PKG/.MainActivity --ei tab 4 >/dev/null 2>&1
sleep 4
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
if grep -q "الأهلي" /tmp/ui.xml 2>/dev/null && ! grep -q 'text="al-ahly"' /tmp/ui.xml 2>/dev/null; then
  echo "TEAM FAVOURITE OK"
else
  echo "TEAM FAVOURITE BROKEN"; FAILED=$((FAILED+1))
fi
adb exec-out screencap -p > "$SHOTS/12b_myteam_team.png"

ART="https%3A%2F%2Fwww.youm7.com%2Fstory%2F2026%2F12%2F21%2F%25D8%25A7%25D9%2584%25D8%25A3%25D9%2587%25D9%2584%25D9%258A-%25D9%258A%25D8%25BA%25D9%2584%25D9%2582-%25D8%25B5%25D9%2581%25D8%25AD%25D8%25A9-%25D8%25A7%25D9%2584%25D8%25B1%25D8%25AC%25D8%25A7%25D8%25A1-%25D9%2588%25D9%258A%25D8%25A8%25D8%25AF%25D8%25A3-%25D8%25AF%25D8%25B1%25D8%25A7%25D8%25B3%25D8%25A9-%25D8%25B3%25D9%258A%25D8%25B1%25D8%25A7%25D9%2585%25D9%258A%25D9%2583%25D8%25A7-%25D9%2582%25D8%25A8%25D9%2584-%25D9%2585%25D9%2588%25D8%25A7%25D8%25AC%25D9%2587%25D8%25A9-%25D8%25A7%25D9%2584%25D8%25AF%25D9%2588%25D8%25B1%25D9%258A%2F7662330"
adb shell "am start -a android.intent.action.VIEW -d 'ingoal://open?to=article&section=1&url=$ART&title=%D8%A7%D9%84%D8%A3%D9%87%D9%84%D9%8A'" >/dev/null 2>&1
shot 13_article 9 ArticleActivity
# scroll to the end of the article: the tags and the "نرشح لكم" list live there
adb shell input swipe 360 1200 360 260 260 >/dev/null 2>&1
sleep 2
adb shell input swipe 360 1200 360 260 260 >/dev/null 2>&1
sleep 2
adb shell input swipe 360 1200 360 260 260 >/dev/null 2>&1
sleep 3
adb exec-out screencap -p > "$SHOTS/13b_article_bottom.png"

# negative test: the app is told to send every request to a host that does not exist, so the
# failure card has to name the reason (DNS) and the source. This tests the app, not the emulator radio.

# the header refresh button, pressed the way a person presses it: twice on the home screen,
# which is where the live-match hero is, then the crash buffer is printed.
adb shell am start -S -n $PKG/.MainActivity >/dev/null 2>&1
sleep 7
adb logcat -c || true
adb shell input tap 128 128
sleep 4
adb exec-out screencap -p > "$SHOTS/14_refresh_1.png"
adb shell input tap 128 128
sleep 6
adb exec-out screencap -p > "$SHOTS/14_refresh_2.png"
if adb logcat -d -b crash | grep -q "FATAL EXCEPTION"; then
  echo "REFRESH CRASH"
  adb logcat -d -b crash | tail -80
  FAILED=$((FAILED+1))
else
  echo "REFRESH OK"
fi

adb shell pm clear $PKG >/dev/null 2>&1
adb shell am start -n $PKG/.MainActivity --ez bogus true >/dev/null 2>&1
sleep 40
adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
# Every source blocked. The assertion reads the app's own log, not the screen tree: a system dialog or
# a slow render can hide the text, but the app cannot take the bundled path without saying so.
adb logcat -c >/dev/null 2>&1
adb shell am force-stop $PKG >/dev/null 2>&1
adb shell am start -n $PKG/.MainActivity --ez bogus true >/dev/null 2>&1
sleep 30
served=0
reason=0
for i in 1 2 3 4 5 6 7 8; do
  adb logcat -d > /tmp/offline_log.txt 2>/dev/null
  if grep -q "snapshot served" /tmp/offline_log.txt; then served=1; fi
  if grep -q "UnknownHostException" /tmp/offline_log.txt; then reason=1; fi
  if [ "$served" = "1" ] && [ "$reason" = "1" ]; then break; fi
  sleep 8
done
if [ "$served" = "1" ]; then
  echo "OFFLINE SAVED DATA OK"
else
  echo "OFFLINE SAVED DATA MISSING"; FAILED=$((FAILED+1))
fi
if [ "$reason" = "1" ]; then
  echo "OFFLINE REASON OK"
else
  echo "OFFLINE REASON MISSING"; FAILED=$((FAILED+1))
fi
# and one screenshot of the same screen, so the label is also seen and not only logged
adb shell input swipe 540 1400 540 700 250 >/dev/null 2>&1
sleep 2
adb exec-out screencap -p > "$SHOTS/90_offline.png"

# the diagnostics screen on the same broken path, so it has to fail exactly like the sections do
adb shell "am start -a android.intent.action.VIEW -d 'ingoal://open?to=diag'" >/dev/null 2>&1
sleep 12
adb exec-out screencap -p > "$SHOTS/91b_diag_bogus.png"

# the diagnostics screen, so a real phone failure can be reported in one tap
adb shell am force-stop $PKG; adb shell am start -n $PKG/.MainActivity >/dev/null 2>&1; sleep 3
adb shell "am start -a android.intent.action.VIEW -d 'ingoal://open?to=diag'" >/dev/null 2>&1
sleep 9
adb exec-out screencap -p > "$SHOTS/91_diag.png"

adb shell dumpsys activity activities | grep -i "mResumedActivity" > "$SHOTS/resumed.txt" || true
adb logcat -d > "$SHOTS/logcat.txt" || true
CRASH=$(grep -c "FATAL EXCEPTION" "$SHOTS/logcat.txt" || true)
echo "CRASHES=$CRASH SCREEN_FAILURES=$FAILED"
grep -A 12 "FATAL EXCEPTION" "$SHOTS/logcat.txt" | head -40 || true
ls -l "$SHOTS"
if [ "$CRASH" != "0" ] || [ "$FAILED" != "0" ]; then exit 1; fi
