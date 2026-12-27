package com.cobo.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.cobo.app.data.AnywhereButtonTarget
import com.cobo.app.data.AnywhereContext
import com.cobo.app.data.AnywhereEngine
import com.cobo.app.data.Api
import com.cobo.app.data.CacheStore
import com.cobo.app.data.ChatMessage
import com.cobo.app.data.CommentButtonAction
import com.cobo.app.data.ContentFilters
import com.cobo.app.data.DetectedWeiboLink
import com.cobo.app.data.FanGroup
import com.cobo.app.data.FeedSnapshotStore
import com.cobo.app.data.FollowTags
import com.cobo.app.data.GroupDetailInfo
import com.cobo.app.data.IncomingShare
import com.cobo.app.data.NotificationCacheStore
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.ReadLater
import com.cobo.app.data.RecommendSeenStore
import com.cobo.app.data.Repo
import com.cobo.app.data.Settings
import com.cobo.app.data.Status
import com.cobo.app.data.Store
import com.cobo.app.data.UnreadCenter
import com.cobo.app.data.UpdateInfo
import com.cobo.app.data.Updater
import com.cobo.app.data.User
import com.cobo.app.data.UserRemarks
import com.cobo.app.data.WeiboEmojiBitmaps
import com.cobo.app.data.DEFAULT_FALLBACK_RISK_VERIFY_HINT
import com.cobo.app.data.FALLBACK_RISK_VERIFY_URL
import com.cobo.app.data.resolveListCommentButtonAction
import com.cobo.app.data.resolveRiskVerifyTarget
import com.cobo.app.mcp.McpService
import com.cobo.app.platform.PlatformContext
import com.cobo.app.platform.PlatformHttp
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.ioDispatcher
import com.cobo.app.platform.platformSystemBarsApplier
import com.cobo.app.ui.CoboRoot
import com.cobo.app.ui.CoboTheme
import com.cobo.app.ui.isDarkTheme
import io.github.suqi8.coui.kmp.utils.CouiSystemBarsEffect
import io.github.suqi8.coui.kmp.utils.CouiSystemBarsHost
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.launch

enum class FeedTopAction {
    ToggleTopOrReturn,
    RefreshFromTab,
    LegacyDoubleTap,
    RefreshFromAccessory,
}

data class RiskVerifyRequest(
    val id: Long,
    val url: String,
    val title: String = "安全验证",
    val message: String = "",
    val actionLabel: String = "操作",
    val isFallbackUrl: Boolean = false,
    val onCompleted: (() -> Unit)? = null,
)

@Composable
fun CoboAppRoot() {
    App.ensureInitialized()
    CoboTheme {
        val dark = isDarkTheme()
        val applier = remember { platformSystemBarsApplier() }
        CouiSystemBarsHost(applier = applier) {
            CouiSystemBarsEffect(
                darkStatusBarIcons = !dark,
                darkNavigationBarIcons = !dark,
                statusBarVisible = true,
                navigationBarVisible = true,
            )
            CoboRoot()
        }
    }
}

object App {
    var context: PlatformContext = PlatformContext()
        private set
    lateinit var store: Store
        private set
    lateinit var repo: Repo
        private set
    lateinit var settings: Settings
        private set
    lateinit var cache: CacheStore
        private set
    lateinit var snapshots: FeedSnapshotStore
        private set
    lateinit var notificationCache: NotificationCacheStore
        private set
    lateinit var recommendSeen: RecommendSeenStore
        private set
    lateinit var unread: UnreadCenter
        private set
    lateinit var mcpService: McpService
        private set

    fun isRepoReady(): Boolean = ::repo.isInitialized

    fun isMcpReady(): Boolean = ::mcpService.isInitialized

    fun isSettingsReady(): Boolean = ::settings.isInitialized

    fun isRecommendSeenReady(): Boolean = ::recommendSeen.isInitialized

    fun isNotificationCacheReady(): Boolean = ::notificationCache.isInitialized

    fun isUnreadReady(): Boolean = ::unread.isInitialized

    var sessionVersion by mutableIntStateOf(0)
        private set

    fun notifySessionChanged() {
        sessionVersion++
        if (isUnreadReady()) {
            unread.hydrateCurrentAccount()
        }
        if (isNotificationCacheReady() && isRepoReady()) {
            notificationCache.preloadAsync(repo.currentUidOrNull().orEmpty())
        }
    }

