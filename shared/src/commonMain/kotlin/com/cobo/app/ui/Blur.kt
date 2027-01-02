package com.cobo.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.cobo.app.App
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlay
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.ChipTabData
import io.github.suqi8.coui.kmp.basic.SearchFilterTopAppBar
import io.github.suqi8.coui.kmp.basic.TwoRowSegmentTopAppBar
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.theme.COUITheme

/** 设置里的「模糊效果」。关掉后顶栏与玻璃面改画纯色，滑动时不再重采样背后的内容。 */
@Composable
fun blurEffectsEnabled(): Boolean = App.settings.blurEffects

internal val LocalReturningEntry = compositionLocalOf<NavEntry?> { null }

internal class ScrollReturnTarget(private val entry: NavEntry) : NestedScrollConnection {
    var layer by mutableStateOf<GraphicsLayer?>(null)
    var rootOffset = Offset.Zero
    var sourceOffset = Offset.Zero

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        // C33: 嵌套列表由最内层先收到已消费的位移，跳过自动对齐、横向翻页和仅按下的手势。
        if (source == NestedScrollSource.UserInput && consumed.y != 0f &&
            entry.exiting && !entry.previewing && entry.belowFreezeReleasedByTouch &&
            entry.scrollReturnTarget == null
        ) {
            entry.scrollReturnTarget = this
        }
        return Offset.Zero
    }

    fun detach() {
        if (entry.scrollReturnTarget === this) entry.scrollReturnTarget = null
    }
}

/** C33: 将退场画面画进正在滚动的页面，顶栏按原路径采样、绘制一次。关闭模糊时仍保留相同层序。 */
@Composable
fun Modifier.layerBackdropIf(enabled: Boolean, backdrop: LayerBackdrop): Modifier {
    val content = if (enabled) layerBackdrop(backdrop) else this
    val returning = LocalReturningEntry.current ?: return content
    val target = remember(returning) { ScrollReturnTarget(returning) }
    DisposableEffect(target) { onDispose { target.detach() } }
    return content
        .nestedScroll(target)
        .onGloballyPositioned { target.rootOffset = it.positionInRoot() }
        .drawWithContent {
            drawContent()
            val layer = target.layer?.takeUnless { it.isReleased } ?: return@drawWithContent
            if (!returning.hasVisibleScrollOrigin(Rect(target.rootOffset, size))) return@drawWithContent
            returning.progress.value
            returning.fade.value
            returning.offset.value
            val offset = target.sourceOffset - target.rootOffset
            translate(offset.x, offset.y) { drawLayer(layer) }
        }
}

@Composable
internal fun rememberOffscreenCachedLayerBackdrop(
    enabled: Boolean = blurEffectsEnabled(),
    cacheOffscreen: Boolean = false,
): LayerBackdrop {
    val backdrop = rememberLayerBackdrop()
    val useOffscreen = enabled && cacheOffscreen && platformUsesNativeOffscreenLayerCache
    SideEffect {
        backdrop.graphicsLayer.setOffscreenCaching(useOffscreen)
    }
    DisposableEffect(backdrop) {
        onDispose {
            backdrop.graphicsLayer.setOffscreenCaching(false)
        }
    }
    return backdrop
}

/**
 * 根据 [LazyListState] 的纵向滚动偏移换算顶栏材质透明度：
 * 位于列表顶部（或尚未越过 [startOffset] 留白）时为 `0f`（不绘制顶部阴影/遮罩），
 * 越过 [startOffset] 后在 [rampDistance] 内平滑渐显至 `1f`。
 */
fun listScrollAlpha(
    listState: LazyListState,
    density: Density,
    startOffset: Dp = 0.dp,
    rampDistance: Dp = AppBarBlurOverlayDefaults.ScrollAlphaThresholdDp.dp,
): Float = scrollAlphaFromPx(
    scrolled = listState.scrollPx(),
    density = density,
    startOffset = startOffset,
    rampDistance = rampDistance,
)

/** 瀑布流版本的顶栏材质透明度换算，与 [listScrollAlpha] 口径一致。 */
fun staggeredGridScrollAlpha(
    gridState: LazyStaggeredGridState,
    density: Density,
    startOffset: Dp = 0.dp,
    rampDistance: Dp = AppBarBlurOverlayDefaults.ScrollAlphaThresholdDp.dp,
): Float = scrollAlphaFromPx(
    scrolled = gridState.scrollPx(),
    density = density,
    startOffset = startOffset,
    rampDistance = rampDistance,
)

