package com.cobo.app.screen

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageViewerChromeTest {

    @Test
    fun autoHidesWhenEnabledVisibleAndMenuClosed() {
        assertTrue(
            shouldAutoHideImageViewerChrome(
                autoHideEnabled = true,
                chromeVisible = true,
                menuOpen = false,
            ),
        )
    }

    @Test
    fun skipsAutoHideWhenDisabledHiddenOrMenuOpen() {
        assertFalse(shouldAutoHideImageViewerChrome(autoHideEnabled = false, chromeVisible = true, menuOpen = false))
        assertFalse(shouldAutoHideImageViewerChrome(autoHideEnabled = true, chromeVisible = false, menuOpen = false))
        assertFalse(shouldAutoHideImageViewerChrome(autoHideEnabled = true, chromeVisible = true, menuOpen = true))
        assertFalse(
            shouldAutoHideImageViewerChrome(
                autoHideEnabled = true,
                chromeVisible = true,
                menuOpen = false,
                shareSheetOpen = true,
            ),
        )
    }

    @Test
    fun hidesSystemBarsWithChromeUnlessOverlayOrExiting() {
        assertTrue(
            shouldShowImageViewerSystemBars(
                chromeVisible = true,
                menuOpen = false,
                avatarMoreOpen = false,
                cropDialogOpen = false,
                exiting = false,
            ),
        )
        assertFalse(
            shouldShowImageViewerSystemBars(
                chromeVisible = false,
                menuOpen = false,
                avatarMoreOpen = false,
                cropDialogOpen = false,
                exiting = false,
            ),
        )
        assertTrue(
            shouldShowImageViewerSystemBars(
                chromeVisible = false,
                menuOpen = true,
                avatarMoreOpen = false,
                cropDialogOpen = false,
                exiting = false,
            ),
        )
        assertTrue(
            shouldShowImageViewerSystemBars(
                chromeVisible = false,
                menuOpen = false,
                avatarMoreOpen = false,
                cropDialogOpen = false,
                exiting = true,
            ),
        )
        assertTrue(
            shouldShowImageViewerSystemBars(
                chromeVisible = false,
                menuOpen = false,
                avatarMoreOpen = false,
                cropDialogOpen = false,
                exiting = false,
                shareSheetOpen = true,
            ),
        )
    }

    // C27: 打开时默认隐藏顶栏默认关闭，开启后图片与视频初始均为隐藏态。
    @Test
    fun initialChromeVisibilityFollowsHideByDefaultSetting() {
        assertTrue(initialMediaChromeVisible(hideByDefault = false))
        assertFalse(initialMediaChromeVisible(hideByDefault = true))
    }

    @Test
    fun releasesSystemBarOwnershipImmediatelyWhenExitingOrScrimBelowHalf() {
        assertTrue(shouldImageViewerOwnSystemBars(exiting = false, bgAlpha = 1f))
        assertTrue(shouldImageViewerOwnSystemBars(exiting = false, bgAlpha = 0.5f))
        assertFalse(shouldImageViewerOwnSystemBars(exiting = false, bgAlpha = 0.49f))
        assertFalse(shouldImageViewerOwnSystemBars(exiting = true, bgAlpha = 1f))
    }

    @Test
    fun dragDismissExitDrivesScrimAndTranslationFromSingleUnifiedProgress() {
        assertEquals(340, resolveDismissExitMillis(startBgAlpha = 1f, needsLongScroll = false))
        assertEquals(265, resolveDismissExitMillis(startBgAlpha = 0.5f, needsLongScroll = false))
        assertEquals(460, resolveDismissExitMillis(startBgAlpha = 0.8f, needsLongScroll = true))

        assertEquals(0.8f, computeDismissExitBgAlpha(startBgAlpha = 0.8f, exitProgress = 0f), 0.0001f)
        assertEquals(0f, computeDismissExitBgAlpha(startBgAlpha = 0.8f, exitProgress = 0.85f), 0.0001f)
        assertEquals(0f, computeDismissExitBgAlpha(startBgAlpha = 0.8f, exitProgress = 1f), 0.0001f)

        val start = Offset(0f, 300f)
        val target = Offset(200f, -400f)
        assertEquals(start, computeDismissExitTranslation(start, target, shrink = 0f))
        assertEquals(Offset(100f, -50f), computeDismissExitTranslation(start, target, shrink = 0.5f))
        assertEquals(target, computeDismissExitTranslation(start, target, shrink = 1f))

        // 带甩手初速度时首尾依然精准对齐起止点，中段顺着甩出方向带柔和惯性偏移。
        val inertia = computeDismissExitVelocityOffset(Offset(0f, 2400f), exitMillis = 320, maxSpanPx = 1000f)
        assertTrue(inertia.y > 0f && inertia.y <= 160.1f)
        assertEquals(start, computeDismissExitTranslation(start, target, shrink = 0f, velocityOffset = inertia))
        assertTrue(
            computeDismissExitTranslation(start, target, shrink = 0.3f, velocityOffset = inertia).y >
                computeDismissExitTranslation(start, target, shrink = 0.3f).y,
        )
        assertEquals(target, computeDismissExitTranslation(start, target, shrink = 1f, velocityOffset = inertia))
    }
}
