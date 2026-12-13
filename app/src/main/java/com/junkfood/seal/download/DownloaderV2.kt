package com.junkfood.seal.download

import android.app.PendingIntent
import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.download.Task.DownloadState
import com.junkfood.seal.download.Task.DownloadState.Canceled
import com.junkfood.seal.download.Task.DownloadState.Completed
import com.junkfood.seal.download.Task.DownloadState.Error
import com.junkfood.seal.download.Task.DownloadState.FetchingInfo
import com.junkfood.seal.download.Task.DownloadState.Idle
import com.junkfood.seal.download.Task.DownloadState.ReadyWithInfo
import com.junkfood.seal.download.Task.DownloadState.Running
import com.junkfood.seal.download.Task.RestartableAction.Download
import com.junkfood.seal.download.Task.RestartableAction.FetchInfo
import com.junkfood.seal.download.Task.TypeInfo
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FileUtil
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.PreferenceUtil
import com.junkfood.seal.util.PreferenceUtil.getBoolean
import com.junkfood.seal.util.SMART_RETRY_ENABLED
import com.junkfood.seal.util.ToastUtil
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.VideoInfo
import com.yausername.youtubedl_android.YoutubeDL
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent

private const val TAG = "DownloaderV2"
private const val MAX_AUTO_RETRIES = 2

data class ThroughputSnapshot(
    val speedBytesPerSec: Double = 0.0,
    val speedText: String = "0 KB/s",
    val etaText: String = "",
    val history: List<Float> = List(18) { 0f },
)

data class DropErrorInfo(
    @StringRes val titleRes: Int,
    val causeText: String,
    @StringRes val actionRes: Int,
    val technicalDetails: String,
)

internal fun extractPrimaryErrorSummary(raw: String): String {
    val lines =
        raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
    if (lines.isEmpty()) return ""
    val prioritized =
        lines.firstOrNull { line ->
            val l = line.lowercase(Locale.ROOT)
            l.startsWith("error:") ||
                l.contains(" error:") ||
                l.contains("ffmpeg exited") ||
                l.contains("http error") ||
                l.contains("requested format is not available") ||
                l.contains("unable to extract") ||
                l.contains("postprocessing")
        }
            ?: lines.lastOrNull { !it.lowercase(Locale.ROOT).startsWith("warning:") }
            ?: lines.first()
    return prioritized.take(220)
}

internal fun formatTechnicalErrorDetails(throwable: Throwable): String {
    val rawMessage = (throwable.message ?: "").trim()
    val trace = throwable.stackTraceToString().trim()
    return if (rawMessage.isNotBlank() && !trace.startsWith(rawMessage)) {
        "$rawMessage\n\n$trace"
    } else {
        trace.ifBlank { rawMessage }
    }
}

fun classifyDownloadError(throwable: Throwable): DropErrorInfo {
    val raw = (throwable.message ?: throwable.toString()).trim()
    val lower = raw.lowercase(Locale.ROOT)
    val causeSummary = extractPrimaryErrorSummary(raw)
    val details = formatTechnicalErrorDetails(throwable)
    return when {
        throwable is SocketTimeoutException ||
            throwable is UnknownHostException ||
            throwable is IOException ||
            lower.contains("timed out") ||
            lower.contains("timeout") ||
            lower.contains("connection reset") ||
            lower.contains("network") ||
            lower.contains("unable to resolve host") ||
            lower.contains("eof") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_network_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_network_action,
                technicalDetails = details,
            )
        lower.contains("401") ||
            lower.contains("403") ||
            lower.contains("sign in") ||
            lower.contains("cookies") ||
            lower.contains("login") ||
            lower.contains("po token") ||
            lower.contains("private video") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_auth_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_auth_action,
                technicalDetails = details,
            )
        lower.contains("unavailable") ||
            lower.contains("geo") ||
            lower.contains("country") ||
            lower.contains("copyright") ||
            lower.contains("404") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_geo_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_geo_action,
                technicalDetails = details,
            )
        lower.contains("permission") ||
            lower.contains("eacces") ||
            lower.contains("no space") ||
            lower.contains("enospc") ||
            lower.contains("read-only") ->
            DropErrorInfo(
                titleRes = R.string.drop_error_storage_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_storage_action,
                technicalDetails = details,
            )
        else ->
            DropErrorInfo(
                titleRes = R.string.drop_error_unsupported_title,
                causeText = causeSummary,
                actionRes = R.string.drop_error_unsupported_action,
                technicalDetails = details,
            )
    }
}

