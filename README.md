<div align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/logos/logo-white.svg" />
    <source media="(prefers-color-scheme: light)" srcset="docs/assets/logos/logo-dark.svg" />
    <img src="docs/assets/logos/logo-dark.svg" alt="AcruX logo" width="88" height="88" />
  </picture>

  <h1>AcruX</h1>
  <p><strong>A private, offline-first AI workspace for Android.</strong></p>
  <p>Built by <a href="https://github.com/ankitkhatrik6">Ankit Khatri KC</a> · Auren</p>

  <p>
    <a href="https://github.com/ankitkhatrik6/AcruX/actions/workflows/android-ci.yml"><img alt="Android CI" src="https://img.shields.io/github/actions/workflow/status/ankitkhatrik6/AcruX/android-ci.yml?branch=main&label=Android%20CI&style=flat-square&color=111111" /></a>
    <a href="https://github.com/ankitkhatrik6/AcruX/releases"><img alt="Latest release" src="https://img.shields.io/github/v/release/ankitkhatrik6/AcruX?display_name=tag&style=flat-square&color=111111" /></a>
    <a href="LICENSE"><img alt="Apache 2.0 license" src="https://img.shields.io/badge/license-Apache--2.0-111111?style=flat-square" /></a>
    <img alt="Android 9 and later" src="https://img.shields.io/badge/Android-9%2B-111111?style=flat-square" />
    <img alt="On-device inference" src="https://img.shields.io/badge/inference-on--device-111111?style=flat-square" />
  </p>
</div>

---

AcruX is a Jetpack Compose Android app for running language models directly on your device. It uses `llama.cpp` through the `llama-android` runtime and keeps prompts, conversations, and imported documents on-device. No inference API key or account is needed.

## Features

- Local model download with size and SHA-256 verification
- On-device chat with performance and context controls
- Markdown, syntax-highlighted code, and math rendering
- Local TXT and PDF import with context-aware document excerpts
- Conversation and settings storage in app-private files
- Dark and light themes with locally bundled fonts
- In-app open-source license viewer

## Architecture

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/architecture-dark.svg" />
    <source media="(prefers-color-scheme: light)" srcset="docs/architecture-light.svg" />
    <img src="docs/architecture-light.svg" alt="AcruX local inference architecture" width="100%" />
  </picture>
</p>

## Model

AcruX does not include model weights in the source repository or APK. The app can download the pinned `Qwen2.5-Coder-3B-Instruct` GGUF model and verifies its size and SHA-256 digest before use.

| Property | Value |
| --- | --- |
| Model | `Qwen2.5-Coder-3B-Instruct` (`Q4_K_M`) |
| Source | [Qwen GGUF repository](https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF) |
| Revision | `f74adce6aa16316c625447af059dbebe4983757c` |
| File size | 2,104,932,800 bytes (~1.96 GB) |
| SHA-256 | `724fb256bec1ff062b2f65e4569e871ad2e95ab2a3989723d1769c54294730b7` |
| Model license | Qwen Research License; separate from the app license |

## Download

Install the latest signed APK from [GitHub Releases](https://github.com/ankitkhatrik6/AcruX/releases). The app targets ARM64 Android devices running Android 9 (API 28) or newer.

## Build and release

GitHub Actions builds and tests the app on pushes and pull requests. Each run publishes a debug APK artifact for download. To publish a signed release, push a version tag such as `v1.0.1`, or start the Android release workflow manually with a version tag.

Add these repository secrets under **Settings → Secrets and variables → Actions** before running a signed release:

| Secret | Description |
| --- | --- |
| `KEYSTORE_BASE64` | Base64-encoded upload keystore |
| `STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Password for the `upload` alias |

The release workflow creates `AcruX-vX.Y.Z.apk` and attaches it to the matching GitHub Release. No API key or `.env` file is required to build AcruX.

## Project structure

```text
app/                 Android application source and resources
docs/                Architecture, benchmarks, and project artwork
 .github/workflows/   Continuous integration and release automation
gradle/              Gradle version catalog and wrapper
```

## Privacy

Prompts, responses, chat history, and imported document content remain on the device. Network access is used for the optional model download. AcruX does not use cloud inference, accounts, advertising, or analytics.

## License and attribution

The AcruX application source is licensed under the [Apache License 2.0](LICENSE). Model weights and third-party components retain their own licenses; see [`NOTICE`](NOTICE) and the in-app open-source license viewer.

Copyright © 2026 Ankit Khatri KC.
