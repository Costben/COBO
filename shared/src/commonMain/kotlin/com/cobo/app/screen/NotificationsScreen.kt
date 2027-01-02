package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.DetailInitialSection
import com.cobo.app.data.Membership
import com.cobo.app.data.NotificationItem
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.NotificationTabSnapshot
import com.cobo.app.data.Status
import com.cobo.app.data.UnreadState
import com.cobo.app.data.VerifiedKind
import com.cobo.app.data.formatWeiboTime
import com.cobo.app.data.mergeNotificationItems
import com.cobo.app.data.mergeNotificationStatuses
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.FeedTitleRowHeight
import com.cobo.app.ui.LocalExpandedInlineHeader
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.notificationTabIcon
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.CoboFeedCardSurface
import com.cobo.app.ui.components.ComposerBottomSheet
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.CoboFullPagePullToRefresh
import com.cobo.app.ui.components.FullPageRefreshHoldMillis
import com.cobo.app.ui.components.FullPageRefreshTexts
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.MemberBadge
import com.cobo.app.ui.components.StatusCard
import com.cobo.app.ui.components.WeiboText
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.expandOrigin
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.rememberOffscreenCachedLayerBackdrop
import com.cobo.app.ui.topBarScrollPx
import com.cobo.app.ui.twoRowPagerScrollAlpha
import com.cobo.app.ui.LocalFeedCardAlpha
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.pinnedRowsHeight
import com.cobo.app.ui.rememberExpandOrigin
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.ChipTabData
import io.github.suqi8.coui.kmp.basic.ChipTabGroup
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshDefaults
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshState
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import com.cobo.app.ui.CoboSearchFilterTopAppBar
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.rememberAppBarVeiledBackdrop
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.CancellationException
import com.cobo.app.ui.components.ConfirmDialog
import kotlinx.coroutines.launch

@Stable
private class NotificationTabState(private val tab: NotificationTab) {
    val statuses = mutableStateListOf<Status>()
    val items = mutableStateListOf<NotificationItem>()
    var nextCursor by mutableStateOf<String?>(null)
    var loaded by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var refreshing by mutableStateOf(false)
    var silentRefreshing by mutableStateOf(false)
    var cacheChecked by mutableStateOf(false)
    var end by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var moreError by mutableStateOf<String?>(null)

    private val seenCursors = HashSet<String>()
    private var restoredOwner: String = currentOwner()
    private var silentRefreshedOnce = false

    init {
        // C6: 内存里已有缓存时同步首帧填回，不等协程恢复，避免进入通知页先闪白或转圈。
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
        applySnapshot(cache.peekTab(owner, tab))
        cacheChecked = true
    }

    private fun applySnapshot(snapshot: NotificationTabSnapshot?) {
        if (snapshot == null) return
        statuses.clear()
        items.clear()
        seenCursors.clear()
        if (tab == NotificationTab.AtWeibo) {
            statuses.addAll(snapshot.statuses)
        } else {
            items.addAll(snapshot.notifications)
        }
        nextCursor = snapshot.nextCursor
        end = snapshot.end
        error = null
        moreError = null
        loaded = true
    }

    private fun persistCache(owner: String) {
        if (owner.isBlank() || !loaded || !App.isNotificationCacheReady()) return
        App.notificationCache.putTab(
            owner = owner,
            tab = tab,
            snapshot = NotificationTabSnapshot(
                statuses = if (tab == NotificationTab.AtWeibo) statuses.toList() else emptyList(),
                notifications = if (tab == NotificationTab.AtWeibo) emptyList() else items.toList(),
                nextCursor = nextCursor,
                end = end,
            ),
        )
    }

    suspend fun ensureLoadedForOwner(owner: String) {
        if (owner != restoredOwner) {
            statuses.clear()
            items.clear()
            seenCursors.clear()
            nextCursor = null
            loaded = false
            loading = false
            refreshing = false
            silentRefreshing = false
            cacheChecked = false
            end = false
            error = null
            moreError = null
            silentRefreshedOnce = false
            restoredOwner = owner
            restoreFromMemoryIfAttached(owner)
        }
        if (!cacheChecked) {
            if (owner.isNotBlank() && App.isNotificationCacheReady()) {
                App.notificationCache.attachAsync(owner)
                applySnapshot(App.notificationCache.peekTab(owner, tab))
            }
            cacheChecked = true
        }
        if (!loaded) {
            if (!loading) load(reset = true, showRefresh = false)
            return
        }
        if (!silentRefreshedOnce) {
            silentRefreshedOnce = true
            silentRefresh()
        }
    }