private fun isTransientError(throwable: Throwable): Boolean {
    if (throwable is SocketTimeoutException || throwable is UnknownHostException || throwable is IOException) {
        return true
    }
    val lower = (throwable.message ?: "").lowercase(Locale.ROOT)
    val isPermanent =
        lower.contains("401") ||
            lower.contains("403") ||
            lower.contains("404") ||
            lower.contains("unsupported url") ||
            lower.contains("requested format is not available") ||
            lower.contains("no video formats found") ||
            lower.contains("unable to extract") ||
            lower.contains("ffmpeg exited") ||
            lower.contains("copyright") ||
            lower.contains("private video") ||
            lower.contains("sign in") ||
            lower.contains("cookies") ||
            lower.contains("archive") ||
            lower.contains("permission")
    if (isPermanent) return false
    return lower.contains("timed out") ||
        lower.contains("timeout") ||
        lower.contains("connection reset") ||
        lower.contains("temporarily") ||
        lower.contains("503") ||
        lower.contains("502") ||
        lower.contains("unable to download webpage")
}

private val SPEED_REGEX = Regex("""(\d+(?:\.\d+)?)\s*(KiB|MiB|GiB|KB|MB|GB|B)/s""", RegexOption.IGNORE_CASE)
private val ETA_REGEX = Regex("""ETA\s+([0-9:]+)""", RegexOption.IGNORE_CASE)

private fun parseSpeedBytesPerSec(text: String): Double {
    val match = SPEED_REGEX.find(text) ?: return 0.0
    val value = match.groupValues[1].toDoubleOrNull() ?: return 0.0
    val unit = match.groupValues[2].lowercase(Locale.ROOT)
    return when (unit) {
        "gib" -> value * 1024.0 * 1024.0 * 1024.0
        "gb" -> value * 1_000_000_000.0
        "mib" -> value * 1024.0 * 1024.0
        "mb" -> value * 1_000_000.0
        "kib" -> value * 1024.0
        "kb" -> value * 1_000.0
        else -> value
    }
}

private fun parseEta(text: String): String {
    return ETA_REGEX.find(text)?.groupValues?.getOrNull(1).orEmpty()
}

private fun formatSpeed(bytesPerSec: Double): String {
    if (bytesPerSec <= 0.0) return "0 KB/s"
    return when {
        bytesPerSec >= 1024.0 * 1024.0 ->
            String.format(Locale.US, "%.1f MB/s", bytesPerSec / (1024.0 * 1024.0))
        bytesPerSec >= 1024.0 ->
            String.format(Locale.US, "%.0f KB/s", bytesPerSec / 1024.0)
        else -> String.format(Locale.US, "%.0f B/s", bytesPerSec)
    }
}

interface DownloaderV2 {
    val throughputFlow: StateFlow<ThroughputSnapshot>

    fun getTaskStateMap(): SnapshotStateMap<Task, Task.State>

    fun cancel(task: Task): Boolean

    fun cancel(taskId: String): Boolean {
        return getTaskStateMap().keys.find { it.id == taskId }?.let { cancel(it) } ?: false
    }

    fun restart(task: Task)

    /** Enqueue a [Task] with an empty [Task.State] */
    fun enqueue(task: Task)

    fun enqueue(task: Task, state: Task.State)

    fun enqueue(taskWithState: TaskFactory.TaskWithState) {
        val (task, state) = taskWithState
        enqueue(task, state)
    }

    fun remove(task: Task): Boolean

    fun getTaskLog(taskHashCode: Int): StateFlow<String> = MutableStateFlow("")

