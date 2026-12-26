P=com.afrousapl.watch9reader
adb install -r app/build/outputs/apk/debug/app-debug.apk
s() { adb exec-out screencap -p > out/$1.png; }
o() { adb shell am force-stop $P; adb shell am start -W -n $P/.MainActivity "$@"; sleep 3; }
o; s a; adb shell input tap 540 860; sleep 2; s b
o --ei demo 2; s c; o --ei demo 1; s d
adb shell cmd uimode night yes; o --ei demo 2; s e
adb logcat -d -b crash > out/crash.txt
