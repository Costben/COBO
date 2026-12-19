package com.cobo.app.ui

import android.os.Build
import android.view.RoundedCorner
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cobo.app.App
import com.cobo.app.platform.ScreenCornerRadiiDp
import io.github.suqi8.coui.kmp.utils.PredictiveBackDragTracker
import io.github.suqi8.coui.kmp.utils.PredictiveBackMotionDefaults
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal actual val platformUsesCustomEdgeSwipeBack: Boolean = false

internal actual fun Modifier.platformRootSemantics(): Modifier =
    this.semantics { testTagsAsResourceId = true }

@Composable
internal actual fun rememberScreenCornerRadii(): ScreenCornerRadiiDp {
    val context = LocalContext.current
    val density = LocalDensity.current
    return remember(context, density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val display = context.display
                fun cornerDp(position: Int): Float {
                    val px = display?.getRoundedCorner(position)?.radius ?: 0
                    return with(density) { px.toDp().value }.coerceAtLeast(0f)
                }
                ScreenCornerRadiiDp(
                    topLeft = cornerDp(RoundedCorner.POSITION_TOP_LEFT),
                    topRight = cornerDp(RoundedCorner.POSITION_TOP_RIGHT),
                    bottomLeft = cornerDp(RoundedCorner.POSITION_BOTTOM_LEFT),
                    bottomRight = cornerDp(RoundedCorner.POSITION_BOTTOM_RIGHT),
                )
            }.getOrDefault(ScreenCornerRadiiDp())
        } else {
            ScreenCornerRadiiDp()
        }
    }
}

@Composable
actual fun CoboPredictiveBackHandler(nav: NavState) {
    val hasPage = nav.stack.size > 1
    if (!App.settings.predictiveBack) {
        BackHandler(enabled = hasPage) {
            if (nav.stack.lastOrNull()?.exiting != true) nav.pop()
        }
        return
    }
    val maxFlingSpeedPx = with(LocalDensity.current) { PredictiveBackMotionDefaults.MaxFlingSpeed.toPx() }
    PredictiveBackHandler(enabled = hasPage) { events ->
        val entry = nav.stack.lastOrNull()
        if (entry == null || nav.stack.size <= 1) {
            events.collect { }
            return@PredictiveBackHandler
        }
        if (entry.exiting) {
            events.collect { }
            return@PredictiveBackHandler
        }

        val cardCollapse = entry.expand
        val trackFinger = when {
            entry.growsFromImage -> App.settings.predictiveBackImageFling
            cardCollapse -> App.settings.predictiveBackCardFling
            else -> false
        }
        val dragTracker = if (trackFinger) PredictiveBackDragTracker() else null
        var lastProgress = 1f
        var moved = false
        val token = ++entry.previewGeneration
        entry.previewing = true
        nav.preparePredictivePop(entry)
        entry.followFlingActive = trackFinger
        try {
            events.collect { event ->
                val raw = event.progress
                val value = if (cardCollapse) {
                    (1f - raw / (1f - LandedProgress)).coerceIn(0f, 1f)
                } else {
                    (1f - raw).coerceIn(0f, 1f)
                }
                // 看图页预测返回结束时系统常补发 progress = 1 的终止事件，忽略 <= 0.02f 的终值，
                // 避免进度被直接打到 0 而跳过缩回原缩略图的收尾动画。
                if (!entry.growsFromImage || value > 0.02f) {
                    if (value < 0.98f) moved = true
                    lastProgress = value
                    entry.progress.snapTo(value)
                    if (entry.expand) entry.fade.snapTo(value)
                    if (dragTracker != null) {
                        entry.offset.snapTo(dragTracker.record(event.touchX, event.touchY, event.frameTimeMillis))
                    }
                }
            }
            val commitVelocity = dragTracker?.velocityPxPerSec(maxFlingSpeedPx) ?: Offset.Zero
            if (!cardCollapse && lastProgress <= 0.02f && moved && entry.offset.value == Offset.Zero && commitVelocity == Offset.Zero) {
                nav.completePredictivePop(entry)
            } else {
                nav.pop(initialVelocity = commitVelocity)
            }
        } catch (cancelled: CancellationException) {
            val landed = if (cardCollapse) lastProgress <= 0.05f else lastProgress <= LandedProgress
            if (landed && moved) {
                val cancelVelocity = dragTracker?.velocityPxPerSec(maxFlingSpeedPx) ?: Offset.Zero
                if (!cardCollapse && entry.offset.value == Offset.Zero && cancelVelocity == Offset.Zero) {
                    nav.completePredictivePop(entry)
                } else {
                    nav.pop(initialVelocity = cancelVelocity)
                }
                return@PredictiveBackHandler
            }
            withContext(NonCancellable) {
                coroutineScope {
                    launch {
                        entry.progress.animateTo(1f, ExpandCancelSpringSpec)
                    }
                    if (entry.expand) {
                        launch {
                            entry.fade.animateTo(1f, tween(200, easing = LinearEasing))
                        }
                    }
                    if (entry.offset.value != Offset.Zero) {
                        launch {
                            entry.returnFlingOffset()
                        }
                    }
                }
                if (entry.previewGeneration == token && !entry.exiting) {
                    nav.cancelPredictivePop(entry)
                }
            }
            throw cancelled
        }
    }
}
