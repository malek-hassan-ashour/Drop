package com.junkfood.seal

import com.junkfood.seal.util.DropLinks
import com.junkfood.seal.util.SafeIntentUtil
import com.junkfood.seal.util.UpdateReminderPolicy
import com.junkfood.seal.util.UpdateReminderPolicy.Decision
import com.junkfood.seal.util.UpdateReminderPolicy.EligibilityInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateReminderAndLinksTests {

    @Test
    fun updateReminder_seedsInitialTimestampOnlyWhenIdle() {
        val decision =
            UpdateReminderPolicy.evaluate(
                EligibilityInput(
                    nowMs = 1_000_000L,
                    lastReminderAtMs = 0L,
                    hasActiveDownloads = false,
                    isAudioPlaying = false,
                    isVideoPlaying = false,
                )
            )
        assertEquals(Decision.SEED_INITIAL_TIMESTAMP, decision)
    }

    @Test
    fun updateReminder_enforcesThreeDayCooldownAndTriggersAtBoundary() {
        val start = 10_000_000L
        val threeDays = UpdateReminderPolicy.THREE_DAYS_MS
        assertEquals(3L * 24L * 60L * 60L * 1000L, threeDays)

        val beforeThreeDays =
            UpdateReminderPolicy.evaluate(
                EligibilityInput(
                    nowMs = start + threeDays - 1L,
                    lastReminderAtMs = start,
                    hasActiveDownloads = false,
                    isAudioPlaying = false,
                    isVideoPlaying = false,
                )
            )
        assertEquals(Decision.COOLDOWN_NOT_ELAPSED, beforeThreeDays)

        val atThreeDays =
            UpdateReminderPolicy.evaluate(
                EligibilityInput(
                    nowMs = start + threeDays,
                    lastReminderAtMs = start,
                    hasActiveDownloads = false,
                    isAudioPlaying = false,
                    isVideoPlaying = false,
                )
            )
        assertEquals(Decision.CHECK_AND_REMIND, atThreeDays)
    }

    @Test
    fun updateReminder_suppressesDuringActiveDownloadsAudioOrVideoPlayback() {
        val baseTime = 1_000_000_000L
        val staleLastReminder = 1_000L

        assertEquals(
            Decision.SUPPRESSED_ACTIVE_WORK,
            UpdateReminderPolicy.evaluate(
                EligibilityInput(
                    nowMs = baseTime,
                    lastReminderAtMs = staleLastReminder,
                    hasActiveDownloads = true,
                    isAudioPlaying = false,
                    isVideoPlaying = false,
                )
            ),
        )
        assertEquals(
            Decision.SUPPRESSED_ACTIVE_WORK,
            UpdateReminderPolicy.evaluate(
                EligibilityInput(
                    nowMs = baseTime,
                    lastReminderAtMs = staleLastReminder,
                    hasActiveDownloads = false,
                    isAudioPlaying = true,
                    isVideoPlaying = false,
                )
            ),
        )
        assertEquals(
            Decision.SUPPRESSED_ACTIVE_WORK,
            UpdateReminderPolicy.evaluate(
                EligibilityInput(
                    nowMs = baseTime,
                    lastReminderAtMs = staleLastReminder,
                    hasActiveDownloads = false,
                    isAudioPlaying = false,
                    isVideoPlaying = true,
                )
            ),
        )
    }

    @Test
    fun officialLinksAndSafeIntentHelpers_matchDropIdentity() {
        assertEquals("https://drop-website-one.vercel.app/", DropLinks.OFFICIAL_WEBSITE_URL)
        assertEquals("https://github.com/malekhassan384-ship-it", DropLinks.DEVELOPER_GITHUB)
        assertEquals("Drop-Downloader-", DropLinks.GITHUB_REPO)
        assertEquals(
            "https://github.com/malekhassan384-ship-it/Drop-Downloader-",
            DropLinks.REPOSITORY_URL,
        )
        assertEquals(
            "https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases",
            DropLinks.RELEASES_URL,
        )
        assertEquals(
            "https://github.com/malekhassan384-ship-it/Drop-Downloader-/releases/latest",
            DropLinks.LATEST_RELEASE_URL,
        )
        assertEquals(
            "https://api.github.com/repos/malekhassan384-ship-it/Drop-Downloader-/releases/latest",
            DropLinks.LATEST_RELEASE_API_URL,
        )
        assertEquals(
            "https://api.github.com/repos/malekhassan384-ship-it/Drop-Downloader-/releases",
            DropLinks.RELEASES_API_URL,
        )
        assertEquals(
            "https://github.com/malekhassan384-ship-it/Drop-Downloader-/issues",
            DropLinks.ISSUES_URL,
        )
        assertEquals("https://t.me/Sphin_88", DropLinks.TELEGRAM_URL)
        assertEquals("malekhassan384@gmail.com", DropLinks.SUPPORT_EMAIL)

        assertEquals(
            DropLinks.TELEGRAM_URL,
            SafeIntentUtil.normalizeExternalUrl("  https://t.me/Sphin_88 "),
        )
        assertNull(SafeIntentUtil.normalizeExternalUrl("javascript:alert(1)"))
        assertNull(SafeIntentUtil.normalizeExternalUrl(""))

        val mailto =
            SafeIntentUtil.buildMailtoUriString(
                email = DropLinks.SUPPORT_EMAIL,
                subject = "Drop Support",
            )
        assertTrue(mailto.startsWith("mailto:malekhassan384@gmail.com?subject="))
        assertTrue(mailto.contains("Drop%20Support"))
    }
}
