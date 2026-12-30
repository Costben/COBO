package com.cobo.app.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.cobo.app.data.LandscapeLayoutMode
import com.cobo.app.data.MaxLandscapeFeedColumns
import com.cobo.app.data.MinLandscapeFeedColumns
import com.cobo.app.platform.PlatformOrientation
import com.cobo.app.platform.SafeAreaInsetsDp
import com.cobo.app.platform.rememberWindowSafeAreaInsets
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.abs

const val WideLayoutMinWidthDp = 600

/**
 * The page surface the system apps paint behind their cards: the theme's surface in the light
 * theme, `#303030` in the dark theme. COUI's dark `background` is `#1E1E1E`, which reads a full
 * step darker than the platform pages and leaves every card floating on a darker sheet.
 *
 * 开启「纯黑模式」后，深色下的页面底色改为纯黑（不混入任何灰）；卡片、胶囊、弹窗等其余元素
 * 仍走主题原色，所以只有背景这一层变黑。
 */
@Composable
fun pageContainerColor(): Color {
    val scheme = COUITheme.colorScheme
    if (LocalPureBlackMode.current && scheme.background.luminance() < 0.5f) return Color.Black
    return AppBarBlurOverlayDefaults.containerColor()
}

/**
 * 整页背景画布底色：自定义壁纸启用后透出下层壁纸，否则与 [pageContainerColor] 一致。
 */
@Composable
fun pageSurfaceColor(): Color =
    if (LocalFeedWallpaperActive.current) Color.Transparent else pageContainerColor()

/** 根窗口尺寸与横竖屏配置，供瀑布流首页与左右分栏详情页读取。 */
@Immutable
data class ScreenConfig(
    val screenWidth: Dp = 390.dp,
    val screenHeight: Dp = 844.dp,
    val isLandscape: Boolean = false,
    val isWide: Boolean = false,
    val isLargeDisplay: Boolean = false,
)

val LocalScreenConfig = staticCompositionLocalOf { ScreenConfig() }

/** 当前详情页是否正寄宿在双栏布局的右侧分栏内；为 true 时内部保持单列排版不再二次拆栏。 */
val LocalInDetailPane = staticCompositionLocalOf { false }

/** 根节点已替子树扣除的左右安全区（如 iPhone Duo 折叠态右侧垂直系统栏），防止子页面重复避让。 */
val LocalConsumedSideSafePadding = staticCompositionLocalOf { SafeAreaInsetsDp() }

/**
 * 判断当前窗口是否处于竖屏侧边垂直系统栏形态（如 iPhone Duo 折叠态：
 * 竖屏下左右 safe area 明显不对称且单侧 >= 24dp）。
 * 返回需要避让的物理左右边距 (leftDp, rightDp)；其余形态返回 (0f, 0f)。
 */
internal fun resolvePortraitSideBarSafePadding(
    isLandscape: Boolean,
    safeLeftDp: Float,
    safeRightDp: Float,
): Pair<Float, Float> {
    if (isLandscape) return 0f to 0f
    val maxSide = maxOf(safeLeftDp, safeRightDp)
    val diff = abs(safeLeftDp - safeRightDp)
    if (maxSide < 24f || diff < 16f) return 0f to 0f
    return safeLeftDp.coerceAtLeast(0f) to safeRightDp.coerceAtLeast(0f)
}

/** 横屏/侧边系统栏模式下左右安全区（刘海/挖孔、垂直系统栏与侧边手势导航条）的水平内边距。 */
@Composable
fun rememberHorizontalSafePadding(): PaddingValues {
    val direction = LocalLayoutDirection.current
    val insets = WindowInsets.displayCutout
        .union(WindowInsets.navigationBars)
        .union(WindowInsets.statusBars)
        .only(WindowInsetsSides.Horizontal)
        .asPaddingValues()
    val windowSafe = rememberWindowSafeAreaInsets()
    val consumed = LocalConsumedSideSafePadding.current
    val rawLeft = maxOf(insets.calculateLeftPadding(direction), windowSafe.left)
    val rawRight = maxOf(insets.calculateRightPadding(direction), windowSafe.right)
    val remainingLeft = (rawLeft - consumed.left).coerceAtLeast(0.dp)
    val remainingRight = (rawRight - consumed.right).coerceAtLeast(0.dp)
    return if (direction == LayoutDirection.Rtl) {
        PaddingValues(start = remainingRight, end = remainingLeft)
    } else {
        PaddingValues(start = remainingLeft, end = remainingRight)
    }
}

