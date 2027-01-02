package com.cobo.app.ui

import androidx.lifecycle.compose.LifecycleResumeEffect
import com.cobo.app.platform.hasLocationPermission
import com.cobo.app.platform.LocalBackRouteIsTop
import com.cobo.app.platform.PlatformBackHandler
import com.cobo.app.platform.uptimeMillis

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.cobo.app.App
import com.cobo.app.FeedTopAction
import com.cobo.app.data.AnywhereButtonTarget
import com.cobo.app.data.AnywhereContext
import com.cobo.app.data.AnywhereEngine
import com.cobo.app.data.Account
import com.cobo.app.data.AnimationSpeed
import com.cobo.app.data.BottomBarCategory
import com.cobo.app.data.BottomBarItem
import com.cobo.app.data.BottomLeftAction
import com.cobo.app.data.FeedPage
import com.cobo.app.data.FeedTabItem
import com.cobo.app.data.FeedTabSelection
import com.cobo.app.data.FeedTabTapAction
import com.cobo.app.data.FollowGroup
import com.cobo.app.data.LandscapeLayoutMode
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.PredictiveBackBackdropStyle
import com.cobo.app.data.RecommendSeenRetention
import com.cobo.app.data.SearchPanelAnimation
import com.cobo.app.data.UnreadState
import com.cobo.app.data.WEIBO_PROFILE_EDIT_URL
import com.cobo.app.data.feedCenterMenuOptions
import com.cobo.app.data.feedTabOptions
import com.cobo.app.data.nearbyCoords
import com.cobo.app.data.visibleSearchHistory
import com.cobo.app.screen.BindSearchSuggestionsEffect
import com.cobo.app.screen.FeedFilter
import com.cobo.app.screen.FeedStore
import com.cobo.app.screen.LocalHome
import com.cobo.app.screen.LocalMessagesPlaceholder
import com.cobo.app.screen.MessagesAggregateScreen
import com.cobo.app.screen.MessagesScreen
import com.cobo.app.screen.MessagesTabState
import com.cobo.app.screen.NotificationsScreen
import com.cobo.app.screen.ProfileContent
import com.cobo.app.screen.ProfileContentFilterAction
import com.cobo.app.screen.ProfileDateRangeSheet
import com.cobo.app.screen.ProfileFilterState
import com.cobo.app.screen.ProfileFloatingTabBar
import com.cobo.app.screen.ProfileHubContent
import com.cobo.app.screen.ProfileTabState
import com.cobo.app.screen.ProfileTopAppBarSearchBar
import com.cobo.app.screen.ProfileTwoRowBarUnderlay
import com.cobo.app.screen.buildProfileFilterMenuItems
import com.cobo.app.screen.profileFilterMenuSummary
import com.cobo.app.screen.SearchDiscoverState
import com.cobo.app.screen.SearchFilterMenu
import com.cobo.app.screen.SearchResultsSkeleton
import com.cobo.app.screen.SearchResultsState
import com.cobo.app.screen.SearchSkeletonCrossfadeContainer
import com.cobo.app.screen.SearchTab
import com.cobo.app.screen.rememberHotSearchRevealState
import com.cobo.app.screen.TimelineScreen
import com.cobo.app.screen.TimelineScrollHolder
import com.cobo.app.screen.dismissHistoryEditingOnTap
import com.cobo.app.screen.rememberCoverContrast
import com.cobo.app.screen.HotListRefreshContainer
import com.cobo.app.screen.HotListPage
import com.cobo.app.screen.rememberSearchDiscoverState
import com.cobo.app.screen.rememberSearchFilterTabs
import com.cobo.app.screen.rememberSearchResultsState
import com.cobo.app.screen.searchDiscoverItems
import com.cobo.app.screen.searchHorizontalPadding
import com.cobo.app.screen.searchResultsItems
import com.cobo.app.screen.SearchWaterfallResultsGrid
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.ProfileEditDialog
import com.cobo.app.ui.components.navBottomPadding
import io.github.suqi8.coui.kmp.anim.COUIInEase
import io.github.suqi8.coui.kmp.anim.COUIOutEase
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.Badge
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.BottomFloatingAccessoryNavigationBar
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarDefaults
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarItem
import io.github.suqi8.coui.kmp.basic.BottomFloatingRedDot
import io.github.suqi8.coui.kmp.basic.ChipTabDefaults
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.LocalPlatformBottomBarMaterialEnabled
import io.github.suqi8.coui.kmp.basic.LocalScrollToTopController
import io.github.suqi8.coui.kmp.basic.NavigationPopupMenuDefaults
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.popupBottomBarrier
import io.github.suqi8.coui.kmp.basic.SearchBarActionButton
import io.github.suqi8.coui.kmp.basic.SearchResultContainer
import io.github.suqi8.coui.kmp.basic.SearchResultContainerDefaults
import io.github.suqi8.coui.kmp.basic.SearchResultsTransitionState
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.ProvideAppBarMaterialRecorder
import io.github.suqi8.coui.kmp.basic.rememberAppBarVeiledBackdrop
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBar
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.basic.rememberSearchResultsTransitionState
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.isBlurEnabled
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.basic.ArrowUpDown
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.Filter
import io.github.suqi8.coui.kmp.icon.extended.GridView
import io.github.suqi8.coui.kmp.icon.extended.Messages
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.LocalContentColor
import io.github.suqi8.coui.kmp.theme.LocalDismissState
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

internal sealed class FeedTabSpec {
    abstract val key: String
    abstract val position: String
    abstract val label: String
    abstract val tag: String
    abstract val emptyText: String
    abstract val isFollow: Boolean

    /** 只有中间栏带「更多」菜单：它列的就是「微博中间栏内容」那份选项。 */
    abstract val isCenter: Boolean

    data class Custom(val selection: FeedTabSelection, override val position: String, val guest: Boolean) : FeedTabSpec() {
        override val key: String get() = "${position}_${selection.key}"
        override val label: String
            get() = if (selection.item == FeedTabItem.Messages) "消息" else selection.label
        override val tag: String get() = if (selection.isGroup) {
            "feed_tab_group_${selection.group?.gid.orEmpty()}"
        } else {
            selection.item.tag
        }
        override val isFollow: Boolean get() = false
        override val isCenter: Boolean get() = position == "center"
        override val emptyText: String get() = when {
            selection.isGroup -> "「${selection.label}」还没有内容"
            else -> when (selection.item) {
                FeedTabItem.Follow -> if (guest) "还没有本地关注的人\n在别人主页点「本地关注」，他的微博会出现在这里" else "还没有关注的人"
                FeedTabItem.Circle -> "好友圈还没有内容"
                FeedTabItem.Recommend -> "这里还没有微博"
                FeedTabItem.Hot -> "这里还没有热点微博"
                FeedTabItem.Local -> if (guest) "还没有本地关注的人\n在别人主页点「本地关注」，他的微博会出现在这里" else "还没有本地关注"
                FeedTabItem.Original -> "还没有原创微博"
                FeedTabItem.Special -> "特别关注还没有内容"
                FeedTabItem.Secret -> "还没有悄悄关注的人"
                FeedTabItem.Favorites -> "还没有收藏的微博"
                FeedTabItem.Nearby -> "附近需要定位\n到设置的「附近」里打开定位，或选一座城市"
                FeedTabItem.Messages -> "还没有消息"
                FeedTabItem.Group -> "在顶栏的「更多」里选一个关注分组"
                FeedTabItem.None -> "这里还没有微博"
            }
        }
    }

    data class Follow(val filter: FeedFilter, val guest: Boolean, override val position: String = "center") : FeedTabSpec() {
        override val key: String get() = if (position == "center") "follow" else "${position}_follow"
        override val label: String get() = if (guest) "本地关注" else filter.label
        override val tag: String get() = "feed_tab_follow"
        override val isFollow: Boolean get() = true
        override val isCenter: Boolean get() = position == "center"
        override val emptyText: String get() = if (guest) {
            "还没有本地关注的人\n在别人主页点「本地关注」，他的微博会出现在这里"
        } else {
            filter.emptyText
        }
    }
}

internal fun shouldRefreshOnCenterSwitch(
    autoRefresh: Boolean,
    hasItems: Boolean,
    loaded: Boolean,
    hasError: Boolean,
): Boolean = if (autoRefresh) true else !hasItems && (hasError || loaded)

internal fun shouldAutoRefreshOnLaunch(
    enabled: Boolean,
    alreadyTriggered: Boolean,
    resumedFromSnapshot: Boolean,
): Boolean = enabled && !alreadyTriggered && resumedFromSnapshot

internal fun resolveFeedTabSpecs(
    leftTab: FeedTabSelection,
    centerTab: FeedTabSelection,
    rightTab: FeedTabSelection,
    filter: FeedFilter,
    guest: Boolean,
): List<FeedTabSpec> = buildList {
    // 关注分组是账号里的数据：纯本地模式读不到，这一栏退回「本地关注」。
    fun addColumn(selection: FeedTabSelection, position: String) {
        val effective = if (guest && selection.isGroup) FeedTabSelection(FeedTabItem.Follow) else selection
        when (effective.item) {
            FeedTabItem.None -> Unit
            FeedTabItem.Follow -> add(FeedTabSpec.Follow(filter, guest, position))
            else -> add(FeedTabSpec.Custom(effective, position, guest))
        }
    }
    addColumn(leftTab, "left")
    addColumn(centerTab, "center")
    addColumn(rightTab, "right")
}

