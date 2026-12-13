package com.junkfood.seal

import com.junkfood.seal.util.DEFAULT_INTERVAL
import com.junkfood.seal.util.INTERVAL_DAY
import com.junkfood.seal.util.UpdateIntervalList
import com.junkfood.seal.util.UpdateUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DropEngineReliabilityTests {

    @Test
    fun defaultEngineUpdateIntervalIsEveryDay() {
        assertEquals(86_400_000L, INTERVAL_DAY)
        assertEquals(INTERVAL_DAY, DEFAULT_INTERVAL)
        assertTrue(UpdateIntervalList.containsKey(INTERVAL_DAY))
    }

    @Test
    fun extractorAndOutdatedEngineFailuresTriggerSelfHealDetection() {
        assertTrue(
            UpdateUtil.isExtractorOrOutdatedEngineFailureMessage(
                "ERROR: [youtube] dQw4w9WgXcQ: Unable to extract nsig function"
            )
        )
        assertTrue(
            UpdateUtil.isExtractorOrOutdatedEngineFailureMessage(
                "ERROR: HTTP Error 403: Forbidden"
            )
        )
        assertTrue(
            UpdateUtil.isExtractorOrOutdatedEngineFailureMessage(
                "ERROR: Requested format is not available."
            )
        )
        assertTrue(
            UpdateUtil.isExtractorOrOutdatedEngineFailure(
                IllegalStateException("Wrapper error", RuntimeException("Sign in to confirm you're not a bot"))
            )
        )
    }

    @Test
    fun transientNetworkAndCancelErrorsDoNotMisclassifyAsExtractorFailure() {
        assertFalse(
            UpdateUtil.isExtractorOrOutdatedEngineFailureMessage("java.net.SocketTimeoutException: timeout")
        )
        assertFalse(
            UpdateUtil.isExtractorOrOutdatedEngineFailureMessage("Canceled by user")
        )
        assertFalse(UpdateUtil.isExtractorOrOutdatedEngineFailure(null))
    }
}
