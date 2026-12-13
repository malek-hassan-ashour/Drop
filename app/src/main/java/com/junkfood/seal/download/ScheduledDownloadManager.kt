package com.junkfood.seal.download

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.junkfood.seal.App
import com.junkfood.seal.R
import com.junkfood.seal.ScheduledDownloadReceiver
import com.junkfood.seal.util.FavoritesRepository
import com.junkfood.seal.util.NotificationUtil
import com.junkfood.seal.util.PreferenceUtil
import com.yausername.youtubedl_android.YoutubeDL
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.absoluteValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNames

@OptIn(ExperimentalSerializationApi::class)
@Serializable
enum class ScheduledDownloadStatus {
    SCHEDULED,
    WAITING_FOR_INTERNET,
    @JsonNames("RUNNING")
    DOWNLOADING,
    COMPLETED,
    FAILED,
    CANCELED,
}

@Serializable
data class ScheduledDownload(
    val id: String,
    val url: String,
    val title: String = "",
    val scheduledAtMillis: Long,
    val status: ScheduledDownloadStatus = ScheduledDownloadStatus.SCHEDULED,
    val extractAudio: Boolean = false,
    val createdAtMillis: Long = 0L,
    val taskId: String? = null,
    val progressPercent: Int = 0,
    val lastSpeedText: String = "",
    val fileSizeText: String = "",
    val outputFilePath: String? = null,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val diagnosticDetails: String? = null,
)

sealed interface ScheduleCreateOutcome {
    data class Created(val item: ScheduledDownload) : ScheduleCreateOutcome

    data class Duplicate(val existing: ScheduledDownload) : ScheduleCreateOutcome

    data object InvalidUrl : ScheduleCreateOutcome
}

enum class ScheduledDueOutcome {
    NOT_FOUND,
    NOT_DUE,
    ENQUEUED_FOR_DOWNLOAD,
    WAITING_FOR_INTERNET,
    SKIPPED_ALREADY_HANDLED,
}

interface ScheduledDownloadStore {
    fun loadJson(): String?

    fun saveJson(json: String)
}

interface ScheduledWorkScheduler {
    fun scheduleDueCheck(itemId: String, triggerAtMillis: Long, nowMillis: Long = System.currentTimeMillis())

    fun enqueueConnectedDownload(itemId: String, replaceExisting: Boolean = false)

    fun cancelAllForItem(itemId: String)
}

interface ConnectivityChecker {
    fun isOnline(): Boolean
}

interface ScheduledNotificationSink {
    fun onScheduled(item: ScheduledDownload) {}

    fun onDueReached(item: ScheduledDownload) {}

    fun onWaitingForInternet(item: ScheduledDownload) {}

    fun onCancelNotification(itemId: String) {}
}

object NoOpScheduledNotificationSink : ScheduledNotificationSink

private object MmkvScheduledDownloadStore : ScheduledDownloadStore {
    override fun loadJson(): String? = PreferenceUtil.getScheduledDownloadsJson()

    override fun saveJson(json: String) {
        PreferenceUtil.saveScheduledDownloadsJson(json)
    }
}

private class AndroidConnectivityChecker(private val context: Context) : ConnectivityChecker {
    override fun isOnline(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } else {
            @Suppress("DEPRECATION")
            cm.activeNetworkInfo?.isConnected == true
        }
    }
}

private class AndroidScheduledWorkScheduler(private val context: Context) : ScheduledWorkScheduler {
    private fun workManager(): WorkManager? =
        runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull()

    private fun alarmManager(): AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    private fun pendingIntentFor(itemId: String, create: Boolean): PendingIntent? {
        val intent =
            Intent(context.applicationContext, ScheduledDownloadReceiver::class.java)
                .setAction(ScheduledDownloadReceiver.ACTION_RUN_SCHEDULED_DOWNLOAD)
                .putExtra(ScheduledDownloadReceiver.EXTRA_SCHEDULED_ID, itemId)
        val flags =
            (if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE) or
                PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(
            context.applicationContext,
            itemId.hashCode().absoluteValue,
            intent,
            flags,
        )
    }

