# Release & Verification Guide

This document describes how official **DROP Downloader** releases are structured, signed, verified, and connected to the official website and in-app updater.

---

## Official Release Channels

- **Official Website:** [https://drop-website-one.vercel.app/](https://drop-website-one.vercel.app/)
- **Latest Release Page:** [https://github.com/malekhassan384-ship-it/Drop/releases/latest](https://github.com/malekhassan384-ship-it/Drop/releases/latest)
- **All Releases Archive:** [https://github.com/malekhassan384-ship-it/Drop/releases](https://github.com/malekhassan384-ship-it/Drop/releases)
- **GitHub Releases API (used by DROP in-app updater):**
  - `https://api.github.com/repos/malekhassan384-ship-it/Drop/releases/latest`
  - `https://api.github.com/repos/malekhassan384-ship-it/Drop/releases`

---

## Versioning & Tag Convention

- **Application ID:** `com.malek.dropdownloader`
- **Current Source Version:** `v1.1.1` (`versionCode: 200000160`, defined in `app/build.gradle.kts` and `buildSrc/src/main/kotlin/Version.kt`)
- **Git Tag Format:** `v<major>.<minor>.<patch>` (for example, `v1.1.1`), optionally with a pre-release suffix such as `v1.2.0-rc.1`.
- **Release Asset Naming:**
  - `DROP-vX.Y.Z.apk` (recommended clean format for future releases; e.g., `DROP-v1.2.0.apk`)
  - `DROP-vX.Y.Z.apk.sha256` *(optional checksum file)*
  - Legacy `Drop-Downloader-<tag>-universal-release.apk` assets also remain compatible with the in-app updater (`UpdateUtil.selectCompatibleApkAsset`).

---

## Official Release Process

Production releases of **DROP Downloader** follow a manual, verified distribution pipeline:

1. **Update and commit source code** to the official GitHub repository (`malekhassan384-ship-it/Drop`).
2. **Use Manus to build the APK** from the verified repository state.
3. **Verify the APK signature** uses the established, consistent Manus signing configuration (`debugConfig` in `app/build.gradle.kts`, preserving upgrade compatibility over published `v1.1.1`).
4. **Install and test the APK on a real Android device** across download, scheduling, playback, and UI flows.
5. **Verify installation and update compatibility** cleanly over existing installations.
6. **Create a GitHub Release manually** in `malekhassan384-ship-it/Drop`.
7. **Upload the APK manually** as a release asset (for example, `DROP-vX.Y.Z.apk`).
8. **Publish the release** with accurate release notes.
9. **Allow the official website** (`https://drop-website-one.vercel.app/`) **to retrieve and display the latest published release automatically.**

---

## Role of GitHub Actions vs. Official Releases

- **GitHub Actions does not build APK files** for release distribution.
- **GitHub Actions does not sign APK files.**
- **GitHub Actions does not publish GitHub Releases.**
- **The developer manually uploads the final tested APK** built via Manus.
- **The official website uses the published GitHub Release as its update source.**

GitHub Actions workflows ([`.github/workflows/android.yml`](../.github/workflows/android.yml) and [`.github/workflows/android_ci.yml`](../.github/workflows/android_ci.yml)) are limited strictly to repository validation, Gradle configuration checks, and unit tests.

---

## Pre-Release Verification Checklist

Before publishing a new GitHub Release:

1. Confirm `versionCode` and `versionName` match across `buildSrc/src/main/kotlin/Version.kt` and `app/build.gradle.kts`.
2. Update [CHANGELOG.md](../CHANGELOG.md) with user-facing changes, fixes, and compatibility notes.
3. Verify repository checks pass (`./gradlew help --no-daemon` and `./gradlew :app:testDebugUnitTest --no-daemon`).
4. Build the production APK via Manus, verify signing compatibility, and test on a real Android device.
5. Upload the verified `.apk` manually to GitHub Releases with clean release notes.
6. Confirm that `https://drop-website-one.vercel.app/` and the in-app **Check for updates** flow detect the published release cleanly.
