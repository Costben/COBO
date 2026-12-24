@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.cobo.app.App
import com.cobo.app.data.DirectMessageSnapshot
import com.cobo.app.data.MessageItem
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.VerifiedKind
import com.cobo.app.data.chatPlainText
import com.cobo.app.data.conversationStorageKey
import com.cobo.app.data.formatWeiboTime
import com.cobo.app.data.shouldOfferLocalConversationDelete
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.CoboSearchFilterTopAppBar
import com.cobo.app.ui.FeedTitleRowHeight
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.CoboFeedCardSurface
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.CoboFullPagePullToRefresh
import com.cobo.app.ui.components.FullPageRefreshHoldMillis
import com.cobo.app.ui.components.FullPageRefreshTexts
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.LocalExpandedInlineHeader
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.VerticalRailButton
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.pinnedRowsHeight
import com.cobo.app.ui.topBarScrollPx
import com.cobo.app.ui.twoRowPagerScrollAlpha
import io.github.suqi8.coui.kmp.basic.Badge
import io.github.suqi8.coui.kmp.basic.BadgeBox
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.Chip
import io.github.suqi8.coui.kmp.basic.ChipTabData
import io.github.suqi8.coui.kmp.basic.ChipTabGroup
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshState
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.TagView
import io.github.suqi8.coui.kmp.basic.TagViewDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Messages
import io.github.suqi8.coui.kmp.icon.extended.Pin
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.LocalDismissState
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * 消息页的列表与滚动状态，提升到主壳里持有，切去「微博」「我」再切回来时保留原位置与已加载内容。
 */
@Stable
class MessagesTabState {
    val listState = LazyListState()
    val items = mutableStateListOf<MessageItem>()
    var page by mutableIntStateOf(1)
        internal set
    var loading by mutableStateOf(false)
        internal set
    var refreshing by mutableStateOf(false)
        internal set
    var silentRefreshing by mutableStateOf(false)
        internal set
    var cacheChecked by mutableStateOf(false)
        internal set
    var end by mutableStateOf(false)
        internal set
    var error by mutableStateOf<String?>(null)
        internal set
    var loaded by mutableStateOf(false)
        internal set
    var loadedVersion by mutableIntStateOf(-1)
        internal set
    var searchQuery by mutableStateOf("")
    var searchExpanded by mutableStateOf(false)

    private var restoredOwner: String = currentOwner()

    init {
        // C6: 若通知缓存已就绪，首帧即同步回填私信会话列表。
        restoreFromMemoryIfAttached(restoredOwner)
    }

    private fun currentOwner(): String =
        if (App.isRepoReady()) App.repo.currentUidOrNull().orEmpty() else ""

    private fun restoreFromMemoryIfAttached(owner: String) {
        if (owner.isBlank()) {
            cacheChecked = true
            return
        }
        if (!App.isNotificationCacheReady()) return
        val cache = App.notificationCache
        if (!cache.isAttached(owner)) return
        applySnapshot(cache.peekMessages(owner))
        cacheChecked = true
    }

    private fun applySnapshot(snapshot: DirectMessageSnapshot?) {
        if (snapshot == null) return
        items.clear()
        items.addAll(dedupeConversations(snapshot.items))
        page = snapshot.nextPage
        end = snapshot.end
        error = null
        loaded = true
    }

    private fun persistCache(owner: String) {
        if (owner.isBlank() || !loaded || !App.isNotificationCacheReady()) return
        App.notificationCache.putMessages(
            owner = owner,
            snapshot = DirectMessageSnapshot(
                items = items.toList(),
                nextPage = page.coerceAtLeast(2),
                end = end,
            ),
        )
    }

    fun removeConversation(target: MessageItem) {
        items.removeAll { it.sameConversation(target) }
        persistCache(currentOwner())
    }

    fun markConversationReadLocally(target: MessageItem) {
        val index = items.indexOfFirst { it.sameConversation(target) }
        if (index >= 0) {
            items[index] = items[index].copy(unread = 0, hasMention = false)
            persistCache(currentOwner())
        }
    }

    suspend fun ensureLoadedForOwner(owner: String, hasUnreadDm: Boolean) {
        if (owner != restoredOwner) {
            items.clear()
            page = 1
            loading = false
            refreshing = false
            silentRefreshing = false
            cacheChecked = false
            end = false
            error = null
            loaded = false
            restoredOwner = owner
            restoreFromMemoryIfAttached(owner)
        }
        if (!cacheChecked) {
            if (owner.isNotBlank() && App.isNotificationCacheReady()) {
                App.notificationCache.attachAsync(owner)
                applySnapshot(App.notificationCache.peekMessages(owner))
            }
            cacheChecked = true
        }
        if (!loaded) {
            load(true, force = true, showRefresh = false)
            return
        }
        if (!silentRefreshing && !loading && (!hasUnreadDm || items.isNotEmpty())) {
            load(true, force = true, showRefresh = false, silent = true)
        }
    }

