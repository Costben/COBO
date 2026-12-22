package com.cobo.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.DefaultLandscapeFeedColumns
import com.cobo.app.data.MaxLandscapeFeedColumns
import com.cobo.app.data.MaxPinchZoomSensitivity
import com.cobo.app.data.MinLandscapeFeedColumns
import com.cobo.app.data.MinPinchZoomSensitivity
import com.cobo.app.data.PinchReflowStyle
import com.cobo.app.data.PinchStepMode
import com.cobo.app.ui.pageContainerColor
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 当前列表作用域内激活的双指缩放动效风格、实时列数、连续状态与提交瞬切标志。 */
internal val LocalPinchReflowStyle = compositionLocalOf { PinchReflowStyle.ColorOsGallery }
internal val LocalPinchReflowColumns = compositionLocalOf { DefaultLandscapeFeedColumns }
internal val LocalPinchContinuousState = compositionLocalOf<PinchContinuousState?> { null }
internal val LocalPinchCommitSnap = compositionLocalOf { false }

private data class PinchOuterMotionSpec(
    val scaleCoef: Float,
    val maxScaleDelta: Float,
    val boundaryScaleLimit: Float,
    val dragCoef: Float,
    val settleSpec: AnimationSpec<Float>,
)

private val ClassicBouncePlacementSpec = spring<IntOffset>(
    dampingRatio = 0.54f,
    stiffness = 620f,
)
private val GentleElasticPlacementSpec = spring<IntOffset>(
    dampingRatio = 0.68f,
    stiffness = 380f,
)
private val MicroSyncPlacementSpec = tween<IntOffset>(
    durationMillis = 250,
    easing = CubicBezierEasing(0.20f, 0.90f, 0.30f, 1.0f),
)
private val LinearNoBouncePlacementSpec = spring<IntOffset>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
)
private val AldefyPlacementSpec = tween<IntOffset>(
    durationMillis = 200,
    easing = FastOutSlowInEasing,
)
private val ContinuousMenuFallbackSpec = spring<IntOffset>(
    dampingRatio = 0.86f,
    stiffness = 420f,
)
private val UiKitDecelEasing = CubicBezierEasing(0.17f, 0.17f, 0.10f, 1.0f)
private val ColorOsGalleryEasing = CubicBezierEasing(0.17f, 0.17f, 0.10f, 1.0f)
private val ColorOsGalleryAlphaEasing = CubicBezierEasing(0.33f, 0f, 0.67f, 1f)
private val ColorOsGalleryFallbackSpec = tween<IntOffset>(
    durationMillis = 400,
    easing = ColorOsGalleryEasing,
)

private fun outerMotionSpecFor(style: PinchReflowStyle): PinchOuterMotionSpec? = when (style) {
    PinchReflowStyle.ClassicBounce -> PinchOuterMotionSpec(
        scaleCoef = 0.34f,
        maxScaleDelta = 0.10f,
        boundaryScaleLimit = 0.08f,
        dragCoef = 0f,
        settleSpec = spring(dampingRatio = 0.56f, stiffness = Spring.StiffnessMediumLow),
    )

    PinchReflowStyle.GentleElastic -> PinchOuterMotionSpec(
        scaleCoef = 0.18f,
        maxScaleDelta = 0.05f,
        boundaryScaleLimit = 0.045f,
        dragCoef = 0.12f,
        settleSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow),
    )

    PinchReflowStyle.MicroSync -> PinchOuterMotionSpec(
        scaleCoef = 0.20f,
        maxScaleDelta = 0.06f,
        boundaryScaleLimit = 0.045f,
        dragCoef = 0.14f,
        settleSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
    )

    PinchReflowStyle.AldefyBreath -> PinchOuterMotionSpec(
        scaleCoef = 0.28f,
        maxScaleDelta = 0.10f,
        boundaryScaleLimit = 0.10f,
        dragCoef = 0f,
        settleSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
    )

    PinchReflowStyle.FocalContinuous,
    PinchReflowStyle.Dokar3Continuous,
    PinchReflowStyle.UiKitTransition,
    -> PinchOuterMotionSpec(
        scaleCoef = 0.26f,
        maxScaleDelta = 0.10f,
        boundaryScaleLimit = 0.10f,
        dragCoef = 0f,
        settleSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
    )

    PinchReflowStyle.LinearNoBounce,
    PinchReflowStyle.ColorOsGallery,
    -> null
}

internal data class TrackedCardSnapshot(
    val key: Any,
    val index: Int,
    val rect: Rect,
)

private data class PendingFocalScrollAnchor(
    val key: Any?,
    val index: Int,
    val hitFracY: Float,
    val desiredOffsetY: Float,
)

/** 管理连续捏合（焦点中心 / 逐卡跟手 / 平滑插值）每张卡片的起止位置插值。 */
@Stable
internal class PinchContinuousState {
    val boundsMap = mutableMapOf<Any, TrackedCardSnapshot>()
    var containerWidthPx: Float = 0f

    var active by mutableStateOf(false)
    var style by mutableStateOf(PinchReflowStyle.FocalContinuous)
    var fromCols by mutableIntStateOf(DefaultLandscapeFeedColumns)
    var toCols by mutableIntStateOf(DefaultLandscapeFeedColumns)
    var progress by mutableFloatStateOf(0f)

    var focalKey by mutableStateOf<Any?>(null)
    var focalOrigin by mutableStateOf(Offset.Zero)
    var hitFracX by mutableFloatStateOf(0.5f)
    var hitFracY by mutableFloatStateOf(0.5f)