    suspend fun refresh() {
        silentRefreshedOnce = true
        load(reset = true, showRefresh = true)
    }

    private suspend fun silentRefresh() {
        if (loading || refreshing || silentRefreshing) return
        val owner = currentOwner()
        silentRefreshing = true
        try {
            val page = App.repo.notifications(tab, null)
            seenCursors.clear()
            if (tab == NotificationTab.AtWeibo) {
                val merged = mergeNotificationStatuses(
                    old = statuses.toList(),
                    oldNextCursor = nextCursor,
                    oldEnd = end,
                    fresh = page.statuses,
                    freshNextCursor = page.nextCursor,
                )
                if (merged.items != statuses.toList()) {
                    statuses.clear()
                    statuses.addAll(merged.items)
                }
                nextCursor = merged.nextCursor
                end = merged.end
            } else {
                val merged = mergeNotificationItems(
                    old = items.toList(),
                    oldNextCursor = nextCursor,
                    oldEnd = end,
                    fresh = page.notifications,
                    freshNextCursor = page.nextCursor,
                )
                if (merged.items != items.toList()) {
                    items.clear()
                    items.addAll(merged.items)
                }
                nextCursor = merged.nextCursor
                end = merged.end
            }
            error = null
            moreError = null
            loaded = true
            persistCache(owner)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // C6: 已有缓存兜底展示时后台静默刷新失败不打断当前列表。
        } finally {
            silentRefreshing = false
        }
    }

    suspend fun loadMore() {
        if (loading || refreshing || end) return
        val cursor = nextCursor ?: return
        if (!seenCursors.add(cursor)) {
            end = true
            return
        }
        load(reset = false, showRefresh = false, cursor = cursor)
    }

    suspend fun toggleStatusLike(index: Int) {
        val current = statuses.getOrNull(index) ?: return
        val updated = App.toggleStatusLike(current) ?: return
        val realIdx = statuses.indexOfFirst { it.id == current.id }
        if (realIdx >= 0) {
            statuses[realIdx] = updated
            persistCache(currentOwner())
        }
    }

    private suspend fun load(reset: Boolean, showRefresh: Boolean, cursor: String? = null) {
        if (loading) return
        val owner = currentOwner()
        loading = true
        if (reset) error = null
        if (reset && showRefresh) refreshing = true
        try {
            val page = App.repo.notifications(tab, cursor)
            if (reset) {
                statuses.clear()
                items.clear()
                seenCursors.clear()
                error = null
                end = false
            }
            moreError = null
            if (tab == NotificationTab.AtWeibo) {
                val known = statuses.mapTo(HashSet()) { it.id }
                page.statuses.forEach { if (known.add(it.id)) statuses.add(it) }
            } else {
                val known = items.mapTo(HashSet()) { it.id }
                page.notifications.forEach { if (known.add(it.id)) items.add(it) }
            }
            nextCursor = page.nextCursor
            if (page.nextCursor == null || (page.statuses.isEmpty() && page.notifications.isEmpty())) {
                end = true
            }
            loaded = true
            persistCache(owner)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            val message = t.message ?: "加载失败"
            val emptyNow = if (tab == NotificationTab.AtWeibo) statuses.isEmpty() else items.isEmpty()
            if (emptyNow) error = message else moreError = message
        } finally {
            loading = false
            refreshing = false
        }
    }
}

internal fun detailRouteForNotification(item: NotificationItem, status: Status): Route.Detail {
    val mid = status.mid.ifBlank { status.id }
    val targetCid = item.commentId.trim()
    if (targetCid.isBlank()) {
        return Route.Detail(id = status.id, mid = mid)
    }
    val rootCid = item.rootCommentId.trim().takeIf { it.isNotBlank() && it != targetCid }.orEmpty()
    return Route.Detail(
        id = status.id,
        mid = mid,
        initialSection = DetailInitialSection.Comments,
        targetCommentId = targetCid,
        targetRootCommentId = rootCid,
    )
}

