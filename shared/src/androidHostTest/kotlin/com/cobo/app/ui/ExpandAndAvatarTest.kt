package com.cobo.app.ui

import coil3.memory.MemoryCache
import com.cobo.app.data.AnimationSpeed
import com.cobo.app.ui.components.AvatarMemoryKeyCache
import com.cobo.app.ui.components.canonicalAvatarCacheKey
import com.cobo.app.ui.components.canonicalAvatarMediaId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpandAndAvatarTest {
    @Test
    fun canonicalAvatarCacheKeyNormalizesWeiboCdnHostAndRotatingSignatureQuery() {
        val timelineUrl = "https://tvax2.sinaimg.cn/crop.0.0.512.512.180/006abcde1234.jpg?KID=imgbed,tva&Expires=1795585000&ssig=AAA111"
        val detailUrl = "https://tvax4.sinaimg.cn/crop.0.0.512.512.180/006abcde1234.jpg?KID=imgbed,tva&Expires=1795589999&ssig=BBB222"
        val otherAvatar = "https://tvax4.sinaimg.cn/crop.0.0.512.512.180/006different.jpg?KID=imgbed,tva&Expires=1795589999&ssig=BBB222"

        assertEquals(
            canonicalAvatarCacheKey(timelineUrl),
            canonicalAvatarCacheKey(detailUrl),
        )
        assertNotEquals(
            canonicalAvatarCacheKey(timelineUrl),
            canonicalAvatarCacheKey(otherAvatar),
        )
    }

    @Test
    fun canonicalAvatarMediaIdMatchesSameUserAcrossResolutionPathsAndExcludesDefaults() {
        val timelineUrl = "https://tvax2.sinaimg.cn/crop.0.0.512.512.180/006abcde1234.jpg?KID=imgbed,tva&Expires=1795585000&ssig=AAA111"
        val hdDetailUrl = "https://wx1.sinaimg.cn/orj480/006abcde1234.jpg"
        val otherAvatar = "https://tvax4.sinaimg.cn/orj480/006different.jpg"
        val defaultAvatar = "https://tvax1.sinaimg.cn/default/images/default_avatar_male_180.gif?Expires=1795459984"
        val nonSinaUrl = "https://example.com/avatar/006abcde1234.jpg"

        assertEquals("006abcde1234.jpg", canonicalAvatarMediaId(timelineUrl))
        assertEquals(canonicalAvatarMediaId(timelineUrl), canonicalAvatarMediaId(hdDetailUrl))
        assertNotEquals(canonicalAvatarMediaId(timelineUrl), canonicalAvatarMediaId(otherAvatar))
        assertNull(canonicalAvatarMediaId(defaultAvatar))
        assertNull(canonicalAvatarMediaId(nonSinaUrl))
    }

    @Test
    fun avatarMemoryKeyCachePreservesExactKeyAndEvictsOldestBeyondCapacity() {
        AvatarMemoryKeyCache.clear()
        try {
            val firstKey = MemoryCache.Key("avatar:first", mapOf("coil#size" to "256x256"))
            AvatarMemoryKeyCache.put("avatar:first", firstKey)
            assertEquals(firstKey, AvatarMemoryKeyCache.get("avatar:first"))

            for (i in 1..256) {
                AvatarMemoryKeyCache.put("avatar:$i", MemoryCache.Key("avatar:$i"))
            }
            assertNull(AvatarMemoryKeyCache.get("avatar:first"))
            assertEquals(MemoryCache.Key("avatar:256"), AvatarMemoryKeyCache.get("avatar:256"))
        } finally {
            AvatarMemoryKeyCache.clear()
        }
    }

    @Test
    fun predictivePopPreparationAndResetManageBelowFrozenCleanly() {
        val entry = NavEntry(Route.Profile("1001")).apply {
            previewing = true
            followFlingActive = true
        }
        assertFalse(prepareExpandPredictivePop(entry))
        assertTrue(entry.belowFrozen)

        resetPredictivePopState(entry, exiting = false)
        assertFalse(entry.exiting)
        assertFalse(entry.previewing)
        assertFalse(entry.followFlingActive)
        assertFalse(entry.belowFrozen)

        entry.previewing = true
        entry.followFlingActive = true
        entry.belowFrozen = true
        resetPredictivePopState(entry, exiting = true)
        assertTrue(entry.exiting)
        assertFalse(entry.previewing)
        assertFalse(entry.followFlingActive)
        assertFalse(entry.belowFrozen)
    }

    @Test
    fun animationSpeedProvidesThreeOrderedTiers() {
        assertEquals(3, AnimationSpeed.entries.size)
        assertEquals(AnimationSpeed.Standard, AnimationSpeed.fromKey(null))
        assertEquals(AnimationSpeed.Slow, AnimationSpeed.fromKey("slow"))
        assertTrue(AnimationSpeed.Fast.scaleDuration(ExpandEnterMillis) < AnimationSpeed.Standard.scaleDuration(ExpandEnterMillis))
        assertTrue(AnimationSpeed.Standard.scaleDuration(ExpandEnterMillis) < AnimationSpeed.Slow.scaleDuration(ExpandEnterMillis))
    }

    @Test
    fun expandDetailOverlaySkipsDoubleFadeWhenSnapshotIsActive() {
        // When an opaque card snapshot crossfades over the detail layer, the detail surface overlay
        // must stay 0 so bright media does not dip to 0.75x in dark mode (or flash brighter in light).
        assertEquals(
            0f,
            computeExpandDetailOverlayAlpha(
                hasWallpaper = false,
                hasSnapshot = true,
                warming = false,
                contentAlpha = 0.5f,
            ),
            0.001f,
        )
        assertEquals(
            0f,
            computeExpandDetailOverlayAlpha(
                hasWallpaper = false,
                hasSnapshot = true,
                warming = true,
                contentAlpha = 0f,
            ),
            0.001f,
        )
        // Without a snapshot, fall back to the solid surface mask until the detail page fades in.
        assertEquals(
            0.5f,
            computeExpandDetailOverlayAlpha(
                hasWallpaper = false,
                hasSnapshot = false,
                warming = false,
                contentAlpha = 0.5f,
            ),
            0.001f,
        )
        assertEquals(
            1f,
            computeExpandDetailOverlayAlpha(
                hasWallpaper = false,
                hasSnapshot = false,
                warming = true,
                contentAlpha = 0f,
            ),
            0.001f,
        )
        // Wallpaper mode keeps the detail layer transparent instead of washing it with surface.
        assertEquals(
            0f,
            computeExpandDetailOverlayAlpha(
                hasWallpaper = true,
                hasSnapshot = false,
                warming = false,
                contentAlpha = 0.5f,
            ),
            0.001f,
        )
    }

    @Test
    fun detailExpandCropRemovesTopBarAndSideMarginsBeforeCrossfade() {
        val full = computeDetailExpandCrop(
            enabled = true,
            leftInsetPx = 36f,
            rightInsetPx = 36f,
            topInsetPx = 300f,
            p = 1f,
            exiting = true,
        )
        assertEquals(0f, full.left, 0.001f)
        assertEquals(0f, full.right, 0.001f)
        assertEquals(0f, full.top, 0.001f)

        val crossfadeStart = computeDetailExpandCrop(
            enabled = true,
            leftInsetPx = 36f,
            rightInsetPx = 36f,
            topInsetPx = 300f,
            p = 0.24f,
            exiting = true,
        )
        assertEquals(36f, crossfadeStart.left, 0.001f)
        assertEquals(36f, crossfadeStart.right, 0.001f)
        assertEquals(300f, crossfadeStart.top, 0.001f)

        val midExit = computeDetailExpandCrop(
            enabled = true,
            leftInsetPx = 36f,
            rightInsetPx = 36f,
            topInsetPx = 300f,
            p = 0.62f,
            exiting = true,
        )
        assertTrue(midExit.top > 150f && midExit.top < 300f)
        assertTrue(midExit.left > 18f && midExit.left < 36f)

        val nonDetail = computeDetailExpandCrop(
            enabled = false,
            leftInsetPx = 36f,
            rightInsetPx = 36f,
            topInsetPx = 100f,
            p = 0.5f,
            exiting = true,
        )
        assertEquals(0f, nonDetail.left, 0.001f)
        assertEquals(0f, nonDetail.right, 0.001f)
        assertEquals(50f, nonDetail.top, 0.001f)
    }

    @Test
    fun computeBarAvoidanceScrollDeltaHandlesCardsAndOversizedImages() {
        // Card already clear of both bars
        assertEquals(0f, computeBarAvoidanceScrollDelta(200f, 600f, 150f, 920f), 0.001f)
        // Card tucked under top bar -> scroll up (negative delta) to move card down
        assertEquals(-70f, computeBarAvoidanceScrollDelta(80f, 430f, 150f, 920f), 0.001f)
        // Card tucked under bottom bar -> scroll down (positive delta) to lift card up
        assertEquals(130f, computeBarAvoidanceScrollDelta(700f, 1050f, 150f, 920f), 0.001f)
        // Oversized card with active image under bottom bar -> lifts active image clear
        assertEquals(
            130f,
            computeBarAvoidanceScrollDelta(
                cardTop = 100f,
                cardBottom = 1200f,
                topLine = 150f,
                bottomLine = 920f,
                preferredTop = 850f,
                preferredBottom = 1050f,
            ),
            0.001f,
        )
        // Oversized card with active image under top bar -> brings active image down clear
        assertEquals(
            -60f,
            computeBarAvoidanceScrollDelta(
                cardTop = -200f,
                cardBottom = 1100f,
                topLine = 150f,
                bottomLine = 920f,
                preferredTop = 90f,
                preferredBottom = 290f,
            ),
            0.001f,
        )
        // Oversized card whose active image is already visible -> no unnecessary jump
        assertEquals(
            0f,
            computeBarAvoidanceScrollDelta(
                cardTop = 80f,
                cardBottom = 1300f,
                topLine = 150f,
                bottomLine = 920f,
                preferredTop = 300f,
                preferredBottom = 600f,
            ),
            0.001f,
        )
    }

    @Test
    fun coverOriginWaitsForFirstFrameCaptureThenFreezesOverlaySnapshot() {
        // Non-cover thumbnails hide immediately while viewing.
        assertTrue(
            shouldHideOriginImage(
                isViewing = true,
                hasCoverOverlay = false,
                captureRequested = false,
                topBarCapturedForCurrentTick = false,
            ),
        )
        // Not viewing -> never hide.
        assertFalse(
            shouldHideOriginImage(
                isViewing = false,
                hasCoverOverlay = true,
                captureRequested = true,
                topBarCapturedForCurrentTick = true,
            ),
        )
        // Cover stays visible on frame 1 until topBar snapshot captures the real cover backdrop.
        assertFalse(
            shouldHideOriginImage(
                isViewing = true,
                hasCoverOverlay = true,
                captureRequested = true,
                topBarCapturedForCurrentTick = false,
            ),
        )
        // Once captured for the current open tick, hide cover to prevent drag ghosting.
        assertTrue(
            shouldHideOriginImage(
                isViewing = true,
                hasCoverOverlay = true,
                captureRequested = true,
                topBarCapturedForCurrentTick = true,
            ),
        )
        // Overlay records on tick advance (or fallback when active without content), then freezes.
        assertTrue(shouldRecordCoverOverlayPart(captureTick = 1, lastCapturedTick = 0, active = true, hasContent = false))
        assertTrue(shouldRecordCoverOverlayPart(captureTick = 2, lastCapturedTick = 1, active = false, hasContent = true))
        assertFalse(shouldRecordCoverOverlayPart(captureTick = 1, lastCapturedTick = 1, active = true, hasContent = true))
        assertTrue(shouldRecordCoverOverlayPart(captureTick = 0, lastCapturedTick = 0, active = true, hasContent = false))
    }
}
