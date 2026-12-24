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
open --es lang $L --ei tab 3 --ez pretend true; tap "Sunrise"; sleep 3; down; down; tap "$(k 'Send to watch')"; sleep 2; tap "$(k 'Send')"; sleep 5
open --es lang $L --ei tab 3; tap "$(k 'Download faces from GitHub')"; sleep 14; snap ${L}_0; tap "$(k 'Download')"; sleep 4
open --es lang $L --ei tab 4; down; snap ${L}_1; tap "$(k 'Storage')"; sleep 2; snap ${L}_2
tap "$(k 'Delete downloaded faces')"; sleep 1; snap ${L}_3; tap "$(k 'Delete')"; sleep 1; snap ${L}_4
tap "$(k 'Delete sent faces')"; sleep 1; snap ${L}_5; tap "$(k 'Cancel')"; sleep 1; tap "$(k 'Clear temporary files')"; sleep 1
tap "$(k 'Delete all faces in the app')"; sleep 1; snap ${L}_6; tap "$(k 'Delete')"; sleep 4; snap ${L}_7
adb exec-out run-as $P ls -R files/faces files/sent cache </dev/null > shots/${L}_ls.txt; tap "$(k 'Faces')"; sleep 1; snap ${L}_8
adb exec-out run-as $P cat files/log.txt </dev/null | grep Untranslated | cut -c17- | sort | uniq -c > shots/${L}_untranslated.txt
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -90 > shots/${L}_applog.txt
adb logcat -d -b crash > shots/${L}_crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/${L}_log.txt