    var targetRects by mutableStateOf<Map<Any, Rect>>(emptyMap())

    fun clearTransition() {
        active = false
        progress = 0f
        targetRects = emptyMap()
        focalKey = null
    }

    fun prepareTransition(
        activeStyle: PinchReflowStyle,
        currCols: Int,
        nextCols: Int,
        containerMid: Offset,
        scrollableState: ScrollableState?,
        defaultMarginPx: Float,
        gapPx: Float,
    ) {
        style = activeStyle
        fromCols = currCols
        toCols = nextCols
        focalOrigin = containerMid

        val (beforePad, boxes) = extractVisibleBoxes(scrollableState)
        val contentBoxes = boxes.filterNot { isAuxiliaryKey(it.key) }
        if (contentBoxes.isEmpty()) {
            targetRects = emptyMap()
            return
        }
        boundsMap.clear()
        val ordered = contentBoxes.map { box ->
            val rect = Rect(
                left = box.offsetX.toFloat(),
                top = (beforePad + box.offsetY).toFloat(),
                right = (box.offsetX + box.width).toFloat(),
                bottom = (beforePad + box.offsetY + box.height).toFloat(),
            )
            TrackedCardSnapshot(
                key = box.key ?: box.index,
                index = box.index,
                rect = rect,
            ).also { boundsMap[it.key] = it }
        }.sortedWith(
            compareBy<TrackedCardSnapshot> { it.index }
                .thenBy { (it.rect.top / 20f).roundToInt() }
                .thenBy { it.rect.left },
        )

        val focalSnap = ordered.firstOrNull { it.rect.contains(containerMid) }
            ?: ordered.minByOrNull { snap ->
                val c = snap.rect.center
                hypot(c.x - containerMid.x, c.y - containerMid.y)
            }
            ?: ordered.first()

        focalKey = focalSnap.key
        hitFracX = ((containerMid.x - focalSnap.rect.left) / focalSnap.rect.width.coerceAtLeast(1f)).coerceIn(0.05f, 0.95f)
        hitFracY = ((containerMid.y - focalSnap.rect.top) / focalSnap.rect.height.coerceAtLeast(1f)).coerceIn(0.05f, 0.95f)

        val fallbackLeft = defaultMarginPx
        val fallbackWidth = (containerWidthPx - defaultMarginPx * 2f).coerceAtLeast(120f)
        val measuredLeft = ordered.minOf { it.rect.left }
        val measuredRight = ordered.maxOf { it.rect.right }
        val measuredSpan = measuredRight - measuredLeft
        val useMeasuredSpan = currCols > 1 && ordered.size >= 2 && measuredSpan > fallbackWidth * 0.65f
        val contentLeft = if (useMeasuredSpan) measuredLeft else fallbackLeft
        val contentWidth = if (useMeasuredSpan) measuredSpan else fallbackWidth

        val targetCardW = ((contentWidth - gapPx * (nextCols - 1)) / nextCols).coerceAtLeast(48f)
        val isUniformGrid = scrollableState is LazyGridState
        val rawTargets = LinkedHashMap<Any, Rect>(ordered.size)

        if (isUniformGrid) {
            val spacerOffset = if (boxes.any { isAuxiliaryKey(it.key) && it.index < ordered.first().index }) 1 else 0
            val firstColOffset = ((ordered.first().index - spacerOffset).coerceAtLeast(0)) % nextCols
            var cursorY = ordered.first().rect.top
            val rowItems = mutableListOf<TrackedCardSnapshot>()
            var slot = firstColOffset

            fun flushRow() {
                if (rowItems.isEmpty()) return
                var rowMaxH = 0f
                val rowHeights = FloatArray(rowItems.size) { i ->
                    val h = estimateTargetCardHeight(rowItems[i].rect, targetCardW)
                    if (h > rowMaxH) rowMaxH = h
                    h
                }
                val startCol = if (cursorY == ordered.first().rect.top) firstColOffset else 0
                rowItems.forEachIndexed { idx, snap ->
                    val col = (startCol + idx).coerceIn(0, nextCols - 1)
                    val x = contentLeft + col * (targetCardW + gapPx)
                    rawTargets[snap.key] = Rect(x, cursorY, x + targetCardW, cursorY + rowHeights[idx])
                }
                cursorY += rowMaxH + gapPx
                rowItems.clear()
            }

            ordered.forEach { snap ->
                rowItems.add(snap)
                slot++
                if (slot >= nextCols) {
                    flushRow()
                    slot = 0
                }
            }
            flushRow()
        } else {
            val colTops = FloatArray(nextCols) { ordered.first().rect.top }
            ordered.forEach { snap ->
                var bestCol = 0
                for (c in 1 until nextCols) {
                    if (colTops[c] < colTops[bestCol]) bestCol = c
                }
                val x = contentLeft + bestCol * (targetCardW + gapPx)
                val y = colTops[bestCol]
                val estH = estimateTargetCardHeight(snap.rect, targetCardW)
                rawTargets[snap.key] = Rect(x, y, x + targetCardW, y + estH)
                colTops[bestCol] = y + estH + gapPx
            }
        }

        val rawFocalTarget = rawTargets[focalSnap.key]
        val shiftY = if (rawFocalTarget != null) {
            val beforeY = focalSnap.rect.top + hitFracY * focalSnap.rect.height
            val afterY = rawFocalTarget.top + hitFracY * rawFocalTarget.height
            beforeY - afterY
        } else {
            0f
        }

        targetRects = rawTargets.mapValues { (_, rect) ->
            Rect(rect.left, rect.top + shiftY, rect.right, rect.bottom + shiftY)
        }
        active = true
    }

