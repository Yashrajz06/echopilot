# Components and attribution

EchoPilot is a Kotlin practice app. The following third-party components keep their upstream licenses.

| Component | Origin and use |
| --- | --- |
| TinyASR Rust recognizer | [dkaraush/tinyasr](https://github.com/dkaraush/tinyasr/tree/c2e03f26442ab2e4b9e14c3919a85eede2f86d84) at c2e03f2. The native directory contains the upstream Rust source, C interface, package metadata and [Apache 2.0 license](../native/LICENSE). EchoPilot adds pilot.c and build.sh to bridge the decoder to Android. |
| Zipformer speech models | [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR/tree/0b8ad96c026b90e3d47e20fa2b3d7b0c87a68239/models), en-ru-uk and hi-mr-ur packs. Apache 2.0. Upstream acknowledges training on [ESPnet YODAS v3](https://huggingface.co/datasets/espnet/yodas3), [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/). See that dataset for individual credits. |
| Speech activity detection | [Silero VAD](https://github.com/snakers4/silero-vad) distributed with the speech packs. [MIT license](licenses/Silero.txt). |
| Answer model | [DistilBERT base cased distilled SQuAD](https://huggingface.co/distilbert/distilbert-base-cased-distilled-squad) with [Xenova quantized ONNX weights and vocabulary](https://huggingface.co/Xenova/distilbert-base-cased-distilled-squad). Model file renamed to answers.onnx. [Apache 2.0 license](licenses/Apache-2.0.txt). |
| Runtime | [Microsoft ONNX Runtime 1.22.0](https://github.com/microsoft/onnxruntime/tree/v1.22.0). [MIT license](licenses/ONNXRuntime.txt). |
| OCR | [Google ML Kit text recognition 16.0.1](https://developers.google.com/ml-kit/vision/text-recognition/v2/android), bundled Latin model. [ML Kit terms](https://developers.google.com/ml-kit/terms). |
| Synthetic audio fixtures | The test APK contains short 16 kHz mono float samples generated for these tests. The English utterance used Flite. Hindi and Marathi phrases used the same [Piper Hindi Pratham voice](https://huggingface.co/rhasspy/piper-voices/tree/main/hi/hi_IN/pratham/medium). The Marathi sample is a pronunciation approximation. These samples do not measure real-world recognition. No speech synthesizer or test audio is included in the app APK. |

Gradle resolves Kotlin, Android build tools, transitive Android libraries, JUnit and Robolectric. See app/build.gradle for versions. Run the Gradle dependencies task for the complete resolved tree. The wrapper is distributed under Apache 2.0.
