package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.AnywhereButtonTarget
import com.cobo.app.data.AnywhereContext
import com.cobo.app.data.AnywhereEngine
import com.cobo.app.data.ApiException
import com.cobo.app.data.ContentFilters
import com.cobo.app.data.DetailInitialSection
import com.cobo.app.data.FeedPage
import com.cobo.app.data.FilterSurface
import com.cobo.app.data.SuperTopicCheckInResult
import com.cobo.app.data.SuperTopicInfo
import com.cobo.app.data.shouldFilterStatus
import com.cobo.app.data.SuperTopicPage
import com.cobo.app.data.SuperTopicTab
import com.cobo.app.data.SuperTopicTabKind
import com.cobo.app.data.checkInSuperTopic
import com.cobo.app.data.defaultSuperTopicTabs
import com.cobo.app.data.setSuperTopicFollow
import com.cobo.app.data.superTopicFollowState
import com.cobo.app.data.superTopicId
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.CoboRefreshSpinner
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.FoldableIntroText
import com.cobo.app.ui.components.CoboFullPagePullToRefresh
import com.cobo.app.ui.components.FullPageRefreshHoldMillis
import com.cobo.app.ui.components.FullPageRefreshTexts
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.StatusCard
import com.cobo.app.ui.components.performToggleFeedback
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.expandOrigin
import com.cobo.app.ui.LocalActiveFeedWallpaper
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.topBarScrollPx
import com.cobo.app.ui.twoRowPagerScrollAlpha
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberExpandOrigin
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.ChipTabData
import io.github.suqi8.coui.kmp.basic.ChipTabDefaults
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import com.cobo.app.ui.CoboSearchFilterTopAppBar
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.All
import io.github.suqi8.coui.kmp.icon.extended.Community
import io.github.suqi8.coui.kmp.icon.extended.Favorites
import io.github.suqi8.coui.kmp.icon.extended.GridView
import io.github.suqi8.coui.kmp.icon.extended.Image
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Layers
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.extended.Promotions
import io.github.suqi8.coui.kmp.icon.extended.Recent
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.launch
import com.cobo.app.platform.urlEncode

/** Keeps the existing feed's request serialization, refresh and duplicate filtering. */
class SuperTopicStore(
    containerId: String,
    val readOnly: Boolean = false,
    loader: suspend (String?) -> SuperTopicPage,
) {
    var info by mutableStateOf<SuperTopicInfo?>(null)
        private set
    var tabs by mutableStateOf<List<SuperTopicTab>>(emptyList())
        private set
    var lastRequestWasRefresh = true
        private set
    private val cursors = HashSet<String>()
    val feed = FeedStore(containerId, readOnly = readOnly) { cursor, _ ->
        lastRequestWasRefresh = cursor == null
        val page = loader(cursor)
        if (cursor == null) cursors.clear() else cursors.add(cursor)
        if (page.nextCursor != null && page.nextCursor in cursors) {
            throw ApiException("超话分页游标重复，请刷新或网页查看")
        }
        info = page.info
        if (page.tabs.isNotEmpty()) tabs = page.tabs
        FeedPage(page.items, page.nextCursor)
    }
}