@Composable
fun MainShell(nav: NavState) {
    TrackRecomposeCount("main")
    val tab = nav.mainTab
    val bottomBarOrder = App.settings.bottomBarOrder
    LaunchedEffect(tab, bottomBarOrder) {
        if (tab == 1 && BottomBarItem.Messages !in bottomBarOrder) {
            val fallbackTab = when {
                BottomBarItem.Feed in bottomBarOrder -> 0
                BottomBarItem.Profile in bottomBarOrder -> 2
                else -> 0
            }
            nav.setTab(fallbackTab)
        }
    }
    val holder = rememberSaveableStateHolder()
    val blur = blurEffectsEnabled()
    val guest = remember { App.repo.guest }
    val tabUsesOwnBackdrop = tab == 1 && !guest
    val backdrop = rememberOffscreenCachedLayerBackdrop(
        enabled = blur,
        cacheOffscreen = true,
    )
    val messagesTabBackdrop = rememberOffscreenCachedLayerBackdrop(
        enabled = blur && tabUsesOwnBackdrop,
        cacheOffscreen = true,
    )
    val searchBackdrop = rememberLayerBackdrop()
    val scope = rememberCoroutineScope()
    // Both bars float over the three pages, so their edges are reported here and read by
    // anything that has to be placed clear of them (return transitions, popups, snackbars).
    val topBarBounds = remember { TopBarBounds() }
    val searchTopBarBounds = remember { TopBarBounds() }
    val bottomBarBounds = remember { BottomBarBounds() }

    // 纯本地模式：没有账号可读关注流，首页只剩「本地关注」和「推荐」两段，筛选菜单也收起来。
    // 登录 / 退出都会 reset 导航栈，这个值在整个 MainShell 生命周期里不会变。
    val accountOwner = remember { App.repo.session?.uid.orEmpty() }
    LaunchedEffect(Unit) { App.repo.refreshSessionIfStale() }
    val leftTab = App.settings.feedLeftTab
    val centerTab = App.settings.feedCenterTab
    val rightTab = App.settings.feedRightTab
    val minimalTopBar = App.settings.minimalTopBar
    val minimalTopBarTiny = App.settings.minimalTopBarTiny
    val showCenterArrow = App.settings.showFeedCenterArrow
    val feedTopBarAvatar = App.settings.feedTopBarAvatar
    val profileTabAvatar = App.settings.profileTabAvatar

    // 中间栏看哪条流由「中间栏内容」决定，菜单只是把这一项搬到页面上。原来的「筛选」只剩
    // 一份好友流，显示时统一叫「全部」；纯本地模式没有好友流，仍按「本地关注」走。
    val filter = if (guest) FeedFilter.Local else FeedFilter.All
    val friendsStore = remember {
        FeedStore("friends", resumable = true, supportsReverseBrowse = true, snapshotOwner = { accountOwner }) { cursor, force ->
            App.repo.friends(cursor, force)
        }
    }
    val filterStores = remember {
        mapOf(
            FeedFilter.All to friendsStore,
            FeedFilter.Following to friendsStore,
            FeedFilter.Original to FeedStore("original", resumable = true, supportsReverseBrowse = true, snapshotOwner = { accountOwner }) { cursor, force ->
                originalFeed(cursor, force)
            },
            FeedFilter.Unread to FeedStore("unread", snapshotOwner = { accountOwner }) { _, _ -> FeedPage(emptyList(), null) },
            FeedFilter.Favorites to FeedStore("favorites") { cursor, force ->
                App.repo.favorites(cursor, force)
            },
            FeedFilter.Special to FeedStore("special", resumable = true, supportsReverseBrowse = true, snapshotOwner = { accountOwner }) { cursor, force ->
                App.repo.special(cursor, force)
            },
            FeedFilter.Circle to FeedStore("circle", resumable = true, supportsReverseBrowse = true, snapshotOwner = { accountOwner }) { cursor, force ->
                App.repo.circle(cursor, force)
            },
            FeedFilter.Secret to FeedStore("secret", resumable = true, supportsReverseBrowse = true, snapshotOwner = { accountOwner }) { cursor, force ->
                App.repo.secret(cursor, force)
            },
            FeedFilter.Local to FeedStore("local", readOnly = true, resumable = true, supportsReverseBrowse = true, snapshotOwner = { accountOwner }) { cursor, force ->
                App.repo.localFollows(cursor, force)
            },
        )
    }
    val favoritesVersion = App.repo.favoritesVersion
    LaunchedEffect(favoritesVersion) {
        val favStore = filterStores[FeedFilter.Favorites] ?: return@LaunchedEffect
        if (favoritesVersion > 0 && favStore.loaded) favStore.refresh()
    }
    val recommendStore = remember {
        FeedStore(
            key = "102803",
            readOnly = guest,
            resumable = true,
            snapshotOwner = { accountOwner },
            tracksSeen = true,
            filterSeenEnabled = { App.settings.filterSeenRecommend },
            isStatusSeen = { owner, id ->
                App.isRecommendSeenReady() && App.recommendSeen.isSeen(
                    owner,
                    id,
                    RecommendSeenRetention.fromDays(App.settings.recommendSeenRetentionDays).millis,
                )
            },
            onMarkSeen = { owner, ids ->
                if (App.isRecommendSeenReady() && App.settings.filterSeenRecommend) {
                    App.recommendSeen.markSeen(
                        owner,
                        ids,
                        RecommendSeenRetention.fromDays(App.settings.recommendSeenRetentionDays).millis,
                    )
                }
            },
            onAllSeenFiltered = { filtered ->
                App.toast("已过滤 $filtered 条看过的内容，暂无新推荐")
            },
        )
    }
    val hotStore = remember {
        FeedStore(
            key = "discover_hot",
            readOnly = guest,
            resumable = true,
            snapshotOwner = { accountOwner },
            tracksSeen = true,
            filterSeenEnabled = { App.settings.filterSeenRecommend },
            isStatusSeen = { owner, id ->
                App.isRecommendSeenReady() && App.recommendSeen.isSeen(
                    owner,
                    id,
                    RecommendSeenRetention.fromDays(App.settings.recommendSeenRetentionDays).millis,
                )
            },
            onMarkSeen = { owner, ids ->
                if (App.isRecommendSeenReady() && App.settings.filterSeenRecommend) {
                    App.recommendSeen.markSeen(
                        owner,
                        ids,
                        RecommendSeenRetention.fromDays(App.settings.recommendSeenRetentionDays).millis,
                    )
                }
            },
            onAllSeenFiltered = { filtered ->
                App.toast("已过滤 $filtered 条看过的内容，暂无新热点")
            },
        ) { cursor, force ->
            App.repo.discoverHot(cursor = cursor, force = force)
        }
    }
    val circleStore = filterStores.getValue(FeedFilter.Circle)
    val followStore = filterStores.getValue(filter)

    // 关注分组：分组是账号里的数据，gid 不同就是不同的一条流，一组一个 store。
    val groupStores = remember { HashMap<String, FeedStore>() }

    // 附近：坐标来自设备定位或用户选的城市，换位置之后这条流要整条重来。
    val nearbyStore = remember {
        FeedStore("nearby", resumable = true, snapshotOwner = { accountOwner }) { cursor, force ->
            val coords = nearbyCoords(App.context)
            if (coords == null) {
                FeedPage(emptyList(), null)
            } else {
                App.repo.nearby(coords.first.toString(), coords.second.toString(), cursor, force)
            }
        }
    }
    val nearbyLocationKey = "${App.settings.nearbyCustom}:${App.settings.nearbyPlaceName}"
    var lastNearbyLocationKey by remember { mutableStateOf(nearbyLocationKey) }
    LaunchedEffect(nearbyLocationKey) {
        if (nearbyLocationKey != lastNearbyLocationKey) {
            lastNearbyLocationKey = nearbyLocationKey
            nearbyStore.refresh()
        }
    }

    fun storeFor(selection: FeedTabSelection): FeedStore = when (selection.item) {
        FeedTabItem.Follow -> followStore
        FeedTabItem.Circle -> circleStore
        FeedTabItem.Recommend -> recommendStore
        FeedTabItem.Hot -> hotStore
        FeedTabItem.Local -> filterStores.getValue(FeedFilter.Local)
        FeedTabItem.Original -> filterStores.getValue(FeedFilter.Original)
        FeedTabItem.Special -> filterStores.getValue(FeedFilter.Special)
        FeedTabItem.Secret -> filterStores.getValue(FeedFilter.Secret)
        FeedTabItem.Favorites -> filterStores.getValue(FeedFilter.Favorites)
        FeedTabItem.Nearby -> nearbyStore
        FeedTabItem.Messages -> friendsStore
        FeedTabItem.Group -> selection.group?.let { group ->
            groupStores.getOrPut(group.gid) {
                FeedStore("group_${group.gid}", resumable = true, supportsReverseBrowse = true, snapshotOwner = { accountOwner }) { cursor, _ ->
                    App.repo.groupFeed(group.gid, cursor)
                }
            }
        } ?: friendsStore
        FeedTabItem.None -> friendsStore
    }

    // 动态构建主页 Tab 列表：左栏（若非隐藏） + 中间栏（不可隐藏） + 右栏（若非隐藏）
    val feedTabs: List<FeedTabSpec> = remember(leftTab, centerTab, rightTab, filter, guest) {
        resolveFeedTabSpecs(
            leftTab = leftTab,
            centerTab = centerTab,
            rightTab = rightTab,
            filter = filter,
            guest = guest,
        )
    }

    val feedStores = feedTabs.map { spec ->
        when (spec) {
            is FeedTabSpec.Follow -> followStore
            is FeedTabSpec.Custom -> storeFor(spec.selection)
        }
    }
    val feedEmptyTexts = feedTabs.map { it.emptyText }
    val messageTabIndices = remember(feedTabs) {
        feedTabs.mapIndexedNotNull { idx, spec ->
            if (spec is FeedTabSpec.Custom && spec.selection.item == FeedTabItem.Messages) idx else null
        }.toSet()
    }

    // 「更多」菜单里的关注分组。分组列表在网页版，只在打开菜单时取一次（Repo 里还有一层缓存）；
    // 拉不到就只显示内置流，不影响其它栏。
    var feedGroups by remember { mutableStateOf<List<FollowGroup>>(emptyList()) }
    val loadFeedGroups: () -> Unit = {
        if (!guest) {
            scope.launch {
                runCatching { App.repo.followGroups() }
                    .onSuccess { feedGroups = it }
            }
        }
    }
    LaunchedEffect(guest) { loadFeedGroups() }
    val centerOptions = feedCenterMenuOptions(
        groups = feedGroups,
        centerMenuItems = App.settings.centerMenuItems,
        hiddenGroupIds = App.settings.hiddenCenterGroupIds,
        current = centerTab,
    )

    val followIndex = feedTabs.indexOfFirst { it.isFollow }
        .takeIf { it >= 0 }
        ?: feedTabs.indexOfFirst { it.isCenter }.coerceAtLeast(0)
    val initialPage = feedTabs.indexOfFirst { it.key == App.settings.feedTabKey }.takeIf { it >= 0 }
        ?: followIndex

    val feedPager = rememberPagerState(
        initialPage = initialPage.coerceIn(0, (feedTabs.size - 1).coerceAtLeast(0)),
        pageCount = { feedTabs.size },
    )
    var activeFeedTabKey by remember {
        mutableStateOf(feedTabs.getOrNull(feedPager.currentPage)?.key ?: App.settings.feedTabKey)
    }
    LaunchedEffect(feedPager.currentPage) {
        val currentTab = feedTabs.getOrNull(feedPager.currentPage)
        if (currentTab != null) {
            activeFeedTabKey = currentTab.key
            App.settings.applyFeedTabKey(currentTab.key)
            val legacyKind = when {
                currentTab.isFollow -> 1
                currentTab is FeedTabSpec.Custom && currentTab.selection.item == FeedTabItem.Circle -> 0
                else -> 2
            }
            App.settings.applyFeedTab(legacyKind)
        }
    }

    LaunchedEffect(feedTabs) {
        val targetIdx = feedTabs.indexOfFirst { it.key == activeFeedTabKey }
            .takeIf { it >= 0 }
            ?: followIndex.coerceIn(0, (feedTabs.size - 1).coerceAtLeast(0))
        if (feedPager.currentPage != targetIdx) {
            feedPager.scrollToPage(targetIdx)
        }
        val currentTab = feedTabs.getOrNull(targetIdx)
        if (currentTab != null) {
            activeFeedTabKey = currentTab.key
            App.settings.applyFeedTabKey(currentTab.key)
            val legacyKind = when {
                currentTab.isFollow -> 1
                currentTab is FeedTabSpec.Custom && currentTab.selection.item == FeedTabItem.Circle -> 0
                else -> 2
            }
            App.settings.applyFeedTab(legacyKind)
        }
    }

    val feedHasTabs = feedTabs.size > 1
    var feedSearchExpanded by remember { mutableStateOf(false) }
    val searchFocusGate = remember { SearchFocusGate() }
    var railTopActionBounds by remember { mutableStateOf(IntRect.Zero) }
    val verticalRailActive = LocalVerticalRailActive.current
    val railController = LocalVerticalRailController.current
    val expandedInlineHeader = LocalExpandedInlineHeader.current
    // 折叠态 iPhone Duo 保持原有两行/单行极简顶栏设置，只把底栏搬到右侧竖向栏。
    val useVerticalRailTabsOnly = false
    val useExpandedInlineFeedBar = expandedInlineHeader != null && feedHasTabs
    val feedUsesTwoRowBar = feedHasTabs && !minimalTopBar && !useExpandedInlineFeedBar
    val feedSlotKeys = feedTabs.map { it.position }
    val barDensity = rememberBarDensity()
    val barTitleHeightPx = with(barDensity) { FeedTitleRowHeight.toPx() }
    // The top bar floats over the lists; the first row starts below it and later rows scroll under.
    // 栏钉在自己的密度上，页面按系统密度排版，所以这里要按像素换算回当前密度。
    // 消息 and 我 wear the feed's title row alone, so their bar is exactly one row tall.
    val topBarHeight = if (expandedInlineHeader != null) {
        expandedInlineHeader.totalHeight
    } else {
        pinnedHeight(FeedTitleRowHeight)
    }
    // The feed header is two rows when using the standard segmented bar; minimalTopBar fuses tabs into row 1.
    val feedStatusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val feedTopBarHeight = when {
        useExpandedInlineFeedBar -> expandedInlineHeader.totalHeight
        feedUsesTwoRowBar -> pinnedHeight(
            TwoRowTopAppBarDefaults.segmentBarHeight(firstRowHeight = FeedTitleRowHeight),
        ) + if (verticalRailActive) {
            val camY = LocalVerticalRailCameraCenterY.current
            if (camY != null) (camY - feedStatusTopDp - FeedTitleRowHeight / 2f).coerceAtLeast(0.dp) else 12.dp
        } else 0.dp
        else -> topBarHeight + if (verticalRailActive) {
            val camY = LocalVerticalRailCameraCenterY.current
            if (camY != null) (camY - feedStatusTopDp - FeedTitleRowHeight / 2f).coerceAtLeast(0.dp) else 12.dp
        } else 0.dp
    }
    var feedCollapse by remember { mutableFloatStateOf(0f) }
    val timelineScrollHolder = remember { TimelineScrollHolder() }
    val messagesState = remember { MessagesTabState() }
    val messagesAggregate = !guest && App.settings.messagesAggregatePage
    val messagesAsNotifications = !guest && !messagesAggregate && App.settings.messagesShowNotifications
    var lastMainTabForRefresh by remember { mutableIntStateOf(tab) }
    LaunchedEffect(tab, guest) {
        val switchedToMessages = tab == 1 && lastMainTabForRefresh != 1
        lastMainTabForRefresh = tab
        if (switchedToMessages && !guest && App.settings.autoRefreshOnMessagesSwitch) {
            launch { if (App.isUnreadReady()) App.unread.refresh(force = true) }
            delay(120L)
            App.requestMessagesTop()
        }
    }
    var launchFeedAutoRefreshed by remember { mutableStateOf(false) }
    val startedOnMessages = remember { tab == 1 }
    var launchMessagesAutoRefreshed by remember { mutableStateOf(false) }
    val currentFeedStores by rememberUpdatedState(feedStores)
    val currentMessageTabIndices by rememberUpdatedState(messageTabIndices)
    LaunchedEffect(Unit) {
        if (startedOnMessages && !guest && !launchMessagesAutoRefreshed && App.settings.autoRefreshOnLaunch) {
            launchMessagesAutoRefreshed = true
            launch { if (App.isUnreadReady()) App.unread.refresh(force = true) }
            delay(120L)
            App.requestMessagesTop()
        }
    }
    LaunchedEffect(tab, guest) {
        if (tab != 0 || launchFeedAutoRefreshed) return@LaunchedEffect
        if (!App.settings.autoRefreshOnLaunch) {
            launchFeedAutoRefreshed = true
            return@LaunchedEffect
        }
        val page = feedPager.currentPage.coerceIn(0, (currentFeedStores.size - 1).coerceAtLeast(0))
        if (page in currentMessageTabIndices) {
            launchFeedAutoRefreshed = true
            if (!guest) {
                scope.launch { if (App.isUnreadReady()) App.unread.refresh(force = true) }
                scope.launch {
                    delay(120L)
                    App.requestMessagesTop()
                }
            }
            return@LaunchedEffect
        }
        val targetStore = currentFeedStores.getOrNull(page) ?: run {
            launchFeedAutoRefreshed = true
            return@LaunchedEffect
        }
        targetStore.loadInitial()
        val shouldRefresh = shouldAutoRefreshOnLaunch(
            enabled = App.settings.autoRefreshOnLaunch,
            alreadyTriggered = launchFeedAutoRefreshed,
            resumedFromSnapshot = targetStore.resumed,
        )
        launchFeedAutoRefreshed = true
        if (shouldRefresh) {
            scope.launch { targetStore.refresh() }
        }
    }
    var embeddedNotifListState by remember { mutableStateOf<LazyListState?>(null) }
    var embeddedNotifTab by remember { mutableStateOf(NotificationTab.AtWeibo) }
    val profileTabState = remember { ProfileTabState() }
    val meCoverTopBarOverlay = rememberCoverTopBarOverlay()
    var editProfileOpen by remember { mutableStateOf(false) }
    val profileListState = rememberLazyListState()
    var profileActiveCover by remember { mutableStateOf<String?>(null) }
    val meStatusBarPx = WindowInsets.statusBars.getTop(LocalDensity.current).toFloat()
    val meTabDockedTopPx = meStatusBarPx + with(barDensity) {
        (FeedTitleRowHeight + TwoRowTopAppBarDefaults.SecondRowGap).toPx()
    }
    val meTabDockedBottomPx = meTabDockedTopPx + with(barDensity) {
        (TabRowDefaults.TabRowWithContourHeight + TwoRowTopAppBarDefaults.SecondRowBottom).toPx()
    }
    val feedWeight = animateFloatAsState(
        targetValue = if (tab == 0) 1f else 0f,
        animationSpec = tween(MainTabFadeMillis),
        label = "mainBarFeedWeight",
    )
    val meWeight = animateFloatAsState(
        targetValue = if (tab == 2) 1f else 0f,
        animationSpec = tween(MainTabFadeMillis),
        label = "mainBarMeWeight",
    )
    val profileScrollAlpha = remember(profileTabState, profileListState, barDensity) {
        {
            val scrolled = profileTabState.effectiveScrollOffsetPx(profileListState)
            AppBarBlurOverlayDefaults.scrollAlpha(scrolled, barDensity)
        }
    }
    val profileScrolledPast by remember(profileScrollAlpha) {
        derivedStateOf { profileScrollAlpha() >= 0.45f }
    }
    val isTopRoute = rememberIsTopRoute(nav)
    val profileCoverContrast = rememberCoverContrast(
        coverUrl = if (guest) null else profileActiveCover,
        topBarHeight = topBarHeight,
        active = tab == 2 && !guest && !profileScrolledPast,
        manageStatusBar = isTopRoute,
    )
    val meTitleColor = if (profileCoverContrast.useWhiteContent) Color.White else COUITheme.colorScheme.onSurface
    var feedSearchQuery by remember { mutableStateOf("") }
    val panelAnimation = App.settings.searchPanelAnimation
    val panelProgress = remember { Animatable(0f) }
    val panelAlpha = remember { Animatable(0f) }
    val panelMounted by remember {
        derivedStateOf {
            feedSearchExpanded || panelProgress.value > 0.001f || panelAlpha.value > 0.001f
        }
    }
    // 搜索面板完全展开稳态后才跳过底层主列表绘制，避免弹簧微振导致 backdrop 反复解绑重挂丢模糊。
    val searchSettledState = remember { mutableStateOf(false) }
    val discoverState = rememberSearchDiscoverState()
    LaunchedEffect(Unit) { discoverState.ensureHotLoaded() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // 首页搜索展开期间锁定标题行不折叠，防止部分折叠或软键盘弹出时挤压/裁切搜索胶囊；收起后恢复跟踪列表滚动。
    // 开启滑动自动隐藏浮动栏时，双行/单行顶栏整条交给 hideProgress 控制收放，标题行不再随列表先折叠，
    // 否则非触顶时上滑恢复只会露出 tab 行而缺标题与搜索按钮。
    // 通过 snapshotFlow 在副作用里监听 feedCollapse，避免列表滚动每像素触发整个 MainShell 顶层重组。
    val autoHideFloatingBars = App.settings.autoHideFloatingBars
    val collapseShown = remember { Animatable(0f) }
    LaunchedEffect(tab, feedSearchExpanded, minimalTopBar, autoHideFloatingBars, barTitleHeightPx) {
        var wasSearchExpanded = feedSearchExpanded
        var initialized = false
        snapshotFlow {
            resolveFeedTitleFoldTarget(
                raw = (feedCollapse / barTitleHeightPx).coerceIn(0f, 1f),
                minimalTopBar = minimalTopBar,
                autoHideFloatingBars = autoHideFloatingBars,
                homeSearchExpanded = tab == 0 && feedSearchExpanded,
            )
        }.collect { target ->
            val searchTransition = !initialized && (wasSearchExpanded != feedSearchExpanded || (feedSearchExpanded && collapseShown.value > 0f))
            initialized = true
            wasSearchExpanded = feedSearchExpanded
            if (abs(target - collapseShown.value) > 0.6f || searchTransition) {
                collapseShown.animateTo(target, tween(MainTabFadeMillis))
            } else {
                collapseShown.snapTo(target)
            }
        }
    }
    val collapsed: () -> Float = { collapseShown.value }

    val homeResultsState = rememberSearchResultsState(scope)
    val searchListState = rememberLazyListState()
    val searchGridState = rememberLazyStaggeredGridState()
    val discoverListState = rememberLazyListState()

    // 搜索面板的两种中间态：关键词还没提交（「建议中」，底下仍是热搜/历史），以及已有结果在显示。
    // 顶栏的筛选行与列表区都读同一份判断，避免两处各写一份后漂移。
    val searchSuggesting =
        feedSearchQuery.isNotBlank() && feedSearchQuery.trim() != homeResultsState.submitted
    val searchShowingResults =
        homeResultsState.submitted.isNotBlank() && !searchSuggesting && feedSearchQuery.isNotBlank()
    var searchFilterMenuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(searchShowingResults) {
        if (!searchShowingResults) searchFilterMenuOpen = false
    }
    LaunchedEffect(feedSearchExpanded, searchShowingResults) {
        if (!feedSearchExpanded || searchShowingResults) searchFocusGate.allowed = false
    }

    // 搜索页发现/结果模式切换交给 SearchResultContainer 编排（含顶栏筛选行同步显隐）；
    // 结果页骨架图与真实内容的切换交给 SearchSkeletonCrossfadeContainer 做原位交叉溶解，
    // 与正文详情/评论区骨架保持一致的零位移 240ms 节奏。
    val searchTransition = rememberSearchResultsTransitionState(
        showingResults = searchShowingResults,
        loading = false,
        queryKey = homeResultsState.submitted,
        spec = SearchResultContainerDefaults.transitionSpec(
            resultsRiseDistance = 0.dp,
            resultsRiseMillis = 160,
            refreshRiseDistance = 0.dp,
            refreshRiseMillis = 0,
        ),
    )

    val openFeedSearch: () -> Unit = {
        searchFocusGate.allowed = false
        discoverState.clearPages()
        discoverState.clearEditing()
        discoverListState.requestScrollToItem(0)
        homeResultsState.clearResults()
        feedSearchQuery = ""
        feedSearchExpanded = true
        AnywhereEngine.onButtonClick(AnywhereButtonTarget.SearchButton)
    }
    DisposableEffect(openFeedSearch) {
        AnywhereEngine.registerOpenSearch(openFeedSearch)
        onDispose { AnywhereEngine.registerOpenSearch(null) }
    }
    val cancelFeedSearch: () -> Unit = {
        searchFocusGate.allowed = false
        searchSettledState.value = false
        keyboard?.hide()
        focusManager.clearFocus()
        discoverState.clearEditing()
        feedSearchExpanded = false
    }
    val closeFeedSearchImmediately: suspend () -> Unit = {
        searchFocusGate.allowed = false
        keyboard?.hide()
        focusManager.clearFocus()
        discoverState.clearEditing()
        homeResultsState.clearResults()
        feedSearchQuery = ""
        feedSearchExpanded = false
        searchSettledState.value = false
        panelProgress.snapTo(0f)
        panelAlpha.snapTo(0f)
    }
    val runHomeSearch: (String, Boolean) -> Unit = { raw, recordHistory ->
        val keyword = raw.trim()
        if (keyword.isNotEmpty()) {
            searchFocusGate.allowed = false
            feedSearchQuery = keyword
            keyboard?.hide()
            focusManager.clearFocus()
            discoverState.clearEditing()
            homeResultsState.runSearch(keyword, discoverState, recordHistory = recordHistory)
        }
    }
    val submitHomeSearch: (String) -> Unit = { raw -> runHomeSearch(raw, true) }
    val submitHotSearch: (String) -> Unit = { raw -> runHomeSearch(raw, false) }

    if (PerfBenchHooks.enabled) {
        SideEffect {
            PerfBenchHooks.activeSearchListState = searchListState
            PerfBenchHooks.openSearch = openFeedSearch
            PerfBenchHooks.submitSearch = submitHomeSearch
            PerfBenchHooks.activeSearchResultsCount = homeResultsState.weibo.count
        }
        LaunchedEffect(nav) {
            if (PerfBenchHooks.benchStarted) return@LaunchedEffect
            PerfBenchHooks.benchStarted = true
            delay(2500L)
            when (PerfBenchHooks.mode) {
                // 只跑转场：不依赖信息流滚动（列表滚动互斥锁偶尔会被页面自己的自动滚动占住）。
                "8" -> {
                    PerfBenchHooks.waitUntil(20_000L) { PerfBenchHooks.sampleExpandTarget != null }
                    PerfBenchHooks.step8Requested = true
                    return@LaunchedEffect
                }
                // 只跑搜索结果页滚动，并对「模糊开 / 关」做一次 A/B，用来确认滚动成本是否来自模糊。
                "5" -> {
                    PerfBenchHooks.waitUntil(20_000L) { PerfBenchHooks.activeFeedListState != null }
                    PerfBenchHooks.openSearch?.invoke()
                    delay(900L)
                    PerfBenchHooks.submitSearch?.invoke("微博")
                    PerfBenchHooks.waitUntil(20_000L) { PerfBenchHooks.activeSearchResultsCount > 0 }
                    delay(700L)
                    com.cobo.app.platform.logDebug(
                        "PerfBench",
                        "step=5_search_scroll_blur_on count=${PerfBenchHooks.activeSearchResultsCount}",
                    )
                    RenderProbe.beginPhase("search_scroll_blur_on")
                    PerfBenchHooks.smoothSwipe(searchListState, 2400f, 1200)
                    delay(150L)
                    PerfBenchHooks.smoothSwipe(searchListState, -1600f, 1000)
                    delay(300L)
                    RenderProbe.beginPhase("search_fling_blur_on")
                    PerfBenchHooks.flingSwipe(searchListState, 3400f, 320)
                    delay(250L)
                    PerfBenchHooks.flingSwipe(searchListState, -3400f, 320)
                    delay(400L)
                    val origBlur = App.settings.blurEffects
                    App.settings.applyBlurEffects(false)
                    delay(600L)
                    com.cobo.app.platform.logDebug("PerfBench", "step=5_search_scroll_blur_off")
                    RenderProbe.beginPhase("search_scroll_blur_off")
                    PerfBenchHooks.smoothSwipe(searchListState, 2400f, 1200)
                    delay(150L)
                    PerfBenchHooks.smoothSwipe(searchListState, -1600f, 1000)
                    delay(300L)
                    RenderProbe.beginPhase("search_fling_blur_off")
                    PerfBenchHooks.flingSwipe(searchListState, 3400f, 320)
                    delay(250L)
                    PerfBenchHooks.flingSwipe(searchListState, -3400f, 320)
                    delay(400L)
                    App.settings.applyBlurEffects(origBlur)
                    delay(600L)
                    RenderProbe.endPhase()
                    com.cobo.app.platform.logDebug("PerfBench", "BENCH_DONE")
                    return@LaunchedEffect
                }
            }
            PerfBenchHooks.waitUntil(10_000L) {
                PerfBenchHooks.activeFeedListState != null && PerfBenchHooks.pickDetailCandidate?.invoke() != null
            }
            val feedPager = PerfBenchHooks.activeFeedPagerState
            val startFeedPage = feedPager?.currentPage ?: 1
            val feedList = PerfBenchHooks.activeFeedListState
            if (feedList != null) {
                com.cobo.app.platform.logDebug("PerfBench", "step=1_feed_baseline start")
                RenderProbe.beginPhase("feed_scroll")
                PerfBenchHooks.smoothSwipe(feedList, 2400f, 1200)
                delay(200L)
                PerfBenchHooks.smoothSwipe(feedList, -1800f, 1000)
                delay(400L)
                com.cobo.app.platform.logDebug("PerfBench", "step=1a_feed_fling")
                RenderProbe.beginPhase("feed_fling")
                PerfBenchHooks.flingSwipe(feedList, 3400f, 320)
                delay(250L)
                PerfBenchHooks.flingSwipe(feedList, -3400f, 320)
                delay(500L)
            }
            if (feedPager != null && feedPager.pageCount >= 2) {
                com.cobo.app.platform.logDebug("PerfBench", "step=1b_feed_pager start pages=${feedPager.pageCount} cur=${feedPager.currentPage}")
                RenderProbe.beginPhase("feed_pager")
                if (feedPager.pageCount >= 3) {
                    feedPager.animateScrollToPage(2)
                    delay(250L)
                    feedPager.animateScrollToPage(0)
                    delay(250L)
                    feedPager.animateScrollToPage(startFeedPage)
                    delay(250L)
                    feedPager.animateScrollToPage(2)
                    delay(250L)
                    feedPager.animateScrollToPage(startFeedPage)
                } else {
                    val other = if (startFeedPage == 0) 1 else 0
                    feedPager.animateScrollToPage(other)
                    delay(250L)
                    feedPager.animateScrollToPage(startFeedPage)
                }
                delay(400L)
            }
            val feedListNow = PerfBenchHooks.activeFeedListState
            val imgPics = PerfBenchHooks.pickImageCandidate?.invoke()
            if (!imgPics.isNullOrEmpty()) {
                com.cobo.app.platform.logDebug("PerfBench", "step=2a_open_images pics=${imgPics.size}")
                RenderProbe.beginPhase("images_push_pop")
                nav.push(Route.Images(imgPics, 0))
                delay(800L)
                nav.pop()
                delay(700L)
            }
            val candidate = PerfBenchHooks.pickDetailCandidate?.invoke()
            if (candidate != null) {
                com.cobo.app.platform.logDebug("PerfBench", "step=2_open_detail id=${candidate.first}")
                RenderProbe.beginPhase("detail_push")
                nav.push(Route.Detail(candidate.first, candidate.second))
                PerfBenchHooks.waitUntil(8_000L) {
                    PerfBenchHooks.activeDetailListState != null && PerfBenchHooks.activeDetailCommentsCount >= 5
                }
                delay(500L)
                val detailList = PerfBenchHooks.activeDetailListState
                if (detailList != null) {
                    com.cobo.app.platform.logDebug("PerfBench", "step=3_detail_comments_scroll start c=${PerfBenchHooks.activeDetailCommentsCount}")
                    RenderProbe.beginPhase("detail_comments_scroll")
                    PerfBenchHooks.smoothSwipe(detailList, 2800f, 1200)
                    delay(150L)
                    PerfBenchHooks.smoothSwipe(detailList, 1600f, 1000)
                    delay(150L)
                    PerfBenchHooks.smoothSwipe(detailList, -1000f, 900)
                    delay(400L)
                }
                if (feedListNow != null) {
                    com.cobo.app.platform.logDebug("PerfBench", "step=4_feed_while_detail_in_comments start")
                    RenderProbe.beginPhase("feed_scroll_while_detail")
                    PerfBenchHooks.smoothSwipe(feedListNow, 2200f, 1100)
                    delay(150L)
                    PerfBenchHooks.smoothSwipe(feedListNow, -1600f, 900)
                    delay(400L)
                    if (detailList != null) {
                        com.cobo.app.platform.logDebug("PerfBench", "step=4b_dual_simultaneous_scroll start")
                        RenderProbe.beginPhase("dual_simultaneous_scroll")
                        kotlinx.coroutines.coroutineScope {
                            launch { PerfBenchHooks.smoothSwipe(feedListNow, 1800f, 1000) }
                            launch { PerfBenchHooks.smoothSwipe(detailList, 1800f, 1000) }
                        }
                        delay(150L)
                        kotlinx.coroutines.coroutineScope {
                            launch { PerfBenchHooks.smoothSwipe(feedListNow, -1400f, 900) }
                            launch { PerfBenchHooks.smoothSwipe(detailList, -1400f, 900) }
                        }
                        delay(400L)
                    }
                }
            }
            com.cobo.app.platform.logDebug("PerfBench", "step=5_open_search_with_detail_in_comments start")
            RenderProbe.beginPhase("search_open")
            PerfBenchHooks.openSearch?.invoke()
            delay(700L)
            com.cobo.app.platform.logDebug("PerfBench", "step=5b_search_discover_scroll start")
            RenderProbe.beginPhase("search_discover_scroll")
            PerfBenchHooks.smoothSwipe(searchListState, 1600f, 1000)
            delay(150L)
            PerfBenchHooks.smoothSwipe(searchListState, -1600f, 900)
            delay(300L)
            PerfBenchHooks.submitSearch?.invoke("微博")
            PerfBenchHooks.waitUntil(10_000L) { PerfBenchHooks.activeSearchResultsCount > 0 }
            delay(600L)
            com.cobo.app.platform.logDebug("PerfBench", "step=6_search_scroll_with_detail_open count=${PerfBenchHooks.activeSearchResultsCount}")
            RenderProbe.beginPhase("search_scroll_with_detail")
            PerfBenchHooks.smoothSwipe(searchListState, 2400f, 1200)
            delay(150L)
            PerfBenchHooks.smoothSwipe(searchListState, -1600f, 1000)
            delay(400L)
            com.cobo.app.platform.logDebug("PerfBench", "step=6b_search_fling_with_detail_open")
            RenderProbe.beginPhase("search_fling_with_detail")
            PerfBenchHooks.flingSwipe(searchListState, 3400f, 320)
            delay(250L)
            PerfBenchHooks.flingSwipe(searchListState, 3400f, 320)
            delay(250L)
            PerfBenchHooks.flingSwipe(searchListState, -3400f, 320)
            delay(500L)
            if (nav.stack.size > 1) {
                com.cobo.app.platform.logDebug("PerfBench", "step=7_pop_detail_then_search_alone")
                RenderProbe.beginPhase("detail_pop")
                nav.pop()
                delay(700L)
                RenderProbe.beginPhase("search_scroll_alone")
                PerfBenchHooks.smoothSwipe(searchListState, 2400f, 1200)
                delay(150L)
                PerfBenchHooks.smoothSwipe(searchListState, -1600f, 1000)
                delay(300L)
                com.cobo.app.platform.logDebug("PerfBench", "step=7b_search_fling_alone")
                RenderProbe.beginPhase("search_fling_alone")
                PerfBenchHooks.flingSwipe(searchListState, 3400f, 320)
                delay(250L)
                PerfBenchHooks.flingSwipe(searchListState, -3400f, 320)
                delay(500L)
            }
            RenderProbe.beginPhase("search_close")
            cancelFeedSearch()
            delay(600L)
            RenderProbe.endPhase()
            PerfBenchHooks.step8Requested = true
        }
    }

    LaunchedEffect(feedSearchExpanded) {
        if (!feedSearchExpanded) searchTopBarBounds.report(0f, 0f)
        if (feedSearchExpanded) {
            searchSettledState.value = false
            scope.launch { discoverState.ensureHotLoaded() }
            // 首帧留给搜索胶囊 120Hz 弹簧与底层静态快照建立，避免与面板组合撞在同一帧。
            withFrameNanos { }
            when (panelAnimation) {
                // 面板从搜索栏下沿往下长出来。
                SearchPanelAnimation.Vertical -> coroutineScope {
                    launch {
                        panelAlpha.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = SearchPanelFadeMillis, easing = COUIInEase),
                        )
                    }
                    launch {
                        panelProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = SearchSpringDamping,
                                stiffness = SearchSpringStiffnessExpand,
                                visibilityThreshold = 0.001f,
                            ),
                        )
                    }
                }
                // 整块面板淡入，没有几何变化。
                SearchPanelAnimation.Fade -> {
                    panelProgress.snapTo(1f)
                    panelAlpha.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = SearchPanelFadeMillis, easing = COUIInEase),
                    )
                }
            }
            if (feedSearchExpanded) {
                searchSettledState.value = true
            }
        } else if (panelProgress.value > 0f || panelAlpha.value > 0f) {
            searchSettledState.value = false
            when (panelAnimation) {
                SearchPanelAnimation.Vertical -> coroutineScope {
                    launch {
                        panelAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(
                                durationMillis = SearchPanelFadeMillis,
                                delayMillis = 200,
                                easing = COUIOutEase,
                            ),
                        )
                    }
                    launch {
                        panelProgress.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(
                                dampingRatio = SearchSpringDamping,
                                stiffness = SearchSpringStiffnessCollapse,
                                visibilityThreshold = 0.001f,
                            ),
                        )
                    }
                }
                SearchPanelAnimation.Fade -> panelAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = SearchPanelFadeMillis, easing = COUIOutEase),
                )
            }
            panelProgress.snapTo(0f)
            if (!feedSearchExpanded) {
                homeResultsState.clearResults()
                feedSearchQuery = ""
                discoverState.clearEditing()
            }
        } else {
            searchSettledState.value = false
        }
    }

    LaunchedEffect(tab) {
        if (tab != 0) searchSettledState.value = false
        if (tab != 0 && (feedSearchExpanded || feedSearchQuery.isNotEmpty() ||
                panelProgress.value > 0f || panelAlpha.value > 0f)
        ) {
            closeFeedSearchImmediately()
        }
    }

    BindSearchSuggestionsEffect(
        state = discoverState,
        query = feedSearchQuery,
        active = tab == 0 && feedSearchExpanded,
        submitted = homeResultsState.submitted,
    )

    val feedPanelCovering = tab == 0 && panelMounted
    val isWaterfall = shouldUseWaterfallFeed(
        isWide = LocalScreenConfig.current.isWide,
        mode = App.settings.landscapeLayoutMode,
    )
    var feedFilterMenuExpanded by remember { mutableStateOf(false) }
    var topAvatarMenuOpen by remember { mutableStateOf(false) }
    var bottomBarMenuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(feedSearchExpanded, tab) {
        if (feedSearchExpanded || tab != 0) {
            feedFilterMenuExpanded = false
            topAvatarMenuOpen = false
        }
    }
    val activeFeedSlotKey = feedSlotKeys.getOrElse(feedPager.currentPage) { feedPager.currentPage.toString() }
    val activeProfileTarget = if (tab >= 2) profileTabState.activeScrollTargetOrNull() else null
    val activeMainListState = when (tab) {
        0 -> if (isWaterfall) null else timelineScrollHolder.listStateFor(activeFeedSlotKey)
        1 -> if (guest) null else if (messagesAggregate || !messagesAsNotifications) messagesState.listState else embeddedNotifListState
        else -> if (activeProfileTarget != null) null else profileListState
    }
    val mainTopSafeZone = if (tab == 0) FeedTitleRowHeight + 8.dp else 16.dp
    val waterfallMode = tab == 0 && isWaterfall
    val mainBarScroll = rememberFloatingBarScrollController(
        enabled = autoHideFloatingBars,
        forceShow = feedSearchExpanded || panelMounted || feedFilterMenuExpanded || bottomBarMenuOpen || topAvatarMenuOpen,
        hasScrollTarget = waterfallMode || activeProfileTarget != null || activeMainListState != null,
        isNearTop = { topSafeZonePx ->
            when {
                waterfallMode -> {
                    timelineScrollHolder.isNearTopFor(activeFeedSlotKey, waterfall = true, topSafeZonePx = topSafeZonePx)
                }
                activeProfileTarget != null -> {
                    activeProfileTarget.firstVisibleIndex() == 0 &&
                        activeProfileTarget.firstVisibleOffsetPx() <= topSafeZonePx
                }
                else -> {
                    activeMainListState == null ||
                        (activeMainListState.firstVisibleItemIndex == 0 &&
                            activeMainListState.firstVisibleItemScrollOffset <= topSafeZonePx)
                }
            }
        },
        isScrollInProgress = {
            when {
                waterfallMode -> timelineScrollHolder.isScrollInProgressFor(activeFeedSlotKey, waterfall = true)
                activeProfileTarget != null -> activeProfileTarget.scrollable.isScrollInProgress
                else -> activeMainListState?.isScrollInProgress == true
            }
        },
        stateKey = when {
            waterfallMode -> Triple(tab, activeFeedSlotKey, true)
            activeProfileTarget != null -> activeProfileTarget.scrollable
            else -> activeMainListState
        },
        topSafeZone = mainTopSafeZone,
    )
    LaunchedEffect(tab, feedPager.currentPage) { mainBarScroll.show() }
    val mainBarHideProgress = mainBarScroll.hideProgress
    LaunchedEffect(mainBarHideProgress) {
        snapshotFlow { mainBarHideProgress.value > 0.5f }
            .distinctUntilChanged()
            .collect { shouldClose ->
                if (shouldClose) topAvatarMenuOpen = false
            }
    }
    val bottomBarHidden by remember(mainBarHideProgress) {
        derivedStateOf { mainBarHideProgress.value >= FloatingBarNonInteractiveThreshold }
    }

    ReportPaneScrolling(
        inDetailPane = false,
        active = activeMainListState?.isScrollInProgress == true ||
            activeProfileTarget?.scrollable?.isScrollInProgress == true ||
            (tab == 0 && isWaterfall && timelineScrollHolder.isScrollInProgressFor(activeFeedSlotKey, waterfall = true)),
    )
    SearchTransitionPerfTracker(
        tab = tab,
        panelMounted = panelMounted,
        searchSettledState = searchSettledState,
        feedSearchExpanded = feedSearchExpanded,
        searchShowingResults = searchShowingResults,
    )

    val activeUid = App.repo.session?.uid.orEmpty()
    var profileAvatarUrl by remember(activeUid, guest) {
        mutableStateOf(
            if (guest || activeUid.isBlank()) null
            else App.store.accounts().firstOrNull { it.uid == activeUid }?.avatar?.takeIf { it.isNotBlank() },
        )
    }
    LaunchedEffect(activeUid, guest, profileTabAvatar, feedTopBarAvatar) {
        if (guest || (!profileTabAvatar && !feedTopBarAvatar) || activeUid.isBlank() || !profileAvatarUrl.isNullOrBlank()) {
            return@LaunchedEffect
        }
        val fetched = runCatching { App.repo.profile(activeUid) }.getOrNull() ?: return@LaunchedEffect
        val avatar = fetched.avatar.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        profileAvatarUrl = avatar
        App.store.accounts().firstOrNull { it.uid == activeUid }?.let { existing ->
            App.store.saveAccount(
                existing.copy(
                    name = fetched.name.ifBlank { existing.name },
                    avatar = avatar,
                ),
            )
        }
    }
    LaunchedEffect(activeUid, guest) {
        if (guest || activeUid.isBlank()) return@LaunchedEffect
        App.profileUpdatedEvents.collect { updated ->
            if (updated.id == activeUid && updated.avatar.isNotBlank()) {
                profileAvatarUrl = updated.avatar
            }
        }
    }

    val handleCenterSelected: (FeedTabSelection) -> Unit = { selection ->
        feedFilterMenuExpanded = false
        App.settings.applyFeedCenterTab(selection)
        val target = storeFor(selection)
        if (shouldRefreshOnCenterSwitch(
                autoRefresh = App.settings.autoRefreshOnGroupSwitch,
                hasItems = target.items.isNotEmpty(),
                loaded = target.loaded,
                hasError = target.error != null,
            )
        ) {
            // UNDISPATCHED 让 refreshing 立即置位，避免随后的 LaunchedEffect(store) 重复触发 loadInitial。
            scope.launch(start = CoroutineStart.UNDISPATCHED) { target.refresh() }
        }
        val targetPage = if (leftTab.item != FeedTabItem.None) 1 else 0
        scope.launch { feedPager.animateScrollToPage(targetPage) }
    }

    val openSpecialFeed: () -> Unit = {
        feedFilterMenuExpanded = false
        val specialPageIndex = feedTabs.indexOfFirst { spec ->
            spec is FeedTabSpec.Custom && spec.selection.item == FeedTabItem.Special
        }
        if (specialPageIndex >= 0) {
            val target = storeFor(FeedTabSelection(FeedTabItem.Special))
            scope.launch(start = CoroutineStart.UNDISPATCHED) { target.refresh() }
            scope.launch { feedPager.animateScrollToPage(specialPageIndex) }
        } else {
            val specialSelection = FeedTabSelection(FeedTabItem.Special)
            App.settings.applyFeedCenterTab(specialSelection)
            val target = storeFor(specialSelection)
            scope.launch(start = CoroutineStart.UNDISPATCHED) { target.refresh() }
            val targetPage = if (leftTab.item != FeedTabItem.None) 1 else 0
            scope.launch { feedPager.animateScrollToPage(targetPage) }
        }
    }
    LaunchedEffect(feedTabs, guest) {
        if (!guest && App.consumePendingSpecialFeed()) {
            openSpecialFeed()
        }
        App.specialFeedEvents.collect {
            if (!guest) {
                App.consumePendingSpecialFeed()
                openSpecialFeed()
            }
        }
    }

    var mainShellBounds by remember { mutableStateOf(IntRect.Zero) }
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { mainShellBounds = it.boundsInRoot().roundToIntRect() },
    ) {
        val feedScrollAlpha = remember(feedPager, feedSlotKeys, timelineScrollHolder, barDensity, feedHasTabs, feedUsesTwoRowBar, isWaterfall) {
            {
                if (feedHasTabs) {
                    twoRowPagerScrollAlpha(
                        pagerState = feedPager,
                        pageCount = feedSlotKeys.size,
                        density = barDensity,
                        contentGap = if (feedUsesTwoRowBar) 16.dp else 0.dp,
                    ) { idx ->
                        val slotKey = feedSlotKeys.getOrElse(idx) { idx.toString() }
                        if (isWaterfall && idx !in messageTabIndices) {
                            timelineScrollHolder.gridStateFor(slotKey).topBarScrollPx()
                        } else {
                            timelineScrollHolder.listStateFor(slotKey).topBarScrollPx()
                        }
                    }
                } else {
                    val slotKey = feedSlotKeys.getOrElse(feedPager.currentPage) { feedPager.currentPage.toString() }
                    if (isWaterfall && feedPager.currentPage !in messageTabIndices) {
                        staggeredGridScrollAlpha(timelineScrollHolder.gridStateFor(slotKey), barDensity)
                    } else {
                        listScrollAlpha(timelineScrollHolder.listStateFor(slotKey), barDensity)
                    }
                }
            }
        }

        val shellBackdropActive by remember(blur, tabUsesOwnBackdrop, feedWeight, meWeight) {
            derivedStateOf {
                blur && (!tabUsesOwnBackdrop || feedWeight.value > 0.0005f || meWeight.value > 0.0005f)
            }
        }
        // C30: 切入消息时先采样两页正在淡入淡出的画面，外层停止录制后再切到消息页。
        val activeBottomBarBackdrop = if (tabUsesOwnBackdrop && !shellBackdropActive) messagesTabBackdrop else backdrop
        val feedTopStripHost = rememberSharedTopStripBackdrop(
            source = backdrop,
            enabled = shellBackdropActive && !feedSearchExpanded,
            stripHeightPx = {
                with(barDensity) { (feedTopBarHeight + AppBarBlurOverlayDefaults.ExtraHeight + 16.dp).roundToPx() }
            },
        )
        val sharedTopBarSourceBackdrop = feedTopStripHost.backdrop

        val feedTopBarBackdrop = rememberAppBarVeiledBackdrop(
            scrollFraction = feedScrollAlpha,
            containerColor = pageContainerColor(),
            backdrop = sharedTopBarSourceBackdrop,
        ) ?: sharedTopBarSourceBackdrop
        val meTopBarBackdrop = rememberAppBarVeiledBackdrop(
            scrollFraction = profileScrollAlpha,
            containerColor = pageContainerColor(),
            backdrop = sharedTopBarSourceBackdrop,
        ) ?: sharedTopBarSourceBackdrop

        // 搜索面板完全展开稳态后在绘制阶段跳过 Layer 1~3 blit，避免多层模糊同帧并发；
        // ExitSnapshotHost 仅包裹 Layer 1（主内容），防止将顶栏/底栏原生模糊视图录进离屏层。
        Box(
            Modifier
                .fillMaxSize()
                .drawWithContent { if (!(tab == 0 && searchSettledState.value)) drawContent() },
        ) {
            // Both bars float over the page, so their live edges are reported and read by
            // anything that has to be placed clear of them.
            CompositionLocalProvider(
                LocalTopBarBounds provides topBarBounds,
                LocalBottomBarBounds provides bottomBarBounds,
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(mainBarScroll.connection)
                        .let { mod ->
                            if (shellBackdropActive) mod.recordTopStrip(feedTopStripHost) else mod
                        }
                        .layerBackdropIf(shellBackdropActive, backdrop)
                        .drawWithContent {
                            drawContent()
                            bottomBarBounds.returningCard?.invoke(this)
                        }
                        .then(if (feedPanelCovering) Modifier.clearAndSetSemantics {} else Modifier),
                ) {
                    ExitSnapshotHost(
                        exiting = feedPanelCovering,
                        hasNativeView = false,
                    ) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(pageSurfaceColor()),
                        ) {
                WallpaperBackdropLayer()
                val mainDualPaneGeo = LocalMainShellDualPaneGeometry.current
                CompositionLocalProvider(LocalBackdrop provides if (blur) backdrop else null) {
                    val wallpaperActive = LocalFeedWallpaperActive.current
                    val surfaceBg = pageSurfaceColor()
                    val visitedTabs = remember { mutableStateListOf<Int>() }
                    if (tab !in visitedTabs) visitedTabs.add(tab)
                    var activeTab by remember { mutableIntStateOf(tab) }
                    var prevTab by remember { mutableIntStateOf(-1) }
                    val enterAlpha = remember { Animatable(1f) }
                    LaunchedEffect(tab) {
                        if (tab != activeTab) {
                            val reverseMidFade = !wallpaperActive && tab == prevTab && enterAlpha.value < 0.999f
                            val startAlpha = if (reverseMidFade) (1f - enterAlpha.value).coerceIn(0f, 1f) else 0f
                            val durationMs = ((1f - startAlpha) * MainTabFadeMillis).roundToInt().coerceAtLeast(1)
                            prevTab = activeTab
                            activeTab = tab
                            enterAlpha.snapTo(startAlpha)
                            enterAlpha.animateTo(1f, tween(durationMs))
                            prevTab = -1
                        }
                    }
                    Box(Modifier.fillMaxSize()) {
                        visitedTabs.forEach { page ->
                            key(page) {
                                val isActive = page == activeTab
                                val isPrev = page == prevTab
                                val pageMounted = isActive || isPrev
                                val isSelected = page == tab
                                val pageDualPane = page != 0 && mainDualPaneGeo != null
                                val useSingleLayerOpaqueFade = !wallpaperActive && isActive && isPrev.not() && prevTab != -1
                                Layout(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(if (isActive) 1f else 0f)
                                        .graphicsLayer {
                                            alpha = when {
                                                isActive -> enterAlpha.value
                                                isPrev -> if (wallpaperActive) (1f - enterAlpha.value) else 1f
                                                else -> 0f
                                            }
                                        }
                                        .then(if (!isSelected) Modifier.clearAndSetSemantics {} else Modifier),
                                    content = {
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .then(
                                                    if (useSingleLayerOpaqueFade) Modifier.background(surfaceBg) else Modifier,
                                                ),
                                        ) {
                                            val contentModifier = if (pageDualPane) {
                                                Modifier
                                                    .align(Alignment.CenterStart)
                                                    .width(mainDualPaneGeo.leftPaneWidth)
                                                    .fillMaxHeight()
                                                    .clipToBounds()
                                            } else {
                                                Modifier.fillMaxSize()
                                            }
                                            Box(contentModifier) {
                                                val tabBody: @Composable () -> Unit = {
                                                    holder.SaveableStateProvider(page) {
                                                        when (page) {
                                                            0 -> TimelineScreen(
                                                                nav = nav,
                                                                pagerState = feedPager,
                                                                stores = feedStores,
                                                                emptyTexts = feedEmptyTexts,
                                                                followStore = followStore,
                                                                recommendStore = recommendStore,
                                                                topInset = feedTopBarHeight,
                                                                onScrollOffset = { feedCollapse = it },
                                                                syncTopFold = !minimalTopBar,
                                                                slotKeys = feedSlotKeys,
                                                                scrollHolder = timelineScrollHolder,
                                                                messageTabIndices = messageTabIndices,
                                                                messagesState = messagesState,
                                                                guest = guest,
                                                            )
                                                            1 -> if (guest) {
                                                                LocalMessagesPlaceholder(nav, topBarHeight)
                                                            } else if (messagesAggregate) {
                                                                MessagesAggregateScreen(
                                                                    nav = nav,
                                                                    topInset = topBarHeight,
                                                                    state = messagesState,
                                                                    embeddedInMainBar = true,
                                                                    contentBackdrop = messagesTabBackdrop,
                                                                )
                                                            } else if (messagesAsNotifications) {
                                                                NotificationsScreen(
                                                                    nav = nav,
                                                                    embeddedInMainBar = true,
                                                                    messagesState = messagesState,
                                                                    onActiveListStateChange = { embeddedNotifListState = it },
                                                                    onActiveTabChange = { embeddedNotifTab = it },
                                                                    contentBackdrop = messagesTabBackdrop,
                                                                )
                                                            } else {
                                                                MessagesScreen(
                                                                    nav = nav,
                                                                    topInset = topBarHeight,
                                                                    state = messagesState,
                                                                    contentBackdrop = messagesTabBackdrop,
                                                                )
                                                            }
                                                            else -> if (guest) LocalHome(
                                                                nav = nav,
                                                                topInset = topBarHeight,
                                                                extraBottom = FloatingBarContentGap,
                                                                listState = profileListState,
                                                            ) else CompositionLocalProvider(LocalCoverTopBarOverlay provides meCoverTopBarOverlay) {
                                                                if (!App.settings.profileShowStatuses) ProfileHubContent(
                                                                    nav = nav,
                                                                    guest = false,
                                                                    modifier = Modifier.fillMaxSize(),
                                                                    topInset = topBarHeight,
                                                                    extraBottom = FloatingBarContentGap,
                                                                    listState = profileListState,
                                                                    state = profileTabState,
                                                                    onActiveCover = { profileActiveCover = it },
                                                                    onEditProfile = { editProfileOpen = true },
                                                                    carouselActive = tab == 2 && isTopRoute,
                                                                ) else ProfileContent(
                                                                    nav = nav,
                                                                    uid = null,
                                                                    modifier = Modifier.fillMaxSize(),
                                                                    topInset = topBarHeight,
                                                                    tabDockedTopPx = meTabDockedTopPx,
                                                                    tabDockedBottomPx = meTabDockedBottomPx,
                                                                    extraBottom = FloatingBarContentGap,
                                                                    listState = profileListState,
                                                                    state = profileTabState,
                                                                    onActiveCover = { profileActiveCover = it },
                                                                    onEditProfile = { editProfileOpen = true },
                                                                    carouselActive = tab == 2 && isTopRoute,
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                                if (pageDualPane) {
                                                    CompositionLocalProvider(
                                                        LocalVerticalRailActive provides mainDualPaneGeo.leftPaneVerticalRailActive,
                                                        LocalConsumedSideSafePadding provides mainDualPaneGeo.leftPaneConsumedSideSafe,
                                                        LocalExpandedInlineHeader provides mainDualPaneGeo.leftPaneExpandedInlineHeader,
                                                        LocalVerticalRailBleedSlot provides null,
                                                        content = tabBody,
                                                    )
                                                } else {
                                                    tabBody()
                                                }
                                            }
                                        }
                                    },
                                ) { measurables, constraints ->
                                    val placeable = measurables.first().measure(constraints)
                                    layout(placeable.width, placeable.height) {
                                        if (pageMounted) placeable.place(0, 0)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
            }
        }

        // Layer 2: 顶栏模糊材质层 + 首页分段标签行（在搜索面板之下，展开时会被面板盖住）。
        CompositionLocalProvider(
            LocalBackdrop provides if (blur) sharedTopBarSourceBackdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                if (useExpandedInlineFeedBar && tab == 0) {
                    AppBarSurface(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(feedTopBarHeight)
                            .reportTopBarBottom(topBarBounds),
                        containerColor = pageContainerColor(),
                        scrollFraction = feedScrollAlpha,
                    ) {}
                } else {
                MainBarUnderlay(
                    tab = tab,
                    messagesAsNotifications = messagesAsNotifications,
                    feedPager = feedPager,
                    feedTabs = feedTabs,
                    minimalTopBar = minimalTopBar,
                    showCenterArrow = showCenterArrow,
                    guest = guest,
                    centerTab = centerTab,
                    centerOptions = centerOptions,
                    collapsed = collapsed,
                    titleHeightPx = barTitleHeightPx,
                    hideProgress = mainBarHideProgress,
                    filterMenuExpanded = feedFilterMenuExpanded,
                    onFilterMenuExpandedChange = { feedFilterMenuExpanded = it },
                    feedScrollAlpha = feedScrollAlpha,
                    feedTopBarLayer = null,
                    meTopBarLayer = null,
                    messagesState = messagesState,
                    profileTabState = profileTabState,
                    feedWeight = feedWeight,
                    meWeight = meWeight,
                    meTabDockedTopPx = meTabDockedTopPx,
                    profileScrollAlpha = profileScrollAlpha,
                    searchExpanded = feedSearchExpanded,
                    panelCovering = feedPanelCovering,
                    bounds = topBarBounds,
                    onMenuOpened = loadFeedGroups,
                    onCenterSelected = handleCenterSelected,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                )
                }
            }
        }

        // 「我」页外置分段标签栏：直接挂在根 Box（layerBackdrop 之外），未吸顶前跟随封面下沿且保持整颗胶囊可点。
        val meDualPaneGeo = LocalMainShellDualPaneGeometry.current
        val meFloatingTabMounted by remember(tab, meWeight) {
            derivedStateOf { tab == 2 || meWeight.value > 0.001f }
        }
        if (meFloatingTabMounted && !guest && App.settings.profileShowStatuses && profileTabState.usingTabbedLayout) {
            ProfileFloatingTabBar(
                tabState = profileTabState,
                tabDockedTopPx = meTabDockedTopPx,
                backdrop = if (blur) meTopBarBackdrop else null,
                row1Alpha = { (meWeight.value * profileScrollAlpha()).coerceIn(0f, 1f) },
                interactive = tab == 2 && !feedPanelCovering && !bottomBarMenuOpen,
                modifier = Modifier
                    .then(
                        if (meDualPaneGeo != null) {
                            Modifier.align(Alignment.TopStart).width(meDualPaneGeo.leftPaneWidth)
                        } else {
                            Modifier
                        },
                    )
                    .graphicsLayer { alpha = meWeight.value }
                    .then(if (tab != 2 || feedPanelCovering) Modifier.clearAndSetSemantics {} else Modifier),
            )
        }

        // Layer 3: 悬浮底部导航栏（在面板之下，展开时被面板盖住）。
        val quickSwitchAccount = App.settings.quickSwitchAccount
        val bottomLeftAction = App.settings.bottomLeftAction
        val feedTabTapAction = App.settings.feedTabTapAction
        val dualPaneBottomBarHost = LocalDualPaneBottomBarHost.current
        val bottomBarHeightPxState = remember { mutableIntStateOf(0) }
        val restingBottomBarTopState = remember { mutableFloatStateOf(0f) }
        val restingBottomBarHeightState = remember { mutableFloatStateOf(0f) }
        val bottomBarExtraClearancePx = with(LocalDensity.current) { 24.dp.toPx() }
        val bottomBarActive = !feedPanelCovering && !bottomBarHidden
        val unreadState = if (!guest && App.isUnreadReady()) App.unread.state else UnreadState()
        val messagesUnread = unreadState.messagesBadgeTotal
        val notificationsUnread = unreadState.notificationTotal
        val openMessages = {
            if (messagesAggregate) {
                nav.setTab(1)
            } else {
                val unreadTab = if (!guest && App.isUnreadReady()) {
                    unreadState.firstUnreadTab()
                } else {
                    null
                }
                when {
                    unreadTab == null -> nav.setTab(1)
                    messagesAsNotifications -> {
                        nav.setTab(1)
                        App.requestMessagesNotificationTab(unreadTab)
                    }
                    unreadTab == NotificationTab.DirectMessage -> nav.setTab(1)
                    else -> nav.push(Route.Notifications(unreadTab))
                }
            }
        }
        val triggerBottomBarItemAction: (BottomBarItem) -> Unit = { item ->
            when (item) {
                BottomBarItem.Messages -> openMessages()
                BottomBarItem.Feed -> nav.setTab(0)
                BottomBarItem.Profile -> nav.setTab(2)
                BottomBarItem.Publish -> {
                    if (guest) App.toast("纯本地模式不能发微博，登录后可用") else {
                        nav.push(Route.Publish())
                        AnywhereEngine.onButtonClick(AnywhereButtonTarget.PublishButton)
                    }
                }
                BottomBarItem.Refresh -> {
                    if (tab == 1) App.requestMessagesTop()
                    else {
                        if (tab != 0) nav.setTab(0)
                        App.requestFeedTop(FeedTopAction.RefreshFromAccessory)
                        AnywhereEngine.onButtonClick(AnywhereButtonTarget.RefreshFeed)
                    }
                }
                BottomBarItem.Search -> {
                    if (tab != 0) nav.setTab(0)
                    openFeedSearch()
                }
                BottomBarItem.Notifications -> {
                    if (guest) App.toast("纯本地模式没有消息通知，登录后可用")
                    else nav.push(Route.Notifications())
                }
                BottomBarItem.HotSearch -> nav.push(
                    Route.Container(
                        "106003type=25&t=3&disable_hot=1&filter_type=realtimehot",
                        "热搜榜",
                    ),
                )
                BottomBarItem.Topic -> nav.push(Route.Topic())
                BottomBarItem.Nearby -> {
                    if (guest) App.toast("纯本地模式不能查看附近微博，登录后可用")
                    else nav.push(Route.Nearby)
                }
                BottomBarItem.Favorites -> nav.push(Route.Favorites)
                BottomBarItem.ReadLater -> nav.push(Route.ReadLater)
                BottomBarItem.History -> nav.push(Route.History)
                BottomBarItem.MyLikes -> {
                    if (guest) App.toast("纯本地模式不能查看赞过的微博，登录后可用")
                    else nav.push(Route.MyLikes)
                }
                BottomBarItem.Drafts -> nav.push(Route.Drafts)
                BottomBarItem.MyStatuses -> {
                    if (guest) App.toast("纯本地模式没有个人主页，登录后可用")
                    else nav.push(Route.Profile(null))
                }
                BottomBarItem.Accounts -> nav.push(Route.Accounts)
                BottomBarItem.Settings -> nav.push(Route.Settings)
                BottomBarItem.SettingsSearch -> nav.push(Route.SettingsSearch)
                BottomBarItem.BottomBarOrderSettings -> nav.push(Route.BottomBarOrderSettings)
                BottomBarItem.AnywhereSettings -> nav.push(Route.AnywhereSettings)
                BottomBarItem.ContentFilter -> nav.push(Route.ContentFilterSettings)
                BottomBarItem.About -> nav.push(Route.About)
                BottomBarItem.Changelog -> nav.push(Route.Changelog)
            }
        }
        val triggerBottomLeftAction: (BottomLeftAction) -> Unit = { action ->
            if (!feedPanelCovering && !bottomBarHidden) {
                if (action == BottomLeftAction.Anywhere) {
                    AnywhereEngine.onFusionBallClick(
                        AnywhereContext(route = nav.stack.lastOrNull { !it.exiting }?.route),
                    )
                } else {
                    triggerBottomBarItemAction(action.bottomBarItem)
                }
            }
        }
        val floatingBottomBarSlot: @Composable () -> Unit = {
            PinnedBarDensity {
                var bottomBarHeightPx by bottomBarHeightPxState
                var restingBottomBarTop by restingBottomBarTopState
                var restingBottomBarHeight by restingBottomBarHeightState
                // 外层容器不随 graphicsLayer 平移，始终向页面汇报静止态底栏坐标，
                // 避免恢复动画刚起步时将屏幕外的临时位置写进 bottomBarBounds。
                Box(
                    Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            val barTop = coords.positionInRoot().y
                            val barHeight = coords.size.height.toFloat()
                            if (barHeight > 0f && (restingBottomBarTop != barTop || restingBottomBarHeight != barHeight)) {
                                restingBottomBarTop = barTop
                                restingBottomBarHeight = barHeight
                            }
                        },
                ) {
                    FloatingBottomBar(
                        tab = tab,
                        guest = guest,
                        messagesAsNotifications = messagesAsNotifications,
                        itemOrder = bottomBarOrder,
                        alwaysShowEndBall = App.settings.alwaysShowBottomEndBall,
                        profileBottomLeftSearch = App.settings.profileBottomLeftSearch,
                        showHomeBottomLeftBall = App.settings.showHomeBottomLeftBall,
                        showMessagesBottomLeftBall = App.settings.showMessagesBottomLeftBall,
                        messagesUnread = messagesUnread,
                        notificationsUnread = notificationsUnread,
                        unreadState = unreadState,
                        currentNotificationTab = if (messagesAsNotifications) embeddedNotifTab else null,
                        onSelectNotificationTab = { targetTab ->
                            if (bottomBarActive) {
                                if (messagesAsNotifications) {
                                    App.requestMessagesNotificationTab(targetTab)
                                } else {
                                    nav.push(Route.Notifications(targetTab))
                                }
                            }
                        },
                        onTab = { target ->
                            if (bottomBarActive) {
                                if (target == 1) openMessages() else nav.setTab(target)
                            }
                        },
                        feedTabTapAction = feedTabTapAction,
                        bottomLeftAction = bottomLeftAction,
                        onBottomLeftClick = { triggerBottomLeftAction(bottomLeftAction) },
                        onBottomLeftActionTrigger = { action ->
                            triggerBottomLeftAction(action)
                        },
                        onBottomLeftPinSelect = { selected ->
                            App.settings.applyBottomLeftAction(selected)
                        },
                        onOpenSettings = {
                            if (bottomBarActive) nav.push(Route.Settings)
                        },
                        onOpenBottomBarSettings = {
                            if (bottomBarActive) nav.push(Route.BottomBarOrderSettings)
                        },
                        onOpenSettingsSearch = {
                            if (bottomBarActive) nav.push(Route.SettingsSearch)
                        },
                        menuEnabled = bottomBarActive,
                        onMenuExpandedChange = { bottomBarMenuOpen = it },
                        onFeedAction = { action ->
                            if (bottomBarActive) {
                                mainBarScroll.show()
                                App.requestFeedTop(action)
                            }
                        },
                        onPublish = {
                            if (bottomBarActive) {
                                if (guest) App.toast("纯本地模式不能发微博，登录后可用") else {
                                    nav.push(Route.Publish())
                                    AnywhereEngine.onButtonClick(AnywhereButtonTarget.PublishButton)
                                }
                            }
                        },
                        onItemAction = { item ->
                            if (bottomBarActive) triggerBottomBarItemAction(item)
                        },
                        profileAvatarUrl = if (profileTabAvatar && !guest) profileAvatarUrl else null,
                        profileOverflowMenu = if (quickSwitchAccount && bottomBarActive) {
                            {
                                ProfileQuickSwitchMenu(
                                    guest = guest,
                                    onSwitchAccount = { account ->
                                        App.repo.switchAccount(account)
                                        nav.reset(Route.Main)
                                    },
                                    onAddAccount = { nav.push(Route.SmsLogin(addAccount = true)) },
                                    onManageAccounts = { nav.push(Route.Accounts) },
                                )
                            }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { bottomBarHeightPx = it.height }
                            .graphicsLayer {
                                val hp = mainBarHideProgress.value.coerceIn(0f, 1f)
                                val travel = if (bottomBarHeightPx > 0) bottomBarHeightPx.toFloat() else bottomBarExtraClearancePx * 5f
                                translationY = hp * (travel + bottomBarExtraClearancePx)
                                alpha = (1f - hp * 1.25f).coerceIn(0f, 1f)
                            }
                            .drawWithContent {
                                // 滑出透明时跳过底栏 MetaBallSurface 模糊绘制，保留图层常驻（C1, C2）。
                                if (mainBarHideProgress.value < 0.8f) drawContent()
                            }
                            .then(if (!bottomBarActive) Modifier.clearAndSetSemantics {} else Modifier),
                    )
                }
            }
        }
        SideEffect {
            if (dualPaneBottomBarHost != null) {
                dualPaneBottomBarHost.content = if (!verticalRailActive && !feedPanelCovering) {
                    floatingBottomBarSlot
                } else {
                    null
                }
                dualPaneBottomBarHost.leftPaneBackdrop = if (blur && !feedPanelCovering) activeBottomBarBackdrop else null
            }
        }
        DisposableEffect(dualPaneBottomBarHost) {
            onDispose {
                if (dualPaneBottomBarHost != null) {
                    dualPaneBottomBarHost.content = null
                    dualPaneBottomBarHost.leftPaneBackdrop = null
                }
            }
        }
        CompositionLocalProvider(
            LocalBackdrop provides if (blur) activeBottomBarBackdrop else null,
            // C30: 底栏严禁启用 ColorOS 原生材质，避免“更多”菜单开合引起外层 backdrop 录制切换时闪烁。
            LocalPlatformBottomBarMaterialEnabled provides false,
        ) {
            PinnedBarDensity {
                LaunchedEffect(bottomBarActive, restingBottomBarTopState.floatValue, restingBottomBarHeightState.floatValue) {
                    if (bottomBarActive && restingBottomBarHeightState.floatValue > 0f) {
                        bottomBarBounds.report(restingBottomBarTopState.floatValue, restingBottomBarHeightState.floatValue)
                    } else {
                        bottomBarBounds.clear()
                    }
                }
                if (verticalRailActive && railController != null && LocalBackRouteIsTop.current) {
                    val railOwnerKey = "main_shell"
                    val railOwnerToken = remember { Any() }
                    val railAccessorySpec = remember(
                        tab,
                        guest,
                        messagesAsNotifications,
                        bottomBarOrder,
                        App.settings.alwaysShowBottomEndBall,
                        App.settings.profileBottomLeftSearch,
                        App.settings.showHomeBottomLeftBall,
                        App.settings.showMessagesBottomLeftBall,
                    ) {
                        resolveBottomBarAccessories(
                            tab = tab,
                            guest = guest,
                            messagesAsNotifications = messagesAsNotifications,
                            itemOrder = bottomBarOrder,
                            alwaysShowEndBall = App.settings.alwaysShowBottomEndBall,
                            profileBottomLeftSearch = App.settings.profileBottomLeftSearch,
                            showHomeBottomLeftBall = App.settings.showHomeBottomLeftBall,
                            showMessagesBottomLeftBall = App.settings.showMessagesBottomLeftBall,
                        )
                    }
                    var railFusionMenuOpen by remember { mutableStateOf(false) }
                    var railMessagesMoreOpen by remember { mutableStateOf(false) }
                    var railEndMoreOpen by remember { mutableStateOf(false) }
                    var railFusionBounds by remember { mutableStateOf(IntRect.Zero) }
                    var railEndBounds by remember { mutableStateOf(IntRect.Zero) }
                    LaunchedEffect(railFusionMenuOpen, railMessagesMoreOpen, railEndMoreOpen) {
                        bottomBarMenuOpen = railFusionMenuOpen || railMessagesMoreOpen || railEndMoreOpen
                    }
                    LaunchedEffect(tab, messagesAsNotifications) {
                        railFusionMenuOpen = false
                        railMessagesMoreOpen = false
                        railEndMoreOpen = false
                    }
                    LaunchedEffect(railAccessorySpec.showStartAccessory, railAccessorySpec.leftMode) {
                        if (!railAccessorySpec.showStartAccessory || railAccessorySpec.leftMode != BottomLeftBallMode.PinnedAction) {
                            railFusionMenuOpen = false
                        }
                        if (!railAccessorySpec.showStartAccessory || railAccessorySpec.leftMode != BottomLeftBallMode.NotificationsMoreMenu) {
                            railMessagesMoreOpen = false
                        }
                    }
                    val openMessagesRail = openMessages
                    val triggerRailItemAction = triggerBottomBarItemAction
                    val railBottomButtons = buildList {
                        // 右侧栏固定槽位从上到下：end (+) / ⚙ → fusion (↻ / ⋮) → [消息 / 微博 / 我]
                        // 「我」页签隐藏 fusion 槽位触发平滑收缩动画，同时把 设置 放进 end 槽位，避免顶栏重复保留右上角图标。
                        if (tab == 2) {
                            add(
                                VerticalRailButton(
                                    icon = COUIIcons.Settings,
                                    contentDescription = "设置",
                                    slotKey = "end",
                                    onClick = { nav.push(Route.Settings) },
                                    onBoundsChanged = { railEndBounds = it },
                                ),
                            )
                        } else {
                            val endItem = railAccessorySpec.trailingItem
                            if (railAccessorySpec.showEndAccessory && endItem != null) {
                                val hasTrailingMenu = railAccessorySpec.trailingItems.size > 1
                                val endUnread = railAccessorySpec.trailingItems.sumOf { opt ->
                                    when (opt) {
                                        BottomBarItem.Messages -> messagesUnread
                                        BottomBarItem.Notifications -> notificationsUnread
                                        else -> 0
                                    }
                                }
                                add(
                                    VerticalRailButton(
                                        icon = bottomBarItemIcon(endItem, selected = false),
                                        contentDescription = endItem.label,
                                        badgeCount = endUnread,
                                        slotKey = "end",
                                        onClick = {
                                            if (endItem == BottomBarItem.Feed && tab == 0) {
                                                App.requestFeedTop(
                                                    if (feedTabTapAction == FeedTabTapAction.SingleTapTopReturn) FeedTopAction.ToggleTopOrReturn else FeedTopAction.RefreshFromTab,
                                                )
                                            } else {
                                                triggerRailItemAction(endItem)
                                            }
                                        },
                                        onLongClick = if (hasTrailingMenu) {
                                            { railEndMoreOpen = true }
                                        } else {
                                            null
                                        },
                                        onBoundsChanged = { railEndBounds = it },
                                    ),
                                )
                            }
                            if (railAccessorySpec.showStartAccessory) {
                                when (railAccessorySpec.leftMode) {
                                    BottomLeftBallMode.Hidden, BottomLeftBallMode.SettingsSearch -> Unit
                                    BottomLeftBallMode.NotificationsMoreMenu -> add(
                                        VerticalRailButton(
                                            icon = COUIIcons.More,
                                            contentDescription = "更多",
                                            slotKey = "fusion",
                                            onClick = { railMessagesMoreOpen = !railMessagesMoreOpen },
                                            onBoundsChanged = { railFusionBounds = it },
                                        ),
                                    )
                                    BottomLeftBallMode.PinnedAction -> add(
                                        VerticalRailButton(
                                            icon = bottomLeftActionIcon(bottomLeftAction),
                                            contentDescription = bottomLeftAction.label,
                                            slotKey = "fusion",
                                            onClick = { triggerBottomLeftAction(bottomLeftAction) },
                                            onLongClick = { railFusionMenuOpen = true },
                                            onBoundsChanged = { railFusionBounds = it },
                                        ),
                                    )
                                }
                            }
                        }
                    }
                    val railTopButtons = when (tab) {
                        0 -> if (feedSearchExpanded) {
                            listOf(
                                VerticalRailButton(
                                    icon = COUIIcons.Close,
                                    contentDescription = "关闭搜索",
                                    active = true,
                                    slotKey = "close_search",
                                    onClick = cancelFeedSearch,
                                    onBoundsChanged = { railTopActionBounds = it },
                                ),
                            )
                        } else {
                            listOf(
                                VerticalRailButton(
                                    icon = COUIIcons.Search,
                                    contentDescription = "搜索",
                                    slotKey = "search",
                                    onClick = openFeedSearch,
                                    onBoundsChanged = { railTopActionBounds = it },
                                ),
                            )
                        }
                        1 -> if (!guest && !messagesAsNotifications) {
                            listOf(
                                VerticalRailButton(
                                    icon = CoboIcons.Bell,
                                    contentDescription = "通知",
                                    badgeCount = notificationsUnread,
                                    slotKey = "notifications",
                                    onClick = { nav.push(Route.Notifications()) },
                                ),
                            )
                        } else {
                            emptyList()
                        }
                        else -> emptyList()
                    }
                    val railContent = VerticalRailContent(
                        ownerKey = railOwnerKey,
                        // 首页三合一信号环正下方放 🔍，展开搜索后原位变为 × 关闭键（不再显示文字「取消」）。
                        topButtons = railTopButtons,
                        navTabs = listOf(
                            VerticalRailButton(
                                icon = if (tab == 1) CoboIcons.MessagesFilled else CoboIcons.MessagesOutline,
                                contentDescription = "消息",
                                label = "消息",
                                badgeCount = if (messagesAsNotifications) notificationsUnread else messagesUnread,
                                active = tab == 1,
                                onClick = openMessagesRail,
                            ),
                            VerticalRailButton(
                                icon = if (tab == 0) CoboIcons.FeedFilled else CoboIcons.FeedOutline,
                                contentDescription = "微博",
                                label = "微博",
                                active = tab == 0,
                                onClick = {
                                    if (tab == 0) {
                                        App.requestFeedTop(
                                            if (feedTabTapAction == FeedTabTapAction.SingleTapTopReturn) FeedTopAction.ToggleTopOrReturn else FeedTopAction.RefreshFromTab,
                                        )
                                    } else {
                                        nav.setTab(0)
                                    }
                                },
                            ),
                            VerticalRailButton(
                                icon = if (tab == 2) CoboIcons.ProfileFilled else CoboIcons.ProfileOutline,
                                contentDescription = "我",
                                label = "我",
                                active = tab == 2,
                                onClick = { nav.setTab(2) },
                            ),
                        ),
                        bottomButtons = railBottomButtons,
                    )
                    SideEffect { railController.publish(railContent, railOwnerToken) }
                    DisposableEffect(railController, railOwnerKey, railOwnerToken) {
                        onDispose { railController.clear(railOwnerKey, railOwnerToken) }
                    }
                    LaunchedEffect(Unit) { bottomBarBounds.clear() }
                    val railIconTint = COUITheme.colorScheme.onSurfaceContainer
                    val railSelectedTint = COUITheme.colorScheme.primary
                    if (railFusionMenuOpen) {
                        OverlayCascadingListPopup(
                            show = true,
                            entries = buildBottomLeftFusionMenuEntries(
                                bottomLeftAction = bottomLeftAction,
                                iconTint = railIconTint,
                                selectedIconTint = railSelectedTint,
                                onPinSelect = { option -> App.settings.applyBottomLeftAction(option) },
                                onActionTrigger = { option -> triggerBottomLeftAction(option) },
                                onOpenSettings = { nav.push(Route.Settings) },
                            ),
                            onDismissRequest = { railFusionMenuOpen = false },
                            popupPositionProvider = remember { verticalRailPopupPositionProvider { railFusionBounds } },
                            alignment = PopupPositionProvider.Align.BottomEnd,
                            maxHeight = null,
                            minWidth = NavigationPopupMenuDefaults.MinWidth,
                            collapseOnSelection = true,
                        )
                    }
                    if (railMessagesMoreOpen) {
                        val notifTabs = if (messagesAsNotifications) NotificationTab.embeddedTabs else NotificationTab.standardTabs
                        OverlayCascadingListPopup(
                            show = true,
                            entries = listOf(
                                DropdownEntry(
                                    items = notifTabs.map { notifTab ->
                                        val count = unreadState.countFor(notifTab)
                                        val sel = messagesAsNotifications && notifTab == embeddedNotifTab
                                        DropdownItem(
                                            text = notifTab.label,
                                            selected = sel,
                                            icon = { iconModifier ->
                                                Box(iconModifier, contentAlignment = Alignment.Center) {
                                                    Icon(notificationTabIcon(notifTab), null, Modifier.size(20.dp), tint = if (sel) railSelectedTint else railIconTint)
                                                }
                                            },
                                            hint = count.takeIf { it > 0 }?.let { c -> { Badge(count = c.coerceAtMost(99)) } },
                                            onClick = {
                                                if (messagesAsNotifications) App.requestMessagesNotificationTab(notifTab)
                                                else nav.push(Route.Notifications(notifTab))
                                            },
                                        )
                                    },
                                ),
                            ),
                            onDismissRequest = { railMessagesMoreOpen = false },
                            popupPositionProvider = remember { verticalRailPopupPositionProvider { railFusionBounds } },
                            alignment = PopupPositionProvider.Align.BottomEnd,
                            maxHeight = NavigationPopupMenuDefaults.MaxHeight,
                            minWidth = NavigationPopupMenuDefaults.MinWidth,
                            collapseOnSelection = true,
                        )
                    }
                    if (railEndMoreOpen && railAccessorySpec.trailingItems.size > 1) {
                        OverlayCascadingListPopup(
                            show = true,
                            entries = listOf(
                                DropdownEntry(
                                    items = railAccessorySpec.trailingItems.map { option ->
                                        val sel = when (option) {
                                            BottomBarItem.Messages -> tab == 1
                                            BottomBarItem.Feed -> tab == 0
                                            BottomBarItem.Profile -> tab == 2
                                            else -> false
                                        }
                                        val count = when (option) {
                                            BottomBarItem.Messages -> messagesUnread
                                            BottomBarItem.Notifications -> notificationsUnread
                                            else -> 0
                                        }
                                        DropdownItem(
                                            text = option.label,
                                            selected = sel,
                                            icon = { iconModifier ->
                                                Box(iconModifier, contentAlignment = Alignment.Center) {
                                                    Icon(bottomBarItemIcon(option, selected = sel), null, Modifier.size(20.dp), tint = if (sel) railSelectedTint else railIconTint)
                                                }
                                            },
                                            hint = count.takeIf { it > 0 }?.let { c -> { Badge(count = c.coerceAtMost(99)) } },
                                            onClick = {
                                                if (option == BottomBarItem.Feed && tab == 0) {
                                                    App.requestFeedTop(
                                                        if (feedTabTapAction == FeedTabTapAction.SingleTapTopReturn) FeedTopAction.ToggleTopOrReturn else FeedTopAction.RefreshFromTab,
                                                    )
                                                } else {
                                                    triggerRailItemAction(option)
                                                }
                                            },
                                        )
                                    },
                                ),
                                DropdownEntry(
                                    items = listOf(
                                        DropdownItem(
                                            text = "底栏自定义",
                                            icon = { iconModifier ->
                                                Box(iconModifier, contentAlignment = Alignment.Center) {
                                                    Icon(COUIIcons.Settings, null, Modifier.size(20.dp), tint = railIconTint)
                                                }
                                            },
                                            onClick = { nav.push(Route.BottomBarOrderSettings) },
                                        ),
                                    ),
                                ),
                            ),
                            onDismissRequest = { railEndMoreOpen = false },
                            popupPositionProvider = remember { verticalRailPopupPositionProvider { railEndBounds } },
                            alignment = PopupPositionProvider.Align.BottomEnd,
                            maxHeight = null,
                            minWidth = NavigationPopupMenuDefaults.MinWidth,
                            collapseOnSelection = true,
                        )
                    }
                } else if (!verticalRailActive && dualPaneBottomBarHost == null) {
                    val bottomBarDualPaneGeo = LocalMainShellDualPaneGeometry.current
                    val scopeBottomBarToLeftPane = shouldScopeMainShellLayerToLeftPane(
                        tab = tab,
                        hasDualPaneGeometry = bottomBarDualPaneGeo != null,
                    )
                    Box(
                        if (scopeBottomBarToLeftPane) {
                            Modifier
                                .align(Alignment.BottomStart)
                                .width(bottomBarDualPaneGeo!!.leftPaneWidth)
                        } else {
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                        },
                    ) {
                        floatingBottomBarSlot()
                    }
                }
            }
        }
        }

        // Layer 4: 首页搜索向下展开的整屏面板（从屏幕顶 0 铺满到屏幕底部，位于顶栏渐变材质之下、底栏之上）。
        val useSearchWaterfall = isWaterfall && searchTransition.shownResults
        if (tab == 0 && panelMounted) {
            HomeSearchOverlay(
                topBarHeight = topBarHeight,
                blur = blur,
                searchBackdrop = searchBackdrop,
                searchExpanded = feedSearchExpanded,
                panelAnimation = panelAnimation,
                panelProgress = { panelProgress.value },
                panelAlpha = { panelAlpha.value },
                searchQuery = feedSearchQuery,
                showingResults = searchShowingResults,
                discoverState = discoverState,
                resultsState = homeResultsState,
                transitionState = searchTransition,
                mainListState = searchListState,
                mainGridState = searchGridState,
                useWaterfallResults = useSearchWaterfall,
                discoverListState = discoverListState,
                searchTopBarBounds = searchTopBarBounds,
                nav = nav,
                scope = scope,
                onSelectKeyword = submitHomeSearch,
                onSelectHotKeyword = submitHotSearch,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Layer 5: 标题行与展开后的 TopAppBarSearchBar（在最顶层，确保搜索胶囊和“取消”按钮不被面板遮挡）。
        CompositionLocalProvider(
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                CompositionLocalProvider(LocalCoverTopBarOverlay provides if (!guest) meCoverTopBarOverlay else null) {
                    MainTitleRow(
                    tab = tab,
                    feedTitleBackdrop = if (blur) feedTopBarBackdrop else null,
                    feedSearchBackdrop = if (blur && panelMounted) searchBackdrop else null,
                    meTitleBackdrop = if (blur) meTopBarBackdrop else null,
                    defaultTitleBackdrop = if (blur) backdrop else null,
                    messagesAsNotifications = messagesAsNotifications,
                    messagesState = messagesState,
                    nav = nav,
                    guest = guest,
                    minimalTopBar = minimalTopBar,
                    minimalTopBarTiny = minimalTopBarTiny,
                    showCenterArrow = showCenterArrow,
                    showTopBarAvatar = feedTopBarAvatar && !guest,
                    topBarAvatarUrl = profileAvatarUrl,
                    onTopBarAvatarClick = {
                        if (!feedPanelCovering && mainBarHideProgress.value < FloatingBarNonInteractiveThreshold) {
                            feedFilterMenuExpanded = false
                            topAvatarMenuOpen = true
                        }
                    },
                    topAvatarMenuExpanded = topAvatarMenuOpen,
                    onTopAvatarMenuDismiss = { topAvatarMenuOpen = false },
                    topAvatarMenuContent = {
                        ProfileQuickSwitchMenu(
                            guest = guest,
                            onSwitchAccount = { account ->
                                App.repo.switchAccount(account)
                                nav.reset(Route.Main)
                            },
                            onAddAccount = { nav.push(Route.SmsLogin(addAccount = true)) },
                            onManageAccounts = { nav.push(Route.Accounts) },
                        )
                    },
                    feedPager = feedPager,
                    feedTabs = feedTabs,
                    centerTab = centerTab,
                    centerOptions = centerOptions,
                    filterMenuExpanded = feedFilterMenuExpanded,
                    onFilterMenuDismiss = { feedFilterMenuExpanded = false },
                    onCenterSelected = handleCenterSelected,
                    onFeedTabSelect = { page ->
                        if (!feedPanelCovering && mainBarHideProgress.value < FloatingBarNonInteractiveThreshold) {
                            scope.launch { feedPager.animateScrollToPage(page) }
                        }
                    },
                    onFeedFilterClick = {
                        if (!feedPanelCovering && mainBarHideProgress.value < FloatingBarNonInteractiveThreshold) {
                            feedFilterMenuExpanded = true
                        }
                    },
                    hideProgress = mainBarHideProgress,
                    meTitleColor = meTitleColor,
                    showProfileFilter = !guest && App.settings.profileShowStatuses && profileTabState.usingTabbedLayout,
                    profileFilter = profileTabState.filter,
                    onOpenProfileFilter = { profileTabState.filterSheetOpen = true },
                    profileSearchQuery = profileTabState.searchInput,
                    onProfileSearchQueryChange = { next ->
                        profileTabState.searchInput = next
                        if (next.isBlank()) profileTabState.filter.update(query = "")
                    },
                    profileSearchExpanded = profileTabState.searchExpanded,
                    onProfileSearchOpen = { profileTabState.openSearch() },
                    onProfileSearchCancel = { profileTabState.cancelSearch() },
                    onProfileSearchSubmit = { profileTabState.commitSearch(it) },
                    collapsed = collapsed,
                    titleHeightPx = barTitleHeightPx,
                    searchQuery = feedSearchQuery,
                    onSearchQueryChange = { next ->
                        if (next != feedSearchQuery) discoverState.clearEditing()
                        feedSearchQuery = next
                        if (next.isBlank()) {
                            homeResultsState.clearResults()
                            scope.launch { discoverState.ensureHotLoaded() }
                        }
                    },
                    searchExpanded = feedSearchExpanded,
                    searchFocusGate = searchFocusGate,
                    onSearchOpen = openFeedSearch,
                    onSearchCancel = cancelFeedSearch,
                    onSearchSubmit = submitHomeSearch,
                    filtersVisible = searchTransition.filtersVisible,
                    filtersAlpha = { searchTransition.filtersAlpha },
                    resultsState = homeResultsState,
                    searchListState = resolveSearchListState(
                        showingHotList = !searchTransition.shownResults && !searchSuggesting,
                        hotSubPageScroll = discoverState.page?.scroll,
                        discoverListState = discoverListState,
                        resultsListState = searchListState,
                    ),
                    searchGridState = if (useSearchWaterfall) searchGridState else null,
                    searchTopBarBounds = searchTopBarBounds,
                    panelAlpha = { panelAlpha.value },
                    onFilterMenuOpen = { searchFilterMenuOpen = true },
                    onEditProfile = { editProfileOpen = true },
                    verticalRailInlineTabs = verticalRailActive,
                    expandedInlineHeader = expandedInlineHeader,
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                )
                }
                // 筛选行左侧四宫格圆钮的菜单：菜单渲染在根 Scaffold，锚点按筛选行的行高与
                // 间距落在那颗圆钮上，栏的几何一改这里跟着走，不用两边各写一份坐标。
                if (feedSearchExpanded && searchShowingResults) {
                    val statusBarTop = when {
                        useExpandedInlineFeedBar && expandedInlineHeader != null -> expandedInlineHeader.topPadding
                        verticalRailActive -> maxOf(WindowInsets.statusBars.asPaddingValues().calculateTopPadding(), 12.dp)
                        else -> WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(top = statusBarTop + FeedTitleRowHeight + SearchChipRowGap),
                    ) {
                        SearchFilterMenu(
                            state = homeResultsState,
                            expanded = searchFilterMenuOpen,
                            onExpandedChange = { searchFilterMenuOpen = it },
                            horizontalPadding = searchHorizontalPadding(),
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = searchHorizontalPadding())
                                .size(ChipTabDefaults.Height),
                        )
                    }
                }
            }
        }
    }

    val inHomeSearch = nav.stack.size == 1 && tab == 0 && feedSearchExpanded
    if (inHomeSearch) {
        PlatformBackHandler {
            if (discoverState.page != null && feedSearchQuery.isBlank()) discoverState.backToPreviousBoard()
            else cancelFeedSearch()
        }
    }
    val inHomeSearchResults =
        nav.stack.size == 1 && tab == 0 && feedSearchExpanded && homeResultsState.submitted.isNotEmpty()
    if (inHomeSearchResults) {
        PlatformBackHandler {
            homeResultsState.clearResults()
            feedSearchQuery = ""
            discoverState.clearEditing()
            scope.launch { discoverState.ensureHotLoaded() }
        }
    }
    val inMeSearch = nav.stack.size == 1 && tab == 2 && profileTabState.searchExpanded
    if (inMeSearch) {
        PlatformBackHandler { profileTabState.cancelSearch() }
    }
    key(feedSearchExpanded, inHomeSearchResults, inMeSearch) { CoboPredictiveBackHandler(nav) }

    if (editProfileOpen) {
        ProfileEditDialog(
            user = profileTabState.user,
            onOpenWeb = { nav.push(Route.Web(WEIBO_PROFILE_EDIT_URL, "编辑资料")) },
            onDismiss = { editProfileOpen = false },
        )
    }

    ProfileDateRangeSheet(
        show = profileTabState.filterSheetOpen,
        filter = profileTabState.filter,
        onDismissRequest = { profileTabState.filterSheetOpen = false },
    )
}

/**
 * The "原创微博" filter keeps only posts that are not reposts. Pages with nothing but reposts are
 * skipped so the first screen is not an empty state with more pages behind it.
 */
private suspend fun originalFeed(cursor: String?, force: Boolean): FeedPage {
    var next = cursor
    var first = true
    repeat(5) {
        val page = App.repo.friends(next, force && first)
        val originals = page.items.filter { it.retweeted == null }
        if (originals.isNotEmpty()) return FeedPage(originals, page.sinceId)
        if (page.items.isEmpty() || page.sinceId.isNullOrBlank()) return FeedPage(emptyList(), null)
        next = page.sinceId
        first = false
    }
    return FeedPage(emptyList(), next)
}

private val FloatingBarContentGap = 80.dp

/** Cross-fade length for a bottom-bar tab switch. */
private const val MainTabFadeMillis = 220

@Composable
private fun MainBarUnderlay(
    tab: Int,
    messagesAsNotifications: Boolean,
    feedPager: PagerState,
    feedTabs: List<FeedTabSpec>,
    minimalTopBar: Boolean,
    showCenterArrow: Boolean,
    guest: Boolean,
    centerTab: FeedTabSelection,
    centerOptions: List<FeedTabSelection>,
    collapsed: () -> Float,
    titleHeightPx: Float,
    hideProgress: State<Float>,
    filterMenuExpanded: Boolean,
    onFilterMenuExpandedChange: (Boolean) -> Unit,
    feedScrollAlpha: () -> Float,
    feedTopBarLayer: LayerBackdrop?,
    meTopBarLayer: LayerBackdrop?,
    messagesState: MessagesTabState,
    profileTabState: ProfileTabState,
    feedWeight: State<Float>,
    meWeight: State<Float>,
    meTabDockedTopPx: Float,
    profileScrollAlpha: () -> Float,
    searchExpanded: Boolean,
    panelCovering: Boolean,
    bounds: TopBarBounds,
    onMenuOpened: () -> Unit,
    onCenterSelected: (FeedTabSelection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val expandedInlineHeader = LocalExpandedInlineHeader.current
    val statusBarTop = when {
        expandedInlineHeader != null -> expandedInlineHeader.topPadding
        LocalVerticalRailActive.current -> maxOf(
            WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
            12.dp,
        )
        else -> WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    }
    val statusBarTopPx = with(density) { statusBarTop.toPx() }
    val pageBarHeight = statusBarTop + FeedTitleRowHeight
    val feedHasTabs = feedTabs.size > 1
    val feedUsesTwoRowBar = feedHasTabs && !minimalTopBar
    val messagesWeight = animateFloatAsState(
        targetValue = if (tab == 1 && guest) 1f else 0f,
        animationSpec = tween(MainTabFadeMillis),
        label = "mainBarMessagesWeight",
    )
    val messagesScrollAlpha = remember(messagesState, guest, density) {
        {
            if (guest) 0f else {
                val listState = messagesState.listState
                val scrolled = if (listState.firstVisibleItemIndex > 0) Float.MAX_VALUE
                else listState.firstVisibleItemScrollOffset.toFloat()
                AppBarBlurOverlayDefaults.scrollAlpha(scrolled, density)
            }
        }
    }
    val materialShift = { (collapsed() * titleHeightPx * feedWeight.value).roundToInt() }
    // AppBarSurface / TwoRowTopAppBar 隐藏时上移占位，使底边停在状态栏下沿，
    // 借由 COUI AppBarBlurOverlay 自带渐隐过渡作为状态栏模糊蒙版。
    val barSurfaceHideDistancePx = with(density) {
        when {
            // 双行顶栏由 hideProgress 整条收起时标题行不随列表折叠，需要连第一行一起上移，
            // 才能让 tab 行完全退到状态栏之上；未开启自动隐藏时 hideProgress 恒为 0，不产生偏移。
            feedUsesTwoRowBar -> (FeedTitleRowHeight +
                TwoRowTopAppBarDefaults.SecondRowGap +
                TabRowDefaults.TabRowWithContourHeight +
                TwoRowTopAppBarDefaults.SecondRowBottom).toPx()
            else -> FeedTitleRowHeight.toPx()
        }
    }
    val barSurfaceHideShift = {
        (hideProgress.value.coerceIn(0f, 1f) * barSurfaceHideDistancePx * feedWeight.value).roundToInt()
    }
    val feedTwoRowMaterialShift = { (collapsed() * titleHeightPx).roundToInt() }
    val feedTwoRowBarHideShift = {
        (hideProgress.value.coerceIn(0f, 1f) * barSurfaceHideDistancePx).roundToInt()
    }
    LaunchedEffect(hideProgress) {
        snapshotFlow { hideProgress.value > 0.5f }
            .distinctUntilChanged()
            .collect { shouldClose ->
                if (shouldClose) onFilterMenuExpandedChange(false)
            }
    }
    // 打开菜单时补一次分组列表：设置里改过分组、或者在网页版新加了分组，这里跟着更新。
    LaunchedEffect(filterMenuExpanded) {
        if (filterMenuExpanded) onMenuOpened()
    }

    val feedTabsHidden by remember(hideProgress) {
        derivedStateOf { hideProgress.value >= FloatingBarNonInteractiveThreshold }
    }

    val singleRowFeed by remember(feedUsesTwoRowBar, tab, feedWeight) {
        derivedStateOf { !feedUsesTwoRowBar && (tab == 0 || feedWeight.value > 0.001f) }
    }
    val singleRowMessages by remember(guest, tab, messagesWeight) {
        derivedStateOf { guest && (tab == 1 || messagesWeight.value > 0.001f) }
    }
    val singleRowMe by remember(profileTabState.usingTabbedLayout, tab, meWeight) {
        derivedStateOf { !profileTabState.usingTabbedLayout && (tab == 2 || meWeight.value > 0.001f) }
    }
    val twoRowFeedMounted by remember(feedUsesTwoRowBar, tab, feedWeight) {
        derivedStateOf { feedUsesTwoRowBar && (tab == 0 || feedWeight.value > 0.001f) }
    }
    val meTwoRowMounted by remember(profileTabState.usingTabbedLayout, tab, meWeight, profileScrollAlpha) {
        derivedStateOf {
            profileTabState.usingTabbedLayout &&
                (tab == 2 || (meWeight.value > 0.001f && profileScrollAlpha() > 0.001f))
        }
    }
    val reportSingleRow = (!feedUsesTwoRowBar && tab == 0) ||
        (guest && tab == 1) ||
        (!profileTabState.usingTabbedLayout && tab == 2)

    val underlayDualPaneGeo = LocalMainShellDualPaneGeometry.current
    Box(modifier) {
        if (singleRowFeed || singleRowMessages || singleRowMe) {
            val singleRowRecorder = when {
                singleRowFeed && tab == 0 -> feedTopBarLayer
                singleRowMe && tab == 2 -> meTopBarLayer
                singleRowFeed -> feedTopBarLayer
                singleRowMe -> meTopBarLayer
                else -> null
            }
            val singleRowWidthMod = if (underlayDualPaneGeo != null && tab != 0) {
                Modifier.align(Alignment.TopStart).width(underlayDualPaneGeo.leftPaneWidth)
            } else {
                Modifier.fillMaxWidth()
            }
            ProvideAppBarMaterialRecorder(singleRowRecorder) {
                AppBarSurface(
                    modifier = singleRowWidthMod
                        .offset {
                            val shift = if (!feedUsesTwoRowBar && (tab == 0 || feedWeight.value > 0.001f)) {
                                materialShift() + barSurfaceHideShift()
                            } else {
                                0
                            }
                            IntOffset(0, -shift)
                        }
                        .then(if (reportSingleRow) Modifier.reportTopBarBottom(bounds) else Modifier),
                    containerColor = pageContainerColor(),
                    scrollFraction = {
                        // 订阅 hideProgress：自动隐藏位移顶栏时强制材质层在 draw 阶段重录采样窗口。
                        hideProgress.value
                        ((if (!feedUsesTwoRowBar) feedWeight.value * feedScrollAlpha() else 0f) +
                            messagesWeight.value * messagesScrollAlpha() +
                            (if (!profileTabState.usingTabbedLayout) meWeight.value * profileScrollAlpha() else 0f)).coerceIn(0f, 1f)
                    },
                ) {
                    Box(Modifier.fillMaxWidth().height(pageBarHeight))
                }
            }
        }
        if (feedUsesTwoRowBar) {
            val feedTabsAlpha = animateFloatAsState(
                targetValue = if (tab == 0 && !searchExpanded) 1f else 0f,
                animationSpec = tween(if (tab == 0 && !searchExpanded) 200 else 150),
                label = "twoRowFeedTabsAlpha",
            )
            val feedTabsMounted by remember(tab, searchExpanded) {
                derivedStateOf { (tab == 0 && !searchExpanded) || feedTabsAlpha.value > 0.001f }
            }
            Layout(
                content = {
                    CompositionLocalProvider(
                        LocalEdgeToEdge provides true,
                        LocalScrollToTopController provides null,
                    ) {
                        ProvideAppBarMaterialRecorder(feedTopBarLayer) {
                            // C32: 顶栏保持 platformRenderer = false，完全由前端库绘制。
                            TwoRowTopAppBar(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .offset { IntOffset(0, -(feedTwoRowMaterialShift() + feedTwoRowBarHideShift())) }
                                    .then(if (tab == 0) Modifier.reportTopBarBottom(bounds) else Modifier),
                                firstRowHeight = FeedTitleRowHeight,
                                secondRowHeight = TabRowDefaults.TabRowWithContourHeight,
                                containerColor = pageContainerColor(),
                                backdrop = LocalBackdrop.current,
                                scrollFraction = {
                                    // 订阅 hideProgress：FastProgressiveAppBarMaterial 只在 draw 失效时重录
                                    // quarterLayer，跟手/展开移动顶栏时必须逐帧刷新采样坐标，避免模糊冻结。
                                    hideProgress.value
                                    (feedWeight.value * feedScrollAlpha()).coerceIn(0f, 1f)
                                },
                                platformRenderer = false,
                                secondRow = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(TabRowDefaults.TabRowWithContourHeight),
                                    ) {
                                        Layout(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer {
                                                    val hp = hideProgress.value.coerceIn(0f, 1f)
                                                    // 与整条顶栏共用同一位移（不再额外上移状态栏高度），
                                                    // 使 tab 行和标题行在收起/展开全程贴合材质层渐变模糊区。
                                                    alpha = (feedTabsAlpha.value * feedWeight.value * (1f - hp * 1.25f)).coerceIn(0f, 1f)
                                                }
                                                .then(if (panelCovering || feedTabsHidden || tab != 0 || searchExpanded) Modifier.clearAndSetSemantics {} else Modifier),
                                            content = {
                                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                    FeedTabs(
                                                        pager = feedPager,
                                                        feedTabs = feedTabs,
                                                        filterMenu = !guest,
                                                        centerTab = centerTab,
                                                        centerOptions = centerOptions,
                                                        filterMenuExpanded = filterMenuExpanded,
                                                        onFilterMenuDismiss = { onFilterMenuExpandedChange(false) },
                                                        onCenterSelected = onCenterSelected,
                                                        onSelect = { page -> if (!feedTabsHidden) scope.launch { feedPager.animateScrollToPage(page) } },
                                                        onFilterClick = { if (!feedTabsHidden) onFilterMenuExpandedChange(true) },
                                                        showCenterArrow = showCenterArrow,
                                                        modifier = Modifier.fillMaxWidth(),
                                                    )
                                                }
                                            },
                                        ) { measurables, constraints ->
                                            val placeable = measurables.first().measure(constraints)
                                            layout(placeable.width, placeable.height) {
                                                if (feedTabsMounted) placeable.place(0, 0)
                                            }
                                        }
                                    }
                                },
                            ) {
                                Spacer(Modifier.fillMaxWidth().height(FeedTitleRowHeight))
                            }
                        }
                    }
                },
            ) { measurables, constraints ->
                val placeable = measurables.first().measure(constraints)
                layout(placeable.width, placeable.height) {
                    if (twoRowFeedMounted) placeable.place(0, 0)
                }
            }
        }
        if (meTwoRowMounted) {
            val meUnderlayWidthMod = if (underlayDualPaneGeo != null) {
                Modifier.align(Alignment.TopStart).width(underlayDualPaneGeo.leftPaneWidth)
            } else {
                Modifier.fillMaxWidth()
            }
            ProvideAppBarMaterialRecorder(meTopBarLayer) {
                ProfileTwoRowBarUnderlay(
                    tabState = profileTabState,
                    firstRowHeight = FeedTitleRowHeight,
                    tabDockedTopPx = meTabDockedTopPx,
                    backdrop = LocalBackdrop.current,
                    row1Alpha = { (meWeight.value * profileScrollAlpha()).coerceIn(0f, 1f) },
                    topBarBounds = if (tab == 2) bounds else null,
                    modifier = meUnderlayWidthMod,
                )
            }
        }
    }
}

private const val SearchPanelFadeMillis = 220

private const val SearchSpringDamping = 0.8f
private val SearchSpringStiffnessExpand = ((2.0 * kotlin.math.PI / 0.55) * (2.0 * kotlin.math.PI / 0.55)).toFloat()
private val SearchSpringStiffnessCollapse = ((2.0 * kotlin.math.PI / 0.45) * (2.0 * kotlin.math.PI / 0.45)).toFloat()

/** 上下扩展：从搜索栏下沿往下放，裁掉还没展开的部分。 */
private class SearchPanelClipShape(
    private val progress: Float,
    private val topBarHeightPx: Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = progress.coerceIn(0f, 1f)
        val bottom = (topBarHeightPx + (size.height - topBarHeightPx) * p)
            .coerceIn(0f, size.height)
        return Outline.Rectangle(Rect(0f, 0f, size.width, bottom))
    }

    override fun equals(other: Any?): Boolean =
        other is SearchPanelClipShape &&
            other.progress == progress &&
            other.topBarHeightPx == topBarHeightPx

    override fun hashCode(): Int = 31 * progress.hashCode() + topBarHeightPx.hashCode()
}

internal fun resolveSearchListState(
    showingHotList: Boolean,
    hotSubPageScroll: LazyListState?,
    discoverListState: LazyListState,
    resultsListState: LazyListState,
): LazyListState = when {
    !showingHotList -> resultsListState
    hotSubPageScroll != null -> hotSubPageScroll
    else -> discoverListState
}

@Composable
private fun HomeSearchOverlay(
    topBarHeight: Dp,
    blur: Boolean,
    searchBackdrop: LayerBackdrop,
    searchExpanded: Boolean,
    panelAnimation: SearchPanelAnimation,
    panelProgress: () -> Float,
    panelAlpha: () -> Float,
    searchQuery: String,
    showingResults: Boolean,
    discoverState: SearchDiscoverState,
    resultsState: SearchResultsState,
    transitionState: SearchResultsTransitionState,
    mainListState: LazyListState,
    mainGridState: LazyStaggeredGridState,
    useWaterfallResults: Boolean,
    discoverListState: LazyListState,
    searchTopBarBounds: TopBarBounds,
    nav: NavState,
    scope: CoroutineScope,
    onSelectKeyword: (String) -> Unit,
    onSelectHotKeyword: (String) -> Unit = onSelectKeyword,
    modifier: Modifier = Modifier,
) {
    val surfaceColor = pageSurfaceColor()
    var locationGranted by remember { mutableStateOf(hasLocationPermission()) }
    // 权限既能在同城页授予，也能在系统设置中更改；两种返回都要更新缓存榜单的显示。
    LifecycleResumeEffect(nav.current, searchExpanded) {
        locationGranted = hasLocationPermission()
        onPauseOrDispose {}
    }
    val page = discoverState.page
    val suggesting = searchQuery.isNotBlank() && !showingResults
    // 提交后热搜还会淡出一段时间，滚动状态和刷新容器要跟着实际显示的列表切换。
    val showingHotList = !transitionState.shownResults && !suggesting
    val listState = resolveSearchListState(
        showingHotList = showingHotList,
        hotSubPageScroll = page?.scroll,
        discoverListState = discoverListState,
        resultsListState = mainListState,
    )
    val hotList = discoverState.currentList
    LaunchedEffect(hotList) { hotList?.load() }
    if (useWaterfallResults) {
        BindScrollToTop(mainGridState)
    } else {
        BindScrollToTop(listState)
    }
    val horizontalPadding = searchHorizontalPadding()
    val density = LocalDensity.current
    val topBarHeightPx = with(density) { topBarHeight.toPx() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(
        listState,
        useWaterfallResults,
        resultsState.submitted,
        resultsState.tab,
        resultsState.sort,
        resultsState.stateFor(resultsState.tab).count,
    ) {
        if (useWaterfallResults) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val tabState = resultsState.stateFor(resultsState.tab)
            val canLoadMore = resultsState.submitted.isNotBlank() &&
                tabState.started &&
                !tabState.end &&
                !tabState.autoLoadMorePaused &&
                tabState.count > 0 &&
                !resultsState.loading &&
                !resultsState.loadingMore &&
                resultsState.error == null
            Triple(info.visibleItemsInfo.lastOrNull()?.index ?: -1, info.totalItemsCount, canLoadMore)
        }.collect { (last, total, canLoadMore) ->
            if (canLoadMore && total > 0 && last >= total - 2) {
                resultsState.load(resultsState.tab, reset = false, force = true)
            }
        }
    }

    LaunchedEffect(showingResults) {
        if (showingResults) {
            keyboard?.hide()
            focusManager.clearFocus(force = true)
        }
    }

    LaunchedEffect(transitionState.shownResults, useWaterfallResults, resultsState.submitted, suggesting, resultsState.tab, resultsState.sort) {
        // 淡出过程中旧内容还在画，先把滚动位置钉住；换完内容再回到顶部。
        // 热搜主榜与二级子榜各自持有独立的滚动状态，从搜索结果或联想词退回时保留原阅读位置。
        if (transitionState.shownResults != showingResults) return@LaunchedEffect
        if (useWaterfallResults) {
            mainGridState.scrollToItem(0)
        } else if (listState === mainListState) {
            mainListState.scrollToItem(0)
        }
    }
    var lastHotBoard by remember { mutableStateOf(discoverState.hotBoard) }
    LaunchedEffect(discoverState.hotBoard) {
        val current = discoverState.hotBoard
        if (current != lastHotBoard) {
            lastHotBoard = current
            discoverListState.scrollToItem(0)
        }
    }

    val activeSelectKeyword: (String) -> Unit = { keyword ->
        if (searchExpanded) onSelectKeyword(keyword)
    }
    val activeSelectHotKeyword: (String) -> Unit = { keyword ->
        if (searchExpanded) onSelectHotKeyword(keyword)
    }

    val searchScrolling = searchExpanded && if (useWaterfallResults) {
        mainGridState.isScrollInProgress
    } else {
        listState.isScrollInProgress
    }
    ReportPaneScrolling(inDetailPane = false, active = searchScrolling)
    TrackRecomposeCount("search_overlay")
    TrackScrollFramePerf(
        tag = "search_results:${if (transitionState.shownResults) resultsState.tab.name else "discover"}",
        active = searchScrolling,
        infoProvider = {
            val scrollPos = if (useWaterfallResults) {
                "${mainGridState.firstVisibleItemIndex}:${mainGridState.firstVisibleItemScrollOffset}"
            } else {
                "${listState.firstVisibleItemIndex}:${listState.firstVisibleItemScrollOffset}"
            }
            "blur=$blur shown=${transitionState.shownResults} tab=${resultsState.tab.name} count=${resultsState.stateFor(resultsState.tab).count} idx=$scrollPos"
        },
    )

    Box(modifier) {
        val historyEnabled = App.settings.searchHistoryEnabled
        val history = visibleSearchHistory(App.settings.searchHistory.toList(), historyEnabled)
        LaunchedEffect(historyEnabled) {
            if (!historyEnabled) discoverState.clearEditing()
        }
        var bodyReady by remember { mutableStateOf(panelAlpha() > 0.001f) }
        LaunchedEffect(Unit) {
            if (!bodyReady) {
                withFrameNanos { }
                bodyReady = true
            }
        }
        // 外层负责淡入/裁切动画，内层始终挂载 layerBackdrop(searchBackdrop)，保证首帧即发布坐标并持续录制，
        // 避免搜索结果页顶栏采样不到 backdrop 而退化为实心底。
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = panelProgress()
                    alpha = panelAlpha().coerceIn(0f, 1f)
                    if (panelAnimation != SearchPanelAnimation.Fade && p < 0.999f) {
                        clip = true
                        shape = SearchPanelClipShape(p, topBarHeightPx)
                    } else {
                        clip = false
                    }
                },
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .layerBackdropIf(blur, searchBackdrop)
                    .then(
                        if (searchExpanded) {
                            Modifier
                                .dismissHistoryEditingOnTap(discoverState)
                                .testTag("home_search_panel")
                        } else {
                            Modifier.pointerInput(Unit) {}
                        },
                    ),
            ) {
                ExitSnapshotHost(
                    exiting = !searchExpanded,
                    hasNativeView = false,
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(surfaceColor),
                    ) {
            WallpaperBackdropLayer()
            CompositionLocalProvider(
                LocalBackdrop provides if (blur) searchBackdrop else null,
                LocalTopBarBounds provides searchTopBarBounds,
                LocalBottomBarBounds provides null,
            ) {
                // 结果态列表顶沿与加载球顶沿要给第二行筛选胶囊让出位置；
                // 列表内容读的是 shownResults，避免提交瞬间发现页在淡出前往下跳一截。
                val baseTopPadding = glassBarContentTop(topBarHeight, 8.dp)
                val resultsBarTopPadding = baseTopPadding + pinnedRowsHeight(
                    listOf(
                        SearchChipRowGap,
                        ChipTabDefaults.Height,
                        TwoRowTopAppBarDefaults.SecondRowBottom,
                    ),
                )
                val listTopPadding = if (transitionState.shownResults) resultsBarTopPadding else baseTopPadding
                val showHotSkeleton = hotList != null && hotList.sections == null && hotList.error == null
                val hotRevealState = rememberHotSearchRevealState(
                    showSkeleton = showHotSkeleton,
                    resetKey = hotList,
                )
                var wasLoadingResults by remember { mutableStateOf(false) }
                if (showingResults) {
                    wasLoadingResults = resultsState.loading
                } else if (!transitionState.shownResults) {
                    wasLoadingResults = false
                }
                val showResultsSkeleton = if (showingResults) resultsState.loading else wasLoadingResults
                var lastLoadingTab by remember { mutableStateOf(resultsState.tab) }
                if (resultsState.loading && lastLoadingTab != resultsState.tab) {
                    lastLoadingTab = resultsState.tab
                }
                val skeletonTab = if (resultsState.loading) resultsState.tab else lastLoadingTab
                val skeletonResetKey = if (showingResults) {
                    Triple(resultsState.submitted, resultsState.tab, resultsState.sort)
                } else {
                    "exiting_results"
                }
                if (bodyReady) {
                SearchResultContainer(
                    state = transitionState,
                    modifier = Modifier.fillMaxSize(),
                    loadingTopPadding = resultsBarTopPadding,
                    loadingContent = {},
                ) {
                    val filterRules = com.cobo.app.data.ContentFilters.rules
                    val selfUid = App.repo.session?.uid
                    if (!shownResults) {
                        HotListRefreshContainer(
                            target = hotList.takeIf { searchExpanded && showingHotList },
                            topInset = topBarHeight,
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                                contentPadding = PaddingValues(
                                    start = 0.dp,
                                    top = listTopPadding,
                                    end = 0.dp,
                                    bottom = 16.dp + navBottomPadding(),
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                searchDiscoverItems(
                                    state = discoverState,
                                    suggesting = suggesting,
                                    locationGranted = locationGranted,
                                    history = history,
                                    onSelectKeyword = activeSelectKeyword,
                                    onSelectHotKeyword = activeSelectHotKeyword,
                                    onRetryHot = { scope.launch { hotList?.refresh() } },
                                    onOpenLink = openLink@{ link ->
                                        discoverState.clearEditing()
                                        if (link.scheme == com.cobo.app.data.HotLocationAction) {
                                            nav.push(Route.Nearby)
                                            return@openLink
                                        }
                                        if (isWeiboWboxLink(link.scheme)) {
                                            openWeiboWboxInOfficialApp(link.scheme)
                                            return@openLink
                                        }
                                        val next = HotListPage.from(link)
                                        if (next != null) {
                                            keyboard?.hide()
                                            focusManager.clearFocus()
                                            discoverState.openPage(next)
                                        } else {
                                            resolveWeiboLink(link.scheme)?.let { nav.push(Route.Web(it, link.title)) }
                                        }
                                    },
                                    onSelectUser = { user -> nav.push(Route.Profile(user.id)) },
                                    filterRules = filterRules,
                                    query = searchQuery,
                                    hotRevealState = hotRevealState,
                                )
                            }
                        }
                    } else if (resultsVisible) {
                        SearchSkeletonCrossfadeContainer(
                            showSkeleton = showResultsSkeleton,
                            resetKey = skeletonResetKey,
                            modifier = Modifier.fillMaxSize(),
                            skeleton = {
                                SearchResultsSkeleton(
                                    tab = skeletonTab,
                                    horizontalPadding = horizontalPadding,
                                    topPadding = resultsBarTopPadding,
                                    bottomPadding = 16.dp + navBottomPadding(),
                                )
                            },
                        ) {
                            if (useWaterfallResults) {
                                SearchWaterfallResultsGrid(
                                    state = resultsState,
                                    gridState = mainGridState,
                                    nav = nav,
                                    scope = scope,
                                    onSelectKeyword = activeSelectKeyword,
                                    topPadding = resultsBarTopPadding,
                                    bottomPadding = 16.dp + navBottomPadding(),
                                    filterRules = filterRules,
                                    selfUid = selfUid,
                                )
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                                    contentPadding = PaddingValues(
                                        start = 0.dp,
                                        top = resultsBarTopPadding,
                                        end = 0.dp,
                                        bottom = 16.dp + navBottomPadding(),
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    searchResultsItems(
                                        state = resultsState,
                                        nav = nav,
                                        horizontalPadding = horizontalPadding,
                                        scope = scope,
                                        onSelectKeyword = activeSelectKeyword,
                                        filterRules = filterRules,
                                        selfUid = selfUid,
                                        listState = listState,
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
                    }
                }
            }
        }

    }
}

@Composable
private fun SearchTransitionPerfTracker(
    tab: Int,
    panelMounted: Boolean,
    searchSettledState: State<Boolean>,
    feedSearchExpanded: Boolean,
    searchShowingResults: Boolean,
) {
    TrackScrollFramePerf(
        tag = "trans_search",
        active = tab == 0 && panelMounted && !searchSettledState.value,
        infoProvider = { "expanded=$feedSearchExpanded shown=$searchShowingResults" },
    )
}

@Composable
private fun MainTitleRow(
    tab: Int,
    messagesAsNotifications: Boolean,
    messagesState: MessagesTabState,
    nav: NavState,
    guest: Boolean,
    minimalTopBar: Boolean,
    minimalTopBarTiny: Boolean,
    showCenterArrow: Boolean,
    showTopBarAvatar: Boolean,
    topBarAvatarUrl: String?,
    onTopBarAvatarClick: () -> Unit,
    topAvatarMenuExpanded: Boolean,
    onTopAvatarMenuDismiss: () -> Unit,
    topAvatarMenuContent: (@Composable () -> Unit)?,
    feedPager: PagerState,
    feedTabs: List<FeedTabSpec>,
    centerTab: FeedTabSelection,
    centerOptions: List<FeedTabSelection>,
    filterMenuExpanded: Boolean,
    onFilterMenuDismiss: () -> Unit,
    onCenterSelected: (FeedTabSelection) -> Unit,
    onFeedTabSelect: (Int) -> Unit,
    onFeedFilterClick: () -> Unit,
    hideProgress: State<Float>,
    meTitleColor: Color,
    showProfileFilter: Boolean,
    profileFilter: ProfileFilterState,
    onOpenProfileFilter: () -> Unit,
    profileSearchQuery: String,
    onProfileSearchQueryChange: (String) -> Unit,
    profileSearchExpanded: Boolean,
    onProfileSearchOpen: () -> Unit,
    onProfileSearchCancel: () -> Unit,
    onProfileSearchSubmit: (String) -> Unit,
    collapsed: () -> Float,
    titleHeightPx: Float,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchExpanded: Boolean,
    searchFocusGate: SearchFocusGate,
    onSearchOpen: () -> Unit,
    onSearchCancel: () -> Unit,
    onSearchSubmit: (String) -> Unit,
    filtersVisible: Boolean,
    filtersAlpha: () -> Float,
    resultsState: SearchResultsState,
    searchListState: LazyListState,
    searchGridState: LazyStaggeredGridState? = null,
    searchTopBarBounds: TopBarBounds? = null,
    panelAlpha: () -> Float,
    feedTitleBackdrop: Backdrop? = null,
    feedSearchBackdrop: Backdrop? = null,
    meTitleBackdrop: Backdrop? = null,
    defaultTitleBackdrop: Backdrop? = null,
    onFilterMenuOpen: () -> Unit,
    onEditProfile: () -> Unit = {},
    verticalRailInlineTabs: Boolean = false,
    expandedInlineHeader: com.cobo.app.platform.ExpandedInlineHeaderSpec? = null,
    modifier: Modifier = Modifier,
) {
    val titleDualPaneGeo = LocalMainShellDualPaneGeometry.current
    val visitedTitleTabs = remember { mutableStateListOf<Int>() }
    if (tab !in visitedTitleTabs) visitedTitleTabs.add(tab)
    Box(modifier) {
        visitedTitleTabs.forEach { page ->
            key(page) {
                val isSelected = page == tab
                val titleAlpha = animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = tween(MainTabFadeMillis),
                    label = "mainTitleAlpha_$page",
                )
                val titleMounted by remember(isSelected) {
                    derivedStateOf { isSelected || titleAlpha.value > 0.001f }
                }
                val pageDualPane = page != 0 && titleDualPaneGeo != null
                val pageInlineHeader = if (pageDualPane) titleDualPaneGeo.leftPaneExpandedInlineHeader else expandedInlineHeader
                val pageVerticalRail = if (pageDualPane) titleDualPaneGeo.leftPaneVerticalRailActive else verticalRailInlineTabs
                val pageBackdrop = when (page) {
                    0 -> feedSearchBackdrop ?: feedTitleBackdrop
                    2 -> meTitleBackdrop
                    else -> defaultTitleBackdrop
                }
                Layout(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (isSelected) 1f else 0f)
                        .graphicsLayer { alpha = titleAlpha.value }
                        .then(if (!isSelected) Modifier.clearAndSetSemantics {} else Modifier),
                    content = {
                        CompositionLocalProvider(LocalBackdrop provides pageBackdrop) {
                        Box(Modifier.fillMaxWidth()) {
                            Box(
                                modifier = if (pageDualPane) {
                                    Modifier.align(Alignment.TopStart).width(titleDualPaneGeo.leftPaneWidth)
                                } else {
                                    Modifier.fillMaxWidth()
                                },
                            ) {
                                when (page) {
            0 -> FeedTitleRow(
                minimalTopBar = minimalTopBar,
                minimalTopBarTiny = minimalTopBarTiny,
                showCenterArrow = showCenterArrow,
                showTopBarAvatar = showTopBarAvatar,
                topBarAvatarUrl = topBarAvatarUrl,
                onTopBarAvatarClick = onTopBarAvatarClick,
                topAvatarMenuExpanded = topAvatarMenuExpanded,
                onTopAvatarMenuDismiss = onTopAvatarMenuDismiss,
                topAvatarMenuContent = topAvatarMenuContent,
                feedPager = feedPager,
                feedTabs = feedTabs,
                guest = guest,
                centerTab = centerTab,
                centerOptions = centerOptions,
                filterMenuExpanded = filterMenuExpanded,
                onFilterMenuDismiss = onFilterMenuDismiss,
                onCenterSelected = onCenterSelected,
                onFeedTabSelect = onFeedTabSelect,
                onFeedFilterClick = onFeedFilterClick,
                hideProgress = hideProgress,
                collapsed = collapsed,
                titleHeightPx = titleHeightPx,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                searchExpanded = searchExpanded,
                searchFocusGate = searchFocusGate,
                onSearchOpen = onSearchOpen,
                onSearchCancel = onSearchCancel,
                onSearchSubmit = onSearchSubmit,
                filtersVisible = filtersVisible,
                filtersAlpha = filtersAlpha,
                resultsState = resultsState,
                searchListState = searchListState,
                searchGridState = searchGridState,
                searchTopBarBounds = searchTopBarBounds,
                panelAlpha = panelAlpha,
                feedTitleBackdrop = feedTitleBackdrop,
                onFilterMenuOpen = onFilterMenuOpen,
                verticalRailInlineTabs = pageVerticalRail,
                expandedInlineHeader = pageInlineHeader,
            )

            1 -> if (guest) {
                PageTitleBar(
                    title = "消息",
                    verticalRailActive = pageVerticalRail,
                    expandedInlineHeader = pageInlineHeader,
                )
            }

            else -> if (guest) {
                PageTitleBar(
                    title = "我",
                    titleColor = meTitleColor,
                    verticalRailActive = pageVerticalRail,
                    expandedInlineHeader = pageInlineHeader,
                    actions = {
                        if (!pageVerticalRail) {
                            HighlightedIconButton(
                                onClick = { nav.push(Route.Settings) },
                                modifier = Modifier.couiTopAppBarActionItem().testTag("top_settings"),
                            ) {
                                Icon(COUIIcons.Settings, "设置", Modifier.size(24.dp))
                            }
                        }
                    },
                )
            } else {
                var meMenuExpanded by remember { mutableStateOf(false) }
                val menuScheme = COUITheme.colorScheme
                val meCoverTopBarOverlay = LocalCoverTopBarOverlay.current
                val meOrigins = LocalImageOrigins.current
                val meHeaderPadding = when {
                    pageInlineHeader != null -> Modifier
                        .padding(
                            top = pageInlineHeader.topPadding,
                            start = pageInlineHeader.leftClearance,
                            end = pageInlineHeader.rightClearance,
                        )
                        .consumeWindowInsets(WindowInsets.statusBars)
                    pageVerticalRail -> Modifier.padding(top = 12.dp)
                    else -> Modifier.padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .then(
                            if (meCoverTopBarOverlay != null) {
                                Modifier.recordCoverTopBar(meCoverTopBarOverlay) {
                                    val viewing = meOrigins.viewing
                                    viewing != null && viewing in meCoverTopBarOverlay.coverUrls
                                }
                            } else {
                                Modifier
                            },
                        )
                        .then(meHeaderPadding),
                ) {
                    val meFoldSearch = showProfileFilter && App.settings.profileFoldSearchToMore
                    val meFoldFilter = showProfileFilter && App.settings.profileFoldFilterToMore
                    val meFilterGroupByTime = App.settings.profileMediaGroupByTime
                    val meFilterWaterfall = App.settings.profileMediaWaterfallAggregate
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(FeedTitleRowHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        ProfileTopAppBarSearchBar(
                        query = profileSearchQuery,
                        onQueryChange = onProfileSearchQueryChange,
                        expanded = showProfileFilter && profileSearchExpanded,
                        onExpandedChange = { isExpanded ->
                            if (isExpanded) onProfileSearchOpen() else onProfileSearchCancel()
                        },
                        onSearch = onProfileSearchSubmit,
                        onCancel = onProfileSearchCancel,
                        showSearchButton = showProfileFilter && !meFoldSearch,
                        modifier = Modifier.testTag("me_profile_search_bar"),
                        titleContent = {
                            Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                                Text(
                                    text = "我",
                                    color = meTitleColor,
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        },
                        extraActions = {
                            if (showProfileFilter && !meFoldFilter) {
                                ProfileContentFilterAction(
                                    filter = profileFilter,
                                    onOpenDateFilter = onOpenProfileFilter,
                                )
                            }
                            Box {
                                HighlightedIconButton(
                                    onClick = { meMenuExpanded = true },
                                    modifier = Modifier.couiTopAppBarActionItem().testTag("top_me_menu"),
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
                                                    .background(LocalContentColor.current),
                                            )
                                        }
                                    }
                                }
                                val meMessagesUnread = if (App.isUnreadReady()) App.unread.state.messagesBadgeTotal else 0
                                val meMenuEntries = buildList {
                                    if (meFoldSearch || meFoldFilter) {
                                        add(
                                            DropdownEntry(
                                                items = buildList {
                                                    if (meFoldSearch) {
                                                        add(
                                                            DropdownItem(
                                                                text = "搜索主页微博",
                                                                summary = profileFilter.query.trim().takeIf { it.isNotEmpty() }?.let { "当前：$it" },
                                                                icon = { iconModifier ->
                                                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                        Icon(
                                                                            imageVector = COUIIcons.Search,
                                                                            contentDescription = null,
                                                                            modifier = Modifier.size(18.dp),
                                                                            tint = menuScheme.onSurfaceContainer,
                                                                        )
                                                                    }
                                                                },
                                                                onClick = {
                                                                    meMenuExpanded = false
                                                                    onProfileSearchOpen()
                                                                },
                                                            ),
                                                        )
                                                    }
                                                    if (meFoldFilter) {
                                                        add(
                                                            DropdownItem(
                                                                text = "筛选与显示",
                                                                summary = profileFilterMenuSummary(
                                                                    filter = profileFilter,
                                                                    groupByTime = meFilterGroupByTime,
                                                                    waterfallAggregate = meFilterWaterfall,
                                                                ),
                                                                icon = { iconModifier ->
                                                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                        Icon(
                                                                            imageVector = COUIIcons.Filter,
                                                                            contentDescription = null,
                                                                            modifier = Modifier.size(18.dp),
                                                                            tint = if (profileFilter.sheetFilterActive) {
                                                                                COUITheme.colorScheme.primary
                                                                            } else {
                                                                                menuScheme.onSurfaceContainer
                                                                            },
                                                                        )
                                                                    }
                                                                },
                                                                children = buildProfileFilterMenuItems(
                                                                    filter = profileFilter,
                                                                    onOpenDateFilter = onOpenProfileFilter,
                                                                    groupByTime = meFilterGroupByTime,
                                                                    waterfallAggregate = meFilterWaterfall,
                                                                    onDismiss = { meMenuExpanded = false },
                                                                ),
                                                            ),
                                                        )
                                                    }
                                                },
                                            ),
                                        )
                                    }
                                    add(
                                        DropdownEntry(
                                            items = listOf(
                                                DropdownItem(
                                                    text = "消息",
                                                    icon = { iconModifier ->
                                                        Box(iconModifier, contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = CoboIcons.MessagesOutline,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp),
                                                                tint = menuScheme.onSurfaceContainer,
                                                            )
                                                        }
                                                    },
                                                    hint = meMessagesUnread.takeIf { it > 0 }?.let { count ->
                                                        { Badge(count = count.coerceAtMost(99)) }
                                                    },
                                                    onClick = { nav.push(Route.Messages()) },
                                                ),
                                                DropdownItem(
                                                    text = "设置",
                                                    icon = { iconModifier ->
                                                        Box(iconModifier, contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = COUIIcons.Settings,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp),
                                                                tint = menuScheme.onSurfaceContainer,
                                                            )
                                                        }
                                                    },
                                                    onClick = { nav.push(Route.Settings) },
                                                ),
                                                DropdownItem(
                                                    text = "编辑资料",
                                                    icon = { iconModifier ->
                                                        Box(iconModifier, contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = COUIIcons.Edit,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(18.dp),
                                                                tint = menuScheme.onSurfaceContainer,
                                                            )
                                                        }
                                                    },
                                                    onClick = onEditProfile,
                                                ),
                                            ),
                                        ),
                                    )
                                }
                                OverlayCascadingListPopup(
                                    show = meMenuExpanded,
                                    entries = meMenuEntries,
                                    popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                                    onDismissRequest = { meMenuExpanded = false },
                                )
                            }
                        },
                        )
                    }
                }
            }
                                }
                            }
                        }
                        }
                    },
                ) { measurables, constraints ->
                    val placeable = measurables.first().measure(constraints)
                    layout(placeable.width, placeable.height) {
                        if (titleMounted) placeable.place(0, 0)
                    }
                }
            }
        }
    }
}

