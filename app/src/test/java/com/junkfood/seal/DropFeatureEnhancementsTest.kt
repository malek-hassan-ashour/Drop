package com.junkfood.seal

import com.junkfood.seal.database.objects.DownloadedVideoInfo
import com.junkfood.seal.download.ConnectivityChecker
import com.junkfood.seal.download.ScheduleCreateOutcome
import com.junkfood.seal.download.ScheduledDownload
import com.junkfood.seal.download.ScheduledDownloadCoordinator
import com.junkfood.seal.download.ScheduledDownloadStatus
import com.junkfood.seal.download.ScheduledDownloadStore
import com.junkfood.seal.download.ScheduledDueOutcome
import com.junkfood.seal.download.ScheduledNotificationSink
import com.junkfood.seal.download.ScheduledProgressParser
import com.junkfood.seal.download.ScheduledWorkScheduler
import com.junkfood.seal.player.MediaKind
import com.junkfood.seal.ui.common.Route
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import com.junkfood.seal.util.ClipboardHistoryRepository
import com.junkfood.seal.util.ClipboardHistoryStore
import com.junkfood.seal.util.CompletionChannelRouter
import com.junkfood.seal.util.DownloadStatisticsCalculator
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.FavoritesRepository
import com.junkfood.seal.util.FavoritesStore
import com.junkfood.seal.util.SOUND_MODE_CUSTOM
import com.junkfood.seal.util.SOUND_MODE_DEFAULT
import com.junkfood.seal.util.SOUND_MODE_MUTED
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DropFeatureEnhancementsTest {

    private class FakeFavoritesStore(
        var json: String? = null,
        var legacy: Set<String> = emptySet(),
    ) : FavoritesStore {
        override fun loadJson(): String? = json

        override fun saveJson(json: String) {
            this.json = json
        }

        override fun loadLegacySavedLinks(): Set<String> = legacy

        override fun saveLegacySavedLinks(links: Set<String>) {
            this.legacy = links
        }
    }

    private class FakeClipboardHistoryStore(var json: String? = null) : ClipboardHistoryStore {
        override fun loadJson(): String? = json

        override fun saveJson(json: String) {
            this.json = json
        }
    }

    private class FakeScheduledDownloadStore(var json: String? = null) : ScheduledDownloadStore {
        override fun loadJson(): String? = json

        override fun saveJson(json: String) {
            this.json = json
        }
    }

    private class RecordingWorkScheduler : ScheduledWorkScheduler {
        val dueChecks = mutableListOf<Pair<String, Long>>()
        val connectedDownloads = mutableListOf<Pair<String, Boolean>>()
        val canceled = mutableListOf<String>()

        override fun scheduleDueCheck(itemId: String, triggerAtMillis: Long, nowMillis: Long) {
            dueChecks.add(itemId to triggerAtMillis)
        }

        override fun enqueueConnectedDownload(itemId: String, replaceExisting: Boolean) {
            connectedDownloads.add(itemId to replaceExisting)
        }

        override fun cancelAllForItem(itemId: String) {
            canceled.add(itemId)
        }
    }

    private class FakeConnectivityChecker(var online: Boolean = true) : ConnectivityChecker {
        override fun isOnline(): Boolean = online
    }

    private class RecordingNotificationSink : ScheduledNotificationSink {
        val scheduled = mutableListOf<String>()
        val dueReached = mutableListOf<String>()
        val waitingForInternet = mutableListOf<String>()
        val canceled = mutableListOf<String>()

        override fun onScheduled(item: ScheduledDownload) {
            scheduled.add(item.id)
        }

        override fun onDueReached(item: ScheduledDownload) {
            dueReached.add(item.id)
        }

        override fun onWaitingForInternet(item: ScheduledDownload) {
            waitingForInternet.add(item.id)
        }

        override fun onCancelNotification(itemId: String) {
            canceled.add(itemId)
        }
    }

    @Test
    fun favoritesRepository_crudDeduplicationMigrationAndRestartPersistence() {
        val migratedStore = FakeFavoritesStore(legacy = setOf("https://youtu.be/abc123"))
        var now = 1_000L
        val migratedRepo = FavoritesRepository(store = migratedStore, clock = { now })

        // Legacy SAVED_LINKS migrated automatically on initial load
        assertTrue(migratedRepo.isFavorite("https://youtu.be/abc123"))
        assertEquals(1, migratedRepo.getFavorites().size)

        // Add new favorite with title & toggle existing
        now = 2_000L
        assertTrue(migratedRepo.addFavorite("https://example.com/video", "Sample Clip"))
        assertEquals("Sample Clip", migratedRepo.getFavorites().first().title)

        // Re-adding with blank title preserves existing title and moves to top
        now = 3_000L
        assertTrue(migratedRepo.addFavorite("https://youtu.be/abc123", "YT Clip"))
        assertTrue(migratedRepo.addFavorite("https://example.com/video", ""))
        assertEquals("https://example.com/video", migratedRepo.getFavorites().first().url)
        assertEquals("Sample Clip", migratedRepo.getFavorites().first().title)

        // App restart simulation: fresh repository reading same persisted store
        val restartedRepo = FavoritesRepository(store = migratedStore, clock = { now })
        assertEquals(2, restartedRepo.getFavorites().size)
        assertTrue(restartedRepo.isFavorite("https://example.com/video"))
        assertTrue(restartedRepo.isFavorite("https://youtu.be/abc123"))

        // Plain text must never be stored as a favorite or clipboard URL
        assertFalse(migratedRepo.addFavorite("just plain text"))
        assertFalse(restartedRepo.isFavorite("just plain text"))

        // Toggle removes and persists removal
        assertFalse(restartedRepo.toggleFavorite("https://example.com/video"))
        val afterDeleteRepo = FavoritesRepository(store = migratedStore, clock = { now })
        assertEquals(1, afterDeleteRepo.getFavorites().size)
        assertFalse(afterDeleteRepo.isFavorite("https://example.com/video"))

        afterDeleteRepo.clearAll()
        assertTrue(afterDeleteRepo.getFavorites().isEmpty())
    }

    @Test
    fun clipboardHistoryRepository_capturesDeduplicatesCapsAndPersistsAcrossRestart() {
        val store = FakeClipboardHistoryStore()
        var now = 10_000L
        val repo =
            ClipboardHistoryRepository(
                store = store,
                clock = { now++ },
                maxEntries = 3,
            )

        // Extracts URL from shared/noisy text
        val added = repo.recordFromRawText("Watch this video now -> https://youtu.be/firstLink #drop")
        assertEquals(1, added)
        assertEquals("https://youtu.be/firstLink", repo.getEntries().first().url)

        // Ignores plain non-URL text
        assertEquals(0, repo.recordFromRawText("just a normal text note"))

        // Normalizes scheme-less domain URLs
        assertEquals(1, repo.recordFromRawText("youtu.be/bareLink"))
        assertEquals("https://youtu.be/bareLink", repo.getEntries().first().url)

        // Adds more and respects max capacity (3), moving duplicates to top
        repo.recordUrl("https://example.com/second")
        repo.recordUrl("https://example.com/third")
        repo.recordUrl("https://example.com/fourth")
        assertEquals(3, repo.getEntries().size)
        assertEquals(
            listOf(
                "https://example.com/fourth",
                "https://example.com/third",
                "https://example.com/second",
            ),
            repo.getEntries().map { it.url },
        )

        // Re-copying an older URL moves it back to top without duplicate rows
        repo.recordUrl("https://example.com/second")
        assertEquals(
            listOf(
                "https://example.com/second",
                "https://example.com/fourth",
                "https://example.com/third",
            ),
            repo.getEntries().map { it.url },
        )

        // Restart persistence check
        val restarted = ClipboardHistoryRepository(store = store, clock = { now }, maxEntries = 3)
        assertEquals(3, restarted.getEntries().size)
        assertEquals("https://example.com/second", restarted.getEntries().first().url)

        // Single removal & clear
        assertTrue(restarted.removeEntry("https://example.com/fourth"))
        assertEquals(2, restarted.getEntries().size)
        restarted.clearHistory()
        assertTrue(ClipboardHistoryRepository(store = store).getEntries().isEmpty())
    }

    @Test
    fun scheduledDownloadCoordinator_schedulesDeduplicatesEditsAndPersistsAcrossRestart() {
        val store = FakeScheduledDownloadStore()
        var clockMs = 1_000_000L
        var nextId = 1
        val workScheduler = RecordingWorkScheduler()
        val connectivity = FakeConnectivityChecker(online = true)
        val notifications = RecordingNotificationSink()

        val coordinator =
            ScheduledDownloadCoordinator(
                store = store,
                workScheduler = workScheduler,
                connectivityChecker = connectivity,
                notificationSink = notifications,
                clock = { clockMs },
                idGenerator = { "sched_${nextId++}" },
            )

        // Plain non-URL text is rejected cleanly
        assertEquals(
            ScheduleCreateOutcome.InvalidUrl,
            coordinator.scheduleWithOutcome("not a link", 1_060_000L),
        )

        val dueOutcome =
            coordinator.scheduleWithOutcome(
                rawUrl = "https://youtu.be/dueClip",
                scheduledAtMillis = 1_060_000L,
                title = "Due Clip",
                extractAudio = false,
            )
        assertTrue(dueOutcome is ScheduleCreateOutcome.Created)
        val dueSoon = (dueOutcome as ScheduleCreateOutcome.Created).item

        // Duplicate active URL must be rejected without creating another item
        val duplicateAttempt =
            coordinator.scheduleWithOutcome(
                rawUrl = "https://youtu.be/dueClip",
                scheduledAtMillis = 1_090_000L,
            )
        assertTrue(duplicateAttempt is ScheduleCreateOutcome.Duplicate)
        assertEquals(dueSoon.id, (duplicateAttempt as ScheduleCreateOutcome.Duplicate).existing.id)
        assertEquals(1, coordinator.getScheduledDownloads().size)

        // Second distinct URL schedules normally
        val futureAudio =
            coordinator.schedule(
                rawUrl = "https://youtu.be/futureAudio",
                scheduledAtMillis = 2_000_000L,
                title = "Future Audio",
                extractAudio = true,
            )
        assertNotNull(futureAudio)
        assertEquals(2, workScheduler.dueChecks.size)
        assertEquals(listOf(dueSoon.id, futureAudio!!.id), notifications.scheduled)

        // Edit scheduled time and audio flag -> cancels previous work and re-schedules
        assertTrue(coordinator.reschedule(futureAudio.id, 2_500_000L, extractAudio = false))
        assertTrue(workScheduler.canceled.contains(futureAudio.id))
        val edited = coordinator.getById(futureAudio.id)!!
        assertEquals(2_500_000L, edited.scheduledAtMillis)
        assertFalse(edited.extractAudio)
        assertEquals(ScheduledDownloadStatus.SCHEDULED, edited.status)

        // App restart simulation before due time
        val workAfterRestart = RecordingWorkScheduler()
        val restartedCoordinator =
            ScheduledDownloadCoordinator(
                store = store,
                workScheduler = workAfterRestart,
                connectivityChecker = connectivity,
                notificationSink = notifications,
                clock = { clockMs },
            )
        assertEquals(2, restartedCoordinator.getScheduledDownloads().size)
        restartedCoordinator.restoreAfterBootOrAppStart(nowMillis = clockMs)
        assertEquals(2, workAfterRestart.dueChecks.size)

        // Canceling future item allows re-scheduling same normalized URL later
        assertTrue(restartedCoordinator.cancel(futureAudio.id))
        val reAdded =
            restartedCoordinator.scheduleWithOutcome(
                rawUrl = "https://youtu.be/futureAudio",
                scheduledAtMillis = 3_000_000L,
            )
        assertTrue(reAdded is ScheduleCreateOutcome.Created)
    }

    @Test
    fun scheduledDownloadCoordinator_handlesOfflineWaitingConcurrencyLockProgressAndCompletion() {
        val store = FakeScheduledDownloadStore()
        var clockMs = 1_000_000L
        val workScheduler = RecordingWorkScheduler()
        val connectivity = FakeConnectivityChecker(online = false)
        val notifications = RecordingNotificationSink()

        val coordinator =
            ScheduledDownloadCoordinator(
                store = store,
                workScheduler = workScheduler,
                connectivityChecker = connectivity,
                notificationSink = notifications,
                clock = { clockMs },
                idGenerator = { "sched_1" },
            )

        val item =
            coordinator.schedule(
                rawUrl = "https://youtu.be/offlineClip",
                scheduledAtMillis = 1_060_000L,
                title = "Offline Clip",
            )!!

        // Before due time -> nothing triggers
        assertEquals(ScheduledDueOutcome.NOT_DUE, coordinator.handleDueItem(item.id, nowMillis = 1_059_999L))
        assertTrue(workScheduler.connectedDownloads.isEmpty())

        // At due time while offline -> WAITING_FOR_INTERNET + notification + NetworkType.CONNECTED work queued
        clockMs = 1_060_000L
        assertEquals(
            ScheduledDueOutcome.WAITING_FOR_INTERNET,
            coordinator.handleDueItem(item.id, nowMillis = clockMs),
        )
        assertEquals(ScheduledDownloadStatus.WAITING_FOR_INTERNET, coordinator.getById(item.id)?.status)
        assertTrue(notifications.dueReached.contains(item.id))
        assertTrue(notifications.waitingForInternet.contains(item.id))
        assertEquals(listOf(item.id to false), workScheduler.connectedDownloads)

        // When internet returns -> execution lock succeeds once and blocks duplicate concurrent workers
        connectivity.online = true
        val acquired = coordinator.tryAcquireExecution(item.id, "sched_${item.id}")
        assertNotNull(acquired)
        assertEquals(ScheduledDownloadStatus.DOWNLOADING, coordinator.getById(item.id)?.status)
        assertNull(coordinator.tryAcquireExecution(item.id, "duplicate_worker"))

        // Progress, speed, metadata, and completion persist cleanly
        coordinator.updateDownloadingMetadata(item.id, title = "Resolved Video Title", fileSizeText = "48.20 MiB")
        coordinator.updateDownloadingProgress(
            id = item.id,
            progressPercent = 64,
            speedText = "3.20 MiB/s",
            fileSizeText = "48.20 MiB",
        )
        val mid = coordinator.getById(item.id)!!
        assertEquals("Resolved Video Title", mid.title)
        assertEquals(64, mid.progressPercent)
        assertEquals("3.20 MiB/s", mid.lastSpeedText)

        coordinator.markCompleted(
            id = item.id,
            title = "Resolved Video Title",
            outputFilePath = "/storage/emulated/0/Download/Drop/video.mp4",
            fileSizeText = "48.20 MiB",
        )
        coordinator.releaseExecution(item.id)
        assertFalse(coordinator.isActivelyExecuting(item.id))

        val restarted =
            ScheduledDownloadCoordinator(
                store = store,
                workScheduler = RecordingWorkScheduler(),
                connectivityChecker = connectivity,
            )
        val persistedCompleted = restarted.getById(item.id)!!
        assertEquals(ScheduledDownloadStatus.COMPLETED, persistedCompleted.status)
        assertEquals(100, persistedCompleted.progressPercent)
        assertEquals("/storage/emulated/0/Download/Drop/video.mp4", persistedCompleted.outputFilePath)
    }

    @Test
    fun scheduledDownloadCoordinator_handlesRetriesFailureCancelAndBootRecovery() {
        val store = FakeScheduledDownloadStore()
        var clockMs = 1_000_000L
        var nextId = 1
        val workScheduler = RecordingWorkScheduler()
        val connectivity = FakeConnectivityChecker(online = true)
        val notifications = RecordingNotificationSink()
        val killedTasks = mutableListOf<String>()

        val coordinator =
            ScheduledDownloadCoordinator(
                store = store,
                workScheduler = workScheduler,
                connectivityChecker = connectivity,
                notificationSink = notifications,
                clock = { clockMs },
                idGenerator = { "sched_${nextId++}" },
                processCanceler = { taskId -> killedTasks.add(taskId) },
            )

        val item =
            coordinator.schedule(
                rawUrl = "https://youtu.be/retryClip",
                scheduledAtMillis = 1_000_000L,
            )!!
        coordinator.tryAcquireExecution(item.id, "task_retry_1")

        // Transient retry stores diagnostic summary & retry attempt
        coordinator.markRetryScheduled(
            id = item.id,
            attempt = 1,
            errorSummary = "Network timeout",
            diagnosticDetails = "SocketTimeoutException",
            waitingForInternet = true,
        )
        coordinator.releaseExecution(item.id)
        val afterRetry = coordinator.getById(item.id)!!
        assertEquals(ScheduledDownloadStatus.WAITING_FOR_INTERNET, afterRetry.status)
        assertEquals(1, afterRetry.retryCount)
        assertEquals("Network timeout", afterRetry.lastError)

        // Permanent failure records FAILED state; manual Retry recovers
        coordinator.markFailed(
            id = item.id,
            errorSummary = "HTTP 403 Forbidden",
            diagnosticDetails = "Traceback...",
            retryAttempt = 2,
        )
        assertEquals(ScheduledDownloadStatus.FAILED, coordinator.getById(item.id)?.status)

        assertTrue(coordinator.runNowOrRetry(item.id))
        val retried = coordinator.getById(item.id)!!
        assertEquals(ScheduledDownloadStatus.SCHEDULED, retried.status)
        assertNull(retried.lastError)
        assertTrue(workScheduler.connectedDownloads.contains(item.id to true))

        // Cancel during DOWNLOADING invokes processCanceler and cleans up WorkManager/notification
        coordinator.tryAcquireExecution(item.id, "task_active_cancel")
        assertTrue(coordinator.cancel(item.id))
        assertEquals(listOf("task_active_cancel"), killedTasks)
        assertEquals(ScheduledDownloadStatus.CANCELED, coordinator.getById(item.id)?.status)
        assertTrue(workScheduler.canceled.contains(item.id))
        assertTrue(notifications.canceled.contains(item.id))

        // Boot / process-death recovery: orphaned DOWNLOADING + future SCHEDULED + overdue SCHEDULED
        val orphanItem =
            coordinator.schedule(
                rawUrl = "https://youtu.be/orphanClip",
                scheduledAtMillis = 900_000L,
            )!!
        coordinator.tryAcquireExecution(orphanItem.id, "dead_proc_task")
        val futureItem =
            coordinator.schedule(
                rawUrl = "https://youtu.be/futureRecovery",
                scheduledAtMillis = 5_000_000L,
            )!!

        val bootWork = RecordingWorkScheduler()
        val bootCoordinator =
            ScheduledDownloadCoordinator(
                store = store,
                workScheduler = bootWork,
                connectivityChecker = FakeConnectivityChecker(online = true),
                clock = { 1_500_000L },
            )
        bootCoordinator.restoreAfterBootOrAppStart(nowMillis = 1_500_000L)

        // Orphan DOWNLOADING recovered and re-enqueued; future item re-scheduled with WorkManager
        assertEquals(ScheduledDownloadStatus.SCHEDULED, bootCoordinator.getById(orphanItem.id)?.status)
        assertTrue(bootWork.connectedDownloads.any { it.first == orphanItem.id })
        assertTrue(bootWork.dueChecks.any { it.first == futureItem.id && it.second == 5_000_000L })
        assertEquals(3, bootCoordinator.getScheduledDownloads().size)

        // Legacy persisted JSON with "RUNNING" status migrates cleanly to DOWNLOADING and recovers
        val legacyStore =
            FakeScheduledDownloadStore(
                """[{"id":"legacy_1","url":"https://youtu.be/legacy","scheduledAtMillis":1000,"status":"RUNNING"}]"""
            )
        val legacyWork = RecordingWorkScheduler()
        val legacyBoot =
            ScheduledDownloadCoordinator(
                store = legacyStore,
                workScheduler = legacyWork,
                connectivityChecker = FakeConnectivityChecker(online = false),
                clock = { 2_000L },
            )
        assertEquals(ScheduledDownloadStatus.DOWNLOADING, legacyBoot.getById("legacy_1")?.status)
        legacyBoot.restoreAfterBootOrAppStart(nowMillis = 2_000L)
        assertEquals(ScheduledDownloadStatus.WAITING_FOR_INTERNET, legacyBoot.getById("legacy_1")?.status)
        assertTrue(legacyWork.connectedDownloads.any { it.first == "legacy_1" })
    }

    @Test
    fun scheduledProgressParser_parsesSpeedSizeBytesAndTransientErrors() {
        assertEquals(
            "3.45 MiB/s",
            ScheduledProgressParser.extractSpeed("[download]  42.3% of ~48.20MiB at 3.45MiB/s ETA 00:08"),
        )
        assertEquals(
            "48.20 MiB",
            ScheduledProgressParser.extractSize("[download]  42.3% of ~48.20MiB at 3.45MiB/s ETA 00:08"),
        )
        assertEquals("512 B", ScheduledProgressParser.formatBytes(512L))
        assertEquals("2.0 KiB", ScheduledProgressParser.formatBytes(2048L))
        assertEquals("5.00 MiB", ScheduledProgressParser.formatBytes(5L * 1024L * 1024L))
        assertEquals("1.50 GiB", ScheduledProgressParser.formatBytes((1.5 * 1024.0 * 1024.0 * 1024.0).toLong()))

        assertTrue(ScheduledProgressParser.isTransientFailure(SocketTimeoutException("read timed out")))
        assertTrue(ScheduledProgressParser.isTransientFailure(UnknownHostException("Unable to resolve host")))
        assertTrue(ScheduledProgressParser.isTransientFailure(IOException("Connection reset")))
        assertTrue(ScheduledProgressParser.isTransientFailure(RuntimeException("HTTP Error 503: Service Unavailable")))
        assertFalse(ScheduledProgressParser.isTransientFailure(RuntimeException("HTTP Error 403: Forbidden")))
        assertFalse(ScheduledProgressParser.isTransientFailure(RuntimeException("Unsupported URL: https://x.invalid")))
        assertFalse(ScheduledProgressParser.isTransientFailure(RuntimeException("ffmpeg exited with status 1")))
    }

    @Test
    fun downloadStatisticsCalculator_computesCountsSizesAndRealDiskFallback() {
        val tempFile = File.createTempFile("drop_stats_test", ".mp3")
        try {
            tempFile.writeBytes(ByteArray(2048))

            val history =
                listOf(
                    DownloadedVideoInfo(
                        id = 1,
                        videoTitle = "Video 1",
                        videoAuthor = "Chan",
                        videoUrl = "https://example.com/1",
                        thumbnailUrl = "",
                        videoPath = "/tmp/video1.mp4",
                    ),
                    DownloadedVideoInfo(
                        id = 2,
                        videoTitle = "Audio Track",
                        videoAuthor = "Artist",
                        videoUrl = "https://example.com/2",
                        thumbnailUrl = "",
                        videoPath = tempFile.absolutePath,
                    ),
                    DownloadedVideoInfo(
                        id = 3,
                        videoTitle = "Missing Doc",
                        videoAuthor = "User",
                        videoUrl = "https://example.com/3",
                        thumbnailUrl = "",
                        videoPath = "/nonexistent/archive.zip",
                    ),
                )

            val summary =
                DownloadStatisticsCalculator.compute(
                    history = history,
                    fileSizeMap = mapOf(1 to 5_000_000L),
                    availabilityChecker = { path -> path == "/tmp/video1.mp4" || File(path).exists() },
                )

            assertEquals(3, summary.totalFiles)
            assertEquals(2, summary.availableFiles)
            assertEquals(1, summary.missingFiles)
            assertEquals(5_002_048L, summary.totalSizeBytes)
            assertEquals(1, summary.countByKind[MediaKind.VIDEO])
            assertEquals(1, summary.countByKind[MediaKind.AUDIO])
            assertEquals(1, summary.countByKind[MediaKind.ARCHIVE])
            assertEquals(5_000_000L, summary.bytesByKind[MediaKind.VIDEO])
            assertEquals(2048L, summary.bytesByKind[MediaKind.AUDIO])
        } finally {
            tempFile.delete()
        }
    }

    @Test
    fun notificationCompletionChannelRouter_routesDefaultMutedAndCustomSounds() {
        assertEquals(
            CompletionChannelRouter.CHANNEL_COMPLETE_DEFAULT,
            CompletionChannelRouter.resolveChannelId(SOUND_MODE_DEFAULT, ""),
        )
        assertEquals(
            CompletionChannelRouter.CHANNEL_COMPLETE_MUTED,
            CompletionChannelRouter.resolveChannelId(SOUND_MODE_MUTED, "content://media/internal/audio/1"),
        )
        val customChannel =
            CompletionChannelRouter.resolveChannelId(
                SOUND_MODE_CUSTOM,
                "content://media/internal/audio/media/42",
            )
        assertTrue(customChannel.startsWith(CompletionChannelRouter.CHANNEL_COMPLETE_CUSTOM_PREFIX))

        // Blank custom URI safely falls back to default completion channel
        assertEquals(
            CompletionChannelRouter.CHANNEL_COMPLETE_DEFAULT,
            CompletionChannelRouter.resolveChannelId(SOUND_MODE_CUSTOM, "   "),
        )
    }

    @Test
    fun appShortcuts_resolveRoutesAndMatchXmlManifestConfiguration() {
        assertEquals(
            Route.DOWNLOAD_QUEUE,
            MainActivity.resolveShortcutRoute(MainActivity.ACTION_OPEN_DOWNLOADS),
        )
        assertEquals(
            Route.DOWNLOADS,
            MainActivity.resolveShortcutRoute(MainActivity.ACTION_OPEN_LIBRARY),
        )
        assertNull(MainActivity.resolveShortcutRoute("android.intent.action.MAIN"))
        assertNull(MainActivity.resolveShortcutRoute(null as String?))

        val shortcutsXml = File("src/main/res/xml/shortcuts.xml")
            .takeIf { it.exists() }
            ?: File("app/src/main/res/xml/shortcuts.xml")
        assertTrue("shortcuts.xml must exist", shortcutsXml.exists())
        val content = shortcutsXml.readText()
        assertTrue(content.contains("shortcut_downloads"))
        assertTrue(content.contains("shortcut_library"))
        assertTrue(content.contains(MainActivity.ACTION_OPEN_DOWNLOADS))
        assertTrue(content.contains(MainActivity.ACTION_OPEN_LIBRARY))
        assertTrue(content.contains("com.malek.dropdownloader"))
        assertTrue(content.contains("com.junkfood.seal.MainActivity"))
    }
}
