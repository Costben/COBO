package com.cobo.app.ui

import com.cobo.app.data.PredictiveBackBackdropStyle
import io.github.suqi8.coui.kmp.utils.CardExpandTransitionDefaults
import io.github.suqi8.coui.kmp.utils.PredictiveBackMotionDefaults
import io.github.suqi8.coui.kmp.utils.calculateCardExpandBackdropBlurRadiusPx
import io.github.suqi8.coui.kmp.utils.calculateCardExpandBackdropScale
import io.github.suqi8.coui.kmp.utils.calculateCardExpandBackdropScrimAlpha
import io.github.suqi8.coui.kmp.utils.calculatePredictiveBackScrimAlpha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PredictiveBackBlurTest {

    @Test
    fun inactiveWidePaneImageAndNoneRemainUnmodified() {
        val cases = listOf(
            // 非紧邻底层路由不叠加
            resolveRouteBackdropDecision(
                style = PredictiveBackBackdropStyle.Coui,
                belowTop = false,
                inPane = false,
                topAnimating = true,
                topPreviewing = true,
                topExiting = false,
                topExpand = true,
                topGrowsFromImage = false,
                topProgress = 0.7f,
            ),
            // 宽屏分栏并排不叠加
            resolveRouteBackdropDecision(
                style = PredictiveBackBackdropStyle.Blur,
                belowTop = true,
                inPane = true,
                topAnimating = true,
                topPreviewing = true,
                topExiting = false,
                topExpand = false,
                topGrowsFromImage = false,
                topProgress = 0.5f,
            ),
            // 大图查看页自绘黑底不叠加
            resolveRouteBackdropDecision(
                style = PredictiveBackBackdropStyle.Coui,
                belowTop = true,
                inPane = false,
                topAnimating = true,
                topPreviewing = true,
                topExiting = false,
                topExpand = false,
                topGrowsFromImage = true,
                topProgress = 0.6f,
            ),
            // None 模式全关
            resolveRouteBackdropDecision(
                style = PredictiveBackBackdropStyle.None,
                belowTop = true,
                inPane = false,
                topAnimating = true,
                topPreviewing = true,
                topExiting = true,
                topExpand = true,
                topGrowsFromImage = false,
                topProgress = 0.6f,
            ),
            // 静止态且 progress == 1f
            resolveRouteBackdropDecision(
                style = PredictiveBackBackdropStyle.Coui,
                belowTop = true,
                inPane = false,
                topAnimating = false,
                topPreviewing = false,
                topExiting = false,
                topExpand = true,
                topGrowsFromImage = false,
                topProgress = 1f,
            ),
            resolveRouteBackdropDecision(
                style = PredictiveBackBackdropStyle.Dim,
                belowTop = true,
                inPane = false,
                topAnimating = false,
                topPreviewing = false,
                topExiting = false,
                topExpand = false,
                topGrowsFromImage = false,
                topProgress = 1f,
            ),
        )

        cases.forEach { decision ->
            assertEquals(RouteBackdropMode.None, decision.mode)
            assertEquals(0f, decision.progress, 0.001f)
        }
    }

    @Test
    fun couiAndDimUseBlackScrimOnPageSlideAndFadeCleanly() {
        for (style in listOf(PredictiveBackBackdropStyle.Coui, PredictiveBackBackdropStyle.Dim)) {
            val slideStart = resolveRouteBackdropDecision(
                style = style,
                belowTop = true,
                inPane = false,
                topAnimating = false,
                topPreviewing = true,
                topExiting = false,
                topExpand = false,
                topGrowsFromImage = false,
                topProgress = 1f,
            )
            val slideMid = resolveRouteBackdropDecision(
                style = style,
                belowTop = true,
                inPane = false,
                topAnimating = false,
                topPreviewing = true,
                topExiting = false,
                topExpand = false,
                topGrowsFromImage = false,
                topProgress = 0.5f,
            )
            val slideEnd = resolveRouteBackdropDecision(
                style = style,
                belowTop = true,
                inPane = false,
                topAnimating = true,
                topPreviewing = false,
                topExiting = true,
                topExpand = false,
                topGrowsFromImage = false,
                topProgress = 0f,
            )
            val slideEnter = resolveRouteBackdropDecision(
                style = style,
                belowTop = true,
                inPane = false,
                topAnimating = true,
                topPreviewing = false,
                topExiting = false,
                topExpand = false,
                topGrowsFromImage = false,
                topProgress = 0.25f,
            )

            assertEquals(RouteBackdropMode.PageDimScrim, slideStart.mode)
            assertEquals(0f, slideStart.progress, 0.001f)
            assertEquals(PredictiveBackMotionDefaults.BACK_SCRIM_MAX_ALPHA, calculatePredictiveBackScrimAlpha(slideStart.progress), 0.001f)

            assertEquals(RouteBackdropMode.PageDimScrim, slideMid.mode)
            assertEquals(0.5f, slideMid.progress, 0.001f)
            assertEquals(0.25f, calculatePredictiveBackScrimAlpha(slideMid.progress), 0.001f)

            assertEquals(RouteBackdropMode.PageDimScrim, slideEnd.mode)
            assertEquals(1f, slideEnd.progress, 0.001f)
            assertEquals(0f, calculatePredictiveBackScrimAlpha(slideEnd.progress), 0.001f)

            assertEquals(RouteBackdropMode.PageDimScrim, slideEnter.mode)
            assertEquals(0.75f, slideEnter.progress, 0.001f)
            assertEquals(0.125f, calculatePredictiveBackScrimAlpha(slideEnter.progress), 0.001f)
        }
    }

    @Test
    fun blurStyleUsesCardExpandBackdropOnPageSlideWithoutShrinkingScale() {
        val pushStart = resolveRouteBackdropDecision(
            style = PredictiveBackBackdropStyle.Blur,
            belowTop = true,
            inPane = false,
            topAnimating = true,
            topPreviewing = false,
            topExiting = false,
            topExpand = false,
            topGrowsFromImage = false,
            topProgress = 0f,
        )
        val swipeMid = resolveRouteBackdropDecision(
            style = PredictiveBackBackdropStyle.Blur,
            belowTop = true,
            inPane = false,
            topAnimating = false,
            topPreviewing = true,
            topExiting = false,
            topExpand = false,
            topGrowsFromImage = false,
            topProgress = 0.5f,
        )
        val swipeStart = resolveRouteBackdropDecision(
            style = PredictiveBackBackdropStyle.Blur,
            belowTop = true,
            inPane = false,
            topAnimating = false,
            topPreviewing = true,
            topExiting = false,
            topExpand = false,
            topGrowsFromImage = false,
            topProgress = 1f,
        )

        assertEquals(RouteBackdropMode.PageBlurBackdrop, pushStart.mode)
        assertEquals(0f, pushStart.progress, 0.001f)
        assertEquals(0f, calculateCardExpandBackdropBlurRadiusPx(pushStart.progress, maxBlurRadiusPx = 90f), 0.001f)

        assertEquals(RouteBackdropMode.PageBlurBackdrop, swipeMid.mode)
        assertEquals(0.5f, swipeMid.progress, 0.001f)
        assertEquals(45f, calculateCardExpandBackdropBlurRadiusPx(swipeMid.progress, maxBlurRadiusPx = 90f), 0.001f)

        assertEquals(RouteBackdropMode.PageBlurBackdrop, swipeStart.mode)
        assertEquals(1f, swipeStart.progress, 0.001f)
        assertEquals(90f, calculateCardExpandBackdropBlurRadiusPx(swipeStart.progress, maxBlurRadiusPx = 90f), 0.001f)
        assertEquals(1f, calculateCardExpandBackdropScale(swipeStart.progress, minScale = 1f), 0.001f)
    }

    @Test
    fun cardExpandMapsOpenAndPreviewExitToCouiCardExpandBackdrop() {
        for (style in listOf(
            PredictiveBackBackdropStyle.Coui,
            PredictiveBackBackdropStyle.Blur,
            PredictiveBackBackdropStyle.Dim,
        )) {
            val openMid = resolveRouteBackdropDecision(
                style = style,
                belowTop = true,
                inPane = false,
                topAnimating = true,
                topPreviewing = false,
                topExiting = false,
                topExpand = true,
                topGrowsFromImage = false,
                topProgress = 0.6f,
            )
            val previewStart = resolveRouteBackdropDecision(
                style = style,
                belowTop = true,
                inPane = false,
                topAnimating = false,
                topPreviewing = true,
                topExiting = false,
                topExpand = true,
                topGrowsFromImage = false,
                topProgress = 1f,
            )
            val previewMid = resolveRouteBackdropDecision(
                style = style,
                belowTop = true,
                inPane = false,
                topAnimating = false,
                topPreviewing = true,
                topExiting = false,
                topExpand = true,
                topGrowsFromImage = false,
                topProgress = (1f + LandedProgress) / 2f,
            )
            val landed = resolveRouteBackdropDecision(
                style = style,
                belowTop = true,
                inPane = false,
                topAnimating = true,
                topPreviewing = false,
                topExiting = true,
                topExpand = true,
                topGrowsFromImage = false,
                topProgress = LandedProgress,
            )

            assertEquals(RouteBackdropMode.CardExpandBackdrop, openMid.mode)
            assertEquals(0.6f, openMid.progress, 0.001f)

            assertEquals(RouteBackdropMode.CardExpandBackdrop, previewStart.mode)
            assertEquals(1f, previewStart.progress, 0.001f)
            assertEquals(
                CardExpandTransitionDefaults.BACKDROP_MIN_SCALE,
                calculateCardExpandBackdropScale(previewStart.progress),
                0.001f,
            )
            assertEquals(
                CardExpandTransitionDefaults.BACKDROP_BLUR_SCRIM_MAX_ALPHA,
                calculateCardExpandBackdropScrimAlpha(previewStart.progress),
                0.001f,
            )

            assertEquals(RouteBackdropMode.CardExpandBackdrop, previewMid.mode)
            assertEquals(0.5f, previewMid.progress, 0.001f)
            assertTrue(calculateCardExpandBackdropBlurRadiusPx(previewStart.progress, 90f) >
                calculateCardExpandBackdropBlurRadiusPx(previewMid.progress, 90f))

            assertEquals(RouteBackdropMode.CardExpandBackdrop, landed.mode)
            assertEquals(0f, landed.progress, 0.001f)
            assertEquals(0f, calculateCardExpandBackdropBlurRadiusPx(landed.progress, 90f), 0.001f)
            assertEquals(1f, calculateCardExpandBackdropScale(landed.progress), 0.001f)
        }
    }

    @Test
    fun offscreenBackdropDrawsLiveContentWhenUnfrozenDuringReturnTail() {
        assertEquals(
            OffscreenBackdropDrawMode.LiveContentOnly,
            resolveOffscreenBackdropDrawMode(captured = false, freezeKey = false, progress = 0f),
        )
        assertEquals(
            OffscreenBackdropDrawMode.LiveContentOnly,
            resolveOffscreenBackdropDrawMode(captured = false, freezeKey = true, progress = 0f),
        )
        assertEquals(
            OffscreenBackdropDrawMode.LiveContentOnly,
            resolveOffscreenBackdropDrawMode(captured = false, freezeKey = false, progress = 0.5f),
        )
        assertEquals(
            OffscreenBackdropDrawMode.LiveContentOnly,
            resolveOffscreenBackdropDrawMode(captured = false, freezeKey = true, progress = 0.5f),
        )

        assertEquals(
            OffscreenBackdropDrawMode.LiveContentOnly,
            resolveOffscreenBackdropDrawMode(captured = true, freezeKey = false, progress = 0f),
        )
        assertEquals(
            OffscreenBackdropDrawMode.LiveContentOnly,
            resolveOffscreenBackdropDrawMode(captured = true, freezeKey = false, progress = OffscreenBackdropMinProgress),
        )
        assertEquals(
            OffscreenBackdropDrawMode.LiveContentWithBlur,
            resolveOffscreenBackdropDrawMode(captured = true, freezeKey = false, progress = 0.04f),
        )
        assertEquals(
            OffscreenBackdropDrawMode.BlurOnly,
            resolveOffscreenBackdropDrawMode(captured = true, freezeKey = false, progress = OffscreenBackdropOnsetPivot),
        )
        assertEquals(
            OffscreenBackdropDrawMode.BlurOnly,
            resolveOffscreenBackdropDrawMode(captured = true, freezeKey = false, progress = 0.5f),
        )

        assertEquals(
            OffscreenBackdropDrawMode.CachedSourceOnly,
            resolveOffscreenBackdropDrawMode(captured = true, freezeKey = true, progress = 0f),
        )
        assertEquals(
            OffscreenBackdropDrawMode.CachedSourceOnly,
            resolveOffscreenBackdropDrawMode(captured = true, freezeKey = true, progress = OffscreenBackdropMinProgress),
        )
        assertEquals(
            OffscreenBackdropDrawMode.CachedSourceWithBlur,
            resolveOffscreenBackdropDrawMode(captured = true, freezeKey = true, progress = 0.04f),
        )
        assertEquals(
            OffscreenBackdropDrawMode.BlurOnly,
            resolveOffscreenBackdropDrawMode(captured = true, freezeKey = true, progress = OffscreenBackdropOnsetPivot),
        )
        assertEquals(
            OffscreenBackdropDrawMode.BlurOnly,
            resolveOffscreenBackdropDrawMode(captured = true, freezeKey = true, progress = 0.5f),
        )
    }
}
