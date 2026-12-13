package com.junkfood.seal.util

/**
 * Pure policy for the 3-day in-app update reminder.
 *
 * Ensures the reminder never interrupts active downloads or active audio/video playback,
 * seeds the initial timestamp on first launch, and fires once every [THREE_DAYS_MS].
 */
object UpdateReminderPolicy {
    const val THREE_DAYS_MS: Long = 3L * 24L * 60L * 60L * 1000L

    data class EligibilityInput(
        val nowMs: Long,
        val lastReminderAtMs: Long,
        val hasActiveDownloads: Boolean,
        val isAudioPlaying: Boolean,
        val isVideoPlaying: Boolean,
    )

    enum class Decision {
        SEED_INITIAL_TIMESTAMP,
        SUPPRESSED_ACTIVE_WORK,
        COOLDOWN_NOT_ELAPSED,
        CHECK_AND_REMIND,
    }

    fun evaluate(
        input: EligibilityInput,
        intervalMs: Long = THREE_DAYS_MS,
    ): Decision {
        if (input.hasActiveDownloads || input.isAudioPlaying || input.isVideoPlaying) {
            return Decision.SUPPRESSED_ACTIVE_WORK
        }
        if (input.lastReminderAtMs <= 0L) {
            return Decision.SEED_INITIAL_TIMESTAMP
        }
        val elapsed = input.nowMs - input.lastReminderAtMs
        return if (elapsed >= intervalMs) {
            Decision.CHECK_AND_REMIND
        } else {
            Decision.COOLDOWN_NOT_ELAPSED
        }
    }
}
