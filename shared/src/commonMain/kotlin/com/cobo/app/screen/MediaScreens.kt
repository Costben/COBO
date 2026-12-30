package com.cobo.app.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as colorLerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.util.lerp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.compose.asPainter
import coil3.decode.DataSource
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import com.cobo.app.App
import com.cobo.app.data.Api
import com.cobo.app.data.ImageBrowseQuality
import com.cobo.app.data.ImageTopBarButton
import com.cobo.app.data.Pic
import com.cobo.app.data.VideoCompleteAction
import com.cobo.app.data.VideoTopBarButton
import com.cobo.app.generated.resources.Res
import com.cobo.app.generated.resources.ic_live_photo
import com.cobo.app.platform.PickedMediaRegistry
import com.cobo.app.platform.PlatformBackHandler
import com.cobo.app.platform.PlatformFile
import com.cobo.app.platform.PlatformOrientation
import com.cobo.app.platform.PlatformUri
import com.cobo.app.platform.PlatformVideoPlayer
import com.cobo.app.platform.PlatformVideoSurface
import com.cobo.app.platform.VideoChromeInsets
import com.cobo.app.platform.VideoWindowRotationEffect
import com.cobo.app.platform.currentWindowLandscapeSide
import com.cobo.app.platform.keepScreenOn
import com.cobo.app.platform.landscapeOrientationForSide
import com.cobo.app.platform.openExternalUrl
import com.cobo.app.platform.platformNetworkType
import com.cobo.app.platform.prefersExplicitTiltOrientation
import com.cobo.app.platform.readScreenBrightness
import com.cobo.app.platform.readSystemVolume
import com.cobo.app.platform.rememberDeviceOrientationSide
import com.cobo.app.platform.rememberDuoWindowGeometry
import com.cobo.app.platform.rememberLiveWindowLandscapeSide
import com.cobo.app.platform.rememberPhotoPicker
import com.cobo.app.platform.rememberVideoChromeInsets
import com.cobo.app.platform.resolveOuterScreenMediaTopCornerClearance
import com.cobo.app.platform.setScreenOrientation
import com.cobo.app.platform.setStatusBarDarkIcons
import com.cobo.app.platform.setSystemBarsVisible
import com.cobo.app.platform.setVideoRotateControlsBridge
import com.cobo.app.platform.supportsAppDrivenSeamlessRotation
import com.cobo.app.platform.writeScreenBrightness
import com.cobo.app.platform.writeSystemVolume
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.ExpandEasing
import com.cobo.app.ui.FloatingVideoRequest
import com.cobo.app.ui.FloatingVideoSession
import com.cobo.app.ui.ImageOrigins
import com.cobo.app.ui.LocalFeedVideoAutoPlay
import com.cobo.app.ui.LocalFloatingVideoController
import com.cobo.app.ui.LocalImageOrigins
import com.cobo.app.ui.LocalRouteTransition
import com.cobo.app.ui.LocalScreenConfig
import com.cobo.app.ui.resolveAppOrientation
import com.cobo.app.ui.LongImageAspect
import com.cobo.app.ui.NavState
import com.cobo.app.ui.Route
import com.cobo.app.ui.ThumbBounds
import com.cobo.app.ui.VideoAdjustmentHaptic
import com.cobo.app.ui.VideoCenterGestureAction
import com.cobo.app.ui.VideoCenterGestureDirection
import com.cobo.app.ui.VideoCenterGestureSnapshot
import com.cobo.app.ui.VideoHudKind
import com.cobo.app.ui.VideoVerticalZone
import com.cobo.app.ui.clampPipAspectRatio
import com.cobo.app.ui.classifyVideoVerticalZone
import com.cobo.app.ui.resolveVideoAdjustmentHaptic
import com.cobo.app.ui.components.AvatarCropDialog
import com.cobo.app.ui.components.CoboRefreshSpinner
import com.cobo.app.ui.components.ImageShareSheet
import com.cobo.app.ui.components.SaveImageItem
import com.cobo.app.ui.components.SaveImagesMenu
import com.cobo.app.ui.components.WeiboWebView
import com.cobo.app.ui.components.downloadMediaToFile
import com.cobo.app.ui.components.downloadLiveVideoToFile
import com.cobo.app.ui.components.liveMediaCacheFile
import com.cobo.app.ui.components.originalSize
import com.cobo.app.ui.components.rememberImageSaveState
import com.cobo.app.ui.evaluateVideoCenterGesture
import com.cobo.app.ui.isDarkTheme
import com.cobo.app.ui.isWeiboLiveLink
import com.cobo.app.ui.resolveWeiboLink
import com.cobo.app.ui.shouldAutoCloseVideoOnComplete
import com.cobo.app.ui.shouldAutoFloatVideoOnBack
import com.cobo.app.ui.shouldLoopVideoOnComplete
import com.cobo.app.ui.unwrapWeiboLink
import com.cobo.app.ui.videoCenterGestureHintText
import io.github.suqi8.coui.kmp.basic.BottomFloatingToolbarDefaults
import io.github.suqi8.coui.kmp.basic.CapsuleOutlineShape
import io.github.suqi8.coui.kmp.basic.CircularProgressIndicator
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.HighlightedIconButtonDefaults
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IntentSlider
import io.github.suqi8.coui.kmp.basic.IntentSliderDefaults
import io.github.suqi8.coui.kmp.basic.IntentSliderPlaybackState
import io.github.suqi8.coui.kmp.basic.IntentSliderSize
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.MetaBallParticle
import io.github.suqi8.coui.kmp.basic.MetaBallSurface
import io.github.suqi8.coui.kmp.basic.SpotLightDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.couiTouchMotion
import io.github.suqi8.coui.kmp.basic.preciseClickAnchor
import io.github.suqi8.coui.kmp.basic.rememberCOUITouchMotionState
import io.github.suqi8.coui.kmp.basic.rememberPreciseClickState
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Download
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.Lock
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Pause
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.extended.RotateLeft
import io.github.suqi8.coui.kmp.icon.extended.Share
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.squircle.SquircleDefaults
import io.github.suqi8.coui.kmp.squircle.addSquircleRect
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.LocalContentColor
import io.github.suqi8.coui.kmp.theme.LocalDismissState
import io.github.suqi8.coui.kmp.utils.CouiSystemBarsEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.painterResource as kmpPainterResource
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.roundToLong

// C27: 「打开时默认隐藏顶栏」默认关闭，关闭时保持打开即显示。
internal fun initialMediaChromeVisible(hideByDefault: Boolean): Boolean = !hideByDefault

internal fun shouldAutoHideImageViewerChrome(
    autoHideEnabled: Boolean,
    chromeVisible: Boolean,
    menuOpen: Boolean,
    shareSheetOpen: Boolean = false,
): Boolean = autoHideEnabled && chromeVisible && !menuOpen && !shareSheetOpen

internal fun shouldShowImageViewerSystemBars(
    chromeVisible: Boolean,
    menuOpen: Boolean,
    avatarMoreOpen: Boolean,
    cropDialogOpen: Boolean,
    exiting: Boolean,
    shareSheetOpen: Boolean = false,
): Boolean = chromeVisible || menuOpen || avatarMoreOpen || cropDialogOpen || shareSheetOpen || exiting

internal fun shouldImageViewerOwnSystemBars(
    exiting: Boolean,
    bgAlpha: Float,
): Boolean = !exiting && bgAlpha >= 0.5f

// C1: 跨平台不同屏宽、字号缩放与折叠态外屏可用宽度下，看图页顶栏需计算页码可用宽度并防止与左右控件重叠。
internal fun resolveImageViewerTopBarCenterMaxWidth(
    containerWidth: Int,
    startWidth: Int,
    endWidth: Int,
    minGap: Int,
    minCenterWidth: Int,
): Int {
    val safeWidth = containerWidth.coerceAtLeast(0)
    val safeGap = minGap.coerceAtLeast(0)
    val startBound = if (startWidth > 0) startWidth.coerceAtLeast(0) + safeGap else 0
    val endBound = if (endWidth > 0) safeWidth - endWidth.coerceAtLeast(0) - safeGap else safeWidth
    val available = (endBound - startBound).coerceAtLeast(0)
    return if (available >= minCenterWidth.coerceAtLeast(0)) available else 0
}

internal fun resolveImageViewerTopBarCenterX(
    containerWidth: Int,
    startWidth: Int,
    centerWidth: Int,
    endWidth: Int,
    minGap: Int,
): Int? {
    val safeWidth = containerWidth.coerceAtLeast(0)
    val safeCenter = centerWidth.coerceAtLeast(0)
    if (safeCenter <= 0) return null
    val safeGap = minGap.coerceAtLeast(0)
    val minX = if (startWidth > 0) startWidth.coerceAtLeast(0) + safeGap else 0
    val maxRight = if (endWidth > 0) safeWidth - endWidth.coerceAtLeast(0) - safeGap else safeWidth
    val maxX = maxRight - safeCenter
    if (maxX < minX) return null
    val idealX = (safeWidth - safeCenter) / 2
    return idealX.coerceIn(minX, maxX)
}

internal fun shouldAutoHideVideoControls(
    autoHideEnabled: Boolean,
    controlsVisible: Boolean,
    isPlaying: Boolean,
    scrubbing: Boolean,
): Boolean = autoHideEnabled && controlsVisible && isPlaying && !scrubbing

internal fun formatVideoTime(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L).toInt()
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    val mm = m.toString().padStart(2, '0')
    val ss = s.toString().padStart(2, '0')
    return if (h > 0) "$h:$mm:$ss" else "$mm:$ss"
}

internal fun calculateHorizontalScrubTargetMs(
    startMs: Long,
    dragDeltaPx: Float,
    containerWidthPx: Float,
    durationMs: Long,
): Long {
    if (durationMs <= 0L || containerWidthPx <= 0f) return startMs.coerceAtLeast(0L)
    val spanMs = minOf(durationMs.toFloat(), 90_000f)
    val deltaMs = (dragDeltaPx / containerWidthPx) * spanMs
    return (startMs + deltaMs.toLong()).coerceIn(0L, durationMs)
}

private val MediaControlHeight = 40.dp
private val ChromeScrim = Brush.verticalGradient(
    0f to Color.Black.copy(alpha = 0.55f),
    0.62f to Color.Black.copy(alpha = 0.32f),
    1f to Color.Transparent,
)
private val ScrimTail = 34.dp
private val VideoTopBarButtonHeight = MediaControlHeight
private val VideoCompactPillHeight = 30.dp
private val VideoPortraitPlayButtonSize = 46.dp
private val VideoLandscapePlayButtonSize = 38.dp
private val VideoLandscapeSeekButtonSize = 32.dp
private val VideoBarEnterEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val VideoBarExitEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
private const val SeekStepMs = 5_000L
private val Speeds = listOf(1f, 1.25f, 1.5f, 2f, 3f)
private const val VideoCenterGestureAutoDismissMillis = 900L

private fun speedLabel(value: Float): String = when (value) {
    1f -> "1.0×"
    1.25f -> "1.25×"
    1.5f -> "1.5×"
    2f -> "2.0×"
    else -> "3.0×"
}

/** 与 [HighlightedIconButton] 完全统一材质的玻璃胶囊控件，用于看图页与视频页的胶囊按钮及提示。 */
@Composable
private fun MediaMaterialPill(
    modifier: Modifier = Modifier,
    height: Dp = MediaControlHeight,
    horizontalPadding: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val squircleEnabled = isSquircleEnabled()
    val capsuleShape = remember(squircleEnabled) { CapsuleOutlineShape(squircleEnabled = squircleEnabled) }
    val touchMotion = rememberCOUITouchMotionState()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressProgress by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 1f else 0f,
        animationSpec = HighlightedIconButtonDefaults.PressSpring,
        label = "mediaMaterialPillPress",
    )
    val scale = 1f - (1f - HighlightedIconButtonDefaults.PressedScale) * pressProgress
    val brighten = HighlightedIconButtonDefaults.PressedFillBrighten * pressProgress
    val fillColor = colorLerp(
        HighlightedIconButtonDefaults.fillCenter(isDark),
        Color.White,
        brighten,
    ).copy(alpha = HighlightedIconButtonDefaults.FillAlpha)
    val contentColor = colorLerp(
        scheme.onBackground,
        Color.White,
        HighlightedIconButtonDefaults.PressedContentBrighten * pressProgress,
    )
    val currentOnClick by rememberUpdatedState(onClick)
    var pillWidthPx by remember { mutableIntStateOf(0) }
    val pillWidth = with(density) { pillWidthPx.toDp() }
    val clickableModifier = remember(onClick != null, interactionSource) {
        if (onClick != null) {
            Modifier.clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = { currentOnClick?.invoke() },
            )
        } else {
            Modifier
        }
    }

    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(
            modifier = modifier
                .height(height)
                .onSizeChanged { pillWidthPx = it.width }
                .couiTouchMotion(
                    enabled = onClick != null,
                    motionState = touchMotion,
                    pressScaleEnabled = false,
                    shape = capsuleShape,
                    lightParams = SpotLightDefaults.circleParams1(isDark),
                    lightEnabled = onClick != null,
                    extraTransform = {
                        scaleX += scale - 1f
                        scaleY += scale - 1f
                    },
                )
                .then(clickableModifier),
            contentAlignment = Alignment.Center,
        ) {
            if (!isDark && pillWidthPx > 0) {
                Box(
                    modifier = Modifier
                        .size(pillWidth, height)
                        .dropShadow(shape = capsuleShape, shadow = BottomFloatingToolbarDefaults.Shadow),
                )
            }
            MetaBallSurface(
                particles = if (pillWidthPx > 0) {
                    listOf(
                        MetaBallParticle(
                            centerX = pillWidth / 2,
                            centerY = height / 2,
                            width = pillWidth,
                            height = height,
                            cornerRadius = height / 2,
                        ),
                    )
                } else {
                    emptyList()
                },
                modifier = Modifier.matchParentSize(),
                color = fillColor,
                backdrop = null,
                rimColor = Color.White.copy(
                    alpha = HighlightedIconButtonDefaults.stroke(isDark).edgeAlpha * (1f - pressProgress).coerceIn(0f, 1f),
                ),
                rimBottomScale = 1f,
                bottomGlowColor = if (isDark) {
                    HighlightedIconButtonDefaults.DarkHaloColor.copy(
                        alpha = HighlightedIconButtonDefaults.DarkHaloColor.alpha * (1f - pressProgress).coerceIn(0f, 1f),
                    )
                } else {
                    null
                },
                continuousCurve = squircleEnabled,
            )
            Box(
                modifier = Modifier
                    .height(height)
                    .padding(horizontal = horizontalPadding),
                contentAlignment = Alignment.Center,
                content = content,
            )
        }
    }
}

@Composable
private fun ImageViewerTopBarLayout(
    modifier: Modifier = Modifier,
    minGap: Dp = 8.dp,
    minCenterWidth: Dp = MediaControlHeight,
    start: @Composable () -> Unit,
    center: @Composable () -> Unit,
    end: @Composable () -> Unit,
) {
    Layout(
        contents = listOf(start, center, end),
        modifier = modifier,
    ) { (startMeasurables, centerMeasurables, endMeasurables), constraints ->
        val minGapPx = minGap.roundToPx()
        val minCenterWidthPx = minCenterWidth.roundToPx()
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val hasBoundedWidth = constraints.hasBoundedWidth
        val maxContainerWidth = if (hasBoundedWidth) constraints.maxWidth else Constraints.Infinity

        val startPlaceable = startMeasurables.firstOrNull()?.measure(looseConstraints)
        val startWidth = startPlaceable?.width ?: 0
        val startHeight = startPlaceable?.height ?: 0

        val endMaxWidth = if (hasBoundedWidth) {
            (maxContainerWidth - if (startWidth > 0) startWidth + minGapPx else 0).coerceAtLeast(0)
        } else {
            Constraints.Infinity
        }
        val endPlaceable = endMeasurables.firstOrNull()?.measure(
            looseConstraints.copy(maxWidth = endMaxWidth),
        )
        val endWidth = endPlaceable?.width ?: 0
        val endHeight = endPlaceable?.height ?: 0

        val centerMaxWidth = if (hasBoundedWidth) {
            resolveImageViewerTopBarCenterMaxWidth(
                containerWidth = maxContainerWidth,
                startWidth = startWidth,
                endWidth = endWidth,
                minGap = minGapPx,
                minCenterWidth = minCenterWidthPx,
            )
        } else {
            Constraints.Infinity
        }
        val centerPlaceable = if (centerMaxWidth > 0) {
            centerMeasurables.firstOrNull()?.measure(
                looseConstraints.copy(maxWidth = centerMaxWidth),
            )
        } else {
            null
        }
        val centerWidth = centerPlaceable?.width ?: 0
        val layoutWidth = if (hasBoundedWidth) {
            constraints.maxWidth
        } else {
            val contentWidth = if (centerWidth > 0) {
                startWidth +
                    (if (startWidth > 0) minGapPx else 0) +
                    centerWidth +
                    (if (endWidth > 0) minGapPx else 0) +
                    endWidth
            } else {
                startWidth + (if (startWidth > 0 && endWidth > 0) minGapPx else 0) + endWidth
            }
            maxOf(constraints.minWidth, contentWidth)
        }
        val centerX = if (centerPlaceable != null) {
            resolveImageViewerTopBarCenterX(
                containerWidth = layoutWidth,
                startWidth = startWidth,
                centerWidth = centerWidth,
                endWidth = endWidth,
                minGap = minGapPx,
            )
        } else {
            null
        }
        val centerHeight = if (centerX != null) centerPlaceable?.height ?: 0 else 0
        val layoutHeight = maxOf(constraints.minHeight, startHeight, centerHeight, endHeight)
        val minEndX = if (startWidth > 0) startWidth + minGapPx else 0
        val endX = (layoutWidth - endWidth).coerceAtLeast(minEndX)

        layout(layoutWidth, layoutHeight) {
            startPlaceable?.placeRelative(0, (layoutHeight - startHeight) / 2)
            if (centerPlaceable != null && centerX != null) {
                centerPlaceable.placeRelative(centerX, (layoutHeight - centerPlaceable.height) / 2)
            }
            endPlaceable?.placeRelative(endX, (layoutHeight - endHeight) / 2)
        }
    }
}

@Composable
private fun LivePill() {
    MediaMaterialPill {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = kmpPainterResource(Res.drawable.ic_live_photo),
                contentDescription = null,
                modifier = Modifier.size(15.dp),
                tint = LocalContentColor.current,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "实况",
                color = LocalContentColor.current,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun VideoSpeedPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    MediaMaterialPill(
        modifier = modifier,
        height = VideoCompactPillHeight,
        horizontalPadding = 11.dp,
        onClick = onClick,
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = LocalContentColor.current,
            maxLines = 1,
        )
    }
}

private const val MinZoom = 0.6f
private const val MaxZoom = 5f
private const val DoubleTapZoom = 2.5f
private const val ZoomEpsilon = 0.01f
private const val ZoomMillis = 260
private const val ReboundResistance = 0.35f
private const val FlingMinVelocity = 120f
private const val ImageViewerChromeAutoHideDelayMillis = 3200L
private const val ChromeFadeStart = 0.6f
private const val LoadFadeMillis = 200
private const val DragMinScale = 0.7f
private val DragScaleEasing = CubicBezierEasing(0f, 0f, 0.4f, 1f)
private val ViewerChromeEnterEasing = CubicBezierEasing(0.18f, 0.9f, 0.2f, 1f)
private val ViewerChromeExitEasing = CubicBezierEasing(0.4f, 0f, 0.8f, 1f)
private const val LongImageScrollEpsilon = 8f
private const val LongImageScrollEnd = 0.72f
private const val LongImageShrinkStart = 0.18f
private const val LiveHoldMillis = 280L
private const val LiveFadeMillis = 600

internal expect suspend fun platformTopBandIsLight(
    url: String,
    screenWidthDp: Int,
    screenHeightDp: Int,
): Boolean

@Composable
internal expect fun PlatformTiledLongImageOverlay(
    url: String,
    original: Boolean,
    screenWidthPx: Int,
    box: IntSize,
    scale: Float,
    offset: Offset,
    rest: ComposeSize,
    onAspect: (Float) -> Unit,
)

@Composable
internal expect fun PlatformWebVideoPlayer(
    nav: NavState,
    pageUrl: String,
    title: String,
    onDownload: (String) -> Unit,
    onFlash: (String) -> Unit,
)

