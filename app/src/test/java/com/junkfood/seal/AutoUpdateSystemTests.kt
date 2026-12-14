package com.junkfood.seal

import com.junkfood.seal.util.DropLinks
import com.junkfood.seal.util.LatestReleaseFetcher
import com.junkfood.seal.util.ManualCheckOutcome
import com.junkfood.seal.util.PendingUpdateRecord
import com.junkfood.seal.util.PendingUpdateStore
import com.junkfood.seal.util.UpdateCoordinator
import com.junkfood.seal.util.UpdateUtil
import com.junkfood.seal.util.UpdateUtil.AssetsItem
import com.junkfood.seal.util.UpdateUtil.Release
import com.junkfood.seal.util.UpdateUtil.UpdateCheckResult
import com.junkfood.seal.util.UpdateUtil.UpdateErrorReason
import com.junkfood.seal.util.UpdateUtil.toVersion
import java.io.IOException
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoUpdateSystemTests {

    private class FakePendingUpdateStore(initial: PendingUpdateRecord? = null) :
        PendingUpdateStore {
        var record: PendingUpdateRecord? = initial
        var saveCount = 0
        var clearCount = 0

        override fun load(): PendingUpdateRecord? = record

        override fun save(record: PendingUpdateRecord) {
            this.record = record
            saveCount++
        }

        override fun clear() {
            record = null
            clearCount++
        }
    }

    private fun stubHttpClient(
        code: Int = 200,
        body: String = "",
        ioFailure: IOException? = null,
        onRequestUrl: ((String) -> Unit)? = null,
    ): OkHttpClient {
        val interceptor = Interceptor { chain ->
            val req = chain.request()
            onRequestUrl?.invoke(req.url.toString())
            if (ioFailure != null) {
                throw ioFailure
            }
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message(if (code in 200..299) "OK" else "ERR")
                .body(body.toResponseBody("application/json".toMediaType()))
                .build()
        }
        return OkHttpClient.Builder().addInterceptor(interceptor).build()
    }

    private fun validApkAsset(version: String) =
        AssetsItem(
            name = "Drop-Downloader-$version-universal-release.apk",
            size = 24_500_000,
            browserDownloadUrl =
                "https://github.com/malekhassan384-ship-it/Drop/releases/download/$version/Drop-Downloader-$version-universal-release.apk",
        )

    @Test
    fun buildConfigVersion_matchesV111AndFormatsDisplayedVersionAsV111() {
        assertEquals("v1.1.1", BuildConfig.VERSION_NAME)
        assertEquals(200_000_160, BuildConfig.VERSION_CODE)
        assertEquals("v1.1.1", UpdateUtil.getInstalledVersionName(null))
        assertEquals("v1.1.1", UpdateUtil.formatDisplayVersion("1.1.1"))
        assertEquals("v1.1.1", UpdateUtil.formatDisplayVersion("v1.1.1"))
        assertEquals("v1.1.1", UpdateUtil.formatDisplayVersion("V1.1.1"))
        assertEquals(
            "https://api.github.com/repos/malekhassan384-ship-it/Drop/releases/latest",
            DropLinks.LATEST_RELEASE_API_URL,
        )
        assertEquals(
            "https://api.github.com/repos/malekhassan384-ship-it/Drop/releases",
            DropLinks.RELEASES_API_URL,
        )
        assertEquals("https://drop-website-one.vercel.app/", DropLinks.OFFICIAL_WEBSITE_URL)
    }

    @Test
    fun semanticVersionComparison_usesTagNameAuthoritatively() {
        assertTrue("v1.0.10".toVersion() > "v1.0.2".toVersion())
        assertTrue("v1.1".toVersion() > "v1.0.2".toVersion())
        assertTrue("v1.0.3".toVersion() > "v1.0.3-rc.1".toVersion())
        assertTrue("v1.0.3-rc.1".toVersion() > "v1.0.3-beta.2".toVersion())
        assertTrue("v1.0.3-beta.2".toVersion() > "v1.0.3-alpha.9".toVersion())

        // Authoritative tag_name prevents misleading numbers in release title ("name") from causing false positives
        val releaseWithHighNumberInTitle =
            Release(
                tagName = "v1.0.2",
                name = "DROP Release 2.0",
                draft = false,
                assets = listOf(validApkAsset("v1.0.2")),
            )
        assertFalse(UpdateUtil.isNewerRelease("1.0.2", 200_000_151L, releaseWithHighNumberInTitle))
    }

    @Test
    fun scenario1And2And8_githubLatestReleaseApi_detectsUpToDateNewerAndErrors() {
        var requestedUrl: String? = null
        val newerPayload =
            """
            {
              "tag_name": "v1.0.3",
              "name": "DROP v1.0.3",
              "published_at": "2026-12-09T08:00:00Z",
              "draft": false,
              "prerelease": false,
              "body": "Improved performance and bug fixes.",
              "assets": [
                {
                  "name": "Drop-Downloader-v1.0.3-universal-release.apk",
                  "size": 25120000,
                  "browser_download_url": "https://github.com/malekhassan384-ship-it/Drop/releases/download/v1.0.3/Drop-Downloader-v1.0.3-universal-release.apk"
                }
              ]
            }
            """.trimIndent()

        // Scenario 2: newer GitHub release available
        val available =
            UpdateUtil.checkForUpdateResult(
                context = null,
                stableOnly = true,
                httpClient = stubHttpClient(200, newerPayload) { requestedUrl = it },
                installedVersionName = "1.0.2",
                installedVersionCode = 200_000_151L,
            )
        assertEquals(DropLinks.LATEST_RELEASE_API_URL, requestedUrl)
        assertTrue(available is UpdateCheckResult.Available)
        val release = (available as UpdateCheckResult.Available).release
        assertEquals("v1.0.3", release.tagName)
        assertEquals("2026-12-09T08:00:00Z", release.publishedAt)
        assertEquals("Improved performance and bug fixes.", release.body)

        // Scenario 1: no newer release available
        val sameVersionPayload =
            """
            {
              "tag_name": "v1.0.2",
              "name": "DROP v1.0.2",
              "draft": false,
              "assets": [
                {
                  "name": "Drop-Downloader-v1.0.2-universal-release.apk",
                  "size": 24500000,
                  "browser_download_url": "https://github.com/malekhassan384-ship-it/Drop/releases/download/v1.0.2/Drop-Downloader-v1.0.2-universal-release.apk"
                }
              ]
            }
            """.trimIndent()
        val upToDate =
            UpdateUtil.checkForUpdateResult(
                context = null,
                stableOnly = true,
                httpClient = stubHttpClient(200, sameVersionPayload),
                installedVersionName = "1.0.2",
                installedVersionCode = 200_000_151L,
            )
        assertEquals(UpdateCheckResult.UpToDate, upToDate)

        // Scenario 8: HTTP error, malformed JSON, invalid tag, network IO error
        val httpError =
            UpdateUtil.checkForUpdateResult(
                context = null,
                stableOnly = true,
                httpClient = stubHttpClient(code = 404, body = """{"message":"Not Found"}"""),
                installedVersionName = "1.0.2",
                installedVersionCode = 200_000_151L,
            )
        assertTrue(httpError is UpdateCheckResult.Error)
        assertEquals(UpdateErrorReason.HTTP_ERROR, (httpError as UpdateCheckResult.Error).reason)

        val invalidJson =
            UpdateUtil.checkForUpdateResult(
                context = null,
                stableOnly = true,
                httpClient = stubHttpClient(code = 200, body = "{not-valid-json"),
                installedVersionName = "1.0.2",
                installedVersionCode = 200_000_151L,
            )
        assertTrue(invalidJson is UpdateCheckResult.Error)
        assertEquals(
            UpdateErrorReason.INVALID_RESPONSE,
            (invalidJson as UpdateCheckResult.Error).reason,
        )

        val invalidTag =
            UpdateUtil.checkForUpdateResult(
                context = null,
                stableOnly = true,
                httpClient = stubHttpClient(code = 200, body = """{"tag_name":"latest","draft":false}"""),
                installedVersionName = "1.0.2",
                installedVersionCode = 200_000_151L,
            )
        assertTrue(invalidTag is UpdateCheckResult.Error)
        assertEquals(
            UpdateErrorReason.INVALID_RESPONSE,
            (invalidTag as UpdateCheckResult.Error).reason,
        )

        val networkError =
            UpdateUtil.checkForUpdateResult(
                context = null,
                stableOnly = true,
                httpClient = stubHttpClient(ioFailure = IOException("No internet")),
                installedVersionName = "1.0.2",
                installedVersionCode = 200_000_151L,
            )
        assertTrue(networkError is UpdateCheckResult.Error)
        assertEquals(
            UpdateErrorReason.NETWORK_ERROR,
            (networkError as UpdateCheckResult.Error).reason,
        )
    }

    @Test
    fun scenario9_missingOrInvalidApkAssets_areRejectedAndSuppressDialog() = runBlocking {
        val emptyAssetsJson =
            """
            {
              "tag_name": "v1.0.3",
              "name": "DROP v1.0.3",
              "draft": false,
              "body": "Notes",
              "assets": []
            }
            """.trimIndent()
        val missingApkResult =
            UpdateUtil.checkForUpdateResult(
                context = null,
                stableOnly = true,
                httpClient = stubHttpClient(200, emptyAssetsJson),
                installedVersionName = "1.0.2",
                installedVersionCode = 200_000_151L,
            )
        assertTrue(missingApkResult is UpdateCheckResult.Error)
        assertEquals(
            UpdateErrorReason.MISSING_APK_ASSET,
            (missingApkResult as UpdateCheckResult.Error).reason,
        )

        val nonApkOnlyJson =
            """
            {
              "tag_name": "v1.0.3",
              "draft": false,
              "assets": [
                {
                  "name": "checksums.sha256",
                  "size": 128,
                  "browser_download_url": "https://example.com/checksums.sha256"
                },
                {
                  "name": "empty.apk",
                  "size": 0,
                  "browser_download_url": "https://example.com/empty.apk"
                }
              ]
            }
            """.trimIndent()
        val nonApkResult =
            UpdateUtil.checkForUpdateResult(
                context = null,
                stableOnly = true,
                httpClient = stubHttpClient(200, nonApkOnlyJson),
                installedVersionName = "1.0.2",
                installedVersionCode = 200_000_151L,
            )
        assertTrue(nonApkResult is UpdateCheckResult.Error)
        assertEquals(
            UpdateErrorReason.MISSING_APK_ASSET,
            (nonApkResult as UpdateCheckResult.Error).reason,
        )

        // Automatic launch check ignores releases missing an APK asset and clears stale state
        val store = FakePendingUpdateStore(PendingUpdateRecord(tagName = "v1.0.3", hasApkAsset = true))
        val coordinator =
            UpdateCoordinator(
                store = store,
                fetcher = LatestReleaseFetcher { _, _ -> missingApkResult },
            )
        coordinator.checkOnAppLaunch("1.0.2", 200_000_151L)
        assertFalse(coordinator.promptState.value.isVisible)
        assertNull(store.record)
    }

    @Test
    fun scenario3_manualUpdateCheck_handlesUpToDateErrorRetryAndAvailable() = runBlocking {
        var nextResult: UpdateCheckResult = UpdateCheckResult.Error(
            message = "Offline",
            reason = UpdateErrorReason.NETWORK_ERROR,
        )
        val store = FakePendingUpdateStore()
        val coordinator =
            UpdateCoordinator(
                store = store,
                fetcher = LatestReleaseFetcher { _, _ -> nextResult },
            )

        // Manual check when network unavailable -> error state for retry
        val firstAttempt = coordinator.checkManually("1.0.2", 200_000_151L)
        assertEquals(ManualCheckOutcome.ERROR, firstAttempt)
        assertFalse(coordinator.manualState.value.isChecking)
        assertEquals(UpdateErrorReason.NETWORK_ERROR, coordinator.manualState.value.errorReason)
        assertFalse(coordinator.promptState.value.isVisible)

        // User dismisses error or retries -> Retry when up to date
        coordinator.dismissManualError()
        assertNull(coordinator.manualState.value.errorReason)
        nextResult = UpdateCheckResult.UpToDate
        val secondAttempt = coordinator.checkManually("1.0.2", 200_000_151L)
        assertEquals(ManualCheckOutcome.UP_TO_DATE, secondAttempt)
        assertNull(coordinator.manualState.value.errorReason)

        // Retry when newer release exists -> displays update dialog with release notes
        val release103 =
            Release(
                tagName = "v1.0.3",
                name = "DROP v1.0.3",
                body = "Fixes & Speed",
                assets = listOf(validApkAsset("v1.0.3")),
            )
        nextResult = UpdateCheckResult.Available(release103, null)
        val thirdAttempt = coordinator.checkManually("1.0.2", 200_000_151L)
        assertEquals(ManualCheckOutcome.AVAILABLE, thirdAttempt)
        assertTrue(coordinator.promptState.value.isVisible)
        assertEquals("v1.0.2", coordinator.promptState.value.installedVersion)
        assertEquals("v1.0.3", coordinator.promptState.value.latestVersion)
        assertEquals("Fixes & Speed", coordinator.promptState.value.releaseNotes)
    }

    @Test
    fun scenario4And6And10_autoCheckLaterPersistsAndPreventsDuplicateDialogs() = runBlocking {
        val store = FakePendingUpdateStore()
        val release103 =
            Release(
                tagName = "v1.0.3",
                name = "DROP v1.0.3",
                body = "Faster downloads",
                htmlUrl = DropLinks.LATEST_RELEASE_URL,
                assets = listOf(validApkAsset("v1.0.3")),
            )

        // Scenario 4: Launch 1 discovers v1.0.3
        val launch1 =
            UpdateCoordinator(
                store = store,
                fetcher = LatestReleaseFetcher { _, _ -> UpdateCheckResult.Available(release103, null) },
            )
        launch1.checkOnAppLaunch("1.0.2", 200_000_151L)

        assertTrue(launch1.promptState.value.isVisible)
        assertEquals("v1.0.2", launch1.promptState.value.installedVersion)
        assertEquals("v1.0.3", launch1.promptState.value.latestVersion)

        // Scenario 6: User taps Later -> saves pending persistently and hides dialog
        launch1.onLaterClicked()
        assertFalse(launch1.promptState.value.isVisible)
        assertNotNull(store.record)
        assertEquals("v1.0.3", store.record?.tagName)
        assertTrue(store.record?.hasApkAsset == true)

        // Scenario 10: Repeated check inside SAME launch session does NOT display duplicate dialog
        launch1.checkOnAppLaunch("1.0.2", 200_000_151L)
        assertFalse(launch1.promptState.value.isVisible)

        // Scenario 6 (Reopen app): Next launch re-displays notification until v1.0.3 is installed
        val launch2Offline =
            UpdateCoordinator(
                store = store,
                fetcher =
                    LatestReleaseFetcher { _, _ ->
                        UpdateCheckResult.Error("Offline", reason = UpdateErrorReason.NETWORK_ERROR)
                    },
            )
        launch2Offline.checkOnAppLaunch("1.0.2", 200_000_151L)

        assertTrue(launch2Offline.promptState.value.isVisible)
        assertEquals("v1.0.3", launch2Offline.promptState.value.latestVersion)
    }

    @Test
    fun scenario5_updateNow_closesDialogAndKeepsPendingUntilNewVersionInstalled() = runBlocking {
        val store = FakePendingUpdateStore()
        val release103 =
            Release(
                tagName = "v1.0.3",
                body = "New UI",
                assets = listOf(validApkAsset("v1.0.3")),
            )

        val launch1 =
            UpdateCoordinator(
                store = store,
                fetcher = LatestReleaseFetcher { _, _ -> UpdateCheckResult.Available(release103, null) },
            )
        launch1.checkOnAppLaunch("1.0.2", 200_000_151L)
        assertTrue(launch1.promptState.value.isVisible)

        launch1.onUpdateNowClicked()
        assertFalse(launch1.promptState.value.isVisible)
        assertNotNull(store.record)
        assertEquals("v1.0.3", store.record?.tagName)

        // Next launch while v1.0.2 is still installed -> notifies again
        val launch2 =
            UpdateCoordinator(
                store = store,
                fetcher = LatestReleaseFetcher { _, _ -> UpdateCheckResult.Available(release103, null) },
            )
        launch2.checkOnAppLaunch("1.0.2", 200_000_151L)
        assertTrue(launch2.promptState.value.isVisible)
    }

    @Test
    fun scenario7_installingNewVersion_autoClearsPendingAndNotifiesOnlyForSubsequentRelease() =
        runBlocking {
            val store =
                FakePendingUpdateStore(
                    initial =
                        PendingUpdateRecord(
                            tagName = "v1.0.3",
                            releaseName = "DROP v1.0.3",
                            releaseNotes = "Old notes",
                            hasApkAsset = true,
                        )
                )

            // User installed 1.0.3 -> old v1.0.3 pending update clears automatically even when offline
            val upgradedOfflineLaunch =
                UpdateCoordinator(
                    store = store,
                    fetcher = LatestReleaseFetcher { _, _ -> UpdateCheckResult.Error("Offline") },
                )
            upgradedOfflineLaunch.checkOnAppLaunch("1.0.3", 200_000_152L)

            assertFalse(upgradedOfflineLaunch.promptState.value.isVisible)
            assertNull(store.record)
            assertEquals(1, store.clearCount)

            // Subsequent v1.0.4 release triggers a new update notification
            val release104 =
                Release(
                    tagName = "v1.0.4",
                    body = "New improvements",
                    assets = listOf(validApkAsset("v1.0.4")),
                )
            val subsequentLaunch =
                UpdateCoordinator(
                    store = store,
                    fetcher = LatestReleaseFetcher { _, _ -> UpdateCheckResult.Available(release104, null) },
                )
            subsequentLaunch.checkOnAppLaunch("1.0.3", 200_000_152L)

            assertTrue(subsequentLaunch.promptState.value.isVisible)
            assertEquals("v1.0.3", subsequentLaunch.promptState.value.installedVersion)
            assertEquals("v1.0.4", subsequentLaunch.promptState.value.latestVersion)
            assertEquals("v1.0.4", store.record?.tagName)
        }

    @Test
    fun migratedRepo_emptyReleases404FallbackAndReleasesListAndAssetPreservation() = runBlocking {
        val requestedUrls = mutableListOf<String>()
        val emptyRepoClient =
            OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val req = chain.request()
                    val url = req.url.toString()
                    requestedUrls += url
                    when (url) {
                        DropLinks.LATEST_RELEASE_API_URL ->
                            Response.Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(404)
                                .message("Not Found")
                                .body("""{"message":"Not Found"}""".toResponseBody("application/json".toMediaType()))
                                .build()
                        DropLinks.RELEASES_API_URL ->
                            Response.Builder()
                                .request(req)
                                .protocol(Protocol.HTTP_1_1)
                                .code(200)
                                .message("OK")
                                .body("[]".toResponseBody("application/json".toMediaType()))
                                .build()
                        else -> error("Unexpected URL: $url")
                    }
                }
                .build()

        // New repo with no published releases returns UpToDate cleanly instead of a network error
        val emptyResult =
            UpdateUtil.checkForUpdateResult(
                context = null,
                stableOnly = true,
                httpClient = emptyRepoClient,
                installedVersionName = "1.1.0",
                installedVersionCode = 200_000_152L,
            )
        assertEquals(UpdateCheckResult.UpToDate, emptyResult)
        assertEquals(
            listOf(DropLinks.LATEST_RELEASE_API_URL, DropLinks.RELEASES_API_URL),
            requestedUrls,
        )

        // Releases API (pre-release channel) hits DropLinks.RELEASES_API_URL and refuses downgrade
        val releasesListPayload =
            """
            [
              {
                "tag_name": "v1.0.9",
                "name": "DROP v1.0.9",
                "published_at": "2026-12-01T00:00:00Z",
                "draft": false,
                "prerelease": false,
                "body": "Older release",
                "assets": [
                  {
                    "name": "Drop-Downloader-v1.0.9-universal-release.apk",
                    "size": 24000000,
                    "browser_download_url": "https://github.com/malekhassan384-ship-it/Drop/releases/download/v1.0.9/Drop-Downloader-v1.0.9-universal-release.apk"
                  }
                ]
              }
            ]
            """.trimIndent()
        var listUrl: String? = null
        val noDowngradeResult =
            UpdateUtil.checkForUpdateResult(
                context = null,
                stableOnly = false,
                httpClient = stubHttpClient(200, releasesListPayload) { listUrl = it },
                installedVersionName = "1.1.0",
                installedVersionCode = 200_000_152L,
            )
        assertEquals(DropLinks.RELEASES_API_URL, listUrl)
        assertEquals(UpdateCheckResult.UpToDate, noDowngradeResult)

        // PendingUpdateStore preserves APK download assets for Update Now action
        val release120 =
            Release(
                tagName = "v1.2.0",
                name = "DROP v1.2.0",
                htmlUrl = "https://github.com/malekhassan384-ship-it/Drop/releases/tag/v1.2.0",
                body = "New release",
                assets = listOf(validApkAsset("v1.2.0")),
            )
        val store = FakePendingUpdateStore()
        val coordinator =
            UpdateCoordinator(
                store = store,
                fetcher = LatestReleaseFetcher { _, _ -> UpdateCheckResult.Available(release120, null) },
            )
        coordinator.checkOnAppLaunch("1.1.0", 200_000_152L)
        val restoredAssets = store.load()?.toRelease()?.assets
        assertNotNull(restoredAssets)
        assertEquals(
            "https://github.com/malekhassan384-ship-it/Drop/releases/download/v1.2.0/Drop-Downloader-v1.2.0-universal-release.apk",
            UpdateUtil.selectCompatibleApkAsset(restoredAssets, listOf("arm64-v8a"))
                ?.browserDownloadUrl,
        )

        val cleanNamedAssets =
            listOf(
                AssetsItem(
                    name = "DROP-v1.2.0.apk",
                    size = 24_500_000,
                    browserDownloadUrl =
                        "https://github.com/malekhassan384-ship-it/Drop/releases/download/v1.2.0/DROP-v1.2.0.apk",
                )
            )
        assertEquals(
            "https://github.com/malekhassan384-ship-it/Drop/releases/download/v1.2.0/DROP-v1.2.0.apk",
            UpdateUtil.selectCompatibleApkAsset(cleanNamedAssets, listOf("arm64-v8a"))
                ?.browserDownloadUrl,
        )
    }
}