/** 横屏单列瀑布流居中留白，同时保留左右安全区。 */
@Composable
fun rememberSingleColumnHorizontalPadding(
    basePadding: Dp = 12.dp,
    maxContentWidth: Dp = 720.dp,
): PaddingValues {
    val safe = rememberHorizontalSafePadding()
    val direction = LocalLayoutDirection.current
    val config = LocalScreenConfig.current
    val extra = if ((config.isWide || config.isLandscape) && config.screenWidth > maxContentWidth) {
        (config.screenWidth - maxContentWidth) / 2f
    } else {
        0.dp
    }
    return PaddingValues(
        start = maxOf(basePadding + safe.calculateLeftPadding(direction), extra),
        end = maxOf(basePadding + safe.calculateRightPadding(direction), extra),
    )
}

/** 根据宽屏布局与折叠屏模式解析默认屏幕方向。 */
fun resolveAppOrientation(
    allowLandscape: Boolean,
    foldableMode: Boolean,
    isLargeDisplay: Boolean,
): PlatformOrientation = when {
    !allowLandscape -> PlatformOrientation.Portrait
    foldableMode && !isLargeDisplay -> PlatformOrientation.Portrait
    else -> PlatformOrientation.Unspecified
}

/** 根据窗口宽度、宽屏布局开关与折叠屏模式判断是否启用宽屏排版。 */
fun resolveEffectiveWide(
    windowWidthDp: Float,
    allowLandscape: Boolean,
    foldableMode: Boolean,
    isLargeDisplay: Boolean,
): Boolean {
    if (!allowLandscape) return false
    if (foldableMode && !isLargeDisplay) return false
    return windowWidthDp >= WideLayoutMinWidthDp
}

/** 夹紧宽屏瀑布流列数到有效范围（1~4 列）。 */
internal fun resolveWaterfallColumns(configuredColumns: Int): Int =
    configuredColumns.coerceIn(MinLandscapeFeedColumns, MaxLandscapeFeedColumns)

/** 当前窗口是否应在主页使用横屏瀑布流布局。 */
internal fun shouldUseWaterfallFeed(
    isLandscape: Boolean,
    mode: LandscapeLayoutMode,
): Boolean = isLandscape && mode == LandscapeLayoutMode.Waterfall

/** 当前窗口是否应在根容器启用左右双栏（左列表 + 右详情/提示）。 */
internal fun shouldUseDualPane(
    isWide: Boolean,
    mode: LandscapeLayoutMode,
): Boolean = isWide && mode == LandscapeLayoutMode.DualPane

/** 微博页所在的主标签页下标；「消息」「我」在它右边。 */
internal const val WeiboMainTabIndex = 0

/**
 * 根容器是否启用左右双栏。
 *
 * 横屏布局模式只作用于微博页：「消息」与「我」页在宽屏下始终双栏，
 * 微博页才由用户在「瀑布流 / 双栏」之间选择。
 */
internal fun resolveDualPane(
    isWide: Boolean,
    mode: LandscapeLayoutMode,
    mainTab: Int,
    waterfallSinglePaneOtherTabs: Boolean = false,
): Boolean = isWide && when {
    mode == LandscapeLayoutMode.DualPane -> true
    mainTab == WeiboMainTabIndex -> false
    else -> !waterfallSinglePaneOtherTabs
}

/** 详情页是否应拆分为左正文、右评论/转发区的横屏分栏。 */
internal fun shouldSplitDetailScreen(
    isLandscape: Boolean,
    inDetailPane: Boolean,
    mode: LandscapeLayoutMode,
): Boolean = isLandscape && !inDetailPane && mode == LandscapeLayoutMode.Waterfall

/** 双栏模式下主壳底部导航栏的水平放置位置。 */
internal enum class DualPaneBottomBarPlacement {
    WindowCenter,
    LeftPaneCenter,
}

/** 右侧分栏中的页面是否自带底部工具栏或输入框，决定主壳底栏是否退回左侧栏居中。 */
internal fun Route.hasOwnBottomBarInDetailPane(): Boolean =
    this is Route.Chat || this is Route.Detail || this is Route.Web || this is Route.Vote

