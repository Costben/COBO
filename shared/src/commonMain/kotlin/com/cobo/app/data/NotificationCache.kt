package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.PlatformContext
import com.cobo.app.platform.PlatformFile
import com.cobo.app.platform.appFilesDir
import com.cobo.app.platform.ioDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile

data class NotificationTabSnapshot(
    val statuses: List<Status> = emptyList(),
    val notifications: List<NotificationItem> = emptyList(),
    val nextCursor: String? = null,
    val end: Boolean = false,
)

data class DirectMessageSnapshot(
    val items: List<MessageItem> = emptyList(),
    val nextPage: Int = 2,
    val end: Boolean = false,
)

data class MergedStatusesPage(
    val items: List<Status>,
    val nextCursor: String?,
    val end: Boolean,
)

data class MergedNotificationsPage(
    val items: List<NotificationItem>,
    val nextCursor: String?,
    val end: Boolean,
)

/** C6: 参考 BiliCO MessageCache：内存 + 分账号落盘，再次进入先直接展示缓存再后台静默拉新。 */
class NotificationCacheStore(
    private val root: PlatformFile,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main.immediate,
) {
    constructor(@Suppress("UNUSED_PARAMETER") context: PlatformContext = PlatformContext()) :
        this(appFilesDir().child("notification-cache"))

    private val ioScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val mainScope = CoroutineScope(SupervisorJob() + mainDispatcher)
    private val writeLock = Mutex()
    @Volatile
    private var cacheGeneration = 0L
    @Volatile
    private var lastWriteJob: Job? = null

    private val statusTabs = HashMap<Pair<String, NotificationTab>, NotificationTabSnapshot>()
    private val dmByOwner = HashMap<String, DirectMessageSnapshot>()
    private val attachedOwners = HashSet<String>()
    private val inFlightPreloads = HashMap<String, CompletableDeferred<Unit>>()

    init {
        root.mkdirs()
    }

    fun isAttached(owner: String): Boolean {
        if (owner.isBlank()) return true
        return attachedOwners.contains(owner)
    }

    fun preloadAsync(owner: String) {
        if (owner.isBlank()) return
        mainScope.launch { attachAsync(owner) }
    }

    suspend fun attachAsync(owner: String) {
        if (owner.isBlank()) return
        val existingOrSignal = withContext(mainDispatcher) {
            if (attachedOwners.contains(owner)) return@withContext null to true
            val existing = inFlightPreloads[owner]
            if (existing != null) {
                existing to false
            } else {
                CompletableDeferred<Unit>().also { inFlightPreloads[owner] = it } to true
            }
        }
        val signal = existingOrSignal.first ?: return
        if (!existingOrSignal.second) {
            signal.await()
            return
        }
        try {
            val decoded = withContext(ioDispatcher) { readOwnerFromDisk(owner) }
            withContext(mainDispatcher) {
                decoded.tabs.forEach { (tab, snap) ->
                    val key = owner to tab
                    if (!statusTabs.containsKey(key)) statusTabs[key] = snap
                }
                if (decoded.dm != null && !dmByOwner.containsKey(owner)) {
                    dmByOwner[owner] = decoded.dm
                }
                attachedOwners += owner
                inFlightPreloads.remove(owner)
                signal.complete(Unit)
            }
        } catch (t: Throwable) {
            withContext(mainDispatcher) {
                inFlightPreloads.remove(owner)
                signal.complete(Unit)
            }
            throw t
        }
    }

    internal suspend fun flushWritesForTest() {
        lastWriteJob?.join()
        writeLock.withLock {}
    }

    fun peekTab(owner: String, tab: NotificationTab): NotificationTabSnapshot? {
        if (owner.isBlank() || tab == NotificationTab.DirectMessage) return null
        return statusTabs[owner to tab]
    }

    fun peekMessages(owner: String): DirectMessageSnapshot? {
        if (owner.isBlank()) return null
        return dmByOwner[owner]
    }

    fun putTab(owner: String, tab: NotificationTab, snapshot: NotificationTabSnapshot) {
        if (owner.isBlank() || tab == NotificationTab.DirectMessage) return
        val trimmed = trimTabSnapshot(tab, snapshot)
        statusTabs[owner to tab] = trimmed
        val gen = cacheGeneration
        lastWriteJob = ioScope.launch {
            writeLock.withLock {
                if (gen != cacheGeneration) return@withLock
                runCatching {
                    file(owner, tabKey(tab)).writeTextAtomic(encodeTabSnapshot(tab, trimmed).toString())
                }
            }
        }
    }

    fun putMessages(owner: String, snapshot: DirectMessageSnapshot) {
        if (owner.isBlank()) return
        val trimmed = if (snapshot.items.size > MaxCachedItems) {
            DirectMessageSnapshot(
                items = snapshot.items.take(MaxCachedItems),
                nextPage = 2,
                end = false,
            )
        } else {
            snapshot
        }
        dmByOwner[owner] = trimmed
        val gen = cacheGeneration
        lastWriteJob = ioScope.launch {
            writeLock.withLock {
                if (gen != cacheGeneration) return@withLock
                runCatching {
                    file(owner, DmFileKey).writeTextAtomic(encodeMessagesSnapshot(trimmed).toString())
                }
            }
        }
    }

    fun clear() {
        cacheGeneration++
        statusTabs.clear()
        dmByOwner.clear()
        attachedOwners.clear()
        lastWriteJob = ioScope.launch {
            writeLock.withLock {
                runCatching { root.listFiles().forEach { it.deleteRecursively() } }
            }
        }
    }

    private class DecodedOwnerCache(
        val tabs: Map<NotificationTab, NotificationTabSnapshot>,
        val dm: DirectMessageSnapshot?,
    )

    private fun readOwnerFromDisk(owner: String): DecodedOwnerCache {
        val loadedTabs = HashMap<NotificationTab, NotificationTabSnapshot>()
        NotificationTab.standardTabs.forEach { tab ->
            val file = fileIfExists(owner, tabKey(tab)) ?: return@forEach
            val json = runCatching { JSONObject(file.readTextOrNull().orEmpty()) }.getOrNull() ?: return@forEach
            decodeTabSnapshot(tab, json)?.let { loadedTabs[tab] = it }
        }
        val dm = fileIfExists(owner, DmFileKey)
            ?.let { f -> runCatching { JSONObject(f.readTextOrNull().orEmpty()) }.getOrNull() }
            ?.let(::decodeMessagesSnapshot)
        return DecodedOwnerCache(loadedTabs, dm)
    }

    private fun trimTabSnapshot(tab: NotificationTab, snapshot: NotificationTabSnapshot): NotificationTabSnapshot {
        return if (tab == NotificationTab.AtWeibo) {
            if (snapshot.statuses.size > MaxCachedItems) {
                NotificationTabSnapshot(
                    statuses = snapshot.statuses.take(MaxCachedItems),
                    nextCursor = null,
                    end = false,
                )
            } else {
                snapshot
            }
        } else {
            if (snapshot.notifications.size > MaxCachedItems) {
                NotificationTabSnapshot(
                    notifications = snapshot.notifications.take(MaxCachedItems),
                    nextCursor = null,
                    end = false,
                )
            } else {
                snapshot
            }
        }
    }

    private fun fileIfExists(owner: String, key: String): PlatformFile? {
        val dir = root.child(snapshotOwnerKey(owner))
        if (!dir.exists()) return null
        val candidate = dir.child("$key.json")
        return candidate.takeIf { it.exists() }
    }

    private fun file(owner: String, key: String): PlatformFile {
        val dir = root.child(snapshotOwnerKey(owner)).apply { mkdirs() }
        return dir.child("$key.json")
    }

    private fun tabKey(tab: NotificationTab): String = "tab_${tab.name}"

    private companion object {
        const val FormatVersion = 1
        const val MaxCachedItems = 40
        const val DmFileKey = "tab_DirectMessage"
    }

    private fun encodeTabSnapshot(tab: NotificationTab, snap: NotificationTabSnapshot): JSONObject = JSONObject().apply {
        put("v", FormatVersion)
        put("nextCursor", snap.nextCursor ?: JSONObject.NULL)
        put("end", snap.end)
        if (tab == NotificationTab.AtWeibo) {
            put("statuses", JSONArray().apply { snap.statuses.forEach { put(statusToSnapshot(it)) } })
        } else {
            put("notifications", JSONArray().apply { snap.notifications.forEach { put(notificationToSnapshot(it)) } })
        }
    }

    private fun decodeTabSnapshot(tab: NotificationTab, json: JSONObject): NotificationTabSnapshot? {
        if (json.optInt("v") != FormatVersion) return null
        val nextCursor = json.opt("nextCursor")?.takeIf { it != JSONObject.NULL }?.toString()?.ifBlank { null }
        val end = json.optBoolean("end", false)
        return if (tab == NotificationTab.AtWeibo) {
            val arr = json.optJSONArray("statuses") ?: return null
            val statuses = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    statusFromSnapshot(arr.optJSONObject(i))?.let(::add)
                }
            }
            NotificationTabSnapshot(statuses = statuses, nextCursor = nextCursor, end = end)
        } else {
            val arr = json.optJSONArray("notifications") ?: return null
            val items = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    notificationFromSnapshot(arr.optJSONObject(i))?.let(::add)
                }
            }
            NotificationTabSnapshot(notifications = items, nextCursor = nextCursor, end = end)
        }
    }

    private fun encodeMessagesSnapshot(snap: DirectMessageSnapshot): JSONObject = JSONObject().apply {
        put("v", FormatVersion)
        put("nextPage", snap.nextPage)
        put("end", snap.end)
        put("items", JSONArray().apply { snap.items.forEach { put(messageToSnapshot(it)) } })
    }

    private fun decodeMessagesSnapshot(json: JSONObject): DirectMessageSnapshot? {
        if (json.optInt("v") != FormatVersion) return null
        val arr = json.optJSONArray("items") ?: return null
        val items = buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                messageFromSnapshot(arr.optJSONObject(i))?.let(::add)
            }
        }
        return DirectMessageSnapshot(
            items = items,
            nextPage = json.optInt("nextPage", 2).coerceAtLeast(2),
            end = json.optBoolean("end", false),
        )
    }
}

