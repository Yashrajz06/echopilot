# EchoPilot

<a href="https://raw.githubusercontent.com/Yashrajz06/echopilot/main/docs/film/EchoPilot-Film.mp4">
  <picture>
    <source media="(prefers-reduced-motion: reduce)" srcset="docs/film/cover.jpg">
    <img src="docs/film/preview.webp" width="100%" alt="Watch the 48-second EchoPilot film about saved trip searches and Screen AI">
  </picture>
</a>

**[Watch the film](https://raw.githubusercontent.com/Yashrajz06/echopilot/main/docs/film/EchoPilot-Film.mp4)** · 48 seconds · 1080p · English audio and captions · [Download MP4](https://github.com/Yashrajz06/echopilot/raw/refs/heads/main/docs/film/EchoPilot-Film.mp4?download=1)

EchoPilot is an Android assistant that works offline. Ask a question about a screenshot, compare prices in pasted text or save a trip search that runs again when fares change. You can type every command in the demo without granting microphone or accessibility access.

[Demo walkthrough](docs/DEMO.md) · [Architecture](docs/Architecture-v0.2.md) · [Build and test](docs/BUILD.md) · [Verification](docs/TEST-REPORT.md) · [Component credits](docs/THIRD-PARTY.md)

<p>
  <img src="docs/previews/home.png" width="30%" alt="Trip board with sample departures">
  <img src="docs/previews/reader.png" width="30%" alt="Screen AI campus bulletin">
  <img src="docs/previews/study.png" width="30%" alt="Study mode controls">
</p>

*Android UI previews rendered with Robolectric.*

## Run locally

Use JDK 17, Android SDK Platform 35 and Build Tools 34.0.0. Connect an ARM64 phone or x86-64 emulator running Android 12 or later. Set ANDROID_HOME to your SDK directory. The first build downloads dependencies. The models and native speech libraries are tracked in Git.

```bash
./gradlew assembleDebug
./gradlew installDebug
```

Open **EchoPilot 2**. On Windows use `gradlew.bat` or open the project root in Android Studio. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Try a saved search

1. Enter **cheapest before 10 am**. Sahyadri Line wins at ₹440.
2. Tap **Save as My bus**, then **Change fares**.
3. Enter **open that one**. The previous selection has expired.
4. Tap **Run My bus**. Western Express now wins at ₹380.

The board uses simulated departures. Opening a result shows details without booking a ticket.

## Capabilities and limits

| Feature | How it works |
| --- | --- |
| Screen AI | Pasted text, a chosen image or a user-requested snapshot supplies the source. Latin OCR reads images. DistilBERT extracts possible English answers. Check the original text before relying on a quote. |
| Offline speech | TinyASR offers manual selection of English, Hindi, Marathi, Urdu, Russian or Ukrainian. Only supported command phrases trigger actions. |
| Routines | Save a comparison or run a sequence of two to five supported steps. Study mode limits launches within EchoPilot. |
| Phone controls | Launch apps, check battery status or arm a one-time proximity gesture. Optional accessibility controls operate within a selected app session. |

## Privacy

The app has no Internet permission. Microphone access is optional. Android accessibility access can expose sensitive screen content. Use the remote only with trusted apps, review confirmations and disable the service in Android settings when finished. See [session controls and limitations](docs/DEMO.md#optional-live-pilot).

## Verification

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest
./scripts/device-test.sh --built
```

The original suite recorded 104 local passes, including three optional Linux speech tests. A later run repeated 58 core tests successfully. The Android 12 emulator reported **24 of 30** passes, including English speech. All six separate Linux decoder checks passed, including three silence tests. Remaining installed speech checks, OCR and physical iQOO operation remain unverified. See the [test report](docs/TEST-REPORT.md) for evidence.

## Development

Start with [CONTRIBUTING.md](CONTRIBUTING.md). The project is a practice build. No project-wide license has been selected. Third-party code, models and libraries retain their [respective terms](docs/THIRD-PARTY.md).
