<div align="center">

<img src="app/src/main/res/drawable-nodpi/drop_brand_mark.png" width="144" height="144" alt="Drop Downloader Logo" />

# Drop Downloader

### Modern Video & Audio Downloader for Android

[English](README.md) &nbsp;|&nbsp; [العربية](translations/README-ar.md)

[![GitHub Release](https://img.shields.io/github/v/release/malekhassan384-ship-it/DROP_-Downloader-?color=528DFF&label=Release&logo=github)](https://github.com/malekhassan384-ship-it/DROP_-Downloader-/releases/latest)
[![Telegram Channel](https://img.shields.io/badge/Telegram-@Sphin__88-26A5E4?style=flat&logo=telegram)](https://t.me/Sphin_88)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

</div>

---

## Overview

**Drop Downloader** (`com.malek.dropdownloader`) is an Android video and audio downloader developed by **Malek Hassan Ashour**. It pairs the **yt-dlp**, **FFmpeg**, and **aria2c** media engines with an expressive Material 3 Jetpack Compose experience, four distinct theme presets, built-in Media3 audio/video playback, and verified in-app GitHub release updates.

## Features

- **Wide Platform Support**: Download video and audio streams across sites supported by [yt-dlp](https://github.com/yt-dlp/yt-dlp).
- **Audio Extraction & Tagging**: Convert audio to MP3, M4A, Opus, or FLAC and embed thumbnails, metadata, chapters, and SponsorBlock segments.
- **Playlist & Queue Management**: Batch download playlists, configure format presets, and monitor parallel downloads powered by `aria2c`.
- **Built-In Playback**: Inspect and play downloaded audio and video files directly inside the app with AndroidX Media3 (ExoPlayer & background `MediaSession`).
- **Four Theme System**: Choose between Midnight Navy (`Dark`), Warm Espresso (`Dark Camel`), Warm Linen (`Warm Light`), and `Theme 4 (Pending)`, plus Material You Dynamic Color on Android 12+.
- **Verified In-App Updates**: Check [GitHub Releases](https://github.com/malekhassan384-ship-it/DROP_-Downloader-/releases) directly inside the app with SHA-256 and package signature verification before installation.

## Official Links & Support

- **Developer**: Malek Hassan Ashour — [github.com/malekhassan384-ship-it](https://github.com/malekhassan384-ship-it)
- **Official Repository**: [github.com/malekhassan384-ship-it/DROP_-Downloader-](https://github.com/malekhassan384-ship-it/DROP_-Downloader-)
- **Telegram Channel**: [t.me/Sphin_88](https://t.me/Sphin_88)
- **Support Email**: [malekhassanashiur384@gmail.com](mailto:malekhassanashiur384@gmail.com)

## Building From Source

### Requirements

- JDK 21
- Android SDK (compileSdk 35, minSdk 24, targetSdk 35)
- Gradle

### Commands

```bash
# Run unit tests
gradle :app:testDebugUnitTest --no-daemon

# Build debug APK
gradle assembleDebug --no-daemon

# Build release APK
gradle assembleRelease --no-daemon
```

## Release CI Signing

Release builds are automated in `.github/workflows/release.yml` using GitHub Actions Secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) and signed with Android `apksigner`, generating `.sha256` checksums alongside the release APK.

## Open Source & Legal Notices

Drop Downloader is distributed under the **GNU General Public License v3.0 (GPL-3.0)** — see [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for upstream and third-party open-source attributions (`yt-dlp`, `youtubedl-android`, `FFmpeg`, `aria2`, `AndroidX Media3`, `Coil`, `MMKV`, `OkHttp`, `Koin`, and GPL-3.0 upstream notices).