    // showRefresh 只给用户主动刷新用：进入页面时的静默加载不驱动下拉动画，有缓存时也不清掉现有列表。
    suspend fun load(
        reset: Boolean,
        force: Boolean = false,
        showRefresh: Boolean = false,
        silent: Boolean = false,
    ) {
        if (loading || (silent && silentRefreshing)) return
        val owner = currentOwner()
        if (silent) {
            silentRefreshing = true
        } else {
            loading = true
            if (reset) error = null
            if (reset && showRefresh) refreshing = true
        }
        try {
            val nextPage = if (reset) 1 else page
            val list = App.repo.messages(nextPage, force)
            if (silent) {
                val merged = mergeRefreshedConversations(items, list)
                if (merged != items.toList()) {
                    items.clear()
                    items.addAll(merged)
                }
                if (page <= 1) page = 2
                if (list.isEmpty() && items.isEmpty()) end = true
                error = null
                loaded = true
                loadedVersion = App.messagesVersion
                persistCache(owner)
            } else {
                if (reset) {
                    items.clear()
                    end = false
                }
                val known = items.mapTo(HashSet()) { conversationStorageKey(it) }
                list.forEach { item ->
                    val key = conversationStorageKey(item)
                    if (key.isBlank() || known.add(key)) items.add(item)
                }
                page = nextPage + 1
                if (list.isEmpty()) end = true
                loaded = true
                loadedVersion = App.messagesVersion
                persistCache(owner)
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            if (!silent || items.isEmpty()) {
                error = t.message ?: "加载失败"
            }
        } finally {
            loading = false
            refreshing = false
            silentRefreshing = false
        }
    }
}

@Composable
fun MessagesScreen(
    nav: NavState,
    @Suppress("UNUSED_PARAMETER") topInset: Dp,
    state: MessagesTabState = remember { MessagesTabState() },
) {
    MessagesTwoRowScaffold(
        nav = nav,
        state = state,
        embeddedInMainBar = true,
        guest = false,
    )
}

/**
 * 独立二级路由形态的「消息」页面：当底栏移除「消息」入口后，从「我」页或通知跳转打开。
 */
@Composable
fun MessagesRouteScreen(
    nav: NavState,
    initialTab: NotificationTab = NotificationTab.AtWeibo,
) {
    val guest = App.repo.guest
    if (!guest && App.settings.messagesAggregatePage) {
        MessagesAggregateScreen(
            nav = nav,
            topInset = 0.dp,
            embeddedInMainBar = false,
        )
        return
    }
    if (!guest && App.settings.messagesShowNotifications) {
        NotificationsScreen(
            nav = nav,
            initialTab = initialTab,
            embeddedInMainBar = false,
            includeDirectMessage = true,
        )
        return
    }
    val state = remember { MessagesTabState() }
    MessagesTwoRowScaffold(
        nav = nav,
        state = state,
        embeddedInMainBar = false,
        guest = guest,
    )
}

@Composable
private fun MessagesTwoRowScaffold(
    nav: NavState,
    state: MessagesTabState,
    embeddedInMainBar: Boolean,
    guest: Boolean,
) {
    val scope = rememberCoroutineScope()
    val blur = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val surfaceColor = pageSurfaceColor()
    val backdrop = rememberLayerBackdrop()
    val horizontalPadding = searchHorizontalPadding()
    val expandedInlineHeader = LocalExpandedInlineHeader.current
    val firstRowHeight = if (embeddedInMainBar) FeedTitleRowHeight else TwoRowTopAppBarDefaults.FirstRowHeight
    val twoRowHeight = TwoRowTopAppBarDefaults.barHeight(
        firstRowHeight = firstRowHeight,
        secondRowHeight = TwoRowTopAppBarDefaults.SecondRowHeight,
    )
    val topBarHeight = if (expandedInlineHeader != null) {
        pinnedRowsHeight(listOf(expandedInlineHeader.topPadding, twoRowHeight))
    } else {
        pinnedHeight(twoRowHeight)
    }
    val listTopPadding = glassBarContentTop(topBarHeight, 8.dp)
    val bottomPadding = if (embeddedInMainBar) 96.dp + navBottomPadding() else 16.dp + navBottomPadding()
    val pagerState = rememberPagerState(pageCount = { ConversationFilter.entries.size })
    val pageListStates = listOf(
        state.listState,
        rememberLazyListState(),
        rememberLazyListState(),
        rememberLazyListState(),
    )
    val effectiveUnreadOf: (MessageItem) -> Int = { item ->
        val chatKey = if (item.gid.isNotBlank()) "gid:${item.gid}" else item.user?.id.orEmpty()
        if (App.store.chatSeen(chatKey) == item.text) 0 else item.unread
    }
    val totalUnread by remember(state.items) {
        derivedStateOf { dedupeConversations(state.items).sumOf { effectiveUnreadOf(it).coerceAtLeast(0) } }
    }
    val totalCount by remember(state.items) {
        derivedStateOf { dedupeConversations(state.items).size }
    }
    val chipTabs = remember(totalCount, totalUnread) {
        ConversationFilter.entries.map { tab ->
            when (tab) {
                ConversationFilter.All -> ChipTabData(label = "全部 ($totalCount)")
                ConversationFilter.Unread -> ChipTabData(
                    label = tab.label,
                    showRedDot = totalUnread > 0,
                    count = totalUnread.takeIf { it > 0 },
                )
                else -> ChipTabData(label = tab.label)
            }
        }
    }
    val selectedIdx = pagerState.currentPage.coerceIn(0, ConversationFilter.entries.lastIndex)

    Box(Modifier.fillMaxSize().background(surfaceColor).testTag(if (embeddedInMainBar) "messages_page" else "messages_route_page")) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blur, backdrop)
                .background(surfaceColor),
        ) {
            WallpaperBackdropLayer()
            CompositionLocalProvider(LocalBackdrop provides if (blur) backdrop else null) {
                if (guest) {
                    LocalMessagesPlaceholder(nav, topInset = topBarHeight)
                } else {
                    MessagesListContent(
                        nav = nav,
                        topInset = topBarHeight,
                        state = state,
                        modifier = Modifier.fillMaxSize(),
                        listTopPadding = listTopPadding,
                        bottomPadding = bottomPadding,
                        collectTopEvents = embeddedInMainBar,
                        bindScrollToTop = true,
                        pagerState = pagerState,
                        filterListStates = pageListStates,
                        showInlineFilters = false,
                    )
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blur) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val barDensity = LocalDensity.current
                val railActive = LocalVerticalRailActive.current
                val notifCount = if (!guest && App.isUnreadReady()) App.unread.state.notificationTotal else 0
                if (!embeddedInMainBar) {
                    PublishVerticalRailTopButtons(
                        ownerKey = "messages_route",
                        topButtons = buildList {
                            add(backRailButton { nav.pop() })
                            if (!guest) {
                                add(
                                    VerticalRailButton(
                                        icon = CoboIcons.Bell,
                                        contentDescription = "通知",
                                        badgeCount = notifCount,
                                        slotKey = "notifications",
                                        onClick = { nav.push(Route.Notifications()) },
                                    ),
                                )
                            }
                        },
                    )
                }
                val messagesScrollFraction: () -> Float = {
                    if (guest) {
                        0f
                    } else {
                        twoRowPagerScrollAlpha(
                            pagerState = pagerState,
                            pageCount = ConversationFilter.entries.size,
                            density = barDensity,
                        ) { idx ->
                            pageListStates[idx].topBarScrollPx()
                        }
                    }
                }
                val topSearchBar: @Composable () -> Unit = {
                    TopAppBarSearchBar(
                        query = state.searchQuery,
                        onQueryChange = { state.searchQuery = it },
                        expanded = !guest && state.searchExpanded,
                        onExpandedChange = { state.searchExpanded = it },
                        onSearch = {},
                        onCancel = {
                            state.searchQuery = ""
                            state.searchExpanded = false
                        },
                        placeholder = "搜索联系人、群聊或一条消息",
                        cancelText = "取消",
                        showSearchButton = !guest,
                        searchButtonContentDescription = "搜索会话",
                        backdrop = if (blur) backdrop else null,
                        gradientColor = Color.Transparent,
                        modifier = Modifier.fillMaxWidth().testTag("messages_search_bar"),
                        titleContent = {
                            if (embeddedInMainBar) {
                                Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                                    Text(
                                        text = "消息",
                                        color = COUITheme.colorScheme.onSurface,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!railActive) {
                                        BackIconButton { nav.pop() }
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Text(
                                        text = "消息",
                                        color = COUITheme.colorScheme.onSurface,
                                        fontSize = with(LocalDensity.current) { TopAppBarDefaults.ToolbarTitleTextSize.toSp() },
                                        fontWeight = FontWeight(550),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false,
                                    )
                                }
                            }
                        },
                        extraActions = if (!guest && (embeddedInMainBar || !railActive)) {
                            {
                                HighlightedIconButton(
                                    onClick = { nav.push(Route.Notifications()) },
                                    redDot = if (notifCount > 0) 0 else null,
                                    modifier = Modifier.couiTopAppBarActionItem().testTag("top_notice"),
                                ) {
                                    Icon(
                                        imageVector = CoboIcons.Bell,
                                        contentDescription = "通知",
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .combinedClickable(onClick = { state.searchQuery = "" }),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = COUIIcons.Close,
                                        contentDescription = "清空搜索",
                                        modifier = Modifier.size(16.dp),
                                        tint = COUITheme.colorScheme.onSurfaceSecondary,
                                    )
                                }
                            }
                        },
                    )
                }
                if (expandedInlineHeader != null) {
                    // COUI SearchFilterTopAppBar 内部按未消费 statusBars 计算底板高度，
                    // 展开态内联顶栏场景改走 AppBarSurface + ChipTabGroup 以精确对齐顶部状态环。
                    AppBarSurface(
                        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                        containerColor = pageColor,
                        scrollFraction = messagesScrollFraction,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    top = expandedInlineHeader.topPadding,
                                    start = expandedInlineHeader.leftClearance,
                                    end = expandedInlineHeader.rightClearance,
                                ),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(firstRowHeight),
                                contentAlignment = Alignment.Center,
                            ) {
                                topSearchBar()
                            }
                            if (!guest) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            top = TwoRowTopAppBarDefaults.SecondRowGap,
                                            bottom = TwoRowTopAppBarDefaults.SecondRowBottom,
                                        )
                                        .height(TwoRowTopAppBarDefaults.SecondRowHeight),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ChipTabGroup(
                                        tabs = chipTabs,
                                        selectedIndex = selectedIdx,
                                        onSelectedChange = { idx ->
                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(horizontal = horizontalPadding),
                                        backdrop = if (blur) backdrop else null,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                        CoboSearchFilterTopAppBar(
                            filters = if (guest) null else chipTabs,
                            selectedFilter = selectedIdx,
                            onFilterSelected = { idx ->
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            firstRowHeight = firstRowHeight,
                            filterRowHeight = TwoRowTopAppBarDefaults.SecondRowHeight,
                            rowGap = TwoRowTopAppBarDefaults.SecondRowGap,
                            filterContentPadding = PaddingValues(horizontal = horizontalPadding),
                            containerColor = pageColor,
                            scrollFraction = messagesScrollFraction,
                        ) {
                            Spacer(Modifier.fillMaxWidth().height(firstRowHeight))
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .height(firstRowHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            topSearchBar()
                        }
                    }
                }
            }
        }
    }
}