    private fun estimateTargetCardHeight(currRect: Rect, targetW: Float): Float {
        val currW = currRect.width.coerceAtLeast(1f)
        return (currRect.height * (targetW / currW)).coerceAtLeast(targetW * 0.52f)
    }
}

private fun isAuxiliaryKey(key: Any?): Boolean {
    val s = key?.toString() ?: return false
    return s == "empty_state" || s == "filtered_empty" || s == "footer" ||
        s.startsWith("gap:") || s.startsWith("read_marker:")
}

private data class VisibleBoxInfo(
    val key: Any?,
    val index: Int,
    val offsetX: Int,
    val offsetY: Int,
    val width: Int,
    val height: Int,
)

private fun extractVisibleBoxes(scrollableState: ScrollableState?): Pair<Int, List<VisibleBoxInfo>> = when (scrollableState) {
    is LazyGridState -> {
        val info = scrollableState.layoutInfo
        info.beforeContentPadding to info.visibleItemsInfo.map {
            VisibleBoxInfo(it.key, it.index, it.offset.x, it.offset.y, it.size.width, it.size.height)
        }
    }

    is LazyStaggeredGridState -> {
        val info = scrollableState.layoutInfo
        info.beforeContentPadding to info.visibleItemsInfo.map {
            VisibleBoxInfo(it.key, it.index, it.offset.x, it.offset.y, it.size.width, it.size.height)
        }
    }

    is LazyListState -> {
        val info = scrollableState.layoutInfo
        info.beforeContentPadding to info.visibleItemsInfo.map {
            VisibleBoxInfo(it.key, it.index, 0, it.offset, info.viewportSize.width, it.size)
        }
    }

    else -> 0 to emptyList()
}

private fun captureFocalScrollAnchor(
    scrollableState: ScrollableState?,
    mid: Offset,
): PendingFocalScrollAnchor? {
    val (beforePad, boxes) = extractVisibleBoxes(scrollableState)
    val contentBoxes = boxes.filterNot { isAuxiliaryKey(it.key) }
    if (contentBoxes.isEmpty()) return null

    val adjY = mid.y - beforePad
    val hit = contentBoxes.firstOrNull { box ->
        mid.x >= box.offsetX && mid.x <= box.offsetX + box.width &&
            adjY >= box.offsetY && adjY <= box.offsetY + box.height
    } ?: contentBoxes.minByOrNull { box ->
        val cx = box.offsetX + box.width * 0.5f
        val cy = box.offsetY + box.height * 0.5f
        hypot(cx - mid.x, cy - adjY)
    } ?: return null

    val fracY = ((adjY - hit.offsetY) / hit.height.coerceAtLeast(1)).coerceIn(0f, 1f)
    return PendingFocalScrollAnchor(
        key = hit.key,
        index = hit.index,
        hitFracY = fracY,
        desiredOffsetY = hit.offsetY + fracY * hit.height,
    )
}

private suspend fun applyFocalScrollAnchor(
    scrollableState: ScrollableState?,
    anchor: PendingFocalScrollAnchor,
) {
    if (scrollableState == null) return
    val (_, initialBoxes) = extractVisibleBoxes(scrollableState)
    val initialMatch = initialBoxes.firstOrNull { it.key == anchor.key }
        ?: initialBoxes.firstOrNull { it.index == anchor.index }

    if (initialMatch == null) {
        when (scrollableState) {
            is LazyGridState -> scrollableState.scrollToItem(anchor.index.coerceAtLeast(0))
            is LazyStaggeredGridState -> scrollableState.scrollToItem(anchor.index.coerceAtLeast(0))
            is LazyListState -> scrollableState.scrollToItem(anchor.index.coerceAtLeast(0))
        }
        withFrameNanos { }
    }

    val (_, boxes) = extractVisibleBoxes(scrollableState)
    val placed = boxes.firstOrNull { it.key == anchor.key }
        ?: boxes.firstOrNull { it.index == anchor.index }
        ?: return
    val actualY = placed.offsetY + anchor.hitFracY * placed.height
    val delta = actualY - anchor.desiredOffsetY
    if (abs(delta) > 1f) {
        scrollableState.scrollBy(delta)
    }
}

/** 按当前设置返回瀑布流在列数切换时的卡片位移动画规格。 */
@Composable
internal fun rememberPinchReflowPlacementSpec(): FiniteAnimationSpec<IntOffset> {
    if (LocalPinchCommitSnap.current) {
        return remember { snap() }
    }
    val style = LocalPinchReflowStyle.current
    return remember(style) {
        when (style) {
            PinchReflowStyle.ClassicBounce -> ClassicBouncePlacementSpec
            PinchReflowStyle.GentleElastic -> GentleElasticPlacementSpec
            PinchReflowStyle.MicroSync -> MicroSyncPlacementSpec
            PinchReflowStyle.LinearNoBounce -> LinearNoBouncePlacementSpec
            PinchReflowStyle.AldefyBreath -> AldefyPlacementSpec
            PinchReflowStyle.FocalContinuous,
            PinchReflowStyle.Dokar3Continuous,
            PinchReflowStyle.UiKitTransition,
            -> ContinuousMenuFallbackSpec
            PinchReflowStyle.ColorOsGallery -> ColorOsGalleryFallbackSpec
        }
    }
}

