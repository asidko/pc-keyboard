#!/usr/bin/env bash
# Checks a built APK: check-apk.sh APK [TAG]
set -euo pipefail
RELEASE_KEY=2d54cbff1b490d1f1cdffc3fa5a21bb96cc06feb4749c84de0cd7dd4de0e9bed
fail() { echo "::error::$1"; exit 1; }
sha256sum "$1"
CERTIFICATE=$(apksigner verify --print-certs "$1" | sed -n 's/.*certificate SHA-256 digest: //p' | sort -u)
echo "signed by $CERTIFICATE"
zipalign -c -P 16 4 "$1"
INFO=$(aapt2 dump badging "$1")
head -1 <<< "$INFO"
grep -q "native-code: 'arm64-v8a'" <<< "$INFO" || fail "$1 is not for arm64-v8a only"
if grep -q application-debuggable <<< "$INFO"; then fail "$1 is a debug build"; fi
if [ -n "${2:-}" ]; then
    VERSION=$(sed -n "s/^package: .* versionName='\([^']*\)'.*/\1/p" <<< "$INFO")
    [ "v$VERSION" = "$2" ] || fail "The tag is $2, but versionName in AndroidManifest.xml is $VERSION"
    [ "$CERTIFICATE" = "$RELEASE_KEY" ] || fail "$1 is signed by $CERTIFICATE, not by the release key $RELEASE_KEY: it would not install as an update"
fi
# No path of the computer that built it, and the calls from Java are there.
LIB=$(mktemp); trap 'rm -f "$LIB"' EXIT; unzip -p "$1" lib/arm64-v8a/libvoice.so > "$LIB"
DYNAMIC=$(readelf -d "$LIB"); SYMBOLS=$(readelf --dyn-syms -W "$LIB")
if grep -qE 'RPATH|RUNPATH' <<< "$DYNAMIC"; then fail "RUNPATH in libvoice.so"; fi
grep -q Java_org_pckeyboard_ime_Voice_load <<< "$SYMBOLS" || fail "libvoice.so lacks the calls from Java"
echo "$1 is fine"
