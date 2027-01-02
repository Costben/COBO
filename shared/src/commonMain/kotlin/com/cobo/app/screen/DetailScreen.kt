package com.cobo.app.screen

import com.cobo.app.platform.copyToClipboard
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.ioDispatcher
import com.cobo.app.platform.urlEncode

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import com.cobo.app.App
import com.cobo.app.data.AnywhereButtonTarget
import com.cobo.app.data.AnywhereContext
import com.cobo.app.data.AnywhereEngine
import com.cobo.app.data.Comment
import com.cobo.app.data.CommentBadge
import com.cobo.app.data.CommentFilterState
import com.cobo.app.data.CommentLocateMissReason
import com.cobo.app.data.CommentLocateOutcome
import com.cobo.app.data.CommentLocateRequest
import com.cobo.app.data.CommentLocateVisibility
import com.cobo.app.data.CommentSort
import com.cobo.app.data.ContentFilters
import com.cobo.app.data.DetailInitialSection
import com.cobo.app.data.DetailSectionTab
import com.cobo.app.data.FilterSurface
import com.cobo.app.data.HistoryImageArchiver
import com.cobo.app.data.HistoryItem
import com.cobo.app.data.LandscapeLayoutMode
import com.cobo.app.data.Membership
import com.cobo.app.data.MuteUserMode
import com.cobo.app.data.Pic
import com.cobo.app.data.ReadLater
import com.cobo.app.data.Status
import com.cobo.app.data.StatusMemory
import com.cobo.app.data.User
import com.cobo.app.data.UserRemarks
import com.cobo.app.data.VerifiedKind
import com.cobo.app.data.buildRepostInitialText
import com.cobo.app.data.commentFilterEmptyMessage
import com.cobo.app.data.commentFilterTriggerLabel
import com.cobo.app.data.commentLocateVisibilityToast
import com.cobo.app.data.computeDetailSectionFillerHeightPx
import com.cobo.app.data.detailCommentItemIndex
import com.cobo.app.data.detailSectionHeaderIndex
import com.cobo.app.data.filterComments
import com.cobo.app.data.formatWeiboTime
import com.cobo.app.data.isDeletedStatusThrowable
import com.cobo.app.data.locateCommentAcrossPages
import com.cobo.app.data.resolveHistoryFallbackStatus
import com.cobo.app.data.resolveLocatedCommentVisibility
import com.cobo.app.data.sanitizeStatusForHistory
import com.cobo.app.data.shouldFilterComment
import com.cobo.app.data.shouldFilterStatus
import com.cobo.app.data.stripHtml
import com.cobo.app.ui.NavState
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.platform.LocalBackRouteIsTop
import com.cobo.app.ui.LocalActiveDivisionGap
import com.cobo.app.ui.LocalExpandedInlineHeader
import com.cobo.app.ui.LocalImageOrigins
import com.cobo.app.ui.LocalInDetailPane
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.LocalVerticalRailCameraCenterY
import com.cobo.app.ui.LocalVerticalRailController
import com.cobo.app.ui.PublishRailAnchoredPopup
import com.cobo.app.ui.VerticalRailButton
import com.cobo.app.ui.VerticalRailContent
import com.cobo.app.ui.verticalRailPopupPositionProvider
import com.cobo.app.ui.PerfBenchHooks
import com.cobo.app.ui.PerfDiag
import com.cobo.app.ui.ReportPaneScrolling
import com.cobo.app.ui.TrackRecomposeCount
import com.cobo.app.ui.TrackScrollFramePerf
import com.cobo.app.ui.LocalRouteTransition
import com.cobo.app.ui.LocalScreenConfig
import com.cobo.app.ui.RouteTransition
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.extractResolvablePhotoLinksFromHtml
import com.cobo.app.ui.imageOrigin
import com.cobo.app.ui.FloatingBarNonInteractiveThreshold
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.rememberFloatingBarScrollController
import com.cobo.app.ui.rememberHorizontalSafePadding
import com.cobo.app.ui.shouldSplitDetailScreen
import com.cobo.app.ui.LocalFeedCardAlpha
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.wallpaperCardColors
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.pinnedRowsHeight
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.Route
import com.cobo.app.ui.TopBarBounds
import com.cobo.app.ui.attachToRow
import com.cobo.app.ui.reportTopBarBottom
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.CoboFeedCardSurface
import com.cobo.app.ui.components.ComposerBottomSheet
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.LongImageBadge
import com.cobo.app.ui.components.MemberBadge
import com.cobo.app.ui.components.StatusCard
import com.cobo.app.ui.components.WeiboText
import com.cobo.app.ui.components.fmtCount
import com.cobo.app.ui.components.performToggleFeedback
import com.cobo.app.ui.components.rememberCoboShimmerColors
import com.cobo.app.ui.components.rememberCoboShimmerProgress
import com.cobo.app.ui.components.shimmerPlaceholder
import com.cobo.app.ui.isLongImageAspect
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarDefaults
import io.github.suqi8.coui.kmp.basic.BottomFloatingToolbarDefaults
import io.github.suqi8.coui.kmp.basic.CapsuleOutlineShape
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.DropdownDefaults
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.HighlightedIconButtonDefaults
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.MetaBallParticle
import io.github.suqi8.coui.kmp.basic.MetaBallSurface
import io.github.suqi8.coui.kmp.basic.NavigationPopupMenuDefaults
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.SpotLightDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.basic.couiTouchMotion
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.popupBottomBarrier
import io.github.suqi8.coui.kmp.basic.rememberCOUITouchMotionState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Back
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Copy
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.Forward
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.Reply
import io.github.suqi8.coui.kmp.icon.extended.Report
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.LocalDismissState
import io.github.suqi8.coui.kmp.utils.PressFeedbackType
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlin.math.abs
import kotlin.math.roundToInt
import com.cobo.app.ui.components.ConfirmDialog
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DetailScreen(
    nav: NavState,
    id: String,
    mid: String,
    readOnly: Boolean = false,
    initialSection: DetailInitialSection = DetailInitialSection.Body,
    fromHistory: Boolean = false,
    targetCommentId: String = "",
    targetRootCommentId: String = "",
) {
    val effectiveInitialSection = if (targetCommentId.isNotBlank() || targetRootCommentId.isNotBlank()) {
        DetailInitialSection.Comments
    } else {
        initialSection
    }
    val scope = rememberCoroutineScope()
    val savedHistoryItem = remember(id, mid) { App.store.findHistory(id, mid) }
    val archivedHistoryStatus = remember(savedHistoryItem) {
        savedHistoryItem?.let { resolveHistoryFallbackStatus(it, App.store.historyImagesDir()) }
    }
    var isDeletedArchive by remember(id, mid) {
        mutableStateOf(
            savedHistoryItem?.deleted == true ||
                App.repo.isDeleted(id) ||
                (mid.isNotBlank() && App.repo.isDeleted(mid)),
        )
    }
    var offlineHistoryFallback by remember(id) { mutableStateOf(false) }
    var expandingFullText by remember(id) { mutableStateOf(false) }
    // 列表里点进来的、稍后再看或浏览历史离线快照先顶上：正文与图片已经有了，先画出来，接口回来再换。
    var status by remember(id) {
        val initial = if (isDeletedArchive && archivedHistoryStatus != null) {
            archivedHistoryStatus
        } else {
            StatusMemory.find(id)
                ?: ReadLater.find(id, mid)?.status
                ?: archivedHistoryStatus
        }
        mutableStateOf(initial)
    }
    val effectiveReadOnly = readOnly || isDeletedArchive
    var detailError by remember(id) { mutableStateOf<String?>(null) }
    var activeTab by remember(id, effectiveInitialSection) {
        mutableStateOf(
            if (effectiveInitialSection == DetailInitialSection.Reposts) {
                DetailSectionTab.Reposts
            } else {
                DetailSectionTab.Comments
            },
        )
    }
    var displayedTab by remember(id, effectiveInitialSection) { mutableStateOf(activeTab) }
    val sectionTabAlpha = remember(id) { Animatable(1f) }
    val comments = remember(id) { mutableStateListOf<Comment>() }
    val postedTopComments = remember(id) { mutableStateListOf<Comment>() }
    var maxId by remember(id) { mutableStateOf<String?>(null) }
    var maxIdType by remember(id) { mutableStateOf(0) }
    var sort by remember(id) { mutableStateOf(CommentSort.Hot) }
    var displayedSort by remember(id) { mutableStateOf(CommentSort.Hot) }
    var sortSwitchSeq by remember(id) { mutableIntStateOf(0) }
    var sortSwitchJob by remember(id) { mutableStateOf<Job?>(null) }
    var nextCommentPage by remember(id) { mutableStateOf(1) }
    var loadingComments by remember(id) { mutableStateOf(false) }
    var commentsEnd by remember(id) { mutableStateOf(false) }
    var commentError by remember(id) { mutableStateOf<String?>(null) }
    val reposts = remember(id) { mutableStateListOf<Status>() }
    var nextRepostPage by remember(id) { mutableStateOf(1) }
    var loadingReposts by remember(id) { mutableStateOf(false) }
    var repostsEnd by remember(id) { mutableStateOf(false) }
    var repostError by remember(id) { mutableStateOf<String?>(null) }
    var repostsInitialized by remember(id) { mutableStateOf(false) }
    var switchingSort by remember(id) { mutableStateOf(false) }
    val sortContentAlpha = remember(id) { Animatable(1f) }
    var repostDialog by remember { mutableStateOf(false) }
    // 从评论菜单进来的转发：带上这条评论，composer 预填成引用它。
    var repostComment by remember { mutableStateOf<Comment?>(null) }
    var commentDialog by remember { mutableStateOf(false) }
    var activeCommentDetail by remember(id) { mutableStateOf<Comment?>(null) }
    var activeCommentDetailTargetId by remember(id) { mutableStateOf("") }
    var highlightedCommentId by remember(id, targetCommentId) { mutableStateOf<String?>(null) }
    var locatingComment by remember(id, targetCommentId) { mutableStateOf(false) }
    var commentLocateScrolled by remember(id, targetCommentId) { mutableStateOf(false) }
    var commentLocateConsumed by remember(id, targetCommentId, targetRootCommentId) { mutableStateOf(false) }
    var commentFilter by remember(id) { mutableStateOf(CommentFilterState()) }
    val screenConfig = LocalScreenConfig.current
    val haptic = LocalHapticFeedback.current
    val inDetailPane = LocalInDetailPane.current
    val isSplitLandscape = shouldSplitDetailScreen(
        isLandscape = screenConfig.isWide,
        inDetailPane = inDetailPane,
        mode = App.settings.landscapeLayoutMode,
    )
    TrackRecomposeCount("detail:$id")
    DisposableEffect(id, inDetailPane, isSplitLandscape) {
        com.cobo.app.platform.logDebug(
            "PerfDiag",
            "detail_enter id=$id inPane=$inDetailPane split=$isSplitLandscape seeded=${status != null} blur=${App.settings.blurEffects} stackSize=${nav.stack.size} stack=[${PerfDiag.formatStack(nav)}]",
        )
        onDispose {
            com.cobo.app.platform.logDebug("PerfDiag", "detail_dispose id=$id stackSize=${nav.stack.size}")
        }
    }
    val listState = rememberLazyListState()
    val splitInteractionListState = rememberLazyListState()
    val postListState = rememberLazyListState()
    val useSplitLayout = isSplitLandscape && status != null
    val activeInteractionListState = selectDetailInteractionListState(
        useSplitLayout = useSplitLayout,
        singleColumnListState = listState,
        splitInteractionListState = splitInteractionListState,
    )
    if (PerfBenchHooks.enabled) {
        SideEffect {
            PerfBenchHooks.activeDetailListState = activeInteractionListState
            PerfBenchHooks.activeDetailCommentsCount = comments.size
        }
        DisposableEffect(id, activeInteractionListState) {
            onDispose {
                if (PerfBenchHooks.activeDetailListState === activeInteractionListState) {
                    PerfBenchHooks.activeDetailListState = null
                    PerfBenchHooks.activeDetailCommentsCount = 0
                }
            }
        }
    }
    DetailScrollReporter(
        id = id,
        listState = activeInteractionListState,
        postListState = postListState,
        isSplitLandscape = useSplitLayout,
        inDetailPane = inDetailPane,
        commentsCountProvider = { comments.size },
        repostsCountProvider = { reposts.size },
        nav = nav,
    )
    BindScrollToTop(activeInteractionListState)
    var lazyViewportHeightPx by remember(id) { mutableIntStateOf(0) }
    var pinSectionMinHeight by remember(id, effectiveInitialSection) {
        mutableStateOf(effectiveInitialSection != DetailInitialSection.Body)
    }
    var userScrolled by remember(id) { mutableStateOf(false) }
    var pendingSectionJump by remember(id, effectiveInitialSection) {
        mutableStateOf(effectiveInitialSection != DetailInitialSection.Body)
    }

    // 切换评论筛选、排序或「评论 / 转发」标签前保持互动区高度兜底，防止列表因条目减少被拉回正文顶部。
    fun preserveSectionPositionBeforeSwitch() {
        if (useSplitLayout) {
            if (splitInteractionListState.firstVisibleItemIndex > 0 || splitInteractionListState.firstVisibleItemScrollOffset > 0) {
                scope.launch { splitInteractionListState.scrollToItem(0, 0) }
            }
            return
        }
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            pinSectionMinHeight = true
            val headerIdx = detailSectionHeaderIndex((status?.editCount ?: 0) > 0)
            if (listState.firstVisibleItemIndex > headerIdx) {
                scope.launch { listState.scrollToItem(headerIdx, 0) }
            }
        }
    }
    // The bar floats over this list too, so the quoted post inside the card below has to be able to
    // read where the bar ends when a page returns into it.
    val topBarBounds = remember { TopBarBounds() }
    val backdrop = rememberLayerBackdrop()
    val routeTransition = LocalRouteTransition.current

    suspend fun awaitEnterTransitionSettled() {
        val t = routeTransition ?: return
        while (!t.exiting() && t.progress() < 0.999f) {
            withFrameNanos { }
        }
    }

    // A link may carry a Base62 mblogid or numeric id; once loaded, prefer the canonical numeric id and mid.
    fun effectiveId(): String = status?.id?.takeIf { it.isNotBlank() } ?: id
    fun effectiveMid(): String = status?.mid?.takeIf { it.isNotBlank() } ?: mid

    LaunchedEffect(status) {
        if (status != null) {
            AnywhereEngine.activeStatusContext = status
        }
    }
    DisposableEffect(id) {
        onDispose {
            CommentVoicePlayer.stop()
            val activeId = AnywhereEngine.activeStatusContext?.id
            if (activeId == effectiveId() || activeId == id) {
                AnywhereEngine.activeStatusContext = null
            }
        }
    }
    fun insertPostedCommentToTop(posted: Comment) {
        val updatedTop = prependPostedComment(postedTopComments.toList(), posted)
        postedTopComments.clear()
        postedTopComments.addAll(updatedTop)
        val updatedComments = prependPostedComment(comments.toList(), posted)
        comments.clear()
        comments.addAll(updatedComments)
        commentError = null
        status = status?.let { it.copy(comments = it.comments + 1) }
        if (activeTab != DetailSectionTab.Comments || displayedTab != DetailSectionTab.Comments) {
            activeTab = DetailSectionTab.Comments
            displayedTab = DetailSectionTab.Comments
        }
        scope.launch {
            if (useSplitLayout) {
                if (splitInteractionListState.firstVisibleItemIndex > 0 || splitInteractionListState.firstVisibleItemScrollOffset > 0) {
                    splitInteractionListState.animateScrollToItem(0, 0)
                }
            } else {
                val headerIdx = detailSectionHeaderIndex((status?.editCount ?: 0) > 0)
                if (listState.firstVisibleItemIndex > headerIdx) {
                    listState.animateScrollToItem(headerIdx, 0)
                }
            }
        }
    }

    LaunchedEffect(id, mid) {
        App.detailPostedCommentEvents.collect { (targetId, created) ->
            val currentId = effectiveId()
            val currentMid = effectiveMid()
            if (targetId == id || targetId == currentId || (currentMid.isNotBlank() && targetId == currentMid)) {
                insertPostedCommentToTop(created)
            }
        }
    }

    LaunchedEffect(id, mid) {
        App.detailComposerEvents.collect { (targetId, isRepost) ->
            val currentId = effectiveId()
            val currentMid = effectiveMid()
            if (targetId == id || targetId == currentId || (currentMid.isNotBlank() && targetId == currentMid)) {
                if (isRepost) repostDialog = true else commentDialog = true
            }
        }
    }

    suspend fun loadReposts(reset: Boolean, force: Boolean = false, waitEnterTransition: Boolean = false) {
        if (loadingReposts) return
        if (!reset && (repostsEnd || nextRepostPage <= 0)) return
        loadingReposts = true
        repostError = null
        try {
            val page = App.repo.reposts(
                id = effectiveId(),
                mid = effectiveMid(),
                page = if (reset) 1 else nextRepostPage,
                force = force,
            )
            if (waitEnterTransition) awaitEnterTransitionSettled()
            if (reset) reposts.clear()
            val before = reposts.size
            val known = reposts.mapTo(HashSet()) { it.id }
            page.items.forEach { if (known.add(it.id)) reposts.add(it) }
            nextRepostPage = page.nextPage
            repostsEnd = page.items.isEmpty() || page.nextPage == 0 || (!reset && reposts.size == before)
            repostsInitialized = true
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            repostError = t.message ?: "转发加载失败"
            repostsInitialized = true
        } finally {
            loadingReposts = false
        }
    }

    suspend fun loadComments(
        reset: Boolean,
        force: Boolean = false,
        waitEnterTransition: Boolean = false,
    ) {
        if (reset) {
            sortSwitchSeq++
            sortSwitchJob?.cancel()
            sortSwitchJob = null
            switchingSort = false
            if (sortContentAlpha.value < 1f) sortContentAlpha.snapTo(1f)
        }
        if (loadingComments) return
        if (!reset && (switchingSort || sort != displayedSort)) return
        loadingComments = true
        commentError = null
        val requestedSort = sort
        val seq = sortSwitchSeq
        try {
            val page = App.repo.comments(
                id = effectiveId(),
                mid = effectiveMid(),
                sort = requestedSort,
                maxId = if (reset) null else maxId,
                maxIdType = if (reset) 0 else maxIdType,
                page = if (reset) 1 else nextCommentPage,
                force = force,
                mergeTimeReplies = App.settings.mergeTimeCommentReplies,
            )
            // 若接口在卡片展开动画中途返回，先等展开落位再写入列表，避免动画中途大面积重组与排布掉帧。
            if (waitEnterTransition) awaitEnterTransitionSettled()
            // Another order took over while this page was on the wire; its rows are not ours.
            if (sort != requestedSort || sortSwitchSeq != seq) return
            if (reset) {
                val activePostedTop = postedTopComments.filterNot { App.repo.deletedCommentIds[it.id] == true }
                val merged = mergePostedTopComments(page.items, activePostedTop)
                comments.clear()
                comments.addAll(merged)
            } else {
                val known = comments.mapTo(HashSet()) { it.id }
                page.items.forEach { if (known.add(it.id)) comments.add(it) }
            }
            maxId = page.maxId
            maxIdType = page.maxIdType
            nextCommentPage = page.nextPage
            displayedSort = requestedSort
            commentsEnd = if (reset) {
                page.items.isEmpty() || (requestedSort == CommentSort.Time && page.nextPage == 0)
            } else {
                commentsEnd || page.items.isEmpty() || (requestedSort == CommentSort.Time && page.nextPage == 0)
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            if (sortSwitchSeq == seq) {
                commentError = t.message ?: "评论加载失败"
            }
        } finally {
            loadingComments = false
        }
    }

    fun switchSort(next: CommentSort) {
        if (sort == next) return
        val seq = ++sortSwitchSeq
        sortSwitchJob?.cancel()
        sort = next
        // 如果在目标排序还没加载完前用户又点回当前已展示的排序，直接保留现成列表，不重复请求也不闪烁。
        if (next == displayedSort && (comments.isNotEmpty() || commentsEnd)) {
            switchingSort = false
            sortSwitchJob = if (sortContentAlpha.value < 1f) {
                scope.launch {
                    sortContentAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 160, easing = LinearOutSlowInEasing),
                    )
                }
            } else {
                null
            }
            return
        }
        switchingSort = true
        sortSwitchJob = scope.launch {
            // 若前一次切排序刚走到半透明就被打断，先平滑拉回满不透明度，保证等待新数据时旧列表始终清晰可见。
            val restoreJob = if (sortContentAlpha.value < 1f) {
                launch {
                    sortContentAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 140, easing = LinearOutSlowInEasing),
                    )
                }
            } else {
                null
            }
            // 先静默加载目标排序的第一页；数据没回来前绝不淡出旧列表，彻底避免淡出后的黑屏空窗。
            val fetched = try {
                App.repo.comments(
                    id = effectiveId(),
                    mid = effectiveMid(),
                    sort = next,
                    maxId = null,
                    maxIdType = 0,
                    page = 1,
                    force = true,
                    mergeTimeReplies = App.settings.mergeTimeCommentReplies,
                )
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                restoreJob?.join()
                if (sortSwitchSeq == seq) {
                    switchingSort = false
                    sort = displayedSort
                    App.toast(t.message ?: "评论加载失败")
                }
                return@launch
            }
            restoreJob?.cancel()
            if (sortSwitchSeq != seq) return@launch
            // 目标列表已经就绪：旧列表淡出 -> 瞬时替换内存数据 -> 新列表淡入，全程无空白等待。
            sortContentAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing),
            )
            if (sortSwitchSeq != seq) return@launch
            val activePostedTop = postedTopComments.filterNot { App.repo.deletedCommentIds[it.id] == true }
            val merged = mergePostedTopComments(fetched.items, activePostedTop)
            comments.clear()
            comments.addAll(merged)
            maxId = fetched.maxId
            maxIdType = fetched.maxIdType
            nextCommentPage = fetched.nextPage
            commentsEnd = fetched.items.isEmpty() ||
                (next == CommentSort.Time && fetched.nextPage == 0)
            commentError = null
            displayedSort = next
            switchingSort = false
            sortContentAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 220, easing = LinearOutSlowInEasing),
            )
        }
    }

    suspend fun persistViewedStatus(s: Status) {
        val saved = withContext(ioDispatcher) {
            App.store.saveHistoryStatus(s)
        }
        HistoryImageArchiver.scheduleDownload(saved)
    }

    suspend fun switchToDeletedArchive(fallbackError: String?) {
        isDeletedArchive = true
        offlineHistoryFallback = false
        commentError = null
        repostError = null
        val archive = withContext(ioDispatcher) {
            val existing = App.store.findHistory(id, mid)
            if (existing != null) {
                App.store.markHistoryDeleted(id, mid)
                resolveHistoryFallbackStatus(existing.copy(deleted = true), App.store.historyImagesDir())
            } else {
                status?.let { current ->
                    val saved = App.store.saveHistoryStatus(current, deleted = true)
                    HistoryImageArchiver.scheduleDownload(saved)
                    resolveHistoryFallbackStatus(saved, App.store.historyImagesDir())
                }
            }
        }
        if (archive != null) {
            status = archive
            detailError = null
        } else if (status != null) {
            status = sanitizeStatusForHistory(status!!)
            detailError = null
        } else {
            detailError = fallbackError ?: "该微博已被删除"
        }
    }

    LaunchedEffect(id) {
        detailError = null
        val seeded = status
        if (isDeletedArchive && seeded != null) {
            return@LaunchedEffect
        }
        // 非历史回看且列表已带入正文时，等进场动画落位后再落盘（提前返回也在 finally 补写），
        // 避免进场动画期间写盘与清理图片抢占资源；若详情接口已先落盘则跳过重复写入。
        var mergedPersisted = false
        if (!fromHistory && seeded != null) {
            scope.launch {
                try {
                    awaitEnterTransitionSettled()
                } finally {
                    if (!mergedPersisted) {
                        withContext(NonCancellable) { persistViewedStatus(seeded) }
                    }
                }
            }
        }
        // 有列表带来的那条时，评论不必等正文回来再发：id/mid 路由里就有，两件事并行，
        // 但等进场展开落位后再写回 UI 状态，防止展开动画中途被评论重组打断。
        if (seeded != null && !isDeletedArchive) {
            scope.launch { loadComments(true, force = false, waitEnterTransition = true) }
        }
        try {
            val fetched = App.repo.detail(id, force = fromHistory)
            if (seeded != null) awaitEnterTransitionSettled()
            val merged = com.cobo.app.data.mergeDetailStatusWithSeeded(
                fetched,
                seeded,
            )
            if (merged != null) {
                status = merged
                isDeletedArchive = false
                offlineHistoryFallback = false
                mergedPersisted = true
                persistViewedStatus(merged)
            } else if (status == null) {
                detailError = "正文加载失败"
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            if (isDeletedStatusThrowable(t)) {
                switchToDeletedArchive(t.message)
            } else if (status != null) {
                if (archivedHistoryStatus != null && seeded === archivedHistoryStatus) {
                    offlineHistoryFallback = true
                }
            } else {
                detailError = t.message ?: "正文加载失败"
            }
        }
        // 没有列表数据可顶时才等正文：那条路的 id 可能还是 Base62，评论要先拿到数字 id。
        if (seeded == null && !isDeletedArchive && status != null) {
            loadComments(true, force = false)
        }
    }

    LaunchedEffect(id, mid) {
        App.detailRefreshEvents.collect { targetId ->
            val currentId = effectiveId()
            val currentMid = effectiveMid()
            if (targetId == id || targetId == currentId || (currentMid.isNotBlank() && targetId == currentMid)) {
                try {
                    val reloaded = App.repo.detail(currentId, force = true)
                    val merged = com.cobo.app.data.mergeDetailStatusWithSeeded(reloaded, status)
                    if (merged != null) {
                        status = merged
                        isDeletedArchive = false
                        offlineHistoryFallback = false
                        persistViewedStatus(merged)
                    }
                } catch (c: CancellationException) {
                    throw c
                } catch (t: Throwable) {
                    if (isDeletedStatusThrowable(t)) {
                        switchToDeletedArchive(t.message)
                    } else {
                        App.toast(t.message ?: "刷新失败")
                    }
                }
            }
        }
    }

    val likeVersion = App.repo.likeVersion
    LaunchedEffect(id, likeVersion) {
        val current = status ?: return@LaunchedEffect
        val event = App.repo.statusLikeEvents[current.id] ?: return@LaunchedEffect
        if (current.liked != event.liked || current.attitudes != event.attitudes) {
            status = current.copy(liked = event.liked, attitudes = event.attitudes)
        }
    }

    val editedVersion = App.repo.editedVersion
    LaunchedEffect(id, mid, editedVersion) {
        val updated = App.repo.editedStatus(id, mid) ?: return@LaunchedEffect
        status = updated
    }

    // 仅在检测到用户主动拖拽时中止自动校准，避免程序内 scrollToItem 误触发 isScrollInProgress。
    LaunchedEffect(activeInteractionListState) {
        activeInteractionListState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                userScrolled = true
                pendingSectionJump = false
            }
        }
    }

    // 外侧点击评论/转发图标进来时，自动定位到「评论 / 转发」分组头；横屏左右分栏时右侧顶部就是互动区，无需跳滚。
    LaunchedEffect(id, effectiveInitialSection, isSplitLandscape, status != null, (status?.editCount ?: 0) > 0) {
        if (isSplitLandscape) {
            pendingSectionJump = false
            return@LaunchedEffect
        }
        if (!pendingSectionJump || userScrolled || commentLocateScrolled) return@LaunchedEffect
        val targetIdx = detailSectionHeaderIndex((status?.editCount ?: 0) > 0)
        withFrameNanos { }
        if (!pendingSectionJump || userScrolled || commentLocateScrolled) return@LaunchedEffect
        listState.scrollToItem(targetIdx)
        if (status != null) {
            pendingSectionJump = false
        }
    }

    var lastEditHistoryVisible by remember(id) { mutableStateOf((status?.editCount ?: 0) > 0) }
    LaunchedEffect((status?.editCount ?: 0) > 0, isSplitLandscape) {
        val nowHasHistory = (status?.editCount ?: 0) > 0
        if (!isSplitLandscape && effectiveInitialSection != DetailInitialSection.Body && nowHasHistory && !lastEditHistoryVisible && !userScrolled && !commentLocateScrolled) {
            withFrameNanos { }
            if (!userScrolled && !commentLocateScrolled) {
                listState.scrollToItem(detailSectionHeaderIndex(true))
            }
        }
        lastEditHistoryVisible = nowHasHistory
    }

    // 「评论 ↔ 转发」淡出淡入切换：若首次切到转发且尚未拉回数据，先等第一页转发加载完再播淡出淡入，避免中间空白。
    LaunchedEffect(activeTab) {
        if (activeTab == displayedTab) {
            if (sectionTabAlpha.value < 1f) {
                sectionTabAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 160, easing = LinearOutSlowInEasing),
                )
            }
            return@LaunchedEffect
        }
        if (activeTab == DetailSectionTab.Reposts && !repostsInitialized && (status != null || detailError != null)) {
            loadReposts(reset = true, force = false)
        }
        sectionTabAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 150, easing = FastOutLinearInEasing),
        )
        displayedTab = activeTab
        sectionTabAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = LinearOutSlowInEasing),
        )
    }

    // 直接从外侧转发图标进入详情页（初始即处于转发态）时，等进场展开落位后懒加载第一页转发列表。
    LaunchedEffect(id, displayedTab, status?.id) {
        if (displayedTab == DetailSectionTab.Reposts && !repostsInitialized && (status != null || detailError != null)) {
            loadReposts(reset = true, force = false, waitEnterTransition = status != null)
        }
    }

    // C10: 在设置中切换「按时间评论合并楼中楼」后返回已打开的详情页，若当前正停在时间排序则自动刷新。
    val mergeTimeCommentReplies = App.settings.mergeTimeCommentReplies
    var appliedMergeTimeReplies by remember(id) { mutableStateOf(mergeTimeCommentReplies) }
    LaunchedEffect(mergeTimeCommentReplies) {
        if (appliedMergeTimeReplies != mergeTimeCommentReplies) {
            appliedMergeTimeReplies = mergeTimeCommentReplies
            if (sort == CommentSort.Time && displayedSort == CommentSort.Time) {
                loadComments(reset = true, force = true)
            }
        }
    }

    LaunchedEffect(activeInteractionListState, activeTab, comments.size, reposts.size) {
        snapshotFlow {
            val info = activeInteractionListState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }.collect { (last, total) ->
            if (activeTab == DetailSectionTab.Comments) {
                if (!switchingSort && !locatingComment && total > 0 && last >= total - 2 &&
                    comments.isNotEmpty() && !commentsEnd
                ) {
                    loadComments(false, force = false)
                }
            } else {
                if (!loadingReposts && total > 0 && last >= total - 2 &&
                    reposts.isNotEmpty() && !repostsEnd
                ) {
                    loadReposts(false, force = false)
                }
            }
        }
    }

    val scheme = COUITheme.colorScheme
    // 详情页去掉外框时，主贴、评论与评论头一起铺满整行，左右与顶栏按钮对齐。
    val keepCardFrame = App.settings.detailCardFrame
    val verticalRailActive = LocalVerticalRailActive.current
    val railController = LocalVerticalRailController.current
    val expandedInlineHeader = LocalExpandedInlineHeader.current
    val activeDivisionGap = LocalActiveDivisionGap.current
    val detailIsTopRoute = LocalBackRouteIsTop.current

    // The bar floats over the list the same way it does on the feed: the first card starts below it
    // and everything scrolled past runs underneath the glass.
    val topBarHeight = if (expandedInlineHeader != null) {
        expandedInlineHeader.totalHeight
    } else {
        pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    }
    val bottomBarHeight = if (verticalRailActive) {
        pinnedRowsHeight(listOf(BottomFloatingNavigationBarDefaults.navigationBarPadding()))
    } else {
        pinnedRowsHeight(
            listOf(
                BottomFloatingToolbarDefaults.MinHeight,
                BottomFloatingNavigationBarDefaults.navigationBarPadding(),
            ),
        )
    }
    var railFavoriteMenuExpanded by remember(id) { mutableStateOf(false) }
    var railFavoriteBounds by remember { mutableStateOf(IntRect.Zero) }
    val autoHideFloatingBars = App.settings.autoHideFloatingBars
    val detailBarScroll = rememberFloatingBarScrollController(
        enabled = autoHideFloatingBars,
        forceShow = repostDialog || commentDialog || activeCommentDetail != null || repostComment != null,
        hasScrollTarget = true,
        isNearTop = { topSafeZonePx ->
            val rightNearTop = activeInteractionListState.firstVisibleItemIndex == 0 &&
                activeInteractionListState.firstVisibleItemScrollOffset <= topSafeZonePx
            if (!useSplitLayout) {
                rightNearTop
            } else {
                val leftNearTop = postListState.firstVisibleItemIndex == 0 &&
                    postListState.firstVisibleItemScrollOffset <= topSafeZonePx
                rightNearTop && leftNearTop
            }
        },
        isScrollInProgress = {
            activeInteractionListState.isScrollInProgress || (useSplitLayout && postListState.isScrollInProgress)
        },
        stateKey = Triple(activeInteractionListState, postListState, useSplitLayout),
        topSafeZone = 16.dp,
    )
    val detailHideProgress = detailBarScroll.hideProgress
    val detailBarHidden by remember(detailHideProgress) {
        derivedStateOf { detailHideProgress.value >= FloatingBarNonInteractiveThreshold }
    }
    val layoutDensity = LocalDensity.current
    val fillerTopPadPx = with(layoutDensity) { (topBarHeight + 8.dp).roundToPx() }
    val fillerHeaderAndFooterPx = with(layoutDensity) { 104.dp.roundToPx() }
    val fillerMinItemHeightPx = with(layoutDensity) { 80.dp.roundToPx() }

    val postAuthorUid = status?.user?.id
    val filterRules = ContentFilters.rules
    val selfUid = App.repo.session?.uid
    val latestCommentFilter by rememberUpdatedState(commentFilter)
    val latestPostAuthorUid by rememberUpdatedState(postAuthorUid)
    val unmutedComments by remember(comments, filterRules, selfUid) {
        derivedStateOf {
            comments.filterNot { App.repo.deletedCommentIds[it.id] == true || shouldFilterComment(it, filterRules, selfUid) }
        }
    }
    val visibleComments by remember(commentFilter, postAuthorUid, filterRules, selfUid) {
        derivedStateOf {
            filterComments(unmutedComments, commentFilter, postAuthorUid, includeReplies = true)
        }
    }
    val visibleReposts by remember(reposts, filterRules, selfUid) {
        derivedStateOf {
            reposts.filterNot { shouldFilterStatus(it, filterRules, FilterSurface.Feed, selfUid) }
        }
    }

    LaunchedEffect(id, targetCommentId, targetRootCommentId) {
        val request = CommentLocateRequest(
            targetCommentId = targetCommentId,
            rootCommentId = targetRootCommentId,
        )
        if (!request.isActive || commentLocateConsumed) return@LaunchedEffect
        snapshotFlow {
            isDeletedArchive ||
                (detailError != null && status == null) ||
                (!loadingComments && (comments.isNotEmpty() || commentsEnd || commentError != null))
        }.first { it }
        if (isDeletedArchive || (detailError != null && status == null)) {
            commentLocateConsumed = true
            return@LaunchedEffect
        }
        if (commentError != null && comments.isEmpty()) {
            commentLocateConsumed = true
            return@LaunchedEffect
        }
        if (userScrolled) {
            commentLocateConsumed = true
            return@LaunchedEffect
        }
        locatingComment = true
        try {
            val outcome = locateCommentAcrossPages(
                request = request,
                initialComments = comments.toList(),
                initialMaxId = maxId,
                initialMaxIdType = maxIdType,
                initialEnd = commentsEnd,
                currentSort = sort,
                isDeleted = { cid -> App.repo.deletedCommentIds[cid] == true },
                isCancelledByUser = { userScrolled },
                fetchPage = { reqSort, reqMaxId, reqMaxIdType, reqPage ->
                    App.repo.comments(
                        id = effectiveId(),
                        mid = effectiveMid(),
                        sort = reqSort,
                        maxId = reqMaxId,
                        maxIdType = reqMaxIdType,
                        page = reqPage,
                        force = false,
                        mergeTimeReplies = App.settings.mergeTimeCommentReplies,
                    )
                },
                onAppendHotPage = { page, pageEnd ->
                    if (sort == CommentSort.Hot && !userScrolled) {
                        val known = comments.mapTo(HashSet()) { it.id }
                        page.items.forEach { if (known.add(it.id)) comments.add(it) }
                        maxId = page.maxId
                        maxIdType = page.maxIdType
                        commentsEnd = pageEnd
                    }
                },
            )
            commentLocateConsumed = true
            when (outcome) {
                is CommentLocateOutcome.NotFound -> {
                    when (outcome.reason) {
                        CommentLocateMissReason.Deleted -> App.toast("该评论已删除")
                        CommentLocateMissReason.NotFoundOrTooOld,
                        CommentLocateMissReason.Error -> App.toast("未找到对应评论，可能已删除或较早")
                        CommentLocateMissReason.CancelledByUser -> Unit
                    }
                }
                is CommentLocateOutcome.FoundInCurrent,
                is CommentLocateOutcome.FoundInTime -> {
                    val match = when (outcome) {
                        is CommentLocateOutcome.FoundInCurrent -> outcome.match
                        is CommentLocateOutcome.FoundInTime -> {
                            sortSwitchSeq++
                            sortSwitchJob?.cancel()
                            sortSwitchJob = null
                            switchingSort = false
                            sortContentAlpha.snapTo(1f)
                            comments.clear()
                            comments.addAll(outcome.comments)
                            maxId = outcome.maxId
                            maxIdType = outcome.maxIdType
                            nextCommentPage = outcome.nextPage
                            commentsEnd = outcome.end
                            commentError = null
                            sort = CommentSort.Time
                            displayedSort = CommentSort.Time
                            outcome.match
                        }
                    }
                    if (userScrolled) return@LaunchedEffect
                    fun resolveRootVisibility(): CommentLocateVisibility {
                        val snapshotComments = comments.toList()
                        val latestRules = ContentFilters.rules
                        val latestSelfUid = App.repo.session?.uid
                        val isDeleted: (String) -> Boolean = { cid -> App.repo.deletedCommentIds[cid] == true }
                        val latestUnmuted = snapshotComments.filterNot {
                            isDeleted(it.id) || shouldFilterComment(it, latestRules, latestSelfUid)
                        }
                        val latestVisible = filterComments(
                            latestUnmuted,
                            latestCommentFilter,
                            latestPostAuthorUid,
                            includeReplies = true,
                        )
                        return resolveLocatedCommentVisibility(
                            targetCommentId = match.rootComment.id,
                            sourceComments = snapshotComments,
                            visibleComments = latestVisible,
                            filterRules = latestRules,
                            selfUid = latestSelfUid,
                            isDeleted = isDeleted,
                        )
                    }
                    // 直接基于最新列表与过滤状态计算，避免协程持有旧 derivedStateOf 快照误报。
                    val initialVisibility = resolveRootVisibility()
                    if (initialVisibility !is CommentLocateVisibility.Visible) {
                        commentLocateVisibilityToast(initialVisibility, isSubReply = false)?.let(App::toast)
                        return@LaunchedEffect
                    }
                    pendingSectionJump = false
                    pinSectionMinHeight = true
                    commentLocateScrolled = true
                    repeat(2) { withFrameNanos { } }
                    if (userScrolled) return@LaunchedEffect
                    val finalVisibility = resolveRootVisibility()
                    if (finalVisibility !is CommentLocateVisibility.Visible) {
                        commentLocateVisibilityToast(finalVisibility, isSubReply = false)?.let(App::toast)
                        return@LaunchedEffect
                    }
                    val hasArchiveBanner = status != null && (isDeletedArchive || offlineHistoryFallback)
                    val targetItemIdx = detailCommentItemIndex(
                        isSplitLandscape = useSplitLayout,
                        hasArchiveBanner = hasArchiveBanner,
                        hasEditHistory = !isDeletedArchive && (status?.editCount ?: 0) > 0,
                        visibleCommentIndex = finalVisibility.index,
                    )
                    if (abs(activeInteractionListState.firstVisibleItemIndex - targetItemIdx) > 12) {
                        activeInteractionListState.scrollToItem(targetItemIdx, 0)
                    } else {
                        activeInteractionListState.animateScrollToItem(targetItemIdx, 0)
                    }
                    highlightedCommentId = match.rootComment.id
                    if (match.isSubReply) {
                        delay(220)
                        if (!userScrolled) {
                            activeCommentDetailTargetId = request.targetCommentId.trim()
                            activeCommentDetail = match.rootComment
                        }
                        delay(1580)
                    } else {
                        delay(1800)
                    }
                    if (highlightedCommentId == match.rootComment.id) {
                        highlightedCommentId = null
                    }
                }
            }
        } finally {
            locatingComment = false
        }
    }
    val showCommentSkeleton = !isDeletedArchive &&
        comments.isEmpty() &&
        (loadingComments || switchingSort || (status != null && !commentsEnd && commentError == null))
    val commentRevealAlpha = remember(id) { Animatable(if (showCommentSkeleton) 0f else 1f) }
    val commentCrossfading by remember(commentRevealAlpha) {
        derivedStateOf { commentRevealAlpha.value < 0.999f }
    }
    val keepCommentShimmer = showCommentSkeleton || commentCrossfading
    val commentShimmerProgress = if (keepCommentShimmer) rememberCoboShimmerProgress() else null
    val commentShimmerColors = if (keepCommentShimmer) rememberCoboShimmerColors() else null
    LaunchedEffect(id, showCommentSkeleton) {
        if (showCommentSkeleton) {
            if (commentRevealAlpha.value != 0f) commentRevealAlpha.snapTo(0f)
        } else if (commentRevealAlpha.value < 1f) {
            commentRevealAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 240, easing = LinearOutSlowInEasing),
            )
        }
    }

    fun LazyListScope.detailPostItems(targetListState: LazyListState) {
        if (status != null && isDeletedArchive) {
            item(key = "deleted_archive_banner") {
                DeletedArchiveNoticeBanner(
                    title = "已删除",
                    message = "该微博已被删除，当前显示本地保存的历史快照（仅保留文字与图片）",
                    isErrorTone = true,
                    modifier = Modifier.testTag("detail_deleted_banner"),
                )
            }
        } else if (status != null && offlineHistoryFallback) {
            item(key = "offline_archive_banner") {
                DeletedArchiveNoticeBanner(
                    title = "离线快照",
                    message = "当前无法连接微博，正在显示本地保存的历史快照（仅保留文字与图片）",
                    isErrorTone = false,
                    modifier = Modifier.testTag("detail_offline_banner"),
                )
            }
        }

        when {
            status != null -> item(key = "status") {
                StatusCard(
                    status = status!!,
                    onOpen = {},
                    onDeleted = { nav.pop() },
                    onUser = { if (it.id.isNotBlank()) nav.push(Route.Profile(it.id)) },
                    onImage = { pics, i -> nav.push(Route.Images(pics, i)) },
                    onVideo = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                    onLike = {
                        val s = status ?: return@StatusCard
                        scope.launch {
                            App.toggleStatusLike(s)?.let { status = it }
                        }
                    },
                    showActions = false,
                    actionsEnabled = !effectiveReadOnly,
                    onOpenQuoted = { quoted, quotedOrigin ->
                        quotedOrigin.attachToRow(targetListState, "status", topBarBounds)
                        nav.push(Route.Detail(quoted.id, quoted.mid, readOnly), quotedOrigin)
                    },
                    keepFrame = keepCardFrame,
                    foldLongText = false,
                    isDetail = true,
                    allowDeleted = isDeletedArchive,
                    deletedBadge = isDeletedArchive,
                    expandingTruncated = expandingFullText,
                    onExpandTruncated = {
                        val current = status ?: return@StatusCard
                        if (expandingFullText) return@StatusCard
                        expandingFullText = true
                        scope.launch {
                            try {
                                val reloaded = App.repo.expandStatusLongText(current, force = true)
                                val merged = com.cobo.app.data.mergeDetailStatusWithSeeded(reloaded, current)
                                if (merged != null) {
                                    status = merged
                                    persistViewedStatus(merged)
                                    val stillTruncated = merged.foldedTextHtml == null &&
                                        com.cobo.app.data.isServerTruncatedHtml(merged.textHtml)
                                    if (stillTruncated) {
                                        App.toast("暂未获取到完整正文，请稍后重试")
                                    }
                                } else {
                                    App.toast("暂未获取到完整正文，请稍后重试")
                                }
                            } catch (c: CancellationException) {
                                throw c
                            } catch (t: Throwable) {
                                if (isDeletedStatusThrowable(t)) {
                                    switchToDeletedArchive(t.message)
                                } else {
                                    App.toast(t.message ?: "展开全文失败")
                                }
                            } finally {
                                expandingFullText = false
                            }
                        }
                    },
                )
            }

            detailError != null -> item {
                ErrorState(detailError!!) {
                    scope.launch {
                        detailError = null
                        runCatching { App.repo.detail(id, force = true) }
                            .onSuccess { reloaded ->
                                if (reloaded != null) {
                                    status = reloaded
                                    isDeletedArchive = false
                                    persistViewedStatus(reloaded)
                                } else {
                                    detailError = "正文加载失败"
                                }
                            }
                            .onFailure { t ->
                                if (isDeletedStatusThrowable(t)) {
                                    switchToDeletedArchive(t.message)
                                } else {
                                    detailError = t.message ?: "正文加载失败"
                                }
                            }
                    }
                }
            }

            else -> item { LoadingState() }
        }

        if (!isDeletedArchive && (status?.editCount ?: 0) > 0) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("detail_edit_history"),
                    insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    colors = wallpaperCardColors(),
                    onClick = { nav.push(Route.EditHistory(effectiveMid())) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            COUIIcons.Edit,
                            null,
                            Modifier.size(16.dp),
                            tint = scheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "已编辑 ${status!!.editCount} 次",
                            fontSize = 13.sp,
                            color = scheme.onSurface,
                        )
                        Text(
                            " · 查看编辑记录",
                            fontSize = 13.sp,
                            color = scheme.primary,
                        )
                    }
                }
            }
        }
    }

    fun LazyListScope.detailInteractionItems(includeTailFiller: Boolean) {
        if (isDeletedArchive) {
            item(key = "deleted_archive_footer") {
                Text(
                    text = "该微博已被删除，历史快照仅保留文字与图片，不含评论、转发与视频",
                    fontSize = 12.sp,
                    color = scheme.onSurfaceSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                )
            }
            return
        }
        item(key = "section_header") {
            Box(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 32.dp)
                        .padding(
                            start = if (keepCardFrame) 16.dp else FlatCommentInset,
                            end = if (keepCardFrame) 16.dp else FlatCommentInset,
                            top = 6.dp,
                            bottom = 4.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val repostCount = status?.reposts ?: reposts.size
                    val commentCount = status?.comments ?: comments.size
                    CommentFilterDropdownTitle(
                        filter = commentFilter,
                        defaultLabel = detailSectionTabLabel("评论", commentCount),
                        showAuthorOption = !postAuthorUid.isNullOrBlank(),
                        groupKey = "detail_comment_filter_$id",
                        repostOptionLabel = detailSectionTabLabel("转发", repostCount),
                        showingReposts = activeTab == DetailSectionTab.Reposts,
                        onSelectReposts = {
                            preserveSectionPositionBeforeSwitch()
                            activeTab = DetailSectionTab.Reposts
                        },
                        onSelectAllComments = {
                            preserveSectionPositionBeforeSwitch()
                            activeTab = DetailSectionTab.Comments
                            commentFilter = CommentFilterState()
                        },
                        onChange = {
                            preserveSectionPositionBeforeSwitch()
                            activeTab = DetailSectionTab.Comments
                            commentFilter = it
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    AnimatedVisibility(
                        visible = activeTab == DetailSectionTab.Comments,
                        enter = fadeIn(tween(180, easing = LinearOutSlowInEasing)) +
                            scaleIn(tween(180, easing = LinearOutSlowInEasing), initialScale = 0.92f) +
                            expandHorizontally(
                                animationSpec = tween(180, easing = LinearOutSlowInEasing),
                                expandFrom = Alignment.End,
                            ),
                        exit = fadeOut(tween(130, easing = FastOutLinearInEasing)) +
                            scaleOut(tween(130, easing = FastOutLinearInEasing), targetScale = 0.92f) +
                            shrinkHorizontally(
                                animationSpec = tween(130, easing = FastOutLinearInEasing),
                                shrinkTowards = Alignment.End,
                            ),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(8.dp))
                            // COUI's ChipTab is a 32dp, 14sp control that dwarfs a 13sp section label,
                            // so the two orders share one compact track instead.
                            SortSwitch(
                                selected = sort,
                                onSelect = {
                                    preserveSectionPositionBeforeSwitch()
                                    switchSort(it)
                                },
                            )
                        }
                    }
                }
            }
        }

        if (displayedTab == DetailSectionTab.Comments) {
            if (showCommentSkeleton && commentShimmerProgress != null && commentShimmerColors != null) {
                val skeletonModifier = Modifier.graphicsLayer { alpha = sectionTabAlpha.value }
                itemsIndexed(
                    DetailCommentSkeletonSpecs,
                    key = { index, _ -> "comment_skeleton_$index" },
                    contentType = { _, _ -> "comment_skeleton" },
                ) { index, spec ->
                    CommentSkeletonItem(
                        spec = spec,
                        keepFrame = keepCardFrame,
                        shimmerProgress = commentShimmerProgress,
                        shimmerColors = commentShimmerColors,
                        modifier = skeletonModifier.testTag("comment_skeleton_$index"),
                    )
                }
            } else {
                val commentItemModifier = Modifier.graphicsLayer {
                    alpha = sortContentAlpha.value * sectionTabAlpha.value
                }
                itemsIndexed(
                    visibleComments,
                    key = { index, comment -> "${comment.id}#$index" },
                    contentType = { _, _ -> "comment" },
                ) { index, comment ->
                    CommentCard(
                        comment = comment,
                        statusId = id,
                        mid = effectiveMid(),
                        modifier = commentItemModifier,
                        likeTag = Modifier.testTag("comment_like_$index"),
                        replyTag = Modifier.testTag("comment_reply_$index"),
                        readOnly = readOnly,
                        keepFrame = keepCardFrame,
                        highlighted = highlightedCommentId == comment.id,
                        crossfading = commentCrossfading,
                        revealAlpha = { commentRevealAlpha.value },
                        skeletonSpec = DetailCommentSkeletonSpecs.getOrNull(index),
                        shimmerProgress = commentShimmerProgress,
                        shimmerColors = commentShimmerColors,
                        onOpenDetail = {
                            activeCommentDetailTargetId = ""
                            activeCommentDetail = comment
                        },
                        onImage = { pics, index -> nav.push(Route.Images(pics, index)) },
                        onRepost = { repostComment = it },
                        onReport = { nav.push(Route.Web(commentReportUrl(effectiveMid(), it.id), "投诉")) },
                        onUser = { nav.push(Route.Profile(it.id)) },
                    ) {
                        val at = comments.indexOfFirst { it.id == comment.id }
                        if (at < 0) return@CommentCard
                        val current = comments[at]
                        if (App.repo.isCommentLikeInFlight(current.id)) return@CommentCard
                        scope.launch {
                            // 先问再改：确认框弹着的这段时间列表可能刷新过，回来重新找一遍位置。
                            if (!App.confirmLike(current.liked)) return@launch
                            if (App.repo.isCommentLikeInFlight(current.id)) return@launch
                            val now = comments.indexOfFirst { it.id == current.id }
                            if (now < 0) return@launch
                            comments[now] = current.copy(
                                liked = !current.liked,
                                likes = (current.likes + if (current.liked) -1 else 1).coerceAtLeast(0),
                            )
                            // Comment likes have their own endpoints; api/attitudes/* is statuses only.
                            runCatching { App.repo.likeComment(current.id, current.liked) }
                                .onFailure {
                                    val back = comments.indexOfFirst { it.id == current.id }
                                    if (back >= 0) comments[back] = current
                                    if (!App.requestRiskVerify(it, "点赞")) {
                                        App.toast(it.message ?: "操作失败")
                                    }
                                }
                        }
                    }
                }
            }

            item(key = "section_footer") {
                val trailingSkeletonSpecs = if (!showCommentSkeleton &&
                    commentCrossfading &&
                    commentShimmerProgress != null &&
                    commentShimmerColors != null &&
                    visibleComments.size < DetailCommentSkeletonSpecs.size
                ) {
                    DetailCommentSkeletonSpecs.drop(visibleComments.size)
                } else {
                    emptyList()
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = sortContentAlpha.value * sectionTabAlpha.value },
                ) {
                    if (trailingSkeletonSpecs.isNotEmpty() && commentShimmerProgress != null && commentShimmerColors != null) {
                        CommentSkeletonFadeOutStack(
                            specs = trailingSkeletonSpecs,
                            keepFrame = keepCardFrame,
                            shimmerProgress = commentShimmerProgress,
                            shimmerColors = commentShimmerColors,
                            itemSpacing = 8.dp,
                            alphaProvider = { 1f - commentRevealAlpha.value },
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .graphicsLayer {
                                alpha = if (showCommentSkeleton) 1f else commentRevealAlpha.value
                            },
                    ) {
                        when {
                            // An order switch keeps the old rows visible and reports progress in the
                            // header, so it must not also drop a spinner under the list.
                            showCommentSkeleton -> Unit
                            switchingSort -> Unit
                            loadingComments -> LoadingState()
                            commentError != null -> ErrorState(commentError!!) {
                                scope.launch { loadComments(true, force = true) }
                            }
                            commentFilter.isActive && unmutedComments.isNotEmpty() && visibleComments.isEmpty() -> Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = commentFilterEmptyMessage(commentFilter),
                                    fontSize = 13.sp,
                                    color = scheme.onSurfaceSecondary,
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    if (!commentsEnd) {
                                        TextButton(
                                            text = "加载更多",
                                            onClick = { scope.launch { loadComments(false, force = false) } },
                                        )
                                    }
                                    TextButton(
                                        text = "显示全部评论",
                                        onClick = {
                                            preserveSectionPositionBeforeSwitch()
                                            commentFilter = CommentFilterState()
                                        },
                                    )
                                }
                            }
                            commentsEnd -> Text(
                                if (comments.isNotEmpty() && unmutedComments.isEmpty()) "当前评论已被屏蔽规则隐藏" else "没有更多评论",
                                fontSize = 12.sp,
                                color = scheme.onSurfaceSecondary,
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                            )
                            comments.isNotEmpty() && unmutedComments.isEmpty() -> Text(
                                "当前评论已被屏蔽规则隐藏",
                                fontSize = 12.sp,
                                color = scheme.onSurfaceSecondary,
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                            )
                        }
                    }
                }
            }
        } else {
            val repostItemModifier = if (sectionTabAlpha.value < 0.999f) {
                Modifier.graphicsLayer { alpha = sectionTabAlpha.value }
            } else {
                Modifier
            }
            itemsIndexed(
                visibleReposts,
                key = { index, repost -> "repost_${repost.id}#$index" },
                contentType = { _, _ -> "repost" },
            ) { _, repost ->
                RepostRowCard(
                    repost = repost,
                    keepFrame = keepCardFrame,
                    modifier = repostItemModifier,
                    onUser = { nav.push(Route.Profile(it.id)) },
                    onOpen = {
                        nav.push(Route.Detail(repost.id, repost.mid, readOnly))
                    },
                )
            }

            item(key = "section_footer") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = sectionTabAlpha.value },
                ) {
                    when {
                        loadingReposts -> LoadingState()
                        repostError != null -> ErrorState(repostError!!) {
                            scope.launch { loadReposts(true, force = true) }
                        }
                        repostsEnd -> Text(
                            when {
                                reposts.isEmpty() -> "暂无转发"
                                visibleReposts.isEmpty() -> "当前转发已被屏蔽规则隐藏"
                                else -> "没有更多转发"
                            },
                            fontSize = 12.sp,
                            color = scheme.onSurfaceSecondary,
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                        )
                        reposts.isNotEmpty() && visibleReposts.isEmpty() -> Text(
                            "当前转发已被屏蔽规则隐藏",
                            fontSize = 12.sp,
                            color = scheme.onSurfaceSecondary,
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                        )
                    }
                }
            }
        }

        if (includeTailFiller) {
            val usableViewportPx = (lazyViewportHeightPx - fillerTopPadPx).coerceAtLeast(0)
            val activeItemCount = when {
                displayedTab != DetailSectionTab.Comments -> visibleReposts.size
                showCommentSkeleton -> DetailCommentSkeletonSpecs.size
                else -> visibleComments.size
            }
            val fillerPx = computeDetailSectionFillerHeightPx(
                usableViewportPx = usableViewportPx,
                activeItemCount = activeItemCount,
                preservePosition = pinSectionMinHeight,
                headerAndFooterPx = fillerHeaderAndFooterPx,
                minItemHeightPx = fillerMinItemHeightPx,
            )
            if (fillerPx > 0) {
                val fillerDp = with(layoutDensity) { fillerPx.toDp() }
                item(key = "section_tail_filler") {
                    Spacer(Modifier.height(fillerDp))
                }
            }
        }
    }

    // 进场期间由根部 ExitSnapshotHost 冻结单帧快照，无需切换 liveBackdropEnabled，
    // 避免展开结束瞬间底部悬浮工具栏从纯色跳变到玻璃材质闪一下。
    val liveBackdropEnabled = blurEffectsEnabled()
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .nestedScroll(detailBarScroll.connection)
                .layerBackdropIf(liveBackdropEnabled, backdrop)
                .background(pageSurfaceColor())
        ) {
            WallpaperBackdropLayer()
            CompositionLocalProvider(LocalBackdrop provides if (liveBackdropEnabled) backdrop else null) {
                if (useSplitLayout) {
                    val safePadding = rememberHorizontalSafePadding()
                    val layoutDirection = LocalLayoutDirection.current
                    val divGap = activeDivisionGap
                    val leftWeight = if (divGap != null) {
                        val totalW = (LocalScreenConfig.current.screenWidth.value).coerceAtLeast(1f)
                        (divGap.first / totalW).coerceIn(0.32f, 0.68f)
                    } else {
                        0.47f
                    }
                    val rightWeight = if (divGap != null) (1f - leftWeight).coerceAtLeast(0.25f) else 0.53f
                    Row(Modifier.fillMaxSize().testTag("detail_split_layout")) {
                        LazyColumn(
                            state = postListState,
                            modifier = Modifier
                                .weight(leftWeight)
                                .fillMaxHeight()
                                .scrollEndHaptic()
                                .testTag("detail_left_post_pane"),
                            contentPadding = PaddingValues(
                                start = 12.dp + safePadding.calculateLeftPadding(layoutDirection),
                                top = topBarHeight + 8.dp,
                                end = if (divGap != null) 8.dp else if (keepCardFrame) 6.dp else 10.dp,
                                bottom = bottomBarHeight + 16.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            detailPostItems(postListState)
                        }
                        if (divGap != null) {
                            Spacer(Modifier.width((divGap.second - divGap.first).coerceAtLeast(8f).dp))
                        } else if (!keepCardFrame) {
                            Box(
                                Modifier
                                    .padding(top = topBarHeight + 8.dp, bottom = bottomBarHeight + 16.dp)
                                    .width(0.5.dp)
                                    .fillMaxHeight()
                                    .background(scheme.dividerLine),
                            )
                        }
                        LazyColumn(
                            state = splitInteractionListState,
                            modifier = Modifier
                                .weight(rightWeight)
                                .fillMaxHeight()
                                .onSizeChanged { lazyViewportHeightPx = it.height }
                                .scrollEndHaptic()
                                .testTag("detail_right_interaction_pane"),
                            contentPadding = PaddingValues(
                                start = if (divGap != null) 8.dp else if (keepCardFrame) 6.dp else 10.dp,
                                top = topBarHeight + 8.dp,
                                end = 12.dp + safePadding.calculateRightPadding(layoutDirection),
                                bottom = bottomBarHeight + 16.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            detailInteractionItems(includeTailFiller = false)
                        }
                    }
                } else {
                    val safePadding = rememberHorizontalSafePadding()
                    val layoutDirection = LocalLayoutDirection.current
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { lazyViewportHeightPx = it.height }
                            .scrollEndHaptic(),
                        contentPadding = PaddingValues(
                            start = 12.dp + safePadding.calculateLeftPadding(layoutDirection),
                            top = topBarHeight + 8.dp,
                            end = 12.dp + safePadding.calculateRightPadding(layoutDirection),
                            bottom = bottomBarHeight + 16.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        detailPostItems(listState)
                        detailInteractionItems(includeTailFiller = true)
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (liveBackdropEnabled) backdrop else null,
            // 内容铺到状态栏下面，顶栏玻璃才有东西可采样（COUI 17 规范要求 edgeToEdge）。
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                // 玻璃比顶栏往下多画 24dp 做渐隐，而正文卡片只在顶栏下留 8dp：常亮的话静止时卡片顶端
                // 就被糊住。改成 COUI 原生的随滚动出现 —— 在顶部时透明，内容滚进顶栏底下 30dp 内淡入；
                // 模糊关掉时是同一条淡入曲线，只是淡进来的是实色而不是虚化。
                val density = LocalDensity.current
                val detailBarScrollFraction by remember(activeInteractionListState, postListState, useSplitLayout, density) {
                    derivedStateOf {
                        val rightScrolled = if (activeInteractionListState.firstVisibleItemIndex > 0) Float.MAX_VALUE
                        else activeInteractionListState.firstVisibleItemScrollOffset.toFloat()
                        val leftScrolled = if (!useSplitLayout) 0f
                        else if (postListState.firstVisibleItemIndex > 0) Float.MAX_VALUE
                        else postListState.firstVisibleItemScrollOffset.toFloat()
                        val raw = AppBarBlurOverlayDefaults.scrollAlpha(maxOf(rightScrolled, leftScrolled), density)
                            .coerceIn(0f, 1f)
                        (raw * 32f).roundToInt() / 32f
                    }
                }
                val reloadDetailAction: () -> Unit = {
                    scope.launch {
                        val previous = status
                        try {
                            val reloaded = App.repo.detail(id, force = true)
                            if (reloaded != null) {
                                val merged = com.cobo.app.data.mergeDetailStatusWithSeeded(reloaded, previous) ?: reloaded
                                status = merged
                                isDeletedArchive = false
                                offlineHistoryFallback = false
                                persistViewedStatus(merged)
                                if (activeTab == DetailSectionTab.Comments) {
                                    loadComments(true, force = true)
                                } else {
                                    loadReposts(true, force = true)
                                }
                            }
                        } catch (c: CancellationException) {
                            throw c
                        } catch (t: Throwable) {
                            if (isDeletedStatusThrowable(t)) {
                                switchToDeletedArchive(t.message)
                                App.toast("该微博已被删除")
                            } else {
                                App.toast(t.message ?: "刷新失败")
                            }
                        }
                    }
                }
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageContainerColor(),
                    scrollFraction = { detailBarScrollFraction },
                ) {
                    if (expandedInlineHeader != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .reportTopBarBottom(topBarBounds)
                                .padding(
                                    top = expandedInlineHeader.topPadding,
                                    start = expandedInlineHeader.leftClearance + 12.dp,
                                    end = expandedInlineHeader.rightClearance + 4.dp,
                                )
                                .height(expandedInlineHeader.rowHeight),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            BackIconButton { nav.pop() }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "微博正文",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                            )
                            if (!verticalRailActive) {
                                HighlightedIconButton(
                                    onClick = reloadDetailAction,
                                    modifier = Modifier.couiTopAppBarActionItem(),
                                ) {
                                    Icon(COUIIcons.Refresh, "刷新", Modifier.size(22.dp))
                                }
                            }
                        }
                    } else {
                        val detailCamCenterY = LocalVerticalRailCameraCenterY.current
                        val detailStatusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                        SmallTopAppBar(
                            title = "微博正文",
                            modifier = Modifier
                                .reportTopBarBottom(topBarBounds)
                                .then(
                                    if (verticalRailActive) {
                                        val topPad = if (detailCamCenterY != null) {
                                            (detailCamCenterY - detailStatusTopDp - TopAppBarDefaults.SmallTopAppBarCenterHeight / 2f).coerceAtLeast(0.dp)
                                        } else {
                                            12.dp
                                        }
                                        Modifier.padding(top = topPad)
                                    } else {
                                        Modifier
                                    },
                                ),
                            color = Color.Transparent,
                            showDivider = false,
                            gradientGlass = false,
                            navigationIcon = {
                                if (!verticalRailActive) {
                                    BackIconButton { nav.pop() }
                                }
                            },
                            actions = {
                                if (!verticalRailActive) {
                                    HighlightedIconButton(
                                        onClick = reloadDetailAction,
                                        modifier = Modifier.couiTopAppBarActionItem(),
                                    ) {
                                        Icon(COUIIcons.Refresh, "刷新", Modifier.size(24.dp))
                                    }
                                }
                            },
                        )
                    }
                }
            }
            PinnedBarDensity {
                val current = status
                val currentLocalFavorited = current?.let { App.repo.isFavorited(it) } == true
                val currentInReadLater = current?.let { ReadLater.contains(it.id) } == true
                val currentCloudFavorited = current?.let { App.repo.isCloudFavorited(it.id, it.favorited) } == true
                var favoriteMenuExpanded by remember(current?.id) { mutableStateOf(false) }
                val anySaved = currentLocalFavorited || currentCloudFavorited || currentInReadLater
                val favButtonIcon = when {
                    currentLocalFavorited || currentCloudFavorited -> CoboIcons.StarFill
                    currentInReadLater -> CoboIcons.BookmarkFill
                    else -> CoboIcons.Star
                }
                val railOwnerKey = "detail_$id"
                val railOwnerToken = remember(id) { Any() }
                val reloadForRail: () -> Unit = {
                    scope.launch {
                        val previous = status
                        try {
                            val reloaded = App.repo.detail(id, force = true)
                            if (reloaded != null) {
                                val merged = com.cobo.app.data.mergeDetailStatusWithSeeded(reloaded, previous) ?: reloaded
                                status = merged
                                isDeletedArchive = false
                                offlineHistoryFallback = false
                                persistViewedStatus(merged)
                                if (activeTab == DetailSectionTab.Comments) {
                                    loadComments(true, force = true)
                                } else {
                                    loadReposts(true, force = true)
                                }
                            }
                        } catch (c: CancellationException) {
                            throw c
                        } catch (t: Throwable) {
                            if (isDeletedStatusThrowable(t)) {
                                switchToDeletedArchive(t.message)
                                App.toast("该微博已被删除")
                            } else {
                                App.toast(t.message ?: "刷新失败")
                            }
                        }
                    }
                }
                if (verticalRailActive && railController != null && detailIsTopRoute) {
                    val railContent = VerticalRailContent(
                        ownerKey = railOwnerKey,
                        // 按 iOS 27.1+ 官方垂直栏层级：三合一信号环正下方放返回键，右下放刷新 + 互动胶囊。
                        topButtons = listOf(
                            VerticalRailButton(
                                icon = COUIIcons.Back,
                                contentDescription = "返回",
                                slotKey = "back",
                                onClick = { nav.pop() },
                            ),
                        ),
                        bottomButtons = listOf(
                            VerticalRailButton(
                                icon = COUIIcons.Refresh,
                                contentDescription = "刷新",
                                slotKey = "end",
                                onClick = reloadForRail,
                            ),
                        ),
                        actionPill = listOf(
                            VerticalRailButton(
                                icon = CoboIcons.Repost,
                                contentDescription = "转发",
                                label = fmtCount(current?.reposts ?: 0),
                                enabled = current != null && !effectiveReadOnly,
                                onClick = {
                                    repostDialog = true
                                    AnywhereEngine.onButtonClick(
                                        AnywhereButtonTarget.RepostStatus,
                                        AnywhereContext(status = current, uid = current?.user?.id, userName = current?.user?.name),
                                    )
                                },
                            ),
                            VerticalRailButton(
                                icon = CoboIcons.Comment,
                                contentDescription = "评论",
                                label = fmtCount(current?.comments ?: 0),
                                enabled = !effectiveReadOnly,
                                onClick = {
                                    commentDialog = true
                                    AnywhereEngine.onButtonClick(
                                        AnywhereButtonTarget.CommentStatus,
                                        AnywhereContext(status = current, uid = current?.user?.id, userName = current?.user?.name),
                                    )
                                },
                            ),
                            VerticalRailButton(
                                icon = favButtonIcon,
                                contentDescription = if (anySaved) "已收藏" else "收藏",
                                label = if (anySaved) "已藏" else "收藏",
                                active = anySaved,
                                enabled = current != null,
                                onBoundsChanged = { railFavoriteBounds = it },
                                onClick = {
                                    if (current != null) {
                                        val opening = !railFavoriteMenuExpanded
                                        railFavoriteMenuExpanded = opening
                                        if (opening) {
                                            AnywhereEngine.onButtonClick(
                                                AnywhereButtonTarget.FavoriteStatus,
                                                AnywhereContext(status = current, uid = current.user?.id, userName = current.user?.name),
                                            )
                                        }
                                    }
                                },
                            ),
                            VerticalRailButton(
                                icon = if (current?.liked == true) CoboIcons.HeartFill else CoboIcons.Heart,
                                contentDescription = if (current?.liked == true) "取消赞" else "点赞",
                                label = fmtCount(current?.attitudes ?: 0),
                                active = current?.liked == true,
                                tint = if (current?.liked == true) scheme.error else Color.Unspecified,
                                enabled = !effectiveReadOnly,
                                onClick = {
                                    val s = status ?: return@VerticalRailButton
                                    haptic.performToggleFeedback(!s.liked)
                                    scope.launch {
                                        App.toggleStatusLike(s)?.let { status = it }
                                    }
                                },
                            ),
                        ),
                    )
                    SideEffect { railController.publish(railContent, railOwnerToken) }
                    DisposableEffect(railController, railOwnerKey, railOwnerToken) {
                        onDispose { railController.clear(railOwnerKey, railOwnerToken) }
                    }
                }
                var favPopupMounted by remember(id) { mutableStateOf(false) }
                if (railFavoriteMenuExpanded) favPopupMounted = true
                PublishRailAnchoredPopup(
                    ownerKey = "detail_rail_fav_popup_$id",
                    buttonBounds = railFavoriteBounds,
                    active = verticalRailActive && current != null && favPopupMounted,
                ) {
                    val s = current ?: return@PublishRailAnchoredPopup
                    OverlayListPopup(
                        show = railFavoriteMenuExpanded,
                        popupPositionProvider = remember { verticalRailPopupPositionProvider { railFavoriteBounds } },
                        alignment = PopupPositionProvider.Align.BottomEnd,
                        onDismissRequest = { railFavoriteMenuExpanded = false },
                        onDismissFinished = { if (!railFavoriteMenuExpanded) favPopupMounted = false },
                    ) {
                        val dismiss = LocalDismissState.current
                        val menuScheme = COUITheme.colorScheme
                        val showCloudFav = !effectiveReadOnly && !App.repo.guest
                        val optionSize = 2 + if (showCloudFav) 1 else 0
                        var idx = 0
                        ListPopupColumn {
                            val localIcon = if (currentLocalFavorited) CoboIcons.StarFill else CoboIcons.Star
                            val localTint = if (currentLocalFavorited) menuScheme.primary else menuScheme.onSurfaceContainer
                            DropdownImpl(
                                item = DropdownItem(
                                    text = if (currentLocalFavorited) "取消本地收藏" else "本地收藏",
                                    icon = { iconModifier ->
                                        Box(iconModifier, contentAlignment = Alignment.Center) {
                                            Icon(localIcon, null, Modifier.size(18.dp), tint = localTint)
                                        }
                                    },
                                ),
                                optionSize = optionSize,
                                isSelected = false,
                                index = idx++,
                                dropdownColors = if (currentLocalFavorited) DropdownDefaults.dropdownColors(contentColor = menuScheme.primary) else DropdownDefaults.dropdownColors(),
                                groupKey = "detail_rail_fav_${s.id}",
                                onSelectedIndexChange = {
                                    dismiss?.invoke()
                                    railFavoriteMenuExpanded = false
                                    val added = App.repo.toggleLocalFavorite(s)
                                    haptic.performToggleFeedback(added)
                                    App.toast(if (added) "已本地收藏" else "已取消本地收藏")
                                },
                            )
                            if (showCloudFav) {
                                val cloudIcon = if (currentCloudFavorited) CoboIcons.StarFill else CoboIcons.Star
                                val cloudTint = if (currentCloudFavorited) menuScheme.primary else menuScheme.onSurfaceContainer
                                DropdownImpl(
                                    item = DropdownItem(
                                        text = if (currentCloudFavorited) "取消微博收藏" else "微博收藏",
                                        icon = { iconModifier ->
                                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                                Icon(cloudIcon, null, Modifier.size(18.dp), tint = cloudTint)
                                            }
                                        },
                                    ),
                                    optionSize = optionSize,
                                    isSelected = false,
                                    index = idx++,
                                    dropdownColors = if (currentCloudFavorited) DropdownDefaults.dropdownColors(contentColor = menuScheme.primary) else DropdownDefaults.dropdownColors(),
                                    groupKey = "detail_rail_fav_${s.id}",
                                    onSelectedIndexChange = {
                                        dismiss?.invoke()
                                        railFavoriteMenuExpanded = false
                                        val beforeCloudFav = currentCloudFavorited
                                        haptic.performToggleFeedback(!beforeCloudFav)
                                        scope.launch {
                                            runCatching { App.repo.favorite(s.id, beforeCloudFav) }
                                                .onSuccess {
                                                    val next = !beforeCloudFav
                                                    status = s.copy(favorited = next)
                                                    App.toast(if (next) "已收藏到微博账号" else "已取消微博账号收藏")
                                                }
                                                .onFailure { App.toast(it.message ?: "操作失败") }
                                        }
                                    },
                                )
                            }
                            val readLaterIcon = if (currentInReadLater) CoboIcons.BookmarkFill else CoboIcons.Bookmark
                            val readLaterTint = if (currentInReadLater) menuScheme.primary else menuScheme.onSurfaceContainer
                            DropdownImpl(
                                item = DropdownItem(
                                    text = if (currentInReadLater) "移出稍后再看" else "稍后再看",
                                    icon = { iconModifier ->
                                        Box(iconModifier, contentAlignment = Alignment.Center) {
                                            Icon(readLaterIcon, null, Modifier.size(18.dp), tint = readLaterTint)
                                        }
                                    },
                                ),
                                optionSize = optionSize,
                                isSelected = false,
                                index = idx,
                                dropdownColors = if (currentInReadLater) DropdownDefaults.dropdownColors(contentColor = menuScheme.primary) else DropdownDefaults.dropdownColors(),
                                groupKey = "detail_rail_fav_${s.id}",
                                onSelectedIndexChange = {
                                    dismiss?.invoke()
                                    railFavoriteMenuExpanded = false
                                    val added = ReadLater.toggle(s)
                                    haptic.performToggleFeedback(added)
                                    App.toast(if (added) "已加入稍后再看" else "已移出稍后再看")
                                },
                            )
                        }
                    }
                }
                if (!verticalRailActive) {
                var toolbarHeightPx by remember { mutableIntStateOf(0) }
                val toolbarExtraClearancePx = with(LocalDensity.current) { 24.dp.toPx() }
                    DetailFloatingToolbar(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { toolbarHeightPx = it.height }
                            .graphicsLayer {
                                val hp = detailHideProgress.value.coerceIn(0f, 1f)
                                val travel = if (toolbarHeightPx > 0) toolbarHeightPx.toFloat() else toolbarExtraClearancePx * 5f
                                translationY = hp * (travel + toolbarExtraClearancePx)
                                alpha = (1f - hp * 1.25f).coerceIn(0f, 1f)
                            }
                            .drawWithContent {
                                // 保持 MetaBallSurface 图层常驻不拆建，仅在完全滑出透明时跳过绘制（C1, C2）。
                                if (detailHideProgress.value < 0.8f) drawContent()
                            }
                            .padding(bottom = BottomFloatingNavigationBarDefaults.navigationBarPadding())
                            .then(if (detailBarHidden) Modifier.clearAndSetSemantics {} else Modifier),
                        barrierEnabled = !detailBarHidden,
                        backdropEnabled = true,
                    ) {
                    DetailFloatingToolbarItem(
                        icon = CoboIcons.Repost,
                        count = fmtCount(current?.reposts ?: 0),
                        contentDescription = "转发",
                        onClick = {
                            repostDialog = true
                            AnywhereEngine.onButtonClick(
                                AnywhereButtonTarget.RepostStatus,
                                AnywhereContext(status = current, uid = current?.user?.id, userName = current?.user?.name),
                            )
                        },
                        modifier = Modifier.testTag("detail_repost"),
                        enabled = current != null && !effectiveReadOnly && !detailBarHidden,
                    )
                    DetailFloatingToolbarItem(
                        icon = CoboIcons.Comment,
                        count = fmtCount(current?.comments ?: 0),
                        contentDescription = "评论",
                        onClick = {
                            commentDialog = true
                            AnywhereEngine.onButtonClick(
                                AnywhereButtonTarget.CommentStatus,
                                AnywhereContext(status = current, uid = current?.user?.id, userName = current?.user?.name),
                            )
                        },
                        modifier = Modifier.testTag("detail_comment"),
                        enabled = !effectiveReadOnly && !detailBarHidden,
                    )
                    Box {
                        DetailFloatingToolbarItem(
                            icon = favButtonIcon,
                            count = "",
                            contentDescription = if (anySaved) "已收藏" else "收藏",
                            onClick = {
                                if (current != null) {
                                    favoriteMenuExpanded = true
                                    AnywhereEngine.onButtonClick(
                                        AnywhereButtonTarget.FavoriteStatus,
                                        AnywhereContext(status = current, uid = current.user?.id, userName = current.user?.name),
                                    )
                                }
                            },
                            modifier = Modifier.testTag("detail_favorite"),
                            active = anySaved,
                            enabled = current != null && !detailBarHidden,
                        )
                        OverlayListPopup(
                            show = favoriteMenuExpanded && current != null,
                            popupPositionProvider = remember { detailFavoritePopupPositionProvider() },
                            onDismissRequest = { favoriteMenuExpanded = false },
                        ) {
                            val s = current ?: return@OverlayListPopup
                            val dismiss = LocalDismissState.current
                            val menuScheme = COUITheme.colorScheme
                            val showCloudFav = !effectiveReadOnly && !App.repo.guest
                            val optionSize = 2 + if (showCloudFav) 1 else 0
                            var idx = 0
                            ListPopupColumn {
                                val localIcon = if (currentLocalFavorited) CoboIcons.StarFill else CoboIcons.Star
                                val localTint = if (currentLocalFavorited) menuScheme.primary else menuScheme.onSurfaceContainer
                                val localColors = if (currentLocalFavorited) {
                                    DropdownDefaults.dropdownColors(contentColor = menuScheme.primary)
                                } else {
                                    DropdownDefaults.dropdownColors()
                                }
                                DropdownImpl(
                                    item = DropdownItem(
                                        text = if (currentLocalFavorited) "取消本地收藏" else "收藏到本地",
                                        icon = { iconModifier ->
                                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                                Icon(localIcon, null, Modifier.size(18.dp), tint = localTint)
                                            }
                                        },
                                    ),
                                    optionSize = optionSize,
                                    isSelected = false,
                                    index = idx++,
                                    dropdownColors = localColors,
                                    groupKey = "detail_favorite_${s.id}",
                                    onSelectedIndexChange = {
                                        dismiss?.invoke()
                                        favoriteMenuExpanded = false
                                        val next = App.repo.toggleLocalFavorite(s)
                                        haptic.performToggleFeedback(next)
                                        status = s
                                        App.toast(if (next) "已收藏到本地" else "已取消本地收藏")
                                    },
                                )
                                if (showCloudFav) {
                                    val cloudIcon = if (currentCloudFavorited) CoboIcons.CloudFill else CoboIcons.Cloud
                                    val cloudTint = if (currentCloudFavorited) menuScheme.primary else menuScheme.onSurfaceContainer
                                    val cloudColors = if (currentCloudFavorited) {
                                        DropdownDefaults.dropdownColors(contentColor = menuScheme.primary)
                                    } else {
                                        DropdownDefaults.dropdownColors()
                                    }
                                    DropdownImpl(
                                        item = DropdownItem(
                                            text = if (currentCloudFavorited) "取消微博账号收藏" else "收藏到微博账号",
                                            icon = { iconModifier ->
                                                Box(iconModifier, contentAlignment = Alignment.Center) {
                                                    Icon(cloudIcon, null, Modifier.size(18.dp), tint = cloudTint)
                                                }
                                            },
                                        ),
                                        optionSize = optionSize,
                                        isSelected = false,
                                        index = idx++,
                                        dropdownColors = cloudColors,
                                        groupKey = "detail_favorite_${s.id}",
                                        onSelectedIndexChange = {
                                            dismiss?.invoke()
                                            favoriteMenuExpanded = false
                                            val beforeCloudFav = currentCloudFavorited
                                            haptic.performToggleFeedback(!beforeCloudFav)
                                            scope.launch {
                                                runCatching { App.repo.favorite(s.id, beforeCloudFav) }
                                                    .onSuccess {
                                                        val next = !beforeCloudFav
                                                        status = s.copy(favorited = next)
                                                        App.toast(if (next) "已收藏到微博账号" else "已取消微博账号收藏")
                                                    }
                                                    .onFailure { App.toast(it.message ?: "操作失败") }
                                            }
                                        },
                                    )
                                }
                                val readLaterIcon = if (currentInReadLater) CoboIcons.BookmarkFill else CoboIcons.Bookmark
                                val readLaterTint = if (currentInReadLater) menuScheme.primary else menuScheme.onSurfaceContainer
                                val readLaterColors = if (currentInReadLater) {
                                    DropdownDefaults.dropdownColors(contentColor = menuScheme.primary)
                                } else {
                                    DropdownDefaults.dropdownColors()
                                }
                                DropdownImpl(
                                    item = DropdownItem(
                                        text = if (currentInReadLater) "移出稍后再看" else "稍后再看",
                                        icon = { iconModifier ->
                                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                                Icon(readLaterIcon, null, Modifier.size(18.dp), tint = readLaterTint)
                                            }
                                        },
                                    ),
                                    optionSize = optionSize,
                                    isSelected = false,
                                    index = idx,
                                    dropdownColors = readLaterColors,
                                    groupKey = "detail_favorite_${s.id}",
                                    onSelectedIndexChange = {
                                        dismiss?.invoke()
                                        favoriteMenuExpanded = false
                                        val added = ReadLater.toggle(s)
                                        haptic.performToggleFeedback(added)
                                        App.toast(if (added) "已加入稍后再看" else "已移出稍后再看")
                                    },
                                )
                            }
                        }
                    }
                    DetailLikeToolbarItem(
                        liked = current?.liked == true,
                        attitudes = current?.attitudes ?: 0,
                        enabled = !effectiveReadOnly && !detailBarHidden,
                        onClick = {
                            val s = status ?: return@DetailLikeToolbarItem
                            haptic.performToggleFeedback(!s.liked)
                            scope.launch {
                                App.toggleStatusLike(s)?.let { status = it }
                            }
                        },
                    )
                }
                }
            }
        }

        CommentDetailOverlay(
            root = activeCommentDetail,
            statusId = effectiveId(),
            mid = effectiveMid(),
            postAuthorUid = status?.user?.id,
            readOnly = readOnly,
            keepFrame = keepCardFrame,
            targetReplyId = activeCommentDetailTargetId,
            onTargetReplyConsumed = { activeCommentDetailTargetId = "" },
            onImage = { pics, idx -> nav.push(Route.Images(pics, idx)) },
            onRepost = { repostComment = it },
            onReport = { nav.push(Route.Web(commentReportUrl(effectiveMid(), it.id), "投诉")) },
            onUser = { nav.push(Route.Profile(it.id)) },
            onSyncComment = { updated ->
                val idx = comments.indexOfFirst { it.id == updated.id }
                if (idx >= 0) comments[idx] = updated
                if (activeCommentDetail?.id == updated.id) activeCommentDetail = updated
            },
            onClose = {
                activeCommentDetail = null
                activeCommentDetailTargetId = ""
            },
        )
    }

    if (repostDialog || repostComment != null || commentDialog) {
        CompositionLocalProvider(LocalBackdrop provides if (blurEffectsEnabled()) backdrop else null) {
            if (repostDialog || repostComment != null) {
                val quoting = repostComment
                val repostPreviewText = buildRepostInitialText(status, quoting)
                val initialRepostText = if (App.settings.hideRepostPreview) "" else repostPreviewText
                val initialRepostCursor = if (initialRepostText.isNotEmpty()) 0 else initialRepostText.length
                var alsoComment by remember(quoting?.id) { mutableStateOf(false) }
                ComposerBottomSheet(
                    title = "转发",
                    hint = "说点什么",
                    submitText = "转发",
                    allowEmpty = true,
                    // 转发他人转发或评论时预填 `//@` 链条，光标落在最前面方便在左侧输入自己的转发语 (C5)。
                    initialText = initialRepostText,
                    initialCursor = initialRepostCursor,
                    maxLength = maxOf(500, initialRepostText.length + 200),
                    showVisibility = true,
                    maxImages = 1,
                    secondaryOptionLabel = "同时评论",
                    secondaryOptionChecked = alsoComment,
                    onSecondaryOptionChange = { alsoComment = it },
                    onDismiss = {
                        repostDialog = false
                        repostComment = null
                    },
                    onSubmit = { text, images, visibility ->
                        try {
                            val picIds = images.map { App.repo.uploadImage(it, forPublish = true) }
                            val repostText = if (App.settings.hideRepostPreview) {
                                text + repostPreviewText
                            } else {
                                text
                            }
                            App.repo.repost(
                                id = effectiveId(),
                                mid = effectiveMid(),
                                text = repostText,
                                visible = visibility.code,
                                picIds = picIds,
                                listId = visibility.listId,
                                isComment = alsoComment,
                            )
                            App.toast("转发成功")
                            if (activeTab == DetailSectionTab.Reposts) {
                                loadReposts(true, force = true)
                            } else {
                                repostsInitialized = false
                            }
                            if (alsoComment) {
                                loadComments(true, force = true)
                            }
                            true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            if (!App.requestRiskVerify(t, "转发")) {
                                App.toast(t.message ?: "转发失败")
                            }
                            false
                        }
                    },
                )
            }
            if (commentDialog) {
                var alsoRepost by remember(id) { mutableStateOf(false) }
                ComposerBottomSheet(
                    title = "评论",
                    hint = "写评论",
                    submitText = "发布",
                    maxImages = 1,
                    secondaryOptionLabel = "同时转发",
                    secondaryOptionChecked = alsoRepost,
                    onSecondaryOptionChange = { alsoRepost = it },
                    onDismiss = { commentDialog = false },
                    onSubmit = { text, images, _ ->
                        try {
                            val picIds = images.map { App.repo.uploadImage(it, forPublish = alsoRepost) }
                            val created = App.repo.createComment(id, effectiveMid(), text, picIds, alsoRepost = alsoRepost)
                            App.toast("评论成功")
                            insertPostedCommentToTop(created)
                            if (alsoRepost) {
                                if (activeTab == DetailSectionTab.Reposts) {
                                    loadReposts(true, force = true)
                                } else {
                                    repostsInitialized = false
                                }
                            }
                            true
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            if (!App.requestRiskVerify(t, "评论")) {
                                App.toast(t.message ?: "评论失败")
                            }
                            false
                        }
                    },
                )
            }
        }
    }
}