/**
 * Single-row page header for the tabs that have no segment row. It repeats the feed's title row
 * exactly — same height, title size and action slot — so the search, 通知 and 设置 buttons all land
 * on the same pixel across the three tabs.
 */
@Composable
private fun PageTitleBar(
    title: String,
    titleColor: Color = COUITheme.colorScheme.onSurface,
    verticalRailActive: Boolean = false,
    expandedInlineHeader: com.cobo.app.platform.ExpandedInlineHeaderSpec? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val barPadding = when {
        expandedInlineHeader != null -> Modifier
            .padding(
                top = expandedInlineHeader.topPadding,
                start = expandedInlineHeader.leftClearance,
                end = expandedInlineHeader.rightClearance,
            )
            .consumeWindowInsets(WindowInsets.statusBars)
        verticalRailActive -> Modifier.padding(top = 12.dp)
        else -> Modifier.padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
    }
    Column(
        Modifier
            .fillMaxWidth()
            .then(barPadding),
    ) {
        Box(Modifier.fillMaxWidth().height(FeedTitleRowHeight)) {
            Text(
                title,
                color = titleColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 16.dp),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = TopAppBarDefaults.ActionIconPadding),
                horizontalArrangement = Arrangement.spacedBy(
                    TopAppBarDefaults.ActionMenuItemSpacing,
                    Alignment.End,
                ),
                verticalAlignment = Alignment.CenterVertically,
                content = actions,
            )
        }
    }
}