@Composable
fun NotificationsScreen(
    nav: NavState,
    initialTab: NotificationTab = NotificationTab.AtWeibo,
    embeddedInMainBar: Boolean = false,
    includeDirectMessage: Boolean = false,
    messagesState: MessagesTabState? = null,
    onActiveListStateChange: ((LazyListState) -> Unit)? = null,
    onActiveTabChange: ((NotificationTab) -> Unit)? = null,
    contentBackdrop: LayerBackdrop? = null,
) {
    val scope = rememberCoroutineScope()
    val sessionVersion = App.sessionVersion
    val activeOwner = remember(sessionVersion) {
        if (App.isRepoReady()) App.repo.currentUidOrNull().orEmpty() else ""
    }
    val tabs = remember(embeddedInMainBar, includeDirectMessage) {
        if (embeddedInMainBar || includeDirectMessage) NotificationTab.embeddedTabs else NotificationTab.standardTabs
    }
    val unread = if (App.isUnreadReady()) App.unread.state else UnreadState()
    val chipTabs = remember(tabs, unread) {
        tabs.map { tab ->
            val count = unread.countFor(tab)
            ChipTabData(
                label = tab.label,
                icon = notificationTabIcon(tab),
                showRedDot = count > 0,
                count = count.takeIf { it > 0 },
            )
        }
    }
    val initialPage = remember(initialTab, tabs) { tabs.indexOf(initialTab).coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { tabs.size })
    val states = remember {
        NotificationTab.entries.associateWith { NotificationTabState(it) }
    }
    val listStates = remember {
        NotificationTab.entries.associateWith { LazyListState() }
    }
    val pullStates = remember { HashMap<NotificationTab, FullPagePullToRefreshState>() }
    val ownMessagesState = remember { MessagesTabState() }
    val dmState = messagesState ?: ownMessagesState
    val dmPullState = rememberFullPagePullToRefreshState()
    val blur = blurEffectsEnabled()
    val ownBackdrop = rememberOffscreenCachedLayerBackdrop(blur && contentBackdrop == null)
    val backdrop = contentBackdrop ?: ownBackdrop
    val horizontalPadding = searchHorizontalPadding()
    var replyTarget by remember { mutableStateOf<NotificationItem?>(null) }

    fun stateFor(tab: NotificationTab): NotificationTabState =
        states.getValue(tab)

    fun listStateFor(tab: NotificationTab): LazyListState =
        if (tab == NotificationTab.DirectMessage) dmState.listState
        else listStates.getValue(tab)

    val selectedIdx = pagerState.currentPage.coerceIn(0, tabs.lastIndex)
    val currentTab = tabs[selectedIdx]
    val activeListState = listStateFor(currentTab)
    LaunchedEffect(activeListState, onActiveListStateChange) {
        onActiveListStateChange?.invoke(activeListState)
    }
    LaunchedEffect(currentTab, onActiveTabChange) {
        onActiveTabChange?.invoke(currentTab)
    }

    LaunchedEffect(embeddedInMainBar, tabs) {
        if (embeddedInMainBar) {
            App.consumePendingMessagesNotificationTab()?.let { requestedTab ->
                val idx = tabs.indexOf(requestedTab)
                if (idx >= 0) pagerState.scrollToPage(idx)
            }
            App.messagesNotificationTabEvents.collect { requestedTab ->
                App.consumePendingMessagesNotificationTab()
                val idx = tabs.indexOf(requestedTab)
                if (idx >= 0) {
                    pagerState.animateScrollToPage(idx)
                }
            }
        }
    }

    val refreshThresholdPx = with(LocalDensity.current) { FullPagePullToRefreshDefaults.refreshThreshold.toPx() }
    LaunchedEffect(embeddedInMainBar, tabs, refreshThresholdPx) {
        if (embeddedInMainBar) {
            App.messagesTopEvents.collect {
                val activeTab = tabs[pagerState.currentPage.coerceIn(0, tabs.lastIndex)]
                val activeList = listStateFor(activeTab)
                val exit = if (activeList.firstVisibleItemIndex > 0 || activeList.firstVisibleItemScrollOffset > 0) {
                    activeList.scrollToTopWithMomentum(overshootThresholdPx = refreshThresholdPx)
                } else {
                    ScrollToTopMomentumExit.Zero
                }
                val activePullState = if (activeTab == NotificationTab.DirectMessage) dmPullState else pullStates[activeTab]
                val refreshWork: () -> Unit = {
                    if (activeTab == NotificationTab.DirectMessage) {
                        scope.launch { dmState.load(true, force = true, showRefresh = true) }
                    } else {
                        scope.launch { stateFor(activeTab).refresh() }
                    }
                }
                if (activePullState != null) {
                    activePullState.startRefreshWithMomentum(
                        initialVelocityPxPerSec = exit.velocityPxPerSec,
                        initialOffsetPx = exit.overflowPx,
                        maxDurationMillis = MomentumMaxDurationMillis,
                        onRefresh = refreshWork,
                    )
                } else {
                    refreshWork()
                }
            }
        }
    }

    val settledTab = tabs[pagerState.settledPage.coerceIn(0, tabs.lastIndex)]
    val settledState = if (settledTab == NotificationTab.DirectMessage) null else stateFor(settledTab)
    val settledLoaded = if (settledTab == NotificationTab.DirectMessage) dmState.loaded else settledState!!.loaded
    val settledLoading = if (settledTab == NotificationTab.DirectMessage) {
        dmState.loading || dmState.silentRefreshing
    } else {
        settledState!!.loading || settledState.silentRefreshing
    }
    val settledError = if (settledTab == NotificationTab.DirectMessage) dmState.error else settledState!!.error
    LaunchedEffect(settledTab, settledLoaded, settledLoading, settledError) {
        if (settledLoaded && !settledLoading && settledError == null && App.isUnreadReady()) {
            App.unread.markTabRead(settledTab)
        }
    }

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
    val listBottomPadding = if (embeddedInMainBar) 96.dp + navBottomPadding() else 16.dp + navBottomPadding()

    Box(Modifier.fillMaxSize().background(pageSurfaceColor()).testTag("notifications_page")) {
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
                    if (tab == NotificationTab.DirectMessage) {
                        MessagesListContent(
                            nav = nav,
                            topInset = topBarHeight,
                            state = dmState,
                            modifier = Modifier.fillMaxSize().testTag("notifications_tab_${tab.name}"),
                            listTopPadding = glassBarContentTop(topBarHeight, 8.dp),
                            bottomPadding = listBottomPadding,
                            pullState = dmPullState,
                            collectTopEvents = false,
                            bindScrollToTop = pageIndex == pagerState.settledPage,
                        )
                    } else {
                        val state = stateFor(tab)
                        val listState = listStateFor(tab)
                        BindScrollToTop(listState, enabled = pageIndex == pagerState.settledPage)
                        val pullState = rememberFullPagePullToRefreshState()
                        LaunchedEffect(tab, pullState) {
                            pullStates[tab] = pullState
                        }

                        SyncLikedStatuses(state.statuses)
                        LaunchedEffect(state, activeOwner) {
                            state.ensureLoadedForOwner(activeOwner)
                        }
                        LaunchedEffect(listState, state.statuses.size, state.items.size) {
                            snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
                                .collect { last ->
                                    val count = if (tab == NotificationTab.AtWeibo) state.statuses.size else state.items.size
                                    if (count > 0 && last >= count - 2 && !state.end && state.moreError == null) {
                                        state.loadMore()
                                    }
                                }
                        }

                        val listTopPad = glassBarContentTop(topBarHeight, 8.dp)
                        val isEmpty = if (tab == NotificationTab.AtWeibo) {
                            state.statuses.isEmpty()
                        } else {
                            state.items.isEmpty()
                        }
                        // C6: 仅在无缓存可展示且首次拉取或重试等待时显示对应骨架图；已有缓存直接展示列表。
                        val showSkeleton = isEmpty &&
                            state.error == null &&
                            (state.loading || state.refreshing || (state.cacheChecked && !state.loaded))

                        CoboFullPagePullToRefresh(
                            isRefreshing = state.refreshing,
                            onRefresh = { scope.launch { state.refresh() } },
                            modifier = Modifier.fillMaxSize().testTag("notifications_tab_${tab.name}"),
                            state = pullState,
                            contentPadding = PaddingValues(top = topBarHeight),
                            colors = fullPagePullToRefreshColors(backgroundColor = pageSurfaceColor()),
                            refreshTexts = FullPageRefreshTexts,
                            completeHoldDurationMillis = FullPageRefreshHoldMillis,
                        ) {
                            NotificationSkeletonContainer(
                                showSkeleton = showSkeleton,
                                resetKey = "${tab.name}-$activeOwner",
                                modifier = Modifier.fillMaxSize(),
                                skeleton = {
                                    if (tab == NotificationTab.AtWeibo) {
                                        AtWeiboSkeletonList(topPadding = listTopPad, bottomPadding = listBottomPadding)
                                    } else {
                                        NotificationRowSkeletonList(topPadding = listTopPad, bottomPadding = listBottomPadding)
                                    }
                                },
                            ) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                                    contentPadding = PaddingValues(
                                        start = 12.dp,
                                        top = listTopPad,
                                        end = 12.dp,
                                        bottom = listBottomPadding,
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    if (isEmpty && !showSkeleton) {
                                        item(key = "state") {
                                            when {
                                                state.error != null -> ErrorState(state.error!!) {
                                                    scope.launch { state.refresh() }
                                                }
                                                state.loaded -> EmptyState("暂时没有${tab.label}")
                                            }
                                        }
                                    }
                                if (tab == NotificationTab.AtWeibo) {
                                    itemsIndexed(state.statuses, key = { _, status -> status.id }) { index, status ->
                                        val origin = rememberExpandOrigin()
                                        StatusCard(
                                            status = status,
                                            modifier = Modifier.expandOrigin(origin),
                                            onOpen = { nav.push(Route.Detail(status.id, status.mid), origin) },
                                            onOpenQuoted = { quoted, quotedOrigin ->
                                                nav.push(Route.Detail(quoted.id, quoted.mid), quotedOrigin)
                                            },
                                            onUser = { if (it.id.isNotBlank()) nav.push(Route.Profile(it.id)) },
                                            onImage = { pics, idx -> nav.push(Route.Images(pics, idx)) },
                                            onVideo = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                                            onLike = { scope.launch { state.toggleStatusLike(index) } },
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
                                        )
                                    }
                                } else {
                                    val canReply = tab == NotificationTab.AtComment || tab == NotificationTab.Comment
                                    val canDelete = tab == NotificationTab.SentComment
                                    val shownItems = state.items.filterNot {
                                        it.commentId.isNotBlank() && App.repo.deletedCommentIds[it.commentId] == true
                                    }
                                    itemsIndexed(shownItems, key = { index, item -> "${item.id}#$index" }) { _, item ->
                                        NotificationRow(
                                            item = item,
                                            canDelete = canDelete && item.commentId.isNotBlank(),
                                            canReply = canReply &&
                                                item.targetStatus?.id?.isNotBlank() == true &&
                                                item.commentId.isNotBlank(),
                                            onUser = { uid -> if (uid.isNotBlank()) nav.push(Route.Profile(uid)) },
                                            onOpenStatus = { status ->
                                                if (status.id.isNotBlank() && status.id != "0") {
                                                    nav.push(detailRouteForNotification(item, status))
                                                } else {
                                                    App.toast("原微博不可查看")
                                                }
                                            },
                                            onReply = { replyTarget = item },
                                        )
                                    }
                                }
                                    if (isEmpty.not()) {
                                        item(key = "footer") {
                                            when {
                                                state.loading && !state.refreshing -> LoadingState()
                                                state.moreError != null -> TextButton(
                                                    text = "加载失败，点此重试",
                                                    onClick = { scope.launch { state.loadMore() } },
                                                )
                                                state.end -> Text(
                                                    "没有更多了",
                                                    fontSize = 12.sp,
                                                    color = COUITheme.colorScheme.onSurfaceSecondary,
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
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

        CompositionLocalProvider(
            LocalBackdrop provides if (blur) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val barDensity = LocalDensity.current
                val notifScrollFraction: () -> Float = {
                    twoRowPagerScrollAlpha(
                        pagerState = pagerState,
                        pageCount = tabs.size,
                        density = barDensity,
                    ) { idx ->
                        listStateFor(tabs[idx]).topBarScrollPx()
                    }
                }
                val topTitleRow: @Composable () -> Unit = {
                    val onRefreshCurrent: () -> Unit = {
                        if (currentTab == NotificationTab.DirectMessage) {
                            scope.launch { dmState.load(true, force = true, showRefresh = true) }
                        } else {
                            scope.launch { stateFor(currentTab).refresh() }
                        }
                    }
                    if (embeddedInMainBar) {
                        Box(Modifier.fillMaxWidth().height(FeedTitleRowHeight)) {
                            Text(
                                text = "通知",
                                color = COUITheme.colorScheme.onSurface,
                                maxLines = 1,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Medium,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 16.dp),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = TopAppBarDefaults.ActionIconPadding),
                            ) {
                                HighlightedIconButton(
                                    onClick = onRefreshCurrent,
                                    modifier = Modifier.couiTopAppBarActionItem().testTag("notifications_refresh"),
                                ) {
                                    Icon(COUIIcons.Refresh, "刷新", Modifier.size(22.dp))
                                }
                            }
                        }
                    } else {
                        val railActive = LocalVerticalRailActive.current
                        PublishVerticalRailTopButtons(ownerKey = "notifications", topButtons = listOf(backRailButton { nav.pop() }))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(TwoRowTopAppBarDefaults.FirstRowHeight)
                                .padding(horizontal = horizontalPadding),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!railActive) {
                                BackIconButton { nav.pop() }
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                text = "通知",
                                color = COUITheme.colorScheme.onSurface,
                                maxLines = 1,
                                fontSize = with(LocalDensity.current) { TopAppBarDefaults.ToolbarTitleTextSize.toSp() },
                                fontWeight = FontWeight(550),
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                                modifier = Modifier.weight(1f),
                            )
                            HighlightedIconButton(
                                onClick = onRefreshCurrent,
                                modifier = Modifier.couiTopAppBarActionItem().testTag("notifications_refresh"),
                            ) {
                                Icon(COUIIcons.Refresh, "刷新", Modifier.size(22.dp))
                            }
                        }
                    }
                }
                if (expandedInlineHeader != null) {
                    AppBarSurface(
                        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                        containerColor = pageContainerColor(),
                        scrollFraction = notifScrollFraction,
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
                                topTitleRow()
                            }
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
                                    backdrop = rememberAppBarVeiledBackdrop(
                                        scrollFraction = notifScrollFraction,
                                        containerColor = pageContainerColor(),
                                        backdrop = if (blur) backdrop else null,
                                    ),
                                )
                            }
                        }
                    }
                } else {
                    // 使用对齐 ColorOS 17 便签的双行玻璃顶栏：第二行胶囊采样顶栏材质层，
                    // 未选中保留磨砂模糊且滚过黑图不发黑，选中保持半透奶白/深灰玻璃感。
                    CoboSearchFilterTopAppBar(
                        filters = chipTabs,
                        selectedFilter = selectedIdx,
                        onFilterSelected = { idx ->
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        },
                        modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                        firstRowHeight = firstRowHeight,
                        filterRowHeight = TwoRowTopAppBarDefaults.SecondRowHeight,
                        rowGap = TwoRowTopAppBarDefaults.SecondRowGap,
                        filterContentPadding = PaddingValues(horizontal = horizontalPadding),
                        containerColor = pageContainerColor(),
                        scrollFraction = notifScrollFraction,
                    ) {
                        topTitleRow()
                    }
                }
            }
        }
    }

    replyTarget?.let { target ->
        val status = target.targetStatus
        if (status != null && target.commentId.isNotBlank()) {
            ComposerBottomSheet(
                title = "回复 @${target.user?.name.orEmpty()}",
                hint = "写回复",
                submitText = "回复",
                maxImages = 1,
                onDismiss = { replyTarget = null },
                onSubmit = { text, images, _ ->
                    try {
                        val picIds = images.map { App.repo.uploadImage(it) }
                        App.repo.replyComment(
                            id = status.id,
                            mid = status.mid.ifBlank { status.id },
                            cid = target.commentId,
                            text = text,
                            picIds = picIds,
                        )
                        App.toast("回复成功")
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
}

@Composable
private fun NotificationRow(
    item: NotificationItem,
    canReply: Boolean,
    onUser: (String) -> Unit,
    onOpenStatus: (Status) -> Unit,
    onReply: () -> Unit,
    canDelete: Boolean = false,
) {
    val scheme = COUITheme.colorScheme
    var confirmDelete by remember(item.commentId) { mutableStateOf(false) }
    val deleteScope = rememberCoroutineScope()
    if (confirmDelete) {
        ConfirmDialog(
            title = "删除评论",
            message = "删除后不可恢复，确定删除这条评论吗？",
            confirmText = "删除",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                deleteScope.launch {
                    runCatching { App.repo.deleteComment(item.commentId) }
                        .onSuccess { App.toast("已删除") }
                        .onFailure { App.toast(it.message ?: "删除失败") }
                }
            },
        )
    }
    val user = item.user
    val target = item.targetStatus
    CoboFeedCardSurface(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        onClick = {
            if (target != null) {
                onOpenStatus(target)
            } else if (!user?.id.isNullOrBlank()) {
                onUser(user!!.id)
            }
        },
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Avatar(
                url = user?.avatar,
                size = 38.dp,
                verifiedKind = user?.verifiedKind ?: VerifiedKind.None,
                modifier = Modifier.clickable(enabled = !user?.id.isNullOrBlank()) {
                    onUser(user?.id.orEmpty())
                },
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = user?.name.orEmpty().ifBlank { "微博用户" },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    val membership = user?.membership ?: Membership.None
                    if (membership != Membership.None) {
                        Spacer(Modifier.width(4.dp))
                        MemberBadge(membership, compact = true, rank = user?.mbrank ?: 0)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = formatWeiboTime(item.createdAt),
                        fontSize = 11.sp,
                        color = scheme.onSurfaceSecondary,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.actionLabel,
                    fontSize = 12.sp,
                    color = scheme.onSurfaceSecondary,
                )
                if (item.textHtml.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    WeiboText(
                        html = item.textHtml,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    )
                }
                if (item.replyTextHtml.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    val cardAlpha = LocalFeedCardAlpha.current.coerceIn(0.1f, 1f)
                    val quoteBg = pageContainerColor().let { c ->
                        if (cardAlpha < 0.999f) c.copy(alpha = c.alpha * cardAlpha) else c
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(quoteBg)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        val prefix = if (item.replyUserName.isNotBlank()) {
                            "@${item.replyUserName}："
                        } else {
                            "我的评论："
                        }
                        Text(
                            text = prefix,
                            fontSize = 12.sp,
                            color = scheme.primary,
                        )
                        Spacer(Modifier.height(2.dp))
                        WeiboText(
                            html = item.replyTextHtml,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            maxLines = 3,
                        )
                    }
                }
                if (target != null) {
                    Spacer(Modifier.height(8.dp))
                    val cardAlpha = LocalFeedCardAlpha.current.coerceIn(0.1f, 1f)
                    val quoteBg = pageContainerColor().let { c ->
                        if (cardAlpha < 0.999f) c.copy(alpha = c.alpha * cardAlpha) else c
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(quoteBg)
                            .clickable { onOpenStatus(target) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        val owner = target.user?.name.orEmpty()
                        if (owner.isNotBlank()) {
                            Text(
                                text = "@$owner",
                                fontSize = 12.sp,
                                color = scheme.primary,
                            )
                            Spacer(Modifier.height(2.dp))
                        }
                        if (target.textHtml.isNotBlank()) {
                            WeiboText(
                                html = target.textHtml,
                                fontSize = 13.sp,
                                lineHeight = 18.sp,
                                maxLines = 3,
                            )
                        }
                    }
                }
                if (canReply || canDelete) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    ) {
                        if (canDelete) {
                            Text(
                                text = "删除",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.error,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(scheme.error.copy(alpha = 0.1f))
                                    .clickable { confirmDelete = true }
                                    .testTag("notification_delete_comment")
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        if (canReply) Text(
                            text = "回复",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurface,
                            modifier = Modifier
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    scheme.onSurface.copy(
                                        alpha = if (scheme.background.luminance() < 0.5f) 0.16f else 0.08f,
                                    ),
                                )
                                .clickable(onClick = onReply)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
