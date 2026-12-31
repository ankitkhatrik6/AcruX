<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/banner-dark.svg" />
  <img src="docs/assets/banner-light.svg" alt="AcruX: intelligence without the cloud" width="100%" />
</picture>

<p><strong>A private, offline-first AI workspace for Android.</strong><br />
Chat, study and code with a 3B language model that runs entirely on your phone.</p>

<p>
  <a href="https://github.com/ankitkhatrik6/AcruX/releases/latest">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/assets/badges/download-dark.svg" />
      <img src="docs/assets/badges/download-light.svg" alt="Download APK" height="46" />
    </picture>
  </a>
</p>

<p>
  <img src="docs/assets/badges/android.svg" alt="Android 9 and later" height="30" />
  <img src="docs/assets/badges/kotlin.svg" alt="Kotlin and Jetpack Compose" height="30" />
  <img src="docs/assets/badges/engine.svg" alt="Powered by llama.cpp" height="30" />
  <img src="docs/assets/badges/inference.svg" alt="On-device inference" height="30" />
  <a href="LICENSE"><img src="docs/assets/badges/license.svg" alt="Apache 2.0 license" height="30" /></a>
</p>

<p>
  <!-- <a href="https://github.com/ankitkhatrik6/AcruX/actions/workflows/android-ci.yml"><img src="https://github.com/ankitkhatrik6/AcruX/actions/workflows/android-ci.yml/badge.svg?branch=main" alt="Android CI status" /></a>
  <a href="https://github.com/ankitkhatrik6/AcruX/releases/latest"><img src="https://img.shields.io/github/v/release/ankitkhatrik6/AcruX?style=flat-square&label=release&labelColor=0A0A0A&color=333333" alt="Latest release" /></a> -->
</p>

<p>
  <a href="#features">Features</a> ·
  <a href="#how-it-works">How it works</a> ·
  <a href="#build-from-source">Build</a> ·
  <a href="#privacy">Privacy</a>
</p>

</div>

---

## Overview

AcruX puts a capable assistant in your pocket without putting your data on someone else’s server. After a one-time model download it works in airplane mode: no account, no API key, no subscription, no telemetry.

Inference runs on the CPU through `llama.cpp`. The app is built to behave well on real phones, with memory checks before loading, thermal profiles, and explicit token budgeting so long chats and documents stay inside the context window.

## Features

| | |
| :--- | :--- |
| **On-device chat** | Streaming replies with stop, regenerate, and edit-and-resend. Generation continues while you move between screens. |
| **Rich rendering** | Markdown with tables, syntax-highlighted code, and LaTeX-style math with stacked fractions, drawn natively in Compose. |
| **Local documents** | Attach PDF, TXT, Markdown or CSV files. Text is extracted and stored on the device. |
| **Chat library** | Search, pin and rename conversations. |
| **Performance control** | Cool, Balanced and Fast profiles, plus context size, reply length, CPU threads and sampling settings. |
| **Verified model install** | Pausable, resumable download, checked by exact size and SHA-256 before installation. |
| **Design** | Pitch Black, Light and System themes with bundled fonts. |

## Getting started

**You need** an ARM64 phone on Android 9 (API 28) or newer, about **2.5 GB of free storage** for the model and safety margin, and an internet connection for the first download only. At least **2.6 GB of free RAM** is recommended.

