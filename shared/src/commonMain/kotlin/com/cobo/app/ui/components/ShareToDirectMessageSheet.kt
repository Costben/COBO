package com.cobo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.MessageItem
import com.cobo.app.data.Status
import com.cobo.app.data.VerifiedKind
import com.cobo.app.data.conversationStorageKey
import io.github.suqi8.coui.kmp.basic.CircularProgressIndicator
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.TagView
import io.github.suqi8.coui.kmp.basic.TagViewDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Messages
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal fun filterDirectMessageConversations(
    items: List<MessageItem>,
    query: String = "",
): List<MessageItem> {
    val q = query.trim().lowercase()
    return items.filter { item ->
        val canSend = item.gid.isNotBlank() || !item.user?.id.isNullOrBlank()
        if (!canSend) return@filter false
        if (q.isEmpty()) true else item.user?.name.orEmpty().lowercase().contains(q)
    }.distinctBy { conversationStorageKey(it).ifBlank { it.id } }
}

internal fun recentDirectMessageConversations(
    items: List<MessageItem>,
    limit: Int = 8,
): List<MessageItem> = filterDirectMessageConversations(items).take(limit.coerceAtLeast(0))

internal fun directMessageTargetName(item: MessageItem): String =
    item.user?.name?.trim().orEmpty()
        .ifBlank { if (item.isGroup) "群聊" else "私信对象" }

internal fun buildStatusDmShareText(
    status: Status,
    shareUrl: String,
    note: String = "",
): String {
    val cleanNote = note.trim()
    val author = status.user?.name?.trim().orEmpty()
    val snippet = statusCopyPlainText(status)
        .replace('\n', ' ')
        .trim()
        .let { if (it.length > 80) it.take(80) + "…" else it }
    val summary = when {
        author.isNotBlank() && snippet.isNotBlank() -> "@$author：$snippet"
        snippet.isNotBlank() -> snippet
        author.isNotBlank() -> "@$author 的微博"
        else -> ""
    }
    return buildList {
        if (cleanNote.isNotBlank()) add(cleanNote)
        if (summary.isNotBlank()) add(summary)
        if (shareUrl.isNotBlank()) add(shareUrl.trim())
    }.joinToString("\n")
}

@Composable
internal fun ShareToDirectMessageSheet(
    status: Status,
    shareUrl: String,
    onDismiss: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val scope = rememberCoroutineScope()
    val owner = remember { if (App.isRepoReady()) App.repo.currentUidOrNull().orEmpty() else "" }
    var show by remember(status.id) { mutableStateOf(false) }
    var settled by remember(status.id) { mutableStateOf(false) }
    var note by remember(status.id) { mutableStateOf("") }
    var query by remember(status.id) { mutableStateOf("") }
    var items by remember(status.id) {
        val cached = if (owner.isNotBlank() && App.isNotificationCacheReady()) {
            App.notificationCache.peekMessages(owner)?.items.orEmpty()
        } else {
            emptyList()
        }
        mutableStateOf(cached)
    }
    var loading by remember(status.id) { mutableStateOf(false) }
    var error by remember(status.id) { mutableStateOf<String?>(null) }
    var sendingKey by remember(status.id) { mutableStateOf<String?>(null) }

    fun loadConversations(force: Boolean) {
        if (loading) return
        loading = true
        error = null
        scope.launch {
            try {
                val fresh = App.repo.messages(1, force = force)
                items = fresh
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (items.isEmpty()) error = t.message ?: "加载会话失败"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(status.id) {
        show = true
        loadConversations(force = false)
    }

    val filtered = remember(items, query) {
        filterDirectMessageConversations(items, query)
    }

    OverlayBottomSheet(
        show = show,
        showDragHandle = true,
        insideMargin = DpSize(16.dp, 0.dp),
        allowDismiss = sendingKey == null,
        onDismissRequest = { if (sendingKey == null) show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                onDismiss()
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 4.dp, bottom = 14.dp)
                .testTag("status_share_dm_sheet"),
        ) {
            Text(
                text = "分享到微博私信",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            TextField(
                value = note,
                onValueChange = { note = it },
                label = "附言（可选）",
                backgroundMode = TextFieldMode.Line,
                showClearButton = true,
                singleLine = true,
                enabled = sendingKey == null,
                modifier = Modifier.fillMaxWidth().testTag("share_dm_note"),
            )
            Spacer(Modifier.height(8.dp))
            TextField(
                value = query,
                onValueChange = { query = it },
                label = "搜索联系人或群聊",
                backgroundMode = TextFieldMode.Line,
                showClearButton = true,
                singleLine = true,
                enabled = sendingKey == null,
                modifier = Modifier.fillMaxWidth().testTag("share_dm_search"),
            )
            Spacer(Modifier.height(10.dp))
            when {
                items.isEmpty() && loading -> Box(
                    Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LoadingState()
                }
                items.isEmpty() && error != null -> Box(
                    Modifier.fillMaxWidth().height(160.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ErrorState(error!!) { loadConversations(force = true) }
                }
                filtered.isEmpty() -> Box(
                    Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    EmptyState("没有可发送的会话")
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    items(
                        items = filtered,
                        key = { item -> conversationStorageKey(item).ifBlank { item.id } },
                    ) { item ->
                        val rowKey = conversationStorageKey(item).ifBlank { item.id }
                        val targetName = directMessageTargetName(item)
                        val isSendingThis = sendingKey == rowKey
                        ShareDmConversationRow(
                            item = item,
                            targetName = targetName,
                            sending = isSendingThis,
                            enabled = sendingKey == null,
                            onClick = {
                                if (sendingKey != null) return@ShareDmConversationRow
                                sendingKey = rowKey
                                val text = buildStatusDmShareText(status = status, shareUrl = shareUrl, note = note)
                                scope.launch {
                                    runCatching {
                                        App.repo.sendChat(
                                            uid = item.user?.id.orEmpty(),
                                            text = text,
                                            gid = item.gid,
                                        )
                                    }.onSuccess {
                                        App.notifyMessagesChanged()
                                        App.toast("已发送给 $targetName")
                                        sendingKey = null
                                        show = false
                                    }.onFailure { err ->
                                        sendingKey = null
                                        App.toast(err.message ?: "发送失败")
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ShareDmConversationAvatar(
    item: MessageItem,
    size: androidx.compose.ui.unit.Dp = 38.dp,
) {
    val scheme = COUITheme.colorScheme
    if (item.isGroup && item.user?.avatar.isNullOrBlank()) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(scheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = COUIIcons.Messages,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(size * 0.48f),
            )
        }
    } else {
        Avatar(
            url = item.user?.avatar,
            size = size,
            verifiedKind = item.user?.verifiedKind ?: VerifiedKind.None,
        )
    }
}

@Composable
internal fun ShareDmConversationRow(
    item: MessageItem,
    targetName: String,
    sending: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ShareDmConversationAvatar(item = item, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Text(
            text = targetName,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (item.isGroup) {
            Spacer(Modifier.width(6.dp))
            TagView(
                text = "群聊",
                cornerRadius = 4.dp,
                colors = TagViewDefaults.tagViewColors(
                    containerColor = scheme.secondaryVariant,
                    contentColor = scheme.onSurfaceSecondary,
                ),
            )
        }
        if (sending) {
            Spacer(Modifier.width(8.dp))
            CircularProgressIndicator(modifier = Modifier.size(18.dp))
        }
    }
}
