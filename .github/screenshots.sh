#!/usr/bin/env bash
# Drives the app with adb and saves a screenshot of each screen into shots/.
set -x
mkdir -p shots
APK=app/build/outputs/apk/debug/app-debug.apk
PKG=com.glassplay.app

shot() { sleep "${2:-2}"; adb exec-out screencap -p > "shots/$1.png"; }

# Taps the first element whose text or description is exactly $1.
tap() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  local xy
  xy=$(python3 - "$1" <<'PY'
import re, sys
want = sys.argv[1]
xml = open('/tmp/ui.xml', encoding='utf-8').read()
for node in re.finditer(r'<node [^>]*>', xml):
    n = node.group(0)
    t = re.search(r' text="([^"]*)"', n).group(1)
    d = re.search(r' content-desc="([^"]*)"', n).group(1)
    if want in (t, d):
        x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n).groups())
        print((x1 + x2) // 2, (y1 + y2) // 2)
        break
PY
)
  if [ -n "$xy" ]; then adb shell input tap $xy; else echo "not found: $1"; fi
}

swipe_up() { adb shell input swipe 540 1900 540 "${1:-700}" 400; }

adb install -r "$APK"
adb shell settings put system screen_off_timeout 1800000
adb shell am start -n $PKG/.MainActivity
shot home-loading 4
shot home 18
shot home-next 8
swipe_up 900; shot home-rows 3
swipe_up 500; shot home-rows-2 3
swipe_up 500; shot home-rows-3 3

# Back to the top and into a title.
adb shell am force-stop $PKG; adb shell am start -n $PKG/.MainActivity; sleep 16
tap "Details"; shot detail 8
swipe_up 900; shot detail-scrolled 3
tap "Streams"; shot streams 6
adb shell input keyevent KEYCODE_BACK; sleep 1
adb shell input keyevent KEYCODE_BACK; sleep 2

tap "Browse"; shot browse 8
tap "TV Shows"; shot browse-shows 8
tap "Franchises"; shot browse-franchises 6
tap "Search"; sleep 2; adb shell input text "batman"; shot search 8
adb shell input keyevent KEYCODE_BACK; sleep 1
tap "Downloads"; shot downloads 3
tap "Settings"; shot settings 3
tap "Add-ons"; shot addons 4
adb shell input keyevent KEYCODE_BACK; sleep 1

# A show's page.
tap "Browse"; sleep 2; tap "TV Shows"; sleep 6
adb shell input tap 200 1050; shot show 8
swipe_up 400; shot show-episodes 3
adb shell input keyevent KEYCODE_BACK; sleep 2

# Light theme.
tap "Settings"; sleep 2; tap "Light"; sleep 1; tap "Home"; shot home-light 10
tap "Settings"; sleep 2; tap "Dark"; sleep 1

# The player, with a public-domain test film.
adb root; sleep 3
adb shell am start -n $PKG/.player.PlayerActivity \
  --es url "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4" \
  --es metaId tt1254207 --es type movie --es name "Big Buck Bunny" \
  --es background "https://images.metahub.space/background/medium/tt1254207/img" \
  --es poster "https://images.metahub.space/poster/medium/tt1254207/img"
shot player-loading 2
shot player-playing 14
adb shell input tap 1200 540; shot player-controls 1
tap "Subtitles and audio"; shot player-tracks 2
adb shell input keyevent KEYCODE_BACK; sleep 1
ls -la shots
