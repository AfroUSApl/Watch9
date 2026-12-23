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
adb shell settings put global sysui_demo_allowed 1; D="adb shell am broadcast -a com.android.systemui.demo -e command"; $D enter; $D clock -e hhmm 1009; $D battery -e level 100 -e plugged false; $D network -e wifi show -e level 4 -e fully true; $D network -e mobile hide; $D notifications -e visible false
open --ei tab 0; snap r_home; open --ei tab 1; snap r_health
open --ei tab 2; adb shell input swipe 500 1500 500 1010 600; sleep 1; snap r_watch
open --ei tab 3 --es online "''"; sleep 8; snap r_online; adb shell am force-stop $P
open --ei tab 3; tap "Add ready-made moving faces"; sleep 6; adb shell am force-stop $P
adb shell am start -W -n $P/.MainActivity --ei tab 3; sleep 3; for q in 1 2 3; do adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -q "text=\"Snowy cottage\"" && break; adb shell input swipe 500 1500 500 1000 400; sleep 1; done; snap r_faces; tap "Snowy cottage"; sleep 3
tap "Moving on the watch"; sleep 1; adb shell input swipe 500 1700 500 900 300; sleep 1; tap "My own layout, with live steps and more"; sleep 4; adb shell input swipe 500 900 500 2000 300; sleep 1; snap r_layout
adb shell input swipe 500 1700 500 900 300; sleep 1; tap "Analog clock hands (new, please test)"; sleep 4; adb shell input swipe 500 900 500 2000 300; sleep 1; snap r_analog
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -90 > shots/applog.txt
adb logcat -d -b crash > shots/crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/log.txt
