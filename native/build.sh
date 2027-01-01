#!/data/data/com.termux/files/usr/bin/bash
# Builds out/native/lib/arm64-v8a/libvoice.so: the library tinyasr and its bridge to Java. Needs rust and clang from Termux.
set -euo pipefail
cd "$(dirname "$0")"
O=../out/native; mkdir -p $O/lib/arm64-v8a
CARGO_TARGET_DIR=$O/rust cargo build --release --offline --features c-api --manifest-path tinyasr/Cargo.toml
# Only Android's own libraries, 16 KB pages, and nothing visible but the calls from Java. The linker is called by itself because Termux's
# clang would add a path into Termux.
clang --target=aarch64-linux-android30 -O2 -Wall -fPIC -fvisibility=hidden -c -o $O/voice.o voice.c
ld.lld -shared -o $O/lib/arm64-v8a/libvoice.so $O/voice.o $O/rust/release/libtinyasr.a --exclude-libs ALL --gc-sections -s \
    -z max-page-size=16384 -z relro -z now --no-undefined --hash-style=both --eh-frame-hdr -soname libvoice.so -L/system/lib64 -lc -lm -ldl
llvm-readelf -d $O/lib/arm64-v8a/libvoice.so | grep -E 'NEEDED|RUNPATH|RPATH'
ls -l $O/lib/arm64-v8a/libvoice.so
