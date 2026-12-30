# Contributing to EchoPilot

Start from a clean main branch. Create a focused branch with a name such as `fix/arrival-cutoff`. For a bug, describe a reproducible input, expected output and observed behavior. Add a regression test before changing the implementation.

## Source map

Paths in this table are relative to the repository root.

| Area | Location |
| --- | --- |
| Commands, trip selection, screen ranking and sequences | [Kotlin core](app/src/main/java/dev/echopilot/core) |
| Android activities, speech and navigation | [Android adapters](app/src/main/java/dev/echopilot) |
| Native speech bridge | [JNI adapter](native/pilot.c) and [Rust sources](native/src) |
| JVM and Android simulations | [Local tests](app/src/test/java/dev/echopilot) |
| Installed application | [Instrumentation runner](app/src/androidTest/java/dev/echopilot/SmokeRunner.kt) |

## Before review

- Run the relevant tests from the [build guide](docs/BUILD.md), then run the full standard Gradle checks in the README.
- For UI changes, include a screenshot using fictional data. Record Android version, CPU architecture and whether the run used a physical device.
- For language changes, distinguish typed phrases, recorded utterances and silence. Include the language code, transcript and expected action.
- Keep model changes separate. Document source, version, license, hash and impact on package size. Rebuild both native architectures when changing the speech bridge.
- Keep signing keys, local SDK settings, personal recordings and real screen contents out of Git. Use synthetic fixtures.

Describe what changed, how to reproduce it, which checks passed and any remaining gaps. Do not claim hardware verification from simulator results.
