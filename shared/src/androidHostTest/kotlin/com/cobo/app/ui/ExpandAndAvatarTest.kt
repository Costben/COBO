package com.cobo.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import coil3.memory.MemoryCache
import com.cobo.app.data.AnimationSpeed
import com.cobo.app.ui.components.AvatarMemoryKeyCache
import com.cobo.app.ui.components.canonicalAvatarCacheKey
import com.cobo.app.ui.components.canonicalAvatarMediaId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpandAndAvatarTest {
    @Test
    fun tallCardReturnsBehindTheBarAsDetailFadesAndDuringRebound() {
        // C34: 长卡片的顶部已抵达顶栏，底部仍和底栏重叠。详情淡出前底栏留在后面。
        val bar = BottomBarBounds().apply { report(928f, 72f) }
        val card = Rect(12f, 150f, 388f, 978f)
        assertEquals(0f, computeBarAvoidanceScrollDelta(card.top, card.bottom, 150f, bar.top - 8f), 0.001f)
        assertFalse(bar.acceptsReturningCard(card, 1f))
        assertFalse(bar.acceptsReturningCard(card, ExpandReturnFadeStart + 0.01f))
        assertTrue(bar.acceptsReturningCard(card, ExpandReturnFadeStart))
        assertTrue(bar.acceptsReturningCard(card, 0.1f))
        assertTrue(bar.acceptsReturningCard(card, -0.018f))
    }

    @Test
    fun alignedCardsAndHiddenBarsDoNotChangeLayers() {
        // C34: 能避让的短微博仍按原方式缩回，隐藏的底栏和离屏卡片不参与交接。
        val bar = BottomBarBounds().apply { report(928f, 72f) }
        val card = Rect(12f, 700f, 388f, 1050f)
        val delta = computeBarAvoidanceScrollDelta(card.top, card.bottom, 150f, bar.top - 8f)
        assertFalse(bar.acceptsReturningCard(card.translate(0f, -delta), 0.1f))
        assertFalse(bar.acceptsReturningCard(Rect(0f, 150f, 400f, bar.top), 0f))
        assertFalse(bar.acceptsReturningCard(Rect(0f, 1000f, 400f, 1200f), 0f))
        bar.clear()
        assertFalse(bar.acceptsReturningCard(card, 0f))
    }

    @Test
    fun scrollingPastAThumbnailDropsTheImageWhenItsLiveBoundsDisappear() {
        // C33: 缩略图仍有一部分可见时要继续绘制，离屏或被回收后不能借用旧落点。
        val viewer = NavEntry(Route.Images(emptyList(), 0))
        val viewport = Rect(0f, 0f, 400f, 800f)
        var thumbnail: Rect? = Rect(24f, -140f, 300f, 12f)
        viewer.preferredBoundsProvider = { thumbnail }
        assertTrue(viewer.hasVisibleScrollOrigin(viewport))
        thumbnail = Rect(24f, -152f, 300f, 0f)
        assertFalse(viewer.hasVisibleScrollOrigin(viewport))
        thumbnail = null
        assertFalse(viewer.hasVisibleScrollOrigin(viewport))
    }

    @Test
    fun scrollReturnIgnoresAlignmentPreviewAndHorizontalPaging() {
        // C33: 退场中点按、翻图或程序对齐都不能让大图跳到顶栏下面。
        val entry = NavEntry(Route.Images(emptyList(), 0))
        val target = ScrollReturnTarget(entry)
        val up = Offset(0f, -36f)
        val user = NestedScrollSource.UserInput
        entry.exiting = true
        target.onPostScroll(up, Offset.Zero, user)
        assertNull(entry.scrollReturnTarget)
        entry.belowFreezeReleasedByTouch = true
        target.onPostScroll(Offset.Zero, up, user)
        target.onPostScroll(Offset(16f, 0f), Offset.Zero, user)
        target.onPostScroll(up, Offset.Zero, NestedScrollSource.SideEffect)
        assertNull(entry.scrollReturnTarget)
        entry.previewing = true
        target.onPostScroll(up, Offset.Zero, user)
        assertNull(entry.scrollReturnTarget)
        entry.previewing = false
        assertEquals(Offset.Zero, target.onPostScroll(up, Offset.Zero, user))
        assertSame(target, entry.scrollReturnTarget)
    }

    @Test
    fun onlyTheScrollingListDrawsTheReturningCard() {
        // C33: 嵌套列表或搜索面板只接手一次，离开后不留下悬浮层。
        val entry = NavEntry(Route.Detail("1", "1")).apply {
            exiting = true
            belowFreezeReleasedByTouch = true
        }
        val inner = ScrollReturnTarget(entry)
        val outer = ScrollReturnTarget(entry)
        val up = Offset(0f, -120f)
        inner.onPostScroll(up, Offset.Zero, NestedScrollSource.UserInput)
        outer.onPostScroll(up, Offset.Zero, NestedScrollSource.UserInput)
        assertSame(inner, entry.scrollReturnTarget)
        outer.detach()
        assertSame(inner, entry.scrollReturnTarget)
        inner.detach()
        assertNull(entry.scrollReturnTarget)
    }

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
        // C1: 无底栏页面（如个人主页）卡片正文滑过顶栏但图片完整可见时，不滚回正文。
        assertEquals(
            0f,
            computeBarAvoidanceScrollDelta(
                cardTop = -320f,
                cardBottom = 860f,
                topLine = 496f,
                bottomLine = 0f,
                preferredTop = 520f,
                preferredBottom = 820f,
            ),
            0.001f,
        )
        // C1: 无底栏页面图片自身顶部被顶栏压住时，仅滚出图片自身而非整条微博。
        assertEquals(
            -46f,
            computeBarAvoidanceScrollDelta(
                cardTop = -320f,
                cardBottom = 860f,
                topLine = 496f,
                bottomLine = 0f,
                preferredTop = 450f,
                preferredBottom = 780f,
            ),
            0.001f,
        )
        // C1: 有底栏的普通高度卡片正文滚出顶栏、图片已在安全区内时不滚列表；图片被底栏压住时仅抬高图片。
        assertEquals(
            0f,
            computeBarAvoidanceScrollDelta(
                cardTop = 40f,
                cardBottom = 720f,
                topLine = 150f,
                bottomLine = 920f,
                preferredTop = 360f,
                preferredBottom = 680f,
            ),
            0.001f,
        )
        assertEquals(
            80f,
            computeBarAvoidanceScrollDelta(
                cardTop = 40f,
                cardBottom = 1040f,
                topLine = 150f,
                bottomLine = 920f,
                preferredTop = 640f,
                preferredBottom = 1000f,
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

    @Test
    fun setBelowFrozenSupportsDragDismissWithoutOverridingPopOrTouchRelease() {
        val nav = NavState(initialRoute = Route.Main, initialTab = 0)
        val viewer = NavEntry(Route.Images(emptyList(), 0))
        nav.stack.add(viewer)

        nav.setBelowFrozen(viewer, true)
        assertTrue(viewer.belowFrozen)

        nav.setBelowFrozen(viewer, false)
        assertFalse(viewer.belowFrozen)

        // 用户已触碰下层解除冻结后不得再次重新冻结。
        viewer.belowFreezeReleasedByTouch = true
        nav.setBelowFrozen(viewer, true)
        assertFalse(viewer.belowFrozen)

        // 预测返回或退场由 NavState 接管，setBelowFrozen 不得干扰。
        viewer.belowFreezeReleasedByTouch = false
        viewer.previewing = true
        viewer.belowFrozen = true
        nav.setBelowFrozen(viewer, false)
        assertTrue(viewer.belowFrozen)

        viewer.previewing = false
        viewer.exiting = true
        nav.setBelowFrozen(viewer, false)
        assertTrue(viewer.belowFrozen)
    }
}