/** 选中当前互动区对应的滚动状态，避免横屏分栏与单列竖屏共用同一锚点导致退出横屏后列表错位下跳。 */
internal fun selectDetailInteractionListState(
    useSplitLayout: Boolean,
    singleColumnListState: LazyListState,
    splitInteractionListState: LazyListState,
): LazyListState = if (useSplitLayout) splitInteractionListState else singleColumnListState

/** 去掉外框后补在列表 12dp 内边距上的横向留白，合计 16dp，与顶栏按钮外框对齐。 */
internal val FlatCommentInset = 4.dp

/** 将新发出的评论立即插入评论列表首行，若已存在同 id 条目则先去重。 */
internal fun prependPostedComment(
    existing: List<Comment>,
    posted: Comment,
): List<Comment> {
    val result = ArrayList<Comment>(existing.size + 1)
    result.add(posted)
    for (item in existing) {
        if (item.id != posted.id) result.add(item)
    }
    return result
}

/** 刷新或切换排序后仍将本页刚发出的评论保留在首行；若服务端已返回同 id 条目则采用服务端完整对象并去重。 */
internal fun mergePostedTopComments(
    fetched: List<Comment>,
    postedTop: List<Comment>,
): List<Comment> {
    if (postedTop.isEmpty()) {
        val seen = HashSet<String>(fetched.size)
        return fetched.filter { seen.add(it.id) }
    }
    val fetchedById = HashMap<String, Comment>(fetched.size)
    for (item in fetched) {
        if (item.id !in fetchedById) fetchedById[item.id] = item
    }
    val seen = HashSet<String>(fetched.size + postedTop.size)
    val result = ArrayList<Comment>(fetched.size + postedTop.size)
    for (posted in postedTop) {
        if (seen.add(posted.id)) {
            result.add(fetchedById[posted.id] ?: posted)
        }
    }
    for (item in fetched) {
        if (seen.add(item.id)) result.add(item)
    }
    return result
}