/**
 * 为列表卡片提供双指捏合视觉驱动（连续模式走 GPU graphicsLayer 插值，高弹原版错峰弹跳）。
 */
@Composable
internal fun Modifier.pinchReflowItemScale(
    index: Int,
    itemKey: Any? = null,
): Modifier {
    val style = LocalPinchReflowStyle.current
    val continuousState = LocalPinchContinuousState.current

    if (style.isContinuous && continuousState != null) {
        val trackingKey = itemKey ?: index
        return this.graphicsLayer {
            if (!continuousState.active) return@graphicsLayer
            val curr = continuousState.boundsMap[trackingKey]?.rect ?: return@graphicsLayer
            val target = continuousState.targetRects[trackingKey] ?: return@graphicsLayer
            val p = continuousState.progress.coerceIn(0f, 1f)
            if (p <= 0f) return@graphicsLayer

            transformOrigin = TransformOrigin(0f, 0f)
            val currW = curr.width.coerceAtLeast(1f)
            val currH = curr.height.coerceAtLeast(1f)
            val baseX = curr.left + (target.left - curr.left) * p
            val baseY = curr.top + (target.top - curr.top) * p

            when (continuousState.style) {
                PinchReflowStyle.FocalContinuous -> {
                    val fKey = continuousState.focalKey
                    val fCurr = fKey?.let { continuousState.boundsMap[it]?.rect }
                    val fTarget = fKey?.let { continuousState.targetRects[it] }
                    val pinShiftX = if (fCurr != null && fTarget != null) {
                        val pinX1 = fCurr.left + continuousState.hitFracX * fCurr.width
                        val pinX2 = fTarget.left + continuousState.hitFracX * fTarget.width
                        (pinX1 - pinX2) * p * (1f - p * p)
                    } else {
                        0f
                    }
                    val bell = sin(p * PI).toFloat()
                    val isZoomIn = continuousState.toCols < continuousState.fromCols
                    val radialBoost = 1f + (if (isZoomIn) 0.06f else -0.06f) * bell
                    val estW = currW + (target.width - currW) * p
                    val estH = currH + (target.height - currH) * p
                    val cx = baseX + pinShiftX + estW * 0.5f
                    val cy = baseY + estH * 0.5f
                    val finalX = baseX + pinShiftX + (cx - continuousState.focalOrigin.x) * (radialBoost - 1f)
                    val finalY = baseY + (cy - continuousState.focalOrigin.y) * (radialBoost - 1f)
                    translationX = finalX - curr.left
                    translationY = finalY - curr.top
                    val uniScale = (1f + ((target.width / currW) - 1f) * p) * radialBoost
                    scaleX = uniScale
                    scaleY = uniScale
                }

                PinchReflowStyle.Dokar3Continuous -> {
                    translationX = baseX - curr.left
                    translationY = baseY - curr.top
                    val uniScale = 1f + ((target.width / currW) - 1f) * p
                    scaleX = uniScale
                    scaleY = uniScale
                }

                PinchReflowStyle.UiKitTransition -> {
                    translationX = baseX - curr.left
                    translationY = baseY - curr.top
                    scaleX = 1f + ((target.width / currW) - 1f) * p
                    scaleY = 1f + ((target.height / currH) - 1f) * p
                }

                else -> Unit
            }
        }
    }

    if (style != PinchReflowStyle.ClassicBounce) return this

    val columns = LocalPinchReflowColumns.current
    var previousColumns by remember { mutableIntStateOf(columns) }
    val animScale = remember { Animatable(1f) }

    LaunchedEffect(columns) {
        if (previousColumns > 0 && previousColumns != columns) {
            val initialRatio = (previousColumns.toFloat() / columns.coerceAtLeast(1))
                .coerceIn(0.78f, 1.26f)
            previousColumns = columns
            val delayMs = (index % 6) * 14L
            if (delayMs > 0L) delay(delayMs)
            animScale.snapTo(initialRatio)
            animScale.animateTo(
                1f,
                spring(dampingRatio = 0.54f, stiffness = Spring.StiffnessMediumLow),
            )
        } else {
            previousColumns = columns
        }
    }

    return graphicsLayer {
        val s = animScale.value
        if (s != 1f) {
            scaleX = s
            scaleY = s
        }
    }
}

/**
 * 双指缩放切列容器：默认采用 ColorOS 17 相册原生版（双指平滑滤波 + 中心锚点整体缩放 + COUIEase 交叉淡隐）；
 * 单指触控完全不拦截，不影响列表上下滚动、水平翻页与卡片点击/长按。
 */
