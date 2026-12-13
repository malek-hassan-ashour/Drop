package com.junkfood.seal

import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.ThroughputSnapshot
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.configure.FormatSelectionCatalog
import com.junkfood.seal.ui.page.downloadv2.configure.MediaSelectionType
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.DownloadUtil.toFormatSorter
import com.junkfood.seal.util.FORMAT_QUALITY
import com.junkfood.seal.util.Format
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.VideoInfo
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YoutubeDownloadFixTests {

    private class FakeDownloader : DownloaderV2 {
        override val throughputFlow: StateFlow<ThroughputSnapshot> =
            MutableStateFlow(ThroughputSnapshot())

        override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> = SnapshotStateMap()

        override fun cancel(task: Task): Boolean = false

        override fun restart(task: Task) {}

        override fun enqueue(task: Task) {}

        override fun enqueue(task: Task, state: Task.State) {}

        override fun remove(task: Task): Boolean = false
    }

    @Test
    fun isYoutubeUrl_detectsStandardShortsMusicAndRejectsOtherHosts() {
        assertTrue(DownloadUtil.isYoutubeUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertTrue(DownloadUtil.isYoutubeUrl("https://youtu.be/dQw4w9WgXcQ?si=xyz"))
        assertTrue(DownloadUtil.isYoutubeUrl("https://youtube.com/shorts/abc123"))
        assertTrue(DownloadUtil.isYoutubeUrl("https://m.youtube.com/live/xyz789"))
        assertTrue(DownloadUtil.isYoutubeUrl("https://music.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertTrue(DownloadUtil.isYoutubeUrl("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ"))

        assertFalse(DownloadUtil.isYoutubeUrl("https://www.instagram.com/reel/abc/"))
        assertFalse(DownloadUtil.isYoutubeUrl("https://vimeo.com/12345"))
        assertFalse(DownloadUtil.isYoutubeUrl("https://notyoutube.com/watch?v=123"))
    }

    @Test
    fun buildYoutubeExtractorArgs_mergesClientAndSkipTranslatedSubsWithoutOverwriting() {
        val merged =
            DownloadUtil.buildYoutubeExtractorArgs(
                url = "https://www.youtube.com/watch?v=abc",
                playerClients = "android_vr,tv,web_safari,web",
                skipTranslatedSubs = true,
            )
        assertEquals("youtube:player_client=android_vr,tv,web_safari,web;skip=translated_subs", merged)

        val nonYoutubeWithSubSkip =
            DownloadUtil.buildYoutubeExtractorArgs(
                url = "https://vimeo.com/12345",
                playerClients = "android_vr,tv",
                skipTranslatedSubs = true,
            )
        assertEquals("youtube:skip=translated_subs", nonYoutubeWithSubSkip)

        val nothingNeeded =
            DownloadUtil.buildYoutubeExtractorArgs(
                url = "https://vimeo.com/12345",
                playerClients = "android_vr,tv",
                skipTranslatedSubs = false,
            )
        assertNull(nothingNeeded)
    }

    @Test
    fun youtubeClientProfiles_respectCookiesCompatibility_andAlignWithExtraction() {
        DownloadUtil.clearRecordedClientProfilesForTesting()
        val noCookies = DownloadUtil.youtubeClientProfilesFor(cookiesEnabled = false)
        assertEquals("android_vr,mediaconnect", noCookies.first())
        assertNull(noCookies.last())

        val withCookies = DownloadUtil.youtubeClientProfilesFor(cookiesEnabled = true)
        assertFalse(withCookies.filterNotNull().any { it.contains("android") || it.contains("ios") })
        assertEquals("tv,web_safari,web,mweb", withCookies.first())
        assertNull(withCookies.last())

        val ytUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
        val info = VideoInfo(id = "dQw4w9WgXcQ", webpageUrl = ytUrl)
        DownloadUtil.recordExtractedClientProfile(ytUrl, info, "android_vr,tv_embedded,tv")
        val orderedForDownload =
            DownloadUtil.orderedYoutubeProfilesForDownload(ytUrl, info, cookiesEnabled = false)
        assertEquals("android_vr,tv_embedded,tv", orderedForDownload.first())
        assertEquals(noCookies.size, orderedForDownload.size)

        // When cookies are later enabled, incompatible android profile from earlier extraction is ignored
        val orderedWithCookies =
            DownloadUtil.orderedYoutubeProfilesForDownload(ytUrl, info, cookiesEnabled = true)
        assertEquals("tv,web_safari,web,mweb", orderedWithCookies.first())
        DownloadUtil.clearRecordedClientProfilesForTesting()
    }

    @Test
    fun buildInfoRequest_emitsSingleCombinedExtractorArgsOption() {
        val prefs =
            DownloadUtil.DownloadPreferences.EMPTY.copy(
                autoSubtitle = true,
                autoTranslatedSubtitles = false,
                videoFormat = FORMAT_QUALITY,
                supportAv1HardwareDecoding = false,
            )
        val req =
            DownloadUtil.buildInfoRequest(
                url = "https://youtu.be/dQw4w9WgXcQ",
                preferences = prefs,
                youtubePlayerClients = "android_vr,mediaconnect",
                noCacheDir = true,
            )
        val cmd = req.buildCommand()
        assertEquals(1, cmd.count { it == "--extractor-args" })
        val idx = cmd.indexOf("--extractor-args")
        assertEquals(
            "youtube:player_client=android_vr,mediaconnect;skip=translated_subs",
            cmd[idx + 1],
        )
        assertTrue(cmd.contains("--no-cache-dir"))
        // Standard vp9 sorter (not HDR-only vp9.2)
        val sorterIdx = cmd.indexOf("-S")
        assertTrue(sorterIdx >= 0 && cmd[sorterIdx + 1] == "vcodec:vp9")
        assertFalse(prefs.toFormatSorter().contains("vp9.2"))
    }

    @Test
    fun applyMediaFormatOptions_convertsWebpThumbnailsToJpgAndPreservesSafeMergeOnRetry() {
        val info =
            VideoInfo(
                id = "yt1",
                title = "Sample YT",
                thumbnail = "https://i.ytimg.com/vi_webp/yt1/maxresdefault.webp",
                formats =
                    listOf(
                        Format(
                            formatId = "137",
                            ext = "mp4",
                            vcodec = "avc1",
                            acodec = "none",
                            height = 1080.0,
                        ),
                        Format(
                            formatId = "140",
                            ext = "m4a",
                            vcodec = "none",
                            acodec = "mp4a.40.2",
                            abr = 128.0,
                        ),
                        Format(
                            formatId = "251",
                            ext = "webm",
                            vcodec = "none",
                            acodec = "opus",
                            abr = 160.0,
                        ),
                    ),
            )
        val req = YoutubeDLRequest("https://www.youtube.com/watch?v=yt1")
        DownloadUtil.applyMediaFormatOptions(
            request = req,
            videoInfo = info,
            downloadPreferences =
                DownloadUtil.DownloadPreferences.EMPTY.copy(
                    formatIdString = "137+140",
                    embedThumbnail = true,
                ),
            videoDir = "/tmp/video",
            audioDir = "/tmp/audio",
        )
        val cmd = req.buildCommand()
        assertTrue(cmd.contains("--embed-thumbnail"))
        val convIdx = cmd.indexOf("--convert-thumbnails")
        assertTrue(convIdx >= 0 && cmd[convIdx + 1] == "jpg")
        assertFalse(cmd.contains("--merge-output-format"))

        // Incompatible mux pair (mp4 + opus/webm) forces mkv
        val incompatibleReq = YoutubeDLRequest("https://www.youtube.com/watch?v=yt1")
        DownloadUtil.applyMediaFormatOptions(
            request = incompatibleReq,
            videoInfo = info,
            downloadPreferences =
                DownloadUtil.DownloadPreferences.EMPTY.copy(formatIdString = "137+251"),
            videoDir = "/tmp/video",
            audioDir = "/tmp/audio",
        )
        val incompatCmd = incompatibleReq.buildCommand()
        val incompatMergeIdx = incompatCmd.indexOf("--merge-output-format")
        assertEquals("mkv", incompatCmd[incompatMergeIdx + 1])

        // Fallback retry with overrideFormatSelector still passes safe mp4/webm/mkv merge format
        val retryReq = YoutubeDLRequest("https://www.youtube.com/watch?v=yt1")
        DownloadUtil.applyMediaFormatOptions(
            request = retryReq,
            videoInfo = info,
            downloadPreferences =
                DownloadUtil.DownloadPreferences.EMPTY.copy(formatIdString = "137+140"),
            videoDir = "/tmp/video",
            audioDir = "/tmp/audio",
            overrideFormatSelector = "bv*[height<=1080][ext=mp4]+ba[ext=m4a]/bv*+ba/b",
        )
        val retryCmd = retryReq.buildCommand()
        val retryMergeIdx = retryCmd.indexOf("--merge-output-format")
        assertTrue(retryMergeIdx >= 0 && retryCmd[retryMergeIdx + 1] == "mp4/webm/mkv")
    }

    @Test
    fun audioFallbackAndOptions_overrideFormatSelectorAndSkipBrokenPostprocessorsOnRetry() {
        val info =
            VideoInfo(
                id = "yt_aud",
                title = "Audio YT",
                thumbnail = "https://i.ytimg.com/vi/yt_aud/hqdefault.jpg",
                formats =
                    listOf(
                        Format(
                            formatId = "251",
                            ext = "webm",
                            vcodec = "none",
                            acodec = "opus",
                            abr = 160.0,
                        ),
                        Format(
                            formatId = "140",
                            ext = "m4a",
                            vcodec = "none",
                            acodec = "mp4a.40.2",
                            abr = 128.0,
                        ),
                    ),
            )
        val opusFallback = DownloadUtil.buildYoutubeAudioFallbackFormatSelector("251", info)
        assertTrue(opusFallback.startsWith("ba[ext=webm]/"))
        val m4aFallback = DownloadUtil.buildYoutubeAudioFallbackFormatSelector("140", info)
        assertTrue(m4aFallback.startsWith("ba[ext=m4a]/"))

        val retryAudioReq = YoutubeDLRequest("https://www.youtube.com/watch?v=yt_aud")
        DownloadUtil.applyMediaFormatOptions(
            request = retryAudioReq,
            videoInfo = info,
            downloadPreferences =
                DownloadUtil.DownloadPreferences.EMPTY.copy(
                    extractAudio = true,
                    formatIdString = "251",
                    embedMetadata = true,
                ),
            videoDir = "/tmp/video",
            audioDir = "/tmp/audio",
            overrideFormatSelector = opusFallback,
            skipEmbedThumbnail = true,
            skipOptionalPostprocessors = true,
        )
        val cmd = retryAudioReq.buildCommand()
        val fIdx = cmd.indexOf("-f")
        assertEquals(opusFallback, cmd[fIdx + 1])
        assertFalse(cmd.contains("--embed-thumbnail"))
        assertTrue(cmd.contains("-x"))
        assertTrue(DownloadUtil.isPostprocessOrFfmpegError(IllegalStateException("ERROR: Postprocessing: ffmpeg exited with code 1")))
    }

    @Test
    fun buildYoutubeFallbackFormatSelector_preservesLowAndHighQualityHeightCaps() {
        val info =
            VideoInfo(
                id = "yt2",
                formats =
                    listOf(
                        Format(formatId = "18", ext = "mp4", vcodec = "avc1", acodec = "mp4a", height = 360.0),
                        Format(formatId = "136", ext = "mp4", vcodec = "avc1", acodec = "none", height = 720.0),
                        Format(formatId = "137", ext = "mp4", vcodec = "avc1", acodec = "none", height = 1080.0),
                        Format(formatId = "140", ext = "m4a", vcodec = "none", acodec = "mp4a", abr = 128.0),
                    ),
            )
        val lowFallback = DownloadUtil.buildYoutubeFallbackFormatSelector("18", info)
        assertTrue(lowFallback.startsWith("bv*[height<=360][ext=mp4]+ba[ext=m4a]/"))
        assertTrue(lowFallback.endsWith("/bv*+ba/b"))

        val highFallback = DownloadUtil.buildYoutubeFallbackFormatSelector("137+140", info)
        assertTrue(highFallback.startsWith("bv*[height<=1080][ext=mp4]+ba[ext=m4a]/"))
        assertTrue(highFallback.endsWith("/bv*+ba/b"))
    }

    @Test
    fun catalog_prefersHttpsDashOverHlsM3u8_andStandardAudioOverDrc() {
        val info =
            VideoInfo(
                id = "yt3",
                title = "Stream Priority Test",
                formats =
                    listOf(
                        Format(
                            formatId = "270",
                            ext = "mp4",
                            vcodec = "avc1.640028",
                            acodec = "none",
                            height = 1080.0,
                            fps = 30.0,
                            tbr = 3500.0,
                            protocol = "m3u8_native",
                        ),
                        Format(
                            formatId = "137",
                            ext = "mp4",
                            vcodec = "avc1.640028",
                            acodec = "none",
                            height = 1080.0,
                            fps = 30.0,
                            tbr = 2800.0,
                            protocol = "https",
                        ),
                        Format(
                            formatId = "140-drc",
                            ext = "m4a",
                            vcodec = "none",
                            acodec = "mp4a.40.2",
                            abr = 129.0,
                            tbr = 129.0,
                        ),
                        Format(
                            formatId = "140",
                            ext = "m4a",
                            vcodec = "none",
                            acodec = "mp4a.40.2",
                            abr = 128.0,
                            tbr = 128.0,
                        ),
                    ),
            )
        val catalog = FormatSelectionCatalog.build(info)
        val option1080 = catalog.videoOptions.single { it.height == 1080 }
        assertEquals("137", option1080.videoFormat.formatId)
        assertEquals("140", option1080.pairedAudioFormat?.formatId)
        assertEquals("140", catalog.audioOptions.first().format.formatId)
    }

    @Test
    fun updateUtil_detectsNewYoutubeSabrBotAndPoTokenErrors() {
        assertTrue(UpdateUtil.isExtractorOrOutdatedEngineFailureMessage("ERROR: Failed to extract any player response"))
        assertTrue(UpdateUtil.isExtractorOrOutdatedEngineFailureMessage("WARNING: YouTube is forcing SABR streaming"))
        assertTrue(UpdateUtil.isExtractorOrOutdatedEngineFailureMessage("ERROR: GVS PO Token required"))
        assertTrue(UpdateUtil.isExtractorOrOutdatedEngineFailureMessage("Sign in to confirm you\u2019re not a bot"))
        assertTrue(UpdateUtil.isExtractorOrOutdatedEngineFailureMessage("ERROR: Only images are available for download"))
        assertTrue(UpdateUtil.isExtractorOrOutdatedEngineFailureMessage("No supported JavaScript runtime could be found"))
    }

    @Test
    fun errorClassifier_extractsRealErrorLineInsteadOfWarning_andPreservesStderr() {
        val rawStderr =
            "WARNING: [youtube] Some minor warning first\n" +
                "WARNING: [youtube] Another warning\n" +
                "ERROR: [youtube] abc123: HTTP Error 403: Forbidden"
        val summary = com.junkfood.seal.download.extractPrimaryErrorSummary(rawStderr)
        assertEquals("ERROR: [youtube] abc123: HTTP Error 403: Forbidden", summary)
        val errInfo = com.junkfood.seal.download.classifyDownloadError(IllegalStateException(rawStderr))
        assertEquals("ERROR: [youtube] abc123: HTTP Error 403: Forbidden", errInfo.causeText)
        assertTrue(errInfo.technicalDetails.startsWith("WARNING: [youtube] Some minor warning first"))
    }

    @Test
    fun dialogViewModel_selfHealsAndRetriesWhenYoutubeExtractionFailsInitially() {
        var extractCalls = 0
        var healCalls = 0
        val info =
            VideoInfo(
                id = "yt_heal",
                title = "Recovered Video",
                originalUrl = "https://www.youtube.com/watch?v=yt_heal",
                formats =
                    listOf(
                        Format(
                            formatId = "18",
                            ext = "mp4",
                            vcodec = "avc1",
                            acodec = "mp4a.40.2",
                            height = 360.0,
                        )
                    ),
            )
        val viewModel =
            DownloadDialogViewModel(
                downloader = FakeDownloader(),
                infoExtractor = { _, _, _ ->
                    extractCalls++
                    if (extractCalls == 1) {
                        Result.failure(IllegalStateException("ERROR: [youtube] yt_heal: Failed to extract any player response"))
                    } else {
                        Result.success(info)
                    }
                },
                preferencesProvider = { DownloadUtil.DownloadPreferences.EMPTY },
                selfHealer = {
                    healCalls++
                    true
                },
                ioDispatcher = Dispatchers.Unconfined,
                mainDispatcher = Dispatchers.Unconfined,
                externalScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            )

        viewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(listOf("https://www.youtube.com/watch?v=yt_heal")))

        assertEquals(2, extractCalls)
        assertEquals(1, healCalls)
        val state = viewModel.sheetStateFlow.value as DownloadDialogViewModel.SheetState.FormatSelection
        assertEquals(MediaSelectionType.VIDEO, state.selectedMediaType)
        assertEquals("Recovered Video", state.videoInfo.title)
    }

    @Test
    fun fileUtil_filtersZeroByteAndAuxiliaryFiles_andParsesYtdlpOutputPaths() {
        val tempDir = java.nio.file.Files.createTempDirectory("drop_media_check").toFile()
        try {
            val emptyMp4 = java.io.File(tempDir, "broken [yt9].mp4").apply { createNewFile() }
            val partFile = java.io.File(tempDir, "partial [yt9].mp4.part").apply { writeBytes(byteArrayOf(1, 2)) }
            val thumbWebp = java.io.File(tempDir, "thumb [yt9].webp").apply { writeBytes(byteArrayOf(1, 2)) }
            val validMkv = java.io.File(tempDir, "movie [yt9].mkv").apply { writeBytes(byteArrayOf(5, 6, 7, 8)) }

            assertFalse(com.junkfood.seal.util.FileUtil.isValidFinalMediaFile(emptyMp4))
            assertFalse(com.junkfood.seal.util.FileUtil.isValidFinalMediaFile(partFile))
            assertFalse(com.junkfood.seal.util.FileUtil.isValidFinalMediaFile(thumbWebp))
            assertTrue(com.junkfood.seal.util.FileUtil.isValidFinalMediaFile(validMkv))

            val scanned =
                com.junkfood.seal.util.FileUtil.selectValidMediaPathsInDir(
                    title = "movie",
                    downloadDir = tempDir.absolutePath,
                    videoId = "yt9",
                    preferredPaths = listOf(emptyMp4.absolutePath, validMkv.absolutePath),
                )
            assertEquals(listOf(validMkv.absolutePath), scanned)

            assertEquals(
                "/storage/emulated/0/Download/Drop/Video [abc].mkv",
                DownloadUtil.parseOutputFilePathFromYtdlpLine(
                    "[Merger] Merging formats into \"/storage/emulated/0/Download/Drop/Video [abc].mkv\""
                ),
            )
            assertEquals(
                "/tmp/audio/Track [abc].m4a",
                DownloadUtil.parseOutputFilePathFromYtdlpLine(
                    "[download] Destination: /tmp/audio/Track [abc].m4a"
                ),
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