    fun imageHeadersForHost(host: String): Map<String, String> {
        val lower = host.lowercase()
        val isWeiboHost = IMAGE_REFERER_HOSTS.any { lower == it || lower.endsWith(".$it") }
        if (!isWeiboHost) return emptyMap()
        val referer = if (lower == "upload.api.weibo.com" || lower == "attachment.api.weibo.com") {
            "https://api.weibo.com/chat/"
        } else {
            "https://weibo.com/"
        }
        return buildMap {
            put("User-Agent", Api.WEB_UA)
            put("Referer", referer)
            if (lower == "weibo.com" || lower.endsWith(".weibo.com")) {
                val cookie = runCatching { repo.desktopCookieOrNull() ?: repo.cookie() }.getOrNull()
                if (!cookie.isNullOrBlank()) put("Cookie", cookie)
            }
        }
    }

    private val IMAGE_REFERER_HOSTS = listOf(
        "sinaimg.cn",
        "sinaimg.com",
        "weibocdn.com",
        "weibo.com",
        "weibo.cn",
    )

    var feedVersion by mutableIntStateOf(0)
        private set

    var messagesVersion by mutableIntStateOf(0)
        private set

    fun notifyMessagesChanged() {
        messagesVersion++
    }

    var startRoute: String? = null

    var pendingDeepLink by mutableStateOf<String?>(null)
        private set
    var deepLinkVersion by mutableIntStateOf(0)
        private set

    fun enqueueDeepLink(rawUrl: String?) {
        val trimmed = rawUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return
        pendingDeepLink = trimmed
        deepLinkVersion++
    }

    fun consumeDeepLink(): String? {
        val target = pendingDeepLink
        pendingDeepLink = null
        return target
    }

    const val SHORTCUT_TYPE_SETTINGS: String = "com.cobo.app.shortcut.settings"

    /** 待处理的桌面快捷入口打开「设置」请求，由根节点消费后清空。 */
    var pendingOpenSettings by mutableStateOf(false)
        private set
    var openSettingsVersion by mutableIntStateOf(0)
        private set

    fun enqueueOpenSettings() {
        pendingOpenSettings = true
        openSettingsVersion++
    }

    fun consumeOpenSettings(): Boolean {
        if (!pendingOpenSettings) return false
        pendingOpenSettings = false
        return true
    }

    fun handleShortcutAction(type: String?): Boolean = when (type?.trim()) {
        SHORTCUT_TYPE_SETTINGS -> {
            enqueueOpenSettings()
            true
        }
        else -> false
    }

    /** 待处理的系统分享内容（文字/链接/图片），由根节点消费后清空。 */
    var pendingShare by mutableStateOf<IncomingShare?>(null)
        private set
    var shareVersion by mutableIntStateOf(0)
        private set

    fun enqueueShare(share: IncomingShare) {
        if (share.text.isBlank() && share.imageUris.isEmpty()) return
        pendingShare = share
        shareVersion++
    }

    fun consumeShare(): IncomingShare? {
        val target = pendingShare
        pendingShare = null
        return target
    }

    /** 从剪贴板识别到的微博链接提示；同一次剪贴内容只提示一次。 */
    var pendingClipboardLink by mutableStateOf<DetectedWeiboLink?>(null)
        private set
    private var lastHandledClipboardSignature: String? = null

    fun offerClipboardLink(signature: String, link: DetectedWeiboLink) {
        if (signature.isBlank() || signature == lastHandledClipboardSignature) return
        lastHandledClipboardSignature = signature
        pendingClipboardLink = link
    }

    fun dismissClipboardLink() {
        pendingClipboardLink = null
    }

    var checkingUpdate by mutableStateOf(false)
        private set

    var pendingUpdate by mutableStateOf<UpdateInfo?>(null)
        private set

    var previewingUpdate by mutableStateOf(false)
        private set

    fun dismissUpdate() {
        pendingUpdate = null
        previewingUpdate = false
    }

    fun previewUpdate(info: UpdateInfo) {
        previewingUpdate = true
        pendingUpdate = info
    }