    override fun scheduleDueCheck(itemId: String, triggerAtMillis: Long, nowMillis: Long) {
        val delayMs = (triggerAtMillis - nowMillis).coerceAtLeast(0L)
        val dueRequest =
            OneTimeWorkRequestBuilder<ScheduledDueWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ScheduledDownloadWorkers.KEY_SCHEDULED_ID to itemId))
                .addTag(ScheduledDownloadWorkers.TAG_SCHEDULED_WORK)
                .build()

        workManager()?.enqueueUniqueWork(
            ScheduledDownloadWorkers.dueWorkName(itemId),
            ExistingWorkPolicy.REPLACE,
            dueRequest,
        )

        // Non-exact secondary wake alarm (no SCHEDULE_EXACT_ALARM permission required)
        val am = alarmManager()
        val pi = pendingIntentFor(itemId, create = true)
        if (am != null && pi != null) {
            val safeTrigger = maxOf(triggerAtMillis, nowMillis + 1_000L)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                } else {
                    am.set(AlarmManager.RTC_WAKEUP, safeTrigger, pi)
                }
            }
        }
    }

    override fun enqueueConnectedDownload(itemId: String, replaceExisting: Boolean) {
        val constraints =
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val downloadRequest =
            OneTimeWorkRequestBuilder<ScheduledExecutionWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30L, TimeUnit.SECONDS)
                .setInputData(workDataOf(ScheduledDownloadWorkers.KEY_SCHEDULED_ID to itemId))
                .addTag(ScheduledDownloadWorkers.TAG_SCHEDULED_WORK)
                .build()

        workManager()?.enqueueUniqueWork(
            ScheduledDownloadWorkers.execWorkName(itemId),
            if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            downloadRequest,
        )
    }

    override fun cancelAllForItem(itemId: String) {
        workManager()?.apply {
            cancelUniqueWork(ScheduledDownloadWorkers.dueWorkName(itemId))
            cancelUniqueWork(ScheduledDownloadWorkers.execWorkName(itemId))
        }
        val am = alarmManager()
        if (am != null) {
            pendingIntentFor(itemId, create = false)?.let { pi ->
                runCatching {
                    am.cancel(pi)
                    pi.cancel()
                }
            }
        }
    }
}

private object AndroidScheduledNotificationSink : ScheduledNotificationSink {
    override fun onScheduled(item: ScheduledDownload) {
        val formattedTime =
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(Date(item.scheduledAtMillis))
        val label = item.title.ifBlank { item.url }
        NotificationUtil.notifyScheduledCreated(
            scheduledId = item.id,
            label = label,
            formattedTime = formattedTime,
        )
    }

    override fun onDueReached(item: ScheduledDownload) {
        NotificationUtil.notifyScheduledDue(
            scheduledId = item.id,
            label = item.title.ifBlank { item.url },
        )
    }

    override fun onWaitingForInternet(item: ScheduledDownload) {
        NotificationUtil.notifyScheduledWaitingForInternet(
            scheduledId = item.id,
            label = item.title.ifBlank { item.url },
        )
    }

    override fun onCancelNotification(itemId: String) {
        NotificationUtil.cancelNotification(NotificationUtil.scheduledNotificationId(itemId))
    }
}

