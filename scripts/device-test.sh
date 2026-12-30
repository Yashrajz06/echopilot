#!/usr/bin/env bash
set -euo pipefail
base=$(cd "$(dirname "$0")/.." && pwd)
app="$base/app/build/outputs/apk/debug/app-debug.apk"
tester="$base/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
case "${1:-}" in
    "") (cd "$base" && ./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest) ;;
    --built) ;;
    --packaged)
        app=${2:?Provide the path to EchoPilot-v0.2-Device.apk}
        tester=${3:?Provide the matching path to EchoPilot-tests.apk}
        # Prevent accidental installation of the earlier pair under a different key.
        if command -v sha256sum >/dev/null; then
            checksum=(sha256sum)
        else
            checksum=(shasum -a 256)
        fi
        check_apk() {
            local digest expected
            digest=$("${checksum[@]}" < "$1" | awk '{print $1}')
            expected=$(awk -v name="$2" '$2 == name {print $1}' "$base/docs/device.sha256")
            if [[ -z "$expected" || "$digest" != "$expected" ]]; then
                echo "The APK does not match the packaged test pair: $1" >&2
                exit 1
            fi
        }
        check_apk "$app" EchoPilot-v0.2-Device.apk
        check_apk "$tester" EchoPilot-tests.apk
        ;;
    *) echo "Usage: $0 [--built | --packaged app.apk tests.apk]" >&2; exit 2 ;;
esac
adb="${ANDROID_HOME:+$ANDROID_HOME/platform-tools/}adb"
"$adb" get-state
# Wait until credential-protected app preferences are available after a reboot.
user_id=$("$adb" shell am get-current-user | tr -d '\r')
for attempt in {1..30}; do
    state=$("$adb" shell am get-started-user-state "$user_id" | tr -d '\r')
    if [[ "$state" == "RUNNING_UNLOCKED" ]]; then break; fi
    if [[ "$state" != "BOOTING" && "$state" != "RUNNING_LOCKED" && "$state" != "RUNNING_UNLOCKING" ]]; then
        echo "This Android image does not report boot state. Check that the test device is unlocked."
        break
    fi
    echo "Waiting for Android to finish booting and unlock the test profile ($state)."
    if [[ "$attempt" == 30 ]]; then exit 1; fi
    sleep 5
done
"$adb" install --no-streaming -r -t "$app"
"$adb" install --no-streaming -r -t "$tester"
log=$(mktemp)
trap 'rm -f "$log"' EXIT
"$adb" shell am instrument -w dev.echopilot.next.test/dev.echopilot.SmokeRunner | tee "$log"
if ! grep -Fq 'PASS: 30 device checks' "$log" || [[ $(grep -c '^PASS ' "$log") -ne 30 ]]; then
    echo 'EchoPilot did not complete all 30 checks.' >&2
    exit 1
fi
