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
"); adb shell input tap $1 $2; }
adb shell cmd uimode night no
adb shell settings put global sysui_demo_allowed 1; D="adb shell am broadcast -a com.android.systemui.demo -e command"; $D enter; $D clock -e hhmm 1009; $D battery -e level 100 -e plugged false; $D network -e wifi show -e level 4 -e fully true; $D network -e mobile hide; $D notifications -e visible false
down() { adb shell input swipe 500 1800 500 600 300; sleep 1; }; up() { for q in 1 2 3; do adb shell input swipe 500 1000 500 1900 150; done; sleep 1; }
open --ei tab 4; snap r0; down; snap r1; up; tap "Notifications"; sleep 2; snap r2; adb shell input keyevent 4; sleep 1; tap "Calls"; sleep 2; snap r3; adb shell input tap 70 200; sleep 1
down; tap "Theme"; sleep 2; snap r4; tap "Purple"; sleep 3; snap r5; tap "Dark"; sleep 3; snap r6; adb shell input tap 540 2190; sleep 1; snap r7; tap "About the watch"; sleep 1; snap r8; adb shell input keyevent 4; adb shell input tap 146 2190; sleep 1; snap r9
open --ei tab 11; snap r10; tap "Pink"; sleep 3; tap "Light"; sleep 3; snap r11; adb shell input tap 780 2190; sleep 1; snap r12
adb shell cmd uimode night yes; sleep 2; open --ei tab 0; snap r13; adb shell cmd uimode night no; sleep 1
open --ei tab 11; tap "Orange"; sleep 3; tap "Same as phone"; sleep 3; snap r14; open --ei tab 12; snap r15; tap "Back up"; sleep 4; snap r16; adb shell input keyevent 4; sleep 1; open --ei tab 13; snap r17; tap "Open log"; sleep 2; snap r18
open --ei tab 11; tap "Blue"; sleep 3; open --ei tab 2; tap "Reminders"; sleep 2; snap r19
open --ei tab 3 --ez pretend true; tap "Sunrise"; sleep 3; snap r20; down; down; tap "Send to watch"; sleep 2; tap "Send"; sleep 6
open --ei tab 3 --ez pretend true --ez backuptest true; sleep 6
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -90 > shots/applog.txt
adb logcat -d -b crash > shots/crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/log.txt
