<div align="center">

<img src="./docs/images/banner.png" width="100%" alt="Flame Gallery">

</div>

<h1 align="center">Flame Gallery</h1>

<div align="center">

*A calm, privacy-first, open-source Android gallery built with Material 3 Expressive — local MediaStore browsing, an enhanced Media3 video player with timestamp bookmarks, built-in photo & video editors, personal notes and unified search, and on-device Gemma 4 AI.*

</div>

<div align="center">

[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](./LICENSE)
![Platform](https://img.shields.io/badge/Platform-Android_8.0%2B-green)
![Language](https://img.shields.io/badge/Language-Kotlin-orange)

</div>

<div align="center">

**English** | [简体中文](./README_zh-Hans.md) | [繁體中文](./README_zh-Hant.md) | [日本語](./README_ja.md) | [한국어](./README_ko.md) | [Español](./README_es.md) | [Русский](./README_ru.md)

</div>

> Translations cover the same 7 languages as the app itself.

---

## Screenshots

<div align="center">
<table>
<tr>
<td><img src="./docs/images/photos-en.jpg" width="210" alt="Photos"></td>
<td><img src="./docs/images/player-en.jpg" width="210" alt="Video Player"></td>
</tr>
<tr>
<td><img src="./docs/images/editor-en.jpg" width="210" alt="Photo Editor"></td>
<td><img src="./docs/images/search-en.jpg" width="210" alt="Unified Search"></td>
</tr>
</table>
</div>

## Features

| Feature | Details |
| --- | --- |
| **Photos & folders**<br>Date-grouped responsive grid (3, 4, or 5 columns), smart collections (Favorites, Videos, Screenshots, Noted, AI Analyzed), folder pinning, hiding, and sorting, plus Move, Copy, Create folder, Rename, Android 11+ system Trash, and permanent delete — all via standard Android MediaStore with no All-Files-Access permission. | **Enhanced Media3 video player**<br>Material 3 Expressive wavy seek bar with visual timestamp bookmark dots, smooth long-press speed boost (up to `8.0x` with haptic feedback), double-tap play/pause, `±10s` jump buttons, vertical swipe brightness and volume controls, multi-audio track switching, embedded and external subtitle import (`.srt`, `.vtt`, `.ass`), playback position and subtitle memory, landscape dual-dock controls, **Timestamp Bookmarks**, and **Current-Frame AI Analysis** saved straight to bookmarks. |
| **Built-in photo editor**<br>Non-destructive full editing suite with undo/redo/reset and a 3-state draggable tool drawer: free/ratio crop, 90° spin & 3D mirror flip, straighten, 8 tonal adjustments + auto enhance, 10 color filters, **20 stackable Photoshop-style effects** (blurs, distorts, noise, pixelate, sharpen, stylize), brush/mosaic/blur drawing + vector shapes, **image & animated GIF stickers**, custom text, and full adjustable **Drop Shadow** (distance, spread, size, angle, opacity, color). Export as copy, overwrite original, or animated GIF when animated stickers are used. | **Built-in lightweight video editor**<br>Powered by Jetpack Media3 Transformer: filmstrip trim with bookmark quick-jump and lossless fast-trim optimization, **save current frame as photo**, aspect-ratio crop with animated 90° rotation & flip, `0.25x–4.0x` pitch-preserving speed + mute & `0%–200%` audio gain, 10 filters + live color adjustments, static & animated GIF stickers and text with drop shadow. Export as **MP4 copy**, **overwrite original** (with scoped-storage consent), or **animated GIF copy** (≤15s), with resolution (Original / 1080p / 720p) and H.264 / H.265 choices. |
| **Personal notes, tags & unified search**<br>Attach personal notes and custom tags to any photo or video. Search instantaneously and offline across filenames, folders, notes, custom tags, video timestamp bookmarks (tap a match to jump straight to that exact second), AI summaries/tags/OCR text, and EXIF metadata. | **Local cleanup & JSON backup**<br>Pure-local SHA-256 exact duplicate finder and large-file cleanup to reclaim space safely. Back up and restore your notes, custom tags, timestamp bookmarks, folder preferences, and AI metadata as a local JSON file. |
| **Privacy-first AI (on-device Gemma 4 or custom endpoint)**<br>Run **Gemma 4 E2B (~2.58 GB)** or **Gemma 4 E4B (~3.65 GB)** completely offline via Google LiteRT-LM (`.litertlm`, Apache 2.0, 64-bit devices) — downloaded on demand from official Google Hugging Face repositories with multi-threaded resumable downloads, an optional custom mirror (with a clear trust notice), or local `.litertlm` import. Or connect your own **OpenAI-compatible endpoint** (API key optional for self-hosted LAN Ollama / llama.cpp / vLLM, or a provider you completely trust). Commercial cloud presets are intentionally omitted. | **Material 3 Expressive & HCT theming**<br>Google HCT dynamic color with Light, Dark, and System modes plus AMOLED Pure Black, 8 color seeds with an HSV custom color picker, 4 palette styles (Tonal Spot, Fidelity, Expressive, Vibrant), expressive shape morphing, and spring motion throughout. |
| **7 languages**<br>Instant, flicker-free switching across English, 简体中文, 繁體中文, 日本語, 한국어, Español, and Русский, plus Follow system. | **In-app updates**<br>Check GitHub Releases directly from About; no third-party update service involved. |

## Download

[<img src="./assets/badges/get-it-on-github.svg" alt="Get it on GitHub Release" width="200">](https://github.com/FlameSoftwareProject/Flame-Gallery-App/releases)

Install the APK that matches your device architecture (`arm64-v8a` for most modern phones). Every release publishes `arm64-v8a`, `armeabi-v7a`, `x86`, and `x86_64` builds. On-device Gemma 4 inference via LiteRT-LM requires a 64-bit device (such as `arm64-v8a`).

## Build from Source

Requirements: Android Studio (recent version), JDK 17, Android SDK 37.

```bash
git clone https://github.com/FlameSoftwareProject/Flame-Gallery-App.git
cd Flame-Gallery-App
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

For a signed release build, copy `keystore.properties.example` to `keystore.properties` and point it at your own keystore (both are gitignored — never commit them). Without it, release builds stay unsigned.

**Minimum supported version:** Android 8.0 (API 26)

**Tech stack:** Kotlin · Jetpack Compose (Material 3 Expressive) · Coil 3 · Media3 ExoPlayer & Transformer · LiteRT-LM (Gemma 4) · ExifInterface · OkHttp · DataStore · kotlinx.serialization · Material color utilities (Google HCT)

## Permissions, Storage & AI Modes

| Area | Details |
| --- | --- |
| Media access | Standard Android MediaStore only — **no** All-Files-Access (`MANAGE_EXTERNAL_STORAGE`) permission |
| Deletion & Trash | Android 11+ system Trash & permanent delete |
| Photo & video editing | Fully offline on-device rendering & Media3 Transformer export (MP4 / JPEG / PNG / GIF) |
| Notes, tags & backup | Stored locally on device; portable local JSON backup & restore |
| On-device AI (LiteRT-LM) | Gemma 4 E2B (~2.58 GB) · Gemma 4 E4B (~3.65 GB) (`.litertlm`, Apache 2.0, 64-bit) — on-demand download from `litert-community/gemma-4-E2B-it-litert-lm` / `litert-community/gemma-4-E4B-it-litert-lm`, optional custom mirror (with trust notice), or local `.litertlm` file import |
| Custom AI endpoint | OpenAI-compatible endpoint (optional API key for self-hosted LAN Ollama / llama.cpp / vLLM, or a trusted provider); commercial cloud presets intentionally omitted |

## Privacy

Flame Gallery is strictly local-first. Your photos, videos, edits, notes, custom tags, timestamp bookmarks, and AI metadata stay on your device, and standard MediaStore APIs ensure the app never asks for All-Files-Access. With on-device Gemma 4, analysis runs fully offline once a model is downloaded or imported. If you configure a custom OpenAI-compatible endpoint, an image or video frame is sent only when you explicitly request analysis, and only to the endpoint you chose. No ads, no analytics, no tracking, no account.

## License

Licensed under the [Apache License 2.0](./LICENSE).
