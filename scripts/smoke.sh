#!/usr/bin/env bash
# Installs the debug APK on a running emulator, plays a little and saves screenshots.
set -x
OUT=smoke
PKG=com.kitchenbuilder.cooking
mkdir -p "$OUT"
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -c
adb shell am start -n $PKG/.MainActivity
sleep 15
# On a fresh install the consent form may cover the home screen.
adb exec-out screencap -p > "$OUT/0-first-launch.png"
adb shell input keyevent 4
sleep 2

tap_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null
  adb pull /sdcard/ui.xml "$OUT/ui.xml" >/dev/null
  b=$(grep -o "text=\"$1[^\"]*\"[^>]*bounds=\"\[[0-9]*,[0-9]*\]\[[0-9]*,[0-9]*\]\"" "$OUT/ui.xml" | head -1 | grep -o 'bounds="[^"]*"' | grep -o '[0-9]*' | tr '\n' ' ')
  set -- $b
  [ -n "$4" ] && adb shell input tap $(( ($1 + $3) / 2 )) $(( ($2 + $4) / 2 ))
}

# Day 1, played by taps.
adb shell am force-stop $PKG
adb logcat -c
adb shell am start -n $PKG/.MainActivity --ei debug_day 1
sleep 8
adb exec-out screencap -p > "$OUT/2-day1.png"

# Debug builds draw nothing special; tap where the grill sits on day 1 (cell 1,1 of a 5x4 grid).
# The game logs the grid geometry so the script can find cells.
G=$(adb logcat -d -s KitchenGeom | grep -o 'geom [0-9.]* [0-9.]* [0-9.]* [0-9.]*' | tail -1)
set -- $G
CELL=$2; GX=$3; GY=$4
tapc() { adb shell input tap $(printf '%.0f' "$(echo "$GX + ($1 + 0.5) * $CELL" | bc -l)") $(printf '%.0f' "$(echo "$GY + ($2 + 0.5) * $CELL" | bc -l)"); }
if [ -n "$CELL" ]; then
  sleep 2
  # Toast the bread and grill the patty, pick both up, plate them, take the burger.
  tapc 3 1; tapc 1 1; sleep 3
  adb exec-out screencap -p > "$OUT/3-cooking.png"
  sleep 3
  tapc 1 1; tapc 3 1; sleep 4
  adb exec-out screencap -p > "$OUT/4-carrying.png"
  tapc 2 1; sleep 2; tapc 2 1; sleep 2
  adb exec-out screencap -p > "$OUT/4-burger.png"
  # Serve: tap the counter above the walkway.
  for x in 0 1 3 4; do adb shell input tap $(printf '%.0f' "$(echo "$GX + ($x + 0.5) * $CELL" | bc -l)") $(printf '%.0f' "$(echo "$GY - 0.9 * $CELL" | bc -l)"); sleep 1; done
  sleep 2
  adb exec-out screencap -p > "$OUT/5-served.png"
fi
sleep 50
adb exec-out screencap -p > "$OUT/6-results.png"

# Day 3: the kitchen editor. Drag the fryer from (4,3) up to (4,1).
adb shell am force-stop $PKG
adb logcat -c
adb shell am start -n $PKG/.MainActivity --ei debug_day 3
sleep 8
G=$(adb logcat -d -s KitchenGeom | grep -o 'geom [0-9.]* [0-9.]* [0-9.]* [0-9.]*' | tail -1)
set -- $G
CELL=$2; GX=$3; GY=$4
adb exec-out screencap -p > "$OUT/7-editor.png"
if [ -n "$CELL" ]; then
  px() { printf '%.0f' "$(echo "$GX + ($1 + 0.5) * $CELL" | bc -l)"; }
  py() { printf '%.0f' "$(echo "$GY + ($1 + 0.5) * $CELL" | bc -l)"; }
  adb shell input swipe $(px 4) $(py 3) $(px 4) $(py 1) 900
  sleep 2
  adb exec-out screencap -p > "$OUT/8-moved.png"
fi
tap_text "Start"
sleep 14
adb exec-out screencap -p > "$OUT/9-day3.png"

# A later restaurant.
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity --ei debug_day 21
sleep 8
tap_text "Start"
sleep 12
adb exec-out screencap -p > "$OUT/10-pizza.png"

# Sushi bar and steakhouse.
for D in 41 81; do
  adb shell am force-stop $PKG
  adb shell am start -n $PKG/.MainActivity --ei debug_day $D
  sleep 8
  tap_text "Start"
  sleep 14
  adb exec-out screencap -p > "$OUT/11-day$D.png"
done

# Home screen, once the consent question is settled.
adb shell am force-stop $PKG
adb shell am start -n $PKG/.MainActivity
sleep 8
adb exec-out screencap -p > "$OUT/1-home.png"

adb logcat -d > "$OUT/logcat.txt"
if grep -q "FATAL EXCEPTION" "$OUT/logcat.txt"; then
  grep -A30 "FATAL EXCEPTION" "$OUT/logcat.txt"
  exit 1
fi
exit 0