/**
 * 私信会话列表内容，供独立消息页和嵌入通知页的「私信」标签复用。
 */
@Composable
fun MessagesListContent(
    nav: NavState,
    topInset: Dp,
    state: MessagesTabState = remember { MessagesTabState() },
    modifier: Modifier = Modifier,
    listTopPadding: Dp = topInset + 14.dp,
    bottomPadding: Dp = 96.dp + navBottomPadding(),
    pullState: FullPagePullToRefreshState = rememberFullPagePullToRefreshState(),
    collectTopEvents: Boolean = true,
    bindScrollToTop: Boolean = true,
    pagerState: PagerState = rememberPagerState(pageCount = { ConversationFilter.entries.size }),
    filterListStates: List<LazyListState>? = null,
    showInlineFilters: Boolean = true,
    inlineFiltersInList: Boolean = false,
    primaryListState: LazyListState? = null,
    active: Boolean = true,
    refreshEvents: Flow<Unit>? = null,
    onPullState: ((FullPagePullToRefreshState) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val sessionVersion = App.sessionVersion
    val activeOwner = remember(sessionVersion) {
        if (App.isRepoReady()) App.repo.currentUidOrNull().orEmpty() else ""
    }
    val items = state.items
    val listState = primaryListState ?: state.listState
    var pendingDelete by remember { mutableStateOf<MessageItem?>(null) }
    var pendingLocalDelete by remember { mutableStateOf<Pair<MessageItem, String>?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var inlineFilter by remember { mutableStateOf(ConversationFilter.All) }
    val filter = if (inlineFiltersInList) {
        inlineFilter
    } else {
        ConversationFilter.entries[pagerState.currentPage.coerceIn(0, ConversationFilter.entries.lastIndex)]
    }
    val ownPageListStates = listOf(
        listState,
        rememberLazyListState(),
        rememberLazyListState(),
        rememberLazyListState(),
    )
    val pageListStates = filterListStates ?: ownPageListStates
    val loadMoreListState = if (inlineFiltersInList) listState else pageListStates[0]
    val searchQuery = state.searchQuery
    val activeChat = remember(nav.wide, nav.paneEntries) {
        if (nav.wide) {
            nav.paneEntries.lastOrNull { it.route is Route.Chat }?.route as? Route.Chat
        } else {
            null
        }
    }
    val effectiveUnreadOf: (MessageItem) -> Int = { item ->
        val chatKey = if (item.gid.isNotBlank()) "gid:${item.gid}" else item.user?.id.orEmpty()
        if (App.store.chatSeen(chatKey) == item.text) 0 else item.unread
    }
    val totalCount by remember {
        derivedStateOf { dedupeConversations(items).size }
    }
    val totalUnread by remember {
        derivedStateOf { items.sumOf { effectiveUnreadOf(it).coerceAtLeast(0) } }
    }
    val boundScrollState = if (inlineFiltersInList) listState else pageListStates[pagerState.settledPage]
    BindScrollToTop(boundScrollState, enabled = bindScrollToTop)
    LaunchedEffect(pullState, onPullState) {
        onPullState?.invoke(pullState)
    }

    // 首次进入或未读私信数增长后切回消息页时，先还原缓存再静默取最新数据；看完列表后同步清掉私信未读数。
    val hasUnreadDm = App.isUnreadReady() && App.unread.state.dmSingle > 0
    LaunchedEffect(active, state, activeOwner) {
        if (!active) return@LaunchedEffect
        state.ensureLoadedForOwner(activeOwner, hasUnreadDm = hasUnreadDm)
    }
    LaunchedEffect(active, state, hasUnreadDm) {
        if (active && state.loaded && hasUnreadDm && !state.loading && !state.silentRefreshing) {
            state.load(true, force = true, showRefresh = false, silent = true)
        }
    }
    LaunchedEffect(active, state, App.messagesVersion) {
        if (active && state.loaded && state.loadedVersion != App.messagesVersion && !state.loading && !state.silentRefreshing) {
            state.load(true, force = true, showRefresh = false, silent = state.items.isNotEmpty())
        }
    }
    LaunchedEffect(active, state.loaded, state.loading, state.silentRefreshing, state.error) {
        if (active && state.loaded && !state.loading && !state.silentRefreshing && state.error == null && App.isUnreadReady()) {
            App.unread.markDmReadIfNeeded()
        }
    }
    // 底栏刷新键属于用户主动触发，才播放与下拉一致的气泡动画。
    LaunchedEffect(state, collectTopEvents) {
        if (collectTopEvents) {
            App.messagesTopEvents.collect {
                pullState.startRefresh { scope.launch { state.load(true, force = true, showRefresh = true) } }
            }
        }
    }
    LaunchedEffect(state, refreshEvents, pullState) {
        refreshEvents?.collect {
            pullState.startRefresh { scope.launch { state.load(true, force = true, showRefresh = true) } }
        }
    }
    LaunchedEffect(loadMoreListState, items.size, searchQuery, inlineFiltersInList, inlineFilter) {
        snapshotFlow { loadMoreListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last ->
                val shouldLoadMore = if (inlineFiltersInList) {
                    val totalRows = 1 + filterConversations(items, inlineFilter, searchQuery, effectiveUnreadOf).size
                    inlineFilter == ConversationFilter.All &&
                        items.isNotEmpty() &&
                        last >= totalRows - 2 &&
                        !state.end &&
                        !state.loading
                } else {
                    last >= items.size - 2 && items.isNotEmpty() && !state.end
                }
                if (shouldLoadMore) state.load(false)
            }
    }

    val showSkeleton = items.isEmpty() &&
        state.error == null &&
        (state.loading || state.refreshing || (state.cacheChecked && !state.loaded))

    fun LazyListScope.conversationListItems(
        tab: ConversationFilter,
        pageItems: List<MessageItem>,
    ) {
        if (items.isEmpty() && !showSkeleton) {
            item(key = "im_empty_all_${tab.name}") {
                when {
                    state.error != null -> ErrorState(state.error!!) {
                        scope.launch { state.load(true, force = true, showRefresh = true) }
                    }
                    state.loaded -> EmptyState("还没有私信")
                }
            }
        } else if (pageItems.isEmpty() && !showSkeleton) {
            item(key = "im_empty_filtered_${tab.name}") {
                EmptyState("没有符合条件的会话")
            }
        }
        itemsIndexed(
            pageItems,
            key = { index, item ->
                val convKey = conversationStorageKey(item)
                if (convKey.isNotBlank()) "${tab.name}#$convKey" else "${tab.name}#$index"
            },
        ) { index, item ->
            val uid = item.user?.id.orEmpty()
            // 群聊没有 uid，已读记录改用 gid 当会话键，否则所有群聊会挤在同一条记录里。
            val chatKey = if (item.gid.isNotBlank()) "gid:${item.gid}" else uid
            val canDelete = item.gid.isNotBlank() || uid.isNotBlank()
            val unreadCount = effectiveUnreadOf(item)
            val isSelected = activeChat != null && (
                (item.isGroup && activeChat.gid == item.gid) ||
                    (!item.isGroup && activeChat.gid.isBlank() && activeChat.uid == uid)
                )
            val openChat = {
                App.store.markChatSeen(chatKey, item.text)
                state.markConversationReadLocally(item)
                nav.push(
                    Route.Chat(
                        uid = uid,
                        name = item.user?.name.orEmpty(),
                        gid = item.gid,
                        unread = unreadCount,
                        memberCount = item.memberCount,
                        bulletin = item.bulletin,
                    ),
                )
            }
            MessageRow(
                item = item,
                unreadCount = unreadCount,
                selected = isSelected,
                canDelete = canDelete,
                modifier = Modifier.testTag("message_row_$index"),
                onOpen = openChat,
                onMarkRead = if (unreadCount > 0 && canDelete) {
                    {
                        App.store.markChatSeen(chatKey, item.text)
                        state.markConversationReadLocally(item)
                        scope.launch {
                            runCatching { App.repo.markConversationRead(uid = uid, gid = item.gid) }
                        }
                    }
                } else {
                    null
                },
                onDelete = if (canDelete) {
                    {
                        if (!deleting) pendingDelete = item
                    }
                } else {
                    null
                },
            )
        }
        if (items.isNotEmpty() && tab == ConversationFilter.All) {
            item(key = "im_footer") {
                if (state.loading) LoadingState()
                else if (state.end) Text(
                    "没有更多了",
                    fontSize = 12.sp,
                    color = COUITheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }

    CoboFullPagePullToRefresh(
        isRefreshing = state.refreshing,
        onRefresh = { scope.launch { state.load(true, force = true, showRefresh = true) } },
        modifier = modifier,
        state = pullState,
        contentPadding = PaddingValues(top = topInset),
        colors = fullPagePullToRefreshColors(backgroundColor = pageSurfaceColor()),
        refreshTexts = FullPageRefreshTexts,
        completeHoldDurationMillis = FullPageRefreshHoldMillis,
    ) {
        NotificationSkeletonContainer(
            showSkeleton = showSkeleton,
            resetKey = "dm-$activeOwner",
            modifier = Modifier.fillMaxSize(),
            skeleton = {
                DirectMessageSkeletonList(
                    topPadding = listTopPadding,
                    bottomPadding = bottomPadding,
                )
            },
        ) {
            val pagerBlock: @Composable (Modifier, Dp) -> Unit = { pagerModifier, pageTopPad ->
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = pagerModifier.fillMaxWidth().testTag("messages_filter_pager"),
                ) { pageIndex ->
                    val tab = ConversationFilter.entries[pageIndex]
                    val pageItems = filterConversations(items, tab, searchQuery, effectiveUnreadOf)
                    val tabListState = pageListStates[pageIndex]
                    LazyColumn(
                        state = tabListState,
                        modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            top = pageTopPad,
                            end = 12.dp,
                            bottom = bottomPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        conversationListItems(tab = tab, pageItems = pageItems)
                    }
                }
            }
            if (inlineFiltersInList) {
                val pageItems = filterConversations(items, inlineFilter, searchQuery, effectiveUnreadOf)
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        top = listTopPadding,
                        end = 12.dp,
                        bottom = bottomPadding,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showInlineFilters) {
                        item(key = "im_inline_filters") {
                            ConversationFilterChips(
                                totalCount = totalCount,
                                totalUnread = totalUnread,
                                selectedFilter = inlineFilter,
                                horizontalPadding = 0.dp,
                                verticalPadding = 0.dp,
                                onFilterChange = { tab ->
                                    inlineFilter = tab
                                    listState.requestScrollToItem(0)
                                },
                            )
                        }
                    }
                    conversationListItems(tab = inlineFilter, pageItems = pageItems)
                }
            } else if (showInlineFilters) {
                Column(Modifier.fillMaxSize()) {
                    Spacer(Modifier.height(listTopPadding))
                    ConversationFilterChips(
                        totalCount = items.size,
                        totalUnread = totalUnread,
                        selectedFilter = filter,
                        onFilterChange = { tab ->
                            scope.launch { pagerState.animateScrollToPage(tab.ordinal) }
                        },
                    )
                    pagerBlock(Modifier.weight(1f), 4.dp)
                }
            } else {
                pagerBlock(Modifier.fillMaxSize(), listTopPadding)
            }
        }
    }

    pendingDelete?.let { target ->
        val displayName = target.user?.name?.trim().orEmpty()
        val isGroup = target.gid.isNotBlank()
        ConfirmDialog(
            title = if (isGroup) "删除群聊会话" else "删除私信会话",
            message = when {
                isGroup && displayName.isNotBlank() ->
                    "删除「$displayName」的会话记录后将从私信列表移除，不会退出该群，确定删除吗？"
                isGroup ->
                    "删除该群聊会话记录后将从私信列表移除，不会退出该群，确定删除吗？"
                displayName.isNotBlank() ->
                    "删除与「$displayName」的私信会话后，聊天记录将一并清空，确定删除吗？"
                else ->
                    "删除后该私信会话与聊天记录将被清空，确定删除吗？"
            },
            confirmText = "删除",
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                if (deleting) return@ConfirmDialog
                deleting = true
                scope.launch {
                    val targetUid = target.user?.id.orEmpty()
                    val chatKey = if (isGroup) "gid:${target.gid}" else targetUid
                    runCatching { App.repo.deleteConversation(uid = targetUid, gid = target.gid) }
                        .onSuccess {
                            state.removeConversation(target)
                            App.store.removeChatSeen(chatKey)
                            App.notifyMessagesChanged()
                            state.loadedVersion = App.messagesVersion
                            App.toast("已删除")
                        }
                        .onFailure { err ->
                            if (shouldOfferLocalConversationDelete(err, target.gid)) {
                                pendingLocalDelete = target to (err.message?.trim().orEmpty().ifBlank { "群不存在" })
                            } else {
                                App.toast(err.message ?: "删除失败")
                            }
                        }
                    deleting = false
                }
            },
        )
    }

    pendingLocalDelete?.let { (target, reason) ->
        ConfirmDialog(
            title = "群聊已不存在",
            message = "服务端提示「$reason」，无法从云端删除该会话。是否改为本地删除，使其不再显示在私信列表中？",
            confirmText = "本地删除",
            onDismiss = { pendingLocalDelete = null },
            onConfirm = {
                pendingLocalDelete = null
                val chatKey = if (target.gid.isNotBlank()) "gid:${target.gid}" else target.user?.id.orEmpty()
                App.store.hideConversation(target)
                App.cache.clear()
                state.removeConversation(target)
                App.store.removeChatSeen(chatKey)
                App.notifyMessagesChanged()
                state.loadedVersion = App.messagesVersion
                App.toast("已从本地删除")
            },
        )
    }
}

internal enum class ConversationFilter(val label: String) {
    All("全部"),
    Unread("未读"),
    Group("群聊"),
    Direct("私信"),
}

internal fun dedupeConversations(items: List<MessageItem>): List<MessageItem> {
    val seen = HashSet<String>(items.size)
    val out = ArrayList<MessageItem>(items.size)
    for (item in items) {
        val key = conversationStorageKey(item)
        if (key.isBlank() || seen.add(key)) out.add(item)
    }
    return out
}

internal fun mergeRefreshedConversations(
    current: List<MessageItem>,
    fresh: List<MessageItem>,
): List<MessageItem> {
    val dedupedFresh = dedupeConversations(fresh)
    val freshKeys = dedupedFresh.mapNotNullTo(HashSet()) { conversationStorageKey(it).ifBlank { null } }
    val dedupedCurrent = dedupeConversations(current)
    val existingTail = dedupedCurrent.filter {
        val key = conversationStorageKey(it)
        key.isBlank() || key !in freshKeys
    }
    return if (dedupedCurrent.isEmpty() || dedupedCurrent.none { conversationStorageKey(it) in freshKeys }) {
        dedupedFresh
    } else {
        dedupedFresh + existingTail
    }
}

internal fun filterConversations(
    items: List<MessageItem>,
    filter: ConversationFilter,
    query: String,
    effectiveUnreadOf: (MessageItem) -> Int = { it.unread },
): List<MessageItem> {
    val q = query.trim().lowercase()
    return dedupeConversations(items)
        .filter { item ->
            val matchesFilter = when (filter) {
                ConversationFilter.All -> true
                ConversationFilter.Unread -> effectiveUnreadOf(item) > 0 || item.hasMention
                ConversationFilter.Group -> item.isGroup
                ConversationFilter.Direct -> !item.isGroup
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            val name = item.user?.name.orEmpty().lowercase()
            val preview = chatPlainText(item.text).lowercase()
            val sender = item.senderName.lowercase()
            name.contains(q) || preview.contains(q) || sender.contains(q)
        }
        .sortedByDescending { it.isTop }
}

@Composable
internal fun ConversationFilterChips(
    totalCount: Int,
    totalUnread: Int,
    selectedFilter: ConversationFilter,
    onFilterChange: (ConversationFilter) -> Unit,
    horizontalPadding: Dp = 12.dp,
    verticalPadding: Dp = 6.dp,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding, vertical = verticalPadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ConversationFilter.entries.forEach { tab ->
            val label = if (tab == ConversationFilter.All) "全部 ($totalCount)" else tab.label
            val chip = @Composable {
                Chip(
                    selected = selectedFilter == tab,
                    onClick = { onFilterChange(tab) },
                    label = label,
                    modifier = Modifier.testTag("messages_filter_${tab.name}"),
                )
            }
            if (tab == ConversationFilter.Unread && totalUnread > 0) {
                BadgeBox(
                    badge = {
                        Badge(
                            count = totalUnread.coerceAtMost(99),
                            stroke = true,
                        )
                    },
                    overhang = 4.dp,
                ) {
                    chip()
                }
            } else {
                chip()
            }
        }
    }
}

@Composable
internal fun MessageRow(
    item: MessageItem,
    unreadCount: Int,
    selected: Boolean,
    canDelete: Boolean,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit,
    onMarkRead: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val scheme = COUITheme.colorScheme
    var menuMounted by remember(item.id, item.gid) { mutableStateOf(false) }
    var menuExpanded by remember(item.id, item.gid) { mutableStateOf(false) }
    val previewBody = remember(item.text, item.senderName, item.groupNotice, item.isGroup) {
        buildString {
            if (item.groupNotice.isNotBlank()) append("[${item.groupNotice}] ")
            if (item.isGroup && item.senderName.isNotBlank()) append("${item.senderName}：")
            append(chatPlainText(item.text).ifBlank { "发来了一条消息" })
        }
    }
    Box(modifier = modifier.fillMaxWidth()) {
        CoboFeedCardSurface(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            onClick = onOpen,
            onLongClick = {
                menuMounted = true
                menuExpanded = true
            },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (selected) {
                            Modifier
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                .background(scheme.primary.copy(alpha = 0.08f))
                        } else {
                            Modifier
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.size(46.dp)) {
                    val avatarUrl = item.user?.avatar.orEmpty()
                    var groupAvatarFailed by remember(avatarUrl) { mutableStateOf(false) }
                    if (item.isGroup && (avatarUrl.isBlank() || groupAvatarFailed)) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(scheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = COUIIcons.Messages,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    } else if (item.isGroup) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(scheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = COUIIcons.Messages,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            AsyncImage(
                                model = avatarUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                onError = { groupAvatarFailed = true },
                                modifier = Modifier.fillMaxSize().clip(CircleShape),
                            )
                        }
                    } else {
                        Avatar(
                            url = avatarUrl,
                            size = 46.dp,
                            verifiedKind = item.user?.verifiedKind ?: VerifiedKind.None,
                        )
                    }
                    if (item.isGroup && avatarUrl.isNotBlank() && !groupAvatarFailed) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(scheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = COUIIcons.Messages,
                                contentDescription = null,
                                tint = scheme.onPrimary,
                                modifier = Modifier.size(10.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.isTop) {
                            Icon(
                                imageVector = COUIIcons.Pin,
                                contentDescription = "已置顶",
                                tint = scheme.primary,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(Modifier.width(3.dp))
                        }
                        Text(
                            item.user?.name.orEmpty().ifBlank { if (item.isGroup) "群聊" else "未知联系人" },
                            fontSize = 15.sp,
                            fontWeight = if (unreadCount > 0 || item.isTop) FontWeight.SemiBold else FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            formatWeiboTime(item.createdAt),
                            fontSize = 11.sp,
                            color = scheme.onSurfaceSecondary,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (item.hasMention) {
                            TagView(
                                text = "有人@我",
                                cornerRadius = 4.dp,
                                colors = TagViewDefaults.tagViewColors(
                                    containerColor = scheme.error.copy(alpha = 0.14f),
                                    contentColor = scheme.error,
                                ),
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        } else if (item.isGroup && item.memberCount > 0) {
                            TagView(
                                text = "${item.memberCount}人",
                                cornerRadius = 4.dp,
                                colors = TagViewDefaults.tagViewColors(
                                    containerColor = scheme.secondaryVariant,
                                    contentColor = scheme.onSurfaceSecondary,
                                ),
                                modifier = Modifier.padding(end = 6.dp),
                            )
                        }
                        Text(
                            previewBody,
                            fontSize = 13.sp,
                            color = scheme.onSurfaceSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (item.isMuted) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = CoboIcons.VolumeOff,
                                contentDescription = "免打扰",
                                tint = scheme.onSurfaceSecondary.copy(alpha = 0.7f),
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        if (unreadCount > 0) {
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.testTag("conversation_unread_count")) {
                                Badge(count = unreadCount.coerceAtMost(99))
                            }
                        }
                    }
                }
            }
        }
        if (menuMounted) {
            OverlayListPopup(
                show = menuExpanded,
                popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                onDismissRequest = { menuExpanded = false },
            ) {
                val dismiss = LocalDismissState.current
                ListPopupColumn {
                    val actions = buildList {
                        add(Triple("打开会话", COUIIcons.Messages, 0))
                        if (onMarkRead != null) add(Triple("标为已读", CoboIcons.Check, 1))
                        if (canDelete && onDelete != null) add(Triple("删除会话", COUIIcons.Delete, 2))
                    }
                    actions.forEachIndexed { idx, (label, icon, kind) ->
                        DropdownImpl(
                            item = DropdownItem(
                                text = label,
                                alert = kind == 2,
                                icon = { iconModifier ->
                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = if (kind == 2) scheme.error else scheme.onSurfaceContainer,
                                        )
                                    }
                                },
                            ),
                            optionSize = actions.size,
                            isSelected = false,
                            index = idx,
                            groupKey = "conversation_menu_${item.gid.ifBlank { item.user?.id.orEmpty() }}",
                            onSelectedIndexChange = {
                                dismiss?.invoke()
                                menuExpanded = false
                                when (kind) {
                                    0 -> onOpen()
                                    1 -> onMarkRead?.invoke()
                                    else -> onDelete?.invoke()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
