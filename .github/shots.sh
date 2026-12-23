set -x
P=com.afrousapl.watch9
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
mkdir -p shots
snap() { adb shell screencap -p /sdcard/s.png; adb pull /sdcard/s.png shots/$1.png; }
open() { adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity --ez demo true "$@"; sleep 3; }
tap() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml shots/u.xml >/dev/null; set -- $(python3 -c "
import re,sys
for m in re.finditer(r'text=\"([^\"]*)\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]', open('shots/u.xml').read()):
    if m[1].lower()=='$1'.lower(): print((int(m[2])+int(m[4]))//2,(int(m[3])+int(m[5]))//2); break
"); adb shell input tap $1 $2; }
adb shell cmd uimode night no
open --ei tab 3 --es online "''" --ei from 1; sleep 7
for q in 1 2 3 4 5 6; do adb shell input swipe 500 1800 500 400 120; done; sleep 6; snap g0; tap "Download"; sleep 5; snap g1; tap "Use"; sleep 4; snap g2
adb shell input swipe 500 1500 500 900 300; sleep 1; tap "My own layout, with live steps and more"; sleep 1; adb shell input swipe 500 900 500 1900 300; sleep 1; snap g3
open --ei tab 3 --es online "''" --ei from 9; sleep 9; snap g4
open --ei tab 3 --es online "''"; sleep 8; snap g5
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -60 > shots/applog.txt
adb logcat -d -b crash > shots/crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/log.txt
