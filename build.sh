#!/data/data/com.termux/files/usr/bin/bash
# Builds PC-Keyboard.apk in Termux, or on Linux with "bash build.sh", without Gradle: needs aapt2, javac, d8, zipalign, apksigner and an android.jar.
#   build.sh          the app
#   build.sh debug    the same, but adb can look into the page (for the tests; do not keep it installed)
#   build.sh test     PC-Keyboard-Test.apk, fields that show which keys arrive
# ANDROID_JAR names the android.jar; otherwise it comes from the SDK at ANDROID_HOME. On Linux ANDROID_NDK_HOME is needed, too: see native/build.sh.
# KEYSTORE and KEYSTORE_PASSWORD name the key that signs; otherwise it is pckeyboard.keystore, made here if there is none.
set -euo pipefail
cd "$(dirname "$0")"
if [ -n "${ANDROID_JAR:-}" ]; then JAR=$ANDROID_JAR
elif [ -n "${ANDROID_HOME:-}" ]; then JAR=$ANDROID_HOME/platforms/android-37.2/android.jar
else JAR=~/PocketNT-build/sdk/android-37.2/android.jar; fi
[ -f "$JAR" ] || { echo "no android.jar at $JAR: set ANDROID_JAR or ANDROID_HOME" >&2; exit 1; }
KIND=${1:-app} S=. N=PC-Keyboard.apk LINK=()
case $KIND in
    app) ;;
    debug) N=PC-Keyboard-debug.apk LINK=(--debug-mode) ;;
    test) S=test N=PC-Keyboard-Test.apk ;;
    *) echo "build.sh [debug|test]" >&2; exit 1 ;;
esac
O=out/$KIND
rm -rf "$O"; mkdir -p "$O"/{classes,dex,gen}
RES=()
if [ -d $S/res ]; then aapt2 compile --dir $S/res -o "$O/res.zip"; RES=("$O/res.zip"); fi
aapt2 link -o "$O/base.apk" -I "$JAR" --manifest $S/AndroidManifest.xml --java "$O/gen" "${LINK[@]}" "${RES[@]}"
# shellcheck disable=SC2046
javac --release 17 -Xlint:all,-deprecation ${CI:+-Werror} -classpath "$JAR" -d "$O/classes" $(find $S/src "$O/gen" -name '*.java')
# shellcheck disable=SC2046
d8 --release --min-api 30 --lib "$JAR" --output "$O/dex" $(find "$O/classes" -name '*.class')
(cd "$O/dex" && zip -q -X ../base.apk classes.dex)
if [ $S = . ]; then
    # The speech library, unpacked in the APK: Android maps it from there. native/build.sh makes it, once.
    [ out/native/lib/arm64-v8a/libvoice.so -nt native/voice.c ] || bash native/build.sh
    mkdir -p "$O/more/assets"; cp LICENSE "$O/more/assets/LICENSE.txt"; cp native/tinyasr/LICENSE "$O/more/assets/tinyasr-LICENSE.txt"; cp -R out/native/lib "$O/more/"
    (cd "$O/more" && zip -q -X -0 -r ../base.apk lib assets)
fi
zipalign -f -P 16 4 "$O/base.apk" "$O/aligned.apk"
K=${KEYSTORE:-pckeyboard.keystore}
export KEYSTORE_PASSWORD=${KEYSTORE_PASSWORD:-pckeyboard}
# The key stays here, outside git. Without it Android does not accept an update of the installed app.
[ -f "$K" ] || keytool -genkeypair -keystore "$K" -storepass:env KEYSTORE_PASSWORD -alias pckeyboard -keyalg RSA -keysize 3072 -validity 20000 \
    -dname "CN=PC Keyboard" 2>/dev/null
apksigner sign --ks "$K" --ks-pass env:KEYSTORE_PASSWORD --out "$N" "$O/aligned.apk"
apksigner verify "$N" && ls -l "$N"