    fun pauseAll() {}

    fun resumeAll() {}

    fun clearCompletedAndFailed() {}

    fun boostTask(task: Task) {}
}

internal object FakeDownloaderV2 : DownloaderV2 {
    override val throughputFlow: StateFlow<ThroughputSnapshot> =
        MutableStateFlow(ThroughputSnapshot())

    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return mutableStateMapOf()
    }

    override fun cancel(task: Task): Boolean = false

    override fun restart(task: Task) {}

    override fun enqueue(task: Task) {}

    override fun enqueue(task: Task, state: Task.State) {}

    override fun remove(task: Task): Boolean = true
}

@OptIn(FlowPreview::class)
class DownloaderV2Impl(private val appContext: Context) : DownloaderV2, KoinComponent {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mapLock = Any()
    private val taskStateMap = mutableStateMapOf<Task, Task.State>()
    private val snapshotFlow = snapshotFlow { synchronized(mapLock) { taskStateMap.toMap() } }
    private val taskSpeeds = ConcurrentHashMap<String, Double>()
    private val taskEtas = ConcurrentHashMap<String, String>()
    private val taskLogs = ConcurrentHashMap<Int, MutableStateFlow<String>>()

    private val _throughputFlow = MutableStateFlow(ThroughputSnapshot())
    override val throughputFlow: StateFlow<ThroughputSnapshot> = _throughputFlow.asStateFlow()

    override fun getTaskLog(taskHashCode: Int): StateFlow<String> =
        taskLogs.getOrPut(taskHashCode) { MutableStateFlow("") }.asStateFlow()

    private fun appendTaskLog(task: Task, line: String) {
        val cleaned = line.trimEnd()
        if (cleaned.isBlank()) return
        val flow = taskLogs.getOrPut(task.hashCode()) { MutableStateFlow("") }
        flow.update { current ->
            val combined = if (current.isEmpty()) cleaned else "$current\n$cleaned"
            if (combined.length > 20_000) combined.takeLast(20_000) else combined
        }
    }

    init {
        scope.launch(Dispatchers.Default) {
            snapshotFlow
                .distinctUntilChangedBy { it.schedulingSignature() }
                .onEach { doYourWork() }
                .map { it.countRunning() }
                .distinctUntilChanged()
                .collect {
                    if (it > 0) App.startService()
                    else {
                        App.stopService()
                        taskSpeeds.clear()
                        taskEtas.clear()
                        _throughputFlow.update { prev ->
                            prev.copy(
                                speedBytesPerSec = 0.0,
                                speedText = "0 KB/s",
                                etaText = "",
                                history = (prev.history.drop(1) + 0f),
                            )
                        }
                    }
                }
        }

        scope.launch(Dispatchers.IO) {
            enqueueFromBackup()

            snapshotFlow
                .map { it.filter { entry -> entry.value.downloadState !is Completed } }
                .distinctUntilChangedBy { it.schedulingSignature() }
                .debounce(400L)
                .collect {
                    it.forEach { entry -> Log.d(TAG, entry.value.viewState.title) }
                    PreferenceUtil.encodeTaskListBackup(it)
                }
        }

        // Periodic throughput sampler while downloads are active
        scope.launch(Dispatchers.Default) {
            while (true) {
                delay(1000L)
                val runningCount = synchronized(mapLock) { taskStateMap.countRunning() }
                if (runningCount > 0) {
                    val totalSpeed = taskSpeeds.values.sum()
                    val bestEta = taskEtas.values.firstOrNull { it.isNotBlank() }.orEmpty()
                    val mbps = (totalSpeed / (1024.0 * 1024.0)).toFloat().coerceAtLeast(0f)
                    _throughputFlow.update { prev ->
                        prev.copy(
                            speedBytesPerSec = totalSpeed,
                            speedText = formatSpeed(totalSpeed),
                            etaText = bestEta,
                            history = (prev.history.drop(1) + mbps).takeLast(18),
                        )
                    }
                }
            }
        }
    }

