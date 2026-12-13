# Download Engine Architecture & Troubleshooting

DROP Downloader embeds a complete on-device media extraction and post-processing pipeline using [`youtubedl-android`](https://github.com/yausername/youtubedl-android) (`io.github.junkfood02.youtubedl-android:0.17.3`).

---

## Engine Components

| Component | Purpose |
| --- | --- |
| **`yt-dlp`** (`library`) | Resolves media metadata, stream URLs, playlists, subtitles, and SponsorBlock chapters; executes standard and custom command templates. |
| **`FFmpeg`** (`ffmpeg`) | Merges separate video and audio streams, converts extracted audio (`MP3`, `M4A`, `Opus`, `FLAC`), and embeds artwork, metadata, and subtitles. |
| **`aria2c`** (`aria2c`) | Optional accelerated multi-connection downloader for supported streams. |

---

## Initialization & Daily Updates

- **Deferred Warm-Up (`App.ensureEngineInitializedBlocking`)**: DROP initializes `YoutubeDL`, `FFmpeg`, and `Aria2c` on a background I/O thread during app startup and guards all engine calls with thread-safe initialization checks so startup stays responsive and download/update requests never race with native extraction setup.
- **Automatic Daily `yt-dlp` Updates (`EngineDailyUpdateWorker`)**: Enabled by default on startup via Android `WorkManager` (`PeriodicWorkRequestBuilder` every 1 day), ensuring extractor fixes stay current without manual intervention.
- **Manual Engine Update**: Available inside **Settings -> Engine** (`Update Download Engine`).

---

## Common Engine Errors & Fixes

### 1. Metadata loads, download fails (HTTP 403 / Sign-in / Extractor change)
- **Cause:** Upstream site extractor changes or expired stream signatures.
- **Fix:** Run **Update Download Engine** in app settings and retry the download. If the issue persists across multiple links on a platform, verify site status on [yt-dlp](https://github.com/yt-dlp/yt-dlp/issues) and submit a [Download Engine Issue](../.github/ISSUE_TEMPLATE/download_engine_issue.yml).

### 2. Engine update fails on startup or in Settings
- **Cause:** Temporary network interruption, DNS/ISP block on GitHub/PyPI endpoints, or insufficient free storage in app cache/files directory.
- **Fix:** Check Internet access (switch Wi-Fi / cellular or test without restrictive DNS/VPN) and ensure sufficient internal storage, then tap **Update Download Engine** again.

### 3. Merging (`FFmpeg`) fails at the end of a download
- **Cause:** Insufficient temporary storage space while muxing large high-bitrate streams, or an incompatible container/codec combination in a custom command.
- **Fix:** Free space in your download/temp directory and test using standard format settings before customizing flags.

### 4. Reporting Engine Issues
When opening a [Download Engine Issue](https://github.com/malekhassan384-ship-it/Drop-Downloader-/issues/new?template=download_engine_issue.yml), always include:
- DROP Downloader version (`v1.1.1` or current) and Android version
- Installed engine (`yt-dlp`) version shown in settings
- Exact copied error log from DROP *(remove any personal cookies or auth tokens first)*
- Whether the failure happens with a single video, playlist, or custom command
