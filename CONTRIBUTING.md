# Contributing to Drop Downloader

Welcome! **Drop Downloader** is built around [yt-dlp](https://github.com/yt-dlp/yt-dlp), [youtubedl-android](https://github.com/yausername/youtubedl-android), `FFmpeg`, and `aria2c`.

For bug reports and feature requests, please search existing issues first. If no duplicate exists, please [open an issue](https://github.com/malekhassan384-ship-it/DROP_-Downloader-/issues/new/choose) using the repository templates.

For announcements and community updates, follow the official [Telegram channel](https://t.me/Sphin_88) or reach support at `malekhassanashiur384@gmail.com`.

## Bug Reports

When submitting a bug report, please include:

- App version and Android version
- Download options or custom command used (if applicable)
- Exact error report copied from the app (redacting private cookies/tokens)
- Steps to reproduce

## Feature Requests

Drop Downloader provides an accessible Android interface on top of `yt-dlp`. Requests for platform extractors should verify whether [yt-dlp](https://github.com/yt-dlp/yt-dlp/blob/master/supportedsites.md) already supports the site.

The app supports two modes:

- **General mode**: Video/audio quality presets, playlists, subtitles, and Media3 library management.
- **Custom command mode**: Advanced `yt-dlp` command templates saved and executed directly inside the app.

## Pull Requests

1. Fork [DROP_-Downloader-](https://github.com/malekhassan384-ship-it/DROP_-Downloader-).
2. Create a descriptive branch for your change.
3. Run unit tests (`gradle :app:testDebugUnitTest --no-daemon`) before opening a PR.
4. Explain the problem solved and any UI or behavior changes in your PR description.

## Building From Source

Compile using JDK 21 and Android SDK 35 via Android Studio or Gradle (`gradle assembleDebug --no-daemon`).