@Composable
fun ImageViewerScreen(
    nav: NavState,
    pics: List<Pic>,
    index: Int,
    editableAvatar: Boolean = false,
) {
    var avatarOverride by remember { mutableStateOf<String?>(null) }
    val effectivePics = remember(pics, avatarOverride) {
        val override = avatarOverride
        if (editableAvatar && !override.isNullOrBlank() && pics.isNotEmpty()) {
            listOf(pics[0].copy(thumb = override, large = override)) + pics.drop(1)
        } else {
            pics
        }
    }
    val urls = remember(effectivePics) { effectivePics.map { it.large } }
    val scope = rememberCoroutineScope()
    val transition = LocalRouteTransition.current
    val origins = LocalImageOrigins.current
    val density = LocalDensity.current.density
    val frame = remember { ViewerFrame() }
    remember(effectivePics) {
        effectivePics.forEach { pic ->
            if (pic.width > 0 && pic.height > 0 && pic.large !in frame.aspects) {
                frame.aspects[pic.large] = pic.width.toFloat() / pic.height
            }
        }
        true
    }
    val progress: () -> Float = remember(transition) { transition?.progress ?: { 1f } }
    val transitionOffset: () -> Offset = remember(transition) { transition?.offset ?: { Offset.Zero } }
    var enterSettled by remember(transition) {
        mutableStateOf(transition == null || progress() >= 0.99f)
    }
    LaunchedEffect(transition) {
        if (!enterSettled) {
            snapshotFlow {
                progress() >= 0.99f || transition?.exiting?.invoke() == true
            }.first { it }
            enterSettled = true
        }
    }

    val saveState = rememberImageSaveState()
    val precise = rememberPreciseClickState()
    val start = index.coerceIn(0, (urls.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = start) { urls.size }
    val current = urls.getOrNull(pagerState.currentPage).orEmpty()
    val currentUrlState by rememberUpdatedState(current)
    DisposableEffect(transition, origins) {
        transition?.onRegisterPreferredBounds?.invoke {
            val active = currentUrlState
            if (active.isNotEmpty()) origins.rootBoundsOf(active) else null
        }
        onDispose {
            transition?.onRegisterPreferredBounds?.invoke(null)
        }
    }
    LaunchedEffect(current, enterSettled, transition) {
        if (enterSettled && current.isNotEmpty()) {
            transition?.onAlignOrigin?.invoke()
        }
    }
    val currentPic = effectivePics.getOrNull(pagerState.currentPage)
    val viewerOwner = remember { Any() }

    var chromeVisible by remember { mutableStateOf(initialMediaChromeVisible(App.settings.mediaTopBarHideByDefault)) }
    var chromeInteractionTick by remember { mutableIntStateOf(0) }
    var original by remember { mutableStateOf(App.settings.imageBrowseQuality == ImageBrowseQuality.Original) }
    var menuOpen by remember { mutableStateOf(false) }
    var shareTarget by remember { mutableStateOf<SaveImageItem?>(null) }
    var avatarMoreOpen by remember { mutableStateOf(false) }
    var liveMuted by remember { mutableStateOf(!App.settings.livePhotoSound) }
    var pendingCropUri by remember { mutableStateOf<PlatformUri?>(null) }
    var uploadingAvatar by remember { mutableStateOf(false) }

    val pickAvatar = rememberPhotoPicker(maxSelection = 1) { picked ->
        picked.firstOrNull()?.let { pendingCropUri = PickedMediaRegistry.register(it) }
    }

    val transitionExiting = transition?.exiting?.invoke() == true
    val dismissOwnsFreeze = frame.dismiss.active || frame.dismiss.exiting
    val ownsSystemBars = remember(frame.dismiss, transition) {
        derivedStateOf {
            val d = frame.dismiss
            val exitingNow = d.exiting || transition?.exiting?.invoke() == true
            val bgAlpha = when {
                d.exiting -> d.currentExitBgAlpha()
                d.active || d.returning -> d.currentBgAlpha()
                else -> progress()
            }
            shouldImageViewerOwnSystemBars(exiting = exitingNow, bgAlpha = bgAlpha)
        }
    }
    SideEffect {
        transition?.onSetBelowFrozen?.invoke(dismissOwnsFreeze)
    }
    DisposableEffect(transition) {
        onDispose {
            transition?.onSetBelowFrozen?.invoke(false)
        }
    }
    SideEffect {
        val host = frame.host
        val live = if (host != null) {
            origins.boundsOf(current, host, density)?.also { frame.thumbs[current] = it }
        } else {
            null
        }
        val thumb = live ?: frame.thumbs[current]
        val aspect = frame.aspects[current] ?: thumb?.aspect
        val w = frame.dismiss.boxSize.width.toFloat()
        val h = frame.dismiss.boxSize.height.toFloat()
        val effectiveAspect = aspect ?: thumb?.rect?.let { if (it.height > 0f) it.width / it.height else null }
        val rest = if (w > 0f && h > 0f && effectiveAspect != null) restSize(w, h, effectiveAspect) else null
        val hasThumb = thumb != null && rest != null
        transition?.onHasReturnTarget?.invoke(hasThumb)
        origins.beginViewing(viewerOwner, if (transitionExiting && !hasThumb) null else current)
    }
    var topBandIsLight by remember(current) { mutableStateOf(false) }
    val systemBarsVisible = shouldShowImageViewerSystemBars(
        chromeVisible = chromeVisible,
        menuOpen = menuOpen,
        avatarMoreOpen = avatarMoreOpen,
        cropDialogOpen = pendingCropUri != null,
        exiting = frame.dismiss.exiting || transitionExiting,
        shareSheetOpen = shareTarget != null,
    )
    DisposableEffect(viewerOwner) {
        onDispose {
            origins.endViewing(viewerOwner)
        }
    }
    CouiSystemBarsEffect(
        darkStatusBarIcons = topBandIsLight,
        darkNavigationBarIcons = false,
        statusBarVisible = systemBarsVisible,
        navigationBarVisible = systemBarsVisible,
        active = { ownsSystemBars.value },
    )
    LaunchedEffect(current, frame.dismiss.boxSize) {
        val scaleDensity = density.coerceAtLeast(1f)
        val wDp = (frame.dismiss.boxSize.width / scaleDensity).roundToInt().coerceAtLeast(1)
        val hDp = (frame.dismiss.boxSize.height / scaleDensity).roundToInt().coerceAtLeast(1)
        topBandIsLight = platformTopBandIsLight(current, wDp, hDp)
    }

    LaunchedEffect(
        chromeVisible,
        chromeInteractionTick,
        menuOpen,
        shareTarget != null,
        pendingCropUri != null,
        uploadingAvatar,
        saveState.saving,
        frame.dismiss.dragging,
        frame.dismiss.exiting,
    ) {
        if (
            shouldAutoHideImageViewerChrome(
                autoHideEnabled = App.settings.autoHideFloatingBars,
                chromeVisible = chromeVisible,
                menuOpen = menuOpen,
                shareSheetOpen = shareTarget != null,
            ) &&
            pendingCropUri == null &&
            !uploadingAvatar &&
            !saveState.saving &&
            !frame.dismiss.dragging &&
            !frame.dismiss.exiting
        ) {
            delay(ImageViewerChromeAutoHideDelayMillis)
            chromeVisible = false
        }
    }

    PlatformBackHandler(enabled = menuOpen) {
        menuOpen = false
    }
    PlatformBackHandler(enabled = !menuOpen && shareTarget == null && pendingCropUri != null && !uploadingAvatar) {
        pendingCropUri = null
    }
    PlatformBackHandler(enabled = !menuOpen && shareTarget == null && pendingCropUri == null && frame.dismiss.exiting) { }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onPlaced { frame.host = it }
            .onSizeChanged { frame.dismiss.boxSize = it },
    ) {
        // 透明底 + 随进场进度 / 拖拽距离动态变化的黑色幕布，让下层页面在拖动或缩回时自然透出。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val d = frame.dismiss
                    val bgAlpha = when {
                        d.exiting -> d.currentExitBgAlpha()
                        d.active || d.returning -> d.currentBgAlpha()
                        else -> progress()
                    }
                    if (bgAlpha > 0f) drawRect(Color.Black, alpha = bgAlpha)
                },
        )

        HorizontalPager(
            state = pagerState,
            pageSpacing = 16.dp,
            beyondViewportPageCount = if (enterSettled) 1 else 0,
            userScrollEnabled = urls.size > 1 && !frame.dismiss.active && !frame.dismiss.returning && !frame.dismiss.exiting && !transitionExiting,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            Box(
                Modifier
                    .fillMaxSize()
                    .preciseClickAnchor(precise),
            ) {
                val pagePic = effectivePics[page]
                ZoomableImage(
                    url = urls[page],
                    live = if (pagePic.isVideo) "" else pagePic.live,
                    videoUrl = if (pagePic.isVideo) pagePic.videoUrl else "",
                    thumbModel = origins.modelOf(urls[page]) ?: pagePic.thumb.takeIf { it.isNotBlank() },
                    thumbCacheKey = origins.cacheKeyOf(urls[page]),
                    original = original,
                    preserveUrl = pagePic.preserveUrl,
                    isCurrent = pagerState.currentPage == page,
                    isSettledElsewhere = pagerState.settledPage != page,
                    pageIndex = page,
                    pageCount = urls.size,
                    isPagerScrolling = { abs(pagerState.currentPageOffsetFraction) > 0.01f },
                    canStartDismiss = {
                        transition?.exiting?.invoke() != true &&
                            progress() >= 0.98f &&
                            transitionOffset() == Offset.Zero
                    },
                    progress = progress,
                    transitionOffset = transitionOffset,
                    origins = origins,
                    frame = frame,
                    liveMuted = liveMuted,
                    onTap = {
                        if (!frame.dismiss.exiting) {
                            if (pagePic.isVideo && pagePic.videoUrl.isNotBlank()) {
                                nav.push(
                                    Route.Video(
                                        url = pagePic.videoUrl,
                                        title = pagePic.videoTitle,
                                        isLive = isWeiboLiveLink(pagePic.videoUrl),
                                        fid = pagePic.videoFid,
                                        statusId = pagePic.videoStatusId,
                                        cover = pagePic.large.ifBlank { pagePic.thumb },
                                    ),
                                )
                            } else {
                                chromeVisible = !chromeVisible
                            }
                        }
                    },
                    onLongPress = {
                        if (!pagePic.isVideo && !saveState.saving && shareTarget == null && !frame.dismiss.exiting && !frame.dismiss.active && !frame.dismiss.returning) {
                            menuOpen = true
                            chromeVisible = true
                        }
                    },
                    onDismissRelease = { velocity ->
                        handleDismissRelease(
                            velocity = velocity,
                            dismiss = frame.dismiss,
                            frame = frame,
                            origins = origins,
                            url = urls.getOrNull(pagerState.currentPage),
                            density = density,
                            scope = scope,
                            startImageOffset = frame.dismiss.pendingImageOffset,
                            onPopImmediate = { nav.popImmediate() },
                        )
                    },
                )
            }
        }

        // 首帧组合时 frame.host 尚未经 onPlaced 赋值，hasContent 也需等下层主页本帧绘制阶段录制完成后才置为 true；
        // 因此组合期直接通过 origins 解析覆盖层并无条件挂载，把 hasContent 判断下沉到绘制期，消除首帧闪烁消失。
        val coverTopBarOverlay = if (frame.dismiss.exiting) {
            frame.dismiss.exitThumb?.topBarOverlay
        } else {
            frame.thumbs[current]?.topBarOverlay ?: origins.topBarOverlayOf(current)
        }
        if (coverTopBarOverlay != null && !coverTopBarOverlay.layer.isReleased) {
            val overlayDensity = LocalDensity.current
            val extraScrimPx = with(overlayDensity) { 32.dp.toPx() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val d = frame.dismiss
                        val bgAlpha = when {
                            d.exiting -> d.currentExitBgAlpha()
                            d.active || d.returning -> d.currentBgAlpha()
                            else -> progress()
                        }
                        alpha = (1f - bgAlpha).coerceIn(0f, 1f)
                    }
                    .drawWithContent {
                        val hasTopBar = coverTopBarOverlay.hasContent &&
                            coverTopBarOverlay.topBar.hasContent &&
                            !coverTopBarOverlay.topBar.layer.isReleased
                        val hasAvatar = coverTopBarOverlay.avatar.hasContent &&
                            !coverTopBarOverlay.avatar.layer.isReleased
                        val hasAction = coverTopBarOverlay.actionActive &&
                            coverTopBarOverlay.action.hasContent &&
                            !coverTopBarOverlay.action.layer.isReleased
                        if (hasTopBar) {
                            val topLayer = coverTopBarOverlay.topBar.layer
                            val barH = topLayer.size.height.toFloat()
                            if (barH > 0f) {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Black.copy(alpha = 0.50f),
                                        0.55f to Color.Black.copy(alpha = 0.24f),
                                        1f to Color.Transparent,
                                        startY = 0f,
                                        endY = barH + extraScrimPx,
                                    ),
                                    size = ComposeSize(size.width, barH + extraScrimPx),
                                )
                            }
                            translate(
                                left = coverTopBarOverlay.topBar.rootOffset.x,
                                top = coverTopBarOverlay.topBar.rootOffset.y,
                            ) {
                                drawLayer(topLayer)
                            }
                        }
                        if (hasAction) {
                            translate(
                                left = coverTopBarOverlay.action.rootOffset.x,
                                top = coverTopBarOverlay.action.rootOffset.y,
                            ) {
                                drawLayer(coverTopBarOverlay.action.layer)
                            }
                        }
                        if (hasAvatar) {
                            translate(
                                left = coverTopBarOverlay.avatar.rootOffset.x,
                                top = coverTopBarOverlay.avatar.rootOffset.y,
                            ) {
                                drawLayer(coverTopBarOverlay.avatar.layer)
                            }
                        }
                    },
            )
        }

        val chromeAlphaState = animateFloatAsState(
            targetValue = if (chromeVisible) 1f else 0f,
            animationSpec = tween(
                durationMillis = if (chromeVisible) 280 else 420,
                easing = if (chromeVisible) ViewerChromeEnterEasing else ViewerChromeExitEasing,
            ),
            label = "imageViewerChromeAlpha",
        )
        val dismissChromeAlphaState = animateFloatAsState(
            targetValue = if (frame.dismiss.dragging || frame.dismiss.exiting) 0f else 1f,
            animationSpec = tween(140),
            label = "dismissChromeAlpha",
        )
        val chromeMounted by remember(chromeAlphaState) {
            derivedStateOf { chromeVisible || chromeAlphaState.value > 0.001f }
        }
        val chromeFade: () -> Float = {
            ((progress() - ChromeFadeStart) / (1f - ChromeFadeStart)).coerceIn(0f, 1f) *
                dismissChromeAlphaState.value *
                chromeAlphaState.value
        }

        val localDensity = LocalDensity.current
        val liveTopInsetPx = WindowInsets.statusBars.union(WindowInsets.displayCutout).getTop(localDensity)
        var stableTopInsetPx by remember(frame.dismiss.boxSize.width) { mutableIntStateOf(liveTopInsetPx) }
        if (liveTopInsetPx > stableTopInsetPx) {
            stableTopInsetPx = liveTopInsetPx
        }

        if (chromeMounted) {
            val duoGeometry = rememberDuoWindowGeometry()
            val viewerScreenConfig = LocalScreenConfig.current
            val (outerLeftClearDp, outerRightClearDp) = resolveOuterScreenMediaTopCornerClearance(
                screenWidthDp = viewerScreenConfig.screenWidth.value,
                screenHeightDp = viewerScreenConfig.screenHeight.value,
                geometry = duoGeometry,
            )
            val isOuterScreen = outerLeftClearDp > 0f || outerRightClearDp > 0f
            val isDuoInnerScreen = minOf(viewerScreenConfig.screenWidth.value, viewerScreenConfig.screenHeight.value) >= 550f &&
                (duoGeometry.safeArea.left.value >= 24f || duoGeometry.safeArea.right.value >= 24f)
            // 外屏需避让右上角物理挖孔/状态环；内屏展开态可不避让右侧系统栏（C1）。
            val topInsets = if (isOuterScreen || isDuoInnerScreen) {
                WindowInsets(top = stableTopInsetPx).union(WindowInsets.displayCutout.only(WindowInsetsSides.Top))
            } else {
                WindowInsets(top = stableTopInsetPx).union(WindowInsets.displayCutout)
            }
            val imageTopButtons = App.settings.imageTopBarButtons
            ImageViewerTopBarLayout(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = chromeFade()
                        translationY = -12.dp.toPx() * (1f - chromeAlphaState.value)
                    }
                    .align(Alignment.TopCenter)
                    .background(ChromeScrim)
                    .windowInsetsPadding(topInsets)
                    .padding(
                        start = 12.dp + outerLeftClearDp.dp,
                        end = 12.dp + outerRightClearDp.dp,
                        top = 8.dp,
                        bottom = ScrimTail,
                    )
                    .then(if (!chromeVisible) Modifier.clearAndSetSemantics {} else Modifier),
                start = {
                    HighlightedIconButton(
                        size = MediaControlHeight,
                        enabled = chromeVisible,
                        onClick = {
                            if (chromeVisible && !frame.dismiss.exiting && !frame.dismiss.dragging) {
                                frame.dismiss.cancelActive()
                                nav.pop()
                            }
                        },
                    ) {
                        Icon(COUIIcons.Close, "关闭", Modifier.size(20.dp))
                    }
                },
                center = {
                    // 仅在多图且开启「多图显示页码」时显示，单图不展示多余的 1 / 1。
                    if (App.settings.imageTopBarShowCounter && urls.size > 1) {
                        MediaMaterialPill {
                            Text(
                                "${pagerState.currentPage + 1} / ${urls.size}",
                                color = LocalContentColor.current,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                end = {
                    if (currentPic?.isVideo != true && (editableAvatar || imageTopButtons.isNotEmpty())) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (editableAvatar) {
                                if (ImageTopBarButton.Original in imageTopButtons) {
                                    MediaMaterialPill(
                                        onClick = if (chromeVisible) {
                                            {
                                                if (!frame.dismiss.exiting && !frame.dismiss.dragging) {
                                                    chromeInteractionTick++
                                                    original = !original
                                                    saveState.flash(if (original) "已切换到原图" else "已切回标准尺寸")
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                    ) {
                                        Text(
                                            "原图",
                                            color = if (original) COUITheme.colorScheme.primary else LocalContentColor.current,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                val menuScheme = COUITheme.colorScheme
                                Box {
                                    HighlightedIconButton(
                                        size = MediaControlHeight,
                                        enabled = chromeVisible,
                                        onClick = {
                                            if (chromeVisible && !frame.dismiss.exiting && !frame.dismiss.dragging) {
                                                chromeInteractionTick++
                                                avatarMoreOpen = true
                                            }
                                        },
                                    ) {
                                        val dotColor = LocalContentColor.current
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier
                                                .semantics { contentDescription = "更多" }
                                                .testTag("image_viewer_more"),
                                        ) {
                                            repeat(3) {
                                                Box(
                                                    Modifier
                                                        .size(3.5.dp)
                                                        .clip(CircleShape)
                                                        .background(dotColor),
                                                )
                                            }
                                        }
                                    }
                                    OverlayCascadingListPopup(
                                        show = avatarMoreOpen,
                                        entries = listOf(
                                            DropdownEntry(
                                                items = listOf(
                                                    DropdownItem(
                                                        text = "编辑头像",
                                                        icon = { iconModifier ->
                                                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    imageVector = COUIIcons.Edit,
                                                                    contentDescription = "编辑",
                                                                    modifier = Modifier.size(18.dp),
                                                                    tint = menuScheme.onSurfaceContainer,
                                                                )
                                                            }
                                                        },
                                                        onClick = {
                                                            avatarMoreOpen = false
                                                            pickAvatar()
                                                        },
                                                    ),
                                                    DropdownItem(
                                                        text = "保存原图",
                                                        icon = { iconModifier ->
                                                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    imageVector = COUIIcons.Download,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(18.dp),
                                                                    tint = menuScheme.onSurfaceContainer,
                                                                )
                                                            }
                                                        },
                                                        onClick = {
                                                            avatarMoreOpen = false
                                                            saveState.saveOne(
                                                                SaveImageItem(
                                                                    url = current,
                                                                    liveUrl = currentPic?.live.orEmpty(),
                                                                    preserveUrl = currentPic?.preserveUrl == true,
                                                                ),
                                                            )
                                                        },
                                                    ),
                                                ),
                                            ),
                                        ),
                                        popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                                        onDismissRequest = { avatarMoreOpen = false },
                                    )
                                }
                            } else {
                                imageTopButtons.forEach { btn ->
                                    when (btn) {
                                        ImageTopBarButton.Original -> {
                                            MediaMaterialPill(
                                                onClick = if (chromeVisible) {
                                                    {
                                                        if (!frame.dismiss.exiting && !frame.dismiss.dragging) {
                                                            chromeInteractionTick++
                                                            original = !original
                                                            saveState.flash(if (original) "已切换到原图" else "已切回标准尺寸")
                                                        }
                                                    }
                                                } else {
                                                    null
                                                },
                                            ) {
                                                Text(
                                                    "原图",
                                                    color = if (original) COUITheme.colorScheme.primary else LocalContentColor.current,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        ImageTopBarButton.Save -> {
                                            HighlightedIconButton(
                                                size = MediaControlHeight,
                                                enabled = chromeVisible,
                                                onClick = {
                                                    if (chromeVisible && !frame.dismiss.exiting && !frame.dismiss.dragging) {
                                                        chromeInteractionTick++
                                                        saveState.saveOne(
                                                            SaveImageItem(
                                                                url = current,
                                                                liveUrl = currentPic?.live.orEmpty(),
                                                                preserveUrl = currentPic?.preserveUrl == true,
                                                            ),
                                                        )
                                                    }
                                                },
                                            ) {
                                                Icon(
                                                    COUIIcons.Download,
                                                    if (currentPic?.isLive == true) "保存实况图" else "保存原图",
                                                    Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                        ImageTopBarButton.Share -> {
                                            HighlightedIconButton(
                                                size = MediaControlHeight,
                                                enabled = chromeVisible,
                                                onClick = {
                                                    if (chromeVisible && !frame.dismiss.exiting && !frame.dismiss.dragging && currentPic != null) {
                                                        chromeInteractionTick++
                                                        shareTarget = SaveImageItem(
                                                            url = currentPic.large.ifBlank { current },
                                                            liveUrl = currentPic.live,
                                                            preserveUrl = currentPic.preserveUrl,
                                                        )
                                                    }
                                                },
                                            ) {
                                                Icon(COUIIcons.Share, "分享", Modifier.size(20.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
            )

            // 仅实况图在左下角显示「实况」胶囊、右下角显示声音开关，与安卓版完全一致。
            if (currentPic?.isLive == true) {
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .graphicsLayer {
                            alpha = chromeFade()
                            translationY = 10.dp.toPx() * (1f - chromeAlphaState.value)
                        }
                        .navigationBarsPadding()
                        .padding(start = 12.dp, bottom = 12.dp)
                        .then(if (!chromeVisible) Modifier.clearAndSetSemantics {} else Modifier),
                ) {
                    LivePill()
                }
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .graphicsLayer {
                            alpha = chromeFade()
                            translationY = 10.dp.toPx() * (1f - chromeAlphaState.value)
                        }
                        .navigationBarsPadding()
                        .padding(end = 12.dp, bottom = 12.dp)
                        .then(if (!chromeVisible) Modifier.clearAndSetSemantics {} else Modifier),
                ) {
                    HighlightedIconButton(
                        size = MediaControlHeight,
                        enabled = chromeVisible,
                        modifier = Modifier.testTag("live_photo_sound_toggle"),
                        onClick = {
                            if (chromeVisible && !frame.dismiss.exiting && !frame.dismiss.dragging) {
                                chromeInteractionTick++
                                val nextSound = liveMuted
                                liveMuted = !liveMuted
                                App.settings.applyLivePhotoSound(nextSound)
                                saveState.flash(if (nextSound) "已开启实况声音" else "已静音实况")
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (!liveMuted) CoboIcons.VolumeOn else CoboIcons.VolumeOff,
                            contentDescription = if (!liveMuted) "实况静音" else "开启实况声音",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        val saveItems = remember(effectivePics) {
            effectivePics.filterNot { it.isVideo }.map {
                SaveImageItem(url = it.large, liveUrl = it.live, preserveUrl = it.preserveUrl)
            }
        }
        val saveIndex = effectivePics.take(pagerState.currentPage).count { !it.isVideo }
        SaveImagesMenu(
            items = if (menuOpen) saveItems else null,
            index = saveIndex,
            precise = precise,
            onDismiss = { menuOpen = false },
            state = saveState,
            onShare = { item -> shareTarget = item },
        )

        shareTarget?.let { item ->
            ImageShareSheet(
                item = item,
                saveState = saveState,
                onDismiss = { shareTarget = null },
            )
        }
    }

    val cropUri = pendingCropUri
    if (cropUri != null) {
        AvatarCropDialog(
            sourceUri = cropUri,
            uploading = uploadingAvatar,
            onDismiss = { if (!uploadingAvatar) pendingCropUri = null },
            onConfirm = { bytes, cropW ->
                uploadingAvatar = true
                scope.launch {
                    runCatching { App.repo.updateAvatar(bytes = bytes, cropWidth = cropW) }
                        .onSuccess { updated ->
                            avatarOverride = updated.avatar
                            App.notifyProfileUpdated(updated)
                            App.toast("头像已更新")
                            pendingCropUri = null
                        }
                        .onFailure { App.toast(it.message ?: "上传头像失败") }
                    uploadingAvatar = false
                }
            },
        )
    }
}

@Composable
private fun ZoomableImage(
    url: String,
    live: String,
    videoUrl: String,
    thumbModel: String?,
    thumbCacheKey: MemoryCache.Key?,
    original: Boolean,
    preserveUrl: Boolean,
    isCurrent: Boolean,
    isSettledElsewhere: Boolean,
    pageIndex: Int,
    pageCount: Int,
    isPagerScrolling: () -> Boolean,
    canStartDismiss: () -> Boolean,
    progress: () -> Float,
    transitionOffset: () -> Offset,
    origins: ImageOrigins,
    frame: ViewerFrame,
    liveMuted: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    onDismissRelease: (Velocity) -> Unit,
) {
    val platformContext = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val transition = LocalRouteTransition.current
    val currentPageIndex by rememberUpdatedState(pageIndex)
    val currentPageCount by rememberUpdatedState(pageCount)
    val currentIsPagerScrolling by rememberUpdatedState(isPagerScrolling)
    val currentCanStartDismiss by rememberUpdatedState(canStartDismiss)
    val currentOnDismissRelease by rememberUpdatedState(onDismissRelease)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    var box by remember { mutableStateOf(IntSize.Zero) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var placed by remember(url) { mutableStateOf(false) }
    val glide = remember { mutableStateOf<Job?>(null) }

    val targetUrl = if (original && !preserveUrl) originalSize(url) else url
    var loaded by remember(url) { mutableStateOf(false) }
    var loadedTargetUrl by remember(url) { mutableStateOf<String?>(null) }
    var settledPainter by remember(url) { mutableStateOf<Painter?>(null) }
    var lastCacheKey by remember(url) { mutableStateOf<MemoryCache.Key?>(null) }
    val highResCacheKey = origins.highResCacheKeyOf(targetUrl)
    val syncThumbPainter = remember(url, targetUrl, highResCacheKey, thumbCacheKey, platformContext) {
        val memCache = SingletonImageLoader.get(platformContext).memoryCache
        val fullPainter = highResCacheKey?.let { key -> memCache?.get(key)?.image?.asPainter(platformContext) }
        fullPainter ?: thumbCacheKey?.let { key -> memCache?.get(key)?.image?.asPainter(platformContext) }
    }
    var reveal by remember(url) { mutableFloatStateOf(if (syncThumbPainter != null) 0f else 1f) }
    var skipNextFade by remember(url) { mutableStateOf(false) }

    val playback = remember(live) { LivePhotoPlaybackState() }
    val liveAutoPlay = App.settings.livePhotoAutoPlay
    var liveFile by remember(live) { mutableStateOf<PlatformFile?>(null) }
    val livePlayer = remember(live) {
        if (live.isNotBlank()) PlatformVideoPlayer() else null
    }
    DisposableEffect(livePlayer) {
        onDispose { livePlayer?.release() }
    }
    LaunchedEffect(live, isCurrent) {
        if (isCurrent && live.isNotBlank() && liveFile == null) {
            liveFile = downloadLiveVideoToFile(live, liveMediaCacheFile(App.context, live, "mov"))
        }
    }
    val dismissingNow = frame.dismiss.active || frame.dismiss.exiting || transition?.exiting?.invoke() == true
    val canLivePlay = live.isNotBlank() &&
        liveFile != null &&
        isCurrent &&
        scale <= 1f + ZoomEpsilon &&
        !dismissingNow
    val playingLive = canLivePlay && playback.isPlaying
    val liveAlpha by animateFloatAsState(
        targetValue = if (playingLive && livePlayer?.isLayerReady == true) 1f else 0f,
        animationSpec = tween(LiveFadeMillis),
        label = "livePhotoCrossfade",
    )

    LaunchedEffect(isCurrent) {
        if (!isCurrent) playback.onLeftPage()
    }
    LaunchedEffect(canLivePlay) {
        if (!canLivePlay) playback.onInterrupted()
    }
    LaunchedEffect(livePlayer, liveFile, liveMuted) {
        livePlayer?.setMuted(liveMuted)
    }
    LaunchedEffect(live, liveAutoPlay, liveFile, livePlayer, isCurrent, isSettledElsewhere, playback.autoPlayedForVisit) {
        if (live.isBlank() || !liveAutoPlay || liveFile == null || livePlayer == null || !isCurrent || isSettledElsewhere || playback.autoPlayedForVisit) {
            return@LaunchedEffect
        }
        snapshotFlow {
            loaded &&
                reveal >= 0.99f &&
                livePlayer.isPosterReady &&
                progress() >= 0.98f &&
                !isPagerScrolling() &&
                !frame.dismiss.active &&
                !frame.dismiss.returning &&
                !frame.dismiss.exiting &&
                transition?.exiting?.invoke() != true &&
                scale <= 1f + ZoomEpsilon
        }.first { it }
        playback.tryAutoPlay(enabled = true)
    }
    LaunchedEffect(livePlayer, liveFile) {
        val player = livePlayer ?: return@LaunchedEffect
        val file = liveFile ?: return@LaunchedEffect
        // 预先挂载本地实况视频并解码首帧封面，实际播放时再挂载原生视图，避免静图被原生挖洞变黑。
        player.setLocalMedia(
            filePath = file.path,
            looping = false,
            muted = liveMuted,
            autoPlay = false,
        )
    }
    LaunchedEffect(livePlayer, liveFile, playingLive, playback.holdSession) {
        val player = livePlayer ?: return@LaunchedEffect
        if (liveFile == null) return@LaunchedEffect
        if (playingLive) {
            if (playback.holding) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            player.setLooping(playback.holding)
            player.setMuted(liveMuted)
            if (player.currentPositionMs > 50L || player.isEnded) {
                player.seekTo(0L)
            }
            player.play()
            if (!playback.holding) {
                snapshotFlow { player.isEnded || player.errorMessage != null }.first { it }
                playback.onPlaybackEnded()
            }
        } else {
            player.pause()
            snapshotFlow { liveAlpha <= 0.005f }.first { it }
            delay(32L)
            if (!playingLive) {
                player.seekTo(0L)
            }
        }
    }

    val effectiveAspect = frame.aspects[url] ?: origins.aspectOf(url)
    val model: Any = remember(url, targetUrl, original, platformContext, thumbCacheKey, highResCacheKey, lastCacheKey) {
        ImageRequest.Builder(platformContext)
            .data(targetUrl)
            .apply {
                (lastCacheKey ?: highResCacheKey ?: thumbCacheKey)?.let { placeholderMemoryCacheKey(it) }
                if (original) size(coil3.size.Size.ORIGINAL)
            }
            .build()
    }

    fun shown(): ComposeSize {
        val aspect = effectiveAspect ?: return ComposeSize(box.width.toFloat(), box.height.toFloat())
        return restSize(box.width.toFloat(), box.height.toFloat(), aspect)
    }

    fun limit(at: Float): Offset {
        val s = shown()
        return Offset(
            max(0f, (s.width * at - box.width) / 2f),
            max(0f, (s.height * at - box.height) / 2f),
        )
    }

    fun clamp(value: Offset, at: Float): Offset {
        val m = limit(at)
        return Offset(value.x.coerceIn(-m.x, m.x), value.y.coerceIn(-m.y, m.y))
    }

    fun restPosition(): Offset = Offset(0f, limit(1f).y)

    fun zoomedOffset(from: Offset, by: Float, focus: Offset): Offset {
        val centre = Offset(box.width / 2f, box.height / 2f)
        return from * by + (focus - centre) * (1f - by)
    }

    fun toggleZoom(focus: Offset) {
        val startScale = scale
        val startOffset = offset
        val targetScale = if (startScale > 1f + ZoomEpsilon) 1f else DoubleTapZoom
        val targetOffset = if (targetScale == 1f) {
            clamp(startOffset, 1f)
        } else {
            clamp(zoomedOffset(startOffset, targetScale / startScale, focus), targetScale)
        }
        glide.value?.cancel()
        glide.value = scope.launch {
            animate(0f, 1f, animationSpec = tween(ZoomMillis)) { t, _ ->
                scale = lerp(startScale, targetScale, t)
                offset = Offset(lerp(startOffset.x, targetOffset.x, t), lerp(startOffset.y, targetOffset.y, t))
            }
        }
    }

    fun flingBy(velocity: Float) {
        val maxY = limit(scale).y
        if (maxY <= 0f || abs(velocity) < FlingMinVelocity) return
        if ((offset.y <= -maxY + 0.5f && velocity < 0f) || (offset.y >= maxY - 0.5f && velocity > 0f)) return
        glide.value?.cancel()
        glide.value = scope.launch {
            AnimationState(initialValue = offset.y, initialVelocity = velocity)
                .animateDecay(exponentialDecay(frictionMultiplier = 1.2f)) {
                    offset = Offset(offset.x, value.coerceIn(-maxY, maxY))
                    if (value <= -maxY || value >= maxY) cancelAnimation()
                }
        }
    }

    fun rebound() {
        val from = scale
        if (from >= 1f - ZoomEpsilon) return
        glide.value?.cancel()
        glide.value = scope.launch {
            animate(
                initialValue = from,
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            ) { value, _ ->
                scale = value
                offset = clamp(offset, value)
            }
        }
    }

    LaunchedEffect(isCurrent, box, effectiveAspect) {
        if (box == IntSize.Zero || effectiveAspect == null) return@LaunchedEffect
        if (isCurrent && !placed) {
            offset = restPosition()
            placed = true
        } else if (placed) {
            offset = clamp(offset, scale)
        }
    }

    LaunchedEffect(isCurrent, isSettledElsewhere) {
        if (isSettledElsewhere && !isCurrent) {
            glide.value?.cancel()
            scale = 1f
            offset = Offset.Zero
            placed = false
        }
    }

    LaunchedEffect(isCurrent) {
        if (isCurrent) snapshotFlow { scale > 1f + ZoomEpsilon }.collect { frame.zoomed = it }
    }

    LaunchedEffect(dismissingNow) {
        if (dismissingNow) {
            glide.value?.cancel()
        }
        if (transition?.exiting?.invoke() == true && frame.dismiss.returning) {
            frame.dismiss.animJob?.cancel()
            frame.dismiss.returning = false
            frame.dismiss.dragOffset = Offset.Zero
            frame.dismiss.pivot = Offset.Zero
        }
    }

    LaunchedEffect(loaded, skipNextFade) {
        if (!loaded) return@LaunchedEffect
        if (skipNextFade || reveal >= 1f) {
            reveal = 1f
        } else {
            animate(0f, 1f, animationSpec = tween(LoadFadeMillis)) { value, _ -> reveal = value }
        }
    }

    val squircleEnabled = isSquircleEnabled()
    Box(Modifier.fillMaxSize()) {
        // 视觉层独立做进场与拖拽退出变换；手势层留在原位不跟着移动，保证拖拽距离与甩出速度采样不失真。
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (!isCurrent) {
                        if (frame.dismiss.active || frame.dismiss.exiting || progress() < 1f) {
                            alpha = 0f
                        } else {
                            settle()
                        }
                        return@graphicsLayer
                    }
                    val d = frame.dismiss
                    when {
                        d.exiting -> applyDismissExit(d, squircleEnabled = squircleEnabled)
                        d.active || d.returning -> applyDismissDrag(d)
                        else -> {
                            val p = progress()
                            val off = transitionOffset()
                            if (p >= 1f && off == Offset.Zero) {
                                settle()
                            } else {
                                if (p >= 1f) {
                                    settle()
                                } else {
                                    val host = frame.host
                                    // 放大态也要保留缩略图落点，否则退场时只能原地淡出而无法缩回原图。
                                    val liveThumb = if (host != null) {
                                        origins.boundsOf(url, host, density.density)?.also { frame.thumbs[url] = it }
                                    } else {
                                        null
                                    }
                                    val thumb = liveThumb ?: frame.thumbs[url]
                                    val rest = shown()
                                    val restPos = if (box != IntSize.Zero && effectiveAspect != null) restPosition() else Offset.Zero
                                    val baseOffset = if (isCurrent && !placed && effectiveAspect != null) restPos else offset
                                    val isExiting = transition?.exiting?.invoke() == true
                                    val zoomedNow = abs(scale - 1f) > ZoomEpsilon
                                    val needsScroll = isExiting &&
                                        box != IntSize.Zero &&
                                        rest.height > box.height + 0.5f &&
                                        (zoomedNow || (baseOffset - restPos).getDistance() > LongImageScrollEpsilon)
                                    openFrame(
                                        progress = p,
                                        thumb = thumb,
                                        aspect = frame.aspects[url] ?: origins.aspectOf(url) ?: thumb?.aspect,
                                        needsScroll = needsScroll,
                                        squircleEnabled = squircleEnabled,
                                    )
                                }
                                translationX += off.x
                                translationY += off.y
                            }
                        }
                    }
                },
        ) {
            val showLiveSurface = livePlayer != null &&
                liveFile != null &&
                (playingLive || liveAlpha > 0.005f) &&
                isCurrent &&
                !frame.dismiss.exiting &&
                progress() >= 0.98f
            val rest = shown()
            val restPos = if (box != IntSize.Zero && effectiveAspect != null) restPosition() else Offset.Zero
            val baseOffset = if (isCurrent && !placed && effectiveAspect != null) restPos else offset
            Box(
                Modifier
                    .fillMaxSize()
                    .onSizeChanged { box = it }
                    .graphicsLayer {
                        val d = frame.dismiss
                        val isLong = rest.height > box.height + 0.5f
                        val exitTransform = when {
                            isCurrent && d.exiting && d.exitHasThumb -> {
                                val startOff = d.exitStartImageOffset
                                val targetOff = d.exitTargetImageOffset
                                val needsScroll = isLong &&
                                    (startOff - targetOff).getDistance() > LongImageScrollEpsilon
                                val tScroll = longImageScrollFactor(d.exitProgress, needsScroll)
                                ZoomExitTransform(
                                    scale = scale,
                                    offset = Offset(
                                        lerp(startOff.x, targetOff.x, tScroll),
                                        lerp(startOff.y, targetOff.y, tScroll),
                                    ),
                                )
                            }
                            isCurrent && !d.active && !d.exiting && progress() < 1f && transition?.exiting?.invoke() == true -> {
                                val host = frame.host
                                val hasTargetThumb = (host != null && origins.boundsOf(url, host, density.density) != null) ||
                                    frame.thumbs[url] != null
                                val zoomedNow = abs(scale - 1f) > ZoomEpsilon
                                val needsLongScroll = box != IntSize.Zero &&
                                    isLong &&
                                    (zoomedNow || (baseOffset - restPos).getDistance() > LongImageScrollEpsilon)
                                resolveZoomExitTransform(
                                    progress = progress(),
                                    scale = scale,
                                    baseOffset = baseOffset,
                                    restPos = restPos,
                                    isLong = isLong,
                                    hasTargetThumb = hasTargetThumb,
                                    needsLongScroll = needsLongScroll,
                                )
                            }
                            else -> ZoomExitTransform(scale, baseOffset)
                        }
                        scaleX = exitTransform.scale
                        scaleY = exitTransform.scale
                        translationX = exitTransform.offset.x
                        translationY = exitTransform.offset.y
                    },
            ) {
                val resting = if (rest.height > box.height + 0.5f) {
                    Modifier.requiredSize(
                        with(density) { rest.width.toDp() },
                        with(density) { rest.height.toDp() },
                    )
                } else {
                    Modifier.fillMaxSize()
                }
                Box(Modifier.align(Alignment.Center).then(resting)) {
                    val thumbScale = if (rest.height > box.height + 0.5f) ContentScale.FillWidth else ContentScale.Fit
                    val thumbAlign = if (rest.height > box.height + 0.5f) Alignment.TopCenter else Alignment.Center
                    val currentTargetLoaded = loaded && loadedTargetUrl == targetUrl
                    if (!currentTargetLoaded || reveal < 1f) {
                        if (syncThumbPainter != null) {
                            Image(
                                painter = syncThumbPainter,
                                contentDescription = null,
                                contentScale = thumbScale,
                                alignment = thumbAlign,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else if (thumbModel != null) {
                            AsyncImage(
                                model = thumbModel,
                                contentDescription = null,
                                contentScale = thumbScale,
                                alignment = thumbAlign,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        settledPainter?.let { prev ->
                            Image(
                                painter = prev,
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                    // 点开看图第 0 帧即同步挂载大图请求（参考 BiliCO），不再等 440ms 入场动画结束才开始加载或读取高清缓存。
                    if (live.isBlank() && com.cobo.app.ui.components.isWeiboGifUrl(targetUrl)) {
                        val gifUrl = com.cobo.app.ui.components.weiboGifLargeUrl(targetUrl)
                        com.cobo.app.ui.components.AnimatedGifImage(
                            url = gifUrl,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.Center,
                            maxEdgePx = 0,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (reveal < 1f) Modifier.graphicsLayer { alpha = reveal } else Modifier),
                            onIntrinsicSize = { w, h ->
                                loadedTargetUrl = targetUrl
                                loaded = true
                                if (w > 0f && h > 0f) {
                                    frame.aspects[url] = w / h
                                }
                            },
                        )
                    } else AsyncImage(
                        model = model,
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (reveal < 1f) Modifier.graphicsLayer { alpha = reveal } else Modifier),
                        onSuccess = { state ->
                            if (!loaded && (state.result.dataSource == DataSource.MEMORY_CACHE ||
                                    state.result.dataSource == DataSource.MEMORY)) {
                                skipNextFade = true
                            }
                            settledPainter = state.painter
                            loadedTargetUrl = targetUrl
                            state.result.memoryCacheKey?.let { key ->
                                lastCacheKey = key
                                origins.putHighResCacheKey(targetUrl, key)
                            }
                            loaded = true
                            if (live.isNotBlank()) {
                                livePlayer?.setStillImage(state.result.image)
                            }
                            val picture = state.painter.intrinsicSize
                            if (picture.width > 0f && picture.height > 0f) {
                                frame.aspects[url] = picture.width / picture.height
                            }
                        },
                    )
                    if (isCurrent && !frame.dismiss.exiting && live.isBlank() && videoUrl.isBlank() && !com.cobo.app.ui.components.isWeiboGifUrl(targetUrl)) {
                        PlatformTiledLongImageOverlay(
                            url = targetUrl,
                            original = original,
                            screenWidthPx = box.width,
                            box = box,
                            scale = scale,
                            offset = offset,
                            rest = rest,
                            onAspect = { aspect -> frame.aspects[url] = aspect },
                        )
                    }
                }
            }

            if (showLiveSurface && livePlayer != null) {
                val fitted = if (rest.width > 0f && rest.height > 0f && box != IntSize.Zero) {
                    Modifier
                        .requiredSize(
                            with(density) { rest.width.toDp() },
                            with(density) { rest.height.toDp() },
                        )
                        .align(Alignment.Center)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = baseOffset.x
                            translationY = baseOffset.y
                        }
                        .clipToBounds()
                } else {
                    Modifier.fillMaxSize()
                }
                PlatformVideoSurface(
                    player = livePlayer,
                    fillCrop = true,
                    modifier = fitted,
                    transparentBackground = true,
                    alpha = liveAlpha,
                )
            }

            if (videoUrl.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = COUIIcons.Play,
                        contentDescription = "播放视频",
                        modifier = Modifier.size(34.dp),
                        tint = Color.White,
                    )
                }
            }
        }

        val viewerInteractive = !frame.dismiss.exiting && transition?.exiting?.invoke() != true
        // 未变换的全屏手势层：保证任意方向拖拽、甩出速度和双击缩放落点在屏幕坐标系下完全准确；退场中释放触控避免阻塞下方页面。
        Box(
            Modifier
                .fillMaxSize()
                .then(
                    if (viewerInteractive) {
                        Modifier
                            .pointerInput(live, videoUrl) {
                                val isExitingNow = {
                                    frame.dismiss.active || frame.dismiss.exiting || transition?.exiting?.invoke() == true
                                }
                                if (live.isBlank()) {
                                    detectTapGestures(
                                        onTap = {
                                            if (!isExitingNow()) {
                                                currentOnTap()
                                            }
                                        },
                                        onDoubleTap = { pos ->
                                            if (!isExitingNow() && videoUrl.isBlank()) {
                                                toggleZoom(pos)
                                            }
                                        },
                                        onLongPress = {
                                            if (!isExitingNow()) {
                                                currentOnLongPress()
                                            }
                                        },
                                    )
                                } else {
                                    detectLivePress(
                                        onTap = {
                                            if (!isExitingNow()) {
                                                currentOnTap()
                                            }
                                        },
                                        onDoubleTap = { pos ->
                                            if (!isExitingNow()) {
                                                toggleZoom(pos)
                                            }
                                        },
                                        onPlay = {
                                            if (!isExitingNow()) {
                                                playback.onLongPressStart()
                                            }
                                        },
                                        onStop = { playback.onLongPressEnd() },
                                    )
                                }
                            }
                            .pointerInput(Unit) {
                                var mode = GestureMode.UNDECIDED
                                detectZoomAndPan(
                                    onStart = {
                                        mode = GestureMode.UNDECIDED
                                        glide.value?.cancel()
                                        playback.onLongPressEnd()
                                        if (frame.dismiss.active && !frame.dismiss.exiting) {
                                            frame.dismiss.animJob?.cancel()
                                        }
                                    },
                                    onRelease = { velocity, taken ->
                                        if (mode == GestureMode.DISMISS || (frame.dismiss.active && !frame.dismiss.exiting)) {
                                            frame.dismiss.pendingImageOffset = offset
                                            currentOnDismissRelease(velocity)
                                        } else if (scale < 1f - ZoomEpsilon) {
                                            rebound()
                                        } else if (taken) {
                                            flingBy(velocity.y)
                                        }
                                    },
                                ) { focus, pan, direction, zoom, pointers ->
                                    if (mode == GestureMode.UNDECIDED) {
                                        if (frame.dismiss.exiting || transition?.exiting?.invoke() == true) {
                                            mode = GestureMode.PAGER
                                            return@detectZoomAndPan false
                                        }
                                        playback.onInterrupted()
                                        if (frame.dismiss.active) {
                                            mode = GestureMode.DISMISS
                                            frame.dismiss.reanchor(focus)
                                            frame.dismiss.dragging = true
                                        } else if (pointers >= 2 || scale > 1f + ZoomEpsilon) {
                                            mode = GestureMode.ZOOM_PAN
                                        } else {
                                            val moved = clamp(zoomedOffset(offset, 1f, focus) + pan, scale)
                                            val longStripScrolls = abs(direction.y) > abs(direction.x) && moved.y != offset.y
                                            val canPage = currentPageCount > 1
                                            val pagerCanConsumeHorizontal = canPage && (
                                                currentIsPagerScrolling() ||
                                                    (abs(direction.x) > abs(direction.y) * 1.25f &&
                                                        !((currentPageIndex == 0 && direction.x > 0f) ||
                                                            (currentPageIndex == currentPageCount - 1 && direction.x < 0f)))
                                                )
                                            if (longStripScrolls) {
                                                mode = GestureMode.ZOOM_PAN
                                            } else if (pagerCanConsumeHorizontal) {
                                                mode = GestureMode.PAGER
                                                return@detectZoomAndPan false
                                            } else if (currentCanStartDismiss()) {
                                                mode = GestureMode.DISMISS
                                                playback.onInterrupted()
                                                frame.dismiss.startDrag(focus)
                                            } else {
                                                mode = GestureMode.PAGER
                                                return@detectZoomAndPan false
                                            }
                                        }
                                    }

                                    when (mode) {
                                        GestureMode.PAGER -> false
                                        GestureMode.DISMISS -> {
                                            if (pointers == 1) {
                                                frame.dismiss.dragOffset += pan
                                            }
                                            true
                                        }
                                        GestureMode.ZOOM_PAN -> {
                                            val current = scale
                                            val target = (current * zoom).coerceIn(MinZoom, MaxZoom)
                                            val next = if (target < current && current <= 1f) {
                                                current + (target - current) * ReboundResistance
                                            } else {
                                                target
                                            }
                                            val moved = clamp(zoomedOffset(offset, next / current, focus) + pan, next)
                                            if (pointers == 1) {
                                                val across = abs(pan.x) >= abs(pan.y)
                                                val travels = if (across) moved.x != offset.x else moved.y != offset.y
                                                if (!travels) return@detectZoomAndPan false
                                            }
                                            scale = next
                                            offset = moved
                                            true
                                        }
                                        GestureMode.UNDECIDED -> false
                                    }
                                }
                            }
                    } else {
                        Modifier
                    },
                ),
        )
    }
}

@Stable
internal class LivePhotoPlaybackState {
    var holding by mutableStateOf(false)
        private set
    var autoPlaying by mutableStateOf(false)
        private set
    var autoPlayedForVisit by mutableStateOf(false)
        private set
    var holdSession by mutableIntStateOf(0)
        private set

    val isPlaying: Boolean
        get() = holding || autoPlaying

    fun tryAutoPlay(enabled: Boolean): Boolean {
        if (!enabled || autoPlayedForVisit || holding) return false
        autoPlayedForVisit = true
        autoPlaying = true
        return true
    }

    fun onPlaybackEnded() {
        autoPlaying = false
    }

    fun onLongPressStart() {
        autoPlaying = false
        autoPlayedForVisit = true
        holding = true
        holdSession++
    }

    fun onLongPressEnd() {
        holding = false
    }

    fun onInterrupted() {
        holding = false
        autoPlaying = false
    }

    fun onLeftPage() {
        holding = false
        autoPlaying = false
        autoPlayedForVisit = false
    }
}

private suspend fun PointerInputScope.detectLivePress(
    onTap: () -> Unit,
    onDoubleTap: (Offset) -> Unit,
    onPlay: () -> Unit,
    onStop: () -> Unit,
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val slop = viewConfiguration.touchSlop
        var moved = false
        var released = false
        val held = withTimeoutOrNull(LiveHoldMillis) {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id }
                if (change == null || !change.pressed) {
                    released = true
                    break
                }
                if ((change.position - down.position).getDistance() > slop) {
                    moved = true
                    break
                }
            }
        }
        if (released && !moved) {
            val second = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
                awaitFirstDown(requireUnconsumed = false).position
            }
            if (second != null) onDoubleTap(second) else onTap()
            return@awaitEachGesture
        }
        if (held != null) return@awaitEachGesture
        onPlay()
        try {
            while (true) {
                val event = awaitPointerEvent()
                if (event.changes.none { it.pressed }) break
            }
        } finally {
            onStop()
        }
    }
}

private enum class GestureMode {
    UNDECIDED,
    ZOOM_PAN,
    DISMISS,
    PAGER,
}

private suspend fun PointerInputScope.detectZoomAndPan(
    onStart: () -> Unit = {},
    onRelease: (velocity: Velocity, taken: Boolean) -> Unit = { _, _ -> },
    onGesture: (focus: Offset, pan: Offset, direction: Offset, zoom: Float, pointers: Int) -> Boolean,
) {
    awaitEachGesture {
        var zoom = 1f
        var pan = Offset.Zero
        var appliedZoom = 1f
        var appliedPan = Offset.Zero
        var pastTouchSlop = false
        var taken = false
        val tracker = VelocityTracker()
        val touchSlop = viewConfiguration.touchSlop
        val down = awaitFirstDown(requireUnconsumed = false)
        var trackedId = down.id
        tracker.addPointerInputChange(down)
        onStart()
        do {
            val event = awaitPointerEvent()
            val tracked = event.changes.firstOrNull { it.id == trackedId } ?: event.changes.firstOrNull()
            if (tracked != null) {
                if (tracked.id != trackedId) {
                    tracker.resetTracking()
                    trackedId = tracked.id
                }
                tracker.addPointerInputChange(tracked)
            }
            val canceled = event.changes.fastAny { it.isConsumed }
            if (!canceled) {
                val zoomChange = event.calculateZoom()
                val panChange = event.calculatePan()
                var direction = panChange
                zoom *= zoomChange
                pan += panChange
                if (!pastTouchSlop) {
                    val zoomMotion = abs(1f - zoom) * event.calculateCentroidSize(useCurrent = false)
                    if (zoomMotion > touchSlop || pan.getDistance() > touchSlop) {
                        pastTouchSlop = true
                        direction = pan
                    }
                }
                if (pastTouchSlop) {
                    val gestureZoom = if (appliedZoom > 0f) zoom / appliedZoom else zoomChange
                    val gesturePan = pan - appliedPan
                    if (gestureZoom != 1f || gesturePan != Offset.Zero) {
                        val pointers = event.changes.count { it.pressed }
                        val focus = event.calculateCentroid(useCurrent = false)
                        if (onGesture(focus, gesturePan, direction, gestureZoom, pointers)) {
                            appliedZoom = zoom
                            appliedPan = pan
                            taken = true
                            event.changes.fastForEach { change: PointerInputChange ->
                                if (change.positionChanged()) change.consume()
                            }
                        }
                    }
                }
            }
        } while (!canceled && event.changes.fastAny { it.pressed })
        onRelease(tracker.calculateVelocity(), taken)
    }
}

internal data class ZoomExitTransform(
    val scale: Float,
    val offset: Offset,
)

/**
 * 退场时让放大态的缩放与偏移随路由进度回落到静止态，避免放大画面直接缩窗时错位或原地淡出。
 * 长图先按 [longImageScrollFactor] 归位至顶部并恢复 1×，再由外层窗口缩回缩略图；普通图随进度同步回落。
 */
internal fun resolveZoomExitTransform(
    progress: Float,
    scale: Float,
    baseOffset: Offset,
    restPos: Offset,
    isLong: Boolean,
    hasTargetThumb: Boolean,
    needsLongScroll: Boolean,
): ZoomExitTransform {
    val p = progress.coerceIn(0f, 1f)
    if (p >= 1f) return ZoomExitTransform(scale, baseOffset)
    val zoomedNow = abs(scale - 1f) > ZoomEpsilon
    if (isLong) {
        if (!hasTargetThumb || !needsLongScroll) {
            return ZoomExitTransform(scale, baseOffset)
        }
        val tScroll = longImageScrollFactor(1f - p, needsScroll = true)
        val displayScale = if (zoomedNow) lerp(scale, 1f, tScroll) else scale
        val displayOffset = Offset(
            lerp(baseOffset.x, restPos.x, tScroll),
            lerp(baseOffset.y, restPos.y, tScroll),
        )
        return ZoomExitTransform(displayScale, displayOffset)
    }
    if (!zoomedNow) return ZoomExitTransform(scale, baseOffset)
    val displayScale = lerp(1f, scale, p)
    val displayOffset = Offset(
        lerp(restPos.x, baseOffset.x, p),
        lerp(restPos.y, baseOffset.y, p),
    )
    return ZoomExitTransform(displayScale, displayOffset)
}

internal fun longImageScrollFactor(exitProgress: Float, needsScroll: Boolean): Float {
    if (!needsScroll) return 1f
    return (exitProgress / LongImageScrollEnd).coerceIn(0f, 1f)
}

internal fun longImageShrinkFactor(exitProgress: Float, needsScroll: Boolean): Float {
    if (!needsScroll) return exitProgress.coerceIn(0f, 1f)
    return ((exitProgress - LongImageShrinkStart) / (1f - LongImageShrinkStart)).coerceIn(0f, 1f)
}

internal fun resolveDismissExitMillis(startBgAlpha: Float, needsLongScroll: Boolean): Int =
    if (needsLongScroll) {
        460
    } else {
        (340f * startBgAlpha.coerceIn(0.78f, 1f)).roundToInt()
    }

internal fun computeDismissExitBgAlpha(startBgAlpha: Float, exitProgress: Float): Float {
    val fade = (exitProgress / 0.85f).coerceIn(0f, 1f)
    return (startBgAlpha * (1f - fade)).coerceIn(0f, 1f)
}

internal fun computeDismissExitVelocityOffset(
    velocity: Offset,
    exitMillis: Int,
    maxSpanPx: Float,
): Offset {
    val speed = velocity.getDistance()
    if (!speed.isFinite() || speed <= 1f || exitMillis <= 0 || maxSpanPx <= 0f) return Offset.Zero
    val raw = velocity * (exitMillis / 1000f * 0.24f)
    val maxOffset = maxSpanPx * 0.16f
    val dist = raw.getDistance()
    return if (dist > maxOffset && dist > 0f) raw * (maxOffset / dist) else raw
}

internal fun computeDismissExitTranslation(
    start: Offset,
    target: Offset,
    shrink: Float,
    velocityOffset: Offset = Offset.Zero,
): Offset {
    val t = shrink.coerceIn(0f, 1f)
    val inertiaWeight = 4f * t * (1f - t) * (1f - t)
    return Offset(
        lerp(start.x, target.x, t) + velocityOffset.x * inertiaWeight,
        lerp(start.y, target.y, t) + velocityOffset.y * inertiaWeight,
    )
}

@Stable
private class DragDismissState {
    var active by mutableStateOf(false)
    var returning by mutableStateOf(false)
    var dragging by mutableStateOf(false)
    var exiting by mutableStateOf(false)
    var dragOffset by mutableStateOf(Offset.Zero)
    var pivot by mutableStateOf(Offset.Zero)
    var boxSize by mutableStateOf(IntSize.Zero)

    var exitProgress by mutableFloatStateOf(0f)
    var exitStartBgAlpha by mutableFloatStateOf(1f)
    var exitStartScale by mutableFloatStateOf(1f)
    var exitStartTranslation by mutableStateOf(Offset.Zero)
    var exitTargetTranslation by mutableStateOf(Offset.Zero)
    var exitVelocityOffset by mutableStateOf(Offset.Zero)
    var exitHasThumb by mutableStateOf(false)
    var exitThumb: ThumbBounds? by mutableStateOf(null)
    var exitAspect: Float? by mutableStateOf(null)
    var exitStartImageOffset by mutableStateOf(Offset.Zero)
    var exitTargetImageOffset by mutableStateOf(Offset.Zero)
    var pendingImageOffset by mutableStateOf(Offset.Zero)
    var exitFlyTarget by mutableStateOf(Offset.Zero)
    var animJob: Job? = null

    private fun refSpan(): Float =
        minOf(boxSize.width, boxSize.height).toFloat().coerceAtLeast(1f)

    fun currentScale(): Float {
        val d = dragOffset.getDistance()
        val scaleRange = refSpan() * 0.9f
        val t = DragScaleEasing.transform((d / scaleRange).coerceIn(0f, 1f))
        return lerp(1f, DragMinScale, t)
    }

    fun currentBgAlpha(): Float {
        val d = dragOffset.getDistance()
        val alphaRange = refSpan() * 0.75f
        return (1f - d / alphaRange).coerceIn(0f, 1f)
    }

    fun currentExitBgAlpha(): Float = computeDismissExitBgAlpha(exitStartBgAlpha, exitProgress)

    fun currentTranslation(): Offset {
        val s = currentScale()
        return dragOffset + pivot * (1f - s)
    }

    fun startDrag(focus: Offset) {
        animJob?.cancel()
        val wasActive = active || returning
        val curScale = if (wasActive) currentScale() else 1f
        val curTrans = if (wasActive) currentTranslation() else Offset.Zero
        exitProgress = 0f
        exitStartBgAlpha = 1f
        exitVelocityOffset = Offset.Zero
        exitHasThumb = false
        exitThumb = null
        exitStartImageOffset = Offset.Zero
        exitTargetImageOffset = Offset.Zero
        val newPivot = focus - Offset(boxSize.width / 2f, boxSize.height / 2f)
        pivot = newPivot
        dragOffset = if (wasActive) curTrans - newPivot * (1f - curScale) else Offset.Zero
        returning = false
        active = true
        dragging = true
    }

    fun reanchor(focus: Offset) {
        val curScale = currentScale()
        val curTrans = currentTranslation()
        val newPivot = focus - Offset(boxSize.width / 2f, boxSize.height / 2f)
        pivot = newPivot
        dragOffset = curTrans - newPivot * (1f - curScale)
    }

    fun cancelActive() {
        animJob?.cancel()
        dragging = false
        active = false
        returning = false
        dragOffset = Offset.Zero
        exitProgress = 0f
        exitStartBgAlpha = 1f
        exitVelocityOffset = Offset.Zero
        exitHasThumb = false
        exitThumb = null
        exitStartImageOffset = Offset.Zero
        exitTargetImageOffset = Offset.Zero
        pendingImageOffset = Offset.Zero
    }
}

internal fun clampDismissReturnVelocity(velocity: Offset, start: Offset): Offset {
    val distance = start.getDistance()
    if (distance <= 0.01f) return Offset.Zero
    val speed = velocity.getDistance()
    if (speed <= 0f) return Offset.Zero
    val maxSpeed = 22f * distance + 120f
    return if (speed > maxSpeed) velocity * (maxSpeed / speed) else velocity
}

private fun handleDismissRelease(
    velocity: Velocity,
    dismiss: DragDismissState,
    frame: ViewerFrame,
    origins: ImageOrigins,
    url: String?,
    density: Float,
    scope: CoroutineScope,
    startImageOffset: Offset = Offset.Zero,
    onPopImmediate: () -> Unit,
) {
    if (dismiss.exiting) return
    dismiss.dragging = false
    val dragPos = dismiss.dragOffset
    val dist = dragPos.getDistance()
    val vel = Offset(velocity.x, velocity.y)
    val speed = vel.getDistance()

    val flingThreshold = 200f * density
    val distanceThreshold = 80f * density
    val backGuard = 36f * density
    val backFlingThreshold = 320f * density
    val dot = dragPos.x * vel.x + dragPos.y * vel.y
    val isFlingBack = dist > backGuard && speed >= backFlingThreshold && dot < -0.6f * dist * speed
    val shouldDismiss = !isFlingBack && (speed >= flingThreshold || dist >= distanceThreshold)

    if (!shouldDismiss) {
        dismiss.animJob?.cancel()
        dismiss.dragging = false
        dismiss.active = false
        dismiss.returning = true
        val startOffset = dismiss.dragOffset
        val returnVelocity = clampDismissReturnVelocity(vel, startOffset)
        dismiss.animJob = scope.launch {
            animate(
                typeConverter = Offset.VectorConverter,
                initialValue = startOffset,
                targetValue = Offset.Zero,
                initialVelocity = returnVelocity,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = 560f,
                    visibilityThreshold = Offset(0.25f, 0.25f),
                ),
            ) { value, _ ->
                dismiss.dragOffset = value
            }
            dismiss.dragOffset = Offset.Zero
            dismiss.pivot = Offset.Zero
            dismiss.pendingImageOffset = Offset.Zero
            dismiss.returning = false
        }
        return
    }

    dismiss.animJob?.cancel()
    val startScale = dismiss.currentScale()
    val startTranslation = dismiss.currentTranslation()
    val startBgAlpha = dismiss.currentBgAlpha()

    val host = frame.host
    val live = if (url != null && host != null) {
        origins.boundsOf(url, host, density)?.also { frame.thumbs[url] = it }
    } else {
        null
    }
    val thumb = live ?: url?.let { frame.thumbs[it] }
    val aspect = url?.let { frame.aspects[it] ?: thumb?.aspect }

    val w = dismiss.boxSize.width.toFloat()
    val h = dismiss.boxSize.height.toFloat()
    val effectiveAspect = aspect ?: thumb?.rect?.let { if (it.height > 0f) it.width / it.height else null }
    val rest = if (w > 0f && h > 0f && effectiveAspect != null) restSize(w, h, effectiveAspect) else null
    val longImage = rest != null && rest.height > h + 0.5f
    val hasThumb = thumb != null && rest != null
    val targetImageOffset = if (longImage) Offset(0f, ((rest.height - h) / 2f).coerceAtLeast(0f)) else Offset.Zero
    val needsLongScroll = longImage && (startImageOffset - targetImageOffset).getDistance() > LongImageScrollEpsilon

    val exitMillis = if (hasThumb) {
        resolveDismissExitMillis(startBgAlpha = startBgAlpha, needsLongScroll = needsLongScroll)
    } else {
        240
    }
    // 在置位 exiting 前同步写入全部起始与目标参数，保证释放首帧即按统一曲线渲染，不闪黑幕也不二次重组。
    dismiss.exitProgress = 0f
    dismiss.exitStartBgAlpha = startBgAlpha
    dismiss.exitStartScale = startScale
    dismiss.exitStartTranslation = startTranslation
    dismiss.exitStartImageOffset = if (longImage) startImageOffset else Offset.Zero
    dismiss.exitTargetImageOffset = targetImageOffset
    if (hasThumb) {
        val source = thumb.rect
        val spanPx = minOf(w, h).coerceAtLeast(1f)
        dismiss.exitThumb = thumb
        dismiss.exitAspect = effectiveAspect
        dismiss.exitTargetTranslation = Offset(source.center.x - w / 2f, source.center.y - h / 2f)
        dismiss.exitVelocityOffset = computeDismissExitVelocityOffset(
            velocity = vel,
            exitMillis = exitMillis,
            maxSpanPx = spanPx,
        )
        dismiss.exitHasThumb = true
    } else {
        origins.viewing = null
        val dir = when {
            speed >= flingThreshold && speed > 0f -> vel / speed
            dist > 1f -> dragPos / dist
            else -> Offset(0f, 1f)
        }
        val flyDistance = minOf(w, h).coerceAtLeast(1f) * 0.42f
        dismiss.exitThumb = null
        dismiss.exitAspect = null
        dismiss.exitVelocityOffset = Offset.Zero
        dismiss.exitHasThumb = false
        dismiss.exitFlyTarget = startTranslation + dir * flyDistance
    }
    dismiss.exiting = true

    val exitEasing = if (hasThumb) ExpandEasing else CubicBezierEasing(0.2f, 0f, 0f, 1f)
    dismiss.animJob = scope.launch {
        animate(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = tween(exitMillis, easing = exitEasing),
        ) { value, _ ->
            dismiss.exitProgress = value
        }
        dismiss.exitProgress = 1f
        onPopImmediate()
    }
}

private fun GraphicsLayerScope.applyDismissDrag(d: DragDismissState) {
    val scale = d.currentScale()
    val trans = d.currentTranslation()
    alpha = 1f
    transformOrigin = TransformOrigin.Center
    scaleX = scale
    scaleY = scale
    translationX = trans.x
    translationY = trans.y
    shape = RectangleShape
    clip = true
}

private fun GraphicsLayerScope.applyDismissExit(d: DragDismissState, squircleEnabled: Boolean) {
    val p = d.exitProgress
    if (!d.exitHasThumb || size.width <= 0f || size.height <= 0f) {
        val curScale = lerp(d.exitStartScale, d.exitStartScale * 0.78f, p)
        alpha = (1f - p).coerceIn(0f, 1f)
        transformOrigin = TransformOrigin.Center
        scaleX = curScale
        scaleY = curScale
        translationX = lerp(d.exitStartTranslation.x, d.exitFlyTarget.x, p)
        translationY = lerp(d.exitStartTranslation.y, d.exitFlyTarget.y, p)
        shape = RectangleShape
        clip = false
        return
    }
    val thumb = d.exitThumb!!
    val source = thumb.rect
    val rest = (d.exitAspect ?: (source.width / source.height)).let {
        restSize(size.width, size.height, it)
    }
    val needsScroll = rest.height > size.height + 0.5f &&
        (d.exitStartImageOffset - d.exitTargetImageOffset).getDistance() > LongImageScrollEpsilon
    val shrink = longImageShrinkFactor(p, needsScroll = needsScroll)
    val trans = computeDismissExitTranslation(
        start = d.exitStartTranslation,
        target = d.exitTargetTranslation,
        shrink = shrink,
        velocityOffset = d.exitVelocityOffset,
    )
    applyThumbReturnFrame(
        source = source,
        cornerRadius = thumb.cornerRadius,
        rest = rest,
        startScale = d.exitStartScale,
        trans = trans,
        shrink = shrink,
        squircleEnabled = squircleEnabled,
    )
}

@Stable
private class ViewerFrame {
    var host: LayoutCoordinates? = null
    var zoomed by mutableStateOf(false)
    val dismiss = DragDismissState()
    val aspects = mutableStateMapOf<String, Float>()
    val thumbs = HashMap<String, ThumbBounds>()
}

private fun GraphicsLayerScope.settle() {
    alpha = 1f
    scaleX = 1f
    scaleY = 1f
    translationX = 0f
    translationY = 0f
    shape = RectangleShape
    clip = false
}

private fun GraphicsLayerScope.openFrame(
    progress: Float,
    thumb: ThumbBounds?,
    aspect: Float?,
    needsScroll: Boolean = false,
    squircleEnabled: Boolean = true,
) {
    if (size.width <= 0f || size.height <= 0f) {
        settle()
        return
    }
    val source = thumb?.rect
    val rest = (aspect ?: source?.let { it.width / it.height })
        ?.let { restSize(size.width, size.height, it) }
    if (source == null || rest == null) {
        settle()
        alpha = progress
        scaleX = lerp(0.92f, 1f, progress)
        scaleY = scaleX
        return
    }
    val shrink = longImageShrinkFactor(1f - progress, needsScroll = needsScroll)
    val trans = Offset(
        lerp(0f, source.center.x - size.width / 2f, shrink),
        lerp(0f, source.center.y - size.height / 2f, shrink),
    )
    applyThumbReturnFrame(
        source = source,
        cornerRadius = thumb.cornerRadius,
        rest = rest,
        startScale = 1f,
        trans = trans,
        shrink = shrink,
        squircleEnabled = squircleEnabled,
    )
}

private fun GraphicsLayerScope.applyThumbReturnFrame(
    source: Rect,
    cornerRadius: Float,
    rest: ComposeSize,
    startScale: Float,
    trans: Offset,
    shrink: Float,
    squircleEnabled: Boolean,
) {
    val cover = max(source.width / rest.width, source.height / rest.height)
    val curScale = lerp(startScale, cover, shrink).coerceAtLeast(0.001f)
    val destW = lerp(size.width * startScale, source.width, shrink)
    val destH = lerp(size.height * startScale, source.height, shrink)
    val radius = lerp(0f, cornerRadius, shrink) / curScale
    alpha = 1f
    if (rest.height > size.height + 0.5f) {
        val destLeft = size.width / 2f + trans.x - destW / 2f
        val destTop = size.height / 2f + trans.y - destH / 2f
        val winW = destW / curScale
        val winH = destH / curScale
        val winLeft = (size.width - winW) / 2f
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = curScale
        scaleY = curScale
        translationX = destLeft - curScale * winLeft
        translationY = destTop
        shape = TopWindow(winLeft, winW, winH, radius, squircleEnabled)
    } else {
        transformOrigin = TransformOrigin.Center
        scaleX = curScale
        scaleY = curScale
        translationX = trans.x
        translationY = trans.y
        shape = CenteredWindow(
            width = destW / curScale,
            height = destH / curScale,
            radius = radius,
            squircleEnabled = squircleEnabled,
        )
    }
    clip = true
}

private class TopWindow(
    private val left: Float,
    private val width: Float,
    private val height: Float,
    private val radius: Float,
    private val squircleEnabled: Boolean,
) : Shape {
    override fun createOutline(
        size: ComposeSize,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline = squircleWindowOutline(left = left, top = 0f, width = width, height = height, radius = radius, squircleEnabled = squircleEnabled)
}

private class CenteredWindow(
    private val width: Float,
    private val height: Float,
    private val radius: Float,
    private val squircleEnabled: Boolean,
) : Shape {
    override fun createOutline(
        size: ComposeSize,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val left = (size.width - width) / 2f
        val top = (size.height - height) / 2f
        return squircleWindowOutline(left = left, top = top, width = width, height = height, radius = radius, squircleEnabled = squircleEnabled)
    }
}

private fun squircleWindowOutline(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    radius: Float,
    squircleEnabled: Boolean,
): Outline {
    val w = width.coerceAtLeast(0f)
    val h = height.coerceAtLeast(0f)
    if (w <= 0f || h <= 0f) return Outline.Rectangle(Rect.Zero)
    if (radius <= 0.5f) return Outline.Rectangle(Rect(left, top, left + w, top + h))
    // C7: 看图退回缩略图使用连续曲率圆角，与九宫格缩略图 Squircle 形状无缝衔接。
    val path = Path().apply {
        addSquircleRect(
            width = w,
            height = h,
            cornerRadius = radius,
            squircleEnabled = squircleEnabled,
            capsuleCircleBlend = true,
            weight = SquircleDefaults.Weight,
        )
        if (left != 0f || top != 0f) {
            translate(Offset(left, top))
        }
    }
    return Outline.Generic(path)
}

private fun fitSize(boxWidth: Float, boxHeight: Float, aspect: Float): ComposeSize =
    if (aspect > boxWidth / boxHeight) {
        ComposeSize(boxWidth, boxWidth / aspect)
    } else {
        ComposeSize(boxHeight * aspect, boxHeight)
    }

private fun restSize(boxWidth: Float, boxHeight: Float, aspect: Float): ComposeSize =
    if (aspect < LongImageAspect) ComposeSize(boxWidth, boxWidth / aspect) else fitSize(boxWidth, boxHeight, aspect)

@Composable
fun VideoScreen(
    nav: NavState,
    url: String,
    title: String,
    isLive: Boolean = false,
    fid: String = "",
    statusId: String = "",
    cover: String = "",
) {
    val scope = rememberCoroutineScope()
    val floatingController = LocalFloatingVideoController.current
    val feedAutoPlay = LocalFeedVideoAutoPlay.current
    val density = LocalDensity.current.density
    val liveRequested = remember(url, isLive) {
        isLive || (!isDirectVideoStream(url) && !isM3u8Stream(url) && isWeiboLiveLink(url))
    }
    val browserFallbackUrl = remember(url) {
        val unwrapped = unwrapWeiboLink(url)
        resolveWeiboLink(unwrapped) ?: unwrapped
    }

    val feedHandoffEnabled = App.settings.feedVideoSeamlessHandoff

    var resolved by remember(url, liveRequested, fid, statusId) {
        val floatingMatch = floatingController.peekMatching(url)
        val feedHandoff = if (floatingMatch == null && feedHandoffEnabled) {
            feedAutoPlay?.peekHandoff(url, fid, statusId)
        } else {
            null
        }
        mutableStateOf<ResolvedVideo?>(
            when {
                floatingMatch != null -> ResolvedVideo.DirectStream(
                    url = floatingMatch.request.streamUrl,
                    fallbackUrl = floatingMatch.request.fallbackStreamUrl,
                    referer = floatingMatch.request.referer,
                    title = floatingMatch.request.title,
                    isLive = floatingMatch.request.isLive,
                )
                feedHandoff != null -> ResolvedVideo.DirectStream(
                    url = feedHandoff.streamUrl,
                    fallbackUrl = feedHandoff.fallbackUrl,
                    referer = feedHandoff.referer,
                    title = feedHandoff.title,
                    isLive = false,
                    qualityOptions = feedHandoff.qualityOptions,
                )
                !liveRequested &&
                    isDirectVideoStream(url) &&
                    !isM3u8Stream(url) &&
                    !url.contains("live.video.weibocdn.com", ignoreCase = true) &&
                    !shouldRefreshDirectStreamBeforePlay(url, fid, statusId, false) -> {
                    ResolvedVideo.DirectStream(url, referer = defaultRefererFor(url), isLive = false)
                }
                else -> null
            },
        )
    }

    LaunchedEffect(url, liveRequested, fid, statusId) {
        if (resolved == null) {
            resolved = resolvePlayableVideo(url, isLive = liveRequested, fid = fid, statusId = statusId)
        }
    }

    when (val state = resolved) {
        null -> {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text("正在解析视频…", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
                }
            }
        }
        is ResolvedVideo.WebPage -> {
            PlatformWebVideoPlayer(
                nav = nav,
                pageUrl = state.url,
                title = state.title.ifBlank { title.ifBlank { "视频" } },
                onDownload = { mediaUrl ->
                    scope.launch {
                        App.toast("正在下载视频…")
                        downloadVideoToGallery(App.context, mediaUrl, referer = state.url)
                            .onSuccess { App.toast("视频已保存到相册") }
                            .onFailure { App.toast(it.message ?: "视频保存失败") }
                    }
                },
                onFlash = { msg -> App.toast(msg) },
            )
        }
        is ResolvedVideo.LiveUnavailable -> {
            Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Text(state.message, color = Color.White, fontSize = 16.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(text = "返回", onClick = { nav.pop() })
                        if (state.webUrl.isNotBlank()) {
                            TextButton(text = "网页打开", onClick = { openExternalUrl(state.webUrl) })
                        }
                    }
                }
            }
        }
        is ResolvedVideo.DirectStream -> {
            val haptic = LocalHapticFeedback.current
            var currentStream by remember(state) { mutableStateOf(state) }
            var handedOffToFloating by remember { mutableStateOf(false) }
            val existingFloating = remember(url) { floatingController.takeMatching(url) }
            val existingFeedHandoff = remember(url, fid, statusId, existingFloating) {
                if (existingFloating == null && feedHandoffEnabled) {
                    feedAutoPlay?.takeHandoff(url, fid, statusId)
                } else {
                    null
                }
            }
            val player = remember(existingFloating, existingFeedHandoff) {
                existingFloating?.player ?: existingFeedHandoff?.player ?: PlatformVideoPlayer()
            }
            var controlsVisible by remember { mutableStateOf(initialMediaChromeVisible(App.settings.mediaTopBarHideByDefault)) }
            var controlsInteractionTick by remember { mutableIntStateOf(0) }
            // 播放器默认跟随重力感应横竖屏；点旋转按钮则锁定到指定方向。
            var orientationOverride by remember { mutableStateOf<PlatformOrientation?>(null) }
            val screenConfig = LocalScreenConfig.current
            val isLandscapeView = screenConfig.isLandscape
            val rotateControlsWithLandscape = App.settings.videoRotateControlsOnLandscape
            LaunchedEffect(rotateControlsWithLandscape) {
                setVideoRotateControlsBridge(rotateControlsWithLandscape)
            }
            val portraitChromeInsets = rememberVideoChromeInsets(
                screenWidthDp = minOf(screenConfig.screenWidth.value, screenConfig.screenHeight.value),
                screenHeightDp = maxOf(screenConfig.screenWidth.value, screenConfig.screenHeight.value),
                isLandscape = false,
            )
            val landscapeChromeInsets = rememberVideoChromeInsets(
                screenWidthDp = maxOf(screenConfig.screenWidth.value, screenConfig.screenHeight.value),
                screenHeightDp = minOf(screenConfig.screenWidth.value, screenConfig.screenHeight.value),
                isLandscape = true,
            )
            var speed by remember(player) { mutableFloatStateOf(existingFloating?.request?.playbackSpeed ?: 1f) }
            var speedMenu by remember { mutableStateOf(false) }
            var qualityMenu by remember { mutableStateOf(false) }
            var moreMenu by remember { mutableStateOf(false) }
            var userPickedQuality by remember(url) { mutableStateOf(false) }
            var pendingStartPositionMs by remember(url) { mutableLongStateOf(0L) }
            var pendingAutoPlay by remember(url) { mutableStateOf(true) }
            var resumedExistingPlayerPending by remember(existingFloating, existingFeedHandoff) {
                mutableStateOf(existingFloating != null || existingFeedHandoff != null)
            }
            val resumedFromFeedHandoff = existingFeedHandoff != null
            var longPressSpeedActive by remember { mutableStateOf(false) }
            var longPressSpeedLocked by remember { mutableStateOf(false) }
            var scrubbing by remember { mutableStateOf(false) }
            var scrubMs by remember { mutableLongStateOf(0L) }
            var errorRefreshCount by remember { mutableIntStateOf(0) }
            var hudText by remember { mutableStateOf("") }
            var hudAdjust by remember { mutableStateOf<Pair<VideoHudKind, Int>?>(null) }
            var hudJob by remember { mutableStateOf<Job?>(null) }
            var centerGestureSnapshot by remember { mutableStateOf(VideoCenterGestureSnapshot()) }
            var centerGestureAnchorYPx by remember { mutableFloatStateOf(0f) }
            var centerGestureDismissJob by remember { mutableStateOf<Job?>(null) }
            var downloading by remember { mutableStateOf(false) }
            val liveMode = currentStream.isLive
            val currentLiveMode by rememberUpdatedState(liveMode)
            val centerSwipeEnabled = App.settings.videoCenterSwipeActions
            val currentCenterSwipeEnabled by rememberUpdatedState(centerSwipeEnabled)
            val currentDisableDoubleTapSeek by rememberUpdatedState(App.settings.videoDisableDoubleTapSeek)
            val hideSeekButtons = App.settings.videoHideSeekButtons
            val disableAutoRotate = App.settings.videoDisableAutoRotate
            val currentGestureHapticEnabled by rememberUpdatedState(App.settings.videoGestureHaptic)
            val effectivePlaybackSpeed = if (liveMode) {
                1f
            } else if (longPressSpeedActive || longPressSpeedLocked) {
                3f
            } else {
                speed
            }

            fun flash(message: String) {
                hudJob?.cancel()
                hudAdjust = null
                hudText = message
                hudJob = scope.launch {
                    delay(1400L)
                    if (hudText == message) hudText = ""
                }
            }

            fun seekBy(deltaMs: Long) {
                if (currentLiveMode) return
                val dur = player.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                val target = (player.currentPositionMs + deltaMs).coerceIn(0L, dur)
                player.seekTo(target)
                flash(if (deltaMs < 0L) "快退 5 秒" else "快进 5 秒")
            }

            fun togglePlayPause() {
                if (currentLiveMode) return
                if (player.isPlaying) {
                    player.pause()
                    flash("已暂停")
                } else {
                    if (player.isEnded) player.seekTo(0L)
                    player.play()
                    flash("继续播放")
                }
            }

            LaunchedEffect(player, currentStream.title, title, liveMode, cover) {
                player.configureSystemMedia(
                    title = currentStream.title.ifBlank { title },
                    isLive = liveMode,
                    enabled = true,
                    artist = "",
                    artworkUrl = cover,
                )
            }

            fun currentVideoAspectRatio(): Float =
                if (player.videoWidth > 0 && player.videoHeight > 0) {
                    player.videoWidth.toFloat() / player.videoHeight.toFloat()
                } else {
                    16f / 9f
                }

            val fullscreenSession = remember(player, currentStream.url, currentStream.title, liveMode, cover) {
                FloatingVideoSession(
                    request = FloatingVideoRequest(
                        rawUrl = url,
                        streamUrl = currentStream.url,
                        fallbackStreamUrl = currentStream.fallbackUrl,
                        referer = currentStream.referer,
                        title = currentStream.title.ifBlank { title },
                        isLive = liveMode,
                        fid = fid,
                        statusId = statusId,
                        playbackSpeed = speed,
                        cover = cover,
                    ),
                    player = player,
                    initialAspectRatio = currentVideoAspectRatio(),
                )
            }

            LaunchedEffect(
                fullscreenSession,
                player.isPlaying,
                player.isBuffering,
                player.videoWidth,
                player.videoHeight,
            ) {
                fullscreenSession.isPlaying = player.isPlaying
                fullscreenSession.isBuffering = player.isBuffering
                fullscreenSession.aspectRatio = clampPipAspectRatio(currentVideoAspectRatio())
            }

            DisposableEffect(player, fullscreenSession, floatingController) {
                floatingController.fullscreenSession = fullscreenSession
                player.setSystemPipStateListener { active ->
                    floatingController.systemPipActive = active
                }
                onDispose {
                    if (floatingController.fullscreenSession === fullscreenSession) {
                        floatingController.fullscreenSession = null
                    }
                    if (!handedOffToFloating && !player.isSystemPipActive) {
                        floatingController.systemPipActive = false
                    }
                    if (!handedOffToFloating) {
                        player.setSystemPipStateListener(null)
                    }
                }
            }

            // C15: 后台补齐直链视频的清晰度菜单；「自动」模式延续当前流不中断，固定清晰度需要切画质时按当前进度无缝切换并提示。
            LaunchedEffect(Unit) {
                if (currentStream.qualityOptions.size > 1) return@LaunchedEffect
                val snapshotUrl = currentStream.url
                val enriched = enrichDirectStreamQuality(currentStream, fid, statusId)
                    ?: return@LaunchedEffect
                if (currentStream.url != snapshotUrl) return@LaunchedEffect
                if (currentStream.qualityOptions.size > 1) return@LaunchedEffect
                val isWifi = platformNetworkType().equals("wifi", ignoreCase = true)
                val decision = resolveEnrichedDirectStreamUpdate(
                    current = currentStream,
                    enriched = enriched,
                    preference = App.settings.videoDefaultQuality,
                    isWifi = isWifi,
                    allowAutoSwitch = existingFloating == null && !userPickedQuality,
                )
                if (decision.switched) {
                    pendingStartPositionMs = player.currentPositionMs.coerceAtLeast(0L)
                    pendingAutoPlay = player.isPlaying || player.isBuffering
                    currentStream = decision.stream
                    decision.switchedLabel?.let { label -> flash("已切换至$label") }
                } else {
                    currentStream = decision.stream
                }
            }

            LaunchedEffect(player, effectivePlaybackSpeed) {
                player.setSpeed(effectivePlaybackSpeed)
            }

            LaunchedEffect(player, liveMode, App.settings.videoCompleteAction) {
                player.setLooping(shouldLoopVideoOnComplete(liveMode, App.settings.videoCompleteAction))
            }

            LaunchedEffect(currentStream.url) {
                if (resumedExistingPlayerPending) {
                    resumedExistingPlayerPending = false
                    if (resumedFromFeedHandoff) {
                        player.setMuted(false)
                        player.setLooping(shouldLoopVideoOnComplete(liveMode, App.settings.videoCompleteAction))
                        if (!player.isPlaying && !player.isEnded) {
                            player.play()
                        }
                    }
                    return@LaunchedEffect
                }
                val startPos = pendingStartPositionMs
                val autoPlay = pendingAutoPlay
                pendingStartPositionMs = 0L
                pendingAutoPlay = true
                val headers = videoRequestHeaders(
                    url = currentStream.url,
                    referer = currentStream.referer,
                    cookie = if (App.isRepoReady()) runCatching { App.repo.desktopCookieOrNull() ?: App.repo.cookie() }.getOrNull() else null,
                )
                player.setMedia(
                    url = currentStream.url,
                    headers = headers,
                    looping = shouldLoopVideoOnComplete(liveMode, App.settings.videoCompleteAction),
                    muted = false,
                    autoPlay = autoPlay,
                    mimeTypeHint = currentStream.mimeTypeHint,
                    startPositionMs = startPos,
                )
            }

            LaunchedEffect(player.errorMessage) {
                val err = player.errorMessage ?: return@LaunchedEffect
                if (currentStream.fallbackUrl.isNotBlank() && currentStream.fallbackUrl != currentStream.url) {
                    currentStream = currentStream.copy(url = currentStream.fallbackUrl, fallbackUrl = "")
                } else if (shouldAttemptStreamRefreshOnError(errorRefreshCount, fid, statusId, currentStream.isLive)) {
                    errorRefreshCount++
                    val refreshed = refreshPlayableVideo(url, fid, statusId, currentStream.isLive)
                    if (refreshed is ResolvedVideo.DirectStream && refreshed.url != currentStream.url) {
                        currentStream = refreshed
                    }
                } else {
                    flash(err)
                }
            }

            val videoTransition = LocalRouteTransition.current
            val stageScope = rememberCoroutineScope()
            VideoWindowRotationEffect()
            val appOrientation = resolveAppOrientation(
                allowLandscape = App.settings.allowLandscape,
                foldableMode = App.settings.foldableMode,
                isLargeDisplay = screenConfig.isLargeDisplay,
            )
            val seamlessStage = shouldUseVideoSeamlessStage(
                supportsAppDrivenSeamlessRotation = supportsAppDrivenSeamlessRotation,
                isLargeDisplay = screenConfig.isLargeDisplay,
            )
            var hasModifiedOrientation by remember { mutableStateOf(false) }
            var exitingVideo by remember { mutableStateOf(false) }
            val isExitingVideo = exitingVideo || videoTransition?.exiting?.invoke() == true
            fun restoreAppOrientation() {
                if (!hasModifiedOrientation) return
                hasModifiedOrientation = false
                setScreenOrientation(
                    resolveAppOrientation(
                        allowLandscape = App.settings.allowLandscape,
                        foldableMode = App.settings.foldableMode,
                        isLargeDisplay = screenConfig.isLargeDisplay,
                    ),
                )
            }

            LaunchedEffect(player.isEnded, player.hasRenderedFirstFrame, App.settings.videoCompleteAction) {
                if (!player.isEnded) return@LaunchedEffect
                val action = App.settings.videoCompleteAction
                if (shouldAutoCloseVideoOnComplete(currentStream.isLive, action, player.hasRenderedFirstFrame)) {
                    exitingVideo = true
                    restoreAppOrientation()
                    nav.pop()
                } else if (!currentStream.isLive && action == VideoCompleteAction.None) {
                    controlsVisible = true
                }
            }

            LaunchedEffect(player.isPlaying, player.isBuffering) {
                keepScreenOn(shouldKeepVideoScreenOn(player.isPlaying, player.isBuffering))
            }

            LaunchedEffect(isLandscapeView) {
                if (isLandscapeView) moreMenu = false
            }

            LaunchedEffect(controlsVisible, controlsInteractionTick, player.isPlaying, speedMenu, qualityMenu, moreMenu, scrubbing) {
                if (shouldAutoHideVideoControls(App.settings.autoHideFloatingBars, controlsVisible, player.isPlaying, scrubbing) && !speedMenu && !qualityMenu && !moreMenu) {
                    delay(3000L)
                    controlsVisible = false
                }
            }
            // 播放器单独跟随重力感应自动横竖屏，不受「允许横屏」设置与系统自动旋转开关限制；
            // 点旋转按钮时锁定到指定方向，直到再次切换或退出播放器。
            // 竖屏内容只按竖屏播放；只有画面本身是宽比高大的视频才允许重力感应横屏。
            // 大屏/平板未手动覆盖时保持当前/应用级方向，居中缩放显示，不强转竖屏。
            var rememberedWideVideo by remember(url, fid, statusId) { mutableStateOf(false) }
            val isVideoSizeKnown = player.videoWidth > 0 && player.videoHeight > 0
            val isWideVideo = resolveWideVideoState(
                rememberedWide = rememberedWideVideo,
                videoWidth = player.videoWidth,
                videoHeight = player.videoHeight,
            )
            SideEffect {
                if (isWideVideo && !rememberedWideVideo) {
                    rememberedWideVideo = true
                }
            }
            val deferPortraitLock = shouldDeferPortraitLockForUnknownSize(
                isVideoSizeKnown = isVideoSizeKnown,
                orientationOverride = orientationOverride,
                disableAutoRotate = disableAutoRotate,
                isLandscapeView = isLandscapeView,
            )
            val currentIsLandscape by rememberUpdatedState(isLandscapeView)
            // C1, C2: 触发横竖屏切换时直接收起播放控件，避免旋转完成后横屏再弹出一遍遮挡画面。
            var lastControlsOrientationTarget by remember { mutableStateOf<Boolean?>(null) }
            val liveWindowSide = rememberLiveWindowLandscapeSide()
            val currentLiveWindowSide by rememberUpdatedState(liveWindowSide)
            val lockedLandscapeSide = lockedLandscapeSideForOrientation(orientationOverride)
            val sensorTiltSide = rememberDeviceOrientationSide(
                enabled = shouldEnableVideoTiltSensor(
                    isLargeDisplay = screenConfig.isLargeDisplay,
                    isWideVideo = isWideVideo,
                    orientationOverride = orientationOverride,
                    isLandscapeView = isLandscapeView,
                    seamlessStage = seamlessStage,
                    prefersExplicitTiltOrientation = prefersExplicitTiltOrientation,
                    disableAutoRotate = disableAutoRotate,
                    isExiting = isExitingVideo,
                ),
                requireMatchedSideBeforeFlip = isLandscapeView &&
                    orientationOverride != null &&
                    orientationOverride != PlatformOrientation.Portrait,
                lockedLandscapeSide = lockedLandscapeSide,
            )
            LaunchedEffect(sensorTiltSide, isLandscapeView, screenConfig.isLargeDisplay, disableAutoRotate, isExitingVideo) {
                if (isExitingVideo) return@LaunchedEffect
                if (!screenConfig.isLargeDisplay &&
                    !disableAutoRotate &&
                    isLandscapeView &&
                    orientationOverride != null &&
                    orientationOverride != PlatformOrientation.Portrait &&
                    (sensorTiltSide == 1 || sensorTiltSide == -1)
                ) {
                    val tiltedOri = landscapeOrientationForSide(sensorTiltSide)
                    if (orientationOverride != tiltedOri) {
                        orientationOverride = tiltedOri
                    }
                }
            }
            val stageProgress = remember { Animatable(0f) }
            val flipProgress = remember { Animatable(0f) }
            var stageEntering by remember { mutableStateOf(false) }
            var stageExiting by remember { mutableStateOf(false) }
            var stageFlipping by remember { mutableStateOf(false) }
            var stageFlipTargetSide by remember { mutableIntStateOf(1) }
            var stageFlipAngleDeg by remember { mutableFloatStateOf(180f) }
            var stageAngleDeg by remember { mutableFloatStateOf(90f) }
            var stageTargetOrientation by remember { mutableStateOf<PlatformOrientation?>(null) }
            var lastKnownLandscapeSide by remember { mutableIntStateOf(1) }
            var lastPortraitWidthPx by remember { mutableFloatStateOf(0f) }
            var lastPortraitHeightPx by remember { mutableFloatStateOf(0f) }
            var portraitStageJob by remember { mutableStateOf<Job?>(null) }
            val stageEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
            var prevIsLandscapeView by remember { mutableStateOf(isLandscapeView) }

            LaunchedEffect(isLandscapeView) {
                val exitedLandscape = prevIsLandscapeView && !isLandscapeView
                prevIsLandscapeView = isLandscapeView
                if (isLandscapeView) {
                    currentWindowLandscapeSide()?.let { lastKnownLandscapeSide = it }
                    if (stageEntering) {
                        portraitStageJob?.cancel()
                        stageProgress.snapTo(1f)
                        stageEntering = false
                        stageTargetOrientation = null
                    }
                } else {
                    if (stageFlipping) {
                        portraitStageJob?.cancel()
                        flipProgress.snapTo(0f)
                        stageFlipping = false
                    }
                    if (exitedLandscape && !seamlessStage && !rotateControlsWithLandscape) {
                        controlsVisible = true
                        controlsInteractionTick++
                    }
                }
            }

            fun enterSeamlessLandscape(side: Int) {
                val safeSide = if (side < 0) -1 else 1
                val targetOri = landscapeOrientationForSide(safeSide)
                portraitStageJob?.cancel()
                if (!rotateControlsWithLandscape) {
                    controlsVisible = false
                    speedMenu = false
                    qualityMenu = false
                    moreMenu = false
                }
                stageExiting = false
                stageFlipping = false
                stageAngleDeg = stageAngleDegreesForSide(safeSide)
                stageTargetOrientation = targetOri
                lastKnownLandscapeSide = safeSide
                stageEntering = true
                portraitStageJob = stageScope.launch {
                    try {
                        stageProgress.snapTo(0f)
                        withFrameNanos {}
                        stageProgress.animateTo(1f, tween(durationMillis = 340, easing = stageEasing))
                        setScreenOrientation(targetOri)
                        val rotated = withTimeoutOrNull(900L) {
                            snapshotFlow { currentIsLandscape }.first { it }
                        } != null
                        if (!rotated && stageEntering) {
                            setScreenOrientation(PlatformOrientation.Portrait)
                            stageProgress.animateTo(0f, tween(durationMillis = 240, easing = stageEasing))
                            stageEntering = false
                            stageTargetOrientation = null
                        }
                    } catch (_: CancellationException) {
                        // 由新方向请求或窗口旋转回调接管清理
                    }
                }
            }

            fun exitSeamlessLandscape() {
                val activeSide = currentWindowLandscapeSide() ?: lastKnownLandscapeSide
                portraitStageJob?.cancel()
                if (!rotateControlsWithLandscape) {
                    controlsVisible = false
                    speedMenu = false
                    qualityMenu = false
                    moreMenu = false
                }
                stageEntering = false
                stageFlipping = false
                stageAngleDeg = stageAngleDegreesForSide(activeSide)
                stageTargetOrientation = PlatformOrientation.Portrait
                stageExiting = true
                portraitStageJob = stageScope.launch {
                    try {
                        stageProgress.snapTo(1f)
                        setScreenOrientation(PlatformOrientation.Portrait)
                        val rotated = withTimeoutOrNull(900L) {
                            snapshotFlow { currentIsLandscape }.first { !it }
                        } != null
                        if (rotated) {
                            withFrameNanos {}
                            stageProgress.animateTo(0f, tween(durationMillis = 340, easing = stageEasing))
                        }
                        stageExiting = false
                        stageTargetOrientation = null
                        if (!rotateControlsWithLandscape) {
                            controlsVisible = true
                            controlsInteractionTick++
                        }
                    } catch (_: CancellationException) {
                        // 由新方向请求接管清理
                    }
                }
            }

            fun flipSeamlessLandscape(fromSide: Int, toSide: Int) {
                val safeTo = if (toSide < 0) -1 else 1
                val targetOri = landscapeOrientationForSide(safeTo)
                portraitStageJob?.cancel()
                if (!rotateControlsWithLandscape) {
                    controlsVisible = false
                    speedMenu = false
                    qualityMenu = false
                    moreMenu = false
                }
                stageEntering = false
                stageExiting = false
                stageFlipTargetSide = safeTo
                stageFlipAngleDeg = if (fromSide >= 0 && safeTo < 0) 180f else -180f
                lastKnownLandscapeSide = safeTo
                stageFlipping = true
                portraitStageJob = stageScope.launch {
                    try {
                        flipProgress.snapTo(0f)
                        withFrameNanos {}
                        flipProgress.animateTo(1f, tween(durationMillis = 360, easing = stageEasing))
                        setScreenOrientation(targetOri)
                        withTimeoutOrNull(900L) {
                            snapshotFlow { currentLiveWindowSide }.first { it == safeTo }
                        }
                        flipProgress.snapTo(0f)
                        stageFlipping = false
                    } catch (_: CancellationException) {
                        // 由新方向请求接管清理
                    }
                }
            }

            val resolvedTargetOrientation = resolveVideoTargetOrientation(
                isLargeDisplay = screenConfig.isLargeDisplay,
                appOrientation = appOrientation,
                orientationOverride = orientationOverride,
                isWideVideo = isWideVideo,
                prefersExplicitTiltOrientation = prefersExplicitTiltOrientation,
                sensorTiltSide = sensorTiltSide,
                disableAutoRotate = disableAutoRotate,
            )

            LaunchedEffect(resolvedTargetOrientation, isLandscapeView, deferPortraitLock, isExitingVideo) {
                if (deferPortraitLock || isExitingVideo) return@LaunchedEffect
                val targetIsLandscape = when (resolvedTargetOrientation) {
                    PlatformOrientation.Portrait -> false
                    PlatformOrientation.Landscape,
                    PlatformOrientation.LandscapeLeft,
                    PlatformOrientation.LandscapeRight -> true
                    else -> isLandscapeView
                }
                val prevTarget = lastControlsOrientationTarget
                lastControlsOrientationTarget = targetIsLandscape
                if (prevTarget != null && prevTarget != targetIsLandscape && !rotateControlsWithLandscape) {
                    controlsVisible = false
                    speedMenu = false
                    qualityMenu = false
                    moreMenu = false
                }
            }

            LaunchedEffect(
                seamlessStage,
                resolvedTargetOrientation,
                isLandscapeView,
                screenConfig.isLargeDisplay,
                orientationOverride,
                deferPortraitLock,
                isExitingVideo,
            ) {
                if (deferPortraitLock) {
                    return@LaunchedEffect
                }
                if (!shouldApplyVideoOrientation(
                        isLargeDisplay = screenConfig.isLargeDisplay,
                        orientationOverride = orientationOverride,
                        hasModifiedOrientation = hasModifiedOrientation,
                        isExiting = isExitingVideo,
                    )
                ) {
                    return@LaunchedEffect
                }
                hasModifiedOrientation = true
                if (!seamlessStage) {
                    if (stageEntering || stageExiting || stageFlipping) {
                        portraitStageJob?.cancel()
                        stageEntering = false
                        stageExiting = false
                        stageFlipping = false
                    }
                    setScreenOrientation(resolvedTargetOrientation)
                    return@LaunchedEffect
                }
                val wantedLandscape = resolvedTargetOrientation != PlatformOrientation.Portrait
                if (!isLandscapeView && wantedLandscape) {
                    val targetSide = if (resolvedTargetOrientation == landscapeOrientationForSide(-1)) -1 else 1
                    val targetOri = landscapeOrientationForSide(targetSide)
                    if (!stageEntering || stageTargetOrientation != targetOri) {
                        enterSeamlessLandscape(targetSide)
                    }
                } else if (shouldCancelEnteringSeamlessStage(isLandscapeView, wantedLandscape, stageEntering)) {
                    portraitStageJob?.cancel()
                    stageTargetOrientation = null
                    setScreenOrientation(PlatformOrientation.Portrait)
                    portraitStageJob = stageScope.launch {
                        try {
                            stageProgress.animateTo(0f, tween(durationMillis = 240, easing = stageEasing))
                            stageEntering = false
                        } catch (_: CancellationException) {
                            // 由新方向请求接管清理
                        }
                    }
                } else if (isLandscapeView && !wantedLandscape) {
                    if (!stageExiting) {
                        exitSeamlessLandscape()
                    }
                } else if (isLandscapeView && wantedLandscape) {
                    val wantedSide = if (resolvedTargetOrientation == landscapeOrientationForSide(-1)) -1 else 1
                    val currentSide = currentWindowLandscapeSide()
                    if (currentSide != null && currentSide != wantedSide) {
                        if (!stageFlipping || stageFlipTargetSide != wantedSide) {
                            flipSeamlessLandscape(fromSide = currentSide, toSide = wantedSide)
                        }
                    }
                }
            }

            CouiSystemBarsEffect(
                darkStatusBarIcons = false,
                darkNavigationBarIcons = false,
                statusBarVisible = !isLandscapeView && !stageEntering &&
                    (controlsVisible || speedMenu || qualityMenu || moreMenu),
                navigationBarVisible = !isLandscapeView && !stageEntering &&
                    (controlsVisible || speedMenu || qualityMenu || moreMenu),
                active = { !isExitingVideo },
            )

            DisposableEffect(Unit) {
                onDispose {
                    portraitStageJob?.cancel()
                    keepScreenOn(false)
                    // 播放器退出时恢复「允许横屏」设置对应的方向，避免把整个 App 永久锁在竖屏，
                    // 也避免返回上一层后仍停在横屏排版。
                    restoreAppOrientation()
                    writeScreenBrightness(-1f)
                    if (!handedOffToFloating) {
                        player.release()
                    }
                }
            }

            fun videoAspectRatio(): Float = currentVideoAspectRatio()

            fun enterFloatingAndClose() {
                if (handedOffToFloating) return
                handedOffToFloating = true
                exitingVideo = true
                portraitStageJob?.cancel()
                stageEntering = false
                stageExiting = false
                stageFlipping = false
                restoreAppOrientation()
                floatingController.startFloating(
                    FloatingVideoSession(
                        request = FloatingVideoRequest(
                            rawUrl = url,
                            streamUrl = currentStream.url,
                            fallbackStreamUrl = currentStream.fallbackUrl,
                            referer = currentStream.referer,
                            title = currentStream.title.ifBlank { title },
                            isLive = currentStream.isLive,
                            fid = fid,
                            statusId = statusId,
                            playbackSpeed = speed,
                            cover = cover,
                        ),
                        player = player,
                        initialAspectRatio = videoAspectRatio(),
                    ),
                )
                if (floatingController.fullscreenSession === fullscreenSession) {
                    floatingController.fullscreenSession = null
                }
                nav.pop()
            }

            fun requestPipOrNotify() {
                if (!floatingController.requestSystemPip(videoAspectRatio())) {
                    flash("视频加载完成后即可开启系统画中画")
                }
            }

            fun switchQuality(nextUrl: String) {
                if (nextUrl.isBlank() || nextUrl == currentStream.url) return
                userPickedQuality = true
                val position = player.currentPositionMs.coerceAtLeast(0L)
                val shouldResume = player.isPlaying || player.isBuffering
                val nextOption = currentStream.qualityOptions.firstOrNull { it.url == nextUrl }
                pendingStartPositionMs = position
                pendingAutoPlay = shouldResume
                currentStream = currentStream.copy(
                    url = nextUrl,
                    fallbackUrl = currentStream.qualityOptions.firstOrNull { it.url != nextUrl }?.url.orEmpty(),
                )
                qualityMenu = false
                flash("已切换至${nextOption?.label ?: "该清晰度"}")
            }

            fun closeVideo() {
                exitingVideo = true
                portraitStageJob?.cancel()
                stageEntering = false
                stageExiting = false
                stageFlipping = false
                restoreAppOrientation()
                nav.pop()
            }

            fun handleBack() {
                if (qualityMenu) {
                    qualityMenu = false
                    return
                }
                if (speedMenu) {
                    speedMenu = false
                    return
                }
                // 返回键直接退出播放器，不先退出横屏；退出时恢复 App 的方向设置，
                // 避免返回上一层后仍停留在横屏的双栏 / 瀑布流排版。
                exitingVideo = true
                portraitStageJob?.cancel()
                stageEntering = false
                stageExiting = false
                stageFlipping = false
                restoreAppOrientation()
                if (shouldAutoFloatVideoOnBack(App.settings.videoAutoFloatOnBack, player.isPlaying, player.errorMessage != null)) {
                    enterFloatingAndClose()
                } else {
                    nav.pop()
                }
            }

            PlatformBackHandler { handleBack() }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                val containerWidthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
                val containerHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
                if (!isLandscapeView && containerWidthPx > 1f && containerHeightPx > 1f) {
                    lastPortraitWidthPx = containerWidthPx
                    lastPortraitHeightPx = containerHeightPx
                }

                val renderRotatedStage = seamlessStage && !isLandscapeView && (stageEntering || stageExiting)
                val renderFlip180 = seamlessStage && isLandscapeView && stageFlipping && liveWindowSide != stageFlipTargetSide
                val hideControlsForStage = seamlessStage &&
                    !rotateControlsWithLandscape &&
                    (stageEntering || stageExiting || stageFlipping)
                val stageControlsAlpha by animateFloatAsState(
                    targetValue = if (hideControlsForStage) 0f else 1f,
                    animationSpec = tween(durationMillis = 100),
                    label = "video_stage_controls_alpha",
                )
                val portW = if (lastPortraitWidthPx > 1f) {
                    lastPortraitWidthPx
                } else {
                    minOf(containerWidthPx, containerHeightPx)
                }
                val portH = if (lastPortraitHeightPx > 1f) {
                    lastPortraitHeightPx
                } else {
                    maxOf(containerWidthPx, containerHeightPx)
                }

                // C1, C2: 旋转动画全程仅在 graphicsLayer 阶段读取 stageProgress.value / flipProgress.value，
                // 保持 PlatformVideoSurface 物理尺寸不变，避免重设 TextureView 缓冲导致停帧与重组卡顿。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (renderRotatedStage) {
                                val transform = computePortraitAnchoredStageTransform(
                                    progress = stageProgress.value,
                                    stageAngleDegrees = stageAngleDeg,
                                    portraitWidthPx = portW,
                                    portraitHeightPx = portH,
                                    videoWidth = player.videoWidth,
                                    videoHeight = player.videoHeight,
                                )
                                scaleX = transform.scale
                                scaleY = transform.scale
                                rotationZ = transform.rotationDegrees
                            } else if (renderFlip180) {
                                val liveNow = currentWindowLandscapeSide()
                                if (liveNow != null && liveNow != stageFlipTargetSide) {
                                    rotationZ = stageFlipAngleDeg * flipProgress.value
                                }
                            }
                        },
                ) {
                    PlatformVideoSurface(
                        player = player,
                        fillCrop = false,
                        modifier = Modifier.fillMaxSize(),
                        fullscreenTransitionHost = true,
                    )
                }

                // 全屏手势层：单击显隐、左/中/右双击快退5秒/暂停播放/快进5秒、长按 3× 并下滑锁定、
                // 横向拖动快进退、纵向左亮度/中区悬浮或关闭/右音量。
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(containerWidthPx, liveMode) {
                            if (currentLiveMode) return@pointerInput
                            var startMs = 0L
                            var totalDx = 0f
                            var active = false
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    if (currentLiveMode || longPressSpeedActive) {
                                        active = false
                                        return@detectHorizontalDragGestures
                                    }
                                    if (speedMenu) speedMenu = false
                                    val dur = player.durationMs
                                    active = dur > 0L
                                    if (active) {
                                        scrubbing = true
                                        startMs = player.currentPositionMs.coerceIn(0L, dur)
                                        totalDx = 0f
                                        scrubMs = startMs
                                        controlsVisible = true
                                    }
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    if (!active || currentLiveMode || longPressSpeedActive) return@detectHorizontalDragGestures
                                    change.consume()
                                    totalDx += dragAmount
                                    scrubMs = calculateHorizontalScrubTargetMs(startMs, totalDx, containerWidthPx, player.durationMs)
                                    hudJob?.cancel()
                                    hudAdjust = null
                                    hudText = "${formatVideoTime(scrubMs)} / ${formatVideoTime(player.durationMs)}"
                                },
                                onDragEnd = {
                                    if (!active) return@detectHorizontalDragGestures
                                    player.seekTo(scrubMs)
                                    scrubbing = false
                                    active = false
                                    hudText = ""
                                },
                                onDragCancel = {
                                    if (!active) return@detectHorizontalDragGestures
                                    scrubbing = false
                                    active = false
                                    hudText = ""
                                },
                            )
                        }
                        .pointerInput(containerWidthPx, containerHeightPx) {
                            var startZone = VideoVerticalZone.CenterActions
                            var startBrightness = 0.5f
                            var startVolume = 0.5f
                            var dragYTotal = 0f
                            var verticalActive = false
                            var lastArmed = VideoCenterGestureAction.None
                            var lastAdjustHapticPct = 0
                            var adjustEdgeTriggered = false
                            fun maybePerformAdjustHaptic(nextPct: Int, minPct: Int, maxPct: Int) {
                                if (!currentGestureHapticEnabled) return
                                val (kind, nextEdge) = resolveVideoAdjustmentHaptic(
                                    percent = nextPct,
                                    minPercent = minPct,
                                    maxPercent = maxPct,
                                    lastHapticPercent = lastAdjustHapticPct,
                                    edgeTriggered = adjustEdgeTriggered,
                                )
                                adjustEdgeTriggered = nextEdge
                                when (kind) {
                                    VideoAdjustmentHaptic.Edge -> {
                                        lastAdjustHapticPct = nextPct
                                        haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                    }
                                    VideoAdjustmentHaptic.Step -> {
                                        lastAdjustHapticPct = nextPct
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    VideoAdjustmentHaptic.None -> Unit
                                }
                            }
                            detectVerticalDragGestures(
                                onDragStart = { offset ->
                                    if (longPressSpeedActive) {
                                        verticalActive = false
                                        return@detectVerticalDragGestures
                                    }
                                    verticalActive = true
                                    dragYTotal = 0f
                                    startZone = classifyVideoVerticalZone(
                                        offset.x,
                                        containerWidthPx,
                                        currentCenterSwipeEnabled,
                                    )
                                    when (startZone) {
                                        VideoVerticalZone.Brightness -> {
                                            startBrightness = readScreenBrightness()
                                            val initPct = (startBrightness * 100).roundToInt().coerceIn(2, 100)
                                            lastAdjustHapticPct = initPct
                                            adjustEdgeTriggered = initPct <= 2 || initPct >= 100
                                        }
                                        VideoVerticalZone.Volume -> {
                                            startVolume = readSystemVolume()
                                            val initPct = (startVolume * 100).roundToInt().coerceIn(0, 100)
                                            lastAdjustHapticPct = initPct
                                            adjustEdgeTriggered = initPct <= 0 || initPct >= 100
                                        }
                                        VideoVerticalZone.CenterActions -> {
                                            centerGestureDismissJob?.cancel()
                                            centerGestureDismissJob = null
                                            centerGestureAnchorYPx = offset.y
                                            centerGestureSnapshot = VideoCenterGestureSnapshot()
                                            lastArmed = VideoCenterGestureAction.None
                                        }
                                    }
                                },
                                onVerticalDrag = { change, dragAmount ->
                                    if (!verticalActive || longPressSpeedActive) return@detectVerticalDragGestures
                                    change.consume()
                                    dragYTotal += dragAmount
                                    when (startZone) {
                                        VideoVerticalZone.Brightness -> {
                                            val next = (startBrightness - dragYTotal / (containerHeightPx * 0.65f)).coerceIn(0.02f, 1f)
                                            writeScreenBrightness(next)
                                            val nextPct = (next * 100).roundToInt().coerceIn(2, 100)
                                            maybePerformAdjustHaptic(nextPct, minPct = 2, maxPct = 100)
                                            hudJob?.cancel()
                                            hudText = ""
                                            hudAdjust = VideoHudKind.Brightness to nextPct
                                        }
                                        VideoVerticalZone.Volume -> {
                                            val next = (startVolume - dragYTotal / (containerHeightPx * 0.65f)).coerceIn(0f, 1f)
                                            writeSystemVolume(next)
                                            val nextPct = (next * 100).roundToInt().coerceIn(0, 100)
                                            maybePerformAdjustHaptic(nextPct, minPct = 0, maxPct = 100)
                                            hudJob?.cancel()
                                            hudText = ""
                                            hudAdjust = VideoHudKind.Volume to nextPct
                                        }
                                        VideoVerticalZone.CenterActions -> {
                                            val next = evaluateVideoCenterGesture(dragYTotal, density)
                                            if (next.armedAction != lastArmed && next.armedAction != VideoCenterGestureAction.None) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            lastArmed = next.armedAction
                                            centerGestureSnapshot = next
                                        }
                                    }
                                },
                                onDragEnd = {
                                    if (!verticalActive) return@detectVerticalDragGestures
                                    verticalActive = false
                                    if (startZone == VideoVerticalZone.CenterActions) {
                                        val armed = centerGestureSnapshot.armedAction
                                        val dir = centerGestureSnapshot.direction
                                        when (armed) {
                                            VideoCenterGestureAction.InAppFloating -> {
                                                centerGestureSnapshot = VideoCenterGestureSnapshot()
                                                enterFloatingAndClose()
                                            }
                                            VideoCenterGestureAction.SystemPip -> {
                                                centerGestureSnapshot = VideoCenterGestureSnapshot()
                                                requestPipOrNotify()
                                            }
                                            VideoCenterGestureAction.Close -> {
                                                centerGestureSnapshot = VideoCenterGestureSnapshot()
                                                closeVideo()
                                            }
                                            VideoCenterGestureAction.None -> {
                                                if (dir != VideoCenterGestureDirection.None) {
                                                    centerGestureDismissJob?.cancel()
                                                    centerGestureDismissJob = scope.launch {
                                                        delay(VideoCenterGestureAutoDismissMillis)
                                                        centerGestureSnapshot = VideoCenterGestureSnapshot()
                                                    }
                                                }
                                            }
                                        }
                                    } else {
                                        hudAdjust = null
                                        hudText = ""
                                    }
                                },
                                onDragCancel = {
                                    if (!verticalActive) return@detectVerticalDragGestures
                                    verticalActive = false
                                    hudAdjust = null
                                    hudText = ""
                                    if (startZone == VideoVerticalZone.CenterActions &&
                                        centerGestureSnapshot.direction != VideoCenterGestureDirection.None
                                    ) {
                                        centerGestureDismissJob?.cancel()
                                        centerGestureDismissJob = scope.launch {
                                            delay(VideoCenterGestureAutoDismissMillis)
                                            centerGestureSnapshot = VideoCenterGestureSnapshot()
                                        }
                                    }
                                },
                            )
                        }
                        .pointerInput(liveMode) {
                            detectTapGestures(
                                onTap = {
                                    if (speedMenu || qualityMenu || moreMenu) {
                                        speedMenu = false
                                        qualityMenu = false
                                        moreMenu = false
                                    } else {
                                        controlsVisible = !controlsVisible
                                    }
                                },
                                onDoubleTap = { pos ->
                                    if (speedMenu || qualityMenu || moreMenu) {
                                        speedMenu = false
                                        qualityMenu = false
                                        moreMenu = false
                                        return@detectTapGestures
                                    }
                                    if (currentLiveMode) return@detectTapGestures
                                    when (
                                        resolveVideoDoubleTapAction(
                                            tapX = pos.x,
                                            width = size.width.toFloat(),
                                            disableDoubleTapSeek = currentDisableDoubleTapSeek,
                                        )
                                    ) {
                                        VideoDoubleTapAction.SeekBackward -> seekBy(-SeekStepMs)
                                        VideoDoubleTapAction.SeekForward -> seekBy(SeekStepMs)
                                        VideoDoubleTapAction.TogglePlayPause -> togglePlayPause()
                                    }
                                },
                                onLongPress = { /* 长按 3× 倍速与锁定由下方 awaitEachGesture 接管 */ },
                            )
                        }
                        .pointerInput(liveMode) {
                            if (currentLiveMode) return@pointerInput
                            val lockDragThresholdPx = with(this) { 48.dp.toPx() }
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (currentLiveMode) return@awaitEachGesture
                                var lastPos = down.position
                                val movedOrLifted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                    var early = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                        if (change == null || !change.pressed) {
                                            early = true
                                            break
                                        }
                                        lastPos = change.position
                                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                            early = true
                                            break
                                        }
                                    }
                                    early
                                } ?: false
                                if (movedOrLifted) return@awaitEachGesture

                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (longPressSpeedLocked) {
                                    longPressSpeedLocked = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.changes.none { it.pressed }) break
                                    }
                                    return@awaitEachGesture
                                }

                                longPressSpeedActive = true
                                val anchorY = lastPos.y
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val tracked = event.changes.firstOrNull { it.id == down.id }
                                    if (tracked != null && tracked.pressed && !longPressSpeedLocked) {
                                        if (tracked.position.y - anchorY >= lockDragThresholdPx) {
                                            longPressSpeedLocked = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    }
                                    if (event.changes.none { it.pressed }) break
                                }
                                longPressSpeedActive = false
                            }
                        },
                )

                if (player.isBuffering && player.errorMessage == null) {
                    CoboRefreshSpinner(
                        modifier = Modifier.align(Alignment.Center),
                        size = 30.dp,
                    )
                }

                if (player.errorMessage != null) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black.copy(alpha = 0.78f))
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(player.errorMessage ?: "播放失败", color = Color.White, fontSize = 14.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            TextButton(
                                text = "重试",
                                onClick = {
                                    val headers = videoRequestHeaders(
                                        url = currentStream.url,
                                        referer = currentStream.referer,
                                        cookie = if (App.isRepoReady()) runCatching { App.repo.desktopCookieOrNull() ?: App.repo.cookie() }.getOrNull() else null,
                                    )
                                    player.setMedia(
                                        url = currentStream.url,
                                        headers = headers,
                                        autoPlay = true,
                                        mimeTypeHint = currentStream.mimeTypeHint,
                                    )
                                },
                            )
                            TextButton(
                                text = "浏览器打开",
                                onClick = { openExternalUrl(browserFallbackUrl) },
                            )
                        }
                    }
                }

                fun triggerTopBarButton(btn: VideoTopBarButton) {
                    when (btn) {
                        VideoTopBarButton.Download -> {
                            if (downloading) return
                            downloading = true
                            flash("正在下载视频…")
                            scope.launch {
                                downloadVideoToGallery(App.context, currentStream.url, currentStream.referer)
                                    .onSuccess { flash("已保存视频到相册") }
                                    .onFailure { flash(it.message ?: "保存视频失败") }
                                downloading = false
                            }
                        }
                        VideoTopBarButton.FloatingWindow -> enterFloatingAndClose()
                        VideoTopBarButton.PictureInPicture -> requestPipOrNotify()
                        VideoTopBarButton.Browser -> openExternalUrl(browserFallbackUrl)
                    }
                }

                @Composable
                fun TopBarActionButton(btn: VideoTopBarButton) {
                    val (icon, desc) = when (btn) {
                        VideoTopBarButton.Download -> COUIIcons.Download to "下载视频"
                        VideoTopBarButton.FloatingWindow -> CoboIcons.FloatingWindow to "小窗播放"
                        VideoTopBarButton.PictureInPicture -> CoboIcons.PictureInPicture to "画中画"
                        VideoTopBarButton.Browser -> CoboIcons.Globe to "用浏览器打开"
                    }
                    HighlightedIconButton(
                        onClick = {
                            if (!rotateControlsWithLandscape) {
                                controlsVisible = false
                                speedMenu = false
                                qualityMenu = false
                                moreMenu = false
                            } else {
                                controlsInteractionTick++
                            }
                            triggerTopBarButton(btn)
                        },
                        size = VideoTopBarButtonHeight,
                    ) {
                        Icon(icon, desc, Modifier.size(20.dp))
                    }
                }

                @Composable
                fun VideoSpeedControl() {
                    Box {
                        VideoSpeedPill(
                            text = speedLabel(effectivePlaybackSpeed),
                            onClick = {
                                controlsInteractionTick++
                                speedMenu = !speedMenu
                                qualityMenu = false
                                moreMenu = false
                            },
                        )
                        OverlayListPopup(
                            show = speedMenu,
                            popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                            onDismissRequest = { speedMenu = false },
                        ) {
                            val dismiss = LocalDismissState.current
                            ListPopupColumn {
                                Speeds.forEachIndexed { idx, value ->
                                    DropdownImpl(
                                        item = DropdownItem(text = speedLabel(value)),
                                        optionSize = Speeds.size,
                                        isSelected = !longPressSpeedLocked && speed == value,
                                        index = idx,
                                        groupKey = "video_speed",
                                        onSelectedIndexChange = {
                                            controlsInteractionTick++
                                            speed = value
                                            longPressSpeedLocked = false
                                            flash("${speedLabel(value)} 倍速")
                                            dismiss?.invoke()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                @Composable
                fun VideoQualityControl() {
                    if (liveMode || currentStream.qualityOptions.size <= 1) return
                    Box {
                        VideoSpeedPill(
                            text = currentStream.qualityOptions
                                .firstOrNull { it.url == currentStream.url }?.label
                                ?: currentStream.qualityOptions.first().label,
                            onClick = {
                                controlsInteractionTick++
                                qualityMenu = !qualityMenu
                                speedMenu = false
                                moreMenu = false
                            },
                        )
                        OverlayListPopup(
                            show = qualityMenu,
                            popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                            onDismissRequest = { qualityMenu = false },
                        ) {
                            val dismiss = LocalDismissState.current
                            val options = currentStream.qualityOptions
                            ListPopupColumn {
                                options.forEachIndexed { idx, option ->
                                    DropdownImpl(
                                        item = DropdownItem(text = option.label),
                                        optionSize = options.size,
                                        isSelected = option.url == currentStream.url,
                                        index = idx,
                                        groupKey = "video_quality",
                                        onSelectedIndexChange = {
                                            controlsInteractionTick++
                                            switchQuality(option.url)
                                            dismiss?.invoke()
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                @Composable
                fun VideoOrientationControl() {
                    if (!isWideVideo) return
                    HighlightedIconButton(
                        onClick = {
                            if (!rotateControlsWithLandscape) {
                                controlsVisible = false
                                speedMenu = false
                                qualityMenu = false
                                moreMenu = false
                            } else {
                                controlsInteractionTick++
                            }
                            orientationOverride = resolveVideoManualToggleOrientation(
                                isLandscapeView = isLandscapeView,
                                isLargeDisplay = screenConfig.isLargeDisplay,
                                useExplicitLandscapeSide = supportsAppDrivenSeamlessRotation || prefersExplicitTiltOrientation,
                                sensorTiltSide = sensorTiltSide,
                                disableAutoRotate = disableAutoRotate,
                            )
                        },
                        size = VideoCompactPillHeight,
                        modifier = Modifier.semantics {
                            contentDescription = if (isLandscapeView) "切换为竖屏" else "切换为横屏"
                        },
                    ) {
                        Icon(
                            imageVector = COUIIcons.RotateLeft,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }

                @Composable
                fun VideoTimeLabel(posMs: Long, durMs: Long) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = formatVideoTime(posMs),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                        )
                        Text(
                            text = " / ${formatVideoTime(durMs)}",
                            color = Color.White.copy(alpha = 0.60f),
                            fontSize = 11.5.sp,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                            maxLines = 1,
                        )
                    }
                }

                val controlsMenuOpen = speedMenu || qualityMenu || moreMenu

                @Composable
                fun VideoControlsOverlayContent(
                    controlsLandscapeUi: Boolean,
                    chromeInsets: VideoChromeInsets,
                    modifier: Modifier = Modifier,
                ) {
                    Box(modifier = modifier) {
                        // 顶栏（竖屏前 2 项直出、其余折叠进「更多」，横屏全部展开，避让状态栏与屏幕挖孔）
                        AnimatedVisibility(
                            visible = !floatingController.systemPipActive && (controlsVisible || controlsMenuOpen),
                            enter = fadeIn(tween(300, easing = VideoBarEnterEasing)) +
                                slideInVertically(tween(340, easing = VideoBarEnterEasing)) { -it / 4 },
                            exit = fadeOut(tween(480, easing = VideoBarExitEasing)) +
                                slideOutVertically(tween(520, easing = VideoBarExitEasing)) { -it / 5 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Black.copy(alpha = 0.58f), Color.Transparent),
                                        ),
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {}
                                    .padding(
                                        start = chromeInsets.topBarLeft,
                                        top = chromeInsets.topBarTop,
                                        end = chromeInsets.topBarRight,
                                        bottom = 10.dp,
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                HighlightedIconButton(
                                    onClick = { closeVideo() },
                                    size = VideoTopBarButtonHeight,
                                ) {
                                    Icon(COUIIcons.Close, "关闭", Modifier.size(20.dp))
                                }
                                if (liveMode) {
                                    val liveSquircleEnabled = isSquircleEnabled()
                                    val liveShape = remember(liveSquircleEnabled) {
                                        CapsuleOutlineShape(squircleEnabled = liveSquircleEnabled)
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Row(
                                        modifier = Modifier
                                            .clip(liveShape)
                                            .background(Color.White.copy(alpha = 0.14f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(Color(0xFFFF3B30)),
                                        )
                                        Text("直播", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = currentStream.title.ifBlank { title },
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                )
                                val visibleTopButtons = App.settings.videoTopBarButtons.filter { btn ->
                                    btn != VideoTopBarButton.Download || (!liveMode && !isM3u8Stream(currentStream.url))
                                }
                                val directTopButtons = if (controlsLandscapeUi || visibleTopButtons.size <= 2) {
                                    visibleTopButtons
                                } else {
                                    visibleTopButtons.take(2)
                                }
                                val overflowTopButtons = if (controlsLandscapeUi || visibleTopButtons.size <= 2) {
                                    emptyList()
                                } else {
                                    visibleTopButtons.drop(2)
                                }
                                val showAutoRotateToggleInMore = !screenConfig.isLargeDisplay
                                val moreMenuSize = overflowTopButtons.size + if (showAutoRotateToggleInMore) 1 else 0
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    directTopButtons.forEach { btn ->
                                        TopBarActionButton(btn)
                                    }
                                    if (moreMenuSize > 0) {
                                        Box {
                                            HighlightedIconButton(
                                                onClick = {
                                                    controlsInteractionTick++
                                                    moreMenu = !moreMenu
                                                    speedMenu = false
                                                    qualityMenu = false
                                                },
                                                size = VideoTopBarButtonHeight,
                                            ) {
                                                Icon(COUIIcons.More, "更多", Modifier.size(20.dp))
                                            }
                                            OverlayListPopup(
                                                show = moreMenu,
                                                popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                                                onDismissRequest = { moreMenu = false },
                                            ) {
                                                val dismiss = LocalDismissState.current
                                                ListPopupColumn {
                                                    overflowTopButtons.forEachIndexed { idx, btn ->
                                                        DropdownImpl(
                                                            item = DropdownItem(text = btn.label),
                                                            optionSize = moreMenuSize,
                                                            isSelected = false,
                                                            index = idx,
                                                            groupKey = "video_top_more",
                                                            onSelectedIndexChange = {
                                                                controlsInteractionTick++
                                                                triggerTopBarButton(btn)
                                                                dismiss?.invoke()
                                                            },
                                                        )
                                                    }
                                                    if (showAutoRotateToggleInMore) {
                                                        DropdownImpl(
                                                            item = DropdownItem(text = "禁用自动旋转"),
                                                            optionSize = moreMenuSize,
                                                            isSelected = disableAutoRotate,
                                                            index = overflowTopButtons.size,
                                                            groupKey = "video_top_more",
                                                            onSelectedIndexChange = {
                                                                controlsInteractionTick++
                                                                val next = !disableAutoRotate
                                                                App.settings.applyVideoDisableAutoRotate(next)
                                                                flash(if (next) "已禁用自动旋转" else "已开启自动旋转")
                                                                dismiss?.invoke()
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 底部控件：焦距浮岛排布（竖屏居中焦点三连 + 参数胶囊；横屏收敛为进度条 + 单行控制）
                        AnimatedVisibility(
                            visible = !floatingController.systemPipActive && !liveMode && (controlsVisible || controlsMenuOpen),
                            enter = fadeIn(tween(300, easing = VideoBarEnterEasing)) +
                                slideInVertically(tween(340, easing = VideoBarEnterEasing)) { it / 4 },
                            exit = fadeOut(tween(480, easing = VideoBarExitEasing)) +
                                slideOutVertically(tween(520, easing = VideoBarExitEasing)) { it / 5 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.76f)),
                                        ),
                                    )
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) {}
                                    .padding(
                                        start = chromeInsets.bottomBarLeft,
                                        top = 12.dp,
                                        end = chromeInsets.bottomBarRight,
                                        bottom = chromeInsets.bottomBarBottom,
                                    ),
                            ) {
                                val displayPos = if (scrubbing) scrubMs else player.currentPositionMs
                                val durMs = player.durationMs
                                val effectiveDur = durMs.coerceAtLeast(1L)
                                val intentState = when {
                                    durMs <= 0L -> IntentSliderPlaybackState.LoadingInitial
                                    player.isBuffering -> IntentSliderPlaybackState.LoadingBuffering
                                    player.isPlaying -> IntentSliderPlaybackState.Playing
                                    else -> IntentSliderPlaybackState.Paused
                                }

                                if (!controlsLandscapeUi) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (!hideSeekButtons) {
                                            HighlightedIconButton(
                                                onClick = {
                                                    controlsInteractionTick++
                                                    seekBy(-SeekStepMs)
                                                },
                                                size = VideoTopBarButtonHeight,
                                                modifier = Modifier.semantics { contentDescription = "快退 5 秒" },
                                            ) {
                                                Text(
                                                    text = "-5s",
                                                    color = LocalContentColor.current,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                        HighlightedIconButton(
                                            onClick = {
                                                controlsInteractionTick++
                                                togglePlayPause()
                                            },
                                            size = VideoPortraitPlayButtonSize,
                                        ) {
                                            Icon(
                                                imageVector = if (player.isPlaying) COUIIcons.Pause else COUIIcons.Play,
                                                contentDescription = if (player.isPlaying) "暂停" else "播放",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        if (!hideSeekButtons) {
                                            HighlightedIconButton(
                                                onClick = {
                                                    controlsInteractionTick++
                                                    seekBy(SeekStepMs)
                                                },
                                                size = VideoTopBarButtonHeight,
                                                modifier = Modifier.semantics { contentDescription = "快进 5 秒" },
                                            ) {
                                                Text(
                                                    text = "+5s",
                                                    color = LocalContentColor.current,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                }

                                IntentSlider(
                                    value = displayPos.coerceIn(0L, effectiveDur).toFloat(),
                                    onValueChange = { next ->
                                        scrubbing = true
                                        scrubMs = next.roundToLong()
                                    },
                                    secondaryValue = player.bufferedPositionMs.coerceIn(0L, effectiveDur).toFloat(),
                                    onValueChangeFinished = {
                                        player.seekTo(scrubMs)
                                        scrubbing = false
                                    },
                                    valueRange = 0f..effectiveDur.toFloat(),
                                    enabled = durMs > 0L,
                                    followSystemTheme = false,
                                    materialBackdrop = false,
                                    conicLight = true,
                                    showThumb = false,
                                    playbackState = intentState,
                                    size = IntentSliderSize.Default,
                                    horizontalPadding = 2.dp,
                                    colors = IntentSliderDefaults.fixedColors(
                                        conicLightColor = COUITheme.colorScheme.primary,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                if (!controlsLandscapeUi) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        VideoTimeLabel(posMs = displayPos, durMs = durMs)
                                        Spacer(Modifier.weight(1f))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            VideoSpeedControl()
                                            VideoQualityControl()
                                            VideoOrientationControl()
                                        }
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            HighlightedIconButton(
                                                onClick = {
                                                    controlsInteractionTick++
                                                    togglePlayPause()
                                                },
                                                size = VideoLandscapePlayButtonSize,
                                            ) {
                                                Icon(
                                                    imageVector = if (player.isPlaying) COUIIcons.Pause else COUIIcons.Play,
                                                    contentDescription = if (player.isPlaying) "暂停" else "播放",
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            if (!hideSeekButtons) {
                                                HighlightedIconButton(
                                                    onClick = {
                                                        controlsInteractionTick++
                                                        seekBy(-SeekStepMs)
                                                    },
                                                    size = VideoLandscapeSeekButtonSize,
                                                    modifier = Modifier.semantics { contentDescription = "快退 5 秒" },
                                                ) {
                                                    Text(
                                                        text = "-5s",
                                                        color = LocalContentColor.current,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                                HighlightedIconButton(
                                                    onClick = {
                                                        controlsInteractionTick++
                                                        seekBy(SeekStepMs)
                                                    },
                                                    size = VideoLandscapeSeekButtonSize,
                                                    modifier = Modifier.semantics { contentDescription = "快进 5 秒" },
                                                ) {
                                                    Text(
                                                        text = "+5s",
                                                        color = LocalContentColor.current,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(2.dp))
                                            VideoTimeLabel(posMs = displayPos, durMs = durMs)
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            VideoSpeedControl()
                                            VideoQualityControl()
                                            VideoOrientationControl()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // C1, C2: 旋转舞台期间控件以固定尺寸在 graphicsLayer 中交叉旋转渐变，彻底消除逐帧 relayout 与边角裁切。
                val rotateControlsLayer90 = rotateControlsWithLandscape && renderRotatedStage
                val rotateControlsLayer180 = rotateControlsWithLandscape && renderFlip180
                if (rotateControlsLayer90) {
                    val portraitWidthPx = portW.roundToInt().coerceAtLeast(1)
                    val portraitHeightPx = portH.roundToInt().coerceAtLeast(1)
                    Layout(
                        content = {
                            VideoControlsOverlayContent(
                                controlsLandscapeUi = false,
                                chromeInsets = portraitChromeInsets,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val p = stageProgress.value.coerceIn(0f, 1f)
                                        val fadeOut = ((0.45f - p) / 0.45f).coerceIn(0f, 1f)
                                        alpha = fadeOut * stageControlsAlpha
                                        rotationZ = stageAngleDeg * p
                                        val s = 1f - 0.08f * (1f - fadeOut)
                                        scaleX = s
                                        scaleY = s
                                    },
                            )
                            VideoControlsOverlayContent(
                                controlsLandscapeUi = true,
                                chromeInsets = landscapeChromeInsets,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val p = stageProgress.value.coerceIn(0f, 1f)
                                        val fadeIn = ((p - 0.45f) / 0.55f).coerceIn(0f, 1f)
                                        alpha = fadeIn * stageControlsAlpha
                                        rotationZ = stageAngleDeg * p
                                        val s = 0.92f + 0.08f * fadeIn
                                        scaleX = s
                                        scaleY = s
                                    },
                            )
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) { measurables, boxConstraints ->
                        val portPlaceable = measurables[0].measure(Constraints.fixed(portraitWidthPx, portraitHeightPx))
                        val landPlaceable = measurables[1].measure(Constraints.fixed(portraitHeightPx, portraitWidthPx))
                        layout(boxConstraints.maxWidth, boxConstraints.maxHeight) {
                            portPlaceable.placeRelative(
                                (boxConstraints.maxWidth - portraitWidthPx) / 2,
                                (boxConstraints.maxHeight - portraitHeightPx) / 2,
                            )
                            landPlaceable.placeRelative(
                                (boxConstraints.maxWidth - portraitHeightPx) / 2,
                                (boxConstraints.maxHeight - portraitWidthPx) / 2,
                            )
                        }
                    }
                } else {
                    val activeChromeInsets = if (isLandscapeView) landscapeChromeInsets else portraitChromeInsets
                    VideoControlsOverlayContent(
                        controlsLandscapeUi = isLandscapeView,
                        chromeInsets = activeChromeInsets,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = stageControlsAlpha
                                if (rotateControlsLayer180) {
                                    val liveNow = currentWindowLandscapeSide()
                                    if (liveNow != null && liveNow != stageFlipTargetSide) {
                                        rotationZ = stageFlipAngleDeg * flipProgress.value
                                    }
                                }
                            },
                    )
                }

                // 顶部统一材质胶囊提示（直接原地刷新数字，调节亮度/音量/进度零闪烁）
                val topToastInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
                val activeGestureHint = if (
                    centerSwipeEnabled &&
                    centerGestureSnapshot.direction != VideoCenterGestureDirection.None
                ) {
                    videoCenterGestureHintText(centerGestureSnapshot.direction, centerGestureSnapshot.armedAction)
                } else {
                    ""
                }
                val activeSpeedLockToast = !liveMode && (longPressSpeedActive || longPressSpeedLocked)
                val activeHudAdjust = if (activeGestureHint.isEmpty() && !activeSpeedLockToast) hudAdjust else null
                val activeTopToastText = when {
                    activeGestureHint.isNotEmpty() -> activeGestureHint
                    activeSpeedLockToast -> if (longPressSpeedLocked) "3.0× 已锁定，长按解锁" else "3.0× 快进中，下滑锁定"
                    activeHudAdjust != null -> ""
                    hudText.isNotEmpty() -> hudText
                    else -> ""
                }
                val activeTopToastLocked = activeGestureHint.isEmpty() && activeSpeedLockToast && longPressSpeedLocked
                var lastTopToastText by remember { mutableStateOf("") }
                var lastTopToastLocked by remember { mutableStateOf(false) }
                var lastHudAdjust by remember { mutableStateOf<Pair<VideoHudKind, Int>?>(null) }
                if (activeHudAdjust != null) {
                    lastHudAdjust = activeHudAdjust
                    lastTopToastText = ""
                    lastTopToastLocked = false
                } else if (activeTopToastText.isNotEmpty()) {
                    lastTopToastText = activeTopToastText
                    lastTopToastLocked = activeTopToastLocked
                    lastHudAdjust = null
                }
                val topToastVisible = activeHudAdjust != null || activeTopToastText.isNotEmpty()
                val displayHudAdjust = if (topToastVisible) activeHudAdjust else lastHudAdjust
                val displayTopToastText = if (topToastVisible) activeTopToastText else lastTopToastText
                val displayTopToastLocked = if (topToastVisible) activeTopToastLocked else lastTopToastLocked

                val hudDensity = LocalDensity.current
                val hudTextMeasurer = rememberTextMeasurer()
                val hudTextStyle = remember {
                    TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    )
                }
                val hudAdjustLabelWidth = remember(hudDensity) {
                    with(hudDensity) {
                        maxOf(
                            hudTextMeasurer.measure("亮度", style = hudTextStyle).size.width,
                            hudTextMeasurer.measure("音量", style = hudTextStyle).size.width,
                        ).toDp()
                    }
                }
                val hudAdjustPctWidth = remember(hudDensity) {
                    with(hudDensity) {
                        hudTextMeasurer.measure("100%", style = hudTextStyle).size.width.toDp()
                    }
                }

                AnimatedVisibility(
                    visible = topToastVisible,
                    enter = fadeIn(tween(160)),
                    exit = fadeOut(tween(240, easing = VideoBarExitEasing)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(topToastInsets)
                        .padding(top = 56.dp),
                ) {
                    MediaMaterialPill(
                        height = 34.dp,
                        horizontalPadding = 14.dp,
                        onClick = if (displayTopToastLocked) {
                            { longPressSpeedLocked = false }
                        } else {
                            null
                        },
                    ) {
                        if (displayHudAdjust != null) {
                            val (kind, pct) = displayHudAdjust
                            val adjustIcon = when (kind) {
                                VideoHudKind.Brightness -> CoboIcons.brightnessHudIcon(pct)
                                VideoHudKind.Volume -> CoboIcons.volumeHudIcon(pct)
                            }
                            val adjustLabel = when (kind) {
                                VideoHudKind.Brightness -> "亮度"
                                VideoHudKind.Volume -> "音量"
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = adjustIcon,
                                    contentDescription = adjustLabel,
                                    tint = LocalContentColor.current,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(Modifier.width(5.dp))
                                Box(modifier = Modifier.width(hudAdjustLabelWidth)) {
                                    Text(
                                        text = adjustLabel,
                                        color = LocalContentColor.current,
                                        style = hudTextStyle,
                                        maxLines = 1,
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier.width(hudAdjustPctWidth),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Text(
                                        text = "${pct}%",
                                        color = LocalContentColor.current,
                                        style = hudTextStyle,
                                        maxLines = 1,
                                    )
                                }
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (displayTopToastLocked) {
                                    Icon(
                                        imageVector = COUIIcons.Lock,
                                        contentDescription = "已锁定倍速",
                                        tint = COUITheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(5.dp))
                                }
                                Text(
                                    text = displayTopToastText,
                                    color = if (displayTopToastLocked) COUITheme.colorScheme.primary else LocalContentColor.current,
                                    style = hudTextStyle,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                if (centerSwipeEnabled) {
                    VideoCenterGestureOverlay(
                        snapshot = centerGestureSnapshot,
                        anchorYPx = centerGestureAnchorYPx,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoCenterGestureOverlay(
    snapshot: VideoCenterGestureSnapshot,
    anchorYPx: Float,
    modifier: Modifier = Modifier,
) {
    val isVisible = snapshot.direction != VideoCenterGestureDirection.None
    var lastActiveSnapshot by remember { mutableStateOf(snapshot) }
    if (isVisible) {
        lastActiveSnapshot = snapshot
    }
    val overlayAlpha by animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isVisible) 180 else 280,
            easing = if (isVisible) VideoBarEnterEasing else VideoBarExitEasing,
        ),
        label = "videoCenterGestureAlpha",
    )
    if (!isVisible && overlayAlpha <= 0.001f) return

    val display = if (isVisible) snapshot else lastActiveSnapshot
    val density = LocalDensity.current
    val statusTopPx = WindowInsets.statusBars.union(WindowInsets.displayCutout).getTop(density).toFloat()
    val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
    val primaryColor = COUITheme.colorScheme.primary

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerHPx = constraints.maxHeight.toFloat()
        val buttonSizePx = with(density) { 54.dp.toPx() }
        val buttonHalfPx = buttonSizePx / 2f

        when (display.direction) {
            VideoCenterGestureDirection.Up -> {
                val minUpAnchorY = statusTopPx + with(density) { 340.dp.toPx() }
                val maxUpAnchorY = (containerHPx - navBottomPx - with(density) { 48.dp.toPx() })
                    .coerceAtLeast(minUpAnchorY)
                val safeAnchorY = anchorYPx.coerceIn(minUpAnchorY, maxUpAnchorY)

                if (display.pipReveal > 0.001f) {
                    val pipTopPx = safeAnchorY - with(density) { 196.dp.toPx() } - buttonHalfPx
                    VideoGestureCircleButton(
                        icon = CoboIcons.PictureInPicture,
                        contentDescription = "系统画中画",
                        reveal = display.pipReveal,
                        overlayAlpha = overlayAlpha,
                        armed = display.armedAction == VideoCenterGestureAction.SystemPip,
                        armedFillColor = primaryColor,
                        floatOffsetPx = (1f - display.pipReveal) * with(density) { 22.dp.toPx() },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset { IntOffset(0, pipTopPx.roundToInt()) },
                    )
                }

                if (display.inAppReveal > 0.001f) {
                    val inAppTopPx = safeAnchorY - with(density) { 104.dp.toPx() } - buttonHalfPx
                    VideoGestureCircleButton(
                        icon = CoboIcons.FloatingWindow,
                        contentDescription = "应用内小窗",
                        reveal = display.inAppReveal,
                        overlayAlpha = overlayAlpha,
                        armed = display.armedAction == VideoCenterGestureAction.InAppFloating,
                        armedFillColor = primaryColor,
                        floatOffsetPx = (1f - display.inAppReveal) * with(density) { 18.dp.toPx() },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset { IntOffset(0, inAppTopPx.roundToInt()) },
                    )
                }
            }

            VideoCenterGestureDirection.Down -> {
                val minDownAnchorY = statusTopPx + with(density) { 108.dp.toPx() }
                val maxDownAnchorY = (containerHPx - navBottomPx - with(density) { 156.dp.toPx() })
                    .coerceAtLeast(minDownAnchorY)
                val safeAnchorY = anchorYPx.coerceIn(minDownAnchorY, maxDownAnchorY)

                if (display.closeReveal > 0.001f) {
                    val closeTopPx = safeAnchorY + with(density) { 116.dp.toPx() } - buttonHalfPx
                    VideoGestureCircleButton(
                        icon = COUIIcons.Close,
                        contentDescription = "关闭视频",
                        reveal = display.closeReveal,
                        overlayAlpha = overlayAlpha,
                        armed = display.armedAction == VideoCenterGestureAction.Close,
                        armedFillColor = Color(0xFFFF3B30).copy(alpha = 0.88f),
                        floatOffsetPx = -(1f - display.closeReveal) * with(density) { 18.dp.toPx() },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset { IntOffset(0, closeTopPx.roundToInt()) },
                    )
                }
            }

            VideoCenterGestureDirection.None -> Unit
        }
    }
}

@Composable
private fun VideoGestureCircleButton(
    icon: ImageVector,
    contentDescription: String,
    reveal: Float,
    overlayAlpha: Float,
    armed: Boolean,
    armedFillColor: Color,
    floatOffsetPx: Float,
    modifier: Modifier = Modifier,
) {
    val armedScale by animateFloatAsState(
        targetValue = if (armed) 1.18f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "videoGestureCircleScale",
    )
    val fillColor by animateColorAsState(
        targetValue = if (armed) armedFillColor else Color(0xFF1C1C1E).copy(alpha = 0.72f),
        animationSpec = tween(160),
        label = "videoGestureCircleFill",
    )
    val borderColor by animateColorAsState(
        targetValue = if (armed) armedFillColor.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.22f),
        animationSpec = tween(160),
        label = "videoGestureCircleBorder",
    )
    val baseScale = 0.72f + 0.28f * reveal.coerceIn(0f, 1f)
    val totalScale = baseScale * armedScale

    Box(
        modifier = modifier
            .size(54.dp)
            .graphicsLayer {
                alpha = reveal.coerceIn(0f, 1f) * overlayAlpha
                scaleX = totalScale
                scaleY = totalScale
                translationY = floatOffsetPx
            }
            .clip(CircleShape)
            .background(fillColor)
            .border(if (armed) 2.dp else 1.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
    }
}
