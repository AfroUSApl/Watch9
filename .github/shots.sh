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
open --ei tab 3; snap f0
open --ei tab 3 --es online "''"; sleep 6; snap f1
open --ei tab 3 --es online Faces; sleep 12; snap f2; tap "Download"; sleep 4; snap f3; tap "Use"; sleep 4; snap f4
adb shell input keyevent 4; sleep 1; adb shell input swipe 500 1800 500 600 300; sleep 5; snap f5; adb shell input keyevent 4; sleep 2; snap f6
open --ei tab 3 --es online .github/test_faces; sleep 6; snap f7
open --ei tab 3 --es online faces; sleep 5; adb shell cmd uimode night yes; sleep 5; snap f8; adb shell cmd uimode night no
adb shell svc wifi disable; adb shell svc data disable; sleep 3; open --ei tab 3 --es online Faces; sleep 5; snap f9; adb shell svc wifi enable; adb shell svc data enable
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -60 > shots/applog.txt
adb logcat -d -b crash > shots/crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/log.txt
