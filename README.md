<div align="center">

<img src="assets/drop-icon.png" width="136" height="136" alt="DROP Downloader Official Icon" />

# DROP Downloader

**Fast, clean, and reliable video & audio downloader for Android**

[![GitHub Release](https://img.shields.io/github/v/release/malekhassan384-ship-it/Drop?color=151813&label=Latest%20Release&logo=github)](https://github.com/malekhassan384-ship-it/Drop/releases/latest)
[![Android CI](https://github.com/malekhassan384-ship-it/Drop/actions/workflows/android.yml/badge.svg)](https://github.com/malekhassan384-ship-it/Drop/actions/workflows/android.yml)
[![Platform](https://img.shields.io/badge/Android-7.0%20--%2016%20(API%2024--36)-3A7304?style=flat&logo=android&logoColor=white)](#compatibility)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-151813?style=flat)](LICENSE)
[![Telegram](https://img.shields.io/badge/Telegram-@Sphin__88-26A5E4?style=flat&logo=telegram&logoColor=white)](https://t.me/Sphin_88)

[English](README.md) &nbsp;|&nbsp; [العربية](translations/README-ar.md) &nbsp;|&nbsp; [Official Website](https://drop-website-one.vercel.app/) &nbsp;|&nbsp; [Releases](https://github.com/malekhassan384-ship-it/Drop/releases)

</div>

---

<div align="center">

[Download](#download) ·
[Screenshots](#screenshots) ·
[Features](#features) ·
[Download Engine](#download-engine) ·
[Installation](#installation) ·
[Compatibility](#compatibility) ·
[FAQ](#faq) ·
[Troubleshooting](#troubleshooting) ·
[Changelog](#changelog) ·
[Developer](#developer)

</div>

---

## Overview

**DROP Downloader** (`com.malek.dropdownloader`) is a native Kotlin & Jetpack Compose Android application built around **yt-dlp**, **FFmpeg**, and **aria2c**, combined with an integrated **AndroidX Media3** audio and video player, local background **Scheduled Downloads**, and a verified in-app **GitHub Releases** updater.

Designed with high-contrast typography and clean **Lemon** (`#FFFFFF`, `#151813`, `#BDF51B`) and **Black & Lime** (`#F4F5F1`, `#080808`, `#A6E900`) visual themes, DROP focuses on dependable media extraction, clear task states, and full offline playback without external servers or tracking.

---

## Official Website

Visit the official DROP Downloader website to discover the application, explore features, and download the latest available version.

[![Official Website](https://img.shields.io/badge/Official%20Website-drop--website--one.vercel.app-A6E900?style=for-the-badge&logo=googlechrome&logoColor=080808)](https://drop-website-one.vercel.app/)

👉 **[Visit Official Website](https://drop-website-one.vercel.app/)**

---

## Download

| Channel | Link | Notes |
| --- | --- | --- |
| **Official Website** | [drop-website-one.vercel.app](https://drop-website-one.vercel.app/) | Official web portal & release entry point |
| **Latest GitHub Release** | [Releases / Latest](https://github.com/malekhassan384-ship-it/Drop/releases/latest) | Signed release APK verified on device & published manually |
| **All Releases & Pre-releases** | [GitHub Releases](https://github.com/malekhassan384-ship-it/Drop/releases) | Full release archive and release notes |
| **Package ID** | `com.malek.dropdownloader` | Android package identifier |

> **Release Workflow & Asset Naming:** Production APKs are built via Manus, tested on a real Android device, and uploaded manually to [GitHub Releases](https://github.com/malekhassan384-ship-it/Drop/releases), where the [official website](https://drop-website-one.vercel.app/) automatically detects the latest release. Release assets follow clean naming such as `DROP-vX.Y.Z.apk` (with legacy `Drop-Downloader-<tag>-universal-release.apk` assets also supported by the in-app updater). See [docs/RELEASES.md](docs/RELEASES.md) for details.

---

## Screenshots

> Authentic on-device screenshots for DROP Downloader `v1.1.1` are not yet captured in this repository. Legacy upstream screenshots and early design mockups are intentionally omitted so only genuine DROP device captures are shown here.

Once captured on Android hardware or a local emulator, place verified PNG captures in `docs/screenshots/` covering:

| Screen | Implemented Capability |
| --- | --- |
| **Home** | Quick URL input, clipboard detection, format/audio presets, and active task overview |
| **Scheduled Downloads** | Date/time scheduling, status tracking (`Scheduled`, `Waiting for Internet`, `Downloading`, `Completed`, `Failed`, `Cancelled`), reschedule & cancel |
| **Library & Favorites** | Searchable downloaded videos/audio, category filters, favorites, clipboard history, and download statistics |
| **Video Player** | Full-screen Media3 player with brightness/volume/seek gestures, speed control, lock toggle, resume position, portrait/landscape, and PiP |
| **Audio Player** | Background `MediaSession` player (`AudioPlaybackService`), notification media controls, and persistent mini-player |
| **Engine & Settings** | Daily `yt-dlp` engine auto-updates, custom command templates, completion sound selector, and GitHub Releases updater |

---

## Features

- **Multi-Platform Video & Audio Extraction** — Powered by `yt-dlp` (`youtubedl-android` `0.17.3`) with flexible video quality selection, audio extraction (`MP3`, `M4A`, `Opus`, `FLAC`), thumbnail embedding, subtitles, chapters, and SponsorBlock support.
- **Background Scheduled Downloads** — Schedule links for a specific date and time using local **WorkManager**, **AlarmManager**, and boot restoration (`BootCompletedReceiver`) with full lifecycle statuses (`Scheduled`, `Waiting for Internet`, `Downloading`, `Completed`, `Failed`, `Cancelled`). No external servers or Firebase required.
- **Professional Built-In Media3 Players**
  - **Video Player**: In-app playback via `ExoPlayer`, full-screen mode, gesture controls for volume, brightness, and seeking, playback speed selector, control lock, resume from last position, orientation switching, and Picture-in-Picture (PiP).
  - **Audio Player**: Background playback through `AudioPlaybackService` (`MediaSessionService`), media notification controls, queue navigation, and an in-app mini-player bar.
- **Library, Favorites & Utilities** — Download history management, quick favorites, clipboard URL history, download statistics, custom completion notification sounds, and Android launcher shortcuts (`Downloads` and `Library`).
- **Custom `yt-dlp` Command Templates** — Save, edit, import/export, and run advanced `yt-dlp` templates directly inside the app alongside standard download mode.
- **Verified In-App GitHub Updater** — Checks official GitHub Releases (`DropLinks.LATEST_RELEASE_API_URL` / `RELEASES_API_URL`) and verifies both **SHA-256** checksums and APK signing certificates before prompting installation.
- **Broad Android Compatibility** — Built for **Android 7.0 (API 24)** through **Android 16 (API 36)** with predictive back support and adaptive layouts.

---

## Download Engine

DROP Downloader embeds a complete local media processing stack inside the Android app:

| Component | Role in DROP |
| --- | --- |
| **`yt-dlp`** (`youtubedl-android`) | Metadata extraction, stream resolution, playlist parsing, subtitle retrieval, and custom command execution |
| **`FFmpeg`** | Audio extraction, container remuxing, video+audio stream merging, thumbnail/metadata/chapter embedding |
| **`aria2c`** | Multi-connection accelerated downloading when enabled |
| **`EngineDailyUpdateWorker`** | Automatic daily background engine update check via Android `WorkManager` (enabled by default; manual update also available in settings) |

For architecture details, troubleshooting tips, and initialization behavior, read [docs/ENGINE.md](docs/ENGINE.md).

---

## Installation

1. Download the latest signed release APK (`DROP-vX.Y.Z.apk` or published release `.apk`) from [GitHub Releases](https://github.com/malekhassan384-ship-it/Drop/releases/latest) or via [drop-website-one.vercel.app](https://drop-website-one.vercel.app/).
2. *(Recommended)* Verify any published `.sha256` checksum (instructions in [docs/INSTALLATION.md](docs/INSTALLATION.md)).
3. Open the APK on your Android device and allow **Install unknown apps** if prompted.
4. Grant notification and storage permissions when requested so background downloads and media library saving work reliably.

Full step-by-step instructions and build-from-source setup are in [docs/INSTALLATION.md](docs/INSTALLATION.md).

---

## Compatibility

| Requirement | Specification |
| --- | --- |
| **Minimum Android Version** | Android 7.0 Nougat (**API 24**) |
| **Target / Compile SDK** | Android 16 (**API 36**) |
| **ABI Configuration** | `gradle.properties` defines `ABI_FILTERS=arm64-v8a`; `app/build.gradle.kts` currently builds multi-ABI unless splits/filters are wired |
| **Application ID** | `com.malek.dropdownloader` |
| **Build Toolchain** | JDK 21, Gradle, Kotlin `2.0.20`, Jetpack Compose |

---

## Building From Source

### Requirements

- **JDK 21**
- **Android SDK** (`compileSdk 36`, `targetSdk 36`, `minSdk 24`)
- **Gradle**

### Build & Test Commands

```bash
# Run local unit tests
./gradlew :app:testDebugUnitTest --no-daemon

# Build debug APK
./gradlew assembleDebug --no-daemon

# Build release APK
./gradlew assembleRelease --no-daemon
```

> **CI vs. Official Releases:** GitHub Actions workflows (`.github/workflows/android.yml` and `.github/workflows/android_ci.yml`) perform Gradle configuration validation, unit tests, and Kotlin compilation checks only. GitHub Actions does **not** build, sign, or publish release APKs; official release APKs are built via Manus, tested on a real Android device, and uploaded manually to GitHub Releases.

---

## FAQ

- **Does DROP require an account or external backend?**
  No. All downloads, scheduling, and playback run locally on your Android device.
- **Why do some platforms fail after a site update?**
  Streaming platforms frequently change extraction rules. Open **Settings** and run **Update Download Engine**, or wait for the automatic daily engine update (`EngineDailyUpdateWorker`).
- **Why does video playback or merging require FFmpeg?**
  High-resolution streams (such as 1080p+ video + separate audio) are downloaded separately by `yt-dlp` and merged locally by `FFmpeg`.

See all common questions in [docs/FAQ.md](docs/FAQ.md).

---

## Troubleshooting

| Symptom | Recommended Action |
| --- | --- |
| Video info loads, download fails | Run **Update Download Engine** in app settings and retry; verify the URL works in [yt-dlp supported sites](https://github.com/yt-dlp/yt-dlp/blob/master/supportedsites.md). |
| Scheduled download stays `Waiting for Internet` | Confirm network access and disable strict battery optimization if Android blocks background work. |
| Download stops when screen turns off | Ensure **Notification permission** is granted (`POST_NOTIFICATIONS` on Android 13+) and allow background/foreground service execution. |
| Engine initialization or update fails | Check free storage space and network connectivity, then trigger a manual engine update from settings. |

More troubleshooting steps and bug-reporting templates: [docs/ENGINE.md](docs/ENGINE.md) · [Open an Issue](https://github.com/malekhassan384-ship-it/Drop/issues/new/choose).

---

## Changelog

### Current Version — `v1.1.1` (`versionCode: 200000160`)

- Selectable **Black & Lime** theme (`#F4F5F1` / `#080808` / `#A6E900`) alongside Lemon.
- Replaced application launcher and brand icon with the official DROP icon (`#FFFFFF` / `#151813` / `#BDF51B`) across all Android icon densities and adaptive icon layers.
- Built-in Media3 **Video & Audio Player** (`AudioPlaybackService`, gesture controls, PiP, resume playback, mini-player).
- Local background **Scheduled Downloads** (`WorkManager` + `AlarmManager` + `BootCompletedReceiver`).
- Improved YouTube extraction & download reliability and daily automatic `yt-dlp` engine updates (`EngineDailyUpdateWorker`).
- Completed migration to `malekhassan384-ship-it/Drop` and aligned support/website links (`drop-website-one.vercel.app`).
- Android 7.0 – Android 16 (`API 24 – 36`) compatibility and high-contrast Material 3 surfaces.

Read the full history in [CHANGELOG.md](CHANGELOG.md).

---

## Documentation & Community

- [Installation Guide](docs/INSTALLATION.md)
- [Download Engine Guide](docs/ENGINE.md)
- [Frequently Asked Questions](docs/FAQ.md)
- [Release & Verification Guide](docs/RELEASES.md)
- [Contributing Guidelines](CONTRIBUTING.md)
- [Code of Conduct](CODE_OF_CONDUCT.md)
- [Security Policy](SECURITY.md)

---

## Developer

- **Developer**: Malek Hassan Ashour — [github.com/malekhassan384-ship-it](https://github.com/malekhassan384-ship-it)
- **Official Repository**: [github.com/malekhassan384-ship-it/Drop](https://github.com/malekhassan384-ship-it/Drop)
- **Official Website**: [drop-website-one.vercel.app](https://drop-website-one.vercel.app/)
- **Telegram Channel**: [t.me/Sphin_88](https://t.me/Sphin_88)
- **Support Email**: [malekhassan384@gmail.com](mailto:malekhassan384@gmail.com)

---

## License & Legal Notices

DROP Downloader is free and open-source software licensed under the **GNU General Public License v3.0 (GPL-3.0)**.
See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for upstream and third-party open-source attributions (`yt-dlp`, `youtubedl-android`, `FFmpeg`, `aria2`, `AndroidX Media3`, `Coil`, `MMKV`, `OkHttp`, `Koin`, and GPL-3.0 notices).

---

## Copyright & Intellectual Property

DROP Downloader  
Copyright © 2026 Malek Hassan Ashour.

DROP Downloader is an independently developed open-source project.

The original project identity, branding, official logo, original visual assets, documentation, and original code contributions are attributed to Malek Hassan Ashour, unless otherwise stated.

Official Links:

- GitHub Repository: https://github.com/malekhassan384-ship-it/Drop
- Official Website: https://drop-website-one.vercel.app/

License: GNU General Public License v3.0 (GPL-3.0).

Redistributed or modified versions must comply with the applicable GPL-3.0 terms, preserve relevant copyright and license notices, and clearly identify modifications.

Acknowledgment of the original DROP Downloader project is appreciated. Modified versions should not misrepresent themselves as the original project.

Third-party libraries, tools, and components remain subject to their respective licenses and copyright notices.

This notice does not replace, modify, or impose additional restrictions on the GPL-3.0 license.

