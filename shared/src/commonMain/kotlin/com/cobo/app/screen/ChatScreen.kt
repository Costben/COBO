@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cobo.app.screen

import com.cobo.app.platform.PickedMedia
import com.cobo.app.platform.PickedMediaRegistry
import com.cobo.app.platform.PlatformBackHandler
import com.cobo.app.platform.PlatformUri
import com.cobo.app.platform.SavedChatFile
import com.cobo.app.platform.copyToClipboard
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.decodeImageDimensions
import com.cobo.app.platform.epochDayOfYear
import com.cobo.app.platform.epochYear
import com.cobo.app.platform.formatEpochMillis
import com.cobo.app.platform.logWarn
import com.cobo.app.platform.openSavedChatFile
import com.cobo.app.platform.parseWeiboDateMillis
import com.cobo.app.platform.rememberPhotoPicker
import androidx.compose.runtime.withFrameNanos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cobo.app.App
import com.cobo.app.data.ApiException
import com.cobo.app.data.ChatFileAttachment
import com.cobo.app.data.ChatLinkCard
import com.cobo.app.data.ChatMessage
import com.cobo.app.data.ChatReaction
import com.cobo.app.data.DefaultChatUnreadPromptThreshold
import com.cobo.app.data.GroupDetailInfo
import com.cobo.app.data.Pic
import com.cobo.app.data.chatPlainText
import com.cobo.app.data.clampChatUnreadPromptThreshold
import com.cobo.app.data.formatChatFileSize
import com.cobo.app.data.User
import com.cobo.app.ui.NavState
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.ExpandOrigin
import com.cobo.app.ui.LocalImageOrigins
import com.cobo.app.ui.LocalLinkHandler
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.expandOrigin
import com.cobo.app.ui.imageOrigin
import com.cobo.app.ui.isWeiboShortLink
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.rememberOffscreenCachedLayerBackdrop
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberExpandOrigin
import com.cobo.app.ui.Route
import com.cobo.app.ui.unwrapWeiboLink
import com.cobo.app.ui.weiboStatusId
import com.cobo.app.ui.components.AnimatedGifImage
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.CompactSendButton
import com.cobo.app.ui.components.ComposerEmoteTextField
import com.cobo.app.ui.components.ComposerToolButton
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.WeiboEmojiPanel
import com.cobo.app.ui.components.WeiboText
import com.cobo.app.ui.components.isWeiboGifUrl
import com.cobo.app.ui.components.weiboGifLargeUrl
import com.cobo.app.ui.components.inputCapsuleGlass
import com.cobo.app.ui.components.navBottomPadding
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.BottomFloatingNavigationBarDefaults
import io.github.suqi8.coui.kmp.basic.BottomFloatingToolbarDefaults
import io.github.suqi8.coui.kmp.basic.CapsuleOutlineShape
import io.github.suqi8.coui.kmp.basic.Chip
import io.github.suqi8.coui.kmp.basic.ChipDefaults
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.HighlightedIconButtonDefaults
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.MetaBallParticle
import io.github.suqi8.coui.kmp.basic.MetaBallSurface
import io.github.suqi8.coui.kmp.basic.SpotLightDefaults
import io.github.suqi8.coui.kmp.basic.Surface
import io.github.suqi8.coui.kmp.basic.TagView
import io.github.suqi8.coui.kmp.basic.TagViewDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.couiTouchMotion
import io.github.suqi8.coui.kmp.basic.rememberCOUITouchMotionState
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Reply
import io.github.suqi8.coui.kmp.icon.extended.Copy
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Download
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Location
import io.github.suqi8.coui.kmp.icon.extended.Notes
import io.github.suqi8.coui.kmp.icon.extended.Ok
import io.github.suqi8.coui.kmp.icon.extended.Photos
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.icon.extended.Undo
import io.github.suqi8.coui.kmp.icon.line.TopBarMore
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.LocalContentColor
import io.github.suqi8.coui.kmp.theme.LocalDismissState
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 一屏取多少条。和 H5 保持一致，翻页手感接近。 */
private const val ChatPageSize = 20

/** 点击「新消息」定位胶囊时最多补拉的历史页数。 */
private const val ChatJumpMaxPages = 15

/** 聊天页停留期间的增量轮询间隔。 */
private const val ChatPollMillis = 15_000L

/** 两条消息间隔超过这个值就在上面插一条时间。H5 里也是 5 分钟。 */
private const val TimeGapMillis = 5 * 60 * 1000L

/** 底栏胶囊高度：输入框与发送按钮共用，保证两者单行时严格等高。 */
private val ChatComposerHeight = 40.dp

/** 输入框最多长到多高，再多就在框里自己滚。 */
private val ChatComposerMaxHeight = 108.dp

private val WeiboTimeFormat = "EEE MMM dd HH:mm:ss Z yyyy"

private data class QuotedTargetResolution(
    val index: Int,
    val message: ChatMessage?,
    val quote: ChatQuote,
)

private data class ChatAutoLoadState(
    val lastVisibleIndex: Int,
    val messageCount: Int,
    val reachedEnd: Boolean,
    val locating: Boolean,
)

/**
 * 计算 `reverseLayout = true` 聊天列表中将目标项移动到理想位置所需的 `animateScrollBy` 增量。
 *
 * 列表向上滚动（露出更旧消息）对应正增量，向最新消息方向滚动（目标项上移）对应负增量。
 * 必须以 `itemOffset` 作为起点而不是假设为 `0`，否则目标项接近顶部时（或上方仅余加载更多行）
 * 会把消息继续顶进顶栏背后。
 */
internal fun computeChatRevealScrollDelta(
    viewportHeight: Int,
    beforeContentPadding: Int,
    afterContentPadding: Int,
    itemOffset: Int,
    itemSize: Int,
    alignTop: Boolean,
    topMarginPx: Float,
): Float {
    val avail = viewportHeight - beforeContentPadding - afterContentPadding
    if (avail <= 0 || itemSize <= 0) return 0f
    val desiredOffset = if (itemSize >= avail) {
        // 消息高于可视区时优先对齐顶部，避免正文开头被顶栏遮挡。
        (avail - itemSize).toFloat()
    } else if (alignTop) {
        (avail - itemSize - topMarginPx.coerceAtLeast(0f)).coerceAtLeast(0f)
    } else {
        (avail - itemSize) / 2f
    }
    return itemOffset - desiredOffset
}

