package com.junkfood.seal

import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.TaskFactory
import com.junkfood.seal.download.ThroughputSnapshot
import com.junkfood.seal.ui.page.downloadv2.configure.DownloadDialogViewModel
import com.junkfood.seal.ui.page.downloadv2.configure.FormatSelectionCatalog
import com.junkfood.seal.ui.page.downloadv2.configure.MediaSelectionType
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.Format
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.normalizeInputUrls
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadQualitySelectionTests {

    private class RecordingDownloader : DownloaderV2 {
        val enqueuedTasks = mutableListOf<Task>()

        override val throughputFlow: StateFlow<ThroughputSnapshot> =
            MutableStateFlow(ThroughputSnapshot())

        override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> = SnapshotStateMap()

        override fun cancel(task: Task): Boolean = false

        override fun restart(task: Task) {}

        override fun enqueue(task: Task) {
            enqueuedTasks += task
        }

        override fun enqueue(task: Task, state: Task.State) {
            enqueuedTasks += task
        }

        override fun remove(task: Task): Boolean = false
    }

    private fun sampleVideoInfo(url: String = "https://example.com/watch?v=abc"): VideoInfo {
        val formats =
            listOf(
                Format(
                    formatId = "249",
                    ext = "webm",
                    acodec = "opus",
                    vcodec = "none",
                    abr = 50.0,
                    tbr = 50.0,
                    audioExt = "webm",
                    fileSize = 800_000.0,
                ),
                Format(
                    formatId = "140",
                    ext = "m4a",
                    acodec = "mp4a.40.2",
                    vcodec = "none",
                    abr = 128.0,
                    tbr = 128.0,
                    audioExt = "m4a",
                    fileSize = 2_100_000.0,
                ),
                Format(
                    formatId = "251",
                    ext = "webm",
                    acodec = "opus",
                    vcodec = "none",
                    abr = 160.0,
                    tbr = 160.0,
                    audioExt = "webm",
                    fileSize = 2_600_000.0,
                ),
                Format(
                    formatId = "18",
                    ext = "mp4",
                    acodec = "mp4a.40.2",
                    vcodec = "avc1.42001E",
                    width = 640.0,
                    height = 360.0,
                    fps = 30.0,
                    tbr = 450.0,
                    videoExt = "mp4",
                    fileSize = 6_000_000.0,
                ),
                Format(
                    formatId = "136",
                    ext = "mp4",
                    acodec = "none",
                    vcodec = "avc1.4d401f",
                    width = 1280.0,
                    height = 720.0,
                    fps = 30.0,
                    tbr = 1200.0,
                    videoExt = "mp4",
                    fileSize = 16_000_000.0,
                ),
                Format(
                    formatId = "248",
                    ext = "webm",
                    acodec = "none",
                    vcodec = "vp9",
                    width = 1920.0,
                    height = 1080.0,
                    fps = 30.0,
                    tbr = 2100.0,
                    videoExt = "webm",
                    fileSize = 26_000_000.0,
                ),
                Format(
                    formatId = "137",
                    ext = "mp4",
                    acodec = "none",
                    vcodec = "avc1.640028",
                    width = 1920.0,
                    height = 1080.0,
                    fps = 30.0,
                    tbr = 2500.0,
                    videoExt = "mp4",
                    fileSize = 32_000_000.0,
                ),
            )

        return VideoInfo(
            id = "abc",
            title = "Sample Nature Clip",
            uploader = "Drop Creator",
            extractorKey = "Youtube",
            duration = 120.0,
            originalUrl = url,
            formats = formats,
        )
    }

    @Test
    fun catalog_extractsOnlyAvailableVideoResolutions_andMarksHighestAsBest() {
        val catalog = FormatSelectionCatalog.build(sampleVideoInfo())

        assertEquals(listOf("1080p", "720p", "360p"), catalog.videoOptions.map { it.label })
        assertEquals(MediaSelectionType.VIDEO, catalog.defaultMediaType)
        assertEquals("res_1080", catalog.defaultVideoOptionId)

        val bestVideo = catalog.videoOptions.first()
        assertTrue(bestVideo.isBest)
        assertEquals("137+140", bestVideo.formatIdString)
        assertFalse(catalog.videoOptions[1].isBest)
        assertEquals("136+140", catalog.videoOptions[1].formatIdString)
        assertNull(catalog.videoOptions[2].pairedAudioFormat)
        assertEquals("18", catalog.videoOptions[2].formatIdString)
    }

    @Test
    fun catalog_extractsRealAudioBitrates_andMarksHighestAsBest() {
        val catalog = FormatSelectionCatalog.build(sampleVideoInfo())

        assertEquals(listOf("251", "140", "249"), catalog.audioOptions.map { it.id })
        assertEquals("251", catalog.defaultAudioOptionId)
        assertTrue(catalog.audioOptions.first().isBest)
        assertEquals("WEBM", catalog.audioOptions.first().formatLabel)
        assertEquals("160 kbps", catalog.audioOptions.first().bitrateLabel)
        assertEquals("M4A", catalog.audioOptions[1].formatLabel)
        assertEquals("128 kbps", catalog.audioOptions[1].bitrateLabel)
    }

    @Test
    fun catalog_fallsBackToMuxedStreamForAudio_whenNoAudioOnlyStreamsExist() {
        val muxedOnlyInfo =
            VideoInfo(
                id = "mux1",
                title = "Muxed Video",
                originalUrl = "https://example.com/mux",
                formats =
                    listOf(
                        Format(
                            formatId = "22",
                            ext = "mp4",
                            acodec = "mp4a.40.2",
                            vcodec = "avc1.64001F",
                            height = 720.0,
                            abr = 192.0,
                            tbr = 1500.0,
                        )
                    ),
            )

        val catalog = FormatSelectionCatalog.build(muxedOnlyInfo)
        assertEquals(1, catalog.videoOptions.size)
        assertEquals(1, catalog.audioOptions.size)
        assertTrue(catalog.audioOptions.first().isFromMuxedFallback)
        assertEquals("22", catalog.audioOptions.first().formatIdString)
    }

    @Test
    fun viewModel_requiresExplicitDownloadPress_andPassesSelectedVideoQuality() {
        val url = "https://example.com/watch?v=abc"
        val downloader = RecordingDownloader()
        val info = sampleVideoInfo(url)
        val viewModel =
            DownloadDialogViewModel(
                downloader = downloader,
                infoExtractor = { _, _, _ -> Result.success(info) },
                preferencesProvider = {
                    // Verify global extractAudio = true does NOT override explicit Video selection
                    DownloadUtil.DownloadPreferences.EMPTY.copy(extractAudio = true)
                },
                ioDispatcher = Dispatchers.Unconfined,
                mainDispatcher = Dispatchers.Unconfined,
                externalScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            )

        // 1. User taps Extract Info -> ShowSheet extracts formats, does NOT start download
        viewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(listOf(url)))
        val initialState =
            viewModel.sheetStateFlow.value as? DownloadDialogViewModel.SheetState.FormatSelection
        assertNotNull(initialState)
        assertEquals(MediaSelectionType.VIDEO, initialState!!.selectedMediaType)
        assertEquals("res_1080", initialState.selectedVideoOptionId)
        assertTrue(downloader.enqueuedTasks.isEmpty())

        // 2. Switching between Audio and Video or picking qualities does NOT start download
        viewModel.postAction(
            DownloadDialogViewModel.Action.SelectMediaType(MediaSelectionType.AUDIO)
        )
        viewModel.postAction(DownloadDialogViewModel.Action.SelectAudioQuality("140"))
        assertTrue(downloader.enqueuedTasks.isEmpty())

        viewModel.postAction(
            DownloadDialogViewModel.Action.SelectMediaType(MediaSelectionType.VIDEO)
        )
        viewModel.postAction(DownloadDialogViewModel.Action.SelectVideoQuality("res_720"))
        assertTrue(downloader.enqueuedTasks.isEmpty())

        val beforeDownload =
            viewModel.sheetStateFlow.value as DownloadDialogViewModel.SheetState.FormatSelection
        assertEquals("res_720", beforeDownload.selectedVideoOptionId)

        // 3. Download starts ONLY when user taps Download button
        viewModel.postAction(
            DownloadDialogViewModel.Action.ConfirmFormatDownload(
                DownloadUtil.DownloadPreferences.EMPTY.copy(extractAudio = true)
            )
        )

        assertEquals(1, downloader.enqueuedTasks.size)
        val enqueued = downloader.enqueuedTasks.single()
        assertEquals("136+140", enqueued.preferences.formatIdString)
        assertFalse(enqueued.preferences.extractAudio)

        // 4. Verify exact yt-dlp command flags emitted by DownloadUtil
        val request = YoutubeDLRequest(url)
        DownloadUtil.applyMediaFormatOptions(
            request = request,
            videoInfo = info,
            downloadPreferences = enqueued.preferences,
            videoDir = "/tmp/video",
            audioDir = "/tmp/audio",
        )
        val command = request.buildCommand()
        val fIndex = command.indexOf("-f")
        assertTrue(fIndex >= 0 && command[fIndex + 1] == "136+140")
        assertFalse(command.contains("-x"))
    }

    @Test
    fun viewModel_passesSelectedAudioFormatToYtDlpEngine() {
        val url = "https://example.com/watch?v=abc"
        val downloader = RecordingDownloader()
        val info = sampleVideoInfo(url)
        val viewModel =
            DownloadDialogViewModel(
                downloader = downloader,
                infoExtractor = { _, _, _ -> Result.success(info) },
                preferencesProvider = { DownloadUtil.DownloadPreferences.EMPTY },
                ioDispatcher = Dispatchers.Unconfined,
                mainDispatcher = Dispatchers.Unconfined,
                externalScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            )

        viewModel.postAction(DownloadDialogViewModel.Action.ShowSheet(listOf(url)))
        viewModel.postAction(
            DownloadDialogViewModel.Action.SelectMediaType(MediaSelectionType.AUDIO)
        )
        viewModel.postAction(DownloadDialogViewModel.Action.SelectAudioQuality("140"))
        assertTrue(downloader.enqueuedTasks.isEmpty())

        viewModel.postAction(
            DownloadDialogViewModel.Action.ConfirmFormatDownload(
                DownloadUtil.DownloadPreferences.EMPTY
            )
        )

        assertEquals(1, downloader.enqueuedTasks.size)
        val enqueued = downloader.enqueuedTasks.single()
        assertEquals("140", enqueued.preferences.formatIdString)
        assertTrue(enqueued.preferences.extractAudio)

        val request = YoutubeDLRequest(url)
        DownloadUtil.applyMediaFormatOptions(
            request = request,
            videoInfo = info,
            downloadPreferences = enqueued.preferences,
            videoDir = "/tmp/video",
            audioDir = "/tmp/audio",
        )
        val command = request.buildCommand()
        assertTrue(command.contains("-x"))
        val fIndex = command.indexOf("-f")
        assertTrue(fIndex >= 0 && command[fIndex + 1] == "140")
    }

    @Test
    fun format_withMissingCodecMetadata_detectsVideoAndAudioAccurately() {
        val mp4WithoutCodec = Format(formatId = "mp4_hd", ext = "mp4", width = 1080.0, height = 1920.0)
        assertTrue(mp4WithoutCodec.containsVideo())
        assertFalse(mp4WithoutCodec.isAudioOnly())

        val m4aWithoutCodec = Format(formatId = "m4a_only", ext = "m4a")
        assertFalse(m4aWithoutCodec.containsVideo())
        assertTrue(m4aWithoutCodec.isAudioOnly())
    }

    @Test
    fun applyMediaFormatOptions_addsMkvMergeForIncompatibleContainers_onlyWhenNeeded() {
        val info = sampleVideoInfo()

        val compatibleRequest = YoutubeDLRequest("https://example.com/watch?v=abc")
        DownloadUtil.applyMediaFormatOptions(
            request = compatibleRequest,
            videoInfo = info,
            downloadPreferences =
                DownloadUtil.DownloadPreferences.EMPTY.copy(
                    formatIdString = "136+140",
                    extractAudio = false,
                ),
            videoDir = "/tmp/video",
            audioDir = "/tmp/audio",
        )
        val compatibleCmd = compatibleRequest.buildCommand()
        assertFalse(compatibleCmd.contains("--merge-output-format"))

        val mixedRequest = YoutubeDLRequest("https://example.com/watch?v=abc")
        DownloadUtil.applyMediaFormatOptions(
            request = mixedRequest,
            videoInfo = info,
            downloadPreferences =
                DownloadUtil.DownloadPreferences.EMPTY.copy(
                    formatIdString = "248+140",
                    extractAudio = false,
                ),
            videoDir = "/tmp/video",
            audioDir = "/tmp/audio",
        )
        val mixedCmd = mixedRequest.buildCommand()
        val mergeIndex = mixedCmd.indexOf("--merge-output-format")
        assertTrue(mergeIndex >= 0 && mixedCmd[mergeIndex + 1] == "mkv")
    }

    @Test
    fun catalog_excludesStoryboards_andSupportsContainerOnlyMp4ForVideoAndAudio() {
        val info =
            VideoInfo(
                id = "ig1",
                title = "Reel Clip",
                originalUrl = "https://www.instagram.com/reel/abc/",
                formats =
                    listOf(
                        Format(
                            formatId = "sb0",
                            ext = "mhtml",
                            protocol = "mhtml",
                            vcodec = "images",
                            formatNote = "storyboard",
                            width = 640.0,
                            height = 360.0,
                        ),
                        Format(
                            formatId = "dash_mp4_hd",
                            ext = "mp4",
                            height = 1280.0,
                            tbr = 1800.0,
                        ),
                    ),
            )

        val catalog = FormatSelectionCatalog.build(info)
        assertEquals(listOf("1280p"), catalog.videoOptions.map { it.label })
        assertEquals("dash_mp4_hd", catalog.videoOptions.single().formatIdString)
        assertEquals(1, catalog.audioOptions.size)
        assertTrue(catalog.audioOptions.single().isFromMuxedFallback)
        assertEquals("dash_mp4_hd", catalog.audioOptions.single().formatIdString)
    }

    @Test
    fun parseOutputFilePathFromYtdlpLine_extractsFinalMediaPaths() {
        assertEquals(
            "/storage/emulated/0/Download/Drop/Clip [abc].mp4",
            DownloadUtil.parseOutputFilePathFromYtdlpLine(
                "[download] Destination: /storage/emulated/0/Download/Drop/Clip [abc].mp4"
            ),
        )
        assertEquals(
            "/storage/emulated/0/Download/Drop/Clip [abc].mkv",
            DownloadUtil.parseOutputFilePathFromYtdlpLine(
                "[Merger] Merging formats into \"/storage/emulated/0/Download/Drop/Clip [abc].mkv\""
            ),
        )
        assertEquals(
            "/storage/emulated/0/Download/Drop/Audio/Song [abc].m4a",
            DownloadUtil.parseOutputFilePathFromYtdlpLine(
                "[ExtractAudio] Destination: /storage/emulated/0/Download/Drop/Audio/Song [abc].m4a"
            ),
        )
        assertEquals(
            "/storage/emulated/0/Download/Drop/Clip.mp4",
            DownloadUtil.parseOutputFilePathFromYtdlpLine(
                "[download] /storage/emulated/0/Download/Drop/Clip.mp4 has already been downloaded"
            ),
        )
        assertEquals(
            "/storage/emulated/0/Download/Drop/Moved.mp4",
            DownloadUtil.parseOutputFilePathFromYtdlpLine(
                "[MoveFiles] Moving file \"/tmp/Moved.mp4\" to \"/storage/emulated/0/Download/Drop/Moved.mp4\""
            ),
        )
        assertNull(
            DownloadUtil.parseOutputFilePathFromYtdlpLine(
                "[download]  52.3% of ~  25.00MiB at    3.20MiB/s ETA 00:04"
            )
        )
    }

    @Test
    fun normalizeInputUrls_and_isLikelyPlaylistUrl_handleRealInputs() {
        assertEquals(
            listOf("https://youtu.be/dQw4w9WgXcQ"),
            normalizeInputUrls("Watch this clip https://youtu.be/dQw4w9WgXcQ now"),
        )
        assertEquals(
            listOf("https://youtube.com/watch?v=dQw4w9WgXcQ"),
            normalizeInputUrls("youtube.com/watch?v=dQw4w9WgXcQ"),
        )

        assertTrue(DownloadUtil.isLikelyPlaylistUrl("https://www.youtube.com/playlist?list=PL123"))
        assertTrue(DownloadUtil.isLikelyPlaylistUrl("https://soundcloud.com/user/sets/mix"))
        assertFalse(
            DownloadUtil.isLikelyPlaylistUrl("https://www.youtube.com/watch?v=abc&list=PL123")
        )
        assertFalse(DownloadUtil.isLikelyPlaylistUrl("https://youtu.be/abc?list=PL123"))
    }

    @Test
    fun applyMediaFormatOptions_skipsEmbedThumbnailAndChaptersWhenAbsent() {
        val infoWithoutThumbnailOrChapters =
            VideoInfo(
                id = "no_meta",
                title = "No Meta",
                thumbnail = null,
                chapters = emptyList(),
                formats = listOf(Format(formatId = "18", ext = "mp4", vcodec = "avc1", acodec = "mp4a", height = 360.0)),
            )
        val request = YoutubeDLRequest("https://example.com/v")
        DownloadUtil.applyMediaFormatOptions(
            request = request,
            videoInfo = infoWithoutThumbnailOrChapters,
            downloadPreferences =
                DownloadUtil.DownloadPreferences.EMPTY.copy(
                    formatIdString = "18",
                    embedThumbnail = true,
                ),
            videoDir = "/tmp/video",
            audioDir = "/tmp/audio",
        )
        val cmd = request.buildCommand()
        assertFalse(cmd.contains("--embed-thumbnail"))
        assertFalse(cmd.contains("--embed-chapters"))
    }
}

