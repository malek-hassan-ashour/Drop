# Security Policy

## Reporting a Vulnerability

If you discover a security vulnerability in **DROP Downloader** (`com.malek.dropdownloader`) — such as an issue involving APK update signature verification, intent/URI handling, local storage/FileProvider exposure, or embedded engine execution — please report it privately instead of opening a public GitHub issue.

- **Contact Email:** [malekhassan384@gmail.com](mailto:malekhassan384@gmail.com)
- **Subject Prefix:** `[SECURITY] Drop Downloader — <brief summary>`

Please include:
1. App version (`v1.1.1` or commit hash) and Android version.
2. Clear reproduction steps or proof of concept.
3. Impact assessment and any suggested remediation if known.

We will acknowledge receipt and investigate verified security reports promptly before coordinating a public fix and release note.

---

## Verification of Official Releases

Official release APKs are built and signed via [`.github/workflows/release.yml`](.github/workflows/release.yml) and distributed exclusively through:

- [Official GitHub Releases](https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases)
- [Official DROP Website](https://drop-website-one.vercel.app/)

Before installing an APK manually, always verify its `.sha256` checksum as documented in [docs/INSTALLATION.md](docs/INSTALLATION.md). The in-app updater also validates APK signatures and SHA-256 digests automatically prior to installation.
