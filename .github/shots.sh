set -x
P=com.afrousapl.watch9
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
mkdir -p shots
snap() { adb shell screencap -p /sdcard/s.png; adb pull /sdcard/s.png shots/$1.png; }
open() { adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity --ez demo true "$@"; sleep 3; }
for m in no yes; do
  adb shell cmd uimode night $m; sleep 2
  for t in 0 1 2 3 4; do open --ei tab $t; snap tab$t-$m; done
done
adb shell cmd uimode night no; sleep 2
open --ei tab 0; adb shell input swipe 500 1500 500 500 300; sleep 1; snap tab0-scrolled
open --ei tab 1 --ez week true; snap week
open --ei tab 1; adb shell input swipe 500 1600 500 400 300; sleep 1; snap tab1-scrolled
open --ei tab 2; adb shell input swipe 500 1500 500 500 300; sleep 1; snap tab2-scrolled
open --ei tab 3; adb shell input tap 280 900; sleep 3; snap face
adb shell uiautomator dump /sdcard/u.xml; adb pull /sdcard/u.xml shots/
adb logcat -d -b crash > shots/crash.txt