class ScheduledDownloadCoordinator(
    private val store: ScheduledDownloadStore,
    private val workScheduler: ScheduledWorkScheduler,
    private val connectivityChecker: ConnectivityChecker,
    private val notificationSink: ScheduledNotificationSink = NoOpScheduledNotificationSink,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
    private val processCanceler: (String) -> Unit = {},
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val lock = Any()
    private val activeExecutionIds = ConcurrentHashMap.newKeySet<String>()
    private val activeExecutionUrls = ConcurrentHashMap.newKeySet<String>()
    private val mScheduledFlow = MutableStateFlow(loadInitial())
    val scheduledFlow: StateFlow<List<ScheduledDownload>> = mScheduledFlow.asStateFlow()

    fun getScheduledDownloads(): List<ScheduledDownload> = mScheduledFlow.value

    fun getById(id: String): ScheduledDownload? = mScheduledFlow.value.firstOrNull { it.id == id }

    fun isActivelyExecuting(id: String): Boolean = id in activeExecutionIds

    fun scheduleWithOutcome(
        rawUrl: String,
        scheduledAtMillis: Long,
        title: String = "",
        extractAudio: Boolean = false,
    ): ScheduleCreateOutcome {
        val normalizedUrl = FavoritesRepository.normalizeSingleUrl(rawUrl)
            ?: return ScheduleCreateOutcome.InvalidUrl
        val now = clock()
        var duplicateItem: ScheduledDownload? = null
        var createdItem: ScheduledDownload? = null

        synchronized(lock) {
            val existing =
                mScheduledFlow.value.firstOrNull {
                    it.url == normalizedUrl && it.status in ACTIVE_NON_TERMINAL_STATUSES
                }
            if (existing != null) {
                duplicateItem = existing
            } else {
                val entry =
                    ScheduledDownload(
                        id = idGenerator(),
                        url = normalizedUrl,
                        title = title.trim(),
                        scheduledAtMillis = scheduledAtMillis,
                        status = ScheduledDownloadStatus.SCHEDULED,
                        extractAudio = extractAudio,
                        createdAtMillis = now,
                    )
                val updated = sortItems(mScheduledFlow.value + entry)
                persistLocked(updated)
                createdItem = entry
            }
        }

        duplicateItem?.let { return ScheduleCreateOutcome.Duplicate(it) }
        val entry = createdItem!!
        workScheduler.scheduleDueCheck(entry.id, entry.scheduledAtMillis, now)
        notificationSink.onScheduled(entry)
        return ScheduleCreateOutcome.Created(entry)
    }

    fun schedule(
        rawUrl: String,
        scheduledAtMillis: Long,
        title: String = "",
        extractAudio: Boolean = false,
    ): ScheduledDownload? =
        (scheduleWithOutcome(rawUrl, scheduledAtMillis, title, extractAudio)
            as? ScheduleCreateOutcome.Created)
            ?.item

    fun reschedule(
        id: String,
        newScheduledAtMillis: Long,
        extractAudio: Boolean? = null,
    ): Boolean {
        val now = clock()
        var updatedItem: ScheduledDownload? = null
        synchronized(lock) {
            val target = mScheduledFlow.value.firstOrNull { it.id == id } ?: return false
            if (
                target.status == ScheduledDownloadStatus.DOWNLOADING ||
                    target.status == ScheduledDownloadStatus.COMPLETED
            ) {
                return false
            }
            val next =
                target.copy(
                    scheduledAtMillis = newScheduledAtMillis,
                    extractAudio = extractAudio ?: target.extractAudio,
                    status = ScheduledDownloadStatus.SCHEDULED,
                    progressPercent = 0,
                    lastSpeedText = "",
                    lastError = null,
                    diagnosticDetails = null,
                )
            val list = sortItems(mScheduledFlow.value.map { if (it.id == id) next else it })
            persistLocked(list)
            updatedItem = next
        }
        val item = updatedItem ?: return false
        workScheduler.cancelAllForItem(id)
        workScheduler.scheduleDueCheck(id, item.scheduledAtMillis, now)
        notificationSink.onScheduled(item)
        return true
    }

    fun cancel(id: String): Boolean {
        var changed = false
        var activeTaskId: String? = null
        synchronized(lock) {
            val updated =
                mScheduledFlow.value.map { item ->
                    if (
                        item.id == id &&
                            (item.status == ScheduledDownloadStatus.SCHEDULED ||
                                item.status == ScheduledDownloadStatus.WAITING_FOR_INTERNET ||
                                item.status == ScheduledDownloadStatus.DOWNLOADING)
                    ) {
                        changed = true
                        activeTaskId = item.taskId
                        item.copy(
                            status = ScheduledDownloadStatus.CANCELED,
                            lastSpeedText = "",
                        )
                    } else {
                        item
                    }
                }
            if (changed) {
                persistLocked(sortItems(updated))
            }
        }
        if (changed) {
            activeExecutionIds.remove(id)
            getById(id)?.url?.let { activeExecutionUrls.remove(it) }
            activeTaskId?.let(processCanceler)
            workScheduler.cancelAllForItem(id)
            notificationSink.onCancelNotification(id)
        }
        return changed
    }

    fun remove(id: String): Boolean {
        var removed = false
        var activeTaskId: String? = null
        var removedUrl: String? = null
        synchronized(lock) {
            val current = mScheduledFlow.value
            val target = current.firstOrNull { it.id == id }
            if (target != null) {
                activeTaskId = target.taskId
                removedUrl = target.url
                val filtered = current.filterNot { it.id == id }
                removed = true
                persistLocked(filtered)
            }
        }
        if (removed) {
            activeExecutionIds.remove(id)
            removedUrl?.let { activeExecutionUrls.remove(it) }
            activeTaskId?.let(processCanceler)
            workScheduler.cancelAllForItem(id)
            notificationSink.onCancelNotification(id)
        }
        return removed
    }

    fun runNowOrRetry(id: String): Boolean {
        val item: ScheduledDownload
        synchronized(lock) {
            val found =
                mScheduledFlow.value.firstOrNull {
                    it.id == id &&
                        (it.status == ScheduledDownloadStatus.SCHEDULED ||
                            it.status == ScheduledDownloadStatus.WAITING_FOR_INTERNET ||
                            it.status == ScheduledDownloadStatus.FAILED ||
                            it.status == ScheduledDownloadStatus.CANCELED)
                } ?: return false
            val online = connectivityChecker.isOnline()
            val nextStatus =
                if (online) ScheduledDownloadStatus.SCHEDULED
                else ScheduledDownloadStatus.WAITING_FOR_INTERNET
            val updated =
                found.copy(
                    status = nextStatus,
                    lastError = null,
                    diagnosticDetails = null,
                    progressPercent = 0,
                    lastSpeedText = "",
                )
            persistLocked(sortItems(mScheduledFlow.value.map { if (it.id == id) updated else it }))
            item = updated
        }
        if (item.status == ScheduledDownloadStatus.WAITING_FOR_INTERNET) {
            notificationSink.onWaitingForInternet(item)
        }
        workScheduler.enqueueConnectedDownload(item.id, replaceExisting = true)
        return true
    }

    fun handleDueItem(id: String, nowMillis: Long = clock()): ScheduledDueOutcome {
        val target: ScheduledDownload
        synchronized(lock) {
            val found = mScheduledFlow.value.firstOrNull { it.id == id }
                ?: return ScheduledDueOutcome.NOT_FOUND
            if (found.status == ScheduledDownloadStatus.WAITING_FOR_INTERNET) {
                if (connectivityChecker.isOnline()) {
                    workScheduler.enqueueConnectedDownload(found.id, replaceExisting = false)
                    return ScheduledDueOutcome.ENQUEUED_FOR_DOWNLOAD
                }
                return ScheduledDueOutcome.WAITING_FOR_INTERNET
            }
            if (found.status != ScheduledDownloadStatus.SCHEDULED) {
                return ScheduledDueOutcome.SKIPPED_ALREADY_HANDLED
            }
            if (found.scheduledAtMillis > nowMillis) {
                return ScheduledDueOutcome.NOT_DUE
            }
            target = found
        }

        notificationSink.onDueReached(target)
        return if (!connectivityChecker.isOnline()) {
            markWaitingForInternet(target.id, notify = true)
            workScheduler.enqueueConnectedDownload(target.id, replaceExisting = false)
            ScheduledDueOutcome.WAITING_FOR_INTERNET
        } else {
            workScheduler.enqueueConnectedDownload(target.id, replaceExisting = false)
            ScheduledDueOutcome.ENQUEUED_FOR_DOWNLOAD
        }
    }

    fun processDueDownloads(nowMillis: Long = clock()): Int {
        val candidates: List<String> =
            synchronized(lock) {
                mScheduledFlow.value
                    .filter {
                        (it.status == ScheduledDownloadStatus.SCHEDULED &&
                            it.scheduledAtMillis <= nowMillis) ||
                            (it.status == ScheduledDownloadStatus.WAITING_FOR_INTERNET &&
                                connectivityChecker.isOnline())
                    }
                    .map { it.id }
            }
        var processed = 0
        candidates.forEach { id ->
            val outcome = handleDueItem(id, nowMillis)
            if (
                outcome == ScheduledDueOutcome.ENQUEUED_FOR_DOWNLOAD ||
                    outcome == ScheduledDueOutcome.WAITING_FOR_INTERNET
            ) {
                processed++
            }
        }
        return processed
    }

    fun tryAcquireExecution(id: String, executionTaskId: String): ScheduledDownload? {
        synchronized(lock) {
            val item = mScheduledFlow.value.firstOrNull { it.id == id } ?: return null
            if (
                item.status != ScheduledDownloadStatus.SCHEDULED &&
                    item.status != ScheduledDownloadStatus.WAITING_FOR_INTERNET &&
                    !(item.status == ScheduledDownloadStatus.DOWNLOADING && !activeExecutionIds.contains(id))
            ) {
                return null
            }
            if (activeExecutionIds.contains(id) || activeExecutionUrls.contains(item.url)) {
                return null
            }
            activeExecutionIds.add(id)
            activeExecutionUrls.add(item.url)
            val updated =
                item.copy(
                    status = ScheduledDownloadStatus.DOWNLOADING,
                    taskId = executionTaskId,
                    lastError = null,
                    diagnosticDetails = null,
                )
            persistLocked(sortItems(mScheduledFlow.value.map { if (it.id == id) updated else it }))
            return updated
        }
    }

    fun releaseExecution(id: String) {
        activeExecutionIds.remove(id)
        getById(id)?.url?.let { activeExecutionUrls.remove(it) }
    }

    fun updateDownloadingMetadata(
        id: String,
        title: String? = null,
        fileSizeText: String? = null,
    ) {
        synchronized(lock) {
            updateItemLocked(id) { item ->
                if (item.status != ScheduledDownloadStatus.DOWNLOADING) return@updateItemLocked item
                item.copy(
                    title = title?.takeIf { it.isNotBlank() && it != item.url } ?: item.title,
                    fileSizeText = fileSizeText?.takeIf { it.isNotBlank() } ?: item.fileSizeText,
                )
            }
        }
    }

    fun updateDownloadingProgress(
        id: String,
        progressPercent: Int,
        speedText: String = "",
        fileSizeText: String = "",
        title: String? = null,
    ) {
        synchronized(lock) {
            updateItemLocked(id) { item ->
                if (item.status != ScheduledDownloadStatus.DOWNLOADING) return@updateItemLocked item
                item.copy(
                    title = title?.takeIf { it.isNotBlank() && it != item.url } ?: item.title,
                    progressPercent = progressPercent.coerceIn(0, 100),
                    lastSpeedText = speedText.ifBlank { item.lastSpeedText },
                    fileSizeText = fileSizeText.ifBlank { item.fileSizeText },
                )
            }
        }
    }

    fun markWaitingForInternet(
        id: String,
        errorSummary: String? = null,
        diagnosticDetails: String? = null,
        notify: Boolean = true,
    ) {
        var waitingItem: ScheduledDownload? = null
        synchronized(lock) {
            updateItemLocked(id) { item ->
                if (item.status == ScheduledDownloadStatus.CANCELED ||
                    item.status == ScheduledDownloadStatus.COMPLETED
                ) {
                    return@updateItemLocked item
                }
                item.copy(
                    status = ScheduledDownloadStatus.WAITING_FOR_INTERNET,
                    lastSpeedText = "",
                    lastError = errorSummary?.takeIf { it.isNotBlank() } ?: item.lastError,
                    diagnosticDetails =
                        diagnosticDetails?.takeIf { it.isNotBlank() } ?: item.diagnosticDetails,
                ).also { waitingItem = it }
            }
        }
        if (notify) {
            waitingItem?.let { notificationSink.onWaitingForInternet(it) }
        }
    }

    fun markRetryScheduled(
        id: String,
        attempt: Int,
        errorSummary: String,
        diagnosticDetails: String?,
        waitingForInternet: Boolean,
    ) {
        val itemSnapshot: ScheduledDownload?
        synchronized(lock) {
            var updated: ScheduledDownload? = null
            updateItemLocked(id) { item ->
                if (item.status == ScheduledDownloadStatus.CANCELED ||
                    item.status == ScheduledDownloadStatus.COMPLETED
                ) {
                    return@updateItemLocked item
                }
                item.copy(
                    status =
                        if (waitingForInternet) ScheduledDownloadStatus.WAITING_FOR_INTERNET
                        else ScheduledDownloadStatus.SCHEDULED,
                    retryCount = attempt,
                    lastSpeedText = "",
                    lastError = errorSummary,
                    diagnosticDetails = diagnosticDetails,
                ).also { updated = it }
            }
            itemSnapshot = updated
        }
        if (waitingForInternet) {
            itemSnapshot?.let { notificationSink.onWaitingForInternet(it) }
        }
    }

    fun markCompleted(
        id: String,
        title: String? = null,
        outputFilePath: String? = null,
        fileSizeText: String = "",
    ) {
        synchronized(lock) {
            updateItemLocked(id) { item ->
                item.copy(
                    status = ScheduledDownloadStatus.COMPLETED,
                    title = title?.takeIf { it.isNotBlank() && it != item.url } ?: item.title,
                    progressPercent = 100,
                    lastSpeedText = "",
                    fileSizeText = fileSizeText.ifBlank { item.fileSizeText },
                    outputFilePath = outputFilePath ?: item.outputFilePath,
                    lastError = null,
                    diagnosticDetails = null,
                )
            }
        }
        activeExecutionIds.remove(id)
        getById(id)?.url?.let { activeExecutionUrls.remove(it) }
    }

    fun markFailed(
        id: String,
        errorSummary: String,
        diagnosticDetails: String? = null,
        retryAttempt: Int? = null,
    ) {
        synchronized(lock) {
            updateItemLocked(id) { item ->
                if (item.status == ScheduledDownloadStatus.CANCELED) return@updateItemLocked item
                item.copy(
                    status = ScheduledDownloadStatus.FAILED,
                    lastSpeedText = "",
                    retryCount = retryAttempt ?: item.retryCount,
                    lastError = errorSummary,
                    diagnosticDetails = diagnosticDetails ?: item.diagnosticDetails,
                )
            }
        }
        activeExecutionIds.remove(id)
        getById(id)?.url?.let { activeExecutionUrls.remove(it) }
    }

    fun markCanceledIfNotTerminal(id: String) {
        synchronized(lock) {
            updateItemLocked(id) { item ->
                if (item.status == ScheduledDownloadStatus.COMPLETED) item
                else item.copy(status = ScheduledDownloadStatus.CANCELED, lastSpeedText = "")
            }
        }
        activeExecutionIds.remove(id)
        getById(id)?.url?.let { activeExecutionUrls.remove(it) }
    }

    fun restoreAfterBootOrAppStart(nowMillis: Long = clock()) {
        val recoverOrphaned: List<ScheduledDownload>
        val pendingFuture: List<ScheduledDownload>
        val dueOrWaiting: List<ScheduledDownload>
        synchronized(lock) {
            var changed = false
            val normalized =
                mScheduledFlow.value.map { item ->
                    if (
                        item.status == ScheduledDownloadStatus.DOWNLOADING &&
                            !activeExecutionIds.contains(item.id)
                    ) {
                        changed = true
                        item.copy(
                            status =
                                if (connectivityChecker.isOnline()) ScheduledDownloadStatus.SCHEDULED
                                else ScheduledDownloadStatus.WAITING_FOR_INTERNET,
                            lastSpeedText = "",
                        )
                    } else {
                        item
                    }
                }
            if (changed) {
                persistLocked(sortItems(normalized))
            }
            val current = mScheduledFlow.value
            recoverOrphaned = emptyList()
            pendingFuture =
                current.filter {
                    it.status == ScheduledDownloadStatus.SCHEDULED && it.scheduledAtMillis > nowMillis
                }
            dueOrWaiting =
                current.filter {
                    (it.status == ScheduledDownloadStatus.SCHEDULED &&
                        it.scheduledAtMillis <= nowMillis) ||
                        it.status == ScheduledDownloadStatus.WAITING_FOR_INTERNET
                }
        }
        pendingFuture.forEach { workScheduler.scheduleDueCheck(it.id, it.scheduledAtMillis, nowMillis) }
        dueOrWaiting.forEach { item ->
            if (item.status == ScheduledDownloadStatus.WAITING_FOR_INTERNET) {
                workScheduler.enqueueConnectedDownload(item.id, replaceExisting = false)
            } else {
                handleDueItem(item.id, nowMillis)
            }
        }
    }

    private fun updateItemLocked(id: String, transform: (ScheduledDownload) -> ScheduledDownload) {
        var changed = false
        val updated =
            mScheduledFlow.value.map { item ->
                if (item.id == id) {
                    val next = transform(item)
                    if (next != item) changed = true
                    next
                } else {
                    item
                }
            }
        if (changed) {
            persistLocked(sortItems(updated))
        }
    }

    private fun sortItems(items: List<ScheduledDownload>): List<ScheduledDownload> =
        items.sortedWith(
            compareBy<ScheduledDownload> { statusRank(it.status) }.thenBy { it.scheduledAtMillis }
        )

    private fun statusRank(status: ScheduledDownloadStatus): Int =
        when (status) {
            ScheduledDownloadStatus.DOWNLOADING -> 0
            ScheduledDownloadStatus.WAITING_FOR_INTERNET -> 1
            ScheduledDownloadStatus.SCHEDULED -> 2
            ScheduledDownloadStatus.FAILED -> 3
            ScheduledDownloadStatus.CANCELED -> 4
            ScheduledDownloadStatus.COMPLETED -> 5
        }

    private fun loadInitial(): List<ScheduledDownload> {
        val stored = store.loadJson() ?: return emptyList()
        return runCatching { json.decodeFromString<List<ScheduledDownload>>(stored) }
            .getOrElse { emptyList() }
    }

    private fun persistLocked(items: List<ScheduledDownload>) {
        mScheduledFlow.value = items
        runCatching { store.saveJson(json.encodeToString(items)) }
    }

    companion object {
        val ACTIVE_NON_TERMINAL_STATUSES =
            setOf(
                ScheduledDownloadStatus.SCHEDULED,
                ScheduledDownloadStatus.WAITING_FOR_INTERNET,
                ScheduledDownloadStatus.DOWNLOADING,
            )
    }
}

