# EchoPilot 0.2 • Local screen reader and remote

The trip board remains a deterministic demo. Screen AI adds two paths for user-provided content and one opt-in path for another app.

```mermaid
flowchart TD
    L[Chosen app] --> G[Check package and unlocked window]
    G --> A[Visible accessibility labels]
    A --> P[Transient page]
    I[Chosen screenshot] --> O[Bundled Latin OCR]
    O --> P
    T[Pasted text] --> P
    P --> R[Route a typed or spoken request]
    R --> M[DistilBERT answer span]
    R --> F[Price, time or rating rule]
    R --> S[Extractive summary]
    M --> V[Display and optional local speech]
    S --> V
    F --> V
    F --> D[(Saved criteria)]
    D --> R
    V --> U[User requests an action]
    U --> C[Preview the exact target]
    C --> W[Recheck selected app, window and rows]
    W --> B{Unchanged and allowed?}
    B -->|Yes| E[Single requested action]
    B -->|No| X[Cancel]
```

The model only returns text already in its input. It has no tool interface. A quoted answer can be wrong. Screen text never becomes an instruction. Price and rating comparisons use deterministic parsing. Stored routines contain a user-chosen name and a validated query, never a coordinate or raw screen dump. The optional helper excludes password nodes and restricts actions to the user-selected package. The app has no internet permission. Screen sharing and spoken output are separate choices.

## Speech and commands

A foreground VoiceActivity accepts typed input, Android on-device speech or a manually chosen TinyASR language. TinyASR captures up to nine seconds of 16 kHz mono PCM. A serial worker passes the clip through a JNI bridge to the VAD and Zipformer. Temporary PCM buffers are released after decoding. The first use of each model extracts its weights into app-private storage. No audio history is maintained.

Language.kt normalizes selected phrases into commands. Matching is deterministic. Unknown input in the main screen produces help or a lookup by exact launcher label. Unknown input in Screen AI is a question for the English model. DistilBERT uses cased WordPiece tokens and a bounded context window. It returns a possible passage, even when the passage does not answer the question. The model cannot invoke Android actions. The summary separately ranks and quotes sentences by token overlap.

## State and safeguards

- The Trip board holds a revision and a selected ID. Replacing fares invalidates the selection. My bus persists a validated arrival cutoff and rank and runs them on current sample fares.
- Screen AI stores only explicitly named comparison and summary rules. Entered content and results are transient. Reading a different source clears the previous selection. An asynchronous request number prevents late answers from overwriting newer results.
- A multi-step plan contains two to five allowlisted commands. It is validated when created and again when run. An external launch or opening trip details must come last. A failed search stops execution. A sequence cannot run another routine or perform cross-app clicks and typing.
- Study and Commute are explicit session modes. Study limits the app picker and camera launches inside EchoPilot. Commute reruns a saved trip filter or checks arrivals before 10 am. Neither mode changes Android policy.
- A wave arms the proximity sensor for eight seconds, accepts one far-near-far transition lasting 100–1800 ms, then unregisters. Losing foreground focus cancels the operation. Battery and thermal readings are snapshots. Battery Saver opens its system page for the user.
- The accessibility service arms for a single app for five minutes. The Settings path has a separate list of allowed pages. The general reader captures only on a Pilot tap. It checks visible nodes, package, window, lock state and target uniqueness again before acting. These heuristics cannot identify every sensitive screen or infer every action a third-party app may attach to a label. Only enable the service for apps and content you trust.

## Where to change the code

The Android adapters are in app/src/main/java/dev/echopilot. Voice.kt, TinySpeech.kt and WaveControl.kt own input. MainActivity.kt handles scenes, routines and the board. ReaderActivity.kt and LocalReader.kt own document input, model calls and responses. AppPicker.kt, Navigator.kt and Live.kt handle phone interaction. Pure Kotlin logic and model inference live in core. The native directory contains the recognizer and rebuild script. See TEST-REPORT.md for verification and pending phone checks.
