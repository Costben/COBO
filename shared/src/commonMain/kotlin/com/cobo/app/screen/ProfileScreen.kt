package com.cobo.app.screen

import com.cobo.app.platform.PlatformBackHandler
import com.cobo.app.platform.SynchronizedMap
import com.cobo.app.platform.copyToClipboard
import com.cobo.app.platform.currentAppVersionCode
import com.cobo.app.platform.currentAppVersionName
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.formatEpochMillis
import com.cobo.app.platform.logDebug
import com.cobo.app.platform.platformDeviceManufacturer
import com.cobo.app.platform.platformDeviceModel
import com.cobo.app.platform.platformOsVersion
import com.cobo.app.platform.setStatusBarDarkIcons
import com.cobo.app.platform.urlEncode
import com.cobo.app.data.compactThrowableSummary

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Velocity
import com.cobo.app.ui.LocalRouteTransition
import com.cobo.app.ui.isDarkTheme
import com.cobo.app.ui.rememberIsTopRoute
import io.github.suqi8.coui.kmp.theme.LocalContentColor
import io.github.suqi8.coui.kmp.utils.CouiSystemBarsEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cobo.app.App
import com.cobo.app.data.ContentFilters
import com.cobo.app.data.DetailInitialSection
import com.cobo.app.data.FollowTag
import com.cobo.app.data.FollowTags
import com.cobo.app.data.MeIconStyle
import com.cobo.app.data.FanGroup
import com.cobo.app.data.JoinGroupOutcome
import com.cobo.app.data.MediaWallItem
import com.cobo.app.data.MediaWallMonthGroup
import com.cobo.app.data.MediaWallPostCluster
import com.cobo.app.data.MediaWallYearMonth
import com.cobo.app.data.Membership
import com.cobo.app.data.MuteUserMode
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.Pic
import com.cobo.app.data.ProfileDetail
import com.cobo.app.data.ProfileGroupSelection
import com.cobo.app.data.ProfileHeaderStyle
import com.cobo.app.data.ProfileMediaAccessWindow
import com.cobo.app.data.ProfileMoreMenuItem
import com.cobo.app.data.ProfileRenameRecord
import com.cobo.app.data.ReadLater
import com.cobo.app.data.RelationKind
import com.cobo.app.data.Status
import com.cobo.app.data.Updater
import com.cobo.app.data.User
import com.cobo.app.data.UserRemarks
import com.cobo.app.data.VerifiedKind
import com.cobo.app.data.WEIBO_PROFILE_EDIT_URL
import com.cobo.app.data.computeProfileRenameStatus
import com.cobo.app.data.findMediaWallJumpTarget
import com.cobo.app.data.groupMediaWallItemsByMonth
import com.cobo.app.data.mediaWallDedupToken
import com.cobo.app.data.mergeUserPreview
import com.cobo.app.data.peekUserPreview
import com.cobo.app.data.prepareMediaWallData
import com.cobo.app.data.resolveEffectiveMediaAccessRange
import com.cobo.app.data.resolveMediaWallItemYearMonth
import com.cobo.app.data.resolveStickyMediaMonthSectionFast
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.MeIconTint
import com.cobo.app.ui.MeIcons
import com.cobo.app.ui.NavState
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.TopBarBounds
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.isDarkTheme
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.recordTopStrip
import com.cobo.app.ui.rememberOffscreenCachedLayerBackdrop
import com.cobo.app.ui.rememberSharedTopStripBackdrop
import com.cobo.app.ui.LocalActiveFeedWallpaper
import com.cobo.app.ui.LocalFeedWallpaperActive
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.wallpaperCardColors
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.LocalVerticalRailBleedSlot
import com.cobo.app.ui.LocalVerticalRailCameraCenterY
import com.cobo.app.ui.LocalVerticalRailTopOffset
import com.cobo.app.ui.PublishRailAnchoredPopup
import com.cobo.app.ui.VerticalRailInlineSearchSlot
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.VerticalRailButton
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.verticalRailPopupPositionProvider
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.rememberBarDensity
import com.cobo.app.ui.reportTopBarBottom
import com.cobo.app.ui.topBarScrollPx
import com.cobo.app.ui.LocalImageOrigins
import com.cobo.app.ui.LocalBottomBarBounds
import com.cobo.app.ui.LocalCoverTopBarOverlay
import com.cobo.app.ui.LocalTopBarBounds
import com.cobo.app.ui.attachToRow
import com.cobo.app.ui.recordCoverOverlayPart
import com.cobo.app.ui.recordCoverTopBar
import com.cobo.app.ui.rememberCoverTopBarOverlay
import com.cobo.app.ui.rememberExpandOrigin
import com.cobo.app.ui.imageOrigin
import com.cobo.app.ui.Route
import com.cobo.app.ui.expandOrigin
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.CoboFeedCardSurface
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.FoldableIntroText
import com.cobo.app.ui.components.FollowTagBadge
import com.cobo.app.ui.components.GenderBadge
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.MemberBadge
import com.cobo.app.ui.components.ProfileEditDialog
import com.cobo.app.ui.components.ProfileGroupDialogHost
import com.cobo.app.ui.components.ProfileInfoDialog
import com.cobo.app.ui.components.ProfileQrDialog
import com.cobo.app.ui.components.StatusCard
import com.cobo.app.ui.components.VerifiedBadge
import com.cobo.app.ui.components.VerifiedMiniIcon
import com.cobo.app.ui.components.CoboFullPagePullToRefresh
import com.cobo.app.ui.components.FullPageRefreshHoldMillis
import com.cobo.app.ui.components.FullPageRefreshTexts
import com.cobo.app.ui.components.MediaClusterSheet
import com.cobo.app.ui.components.MediaMonthPickerDialog
import com.cobo.app.ui.components.MediaStickyMonthPill
import com.cobo.app.ui.components.MediaWallFooter
import com.cobo.app.ui.components.MediaWallFooterState
import com.cobo.app.ui.components.mediaAlbumGridItems
import com.cobo.app.ui.components.mediaAlbumStaggeredItems
import com.cobo.app.ui.components.mediaWallGridSkeletonItems
import com.cobo.app.ui.components.mediaWallWaterfallSkeletonItems
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.components.fmtCount
import com.cobo.app.ui.components.performToggleFeedback
import com.cobo.app.ui.components.rememberCoboShimmerColors
import com.cobo.app.ui.components.rememberCoboShimmerProgress
import com.cobo.app.ui.components.shimmerPlaceholder
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Button
import io.github.suqi8.coui.kmp.basic.ButtonDefaults
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.CapsuleOutlineShape
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.HighlightedIconButtonDefaults
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.MarqueeText
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.StickySegmentTabBarOverlay
import io.github.suqi8.coui.kmp.basic.StickyTwoRowBarUnderlay
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Filter
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshState
import io.github.suqi8.coui.kmp.basic.FullPageRefreshState
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.RegisterScrollToTopHeaderReset
import androidx.compose.ui.layout.onSizeChanged
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldDefaults
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.ProvideAppBarMaterialRecorder
import io.github.suqi8.coui.kmp.basic.couiGlassSurface
import io.github.suqi8.coui.kmp.basic.rememberAppBarVeiledBackdrop
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.basic.scrollToTopOnTap
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.basic.ArrowUpDown
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Community
import io.github.suqi8.coui.kmp.icon.extended.Ok
import io.github.suqi8.coui.kmp.icon.extended.Undo
import io.github.suqi8.coui.kmp.icon.solid.HeartFill
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job

internal data class CoverContrast(
    val useWhiteContent: Boolean = false,
)

/**
 * 判断封面裁切绘制区中 `[bandTopPx, bandBottomPx]` 这一横条叠完顶部 30% 黑色遮罩后是否偏深：
 * 用于个人主页和“我”页未滚动离开封面时，自适应把顶部文字与状态栏图标反色为白色。
 */
internal fun isCoverCropBandDark(
    width: Int,
    height: Int,
    pixelAt: (x: Int, y: Int) -> Int,
    containerWidthPx: Float,
    containerHeightPx: Float,
    bandTopPx: Float,
    bandBottomPx: Float,
    overlayAlpha: Float = 0.3f,
): Boolean {
    if (width <= 0 || height <= 0 || containerWidthPx <= 0f || containerHeightPx <= 0f) return false
    val clampedTop = bandTopPx.coerceIn(0f, containerHeightPx)
    val clampedBottom = bandBottomPx.coerceIn(0f, containerHeightPx)
    if (clampedBottom <= clampedTop) return false

    val scale = maxOf(containerWidthPx / width.toFloat(), containerHeightPx / height.toFloat())
    val drawnW = width * scale
    val drawnH = height * scale
    val offsetX = (containerWidthPx - drawnW) / 2f
    val offsetY = (containerHeightPx - drawnH) / 2f
    val factor = (1f - overlayAlpha).coerceIn(0f, 1f).toDouble()

    val cols = 12
    val rows = 6
    var sum = 0.0
    var count = 0
    for (rIdx in 0 until rows) {
        val sy = clampedTop + (clampedBottom - clampedTop) * ((rIdx + 0.5f) / rows)
        val py = ((sy - offsetY) / scale).toInt().coerceIn(0, height - 1)
        for (cIdx in 0 until cols) {
            val sx = containerWidthPx * ((cIdx + 0.5f) / cols)
            val px = ((sx - offsetX) / scale).toInt().coerceIn(0, width - 1)
            val argb = pixelAt(px, py)
            val red = ((argb ushr 16) and 0xFF) * factor
            val green = ((argb ushr 8) and 0xFF) * factor
            val blue = (argb and 0xFF) * factor
            sum += (0.299 * red + 0.587 * green + 0.114 * blue) / 255.0
            count++
        }
    }
    return count > 0 && (sum / count) < 0.48
}

@Composable
internal fun rememberCoverContrast(
    coverUrl: String?,
    @Suppress("UNUSED_PARAMETER") topBarHeight: Dp,
    active: Boolean,
    manageStatusBar: Boolean,
): CoverContrast {
    val effective = if (active && !coverUrl.isNullOrBlank()) CoverContrast(useWhiteContent = true) else CoverContrast()
    val darkTheme = isDarkTheme()
    val lightStatusBars = !(darkTheme || effective.useWhiteContent)
    val profileTransition = LocalRouteTransition.current
    CouiSystemBarsEffect(
        darkStatusBarIcons = lightStatusBars,
        darkNavigationBarIcons = !darkTheme,
        active = { manageStatusBar && profileTransition?.exiting?.invoke() != true },
    )
    return effective
}

