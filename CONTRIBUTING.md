# Contributing to DROP Downloader

Welcome! **DROP Downloader** (`com.malek.dropdownloader`) is a native Kotlin & Jetpack Compose Android application built around [yt-dlp](https://github.com/yt-dlp/yt-dlp), [youtubedl-android](https://github.com/yausername/youtubedl-android), `FFmpeg`, `aria2c`, and **AndroidX Media3**.

Before opening an issue, please search existing issues first. If no duplicate exists, [open an issue](https://github.com/malekhassan384-ship-it/Drop-Downloader-/issues/new/choose) using the repository templates.

For announcements and support, follow the official [Telegram channel](https://t.me/Sphin_88), visit [drop-website-one.vercel.app](https://drop-website-one.vercel.app/), or email [malekhassan384@gmail.com](mailto:malekhassan384@gmail.com).

---

## Bug Reports & Engine Issues

- Use **Bug Report** for general app crashes, UI bugs, scheduled downloads, or built-in Media3 player issues.
- Use **Download Engine Issue** for `yt-dlp`, `FFmpeg`, `aria2c`, extraction, or stream-merging failures.

When reporting an issue, please include:

- DROP Downloader version (for example `v1.1.0`) and Android version (`Android 7.0 – 16`)
- Installed `yt-dlp` engine version
- Exact copied error log from the app *(redact private cookies or tokens first)*
- Clear steps to reproduce

---

## Feature Requests

DROP Downloader focuses on reliable media downloading, local background scheduling, and built-in playback. If you are requesting support for a specific website or extractor, please check whether [yt-dlp Supported Sites](https://github.com/yt-dlp/yt-dlp/blob/master/supportedsites.md) already covers it.

---

## Pull Requests

1. Fork [Drop-Downloader-](https://github.com/malekhassan384-ship-it/Drop-Downloader-).
2. Create a focused branch describing your fix or improvement.
3. Keep changes scoped and preserve existing core download engine and release-signing behavior unless specifically intended.
4. Run local tests and debug build verification before submitting:

```bash
gradle :app:testDebugUnitTest --no-daemon
gradle assembleDebug --no-daemon
```

5. Complete the [Pull Request Template](.github/PULL_REQUEST_TEMPLATE.md) clearly explaining what changed and how it was tested.

---

## Building From Source

Compile using **JDK 21** and **Android SDK 36** (`compileSdk 36`, `targetSdk 36`, `minSdk 24`). See [docs/INSTALLATION.md](docs/INSTALLATION.md) for full details.
