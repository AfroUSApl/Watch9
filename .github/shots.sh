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
adb shell appops set $P REQUEST_INSTALL_PACKAGES deny
open --ei tab 4 --ez update true; sleep 9; snap u1-offer
tap "Download and install"; sleep 1; snap u2-permission
adb shell appops set $P REQUEST_INSTALL_PACKAGES allow
open --ei tab 4 --ez update true; sleep 9; tap "Download and install"
for i in 1 2 3 4 5; do snap u3-run$i; done; sleep 4; snap u4-confirm
tap "Update"; sleep 6; snap u5-result
open --ei tab 3; snap faces; adb shell input swipe 500 1700 500 900 300; sleep 1; tap "Meadow"; sleep 3; snap frame
adb shell svc wifi disable; adb shell svc data disable; sleep 3
open --ei tab 4 --ez update true; sleep 4; snap u6-offline
adb logcat -d -b crash > shots/crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/log.txt
