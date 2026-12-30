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
adb shell cmd notification allow_listener $P/$P.NoticeService; adb shell dumpsys deviceidle whitelist +$P
open --es lang $L --ei tab 13; sleep 3; down; down; down; snap ${L}_0
[ $L = en ] && {
  bottom() { open --ei tab 13; sleep 2; down; down; down; }
  adb shell appops set $P REQUEST_INSTALL_PACKAGES deny; tap "Install: Vacuum"; sleep 2; snap en_1
  adb shell appops set $P REQUEST_INSTALL_PACKAGES allow; bottom
  tap "Install: Vacuum"; sleep 8; snap en_2; adb shell input keyevent BACK; sleep 3; snap en_3
  tap "Install: Vacuum"; sleep 8; tap Install; sleep 8; snap en_4; bottom; snap en_5
  adb shell pm list packages | grep afrousapl > shots/en_where.txt
  tap "Open: Vacuum"; sleep 4; snap en_6; adb shell dumpsys activity activities | grep -m1 topResumedActivity >> shots/en_where.txt
  adb shell svc wifi disable; adb shell svc data disable; sleep 3; bottom; tap "Install: Polperro 30L"; sleep 4; snap en_7; adb shell svc wifi enable; adb shell svc data enable
}
adb exec-out run-as $P cat files/log.txt </dev/null | grep Untranslated | cut -c17- | sort | uniq -c > shots/${L}_untranslated.txt
timeout 20 adb exec-out run-as $P cat files/log.txt </dev/null | tail -90 > shots/${L}_applog.txt
adb logcat -d -b crash > shots/${L}_crash.txt
adb logcat -d | grep -iE "PackageInstaller|watch9" | tail -60 > shots/${L}_log.txt