    private fun enqueueFromBackup() {
        val taskList =
            PreferenceUtil.decodeTaskListBackup()
                .filter { it.value.downloadState !is Completed }
                .mapValues { (_, state) ->
                    val preState = state.downloadState
                    val downloadState =
                        when (preState) {
                            is FetchingInfo,
                            Idle -> Canceled(action = FetchInfo)
                            is Running -> Canceled(action = Download, progress = preState.progress)
                            ReadyWithInfo -> Canceled(action = Download, progress = null)
                            else -> preState
                        }
                    state.copy(downloadState = downloadState)
                }
        synchronized(mapLock) {
            taskList.forEach { (task, state) -> taskStateMap[task] = state }
        }
    }

    private fun Map<Task, Task.State>.countRunning(): Int = count { (_, state) ->
        state.downloadState is Running || state.downloadState is FetchingInfo
    }

    private fun Map<Task, Task.State>.schedulingSignature(): List<Pair<String, Int>> =
        entries
            .map { (task, state) ->
                val stateCode =
                    when (state.downloadState) {
                        Idle -> 0
                        is FetchingInfo -> 1
                        ReadyWithInfo -> 2
                        is Running -> 3
                        is Canceled -> 4
                        is Error -> 5
                        is Completed -> 6
                    }
                task.id to stateCode
            }
            .sortedBy { it.first }

    override fun getTaskStateMap(): SnapshotStateMap<Task, Task.State> {
        return taskStateMap
    }

    private fun hasActiveDuplicate(task: Task): Boolean {
        val normalizedUrl = task.url.trim()
        return taskStateMap.entries.any { (existingTask, state) ->
            existingTask.url.trim() == normalizedUrl &&
                existingTask.type == task.type &&
                (state.downloadState is Idle ||
                    state.downloadState is FetchingInfo ||
                    state.downloadState is ReadyWithInfo ||
                    state.downloadState is Running)
        }
    }

    override fun enqueue(task: Task) {
        synchronized(mapLock) {
            if (hasActiveDuplicate(task)) {
                ToastUtil.makeToastSuspend(appContext.getString(R.string.drop_duplicate_task))
                return
            }
            taskStateMap +=
                task to Task.State(Idle, null, Task.ViewState(url = task.url, title = task.url))
        }
    }

    override fun enqueue(task: Task, state: Task.State) {
        synchronized(mapLock) {
            if (hasActiveDuplicate(task)) {
                ToastUtil.makeToastSuspend(appContext.getString(R.string.drop_duplicate_task))
                return
            }
            taskStateMap += task to state
        }
    }

    override fun remove(task: Task): Boolean {
        taskSpeeds.remove(task.id)
        taskEtas.remove(task.id)
        taskLogs.remove(task.hashCode())
        val preState = synchronized(mapLock) { taskStateMap[task]?.downloadState }
        if (preState is DownloadState.Cancelable) {
            runCatching { YoutubeDL.destroyProcessById(preState.taskId) }
            preState.job.cancel()
        }
        NotificationUtil.cancelNotification(task.notificationId)
        return synchronized(mapLock) {
            if (taskStateMap.contains(task)) {
                taskStateMap.remove(task)
                true
            } else {
                false
            }
        }
    }

    override fun cancel(task: Task): Boolean {
        taskSpeeds.remove(task.id)
        taskEtas.remove(task.id)
        return task.cancelImpl()
    }

    override fun restart(task: Task) {
        task.restartImpl()
    }

    override fun pauseAll() {
        val activeTasks =
            synchronized(mapLock) {
                taskStateMap.entries
                    .filter { (_, state) ->
                        state.downloadState is Running ||
                            state.downloadState is FetchingInfo ||
                            state.downloadState is Idle ||
                            state.downloadState is ReadyWithInfo
                    }
                    .map { it.key }
            }
        activeTasks.forEach { cancel(it) }
    }

    override fun resumeAll() {
        val restartable =
            synchronized(mapLock) {
                taskStateMap.entries
                    .filter { (_, state) -> state.downloadState is DownloadState.Restartable }
                    .map { it.key }
            }
        restartable.forEach { restart(it) }
    }