private const val CirclePage = 0
private const val FollowPage = 1
private const val RecommendPage = 2

private val FeedTabLabels = listOf("好友圈", "关注", "推荐")
private val FeedTabTags = listOf("feed_tab_circle", "feed_tab_follow", "feed_tab_recommend")

/** Height of the feed header's title row; matches [TopAppBarDefaults.CollapsedHeight] (52dp) so dual-pane top bars align on the same horizontal line (C1). */
internal val FeedTitleRowHeight = TopAppBarDefaults.CollapsedHeight

/**
 * 首页标题行的滚动折叠目标：极简顶栏、自动隐藏浮动栏或搜索展开时保持展开，
 * 由 `hideProgress` / 搜索态接管显隐；其余情况沿用列表滚动折叠，避免普通阅读回滑时误露搜索栏。
 */
internal fun resolveFeedTitleFoldTarget(
    raw: Float,
    minimalTopBar: Boolean,
    autoHideFloatingBars: Boolean,
    homeSearchExpanded: Boolean,
): Float = if (minimalTopBar || autoHideFloatingBars || homeSearchExpanded) 0f else raw

/**
 * 搜索结果态下搜索框与筛选胶囊行之间的间距：便签两行顶栏的实测视觉距离是 17dp，
 * 52dp 的标题行里搜索框下方留 6dp，再空 11dp 正好对齐。
 */