object ScheduledDownloadManager {
    private const val TAG = "ScheduledDownloadMgr"
    @Volatile private var started = false

    val coordinator: ScheduledDownloadCoordinator by lazy {
        val appContext = App.context.applicationContext
        ScheduledDownloadCoordinator(
            store = MmkvScheduledDownloadStore,
            workScheduler = AndroidScheduledWorkScheduler(appContext),
            connectivityChecker = AndroidConnectivityChecker(appContext),
            notificationSink = AndroidScheduledNotificationSink,
            processCanceler = { taskId -> runCatching { YoutubeDL.destroyProcessById(taskId) } },
        )
    }

    val scheduledFlow: StateFlow<List<ScheduledDownload>>
        get() = coordinator.scheduledFlow

    fun start(scope: CoroutineScope) {
        if (started) return
        started = true
        scope.launch {
            runCatching { coordinator.restoreAfterBootOrAppStart() }
                .onFailure { Log.e(TAG, "Initial scheduled recovery failed", it) }
            while (isActive) {
                delay(15_000L)
                runCatching { coordinator.processDueDownloads() }
            }
        }
    }

    fun restoreAfterBoot() {
        runCatching { coordinator.restoreAfterBootOrAppStart() }
            .onFailure { Log.e(TAG, "Boot recovery failed", it) }
    }

