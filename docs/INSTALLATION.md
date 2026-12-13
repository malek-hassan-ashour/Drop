# Installation Guide

This guide explains how to install **DROP Downloader** (`com.malek.dropdownloader`) on Android devices, verify downloaded APKs, and build the app from source.

---

## Option 1: Install the Release APK (Recommended)

1. Open the [Official Website](https://drop-website-one.vercel.app/) or [GitHub Releases (Latest)](https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases/latest).
2. Download the signed release APK (`Drop-Downloader-<tag>-universal-release.apk`) and its matching checksum file (`Drop-Downloader-<tag>-universal-release.apk.sha256`) if present.
3. *(Recommended)* Verify the SHA-256 checksum before installing (see below).
4. Tap the APK file on your Android device. If Android prompts you to allow **Install unknown apps** for your browser or file manager, grant permission for that app.
5. Complete installation and launch **Drop**.

---

## Verifying the APK Checksum

### Linux / macOS

```bash
sha256sum -c Drop-Downloader-v1.1.0-universal-release.apk.sha256
```

### Windows (PowerShell)

```powershell
Get-FileHash .\Drop-Downloader-v1.1.0-universal-release.apk -Algorithm SHA256
```

Compare the printed hash with the value inside the `.sha256` file or the release notes on GitHub.

> **In-App Updates:** When updating from an already-installed official DROP build, the built-in updater checks `https://api.github.com/repos/malekhassan384-ship-it/Drop-Downloader-/releases/latest` and automatically verifies both the SHA-256 digest (when published) and the APK signing certificate against the installed package signature.

---

## First-Launch Permissions

DROP requests only the permissions needed for local downloads and playback:

| Permission | Android Version | Purpose |
| --- | --- | --- |
| **Notifications (`POST_NOTIFICATIONS`)** | Android 13+ | Progress notifications, scheduled download alerts, and Media3 background audio controls |
| **Storage / Media Folder Access** | Android 7.0 – 16 | Saving downloaded videos and audio files to user-selected directories |
| **Install Unknown Packages** *(optional)* | Android 8.0+ | Prompted only when you choose to install an in-app GitHub Release update |
| **Battery Optimization Exemption** *(optional)* | Android 7.0+ | Helps scheduled background downloads run reliably on aggressive OEM power savers |

---

## Option 2: Build From Source

### Prerequisites

- **JDK 21**
- **Android SDK** (`compileSdk 36`, `targetSdk 36`, `minSdk 24`)
- **Gradle**

### Commands

```bash
# Clone the official repository
git clone https://github.com/malekhassan384-ship-it/Drop-Downloader-.git
cd Drop-Downloader-

# Run local unit tests
gradle :app:testDebugUnitTest --no-daemon

# Build a debug APK
gradle assembleDebug --no-daemon

# Build a release APK
gradle assembleRelease --no-daemon
```

By default, `gradle.properties` configures `ABI_FILTERS=arm64-v8a`. Override or clear `ABI_FILTERS` if targeting additional ABIs locally.

---

## Related Documentation

- [Download Engine Guide](ENGINE.md)
- [Frequently Asked Questions](FAQ.md)
- [Release & Verification Guide](RELEASES.md)
- [Main README](../README.md)