1. Download the APK from the [latest release](https://github.com/ankitkhatrik6/AcruX/releases/latest) (about 21 MB for v0.1.0).
2. Install it, allowing installation from your browser or file manager if Android asks.
3. Download the model inside the app (about 2.1 GB). Wi-Fi is recommended.
4. Start chatting. You can now go fully offline.

## How it works

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/architecture-dark.svg" />
    <img src="docs/architecture-light.svg" alt="AcruX local inference pipeline" width="100%" />
  </picture>
</p>

### Context budgeting

A small on-device context window is the scarcest resource, so every prompt is assembled deliberately:

1. Space is reserved for the reply, up to half of the context window.
2. The system instruction and your latest message are accounted for first. The latest message is clipped only if it cannot fit at all.
3. Attached documents get at most 55% of what remains.
4. Earlier turns are added newest first until the budget is full.

> [!NOTE]
> Document context is taken **in order from the start of each file**. AcruX does not yet do semantic search, so content deep inside a long document may not reach the model.

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/memory-budget-dark.svg" />
    <img src="docs/memory-budget-light.svg" alt="Token context budget and memory floor" width="100%" />
  </picture>
</p>

### Memory guard

| Free RAM at load | Context window used |
| :--- | :--- |
| 2.6 GB or more | Your setting (up to 4,096) |
| 1.4 to 2.6 GB | Capped at 2,048 |
| Under 1.4 GB, or Android reports low memory | Capped at 1,024 |

Loading is refused when Android reports low memory and less than 600 MB is free. If a load fails for lack of memory at a larger context, AcruX retries at 1,024.

### Performance profiles

| Profile | Max threads | Batch / micro-batch | Best for |
| :--- | :---: | :---: | :--- |
| **Cool** | 2 | 192 / 96 | Battery and long sessions (context capped at 1,024) |
| **Balanced** (default) | 4 | 384 / 192 | Everyday use |
| **Fast** | 4 | 512 / 256 | A cool or plugged-in device |

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/benchmarks-dark.svg" />
    <img src="docs/benchmarks-light.svg" alt="Inference profile parameters and APK size" width="100%" />
  </picture>
</p>

With threads set to Auto, AcruX reads each core’s maximum frequency and, where possible, pins inference to the faster cores.

## Model

Model weights are **not** included in this repository or the APK.

| Property | Value |
| :--- | :--- |
| Model | `Qwen2.5-Coder-3B-Instruct`, `Q4_K_M` GGUF |
| Source | [Qwen on Hugging Face](https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF) |
| Revision | `f74adce6aa16316c625447af059dbebe4983757c` |
| Size | 2,104,932,800 bytes (1.96 GiB, about 2.1 GB) |
| SHA-256 | `724fb256bec1ff062b2f65e4569e871ad2e95ab2a3989723d1769c54294730b7` |
| License | [Qwen Research License](https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct/blob/main/LICENSE), separate from the app license |

## Privacy

- Prompts, replies, chat history and documents stay in app-private storage.
- The network is used to download the model. There is no cloud inference, account, advertising or analytics.
- Cleartext traffic is disabled and Android backup is turned off (`allowBackup="false"`).
- Permissions are limited to `INTERNET` and `ACCESS_NETWORK_STATE`.

Because backup is off, uninstalling AcruX removes your chats, documents and model.

## Limitations

- A 3B model can state wrong facts, make math errors and write buggy code. Verify anything important.
- Scanned PDFs are not supported because there is no OCR.
- Imports are limited to 25 MB per file, and only the first 180,000 characters are indexed.
- Speed and heat vary considerably between devices.

## Build from source

**Requirements:** JDK 21, Android SDK Platform 37.0 and Build Tools 37.0.0.

```bash
git clone https://github.com/ankitkhatrik6/AcruX.git
cd AcruX

# The debug keystore is not committed, so create one first
keytool -genkeypair -v -keystore debug.keystore \
  -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass android -keypass android \
  -dname "CN=Android Debug,O=Android,C=US"

./gradlew :app:testDebugUnitTest   # JVM and Robolectric tests
./gradlew :app:assembleDebug       # app/build/outputs/apk/debug/
```

No `.env` file or API key is needed.

### Tech stack

| Layer | Technology |
| :--- | :--- |
| Language and UI | Kotlin, Jetpack Compose, Material 3, Navigation Compose |
| Inference | `llama.cpp` via `net.ladenthin:llama-android` / `llama-kotlin` 6.0.0 |
| Storage | Atomic JSON / JSONL files, Moshi |
| Documents | PdfBox-Android |
| Networking | OkHttp |
| Testing | JUnit, Robolectric, Compose UI Test |

### Project structure

```text
app/src/main/java/com/acrux/ai/
├── data/        Models, documents, download and storage
├── di/          Dependency container
├── engine/      Inference, context budgeting, output filtering
└── ui/          Screens, components, navigation, theme, view model
app/src/test/    Unit and Robolectric tests
docs/            Diagrams and artwork
.github/         CI and release workflows
```

## Releasing

Every push and pull request to `main` runs the tests and uploads a debug APK. Pushing a `v*` tag builds a signed APK and publishes a GitHub Release:

```bash
git tag v0.2.0
git push origin v0.2.0
```

Set these repository secrets first under **Settings → Secrets and variables → Actions**:

| Secret | Description |
| :--- | :--- |
| `KEYSTORE_BASE64` | Base64-encoded release keystore, using key alias `upload` |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password |

## License

AcruX source code is licensed under the [Apache License 2.0](LICENSE). Model weights and third-party components keep their own licenses; see [`NOTICE`](NOTICE) and the in-app license viewer.

<div align="center">
<sub>Copyright © 2026 <a href="https://ankitkhatri.me">Ankit Khatri KC</a> · AcruX by Auren</sub>
</div>