internal fun mergeNotificationStatuses(
    old: List<Status>,
    oldNextCursor: String?,
    oldEnd: Boolean,
    fresh: List<Status>,
    freshNextCursor: String?,
): MergedStatusesPage {
    val freshIds = fresh.mapTo(HashSet()) { it.id }
    val overlaps = old.any { it.id in freshIds }
    if (old.isEmpty() || !overlaps || old.last().id in freshIds) {
        return MergedStatusesPage(
            items = fresh,
            nextCursor = freshNextCursor,
            end = freshNextCursor == null || fresh.isEmpty(),
        )
    }
    return MergedStatusesPage(
        items = fresh + old.filter { it.id !in freshIds },
        nextCursor = oldNextCursor,
        end = oldEnd,
    )
}

internal fun mergeNotificationItems(
    old: List<NotificationItem>,
    oldNextCursor: String?,
    oldEnd: Boolean,
    fresh: List<NotificationItem>,
    freshNextCursor: String?,
): MergedNotificationsPage {
    val freshIds = fresh.mapTo(HashSet()) { it.id }
    val overlaps = old.any { it.id in freshIds }
    if (old.isEmpty() || !overlaps || old.last().id in freshIds) {
        return MergedNotificationsPage(
            items = fresh,
            nextCursor = freshNextCursor,
            end = freshNextCursor == null || fresh.isEmpty(),
        )
    }
    return MergedNotificationsPage(
        items = fresh + old.filter { it.id !in freshIds },
        nextCursor = oldNextCursor,
        end = oldEnd,
    )
}

