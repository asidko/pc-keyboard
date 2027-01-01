#!/data/data/com.termux/files/usr/bin/bash
# Installs an APK (PC-Keyboard.apk if none is named) over adb. Android falls back to another keyboard while ours is replaced, so if ours was in use,
# it is chosen again. With more than one device, put the serial number of the right one into $TMPDIR/serial.
set -euo pipefail
cd "$(dirname "$0")"
A=(adb)
[ ! -f "${TMPDIR:-/tmp}/serial" ] || A+=(-s "$(cat "${TMPDIR:-/tmp}/serial")")
IME=org.pckeyboard.ime/.KeyboardService
before=$("${A[@]}" shell settings get secure default_input_method | tr -d '\r')
"${A[@]}" install -r "${1:-PC-Keyboard.apk}" | grep -E 'Success|Fail'
if [ "$before" = "$IME" ]; then
    sleep 1
    "${A[@]}" shell "ime enable $IME >/dev/null; ime set $IME"
fi
