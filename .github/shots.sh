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
L=${1:-en}
# a text of this language, by its English key
w() { sed -n "s/^$1 => //p" app/src/main/assets/lang/$L.txt | head -1; }
k() { v=$(w "$1"); echo "${v:-$1}"; }
k() { v=$(sed -n "s/^$1 => //p" app/src/main/assets/lang/$L.txt 2>/dev/null | head -1); echo "${v:-$1}"; }
k() { v=$(sed -n "s/^$1 => //p" app/src/main/assets/lang/$L.txt 2>/dev/null | head -1); echo "${v:-$1}"; }
open --es lang $L --ei tab 0; tap "$(k 'No thanks')"
for x in BLUETOOTH_SCAN BLUETOOTH_CONNECT POST_NOTIFICATIONS CAMERA ANSWER_PHONE_CALLS; do adb shell pm revoke $P android.permission.$x; done
open --es lang $L --ei tab 4; sleep 1; snap ${L}_0
open --es lang $L --ei tab 16; sleep 1; snap ${L}_1; down; snap ${L}_2; down; down; snap ${L}_3
where() { echo "$1: $(adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity')" >> shots/${L}_where.txt; }
press() { up; adb shell uiautomator dump /sdcard/u.xml >/dev/null; for q in 1 2 3 4; do adb shell cat /sdcard/u.xml | grep -q "content-desc=\"$1\"" && break; adb shell input swipe 500 1500 500 1000 400; sleep 1; adb shell uiautomator dump /sdcard/u.xml >/dev/null; done; tap "$1"; sleep 3; where "$1"; }
[ $L = en ] && {
  for n in "Allow: Nearby devices" "Turn on: Bluetooth" "Allow: Reading notifications" "Allow: Running in the background" "Allow: Showing notifications" "Allow: Phone calls" "Allow: Camera" "Allow: Installing updates"; do press "$n"; snap en_go_$((++c)); adb shell am force-stop com.android.settings; open --ei tab 16; done
  for x in BLUETOOTH_SCAN BLUETOOTH_CONNECT POST_NOTIFICATIONS CAMERA ANSWER_PHONE_CALLS; do adb shell pm grant $P android.permission.$x; done
  adb shell svc bluetooth enable; adb shell dumpsys deviceidle whitelist +$P; adb shell cmd notification allow_listener $P/$P.NoticeService; adb shell appops set $P REQUEST_INSTALL_PACKAGES allow
  sleep 3; open --ei tab 16; snap en_ok1; down; snap en_ok2; open --ei tab 4; snap en_ok3
  adb shell pm revoke $P android.permission.CAMERA; adb shell pm set-permission-flags $P android.permission.CAMERA user-fixed; open --ei tab 16; press "Allow: Camera"; snap en_fixed
}
adb exec-out run-as $P cat files/log.txt </dev/null | grep Untranslated | cut -c17- | sort | uniq -c > shots/${L}_untranslated.txt
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -90 > shots/${L}_applog.txt
adb logcat -d -b crash > shots/${L}_crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/${L}_log.txt
