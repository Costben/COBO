package com.cobo.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.cancelSystemNotification
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.ioDispatcher
import com.cobo.app.platform.logDebug
import com.cobo.app.platform.logWarn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class UnreadState(
    val comment: Int = 0,
    val mentionStatus: Int = 0,
    val mentionComment: Int = 0,
    val attitude: Int = 0,
    val dmSingle: Int = 0,
    val follower: Int = 0,
    val msgBox: Int = 0,
    val statusHome: Int = 0,
    val updatedAtMs: Long = 0L,
) {
    val notificationTotal: Int
        get() = (comment + mentionStatus + mentionComment + attitude).coerceAtLeast(0)

    val messagesBadgeTotal: Int
        get() = (notificationTotal + dmSingle).coerceAtLeast(0)

    fun countFor(tab: NotificationTab): Int = when (tab) {
        NotificationTab.AtWeibo -> mentionStatus
        NotificationTab.AtComment -> mentionComment
        NotificationTab.Comment -> comment
        NotificationTab.SentComment -> 0
        NotificationTab.Like -> attitude
        NotificationTab.DirectMessage -> dmSingle
    }.coerceAtLeast(0)

    /** 底栏消息角标被点击时，优先打开当前有未读数的分类。 */
    fun firstUnreadTab(): NotificationTab? = listOf(
        NotificationTab.AtWeibo,
        NotificationTab.AtComment,
        NotificationTab.Comment,
        NotificationTab.Like,
        NotificationTab.DirectMessage,
    ).firstOrNull { countFor(it) > 0 }

    fun clearing(tab: NotificationTab): UnreadState = when (tab) {
        NotificationTab.AtWeibo -> copy(mentionStatus = 0)
        NotificationTab.AtComment -> copy(mentionComment = 0)
        NotificationTab.Comment -> copy(comment = 0)
        NotificationTab.SentComment -> this
        NotificationTab.Like -> copy(attitude = 0)
        NotificationTab.DirectMessage -> copy(dmSingle = 0)
    }

    fun toJson(): JSONObject = JSONObject()
        .put("comment", comment)
        .put("mentionStatus", mentionStatus)
        .put("mentionComment", mentionComment)
        .put("attitude", attitude)
        .put("dmSingle", dmSingle)
        .put("follower", follower)
        .put("msgBox", msgBox)
        .put("statusHome", statusHome)
        .put("updatedAtMs", updatedAtMs)

    companion object {
        fun fromJson(o: JSONObject?): UnreadState? {
            if (o == null) return null
            return UnreadState(
                comment = o.optInt("comment", 0).coerceAtLeast(0),
                mentionStatus = o.optInt("mentionStatus", 0).coerceAtLeast(0),
                mentionComment = o.optInt("mentionComment", 0).coerceAtLeast(0),
                attitude = o.optInt("attitude", 0).coerceAtLeast(0),
                dmSingle = o.optInt("dmSingle", 0).coerceAtLeast(0),
                follower = o.optInt("follower", 0).coerceAtLeast(0),
                msgBox = o.optInt("msgBox", 0).coerceAtLeast(0),
                statusHome = o.optInt("statusHome", 0).coerceAtLeast(0),
                updatedAtMs = o.optLong("updatedAtMs", 0L),
            )
        }
    }
}

enum class UnreadNotifyKind {
    Comment,
    MentionStatus,
    MentionComment,
    Like,
    Dm,
}

data class UnreadNotificationToggle(
    val comment: Boolean = true,
    val mention: Boolean = true,
    val like: Boolean = true,
    val dm: Boolean = true,
)

data class UnreadNotificationAlert(
    val kind: UnreadNotifyKind,
    val newCount: Int,
    val delta: Int,
)

/**
 * 解析微博 `remind/unread_count` 返回：
 * - `comment`：遵循 Share / See 口径，优先取 `(all_cmt - common_cmt).coerceAtLeast(0)`，避免公共评论计入红点；
 * - 兼容桌面端可能套一层 `data` 的返回结构。
 */
