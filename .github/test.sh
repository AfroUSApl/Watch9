P=com.afrousapl.watch9reader
adb install -r app/build/outputs/apk/debug/app-debug.apk
s() { adb exec-out screencap -p > out/$1.png; }
o() { adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity "$@"; sleep 3; }
t() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml u.xml >/dev/null; adb shell input tap $(python3 -c "
import re
m=re.search(r'text=\"$1\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]',open('u.xml').read()); print((int(m[1])+int(m[3]))//2,(int(m[2])+int(m[4]))//2)"); }
o; t "Find my watch"; sleep 3; s a; t "Allow"; sleep 4; s b
o --ei demo 2; s c; o --ei demo 1; s d
adb shell cmd uimode night yes; o --ei demo 2; s e
adb logcat -d -b crash > out/crash.txt
