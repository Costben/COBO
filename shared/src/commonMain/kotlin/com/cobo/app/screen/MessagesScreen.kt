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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.MessageItem
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.chatPlainText
import com.cobo.app.data.formatWeiboTime
import com.cobo.app.data.shouldOfferLocalConversationDelete
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.BackIconButton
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
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberTopBarOverscrollTracker
import com.cobo.app.ui.topBarOverscroll
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshState
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.SearchBarActionButton
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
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
    var end by mutableStateOf(false)
        internal set
    var error by mutableStateOf<String?>(null)
        internal set
    var loaded by mutableStateOf(false)
        internal set
    var loadedVersion by mutableIntStateOf(-1)
        internal set

    fun removeConversation(target: MessageItem) {
        items.removeAll { it.sameConversation(target) }
    }

    // showRefresh 只给用户主动刷新用：进入页面时的静默加载不驱动下拉动画。
    suspend fun load(reset: Boolean, force: Boolean = false, showRefresh: Boolean = false) {
        if (loading) return
        loading = true
        if (reset && showRefresh) refreshing = true
        error = null
        try {
            val nextPage = if (reset) 1 else page
            val list = App.repo.messages(nextPage, force)
            if (reset) {
                items.clear()
                end = false
            }
            val known = items.mapTo(HashSet()) { it.id.ifBlank { it.scheme } }
            list.forEach { item ->
                if (known.add(item.id.ifBlank { item.scheme })) items.add(item)
            }
            page = nextPage + 1
            if (list.isEmpty()) end = true
            loaded = true
            loadedVersion = App.messagesVersion
        } catch (t: Throwable) {
            error = t.message ?: "加载失败"
        } finally {
            loading = false
            refreshing = false
        }
    }
}

@Composable
fun MessagesScreen(
    nav: NavState,
    topInset: Dp,
    state: MessagesTabState = remember { MessagesTabState() },
) {
    MessagesListContent(
        nav = nav,
        topInset = topInset,
        state = state,
        modifier = Modifier.fillMaxSize(),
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
    if (!guest && App.settings.messagesShowNotifications) {
        NotificationsScreen(
            nav = nav,
            initialTab = initialTab,
            embeddedInMainBar = false,
            includeDirectMessage = true,
        )
        return
    }
    val blur = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val state = remember { MessagesTabState() }
    val topBarOverscroll = rememberTopBarOverscrollTracker(state.listState)

    Box(Modifier.fillMaxSize().background(pageColor).testTag("messages_route_page")) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blur, backdrop)
                .background(pageColor)
                .topBarOverscroll(topBarOverscroll),
        ) {
            if (guest) {
                LocalMessagesPlaceholder(nav, topInset = topBarHeight)
            } else {
                MessagesListContent(
                    nav = nav,
                    topInset = topBarHeight,
                    state = state,
                    modifier = Modifier.fillMaxSize(),
                    listTopPadding = glassBarContentTop(topBarHeight, 8.dp),
                    bottomPadding = 16.dp + navBottomPadding(),
                    collectTopEvents = false,
                )
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blur) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = if (guest) ({ 0f }) else rememberListScrollFraction(state.listState, topBarOverscroll),
                ) {
                    SmallTopAppBar(
                        title = "消息",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { BackIconButton { nav.pop() } },
                        actions = {
                            if (!guest) {
                                val notifCount = if (App.isUnreadReady()) App.unread.state.notificationTotal else 0
                                val badgeLabel = when {
                                    notifCount <= 0 -> "通知"
                                    notifCount > 99 -> "通知 99+"
                                    else -> "通知 $notifCount"
                                }
                                SearchBarActionButton(
                                    text = badgeLabel,
                                    onClick = { nav.push(Route.Notifications()) },
                                    modifier = Modifier.testTag("top_notice"),
                                )
                            }
                        },
                    )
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
) {
    val scope = rememberCoroutineScope()
    val items = state.items
    val listState = state.listState
    var pendingDelete by remember { mutableStateOf<MessageItem?>(null) }
    var pendingLocalDelete by remember { mutableStateOf<Pair<MessageItem, String>?>(null) }
    var deleting by remember { mutableStateOf(false) }
    BindScrollToTop(listState, enabled = bindScrollToTop)

    // 首次进入或未读私信数增长后切回消息页时，静默取最新数据；看完列表后同步清掉私信未读数。
    LaunchedEffect(state) {
        if (!state.loaded || (App.isUnreadReady() && App.unread.state.dmSingle > 0 && !state.loading)) {
            state.load(true, force = true)
        }
    }
    LaunchedEffect(state, App.messagesVersion) {
        if (state.loaded && state.loadedVersion != App.messagesVersion && !state.loading) {
            state.load(true, force = true)
        }
    }
    LaunchedEffect(state.loaded, state.loading, state.error) {
        if (state.loaded && !state.loading && state.error == null && App.isUnreadReady()) {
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
    LaunchedEffect(listState, items.size) {
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last ->
                if (last >= items.size - 2 && items.isNotEmpty() && !state.end) state.load(false)
            }
    }

    CoboFullPagePullToRefresh(
        isRefreshing = state.refreshing,
        onRefresh = { scope.launch { state.load(true, force = true, showRefresh = true) } },
        modifier = modifier,
        state = pullState,
        contentPadding = PaddingValues(top = topInset),
        colors = fullPagePullToRefreshColors(backgroundColor = pageContainerColor()),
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
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            if (items.isEmpty()) {
                item {
                    when {
                        state.loading || state.refreshing -> LoadingState()
                        state.error != null -> ErrorState(state.error!!) {
                            scope.launch { state.load(true, force = true, showRefresh = true) }
                        }
                        else -> EmptyState("还没有私信")
                    }
                }
            }
            itemsIndexed(items, key = { index, item -> "${item.id.ifBlank { item.scheme }}#$index" }) { index, item ->
                val uid = item.user?.id.orEmpty()
                // 群聊没有 uid，已读记录改用 gid 当会话键，否则所有群聊会挤在同一条记录里。
                val chatKey = if (item.gid.isNotBlank()) "gid:${item.gid}" else uid
                val canDelete = item.gid.isNotBlank() || uid.isNotBlank()
                MessageRow(
                    item = item,
                    // 服务端没有已读接口，只能拿「上次点进去时这条会话的预览文字」比：文字变了就是新消息。
                    seen = App.store.chatSeen(chatKey) == item.text,
                    modifier = Modifier.testTag("message_row_$index"),
                    onLongClick = if (canDelete) {
                        {
                            if (!deleting) pendingDelete = item
                        }
                    } else {
                        null
                    },
                ) {
                    App.store.markChatSeen(chatKey, item.text)
                    nav.push(
                        Route.Chat(
                            uid = uid,
                            name = item.user?.name.orEmpty(),
                            gid = item.gid,
                        ),
                    )
                }
            }
            if (items.isNotEmpty()) {
                item {
                    if (state.loading) LoadingState()
                    else if (state.end) Text(
                        "没有更多了",
                        fontSize = 12.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    )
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
private fun MessageRow(
    item: MessageItem,
    seen: Boolean,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(pageContainerColor())
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let { action ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        action()
                    }
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(item.user?.avatar, 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.user?.name.orEmpty(),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Text(
                    formatWeiboTime(item.createdAt),
                    fontSize = 11.sp,
                    color = scheme.onSurfaceSecondary,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                chatPlainText(item.text),
                fontSize = 13.sp,
                color = scheme.onSurfaceSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (item.unread > 0 && !seen) {
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier
                    .size(8.dp)
                    .background(scheme.primary, CircleShape),
            )
        }
    }
}
