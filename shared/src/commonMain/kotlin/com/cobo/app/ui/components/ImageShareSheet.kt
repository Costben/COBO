package com.cobo.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.MessageItem
import com.cobo.app.data.conversationStorageKey
import com.cobo.app.platform.PlatformBackHandler
import com.cobo.app.platform.shareImageBytes
import io.github.suqi8.coui.kmp.basic.Button
import io.github.suqi8.coui.kmp.basic.ButtonDefaults
import io.github.suqi8.coui.kmp.basic.CircularProgressIndicator
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Back
import io.github.suqi8.coui.kmp.icon.extended.Download
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Share
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val RecentShareConversationLimit = 8
private val ShareSheetExpandEasing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)

private data class DownloadedImagePayload(
    val bytes: ByteArray,
    val contentType: String,
    val sourceUrl: String,
)

@Composable
internal fun ImageShareSheet(
    item: SaveImageItem,
    saveState: ImageSaveState,
    onDismiss: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val scope = rememberCoroutineScope()
    val owner = remember { if (App.isRepoReady()) App.repo.currentUidOrNull().orEmpty() else "" }

    var show by remember(item) { mutableStateOf(false) }
    var settled by remember(item) { mutableStateOf(false) }
    var showAllContacts by remember(item) { mutableStateOf(false) }
    var query by remember(item) { mutableStateOf("") }
    var conversations by remember(item) {
        val cached = if (owner.isNotBlank() && App.isNotificationCacheReady()) {
            App.notificationCache.peekMessages(owner)?.items.orEmpty()
        } else {
            emptyList()
        }
        mutableStateOf(cached)
    }
    var loadingConversations by remember(item) { mutableStateOf(false) }
    var conversationsError by remember(item) { mutableStateOf<String?>(null) }
    var sendingKey by remember(item) { mutableStateOf<String?>(null) }
    var externalSharing by remember(item) { mutableStateOf(false) }
    var cachedPayload by remember(item) { mutableStateOf<DownloadedImagePayload?>(null) }

    val busy = sendingKey != null || externalSharing

    fun loadConversations(force: Boolean) {
        if (loadingConversations) return
        loadingConversations = true
        conversationsError = null
        scope.launch {
            try {
                conversations = App.repo.messages(1, force = force)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (conversations.isEmpty()) {
                    conversationsError = t.message ?: "加载会话失败"
                }
            } finally {
                loadingConversations = false
            }
        }
    }

    suspend fun resolveImagePayload(): DownloadedImagePayload? {
        cachedPayload?.let { return it }
        val targetUrl = if (item.preserveUrl) item.url else originalSize(item.url)
        val primary = downloadImageWithType(targetUrl)?.takeIf { it.bytes.isNotEmpty() }
        val resolved = when {
            primary != null -> DownloadedImagePayload(
                bytes = primary.bytes,
                contentType = primary.contentType,
                sourceUrl = targetUrl,
            )
            targetUrl != item.url -> downloadImageWithType(item.url)
                ?.takeIf { it.bytes.isNotEmpty() }
                ?.let { fallback ->
                    DownloadedImagePayload(
                        bytes = fallback.bytes,
                        contentType = fallback.contentType,
                        sourceUrl = item.url,
                    )
                }
            else -> null
        }
        if (resolved != null) cachedPayload = resolved
        return resolved
    }

    fun sendToConversation(target: MessageItem) {
        if (busy) return
        val rowKey = conversationStorageKey(target).ifBlank { target.id }
        val targetName = directMessageTargetName(target)
        sendingKey = rowKey
        scope.launch {
            try {
                val payload = resolveImagePayload()
                    ?: throw IllegalStateException("图片获取失败")
                val mediaType = detectImageMediaType(
                    bytes = payload.bytes,
                    url = payload.sourceUrl,
                    headerMime = payload.contentType,
                )
                val fileName = buildShareImageFileName(mediaType)
                val fids = App.repo.uploadChatImage(
                    uid = target.user?.id.orEmpty(),
                    bytes = payload.bytes,
                    mime = mediaType.mime,
                    fileName = fileName,
                    gid = target.gid,
                )
                App.repo.sendChatImage(
                    uid = target.user?.id.orEmpty(),
                    fids = fids,
                    gid = target.gid,
                )
                App.notifyMessagesChanged()
                App.toast("已发送给 $targetName")
                sendingKey = null
                show = false
            } catch (c: CancellationException) {
                sendingKey = null
                throw c
            } catch (t: Throwable) {
                sendingKey = null
                App.toast(t.message ?: "发送失败")
            }
        }
    }

    fun shareToExternalApp() {
        if (busy) return
        externalSharing = true
        scope.launch {
            try {
                val payload = resolveImagePayload()
                    ?: throw IllegalStateException("图片获取失败")
                val mediaType = detectImageMediaType(
                    bytes = payload.bytes,
                    url = payload.sourceUrl,
                    headerMime = payload.contentType,
                )
                val fileName = buildShareImageFileName(mediaType)
                shareImageBytes(payload.bytes, fileName, mediaType.mime)
                externalSharing = false
                show = false
            } catch (c: CancellationException) {
                externalSharing = false
                throw c
            } catch (t: Throwable) {
                externalSharing = false
                App.toast(t.message ?: "分享失败")
            }
        }
    }

    LaunchedEffect(item) {
        show = true
        loadConversations(force = false)
    }

    PlatformBackHandler(enabled = show && showAllContacts && !busy) {
        showAllContacts = false
    }

    val recentConversations = remember(conversations) {
        recentDirectMessageConversations(conversations, RecentShareConversationLimit)
    }
    val filteredConversations = remember(conversations, query) {
        filterDirectMessageConversations(conversations, query)
    }

    OverlayBottomSheet(
        show = show,
        showDragHandle = true,
        insideMargin = DpSize(16.dp, 0.dp),
        allowDismiss = !busy,
        onDismissRequest = { if (!busy) show = false },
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
                .testTag("image_share_sheet"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AnimatedVisibility(
                    visible = showAllContacts,
                    enter = fadeIn(tween(200)) + expandHorizontally(tween(260, easing = ShareSheetExpandEasing)),
                    exit = fadeOut(tween(150)) + shrinkHorizontally(tween(220, easing = ShareSheetExpandEasing)),
                ) {
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !busy) { showAllContacts = false }
                            .testTag("image_share_back"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = COUIIcons.Back,
                            contentDescription = "返回",
                            tint = scheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = if (showAllContacts) "选择私信或群聊" else "分享图片",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                val statusLabel = when {
                    sendingKey != null -> "发送中…"
                    externalSharing -> "准备中…"
                    loadingConversations && conversations.isEmpty() -> "加载中…"
                    else -> null
                }
                if (statusLabel != null) {
                    Spacer(Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp))
                        Text(
                            text = statusLabel,
                            fontSize = 12.sp,
                            color = scheme.onSurfaceSecondary,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            AnimatedContent(
                targetState = showAllContacts,
                transitionSpec = {
                    (fadeIn(tween(220, delayMillis = 60)) togetherWith fadeOut(tween(140)))
                        .using(
                            SizeTransform(clip = true) { _, _ ->
                                tween(durationMillis = 320, easing = ShareSheetExpandEasing)
                            },
                        )
                },
                label = "imageShareSheetContent",
            ) { allContacts ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(
                            animationSpec = tween(durationMillis = 260, easing = ShareSheetExpandEasing),
                        ),
                ) {
                    if (allContacts) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    label = "搜索联系人或群聊",
                    backgroundMode = TextFieldMode.Line,
                    showClearButton = true,
                    singleLine = true,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().testTag("image_share_search"),
                )
                Spacer(Modifier.height(10.dp))
                when {
                    conversations.isEmpty() && loadingConversations -> Box(
                        Modifier.fillMaxWidth().height(160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        LoadingState()
                    }
                    conversations.isEmpty() && conversationsError != null -> Box(
                        Modifier.fillMaxWidth().height(160.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ErrorState(conversationsError!!) { loadConversations(force = true) }
                    }
                    filteredConversations.isEmpty() -> Box(
                        Modifier.fillMaxWidth().height(120.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState("没有可发送的会话")
                    }
                    else -> LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(
                            items = filteredConversations,
                            key = { conv -> conversationStorageKey(conv).ifBlank { conv.id } },
                        ) { conv ->
                            val rowKey = conversationStorageKey(conv).ifBlank { conv.id }
                            val targetName = directMessageTargetName(conv)
                            ShareDmConversationRow(
                                item = conv,
                                targetName = targetName,
                                sending = sendingKey == rowKey,
                                enabled = !busy,
                                onClick = { sendToConversation(conv) },
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "发送到私信",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurfaceSecondary,
                )
                Spacer(Modifier.height(10.dp))
                when {
                    recentConversations.isEmpty() && loadingConversations -> Row(
                        modifier = Modifier.fillMaxWidth().height(72.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "正在加载最近会话…",
                            fontSize = 13.sp,
                            color = scheme.onSurfaceSecondary,
                        )
                    }
                    recentConversations.isEmpty() && conversationsError != null -> Row(
                        modifier = Modifier.fillMaxWidth().height(72.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = conversationsError ?: "加载会话失败",
                            fontSize = 13.sp,
                            color = scheme.onSurfaceSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(scheme.secondaryVariant)
                                .clickable(enabled = !busy) { loadConversations(force = true) }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "重试",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                            )
                        }
                    }
                    recentConversations.isEmpty() -> Row(
                        modifier = Modifier.fillMaxWidth().height(72.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = "暂无可发送的最近会话",
                            fontSize = 13.sp,
                            color = scheme.onSurfaceSecondary,
                        )
                    }
                    else -> LazyRow(
                        modifier = Modifier.fillMaxWidth().testTag("image_share_recent_row"),
                        contentPadding = PaddingValues(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(
                            items = recentConversations,
                            key = { conv -> conversationStorageKey(conv).ifBlank { conv.id } },
                        ) { conv ->
                            val rowKey = conversationStorageKey(conv).ifBlank { conv.id }
                            val targetName = directMessageTargetName(conv)
                            QuickShareConversationItem(
                                item = conv,
                                label = targetName,
                                sending = sendingKey == rowKey,
                                enabled = !busy,
                                onClick = { sendToConversation(conv) },
                            )
                        }
                        item(key = "__more__") {
                            QuickShareMoreItem(
                                enabled = !busy,
                                onClick = { showAllContacts = true },
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            if (busy) return@Button
                            saveState.saveOne(item)
                            show = false
                        },
                        enabled = !busy && !saveState.saving,
                        modifier = Modifier.weight(1f).testTag("image_share_save"),
                    ) {
                        Icon(
                            imageVector = COUIIcons.Download,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (item.isLive) "保存实况图" else "保存原图",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Button(
                        onClick = { shareToExternalApp() },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColorsPrimary(),
                        modifier = Modifier.weight(1f).testTag("image_share_external"),
                    ) {
                        Icon(
                            imageVector = COUIIcons.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (externalSharing) "准备中…" else "分享到外部",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
                }
            }
        }
    }
}

@Composable
private fun QuickShareConversationItem(
    item: MessageItem,
    label: String,
    sending: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            ShareDmConversationAvatar(item = item, size = 48.dp)
            if (sending) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun QuickShareMoreItem(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    Column(
        modifier = Modifier
            .width(62.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp)
            .testTag("image_share_more"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(scheme.secondaryVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = COUIIcons.More,
                contentDescription = "更多联系人",
                tint = scheme.onSurface,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "更多",
            fontSize = 11.5.sp,
            color = scheme.onSurfaceSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