private fun notificationToSnapshot(n: NotificationItem): JSONObject = JSONObject().apply {
    put("id", n.id)
    n.user?.let { put("user", userToSnapshot(it)) }
    put("createdAt", n.createdAt)
    put("actionLabel", n.actionLabel)
    put("textHtml", n.textHtml)
    if (n.replyTextHtml.isNotBlank()) put("replyTextHtml", n.replyTextHtml)
    if (n.replyUserName.isNotBlank()) put("replyUserName", n.replyUserName)
    n.targetStatus?.let { put("targetStatus", statusToSnapshot(it)) }
    if (n.commentId.isNotBlank()) put("commentId", n.commentId)
    if (n.rootCommentId.isNotBlank()) put("rootCommentId", n.rootCommentId)
    if (n.likes > 0) put("likes", n.likes)
    if (n.liked) put("liked", true)
}

private fun notificationFromSnapshot(o: JSONObject?): NotificationItem? {
    if (o == null) return null
    val id = o.str("id")
    if (id.isBlank()) return null
    return NotificationItem(
        id = id,
        user = o.optJSONObject("user")?.let(::userFromSnapshot),
        createdAt = o.str("createdAt"),
        actionLabel = o.str("actionLabel"),
        textHtml = o.str("textHtml"),
        replyTextHtml = o.str("replyTextHtml"),
        replyUserName = o.str("replyUserName"),
        targetStatus = o.optJSONObject("targetStatus")?.let(::statusFromSnapshot),
        commentId = o.str("commentId"),
        rootCommentId = o.str("rootCommentId"),
        likes = o.int("likes"),
        liked = o.optBoolean("liked", false),
    )
}

private fun messageToSnapshot(m: MessageItem): JSONObject = JSONObject().apply {
    put("id", m.id)
    put("text", m.text)
    put("createdAt", m.createdAt)
    m.user?.let { put("user", userToSnapshot(it)) }
    if (m.unread > 0) put("unread", m.unread)
    if (m.scheme.isNotBlank()) put("scheme", m.scheme)
    if (m.gid.isNotBlank()) put("gid", m.gid)
    if (m.isTop) put("isTop", true)
    if (m.isMuted) put("isMuted", true)
    if (m.hasMention) put("hasMention", true)
    if (m.memberCount > 0) put("memberCount", m.memberCount)
    if (m.bulletin.isNotBlank()) put("bulletin", m.bulletin)
    if (m.senderName.isNotBlank()) put("senderName", m.senderName)
    if (m.groupNotice.isNotBlank()) put("groupNotice", m.groupNotice)
}

private fun messageFromSnapshot(o: JSONObject?): MessageItem? {
    if (o == null) return null
    return MessageItem(
        id = o.str("id"),
        text = o.str("text"),
        createdAt = o.str("createdAt"),
        user = o.optJSONObject("user")?.let(::userFromSnapshot),
        unread = o.int("unread"),
        scheme = o.str("scheme"),
        gid = o.str("gid"),
        isTop = o.bool("isTop"),
        isMuted = o.bool("isMuted"),
        hasMention = o.bool("hasMention"),
        memberCount = o.int("memberCount"),
        bulletin = o.str("bulletin"),
        senderName = o.str("senderName"),
        groupNotice = o.str("groupNotice"),
    )
}