@Composable
fun PinchColumnsContainer(
    enabled: Boolean,
    columns: Int,
    onColumnsChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    scrollableState: ScrollableState? = null,
    minColumns: Int = MinLandscapeFeedColumns,
    maxColumns: Int = MaxLandscapeFeedColumns,
    hudTopOffset: Dp = 16.dp,
    content: @Composable () -> Unit,
) {
    val settings = App.settings
    val resolvedPinchEnabled = settings.pinchZoomEnabled
    val resolvedCardReflow = settings.pinchCardReflowEnabled
    val resolvedStepMode = settings.pinchStepMode
    val resolvedSensitivity = settings.pinchZoomSensitivity
        .coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity)
    val resolvedStyle = settings.pinchReflowStyle
    val effectiveEnabled = enabled && resolvedPinchEnabled

    val currentColumns by rememberUpdatedState(columns)
    val currentOnChange by rememberUpdatedState(onColumnsChange)
    val currentStepMode by rememberUpdatedState(resolvedStepMode)
    val currentSensitivity by rememberUpdatedState(resolvedSensitivity)
    val currentStyle by rememberUpdatedState(resolvedStyle)
    val currentScrollable by rememberUpdatedState(scrollableState)

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val maxDragOffsetPx = with(density) { 18.dp.toPx() }
    val defaultMarginPx = with(density) { 12.dp.toPx() }

    val veilColor = pageContainerColor()
    val continuousState = remember { PinchContinuousState() }
    var pendingFocalAnchor by remember { mutableStateOf<PendingFocalScrollAnchor?>(null) }
    var focalAligning by remember { mutableStateOf(false) }
    var commitSnapResetJob by remember { mutableStateOf<Job?>(null) }
    var useCommitSnap by remember { mutableStateOf(false) }

    var outerScale by remember { mutableFloatStateOf(1f) }
    var outerOffsetX by remember { mutableFloatStateOf(0f) }
    var outerOffsetY by remember { mutableFloatStateOf(0f) }
    var outerAlpha by remember { mutableFloatStateOf(1f) }
    var scalePivot by remember { mutableStateOf(TransformOrigin.Center) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    var gallerySettleJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(columns) {
        val anchor = pendingFocalAnchor ?: run {
            focalAligning = false
            return@LaunchedEffect
        }
        pendingFocalAnchor = null
        try {
            withFrameNanos { }
            applyFocalScrollAnchor(currentScrollable, anchor)
            withFrameNanos { }
        } finally {
            focalAligning = false
        }
    }

    LaunchedEffect(resolvedStyle, effectiveEnabled) {
        settleJob?.cancel()
        gallerySettleJob?.cancel()
        commitSnapResetJob?.cancel()
        focalAligning = false
        useCommitSnap = false
        continuousState.clearTransition()
        outerScale = 1f
        outerOffsetX = 0f
        outerOffsetY = 0f
        outerAlpha = 1f
    }

    fun launchGallerySettle(
        incomingStartScale: Float?,
        velocity: Float,
    ) {
        gallerySettleJob?.cancel()
        val durationMs = (540f - (abs(velocity) * 140f).coerceIn(0f, 180f))
            .roundToInt()
            .coerceIn(360, 540)
        if (incomingStartScale != null) {
            outerScale = incomingStartScale
            outerAlpha = 0.74f
        }
        outerOffsetX = 0f
        outerOffsetY = 0f
        val startScale = outerScale
        val startAlpha = outerAlpha
        gallerySettleJob = scope.launch {
            try {
                var waitFrames = 0
                while (focalAligning && waitFrames < 4) {
                    waitFrames++
                    withFrameNanos { }
                }
                Animatable(0f).animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
                ) {
                    val scaleT = ColorOsGalleryEasing.transform(value)
                    outerScale = startScale + (1f - startScale) * scaleT
                    val alphaRaw = (value / 0.65f).coerceIn(0f, 1f)
                    val alphaT = ColorOsGalleryAlphaEasing.transform(alphaRaw)
                    outerAlpha = startAlpha + (1f - startAlpha) * alphaT
                }
                outerScale = 1f
                outerAlpha = 1f
            } finally {
                if (useCommitSnap) {
                    useCommitSnap = false
                }
            }
        }
    }

    fun settleContainer(style: PinchReflowStyle, pulseFade: Boolean = false) {
        val spec = outerMotionSpecFor(style)
        settleJob?.cancel()
        if (spec == null) {
            outerScale = 1f
            outerOffsetX = 0f
            outerOffsetY = 0f
            outerAlpha = 1f
            return
        }
        val startScale = outerScale
        val startX = outerOffsetX
        val startY = outerOffsetY
        val startAlpha = outerAlpha
        settleJob = scope.launch {
            launch {
                Animatable(startScale).animateTo(1f, spec.settleSpec) { outerScale = value }
            }
            launch {
                Animatable(startX).animateTo(0f, spec.settleSpec) { outerOffsetX = value }
            }
            launch {
                Animatable(startY).animateTo(0f, spec.settleSpec) { outerOffsetY = value }
            }
            if (pulseFade) {
                val a = Animatable(startAlpha)
                a.animateTo(0.58f, tween(90, easing = FastOutSlowInEasing)) { outerAlpha = value }
                a.animateTo(1f, tween(130, easing = FastOutSlowInEasing)) { outerAlpha = value }
            } else if (startAlpha != 1f) {
                Animatable(startAlpha).animateTo(1f, tween(140, easing = FastOutSlowInEasing)) { outerAlpha = value }
            }
        }
    }

    var hudVisible by remember { mutableStateOf(false) }
    var hudTick by remember { mutableIntStateOf(0) }
    var hudText by remember { mutableStateOf("") }

    LaunchedEffect(hudTick) {
        if (hudTick > 0) {
            hudVisible = true
            delay(1100L)
            hudVisible = false
        }
    }

    Box(
        modifier = modifier
            .then(if (effectiveEnabled) Modifier.clipToBounds() else Modifier)
            .onSizeChanged { continuousState.containerWidthPx = it.width.toFloat() }
            .pointerInput(effectiveEnabled, minColumns, maxColumns) {
                if (!effectiveEnabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var pinching = false
                    var pinchFinished = false
                    var stepCommittedInGesture = false
                    var anchorSpan = 0f
                    var anchorMid = Offset.Zero
                    var filteredSpan = 0f
                    var filteredMid = Offset.Zero
                    var prevSpan = 0f
                    var spanVelocity = 0f
                    var lastSampleMs = 0L
                    var hitBoundary = false
                    var galleryActive = false
                    var galleryProgress = 0f
                    var galleryCandidate = currentColumns

                    fun updatePivotOnce(mid: Offset) {
                        if (size.width > 0 && size.height > 0) {
                            scalePivot = TransformOrigin(
                                (mid.x / size.width).coerceIn(0.05f, 0.95f),
                                (mid.y / size.height).coerceIn(0.05f, 0.95f),
                            )
                        }
                    }

                    fun commitColumnStep(
                        target: Int,
                        mid: Offset,
                        activeStyle: PinchReflowStyle,
                        snapGridLayout: Boolean = activeStyle.isContinuous,
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        val anchor = if (target != currentColumns) {
                            captureFocalScrollAnchor(currentScrollable, mid)
                        } else {
                            null
                        }
                        pendingFocalAnchor = anchor
                        focalAligning = anchor != null
                        if (snapGridLayout) {
                            commitSnapResetJob?.cancel()
                            useCommitSnap = true
                            continuousState.clearTransition()
                        }
                        stepCommittedInGesture = true
                        hudText = "$target 列"
                        hudTick++
                        currentOnChange(target)
                        if (snapGridLayout && activeStyle != PinchReflowStyle.ColorOsGallery) {
                            commitSnapResetJob = scope.launch {
                                delay(380L)
                                useCommitSnap = false
                            }
                        }
                    }

                    fun finishActiveGesture(mid: Offset) {
                        val style = currentStyle
                        if (style == PinchReflowStyle.ColorOsGallery) {
                            if (galleryActive) {
                                val fastFlick = abs(spanVelocity) > 0.55f
                                val commit = galleryProgress > 0.5f || (fastFlick && galleryProgress > 0.18f)
                                val targetCols = galleryCandidate
                                val wantsZoomIn = targetCols < currentColumns
                                galleryActive = false
                                galleryProgress = 0f
                                if (commit && targetCols != currentColumns) {
                                    commitColumnStep(targetCols, mid, style, snapGridLayout = false)
                                    launchGallerySettle(
                                        incomingStartScale = if (wantsZoomIn) 0.86f else 1.14f,
                                        velocity = spanVelocity,
                                    )
                                } else {
                                    launchGallerySettle(
                                        incomingStartScale = null,
                                        velocity = spanVelocity,
                                    )
                                }
                            } else if (gallerySettleJob?.isActive != true &&
                                (abs(outerScale - 1f) > 0.002f || abs(outerAlpha - 1f) > 0.002f)
                            ) {
                                launchGallerySettle(
                                    incomingStartScale = null,
                                    velocity = 1.3f,
                                )
                            }
                            return
                        }
                        if (style.isContinuous && continuousState.active) {
                            val startP = continuousState.progress
                            val targetCols = continuousState.toCols
                            val fastFlick = abs(spanVelocity) > 0.55f
                            val commit = startP > 0.5f || (fastFlick && startP > 0.18f)
                            val endP = if (commit) 1f else 0f
                            val easing = if (style == PinchReflowStyle.UiKitTransition) {
                                UiKitDecelEasing
                            } else {
                                FastOutSlowInEasing
                            }
                            settleJob?.cancel()
                            settleJob = scope.launch {
                                val anim = Animatable(startP)
                                try {
                                    anim.animateTo(
                                        targetValue = endP,
                                        animationSpec = tween(durationMillis = 240, easing = easing),
                                    ) {
                                        continuousState.progress = value
                                    }
                                    if (commit && targetCols != currentColumns) {
                                        commitColumnStep(targetCols, mid, style)
                                    } else {
                                        continuousState.clearTransition()
                                    }
                                } catch (c: CancellationException) {
                                    continuousState.clearTransition()
                                    throw c
                                }
                            }
                        }
                        settleContainer(style)
                    }

                    var lastMid = Offset.Zero
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.size < 2) {
                                if (pinching) {
                                    pinching = false
                                    pinchFinished = true
                                    hitBoundary = false
                                    finishActiveGesture(lastMid)
                                }
                                if (pinchFinished) {
                                    event.changes.forEach { it.consume() }
                                }
                                if (pressed.isEmpty()) break
                                continue
                            }
                            if (pinchFinished) {
                                event.changes.forEach { it.consume() }
                                continue
                            }

                            val p0 = pressed[0]
                            val p1 = pressed[1]
                            val rawSpan = (p0.position - p1.position).getDistance()
                            val rawMid = (p0.position + p1.position) * 0.5f
                            val uptimeMs = event.changes.firstOrNull()?.uptimeMillis ?: 0L

                            if (!pinching) {
                                if (rawSpan > 24f) {
                                    settleJob?.cancel()
                                    gallerySettleJob?.cancel()
                                    continuousState.clearTransition()
                                    pinching = true
                                    stepCommittedInGesture = false
                                    anchorSpan = rawSpan
                                    anchorMid = rawMid
                                    filteredSpan = rawSpan
                                    filteredMid = rawMid
                                    prevSpan = rawSpan
                                    lastSampleMs = uptimeMs
                                    spanVelocity = 0f
                                    hitBoundary = false
                                    galleryActive = false
                                    galleryProgress = 0f
                                    galleryCandidate = currentColumns
                                    lastMid = rawMid
                                    updatePivotOnce(rawMid)
                                    event.changes.forEach { it.consume() }
                                }
                                continue
                            }

                            event.changes.forEach { it.consume() }
                            if (stepCommittedInGesture && currentStepMode == PinchStepMode.OneByOne) {
                                continue
                            }
                            val activeStyle = currentStyle
                            val isGallery = activeStyle == PinchReflowStyle.ColorOsGallery
                            val span: Float
                            val mid: Offset
                            if (isGallery) {
                                filteredSpan += (rawSpan - filteredSpan) * 0.42f
                                filteredMid = Offset(
                                    filteredMid.x + (rawMid.x - filteredMid.x) * 0.45f,
                                    filteredMid.y + (rawMid.y - filteredMid.y) * 0.45f,
                                )
                                span = filteredSpan
                                mid = filteredMid
                            } else {
                                span = rawSpan
                                mid = rawMid
                            }
                            lastMid = mid
                            if (anchorSpan <= 1f || span <= 1f) continue

                            val dt = (uptimeMs - lastSampleMs).coerceAtLeast(8L)
                            spanVelocity = (span - prevSpan) / dt.toFloat()
                            prevSpan = span
                            lastSampleMs = uptimeMs

                            val active = currentColumns
                            val outerSpec = outerMotionSpecFor(activeStyle)
                            val ratio = span / anchorSpan

                            if (activeStyle == PinchReflowStyle.AldefyBreath && abs(ratio - 1f) < 0.01f) {
                                continue
                            }

                            val wantsZoomIn = span >= anchorSpan
                            val candidate = if (wantsZoomIn) active - 1 else active + 1
                            val atMinBoundary = active <= minColumns && span > anchorSpan
                            val atMaxBoundary = active >= maxColumns && span < anchorSpan

                            if (atMinBoundary || atMaxBoundary) {
                                if (activeStyle.isContinuous) {
                                    continuousState.clearTransition()
                                }
                                if (isGallery) {
                                    galleryActive = false
                                    galleryProgress = 0f
                                    gallerySettleJob?.cancel()
                                    val over = if (atMinBoundary) {
                                        (ratio - 1f).coerceAtLeast(0f)
                                    } else {
                                        ((anchorSpan / span) - 1f).coerceAtLeast(0f)
                                    }
                                    val t = (over / 0.65f).coerceIn(0f, 1f)
                                    val resist = 1f - (1f - t).pow(2.5f)
                                    outerScale = if (atMinBoundary) 1f + 0.14f * resist else 1f - 0.10f * resist
                                    outerAlpha = 1f
                                    outerOffsetX = 0f
                                    outerOffsetY = 0f
                                } else if (outerSpec != null) {
                                    val over = if (atMinBoundary) {
                                        (ratio - 1f).coerceAtLeast(0f)
                                    } else {
                                        ((anchorSpan / span) - 1f).coerceAtLeast(0f)
                                    }
                                    val damp = outerSpec.boundaryScaleLimit * (over / (1f + over * 1.4f))
                                    outerScale = if (atMinBoundary) 1f + damp else 1f - damp
                                    outerOffsetX = if (outerSpec.dragCoef > 0f) {
                                        ((mid.x - anchorMid.x) * outerSpec.dragCoef).coerceIn(-maxDragOffsetPx, maxDragOffsetPx)
                                    } else {
                                        0f
                                    }
                                    outerOffsetY = if (outerSpec.dragCoef > 0f) {
                                        ((mid.y - anchorMid.y) * outerSpec.dragCoef).coerceIn(-maxDragOffsetPx, maxDragOffsetPx)
                                    } else {
                                        0f
                                    }
                                }
                                val overshoot = if (atMinBoundary) {
                                    (ratio - 1f).coerceAtLeast(0f)
                                } else {
                                    ((anchorSpan / span) - 1f).coerceAtLeast(0f)
                                }
                                if (!hitBoundary && overshoot > 0.08f) {
                                    hitBoundary = true
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    hudText = if (atMinBoundary) "已到最小 $minColumns 列" else "已到最大 $maxColumns 列"
                                    hudTick++
                                }
                                continue
                            }

                            hitBoundary = false
                            val sens = currentSensitivity.coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity)
                            val rawSpreadThreshold = (1.62f - (sens / 100f) * 0.35f).coerceIn(1.08f, 1.65f)
                            val spreadThreshold = if (activeStyle == PinchReflowStyle.AldefyBreath && wantsZoomIn) {
                                1f + (rawSpreadThreshold - 1f) * 0.85f
                            } else {
                                rawSpreadThreshold
                            }
                            val pinchThreshold = 1f / rawSpreadThreshold
                            val sensNorm = ((sens - MinPinchZoomSensitivity).toFloat() /
                                (MaxPinchZoomSensitivity - MinPinchZoomSensitivity))
                                .coerceIn(0f, 1f)
                            val minDeltaPx = with(density) { (48f - sensNorm * 24f).dp.toPx() }
                            val spanDelta = abs(span - anchorSpan)

                            if (isGallery) {
                                val spreadDelta = (spreadThreshold - 1f).coerceAtLeast(0.14f)
                                val pinchDelta = (1f - pinchThreshold).coerceAtLeast(0.12f)
                                val rawProgress = if (wantsZoomIn) {
                                    (ratio - 1f) / spreadDelta
                                } else {
                                    (1f - ratio) / pinchDelta
                                }.coerceIn(0f, 1f)

                                if (rawProgress > 0.02f || galleryActive) {
                                    gallerySettleJob?.cancel()
                                    galleryActive = true
                                    galleryProgress = rawProgress
                                    galleryCandidate = candidate
                                    val visualScale = if (wantsZoomIn) {
                                        1f + 0.16f * rawProgress
                                    } else {
                                        1f - 0.16f * rawProgress
                                    }
                                    val alphaEase = ColorOsGalleryAlphaEasing.transform(rawProgress)
                                    outerScale = visualScale
                                    outerAlpha = 1f - 0.26f * alphaEase
                                    outerOffsetX = 0f
                                    outerOffsetY = 0f
                                }
                                if (rawProgress >= 1f && spanDelta >= minDeltaPx) {
                                    anchorSpan = span
                                    anchorMid = mid
                                    updatePivotOnce(mid)
                                    galleryActive = false
                                    galleryProgress = 0f
                                    commitColumnStep(candidate, mid, activeStyle, snapGridLayout = false)
                                    launchGallerySettle(
                                        incomingStartScale = if (wantsZoomIn) 0.86f else 1.14f,
                                        velocity = spanVelocity,
                                    )
                                }
                                continue
                            }

                            if (activeStyle.isContinuous) {
                                if (spanDelta < minDeltaPx * 0.2f && !continuousState.active) continue
                                if (!continuousState.active || continuousState.toCols != candidate || continuousState.fromCols != active) {
                                    val gapPx = with(density) {
                                        (if (candidate >= 4) 8.dp else if (candidate == 3) 10.dp else 12.dp).toPx()
                                    }
                                    continuousState.prepareTransition(
                                        activeStyle = activeStyle,
                                        currCols = active,
                                        nextCols = candidate,
                                        containerMid = mid,
                                        scrollableState = currentScrollable,
                                        defaultMarginPx = defaultMarginPx,
                                        gapPx = gapPx,
                                    )
                                }
                                val spreadDelta = (spreadThreshold - 1f).coerceAtLeast(0.14f)
                                val pinchDelta = (1f - pinchThreshold).coerceAtLeast(0.12f)
                                val rawProgress = if (wantsZoomIn) {
                                    (ratio - 1f) / spreadDelta
                                } else {
                                    (1f - ratio) / pinchDelta
                                }.coerceIn(0f, 1f)

                                continuousState.progress = rawProgress
                                if (rawProgress >= 1f && spanDelta >= minDeltaPx) {
                                    anchorSpan = span
                                    anchorMid = mid
                                    commitColumnStep(candidate, mid, activeStyle)
                                }
                                continue
                            }

                            if (outerSpec != null) {
                                outerOffsetX = if (outerSpec.dragCoef > 0f) {
                                    ((mid.x - anchorMid.x) * outerSpec.dragCoef).coerceIn(-maxDragOffsetPx, maxDragOffsetPx)
                                } else {
                                    0f
                                }
                                outerOffsetY = if (outerSpec.dragCoef > 0f) {
                                    ((mid.y - anchorMid.y) * outerSpec.dragCoef).coerceIn(-maxDragOffsetPx, maxDragOffsetPx)
                                } else {
                                    0f
                                }
                                outerScale = (1f + (ratio - 1f) * outerSpec.scaleCoef).coerceIn(
                                    1f - outerSpec.maxScaleDelta,
                                    1f + outerSpec.maxScaleDelta,
                                )
                            }

                            val stepDelta = when {
                                spanDelta < minDeltaPx -> 0
                                ratio >= spreadThreshold -> -1
                                ratio <= pinchThreshold -> +1
                                else -> 0
                            }
                            if (stepDelta != 0) {
                                val target = (active + stepDelta).coerceIn(minColumns, maxColumns)
                                anchorSpan = span
                                anchorMid = mid
                                updatePivotOnce(mid)
                                if (target != active) {
                                    settleContainer(activeStyle, pulseFade = activeStyle == PinchReflowStyle.AldefyBreath)
                                    commitColumnStep(target, mid, activeStyle)
                                }
                            }
                        }
                    } finally {
                        if (pinching) {
                            finishActiveGesture(lastMid)
                        }
                    }
                }
            },
    ) {
        CompositionLocalProvider(
            LocalPinchReflowStyle provides resolvedStyle,
            LocalPinchReflowColumns provides columns,
            LocalPinchContinuousState provides continuousState,
            LocalPinchCommitSnap provides (useCommitSnap || !resolvedCardReflow),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = outerScale
                        val tx = outerOffsetX
                        val ty = outerOffsetY
                        scaleX = s
                        scaleY = s
                        translationX = tx
                        translationY = ty
                        transformOrigin = scalePivot
                    },
            ) {
                content()
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val veilAlpha = (1f - outerAlpha).coerceIn(0f, 1f)
                        if (veilAlpha > 0.002f) {
                            drawRect(veilColor.copy(alpha = veilAlpha))
                        }
                    },
            )
        }

        AnimatedVisibility(
            visible = effectiveEnabled && hudVisible && hudText.isNotEmpty(),
            enter = fadeIn(tween(150)) + scaleIn(initialScale = 0.92f, animationSpec = tween(150)),
            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.94f, animationSpec = tween(180)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = hudTopOffset),
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xD916181F))
                    .border(0.6.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(COUITheme.colorScheme.primary),
                )
                Text(
                    text = hudText,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
