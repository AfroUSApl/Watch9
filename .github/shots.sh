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
open --ei tab 2; snap c0; adb shell input swipe 500 1700 500 700 400; sleep 1; snap c1; adb shell input swipe 500 1700 500 700 400; sleep 1; snap c2
tap "Next about $(date -d "$(date +%F) +16 days" "+%-d %B"), reminder 2 days before. Tap to change"; sleep 2; snap c3; adb shell input keyevent 4; sleep 1
adb shell am force-stop $P; open --ei tab 2 --ez camera true; sleep 4; snap c4; sleep 5; snap c5; sleep 8; snap c6
adb shell ls -l /sdcard/DCIM/Watch9 | tee shots/photos.txt; F=$(adb shell ls /sdcard/DCIM/Watch9 | head -1 | tr -d '\r'); adb pull /sdcard/DCIM/Watch9/$F shots/photo.jpg
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -90 > shots/applog.txt
adb logcat -d -b crash > shots/crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/log.txt