fun parseUnreadState(root: JSONObject, nowMs: Long = currentTimeMillis()): UnreadState {
    val payload = root.optJSONObject("data") ?: root
    val allCmt = if (payload.has("all_cmt")) payload.int("all_cmt", 0) else -1
    val commonCmt = payload.int("common_cmt", 0).coerceAtLeast(0)
    val cmtFallback = payload.int("cmt", 0).coerceAtLeast(0)
    val commentCount = if (allCmt >= 0) {
        (allCmt - commonCmt).coerceAtLeast(0)
    } else {
        cmtFallback
    }
    val dmCount = if (payload.has("dm_single")) {
        payload.int("dm_single", 0)
    } else {
        payload.int("dm", 0)
    }.coerceAtLeast(0)

    return UnreadState(
        comment = commentCount,
        mentionStatus = payload.int("mention_status", 0).coerceAtLeast(0),
        mentionComment = payload.int("mention_cmt", 0).coerceAtLeast(0),
        attitude = payload.int("attitude", 0).coerceAtLeast(0),
        dmSingle = dmCount,
        follower = payload.int("follower", 0).coerceAtLeast(0),
        msgBox = payload.int("msgbox", 0).coerceAtLeast(0),
        statusHome = payload.int("status_home", payload.int("status", 0)).coerceAtLeast(0),
        updatedAtMs = nowMs,
    )
}

fun unreadClearTypeFor(tab: NotificationTab): String? = when (tab) {
    NotificationTab.AtWeibo -> "mention_status"
    NotificationTab.AtComment -> "mention_cmt"
    NotificationTab.Comment -> "cmt"
    NotificationTab.SentComment -> null
    NotificationTab.Like -> "attitude"
    NotificationTab.DirectMessage -> "dm"
}

/**
 * 对比上次快照与最新未读数，仅输出「计数真实增长」的提醒项。
 * 若尚未建立基线（`previous == null` 且未开启 `notifyOnMissingBaseline`），只落基线不刷屏弹历史旧提醒。
 */
fun computeUnreadNotificationAlerts(
    previous: UnreadState?,
    current: UnreadState,
    toggle: UnreadNotificationToggle,
    notifyOnMissingBaseline: Boolean = false,
): List<UnreadNotificationAlert> {
    if (previous == null && !notifyOnMissingBaseline) return emptyList()
    val prev = previous ?: UnreadState()
    val alerts = ArrayList<UnreadNotificationAlert>(5)
    fun check(kind: UnreadNotifyKind, enabled: Boolean, newValue: Int, oldValue: Int) {
        if (!enabled || newValue <= 0) return
        val delta = newValue - oldValue
        if (delta > 0) {
            alerts.add(UnreadNotificationAlert(kind = kind, newCount = newValue, delta = delta))
        }
    }
    check(UnreadNotifyKind.Comment, toggle.comment, current.comment, prev.comment)
    check(UnreadNotifyKind.MentionStatus, toggle.mention, current.mentionStatus, prev.mentionStatus)
    check(UnreadNotifyKind.MentionComment, toggle.mention, current.mentionComment, prev.mentionComment)
    check(UnreadNotifyKind.Like, toggle.like, current.attitude, prev.attitude)
    check(UnreadNotifyKind.Dm, toggle.dm, current.dmSingle, prev.dmSingle)
    return alerts
}

private const val UNREAD_REFRESH_COOLDOWN_MS = 10_000L

