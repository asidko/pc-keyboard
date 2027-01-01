#!/usr/bin/env bash
# Checks a built APK: check-apk.sh APK [VERSION]
set -euo pipefail
LIB=out/native/lib/arm64-v8a/libvoice.so
apksigner verify --print-certs "$1"
zipalign -c -P 16 4 "$1"
INFO=$(aapt2 dump badging "$1")
head -1 <<< "$INFO"
grep -q "native-code: 'arm64-v8a'" <<< "$INFO"
[ -z "${2:-}" ] || grep -qF "versionName='$2'" <<< "$INFO" || { echo "versionName in AndroidManifest.xml is not $2" >&2; exit 1; }
if grep -q application-debuggable <<< "$INFO"; then echo "debug build" >&2; exit 1; fi
# No path of the computer that built it, and the calls from Java are there.
DYNAMIC=$(readelf -d "$LIB"); SYMBOLS=$(readelf --dyn-syms -W "$LIB")
if grep -qE 'RPATH|RUNPATH' <<< "$DYNAMIC"; then echo "RUNPATH in $LIB" >&2; exit 1; fi
grep -q Java_org_pckeyboard_ime_Voice_load <<< "$SYMBOLS"
echo "$1 is fine"
