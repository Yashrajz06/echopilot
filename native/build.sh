#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to an Android NDK r27d installation}"
target="${CARGO_TARGET_DIR:-target}"
if [[ "${1:-}" != "--link-only" ]]; then
    cargo build --release --locked --offline --features c-api --target aarch64-linux-android --target x86_64-linux-android
fi
for arch in aarch64 x86_64; do
    abi="$arch"
    if [[ "$arch" == aarch64 ]]; then abi=arm64-v8a; fi
    dest="../app/src/main/jniLibs/$abi"
    mkdir -p "$dest"
    "$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin/${arch}-linux-android31-clang" \
        -shared -fPIC -O2 -Iinclude pilot.c "$target/$arch-linux-android/release/libtinyasr.a" \
        -Wl,--no-undefined,-z,max-page-size=16384,--exclude-libs,ALL,-s -ldl -lm -llog -o "$dest/libpilot_asr.so"
done