class UnreadCenter(
    private val store: Store,
    private val repo: Repo,
) {
    var state by mutableStateOf(UnreadState())
        private set

    private val mutex = Mutex()
    private val clearScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    fun hydrateCurrentAccount() {
        val uid = repo.currentUidOrNull().orEmpty()
        if (uid.isBlank() || repo.guest) {
            state = UnreadState()
            return
        }
        state = store.unreadBaseline(uid) ?: UnreadState()
    }

    fun resetForAccountSwitch() {
        state = UnreadState()
    }

    suspend fun refresh(force: Boolean = false): UnreadState? = mutex.withLock {
        val uid = repo.currentUidOrNull().orEmpty()
        if (uid.isBlank() || repo.guest || !repo.hasSession()) {
            logDebug("CoboUnread", "UnreadCenter.refresh skipped: guest=${repo.guest} hasSession=${repo.hasSession()}")
            state = UnreadState()
            return@withLock null
        }
        val now = currentTimeMillis()
        if (!force && state.updatedAtMs > 0L && now - state.updatedAtMs < UNREAD_REFRESH_COOLDOWN_MS) {
            return@withLock state
        }
        val latest = try {
            repo.unreadCount()
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            logWarn("CoboUnread", "UnreadCenter.refresh failed force=$force err=${t::class.simpleName}:${t.message}", t)
            return@withLock null
        }
        state = latest
        logDebug("CoboUnread", "UnreadCenter.refresh ok force=$force latest=$latest")
        // 只把基线维持在当前已知状态；后台通知增量快照由后台同步统一对比并推进，
        // 但若用户已经在前台看到未读或清零，则同步收紧后台已通知基线，避免看过了还弹旧通知。
        val lastNotified = store.unreadNotifiedSnapshot(uid)
        if (lastNotified == null) {
            store.saveUnreadNotifiedSnapshot(uid, latest)
        } else {
            val tightened = UnreadState(
                comment = minOf(lastNotified.comment, latest.comment),
                mentionStatus = minOf(lastNotified.mentionStatus, latest.mentionStatus),
                mentionComment = minOf(lastNotified.mentionComment, latest.mentionComment),
                attitude = minOf(lastNotified.attitude, latest.attitude),
                dmSingle = minOf(lastNotified.dmSingle, latest.dmSingle),
                follower = minOf(lastNotified.follower, latest.follower),
                msgBox = minOf(lastNotified.msgBox, latest.msgBox),
                statusHome = latest.statusHome,
                updatedAtMs = latest.updatedAtMs,
            )
            if (tightened != lastNotified) {
                store.saveUnreadNotifiedSnapshot(uid, tightened)
            }
        }
        store.saveUnreadBaseline(uid, latest)
        return@withLock latest
    }

    fun markTabRead(tab: NotificationTab, clearRemote: Boolean = true) {
        val uid = repo.currentUidOrNull().orEmpty()
        if (uid.isBlank() || repo.guest || !repo.hasSession()) return
        val currentCount = state.countFor(tab)
        val updated = state.clearing(tab).copy(updatedAtMs = currentTimeMillis())
        state = updated
        store.saveUnreadBaseline(uid, updated)
        store.unreadNotifiedSnapshot(uid)?.let { snap ->
            store.saveUnreadNotifiedSnapshot(uid, snap.clearing(tab))
        }
        cancelSystemNotification(if (tab == NotificationTab.DirectMessage) "dm" else "tab_${tab.name}")
        val remoteType = unreadClearTypeFor(tab)
        if (clearRemote && remoteType != null && currentCount > 0) {
            clearScope.launch {
                runCatching { repo.clearUnread(remoteType) }
            }
        }
    }

    fun markDmReadIfNeeded() {
        val uid = repo.currentUidOrNull().orEmpty()
        if (uid.isBlank() || repo.guest || !repo.hasSession()) return
        if (state.dmSingle <= 0) return
        val updated = state.copy(dmSingle = 0, updatedAtMs = currentTimeMillis())
        state = updated
        store.saveUnreadBaseline(uid, updated)
        store.unreadNotifiedSnapshot(uid)?.let { snap ->
            store.saveUnreadNotifiedSnapshot(uid, snap.copy(dmSingle = 0))
        }
        cancelSystemNotification("dm")
        clearScope.launch {
            runCatching { repo.clearUnread("dm") }
        }
    }

    /** 记录从后台 Worker 拿到的最新状态并推进快照，避免主进程仍在缓存旧红点。 */
    fun syncFromBackground(uid: String, latest: UnreadState) {
        if (uid.isBlank()) return
        if (repo.currentUidOrNull() == uid) {
            state = latest
        }
        store.saveUnreadBaseline(uid, latest)
    }
}
