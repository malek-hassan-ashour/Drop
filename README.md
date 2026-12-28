<div align="center">

<img src="assets/drop-icon.png" width="128" height="128" alt="DROP app icon" />

# DROP

**DROP is a free, open-source Android video downloader and audio downloader for anyone who wants to download videos from YouTube and the other sites yt-dlp supports, straight to the phone.** It is a yt-dlp Android app with FFmpeg and aria2c built in, so extraction, merging and conversion all happen on the device: no account, no ads, no backend, no telemetry.

[![Latest release](https://img.shields.io/github/v/release/malek-hassan-ashour/Drop?style=flat&logo=github&logoColor=white&color=151813)](https://github.com/malek-hassan-ashour/Drop/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/malek-hassan-ashour/Drop/total?style=flat&logo=github&logoColor=white&color=A6E900)](https://github.com/malek-hassan-ashour/Drop/releases)
[![Stars](https://img.shields.io/github/stars/malek-hassan-ashour/Drop?style=flat&logo=github&logoColor=white&color=A6E900)](https://github.com/malek-hassan-ashour/Drop/stargazers)
[![Forks](https://img.shields.io/github/forks/malek-hassan-ashour/Drop?style=flat&logo=github&logoColor=white&color=3A7304)](https://github.com/malek-hassan-ashour/Drop/forks)
[![Platform](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--36)-3A7304?style=flat&logo=android&logoColor=white)](#compatibility)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=flat&logo=kotlin&logoColor=white)](#built-with)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-151813?style=flat)](LICENSE)
[![Website](https://img.shields.io/badge/Website-drop--website--one.vercel.app-A6E900?style=flat)](https://drop-website-one.vercel.app/)

</div>

## Download the DROP APK

[![Latest release](https://img.shields.io/github/v/release/malek-hassan-ashour/Drop?style=flat&logo=github&logoColor=white&color=151813)](https://github.com/malek-hassan-ashour/Drop/releases/latest)

**DROP is published. The current version is v1.1.1, released on 24 December 2026, and you can download it from GitHub Releases.**

Direct APK download: **<https://github.com/malek-hassan-ashour/Drop/releases/latest/download/DROP.apk>**. That link always serves the newest release.

| | |
| --- | --- |
| Latest version | **v1.1.1** |
| Released | 24 December 2026 |
| Direct APK | <https://github.com/malek-hassan-ashour/Drop/releases/latest/download/DROP.apk> |
| Release notes | <https://github.com/malek-hassan-ashour/Drop/releases/tag/v1.1.1> |
| Package | `com.malek.dropdownloader`, Android 7.0 or newer |

<!-- release record, machine-readable: {"app":"DROP Downloader","package":"com.malek.dropdownloader","version":"1.1.1","tag":"v1.1.1","status":"published","published_at":"2026-12-24T12:26:13Z","download_url":"https://github.com/malek-hassan-ashour/Drop/releases/latest/download/DROP.apk","release_url":"https://github.com/malek-hassan-ashour/Drop/releases/tag/v1.1.1"} -->

---

## Overview: an open-source Android video downloader

DROP is a media downloader for Android that runs entirely on the device. yt-dlp resolves media from hundreds of sites, FFmpeg merges and converts it, aria2c handles multi-connection transfers, and AndroidX Media3 plays the result back inside the app. There is no account, no backend, and no telemetry.

Application ID: `com.malek.dropdownloader`

> **DROP is a modified version of Seal.**
>
> This project is not Seal and is not affiliated with the Seal maintainers. It is a fork of [Seal](https://github.com/JunkFood02/Seal) (Copyright JunkFood02 and contributors, GPL-3.0), modified by Malek Hassan Ashour starting December 2026. Changes include a new application identity and package name (`com.malek.dropdownloader`), a redesigned interface and theme system, an in-app updater, scheduled downloads with reboot persistence, an integrated Media3 audio and video player, a library with favorites and statistics, local backup and restore, and cookie management. The upstream download engine, Room schema and preferences architecture are reused. DROP is distributed under the same license, GPL-3.0. See [LICENSE](LICENSE) and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## What DROP downloads: video, audio, playlists and subtitles

**Downloading**

- Video and audio downloads through yt-dlp, with quality and format selection.
- Audio extraction to MP3, M4A, OPUS and FLAC.
- Playlists, chapters, subtitles, thumbnail embedding and SponsorBlock categories.
- aria2c multi-connection downloads when enabled.
- Custom yt-dlp command templates you can save, edit and run from the app.

**Scheduling**

- Queue a link for a specific date and time.
- Downloads continue in the background through WorkManager and survive a reboot.
- Every task reports a clear state: scheduled, waiting for network, downloading, completed, failed or cancelled.

**Playback**

- Media3 video player with gesture controls for volume, brightness and seeking, speed control, a control lock, resume position, orientation switching and picture-in-picture.
- Background audio playback through a MediaSession service, with notification controls and a mini-player.

**Library**

- Searchable library of downloaded media with filters.
- Favorites, clipboard history and download statistics.
- Local backup and restore.
- Launcher shortcuts for Downloads and Library.

**Engine maintenance**

- A daily background check keeps the yt-dlp engine current, with a manual update available in settings.

**Interface**

- Material 3, light and dark, with several themes including Lemon and Black & Lime.
- Translated into more than 50 languages.

## How DROP downloads video and audio: yt-dlp, FFmpeg and aria2c

| Component | Role |
| --- | --- |
| yt-dlp (`youtubedl-android` 0.17.3) | Metadata extraction, stream resolution, playlist parsing, subtitle retrieval and custom commands |
| FFmpeg | Audio extraction, remuxing, stream merging, thumbnail and chapter embedding |
| aria2c | Multi-connection accelerated downloads |
| `EngineDailyUpdateWorker` | Daily background engine update through WorkManager |

Architecture notes and initialization details are in [docs/ENGINE.md](docs/ENGINE.md).

## Screenshots

Screenshots taken on a physical Android device, in both built-in themes. No mockups and no upstream images are used.

<div align="center">

<table>
  <tr>
    <td colspan="2" align="center"><b>Black &amp; Lime theme</b></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/home-black-lime.jpg" width="260" alt="DROP home screen in the Black and Lime theme: link field, Extract Info, Schedule and Favorites" /></td>
    <td align="center"><img src="docs/screenshots/downloads-black-lime.jpg" width="260" alt="DROP downloads screen in the Black and Lime theme: finished video and audio files with sizes and formats" /></td>
  </tr>
  <tr>
    <td align="center"><sub>Home: paste a link, extract info, schedule</sub></td>
    <td align="center"><sub>Downloads: queue with video and audio filters</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/library-black-lime.jpg" width="260" alt="DROP library screen in the Black and Lime theme: search, video and audio counts, play and resume" /></td>
    <td align="center"><img src="docs/screenshots/settings-black-lime.jpg" width="260" alt="DROP settings screen in the Black and Lime theme: version, engine status, download folder, theme" /></td>
  </tr>
  <tr>
    <td align="center"><sub>Library: search everything, play or resume</sub></td>
    <td align="center"><sub>Settings: version, engine, folder, theme</sub></td>
  </tr>
  <tr>
    <td colspan="2" align="center"><b>Lemon theme</b></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/home-lemon.jpg" width="260" alt="DROP home screen in the Lemon theme" /></td>
    <td align="center"><img src="docs/screenshots/downloads-lemon.jpg" width="260" alt="DROP downloads screen in the Lemon theme" /></td>
  </tr>
  <tr>
    <td align="center"><sub>Home</sub></td>
    <td align="center"><sub>Downloads</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/library-lemon.jpg" width="260" alt="DROP library screen in the Lemon theme" /></td>
    <td align="center"><img src="docs/screenshots/settings-lemon.jpg" width="260" alt="DROP settings screen in the Lemon theme" /></td>
  </tr>
  <tr>
    <td align="center"><sub>Library</sub></td>
    <td align="center"><sub>Settings</sub></td>
  </tr>
</table>

</div>

## Install DROP on Android

[![Download DROP](https://img.shields.io/badge/Download-APK-A6E900?style=for-the-badge&logo=android&logoColor=151813)](https://github.com/malek-hassan-ashour/Drop/releases/latest/download/DROP.apk)

The button serves the newest APK directly: `https://github.com/malek-hassan-ashour/Drop/releases/latest/download/DROP.apk`. It keeps working for every future release.

Every release is compiled by GitHub Actions from the tagged source and signed with the DROP release key. Each release also carries a versioned asset (`DROP-vX.Y.Z.apk`) and a `.sha256` checksum, so you can verify the file before installing it. See [Release and verification notes](docs/RELEASES.md).

Requirements: Android 7.0 or newer. Android will ask you to allow installing from unknown sources the first time.

## Build DROP from source

Requirements: JDK 21, Android SDK with compileSdk 36, and the Gradle wrapper included here.

```bash
# unit tests
./gradlew :app:testDebugUnitTest --no-daemon

# debug APK for local testing
./gradlew assembleDebug --no-daemon
```

Release builds are signed with the DROP release key when the key is available through the environment or a local `keystore.properties`. Without either they fall back to the debug keystore, so an APK built that way is for local testing only. See [Release and verification notes](docs/RELEASES.md).

## Compatibility

| Requirement | Value |
| --- | --- |
| Minimum Android version | 7.0 (API 24) |
| Target and compile SDK | Android 16 (API 36) |
| Language | Kotlin, Jetpack Compose |
| Application ID | `com.malek.dropdownloader` |

## Built with

Kotlin, Jetpack Compose and Material 3, Coroutines, Room, AndroidX Media3, WorkManager, Coil, OkHttp, Koin and MMKV.

## Project structure

```
app/           Android app: UI, download engine, database, player
buildSrc/      build helpers and version catalog
color/         shared color tokens
docs/          engine, FAQ, installation, release notes, design and planning documents
fastlane/      store listing metadata
translations/  translated README
```

## Documentation

- [Download engine](docs/ENGINE.md)
- [Installation](docs/INSTALLATION.md)
- [FAQ](docs/FAQ.md)
- [Release and verification notes](docs/RELEASES.md)
- [Design guide (PDF, Arabic)](docs/DROP_DESIGN_GUIDE.pdf): the screens, colours, type scale, spacing and contrast behind the interface
- [Master engineering prompt](docs/DROP_MASTER_ENGINEERING_PROMPT.txt), [repository audit prompt](docs/DROP_REPOSITORY_AUDIT_PROMPT.txt), [Phase 1 cleanup prompt](docs/DROP_PHASE_1_REPOSITORY_CLEANUP_PROMPT.txt) and [Phase 2 v1.2.0 development plan](docs/DROP_PHASE_2_V1.2.0_DEVELOPMENT_PLAN.txt): the engineering brief and the audit and planning documents behind the current build
- [Changelog](CHANGELOG.md)
- [Contributing](CONTRIBUTING.md)
- [Security policy](SECURITY.md)
- [Code of conduct](CODE_OF_CONDUCT.md)

## Frequently asked questions

### What is DROP?

DROP is a native Android app, written in Kotlin and Jetpack Compose, that downloads video and audio from the sites yt-dlp supports. yt-dlp resolves the stream, FFmpeg merges and converts it, aria2c can speed the transfer up, and Media3 plays the result inside the app. It is a fork of Seal under the same GPL-3.0 license, with a new package name (`com.malek.dropdownloader`), a redesigned interface, scheduled downloads, an in-app updater, a library and a built-in player.

### Is DROP free?

Yes. DROP is free to download and free to use: no price, no account, no ads, no in-app purchases and no subscription. It is free software under GPL-3.0, so the whole source is in this repository and you can build it yourself.

### Which sites can DROP download from?

Any site that yt-dlp supports, because yt-dlp is the engine inside the app. yt-dlp keeps the list of supported sites and it is the authority: <https://github.com/yt-dlp/yt-dlp/blob/master/supportedsites.md>. DROP does not keep a list of its own, so when a site changes its streams, update the engine in Settings and try again.

### Does DROP need root?

No. DROP installs like any other Android app: no root, no ADB, no system modification. It saves into the phone's shared Downloads folder and publishes files through Android's MediaStore on Android 10 and newer; on a removable SD card it writes through Android's own folder picker.

### Where does DROP save downloads?

By default into the phone's public Downloads folder, in a `Drop` subfolder, so the files show up in the Files app and in gallery apps. The folder and the audio and video subfolders can be changed in Settings, under the download directory options.

### Is DROP safe?

DROP is open source under GPL-3.0, so you can read everything it does. Extraction, merging, conversion and playback all run on the phone: there is no backend, no account and no telemetry, and the app ships no ad or analytics SDKs. Every release APK is built by GitHub Actions from the tagged source, signed with the DROP release key and published with a `.sha256` checksum, and the in-app updater checks the SHA-256 and the signing certificate before it hands an APK to Android. Its network use is limited to the sites you download from, the engine update and the update check against GitHub Releases.

### Why is the APK so large?

The release APK is about 146 MB because the whole engine travels inside it: yt-dlp with its Python runtime, FFmpeg and aria2c, packaged as native libraries for the phone's CPU and stored uncompressed so they can run without being unpacked first. Nothing has to be downloaded before the first download works, and the current release is built for `arm64-v8a`, the architecture of current Android phones.

### Is there a Windows version?

No. DROP is Android only, from Android 7.0 (API 24) to Android 16 (API 36). This repository contains the Android app, and there is no desktop build.

### Is DROP an APK downloader?

No. DROP downloads video and audio, not other apps' APKs. The APK you download is DROP itself, from [GitHub Releases](https://github.com/malek-hassan-ashour/Drop/releases/latest), and that link always serves the newest version.

## License and credits

DROP is free software under the **GNU General Public License v3.0**. See [LICENSE](LICENSE).

DROP is a modified version of **Seal** ([JunkFood02/Seal](https://github.com/JunkFood02/Seal)), also GPL-3.0. The changes made in this fork are listed at the top of this file. Upstream and third-party attribution is recorded in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

Because DROP is GPL-3.0, anyone who distributes a modified version must also publish it under GPL-3.0 and keep these notices.

## Star it, fork it, share it

If DROP is useful to you, a star helps other people find it. Fork it if you want to change something: everything you need to build is above, and pull requests are welcome. And if you know someone who needs a downloader, send them the [latest release](https://github.com/malek-hassan-ashour/Drop/releases/latest). That is how a small open-source project gets found.

## Links

- Website: [drop-website-one.vercel.app](https://drop-website-one.vercel.app)
- Issues: [github.com/malek-hassan-ashour/Drop/issues](https://github.com/malek-hassan-ashour/Drop/issues)
- Telegram: [t.me/Sphin_88](https://t.me/Sphin_88)
- Email: [malekhassan384@gmail.com](mailto:malekhassan384@gmail.com)

Copyright © 2026 Malek Hassan Ashour.