internal val SearchChipRowGap = 11.dp

@Stable
private class SearchFocusGate {
    var allowed by mutableStateOf(false)
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun NoAutoFocusSearchBarContainer(
    expanded: Boolean,
    focusGate: SearchFocusGate,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    if (!enabled) {
        content()
        return
    }
    val focusManager = LocalFocusManager.current
    val baseKeyboard = LocalSoftwareKeyboardController.current
    val guardedKeyboard = remember(baseKeyboard, focusGate) {
        baseKeyboard?.let { delegate ->
            object : SoftwareKeyboardController {
                override fun show() {
                    if (focusGate.allowed) delegate.show()
                }

                override fun hide() {
                    delegate.hide()
                }
            }
        }
    }
    val inputInterceptor = remember(focusGate) {
        PlatformTextInputInterceptor { request, nextHandler ->
            if (focusGate.allowed) {
                nextHandler.startInputMethod(request)
            } else {
                awaitCancellation()
            }
        }
    }
    var unexpectedFocusTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(unexpectedFocusTick, expanded) {
        if (unexpectedFocusTick > 0 && expanded && !focusGate.allowed) {
            focusManager.clearFocus(force = true)
        }
    }
    InterceptPlatformTextInput(interceptor = inputInterceptor) {
        CompositionLocalProvider(LocalSoftwareKeyboardController provides guardedKeyboard) {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                    .pointerInput(expanded, focusGate) {
                        if (!expanded) return@pointerInput
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.any { it.pressed && !it.previousPressed }) {
                                    focusGate.allowed = true
                                }
                            }
                        }
                    }
                    .onFocusChanged { state ->
                        if (expanded && !focusGate.allowed && state.hasFocus) {
                            unexpectedFocusTick++
                        }
                    }
                    .focusProperties {
                        if (expanded) canFocus = focusGate.allowed
                    },
            ) {
                content()
            }
        }
    }
}