/** 生成详情页「转发 / 评论」标签文案，数量大于 0 时附带格式化计数。 */
internal fun detailSectionTabLabel(label: String, count: Int): String =
    if (count > 0) "$label ${fmtCount(count)}" else label

/** 详情页转发列表条目，显示转发人信息、时间来源与转发态度正文，点击整条进入该转发详情。 */
@Composable
private fun RepostRowCard(
    repost: Status,
    keepFrame: Boolean,
    onUser: (User) -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    val author = repost.user
    val displayName = UserRemarks.displayName(author?.id, author?.name.orEmpty())
    val body: @Composable () -> Unit = {
        Row(
            modifier = (if (keepFrame) Modifier else modifier)
                .fillMaxWidth()
                .let { mod ->
                    if (keepFrame) mod else mod.clickable(onClick = onOpen)
                }
                .padding(
                    horizontal = if (keepFrame) 14.dp else FlatCommentInset,
                    vertical = 10.dp,
                ),
            verticalAlignment = Alignment.Top,
        ) {
            Avatar(
                url = author?.avatar,
                size = 34.dp,
                verifiedKind = author?.verifiedKind ?: VerifiedKind.None,
                modifier = Modifier.clickable { author?.let(onUser) },
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayName,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable { author?.let(onUser) },
                    )
                    val membership = author?.membership ?: Membership.None
                    if (membership != Membership.None) {
                        Spacer(Modifier.width(4.dp))
                        MemberBadge(membership, compact = true, rank = author?.mbrank ?: 0, height = 14.dp)
                    }
                }
                val meta = buildString {
                    append(formatWeiboTime(repost.createdAt))
                    if (repost.region.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(repost.region)
                    }
                    if (repost.source.isNotBlank()) {
                        if (isNotEmpty()) append(" 来自 ")
                        append(repost.source)
                    }
                }
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        fontSize = 11.sp,
                        color = scheme.onSurfaceSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (repost.textHtml.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    WeiboText(
                        html = repost.textHtml,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        selectable = false,
                    )
                }
            }
        }
    }
    if (keepFrame) {
        CoboFeedCardSurface(
            modifier = modifier,
            onClick = onOpen,
        ) { body() }
    } else {
        body()
    }
}

