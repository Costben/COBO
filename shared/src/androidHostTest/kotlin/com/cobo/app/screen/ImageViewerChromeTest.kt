package com.cobo.app.screen

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    // C1: 隐藏顶栏模式下，拖拽、回弹和拖拽退场期间保留系统栏所有权与隐藏态，仅路由级退场立即释放。
    @Test
    fun keepsSystemBarOwnershipWhileHiddenChromeDismissInProgress() {
        assertTrue(
            shouldImageViewerOwnSystemBars(
                exiting = false,
                bgAlpha = 0.2f,
                dismissInProgress = true,
                transitionExiting = false,
                systemBarsVisible = false,
            ),
        )
        assertTrue(
            shouldImageViewerOwnSystemBars(
                exiting = false,
                bgAlpha = 0.5f,
                dismissInProgress = true,
                transitionExiting = false,
                systemBarsVisible = false,
            ),
        )
        assertTrue(
            shouldImageViewerOwnSystemBars(
                exiting = true,
                bgAlpha = 0f,
                dismissInProgress = true,
                transitionExiting = false,
                systemBarsVisible = false,
            ),
        )
        assertFalse(
            shouldImageViewerOwnSystemBars(
                exiting = true,
                bgAlpha = 1f,
                dismissInProgress = true,
                transitionExiting = true,
                systemBarsVisible = false,
            ),
        )
        assertFalse(
            shouldImageViewerOwnSystemBars(
                exiting = false,
                bgAlpha = 0.4f,
                dismissInProgress = false,
                transitionExiting = false,
                systemBarsVisible = false,
            ),
        )
        assertFalse(
            shouldImageViewerOwnSystemBars(
                exiting = false,
                bgAlpha = 0.4f,
                dismissInProgress = true,
                transitionExiting = false,
                systemBarsVisible = true,
            ),
        )
        assertFalse(
            shouldImageViewerOwnSystemBars(
                exiting = true,
                bgAlpha = 0.8f,
                dismissInProgress = true,
                transitionExiting = false,
                systemBarsVisible = true,
            ),
        )
        assertFalse(
            shouldShowImageViewerSystemBars(
                chromeVisible = false,
                menuOpen = false,
                avatarMoreOpen = false,
                cropDialogOpen = false,
                exiting = false,
                shareSheetOpen = false,
            ),
        )
        assertTrue(
            shouldShowImageViewerSystemBars(
                chromeVisible = false,
                menuOpen = false,
                avatarMoreOpen = false,
                cropDialogOpen = false,
                exiting = true,
                shareSheetOpen = false,
            ),
        )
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

    // C1: 看图页顶栏在空间充足时保持页码居中，窄屏/大字号/多按钮组合下保持最小间距绝不重叠。
    @Test
    fun topBarCounterStaysCenteredWhenSpaceAllows() {
        val maxWidth = resolveImageViewerTopBarCenterMaxWidth(
            containerWidth = 388,
            startWidth = 40,
            endWidth = 152,
            minGap = 8,
            minCenterWidth = 40,
        )
        assertEquals(180, maxWidth)
        assertEquals(
            166,
            resolveImageViewerTopBarCenterX(
                containerWidth = 388,
                startWidth = 40,
                centerWidth = 56,
                endWidth = 152,
                minGap = 8,
            ),
        )
    }

    @Test
    fun topBarCounterShiftsLeftToAvoidOverlappingRightActions() {
        // 360dp 屏宽（扣左右 12dp 后 336dp）+ 3 个右侧按钮（原图 + 保存 + 分享）
        val container = 336
        val start = 40
        val center = 58
        val end = 152
        val gap = 8
        val maxWidth = resolveImageViewerTopBarCenterMaxWidth(container, start, end, gap, minCenterWidth = 40)
        assertEquals(128, maxWidth)

        val centerX = resolveImageViewerTopBarCenterX(container, start, center, end, gap)!!
        assertEquals(container - end - gap - center, centerX)
        assertTrue(centerX >= start + gap)
        assertTrue(centerX + center <= container - end - gap)
    }

    @Test
    fun topBarCounterHandlesLargeFontAndOuterScreenClearance() {
        // 模拟大字号下右侧「原图」与页码同时变宽，以及外屏右上挖孔避让导致可用宽度收窄
        val container = 358
        val start = 40
        val center = 72
        val end = 166
        val gap = 8
        val maxWidth = resolveImageViewerTopBarCenterMaxWidth(container, start, end, gap, minCenterWidth = 40)
        assertEquals(136, maxWidth)

        val centerX = resolveImageViewerTopBarCenterX(container, start, center, end, gap)!!
        assertEquals(112, centerX)
        assertEquals(184, centerX + center)
        assertEquals(192, container - end)
    }

    @Test
    fun topBarCounterCentersWithoutEndButtonsAndShiftsRightWhenStartWider() {
        assertEquals(
            140,
            resolveImageViewerTopBarCenterX(
                containerWidth = 336,
                startWidth = 40,
                centerWidth = 56,
                endWidth = 0,
                minGap = 8,
            ),
        )
        assertEquals(
            168,
            resolveImageViewerTopBarCenterX(
                containerWidth = 336,
                startWidth = 160,
                centerWidth = 56,
                endWidth = 40,
                minGap = 8,
            ),
        )
    }

    @Test
    fun topBarCounterConstrainsOrHidesWhenGapTooSmall() {
        // 极端窄屏（容器 240dp）：可用宽度 48dp >= 最小宽度 40dp，允许收窄后置于空隙内不重叠
        val tightMax = resolveImageViewerTopBarCenterMaxWidth(
            containerWidth = 240,
            startWidth = 40,
            endWidth = 136,
            minGap = 8,
            minCenterWidth = 40,
        )
        assertEquals(48, tightMax)
        assertEquals(
            48,
            resolveImageViewerTopBarCenterX(
                containerWidth = 240,
                startWidth = 40,
                centerWidth = tightMax,
                endWidth = 136,
                minGap = 8,
            ),
        )
        assertNull(
            resolveImageViewerTopBarCenterX(
                containerWidth = 240,
                startWidth = 40,
                centerWidth = 56,
                endWidth = 136,
                minGap = 8,
            ),
        )

        // 超窄屏（可用空隙 < 40dp）：返回 0，避免绘制变形胶囊或重叠
        assertEquals(
            0,
            resolveImageViewerTopBarCenterMaxWidth(
                containerWidth = 220,
                startWidth = 40,
                endWidth = 136,
                minGap = 8,
                minCenterWidth = 40,
            ),
        )
    }
}