@Composable
fun ProfileScreen(nav: NavState, uid: String?) {
    val key = uid.orEmpty()
    val tag = FollowTags[key]
    val haptic = LocalHapticFeedback.current
    val tabState = remember(uid) { initialProfileTabState(uid) }
    val initialPreviewUser = remember(tabState) { tabState.user }
    // 顶栏的「更多」菜单要用到头像和昵称（二维码弹窗），进入首帧优先复用内存预览避免闪白/加载中。
    var profileUser by remember(uid) { mutableStateOf(initialPreviewUser) }
    var editProfileOpen by remember(uid) { mutableStateOf(false) }
    val blur = blurEffectsEnabled()
    val backdrop = rememberOffscreenCachedLayerBackdrop(blur)
    val barDensity = rememberBarDensity()
    val density = LocalDensity.current
    val firstRowHeight = TopAppBarDefaults.SmallTopAppBarCenterHeight
    val topBarHeight = pinnedHeight(firstRowHeight)
    val statusBarPx = WindowInsets.statusBars.getTop(density).toFloat()
    val tabDockedTopPx = statusBarPx + with(barDensity) {
        (firstRowHeight + TwoRowTopAppBarDefaults.SecondRowGap).toPx()
    }
    val tabDockedBottomPx = tabDockedTopPx + with(barDensity) {
        (TabRowDefaults.TabRowWithContourHeight + TwoRowTopAppBarDefaults.SecondRowBottom).toPx()
    }
    val listState = rememberLazyListState()
    val topBarBounds = remember { TopBarBounds() }
    val coverTopBarOverlay = rememberCoverTopBarOverlay()
    val profileOrigins = LocalImageOrigins.current
    var activeCoverUrl by remember(uid) { mutableStateOf(initialPreviewUser?.covers?.firstOrNull()) }
    val barAlpha by remember(tabState, listState, barDensity) {
        derivedStateOf {
            val scrolled = tabState.effectiveScrollOffsetPx(listState)
            AppBarBlurOverlayDefaults.scrollAlpha(scrolled, barDensity)
        }
    }
    val scrollAlpha = { barAlpha }
    val scrolledPastCover by remember(scrollAlpha) {
        derivedStateOf { scrollAlpha() >= 0.45f }
    }
    val isTopRoute = rememberIsTopRoute(nav)
    val coverContrast = rememberCoverContrast(
        coverUrl = activeCoverUrl,
        topBarHeight = topBarHeight,
        active = !scrolledPastCover,
        manageStatusBar = isTopRoute,
    )
    val titleColor = if (coverContrast.useWhiteContent) Color.White else COUITheme.colorScheme.onSurface
    val animatedTitleColor by animateColorAsState(
        targetValue = titleColor,
        animationSpec = tween(durationMillis = 50),
        label = "profileTitleColor",
    )
    val railActive = LocalVerticalRailActive.current
    val railCameraCenterY = LocalVerticalRailCameraCenterY.current
    val railTopOffset = LocalVerticalRailTopOffset.current
    var railFilterExpanded by remember(uid) { mutableStateOf(false) }
    var railMoreExpanded by remember(uid) { mutableStateOf(false) }
    var railFilterBounds by remember { mutableStateOf(IntRect.Zero) }
    var railMoreBounds by remember { mutableStateOf(IntRect.Zero) }
    val resolvedUidForActions = uid.orEmpty().ifBlank { App.repo.session?.uid.orEmpty() }
    val dmTargetUid = profileUser?.id?.takeIf { it.isNotBlank() }
        ?: tabState.resolvedUid?.takeIf { it.isNotBlank() }
        ?: resolvedUidForActions
    val canDirectMessage = shouldShowProfileDirectMessageAction(
        targetUid = dmTargetUid,
        sessionUid = App.repo.session?.uid,
        guest = App.repo.guest,
    )
    val dmPlacement = resolveProfileDirectMessagePlacement(
        headerStyle = App.settings.profileHeaderStyle,
        canDirectMessage = canDirectMessage,
    )
    val openDirectMessage: () -> Unit = {
        resolveProfileDirectMessageRoute(
            targetUid = dmTargetUid,
            user = profileUser,
            remark = UserRemarks[dmTargetUid],
        )?.let { nav.push(it) }
    }
    val copyDiagAction: () -> Unit = {
        val report = tabState.exportDiagText(
            targetUid = tabState.resolvedUid ?: uid,
            appInfo = "${currentAppVersionName()}(${currentAppVersionCode()}) ${platformDeviceManufacturer()} ${platformDeviceModel()} OS ${platformOsVersion()}",
            sessionSummary = App.repo.profileSessionDiagnosticSummary(),
        )
        copyToClipboard(report, "profile_diag")
        App.toast("已复制主页加载日志")
    }
    // 顶部组放返回与搜索（展开搜索时原地切为深色 ×，搜索栏在顶栏内部原生 COUI 展开）；
    // 右下角放两个独立 COUI 玻璃圆钮：筛选与更多（不使用 actionPill 长胶囊）。
    PublishVerticalRailTopButtons(
        ownerKey = "profile",
        topButtons = if (tabState.searchExpanded) {
            listOf(
                VerticalRailButton(
                    icon = COUIIcons.Close,
                    contentDescription = "关闭搜索",
                    active = true,
                    slotKey = "profile_close_search",
                    onClick = { tabState.cancelSearch() },
                ),
            )
        } else {
            listOf(
                backRailButton { nav.pop() },
                VerticalRailButton(
                    icon = COUIIcons.Search,
                    contentDescription = "搜索微博",
                    slotKey = "profile_search",
                    onClick = {
                        railFilterExpanded = false
                        railMoreExpanded = false
                        tabState.openSearch()
                    },
                ),
            )
        },
        bottomButtons = listOf(
            VerticalRailButton(
                icon = COUIIcons.Filter,
                contentDescription = "微博筛选",
                tint = if (tabState.filter.sheetFilterActive || railFilterExpanded) {
                    COUITheme.colorScheme.primary
                } else {
                    Color.Unspecified
                },
                slotKey = "end",
                onBoundsChanged = { railFilterBounds = it },
                onClick = {
                    railMoreExpanded = false
                    railFilterExpanded = !railFilterExpanded
                },
            ),
            VerticalRailButton(
                icon = COUIIcons.More,
                contentDescription = "更多",
                slotKey = "fusion",
                onBoundsChanged = { railMoreBounds = it },
                onClick = {
                    railFilterExpanded = false
                    railMoreExpanded = !railMoreExpanded
                },
            ),
        ),
    )
    val bleedSlot = LocalVerticalRailBleedSlot.current
    val useBleedCover = bleedSlot != null
    val feedWallpaperActive = LocalFeedWallpaperActive.current
    val bleedTopBarColor = pageContainerColor()
    // 折叠态外屏下，将封面下沿分隔线精准贴合系统三合一状态胶囊底切线（约 157.5–158pt），消除胶囊底部探出白底，同时与返回键顶边（160pt）留出 2pt 干净间距。
    val duoAlignedCoverHeight: Dp? = if (useBleedCover && railCameraCenterY != null && railTopOffset > 0.dp) {
        (railTopOffset - 2.0.dp).coerceAtLeast(topBarHeight + ProfileAvatarOverlap + 16.dp)
    } else {
        null
    }
    val bleedBaseHeightPx = with(LocalDensity.current) {
        (duoAlignedCoverHeight ?: (topBarHeight + ProfileCoverExtraHeight)).roundToPx()
    }
    if (bleedSlot != null) {
        val bleedScheme = COUITheme.colorScheme
        val bleedDividerColor = bleedScheme.dividerLine
        val bleedCoverUrl = activeCoverUrl
        val bleedHasCover = !bleedCoverUrl.isNullOrBlank()
        val bleedContent: @Composable () -> Unit = {
            Box(Modifier.fillMaxSize()) {
                // 方案 A：封面背景层铺满真实物理屏宽（穿过右侧 84pt 垂直系统栏），
                // 在布局阶段同步读取滚动与下拉拉伸偏移，零逐帧重组（C1）。
                Box(
                    Modifier
                        .fillMaxWidth()
                        .layout { measurable, constraints ->
                            val stretchPx = tabState.pullDragPxProvider() + tabState.topBouncePx
                            val scrollPx = if (tabState.usingTabbedLayout) {
                                tabState.headerCollapsePx
                            } else if (listState.firstVisibleItemIndex > 0) {
                                Float.MAX_VALUE
                            } else {
                                listState.firstVisibleItemScrollOffset.toFloat()
                            }
                            val h = (bleedBaseHeightPx + stretchPx.roundToInt()).coerceAtLeast(0)
                            val y = if (scrollPx == Float.MAX_VALUE) -h else -scrollPx.roundToInt()
                            val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth, h))
                            layout(placeable.width, placeable.height) {
                                placeable.place(0, y)
                            }
                        }
                        .drawWithContent {
                            drawContent()
                            val stroke = CoverDivider.toPx()
                            drawLine(
                                color = bleedDividerColor,
                                start = Offset(0f, size.height - stroke / 2),
                                end = Offset(size.width, size.height - stroke / 2),
                                strokeWidth = stroke,
                            )
                        }
                        .background(
                            if (isDarkTheme()) {
                                Brush.linearGradient(listOf(Color(0xFF2B2C30), Color(0xFF1F2024)))
                            } else {
                                Brush.linearGradient(listOf(Color(0xFFE7E9EC), Color(0xFFD9DCE2)))
                            },
                        ),
                ) {
                    if (bleedHasCover) {
                        val bleedOrigins = LocalImageOrigins.current
                        Crossfade(
                            targetState = bleedCoverUrl,
                            animationSpec = tween(ProfileCoverCarouselAnimMillis),
                            label = "bleedCover",
                        ) { url ->
                            if (!url.isNullOrBlank()) {
                                AsyncImage(
                                    model = url,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    onSuccess = { state ->
                                        bleedOrigins.putCacheKey(url, state.result.memoryCacheKey)
                                    },
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.14f)))
                        // 右上角轻度保护渐暗，保证右侧垂直系统栏的时间与信号环在封面高光处依旧清晰。
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        0.52f to Color.Transparent,
                                        1.0f to Color.Black.copy(alpha = 0.22f),
                                    ),
                                ),
                        )
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        0.0f to Color.Black.copy(alpha = 0.24f),
                                        0.55f to Color.Transparent,
                                    ),
                                ),
                        )
                    }
                }
                // 上滑吸顶后用底边羽化渐变无缝延伸顶栏至最右侧，避免出现纯色硬边白条。
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(topBarHeight + 18.dp)
                        .graphicsLayer { alpha = scrollAlpha().coerceIn(0f, 1f) }
                        .background(
                            Brush.verticalGradient(
                                0.0f to bleedTopBarColor.copy(alpha = 0.94f),
                                0.62f to bleedTopBarColor.copy(alpha = 0.78f),
                                1.0f to Color.Transparent,
                            ),
                        ),
                )
            }
        }
        SideEffect { bleedSlot.value = bleedContent }
        DisposableEffect(bleedSlot) {
            onDispose { bleedSlot.value = null }
        }
    }
    PlatformBackHandler(enabled = tabState.searchExpanded) { tabState.cancelSearch() }
    val hasWallpaper = LocalActiveFeedWallpaper.current != null
    val wallpaperBackdrop = rememberLayerBackdrop()
    val followBackdrop = if (blur && hasWallpaper && !useBleedCover) wallpaperBackdrop else null
    val tabBandTopPx = with(density) { ProfileTabBandTop.toPx() }
    val dockedStripBottomPx = (tabDockedBottomPx + with(barDensity) { (TwoRowTopAppBarDefaults.ExtraHeight + 16.dp).toPx() }).roundToInt()
    val tabOverlaySpanPx = with(barDensity) { (TabRowDefaults.TabRowWithContourHeight + 24.dp).toPx() }
    val topStrip = rememberSharedTopStripBackdrop(
        source = backdrop,
        enabled = blur && !tabState.searchExpanded,
        stripHeightPx = {
            if (tabState.baseHeaderHeightPx <= 0) {
                dockedStripBottomPx
            } else {
                val currentTabTopPx = tabState.tabCurrentTopPx(tabBandTopPx, tabDockedTopPx)
                if (currentTabTopPx <= tabDockedTopPx + 1f) {
                    dockedStripBottomPx
                } else {
                    maxOf(
                        dockedStripBottomPx,
                        (((currentTabTopPx + tabOverlaySpanPx).roundToInt() + 255) / 256) * 256,
                    )
                }
            }
        },
    )
    val topBarBackdrop = if (blur) topStrip.backdrop else null
    Box(Modifier.fillMaxSize().background(if (useBleedCover) Color.Transparent else pageSurfaceColor())) {
        if (followBackdrop != null) {
            Box(Modifier.matchParentSize().layerBackdropIf(true, wallpaperBackdrop)) {
                WallpaperBackdropLayer()
            }
        }
        // 内容铺到顶栏底下，滚动后顶栏的渐变玻璃才渐入；未滑动时完全透明不模糊封面。
        CompositionLocalProvider(
            LocalTopBarBounds provides topBarBounds,
            LocalCoverTopBarOverlay provides coverTopBarOverlay,
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .then(if (blur) Modifier.recordTopStrip(topStrip) else Modifier)
                    .layerBackdropIf(blur, backdrop),
            ) {
                if (useBleedCover && !feedWallpaperActive) {
                    // 仅在封面底边以下铺设不透明底色：既保持上方封面穿透至右侧垂直栏（方案 A），
                    // 又消除 backdrop 录到 alpha=0 透明空洞导致的顶栏/搜索栏/标签栏脏灰模糊与右边缘阶梯切缝（C1）。
                    Box(
                        Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val stretchPx = tabState.pullDragPxProvider() + tabState.topBouncePx
                                val scrollPx = if (tabState.usingTabbedLayout) {
                                    tabState.headerCollapsePx
                                } else if (listState.firstVisibleItemIndex > 0) {
                                    Float.MAX_VALUE
                                } else {
                                    listState.firstVisibleItemScrollOffset.toFloat()
                                }
                                val coverBottomPx = if (scrollPx == Float.MAX_VALUE) {
                                    0f
                                } else {
                                    (bleedBaseHeightPx + stretchPx - scrollPx).coerceAtLeast(0f)
                                }
                                if (coverBottomPx < size.height) {
                                    drawRect(
                                        color = bleedTopBarColor,
                                        topLeft = Offset(0f, coverBottomPx),
                                        size = Size(size.width, size.height - coverBottomPx),
                                    )
                                }
                            },
                    )
                }
                if (!useBleedCover) WallpaperBackdropLayer()
                CompositionLocalProvider(LocalBackdrop provides null) {
                    ProfileContent(
                        nav = nav,
                        uid = uid,
                        modifier = Modifier.fillMaxSize(),
                        topInset = topBarHeight,
                        tabDockedTopPx = tabDockedTopPx,
                        tabDockedBottomPx = tabDockedBottomPx,
                        listState = listState,
                        state = tabState,
                        onActiveCover = { activeCoverUrl = it },
                        onUser = { profileUser = it },
                        onEditProfile = { editProfileOpen = true },
                        followBackdrop = followBackdrop,
                        carouselActive = isTopRoute,
                    )
                }
            }
        }

        // 双行连续玻璃顶栏材质（单行 -> 双行零下凹渐进过渡），位于 layerBackdrop 之外，
        // 第二行置空 Spacer 且关闭顶栏默认滚动回顶手势，确保未吸顶时下层封面/关注按钮完全可点。
        val row1Backdrop = rememberAppBarVeiledBackdrop(
            scrollFraction = scrollAlpha,
            containerColor = pageContainerColor(),
            backdrop = topBarBackdrop,
        )
        ProvideAppBarMaterialRecorder(null) {
            ProfileTwoRowBarUnderlay(
                tabState = tabState,
                firstRowHeight = firstRowHeight,
                tabDockedTopPx = tabDockedTopPx,
                backdrop = topBarBackdrop,
                row1Alpha = scrollAlpha,
                topBarBounds = topBarBounds,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
            )
        }

        // 吸顶分段标签栏直接挂在全屏根 Box，避免未吸顶时被顶栏自身高度裁切而无法点击。
        ProfileFloatingTabBar(
            tabState = tabState,
            tabDockedTopPx = tabDockedTopPx,
            backdrop = topBarBackdrop,
            row1Alpha = scrollAlpha,
        )

        CompositionLocalProvider(
            LocalBackdrop provides (row1Backdrop ?: topBarBackdrop),
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .recordCoverTopBar(coverTopBarOverlay) {
                            val viewing = profileOrigins.viewing
                            viewing != null && viewing in coverTopBarOverlay.coverUrls
                        }
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                        .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                        .then(if (!tabState.searchExpanded) Modifier.scrollToTopOnTap() else Modifier),
                ) {
                    val foldSearchToMore = App.settings.profileFoldSearchToMore
                    val foldFilterToMore = App.settings.profileFoldFilterToMore
                    val topBarAvatarCapsule = App.settings.profileTopBarAvatarCapsule
                    val filterGroupByTime = App.settings.profileMediaGroupByTime
                    val filterWaterfallAggregate = App.settings.profileMediaWaterfallAggregate
                    val topBarNickname = resolveProfileTopBarNickname(profileUser, UserRemarks[dmTargetUid])
                    val titleMorphStartPx = with(density) { (ProfileCoverExtraHeight - 8.dp).toPx() }
                    val titleMorphEndPx = with(density) { (ProfileCoverExtraHeight + 48.dp).toPx() }
                    val titleMorphProgress = remember(
                        tabState,
                        listState,
                        titleMorphStartPx,
                        titleMorphEndPx,
                        topBarNickname,
                    ) {
                        derivedStateOf {
                            if (topBarNickname.isBlank()) {
                                0f
                            } else {
                                resolveProfileTopBarTitleMorph(
                                    scrollOffsetPx = tabState.effectiveScrollOffsetPx(listState),
                                    startPx = titleMorphStartPx,
                                    endPx = titleMorphEndPx,
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(firstRowHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        val profileTitleContent: @Composable () -> Unit = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (!railActive) {
                                    BackIconButton { nav.pop() }
                                    Spacer(Modifier.width(TopAppBarDefaults.NavigationIconGap))
                                }
                                val titleTextSp = with(LocalDensity.current) { TopAppBarDefaults.ToolbarTitleTextSize.toSp() }
                                val titleSlidePx = with(LocalDensity.current) { 10.dp.toPx() }
                                val capsuleBackdrop = LocalBackdrop.current
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .padding(end = TopAppBarDefaults.ActionIconGap),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    val defaultTitleAlpha = { (1f - titleMorphProgress.value * 1.35f).coerceIn(0f, 1f) }
                                    val scrolledTitleAlpha = { ((titleMorphProgress.value - 0.15f) / 0.85f).coerceIn(0f, 1f) }
                                    val showDefault by remember(titleMorphProgress) {
                                        derivedStateOf { defaultTitleAlpha() > 0.01f }
                                    }
                                    val showNickname by remember(titleMorphProgress) {
                                        derivedStateOf { scrolledTitleAlpha() > 0.01f }
                                    }
                                    val marqueeEnabled by remember(titleMorphProgress) {
                                        derivedStateOf { titleMorphProgress.value >= 0.85f }
                                    }
                                    if (showDefault) {
                                        Text(
                                            text = "主页",
                                            fontSize = titleTextSp,
                                            fontWeight = FontWeight(550),
                                            color = animatedTitleColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            softWrap = false,
                                            modifier = Modifier.graphicsLayer {
                                                alpha = defaultTitleAlpha()
                                                translationY = -titleSlidePx * titleMorphProgress.value
                                            },
                                        )
                                    }
                                    if (showNickname && topBarNickname.isNotBlank()) {
                                        val useCapsule = shouldShowProfileTopBarAvatarCapsule(
                                            settingEnabled = topBarAvatarCapsule,
                                            availableSlotWidthDp = maxWidth.value,
                                            hasNickname = topBarNickname.isNotBlank(),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    alpha = scrolledTitleAlpha()
                                                    translationY = titleSlidePx * (1f - titleMorphProgress.value)
                                                },
                                            contentAlignment = Alignment.CenterStart,
                                        ) {
                                            if (useCapsule) {
                                                ProfileTopBarAvatarCapsule(
                                                    avatarUrl = profileUser?.avatar,
                                                    nickname = topBarNickname,
                                                    textColor = animatedTitleColor,
                                                    marqueeEnabled = marqueeEnabled,
                                                    backdrop = capsuleBackdrop,
                                                    modifier = Modifier.testTag("profile_top_bar_avatar_capsule"),
                                                )
                                            } else {
                                                MarqueeText(
                                                    text = topBarNickname,
                                                    color = animatedTitleColor,
                                                    style = TextStyle(
                                                        fontSize = titleTextSp,
                                                        fontWeight = FontWeight(550),
                                                        color = animatedTitleColor,
                                                    ),
                                                    marqueeEnabled = marqueeEnabled,
                                                    startLocation = 0.dp,
                                                    fadingEdgeWidth = 18.dp,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("profile_top_bar_nickname"),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (railActive) {
                            VerticalRailInlineSearchSlot(
                                expanded = tabState.searchExpanded,
                                titleContent = profileTitleContent,
                                searchContent = {
                                    ProfileTopAppBarSearchBar(
                                        query = tabState.searchInput,
                                        onQueryChange = { next ->
                                            tabState.searchInput = next
                                            if (next.isBlank()) tabState.filter.update(query = "")
                                        },
                                        expanded = true,
                                        onExpandedChange = { isExpanded ->
                                            if (isExpanded) tabState.openSearch() else tabState.cancelSearch()
                                        },
                                        onSearch = { tabState.commitSearch(it) },
                                        onCancel = { tabState.cancelSearch() },
                                        showSearchButton = false,
                                        cancelText = null,
                                        modifier = Modifier.testTag("profile_search_bar"),
                                        titleContent = {},
                                        extraActions = null,
                                    )
                                },
                            )
                        } else {
                        ProfileTopAppBarSearchBar(
                            query = tabState.searchInput,
                            onQueryChange = { next ->
                                tabState.searchInput = next
                                if (next.isBlank()) tabState.filter.update(query = "")
                            },
                            expanded = tabState.searchExpanded,
                            onExpandedChange = { isExpanded ->
                                if (isExpanded) tabState.openSearch() else tabState.cancelSearch()
                            },
                            onSearch = { tabState.commitSearch(it) },
                            onCancel = { tabState.cancelSearch() },
                            showSearchButton = !foldSearchToMore,
                            cancelText = "取消",
                            modifier = Modifier.testTag("profile_search_bar"),
                            titleContent = profileTitleContent,
                            extraActions = {
                                if (!foldFilterToMore) {
                                    ProfileContentFilterAction(
                                        filter = tabState.filter,
                                        onOpenDateFilter = { tabState.filterSheetOpen = true },
                                    )
                                }
                                ProfileMoreAction(
                                    tag = tag,
                                    uid = resolvedUidForActions,
                                    user = profileUser,
                                    nav = nav,
                                    onSelect = { picked ->
                                        haptic.performToggleFeedback(picked != null)
                                        FollowTags.set(key, picked)
                                    },
                                    onDirectMessage = if (dmPlacement == ProfileDirectMessagePlacement.MoreMenu) {
                                        openDirectMessage
                                    } else {
                                        null
                                    },
                                    onCopyDiagLog = copyDiagAction,
                                    onFoldedSearch = if (foldSearchToMore) ({ tabState.openSearch() }) else null,
                                    foldedSearchQuery = tabState.filter.query,
                                    foldedFilterItems = if (foldFilterToMore) {
                                        buildProfileFilterMenuItems(
                                            filter = tabState.filter,
                                            onOpenDateFilter = { tabState.filterSheetOpen = true },
                                            groupByTime = filterGroupByTime,
                                            waterfallAggregate = filterWaterfallAggregate,
                                        )
                                    } else {
                                        null
                                    },
                                    foldedFilterSummary = if (foldFilterToMore) {
                                        profileFilterMenuSummary(
                                            filter = tabState.filter,
                                            groupByTime = filterGroupByTime,
                                            waterfallAggregate = filterWaterfallAggregate,
                                        )
                                    } else {
                                        null
                                    },
                                )
                            },
                        )
                        }
                    }
                }
            }
        }

        if (railActive) {
            ProfileContentFilterAction(
                filter = tabState.filter,
                onOpenDateFilter = { tabState.filterSheetOpen = true },
                railAnchored = true,
                expandedOverride = railFilterExpanded,
                onExpandedChange = { railFilterExpanded = it },
                anchorBounds = railFilterBounds,
            )
            ProfileMoreAction(
                tag = tag,
                uid = resolvedUidForActions,
                user = profileUser,
                nav = nav,
                onSelect = { picked ->
                    haptic.performToggleFeedback(picked != null)
                    FollowTags.set(key, picked)
                },
                onDirectMessage = if (dmPlacement == ProfileDirectMessagePlacement.MoreMenu) {
                    openDirectMessage
                } else {
                    null
                },
                onCopyDiagLog = copyDiagAction,
                railAnchored = true,
                expandedOverride = railMoreExpanded,
                onExpandedChange = { railMoreExpanded = it },
                anchorBounds = railMoreBounds,
            )
        }

        ProfileDateRangeSheet(
            show = tabState.filterSheetOpen,
            filter = tabState.filter,
            onDismissRequest = { tabState.filterSheetOpen = false },
        )

        if (editProfileOpen) {
            ProfileEditDialog(
                user = profileUser,
                onOpenWeb = { nav.push(Route.Web(WEIBO_PROFILE_EDIT_URL, "编辑资料")) },
                onDismiss = { editProfileOpen = false },
            )
        }
    }
}

internal const val ProfileTopBarCapsuleMinWidthDp = 145f
private val ProfileCoverArchRadius = 22.dp

internal fun resolveProfileTopBarNickname(
    user: User?,
    remark: String?,
): String = remark?.trim()?.takeIf { it.isNotEmpty() }
    ?: user?.name?.trim().orEmpty()

internal fun resolveProfileTopBarTitleMorph(
    scrollOffsetPx: Float,
    startPx: Float,
    endPx: Float,
): Float {
    if (scrollOffsetPx <= startPx) return 0f
    val span = (endPx - startPx).coerceAtLeast(1f)
    return ((scrollOffsetPx - startPx) / span).coerceIn(0f, 1f)
}

internal fun shouldShowProfileTopBarAvatarCapsule(
    settingEnabled: Boolean,
    availableSlotWidthDp: Float,
    hasNickname: Boolean,
): Boolean = settingEnabled && hasNickname && availableSlotWidthDp >= ProfileTopBarCapsuleMinWidthDp

internal fun resolveProfileCoverArchRadiusDp(
    baseRadiusDp: Float,
    scrollOffsetPx: Float,
    flattenDistancePx: Float,
): Float {
    if (baseRadiusDp <= 0f) return 0f
    if (scrollOffsetPx <= 0f) return baseRadiusDp
    val progress = (scrollOffsetPx / flattenDistancePx.coerceAtLeast(1f)).coerceIn(0f, 1f)
    return (baseRadiusDp * (1f - progress)).coerceAtLeast(0f)
}

private fun initialProfileTabState(uid: String?): ProfileTabState {
    val state = ProfileTabState()
    val target = uid?.trim()?.takeIf { it.isNotEmpty() }
        ?: App.repo.session?.uid?.trim()?.takeIf { it.isNotEmpty() }
        ?: return state
    val cached = SharedProfileStatusesCache.get(profileCacheKey(target))
    val preview = peekUserPreview(target)
    state.user = cached?.user?.let { if (preview != null) mergeUserPreview(preview, it) else it } ?: preview
    if (uid == target && cached?.user != null && cached.items.isNotEmpty() && App.repo.deletedStatusIds.isEmpty()) {
        state.restoreProfilePage(target, cached, cached.items, emptyMap(), restoreMediaWalls = false)
    }
    return state
}

/** 与顶栏 40dp 圆形按钮严格等高的 COUI 玻璃头像胶囊（32dp 同心圆形头像 + 原生 MarqueeText）。 */
@Composable
private fun ProfileTopBarAvatarCapsule(
    avatarUrl: String?,
    nickname: String,
    textColor: Color,
    marqueeEnabled: Boolean,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val isDark = isDarkTheme()
    val blur = blurEffectsEnabled()
    val density = LocalDensity.current
    val squircleEnabled = isSquircleEnabled()
    val shape = remember(squircleEnabled) { CapsuleOutlineShape(squircleEnabled = squircleEnabled) }
    val fill = HighlightedIconButtonDefaults.fillCenter(isDark)
        .copy(alpha = HighlightedIconButtonDefaults.FillAlpha)
    val rim = if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.68f)
    val blurRadius = remember(density) { with(density) { (18f / 0.45f).toDp().value } }
    val surfaceMod = if (backdrop != null && blur) {
        Modifier.couiGlassSurface(
            backdrop = backdrop,
            shape = shape,
            containerColor = Color.Transparent,
            fallback = Modifier.background(fill, shape),
            blurRadius = blurRadius,
            blendColors = TabRowDefaults.segmentBlurColors(isDark),
        )
    } else {
        Modifier.background(fill, shape)
    }
    Row(
        modifier = modifier
            .height(HighlightedIconButtonDefaults.Size)
            .clip(shape)
            .then(surfaceMod)
            .border(0.75.dp, rim, shape)
            .padding(start = 4.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Avatar(avatarUrl, 32.dp)
        MarqueeText(
            text = nickname,
            color = textColor,
            style = TextStyle(
                fontSize = with(density) { 15.dp.toSp() },
                fontWeight = FontWeight(550),
                color = textColor,
            ),
            marqueeEnabled = marqueeEnabled,
            startLocation = 0.dp,
            fadingEdgeWidth = 14.dp,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** C31: 按用户自定义顺序与显示设置编排个人主页「更多」菜单；默认顺序下保持经典分段，自定义顺序后按用户顺序平铺。 */
internal fun resolveProfileMoreMenuGroups(
    availableItems: Map<ProfileMoreMenuItem, DropdownItem>,
    order: List<ProfileMoreMenuItem>,
    hidden: Set<ProfileMoreMenuItem>,
): List<List<DropdownItem>> {
    val normalized = ProfileMoreMenuItem.normalizeOrder(order)
    val visibleKeys = normalized.filter { it !in hidden && it in availableItems }
    if (visibleKeys.isEmpty()) return emptyList()
    if (normalized != ProfileMoreMenuItem.DefaultOrder) {
        return listOf(visibleKeys.mapNotNull { availableItems[it] })
    }
    val groups = mutableListOf<MutableList<DropdownItem>>()
    var lastGroup: Int? = null
    visibleKeys.forEach { key ->
        val item = availableItems[key] ?: return@forEach
        if (lastGroup != key.defaultGroup) {
            groups += mutableListOf(item)
            lastGroup = key.defaultGroup
        } else {
            groups.last() += item
        }
    }
    return groups
}

internal enum class ProfileDirectMessagePlacement {
    None,
    HeaderBesideFollow,
    MoreMenu,
}

internal fun resolveProfileDirectMessagePlacement(
    headerStyle: ProfileHeaderStyle,
    canDirectMessage: Boolean,
): ProfileDirectMessagePlacement = when {
    !canDirectMessage -> ProfileDirectMessagePlacement.None
    headerStyle == ProfileHeaderStyle.RightSingleRow -> ProfileDirectMessagePlacement.MoreMenu
    else -> ProfileDirectMessagePlacement.HeaderBesideFollow
}

internal fun shouldShowProfileDirectMessageAction(
    targetUid: String?,
    sessionUid: String?,
    guest: Boolean,
): Boolean {
    val cleanTarget = targetUid?.trim().orEmpty()
    if (cleanTarget.isEmpty() || guest) return false
    return cleanTarget != sessionUid?.trim().orEmpty()
}

internal fun resolveProfileDirectMessageRoute(
    targetUid: String,
    user: User?,
    remark: String?,
): Route.Chat? {
    val cleanUid = targetUid.trim()
    if (cleanUid.isEmpty()) return null
    val displayName = remark?.trim()?.takeIf { it.isNotEmpty() }
        ?: user?.name?.trim().orEmpty()
    return Route.Chat(
        uid = cleanUid,
        name = displayName,
    )
}

/**
 * 主页右上角的三点菜单：给这个人挂一个关注标记，三种互斥，再点一次已选中的那项就取消。
 * 用 COUI 的 ListPopup 而不是 Material 的 DropdownMenu，和首页筛选菜单同一套观感。
 */
/**
 * 主页右上角的三点菜单。
 *
 * 第一段是三种互斥的关注标记（再点一次取消）；后面依次是关注分组、只读资料、举报与拉黑。
 * 自己的主页上不出现分组 / 举报 / 拉黑这三项，纯本地模式也藏起来（没有账号可写）。
 */
@Composable
private fun ProfileMoreAction(
    tag: FollowTag?,
    uid: String,
    user: User?,
    nav: NavState,
    onSelect: (FollowTag?) -> Unit,
    onDirectMessage: (() -> Unit)? = null,
    onCopyDiagLog: (() -> Unit)? = null,
    onFoldedSearch: (() -> Unit)? = null,
    foldedSearchQuery: String = "",
    foldedFilterItems: List<DropdownItem>? = null,
    foldedFilterSummary: String? = null,
    railAnchored: Boolean = false,
    expandedOverride: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    anchorBounds: IntRect = IntRect.Zero,
) {
    var internalExpanded by remember { mutableStateOf(false) }
    val expanded = expandedOverride ?: internalExpanded
    val setExpanded: (Boolean) -> Unit = onExpandedChange ?: { internalExpanded = it }
    val latestBounds by rememberUpdatedState(anchorBounds)
    var groupSelection by remember(uid) { mutableStateOf<ProfileGroupSelection?>(null) }
    var loadingGroups by remember(uid) { mutableStateOf(false) }
    var infoOpen by remember(uid) { mutableStateOf(false) }
    var info by remember(uid) { mutableStateOf<ProfileDetail?>(null) }
    var infoLoading by remember(uid) { mutableStateOf(false) }
    var qrOpen by remember(uid) { mutableStateOf(false) }
    var blockOpen by remember(uid) { mutableStateOf(false) }
    var editOpen by remember(uid) { mutableStateOf(false) }
    var remarkDialogOpen by remember(uid) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = App.context
    val guest = App.repo.guest
    val self = uid.isNotBlank() && uid == App.repo.session?.uid
    val canManage = uid.isNotBlank() && !self && !guest
    val targetUid = user?.id?.takeIf { it.isNotBlank() } ?: uid
    val isSelfTarget = targetUid.isNotBlank() && targetUid == App.repo.session?.uid
    val canLocalMute = targetUid.isNotBlank() && !isSelfTarget
    val canRemark = canLocalMute
    val currentRemark = UserRemarks[targetUid]
    val muteMode = ContentFilters.muteMode(targetUid)
    val profileUrl = "https://weibo.com/u/$uid"

    fun copyLink() {
        copyToClipboard(profileUrl, "url")
        App.toast("已复制链接")
    }

    LaunchedEffect(infoOpen, uid) {
        if (!infoOpen) return@LaunchedEffect
        info = null
        infoLoading = true
        info = runCatching { App.repo.profileDetail(uid) }.getOrNull()
        infoLoading = false
    }

    val hiddenMenuItems = App.settings.hiddenProfileMoreMenuItems
    val menuOrder = App.settings.profileMoreMenuOrder
    val menuScheme = COUITheme.colorScheme

    fun menuIcon(
        item: ProfileMoreMenuItem,
        selected: Boolean = false,
        alert: Boolean = item.isAlert,
    ): @Composable (Modifier) -> Unit = { iconModifier ->
        Box(iconModifier, contentAlignment = Alignment.Center) {
            Icon(
                imageVector = profileMoreMenuItemIcon(item, selected = selected),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = when {
                    alert -> menuScheme.error
                    selected -> menuScheme.primary
                    else -> menuScheme.onSurfaceContainer
                },
            )
        }
    }

    val availableItems: Map<ProfileMoreMenuItem, DropdownItem> = buildMap {
        if (onFoldedSearch != null) {
            val activeQuery = foldedSearchQuery.trim()
            put(
                ProfileMoreMenuItem.SearchProfile,
                DropdownItem(
                    text = ProfileMoreMenuItem.SearchProfile.label,
                    summary = activeQuery.takeIf { it.isNotEmpty() }?.let { "当前：$it" },
                    icon = menuIcon(ProfileMoreMenuItem.SearchProfile, selected = activeQuery.isNotEmpty()),
                    onClick = {
                        setExpanded(false)
                        onFoldedSearch()
                    },
                ),
            )
        }
        if (foldedFilterItems != null) {
            put(
                ProfileMoreMenuItem.FilterProfile,
                DropdownItem(
                    text = ProfileMoreMenuItem.FilterProfile.label,
                    summary = foldedFilterSummary,
                    icon = menuIcon(ProfileMoreMenuItem.FilterProfile, selected = !foldedFilterSummary.isNullOrBlank()),
                    children = foldedFilterItems.map { child ->
                        val origClick = child.onClick
                        child.copy(
                            onClick = if (origClick != null) {
                                {
                                    setExpanded(false)
                                    origClick()
                                }
                            } else {
                                null
                            },
                        )
                    },
                ),
            )
        }
        FollowTag.entries.forEach { item ->
            val menuKey = when (item) {
                FollowTag.Special -> ProfileMoreMenuItem.SpecialFollow
                FollowTag.Secret -> ProfileMoreMenuItem.SecretFollow
                FollowTag.Local -> ProfileMoreMenuItem.LocalFollow
            }
            val isSelected = item == tag
            put(
                menuKey,
                DropdownItem(
                    text = menuKey.label,
                    selected = isSelected,
                    icon = menuIcon(menuKey, selected = isSelected),
                    onClick = { onSelect(if (isSelected) null else item) },
                ),
            )
        }
        if (canManage) {
            put(
                ProfileMoreMenuItem.EditFollowGroup,
                DropdownItem(
                    text = ProfileMoreMenuItem.EditFollowGroup.label,
                    enabled = !loadingGroups,
                    icon = menuIcon(ProfileMoreMenuItem.EditFollowGroup),
                    onClick = {
                        if (!loadingGroups) {
                            val effectiveFollowing = user?.let {
                                App.repo.isFollowingUser(uid, it.following)
                            }
                            if (effectiveFollowing == false) {
                                // 服务端对未关注的人只会静默吞掉，先在本地拦下来。
                                App.toast("先关注对方才能设置关注分组")
                            } else {
                                scope.launch {
                                    loadingGroups = true
                                    runCatching { App.repo.profileGroups(uid) }
                                        .onSuccess { groupSelection = it }
                                        .onFailure { App.toast(it.message ?: "分组加载失败") }
                                    loadingGroups = false
                                }
                            }
                        }
                    },
                ),
            )
        }
        if (self) {
            put(
                ProfileMoreMenuItem.Settings,
                DropdownItem(
                    text = ProfileMoreMenuItem.Settings.label,
                    icon = menuIcon(ProfileMoreMenuItem.Settings),
                    onClick = { nav.push(Route.Settings) },
                ),
            )
            put(
                ProfileMoreMenuItem.EditProfile,
                DropdownItem(
                    text = ProfileMoreMenuItem.EditProfile.label,
                    icon = menuIcon(ProfileMoreMenuItem.EditProfile),
                    onClick = { editOpen = true },
                ),
            )
            put(
                ProfileMoreMenuItem.WebEditProfile,
                DropdownItem(
                    text = ProfileMoreMenuItem.WebEditProfile.label,
                    icon = menuIcon(ProfileMoreMenuItem.WebEditProfile),
                    onClick = { nav.push(Route.Web(WEIBO_PROFILE_EDIT_URL, "编辑资料")) },
                ),
            )
        }
        if (onDirectMessage != null) {
            put(
                ProfileMoreMenuItem.DirectMessage,
                DropdownItem(
                    text = ProfileMoreMenuItem.DirectMessage.label,
                    icon = menuIcon(ProfileMoreMenuItem.DirectMessage),
                    onClick = onDirectMessage,
                ),
            )
        }
        put(
            ProfileMoreMenuItem.BasicInfo,
            DropdownItem(
                text = ProfileMoreMenuItem.BasicInfo.label,
                icon = menuIcon(ProfileMoreMenuItem.BasicInfo),
                onClick = { infoOpen = true },
            ),
        )
        if (canRemark) {
            put(
                ProfileMoreMenuItem.LocalRemark,
                DropdownItem(
                    text = if (currentRemark != null) "修改本地备注" else ProfileMoreMenuItem.LocalRemark.label,
                    summary = currentRemark,
                    icon = menuIcon(ProfileMoreMenuItem.LocalRemark),
                    onClick = { remarkDialogOpen = true },
                ),
            )
        }
        put(
            ProfileMoreMenuItem.CopyLink,
            DropdownItem(
                text = ProfileMoreMenuItem.CopyLink.label,
                icon = menuIcon(ProfileMoreMenuItem.CopyLink),
                onClick = { copyLink() },
            ),
        )
        put(
            ProfileMoreMenuItem.QrCode,
            DropdownItem(
                text = ProfileMoreMenuItem.QrCode.label,
                icon = menuIcon(ProfileMoreMenuItem.QrCode),
                onClick = { qrOpen = true },
            ),
        )
        if (onCopyDiagLog != null) {
            put(
                ProfileMoreMenuItem.CopyDiagLog,
                DropdownItem(
                    text = ProfileMoreMenuItem.CopyDiagLog.label,
                    icon = menuIcon(ProfileMoreMenuItem.CopyDiagLog),
                    onClick = onCopyDiagLog,
                ),
            )
        }
        if (canLocalMute) {
            val muteAll = muteMode == MuteUserMode.All
            val muteReposts = muteMode == MuteUserMode.RepostsOnly
            put(
                ProfileMoreMenuItem.LocalMute,
                DropdownItem(
                    text = ProfileMoreMenuItem.LocalMute.label,
                    selected = muteAll,
                    icon = menuIcon(ProfileMoreMenuItem.LocalMute, selected = muteAll),
                    onClick = {
                        val next = if (muteAll) null else MuteUserMode.All
                        ContentFilters.setMutedUser(targetUid, user?.name.orEmpty(), next)
                        App.toast(if (next == null) "已取消静音" else "已静音该用户")
                    },
                ),
            )
            put(
                ProfileMoreMenuItem.MuteReposts,
                DropdownItem(
                    text = ProfileMoreMenuItem.MuteReposts.label,
                    selected = muteReposts,
                    icon = menuIcon(ProfileMoreMenuItem.MuteReposts, selected = muteReposts),
                    onClick = {
                        val next = if (muteReposts) null else MuteUserMode.RepostsOnly
                        ContentFilters.setMutedUser(targetUid, user?.name.orEmpty(), next)
                        App.toast(if (next == null) "已恢复显示其转发" else "已屏蔽该用户的转发")
                    },
                ),
            )
        }
        if (canManage) {
            put(
                ProfileMoreMenuItem.Report,
                DropdownItem(
                    text = ProfileMoreMenuItem.Report.label,
                    alert = true,
                    icon = menuIcon(ProfileMoreMenuItem.Report, alert = true),
                    onClick = {
                        nav.push(Route.Web(reportUrl(uid), "举报"))
                    },
                ),
            )
            put(
                ProfileMoreMenuItem.BlockUser,
                DropdownItem(
                    text = ProfileMoreMenuItem.BlockUser.label,
                    alert = true,
                    icon = menuIcon(ProfileMoreMenuItem.BlockUser, alert = true),
                    onClick = { blockOpen = true },
                ),
            )
        }
    }

    val menuEntries = buildList {
        resolveProfileMoreMenuGroups(
            availableItems = availableItems,
            order = menuOrder,
            hidden = hiddenMenuItems,
        ).forEach { group ->
            add(DropdownEntry(items = group))
        }
        add(
            DropdownEntry(
                items = listOf(
                    DropdownItem(
                        text = "自定义",
                        icon = { iconModifier ->
                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = CoboIcons.TuneOutline,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                    tint = menuScheme.onSurfaceContainer,
                                )
                            }
                        },
                        onClick = {
                            setExpanded(false)
                            nav.push(Route.ProfileMoreMenuSettings)
                        },
                    ),
                ),
            ),
        )
    }

    if (railAnchored) {
        var popupMounted by remember(uid) { mutableStateOf(false) }
        if (expanded) popupMounted = true
        PublishRailAnchoredPopup(
            ownerKey = "profile_more_popup_$uid",
            buttonBounds = anchorBounds,
            active = popupMounted,
        ) {
            OverlayCascadingListPopup(
                show = expanded,
                entries = menuEntries,
                popupPositionProvider = remember { verticalRailPopupPositionProvider { latestBounds } },
                onDismissRequest = { setExpanded(false) },
                onDismissFinished = { if (!expanded) popupMounted = false },
            )
        }
    } else {
        Box {
            HighlightedIconButton(
                onClick = { setExpanded(true) },
                modifier = Modifier.couiTopAppBarActionItem().testTag("profile_more"),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.semantics { contentDescription = "更多" },
                ) {
                    repeat(3) {
                        Box(
                            Modifier
                                .size(3.5.dp)
                                .clip(CircleShape)
                                .background(LocalContentColor.current)
                        )
                    }
                }
            }
            OverlayCascadingListPopup(
                show = expanded,
                entries = menuEntries,
                popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                onDismissRequest = { setExpanded(false) },
            )
        }
    }

    groupSelection?.let { selection ->
        ProfileGroupDialogHost(
            uid = uid,
            selection = selection,
            onClose = { groupSelection = null },
        )
    }

    if (infoOpen) {
        ProfileInfoDialog(
            user = user,
            detail = info,
            loading = infoLoading,
            onEdit = if (self) ({ editOpen = true }) else null,
            onDismiss = { infoOpen = false },
        )
    }

    if (editOpen) {
        ProfileEditDialog(
            user = user,
            onOpenWeb = { nav.push(Route.Web(WEIBO_PROFILE_EDIT_URL, "编辑资料")) },
            onDismiss = { editOpen = false },
        )
    }

    if (qrOpen) {
        ProfileQrDialog(user = user, url = profileUrl, onDismiss = { qrOpen = false })
    }

    if (blockOpen) {
        ConfirmDialog(
            title = "加入黑名单",
            message = "加入后，对方将无法查看你的微博、与你互动或关注你。",
            confirmText = "加入黑名单",
            onDismiss = { blockOpen = false },
            onConfirm = {
                blockOpen = false
                scope.launch {
                    runCatching { App.repo.blockUser(uid) }
                        .onSuccess {
                            App.toast("已加入黑名单")
                            App.notifyFollowChanged()
                        }
                        .onFailure { App.toast(it.message ?: "操作失败") }
                }
            },
        )
    }

    if (remarkDialogOpen && targetUid.isNotBlank()) {
        UserRemarkDialog(
            originalName = user?.name.orEmpty(),
            initialRemark = currentRemark.orEmpty(),
            onDismiss = { remarkDialogOpen = false },
            onConfirm = { newRemark ->
                remarkDialogOpen = false
                UserRemarks.set(targetUid, newRemark)
                App.toast(if (newRemark.isBlank()) "已清除本地备注" else "已保存本地备注")
            },
        )
    }
}

@Composable
private fun UserRemarkDialog(
    originalName: String,
    initialRemark: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initialRemark) }
    var show by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }

    OverlayDialog(
        show = show,
        title = "设置本地备注",
        summary = originalName.takeIf { it.isNotBlank() }?.let { "原昵称：$it（最多 24 字，留空可清除）" }
            ?: "最多 24 字，留空可清除备注",
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                val pending = result
                if (pending != null) onConfirm(pending) else onDismiss()
            }
        },
    ) {
        Column {
            TextField(
                value = text,
                onValueChange = { if (it.length <= 24) text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 4.dp),
                label = "输入本地备注名",
                backgroundMode = TextFieldMode.Line,
                singleLine = true,
                showClearButton = true,
            )
            DialogButtonBar(
                negative = DialogButtonBarAction(text = "取消", onClick = { show = false }),
                positive = DialogButtonBarAction(
                    text = if (text.isBlank() && initialRemark.isNotBlank()) "清除" else "保存",
                    onClick = {
                        result = text.trim()
                        show = false
                    },
                ),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** 网页版举报入口：`type=3` 是举报用户，`url` 指向他的主页。 */
private fun reportUrl(uid: String): String {
    val target = urlEncode("/u/$uid")
    return "https://service.account.weibo.com/reportspam" +
        "?rid=$uid&from=10106&type=3&url=$target&bottomnav=1&wvr=5"
}

/**
 * 个人主页已加载分页的内存 LRU 缓存（按「当前登录账号 + 目标用户 UID」隔离）：
 * 看过某个博主的相册或视频页后退出再进来，直接复用已拉取的微博列表与分页游标，
 * 避免反复向微博服务器重拉一整套分页；下拉刷新时强制覆盖更新。
 */
internal data class CachedProfileMediaWall(
    val items: List<MediaWallItem> = emptyList(),
    val cursor: String? = null,
    val end: Boolean = false,
    val loaded: Boolean = false,
)

internal data class CachedProfileStatuses(
    val user: User?,
    val items: List<Status>,
    val sinceId: String?,
    val end: Boolean,
    val cachedAtMs: Long,
    val albumWall: CachedProfileMediaWall = CachedProfileMediaWall(),
    val videoWall: CachedProfileMediaWall = CachedProfileMediaWall(),
)

internal class ProfileStatusesCache(
    private val maxEntries: Int = 24,
    private val ttlMillis: Long = 15L * 60L * 1000L,
) {
    private val entries = LinkedHashMap<String, CachedProfileStatuses>()

    fun get(key: String, nowMs: Long = currentTimeMillis()): CachedProfileStatuses? {
        val hit = entries.remove(key) ?: return null
        if (nowMs - hit.cachedAtMs > ttlMillis) return null
        entries[key] = hit
        return hit
    }

    fun put(key: String, value: CachedProfileStatuses) {
        entries.remove(key)
        entries[key] = value
        while (entries.size > maxEntries) {
            val eldest = entries.keys.firstOrNull() ?: break
            entries.remove(eldest)
        }
    }

    fun clear() {
        entries.clear()
    }
}

private val SharedProfileStatusesCache = ProfileStatusesCache()

private fun profileCacheKey(targetUid: String): String {
    val viewer = if (App.repo.guest) "guest" else App.repo.session?.uid.orEmpty()
    return "$viewer:$targetUid"
}

/**
 * C22: 个人主页相册/视频月跳状态快照，用于往返切换月份与「回到最新」时直接恢复而不重复请求。
 */
data class ProfileMediaJumpSnapshot(
    val items: List<MediaWallItem>,
    val cursor: String?,
    val end: Boolean,
    val jumpedToLabel: String? = null,
    val jumpedHint: String? = null,
)

@Stable
class ProfileMediaWallState {
    val items = mutableStateListOf<MediaWallItem>()
    var cursor by mutableStateOf<String?>(null)
    val seenCursors = HashSet<String>()
    var loading by mutableStateOf(false)
    var loaded by mutableStateOf(false)
    var end by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var jumpedToLabel by mutableStateOf<String?>(null)
    var jumpedHint by mutableStateOf<String?>(null)
    var jumping by mutableStateOf(false)
    var activeJumpedYearMonth by mutableStateOf<MediaWallYearMonth?>(null)
    var defaultTopSnapshot by mutableStateOf<ProfileMediaJumpSnapshot?>(null)
    val jumpedSnapshots = HashMap<MediaWallYearMonth, ProfileMediaJumpSnapshot>()
    var knownPopulatedYears by mutableStateOf<Set<Int>?>(null)
    var probingAvailability by mutableStateOf(false)

    fun saveCurrentViewSnapshot() {
        if (!loaded || items.isEmpty()) return
        val activeYm = activeJumpedYearMonth
        if (jumpedToLabel == null || activeYm == null) {
            defaultTopSnapshot = ProfileMediaJumpSnapshot(
                items = items.toList(),
                cursor = cursor,
                end = end,
                jumpedToLabel = null,
                jumpedHint = null,
            )
        } else {
            jumpedSnapshots[activeYm] = ProfileMediaJumpSnapshot(
                items = items.toList(),
                cursor = cursor,
                end = end,
                jumpedToLabel = jumpedToLabel,
                jumpedHint = jumpedHint,
            )
        }
    }

    fun applySnapshot(
        snapshot: ProfileMediaJumpSnapshot,
        targetJumpedYearMonth: MediaWallYearMonth? = null,
    ) {
        items.clear()
        items.addAll(snapshot.items)
        cursor = snapshot.cursor
        seenCursors.clear()
        snapshot.cursor?.let { seenCursors.add(it) }
        end = snapshot.end
        loaded = true
        error = null
        jumpedToLabel = snapshot.jumpedToLabel
        jumpedHint = snapshot.jumpedHint
        activeJumpedYearMonth = if (snapshot.jumpedToLabel != null) targetJumpedYearMonth else null
    }

    fun reset() {
        items.clear()
        cursor = null
        seenCursors.clear()
        loading = false
        loaded = false
        end = false
        error = null
        jumpedToLabel = null
        jumpedHint = null
        jumping = false
        activeJumpedYearMonth = null
        defaultTopSnapshot = null
        jumpedSnapshots.clear()
        knownPopulatedYears = null
        probingAvailability = false
    }
}

/**
 * 个人主页内容状态，供主壳在切换底部 Tab 时保留已加载的资料、分页与折叠偏移，避免切回时重置。
 */
@Stable
internal sealed interface ProfileScrollTarget {
    val scrollable: ScrollableState
    fun firstVisibleIndex(): Int
    fun firstVisibleOffsetPx(): Int
    fun topBarScrollPx(): Float
    fun nearBottom(threshold: Int = 3): Boolean
    suspend fun scrollToItem(index: Int)
    suspend fun animateScrollToItem(index: Int)

    class ListTarget(val state: LazyListState) : ProfileScrollTarget {
        override val scrollable: ScrollableState get() = state
        override fun firstVisibleIndex(): Int = state.firstVisibleItemIndex
        override fun firstVisibleOffsetPx(): Int = state.firstVisibleItemScrollOffset
        override fun topBarScrollPx(): Float = state.topBarScrollPx()
        override fun nearBottom(threshold: Int): Boolean {
            val info = state.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            return info.totalItemsCount > 0 && last >= info.totalItemsCount - threshold
        }
        override suspend fun scrollToItem(index: Int) = state.scrollToItem(index)
        override suspend fun animateScrollToItem(index: Int) = state.animateScrollToItem(index)
    }

    class StaggeredTarget(val state: LazyStaggeredGridState) : ProfileScrollTarget {
        override val scrollable: ScrollableState get() = state
        override fun firstVisibleIndex(): Int = state.firstVisibleItemIndex
        override fun firstVisibleOffsetPx(): Int = state.firstVisibleItemScrollOffset
        override fun topBarScrollPx(): Float = state.topBarScrollPx()
        override fun nearBottom(threshold: Int): Boolean {
            val info = state.layoutInfo
            val last = info.visibleItemsInfo.maxOfOrNull { it.index } ?: -1
            return info.totalItemsCount > 0 && last >= info.totalItemsCount - threshold
        }
        override suspend fun scrollToItem(index: Int) = state.scrollToItem(index)
        override suspend fun animateScrollToItem(index: Int) = state.animateScrollToItem(index)
    }
}

@Stable
class ProfileTabState {
    var user by mutableStateOf<User?>(null)
    var fanGroups by mutableStateOf<List<FanGroup>>(emptyList())
    val items = mutableStateListOf<Status>()
    var sinceId by mutableStateOf<String?>(null)
    var loading by mutableStateOf(false)
    var refreshing by mutableStateOf(false)
    var end by mutableStateOf(false)
    var filterScanPaused by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var resolvedUid by mutableStateOf<String?>(null)
    var loadedUid by mutableStateOf<String?>(null)
    val albumWall = ProfileMediaWallState()
    val videoWall = ProfileMediaWallState()
    var mediaAccessWindow by mutableStateOf<ProfileMediaAccessWindow?>(null)
    val filter = ProfileFilterState()
    var filterSheetOpen by mutableStateOf(false)
    var searchExpanded by mutableStateOf(false)
    var searchInput by mutableStateOf("")

    // C12: 仅在进入个人主页时记录脱敏分页诊断日志，便于用户复制反馈。
    private val diagEntries = SynchronizedMap<Int, String>()
    private var diagSeq = 0

    fun clearDiag(header: String? = null) {
        diagEntries.clear()
        diagSeq = 0
        if (!header.isNullOrBlank()) recordDiag(header)
    }

    fun recordDiag(message: String) {
        val ts = formatEpochMillis(currentTimeMillis(), "HH:mm:ss.SSS")
        val seq = diagSeq++
        diagEntries[seq] = "[$ts] $message"
        val stale = seq - 160
        if (stale >= 0) diagEntries.remove(stale)
        logDebug("CoboProfileDiag", message)
    }

    fun exportDiagText(
        targetUid: String?,
        appInfo: String,
        sessionSummary: String,
    ): String {
        val snapshot = diagEntries.toMap().entries.sortedBy { it.key }.map { it.value }
        return buildString {
            appendLine("Cobo 主页加载诊断日志")
            appendLine("app=$appInfo")
            appendLine("targetUid=${targetUid.orEmpty()} items=${items.size} sinceId=${sinceId ?: "null"} end=$end filterActive=${filter.active} paused=$filterScanPaused error=${error?.substringBefore('\n') ?: "none"}")
            appendLine("session=$sessionSummary")
            if (snapshot.isEmpty()) {
                append("(暂无记录)")
            } else {
                snapshot.forEach { appendLine(it) }
            }
        }.trimEnd()
    }

    fun openSearch() {
        searchExpanded = true
    }

    fun commitSearch(raw: String = searchInput) {
        searchInput = raw
        filter.update(query = raw)
    }

    fun cancelSearch() {
        searchInput = ""
        searchExpanded = false
        filter.update(query = "")
    }

    var selectedTabIndex by mutableIntStateOf(0)
    var targetTabIndex by mutableIntStateOf(0)
    var pagerScrollInProgress by mutableStateOf(false)
    var headerCollapsePx by mutableFloatStateOf(0f)
    var headerTailOffsetPx by mutableFloatStateOf(0f)
    var topBouncePx by mutableFloatStateOf(0f)
    var baseHeaderHeightPx by mutableIntStateOf(0)
    var baseHeaderMeasuredDockedTopPx by mutableFloatStateOf(Float.NaN)
    var usingTabbedLayout by mutableStateOf(false)
    internal var pagerScrollTargets: Map<Int, ProfileScrollTarget> = emptyMap()
    internal var pullDragPxProvider: () -> Float = { 0f }
    internal var onSelectTab: (Int) -> Unit = {}

    fun dockCollapsePx(tabBandTopPx: Float, tabDockedTopPx: Float): Float =
        (baseHeaderHeightPx + tabBandTopPx - tabDockedTopPx).coerceAtLeast(0f)

    fun tailCollapsePx(tabBandTopPx: Float, tabDockedTopPx: Float): Float =
        (baseHeaderHeightPx - dockCollapsePx(tabBandTopPx, tabDockedTopPx)).coerceAtLeast(0f)

    fun tabCurrentTopPx(tabBandTopPx: Float, tabDockedTopPx: Float): Float =
        (baseHeaderHeightPx + tabBandTopPx - headerCollapsePx + pullDragPxProvider()).coerceAtLeast(tabDockedTopPx)

    internal fun activeScrollTargetOrNull(): ProfileScrollTarget? =
        if (usingTabbedLayout) pagerScrollTargets[selectedTabIndex] else null

    fun effectiveScrollOffsetPx(fallbackListState: LazyListState): Float {
        if (!usingTabbedLayout) {
            return if (fallbackListState.firstVisibleItemIndex > 0) Float.MAX_VALUE
            else fallbackListState.firstVisibleItemScrollOffset.toFloat()
        }
        val activeTarget = pagerScrollTargets[selectedTabIndex]
        val subOffset = if (activeTarget != null) {
            if (activeTarget.firstVisibleIndex() > 0) Float.MAX_VALUE
            else activeTarget.firstVisibleOffsetPx().toFloat()
        } else {
            if (fallbackListState.firstVisibleItemIndex > 0) Float.MAX_VALUE
            else fallbackListState.firstVisibleItemScrollOffset.toFloat()
        }
        return maxOf(headerCollapsePx + headerTailOffsetPx, headerCollapsePx + subOffset)
    }
}

private fun ProfileTabState.restoreMediaWalls(
    cached: CachedProfileStatuses,
    deleted: Map<String, Boolean>,
) {
    fun ProfileMediaWallState.restore(wall: CachedProfileMediaWall) {
        items.clear()
        items.addAll(if (deleted.isEmpty()) wall.items else wall.items.filterNot { it.status.id in deleted })
        cursor = wall.cursor
        end = wall.end
        loaded = wall.loaded
        error = null
        jumpedToLabel = null
        jumpedHint = null
        jumping = false
    }
    albumWall.restore(cached.albumWall)
    videoWall.restore(cached.videoWall)
}

private fun ProfileTabState.restoreProfilePage(
    target: String,
    cached: CachedProfileStatuses,
    liveItems: List<Status>,
    deleted: Map<String, Boolean>,
    restoreMediaWalls: Boolean = true,
) {
    resolvedUid = target
    loadedUid = target
    items.clear()
    items.addAll(liveItems)
    sinceId = cached.sinceId
    end = cached.end
    filterScanPaused = false
    error = null
    clearDiag("enter target=$target cacheHit=true items=${liveItems.size} since=${cached.sinceId ?: "null"} end=${cached.end}")
    if (restoreMediaWalls) {
        restoreMediaWalls(cached, deleted)
    }
}

private enum class ProfileContentTab(val label: String) {
    Posts("微博"),
    Album("相册"),
    Videos("视频"),
}

private val ProfileTabBandTop = 8.dp

private val NoOpNestedScrollConnection = object : NestedScrollConnection {}

/**
 * 个人主页 & 「我」页的双行玻璃顶栏底衬：委托给 COUI [StickyTwoRowBarUnderlay]，
 * 吸顶前由单行 [AppBarBlurOverlay] 护住第一行与状态栏，靠近吸顶时零下凹渐入双行 [TwoRowTopAppBar]。
 */
@Composable
internal fun ProfileTwoRowBarUnderlay(
    tabState: ProfileTabState,
    firstRowHeight: Dp,
    tabDockedTopPx: Float,
    backdrop: Backdrop?,
    row1Alpha: () -> Float,
    modifier: Modifier = Modifier,
    topBarBounds: TopBarBounds? = null,
) {
    val blur = blurEffectsEnabled()
    val containerColor = pageContainerColor()
    val density = LocalDensity.current
    val barDensity = rememberBarDensity()
    val tabBandTopPx = with(density) { ProfileTabBandTop.toPx() }
    val rampPx = with(barDensity) { TwoRowTopAppBarDefaults.ScrollAlphaRampDistance.toPx() }
    val dockFraction: () -> Float = {
        val dock = tabState.dockCollapsePx(tabBandTopPx, tabDockedTopPx)
        ProfileHeaderCollapseMath.dockFraction(
            headerCollapsePx = tabState.headerCollapsePx,
            dockCollapsePx = dock,
            rampPx = rampPx,
        )
    }
    val row2Alpha: () -> Float = { (row1Alpha() * dockFraction()).coerceIn(0f, 1f) }

    PinnedBarDensity {
        StickyTwoRowBarUnderlay(
            row1Alpha = row1Alpha,
            row2Alpha = row2Alpha,
            modifier = modifier,
            twoRowBarModifier = if (topBarBounds != null) Modifier.reportTopBarBottom(topBarBounds) else Modifier,
            firstRowHeight = firstRowHeight,
            secondRowHeight = TwoRowTopAppBarDefaults.SegmentSecondRowHeight,
            containerColor = containerColor,
            backdrop = if (blur) backdrop else null,
            platformRenderer = false,
        )
    }
}

/**
 * 个人主页 & 「我」页外置分段标签栏：委托给 COUI [StickySegmentTabBarOverlay]，
 * 挂载于 `layerBackdrop` 之外的根容器并随头部折叠吸顶，下方附带激活态筛选摘要栏。
 */
@Composable
internal fun ProfileFloatingTabBar(
    tabState: ProfileTabState,
    tabDockedTopPx: Float,
    backdrop: Backdrop?,
    row1Alpha: () -> Float,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
) {
    if (tabState.baseHeaderHeightPx <= 0) return
    val blur = blurEffectsEnabled()
    val density = LocalDensity.current
    val barDensity = rememberBarDensity()
    val tabBandTopPx = with(density) { ProfileTabBandTop.toPx() }
    val rampPx = with(barDensity) { TwoRowTopAppBarDefaults.ScrollAlphaRampDistance.toPx() }
    val dockFraction: () -> Float = {
        val dock = tabState.dockCollapsePx(tabBandTopPx, tabDockedTopPx)
        ProfileHeaderCollapseMath.dockFraction(
            headerCollapsePx = tabState.headerCollapsePx,
            dockCollapsePx = dock,
            rampPx = rampPx,
        )
    }
    val row2Alpha: () -> Float = { (row1Alpha() * dockFraction()).coerceIn(0f, 1f) }
    val targetId = tabState.user?.id ?: tabState.resolvedUid
    val isSelf = !App.repo.guest && !targetId.isNullOrBlank() && targetId == App.repo.session?.uid
    val tabs = remember(tabState.filter.publish, isSelf) {
        listOf(
            tabState.filter.publish.tabLabel(isSelf),
            ProfileContentTab.Album.label,
            ProfileContentTab.Videos.label,
        )
    }
    var pendingTab by remember(tabState) { mutableStateOf<Int?>(null) }
    var publishMenuExpanded by remember(tabState) { mutableStateOf(false) }
    LaunchedEffect(tabState.selectedTabIndex, tabState.pagerScrollInProgress) {
        if (!tabState.pagerScrollInProgress) pendingTab = null
    }
    val activeTabIndex = (pendingTab ?: tabState.targetTabIndex).coerceIn(0, tabs.lastIndex)
    val tabContentColor = COUITheme.colorScheme.onSurface

    PinnedBarDensity {
        StickySegmentTabBarOverlay(
            tabs = tabs,
            selectedTabIndex = activeTabIndex,
            onTabSelected = { idx ->
                if (idx != tabState.selectedTabIndex) pendingTab = idx
                tabState.onSelectTab(idx)
            },
            offsetYPx = { tabState.tabCurrentTopPx(tabBandTopPx, tabDockedTopPx) },
            modifier = modifier,
            row2Alpha = row2Alpha,
            containerColor = pageContainerColor(),
            backdrop = if (blur) backdrop else null,
            interactive = interactive,
            tabTestTag = "profile_content_tabs",
            onTabReselected = { idx -> if (idx == 0) publishMenuExpanded = true },
            tabContent = { index, label, _ ->
                Box(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = tabContentColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (index == 0) {
                            Spacer(Modifier.width(3.dp))
                            Icon(
                                COUIIcons.Basic.ArrowUpDown,
                                contentDescription = null,
                                tint = tabContentColor,
                                modifier = Modifier.size(width = 12.dp, height = 20.5.dp),
                            )
                        }
                    }
                    if (index == 0) {
                        OverlayCascadingListPopup(
                            show = publishMenuExpanded,
                            entries = listOf(
                                DropdownEntry(
                                    items = ProfilePublishFilter.entries.map { option ->
                                        DropdownItem(
                                            text = option.displayLabel(isSelf),
                                            selected = tabState.filter.publish == option,
                                            onClick = {
                                                publishMenuExpanded = false
                                                tabState.filter.update(publish = option)
                                            },
                                        )
                                    },
                                ),
                            ),
                            popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                            onDismissRequest = { publishMenuExpanded = false },
                        )
                    }
                }
            },
        )
    }
}

@Composable
fun ProfileContent(
    nav: NavState,
    uid: String?,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    tabDockedTopPx: Float = 0f,
    tabDockedBottomPx: Float = 0f,
    extraBottom: Dp = 0.dp,
    listState: LazyListState = rememberLazyListState(),
    state: ProfileTabState? = null,
    onActiveCover: (String?) -> Unit = {},
    onUser: (User?) -> Unit = {},
    onEditProfile: (() -> Unit)? = null,
    followBackdrop: Backdrop? = null,
    carouselActive: Boolean = true,
) {
    val scope = rememberCoroutineScope()
    val effectiveCarouselActive = carouselActive && rememberIsTopRoute(nav)
    val tabState = state ?: remember(uid) { ProfileTabState() }
    val tabs = remember { ProfileContentTab.entries }
    val pagerState = rememberPagerState(initialPage = tabState.selectedTabIndex.coerceIn(0, tabs.lastIndex)) { tabs.size }
    val selectedTab = tabs[pagerState.currentPage.coerceIn(0, tabs.lastIndex)]
    val albumListState = rememberLazyListState()
    val videoListState = rememberLazyListState()
    val albumGridState = rememberLazyStaggeredGridState()
    val videoGridState = rememberLazyStaggeredGridState()
    val waterfallAggregate = App.settings.profileMediaWaterfallAggregate
    var monthPickerTab by remember(uid) { mutableStateOf<ProfileContentTab?>(null) }
    var monthPickerInitial by remember(uid) { mutableStateOf<MediaWallYearMonth?>(null) }
    var selectedMediaCluster by remember(uid) { mutableStateOf<MediaWallPostCluster?>(null) }
    var selectedFanGroup by remember(uid) { mutableStateOf<FanGroup?>(null) }
    val pullState = rememberFullPagePullToRefreshState()
    val density = LocalDensity.current
    val barDensity = rememberBarDensity()
    val dockRampPx = with(barDensity) { TwoRowTopAppBarDefaults.ScrollAlphaRampDistance.toPx() }
    val maxTopBouncePx = with(density) { 48.dp.toPx() }
    var topBounceJob by remember { mutableStateOf<Job?>(null) }
    var headerFlingJob by remember { mutableStateOf<Job?>(null) }
    var headerAutoRetractJob by remember { mutableStateOf<Job?>(null) }
    val topInsetPx = with(density) { topInset.toPx() }
    val effectiveDockedTopPx = if (tabDockedTopPx > 0f) {
        tabDockedTopPx
    } else {
        topInsetPx + with(density) { TwoRowTopAppBarDefaults.SecondRowGap.toPx() }
    }
    val effectiveDockedBottomPx = if (tabDockedBottomPx > 0f) {
        tabDockedBottomPx
    } else {
        effectiveDockedTopPx + with(density) {
            (TabRowDefaults.TabRowWithContourHeight + TwoRowTopAppBarDefaults.SecondRowBottom).toPx()
        }
    }
    val tabBandTopPx = with(density) { ProfileTabBandTop.toPx() }

    val pagerTargetsMap = remember(
        listState,
        albumListState,
        videoListState,
        albumGridState,
        videoGridState,
        waterfallAggregate,
    ) {
        mapOf(
            0 to ProfileScrollTarget.ListTarget(listState),
            1 to if (waterfallAggregate) {
                ProfileScrollTarget.StaggeredTarget(albumGridState)
            } else {
                ProfileScrollTarget.ListTarget(albumListState)
            },
            2 to if (waterfallAggregate) {
                ProfileScrollTarget.StaggeredTarget(videoGridState)
            } else {
                ProfileScrollTarget.ListTarget(videoListState)
            },
        )
    }

    fun autoRetractHeaderIfNeeded(pageIndex: Int) {
        val targetState = pagerTargetsMap[pageIndex] ?: return
        val dock = tabState.dockCollapsePx(tabBandTopPx, effectiveDockedTopPx)
        val tailMax = tabState.tailCollapsePx(tabBandTopPx, effectiveDockedTopPx)
        val target = ProfileHeaderCollapseMath.retractTargetForScrolledTab(
            currentCollapsePx = tabState.headerCollapsePx,
            currentTailOffsetPx = tabState.headerTailOffsetPx,
            dockCollapsePx = dock,
            tailCollapsePx = tailMax,
            tabScrollPx = targetState.topBarScrollPx(),
        ) ?: return
        topBounceJob?.cancel()
        tabState.topBouncePx = 0f
        headerFlingJob?.cancel()
        headerAutoRetractJob?.cancel()
        val startCollapse = tabState.headerCollapsePx
        val startTail = tabState.headerTailOffsetPx
        val (targetCollapse, targetTail) = target
        val collapseDelta = (targetCollapse - startCollapse).coerceAtLeast(0f)
        val tailDelta = (targetTail - startTail).coerceAtLeast(0f)
        val total = collapseDelta + tailDelta
        if (total <= 0.5f) {
            tabState.headerCollapsePx = targetCollapse
            tabState.headerTailOffsetPx = targetTail
            return
        }
        headerAutoRetractJob = scope.launch {
            Animatable(0f).animateTo(
                targetValue = total,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            ) {
                val progress = value
                if (progress <= collapseDelta) {
                    tabState.headerCollapsePx = startCollapse + progress
                    tabState.headerTailOffsetPx = startTail
                } else {
                    tabState.headerCollapsePx = targetCollapse
                    tabState.headerTailOffsetPx = startTail + (progress - collapseDelta)
                }
            }
            tabState.headerCollapsePx = targetCollapse
            tabState.headerTailOffsetPx = targetTail
        }
    }

    DisposableEffect(tabState, pagerTargetsMap, pagerState, pullState, scope, tabBandTopPx, effectiveDockedTopPx) {
        tabState.pagerScrollTargets = pagerTargetsMap
        tabState.usingTabbedLayout = true
        tabState.pullDragPxProvider = { pullState.dragOffset + tabState.topBouncePx }
        tabState.onSelectTab = { idx ->
            autoRetractHeaderIfNeeded(idx)
            scope.launch { pagerState.animateScrollToPage(idx) }
        }
        onDispose {
            if (tabState.pagerScrollTargets === pagerTargetsMap) {
                tabState.usingTabbedLayout = false
                tabState.pullDragPxProvider = { 0f }
                tabState.onSelectTab = {}
            }
        }
    }
    LaunchedEffect(pagerState.currentPage) {
        tabState.selectedTabIndex = pagerState.currentPage
    }
    LaunchedEffect(pagerState.settledPage, tabBandTopPx, effectiveDockedTopPx) {
        autoRetractHeaderIfNeeded(pagerState.settledPage)
    }
    LaunchedEffect(pagerState.targetPage) {
        tabState.targetTabIndex = pagerState.targetPage
    }
    LaunchedEffect(pagerState.isScrollInProgress) {
        tabState.pagerScrollInProgress = pagerState.isScrollInProgress
    }

    fun mediaWallStateFor(tab: ProfileContentTab): ProfileMediaWallState =
        if (tab == ProfileContentTab.Videos) tabState.videoWall else tabState.albumWall

    fun persistProfileCache(target: String, cachedAtMs: Long = currentTimeMillis()) {
        if (target.isBlank()) return
        // 筛选后的列表不是这个人的全量主页，写进缓存会在退出重进时串味。
        if (tabState.filter.active) return
        if (tabState.items.isEmpty() && !tabState.albumWall.loaded && !tabState.videoWall.loaded) return
        val existingCache = SharedProfileStatusesCache.get(profileCacheKey(target))
        val albumCache = when {
            tabState.albumWall.jumpedToLabel == null -> CachedProfileMediaWall(
                items = tabState.albumWall.items.toList(),
                cursor = tabState.albumWall.cursor,
                end = tabState.albumWall.end,
                loaded = tabState.albumWall.loaded,
            )
            tabState.albumWall.defaultTopSnapshot != null -> tabState.albumWall.defaultTopSnapshot!!.let {
                CachedProfileMediaWall(items = it.items, cursor = it.cursor, end = it.end, loaded = true)
            }
            else -> existingCache?.albumWall ?: CachedProfileMediaWall()
        }
        val videoCache = when {
            tabState.videoWall.jumpedToLabel == null -> CachedProfileMediaWall(
                items = tabState.videoWall.items.toList(),
                cursor = tabState.videoWall.cursor,
                end = tabState.videoWall.end,
                loaded = tabState.videoWall.loaded,
            )
            tabState.videoWall.defaultTopSnapshot != null -> tabState.videoWall.defaultTopSnapshot!!.let {
                CachedProfileMediaWall(items = it.items, cursor = it.cursor, end = it.end, loaded = true)
            }
            else -> existingCache?.videoWall ?: CachedProfileMediaWall()
        }
        SharedProfileStatusesCache.put(
            key = profileCacheKey(target),
            value = CachedProfileStatuses(
                user = tabState.user,
                items = tabState.items.toList(),
                sinceId = tabState.sinceId,
                end = tabState.end,
                cachedAtMs = cachedAtMs,
                albumWall = albumCache,
                videoWall = videoCache,
            ),
        )
    }

    // showRefresh 只给用户主动刷新用：进入页面时的静默加载不驱动下拉动画。
    suspend fun loadStatuses(reset: Boolean, force: Boolean = false, showRefresh: Boolean = false): Boolean {
        val target = tabState.resolvedUid ?: return false
        if (tabState.loading) return false
        if (!reset && tabState.sinceId.isNullOrBlank()) {
            tabState.end = true
            return false
        }
        tabState.loading = true
        tabState.filterScanPaused = false
        if (reset && showRefresh) tabState.refreshing = true
        try {
            val filter = tabState.filter
            if (reset) {
                tabState.clearDiag("enter target=$target reset=true force=$force")
                tabState.items.clear()
                tabState.sinceId = null
                tabState.end = false
            }
            val known = tabState.items.mapTo(HashSet()) { it.id }
            var cursor = if (reset) null else tabState.sinceId
            tabState.recordDiag(
                "loadStatuses start reset=$reset cursor=${cursor ?: "<first>"} " +
                    "known=${known.size} filterActive=${filter.active} feature=${filter.serverFeature}",
            )
            val seenCursors = HashSet<String>().apply {
                if (!cursor.isNullOrBlank()) add(cursor)
            }
            var added = 0
            var pages = 0
            var ended = false
            var lastRawId: String? = null
            val staggerInitial = reset && !showRefresh && tabState.items.isEmpty()
            val matchedBatch = if (staggerInitial) ArrayList<Status>() else null
            while (true) {
                val beforeId = lastRawId ?: if (reset) null else {
                    tabState.items.lastOrNull { !it.isTop }?.id ?: tabState.items.lastOrNull()?.id
                }
                var usedServerSearch = false
                val page = if (filter.publish.fromLikes) {
                    App.repo.likedStatuses(target, cursor, force = force && pages == 0, onDiag = { tabState.recordDiag(it) })
                } else {
                    val serverPage = if (filter.usesProfileSearch && (cursor == null || cursor.startsWith("sp:"))) {
                        App.repo.searchUserStatuses(target, filter.toSearchQuery(), cursor)
                    } else {
                        null
                    }
                    if (serverPage != null) {
                        usedServerSearch = true
                        serverPage
                    } else {
                        App.repo.userStatuses(
                            target,
                            cursor,
                            force = force && pages == 0,
                            feature = filter.serverFeature,
                            fallbackBeforeId = beforeId,
                            excludeIds = known,
                            onDiag = { tabState.recordDiag(it) },
                        )
                    }
                }
                pages++
                (page.items.lastOrNull { !it.isTop } ?: page.items.lastOrNull())
                    ?.id
                    ?.takeIf { it.isNotBlank() }
                    ?.let { lastRawId = it }
                page.items.forEach { status ->
                    if (!filter.matches(status, matchQuery = !usedServerSearch)) return@forEach
                    if (known.add(status.id)) {
                        if (matchedBatch != null) {
                            matchedBatch.add(status)
                        } else {
                            tabState.items.add(status)
                        }
                        added++
                    }
                }
                val rawNext = page.sinceId?.takeIf { it.isNotBlank() && it != cursor }
                val advanced = rawNext != null && seenCursors.add(rawNext)
                // 对齐 PR #211：当页过滤后为空但仍有有效推进游标时，不得提前判底。
                val pageEnded = !advanced
                tabState.recordDiag(
                    "batchPage#$pages raw=${page.items.size} added=$added " +
                        "rawNext=${rawNext ?: "null"} advanced=$advanced pageEnded=$pageEnded",
                )
                cursor = if (advanced) rawNext else null
                if (pageEnded) {
                    ended = true
                    break
                }
                // 未筛选或命中服务端搜索时有新增即可结束本轮；仅本地时间线兜底扫描时扩大每轮扫描页数。
                if ((!filter.active || usedServerSearch) && (added > 0 || pages >= 3)) break
                if (filter.active && !usedServerSearch && (added >= 10 || pages >= 8)) break
            }
            if (matchedBatch != null && matchedBatch.isNotEmpty()) {
                if (matchedBatch.size > 2) {
                    tabState.items.addAll(matchedBatch.subList(0, 2))
                    var index = 2
                    while (index < matchedBatch.size) {
                        withFrameNanos { }
                        val next = minOf(index + 3, matchedBatch.size)
                        tabState.items.addAll(matchedBatch.subList(index, next))
                        index = next
                    }
                } else {
                    tabState.items.addAll(matchedBatch)
                }
            }
            val outcome = evaluateProfileLoadBatchOutcome(
                filterActive = filter.active,
                ended = ended,
                added = added,
                pages = pages,
                hasNextCursor = cursor != null,
            )
            tabState.sinceId = cursor
            tabState.end = outcome.end
            tabState.filterScanPaused = outcome.filterScanPaused
            tabState.error = null
            tabState.loadedUid = target
            tabState.recordDiag(
                "loadStatuses done added=$added total=${tabState.items.size} " +
                    "nextSince=${tabState.sinceId ?: "null"} end=${tabState.end} paused=${tabState.filterScanPaused}",
            )
            persistProfileCache(target)
            return true
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            tabState.recordDiag("loadStatuses error=${compactThrowableSummary(t)}")
            tabState.error = t.message ?: "加载失败"
            return false
        } finally {
            tabState.loading = false
            tabState.refreshing = false
        }
    }

    // 搜索框输入防抖：输入停顿后自动按关键词筛选；清空或显式提交则立即生效。
    LaunchedEffect(tabState.searchInput, tabState.searchExpanded) {
        val normalized = tabState.searchInput.trim()
        if (normalized == tabState.filter.query) return@LaunchedEffect
        if (normalized.isEmpty()) {
            tabState.filter.update(query = "")
            return@LaunchedEffect
        }
        if (!tabState.searchExpanded) return@LaunchedEffect
        kotlinx.coroutines.delay(400)
        tabState.filter.update(query = normalized)
    }

    // 筛选条件变化：回到微博页签、清空当前分页，按新条件重拉。
    val filterRevision = tabState.filter.revision
    LaunchedEffect(filterRevision) {
        if (filterRevision == 0) return@LaunchedEffect
        if (tabState.loading) {
            // 等正在进行的请求收尾，避免它把清空后的列表又写回旧数据。
            while (tabState.loading) kotlinx.coroutines.delay(50)
        }
        if (selectedTab != ProfileContentTab.Posts) {
            pagerState.animateScrollToPage(0)
        }
        runCatching { listState.scrollToItem(0) }
        tabState.items.clear()
        tabState.sinceId = null
        tabState.end = false
        tabState.error = null
        loadStatuses(reset = true)
    }

    /** 加载个人主页专用「相册」或「视频」接口分页，避免逐页扫普通微博流。 */
    suspend fun loadMediaWall(
        tab: ProfileContentTab,
        reset: Boolean,
        force: Boolean = false,
        showRefresh: Boolean = false,
    ): Boolean {
        if (tab == ProfileContentTab.Posts) return false
        val target = tabState.resolvedUid ?: return false
        val wall = mediaWallStateFor(tab)
        if (wall.loading) return false
        if (!reset && wall.cursor.isNullOrBlank()) {
            wall.end = true
            return false
        }
        val prevCursor = if (reset) null else wall.cursor
        wall.loading = true
        if (reset && showRefresh) tabState.refreshing = true
        try {
            val page = if (tab == ProfileContentTab.Videos) {
                App.repo.userVideoWall(target, prevCursor, force = force)
            } else {
                App.repo.userAlbumWall(target, prevCursor, force = force)
            }
            if (reset) {
                wall.items.clear()
                wall.seenCursors.clear()
                wall.end = false
                wall.jumpedToLabel = null
                wall.jumpedHint = null
                wall.activeJumpedYearMonth = null
                if (force) {
                    wall.defaultTopSnapshot = null
                    wall.jumpedSnapshots.clear()
                }
            }
            val knownKeys = wall.items.mapTo(HashSet()) { it.key }
            val knownTokens = wall.items.mapTo(HashSet()) { mediaWallDedupToken(it) }
            var added = 0
            page.items.forEach { entry ->
                val token = mediaWallDedupToken(entry)
                if (knownTokens.add(token)) {
                    val finalKey = if (knownKeys.add(entry.key)) entry.key else "${entry.key}#${wall.items.size}"
                    val uniqueEntry = if (finalKey == entry.key) entry else when (entry) {
                        is MediaWallItem.Photo -> entry.copy(key = finalKey)
                        is MediaWallItem.Video -> entry.copy(key = finalKey)
                    }
                    wall.items.add(uniqueEntry)
                    added++
                }
            }
            val candidateCursor = page.nextCursor?.takeIf { it.isNotBlank() && it != prevCursor && wall.seenCursors.add(it) }
            if (page.items.isEmpty() || candidateCursor == null || (!reset && added == 0)) {
                wall.cursor = null
                wall.end = true
            } else {
                wall.cursor = candidateCursor
            }
            wall.loaded = true
            wall.error = null
            persistProfileCache(target)
            return true
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            wall.error = t.message ?: "加载失败"
            return false
        } finally {
            wall.loading = false
            if (reset && showRefresh) tabState.refreshing = false
        }
    }

    /**
     * C17 / C22: 从月份选择器快速跳转到指定年月的相册/视频位置。
     * 优先在当前视图、默认首屏快照或已缓存的单月快照里瞬时定位，命中则不发任何网络请求；
     * 未缓存时再走 `searchProfile` 直跳该月或顺序翻页兜底，并记录快照供后续往返秒切。
     */
    suspend fun jumpMediaWallToMonth(
        tab: ProfileContentTab,
        year: Int,
        month: Int,
    ) {
        if (tab == ProfileContentTab.Posts) return
        val target = tabState.resolvedUid ?: return
        val wall = mediaWallStateFor(tab)
        if (wall.loading || wall.jumping) return
        val targetYm = MediaWallYearMonth(year, month)
        val targetLabel = targetYm.label()
        val targetScrollState = when (tab) {
            ProfileContentTab.Videos -> if (waterfallAggregate) {
                ProfileScrollTarget.StaggeredTarget(videoGridState)
            } else {
                ProfileScrollTarget.ListTarget(videoListState)
            }
            else -> if (waterfallAggregate) {
                ProfileScrollTarget.StaggeredTarget(albumGridState)
            } else {
                ProfileScrollTarget.ListTarget(albumListState)
            }
        }
        val currentOffset = if (wall.jumpedToLabel != null || wall.jumping) 1 else 0
        val currentGroups = groupMediaWallItemsByMonth(wall.items)
        val localHit = findMediaWallJumpTarget(
            groups = currentGroups,
            target = targetYm,
            headerOffsetInList = currentOffset,
            waterfallAggregate = waterfallAggregate,
        )
        val oldestLocal = currentGroups.mapNotNull { it.yearMonth }.minOrNull()
        val localCoversTarget = localHit != null && (
            localHit.exact ||
                (wall.jumpedToLabel == null && (wall.end || (oldestLocal != null && oldestLocal < targetYm)))
            )
        if (localCoversTarget) {
            targetScrollState.animateScrollToItem(localHit.listItemIndex)
            if (!localHit.exact) {
                App.toast("${targetLabel}暂无内容，已定位到附近月份")
            }
            return
        }

        // 先保存当前视角快照，再检查默认时间线快照或历史分月缓存是否可直接恢复。
        wall.saveCurrentViewSnapshot()

        val topSnap = wall.defaultTopSnapshot
        if (topSnap != null && wall.jumpedToLabel != null) {
            val topGroups = groupMediaWallItemsByMonth(topSnap.items)
            val topHit = findMediaWallJumpTarget(
                groups = topGroups,
                target = targetYm,
                headerOffsetInList = 0,
                waterfallAggregate = waterfallAggregate,
            )
            val oldestTop = topGroups.mapNotNull { it.yearMonth }.minOrNull()
            val topCoversTarget = topHit != null && (
                topHit.exact || topSnap.end || (oldestTop != null && oldestTop < targetYm)
                )
            if (topCoversTarget) {
                wall.applySnapshot(topSnap)
                targetScrollState.scrollToItem(topHit.listItemIndex)
                if (!topHit.exact) {
                    App.toast("${targetLabel}暂无内容，已定位到附近月份")
                }
                return
            }
        }

        val cachedMonthMatch = wall.jumpedSnapshots[targetYm]?.let { targetYm to it }
            ?: wall.jumpedSnapshots.entries.firstOrNull { (_, snap) ->
                findMediaWallJumpTarget(
                    groups = groupMediaWallItemsByMonth(snap.items),
                    target = targetYm,
                    headerOffsetInList = 1,
                    waterfallAggregate = waterfallAggregate,
                )?.exact == true
            }?.let { it.key to it.value }
        if (cachedMonthMatch != null) {
            val (snapKey, cachedMonthSnap) = cachedMonthMatch
            wall.applySnapshot(cachedMonthSnap, targetJumpedYearMonth = snapKey)
            val hit = findMediaWallJumpTarget(
                groups = groupMediaWallItemsByMonth(wall.items),
                target = targetYm,
                headerOffsetInList = 1,
                waterfallAggregate = waterfallAggregate,
            )
            targetScrollState.scrollToItem(hit?.listItemIndex ?: 0)
            return
        }

        wall.jumping = true
        wall.error = null
        try {
            val jumpedPage = App.repo.jumpUserMediaWallToMonth(
                uid = target,
                isVideo = tab == ProfileContentTab.Videos,
                year = year,
                month = month,
            )
            if (jumpedPage != null && jumpedPage.items.isNotEmpty()) {
                wall.items.clear()
                wall.seenCursors.clear()
                wall.end = false
                val knownKeys = HashSet<String>()
                val knownTokens = HashSet<String>()
                jumpedPage.items.forEach { entry ->
                    val token = mediaWallDedupToken(entry)
                    if (knownTokens.add(token)) {
                        val finalKey = if (knownKeys.add(entry.key)) entry.key else "${entry.key}#${wall.items.size}"
                        val uniqueEntry = if (finalKey == entry.key) entry else when (entry) {
                            is MediaWallItem.Photo -> entry.copy(key = finalKey)
                            is MediaWallItem.Video -> entry.copy(key = finalKey)
                        }
                        wall.items.add(uniqueEntry)
                    }
                }
                val candidateCursor = jumpedPage.nextCursor?.takeIf { it.isNotBlank() && wall.seenCursors.add(it) }
                if (candidateCursor == null) {
                    wall.cursor = null
                    wall.end = true
                } else {
                    wall.cursor = candidateCursor
                }
                wall.loaded = true
                wall.error = null
                wall.jumpedToLabel = targetLabel
                wall.activeJumpedYearMonth = targetYm
                val jumpedGroups = groupMediaWallItemsByMonth(wall.items)
                val jumpedHit = findMediaWallJumpTarget(
                    groups = jumpedGroups,
                    target = targetYm,
                    headerOffsetInList = 1,
                    waterfallAggregate = waterfallAggregate,
                )
                wall.jumpedHint = if (jumpedHit != null && jumpedHit.exact) {
                    null
                } else {
                    "${targetLabel}暂无内容，已定位到附近月份"
                }
                wall.saveCurrentViewSnapshot()
                targetScrollState.scrollToItem(jumpedHit?.listItemIndex ?: 0)
                return
            }

            if (wall.jumpedToLabel == null && !wall.end && !wall.cursor.isNullOrBlank()) {
                var fetchedPages = 0
                while (fetchedPages < 10 && !wall.end && wall.error == null) {
                    val ok = loadMediaWall(tab, reset = false)
                    fetchedPages++
                    if (!ok) break
                    val groups = groupMediaWallItemsByMonth(wall.items)
                    val hit = findMediaWallJumpTarget(
                        groups = groups,
                        target = targetYm,
                        headerOffsetInList = 0,
                        waterfallAggregate = waterfallAggregate,
                    )
                    val oldest = groups.mapNotNull { it.yearMonth }.minOrNull()
                    if (hit != null && (hit.exact || (oldest != null && oldest < targetYm) || wall.end)) {
                        wall.jumping = false
                        targetScrollState.animateScrollToItem(hit.listItemIndex)
                        if (!hit.exact) {
                            App.toast("${targetLabel}暂无内容，已定位到附近月份")
                        }
                        return
                    }
                }
            }
            App.toast("${targetLabel}暂无可定位内容")
        } catch (t: Throwable) {
            if (t is CancellationException) throw t
            App.toast(t.message ?: "跳转失败")
        } finally {
            wall.jumping = false
        }
    }

    /** C22: 「回到最新」优先从默认时间线快照瞬时恢复，不重复拉取网络。 */
    suspend fun resetMediaJumpToLatest(tab: ProfileContentTab) {
        if (tab == ProfileContentTab.Posts) return
        val wall = mediaWallStateFor(tab)
        val targetScrollState = when (tab) {
            ProfileContentTab.Videos -> if (waterfallAggregate) {
                ProfileScrollTarget.StaggeredTarget(videoGridState)
            } else {
                ProfileScrollTarget.ListTarget(videoListState)
            }
            else -> if (waterfallAggregate) {
                ProfileScrollTarget.StaggeredTarget(albumGridState)
            } else {
                ProfileScrollTarget.ListTarget(albumListState)
            }
        }
        wall.saveCurrentViewSnapshot()
        val topSnap = wall.defaultTopSnapshot
        if (topSnap != null) {
            wall.applySnapshot(topSnap)
            targetScrollState.scrollToItem(0)
            return
        }
        if (loadMediaWall(tab, reset = true, force = true, showRefresh = false)) {
            targetScrollState.scrollToItem(0)
        }
    }

    SyncDeletedStatuses(tabState.items)
    LaunchedEffect(uid, tabState) {
        val target = uid ?: runCatching { App.repo.ownUid() }.getOrNull()
        if (target.isNullOrBlank()) {
            tabState.error = "未登录"
            return@LaunchedEffect
        }
        if (tabState.loadedUid != null && tabState.loadedUid != target) {
            tabState.headerCollapsePx = 0f
            tabState.headerTailOffsetPx = 0f
        }
        tabState.resolvedUid = target
        if (tabState.loadedUid == target && tabState.user != null) {
            if (!tabState.filter.active && !tabState.albumWall.loaded && !tabState.videoWall.loaded) {
                val cached = SharedProfileStatusesCache.get(profileCacheKey(target))
                if (cached != null) {
                    tabState.restoreMediaWalls(cached, App.repo.deletedStatusIds)
                }
            }
            return@LaunchedEffect
        }
        // 优先命中内存缓存：刚看过该博主的微博/相册/视频再进来时直接复用已加载分页，减少重复请求。
        val cached = if (tabState.filter.active) null else SharedProfileStatusesCache.get(profileCacheKey(target))
        if (cached != null && cached.items.isNotEmpty()) {
            val deleted = App.repo.deletedStatusIds
            val liveItems = if (deleted.isEmpty()) {
                cached.items
            } else {
                cached.items.filterNot { it.id in deleted || (it.mid.isNotBlank() && it.mid in deleted) }
            }
            if (liveItems.isNotEmpty()) {
                tabState.user = cached.user ?: runCatching { App.repo.profile(target) }.getOrNull()
                tabState.restoreProfilePage(target, cached, liveItems, deleted)
                if (cached.user == null && tabState.user != null || liveItems.size != cached.items.size) {
                    persistProfileCache(target, cachedAtMs = cached.cachedAtMs)
                }
                return@LaunchedEffect
            }
        }
        tabState.albumWall.reset()
        tabState.videoWall.reset()
        if (tabState.user == null) {
            tabState.user = peekUserPreview(target)
        }
        coroutineScope {
            val profileJob = launch {
                val fetchedUser = runCatching { App.repo.profile(target) }.getOrNull()
                if (fetchedUser != null) {
                    tabState.user = mergeUserPreview(tabState.user, fetchedUser)
                }
            }
            loadStatuses(true, force = false)
            profileJob.join()
        }
        persistProfileCache(target)
    }

    suspend fun ensureMediaYearsResolved(
        targetTab: ProfileContentTab,
        showIndicator: Boolean,
    ) {
        val target = tabState.resolvedUid ?: return
        if (targetTab == ProfileContentTab.Posts) return
        val wall = mediaWallStateFor(targetTab)
        if ((wall.end && wall.jumpedToLabel == null) || wall.knownPopulatedYears != null) return
        val isVideo = targetTab == ProfileContentTab.Videos
        val window = tabState.mediaAccessWindow ?: App.repo.profileMediaAccessWindow(target).also {
            tabState.mediaAccessWindow = it
        }
        val today = todayDateValue()
        val loadedYms = wall.items.mapNotNull { resolveMediaWallItemYearMonth(it) }.toSet()
        val baseRange = resolveEffectiveMediaAccessRange(
            todayYear = today.year,
            todayMonth = today.month,
            loadedYearMonths = loadedYms,
            accessWindow = window,
            minLoadedYearMonthWhenEnded = null,
        )
        val loadedYears = loadedYms.map { it.year }.toSet()
        App.repo.cachedPopulatedMediaYears(target, isVideo, baseRange.years, loadedYears)?.let { cached ->
            wall.knownPopulatedYears = cached
            return
        }
        if (showIndicator) wall.probingAvailability = true
        try {
            val years = App.repo.discoverPopulatedMediaYears(
                uid = target,
                isVideo = isVideo,
                candidateYears = baseRange.years,
                loadedYearMonths = loadedYms,
                minBound = baseRange.minYearMonth,
                maxBound = baseRange.maxYearMonth,
            )
            if (years != null) {
                wall.knownPopulatedYears = years
            }
        } finally {
            if (showIndicator) wall.probingAvailability = false
        }
    }

    // C18 / C20 / C22: 切到「相册」或「视频」页签时按需拉取首屏，并提前在后台静默完成年份可用性确认，点开选择器零等待。
    LaunchedEffect(tabState.resolvedUid, selectedTab) {
        if (selectedTab == ProfileContentTab.Posts) return@LaunchedEffect
        val wall = mediaWallStateFor(selectedTab)
        if (!wall.loaded && !wall.loading) {
            loadMediaWall(selectedTab, reset = true)
        }
        if (!wall.end && wall.jumpedToLabel == null && selectedTab == ProfileContentTab.Videos) {
            var autoPages = 0
            while (autoPages < 2 && wall.items.size < 8 && !wall.end && wall.error == null && !wall.loading) {
                autoPages++
                if (!loadMediaWall(selectedTab, reset = false)) break
            }
        }
        ensureMediaYearsResolved(selectedTab, showIndicator = false)
    }

    LaunchedEffect(tabState.resolvedUid, monthPickerTab) {
        val openTab = monthPickerTab ?: return@LaunchedEffect
        ensureMediaYearsResolved(openTab, showIndicator = true)
    }

    LaunchedEffect(tabState.resolvedUid) {
        val target = tabState.resolvedUid ?: return@LaunchedEffect
        if (App.repo.guest || target.isBlank()) {
            tabState.fanGroups = emptyList()
            return@LaunchedEffect
        }
        tabState.fanGroups = runCatching { App.repo.fetchProfileFanGroups(target) }.getOrDefault(emptyList())
    }

    // 顶栏菜单要用头像和昵称，资料加载完就往上同步一份。
    LaunchedEffect(tabState.user) { onUser(tabState.user) }
    LaunchedEffect(tabState) {
        App.profileUpdatedEvents.collect { updated ->
            val target = tabState.resolvedUid ?: tabState.user?.id
            if (!target.isNullOrBlank() && updated.id == target) {
                tabState.user = updated
            }
        }
    }

    // 服务端说这个人被设了特别关注、本机又没记过标记，就补一次初值；之后一律以本机为准。
    LaunchedEffect(tabState.user?.id, tabState.user?.specialFollow) {
        val loaded = tabState.user ?: return@LaunchedEffect
        if (loaded.specialFollow && !FollowTags.has(loaded.id)) {
            FollowTags.set(loaded.id, FollowTag.Special)
        }
    }

    val activeScrollTarget = when (selectedTab) {
        ProfileContentTab.Posts -> ProfileScrollTarget.ListTarget(listState)
        ProfileContentTab.Album -> if (waterfallAggregate) {
            ProfileScrollTarget.StaggeredTarget(albumGridState)
        } else {
            ProfileScrollTarget.ListTarget(albumListState)
        }
        ProfileContentTab.Videos -> if (waterfallAggregate) {
            ProfileScrollTarget.StaggeredTarget(videoGridState)
        } else {
            ProfileScrollTarget.ListTarget(videoListState)
        }
    }

    LaunchedEffect(activeScrollTarget, selectedTab, tabState.resolvedUid) {
        snapshotFlow {
            val nearBottom = activeScrollTarget.nearBottom()
            val readyForMore = when (selectedTab) {
                ProfileContentTab.Posts -> tabState.items.isNotEmpty() && !tabState.loading && !tabState.end && !tabState.filterScanPaused && tabState.error == null
                else -> {
                    val wall = mediaWallStateFor(selectedTab)
                    wall.loaded && wall.items.isNotEmpty() && !wall.loading && !wall.end && wall.error == null
                }
            }
            val itemCount = when (selectedTab) {
                ProfileContentTab.Posts -> tabState.items.size
                else -> mediaWallStateFor(selectedTab).items.size
            }
            Triple(nearBottom, readyForMore, itemCount)
        }.collect { (nearBottom, readyForMore, _) ->
            if (!nearBottom || !readyForMore) return@collect
            if (selectedTab == ProfileContentTab.Posts) {
                loadStatuses(false)
            } else {
                loadMediaWall(selectedTab, reset = false)
            }
        }
    }

    // 吸顶阶段停在第二行位置，继续上滑时同步把资料头剩余一截彻底推出屏幕顶部（bottom <= 0）。
    val dockCollapsePx = tabState.dockCollapsePx(tabBandTopPx, effectiveDockedTopPx)
    val tailCollapsePx = tabState.tailCollapsePx(tabBandTopPx, effectiveDockedTopPx)
    val headerGeometrySynced = tabState.baseHeaderHeightPx > 0 &&
        !tabState.baseHeaderMeasuredDockedTopPx.isNaN() &&
        abs(tabState.baseHeaderMeasuredDockedTopPx - effectiveDockedTopPx) <= 0.5f
    var prevSyncedDockCollapsePx by remember(tabState) { mutableFloatStateOf(Float.NaN) }
    var prevSyncedTailCollapsePx by remember(tabState) { mutableFloatStateOf(Float.NaN) }
    LaunchedEffect(headerGeometrySynced, dockCollapsePx, tailCollapsePx) {
        if (!headerGeometrySynced) return@LaunchedEffect
        val prevDock = if (prevSyncedDockCollapsePx.isNaN()) dockCollapsePx else prevSyncedDockCollapsePx
        val prevTail = if (prevSyncedTailCollapsePx.isNaN()) tailCollapsePx else prevSyncedTailCollapsePx
        val (nextCollapse, nextTail) = ProfileHeaderCollapseMath.reconcileOnBoundsChange(
            currentCollapsePx = tabState.headerCollapsePx,
            currentTailOffsetPx = tabState.headerTailOffsetPx,
            prevDockCollapsePx = prevDock,
            prevTailCollapsePx = prevTail,
            nextDockCollapsePx = dockCollapsePx,
            nextTailCollapsePx = tailCollapsePx,
            tabScrollPx = activeScrollTarget.topBarScrollPx(),
        )
        tabState.headerCollapsePx = nextCollapse
        tabState.headerTailOffsetPx = nextTail
        prevSyncedDockCollapsePx = dockCollapsePx
        prevSyncedTailCollapsePx = tailCollapsePx
    }

    LaunchedEffect(activeScrollTarget, tabState, tabBandTopPx, effectiveDockedTopPx) {
        var prevScrollPx: Float? = null
        snapshotFlow { activeScrollTarget.topBarScrollPx() }.collect { scrollPx ->
            val prev = prevScrollPx
            prevScrollPx = scrollPx
            if (prev == null || scrollPx == prev) return@collect
            val dock = tabState.dockCollapsePx(tabBandTopPx, effectiveDockedTopPx)
            val tailMax = tabState.tailCollapsePx(tabBandTopPx, effectiveDockedTopPx)
            if (tabState.headerCollapsePx >= dock - 1f && tailMax > 0f) {
                if (scrollPx > prev) {
                    tabState.headerTailOffsetPx = maxOf(tabState.headerTailOffsetPx, scrollPx).coerceIn(0f, tailMax)
                } else if (activeScrollTarget.scrollable.isScrollInProgress) {
                    tabState.headerTailOffsetPx = minOf(tabState.headerTailOffsetPx, scrollPx).coerceIn(0f, tailMax)
                }
            }
        }
    }

    RegisterScrollToTopHeaderReset {
        headerAutoRetractJob?.cancel()
        topBounceJob?.cancel()
        tabState.topBouncePx = 0f
        val startTail = tabState.headerTailOffsetPx
        val startCollapse = tabState.headerCollapsePx
        val total = startTail + startCollapse
        if (total <= 0f) return@RegisterScrollToTopHeaderReset
        Animatable(total).animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        ) {
            val remaining = value
            if (remaining <= startCollapse) {
                tabState.headerTailOffsetPx = 0f
                tabState.headerCollapsePx = remaining
            } else {
                tabState.headerTailOffsetPx = remaining - startCollapse
                tabState.headerCollapsePx = startCollapse
            }
        }
    }

    val headerCollapseConnection = remember(tabState, tabBandTopPx, effectiveDockedTopPx, maxTopBouncePx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    headerAutoRetractJob?.cancel()
                    headerFlingJob?.cancel()
                }
                if (tabState.topBouncePx > 0.5f && available.y < 0f) {
                    topBounceJob?.cancel()
                    val bounceConsume = minOf(-available.y, tabState.topBouncePx)
                    tabState.topBouncePx -= bounceConsume
                    val restY = available.y + bounceConsume
                    if (restY >= 0f || pullState.dragOffset > 0.5f) {
                        return Offset(0f, -bounceConsume)
                    }
                    val dock = tabState.dockCollapsePx(tabBandTopPx, effectiveDockedTopPx)
                    val (nextCollapse, collapseConsumedY) = ProfileHeaderCollapseMath.collapseDelta(
                        currentCollapsePx = tabState.headerCollapsePx,
                        maxCollapsePx = dock,
                        deltaY = restY,
                    )
                    tabState.headerCollapsePx = nextCollapse
                    return Offset(0f, -bounceConsume + collapseConsumedY)
                }
                if (available.y >= 0f || pullState.dragOffset > 0.5f) return Offset.Zero
                val dock = tabState.dockCollapsePx(tabBandTopPx, effectiveDockedTopPx)
                val (nextCollapse, consumedY) = ProfileHeaderCollapseMath.collapseDelta(
                    currentCollapsePx = tabState.headerCollapsePx,
                    maxCollapsePx = dock,
                    deltaY = available.y,
                )
                tabState.headerCollapsePx = nextCollapse
                return Offset(0f, consumedY)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput) {
                    headerAutoRetractJob?.cancel()
                    headerFlingJob?.cancel()
                }
                if (available.y <= 0f) return Offset.Zero
                val (nextCollapse, nextTail, consumedY) = ProfileHeaderCollapseMath.expandTwoStage(
                    currentCollapsePx = tabState.headerCollapsePx,
                    currentTailOffsetPx = tabState.headerTailOffsetPx,
                    deltaY = available.y,
                )
                tabState.headerCollapsePx = nextCollapse
                tabState.headerTailOffsetPx = nextTail
                return Offset(0f, consumedY)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (tabState.topBouncePx > 0.5f && available.y < -50f) {
                    topBounceJob?.cancel()
                    topBounceJob = scope.launch {
                        Animatable(tabState.topBouncePx).animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 500f),
                        ) { tabState.topBouncePx = value }
                        tabState.topBouncePx = 0f
                    }
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (available.y <= 0f) {
                    if (tabState.topBouncePx > 0.5f && topBounceJob?.isActive != true) {
                        topBounceJob = scope.launch {
                            Animatable(tabState.topBouncePx).animateTo(
                                targetValue = 0f,
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
                            ) { tabState.topBouncePx = value }
                            tabState.topBouncePx = 0f
                        }
                    }
                    return Velocity.Zero
                }
                val hasHeaderToExpand = tabState.headerCollapsePx > 0f || tabState.headerTailOffsetPx > 0f
                if (hasHeaderToExpand && available.y > 120f) {
                    topBounceJob?.cancel()
                    tabState.topBouncePx = 0f
                    val startTail = tabState.headerTailOffsetPx
                    val startCollapse = tabState.headerCollapsePx
                    val total = startTail + startCollapse
                    Animatable(total).animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 180, easing = LinearOutSlowInEasing),
                    ) {
                        val remaining = value
                        if (remaining <= startCollapse) {
                            tabState.headerTailOffsetPx = 0f
                            tabState.headerCollapsePx = remaining
                        } else {
                            tabState.headerTailOffsetPx = remaining - startCollapse
                            tabState.headerCollapsePx = startCollapse
                        }
                    }
                } else if (!hasHeaderToExpand &&
                    pullState.refreshState == FullPageRefreshState.Idle &&
                    pullState.dragOffset <= 0.5f &&
                    available.y > 300f
                ) {
                    topBounceJob?.cancel()
                    topBounceJob = scope.launch {
                        val peak = (available.y * 0.018f).coerceIn(0f, maxTopBouncePx)
                        val anim = Animatable(tabState.topBouncePx)
                        anim.animateTo(peak, tween(durationMillis = 110, easing = LinearOutSlowInEasing)) {
                            tabState.topBouncePx = value
                        }
                        anim.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = 320f)) {
                            tabState.topBouncePx = value
                        }
                        tabState.topBouncePx = 0f
                    }
                } else if (tabState.topBouncePx > 0.5f && topBounceJob?.isActive != true) {
                    topBounceJob = scope.launch {
                        Animatable(tabState.topBouncePx).animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
                        ) { tabState.topBouncePx = value }
                        tabState.topBouncePx = 0f
                    }
                }
                // 吞掉触顶剩余向下 fling，禁止列表独立走 overScrollVertical 向下撕裂与悬浮胶囊的同步位置。
                return Velocity(0f, available.y)
            }
        }
    }

    val headerNestedDispatcher = remember { NestedScrollDispatcher() }
    val currentActiveScrollTarget by rememberUpdatedState(activeScrollTarget)
    // 使用平台默认的惯性曲线：iOS 走 CupertinoFlingBehavior（UIScrollView 衰减），Android 走样条衰减，
    // 避免在 iOS 上从头部区域快速上滑后顶栏收起瞬间退化成偏短偏慢的 Android 衰减。
    val headerFlingBehavior = ScrollableDefaults.flingBehavior()
    val headerDraggableState = rememberDraggableState { delta ->
        headerAutoRetractJob?.cancel()
        headerFlingJob?.cancel()
        val preConsumed = headerNestedDispatcher.dispatchPreScroll(
            available = Offset(0f, delta),
            source = NestedScrollSource.UserInput,
        )
        val afterPre = delta - preConsumed.y
        val listConsumed = if (abs(afterPre) > 0.001f) {
            -currentActiveScrollTarget.scrollable.dispatchRawDelta(-afterPre)
        } else {
            0f
        }
        if (listConsumed > 0f) {
            val dock = tabState.dockCollapsePx(tabBandTopPx, effectiveDockedTopPx)
            val tailMax = tabState.tailCollapsePx(tabBandTopPx, effectiveDockedTopPx)
            val curScroll = currentActiveScrollTarget.topBarScrollPx()
            if (tabState.headerCollapsePx >= dock - 1f && curScroll < tabState.headerTailOffsetPx) {
                tabState.headerTailOffsetPx = curScroll.coerceIn(0f, tailMax)
            }
        }
        val consumed = preConsumed.y + listConsumed
        headerNestedDispatcher.dispatchPostScroll(
            consumed = Offset(0f, consumed),
            available = Offset(0f, delta - consumed),
            source = NestedScrollSource.UserInput,
        )
    }

    val wallpaperActive = LocalFeedWallpaperActive.current
    CoboFullPagePullToRefresh(
        isRefreshing = tabState.refreshing,
        onRefresh = {
            scope.launch {
                tabState.resolvedUid?.let { target ->
                    tabState.user = runCatching { App.repo.profile(target, force = true) }.getOrNull()
                    if (!App.repo.guest) {
                        tabState.fanGroups = runCatching {
                            App.repo.fetchProfileFanGroups(target, force = true)
                        }.getOrDefault(tabState.fanGroups)
                    }
                }
                if (selectedTab == ProfileContentTab.Posts) {
                    loadStatuses(true, force = true, showRefresh = true)
                } else {
                    loadMediaWall(selectedTab, reset = true, force = true, showRefresh = true)
                }
            }
        },
        modifier = modifier,
        state = pullState,
        contentPadding = PaddingValues(top = topInset),
        // 下拉时不让整页往下走，而是把封面往下拉长；自带的提示会被封面盖住，改由封面自己显示。
        colors = fullPagePullToRefreshColors(
            backgroundColor = if (LocalVerticalRailBleedSlot.current != null || wallpaperActive) {
                Color.Transparent
            } else {
                pageSurfaceColor()
            },
            textColor = Color.Transparent,
            indicatorColor = Color.Transparent,
        ),
        refreshTexts = FullPageRefreshTexts,
        completeHoldDurationMillis = FullPageRefreshHoldMillis,
    ) {
        val listTopPadding = with(density) {
            effectiveDockedBottomPx.toDp()
        } + 4.dp
        Box(
            modifier = Modifier
                .fillMaxSize()
                // 先反向抵消 FullPagePullToRefresh 的下移，触底弹性改为各分页 LazyColumn 自身承接。
                .offset { IntOffset(0, -pullState.dragOffset.roundToInt()) }
                .nestedScroll(headerCollapseConnection),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .offset {
                        val dock = tabState.dockCollapsePx(tabBandTopPx, effectiveDockedTopPx)
                        IntOffset(
                            0,
                            (dock - tabState.headerCollapsePx + pullState.dragOffset + tabState.topBouncePx).roundToInt(),
                        )
                    }
                    .drawWithContent {
                        val dock = tabState.dockCollapsePx(tabBandTopPx, effectiveDockedTopPx)
                        val dockFrac = ProfileHeaderCollapseMath.dockFraction(
                            headerCollapsePx = tabState.headerCollapsePx,
                            dockCollapsePx = dock,
                            rampPx = dockRampPx,
                        )
                        val baseClipTop = ((1f - dockFrac) * effectiveDockedBottomPx)
                            .coerceAtLeast(0f)
                        if (baseClipTop > 0.5f) {
                            clipRect(top = baseClipTop) { this@drawWithContent.drawContent() }
                        } else {
                            drawContent()
                        }
                    },
            ) { page ->
                val pageTab = tabs[page]
                val pageListState = when (page) {
                    0 -> listState
                    1 -> albumListState
                    else -> videoListState
                }
                val pageGridState = when (page) {
                    1 -> albumGridState
                    else -> videoGridState
                }
                if (page > 0 && waterfallAggregate) {
                    BindScrollToTop(pageGridState, enabled = pagerState.settledPage == page)
                } else {
                    BindScrollToTop(pageListState, enabled = pagerState.settledPage == page)
                }
                ProfileContentPagerPage(
                    nav = nav,
                    tab = pageTab,
                    tabState = tabState,
                    listState = pageListState,
                    gridState = pageGridState,
                    topPadding = listTopPadding,
                    extraBottom = extraBottom,
                    onRefreshStatuses = {
                        scope.launch {
                            if (tabState.user == null) {
                                tabState.resolvedUid?.let {
                                    tabState.user = runCatching { App.repo.profile(it, force = true) }.getOrNull()
                                }
                            }
                            loadStatuses(true, force = true, showRefresh = true)
                        }
                    },
                    onLoadMoreStatuses = {
                        scope.launch {
                            tabState.error = null
                            loadStatuses(false)
                        }
                    },
                    onRetryMediaWall = { targetTab ->
                        scope.launch { loadMediaWall(targetTab, reset = true, force = true) }
                    },
                    onLoadMoreMediaWall = { targetTab ->
                        scope.launch {
                            mediaWallStateFor(targetTab).error = null
                            loadMediaWall(targetTab, reset = false)
                        }
                    },
                    onMonthHeaderClick = { targetTab, group ->
                        monthPickerInitial = group.yearMonth
                        monthPickerTab = targetTab
                    },
                    onResetMediaJump = { targetTab ->
                        scope.launch { resetMediaJumpToLatest(targetTab) }
                    },
                    onMediaClusterClick = { selectedMediaCluster = it },
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .offset {
                        IntOffset(0, -(tabState.headerCollapsePx + tabState.headerTailOffsetPx).roundToInt())
                    }
                    .layout { measurable, constraints ->
                        val placeable = measurable.measure(constraints.copy(minHeight = 0))
                        val dragPx = (pullState.dragOffset + tabState.topBouncePx).roundToInt()
                        // 仅在扣除实时下拉与回弹拉伸量后的基准高度真正变化时才回写，避免拖拽过程每帧多余重组。
                        val measuredBase = (placeable.height - dragPx).coerceAtLeast(0)
                        if (measuredBase != tabState.baseHeaderHeightPx) {
                            tabState.baseHeaderHeightPx = measuredBase
                        }
                        if (tabState.baseHeaderMeasuredDockedTopPx != effectiveDockedTopPx) {
                            tabState.baseHeaderMeasuredDockedTopPx = effectiveDockedTopPx
                        }
                        layout(placeable.width, placeable.height) {
                            placeable.placeRelative(0, 0)
                        }
                    }
                    .nestedScroll(NoOpNestedScrollConnection, headerNestedDispatcher)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            headerAutoRetractJob?.cancel()
                            headerFlingJob?.cancel()
                        }
                    }
                    .draggable(
                        orientation = Orientation.Vertical,
                        state = headerDraggableState,
                        onDragStopped = { velocity ->
                            headerFlingJob?.cancel()
                            headerFlingJob = scope.launch {
                                val available = Velocity(0f, velocity)
                                val preVel = headerNestedDispatcher.dispatchPreFling(available)
                                var remVel = available - preVel
                                var consumedVel = preVel
                                if (abs(remVel.y) > 50f && pullState.refreshState == FullPageRefreshState.Idle) {
                                    val target = currentActiveScrollTarget
                                    var lastLeftoverVelocity = 0f
                                    target.scrollable.scroll {
                                        val wrapperScope = object : ScrollScope {
                                            override fun scrollBy(pixels: Float): Float {
                                                if (abs(pixels) < 0.001f) return 0f
                                                val dragDelta = -pixels
                                                val pre = headerNestedDispatcher.dispatchPreScroll(
                                                    available = Offset(0f, dragDelta),
                                                    source = NestedScrollSource.SideEffect,
                                                )
                                                val afterPre = dragDelta - pre.y
                                                val listConsumedPx = if (abs(afterPre) > 0.001f) {
                                                    this@scroll.scrollBy(-afterPre)
                                                } else {
                                                    0f
                                                }
                                                val listConsumedDrag = -listConsumedPx
                                                if (listConsumedDrag > 0f) {
                                                    val dock = tabState.dockCollapsePx(tabBandTopPx, effectiveDockedTopPx)
                                                    val tailMax = tabState.tailCollapsePx(tabBandTopPx, effectiveDockedTopPx)
                                                    val curScroll = target.topBarScrollPx()
                                                    if (tabState.headerCollapsePx >= dock - 1f && curScroll < tabState.headerTailOffsetPx) {
                                                        tabState.headerTailOffsetPx = curScroll.coerceIn(0f, tailMax)
                                                    }
                                                }
                                                val stepConsumedDrag = pre.y + listConsumedDrag
                                                val post = headerNestedDispatcher.dispatchPostScroll(
                                                    consumed = Offset(0f, stepConsumedDrag),
                                                    available = Offset(0f, dragDelta - stepConsumedDrag),
                                                    source = NestedScrollSource.SideEffect,
                                                )
                                                return -(stepConsumedDrag + post.y)
                                            }
                                        }
                                        lastLeftoverVelocity = with(headerFlingBehavior) {
                                            wrapperScope.performFling(-remVel.y)
                                        }
                                    }
                                    remVel = Velocity(0f, -lastLeftoverVelocity)
                                    consumedVel = Velocity(0f, velocity - remVel.y)
                                }
                                headerNestedDispatcher.dispatchPostFling(consumedVel, remVel)
                            }
                        },
                    ),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            if (LocalVerticalRailBleedSlot.current != null || wallpaperActive) {
                                Color.Transparent
                            } else {
                                pageSurfaceColor()
                            },
                        ),
                ) {
                    val haptic = LocalHapticFeedback.current
                    val currentUser = tabState.user
                    val tag = FollowTags[currentUser?.id ?: uid]
                    val targetId = currentUser?.id ?: tabState.resolvedUid
                    val isSelf = !App.repo.guest && !targetId.isNullOrBlank() && targetId == App.repo.session?.uid
                    val currentFollowing = currentUser?.let { App.repo.isFollowingUser(it.id, it.following) } == true
                    val dmTargetId = targetId.orEmpty()
                    val showHeaderDm = resolveProfileDirectMessagePlacement(
                        headerStyle = App.settings.profileHeaderStyle,
                        canDirectMessage = shouldShowProfileDirectMessageAction(
                            targetUid = dmTargetId,
                            sessionUid = App.repo.session?.uid,
                            guest = App.repo.guest,
                        ),
                    ) == ProfileDirectMessagePlacement.HeaderBesideFollow
                    ProfileHeader(
                        user = currentUser?.copy(following = currentFollowing),
                        tag = tag,
                        topInset = topInset,
                        pullState = pullState,
                        extraStretchPx = { tabState.topBouncePx },
                        scrollOffsetPx = { tabState.headerCollapsePx },
                        editableProfile = isSelf,
                        followBackdrop = followBackdrop,
                        fanGroups = tabState.fanGroups,
                        onDirectMessage = if (showHeaderDm) {
                            {
                                resolveProfileDirectMessageRoute(
                                    targetUid = dmTargetId,
                                    user = currentUser,
                                    remark = UserRemarks[dmTargetId],
                                )?.let { nav.push(it) }
                            }
                        } else {
                            null
                        },
                        onFanGroupClick = { group ->
                            if (group.joined) {
                                nav.push(
                                    Route.Chat(
                                        name = group.name,
                                        gid = group.id,
                                        memberCount = group.memberCount,
                                        bulletin = group.summary,
                                    ),
                                )
                            } else {
                                selectedFanGroup = group
                            }
                        },
                        onActiveCover = onActiveCover,
                        onCover = { pics, i -> nav.push(Route.Images(pics, i)) },
                        carouselActive = effectiveCarouselActive,
                        onAvatar = { avatarUrl ->
                            nav.push(
                                Route.Images(
                                    pics = listOf(Pic(thumb = avatarUrl, large = avatarUrl)),
                                    index = 0,
                                    editableAvatar = isSelf,
                                ),
                            )
                        },
                        onRename = if (isSelf) {
                            { newName ->
                                runCatching {
                                    App.repo.updateProfileBasic(
                                        screenName = newName,
                                        membership = currentUser?.membership ?: Membership.None,
                                    )
                                }
                            }
                        } else null,
                        onEditProfile = if (isSelf) onEditProfile else null,
                        onStatusesClick = {
                            scope.launch { pagerState.animateScrollToPage(0) }
                        },
                        onRelations = { kind ->
                            val target = currentUser?.id ?: tabState.resolvedUid
                            if (!target.isNullOrBlank()) nav.push(Route.Relations(target, kind))
                        },
                        followLabel = when {
                            App.repo.guest -> if (tag == FollowTag.Local) "已本地关注" else "本地关注"
                            currentFollowing -> "已关注"
                            else -> "关注"
                        },
                        onFollow = currentUser?.let { target ->
                            if (App.repo.guest) {
                                // 纯本地模式没有账号可关注，按钮直接切本机的「本地关注」标记。
                                {
                                    val on = FollowTags[target.id] == FollowTag.Local
                                    haptic.performToggleFeedback(!on)
                                    FollowTags.set(target.id, if (on) null else FollowTag.Local)
                                    App.notifyFollowChanged()
                                    App.toast(if (on) "已取消本地关注" else "已加入本地关注")
                                }
                            } else if (target.id == App.repo.session?.uid) {
                                null
                            } else {
                                {
                                    if (!App.repo.isFollowInFlight(target.id)) {
                                        val targetFollow = !currentFollowing
                                        haptic.performToggleFeedback(targetFollow)
                                        scope.launch {
                                            runCatching { App.repo.follow(target.id, targetFollow) }
                                                .onSuccess { applied ->
                                                    if (applied) {
                                                        tabState.user = target.copy(
                                                            following = targetFollow,
                                                            followers = (target.followers +
                                                                if (targetFollow) 1 else -1).coerceAtLeast(0),
                                                        )
                                                        App.notifyFollowChanged()
                                                        App.toast(if (targetFollow) "已关注" else "已取消关注")
                                                        if (targetFollow) App.maybePromptFollowGroup(target.id)
                                                    }
                                                }
                                                .onFailure {
                                                    if (!App.requestRiskVerify(it, "关注")) {
                                                        App.toast(it.message ?: "操作失败")
                                                    }
                                                }
                                        }
                                    }
                                }
                            }
                        },
                    )
                    val mutedUid = tabState.user?.id ?: tabState.resolvedUid ?: uid.orEmpty()
                    val isProfileSelf = !App.repo.guest && mutedUid.isNotBlank() && mutedUid == App.repo.session?.uid
                    val activeMuteMode = if (!isProfileSelf) ContentFilters.muteMode(mutedUid) else null
                    if (activeMuteMode != null) {
                        CoboFeedCardSurface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = 8.dp, end = 12.dp),
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (activeMuteMode == MuteUserMode.All) {
                                        "已本地静音该用户（主页内容仍可见）"
                                    } else {
                                        "已屏蔽该用户的转发（主页内容仍可见）"
                                    },
                                    fontSize = 13.sp,
                                    color = COUITheme.colorScheme.onSurfaceSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "解除",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = COUITheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            ContentFilters.setMutedUser(mutedUid, "", null)
                                            App.toast("已取消本地屏蔽")
                                        }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val pickerWall = monthPickerTab?.let(::mediaWallStateFor)
    val loadedPickerYearMonths = remember(pickerWall?.items?.toList()) {
        pickerWall?.items?.mapNotNull { resolveMediaWallItemYearMonth(it) }?.toSet().orEmpty()
    }
    MediaMonthPickerDialog(
        show = monthPickerTab != null,
        initialYearMonth = monthPickerInitial,
        loadedYearMonths = loadedPickerYearMonths,
        feedEnded = pickerWall != null && pickerWall.end && pickerWall.jumpedToLabel == null,
        accessWindow = tabState.mediaAccessWindow,
        knownYears = pickerWall?.knownPopulatedYears,
        probingAvailability = pickerWall?.probingAvailability == true,
        hasJumpedRange = pickerWall?.jumpedToLabel != null,
        onSelectMonth = { year, month ->
            val targetTab = monthPickerTab ?: return@MediaMonthPickerDialog
            scope.launch { jumpMediaWallToMonth(targetTab, year, month) }
        },
        onResetToLatest = {
            val targetTab = monthPickerTab ?: return@MediaMonthPickerDialog
            scope.launch { resetMediaJumpToLatest(targetTab) }
        },
        onDismissRequest = {
            monthPickerTab = null
        },
    )
    MediaClusterSheet(
        cluster = selectedMediaCluster,
        onPhotoClick = { pics, idx -> nav.push(Route.Images(pics, idx)) },
        onVideoClick = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
        onOpenPost = {
            if (it.id.isNotBlank() || it.mid.isNotBlank()) {
                nav.push(Route.Detail(it.id, it.mid))
            }
        },
        onDismissRequest = { selectedMediaCluster = null },
    )
    selectedFanGroup?.let { targetGroup ->
        FanGroupJoinDialog(
            group = targetGroup,
            onDismiss = { selectedFanGroup = null },
            onJoined = { joinedGroup ->
                tabState.fanGroups = tabState.fanGroups.map { existing ->
                    if (existing.id == joinedGroup.id) joinedGroup.copy(joined = true) else existing
                }
                selectedFanGroup = null
                nav.push(
                    Route.Chat(
                        name = joinedGroup.name,
                        gid = joinedGroup.id,
                        memberCount = joinedGroup.memberCount,
                        bulletin = joinedGroup.summary,
                    ),
                )
            },
        )
    }
}