/** 网页版举报入口：`type=2` 是举报评论，`url` 指向它所在的那条微博。 */
private fun commentReportUrl(mid: String, cid: String): String {
    val target = urlEncode("/detail/$mid")
    return "https://service.account.weibo.com/reportspam" +
        "?rid=$cid&from=10106&type=2&url=$target&bottomnav=1&wvr=5"
}

private const val PreviewReplies = 1

/**
 * 评论配图渲染入口：优先使用评论自带 `pics`，为空时兜底解析正文里的「评论配图 / 查看图片 / photo.weibo.com」链接并直接出图。
 */
@Composable
internal fun CommentInlinePics(
    comment: Comment,
    height: Dp,
    onImage: (List<Pic>, Int) -> Unit,
    topGap: Dp = 6.dp,
) {
    val resolvableLinks = remember(comment.id, comment.textHtml, comment.pics) {
        if (comment.pics.isEmpty()) extractResolvablePhotoLinksFromHtml(comment.textHtml) else emptyList()
    }
    var resolvedPics by remember(comment.id, resolvableLinks) {
        mutableStateOf(
            if (resolvableLinks.isEmpty()) emptyList()
            else App.repo.cachedInlineImageLinks(resolvableLinks).orEmpty(),
        )
    }
    LaunchedEffect(comment.id, resolvableLinks) {
        if (resolvableLinks.isNotEmpty() && resolvedPics.isEmpty()) {
            resolvedPics = App.repo.resolveInlineImageLinks(resolvableLinks)
        }
    }
    comment.audio?.let { audio ->
        if (comment.textHtml.isNotBlank()) Spacer(Modifier.height(topGap))
        CommentVoiceBubble(commentId = comment.id, audio = audio)
    }
    val effectivePics = if (comment.pics.isNotEmpty()) comment.pics else resolvedPics
    if (effectivePics.isNotEmpty()) {
        Spacer(Modifier.height(topGap))
        CommentThumbnails(effectivePics, height, onImage)
    }
}

