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
adb shell appops set $P REQUEST_INSTALL_PACKAGES allow
ver() { adb shell dumpsys package $P | grep -m1 versionCode; adb shell dumpsys package $P | grep -m1 installerPackageName; }
open --ei tab 4; adb shell am force-stop $P; for n in 90 91; do adb push new$n.apk /data/local/tmp/; adb shell "cat /data/local/tmp/new$n.apk | run-as $P sh -c 'mkdir -p files; cat > files/new$n.apk'"; done; adb shell run-as $P ls -l files | tee shots/ls.txt
{ echo "start"; ver; } > shots/up.txt
open --ei tab 4 --ez ask true --es selfupdate /data/data/$P/files/new90.apk; sleep 3; snap h0
adb shell input tap 540 250; sleep 33; snap h1; { echo "question dismissed, 33 s later"; ver; } >> shots/up.txt
tap "Try again"; sleep 6; snap h2; tap "Update"; sleep 8; snap h3; { echo "Try again, then Update"; ver; } >> shots/up.txt
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -90 > shots/applog.txt
adb logcat -d -b crash > shots/crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/log.txt
