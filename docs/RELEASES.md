# Release and Verification Guide

How official **DROP Downloader** releases are built, signed, published and verified, and how the app and the official website find them.

---

## Official Release Channels

- **Official Website:** [https://drop-website-one.vercel.app/](https://drop-website-one.vercel.app/)
- **Latest Release Page:** [https://github.com/malek-hassan-ashour/Drop/releases/latest](https://github.com/malek-hassan-ashour/Drop/releases/latest)
- **All Releases:** [https://github.com/malek-hassan-ashour/Drop/releases](https://github.com/malek-hassan-ashour/Drop/releases)
- **Stable download link:** `https://github.com/malek-hassan-ashour/Drop/releases/latest/download/DROP.apk`
- **GitHub Releases API (used by the in-app updater):**
  - `https://api.github.com/repos/malek-hassan-ashour/Drop/releases/latest`
  - `https://api.github.com/repos/malek-hassan-ashour/Drop/releases`

## Versioning

- **Application ID:** `com.malek.dropdownloader`
- **Single source of truth:** `currentVersion` in [`buildSrc/src/main/kotlin/Version.kt`](../buildSrc/src/main/kotlin/Version.kt). It supplies `versionName` (`vX.Y.Z`) and `versionCode`.
- `app/build.gradle.kts` repeats the code in `defaultConfig` and fails the build when the two disagree, so the number cannot drift.
- **Git tag format:** `vX.Y.Z`, matching `versionName` exactly. The release workflow refuses to publish when the tag and the version inside the APK differ.

## Signing

Every release is signed with the DROP release key.

| Field | Value |
| --- | --- |
| Keystore | `drop-release.keystore` (PKCS12), never committed |
| Alias | `drop` |
| Certificate SHA-256 | `35:F8:AC:C4:8F:40:51:13:A0:56:E7:69:9D:99:DB:20:24:78:54:60:12:52:B7:3E:C0:02:25:40:17:FE:0F:BF` |

The key is held in three repository secrets:

- `DROP_KEYSTORE_BASE64`: the keystore file, base64 encoded
- `DROP_KEYSTORE_PASSWORD`: the keystore password
- `DROP_KEY_PASSWORD`: the key password

`app/build.gradle.kts` reads the signing material from `KEYSTORE_FILE`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` and `KEY_PASSWORD` in the environment, which is how CI supplies it. For a local build, create `keystore.properties` in the repository root instead:

```properties
storeFile=/absolute/path/to/drop-release.keystore
storePassword=...
keyAlias=drop
keyPassword=...
```

`keystore.properties`, `*.keystore` and `*.jks` are all git-ignored. Without either source the release build falls back to the debug keystore, which is only suitable for local testing, and the release workflow stops before publishing because the certificate does not match the expected fingerprint.

> **Note:** builds published before this pipeline existed were signed with a debug key. Android refuses to install an APK over an app with a different signature, so uninstall an older build before installing a release signed with the key above.

## How a release is produced

[`.github/workflows/release.yml`](../.github/workflows/release.yml) does the whole job.

1. Set the new version in `buildSrc/src/main/kotlin/Version.kt` and the matching `versionCode` in `app/build.gradle.kts`, then update `CHANGELOG.md`.
2. Commit and push to `main`.
3. Create and push the tag: `git tag vX.Y.Z` then `git push origin vX.Y.Z`.
4. The workflow decodes the keystore, builds `:app:assembleRelease`, checks the signature against the expected certificate, and checks that the tag matches the version inside the APK.
5. It publishes the release with `gh release create` and attaches:
   - `DROP-vX.Y.Z.apk`: the APK for this version
   - `DROP-vX.Y.Z.apk.sha256`: checksums for both APKs
   - `DROP.apk`: the same APK under a fixed name, so `releases/latest/download/DROP.apk` never breaks
6. Release notes come from the matching section of `CHANGELOG.md`, with install and signing notes added automatically.

Running the workflow by hand (`workflow_dispatch`) builds and checks the APK but publishes nothing; the APK is kept as a workflow artifact.

The other two workflows, [`android.yml`](../.github/workflows/android.yml) and [`android_ci.yml`](../.github/workflows/android_ci.yml), validate the repository and run the unit tests on every push and pull request. They never publish anything.

## Verifying a download

```bash
# checksum
sha256sum -c DROP-vX.Y.Z.apk.sha256

# signature, needs Android build-tools on the PATH
apksigner verify --print-certs DROP-vX.Y.Z.apk
```

`apksigner` must print the certificate SHA-256 from the signing table above. If it prints anything else, delete the file and download it again.

## Release checklist

- [ ] Version in `Version.kt` and `versionCode` in `app/build.gradle.kts` agree
- [ ] `CHANGELOG.md` has a section for the version
- [ ] Unit tests pass on `main`
- [ ] The tagged build published and its assets are attached
- [ ] `releases/latest/download/DROP.apk` resolves
- [ ] The website shows the new release