/**
 * 评论配图。放在正文下面、同一个文字列里，所以天然与文字左对齐，而不是与头像对齐。
 * 高度固定，单图按原比例收在 72–200dp；多图一律正方形，跟信息流的九宫格区分开。
 */
@Composable
internal fun CommentThumbnails(
    pics: List<Pic>,
    height: Dp,
    onImage: (List<Pic>, Int) -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val origins = LocalImageOrigins.current
    val single = pics.size == 1
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        pics.take(4).forEachIndexed { index, pic ->
            val declaredAspect = if (pic.width > 0 && pic.height > 0) {
                pic.width.toFloat() / pic.height
            } else {
                null
            }
            var measuredAspect by remember(pic.large) { mutableStateOf<Float?>(null) }
            val aspect = declaredAspect ?: measuredAspect
            val isLong = !pic.isVideo && isLongImageAspect(aspect)
            val width = if (single) {
                (height * (aspect ?: 1.4f)).coerceIn(72.dp, 200.dp)
            } else {
                height
            }
            val isGif = com.cobo.app.ui.components.isWeiboGifPic(pic)
            val gifAutoPlay = App.settings.gifAutoPlay
            val shown = when {
                isGif && !gifAutoPlay -> com.cobo.app.ui.components.weiboGifStaticUrl(pic)
                else -> pic.thumb.ifBlank { pic.large }
            }
            val platformContext = LocalPlatformContext.current
            val thumbRequest = remember(shown, platformContext) {
                ImageRequest.Builder(platformContext)
                    .data(shown)
                    .size(400, 400)
                    .scale(Scale.FILL)
                    .precision(Precision.INEXACT)
                    .build()
            }
            Box(
                modifier = Modifier
                    .size(width, height)
                    .imageOrigin(pic.large, 8.dp, aspect = aspect, model = shown)
                    .clip(RoundedCornerShape(8.dp))
                    .background(scheme.surfaceContainerHigh)
                    .testTag("comment_pic_$index")
                    .clickable { onImage(pics, index) },
            ) {
                if (isGif && gifAutoPlay) {
                    com.cobo.app.ui.components.AnimatedGifImage(
                        url = com.cobo.app.ui.components.weiboGifDisplayUrl(pic),
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.Center,
                        onIntrinsicSize = { w, h ->
                            if (declaredAspect == null && w > 0f && h > 0f) measuredAspect = w / h
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else AsyncImage(
                    model = thumbRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = if (isLong) Alignment.TopCenter else Alignment.Center,
                    onSuccess = { state ->
                        origins.putCacheKey(pic.large, state.result.memoryCacheKey)
                        if (declaredAspect == null) {
                            val s = state.painter.intrinsicSize
                            if (s.width > 0f && s.height > 0f) measuredAspect = s.width / s.height
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                if (isGif) {
                    com.cobo.app.ui.components.GifBadge(pic.large, Modifier.align(Alignment.BottomEnd).padding(4.dp))
                } else if (isLong) {
                    LongImageBadge(pic.large, Modifier.align(Alignment.BottomEnd).padding(4.dp))
                }
            }
        }
    }
}

/** 评论 ID 后面那串粉丝标识（铁粉 / 钻粉…）：接口给小图时按比例铺开；没给小图但带粉丝气泡时用简洁胶囊兜底。 */
@Composable
internal fun CommentBadges(
    badges: List<CommentBadge>,
    height: Dp,
    fanTier: String = "",
    showFanLevel: Boolean = runCatching { App.settings.showFanLevel }.getOrDefault(true),
) {
    if (!showFanLevel) return
    if (badges.isEmpty() && fanTier.isNotBlank()) {
        Spacer(Modifier.width(4.dp))
        val (bg, fg) = when {
            fanTier.contains("钻") -> Color(0xFFEEE6FF) to Color(0xFF6B3FD9)
            fanTier.contains("金") -> Color(0xFFFFF1D6) to Color(0xFFB45309)
            fanTier.contains("挚爱") || fanTier.contains("真爱") -> Color(0xFFFFE6EE) to Color(0xFFC2185B)
            else -> Color(0xFFE0F0FF) to Color(0xFF1D6FD8)
        }
        Box(
            modifier = Modifier
                .height(height)
                .clip(com.cobo.app.ui.components.badgeShape(compact = true))
                .background(bg)
                .padding(horizontal = 4.dp)
                .testTag("comment_badge"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = fanTier,
                fontSize = 8.sp,
                lineHeight = 8.sp,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                softWrap = false,
            )
        }
        return
    }
    badges.forEach { badge ->
        Spacer(Modifier.width(3.dp))
        // AsyncImage 在 Row 里仅限高、不设宽时首帧可能为 0 宽；按图集原比例（110x42≈2.62）预留并在成功回调校准。
        var ratio by remember(badge.pic) { mutableFloatStateOf(2.62f) }
        val platformContext = LocalPlatformContext.current
        val badgeRequest = remember(badge.pic, platformContext) {
            ImageRequest.Builder(platformContext)
                .data(badge.pic)
                .size(256, 64)
                .scale(Scale.FIT)
                .precision(Precision.INEXACT)
                .build()
        }
        AsyncImage(
            model = badgeRequest,
            contentDescription = "粉丝标识",
            contentScale = ContentScale.Fit,
            onSuccess = { state ->
                val size = state.painter.intrinsicSize
                if (size.width > 0f && size.height > 0f) {
                    ratio = (size.width / size.height).coerceIn(0.8f, 5.0f)
                }
            },
            modifier = Modifier
                .width(height * ratio)
                .height(height)
                .testTag("comment_badge"),
        )
    }
}

/** 评论原生粉丝小图已带皇冠与 VIP 等级数字时，不再重复叠一颗独立的 VIP/SVIP/VVIP 胶囊。 */
internal fun shouldShowCommentMemberBadge(
    membership: Membership,
    badges: List<CommentBadge>,
    showFanLevel: Boolean,
): Boolean {
    if (membership == Membership.None) return false
    if (showFanLevel && badges.any { !it.pic.contains("member_0_") }) return false
    return true
}

@Composable
internal fun CommentHeaderBadges(
    comment: Comment,
    height: Dp,
) {
    val showFan = App.settings.showFanLevel
    CommentBadges(comment.badges, height, fanTier = comment.fanTier, showFanLevel = showFan)
    val user = comment.user
    val membership = user?.membership ?: Membership.None
    if (shouldShowCommentMemberBadge(membership, comment.badges, showFan)) {
        Spacer(Modifier.width(4.dp))
        MemberBadge(membership, compact = true, rank = user?.mbrank ?: 0, height = height)
    }
}

/** 评论三点菜单的一项。只读流里「转发」「回复」照常列出，只是点不动，和评论上那两个胶囊一致。 */
private data class CommentMenuEntry(
    val label: String,
    val icon: ImageVector,
    val enabled: Boolean,
    val isAlert: Boolean = false,
    val action: () -> Unit,
)

/**
 * 评论 ID 那一行右端的三点菜单：复制、转发、投诉、回复，跟官方客户端长按评论给的四项一致。
 * 只读流（本地关注、纯本地模式）没有账号可写，「转发」「回复」变灰不可点，复制和投诉照常。
 */
@Composable
internal fun CommentMoreButton(
    comment: Comment,
    readOnly: Boolean,
    compact: Boolean = false,
    onRepost: () -> Unit,
    onReport: () -> Unit,
    onReply: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    var menuMounted by remember(comment.id) { mutableStateOf(false) }
    var expanded by remember(comment.id) { mutableStateOf(false) }
    var confirmDelete by remember(comment.id) { mutableStateOf(false) }
    val deleteScope = rememberCoroutineScope()
    val isOwnComment = !readOnly && comment.user?.id?.isNotBlank() == true &&
        comment.user.id == App.repo.session?.uid

    fun copyText() {
        copyToClipboard(stripHtml(comment.textHtml), "comment")
        App.toast("已复制")
    }

    val buttonHeight = if (compact) 18.dp else 20.dp
    val iconSize = if (compact) 14.dp else 15.dp
    val squircleEnabled = isSquircleEnabled()
    val moreButtonShape = remember(squircleEnabled) { SquircleShape(6.dp, squircleEnabled = squircleEnabled) }

    Box {
        Box(
            modifier = Modifier
                .height(buttonHeight)
                .widthIn(min = 24.dp)
                .clip(moreButtonShape)
                .clickable(
                    interactionSource = null,
                    indication = null,
                ) {
                    menuMounted = true
                    expanded = true
                }
                .semantics { contentDescription = "更多" }
                .testTag(if (compact) "reply_more_${comment.id}" else "comment_more_${comment.id}"),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Icon(
                imageVector = COUIIcons.More,
                contentDescription = null,
                tint = scheme.onSurfaceSecondary,
                modifier = Modifier.size(iconSize),
            )
        }
        if (menuMounted) {
            val author = comment.user
            val canMuteAuthor = author != null && author.id.isNotBlank() && author.id != App.repo.session?.uid
            val entries = remember(comment.id, readOnly, author?.id, canMuteAuthor, isOwnComment) {
                buildList {
                    add(CommentMenuEntry("复制", COUIIcons.Copy, true, action = ::copyText))
                    add(CommentMenuEntry("转发", COUIIcons.Forward, !readOnly, action = onRepost))
                    add(CommentMenuEntry("投诉", COUIIcons.Report, true, isAlert = true, action = onReport))
                    add(CommentMenuEntry("回复", COUIIcons.Reply, !readOnly, action = onReply))
                    if (isOwnComment) {
                        add(CommentMenuEntry("删除", COUIIcons.Delete, true, isAlert = true) { confirmDelete = true })
                    }
                    if (canMuteAuthor && author != null) {
                        add(
                            CommentMenuEntry("静音该用户", CoboIcons.Block, true) {
                                ContentFilters.setMutedUser(author.id, author.name, MuteUserMode.All)
                                App.toast("已静音「${author.name.ifBlank { author.id }}」")
                            },
                        )
                    }
                }
            }
            OverlayListPopup(
                show = expanded,
                popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                onDismissRequest = { expanded = false },
            ) {
                val dismiss = LocalDismissState.current
                ListPopupColumn {
                    entries.forEachIndexed { index, entry ->
                        DropdownImpl(
                            item = DropdownItem(
                                text = entry.label,
                                enabled = entry.enabled,
                                alert = entry.isAlert,
                                icon = { iconModifier ->
                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = entry.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = if (entry.isAlert) scheme.error else scheme.onSurfaceContainer,
                                        )
                                    }
                                },
                            ),
                            optionSize = entries.size,
                            isSelected = false,
                            index = index,
                            groupKey = "comment_more_${comment.id}",
                            onSelectedIndexChange = {
                                dismiss?.invoke()
                                expanded = false
                                if (entry.enabled) entry.action()
                            },
                        )
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = "删除评论",
            message = "删除后不可恢复，确定删除这条评论吗？",
            confirmText = "删除",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                deleteScope.launch {
                    runCatching { App.repo.deleteComment(comment.id) }
                        .onSuccess { App.toast("已删除") }
                        .onFailure { App.toast(it.message ?: "删除失败") }
                }
            },
        )
    }
}

@Composable
private fun CommentCard(
    comment: Comment,
    statusId: String,
    mid: String,
    modifier: Modifier = Modifier,
    likeTag: Modifier = Modifier,
    replyTag: Modifier = Modifier,
    readOnly: Boolean = false,
    /** 是否保留评论卡片外框；详情页设为去掉外框时，评论同样铺满整行。 */
    keepFrame: Boolean = true,
    highlighted: Boolean = false,
    crossfading: Boolean = false,
    revealAlpha: () -> Float = { 1f },
    skeletonSpec: CommentSkeletonSpec? = null,
    shimmerProgress: State<Float>? = null,
    shimmerColors: Pair<Color, Color>? = null,
    onOpenDetail: () -> Unit = {},
    onImage: (List<Pic>, Int) -> Unit,
    onRepost: (Comment) -> Unit,
    onReport: (Comment) -> Unit,
    onUser: (User) -> Unit = {},
    onLike: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    // 楼中楼、引用回复这些嵌套块的底色：在卡片面上用页面灰，卡片拆掉后要用卡片白，
    // 否则和外框一起消失，看不出还是一个独立的块。
    val cardAlpha = LocalFeedCardAlpha.current.coerceIn(0.1f, 1f)
    val baseNestedTone = if (keepFrame) pageContainerColor() else scheme.surfaceContainer
    val nestedTone = if (cardAlpha < 0.999f) baseNestedTone.copy(alpha = baseNestedTone.alpha * cardAlpha) else baseNestedTone
    val scope = rememberCoroutineScope()
    val replies = remember(comment.id) {
        mutableStateListOf<Comment>().apply { addAll(comment.replies) }
    }
    var replyTotal by remember(comment.id) {
        mutableStateOf(maxOf(comment.replyCount, comment.replies.size))
    }
    var expanded by remember(comment.id) { mutableStateOf(false) }
    var loadingReplies by remember(comment.id) { mutableStateOf(false) }
    var cursor by remember(comment.id) { mutableStateOf<String?>(null) }
    var cursorType by remember(comment.id) { mutableStateOf(0) }
    var repliesDone by remember(comment.id) { mutableStateOf(false) }
    // The comment or nested reply being answered; it owns the dialog so a finished reply can
    // reload this thread instead of the whole comment list.
    var replyTarget by remember(comment.id) { mutableStateOf<Comment?>(null) }

    fun loadMoreReplies() {
        if (loadingReplies || repliesDone) return
        loadingReplies = true
        scope.launch {
            runCatching { App.repo.commentReplies(comment.id, cursor, cursorType) }
                .onSuccess { page ->
                    val before = replies.size
                    val known = replies.mapTo(HashSet()) { it.id }
                    page.items.forEach { if (known.add(it.id)) replies.add(it) }
                    cursor = page.maxId
                    cursorType = page.maxIdType
                    // `max_id` 0 means the thread is exhausted; a page that adds nothing means the
                    // same, and stops a looping "load more" when the count and reality disagree.
                    if (page.items.isEmpty() || replies.size == before ||
                        page.maxId.isBlank() || page.maxId == "0"
                    ) {
                        repliesDone = true
                    }
                    if (page.nextPage > 0) replyTotal = maxOf(replyTotal, page.nextPage)
                }
                .onFailure { App.toast(it.message ?: "回复加载失败") }
            loadingReplies = false
        }
    }

    fun showNewReply(reply: Comment) {
        expanded = true
        replyTotal += 1
        val at = replies.indexOfFirst { it.id == reply.id }
        if (at >= 0) replies[at] = reply else replies.add(0, reply)
    }

    fun likeReply(reply: Comment) {
        val at = replies.indexOfFirst { it.id == reply.id }
        if (at < 0) return
        val current = replies[at]
        if (App.repo.isCommentLikeInFlight(current.id)) return
        scope.launch {
            // 同上：先问再改，确认期间列表可能刷新，回来重新找一遍位置。
            if (!App.confirmLike(current.liked)) return@launch
            if (App.repo.isCommentLikeInFlight(current.id)) return@launch
            val now = replies.indexOfFirst { it.id == current.id }
            if (now < 0) return@launch
            replies[now] = current.copy(
                liked = !current.liked,
                likes = (current.likes + if (current.liked) -1 else 1).coerceAtLeast(0),
            )
            runCatching { App.repo.likeComment(current.id, current.liked) }
                .onFailure {
                    val back = replies.indexOfFirst { it.id == current.id }
                    if (back >= 0) replies[back] = current
                    if (!App.requestRiskVerify(it, "点赞")) {
                        App.toast(it.message ?: "操作失败")
                    }
                }
        }
    }

    // 评论的时间与回复/点赞：有外框时压在卡片底部；拆掉外框时贴到正文下面，
    // 免得被中间的楼中楼块隔开、看着像不属于这条评论。
    val actions: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = buildString {
                    append(formatWeiboTime(comment.createdAt))
                    if (comment.region.isNotBlank()) {
                        append(" · ")
                        append(comment.region)
                    }
                },
                fontSize = 11.sp,
                color = scheme.onSurfaceSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            CommentActionButtons(
                likes = comment.likes,
                liked = comment.liked,
                enabled = !readOnly,
                compact = false,
                replyModifier = replyTag,
                likeModifier = likeTag,
                onReply = { replyTarget = comment },
                onLike = onLike,
            )
        }
    }

    val body: @Composable () -> Unit = {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = onOpenDetail,
                )
                .padding(
                    horizontal = if (keepFrame) 14.dp else FlatCommentInset,
                    vertical = 12.dp,
                )
        ) {
            Avatar(
                url = comment.user?.avatar,
                size = 34.dp,
                verifiedKind = comment.user?.verifiedKind ?: VerifiedKind.None,
                modifier = Modifier.clickable(
                    interactionSource = null,
                    indication = null,
                ) { comment.user?.let(onUser) },
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            UserRemarks.displayName(comment.user?.id, comment.user?.name.orEmpty()),
                            fontSize = 15.sp,
                            lineHeight = 20.sp,
                            // 跟楼中楼的 ID 同一档灰：评论正文才是主内容，ID 往后退一格。
                            color = scheme.onSurfaceSecondary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable(
                                    interactionSource = null,
                                    indication = null,
                                ) { comment.user?.let(onUser) },
                        )
                        CommentHeaderBadges(comment, 14.dp)
                    }
                    CommentMoreButton(
                        comment = comment,
                        readOnly = readOnly,
                        onRepost = { onRepost(comment) },
                        onReport = { onReport(comment) },
                        onReply = { replyTarget = comment },
                    )
                }
                Spacer(Modifier.height(3.dp))
                if (comment.textHtml.isNotBlank() || comment.audio == null) {
                    WeiboText(
                        html = comment.textHtml,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        selectable = false,
                    )
                }
                CommentInlinePics(comment, 96.dp, onImage)
                comment.reply?.let { reply ->
                    Spacer(Modifier.height(6.dp))
                    // The quoted reply is the page tone inside a card, so the app keeps exactly one
                    // background colour and one card colour instead of inventing a third grey.
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(nestedTone, RoundedCornerShape(10.dp))
                            .padding(8.dp),
                    ) {
                        Text(
                            "@${reply.user?.name.orEmpty()}：",
                            fontSize = 12.sp,
                            color = scheme.primary,
                            modifier = Modifier.clickable(
                                interactionSource = null,
                                indication = null,
                            ) { reply.user?.let(onUser) },
                        )
                        WeiboText(
                            html = reply.textHtml,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            selectable = false,
                        )
                        CommentInlinePics(reply, 72.dp, onImage)
                    }
                }
                if (!keepFrame) {
                    Spacer(Modifier.height(4.dp))
                    actions()
                }
                val replyFilterRules = ContentFilters.rules
                val replySelfUid = App.repo.session?.uid
                val visibleRepliesAll = replies.filterNot {
                    App.repo.deletedCommentIds[it.id] == true ||
                        shouldFilterComment(it, replyFilterRules, replySelfUid)
                }
                val total = maxOf(replyTotal, replies.size)
                val visible = if (expanded) visibleRepliesAll else visibleRepliesAll.take(PreviewReplies)
                if (visible.isNotEmpty() || loadingReplies || (expanded && !repliesDone && replies.size < total)) {
                    Spacer(Modifier.height(6.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(nestedTone, RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    ) {
                        visible.forEach { reply ->
                            ReplyRow(
                                reply = reply,
                                onLike = { likeReply(reply) },
                                onReply = { replyTarget = reply },
                                enabled = !readOnly,
                                keepFrame = keepFrame,
                                showActions = expanded,
                                onImage = onImage,
                                onRepost = onRepost,
                                onReport = onReport,
                                onUser = onUser,
                            )
                        }
                        when {
                            loadingReplies -> Text(
                                "加载中…",
                                fontSize = 12.sp,
                                color = scheme.onSurfaceSecondary,
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                            expanded && !repliesDone && replies.size < total -> Text(
                                "展开更多回复",
                                fontSize = 12.sp,
                                color = scheme.primary,
                                modifier = Modifier
                                    .clickable { loadMoreReplies() }
                                    .padding(vertical = 4.dp),
                            )
                            expanded -> Text(
                                "收起",
                                fontSize = 12.sp,
                                color = scheme.onSurfaceSecondary,
                                modifier = Modifier
                                    .clickable { expanded = false }
                                    .padding(vertical = 4.dp),
                            )
                            total > visible.size -> Text(
                                "共 $total 条回复",
                                fontSize = 12.sp,
                                color = scheme.primary,
                                modifier = Modifier
                                    .testTag("comment_replies")
                                    .clickable(onClick = onOpenDetail)
                                    .padding(vertical = 4.dp),
                            )
                        }
                    }
                }
                if (keepFrame) {
                    Spacer(Modifier.height(4.dp))
                    actions()
                }
            }
        }
    }
    val revealedBody: @Composable () -> Unit = {
        CommentRevealCrossfadeContainer(
            crossfading = crossfading,
            revealAlpha = revealAlpha,
            skeletonSpec = skeletonSpec,
            keepFrame = keepFrame,
            shimmerProgress = shimmerProgress,
            shimmerColors = shimmerColors,
            content = body,
        )
    }
    val highlightAlpha by animateFloatAsState(
        targetValue = if (highlighted) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (highlighted) 220 else 500,
            easing = LinearOutSlowInEasing,
        ),
        label = "comment_highlight",
    )
    val isDark = scheme.background.luminance() < 0.5f
    val highlightColor = if (highlightAlpha > 0.001f) {
        scheme.primary.copy(alpha = (if (isDark) 0.20f else 0.12f) * highlightAlpha)
    } else {
        Color.Transparent
    }
    if (keepFrame) {
        CoboFeedCardSurface(
            modifier = modifier,
            overlayColor = highlightColor,
        ) { revealedBody() }
    } else {
        Box(modifier.fillMaxWidth().background(highlightColor)) { revealedBody() }
    }

    replyTarget?.let { target ->
        ComposerBottomSheet(
            title = "回复 @${target.user?.name.orEmpty()}",
            hint = "写回复",
            submitText = "回复",
            maxImages = 1,
            onDismiss = { replyTarget = null },
            onSubmit = { text, images, _ ->
                try {
                    val picIds = images.map { App.repo.uploadImage(it) }
                    val created = App.repo.replyComment(statusId, mid, target.id, text, picIds)
                    App.toast("回复成功")
                    showNewReply(created)
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    if (!App.requestRiskVerify(t, "回复")) {
                        App.toast(t.message ?: "回复失败")
                    }
                    false
                }
            },
        )
    }
}

