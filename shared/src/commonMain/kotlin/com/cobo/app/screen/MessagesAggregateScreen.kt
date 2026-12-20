package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.MessageItem
import com.cobo.app.data.NotificationItem
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.Status
import com.cobo.app.data.UnreadState
import com.cobo.app.data.chatPlainText
import com.cobo.app.data.conversationStorageKey
import com.cobo.app.data.shouldOfferLocalConversationDelete
import com.cobo.app.data.stripHtml
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.FeedTitleRowHeight
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.MeIconTint
import com.cobo.app.ui.MeIcons
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.CoboFullPagePullToRefresh
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.FullPageRefreshHoldMillis
import com.cobo.app.ui.components.FullPageRefreshTexts
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.isDarkTheme
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.listScrollAlpha
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.wallpaperCardColors
import io.github.suqi8.coui.kmp.basic.Badge
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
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
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private data class AggregatePreviews(
    val like: String = "",
    val comment: String = "",
    val notice: String = "",
)

private fun previewFromNotification(item: NotificationItem): String {
    val name = item.user?.name?.trim().orEmpty()
    val body = chatPlainText(item.textHtml)
        .ifBlank { item.actionLabel }
        .trim()
    return when {
        name.isNotBlank() && body.isNotBlank() -> "$name：$body"
        body.isNotBlank() -> body
        else -> name
    }
}

private fun previewFromStatus(status: Status): String {
    val name = status.user?.name?.trim().orEmpty()
    val body = stripHtml(status.textHtml).trim()
    return when {
        name.isNotBlank() && body.isNotBlank() -> "$name：$body"
        body.isNotBlank() -> body
        else -> name
    }
}

private fun readCachedAggregatePreviews(owner: String): AggregatePreviews {
    if (owner.isBlank() || !App.isNotificationCacheReady()) return AggregatePreviews()
    val cache = App.notificationCache
    val like = cache.peekTab(owner, NotificationTab.Like)?.notifications?.firstOrNull()?.let(::previewFromNotification).orEmpty()
    val comment = cache.peekTab(owner, NotificationTab.Comment)?.notifications?.firstOrNull()?.let(::previewFromNotification).orEmpty()
    val mentionWeibo = cache.peekTab(owner, NotificationTab.AtWeibo)?.statuses?.firstOrNull()?.let(::previewFromStatus).orEmpty()
    val mentionComment = cache.peekTab(owner, NotificationTab.AtComment)?.notifications?.firstOrNull()?.let(::previewFromNotification).orEmpty()
    return AggregatePreviews(
        like = like,
        comment = comment,
        notice = mentionWeibo.ifBlank { mentionComment },
    )
}

/**
 * 消息聚合页（参考 Share / 微博）：同一页自上而下依次展示「赞」「评论」「通知」与全部展开的私信会话。
 */
