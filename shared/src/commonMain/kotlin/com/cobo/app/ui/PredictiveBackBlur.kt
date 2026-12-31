package com.cobo.app.ui

import com.cobo.app.data.PredictiveBackBackdropStyle

internal const val OffscreenBackdropMinProgress = 0.005f
internal const val OffscreenBackdropOnsetPivot = 0.08f

internal enum class OffscreenBackdropDrawMode {
    LiveContentOnly,
    CachedSourceOnly,
    LiveContentWithBlur,
    CachedSourceWithBlur,
    BlurOnly,
}

internal fun resolveOffscreenBackdropDrawMode(
    captured: Boolean,
    freezeKey: Boolean,
    progress: Float,
): OffscreenBackdropDrawMode = when {
    !captured -> OffscreenBackdropDrawMode.LiveContentOnly
    progress <= OffscreenBackdropMinProgress ->
        if (freezeKey) OffscreenBackdropDrawMode.CachedSourceOnly else OffscreenBackdropDrawMode.LiveContentOnly
    progress < OffscreenBackdropOnsetPivot ->
        if (freezeKey) OffscreenBackdropDrawMode.CachedSourceWithBlur else OffscreenBackdropDrawMode.LiveContentWithBlur
    else -> OffscreenBackdropDrawMode.BlurOnly
}

internal enum class RouteBackdropMode {
    None,
    CardExpandBackdrop,
    PageBlurBackdrop,
    PageDimScrim,
}

internal data class RouteBackdropDecision(
    val mode: RouteBackdropMode,
    val progress: Float,
)

/**
 * 解析预测性返回与页面/卡片转场期间，紧邻上层路由下方页面（`belowTop`）应叠加的底层过渡模式与进度：
 *
 * - `CardExpandBackdrop` / `PageBlurBackdrop`：传给 COUI `Modifier.cardExpandBackdrop` 的进度
 *   （`0f` 表示底层静止在原位，`1f` 表示目标页完全铺开）。
 * - `PageDimScrim`：传给 COUI `Modifier.predictiveBackBackgroundScrim` 的 `backProgress`
 *   （`0f` 表示遮罩最暗 `0.5f`，`1f` 表示完全透明全亮）。
 * - 大图查看页（[topGrowsFromImage]）自绘全屏黑幕、宽屏分栏（[inPane]）并排显示、`None` 模式
 *   以及非紧邻下层页面均不叠加底层过渡。
 */
internal fun resolveRouteBackdropDecision(
    style: PredictiveBackBackdropStyle,
    belowTop: Boolean,
    inPane: Boolean,
    topAnimating: Boolean,
    topPreviewing: Boolean,
    topExiting: Boolean,
    topExpand: Boolean,
    topGrowsFromImage: Boolean,
    topProgress: Float,
): RouteBackdropDecision {
    if (!belowTop || inPane || topGrowsFromImage || style == PredictiveBackBackdropStyle.None) {
        return RouteBackdropDecision(RouteBackdropMode.None, 0f)
    }

    if (topExpand) {
        val active = topAnimating || topPreviewing || topExiting || topProgress < 1f
        if (!active) return RouteBackdropDecision(RouteBackdropMode.None, 0f)
        val p = if (topPreviewing || topExiting) {
            ((topProgress - LandedProgress) / (1f - LandedProgress)).coerceIn(0f, 1f)
        } else {
            topProgress.coerceIn(0f, 1f)
        }
        return RouteBackdropDecision(RouteBackdropMode.CardExpandBackdrop, p)
    }

    val slideActive = topPreviewing || topExiting || topProgress < 1f
    if (!slideActive) return RouteBackdropDecision(RouteBackdropMode.None, 0f)
    val clamped = topProgress.coerceIn(0f, 1f)
    return if (style == PredictiveBackBackdropStyle.Blur) {
        RouteBackdropDecision(RouteBackdropMode.PageBlurBackdrop, clamped)
    } else {
        RouteBackdropDecision(RouteBackdropMode.PageDimScrim, (1f - clamped).coerceIn(0f, 1f))
    }
}
