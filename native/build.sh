#!/data/data/com.termux/files/usr/bin/bash
# Builds out/native/lib/arm64-v8a/libvoice.so: the library tinyasr and its bridge to Java. In Termux it needs rust and clang; on Linux rustup
# and the Android NDK at ANDROID_NDK_HOME.
set -euo pipefail
cd "$(dirname "$0")"
O=../out/native; mkdir -p $O/lib/arm64-v8a
CARGO=(cargo build --release --offline --features c-api --manifest-path tinyasr/Cargo.toml)
COMPILE=(-O2 -Wall -fPIC -fvisibility=hidden -c -o "$O/voice.o" voice.c)
# Only Android's own libraries, 16 KB pages, and nothing visible but the calls from Java.
LINK=(--exclude-libs ALL --gc-sections -s -z max-page-size=16384 -z relro -z now --no-undefined --hash-style=both)
if [ -n "${ANDROID_NDK_HOME:-}" ]; then
    BIN=$(echo "$ANDROID_NDK_HOME"/toolchains/llvm/prebuilt/*/bin)
    READELF=$BIN/llvm-readelf
    CARGO_TARGET_DIR=$O/rust "${CARGO[@]}" --target aarch64-linux-android
    "$BIN/aarch64-linux-android30-clang" "${COMPILE[@]}"
    # The NDK's clang adds the unwinder that Rust needs.
    "$BIN/aarch64-linux-android30-clang" -shared -o $O/lib/arm64-v8a/libvoice.so $O/voice.o \
        $O/rust/aarch64-linux-android/release/libtinyasr.a "${LINK[@]/#/-Wl,}" -Wl,-soname,libvoice.so -lm -ldl
else
    READELF=llvm-readelf
    CARGO_TARGET_DIR=$O/rust "${CARGO[@]}"
    clang --target=aarch64-linux-android30 "${COMPILE[@]}"
    # The linker is called by itself because Termux's clang would add a path into Termux.
    ld.lld -shared -o $O/lib/arm64-v8a/libvoice.so $O/voice.o $O/rust/release/libtinyasr.a "${LINK[@]}" --eh-frame-hdr \
        -soname libvoice.so -L/system/lib64 -lc -lm -ldl
fi
"$READELF" -d $O/lib/arm64-v8a/libvoice.so | grep -E 'NEEDED|RUNPATH|RPATH'
ls -l $O/lib/arm64-v8a/libvoice.so