internal data class CommentSkeletonSpec(
    val nameFraction: Float,
    val lines: List<Float>,
    val showReplyPreview: Boolean = false,
)

internal val DetailCommentSkeletonSpecs = listOf(
    CommentSkeletonSpec(nameFraction = 0.28f, lines = listOf(0.92f, 0.64f), showReplyPreview = true),
    CommentSkeletonSpec(nameFraction = 0.34f, lines = listOf(0.86f, 0.48f)),
    CommentSkeletonSpec(nameFraction = 0.24f, lines = listOf(0.74f)),
    CommentSkeletonSpec(nameFraction = 0.38f, lines = listOf(0.94f, 0.88f, 0.42f)),
    CommentSkeletonSpec(nameFraction = 0.30f, lines = listOf(0.80f, 0.54f)),
)

internal val SubReplySkeletonSpecs = listOf(
    CommentSkeletonSpec(nameFraction = 0.30f, lines = listOf(0.88f, 0.56f)),
    CommentSkeletonSpec(nameFraction = 0.25f, lines = listOf(0.76f)),
    CommentSkeletonSpec(nameFraction = 0.35f, lines = listOf(0.90f, 0.44f)),
)

@Composable
internal fun CommentSkeletonBody(
    spec: CommentSkeletonSpec,
    keepFrame: Boolean,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    val cardAlpha = LocalFeedCardAlpha.current.coerceIn(0.1f, 1f)
    val baseNestedTone = if (keepFrame) pageContainerColor() else scheme.surfaceContainer
    val nestedTone = if (cardAlpha < 0.999f) baseNestedTone.copy(alpha = baseNestedTone.alpha * cardAlpha) else baseNestedTone
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (keepFrame) 14.dp else FlatCommentInset,
                vertical = 12.dp,
            ),
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth().height(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(spec.nameFraction)
                        .height(13.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
            }
            Spacer(Modifier.height(5.dp))
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                spec.lines.forEach { lineFraction ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(lineFraction)
                            .height(12.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
            if (spec.showReplyPreview) {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(nestedTone, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(10.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.52f)
                            .height(10.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(10.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
                Spacer(Modifier.weight(1f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CommentSkeletonItem(
    spec: CommentSkeletonSpec,
    keepFrame: Boolean,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
    modifier: Modifier = Modifier,
) {
    if (keepFrame) {
        CoboFeedCardSurface(modifier = modifier) {
            CommentSkeletonBody(spec, keepFrame, shimmerProgress, shimmerColors)
        }
    } else {
        Box(modifier.fillMaxWidth()) {
            CommentSkeletonBody(spec, keepFrame, shimmerProgress, shimmerColors)
        }
    }
}

/**
 * 骨架图切换真实评论时，外层卡片底色保持不透明不闪烁，仅在卡片内同步做
 * 「骨架占位 1→0 淡出 + 真实内容 0→1 淡入」的交叉溶解。
 */
@Composable
internal fun CommentRevealCrossfadeContainer(
    crossfading: Boolean,
    revealAlpha: () -> Float,
    skeletonSpec: CommentSkeletonSpec?,
    keepFrame: Boolean,
    shimmerProgress: State<Float>?,
    shimmerColors: Pair<Color, Color>?,
    content: @Composable () -> Unit,
) {
    if (!crossfading) {
        content()
        return
    }
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = revealAlpha().coerceIn(0f, 1f) },
        ) {
            content()
        }
        if (skeletonSpec != null && shimmerProgress != null && shimmerColors != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clipToBounds()
                    .graphicsLayer { alpha = (1f - revealAlpha()).coerceIn(0f, 1f) },
                contentAlignment = Alignment.TopStart,
            ) {
                CommentSkeletonBody(
                    spec = skeletonSpec,
                    keepFrame = keepFrame,
                    shimmerProgress = shimmerProgress,
                    shimmerColors = shimmerColors,
                    modifier = Modifier.wrapContentHeight(align = Alignment.Top, unbounded = true),
                )
            }
        }
    }
}

/**
 * 评论为空（或条数少于骨架条数）时，把多余的骨架卡片原位平滑淡出（1→0），
 * 避免骨架瞬间消失显得突兀。
 */
@Composable
internal fun CommentSkeletonFadeOutStack(
    specs: List<CommentSkeletonSpec>,
    keepFrame: Boolean,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
    itemSpacing: Dp,
    alphaProvider: () -> Float,
    showBottomDividers: Boolean = false,
    modifier: Modifier = Modifier,
) {
    if (specs.isEmpty()) return
    val scheme = COUITheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = alphaProvider().coerceIn(0f, 1f) },
        verticalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        specs.forEach { spec ->
            Column(Modifier.fillMaxWidth()) {
                CommentSkeletonItem(
                    spec = spec,
                    keepFrame = keepFrame,
                    shimmerProgress = shimmerProgress,
                    shimmerColors = shimmerColors,
                )
                if (showBottomDividers && !keepFrame) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = FlatCommentInset + 46.dp, end = FlatCommentInset),
                        color = scheme.dividerLine.copy(alpha = 0.45f),
                        thickness = 0.5.dp,
                    )
                }
            }
        }
    }
}

