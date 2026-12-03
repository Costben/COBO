package com.cobo.app.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemMediaSessionTest {

    @Test
    fun syncSystemMediaRequiresEnabledAndBoundPlayer() {
        assertFalse(shouldSyncSystemMedia(systemMediaEnabled = false, isBoundPlayer = false))
        assertFalse(shouldSyncSystemMedia(systemMediaEnabled = false, isBoundPlayer = true))
        assertFalse(shouldSyncSystemMedia(systemMediaEnabled = true, isBoundPlayer = false))
        assertTrue(shouldSyncSystemMedia(systemMediaEnabled = true, isBoundPlayer = true))
    }

    @Test
    fun ensurePlaybackServiceRequiresActiveSessionAndNoAttachedService() {
        assertFalse(shouldEnsurePlaybackService(hasSession = false, serviceAttached = false))
        assertFalse(shouldEnsurePlaybackService(hasSession = false, serviceAttached = true))
        assertFalse(shouldEnsurePlaybackService(hasSession = true, serviceAttached = true))
        assertTrue(shouldEnsurePlaybackService(hasSession = true, serviceAttached = false))
    }

    @Test
    fun promoteForegroundBeforeStopRunsOnlyWhenNotForegroundAndNoSession() {
        assertTrue(shouldPromoteForegroundBeforeStop(startedForeground = false, hasSession = false))
        assertFalse(shouldPromoteForegroundBeforeStop(startedForeground = true, hasSession = false))
        assertFalse(shouldPromoteForegroundBeforeStop(startedForeground = false, hasSession = true))
        assertFalse(shouldPromoteForegroundBeforeStop(startedForeground = true, hasSession = true))
    }
}
