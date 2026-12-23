set -x
P=com.afrousapl.watch9
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
mkdir -p shots
snap() { adb shell screencap -p /sdcard/s.png; adb pull /sdcard/s.png shots/$1.png; }
open() { adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity --ez demo true "$@"; sleep 3; }
tap() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml shots/u.xml >/dev/null; set -- $(python3 -c "
import re,sys
for m in re.finditer(r'text=\"([^\"]*)\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]', open('shots/u.xml').read()):
    if m[1].lower()=='$1'.lower() and m[4]!='0': print((int(m[2])+int(m[4]))//2,(int(m[3])+int(m[5]))//2); break
else:
    m=re.search(r'content-desc=\"'+re.escape('$1')+r'\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]', open('shots/u.xml').read())
    if m: print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2)
"); adb shell input tap $1 $2; }
adb shell cmd uimode night no
adb shell settings put global sysui_demo_allowed 1; D="adb shell am broadcast -a com.android.systemui.demo -e command"; $D enter; $D clock -e hhmm 1009; $D battery -e level 100 -e plugged false; $D network -e wifi show -e level 4 -e fully true; $D network -e mobile hide; $D notifications -e visible false
down() { adb shell input swipe 500 1800 500 600 300; sleep 1; }; up() { for q in 1 2 3; do adb shell input swipe 500 1000 500 1900 150; done; sleep 1; }
open --ei tab 3 --ez pretend true; tap "Sunrise"; sleep 3; snap r0; adb shell input swipe 500 1700 500 1100 300; sleep 1; tap "Analog clock hands"; sleep 5; snap r1
adb shell input swipe 500 1500 500 1000 300; sleep 1; tap "Colour of text and numbers #D9F23C"; sleep 1; tap "Colour of hands and marks #FF5FA2"; sleep 1; snap r2; up; snap r3; down; down; down; snap r4; tap "Send to watch"; sleep 2; tap "Send"; sleep 10; adb shell input keyevent 4; sleep 2; tap "Sent faces: send one again"; sleep 3; snap r5; tap "Edit"; sleep 5; snap r6; adb shell input swipe 500 1700 500 700 300; sleep 1; snap r7
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -90 > shots/applog.txt
adb logcat -d -b crash > shots/crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/log.txt
