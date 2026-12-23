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
adb push .github/test_native.bin /data/local/tmp/n.bin; adb shell chmod 644 /data/local/tmp/n.bin
adb shell run-as $P mkdir -p files; adb shell run-as $P cp /data/local/tmp/n.bin files/n.bin
open --ei tab 3 --es bin /data/data/$P/files/n.bin; sleep 2; snap faces; tap "Own face"; sleep 3; snap native; sleep 1; snap native2; tap "Send to watch"; sleep 1; snap native3
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -30 > shots/applog.txt
adb logcat -d -b crash > shots/crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/log.txt
