#!/usr/bin/env bash
# Runs inside the CI emulator: installs the release APK, visits each tab, then runs device tests.
set -x
mkdir -p reports
status=0
adb install -r app/build/outputs/apk/release/app-release.apk || exit 1
adb shell pm grant ir.noor.audio android.permission.POST_NOTIFICATIONS
adb logcat -c
adb shell am start -W -n ir.noor.audio/.MainActivity
sleep 12
read -r W H <<<"$(adb shell wm size | tail -1 | awk '{print $NF}' | tr 'x' ' ' | tr -d '\r')"
Y=$((H - 220))
shot() { adb exec-out screencap -p > "reports/$1.png"; }
shot 1-player
adb shell input tap $((W / 2)) $Y; sleep 8; shot 2-world
adb shell input tap $((W / 6)) $Y; sleep 4; shot 3-downloads
adb shell pidof ir.noor.audio || { echo "APP NOT RUNNING"; status=1; }
adb logcat -d -b crash > reports/crash.txt
if grep -q "ir.noor.audio" reports/crash.txt; then cat reports/crash.txt; status=1; fi
gradle --no-daemon :app:connectedDebugAndroidTest 2>&1 | tee reports/device-test.log
[ "${PIPESTATUS[0]}" -eq 0 ] || { status=1; adb logcat -d | grep -E "AndroidRuntime|noor|TestRunner" | tail -200 > reports/logcat.txt; cat reports/logcat.txt; }
exit $status