@Composable
private fun ProfileContentPagerPage(
    nav: NavState,
    tab: ProfileContentTab,
    tabState: ProfileTabState,
    listState: LazyListState,
    gridState: LazyStaggeredGridState,
    topPadding: Dp,
    extraBottom: Dp,
    onRefreshStatuses: () -> Unit,
    onLoadMoreStatuses: () -> Unit,
    onRetryMediaWall: (ProfileContentTab) -> Unit,
    onLoadMoreMediaWall: (ProfileContentTab) -> Unit,
    onMonthHeaderClick: (ProfileContentTab, MediaWallMonthGroup) -> Unit,
    onResetMediaJump: (ProfileContentTab) -> Unit,
    onMediaClusterClick: (MediaWallPostCluster) -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val groupByTime = App.settings.profileMediaGroupByTime
    val waterfallAggregate = App.settings.profileMediaWaterfallAggregate
    val useWaterfallGrid = tab != ProfileContentTab.Posts && waterfallAggregate
    val mediaWall = if (tab != ProfileContentTab.Posts) {
        if (tab == ProfileContentTab.Videos) tabState.videoWall else tabState.albumWall
    } else {
        null
    }
    val wallItemsSnapshot by remember(mediaWall) {
        derivedStateOf { mediaWall?.items?.toList().orEmpty() }
    }
    val hasMediaJumpBanner = mediaWall != null && (mediaWall.jumping || mediaWall.jumpedToLabel != null)
    val preparedMediaWall = remember(tab, wallItemsSnapshot, groupByTime, useWaterfallGrid, hasMediaJumpBanner) {
        if (tab != ProfileContentTab.Posts && wallItemsSnapshot.isNotEmpty()) {
            prepareMediaWallData(
                items = wallItemsSnapshot,
                groupByTime = groupByTime,
                waterfallAggregate = useWaterfallGrid,
                headerOffsetInList = if (hasMediaJumpBanner) 1 else 0,
            )
        } else {
            null
        }
    }
    val stickyMonthSection by remember(
        preparedMediaWall,
        useWaterfallGrid,
        listState,
        gridState,
    ) {
        derivedStateOf {
            val sections = preparedMediaWall?.sections.orEmpty()
            if (sections.isEmpty()) {
                null
            } else if (useWaterfallGrid) {
                val topVisible = gridState.layoutInfo.visibleItemsInfo
                    .filter { it.offset.y + it.size.height > 0 }
                    .minByOrNull { it.offset.y }
                resolveStickyMediaMonthSectionFast(
                    sections = sections,
                    topVisibleIndex = topVisible?.index ?: gridState.firstVisibleItemIndex,
                    topVisibleOffsetPx = topVisible?.offset?.y ?: -gridState.firstVisibleItemScrollOffset,
                )
            } else {
                val topVisible = listState.layoutInfo.visibleItemsInfo
                    .firstOrNull { it.offset + it.size > 0 }
                resolveStickyMediaMonthSectionFast(
                    sections = sections,
                    topVisibleIndex = topVisible?.index ?: listState.firstVisibleItemIndex,
                    topVisibleOffsetPx = topVisible?.offset ?: -listState.firstVisibleItemScrollOffset,
                )
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        if (useWaterfallGrid && mediaWall != null) {
            val wallInitialLoading = !mediaWall.loaded && mediaWall.error == null
            val wallFooterMode = when {
                mediaWall.loading -> MediaWallFooterState.Loading
                mediaWall.error != null -> MediaWallFooterState.ErrorRetry
                mediaWall.end -> MediaWallFooterState.End
                else -> MediaWallFooterState.Hidden
            }
            LazyVerticalStaggeredGrid(
                columns = StaggeredGridCells.Fixed(2),
                state = gridState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = topPadding,
                    end = 12.dp,
                    bottom = 16.dp + navBottomPadding() + extraBottom,
                ),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalItemSpacing = 12.dp,
            ) {
                if (hasMediaJumpBanner) {
                    item(
                        key = "profile_wall_jump_banner_${tab.name}",
                        contentType = "profile_wall_jump_banner",
                        span = StaggeredGridItemSpan.FullLine,
                    ) {
                        MediaWallJumpBanner(
                            wall = mediaWall,
                            horizontalPadding = 0.dp,
                            onResetToLatest = { onResetMediaJump(tab) },
                        )
                    }
                }
                if (wallItemsSnapshot.isEmpty()) {
                    if (mediaWall.loading || wallInitialLoading || tabState.refreshing) {
                        mediaWallWaterfallSkeletonItems(
                            groupByTime = groupByTime,
                            isVideo = tab == ProfileContentTab.Videos,
                        )
                    } else {
                        item(
                            key = "profile_wall_empty_${tab.name}",
                            span = StaggeredGridItemSpan.FullLine,
                        ) {
                            MediaWallEmptyBlock(
                                tab = tab,
                                wall = mediaWall,
                                wallInitialLoading = false,
                                tabRefreshing = false,
                                onRetry = { onRetryMediaWall(tab) },
                            )
                        }
                    }
                } else {
                    mediaAlbumStaggeredItems(
                        items = wallItemsSnapshot,
                        groupByTime = groupByTime,
                        onMonthHeaderClick = { group -> onMonthHeaderClick(tab, group) },
                        onPhotoClick = { pics, idx -> nav.push(Route.Images(pics, idx)) },
                        onVideoClick = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                        onClusterClick = onMediaClusterClick,
                        onOpenPost = {
                            if (it.id.isNotBlank() || it.mid.isNotBlank()) {
                                nav.push(Route.Detail(it.id, it.mid))
                            }
                        },
                        prepared = preparedMediaWall,
                    )
                    item(
                        key = "profile_footer_${tab.name}",
                        span = StaggeredGridItemSpan.FullLine,
                    ) {
                        MediaWallFooter(
                            state = wallFooterMode,
                            loadingText = "正在加载更多…",
                            errorText = "加载失败，轻点重试",
                            endText = "长按任意缩略图可查看原微博",
                            onLoadMore = { onLoadMoreMediaWall(tab) },
                        )
                    }
                }
            }
        } else {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical(),
            contentPadding = PaddingValues(
                top = topPadding,
                bottom = 16.dp + navBottomPadding() + extraBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(if (tab == ProfileContentTab.Posts) 8.dp else 3.dp),
        ) {
        if (tab == ProfileContentTab.Posts) {
            if (tabState.items.isEmpty()) {
                val showPostsSkeleton = tabState.error == null &&
                    (tabState.loading || tabState.refreshing || (!tabState.end && tabState.loadedUid == null))
                if (showPostsSkeleton) {
                    items(4, key = { "profile_posts_skeleton_$it" }, contentType = { "profile_posts_skeleton" }) { index ->
                        ProfilePostsSkeletonCard(index = index)
                    }
                } else {
                    item(key = "profile_empty_state_posts") {
                        when {
                            tabState.error != null -> ErrorState(tabState.error!!, onRetry = onRefreshStatuses)
                            // 时间筛选只能扫到已翻过的分页，扫不到时要说清是「这个范围没找到」，
                            // 而不是让用户以为这个号没有微博。
                            tabState.filter.active && tabState.filterScanPaused -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 48.dp, horizontal = 32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = "已扫描近期微博，暂未找到符合条件的内容",
                                        fontSize = 14.sp,
                                        color = COUITheme.colorScheme.onSurfaceSecondary,
                                    )
                                    Spacer(Modifier.height(12.dp))
                                    Text(
                                        text = "继续查找更早微博",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = COUITheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(onClick = onLoadMoreStatuses)
                                            .padding(horizontal = 16.dp, vertical = 8.dp),
                                    )
                                }
                            }
                            tabState.filter.active -> EmptyState("已筛选全部相关微博，没有找到符合条件的内容")
                            else -> EmptyState("还没有微博")
                        }
                    }
                }
            } else {
                itemsIndexed(tabState.items, key = { _, s -> s.id }) { _, status ->
                    val origin = rememberExpandOrigin()
                    val topBar = LocalTopBarBounds.current
                    val bottomBar = LocalBottomBarBounds.current
                    SideEffect {
                        origin.listState = listState
                        origin.rowKey = status.id
                        origin.originKey = "card:${status.id}"
                        origin.topBar = topBar
                        origin.bottomBar = bottomBar
                    }
                    StatusCard(
                        status = status,
                        modifier = Modifier.padding(horizontal = 12.dp).expandOrigin(origin),
                        onOpen = { nav.push(Route.Detail(status.id, status.mid), origin) },
                        onUser = { nav.push(Route.Profile(it.id)) },
                        onImage = { pics, i -> nav.push(Route.Images(pics, i), origin) },
                        onVideo = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                        onLike = {
                            scope.launch {
                                val updated = App.toggleStatusLike(status) ?: return@launch
                                val currentIdx = tabState.items.indexOfFirst { it.id == status.id }
                                if (currentIdx >= 0) tabState.items[currentIdx] = updated
                            }
                        },
                        onRepost = {
                            nav.push(
                                Route.Detail(status.id, status.mid, initialSection = DetailInitialSection.Reposts),
                                origin,
                            )
                        },
                        onComment = {
                            if (!App.maybeOpenQuickCommentComposer(status)) {
                                nav.push(
                                    Route.Detail(status.id, status.mid, initialSection = DetailInitialSection.Comments),
                                    origin,
                                )
                            }
                        },
                        onOpenQuoted = { quoted, quotedOrigin ->
                            quotedOrigin.attachToRow(listState, status.id, topBar, bottomBar)
                            nav.push(Route.Detail(quoted.id, quoted.mid), quotedOrigin)
                        },
                    )
                }
                val postsFooterMode = when {
                    tabState.loading -> MediaWallFooterState.Loading
                    tabState.error != null -> MediaWallFooterState.ErrorRetry
                    tabState.end -> MediaWallFooterState.End
                    tabState.filterScanPaused -> MediaWallFooterState.ManualLoadMore
                    else -> MediaWallFooterState.Hidden
                }
                item(key = "profile_footer_posts") {
                    MediaWallFooter(
                        state = postsFooterMode,
                        loadingText = "正在加载更多…",
                        loadMoreText = "已扫描近期微博，轻点继续向更早查找",
                        errorText = "加载失败，轻点重试",
                        endText = "没有更多了",
                        onLoadMore = onLoadMoreStatuses,
                    )
                }
            }
        } else {
            val wall = if (tab == ProfileContentTab.Videos) tabState.videoWall else tabState.albumWall
            val wallInitialLoading = !wall.loaded && wall.error == null
            if (wall.jumping || wall.jumpedToLabel != null) {
                item(
                    key = "profile_wall_jump_banner_${tab.name}",
                    contentType = "profile_wall_jump_banner",
                ) {
                    MediaWallJumpBanner(
                        wall = wall,
                        horizontalPadding = 12.dp,
                        onResetToLatest = { onResetMediaJump(tab) },
                    )
                }
            }
            if (wallItemsSnapshot.isEmpty()) {
                if (wall.loading || wallInitialLoading || tabState.refreshing) {
                    mediaWallGridSkeletonItems(
                        groupByTime = groupByTime,
                        isVideo = tab == ProfileContentTab.Videos,
                    )
                } else {
                    item(key = "profile_wall_empty_${tab.name}") {
                        MediaWallEmptyBlock(
                            tab = tab,
                            wall = wall,
                            wallInitialLoading = false,
                            tabRefreshing = false,
                            onRetry = { onRetryMediaWall(tab) },
                        )
                    }
                }
            } else {
                mediaAlbumGridItems(
                    items = wallItemsSnapshot,
                    horizontalPadding = 12.dp,
                    topOuterCornerRadius = CardDefaults.GroupCornerRadius,
                    topOuterWeight = CardDefaults.GroupWeight,
                    groupByTime = groupByTime,
                    onMonthHeaderClick = { group -> onMonthHeaderClick(tab, group) },
                    onPhotoClick = { pics, idx -> nav.push(Route.Images(pics, idx)) },
                    onVideoClick = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                    onOpenPost = {
                        if (it.id.isNotBlank() || it.mid.isNotBlank()) {
                            nav.push(Route.Detail(it.id, it.mid))
                        }
                    },
                    prepared = preparedMediaWall,
                )
                val wallFooterMode = when {
                    wall.loading -> MediaWallFooterState.Loading
                    wall.error != null -> MediaWallFooterState.ErrorRetry
                    wall.end -> MediaWallFooterState.End
                    else -> MediaWallFooterState.Hidden
                }
                item(key = "profile_footer_${tab.name}") {
                    MediaWallFooter(
                        state = wallFooterMode,
                        loadingText = "正在加载更多…",
                        errorText = "加载失败，轻点重试",
                        endText = "长按任意缩略图可查看原微博",
                        onLoadMore = { onLoadMoreMediaWall(tab) },
                    )
                }
            }
        }
        }
        }
        AnimatedVisibility(
            visible = stickyMonthSection != null,
            enter = fadeIn(tween(150)) + slideInVertically(tween(150)) { -it / 2 },
            exit = fadeOut(tween(120)) + slideOutVertically(tween(120)) { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = topPadding + 6.dp, start = 14.dp, end = 14.dp),
        ) {
            stickyMonthSection?.let { section ->
                MediaStickyMonthPill(
                    group = section.group,
                    count = section.displayCount,
                    onClick = { onMonthHeaderClick(tab, section.group) },
                )
            }
        }
    }
}

