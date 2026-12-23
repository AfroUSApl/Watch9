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
open --ei tab 3; tap "Add ready-made moving faces"; sleep 6; snap faces
# FaceActivity is not exported, so the clips are handed over through the main screen
for k in gif mp4; do adb push .github/test.$k /data/local/tmp/t.$k; adb shell chmod 644 /data/local/tmp/t.$k; adb shell run-as $P cp /data/local/tmp/t.$k files/t.$k; done
for k in gif mp4; do open --ei tab 3 --es clip file:///data/data/$P/files/t.$k; sleep 5; snap $k; sleep 1; snap $k-2; done
tap "Length: 1.0 s. Tap to change"; sleep 3; snap mp4-long
adb logcat -d -b crash > shots/crash.txt
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -30 > shots/applog.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/log.txt