@Composable
private fun FeedTitleRow(
    minimalTopBar: Boolean,
    minimalTopBarTiny: Boolean,
    showCenterArrow: Boolean,
    showTopBarAvatar: Boolean,
    topBarAvatarUrl: String?,
    onTopBarAvatarClick: () -> Unit,
    topAvatarMenuExpanded: Boolean,
    onTopAvatarMenuDismiss: () -> Unit,
    topAvatarMenuContent: (@Composable () -> Unit)?,
    feedPager: PagerState,
    feedTabs: List<FeedTabSpec>,
    guest: Boolean,
    centerTab: FeedTabSelection,
    centerOptions: List<FeedTabSelection>,
    filterMenuExpanded: Boolean,
    onFilterMenuDismiss: () -> Unit,
    onCenterSelected: (FeedTabSelection) -> Unit,
    onFeedTabSelect: (Int) -> Unit,
    onFeedFilterClick: () -> Unit,
    hideProgress: State<Float>,
    collapsed: () -> Float,
    titleHeightPx: Float,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    searchExpanded: Boolean,
    searchFocusGate: SearchFocusGate,
    onSearchOpen: () -> Unit,
    onSearchCancel: () -> Unit,
    onSearchSubmit: (String) -> Unit,
    filtersVisible: Boolean,
    filtersAlpha: () -> Float,
    resultsState: SearchResultsState,
    searchListState: LazyListState,
    searchGridState: LazyStaggeredGridState? = null,
    searchTopBarBounds: TopBarBounds? = null,
    panelAlpha: () -> Float,
    feedTitleBackdrop: Backdrop? = null,
    onFilterMenuOpen: () -> Unit,
    verticalRailInlineTabs: Boolean = false,
    expandedInlineHeader: com.cobo.app.platform.ExpandedInlineHeaderSpec? = null,
) {
    val scheme = COUITheme.colorScheme
    val blur = blurEffectsEnabled()
    val barDensity = LocalDensity.current
    val screenBackdrop = LocalBackdrop.current
    val statusBarTopPx = with(barDensity) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
    val feedHasTabs = feedTabs.size > 1
    val duoFoldedTabsOnly = false
    val duoExpandedInline = expandedInlineHeader != null && feedHasTabs
    val fusedTabsVisible = (minimalTopBar || duoExpandedInline) && feedHasTabs
    val barAutoHidden by remember(duoExpandedInline, searchExpanded, hideProgress) {
        derivedStateOf {
            !duoExpandedInline && !searchExpanded &&
                hideProgress.value >= FloatingBarNonInteractiveThreshold
        }
    }
    val searchBarEnabled by remember(searchExpanded, barAutoHidden) {
        derivedStateOf { searchExpanded || (!barAutoHidden && collapsed() < 0.95f) }
    }
    val showSearchSemantics by remember(searchExpanded, barAutoHidden) {
        derivedStateOf { !searchExpanded && !barAutoHidden && collapsed() < 0.95f }
    }

    val searchFilterTabs = rememberSearchFilterTabs()
    val barTopPaddingModifier = when {
        duoExpandedInline && expandedInlineHeader != null -> Modifier
            .padding(
                top = expandedInlineHeader.topPadding,
                start = expandedInlineHeader.leftClearance,
                end = expandedInlineHeader.rightClearance,
            )
            .consumeWindowInsets(WindowInsets.statusBars)
        else -> Modifier
    }
    val cameraCenterY = LocalVerticalRailCameraCenterY.current
    val statusBarTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // SearchFilterTopAppBar 内部已带 statusBars 顶部留白，扣除后才能让标签行严格对齐外屏摄像头水平中线（C1）。
    val railHeaderTopPad = if (verticalRailInlineTabs) {
        if (cameraCenterY != null) (cameraCenterY - statusBarTopDp - FeedTitleRowHeight / 2f).coerceAtLeast(0.dp) else 12.dp
    } else {
        0.dp
    }
    val feedTopLeftCorner = rememberScreenCornerRadii().topLeft
    val effectiveFirstRowHeight = when {
        verticalRailInlineTabs && searchExpanded && filtersVisible ->
            if (cameraCenterY != null) {
                (cameraCenterY + 21.dp + 2.dp - statusBarTopDp).coerceAtLeast(44.dp)
            } else if (feedTopLeftCorner >= 36f) {
                61.dp
            } else {
                56.dp
            }
        verticalRailInlineTabs -> FeedTitleRowHeight + railHeaderTopPad
        else -> FeedTitleRowHeight
    }
    val effectiveRowGap = if (verticalRailInlineTabs) 4.dp else SearchChipRowGap
    // 双行顶栏的隐藏行程与 MainBarUnderlay 的材质层保持一致，标题行与 tab 行随材质整条上移，
    // 避免展开途中文字相对渐变模糊区错位出现“无模糊”观感。
    val feedTitleHideDistancePx = if (!minimalTopBar && feedHasTabs) {
        titleHeightPx + with(barDensity) {
            (TwoRowTopAppBarDefaults.SecondRowGap +
                TabRowDefaults.TabRowWithContourHeight +
                TwoRowTopAppBarDefaults.SecondRowBottom).toPx()
        }
    } else {
        statusBarTopPx + titleHeightPx
    }
    CoboSearchFilterTopAppBar(
        filters = if (filtersVisible) searchFilterTabs else null,
        selectedFilter = resultsState.tab.ordinal,
        onFilterSelected = { index ->
            SearchTab.entries.getOrNull(index)?.let(resultsState::selectTab)
        },
        modifier = Modifier
            .fillMaxWidth()
            .then(barTopPaddingModifier)
            .then(if (searchExpanded && searchTopBarBounds != null) Modifier.reportTopBarBottom(searchTopBarBounds) else Modifier)
            .then(
                if (!duoFoldedTabsOnly && !duoExpandedInline && !searchExpanded) {
                    Modifier
                        .offset {
                            val hp = hideProgress.value.coerceIn(0f, 1f)
                            IntOffset(0, -(hp * feedTitleHideDistancePx).roundToInt())
                        }
                        .graphicsLayer {
                            val hp = hideProgress.value.coerceIn(0f, 1f)
                            alpha = (1f - hp * 1.25f).coerceIn(0f, 1f)
                        }
                        .drawWithContent {
                            val hp = hideProgress.value.coerceIn(0f, 1f)
                            if (1f - hp * 1.25f > 0.001f) drawContent()
                        }
                } else {
                    Modifier
                },
            )
            .then(if (barAutoHidden) Modifier.clearAndSetSemantics {} else Modifier),
        firstRowHeight = effectiveFirstRowHeight,
        rowGap = effectiveRowGap,
        leadingIcon = if (filtersVisible) COUIIcons.GridView else null,
        onLeadingIconClick = onFilterMenuOpen,
        filterContentPadding = PaddingValues(horizontal = searchHorizontalPadding()),
        containerColor = pageContainerColor(),
        backdrop = if (searchExpanded || filtersVisible) screenBackdrop else null,
        scrollFraction = {
            val base = panelAlpha()
            if (base <= 0f) {
                0f
            } else {
                val scroll = when {
                    searchGridState != null && filtersVisible -> twoRowStaggeredGridScrollAlpha(searchGridState, barDensity)
                    searchGridState != null -> staggeredGridScrollAlpha(searchGridState, barDensity)
                    filtersVisible -> twoRowListScrollAlpha(searchListState, barDensity)
                    else -> listScrollAlpha(searchListState, barDensity)
                }
                base * scroll
            }
        },
        filtersAlpha = filtersAlpha,
    ) {
        CompositionLocalProvider(LocalBackdrop provides if (searchExpanded || filtersVisible) LocalBackdrop.current else screenBackdrop) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(effectiveFirstRowHeight)
                .then(if (verticalRailInlineTabs) Modifier.padding(top = railHeaderTopPad) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            val rowTotalWidth = maxWidth
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        // 按钮居中在标题行里，行高不变时折一半才是原来那条轨迹。
                        val c = collapsed()
                        translationY = -c * titleHeightPx / 2f
                        alpha = 1f - c
                    }
                    .drawWithContent {
                        if (1f - collapsed() > 0.001f) drawContent()
                    },
                contentAlignment = Alignment.Center,
            ) {
                val feedSearchKeyModifier = Modifier
                    .fillMaxWidth()
                    .onPreviewKeyEvent { event ->
                        val enter = event.key == Key.Enter ||
                            event.key == Key.NumPadEnter ||
                            event.key == Key.Search
                        if (searchExpanded && event.type == KeyEventType.KeyDown && enter) {
                            onSearchSubmit(searchQuery)
                            true
                        } else {
                            false
                        }
                    }
                val feedSearchTrailing: @Composable () -> Unit = {
                    if (searchQuery.isNotEmpty()) {
                        val clearTint = scheme.onSurface.copy(alpha = 0.28f)
                        Canvas(
                            modifier = Modifier
                                .size(36.dp)
                                .semantics { contentDescription = "清除" }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { onSearchQueryChange("") },
                                ),
                        ) {
                            val unit = size.width / 36f
                            drawCircle(clearTint, radius = 9f * unit)
                            val path = Path().apply {
                                moveTo(18f, 16.868f)
                                lineTo(15.031f, 13.898f)
                                lineTo(13.899f, 15.03f)
                                lineTo(16.869f, 18f)
                                lineTo(13.898f, 20.97f)
                                lineTo(15.03f, 22.101f)
                                lineTo(18f, 19.131f)
                                lineTo(20.97f, 22.101f)
                                lineTo(22.102f, 20.969f)
                                lineTo(19.132f, 18f)
                                lineTo(22.101f, 15.03f)
                                lineTo(20.969f, 13.899f)
                                close()
                            }
                            withTransform({ scale(unit, unit, Offset.Zero) }) {
                                drawPath(path, Color.White)
                            }
                        }
                    }
                }
                val feedTitleContent: @Composable () -> Unit = {
                        val brandInteractive = !searchExpanded && !barAutoHidden && collapsed() < 0.95f
                        // 标题行中的品牌与分段标签栏属于首页信息流（展开搜索时淡出、收起时淡入），
                        // 固定采样首页的 feedTopBarBackdrop，避免展开首帧切到尚未录制或纯色的 searchBackdrop 导致标签栏瞬间变不透明。
                        val titleBackdrop = feedTitleBackdrop ?: screenBackdrop
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .drawWithContent { if (!(searchExpanded && panelAlpha() >= 0.999f)) drawContent() },
                        ) {
                        if (duoFoldedTabsOnly) {
                            BoxWithConstraints(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(FeedTitleRowHeight),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                CompositionLocalProvider(LocalBackdrop provides titleBackdrop) {
                                    FeedTabs(
                                        pager = feedPager,
                                        feedTabs = feedTabs,
                                        filterMenu = !guest,
                                        centerTab = centerTab,
                                        centerOptions = centerOptions,
                                        filterMenuExpanded = filterMenuExpanded,
                                        onFilterMenuDismiss = onFilterMenuDismiss,
                                        onCenterSelected = onCenterSelected,
                                        onSelect = onFeedTabSelect,
                                        onFilterClick = onFeedFilterClick,
                                        showCenterArrow = showCenterArrow,
                                        inline = true,
                                        tiny = false,
                                        maxAvailableWidth = (maxWidth - 4.dp).coerceAtLeast(0.dp),
                                    )
                                }
                            }
                        } else if (fusedTabsVisible) {
                            val rowTotalWidthPx = with(barDensity) { rowTotalWidth.toPx() }
                            val sidePaddingPx = with(barDensity) { 16.dp.toPx() }
                            val minGapPx = with(barDensity) { 6.dp.toPx() }
                            Layout(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(FeedTitleRowHeight),
                                content = {
                                    CompositionLocalProvider(LocalBackdrop provides titleBackdrop) {
                                        FeedTopBarBrand(
                                            showAvatar = showTopBarAvatar,
                                            avatarUrl = topBarAvatarUrl,
                                            onAvatarClick = { if (brandInteractive) onTopBarAvatarClick() },
                                            avatarMenuExpanded = topAvatarMenuExpanded,
                                            onAvatarMenuDismiss = onTopAvatarMenuDismiss,
                                            avatarMenuContent = topAvatarMenuContent,
                                        )
                                    }
                                    BoxWithConstraints(contentAlignment = Alignment.Center) {
                                        CompositionLocalProvider(LocalBackdrop provides titleBackdrop) {
                                            FeedTabs(
                                                pager = feedPager,
                                                feedTabs = feedTabs,
                                                filterMenu = !guest,
                                                centerTab = centerTab,
                                                centerOptions = centerOptions,
                                                filterMenuExpanded = filterMenuExpanded,
                                                onFilterMenuDismiss = onFilterMenuDismiss,
                                                onCenterSelected = onCenterSelected,
                                                onSelect = onFeedTabSelect,
                                                onFilterClick = onFeedFilterClick,
                                                showCenterArrow = showCenterArrow,
                                                inline = true,
                                                tiny = minimalTopBarTiny,
                                                maxAvailableWidth = maxWidth,
                                            )
                                        }
                                    }
                                },
                            ) { measurables, constraints ->
                                val titlePlaceable = measurables[0].measure(
                                    constraints.copy(minWidth = 0, minHeight = 0),
                                )
                                val gapPx = minGapPx.roundToInt()
                                val maxTabsWidth = (constraints.maxWidth - titlePlaceable.width - gapPx * 2)
                                    .coerceAtLeast(0)
                                val tabsPlaceable = measurables[1].measure(
                                    constraints.copy(minWidth = 0, maxWidth = maxTabsWidth, minHeight = 0),
                                )
                                layout(constraints.maxWidth, constraints.maxHeight) {
                                    val titleY = (constraints.maxHeight - titlePlaceable.height) / 2
                                    titlePlaceable.placeRelative(0, titleY)

                                    val screenCenterInTitleCoords = (rowTotalWidthPx / 2f - sidePaddingPx).roundToInt()
                                    val desiredX = screenCenterInTitleCoords - tabsPlaceable.width / 2
                                    val minX = titlePlaceable.width + gapPx
                                    val maxX = (constraints.maxWidth - tabsPlaceable.width - gapPx).coerceAtLeast(minX)
                                    val tabsX = desiredX.coerceIn(minX, maxX)
                                    val tabsY = (constraints.maxHeight - tabsPlaceable.height) / 2
                                    tabsPlaceable.placeRelative(tabsX, tabsY)
                                }
                            }
                        } else {
                            // Only the title folds away under the status bar; clipping the whole row
                            // cuts the search button's halo and shared transition overlay off.
                            val centerBrandVertically = minimalTopBar || showTopBarAvatar
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(FeedTitleRowHeight)
                                    .clipToBounds(),
                            ) {
                                CompositionLocalProvider(LocalBackdrop provides titleBackdrop) {
                                    FeedTopBarBrand(
                                        showAvatar = showTopBarAvatar,
                                        avatarUrl = topBarAvatarUrl,
                                        onAvatarClick = { if (brandInteractive) onTopBarAvatarClick() },
                                        avatarMenuExpanded = topAvatarMenuExpanded,
                                        onAvatarMenuDismiss = onTopAvatarMenuDismiss,
                                        avatarMenuContent = topAvatarMenuContent,
                                        modifier = Modifier
                                            .align(if (centerBrandVertically) Alignment.CenterStart else Alignment.BottomStart)
                                            .then(if (centerBrandVertically) Modifier else Modifier.padding(bottom = 6.dp))
                                            .graphicsLayer {
                                                // 外层已移动 -collapsed * titleHeightPx / 2f，这里补齐另一半以保持原轨迹。
                                                translationY = -collapsed() * titleHeightPx / 2f
                                            },
                                    )
                                }
                            }
                        }
                        }
                    }
                if (verticalRailInlineTabs) {
                    VerticalRailInlineSearchSlot(
                        expanded = searchExpanded,
                        titleContent = feedTitleContent,
                        searchContent = {
                            NoAutoFocusSearchBarContainer(
                                expanded = searchExpanded,
                                focusGate = searchFocusGate,
                                enabled = !App.settings.searchAutoFocus,
                            ) {
                                TopAppBarSearchBar(
                                    query = searchQuery,
                                    onQueryChange = onSearchQueryChange,
                                    expanded = true,
                                    onExpandedChange = { isExpanded ->
                                        if (isExpanded) onSearchOpen() else onSearchCancel()
                                    },
                                    modifier = feedSearchKeyModifier,
                                    placeholder = "搜索微博 / 图片 / 视频 / 用户 / 超话",
                                    cancelText = null,
                                    onSearch = onSearchSubmit,
                                    onCancel = onSearchCancel,
                                    enabled = searchBarEnabled,
                                    showSearchButton = false,
                                    searchButtonContentDescription = "搜索",
                                    backdrop = LocalBackdrop.current,
                                    gradientColor = Color.Transparent,
                                    trailingIcon = feedSearchTrailing,
                                    titleContent = {},
                                )
                            }
                        },
                    )
                } else {
                    NoAutoFocusSearchBarContainer(
                        expanded = searchExpanded,
                        focusGate = searchFocusGate,
                        enabled = !App.settings.searchAutoFocus,
                    ) {
                        TopAppBarSearchBar(
                            query = searchQuery,
                            onQueryChange = onSearchQueryChange,
                            expanded = searchExpanded,
                            onExpandedChange = { isExpanded ->
                                if (isExpanded) onSearchOpen() else onSearchCancel()
                            },
                            modifier = feedSearchKeyModifier,
                            placeholder = "搜索微博 / 图片 / 视频 / 用户 / 超话",
                            cancelText = "取消",
                            onSearch = onSearchSubmit,
                            onCancel = onSearchCancel,
                            enabled = searchBarEnabled,
                            showSearchButton = true,
                            searchButtonContentDescription = "搜索",
                            backdrop = LocalBackdrop.current,
                            gradientColor = Color.Transparent,
                            trailingIcon = feedSearchTrailing,
                            titleContent = feedTitleContent,
                        )
                    }
                }
            }
            if (showSearchSemantics && !verticalRailInlineTabs) {
                val endInset = if (blur) 20.dp else 16.dp
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = endInset)
                        .graphicsLayer { translationY = -collapsed() * titleHeightPx / 2f },
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .semantics {
                                role = Role.Button
                                onClick {
                                    onSearchOpen()
                                    true
                                }
                            }
                            .testTag("top_search"),
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun FeedTopBarBrand(
    showAvatar: Boolean,
    avatarUrl: String?,
    onAvatarClick: () -> Unit,
    avatarMenuExpanded: Boolean = false,
    onAvatarMenuDismiss: () -> Unit = {},
    avatarMenuContent: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    if (showAvatar) {
        Box(
            modifier = modifier
                .size(36.dp)
                .clip(CircleShape)
                .border(0.8.dp, scheme.dividerLine, CircleShape)
                .semantics {
                    role = Role.Button
                    contentDescription = "账号菜单"
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onAvatarClick,
                )
                .testTag("top_bar_avatar"),
            contentAlignment = Alignment.Center,
        ) {
            Avatar(
                url = avatarUrl,
                size = 36.dp,
            )
            if (avatarMenuContent != null) {
                OverlayListPopup(
                    show = avatarMenuExpanded,
                    popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                    alignment = PopupPositionProvider.Align.Start,
                    maxHeight = NavigationPopupMenuDefaults.MaxHeight,
                    minWidth = NavigationPopupMenuDefaults.MinWidth,
                    onDismissRequest = onAvatarMenuDismiss,
                ) {
                    ListPopupColumn {
                        avatarMenuContent()
                    }
                }
            }
        }
    } else {
        Text(
            "Cobo",
            color = scheme.onSurface,
            fontSize = 24.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = modifier,
        )
    }
}