@Composable
private fun MediaWallJumpBanner(
    wall: ProfileMediaWallState,
    horizontalPadding: Dp,
    onResetToLatest: () -> Unit,
) {
    CoboFeedCardSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, top = 6.dp, end = horizontalPadding, bottom = 2.dp),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = when {
                    wall.jumping -> "正在定位目标月份…"
                    else -> wall.jumpedHint ?: "已定位到 ${wall.jumpedToLabel}"
                },
                fontSize = 13.sp,
                color = COUITheme.colorScheme.onSurfaceSecondary,
                modifier = Modifier.weight(1f),
            )
            if (wall.jumpedToLabel != null && !wall.jumping) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "回到最新",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = COUITheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onResetToLatest)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun MediaWallEmptyBlock(
    tab: ProfileContentTab,
    wall: ProfileMediaWallState,
    wallInitialLoading: Boolean,
    tabRefreshing: Boolean,
    onRetry: () -> Unit,
) {
    when {
        wall.loading || wallInitialLoading || tabRefreshing -> LoadingState()
        wall.error != null -> ErrorState(wall.error!!, onRetry = onRetry)
        else -> EmptyState(if (tab == ProfileContentTab.Videos) "暂无视频" else "暂无图片")
    }
}

/** C24: 个人主页「微博」页签加载前骨架卡片，贴合真实微博卡片头像、文本与配图结构。 */
@Composable
private fun ProfilePostsSkeletonCard(index: Int) {
    val shimmerProgress = rememberCoboShimmerProgress()
    val shimmerColors = rememberCoboShimmerColors()
    val nameWidth = when (index % 3) {
        0 -> 96.dp
        1 -> 114.dp
        else -> 84.dp
    }
    CoboFeedCardSurface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(38.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
                Spacer(Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier
                            .width(nameWidth)
                            .height(14.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                    Box(
                        Modifier
                            .width(74.dp)
                            .height(10.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth(0.94f)
                        .height(13.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
                Box(
                    Modifier
                        .fillMaxWidth(if (index % 2 == 0) 0.78f else 0.56f)
                        .height(13.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
            }
            if (index % 2 == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(3) {
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .shimmerPlaceholder(RoundedCornerShape(10.dp), shimmerProgress, shimmerColors),
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                repeat(3) {
                    Box(
                        Modifier
                            .width(44.dp)
                            .height(11.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
        }
    }
}

/**
 * 「我」页面的一级功能与设置中心形态：保留顶部个人资料头，下方聚合我的微博、收藏、
 * 赞过/收到的赞、发出/收到的评论、本机记录以及跳转各个设置分组二级页的入口。
 */
@Composable
fun ProfileHubContent(
    nav: NavState,
    guest: Boolean,
    modifier: Modifier = Modifier,
    topInset: Dp = 0.dp,
    extraBottom: Dp = 0.dp,
    listState: LazyListState = rememberLazyListState(),
    state: ProfileTabState = remember { ProfileTabState() },
    onActiveCover: (String?) -> Unit = {},
    onEditProfile: (() -> Unit)? = null,
    carouselActive: Boolean = true,
) {
    BindScrollToTop(listState)
    val scope = rememberCoroutineScope()
    val effectiveCarouselActive = carouselActive && rememberIsTopRoute(nav)
    val pullState = rememberFullPagePullToRefreshState()
    val scheme = COUITheme.colorScheme

    LaunchedEffect(guest, state) {
        if (guest) {
            onActiveCover(null)
            return@LaunchedEffect
        }
        val target = runCatching { App.repo.ownUid() }.getOrNull()
        if (target.isNullOrBlank()) return@LaunchedEffect
        state.resolvedUid = target
        if (state.user == null || state.loadedUid != target) {
            state.user = runCatching { App.repo.profile(target) }.getOrNull()
            if (state.user != null) state.loadedUid = target
        }
        state.fanGroups = runCatching { App.repo.fetchProfileFanGroups(target) }.getOrDefault(emptyList())
    }
    LaunchedEffect(guest, state) {
        if (guest) return@LaunchedEffect
        App.profileUpdatedEvents.collect { updated ->
            val target = state.resolvedUid ?: state.user?.id
            if (target.isNullOrBlank() || updated.id == target) {
                state.user = updated
            }
        }
    }

    val content: @Composable () -> Unit = {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                // 先反向抵消 FullPagePullToRefresh 的下移，再套 overScrollVertical() 的 clipToBounds()，
                // 避免下拉时把封面顶部裁掉只剩固定高度的窄条。
                .let {
                    if (guest) it else it.offset { IntOffset(0, -pullState.dragOffset.roundToInt()) }
                }
                .scrollEndHaptic()
                .overScrollVertical(),
            contentPadding = PaddingValues(
                top = if (guest) topInset + 14.dp else 0.dp,
                bottom = 16.dp + navBottomPadding() + extraBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (guest) {
                item {
                    CoboFeedCardSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Text("纯本地模式", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "未登录账号，可通过底部入口、草稿、收藏与设置分组管理本机内容。",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = scheme.onSurfaceSecondary,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { nav.push(Route.SmsLogin()) },
                            colors = ButtonDefaults.buttonColorsPrimary(),
                            modifier = Modifier.fillMaxWidth().testTag("local_login"),
                        ) {
                            Text("登录微博账号")
                        }
                    }
                }
            } else {
                item {
                    val currentUser = state.user
                    val targetUid = currentUser?.id ?: state.resolvedUid
                    val isSelf = !guest && !targetUid.isNullOrBlank()
                    ProfileHeader(
                        user = currentUser,
                        tag = null,
                        topInset = topInset,
                        pullState = pullState,
                        scrollOffsetPx = {
                            if (listState.firstVisibleItemIndex > 0) Float.MAX_VALUE
                            else listState.firstVisibleItemScrollOffset.toFloat()
                        },
                        editableProfile = isSelf,
                        fanGroups = state.fanGroups,
                        onFanGroupClick = { group ->
                            nav.push(
                                Route.Chat(
                                    name = group.name,
                                    gid = group.id,
                                    memberCount = group.memberCount,
                                    bulletin = group.summary,
                                ),
                            )
                        },
                        onActiveCover = onActiveCover,
                        onCover = { pics, i -> nav.push(Route.Images(pics, i)) },
                        carouselActive = effectiveCarouselActive,
                        onAvatar = { avatarUrl ->
                            nav.push(
                                Route.Images(
                                    pics = listOf(Pic(thumb = avatarUrl, large = avatarUrl)),
                                    index = 0,
                                    editableAvatar = isSelf,
                                ),
                            )
                        },
                        onRename = if (isSelf) {
                            { newName ->
                                runCatching {
                                    App.repo.updateProfileBasic(
                                        screenName = newName,
                                        membership = currentUser?.membership ?: Membership.None,
                                    )
                                }
                            }
                        } else null,
                        onEditProfile = if (isSelf) onEditProfile else null,
                        onStatusesClick = {
                            if (!targetUid.isNullOrBlank()) nav.push(Route.Profile(targetUid))
                        },
                        onRelations = { kind ->
                            if (!targetUid.isNullOrBlank()) nav.push(Route.Relations(targetUid, kind))
                        },
                        followLabel = "",
                        onFollow = null,
                    )
                }

                item {
                    val currentUser = state.user
                    val targetUid = currentUser?.id ?: state.resolvedUid
                    val unread = if (!guest && App.isUnreadReady()) App.unread.state else com.cobo.app.data.UnreadState()
                    val messagesBadge = unread.messagesBadgeTotal.takeIf { it > 0 }?.let { if (it > 99) "99+" else it.toString() }
                    val likesBadge = unread.attitude.takeIf { it > 0 }?.let { if (it > 99) "99+" else it.toString() }
                    val commentsBadge = unread.comment.takeIf { it > 0 }?.let { if (it > 99) "99+" else it.toString() }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        ArrowPreference(
                            title = "我的微博",
                            startAction = { HubRowIcon(MeIcons.Statuses, MeIconTint.Blue) },
                            centerStartAction = true,
                            cardListPosition = CardListPosition.Head,
                            modifier = Modifier.testTag("hub_my_statuses"),
                            onClick = {
                                if (!targetUid.isNullOrBlank()) nav.push(Route.Profile(targetUid))
                            },
                        )
                        ArrowPreference(
                            title = "消息",
                            startAction = { HubRowIcon(MeIcons.Messages, MeIconTint.Green) },
                            centerStartAction = true,
                            cardListPosition = CardListPosition.Middle,
                            statusText = messagesBadge,
                            modifier = Modifier.testTag("hub_messages"),
                            onClick = {
                                val targetTab = if (App.settings.messagesShowNotifications) {
                                    unread.firstUnreadTab() ?: NotificationTab.AtWeibo
                                } else {
                                    NotificationTab.AtWeibo
                                }
                                nav.push(Route.Messages(targetTab))
                            },
                        )
                        ArrowPreference(
                            title = "我的收藏",
                            startAction = { HubRowIcon(MeIcons.Favorites, MeIconTint.Yellow) },
                            centerStartAction = true,
                            cardListPosition = CardListPosition.Middle,
                            modifier = Modifier.testTag("hub_favorites"),
                            onClick = { nav.push(Route.Favorites) },
                        )
                        ArrowPreference(
                            title = "我赞过的",
                            startAction = { HubRowIcon(MeIcons.MyLikes, MeIconTint.Red) },
                            centerStartAction = true,
                            cardListPosition = CardListPosition.Middle,
                            modifier = Modifier.testTag("hub_my_likes"),
                            onClick = { nav.push(Route.MyLikes) },
                        )
                        ArrowPreference(
                            title = "收到的赞",
                            startAction = { HubRowIcon(MeIcons.ReceivedLikes, MeIconTint.Orange) },
                            centerStartAction = true,
                            cardListPosition = CardListPosition.Middle,
                            statusText = likesBadge,
                            modifier = Modifier.testTag("hub_received_likes"),
                            onClick = { nav.push(Route.Notifications(NotificationTab.Like)) },
                        )
                        ArrowPreference(
                            title = "收到的评论",
                            startAction = { HubRowIcon(MeIcons.ReceivedComments, MeIconTint.Green) },
                            centerStartAction = true,
                            cardListPosition = CardListPosition.Middle,
                            statusText = commentsBadge,
                            modifier = Modifier.testTag("hub_received_comments"),
                            onClick = { nav.push(Route.Notifications(NotificationTab.Comment)) },
                        )
                        ArrowPreference(
                            title = "发出的评论",
                            startAction = { HubRowIcon(MeIcons.SentComments, MeIconTint.Blue) },
                            centerStartAction = true,
                            cardListPosition = CardListPosition.Tail,
                            modifier = Modifier.testTag("hub_sent_comments"),
                            onClick = { nav.push(Route.Notifications(NotificationTab.SentComment)) },
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    cornerRadius = CardDefaults.GroupCornerRadius,
                    insideMargin = PaddingValues(0.dp),
                    colors = wallpaperCardColors(),
                    weight = CardDefaults.GroupWeight,
                ) {
                    if (guest) {
                        ArrowPreference(
                            title = "本地收藏",
                            startAction = { HubRowIcon(MeIcons.Favorites, MeIconTint.Yellow) },
                            centerStartAction = true,
                            cardListPosition = CardListPosition.Head,
                            modifier = Modifier.testTag("local_favorites"),
                            onClick = { nav.push(Route.Favorites) },
                        )
                    }
                    ArrowPreference(
                        title = "草稿箱",
                        startAction = { HubRowIcon(MeIcons.Drafts, MeIconTint.Orange) },
                        centerStartAction = true,
                        cardListPosition = if (guest) CardListPosition.Middle else CardListPosition.Head,
                        modifier = Modifier.testTag("hub_drafts"),
                        onClick = { nav.push(Route.Drafts) },
                    )
                    ArrowPreference(
                        title = "浏览历史",
                        startAction = { HubRowIcon(MeIcons.History, MeIconTint.Blue) },
                        centerStartAction = true,
                        cardListPosition = CardListPosition.Middle,
                        modifier = Modifier.testTag("hub_history"),
                        onClick = { nav.push(Route.History) },
                    )
                    val readLaterCount = ReadLater.all().size
                    val readLaterUnread = ReadLater.unreadCount()
                    ArrowPreference(
                        title = "稍后再看",
                        summary = when {
                            readLaterUnread > 0 -> "$readLaterUnread 条未读"
                            readLaterCount > 0 -> "$readLaterCount 条离线快照"
                            else -> null
                        },
                        startAction = { HubRowIcon(MeIcons.ReadLater, MeIconTint.Blue) },
                        centerStartAction = true,
                        cardListPosition = CardListPosition.Middle,
                        modifier = Modifier.testTag("hub_read_later"),
                        onClick = { nav.push(Route.ReadLater) },
                    )
                    ArrowPreference(
                        title = "话题 / 超话",
                        startAction = { HubRowIcon(MeIcons.Topic, MeIconTint.Yellow) },
                        centerStartAction = true,
                        cardListPosition = if (guest) CardListPosition.Tail else CardListPosition.Middle,
                        modifier = Modifier.testTag("hub_topic"),
                        onClick = { nav.push(Route.Topic()) },
                    )
                    if (!guest) {
                        ArrowPreference(
                            title = "附近",
                            startAction = { HubRowIcon(MeIcons.Nearby, MeIconTint.Green) },
                            centerStartAction = true,
                            cardListPosition = CardListPosition.Tail,
                            modifier = Modifier.testTag("hub_nearby"),
                            onClick = { nav.push(Route.Nearby) },
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    cornerRadius = CardDefaults.GroupCornerRadius,
                    insideMargin = PaddingValues(0.dp),
                    colors = wallpaperCardColors(),
                    weight = CardDefaults.GroupWeight,
                ) {
                    val groups = SettingsGroup.entries.filter { it != SettingsGroup.Lab || App.labUnlocked }
                    groups.forEachIndexed { index, group ->
                        val pos = when (index) {
                            0 -> CardListPosition.Head
                            groups.lastIndex -> CardListPosition.Tail
                            else -> CardListPosition.Middle
                        }
                        ArrowPreference(
                            title = group.title,
                            startAction = { HubRowIcon(group.hubIcon(), group.hubTint()) },
                            centerStartAction = true,
                            cardListPosition = pos,
                            modifier = Modifier.testTag("hub_settings_${group.name.lowercase()}"),
                            onClick = { nav.push(Route.SettingsDetail(group)) },
                        )
                    }
                }
            }
        }
    }

    if (guest) {
        Box(modifier) { content() }
    } else {
        CoboFullPagePullToRefresh(
            isRefreshing = state.refreshing,
            onRefresh = {
                scope.launch {
                    state.refreshing = true
                    try {
                        val target = state.resolvedUid ?: runCatching { App.repo.ownUid() }.getOrNull()
                        if (!target.isNullOrBlank()) {
                            state.resolvedUid = target
                            state.user = runCatching { App.repo.profile(target, force = true) }.getOrNull()
                            state.loadedUid = target
                        }
                    } finally {
                        state.refreshing = false
                    }
                }
            },
            modifier = modifier,
            state = pullState,
            contentPadding = PaddingValues(top = topInset),
            colors = fullPagePullToRefreshColors(
                backgroundColor = if (LocalVerticalRailBleedSlot.current != null) Color.Transparent else pageSurfaceColor(),
                textColor = Color.Transparent,
                indicatorColor = Color.Transparent,
            ),
            refreshTexts = FullPageRefreshTexts,
            completeHoldDurationMillis = FullPageRefreshHoldMillis,
        ) {
            content()
        }
    }
}

@Composable
private fun HubRowIcon(imageVector: ImageVector, colorfulTint: MeIconTint) {
    val scheme = COUITheme.colorScheme
    val tint = when (App.settings.meIconStyle) {
        MeIconStyle.Monochrome -> scheme.onBackground
        MeIconStyle.Colorful -> colorfulTint.resolve(isDarkTheme())
        MeIconStyle.Accent -> scheme.primary
    }
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        tint = tint,
    )
}

internal fun SettingsGroup.hubIcon(): ImageVector = when (this) {
    SettingsGroup.Display -> MeIcons.DisplaySettings
    SettingsGroup.Feed -> MeIcons.FeedSettings
    SettingsGroup.Media -> MeIcons.MediaSettings
    SettingsGroup.AccountAndContent -> MeIcons.AccountSettings
    SettingsGroup.Other -> MeIcons.OtherSettings
    SettingsGroup.Lab -> MeIcons.Lab
}

internal fun SettingsGroup.hubTint(): MeIconTint = when (this) {
    SettingsGroup.Display -> MeIconTint.Orange
    SettingsGroup.Feed -> MeIconTint.Green
    SettingsGroup.Media -> MeIconTint.Yellow
    SettingsGroup.AccountAndContent -> MeIconTint.Blue
    SettingsGroup.Other -> MeIconTint.Neutral
    SettingsGroup.Lab -> MeIconTint.Neutral
}

private val ProfileAvatarRing = 74.dp
private val ProfileAvatarOverlap = 34.dp
private val ProfileCoverExtraHeight = 76.dp

/** 封面下沿那道分隔线的粗细。 */
private val CoverDivider = 0.5.dp

/**
 * 关注 / 编辑资料胶囊按钮：直接复用 COUI 的 [Button] 次级胶囊样式（`TYPE_CONTENT_CAPSULE_5`），
 * 深色模式下使用克制的 0.1 边缘高光与 0.01 内阴影，避免手写 `HighlightedIconButtonDefaults.stroke`
 * 在 `materialShadowEdge` 下出现过强白边与光影。
 */
@Composable
internal fun FollowCapsule(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backdrop: Backdrop? = null,
    height: Dp = 36.dp,
    horizontalPadding: Dp = 14.dp,
    scrimAlpha: Float = 0f,
) {
    val scheme = COUITheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val blurEnabled = blurEffectsEnabled()
    val useBackdrop = if (blurEnabled) backdrop else null
    val colors = if (scrimAlpha > 0f) {
        val fill = if (useBackdrop != null) {
            if (isDark) Color(0x8A181A20) else Color(0xCCFFFFFF)
        } else {
            if (isDark) Color(0xB81E2026) else Color(0xDBFFFFFF)
        }
        ButtonDefaults.buttonColors(color = fill)
    } else {
        ButtonDefaults.buttonColors()
    }
    val showPlus = text == "关注" || text == "本地关注"
    val widthAnchor = when (text) {
        "关注", "已关注" -> "已关注"
        "本地关注", "已本地关注" -> "已本地关注"
        else -> null
    }
    val density = LocalDensity.current
    Button(
        onClick = onClick,
        modifier = modifier.height(height),
        enabled = enabled,
        cornerRadius = height / 2,
        minWidth = 0.dp,
        minHeight = height,
        colors = colors,
        insideMargin = PaddingValues(horizontal = horizontalPadding),
        backdrop = useBackdrop,
    ) {
        if (widthAnchor != null) {
            Layout(
                content = {
                    Box(Modifier.layoutId("ref").clearAndSetSemantics {}) {
                        Text(
                            widthAnchor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                    if (showPlus) {
                        Icon(
                            imageVector = COUIIcons.Add,
                            contentDescription = null,
                            modifier = Modifier.layoutId("icon"),
                        )
                    }
                    Box(Modifier.layoutId("label")) {
                        Text(
                            text,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                },
            ) { measurables, _ ->
                val unconstrained = Constraints()
                val refP = measurables.first { it.layoutId == "ref" }.measure(unconstrained)
                val labelP = measurables.first { it.layoutId == "label" }.measure(unconstrained)
                val iconM = measurables.firstOrNull { it.layoutId == "icon" }
                val targetW = refP.width
                val iconP = iconM?.let {
                    val maxIconPx = with(density) { 12.sp.roundToPx() }
                    val minGapPx = with(density) { 1.sp.roundToPx() }
                    val availForIcon = (targetW - labelP.width - minGapPx).coerceAtLeast(0)
                    val iconSizePx = maxIconPx.coerceAtMost(availForIcon).coerceAtLeast(with(density) { 8.sp.roundToPx() })
                    it.measure(Constraints.fixed(iconSizePx, iconSizePx))
                }
                val layoutW = maxOf(targetW, labelP.width + (iconP?.width ?: 0))
                val layoutH = maxOf(refP.height, labelP.height, iconP?.height ?: 0)
                layout(layoutW, layoutH) {
                    if (iconP != null) {
                        val gapPx = ((layoutW - iconP.width - labelP.width).coerceAtLeast(0)).coerceAtMost(with(density) { 2.sp.roundToPx() })
                        val groupW = iconP.width + gapPx + labelP.width
                        val startX = (layoutW - groupW) / 2
                        iconP.placeRelative(startX, (layoutH - iconP.height) / 2)
                        labelP.placeRelative(startX + iconP.width + gapPx, (layoutH - labelP.height) / 2)
                    } else {
                        labelP.placeRelative((layoutW - labelP.width) / 2, (layoutH - labelP.height) / 2)
                    }
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

internal const val ProfileCoverCarouselIntervalMs = 4_500L
internal const val ProfileCoverCarouselAnimMillis = 550

internal fun nextCarouselCoverIndex(current: Int, count: Int): Int {
    if (count <= 1) return 0
    val safeCurrent = current.coerceIn(0, count - 1)
    return (safeCurrent + 1) % count
}

@Composable
private fun ProfileDirectMessageCircleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = null,
    size: Dp = 36.dp,
    scrimAlpha: Float = 0f,
) {
    val isDark = isDarkTheme()
    val blurEnabled = blurEffectsEnabled()
    val useBackdrop = if (blurEnabled) backdrop else null
    val colors = if (scrimAlpha > 0f) {
        val fill = if (useBackdrop != null) {
            if (isDark) Color(0x8A181A20) else Color(0xCCFFFFFF)
        } else {
            if (isDark) Color(0xB81E2026) else Color(0xDBFFFFFF)
        }
        ButtonDefaults.buttonColors(color = fill)
    } else {
        ButtonDefaults.buttonColors()
    }
    val iconSize = if (size <= 32.dp) 17.dp else 18.dp
    Button(
        onClick = onClick,
        modifier = modifier.size(size).testTag("profile_dm"),
        cornerRadius = size / 2,
        minWidth = size,
        minHeight = size,
        colors = colors,
        insideMargin = PaddingValues(0.dp),
        backdrop = useBackdrop,
    ) {
        Icon(
            imageVector = CoboIcons.MessagesOutline,
            contentDescription = "私信",
            modifier = Modifier.size(iconSize),
            tint = LocalContentColor.current,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeader(
    user: User?,
    onFollow: (() -> Unit)?,
    followLabel: String,
    pullState: FullPagePullToRefreshState,
    tag: FollowTag? = null,
    /** 顶栏（含状态栏）的高度：封面顶到屏幕最上沿，多出这一截藏在顶栏玻璃下面。 */
    topInset: Dp = 0.dp,
    extraStretchPx: () -> Float = { 0f },
    scrollOffsetPx: () -> Float = { 0f },
    editableProfile: Boolean = false,
    followBackdrop: Backdrop? = null,
    fanGroups: List<FanGroup> = emptyList(),
    onFanGroupClick: (FanGroup) -> Unit = {},
    onDirectMessage: (() -> Unit)? = null,
    onActiveCover: (String?) -> Unit = {},
    onCover: (List<Pic>, Int) -> Unit = { _, _ -> },
    carouselActive: Boolean = true,
    onAvatar: ((String) -> Unit)? = null,
    onRename: (suspend (String) -> Result<User>)? = null,
    onEditProfile: (() -> Unit)? = null,
    onStatusesClick: (() -> Unit)? = null,
    onRelations: (RelationKind) -> Unit = {},
) {
    val scheme = COUITheme.colorScheme
    val isDark = isDarkTheme()
    val effectiveEditProfile = if (editableProfile && !App.settings.showSelfEditProfileButton) null else onEditProfile
    val headerAction = onFollow ?: effectiveEditProfile
    val headerActionLabel = if (onFollow != null) followLabel else "编辑资料"
    val headerActionTag = if (onFollow != null) "follow_button" else "edit_profile_button"
    val headerDirectMessage = if (onFollow != null && !editableProfile) onDirectMessage else null
    val covers = user?.covers.orEmpty()
    val hasCover = covers.isNotEmpty()
    val onCoverColor = if (hasCover) Color.White else scheme.onSurface
    val pagerState = rememberPagerState { covers.size }
    val coverCarouselEnabled = App.settings.profileCoverCarousel
    LaunchedEffect(covers, pagerState.currentPage) {
        onActiveCover(covers.getOrNull(pagerState.currentPage))
    }
    LaunchedEffect(covers, coverCarouselEnabled, carouselActive, pagerState.settledPage) {
        if (!coverCarouselEnabled || !carouselActive || covers.size <= 1) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(ProfileCoverCarouselIntervalMs)
            if (!pagerState.isScrollInProgress && pullState.dragOffset <= 0f) {
                val nextPage = nextCarouselCoverIndex(pagerState.currentPage, covers.size)
                if (nextPage != pagerState.currentPage) {
                    pagerState.animateScrollToPage(
                        nextPage,
                        animationSpec = tween(durationMillis = ProfileCoverCarouselAnimMillis),
                    )
                }
            }
        }
    }
    // 封面在列表里只露中间一条，真实宽高比要等图片解码完才知道。记下来交给看图页，
    // 点开时才能从这一条长出来，而不是从整张图的居中位置凭空出现。
    val bleedActive = LocalVerticalRailBleedSlot.current != null
    val wallpaperActive = LocalFeedWallpaperActive.current
    val railCameraCenterY = LocalVerticalRailCameraCenterY.current
    val railTopOffset = LocalVerticalRailTopOffset.current
    val duoAlignedCoverHeight: Dp? = if (bleedActive && railCameraCenterY != null && railTopOffset > 0.dp) {
        (railTopOffset - 2.0.dp).coerceAtLeast(topInset + ProfileAvatarOverlap + 16.dp)
    } else {
        null
    }
    val headerStyle = if (editableProfile) {
        App.settings.selfProfileHeaderStyle
    } else {
        App.settings.profileHeaderStyle
    }
    val isCentered = headerStyle == ProfileHeaderStyle.Centered
    val isRightStacked = headerStyle == ProfileHeaderStyle.RightStacked
    val isCoverAction = headerStyle == ProfileHeaderStyle.CoverAction
    val avatarSize = when (headerStyle) {
        ProfileHeaderStyle.RightStacked, ProfileHeaderStyle.CoverAction -> 80.dp
        ProfileHeaderStyle.Centered -> 78.dp
        else -> ProfileAvatarRing
    }
    val avatarOverlap = when (headerStyle) {
        ProfileHeaderStyle.RightStacked -> 0.dp
        ProfileHeaderStyle.CoverAction -> 40.dp
        ProfileHeaderStyle.Centered -> 36.dp
        else -> ProfileAvatarOverlap
    }
    val coverButtonHeight = 32.dp
    val coverButtonBottomPadding = (avatarOverlap - coverButtonHeight).coerceAtLeast(4.dp)
    val coverAspects = remember(covers) { mutableStateMapOf<Int, Float>() }
    val avatarRingColor = if (wallpaperActive) {
        if (isDark) Color(0xFF1C1E24).copy(alpha = 0.88f) else Color.White.copy(alpha = 0.92f)
    } else {
        pageSurfaceColor()
    }
    val coverBackdrop = rememberLayerBackdrop()
    val coverOrigins = LocalImageOrigins.current
    val coverOverlay = LocalCoverTopBarOverlay.current
    SideEffect {
        coverOverlay?.coverUrls = covers.toSet()
        coverOverlay?.actionActive = headerStyle == ProfileHeaderStyle.CoverAction && headerAction != null && hasCover
    }
    val useCoverGlass = headerStyle == ProfileHeaderStyle.CoverAction &&
        headerAction != null &&
        blurEffectsEnabled() &&
        !bleedActive &&
        hasCover
    val coverPlaceholderBrush = if (hasCover || user == null) {
        if (isDark) {
            Brush.linearGradient(listOf(Color(0xFF282A30), Color(0xFF1E2025)))
        } else {
            Brush.linearGradient(listOf(Color(0xFFE9ECF1), Color(0xFFDDE1E8)))
        }
    } else {
        if (isDark) {
            Brush.linearGradient(listOf(Color(0xFF24262C), Color(0xFF1A1C20)))
        } else {
            Brush.linearGradient(listOf(scheme.surfaceContainerHigh, scheme.surfaceContainer))
        }
    }
    val userLoading = user == null
    val headerShimmerProgress = if (userLoading) rememberCoboShimmerProgress() else null
    val headerShimmerColors = if (userLoading) rememberCoboShimmerColors() else null
    val archOverlap = if (bleedActive) 0.dp else ProfileCoverArchRadius
    val density = LocalDensity.current
    val archOverlapPx = with(density) { archOverlap.toPx() }
    val archFlattenDistPx = with(density) { ProfileCoverExtraHeight.toPx().coerceAtLeast(1f) }
    val maxParallaxPx = with(density) { 26.dp.toPx() }
    val coverSquircleEnabled = isSquircleEnabled()
    val archHighlightColor = if (isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.42f)
    }
    Column(Modifier.fillMaxWidth()) {
        // 封面、下方留白底色、跨界头像与右侧统计/操作区放在同一个自定义 Layout 内：
        // - 下拉拉伸封面时头像与右侧块随底边严格同步移动；
        // - 头像上半圆超出封面底边依然完整响应点击；
        // - 右侧双层（V2）比头像下半圆更高时容器自动撑开，不裁切不重叠。
        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                Box(
                    modifier = Modifier
                        .layoutId("cover")
                        .fillMaxWidth(),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .then(
                                if (bleedActive) {
                                    Modifier
                                } else {
                                    Modifier
                                        .graphicsLayer {
                                            compositingStrategy = CompositingStrategy.Offscreen
                                        }
                                        .drawWithContent {
                                            drawContent()
                                            val archPx = archOverlap.toPx()
                                            val archTop = (size.height - archPx).coerceAtLeast(0f)
                                            val archBandH = archPx + 2f
                                            val rDp = resolveProfileCoverArchRadiusDp(
                                                baseRadiusDp = ProfileCoverArchRadius.value,
                                                scrollOffsetPx = scrollOffsetPx(),
                                                flattenDistancePx = archFlattenDistPx,
                                            )
                                            if (rDp > 0.5f) {
                                                val shape = SquircleShape(
                                                    topStart = rDp.dp,
                                                    topEnd = rDp.dp,
                                                    bottomEnd = 0.dp,
                                                    bottomStart = 0.dp,
                                                    squircleEnabled = coverSquircleEnabled,
                                                )
                                                val outline = shape.createOutline(
                                                    size = Size(size.width, archBandH),
                                                    layoutDirection = layoutDirection,
                                                    density = this,
                                                )
                                                translate(top = archTop) {
                                                    drawOutline(
                                                        outline = outline,
                                                        color = Color.Black,
                                                        blendMode = BlendMode.DstOut,
                                                    )
                                                }
                                                val strokeTopEnd = (archTop + rDp.dp.toPx()).coerceAtMost(size.height)
                                                clipRect(
                                                    left = 0f,
                                                    top = (archTop - 1f).coerceAtLeast(0f),
                                                    right = size.width,
                                                    bottom = strokeTopEnd,
                                                ) {
                                                    translate(top = archTop) {
                                                        drawOutline(
                                                            outline = outline,
                                                            color = archHighlightColor,
                                                            style = Stroke(width = 0.75.dp.toPx()),
                                                        )
                                                    }
                                                }
                                            } else {
                                                translate(top = archTop) {
                                                    drawRect(
                                                        color = Color.Black,
                                                        size = Size(size.width, archBandH),
                                                        blendMode = BlendMode.DstOut,
                                                    )
                                                }
                                            }
                                        }
                                },
                            ),
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .layerBackdropIf(useCoverGlass, coverBackdrop)
                                .then(if (bleedActive) Modifier else Modifier.background(coverPlaceholderBrush)),
                        ) {
                            if (userLoading && !bleedActive && headerShimmerProgress != null && headerShimmerColors != null) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .graphicsLayer { alpha = 0.45f }
                                        .shimmerPlaceholder(RectangleShape, headerShimmerProgress, headerShimmerColors),
                                )
                            }
                            if (hasCover) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .clipToBounds()
                                        .graphicsLayer {
                                            if (!bleedActive) {
                                                val c = scrollOffsetPx().coerceAtLeast(0f)
                                                translationY = (c * 0.25f).coerceAtMost(maxParallaxPx)
                                            }
                                        },
                                ) {
                                    HorizontalPager(
                                        state = pagerState,
                                        modifier = Modifier.fillMaxSize().testTag("profile_cover"),
                                        userScrollEnabled = covers.size > 1,
                                    ) { page ->
                                        if (bleedActive) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .imageOrigin(
                                                        covers[page],
                                                        0.dp,
                                                        aspect = coverAspects[page],
                                                        model = covers[page],
                                                        topBarOverlay = coverOverlay,
                                                    )
                                                    .clickable {
                                                        coverOverlay?.requestCapture()
                                                        onCover(covers.map { Pic(thumb = it, large = it) }, page)
                                                    },
                                            )
                                        } else {
                                            var coverLoaded by remember(covers[page]) { mutableStateOf(false) }
                                            val coverAlpha by animateFloatAsState(
                                                targetValue = if (coverLoaded) 1f else 0f,
                                                animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                                                label = "profileCoverFade",
                                            )
                                            AsyncImage(
                                                model = covers[page],
                                                contentDescription = "封面",
                                                contentScale = ContentScale.Crop,
                                                onSuccess = { state ->
                                                    coverLoaded = true
                                                    coverOrigins.putCacheKey(covers[page], state.result.memoryCacheKey)
                                                    val size = state.painter.intrinsicSize
                                                    if (size.width > 0f && size.height > 0f) {
                                                        coverAspects[page] = size.width / size.height
                                                    }
                                                },
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .graphicsLayer { alpha = coverAlpha }
                                                    .imageOrigin(
                                                        covers[page],
                                                        0.dp,
                                                        aspect = coverAspects[page],
                                                        model = covers[page],
                                                        topBarOverlay = coverOverlay,
                                                    )
                                                    .pointerInput(covers, page, archOverlapPx) {
                                                        detectTapGestures { offset ->
                                                            if (offset.y <= size.height - archOverlapPx) {
                                                                coverOverlay?.requestCapture()
                                                                onCover(covers.map { Pic(thumb = it, large = it) }, page)
                                                            }
                                                        }
                                                    },
                                            )
                                        }
                                    }
                                }
                                if (!bleedActive) {
                                    // 上滑折叠时轻度压暗封面，增强顶栏过渡层次感。
                                    Box(
                                        Modifier
                                            .fillMaxSize()
                                            .drawBehind {
                                                val p = (scrollOffsetPx() / archFlattenDistPx).coerceIn(0f, 1f)
                                                if (p > 0.01f) {
                                                    drawRect(Color.Black.copy(alpha = 0.16f * p))
                                                }
                                            },
                                    )
                                    // 顶部轻暗渐变保证状态栏与顶栏标题在浅色封面上清晰。
                                    Box(
                                        Modifier
                                            .align(Alignment.TopCenter)
                                            .fillMaxWidth()
                                            .height(topInset + 32.dp)
                                            .background(
                                                Brush.verticalGradient(
                                                    0f to Color.Black.copy(alpha = 0.50f),
                                                    0.55f to Color.Black.copy(alpha = 0.24f),
                                                    1f to Color.Transparent,
                                                ),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                    if (hasCover && covers.size > 1) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp + archOverlap),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            repeat(covers.size) { i ->
                                Box(
                                    Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Color.White.copy(
                                                alpha = if (i == pagerState.currentPage) 0.95f else 0.45f
                                            )
                                        )
                                )
                            }
                        }
                    }
                    if (headerStyle == ProfileHeaderStyle.CoverAction && headerAction != null && !userLoading) {
                        val coverActionBackdrop = if (useCoverGlass) coverBackdrop else null
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 14.dp, bottom = coverButtonBottomPadding + archOverlap)
                                .then(
                                    if (coverOverlay != null && hasCover) {
                                        Modifier.recordCoverOverlayPart(
                                            part = coverOverlay.action,
                                            overlay = coverOverlay,
                                            active = {
                                                val viewing = coverOrigins.viewing
                                                viewing != null && viewing in coverOverlay.coverUrls
                                            },
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (headerDirectMessage != null) {
                                ProfileDirectMessageCircleButton(
                                    onClick = headerDirectMessage,
                                    backdrop = coverActionBackdrop,
                                    size = coverButtonHeight,
                                    scrimAlpha = 0.24f,
                                )
                            }
                            FollowCapsule(
                                text = headerActionLabel,
                                onClick = headerAction,
                                backdrop = coverActionBackdrop,
                                height = coverButtonHeight,
                                horizontalPadding = 13.dp,
                                scrimAlpha = 0.24f,
                                modifier = Modifier.testTag(headerActionTag),
                            )
                        }
                    }
                    val hint = when (pullState.refreshState) {
                        FullPageRefreshState.Pulling -> FullPageRefreshTexts.pulling
                        FullPageRefreshState.ThresholdReached -> FullPageRefreshTexts.thresholdReached
                        FullPageRefreshState.Refreshing -> FullPageRefreshTexts.refreshing
                        FullPageRefreshState.RefreshComplete -> FullPageRefreshTexts.complete
                        else -> ""
                    }
                    if (hint.isNotEmpty()) {
                        Text(
                            hint,
                            fontSize = 12.sp,
                            color = onCoverColor.copy(alpha = 0.85f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = topInset + 10.dp)
                                .graphicsLayer { alpha = pullState.pullProgress },
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .layoutId("below_bg")
                        .background(if (bleedActive) pageSurfaceColor() else Color.Transparent),
                )
                Box(
                    modifier = Modifier
                        .layoutId("avatar")
                        .size(avatarSize)
                        .then(
                            if (coverOverlay != null && hasCover) {
                                Modifier.recordCoverOverlayPart(
                                    part = coverOverlay.avatar,
                                    overlay = coverOverlay,
                                    active = {
                                        val viewing = coverOrigins.viewing
                                        viewing != null && viewing in coverOverlay.coverUrls
                                    },
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    val avatarUrl = user?.avatar.orEmpty()
                    val canOpenAvatar = avatarUrl.isNotBlank() && onAvatar != null
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(avatarRingColor)
                            .padding(3.5.dp)
                            .then(
                                if (canOpenAvatar) {
                                    Modifier
                                        .imageOrigin(avatarUrl, avatarSize / 2 - 3.dp, aspect = 1f, model = avatarUrl)
                                        .clickable(role = Role.Image) { onAvatar.invoke(avatarUrl) }
                                        .testTag("profile_avatar")
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        if (userLoading && headerShimmerProgress != null && headerShimmerColors != null) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .shimmerPlaceholder(CircleShape, headerShimmerProgress, headerShimmerColors),
                            )
                        } else {
                            Avatar(user?.avatar, avatarSize - 7.dp)
                        }
                    }
                    if (user != null) {
                        VerifiedBadge(
                            kind = user.verifiedKind,
                            size = 22.dp,
                            ringColor = avatarRingColor,
                            modifier = Modifier.align(Alignment.BottomEnd),
                        )
                    }
                }
                if (!isCentered) {
                    Box(
                        modifier = Modifier.layoutId("right"),
                    ) {
                        when (headerStyle) {
                            ProfileHeaderStyle.RightSingleRow -> {
                                RightSingleRowStatsAndAction(
                                    statuses = user?.statuses ?: 0,
                                    friends = user?.friends ?: 0,
                                    followers = user?.followers ?: 0,
                                    headerAction = headerAction,
                                    headerActionLabel = headerActionLabel,
                                    headerActionTag = headerActionTag,
                                    followBackdrop = followBackdrop,
                                    onStatusesClick = onStatusesClick,
                                    onRelations = onRelations,
                                    loading = userLoading,
                                    shimmerProgress = headerShimmerProgress,
                                    shimmerColors = headerShimmerColors,
                                )
                            }
                            ProfileHeaderStyle.RightStacked -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = avatarSize),
                                    verticalArrangement = if (headerAction != null) {
                                        StackedSpreadArrangement
                                    } else {
                                        Arrangement.Center
                                    },
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Stat("微博", user?.statuses ?: 0, stacked = true, centered = true, loading = userLoading, shimmerProgress = headerShimmerProgress, shimmerColors = headerShimmerColors, testTag = "profile_statuses", onClick = onStatusesClick)
                                        Stat("关注", user?.friends ?: 0, stacked = true, centered = true, loading = userLoading, shimmerProgress = headerShimmerProgress, shimmerColors = headerShimmerColors, testTag = "profile_following") {
                                            onRelations(RelationKind.Following)
                                        }
                                        Stat("粉丝", user?.followers ?: 0, stacked = true, centered = true, loading = userLoading, shimmerProgress = headerShimmerProgress, shimmerColors = headerShimmerColors, testTag = "profile_followers") {
                                            onRelations(RelationKind.Followers)
                                        }
                                    }
                                    if (headerAction != null) {
                                        if (userLoading && headerShimmerProgress != null && headerShimmerColors != null) {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(36.dp)
                                                    .shimmerPlaceholder(CircleShape, headerShimmerProgress, headerShimmerColors),
                                            )
                                        } else {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                FollowCapsule(
                                                    text = headerActionLabel,
                                                    onClick = headerAction,
                                                    backdrop = followBackdrop,
                                                    height = 36.dp,
                                                    horizontalPadding = 12.dp,
                                                    modifier = Modifier.weight(1f).testTag(headerActionTag),
                                                )
                                                if (headerDirectMessage != null) {
                                                    ProfileDirectMessageCircleButton(
                                                        onClick = headerDirectMessage,
                                                        backdrop = followBackdrop,
                                                        size = 36.dp,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            ProfileHeaderStyle.CoverAction -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Stat("微博", user?.statuses ?: 0, stacked = true, centered = true, loading = userLoading, shimmerProgress = headerShimmerProgress, shimmerColors = headerShimmerColors, testTag = "profile_statuses", onClick = onStatusesClick)
                                    Stat("关注", user?.friends ?: 0, stacked = true, centered = true, loading = userLoading, shimmerProgress = headerShimmerProgress, shimmerColors = headerShimmerColors, testTag = "profile_following") {
                                        onRelations(RelationKind.Following)
                                    }
                                    Stat("粉丝", user?.followers ?: 0, stacked = true, centered = true, loading = userLoading, shimmerProgress = headerShimmerProgress, shimmerColors = headerShimmerColors, testTag = "profile_followers") {
                                        onRelations(RelationKind.Followers)
                                    }
                                }
                            }
                            ProfileHeaderStyle.Centered -> Unit
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val maxW = constraints.maxWidth
            val baseH = duoAlignedCoverHeight ?: (topInset + ProfileCoverExtraHeight)
            val coverH = (baseH.roundToPx() + (pullState.dragOffset + extraStretchPx()).roundToInt())
                .coerceAtLeast(avatarOverlap.roundToPx())
            val archExtraPx = if (bleedActive) 0 else archOverlap.roundToPx()
            val coverP = measurables.first { it.layoutId == "cover" }
                .measure(Constraints.fixed(maxW, coverH + archExtraPx))
            val avatarSizePx = avatarSize.roundToPx()
            val avatarOverlapPx = avatarOverlap.roundToPx()
            val avatarP = measurables.first { it.layoutId == "avatar" }
                .measure(Constraints.fixed(avatarSizePx, avatarSizePx))
            val avatarBelowPx = (avatarSizePx - avatarOverlapPx).coerceAtLeast(0)
            val sidePadPx = 16.dp.roundToPx()
            val gapPx = 12.dp.roundToPx()
            val rightTopPadPx = if (isRightStacked) 8.dp.roundToPx() else if (isCoverAction) 0.dp.roundToPx() else 8.dp.roundToPx()
            val rightBottomPadPx = if (isRightStacked) 4.dp.roundToPx() else if (isCoverAction) 0.dp.roundToPx() else 2.dp.roundToPx()
            val rightMeasurable = measurables.firstOrNull { it.layoutId == "right" }
            val rightP = rightMeasurable?.measure(
                Constraints(
                    minWidth = 0,
                    maxWidth = (maxW - sidePadPx * 2 - avatarSizePx - gapPx).coerceAtLeast(0),
                    minHeight = 0,
                    maxHeight = Constraints.Infinity,
                ),
            )
            val belowH = when {
                rightP == null -> avatarBelowPx
                isRightStacked -> rightTopPadPx + maxOf(avatarSizePx, rightP.height) + rightBottomPadPx
                else -> maxOf(avatarBelowPx, rightP.height + rightTopPadPx + rightBottomPadPx)
            }
            val belowBgP = measurables.first { it.layoutId == "below_bg" }
                .measure(Constraints.fixed(maxW, belowH))
            val totalH = coverH + belowH
            layout(maxW, totalH) {
                coverP.placeRelative(0, 0)
                belowBgP.placeRelative(0, coverH)
                val avatarX = if (isCentered) (maxW - avatarSizePx) / 2 else sidePadPx
                val avatarY = if (isRightStacked) {
                    coverH + rightTopPadPx + ((belowH - rightTopPadPx - rightBottomPadPx - avatarSizePx).coerceAtLeast(0) / 2)
                } else {
                    coverH - avatarOverlapPx
                }
                avatarP.placeRelative(avatarX, avatarY)
                if (rightP != null) {
                    val rightX = sidePadPx + avatarSizePx + gapPx
                    val availH = belowH - rightTopPadPx - rightBottomPadPx
                    val rightY = when {
                        isRightStacked -> coverH + rightTopPadPx + ((availH - rightP.height).coerceAtLeast(0) / 2)
                        isCoverAction -> coverH + ((belowH - rightP.height).coerceAtLeast(0) / 2)
                        else -> coverH + ((belowH - rightP.height).coerceAtLeast(0) / 2)
                    }
                    rightP.placeRelative(rightX, rightY)
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (bleedActive) pageSurfaceColor() else Color.Transparent)
                .padding(horizontal = 18.dp),
            horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start,
        ) {
            Spacer(Modifier.height(10.dp))
            val renameScope = rememberCoroutineScope()
            val keyboardController = LocalSoftwareKeyboardController.current
            var editingName by remember(user?.id) { mutableStateOf(false) }
            var originalName by remember(user?.id) { mutableStateOf("") }
            var nameDraft by remember(user?.id) { mutableStateOf(TextFieldValue("")) }
            var savingName by remember(user?.id) { mutableStateOf(false) }
            var pendingRenameConfirm by remember(user?.id) { mutableStateOf<String?>(null) }
            val nameFocus = remember { FocusRequester() }
            val editProgress by animateFloatAsState(
                targetValue = if (editingName) 1f else 0f,
                animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                label = "profileNameEdit",
            )
            val nameFontSize = (21f - 1.5f * editProgress).sp
            LaunchedEffect(editingName) {
                if (editingName) {
                    nameFocus.requestFocus()
                    runCatching { App.repo.syncServerRenameHint() }
                }
            }
            PlatformBackHandler(enabled = editingName && !savingName) {
                nameDraft = TextFieldValue(originalName, TextRange(originalName.length))
                editingName = false
            }
            fun commitRename() {
                val trimmed = nameDraft.text.trim()
                if (trimmed.isEmpty()) {
                    App.toast("昵称不能为空")
                    return
                }
                if (trimmed == originalName) {
                    editingName = false
                    return
                }
                if (onRename == null || savingName) return
                keyboardController?.hide()
                pendingRenameConfirm = trimmed
            }
            pendingRenameConfirm?.let { targetName ->
                ConfirmDialog(
                    title = "确认修改昵称",
                    message = "确定将微博昵称修改为「$targetName」吗？",
                    confirmText = "确认修改",
                    onDismiss = { pendingRenameConfirm = null },
                    onConfirm = {
                        pendingRenameConfirm = null
                        val handler = onRename ?: return@ConfirmDialog
                        if (savingName) return@ConfirmDialog
                        savingName = true
                        renameScope.launch {
                            handler(targetName)
                                .onSuccess {
                                    editingName = false
                                    App.toast("昵称已更新")
                                }
                                .onFailure {
                                    App.toast(it.message ?: "修改昵称失败")
                                }
                            savingName = false
                        }
                    },
                )
            }
            val membership = user?.membership ?: Membership.None
            val canInlineRename = editableProfile && user != null && onRename != null
            val activeRemark = if (!editableProfile) UserRemarks[user?.id] else null
            val shownProfileName = activeRemark ?: user?.name ?: "加载中…"
            if (editingName || editProgress > 0.01f) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            if (editProgress > 0.01f) {
                                val stroke = 1.5.dp.toPx()
                                drawLine(
                                    color = scheme.primary.copy(alpha = 0.85f * editProgress),
                                    start = Offset(0f, size.height),
                                    end = Offset(size.width * editProgress, size.height),
                                    strokeWidth = stroke,
                                )
                            }
                        }
                        .padding(bottom = (3f * editProgress).dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (editingName) {
                        BasicTextField(
                            value = nameDraft,
                            onValueChange = { next ->
                                val clean = next.text.replace("\n", "").take(30)
                                nameDraft = if (clean == next.text) next else next.copy(text = clean)
                            },
                            singleLine = true,
                            enabled = !savingName,
                            textStyle = TextStyle(
                                color = scheme.onSurface,
                                fontSize = nameFontSize,
                                fontWeight = FontWeight.Bold,
                            ),
                            cursorBrush = SolidColor(scheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commitRename() }),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(nameFocus)
                                .testTag("profile_my_id_input"),
                        )
                    } else {
                        Text(
                            text = nameDraft.text,
                            color = scheme.onSurface,
                            fontSize = nameFontSize,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    AnimatedVisibility(
                        visible = editingName,
                        enter = fadeIn(tween(220)) +
                            scaleIn(
                                initialScale = 0.72f,
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                            ) +
                            expandHorizontally(
                                expandFrom = Alignment.End,
                                animationSpec = tween(220, easing = FastOutSlowInEasing),
                            ),
                        exit = fadeOut(tween(180)) +
                            scaleOut(
                                targetScale = 0.72f,
                                animationSpec = tween(180, easing = FastOutSlowInEasing),
                            ) +
                            shrinkHorizontally(
                                shrinkTowards = Alignment.End,
                                animationSpec = tween(180, easing = FastOutSlowInEasing),
                            ),
                    ) {
                        val trimmedDraft = nameDraft.text.trim()
                        val canSave = !savingName && trimmedDraft.isNotEmpty() && trimmedDraft != originalName
                        val saveAlpha by animateFloatAsState(
                            targetValue = if (canSave) 0.95f else 0.35f,
                            animationSpec = tween(durationMillis = 160),
                            label = "profileNameSaveAlpha",
                        )
                        Row(
                            modifier = Modifier.padding(start = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = !savingName, role = Role.Button) {
                                        nameDraft = TextFieldValue(originalName, TextRange(originalName.length))
                                        editingName = false
                                    }
                                    .testTag("profile_name_restore"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = COUIIcons.Undo,
                                    contentDescription = "撤回",
                                    modifier = Modifier.size(16.dp),
                                    tint = scheme.onSurface.copy(alpha = 0.85f),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = canSave, role = Role.Button) {
                                        commitRename()
                                    }
                                    .testTag("profile_name_save"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = COUIIcons.Ok,
                                    contentDescription = if (savingName) "保存中" else "保存",
                                    modifier = Modifier.size(16.dp),
                                    tint = scheme.primary.copy(alpha = saveAlpha),
                                )
                            }
                        }
                    }
                }
            } else if (userLoading && headerShimmerProgress != null && headerShimmerColors != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        Modifier
                            .width(148.dp)
                            .height(22.dp)
                            .shimmerPlaceholder(CircleShape, headerShimmerProgress, headerShimmerColors),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.72f)
                            .height(13.dp)
                            .shimmerPlaceholder(CircleShape, headerShimmerProgress, headerShimmerColors),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.46f)
                            .height(13.dp)
                            .shimmerPlaceholder(CircleShape, headerShimmerProgress, headerShimmerColors),
                    )
                }
            } else {
                val gender = if (App.settings.showGenderBadge) {
                    user?.gender.orEmpty().takeIf { it == "m" || it == "f" }
                } else {
                    null
                }
                val nameAnnotated = remember(shownProfileName, gender) {
                    buildAnnotatedString {
                        append(shownProfileName)
                        if (gender != null) {
                            appendInlineContent("profile_gender", if (gender == "m") "男" else "女")
                        }
                    }
                }
                val nameInlineContent = remember(gender) {
                    if (gender == null) {
                        emptyMap()
                    } else {
                        mapOf(
                            "profile_gender" to InlineTextContent(
                                Placeholder(
                                    width = 20.sp,
                                    height = 15.sp,
                                    placeholderVerticalAlign = PlaceholderVerticalAlign.TextCenter,
                                ),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(start = 5.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    GenderBadge(gender = gender, size = 15.dp)
                                }
                            },
                        )
                    }
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(
                        6.dp,
                        if (isCentered) Alignment.CenterHorizontally else Alignment.Start,
                    ),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = nameAnnotated,
                        inlineContent = nameInlineContent,
                        color = scheme.onSurface,
                        fontSize = 21.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (canInlineRename) {
                            Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    val current = user.name
                                    originalName = current
                                    nameDraft = TextFieldValue(current, TextRange(current.length))
                                    editingName = true
                                }
                                .testTag("profile_my_id")
                        } else {
                            Modifier
                        },
                    )
                    if (membership != Membership.None) {
                        MemberBadge(membership, rank = user?.mbrank ?: 0, height = 18.dp)
                    }
                    if (tag != null) {
                        FollowTagBadge(tag, height = 18.dp)
                    }
                }
            }
            AnimatedVisibility(
                visible = editingName,
                enter = fadeIn(tween(200)) + expandVertically(animationSpec = tween(200)),
                exit = fadeOut(tween(150)) + shrinkVertically(animationSpec = tween(150)),
            ) {
                val renameVersion = App.profileRenameVersion
                val renameUid = user?.id.orEmpty().ifBlank { runCatching { App.repo.session?.uid.orEmpty() }.getOrDefault("") }
                val renameRecord = remember(renameUid, renameVersion) {
                    runCatching { App.store.profileRenameRecord(renameUid) }.getOrDefault(ProfileRenameRecord())
                }
                val renameStatus = remember(renameRecord, membership) {
                    computeProfileRenameStatus(renameRecord, membership)
                }
                Text(
                    text = renameStatus.summary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = if (renameStatus.limited) scheme.error else scheme.onSurfaceSecondary,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .testTag("profile_name_hint"),
                )
            }
            val headerRemark = if (!editableProfile) UserRemarks[user?.id] else null
            if (headerRemark != null && user != null && headerRemark != user.name && user.name.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "原昵称：${user.name}",
                    fontSize = 12.sp,
                    color = scheme.onSurfaceSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (user?.verified == true) {
                Spacer(Modifier.height(6.dp))
                ProfileVerificationRow(
                    kind = user.verifiedKind,
                    reason = user.verifiedReason,
                    centered = isCentered,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (!user?.description.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                FoldableIntroText(
                    text = user.description,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = scheme.onSurfaceSecondary,
                    textAlign = if (isCentered) TextAlign.Center else TextAlign.Unspecified,
                    modifier = if (isCentered) Modifier.fillMaxWidth() else Modifier,
                )
            }
            if (fanGroups.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                ProfileFanGroupsRow(
                    groups = fanGroups,
                    backdrop = followBackdrop,
                    centered = isCentered,
                    onGroupClick = onFanGroupClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (isCentered) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Stat("微博", user?.statuses ?: 0, stacked = true, centered = true, loading = userLoading, shimmerProgress = headerShimmerProgress, shimmerColors = headerShimmerColors, testTag = "profile_statuses", onClick = onStatusesClick)
                    Stat("关注", user?.friends ?: 0, stacked = true, centered = true, loading = userLoading, shimmerProgress = headerShimmerProgress, shimmerColors = headerShimmerColors, testTag = "profile_following") {
                        onRelations(RelationKind.Following)
                    }
                    Stat("粉丝", user?.followers ?: 0, stacked = true, centered = true, loading = userLoading, shimmerProgress = headerShimmerProgress, shimmerColors = headerShimmerColors, testTag = "profile_followers") {
                        onRelations(RelationKind.Followers)
                    }
                }
                if (headerAction != null) {
                    Spacer(Modifier.height(10.dp))
                    if (userLoading && headerShimmerProgress != null && headerShimmerColors != null) {
                        Box(
                            Modifier
                                .width(116.dp)
                                .height(36.dp)
                                .shimmerPlaceholder(CircleShape, headerShimmerProgress, headerShimmerColors),
                        )
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FollowCapsule(
                                text = headerActionLabel,
                                onClick = headerAction,
                                backdrop = followBackdrop,
                                horizontalPadding = 28.dp,
                                modifier = Modifier.testTag(headerActionTag),
                            )
                            if (headerDirectMessage != null) {
                                ProfileDirectMessageCircleButton(
                                    onClick = headerDirectMessage,
                                    backdrop = followBackdrop,
                                    size = 36.dp,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun ProfileFanGroupsRow(
    groups: List<FanGroup>,
    backdrop: Backdrop?,
    onGroupClick: (FanGroup) -> Unit,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
) {
    val scheme = COUITheme.colorScheme
    val isDark = isDarkTheme()
    val blurEnabled = blurEffectsEnabled()
    val density = LocalDensity.current
    val squircleEnabled = isSquircleEnabled()
    val chipShape = remember(squircleEnabled) { CapsuleOutlineShape(squircleEnabled = squircleEnabled) }
    val blurRadius = remember(density) { with(density) { (18f / 0.45f).toDp().value } }
    Row(
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .testTag("profile_fan_groups"),
        horizontalArrangement = Arrangement.spacedBy(8.dp, if (centered) Alignment.CenterHorizontally else Alignment.Start),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        groups.forEach { group ->
            val isTrueLove = group.isTrueLoveGroup
            val accentBg = if (isTrueLove) {
                if (isDark) Color(0x38FB923C) else Color(0x1FEA580C)
            } else {
                if (isDark) Color(0x1FFFFFFF) else Color(0x14000000)
            }
            val accentFg = if (isTrueLove) {
                if (isDark) Color(0xFFFDBA74) else Color(0xFFC2410C)
            } else {
                scheme.onSurface
            }
            val glassMod = if (backdrop != null && blurEnabled && !isTrueLove) {
                Modifier.couiGlassSurface(
                    backdrop = backdrop,
                    shape = chipShape,
                    containerColor = Color.Transparent,
                    fallback = Modifier.background(accentBg),
                    blurRadius = blurRadius,
                    blendColors = TabRowDefaults.segmentBlurColors(isDark),
                )
            } else {
                Modifier.background(accentBg)
            }
            Row(
                modifier = Modifier
                    .height(28.dp)
                    .clip(chipShape)
                    .then(glassMod)
                    .clickable(role = Role.Button) { onGroupClick(group) }
                    .padding(horizontal = 10.dp)
                    .testTag("profile_fan_group_chip_${group.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = if (isTrueLove) COUIIcons.Solid.HeartFill else COUIIcons.Community,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = accentFg,
                )
                Text(
                    text = group.name,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = accentFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val suffix = when {
                    group.joined -> "已加入"
                    group.memberCount > 0 -> fmtCount(group.memberCount)
                    else -> ""
                }
                if (suffix.isNotEmpty()) {
                    Text(
                        text = suffix,
                        fontSize = 10.5.sp,
                        color = accentFg.copy(alpha = 0.72f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
internal fun FanGroupJoinDialog(
    group: FanGroup,
    onDismiss: () -> Unit,
    onJoined: (FanGroup) -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val scope = rememberCoroutineScope()
    var detail by remember(group.id) { mutableStateOf(group) }
    var loadingInfo by remember(group.id) { mutableStateOf(true) }
    var infoLoadFailed by remember(group.id) { mutableStateOf(false) }
    var joining by remember(group.id) { mutableStateOf(false) }
    var errorText by remember(group.id) { mutableStateOf<String?>(null) }
    var applyMsg by remember(group.id) { mutableStateOf("") }

    var show by remember(group.id) { mutableStateOf(false) }
    var settled by remember(group.id) { mutableStateOf(false) }
    var pendingJoined by remember(group.id) { mutableStateOf<FanGroup?>(null) }
    LaunchedEffect(group.id) { show = true }

    LaunchedEffect(group.id) {
        loadingInfo = true
        infoLoadFailed = false
        val fetched = runCatching { App.repo.fetchFanGroupInfo(group.id) }.getOrNull()
        val isMemberFallback = if (fetched == null || !fetched.joined) {
            runCatching { App.repo.checkGroupMembership(listOf(group.id))[group.id] }.getOrNull() == true
        } else {
            true
        }
        if (fetched != null) {
            detail = fetched.copy(
                name = fetched.name.ifBlank { group.name },
                avatar = fetched.avatar.ifBlank { group.avatar },
                summary = fetched.summary.ifBlank { group.summary },
                joined = fetched.joined || isMemberFallback,
            )
            if (detail.joined) {
                pendingJoined = detail
                show = false
                return@LaunchedEffect
            }
        } else if (isMemberFallback) {
            detail = detail.copy(joined = true)
            pendingJoined = detail
            show = false
            return@LaunchedEffect
        } else {
            infoLoadFailed = true
        }
        loadingInfo = false
    }

    val confirmLabel = when {
        joining -> "处理中…"
        detail.joined -> "进入群聊"
        detail.needsApproval -> "提交申请"
        infoLoadFailed -> "申请加入"
        else -> "加入群聊"
    }

    val textMargin = DialogDefaults.insideMargin.width
    OverlayDialog(
        show = show,
        title = detail.name.ifBlank { "微博群聊" },
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { if (!joining) show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                val joined = pendingJoined
                if (joined != null) onJoined(joined) else onDismiss()
            }
        },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = textMargin),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Avatar(detail.avatar, 44.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val countText = when {
                            detail.memberCount > 0 && detail.maxMember > 0 -> "${detail.memberCount} / ${detail.maxMember} 人"
                            detail.memberCount > 0 -> "${detail.memberCount} 人"
                            loadingInfo -> "正在加载群信息…"
                            else -> "微博粉丝群"
                        }
                        Text(countText, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = scheme.onSurface)
                        val modeHint = when {
                            detail.validateType == 4 -> "该群为专属/V+ 群聊，可能需要对应资格"
                            detail.isFull -> "群人数已满，可能无法加入"
                            detail.needsApproval -> "需群主/管理员审核通过后入群"
                            infoLoadFailed -> "暂未获取到入群校验方式，可直接填写备注后提交申请"
                            else -> "可先填写备注后加入（免审群将直接进群，需审群将提交申请）"
                        }
                        Text(modeHint, fontSize = 12.sp, color = scheme.onSurfaceSecondary)
                    }
                }
                if (detail.summary.isNotBlank()) {
                    Text(
                        text = detail.summary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = scheme.onSurfaceSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (detail.validateQuestion.isNotBlank()) {
                    Text(
                        text = "验证问题：${detail.validateQuestion}",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                    )
                }
                if (!detail.joined) {
                    TextField(
                        value = applyMsg,
                        onValueChange = { applyMsg = it },
                        label = if (detail.needsApproval) "入群申请说明（审核时可见）" else "入群申请备注（可选）",
                        backgroundMode = TextFieldMode.Line,
                        singleLine = true,
                        showClearButton = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = scheme.error,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            DialogButtonBar(
                positive = DialogButtonBarAction(
                    text = confirmLabel,
                    enabled = !joining,
                    onClick = {
                        if (detail.joined) {
                            pendingJoined = detail
                            show = false
                            return@DialogButtonBarAction
                        }
                        if (joining) return@DialogButtonBarAction
                        joining = true
                        errorText = null
                        scope.launch {
                            runCatching {
                                App.repo.joinFanGroup(
                                    gid = detail.id,
                                    message = applyMsg,
                                    autoFollow = true,
                                    needsApply = detail.needsApproval,
                                )
                            }.onSuccess { outcome ->
                                when (outcome) {
                                    is JoinGroupOutcome.Joined -> {
                                        App.toast("已加入群聊")
                                        pendingJoined = detail.copy(joined = true)
                                        show = false
                                    }
                                    is JoinGroupOutcome.Applied -> {
                                        App.toast(outcome.message)
                                        show = false
                                    }
                                }
                            }.onFailure { err ->
                                errorText = err.message ?: "加入群聊失败"
                                App.toast(errorText ?: "加入群聊失败")
                            }
                            joining = false
                        }
                    },
                ),
                negative = DialogButtonBarAction(
                    text = "取消",
                    enabled = !joining,
                    onClick = { show = false },
                ),
            )
        }
    }
}

@Composable
private fun ProfileVerificationRow(
    kind: VerifiedKind,
    reason: String,
    modifier: Modifier = Modifier,
    centered: Boolean = false,
) {
    val scheme = COUITheme.colorScheme
    val displayReason = remember(reason) { reason.trim().ifBlank { "已认证" } }
    var widthPx by remember { mutableIntStateOf(0) }
    var expanded by remember(displayReason) { mutableStateOf(false) }
    var collapsedOverflow by remember(displayReason, widthPx) { mutableStateOf(false) }
    val canToggle = expanded || collapsedOverflow
    val textColor = scheme.onSurface.copy(alpha = 0.86f)
    Row(
        modifier = modifier
            .onSizeChanged { widthPx = it.width }
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (canToggle) {
                    Modifier.clickable(role = Role.Button) { expanded = !expanded }
                } else {
                    Modifier
                },
            )
            .padding(vertical = 1.dp)
            .testTag("profile_verified_reason"),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(
            6.dp,
            if (centered) Alignment.CenterHorizontally else Alignment.Start,
        ),
    ) {
        VerifiedMiniIcon(
            kind = kind,
            size = 15.dp,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (expanded) {
            val expandedText = remember(displayReason, scheme.primary) {
                buildAnnotatedString {
                    append(displayReason)
                    append(" ")
                    withStyle(SpanStyle(color = scheme.primary, fontWeight = FontWeight.Medium)) {
                        append("收起")
                    }
                }
            }
            Text(
                text = expandedText,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = textColor,
                textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                modifier = if (centered) Modifier.weight(1f, fill = false) else Modifier.weight(1f),
            )
        } else {
            Text(
                text = displayReason,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = textColor,
                textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                    if (result.hasVisualOverflow != collapsedOverflow) {
                        collapsedOverflow = result.hasVisualOverflow
                    }
                },
                modifier = if (centered) Modifier.weight(1f, fill = false) else Modifier.weight(1f),
            )
            if (collapsedOverflow) {
                Text(
                    text = "展开",
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.primary,
                    modifier = Modifier
                        .align(Alignment.Bottom)
                        .padding(start = 2.dp)
                        .testTag("profile_verified_toggle"),
                )
            }
        }
    }
}

private val StackedSpreadArrangement = object : Arrangement.Vertical {
    override val spacing: Dp = 4.dp

    override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
        if (sizes.isEmpty()) return
        if (sizes.size == 1) {
            outPositions[0] = (totalSize - sizes[0]) / 2
            return
        }
        val used = sizes.sum()
        val gap = ((totalSize - used) / (sizes.size - 1)).coerceAtLeast(spacing.roundToPx())
        var y = 0
        sizes.forEachIndexed { index, size ->
            outPositions[index] = y
            y += size + gap
        }
    }
}

@Composable
private fun RightSingleRowStatsAndAction(
    statuses: Int,
    friends: Int,
    followers: Int,
    headerAction: (() -> Unit)?,
    headerActionLabel: String,
    headerActionTag: String,
    followBackdrop: Backdrop?,
    onStatusesClick: (() -> Unit)?,
    onRelations: (RelationKind) -> Unit,
    loading: Boolean = false,
    shimmerProgress: State<Float>? = null,
    shimmerColors: Pair<Color, Color>? = null,
) {
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            Box(Modifier.layoutId("stat")) {
                Stat(
                    label = "微博",
                    value = statuses,
                    stacked = true,
                    centered = headerAction == null,
                    loading = loading,
                    shimmerProgress = shimmerProgress,
                    shimmerColors = shimmerColors,
                    testTag = "profile_statuses",
                    onClick = onStatusesClick,
                )
            }
            Box(Modifier.layoutId("stat")) {
                Stat(
                    label = "关注",
                    value = friends,
                    stacked = true,
                    centered = headerAction == null,
                    loading = loading,
                    shimmerProgress = shimmerProgress,
                    shimmerColors = shimmerColors,
                    testTag = "profile_following",
                ) {
                    onRelations(RelationKind.Following)
                }
            }
            Box(Modifier.layoutId("stat")) {
                Stat(
                    label = "粉丝",
                    value = followers,
                    stacked = true,
                    centered = headerAction == null,
                    loading = loading,
                    shimmerProgress = shimmerProgress,
                    shimmerColors = shimmerColors,
                    testTag = "profile_followers",
                ) {
                    onRelations(RelationKind.Followers)
                }
            }
            if (headerAction != null) {
                Box(Modifier.layoutId("button")) {
                    if (loading && shimmerProgress != null && shimmerColors != null) {
                        Box(
                            Modifier
                                .width(64.dp)
                                .height(32.dp)
                                .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                        )
                    } else {
                        FollowCapsule(
                            text = headerActionLabel,
                            onClick = headerAction,
                            backdrop = followBackdrop,
                            height = 32.dp,
                            horizontalPadding = 12.dp,
                            modifier = Modifier.testTag(headerActionTag),
                        )
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val unconstrained = Constraints(
            minWidth = 0,
            maxWidth = Constraints.Infinity,
            minHeight = 0,
            maxHeight = constraints.maxHeight,
        )
        val statPs = measurables.filter { it.layoutId == "stat" }.map { it.measure(unconstrained) }
        val btnP = measurables.firstOrNull { it.layoutId == "button" }?.measure(unconstrained)
        val count = statPs.size
        val itemsW = statPs.sumOf { it.width }
        val maxStatH = statPs.maxOfOrNull { it.height } ?: 0
        val baseGapPx = 14.dp.roundToPx()
        val minGapPx = 4.dp.roundToPx()
        val baseBtnGapPx = 8.dp.roundToPx()
        val minBtnGapPx = 4.dp.roundToPx()
        val totalH = maxOf(maxStatH, btnP?.height ?: 0)
        val layoutW = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            itemsW + baseGapPx * (count - 1).coerceAtLeast(0) + (btnP?.let { baseBtnGapPx + it.width } ?: 0)
        }
        val gapSlots = (count - 1).coerceAtLeast(1)
        val btnW = btnP?.width ?: 0
        val (gapPx, btnGapPx, scale, evenly) = when {
            btnP == null -> {
                val minNeed = itemsW + minGapPx * (count - 1).coerceAtLeast(0)
                if (minNeed <= layoutW) {
                    val space = ((layoutW - itemsW) / (count + 1)).coerceAtLeast(0)
                    Quad(space, 0, 1f, true)
                } else {
                    val s = (layoutW.toFloat() / minNeed.coerceAtLeast(1)).coerceIn(0.55f, 1f)
                    Quad(minGapPx, 0, s, false)
                }
            }
            itemsW + baseGapPx * (count - 1) + baseBtnGapPx + btnW <= layoutW -> {
                Quad(baseGapPx, baseBtnGapPx, 1f, false)
            }
            itemsW + minGapPx * (count - 1) + minBtnGapPx + btnW <= layoutW -> {
                val free = (layoutW - btnW - minBtnGapPx - itemsW).coerceAtLeast(0)
                Quad((free / gapSlots).coerceIn(minGapPx, baseGapPx), minBtnGapPx, 1f, false)
            }
            else -> {
                val avail = (layoutW - btnW - minBtnGapPx).coerceAtLeast(0)
                val minNeed = (itemsW + minGapPx * (count - 1)).coerceAtLeast(1)
                val s = (avail.toFloat() / minNeed).coerceIn(0.55f, 1f)
                Quad(minGapPx, minBtnGapPx, s, false)
            }
        }
        layout(layoutW, totalH) {
            var x = if (evenly) gapPx.toFloat() else 0f
            statPs.forEach { p ->
                val y = (totalH - p.height) / 2
                if (scale >= 0.999f) {
                    p.placeRelative(x.roundToInt(), y)
                    x += p.width + gapPx
                } else {
                    p.placeRelativeWithLayer(x.roundToInt(), y) {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    x += (p.width + gapPx) * scale
                }
            }
            if (btnP != null) {
                btnP.placeRelative(
                    x = (layoutW - btnP.width).coerceAtLeast(0),
                    y = (totalH - btnP.height) / 2,
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun Stat(
    label: String,
    value: Int,
    stacked: Boolean = false,
    centered: Boolean = false,
    loading: Boolean = false,
    shimmerProgress: State<Float>? = null,
    shimmerColors: Pair<Color, Color>? = null,
    valueFontSize: TextUnit = if (stacked) 15.sp else 16.sp,
    valueLineHeight: TextUnit = 18.sp,
    labelFontSize: TextUnit = if (stacked) 11.sp else 12.sp,
    labelLineHeight: TextUnit = 14.sp,
    horizontalPadding: Dp = if (stacked) 2.dp else 0.dp,
    testTag: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val clickMod = if (onClick != null && !loading) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    val baseMod = Modifier
        .clip(RoundedCornerShape(8.dp))
        .then(clickMod)
        .padding(vertical = 2.dp, horizontal = horizontalPadding)
        .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    if (stacked) {
        Column(
            modifier = baseMod,
            horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            if (loading && shimmerProgress != null && shimmerColors != null) {
                Box(
                    Modifier
                        .width(30.dp)
                        .height(16.dp)
                        .padding(vertical = 1.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
            } else {
                Text(
                    text = fmtCount(value),
                    fontSize = valueFontSize,
                    lineHeight = valueLineHeight,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
            }
            Text(
                text = label,
                fontSize = labelFontSize,
                lineHeight = labelLineHeight,
                color = COUITheme.colorScheme.onSurfaceSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    } else {
        Row(
            modifier = baseMod,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading && shimmerProgress != null && shimmerColors != null) {
                Box(
                    Modifier
                        .width(30.dp)
                        .height(16.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
            } else {
                Text(
                    text = fmtCount(value),
                    fontSize = valueFontSize,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = labelFontSize,
                color = COUITheme.colorScheme.onSurfaceSecondary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        }
    }
}