/**
 * 双栏模式下左侧栏能完整容纳带双侧附件悬浮底栏（3 个主标签 + 双侧 56dp 附件球及间距）的最小宽度。
 * 固定开销为外边距 16×2 + 双侧附件 (56+12)×2 + 胶囊内边距 12×2 + 项间距 8×2 = 208dp，
 * 320dp 可为每个主标签保留约 37dp 宽度，避免竖屏平板上标签与图标严重挤压。
 */
internal const val MinDualPaneBottomBarLeftPaneWidthDp = 320f

internal fun shouldAutoCenterNarrowDualPaneBottomBar(leftPaneWidthDp: Float): Boolean =
    leftPaneWidthDp < MinDualPaneBottomBarLeftPaneWidthDp

internal fun shouldScopeMainShellLayerToLeftPane(
    tab: Int,
    hasDualPaneGeometry: Boolean,
): Boolean = tab != WeiboMainTabIndex && hasDualPaneGeometry

// C1: iPhone Duo 展开横屏在瀑布流常驻双栏宿主下，主壳占满全窗宽，必须同样避让侧边垂直系统栏。
internal fun shouldApplyRouteSideSafePadding(
    verticalRailActive: Boolean,
    inPane: Boolean,
    isRightPaneEntry: Boolean,
    fullWidthInSplitHost: Boolean,
    routeFullBleed: Boolean,
    sideSafeLeftDp: Float,
    sideSafeRightDp: Float,
): Boolean = verticalRailActive &&
    (!inPane || isRightPaneEntry || fullWidthInSplitHost) &&
    !routeFullBleed &&
    (sideSafeLeftDp > 0f || sideSafeRightDp > 0f)

// C1: 常驻双栏宿主避让起始侧垂直栏时，主壳内左栏宽度扣除起始侧留白以与分栏中线对齐。
internal fun resolveMainShellLeftPaneWidthDp(
    listPaneWidthDp: Float,
    verticalRailActive: Boolean,
    rootStartPadDp: Float,
): Float = if (verticalRailActive) {
    (listPaneWidthDp - rootStartPadDp).coerceAtLeast(1f)
} else {
    listPaneWidthDp
}

internal fun resolveDualPaneBottomBarPlacement(
    dualPaneLayout: Boolean,
    topRightPaneRoute: Route?,
    alwaysCentered: Boolean = true,
    leftPaneWidthDp: Float = Float.POSITIVE_INFINITY,
): DualPaneBottomBarPlacement {
    if (!dualPaneLayout) return DualPaneBottomBarPlacement.WindowCenter
    if (!alwaysCentered && !shouldAutoCenterNarrowDualPaneBottomBar(leftPaneWidthDp)) {
        return DualPaneBottomBarPlacement.LeftPaneCenter
    }
    return if (topRightPaneRoute?.hasOwnBottomBarInDetailPane() == true) {
        DualPaneBottomBarPlacement.LeftPaneCenter
    } else {
        DualPaneBottomBarPlacement.WindowCenter
    }
}

/** 双栏无垂直栏模式下将左侧主壳悬浮底栏提升到全窗层渲染的宿主。 */
@Stable
class DualPaneBottomBarHost {
    var content by mutableStateOf<(@Composable () -> Unit)?>(null)
    var leftPaneBackdrop by mutableStateOf<LayerBackdrop?>(null)
}

val LocalDualPaneBottomBarHost = staticCompositionLocalOf<DualPaneBottomBarHost?> { null }

/** 双栏底栏全窗居中时为右侧无自有底栏的列表页补充的底部滚动留白。 */
val LocalDualPaneBottomBarClearance = staticCompositionLocalOf { 0.dp }

/**
 * 瀑布流模式下「微博」保持全宽、「消息/我」保持双栏左栏时，供主壳内部按页签分别套用
 * 对应宽度与顶栏避让参数的几何信息，确保切换页签时主壳不会重建且能完整播放淡入淡出过渡。
 */
internal data class MainShellDualPaneGeometry(
    val leftPaneWidth: Dp,
    val leftPaneExpandedInlineHeader: com.cobo.app.platform.ExpandedInlineHeaderSpec?,
    val leftPaneConsumedSideSafe: com.cobo.app.platform.SafeAreaInsetsDp,
    val leftPaneVerticalRailActive: Boolean,
)

internal val LocalMainShellDualPaneGeometry = staticCompositionLocalOf<MainShellDualPaneGeometry?> { null }