/**
 * 首页顶栏的分段选择器。
 *
 * 外观与交互全部来自 `../coui` 的 [TabRowWithContour]（胶囊玻璃材质 + 选中胶囊落影 + 跟手高光），
 * 这里负责按栏数固定等宽（或极简顶栏下使用 Tiny 紧凑宽度）、把中间那格接上内置流与关注分组的二级菜单、
 * 把点击与左右拖动都换算成翻页。
 */
@Composable
private fun FeedTabs(
    pager: PagerState,
    feedTabs: List<FeedTabSpec>,
    filterMenu: Boolean,
    centerTab: FeedTabSelection,
    centerOptions: List<FeedTabSelection>,
    filterMenuExpanded: Boolean,
    onFilterMenuDismiss: () -> Unit,
    onCenterSelected: (FeedTabSelection) -> Unit,
    onSelect: (Int) -> Unit,
    onFilterClick: () -> Unit,
    showCenterArrow: Boolean = true,
    inline: Boolean = false,
    tiny: Boolean = false,
    maxAvailableWidth: Dp = Dp.Unspecified,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    val backdrop = LocalBackdrop.current
    // 透明模糊那档要 API 34+（原生 RuntimeShader）且用户没关模糊，否则退回不透明胶囊。
    // 这里的判断和库内一致，颜色也跟着换，免得玻璃档还挂着一层不透明底色。
    val glass = backdrop != null && isBlurEnabled()
    val labels = feedTabs.map { it.label }

    // 点一下先把指示器挪过去、再让列表跟上；等 pager 停稳就把临时值交还给 pager。
    // 不跟 pager 的中间页走，长距离切换时指示器不会一格一格地过。
    var pendingPage by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(pager.currentPage, pager.isScrollInProgress) {
        if (!pager.isScrollInProgress) pendingPage = null
    }
    val selectedIndex = (pendingPage ?: pager.targetPage).coerceIn(0, max(0, feedTabs.lastIndex))

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val baseMeasureStyle = COUITheme.textStyles.main
    val couiMeasureStyle = remember(baseMeasureStyle) {
        baseMeasureStyle.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
    val arrowSpacerDp = if (inline && feedTabs.size >= 3) {
        if (tiny) 1.5.dp else 2.dp
    } else if (inline) {
        2.dp
    } else {
        3.dp
    }
    val arrowWidthDp = if (inline && feedTabs.size >= 3) {
        if (tiny) 8.5.dp else 10.dp
    } else if (inline) {
        11.dp
    } else {
        12.dp
    }
    val arrowHeightDp = if (inline && feedTabs.size >= 3) {
        if (tiny) 14.dp else 17.dp
    } else if (inline) {
        18.dp
    } else {
        20.5.dp
    }

    data class InlineLayoutConfig(
        val fontSizeSp: Float,
        val totalWidth: Dp,
        val minWidth: Dp,
        val maxWidth: Dp,
        val segmentPadding: Dp,
        val innerPadding: Dp,
    )

    val inlineConfig: InlineLayoutConfig? = if (inline) {
        val contourPad = if (tiny) TabRowDefaults.TabRowWithContourTinyPadding else TabRowDefaults.TabRowWithContourPadding
        val contourPadPx = with(density) { contourPad.roundToPx() }
        val maxTotalPx = if (maxAvailableWidth.isSpecified) {
            with(density) { maxAvailableWidth.roundToPx() }
        } else {
            Int.MAX_VALUE
        }
        val minSegPx = with(density) { (if (feedTabs.size >= 3) 56.dp else 64.dp).roundToPx() }
        val textSlackPx = with(density) { 2.5.dp.roundToPx() }
        val arrowExtraPx = with(density) { (arrowSpacerDp + arrowWidthDp).roundToPx() }
        // (fontSizeSp, couiSegmentPadding, tabContentInnerPaddingPerSide)
        val candidates = if (feedTabs.size >= 3) {
            if (tiny) {
                listOf(
                    Triple(13f, 6.dp, 7.dp),
                    Triple(12.5f, 5.dp, 6.dp),
                    Triple(12f, 4.dp, 5.dp),
                    Triple(11.5f, 3.dp, 5.dp),
                    Triple(11f, 2.dp, 5.dp),
                )
            } else {
                listOf(
                    Triple(14f, 6.dp, 7.dp),
                    Triple(13.5f, 6.dp, 7.dp),
                    Triple(13f, 6.dp, 7.dp),
                    Triple(12.5f, 5.dp, 6.dp),
                    Triple(12f, 4.dp, 5.dp),
                    Triple(11.5f, 3.dp, 5.dp),
                    Triple(11f, 2.dp, 5.dp),
                )
            }
        } else {
            if (tiny) {
                listOf(
                    Triple(13f, 8.dp, 9.dp),
                    Triple(12.5f, 6.dp, 8.dp),
                    Triple(12f, 4.dp, 6.dp),
                )
            } else {
                listOf(
                    Triple(14f, 8.dp, 9.dp),
                    Triple(13.5f, 8.dp, 9.dp),
                    Triple(13f, 8.dp, 9.dp),
                    Triple(12.5f, 6.dp, 8.dp),
                    Triple(12f, 4.dp, 6.dp),
                )
            }
        }

        var chosen: InlineLayoutConfig? = null
        for ((fontSp, segPadDp, innerPadDp) in candidates) {
            val segPadPx = with(density) { segPadDp.roundToPx() }
            val innerPadPx = with(density) { (innerPadDp * 2).roundToPx() }
            val style = baseMeasureStyle.copy(fontSize = fontSp.sp, fontWeight = FontWeight.Medium)
            val contentWidths = feedTabs.map { spec ->
                val textW = ceil(textMeasurer.measure(spec.label, style, maxLines = 1).size.width.toFloat()).toInt() + textSlackPx
                val hasArrow = showCenterArrow && filterMenu && spec.isCenter
                (textW + (if (hasArrow) arrowExtraPx else 0) + innerPadPx).coerceAtLeast(minSegPx)
            }
            val equalSegPx = contentWidths.maxOrNull() ?: minSegPx
            val equalTotal = equalSegPx * feedTabs.size + contourPadPx * 2
            val naturalTotal = contentWidths.sum() + contourPadPx * 2
            val couiWidths = feedTabs.map { spec ->
                val textW = ceil(textMeasurer.measure(spec.label, couiMeasureStyle, maxLines = 1).size.width.toFloat()).toInt()
                (textW + segPadPx * 2 + 2).coerceAtLeast(minSegPx)
            }
            val couiTotal = couiWidths.sum() + contourPadPx * 2

            if (equalTotal <= maxTotalPx && couiTotal <= maxTotalPx) {
                val segDp = with(density) { equalSegPx.toDp() }
                chosen = InlineLayoutConfig(
                    fontSizeSp = fontSp,
                    totalWidth = with(density) { equalTotal.toDp() },
                    minWidth = segDp,
                    maxWidth = segDp,
                    segmentPadding = segPadDp,
                    innerPadding = innerPadDp,
                )
                break
            } else if (naturalTotal <= maxTotalPx && couiTotal <= maxTotalPx) {
                val neededExtra = if (showCenterArrow && filterMenu) arrowExtraPx else 0
                val totalWithSafety = max(naturalTotal, couiTotal + neededExtra).coerceAtMost(maxTotalPx)
                chosen = InlineLayoutConfig(
                    fontSizeSp = fontSp,
                    totalWidth = with(density) { totalWithSafety.toDp() },
                    minWidth = with(density) { minSegPx.toDp() },
                    maxWidth = Dp.Infinity,
                    segmentPadding = segPadDp,
                    innerPadding = innerPadDp,
                )
                break
            }
        }
        chosen ?: InlineLayoutConfig(
            fontSizeSp = 11.5f,
            totalWidth = if (maxAvailableWidth.isSpecified) maxAvailableWidth else 200.dp,
            minWidth = with(density) { minSegPx.toDp() },
            maxWidth = Dp.Infinity,
            segmentPadding = 8.dp,
            innerPadding = 6.dp,
        )
    } else {
        null
    }
    val labelFontSize = inlineConfig?.fontSizeSp?.sp ?: 14.sp

    TabRowWithContour(
        tabs = labels,
        selectedTabIndex = selectedIndex,
        onTabSelected = { index ->
            if (index != pager.currentPage) pendingPage = index
            onSelect(index)
        },
        // 中间那格同时是「关注」和分组菜单的入口：点它切过来的同时把菜单弹出来。
        onTabClick = { index ->
            if (filterMenu && feedTabs.getOrNull(index)?.isCenter == true) onFilterClick()
        },
        modifier = if (inlineConfig != null) {
            modifier.width(inlineConfig.totalWidth)
        } else {
            modifier
                .fillMaxWidth()
                .padding(horizontal = TopAppBarDefaults.TitlePadding)
        },
        colors = if (glass) {
            TabRowDefaults.tabRowColors(
                contentColor = scheme.onSurface,
                selectedContentColor = scheme.onSurface,
            )
        } else {
            TabRowDefaults.opaqueTabRowColors(
                contentColor = scheme.onSurface,
                selectedContentColor = scheme.onSurface,
            )
        },
        height = if (tiny) TabRowDefaults.TabRowWithContourTinyHeight else TabRowDefaults.TabRowWithContourHeight,
        cornerRadius = if (tiny) TabRowDefaults.TabRowWithContourTinyCornerRadius else TabRowDefaults.TabRowWithContourCornerRadius,
        contourPadding = if (tiny) TabRowDefaults.TabRowWithContourTinyPadding else TabRowDefaults.TabRowWithContourPadding,
        minWidth = inlineConfig?.minWidth ?: TabRowDefaults.TabRowWithContourMinWidth,
        maxWidth = inlineConfig?.maxWidth ?: Dp.Infinity,
        segmentPadding = inlineConfig?.segmentPadding ?: 8.dp,
        backdrop = backdrop,
        commitOnRelease = true,
        dragSelectionEnabled = true,
        touchMotionEnabled = true,
        tabModifier = { index -> Modifier.testTag(feedTabs[index].tag) },
        tabContent = { index, label, active ->
            val menu = filterMenu && feedTabs.getOrNull(index)?.isCenter == true
            // 两态同色，和系统 SegmentButton 一致：靠滑块和字重区分选中，不靠灰一档。
            val labelColor = scheme.onSurface
            Box(
                Modifier.fillMaxWidth().padding(horizontal = inlineConfig?.innerPadding ?: 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        label,
                        fontSize = labelFontSize,
                        fontWeight = FontWeight.Medium,
                        color = labelColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        // 箭头固定占一格，文字让出这一段：长分组名不会把箭头挤出格子。
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (menu && showCenterArrow) {
                        Spacer(Modifier.width(arrowSpacerDp))
                        Icon(
                            COUIIcons.Basic.ArrowUpDown,
                            contentDescription = null,
                            tint = labelColor,
                            modifier = Modifier.size(
                                width = arrowWidthDp,
                                height = arrowHeightDp,
                            ),
                        )
                    }
                }
                if (menu) {
                    // 内置流留在一级菜单；关注分组根据设置选择「收纳进二级菜单」或「直接平铺展开在一级菜单」。
                    val collapseFollowGroups = App.settings.collapseFollowGroups
                    OverlayCascadingListPopup(
                        show = filterMenuExpanded,
                        entries = buildCenterMenuEntries(
                            centerOptions = centerOptions,
                            centerTab = centerTab,
                            collapseFollowGroups = collapseFollowGroups,
                            onCenterSelected = onCenterSelected,
                        ),
                        popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                        onDismissRequest = onFilterMenuDismiss,
                    )
                }
            }
        },
    )
}

/**
 * 构建首页中间栏下拉菜单分段：第一段为「全部」，第二段为其余内置流，
 * 第三段按 [collapseFollowGroups] 将关注分组收进二级子菜单或直接全部平铺展开。
 */
internal fun buildCenterMenuEntries(
    centerOptions: List<FeedTabSelection>,
    centerTab: FeedTabSelection,
    collapseFollowGroups: Boolean,
    onCenterSelected: (FeedTabSelection) -> Unit,
): List<DropdownEntry> {
    val builtinOptions = centerOptions.filterNot { it.isGroup }
    val groupOptions = centerOptions.filter { it.isGroup }
    val currentGroupTitle = centerTab.group
        ?.takeIf { centerTab.isGroup }
        ?.title
        ?.takeIf { it.isNotBlank() }
    return buildList {
        if (builtinOptions.firstOrNull()?.item == FeedTabItem.Follow && builtinOptions.size > 1) {
            val follow = builtinOptions.first()
            add(
                DropdownEntry(
                    items = listOf(
                        DropdownItem(
                            text = FeedTabItem.centerMenuLabel(follow.item),
                            selected = follow.key == centerTab.key,
                            onClick = { onCenterSelected(follow) },
                        )
                    )
                )
            )
            val filters = builtinOptions.drop(1).map { option ->
                DropdownItem(
                    text = FeedTabItem.centerMenuLabel(option.item),
                    selected = option.key == centerTab.key,
                    onClick = { onCenterSelected(option) },
                )
            }
            if (filters.isNotEmpty()) add(DropdownEntry(items = filters))
        } else if (builtinOptions.isNotEmpty()) {
            add(
                DropdownEntry(
                    items = builtinOptions.map { option ->
                        DropdownItem(
                            text = FeedTabItem.centerMenuLabel(option.item),
                            selected = option.key == centerTab.key,
                            onClick = { onCenterSelected(option) },
                        )
                    }
                )
            )
        }
        if (groupOptions.isNotEmpty()) {
            if (collapseFollowGroups) {
                add(
                    DropdownEntry(
                        items = listOf(
                            DropdownItem(
                                text = FeedTabItem.Group.label,
                                selected = centerTab.isGroup,
                                summary = currentGroupTitle,
                                children = groupOptions.map { option ->
                                    DropdownItem(
                                        text = option.label,
                                        selected = option.key == centerTab.key,
                                        onClick = { onCenterSelected(option) },
                                    )
                                },
                            )
                        )
                    )
                )
            } else {
                add(
                    DropdownEntry(
                        items = groupOptions.map { option ->
                            DropdownItem(
                                text = option.label,
                                summary = FeedTabItem.Group.label,
                                selected = option.key == centerTab.key,
                                onClick = { onCenterSelected(option) },
                            )
                        }
                    )
                )
            }
        }
    }
}

internal enum class BottomLeftBallMode {
    Hidden,
    PinnedAction,
    NotificationsMoreMenu,
    SettingsSearch,
}

internal data class BottomBarAccessorySpec(
    val primaryItems: List<BottomBarItem>,
    val trailingItem: BottomBarItem?,
    val trailingItems: List<BottomBarItem> = listOfNotNull(trailingItem),
    val leftMode: BottomLeftBallMode,
    val showStartAccessory: Boolean,
    val showEndAccessory: Boolean,
) {
    val mountStartSlot: Boolean get() = showStartAccessory || !showEndAccessory
    val mountEndSlot: Boolean get() = true
}

internal fun resolveBottomBarAccessories(
    tab: Int,
    guest: Boolean,
    messagesAsNotifications: Boolean,
    itemOrder: List<BottomBarItem>,
    alwaysShowEndBall: Boolean = false,
    profileBottomLeftSearch: Boolean = false,
    showHomeBottomLeftBall: Boolean = true,
    showMessagesBottomLeftBall: Boolean = true,
): BottomBarAccessorySpec {
    val normalized = BottomBarItem.normalize(itemOrder)
    val basePrimary = normalized.take(BottomBarItem.MinCount)
    val trailingItems = normalized.drop(BottomBarItem.MinCount)
    val trailing = trailingItems.firstOrNull()
    val collapseEndPublish = !alwaysShowEndBall && trailingItems.size == 1 && trailing == BottomBarItem.Publish
    return when {
        tab == 2 -> BottomBarAccessorySpec(
            primaryItems = basePrimary,
            trailingItem = trailing,
            trailingItems = trailingItems,
            leftMode = if (profileBottomLeftSearch) BottomLeftBallMode.SettingsSearch else BottomLeftBallMode.Hidden,
            showStartAccessory = profileBottomLeftSearch,
            showEndAccessory = trailing != null && !collapseEndPublish,
        )
        tab == 1 && !guest -> BottomBarAccessorySpec(
            primaryItems = basePrimary,
            trailingItem = trailing,
            trailingItems = trailingItems,
            leftMode = if (showMessagesBottomLeftBall) BottomLeftBallMode.NotificationsMoreMenu else BottomLeftBallMode.Hidden,
            showStartAccessory = showMessagesBottomLeftBall,
            showEndAccessory = trailing != null && !(messagesAsNotifications && collapseEndPublish),
        )
        else -> BottomBarAccessorySpec(
            primaryItems = basePrimary,
            trailingItem = trailing,
            trailingItems = trailingItems,
            leftMode = if (showHomeBottomLeftBall) BottomLeftBallMode.PinnedAction else BottomLeftBallMode.Hidden,
            showStartAccessory = showHomeBottomLeftBall,
            showEndAccessory = trailing != null,
        )
    }
}

@Composable
private fun FloatingBottomBar(
    tab: Int,
    itemOrder: List<BottomBarItem>,
    alwaysShowEndBall: Boolean = false,
    profileBottomLeftSearch: Boolean = false,
    showHomeBottomLeftBall: Boolean = true,
    showMessagesBottomLeftBall: Boolean = true,
    messagesUnread: Int = 0,
    notificationsUnread: Int = 0,
    guest: Boolean = false,
    messagesAsNotifications: Boolean = false,
    unreadState: UnreadState = UnreadState(),
    currentNotificationTab: NotificationTab? = null,
    onSelectNotificationTab: (NotificationTab) -> Unit = {},
    onTab: (Int) -> Unit,
    feedTabTapAction: FeedTabTapAction,
    bottomLeftAction: BottomLeftAction,
    onBottomLeftClick: () -> Unit,
    onBottomLeftActionTrigger: (BottomLeftAction) -> Unit,
    onBottomLeftPinSelect: (BottomLeftAction) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenBottomBarSettings: () -> Unit = {},
    onOpenSettingsSearch: () -> Unit = {},
    menuEnabled: Boolean,
    onFeedAction: (FeedTopAction) -> Unit,
    onPublish: () -> Unit,
    onItemAction: (BottomBarItem) -> Unit = {},
    onMenuExpandedChange: (Boolean) -> Unit = {},
    profileAvatarUrl: String? = null,
    profileOverflowMenu: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val accessorySpec = remember(
        tab,
        guest,
        messagesAsNotifications,
        itemOrder,
        alwaysShowEndBall,
        profileBottomLeftSearch,
        showHomeBottomLeftBall,
        showMessagesBottomLeftBall,
    ) {
        resolveBottomBarAccessories(
            tab = tab,
            guest = guest,
            messagesAsNotifications = messagesAsNotifications,
            itemOrder = itemOrder,
            alwaysShowEndBall = alwaysShowEndBall,
            profileBottomLeftSearch = profileBottomLeftSearch,
            showHomeBottomLeftBall = showHomeBottomLeftBall,
            showMessagesBottomLeftBall = showMessagesBottomLeftBall,
        )
    }
    val primaryItems = accessorySpec.primaryItems
    val trailingItem = accessorySpec.trailingItem
    val trailingItems = accessorySpec.trailingItems
    var renderedLeftMode by remember {
        mutableStateOf(
            if (accessorySpec.leftMode == BottomLeftBallMode.Hidden) BottomLeftBallMode.PinnedAction else accessorySpec.leftMode,
        )
    }
    if (accessorySpec.leftMode != BottomLeftBallMode.Hidden) {
        renderedLeftMode = accessorySpec.leftMode
    }
    var renderedTrailingItem by remember {
        mutableStateOf(trailingItem ?: BottomBarItem.Publish)
    }
    if (trailingItem != null) {
        renderedTrailingItem = trailingItem
    }
    val tapScope = rememberCoroutineScope()
    var lastFeedTapAt by remember { mutableLongStateOf(0L) }
    var pendingSingleTapJob by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(tab, feedTabTapAction, menuEnabled) {
        if (tab != 0 || feedTabTapAction != FeedTabTapAction.SingleTapTopReturn || !menuEnabled) {
            pendingSingleTapJob?.cancel()
            pendingSingleTapJob = null
        }
        if (!menuEnabled) lastFeedTapAt = 0L
    }
    val onFeedTap: () -> Unit = {
        when (feedTabTapAction) {
            FeedTabTapAction.DoubleTapRefresh -> {
                // 默认关闭增强手势：保持原有「单击切页、320ms 内双击回顶/刷新」逻辑。
                val now = uptimeMillis()
                if (now - lastFeedTapAt <= 320L) {
                    lastFeedTapAt = 0L
                    onFeedAction(FeedTopAction.LegacyDoubleTap)
                } else {
                    lastFeedTapAt = now
                }
                onTab(0)
            }
            FeedTabTapAction.SingleTapTopReturn -> {
                if (tab != 0) {
                    pendingSingleTapJob?.cancel()
                    pendingSingleTapJob = null
                    onTab(0)
                } else {
                    val activePending = pendingSingleTapJob
                    if (activePending?.isActive == true) {
                        activePending.cancel()
                        pendingSingleTapJob = null
                        onFeedAction(FeedTopAction.RefreshFromTab)
                    } else {
                        pendingSingleTapJob = tapScope.launch {
                            delay(240L)
                            pendingSingleTapJob = null
                            onFeedAction(FeedTopAction.ToggleTopOrReturn)
                        }
                    }
                }
            }
            FeedTabTapAction.SingleTapRefresh -> {
                pendingSingleTapJob?.cancel()
                pendingSingleTapJob = null
                if (tab != 0) {
                    onTab(0)
                } else {
                    onFeedAction(FeedTopAction.RefreshFromTab)
                }
            }
        }
    }
    var leftMenuExpanded by remember { mutableStateOf(false) }
    var messagesMoreMenuExpanded by remember { mutableStateOf(false) }
    var profileMenuExpanded by remember { mutableStateOf(false) }
    var endMoreMenuExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(leftMenuExpanded, messagesMoreMenuExpanded, profileMenuExpanded, endMoreMenuExpanded) {
        onMenuExpandedChange(leftMenuExpanded || messagesMoreMenuExpanded || profileMenuExpanded || endMoreMenuExpanded)
    }
    LaunchedEffect(tab, messagesAsNotifications, menuEnabled, trailingItems.size) {
        leftMenuExpanded = false
        messagesMoreMenuExpanded = false
        if (!menuEnabled || trailingItems.size <= 1) endMoreMenuExpanded = false
    }
    LaunchedEffect(accessorySpec.showStartAccessory) {
        if (!accessorySpec.showStartAccessory) {
            leftMenuExpanded = false
            messagesMoreMenuExpanded = false
        }
    }
    val leftPopupPositionProvider = remember { bottomAccessoryPopupPositionProvider(alignEnd = false) }
    val rightPopupPositionProvider = remember { bottomAccessoryPopupPositionProvider(alignEnd = true) }
    Box(
        modifier
            .fillMaxWidth()
            .padding(bottom = BottomFloatingNavigationBarDefaults.navigationBarPadding())
    ) {
        // 尺寸不再在这里手改：整棵树已在 CoboRoot 钉到相册密度，
        // 底栏条 56dp / 项 48dp / 圆钮 56dp 由组件自己的 token 决定。
        run {
            val startAccessoryContent: (@Composable BoxScope.() -> Unit)? = if (!accessorySpec.mountStartSlot) {
                null
            } else {
                {
                    val iconTint = COUITheme.colorScheme.onSurfaceContainer
                    val selectedIconTint = COUITheme.colorScheme.primary
                    when (renderedLeftMode) {
                        BottomLeftBallMode.Hidden -> Unit
                        BottomLeftBallMode.SettingsSearch -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("bottom_profile_search")
                                    .clickable(
                                        enabled = accessorySpec.showStartAccessory && menuEnabled,
                                        interactionSource = null,
                                        indication = null,
                                        role = Role.Button,
                                        onClick = onOpenSettingsSearch,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = COUIIcons.Search,
                                    contentDescription = "搜索设置",
                                    tint = COUITheme.colorScheme.onSurface,
                                )
                            }
                        }
                        BottomLeftBallMode.NotificationsMoreMenu -> {
                        val notificationTabs = if (messagesAsNotifications) {
                            NotificationTab.embeddedTabs
                        } else {
                            NotificationTab.standardTabs
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("bottom_messages_more")
                                .clickable(
                                    enabled = accessorySpec.showStartAccessory && menuEnabled,
                                    interactionSource = null,
                                    indication = null,
                                    role = Role.Button,
                                    onClick = { messagesMoreMenuExpanded = true },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = COUIIcons.More,
                                contentDescription = "更多",
                                tint = COUITheme.colorScheme.onSurface,
                            )
                            if (menuEnabled) {
                                OverlayCascadingListPopup(
                                    show = messagesMoreMenuExpanded,
                                    entries = listOf(
                                        DropdownEntry(
                                            items = notificationTabs.map { notifTab ->
                                                val unreadCount = unreadState.countFor(notifTab)
                                                val isNotifSelected = messagesAsNotifications && notifTab == currentNotificationTab
                                                DropdownItem(
                                                    text = notifTab.label,
                                                    selected = isNotifSelected,
                                                    icon = { iconModifier ->
                                                        Box(iconModifier, contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = notificationTabIcon(notifTab),
                                                                contentDescription = null,
                                                                modifier = Modifier.size(20.dp),
                                                                tint = if (isNotifSelected) selectedIconTint else iconTint,
                                                            )
                                                        }
                                                    },
                                                    hint = unreadCount.takeIf { it > 0 }?.let { count ->
                                                        { Badge(count = count.coerceAtMost(99)) }
                                                    },
                                                    onClick = { onSelectNotificationTab(notifTab) },
                                                )
                                            },
                                        ),
                                    ),
                                    onDismissRequest = { messagesMoreMenuExpanded = false },
                                    popupPositionProvider = leftPopupPositionProvider,
                                    alignment = PopupPositionProvider.Align.BottomStart,
                                    maxHeight = NavigationPopupMenuDefaults.MaxHeight,
                                    minWidth = NavigationPopupMenuDefaults.MinWidth,
                                    collapseOnSelection = true,
                                )
                            }
                        }
                        }
                        BottomLeftBallMode.PinnedAction -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("bottom_refresh")
                                .then(if (!accessorySpec.showStartAccessory) Modifier.clearAndSetSemantics {} else Modifier)
                                .combinedClickable(
                                    enabled = accessorySpec.showStartAccessory,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                    onLongClick = if (menuEnabled && accessorySpec.showStartAccessory) {
                                        { leftMenuExpanded = true }
                                    } else {
                                        null
                                    },
                                    onClick = onBottomLeftClick,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = bottomLeftActionIcon(bottomLeftAction),
                                contentDescription = bottomLeftAction.label,
                                tint = COUITheme.colorScheme.onSurface,
                            )
                            if (menuEnabled && accessorySpec.showStartAccessory) {
                                OverlayCascadingListPopup(
                                    show = leftMenuExpanded,
                                    entries = buildBottomLeftFusionMenuEntries(
                                        bottomLeftAction = bottomLeftAction,
                                        iconTint = iconTint,
                                        selectedIconTint = selectedIconTint,
                                        onPinSelect = onBottomLeftPinSelect,
                                        onActionTrigger = onBottomLeftActionTrigger,
                                        onOpenSettings = onOpenSettings,
                                    ),
                                    onDismissRequest = { leftMenuExpanded = false },
                                    popupPositionProvider = leftPopupPositionProvider,
                                    alignment = PopupPositionProvider.Align.BottomStart,
                                    maxHeight = null,
                                    minWidth = NavigationPopupMenuDefaults.MinWidth,
                                    collapseOnSelection = true,
                                )
                            }
                        }
                        }
                    }
                }
            }
            val endAccessoryContent: (@Composable BoxScope.() -> Unit)? = if (!accessorySpec.mountEndSlot) {
                null
            } else {
                {
                    val scheme = COUITheme.colorScheme
                    val endInteractive = accessorySpec.showEndAccessory
                    val endItem = renderedTrailingItem
                    val hasTrailingMenu = trailingItems.size > 1
                    val unreadForEndItem: (BottomBarItem) -> Int = { item ->
                        when (item) {
                            BottomBarItem.Messages -> messagesUnread
                            BottomBarItem.Notifications -> notificationsUnread
                            else -> 0
                        }
                    }
                    val showEndRedDot = trailingItems.any { unreadForEndItem(it) > 0 }
                    val endSelected = when (endItem) {
                        BottomBarItem.Messages -> tab == 1
                        BottomBarItem.Feed -> tab == 0
                        BottomBarItem.Profile -> tab == 2
                        else -> false
                    }
                    val endTestTag = when (endItem) {
                        BottomBarItem.Publish -> "bottom_publish"
                        BottomBarItem.Messages -> "bottom_tab_messages"
                        BottomBarItem.Feed -> "bottom_tab_feed"
                        BottomBarItem.Profile -> "bottom_tab_profile"
                        else -> "bottom_item_${endItem.key}"
                    }
                    val endOnClick: () -> Unit = {
                        when (endItem) {
                            BottomBarItem.Publish -> onPublish()
                            BottomBarItem.Messages -> onTab(1)
                            BottomBarItem.Feed -> onFeedTap()
                            BottomBarItem.Profile -> onTab(2)
                            else -> onItemAction(endItem)
                        }
                    }
                    val endOnLongClick: (() -> Unit)? = when {
                        hasTrailingMenu && menuEnabled && endInteractive -> {
                            { endMoreMenuExpanded = true }
                        }
                        endItem == BottomBarItem.Profile && profileOverflowMenu != null && endInteractive -> {
                            { profileMenuExpanded = true }
                        }
                        else -> null
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(endTestTag)
                            .combinedClickable(
                                enabled = endInteractive,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = if (endItem == BottomBarItem.Messages || endItem == BottomBarItem.Feed || endItem == BottomBarItem.Profile) {
                                    Role.Tab
                                } else {
                                    Role.Button
                                },
                                onClick = endOnClick,
                                onLongClick = endOnLongClick,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box {
                            if (endItem == BottomBarItem.Profile && !profileAvatarUrl.isNullOrBlank()) {
                                Avatar(
                                    url = profileAvatarUrl,
                                    size = BottomFloatingNavigationBarDefaults.IconSize,
                                )
                            } else {
                                Icon(
                                    imageVector = bottomBarItemIcon(endItem, selected = endSelected),
                                    contentDescription = endItem.label,
                                    tint = if (endSelected) scheme.primary else scheme.onSurface,
                                )
                            }
                            if (showEndRedDot) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(scheme.error),
                                )
                            }
                        }
                        if (hasTrailingMenu && menuEnabled) {
                            val iconTint = scheme.onSurfaceContainer
                            val selectedIconTint = scheme.primary
                            OverlayCascadingListPopup(
                                show = endMoreMenuExpanded,
                                entries = listOf(
                                    DropdownEntry(
                                        items = trailingItems.map { option ->
                                            val optionSelected = when (option) {
                                                BottomBarItem.Messages -> tab == 1
                                                BottomBarItem.Feed -> tab == 0
                                                BottomBarItem.Profile -> tab == 2
                                                else -> false
                                            }
                                            val optionUnread = unreadForEndItem(option)
                                            DropdownItem(
                                                text = option.label,
                                                selected = optionSelected,
                                                icon = { iconModifier ->
                                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = bottomBarItemIcon(option, selected = optionSelected),
                                                            contentDescription = null,
                                                            modifier = Modifier.size(20.dp),
                                                            tint = if (optionSelected) selectedIconTint else iconTint,
                                                        )
                                                    }
                                                },
                                                hint = optionUnread.takeIf { it > 0 }?.let { count ->
                                                    { Badge(count = count.coerceAtMost(99)) }
                                                },
                                                onClick = {
                                                    when (option) {
                                                        BottomBarItem.Publish -> onPublish()
                                                        BottomBarItem.Messages -> onTab(1)
                                                        BottomBarItem.Feed -> onFeedTap()
                                                        BottomBarItem.Profile -> onTab(2)
                                                        else -> onItemAction(option)
                                                    }
                                                },
                                            )
                                        },
                                    ),
                                    DropdownEntry(
                                        items = listOf(
                                            DropdownItem(
                                                text = "底栏自定义",
                                                icon = { iconModifier ->
                                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = COUIIcons.Settings,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(20.dp),
                                                            tint = iconTint,
                                                        )
                                                    }
                                                },
                                                onClick = onOpenBottomBarSettings,
                                            ),
                                        ),
                                    ),
                                ),
                                onDismissRequest = { endMoreMenuExpanded = false },
                                popupPositionProvider = rightPopupPositionProvider,
                                alignment = PopupPositionProvider.Align.BottomEnd,
                                maxHeight = null,
                                minWidth = NavigationPopupMenuDefaults.MinWidth,
                                collapseOnSelection = true,
                            )
                        } else if (endItem == BottomBarItem.Profile && profileOverflowMenu != null) {
                            OverlayListPopup(
                                show = profileMenuExpanded,
                                popupPositionProvider = rightPopupPositionProvider,
                                alignment = PopupPositionProvider.Align.BottomEnd,
                                maxHeight = NavigationPopupMenuDefaults.MaxHeight,
                                minWidth = NavigationPopupMenuDefaults.MinWidth,
                                onDismissRequest = { profileMenuExpanded = false },
                            ) {
                                ListPopupColumn {
                                    profileOverflowMenu()
                                }
                            }
                        }
                    }
                }
            }
            BottomFloatingAccessoryNavigationBar(
                modifier = if (menuEnabled) Modifier.popupBottomBarrier() else Modifier,
                startAccessoryVisible = accessorySpec.showStartAccessory,
                endAccessoryVisible = accessorySpec.showEndAccessory,
                startAccessory = startAccessoryContent,
                endAccessory = endAccessoryContent,
            ) {
                // 主胶囊内按用户自定义的前 3 项顺序排布（默认左「消息」、中「微博」、右「我」）；
                // tab 值始终保持 0=微博 / 1=消息 / 2=我，不改变持久化语义。
                primaryItems.forEach { slot ->
                    when (slot) {
                        BottomBarItem.Messages -> BottomFloatingNavigationBarItem(
                            selected = tab == 1,
                            onClick = { onTab(1) },
                            icon = CoboIcons.MessagesOutline,
                            selectedIcon = CoboIcons.MessagesFilled,
                            label = "消息",
                            redDot = if (messagesUnread > 0) BottomFloatingRedDot.Count(messagesUnread.coerceAtMost(99)) else null,
                            modifier = Modifier.testTag("bottom_tab_messages"),
                        )
                        BottomBarItem.Feed -> BottomFloatingNavigationBarItem(
                            selected = tab == 0,
                            onClick = { onFeedTap() },
                            icon = CoboIcons.FeedOutline,
                            selectedIcon = CoboIcons.FeedFilled,
                            label = "微博",
                            modifier = Modifier.testTag("bottom_tab_feed"),
                        )
                        BottomBarItem.Profile -> ProfileFloatingNavItem(
                            selected = tab == 2,
                            onClick = { onTab(2) },
                            avatarUrl = profileAvatarUrl,
                            overflowMenu = profileOverflowMenu,
                            onMenuExpandedChange = { profileMenuExpanded = it },
                            modifier = Modifier.testTag("bottom_tab_profile"),
                        )
                        BottomBarItem.Publish -> BottomFloatingNavigationBarItem(
                            selected = false,
                            onClick = onPublish,
                            icon = COUIIcons.Add,
                            selectedIcon = COUIIcons.Add,
                            label = "发微博",
                            modifier = Modifier.testTag("bottom_publish"),
                        )
                        else -> {
                            val badge = if (slot == BottomBarItem.Notifications) notificationsUnread else 0
                            BottomFloatingNavigationBarItem(
                                selected = false,
                                onClick = { onItemAction(slot) },
                                icon = bottomBarItemIcon(slot, selected = false),
                                selectedIcon = bottomBarItemIcon(slot, selected = true),
                                label = slot.label,
                                redDot = if (badge > 0) BottomFloatingRedDot.Count(badge.coerceAtMost(99)) else null,
                                modifier = Modifier.testTag("bottom_item_${slot.key}"),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 悬浮底栏的「我」Tab：支持把图标切换为当前账号头像，并用更靠右的锚点对齐方式弹出切换账号菜单，
 * 避免 COUI 默认按导航项右缘减边距后整张弹窗偏到屏幕左侧。
 */
@Composable
private fun RowScope.ProfileFloatingNavItem(
    selected: Boolean,
    onClick: () -> Unit,
    avatarUrl: String?,
    overflowMenu: (@Composable () -> Unit)?,
    onMenuExpandedChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = COUITheme.colorScheme
    var menuExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(overflowMenu == null) {
        if (overflowMenu == null) menuExpanded = false
    }
    LaunchedEffect(menuExpanded) {
        onMenuExpandedChange(menuExpanded)
    }
    val density = LocalDensity.current
    val extraRightShiftPx = with(density) { 68.dp.roundToPx() }
    val popupPositionProvider = remember(extraRightShiftPx) {
        profilePopupPositionProvider(extraRightShiftPx)
    }
    val ringStrokePx = with(density) { 1.5.dp.toPx() }
    val selectedTint = colorScheme.onSurface
    val unselectedTint = colorScheme.labelPrimaryVariant

    BottomFloatingNavigationBarItem(
        selected = selected,
        onClick = onClick,
        label = "我",
        modifier = modifier,
        onLongClick = if (overflowMenu == null) null else {
            { menuExpanded = true }
        },
        popupContent = if (overflowMenu == null) null else {
            {
                OverlayListPopup(
                    show = menuExpanded,
                    popupPositionProvider = popupPositionProvider,
                    alignment = PopupPositionProvider.Align.BottomEnd,
                    maxHeight = NavigationPopupMenuDefaults.MaxHeight,
                    minWidth = NavigationPopupMenuDefaults.MinWidth,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    ListPopupColumn {
                        overflowMenu()
                    }
                }
            }
        },
    ) { _, selectedAlpha, unselectedAlpha ->
        if (!avatarUrl.isNullOrBlank()) {
            Avatar(
                url = avatarUrl,
                size = BottomFloatingNavigationBarDefaults.IconSize,
                modifier = Modifier.drawWithContent {
                    drawContent()
                    if (selectedAlpha > 0f) {
                        val halfStroke = ringStrokePx / 2f
                        drawCircle(
                            color = selectedTint.copy(alpha = selectedTint.alpha * selectedAlpha),
                            radius = size.minDimension / 2f - halfStroke,
                            style = Stroke(width = ringStrokePx),
                        )
                    }
                },
            )
        } else {
            Box(Modifier.size(BottomFloatingNavigationBarDefaults.IconSize)) {
                Image(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = unselectedAlpha },
                    imageVector = CoboIcons.ProfileOutline,
                    contentDescription = "我",
                    colorFilter = ColorFilter.tint(unselectedTint),
                )
                Image(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = selectedAlpha },
                    imageVector = CoboIcons.ProfileFilled,
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(selectedTint),
                )
            }
        }
    }
}

private fun profilePopupPositionProvider(extraRightShiftPx: Int): PopupPositionProvider =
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
            val desiredX = anchorBounds.right + extraRightShiftPx - popupContentSize.width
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

/** 长按悬浮底栏「我」弹出的快捷切换账号菜单。 */
@Composable
private fun ProfileQuickSwitchMenu(
    guest: Boolean,
    onSwitchAccount: (Account) -> Unit,
    onAddAccount: () -> Unit,
    onManageAccounts: () -> Unit,
) {
    val accounts = remember { App.store.accounts() }
    val currentUid = remember { App.repo.session?.uid }
    val currentCookie = remember { App.repo.cookie() }
    val dismiss = LocalDismissState.current
    val showManage = accounts.isNotEmpty()
    val totalCount = accounts.size + 1 + if (showManage) 1 else 0
    val actionIconTint = COUITheme.colorScheme.onSurfaceContainer

    accounts.forEachIndexed { index, account ->
        val isCurrent = !guest && (account.uid == currentUid || account.cookie == currentCookie)
        DropdownImpl(
            item = DropdownItem(
                text = account.name.ifBlank { "微博账号" },
                summary = "UID ${account.uid}",
                icon = { iconModifier ->
                    Box(iconModifier, contentAlignment = Alignment.Center) {
                        Avatar(account.avatar, 28.dp)
                    }
                },
            ),
            optionSize = totalCount,
            isSelected = isCurrent,
            index = index,
            groupKey = "accounts",
            modifier = Modifier.testTag("quick_switch_account_$index"),
            onSelectedIndexChange = {
                dismiss?.invoke()
                if (!isCurrent) onSwitchAccount(account)
            },
        )
    }

    val addIndex = accounts.size
    DropdownImpl(
        item = DropdownItem(
            text = if (guest) "登录 / 添加账号" else "添加账号",
            icon = { iconModifier ->
                Box(iconModifier, contentAlignment = Alignment.Center) {
                    Icon(COUIIcons.Add, null, Modifier.size(20.dp), tint = actionIconTint)
                }
            },
        ),
        optionSize = totalCount,
        isSelected = false,
        index = addIndex,
        groupKey = "actions",
        modifier = Modifier.testTag("quick_switch_add_account"),
        onSelectedIndexChange = {
            dismiss?.invoke()
            onAddAccount()
        },
    )

    if (showManage) {
        DropdownImpl(
            item = DropdownItem(
                text = "账号管理",
                icon = { iconModifier ->
                    Box(iconModifier, contentAlignment = Alignment.Center) {
                        Icon(COUIIcons.Settings, null, Modifier.size(20.dp), tint = actionIconTint)
                    }
                },
            ),
            optionSize = totalCount,
            isSelected = false,
            index = addIndex + 1,
            groupKey = "actions",
            modifier = Modifier.testTag("quick_switch_manage_accounts"),
            onSelectedIndexChange = {
                dismiss?.invoke()
                onManageAccounts()
            },
        )
    }
}

private fun bottomLeftActionIcon(action: BottomLeftAction): ImageVector =
    bottomBarItemIcon(action.bottomBarItem)

private fun bottomBarCategoryIcon(category: BottomBarCategory): ImageVector = when (category) {
    BottomBarCategory.Core -> CoboIcons.FeedOutline
    BottomBarCategory.Discovery -> COUIIcons.Search
    BottomBarCategory.Library -> CoboIcons.Star
    BottomBarCategory.Tools -> COUIIcons.Settings
}

private fun buildBottomLeftFusionMenuEntries(
    bottomLeftAction: BottomLeftAction,
    iconTint: Color,
    selectedIconTint: Color,
    onPinSelect: (BottomLeftAction) -> Unit,
    onActionTrigger: (BottomLeftAction) -> Unit,
    onOpenSettings: () -> Unit,
): List<DropdownEntry> = listOf(
    DropdownEntry(
        items = listOf(
            DropdownItem(
                text = "融合球功能",
                summary = bottomLeftAction.label,
                icon = { iconModifier ->
                    Box(iconModifier, contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = bottomLeftActionIcon(bottomLeftAction),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = iconTint,
                        )
                    }
                },
                children = BottomLeftAction.orderedEntries.map { option ->
                    val isActionSelected = option == bottomLeftAction
                    DropdownItem(
                        text = option.label,
                        selected = isActionSelected,
                        icon = { iconModifier ->
                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = bottomLeftActionIcon(option),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = if (isActionSelected) selectedIconTint else iconTint,
                                )
                            }
                        },
                        onClick = { onPinSelect(option) },
                    )
                },
            ),
        ),
    ),
    DropdownEntry(
        items = BottomLeftAction.groupedEntries.map { (category, actions) ->
            DropdownItem(
                text = category.label,
                icon = { iconModifier ->
                    Box(iconModifier, contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = bottomBarCategoryIcon(category),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = iconTint,
                        )
                    }
                },
                children = actions.map { option ->
                    DropdownItem(
                        text = option.label,
                        icon = { iconModifier ->
                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = bottomLeftActionIcon(option),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = iconTint,
                                )
                            }
                        },
                        onClick = { onActionTrigger(option) },
                    )
                },
            )
        },
    ),
    DropdownEntry(
        items = listOf(
            DropdownItem(
                text = "设置",
                icon = { iconModifier ->
                    Box(iconModifier, contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = COUIIcons.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = iconTint,
                        )
                    }
                },
                onClick = onOpenSettings,
            ),
        ),
    ),
)

private fun bottomAccessoryPopupPositionProvider(alignEnd: Boolean): PopupPositionProvider =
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
            val minY = windowBounds.top + popupMargin.top
            val maxY = (windowBounds.bottom - popupContentSize.height - popupMargin.bottom)
                .coerceAtLeast(minY)
            val offsetY = (anchorBounds.top - popupContentSize.height - popupMargin.bottom)
                .coerceIn(minY, maxY)
            val desiredX = if (alignEnd) anchorBounds.right - popupContentSize.width else anchorBounds.left
            return IntOffset(
                x = desiredX.coerceIn(minX, maxX),
                y = offsetY,
            )
        }

        override fun getMargins(): PaddingValues = margins
    }
