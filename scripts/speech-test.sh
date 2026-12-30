#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
base=$PWD
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
: "${JAVA_HOME:?Set JAVA_HOME to a JDK 17 installation}"
host=$(rustc -vV | awk '/^host:/ {print $2}')
target=${CARGO_TARGET_DIR:-"$work/target"}
cargo build --locked --offline --manifest-path native/Cargo.toml --release --features c-api --target-dir "$target" --target "$host"
cc -fPIC -shared -O2 -Inative/include -I"$JAVA_HOME/include" -I"$JAVA_HOME/include/linux" native/pilot.c "$target/$host/release/libtinyasr.a" -ldl -lm -lpthread -o "$work/libpilot_asr.so"
javac -encoding UTF-8 -d "$work" scripts/speech/TinySpeech.java
unzip -qj app/build/outputs/apk/debug/app-debug.apk 'assets/*.tzf' 'assets/silero_vad.onnx' -d "$work"
cd "$work"
java -cp . dev.echopilot.TinySpeech "$work/libpilot_asr.so" "$base/app/src/androidTest/assets"
if [[ "${1:-}" == "--integration" ]]; then
    cd "$base"
    ./gradlew -PspeechLibraryDir="$work" testDebugUnitTest
fi