/**
 * 双行顶栏（`TwoRowTopAppBar` / `SearchFilterTopAppBar` / 首页双行顶栏）的滚动淡入透明度：
 * 经 [TwoRowTopAppBarDefaults.scrollAlpha] 先跳过标签行下方留白，再在 `56dp` 内平滑淡入。
 */
fun twoRowListScrollAlpha(
    listState: LazyListState,
    density: Density,
    contentGap: Dp = AppBarBlurOverlayDefaults.ExtraHeight + 8.dp,
): Float = TwoRowTopAppBarDefaults.scrollAlpha(
    scrollPx = listState.scrollPx(),
    density = density,
    contentGap = contentGap,
)

/** 瀑布流版本的双行顶栏滚动淡入透明度，与 [twoRowListScrollAlpha] 口径一致。 */
fun twoRowStaggeredGridScrollAlpha(
    gridState: LazyStaggeredGridState,
    density: Density,
    contentGap: Dp = AppBarBlurOverlayDefaults.ExtraHeight + 8.dp,
): Float = TwoRowTopAppBarDefaults.scrollAlpha(
    scrollPx = gridState.scrollPx(),
    density = density,
    contentGap = contentGap,
)

/**
 * 横向分页容器对应的双行顶栏渐变透明度，直接委托给 COUI [TwoRowTopAppBarDefaults.pagerScrollAlpha]。
 */
fun twoRowPagerScrollAlpha(
    pagerState: PagerState,
    pageCount: Int,
    density: Density,
    contentGap: Dp = AppBarBlurOverlayDefaults.ExtraHeight + 8.dp,
    scrollPxForPage: (Int) -> Float,
): Float = TwoRowTopAppBarDefaults.pagerScrollAlpha(
    pagerState = pagerState,
    pageCount = pageCount,
    density = density,
    contentGap = contentGap,
    scrollPxForPage = scrollPxForPage,
)

/**
 * 单行底栏向双行顶栏零下凹交叉淡入时计算底层单行 alpha，
 * 直接委托给 COUI [TwoRowTopAppBarDefaults.zeroDipCrossfadeBottomAlpha]。
 */
fun zeroDipCrossfadeBottomAlpha(targetAlpha: Float, topLayerAlpha: Float): Float =
    TwoRowTopAppBarDefaults.zeroDipCrossfadeBottomAlpha(
        targetAlpha = targetAlpha,
        topLayerAlpha = topLayerAlpha,
    )

/** 列表用于驱动顶栏渐变材质的滚动像素：位于顶部时为 0，越过首项后封顶。 */
fun LazyListState.topBarScrollPx(): Float = TwoRowTopAppBarDefaults.scrollPx(this)

/** 瀑布流用于驱动顶栏渐变材质的滚动像素，与 [topBarScrollPx] 口径一致。 */
fun LazyStaggeredGridState.topBarScrollPx(): Float = TwoRowTopAppBarDefaults.scrollPx(this)

private fun LazyListState.scrollPx(): Float = topBarScrollPx()

private fun LazyStaggeredGridState.scrollPx(): Float = topBarScrollPx()

private fun scrollAlphaFromPx(
    scrolled: Float,
    density: Density,
    startOffset: Dp,
    rampDistance: Dp,
): Float = AppBarBlurOverlayDefaults.scrollAlpha(
    scrollPx = scrolled,
    density = density,
    startOffset = startOffset,
    rampDistance = rampDistance,
)

/** 追踪列表触底继续上推（尤其不足一页的短列表上拉）时的越界位移，用于驱动顶栏模糊与松手回弹淡出。 */
@Stable
class TopBarOverscrollTracker internal constructor(
    private val canScrollForward: () -> Boolean,
    private val canScrollBackward: () -> Boolean,
    private val scope: CoroutineScope,
) {
    private val upwardAnim = Animatable(0f)
    private var signedUpPx = 0f
    private var settleJob: Job? = null

    val upwardPx: Float
        get() = upwardAnim.value

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput && available.y < 0f && !canScrollForward() && upwardAnim.isRunning) {
                settleJob?.cancel()
                signedUpPx = upwardAnim.value
            }
            return Offset.Zero
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (source != NestedScrollSource.UserInput || consumed.y == 0f) return Offset.Zero
            val deltaUp = -consumed.y
            val nextSignedUpPx = when {
                deltaUp > 0f -> when {
                    signedUpPx < 0f -> {
                        val unwound = signedUpPx + deltaUp
                        if (unwound > 0f && canScrollForward()) 0f else unwound
                    }
                    !canScrollForward() -> signedUpPx + deltaUp
                    else -> signedUpPx
                }
                else -> when {
                    signedUpPx > 0f -> {
                        val unwound = signedUpPx + deltaUp
                        if (unwound < 0f && canScrollBackward()) 0f else unwound
                    }
                    !canScrollBackward() -> signedUpPx + deltaUp
                    else -> signedUpPx
                }
            }
            if (nextSignedUpPx != signedUpPx) {
                signedUpPx = nextSignedUpPx
                settleJob?.cancel()
                settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    upwardAnim.snapTo(signedUpPx.coerceAtLeast(0f))
                }
            }
            return Offset.Zero
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            if (signedUpPx != 0f || upwardAnim.value > 0f) {
                signedUpPx = 0f
                settleJob?.cancel()
                if (upwardAnim.value > 0f) {
                    settleJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                        upwardAnim.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 360),
                        )
                    }
                }
            }
            return Velocity.Zero
        }
    }
}