@Composable
internal fun ReplyRow(
    reply: Comment,
    onLike: () -> Unit,
    onReply: () -> Unit,
    enabled: Boolean = true,
    keepFrame: Boolean = true,
    /** 楼中楼收起、只做预览时不渲染「回复」「点赞」两个按钮。 */
    showActions: Boolean = true,
    /** 评论详情页中的楼中楼回复传 `false`，与主评论采用完全一致的字号、头像与按钮尺寸。 */
    compact: Boolean = true,
    onImage: (List<Pic>, Int) -> Unit = { _, _ -> },
    onRepost: (Comment) -> Unit = {},
    onReport: (Comment) -> Unit = {},
    onUser: (User) -> Unit = {},
) {
    val scheme = COUITheme.colorScheme
    val avatarSize = if (compact) 22.dp else 36.dp
    val avatarGap = if (compact) 8.dp else 10.dp
    val nameSize = if (compact) 14.sp else 15.sp
    val nameLineHeight = if (compact) 18.sp else 20.sp
    val nameWeight = if (compact) FontWeight.Medium else FontWeight.SemiBold
    val badgeSize = if (compact) 13.dp else 14.dp
    val bodyGap = if (compact) 2.dp else 4.dp
    val bodySize = if (compact) 13.sp else 15.sp
    val bodyLineHeight = if (compact) 18.sp else 21.sp
    val thumbGap = if (compact) 4.dp else 6.dp
    val thumbSize = if (compact) 64.dp else 96.dp
    val bottomGap = if (compact) 2.dp else 6.dp
    Row(if (compact) Modifier.padding(vertical = 3.dp) else Modifier) {
        Avatar(
            url = reply.user?.avatar,
            size = avatarSize,
            verifiedKind = reply.user?.verifiedKind ?: VerifiedKind.None,
            modifier = Modifier.clickable(
                interactionSource = null,
                indication = null,
            ) { reply.user?.let(onUser) },
        )
        Spacer(Modifier.width(avatarGap))
        Column(Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        UserRemarks.displayName(reply.user?.id, reply.user?.name.orEmpty()),
                        fontSize = nameSize,
                        lineHeight = nameLineHeight,
                        color = scheme.onSurfaceSecondary,
                        fontWeight = nameWeight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable(
                                interactionSource = null,
                                indication = null,
                            ) { reply.user?.let(onUser) },
                    )
                    CommentHeaderBadges(reply, badgeSize)
                }
                if (showActions) {
                    CommentMoreButton(
                        comment = reply,
                        readOnly = !enabled,
                        compact = compact,
                        onRepost = { onRepost(reply) },
                        onReport = { onReport(reply) },
                        onReply = onReply,
                    )
                }
            }
            Spacer(Modifier.height(bodyGap))
            WeiboText(
                html = reply.textHtml,
                fontSize = bodySize,
                lineHeight = bodyLineHeight,
                selectable = !compact,
            )
            CommentInlinePics(reply, thumbSize, onImage, topGap = thumbGap)
            Spacer(Modifier.height(bottomGap))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = buildString {
                        append(formatWeiboTime(reply.createdAt))
                        if (reply.region.isNotBlank()) {
                            append(" · ")
                            append(reply.region)
                        }
                    },
                    fontSize = 11.sp,
                    color = scheme.onSurfaceSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (showActions) {
                    CommentActionButtons(
                        likes = reply.likes,
                        liked = reply.liked,
                        enabled = enabled,
                        compact = compact,
                        replyModifier = Modifier.testTag("reply_reply"),
                        likeModifier = Modifier.testTag("reply_like"),
                        onReply = onReply,
                        onLike = onLike,
                    )
                }
            }
        }
    }
}

/** 评论 / 楼中楼右侧的「回复」与「点赞」动作组：统一纯图标无底框，点赞数为 0 时仅保留心形图标。 */
@Composable
internal fun CommentActionButtons(
    likes: Int,
    liked: Boolean,
    enabled: Boolean,
    compact: Boolean = false,
    replyModifier: Modifier = Modifier,
    likeModifier: Modifier = Modifier,
    onReply: () -> Unit,
    onLike: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val cornerRadius = if (compact) 10.dp else 11.dp
    val iconSize = if (compact) 12.dp else 14.dp
    val verticalPad = if (compact) 2.dp else 4.dp

    Box(
        modifier = replyModifier
            .clip(RoundedCornerShape(cornerRadius))
            .then(
                if (enabled) Modifier.clickable(onClick = onReply)
                else Modifier.alpha(0.38f),
            )
            .padding(horizontal = 4.dp, vertical = verticalPad),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = CoboIcons.Comment,
            contentDescription = "回复",
            modifier = Modifier.size(iconSize),
            tint = scheme.onSurfaceSecondary,
        )
    }
    Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
    CommentLikeButton(
        likes = likes,
        liked = liked,
        enabled = enabled,
        compact = compact,
        likeModifier = likeModifier,
        onLike = onLike,
    )
}

/** C13: 评论点赞槽位独立读取冷却倒计时，冷却期内置灰并展示剩余秒数。 */
@Composable
private fun CommentLikeButton(
    likes: Int,
    liked: Boolean,
    enabled: Boolean,
    compact: Boolean,
    likeModifier: Modifier,
    onLike: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val cooldownSec = App.likeCooldownRemainingSec
    val canClick = enabled && cooldownSec <= 0
    val cornerRadius = if (compact) 10.dp else 11.dp
    val iconSize = if (compact) 12.dp else 14.dp
    val fontSize = if (compact) 11.sp else 12.sp
    val iconGap = if (compact) 3.dp else 4.dp
    val verticalPad = if (compact) 2.dp else 4.dp
    val likeTint = if (liked) scheme.primary else scheme.onSurfaceSecondary
    val countText = when {
        cooldownSec > 0 -> "${cooldownSec}s"
        likes > 0 -> fmtCount(likes)
        else -> ""
    }

    Row(
        modifier = likeModifier
            .clip(RoundedCornerShape(cornerRadius))
            .then(
                if (canClick) Modifier.clickable {
                    haptic.performToggleFeedback(!liked)
                    onLike()
                }
                else Modifier.alpha(0.38f),
            )
            .padding(horizontal = 4.dp, vertical = verticalPad),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (liked) CoboIcons.HeartFill else CoboIcons.Heart,
            contentDescription = if (cooldownSec > 0) "点赞冷却中，${cooldownSec}秒后可重试" else if (liked) "取消点赞" else "点赞",
            modifier = Modifier.size(iconSize),
            tint = likeTint,
        )
        if (countText.isNotEmpty()) {
            Spacer(Modifier.width(iconGap))
            Text(
                text = countText,
                fontSize = fontSize,
                fontWeight = FontWeight.Medium,
                color = likeTint,
            )
        }
    }
}

private val SortEntries = listOf("热度" to CommentSort.Hot, "时间" to CommentSort.Time)
private val SortSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 420f)
private val SortPressSpring = spring<Float>(dampingRatio = 1f, stiffness = 438.65f)

@Composable
private fun SortSwitch(
    selected: CommentSort,
    onSelect: (CommentSort) -> Unit,
    modifier: Modifier = Modifier,
) {
    CompactSortSwitch(
        entries = SortEntries,
        selected = selected,
        onSelect = onSelect,
        testTagOf = { if (it == CommentSort.Hot) "comment_sort_hot" else "comment_sort_time" },
        modifier = modifier,
    )
}

/**
 * 评论区左侧标题下拉筛选器：未筛选时以无底色标题 + 向下箭头与右侧排序开关同行，
 * 启用条件后切为淡主色胶囊并附一键清除按钮，点击展开 COUI 原生多选下拉菜单。
 */