    override fun clearCompletedAndFailed() {
        val toRemove =
            synchronized(mapLock) {
                taskStateMap.entries
                    .filter { (_, state) ->
                        state.downloadState is Completed ||
                            state.downloadState is Error ||
                            state.downloadState is Canceled
                    }
                    .map { it.key }
            }
        toRemove.forEach { remove(it) }
    }

    override fun boostTask(task: Task) {
        val currentState = synchronized(mapLock) { taskStateMap[task]?.downloadState } ?: return
        if (currentState is DownloadState.Restartable) {
            restart(task)
        }
        doYourWork()
    }

    private var Task.state: Task.State?
        get() = synchronized(mapLock) { taskStateMap[this] }
        set(value) {
            if (value == null) return
            synchronized(mapLock) { taskStateMap[this] = value }
        }

    private var Task.downloadState: DownloadState?
        get() = state?.downloadState
        set(value) {
            if (value == null) return
            synchronized(mapLock) {
                val prevState = taskStateMap[this] ?: return
                taskStateMap[this] = prevState.copy(downloadState = value)
            }
        }

    private var Task.info: VideoInfo?
        get() = state?.videoInfo
        set(value) {
            synchronized(mapLock) {
                val prevState = taskStateMap[this] ?: return
                taskStateMap[this] = prevState.copy(videoInfo = value)
            }
        }

    private var Task.viewState: Task.ViewState
        get() = state?.viewState ?: Task.ViewState(url = url, title = url)
        set(value) {
            synchronized(mapLock) {
                val prevState = taskStateMap[this] ?: return
                taskStateMap[this] = prevState.copy(viewState = value)
            }
        }

    private val Task.notificationId: Int
        get() = id.hashCode()

    private fun doYourWork() {
        synchronized(mapLock) {
            val maxConcurrency = PreferenceUtil.getMaxConcurrentDownloads()
            var runningCount = taskStateMap.countRunning()
            if (runningCount >= maxConcurrency) return

            val pending =
                taskStateMap.entries
                    .sortedBy { (_, state) -> state.downloadState }
                    .filter { (_, state) ->
                        state.downloadState == ReadyWithInfo || state.downloadState == Idle
                    }

            for ((task, state) in pending) {
                if (runningCount >= maxConcurrency) break
                when (state.downloadState) {
                    Idle -> {
                        task.prepare()
                        runningCount++
                    }
                    ReadyWithInfo -> {
                        task.download()
                        runningCount++
                    }
                    else -> {}
                }
            }
        }
    }

    private fun Task.prepare() {
        if (downloadState != Idle) return
        if (type is TypeInfo.CustomCommand) {
            execute()
        } else {
            fetchInfo()
        }
    }