@Composable
fun rememberTopBarOverscrollTracker(listState: LazyListState): TopBarOverscrollTracker {
    val scope = rememberCoroutineScope()
    return remember(listState, scope) {
        TopBarOverscrollTracker(
            canScrollForward = { listState.canScrollForward },
            canScrollBackward = { listState.canScrollBackward },
            scope = scope,
        )
    }
}

fun Modifier.topBarOverscroll(tracker: TopBarOverscrollTracker?): Modifier =
    if (tracker != null) nestedScroll(tracker.nestedScrollConnection) else this

/** [listScrollAlpha] 的 draw 阶段 producer 封装，供 [AppBarSurface] / `TwoRowTopAppBar` 等复用。 */
@Composable
fun rememberListScrollFraction(
    listState: LazyListState,
    overscroll: TopBarOverscrollTracker? = null,
): () -> Float {
    val density = LocalDensity.current
    return remember(listState, overscroll, density) {
        {
            val scrolled = maxOf(
                listState.topBarScrollPx(),
                overscroll?.upwardPx ?: 0f,
            )
            scrollAlphaFromPx(
                scrolled = scrolled,
                density = density,
                startOffset = 0.dp,
                rampDistance = AppBarBlurOverlayDefaults.ScrollAlphaThresholdDp.dp,
            )
        }
    }
}

/**
 * 自定义顶栏的材质层：模糊开着走 [AppBarBlurOverlay]，关掉就画整块实色。
 *
 * [AppBarBlurOverlay] 在没有 backdrop 时会退回一条从 100% 淡到 0 的渐变，标题栏看上去仍是半透明；
 * 而 [io.github.suqi8.coui.kmp.basic.SmallTopAppBar]`(gradientGlass = false)` 那条路退回的是实心底。
 * 两条路在关掉模糊后观感对不上，所以这里统一成实色。
 *
 * [scrollFraction] 仍然在绘制阶段读，详情页那种「滚动后在 30dp 内淡入」的行为照旧。
 */
@Composable
fun AppBarSurface(
    modifier: Modifier = Modifier,
    containerColor: Color = pageContainerColor(),
    scrollFraction: () -> Float = { 1f },
    platformRenderer: Boolean = false,
    content: @Composable BoxScope.() -> Unit = {},
) {
    if (blurEffectsEnabled()) {
        AppBarBlurOverlay(
            modifier = modifier,
            containerColor = containerColor,
            scrollFraction = scrollFraction,
            platformRenderer = platformRenderer,
            content = content,
        )
        return
    }
    Box(
        modifier.drawBehind {
            val alpha = scrollFraction().coerceIn(0f, 1f)
            if (alpha > 0f) drawRect(containerColor, alpha = alpha)
        },
        content = content,
    )
}

internal const val SearchBarLightVeilMax = 0.48f
internal const val SearchBarDarkVeilMax = 0.20f

/**
 * 为独立单行搜索顶栏（如设置页搜索）提供一层真正的 [LayerBackdrop] 采样源：
 * 只把底层页面 + 克制雾面录进离屏层（自身不向屏幕多画像素），保持 `LayerBackdrop`
 * 的按需消费计数链路完整，避免搜索栏既过透发脏又被实心遮罩洗成纯白。
 */