    suspend fun checkUpdate(manual: Boolean): UpdateInfo? {
        if (checkingUpdate) {
            if (manual) toast("正在检查更新…")
            return pendingUpdate
        }
        checkingUpdate = true
        try {
            val current = Updater.currentVersion(context)
            val info = Updater.latest(current, includePrerelease = settings.acceptPrerelease)
            settings.applyUpdateCheckedAt(currentTimeMillis())
            if (info == null) {
                pendingUpdate = null
                if (manual) toast("已是最新版本 $current")
                return null
            }
            if (!manual && info.version == settings.skippedUpdate) return info
            pendingUpdate = info
            return info
        } catch (t: Throwable) {
            if (manual) toast(t.message ?: "检查更新失败")
            return null
        } finally {
            checkingUpdate = false
        }
    }

    val feedRefreshEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val feedTopEvents = MutableSharedFlow<FeedTopAction>(extraBufferCapacity = 1)
    val messagesTopEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private var pendingMessagesNotificationTab: NotificationTab? = null
    val messagesNotificationTabEvents = MutableSharedFlow<NotificationTab>(extraBufferCapacity = 1)
    private var pendingSpecialFeed: Boolean = false
    val specialFeedEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val detailRefreshEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val detailPostedCommentEvents = MutableSharedFlow<Pair<String, com.cobo.app.data.Comment>>(extraBufferCapacity = 4)
    val detailComposerEvents = MutableSharedFlow<Pair<String, Boolean>>(extraBufferCapacity = 4)
    val followEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val followGroupPromptEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val profileUpdatedEvents = MutableSharedFlow<User>(extraBufferCapacity = 4)
    var profileRenameVersion by mutableIntStateOf(0)
        private set

    fun isReverseBrowseEnabled(): Boolean = this::settings.isInitialized && settings.reverseBrowse

    fun notifyFollowChanged() {
        followEvents.tryEmit(Unit)
    }

    fun maybePromptFollowGroup(uid: String) {
        val targetUid = uid.trim()
        if (targetUid.isEmpty() || !isRepoReady() || !isSettingsReady()) return
        if (repo.guest || !settings.autoPromptFollowGroup) return
        followGroupPromptEvents.tryEmit(targetUid)
    }

    fun notifyProfileUpdated(user: User) {
        profileUpdatedEvents.tryEmit(user)
    }

    fun notifyProfileRenameUpdated() {
        profileRenameVersion++
    }

    fun notifyPublished() {
        feedVersion++
    }

    fun requestFeedRefresh() {
        feedRefreshEvents.tryEmit(Unit)
    }

    fun requestFeedTop(action: FeedTopAction = FeedTopAction.LegacyDoubleTap) {
        feedTopEvents.tryEmit(action)
    }

    fun requestMessagesTop() {
        messagesTopEvents.tryEmit(Unit)
    }

    fun requestMessagesNotificationTab(tab: NotificationTab) {
        pendingMessagesNotificationTab = tab
        messagesNotificationTabEvents.tryEmit(tab)
    }

    fun consumePendingMessagesNotificationTab(): NotificationTab? =
        pendingMessagesNotificationTab?.also { pendingMessagesNotificationTab = null }

    fun requestSpecialFeed() {
        pendingSpecialFeed = true
        specialFeedEvents.tryEmit(Unit)
    }

    fun consumePendingSpecialFeed(): Boolean {
        val pending = pendingSpecialFeed
        pendingSpecialFeed = false
        return pending
    }

    fun requestDetailRefresh(statusId: String) {
        if (statusId.isNotBlank()) detailRefreshEvents.tryEmit(statusId)
    }

    fun notifyDetailCommentPosted(statusId: String, comment: com.cobo.app.data.Comment) {
        if (statusId.isNotBlank()) detailPostedCommentEvents.tryEmit(statusId to comment)
    }

    fun requestDetailComposer(statusId: String, isRepost: Boolean) {
        if (statusId.isNotBlank()) detailComposerEvents.tryEmit(statusId to isRepost)
    }