@Composable
fun ChatScreen(
    nav: NavState,
    uid: String,
    name: String,
    gid: String = "",
    unreadHint: Int = 0,
    memberCount: Int = 0,
    bulletin: String = "",
) {
    val isGroup = gid.isNotBlank()
    val scheme = COUITheme.colorScheme
    val pageColor = pageContainerColor()
    val blur = blurEffectsEnabled()
    val backdrop = rememberOffscreenCachedLayerBackdrop(blur)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    BindScrollToTop(listState)
    val density = LocalDensity.current

    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)

    val me = remember { App.repo.session?.uid.orEmpty() }
    // 最新在前，LazyColumn 用 reverseLayout 铺，index 0 落在最下面。
    val messages = remember { mutableStateListOf<ChatMessage>() }
    val users = remember { mutableStateMapOf<String, User>() }

    var loading by remember { mutableStateOf(false) }
    var loadingOlder by remember { mutableStateOf(false) }
    var end by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var errorErrno by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf(TextFieldValue("")) }
    var sending by remember { mutableStateOf(false) }
    var emojiOpen by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ChatMessage?>(null) }
    var quoting by remember { mutableStateOf<ChatMessage?>(null) }
    var focusComposerRequestId by remember { mutableIntStateOf(0) }
    var quotePreview by remember { mutableStateOf<ChatQuotePreviewData?>(null) }
    var unreadState by remember(uid, gid) { mutableStateOf(ChatUnreadState.Empty) }
    var unreadAnchorId by remember(uid, gid) { mutableStateOf<String?>(null) }
    var unreadTrackingActive by remember(uid, gid) { mutableStateOf(false) }
    var newMessagePillDismissed by remember(uid, gid) { mutableStateOf(false) }
    val unreadPromptThreshold = App.settings.chatUnreadPromptThreshold
    var highlightId by remember { mutableStateOf<String?>(null) }
    var locating by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchMatchCursor by remember { mutableIntStateOf(0) }
    var headerMenuMounted by remember { mutableStateOf(false) }
    var headerMenuExpanded by remember { mutableStateOf(false) }
    var bulletinDialogOpen by remember { mutableStateOf(false) }
    var groupInfoDialogOpen by remember { mutableStateOf(false) }
    var groupSettingsDialogOpen by remember { mutableStateOf(false) }
    var groupDetail by remember(gid) { mutableStateOf<GroupDetailInfo?>(null) }
    var groupDetailLoading by remember(gid) { mutableStateOf(false) }
    var groupDetailError by remember(gid) { mutableStateOf<String?>(null) }
    val resolvedCollectionUrls = remember(uid, gid) { mutableStateMapOf<String, String>() }
    val resolvedFileMetas = remember(uid, gid) { mutableStateMapOf<String, ChatFileAttachment>() }
    val downloadedFiles = remember(uid, gid) { mutableStateMapOf<String, SavedChatFile>() }
    val fileDownloadProgress = remember(uid, gid) { mutableStateMapOf<String, Float>() }
    val fileDownloadErrors = remember(uid, gid) { mutableStateMapOf<String, String>() }
    val downloadingFileKeys = remember(uid, gid) { mutableStateMapOf<String, Boolean>() }
    val linkHandler = LocalLinkHandler.current
    val imageOrigins = LocalImageOrigins.current
    var likingMessageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val initialLastRead = remember(uid, gid) { ChatReadMarks.lastRead(uid, gid) }
    var effectiveLastRead by remember(uid, gid) { mutableStateOf(initialLastRead) }
    var deleting by remember { mutableStateOf(false) }
    var recallingMessageIds by remember(uid, gid) { mutableStateOf<Set<String>>(emptySet()) }
    val recallDraftCache = remember(uid, gid) { ChatRecallDraftCache(mutableStateMapOf()) }
    // 底栏实测高度（px）：输入框换行会整体往上长，列表底部要按它让位。
    var composerHeightPx by remember { mutableIntStateOf(0) }
    // 输入框要把 [表情] 就地画成图，先备好「标记 -> 图片地址」。
    var emotes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val composerFocus = remember { FocusRequester() }
    val composerInteraction = remember { MutableInteractionSource() }
    val composerFocused by composerInteraction.collectIsFocusedAsState()
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        emotes = runCatching {
            App.repo.emotions()
                .flatMap { section -> section.items }
                .mapNotNull { emoji -> emoji.url.takeIf { it.isNotBlank() }?.let { emoji.phrase to it } }
                .toMap()
        }.getOrDefault(emptyMap())
    }

    // 点回输入框就收起表情面板，光标和面板不同时抢焦点。
    LaunchedEffect(composerFocused) {
        if (composerFocused) emojiOpen = false
    }
    LaunchedEffect(focusComposerRequestId) {
        if (focusComposerRequestId == 0) return@LaunchedEffect
        // 等 OverlayListPopup 关闭并将窗口焦点归还给聊天页后再申请焦点与拉起键盘，
        // 解决第二次点击引用时焦点被弹层吞掉导致键盘不再弹起的问题。
        withFrameNanos { }
        delay(80L)
        runCatching { composerFocus.requestFocus() }
        keyboard?.show()
    }
    PlatformBackHandler(enabled = emojiOpen || searchOpen) {
        if (emojiOpen) emojiOpen = false else searchOpen = false
    }

    // 20003：对方账号已注销，聊天记录取不到、消息也发不出去，界面直接收成一句话。
    // 群聊没有这个状态，群里某个成员注销不该把整间群锁死。
    val dead = errorErrno == "20003" && !isGroup
    val peer = users[uid]
    val peerName = if (isGroup) {
        name.ifBlank { "群聊" }
    } else {
        peer?.name?.ifBlank { name } ?: name.ifBlank { "私信" }
    }
    val activeBulletin = groupDetail?.bulletin?.ifBlank { bulletin } ?: bulletin
    val shownMemberCount = groupDetail?.memberCount?.takeIf { it > 0 } ?: memberCount
    val topBarTitle = if (isGroup && shownMemberCount > 0) "$peerName ($shownMemberCount)" else peerName

    suspend fun loadGroupDetail(force: Boolean = false) {
        if (!isGroup || gid.isBlank()) return
        if (!force && groupDetail != null) return
        if (groupDetailLoading) return
        groupDetailLoading = true
        groupDetailError = null
        try {
            val detail = App.repo.fetchGroupDetail(gid)
            groupDetail = detail
            App.cacheGroupDetail(gid, detail)
            detail.members.forEach { member ->
                if (member.id.isNotBlank() && member.name.isNotBlank()) {
                    users[member.id] = User(
                        id = member.id,
                        name = member.name,
                        avatar = member.avatar,
                        verified = member.verified,
                        verifiedType = member.verifiedType,
                    )
                }
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            groupDetailError = t.message ?: "群信息加载失败"
        } finally {
            groupDetailLoading = false
        }
    }

    fun syncUnreadState(forceInitial: Boolean = false) {
        val next = chatUnreadState(messages, effectiveLastRead, unreadHint, reachedEnd = end)
        unreadState = next
        unreadAnchorId = next.boundaryIndex?.let { messages.getOrNull(it)?.id }
        if (forceInitial) {
            unreadTrackingActive = next.count > 0
        }
    }

    suspend fun load(reset: Boolean, force: Boolean) {
        if (reset) {
            if (loading) return
            loading = true
        } else {
            if (loading || loadingOlder || end || messages.isEmpty()) return
            loadingOlder = true
        }
        error = null
        try {
            val page = App.repo.chat(
                uid = uid,
                gid = gid,
                maxId = if (reset) null else messages.last().id,
                count = ChatPageSize,
                force = force,
            )
            users.putAll(page.users)
            if (reset) {
                effectiveLastRead = resolveChatLastReadId(effectiveLastRead, page.lastReadMid)
            }
            val known = messages.mapTo(HashSet()) { it.id }
            val fresh = page.messages.filter { known.add(it.id) }
            if (reset) messages.clear()
            // 服务端最新在前：首屏直接替换；翻页的整页都比现有更旧，接在尾部。
            messages.addAll(fresh)
            if (isGroup) App.cacheGroupMessages(gid, messages.toList(), users.toMap())
            if (page.messages.isEmpty() || !page.hasMore) end = true
            if (reset) {
                if (messages.isNotEmpty()) listState.scrollToItem(0)
                syncUnreadState(forceInitial = true)
            } else if (unreadTrackingActive && !unreadState.boundaryReached) {
                syncUnreadState()
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            if (reset) {
                error = t.message ?: "加载失败"
                errorErrno = (t as? ApiException)?.errno
            } else {
                App.toast(t.message ?: "加载失败")
            }
        } finally {
            loading = false
            loadingOlder = false
        }
    }

    LaunchedEffect(uid, gid) {
        load(reset = true, force = true)
    }

    LaunchedEffect(gid) {
        if (isGroup) {
            runCatching { loadGroupDetail(force = false) }
        }
    }

    DisposableEffect(uid, gid) {
        onDispose {
            messages.firstOrNull { !it.id.startsWith("local-") && !it.pending }?.let {
                ChatReadMarks.markRead(uid, gid, it.id)
            }
            recallDraftCache.clear()
        }
    }

    fun nameOf(message: ChatMessage): String = when {
        message.senderId == me -> users[me]?.name?.takeIf { it.isNotBlank() } ?: "我"
        isGroup -> users[message.senderId]?.name?.takeIf { it.isNotBlank() } ?: "群成员"
        else -> users[message.senderId]?.name?.takeIf { it.isNotBlank() } ?: peerName
    }

    suspend fun revealMessage(index: Int, alignTop: Boolean) {
        if (index !in messages.indices) return
        val targetId = messages[index].id
        val expectedItemCount = messages.size + if (!end && messages.isNotEmpty()) 1 else 0
        if (listState.layoutInfo.totalItemsCount != expectedItemCount) {
            withFrameNanos { }
        }
        val resolvedIndex = messages.indexOfFirst { it.id == targetId }
        if (resolvedIndex !in messages.indices) return
        listState.scrollToItem(resolvedIndex)
        val info = listState.layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == resolvedIndex }
        if (item != null) {
            val delta = computeChatRevealScrollDelta(
                viewportHeight = info.viewportSize.height,
                beforeContentPadding = info.beforeContentPadding,
                afterContentPadding = info.afterContentPadding,
                itemOffset = item.offset,
                itemSize = item.size,
                alignTop = alignTop,
                topMarginPx = with(density) { 12.dp.toPx() },
            )
            val canMove = if (delta > 0f) listState.canScrollForward else listState.canScrollBackward
            if (abs(delta) > 0.5f && canMove) {
                listState.animateScrollBy(delta)
            }
        }
        highlightId = targetId
        delay(1600)
        if (highlightId == targetId) highlightId = null
    }

    LaunchedEffect(App.pendingChatJump, gid, messages.isNotEmpty()) {
        if (!isGroup || messages.isEmpty() || locating) return@LaunchedEffect
        val targetMid = App.consumeChatJump(gid) ?: return@LaunchedEffect
        locating = true
        try {
            if (loading || loadingOlder) {
                snapshotFlow { loading || loadingOlder }.first { !it }
            }
            var idx = messages.indexOfFirst { it.id == targetMid }
            var pages = 0
            while (idx < 0 && !end && pages < 12) {
                load(reset = false, force = false)
                pages++
                idx = messages.indexOfFirst { it.id == targetMid }
            }
            if (idx >= 0) {
                revealMessage(idx, alignTop = false)
            } else {
                App.toast("未在近期记录中定位到该消息")
            }
        } finally {
            locating = false
        }
    }

    fun markCurrentRead() {
        val newest = messages.firstOrNull { !it.id.startsWith("local-") && !it.pending }
        if (newest != null) ChatReadMarks.markRead(uid, gid, newest.id)
        effectiveLastRead = newest?.id
        unreadTrackingActive = false
        unreadState = ChatUnreadState.Empty
        unreadAnchorId = null
        newMessagePillDismissed = true
        scope.launch {
            runCatching { App.repo.markConversationRead(uid = uid, gid = gid) }
                .onSuccess {
                    App.notifyMessagesChanged()
                    App.toast("已标为已读")
                }
                .onFailure { App.toast("已本地标记已读") }
        }
    }

    fun recallMessage(target: ChatMessage, reeditText: String?) {
        if (target.id in recallingMessageIds) return
        if (target.pending || target.failed || target.isRecalled || target.id.isBlank() || target.id.startsWith("local-")) return
        recallingMessageIds = recallingMessageIds + target.id
        scope.launch {
            try {
                val recallText = App.repo.recallChatMessage(messageId = target.id, gid = gid)
                val index = messages.indexOfFirst { it.id == target.id }
                if (index >= 0) {
                    messages[index] = buildRecalledChatMessage(messages[index], recallText)
                }
                recallDraftCache.record(target.id, reeditText)
                App.notifyMessagesChanged()
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                App.toast(t.message ?: "撤回失败")
            } finally {
                recallingMessageIds = recallingMessageIds - target.id
            }
        }
    }

    fun reeditRecalledMessage(messageId: String) {
        val cached = recallDraftCache.consume(messageId) ?: return
        draft = TextFieldValue(text = cached, selection = TextRange(cached.length))
        emojiOpen = false
        focusComposerRequestId++
    }

    fun toggleGroupLike(target: ChatMessage) {
        if (!isGroup || target.pending || target.failed || target.id in likingMessageIds) return
        val existingGood = target.reactions.firstOrNull { it.name == "good" }
        val nextLiked = existingGood?.selected != true
        val prevReactions = target.reactions
        val optimistic = if (nextLiked) {
            if (existingGood != null) {
                prevReactions.map { if (it.name == "good") it.copy(count = it.count + 1, selected = true) else it }
            } else {
                prevReactions + ChatReaction(name = "good", count = 1, selected = true)
            }
        } else {
            prevReactions.mapNotNull {
                if (it.name == "good") {
                    val left = it.count - 1
                    if (left > 0) it.copy(count = left, selected = false) else null
                } else {
                    it
                }
            }
        }
        val idx = messages.indexOfFirst { it.id == target.id }
        if (idx >= 0) messages[idx] = messages[idx].copy(reactions = optimistic)
        likingMessageIds = likingMessageIds + target.id
        scope.launch {
            try {
                App.repo.setGroupMessageLike(gid, target.id, nextLiked)
            } catch (c: CancellationException) {
                throw c
            } catch (err: Throwable) {
                val revertIdx = messages.indexOfFirst { it.id == target.id }
                if (revertIdx >= 0) messages[revertIdx] = messages[revertIdx].copy(reactions = prevReactions)
                App.toast(err.message ?: "点赞操作失败")
            }
            likingMessageIds = likingMessageIds - target.id
        }
    }

    fun jumpToFirstNewMessage() {
        if (locating) return
        locating = true
        scope.launch {
            try {
                if (loading || loadingOlder) {
                    snapshotFlow { loading || loadingOlder }.first { !it }
                }
                var pages = 0
                syncUnreadState()
                while (!unreadState.boundaryReached && !end && pages < ChatJumpMaxPages) {
                    val beforeSize = messages.size
                    load(reset = false, force = false)
                    pages++
                    syncUnreadState()
                    if (messages.size == beforeSize) break
                }
                newMessagePillDismissed = true
                val targetIndex = chatUnreadTargetIndex(messages, unreadState, unreadAnchorId)
                    ?: messages.indexOfLast(::isCountableUnreadMessage).takeIf { it >= 0 }
                    ?: messages.lastIndex
                if (targetIndex >= 0) {
                    revealMessage(targetIndex, alignTop = true)
                    if (!unreadState.boundaryReached && !end) {
                        App.toast("未读消息较多，已定位到当前已加载最早消息")
                    }
                }
            } finally {
                locating = false
            }
        }
    }

    suspend fun resolveQuotedTarget(
        replyMessage: ChatMessage,
        quote: ChatQuote,
        fromIndex: Int,
        loadOlderPages: Boolean,
        loadOlderIfPreviewIncomplete: Boolean = false,
    ): QuotedTargetResolution {
        var effectiveQuote = quote
        var detailMsg: ChatMessage? = null
        if (effectiveQuote.id.isBlank() && isGroup) {
            detailMsg = try {
                App.repo.fetchGroupMessageDetail(gid, replyMessage.id)
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                null
            }
            effectiveQuote = mergeChatQuoteDetail(effectiveQuote, detailMsg)
        }
        var target = chatQuoteTargetIndex(
            effectiveQuote,
            messages,
            ::nameOf,
            chatQuoteSearchStartIndex(messages, replyMessage.id, fromIndex),
        )
        var fetched: ChatMessage? = null
        if (target < 0 && !loadOlderPages && loadOlderIfPreviewIncomplete && isGroup && effectiveQuote.id.isNotBlank()) {
            fetched = try {
                App.repo.fetchGroupMessageDetail(gid, effectiveQuote.id)
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                null
            }
        }
        val shouldLoadOlder = loadOlderPages ||
            (loadOlderIfPreviewIncomplete && shouldLoadOlderForQuotePreview(target, fetched, effectiveQuote))
        if (target < 0 && shouldLoadOlder) {
            if (loading || loadingOlder) {
                snapshotFlow { loading || loadingOlder }.first { !it }
                target = chatQuoteTargetIndex(
                    effectiveQuote,
                    messages,
                    ::nameOf,
                    chatQuoteSearchStartIndex(messages, replyMessage.id, fromIndex),
                )
            }
            val targetIdNum = effectiveQuote.id.toLongOrNull()
            var pages = 0
            while (target < 0 && !end && pages < 15) {
                val oldestIdNum = messages.lastOrNull()?.id?.toLongOrNull()
                if (targetIdNum != null && oldestIdNum != null && oldestIdNum < targetIdNum) break
                val before = messages.size
                load(reset = false, force = false)
                pages++
                if (messages.size == before) break
                target = chatQuoteTargetIndex(
                    effectiveQuote,
                    messages,
                    ::nameOf,
                    chatQuoteSearchStartIndex(messages, replyMessage.id, before.coerceAtMost(fromIndex)),
                )
            }
        }
        if (target >= 0) return QuotedTargetResolution(target, messages[target], effectiveQuote)
        if (fetched == null && isGroup && effectiveQuote.id.isNotBlank() && loadOlderPages) {
            fetched = try {
                App.repo.fetchGroupMessageDetail(gid, effectiveQuote.id)
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                null
            }
        }
        if (fetched != null) return QuotedTargetResolution(-1, fetched, effectiveQuote)
        return QuotedTargetResolution(-1, detailMsg?.takeIf { it.id == effectiveQuote.id }, effectiveQuote)
    }

    fun openQuotePreviewDialog(
        quote: ChatQuote,
        fromIndex: Int,
        replyMessageId: String = "",
        sender: String,
        timeLabel: String = "",
        rawHtml: String,
        plain: String,
        linkCards: List<ChatLinkCard> = emptyList(),
    ) {
        quotePreview = ChatQuotePreviewData(
            sender = sender,
            timeLabel = timeLabel,
            html = if (rawHtml.isNotBlank()) buildChatRichHtml(rawHtml, users) else "",
            plainText = plain,
            linkCards = linkCards,
            quote = quote,
            fromIndex = fromIndex,
            replyMessageId = replyMessageId,
        )
    }

    fun locateQuote(replyMessage: ChatMessage, quote: ChatQuote, fromIndex: Int) {
        if (locating) return
        locating = true
        scope.launch {
            try {
                val resolved = resolveQuotedTarget(replyMessage, quote, fromIndex, loadOlderPages = true)
                val target = resolved.index
                val fetched = resolved.message
                val effectiveQuote = resolved.quote
                if (target >= 0) {
                    revealMessage(target, alignTop = false)
                } else {
                    val src = effectiveQuote.source
                    val fallbackPlain = when {
                        fetched != null -> chatPlainText(fetched.text).ifBlank { chatQuoteSnippet(fetched) }
                        src != null -> chatPlainText(src.text).ifBlank { effectiveQuote.snippet }
                        else -> effectiveQuote.snippet
                    }
                    if (fetched != null || src != null) {
                        val fallbackHtml = fetched?.text.orEmpty().ifBlank { src?.text.orEmpty() }
                            .ifBlank { toChatHtml(fallbackPlain) }
                        val fallbackCards = fetched?.linkCards?.ifEmpty { src?.linkCards.orEmpty() }
                            ?: src?.linkCards.orEmpty()
                        openQuotePreviewDialog(
                            quote = effectiveQuote,
                            fromIndex = fromIndex,
                            replyMessageId = replyMessage.id,
                            sender = effectiveQuote.name.ifBlank { src?.sender.orEmpty() },
                            timeLabel = chatBubbleClock(fetched?.createdAt ?: src?.createdAt),
                            rawHtml = fallbackHtml,
                            plain = fallbackPlain,
                            linkCards = fallbackCards,
                        )
                        App.toast("原消息较早，已打开预览")
                    } else {
                        App.toast("未找到被引用的消息")
                    }
                }
            } finally {
                locating = false
            }
        }
    }

    fun openChatLink(url: String, origin: ExpandOrigin?) {
        val unwrapped = unwrapWeiboLink(url)
        val statusId = weiboStatusId(unwrapped)
        when {
            statusId != null && origin != null -> {
                nav.push(Route.Detail(statusId, "", App.repo.guest), origin)
            }
            origin != null && isWeiboShortLink(unwrapped) -> {
                scope.launch {
                    val resolved = runCatching { unwrapWeiboLink(App.repo.resolveShortUrl(unwrapped)) }.getOrNull()
                    val resolvedStatusId = resolved?.let(::weiboStatusId)
                    if (resolvedStatusId != null) {
                        nav.push(Route.Detail(resolvedStatusId, "", App.repo.guest), origin)
                    } else {
                        linkHandler(url)
                    }
                }
            }
            else -> linkHandler(url)
        }
    }

    fun previewQuote(
        replyMessage: ChatMessage,
        quote: ChatQuote,
        fromIndex: Int,
        quoteCoords: LayoutCoordinates? = null,
        quoteOrigin: ExpandOrigin? = null,
    ) {
        if (locating) return
        locating = true
        scope.launch {
            try {
                val resolved = resolveQuotedTarget(
                    replyMessage = replyMessage,
                    quote = quote,
                    fromIndex = fromIndex,
                    loadOlderPages = false,
                    loadOlderIfPreviewIncomplete = true,
                )
                val target = resolved.index
                val fetched = resolved.message
                val effectiveQuote = resolved.quote
                val resolvedMsg = if (target >= 0) messages[target] else fetched
                val src = effectiveQuote.source

                val collectionPid = resolvedMsg?.collectionPid.orEmpty().ifBlank { src?.collectionPid.orEmpty() }
                val cachedCollectionUrl = collectionPid.takeIf { it.isNotBlank() }?.let {
                    resolvedCollectionUrls[it] ?: runCatching { App.repo.resolveWebImPicUrl(it) }.getOrNull()?.also { url ->
                        resolvedCollectionUrls[it] = url
                    }
                }.orEmpty()
                val imgUrl = resolvedMsg?.imageUrl.orEmpty()
                    .ifBlank { cachedCollectionUrl }
                    .ifBlank { resolvedMsg?.thumbUrl.orEmpty() }
                    .ifBlank { src?.imageUrl.orEmpty() }
                    .ifBlank { src?.thumbUrl.orEmpty() }
                val isImg = resolvedMsg?.isImage == true || src?.isImage == true || cachedCollectionUrl.isNotBlank()
                if (isImg && imgUrl.isNotBlank()) {
                    val resolvedAspect = resolvedMsg?.takeIf { it.width > 0 && it.height > 0 }
                        ?.let { it.width.toFloat() / it.height.toFloat() }
                    imageOrigins.putFallback(
                        url = imgUrl,
                        coordinates = quoteCoords,
                        cornerRadius = 8.dp,
                        aspect = resolvedAspect,
                        model = imgUrl,
                    )
                    nav.push(
                        Route.Images(
                            pics = listOf(
                                Pic(
                                    thumb = resolvedMsg?.thumbUrl.orEmpty().ifBlank { src?.thumbUrl.orEmpty() }.ifBlank { imgUrl },
                                    large = imgUrl,
                                    width = resolvedMsg?.width ?: 0,
                                    height = resolvedMsg?.height ?: 0,
                                ),
                            ),
                            index = 0,
                        ),
                    )
                    return@launch
                }

                val isVid = resolvedMsg?.isVideo == true || src?.isVideo == true
                if (isVid) {
                    val vFid = resolvedMsg?.videoFid.orEmpty().ifBlank { src?.videoFid.orEmpty() }
                    val vUrl = resolvedMsg?.videoUrl.orEmpty().ifBlank { src?.videoUrl.orEmpty() }.ifBlank {
                        if (vFid.isNotBlank()) "https://video.weibo.com/show?fid=$vFid" else ""
                    }
                    val vCover = resolvedMsg?.videoCover.orEmpty().ifBlank { src?.videoCover.orEmpty() }
                    if (vUrl.isNotBlank()) {
                        nav.push(
                            Route.Video(
                                url = vUrl,
                                title = effectiveQuote.name.ifBlank { peerName },
                                fid = vFid,
                                cover = vCover,
                            ),
                        )
                        return@launch
                    }
                }

                val cards = resolvedMsg?.linkCards?.ifEmpty { src?.linkCards.orEmpty() } ?: src?.linkCards.orEmpty()
                val rawBody = resolvedMsg?.text.orEmpty().ifBlank { src?.text.orEmpty() }
                val plainBody = chatPlainText(rawBody).trim().ifBlank { effectiveQuote.snippet }
                val trimmedPlain = plainBody.trim()
                if (cards.isNotEmpty() &&
                    (trimmedPlain.isBlank() ||
                        trimmedPlain == cards[0].sourceText ||
                        SingleUrlOnlyRegex.matches(trimmedPlain) ||
                        trimmedPlain == cards[0].title ||
                        trimmedPlain == effectiveQuote.snippet)
                ) {
                    openChatLink(cards[0].url, quoteOrigin)
                    return@launch
                }
                if (SingleUrlOnlyRegex.matches(trimmedPlain)) {
                    openChatLink(trimmedPlain, quoteOrigin)
                    return@launch
                }
                openQuotePreviewDialog(
                    quote = effectiveQuote,
                    fromIndex = fromIndex,
                    replyMessageId = replyMessage.id,
                    sender = if (resolvedMsg != null) nameOf(resolvedMsg) else effectiveQuote.name.ifBlank { src?.sender.orEmpty() },
                    timeLabel = chatBubbleClock(resolvedMsg?.createdAt ?: src?.createdAt),
                    rawHtml = rawBody.ifBlank { toChatHtml(trimmedPlain) },
                    plain = trimmedPlain,
                    linkCards = cards,
                )
            } finally {
                locating = false
            }
        }
    }

    val searchMatches by remember(searchQuery, messages.size) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) {
                emptyList()
            } else {
                messages.mapIndexedNotNull { idx, msg ->
                    val hay = chatPlainText(msg.text).lowercase()
                    val sender = nameOf(msg).lowercase()
                    if (hay.contains(q) || sender.contains(q)) idx else null
                }
            }
        }
    }

    LaunchedEffect(searchQuery) { searchMatchCursor = 0 }

    // 停在聊天页时增量取新消息；滚动在最底部才自动跟到底。
    LaunchedEffect(uid, gid) {
        while (true) {
            delay(ChatPollMillis)
            val newest = messages.firstOrNull()?.id ?: continue
            // force 必须开：GET 缓存没有 TTL，since_id 不变时 URL 不变，走缓存就永远收不到新消息。
            val page = try {
                App.repo.chat(uid = uid, gid = gid, sinceId = newest, count = ChatPageSize, force = true)
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                null
            } ?: continue
            if (page.users.isNotEmpty()) users.putAll(page.users)
            val known = messages.mapTo(HashSet()) { it.id }
            val fresh = page.messages.filter { known.add(it.id) }
            if (fresh.isEmpty()) continue
            val atBottom = listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset < 8
            messages.addAll(0, fresh)
            if (atBottom) listState.animateScrollToItem(0)
        }
    }

    // 滑到顶部（reverseLayout 里就是 index 最大的一端）继续往前翻。
    LaunchedEffect(listState) {
        snapshotFlow {
            ChatAutoLoadState(
                lastVisibleIndex = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1,
                messageCount = messages.size,
                reachedEnd = end,
                locating = locating,
            )
        }.collect { state ->
            if (!state.locating &&
                !state.reachedEnd &&
                state.messageCount > 0 &&
                state.lastVisibleIndex >= state.messageCount - 2
            ) {
                load(reset = false, force = false)
            }
        }
    }

    /** 在光标处插入一段文本（表情走这里），光标停在插入内容末尾。 */
    fun insertAtSelection(snippet: String) {
        val current = draft.text
        val start = draft.selection.min.coerceIn(0, current.length)
        val end = draft.selection.max.coerceIn(start, current.length)
        val next = current.substring(0, start) + snippet + current.substring(end)
        draft = TextFieldValue(next, TextRange((start + snippet.length).coerceIn(0, next.length)))
    }

    fun insertMention(rawName: String) {
        val mentionName = resolveGroupMentionName(rawName) ?: return
        draft = insertChatMention(draft, mentionName)
        emojiOpen = false
        focusComposerRequestId++
    }

    fun send() {
        val typed = draft.text.trim()
        if (typed.isEmpty() || sending) return
        val quoted = quoting
        val quotedSnippet = quoted?.let(::chatQuoteSnippet).orEmpty()
        val quotedName = quoted?.let(::nameOf).orEmpty()
        val content = if (quoted != null) buildChatQuoteText(quotedName, quotedSnippet, typed) else typed
        quoting = null
        sending = true
        draft = TextFieldValue("")
        val tempId = "local-${currentTimeMillis()}"
        messages.add(
            0,
            ChatMessage(
                id = tempId,
                text = toChatHtml(content),
                senderId = me,
                recipientId = if (isGroup) gid else uid,
                createdAt = formatEpochMillis(currentTimeMillis(), "yyyy-MM-dd HH:mm:ss"),
                pending = true,
                quoteId = quoted?.id.orEmpty(),
                quoteSender = quotedName,
                quoteText = quotedSnippet,
            ),
        )
        scope.launch {
            listState.animateScrollToItem(0)
            try {
                val real = App.repo.sendChat(uid, content, gid, replyTo = quoted?.id)
                val index = messages.indexOfFirst { it.id == tempId }
                if (index >= 0) {
                    messages[index] = real ?: messages[index].copy(pending = false)
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                val index = messages.indexOfFirst { it.id == tempId }
                if (index >= 0) messages[index] = messages[index].copy(pending = false, failed = true)
                App.toast(t.message ?: "发送失败")
            } finally {
                sending = false
            }
        }
    }

    /**
     * 发图：先插一条本地预览气泡（Coil 通过 String Mapper 直接读取 cobo-picked://），
     * 上传拿到 fids 再调发送接口，成功就把预览换成含真实地址与保底尺寸的服务端气泡。
     */
    fun sendImage(uri: PlatformUri, picked: PickedMedia? = PickedMediaRegistry.get(uri)) {
        if (sending) return
        sending = true
        val dims = picked?.bytes?.let(::decodeImageDimensions)
        val tempId = "local-${currentTimeMillis()}"
        messages.add(
            0,
            ChatMessage(
                id = tempId,
                text = "",
                senderId = me,
                recipientId = if (isGroup) gid else uid,
                createdAt = formatEpochMillis(currentTimeMillis(), "yyyy-MM-dd HH:mm:ss"),
                mediaType = 1,
                imageUrl = uri.toString(),
                thumbUrl = uri.toString(),
                width = dims?.first ?: 0,
                height = dims?.second ?: 0,
                pending = true,
            ),
        )
        scope.launch {
            listState.animateScrollToItem(0)
            try {
                val fids = App.repo.uploadChatImage(uid, uri, gid)
                val real = App.repo.sendChatImage(uid, fids, gid)
                val index = messages.indexOfFirst { it.id == tempId }
                if (index >= 0) {
                    val current = messages[index]
                    messages[index] = if (real != null) {
                        real.copy(
                            mediaType = if (real.mediaType == 0) 1 else real.mediaType,
                            imageUrl = real.imageUrl.ifBlank { current.imageUrl },
                            thumbUrl = real.thumbUrl.ifBlank { real.imageUrl.ifBlank { current.thumbUrl } },
                            width = if (real.width > 0) real.width else current.width,
                            height = if (real.height > 0) real.height else current.height,
                        )
                    } else {
                        current.copy(pending = false)
                    }
                }
                if (real == null) {
                    runCatching {
                        val latest = App.repo.chat(uid = uid, gid = gid, count = 5, force = true)
                        val match = latest.messages.firstOrNull { it.senderId == me && it.isImage }
                        if (match != null) {
                            val idx = messages.indexOfFirst { it.id == tempId }
                            if (idx >= 0) messages[idx] = match
                        }
                    }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                logWarn("chat", "图片发送失败", t)
                val index = messages.indexOfFirst { it.id == tempId }
                if (index >= 0) messages[index] = messages[index].copy(pending = false, failed = true)
                App.toast(t.message ?: "图片发送失败")
            } finally {
                sending = false
            }
        }
    }

    /** 发视频：走 WebIM 分片上传拿到 fid 再发送，成功即就地挂载可播放视频气泡。 */
    fun sendVideo(uri: PlatformUri, picked: PickedMedia? = PickedMediaRegistry.get(uri)) {
        if (sending) return
        sending = true
        val fileName = picked?.fileName?.ifBlank { "video.mp4" } ?: "video.mp4"
        val tempId = "local-${currentTimeMillis()}"
        messages.add(
            0,
            ChatMessage(
                id = tempId,
                text = "分享视频",
                senderId = me,
                recipientId = if (isGroup) gid else uid,
                createdAt = formatEpochMillis(currentTimeMillis(), "yyyy-MM-dd HH:mm:ss"),
                mediaType = 10,
                videoUrl = uri.toString(),
                pending = true,
            ),
        )
        scope.launch {
            listState.animateScrollToItem(0)
            try {
                val fid = App.repo.uploadChatVideo(uid, uri, gid)
                val real = App.repo.sendChatVideo(uid, fid, fileName, gid)
                val index = messages.indexOfFirst { it.id == tempId }
                if (index >= 0) {
                    messages[index] = real ?: messages[index].copy(
                        pending = false,
                        videoUrl = "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=$fid",
                    )
                }
                if (real == null) {
                    runCatching {
                        val latest = App.repo.chat(uid = uid, gid = gid, count = 5, force = true)
                        val match = latest.messages.firstOrNull { it.senderId == me && it.isVideo }
                        if (match != null) {
                            val idx = messages.indexOfFirst { it.id == tempId }
                            if (idx >= 0) messages[idx] = match
                        }
                    }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                logWarn("chat", "视频发送失败", t)
                val index = messages.indexOfFirst { it.id == tempId }
                if (index >= 0) messages[index] = messages[index].copy(pending = false, failed = true)
                App.toast(t.message ?: "视频发送失败")
            } finally {
                sending = false
            }
        }
    }

    val pickImage = rememberPhotoPicker(maxSelection = 1, includeVideo = true) { list ->
        val picked = list.firstOrNull() ?: return@rememberPhotoPicker
        val uri = PickedMediaRegistry.register(picked)
        if (picked.isVideo) sendVideo(uri, picked) else sendImage(uri, picked)
    }

    val imeBottom = WindowInsets.ime.getBottom(density)
    // 键盘弹起时输入栏贴着键盘，不用再补导航条高度；收起时才补。
    val navPad = if (imeBottom > 0) 0.dp else navBottomPadding()

    // 底栏浮在列表上面：列表底部空出含底部安全区在内的底栏实测总高度，无论键盘弹起或收起、
    // 长草稿换行顶高时消息都能完整露在底栏上方，不会被盖住。
    val composerHeight = with(density) { composerHeightPx.toDp() }
    val searchBarExtraTop = if (searchOpen && searchQuery.isNotBlank()) 44.dp else 0.dp
    val listBottomPadding = if (dead) {
        12.dp + navPad
    } else {
        (composerHeight.takeIf { it > 0.dp } ?: (ChatComposerHeight + 24.dp + navPad)) + 8.dp
    }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Column(Modifier.fillMaxSize().imePadding()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                // 只把消息列表录进 backdrop：输入胶囊浮在它上面，磨到的就是消息本身。
                // 录制层必须自带不透明底色——layerBackdrop 不包含父级背景，透明像素模糊后会泛白，
                // 胶囊就会糊出一圈白边。
                Box(Modifier.fillMaxSize().layerBackdropIf(blur, backdrop).background(pageSurfaceColor())) {
                    WallpaperBackdropLayer()
                    when {
                        // 状态页都从顶栏下面开始，否则会被顶栏的毛玻璃糊成一团黑影。
                        messages.isEmpty() && loading -> Box(
                            Modifier.fillMaxSize().padding(top = topBarHeight),
                            contentAlignment = Alignment.Center,
                        ) { LoadingState() }
                        messages.isEmpty() && error != null -> Box(
                            Modifier.fillMaxSize().padding(top = topBarHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            // 20003 = 对方注销，重试多少次都是同一句「用户不存在」。
                            if (dead) {
                                EmptyState("对方账号已注销，聊天记录和私信都不可用")
                            } else {
                                ErrorState(error!!) { scope.launch { load(reset = true, force = true) } }
                            }
                        }
                        messages.isEmpty() -> Box(
                            Modifier.fillMaxSize().padding(top = topBarHeight),
                            contentAlignment = Alignment.Center,
                        ) { EmptyState("还没有聊过，打个招呼吧") }
                        else -> LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                            reverseLayout = true,
                            contentPadding = PaddingValues(
                                top = topBarHeight + searchBarExtraTop + 10.dp,
                                bottom = listBottomPadding,
                            ),
                        ) {
                            itemsIndexed(
                                items = messages,
                                key = { index, item -> "${item.id}#$index" },
                            ) { index, item ->
                                val older = messages.getOrNull(index + 1)
                                val showDayDivider = showDayHeader(item, older)
                                val showUnreadBoundary =
                                    shouldShowChatUnreadHint(unreadState.count, unreadPromptThreshold) &&
                                        unreadState.boundaryReached &&
                                        unreadAnchorId != null &&
                                        item.id == unreadAnchorId
                                val continued = !item.isCenteredNotice &&
                                    older != null &&
                                    !older.isCenteredNotice &&
                                    older.senderId == item.senderId &&
                                    !showDayDivider &&
                                    !showUnreadBoundary
                                Column {
                                    if (showDayDivider) {
                                        ChatDayDivider(chatDayLabel(item.createdAt))
                                    }
                                    if (showUnreadBoundary) {
                                        ChatUnreadDivider(unreadState.count)
                                    }
                                    val sender = users[item.senderId]
                                    val resolvedCollectionUrl = item.collectionPid
                                        .takeIf { it.isNotBlank() }
                                        ?.let { resolvedCollectionUrls[it] }
                                    val baseFile = item.fileAttachment
                                    val resolvedFile = baseFile?.let { f ->
                                        val meta = f.fid.takeIf { it.isNotBlank() }?.let { resolvedFileMetas[it] }
                                        if (meta != null) {
                                            f.copy(
                                                name = meta.name.ifBlank { f.name },
                                                sizeBytes = if (meta.sizeBytes > 0L) meta.sizeBytes else f.sizeBytes,
                                                mimeType = meta.mimeType.ifBlank { f.mimeType },
                                                downloadUrl = f.downloadUrl.ifBlank { meta.downloadUrl },
                                            )
                                        } else {
                                            f
                                        }
                                    }
                                    val fileKey = resolvedFile?.let { it.fid.ifBlank { it.downloadUrl } }.orEmpty()
                                    if (baseFile != null && baseFile.fid.isNotBlank()) {
                                        LaunchedEffect(baseFile.fid) {
                                            val fid = baseFile.fid
                                            if ((baseFile.name.isBlank() || baseFile.sizeBytes <= 0L) &&
                                                !resolvedFileMetas.containsKey(fid)
                                            ) {
                                                val meta = runCatching { App.repo.fetchChatFileMeta(fid) }.getOrNull()
                                                if (meta != null) resolvedFileMetas[fid] = meta
                                            }
                                        }
                                    }
                                    if (item.collectionPid.isNotBlank() && !item.isImage) {
                                        LaunchedEffect(item.collectionPid) {
                                            val pid = item.collectionPid
                                            if (!resolvedCollectionUrls.containsKey(pid)) {
                                                val resolved = runCatching { App.repo.resolveWebImPicUrl(pid) }.getOrNull()
                                                if (!resolved.isNullOrBlank()) resolvedCollectionUrls[pid] = resolved
                                            }
                                        }
                                    }
                                    ChatBubble(
                                        message = item,
                                        mine = item.senderId == me,
                                        isGroup = isGroup,
                                        continued = continued,
                                        highlighted = highlightId == item.id,
                                        likeBusy = item.id in likingMessageIds,
                                        knownUsers = users,
                                        resolvedCollectionUrl = resolvedCollectionUrl,
                                        resolvedFile = resolvedFile,
                                        savedFile = fileKey.takeIf { it.isNotBlank() }?.let { downloadedFiles[it] },
                                        fileDownloading = fileKey.isNotBlank() && downloadingFileKeys[fileKey] == true,
                                        fileDownloadProgress = fileKey.takeIf { it.isNotBlank() }?.let { fileDownloadProgress[it] },
                                        fileDownloadError = fileKey.takeIf { it.isNotBlank() }?.let { fileDownloadErrors[it] },
                                        onOpenFile = { targetFile ->
                                            val key = targetFile.fid.ifBlank { targetFile.downloadUrl }
                                            if (key.isBlank()) return@ChatBubble
                                            val existing = downloadedFiles[key]
                                            if (existing != null) {
                                                openSavedChatFile(existing).onFailure {
                                                    App.toast(it.message ?: "无法打开文件，已保存至下载目录")
                                                }
                                            } else if (downloadingFileKeys[key] != true) {
                                                downloadingFileKeys[key] = true
                                                fileDownloadErrors.remove(key)
                                                fileDownloadProgress[key] = 0f
                                                scope.launch {
                                                    var lastPct = -1
                                                    try {
                                                        App.repo.downloadChatFile(targetFile) { done, total ->
                                                            if (total > 0L) {
                                                                val pct = ((done * 100L) / total).toInt().coerceIn(0, 100)
                                                                if (pct != lastPct) {
                                                                    lastPct = pct
                                                                    scope.launch { fileDownloadProgress[key] = pct / 100f }
                                                                }
                                                            }
                                                        }.onSuccess { saved ->
                                                            downloadedFiles[key] = saved
                                                            App.toast("已保存：${saved.displayName}")
                                                            openSavedChatFile(saved).onFailure {
                                                                App.toast("已保存到下载目录：${saved.displayName}")
                                                            }
                                                        }.onFailure { err ->
                                                            val msg = err.message ?: "下载失败"
                                                            fileDownloadErrors[key] = msg
                                                            App.toast(msg)
                                                        }
                                                    } finally {
                                                        downloadingFileKeys.remove(key)
                                                        fileDownloadProgress.remove(key)
                                                    }
                                                }
                                            }
                                        },
                                        lookupMessageById = { targetId -> messages.firstOrNull { it.id == targetId } },
                                        nameOf = ::nameOf,
                                        onOpenLink = linkHandler,
                                        onOpenLinkCard = { url, origin -> openChatLink(url, origin) },
                                        onQuote = {
                                            quoting = item
                                            emojiOpen = false
                                            focusComposerRequestId++
                                        },
                                        onLocateQuote = { quote -> locateQuote(item, quote, index + 1) },
                                        onPreviewQuote = { quote, coords, origin ->
                                            previewQuote(item, quote, index + 1, coords, origin)
                                        },
                                        onToggleLike = if (isGroup && !item.isCenteredNotice && !item.pending) {
                                            { toggleGroupLike(item) }
                                        } else {
                                            null
                                        },
                                        onOpenImage = {
                                            val fallbackCollection = resolvedCollectionUrl.orEmpty()
                                            val img = item.imageUrl.ifBlank { fallbackCollection }.ifBlank { item.thumbUrl }
                                            if (img.isNotBlank()) {
                                                nav.push(
                                                    Route.Images(
                                                        pics = listOf(
                                                            Pic(
                                                                thumb = item.thumbUrl.ifBlank { img },
                                                                large = img,
                                                                width = item.width,
                                                                height = item.height,
                                                            ),
                                                        ),
                                                        index = 0,
                                                    ),
                                                )
                                            }
                                        },
                                        onOpenVideo = {
                                            val playUrl = item.videoUrl.ifBlank {
                                                if (item.videoFid.isNotBlank()) "https://video.weibo.com/show?fid=${item.videoFid}" else ""
                                            }
                                            if (playUrl.isNotBlank()) {
                                                nav.push(
                                                    Route.Video(
                                                        url = playUrl,
                                                        title = peerName,
                                                        fid = item.videoFid,
                                                        cover = item.videoCover,
                                                    ),
                                                )
                                            }
                                        },
                                        avatar = when {
                                            item.senderId == me -> null
                                            isGroup -> sender?.avatar
                                            else -> peer?.avatar
                                        },
                                        onAvatarClick = if (item.senderId != me) {
                                            val targetUid = item.senderId.ifBlank { if (!isGroup) uid else "" }
                                            if (targetUid.isNotBlank()) {
                                                { nav.push(Route.Profile(targetUid)) }
                                            } else {
                                                null
                                            }
                                        } else {
                                            null
                                        },
                                        onAvatarLongClick = if (isGroup && item.senderId != me) {
                                            val mentionName = resolveGroupMentionName(sender?.name)
                                            if (mentionName != null) {
                                                { insertMention(mentionName) }
                                            } else {
                                                null
                                            }
                                        } else {
                                            null
                                        },
                                        senderName = if (item.senderId != me) {
                                            if (isGroup) {
                                                sender?.name.orEmpty().ifBlank { "群成员" }
                                            } else {
                                                sender?.name?.takeIf { it.isNotBlank() } ?: peerName
                                            }
                                        } else {
                                            null
                                        },
                                        onRetry = {
                                            when {
                                                item.isVideo -> {
                                                    val local = item.videoUrl
                                                    messages.remove(item)
                                                    if (local.isNotBlank()) sendVideo(PlatformUri.parse(local))
                                                }
                                                item.isImage -> {
                                                    val local = item.imageUrl
                                                    messages.remove(item)
                                                    if (local.isNotBlank()) sendImage(PlatformUri.parse(local))
                                                }
                                                else -> {
                                                    draft = TextFieldValue(chatPlainText(item.text))
                                                    messages.remove(item)
                                                }
                                            }
                                        },
                                        onRequestDelete = {
                                            if (!deleting && !item.pending) pendingDelete = item
                                        },
                                        currentUid = me,
                                        recallAllowed = item.id !in recallingMessageIds,
                                        reeditAvailable = item.isRecalled && item.senderId == me && recallDraftCache.get(item.id) != null,
                                        onRecall = { reeditText -> recallMessage(item, reeditText) },
                                        onReedit = { reeditRecalledMessage(item.id) },
                                    )
                                }
                            }
                            if (!end && messages.isNotEmpty()) {
                                item(key = "chat_load_older") {
                                    Box(
                                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Chip(
                                            selected = false,
                                            enabled = !loadingOlder,
                                            onClick = { scope.launch { load(reset = false, force = false) } },
                                            label = if (loadingOlder) "正在加载…" else "↑ 加载更早消息",
                                            colors = ChipDefaults.chipColors(
                                                containerColor = scheme.surfaceContainerHigh,
                                                contentColor = scheme.onSurfaceSecondary,
                                            ),
                                            modifier = Modifier.testTag("chat_load_older"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (!dead) {
                    // 底栏照搬 BiliCO 私信页：整条不铺底色，输入胶囊和发送按钮各自悬浮在页面上，
                    // 两者共用同一个高度，单行时严格等高。
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .onSizeChanged { composerHeightPx = it.height }
                            .padding(bottom = if (emojiOpen) 0.dp else navPad),
                    ) {
                        Column {
                        quoting?.let { target ->
                            ChatQuoteBar(
                                name = nameOf(target),
                                snippet = chatQuoteSnippet(target),
                                onClear = { quoting = null },
                            )
                        }
                        ChatBottomBar(
                            value = draft,
                            onValueChange = { draft = it },
                            emotes = emotes,
                            label = if (isGroup) "发送消息…" else "发送私信…",
                            onSend = { send() },
                            isSending = sending,
                            emotePanelOpen = emojiOpen,
                            onToggleEmote = {
                                if (emojiOpen) {
                                    emojiOpen = false
                                } else {
                                    focusManager.clearFocus()
                                    keyboard?.hide()
                                    emojiOpen = true
                                }
                            },
                            onPickImage = {
                                if (emojiOpen) emojiOpen = false
                                keyboard?.hide()
                                pickImage()
                            },
                            focusRequester = composerFocus,
                            interactionSource = composerInteraction,
                            backdrop = if (blur) backdrop else null,
                        )
                        }
                    }
                }

                ChatUnreadJumpOverlay(
                    uid = uid,
                    gid = gid,
                    listState = listState,
                    messages = messages,
                    unreadState = unreadState,
                    unreadAnchorId = unreadAnchorId,
                    unreadPromptThreshold = unreadPromptThreshold,
                    dismissed = newMessagePillDismissed,
                    onDismiss = { newMessagePillDismissed = true },
                    onJump = { jumpToFirstNewMessage() },
                    backdrop = if (blur) backdrop else null,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = topBarHeight + searchBarExtraTop + 12.dp),
                )

                ChatScrollToBottomOverlay(
                    listState = listState,
                    messageCountProvider = { messages.size },
                    backdrop = if (blur) backdrop else null,
                    onScrollToBottom = {
                        scope.launch {
                            if (listState.firstVisibleItemIndex > 12) {
                                listState.scrollToItem(12)
                            }
                            listState.animateScrollToItem(0)
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = listBottomPadding),
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = searchOpen && searchQuery.isNotBlank(),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = topBarHeight + 8.dp, end = 12.dp),
                ) {
                    ChatSearchMatchBar(
                        matchCount = searchMatches.size,
                        activeIndex = searchMatchCursor,
                        onPrev = {
                            if (searchMatches.isNotEmpty()) {
                                val next = (searchMatchCursor + 1) % searchMatches.size
                                searchMatchCursor = next
                                scope.launch { revealMessage(searchMatches[next], alignTop = false) }
                            }
                        },
                        onNext = {
                            if (searchMatches.isNotEmpty()) {
                                val next = (searchMatchCursor - 1 + searchMatches.size) % searchMatches.size
                                searchMatchCursor = next
                                scope.launch { revealMessage(searchMatches[next], alignTop = false) }
                            }
                        },
                    )
                }
            }

            // 表情面板贴底展开在输入栏正下方，自动将输入栏与聊天列表一并顶上去，
            // 连续点选多个表情时可实时看到输入框内容并直接发送。
            if (!dead) {
                AnimatedVisibility(
                    visible = emojiOpen,
                    enter = expandVertically(
                        animationSpec = tween(durationMillis = 220, easing = LinearOutSlowInEasing),
                        expandFrom = Alignment.Top,
                    ) + fadeIn(tween(durationMillis = 180, easing = LinearOutSlowInEasing)),
                    exit = shrinkVertically(
                        animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing),
                        shrinkTowards = Alignment.Top,
                    ) + fadeOut(tween(durationMillis = 130, easing = FastOutLinearInEasing)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(scheme.surfaceContainer)
                            .padding(bottom = navPad)
                            .testTag("chat_emoji_panel"),
                    ) {
                        HorizontalDivider(thickness = 0.5.dp, color = scheme.dividerLine)
                        WeiboEmojiPanel(
                            modifier = Modifier
                                .padding(top = 8.dp, start = 8.dp, end = 8.dp, bottom = 6.dp)
                                .height(264.dp),
                            // 私信里表情就是微博那套 [微笑] 标记，和发博输入框一致，由服务端渲染成图；
                            // 保持面板展开以便连续点选多个表情。
                            onPick = { emoji ->
                                insertAtSelection(emoji.phrase)
                            },
                        )
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blur) backdrop else null,
            // 内容铺到状态栏下面，顶栏玻璃才有东西可采样（COUI 17 规范要求 edgeToEdge）。
            LocalEdgeToEdge provides true,
        ) {
            // 和「消息」页完全同一个材质层：模糊开着是 COUI 渐变玻璃（材质量到顶栏 +24dp 并向下淡出），
            // 关掉是整块实色。SmallTopAppBar 的均匀磨砂会在顶栏下缘留一条硬切线，
            // 这里把它的底色设成透明，只借它的标题 / 图标排版，材质由 AppBarSurface 画。
            PinnedBarDensity {
                val barDensity = LocalDensity.current
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = {
                        if (messages.isEmpty()) {
                            0f
                        } else if (listState.canScrollForward) {
                            1f
                        } else {
                            val info = listState.layoutInfo
                            val topItem = info.visibleItemsInfo.lastOrNull()
                            if (topItem == null) {
                                0f
                            } else {
                                val contentTop = info.viewportEndOffset - info.afterContentPadding
                                val overlap = (topItem.offset + topItem.size - contentTop).coerceAtLeast(0)
                                AppBarBlurOverlayDefaults.scrollAlpha(overlap.toFloat(), barDensity)
                            }
                        }
                    },
                ) {
                    val railActive = LocalVerticalRailActive.current
                    PublishVerticalRailTopButtons(ownerKey = "chat", topButtons = listOf(backRailButton { nav.pop() }))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .height(TopAppBarDefaults.SmallTopAppBarCenterHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        TopAppBarSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            expanded = searchOpen,
                            onExpandedChange = { searchOpen = it },
                            onSearch = {
                                if (searchMatches.isNotEmpty()) {
                                    scope.launch { revealMessage(searchMatches[searchMatchCursor.coerceIn(0, searchMatches.lastIndex)], alignTop = false) }
                                }
                            },
                            onCancel = {
                                searchQuery = ""
                                searchOpen = false
                            },
                            placeholder = "搜索已加载聊天记录",
                            cancelText = "取消",
                            searchButtonContentDescription = "搜索聊天记录",
                            backdrop = LocalBackdrop.current,
                            gradientColor = Color.Transparent,
                            modifier = Modifier.fillMaxWidth().testTag("chat_search_bar"),
                            titleContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!railActive) {
                                        BackIconButton { nav.pop() }
                                        Spacer(Modifier.width(8.dp))
                                    }
                                    Text(
                                        text = topBarTitle,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = if (isGroup) {
                                            Modifier.clickable {
                                                nav.push(
                                                    Route.GroupInfo(
                                                        gid = gid,
                                                        name = peerName,
                                                        bulletin = activeBulletin,
                                                        memberCount = shownMemberCount,
                                                    ),
                                                )
                                            }
                                        } else {
                                            Modifier
                                        },
                                    )
                                }
                            },
                            extraActions = {
                                if (messages.isNotEmpty()) {
                                    HighlightedIconButton(
                                        onClick = { markCurrentRead() },
                                        modifier = Modifier.testTag("chat_mark_read"),
                                    ) {
                                        Icon(
                                            imageVector = CoboIcons.Check,
                                            contentDescription = "标为已读",
                                            tint = scheme.onSurface,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                if (isGroup) {
                                    Box {
                                        HighlightedIconButton(
                                            onClick = {
                                                headerMenuMounted = true
                                                headerMenuExpanded = true
                                            },
                                            modifier = Modifier.testTag("chat_group_more"),
                                        ) {
                                            Icon(
                                                imageVector = COUIIcons.Line.TopBarMore,
                                                contentDescription = "更多",
                                                tint = scheme.onSurface,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        if (headerMenuMounted) {
                                            OverlayListPopup(
                                                show = headerMenuExpanded,
                                                popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                                                onDismissRequest = { headerMenuExpanded = false },
                                            ) {
                                                val dismiss = LocalDismissState.current
                                                val menuItems = buildList {
                                                    add(Triple("群信息", COUIIcons.Info, 0))
                                                    add(Triple("群设置", COUIIcons.Settings, 1))
                                                    if (activeBulletin.isNotBlank()) {
                                                        add(Triple("群公告", COUIIcons.Notes, 2))
                                                    }
                                                }
                                                ListPopupColumn {
                                                    menuItems.forEachIndexed { index, (label, icon, kind) ->
                                                        DropdownImpl(
                                                            item = DropdownItem(
                                                                text = label,
                                                                icon = { iconModifier ->
                                                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                        Icon(
                                                                            imageVector = icon,
                                                                            contentDescription = null,
                                                                            modifier = Modifier.size(18.dp),
                                                                            tint = scheme.onSurfaceContainer,
                                                                        )
                                                                    }
                                                                },
                                                            ),
                                                            optionSize = menuItems.size,
                                                            isSelected = false,
                                                            index = index,
                                                            groupKey = "chat_header_more_$gid",
                                                            onSelectedIndexChange = {
                                                                dismiss?.invoke()
                                                                headerMenuExpanded = false
                                                                when (kind) {
                                                                    0 -> {
                                                                        nav.push(
                                                                            Route.GroupInfo(
                                                                                gid = gid,
                                                                                name = peerName,
                                                                                bulletin = activeBulletin,
                                                                                memberCount = shownMemberCount,
                                                                            ),
                                                                        )
                                                                    }
                                                                    1 -> {
                                                                        groupSettingsDialogOpen = true
                                                                        scope.launch { loadGroupDetail(force = false) }
                                                                    }
                                                                    else -> bulletinDialogOpen = true
                                                                }
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { searchQuery = "" },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = COUIIcons.Close,
                                            contentDescription = "清空",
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

        if (bulletinDialogOpen && activeBulletin.isNotBlank()) {
            GroupBulletinDialog(
                bulletin = activeBulletin,
                onDismiss = { bulletinDialogOpen = false },
            )
        }

        if (groupInfoDialogOpen && isGroup) {
            GroupInfoDialog(
                gid = gid,
                fallbackName = peerName,
                fallbackBulletin = bulletin,
                info = groupDetail,
                loading = groupDetailLoading,
                error = groupDetailError,
                onRetry = { scope.launch { loadGroupDetail(force = true) } },
                onOpenProfile = { memberUid ->
                    groupInfoDialogOpen = false
                    nav.push(Route.Profile(memberUid))
                },
                onDismiss = { groupInfoDialogOpen = false },
            )
        }

        if (groupSettingsDialogOpen && isGroup) {
            GroupSettingsDialog(
                info = groupDetail,
                loading = groupDetailLoading,
                error = groupDetailError,
                onRetry = { scope.launch { loadGroupDetail(force = true) } },
                onSave = { nextSetting ->
                    runCatching { App.repo.updateGroupNotificationSetting(gid, nextSetting) }
                        .onSuccess { updated -> groupDetail = updated }
                },
                onDismiss = { groupSettingsDialogOpen = false },
            )
        }

        quotePreview?.let { previewData ->
            ChatQuotePreviewDialog(
                data = previewData,
                onLocate = {
                    val replyMsg = previewData.replyMessageId
                        .takeIf { it.isNotBlank() }
                        ?.let { id -> messages.firstOrNull { it.id == id } }
                        ?: messages.getOrNull((previewData.fromIndex - 1).coerceAtLeast(0))
                        ?: ChatMessage(
                            id = "",
                            text = "",
                            senderId = "",
                            recipientId = if (isGroup) gid else uid,
                            createdAt = "",
                        )
                    locateQuote(replyMsg, previewData.quote, previewData.fromIndex)
                },
                onOpenLink = linkHandler,
                onDismiss = { quotePreview = null },
            )
        }

        pendingDelete?.let { target ->
            val isLocalOnly = target.failed || target.id.startsWith("local-")
            ConfirmDialog(
                title = "删除私信",
                message = when {
                    isLocalOnly -> "确定删除这条未发送成功的私信吗？"
                    isGroup -> "删除后仅从你的聊天记录中移除，确定删除这条群消息吗？"
                    else -> "删除后仅从你的聊天记录中移除，对方仍可看到，确定删除吗？"
                },
                confirmText = "删除",
                onDismiss = { pendingDelete = null },
                onConfirm = {
                    pendingDelete = null
                    if (deleting) return@ConfirmDialog
                    if (isLocalOnly) {
                        messages.removeAll { it.id == target.id }
                        App.toast("已删除")
                        return@ConfirmDialog
                    }
                    deleting = true
                    scope.launch {
                        try {
                            App.repo.deleteChatMessage(
                                messageId = target.id,
                                uid = uid,
                                gid = gid,
                            )
                            messages.removeAll { it.id == target.id }
                            if (unreadTrackingActive && (!effectiveLastRead.isNullOrBlank() || target.id == unreadAnchorId)) {
                                syncUnreadState()
                            }
                            App.notifyMessagesChanged()
                            App.toast("已删除")
                        } catch (c: CancellationException) {
                            throw c
                        } catch (t: Throwable) {
                            App.toast(t.message ?: "删除失败")
                        } finally {
                            deleting = false
                        }
                    }
                },
            )
        }
    }
}

/** 私信底栏：一个输入胶囊 + 一个发送胶囊，两者共用 [ChatComposerHeight]，单行时严格等高。 */
@Composable
private fun ChatBottomBar(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    emotes: Map<String, String>,
    label: String,
    onSend: () -> Unit,
    isSending: Boolean,
    emotePanelOpen: Boolean,
    onToggleEmote: () -> Unit,
    onPickImage: () -> Unit,
    focusRequester: FocusRequester,
    interactionSource: MutableInteractionSource,
    backdrop: Backdrop?,
) {
    val scheme = COUITheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    var singleLineHeightPx by remember { mutableIntStateOf(0) }
    val singleLineHeightDp = with(density) { singleLineHeightPx.toDp() }
    val syncedButtonHeight = if (singleLineHeightDp > ChatComposerHeight) singleLineHeightDp else ChatComposerHeight
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        val composerClipShape = remember(syncedButtonHeight) {
            RoundedCornerShape(syncedButtonHeight / 2)
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = ChatComposerHeight)
                .onSizeChanged { size ->
                    if (!value.text.contains('\n') && size.height > 0) {
                        val dp = with(density) { size.height.toDp() }
                        if (dp <= ChatComposerHeight + 14.dp) {
                            singleLineHeightPx = size.height
                        }
                    }
                }
                // 和发送按钮同一块材质：有 backdrop 就走 COUI 磨砂（背后消息被高斯磨平再叠混合色），
                // 没有就退回平面胶囊。
                .inputCapsuleGlass(
                    backdrop = backdrop,
                    isDark = isDark,
                    cornerRadius = syncedButtonHeight / 2,
                )
                .clip(composerClipShape),
        ) {
            ComposerEmoteTextField(
                value = value,
                onValueChange = onValueChange,
                emotes = emotes,
                maxHeight = ChatComposerMaxHeight,
                focusRequester = focusRequester,
                interactionSource = interactionSource,
                modifier = Modifier
                    .weight(1f)
                    .align(Alignment.CenterVertically)
                    .testTag("chat_input"),
                label = label,
                minLines = 1,
                insideMargin = DpSize(14.dp, 8.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { onSend() }),
                compact = true,
            )

            Row(
                modifier = Modifier
                    .align(Alignment.Bottom)
                    .padding(bottom = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ComposerToolButton(
                    active = emotePanelOpen,
                    size = 32.dp,
                    cornerRadius = 16.dp,
                    onClick = onToggleEmote,
                    modifier = Modifier.testTag("chat_emoji"),
                ) {
                    Icon(
                        imageVector = CoboIcons.Emoji,
                        contentDescription = "表情",
                        modifier = Modifier.size(20.dp),
                        tint = if (emotePanelOpen) scheme.primary else scheme.onSurface,
                    )
                }

                Spacer(Modifier.width(2.dp))

                ComposerToolButton(
                    active = false,
                    size = 32.dp,
                    cornerRadius = 16.dp,
                    onClick = onPickImage,
                    modifier = Modifier.testTag("chat_pick"),
                ) {
                    Icon(
                        imageVector = COUIIcons.Photos,
                        contentDescription = "图片或视频",
                        modifier = Modifier.size(20.dp),
                        tint = scheme.onSurface,
                    )
                }
            }
        }

        Spacer(Modifier.width(8.dp))

        CompactSendButton(
            text = if (isSending) "发送中" else "发送",
            onClick = onSend,
            enabled = value.text.isNotBlank() && !isSending,
            height = syncedButtonHeight,
            containerColor = scheme.surfaceContainer,
            isDark = isDark,
            backdrop = backdrop,
            modifier = Modifier.testTag("chat_send"),
        )
    }
}

@Composable
private fun ChatSearchMatchBar(
    matchCount: Int,
    activeIndex: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = scheme.surfaceContainerHigh,
        shadowElevation = 2.dp,
        modifier = Modifier.testTag("chat_search_matches"),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (matchCount > 0) "${activeIndex + 1} / $matchCount" else "无匹配",
                fontSize = 12.sp,
                color = scheme.onSurfaceSecondary,
            )
            IconButton(onClick = onPrev, enabled = matchCount > 0, modifier = Modifier.size(30.dp)) {
                Icon(CoboIcons.ArrowUp, contentDescription = "上一条", modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onNext, enabled = matchCount > 0, modifier = Modifier.size(30.dp)) {
                Icon(CoboIcons.ArrowDown, contentDescription = "下一条", modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ChatDayDivider(label: String) {
    if (label.isBlank()) return
    val scheme = COUITheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = scheme.dividerLine.copy(alpha = 0.6f),
            modifier = Modifier.weight(1f),
        )
        TagView(
            text = label,
            cornerRadius = 10.dp,
            colors = TagViewDefaults.tagViewColors(
                containerColor = scheme.surfaceContainerHigh,
                contentColor = scheme.onSurfaceSecondary,
            ),
            modifier = Modifier.padding(horizontal = 10.dp),
        )
        HorizontalDivider(
            thickness = 0.5.dp,
            color = scheme.dividerLine.copy(alpha = 0.6f),
            modifier = Modifier.weight(1f),
        )
    }
}

internal fun shouldShowChatUnreadHint(
    unreadCount: Int,
    threshold: Int = DefaultChatUnreadPromptThreshold,
): Boolean = unreadCount > 0 && unreadCount >= clampChatUnreadPromptThreshold(threshold)

@Composable
private fun ChatUnreadDivider(count: Int) {
    val scheme = COUITheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val accentBg = if (isDark) Color(0x33F59E0B) else Color(0xFFFFF3CD)
    val accentFg = if (isDark) Color(0xFFFBBF24) else Color(0xFF9A6700)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("chat_unread_divider"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(
            thickness = 0.75.dp,
            color = accentFg.copy(alpha = 0.45f),
            modifier = Modifier.weight(1f),
        )
        TagView(
            text = "● 本次打开时未读 ($count 条)",
            cornerRadius = 10.dp,
            strokeWidth = 0.5.dp,
            colors = TagViewDefaults.tagViewColors(
                containerColor = accentBg,
                contentColor = accentFg,
                strokeColor = accentFg.copy(alpha = 0.35f),
            ),
            modifier = Modifier.padding(horizontal = 10.dp),
        )
        HorizontalDivider(
            thickness = 0.75.dp,
            color = accentFg.copy(alpha = 0.45f),
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun ChatQuoteBar(name: String, snippet: String, onClear: () -> Unit) {
    val scheme = COUITheme.colorScheme
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = scheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, bottom = 6.dp)
            .testTag("chat_quote_bar"),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(scheme.primary),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "$name：$snippet",
                fontSize = 12.sp,
                color = scheme.onSurfaceSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(30.dp).testTag("chat_quote_clear"),
            ) {
                Icon(
                    COUIIcons.Close,
                    contentDescription = "取消引用",
                    modifier = Modifier.size(14.dp),
                    tint = scheme.onSurfaceSecondary,
                )
            }
        }
    }
}

private val SingleUrlOnlyRegex = Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE)
private val ImagePlaceholderLabels = setOf("分享图片", "[图片]", "「图片」", "[动画表情]")
private val FilePlaceholderLabels = setOf("[文件]", "「文件」", "文件", "[分享文件]", "分享文件")

@Composable
private fun ChatBubble(
    message: ChatMessage,
    mine: Boolean,
    isGroup: Boolean,
    continued: Boolean,
    avatar: String?,
    onAvatarClick: (() -> Unit)? = null,
    onAvatarLongClick: (() -> Unit)? = null,
    senderName: String? = null,
    highlighted: Boolean = false,
    likeBusy: Boolean = false,
    knownUsers: Map<String, User> = emptyMap(),
    resolvedCollectionUrl: String? = null,
    resolvedFile: ChatFileAttachment? = null,
    savedFile: SavedChatFile? = null,
    fileDownloading: Boolean = false,
    fileDownloadProgress: Float? = null,
    fileDownloadError: String? = null,
    onOpenFile: (ChatFileAttachment) -> Unit = {},
    lookupMessageById: ((String) -> ChatMessage?)? = null,
    nameOf: ((ChatMessage) -> String)? = null,
    onOpenLink: (String) -> Unit = {},
    onOpenLinkCard: (String, ExpandOrigin) -> Unit = { url, _ -> onOpenLink(url) },
    onQuote: () -> Unit = {},
    onLocateQuote: (ChatQuote) -> Unit = {},
    onPreviewQuote: (ChatQuote, LayoutCoordinates?, ExpandOrigin?) -> Unit = { _, _, _ -> },
    onToggleLike: (() -> Unit)? = null,
    onOpenImage: () -> Unit = {},
    onOpenVideo: () -> Unit = {},
    onRetry: () -> Unit,
    onRequestDelete: () -> Unit,
    currentUid: String = "",
    recallAllowed: Boolean = true,
    reeditAvailable: Boolean = false,
    onRecall: (String?) -> Unit = {},
    onReedit: () -> Unit = {},
) {
    val scheme = COUITheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val squircle = isSquircleEnabled()
    val haptic = LocalHapticFeedback.current
    if (message.isCenteredNotice) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (highlighted) scheme.primary.copy(alpha = 0.2f) else scheme.surfaceContainerHigh,
            ) {
                if (message.isRecalled && mine && reeditAvailable) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = chatPlainText(message.text).ifBlank { "你撤回了一条消息" },
                            fontSize = 12.sp,
                            color = scheme.onSurfaceSecondary,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "重新编辑",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onReedit)
                                .padding(horizontal = 2.dp)
                                .testTag("chat_reedit_${message.id}"),
                        )
                    }
                } else {
                    Text(
                        text = chatPlainText(message.text).ifBlank { if (message.isRecalled) "一条消息已撤回" else "" },
                        fontSize = 12.sp,
                        color = scheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
        return
    }

    val shape = remember(mine) {
        if (mine) {
            RoundedCornerShape(topStart = 18.dp, topEnd = 6.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
        } else {
            RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp)
        }
    }
    val rawPlainText = remember(message.text) { chatPlainText(message.text).trim() }
    val quote = remember(message.id, message.quoteId, message.quoteSender, message.quoteText, message.quoteSource, rawPlainText) {
        resolveChatQuote(
            message = message,
            rawPlainText = rawPlainText,
            lookupMessageById = lookupMessageById,
            nameOf = nameOf,
        )
    }
    val plainText = quote?.reply?.trim() ?: rawPlainText
    val effectiveImageUrl = message.imageUrl.ifBlank { resolvedCollectionUrl.orEmpty() }
    val effectiveThumbUrl = message.thumbUrl.ifBlank { effectiveImageUrl }
    val hasImage = message.isImage || !resolvedCollectionUrl.isNullOrBlank()
    val isGifImage = hasImage && (isWeiboGifUrl(effectiveImageUrl) || isWeiboGifUrl(effectiveThumbUrl))
    val hideBodyForCollectionImage = hasImage &&
        message.collectionPid.isNotBlank() &&
        (plainText.isEmpty() || plainText in ImagePlaceholderLabels || SingleUrlOnlyRegex.matches(plainText))
    val hideBodyForLinkCard = message.linkCards.size == 1 &&
        message.linkCards[0].sourceText.isNotBlank() &&
        message.linkCards[0].sourceText == plainText
    val rawBodyHtml = if (quote != null) toChatHtml(quote.reply) else message.text
    val effectiveFile = resolvedFile ?: message.fileAttachment
    val hideBodyForFile = effectiveFile != null &&
        (plainText.isEmpty() || plainText in FilePlaceholderLabels || (effectiveFile.name.isNotBlank() && plainText == effectiveFile.name))
    val showBodyText = !hideBodyForCollectionImage &&
        !hideBodyForLinkCard &&
        !hideBodyForFile &&
        rawBodyHtml.isNotBlank() &&
        !(message.isImage && message.collectionPid.isBlank() && plainText in ImagePlaceholderLabels)
    val richBodyHtml = remember(rawBodyHtml, if (rawBodyHtml.contains('@')) knownUsers.size else 0) {
        if (showBodyText) buildChatRichHtml(rawBodyHtml, knownUsers) else ""
    }
    val isPlainBodyText = remember(richBodyHtml) {
        richBodyHtml.isNotEmpty() &&
            !richBodyHtml.contains('<') &&
            !richBodyHtml.contains('[') &&
            !richBodyHtml.contains('&') &&
            !richBodyHtml.contains('#') &&
            !richBodyHtml.contains('@') &&
            !richBodyHtml.contains("http", ignoreCase = true)
    }
    val hasOnlyImage = hasImage && !showBodyText && message.linkCards.isEmpty()
    val canCopy = !hasOnlyImage && plainText.isNotBlank()
    val timeLabel = remember(message.createdAt) { chatBubbleClock(message.createdAt) }
    val goodReaction = message.reactions.firstOrNull { it.name == "good" }
    val likedByMe = goodReaction?.selected == true
    val mentionedStyle = message.isMentioned && !mine
    val bubbleBg = when {
        highlighted -> if (isDark) Color(0xFF4A3D17) else Color(0xFFFFF0B8)
        mine -> scheme.primary
        mentionedStyle -> if (isDark) Color(0xFF332914) else Color(0xFFFFF8E6)
        else -> scheme.surfaceContainerHigh
    }
    val bubbleContentColor = when {
        highlighted -> scheme.onSurface
        mine -> scheme.onPrimary
        else -> scheme.onSurface
    }
    val bubbleBorder = when {
        highlighted -> BorderStroke(1.dp, Color(0xFFF59E0B))
        mentionedStyle -> BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f))
        else -> null
    }
    var menuMounted by remember(message.id) { mutableStateOf(false) }
    var menuExpanded by remember(message.id) { mutableStateOf(false) }
    var showRecallInMenu by remember(message.id) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 12.dp,
                end = 12.dp,
                top = if (continued) 1.5.dp else 6.dp,
                bottom = 1.5.dp,
            ),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!mine) {
            if (continued) {
                Spacer(Modifier.width(42.dp))
            } else {
                Avatar(
                    url = avatar,
                    size = 34.dp,
                    modifier = if (onAvatarClick != null || onAvatarLongClick != null) {
                        Modifier
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = { onAvatarClick?.invoke() },
                                onLongClick = onAvatarLongClick?.let { action ->
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        action()
                                    }
                                },
                            )
                            .testTag("chat_sender_avatar")
                    } else {
                        Modifier
                    },
                )
                Spacer(Modifier.width(8.dp))
            }
        }
        Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
            val showIncomingHeader = !mine && !continued && (!senderName.isNullOrBlank() || timeLabel.isNotBlank() || message.groupNotice.isNotBlank())
            if (showIncomingHeader) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 2.dp, bottom = 3.dp),
                ) {
                    if (!senderName.isNullOrBlank()) {
                        Text(
                            senderName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.onSurfaceSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (timeLabel.isNotBlank()) {
                        if (!senderName.isNullOrBlank()) Spacer(Modifier.width(6.dp))
                        Text(
                            text = timeLabel,
                            fontSize = 10.sp,
                            color = scheme.onSurfaceSecondary.copy(alpha = 0.72f),
                        )
                    }
                    if (message.groupNotice.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        TagView(
                            text = message.groupNotice,
                            cornerRadius = 4.dp,
                            colors = TagViewDefaults.tagViewColors(
                                containerColor = scheme.error.copy(alpha = 0.14f),
                                contentColor = scheme.error,
                            ),
                        )
                    }
                }
            }
            val showExternalTime = timeLabel.isNotBlank() && (mine || continued)
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
            ) {
                if (mine && showExternalTime) {
                    Text(
                        text = timeLabel,
                        fontSize = 10.sp,
                        color = scheme.onSurfaceSecondary.copy(alpha = 0.72f),
                        modifier = Modifier.padding(end = 6.dp, bottom = 2.dp),
                    )
                }
                Box(Modifier.weight(1f, fill = false)) {
                    val bubbleInteraction = remember { MutableInteractionSource() }
                    CompositionLocalProvider(LocalContentColor provides bubbleContentColor) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 278.dp)
                                .background(bubbleBg, shape)
                                .then(if (bubbleBorder != null) Modifier.border(bubbleBorder, shape) else Modifier)
                                .combinedClickable(
                                    interactionSource = bubbleInteraction,
                                    indication = null,
                                    enabled = !message.pending,
                                    onClick = {
                                        when {
                                            message.failed -> onRetry()
                                            hasImage -> onOpenImage()
                                            message.isVideo -> onOpenVideo()
                                        }
                                    },
                                    onLongClick = if (!message.pending) {
                                        {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            showRecallInMenu = recallAllowed && canRecallChatMessage(
                                                message = message,
                                                currentUid = currentUid,
                                                nowMs = currentTimeMillis(),
                                            )
                                            menuMounted = true
                                            menuExpanded = true
                                        }
                                    } else {
                                        null
                                    },
                                )
                                .testTag("chat_bubble_${message.id}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(
                                    horizontal = if (hasOnlyImage) 4.dp else 12.dp,
                                    vertical = if (hasOnlyImage) 4.dp else 8.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                            if (mentionedStyle) {
                                TagView(
                                    text = "@提到你",
                                    cornerRadius = 4.dp,
                                    colors = TagViewDefaults.tagViewColors(
                                        containerColor = Color(0xFFF59E0B).copy(alpha = 0.2f),
                                        contentColor = if (isDark) Color(0xFFFBBF24) else Color(0xFF9A6700),
                                    ),
                                )
                            }
                            if (hasImage) {
                                val origins = LocalImageOrigins.current
                                val isSticker = message.mediaType == 15
                                val ratio = if (message.width > 0 && message.height > 0) {
                                    message.width.toFloat() / message.height
                                } else if (isSticker) {
                                    1f
                                } else {
                                    4f / 3f
                                }
                                val boxWidth = if (isSticker) 144.dp else 188.dp
                                val boxHeight = if (isSticker) 144.dp else (boxWidth / ratio).coerceIn(110.dp, 240.dp)
                                val imageScale = if (isSticker) ContentScale.Fit else ContentScale.Crop
                                val displayUrl = effectiveImageUrl.ifBlank { effectiveThumbUrl }
                                val declaredAspect = if (message.width > 0 && message.height > 0) {
                                    message.width.toFloat() / message.height.toFloat()
                                } else {
                                    null
                                }
                                var measuredAspect by remember(displayUrl) { mutableStateOf<Float?>(null) }
                                val originAspect = declaredAspect ?: measuredAspect
                                Box(
                                    Modifier
                                        .size(boxWidth, boxHeight)
                                        .then(
                                            if (displayUrl.isNotBlank()) {
                                                Modifier.imageOrigin(
                                                    url = displayUrl,
                                                    cornerRadius = 14.dp,
                                                    aspect = originAspect,
                                                    model = displayUrl,
                                                )
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isSticker) Color.Transparent else scheme.surfaceContainer),
                                ) {
                                    if (isGifImage && App.settings.gifAutoPlay) {
                                        AnimatedGifImage(
                                            url = weiboGifLargeUrl(displayUrl),
                                            contentScale = imageScale,
                                            alignment = Alignment.Center,
                                            onIntrinsicSize = { w, h ->
                                                if (declaredAspect == null && w > 0f && h > 0f) measuredAspect = w / h
                                            },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    } else {
                                        AsyncImage(
                                            model = displayUrl,
                                            contentDescription = if (isSticker) "动画表情" else "图片消息",
                                            contentScale = imageScale,
                                            onSuccess = { state ->
                                                if (displayUrl.isNotBlank()) {
                                                    origins.putCacheKey(displayUrl, state.result.memoryCacheKey)
                                                }
                                                if (declaredAspect == null) {
                                                    val s = state.painter.intrinsicSize
                                                    if (s.width > 0f && s.height > 0f) measuredAspect = s.width / s.height
                                                }
                                            },
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                }
                            } else if (message.isVideo) {
                                if (message.videoCover.isNotBlank()) {
                                    Box(
                                        Modifier
                                            .size(width = 196.dp, height = 128.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(Color.Black.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        AsyncImage(
                                            model = message.videoCover,
                                            contentDescription = "视频消息",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.55f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = CoboIcons.VideoCamera,
                                                contentDescription = "播放视频",
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                } else {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = CoboIcons.VideoCamera,
                                            contentDescription = null,
                                            tint = bubbleContentColor,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "视频消息，点击播放",
                                            fontSize = 14.sp,
                                            color = bubbleContentColor,
                                        )
                                    }
                                }
                            } else if (effectiveFile != null) {
                                ChatFileCardView(
                                    file = effectiveFile,
                                    mine = mine && !highlighted,
                                    savedFile = savedFile,
                                    downloading = fileDownloading,
                                    progress = fileDownloadProgress,
                                    errorText = fileDownloadError,
                                    onClick = { onOpenFile(effectiveFile) },
                                )
                            }
                            if (showBodyText && richBodyHtml.isNotBlank()) {
                                if (isPlainBodyText) {
                                    Text(
                                        text = richBodyHtml,
                                        fontSize = 15.sp,
                                        lineHeight = 21.sp,
                                        color = bubbleContentColor,
                                    )
                                } else {
                                    WeiboText(
                                        html = richBodyHtml,
                                        color = bubbleContentColor,
                                        linkColor = if (mine && !highlighted) scheme.onPrimary else scheme.primary,
                                        selectable = false,
                                    )
                                }
                            }
                            if (message.linkCards.isNotEmpty()) {
                                message.linkCards.forEachIndexed { cardIndex, card ->
                                    ChatLinkCardView(
                                        card = card,
                                        mine = mine && !highlighted,
                                        originKey = "chat_link:${message.id}:$cardIndex",
                                        onOpen = { cardOrigin -> onOpenLinkCard(card.url, cardOrigin) },
                                    )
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
                                val entries = buildList {
                                    if (canCopy) add(Triple("复制", COUIIcons.Copy, 0))
                                    add(Triple("引用", COUIIcons.Reply, 1))
                                    if (showRecallInMenu && recallAllowed) {
                                        add(Triple("撤回", COUIIcons.Undo, 4))
                                    }
                                    if (isGroup && onToggleLike != null) {
                                        add(Triple(if (likedByMe) "取消点赞" else "点赞", CoboIcons.ThumbUp, 2))
                                    }
                                    add(Triple("删除", COUIIcons.Delete, 3))
                                }
                                entries.forEachIndexed { index, (label, icon, kind) ->
                                    DropdownImpl(
                                        item = DropdownItem(
                                            text = label,
                                            alert = kind == 3,
                                            icon = { iconModifier ->
                                                Box(iconModifier, contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = icon,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp),
                                                        tint = if (kind == 3) scheme.error else scheme.onSurfaceContainer,
                                                    )
                                                }
                                            },
                                        ),
                                        optionSize = entries.size,
                                        isSelected = kind == 2 && likedByMe,
                                        index = index,
                                        groupKey = "chat_bubble_menu_${message.id}",
                                        onSelectedIndexChange = {
                                            dismiss?.invoke()
                                            menuExpanded = false
                                            when (kind) {
                                                0 -> {
                                                    copyToClipboard(plainText, "message")
                                                    App.toast("已复制")
                                                }
                                                1 -> onQuote()
                                                2 -> onToggleLike?.invoke()
                                                4 -> onRecall(
                                                    recallablePlainText(
                                                        message = message,
                                                        plainText = plainText,
                                                        hasResolvedImage = !resolvedCollectionUrl.isNullOrBlank(),
                                                    ),
                                                )
                                                else -> onRequestDelete()
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                if (!mine && showExternalTime) {
                    Text(
                        text = timeLabel,
                        fontSize = 10.sp,
                        color = scheme.onSurfaceSecondary.copy(alpha = 0.72f),
                        modifier = Modifier.padding(start = 6.dp, bottom = 2.dp),
                    )
                }
            }
            if (quote != null) {
                var quoteCoords by remember(message.id) { mutableStateOf<LayoutCoordinates?>(null) }
                val quoteShape = remember { RoundedCornerShape(8.dp) }
                val quoteColor = if (isDark) {
                    scheme.surfaceContainer
                } else {
                    scheme.surfaceContainerHigh.copy(alpha = scheme.surfaceContainerHigh.alpha * 0.78f)
                }
                val quoteExpandOrigin = rememberExpandOrigin(
                    cornerRadius = 8.dp,
                    squircle = squircle,
                ).apply { originKey = "chat_quote:${message.id}" }
                val quoteLocateButton = @Composable {
                    Surface(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onLocateQuote(quote)
                        },
                        shape = quoteShape,
                        color = quoteColor,
                        contentColor = scheme.onSurfaceSecondary,
                        modifier = Modifier
                            .size(28.dp)
                            .semantics { role = Role.Button }
                            .testTag("chat_quote_locate_${message.id}"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = COUIIcons.Location,
                                contentDescription = "定位到原消息",
                                tint = scheme.onSurfaceSecondary,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (mine) {
                        quoteLocateButton()
                    }
                    Surface(
                        onClick = { onPreviewQuote(quote, quoteCoords, quoteExpandOrigin) },
                        shape = quoteShape,
                        color = quoteColor,
                        contentColor = scheme.onSurfaceSecondary,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .widthIn(max = 244.dp)
                            .onPlaced { quoteCoords = it }
                            .expandOrigin(quoteExpandOrigin)
                            .testTag("chat_quote_${message.id}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .height(16.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary.copy(alpha = 0.65f)),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                buildString {
                                    if (quote.name.isNotBlank()) append("${quote.name}：")
                                    append(quote.snippet)
                                },
                                fontSize = 12.sp,
                                color = scheme.onSurfaceSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (!mine) {
                        quoteLocateButton()
                    }
                }
            }
            if (message.reactions.isNotEmpty()) {
                Row(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    message.reactions.forEach { reaction ->
                        val isGood = reaction.name == "good"
                        val label = if (isGood) "赞 ${reaction.count}" else "${reaction.name} ${reaction.count}"
                        Chip(
                            selected = reaction.selected,
                            enabled = !isGood || (!likeBusy && onToggleLike != null),
                            onClick = { if (isGood) onToggleLike?.invoke() },
                            label = label,
                            minHeight = 26.dp,
                            insideMargin = PaddingValues(horizontal = 10.dp),
                            icon = if (isGood) {
                                {
                                    Icon(
                                        imageVector = CoboIcons.ThumbUp,
                                        contentDescription = null,
                                        modifier = Modifier.size(13.dp),
                                    )
                                }
                            } else {
                                null
                            },
                            modifier = Modifier.testTag("chat_reaction_${message.id}_${reaction.name}"),
                        )
                    }
                }
            }
            if (message.pending) {
                Text(
                    "发送中…",
                    fontSize = 10.sp,
                    color = scheme.onSurfaceSecondary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            } else if (message.failed) {
                Text(
                    "发送失败，点气泡重发",
                    fontSize = 10.sp,
                    color = scheme.error,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
}

@Composable
internal fun ChatFileCardView(
    file: ChatFileAttachment,
    mine: Boolean,
    savedFile: SavedChatFile?,
    downloading: Boolean,
    progress: Float?,
    errorText: String?,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val squircle = isSquircleEnabled()
    val container = if (mine) scheme.onPrimary.copy(alpha = 0.14f) else scheme.surfaceContainer
    val titleColor = if (mine) scheme.onPrimary else scheme.onSurface
    val subColor = if (mine) scheme.onPrimary.copy(alpha = 0.78f) else scheme.onSurfaceSecondary
    val displayName = savedFile?.displayName?.ifBlank { file.name } ?: file.name.ifBlank { "群文件" }
    val extLabel = displayName.substringAfterLast('.', "").uppercase().take(4).ifBlank { "FILE" }
    val sizeText = formatChatFileSize(savedFile?.sizeBytes?.takeIf { it > 0L } ?: file.sizeBytes)
    val badgeBg = when (extLabel) {
        "PDF" -> Color(0xFFDC2626)
        "DOC", "DOCX" -> Color(0xFF2563EB)
        "XLS", "XLSX", "CSV" -> Color(0xFF16A34A)
        "PPT", "PPTX" -> Color(0xFFEA580C)
        "ZIP", "RAR", "7Z" -> Color(0xFF7C3AED)
        "MP3", "M4A", "WAV", "FLAC" -> Color(0xFF0891B2)
        else -> if (mine) scheme.onPrimary.copy(alpha = 0.25f) else scheme.primary
    }
    val statusText = when {
        downloading -> {
            val pct = progress?.let { (it * 100f).toInt().coerceIn(0, 100) } ?: 0
            if (pct > 0) "下载中 $pct%" else "下载中…"
        }
        errorText != null -> "$errorText · 点击重试"
        savedFile != null -> listOfNotNull(sizeText.takeIf { it.isNotBlank() }, "已保存，点击打开").joinToString(" · ")
        else -> listOfNotNull(sizeText.takeIf { it.isNotBlank() }, "点击下载").joinToString(" · ")
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = container,
        modifier = Modifier
            .widthIn(min = 196.dp, max = 252.dp)
            .testTag("chat_file_card_${file.fid}"),
    ) {
        Column {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = extLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = displayName,
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.Medium,
                        color = titleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = statusText,
                        fontSize = 11.sp,
                        color = if (errorText != null && !mine) scheme.error else subColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (mine) scheme.onPrimary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (savedFile != null) COUIIcons.Ok else COUIIcons.Download,
                        contentDescription = if (savedFile != null) "打开文件" else "下载文件",
                        tint = titleColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            if (downloading && progress != null && progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(subColor.copy(alpha = 0.2f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(2.5.dp)
                            .background(if (mine) scheme.onPrimary else scheme.primary),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatLinkCardView(
    card: ChatLinkCard,
    mine: Boolean,
    originKey: String,
    onOpen: (ExpandOrigin) -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val squircle = isSquircleEnabled()
    val origin = rememberExpandOrigin(
        cornerRadius = 10.dp,
        squircle = squircle,
    ).apply { this.originKey = originKey }
    val container = if (mine) scheme.onPrimary.copy(alpha = 0.14f) else scheme.surfaceContainer
    val titleColor = if (mine) scheme.onPrimary else scheme.onSurface
    val summaryColor = if (mine) scheme.onPrimary.copy(alpha = 0.8f) else scheme.onSurfaceSecondary
    Surface(
        onClick = { onOpen(origin) },
        shape = RoundedCornerShape(10.dp),
        color = container,
        modifier = Modifier.fillMaxWidth().expandOrigin(origin),
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (card.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = card.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(scheme.surfaceContainerHigh),
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = card.title.ifBlank { card.url },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (card.summary.isNotBlank()) {
                    Text(
                        text = card.summary,
                        fontSize = 12.sp,
                        color = summaryColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatUnreadJumpOverlay(
    uid: String,
    gid: String,
    listState: LazyListState,
    messages: List<ChatMessage>,
    unreadState: ChatUnreadState,
    unreadAnchorId: String?,
    unreadPromptThreshold: Int,
    dismissed: Boolean,
    onDismiss: () -> Unit,
    onJump: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    val topVisibleIndex by remember(listState) {
        derivedStateOf { listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
    }
    val unreadTargetIndex = chatUnreadTargetIndex(messages, unreadState, unreadAnchorId)
    LaunchedEffect(topVisibleIndex, unreadTargetIndex, unreadState.count) {
        if (shouldDismissChatJumpNewMessages(unreadState.count, topVisibleIndex, unreadTargetIndex)) {
            onDismiss()
        }
    }
    val showJumpNewMessages = shouldShowChatJumpNewMessages(
        unreadCount = unreadState.count,
        dismissed = dismissed,
        messageCount = messages.size,
        topVisibleIndex = topVisibleIndex,
        targetIndex = unreadTargetIndex,
        threshold = unreadPromptThreshold,
    )
    var lastJumpNewCount by remember(uid, gid) { mutableIntStateOf(0) }
    var lastJumpNewMore by remember(uid, gid) { mutableStateOf(false) }
    if (showJumpNewMessages) {
        lastJumpNewCount = unreadState.count
        lastJumpNewMore = unreadState.hasMore
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = showJumpNewMessages,
        enter = fadeIn(tween(180)) + slideInHorizontally(tween(220)) { it },
        exit = fadeOut(tween(140)) + slideOutHorizontally(tween(180)) { it },
        modifier = modifier,
    ) {
        ChatDockedGlassPill(
            onClick = onJump,
            backdrop = backdrop,
            pillTag = "chat_jump_new_messages",
        ) {
            Icon(
                imageVector = CoboIcons.ArrowUp,
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = formatChatJumpNewMessageLabel(lastJumpNewCount, lastJumpNewMore),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.primary,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun ChatScrollToBottomOverlay(
    listState: LazyListState,
    messageCountProvider: () -> Int,
    backdrop: Backdrop?,
    onScrollToBottom: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    val showScrollToBottom by remember(listState) {
        derivedStateOf {
            shouldShowChatScrollToBottom(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                messageCount = messageCountProvider(),
            )
        }
    }
    androidx.compose.animation.AnimatedVisibility(
        visible = showScrollToBottom,
        enter = fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
        exit = fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 2 },
        modifier = modifier,
    ) {
        CompositionLocalProvider(LocalBackdrop provides backdrop) {
            HighlightedIconButton(
                onClick = onScrollToBottom,
                modifier = Modifier.testTag("chat_scroll_to_bottom"),
            ) {
                Icon(
                    imageVector = CoboIcons.ArrowDown,
                    contentDescription = "回到底部",
                    tint = scheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ChatDockedGlassPill(
    onClick: () -> Unit,
    backdrop: Backdrop?,
    pillTag: String,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val density = LocalDensity.current
    val squircleEnabled = isSquircleEnabled()
    val blurActive = blurEffectsEnabled()
    val pillHeight = 36.dp
    val wallBleed = 30.dp
    val capsuleShape = remember(squircleEnabled) {
        CapsuleOutlineShape(squircleEnabled = squircleEnabled)
    }
    val touchMotion = rememberCOUITouchMotionState()
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressProgress by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = HighlightedIconButtonDefaults.PressSpring,
        label = "chatDockedGlassPillPress",
    )
    val scale = 1f - (1f - HighlightedIconButtonDefaults.PressedScale) * pressProgress
    val brighten = HighlightedIconButtonDefaults.PressedFillBrighten * pressProgress
    val fillColor = lerp(
        HighlightedIconButtonDefaults.fillCenter(isDark),
        Color.White,
        brighten,
    ).copy(
        alpha = if (blurActive && backdrop != null) {
            HighlightedIconButtonDefaults.FillAlpha
        } else {
            0.94f
        },
    )
    var capsuleWidthPx by remember { mutableIntStateOf(0) }
    val capsuleWidth = with(density) { capsuleWidthPx.toDp() }

    Box(
        modifier = modifier.drawWithContent {
            val bleedPx = 48.dp.toPx()
            clipRect(
                left = -bleedPx,
                top = -bleedPx,
                right = size.width,
                bottom = size.height + bleedPx,
            ) {
                this@drawWithContent.drawContent()
            }
        },
    ) {
        Box(
            modifier = Modifier
                .offset(x = wallBleed)
                .height(pillHeight)
                .onSizeChanged { capsuleWidthPx = it.width }
                .couiTouchMotion(
                    motionState = touchMotion,
                    pressScaleEnabled = false,
                    shape = capsuleShape,
                    lightParams = SpotLightDefaults.circleParams1(isDark),
                    lightEnabled = blurActive,
                    extraTransform = {
                        transformOrigin = TransformOrigin(1f, 0.5f)
                        scaleX += scale - 1f
                        scaleY += scale - 1f
                    },
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .testTag(pillTag),
            contentAlignment = Alignment.Center,
        ) {
            if (!isDark && capsuleWidthPx > 0) {
                Box(
                    modifier = Modifier
                        .size(capsuleWidth, pillHeight)
                        .dropShadow(
                            shape = capsuleShape,
                            shadow = BottomFloatingToolbarDefaults.Shadow,
                        ),
                )
            }
            MetaBallSurface(
                particles = if (capsuleWidthPx > 0) {
                    listOf(
                        MetaBallParticle(
                            centerX = capsuleWidth / 2,
                            centerY = pillHeight / 2,
                            width = capsuleWidth,
                            height = pillHeight,
                            cornerRadius = pillHeight / 2,
                        ),
                    )
                } else {
                    emptyList()
                },
                modifier = Modifier.matchParentSize(),
                color = fillColor,
                backdrop = if (blurActive) backdrop else null,
                blurColors = if (blurActive && backdrop != null) {
                    BottomFloatingNavigationBarDefaults.blurColors(isDark)
                } else {
                    null
                },
                blurRadius = BottomFloatingNavigationBarDefaults.blurRadius(),
                rimColor = Color.White.copy(
                    alpha = HighlightedIconButtonDefaults.stroke(isDark).edgeAlpha *
                        (1f - pressProgress).coerceIn(0f, 1f),
                ),
                rimBottomScale = 1f,
                bottomGlowColor = if (isDark) {
                    HighlightedIconButtonDefaults.DarkHaloColor.copy(
                        alpha = HighlightedIconButtonDefaults.DarkHaloColor.alpha *
                            (1f - pressProgress).coerceIn(0f, 1f),
                    )
                } else {
                    null
                },
                continuousCurve = squircleEnabled,
            )
            Row(
                modifier = Modifier
                    .height(pillHeight)
                    .padding(start = 14.dp, end = 12.dp + wallBleed),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

/** 纯文本落库前转成微博那套 HTML：`<` 转义，换行变 `<br/>`。 */
private fun toChatHtml(plain: String): String =
    plain.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;").replace("\n", "<br/>")

private fun parseTime(raw: String?): Long? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        parseWeiboDateMillis(raw)
    }.getOrNull() ?: raw.toLongOrNull()
}

private fun showDayHeader(message: ChatMessage, older: ChatMessage?): Boolean {
    val current = parseTime(message.createdAt) ?: return false
    val previous = older?.let { parseTime(it.createdAt) } ?: return true
    return epochYear(current) != epochYear(previous) || epochDayOfYear(current) != epochDayOfYear(previous)
}

private fun chatDayLabel(raw: String?): String {
    val millis = parseTime(raw) ?: return ""
    val nowMs = currentTimeMillis()
    val nowYear = epochYear(nowMs)
    val nowDay = epochDayOfYear(nowMs)
    val msgYear = epochYear(millis)
    val msgDay = epochDayOfYear(millis)
    return when {
        msgYear == nowYear && msgDay == nowDay -> "今天"
        msgYear == nowYear && nowDay - msgDay == 1 -> "昨天"
        msgYear == nowYear -> formatEpochMillis(millis, "M月d日")
        else -> formatEpochMillis(millis, "yyyy年M月d日")
    }
}

private fun chatBubbleClock(raw: String?): String {
    val millis = parseTime(raw) ?: return ""
    return formatEpochMillis(millis, "HH:mm")
}

// 与微博官方 WebIM 服务端限制一致（超过 3 分钟返回「只能撤销三分钟之内的消息」）。
internal const val ChatRecallWindowMillis = 3L * 60L * 1000L

internal fun canRecallChatMessage(
    message: ChatMessage,
    currentUid: String,
    nowMs: Long = currentTimeMillis(),
    parseTimeMillis: (String?) -> Long? = ::parseTime,
): Boolean {
    if (currentUid.isBlank() || message.senderId != currentUid) return false
    if (message.pending || message.failed || message.isRecalled || message.isCenteredNotice) return false
    if (message.id.isBlank() || message.id.startsWith("local-")) return false
    val rawMillis = parseTimeMillis(message.createdAt) ?: return false
    val sentAt = if (rawMillis in 1_000_000_000L..9_999_999_999L) rawMillis * 1000L else rawMillis
    return nowMs - sentAt <= ChatRecallWindowMillis
}

internal fun recallablePlainText(
    message: ChatMessage,
    plainText: String,
    hasResolvedImage: Boolean = false,
): String? {
    if (hasResolvedImage || message.isImage || message.isVideo || message.collectionPid.isNotBlank()) return null
    if (message.mediaType != 0) return null
    return plainText.trim().takeIf { it.isNotEmpty() }
}

internal fun buildRecalledChatMessage(
    message: ChatMessage,
    recallText: String = "你撤回了一条消息",
): ChatMessage = message.copy(
    text = recallText.trim().removeSuffix("。").ifBlank { "你撤回了一条消息" },
    mediaType = 0,
    imageUrl = "",
    thumbUrl = "",
    width = 0,
    height = 0,
    pending = false,
    failed = false,
    quoteId = "",
    quoteSender = "",
    quoteText = "",
    quoteSource = null,
    reactions = emptyList(),
    isRecalled = true,
    isMentioned = false,
    groupNotice = "",
    videoUrl = "",
    videoFid = "",
    videoCover = "",
    collectionPid = "",
    linkCards = emptyList(),
)

/** 仅在当前会话内存中保留撤回前的纯文本，不落盘；回填或离开会话时清理。 */
internal class ChatRecallDraftCache(
    private val backing: MutableMap<String, String> = mutableMapOf(),
) {
    fun record(messageId: String, text: String?) {
        val id = messageId.trim()
        val content = text?.trim().orEmpty()
        if (id.isNotEmpty() && content.isNotEmpty()) {
            backing[id] = content
        }
    }

    fun get(messageId: String): String? = backing[messageId.trim()]

    fun consume(messageId: String): String? = backing.remove(messageId.trim())

    fun clear() {
        backing.clear()
    }
}

private const val GroupMemberFallbackName = "群成员"

internal fun normalizeChatMentionName(rawName: String): String {
    var cleaned = rawName.replace("\r", "").replace("\n", "").trim()
    while (cleaned.startsWith('@')) {
        cleaned = cleaned.removePrefix("@").trimStart()
    }
    return cleaned.trim()
}

internal fun resolveGroupMentionName(rawName: String?): String? =
    rawName
        ?.let(::normalizeChatMentionName)
        ?.takeIf { it.isNotEmpty() && it != GroupMemberFallbackName }

internal fun insertChatMention(draft: TextFieldValue, rawName: String): TextFieldValue {
    val mentionName = normalizeChatMentionName(rawName)
    if (mentionName.isEmpty()) return draft
    val current = draft.text
    val start = draft.selection.min.coerceIn(0, current.length)
    val end = draft.selection.max.coerceIn(start, current.length)
    val before = current.substring(0, start)
    val after = current.substring(end)
    val leadingSpace = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
    val core = "$leadingSpace@$mentionName"
    val reusesTrailingSpace = after.startsWith(' ')
    val trailingSpace = if (reusesTrailingSpace) "" else " "
    val next = before + core + trailingSpace + after
    val cursor = (before.length + core.length + 1).coerceIn(0, next.length)
    return TextFieldValue(next, TextRange(cursor))
}
