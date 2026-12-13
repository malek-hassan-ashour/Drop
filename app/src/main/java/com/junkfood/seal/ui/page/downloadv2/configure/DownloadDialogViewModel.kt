package com.junkfood.seal.ui.page.downloadv2.configure

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.junkfood.seal.database.objects.CommandTemplate
import com.junkfood.seal.download.DownloaderV2
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.TaskFactory
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.PlaylistResult
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.VideoInfo
import com.junkfood.seal.util.normalizeInputUrls
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "DownloadDialogViewModel"

class DownloadDialogViewModel(
    private val downloader: DownloaderV2,
    private val infoExtractor: suspend (
        url: String,
        preferences: DownloadUtil.DownloadPreferences,
        taskKey: String,
    ) -> Result<VideoInfo> = { url, prefs, taskKey ->
        DownloadUtil.fetchVideoInfoFromUrl(
            url = url,
            preferences = prefs.copy(extractAudio = false),
            taskKey = taskKey,
        )
    },
    private val preferencesProvider: () -> DownloadUtil.DownloadPreferences = {
        DownloadUtil.DownloadPreferences.createFromPreferences()
    },
    private val selfHealer: suspend () -> Boolean = {
        UpdateUtil.trySelfHealEngineIfNeeded()
    },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main,
    private val externalScope: CoroutineScope? = null,
) : ViewModel() {

    private val activeScope: CoroutineScope
        get() = externalScope ?: viewModelScope

    sealed interface SelectionState {
        data object Idle : SelectionState

        data class PlaylistSelection(val result: PlaylistResult) : SelectionState

        data class FormatSelection(val info: VideoInfo) : SelectionState
    }

    sealed interface SheetState {
        data object InputUrl : SheetState

        data class Configure(val urlList: List<String>) : SheetState

        data class Loading(val taskKey: String, val job: Job, val url: String = "") : SheetState

        data class FormatSelection(
            val url: String,
            val videoInfo: VideoInfo,
            val catalog: ExtractedFormatCatalog,
            val selectedMediaType: MediaSelectionType,
            val selectedVideoOptionId: String?,
            val selectedAudioOptionId: String?,
            val downloadSubtitles: Boolean,
            val createThumbnail: Boolean,
        ) : SheetState

        data class Error(val action: Action, val throwable: Throwable) : SheetState
    }

    sealed interface SheetValue {
        data object Expanded : SheetValue

        data object Hidden : SheetValue
    }

    sealed interface Action {
        data object HideSheet : Action

        data class ShowSheet(val urlList: List<String>? = null) : Action

        data class ProceedWithURLs(val urlList: List<String>) : Action

        data object Reset : Action

        data class ExtractMediaInfo(
            val url: String,
            val preferences: DownloadUtil.DownloadPreferences? = null,
        ) : Action

        data class SelectMediaType(val mediaType: MediaSelectionType) : Action

        data class SelectVideoQuality(val optionId: String) : Action

        data class SelectAudioQuality(val optionId: String) : Action

        data class ToggleSubtitles(val enabled: Boolean) : Action

        data class ToggleThumbnail(val enabled: Boolean) : Action

        data class ConfirmFormatDownload(
            val preferences: DownloadUtil.DownloadPreferences? = null
        ) : Action

        data class FetchPlaylist(
            val url: String,
            val preferences: DownloadUtil.DownloadPreferences,
        ) : Action

        data class FetchFormats(
            val url: String,
            val audioOnly: Boolean,
            val preferences: DownloadUtil.DownloadPreferences,
        ) : Action

        data class DownloadWithPreset(
            val urlList: List<String>,
            val preferences: DownloadUtil.DownloadPreferences,
        ) : Action

        data class RunCommand(
            val url: String,
            val template: CommandTemplate,
            val preferences: DownloadUtil.DownloadPreferences,
        ) : Action

        data object Cancel : Action
    }

    private val mSelectionStateFlow: MutableStateFlow<SelectionState> =
        MutableStateFlow(SelectionState.Idle)
    private val mSheetStateFlow: MutableStateFlow<SheetState> =
        MutableStateFlow(SheetState.InputUrl)
    private val mSheetValueFlow: MutableStateFlow<SheetValue> = MutableStateFlow(SheetValue.Hidden)

    val selectionStateFlow = mSelectionStateFlow.asStateFlow()
    val sheetStateFlow = mSheetStateFlow.asStateFlow()
    val sheetValueFlow = mSheetValueFlow.asStateFlow()

    private val sheetState
        get() = sheetStateFlow.value

    fun postAction(action: Action) {
        with(action) {
            when (this) {
                is Action.ProceedWithURLs -> proceedWithUrls(this)
                is Action.ExtractMediaInfo -> extractMediaInfo(this)
                is Action.SelectMediaType -> selectMediaType(mediaType)
                is Action.SelectVideoQuality -> selectVideoQuality(optionId)
                is Action.SelectAudioQuality -> selectAudioQuality(optionId)
                is Action.ToggleSubtitles -> toggleSubtitles(enabled)
                is Action.ToggleThumbnail -> toggleThumbnail(enabled)
                is Action.ConfirmFormatDownload -> confirmFormatDownload(preferences)
                is Action.FetchFormats -> fetchFormat(this)
                is Action.FetchPlaylist -> fetchPlaylist(this)
                is Action.DownloadWithPreset -> downloadWithPreset(urlList, preferences)
                is Action.RunCommand -> runCommand(url, template, preferences)
                Action.HideSheet -> hideDialog()
                is Action.ShowSheet -> showDialog(this)
                Action.Cancel -> cancel()
                Action.Reset -> resetSelectionState()
            }
        }
    }

    private fun cleanUrlList(rawList: List<String>?): List<String> =
        rawList
            .orEmpty()
            .flatMap { entry ->
                val normalized = normalizeInputUrls(entry)
                if (normalized.isNotEmpty()) normalized
                else listOf(entry.trim()).filter { it.isNotBlank() }
            }
            .distinct()

    private fun proceedWithUrls(action: Action.ProceedWithURLs) {
        val cleaned = cleanUrlList(action.urlList)
        when {
            cleaned.isEmpty() -> mSheetStateFlow.update { SheetState.InputUrl }
            cleaned.size == 1 ->
                extractMediaInfo(Action.ExtractMediaInfo(url = cleaned.first()))
            else -> mSheetStateFlow.update { SheetState.Configure(cleaned) }
        }
    }

    private fun extractMediaInfo(action: Action.ExtractMediaInfo) {
        val raw = action.url.trim()
        val url = normalizeInputUrls(raw).firstOrNull() ?: raw
        if (url.isBlank()) {
            mSheetStateFlow.update { SheetState.InputUrl }
            return
        }
        val basePrefs = action.preferences ?: preferencesProvider()
        if (DownloadUtil.isLikelyPlaylistUrl(url)) {
            fetchPlaylist(
                Action.FetchPlaylist(
                    url = url,
                    preferences = basePrefs.copy(extractAudio = false),
                )
            )
            return
        }
        val taskKey = "ExtractFormat_$url"
        val job =
            activeScope.launch(ioDispatcher, start = CoroutineStart.LAZY) {
                var extractResult =
                    infoExtractor(url, basePrefs.copy(extractAudio = false), taskKey)
                val initialErr = extractResult.exceptionOrNull()
                if (
                    initialErr != null &&
                        initialErr !is YoutubeDL.CanceledException &&
                        UpdateUtil.isExtractorOrOutdatedEngineFailure(initialErr) &&
                        selfHealer()
                ) {
                    extractResult =
                        infoExtractor(url, basePrefs.copy(extractAudio = false), taskKey)
                }
                extractResult
                    .onSuccess { info ->
                        val selectionState = buildFormatSelectionState(url, info, basePrefs)
                        val hasNoFormats =
                            selectionState.catalog.videoOptions.isEmpty() &&
                                selectionState.catalog.audioOptions.isEmpty()
                        if (info.type == "playlist" || hasNoFormats) {
                            if (info.type == "playlist") {
                                DownloadUtil.getPlaylistOrVideoInfo(
                                        playlistURL = url,
                                        downloadPreferences = basePrefs.copy(extractAudio = false),
                                    )
                                    .onSuccess { playlistOrVideo ->
                                        withContext(mainDispatcher) {
                                            when (playlistOrVideo) {
                                                is PlaylistResult -> {
                                                    mSelectionStateFlow.update {
                                                        SelectionState.PlaylistSelection(
                                                            result = playlistOrVideo
                                                        )
                                                    }
                                                    hideDialog()
                                                }
                                                is VideoInfo -> {
                                                    val fallbackSelection =
                                                        buildFormatSelectionState(
                                                            url,
                                                            playlistOrVideo,
                                                            basePrefs,
                                                        )
                                                    if (
                                                        fallbackSelection.catalog.videoOptions
                                                            .isEmpty() &&
                                                            fallbackSelection.catalog.audioOptions
                                                                .isEmpty()
                                                    ) {
                                                        mSheetStateFlow.update {
                                                            SheetState.Error(
                                                                action = action,
                                                                throwable =
                                                                    IllegalStateException(
                                                                        "No downloadable formats found for this link."
                                                                    ),
                                                            )
                                                        }
                                                    } else {
                                                        mSheetStateFlow.update { fallbackSelection }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    .onFailure { th ->
                                        withContext(mainDispatcher) {
                                            mSheetStateFlow.update {
                                                SheetState.Error(action = action, throwable = th)
                                            }
                                        }
                                    }
                            } else {
                                withContext(mainDispatcher) {
                                    mSheetStateFlow.update {
                                        SheetState.Error(
                                            action = action,
                                            throwable =
                                                IllegalStateException(
                                                    "No downloadable formats found for this link."
                                                ),
                                        )
                                    }
                                }
                            }
                        } else {
                            withContext(mainDispatcher) {
                                mSheetStateFlow.update { selectionState }
                            }
                        }
                    }
                    .onFailure { th ->
                        withContext(mainDispatcher) {
                            mSheetStateFlow.update { SheetState.Error(action = action, throwable = th) }
                        }
                    }
            }
        mSheetStateFlow.update { SheetState.Loading(taskKey = taskKey, job = job, url = url) }
        job.start()
    }

    private fun buildFormatSelectionState(
        url: String,
        info: VideoInfo,
        basePrefs: DownloadUtil.DownloadPreferences,
    ): SheetState.FormatSelection {
        val catalog =
            FormatSelectionCatalog.build(
                videoInfo = info,
                preferAv1Hardware = basePrefs.supportAv1HardwareDecoding,
                preferAudioDefault = false,
            )
        return SheetState.FormatSelection(
            url = url,
            videoInfo = info,
            catalog = catalog,
            selectedMediaType = catalog.defaultMediaType,
            selectedVideoOptionId = catalog.defaultVideoOptionId,
            selectedAudioOptionId = catalog.defaultAudioOptionId,
            downloadSubtitles = basePrefs.downloadSubtitle,
            createThumbnail = basePrefs.createThumbnail,
        )
    }

    private fun selectMediaType(mediaType: MediaSelectionType) {
        mSheetStateFlow.update { current ->
            if (current !is SheetState.FormatSelection) current
            else {
                current.copy(
                    selectedMediaType = mediaType,
                    selectedVideoOptionId =
                        current.selectedVideoOptionId ?: current.catalog.defaultVideoOptionId,
                    selectedAudioOptionId =
                        current.selectedAudioOptionId ?: current.catalog.defaultAudioOptionId,
                )
            }
        }
    }

    private fun selectVideoQuality(optionId: String) {
        mSheetStateFlow.update { current ->
            if (current !is SheetState.FormatSelection) current
            else if (current.catalog.videoOptions.any { it.id == optionId }) {
                current.copy(selectedVideoOptionId = optionId)
            } else {
                current
            }
        }
    }

    private fun selectAudioQuality(optionId: String) {
        mSheetStateFlow.update { current ->
            if (current !is SheetState.FormatSelection) current
            else if (current.catalog.audioOptions.any { it.id == optionId }) {
                current.copy(selectedAudioOptionId = optionId)
            } else {
                current
            }
        }
    }

    private fun toggleSubtitles(enabled: Boolean) {
        mSheetStateFlow.update { current ->
            if (current !is SheetState.FormatSelection) current
            else current.copy(downloadSubtitles = enabled)
        }
    }

    private fun toggleThumbnail(enabled: Boolean) {
        mSheetStateFlow.update { current ->
            if (current !is SheetState.FormatSelection) current
            else current.copy(createThumbnail = enabled)
        }
    }

    private fun confirmFormatDownload(preferencesOverride: DownloadUtil.DownloadPreferences?) {
        val current = sheetState as? SheetState.FormatSelection ?: return
        val selectedFormats =
            when (current.selectedMediaType) {
                MediaSelectionType.VIDEO -> {
                    val chosen =
                        current.catalog.videoOptions.firstOrNull {
                            it.id == current.selectedVideoOptionId
                        } ?: current.catalog.videoOptions.firstOrNull()
                    chosen?.formatList.orEmpty()
                }
                MediaSelectionType.AUDIO -> {
                    val chosen =
                        current.catalog.audioOptions.firstOrNull {
                            it.id == current.selectedAudioOptionId
                        } ?: current.catalog.audioOptions.firstOrNull()
                    chosen?.formatList.orEmpty()
                }
            }
        if (selectedFormats.isEmpty()) return

        val basePrefs =
            (preferencesOverride ?: preferencesProvider()).let { resolved ->
                resolved.copy(
                    downloadSubtitle = current.downloadSubtitles,
                    createThumbnail = current.createThumbnail,
                    mergeToMkv =
                        (current.downloadSubtitles && resolved.embedSubtitle) ||
                            resolved.mergeToMkv,
                )
            }

        val resolvedInfo =
            if (current.videoInfo.originalUrl.isNullOrBlank()) {
                current.videoInfo.copy(originalUrl = current.url)
            } else {
                current.videoInfo
            }

        val taskWithState =
            TaskFactory.createWithConfigurations(
                videoInfo = resolvedInfo,
                formatList = selectedFormats,
                videoClips = emptyList(),
                splitByChapter = false,
                newTitle = "",
                selectedSubtitles = emptyList(),
                selectedAutoCaptions = emptyList(),
                extractAudioOverride = current.selectedMediaType == MediaSelectionType.AUDIO,
                basePreferences = basePrefs,
            )

        downloader.enqueue(taskWithState)
        hideDialog()
    }

    private fun fetchPlaylist(action: Action.FetchPlaylist) {
        val (url, preferences) = action

        val job =
            activeScope.launch(ioDispatcher, start = CoroutineStart.LAZY) {
                var playlistResult =
                    DownloadUtil.getPlaylistOrVideoInfo(
                        playlistURL = url,
                        downloadPreferences = preferences,
                    )
                val initialErr = playlistResult.exceptionOrNull()
                if (
                    initialErr != null &&
                        initialErr !is YoutubeDL.CanceledException &&
                        UpdateUtil.isExtractorOrOutdatedEngineFailure(initialErr) &&
                        selfHealer()
                ) {
                    playlistResult =
                        DownloadUtil.getPlaylistOrVideoInfo(
                            playlistURL = url,
                            downloadPreferences = preferences,
                        )
                }
                playlistResult
                    .onSuccess { info ->
                        withContext(mainDispatcher) {
                            when (info) {
                                is PlaylistResult -> {
                                    mSelectionStateFlow.update {
                                        SelectionState.PlaylistSelection(result = info)
                                    }
                                    hideDialog()
                                }

                                is VideoInfo -> {
                                    mSheetStateFlow.update {
                                        buildFormatSelectionState(url, info, preferences)
                                    }
                                }
                            }
                        }
                    }
                    .onFailure { th ->
                        withContext(mainDispatcher) {
                            mSheetStateFlow.update { SheetState.Error(action = action, throwable = th) }
                        }
                    }
            }
        mSheetStateFlow.update { SheetState.Loading(taskKey = "FetchPlaylist_$url", job = job, url = url) }
        job.start()
    }

    private fun fetchFormat(action: Action.FetchFormats) {
        extractMediaInfo(Action.ExtractMediaInfo(url = action.url, preferences = action.preferences))
    }

    private fun downloadWithPreset(
        urlList: List<String>,
        preferences: DownloadUtil.DownloadPreferences,
    ) {
        urlList.forEach { downloader.enqueue(Task(url = it, preferences = preferences)) }
        hideDialog()
    }

    private fun runCommand(
        url: String,
        template: CommandTemplate,
        preferences: DownloadUtil.DownloadPreferences,
    ) {
        val task =
            Task(
                url = url,
                type = Task.TypeInfo.CustomCommand(template = template),
                preferences = preferences,
            )
        downloader.enqueue(task)
    }

    private fun hideDialog() {
        mSheetValueFlow.update { SheetValue.Hidden }
        when (sheetState) {
            is SheetState.Loading -> {
                cancel()
            }

            else -> {}
        }
    }

    private fun showDialog(action: Action.ShowSheet) {
        val cleaned = cleanUrlList(action.urlList)
        mSheetValueFlow.update { SheetValue.Expanded }
        when {
            cleaned.isEmpty() -> {
                mSheetStateFlow.update { SheetState.InputUrl }
            }
            cleaned.size == 1 -> {
                extractMediaInfo(Action.ExtractMediaInfo(url = cleaned.first()))
            }
            else -> {
                mSheetStateFlow.update { SheetState.Configure(cleaned) }
            }
        }
    }

    private fun cancel(): Boolean {
        return when (val state = sheetState) {
            is SheetState.Loading -> {
                val res =
                    runCatching { YoutubeDL.destroyProcessById(id = state.taskKey) }.getOrDefault(false)
                state.job.cancel()
                return res
            }
            else -> false
        }
    }

    private fun resetSelectionState() {
        mSelectionStateFlow.update { SelectionState.Idle }
    }
}
