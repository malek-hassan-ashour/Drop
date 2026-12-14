# Installation Guide

This guide explains how to install **DROP Downloader** (`com.malek.dropdownloader`) on Android devices, verify downloaded APKs, and build the app from source.

---

## Option 1: Install the Release APK (Recommended)

1. Open the [Official Website](https://drop-website-one.vercel.app/) or [GitHub Releases (Latest)](https://github.com/malekhassan384-ship-it/Drop/releases/latest).
2. Download the signed release APK (such as `DROP-vX.Y.Z.apk` or the published `.apk` asset) and any matching `.sha256` checksum file if provided.
3. *(Recommended)* Verify the SHA-256 checksum before installing (see below).
4. Tap the APK file on your Android device. If Android prompts you to allow **Install unknown apps** for your browser or file manager, grant permission for that app.
5. Complete installation and launch **Drop**.

---

## Verifying the APK Checksum

### Linux / macOS

```bash
sha256sum -c DROP-vX.Y.Z.apk.sha256
```

### Windows (PowerShell)

```powershell
Get-FileHash .\DROP-vX.Y.Z.apk -Algorithm SHA256
```

Compare the printed hash with the value inside the `.sha256` file or the release notes on GitHub.

> **In-App Updates:** When updating from an already-installed official DROP build, the built-in updater checks `https://api.github.com/repos/malekhassan384-ship-it/Drop/releases/latest` and automatically verifies both the SHA-256 digest (when published) and the APK signing certificate against the installed package signature.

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
git clone https://github.com/malekhassan384-ship-it/Drop.git
cd Drop

# Run local unit tests
./gradlew :app:testDebugUnitTest --no-daemon

# Build a debug APK
./gradlew assembleDebug --no-daemon

# Build a release APK
./gradlew assembleRelease --no-daemon
```

Note: `gradle.properties` defines `ABI_FILTERS=arm64-v8a`, while `app/build.gradle.kts` currently packages all supported ABIs unless ABI splits or `abiFilters` are explicitly wired in the Android Gradle configuration.

---

## Related Documentation

- [Download Engine Guide](ENGINE.md)
- [Frequently Asked Questions](FAQ.md)
- [Release & Verification Guide](RELEASES.md)
- [Main README](../README.md)