    fun scheduleWithOutcome(
        url: String,
        scheduledAtMillis: Long,
        title: String = "",
        extractAudio: Boolean = false,
    ): ScheduleCreateOutcome =
        coordinator.scheduleWithOutcome(
            rawUrl = url,
            scheduledAtMillis = scheduledAtMillis,
            title = title,
            extractAudio = extractAudio,
        )

    fun schedule(
        url: String,
        scheduledAtMillis: Long,
        title: String = "",
        extractAudio: Boolean = false,
    ): ScheduledDownload? =
        coordinator.schedule(
            rawUrl = url,
            scheduledAtMillis = scheduledAtMillis,
            title = title,
            extractAudio = extractAudio,
        )

    fun reschedule(
        id: String,
        newScheduledAtMillis: Long,
        extractAudio: Boolean? = null,
    ): Boolean = coordinator.reschedule(id, newScheduledAtMillis, extractAudio)

    fun cancel(id: String): Boolean = coordinator.cancel(id)

    fun remove(id: String): Boolean = coordinator.remove(id)

    fun runNow(id: String): Boolean = coordinator.runNowOrRetry(id)

    fun processDueNow(): Int = coordinator.processDueDownloads()

    fun formatDurationHint(context: Context): String =
        context.getString(R.string.drop_schedule_background_note)
}
