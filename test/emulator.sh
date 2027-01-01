#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
PICTURES=out/pictures
mkdir -p "$PICTURES"
suite=() release=0
[ $# -gt 0 ] || set -- typing fields landscape release
for part; do
    if [ "$part" = release ]; then release=1; else suite+=("$part"); fi
done
TMPDIR=$(mktemp -d)
export TMPDIR
adb get-serialno > "$TMPDIR/serial"
adb logcat -G 16M
adb shell 'settings put global hide_error_dialogs 1; settings put global heads_up_notifications_enabled 0; cmd uimode night yes; cmd uimode night no; svc power stayon true' || true
for app in apps.nexuslauncher gms googlequicksearchbox apps.wellbeing; do adb shell pm disable-user --user 0 "com.google.android.$app" || true; done
echo "API $(adb shell getprop ro.build.version.sdk), $(adb shell getprop ro.product.cpu.abilist), $(adb shell dumpsys webviewupdate | grep -o 'Current WebView package.*')"
adb install PC-Keyboard-debug.apk
adb install PC-Keyboard-Test.apk
for _ in 1 2 3 4 5; do
    frozen=$(adb shell dumpsys window | sed -n 's/.*mCurrentFocus=.*Application Not Responding: \(.*\)}.*/\1/p' | tail -1)
    if [ -n "$frozen" ]; then echo "closing $frozen"; adb shell am force-stop "$frozen"; fi
    sleep 1
done
failed=0
if [ ${#suite[@]} -gt 0 ]; then python3 test/run.py "$PICTURES" "${suite[@]}" || failed=1; fi
if [ $release = 1 ]; then python3 test/release.py PC-Keyboard.apk "$PICTURES" || failed=1; fi
if [ $failed = 1 ]; then
    adb exec-out screencap -p > "$PICTURES/failed.png" || true
    adb logcat -d > "$PICTURES/logcat.txt" || true
fi
exit $failed
