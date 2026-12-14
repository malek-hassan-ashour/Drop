package com.junkfood.seal.util

import android.media.MediaCodecList
import android.os.Build
import android.util.Log
import androidx.annotation.CheckResult
import com.junkfood.seal.App
import com.junkfood.seal.App.Companion.audioDownloadDir
import com.junkfood.seal.App.Companion.context
import com.junkfood.seal.App.Companion.videoDownloadDir
import com.junkfood.seal.Downloader
import com.junkfood.seal.Downloader.onProcessEnded
import com.junkfood.seal.Downloader.onProcessStarted
import com.junkfood.seal.Downloader.onTaskEnded
import com.junkfood.seal.Downloader.onTaskError
import com.junkfood.seal.Downloader.onTaskStarted
import com.junkfood.seal.Downloader.toNotificationId
import com.junkfood.seal.R
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.util.FileUtil.getArchiveFile
import com.junkfood.seal.util.FileUtil.getConfigFile
import com.junkfood.seal.util.FileUtil.getExternalTempDir
import com.junkfood.seal.util.FileUtil.getFileName
import com.junkfood.seal.util.FileUtil.getSdcardTempDir
import com.junkfood.seal.util.FileUtil.moveFilesToSdcard
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.PreferenceUtil.getInt
import com.junkfood.seal.util.PreferenceUtil.getString
import com.junkfood.seal.util.PreferenceUtil.updateBoolean
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object DownloadUtil {

    private val jsonFormat = Json { ignoreUnknownKeys = true }

    private const val TAG = "DownloadUtil"

    const val BASENAME = "%(title).200B"

    const val EXTENSION = ".%(ext)s"

    private const val ID = "[%(id)s]"

    private const val CLIP_TIMESTAMP = "%(section_start)d-%(section_end)d"

    const val OUTPUT_TEMPLATE_DEFAULT = BASENAME + EXTENSION

    const val OUTPUT_TEMPLATE_ID = "$BASENAME $ID$EXTENSION"

    private const val OUTPUT_TEMPLATE_CLIPS = "$BASENAME [$CLIP_TIMESTAMP]$EXTENSION"

    private const val OUTPUT_TEMPLATE_CHAPTERS =
        "chapter:$BASENAME/%(section_number)d - %(section_title).200B$EXTENSION"

    private const val OUTPUT_TEMPLATE_SPLIT = "$BASENAME/$OUTPUT_TEMPLATE_DEFAULT"

    private const val PLAYLIST_TITLE_SUBDIRECTORY_PREFIX = "%(playlist)s/"

    private const val CROP_ARTWORK_COMMAND =
        """--ppa "ffmpeg: -c:v mjpeg -vf crop=\"'if(gt(ih,iw),iw,ih)':'if(gt(iw,ih),ih,iw)'\"""""

    internal fun isYoutubeUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        val host =
            runCatching { java.net.URI(trimmed).host?.lowercase(Locale.ROOT).orEmpty() }
                .getOrDefault("")
        if (host.isNotEmpty()) {
            return host == "youtu.be" ||
                host.endsWith(".youtu.be") ||
                host == "youtube.com" ||
                host.endsWith(".youtube.com") ||
                host == "youtube-nocookie.com" ||
                host.endsWith(".youtube-nocookie.com")
        }
        val lower = trimmed.lowercase(Locale.ROOT)
        return lower.contains("youtube.com/") ||
            lower.contains("youtu.be/") ||
            lower.contains("youtube-nocookie.com/")
    }

    private val extractedProfileLock = Any()
    private val extractedProfileByVideoKey =
        object : LinkedHashMap<String, String>(64, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean =
                size > 64
        }

    internal fun youtubeClientProfilesFor(cookiesEnabled: Boolean): List<String?> =
        if (cookiesEnabled) {
            listOf("tv,web_safari,web,mweb", "mweb,web", null)
        } else {
            listOf("android_vr,mediaconnect", "android_vr,tv_embedded,tv", "tv,web_safari,mweb", null)
        }

    internal fun recordExtractedClientProfile(
        url: String,
        videoInfo: VideoInfo?,
        clientProfile: String?,
    ) {
        val cleaned = clientProfile?.takeIf { it.isNotBlank() } ?: return
        synchronized(extractedProfileLock) {
            url.trim().takeIf { it.isNotEmpty() }?.let { extractedProfileByVideoKey[it] = cleaned }
            videoInfo?.id?.trim()?.takeIf { it.isNotEmpty() }?.let {
                extractedProfileByVideoKey["id:$it"] = cleaned
            }
            videoInfo?.webpageUrl?.trim()?.takeIf { it.isNotEmpty() }?.let {
                extractedProfileByVideoKey[it] = cleaned
            }
            videoInfo?.originalUrl?.trim()?.takeIf { it.isNotEmpty() }?.let {
                extractedProfileByVideoKey[it] = cleaned
            }
        }
    }

    internal fun orderedYoutubeProfilesForDownload(
        url: String,
        videoInfo: VideoInfo?,
        cookiesEnabled: Boolean,
    ): List<String?> {
        val baseProfiles = youtubeClientProfilesFor(cookiesEnabled)
        val recorded =
            synchronized(extractedProfileLock) {
                videoInfo?.id?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    extractedProfileByVideoKey["id:$it"]
                }
                    ?: videoInfo?.originalUrl?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        extractedProfileByVideoKey[it]
                    }
                    ?: videoInfo?.webpageUrl?.trim()?.takeIf { it.isNotEmpty() }?.let {
                        extractedProfileByVideoKey[it]
                    }
                    ?: extractedProfileByVideoKey[url.trim()]
            }
        val compatibleRecorded =
            recorded?.takeIf { prof ->
                !cookiesEnabled || (!prof.contains("android") && !prof.contains("ios"))
            }
        return if (compatibleRecorded != null) {
            (listOf(compatibleRecorded) + baseProfiles).distinct()
        } else {
            baseProfiles
        }
    }

    internal fun clearRecordedClientProfilesForTesting() {
        synchronized(extractedProfileLock) { extractedProfileByVideoKey.clear() }
    }

    internal fun buildYoutubeExtractorArgs(
        url: String,
        playerClients: String?,
        skipTranslatedSubs: Boolean,
    ): String? {
        val parts = mutableListOf<String>()
        if (isYoutubeUrl(url) && !playerClients.isNullOrBlank()) {
            parts.add("player_client=$playerClients")
        }
        if (skipTranslatedSubs) {
            parts.add("skip=translated_subs")
        }
        return if (parts.isEmpty()) null else "youtube:${parts.joinToString(";")}"
    }

    internal fun shouldRetryYoutubeError(url: String, throwable: Throwable): Boolean {
        if (throwable is YoutubeDL.CanceledException) return false
        val lower = (throwable.message ?: "").lowercase(Locale.ROOT)
        val nonRetryable =
            lower.contains("private video") ||
                lower.contains("members-only") ||
                lower.contains("copyright") ||
                lower.contains("download_archive") ||
                lower.contains("this live event will begin") ||
                lower.contains("premieres in")
        if (nonRetryable) return false
        if (isYoutubeUrl(url)) return true
        return UpdateUtil.isExtractorOrOutdatedEngineFailure(throwable) ||
            lower.contains("aria2") ||
            lower.contains("http error") ||
            lower.contains("ffmpeg")
    }

    internal fun isThumbnailPostprocessError(throwable: Throwable): Boolean {
        val lower = (throwable.message ?: "").lowercase(Locale.ROOT)
        return lower.contains("thumbnail") ||
            lower.contains("embedthumbnail") ||
            lower.contains("mutagen") ||
            lower.contains("atomicparsley")
    }

    internal fun isPostprocessOrFfmpegError(throwable: Throwable): Boolean {
        if (isThumbnailPostprocessError(throwable)) return true
        val lower = (throwable.message ?: "").lowercase(Locale.ROOT)
        return lower.contains("postprocessing") ||
            lower.contains("ffmpeg exited") ||
            lower.contains("ffprobe") ||
            lower.contains("embed") ||
            lower.contains("could not write header") ||
            lower.contains("muxing")
    }

    internal fun buildYoutubeFallbackFormatSelector(
        selectedFormatIds: String,
        videoInfo: VideoInfo?,
    ): String {
        val formatsById = videoInfo?.formats.orEmpty().associateBy { it.formatId }
        val selectedHeight =
            selectedFormatIds
                .split("+")
                .mapNotNull { formatsById[it] }
                .firstOrNull { it.containsVideo() }
                ?.height
                ?.toInt()
                ?.takeIf { it > 0 }

        return if (selectedHeight != null) {
            "bv*[height<=$selectedHeight][ext=mp4]+ba[ext=m4a]/bv*[height<=$selectedHeight][ext=webm]+ba[ext=webm]/bv*[height<=$selectedHeight]+ba/b[height<=$selectedHeight]/bv*+ba/b"
        } else {
            "bv*[ext=mp4]+ba[ext=m4a]/bv*[ext=webm]+ba[ext=webm]/bv*+ba/b"
        }
    }

    internal fun buildYoutubeAudioFallbackFormatSelector(
        selectedFormatIds: String,
        videoInfo: VideoInfo?,
    ): String {
        val formatsById = videoInfo?.formats.orEmpty().associateBy { it.formatId }
        val selectedAudio =
            selectedFormatIds
                .split("+")
                .mapNotNull { formatsById[it] }
                .firstOrNull { it.containsAudio() }
        val ext = (selectedAudio?.audioExt ?: selectedAudio?.ext).orEmpty().lowercase(Locale.ROOT)
        val acodec = selectedAudio?.acodec.orEmpty().lowercase(Locale.ROOT)
        return when {
            ext == "webm" || acodec.contains("opus") || acodec.contains("vorbis") ->
                "ba[ext=webm]/ba[acodec*=opus]/ba[ext=m4a]/ba/b"
            ext == "m4a" || ext == "mp4" || acodec.startsWith("mp4a") || acodec.contains("aac") ->
                "ba[ext=m4a]/ba[acodec^=mp4a]/ba/b"
            else -> "ba[ext=m4a]/ba/b"
        }
    }

    private fun YoutubeDLRequest.applyYoutubeExtractorArgs(
        url: String,
        playerClients: String?,
        skipTranslatedSubs: Boolean,
    ): YoutubeDLRequest = apply {
        buildYoutubeExtractorArgs(
                url = url,
                playerClients = playerClients,
                skipTranslatedSubs = skipTranslatedSubs,
            )
            ?.let { addOption("--extractor-args", it) }
    }

    @CheckResult
    fun getPlaylistOrVideoInfo(
        playlistURL: String,
        downloadPreferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
    ): Result<YoutubeDLInfo> {
        App.ensureEngineInitializedBlocking()
        ToastUtil.makeToastSuspend(context.getString(R.string.fetching_playlist_info))
        val profiles =
            if (isYoutubeUrl(playlistURL)) {
                youtubeClientProfilesFor(downloadPreferences.cookies)
            } else {
                listOf<String?>(null)
            }
        var lastResult: Result<YoutubeDLInfo> = Result.failure(IllegalStateException("Unknown error"))
        for ((attemptIndex, clientProfile) in profiles.withIndex()) {
            val attemptResult =
                withScopedCookieFile(
                    targetUrl = playlistURL,
                    preferences = downloadPreferences,
                ) { tempCookieFile, cookieNotice ->
                    if (cookieNotice != null) {
                        Log.w(TAG, cookieNotice)
                    }
                    YoutubeDL.runCatching {
                        val request = YoutubeDLRequest(playlistURL)
                        with(request) {
                            addOption("--flat-playlist")
                            addOption("--dump-single-json")
                            addOption("-o", BASENAME)
                            addOption("-R", "3")
                            addOption("--socket-timeout", "20")
                            if (attemptIndex > 0) {
                                addOption("--no-cache-dir")
                            }
                            downloadPreferences.run {
                                if (extractAudio) {
                                    addOption("-x")
                                }
                                applyFormatSorter(this, toFormatSorter())
                                if (proxy) {
                                    enableProxy(proxyUrl)
                                }
                                if (forceIpv4) {
                                    addOption("-4")
                                }
                                applyCookiesAndUserAgent(tempCookieFile, userAgentString)
                                applyYoutubeExtractorArgs(
                                    url = playlistURL,
                                    playerClients = clientProfile,
                                    skipTranslatedSubs = autoSubtitle && !autoTranslatedSubtitles,
                                )
                                if (restrictFilenames) {
                                    addOption("--restrict-filenames")
                                }
                            }
                        }
                        val output =
                            UpdateUtil.withYtDlpExecutionLock {
                                YoutubeDL.getInstance().execute(request, playlistURL).out
                            }
                        output.run {
                            val playlistInfo = jsonFormat.decodeFromString<PlaylistResult>(this)
                            if (playlistInfo.type != "playlist") {
                                jsonFormat.decodeFromString<VideoInfo>(this).also { info ->
                                    recordExtractedClientProfile(playlistURL, info, clientProfile)
                                }
                            } else playlistInfo
                        }
                    }
                }
            lastResult = attemptResult
            val err = attemptResult.exceptionOrNull() ?: return attemptResult
            if (attemptIndex >= profiles.lastIndex || !shouldRetryYoutubeError(playlistURL, err)) {
                return attemptResult
            }
            Log.w(
                TAG,
                "getPlaylistOrVideoInfo retry after failure with profile=${clientProfile ?: "default"}",
                err,
            )
        }
        return lastResult
    }

    @CheckResult
    private fun getVideoInfo(
        request: YoutubeDLRequest,
        taskKey: String? = null,
    ): Result<VideoInfo> =
        request.runCatching {
            App.ensureEngineInitializedBlocking()
            val response: YoutubeDLResponse =
                UpdateUtil.withYtDlpExecutionLock {
                    YoutubeDL.getInstance().execute(request, taskKey, null)
                }
            jsonFormat.decodeFromString(response.out)
        }

    internal fun buildInfoRequest(
        url: String,
        playlistIndex: Int? = null,
        preferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
        youtubePlayerClients: String? = null,
        noCacheDir: Boolean = false,
        tempCookieFile: File? = null,
    ): YoutubeDLRequest =
        with(preferences) {
            YoutubeDLRequest(url).apply {
                addOption("-o", BASENAME)
                if (restrictFilenames) {
                    addOption("--restrict-filenames")
                }
                if (extractAudio) {
                    addOption("-x")
                }
                if (noCacheDir) {
                    addOption("--no-cache-dir")
                }
                applyFormatSorter(this@with, toFormatSorter())
                applyCookiesAndUserAgent(tempCookieFile, userAgentString)
                if (proxy) {
                    enableProxy(proxyUrl)
                }
                if (forceIpv4) {
                    addOption("-4")
                }
                val skipTranslatedSubs = autoSubtitle && !autoTranslatedSubtitles
                if (autoSubtitle) {
                    addOption("--write-auto-subs")
                }
                applyYoutubeExtractorArgs(
                    url = url,
                    playerClients = youtubePlayerClients,
                    skipTranslatedSubs = skipTranslatedSubs,
                )
                if (playlistIndex != null) {
                    addOption("--playlist-items", playlistIndex)
                    addOption("--dump-json")
                } else {
                    addOption("--dump-single-json")
                }
                addOption("-R", "3")
                addOption("--no-playlist")
                addOption("--socket-timeout", "20")
            }
        }

    @CheckResult
    fun fetchVideoInfoFromUrl(
        url: String,
        playlistIndex: Int? = null,
        taskKey: String? = null,
        preferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
        attemptLogger: ((String) -> Unit)? = null,
    ): Result<VideoInfo> {
        val profiles =
            if (isYoutubeUrl(url)) {
                youtubeClientProfilesFor(preferences.cookies)
            } else {
                listOf<String?>(null)
            }
        var lastResult: Result<VideoInfo> = Result.failure(IllegalStateException("Unknown error"))
        for ((attemptIndex, clientProfile) in profiles.withIndex()) {
            attemptLogger?.invoke(
                "[extract #${attemptIndex + 1}] client=${clientProfile ?: "default"}"
            )
            val attemptResult =
                withScopedCookieFile(
                    targetUrl = url,
                    preferences = preferences,
                ) { tempCookieFile, cookieNotice ->
                    if (cookieNotice != null) {
                        attemptLogger?.invoke("[cookies] $cookieNotice")
                    }
                    val request =
                        buildInfoRequest(
                            url = url,
                            playlistIndex = playlistIndex,
                            preferences = preferences,
                            youtubePlayerClients = clientProfile,
                            noCacheDir = attemptIndex > 0,
                            tempCookieFile = tempCookieFile,
                        )
                    getVideoInfo(request, taskKey)
                }
            lastResult = attemptResult
            val info = attemptResult.getOrNull()
            if (info != null) {
                recordExtractedClientProfile(url, info, clientProfile)
                attemptLogger?.invoke(
                    "[extract #${attemptIndex + 1}] ok: title=\"${info.title}\", formats=${info.formats?.size ?: 0}"
                )
                return attemptResult
            }
            val err = attemptResult.exceptionOrNull() ?: continue
            attemptLogger?.invoke(
                "[extract #${attemptIndex + 1}] error: ${SecretRedactor.redact(err.message ?: err.javaClass.simpleName)}"
            )
            if (attemptIndex >= profiles.lastIndex || !shouldRetryYoutubeError(url, err)) {
                return attemptResult
            }
            Log.w(
                TAG,
                "fetchVideoInfoFromUrl retry after failure with profile=${clientProfile ?: "default"}",
                err,
            )
        }
        return lastResult
    }

    @Serializable
    data class DownloadPreferences(
        val extractAudio: Boolean,
        val createThumbnail: Boolean,
        val downloadPlaylist: Boolean,
        val subdirectoryExtractor: Boolean,
        val subdirectoryPlaylistTitle: Boolean,
        val commandDirectory: String,
        val downloadSubtitle: Boolean,
        val embedSubtitle: Boolean,
        val keepSubtitle: Boolean,
        val subtitleLanguage: String,
        val autoSubtitle: Boolean,
        val autoTranslatedSubtitles: Boolean,
        val convertSubtitle: Int,
        val concurrentFragments: Int,
        val sponsorBlock: Boolean,
        val sponsorBlockCategory: String,
        val cookies: Boolean,
        val aria2c: Boolean,
        val useCustomAudioPreset: Boolean,
        val audioFormat: Int,
        val audioQuality: Int,
        val convertAudio: Boolean,
        val formatSorting: Boolean,
        val sortingFields: String,
        val audioConvertFormat: Int,
        val videoFormat: Int,
        val formatIdString: String,
        val videoResolution: Int,
        val privateMode: Boolean,
        val rateLimit: Boolean,
        val maxDownloadRate: String,
        val privateDirectory: Boolean,
        val cropArtwork: Boolean,
        val sdcard: Boolean,
        val sdcardUri: String,
        val embedThumbnail: Boolean,
        val videoClips: List<VideoClip>,
        val splitByChapter: Boolean,
        val debug: Boolean,
        val proxy: Boolean,
        val proxyUrl: String,
        val newTitle: String,
        val userAgentString: String,
        val outputTemplate: String,
        val useDownloadArchive: Boolean,
        val embedMetadata: Boolean,
        val restrictFilenames: Boolean,
        val supportAv1HardwareDecoding: Boolean,
        val forceIpv4: Boolean,
        val mergeAudioStream: Boolean,
        val mergeToMkv: Boolean,
        val cookieProfileId: Int? = null,
    ) {
        companion object {
            val EMPTY =
                DownloadPreferences(
                    extractAudio = false,
                    createThumbnail = false,
                    downloadPlaylist = false,
                    subdirectoryExtractor = false,
                    subdirectoryPlaylistTitle = false,
                    commandDirectory = "",
                    downloadSubtitle = false,
                    embedSubtitle = false,
                    keepSubtitle = false,
                    subtitleLanguage = "",
                    autoSubtitle = false,
                    autoTranslatedSubtitles = false,
                    convertSubtitle = 0,
                    concurrentFragments = 0,
                    sponsorBlock = false,
                    sponsorBlockCategory = "",
                    cookies = false,
                    aria2c = false,
                    audioFormat = 0,
                    audioQuality = 0,
                    convertAudio = false,
                    formatSorting = false,
                    sortingFields = "",
                    audioConvertFormat = 0,
                    videoFormat = 0,
                    formatIdString = "",
                    videoResolution = 0,
                    privateMode = false,
                    rateLimit = false,
                    maxDownloadRate = "",
                    privateDirectory = false,
                    cropArtwork = false,
                    sdcard = false,
                    sdcardUri = "",
                    embedThumbnail = false,
                    videoClips = emptyList(),
                    splitByChapter = false,
                    debug = false,
                    proxy = false,
                    proxyUrl = "",
                    newTitle = "",
                    userAgentString = "",
                    outputTemplate = "",
                    useDownloadArchive = false,
                    embedMetadata = false,
                    restrictFilenames = false,
                    supportAv1HardwareDecoding = false,
                    forceIpv4 = false,
                    mergeAudioStream = false,
                    mergeToMkv = false,
                    useCustomAudioPreset = false,
                    cookieProfileId = null,
                )

            fun createFromPreferences(cookieProfileId: Int? = null): DownloadPreferences {
                val downloadSubtitle = SUBTITLE.getBoolean()
                val embedSubtitle = EMBED_SUBTITLE.getBoolean()
                return DownloadPreferences(
                    extractAudio = EXTRACT_AUDIO.getBoolean(),
                    createThumbnail = THUMBNAIL.getBoolean(),
                    downloadPlaylist = PLAYLIST.getBoolean(),
                    subdirectoryExtractor = SUBDIRECTORY_EXTRACTOR.getBoolean(),
                    subdirectoryPlaylistTitle = SUBDIRECTORY_PLAYLIST_TITLE.getBoolean(),
                    commandDirectory = COMMAND_DIRECTORY.getString(),
                    downloadSubtitle = downloadSubtitle,
                    embedSubtitle = embedSubtitle,
                    keepSubtitle = KEEP_SUBTITLE_FILES.getBoolean(),
                    subtitleLanguage = SUBTITLE_LANGUAGE.getString(),
                    autoSubtitle = AUTO_SUBTITLE.getBoolean(),
                    autoTranslatedSubtitles = AUTO_TRANSLATED_SUBTITLES.getBoolean(),
                    convertSubtitle = CONVERT_SUBTITLE.getInt(),
                    concurrentFragments = CONCURRENT.getInt(),
                    sponsorBlock = SPONSORBLOCK.getBoolean(),
                    sponsorBlockCategory = PreferenceUtil.getSponsorBlockCategories(),
                    cookies = COOKIES.getBoolean(),
                    aria2c = ARIA2C.getBoolean(),
                    useCustomAudioPreset = USE_CUSTOM_AUDIO_PRESET.getBoolean(),
                    audioFormat = AUDIO_FORMAT.getInt(),
                    audioQuality = AUDIO_QUALITY.getInt(),
                    convertAudio = AUDIO_CONVERT.getBoolean(),
                    formatSorting = FORMAT_SORTING.getBoolean(),
                    sortingFields = SORTING_FIELDS.getString(),
                    audioConvertFormat = PreferenceUtil.getAudioConvertFormat(),
                    videoFormat = PreferenceUtil.getVideoFormat(),
                    formatIdString = "",
                    videoResolution = PreferenceUtil.getVideoResolution(),
                    privateMode = PRIVATE_MODE.getBoolean(),
                    rateLimit = RATE_LIMIT.getBoolean(),
                    maxDownloadRate = PreferenceUtil.getMaxDownloadRate(),
                    privateDirectory = PRIVATE_DIRECTORY.getBoolean(),
                    cropArtwork = CROP_ARTWORK.getBoolean(),
                    sdcard = SDCARD_DOWNLOAD.getBoolean(),
                    sdcardUri = SDCARD_URI.getString(),
                    embedThumbnail = EMBED_THUMBNAIL.getBoolean(),
                    videoClips = emptyList(),
                    splitByChapter = false,
                    debug = DEBUG.getBoolean(),
                    proxy = PROXY.getBoolean(),
                    proxyUrl = PROXY_URL.getString(),
                    newTitle = "",
                    userAgentString =
                        USER_AGENT_STRING.run { if (USER_AGENT.getBoolean()) getString() else "" },
                    outputTemplate = OUTPUT_TEMPLATE.getString(),
                    useDownloadArchive = DOWNLOAD_ARCHIVE.getBoolean(),
                    embedMetadata = EMBED_METADATA.getBoolean(),
                    restrictFilenames = RESTRICT_FILENAMES.getBoolean(),
                    supportAv1HardwareDecoding = checkIfAv1HardwareAccelerated(),
                    forceIpv4 = FORCE_IPV4.getBoolean(),
                    mergeAudioStream = false,
                    mergeToMkv =
                        (downloadSubtitle && embedSubtitle) || MERGE_OUTPUT_MKV.getBoolean(),
                    cookieProfileId = cookieProfileId,
                )
            }
        }
    }

    private val YTDLP_DEST_REGEX = Regex("""Destination:\s+(.+)$""")
    private val YTDLP_ALREADY_REGEX = Regex("""^\[download]\s+(.+?)\s+has already been downloaded""")
    private val YTDLP_MERGER_REGEX = Regex("""^\[Merger]\s+Merging formats into\s+"?(.+?)"?$""")
    private val YTDLP_MOVEFILES_REGEX = Regex("""^\[MoveFiles]\s+Moving file\s+.+?\s+to\s+"?(.+?)"?$""")

    internal fun parseOutputFilePathFromYtdlpLine(line: String): String? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null
        val candidate =
            YTDLP_MOVEFILES_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
                ?: YTDLP_MERGER_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
                ?: YTDLP_DEST_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
                ?: YTDLP_ALREADY_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
                ?: return null
        return candidate.trim().trim('"').takeIf { it.isNotBlank() }
    }

    internal fun isLikelyPlaylistUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return false
        val lower = trimmed.lowercase(Locale.ROOT)
        if (lower.contains("/playlist") || lower.contains("/sets/") || lower.contains("/albums/")) {
            return true
        }
        val hasListParam = Regex("""[?&]list=[^&#]+""").containsMatchIn(lower)
        val hasVideoParam =
            Regex("""[?&]v=[^&#]+""").containsMatchIn(lower) || lower.contains("youtu.be/")
        return hasListParam && !hasVideoParam
    }

    private inline fun <T> withScopedCookieFile(
        targetUrl: String,
        preferences: DownloadPreferences,
        block: (tempCookieFile: File?, cookieNotice: String?) -> T,
    ): T {
        if (!preferences.cookies) {
            return block(null, null)
        }
        val knownUrls =
            runCatching { runBlocking(Dispatchers.IO) { DatabaseUtil.getCookieProfileList() } }
                .getOrDefault(emptyList())
                .associate { it.id to it.url }

        return CookieVault.withTempCookieFileForUrl(
            targetUrl = targetUrl,
            preferredProfileId = preferences.cookieProfileId,
            knownProfileUrls = knownUrls,
        ) { resolution, tempFile ->
            val notice =
                when (resolution) {
                    is CookieResolution.Matched -> null
                    is CookieResolution.Expired ->
                        "Saved cookies for ${resolution.displayUrl} have expired; skipping expired session."
                    is CookieResolution.KeyResetNeeded ->
                        "Encrypted cookie key for ${resolution.displayUrl} was reset; replace session cookies."
                    CookieResolution.NoMatch ->
                        "No saved cookies match target host; skipping --cookies."
                }
            block(tempFile, notice)
        }
    }

    private fun YoutubeDLRequest.applyCookiesAndUserAgent(
        tempCookieFile: File?,
        userAgentString: String,
    ): YoutubeDLRequest = apply {
        if (tempCookieFile != null && tempCookieFile.exists() && tempCookieFile.length() > 0L) {
            addOption("--cookies", tempCookieFile.absolutePath)
        }
        val sanitizedUa = userAgentString.replace("\r", "").replace("\n", "").trim()
        if (sanitizedUa.isNotEmpty()) {
            addOption("--add-header", "User-Agent:$sanitizedUa")
        }
    }

    private fun YoutubeDLRequest.enableProxy(proxyUrl: String): YoutubeDLRequest = apply {
        val sanitized = proxyUrl.trim()
        if (sanitized.isNotEmpty()) {
            addOption("--proxy", sanitized)
        }
    }

    private fun YoutubeDLRequest.useDownloadArchive(): YoutubeDLRequest =
        this.addOption("--download-archive", context.getArchiveFile().absolutePath)

    private fun YoutubeDLRequest.enableAria2c(): YoutubeDLRequest =
        this.addOption("--downloader", "libaria2c.so")

    private fun YoutubeDLRequest.addOptionsForVideoDownloads(
        downloadPreferences: DownloadPreferences,
        videoInfo: VideoInfo? = null,
        overrideFormatSelector: String? = null,
        skipEmbedThumbnail: Boolean = false,
        skipOptionalPostprocessors: Boolean = false,
        includeYoutubeExtractorArgs: Boolean = true,
    ): YoutubeDLRequest =
        this.apply {
            downloadPreferences.run {
                addOption("--add-metadata")
                addOption("--no-embed-info-json")
                if (!overrideFormatSelector.isNullOrBlank()) {
                    addOption("-f", overrideFormatSelector)
                    if (mergeAudioStream) {
                        addOption("--audio-multistreams")
                    }
                } else if (formatIdString.isNotEmpty()) {
                    addOption("-f", formatIdString)
                    if (mergeAudioStream) {
                        addOption("--audio-multistreams")
                    }
                } else {
                    applyFormatSorter(this, toFormatSorter())
                }
                if (downloadSubtitle) {
                    if (autoSubtitle) {
                        addOption("--write-auto-subs")
                        if (includeYoutubeExtractorArgs && !autoTranslatedSubtitles) {
                            addOption("--extractor-args", "youtube:skip=translated_subs")
                        }
                    }
                    subtitleLanguage
                        .takeIf { it.isNotEmpty() }
                        ?.let { addOption("--sub-langs", it) }
                    if (embedSubtitle && !skipOptionalPostprocessors) {
                        addOption("--embed-subs")
                        if (keepSubtitle) {
                            addOption("--write-subs")
                        }
                    } else {
                        addOption("--write-subs")
                    }
                    when (convertSubtitle) {
                        CONVERT_ASS -> addOption("--convert-subs", "ass")
                        CONVERT_SRT -> addOption("--convert-subs", "srt")
                        CONVERT_VTT -> addOption("--convert-subs", "vtt")
                        CONVERT_LRC -> addOption("--convert-subs", "lrc")
                        else -> {}
                    }
                }
                val forceMkv =
                    mergeToMkv ||
                        (overrideFormatSelector == null &&
                            hasIncompatibleMuxContainers(formatIdString, videoInfo))
                if (mergeToMkv) {
                    addOption("--remux-video", "mkv")
                    addOption("--merge-output-format", "mkv")
                } else if (forceMkv) {
                    addOption("--merge-output-format", "mkv")
                } else if (!overrideFormatSelector.isNullOrBlank() || formatIdString.isEmpty()) {
                    addOption("--merge-output-format", "mp4/webm/mkv")
                }
                if (
                    embedThumbnail &&
                        !skipEmbedThumbnail &&
                        !skipOptionalPostprocessors &&
                        !videoInfo?.thumbnail.isNullOrBlank()
                ) {
                    addOption("--embed-thumbnail")
                    addOption("--convert-thumbnails", "jpg")
                }
                if (!skipOptionalPostprocessors && videoClips.isEmpty() && !videoInfo?.chapters.isNullOrEmpty()) {
                    addOption("--embed-chapters")
                }
            }
        }

    private fun hasIncompatibleMuxContainers(
        formatIdString: String,
        videoInfo: VideoInfo?,
    ): Boolean {
        if (!formatIdString.contains("+") || videoInfo == null) return false
        val formatsById = videoInfo.formats.orEmpty().associateBy { it.formatId }
        if (formatsById.isEmpty()) return false
        val parts = formatIdString.split("+").mapNotNull { formatsById[it] }
        if (parts.size < 2) return false
        val videoPart = parts.firstOrNull { it.containsVideo() } ?: return false
        val audioPart = parts.firstOrNull { !it.containsVideo() && it.containsAudio() } ?: return false

        val vExt = (videoPart.videoExt ?: videoPart.ext).orEmpty().lowercase(Locale.ROOT)
        val aExt = (audioPart.audioExt ?: audioPart.ext).orEmpty().lowercase(Locale.ROOT)
        val aCodec = audioPart.acodec.orEmpty().lowercase(Locale.ROOT)
        val vCodec = videoPart.vcodec.orEmpty().lowercase(Locale.ROOT)

        val mp4CompatibleAudio =
            aExt == "m4a" || aExt == "mp4" || aCodec.startsWith("mp4a") || aCodec == "aac"
        val webmCompatibleAudio =
            aExt == "webm" || aCodec.contains("opus") || aCodec.contains("vorbis")

        val isMp4Video =
            vExt == "mp4" ||
                vExt == "m4v" ||
                vExt == "mov" ||
                vCodec.startsWith("avc") ||
                vCodec.contains("h264")
        val isWebmVideo =
            vExt == "webm" || vCodec.startsWith("vp9") || vCodec.startsWith("vp09") || vCodec.startsWith("vp8")

        return (isMp4Video && !mp4CompatibleAudio) || (isWebmVideo && !webmCompatibleAudio)
    }

    @CheckResult
    private fun DownloadPreferences.toAudioFormatSorter(): String =
        this.run {
            if (!useCustomAudioPreset) return@run ""
            val format =
                when (audioFormat) {
                    M4A -> "acodec:aac"
                    OPUS -> "acodec:opus"
                    else -> ""
                }
            val quality =
                when (audioQuality) {
                    HIGH -> "abr~192"
                    MEDIUM -> "abr~128"
                    LOW -> "abr~64"
                    else -> ""
                }
            return@run connectWithDelimiter(format, quality, delimiter = ",")
        }

    @CheckResult
    private fun DownloadPreferences.toVideoFormatSorter(): String =
        this.run {
            val format =
                when (videoFormat) {
                    FORMAT_COMPATIBILITY -> "proto,vcodec:h264,ext"
                    FORMAT_QUALITY ->
                        if (supportAv1HardwareDecoding) {
                            "vcodec:av01"
                        } else {
                            "vcodec:vp9"
                        }

                    else -> ""
                }
            val res =
                when (videoResolution) {
                    1 -> "res:2160"
                    2 -> "res:1440"
                    3 -> "res:1080"
                    4 -> "res:720"
                    5 -> "res:480"
                    6 -> "res:360"
                    7 -> "+res"
                    else -> ""
                }
            val sorter = if (videoFormat == FORMAT_COMPATIBILITY) {
                connectWithDelimiter(format, res, delimiter = ",")
            } else {
                connectWithDelimiter(res, format, delimiter = ",")
            }
            return@run sorter
        }

    private fun YoutubeDLRequest.applyFormatSorter(
        preferences: DownloadPreferences,
        sorter: String,
    ) =
        preferences.run {
            if (formatSorting && sortingFields.isNotEmpty()) addOption("-S", sortingFields)
            else if (sorter.isNotEmpty()) addOption("-S", sorter) else {}
        }

    @CheckResult
    fun DownloadPreferences.toFormatSorter(): String =
        connectWithDelimiter(
            this.toVideoFormatSorter(),
            this.toAudioFormatSorter(),
            delimiter = ",",
        )

    private fun YoutubeDLRequest.addOptionsForAudioDownloads(
        id: String,
        preferences: DownloadPreferences,
        playlistUrl: String,
        overrideFormatSelector: String? = null,
        hasThumbnail: Boolean = true,
        skipOptionalPostprocessors: Boolean = false,
        includeYoutubeExtractorArgs: Boolean = true,
    ): YoutubeDLRequest =
        this.apply {
            with(preferences) {
                addOption("-x")
                if (downloadSubtitle) {
                    addOption("--write-subs")

                    if (autoSubtitle) {
                        addOption("--write-auto-subs")
                        if (includeYoutubeExtractorArgs && !autoTranslatedSubtitles) {
                            addOption("--extractor-args", "youtube:skip=translated_subs")
                        }
                    }
                    subtitleLanguage
                        .takeIf { it.isNotEmpty() }
                        ?.let { addOption("--sub-langs", it) }
                    when (convertSubtitle) {
                        CONVERT_ASS -> addOption("--convert-subs", "ass")
                        CONVERT_SRT -> addOption("--convert-subs", "srt")
                        CONVERT_VTT -> addOption("--convert-subs", "vtt")
                        CONVERT_LRC -> addOption("--convert-subs", "lrc")
                        else -> {}
                    }
                }
                if (!overrideFormatSelector.isNullOrBlank()) {
                    addOption("-f", overrideFormatSelector)
                    if (mergeAudioStream) {
                        addOption("--audio-multistreams")
                    }
                } else if (formatIdString.isNotEmpty()) {
                    addOption("-f", formatIdString)
                    if (mergeAudioStream) {
                        addOption("--audio-multistreams")
                    }
                } else if (convertAudio) {
                    when (audioConvertFormat) {
                        CONVERT_MP3 -> {
                            addOption("--audio-format", "mp3")
                        }

                        CONVERT_M4A -> {
                            addOption("--audio-format", "m4a")
                        }
                    }
                } else {
                    applyFormatSorter(preferences, toAudioFormatSorter())
                }

                if (embedMetadata) {
                    addOption("--embed-metadata")
                    if (hasThumbnail && !skipOptionalPostprocessors) {
                        addOption("--embed-thumbnail")
                        addOption("--convert-thumbnails", "jpg")

                        if (cropArtwork) {
                            val configFile = context.getConfigFile("_${id.hashCode()}")
                            FileUtil.writeContentToFile(CROP_ARTWORK_COMMAND, configFile)
                            addOption("--config", configFile.absolutePath)
                        }
                    }
                }
                addOption("--parse-metadata", "%(release_year,upload_date)s:%(meta_date)s")

                if (playlistUrl.isNotEmpty()) {
                    addOption("--parse-metadata", "%(album,playlist,title)s:%(meta_album)s")
                    addOption("--parse-metadata", "%(track_number,playlist_index)d:%(meta_track)s")
                } else {
                    addOption("--parse-metadata", "%(album,title)s:%(meta_album)s")
                }
            }
        }

    private fun insertInfoIntoDownloadHistory(
        videoInfo: VideoInfo,
        filePaths: List<String>,
    ): List<String> =
        filePaths.onEach {
            DatabaseUtil.insertInfo(videoInfo.toDownloadedVideoInfo(videoPath = it))
        }

    private fun VideoInfo.toDownloadedVideoInfo(
        id: Int = 0,
        videoPath: String,
    ): DownloadedVideoInfo =
        this.run {
            DownloadedVideoInfo(
                id = id,
                videoTitle = title,
                videoAuthor = uploader ?: channel ?: uploaderId.orEmpty(),
                videoUrl = webpageUrl ?: originalUrl.orEmpty(),
                thumbnailUrl = thumbnail.toHttpsUrl(),
                videoPath = videoPath,
                extractor = extractorKey,
            )
        }

    private fun insertSplitChapterIntoHistory(videoInfo: VideoInfo, filePaths: List<String>) =
        filePaths.onEach {
            DatabaseUtil.insertInfo(
                videoInfo.toDownloadedVideoInfo(videoPath = it).copy(videoTitle = it.getFileName())
            )
        }

    internal fun applyMediaFormatOptions(
        request: YoutubeDLRequest,
        videoInfo: VideoInfo,
        playlistUrl: String = "",
        downloadPreferences: DownloadPreferences,
        pathBuilder: StringBuilder = StringBuilder(),
        videoDir: String = "",
        audioDir: String = "",
        overrideFormatSelector: String? = null,
        skipEmbedThumbnail: Boolean = false,
        skipOptionalPostprocessors: Boolean = false,
        includeYoutubeExtractorArgs: Boolean = true,
    ): YoutubeDLRequest =
        request.apply {
            with(downloadPreferences) {
                val isAudioDownload =
                    extractAudio || (formatIdString.isEmpty() && videoInfo.vcodec == "none")
                if (isAudioDownload) {
                    pathBuilder.append(audioDir)
                    addOptionsForAudioDownloads(
                        id = videoInfo.id,
                        preferences = downloadPreferences,
                        playlistUrl = playlistUrl,
                        overrideFormatSelector = overrideFormatSelector,
                        hasThumbnail = !skipEmbedThumbnail && !videoInfo.thumbnail.isNullOrBlank(),
                        skipOptionalPostprocessors = skipOptionalPostprocessors,
                        includeYoutubeExtractorArgs = includeYoutubeExtractorArgs,
                    )
                } else {
                    pathBuilder.append(videoDir)
                    addOptionsForVideoDownloads(
                        downloadPreferences = downloadPreferences,
                        videoInfo = videoInfo,
                        overrideFormatSelector = overrideFormatSelector,
                        skipEmbedThumbnail = skipEmbedThumbnail,
                        skipOptionalPostprocessors = skipOptionalPostprocessors,
                        includeYoutubeExtractorArgs = includeYoutubeExtractorArgs,
                    )
                }
            }
        }

    internal data class DownloadAttemptProfile(
        val youtubePlayerClients: String?,
        val noCacheDir: Boolean = false,
        val forceDisableAria2c: Boolean = false,
        val overrideFormatSelector: String? = null,
        val skipEmbedThumbnail: Boolean = false,
        val skipOptionalPostprocessors: Boolean = false,
    )

    @CheckResult
    fun downloadVideo(
        videoInfo: VideoInfo? = null,
        playlistUrl: String = "",
        playlistItem: Int = 0,
        taskId: String,
        downloadPreferences: DownloadPreferences,
        attemptLogger: ((String) -> Unit)? = null,
        progressCallback: ((Float, Long, String) -> Unit)?,
    ): Result<List<String>> {
        if (videoInfo == null)
            return Result.failure(Throwable(context.getString(R.string.fetch_info_error_msg)))

        runCatching { App.ensureEngineInitializedBlocking() }
            .onFailure { return Result.failure(it) }

        with(downloadPreferences) {
            val url =
                playlistUrl.ifEmpty {
                    videoInfo.originalUrl
                        ?: videoInfo.webpageUrl
                        ?: return Result.failure(
                            Throwable(context.getString(R.string.fetch_info_error_msg))
                        )
                }
            if (useDownloadArchive) {
                val archiveFile = context.getArchiveFile()
                val archiveFileContent = archiveFile.readText()
                if (archiveFileContent.contains("${videoInfo.extractor} ${videoInfo.id}")) {
                    return Result.failure(
                        YoutubeDLException(
                            context.getString(R.string.download_archive_error)
                        )
                    )
                }
            }

            val taskTempDir = FileUtil.getTaskTempDir(taskId)
            val safeTaskDirKey = taskId.hashCode().toString()
            val isYoutube = isYoutubeUrl(url) || isYoutubeUrl(videoInfo.webpageUrl.orEmpty())
            val clientProfiles =
                if (isYoutube) {
                    orderedYoutubeProfilesForDownload(url, videoInfo, cookies)
                } else {
                    listOf<String?>(null)
                }
            val isAudioDownload =
                extractAudio || (formatIdString.isEmpty() && videoInfo.vcodec == "none")
            val fallbackSelector =
                if (formatIdString.isNotBlank()) {
                    if (isAudioDownload) {
                        buildYoutubeAudioFallbackFormatSelector(formatIdString, videoInfo)
                    } else {
                        buildYoutubeFallbackFormatSelector(formatIdString, videoInfo)
                    }
                } else {
                    null
                }

            var effectiveDownloadPath = ""
            var useMediaStoreStaging = false
            var mediaStoreSubDir = "Drop"
            var lastFailure: Throwable? = null

            try {
                var attemptIndex = 0
                var previousErr: Throwable? = null

                while (attemptIndex < clientProfiles.size.coerceAtLeast(1)) {
                    val clientProfile = clientProfiles.getOrNull(attemptIndex)
                    val isRetry = attemptIndex > 0
                    val hadPostprocessError = previousErr?.let(::isPostprocessOrFfmpegError) == true
                    val attemptProfile =
                        DownloadAttemptProfile(
                            youtubePlayerClients = clientProfile,
                            noCacheDir = isRetry,
                            forceDisableAria2c = isRetry,
                            overrideFormatSelector =
                                if (isRetry && !fallbackSelector.isNullOrBlank()) {
                                    fallbackSelector
                                } else {
                                    null
                                },
                            skipEmbedThumbnail = isRetry && (hadPostprocessError || attemptIndex >= 2),
                            skipOptionalPostprocessors =
                                isRetry && (hadPostprocessError || attemptIndex >= 2),
                        )

                    if (isRetry) {
                        FileUtil.clearTempFiles(taskTempDir)
                    }

                    val request = YoutubeDLRequest(url)
                    val pathBuilder = StringBuilder()
                    val outputBuilder = StringBuilder()
                    val capturedOutputPaths =
                        java.util.Collections.synchronizedList(mutableListOf<String>())
                    effectiveDownloadPath = ""
                    useMediaStoreStaging = false
                    mediaStoreSubDir = "Drop"
                    val downloadStartMs = System.currentTimeMillis()
                    var cookieNoticeForAttempt: String? = null

                    val execResult =
                        withScopedCookieFile(
                            targetUrl = url,
                            preferences = this,
                        ) { tempCookieFile, cookieNotice ->
                            cookieNoticeForAttempt = cookieNotice
                            if (cookieNotice != null) {
                                attemptLogger?.invoke("[cookies] $cookieNotice")
                            }
                            request.apply {
                                addOption("--no-mtime")
                                addOption("--socket-timeout", "25")
                                addOption("-R", "5")
                                addOption("--fragment-retries", "10")
                                if (attemptProfile.noCacheDir) {
                                    addOption("--no-cache-dir")
                                }
                                applyCookiesAndUserAgent(tempCookieFile, userAgentString)
                        if (restrictFilenames) {
                            addOption("--restrict-filenames")
                        }
                        if (proxy) {
                            enableProxy(proxyUrl)
                        }
                        if (forceIpv4) {
                            addOption("-4")
                        }
                        if (debug) {
                            addOption("-v")
                        }
                        if (useDownloadArchive) {
                            useDownloadArchive()
                        }

                        if (rateLimit && maxDownloadRate.isNumberInRange(1, 1000000)) {
                            addOption("-r", "${maxDownloadRate}K")
                        }

                        if (playlistItem != 0 && downloadPlaylist) {
                            addOption("--playlist-items", playlistItem)
                            if (subdirectoryPlaylistTitle && !videoInfo.playlist.isNullOrEmpty()) {
                                outputBuilder.append(PLAYLIST_TITLE_SUBDIRECTORY_PREFIX)
                            }
                        } else {
                            addOption("--no-playlist")
                        }

                        val hasAria2c =
                            !attemptProfile.forceDisableAria2c &&
                                aria2c &&
                                File(context.applicationInfo.nativeLibraryDir, "libaria2c.so").exists()
                        if (hasAria2c) {
                            enableAria2c()
                        } else if (concurrentFragments > 1) {
                            addOption("--concurrent-fragments", concurrentFragments.coerceAtMost(4))
                        }

                        applyMediaFormatOptions(
                            request = this,
                            videoInfo = videoInfo,
                            playlistUrl = playlistUrl,
                            downloadPreferences = downloadPreferences,
                            pathBuilder = pathBuilder,
                            videoDir = if (privateDirectory) App.privateDownloadDir else videoDownloadDir,
                            audioDir = if (privateDirectory) App.privateDownloadDir else audioDownloadDir,
                            overrideFormatSelector = attemptProfile.overrideFormatSelector,
                            skipEmbedThumbnail = attemptProfile.skipEmbedThumbnail,
                            skipOptionalPostprocessors = attemptProfile.skipOptionalPostprocessors,
                            includeYoutubeExtractorArgs = false,
                        )

                        val skipTranslatedSubs =
                            (isAudioDownload || downloadSubtitle) &&
                                autoSubtitle &&
                                !autoTranslatedSubtitles
                        applyYoutubeExtractorArgs(
                            url = url,
                            playerClients = attemptProfile.youtubePlayerClients,
                            skipTranslatedSubs = skipTranslatedSubs,
                        )

                        if (sponsorBlock && sponsorBlockCategory.isNotBlank()) {
                            addOption("--sponsorblock-remove", sponsorBlockCategory)
                        }

                        val willEmbedThumbnail =
                            if (isAudioDownload) {
                                embedMetadata &&
                                    !attemptProfile.skipEmbedThumbnail &&
                                    !attemptProfile.skipOptionalPostprocessors &&
                                    !videoInfo.thumbnail.isNullOrBlank()
                            } else {
                                embedThumbnail &&
                                    !attemptProfile.skipEmbedThumbnail &&
                                    !attemptProfile.skipOptionalPostprocessors &&
                                    !videoInfo.thumbnail.isNullOrBlank()
                            }
                        if (createThumbnail && !videoInfo.thumbnail.isNullOrBlank()) {
                            addOption("--write-thumbnail")
                            if (!willEmbedThumbnail) {
                                addOption("--convert-thumbnails", "png")
                            }
                        }
                        if (subdirectoryExtractor && videoInfo.extractorKey.isNotBlank()) {
                            pathBuilder.append("/${videoInfo.extractorKey}")
                        }

                        val configuredDir = File(pathBuilder.toString())

                        if (sdcard) {
                            val sdTemp = context.getSdcardTempDir(safeTaskDirKey)
                            sdTemp.mkdirs()
                            effectiveDownloadPath = sdTemp.absolutePath
                            addOption("-P", effectiveDownloadPath)
                        } else if (privateDirectory) {
                            configuredDir.mkdirs()
                            effectiveDownloadPath = configuredDir.absolutePath
                            addOption("-P", effectiveDownloadPath)
                        } else if (FileUtil.isDirectoryWritable(configuredDir)) {
                            effectiveDownloadPath = configuredDir.absolutePath
                            addOption("-P", effectiveDownloadPath)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            useMediaStoreStaging = true
                            mediaStoreSubDir =
                                buildString {
                                    append("Drop")
                                    if (isAudioDownload) append("/Audio")
                                    if (subdirectoryExtractor && videoInfo.extractorKey.isNotBlank()) {
                                        append("/${videoInfo.extractorKey}")
                                    }
                                }
                            val stagingDir = FileUtil.getStagingDownloadDir(taskId)
                            stagingDir.mkdirs()
                            effectiveDownloadPath = stagingDir.absolutePath
                            addOption("-P", effectiveDownloadPath)
                        } else {
                            val fallbackCandidates =
                                listOfNotNull(
                                    File(App.privateDownloadDir),
                                    context.getExternalFilesDir(
                                        android.os.Environment.DIRECTORY_DOWNLOADS
                                    ),
                                    File(context.filesDir, "downloads"),
                                )
                            val fallbackDir =
                                fallbackCandidates.firstOrNull { FileUtil.isDirectoryWritable(it) }
                                    ?: File(context.filesDir, "downloads").apply { mkdirs() }
                            effectiveDownloadPath = fallbackDir.absolutePath
                            addOption("-P", effectiveDownloadPath)
                        }

                        videoClips.forEach {
                            addOption(
                                "--download-sections",
                                "*%d-%d".format(locale = Locale.US, it.start, it.end),
                            )
                        }
                        if (newTitle.isNotEmpty()) {
                            addCommands(listOf("--replace-in-metadata", "title", ".+", newTitle))
                        }

                        addOption("-P", "temp:${taskTempDir.absolutePath}")

                        if (splitByChapter) {
                            addOption("-o", OUTPUT_TEMPLATE_CHAPTERS)
                            addOption("--split-chapters")
                        }

                        val resolvedTemplate = outputTemplate.ifBlank { OUTPUT_TEMPLATE_ID }
                        val output =
                            if (splitByChapter) {
                                OUTPUT_TEMPLATE_SPLIT
                            } else if (videoClips.isEmpty()) {
                                resolvedTemplate
                            } else {
                                OUTPUT_TEMPLATE_CLIPS
                            }

                        addOption("-o", outputBuilder.append(output).toString())

                        val cmdPreview = SecretRedactor.redact(request.buildCommand().joinToString(" "))
                        attemptLogger?.invoke(
                            "[download #${attemptIndex + 1}] client=${clientProfile ?: "default"} selector=${attemptProfile.overrideFormatSelector ?: formatIdString.ifBlank { "auto" }}"
                        )
                        attemptLogger?.invoke("[cmd] $cmdPreview")
                                for (s in request.buildCommand()) Log.d(TAG, SecretRedactor.redact(s))
                            }

                            request.runCatching {
                                val wrappedCallback: (Float, Long, String) -> Unit = {
                                    progress,
                                    etaInSeconds,
                                    line ->
                                    parseOutputFilePathFromYtdlpLine(line)?.let { parsedPath ->
                                        if (!capturedOutputPaths.contains(parsedPath)) {
                                            capturedOutputPaths.add(parsedPath)
                                        }
                                    }
                                    attemptLogger?.invoke(line)
                                    progressCallback?.invoke(progress, etaInSeconds, line)
                                }
                                UpdateUtil.withYtDlpExecutionLock {
                                    YoutubeDL.getInstance()
                                        .execute(
                                            request = this,
                                            processId = taskId,
                                            callback = wrappedCallback,
                                        )
                                }
                            }
                        }

                    val th = execResult.exceptionOrNull()
                    if (th == null) {
                        val responseOut = SecretRedactor.redact(execResult.getOrNull()?.out.orEmpty())
                        if (responseOut.isNotBlank()) {
                            attemptLogger?.invoke("[stdout] ${responseOut.takeLast(1200)}")
                        }
                        val finishedResult =
                            onFinishDownloading(
                                preferences = this,
                                videoInfo = videoInfo,
                                downloadPath = effectiveDownloadPath,
                                sdcardUri = sdcardUri,
                                sdcardTempDirKey = safeTaskDirKey,
                                useMediaStoreStaging = useMediaStoreStaging,
                                mediaStoreSubDir = mediaStoreSubDir,
                                downloadStartMs = downloadStartMs,
                                capturedOutputPaths = capturedOutputPaths.toList(),
                            ).also { finished ->
                                finished.onFailure { outErr ->
                                    attemptLogger?.invoke(
                                        "[output-error] ${SecretRedactor.redact((outErr.message ?: outErr).toString())}"
                                    )
                                }
                            }
                        taskTempDir.deleteRecursively()
                        if (useMediaStoreStaging && effectiveDownloadPath.isNotBlank()) {
                            runCatching { File(effectiveDownloadPath).deleteRecursively() }
                        }
                        return finishedResult
                    }

                    attemptLogger?.invoke(
                        "[download #${attemptIndex + 1}] failed: ${SecretRedactor.redact(th.message ?: th.javaClass.simpleName)}"
                    )
                    if (th is YoutubeDL.CanceledException) {
                        lastFailure = th
                        return Result.failure(th)
                    }
                    if (
                        sponsorBlock &&
                            th.message?.contains("Unable to communicate with SponsorBlock API") ==
                                true
                    ) {
                        th.printStackTrace()
                        val sbResult =
                            onFinishDownloading(
                                preferences = this,
                                videoInfo = videoInfo,
                                downloadPath = effectiveDownloadPath,
                                sdcardUri = sdcardUri,
                                sdcardTempDirKey = safeTaskDirKey,
                                useMediaStoreStaging = useMediaStoreStaging,
                                mediaStoreSubDir = mediaStoreSubDir,
                                downloadStartMs = downloadStartMs,
                                capturedOutputPaths = capturedOutputPaths.toList(),
                            )
                        taskTempDir.deleteRecursively()
                        return sbResult
                    }

                    lastFailure = th
                    previousErr = th
                    if (
                        attemptIndex >= clientProfiles.lastIndex ||
                            !shouldRetryYoutubeError(url, th)
                    ) {
                        val lowerErr = (th.message ?: "").lowercase(Locale.ROOT)
                        val isAuthErr =
                            lowerErr.contains("401") ||
                                lowerErr.contains("403") ||
                                lowerErr.contains("sign in") ||
                                lowerErr.contains("login") ||
                                lowerErr.contains("cookie") ||
                                lowerErr.contains("unauthorized")
                        val enriched =
                            if (cookieNoticeForAttempt != null && isAuthErr) {
                                YoutubeDLException("$cookieNoticeForAttempt\n${SecretRedactor.redact(th.message.orEmpty())}")
                            } else {
                                th
                            }
                        return Result.failure(enriched)
                    }

                    Log.w(
                        TAG,
                        "downloadVideo retry attempt ${attemptIndex + 1} after failure with profile=${clientProfile ?: "default"}",
                        th,
                    )
                    attemptIndex++
                }
                return Result.failure(lastFailure ?: IllegalStateException("Download failed"))
            } finally {
                // Keep partial .part/.aria2 transfer files if canceled/paused; DownloaderV2.remove() cleans them up.
                if (lastFailure != null && lastFailure !is YoutubeDL.CanceledException) {
                    if (useMediaStoreStaging && effectiveDownloadPath.isNotBlank()) {
                        runCatching { File(effectiveDownloadPath).deleteRecursively() }
                    }
                }
            }
        }
    }

    private fun onFinishDownloading(
        preferences: DownloadPreferences,
        videoInfo: VideoInfo,
        downloadPath: String,
        sdcardUri: String,
        sdcardTempDirKey: String,
        useMediaStoreStaging: Boolean = false,
        mediaStoreSubDir: String = "Drop",
        downloadStartMs: Long = 0L,
        capturedOutputPaths: List<String> = emptyList(),
    ): Result<List<String>> =
        preferences.run {
            val fileName =
                preferences.newTitle.ifEmpty {
                    videoInfo.filename
                        ?: videoInfo.requestedDownloads?.firstOrNull()?.filename
                        ?: videoInfo.title
                }

            Log.d(TAG, "onFinishDownloading: $fileName")
            if (sdcard) {
                moveFilesToSdcard(
                        sdcardUri = sdcardUri,
                        tempPath = context.getSdcardTempDir(sdcardTempDirKey),
                    )
                    .onSuccess {
                        if (privateMode) {
                            return Result.success(emptyList())
                        } else if (splitByChapter) {
                            insertSplitChapterIntoHistory(videoInfo, it)
                        } else {
                            insertInfoIntoDownloadHistory(videoInfo, it)
                        }
                    }
            } else if (useMediaStoreStaging && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                FileUtil.publishFilesToMediaStore(
                        stagingDir = File(downloadPath),
                        relativeSubDir = mediaStoreSubDir,
                    )
                    .onSuccess {
                        if (privateMode) {
                            return Result.success(emptyList())
                        } else if (splitByChapter) {
                            insertSplitChapterIntoHistory(videoInfo, it)
                        } else {
                            insertInfoIntoDownloadHistory(videoInfo, it)
                        }
                    }
            } else {
                val scanned =
                    FileUtil.scanFileToMediaLibraryPostDownload(
                        title = fileName,
                        downloadDir = downloadPath,
                        videoId = videoInfo.id,
                        minLastModifiedMs = if (downloadStartMs > 0L) downloadStartMs - 2_000L else 0L,
                        preferredPaths = capturedOutputPaths,
                    )
                if (scanned.isEmpty()) {
                    Result.failure(
                        IllegalStateException(
                            "Download completed without producing a valid non-empty media file."
                        )
                    )
                } else if (privateMode) {
                    Result.success(emptyList())
                } else {
                    Result.success(
                        if (splitByChapter) {
                            insertSplitChapterIntoHistory(videoInfo, scanned)
                        } else {
                            insertInfoIntoDownloadHistory(videoInfo, scanned)
                        }
                    )
                }
            }
        }

    @CheckResult
    fun executeCustomCommandTask(
        urlString: String,
        taskId: String,
        template: CommandTemplate,
        preferences: DownloadPreferences,
        progressCallback: ((Float, Long, String) -> Unit),
    ): Result<YoutubeDLResponse> {
        val urlList = urlString.split(Regex("[\n ]")).filter { it.isNotBlank() }
        runCatching { App.ensureEngineInitializedBlocking() }
            .onFailure { return Result.failure(it) }

        return withScopedCookieFile(
            targetUrl = urlList.firstOrNull().orEmpty(),
            preferences = preferences,
        ) { tempCookieFile, _ ->
            val request =
                with(preferences) {
                    YoutubeDLRequest(urlList).apply {
                        commandDirectory.takeIf { it.isNotEmpty() }?.let { addOption("-P", it) }
                        addOption("--newline")
                        if (aria2c && File(context.applicationInfo.nativeLibraryDir, "libaria2c.so").exists()) {
                            enableAria2c()
                        }
                        if (useDownloadArchive) {
                            useDownloadArchive()
                        }
                        if (restrictFilenames) {
                            addOption("--restrict-filenames")
                        }
                        addOption(
                            "--config-locations",
                            FileUtil.writeContentToFile(template.template, context.getConfigFile())
                                .absolutePath,
                        )
                        applyCookiesAndUserAgent(tempCookieFile, userAgentString)
                    }
                }

            runCatching {
                UpdateUtil.withYtDlpExecutionLock {
                    YoutubeDL.getInstance()
                        .execute(request = request, processId = taskId, callback = progressCallback)
                }
            }
        }
    }

    suspend fun executeCommandInBackground(
        url: String,
        template: CommandTemplate = PreferenceUtil.getTemplate(),
        downloadPreferences: DownloadPreferences = DownloadPreferences.createFromPreferences(),
    ) {
        downloadPreferences.run {
            val taskId = Downloader.makeKey(url = url, templateName = template.name)
            val notificationId = taskId.toNotificationId()
            val urlList = url.split(Regex("[\n ]")).filter { it.isNotBlank() }

            ToastUtil.makeToastSuspend(context.getString(R.string.start_execute))

            onProcessStarted()
            withContext(Dispatchers.Main) { onTaskStarted(template, url) }
            withScopedCookieFile(
                targetUrl = urlList.firstOrNull().orEmpty(),
                preferences = this,
            ) { tempCookieFile, _ ->
                val request =
                    YoutubeDLRequest(urlList).apply {
                        commandDirectory.takeIf { it.isNotEmpty() }?.let { addOption("-P", it) }
                        addOption("--newline")
                        if (aria2c) {
                            enableAria2c()
                        }
                        if (useDownloadArchive) {
                            useDownloadArchive()
                        }
                        if (restrictFilenames) {
                            addOption("--restrict-filenames")
                        }
                        addOption(
                            "--config-locations",
                            FileUtil.writeContentToFile(template.template, context.getConfigFile())
                                .absolutePath,
                        )
                        applyCookiesAndUserAgent(tempCookieFile, userAgentString)
                    }

                runCatching {
                        App.ensureEngineInitialized()
                        val response =
                            UpdateUtil.withYtDlpExecutionLock {
                                YoutubeDL.getInstance().execute(request = request, processId = taskId) {
                                    progress,
                                    _,
                                    text ->
                                    NotificationUtil.makeNotificationForCustomCommand(
                                        notificationId = notificationId,
                                        taskId = taskId,
                                        progress = progress.toInt(),
                                        templateName = template.name,
                                        taskUrl = url,
                                        text = text,
                                    )
                                    Downloader.updateTaskOutput(
                                        template = template,
                                        url = url,
                                        line = text,
                                        progress = progress,
                                    )
                                }
                            }
                        onTaskEnded(template, url, response.out + "\n" + response.err)
                    }
                    .onFailure {
                        it.printStackTrace()
                        if (it is YoutubeDL.CanceledException) return@onFailure
                        it.message.run {
                            if (isNullOrEmpty()) onTaskEnded(template, url)
                            else onTaskError(this, template, url)
                        }
                    }
            }
            onProcessEnded()
        }
    }

    private fun checkIfAv1HardwareAccelerated(): Boolean {
        if (PreferenceUtil.containsKey(AV1_HARDWARE_ACCELERATED)) {
            return AV1_HARDWARE_ACCELERATED.getBoolean()
        } else {
            val res =
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    false
                } else {
                    MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                        info.supportedTypes.any { it.equals("video/av01", ignoreCase = true) } &&
                            info.isHardwareAccelerated
                    }
                }
            AV1_HARDWARE_ACCELERATED.updateBoolean(res)
            return res
        }
    }
}