    private fun Task.fetchInfo() {
        if (downloadState != Idle) return
        val task = this
        val taskInfo = task.type
        val playlistIndex = if (taskInfo is TypeInfo.Playlist) taskInfo.index else null
        scope
            .launch(Dispatchers.IO) {
                val smartRetry = SMART_RETRY_ENABLED.getBoolean(true)
                var attempt = 0
                var attemptedSelfHeal = false
                var result: Result<VideoInfo>
                while (true) {
                    result =
                        DownloadUtil.fetchVideoInfoFromUrl(
                            url = url,
                            playlistIndex = playlistIndex,
                            preferences = preferences,
                            taskKey = id,
                            attemptLogger = { logLine -> appendTaskLog(task, logLine) },
                        )
                    val err = result.exceptionOrNull()
                    if (err == null || err is YoutubeDL.CanceledException || task.downloadState is Canceled) {
                        break
                    }
                    if (!attemptedSelfHeal && UpdateUtil.isExtractorOrOutdatedEngineFailure(err)) {
                        attemptedSelfHeal = true
                        appendTaskLog(task, "[engine] attempting yt-dlp self-heal update...")
                        if (UpdateUtil.trySelfHealEngineIfNeeded()) {
                            continue
                        }
                    }
                    if (!smartRetry || !isTransientError(err) || attempt >= MAX_AUTO_RETRIES) {
                        break
                    }
                    attempt++
                    delay(1500L * attempt)
                }

                result
                    .onSuccess {
                        info = it
                        downloadState = ReadyWithInfo
                        viewState = Task.ViewState.fromVideoInfo(it)
                    }
                    .onFailure { throwable ->
                        if (throwable is YoutubeDL.CanceledException || task.downloadState is Canceled) {
                            return@onFailure
                        }
                        appendTaskLog(task, "[fatal] ${formatTechnicalErrorDetails(throwable)}")
                        task.downloadState = Error(throwable = throwable, action = FetchInfo)
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.fetch_info_error_msg,
                            notificationId = notificationId,
                            report = formatTechnicalErrorDetails(throwable),
                        )
                    }
            }
            .also { job -> downloadState = FetchingInfo(job = job, taskId = id) }
    }

    private fun Task.download() {
        if (downloadState != ReadyWithInfo || info == null) return
        if (type is TypeInfo.CustomCommand) {
            execute()
            return
        }
        val task = this
        scope
            .launch(Dispatchers.IO) {
                val smartRetry = SMART_RETRY_ENABLED.getBoolean(true)
                var attempt = 0
                var attemptedSelfHeal = false
                var result: Result<List<String>>
                while (true) {
                    result =
                        DownloadUtil.downloadVideo(
                            videoInfo = info,
                            taskId = id,
                            downloadPreferences = preferences,
                            progressCallback = { progressPercentage, _, text ->
                                val progress = progressPercentage / 100f
                                val parsedSpeed = parseSpeedBytesPerSec(text)
                                if (parsedSpeed > 0.0) {
                                    taskSpeeds[id] = parsedSpeed
                                }
                                val parsedEta = parseEta(text)
                                if (parsedEta.isNotBlank()) {
                                    taskEtas[id] = parsedEta
                                }
                                synchronized(mapLock) {
                                    val preState = taskStateMap[task]?.downloadState
                                    if (preState is Running) {
                                        downloadState =
                                            preState.copy(progress = progress, progressText = text)
                                        NotificationUtil.notifyProgress(
                                            notificationId = notificationId,
                                            progress = progressPercentage.toInt(),
                                            text = text,
                                            title = viewState.title,
                                            taskId = id,
                                        )
                                    }
                                }
                            },
                            attemptLogger = { logLine -> appendTaskLog(task, logLine) },
                        )
                    val err = result.exceptionOrNull()
                    if (err == null || err is YoutubeDL.CanceledException || task.downloadState is Canceled) {
                        break
                    }
                    if (!attemptedSelfHeal && UpdateUtil.isExtractorOrOutdatedEngineFailure(err)) {
                        attemptedSelfHeal = true
                        appendTaskLog(task, "[engine] attempting yt-dlp self-heal update...")
                        taskSpeeds.remove(id)
                        taskEtas.remove(id)
                        synchronized(mapLock) {
                            val preState = taskStateMap[task]?.downloadState
                            if (preState is Running) {
                                downloadState =
                                    preState.copy(
                                        progress = -1f,
                                        progressText = appContext.getString(R.string.drop_notif_preparing_desc),
                                    )
                            }
                        }
                        if (UpdateUtil.trySelfHealEngineIfNeeded()) {
                            continue
                        }
                    }
                    if (!smartRetry || !isTransientError(err) || attempt >= MAX_AUTO_RETRIES) {
                        break
                    }
                    attempt++
                    taskSpeeds.remove(id)
                    taskEtas.remove(id)
                    synchronized(mapLock) {
                        val preState = taskStateMap[task]?.downloadState
                        if (preState is Running) {
                            downloadState =
                                preState.copy(
                                    progress = -1f,
                                    progressText = "Retrying ($attempt/$MAX_AUTO_RETRIES)...",
                                )
                        }
                    }
                    delay(1500L * attempt)
                }

                result
                    .onSuccess { pathList ->
                        taskSpeeds.remove(id)
                        taskEtas.remove(id)
                        appendTaskLog(
                            task,
                            "[completed] files=${pathList.joinToString()}",
                        )
                        downloadState = Completed(pathList.firstOrNull())

                        val text =
                            appContext.getString(
                                if (pathList.isEmpty()) R.string.status_completed
                                else R.string.download_finish_notification
                            )
                        FileUtil.createIntentForOpeningFile(pathList.firstOrNull()).run {
                            NotificationUtil.finishNotification(
                                notificationId,
                                title = viewState.title,
                                text = text,
                                intent =
                                    if (this != null)
                                        PendingIntent.getActivity(
                                            appContext,
                                            notificationId,
                                            this,
                                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                                        )
                                    else null,
                            )
                        }
                    }
                    .onFailure { throwable ->
                        taskSpeeds.remove(id)
                        taskEtas.remove(id)
                        if (throwable is YoutubeDL.CanceledException || task.downloadState is Canceled) {
                            return@onFailure
                        }
                        val details = formatTechnicalErrorDetails(throwable)
                        appendTaskLog(task, "[fatal] $details")
                        downloadState = Error(throwable = throwable, action = Download)
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.download_error_msg,
                            notificationId = notificationId,
                            report = details,
                        )
                    }
            }
            .also { job -> downloadState = Running(job = job, taskId = id) }
    }

    private fun Task.cancelImpl(): Boolean {
        when (val preState = downloadState) {
            is DownloadState.Cancelable -> {
                runCatching { YoutubeDL.destroyProcessById(preState.taskId) }
                preState.job.cancel()
                val progress = if (preState is Running) preState.progress else null
                NotificationUtil.cancelNotification(notificationId)
                downloadState =
                    Canceled(action = preState.action, progress = progress)
                return true
            }
            Idle -> {
                downloadState = Canceled(action = FetchInfo)
            }
            ReadyWithInfo -> {
                downloadState = Canceled(action = Download)
            }
            else -> {
                return false
            }
        }
        return true
    }

    private fun Task.restartImpl() {
        when (val preState = downloadState) {
            is DownloadState.Restartable -> {
                downloadState =
                    when (preState.action) {
                        Download -> if (info != null) ReadyWithInfo else Idle
                        FetchInfo -> Idle
                    }
            }
            else -> {}
        }
    }

    private fun Task.execute() {
        if (downloadState != Idle || type !is TypeInfo.CustomCommand) return
        val template = type.template
        val task = this
        scope
            .launch(Dispatchers.IO) {
                DownloadUtil.executeCustomCommandTask(url, id, template, preferences) {
                        progressPercentage,
                        _,
                        text ->
                        val progress = progressPercentage / 100f
                        synchronized(mapLock) {
                            val preState = taskStateMap[task]?.downloadState
                            if (preState is Running) {
                                downloadState =
                                    preState.copy(progress = progress, progressText = text)
                                NotificationUtil.makeNotificationForCustomCommand(
                                    notificationId = notificationId,
                                    taskId = id,
                                    progress = progressPercentage.toInt(),
                                    templateName = template.name,
                                    taskUrl = url,
                                    text = text,
                                )
                            }
                        }
                    }
                    .onFailure { throwable ->
                        if (throwable is YoutubeDL.CanceledException || task.downloadState is Canceled) {
                            return@onFailure
                        }
                        downloadState = Error(throwable = throwable, action = Download)
                        NotificationUtil.notifyError(
                            title = viewState.title,
                            textId = R.string.download_error_msg,
                            notificationId = notificationId,
                            report = throwable.stackTraceToString(),
                        )
                    }
                    .onSuccess {
                        downloadState = Completed(null)
                        val text = appContext.getString(R.string.status_completed)
                        NotificationUtil.finishNotification(
                            notificationId = notificationId,
                            title = viewState.title,
                            text = text,
                            intent = null,
                        )
                    }
            }
            .also { downloadState = Running(job = it, taskId = id) }
    }
}
