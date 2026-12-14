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

## Actual Release & CI Workflow

Production releases follow a verified hybrid workflow:

1. **Source Maintenance:** Changes are committed and validated in `malekhassan384-ship-it/Drop`.
2. **GitHub Actions (Quality Checks Only):** [`.github/workflows/android.yml`](../.github/workflows/android.yml) and [`.github/workflows/android_ci.yml`](../.github/workflows/android_ci.yml) run `./gradlew :app:testDebugUnitTest --no-daemon` and build verification checks. GitHub Actions does **not** auto-publish production releases.
3. **Production APK Build (Manus):** The production release APK is built via Manus in the cloud.
4. **Real-Device Verification:** The developer installs and verifies the APK on a real Android device.
5. **Manual GitHub Release Upload:** The verified APK (named e.g. `DROP-vX.Y.Z.apk`) is manually uploaded to GitHub Releases.
6. **Automatic Website & In-App Detection:** [drop-website-one.vercel.app](https://drop-website-one.vercel.app/) and the in-app updater (`UpdateUtil`) automatically detect and serve the published GitHub Release.

---

## Pre-Release Verification Checklist

Before publishing a new GitHub Release:

1. Confirm `versionCode` and `versionName` match across `buildSrc/src/main/kotlin/Version.kt` and `app/build.gradle.kts`.
2. Update [CHANGELOG.md](../CHANGELOG.md) with user-facing changes, fixes, and compatibility notes.
3. Verify local tests and build pass (`./gradlew :app:testDebugUnitTest --no-daemon` and `./gradlew assembleRelease --no-daemon`).
4. Build the production APK via Manus and test core download, scheduling, player, and theme flows on a real Android device.
5. Upload the verified APK (`DROP-vX.Y.Z.apk`) manually to GitHub Releases with clean release notes.
6. Confirm that `https://drop-website-one.vercel.app/` and the in-app **Check for updates** flow detect the published release cleanly.
