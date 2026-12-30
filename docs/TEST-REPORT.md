# EchoPilot 0.2.0 verification

Build target API 35, minimum API 31. Application ID dev.echopilot.next. The APK has a debug signature for testing. This is a practice build.

## Local checks

The original build recorded **104 passing tests** in the archived Gradle report. The follow-up reran [58 of those tests](core-rerun.txt) using JUnit 4.13.2 and the Kotlin compiler. These cover commands, board state, languages, screen rules and shortcuts. The counts overlap. The complete Gradle suite was not repeated during this follow-up.

### Original build by suite

| Suite | Tests passed |
| --- | ---: |
| ActivityTest | 20 |
| BoardTest | 20 |
| CommandsTest | 14 |
| LanguageTest | 4 |
| ModelTest | 1 |
| NavigationTest | 5 |
| ReaderTest | 16 |
| RenderTest | 1 |
| ScreenTest | 15 |
| ShortcutTest | 5 |
| SpeechIntegrationTest | 3 |

See the [Gradle HTML report](gradle-tests/index.html) for all results and the [rendered states](previews/) for native Robolectric previews. These are not photos or captures from a handset.

- **Commands and state** cover timing, prices, ties, invalidated selections, saved rules, scenes, bounded plans, proximity sequences and device advice.
- **Android UI simulations** cover activities with Android 12 and 15 framework jars, screen replacement, microphone fallback, data retention and accessibility node policies. The live-action tests use constructed accessibility nodes.
- **Answer inference** runs the bundled quantized DistilBERT using Linux ONNX Runtime with both city and deadline questions, over three versions of a source. This exercises actual inference. It does not measure general question answering accuracy.
- **Speech** tests use the Linux build of the same Rust engine and C adapter. The [bridge check](speech-checks.txt) uses TinyASR assets extracted from the Android APK. The Kotlin integration tests pass synthetic English, Hindi and Marathi audio through the app's transcription method and parse the resulting commands. Urdu, Russian and Ukrainian only have decoder-load, silence and text alias coverage.
- **Build** includes a signed debug APK and a separately signed test APK with the same debug key. [Lint](lint.txt) and [package checks](package-checks.txt) cover APK signature verification, archive alignment, permissions, both native architectures and SHA-256 equality of model assets after decompression. A Kotlin compiler warning concerns a legacy test-only AccessibilityNodeInfo factory.
- **Limits of the speech evidence** include a robotic eSpeak trial that returned no words. A separate Hindi neural voice produced several usable results along with mistakes. For example, the recognizer misheard the Marathi phrase “माझी बस”. A few short synthetic clips cannot measure speaker, dialect or background-noise accuracy.

## Installed-app test

The current runner has 30 checks. To verify a run, look for 30 individual passes followed by `PASS: 30 device checks`. The [updated Android log](device-progress.txt) reached 24 of 30 passes, including English speech. The [earlier snapshot](verification.txt) records the first 23 and the six independent Linux speech checks. Five installed speech checks and OCR remain unconfirmed. The archived Gradle results above cover local tests only.

### What changed

The earlier test runner passed `en` for every recording. It now passes the fixture’s language and checks the parsed action. The app already used the selected language, so the correction is confined to the test package. Each localized comparison first selects the highest-rated row. A stale cheapest result can no longer satisfy the next assertion.

| Input | Expected result | What it tests |
| --- | --- | --- |
| English, synthetic | Open settings | English audio to command |
| Hindi, synthetic | सेटिंग्स खोलो → Open settings | Hindi audio to command |
| Marathi, synthetic approximation | सर्वात स्वस्त → Cheapest | Marathi audio to command |
| Urdu, Russian and Ukrainian | Silence gives a blank result | Loading and calling each decoder |
| Hindi, Marathi, Urdu, Russian and Ukrainian text | Visitor tickets after Weekend pass | A fresh screen comparison for each alias |
| English question | Pune | Local model inference |
| Generated Latin-script image | Recognized text includes Pune | Bundled OCR |

The runner checks the result of parsing the speech clips. It does not open Settings through voice, use a real microphone, or request accessibility access. The supplementary silence checks do not measure spoken-language accuracy.

### Repeat the installed test

The app and instrumentation package must use the same signing key. The original development key was unavailable. A fresh debug key signs this pair. The APK comparison verified that all 476 app payload entries, including the four DEX files, models and native libraries, match the original. See [package verification](device-package.txt) and [checksums](device.sha256). The corrected instrumentation was compiled directly using Kotlin and Android SDK tools. Only the runner classes, original test manifest and three recordings appear in the test package. All app calls are resolved by the installed app.

With an unlocked test device and Android platform tools, run from the project root. Set ANDROID_SERIAL if more than one device is connected. Use a clean emulator if an older build with a different signature is installed. The test temporarily changes the My bus rule and restores it on completion.

```bash
./scripts/device-test.sh --packaged ../kit/EchoPilot-v0.2-Device.apk ../kit/EchoPilot/docs/EchoPilot-tests.apk
```

For a new local Gradle build, use `./scripts/device-test.sh` without options to build and run both APKs under your own development key.

## Physical phone acceptance

Use a non-sensitive example, with the phone unlocked. These checks have not been completed on an iQOO handset.

| Check | Expected outcome |
| --- | --- |
| Airplane mode and microphone denied | Typed commands and the bundled question model still work. |
| Microphone allowed | Enable TinyASR manually. Try a local speaker in each desired language. Check first-use latency, transcript and incorrect commands. |
| Change language in Screen AI, return to Trip board | The chosen language appears on both screens. |
| Screenshot and local audio | Import a clear Latin-script image. Verify recognized rows and spoken English with a local voice. |
| Wave down | On a scrollable page a single pass over the proximity sensor scrolls once. Backgrounding cancels a pending gesture. |
| Optional accessibility service | Confirm a unique page opens. Switch away or change the target before confirming. No stale action should run. Test in a disposable local text field and stop the remote afterward. |
| Battery and heat | Compare the displayed battery information to system settings. Check the availability of the Battery Saver page on the manufacturer build. |

Original v0.2 APK SHA-256 before test signing
```text
83c46ddcd488d3a168b701936b590e052892cc0b2e30903df9a0cda84d1c28e5
```
