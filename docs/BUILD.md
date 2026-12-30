# Building EchoPilot

Open this directory in Android Studio with JDK 17, Android SDK 35 and Build Tools 34.0.0. The first Gradle sync and Robolectric test download tool dependencies. The bundled application itself does not request internet access. Both recognizer ABIs and model files are included. The normal Gradle build does not need Rust or the NDK.

```bash
./gradlew testDebugUnitTest --tests '*CommandsTest' --tests '*LanguageTest' --tests '*ShortcutTest'
./gradlew testDebugUnitTest --tests '*ScreenTest' --tests '*ModelTest' --tests '*ReaderTest'
./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
./scripts/device-test.sh --built
```

Use an unlocked test device with ADB authorized and ANDROID_SERIAL set if needed. The instrumentation runner temporarily changes the My bus rule and restores it on completion. It uses synthetic recordings, a generated OCR target and UI interactions. The debug APK appears under app/build/outputs/apk/debug. The tester APK is separate.

For a Linux speech check, install a C compiler, Rust with Cargo, unzip and JDK 17. Set JAVA_HOME, build the debug APK and run `./scripts/speech-test.sh`. Use `./scripts/speech-test.sh --integration` to run the full suite including the additional Kotlin transcription tests against the Linux JNI library. To rebuild Android speech libraries, install Rust 1.93.1 with the two targets below and set ANDROID_NDK_HOME to the Linux NDK r27d directory.

```bash
rustup target add aarch64-linux-android x86_64-linux-android
./native/build.sh
./gradlew assembleDebug
```


## Using the separate test kit

The repository excludes APKs. To run the prebuilt pair, extract the test kit alongside this checkout. Supply both paths so the script can verify their checksums before installation.

```bash
./scripts/device-test.sh --packaged ../kit/EchoPilot-v0.2-Device.apk ../kit/EchoPilot/docs/EchoPilot-tests.apk
```

## Troubleshooting

| Symptom | What to check |
| --- | --- |
| SDK location missing | Set ANDROID_HOME to the SDK directory or open the project in Android Studio and select the installed SDK. |
| First build stalls | Gradle and Robolectric download dependencies. Check connectivity and free space before retrying. |
| Signature mismatch | Use a clean emulator or build both APKs together. Removing a previous install erases its routines. |
| No speech result | Select the language manually, check microphone access and try a typed command. Allow time for first-use extraction. |
| Test stops after Pune | The next check runs the English audio fixture. Try an accelerated emulator or an ARM64 test phone. Capture the last reported check. |