@Composable
fun MessagesAggregateScreen(
    nav: NavState,
    @Suppress("UNUSED_PARAMETER") topInset: Dp,
    state: MessagesTabState = remember { MessagesTabState() },
    embeddedInMainBar: Boolean = true,
) {
    val scope = rememberCoroutineScope()
    val blur = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val surfaceColor = pageSurfaceColor()
    val scheme = COUITheme.colorScheme
    val backdrop = rememberLayerBackdrop()
    val pullState = rememberFullPagePullToRefreshState()
    val sessionVersion = App.sessionVersion
    val activeOwner = remember(sessionVersion) {
        if (App.isRepoReady()) App.repo.currentUidOrNull().orEmpty() else ""
    }
    var selectedFilter by remember { mutableStateOf(ConversationFilter.All) }
    var previews by remember(activeOwner) { mutableStateOf(readCachedAggregatePreviews(activeOwner)) }
    var pendingDelete by remember { mutableStateOf<MessageItem?>(null) }
    var pendingLocalDelete by remember { mutableStateOf<Pair<MessageItem, String>?>(null) }
    var deleting by remember { mutableStateOf(false) }

    val firstRowHeight = if (embeddedInMainBar) FeedTitleRowHeight else TwoRowTopAppBarDefaults.FirstRowHeight
    val topBarHeight = pinnedHeight(firstRowHeight)
    val listTopPadding = glassBarContentTop(topBarHeight, 8.dp)
    val bottomPadding = if (embeddedInMainBar) 96.dp + navBottomPadding() else 16.dp + navBottomPadding()
    val listState = state.listState
    BindScrollToTop(listState)

    val items = state.items
    val effectiveUnreadOf: (MessageItem) -> Int = { item ->
        val chatKey = if (item.gid.isNotBlank()) "gid:${item.gid}" else item.user?.id.orEmpty()
        if (App.store.chatSeen(chatKey) == item.text) 0 else item.unread
    }
    val totalCount by remember(items) {
        derivedStateOf { dedupeConversations(items).size }
    }
    val totalUnread by remember(items) {
        derivedStateOf { dedupeConversations(items).sumOf { effectiveUnreadOf(it).coerceAtLeast(0) } }
    }
    val filteredItems by remember(items, selectedFilter, state.searchQuery) {
        derivedStateOf { filterConversations(items, selectedFilter, state.searchQuery, effectiveUnreadOf) }
    }
    val activeChat = remember(nav.wide, nav.paneEntries) {
        if (nav.wide) {
            nav.paneEntries.lastOrNull { it.route is Route.Chat }?.route as? Route.Chat
        } else {
            null
        }
    }

    suspend fun refreshPreviews(owner: String) {
        if (owner.isBlank() || App.repo.guest) return
        try {
            coroutineScope {
                val likeDeferred = async { runCatching { App.repo.notifications(NotificationTab.Like, null) }.getOrNull() }
                val commentDeferred = async { runCatching { App.repo.notifications(NotificationTab.Comment, null) }.getOrNull() }
                val mentionDeferred = async { runCatching { App.repo.notifications(NotificationTab.AtWeibo, null) }.getOrNull() }
                val likeText = likeDeferred.await()?.notifications?.firstOrNull()?.let(::previewFromNotification).orEmpty()
                val commentText = commentDeferred.await()?.notifications?.firstOrNull()?.let(::previewFromNotification).orEmpty()
                val mentionText = mentionDeferred.await()?.statuses?.firstOrNull()?.let(::previewFromStatus).orEmpty()
                previews = AggregatePreviews(
                    like = likeText.ifBlank { previews.like },
                    comment = commentText.ifBlank { previews.comment },
                    notice = mentionText.ifBlank { previews.notice },
                )
            }
        } catch (c: CancellationException) {
            throw c
        } catch (_: Throwable) {
            // 预览刷新失败时保留已有缓存文案
        }
    }

    suspend fun refreshAll(showRefresh: Boolean) {
        coroutineScope {
            launch { if (App.isUnreadReady()) App.unread.refresh(force = true) }
            launch { refreshPreviews(activeOwner) }
            launch { state.load(true, force = true, showRefresh = showRefresh) }
        }
    }

    val unread = if (App.isUnreadReady()) App.unread.state else UnreadState()
    val hasUnreadDm = unread.dmSingle > 0
    LaunchedEffect(state, activeOwner) {
        state.ensureLoadedForOwner(activeOwner, hasUnreadDm = hasUnreadDm)
        previews = readCachedAggregatePreviews(activeOwner)
        refreshPreviews(activeOwner)
    }
    LaunchedEffect(state, hasUnreadDm) {
        if (state.loaded && hasUnreadDm && !state.loading && !state.silentRefreshing) {
            state.load(true, force = true, showRefresh = false, silent = true)
        }
    }
    LaunchedEffect(state, App.messagesVersion) {
        if (state.loaded && state.loadedVersion != App.messagesVersion && !state.loading && !state.silentRefreshing) {
            state.load(true, force = true, showRefresh = false, silent = state.items.isNotEmpty())
        }
    }
    LaunchedEffect(state.loaded, state.loading, state.silentRefreshing, state.error) {
        if (state.loaded && !state.loading && !state.silentRefreshing && state.error == null && App.isUnreadReady()) {
            App.unread.markDmReadIfNeeded()
        }
    }
    LaunchedEffect(state, embeddedInMainBar) {
        if (embeddedInMainBar) {
            App.messagesTopEvents.collect {
                pullState.startRefresh { scope.launch { refreshAll(showRefresh = true) } }
            }
        }
    }
    LaunchedEffect(listState, items.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last ->
                val totalRows = 2 + filteredItems.size
                if (items.isNotEmpty() && last >= totalRows - 2 && !state.end && !state.loading) {
                    state.load(false)
                }
            }
    }

    val showSkeleton = items.isEmpty() &&
        state.error == null &&
        (state.loading || state.refreshing || (state.cacheChecked && !state.loaded))

    Box(
        Modifier
            .fillMaxSize()
            .background(surfaceColor)
            .testTag(if (embeddedInMainBar) "messages_aggregate_page" else "messages_aggregate_route_page"),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blur, backdrop)
                .background(surfaceColor),
        ) {
            WallpaperBackdropLayer()
            CompositionLocalProvider(LocalBackdrop provides if (blur) backdrop else null) {
                CoboFullPagePullToRefresh(
                    isRefreshing = state.refreshing,
                    onRefresh = { scope.launch { refreshAll(showRefresh = true) } },
                    modifier = Modifier.fillMaxSize(),
                    state = pullState,
                    contentPadding = PaddingValues(top = topBarHeight),
                    colors = fullPagePullToRefreshColors(backgroundColor = surfaceColor),
                    refreshTexts = FullPageRefreshTexts,
                    completeHoldDurationMillis = FullPageRefreshHoldMillis,
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                        contentPadding = PaddingValues(
                            top = listTopPadding,
                            bottom = bottomPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item(key = "agg_top_categories") {
                            val likeCount = unread.attitude
                            val commentCount = unread.comment
                            val noticeCount = (unread.mentionStatus + unread.mentionComment).coerceAtLeast(0)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp)
                                    .testTag("agg_categories_card"),
                                cornerRadius = CardDefaults.GroupCornerRadius,
                                insideMargin = PaddingValues(0.dp),
                                colors = wallpaperCardColors(),
                                weight = CardDefaults.GroupWeight,
                            ) {
                                AggregateEntryRow(
                                    title = "赞",
                                    summary = previews.like.ifBlank { "收到的微博与评论点赞" },
                                    icon = MeIcons.ReceivedLikes,
                                    tint = MeIconTint.Orange,
                                    badgeCount = likeCount,
                                    position = CardListPosition.Head,
                                    modifier = Modifier.testTag("agg_entry_like"),
                                    onClick = { nav.push(Route.Notifications(NotificationTab.Like)) },
                                )
                                AggregateEntryRow(
                                    title = "评论",
                                    summary = previews.comment.ifBlank { "收到的评论与回复" },
                                    icon = MeIcons.ReceivedComments,
                                    tint = MeIconTint.Blue,
                                    badgeCount = commentCount,
                                    position = CardListPosition.Middle,
                                    modifier = Modifier.testTag("agg_entry_comment"),
                                    onClick = { nav.push(Route.Notifications(NotificationTab.Comment)) },
                                )
                                AggregateEntryRow(
                                    title = "通知",
                                    summary = previews.notice.ifBlank { "提及微博、提及评论与提醒" },
                                    icon = CoboIcons.Bell,
                                    tint = MeIconTint.Green,
                                    badgeCount = noticeCount,
                                    position = CardListPosition.Tail,
                                    modifier = Modifier.testTag("agg_entry_notice"),
                                    onClick = { nav.push(Route.Notifications(NotificationTab.AtWeibo)) },
                                )
                            }
                        }

                        item(key = "agg_dm_header") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "私信",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = scheme.onSurfaceSecondary,
                                    )
                                    if (totalCount > 0) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "($totalCount)",
                                            fontSize = 12.sp,
                                            color = scheme.onSurfaceSecondary,
                                        )
                                    }
                                    if (totalUnread > 0) {
                                        Spacer(Modifier.width(8.dp))
                                        Badge(count = totalUnread.coerceAtMost(99))
                                    }
                                }
                                ConversationFilterChips(
                                    totalCount = totalCount,
                                    totalUnread = totalUnread,
                                    selectedFilter = selectedFilter,
                                    onFilterChange = { selectedFilter = it },
                                )
                            }
                        }

                        if (showSkeleton) {
                            item(key = "agg_dm_skeleton") {
                                DirectMessageSkeletonList(
                                    topPadding = 0.dp,
                                    bottomPadding = 16.dp,
                                )
                            }
                        } else if (items.isEmpty()) {
                            item(key = "agg_dm_empty") {
                                Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                    when {
                                        state.error != null -> ErrorState(state.error!!) {
                                            scope.launch { refreshAll(showRefresh = true) }
                                        }
                                        state.loaded -> EmptyState("还没有私信")
                                    }
                                }
                            }
                        } else if (filteredItems.isEmpty()) {
                            item(key = "agg_dm_empty_filtered") {
                                EmptyState("没有符合条件的会话")
                            }
                        } else {
                            itemsIndexed(
                                filteredItems,
                                key = { index, item ->
                                    val convKey = conversationStorageKey(item)
                                    if (convKey.isNotBlank()) "agg#$convKey" else "agg#$index"
                                },
                            ) { index, item ->
                                val uid = item.user?.id.orEmpty()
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
                                Box(Modifier.padding(horizontal = 12.dp)) {
                                    MessageRow(
                                        item = item,
                                        unreadCount = unreadCount,
                                        selected = isSelected,
                                        canDelete = canDelete,
                                        modifier = Modifier.testTag("agg_message_row_$index"),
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
                                            { if (!deleting) pendingDelete = item }
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                            if (selectedFilter == ConversationFilter.All) {
                                item(key = "agg_dm_footer") {
                                    if (state.loading) LoadingState()
                                    else if (state.end) Text(
                                        "没有更多了",
                                        fontSize = 12.sp,
                                        color = scheme.onSurfaceSecondary,
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    )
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
                val railActive = LocalVerticalRailActive.current
                if (!embeddedInMainBar) {
                    PublishVerticalRailTopButtons(
                        ownerKey = "messages_agg_route",
                        topButtons = listOf(backRailButton { nav.pop() }),
                    )
                }
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = { listScrollAlpha(listState, barDensity) },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .height(firstRowHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        TopAppBarSearchBar(
                            query = state.searchQuery,
                            onQueryChange = { state.searchQuery = it },
                            expanded = state.searchExpanded,
                            onExpandedChange = { state.searchExpanded = it },
                            onSearch = {},
                            onCancel = {
                                state.searchQuery = ""
                                state.searchExpanded = false
                            },
                            placeholder = "搜索联系人、群聊或一条消息",
                            cancelText = "取消",
                            showSearchButton = true,
                            searchButtonContentDescription = "搜索会话",
                            backdrop = if (blur) backdrop else null,
                            gradientColor = Color.Transparent,
                            modifier = Modifier.fillMaxWidth().testTag("messages_agg_search_bar"),
                            titleContent = {
                                if (embeddedInMainBar) {
                                    Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.CenterStart) {
                                        Text(
                                            text = "消息",
                                            color = scheme.onSurface,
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
                                            color = scheme.onSurface,
                                            fontSize = with(LocalDensity.current) { TopAppBarDefaults.ToolbarTitleTextSize.toSp() },
                                            fontWeight = FontWeight(550),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            softWrap = false,
                                        )
                                    }
                                }
                            },
                            extraActions = {
                                HighlightedIconButton(
                                    onClick = { scope.launch { refreshAll(showRefresh = true) } },
                                    modifier = Modifier.couiTopAppBarActionItem().testTag("messages_agg_refresh"),
                                ) {
                                    Icon(COUIIcons.Refresh, "刷新", Modifier.size(22.dp))
                                }
                            },
                            trailingIcon = {
                                if (state.searchQuery.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { state.searchQuery = "" },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = COUIIcons.Close,
                                            contentDescription = "清空搜索",
                                            modifier = Modifier.size(16.dp),
                                            tint = scheme.onSurfaceSecondary,
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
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

@Composable
private fun AggregateEntryRow(
    title: String,
    summary: String,
    icon: ImageVector,
    tint: MeIconTint,
    badgeCount: Int,
    position: CardListPosition,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val resolvedTint = tint.resolve(isDarkTheme())
    ArrowPreference(
        title = title,
        summary = summary,
        startAction = {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(resolvedTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = resolvedTint,
                )
            }
        },
        endActions = {
            if (badgeCount > 0) {
                Badge(count = badgeCount.coerceAtMost(99))
            }
        },
        centerStartAction = true,
        cardListPosition = position,
        modifier = modifier,
        onClick = onClick,
    )
}
