# Release & Verification Guide

This document describes how official **DROP Downloader** releases are structured, signed, verified, and connected to the official website and in-app updater.

---

## Official Release Channels

- **Official Website:** [https://drop-website-one.vercel.app/](https://drop-website-one.vercel.app/)
- **Latest Release Page:** [https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases/latest](https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases/latest)
- **All Releases Archive:** [https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases](https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases)
- **GitHub Releases API (used by DROP in-app updater):**
  - `https://api.github.com/repos/malekhassan384-ship-it/Drop-Downloader-/releases/latest`
  - `https://api.github.com/repos/malekhassan384-ship-it/Drop-Downloader-/releases`

---

## Versioning & Tag Convention

- **Application ID:** `com.malek.dropdownloader`
- **Current Source Version:** `v1.1.1` (`versionCode: 200000160`, defined in `app/build.gradle.kts` and `buildSrc/src/main/kotlin/Version.kt`)
- **Git Tag Format:** `v<major>.<minor>.<patch>` (for example, `v1.1.1`), optionally with a pre-release suffix such as `v1.2.0-rc.1`.
- **Release Asset Naming:**
  - `Drop-Downloader-<tag>-universal-release.apk`
  - `Drop-Downloader-<tag>-universal-release.apk.sha256`

---

## Automated Release Workflow (`.github/workflows/release.yml`)

Pushing a tag matching `v*` or running the **Release APK** workflow manually triggers CI to:

1. Run unit tests (`gradle :app:testDebugUnitTest --no-daemon`).
2. Assemble the release APK (`gradle assembleRelease --no-daemon`).
3. Validate required GitHub Actions signing secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`).
4. Align (`zipalign`) and sign (`apksigner`) the release APK as `Drop-Downloader-<tag>-universal-release.apk`.
5. Verify the signature with `apksigner verify --verbose`.
6. Generate `Drop-Downloader-<tag>-universal-release.apk.sha256`.
7. Publish the GitHub Release with generated release notes, `versionCode`, APK filename, and SHA-256 digest.

---

## Recommended Release Checklist

Before tagging a new release (`git tag vX.Y.Z && git push origin vX.Y.Z`):

1. Confirm `versionCode` and `versionName` match across `buildSrc/src/main/kotlin/Version.kt` and `app/build.gradle.kts`.
2. Update [CHANGELOG.md](../CHANGELOG.md) with user-facing changes, fixes, and compatibility notes.
3. Verify local tests and build pass (`gradle :app:testDebugUnitTest` and `gradle assembleRelease`).
4. Ensure repository signing secrets are configured in GitHub Actions settings.
5. After publishing, verify that:
   - The `.apk` and `.sha256` assets are attached to the GitHub Release.
   - `https://drop-website-one.vercel.app/` and the in-app **Check for updates** flow detect the published release cleanly.
