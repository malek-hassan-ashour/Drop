# Frequently Asked Questions (FAQ)

---

## General

### What is DROP Downloader?
**DROP Downloader** (`com.malek.dropdownloader`) is a native Android application for downloading video and audio streams from sites supported by `yt-dlp`, processing media locally with `FFmpeg` and `aria2c`, scheduling background downloads, and playing downloaded media with an integrated AndroidX Media3 player.

### Does DROP use external servers or require an account?
No. Extraction, downloading, `FFmpeg` merging, scheduled background jobs, and playback all execute locally on your Android device. There is no cloud backend or sign-in requirement.

### Which Android versions are supported?
DROP supports **Android 7.0 Nougat (API 24)** through **Android 16 (API 36)**.

---

## Downloads & Quality

### Why does a video download fail right after metadata loads?
Video platforms frequently update stream signatures and extraction rules.
1. Open **Settings** in DROP and run **Update Download Engine** (`yt-dlp`).
2. Confirm you have enough free storage for temporary merging (`FFmpeg`) and output files.
3. Verify the link works in [yt-dlp Supported Sites](https://github.com/yt-dlp/yt-dlp/blob/master/supportedsites.md).

### Why are separate video and audio streams merged?
Higher resolutions (such as 1080p, 1440p, or 4K) are typically delivered as separate video-only and audio-only streams. `yt-dlp` downloads both streams and `FFmpeg` combines them locally into one playable file.

### Can I download audio only (MP3, M4A, Opus, FLAC)?
Yes. Enable **Save as audio** in download configuration to extract audio tracks, optionally convert formats via `FFmpeg`, and embed thumbnails, metadata tags, and chapters.

### Can I run custom `yt-dlp` flags?
Yes. Switch to **Custom command** mode to save, reuse, import, or export `yt-dlp` command templates.

---

## Scheduled Downloads

### How do Scheduled Downloads work when the app is closed?
DROP uses Android **WorkManager** and **AlarmManager** along with `BootCompletedReceiver` to persist scheduled tasks across app restarts and device reboots.

### What do the scheduled task statuses mean?
- **Scheduled** — Waiting for the configured date and time.
- **Waiting for Internet** — Due time arrived, waiting for an active network connection.
- **Downloading** — Active download is running via `DownloadService` / worker.
- **Completed** — File finished downloading and was saved to storage.
- **Failed** — Download failed after execution (you can retry or reschedule).
- **Cancelled** — Canceled by the user before completion.

---

## Built-In Media Player

### Does DROP play downloaded videos and audio inside the app?
Yes. DROP includes a Media3 (`ExoPlayer`) video player with full-screen gestures (volume, brightness, seeking), playback speed control, control lock, orientation switching, resume position, and Picture-in-Picture (PiP), plus a background audio player (`AudioPlaybackService`) with notification media controls and an in-app mini-player.

---

## Updates & Security

### How do in-app updates work?
DROP checks [GitHub Releases](https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases/latest) directly. When a newer `versionCode` or version tag is published, DROP downloads the release APK and verifies its **SHA-256** checksum and package signing certificate before requesting Android installation.

### Where can I report a bug or request a feature?
- Open an issue using the [GitHub Issue Templates](https://github.com/malekhassan384-ship-it/Drop-Downloader-/issues/new/choose).
- Join the [Telegram Channel](https://t.me/Sphin_88).
- Contact the developer at `malekhassan384@gmail.com`.