@Composable
internal fun CommentFilterDropdownTitle(
    filter: CommentFilterState,
    defaultLabel: String,
    showAuthorOption: Boolean,
    groupKey: String,
    onChange: (CommentFilterState) -> Unit,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 14.sp,
    fontWeight: FontWeight = FontWeight.SemiBold,
    repostOptionLabel: String? = null,
    showingReposts: Boolean = false,
    onSelectReposts: (() -> Unit)? = null,
    onSelectAllComments: (() -> Unit)? = null,
) {
    val scheme = COUITheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    var expanded by remember(groupKey) { mutableStateOf(false) }
    var displayedTopIsReposts by remember(groupKey) { mutableStateOf(showingReposts) }
    val topItemAlpha = remember(groupKey) { Animatable(1f) }
    LaunchedEffect(showingReposts, expanded) {
        if (!expanded) {
            displayedTopIsReposts = showingReposts
            if (topItemAlpha.value != 1f) topItemAlpha.snapTo(1f)
            return@LaunchedEffect
        }
        if (displayedTopIsReposts == showingReposts) return@LaunchedEffect
        topItemAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 120, easing = FastOutLinearInEasing),
        )
        displayedTopIsReposts = showingReposts
        topItemAlpha.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 180, easing = LinearOutSlowInEasing),
        )
    }

    val filterActive = !showingReposts && filter.isActive
    val triggerLabel = if (showingReposts && !repostOptionLabel.isNullOrBlank()) {
        repostOptionLabel
    } else {
        commentFilterTriggerLabel(filter, defaultLabel)
    }
    val triggerBg by animateColorAsState(
        targetValue = if (filterActive) {
            scheme.primary.copy(alpha = if (dark) 0.22f else 0.13f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 180),
        label = "commentFilterTriggerBg",
    )
    val textColor by animateColorAsState(
        targetValue = if (filterActive) scheme.primary else scheme.onSurface,
        animationSpec = tween(durationMillis = 180),
        label = "commentFilterTextColor",
    )
    val chevronColor by animateColorAsState(
        targetValue = if (filterActive) scheme.primary else scheme.onSurfaceSecondary,
        animationSpec = tween(durationMillis = 180),
        label = "commentFilterChevronColor",
    )
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "commentFilterChevron",
    )

    // 预先按菜单内所有可能出现的文案（含转发项与评论项）计算稳定最小宽度，
    // 保证菜单初始展开宽度与选中某项后完全一致，不会在点选瞬间突然加宽。
    val stableMenuMinWidth = remember(defaultLabel, repostOptionLabel, showAuthorOption, density) {
        val candidates = buildList {
            add(defaultLabel)
            if (!repostOptionLabel.isNullOrBlank()) add(repostOptionLabel)
            if (showAuthorOption) add("仅看博主")
            add("仅看带图")
        }
        val style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal)
        val maxTextPx = candidates.maxOfOrNull { textMeasurer.measure(it, style = style).size.width } ?: 0
        with(density) { maxTextPx.toDp() } + 104.dp
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(modifier = Modifier.weight(1f, fill = false)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(triggerBg)
                    .clickable(role = Role.DropdownList) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        expanded = !expanded
                    }
                    .animateContentSize(animationSpec = tween(180, easing = LinearOutSlowInEasing))
                    .padding(
                        start = if (filterActive) 9.dp else 0.dp,
                        end = if (filterActive) 7.dp else 4.dp,
                        top = 4.dp,
                        bottom = 4.dp,
                    )
                    .testTag("comment_filter_trigger"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedContent(
                    targetState = triggerLabel,
                    transitionSpec = {
                        (fadeIn(tween(170, easing = LinearOutSlowInEasing)) togetherWith
                            fadeOut(tween(110, easing = FastOutLinearInEasing)))
                            .using(SizeTransform(clip = false))
                    },
                    label = "commentFilterTriggerLabel",
                    modifier = Modifier.weight(1f, fill = false),
                ) { label ->
                    Text(
                        text = label,
                        fontSize = fontSize,
                        fontWeight = if (filterActive) FontWeight.SemiBold else fontWeight,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(3.dp))
                Icon(
                    imageVector = CoboIcons.ChevronDown,
                    contentDescription = null,
                    tint = chevronColor,
                    modifier = Modifier
                        .size(14.dp)
                        .graphicsLayer { rotationZ = chevronRotation },
                )
            }

            OverlayListPopup(
                show = expanded,
                popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                onDismissRequest = { expanded = false },
            ) {
                val dismiss = LocalDismissState.current
                val menuScheme = COUITheme.colorScheme
                val repostLabel = repostOptionLabel?.takeIf { it.isNotBlank() }
                val repostSelectHandler = onSelectReposts
                val hasSectionSwitchOption = repostLabel != null && repostSelectHandler != null
                val optionSize = (if (hasSectionSwitchOption) 1 else 0) +
                    (if (showAuthorOption) 1 else 0) +
                    1
                val itemWidthMod = Modifier.widthIn(min = stableMenuMinWidth)
                var idx = 0
                Box(
                    modifier = Modifier.animateContentSize(
                        animationSpec = tween(durationMillis = 180, easing = LinearOutSlowInEasing),
                    ),
                ) {
                    ListPopupColumn {
                        // 首项互切：必须作为 ListPopupColumn 的直接子节点，以保留 COUI PopupListItemHandle 手势与点击注册；
                        // 转发态点选「仅看博主 / 仅看带图」时菜单保持展开，首项通过 graphicsLayer 原地先淡出再淡入由「评论」切为「转发」。
                        if (hasSectionSwitchOption) {
                            val topLabel = if (displayedTopIsReposts) defaultLabel else repostLabel
                            val topIcon = if (displayedTopIsReposts) CoboIcons.Comment else CoboIcons.Repost
                            val topTag = if (displayedTopIsReposts) "detail_tab_comments" else "detail_tab_reposts"
                            DropdownImpl(
                                item = DropdownItem(
                                    text = topLabel,
                                    icon = { iconModifier ->
                                        Box(iconModifier, contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = topIcon,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = menuScheme.onSurfaceContainer,
                                            )
                                        }
                                    },
                                ),
                                optionSize = optionSize,
                                isSelected = false,
                                index = idx++,
                                modifier = itemWidthMod
                                    .graphicsLayer { alpha = topItemAlpha.value }
                                    .testTag(topTag),
                                groupKey = groupKey,
                                role = Role.Button,
                                onSelectedIndexChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
                                    dismiss?.invoke()
                                    expanded = false
                                    if (showingReposts) {
                                        if (onSelectAllComments != null) {
                                            onSelectAllComments()
                                        } else {
                                            onChange(CommentFilterState())
                                        }
                                    } else {
                                        repostSelectHandler()
                                    }
                                },
                            )
                        }
                        if (showAuthorOption) {
                            val authorSelected = !showingReposts && filter.authorOnly
                            val authorTint = if (authorSelected) menuScheme.primary else menuScheme.onSurfaceContainer
                            DropdownImpl(
                                item = DropdownItem(
                                    text = "仅看博主",
                                    icon = { iconModifier ->
                                        Box(iconModifier, contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = CoboIcons.ProfileOutline,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp),
                                                tint = authorTint,
                                            )
                                        }
                                    },
                                ),
                                optionSize = optionSize,
                                isSelected = authorSelected,
                                index = idx++,
                                modifier = itemWidthMod.testTag("comment_filter_author"),
                                groupKey = groupKey,
                                role = Role.Checkbox,
                                onSelectedIndexChange = {
                                    val next = if (showingReposts) true else !filter.authorOnly
                                    haptic.performHapticFeedback(
                                        if (next) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
                                    )
                                    if (showingReposts) {
                                        onChange(CommentFilterState(authorOnly = true))
                                    } else {
                                        onChange(filter.copy(authorOnly = next))
                                    }
                                },
                            )
                        }
                        val imageSelected = !showingReposts && filter.imagesOnly
                        val imageTint = if (imageSelected) menuScheme.primary else menuScheme.onSurfaceContainer
                        DropdownImpl(
                            item = DropdownItem(
                                text = "仅看带图",
                                icon = { iconModifier ->
                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = CoboIcons.Image,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = imageTint,
                                        )
                                    }
                                },
                            ),
                            optionSize = optionSize,
                            isSelected = imageSelected,
                            index = idx++,
                            modifier = itemWidthMod.testTag("comment_filter_images"),
                            groupKey = groupKey,
                            role = Role.Checkbox,
                            onSelectedIndexChange = {
                                val next = if (showingReposts) true else !filter.imagesOnly
                                haptic.performHapticFeedback(
                                    if (next) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff,
                                )
                                if (showingReposts) {
                                    onChange(CommentFilterState(imagesOnly = true))
                                } else {
                                    onChange(filter.copy(imagesOnly = next))
                                }
                            },
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = filterActive,
            enter = fadeIn(tween(180, easing = LinearOutSlowInEasing)) +
                scaleIn(tween(180, easing = LinearOutSlowInEasing), initialScale = 0.72f) +
                expandHorizontally(tween(180, easing = LinearOutSlowInEasing)),
            exit = fadeOut(tween(130, easing = FastOutLinearInEasing)) +
                scaleOut(tween(130, easing = FastOutLinearInEasing), targetScale = 0.72f) +
                shrinkHorizontally(tween(130, easing = FastOutLinearInEasing)),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurface.copy(alpha = if (dark) 0.14f else 0.08f))
                    .clickable(role = Role.Button) {
                        haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
                        expanded = false
                        onChange(CommentFilterState())
                    }
                    .semantics { contentDescription = "清除筛选" }
                    .testTag("comment_filter_clear"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = COUIIcons.Close,
                    contentDescription = null,
                    tint = scheme.onSurfaceSecondary,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

/** 微博正文 / 楼中楼详情共用的紧凑分段排序胶囊：点击或横向拖动切换，带弹性滑块与文字渐变。 */
@Composable
internal fun <T> CompactSortSwitch(
    entries: List<Pair<String, T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTagOf: ((T) -> String)? = null,
) {
    if (entries.isEmpty()) return
    val scheme = COUITheme.colorScheme
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val labelStyle = remember { TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium) }
    // Both labels are measured at the heavier weight so the pill never clips a label as the
    // selected side swaps in, and so the control grows with the user's font scale.
    val labelSize = remember(entries, measurer, labelStyle) {
        val sizes = entries.map { measurer.measure(it.first, labelStyle).size }
        sizes.maxOf { it.width } to sizes.maxOf { it.height }
    }
    val segmentWidth = with(density) { labelSize.first.toDp() } + 20.dp
    val segmentHeight = with(density) { labelSize.second.toDp() } + 8.dp
    val segmentWidthPx = with(density) { segmentWidth.toPx() }
    val selectedIndex = entries.indexOfFirst { it.second == selected }.coerceAtLeast(0)
    val indicator = remember { Animatable(selectedIndex.toFloat()) }
    var dragValue by remember { mutableStateOf<Float?>(null) }
    val scope = rememberCoroutineScope()
    val interactions = remember(entries.size) { List(entries.size) { MutableInteractionSource() } }
    val pressed = interactions.map { it.collectIsPressedAsState() }
    val dark = scheme.background.luminance() < 0.5f

    LaunchedEffect(selectedIndex) {
        if (dragValue == null) indicator.animateTo(selectedIndex.toFloat(), SortSpring)
    }

    val value = dragValue ?: indicator.value

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(scheme.onSurface.copy(alpha = if (dark) 0.16f else 0.11f))
            .selectableGroup()
            .padding(2.dp)
            .pointerInput(entries, segmentWidthPx, selectedIndex) {
                detectHorizontalDragGestures(
                    onDragStart = { dragValue = indicator.value },
                    onHorizontalDrag = { change, delta ->
                        change.consume()
                        dragValue = ((dragValue ?: indicator.value) + delta / segmentWidthPx)
                            .coerceIn(0f, (entries.size - 1).toFloat())
                    },
                    onDragEnd = {
                        val start = dragValue ?: indicator.value
                        val target = start.roundToInt().coerceIn(0, entries.size - 1)
                        scope.launch {
                            indicator.snapTo(start)
                            dragValue = null
                            if (target != selectedIndex) onSelect(entries[target].second)
                            else indicator.animateTo(target.toFloat(), SortSpring)
                        }
                    },
                    onDragCancel = {
                        val start = dragValue ?: indicator.value
                        scope.launch {
                            indicator.snapTo(start)
                            dragValue = null
                            indicator.animateTo(selectedIndex.toFloat(), SortSpring)
                        }
                    },
                )
            },
    ) {
        Box(
            Modifier
                .offset(x = segmentWidth * value)
                .width(segmentWidth)
                .height(segmentHeight)
                .clip(RoundedCornerShape(7.dp))
                .background(if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainer),
        )
        Row(Modifier.height(segmentHeight)) {
            entries.forEachIndexed { index, (label, entrySort) ->
                val proximity = (1f - abs(value - index)).coerceIn(0f, 1f)
                val labelScale by animateFloatAsState(
                    targetValue = if (pressed[index].value) 0.94f else 1f,
                    animationSpec = SortPressSpring,
                    label = "sortLabelScale",
                )
                Box(
                    modifier = Modifier
                        .width(segmentWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = labelScale
                            scaleY = labelScale
                        }
                        .selectable(
                            selected = selected == entrySort,
                            interactionSource = interactions[index],
                            indication = null,
                            role = Role.RadioButton,
                            onClick = { onSelect(entrySort) },
                        )
                        .let { mod ->
                            val tag = testTagOf?.invoke(entrySort)
                            if (tag != null) mod.testTag(tag) else mod
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontSize = 12.sp,
                        fontWeight = if (proximity > 0.5f) FontWeight.Medium else FontWeight.Normal,
                        color = lerp(scheme.onSurfaceSecondary, scheme.onSurface, proximity),
                    )
                }
            }
        }
    }
}

/**
 * 详情页底部四按钮悬浮胶囊：直接复用 [MetaBallSurface] 渲染与顶栏 [HighlightedIconButton]
 * 同一套透明模糊材质、材质描边混色（`blendEdge`）以及深色焦散 / 浅色软投影。
 */
@Composable
private fun DetailFloatingToolbar(
    modifier: Modifier = Modifier,
    barrierEnabled: Boolean = true,
    backdropEnabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val density = LocalDensity.current
    val scheme = COUITheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val backdrop = if (backdropEnabled) LocalBackdrop.current else null
    val barHeight = BottomFloatingToolbarDefaults.MenuViewHeight
    val cornerRadius = BottomFloatingToolbarDefaults.capsuleCornerRadius(height = barHeight)
    val squircleEnabled = isSquircleEnabled()
    val shape = remember(cornerRadius, squircleEnabled) {
        CapsuleOutlineShape(cornerRadius = cornerRadius, squircleEnabled = squircleEnabled)
    }
    val touchState = rememberCOUITouchMotionState()
    var capsuleWidthPx by remember { mutableIntStateOf(0) }
    val capsuleWidth = with(density) { capsuleWidthPx.toDp() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BottomFloatingToolbarDefaults.MinHeight),
        contentAlignment = Alignment.Center,
    ) {
        Box(modifier = if (barrierEnabled) Modifier.popupBottomBarrier() else Modifier) {
            if (!isDark && capsuleWidthPx > 0) {
                Box(
                    modifier = Modifier
                        .size(capsuleWidth, barHeight)
                        .graphicsLayer {
                            translationX = touchState.translation.x
                            translationY = touchState.translation.y
                            scaleX = touchState.scaleX
                            scaleY = touchState.scaleY
                        }
                        .dropShadow(shape = shape, shadow = BottomFloatingToolbarDefaults.Shadow),
                )
            }
            MetaBallSurface(
                particles = if (capsuleWidthPx > 0) {
                    listOf(
                        MetaBallParticle(
                            centerX = capsuleWidth / 2 + with(density) { touchState.translation.x.toDp() },
                            centerY = barHeight / 2 + with(density) { touchState.translation.y.toDp() },
                            width = capsuleWidth,
                            height = barHeight,
                            scaleX = touchState.scaleX,
                            scaleY = touchState.scaleY,
                            cornerRadius = cornerRadius,
                        ),
                    )
                } else {
                    emptyList()
                },
                modifier = Modifier.matchParentSize(),
                color = HighlightedIconButtonDefaults.fillCenter(isDark)
                    .copy(alpha = HighlightedIconButtonDefaults.FillAlpha),
                backdrop = backdrop,
                blurColors = BottomFloatingNavigationBarDefaults.blurColors(isDark),
                blurRadius = BottomFloatingNavigationBarDefaults.blurRadius(),
                rimColor = Color.White.copy(alpha = HighlightedIconButtonDefaults.stroke(isDark).edgeAlpha),
                rimBottomScale = 1f,
                bottomGlowColor = if (isDark) HighlightedIconButtonDefaults.DarkHaloColor else null,
                continuousCurve = squircleEnabled,
            )
            Row(
                modifier = Modifier
                    .height(barHeight)
                    .onSizeChanged { capsuleWidthPx = it.width }
                    .couiTouchMotion(
                        shape = shape,
                        lightParams = SpotLightDefaults.circleParams1(isDark),
                        motionState = touchState,
                    )
                    .padding(horizontal = BottomFloatingToolbarDefaults.MenuViewItemBgInsetHorizontal),
                horizontalArrangement = Arrangement.spacedBy(BottomFloatingToolbarDefaults.ItemViewSpace),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

@Composable
private fun DetailLikeToolbarItem(
    liked: Boolean,
    attitudes: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val cooldownSec = App.likeCooldownRemainingSec
    DetailFloatingToolbarItem(
        icon = if (liked) CoboIcons.HeartFill else CoboIcons.Heart,
        count = if (cooldownSec > 0) "${cooldownSec}s" else fmtCount(attitudes),
        contentDescription = if (cooldownSec > 0) "点赞冷却中，${cooldownSec}秒后可重试" else if (liked) "已赞" else "赞",
        onClick = onClick,
        modifier = Modifier.testTag("detail_like"),
        active = liked,
        enabled = enabled && cooldownSec <= 0,
    )
}

@Composable
private fun DetailFloatingToolbarItem(
    icon: ImageVector,
    count: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    val scheme = COUITheme.colorScheme
    val tint = when {
        !enabled -> scheme.onSurfaceVariantActions
        active -> scheme.primary
        else -> scheme.labelPrimaryVariant
    }
    Row(
        modifier = modifier
            .height(BottomFloatingToolbarDefaults.ItemHeight)
            .widthIn(min = BottomFloatingToolbarDefaults.ItemWidth)
            .then(
                if (enabled) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .semantics { this.contentDescription = contentDescription }
            .padding(horizontal = if (count.isNotEmpty()) 8.dp else 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = tint,
        )
        if (count.isNotEmpty()) {
            Text(
                text = count,
                color = tint,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private fun detailFavoritePopupPositionProvider(): PopupPositionProvider =
    object : PopupPositionProvider {
        private val margins = PaddingValues(
            horizontal = NavigationPopupMenuDefaults.HorizontalMargin,
            vertical = NavigationPopupMenuDefaults.VerticalMargin,
        )

        override fun calculatePosition(
            anchorBounds: IntRect,
            windowBounds: IntRect,
            layoutDirection: LayoutDirection,
            popupContentSize: IntSize,
            popupMargin: IntRect,
            alignment: PopupPositionProvider.Align,
        ): IntOffset {
            val minX = windowBounds.left + popupMargin.left
            val maxX = (windowBounds.right - popupContentSize.width - popupMargin.right)
                .coerceAtLeast(minX)
            val desiredX = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
            val minY = windowBounds.top + popupMargin.top
            val maxY = (windowBounds.bottom - popupContentSize.height - popupMargin.bottom)
                .coerceAtLeast(minY)
            val offsetY = (anchorBounds.top - popupContentSize.height - popupMargin.bottom)
                .coerceIn(minY, maxY)
            return IntOffset(
                x = desiredX.coerceIn(minX, maxX),
                y = offsetY,
            )
        }

        override fun getMargins(): PaddingValues = margins
    }

@Composable
private fun DeletedArchiveNoticeBanner(
    title: String,
    message: String,
    isErrorTone: Boolean,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    val accent = if (isErrorTone) scheme.error else scheme.primary
    val bg = accent.copy(alpha = 0.10f)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = COUIIcons.Delete,
            contentDescription = title,
            tint = accent,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = accent,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = message,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                color = scheme.onSurfaceSecondary,
            )
        }
    }
}

/** 独立作用域上报详情页滚动状态，避免 isScrollInProgress 切换时触发整页重组（C1, C2）。 */
@Composable
private fun DetailScrollReporter(
    id: String,
    listState: LazyListState,
    postListState: LazyListState,
    isSplitLandscape: Boolean,
    inDetailPane: Boolean,
    commentsCountProvider: () -> Int,
    repostsCountProvider: () -> Int,
    nav: NavState,
) {
    val detailScrolling = listState.isScrollInProgress || (isSplitLandscape && postListState.isScrollInProgress)
    ReportPaneScrolling(inDetailPane = inDetailPane, active = detailScrolling)
    TrackScrollFramePerf(
        tag = "detail:$id",
        active = detailScrolling,
        infoProvider = {
            "inPane=$inDetailPane blur=${App.settings.blurEffects} c=${commentsCountProvider()} r=${repostsCountProvider()} idx=${listState.firstVisibleItemIndex}:${listState.firstVisibleItemScrollOffset} stackSize=${nav.stack.size} stack=[${PerfDiag.formatStack(nav)}]"
        },
    )
}
