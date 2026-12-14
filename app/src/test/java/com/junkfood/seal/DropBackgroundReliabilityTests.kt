package com.junkfood.seal

import com.junkfood.seal.download.DownloadProgressParser
import com.junkfood.seal.download.DropErrorCategory
import com.junkfood.seal.download.PAUSED_REASON_SERVICE_TIMEOUT
import com.junkfood.seal.download.PAUSED_REASON_WAITING_NETWORK
import com.junkfood.seal.download.RetryPolicy
import com.junkfood.seal.download.Task
import com.junkfood.seal.download.classifyDownloadError
import com.junkfood.seal.download.classifyDownloadErrorMessage
import com.junkfood.seal.util.DownloadUtil
import com.junkfood.seal.util.SecretRedactor
import java.io.FileNotFoundException
import java.io.IOException
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DropBackgroundReliabilityTests {

    @Test
    fun secretRedactor_redactsCookiesHeadersUrlsAndTokens() {
        val raw =
            """
            [cmd] --cookies "/data/user/0/com.malek.dropdownloader/cache/cookies.txt" --add-header "Cookie: SID=top_secret_sid; SAPISID=secret_sapisid" --add-header 'Authorization: Bearer eyJabc.def.ghi' https://alice:myPass99@example.com/media?v=dQw4w9WgXcQ&token=tok_12345&api_key=key_999&sig=sig_abc
            Cookie: sessionid=raw_cookie_value
            #HttpOnly_.youtube.com	TRUE	/	TRUE	1893456000	__Secure-3PSID	super_secret_cookie_payload
            """
                .trimIndent()

        val redacted = SecretRedactor.redact(raw)

        assertFalse(redacted.contains("top_secret_sid"))
        assertFalse(redacted.contains("secret_sapisid"))
        assertFalse(redacted.contains("eyJabc.def.ghi"))
        assertFalse(redacted.contains("alice:myPass99"))
        assertFalse(redacted.contains("tok_12345"))
        assertFalse(redacted.contains("key_999"))
        assertFalse(redacted.contains("sig_abc"))
        assertFalse(redacted.contains("raw_cookie_value"))
        assertFalse(redacted.contains("super_secret_cookie_payload"))
        assertFalse(redacted.contains("cookies.txt"))

        assertTrue(redacted.contains("[COOKIE_FILE]"))
        assertTrue(redacted.contains("[REDACTED]"))
        assertTrue(redacted.contains("v=dQw4w9WgXcQ"))
    }

    @Test
    fun secretRedactor_preservesNormalDiagnostics() {
        val diagnostic = "ERROR: [youtube] dQw4w9WgXcQ: Requested format is not available."
        assertEquals(diagnostic, SecretRedactor.redact(diagnostic))
    }

    @Test
    fun classifyDownloadError_coversAllTenCategoriesAndPrecedence() {
        assertEquals(
            DropErrorCategory.INSUFFICIENT_STORAGE,
            classifyDownloadError(IOException("write failed: ENOSPC (No space left on device)")).category,
        )
        assertEquals(
            DropErrorCategory.STORAGE_PERMISSION,
            classifyDownloadError(FileNotFoundException("/storage/emulated/0/Drop/a.mp4: open failed: EACCES (Permission denied)")).category,
        )
        assertEquals(
            DropErrorCategory.FFMPEG_FAILURE,
            classifyDownloadErrorMessage("Postprocessing: ffmpeg exited with code 1").category,
        )
        assertEquals(
            DropErrorCategory.RATE_LIMIT,
            classifyDownloadErrorMessage("HTTP Error 429: Too Many Requests").category,
        )
        assertEquals(
            DropErrorCategory.AUTH_OR_COOKIE,
            classifyDownloadErrorMessage("ERROR: Sign in to confirm you're not a bot. Use --cookies").category,
        )
        assertEquals(
            DropErrorCategory.INVALID_URL,
            classifyDownloadError(MalformedURLException("no protocol: htp://bad")).category,
        )
        assertEquals(
            DropErrorCategory.NETWORK,
            classifyDownloadError(SocketTimeoutException("Read timed out")).category,
        )
        assertEquals(
            DropErrorCategory.UNSUPPORTED_WEBSITE,
            classifyDownloadErrorMessage("ERROR: Unsupported URL: https://example.org/unknown").category,
        )
        assertEquals(
            DropErrorCategory.ENGINE_FAILURE,
            classifyDownloadErrorMessage("ERROR: Unable to extract player response; yt-dlp returned non-zero").category,
        )
        assertEquals(
            DropErrorCategory.UNKNOWN,
            classifyDownloadErrorMessage("Something completely unexpected occurred").category,
        )
    }

    @Test
    fun classifyDownloadError_handlesPersistedErrorStateWithoutLiveThrowable() {
        val persistedError =
            Task.DownloadState.Error(
                action = Task.RestartableAction.Download,
                errorCategoryCode = DropErrorCategory.RATE_LIMIT.name,
                errorMessage = "HTTP Error 429: Too Many Requests",
                technicalDetails = "HTTP Error 429: Too Many Requests",
                retryCount = 1,
            )

        val classified = classifyDownloadError(persistedError)
        assertEquals(DropErrorCategory.RATE_LIMIT, classified.category)
        assertEquals(R.string.drop_error_rate_limit_title, classified.titleRes)
        assertTrue(classified.causeText.contains("429"))
    }

    @Test
    fun retryPolicy_enforcesBoundedRetriesAndStopsPermanentFailures() {
        // Network online: 2 retries max with exponential backoff
        val n0 = RetryPolicy.evaluate(DropErrorCategory.NETWORK, 0, smartRetryEnabled = true, isNetworkAvailable = true)
        val n1 = RetryPolicy.evaluate(DropErrorCategory.NETWORK, 1, smartRetryEnabled = true, isNetworkAvailable = true)
        val n2 = RetryPolicy.evaluate(DropErrorCategory.NETWORK, 2, smartRetryEnabled = true, isNetworkAvailable = true)
        assertTrue(n0.shouldRetry && n0.delayMs == 2_000L)
        assertTrue(n1.shouldRetry && n1.delayMs == 5_000L)
        assertFalse(n2.shouldRetry)

        // Network offline: pauses to wait for network restoration rather than burning retry count
        val offline = RetryPolicy.evaluate(DropErrorCategory.NETWORK, 0, smartRetryEnabled = true, isNetworkAvailable = false)
        assertFalse(offline.shouldRetry)
        assertTrue(offline.waitForNetworkFirst)

        // Rate limit: max 1 retry
        val r0 = RetryPolicy.evaluate(DropErrorCategory.RATE_LIMIT, 0, smartRetryEnabled = true, isNetworkAvailable = true)
        val r1 = RetryPolicy.evaluate(DropErrorCategory.RATE_LIMIT, 1, smartRetryEnabled = true, isNetworkAvailable = true)
        assertTrue(r0.shouldRetry && r0.delayMs == 6_000L)
        assertFalse(r1.shouldRetry)

        // Permanent / user-action errors: 0 auto-retries
        listOf(
            DropErrorCategory.AUTH_OR_COOKIE,
            DropErrorCategory.INVALID_URL,
            DropErrorCategory.UNSUPPORTED_WEBSITE,
            DropErrorCategory.STORAGE_PERMISSION,
            DropErrorCategory.INSUFFICIENT_STORAGE,
            DropErrorCategory.FFMPEG_FAILURE,
            DropErrorCategory.ENGINE_FAILURE,
            DropErrorCategory.UNKNOWN,
        ).forEach { category ->
            val decision = RetryPolicy.evaluate(category, 0, smartRetryEnabled = true, isNetworkAvailable = true)
            assertFalse("Category $category must not auto-retry", decision.shouldRetry)
        }

        // Smart retry disabled
        assertFalse(
            RetryPolicy.evaluate(DropErrorCategory.NETWORK, 0, smartRetryEnabled = false, isNetworkAvailable = true).shouldRetry
        )
    }

    @Test
    fun downloadProgressParser_parsesStandardAndApproximateLines() {
        val standard =
            DownloadProgressParser.parseLine(
                "[download]  45.5% of  100.00MiB at    2.50MiB/s ETA 00:22"
            )
        assertEquals(45.5f, standard.percentage ?: -1f, 0.01f)
        assertEquals(100L * 1024L * 1024L, standard.totalBytes)
        assertNotNull(standard.downloadedBytes)
        assertTrue(standard.downloadedBytes!! in (45L * 1024L * 1024L)..(46L * 1024L * 1024L))
        assertTrue(standard.speedBytesPerSec > 2_000_000.0)
        assertEquals("00:22", standard.etaText)

        val approx =
            DownloadProgressParser.parseLine(
                "[download]  10.0% of ~ 50.00MiB at  512.00KiB/s ETA 01:30"
            )
        assertEquals(10.0f, approx.percentage ?: -1f, 0.01f)
        assertEquals(50L * 1024L * 1024L, approx.totalBytes)
        assertEquals("01:30", approx.etaText)

        assertEquals("0 B", DownloadProgressParser.formatBytesCompact(0L))
        assertEquals("1.5 MB", DownloadProgressParser.formatBytesCompact(1_572_864L))
    }

    @Test
    fun taskState_serializationRoundTripPreservesReliabilityMetadata() {
        val json = Json {
            ignoreUnknownKeys = true
            allowStructuredMapKeys = true
        }
        val state =
            Task.State(
                downloadState =
                    Task.DownloadState.Canceled(
                        action = Task.RestartableAction.Download,
                        progress = 0.62f,
                        downloadedBytes = 62_000_000L,
                        totalBytes = 100_000_000L,
                        pausedReason = PAUSED_REASON_SERVICE_TIMEOUT,
                        resumableHint = true,
                    ),
                videoInfo = null,
                viewState = Task.ViewState(url = "https://example.com/v", title = "Sample"),
                downloadedBytes = 62_000_000L,
                totalBytes = 100_000_000L,
                retryCount = 1,
                lastErrorSummary = "Temporary network drop",
                errorCategoryCode = DropErrorCategory.NETWORK.name,
                resumableHint = true,
                waitingForNetwork = true,
            )

        val task =
            Task(
                url = "https://example.com/v",
                preferences = DownloadUtil.DownloadPreferences.EMPTY,
            )
        val encoded = json.encodeToString(mapOf(task to state))
        val decoded = json.decodeFromString<Map<Task, Task.State>>(encoded)
        val restored = decoded.values.first()

        assertEquals(62_000_000L, restored.downloadedBytes)
        assertEquals(100_000_000L, restored.totalBytes)
        assertEquals(1, restored.retryCount)
        assertTrue(restored.resumableHint)
        assertTrue(restored.waitingForNetwork)
        assertEquals(DropErrorCategory.NETWORK.name, restored.errorCategoryCode)
        val canceled = restored.downloadState as Task.DownloadState.Canceled
        assertEquals(PAUSED_REASON_SERVICE_TIMEOUT, canceled.pausedReason)
        assertTrue(canceled.resumableHint)
        assertEquals(PAUSED_REASON_WAITING_NETWORK, "waiting_for_network")
    }
}