@Composable
fun SuperTopicScreen(nav: NavState, containerId: String, fallbackUrl: String) {
    val baseId = remember(containerId) { superTopicId(containerId) ?: containerId }
    val scope = rememberCoroutineScope()
    var tabs by remember(baseId) { mutableStateOf(defaultSuperTopicTabs(baseId)) }
    val stores = remember(baseId) { mutableStateMapOf<String, SuperTopicStore>() }
    val listStates = remember(baseId) { mutableStateMapOf<String, LazyListState>() }

    fun storeFor(tab: SuperTopicTab): SuperTopicStore =
        stores.getOrPut(tab.containerId) {
            SuperTopicStore(tab.containerId, readOnly = App.repo.guest) { cursor ->
                App.repo.superTopicTab(baseId, tab.containerId, cursor)
            }
        }

    fun listStateFor(tab: SuperTopicTab): LazyListState =
        listStates.getOrPut(tab.containerId) { LazyListState() }

    val defaultTab = tabs.first()
    val defaultStore = storeFor(defaultTab)
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val backdrop = rememberLayerBackdrop()
    val wallpaperBackdrop = rememberLayerBackdrop()
    val blur = blurEffectsEnabled()
    val hasWallpaper = LocalActiveFeedWallpaper.current != null
    val followBackdrop = if (blur && hasWallpaper) wallpaperBackdrop else null
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val horizontalPadding = searchHorizontalPadding()
    var filterMenuOpen by remember { mutableStateOf(false) }

    val fallbackTopHeight = pinnedHeight(
        TwoRowTopAppBarDefaults.barHeight(
            firstRowHeight = TwoRowTopAppBarDefaults.FirstRowHeight,
            secondRowHeight = TwoRowTopAppBarDefaults.SecondRowHeight,
        ),
    )
    var barHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeight = if (barHeightPx > 0) {
        with(density) { barHeightPx.toDp() }
    } else {
        fallbackTopHeight
    }

    LaunchedEffect(defaultStore.tabs) {
        if (defaultStore.tabs.isNotEmpty()) {
            tabs = defaultStore.tabs
        }
    }

    val headerInfo = defaultStore.info ?: stores.values.firstNotNullOfOrNull { it.info }
    val title = headerInfo?.title ?: "超话"
    val chipTabs = remember(tabs) { tabs.toChipTabData() }

    DisposableEffect(baseId, title, fallbackUrl) {
        AnywhereEngine.activeSuperTopicContext = Triple(baseId, title, fallbackUrl)
        onDispose {
            if (AnywhereEngine.activeSuperTopicContext?.first == baseId) {
                AnywhereEngine.activeSuperTopicContext = null
            }
        }
    }

    val loggedIn = !App.repo.guest && App.repo.session != null
    var followChecked by remember(baseId) { mutableStateOf(App.repo.superTopicFollowOverrides.containsKey(baseId)) }
    var followBusy by remember(baseId) { mutableStateOf(false) }
    var checkInBusy by remember(baseId) { mutableStateOf(false) }
    val followed = App.repo.superTopicFollowOverrides[baseId]
    val checkedInMsg = App.repo.superTopicCheckInOverrides[baseId]

    LaunchedEffect(baseId, loggedIn) {
        if (!loggedIn) return@LaunchedEffect
        App.repo.syncSuperTopicCheckInsForToday()
        runCatching { App.repo.superTopicFollowState(baseId) }
        followChecked = true
    }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor()).testTag("supertopic_page")) {
        if (followBackdrop != null) {
            Box(Modifier.matchParentSize().layerBackdropIf(true, wallpaperBackdrop)) {
                WallpaperBackdropLayer()
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blur, backdrop)
                .background(pageSurfaceColor()),
        ) {
            WallpaperBackdropLayer()
            CompositionLocalProvider(LocalBackdrop provides if (blur) backdrop else null) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize(),
                ) { pageIndex ->
                    val tab = tabs[pageIndex]
                    val store = storeFor(tab)
                    val feed = store.feed
                    val listState = listStateFor(tab)
                    BindScrollToTop(listState, enabled = pageIndex == pagerState.settledPage)
                    val pullState = rememberFullPagePullToRefreshState()

                    SyncDeletedStatuses(feed)
                    LaunchedEffect(store) {
                        if (!feed.loaded) feed.loadInitial()
                    }
                    LaunchedEffect(listState, feed, feed.items.size) {
                        snapshotFlow {
                            val info = listState.layoutInfo
                            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
                        }.collect { (last, total) ->
                            if (feed.items.isNotEmpty() && total > 0 && last >= total - 2 && feed.error == null) {
                                feed.loadMore()
                            }
                        }
                    }
                    LaunchedEffect(feed.generation) {
                        if (feed.loaded) listState.scrollToItem(0)
                    }

                    CoboFullPagePullToRefresh(
                        isRefreshing = feed.refreshing,
                        onRefresh = { scope.launch { feed.refresh() } },
                        modifier = Modifier.fillMaxSize().testTag("supertopic_tab_${tab.id}"),
                        state = pullState,
                        contentPadding = PaddingValues(top = topBarHeight),
                        colors = fullPagePullToRefreshColors(backgroundColor = pageSurfaceColor()),
                        refreshTexts = FullPageRefreshTexts,
                        completeHoldDurationMillis = FullPageRefreshHoldMillis,
                    ) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                            contentPadding = PaddingValues(
                                start = 12.dp,
                                top = topBarHeight + 8.dp,
                                end = 12.dp,
                                bottom = 12.dp + navBottomPadding(),
                            ),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (pageIndex == 0) {
                                item(key = "header") {
                                    Column(Modifier.padding(8.dp)) {
                                        (store.info ?: headerInfo)?.let { info ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Avatar(info.avatar, 56.dp)
                                                Spacer(Modifier.width(12.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(info.title, fontSize = 20.sp)
                                                    Spacer(Modifier.height(4.dp))
                                                    val counts = listOf(
                                                        info.readCount.takeIf { it.isNotBlank() }?.let { "阅读 $it" },
                                                        info.postCount.takeIf { it.isNotBlank() }?.let { "帖子 $it" },
                                                        info.fanCount.takeIf { it.isNotBlank() }?.let { "粉丝 $it" },
                                                    ).filterNotNull().joinToString(" · ")
                                                    if (counts.isNotBlank()) Text(counts, fontSize = 12.sp)
                                                }
                                                if (loggedIn) {
                                                    Spacer(Modifier.width(8.dp))
                                                    val isFollowed = followed == true
                                                    val label = when {
                                                        followBusy -> if (isFollowed) "取关中…" else "关注中…"
                                                        !followChecked -> "加载中"
                                                        isFollowed -> "已关注"
                                                        else -> "关注"
                                                    }
                                                    FollowCapsule(
                                                        text = label,
                                                        enabled = followChecked && !followBusy,
                                                        backdrop = followBackdrop,
                                                        modifier = Modifier.testTag("supertopic_follow_button"),
                                                        onClick = {
                                                            if (!followBusy) {
                                                                val targetFollow = !isFollowed
                                                                haptic.performToggleFeedback(targetFollow)
                                                                followBusy = true
                                                                scope.launch {
                                                                    runCatching {
                                                                        App.repo.setSuperTopicFollow(baseId, targetFollow)
                                                                    }.onSuccess { applied ->
                                                                        if (applied) {
                                                                            App.toast(if (targetFollow) "已关注超话" else "已取消关注超话")
                                                                        }
                                                                    }.onFailure { err ->
                                                                        App.toast(err.message ?: "操作失败")
                                                                    }
                                                                    followBusy = false
                                                                }
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                            if (info.description.isNotBlank()) {
                                                Spacer(Modifier.height(10.dp))
                                                FoldableIntroText(
                                                    text = info.description,
                                                    fontSize = 14.sp,
                                                    lineHeight = 20.sp,
                                                )
                                            }
                                            Spacer(Modifier.height(8.dp))
                                        }
                                        if (feed.error?.contains("登录") == true) {
                                            TextButton(text = "前往登录", onClick = { nav.push(Route.SmsLogin()) })
                                        }
                                    }
                                }
                            }
                            val filterRules = ContentFilters.rules
                            val selfUid = App.repo.session?.uid
                            val visibleIndexed = feed.items.withIndex().filterNot {
                                shouldFilterStatus(it.value, filterRules, FilterSurface.Feed, selfUid)
                            }
                            if (feed.items.isEmpty()) {
                                item(key = "state") {
                                    when {
                                        feed.refreshing || (!feed.loaded && feed.error == null) -> LoadingState()
                                        feed.error != null -> Column {
                                            ErrorState(feed.error!!) {
                                                scope.launch { feed.refresh() }
                                            }
                                            if (pageIndex != 0 && feed.error?.contains("登录") == true) {
                                                TextButton(text = "前往登录", onClick = { nav.push(Route.SmsLogin()) })
                                            }
                                        }
                                        else -> EmptyState("这个分类暂时没有内容")
                                    }
                                }
                            } else if (visibleIndexed.isEmpty()) {
                                item(key = "filtered_empty") { EmptyState("当前内容均已被屏蔽规则隐藏") }
                            }
                            items(visibleIndexed, key = { "${tab.containerId}-${it.value.id}" }) { (index, status) ->
                                val origin = rememberExpandOrigin()
                                StatusCard(
                                    status = status,
                                    modifier = Modifier.expandOrigin(origin),
                                    actionsEnabled = !feed.readOnly,
                                    onOpen = { nav.push(Route.Detail(status.id, status.mid, feed.readOnly), origin) },
                                    onOpenQuoted = { quoted, quotedOrigin ->
                                        nav.push(Route.Detail(quoted.id, quoted.mid, feed.readOnly), quotedOrigin)
                                    },
                                    onUser = { if (it.id.isNotBlank()) nav.push(Route.Profile(it.id)) },
                                    onImage = { pics, idx -> nav.push(Route.Images(pics, idx)) },
                                    onVideo = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                                    onLike = { scope.launch { feed.like(index) } },
                                    onRepost = {
                                        nav.push(
                                            Route.Detail(status.id, status.mid, feed.readOnly, DetailInitialSection.Reposts),
                                            origin,
                                        )
                                    },
                                    onComment = {
                                        nav.push(
                                            Route.Detail(status.id, status.mid, feed.readOnly, DetailInitialSection.Comments),
                                            origin,
                                        )
                                    },
                                )
                            }
                            if (feed.items.isNotEmpty()) {
                                item(key = "pagination") {
                                    when {
                                        feed.loading || feed.refreshing -> LoadingState()
                                        feed.error != null -> ErrorState(feed.error!!) {
                                            scope.launch {
                                                if (store.lastRequestWasRefresh) feed.refresh() else feed.loadMore()
                                            }
                                        }
                                        feed.end || feed.sinceId == null -> EmptyState("已到最后一页")
                                        else -> TextButton(
                                            text = "加载更多",
                                            onClick = { scope.launch { feed.loadMore() } },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blur) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val barDensity = LocalDensity.current
                val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val currentTab = tabs[pagerState.currentPage.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))]
                CoboSearchFilterTopAppBar(
                    filters = chipTabs,
                    selectedFilter = pagerState.currentPage.coerceIn(0, (tabs.size - 1).coerceAtLeast(0)),
                    onFilterSelected = { idx ->
                        scope.launch { pagerState.animateScrollToPage(idx) }
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .onSizeChanged { barHeightPx = it.height },
                    firstRowHeight = TwoRowTopAppBarDefaults.FirstRowHeight,
                    filterRowHeight = TwoRowTopAppBarDefaults.SecondRowHeight,
                    rowGap = TwoRowTopAppBarDefaults.SecondRowGap,
                    leadingIcon = COUIIcons.GridView,
                    onLeadingIconClick = { filterMenuOpen = true },
                    filterContentPadding = PaddingValues(horizontal = horizontalPadding),
                    containerColor = pageContainerColor(),
                    scrollFraction = {
                        twoRowPagerScrollAlpha(
                            pagerState = pagerState,
                            pageCount = tabs.size,
                            density = barDensity,
                            contentGap = 8.dp,
                        ) { idx ->
                            listStateFor(tabs[idx]).topBarScrollPx()
                        }
                    },
                ) {
                    val railActive = LocalVerticalRailActive.current
                    PublishVerticalRailTopButtons(ownerKey = "super_topic", topButtons = listOf(backRailButton { nav.pop() }))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(TwoRowTopAppBarDefaults.FirstRowHeight)
                            .padding(horizontal = horizontalPadding),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!railActive) {
                            BackIconButton { nav.pop() }
                            Spacer(Modifier.width(TopAppBarDefaults.NavigationIconGap))
                        }
                        Text(
                            text = title,
                            color = COUITheme.colorScheme.onSurface,
                            maxLines = 1,
                            fontSize = with(LocalDensity.current) { TopAppBarDefaults.ToolbarTitleTextSize.toSp() },
                            fontWeight = FontWeight(550),
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(TopAppBarDefaults.ActionIconGap))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(
                                TopAppBarDefaults.ActionMenuItemSpacing,
                                Alignment.End,
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            HighlightedIconButton(
                                onClick = { nav.push(Route.Web(fallbackUrl, title)) },
                                modifier = Modifier.couiTopAppBarActionItem().testTag("supertopic_web"),
                            ) {
                                Icon(CoboIcons.Globe, "网页查看", Modifier.size(24.dp))
                            }
                            if (loggedIn && followed == true) {
                                val isSigned = checkedInMsg != null
                                HighlightedIconButton(
                                    onClick = {
                                        if (!checkInBusy) {
                                            haptic.performToggleFeedback(!isSigned)
                                            checkInBusy = true
                                            scope.launch {
                                                when (val res = App.repo.checkInSuperTopic(baseId)) {
                                                    is SuperTopicCheckInResult.Success -> {
                                                        App.toast(res.message)
                                                    }
                                                    is SuperTopicCheckInResult.Failure -> {
                                                        App.toast(res.message)
                                                    }
                                                }
                                                checkInBusy = false
                                                AnywhereEngine.onButtonClick(
                                                    AnywhereButtonTarget.SuperTopicCheckIn,
                                                    AnywhereContext(
                                                        superTopicId = baseId,
                                                        superTopicTitle = title,
                                                        superTopicUrl = fallbackUrl,
                                                    ),
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.couiTopAppBarActionItem().testTag("supertopic_checkin_button"),
                                ) {
                                    if (checkInBusy) {
                                        CoboRefreshSpinner(size = 18.dp, strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            imageVector = CoboIcons.CheckIn,
                                            contentDescription = if (isSigned) "今日已签到" else "签到",
                                            modifier = Modifier.size(22.dp),
                                            tint = if (isSigned) COUITheme.colorScheme.primary else COUITheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            top = statusBarTop +
                                TwoRowTopAppBarDefaults.FirstRowHeight +
                                TwoRowTopAppBarDefaults.SecondRowGap,
                        ),
                ) {
                    SuperTopicFilterMenu(
                        tabs = tabs,
                        currentTab = currentTab,
                        expanded = filterMenuOpen,
                        onExpandedChange = { filterMenuOpen = it },
                        horizontalPadding = horizontalPadding,
                        onSelectTab = { idx ->
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        },
                        onRefresh = {
                            scope.launch { storeFor(currentTab).feed.refresh() }
                        },
                        onOpenWeb = {
                            val url = if (currentTab.containerId == "${baseId}_-_feed") {
                                fallbackUrl
                            } else {
                                "https://m.weibo.cn/p/index?containerid=" +
                                    urlEncode(currentTab.containerId)
                            }
                            nav.push(Route.Web(url, title))
                        },
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = horizontalPadding)
                            .size(ChipTabDefaults.Height),
                    )
                }
            }
        }
    }
}

@Composable
private fun SuperTopicFilterMenu(
    tabs: List<SuperTopicTab>,
    currentTab: SuperTopicTab,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    horizontalPadding: Dp,
    onSelectTab: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenWeb: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val iconTint = COUITheme.colorScheme.onSurfaceContainer
    val selectedTint = COUITheme.colorScheme.primary
    val dropdownPositionProvider = remember(horizontalPadding) {
        ListPopupDefaults.dropdownPositionProvider(horizontalMargin = horizontalPadding)
    }
    val menuEntries = remember(tabs, currentTab, hapticFeedback, iconTint, selectedTint) {
        val categoryItems = tabs.mapIndexed { index, tab ->
            val selected = tab == currentTab
            val tint = if (selected) selectedTint else iconTint
            DropdownItem(
                text = tab.label,
                selected = selected,
                icon = filterMenuItemIcon(tab.kind.icon(), tint),
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                    onSelectTab(index)
                },
            )
        }
        val actionItems = listOf(
            DropdownItem(
                text = "刷新当前分类",
                icon = filterMenuItemIcon(COUIIcons.Refresh, iconTint),
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                    onRefresh()
                },
            ),
            DropdownItem(
                text = "在网页中打开",
                icon = filterMenuItemIcon(CoboIcons.Globe, iconTint),
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                    onOpenWeb()
                },
            ),
        )
        listOf(
            DropdownEntry(items = categoryItems),
            DropdownEntry(items = actionItems),
        )
    }

    Box(modifier) {
        OverlayCascadingListPopup(
            show = expanded,
            entries = menuEntries,
            onDismissRequest = { onExpandedChange(false) },
            popupPositionProvider = dropdownPositionProvider,
            alignment = PopupPositionProvider.Align.Start,
            maxHeight = 440.dp,
            collapseOnSelection = true,
        )
    }
}

private fun SuperTopicTabKind.icon(): ImageVector = when (this) {
    SuperTopicTabKind.Feed -> COUIIcons.All
    SuperTopicTabKind.SortTime -> COUIIcons.Recent
    SuperTopicTabKind.Recommend -> COUIIcons.Promotions
    SuperTopicTabKind.Soul -> COUIIcons.Favorites
    SuperTopicTabKind.Official -> COUIIcons.Community
    SuperTopicTabKind.Album -> COUIIcons.Image
    SuperTopicTabKind.Video -> COUIIcons.Play
    SuperTopicTabKind.Detail -> COUIIcons.Info
    SuperTopicTabKind.Tag -> COUIIcons.Layers
}

private fun List<SuperTopicTab>.toChipTabData(): List<ChipTabData> = map { tab ->
    ChipTabData(label = tab.label, icon = tab.kind.icon())
}