@Composable
fun SearchBarBackdropHost(
    modifier: Modifier = Modifier,
    containerColor: Color = pageContainerColor(),
    upstream: Backdrop? = LocalBackdrop.current,
    scrollFraction: () -> Float = { 1f },
    content: @Composable (searchBarBackdrop: Backdrop?) -> Unit,
) {
    val blur = blurEffectsEnabled()
    val dark = isDarkTheme()
    val upstreamLayer = upstream as? LayerBackdrop
    val veilColor = if (dark) Color.Black else containerColor
    val veilMax = if (dark) SearchBarDarkVeilMax else SearchBarLightVeilMax
    val currentScroll by rememberUpdatedState(scrollFraction)
    var recorderCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val searchBackdrop = if (upstreamLayer != null) {
        rememberLayerBackdrop(upstream = upstreamLayer) {
            drawRect(containerColor)
            val coords = recorderCoords
            if (coords != null && coords.isAttached) {
                with(upstreamLayer) {
                    drawBackdrop(
                        density = this@rememberLayerBackdrop,
                        coordinates = coords,
                        layerBlock = null,
                        downscaleFactor = 1,
                    )
                }
            }
            val a = veilMax * currentScroll().coerceIn(0f, 1f)
            if (a > 0f) drawRect(veilColor, alpha = a)
        }
    } else {
        null
    }

    Box(modifier) {
        if (blur && searchBackdrop != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .onGloballyPositioned { recorderCoords = it }
                    .layerBackdrop(searchBackdrop),
            )
        }
        content(if (blur) (searchBackdrop ?: upstream) else null)
    }
}

/**
 * 对齐 ColorOS 17 双行筛选顶栏：直接委托给 COUI 官方 [SearchFilterTopAppBar]，
 * 统一走库内 `twoRowAppBarMaterialRamp` 6 段渐进模糊蒙层与 `SharedTopStripBackdrop`。
 */
@Composable
fun CoboSearchFilterTopAppBar(
    filters: List<ChipTabData>? = null,
    selectedFilter: Int = 0,
    onFilterSelected: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    firstRowHeight: Dp = TwoRowTopAppBarDefaults.FirstRowHeight,
    filterRowHeight: Dp = TwoRowTopAppBarDefaults.SecondRowHeight,
    rowGap: Dp = TwoRowTopAppBarDefaults.SecondRowGap,
    leadingIcon: ImageVector? = null,
    onLeadingIconClick: () -> Unit = {},
    filterContentPadding: PaddingValues = PaddingValues(horizontal = 16.dp),
    containerColor: Color = pageContainerColor(),
    backdrop: Backdrop? = LocalBackdrop.current,
    scrollFraction: () -> Float = { 1f },
    filtersAlpha: () -> Float = { 1f },
    firstRow: @Composable () -> Unit,
) {
    val blur = blurEffectsEnabled()
    SearchFilterTopAppBar(
        filters = filters,
        selectedFilter = selectedFilter,
        onFilterSelected = onFilterSelected,
        modifier = modifier,
        firstRowHeight = firstRowHeight,
        filterRowHeight = filterRowHeight,
        rowGap = rowGap,
        leadingIcon = leadingIcon,
        onLeadingIconClick = onLeadingIconClick,
        filterContentPadding = filterContentPadding,
        containerColor = containerColor,
        backdrop = if (blur) backdrop else null,
        scrollFraction = scrollFraction,
        platformRenderer = false,
        filtersAlpha = filtersAlpha,
        searchRow = firstRow,
    )
}

/**
 * 对齐 ColorOS 17「与电脑互联」的双行分段顶栏：
 * 直接委托给 COUI 官方 [TwoRowSegmentTopAppBar]（`platformRenderer = false` 适配页面自录 `LayerBackdrop`）。
 */
@Composable
fun CoboTwoRowSegmentTopAppBar(
    title: String,
    tabs: List<String>,
    selectedTabIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    firstRowHeight: Dp = TwoRowTopAppBarDefaults.FirstRowHeight,
    titleColor: Color = COUITheme.colorScheme.onSurface,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    containerColor: Color = pageContainerColor(),
    backdrop: Backdrop? = LocalBackdrop.current,
    scrollFraction: () -> Float = { 1f },
    tabTestTag: String? = null,
    onTabReselected: ((Int) -> Unit)? = null,
) {
    val blur = blurEffectsEnabled()
    TwoRowSegmentTopAppBar(
        title = title,
        tabs = tabs,
        selectedTabIndex = selectedTabIndex,
        onTabSelected = onTabSelected,
        modifier = modifier,
        firstRowHeight = firstRowHeight,
        titleColor = titleColor,
        navigationIcon = navigationIcon,
        actions = actions,
        containerColor = containerColor,
        backdrop = if (blur) backdrop else null,
        scrollFraction = scrollFraction,
        platformRenderer = false,
        tabTestTag = tabTestTag,
        onTabReselected = onTabReselected,
    )
}
