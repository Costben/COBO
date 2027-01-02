package com.cobo.app.screen

import com.cobo.app.ui.zeroDipCrossfadeBottomAlpha
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileHeaderCollapseTest {

    @Test
    fun collapseDeltaConsumesUpwardScrollAndClampsAtMaxCollapse() {
        val (c1, d1) = ProfileHeaderCollapseMath.collapseDelta(
            currentCollapsePx = 0f,
            maxCollapsePx = 300f,
            deltaY = -120f,
        )
        assertEquals(120f, c1, 0.001f)
        assertEquals(-120f, d1, 0.001f)

        val (c2, d2) = ProfileHeaderCollapseMath.collapseDelta(
            currentCollapsePx = 240f,
            maxCollapsePx = 300f,
            deltaY = -150f,
        )
        assertEquals(300f, c2, 0.001f)
        assertEquals(-60f, d2, 0.001f)

        val (cNoop, dNoop) = ProfileHeaderCollapseMath.collapseDelta(
            currentCollapsePx = 100f,
            maxCollapsePx = 300f,
            deltaY = 50f,
        )
        assertEquals(100f, cNoop, 0.001f)
        assertEquals(0f, dNoop, 0.001f)
    }

    @Test
    fun expandDeltaRestoresHeaderAndHandsRemainingPullToRefresh() {
        val (e1, d1) = ProfileHeaderCollapseMath.expandDelta(
            currentCollapsePx = 100f,
            deltaY = 140f,
        )
        assertEquals(0f, e1, 0.001f)
        assertEquals(100f, d1, 0.001f)

        val (eZero, dZero) = ProfileHeaderCollapseMath.expandDelta(
            currentCollapsePx = 0f,
            deltaY = 80f,
        )
        assertEquals(0f, eZero, 0.001f)
        assertEquals(0f, dZero, 0.001f)
    }

    @Test
    fun expandTwoStageRestoresTailBeforeHeaderCollapse() {
        val (c1, t1, d1) = ProfileHeaderCollapseMath.expandTwoStage(
            currentCollapsePx = 220f,
            currentTailOffsetPx = 90f,
            deltaY = 50f,
        )
        assertEquals(220f, c1, 0.001f)
        assertEquals(40f, t1, 0.001f)
        assertEquals(50f, d1, 0.001f)

        val (c2, t2, d2) = ProfileHeaderCollapseMath.expandTwoStage(
            currentCollapsePx = 220f,
            currentTailOffsetPx = 40f,
            deltaY = 100f,
        )
        assertEquals(160f, c2, 0.001f)
        assertEquals(0f, t2, 0.001f)
        assertEquals(100f, d2, 0.001f)

        val (c3, t3, d3) = ProfileHeaderCollapseMath.expandTwoStage(
            currentCollapsePx = 60f,
            currentTailOffsetPx = 40f,
            deltaY = 180f,
        )
        assertEquals(0f, c3, 0.001f)
        assertEquals(0f, t3, 0.001f)
        assertEquals(100f, d3, 0.001f)

        val (cNoop, tNoop, dNoop) = ProfileHeaderCollapseMath.expandTwoStage(
            currentCollapsePx = 60f,
            currentTailOffsetPx = 40f,
            deltaY = -20f,
        )
        assertEquals(60f, cNoop, 0.001f)
        assertEquals(40f, tNoop, 0.001f)
        assertEquals(0f, dNoop, 0.001f)
    }

    @Test
    fun dockFractionRampsLinearlyAndHandlesBoundaryValues() {
        assertEquals(1f, ProfileHeaderCollapseMath.dockFraction(0f, 0f, 56f), 0.001f)
        assertEquals(0f, ProfileHeaderCollapseMath.dockFraction(199f, 200f, 0f), 0.001f)
        assertEquals(1f, ProfileHeaderCollapseMath.dockFraction(200f, 200f, 0f), 0.001f)
        assertEquals(0f, ProfileHeaderCollapseMath.dockFraction(100f, 200f, 50f), 0.001f)
        assertEquals(0f, ProfileHeaderCollapseMath.dockFraction(150f, 200f, 50f), 0.001f)
        assertEquals(0.25f, ProfileHeaderCollapseMath.dockFraction(162.5f, 200f, 50f), 0.001f)
        assertEquals(0.5f, ProfileHeaderCollapseMath.dockFraction(175f, 200f, 50f), 0.001f)
        assertEquals(1f, ProfileHeaderCollapseMath.dockFraction(200f, 200f, 50f), 0.001f)
        assertEquals(1f, ProfileHeaderCollapseMath.dockFraction(260f, 200f, 50f), 0.001f)
    }

    @Test
    fun zeroDipCrossfadeMaintainsCompositeTargetAlphaWithoutDip() {
        val targets = listOf(0f, 0.4f, 0.75f, 1f)
        val tops = listOf(0f, 0.25f, 0.5f, 0.99f, 1f)
        for (target in targets) {
            for (top in tops) {
                val bottom = zeroDipCrossfadeBottomAlpha(targetAlpha = target, topLayerAlpha = top)
                val effectiveTop = top.coerceIn(0f, target)
                val composite = effectiveTop + (1f - effectiveTop) * bottom
                assertEquals("target=$target top=$top", target, composite, 0.002f)
            }
        }
        assertEquals(0f, zeroDipCrossfadeBottomAlpha(targetAlpha = 1f, topLayerAlpha = 1f), 0.001f)
        assertEquals(0f, zeroDipCrossfadeBottomAlpha(targetAlpha = 0.3f, topLayerAlpha = 0.8f), 0.001f)
    }

    @Test
    fun retractTargetReturnsNullWhenTabAtTopOrAlreadyCollapsed() {
        assertEquals(
            null,
            ProfileHeaderCollapseMath.retractTargetForScrolledTab(
                currentCollapsePx = 0f,
                currentTailOffsetPx = 0f,
                dockCollapsePx = 300f,
                tailCollapsePx = 180f,
                tabScrollPx = 1f,
            ),
        )
        assertEquals(
            null,
            ProfileHeaderCollapseMath.retractTargetForScrolledTab(
                currentCollapsePx = 300f,
                currentTailOffsetPx = 120f,
                dockCollapsePx = 300f,
                tailCollapsePx = 180f,
                tabScrollPx = 120f,
            ),
        )
        assertEquals(
            null,
            ProfileHeaderCollapseMath.retractTargetForScrolledTab(
                currentCollapsePx = 299.5f,
                currentTailOffsetPx = 180f,
                dockCollapsePx = 300f,
                tailCollapsePx = 180f,
                tabScrollPx = 500f,
            ),
        )
    }

    @Test
    fun retractTargetCollapsesExpandedHeaderAndClampsTailToTabScroll() {
        val partial = ProfileHeaderCollapseMath.retractTargetForScrolledTab(
            currentCollapsePx = 0f,
            currentTailOffsetPx = 0f,
            dockCollapsePx = 300f,
            tailCollapsePx = 180f,
            tabScrollPx = 60f,
        )
        assertEquals(300f to 60f, partial)

        val deep = ProfileHeaderCollapseMath.retractTargetForScrolledTab(
            currentCollapsePx = 0f,
            currentTailOffsetPx = 0f,
            dockCollapsePx = 300f,
            tailCollapsePx = 180f,
            tabScrollPx = 600f,
        )
        assertEquals(300f to 180f, deep)

        val tailOnly = ProfileHeaderCollapseMath.retractTargetForScrolledTab(
            currentCollapsePx = 300f,
            currentTailOffsetPx = 20f,
            dockCollapsePx = 300f,
            tailCollapsePx = 180f,
            tabScrollPx = 150f,
        )
        assertEquals(300f to 150f, tailOnly)
    }

    @Test
    fun nextCarouselCoverIndexWrapsAndHandlesSmallCounts() {
        assertEquals(0, nextCarouselCoverIndex(0, 0))
        assertEquals(0, nextCarouselCoverIndex(0, 1))
        assertEquals(1, nextCarouselCoverIndex(0, 3))
        assertEquals(2, nextCarouselCoverIndex(1, 3))
        assertEquals(0, nextCarouselCoverIndex(2, 3))
        assertEquals(1, nextCarouselCoverIndex(-1, 3))
        assertEquals(0, nextCarouselCoverIndex(9, 3))
    }

    // C1: 状态栏/资料头几何变化往返时，已吸顶态需保持吸顶且满推尾，未吸顶态仅做上限裁剪。
    @Test
    fun reconcileOnBoundsChangeKeepsDockedHeaderStickyAcrossStatusBarRoundTrip() {
        val (collapsedAfterHide, tailAfterHide) = ProfileHeaderCollapseMath.reconcileOnBoundsChange(
            currentCollapsePx = 300f,
            currentTailOffsetPx = 220f,
            prevDockCollapsePx = 300f,
            prevTailCollapsePx = 220f,
            nextDockCollapsePx = 300f,
            nextTailCollapsePx = 110f,
            tabScrollPx = 600f,
        )
        assertEquals(300f, collapsedAfterHide, 0.001f)
        assertEquals(110f, tailAfterHide, 0.001f)

        val (collapsedAfterRestore, tailAfterRestore) = ProfileHeaderCollapseMath.reconcileOnBoundsChange(
            currentCollapsePx = collapsedAfterHide,
            currentTailOffsetPx = tailAfterHide,
            prevDockCollapsePx = 300f,
            prevTailCollapsePx = 110f,
            nextDockCollapsePx = 300f,
            nextTailCollapsePx = 220f,
            tabScrollPx = 600f,
        )
        assertEquals(300f, collapsedAfterRestore, 0.001f)
        assertEquals(220f, tailAfterRestore, 0.001f)

        val (collapsedAfterHeaderGrew, tailAfterHeaderGrew) = ProfileHeaderCollapseMath.reconcileOnBoundsChange(
            currentCollapsePx = 300f,
            currentTailOffsetPx = 220f,
            prevDockCollapsePx = 300f,
            prevTailCollapsePx = 220f,
            nextDockCollapsePx = 360f,
            nextTailCollapsePx = 220f,
            tabScrollPx = 600f,
        )
        assertEquals(360f, collapsedAfterHeaderGrew, 0.001f)
        assertEquals(220f, tailAfterHeaderGrew, 0.001f)

        val (partialCollapse, partialTail) = ProfileHeaderCollapseMath.reconcileOnBoundsChange(
            currentCollapsePx = 120f,
            currentTailOffsetPx = 0f,
            prevDockCollapsePx = 300f,
            prevTailCollapsePx = 220f,
            nextDockCollapsePx = 360f,
            nextTailCollapsePx = 220f,
            tabScrollPx = 0f,
        )
        assertEquals(120f, partialCollapse, 0.001f)
        assertEquals(0f, partialTail, 0.001f)
    }
}