    val toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)

    fun toast(message: String) {
        val text = message.trim()
        if (text.isEmpty()) return
        toastEvents.tryEmit(text)
    }

    val labUnlocked: Boolean
        get() = settings.labUnlocked

    fun unlockLab() {
        if (settings.labUnlocked) {
            toast("实验室已开启，可在「我」和「设置」中进入")
            return
        }
        settings.applyLabUnlocked(true)
        toast("已解锁实验室，可在「我」和「设置」中进入")
    }

    var pendingLikeConfirm by mutableStateOf<CompletableDeferred<Boolean>?>(null)
        private set

    var pendingRiskVerify by mutableStateOf<RiskVerifyRequest?>(null)
        private set

    var pendingFanGroupJoin by mutableStateOf<FanGroup?>(null)
        private set

    fun requestFanGroupJoin(gid: String, name: String = "") {
        val cleanGid = gid.trim()
        if (cleanGid.isBlank()) return
        if (repo.guest || !repo.hasSession()) {
            toast("登录后可查看或加入微博群")
            return
        }
        pendingFanGroupJoin = FanGroup(id = cleanGid, name = name.trim())
    }

    fun dismissFanGroupJoin() {
        pendingFanGroupJoin = null
    }

    private val groupDetailCache = mutableMapOf<String, GroupDetailInfo>()
    private val groupMessagesCache = mutableMapOf<String, Pair<List<ChatMessage>, Map<String, User>>>()
    var pendingChatJump by mutableStateOf<Pair<String, String>?>(null)
        private set

    fun cacheGroupDetail(gid: String, info: GroupDetailInfo) {
        if (gid.isNotBlank()) groupDetailCache[gid] = info
    }

    fun cachedGroupDetail(gid: String): GroupDetailInfo? =
        if (gid.isBlank()) null else groupDetailCache[gid]

    fun cacheGroupMessages(gid: String, messages: List<ChatMessage>, users: Map<String, User>) {
        if (gid.isBlank()) return
        groupMessagesCache[gid] = messages.take(300) to users.toMap()
    }

    fun cachedGroupMessages(gid: String): Pair<List<ChatMessage>, Map<String, User>>? =
        if (gid.isBlank()) null else groupMessagesCache[gid]

    fun requestChatJump(gid: String, messageId: String) {
        if (gid.isBlank() || messageId.isBlank()) return
        pendingChatJump = gid to messageId
    }

    fun consumeChatJump(gid: String): String? {
        val current = pendingChatJump ?: return null
        if (current.first != gid) return null
        pendingChatJump = null
        return current.second
    }

    private var riskVerifySeq: Long = 0L

    /**
     * 若 [error] 需要用户完成微博风控/身份验证，则弹出可见验证窗口并返回 `true`。
     * 纯频率冷却错误（如 20016 / 25921 / 100005 / 无验证地址的 HTTP 429）不会触发弹窗。
     */
    fun requestRiskVerify(
        error: Throwable,
        actionLabel: String = "操作",
        fallbackUrl: String = FALLBACK_RISK_VERIFY_URL,
        fallbackHint: String = DEFAULT_FALLBACK_RISK_VERIFY_HINT,
        onCompleted: (() -> Unit)? = null,
    ): Boolean {
        val target = resolveRiskVerifyTarget(
            error = error,
            fallbackUrl = fallbackUrl,
            fallbackHint = fallbackHint,
        ) ?: return false
        if (pendingRiskVerify != null) return true
        val req = RiskVerifyRequest(
            id = ++riskVerifySeq,
            url = target.url,
            title = if (target.isFallbackUrl) "账号安全验证" else "安全验证",
            message = target.message,
            actionLabel = actionLabel,
            isFallbackUrl = target.isFallbackUrl,
            onCompleted = onCompleted,
        )
        pendingRiskVerify = req
        toast("需要完成安全验证后才能继续$actionLabel")
        return true
    }

    fun dismissRiskVerify(completed: Boolean = false) {
        val current = pendingRiskVerify ?: return
        pendingRiskVerify = null
        if (completed) {
            current.onCompleted?.invoke()
        }
    }

    var likeCooldownUntilMs by mutableLongStateOf(0L)
        private set

    var likeCooldownRemainingSec by mutableIntStateOf(0)
        private set

    fun updateLikeCooldown(untilMs: Long, remainingSec: Int) {
        likeCooldownUntilMs = untilMs
        likeCooldownRemainingSec = remainingSec.coerceAtLeast(0)
    }

    fun syncLikeCooldownRemainingSec(remainingSec: Int) {
        likeCooldownRemainingSec = remainingSec.coerceAtLeast(0)
    }

    fun clearLikeCooldown() {
        likeCooldownUntilMs = 0L
        likeCooldownRemainingSec = 0
    }

    suspend fun confirmLike(cancelLike: Boolean): Boolean {
        if (!settings.confirmLike || cancelLike) return true
        val gate = CompletableDeferred<Boolean>()
        pendingLikeConfirm?.complete(false)
        pendingLikeConfirm = gate
        return try {
            gate.await()
        } finally {
            if (pendingLikeConfirm === gate) pendingLikeConfirm = null
        }
    }

    data class QuickCommentRequest(
        val status: Status,
        val token: Long,
    )

    private var quickCommentSeq: Long = 0L
    var pendingQuickComment by mutableStateOf<QuickCommentRequest?>(null)
        private set

    fun maybeOpenQuickCommentComposer(status: Status, readOnly: Boolean = false): Boolean {
        if (!isSettingsReady() || !isRepoReady()) return false
        val action = resolveListCommentButtonAction(
            directOpenComposer = settings.commentButtonOpensComposer,
            readOnly = readOnly,
            isGuest = repo.guest,
            statusId = status.id,
            isDeleted = repo.isDeleted(status.id),
        )
        if (action != CommentButtonAction.OpenComposer) return false
        pendingQuickComment = QuickCommentRequest(
            status = status,
            token = ++quickCommentSeq,
        )
        AnywhereEngine.onButtonClick(
            AnywhereButtonTarget.CommentStatus,
            AnywhereContext(status = status, uid = status.user?.id, userName = status.user?.name),
        )
        return true
    }

    fun dismissQuickCommentComposer(token: Long? = null) {
        val current = pendingQuickComment ?: return
        if (token == null || current.token == token) {
            pendingQuickComment = null
        }
    }

    fun answerLikeConfirm(confirmed: Boolean) {
        pendingLikeConfirm?.complete(confirmed)
    }

    suspend fun toggleStatusLike(status: Status): Status? {
        if (status.id.isBlank() || repo.isLikeInFlight(status.id)) return null
        if (!confirmLike(status.liked)) return null
        if (repo.isLikeInFlight(status.id)) return null
        return try {
            repo.like(status.id, status.liked)
            val nextLiked = !status.liked
            val nextAttitudes = (status.attitudes + if (status.liked) -1 else 1).coerceAtLeast(0)
            repo.recordStatusLike(status.id, nextLiked, nextAttitudes)
            val updated = status.copy(liked = nextLiked, attitudes = nextAttitudes)
            AnywhereEngine.onButtonClick(
                AnywhereButtonTarget.LikeStatus,
                AnywhereContext(status = updated, uid = updated.user?.id, userName = updated.user?.name),
            )
            updated
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            if (!requestRiskVerify(t, "点赞")) {
                toast(t.message ?: "操作失败")
            }
            null
        }
    }

    fun ensureInitialized() {
        if (this::store.isInitialized) return
        init(PlatformContext())
    }

    fun init(context: PlatformContext) {
        if (this::store.isInitialized) return
        this.context = context
        store = Store(this.context)
        FollowTags.attach(store)
        ContentFilters.attach(store)
        UserRemarks.attach(store)
        ReadLater.attach(store)
        cache = CacheStore(this.context)
        snapshots = FeedSnapshotStore(this.context)
        notificationCache = NotificationCacheStore(this.context)
        recommendSeen = RecommendSeenStore(this.context)
        repo = Repo(this.context, store)
        unread = UnreadCenter(store, repo)
        unread.hydrateCurrentAccount()
        notificationCache.preloadAsync(repo.currentUidOrNull().orEmpty())
        settings = Settings(this.context)
        mcpService = McpService()
        WeiboEmojiBitmaps.attach(this.context)
        PlatformHttp.installCoilImageLoader { host -> imageHeadersForHost(host) }
        CoroutineScope(SupervisorJob() + ioDispatcher).launch {
            runCatching { mcpService.restore() }
            runCatching { store.history() }
            runCatching { store.preloadChatSeen() }
            runCatching { repo.emotions() }
        }
    }
}
