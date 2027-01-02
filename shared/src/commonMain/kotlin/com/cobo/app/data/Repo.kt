package com.cobo.app.data

import com.cobo.app.platform.putIfAbsent

import com.cobo.app.platform.PickedMediaRegistry
import com.cobo.app.platform.PlatformContext
import com.cobo.app.platform.PlatformHttp
import com.cobo.app.platform.PlatformUri
import com.cobo.app.platform.SavedChatFile
import com.cobo.app.platform.SynchronizedMap
import com.cobo.app.platform.SynchronizedSet
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.epochMillisOfDate
import com.cobo.app.platform.formatEpochMillis
import com.cobo.app.platform.logDebug
import com.cobo.app.platform.logWarn
import com.cobo.app.platform.md5Hex
import com.cobo.app.platform.parseUrlHost
import com.cobo.app.platform.parseWeiboDateMillis
import com.cobo.app.platform.saveChatFileToDownloads
import com.cobo.app.platform.syncNotificationSchedule
import com.cobo.app.platform.urlDecode
import com.cobo.app.platform.urlEncode
import kotlin.concurrent.Volatile

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.setValue
import com.cobo.app.App
import com.cobo.app.data.FollowTag
import com.cobo.app.data.FollowTags
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject

/** `/api/config` 下发的 st 会过期，过期后写操作一律 403（errno 100006 请求非法）。 */
private const val ST_TTL_MS = 10 * 60 * 1000L

/** 网页会话的心跳间隔：像浏览器一样隔几小时打开一次页面，让服务端重发 SUB。 */
private const val WEB_HEARTBEAT_MS = 6 * 60 * 60 * 1000L

/**
 * 客户端登录的 cookie 多久换一次。参考 Share：6 小时用 `gsid` 换一次新四域 cookie，
 * 远早于 `SUB` 真正过期的时间；就算临时没换成功也有好几天重试窗口。
 */
private const val GSID_TTL_MS = 6 * 60 * 60 * 1000L

/** 续签失败后的最小重试冷却，避免每次列表请求连续打登录接口。 */
private const val CLIENT_REFRESH_COOLDOWN_MS = 60_000L

/** 特别关注名单缓存时间：名单变动不频繁，翻页时不必每页重拉。 */
private const val SPECIAL_UIDS_TTL_MS = 5 * 60 * 1000L

/** 特别关注兜底拉取成员列表时的最大翻页数，避免只取第 1 页漏人也防止异常死循环。 */
private const val SPECIAL_UIDS_MAX_PAGES = 20

/** 特别关注分组的历史固定 gid（仅在 `allGroups` 未返回时作为兜底）。 */
private const val DEFAULT_SPECIAL_GROUP_ID = "4040233714204024"

/** 桌面端 `groupstimeline` 续翻游标前缀，防止与客户端 `groups/timeline` 游标混传。 */
internal const val SPECIAL_DESKTOP_CURSOR_PREFIX = "sg:"

/** 官方微博发现页「热点」流容器与分组标识，以及桌面端 `hottimeline` 续翻游标前缀。 */
internal const val DISCOVER_HOT_CONTAINER_ID = "102803_ctg1_1780_-_ctg1_1780"
internal const val DISCOVER_HOT_GROUP_ID = "1028031780"
internal const val DISCOVER_HOT_DESKTOP_CURSOR_PREFIX = "dh:"

/** 关注分组列表缓存：分组只在网页版改，开一次「更多」菜单不必每次打一遍 weibo.com。 */
private const val GROUP_FEED_PAGE_SIZE = 25
private const val FOLLOW_GROUPS_TTL_MS = 10 * 60 * 1000L

/** `setGroup` 里「未分组」的占位 id：清空分组时也得把它提交回去。 */
private const val UNGROUPED_GID = "0"

/** 分组时间线一页拉多少条，和网页版「我的分组」一致。 */

/** 关注 / 粉丝列表接口固定一页 20 人；粉丝列表按已拉取的条数翻页。 */
private const val RELATION_PAGE_SIZE = 20

/** 特别关注流单次最多回扫多少页关注流、凑够多少条就停。 */
private const val SPECIAL_SCAN_PAGES = 4
private const val SPECIAL_PAGE_SIZE = 12

/** 关注流里扫不到时，最多拼几个特别关注用户的主页时间线兜底。 */
private const val SPECIAL_DIRECT_USERS = 5

/** 一轮拼流最多花多久；到点就用已有结果返回，避免下拉头长时间挂着。 */
private const val SPECIAL_REFRESH_BUDGET_MS = 15_000L

/** 访客身份被拒后多久内不再重领：真要登录的接口也回 -100，不能每次都去领一个新的。 */
private const val VISITOR_RETRY_MS = 60_000L

const val WEIBO_PROFILE_EDIT_URL = "https://weibo.com/set/index"

/** 原生修改头像/背景图受限于当前登录方式或风控时，提示可切到网页版编辑页面。 */
class ProfileWebFallbackException(message: String) : Exception(message)

private const val GUEST_BLOCKED = "纯本地模式看不了这里，登录后可用"
private const val LOGIN_REQUIRED = "纯本地模式不能这样操作，登录后可用"

/** 登录渠道。数字与 Share 账号表里的 `loginType` 对齐：1 网页、4 客户端。 */
const val LOGIN_TYPE_WEB = 1
const val LOGIN_TYPE_CLIENT = 4
private const val MAX_CHAT_VIDEO_BYTES = 100L * 1024L * 1024L
private const val WEBIM_SOURCE = "209678993"

/** 「本地关注」每轮并发拉几个人的主页时间线：并发再高容易被微博限流。 */
private const val TAG_FEED_CONCURRENCY = 5

/** 「本地关注」一页给多少条：多个人合并时按全局时间切，不按人切。 */
private const val TAG_FEED_PAGE_SIZE = 20

/** 为了让页与页之间保持时间序，翻得慢的人最多再补几轮（1 轮首拉 + 1 轮补拉）。 */
private const val TAG_FEED_CATCHUP_ROUNDS = 2

/** 游标里表示「这个人已经翻到底」的记号。 */
private const val TAG_CURSOR_END = ""

/** 「悄悄关注」桌面端与本机合并流的游标前缀，避免跨通道混传。 */
internal const val SECRET_DESKTOP_CURSOR_PREFIX = "qd:"
internal const val SECRET_LOCAL_CURSOR_PREFIX = "ql:"

/** 超九图列表补齐缓存上限与单帖失败冷却时间。 */
private const val FULL_PICS_CACHE_LIMIT = 200
private const val FULL_PICS_FAIL_COOLDOWN_MS = 60_000L

/** [uid] 为空或不在 [accounts] 里时返回 [current]，否则返回那个账号的 cookie。 */
internal fun pickLocalFollowCookie(uid: String, accounts: List<Account>, current: String?): String? {
    if (uid.isBlank()) return current
    return accounts.firstOrNull { it.uid == uid }?.cookie?.takeIf { it.isNotBlank() } ?: current
}

internal fun resolveLocalFollowAccount(
    selectedUid: String,
    currentUid: String?,
    accounts: List<Account>,
): Account? {
    val target = selectedUid.trim()
    if (target.isBlank() || (!currentUid.isNullOrBlank() && target == currentUid.trim())) return null
    return accounts.firstOrNull { it.uid == target && (it.cookie.isNotBlank() || it.gsid.isNotBlank()) }
}

internal data class TagUserCursor(
    val serverCursor: String? = null,
    val emittedOldestId: String? = null,
    val exhausted: Boolean = false,
    val serverExhausted: Boolean = exhausted,
)

internal data class TagFeedPartitionResult(
    val pageItems: List<Status>,
    val remainingByUid: Map<String, List<Status>>,
    val nextCursors: Map<String, TagUserCursor>,
    val hasMore: Boolean,
)

/**
 * 「本地关注」的翻页游标：uid -> 这个人翻到的 since_id，空串表示他已经没有更早的微博。
 * 存成 JSON 是为了让一条流里每个人各记各的进度。
 */
internal fun encodeTagCursor(next: Map<String, String>): String {
    val o = JSONObject()
    next.forEach { (uid, since) -> o.put(uid, since) }
    return o.toString()
}

/** 解析失败或没游标时返回空表，等于所有人从头拉一遍。 */
internal fun parseTagCursor(cursor: String?): Map<String, String> {
    if (cursor.isNullOrBlank()) return emptyMap()
    val o = runCatching { JSONObject(cursor) }.getOrNull() ?: return emptyMap()
    val out = LinkedHashMap<String, String>()
    o.keys().forEach { uid -> out[uid] = o.optString(uid) }
    return out
}

internal fun encodeTagCursorV2(entries: Map<String, TagUserCursor>): String {
    val users = JSONObject()
    entries.forEach { (uid, entry) ->
        val obj = JSONObject()
        if (entry.serverCursor != null) obj.put("c", entry.serverCursor)
        if (entry.emittedOldestId != null) obj.put("o", entry.emittedOldestId)
        obj.put("e", entry.exhausted)
        obj.put("s", entry.serverExhausted)
        users.put(uid, obj)
    }
    return JSONObject()
        .put("__v", 2)
        .put("u", users)
        .toString()
}

internal fun parseTagCursorV2(raw: String?): Map<String, TagUserCursor> {
    if (raw.isNullOrBlank()) return emptyMap()
    val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
    val out = LinkedHashMap<String, TagUserCursor>()
    if (root.optInt("__v", 0) == 2) {
        val users = root.optJSONObject("u") ?: return emptyMap()
        users.keys().forEach { uid ->
            val obj = users.optJSONObject(uid) ?: return@forEach
            val serverCursor = if (obj.has("c") && !obj.isNull("c")) obj.optString("c") else null
            val emittedOldestId = if (obj.has("o") && !obj.isNull("o")) obj.optString("o") else null
            val exhausted = obj.optBoolean("e", false)
            val serverExhausted = if (obj.has("s")) obj.optBoolean("s", exhausted) else exhausted
            out[uid] = TagUserCursor(
                serverCursor = serverCursor,
                emittedOldestId = emittedOldestId,
                exhausted = exhausted,
                serverExhausted = serverExhausted,
            )
        }
        return out
    }
    root.keys().forEach { uid ->
        val value = root.optString(uid)
        out[uid] = if (value == TAG_CURSOR_END) {
            TagUserCursor(exhausted = true, serverExhausted = true)
        } else {
            TagUserCursor(serverCursor = value, emittedOldestId = value, exhausted = false, serverExhausted = false)
        }
    }
    return out
}

internal fun partitionTagFeedPool(
    uids: List<String>,
    poolByUid: Map<String, List<Status>>,
    previousCursors: Map<String, TagUserCursor>,
    serverNextCursorByUid: Map<String, String?>,
    serverExhaustedUids: Set<String>,
    pageSize: Int,
): TagFeedPartitionResult {
    val merged = LinkedHashMap<String, Pair<Status, String>>()
    poolByUid.forEach { (uid, list) ->
        list.forEach { status -> merged.putIfAbsent(status.id, status to uid) }
    }
    val ordered = merged.values.sortedByDescending { it.first.id.toLongOrNull() ?: 0L }
    val page = ordered.take(pageSize.coerceAtLeast(0))
    val emittedIds = page.mapTo(HashSet(page.size)) { it.first.id }
    val emittedOldestByUid = HashMap<String, String>()
    page.forEach { (status, uid) ->
        val prev = emittedOldestByUid[uid]?.toLongOrNull()
        val cur = status.id.toLongOrNull()
        if (prev == null || (cur != null && cur < prev)) {
            emittedOldestByUid[uid] = status.id
        }
    }

    val remainingByUid = LinkedHashMap<String, List<Status>>()
    val nextCursors = LinkedHashMap<String, TagUserCursor>()
    for (uid in uids) {
        val seen = HashSet<String>()
        val remaining = poolByUid[uid]
            .orEmpty()
            .filter { it.id !in emittedIds && seen.add(it.id) }
            .sortedByDescending { it.id.toLongOrNull() ?: 0L }
        if (remaining.isNotEmpty()) {
            remainingByUid[uid] = remaining
        }
        val prevCursor = previousCursors[uid]
        val prevOldestStr = prevCursor?.emittedOldestId
        val prevOldestNum = prevOldestStr?.toLongOrNull()
        val newOldestStr = emittedOldestByUid[uid]
        val newOldestNum = newOldestStr?.toLongOrNull()
        val nextEmittedOldest = when {
            newOldestStr == null -> prevOldestStr
            prevOldestStr == null -> newOldestStr
            newOldestNum != null && prevOldestNum != null ->
                if (newOldestNum < prevOldestNum) newOldestStr else prevOldestStr
            else -> newOldestStr
        }
        val nextServerCursor = if (uid in serverNextCursorByUid) {
            serverNextCursorByUid[uid]
        } else {
            prevCursor?.serverCursor
        }
        val serverExhausted = uid in serverExhaustedUids || prevCursor?.serverExhausted == true || prevCursor?.exhausted == true
        val exhausted = serverExhausted && remaining.isEmpty()
        nextCursors[uid] = TagUserCursor(
            serverCursor = nextServerCursor,
            emittedOldestId = nextEmittedOldest,
            exhausted = exhausted,
            serverExhausted = serverExhausted,
        )
    }
    val hasMore = nextCursors.values.any { !it.exhausted }
    return TagFeedPartitionResult(
        pageItems = page.map { it.first },
        remainingByUid = remainingByUid,
        nextCursors = nextCursors,
        hasMore = hasMore,
    )
}

/** 合并后的第 [size] 条微博的 id，作为这一页的时间切点；条数不够时没有切点。 */
private fun tagFeedCut(fetched: Map<String, List<Status>>, size: Int): Long? =
    fetched.values.asSequence()
        .flatten()
        .mapNotNull { it.id.toLongOrNull() }
        .sortedDescending()
        .elementAtOrNull(size - 1)

/**
 * 网页版分组表：分类下每一项的 `group` 才是分组，`gid` 是分组 id、`title` 是名字。
 *
 * 只认「我的分组」——用户自己在微博里建的分组都在这里，`groupstimeline` 也只认这批 gid。
 * 「默认分组」里是全部关注 / 最新微博 / 原创这些微博内置的固定组（它们的 gid 传给
 * `groupstimeline` 会直接回「列表不存在」），而且都有各自的入口了，不能混进来。
 * 特别关注 / 互相关注 / 悄悄关注 虽然也在分组表里，但首页已各有一个入口，跳过不重复列。
 */
internal fun parseFollowGroups(root: JSONObject?): List<FollowGroup> {
    val categories = root?.optJSONArray("groups") ?: return emptyList()
    val groups = LinkedHashMap<String, FollowGroup>()
    for (i in 0 until categories.length()) {
        val category = categories.optJSONObject(i) ?: continue
        if (category.str("title") != "我的分组") continue
        val items = category.optJSONArray("group") ?: continue
        for (j in 0 until items.length()) {
            val item = items.optJSONObject(j) ?: continue
            val gid = item.str("gid").ifBlank { item.str("id") }
            val title = item.str("title")
            if (gid.isBlank() || title.isBlank()) continue
            if (title == "特别关注" || title == "互相关注" || title == "悄悄关注") continue
            groups.putIfAbsent(gid, FollowGroup(gid, title))
        }
    }
    return groups.values.toList()
}

/** `setGroup` 的 `list_ids` / `origin_list_ids`：空选择落成 `0`（未分组），别传空串。 */
internal fun groupIdsParam(ids: List<String>): String =
    ids.filter { it.isNotBlank() }.joinToString(",").ifBlank { UNGROUPED_GID }

/** 客户端通道 `groups/members_add` / `groups/members_destroy` 表单：参数名必须是单数 `uid`，传 `uids` 会直接报「参数错误」。 */
internal fun effectiveRepostText(text: String, isComment: Boolean): String =
    if (isComment && text.isBlank()) "转发微博" else text

internal fun buildDesktopPublishForm(
    text: String,
    visible: Int = 0,
    picIds: List<String> = emptyList(),
    picMimes: Map<String, String> = emptyMap(),
    listId: String? = null,
    superTopicId: String? = null,
    syncMblog: Boolean = true,
): LinkedHashMap<String, String> {
    val form = LinkedHashMap<String, String>()
    val normalizedTopicId = normalizePublishSuperTopicId(superTopicId)
    form["content"] = text
    if (normalizedTopicId != null) {
        form["visible"] = "0"
        form["page_id"] = normalizedTopicId
        form["topic_id"] = "1022:$normalizedTopicId"
        form["sync_mblog"] = if (syncMblog) "1" else "0"
    } else {
        form["visible"] = visible.toString()
        if (visible == 3 && !listId.isNullOrBlank()) {
            form["list_id"] = listId
        }
    }
    form["share_id"] = ""
    form["media"] = ""
    form["vote"] = ""
    if (picIds.isNotEmpty()) {
        form["need_transcode"] = "1"
        val arr = JSONArray()
        for (pid in picIds) {
            arr.put(
                JSONObject()
                    .put("type", picMimes[pid]?.takeIf { it.isNotBlank() } ?: "image/jpeg")
                    .put("pid", pid),
            )
        }
        form["pic_id"] = arr.toString()
    }
    return form
}

/** C36: 桌面网页版转发（`POST /ajax/statuses/normal_repost`）表单参数。 */
internal fun buildDesktopRepostForm(
    id: String,
    comment: String,
    visible: Int = 0,
    picIds: List<String> = emptyList(),
    listId: String? = null,
    isComment: Boolean = false,
): LinkedHashMap<String, String> {
    val form = LinkedHashMap<String, String>()
    form["id"] = id
    form["comment"] = effectiveRepostText(comment, isComment)
    form["is_repost"] = "0"
    form["comment_ori"] = "0"
    form["is_comment"] = if (isComment) "1" else "0"
    form["visible"] = visible.toString()
    if (visible == 3 && !listId.isNullOrBlank()) {
        form["list_id"] = listId
    }
    if (picIds.isNotEmpty()) {
        form["pic_id"] = picIds.joinToString(",")
    }
    return form
}

internal fun parseDesktopPublishResult(
    root: JSONObject,
    fallback: String = "发布失败",
): JSONObject {
    val code = root.str("code").trim()
    val errno = root.str("errno").ifBlank { root.str("error_code") }.trim()
    val hasExplicitFailure =
        (root.has("ok") && root.optInt("ok", 0) != 1) ||
            (errno.isNotEmpty() && errno != "0") ||
            (code.isNotEmpty() && code != "0" && code != "100000")
    if (hasExplicitFailure) {
        val msg = root.str("msg")
            .ifBlank { root.str("errmsg") }
            .ifBlank { root.str("message", fallback) }
        val resolvedCode = errno.ifBlank { code.takeIf { it.isNotEmpty() && it != "0" && it != "100000" } }
        val verifyUrl = extractVerifyUrlFromJson(root, resolvedCode, msg)
        throw ApiException(msg, resolvedCode, verifyUrl = verifyUrl)
    }
    val data = root.optJSONObject("data")
    val hasCreatedId = data != null && (
        data.str("idstr").isNotBlank() ||
            data.str("mid").isNotBlank() ||
            data.str("id").isNotBlank()
        )
    if (root.optInt("ok", 0) == 1 || code == "100000" || hasCreatedId) {
        return root
    }
    val msg = root.str("msg")
        .ifBlank { root.str("errmsg") }
        .ifBlank { root.str("message", fallback) }
    val verifyUrl = extractVerifyUrlFromJson(root, null, msg)
    throw ApiException(msg, verifyUrl = verifyUrl)
}

internal fun buildDesktopCommentForm(
    id: String,
    comment: String,
    picIds: List<String> = emptyList(),
    alsoRepost: Boolean = false,
): LinkedHashMap<String, String> {
    val form = LinkedHashMap<String, String>()
    form["id"] = id
    form["comment"] = comment
    if (picIds.isNotEmpty()) form["pic_id"] = picIds.joinToString(",")
    form["is_repost"] = if (alsoRepost) "1" else "0"
    form["is_comment"] = "0"
    return form
}

internal fun buildMobileCommentForm(
    id: String,
    mid: String,
    comment: String,
    picIds: List<String> = emptyList(),
    alsoRepost: Boolean = false,
): LinkedHashMap<String, String> {
    val form = LinkedHashMap<String, String>()
    form["id"] = id
    form["mid"] = mid.ifBlank { id }
    form["content"] = comment
    if (picIds.isNotEmpty()) form["picId"] = picIds.joinToString(",")
    // m.weibo.cn 的评论接口使用 dualPost=1 表示同时转发到我的微博。
    if (alsoRepost) form["dualPost"] = "1"
    return form
}

internal fun buildMobileRepostForm(
    id: String,
    mid: String,
    text: String,
    visible: Int = 0,
    picIds: List<String> = emptyList(),
    listId: String? = null,
    isComment: Boolean = false,
): LinkedHashMap<String, String> {
    val form = LinkedHashMap<String, String>()
    form["id"] = id
    form["mid"] = mid.ifBlank { id }
    form["content"] = if ((picIds.isNotEmpty() || isComment) && text.isBlank()) "转发微博" else text
    if (visible != 0) form["visible"] = visible.toString()
    if (visible == 3 && !listId.isNullOrBlank()) form["list_id"] = listId
    if (picIds.isNotEmpty()) form["picId"] = picIds.joinToString(",")
    // m.weibo.cn 的转发接口使用 dualPost=1 表示同时评论当前微博。
    if (isComment) form["dualPost"] = "1"
    return form
}

internal fun clientGroupMemberForm(listId: String, uid: String): Map<String, String> =
    mapOf("list_id" to listId, "uid" to uid)

/** 计算关注分组变更：返回 `(需要加入的 gid, 需要移出的 gid)`，并自动过滤空串与已删除的分组。 */
internal fun diffProfileGroupIds(
    selected: List<String>,
    origin: List<String>,
    deleted: Set<String> = emptySet(),
): Pair<Set<String>, Set<String>> {
    val target = selected.asSequence().filter { it.isNotBlank() && it !in deleted }.toSet()
    val current = origin.asSequence().filter { it.isNotBlank() && it !in deleted }.toSet()
    return (target - current) to (current - target)
}

/**
 * `ajax/profile/getGroupList` 的分组 id 列表。
 *
 * 网页版换过结构：`data` 有时是数组，有时是 `data.lists`；两种都认。
 * `id=0` 是「未分组」占位，不能提交回去。
 */
internal fun parseGroupIds(root: JSONObject?): List<String> {
    val data = root?.opt("data") ?: return emptyList()
    val arr = when (data) {
        is JSONArray -> data
        is JSONObject -> data.optJSONArray("lists") ?: JSONArray()
        else -> JSONArray()
    }
    val ids = LinkedHashSet<String>()
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        val gid = item.str("idstr").ifBlank { item.str("id") }
        if (gid.isNotBlank() && gid != "0") ids.add(gid)
    }
    return ids.toList()
}

/** 网页版「基本资料」(`ajax/profile/detail`) 的白名单解析：字段名换过几轮，缺了就留空。 */
internal fun parseProfileDetail(data: JSONObject?): ProfileDetail {
    if (data == null) return ProfileDetail()
    fun value(key: String): Any? = data.opt(key)?.takeIf { it != JSONObject.NULL }
    fun text(key: String): String = (value(key) as? String)?.trim().orEmpty()
    fun structured(key: String): String = when (val v = value(key)) {
        is String -> v.trim()
        is JSONObject -> v.str("name").ifBlank { v.str("school") }.ifBlank { v.str("title") }
        else -> ""
    }
    val created = when (val v = value("created_at")) {
        is Number -> runCatching {
            formatEpochMillis(v.toLong() * 1000L, "yyyy-MM-dd")
        }.getOrDefault("")
        is String -> v.trim()
        else -> ""
    }
    val labels = buildList {
        val arr = data.optJSONArray("labels") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            val name = when (item) {
                is JSONObject -> item.str("name").ifBlank { item.str("title") }
                is String -> item
                else -> ""
            }
            if (name.isNotBlank()) add(name)
        }
    }
    val credit = data.optJSONObject("sunshine_credit")?.str("level").orEmpty()
        .ifBlank { data.str("sunshine_credit") }
    return ProfileDetail(
        gender = when (text("gender").lowercase()) {
            "m", "male" -> "男"
            "f", "female" -> "女"
            else -> ""
        },
        birthday = text("birthday"),
        location = text("location"),
        ipLocation = text("ip_location"),
        createdAt = created,
        education = structured("education"),
        company = structured("company"),
        credit = credit,
        labels = labels,
        description = text("description"),
    )
}

/** 一个人这一轮拉到的最旧一条的 id。 */
private fun oldestStatusId(items: List<Status>?): Long? =
    items?.mapNotNull { it.id.toLongOrNull() }?.minOrNull()

/**
 * 微博搜索结果的排序。[type] 是微博搜索频道表里给的值：
 * 综合 `type=1`、实时 `type=61`、热门 `type=60`。
 */
enum class SearchSort(val label: String, val type: Int) {
    Comprehensive("综合", 1),
    Latest("最新", 61),
    Hot("最热", 60),
}

/** 话题详情页顶部分类标签，对应微博搜索频道 `100103type=X`。 */
enum class TopicChannel(val label: String, val type: Int) {
    Comprehensive("综合", 1),
    Latest("实时", 61),
    Pictures("图片", 63),
    Videos("视频", 64),
    Following("关注", 62),
    Hot("热门", 60),
}

internal fun shouldFallbackSearchallToCardlist(
    httpCode: Int,
    path: String,
    containerId: String?,
): Boolean {
    if (httpCode != 432 || path != "searchall") return false
    val cid = containerId.orEmpty()
    return cid.startsWith("100103type=1&") ||
        cid.startsWith("100103type=61&") ||
        cid.startsWith("100103type=60&")
}

internal fun buildSearchRequestParams(
    page: Int,
    sinceId: String?,
): Pair<String?, Map<String, String>> {
    val normalizedPage = page.coerceAtLeast(1)
    val cleanCursor = sinceId?.trim()?.takeIf {
        it.isNotBlank() && it != "0" && !it.equals("null", ignoreCase = true)
    }
    val extra = LinkedHashMap<String, String>()
    extra["page_type"] = "searchall"
    return when {
        cleanCursor != null && cleanCursor.startsWith("pg:") -> {
            val cursorPage = cleanCursor.removePrefix("pg:").toIntOrNull()?.takeIf { it > 0 } ?: normalizedPage
            if (cursorPage > 1) extra["page"] = cursorPage.toString()
            null to extra
        }
        cleanCursor != null -> cleanCursor to extra
        else -> {
            if (normalizedPage > 1) extra["page"] = normalizedPage.toString()
            null to extra
        }
    }
}

class Repo(private val context: PlatformContext, private val store: Store) {

    /** 续期要串行：冷启动和并发请求可能同时看到需要续签的 gsid。 */
    private val clientRefreshLock = Mutex()

    @Volatile
    private var lastClientRefreshFailAt: Long = 0L

    @Volatile
    var session: Session? = store.session()
        private set

    @Volatile
    private var cachedConfig: Config? = null

    @Volatile
    private var configCookie: String? = null

    @Volatile
    private var cachedConfigAt: Long = 0L

    /** 访客 cookie：没登录时所有只读请求都带它，见 [get]。 */
    @Volatile
    private var visitorCookie: String? = store.visitorCookie()

    @Volatile
    private var visitorAt: Long = 0L

    @Volatile
    private var clientMessagesNextCursor: String = "0"

    private val relationCursors = SynchronizedMap<String, String>()

    private val uploadedContainerMedia =
        SynchronizedMap<String, ContainerApi.UploadedMedia>()

    private val uploadedPicMimes = SynchronizedMap<String, String>()

    private val visitorLock = Mutex()

    /** 全局本地收藏状态：跨多账号与纯本地模式共用，切号与登出均保留。 */
    val localFavoriteIds = mutableStateMapOf<String, Boolean>().apply {
        store.favorites().forEach { put(it.id, true) }
    }

    var favoritesVersion by mutableIntStateOf(0)
        private set

    /** 本次会话内微博账号云端收藏状态覆盖，供信息流、详情页与收藏页「微博」栏即时同步。 */
    val cloudFavoriteOverrides = mutableStateMapOf<String, Boolean>()

    var cloudFavoritesVersion by mutableIntStateOf(0)
        private set

    fun isCloudFavorited(id: String, fallback: Boolean): Boolean =
        if (id.isBlank()) fallback else cloudFavoriteOverrides[id] ?: fallback

    fun recordCloudFavoriteState(id: String, favorited: Boolean) {
        if (id.isBlank()) return
        cloudFavoriteOverrides[id] = favorited
        cloudFavoritesVersion++
    }

    val deletedStatusIds = mutableStateMapOf<String, Boolean>()
    val deletedCommentIds = mutableStateMapOf<String, Boolean>()

    var deletedVersion by mutableIntStateOf(0)
        private set

    /** 本次会话内已编辑过的微博快照，供信息流、个人主页与详情页立即刷新显示。 */
    val editedStatuses = mutableStateMapOf<String, Status>()

    var editedVersion by mutableIntStateOf(0)
        private set

    /** 列表接口把超过 9 张的配图截断成前 9 张后，按需从详情补齐的完整图集缓存（>9 张）。 */
    val resolvedFullPics = mutableStateMapOf<String, List<Pic>>()

    private val fullPicsFlightLock = Mutex()
    private val fullPicsInFlight = HashMap<String, CompletableDeferred<List<Pic>?>>()
    private val fullPicsFailedAt = SynchronizedMap<String, Long>()
    private val fullPicsGate = Semaphore(3)

    /** 搜索、话题等列表通道只回多视频微博首条视频的封面，按需从详情补齐后的图集缓存。 */
    val resolvedVideoPics = mutableStateMapOf<String, List<Pic>>()

    private val videoPicsFlightLock = Mutex()
    private val videoPicsInFlight = HashMap<String, CompletableDeferred<List<Pic>?>>()
    private val videoPicsFailedAt = SynchronizedMap<String, Long>()

    /** 本次会话内关注/取关过的用户状态覆盖，跨卡片、详情页与个人主页即时同步。 */
    val followStateOverrides = mutableStateMapOf<String, Boolean>()

    private val followInFlight = SynchronizedSet<String>()

    /** 本次会话内查询或变更过的超话关注状态，供超话详情页与「话题 / 超话」列表即时同步。 */
    val superTopicFollowOverrides = mutableStateMapOf<String, Boolean>()

    var superTopicFollowVersion by mutableIntStateOf(0)
        private set

    internal val superTopicFollowInFlight = SynchronizedSet<String>()

    internal fun recordSuperTopicFollowState(containerId: String, followed: Boolean, bumpVersion: Boolean) {
        if (containerId.isBlank()) return
        superTopicFollowOverrides[containerId] = followed
        if (bumpVersion) superTopicFollowVersion++
    }

    private fun checkInAccountKey(target: Session? = session): String? {
        val active = target ?: return null
        active.uid.trim().takeIf { it.isNotBlank() }?.let { return it }
        val cookie = CookieVault.desktopAuthHeader(active.cookies, CookieVault.WEIBO_COM)
            .ifBlank { active.cookie }
            .trim()
        if (cookie.isBlank()) return null
        return "cookie:${md5Hex(cookie.encodeToByteArray())}"
    }

    private fun currentCheckInDateKey(nowMs: Long = currentTimeMillis()): String =
        formatEpochMillis(nowMs, "yyyy-MM-dd")

    @Volatile
    private var superTopicCheckInLoadedDate: String = ""

    @Volatile
    private var superTopicCheckInLoadedAccount: String? = null

    var superTopicCheckInVersion by mutableIntStateOf(0)
        private set

    /** 当日已签到的超话状态（containerId -> 结果文案），按账号与自然日持久化并在切号/跨日后自动切换。 */
    val superTopicCheckInOverrides = mutableStateMapOf<String, String>().apply {
        val accountKey = checkInAccountKey(session)
        val dateKey = currentCheckInDateKey()
        if (accountKey != null) {
            superTopicCheckInLoadedAccount = accountKey
            superTopicCheckInLoadedDate = dateKey
            putAll(store.superTopicCheckIns(accountKey, dateKey))
        }
    }

    internal val superTopicCheckInInFlight = SynchronizedSet<String>()

    fun syncSuperTopicCheckInsForToday(nowMs: Long = currentTimeMillis()) {
        val accountKey = checkInAccountKey(session)
        val dateKey = currentCheckInDateKey(nowMs)
        if (superTopicCheckInLoadedAccount == accountKey && superTopicCheckInLoadedDate == dateKey) {
            return
        }
        superTopicCheckInOverrides.clear()
        if (accountKey != null) {
            superTopicCheckInOverrides.putAll(store.superTopicCheckIns(accountKey, dateKey))
        }
        superTopicCheckInLoadedAccount = accountKey
        superTopicCheckInLoadedDate = dateKey
        superTopicCheckInVersion++
    }

    internal fun recordSuperTopicCheckIn(
        containerId: String,
        message: String,
        nowMs: Long = currentTimeMillis(),
    ) {
        val id = superTopicId(containerId) ?: containerId.trim()
        if (id.isBlank()) return
        syncSuperTopicCheckInsForToday(nowMs)
        val clean = message.replace('\n', ' ').trim().ifBlank { "今天已签到" }
        val existing = superTopicCheckInOverrides[id]
        val finalMessage = if (!existing.isNullOrBlank() && clean == "今天已签到") existing else clean
        superTopicCheckInOverrides[id] = finalMessage
        superTopicCheckInVersion++
        val accountKey = checkInAccountKey(session) ?: return
        val dateKey = currentCheckInDateKey(nowMs)
        store.saveSuperTopicCheckIns(accountKey, dateKey, superTopicCheckInOverrides.toMap())
    }

    fun isFollowInFlight(uid: String): Boolean = uid.isNotBlank() && followInFlight.contains(uid)

    fun isFollowingUser(uid: String, fallback: Boolean): Boolean =
        if (uid.isBlank()) fallback else followStateOverrides[uid] ?: fallback

    fun recordFollowState(uid: String, following: Boolean) {
        if (uid.isBlank()) return
        followStateOverrides[uid] = following
    }

    data class StatusLikeEvent(
        val id: String,
        val liked: Boolean,
        val attitudes: Int,
        val seq: Long,
    )

    val statusLikeEvents = mutableStateMapOf<String, StatusLikeEvent>()

    var likeVersion by mutableIntStateOf(0)
        private set

    private var likeEventSeq: Long = 0L

    fun currentLikeSeq(): Long = likeEventSeq

    fun recordStatusLike(id: String, liked: Boolean, attitudes: Int) {
        if (id.isBlank()) return
        if (statusLikeEvents.size > 400) {
            statusLikeEvents.entries
                .sortedBy { it.value.seq }
                .take(100)
                .map { it.key }
                .forEach { statusLikeEvents.remove(it) }
        }
        val seq = ++likeEventSeq
        statusLikeEvents[id] = StatusLikeEvent(id, liked, attitudes, seq)
        likeVersion++
    }

    @Volatile
    private var cachedEmotionSections: List<EmojiSection> = emptyList()

    @Volatile
    private var cachedEmotionCookie: String? = null

    @Volatile
    private var cachedMentionFriends: List<User> = emptyList()

    @Volatile
    private var cachedMentionUid: String? = null

    @Volatile
    private var cachedHotspotTopics: List<TopicSuggestion> = emptyList()

    private val profileAccessWindowCache = SynchronizedMap<String, ProfileMediaAccessWindow>()
    private val mediaYearHasDataCache = SynchronizedMap<String, Boolean>()
    private val mediaMonthJumpCache = SynchronizedMap<String, ProfileMediaPage>()

    private fun mediaCacheViewerKey(): String = if (guest) "guest" else session?.uid.orEmpty()

    internal fun recordProfileAccessWindowFromRoot(uid: String, root: JSONObject?): ProfileMediaAccessWindow? {
        if (uid.isBlank() || root == null) return null
        val tips = extractBottomTipsText(root)
        val parsedMin = parseWeiboVisibilityScopeMinYearMonth(tips) ?: return null
        return mergeProfileAccessWindow(uid, ProfileMediaAccessWindow(minYearMonth = parsedMin, reasonText = tips))
    }

    private fun mergeProfileAccessWindow(
        uid: String,
        incoming: ProfileMediaAccessWindow,
    ): ProfileMediaAccessWindow {
        val prev = profileAccessWindowCache[uid]
        val mergedMin = listOfNotNull(prev?.minYearMonth, incoming.minYearMonth).maxOrNull()
        val mergedReason = incoming.reasonText?.takeIf { it.isNotBlank() } ?: prev?.reasonText
        val merged = ProfileMediaAccessWindow(minYearMonth = mergedMin, reasonText = mergedReason)
        profileAccessWindowCache[uid] = merged
        return merged
    }

    /**
     * C18: 查询并缓存目标博主的可访问时间窗口（例如「博主设置仅展示一年内的微博」及注册年月下界）。
     * 通过极轻量的 `getImageWall` 历史锚点探针与 `profileDetail` 创建时间并行确认，一次命中后在会话内缓存。
     */
    suspend fun profileMediaAccessWindow(uid: String): ProfileMediaAccessWindow {
        if (uid.isBlank()) return ProfileMediaAccessWindow()
        profileAccessWindowCache[uid]?.let { cached ->
            if (cached.minYearMonth != null) return cached
        }
        val probe = coroutineScope {
            val wallTipsJob = async {
                runCatching {
                    val url = Api.url(
                        "https://weibo.com/ajax/profile/getImageWall",
                        mapOf("uid" to uid, "sinceid" to "3300000000000000_0|0_20090101_-1"),
                    )
                    val root = desktopGetWithFallback(
                        url = url,
                        allowVisitorFallback = true,
                        treatNonOkAsRetryable = true,
                    )
                    val tips = extractBottomTipsText(root)
                    val scopeMin = parseWeiboVisibilityScopeMinYearMonth(tips)
                    true to ProfileMediaAccessWindow(
                        minYearMonth = scopeMin,
                        reasonText = if (scopeMin != null) tips else null,
                    )
                }.onFailure { if (it is CancellationException) throw it }.getOrNull()
            }
            val detailJob = async {
                runCatching {
                    val detail = profileDetail(uid)
                    true to parseProfileCreatedYearMonth(detail.createdAt)
                }.onFailure { if (it is CancellationException) throw it }.getOrNull()
            }
            val wallRes = wallTipsJob.await()
            val detailRes = detailJob.await()
            val succeeded = wallRes?.first == true || detailRes?.first == true
            val bounds = listOfNotNull(wallRes?.second?.minYearMonth, detailRes?.second)
            val resolved = ProfileMediaAccessWindow(
                minYearMonth = bounds.maxOrNull(),
                reasonText = wallRes?.second?.reasonText,
            )
            succeeded to resolved
        }
        return if (probe.first) {
            mergeProfileAccessWindow(uid, probe.second)
        } else {
            profileAccessWindowCache[uid] ?: ProfileMediaAccessWindow()
        }
    }

    init {
        // 网页端每次都可能在响应里滚一份新的 SUB / ALF，收到就收进表里，不进缓存也不去重。
        Api.cookieSink = { url, headers, hadAuthCookie -> absorbCookies(url, headers, hadAuthCookie) }
    }

    /** 读数据用的 cookie：登录了就是账号的，纯本地模式下是访客的（可能还没领到）。 */
    fun cookie(): String? = session?.cookie ?: visitorCookie

    /**
     * 把一次响应里的 `Set-Cookie` 合进当前会话。
     *
     * 这是登录态能留住的关键：网页端靠「隔几天来一次、每次都收回新 cookie」续命，
     * 只读不写的话手里那份只会慢慢过期。纯本地模式下落到访客 cookie 上。
     */
    private fun absorbCookies(url: String, setCookies: List<String>, hadAuthCookie: Boolean = true) {
        if (setCookies.isEmpty()) return
        val active = session
        if (active == null) {
            val seed = CookieVault.seed(visitorCookie.orEmpty(), ".${parseUrlHost(url)}")
            val merged = CookieVault.absorb(seed, url, setCookies)
            val header = CookieVault.header(merged, "m.weibo.cn")
            if (header.isBlank() || header == visitorCookie) return
            visitorCookie = header
            store.saveVisitorCookie(header)
            return
        }
        // 访客兜底请求没带当前账号 SUB，不能把访客响应的 Set-Cookie（如 MLOGIN=0）并进登录表。
        if (!hadAuthCookie && !parseUrlHost(url).contains("passport", ignoreCase = true)) return
        val base = if (active.cookies.isEmpty()) CookieVault.seed(active.cookie) else active.cookies
        val merged = CookieVault.absorb(base, url, setCookies)
        if (merged == base) return
        store.updateCookies(merged)
        val header = CookieVault.authHeader(merged, "m.weibo.cn")
        if (!header.contains("SUB=")) {
            if (active.loginType == LOGIN_TYPE_CLIENT && active.gsid.isNotBlank()) {
                // 客户端会话还有 gsid 可以换新 cookie，不能清掉 session。
                session = active.copy(cookies = merged, cookie = header)
            } else {
                // 服务端把 SUB 删了就是这个账号被登出了，内存里也立刻降级，别拿空壳继续请求。
                session = null
            }
            return
        }
        session = active.copy(cookies = merged, cookie = header.ifBlank { active.cookie })
        cachedConfig = null
        configCookie = null
        cachedConfigAt = 0L
        cachedEmotionSections = emptyList()
        cachedEmotionCookie = null
        cachedMentionFriends = emptyList()
        cachedMentionUid = null
        cachedHotspotTopics = emptyList()
        clientMobileRejectedSub = null
        clientMobileRejectedAt = 0L
        hotflowCommentIds.clear()
        hotflowReplyCids.clear()
    }

    /** 将用户在安全验证 WebView 内完成校验后更新的 Cookie 合回当前会话（保留 gsid）。 */
    fun absorbWebCookies(cookies: Map<String, String>) {
        if (cookies.isEmpty()) return
        val active = session ?: return
        val merged = LinkedHashMap(active.cookies)
        cookies.forEach { (domain, value) ->
            if (value.isNotBlank()) merged[domain] = value
        }
        val header = CookieVault.authHeader(merged, "m.weibo.cn")
        if (!header.contains("SUB=")) return
        store.updateCookies(merged)
        session = active.copy(cookies = merged, cookie = header)
        cachedConfig = null
        configCookie = null
        cachedConfigAt = 0L
        clientMobileRejectedSub = null
        clientMobileRejectedAt = 0L
    }

    /**
     * 整表灌进 WebView，对应 Share 的 `C0353Gz.O000000o(account, true)`。
     * 这样一来站内 WebView 用的永远是本地这一份，不会和 App 的登录态各走一路。
     */
    suspend fun injectCookies(cookies: Map<String, String> = session?.cookies.orEmpty()) {
        if (cookies.isEmpty()) return
        withContext(Dispatchers.Main) { CookieVault.inject(cookies) }
    }

    fun hasSession(): Boolean =
        session?.let { it.loggedIn || (it.loginType == LOGIN_TYPE_CLIENT && it.gsid.isNotBlank()) } == true

    /** 纯本地模式：没有登录账号，只读浏览，关注全靠本机标记。 */
    val guest: Boolean get() = !hasSession()

    fun currentUidOrNull(): String? = session?.uid?.takeIf { it.isNotBlank() }

    fun isFavorited(id: String): Boolean = id.isNotBlank() && localFavoriteIds[id] == true

    fun isFavorited(status: Status): Boolean = isFavorited(status.id)

    fun isDeleted(id: String): Boolean = id.isNotBlank() && deletedStatusIds[id] == true

    fun editedStatus(id: String, mid: String = ""): Status? =
        id.takeIf { it.isNotBlank() }?.let { editedStatuses[it] }
            ?: mid.takeIf { it.isNotBlank() }?.let { editedStatuses[it] }

    fun cachedFullPics(statusId: String): List<Pic>? =
        statusId.takeIf { it.isNotBlank() }?.let { resolvedFullPics[it] }

    fun cachedVideoPics(statusId: String): List<Pic>? =
        statusId.takeIf { it.isNotBlank() }?.let { resolvedVideoPics[it] }

    private fun putVideoPicsOnMain(statusId: String, pics: List<Pic>) {
        if (statusId.isBlank()) return
        if (resolvedVideoPics.size >= FULL_PICS_CACHE_LIMIT && statusId !in resolvedVideoPics) {
            val eldest = resolvedVideoPics.keys.firstOrNull()
            if (eldest != null) resolvedVideoPics.remove(eldest)
        }
        resolvedVideoPics[statusId] = pics
        videoPicsFailedAt.remove(statusId)
    }

    private fun putFullPicsOnMain(statusId: String, pics: List<Pic>) {
        if (statusId.isBlank() || pics.size <= 9) return
        if (resolvedFullPics.size >= FULL_PICS_CACHE_LIMIT && statusId !in resolvedFullPics) {
            val eldest = resolvedFullPics.keys.firstOrNull()
            if (eldest != null) resolvedFullPics.remove(eldest)
        }
        resolvedFullPics[statusId] = pics
        fullPicsFailedAt.remove(statusId)
    }

    private suspend fun recordFullPics(status: Status?) {
        if (status == null) return
        val updates = ArrayList<Pair<String, List<Pic>>>(2)
        if (status.id.isNotBlank() && status.pics.size > 9) {
            updates.add(status.id to status.pics)
        }
        val rt = status.retweeted
        if (rt != null && rt.id.isNotBlank() && rt.pics.size > 9) {
            updates.add(rt.id to rt.pics)
        }
        if (updates.isEmpty()) return
        withContext(Dispatchers.Main.immediate) {
            updates.forEach { (id, pics) -> putFullPicsOnMain(id, pics) }
        }
    }

    private fun recordEditedStatus(updated: Status) {
        if (updated.id.isNotBlank()) {
            editedStatuses[updated.id] = updated
            if (updated.pics.size > 9) {
                putFullPicsOnMain(updated.id, updated.pics)
            } else {
                resolvedFullPics.remove(updated.id)
            }
            fullPicsFailedAt.remove(updated.id)
        }
        if (updated.mid.isNotBlank()) editedStatuses[updated.mid] = updated
        StatusMemory.remember(updated)
        editedVersion++
    }

    fun toggleLocalFavorite(status: Status): Boolean {
        val nowFavorited = store.toggleFavorite(status)
        if (nowFavorited) localFavoriteIds[status.id] = true else localFavoriteIds.remove(status.id)
        favoritesVersion++
        return nowFavorited
    }

    fun reloadLocalFavorites() {
        localFavoriteIds.clear()
        store.favorites().forEach { localFavoriteIds[it.id] = true }
        favoritesVersion++
    }

    /** 写操作只认登录账号的 cookie，访客身份发出去只会被拒。 */
    private fun loginCookie(): String =
        session?.takeIf { it.loggedIn }?.cookie ?: throw ApiException(LOGIN_REQUIRED)

    internal fun loginModeLabel(): String = when {
        session == null -> "未登录/访客"
        session?.loginType == LOGIN_TYPE_CLIENT -> "客户端登录"
        else -> "网页登录"
    }

    internal fun desktopCookieOrNull(): String? {
        val active = session ?: return visitorCookie
        return CookieVault.desktopAuthHeader(active.cookies, CookieVault.WEIBO_COM)
            .ifBlank { active.cookie }
    }

    @Volatile
    private var clientMobileRejectedSub: String? = null

    @Volatile
    private var clientMobileRejectedAt: Long = 0L

    @Volatile
    private var likeTabForceContainerUid: String? = null

    private fun subFingerprint(cookie: String?): String =
        cookie.orEmpty()
            .split(';')
            .map { it.trim() }
            .firstOrNull { it.startsWith("SUB=") }
            .orEmpty()

    private fun isClientMobileRejected(cookie: String?): Boolean {
        val sub = subFingerprint(cookie)
        if (sub.isBlank() || sub != clientMobileRejectedSub) return false
        return currentTimeMillis() - clientMobileRejectedAt < 10 * 60 * 1000L
    }

    private fun markClientMobileRejected(cookie: String?) {
        val sub = subFingerprint(cookie)
        if (sub.isNotBlank()) {
            clientMobileRejectedSub = sub
            clientMobileRejectedAt = currentTimeMillis()
        }
    }

    private fun isPrivateMobileEndpoint(url: String): Boolean =
        url.contains("/feed/friends") ||
            url.contains("/feed/circle") ||
            url.contains("/message/") ||
            url.contains("/api/chat/") ||
            url.contains("/api/groupchat/") ||
            url.contains("/api/config") ||
            url.contains("230267") ||
            url.contains("230869") ||
            url.contains("selfgroupfollow") ||
            url.contains("selffollowed") ||
            url.contains("selffans")

    private fun isPrivateContainerId(cid: String): Boolean =
        cid.contains("230267") ||
            cid.contains("230869") ||
            cid.contains("231093") ||
            cid.contains("231016") ||
            cid.contains("self", ignoreCase = true)

    private suspend fun fetchPublicMobileWithVisitorFallback(url: String, force: Boolean): JSONObject? {
        if (isPrivateMobileEndpoint(url)) return null
        val firstVisitor = runCatching { visitorFor(stale = null) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull() ?: return null
        val vRoot = try {
            Api.get(url, firstVisitor, force)
        } catch (e: ApiHttpException) {
            if (e.code != 432) throw e
            null
        }
        if (vRoot != null && vRoot.optInt("ok", 1) != -100) return vRoot
        val freshVisitor = runCatching { visitorFor(stale = firstVisitor) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull() ?: return null
        if (freshVisitor == firstVisitor) return null
        val vRetry = runCatching { Api.get(url, freshVisitor, force = true) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
        return vRetry?.takeIf { it.optInt("ok", 1) != -100 }
    }

    /**
     * 只读请求的统一入口。登录态直接走 [Api.get]；登录态的公开接口遇 `ok:-100` 或 432 时，
     * 客户端会话先尝试续签，仍被拒或网页登录态被风控拦截时回落到访客身份读取，避免误伤公开页面。
     */
    private suspend fun get(
        url: String,
        cookie: String?,
        force: Boolean = false,
        allowVisitorFallback: Boolean = true,
    ): JSONObject {
        val active = session
        if (active != null && active.loginType == LOGIN_TYPE_CLIENT && active.gsid.isNotBlank()) {
            val current = session ?: active
            val reqCookie = if (cookie.isNullOrBlank() || cookie == active.cookie) cookie() else cookie
            val isPrivate = isPrivateMobileEndpoint(url)
            val skipClientMobile = reqCookie == current.cookie &&
                isClientMobileRejected(current.cookie) &&
                !isPrivate
            var primary432: ApiHttpException? = null
            val root = if (skipClientMobile) {
                JSONObject().put("ok", -100)
            } else {
                try {
                    Api.get(url, reqCookie, force)
                } catch (e: ApiHttpException) {
                    if (e.code != 432) throw e.withDiagnostic("客户端登录")
                    primary432 = e
                    JSONObject().put("ok", -100).put("msg", e.message)
                }
            }
            if (root.optInt("ok", 1) != -100) return root
            var refreshNote = ""
            if (!skipClientMobile && reqCookie == current.cookie) {
                if (refreshClientSession(force = true)) {
                    val refreshed = session ?: current
                    val retryRes = runCatching { Api.get(url, refreshed.cookie, force = true) }
                        .onFailure { if (it is CancellationException) throw it }
                    val retry = retryRes.getOrNull()
                    if (retry != null && retry.optInt("ok", 1) != -100) {
                        clientMobileRejectedSub = null
                        return retry
                    }
                    val retryErr = retryRes.exceptionOrNull()
                    refreshNote = when {
                        retryErr != null -> "续签后重试仍失败(${compactThrowableSummary(retryErr)})"
                        else -> "续签后仍返回ok:-100"
                    }
                    markClientMobileRejected(refreshed.cookie)
                } else {
                    refreshNote = "客户端会话续签失败"
                    markClientMobileRejected(current.cookie)
                }
            } else if (skipClientMobile) {
                refreshNote = "移动端凭证近期受限"
            }
            if (allowVisitorFallback) {
                fetchPublicMobileWithVisitorFallback(url, force)?.let { return it }
            }
            val fallbackNote = when {
                isPrivate -> "私有接口不支持访客回落"
                !allowVisitorFallback -> "已阻止登录态静默降级访客预览"
                else -> "访客回落也失败"
            }
            val diagExtra = listOf("客户端登录", refreshNote, fallbackNote)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            val captured = primary432
            if (captured != null) {
                return JSONObject().put("ok", -100).put("msg", captured.withDiagnostic(diagExtra).message)
            }
            val rawMsg = root.str("msg").ifBlank { "微博移动端登录凭证受限（ok:-100），请重试或重新登录" }
            val endpoint = sanitizeEndpointForDiagnostic(url)
            val fullDiag = listOf(diagExtra, if (endpoint.isNotBlank()) "移动端 $endpoint" else "")
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            return JSONObject().put(
                "ok",
                -100,
            ).put(
                "msg",
                if (rawMsg.contains("\n诊断：")) rawMsg else "$rawMsg\n诊断：$fullDiag",
            )
        }
        if (active != null || (cookie != null && cookie != visitorCookie)) {
            val isPrivate = isPrivateMobileEndpoint(url)
            val mode = loginModeLabel()
            val root = try {
                Api.get(url, cookie, force)
            } catch (e: ApiHttpException) {
                if (e.code != 432) throw e.withDiagnostic(mode)
                if (isPrivate) throw e.withDiagnostic("$mode · 私有接口不支持访客回落")
                if (!allowVisitorFallback) throw e.withDiagnostic("$mode · 已阻止降级访客预览")
                return fetchPublicMobileWithVisitorFallback(url, force)
                    ?: throw e.withDiagnostic("$mode · 访客回落也失败")
            }
            if (allowVisitorFallback && root.optInt("ok", 1) == -100 && active != null && !isPrivate) {
                fetchPublicMobileWithVisitorFallback(url, force)?.let { return it }
            }
            return root
        }
        val first = cookie ?: visitorFor(stale = null)
        var first432: ApiHttpException? = null
        val root = try {
            Api.get(url, first, force)
        } catch (e: ApiHttpException) {
            if (e.code != 432) throw e.withDiagnostic("未登录/访客")
            first432 = e
            null
        }
        if (root != null && root.optInt("ok", 1) != -100) return root
        val fresh = visitorFor(stale = first)
        if (fresh == first) {
            val captured = first432
            if (captured != null) {
                throw captured.withDiagnostic("未登录/访客 · 访客凭证冷却期未刷新")
            }
            throw ApiException(GUEST_BLOCKED)
        }
        val retry = try {
            Api.get(url, fresh, force = true)
        } catch (e: ApiHttpException) {
            throw e.withDiagnostic("未登录/访客 · 刷新访客凭证后仍失败")
        }
        if (retry.optInt("ok", 1) == -100) throw ApiException(GUEST_BLOCKED)
        return retry
    }

    /** 拿一个可用的访客 cookie；[stale] 是刚被拒的那个，只有它还是当前值时才重领，且一分钟内只领一次。 */
    private suspend fun visitorFor(stale: String?): String = visitorLock.withLock {
        val current = visitorCookie
        if (current != null && current != stale) return@withLock current
        if (current != null && currentTimeMillis() - visitorAt < VISITOR_RETRY_MS) return@withLock current
        val fresh = Api.genVisitor()
        store.saveVisitorCookie(fresh)
        visitorCookie = fresh
        visitorAt = currentTimeMillis()
        fresh
    }

    fun enterLocalMode() {
        App.settings.applyLocalMode(true)
    }

    fun updateSession(cookie: String, uid: String) {
        resetAccountCaches(clearGroupTabs = true)
        App.settings.applyLocalMode(false)
        store.saveSession(cookie, uid)
        session = store.session()
        syncLikeAccountState()
        syncSuperTopicCheckInsForToday()
        App.notifySessionChanged()
    }

    /** 切换到已保存账号：客户端登录保留 gsid 以支持无感续签，网页登录保留 cookie 会话。 */
    fun switchAccount(account: Account) {
        resetAccountCaches(clearGroupTabs = true)
        App.settings.applyLocalMode(false)
        if (account.gsid.isNotBlank()) {
            store.saveClientSession(
                uid = account.uid,
                gsid = account.gsid,
                cookie = account.cookie,
                accessToken = "",
                expires = 0L,
                gsidAt = account.gsidAt.takeIf { it > 0L } ?: currentTimeMillis(),
                clientFrom = account.clientFrom,
            )
        } else {
            store.saveSession(account.cookie, account.uid)
        }
        session = store.session()
        syncLikeAccountState()
        syncSuperTopicCheckInsForToday()
        App.notifySessionChanged()
    }

    fun logout() {
        checkInAccountKey(session)?.let { store.clearSuperTopicCheckIns(it) }
        resetAccountCaches(clearGroupTabs = true, clearSnapshotsAndScrolls = true)
        ClientLogin.resetValidator()
        store.clearSession()
        session = null
        App.clearLikeCooldown()
        syncNotificationSchedule(
            enabled = App.settings.backgroundNotifications,
            screenOnEnabled = App.settings.notifyOnScreenOn,
            keepAliveEnabled = false,
        )
        App.notifySessionChanged()
    }

    fun reloadSessionFromStore() {
        resetAccountCaches(clearGroupTabs = true, clearSnapshotsAndScrolls = true)
        session = store.session()
        syncLikeAccountState()
        visitorCookie = store.visitorCookie()
        syncSuperTopicCheckInsForToday()
        App.notifySessionChanged()
    }

    /**
     * 换账号 / 退出登录时把跟「这个人」绑定的短期接口缓存整批清掉。
     *
     * 关注分组与特别关注名单都带有效期，有效期只对生成它的那个账号成立：不清就会在十分钟内
     * 沿用上一个账号的分组和名单。续看快照与滚动位置已经按账号 UID 分开存放，切号时保留
     * 各自上次的列表与位置，只有主动退出登录才全部清掉。
     */
    private fun resetAccountCaches(
        clearGroupTabs: Boolean,
        clearSnapshotsAndScrolls: Boolean = false,
    ) {
        App.cache.clear()
        if (clearSnapshotsAndScrolls) {
            App.snapshots.clear()
            if (App.isNotificationCacheReady()) App.notificationCache.clear()
            App.settings.clearFeedScrolls()
        } else {
            App.settings.clearLegacyFeedScrolls()
        }
        if (clearGroupTabs) App.settings.clearGroupFeedTabs()
        cachedFollowGroups = emptyList()
        cachedFollowGroupsAt = 0L
        cachedCircleGroupId = null
        cachedSpecialGroupId = null
        cachedSecretGroupId = null
        tagFeedBuffers.clear()
        followedSuperTopicForceClientUid = null
        followedSuperTopicClientSinceIds.clear()
        specialUids = emptySet()
        specialUidsAt = 0L
        cachedConfig = null
        configCookie = null
        cachedConfigAt = 0L
        cachedEmotionSections = emptyList()
        cachedEmotionCookie = null
        cachedMentionFriends = emptyList()
        cachedMentionUid = null
        cachedHotspotTopics = emptyList()
        relationCursors.clear()
        uploadedContainerMedia.clear()
        uploadedPicMimes.clear()
        clientMobileRejectedSub = null
        clientMobileRejectedAt = 0L
        hotflowCommentIds.clear()
        hotflowReplyCids.clear()
        joinedGroupsCache = null
        joinedGroupsAtMs = 0L
        statusLikeEvents.clear()
        likeVersion++
        followStateOverrides.clear()
        followInFlight.clear()
        superTopicFollowOverrides.clear()
        superTopicFollowInFlight.clear()
        superTopicFollowVersion++
        superTopicCheckInLoadedAccount = null
        superTopicCheckInLoadedDate = ""
        superTopicCheckInOverrides.clear()
        superTopicCheckInInFlight.clear()
        superTopicCheckInVersion++
        cloudFavoriteOverrides.clear()
        cloudFavoritesVersion++
        resolvedFullPics.clear()
        fullPicsFailedAt.clear()
        resolvedVideoPics.clear()
        videoPicsFailedAt.clear()
    }

    private suspend fun configFor(cookie: String, force: Boolean = false): Config {
        val fresh = currentTimeMillis() - cachedConfigAt < ST_TTL_MS
        if (!force && fresh && cachedConfig != null && configCookie == cookie) return cachedConfig!!
        val tracksSession = cookie == session?.cookie
        var effectiveCookie = cookie
        val root = try {
            Api.get("https://m.weibo.cn/api/config", effectiveCookie, force = true)
        } catch (e: ApiHttpException) {
            if (isClientLogin() &&
                effectiveCookie == session?.cookie &&
                isAuthRejection(e) &&
                refreshClientSession(force = true)
            ) {
                val refreshed = session?.cookie.orEmpty()
                if (refreshed.isNotBlank()) {
                    effectiveCookie = refreshed
                    try {
                        Api.get("https://m.weibo.cn/api/config", effectiveCookie, force = true)
                    } catch (retryErr: ApiHttpException) {
                        throw retryErr.withDiagnostic("${loginModeLabel()} · 获取配置/st续签后仍失败")
                    }
                } else {
                    throw e.withDiagnostic("${loginModeLabel()} · 获取配置/st失败")
                }
            } else {
                throw e.withDiagnostic("${loginModeLabel()} · 获取配置/st失败")
            }
        }
        val data = root.optJSONObject("data")
        val config = Config(
            uid = data?.str("uid").orEmpty(),
            st = data?.str("st").orEmpty(),
            loggedIn = data?.optBoolean("login", false) == true || !data?.str("uid").isNullOrBlank(),
        )
        cachedConfig = config
        configCookie = if (tracksSession) session?.cookie ?: effectiveCookie else effectiveCookie
        cachedConfigAt = currentTimeMillis()
        return config
    }

    suspend fun config(force: Boolean = false): Config {
        val cookie = session?.cookie ?: return Config("", "", false)
        return configFor(cookie, force)
    }

    suspend fun st(): String = config().st

    suspend fun loginWithCookie(
        cookie: String,
        cookies: Map<String, String> = CookieVault.seed(cookie),
    ): Account? {
        val cfg = configFor(cookie, force = true)
        if (!cfg.loggedIn || cfg.uid.isBlank()) return null
        val user = runCatching { profileFor(cookie, cfg.uid, force = true) }.getOrNull()
        resetAccountCaches(clearGroupTabs = true)
        App.settings.applyLocalMode(false)
        store.saveSession(cookie, cfg.uid, cookies)
        session = store.session()
        syncLikeAccountState()
        cachedConfig = cfg
        configCookie = cookie
        cachedConfigAt = currentTimeMillis()
        // 网页登录也把 cookie 灌回 WebView：站内打开的页面跟 App 用同一份登录态。
        injectCookies(session?.cookies.orEmpty())
        val account = Account(
            uid = cfg.uid,
            name = user?.name.orEmpty(),
            avatar = user?.avatar.orEmpty(),
            cookie = cookie,
        )
        store.saveAccount(account)
        withContext(Dispatchers.Main.immediate) {
            syncSuperTopicCheckInsForToday()
            App.notifySessionChanged()
        }
        return account
    }

    sealed interface ClientLoginStep {
        data class Success(val account: Account) : ClientLoginStep
        data class Captcha(val challenge: ClientLogin.CaptchaChallenge) : ClientLoginStep
        data class SafetyVerify(val challenge: ClientLogin.SafetyChallenge) : ClientLoginStep
        data class WebVerify(val url: String, val message: String) : ClientLoginStep
    }

    suspend fun sendLoginCode(phone: String, area: String = "") {
        ClientLogin.sendCode(phone, area)
    }

    /** 账号 + 密码登录首步（Share 方案），可能直接成功或进入登录保护 / 验证码。 */
    suspend fun loginWithPassword(
        account: String,
        password: String,
        cpt: String? = null,
        cptCode: String? = null,
        alt: String? = null,
    ): ClientLoginStep = mapClientOutcome(
        ClientLogin.loginWithPassword(account, password, cpt, cptCode, alt),
    )

    suspend fun sendSafetyVerifyCode(
        phone: ClientLogin.VerifyPhone,
        retcode: String,
    ): ClientLogin.SafetySmsSent = ClientLogin.sendSafetyVerifyCode(phone, retcode)

    suspend fun submitSafetyVerifyCode(
        account: String,
        password: String,
        phone: ClientLogin.VerifyPhone,
        retcode: String,
        number: String,
        smsCode: String,
    ): ClientLoginStep = mapClientOutcome(
        ClientLogin.submitSafetyVerifyCode(account, password, phone, retcode, number, smsCode),
    )

    /**
     * 短信验证码登录（Share 方案）：拿到长期 `gsid` 与四域 Cookie 表，
     * 并用 `m.weibo.cn` 核验一次确认会话可用。
     */
    suspend fun loginWithClient(phone: String, code: String, area: String = ""): Account =
        finishClientLogin(ClientLogin.verify(phone, area, code))

    private suspend fun mapClientOutcome(outcome: ClientLogin.Outcome): ClientLoginStep = when (outcome) {
        is ClientLogin.Outcome.Success -> ClientLoginStep.Success(finishClientLogin(outcome.result))
        is ClientLogin.Outcome.Captcha -> ClientLoginStep.Captcha(outcome.challenge)
        is ClientLogin.Outcome.SafetyVerify -> ClientLoginStep.SafetyVerify(outcome.challenge)
        is ClientLogin.Outcome.WebVerify -> ClientLoginStep.WebVerify(outcome.url, outcome.message)
    }

    internal fun isClientChannel(): Boolean =
        session?.let { it.loginType == LOGIN_TYPE_CLIENT && it.gsid.isNotBlank() && it.uid.isNotBlank() } == true

    /** 当前活跃会话对应的客户端协议版本；非客户端登录时默认返回最新 16.12.2 协议。 */
    internal fun activeClientProtocol(): WeiboClientProtocol =
        session?.takeIf { it.loginType == LOGIN_TYPE_CLIENT && it.gsid.isNotBlank() }
            ?.effectiveClientProtocol
            ?: WeiboClientProtocol.V16

    /** 会话被拒/被风控的错误：客户端容器通道与网页接口的几种常见返回。 */
    private fun isAuthRejection(e: Throwable): Boolean = when (e) {
        is ApiHttpException -> e.code in setOf(401, 403, 418, 432)
        is ApiException -> e.errno == "432" || e.errno in ContainerApi.AUTH_ERRNOS
        else -> false
    }

    /**
     * appkey 授权不足。微博按 appkey 等级放行容器通道的写接口，收紧后返回
     * `40314 / 10005`（`permission denied! Need a high level appkey!`）。
     * 这类错误换 appkey 无解，只能改走网页通道。
     */
    internal fun isAppkeyRejection(e: Throwable): Boolean {
        val errno = (e as? ApiException)?.errno
        if (errno == "40314" || errno == "10005") return true
        return e.message?.contains("high level appkey", ignoreCase = true) == true
    }

    private suspend fun <T> withContainerAuth(
        block: suspend (uid: String, gsid: String, aid: String, clientFrom: String) -> T,
    ): T {
        val active = session?.takeIf {
            it.loginType == LOGIN_TYPE_CLIENT && it.gsid.isNotBlank() && it.uid.isNotBlank()
        } ?: throw ApiException(LOGIN_REQUIRED, errno = "-100")
        val protocol = active.effectiveClientProtocol
        val aid = ClientLogin.ensureAid(protocol)
        suspend fun retryWithRefreshedSession(): T {
            val refreshed = session?.takeIf { it.gsid.isNotBlank() && it.uid.isNotBlank() }
                ?: throw ApiException(LOGIN_REQUIRED, errno = "-100")
            val refreshedProtocol = refreshed.effectiveClientProtocol
            val refreshedAid = ClientLogin.ensureAid(refreshedProtocol)
            return block(refreshed.uid, refreshed.gsid, refreshedAid, refreshedProtocol.from)
        }
        return try {
            block(active.uid, active.gsid, aid, protocol.from)
        } catch (e: ApiException) {
            if (e.errno in ContainerApi.AUTH_ERRNOS && refreshClientSession(force = true, bypassCooldown = true)) {
                retryWithRefreshedSession()
            } else {
                throw e
            }
        } catch (e: ApiHttpException) {
            if (e.code in setOf(401, 403, 418, 432) && refreshClientSession(force = true, bypassCooldown = true)) {
                retryWithRefreshedSession()
            } else {
                throw e
            }
        }
    }

    internal suspend fun containerGet(path: String, extra: Map<String, String?> = emptyMap()): JSONObject =
        withContainerAuth { uid, gsid, aid, clientFrom ->
            try {
                ContainerApi.get(path, uid, gsid, aid, extra, clientFrom = clientFrom)
            } catch (e: ApiHttpException) {
                // 部分热搜在登录后仍会触发 searchall 432，综合/最新/最热搜索先用当前会话请求 cardlist。
                if (!shouldFallbackSearchallToCardlist(e.code, path, extra["containerid"])) throw e
                try {
                    ContainerApi.get("cardlist", uid, gsid, aid, extra, clientFrom = clientFrom)
                } catch (fallback: Exception) {
                    if (fallback is CancellationException) throw fallback
                    throw e // 沿用原有的会话续签和网页回退流程。
                }
            }
        }

    /** 客户端搜索（16.12.2 走 POST `searchv3` 拆参，11.6.3 走 GET；432 仍尝试回退 `cardlist`）。 */
    internal suspend fun containerSearchAll(extra: Map<String, String?> = emptyMap()): JSONObject =
        withContainerAuth { uid, gsid, aid, clientFrom ->
            try {
                ContainerApi.searchAll(uid, gsid, aid, extra, clientFrom = clientFrom)
            } catch (e: ApiHttpException) {
                if (!shouldFallbackSearchallToCardlist(e.code, "searchall", extra["containerid"])) throw e
                try {
                    ContainerApi.get("cardlist", uid, gsid, aid, extra, clientFrom = clientFrom)
                } catch (fallback: Exception) {
                    if (fallback is CancellationException) throw fallback
                    throw e
                }
            }
        }

    /** 拉取仅对 16.12.2 放行的公开容器（如 `cardlist?containerid=232992`），兼容所有登录方式与游客态。 */
    internal suspend fun containerGetV16Public(
        path: String,
        extra: Map<String, String?> = emptyMap(),
    ): JSONObject {
        val active = session?.takeIf {
            it.loginType == LOGIN_TYPE_CLIENT && it.gsid.isNotBlank() && it.uid.isNotBlank()
        }
        if (active != null && active.effectiveClientProtocol.isV16) {
            return containerGet(path, extra)
        }
        return ContainerApi.getV16Public(path, extra)
    }

    private suspend fun containerGetRaw(path: String, extra: Map<String, String?> = emptyMap()): String =
        withContainerAuth { uid, gsid, aid, clientFrom ->
            ContainerApi.getRaw(path, uid, gsid, aid, extra, clientFrom = clientFrom)
        }

    /** 向官方推荐流提交「不感兴趣」负反馈，对应官方客户端的 `statuses/filter_create`。 */
    suspend fun submitNotInterested(status: Status) {
        if (guest) throw ApiException("请先登录")
        if (!isClientChannel()) throw ApiException("当前通道不支持推荐流「不感兴趣」")
        val mid = status.mid.ifBlank { status.id }.trim()
        if (mid.isBlank()) throw ApiException("缺少微博信息")
        val root = containerPost(
            path = "statuses/filter_create",
            form = mapOf("id" to mid),
        )
        ContainerApi.checkSuccess(root)
    }

    private suspend fun containerPost(
        path: String,
        form: Map<String, String> = emptyMap(),
        queryExtra: Map<String, String?> = emptyMap(),
        uaOverride: ((WeiboClientProtocol) -> PublishClientUa?)? = null,
    ): JSONObject = withContainerAuth { uid, gsid, aid, clientFrom ->
        val resolvedUa = uaOverride?.invoke(WeiboClientProtocol.forFrom(clientFrom))
        ContainerApi.post(path, uid, gsid, aid, form, queryExtra, clientFrom = clientFrom, uaOverride = resolvedUa)
    }

    private suspend fun containerPostMultipart(
        path: String,
        parts: Map<String, String> = emptyMap(),
        queryExtra: Map<String, String?> = emptyMap(),
        uaOverride: ((WeiboClientProtocol) -> PublishClientUa?)? = null,
    ): JSONObject = withContainerAuth { uid, gsid, aid, clientFrom ->
        val resolvedUa = uaOverride?.invoke(WeiboClientProtocol.forFrom(clientFrom))
        ContainerApi.postMultipart(path, uid, gsid, aid, parts, queryExtra, clientFrom = clientFrom, uaOverride = resolvedUa)
    }

    /** C36: 是否按用户「自定义发帖设备 → 微博网页版」设置改走桌面网页通道。 */
    internal fun shouldUseDesktopWebPublish(): Boolean =
        App.settings.publishDeviceConfig.usesDesktopWebChannel

    private fun publishClientUaResolver(): (WeiboClientProtocol) -> PublishClientUa? = { protocol ->
        App.settings.publishDeviceConfig.resolveClientUa(protocol)
    }

    private suspend fun finishClientLogin(result: ClientLogin.Result): Account {
        if (result.uid.isBlank() || result.gsid.isBlank()) throw ApiException("登录失败：缺少客户端会话凭证")
        var effectiveCookies = if (result.cookies.isNotEmpty()) result.cookies else CookieVault.seed(result.cookie)
        var effectiveGsid = result.gsid
        var effectiveCookie = result.cookie
        var effectiveClientFrom = result.clientFrom.ifBlank { ClientLogin.FROM }
        val loginProtocol = WeiboClientProtocol.forFrom(effectiveClientFrom)
        val aid = ClientLogin.ensureAid(loginProtocol)
        val containerUser = runCatching {
            val prof = ContainerApi.get(
                path = "profile",
                uid = result.uid,
                gsid = effectiveGsid,
                aid = aid,
                extra = mapOf("uid" to result.uid),
                clientFrom = effectiveClientFrom,
            )
            User.from(prof.optJSONObject("userInfo"))
        }.getOrNull()

        var cfg = if (effectiveCookie.isNotBlank()) {
            runCatching { configFor(effectiveCookie, force = true) }.getOrNull() ?: Config("", "", false)
        } else {
            Config("", "", false)
        }
        if (!cfg.loggedIn && effectiveCookie.isNotBlank()) {
            val subPairs = CookieVault.parseHeader(effectiveCookie).filter {
                val key = it.substringBefore('=').trim()
                key == "SUB" || key == "SUBP"
            }
            if (subPairs.isNotEmpty()) {
                val subOnly = CookieVault.joinHeader(subPairs)
                val subCfg = runCatching { configFor(subOnly, force = true) }.getOrNull()
                if (subCfg?.loggedIn == true) {
                    cfg = subCfg
                    effectiveCookie = subOnly
                }
            }
        }
        if (!cfg.loggedIn && containerUser == null) {
            val refreshed = runCatching {
                ClientLogin.refresh(result.uid, result.gsid, clientFrom = effectiveClientFrom)
            }.getOrNull()
            if (refreshed != null && refreshed.cookie.isNotBlank()) {
                val refCfg = runCatching { configFor(refreshed.cookie, force = true) }.getOrNull()
                if (refCfg?.loggedIn == true) {
                    cfg = refCfg
                    effectiveCookie = refreshed.cookie
                    if (refreshed.gsid.isNotBlank()) effectiveGsid = refreshed.gsid
                    if (refreshed.cookies.isNotEmpty()) effectiveCookies = refreshed.cookies
                    if (refreshed.clientFrom.isNotBlank()) effectiveClientFrom = refreshed.clientFrom
                }
            }
        }
        val uid = cfg.uid.ifBlank { result.uid }
        val desktopUser = if (containerUser == null && !cfg.loggedIn) {
            runCatching {
                val desktopCookie = CookieVault.desktopAuthHeader(effectiveCookies, "weibo.com")
                val info = Api.getDesktop(
                    "https://weibo.com/ajax/profile/info?uid=$uid",
                    desktopCookie,
                )
                val ok = info.optInt("ok", 0) == 1
                val u = info.optJSONObject("data")?.optJSONObject("user")
                val screen = u?.str("screen_name").orEmpty()
                if (ok && u != null) {
                    User(
                        id = uid,
                        name = screen,
                        avatar = u.str("avatar_large").ifBlank { u.str("profile_image_url") },
                    )
                } else {
                    null
                }
            }.getOrNull()
        } else {
            null
        }
        if (containerUser == null && !cfg.loggedIn && desktopUser == null) {
            throw ApiException("登录成功，但会话验证未通过")
        }
        val user = containerUser
            ?: desktopUser
            ?: runCatching { profileFor(effectiveCookie, uid, force = true) }.getOrNull()
        resetAccountCaches(clearGroupTabs = true)
        App.settings.applyLocalMode(false)
        val now = currentTimeMillis()
        store.saveClientSession(
            uid = uid,
            gsid = effectiveGsid,
            cookie = effectiveCookie,
            accessToken = result.accessToken,
            expires = result.expires,
            cookies = effectiveCookies,
            gsidAt = now,
            clientFrom = effectiveClientFrom,
        )
        session = store.session()
        syncLikeAccountState()
        cachedConfig = cfg
        configCookie = effectiveCookie
        cachedConfigAt = now
        lastClientRefreshFailAt = 0L
        injectCookies(session?.cookies.orEmpty())
        val account = Account(
            uid = uid,
            name = user?.name.orEmpty(),
            avatar = user?.avatar.orEmpty(),
            cookie = effectiveCookie,
            gsid = effectiveGsid,
            gsidAt = now,
            clientFrom = effectiveClientFrom,
        )
        store.saveAccount(account)
        withContext(Dispatchers.Main.immediate) {
            syncSuperTopicCheckInsForToday()
            App.notifySessionChanged()
        }
        return account
    }

    /** 用客户端会话前确认 gsid 还没过期；刚换过不久就直接用缓存。 */
    private suspend fun ensureClientSession(): Boolean {
        val active = session ?: return false
        if (active.loginType != LOGIN_TYPE_CLIENT || active.gsid.isBlank()) return false
        if (currentTimeMillis() - active.gsidAt < GSID_TTL_MS) return true
        return refreshClientSession(force = false)
    }

    /**
     * 拿 `gsid` 调 `account/login` 换回一整套新四域 Cookie，
     * 原地替换本地 `session.json` / `accounts.json` 并灌回 WebView。
     */
    private suspend fun refreshClientSession(force: Boolean, bypassCooldown: Boolean = false): Boolean =
        clientRefreshLock.withLock {
            val active = session ?: return@withLock false
            if (active.loginType != LOGIN_TYPE_CLIENT || active.gsid.isBlank()) return@withLock false
            if (!force && currentTimeMillis() - active.gsidAt < GSID_TTL_MS) {
                return@withLock true
            }
            val now = currentTimeMillis()
            if (!bypassCooldown && now - lastClientRefreshFailAt < CLIENT_REFRESH_COOLDOWN_MS) {
                return@withLock false
            }
            val attempt = runCatching {
                ClientLogin.refresh(active.uid, active.gsid, clientFrom = active.clientFrom)
            }
            val result = attempt.getOrNull()
            if (result == null || (result.cookie.isBlank() && result.gsid.isBlank())) {
                lastClientRefreshFailAt = currentTimeMillis()
                val errCode = (attempt.exceptionOrNull() as? ApiException)?.errno
                if (!active.loggedIn && errCode in setOf("50113002", "-100", "21327", "21315")) {
                    session = null
                }
                return@withLock false
            }
            applyRefreshedClient(active, result)
            true
        }

    private suspend fun applyRefreshedClient(active: Session, result: ClientLogin.Result) {
        lastClientRefreshFailAt = 0L
        val gsid = result.gsid.ifBlank { active.gsid }
        val cookie = result.cookie.ifBlank { active.cookie }
        val cookies = if (result.cookies.isEmpty()) active.cookies else result.cookies
        val effectiveFrom = result.clientFrom.ifBlank { active.clientFrom }
        store.updateClientSession(gsid, cookie, result.accessToken, result.expires, cookies, clientFrom = effectiveFrom)
        session = store.session()
        syncLikeAccountState()
        App.cache.clear()
        cachedConfig = null
        configCookie = null
        cachedConfigAt = 0L
        injectCookies(cookies)
        val known = store.accounts().firstOrNull { it.uid == active.uid }
        if (known != null) {
            store.saveAccount(
                known.copy(
                    cookie = cookie,
                    gsid = gsid,
                    gsidAt = currentTimeMillis(),
                    clientFrom = effectiveFrom,
                )
            )
        }
    }

    /** 手动触发一次 Share `gsid` 续签，成功返回 null，失败返回原因。 */
    suspend fun refreshClientSessionNow(): String? {
        val active = session ?: return "当前未登录"
        if (active.loginType != LOGIN_TYPE_CLIENT || active.gsid.isBlank()) {
            return "当前为网页登录，请改用客户端登录以获取长期 gsid"
        }
        return runCatching {
            if (refreshClientSession(force = true, bypassCooldown = true)) null else "续签失败，请稍后重试或重新登录"
        }.getOrElse { it.message ?: "续签失败" }
    }

    /**
     * 冷启动时顺手续一次登录态：
     * - 客户端会话（`gsid`）：距上次换 Cookie 超过 [GSID_TTL_MS] 时静默换一套新表；
     * - 网页会话：像浏览器一样打开一次 `m.weibo.cn` 刷新短命 cookie，最后把表灌回 WebView。
     */
    suspend fun refreshSessionIfStale() {
        val active = session ?: return
        if (active.loginType == LOGIN_TYPE_CLIENT && active.gsid.isNotBlank()) {
            if (currentTimeMillis() - active.gsidAt >= GSID_TTL_MS) {
                refreshClientSession(force = true, bypassCooldown = true)
            }
        } else if (active.loggedIn) {
            webHeartbeat(active)
        }
        injectCookies(session?.cookies.orEmpty())
    }

    /** 隔几小时才真的打一次，冷启动频繁也不会反复请求。 */
    private suspend fun webHeartbeat(active: Session) {
        if (currentTimeMillis() - active.savedAt < WEB_HEARTBEAT_MS) return
        runCatching { Api.getHtml("https://m.weibo.cn/", active.cookie) }
    }

    private val longTextCache = SynchronizedMap<String, JSONObject>()

    private fun extractExtendLongContent(ext: JSONObject?): String {
        if (ext == null) return ""
        val payload = ext.optJSONObject("data") ?: ext
        return payload.str("longTextContent")
            .ifBlank { ext.str("longTextContent") }
            .ifBlank { extractLongTextContent(payload).orEmpty() }
            .ifBlank { extractLongTextContent(ext).orEmpty() }
    }

    private fun applyExtendPayload(target: JSONObject, ext: JSONObject) {
        val payload = ext.optJSONObject("data") ?: ext
        val longContent = extractExtendLongContent(ext)
        if (longContent.isNotBlank()) {
            val longObj = (target.optJSONObject("longText") ?: JSONObject()).apply {
                put("longTextContent", longContent)
            }
            target.put("longText", longObj)
        }
        val extUrls = payload.optJSONArray("url_struct")
            ?: ext.optJSONArray("url_struct")
            ?: payload.optJSONObject("longText")?.optJSONArray("url_struct")
        if (extUrls != null && extUrls.length() > 0) {
            val existing = target.optJSONArray("url_struct")
            if (existing == null || existing.length() == 0) {
                target.put("url_struct", extUrls)
            } else {
                val merged = JSONArray()
                for (i in 0 until existing.length()) merged.put(existing.opt(i))
                for (i in 0 until extUrls.length()) merged.put(extUrls.opt(i))
                target.put("url_struct", merged)
            }
        }
        val extTopics = payload.optJSONArray("topic_struct")
            ?: ext.optJSONArray("topic_struct")
            ?: payload.optJSONObject("longText")?.optJSONArray("topic_struct")
        if (extTopics != null && extTopics.length() > 0) {
            val existing = target.optJSONArray("topic_struct")
            if (existing == null || existing.length() == 0) {
                target.put("topic_struct", extTopics)
            } else {
                val merged = JSONArray()
                for (i in 0 until existing.length()) merged.put(existing.opt(i))
                for (i in 0 until extTopics.length()) merged.put(extTopics.opt(i))
                target.put("topic_struct", merged)
            }
        }
        if (target.optJSONObject("page_info") == null) {
            val extPage = payload.optJSONObject("page_info") ?: ext.optJSONObject("page_info")
            if (extPage != null) target.put("page_info", extPage)
        }
    }

    private suspend fun fetchLongTextExtend(id: String, mid: String): JSONObject? {
        if (isClientChannel()) {
            val containerExt = try {
                containerGet("statuses/extend", mapOf("id" to id))
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                null
            }
            if (extractExtendLongContent(containerExt).isNotBlank()) return containerExt
        }

        val cookieStr = cookie()
        if (!cookieStr.isNullOrBlank()) {
            val mobileExt = try {
                get(Api.url("https://m.weibo.cn/statuses/extend", mapOf("id" to id)), cookieStr, force = true)
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                null
            }
            if (extractExtendLongContent(mobileExt).isNotBlank()) return mobileExt
        }

        val deskCookie = desktopCookieOrNull()
        val queryId = mid.ifBlank { id }
        if (!deskCookie.isNullOrBlank() && queryId.isNotBlank()) {
            val deskExt = try {
                Api.getDesktop(
                    Api.url("https://weibo.com/ajax/statuses/longtext", mapOf("id" to queryId)),
                    deskCookie,
                )
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                null
            }
            if (extractExtendLongContent(deskExt).isNotBlank()) return deskExt
        }

        val visitor = try {
            visitorFor(null).takeIf { it.isNotBlank() }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            null
        }
        if (visitor != null && visitor != cookieStr) {
            val visitorMobileExt = try {
                Api.get(Api.url("https://m.weibo.cn/statuses/extend", mapOf("id" to id)), visitor, force = true)
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                null
            }
            if (extractExtendLongContent(visitorMobileExt).isNotBlank()) return visitorMobileExt
        }
        if (visitor != null && visitor != deskCookie && queryId.isNotBlank()) {
            val visitorDeskExt = try {
                Api.getDesktop(
                    Api.url("https://weibo.com/ajax/statuses/longtext", mapOf("id" to queryId)),
                    visitor,
                )
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                null
            }
            if (extractExtendLongContent(visitorDeskExt).isNotBlank()) return visitorDeskExt
        }
        return null
    }

    private fun collectMissingLongTextCandidates(
        roots: List<JSONObject>,
        force: Boolean = false,
    ): List<Pair<String, JSONObject>> {
        if (!isClientChannel() || roots.isEmpty()) return emptyList()
        val candidates = ArrayList<Pair<String, JSONObject>>()
        val seenIds = HashSet<String>()
        fun collect(obj: JSONObject?) {
            if (obj == null || obj.isPromotedStatus()) return
            val id = obj.str("idstr").ifBlank { obj.str("id") }.ifBlank { obj.str("mid") }
            val needsExtend = hasLongTextFlag(obj) &&
                extractLongTextContent(obj).isNullOrBlank()
            if (id.isNotBlank() && needsExtend && seenIds.add(id)) {
                val cached = if (!force) longTextCache[id] else null
                if (cached != null) {
                    applyExtendPayload(obj, cached)
                } else {
                    candidates.add(id to obj)
                }
            }
        }
        for (root in roots) {
            collect(root)
            collect(root.optJSONObject("retweeted_status"))
        }
        return candidates
    }

    private fun applyCachedLongTextArray(arr: JSONArray?) {
        if (!isClientChannel() || arr == null || arr.length() == 0) return
        val list = ArrayList<JSONObject>(arr.length())
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(list::add)
        }
        collectMissingLongTextCandidates(list, force = false)
    }

    private fun extractMblogsFromCardsRoot(root: JSONObject?): List<JSONObject> {
        if (!isClientChannel() || root == null) return emptyList()
        val mblogs = ArrayList<JSONObject>()
        fun walk(node: Any?) {
            when (node) {
                is JSONObject -> {
                    if (node.str("category").equals("feed", ignoreCase = true)) {
                        val payload = node.optJSONObject("data")
                        (payload?.optJSONObject("mblog") ?: payload)?.let(mblogs::add)
                        return
                    }
                    node.optJSONObject("mblog")?.let(mblogs::add)
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        if (k != "mblog") walk(node.opt(k))
                    }
                }
                is JSONArray -> for (i in 0 until node.length()) walk(node.opt(i))
            }
        }
        walk(root.optJSONArray("cards") ?: root.optJSONObject("data")?.optJSONArray("cards"))
        walk(root.optJSONArray("items") ?: root.optJSONObject("data")?.optJSONArray("items"))
        return mblogs
    }

    private fun applyCachedLongTextCardsRoot(root: JSONObject?) {
        val mblogs = extractMblogsFromCardsRoot(root)
        if (mblogs.isNotEmpty()) collectMissingLongTextCandidates(mblogs, force = false)
    }

    private suspend fun enrichContainerLongTextObjects(roots: List<JSONObject>, force: Boolean = false) {
        val candidates = collectMissingLongTextCandidates(roots, force = force)
        if (candidates.isEmpty()) return
        coroutineScope {
            val gate = Semaphore(6)
            candidates.map { (id, target) ->
                async {
                    gate.withPermit {
                        val mid = target.str("mid").ifBlank { target.str("mblogid") }
                        val ext = fetchLongTextExtend(id, mid)
                        if (ext != null) {
                            if (extractExtendLongContent(ext).isNotBlank()) {
                                if (longTextCache.size > 200) longTextCache.clear()
                                longTextCache[id] = ext
                            }
                            applyExtendPayload(target, ext)
                        }
                    }
                }
            }.awaitAll()
        }
    }

    private suspend fun enrichContainerLongTextArray(arr: JSONArray?) {
        if (!isClientChannel() || arr == null || arr.length() == 0) return
        val list = ArrayList<JSONObject>(arr.length())
        for (i in 0 until arr.length()) {
            arr.optJSONObject(i)?.let(list::add)
        }
        enrichContainerLongTextObjects(list)
    }

    private suspend fun enrichContainerLongTextCardsRoot(root: JSONObject?) {
        val mblogs = extractMblogsFromCardsRoot(root)
        if (mblogs.isNotEmpty()) enrichContainerLongTextObjects(mblogs)
    }

    private fun shouldFilterOutOfOrderFollowPromoted(): Boolean =
        !App.isSettingsReady() || !App.settings.showFollowFeedPromotedTop

    private fun parseContainerStatusPage(
        root: JSONObject,
        boundaryId: String? = null,
        requireFollowedAuthor: Boolean = false,
    ): FeedPage {
        val arr = root.optJSONArray("statuses") ?: JSONArray()
        applyCachedLongTextArray(arr)
        val rawItems = statusesOf(
            arr = arr,
            requireFollowedAuthor = requireFollowedAuthor,
            selfUid = session?.uid,
            filterOutOfOrderFollowPromoted = shouldFilterOutOfOrderFollowPromoted(),
        )
        val items = if (boundaryId.isNullOrBlank()) rawItems else rawItems.filter { it.id != boundaryId }
        val cursor = root.str("next_cursor_str")
            .ifBlank { root.str("next_cursor") }
            .ifBlank { root.str("max_id") }
            .takeIf { it.isNotBlank() && it != "0" && it != boundaryId }
            ?: items.lastOrNull()?.id?.takeIf { items.size >= 5 }
        return FeedPage(items, cursor)
    }

    private suspend fun clientHotTimeline(
        groupId: String,
        cursor: String?,
        lat: String? = null,
        lon: String? = null,
    ): FeedPage {
        val params = LinkedHashMap<String, String?>()
        params["group_id"] = groupId
        params["refresh_type"] = hotTimelineRefreshType(cursor)
        params["count"] = "15"
        params["isGetLongText"] = "1"
        if (!lat.isNullOrBlank() && !lon.isNullOrBlank()) {
            params["lat"] = lat
            params["lon"] = lon
        }
        if (!cursor.isNullOrBlank()) params["max_id"] = cursor
        val root = containerGet("statuses/unread_hot_timeline", params)
        val arr = root.optJSONArray("statuses") ?: JSONArray()
        applyCachedLongTextArray(arr)
        val items = statusesOf(arr)
        val next = extractHotTimelineNextCursor(root, cursor)
        return FeedPage(items, next)
    }

    suspend fun container(
        cid: String,
        sinceId: String? = null,
        extra: Map<String, String> = emptyMap(),
        force: Boolean = false,
        cookie: String? = this.cookie(),
        allowClientChannel: Boolean = true,
        fallbackPage: Int? = null,
        allowVisitorFallback: Boolean = true,
        onRawRoot: ((JSONObject) -> Unit)? = null,
    ): FeedPage {
        fun applyPageFallback(parsed: FeedPage, root: JSONObject?): FeedPage {
            if (parsed.sinceId != null || fallbackPage == null) return parsed
            val nextCursor = extractContainerPageFallbackCursor(root, fallbackPage, parsed.items.isNotEmpty())
            return if (nextCursor != null) parsed.copy(sinceId = nextCursor) else parsed
        }
        val preserveAuthorUid = extractProfileContainerUid(cid)
        val trimmedCid = cid.trim()
        val filterPromoted = !trimmedCid.startsWith("230869") && !trimmedCid.startsWith("230267")
        if (allowClientChannel && isClientChannel() && (cookie == null || cookie == this.cookie())) {
            if (cid == "102803" && extra.isEmpty()) {
                val hot = try {
                    clientHotTimeline(groupId = "102803", cursor = sinceId)
                } catch (e: Throwable) {
                    if (e is CancellationException || !isAuthRejection(e)) throw e
                    null
                }
                if (hot != null) return hot
            } else {
                val params = LinkedHashMap<String, String?>()
                params["containerid"] = cid
                if (!sinceId.isNullOrBlank()) params["since_id"] = sinceId
                extra.forEach { (k, v) -> params[k] = v }
                val root = try {
                    if (cid.startsWith("100103")) {
                        containerSearchAll(params)
                    } else {
                        containerGet("cardlist", params)
                    }
                } catch (e: Throwable) {
                    // 客户端会话被风控拦截时，公开容器回落到下面按网页/访客身份读取。
                    if (isPrivateContainerId(cid) || !isAuthRejection(e)) throw e
                    null
                }
                if (root != null) {
                    applyCachedLongTextCardsRoot(root)
                    return applyPageFallback(
                        parseContainerCards(root, preserveAuthorUid = preserveAuthorUid, filterPromoted = filterPromoted),
                        root,
                    )
                }
            }
        }
        val params = LinkedHashMap<String, String?>()
        params["containerid"] = cid
        if (!sinceId.isNullOrBlank()) params["since_id"] = sinceId
        params.putAll(extra)
        val mobileResult = runCatching {
            val root = get(
                url = Api.url("https://m.weibo.cn/api/container/getIndex", params),
                cookie = cookie,
                force = force,
                allowVisitorFallback = allowVisitorFallback,
            )
            onRawRoot?.invoke(root)
            val page = applyPageFallback(
                parseCards(root, preserveAuthorUid = preserveAuthorUid, filterPromoted = filterPromoted),
                root,
            )
            val ok = root.optInt("ok", 1)
            if (page.items.isEmpty() && ok != 1) {
                val message = root.str("msg").ifBlank { "加载失败" }
                if (ok == -100) {
                    throw ApiException(
                        message.takeIf { it != "加载失败" } ?: "微博移动端登录凭证受限（ok:-100），请重试或重新登录",
                        errno = "-100",
                    )
                }
                if (message.contains("还没有内容") || message.contains("暂无")) {
                    FeedPage(emptyList(), null)
                } else {
                    throw ApiException(message)
                }
            } else {
                page
            }
        }
        val page = mobileResult.getOrNull()
        if (page != null && (page.items.isNotEmpty() || cid != "102803" || extra.isNotEmpty())) {
            return page
        }
        if (cid == "102803" && extra.isEmpty() && (cookie == null || cookie == this.cookie())) {
            return desktopHotTimeline(groupId = "102803", containerId = "102803", maxId = sinceId)
        }
        throw mobileResult.exceptionOrNull()!!
    }

    /**
     * The "关注" feed. 客户端登录走容器 `statuses/friends/timeline`，网页登录走 `/feed/friends`，
     * 遇风控拦截（如 HTTP 432）且具备桌面 Cookie 时自动回落桌面端 `ajax/feed/friendstimeline`。
     */
    suspend fun friends(maxId: String? = null, force: Boolean = false): FeedPage {
        if (maxId?.startsWith("ft:") == true) {
            return desktopFriendsTimeline(maxId)
        }
        if (isClientChannel()) {
            val params = LinkedHashMap<String, String?>()
            params["count"] = "20"
            params["isGetLongText"] = "1"
            if (!maxId.isNullOrBlank()) params["max_id"] = maxId
            try {
                val root = containerGet("statuses/friends/timeline", params)
                return parseContainerStatusPage(root, maxId, requireFollowedAuthor = true)
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e) || !maxId.isNullOrBlank()) throw e
                val attempts = mutableListOf("客户端" to e)
                if (hasDesktopCookie()) {
                    val deskRes = runCatching { desktopFriendsTimeline(null) }
                        .onFailure { if (it is CancellationException) throw it }
                    deskRes.getOrNull()?.let { return it }
                    deskRes.exceptionOrNull()?.let { attempts.add("桌面端" to it) }
                }
                return try {
                    statusFeed("https://m.weibo.cn/feed/friends", maxId, force, requireFollowedAuthor = true)
                } catch (mobileErr: Throwable) {
                    if (mobileErr is CancellationException) throw mobileErr
                    attempts.add("移动端" to mobileErr)
                    throw enrichFallbackFailure(e, attempts, loginModeLabel())
                }
            }
        }
        return try {
            statusFeed("https://m.weibo.cn/feed/friends", maxId, force, requireFollowedAuthor = true)
        } catch (e: Throwable) {
            if (e is CancellationException || !isAuthRejection(e) || !maxId.isNullOrBlank() || !hasDesktopCookie()) throw e
            try {
                desktopFriendsTimeline(null)
            } catch (deskErr: Throwable) {
                if (deskErr is CancellationException) throw deskErr
                throw enrichFallbackFailure(e, listOf("移动端" to e, "桌面端" to deskErr), loginModeLabel())
            }
        }
    }

    private suspend fun desktopFriendsTimeline(cursor: String?): FeedPage {
        val rawCursor = cursor?.removePrefix("ft:")?.takeIf { it.isNotBlank() }
        val params = LinkedHashMap<String, String?>()
        params["is_all"] = "1"
        params["count"] = "20"
        if (!rawCursor.isNullOrBlank()) params["max_id"] = rawCursor
        val root = desktopGetAuthenticated(Api.url("https://weibo.com/ajax/feed/friendstimeline", params))
        val page = parseDesktopTimeline(root, requireFollowedAuthor = true)
        return page.copy(sinceId = page.sinceId?.let { "ft:$it" })
    }

    /** The "好友圈" feed: 客户端登录走 `groups/timeline`（`10009<uid>`），网页登录优先桌面端 `groupstimeline` 再回落 `/feed/circle`。 */
    suspend fun circle(maxId: String? = null, force: Boolean = false): FeedPage {
        if (maxId?.startsWith("cg:") == true) {
            val gid = circleGroupId(force) ?: throw ApiException("未找到好友圈分组")
            val page = desktopGroupFeed(gid, maxId.removePrefix("cg:"))
            return withPrefixedCursor(page, "cg:")
        }
        if (isClientChannel()) {
            val uid = session?.uid.orEmpty()
            val params = LinkedHashMap<String, String?>()
            params["list_id"] = "10009$uid"
            params["count"] = GROUP_FEED_PAGE_SIZE.toString()
            params["isGetLongText"] = "1"
            if (!maxId.isNullOrBlank()) params["max_id"] = maxId
            try {
                val root = containerGet("groups/timeline", params)
                return parseContainerStatusPage(root, maxId, requireFollowedAuthor = true)
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e) || !maxId.isNullOrBlank()) throw e
                val attempts = mutableListOf("客户端" to e)
                val gid = if (hasDesktopCookie()) runCatching { circleGroupId(force) }.getOrNull() else null
                if (!gid.isNullOrBlank()) {
                    val deskRes = runCatching { withPrefixedCursor(desktopGroupFeed(gid, null), "cg:") }
                        .onFailure { if (it is CancellationException) throw it }
                    deskRes.getOrNull()?.let { return it }
                    deskRes.exceptionOrNull()?.let { attempts.add("桌面端" to it) }
                }
                return try {
                    statusFeed("https://m.weibo.cn/feed/circle", maxId, force, requireFollowedAuthor = true)
                } catch (mobileErr: Throwable) {
                    if (mobileErr is CancellationException) throw mobileErr
                    attempts.add("移动端" to mobileErr)
                    throw enrichFallbackFailure(e, attempts, loginModeLabel())
                }
            }
        }
        if (hasDesktopCookie()) {
            val gid = runCatching { circleGroupId(force) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            if (!gid.isNullOrBlank()) {
                val deskRes = runCatching { withPrefixedCursor(desktopGroupFeed(gid, maxId), "cg:") }
                    .onFailure { if (it is CancellationException) throw it }
                deskRes.getOrNull()?.let { return it }
                val deskErr = deskRes.exceptionOrNull()
                if (deskErr != null && !maxId.isNullOrBlank()) throw deskErr
                return try {
                    statusFeed("https://m.weibo.cn/feed/circle", maxId, force, requireFollowedAuthor = true)
                } catch (mobileErr: Throwable) {
                    if (mobileErr is CancellationException) throw mobileErr
                    if (deskErr != null) {
                        throw enrichFallbackFailure(deskErr, listOf("桌面端" to deskErr, "移动端" to mobileErr), loginModeLabel())
                    }
                    throw mobileErr
                }
            }
        }
        return statusFeed("https://m.weibo.cn/feed/circle", maxId, force, requireFollowedAuthor = true)
    }

    /**
     * The "特别关注" feed.
     *
     * 优先直连服务端原生分组时间线（客户端 `groups/timeline` / 桌面端 `ajax/feed/groupstimeline`），
     * 保证完整覆盖全部特别关注成员并支持 `max_id` 续翻；仅在分组流不可用时回落 `byUsers`
     * （完整翻页拉取成员名单）。桌面端游标统一加 `sg:` 前缀，避免跨通道混传。
     */
    suspend fun special(maxId: String? = null, force: Boolean = false): FeedPage {
        val localUids = FollowTags.uids(FollowTag.Special)
        if (maxId?.startsWith(SPECIAL_DESKTOP_CURSOR_PREFIX) == true) {
            val gid = specialGroupId(force = false) ?: DEFAULT_SPECIAL_GROUP_ID
            return withSpecialDesktopCursor(desktopGroupFeed(gid, maxId.removePrefix(SPECIAL_DESKTOP_CURSOR_PREFIX)))
        }
        if (isClientChannel()) {
            val gid = specialGroupId(force) ?: DEFAULT_SPECIAL_GROUP_ID
            val params = LinkedHashMap<String, String?>()
            params["list_id"] = gid
            params["count"] = GROUP_FEED_PAGE_SIZE.toString()
            params["isGetLongText"] = "1"
            if (!maxId.isNullOrBlank()) params["max_id"] = maxId
            val primary = try {
                parseContainerStatusPage(containerGet("groups/timeline", params), maxId, requireFollowedAuthor = true)
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e) || !maxId.isNullOrBlank()) throw e
                val attempts = mutableListOf("客户端" to e)
                if (hasDesktopCookie()) {
                    val deskRes = runCatching { withSpecialDesktopCursor(desktopGroupFeed(gid, null)) }
                        .onFailure { if (it is CancellationException) throw it }
                    deskRes.getOrNull()?.let { return mergeLocalSpecial(it, maxId, force, localUids) }
                    deskRes.exceptionOrNull()?.let { attempts.add("桌面端" to it) }
                }
                val fallbackRes = runCatching {
                    byUsers(specialFollowUids(force) + localUids, maxId, force)
                }.onFailure { if (it is CancellationException) throw it }
                fallbackRes.getOrNull()?.takeIf { it.items.isNotEmpty() }?.let { return it }
                fallbackRes.exceptionOrNull()?.let { attempts.add("移动端" to it) }
                throw enrichFallbackFailure(e, attempts, loginModeLabel())
            }
            return mergeLocalSpecial(primary, maxId, force, localUids)
        }
        if (hasDesktopCookie()) {
            val gid = specialGroupId(force) ?: DEFAULT_SPECIAL_GROUP_ID
            val deskRes = runCatching { withSpecialDesktopCursor(desktopGroupFeed(gid, maxId)) }
                .onFailure { if (it is CancellationException) throw it }
            deskRes.getOrNull()?.let { return mergeLocalSpecial(it, maxId, force, localUids) }
            val deskErr = deskRes.exceptionOrNull()
            if (deskErr != null && !maxId.isNullOrBlank()) throw deskErr
            val fallbackRes = runCatching {
                byUsers(specialFollowUids(force) + localUids, maxId, force)
            }.onFailure { if (it is CancellationException) throw it }
            fallbackRes.getOrNull()?.let { return it }
            val fallbackErr = fallbackRes.exceptionOrNull()
            if (deskErr != null && fallbackErr != null) {
                throw enrichFallbackFailure(deskErr, listOf("桌面端" to deskErr, "移动端" to fallbackErr), loginModeLabel())
            }
            if (deskErr != null) throw deskErr
            if (fallbackErr != null) throw fallbackErr
        }
        return byUsers(specialFollowUids(force) + localUids, maxId, force)
    }

    private suspend fun mergeLocalSpecial(
        page: FeedPage,
        maxId: String?,
        force: Boolean,
        localUids: List<String>,
    ): FeedPage {
        if (!maxId.isNullOrBlank() || localUids.isEmpty()) return page
        val extra = runCatching { byUsers(localUids.toSet(), maxId = null, force = force) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull() ?: return page
        return mergeFeedPagesDescending(page, extra.items)
    }

    /**
     * 「悄悄关注」：优先接入服务端原生「悄悄关注」分组时间线（`groups/timeline` / `ajax/feed/groupstimeline`，
     * 严禁启用 `requireFollowedAuthor`，因为悄悄关注作者在服务端返回 `following=false`），
     * 本机标记的悄悄关注则走优化后的多主页合并引擎，避免旧 `byUsers` 截断与无法续翻。
     */
    suspend fun secret(maxId: String? = null, force: Boolean = false): FeedPage {
        val localUids = FollowTags.uids(FollowTag.Secret)
        if (guest || maxId?.startsWith(SECRET_LOCAL_CURSOR_PREFIX) == true) {
            val clean = maxId?.removePrefix(SECRET_LOCAL_CURSOR_PREFIX)
            return withPrefixedCursor(
                mergedProfileFeeds(streamKey = "secret", uids = localUids, maxId = clean, force = force),
                SECRET_LOCAL_CURSOR_PREFIX,
            )
        }
        if (maxId?.startsWith(SECRET_DESKTOP_CURSOR_PREFIX) == true) {
            val gid = secretGroupId(force = false) ?: throw ApiException("未找到悄悄关注分组")
            return withPrefixedCursor(
                desktopGroupFeed(gid, maxId.removePrefix(SECRET_DESKTOP_CURSOR_PREFIX), requireFollowedAuthor = false),
                SECRET_DESKTOP_CURSOR_PREFIX,
            )
        }
        val gid = secretGroupId(force)
        var serverPage: FeedPage? = null
        var serverError: Throwable? = null
        if (isClientChannel() && !gid.isNullOrBlank()) {
            val params = LinkedHashMap<String, String?>()
            params["list_id"] = gid
            params["count"] = GROUP_FEED_PAGE_SIZE.toString()
            params["isGetLongText"] = "1"
            if (!maxId.isNullOrBlank()) params["max_id"] = maxId
            try {
                serverPage = parseContainerStatusPage(containerGet("groups/timeline", params), maxId, requireFollowedAuthor = false)
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                serverError = e
                if (isAuthRejection(e) && maxId.isNullOrBlank() && hasDesktopCookie()) {
                    val deskRes = runCatching {
                        withPrefixedCursor(desktopGroupFeed(gid, null, requireFollowedAuthor = false), SECRET_DESKTOP_CURSOR_PREFIX)
                    }.onFailure { if (it is CancellationException) throw it }
                    deskRes.getOrNull()?.let {
                        serverPage = it
                        serverError = null
                    }
                    deskRes.exceptionOrNull()?.let { serverError = it }
                }
            }
        } else if (hasDesktopCookie() && !gid.isNullOrBlank()) {
            val deskRes = runCatching {
                withPrefixedCursor(desktopGroupFeed(gid, maxId, requireFollowedAuthor = false), SECRET_DESKTOP_CURSOR_PREFIX)
            }.onFailure { if (it is CancellationException) throw it }
            serverPage = deskRes.getOrNull()
            serverError = deskRes.exceptionOrNull()
        }

        if (maxId.isNullOrBlank()) {
            val page = serverPage
            if (page != null && page.items.isNotEmpty()) {
                if (localUids.isEmpty()) return page
                val extra = runCatching {
                    mergedProfileFeeds(streamKey = "secret_local", uids = localUids, maxId = null, force = force)
                }.onFailure { if (it is CancellationException) throw it }.getOrNull()
                return if (extra == null || extra.items.isEmpty()) page else mergeFeedPagesDescending(page, extra.items)
            }
            if (localUids.isNotEmpty()) {
                return withPrefixedCursor(
                    mergedProfileFeeds(streamKey = "secret", uids = localUids, maxId = null, force = force),
                    SECRET_LOCAL_CURSOR_PREFIX,
                )
            }
            val missingGroup = serverError?.message.orEmpty().contains("这个分组已经不存在了")
            if (missingGroup) return FeedPage(emptyList(), null)
        }
        serverPage?.let { return it }
        serverError?.let { throw it }
        return FeedPage(emptyList(), null)
    }

    @Volatile
    private var cachedFollowGroups: List<FollowGroup> = emptyList()

    @Volatile
    private var cachedFollowGroupsAt: Long = 0L

    @Volatile
    private var cachedCircleGroupId: String? = null

    @Volatile
    private var cachedSpecialGroupId: String? = null

    @Volatile
    private var cachedSecretGroupId: String? = null

    @Volatile
    internal var followedSuperTopicForceClientUid: String? = null

    internal val followedSuperTopicClientSinceIds = SynchronizedMap<Int, String>()

    private val tagFeedBuffers = SynchronizedMap<String, Map<String, List<Status>>>()

    private suspend fun fetchDesktopAllGroups(): JSONObject =
        if (isClientChannel()) {
            try {
                containerGet("groups/allgroups")
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e) || !hasDesktopCookie()) throw e
                desktopGetAuthenticated(
                    Api.url(
                        "https://weibo.com/ajax/feed/allGroups",
                        mapOf("is_new_segment" to "1", "fetch_hot" to "1"),
                    ),
                )
            }
        } else {
            desktopGetAuthenticated(
                Api.url(
                    "https://weibo.com/ajax/feed/allGroups",
                    mapOf("is_new_segment" to "1", "fetch_hot" to "1"),
                ),
            )
        }

    /**
     * 账号里的自建关注分组。
     *
     * 列表在网页版 `ajax/feed/allGroups` 里：「我的分组」是自建分组，「默认分组」放着特别关注、
     * 互相关注这类固定组（这两个已经有单独入口，这里跳过）。纯本地模式拿不到分组，返回空表。
     */
    suspend fun followGroups(force: Boolean = false): List<FollowGroup> {
        if (guest) return emptyList()
        val fresh = currentTimeMillis() - cachedFollowGroupsAt < FOLLOW_GROUPS_TTL_MS
        if (!force && fresh) return cachedFollowGroups
        val root = fetchDesktopAllGroups()
        val groups = parseFollowGroups(root)
        cachedFollowGroups = groups
        cachedFollowGroupsAt = currentTimeMillis()
        cachedCircleGroupId = findGroupIdByTitle(root, "好友圈", "互相关注")
        cachedSpecialGroupId = findGroupIdByTitle(root, "特别关注")
        cachedSecretGroupId = findGroupIdByTitle(root, "悄悄关注")
        return groups
    }

    private fun parseDesktopTimeline(
        root: JSONObject,
        requireFollowedAuthor: Boolean = false,
    ): FeedPage {
        val statuses = root.optJSONArray("statuses") ?: JSONArray()
        val items = statusesOf(
            arr = statuses,
            requireFollowedAuthor = requireFollowedAuthor,
            selfUid = session?.uid,
            filterOutOfOrderFollowPromoted = shouldFilterOutOfOrderFollowPromoted(),
        )
        if (items.isEmpty() && root.optInt("ok", 1) != 1) {
            // 网页版两种字段名都出现过：老接口回 msg，新接口回 message。
            val message = root.str("msg").ifBlank { root.str("message") }.ifBlank { "加载失败" }
            if (message.contains("还没有") || message.contains("暂无")) return FeedPage(emptyList(), null)
            throw ApiException(message)
        }
        // 到底时 max_id / since_id 回 0，0 不能再当游标发回去。
        val cursor = root.str("max_id")
            .ifBlank { root.optJSONObject("data")?.str("since_id").orEmpty() }
            .takeIf { it.isNotBlank() && it != "0" }
        return FeedPage(items, cursor)
    }

    /**
     * 某个关注分组的时间线。
     *
     * 走网页版「我的分组」的那条流（`ajax/feed/groupstimeline`）：它是按分组整体排序的，
     * 翻页游标在 `max_id`（部分响应放在 `data.since_id`）。卡片的配图、视频字段
     * [Status.from] 都认，和别处那条流看到的是同一套结构。
     */
    suspend fun groupFeed(gid: String, maxId: String? = null): FeedPage {
        if (gid.isBlank()) return FeedPage(emptyList(), null)
        val desktopCursor = maxId?.startsWith("dg:") == true
        if (isClientChannel() && !desktopCursor) {
            val params = LinkedHashMap<String, String?>()
            params["list_id"] = gid
            params["count"] = GROUP_FEED_PAGE_SIZE.toString()
            params["isGetLongText"] = "1"
            if (!maxId.isNullOrBlank()) params["max_id"] = maxId
            try {
                return parseContainerStatusPage(containerGet("groups/timeline", params), maxId, requireFollowedAuthor = true)
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e) || !maxId.isNullOrBlank() || !hasDesktopCookie()) {
                    throw e
                }
            }
        }
        val cleanMaxId = maxId?.removePrefix("dg:")
        val page = desktopGroupFeed(gid, cleanMaxId)
        return if (isClientChannel() && page.sinceId != null) {
            page.copy(sinceId = "dg:${page.sinceId}")
        } else {
            page
        }
    }

    private suspend fun desktopGroupFeed(
        gid: String,
        maxId: String?,
        requireFollowedAuthor: Boolean = true,
    ): FeedPage {
        val params = LinkedHashMap<String, String?>()
        params["list_id"] = gid
        params["refresh"] = "4"
        params["fast_refresh"] = "1"
        params["count"] = GROUP_FEED_PAGE_SIZE.toString()
        if (!maxId.isNullOrBlank()) params["max_id"] = maxId
        val root = try {
            desktopGetAuthenticated(Api.url("https://weibo.com/ajax/feed/groupstimeline", params))
        } catch (e: ApiHttpException) {
            // 分组在网页版被删掉之后，这个 gid 会回 400「列表不存在」。
            val message = runCatching { JSONObject(e.body).str("message", "") }.getOrDefault("")
            if (message.contains("列表不存在")) throw ApiException("这个分组已经不存在了，在「更多」里换一个")
            throw e
        }
        return parseDesktopTimeline(root, requireFollowedAuthor = requireFollowedAuthor)
    }

    /**
     * 多人主页时间线合并引擎：
     * - 使用当前账号时走 `userStatuses()`（客户端/桌面端/移动端自动兜底，继承 C12）。
     * - 溢出条数按 `streamKey + uid` 暂存在内存缓冲池，翻下一页优先消费缓冲避免重拉。
     * - 超时或单人请求失败不标记为已到底，留待后续翻页自动补拉。
     */
    private suspend fun mergedProfileFeeds(
        streamKey: String,
        uids: List<String>,
        maxId: String?,
        force: Boolean,
        customAccount: Account? = null,
    ): FeedPage {
        if (uids.isEmpty()) return FeedPage(emptyList(), null)
        val isFirstPage = maxId.isNullOrBlank()
        if (isFirstPage) tagFeedBuffers.remove(streamKey)
        val previous = parseTagCursorV2(maxId)
        val deadline = currentTimeMillis() + SPECIAL_REFRESH_BUDGET_MS
        val lock = Mutex()
        val pool = HashMap<String, MutableList<Status>>()
        if (!isFirstPage) {
            tagFeedBuffers[streamKey]?.forEach { (uid, buffered) ->
                if (buffered.isNotEmpty()) pool[uid] = buffered.toMutableList()
            }
        }
        val serverNextCursorByUid = HashMap<String, String?>()
        val serverExhaustedUids = HashSet<String>()

        suspend fun pull(targets: List<String>) {
            if (targets.isEmpty()) return
            coroutineScope {
                val permits = Semaphore(TAG_FEED_CONCURRENCY)
                targets.map { uid ->
                    async {
                        if (currentTimeMillis() > deadline) return@async
                        permits.withPermit {
                            if (currentTimeMillis() > deadline) return@withPermit
                            val serverCursor = lock.withLock {
                                if (uid in serverNextCursorByUid) serverNextCursorByUid[uid]
                                else previous[uid]?.serverCursor
                            }
                            val page = try {
                                if (customAccount == null) {
                                    userStatuses(uid = uid, sinceId = serverCursor, force = force)
                                } else {
                                    userStatusesForAccount(
                                        account = customAccount,
                                        uid = uid,
                                        sinceId = serverCursor,
                                        force = force,
                                    )
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Throwable) {
                                return@withPermit
                            }
                            lock.withLock {
                                val prevEmittedOldest = previous[uid]?.emittedOldestId?.toLongOrNull()
                                val items = if (prevEmittedOldest == null) {
                                    page.items
                                } else {
                                    page.items.filter { (it.id.toLongOrNull() ?: Long.MIN_VALUE) < prevEmittedOldest }
                                }
                                pool.getOrPut(uid) { ArrayList() }.addAll(items)
                                serverNextCursorByUid[uid] = page.sinceId
                                if (page.sinceId.isNullOrBlank()) {
                                    serverExhaustedUids.add(uid)
                                }
                            }
                        }
                    }
                }.awaitAll()
            }
        }

        val initialTargets = uids.filter { uid ->
            previous[uid]?.exhausted != true &&
                previous[uid]?.serverExhausted != true &&
                pool[uid].isNullOrEmpty()
        }
        pull(initialTargets)
        repeat(TAG_FEED_CATCHUP_ROUNDS - 1) {
            if (currentTimeMillis() > deadline) return@repeat
            val cut = tagFeedCut(pool, TAG_FEED_PAGE_SIZE) ?: return@repeat
            val behind = uids.filter { uid ->
                previous[uid]?.exhausted != true &&
                    previous[uid]?.serverExhausted != true &&
                    uid !in serverExhaustedUids &&
                    !pool[uid].isNullOrEmpty() &&
                    (oldestStatusId(pool[uid]) ?: Long.MAX_VALUE) > cut
            }
            pull(behind)
        }

        val partitioned = partitionTagFeedPool(
            uids = uids,
            poolByUid = pool,
            previousCursors = previous,
            serverNextCursorByUid = serverNextCursorByUid,
            serverExhaustedUids = serverExhaustedUids,
            pageSize = TAG_FEED_PAGE_SIZE,
        )
        if (partitioned.remainingByUid.isEmpty()) {
            tagFeedBuffers.remove(streamKey)
        } else {
            tagFeedBuffers[streamKey] = partitioned.remainingByUid
        }
        return FeedPage(
            items = partitioned.pageItems,
            sinceId = if (partitioned.hasMore) encodeTagCursorV2(partitioned.nextCursors) else null,
        )
    }

    /**
     * 「本地关注」：把本机打了「本地」标记的人的主页时间线合并成一条能一直往下翻的流。
     */
    suspend fun localFollows(maxId: String? = null, force: Boolean = false): FeedPage {
        val customAccount = if (guest) {
            null
        } else {
            resolveLocalFollowAccount(App.settings.localFollowUid, session?.uid, store.accounts())
        }
        return mergedProfileFeeds(
            streamKey = "local",
            uids = FollowTags.uids(FollowTag.Local),
            maxId = maxId,
            force = force,
            customAccount = customAccount,
        )
    }

    private suspend fun userStatusesForAccount(
        account: Account,
        uid: String,
        sinceId: String?,
        force: Boolean,
    ): FeedPage {
        val hasAccountClient = account.gsid.isNotBlank() && account.uid.isNotBlank()
        val hasAccountDesktop = account.cookie.contains("SUB=")
        val currentPage = sinceId
            ?.takeIf { it.startsWith("pg:") }
            ?.removePrefix("pg:")
            ?.toIntOrNull()
            ?.coerceAtLeast(1)
            ?: 1
        fun applyContainerPageFallback(parsed: FeedPage, root: JSONObject?): FeedPage {
            if (parsed.sinceId != null) return parsed
            val fallbackCursor = extractContainerPageFallbackCursor(root, currentPage, parsed.items.isNotEmpty())
            return if (fallbackCursor != null) parsed.copy(sinceId = fallbackCursor) else parsed
        }
        var mobileHitLoginGate = false
        return resolveUserStatusesWithFallback(
            uid = uid,
            sinceId = sinceId,
            isClientChannel = hasAccountClient,
            preferDesktopForClient = hasAccountClient && hasAccountDesktop,
            allowDesktopFallbackOnContinuation = hasAccountDesktop,
            loginMode = "localFollow(${account.uid})",
            fetchClient = {
                val params = LinkedHashMap<String, String?>()
                params["containerid"] = "107603$uid"
                params["count"] = "20"
                params["isGetLongText"] = "1"
                if (sinceId?.startsWith("pg:") == true) {
                    params["page"] = currentPage.toString()
                } else if (!sinceId.isNullOrBlank()) {
                    params["since_id"] = sinceId
                }
                val accountProtocol = WeiboClientProtocol.resolveSessionProtocol(account.clientFrom)
                val root = ContainerApi.get(
                    path = "profile/statuses",
                    uid = account.uid,
                    gsid = account.gsid,
                    aid = ClientLogin.ensureAid(accountProtocol),
                    extra = params,
                    clientFrom = accountProtocol.from,
                )
                if (sinceId == null && isMobileLoginGateResponse(root)) {
                    mobileHitLoginGate = true
                }
                val cardParsed = applyContainerPageFallback(parseContainerCards(root, preserveAuthorUid = uid), root)
                if (cardParsed.items.isNotEmpty() || root.optJSONArray("statuses") == null) {
                    cardParsed
                } else {
                    val arr = root.optJSONArray("statuses")
                    if (arr != null) {
                        val next = listOf(
                            root.str("since_id"),
                            root.str("next_cursor"),
                            root.str("max_id"),
                            root.optJSONObject("cardlistInfo")?.str("since_id").orEmpty(),
                        ).map { it.trim() }
                            .firstOrNull { it.isNotBlank() && it != "0" && !it.equals("null", ignoreCase = true) }
                        applyContainerPageFallback(FeedPage(statusesOf(arr, preserveAuthorUid = uid), next), root)
                    } else {
                        cardParsed
                    }
                }
            },
            fetchMobile = {
                val extra = LinkedHashMap<String, String>()
                if (sinceId?.startsWith("pg:") == true) {
                    extra["page"] = currentPage.toString()
                }
                val cursorArg = if (sinceId?.startsWith("pg:") == true) null else sinceId
                container(
                    cid = "107603$uid",
                    sinceId = cursorArg,
                    extra = extra,
                    force = force,
                    cookie = account.cookie.ifBlank { null },
                    allowClientChannel = false,
                    fallbackPage = currentPage,
                    allowVisitorFallback = !hasAccountDesktop,
                    onRawRoot = { root ->
                        if (sinceId == null && isMobileLoginGateResponse(root)) {
                            mobileHitLoginGate = true
                        }
                    },
                )
            },
            fetchDesktop = {
                if (!hasAccountDesktop) return@resolveUserStatusesWithFallback null
                if (sinceId == null || sinceId.startsWith("wb:")) {
                    desktopUserStatuses(
                        uid = uid,
                        cursor = sinceId,
                        desk = account.cookie,
                        includeCurrentXsrf = false,
                    )
                } else {
                    collectDesktopUserStatusesAfterCutoff(
                        cutoffId = sinceId.toLongOrNull(),
                        excludeIds = emptySet(),
                        maxPages = 15,
                        fetchPage = { c ->
                            desktopUserStatuses(
                                uid = uid,
                                cursor = c,
                                desk = account.cookie,
                                includeCurrentXsrf = false,
                            )
                        },
                    )
                }
            },
            fetchPublicFallback = if (sinceId == null) {
                {
                    fetchPublicProfileFallback(
                        uid = uid,
                        feature = null,
                        force = force,
                        loginGateHit = mobileHitLoginGate,
                        hasAccountSession = hasAccountClient || hasAccountDesktop,
                        cookie = account.cookie.ifBlank { null },
                    )
                }
            } else {
                null
            },
        )
    }

    /**
     * 把一组人的微博拼成一条流。
     *
     * 先扫关注流，按原本的时间序把他们挑出来（这样和「全部」看到的是同一批卡片）；本机标记的
     * 人可能压根不在关注流里，所以再补一次各自的主页时间线，按 id 倒序去重。
     */
    private suspend fun byUsers(
        uids: Set<String>,
        maxId: String?,
        force: Boolean,
        cookie: String? = this.cookie(),
    ): FeedPage {
        if (uids.isEmpty()) return FeedPage(emptyList(), null)
        val kept = LinkedHashMap<String, Status>()
        var cursor = maxId
        var scanned = 0
        // 拼流要发好几次请求，网络半死时一路 25s 超时叠起来，下拉头会挂很久。给整轮一个预算，
        // 到点就用手上已有的返回：宁可比平时少几条，也不能让刷新看起来永远不结束。
        val deadline = currentTimeMillis() + SPECIAL_REFRESH_BUDGET_MS
        while (scanned < SPECIAL_SCAN_PAGES && kept.size < SPECIAL_PAGE_SIZE) {
            if (scanned > 0 && currentTimeMillis() > deadline) break
            val page = if (cookie == this.cookie()) {
                friends(cursor, force)
            } else {
                statusFeed("https://m.weibo.cn/feed/friends", cursor, force, cookie)
            }
            scanned++
            for (status in page.items) {
                val user = status.user ?: continue
                if (user.id in uids) kept[status.id] = status
            }
            cursor = page.sinceId
            if (cursor.isNullOrBlank()) break
        }
        if (kept.size < SPECIAL_PAGE_SIZE) {
            for (uid in uids.take(SPECIAL_DIRECT_USERS)) {
                if (currentTimeMillis() > deadline) break
                val page = runCatching {
                    filterUserStatusesPage(uid, container("107603$uid", force = force, cookie = cookie))
                }.getOrNull() ?: continue
                for (status in page.items) kept.putIfAbsent(status.id, status)
            }
        }
        val items = kept.values
            .sortedByDescending { it.id.toLongOrNull() ?: 0L }
            .take(SPECIAL_PAGE_SIZE * 2)
        return FeedPage(items, null)
    }

    @Volatile
    private var specialUids: Set<String> = emptySet()

    @Volatile
    private var specialUidsAt: Long = 0L

    /**
     * 特别关注名单。
     *
     * m.weibo.cn 没有现成的「特别关注」容器（231093_-_specialfollow 直接返回 ok:0），
     * 真名单在 weibo.com 的分组表里：先按标题找出「特别关注」这一组的 gid，再用
     * 231093_-_selfgroupfollow_-_<gid> 拉成员；这条挂了就退回分组时间线，只从里面挖 uid。
     */
    private suspend fun specialFollowUids(force: Boolean): Set<String> {
        val fresh = currentTimeMillis() - specialUidsAt < SPECIAL_UIDS_TTL_MS
        if (!force && fresh && specialUids.isNotEmpty()) return specialUids
        val ids = LinkedHashSet<String>()
        val gid = specialGroupId(force)
        if (!gid.isNullOrBlank()) {
            val deadline = currentTimeMillis() + SPECIAL_REFRESH_BUDGET_MS
            for (page in 1..SPECIAL_UIDS_MAX_PAGES) {
                if (page > 1 && currentTimeMillis() > deadline) break
                val pageIds = LinkedHashSet<String>()
                val res = runCatching {
                    val url = Api.url(
                        "https://m.weibo.cn/api/container/getIndex",
                        linkedMapOf<String, String?>(
                            "containerid" to "231093_-_selfgroupfollow_-_$gid",
                            "page" to page.toString(),
                        ),
                    )
                    collectUserIds(get(url, cookie(), force), pageIds)
                }.onFailure { if (it is CancellationException) throw it }
                if (res.isFailure) break
                val before = ids.size
                ids.addAll(pageIds)
                if (ids.size == before) break
            }
            if (ids.isEmpty() && hasDesktopCookie()) {
                runCatching {
                    val root = desktopGetAuthenticated(
                        Api.url(
                            "https://weibo.com/ajax/feed/groupstimeline",
                            mapOf("list_id" to gid, "count" to GROUP_FEED_PAGE_SIZE.toString()),
                        ),
                    )
                    collectStatusAuthorIds(root.optJSONArray("statuses"), ids)
                }.onFailure { if (it is CancellationException) throw it }
            }
        }
        if (ids.isNotEmpty()) {
            specialUids = ids
            specialUidsAt = currentTimeMillis()
        }
        return ids
    }

    /** weibo.com 分组表里标题为「特别关注」那一组的 gid，4040233714204024 是它的历史固定值。 */
    private suspend fun specialGroupId(force: Boolean = false): String? {
        if (!force) {
            cachedSpecialGroupId?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val fetched = runCatching {
            val root = fetchDesktopAllGroups()
            findGroupIdByTitle(root, "特别关注")
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()
        if (!fetched.isNullOrBlank()) {
            cachedSpecialGroupId = fetched
            return fetched
        }
        return cachedSpecialGroupId?.takeIf { it.isNotBlank() }
    }

    private suspend fun circleGroupId(force: Boolean): String? {
        if (!force && !cachedCircleGroupId.isNullOrBlank()) return cachedCircleGroupId
        val root = fetchDesktopAllGroups()
        return findGroupIdByTitle(root, "好友圈", "互相关注").also { cachedCircleGroupId = it }
    }

    private suspend fun secretGroupId(force: Boolean = false): String? {
        if (!force) {
            cachedSecretGroupId?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val fetched = runCatching {
            val root = fetchDesktopAllGroups()
            findGroupIdByTitle(root, "悄悄关注")
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()
        if (!fetched.isNullOrBlank()) {
            cachedSecretGroupId = fetched
            return fetched
        }
        return cachedSecretGroupId?.takeIf { it.isNotBlank() }
            ?: session?.uid?.takeIf { it.isNotBlank() }?.let { "10005$it" }
    }

    /** 卡片里挖用户：关注类容器的 user 可能挂在卡片本身，也可能挂在 mblog 里，统一递归取。 */
    private fun collectUserIds(node: Any?, into: MutableSet<String>) {
        when (node) {
            is JSONObject -> {
                node.optJSONObject("user")?.str("id")?.takeIf { it.isNotBlank() }?.let(into::add)
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == "user") continue
                    collectUserIds(node.opt(key), into)
                }
            }
            is JSONArray -> for (i in 0 until node.length()) collectUserIds(node.opt(i), into)
        }
    }

    private suspend fun statusFeed(
        base: String,
        maxId: String?,
        force: Boolean,
        cookie: String? = this.cookie(),
        extra: Map<String, String?> = emptyMap(),
        requireFollowedAuthor: Boolean = false,
    ): FeedPage {
        val params = LinkedHashMap<String, String?>()
        if (!maxId.isNullOrBlank()) params["max_id"] = maxId
        params.putAll(extra)
        val root = get(Api.url(base, params), cookie, force)
        val data = root.optJSONObject("data")
        if (data == null) {
            if (root.optInt("ok", 1) == 1) return FeedPage(emptyList(), null)
            val message = root.str("msg", "加载失败")
            if (message.contains("还没有内容") || message.contains("暂无")) {
                return FeedPage(emptyList(), null)
            }
            throw ApiException(message)
        }
        if (maxId.isNullOrBlank() && data.opt("statuses") == false) {
            throw ApiException("加载失败", "-100")
        }
        val arr = data.optJSONArray("statuses") ?: JSONArray()
        val items = statusesOf(
            arr = arr,
            requireFollowedAuthor = requireFollowedAuthor,
            selfUid = if (cookie == this.cookie()) session?.uid else null,
            filterOutOfOrderFollowPromoted = shouldFilterOutOfOrderFollowPromoted(),
        )
        val next = data.str("max_id").ifBlank { data.str("since_id") }
        return FeedPage(items, next.ifBlank { null })
    }

    @Volatile
    private var cachedVerticalHotRoot: JSONObject? = null

    @Volatile
    private var cachedVerticalHotAtMs: Long = 0L

    /** 拉取（或复用 5 分钟内缓存的）232992 垂类榜原始数据。 */
    internal suspend fun fetchVerticalHotRoot(force: Boolean = false): JSONObject {
        val now = currentTimeMillis()
        val cached = cachedVerticalHotRoot
        if (!force && cached != null && now - cachedVerticalHotAtMs < 5 * 60 * 1000L) {
            return cached
        }
        val root = containerGetV16Public("cardlist", mapOf("containerid" to "232992"))
        cachedVerticalHotRoot = root
        cachedVerticalHotAtMs = now
        return root
    }

    /** 拉取 232992 当前可用的全部垂类子榜清单（供设置页自动发现与排序）。 */
    suspend fun fetchVerticalHotBoardOptions(force: Boolean = false): List<VerticalHotBoardOption> =
        parseVerticalHotBoardOptions(fetchVerticalHotRoot(force))

    /** 同步读取最近一次已缓存的垂类子榜清单，便于设置页无闪烁初始化。 */
    fun cachedVerticalHotBoardOptions(): List<VerticalHotBoardOption> =
        parseVerticalHotBoardOptions(cachedVerticalHotRoot)

    suspend fun hot(board: HotBoard = HotBoard.Realtime, force: Boolean = false): List<HotItem> =
        hotSections(board, force).flatMap { it.items }

    suspend fun hotSections(board: HotBoard, force: Boolean = false): List<HotSection> =
        hotSections("106003type=25&t=3&disable_hot=1&filter_type=${board.filterType}", "", force)

    suspend fun hotSections(tab: HotBoardTab, force: Boolean = false): List<HotSection> = when (tab) {
        is HotBoardTab.Standard -> hotSections(tab.board, force)
        is HotBoardTab.Vertical -> {
            val full = runCatching { fetchVerticalHotFullSection(tab.key) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            if (full != null && full.items.isNotEmpty()) {
                listOf(full)
            } else {
                val root = fetchVerticalHotRoot(force)
                listOfNotNull(parseVerticalHotSection(root, tab.key))
            }
        }
    }

    private suspend fun httpGetJsonOrNull(url: String, headers: Map<String, String>): JSONObject? {
        val resp = PlatformHttp.get(url, headers = headers)
        if (!resp.isSuccessful || resp.bodyText.isBlank()) return null
        return runCatching { JSONObject(resp.bodyText) }.getOrNull()
    }

    /**
     * 拉取单个垂类分榜的真实完整榜单（Top 20–50+），对应官方微博各垂类小程序后端接口：
     * - `wbindex.sina.com.cn/ranking/...`：电影/剧集/综艺/音乐/演员/短剧/演出/文娱热议 + 全部 `cei_*` 品牌榜（无需登录）；
     * - `shop.sc.weibo.com/aj/h5/store/rank/info`：好物推荐榜 Top 50（无需登录）；
     * - `api.weibo.cn/2/!/brandengine/brand_star_ranking_v2`：星品榜完整榜；
     * - `games.weibo.cn/api/{hotdiscuss,gamecenter}/getrankdata`：动漫/潮玩/游戏热榜/热游影响力榜（登录态带 Cookie + HMAC-SHA1）。
     * 拉取不到或为空时由调用方回落至 `232992` 聚合摘要的前 5 条。
     */
    private suspend fun fetchVerticalHotFullSection(key: String): HotSection? {
        val wbindexHeaders = mapOf(
            "User-Agent" to "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Weibo",
            "Referer" to "https://wbox.h5.weibo.cn/",
        )
        val cachedHeaderLink = parseVerticalHotSection(cachedVerticalHotRoot, key)?.headerLink

        suspend fun fetchWbIndex(path: String, query: Map<String, String> = emptyMap(), rankingTime: String = ""): HotSection? {
            val qs = buildMap {
                putAll(query)
                put("pageNum", "1")
                put("pageSize", "50")
            }.entries.joinToString("&") { (k, v) -> "${urlEncode(k)}=${urlEncode(v)}" }
            val root = httpGetJsonOrNull("https://wbindex.sina.com.cn/ranking/$path?$qs", wbindexHeaders) ?: return null
            val rows = root.optJSONObject("data")?.optJSONArray("result") ?: return null
            return parseVerticalFullBoardSection(
                key = key,
                rows = rows,
                rankingTime = rankingTime,
                headerLink = cachedHeaderLink,
            )
        }

        if (key.startsWith("cei_")) {
            val code = key.removePrefix("cei_").trim()
            if (code.isEmpty()) return null
            val cachedBoard = cachedVerticalHotRoot?.optJSONObject("data")?.optJSONObject(key)
            var timeType = cachedBoard?.str("time_type").orEmpty().trim()
            var rankingTime = cachedBoard?.str("ranking_time").orEmpty().trim()
            if (timeType.isEmpty() || rankingTime.isEmpty()) {
                val cfg = httpGetJsonOrNull("https://wbindex.sina.com.cn/ranking/ceiBrandCfg", wbindexHeaders)
                val industries = cfg?.optJSONObject("data")?.optJSONArray("industry_list")
                if (industries != null) {
                    for (i in 0 until industries.length()) {
                        val item = industries.optJSONObject(i) ?: continue
                        if (item.str("industry_code") == code) {
                            val def = item.optJSONObject("calendar")?.optJSONObject("default")
                            timeType = def?.str("time_type").orEmpty().trim()
                            rankingTime = def?.str("ranking_time").orEmpty().trim()
                            break
                        }
                    }
                }
            }
            if (timeType.isEmpty() || rankingTime.isEmpty()) return null
            return fetchWbIndex(
                path = "ceiBrandData",
                query = mapOf(
                    "industry_code" to code,
                    "timeType" to timeType,
                    "timeRange" to rankingTime,
                ),
                rankingTime = rankingTime,
            )
        }

        return when (key) {
            "movie" -> fetchWbIndex("movieHot")
            "tv" -> fetchWbIndex("tvHot")
            "show" -> fetchWbIndex("showHot")
            "music" -> fetchWbIndex("musicMainland")
            "drama" -> fetchWbIndex("dramaHot")
            "actor" -> {
                val cfg = httpGetJsonOrNull("https://wbindex.sina.com.cn/ranking/actorCfg", wbindexHeaders)
                val def = cfg?.optJSONObject("data")?.optJSONObject("hotCalendar")?.optJSONObject("default")
                val timeType = def?.str("time_type").orEmpty().ifBlank { "hour" }
                val timeRange = def?.str("ranking_time").orEmpty().ifBlank { "realtime" }
                fetchWbIndex(
                    path = "actorHotData",
                    query = mapOf("timeType" to timeType, "timeRange" to timeRange, "gender" to "0"),
                )
            }
            "performance" -> {
                val cfg = httpGetJsonOrNull("https://wbindex.sina.com.cn/ranking/performanceCfg", wbindexHeaders)
                val def = cfg?.optJSONObject("data")?.optJSONObject("hotCalendar")?.optJSONObject("default")
                val timeType = def?.str("time_type").orEmpty().ifBlank { "day" }
                val timeRange = def?.str("ranking_time").orEmpty().trim()
                if (timeRange.isEmpty()) return null
                fetchWbIndex(
                    path = "performanceHotData",
                    query = mapOf("timeType" to timeType, "timeRange" to timeRange),
                    rankingTime = timeRange,
                )
            }
            "starIp2" -> {
                val cfg = httpGetJsonOrNull("https://wbindex.sina.com.cn/ranking/starIpCfg", wbindexHeaders)
                val def = cfg?.optJSONObject("data")?.optJSONObject("calendar")?.optJSONObject("default")
                val timeType = def?.str("peroid").orEmpty().ifBlank { def?.str("time_type").orEmpty() }.ifBlank { "day" }
                val timeRange = def?.str("day").orEmpty().ifBlank { def?.str("ranking_time").orEmpty() }.trim()
                if (timeRange.isEmpty()) return null
                fetchWbIndex(
                    path = "starIpData",
                    query = mapOf("timeType" to timeType, "timeRange" to timeRange),
                    rankingTime = timeRange,
                )
            }
            "eShopAbility" -> {
                val shopHeaders = mapOf(
                    "User-Agent" to "Mozilla/5.0 (Linux; Android 15) AppleWebKit/537.36 Weibo",
                    "Referer" to "https://shop.sc.weibo.com/h5/store/newRankrule",
                    "X-Requested-With" to "XMLHttpRequest",
                )
                val nowMs = currentTimeMillis()
                for (daysAgo in listOf(1L, 0L, 2L)) {
                    val dateStr = formatEpochMillis(nowMs - daysAgo * 86_400_000L, "yyyy-MM-dd")
                    val url = "https://shop.sc.weibo.com/aj/h5/store/rank/info?direcdt=index&num=50&is_get_trend=1&get_trend_days=7&date=$dateStr"
                    val root = httpGetJsonOrNull(url, shopHeaders) ?: continue
                    val rows = root.optJSONArray("data") ?: continue
                    if (rows.length() > 0) {
                        return parseVerticalFullBoardSection(
                            key = key,
                            rows = rows,
                            rankingTime = dateStr,
                            headerLink = cachedHeaderLink,
                        )
                    }
                }
                null
            }
            "starBrand2", "starBrand" -> {
                val nowSec = (currentTimeMillis() / 1000L).toString()
                val root = containerGetV16Public(
                    "!/brandengine/brand_star_ranking_v2",
                    mapOf("type" to "4", "start_time" to nowSec, "size" to "50"),
                )
                val data = root.optJSONObject("data")
                val rows = data?.optJSONArray("item_list") ?: return null
                parseVerticalFullBoardSection(
                    key = key,
                    rows = rows,
                    rankingTime = data.str("newest_data_date").trim(),
                    headerLink = cachedHeaderLink,
                )
            }
            "acgnAnimation", "acgnToy", "acgnGame", "gameInfluence" -> {
                val authCookie = cookie().orEmpty().trim()
                if (authCookie.isEmpty()) return null
                val uid = session?.uid.orEmpty().ifBlank { "0" }
                val ts = (currentTimeMillis() / 1000L).toString()
                val gameSecret = "b8E9S2O6lUt8sW941q1z"
                val url = when (key) {
                    "acgnAnimation", "acgnToy" -> {
                        val type = if (key == "acgnAnimation") "2" else "5"
                        val sign = hmacSha1Hex(gameSecret, "c=applet&theme_id=1&ts=$ts&type=$type")
                        "https://games.weibo.cn/api/hotdiscuss/getrankdata?current_uid=${urlEncode(uid)}&c=applet&theme_id=1&ts=$ts&type=$type&rank_type=1&time_tag=day&sign=$sign&version=discover&page=1&pageSize=50"
                    }
                    else -> {
                        val rankType = if (key == "gameInfluence") "2" else "1"
                        val sign = hmacSha1Hex(gameSecret, "c=applet&rank_type=$rankType&tag_id=0&ts=$ts&type=1")
                        "https://games.weibo.cn/api/gamecenter/getrankdata?current_uid=${urlEncode(uid)}&c=applet&rank_type=$rankType&tag_id=0&ts=$ts&type=1&sign=$sign&source=search&page=1&pageSize=50"
                    }
                }
                val root = httpGetJsonOrNull(url, wbindexHeaders + ("Cookie" to authCookie)) ?: return null
                if (root.optInt("code", -1) != 1000) return null
                val data = root.optJSONObject("data") ?: return null
                val rows = data.optJSONObject("rank_data")?.optJSONArray("list")
                    ?: data.optJSONArray("rank_data")
                    ?: data.optJSONArray("list")
                    ?: return null
                parseVerticalFullBoardSection(
                    key = key,
                    rows = rows,
                    headerLink = cachedHeaderLink,
                )
            }
            else -> null
        }
    }

    suspend fun hotSections(cid: String, extparam: String, force: Boolean): List<HotSection> {
        val params = buildMap {
            put("containerid", cid)
            if (extparam.isNotEmpty()) put("extparam", extparam)
        }
        val data = if (isClientChannel()) {
            val clientData = try {
                containerGet("page", params)
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e)) throw e
                null
            }
            if (clientData != null) {
                clientData
            } else {
                val root = get(Api.url("https://m.weibo.cn/api/container/getIndex", params), cookie(), force)
                if (root.optInt("ok", 1) != 1) throw ApiException(root.str("msg").ifBlank { "热搜加载失败" })
                root.optJSONObject("data")
            }
        } else {
            val root = get(Api.url("https://m.weibo.cn/api/container/getIndex", params), cookie(), force)
            if (root.optInt("ok", 1) != 1) throw ApiException(root.str("msg").ifBlank { "热搜加载失败" })
            root.optJSONObject("data")
        }
        val channelHeaders = if (cid.endsWith("&filter_type=${HotBoard.Realtime.filterType}")) {
            data?.optJSONObject("cardlistInfo")?.optJSONArray("cardlist_head_cards")
        } else null
        return parseHotSections(data?.optJSONArray("cards"), channelHeaders)
    }

    /**
     * 搜索联想词与推荐大V/官方号。
     * 并行拉取联想词条（`page/get_search_suggest` 或 H5 `/api/search/suggest`）与用户检索，
     * 返回关键词列表及最多 3 位匹配的认证大V/官方账号。
     */
    internal suspend fun suggestResult(keyword: String): SearchSuggestResult = coroutineScope {
        val suggestDeferred = async { fetchRawSuggest(keyword) }
        val usersDeferred = async {
            if (keyword.isBlank()) emptyList()
            else runCatching { searchUsers(keyword, page = 1, force = false) }.getOrDefault(emptyList())
        }
        val rawSuggest = suggestDeferred.await()
        val searchedUsers = usersDeferred.await()
        val matchedUsers = filterRecommendedSearchUsers(
            query = keyword,
            users = searchedUsers,
            directRecommendations = rawSuggest.users,
            limit = 3,
        )
        SearchSuggestResult(
            keywords = rawSuggest.keywords,
            users = matchedUsers,
        )
    }

    suspend fun suggest(keyword: String): List<String> = suggestResult(keyword).keywords

    private suspend fun fetchRawSuggest(keyword: String): SearchSuggestResult {
        if (isClientChannel()) {
            val raw = runCatching { containerGetRaw("page/get_search_suggest", mapOf("q" to keyword)) }.getOrNull()
            if (!raw.isNullOrBlank()) {
                val parsed = ContainerApi.parseSearchSuggestResult(raw)
                if (parsed.keywords.isNotEmpty() || parsed.users.isNotEmpty()) return parsed
            }
        }
        val url = Api.url("https://m.weibo.cn/api/search/suggest", mapOf("keyword" to keyword))
        var cookie = cookie() ?: return SearchSuggestResult(emptyList())
        var st = ""
        var data: JSONObject? = null
        // 这接口会没头没脑地回 ok:0「请求失败」，同一组参数隔一会儿再问一次就出结果，
        // 三试已经够用；访客 cookie 过期时顺手换一个身份再试。
        for (attempt in 0 until 3) {
            if (attempt > 0) delay(150)
            try {
                if (st.isBlank()) st = configFor(cookie).st
                data = Api.getWithSt(url, cookie, st).optJSONObject("data")
                if (data != null) break
            } catch (e: ApiHttpException) {
                if (e.code != 432) return SearchSuggestResult(emptyList())
                if (session != null) {
                    val guestCookie = runCatching { visitorFor(stale = null) }.getOrNull()
                        ?.takeIf { it.isNotBlank() && it != cookie }
                        ?: return SearchSuggestResult(emptyList())
                    cookie = guestCookie
                    st = ""
                } else {
                    cookie = visitorFor(stale = cookie)
                    st = runCatching { configFor(cookie, force = true).st }.getOrDefault("")
                }
            }
        }
        val arr = data?.optJSONArray("suggestion") ?: return SearchSuggestResult(emptyList())
        val out = ArrayList<String>(arr.length())
        for (i in 0 until arr.length()) {
            val text = normalizeSearchSuggestKeyword(arr.optJSONObject(i)?.str("suggestion"))
            if (text.isNotBlank() && text !in out) out.add(text)
        }
        return SearchSuggestResult(out)
    }

    suspend fun superTopic(containerId: String, sinceId: String? = null): SuperTopicPage {
        val id = superTopicId(containerId) ?: throw ApiException("无效的超话地址")
        val cursor = sinceId?.takeIf { it.isNotBlank() }
        if (cursor != null && !cursor.matches(Regex("[0-9]+"))) throw ApiException("无效的超话翻页参数")
        return superTopicTab(id, "${id}_-_feed", cursor)
    }

    suspend fun superTopicTab(
        baseContainerId: String,
        tabContainerId: String,
        cursor: String? = null,
    ): SuperTopicPage {
        val id = superTopicId(baseContainerId) ?: throw ApiException("无效的超话地址")
        if (!hasSession()) throw ApiException("超话需要登录后查看", "-100")
        val tabId = tabContainerId.trim().takeIf { it.lowercase().startsWith(id) } ?: "${id}_-_feed"
        val pageCursor = cursor?.takeIf { it.isNotBlank() }
        if (pageCursor?.startsWith("ch:") == true) {
            return desktopSuperTopicTab(id, tabId, pageCursor)
        }
        val pageNumber = if (pageCursor?.startsWith("page:") == true) {
            pageCursor.removePrefix("page:").toIntOrNull()?.coerceAtLeast(2)
                ?: throw ApiException("无效的超话翻页参数")
        } else null
        val params = buildMap {
            put("containerid", tabId)
            if (pageNumber != null) {
                put("page", pageNumber.toString())
            } else {
                put("since_id", pageCursor)
            }
        }
        if (isClientChannel()) {
            val clientPage = try {
                val root = containerGet("page", params)
                if (extractCheckedInFromPageInfo(root)) {
                    withContext(Dispatchers.Main.immediate) {
                        recordSuperTopicCheckIn(id, "今天已签到")
                    }
                }
                applyCachedLongTextCardsRoot(root)
                val parsed = parseContainerSuperTopic(root, id, tabId, currentPage = pageNumber ?: 1)
                if (tabId.lowercase().endsWith("_-_video") && parsed.items.isNotEmpty()) {
                    hydrateSuperTopicVideoItems(parsed)
                } else {
                    parsed
                }
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e) || pageCursor != null) throw e
                null
            }
            if (clientPage != null) return clientPage
            if (hasDesktopCookie()) {
                runCatching { desktopSuperTopicTab(id, tabId, null) }
                    .onFailure { if (it is CancellationException) throw it }
                    .getOrNull()?.let { return it }
            }
        }
        val root = try {
            get(Api.url("https://m.weibo.cn/api/container/getIndex", params), loginCookie(), force = true)
        } catch (e: ApiHttpException) {
            var deskErr: Throwable? = null
            if (e.code == 432 && pageCursor == null && hasDesktopCookie()) {
                val deskRes = runCatching { desktopSuperTopicTab(id, tabId, null) }
                    .onFailure { if (it is CancellationException) throw it }
                deskRes.getOrNull()?.let { return it }
                deskErr = deskRes.exceptionOrNull()
            }
            val attempts = if (deskErr != null) listOf("移动端" to e, "桌面端" to deskErr) else listOf("移动端" to e)
            val enriched = enrichFallbackFailure(e, attempts, loginModeLabel())
            if (e.code == 432) {
                val msg = if (!hasSession()) {
                    "超话需要登录后查看"
                } else {
                    enriched.message.orEmpty().ifBlank { "超话触发微博风控或登录凭证受限（HTTP 432），请重试或重新登录" }
                }
                throw ApiException(msg, "432", enriched)
            }
            val diag = (enriched as? ApiHttpException)?.diagnosticLine() ?: e.diagnosticLine(loginModeLabel())
            val detailMsg = if (diag.isNotBlank()) "超话加载失败（HTTP ${e.code}）\n诊断：$diag" else "超话加载失败（HTTP ${e.code}）"
            throw ApiException(detailMsg, e.code.toString(), enriched)
        } catch (e: ApiException) {
            if ((e.errno == "-100" || e.message == GUEST_BLOCKED || e.errno == "432") &&
                pageCursor == null &&
                hasDesktopCookie()
            ) {
                runCatching { desktopSuperTopicTab(id, tabId, null) }
                    .onFailure { if (it is CancellationException) throw it }
                    .getOrNull()?.let { return it }
            }
            if (e.errno == "-100" || e.message == GUEST_BLOCKED) {
                throw ApiException("超话需要登录后查看", "-100", e)
            }
            throw ApiException(e.message?.takeIf { it.isNotBlank() } ?: "超话加载失败", e.errno, e)
        }
        val parsed = if (tabId.equals("${id}_-_feed", ignoreCase = true)) {
            parseSuperTopic(root, id)
        } else {
            parseSuperTopicTab(root, id, tabId, currentPage = pageNumber ?: 1)
        }
        return if (tabId.lowercase().endsWith("_-_video") && parsed.items.isNotEmpty()) {
            hydrateSuperTopicVideoItems(parsed)
        } else {
            parsed
        }
    }

    /**
     * 超话「视频」流（`_-_video`）的 `card_type=52` 仅带精简标题、封面与 `mid`，
     * 缺少博主头像和可播放的视频流地址；按 `mid` 并发通过 `statuses/show` 补全完整微博。
     */
    private suspend fun hydrateSuperTopicVideoItems(page: SuperTopicPage): SuperTopicPage = coroutineScope {
        val gate = Semaphore(6)
        val hydrated = page.items.map { item ->
            if (item.video != null && !item.user?.avatar.isNullOrBlank()) {
                async { item }
            } else {
                async {
                    gate.withPermit {
                        try {
                            detail(item.id, force = false) ?: item
                        } catch (e: Throwable) {
                            if (e is CancellationException) throw e
                            item
                        }
                    }
                }
            }
        }.awaitAll()
        page.copy(items = hydrated)
    }

    suspend fun searchSuperTopics(query: String): List<TopicItem> {
        if (!hasSession()) throw ApiException("超话需要登录后查看", "-100")
        return try {
            val fromComprehensive = searchIndex("100103type=1&q=$query", 1, true, ::parseSuperTopicSearch)
                .map { topic ->
                    if (topic.title == "超话") {
                        val id = topic.containerId ?: throw ApiException("超话身份缺失")
                        topic.copy(title = superTopic(id).info.title)
                    } else topic
                }
            val fromTab = if (fromComprehensive.isEmpty()) {
                searchSuperTopicCards(query, 1, force = true).filter { it.containerId != null }
            } else {
                runCatching {
                    searchSuperTopicCards(query, 1, force = true).filter { it.containerId != null }
                }.getOrDefault(emptyList())
            }
            val merged = LinkedHashMap<String, TopicItem>()
            for (item in fromComprehensive) {
                val id = item.containerId ?: continue
                merged[id] = item
            }
            for (item in fromTab) {
                val id = item.containerId ?: continue
                val existing = merged[id]
                if (existing == null) {
                    merged[id] = item
                } else if (existing.pic.isBlank() && item.pic.isNotBlank()) {
                    merged[id] = existing.copy(pic = item.pic)
                }
            }
            merged.values.toList()
        } catch (e: ApiHttpException) {
            val mode = loginModeLabel()
            if (e.code == 432) {
                val msg = if (!hasSession()) {
                    "超话需要登录后查看"
                } else {
                    e.withDiagnostic(mode).message.orEmpty()
                }
                throw ApiException(msg, "432", e)
            }
            val diag = e.diagnosticLine(mode)
            val detailMsg = if (diag.isNotBlank()) "超话搜索失败（HTTP ${e.code}）\n诊断：$diag" else "超话搜索失败（HTTP ${e.code}）"
            throw ApiException(detailMsg, e.code.toString(), e)
        } catch (e: ApiException) {
            if (e.errno == "432") {
                val msg = if (!hasSession()) "超话需要登录后查看" else e.message.orEmpty().ifBlank { "超话搜索受限（HTTP 432）" }
                throw ApiException(msg, "432", e)
            }
            if (e.errno == "-100" || e.message == GUEST_BLOCKED) {
                throw ApiException("超话需要登录后查看", "-100", e)
            }
            throw ApiException(e.message?.takeIf { it.isNotBlank() } ?: "超话搜索失败", e.errno, e)
        }
    }

    /**
     * 在指定超话内按关键词搜索微博。
     *
     * 微博网页与容器端未公开独立的超话内检索接口；这里以「<超话名>超话 <关键词>」
     * 复用真实搜索通道，并由调用侧按超话容器 ID / 标签进一步筛选归属帖子。
     */
    suspend fun searchInSuperTopic(
        title: String,
        keyword: String,
        page: Int = 1,
        sort: SearchSort = SearchSort.Comprehensive,
        force: Boolean = true,
    ): FeedPage {
        val q = superTopicSearchKeyword(title, keyword)
        if (q.isBlank()) return FeedPage(emptyList(), null)
        return search(query = q, page = page, force = force, sort = sort)
    }

    suspend fun search(
        query: String,
        page: Int = 1,
        force: Boolean = true,
        sort: SearchSort = SearchSort.Comprehensive,
        sinceId: String? = null,
    ): FeedPage {
        val cid = "100103type=${sort.type}&q=$query"
        val (requestSinceId, extra) = buildSearchRequestParams(page, sinceId)
        val effectivePage = extra["page"]?.toIntOrNull() ?: page.coerceAtLeast(1)
        return container(
            cid,
            sinceId = requestSinceId,
            extra = extra,
            force = force,
            fallbackPage = effectivePage,
        )
    }

    suspend fun topicChannelFeed(
        query: String,
        channel: TopicChannel,
        cursor: String? = null,
        force: Boolean = false,
    ): FeedPage {
        val page = cursor?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val cid = "100103type=${channel.type}&q=$query"
        val res = container(
            cid,
            extra = if (page > 1) mapOf("page" to page.toString()) else emptyMap(),
            force = force,
        )
        val next = if (res.items.isNotEmpty()) (page + 1).toString() else null
        return FeedPage(res.items, next)
    }

    /**
     * 搜索的「用户」分类（containerid 的 `type=3`）。和微博搜索一样按 page 翻页，
     * 空页就是到底了。
     */
    suspend fun searchUsers(query: String, page: Int = 1, force: Boolean = true): List<User> =
        searchIndex("100103type=3&q=$query&t=0", page, force, ::parseUserCards)

    /** 搜索的「话题」分类（`type=38`）。 */
    suspend fun searchTopics(query: String, page: Int = 1, force: Boolean = true): List<TopicItem> =
        searchIndex("100103type=38&q=$query&t=0", page, force, ::parseTopicCards)

    /** 搜索的「图片」分类（`type=63`）。 */
    suspend fun searchPictures(query: String, page: Int = 1, force: Boolean = true): FeedPage =
        container(
            "100103type=63&q=$query&t=0",
            extra = if (page > 1) mapOf("page" to page.toString()) else emptyMap(),
            force = force,
        )

    /** 搜索的「视频」分类（`type=64`）。 */
    suspend fun searchVideos(query: String, page: Int = 1, force: Boolean = true): FeedPage =
        container(
            "100103type=64&q=$query&t=0",
            extra = if (page > 1) mapOf("page" to page.toString()) else emptyMap(),
            force = force,
        )

    /** 搜索的「关注」分类（`type=62`）：在我关注的人中搜相关微博。 */
    suspend fun searchFollowing(query: String, page: Int = 1, force: Boolean = true): FeedPage {
        if (guest) return FeedPage(emptyList(), null)
        return container(
            "100103type=62&q=$query&t=0",
            extra = if (page > 1) mapOf("page" to page.toString()) else emptyMap(),
            force = force,
        )
    }

    /** 搜索的「超话」分类（`type=98`）。 */
    suspend fun searchSuperTopicCards(query: String, page: Int = 1, force: Boolean = true): List<TopicItem> =
        searchIndex("100103type=98&q=$query&t=0", page, force, ::parseTopicCards)

    /** 搜索的「地点」分类（`type=92`）。 */
    suspend fun searchPlaces(query: String, page: Int = 1, force: Boolean = true): List<TopicItem> =
        searchIndex("100103type=92&q=$query&t=0", page, force, ::parseTopicCards)

    private suspend fun <T> searchIndex(
        cid: String,
        page: Int,
        force: Boolean,
        parse: (JSONObject?) -> List<T>,
    ): List<T> {
        val params = LinkedHashMap<String, String?>()
        params["containerid"] = cid
        params["page_type"] = "searchall"
        params["page"] = page.coerceAtLeast(1).toString()
        if (isClientChannel()) {
            val root = try {
                containerSearchAll(params)
            } catch (e: Throwable) {
                // 同 [container]：客户端搜索被风控拦下时，回落到下面的访客身份读取。
                if (!isAuthRejection(e)) throw e
                null
            }
            if (root != null) return parse(JSONObject().put("ok", 1).put("data", root))
        }
        val root = get(Api.url("https://m.weibo.cn/api/container/getIndex", params), cookie(), force)
        val items = parse(root)
        if (items.isEmpty() && root.optInt("ok", 1) != 1) {
            val message = root.str("msg", "搜索失败")
            if (message.contains("还没有内容") || message.contains("暂无")) return emptyList()
            throw ApiException(message)
        }
        return items
    }

    private suspend fun enrichMobileDetailLongText(id: String, data: JSONObject, force: Boolean = false) {
        suspend fun fill(target: JSONObject?, fallbackId: String) {
            if (target == null) return
            if (!extractLongTextContent(target).isNullOrBlank()) return
            val rawText = target.str("text")
            val needs = hasServerTruncationMarker(rawText) || isDetailPayloadStillTruncated(target, isMobile = true)
            if (!needs) return
            val targetId = target.str("idstr").ifBlank { target.str("id") }.ifBlank { fallbackId }
            if (targetId.isBlank()) return
            val cached = if (!force) longTextCache[targetId] else null
            if (cached != null) {
                applyExtendPayload(target, cached)
                return
            }
            val mid = target.str("mid").ifBlank { target.str("mblogid") }
            val ext = fetchLongTextExtend(targetId, mid)
            if (ext != null) {
                if (extractExtendLongContent(ext).isNotBlank()) {
                    if (longTextCache.size > 200) longTextCache.clear()
                    longTextCache[targetId] = ext
                }
                applyExtendPayload(target, ext)
            }
        }
        fill(data, id)
        fill(data.optJSONObject("retweeted_status"), "")
    }

    /**
     * 针对单条被服务端截断的长微博，就地拉取完整正文并回填到 [Status]：
     * 优先走轻量 `statuses/extend` / `ajax/statuses/longtext`，缺失或仍截断时兜底重拉 `detail()`。
     */
    suspend fun expandStatusLongText(status: Status, force: Boolean = false): Status {
        val targetId = status.id.ifBlank { status.mid }
        val targetMid = status.mid.ifBlank { status.id }
        if (targetId.isBlank()) return status
        val cached = if (!force) longTextCache[targetId] else null
        val ext = if (cached != null && extractExtendLongContent(cached).isNotBlank()) {
            cached
        } else {
            fetchLongTextExtend(targetId, targetMid)
        }
        if (ext != null && extractExtendLongContent(ext).isNotBlank()) {
            if (longTextCache.size > 200) longTextCache.clear()
            longTextCache[targetId] = ext
            applyExpandedLongTextToStatus(status, ext)?.let { expanded ->
                StatusMemory.remember(expanded)
                return expanded
            }
        }
        val reloaded = detail(targetId, force = force)
        val merged = mergeDetailStatusWithSeeded(reloaded, status) ?: status
        StatusMemory.remember(merged)
        return merged
    }

    private suspend fun fetchMobileDetail(id: String, force: Boolean): Status? {
        val root = get(
            Api.url("https://m.weibo.cn/statuses/show", mapOf("id" to id)),
            cookie(),
            force,
        )
        if (isDeletedStatusJson(root)) {
            throw StatusDeletedException(deletedStatusReasonOf(root), ClientLogin.errorCode(root))
        }
        val data = root.optJSONObject("data") ?: return null
        if (isDeletedStatusJson(data)) {
            throw StatusDeletedException(deletedStatusReasonOf(data), ClientLogin.errorCode(data))
        }
        enrichMobileDetailLongText(id, data, force = force)
        val mobileStillTruncated = isDetailPayloadStillTruncated(data, isMobile = true)
        return Status.from(data, fullText = !mobileStillTruncated)
    }

    private suspend fun fetchDesktopDetail(id: String): Status? {
        val root = desktopGetWithFallback(
            url = Api.url("https://weibo.com/ajax/statuses/show", mapOf("id" to id)),
            allowVisitorFallback = true,
            treatNonOkAsRetryable = true,
            defaultErrorMessage = "微博加载失败",
        )
        if (isDeletedStatusJson(root)) {
            throw StatusDeletedException(deletedStatusReasonOf(root), ClientLogin.errorCode(root))
        }
        if (root.has("ok") && root.optInt("ok", 1) != 1) {
            throw ApiException(root.str("msg").ifBlank { root.str("message", "微博加载失败") })
        }
        val stillTruncated = isDetailPayloadStillTruncated(root, isMobile = false)
        return Status.from(root, fullText = !stillTruncated)
    }

    suspend fun detail(id: String, force: Boolean = false): Status? {
        val parsed: Status? = if (isClientChannel()) {
            var clientError: Throwable? = null
            val clientStatus = try {
                val root = containerGet("statuses/show", mapOf("id" to id, "isGetLongText" to "1"))
                if (isDeletedStatusJson(root)) {
                    throw StatusDeletedException(deletedStatusReasonOf(root), ClientLogin.errorCode(root))
                }
                enrichContainerLongTextObjects(listOf(root), force = force)
                val stillTruncated = isDetailPayloadStillTruncated(root, isMobile = false)
                val status = Status.from(root, fullText = !stillTruncated)
                if (stillTruncated) {
                    val currentCookie = cookie()
                    var bestMobileData: JSONObject? = null
                    if (!currentCookie.isNullOrBlank()) {
                        val mobileRoot = try {
                            get(Api.url("https://m.weibo.cn/statuses/show", mapOf("id" to id)), currentCookie, force)
                        } catch (e: Throwable) {
                            if (e is CancellationException) throw e
                            null
                        }
                        val mobileData = mobileRoot?.optJSONObject("data")
                        if (mobileData != null && !isDeletedStatusJson(mobileData)) {
                            enrichMobileDetailLongText(id, mobileData, force = force)
                            bestMobileData = mobileData
                        }
                    }
                    if (bestMobileData == null || isDetailPayloadStillTruncated(bestMobileData, isMobile = true)) {
                        val visitor = try {
                            visitorFor(null).takeIf { it.isNotBlank() }
                        } catch (e: Throwable) {
                            if (e is CancellationException) throw e
                            null
                        }
                        if (visitor != null && visitor != currentCookie) {
                            val visitorRoot = try {
                                Api.get(Api.url("https://m.weibo.cn/statuses/show", mapOf("id" to id)), visitor, force = true)
                            } catch (e: Throwable) {
                                if (e is CancellationException) throw e
                                null
                            }
                            val visitorData = visitorRoot?.optJSONObject("data")
                            if (visitorData != null && !isDeletedStatusJson(visitorData)) {
                                enrichMobileDetailLongText(id, visitorData, force = force)
                                if (bestMobileData == null || !isDetailPayloadStillTruncated(visitorData, isMobile = true)) {
                                    bestMobileData = visitorData
                                }
                            }
                        }
                    }
                    if (bestMobileData != null) {
                        val mobileStillTruncated = isDetailPayloadStillTruncated(bestMobileData, isMobile = true)
                        Status.from(bestMobileData, fullText = !mobileStillTruncated) ?: status
                    } else {
                        status
                    }
                } else {
                    status
                }
            } catch (e: Throwable) {
                if (e is CancellationException || e is StatusDeletedException) throw e
                clientError = e
                null
            }
            if (clientError == null) {
                clientStatus
            } else {
                val attempts = mutableListOf("客户端" to clientError)
                val mobileFallback = try {
                    fetchMobileDetail(id, force)
                } catch (e: Throwable) {
                    if (e is CancellationException || e is StatusDeletedException) throw e
                    attempts.add("移动端" to e)
                    null
                }
                mobileFallback ?: try {
                    fetchDesktopDetail(id)
                } catch (e: Throwable) {
                    if (e is CancellationException || e is StatusDeletedException) throw e
                    attempts.add("桌面端" to e)
                    throw enrichFallbackFailure(clientError, attempts, loginModeLabel())
                }
            }
        } else {
            try {
                fetchMobileDetail(id, force)
            } catch (e: Throwable) {
                if (e is CancellationException || e is StatusDeletedException || !isAuthRejection(e)) throw e
                try {
                    fetchDesktopDetail(id)
                } catch (deskErr: Throwable) {
                    if (deskErr is CancellationException || deskErr is StatusDeletedException) throw deskErr
                    throw enrichFallbackFailure(e, listOf("移动端" to e, "桌面端" to deskErr), loginModeLabel())
                }
            }
        }
        val result = parsed?.let { enrichDowngradedMultiVideoStatus(it) }
        recordFullPics(result)
        return result
    }

    private fun needsMultiVideoEnrichment(status: Status): Boolean {
        val videoPics = status.pics.filter { it.isVideo }
        return videoPics.size >= 2 && videoPics.any { it.thumb.isBlank() || it.durationSec <= 0 }
    }

    /** 多视频图集的完整度：先比封面数，再比时长数，最后比视频条数。 */
    private fun videoPicsScore(pics: List<Pic>): Int =
        videoCoverCount(pics) * 1_000_000 +
            pics.count { it.isVideo && it.durationSec > 0 } * 1_000 +
            pics.count { it.isVideo }

    /**
     * 多视频微博在不同通道的条目数并不一致：列表通道给全了视频条目却没有封面，
     * 详情通道通常只回前 10 条但都带封面。以条目最全的一份为基准，按 fid 逐条回填，
     * 既不丢视频和静图，也能拿到封面和时长。
     */
    private fun mergeVideoPics(base: List<Pic>, extra: List<Pic>): List<Pic> =
        mergeMultiVideoPicEntries(base, extra)

    /**
     * 依次问客户端容器、`m.weibo.cn/statuses/show` 与 `weibo.com/ajax/statuses/show`，
     * 把各路结果先去重再按视频条目合并；某一通道已补齐全部封面就不再继续请求。
     */
    private suspend fun fetchMultiVideoPics(statusId: String): List<Pic> {
        var best = emptyList<Pic>()
        fun complete(pics: List<Pic>): Boolean {
            val videos = pics.count { it.isVideo }
            return videos >= 2 && videoCoverCount(pics) >= videos
        }
        fun absorb(rawPics: List<Pic>) {
            best = absorbMultiVideoPicCandidate(best, rawPics, ::videoPicsScore)
        }

        suspend fun fromMobile(): List<Pic> = runCatching {
            val root = get(
                Api.url("https://m.weibo.cn/statuses/show", mapOf("id" to statusId)),
                cookie(),
                force = false,
            )
            Status.from(root.optJSONObject("data"))?.pics.orEmpty()
        }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())

        suspend fun fromDesktop(): List<Pic> = runCatching {
            val authCookie = desktopCookieOrNull() ?: visitorFor(null)
            val root = Api.getDesktop(
                Api.url("https://weibo.com/ajax/statuses/show", mapOf("id" to statusId)),
                authCookie,
            )
            Status.from(root)?.pics.orEmpty()
        }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())

        if (isClientChannel()) {
            absorb(
                runCatching {
                    Status.from(containerGet("statuses/show", mapOf("id" to statusId, "isGetLongText" to "1")))
                        ?.pics.orEmpty()
                }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList()),
            )
        }
        if (!complete(best)) absorb(fromMobile())
        if (!complete(best)) absorb(fromDesktop())
        return best
    }

    /**
     * 旧版客户端通道与搜索通道对多视频混排微博只返回第 1 条视频的封面与时长，其余视频以 `url_struct`
     * 链接降级；检测到此类微博时按需补拉一次标准详情，补齐全部子视频的封面、时长与直链。
     */
    private suspend fun enrichDowngradedMultiVideoStatus(status: Status): Status {
        if (!needsMultiVideoEnrichment(status) || status.id.isBlank()) return status
        val pics = resolveVideoPics(status.id) ?: return status
        return if (videoPicsScore(pics) > videoPicsScore(status.pics)) status.copy(pics = pics) else status
    }

    private suspend fun enrichDowngradedMultiVideoStatuses(items: List<Status>): List<Status> {
        if (items.none(::needsMultiVideoEnrichment)) return items
        return coroutineScope {
            items.map { st ->
                if (needsMultiVideoEnrichment(st)) async { enrichDowngradedMultiVideoStatus(st) }
                else async { st }
            }.awaitAll()
        }
    }

    /**
     * 卡片渲染多视频微博时按需调用：把封面最全的一份图集写入 [resolvedVideoPics]，
     * 供同一张卡片在重组时替换掉降级数据。并发请求按微博 ID 合并，失败后一分钟内不再重试。
     */
    suspend fun resolveVideoPics(statusId: String): List<Pic>? {
        if (statusId.isBlank()) return null
        val cached = withContext(Dispatchers.Main.immediate) { resolvedVideoPics[statusId] }
        if (cached != null) return cached
        val failedAt = videoPicsFailedAt[statusId] ?: 0L
        if (failedAt > 0L && currentTimeMillis() - failedAt < FULL_PICS_FAIL_COOLDOWN_MS) return null

        var created: CompletableDeferred<List<Pic>?>? = null
        val deferred = videoPicsFlightLock.withLock {
            videoPicsInFlight[statusId] ?: CompletableDeferred<List<Pic>?>().also {
                videoPicsInFlight[statusId] = it
                created = it
            }
        }
        val mine = created ?: return deferred.await()

        var outcome: List<Pic>? = null
        try {
            val fetched = fullPicsGate.withPermit { fetchMultiVideoPics(statusId) }
            if (videoCoverCount(fetched) > 0) {
                withContext(Dispatchers.Main.immediate) { putVideoPicsOnMain(statusId, fetched) }
                outcome = fetched
            } else {
                videoPicsFailedAt[statusId] = currentTimeMillis()
            }
            return outcome
        } catch (c: CancellationException) {
            throw c
        } catch (_: Throwable) {
            videoPicsFailedAt[statusId] = currentTimeMillis()
            return null
        } finally {
            if (!mine.isCompleted) {
                mine.complete(outcome)
            }
            withContext(NonCancellable) {
                videoPicsFlightLock.withLock {
                    if (videoPicsInFlight[statusId] === mine) {
                        videoPicsInFlight.remove(statusId)
                    }
                }
            }
        }
    }

    /**
     * 列表接口对超过 9 张图的微博常只返前 9 张，`pic_num` 才带真实总数；
     * 按需拉取单条详情补齐第 10~18 张配图并写入 [resolvedFullPics]，供外层卡片与看图页立即使用。
     */
    suspend fun resolveFullPics(statusId: String, expectedCount: Int): List<Pic>? {
        if (statusId.isBlank() || expectedCount <= 9) return null
        val cached = withContext(Dispatchers.Main.immediate) { resolvedFullPics[statusId] }
        if (cached != null && cached.size > 9) return cached
        val failedAt = fullPicsFailedAt[statusId] ?: 0L
        if (failedAt > 0L && currentTimeMillis() - failedAt < FULL_PICS_FAIL_COOLDOWN_MS) return null

        var created: CompletableDeferred<List<Pic>?>? = null
        val deferred = fullPicsFlightLock.withLock {
            fullPicsInFlight[statusId] ?: CompletableDeferred<List<Pic>?>().also {
                fullPicsInFlight[statusId] = it
                created = it
            }
        }
        val mine = created ?: return deferred.await()

        var outcome: List<Pic>? = null
        try {
            val fetched = fullPicsGate.withPermit {
                var pics = emptyList<Pic>()
                if (isClientChannel()) {
                    pics = try {
                        val root = containerGet("statuses/show", mapOf("id" to statusId, "isGetLongText" to "1"))
                        Status.from(root)?.pics.orEmpty()
                    } catch (e: Throwable) {
                        if (e is CancellationException) throw e
                        emptyList()
                    }
                }
                if (pics.size <= 9 && (!isClientChannel() || !cookie().isNullOrBlank())) {
                    pics = try {
                        val mobileRoot = get(
                            Api.url("https://m.weibo.cn/statuses/show", mapOf("id" to statusId)),
                            cookie(),
                            force = false,
                        )
                        Status.from(mobileRoot.optJSONObject("data"))?.pics.orEmpty()
                            .takeIf { it.size > pics.size } ?: pics
                    } catch (e: Throwable) {
                        if (e is CancellationException) throw e
                        pics
                    }
                }
                if (pics.size <= 9) {
                    pics = try {
                        val authCookie = desktopCookieOrNull() ?: visitorFor(null)
                        val desktopRoot = Api.getDesktop(
                            Api.url("https://weibo.com/ajax/statuses/show", mapOf("id" to statusId)),
                            authCookie,
                        )
                        Status.from(desktopRoot)?.pics.orEmpty()
                            .takeIf { it.size > pics.size } ?: pics
                    } catch (e: Throwable) {
                        if (e is CancellationException) throw e
                        pics
                    }
                }
                pics
            }
            if (fetched.size > 9) {
                withContext(Dispatchers.Main.immediate) {
                    putFullPicsOnMain(statusId, fetched)
                }
                outcome = fetched
            } else {
                fullPicsFailedAt[statusId] = currentTimeMillis()
            }
            return outcome
        } catch (c: CancellationException) {
            throw c
        } catch (_: Throwable) {
            fullPicsFailedAt[statusId] = currentTimeMillis()
            return null
        } finally {
            if (!mine.isCompleted) {
                mine.complete(outcome)
            }
            withContext(NonCancellable) {
                fullPicsFlightLock.withLock {
                    if (fullPicsInFlight[statusId] === mine) {
                        fullPicsInFlight.remove(statusId)
                    }
                }
            }
        }
    }

    suspend fun editHistory(mid: String, page: Int = 1): List<EditVersion> {
        if (mid.isBlank()) return emptyList()
        val root = desktopGetWithFallback(
            url = Api.url(
                "https://weibo.com/ajax/statuses/editHistory",
                mapOf("mid" to mid, "page" to page.coerceAtLeast(1).toString()),
            ),
            allowVisitorFallback = true,
            defaultErrorMessage = "编辑记录加载失败",
        )
        val arr = root.optJSONArray("statuses") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                EditVersion.from(arr.optJSONObject(i))?.let(::add)
            }
        }
    }

    private val voteCache = SynchronizedMap<String, VoteInfo>()
    private val statusVoteIdCache = SynchronizedMap<String, String>()
    private val photoPageCache = SynchronizedMap<String, List<Pic>>()
    private val inlineLinkPicsCache = SynchronizedMap<String, List<Pic>>()

    private fun cookieForHost(host: String): String? {
        val lower = host.lowercase()
        return if (lower == "weibo.com" || lower.endsWith(".weibo.com")) {
            desktopCookieOrNull()?.takeIf { it.isNotBlank() } ?: cookie()
        } else {
            cookie()
        }
    }

    private fun hostOf(url: String): String =
        parseUrlHost(url)

    suspend fun resolveShortUrl(url: String): String =
        runCatching { Api.resolveRedirect(url, cookie(), ::cookieForHost) }.getOrDefault(url)

    /** 同步读取已解析过的内联图片缓存；只要全部链接都有缓存就立即返回（避免列表滚动时反复闪动）。 */
    fun cachedInlineImageLinks(urls: List<String>): List<Pic>? {
        if (urls.isEmpty()) return emptyList()
        val out = LinkedHashMap<String, Pic>()
        for (url in urls) {
            val cached = inlineLinkPicsCache[url] ?: return null
            cached.forEach { pic -> out.putIfAbsent(pic.large, pic) }
        }
        return out.values.toList()
    }

    /** 批量解析「查看图片 / 评论配图」短链与 `photo.weibo.com` 链接，供卡片直接内联展示缩略图。 */
    suspend fun resolveInlineImageLinks(urls: List<String>): List<Pic> {
        if (urls.isEmpty()) return emptyList()
        val out = LinkedHashMap<String, Pic>()
        for (raw in urls) {
            val resolvedPics = inlineLinkPicsCache[raw] ?: run {
                val target = com.cobo.app.ui.unwrapWeiboLink(raw)
                val afterShort = if (com.cobo.app.ui.isWeiboShortLink(target)) {
                    com.cobo.app.ui.unwrapWeiboLink(resolveShortUrl(target))
                } else {
                    target
                }
                val fetched = when {
                    com.cobo.app.ui.isImageLink(afterShort) -> {
                        val thumb = normalizeWeiboMediaUrl(afterShort)
                        listOf(Pic(thumb = thumb, large = com.cobo.app.ui.toLargeSinaImageUrl(thumb)))
                    }
                    com.cobo.app.ui.isWeiboPhotoPageLink(afterShort) -> resolveWeiboPhotoPics(afterShort)
                    else -> emptyList()
                }
                // 失败或暂时拿到空列表时不写永久缓存，避免单次 Cookie 失效或超时后整场再也不重试。
                if (fetched.isNotEmpty()) {
                    inlineLinkPicsCache[raw] = fetched
                }
                fetched
            }
            resolvedPics.forEach { pic -> out.putIfAbsent(pic.large, pic) }
        }
        return out.values.toList()
    }

    /**
     * 解析 `photo.weibo.com` 评论配图或图片链接页，尽量抽取出 `sinaimg.cn` 直链以原生看图页打开；
     * 若目标页本身直接 302 到图片直链也一并兼容。解析失败时返回空列表交回网页兜底。
     */
    suspend fun resolveWeiboPhotoPics(url: String): List<Pic> {
        val target = com.cobo.app.ui.resolveWeiboLink(url) ?: url
        if (target.isBlank()) return emptyList()
        photoPageCache[target]?.let { return it }
        com.cobo.app.ui.extractWeiboPhotoPid(target)?.let { pid ->
            val pics = listOf(
                Pic(
                    thumb = "https://wx1.sinaimg.cn/orj360/$pid.jpg",
                    large = "https://wx1.sinaimg.cn/large/$pid.jpg",
                ),
            )
            photoPageCache[target] = pics
            return pics
        }
        if (isClientChannel() && session?.loggedIn != true) {
            runCatching { ensureClientSession() }
        }
        val redirected = resolveShortUrl(target)
        if (com.cobo.app.ui.isImageLink(redirected)) {
            val normalized = normalizeWeiboMediaUrl(redirected)
            val pics = listOf(Pic(thumb = normalized, large = com.cobo.app.ui.toLargeSinaImageUrl(normalized)))
            photoPageCache[target] = pics
            return pics
        }
        com.cobo.app.ui.extractWeiboPhotoPid(redirected)?.let { pid ->
            val pics = listOf(
                Pic(
                    thumb = "https://wx1.sinaimg.cn/orj360/$pid.jpg",
                    large = "https://wx1.sinaimg.cn/large/$pid.jpg",
                ),
            )
            photoPageCache[target] = pics
            return pics
        }
        val host = hostOf(redirected)
        val isDesktopHost = host == "weibo.com" || host.endsWith(".weibo.com")
        var html = runCatching {
            Api.getHtml(redirected, cookieForHost(host), desktop = isDesktopHost)
        }.getOrNull().orEmpty()
        var urls = com.cobo.app.ui.extractSinaImageUrlsFromHtml(html)
        if (urls.isEmpty() && isClientChannel() &&
            (html.isBlank() || html.contains("P_forbid") || html.contains("passport.weibo"))
        ) {
            if (runCatching { refreshClientSession(force = true, bypassCooldown = true) }.getOrDefault(false)) {
                val retried = resolveShortUrl(target)
                val retryHost = hostOf(retried)
                val retryDesktop = retryHost == "weibo.com" || retryHost.endsWith(".weibo.com")
                html = runCatching {
                    Api.getHtml(retried, cookieForHost(retryHost), desktop = retryDesktop)
                }.getOrNull().orEmpty()
                urls = com.cobo.app.ui.extractSinaImageUrlsFromHtml(html)
            }
        }
        if (urls.isEmpty() && isDesktopHost) {
            val mobileHtml = runCatching { Api.getHtml(redirected, cookie(), desktop = false) }.getOrNull().orEmpty()
            urls = com.cobo.app.ui.extractSinaImageUrlsFromHtml(mobileHtml)
        }
        if (urls.isEmpty()) return emptyList()
        val pics = urls.map { img ->
            Pic(thumb = img, large = com.cobo.app.ui.toLargeSinaImageUrl(img))
        }
        photoPageCache[target] = pics
        return pics
    }

    suspend fun resolveStatusVoteId(statusId: String, textHtml: String): String? {
        statusVoteIdCache[statusId]?.let { return it }
        val tcnMatch = Regex("""https?://t\.cn/[a-zA-Z0-9]+""").find(textHtml)
        if (tcnMatch != null) {
            val redirected = resolveShortUrl(tcnMatch.value)
            val vid = extractVoteId(redirected)
            if (vid != null) {
                statusVoteIdCache[statusId] = vid
                return vid
            }
        }
        val resolved = runCatching {
            val root = Api.getDesktop("https://weibo.com/ajax/statuses/show?id=$statusId", desktopCookieOrNull())
            val page = root.optJSONObject("page_info")
            val card = page?.optJSONObject("card_info")
            val voteObj = card?.optJSONObject("vote_object")
            voteObj?.str("id")?.takeIf { it.isNotBlank() }
                ?: extractVoteId(page?.str("page_url"))
                ?: extractVoteIdFromUrlStruct(root.optJSONArray("url_struct"))
        }.getOrNull()
        if (resolved != null) {
            statusVoteIdCache[statusId] = resolved
        }
        return resolved
    }

    suspend fun fetchVote(voteId: String, force: Boolean = false): VoteInfo {
        if (!force) {
            voteCache[voteId]?.let { return it }
        }
        val url = "https://vote.weibo.com/h5/index/index?vote_id=$voteId"
        val html = Api.getHtml(url, cookie())
        val regex = Regex("""window\.__DATA__\s*=\s*(\{.*?\})\s*\|\|\s*''\s*;""", RegexOption.DOT_MATCHES_ALL)
        val match = regex.find(html) ?: throw ApiException("无法解析投票页面数据")
        val root = try {
            JSONObject(match.groupValues[1])
        } catch (_: Throwable) {
            throw ApiException("投票数据格式错误")
        }
        val sk = root.str("sk")
        val vi = root.optJSONObject("vote_info") ?: throw ApiException("未找到投票信息")
        val parsed = parseVoteInfoJson(voteId, sk, vi)
        voteCache[voteId] = parsed
        return parsed
    }

    suspend fun castVote(voteId: String, optionIds: List<String>, sk: String): VoteInfo {
        if (optionIds.isEmpty()) throw ApiException("请选择投票选项")
        val cookie = loginCookie()
        val form = mapOf(
            "vote_id" to voteId,
            "vote_optionids" to optionIds.joinToString(","),
            "sk" to sk,
        )
        val referer = "https://vote.weibo.com/h5/index/index?vote_id=$voteId"
        val root = Api.postVote(
            "https://vote.weibo.com/vote/h5/aj/vote/index",
            form,
            cookie,
            referer,
        )
        val code = root.optInt("code", 0)
        if (code != 1) {
            throw ApiException(root.str("msg").ifBlank { "投票失败 ($code)" })
        }
        val data = root.optJSONObject("data")
        val vi = data?.optJSONObject("vote_info")
        if (vi != null) {
            val parsed = parseVoteInfoJson(voteId, sk, vi)
            voteCache[voteId] = parsed
            return parsed
        }
        return fetchVote(voteId, force = true)
    }

    suspend fun uncastVote(voteId: String, sk: String): VoteInfo {
        val cookie = loginCookie()
        val form = mapOf(
            "vote_id" to voteId,
            "sk" to sk,
        )
        val referer = "https://vote.weibo.com/h5/index/index?vote_id=$voteId"
        val root = Api.postVote(
            "https://vote.weibo.com/vote/h5/aj/cancelvote/index",
            form,
            cookie,
            referer,
        )
        val code = root.optInt("code", 0)
        if (code != 1) {
            throw ApiException(root.str("msg").ifBlank { "取消投票失败 ($code)" })
        }
        val data = root.optJSONObject("data")
        val vi = data?.optJSONObject("vote_info")
        if (vi != null) {
            val parsed = parseVoteInfoJson(voteId, sk, vi)
            voteCache[voteId] = parsed
            return parsed
        }
        return fetchVote(voteId, force = true)
    }

    private val hotflowCommentIds = SynchronizedSet<String>()
    private val hotflowReplyCids = SynchronizedSet<String>()

    private suspend fun tryHotflowComments(
        id: String,
        mid: String,
        maxId: String?,
        maxIdType: Int,
        force: Boolean,
        cookie: String?,
    ): CommentPage? {
        if (cookie.isNullOrBlank() || !cookie.contains("SUB=") || isClientMobileRejected(cookie)) return null
        val params = LinkedHashMap<String, String?>()
        params["id"] = id
        params["mid"] = mid.ifBlank { id }
        if (maxId.isNullOrBlank()) {
            params["max_id_type"] = "0"
        } else {
            params["max_id"] = maxId
            params["max_id_type"] = maxIdType.toString()
        }
        val url = Api.url("https://m.weibo.cn/comments/hotflow", params)
        val root = try {
            Api.get(url, cookie, force)
        } catch (e: ApiHttpException) {
            if (e.code == 432) markClientMobileRejected(cookie)
            return null
        } catch (_: Throwable) {
            return null
        }
        val ok = root.optInt("ok", 1)
        if (ok == -100) {
            markClientMobileRejected(cookie)
            return null
        }
        if (ok != 1) return null
        val data = root.optJSONObject("data") ?: return null
        val arr = data.optJSONArray("data") ?: JSONArray()
        val items = ArrayList<Comment>(arr.length())
        for (i in 0 until arr.length()) {
            Comment.from(arr.optJSONObject(i))?.let(items::add)
        }
        if (maxId.isNullOrBlank() && items.isEmpty()) return null
        return CommentPage(
            items = items,
            maxId = data.str("max_id"),
            maxIdType = data.int("max_id_type"),
        )
    }

    private suspend fun tryHotflowReplies(
        cid: String,
        maxId: String?,
        maxIdType: Int,
        force: Boolean,
        cookie: String?,
    ): CommentPage? {
        if (cookie.isNullOrBlank() || !cookie.contains("SUB=") || isClientMobileRejected(cookie)) return null
        val params = LinkedHashMap<String, String?>()
        params["cid"] = cid
        params["max_id"] = maxId ?: "0"
        params["max_id_type"] = maxIdType.toString()
        val url = Api.url("https://m.weibo.cn/comments/hotFlowChild", params)
        val root = try {
            Api.get(url, cookie, force)
        } catch (e: ApiHttpException) {
            if (e.code == 432) markClientMobileRejected(cookie)
            return null
        } catch (_: Throwable) {
            return null
        }
        val ok = root.optInt("ok", 1)
        if (ok == -100) {
            markClientMobileRejected(cookie)
            return null
        }
        if (ok != 1) return null
        val arr = root.optJSONArray("data") ?: JSONArray()
        val items = ArrayList<Comment>(arr.length())
        for (i in 0 until arr.length()) {
            Comment.from(arr.optJSONObject(i), depth = 1)?.let(items::add)
        }
        if (maxId.isNullOrBlank() && items.isEmpty()) return null
        val total = root.optInt("total_number", 0)
        return CommentPage(
            items = items,
            maxId = root.str("max_id"),
            maxIdType = root.int("max_id_type"),
            nextPage = if (total > 0) total else 0,
        )
    }

    suspend fun comments(
        id: String,
        mid: String,
        sort: CommentSort = CommentSort.Hot,
        maxId: String? = null,
        maxIdType: Int = 0,
        page: Int = 1,
        force: Boolean = false,
        mergeTimeReplies: Boolean = App.settings.mergeTimeCommentReplies,
    ): CommentPage {
        val curPage = page.coerceAtLeast(1)
        if (maxId?.startsWith("dc:") == true) {
            return fetchDesktopComments(id, sort, maxId.removePrefix("dc:"), curPage)
        }
        suspend fun fetchMobileFlatTime(): CommentPage {
            // The chronological list is the plain status page's comment API: a page number per
            // request and `data.max` as the last page, where the hot list hands back a cursor.
            val root = get(
                Api.url("https://m.weibo.cn/api/comments/show", mapOf("id" to id, "page" to curPage.toString())),
                cookie(),
                force,
            )
            val data = root.optJSONObject("data") ?: return CommentPage(emptyList(), "", 0)
            val arr = data.optJSONArray("data") ?: JSONArray()
            val items = ArrayList<Comment>()
            for (i in 0 until arr.length()) {
                Comment.from(arr.optJSONObject(i))?.let(items::add)
            }
            val last = data.optInt("max", 0)
            return CommentPage(
                items = enrichCommentAudioFromDesktop(id, sort, maxId, items),
                maxId = "",
                maxIdType = 0,
                nextPage = if (items.isNotEmpty() && curPage < last) curPage + 1 else 0,
            )
        }
        if (sort == CommentSort.Time) {
            // C10: 默认走桌面端 flow=1 将楼中楼合并在主评论下方，失败时回落平铺时间流；关闭开关则直接走平铺时间流。
            return resolveTimeCommentsWithFallback(
                curPage = curPage,
                maxId = maxId,
                mergeTimeReplies = mergeTimeReplies,
                isClientChannel = isClientChannel(),
                loginMode = loginModeLabel(),
                fetchDesktop = { cursor -> fetchDesktopComments(id, CommentSort.Time, cursor, curPage) },
                fetchClientFlat = {
                    val root = containerGet(
                        "comments/show",
                        mapOf("id" to id, "page" to curPage.toString(), "count" to "20"),
                    )
                    val arr = root.optJSONArray("comments") ?: JSONArray()
                    val items = ArrayList<Comment>(arr.length())
                    for (i in 0 until arr.length()) {
                        Comment.from(arr.optJSONObject(i))?.let(items::add)
                    }
                    val total = root.optInt("total_number", 0)
                    val hasMore = items.isNotEmpty() && (root.optLong("next_cursor", 0L) > 0L || curPage * 20 < total)
                    CommentPage(
                        items = enrichCommentAudioFromDesktop(id, CommentSort.Time, maxId, items),
                        maxId = "",
                        maxIdType = 0,
                        nextPage = if (hasMore) curPage + 1 else 0,
                    )
                },
                fetchMobileFlat = { fetchMobileFlatTime() },
            )
        }
        suspend fun fetchMobile(): CommentPage {
            val params = LinkedHashMap<String, String?>()
            params["id"] = id
            params["mid"] = mid.ifBlank { id }
            if (maxId.isNullOrBlank()) {
                params["max_id_type"] = "0"
            } else {
                params["max_id"] = maxId
                params["max_id_type"] = maxIdType.toString()
            }
            val root = get(
                Api.url("https://m.weibo.cn/comments/hotflow", params),
                cookie(),
                force,
            )
            val data = root.optJSONObject("data") ?: return CommentPage(emptyList(), "", 0)
            val arr = data.optJSONArray("data") ?: JSONArray()
            val items = ArrayList<Comment>()
            for (i in 0 until arr.length()) {
                Comment.from(arr.optJSONObject(i))?.let(items::add)
            }
            return CommentPage(
                items = enrichCommentAudioFromDesktop(id, sort, maxId, items),
                maxId = data.str("max_id"),
                maxIdType = data.int("max_id_type"),
            )
        }

        if (isClientChannel()) {
            var clientError: Throwable? = null
            try {
                // Share 3.9.6 客户端通道的 comments/build_comments 渠道较老，有时不返回铁粉/钻粉 comment_badge；
                // 有可用 SUB Cookie 时优先走 H5 hotflow 拿完整粉丝标识，被拒或空结果立即回落容器通道。
                if (maxId.isNullOrBlank() || hotflowCommentIds.contains(id)) {
                    val hotflowPage = tryHotflowComments(id, mid, maxId, maxIdType, force, cookie())
                    if (hotflowPage != null) {
                        hotflowCommentIds.add(id)
                        return hotflowPage.copy(
                            items = enrichCommentAudioFromDesktop(id, sort, maxId, hotflowPage.items),
                        )
                    }
                    hotflowCommentIds.remove(id)
                }
                val params = LinkedHashMap<String, String?>()
                params["id"] = id
                params["is_show_bulletin"] = "2"
                params["fetch_level"] = "0"
                params["count"] = "20"
                if (maxId.isNullOrBlank()) {
                    params["max_id_type"] = "0"
                } else {
                    params["max_id"] = maxId
                    params["max_id_type"] = maxIdType.toString()
                }
                // 微博 16.12.2 下 `comments/build_comments` 仅支持 POST（GET 会回 errno=10021），
                // 旧版 11.6.3 同样完整支持 POST，因此双版本统一走 POST。
                val root = containerPost("comments/build_comments", queryExtra = params)
                val arr = root.optJSONArray("root_comments") ?: JSONArray()
                val items = ArrayList<Comment>(arr.length())
                for (i in 0 until arr.length()) {
                    Comment.from(arr.optJSONObject(i))?.let(items::add)
                }
                val nextMax = root.str("max_id_str").ifBlank { root.str("max_id") }.let { if (it == "0") "" else it }
                return CommentPage(
                    items = enrichCommentAudioFromDesktop(id, sort, maxId, items),
                    maxId = nextMax,
                    maxIdType = root.int("max_id_type"),
                )
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e)) throw e
                clientError = e
            }
            val attempts = mutableListOf("客户端" to clientError)
            if (maxId.isNullOrBlank() && curPage == 1) {
                val deskRes = runCatching { fetchDesktopComments(id, sort, null, curPage) }
                    .onFailure { if (it is CancellationException) throw it }
                deskRes.getOrNull()?.let { return it }
                deskRes.exceptionOrNull()?.let { attempts.add("桌面端" to it) }
            }
            return try {
                fetchMobile()
            } catch (mobileErr: Throwable) {
                if (mobileErr is CancellationException) throw mobileErr
                attempts.add("移动端" to mobileErr)
                throw enrichFallbackFailure(clientError, attempts, loginModeLabel())
            }
        }
        return try {
            fetchMobile()
        } catch (e: Throwable) {
            if (e is CancellationException || !isAuthRejection(e)) throw e
            if (maxId.isNullOrBlank() && curPage == 1) {
                try {
                    fetchDesktopComments(id, sort, null, curPage)
                } catch (deskErr: Throwable) {
                    if (deskErr is CancellationException) throw deskErr
                    throw enrichFallbackFailure(e, listOf("移动端" to e, "桌面端" to deskErr), loginModeLabel())
                }
            } else {
                throw e
            }
        }
    }

    private fun needsVoiceAudioEnrich(c: Comment): Boolean =
        (c.audio == null && c.textHtml.contains("语音评论")) ||
            (c.reply?.let(::needsVoiceAudioEnrich) == true) ||
            c.replies.any(::needsVoiceAudioEnrich)

    private fun collectAudioMap(list: List<Comment>, out: MutableMap<String, CommentAudio>) {
        for (c in list) {
            c.audio?.let { out[c.id] = it }
            c.reply?.let { r -> r.audio?.let { out[r.id] = it } }
            if (c.replies.isNotEmpty()) collectAudioMap(c.replies, out)
        }
    }

    private fun applyAudioMap(c: Comment, map: Map<String, CommentAudio>): Comment {
        val audio = c.audio ?: map[c.id]
        val textHtml = if (audio != null && c.audio == null) stripVoiceCommentPlaceholder(c.textHtml) else c.textHtml
        val reply = c.reply?.let { applyAudioMap(it, map) }
        val replies = if (c.replies.isEmpty()) c.replies else c.replies.map { applyAudioMap(it, map) }
        return if (audio !== c.audio || textHtml != c.textHtml || reply !== c.reply || replies != c.replies) {
            c.copy(audio = audio, textHtml = textHtml, reply = reply, replies = replies)
        } else {
            c
        }
    }

    /** H5 与旧版客户端通道会剥离 `comment_audio`，仅在检测到 `[语音评论` 占位时按需补查桌面端接口。 */
    private suspend fun enrichCommentAudioFromDesktop(
        statusId: String,
        sort: CommentSort,
        maxId: String?,
        items: List<Comment>,
    ): List<Comment> {
        if (items.none(::needsVoiceAudioEnrich)) return items
        val desk = runCatching { fetchDesktopComments(statusId, sort, maxId, 1) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull() ?: return items
        val audioMap = HashMap<String, CommentAudio>()
        collectAudioMap(desk.items, audioMap)
        if (audioMap.isEmpty()) return items
        return items.map { applyAudioMap(it, audioMap) }
    }

    private suspend fun fetchDesktopComments(
        statusId: String,
        sort: CommentSort,
        maxId: String?,
        curPage: Int,
    ): CommentPage {
        val params = LinkedHashMap<String, String?>()
        params["is_reload"] = "1"
        params["id"] = statusId
        params["is_show_bulletin"] = "2"
        params["is_mix"] = "0"
        params["count"] = "20"
        params["fetch_level"] = "0"
        params["flow"] = if (sort == CommentSort.Time) "1" else "0"
        if (!maxId.isNullOrBlank() && maxId != "0") params["max_id"] = maxId
        val root = desktopGetWithFallback(
            url = Api.url("https://weibo.com/ajax/statuses/buildComments", params),
            allowVisitorFallback = true,
            treatNonOkAsRetryable = true,
            defaultErrorMessage = "评论加载失败",
        )
        return parseDesktopComments(root, curPage, isChronological = sort == CommentSort.Time, currentMaxId = maxId)
    }

    /** 拉取微博转发列表，按页返回带正文、时间与发布者的转发微博；遇 HTTP 432 / 通道被拒时自动在客户端、桌面端与移动端间回落。 */
    suspend fun reposts(
        id: String,
        mid: String,
        page: Int = 1,
        force: Boolean = false,
    ): RepostPage {
        val curPage = page.coerceAtLeast(1)
        val targetId = if (id.isNotBlank() && (id.all(Char::isDigit) || mid.isBlank())) id else mid
        return resolveRepostsWithFallback(
            isClientChannel = isClientChannel(),
            loginMode = loginModeLabel(),
            fetchClient = {
                val root = containerGet(
                    "statuses/repost_timeline",
                    mapOf("id" to targetId, "page" to curPage.toString(), "count" to "20"),
                )
                parseRepostsClient(root, curPage)
            },
            fetchDesktop = { fetchDesktopReposts(targetId, curPage) },
            fetchMobile = {
                val root = get(
                    Api.url(
                        "https://m.weibo.cn/api/statuses/repostTimeline",
                        mapOf("id" to targetId, "page" to curPage.toString()),
                    ),
                    cookie(),
                    force,
                )
                if (root.optInt("ok", 1) == -100) {
                    throw ApiException(root.optString("msg").ifBlank { GUEST_BLOCKED }, "-100")
                }
                parseRepostsWeb(root, curPage)
            },
        )
    }

    private suspend fun fetchDesktopReposts(targetId: String, curPage: Int): RepostPage {
        val url = Api.url(
            "https://weibo.com/ajax/statuses/repostTimeline",
            mapOf("id" to targetId, "page" to curPage.toString()),
        )
        val root = desktopGetWithFallback(
            url = url,
            allowVisitorFallback = true,
            treatNonOkAsRetryable = true,
            defaultErrorMessage = "转发加载失败",
        )
        if (root.optInt("ok", 0) != 1) {
            val msg = root.optString("msg").ifBlank { "转发加载失败" }
            val errno = if (root.has("ok")) root.optInt("ok").toString() else null
            throw ApiException(msg, errno)
        }
        return parseRepostsDesktop(root, curPage)
    }

    /**
     * Replies under one comment ("楼中楼"). The hot list only inlines a preview, so the full
     * thread comes from `comments/hotFlowChild`, paged with the `max_id` cursor it hands back.
     */
    suspend fun commentReplies(
        cid: String,
        maxId: String? = null,
        maxIdType: Int = 0,
        force: Boolean = false,
    ): CommentPage {
        if (maxId?.startsWith("dc:") == true) {
            return fetchDesktopCommentReplies(cid, maxId.removePrefix("dc:"))
        }
        suspend fun fetchMobileReplies(): CommentPage {
            val params = LinkedHashMap<String, String?>()
            params["cid"] = cid
            params["max_id"] = maxId ?: "0"
            params["max_id_type"] = maxIdType.toString()
            val root = get(
                Api.url("https://m.weibo.cn/comments/hotFlowChild", params),
                cookie(),
                force,
            )
            val arr = root.optJSONArray("data") ?: JSONArray()
            val items = ArrayList<Comment>()
            for (i in 0 until arr.length()) {
                Comment.from(arr.optJSONObject(i), depth = 1)?.let(items::add)
            }
            val total = root.optInt("total_number", 0)
            return CommentPage(
                items = items,
                maxId = root.str("max_id"),
                maxIdType = root.int("max_id_type"),
                nextPage = if (total > 0) total else 0,
            )
        }

        if (isClientChannel()) {
            if (maxId.isNullOrBlank() || hotflowReplyCids.contains(cid)) {
                val hotflowPage = tryHotflowReplies(cid, maxId, maxIdType, force, cookie())
                if (hotflowPage != null) {
                    hotflowReplyCids.add(cid)
                    return hotflowPage
                }
                hotflowReplyCids.remove(cid)
            }
            val params = LinkedHashMap<String, String?>()
            params["id"] = cid
            params["is_show_bulletin"] = "2"
            params["fetch_level"] = "1"
            params["count"] = "20"
            params["max_id"] = maxId ?: "0"
            params["max_id_type"] = maxIdType.toString()
            var clientError: Throwable? = null
            try {
                val root = containerPost("comments/build_comments", queryExtra = params)
                val arr = root.optJSONArray("comments") ?: JSONArray()
                val items = ArrayList<Comment>(arr.length())
                for (i in 0 until arr.length()) {
                    Comment.from(arr.optJSONObject(i), depth = 1)?.let(items::add)
                }
                val total = root.optInt("total_number", 0)
                val nextMax = root.str("max_id_str").ifBlank { root.str("max_id") }.let { if (it == "0") "" else it }
                return CommentPage(
                    items = items,
                    maxId = nextMax,
                    maxIdType = root.int("max_id_type"),
                    nextPage = if (total > 0) total else 0,
                )
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e)) throw e
                clientError = e
            }
            val attempts = mutableListOf("客户端" to clientError)
            if (maxId.isNullOrBlank()) {
                val deskRes = runCatching { fetchDesktopCommentReplies(cid, null) }
                    .onFailure { if (it is CancellationException) throw it }
                deskRes.getOrNull()?.let { return it }
                deskRes.exceptionOrNull()?.let { attempts.add("桌面端" to it) }
            }
            return try {
                fetchMobileReplies()
            } catch (mobileErr: Throwable) {
                if (mobileErr is CancellationException) throw mobileErr
                attempts.add("移动端" to mobileErr)
                throw enrichFallbackFailure(clientError, attempts, loginModeLabel())
            }
        }
        return try {
            fetchMobileReplies()
        } catch (e: Throwable) {
            if (e is CancellationException || !isAuthRejection(e) || !maxId.isNullOrBlank()) throw e
            try {
                fetchDesktopCommentReplies(cid, null)
            } catch (deskErr: Throwable) {
                if (deskErr is CancellationException) throw deskErr
                throw enrichFallbackFailure(e, listOf("移动端" to e, "桌面端" to deskErr), loginModeLabel())
            }
        }
    }

    private suspend fun fetchDesktopCommentReplies(
        cid: String,
        maxId: String?,
    ): CommentPage {
        val params = LinkedHashMap<String, String?>()
        params["is_reload"] = "1"
        params["id"] = cid
        params["is_show_bulletin"] = "2"
        params["is_mix"] = "1"
        params["count"] = "20"
        params["fetch_level"] = "1"
        if (!maxId.isNullOrBlank() && maxId != "0") params["max_id"] = maxId
        val root = desktopGetWithFallback(
            url = Api.url("https://weibo.com/ajax/statuses/buildComments", params),
            allowVisitorFallback = true,
            treatNonOkAsRetryable = true,
            defaultErrorMessage = "回复加载失败",
        )
        return parseDesktopCommentReplies(root)
    }

    /**
     * 写操作统一带 st。st 过期时服务端回的是 `HTTP 403` + `errno:100006 请求非法`，而不是
     * JSON 里的普通失败，所以 403 也要当成「st 失效」处理：强制刷新一次 config 再重试，
     * 否则一段时间之后赞、关注、转发会整片 403。
     */
    /**
     * 正文里的 @ 链接只有昵称（`/n/<昵称>`），没有 uid。用用户搜索接口换回 uid，
     * 点 @ 才能在应用内打开主页而不是掉进 WebView。
     */
    suspend fun uidForName(name: String): String? {
        val q = urlEncode(name)
        val root = if (isClientChannel()) {
            val clientRaw = try {
                containerSearchAll(mapOf("containerid" to "100103type=3&q=$q"))
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e)) throw e
                null
            }
            if (clientRaw != null) {
                JSONObject().put("data", clientRaw)
            } else {
                get(
                    Api.url(
                        "https://m.weibo.cn/api/container/getIndex",
                        mapOf("containerid" to "100103type=3&q=$q"),
                    ),
                    cookie(),
                )
            }
        } else {
            get(
                Api.url(
                    "https://m.weibo.cn/api/container/getIndex",
                    mapOf("containerid" to "100103type=3&q=$q"),
                ),
                cookie(),
            )
        }
        val cards = root.optJSONObject("data")?.optJSONArray("cards") ?: return null
        var fallback: String? = null
        for (i in 0 until cards.length()) {
            val group = cards.optJSONObject(i)?.optJSONArray("card_group") ?: continue
            for (j in 0 until group.length()) {
                val user = group.optJSONObject(j)?.optJSONObject("user") ?: continue
                val id = user.str("id")
                if (id.isBlank()) continue
                if (user.str("screen_name") == name) return id
                if (fallback == null) fallback = id
            }
        }
        return fallback
    }

    private suspend fun postJson(url: String, form: Map<String, String>): JSONObject {
        suspend fun sendOnce(forceConfig: Boolean): JSONObject {
            var cfg = config(force = forceConfig)
            if (!forceConfig && cfg.st.isBlank()) {
                cfg = config(force = true)
            }
            val st = cfg.st
            val freshCookie = withMobileXsrfCookie(loginCookie(), st)
            return Api.post(url, form + ("st" to st), freshCookie, st)
        }
        var forcedRetryUsed = false
        var root = try {
            sendOnce(forceConfig = false)
        } catch (e: ApiHttpException) {
            if (!e.isCsrfRejection()) throw e
            forcedRetryUsed = true
            sendOnce(forceConfig = true)
        }
        if (!forcedRetryUsed && shouldRetryMobilePostForSt(
                ok = root.optInt("ok", 0),
                msg = root.str("msg"),
                errmsg = root.str("errmsg"),
                errorCode = extractJsonErrorCode(root),
                isCsrf = isCsrfBody(root),
            )
        ) {
            root = sendOnce(forceConfig = true)
        }
        return root
    }

    private fun isCsrfBody(root: JSONObject): Boolean =
        root.str("errno") == "100006" || root.str("msg").contains("非法")

    private fun ApiHttpException.isCsrfRejection(): Boolean =
        code == 403 || body.contains("100006") || body.contains("请求非法")

    private fun isClientLogin(): Boolean =
        session?.loginType == LOGIN_TYPE_CLIENT

    private fun extractJsonErrorCode(root: JSONObject): String? =
        listOf(
            root.str("errno"),
            root.str("error_code"),
            root.str("code"),
        ).firstOrNull { it.isNotBlank() && it != "0" }

    private fun checkDesktopOk(root: JSONObject, fallback: String): JSONObject {
        if (root.optInt("ok", 0) != 1) {
            val msg = root.str("msg")
                .ifBlank { root.str("errmsg") }
                .ifBlank { root.str("message", fallback) }
            val errno = extractJsonErrorCode(root)
            val verifyUrl = extractVerifyUrlFromJson(root, errno, msg)
            throw ApiException(msg, errno, verifyUrl = verifyUrl)
        }
        return root
    }

    private suspend fun postOkJson(url: String, form: Map<String, String>): JSONObject {
        val root = postJson(url, form)
        val ok = root.optInt("ok", 0)
        if (ok != 1) {
            if (ok == -100) {
                throw ApiException("移动端登录态失效", "-100")
            }
            val dataObj = root.optJSONObject("data")
            val msg = root.str("msg")
                .ifBlank { root.str("errmsg") }
                .ifBlank { root.str("message") }
                .ifBlank { root.str("error") }
                .ifBlank { dataObj?.str("msg").orEmpty() }
                .ifBlank { "操作失败" }
            val errno = extractJsonErrorCode(root) ?: dataObj?.let(::extractJsonErrorCode)
            val verifyUrl = extractVerifyUrlFromJson(root, errno, msg)
            if (msg == "操作失败" && errno.isNullOrBlank()) {
                val keys = root.keys().asSequence().take(8).joinToString(",")
                logDebug("CoboLike", "postOk_empty_fail endpoint=${sanitizeEndpointForDiagnostic(url)} ok=$ok keys=$keys")
            }
            throw ApiException(msg, errno, verifyUrl = verifyUrl)
        }
        return root
    }

    private suspend fun postOk(url: String, form: Map<String, String>): Boolean {
        postOkJson(url, form)
        return true
    }

    suspend fun likeComment(id: String, liked: Boolean): Boolean {
        if (!hasSession()) throw ApiException(LOGIN_REQUIRED, errno = "-100")
        if (!commentLikeInFlight.add(id)) throw ApiException("正在处理点赞，请稍候")
        return try {
            executeRateLimitedLike("c:$id") {
                performCommentLike(id, liked)
            }
            true
        } finally {
            commentLikeInFlight.remove(id)
        }
    }

    private val likeRateLimiter = LikeRateLimiter()
    private val likeInFlight = SynchronizedSet<String>()
    private val commentLikeInFlight = SynchronizedSet<String>()
    private val likeRateLock = Mutex()

    fun isLikeInFlight(id: String): Boolean = id.isNotBlank() && likeInFlight.contains(id)

    fun isCommentLikeInFlight(id: String): Boolean = id.isNotBlank() && commentLikeInFlight.contains(id)

    fun remainingLikeCooldownSeconds(): Int = likeRateLimiter.remainingCooldownSeconds(session?.uid)

    internal fun likeDiagnostics(): com.cobo.app.mcp.LikeDiagnosticsSnapshot {
        val uid = session?.uid.orEmpty()
        return com.cobo.app.mcp.LikeDiagnosticsSnapshot(
            uid = uid,
            loginMode = loginModeLabel(),
            hasDesktopCookie = hasDesktopCookie(),
            hasMobileCookie = session?.cookie?.contains("SUB=") == true,
            remainingCooldownSec = likeRateLimiter.remainingCooldownSeconds(uid),
            activeErrno = likeRateLimiter.activeErrno(),
            clientBypassRemainingSec = likeRateLimiter.clientBypassRemainingSeconds(uid),
            inFlightStatuses = likeInFlight.toSet().toList(),
            inFlightComments = commentLikeInFlight.toSet().toList(),
        )
    }

    private fun syncLikeAccountState() {
        val uid = session?.uid
        likeRateLimiter.bindAccount(uid)
        val remaining = likeRateLimiter.remainingCooldownSeconds(uid)
        if (remaining > 0) {
            App.updateLikeCooldown(likeRateLimiter.cooldownDeadlineMs(uid), remaining)
        } else {
            App.clearLikeCooldown()
        }
    }

    private fun hasDesktopCookie(): Boolean {
        val active = session ?: return false
        if (!hasSession()) return false
        val header = CookieVault.desktopAuthHeader(active.cookies, CookieVault.WEIBO_COM)
            .ifBlank { active.cookie }
        return header.contains("SUB=")
    }

    private fun isDesktopAuthRejection(err: Throwable): Boolean = when (err) {
        is ApiHttpException -> err.code in setOf(401, 403, 418, 432) ||
            (err.code == 400 && (err.body.contains("100003") || err.body.contains("-100") || err.body.contains("请先登录")))
        is ApiException -> err.errno in setOf("-100", "100003") ||
            err.message.orEmpty().contains("请先登录") ||
            err.message.orEmpty() == LOGIN_REQUIRED
        else -> false
    }

    /** C13: 统一包装客户端/移动端点赞与桌面端回落，确保单通道异常与回落轨迹均携带脱敏诊断上下文。 */
    private suspend fun performLikeWithFallback(
        clientPath: String,
        clientForm: Map<String, String>,
        mobileUrl: String,
        mobileForm: Map<String, String>,
        desktopPath: String,
        desktopJsonBody: String,
    ) {
        val mode = loginModeLabel()
        val activeUid = session?.uid
        suspend fun runDesktop() {
            suspend fun sendOnce() {
                checkDesktopOk(desktopPost(desktopPath, json = desktopJsonBody), "操作失败")
            }
            try {
                sendOnce()
                recordLikeDiag("channel=desktop result=success endpoint=$desktopPath")
            } catch (deskErr: Throwable) {
                if (deskErr is CancellationException) throw deskErr
                recordLikeDiag("channel=desktop result=failed endpoint=$desktopPath error=${compactThrowableSummary(deskErr)}")
                val shouldRefreshClient = isClientLogin() &&
                    !isLikeCooldownRateLimit(deskErr) &&
                    isDesktopAuthRejection(deskErr)
                if (shouldRefreshClient && refreshClientSession(force = true)) {
                    refreshDesktopAuth()
                    try {
                        sendOnce()
                        recordLikeDiag("channel=desktop result=success_after_refresh endpoint=$desktopPath")
                        return
                    } catch (retryErr: Throwable) {
                        if (retryErr is CancellationException) throw retryErr
                        throw attachEndpointDiagnostic(retryErr, "桌面端", "https://weibo.com$desktopPath", mode)
                    }
                }
                throw attachEndpointDiagnostic(deskErr, "桌面端", "https://weibo.com$desktopPath", mode)
            }
        }
        val clientChannel = isClientChannel()
        suspend fun runMobile() {
            val reqCookie = session?.cookie
            try {
                postOk(mobileUrl, mobileForm)
                recordLikeDiag("channel=mobile result=success endpoint=${sanitizeEndpointForDiagnostic(mobileUrl)}")
            } catch (mobErr: Throwable) {
                if (mobErr is CancellationException) throw mobErr
                val mobileAuthRejected = (mobErr is ApiException && mobErr.errno == "-100") ||
                    (mobErr is ApiHttpException && mobErr.code == 432)
                if (clientChannel && mobileAuthRejected) {
                    markClientMobileRejected(reqCookie)
                }
                recordLikeDiag("channel=mobile result=failed endpoint=${sanitizeEndpointForDiagnostic(mobileUrl)} error=${compactThrowableSummary(mobErr)}")
                throw attachEndpointDiagnostic(mobErr, "移动端", mobileUrl, mode)
            }
        }
        suspend fun runClient() {
            try {
                containerPost(clientPath, form = clientForm)
                recordLikeDiag("channel=client result=success endpoint=$clientPath")
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                recordLikeDiag("channel=client result=failed endpoint=$clientPath error=${compactThrowableSummary(e)}")
                throw attachEndpointDiagnostic(e, "客户端", "https://api.weibo.cn/2/$clientPath", mode)
            }
        }
        val currentMobileCookie = session?.cookie
        val hasUsableMobileCookie = currentMobileCookie?.contains("SUB=") == true &&
            (!clientChannel || !isClientMobileRejected(currentMobileCookie))
        executeLikeChannels(
            isClientChannel = clientChannel,
            hasDesktopCookie = hasDesktopCookie(),
            hasMobileCookie = hasUsableMobileCookie,
            activeUid = activeUid,
            loginMode = mode,
            limiter = likeRateLimiter,
            runClient = { runClient() },
            runDesktop = { runDesktop() },
            runMobile = { runMobile() },
        )
    }

    private suspend fun performCommentLike(id: String, liked: Boolean) {
        performLikeWithFallback(
            clientPath = if (liked) "like/destroy" else "like/update",
            clientForm = mapOf("object_id" to id, "object_type" to "comment"),
            mobileUrl = if (liked) "https://m.weibo.cn/comment/dislike" else "https://m.weibo.cn/comment/like",
            mobileForm = mapOf("id" to id),
            desktopPath = if (liked) "/ajax/statuses/destroyLike" else "/ajax/statuses/updateLike",
            desktopJsonBody = JSONObject()
                .put("object_id", id)
                .put("object_type", "comment")
                .toString(),
        )
    }

    private suspend fun performLike(id: String, liked: Boolean) {
        performLikeWithFallback(
            clientPath = if (liked) "like/cancel_like" else "like/set_like",
            clientForm = mapOf("id" to id),
            mobileUrl = if (liked) "https://m.weibo.cn/api/attitudes/destroy" else "https://m.weibo.cn/api/attitudes/create",
            mobileForm = if (liked) mapOf("id" to id) else mapOf("id" to id, "attitude" to "heart"),
            desktopPath = if (liked) "/ajax/statuses/cancelLike" else "/ajax/statuses/setLike",
            desktopJsonBody = JSONObject().put("id", id).toString(),
        )
    }

    /** C13: 串行节流点赞请求，首次 20016 延迟 2–3s 自动重试，再失败或触发频控则进入 30–60s 本地冷却。 */
    private suspend fun executeRateLimitedLike(targetKey: String, block: suspend () -> Unit) {
        val activeUid = session?.uid
        likeRateLimiter.bindAccount(activeUid)
        val preCooldown = likeRateLimiter.remainingCooldownSeconds(activeUid)
        if (preCooldown > 0) {
            val errno = likeRateLimiter.activeErrno()
            throw ApiException(formatLikeCooldownMessage(preCooldown, errno), errno)
        }
        likeRateLock.withLock {
            val lockCooldown = likeRateLimiter.remainingCooldownSeconds(activeUid)
            if (lockCooldown > 0) {
                val errno = likeRateLimiter.activeErrno()
                throw ApiException(formatLikeCooldownMessage(lockCooldown, errno), errno)
            }
            val waitMs = likeRateLimiter.nextWaitMs(targetKey)
            if (waitMs > 0L) delay(waitMs)
            val postWaitCooldown = likeRateLimiter.remainingCooldownSeconds(activeUid)
            if (postWaitCooldown > 0) {
                val errno = likeRateLimiter.activeErrno()
                throw ApiException(formatLikeCooldownMessage(postWaitCooldown, errno), errno)
            }
            var finalErr: Throwable? = null
            try {
                block()
                likeRateLimiter.recordSuccess(targetKey)
                App.clearLikeCooldown()
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                if (likeRateLimiter.shouldAutoRetry20016(t, activeUid)) {
                    delay(likeRateLimiter.nextRetryDelayMs())
                    try {
                        block()
                        likeRateLimiter.recordSuccess(targetKey)
                        App.clearLikeCooldown()
                        finalErr = null
                    } catch (retryErr: Throwable) {
                        if (retryErr is CancellationException) throw retryErr
                        finalErr = retryErr
                    }
                } else {
                    finalErr = t
                }
            }
            if (finalErr != null) {
                val cooldownSec = likeRateLimiter.recordFailure(targetKey, activeUid, finalErr)
                if (cooldownSec > 0) {
                    App.updateLikeCooldown(likeRateLimiter.cooldownDeadlineMs(activeUid), cooldownSec)
                }
                throw ApiException(
                    formatLikeErrorMessage(finalErr, cooldownRemainingSec = cooldownSec),
                    extractLikeErrorCode(finalErr).ifBlank { null },
                    finalErr,
                )
            }
        }
    }

    suspend fun like(id: String, liked: Boolean): Boolean {
        if (!hasSession()) throw ApiException(LOGIN_REQUIRED, errno = "-100")
        if (!likeInFlight.add(id)) throw ApiException("正在处理点赞，请稍候")
        return try {
            executeRateLimitedLike("s:$id") {
                performLike(id, liked)
            }
            App.cache.invalidate(
                Api.url("https://m.weibo.cn/statuses/show", mapOf("id" to id)),
                cookie(),
            )
            true
        } finally {
            likeInFlight.remove(id)
        }
    }

    private suspend fun performDesktopFavorite(id: String, favorited: Boolean) {
        val body = JSONObject().put("id", id).toString()
        // 微博桌面端取消收藏接口服务端拼写就是 destoryFavorites，不能改拼写否则 404。
        val path = if (favorited) "/ajax/statuses/destoryFavorites" else "/ajax/statuses/createFavorites"
        val root = desktopPost(path, json = body)
        checkDesktopOk(root, "操作失败")
    }

    /** 切换微博账号里的收藏状态，[favorited] 表示切换前的状态，不影响本地收藏。 */
    suspend fun favorite(id: String, favorited: Boolean): Boolean {
        if (!hasSession()) throw ApiException(LOGIN_REQUIRED, errno = "-100")
        val targetFavorited = !favorited
        try {
            if (isClientChannel()) {
                try {
                    containerPost(
                        if (favorited) "favorites/destroy" else "favorites/create",
                        form = mapOf("id" to id),
                    )
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    if (!isAlreadyMatchingFavoriteState(e, targetFavorited)) {
                        if (hasDesktopCookie() && shouldFallbackFavoriteToDesktop(e)) {
                            performDesktopFavorite(id, favorited)
                        } else {
                            throw e
                        }
                    }
                }
            } else {
                // m.weibo.cn/api/favorites/{create,destroy} 已被微博下线（返回 404 链接无效），统一走桌面端 AJAX 接口。
                performDesktopFavorite(id, favorited)
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            if (!isAlreadyMatchingFavoriteState(t, targetFavorited)) {
                throw ApiException(formatFavoriteErrorMessage(t), (t as? ApiException)?.errno)
            }
        }
        App.cache.invalidate(
            Api.url("https://m.weibo.cn/statuses/show", mapOf("id" to id)),
            cookie(),
        )
        withContext(Dispatchers.Main.immediate) {
            recordCloudFavoriteState(id, targetFavorited)
        }
        return true
    }

    /** 将当前账号的微博收藏合并到全局本地收藏，保留最新 500 条且维持新→旧顺序。 */
    suspend fun syncLocalFavorites(): Int {
        if (!hasSession()) throw ApiException(LOGIN_REQUIRED, errno = "-100")
        return syncFavoritePages(
            store = store,
            current = localFavoriteIds,
            main = Dispatchers.Main.immediate,
            loader = { cursor -> cloudFavorites(cursor, force = true) },
            onComplete = { favoritesVersion++ },
        )
    }

    /**
     * 关注 / 取消关注。
     *
     * 容器通道的 `friendships/create`、`friendships/destroy` 要求 Share appkey 拿到该接口授权，
     * 微博收紧后只会返回 `40314 permission denied! Need a high level appkey!`。这种情况改走网页通道：
     * 先试 H5 的 `m.weibo.cn/api/friendships/create`（带 `st`），再退桌面 AJAX
     * `weibo.com/ajax/friendships/create`（写操作必须 form-encoded，`create` 用 `friend_uid`、
     * `destory` 用 `uid`，拼写按上游实际实现保留）。
     */
    suspend fun follow(uid: String, follow: Boolean): Boolean {
        if (uid.isBlank()) throw ApiException("用户不存在")
        if (!followInFlight.add(uid)) return false
        try {
            var lastFailure: Throwable? = null
            if (isClientChannel()) {
                try {
                    containerPost(
                        if (follow) "friendships/create" else "friendships/destroy",
                        form = mapOf("uid" to uid),
                    )
                    applyFollow(uid, follow)
                    return true
                } catch (c: CancellationException) {
                    throw c
                } catch (t: Throwable) {
                    if (!isAppkeyRejection(t)) throw t
                    lastFailure = t
                }
            }
            try {
                followViaMobileWeb(uid, follow)
                applyFollow(uid, follow)
                return true
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                lastFailure = t
            }
            try {
                followViaDesktop(uid, follow)
                applyFollow(uid, follow)
                return true
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                lastFailure = t
            }
            throw lastFailure?.takeIf { it is ApiException && !isAppkeyRejection(it) }
                ?: ApiException("关注失败，请稍后重试")
        } finally {
            followInFlight.remove(uid)
        }
    }

    /** 跟随关注状态变化刷新个人主页缓存，并落一次本地覆盖值。 */
    private suspend fun applyFollow(uid: String, follow: Boolean) {
        App.cache.invalidate(
            Api.url(
                "https://m.weibo.cn/api/container/getIndex",
                mapOf("type" to "uid", "value" to uid),
            ),
            loginCookie(),
        )
        withContext(Dispatchers.Main.immediate) {
            recordFollowState(uid, follow)
        }
    }

    private suspend fun followViaMobileWeb(uid: String, follow: Boolean) {
        val cookie = loginCookie()
        val url = if (follow) {
            "https://m.weibo.cn/api/friendships/create"
        } else {
            // The mobile web app really uses this spelling for unfollow.
            "https://m.weibo.cn/api/friendships/destory"
        }
        var st = st()
        var root = Api.post(url, mapOf("uid" to uid, "st" to st), cookie, st)
        if (!root.has("data") && root.optInt("ok", 0) != 1 &&
            root.str("msg").contains("st", ignoreCase = true)
        ) {
            st = config(force = true).st
            root = Api.post(url, mapOf("uid" to uid, "st" to st), cookie, st)
        }
        val ok = root.has("data") || root.optInt("ok", 0) == 1
        if (!ok) {
            throw ApiException(
                root.str("msg", "操作失败"),
                root.str("errno").ifBlank { null },
            )
        }
    }

    /**
     * 桌面端关注：网页版对这两个接口的参数名不对称——关注传 `friend_uid`，
     * 取消关注传 `uid`，而且取消关注的路径上游拼成了 `destory`。
     */
    private suspend fun followViaDesktop(uid: String, follow: Boolean) {
        if (!hasDesktopCookie()) throw ApiException(LOGIN_REQUIRED)
        val path = if (follow) "/ajax/friendships/create" else "/ajax/friendships/destory"
        val form = if (follow) mapOf("friend_uid" to uid) else mapOf("uid" to uid)
        checkDesktopOk(desktopPost(path, form = form), "操作失败")
    }

    suspend fun comment(
        id: String,
        mid: String,
        text: String,
        picIds: List<String> = emptyList(),
        alsoRepost: Boolean = false,
    ): Boolean {
        createComment(id, mid, text, picIds, alsoRepost = alsoRepost)
        return true
    }

    suspend fun createComment(
        id: String,
        mid: String,
        text: String,
        picIds: List<String> = emptyList(),
        alsoRepost: Boolean = false,
    ): Comment {
        val effectiveText = if (picIds.isNotEmpty() && text.isBlank()) "图片评论" else text
        val useDesktopWebForRepost = alsoRepost && shouldUseDesktopWebPublish()
        val parsed = if (useDesktopWebForRepost && (isClientLogin() || hasDesktopCookie())) {
            val root = desktopPostFormAuthenticated(
                "/ajax/comments/create",
                form = buildDesktopCommentForm(id, effectiveText, picIds, alsoRepost = true),
            )
            checkDesktopOk(root, "评论失败")
            Comment.from(root.optJSONObject("data")) ?: Comment.from(root)
        } else if (isClientChannel()) {
            val mediaList = picIds.map { fid ->
                uploadedContainerMedia.remove(fid) ?: ContainerApi.UploadedMedia(fid = fid)
            }
            val root = containerPost(
                "comments/create",
                form = ContainerApi.buildCommentParts(id, effectiveText, mediaList, alsoRepost = alsoRepost),
                uaOverride = if (alsoRepost) publishClientUaResolver() else null,
            )
            Comment.from(root) ?: Comment.from(root.optJSONObject("data"))
        } else if ((picIds.isNotEmpty() || alsoRepost) && hasDesktopCookie()) {
            // 桌面端明确支持 is_repost 字段，带图或同时转发且有桌面 Cookie 时直走桌面通道，避免 H5 回落重复发送。
            val root = desktopPost(
                "/ajax/comments/create",
                form = buildDesktopCommentForm(id, effectiveText, picIds, alsoRepost = alsoRepost),
            )
            checkDesktopOk(root, "评论失败")
            Comment.from(root.optJSONObject("data")) ?: Comment.from(root)
        } else {
            // The mobile endpoint takes the body as `content`; `comment` gets rejected as 100013 参数缺失.
            val form = buildMobileCommentForm(id, mid, effectiveText, picIds, alsoRepost = alsoRepost)
            val root = try {
                postOkJson("https://m.weibo.cn/api/comments/create", form)
            } catch (e: Throwable) {
                if (e is CancellationException || !shouldFallbackLikeToDesktop(e) || !hasDesktopCookie()) {
                    throw e
                }
                val deskRoot = desktopPost(
                    "/ajax/comments/create",
                    form = buildDesktopCommentForm(id, effectiveText, picIds, alsoRepost = alsoRepost),
                )
                checkDesktopOk(deskRoot, "评论失败")
                deskRoot
            }
            Comment.from(root.optJSONObject("data")) ?: Comment.from(root)
        }
        App.cache.clear()
        return parsed ?: buildLocalFallbackComment(effectiveText)
    }

    private fun buildLocalFallbackComment(text: String): Comment {
        val currentUid = session?.uid.orEmpty()
        val account = runCatching {
            val all = App.store.peekAccounts() ?: App.store.accounts()
            all.firstOrNull { it.uid == currentUid }
        }.getOrNull()
        val uid = account?.uid?.ifBlank { currentUid } ?: currentUid
        val user = if (uid.isNotBlank() || !account?.name.isNullOrBlank()) {
            User(
                id = uid,
                name = account?.name?.ifBlank { "我" } ?: "我",
                avatar = account?.avatar.orEmpty(),
            )
        } else {
            null
        }
        val escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\n", "<br/>")
        return Comment(
            id = "local_comment_${currentTimeMillis()}",
            textHtml = escaped,
            user = user,
            createdAt = "刚刚",
            likes = 0,
        )
    }

    /**
     * Answers a comment inside its own thread. `cid` is the comment being answered: a top-level
     * comment id for the first reply, or a reply id to nest under that particular reply. The
     * created reply comes back so the thread can show it without re-reading a lagging list.
     */
    suspend fun replyComment(
        id: String,
        mid: String,
        cid: String,
        text: String,
        picIds: List<String> = emptyList(),
    ): Comment {
        val effectiveText = if (picIds.isNotEmpty() && text.isBlank()) "图片评论" else text
        if (isClientChannel()) {
            val mediaList = picIds.map { fid ->
                uploadedContainerMedia.remove(fid) ?: ContainerApi.UploadedMedia(fid = fid)
            }
            val root = containerPost(
                "comments/reply",
                form = ContainerApi.buildReplyCommentParts(id, cid, effectiveText, mediaList),
            )
            App.cache.clear()
            return Comment.from(root, depth = 1) ?: throw ApiException("回复失败")
        }
        if (picIds.isNotEmpty() && hasDesktopCookie()) {
            val root = desktopPost(
                "/ajax/comments/reply",
                form = mapOf(
                    "id" to id,
                    "cid" to cid,
                    "comment" to effectiveText,
                    "pic_id" to picIds.joinToString(","),
                    "is_repost" to "0",
                    "is_comment" to "0",
                ),
            )
            checkDesktopOk(root, "回复失败")
            App.cache.clear()
            return Comment.from(root.optJSONObject("data"), depth = 1)
                ?: throw ApiException("回复失败")
        }
        val form = LinkedHashMap<String, String>()
        form["id"] = id
        form["mid"] = mid.ifBlank { id }
        form["cid"] = cid
        form["content"] = effectiveText
        if (picIds.isNotEmpty()) form["picId"] = picIds.joinToString(",")
        val root = try {
            postJson("https://m.weibo.cn/api/comments/reply", form)
        } catch (e: Throwable) {
            if (e is CancellationException || !shouldFallbackLikeToDesktop(e) || !hasDesktopCookie()) {
                throw e
            }
            val deskForm = LinkedHashMap<String, String>()
            deskForm["id"] = id
            deskForm["cid"] = cid
            deskForm["comment"] = effectiveText
            if (picIds.isNotEmpty()) deskForm["pic_id"] = picIds.joinToString(",")
            deskForm["is_repost"] = "0"
            deskForm["is_comment"] = "0"
            desktopPost("/ajax/comments/reply", form = deskForm)
        }
        checkDesktopOk(root, "回复失败")
        App.cache.clear()
        return Comment.from(root.optJSONObject("data"), depth = 1)
            ?: throw ApiException("回复失败")
    }

    suspend fun repost(
        id: String,
        mid: String,
        text: String,
        visible: Int = 0,
        picIds: List<String> = emptyList(),
        listId: String? = null,
        isComment: Boolean = false,
    ): Boolean {
        val effectiveText = effectiveRepostText(text, isComment)
        val useDesktopWeb = shouldUseDesktopWebPublish()
        val ok = if (useDesktopWeb && (isClientLogin() || hasDesktopCookie())) {
            picIds.forEach { uploadedPicMimes.remove(it) }
            val form = buildDesktopRepostForm(
                id = id,
                comment = effectiveText,
                visible = visible,
                picIds = picIds,
                listId = listId,
                isComment = isComment,
            )
            val root = desktopPostFormAuthenticated(
                path = "/ajax/statuses/normal_repost",
                form = form,
                referer = "https://weibo.com/",
            )
            parseDesktopPublishResult(root, fallback = "转发失败")
            true
        } else if (!useDesktopWeb && isClientChannel()) {
            if (picIds.isNotEmpty()) {
                val mediaList = picIds.map { fid ->
                    uploadedContainerMedia.remove(fid) ?: ContainerApi.UploadedMedia(fid = fid)
                }
                val parts = ContainerApi.buildRepostParts(
                    id = id,
                    text = effectiveText,
                    visible = visible,
                    media = mediaList,
                    listId = listId,
                    isComment = isComment,
                )
                containerPostMultipart(
                    "statuses/repost",
                    parts = parts,
                    queryExtra = mapOf(
                        "luicode" to "10000001",
                        "uicode" to "10000713",
                        "moduleID" to "704",
                    ),
                    uaOverride = publishClientUaResolver(),
                )
            } else {
                val form = ContainerApi.buildRepostParts(
                    id = id,
                    text = effectiveText,
                    visible = visible,
                    listId = listId,
                    isComment = isComment,
                )
                containerPost("statuses/repost", form = form, uaOverride = publishClientUaResolver())
            }
            true
        } else {
            val form = buildMobileRepostForm(
                id = id,
                mid = mid,
                text = text,
                visible = visible,
                picIds = picIds,
                listId = listId,
                isComment = isComment,
            )
            postOk("https://m.weibo.cn/api/statuses/repost", form)
        }
        App.cache.clear()
        return ok
    }

    sealed interface EditableStatusMedia {
        data class Existing(val pic: Pic, val keepLive: Boolean = pic.isLive) : EditableStatusMedia
        data class Uploaded(val fid: String) : EditableStatusMedia
    }

    /** 编辑微博走客户端容器通道 `statuses/modify_weibo` / `statuses/modify_repost`。 */
    fun supportsEditStatus(): Boolean = isClientChannel()

    suspend fun editStatus(
        status: Status,
        text: String,
        mediaEntries: List<EditableStatusMedia>,
        visible: Int = 0,
        listId: String? = null,
    ): Status {
        if (!isClientChannel()) {
            throw ApiException("网页登录暂不支持编辑微博，请使用客户端登录后重试")
        }
        val targetMid = status.mid.ifBlank { status.id }
        if (targetMid.isBlank()) throw ApiException("无法识别要编辑的微博")
        val mediaList = mediaEntries.mapNotNull { entry ->
            when (entry) {
                is EditableStatusMedia.Existing -> {
                    val fid = entry.pic.resolvedPicId()
                    if (fid.isBlank()) return@mapNotNull null
                    val liveUsid = if (entry.keepLive) entry.pic.resolvedLiveVideoUsid() else ""
                    ContainerApi.UploadedMedia(
                        fid = fid,
                        subtype = if (liveUsid.isNotBlank()) "livephoto" else "",
                        videoFid = liveUsid,
                    )
                }
                is EditableStatusMedia.Uploaded -> {
                    if (entry.fid.isBlank()) return@mapNotNull null
                    uploadedContainerMedia.remove(entry.fid) ?: ContainerApi.UploadedMedia(fid = entry.fid)
                }
            }
        }
        val resp = if (status.retweeted != null) {
            val originalId = status.retweeted.id.ifBlank { status.retweeted.mid }
            if (originalId.isBlank()) throw ApiException("无法识别原微博")
            val parts = ContainerApi.buildEditRepostParts(
                mid = targetMid,
                originalId = originalId,
                text = text,
                visible = visible,
                media = mediaList,
                listId = listId,
            )
            containerPostMultipart("statuses/modify_repost", parts = parts, uaOverride = publishClientUaResolver())
        } else {
            val parts = ContainerApi.buildEditWeiboParts(
                mid = targetMid,
                text = text,
                visible = visible,
                media = mediaList,
                listId = listId,
            )
            containerPostMultipart("statuses/modify_weibo", parts = parts, uaOverride = publishClientUaResolver())
        }
        App.cache.clear()
        val parsed = Status.from(resp, fullText = true)
            ?: Status.from(resp.optJSONObject("status"), fullText = true)
            ?: Status.from(resp.optJSONObject("data"), fullText = true)
            ?: runCatching { detail(status.id, force = true) }.getOrNull()
        val updated = if (parsed != null) {
            parsed.copy(
                user = parsed.user ?: status.user,
                retweeted = parsed.retweeted ?: status.retweeted,
                editCount = maxOf(parsed.editCount, status.editCount + 1),
            )
        } else {
            status.copy(
                textHtml = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br/>"),
                editCount = status.editCount + 1,
                visibility = when (visible) {
                    1 -> StatusVisibility(type = 1, label = "私密")
                    2 -> StatusVisibility(type = 2, label = "密友可见")
                    3 -> StatusVisibility(type = 3, label = "指定分组可见", listId = listId.orEmpty())
                    6 -> StatusVisibility(type = 6, label = "好友圈")
                    10 -> StatusVisibility(type = 10, label = "仅粉丝可见")
                    else -> null
                },
            )
        }
        withContext(Dispatchers.Main.immediate) {
            recordEditedStatus(updated)
        }
        App.notifyPublished()
        App.requestDetailRefresh(status.id)
        if (targetMid != status.id) App.requestDetailRefresh(targetMid)
        return updated
    }

    suspend fun publish(
        text: String,
        picIds: List<String>,
        visible: Int = 0,
        listId: String? = null,
        superTopic: PublishSuperTopic? = null,
    ): Boolean {
        val normalizedTopicId = if (superTopic != null) {
            normalizePublishSuperTopicId(superTopic.containerId)
                ?: throw ApiException("超话参数无效")
        } else {
            null
        }
        val finalText = if (superTopic != null) {
            formatSuperTopicPublishContent(text, superTopic.title)
        } else {
            text
        }
        val effectiveVisible = if (normalizedTopicId != null) 0 else visible
        val effectiveListId = if (normalizedTopicId != null) null else listId
        val useDesktopWeb = shouldUseDesktopWebPublish()
        val ok = if (useDesktopWeb && (isClientLogin() || hasDesktopCookie())) {
            val picMimes = picIds.mapNotNull { pid ->
                uploadedPicMimes.remove(pid)?.let { pid to it }
            }.toMap()
            val form = buildDesktopPublishForm(
                text = finalText,
                visible = effectiveVisible,
                picIds = picIds,
                picMimes = picMimes,
                listId = effectiveListId,
                superTopicId = normalizedTopicId,
                syncMblog = superTopic?.syncToTimeline ?: true,
            )
            val root = desktopPostFormAuthenticated(
                path = "/ajax/statuses/update",
                form = form,
                referer = if (normalizedTopicId != null) {
                    "https://weibo.com/p/$normalizedTopicId/super_index"
                } else {
                    "https://weibo.com/"
                },
            )
            parseDesktopPublishResult(root)
            true
        } else if (!useDesktopWeb && isClientChannel()) {
            val mediaList = picIds.map { fid ->
                uploadedContainerMedia.remove(fid) ?: ContainerApi.UploadedMedia(fid = fid)
            }
            val parts = ContainerApi.buildPublishParts(
                text = finalText,
                visible = effectiveVisible,
                media = mediaList,
                listId = effectiveListId,
                superTopicId = normalizedTopicId,
                syncMblog = superTopic?.syncToTimeline ?: true,
            )
            containerPostMultipart("statuses/send", parts = parts, uaOverride = publishClientUaResolver())
            true
        } else if (normalizedTopicId != null) {
            if (!hasDesktopCookie()) {
                throw ApiException("当前网页登录缺少桌面端会话，暂不支持带超话发布，请重新登录或切换客户端登录")
            }
            val picMimes = picIds.mapNotNull { pid ->
                uploadedPicMimes.remove(pid)?.let { pid to it }
            }.toMap()
            val form = buildDesktopPublishForm(
                text = finalText,
                visible = effectiveVisible,
                picIds = picIds,
                picMimes = picMimes,
                listId = effectiveListId,
                superTopicId = normalizedTopicId,
                syncMblog = superTopic?.syncToTimeline ?: true,
            )
            val root = desktopPostFormAuthenticated(
                path = "/ajax/statuses/update",
                form = form,
                referer = "https://weibo.com/p/$normalizedTopicId/super_index",
            )
            parseDesktopPublishResult(root)
            true
        } else {
            picIds.forEach { uploadedPicMimes.remove(it) }
            val form = LinkedHashMap<String, String>()
            form["content"] = finalText
            form["visible"] = effectiveVisible.toString()
            if (effectiveVisible == 3 && !effectiveListId.isNullOrBlank()) form["list_id"] = effectiveListId
            if (picIds.isNotEmpty()) form["pic_ids"] = picIds.joinToString(",")
            postOk("https://m.weibo.cn/api/statuses/update", form)
        }
        App.cache.clear()
        return ok
    }

    suspend fun deleteStatus(id: String, mid: String = ""): Boolean {
        val targetMid = mid.ifBlank { id }
        val ok = if (isClientChannel()) {
            containerPost("statuses/destroy", form = mapOf("id" to targetMid))
            true
        } else {
            postOk(
                "https://m.weibo.cn/profile/delMyblog",
                mapOf("mid" to targetMid),
            )
        }
        store.removeFavorite(id)
        if (targetMid != id) store.removeFavorite(targetMid)
        store.markHistoryDeleted(id, targetMid)
        withContext(Dispatchers.Main.immediate) {
            if (localFavoriteIds.remove(id) != null || (targetMid != id && localFavoriteIds.remove(targetMid) != null)) {
                favoritesVersion++
            }
            deletedStatusIds[id] = true
            if (targetMid.isNotBlank()) deletedStatusIds[targetMid] = true
            deletedVersion++
        }
        App.cache.clear()
        return ok
    }

    suspend fun deleteComment(cid: String) {
        if (!hasSession()) throw ApiException(LOGIN_REQUIRED, errno = "-100")
        val attempts = ArrayList<Throwable>(3)
        suspend fun attempt(block: suspend () -> Unit): Boolean = try {
            block()
            true
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            attempts += e
            false
        }
        val done = (isClientChannel() && attempt { containerPost("comments/destroy", form = mapOf("cid" to cid)) }) ||
            (hasDesktopCookie() && attempt {
                checkDesktopOk(desktopPost("/ajax/comments/destroy", form = mapOf("cid" to cid)), "删除失败")
            }) ||
            (session?.cookie?.contains("SUB=") == true && attempt {
                postOk("https://m.weibo.cn/comments/destroy", mapOf("cid" to cid))
            })
        if (!done) throw attempts.firstOrNull() ?: ApiException("删除失败")
        withContext(Dispatchers.Main.immediate) { deletedCommentIds[cid] = true }
        App.cache.clear()
    }

    suspend fun emotions(): List<EmojiSection> {
        val activeCookie = cookie().orEmpty()
        if (cachedEmotionSections.isNotEmpty() && cachedEmotionCookie == activeCookie) {
            return cachedEmotionSections
        }
        val sections = try {
            val root = Api.getDesktop("https://weibo.com/ajax/statuses/config", activeCookie)
            parseWeiboEmotions(root)
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            emptyList()
        }
        if (sections.isNotEmpty()) {
            cachedEmotionSections = sections
            cachedEmotionCookie = activeCookie
            return sections
        }
        return FallbackWeiboEmojiSections
    }

    suspend fun mentionCandidates(query: String): List<User> {
        val friends = loadMentionFriends()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return friends.take(20)
        val merged = LinkedHashMap<String, User>()
        friends.filter { it.name.contains(trimmed, ignoreCase = true) }
            .forEach { merged.putIfAbsent(it.id, it) }
        val searched = try {
            searchUsers(trimmed, page = 1, force = false)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            emptyList()
        }
        searched.forEach { merged.putIfAbsent(it.id, it) }
        return merged.values.take(20)
    }

    private suspend fun loadMentionFriends(): List<User> {
        val uid = session?.uid.orEmpty()
        if (cachedMentionFriends.isNotEmpty() && cachedMentionUid == uid) {
            return cachedMentionFriends
        }
        if (isClientChannel() && uid.isNotBlank()) {
            val containerFriends = runCatching {
                val root = containerGet(
                    "friendships/friends",
                    mapOf("uid" to uid, "count" to "30", "cursor" to "0"),
                )
                val arr = root.optJSONArray("users")
                buildList<User> {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            User.from(arr.optJSONObject(i))?.let(::add)
                        }
                    }
                }
            }.getOrDefault(emptyList())
            if (containerFriends.isNotEmpty()) {
                cachedMentionFriends = containerFriends
                cachedMentionUid = uid
                return containerFriends
            }
        }
        val cookie = cookie() ?: return emptyList()
        val fromCompose = try {
            val root = get(
                Api.url("https://m.weibo.cn/api/friendships/friends", mapOf("page" to "1")),
                cookie,
                force = false,
            )
            val arr = root.optJSONObject("data")?.optJSONArray("users")
            buildList<User> {
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        User.from(arr.optJSONObject(i))?.let(::add)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            emptyList()
        }
        val fromDesktop = if (fromCompose.isEmpty() && hasDesktopCookie() && uid.isNotBlank()) {
            runCatching {
                val root = desktopGetAuthenticated(
                    Api.url("https://weibo.com/ajax/friendships/friends", mapOf("uid" to uid, "page" to "1")),
                )
                val arr = root.optJSONArray("users")
                buildList<User> {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            User.from(arr.optJSONObject(i))?.let(::add)
                        }
                    }
                }
            }.onFailure { if (it is CancellationException) throw it }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val result = if (fromCompose.isNotEmpty() || fromDesktop.isNotEmpty() || uid.isBlank()) {
            fromCompose.ifEmpty { fromDesktop }
        } else {
            try {
                relations(uid, RelationKind.Following, page = 1, force = false)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                emptyList()
            }
        }
        if (result.isNotEmpty()) {
            cachedMentionFriends = result
            cachedMentionUid = uid
        }
        return result
    }

    suspend fun topicCandidates(query: String): List<TopicSuggestion> {
        val trimmed = query.trim().trim('#')
        val cookie = cookie()
        if (trimmed.isEmpty()) {
            if (cachedHotspotTopics.isNotEmpty()) return cachedHotspotTopics
            val hotTopics = if (isClientChannel()) {
                emptyList()
            } else {
                try {
                    val root = get("https://m.weibo.cn/api/suggest/hotspot", cookie, force = false)
                    parseHotspotTopics(root)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    emptyList()
                }
            }
            val result = if (hotTopics.isNotEmpty()) {
                hotTopics
            } else {
                try {
                    hot(HotBoard.Realtime, force = false).take(20).map {
                        TopicSuggestion(title = it.title, desc = it.label)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    emptyList()
                }
            }
            if (result.isNotEmpty()) cachedHotspotTopics = result
            return result.take(20)
        }
        val out = LinkedHashMap<String, TopicSuggestion>()
        if (!isClientChannel()) {
            try {
                val root = get(
                    Api.url("https://m.weibo.cn/api/suggest/shotspot", mapOf("keyword" to trimmed)),
                    cookie,
                    force = false,
                )
                parseHotspotTopics(root).forEach { out.putIfAbsent(it.title, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
        if (out.isEmpty()) {
            try {
                searchTopics(trimmed, page = 1, force = false).forEach {
                    val clean = it.title.trim('#')
                    if (clean.isNotBlank()) out.putIfAbsent(clean, TopicSuggestion(clean, it.desc1))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            }
        }
        out.putIfAbsent(trimmed, TopicSuggestion(title = trimmed, desc = "新话题"))
        return out.values.take(20)
    }

    fun supportsLivePhotoPublish(): Boolean = isClientChannel() && !shouldUseDesktopWebPublish()

    suspend fun uploadImage(
        uri: PlatformUri,
        asLivePhoto: Boolean = false,
        preferDesktop: Boolean = false,
        forPublish: Boolean = false,
    ): String {
        val bytes = PickedMediaRegistry.readBytes(uri) ?: throw ApiException("无法读取图片")
        val mime = PickedMediaRegistry.mimeType(uri) ?: "image/jpeg"
        val name = when {
            mime.contains("png") -> "pic.png"
            mime.contains("gif") -> "pic.gif"
            mime.contains("webp") -> "pic.webp"
            else -> "pic.jpg"
        }
        val useDesktopWeb = forPublish && shouldUseDesktopWebPublish()
        val motionParts = MotionPhotoParser.extract(App.context, uri)
            ?: if (mime.contains("jpeg", ignoreCase = true) || mime.contains("jpg", ignoreCase = true) || MotionPhotoParser.hasJpegHeader(bytes)) {
                MotionPhotoParser.extract(bytes)
            } else {
                null
            }
        if (asLivePhoto && motionParts != null && isClientChannel() && !useDesktopWeb) {
            val videoFileName = if (motionParts.videoMime.contains("mp4", ignoreCase = true)) "live.mp4" else "live.mov"
            val uploaded = withContainerAuth { uid, gsid, aid, clientFrom ->
                ContainerApi.uploadLivePhoto(
                    uid = uid,
                    gsid = gsid,
                    aid = aid,
                    stillBytes = motionParts.stillBytes,
                    videoBytes = motionParts.videoBytes,
                    stillFileName = name,
                    videoFileName = videoFileName,
                    clientFrom = clientFrom,
                )
            }
            uploadedContainerMedia[uploaded.fid] = uploaded
            uploadedPicMimes[uploaded.fid] = mime
            return uploaded.fid
        }
        val uploadBytes = motionParts?.stillBytes ?: bytes
        if (isClientChannel() && !useDesktopWeb) {
            val md5Hex = ContainerApi.md5Hex(uploadBytes)
            val uploaded = withContainerAuth { uid, gsid, aid, clientFrom ->
                ContainerApi.uploadPic(uid, gsid, aid, uploadBytes, name, md5Hex, clientFrom = clientFrom)
            }
            uploadedContainerMedia[uploaded.fid] = uploaded
            uploadedPicMimes[uploaded.fid] = mime
            return uploaded.fid
        }
        if (isClientLogin() || ((preferDesktop || useDesktopWeb) && hasDesktopCookie())) {
            if (isClientLogin()) {
                val active = session
                if (active != null && (!active.loggedIn || !desktopCookieOrNull().orEmpty().contains("SUB="))) {
                    refreshClientSession(force = true)
                } else {
                    ensureClientSession()
                }
                if (useDesktopWeb && !hasDesktopCookie()) {
                    throw ApiException("当前账号缺少微博网页版会话，请重新登录或切换其他发帖设备")
                }
            }
            val md5Hex = ContainerApi.md5Hex(uploadBytes)
            try {
                val root = Api.uploadDesktopPic(uploadBytes, session?.uid.orEmpty(), md5Hex, mime, desktopCookie())
                val pid = root.optJSONObject("pic")?.str("pid").orEmpty()
                    .ifBlank { root.optJSONObject("data")?.optJSONObject("pics")?.optJSONObject("pic_1")?.str("pid").orEmpty() }
                if (pid.isBlank()) throw ApiException(root.str("msg").ifBlank { root.str("errno", "图片上传失败") })
                uploadedPicMimes[pid] = mime
                return pid
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                if (isClientLogin() || useDesktopWeb) throw e
            }
        }
        val cookie = loginCookie()
        val st = st()
        val root = Api.upload(
            "https://m.weibo.cn/api/statuses/uploadPic",
            uploadBytes,
            name,
            mime,
            cookie,
            st,
        )
        val id = root.str("pic_id")
        if (id.isBlank()) throw ApiException(root.str("msg", "图片上传失败"))
        uploadedPicMimes[id] = mime
        return id
    }

    suspend fun messages(page: Int, force: Boolean = false): List<MessageItem> {
        val raw = fetchMessages(page, force)
        return filterVisibleConversations(raw, store.hiddenConversationKeys())
    }

    private fun canTryWebIm(): Boolean {
        val active = session ?: return false
        if (active.loginType == LOGIN_TYPE_CLIENT && active.gsid.isNotBlank()) return true
        return desktopCookieOrNull().orEmpty().contains("SUB=")
    }

    private suspend fun fetchMessages(page: Int, force: Boolean): List<MessageItem> {
        if (page <= 1) clientMessagesUsingWebIm = false
        val tryWebIm = canTryWebIm() && (page <= 1 || clientMessagesUsingWebIm)
        if (tryWebIm) {
            try {
                val items = clientMessages(page)
                if (page <= 1) clientMessagesUsingWebIm = true
                if (items.isNotEmpty() || page > 1 || !isClientChannel()) return items
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (page > 1 && clientMessagesUsingWebIm) throw t
                clientMessagesUsingWebIm = false
                if (isClientLogin() && !isClientChannel() && desktopCookieOrNull().orEmpty().isBlank()) throw t
            }
        }
        if (isClientChannel()) {
            val cursor = if (page <= 1) {
                clientMessagesNextCursor = "0"
                "0"
            } else {
                clientMessagesNextCursor.takeIf { it.isNotBlank() && it != "0" } ?: return emptyList()
            }
            val root = containerGet(
                "direct_messages/user_list",
                mapOf("count" to "30", "cursor" to cursor),
            )
            val next = root.str("next_cursor")
            clientMessagesNextCursor = if (next == cursor) "0" else next
            val arr = root.optJSONArray("user_list") ?: JSONArray()
            return parseWebImContacts(arr)
        }
        val active = session
        if (active?.loginType == LOGIN_TYPE_CLIENT) {
            return clientMessages(page)
        }
        val root = get(
            Api.url("https://m.weibo.cn/message/msglist", mapOf("page" to page.toString())),
            cookie(),
            force,
        )
        val arr = root.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<MessageItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val gid = chatGidOf(o.str("scheme"))
            out.add(
                MessageItem(
                    id = o.str("id"),
                    text = o.str("text"),
                    createdAt = o.str("created_at"),
                    user = User.from(o.optJSONObject("user")),
                    unread = o.int("unread"),
                    scheme = o.str("scheme"),
                    gid = gid,
                )
            )
        }
        return out
    }

    /**
     * 聊天记录。接口给的是**最新在前**，[ChatPage.messages] 保持这个顺序，
     * 界面用 `reverseLayout = true` 铺，index 0 落在屏幕最下面。
     *
     * 优先走 WebIM 接口获取 `last_read_mid`、群赞、引用、撤回与群提醒等完整字段，
     * 失败时回落客户端容器或 `m.weibo.cn` 接口。
     */
    suspend fun chat(
        uid: String = "",
        gid: String = "",
        maxId: String? = null,
        sinceId: String? = null,
        count: Int = 20,
        force: Boolean = false,
    ): ChatPage {
        val isGroup = gid.isNotBlank()
        if (canTryWebIm()) {
            try {
                return clientChat(uid, gid, maxId, sinceId, count)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if ((t as? ApiException)?.errno == "20003" && !isGroup) throw t
                if (isClientLogin() && !isClientChannel()) throw t
            }
        }
        if (isClientChannel() && !isGroup) {
            val params = LinkedHashMap<String, String?>()
            params["uid"] = uid
            params["count"] = count.toString()
            if (!maxId.isNullOrBlank()) {
                params["max_id"] = maxId.toLongOrNull()?.minus(1)?.toString() ?: maxId
            } else if (!sinceId.isNullOrBlank()) {
                params["since_id"] = sinceId
            }
            val root = containerGet("direct_messages/conversation", params)
            val arr = root.optJSONArray("direct_messages") ?: return ChatPage(emptyList(), emptyMap(), "", 0, hasMore = false)
            return parseWebImChatPage(root, arr, isGroup = false, conversationId = uid, requestedCount = count)
        }
        val active = session
        if (active?.loginType == LOGIN_TYPE_CLIENT) {
            return clientChat(uid, gid, maxId, sinceId, count)
        }
        val params = LinkedHashMap<String, String?>()
        params[if (isGroup) "gid" else "uid"] = if (isGroup) gid else uid
        params["count"] = count.toString()
        params["max_id"] = maxId
        params["since_id"] = sinceId
        if (sinceId != null) params["is_continuous"] = "1"
        val url = Api.url(
            if (isGroup) "https://m.weibo.cn/api/groupchat/list"
            else "https://m.weibo.cn/api/chat/list",
            params,
        )
        val root = get(url, cookie(), force)
        if (root.optInt("ok", 1) == 0) {
            // errno 要带出去：20003 是对方注销，界面据此不再给「重试」。
            throw ApiException(root.str("msg", "聊天记录加载失败"), root.str("errno"))
        }
        val data = root.optJSONObject("data")
            ?: return ChatPage(emptyList(), emptyMap(), "", 0)
        return parseChatPage(data, isGroup)
    }

    /** 发一条纯文字私信/群消息。群聊传 [gid]，一对一传 [uid]，原生引用传 [replyTo]。 */
    suspend fun sendChat(
        uid: String,
        text: String,
        gid: String = "",
        replyTo: String? = null,
    ): ChatMessage? {
        val cleanReplyTo = normalizeWebImRefId(replyTo).ifBlank { null }
        if (canTryWebIm() && (gid.isNotBlank() || cleanReplyTo != null || isClientLogin())) {
            try {
                return clientSendChat(uid, gid, text, cleanReplyTo)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (isClientLogin() && !isClientChannel()) throw t
            }
        }
        if (isClientChannel() && gid.isBlank()) {
            val root = containerPost("direct_messages/create", mapOf("uid" to uid, "text" to text))
            return ChatMessage.fromClient(root)?.let { msg ->
                if (cleanReplyTo != null && msg.quoteId.isBlank()) msg.copy(quoteId = cleanReplyTo) else msg
            }
        }
        if (isClientLogin()) {
            return clientSendChat(uid, gid, text, cleanReplyTo)
        }
        return if (gid.isNotBlank()) {
            sendChatForm(
                "https://m.weibo.cn/api/groupchat/send",
                buildMap {
                    put("gid", gid)
                    put("content", text)
                    if (cleanReplyTo != null) put("source_mid", cleanReplyTo)
                },
            )
        } else {
            sendChatForm(
                "https://m.weibo.cn/api/chat/send",
                buildMap {
                    put("uid", uid)
                    put("content", text)
                    if (cleanReplyTo != null) put("source_msg_id", cleanReplyTo)
                },
            )
        }?.let { msg ->
            if (cleanReplyTo != null && msg.quoteId.isBlank()) msg.copy(quoteId = cleanReplyTo) else msg
        }
    }

    /** 群聊消息点赞 / 取消点赞（WebIM `groupchat/attitude.json`）。 */
    suspend fun setGroupMessageLike(gid: String, mid: String, liked: Boolean) {
        val cleanGid = gid.trim()
        val cleanMid = mid.trim()
        if (cleanGid.isBlank() || cleanMid.isBlank()) throw ApiException("缺少群消息标识")
        val form = linkedMapOf(
            "source" to WEBIM_SOURCE,
            "gid" to cleanGid,
            "mid" to cleanMid,
            "attitude" to "good",
            "type" to if (liked) "1" else "2",
        )
        val root = webImRequest { Api.postWebIm("https://api.weibo.com/webim/groupchat/attitude.json", form, it) }
        if (root.has("result") && !root.bool("result")) {
            throw ApiException("微博未确认点赞状态")
        }
    }

    /** 标记会话已读（WebIM `clear_unread.json` / `set_unread_count.json`）。 */
    suspend fun markConversationRead(uid: String, gid: String = "") {
        val cleanGid = gid.trim()
        val cleanUid = uid.trim()
        val (endpoint, form) = if (cleanGid.isNotBlank()) {
            "https://api.weibo.com/webim/groupchat/clear_unread.json" to linkedMapOf(
                "id" to cleanGid,
                "source" to WEBIM_SOURCE,
            )
        } else if (cleanUid.isNotBlank()) {
            "https://api.weibo.com/webim/2/direct_messages/set_unread_count.json" to linkedMapOf(
                "type" to "2",
                "is_folder" to "1",
                "uid" to cleanUid,
                "source" to WEBIM_SOURCE,
            )
        } else {
            return
        }
        webImRequest { Api.postWebIm(endpoint, form, it) }
    }

    private val webImPicCache = SynchronizedMap<String, String>()

    /** 解析 WebIM 群聊/私信图片 `collection` 里的 `pid` → `sinaimg.cn` 图片 URL。 */
    suspend fun resolveWebImPicUrl(pid: String): String? {
        val clean = pid.trim()
        if (clean.isBlank()) return null
        webImPicCache[clean]?.let { return it.ifBlank { null } }
        if (!canTryWebIm()) return null
        val url = Api.url(
            "https://api.weibo.com/webim/pic_infos.json",
            linkedMapOf(
                "pids" to clean,
                "source" to WEBIM_SOURCE,
            ),
        )
        val root = runCatching { webImRequest { Api.getWebIm(url, it) } }.getOrNull() ?: return null
        val resolved = normalizeSinaPictureUrl(root.str(clean))
        webImPicCache[clean] = resolved
        return resolved.ifBlank { null }
    }

    private var joinedGroupsCache: List<FanGroup>? = null
    private var joinedGroupsAtMs: Long = 0L

    /** 拉取当前账号已加入的全部微博群（优先 WebIM `query_join_groups.json`，客户端容器兜底）。 */
    suspend fun fetchJoinedGroups(force: Boolean = false): List<FanGroup> {
        if (!hasSession()) return emptyList()
        val now = currentTimeMillis()
        if (!force) {
            joinedGroupsCache?.takeIf { now - joinedGroupsAtMs < 20_000L }?.let { return it }
        }
        val parsed = if (canTryWebIm()) {
            runCatching {
                val url = Api.url(
                    "https://api.weibo.com/webim/groupchat/query_join_groups.json",
                    linkedMapOf(
                        "source" to WEBIM_SOURCE,
                        "t" to now.toString(),
                    ),
                )
                val root = webImRequest { Api.getWebIm(url, it) }
                val arr = root.optJSONArray("join_groups") ?: root.optJSONArray("groups") ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        parseFanGroupObject(arr.optJSONObject(i), joinedFallback = true)?.let(::add)
                    }
                }
            }.onFailure { if (it is CancellationException) throw it }.getOrNull()
        } else {
            null
        } ?: if (isClientChannel()) {
            runCatching {
                val root = containerGet("groupchat/query_join_groups")
                val arr = root.optJSONArray("join_groups")
                    ?: root.optJSONArray("groups")
                    ?: root.optJSONArray("list")
                    ?: JSONArray()
                buildList {
                    for (i in 0 until arr.length()) {
                        parseFanGroupObject(arr.optJSONObject(i), joinedFallback = true)?.let(::add)
                    }
                }
            }.onFailure { if (it is CancellationException) throw it }.getOrNull()
        } else {
            null
        } ?: return joinedGroupsCache.orEmpty()
        joinedGroupsCache = parsed
        joinedGroupsAtMs = currentTimeMillis()
        return parsed
    }

    /** 批量校验当前账号是否已加入指定群聊（WebIM `groupchat/is_members.json`）。 */
    suspend fun checkGroupMembership(gids: List<String>): Map<String, Boolean> {
        val clean = gids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (clean.isEmpty() || !canTryWebIm()) return emptyMap()
        val url = Api.url(
            "https://api.weibo.com/webim/groupchat/is_members.json",
            linkedMapOf(
                "gids" to clean.joinToString(","),
                "source" to WEBIM_SOURCE,
                "t" to currentTimeMillis().toString(),
            ),
        )
        val root = runCatching { webImRequest { Api.getWebIm(url, it) } }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull() ?: return emptyMap()
        return buildMap {
            for (gid in clean) {
                val raw = root.opt(gid) ?: continue
                val isIn = when (raw) {
                    is Boolean -> raw
                    is Number -> raw.toInt() != 0
                    is String -> raw == "1" || raw.equals("true", ignoreCase = true)
                    else -> false
                }
                put(gid, isIn)
            }
        }
    }

    /** 查询单个微博群资料（未加群前也能拉取简介、人数、入群校验方式）。 */
    suspend fun fetchFanGroupInfo(gid: String): FanGroup? {
        val cleanGid = gid.trim()
        if (cleanGid.isBlank() || !hasSession()) return null
        val fromWebIm = if (canTryWebIm()) {
            runCatching {
                val url = Api.url(
                    "https://api.weibo.com/webim/query_group.json",
                    linkedMapOf(
                        "id" to cleanGid,
                        "query_affi_friendship" to "1",
                        "source" to WEBIM_SOURCE,
                        "t" to currentTimeMillis().toString(),
                    ),
                )
                val root = webImRequest { Api.getWebIm(url, it) }
                val groupObj = root.optJSONObject("group")
                    ?: root.optJSONObject("data")?.optJSONObject("group")
                    ?: root
                parseFanGroupObject(groupObj)
            }.onFailure { if (it is CancellationException) throw it }.getOrNull()
        } else {
            null
        }
        if (fromWebIm != null) return fromWebIm
        if (!isClientChannel()) return null
        return runCatching {
            val root = containerGet("groupchat/query", mapOf("id" to cleanGid))
            parseFanGroupObject(root.optJSONObject("group") ?: root)
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()
    }

    /**
     * 拉取博主个人主页关联的微博群（真爱粉群 / 粉丝群）：
     * 优先走桌面端 `ajax/profile/sidedetail`（返回 `data.fansgroup.affiliated_groups`），
     * 若未命中再补查客户端资料卡片、移动容器 `230283<uid>` / `100505<uid>` 与关联子容器，
     * 并融合当前账号已加入的群聊状态。
     */
    suspend fun fetchProfileFanGroups(uid: String, force: Boolean = false): List<FanGroup> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank() || !hasSession()) return emptyList()
        val collected = mutableListOf<FanGroup>()
        val subContainerIds = LinkedHashSet<String>()
        val queriedContainers = mutableSetOf(
            "230283${cleanUid}_-_INFO",
            "230283$cleanUid",
            "100505$cleanUid",
        )

        fun collectPayload(root: JSONObject?) {
            if (root == null) return
            collected.addAll(extractFanGroupsFromProfilePayload(root, cleanUid))
            extractFanGroupListContainerIds(root).forEach { cid ->
                if (cid !in queriedContainers && subContainerIds.size < 4) {
                    subContainerIds.add(cid)
                }
            }
        }

        runCatching {
            val sideUrl = Api.url("https://weibo.com/ajax/profile/sidedetail", mapOf("uid" to cleanUid))
            val sideRoot = desktopGetWithFallback(
                url = sideUrl,
                allowVisitorFallback = false,
                treatNonOkAsRetryable = true,
            )
            collectPayload(sideRoot)
        }.onFailure { if (it is CancellationException) throw it }

        if (collected.isEmpty() && isClientChannel()) {
            runCatching {
                collectPayload(containerGet("profile", mapOf("uid" to cleanUid)))
            }.onFailure { if (it is CancellationException) throw it }
        }
        if (collected.isEmpty()) {
            runCatching {
                val infoUrl = Api.url(
                    "https://m.weibo.cn/api/container/getIndex",
                    mapOf("containerid" to "230283${cleanUid}_-_INFO"),
                )
                collectPayload(get(infoUrl, cookie(), force))
            }.onFailure { if (it is CancellationException) throw it }
        }
        if (collected.isEmpty()) {
            runCatching {
                val altUrl = Api.url(
                    "https://m.weibo.cn/api/container/getIndex",
                    mapOf("containerid" to "230283$cleanUid"),
                )
                collectPayload(get(altUrl, cookie(), force))
            }.onFailure { if (it is CancellationException) throw it }
        }
        if (collected.isEmpty()) {
            runCatching {
                val baseUrl = Api.url(
                    "https://m.weibo.cn/api/container/getIndex",
                    mapOf("containerid" to "100505$cleanUid"),
                )
                collectPayload(get(baseUrl, cookie(), force))
            }.onFailure { if (it is CancellationException) throw it }
        }
        if (collected.isEmpty()) {
            for (cid in subContainerIds.take(3)) {
                queriedContainers.add(cid)
                if (isClientChannel()) {
                    runCatching {
                        collectPayload(containerGet("cardlist", mapOf("containerid" to cid)))
                    }.onFailure { if (it is CancellationException) throw it }
                }
                if (collected.isEmpty()) {
                    runCatching {
                        val subUrl = Api.url(
                            "https://m.weibo.cn/api/container/getIndex",
                            mapOf("containerid" to cid),
                        )
                        collectPayload(get(subUrl, cookie(), force))
                    }.onFailure { if (it is CancellationException) throw it }
                }
            }
        }
        runCatching {
            val joined = fetchJoinedGroups(force = force)
            val joinedIds = joined.mapTo(HashSet()) { it.id }
            val matching = joined.filter { g ->
                g.ownerUid == cleanUid || cleanUid in g.affiliationUids
            }
            collected.addAll(matching)
            for (idx in collected.indices) {
                val g = collected[idx]
                if (!g.joined && g.id in joinedIds) {
                    collected[idx] = g.copy(joined = true)
                }
            }
        }.onFailure { if (it is CancellationException) throw it }
        val merged = mergeAndSortFanGroups(collected)
        val unconfirmedIds = merged.filter { !it.joined }.map { it.id }
        if (unconfirmedIds.isEmpty()) return merged
        val memberships = runCatching { checkGroupMembership(unconfirmedIds) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrDefault(emptyMap())
        if (memberships.isEmpty()) return merged
        return mergeAndSortFanGroups(
            merged.map { g -> if (memberships[g.id] == true) g.copy(joined = true) else g },
        )
    }

    /** 加入或申请加入微博群（WebIM `groupchat/apply_join.json`，客户端容器兜底）。 */
    suspend fun joinFanGroup(
        gid: String,
        message: String = "",
        autoFollow: Boolean = true,
        needsApply: Boolean = false,
    ): JoinGroupOutcome {
        val cleanGid = gid.trim()
        if (cleanGid.isBlank()) throw ApiException("缺少群聊标识")
        val cleanMsg = message.trim()
        val form = linkedMapOf(
            "id" to cleanGid,
            "source" to WEBIM_SOURCE,
        )
        if (needsApply || cleanMsg.isNotBlank()) {
            if (cleanMsg.isNotBlank()) form["msg"] = cleanMsg
            form["create_attention"] = if (autoFollow) "1" else "0"
        }
        var webImErr: Throwable? = null
        val root = if (canTryWebIm()) {
            try {
                webImRequest { Api.postWebIm("https://api.weibo.com/webim/groupchat/apply_join.json", form, it) }
            } catch (c: CancellationException) {
                throw c
            } catch (e: Throwable) {
                webImErr = e
                null
            }
        } else {
            null
        } ?: if (isClientChannel() && (webImErr == null || webImErr is ApiHttpException || webImErr.message?.contains("登录") == true)) {
            val clientForm = linkedMapOf("id" to cleanGid)
            if (cleanMsg.isNotBlank()) clientForm["msg"] = cleanMsg
            if (needsApply || cleanMsg.isNotBlank()) {
                clientForm["create_attention"] = if (autoFollow) "1" else "0"
            }
            containerPost("groupchat/apply_join", clientForm)
        } else {
            throw (webImErr ?: ApiException(LOGIN_REQUIRED))
        }
        val errText = root.str("error").trim()
        if (errText.isNotBlank()) throw ApiException(errText, root.str("error_code"))
        val responsePending = joinGroupResponseLooksPending(root)
        var confirmedMember: Boolean? = if (root.bool("is_member", false) || root.int("is_member", 0) == 1) {
            true
        } else {
            null
        }
        // apply_join 返回成功并不代表已直接入群（部分群需管理员审核），先通过成员接口复核再决定是否进群聊。
        if (!responsePending && confirmedMember != true) {
            confirmedMember = runCatching { checkGroupMembership(listOf(cleanGid))[cleanGid] }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            if (confirmedMember == false && !needsApply && cleanMsg.isBlank()) {
                delay(350)
                confirmedMember = runCatching { checkGroupMembership(listOf(cleanGid))[cleanGid] }
                    .onFailure { if (it is CancellationException) throw it }
                    .getOrNull() ?: false
            }
        }
        val outcome = resolveJoinGroupOutcome(
            root = root,
            gid = cleanGid,
            needsApply = needsApply,
            cleanMsg = cleanMsg,
            confirmedMember = confirmedMember,
        )
        if (outcome is JoinGroupOutcome.Joined) {
            joinedGroupsCache = null
            joinedGroupsAtMs = 0L
        }
        return outcome
    }

    /** 拉取 WebIM 群资料、通知设置与全量群成员（含男女分布统计）。 */
    suspend fun fetchGroupDetail(gid: String): GroupDetailInfo {
        val cleanGid = gid.trim()
        if (cleanGid.isBlank()) throw ApiException("缺少群聊标识")
        val url = Api.url(
            "https://api.weibo.com/webim/query_group.json",
            linkedMapOf(
                "id" to cleanGid,
                "source" to WEBIM_SOURCE,
                "is_pc" to "1",
                "query_member" to "1",
                "sort_by_jp" to "1",
                "query_all_member" to "1",
                "query_member_count" to "5000",
                "t" to currentTimeMillis().toString(),
            ),
        )
        val root = webImRequest { Api.getWebIm(url, it) }
        return parseGroupDetailInfo(root, cleanGid, session?.uid.orEmpty())
    }

    /** 更新群通知设置（`0`=全部、`1`=免打扰、或逗号分隔自定义类型 `2,4,5,6`）并重新拉取确认。 */
    suspend fun updateGroupNotificationSetting(gid: String, setting: String): GroupDetailInfo {
        val cleanGid = gid.trim()
        val cleanSetting = setting.trim().ifBlank { "1" }
        if (cleanGid.isBlank()) throw ApiException("缺少群聊标识")
        val form = linkedMapOf(
            "id" to cleanGid,
            "user_custom_msg_setting" to cleanSetting,
            "source" to WEBIM_SOURCE,
        )
        val root = webImRequest { Api.postWebIm("https://api.weibo.com/webim/groupchat/update_user_settings.json", form, it) }
        return fetchGroupDetail(cleanGid)
    }

    /** 查询当前账号在群内的昵称（WebIM `groupchat/query_nick.json`）。 */
    suspend fun fetchGroupMyNickname(gid: String): String {
        val cleanGid = gid.trim()
        if (cleanGid.isBlank() || !canTryWebIm()) return ""
        val url = Api.url(
            "https://api.weibo.com/webim/groupchat/query_nick.json",
            linkedMapOf(
                "id" to cleanGid,
                "source" to WEBIM_SOURCE,
                "t" to currentTimeMillis().toString(),
            ),
        )
        val root = runCatching { webImRequest { Api.getWebIm(url, it) } }.getOrNull() ?: return ""
        return root.str("nick")
            .ifBlank { root.str("group_nick") }
            .ifBlank { root.str("name") }
            .ifBlank { root.optJSONObject("data")?.str("nick").orEmpty() }
            .takeUnless { it == "null" }
            .orEmpty()
            .trim()
    }

    /** 更新当前账号在本群内的昵称（如微博 WebIM 限制访问则返回真实错误）。 */
    suspend fun updateGroupMyNickname(gid: String, nick: String) {
        val cleanGid = gid.trim()
        if (cleanGid.isBlank()) throw ApiException("缺少群聊标识")
        val form = linkedMapOf(
            "id" to cleanGid,
            "nick" to nick.trim(),
            "source" to WEBIM_SOURCE,
        )
        webImRequest { Api.postWebIm("https://api.weibo.com/webim/groupchat/update_nick.json", form, it) }
    }

    /** 发布或更新群公告（群主 / 管理员可用）。 */
    suspend fun updateGroupBulletin(gid: String, content: String): GroupDetailInfo {
        val cleanGid = gid.trim()
        val cleanContent = content.trim()
        if (cleanGid.isBlank()) throw ApiException("缺少群聊标识")
        if (cleanContent.isBlank()) throw ApiException("请输入群公告内容")
        val form = linkedMapOf(
            "id" to cleanGid,
            "content" to cleanContent,
            "source" to WEBIM_SOURCE,
        )
        webImRequest { Api.postWebIm("https://api.weibo.com/webim/groupchat/send_bulletin.json", form, it) }
        return fetchGroupDetail(cleanGid)
    }

    /** 清空群公告（群主 / 管理员可用）。 */
    suspend fun deleteGroupBulletin(gid: String): GroupDetailInfo {
        val cleanGid = gid.trim()
        if (cleanGid.isBlank()) throw ApiException("缺少群聊标识")
        val form = linkedMapOf(
            "id" to cleanGid,
            "source" to WEBIM_SOURCE,
        )
        webImRequest { Api.postWebIm("https://api.weibo.com/webim/groupchat/delete_bulletin.json", form, it) }
        return fetchGroupDetail(cleanGid)
    }

    /** 退出群聊并清理已加入群聊缓存。 */
    suspend fun exitGroup(gid: String) {
        val cleanGid = gid.trim()
        if (cleanGid.isBlank()) throw ApiException("缺少群聊标识")
        val form = linkedMapOf(
            "id" to cleanGid,
            "source" to WEBIM_SOURCE,
        )
        webImRequest { Api.postWebIm("https://api.weibo.com/webim/groupchat/exit.json", form, it) }
        joinedGroupsCache = null
        joinedGroupsAtMs = 0L
        App.notifyMessagesChanged()
    }

    /** 查询单条群聊消息详情（用于补全引用原消息内容）。 */
    suspend fun fetchGroupMessageDetail(gid: String, mid: String): ChatMessage? {
        val cleanGid = gid.trim()
        val cleanMid = normalizeWebImRefId(mid)
        if (cleanGid.isBlank() || cleanMid.isBlank() || !canTryWebIm()) return null
        val url = Api.url(
            "https://api.weibo.com/webim/groupchat/query_message.json",
            linkedMapOf(
                "id" to cleanGid,
                "mid" to cleanMid,
                "source" to WEBIM_SOURCE,
                "t" to currentTimeMillis().toString(),
            ),
        )
        val root = runCatching { webImRequest { Api.getWebIm(url, it) } }.getOrNull() ?: return null
        return ChatMessage.fromClient(root.optJSONObject("message"))
    }

    private suspend fun desktopSuperTopicTab(
        baseId: String,
        tabId: String,
        cursor: String?,
    ): SuperTopicPage {
        val params = LinkedHashMap<String, String?>()
        params["containerid"] = baseId
        params["flowId"] = tabId
        if (cursor?.startsWith("ch:") == true) {
            val extra = runCatching { JSONObject(cursor.removePrefix("ch:")) }.getOrNull()
            extra?.keys()?.forEach { key ->
                val v = extra.opt(key)
                if (v != null && v != JSONObject.NULL) params[key] = v.toString()
            }
        }
        val root = desktopGetWithFallback(
            url = Api.url("https://weibo.com/ajax_proxy/chaohua/page", params),
            referer = "https://weibo.com/p/$baseId",
            allowVisitorFallback = true,
            treatNonOkAsRetryable = true,
            defaultErrorMessage = "超话加载失败",
        )
        val parsed = parseDesktopSuperTopic(root, baseId, tabId)
        return if (tabId.lowercase().endsWith("_-_video") && parsed.items.isNotEmpty()) {
            hydrateSuperTopicVideoItems(parsed)
        } else {
            parsed
        }
    }

    private suspend fun webImRequest(send: suspend (String) -> JSONObject): JSONObject {
        if (session?.let { it.loginType == LOGIN_TYPE_CLIENT && it.gsid.isNotBlank() } == true &&
            (session?.loggedIn != true || !desktopCookieOrNull().orEmpty().contains("SUB="))
        ) {
            ensureClientSession()
        }
        var root = send(desktopCookie())
        if (root.int("error_code") == 21301 && refreshClientSession(force = true)) {
            root = send(desktopCookie())
        }
        val errCode = root.int("error_code", 0)
        val errMsg = root.str("error").trim()
        if (errCode != 0 || errMsg.isNotBlank()) {
            val msg = errMsg.ifBlank { "私信请求失败（$errCode）" }
            throw ApiException(msg, errCode.takeIf { it != 0 }?.toString())
        }
        return root
    }

    private var clientMessagesUsingWebIm: Boolean = false

    private val chatFileMetaCache = SynchronizedMap<String, ChatFileAttachment>()

    /** 查询群文件/私信附件元数据（`upload.api.weibo.com/2/mss/meta_query.json`），兼容 JSON 与 JSONP 响应。 */
    suspend fun fetchChatFileMeta(fid: String): ChatFileAttachment? {
        val cleanFid = fid.trim()
        if (cleanFid.isBlank() || !hasSession()) return null
        chatFileMetaCache[cleanFid]?.let { return it }
        if (session?.let { it.loginType == LOGIN_TYPE_CLIENT && it.gsid.isNotBlank() } == true &&
            (session?.loggedIn != true || !desktopCookieOrNull().orEmpty().contains("SUB="))
        ) {
            ensureClientSession()
        }
        val url = Api.url(
            "https://upload.api.weibo.com/2/mss/meta_query.json",
            linkedMapOf(
                "source" to WEBIM_SOURCE,
                "fid" to cleanFid,
                "replace" to "false",
            ),
        )
        val raw = runCatching { Api.getWebImText(url, desktopCookie()) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull() ?: return null
        val parsed = parseChatFileMetaJson(raw, cleanFid) ?: return null
        chatFileMetaCache[cleanFid] = parsed
        return parsed
    }

    /** 带 WebIM Cookie 流式下载群文件并保存到系统下载目录（Android）或应用 Documents/Downloads（iOS）。 */
    suspend fun downloadChatFile(
        file: ChatFileAttachment,
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): Result<SavedChatFile> {
        val targetUrl = file.downloadUrl.trim().ifBlank {
            if (file.fid.isNotBlank()) "https://upload.api.weibo.com/2/mss/msget?source=$WEBIM_SOURCE&fid=${file.fid.trim()}" else ""
        }
        if (targetUrl.isBlank()) return Result.failure(ApiException("缺少文件下载地址"))
        if (!hasSession()) return Result.failure(ApiException(LOGIN_REQUIRED))
        if (session?.let { it.loginType == LOGIN_TYPE_CLIENT && it.gsid.isNotBlank() } == true &&
            (session?.loggedIn != true || !desktopCookieOrNull().orEmpty().contains("SUB="))
        ) {
            ensureClientSession()
        }
        val headers = buildMap {
            put("User-Agent", Api.DESKTOP_UA)
            put("Referer", "https://api.weibo.com/chat/")
            put("Origin", "https://api.weibo.com")
            val c = desktopCookie()
            if (c.isNotBlank()) put("Cookie", c)
        }
        return saveChatFileToDownloads(
            url = targetUrl,
            headers = headers,
            suggestedFileName = file.name,
            mimeType = file.mimeType,
            onProgress = onProgress,
        )
    }

    private suspend fun clientMessages(page: Int): List<MessageItem> {
        val cursor = if (page <= 1) {
            clientMessagesNextCursor = "0"
            "0"
        } else {
            clientMessagesNextCursor.takeIf { it.isNotBlank() && it != "0" } ?: return emptyList()
        }
        val url = Api.url(
            "https://api.weibo.com/webim/2/direct_messages/contacts.json",
            linkedMapOf(
                "special_source" to "3",
                "add_virtual_user" to "3,4",
                "is_include_group" to "0",
                "need_back" to "0,0",
                "is_include_folder" to "1",
                "count" to "50",
                "cursor" to cursor,
                "source" to WEBIM_SOURCE,
                "t" to currentTimeMillis().toString(),
            ),
        )
        val root = webImRequest { Api.getWebIm(url, it) }
        val next = root.str("next_cursor")
        clientMessagesNextCursor = if (next == cursor) "0" else next
        val arr = root.optJSONArray("contacts") ?: root.optJSONArray("user_list") ?: return emptyList()
        return parseWebImContacts(arr)
    }

    private suspend fun clientChat(
        uid: String,
        gid: String,
        maxId: String?,
        sinceId: String?,
        count: Int,
    ): ChatPage {
        val isGroup = gid.isNotBlank()
        val params = LinkedHashMap<String, String?>()
        params["source"] = WEBIM_SOURCE
        params["count"] = count.toString()
        params["convert_emoji"] = "1"
        params["t"] = currentTimeMillis().toString()
        if (isGroup) {
            params["query_sender"] = "1"
            params["id"] = gid
            params["max_mid"] = if (!maxId.isNullOrBlank()) {
                maxId.toLongOrNull()?.minus(1)?.toString() ?: maxId
            } else {
                "0"
            }
        } else {
            params["uid"] = uid
            params["is_include_group"] = "0"
            params["from_contacts"] = "1"
            if (!maxId.isNullOrBlank()) {
                params["max_id"] = maxId.toLongOrNull()?.minus(1)?.toString() ?: maxId
            } else if (!sinceId.isNullOrBlank()) {
                params["since_id"] = sinceId
            } else {
                params["max_id"] = "0"
            }
        }
        val endpoint = if (isGroup) {
            "https://api.weibo.com/webim/groupchat/query_messages.json"
        } else {
            "https://api.weibo.com/webim/2/direct_messages/conversation.json"
        }
        val root = webImRequest { Api.getWebIm(Api.url(endpoint, params), it) }
        val arr = (if (isGroup) root.optJSONArray("messages") else root.optJSONArray("direct_messages"))
            ?: return ChatPage(emptyList(), emptyMap(), "", 0, hasMore = false)
        return parseWebImChatPage(root, arr, isGroup = isGroup, conversationId = if (isGroup) gid else uid, requestedCount = count)
    }

    private suspend fun clientSendChat(
        uid: String,
        gid: String,
        text: String,
        replyTo: String? = null,
    ): ChatMessage? {
        val isGroup = gid.isNotBlank()
        val form = LinkedHashMap<String, String>()
        form["source"] = WEBIM_SOURCE
        form["is_encoded"] = "0"
        val cleanReplyTo = normalizeWebImRefId(replyTo).ifBlank { null }
        val refJson = JSONObject().apply {
            if (isGroup) put("webchat", 1)
            put("clientid", "")
            if (cleanReplyTo != null) put("source_msg_id", cleanReplyTo)
        }.toString()
        if (isGroup) {
            form["id"] = gid
            form["content"] = text
            form["media_type"] = "0"
            form["return_detail"] = "1"
            form["annotations"] = refJson
            if (cleanReplyTo != null) form["source_mid"] = cleanReplyTo
        } else {
            form["uid"] = uid
            form["text"] = text
            form["decodetime"] = "1"
            form["extensions"] = refJson
            if (cleanReplyTo != null) form["source_msg_id"] = cleanReplyTo
        }
        val endpoint = if (isGroup) {
            "https://api.weibo.com/webim/groupchat/send_message.json"
        } else {
            "https://api.weibo.com/webim/2/direct_messages/new.json"
        }
        val root = webImRequest { Api.postWebIm(endpoint, form, it) }
        return ChatMessage.fromClient(root)?.let { msg ->
            if (cleanReplyTo != null && msg.quoteId.isBlank()) msg.copy(quoteId = cleanReplyTo) else msg
        }
    }

    suspend fun deleteConversation(uid: String, gid: String = "") {
        val targetUid = uid.trim()
        val targetGid = gid.trim()
        val isGroup = targetGid.isNotBlank()
        if (!isGroup && targetUid.isBlank()) throw ApiException("缺少会话标识")

        if (isClientChannel() && !isGroup) {
            var containerError: Throwable? = null
            try {
                val root = containerPost("direct_messages/destroy_batch", form = mapOf("uid" to targetUid))
                ensureDirectMessageDeleteOk(root, "删除私信会话失败")
                App.cache.clear()
                return
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (!shouldFallbackFromContainerDelete(t, ::isAppkeyRejection)) throw t
                containerError = t
            }
            try {
                deleteConversationViaWebIm(targetUid, targetGid)
                App.cache.clear()
                return
            } catch (c: CancellationException) {
                throw c
            } catch (fallbackErr: Throwable) {
                throw preferredDirectMessageDeleteError(
                    primary = containerError,
                    fallback = fallbackErr,
                    isAppkey = ::isAppkeyRejection,
                    defaultMessage = "删除私信会话失败",
                )
            }
        }

        deleteConversationViaWebIm(targetUid, targetGid)
        App.cache.clear()
    }

    suspend fun deleteChatMessage(messageId: String, uid: String = "", gid: String = "") {
        val mid = messageId.trim()
        val targetGid = gid.trim()
        val isGroup = targetGid.isNotBlank()
        if (mid.isBlank()) throw ApiException("缺少私信标识")

        if (isClientChannel() && !isGroup) {
            var containerError: Throwable? = null
            try {
                val root = containerPost("direct_messages/destroy_batch", form = mapOf("ids" to mid))
                ensureDirectMessageDeleteOk(root, "删除私信失败", requireNonEmptyItems = true)
                App.cache.clear()
                return
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (!shouldFallbackFromContainerDelete(t, ::isAppkeyRejection)) throw t
                containerError = t
            }
            try {
                deleteChatMessageViaWebIm(mid, targetGid)
                App.cache.clear()
                return
            } catch (c: CancellationException) {
                throw c
            } catch (fallbackErr: Throwable) {
                throw preferredDirectMessageDeleteError(
                    primary = containerError,
                    fallback = fallbackErr,
                    isAppkey = ::isAppkeyRejection,
                    defaultMessage = "删除私信失败",
                )
            }
        }

        deleteChatMessageViaWebIm(mid, targetGid)
        App.cache.clear()
    }

    private suspend fun deleteConversationViaWebIm(uid: String, gid: String) {
        val (endpoint, form) = buildWebImDeleteConversationRequest(uid = uid, gid = gid)
        val root = webImRequest { Api.postWebIm(endpoint, form, it) }
        if (gid.isBlank() && !root.keys().hasNext()) {
            val (pubEndpoint, pubForm) = buildWebImDeletePublicConversationRequest(uid = uid)
            val pubRoot = webImRequest { Api.postWebIm(pubEndpoint, pubForm, it) }
            ensureDirectMessageDeleteOk(pubRoot, "删除私信会话失败")
            return
        }
        ensureDirectMessageDeleteOk(root, "删除私信会话失败")
    }

    private suspend fun deleteChatMessageViaWebIm(messageId: String, gid: String) {
        val (endpoint, form) = buildWebImDeleteMessageRequest(messageId = messageId, gid = gid)
        val root = webImRequest { Api.postWebIm(endpoint, form, it) }
        ensureDirectMessageDeleteOk(root, "删除私信失败")
    }

    /**
     * 撤回自己发送的消息（双边撤回，服务端限制 3 分钟内）。
     *
     * 走微博官方 WebIM 接口：群聊 `webim/groupchat/recall.json`（`gid` + `mid`），
     * 一对一私信 `webim/2/direct_messages/recall.json`（`id`）。
     */
    suspend fun recallChatMessage(messageId: String, gid: String = ""): String {
        val mid = messageId.trim()
        if (mid.isBlank()) throw ApiException("缺少私信标识")
        val (endpoint, form) = buildWebImRecallMessageRequest(messageId = mid, gid = gid)
        val root = try {
            webImRequest { Api.postWebIm(endpoint, form, it) }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            throw normalizeWebImRecallError(t)
        }
        val recallText = parseWebImRecallResponse(root)
        App.cache.clear()
        return recallText
    }

    /**
     * 发图片私信。
     *
     * 优先走 WebIM（`api.weibo.com/webim/groupchat/send_message.json` 或 `2/direct_messages/new.json`，
     * 参数 `fids` + `media_type=1`）；不可用时回落 H5 `api/chat/send` / `api/groupchat/send`。
     */
    suspend fun sendChatImage(uid: String, fids: String, gid: String = ""): ChatMessage? {
        val cleanFid = fids.trim()
        val fallbackImageUrl = if (cleanFid.isNotBlank()) {
            "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=$cleanFid"
        } else {
            ""
        }
        val fallbackThumbUrl = if (cleanFid.isNotBlank()) {
            "https://upload.api.weibo.com/2/mss/msget_thumbnail?source=209678993&fid=$cleanFid&high=720&width=720"
        } else {
            ""
        }
        fun ensureImageFields(msg: ChatMessage?): ChatMessage? = msg?.let {
            it.copy(
                mediaType = if (it.mediaType == 0) 1 else it.mediaType,
                imageUrl = it.imageUrl.ifBlank { fallbackImageUrl },
                thumbUrl = it.thumbUrl.ifBlank { fallbackThumbUrl.ifBlank { fallbackImageUrl } },
            )
        }
        if (canTryWebIm()) {
            try {
                val isGroup = gid.isNotBlank()
                val form = LinkedHashMap<String, String>()
                form["source"] = WEBIM_SOURCE
                form["is_encoded"] = "0"
                form["fids"] = cleanFid
                form["media_type"] = "1"
                if (isGroup) {
                    form["id"] = gid
                    form["content"] = "分享图片"
                    form["return_detail"] = "1"
                    form["annotations"] = JSONObject().apply {
                        put("webchat", 1)
                        put("clientid", "")
                    }.toString()
                } else {
                    form["uid"] = uid
                    form["text"] = "分享图片"
                    form["decodetime"] = "1"
                    form["extensions"] = JSONObject().apply {
                        put("clientid", "")
                    }.toString()
                }
                val endpoint = if (isGroup) {
                    "https://api.weibo.com/webim/groupchat/send_message.json"
                } else {
                    "https://api.weibo.com/webim/2/direct_messages/new.json"
                }
                val root = webImRequest { Api.postWebIm(endpoint, form, it) }
                return ensureImageFields(ChatMessage.fromClient(root))
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (isClientLogin() && !isClientChannel()) throw t
            }
        }
        val legacy = if (gid.isNotBlank()) {
            sendChatForm(
                "https://m.weibo.cn/api/groupchat/send",
                mapOf("gid" to gid, "content" to "", "media_type" to "1", "fids" to cleanFid),
            )
        } else {
            sendChatForm(
                "https://m.weibo.cn/api/chat/send",
                mapOf("uid" to uid, "content" to "", "media_type" to "1", "fids" to cleanFid),
            )
        }
        return ensureImageFields(legacy)
    }

    /**
     * 发视频私信/群聊：优先按 WebIM 协议发送 `media_type=10`（`分享视频`）；
     * 若上游以业务错误拒绝，自动回落为通用附件 `media_type=5` 携带原文件名。
     */
    suspend fun sendChatVideo(
        uid: String,
        fid: String,
        fileName: String,
        gid: String = "",
    ): ChatMessage? {
        val cleanFid = fid.trim()
        if (cleanFid.isBlank()) throw ApiException("视频上传未返回标识")
        val cleanName = fileName.trim().ifBlank { "video.mp4" }
        val isGroup = gid.isNotBlank()
        val fallbackVideoUrl = "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=$cleanFid"
        fun ensureVideoFields(msg: ChatMessage?): ChatMessage? = msg?.let {
            it.copy(
                mediaType = if (it.mediaType == 0) 10 else it.mediaType,
                videoUrl = it.videoUrl.ifBlank { fallbackVideoUrl },
            )
        }
        val endpoint = if (isGroup) {
            "https://api.weibo.com/webim/groupchat/send_message.json"
        } else {
            "https://api.weibo.com/webim/2/direct_messages/new.json"
        }
        suspend fun sendWithType(mediaType: Int, text: String): ChatMessage? {
            val form = LinkedHashMap<String, String>()
            form["source"] = WEBIM_SOURCE
            form["is_encoded"] = "0"
            form["fids"] = cleanFid
            form["media_type"] = mediaType.toString()
            if (isGroup) {
                form["id"] = gid
                form["content"] = text
                form["return_detail"] = "1"
                form["annotations"] = JSONObject().apply {
                    put("webchat", 1)
                    put("clientid", "")
                }.toString()
            } else {
                form["uid"] = uid
                form["text"] = text
                form["decodetime"] = "1"
                form["extensions"] = JSONObject().apply {
                    put("clientid", "")
                }.toString()
            }
            val root = webImRequest { Api.postWebIm(endpoint, form, it) }
            return ensureVideoFields(ChatMessage.fromClient(root))
        }
        return try {
            sendWithType(mediaType = 10, text = "分享视频")
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            if (isAuthRejection(t)) throw t
            sendWithType(mediaType = 5, text = cleanName)
        }
    }

    private suspend fun sendChatForm(url: String, form: Map<String, String>): ChatMessage? {
        val root = postJson(url, form)
        if (root.optInt("ok", 0) != 1) {
            // 关注门槛这类业务拦截，人话在 extra 里，msg 只有「出错了，未知错误」。
            throw ApiException(
                root.str("extra").ifBlank { root.str("msg", "发送失败") },
                root.str("errno"),
            )
        }
        val data = root.optJSONObject("data")
        val msgObj = data?.optJSONArray("msgs")?.optJSONObject(0) ?: data
        return ChatMessage.from(msgObj)
    }

    /** 上传私信图片，返回 `fids`。优先走 WebIM `uploadx.json`，失败回落 H5 `api/chat/upload`。 */
    suspend fun uploadChatImage(uid: String, uri: PlatformUri, gid: String = ""): String {
        val bytes = PickedMediaRegistry.readBytes(uri) ?: throw ApiException("无法读取图片")
        val mime = PickedMediaRegistry.mimeType(uri) ?: "image/jpeg"
        val pickedName = PickedMediaRegistry.fileName(uri).trim()
        return uploadChatImage(
            uid = uid,
            bytes = bytes,
            mime = mime,
            fileName = pickedName,
            gid = gid,
        )
    }

    /** 上传私信图片字节数据，返回 `fids`。优先走 WebIM `uploadx.json`，失败回落 H5 `api/chat/upload`。 */
    suspend fun uploadChatImage(
        uid: String,
        bytes: ByteArray,
        mime: String = "image/jpeg",
        fileName: String = "",
        gid: String = "",
    ): String {
        if (bytes.isEmpty()) throw ApiException("图片内容为空")
        val cleanMime = mime.substringBefore(';').trim().ifBlank { "image/jpeg" }
        val pickedName = fileName.trim()
        val name = pickedName.takeIf { it.isNotBlank() && '.' in it }
            ?: ("chat." + cleanMime.substringAfterLast('/', "jpg").replace("jpeg", "jpg"))
        if (canTryWebIm()) {
            try {
                val isGroup = gid.isNotBlank()
                val targetId = if (isGroup) gid else uid
                val uploadUrl = "https://api.weibo.com/webim/uploadx.json?source=$WEBIM_SOURCE&${if (isGroup) "gid" else "uid"}=$targetId"
                val root = webImRequest { cookie ->
                    Api.uploadWebIm(
                        url = uploadUrl,
                        cookie = cookie,
                        fileField = "blob",
                        fileName = name,
                        fileBytes = bytes,
                        fileMime = cleanMime,
                    )
                }
                val fid = extractUploadedChatFid(root)
                if (fid.isNotBlank()) return fid
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (isClientLogin() && !isClientChannel()) throw t
            }
        }
        val cookie = loginCookie()
        var st = st()
        var root = uploadChat(uid, gid, bytes, name, cleanMime, cookie, st)
        if (root.optInt("ok", 0) != 1 && isCsrfBody(root)) {
            st = config(force = true).st
            root = uploadChat(uid, gid, bytes, name, cleanMime, cookie, st)
        }
        val fids = root.optJSONObject("data")?.str("fids").orEmpty()
        if (fids.isBlank()) throw ApiException(root.str("msg", "图片上传失败"), root.str("errno"))
        return fids
    }

    /** 上传私信/群聊视频（WebIM `fileplatform/init.json` + `uploadx.json?is_chunk=1` 分片上传）。 */
    suspend fun uploadChatVideo(uid: String, uri: PlatformUri, gid: String = ""): String {
        if (!canTryWebIm()) throw ApiException("当前登录态暂不支持发送视频，请重新登录后再试")
        val bytes = PickedMediaRegistry.readBytes(uri) ?: throw ApiException("无法读取视频")
        if (bytes.isEmpty()) throw ApiException("视频文件为空")
        if (bytes.size.toLong() > MAX_CHAT_VIDEO_BYTES) throw ApiException("视频超过 100 MB 限制")
        val mime = PickedMediaRegistry.mimeType(uri)?.takeIf { it.startsWith("video/") } ?: "video/mp4"
        val rawName = PickedMediaRegistry.fileName(uri).trim().ifBlank { "video.mp4" }
        val fileName = if (rawName.contains('.')) rawName else "$rawName.mp4"
        val isGroup = gid.isNotBlank()
        val targetId = if (isGroup) gid else uid
        val checksum = com.cobo.app.platform.md5Hex(bytes)
        val extProps = JSONObject().apply {
            put("uploadType", if (isGroup) 3 else 1)
            put("recipientId", targetId)
        }.toString()
        val initForm = linkedMapOf(
            "source" to WEBIM_SOURCE,
            "type" to "dm_attachment_default",
            "extprops" to extProps,
            "name" to fileName,
            "length" to bytes.size.toString(),
            "md5" to checksum,
            "check" to checksum,
        )
        val init = webImRequest { Api.postWebIm("https://api.weibo.com/webim/fileplatform/init.json", initForm, it) }
        val fileToken = init.str("fileToken").trim()
        val chunkKb = init.optLong("length", 0L)
        val chunkSize = (chunkKb * 1024L).toInt()
        if (fileToken.isBlank() || chunkSize <= 0) {
            throw ApiException(init.str("error").ifBlank { "初始化视频上传失败" })
        }
        val totalChunks = (bytes.size + chunkSize - 1) / chunkSize
        var lastRoot = init
        val chunkUrl = "https://api.weibo.com/webim/uploadx.json?source=$WEBIM_SOURCE&is_chunk=1"
        for (chunk in 0 until totalChunks) {
            val offset = chunk * chunkSize
            val end = minOf(offset + chunkSize, bytes.size)
            val slice = bytes.copyOfRange(offset, end)
            val fields = linkedMapOf(
                "source" to WEBIM_SOURCE,
                "name" to fileName,
                "chunk" to chunk.toString(),
                "chunks" to totalChunks.toString(),
                "filetoken" to fileToken,
                "startloc" to offset.toString(),
                "selectId" to targetId,
            )
            lastRoot = webImRequest { cookie ->
                Api.uploadWebIm(
                    url = chunkUrl,
                    cookie = cookie,
                    fields = fields,
                    fileField = "file",
                    fileName = fileName,
                    fileBytes = slice,
                    fileMime = mime,
                )
            }
        }
        val fid = extractUploadedChatFid(lastRoot)
        if (fid.isBlank()) throw ApiException(lastRoot.str("error").ifBlank { "视频上传未返回标识" })
        return fid
    }

    private fun extractUploadedChatFid(root: JSONObject): String {
        val raw = root.opt("fid")
        if (raw == null || raw == JSONObject.NULL) return ""
        val value = raw.toString().trim()
        return value.takeIf { it.isNotBlank() && it != "0" } ?: ""
    }

    private suspend fun uploadChat(
        uid: String,
        gid: String,
        bytes: ByteArray,
        name: String,
        mime: String,
        cookie: String,
        st: String,
    ) = Api.upload(
        "https://m.weibo.cn/api/chat/upload",
        bytes,
        name,
        mime,
        cookie,
        st,
        field = "file",
        extra = if (gid.isNotBlank()) mapOf("tochatid" to gid) else mapOf("tuid" to uid),
    )

    suspend fun notifications(tab: NotificationTab, maxId: String? = null): NotificationPage {
        if (tab == NotificationTab.DirectMessage) return NotificationPage(emptyList())
        if (!hasSession()) throw ApiException(LOGIN_REQUIRED, errno = "-100")
        if (tab == NotificationTab.Like) {
            return likeNotifications(maxId)
        }
        if (maxId?.startsWith("dn:") == true) {
            val page = desktopNotifications(tab, maxId.removePrefix("dn:"))
            return page.copy(nextCursor = page.nextCursor?.let { "dn:$it" })
        }
        if (isClientChannel()) {
            val path = when (tab) {
                NotificationTab.AtWeibo -> "statuses/mentions"
                NotificationTab.AtComment -> "comments/mentions"
                NotificationTab.Comment -> "comments/to_me"
                NotificationTab.SentComment -> "comments/by_me"
                NotificationTab.Like -> "like/to_me"
                NotificationTab.DirectMessage -> return NotificationPage(emptyList())
            }
            val params = LinkedHashMap<String, String?>()
            params["count"] = "20"
            if (!maxId.isNullOrBlank() && maxId != "0") params["max_id"] = maxId
            try {
                return parseContainerNotifications(containerGet(path, params), tab)
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e) || !maxId.isNullOrBlank() || !hasDesktopCookie()) {
                    throw e
                }
                val page = desktopNotifications(tab, null)
                return page.copy(nextCursor = page.nextCursor?.let { "dn:$it" })
            }
        }
        return desktopNotifications(tab, maxId)
    }

    private suspend fun desktopNotifications(tab: NotificationTab, maxId: String?): NotificationPage {
        val params = LinkedHashMap<String, String?>()
        if (!maxId.isNullOrBlank() && maxId != "0") params["max_id"] = maxId
        val url = Api.url("https://weibo.com${tab.path}", params)
        val root = desktopGetAuthenticated(url, includeXsrf = true)
        return parseDesktopNotifications(root, tab)
    }

    /**
     * 收到的赞优先走桌面端 `ajax/message/attitudes`：客户端容器 `like/to_me` 只回微博被赞，
     * 会漏掉未读数里已经统计的评论被赞 (C4)。仅在客户端通道首屏桌面请求受阻时回退 `like/to_me`，
     * 并固定同一分页链条不混用游标。
     */
    private suspend fun likeNotifications(maxId: String?): NotificationPage {
        val isFirstPage = maxId.isNullOrBlank() || maxId == "0"
        val activeUid = currentUidOrNull().orEmpty()
        if (isFirstPage) {
            likeTabForceContainerUid = null
        }
        val useContainerFallback = isClientChannel() &&
            !isFirstPage &&
            likeTabForceContainerUid != null &&
            likeTabForceContainerUid == activeUid
        if (!useContainerFallback) {
            val desktopParams = LinkedHashMap<String, String?>()
            if (!isFirstPage) desktopParams["max_id"] = maxId
            val desktopUrl = Api.url("https://weibo.com${NotificationTab.Like.path}", desktopParams)
            try {
                if (desktopXsrf().isNullOrBlank()) {
                    refreshDesktopAuth()
                }
                var root = desktopGetAuthenticated(
                    url = desktopUrl,
                    referer = "https://weibo.com/like/inbox",
                    includeXsrf = true,
                )
                if (root.optInt("ok", 0) != 1 && root.optJSONObject("data") == null) {
                    refreshDesktopAuth()
                    root = desktopGetAuthenticated(
                        url = desktopUrl,
                        referer = "https://weibo.com/like/inbox",
                        includeXsrf = true,
                    )
                }
                return parseDesktopNotifications(root, NotificationTab.Like)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                if (!isClientChannel() || !isFirstPage) {
                    throw t
                }
                likeTabForceContainerUid = activeUid
            }
        }
        val containerParams = LinkedHashMap<String, String?>()
        containerParams["count"] = "20"
        if (!isFirstPage) containerParams["max_id"] = maxId
        return parseContainerNotifications(containerGet("like/to_me", containerParams), NotificationTab.Like)
    }

    suspend fun unreadCount(): UnreadState {
        if (!hasSession()) throw ApiException(LOGIN_REQUIRED, errno = "-100")
        if (isClientChannel()) {
            val params = linkedMapOf<String, String?>(
                "with_comment_attitude" to "1",
                "with_common_cmt" to "1",
            )
            val root = containerGet("remind/unread_count", params)
            val parsed = parseUnreadState(root)
            val p = root.optJSONObject("data") ?: root
            logDebug(
                "CoboUnread",
                "unreadCount[client] all_cmt=${p.opt("all_cmt")} common_cmt=${p.opt("common_cmt")} " +
                    "cmt=${p.opt("cmt")} mention_status=${p.opt("mention_status")} mention_cmt=${p.opt("mention_cmt")} " +
                    "attitude=${p.opt("attitude")} dm_single=${p.opt("dm_single")} dm=${p.opt("dm")} " +
                    "follower=${p.opt("follower")} msgbox=${p.opt("msgbox")} status_home=${p.opt("status_home")} -> parsed=$parsed",
            )
            return parsed
        }
        val uid = currentUidOrNull().orEmpty()
        val url = Api.url(
            "https://rm.api.weibo.com/2/remind/unread_count.json",
            linkedMapOf(
                "source" to WEBIM_SOURCE,
                "uid" to uid.ifBlank { null },
                "with_common_cmt" to "1",
                "with_comment_attitude" to "1",
            ),
        )
        val root = try {
            Api.getDesktop(url, desktopCookieOrNull())
        } catch (e: ApiException) {
            if (isClientLogin() && e.errno == "-100" && refreshClientSession(force = true)) {
                Api.getDesktop(url, desktopCookieOrNull())
            } else {
                throw e
            }
        } catch (e: ApiHttpException) {
            if (isClientLogin() && (e.code == 403 || e.code == 418 || e.code == 432) && refreshClientSession(force = true)) {
                Api.getDesktop(url, desktopCookieOrNull())
            } else {
                throw e
            }
        }
        if (root.has("ok") && root.optInt("ok", 1) != 1) {
            throw ApiException(root.str("msg").ifBlank { "获取未读数失败" })
        }
        if (root.has("error_code") && root.optInt("error_code", 0) != 0) {
            throw ApiException(root.str("error").ifBlank { "获取未读数失败" }, root.str("error_code"))
        }
        val parsed = parseUnreadState(root)
        val p = root.optJSONObject("data") ?: root
        logDebug(
            "CoboUnread",
            "unreadCount[web] all_cmt=${p.opt("all_cmt")} common_cmt=${p.opt("common_cmt")} " +
                "cmt=${p.opt("cmt")} mention_status=${p.opt("mention_status")} mention_cmt=${p.opt("mention_cmt")} " +
                "attitude=${p.opt("attitude")} dm_single=${p.opt("dm_single")} dm=${p.opt("dm")} " +
                "follower=${p.opt("follower")} msgbox=${p.opt("msgbox")} status_home=${p.opt("status_home")} -> parsed=$parsed",
        )
        return parsed
    }

    suspend fun clearUnread(type: String): Boolean {
        if (!hasSession() || type.isBlank()) return false
        if (isClientChannel()) {
            containerPost(
                path = "remind/set_count",
                form = mapOf("type" to type, "value" to "0"),
            )
            return true
        }
        return false
    }

    suspend fun profileFor(cookie: String?, uid: String, force: Boolean = false): User? {
        if (isClientChannel() && (cookie == null || cookie == this.cookie())) {
            runCatching {
                User.from(containerGet("profile", mapOf("uid" to uid)).optJSONObject("userInfo"))
            }.onFailure { if (it is CancellationException) throw it }.getOrNull()?.let { return it }
            runCatching {
                User.from(containerGet("users/show", mapOf("uid" to uid)))
            }.onFailure { if (it is CancellationException) throw it }.getOrNull()?.let { return it }
        }
        if (session?.loginType == LOGIN_TYPE_CLIENT) {
            desktopProfile(uid)?.let { return it }
        }
        val url = Api.url(
            "https://m.weibo.cn/api/container/getIndex",
            mapOf("type" to "uid", "value" to uid),
        )
        fun pick(root: JSONObject): User? =
            User.from(root.optJSONObject("data")?.optJSONObject("userInfo"))

        runCatching { pick(get(url, cookie, force)) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()?.let { return it }

        // 缓存里可能躺着早先的失败响应（`ok:0`、登录墙，或者没有 userInfo 的旧结构），
        // 那样主页会一直显示 0 关注 0 粉丝。命中空壳就强制回源一次，再试 containerid 形式。
        if (!force) {
            runCatching { pick(get(url, cookie, true)) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()?.let { return it }
            val alt = Api.url(
                "https://m.weibo.cn/api/container/getIndex",
                mapOf("containerid" to "100505$uid"),
            )
            runCatching { pick(get(alt, cookie, true)) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()?.let { return it }
        }
        return desktopProfile(uid)
    }

    private suspend fun desktopProfile(uid: String): User? =
        runCatching {
            val info = desktopGetWithFallback(
                url = Api.url("https://weibo.com/ajax/profile/info", mapOf("uid" to uid)),
                allowVisitorFallback = true,
                treatNonOkAsRetryable = true,
            )
            if (info.optInt("ok", 0) != 1) null
            else User.from(info.optJSONObject("data")?.optJSONObject("user"))
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()

    suspend fun profile(uid: String, force: Boolean = false): User? = profileFor(cookie(), uid, force)

    // ---- 主页「更多」菜单：关注分组 / 基本资料 / 拉黑 ----

    /** 桌面端 cookie：`.weibo.com` 自己的 XSRF-TOKEN 要留着，身份字段再从别的域补齐。 */
    private fun desktopCookie(): String {
        val active = session?.takeIf { hasSession() } ?: throw ApiException(LOGIN_REQUIRED)
        val header = CookieVault.desktopAuthHeader(active.cookies, CookieVault.WEIBO_COM)
            .ifBlank { active.cookie }
        if (!header.contains("SUB=")) throw ApiException(LOGIN_REQUIRED)
        return header
    }

    /**
     * 需要登录态的桌面端只读 GET：
     * - 客户端登录（`LOGIN_TYPE_CLIENT`）先确保会话有效；缺 `SUB` 或遇 403/418/432/`ok:-100` 时强制续签并重试一次。
     * - 严格校验 `SUB=`，绝不回落到访客 Cookie，避免私有列表误判为空。
     */
    internal suspend fun desktopGetAuthenticated(
        url: String,
        referer: String = "https://weibo.com/",
        includeXsrf: Boolean = false,
    ): JSONObject {
        if (!hasSession()) throw ApiException(LOGIN_REQUIRED, "-100")
        if (isClientLogin()) {
            val active = session
            if (active != null && (!active.loggedIn || !desktopCookieOrNull().orEmpty().contains("SUB="))) {
                refreshClientSession(force = true)
            } else {
                ensureClientSession()
            }
        }
        suspend fun send(): JSONObject {
            val active = session?.takeIf { hasSession() } ?: throw ApiException(LOGIN_REQUIRED, "-100")
            val header = CookieVault.desktopAuthHeader(active.cookies, CookieVault.WEIBO_COM)
                .ifBlank { active.cookie }
            if (!header.contains("SUB=")) {
                throw ApiException("当前账号没有可用的微博网页登录态", "-100")
            }
            return Api.getDesktop(
                url = url,
                cookie = header,
                referer = referer,
                xsrfToken = if (includeXsrf) desktopXsrf() else null,
            )
        }
        var root = try {
            send()
        } catch (e: ApiHttpException) {
            when {
                isClientLogin() && (e.code == 403 || e.code == 418 || e.code == 432) && refreshClientSession(force = true) -> {
                    if (includeXsrf) refreshDesktopAuth()
                    send()
                }
                includeXsrf && (e.code == 400 || e.code == 403) -> {
                    refreshDesktopAuth()
                    send()
                }
                else -> throw e
            }
        }
        if (root.int("ok", 1) == -100 && isClientLogin() && refreshClientSession(force = true)) {
            if (includeXsrf) refreshDesktopAuth()
            root = send()
        }
        return root
    }

    /**
     * 桌面端只读 GET（支持可选访客回落）：
     * - 优先用当前桌面 Cookie 请求；客户端登录遇 401/403/418/432/`ok:-100` 时续签并重试一次；
     * - 若仍被拒（或公开接口返回非 `ok:1`）且 [allowVisitorFallback] 为 true，再依次尝试现有与新领访客凭证。
     */
    internal suspend fun desktopGetWithFallback(
        url: String,
        referer: String = "https://weibo.com/",
        includeXsrf: Boolean = false,
        allowVisitorFallback: Boolean = false,
        treatNonOkAsRetryable: Boolean = false,
        defaultErrorMessage: String = "加载失败",
    ): JSONObject {
        suspend fun sendWith(authCookie: String, xsrf: String?): JSONObject {
            val root = Api.getDesktop(url = url, cookie = authCookie, referer = referer, xsrfToken = xsrf)
            if (isDeletedStatusJson(root)) return root
            val ok = root.optInt("ok", 1)
            val code = root.optInt("code", 0)
            if (ok == -100 || code == 100003) {
                val msg = root.str("msg").ifBlank { root.str("message", defaultErrorMessage) }
                throw ApiException(msg, if (ok == -100) "-100" else code.toString())
            }
            if (treatNonOkAsRetryable && root.has("ok") && ok != 1) {
                val msg = root.str("msg").ifBlank { root.str("message", defaultErrorMessage) }
                val errno = root.str("errno").ifBlank { ok.toString() }
                throw ApiException(msg, errno)
            }
            return root
        }

        var lastError: Throwable? = null
        val attempts = ArrayList<Pair<String, Throwable>>(4)
        if (isClientLogin()) {
            val active = session
            if (active != null && (!active.loggedIn || !desktopCookieOrNull().orEmpty().contains("SUB="))) {
                refreshClientSession(force = true)
            } else {
                ensureClientSession()
            }
        }
        val desk = if (hasSession()) desktopCookieOrNull()?.takeIf { it.contains("SUB=") } else null
        if (!desk.isNullOrBlank()) {
            if (includeXsrf && desktopXsrf().isNullOrBlank()) {
                refreshDesktopAuth()
            }
            try {
                return sendWith(desktopCookieOrNull() ?: desk, if (includeXsrf) desktopXsrf() else null)
            } catch (e: Throwable) {
                if (e is CancellationException) throw e
                lastError = e
                attempts.add("桌面登录态" to e)
                val retryClient = isClientLogin() && isAuthRejection(e) && refreshClientSession(force = true)
                val retryXsrf = !retryClient && includeXsrf && (e is ApiHttpException && (e.code == 400 || e.code == 403))
                if (retryClient || retryXsrf) {
                    if (includeXsrf) refreshDesktopAuth()
                    try {
                        val refreshed = desktopCookieOrNull()?.takeIf { it.contains("SUB=") } ?: desk
                        return sendWith(refreshed, if (includeXsrf) desktopXsrf() else null)
                    } catch (retryErr: Throwable) {
                        if (retryErr is CancellationException) throw retryErr
                        lastError = retryErr
                        attempts.add((if (retryClient) "续签后重试" else "刷新XSRF重试") to retryErr)
                    }
                }
            }
        }

        val canUseVisitor = allowVisitorFallback && (lastError == null || isAuthRejection(lastError) || treatNonOkAsRetryable)
        if (canUseVisitor) {
            val firstVisitor = runCatching { visitorFor(null) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            if (!firstVisitor.isNullOrBlank() && firstVisitor != desk) {
                try {
                    return sendWith(firstVisitor, null)
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    lastError = e
                    attempts.add("桌面访客" to e)
                }
            }
            val freshVisitor = runCatching { visitorFor(stale = firstVisitor) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            if (!freshVisitor.isNullOrBlank() && freshVisitor != firstVisitor) {
                try {
                    return sendWith(freshVisitor, null)
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    lastError = e
                    attempts.add("新桌面访客" to e)
                }
            }
        }
        val finalErr = lastError ?: ApiException(defaultErrorMessage)
        throw enrichFallbackFailure(finalErr, attempts, loginModeLabel())
    }

    /**
     * 需要登录态的桌面端表单 POST：
     * 复用 [desktopPost] 的 XSRF 自动刷新，并补齐客户端登录（`LOGIN_TYPE_CLIENT`）下的会话续签与重试。
     */
    internal suspend fun desktopPostFormAuthenticated(
        path: String,
        form: Map<String, String>,
        referer: String = "https://weibo.com/",
    ): JSONObject {
        if (!hasSession()) throw ApiException(LOGIN_REQUIRED, "-100")
        if (isClientLogin()) {
            val active = session
            if (active != null && (!active.loggedIn || !desktopCookieOrNull().orEmpty().contains("SUB="))) {
                refreshClientSession(force = true)
            } else {
                ensureClientSession()
            }
        }
        var root = try {
            desktopPost(path, form = form, referer = referer)
        } catch (e: ApiHttpException) {
            val shouldRefreshClient = isClientLogin() && (
                e.code == 403 || e.code == 418 || e.code == 432 ||
                    (e.code == 400 && (e.body.contains("100003") || e.body.contains("-100") || e.body.contains("请先登录")))
                )
            if (shouldRefreshClient && refreshClientSession(force = true)) {
                refreshDesktopAuth()
                desktopPost(path, form = form, referer = referer)
            } else {
                throw e
            }
        }
        if ((root.int("code", 0) == 100003 || root.int("ok", 1) == -100) &&
            isClientLogin() &&
            refreshClientSession(force = true)
        ) {
            refreshDesktopAuth()
            root = desktopPost(path, form = form, referer = referer)
        }
        return root
    }

    private fun desktopXsrf(): String? {
        val active = session ?: return null
        return CookieVault.cookieValue(active.cookies, CookieVault.WEIBO_COM, "XSRF-TOKEN")
            ?: CookieVault.cookieValue(active.cookies, CookieVault.WEIBO_CN, "XSRF-TOKEN")
    }

    /**
     * `.weibo.com` 的 XSRF-TOKEN 过期时，读一次主站配置让服务端重发一份。
     * 这条响应只是用来种 cookie，内容本身不用。
     */
    private suspend fun refreshDesktopAuth() {
        runCatching { Api.getDesktop("https://weibo.com/ajax/config/get_config", desktopCookie()) }
    }

    /**
     * 桌面端写操作。`errno:100006 / 请求非法` 说明 XSRF 过期了，刷新一次再重试；
     * 其余错误原样抛出，别把「没有权限」误当成令牌问题。
     */
    private suspend fun desktopPost(
        path: String,
        form: Map<String, String>? = null,
        json: String? = null,
        referer: String = "https://weibo.com/",
    ): JSONObject {
        if (session?.let { !it.loggedIn && it.loginType == LOGIN_TYPE_CLIENT && it.gsid.isNotBlank() } == true) {
            ensureClientSession()
        }
        val url = "https://weibo.com$path"
        suspend fun send(): JSONObject {
            val cookie = desktopCookie()
            val token = desktopXsrf()
            return if (json != null) {
                Api.postDesktopJson(url, json, cookie, token)
            } else {
                Api.postDesktopForm(url, form.orEmpty(), cookie, token, referer = referer)
            }
        }
        if (desktopXsrf().isNullOrBlank()) {
            refreshDesktopAuth()
        }
        var last: Throwable? = null
        for (attempt in 0..1) {
            if (attempt == 1) refreshDesktopAuth()
            try {
                val root = send()
                if (!isCsrfBody(root) || attempt == 1) return root
            } catch (e: ApiHttpException) {
                if (!e.isCsrfRejection() || attempt == 1) throw e
                last = e
            }
        }
        throw last ?: ApiException("操作失败")
    }

    /**
     * 某个人的关注分组：能勾选的自建分组 + 他当前已在的分组。
     *
     * 分组列表复用首页中间栏那份 `ajax/feed/allGroups`，两处以后看到的是同一批；
     * 已加入的从 `ajax/profile/getGroupList` 取，提交时原样当作 `origin_list_ids`。
     *
     * `getGroupList` 只认「自己关注的人」，没关注时直接 400，网页端也是把这次读取吞掉
     * 当空处理，所以这里同样兜成空列表，别让它把整个菜单点死。
     */
    suspend fun profileGroups(uid: String): ProfileGroupSelection {
        if (guest) throw ApiException(LOGIN_REQUIRED)
        val assigned = runCatching {
            parseGroupIds(
                desktopGetAuthenticated(
                    Api.url("https://weibo.com/ajax/profile/getGroupList", mapOf("uid" to uid)),
                ),
            )
        }.getOrDefault(emptyList())
        val groups = followGroups(force = true).map { group ->
            ProfileGroup(
                gid = group.gid,
                name = group.title,
                joined = group.gid in assigned,
            )
        }
        return ProfileGroupSelection(groups, assigned)
    }

    /**
     * 新建关注分组：网页端 `ajax/profile/createGroup`。
     *
     * `isOpen` 是「公开分组」开关，这里固定建私有分组；建完把分组列表缓存清掉，
     * 下次打开对话框会重新打一遍 `ajax/feed/allGroups` 拿到新的那一项。
     */
    suspend fun createProfileGroup(name: String): ProfileGroup {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw ApiException("分组名称不能为空")
        if (isClientChannel()) {
            val root = containerPost("groups/create", form = mapOf("name" to trimmed, "mode" to "private"))
            cachedFollowGroupsAt = 0L
            return ProfileGroup(
                gid = root.str("idstr").ifBlank { root.str("id") },
                name = root.str("name").ifBlank { trimmed },
            )
        }
        val json = JSONObject()
            .put("name", trimmed)
            .put("isOpen", false)
            .toString()
        val root = desktopWrite("新建分组失败", "/ajax/profile/createGroup", json)
        val data = root.optJSONObject("data")
        if (root.optInt("ok", 0) != 1 || data == null) {
            throw ApiException(root.str("msg").ifBlank { root.str("message", "新建分组失败") })
        }
        cachedFollowGroupsAt = 0L
        return ProfileGroup(
            gid = data.str("idstr").ifBlank { data.str("id") },
            name = data.str("name").ifBlank { trimmed },
        )
    }

    /**
     * 重命名分组：网页端 `ajax/profile/updateGroup`。
     *
     * 官方前端还会带 `isOpen`，但那是「公开分组」开关，带上等于把私有组改成公开，
     * 不带也能改名且服务端保持原样，所以这里只发名字。
     */
    suspend fun renameProfileGroup(gid: String, name: String): ProfileGroup {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw ApiException("分组名称不能为空")
        if (isClientChannel()) {
            val root = containerPost("groups/update", form = mapOf("list_id" to gid, "name" to trimmed))
            cachedFollowGroupsAt = 0L
            return ProfileGroup(gid = gid, name = root.str("name").ifBlank { trimmed })
        }
        val json = JSONObject()
            .put("list_id", gid)
            .put("name", trimmed)
            .toString()
        val root = desktopWrite("重命名分组失败", "/ajax/profile/updateGroup", json)
        if (root.optInt("ok", 0) != 1) {
            throw ApiException(root.str("msg").ifBlank { root.str("message", "重命名分组失败") })
        }
        cachedFollowGroupsAt = 0L
        val saved = root.optJSONObject("data")?.str("name").orEmpty()
        return ProfileGroup(gid = gid, name = saved.ifBlank { trimmed })
    }

    /** 删除分组：网页端 `ajax/profile/destroyGroup`，组里的人会掉回「未分组」。 */
    suspend fun deleteProfileGroup(gid: String) {
        if (gid.isBlank()) throw ApiException("分组不存在")
        if (isClientChannel()) {
            containerPost("!/groups/destroy", form = mapOf("list_id" to gid))
            cachedFollowGroupsAt = 0L
            return
        }
        val json = JSONObject().put("list_id", gid).toString()
        val root = desktopWrite("删除分组失败", "/ajax/profile/destroyGroup", json)
        if (root.optInt("ok", 0) != 1) {
            throw ApiException(root.str("msg").ifBlank { root.str("message", "删除分组失败") })
        }
        cachedFollowGroupsAt = 0L
    }

    /** 调整分组顺序：网页端 `ajax/profile/updateGroupOrder`，`list_ids` 按新顺序逗号拼接。 */
    suspend fun reorderProfileGroups(gids: List<String>) {
        val ids = gids.filter { it.isNotBlank() }
        if (ids.size < 2) return
        val json = JSONObject().put("list_ids", ids.joinToString(",")).toString()
        val root = desktopWrite("调整分组顺序失败", "/ajax/profile/updateGroupOrder", json)
        val applied = root.optJSONObject("data")?.optBoolean("result") ?: (root.optInt("ok", 0) == 1)
        if (!applied) throw ApiException(root.str("msg").ifBlank { "调整分组顺序失败" })
        cachedFollowGroupsAt = 0L
    }

    /**
     * 写操作的统一入口。
     *
     * 网页端被频率限制或参数不合法时只回一段 HTML 的 400，[ApiHttpException] 的 "HTTP 400"
     * 没法直接给用户看，这里换成一句能看懂的提示；其他错误原样往上抛。
     */
    private suspend fun desktopWrite(fallback: String, path: String, json: String): JSONObject =
        try {
            desktopPost(path, json = json)
        } catch (e: ApiHttpException) {
            if (e.code == 400) throw ApiException("$fallback，可能已达上限或操作太频繁，稍后再试") else throw e
        }

    /**
     * 把这个人整体换到 [selected] 这几个分组；[origin] 是打开菜单时读到的原分组。
     *
     * 网页端是「整组替换」：`list_ids` 给最终结果，`origin_list_ids` 告诉服务端要摘掉哪些，
     * 两个都缺一不可（只给 `list_ids` 时旧分组不会被移除）。空选择用 `0` 表示「未分组」。
     * 官方前端还会带一个 `list_name`，但中文名进 JSON 会被网关直接 400，服务端并不依赖它。
     */
    suspend fun setProfileGroups(
        uid: String,
        selected: List<String>,
        origin: List<String>,
        deleted: Set<String> = emptySet(),
    ): Boolean {
        if (isClientChannel()) {
            val (toAdd, toRemove) = diffProfileGroupIds(selected, origin, deleted)
            for (gid in toAdd) {
                val root = containerPost("groups/members_add", form = clientGroupMemberForm(gid, uid))
                if (root.has("result") && !root.optBoolean("result", true)) {
                    throw ApiException(root.str("errmsg").ifBlank { root.str("msg", "加入关注分组失败") })
                }
            }
            for (gid in toRemove) {
                val root = containerPost("groups/members_destroy", form = clientGroupMemberForm(gid, uid))
                if (root.has("result") && !root.optBoolean("result", true)) {
                    throw ApiException(root.str("errmsg").ifBlank { root.str("msg", "移出关注分组失败") })
                }
            }
            return true
        }
        val cleanSelected = selected.filter { it.isNotBlank() && it !in deleted }
        val cleanOrigin = origin.filter { it.isNotBlank() && it !in deleted }
        val json = JSONObject()
            .put("uids", uid)
            .put("list_ids", groupIdsParam(cleanSelected))
            .put("origin_list_ids", groupIdsParam(cleanOrigin))
            .toString()
        val root = desktopWrite("设置分组失败", "/ajax/profile/setGroup", json)
        val applied = root.optJSONObject("data")?.optBoolean("result") ?: false
        if (root.optInt("ok", 0) != 1 || !applied) {
            throw ApiException(root.str("msg").ifBlank { root.str("message", "设置分组失败") })
        }
        return true
    }

    /** 网页版「基本资料」：性别、生日、所在地、注册时间这些 m.weibo.cn 的 userInfo 里没有的字段。 */
    suspend fun profileDetail(uid: String): ProfileDetail {
        val isSelf = uid.isNotBlank() && uid == currentUidOrNull()
        val desktopUrl = Api.url("https://weibo.com/ajax/profile/detail", mapOf("uid" to uid))
        if (isClientChannel()) {
            val desktop = runCatching {
                val root = desktopGetWithFallback(
                    url = desktopUrl,
                    allowVisitorFallback = !isSelf,
                    treatNonOkAsRetryable = true,
                )
                if (root.optInt("ok", 0) == 1) root.optJSONObject("data") else null
            }.onFailure { if (it is CancellationException) throw it }.getOrNull()
            if (desktop != null) return parseProfileDetail(desktop)
            val userInfo = containerGet("profile", mapOf("uid" to uid)).optJSONObject("userInfo")
            return parseProfileDetail(userInfo)
        }
        return try {
            val root = desktopGetWithFallback(
                url = desktopUrl,
                allowVisitorFallback = !isSelf,
                treatNonOkAsRetryable = !isSelf,
            )
            parseProfileDetail(root.optJSONObject("data"))
        } catch (e: Throwable) {
            if (e is CancellationException || !isAuthRejection(e)) throw e
            val mobileRoot = get(
                Api.url("https://m.weibo.cn/api/container/getIndex", mapOf("type" to "uid", "value" to uid)),
                cookie(),
                force = false,
            )
            val userInfo = mobileRoot.optJSONObject("data")?.optJSONObject("userInfo") ?: throw e
            parseProfileDetail(userInfo)
        }
    }

    /**
     * 加入黑名单：网页端 `ajax/statuses/filterUser`。
     * `status/interact/follow` 全填 1，分别对应「不让他看我的微博 / 不让他与我互动 / 不让他关注我」。
     */
    suspend fun blockUser(uid: String): Boolean {
        val numeric = uid.toLongOrNull() ?: throw ApiException("用户不存在")
        if (isClientChannel()) {
            containerPost("blocks/create", form = mapOf("uid" to numeric.toString()))
            withContext(Dispatchers.Main.immediate) {
                recordFollowState(uid, false)
            }
            return true
        }
        val json = JSONObject()
            .put("uid", numeric)
            .put("status", 1)
            .put("interact", 1)
            .put("follow", 1)
            .toString()
        val root = desktopPost("/ajax/statuses/filterUser", json = json)
        if (root.optInt("ok", 0) != 1) {
            throw ApiException(root.str("msg").ifBlank { root.str("message", "拉黑失败") })
        }
        withContext(Dispatchers.Main.immediate) {
            recordFollowState(uid, false)
        }
        return true
    }

    suspend fun ownUid(): String =
        session?.uid?.takeIf { it.isNotBlank() } ?: config().uid

    /**
     * 尝试从网页端资料设置接口读取服务端返回的上次改名时间 / 剩余改名次数等提示字段；
     * 若接口未公开该字段或请求失败则返回 null，由本机记录兜底。
     */
    suspend fun syncServerRenameHint(): Boolean {
        if (guest) return false
        val uid = runCatching { ownUid() }.getOrNull().orEmpty()
        if (uid.isBlank()) return false
        val deskCookie = desktopCookieOrNull() ?: return false
        val data = runCatching {
            val root = Api.getDesktop("https://weibo.com/ajax/setting/getBasicInfo", deskCookie)
            if (root.optInt("ok", 0) == 1) root.optJSONObject("data") else null
        }.getOrNull() ?: return false

        val timeKeys = listOf(
            "screen_name_modify_time",
            "modify_name_time",
            "last_modify_name_time",
            "last_rename_time",
            "nickname_modify_time",
            "name_modify_time",
        )
        for (key in timeKeys) {
            val rawVal = data.opt(key)?.takeIf { it != JSONObject.NULL } ?: continue
            val tsMs = when (rawVal) {
                is Number -> rawVal.toLong().let { if (it in 1L..9_999_999_999L) it * 1000L else it }
                is String -> rawVal.trim().toLongOrNull()?.let { if (it in 1L..9_999_999_999L) it * 1000L else it }
                    ?: runCatching {
                        parseWeiboDateMillis(rawVal.trim())
                    }.getOrNull()
                    ?: runCatching {
                        parseWeiboDateMillis(rawVal.trim() + " 00:00:00")
                    }.getOrNull()
                else -> null
            }
            if (tsMs != null && tsMs > 0L) {
                val current = store.profileRenameRecord(uid)
                if (tsMs > current.lastRenamedAtMs) {
                    store.recordProfileRenamed(uid, tsMs)
                    App.notifyProfileRenameUpdated()
                    return true
                }
            }
        }
        return false
    }

    /**
     * 修改当前账号基础资料（昵称 / 个人简介）。
     * 客户端登录优先走 `users/update`（仅通道/认证类失败且有桌面 Cookie 时回退网页端 `updateProfileBasic`）；
     * 网页 Cookie 登录直接走 `weibo.com/ajax/setting/updateProfileBasic`。
     */
    suspend fun updateProfileBasic(
        screenName: String? = null,
        description: String? = null,
        membership: Membership = Membership.None,
    ): User {
        if (guest) throw ApiException(LOGIN_REQUIRED)
        val trimmedName = screenName?.trim()
        if (screenName != null && trimmedName.isNullOrEmpty()) {
            throw ApiException("昵称不能为空")
        }
        val uid = ownUid()
        val renaming = trimmedName != null
        val form = LinkedHashMap<String, String>()
        if (trimmedName != null) form["screen_name"] = trimmedName
        if (description != null) form["description"] = description.trim()
        if (form.isEmpty()) throw ApiException("没有需要修改的资料")

        suspend fun submitDesktop(previousErr: Throwable? = null): User? {
            val root = try {
                desktopPost("/ajax/setting/updateProfileBasic", form = form)
            } catch (e: ApiHttpException) {
                val msg = resolveProfileUpdateErrorMessage(
                    err = e,
                    renaming = renaming,
                    membership = membership,
                    previousErr = previousErr,
                )
                if (renaming && isProfileRenameLimitFailure(e.code, msg)) {
                    store.recordProfileRenameBlocked(uid, msg)
                    App.notifyProfileRenameUpdated()
                }
                throw ApiException(msg)
            }
            if (root.optInt("ok", 0) != 1) {
                val rawMsg = root.str("msg").ifBlank { root.str("message", previousErr?.message ?: "修改资料失败") }
                if (renaming && isProfileRenameLimitFailure(null, rawMsg)) {
                    store.recordProfileRenameBlocked(uid, rawMsg)
                    App.notifyProfileRenameUpdated()
                }
                throw ApiException(rawMsg)
            }
            return User.from(root.optJSONObject("data")?.optJSONObject("user"))
        }

        var parsedUser: User? = null
        if (isClientChannel()) {
            val clientResp = runCatching {
                withContainerAuth { authUid, gsid, aid, clientFrom ->
                    ContainerApi.updateProfileBasic(
                        uid = authUid,
                        gsid = gsid,
                        aid = aid,
                        screenName = trimmedName,
                        description = description?.trim(),
                        clientFrom = clientFrom,
                    )
                }
            }
            if (clientResp.isSuccess) {
                parsedUser = User.from(clientResp.getOrThrow())
            } else {
                val err = clientResp.exceptionOrNull()
                val isAuthOrChannelErr = err is ApiHttpException ||
                    (err as? ApiException)?.errno in ContainerApi.AUTH_ERRNOS ||
                    err?.message.isNullOrBlank() ||
                    err?.message == "请求失败"
                if (isAuthOrChannelErr && desktopCookieOrNull() != null) {
                    parsedUser = submitDesktop(previousErr = err)
                } else {
                    val msg = resolveProfileUpdateErrorMessage(
                        err = err ?: ApiException("修改资料失败"),
                        renaming = renaming,
                        membership = membership,
                    )
                    if (renaming && isProfileRenameLimitFailure((err as? ApiHttpException)?.code, msg)) {
                        store.recordProfileRenameBlocked(uid, msg)
                        App.notifyProfileRenameUpdated()
                    }
                    throw ApiException(msg, (err as? ApiException)?.errno)
                }
            }
        } else {
            parsedUser = submitDesktop()
        }

        if (renaming) {
            store.recordProfileRenamed(uid)
            App.notifyProfileRenameUpdated()
        }

        val fresh = runCatching { profile(uid, force = true) }.getOrNull()
        val base = fresh ?: parsedUser ?: User(id = uid, name = trimmedName.orEmpty(), avatar = "")
        val merged = base.copy(
            name = trimmedName ?: base.name,
            description = description?.trim() ?: base.description,
        )
        return syncUpdatedProfile(uid, merged)
    }

    /** 上传并更换当前账号头像；非客户端会话或接口受限时抛出异常，由页面提供网页版编辑入口。 */
    suspend fun updateAvatar(
        bytes: ByteArray,
        fileName: String = "avatar.jpg",
        mimeType: String = "image/jpeg",
        cropWidth: Int = 720,
    ): User {
        if (guest) throw ApiException(LOGIN_REQUIRED)
        if (!isClientChannel()) {
            throw ProfileWebFallbackException("当前登录方式暂不支持直接上传头像，请前往微博网页版更换")
        }
        val uid = ownUid()
        val root = withContainerAuth { authUid, gsid, aid, clientFrom ->
            ContainerApi.uploadAvatar(
                uid = authUid,
                gsid = gsid,
                aid = aid,
                bytes = bytes,
                fileName = fileName,
                mimeType = mimeType,
                cropWidth = cropWidth,
                clientFrom = clientFrom,
            )
        }
        val fromResp = User.from(root.optJSONObject("user") ?: root)
        val avatarFromResp = fromResp?.avatar.orEmpty()
            .ifBlank { root.str("avatar_hd") }
            .ifBlank { root.str("avatar_large") }
            .ifBlank { root.str("profile_image_url") }
        val fresh = runCatching { profile(uid, force = true) }.getOrNull()
        val base = fresh ?: fromResp ?: User(id = uid, name = "", avatar = avatarFromResp)
        val merged = if (avatarFromResp.isNotBlank()) base.copy(avatar = avatarFromResp) else base
        return syncUpdatedProfile(uid, merged)
    }

    /** 拉取当前账号全部已上传的主页背景图（含 `pid`），供应用内浏览、排序与删除。 */
    suspend fun myProfileCovers(): List<ContainerApi.ProfileCoverItem> {
        if (guest || !isClientChannel()) return emptyList()
        return withContainerAuth { authUid, gsid, aid, clientFrom ->
            ContainerApi.getCovers(uid = authUid, gsid = gsid, aid = aid, clientFrom = clientFrom)
        }
    }

    /** 按传入的有序 `pid` 列表更新当前账号主页背景图（用于删除单张或调整首图顺序）。 */
    suspend fun setMyProfileCovers(pids: List<String>): Pair<List<ContainerApi.ProfileCoverItem>, User?> {
        if (guest) throw ApiException(LOGIN_REQUIRED)
        if (!isClientChannel()) {
            throw ApiException("当前登录方式暂不支持直接管理背景图，请使用客户端登录")
        }
        val uid = ownUid()
        val updatedItems = withContainerAuth { authUid, gsid, aid, clientFrom ->
            ContainerApi.setPureCovers(uid = authUid, gsid = gsid, aid = aid, pids = pids, clientFrom = clientFrom)
        }
        val fresh = runCatching { profile(uid, force = true) }.getOrNull()
        val synced = fresh?.let { syncUpdatedProfile(uid, it) }
        return updatedItems to synced
    }

    /** 更换当前账号主页背景图；非客户端会话时提示通过网页版修改。 */
    suspend fun updateCover(
        bytes: ByteArray,
        fileName: String = "cover.jpg",
    ): User {
        if (guest) throw ApiException(LOGIN_REQUIRED)
        if (!isClientChannel()) {
            throw ProfileWebFallbackException("当前登录方式暂不支持直接更换背景图，请前往微博网页版修改")
        }
        val uid = ownUid()
        val resp = withContainerAuth { authUid, gsid, aid, clientFrom ->
            ContainerApi.updateCover(
                uid = authUid,
                gsid = gsid,
                aid = aid,
                bytes = bytes,
                fileName = fileName,
                clientFrom = clientFrom,
            )
        }
        val fresh = runCatching { profile(uid, force = true) }.getOrNull()
            ?: User(id = uid, name = "", avatar = "")
        logDebug(
            "CoboCovers",
            "repo.updateCover done freshCovers=${fresh.covers.size} respKeys=${resp.keys().asSequence().take(8).joinToString(",")}",
        )
        return syncUpdatedProfile(uid, fresh)
    }

    private fun syncUpdatedProfile(uid: String, updated: User): User {
        val current = store.accounts().firstOrNull { it.uid == uid }
        if (current != null) {
            store.saveAccount(
                current.copy(
                    name = updated.name.ifBlank { current.name },
                    avatar = updated.avatar.ifBlank { current.avatar },
                ),
            )
        }
        App.notifyProfileUpdated(updated)
        return updated
    }

    internal fun profileSessionDiagnosticSummary(): String =
        "mode=${loginModeLabel()} guest=$guest hasSession=${hasSession()} " +
            "clientCh=${isClientChannel()} hasDeskSub=${hasAuthenticatedDesktopCookie()} " +
            "hasGsid=${!session?.gsid.isNullOrBlank()} clientMobRej=${isClientMobileRejected(session?.cookie)}"

    suspend fun userStatuses(
        uid: String,
        sinceId: String? = null,
        force: Boolean = false,
        feature: Int? = null,
        fallbackBeforeId: String? = null,
        excludeIds: Set<String> = emptySet(),
        onDiag: ((String) -> Unit)? = null,
    ): FeedPage {
        val currentPage = sinceId
            ?.takeIf { it.startsWith("pg:") }
            ?.removePrefix("pg:")
            ?.toIntOrNull()
            ?.coerceAtLeast(1)
            ?: 1
        onDiag?.invoke(
            "userStatuses uid=$uid cursor=${sinceId ?: "<first>"} feature=$feature " +
                "beforeId=${fallbackBeforeId ?: "null"} exclude=${excludeIds.size} ${profileSessionDiagnosticSummary()}",
        )
        fun applyContainerPageFallback(parsed: FeedPage, root: JSONObject?): FeedPage {
            if (parsed.sinceId != null) return parsed
            val fallbackCursor = extractContainerPageFallbackCursor(root, currentPage, parsed.items.isNotEmpty())
            return if (fallbackCursor != null) parsed.copy(sinceId = fallbackCursor) else parsed
        }
        var mobileHitLoginGate = false
        return resolveUserStatusesWithFallback(
            uid = uid,
            sinceId = sinceId,
            isClientChannel = isClientChannel(),
            preferDesktopForClient = session?.loginType == LOGIN_TYPE_CLIENT,
            allowDesktopFallbackOnContinuation = hasAuthenticatedDesktopCookie() || isClientLogin(),
            excludeIds = excludeIds,
            loginMode = loginModeLabel(),
            onDiag = onDiag,
            fetchClient = {
                val params = LinkedHashMap<String, String?>()
                params["containerid"] = "107603$uid"
                params["count"] = "20"
                params["isGetLongText"] = "1"
                if (feature != null) params["feature"] = feature.toString()
                if (sinceId?.startsWith("pg:") == true) {
                    params["page"] = currentPage.toString()
                } else if (!sinceId.isNullOrBlank()) {
                    params["since_id"] = sinceId
                }
                val root = containerGet("profile/statuses", params)
                if (sinceId == null && isMobileLoginGateResponse(root)) {
                    mobileHitLoginGate = true
                }
                applyCachedLongTextCardsRoot(root)
                val cardParsed = applyContainerPageFallback(parseContainerCards(root, preserveAuthorUid = uid), root)
                // C12: 避免空 cards 数组遮蔽 statuses 字段，且跳过 max_id=0 再回落 since_id/next_cursor。
                val parsed = if (cardParsed.items.isNotEmpty() || root.optJSONArray("statuses") == null) {
                    cardParsed
                } else {
                    val arr = root.optJSONArray("statuses")
                    applyCachedLongTextArray(arr)
                    if (arr != null) {
                        val next = listOf(
                            root.str("since_id"),
                            root.str("next_cursor"),
                            root.str("max_id"),
                            root.optJSONObject("cardlistInfo")?.str("since_id").orEmpty(),
                        ).map { it.trim() }
                            .firstOrNull { it.isNotBlank() && it != "0" && !it.equals("null", ignoreCase = true) }
                        applyContainerPageFallback(FeedPage(statusesOf(arr, preserveAuthorUid = uid), next), root)
                    } else {
                        cardParsed
                    }
                }
                onDiag?.invoke(
                    "fetchClient raw=${parsed.items.size} cards=${root.optJSONArray("cards") != null} " +
                        "statuses=${root.optJSONArray("statuses") != null} " +
                        "cardInfoPage=${root.optJSONObject("cardlistInfo")?.int("page", 0) ?: 0} " +
                        "nextSince=${parsed.sinceId ?: "null"} ${summarizeContainerCardSkips(root, preserveAuthorUid = uid)}",
                )
                parsed
            },
            fetchMobile = {
                val extra = LinkedHashMap<String, String>()
                if (feature != null) extra["feature"] = feature.toString()
                if (sinceId?.startsWith("pg:") == true) {
                    extra["page"] = currentPage.toString()
                }
                val cursorArg = if (sinceId?.startsWith("pg:") == true) null else sinceId
                val allowVisitor = !(hasSession() && (hasAuthenticatedDesktopCookie() || isClientLogin()))
                // C12: 已登录态若可切桌面端，禁止移动端静默降级为访客单页预览
                val page = container(
                    cid = "107603$uid",
                    sinceId = cursorArg,
                    extra = extra,
                    force = force,
                    allowClientChannel = false,
                    fallbackPage = currentPage,
                    allowVisitorFallback = allowVisitor,
                    onRawRoot = { root ->
                        if (sinceId == null && isMobileLoginGateResponse(root)) {
                            mobileHitLoginGate = true
                        }
                    },
                )
                onDiag?.invoke(
                    "fetchMobile allowVisitor=$allowVisitor curPage=$currentPage " +
                        "raw=${page.items.size} loginGate=$mobileHitLoginGate nextSince=${page.sinceId ?: "null"}",
                )
                page
            },
            fetchDesktop = {
                if (sinceId == null || sinceId.startsWith("wb:")) {
                    desktopUserStatusesWithVisitorFallback(uid, sinceId, feature, onDiag)
                } else {
                    desktopUserStatusesAfterCutoff(
                        uid = uid,
                        cutoffId = fallbackBeforeId?.toLongOrNull() ?: sinceId.toLongOrNull(),
                        feature = feature,
                        excludeIds = excludeIds,
                        onDiag = onDiag,
                    )
                }
            },
            fetchPublicFallback = if (sinceId == null) {
                {
                    fetchPublicProfileFallback(
                        uid = uid,
                        feature = feature,
                        force = force,
                        loginGateHit = mobileHitLoginGate,
                        hasAccountSession = hasSession(),
                        onDiag = onDiag,
                    )
                }
            } else {
                null
            },
        )
    }

    private suspend fun fetchPublicProfileFallback(
        uid: String,
        feature: Int?,
        force: Boolean,
        loginGateHit: Boolean,
        hasAccountSession: Boolean,
        cookie: String? = this.cookie(),
        onDiag: ((String) -> Unit)? = null,
    ): FeedPage? {
        if (!loginGateHit && hasAccountSession) return null
        val cids = when (feature) {
            2 -> listOf("231002${uid}_-_HOTMBLOG", "230283$uid")
            3 -> listOf("231567$uid")
            else -> listOf("231002${uid}_-_HOTMBLOG", "230283$uid", "231567$uid")
        }
        val pages = coroutineScope {
            cids.map { cid ->
                async {
                    runCatching {
                        container(
                            cid = cid,
                            force = force,
                            cookie = cookie,
                            allowClientChannel = false,
                            allowVisitorFallback = true,
                        )
                    }.onFailure { if (it is CancellationException) throw it }.getOrNull()
                }
            }.awaitAll().filterNotNull()
        }
        val merged = mergePublicProfileFallbackPages(
            uid = uid,
            feature = feature,
            pages = pages,
        )
        onDiag?.invoke(
            "fetchPublicFallback loginGate=$loginGateHit cids=${cids.joinToString(",")} " +
                "pages=${pages.size} merged=${merged.items.size}",
        )
        if (merged.items.isNotEmpty()) return merged
        if (loginGateHit) {
            val msg = if (hasAccountSession) {
                "登录状态受限，暂时无法查看该账号微博，请重试或重新登录"
            } else {
                "当前未登录，该账号需登录后查看微博"
            }
            throw ApiException(msg, "-100")
        }
        return null
    }

    private fun hasAuthenticatedDesktopCookie(): Boolean {
        val active = session ?: return false
        val desk = CookieVault.desktopAuthHeader(active.cookies, CookieVault.WEIBO_COM)
            .ifBlank { active.cookie }
        return desk.contains("SUB=")
    }

    private suspend fun desktopUserStatusesAfterCutoff(
        uid: String,
        cutoffId: Long?,
        feature: Int? = null,
        excludeIds: Set<String> = emptySet(),
        onDiag: ((String) -> Unit)? = null,
    ): FeedPage? {
        if (!hasAuthenticatedDesktopCookie() && !isClientLogin()) {
            onDiag?.invoke("desktopCutoff skipped(noAuthDesktop)")
            return null
        }
        val res = collectDesktopUserStatusesAfterCutoff(
            cutoffId = cutoffId,
            excludeIds = excludeIds,
            maxPages = 15,
            fetchPage = { cursor -> desktopUserStatusesAuthed(uid, cursor, feature, onDiag) },
        )
        onDiag?.invoke("desktopCutoff cutoff=$cutoffId collected=${res?.items?.size ?: 0} nextSince=${res?.sinceId ?: "null"}")
        return res
    }

    private suspend fun desktopUserStatusesAuthed(
        uid: String,
        cursor: String?,
        feature: Int? = null,
        onDiag: ((String) -> Unit)? = null,
    ): FeedPage? {
        if (isClientLogin()) {
            ensureClientSession()
        }
        val primary = desktopCookieOrNull()?.takeIf { session != null && it.contains("SUB=") }
        var lastError: Throwable? = null
        if (!primary.isNullOrBlank()) {
            val authedRes = runCatching { desktopUserStatuses(uid, cursor, primary, feature, onDiag) }
                .onFailure { if (it is CancellationException) throw it }
            authedRes.getOrNull()?.let { return it }
            lastError = authedRes.exceptionOrNull()
            onDiag?.invoke("desktopAuthed primaryFail=${lastError?.let(::compactThrowableSummary)}")
            // C12: 桌面端 400/403 可能因 XSRF 失效，刷新桌面认证后补重试一次。
            if (lastError is ApiHttpException && (lastError.code == 400 || lastError.code == 403)) {
                runCatching { refreshDesktopAuth() }
                    .onFailure { if (it is CancellationException) throw it }
                val xsrfCookie = desktopCookieOrNull()?.takeIf { session != null && it.contains("SUB=") } ?: primary
                val xsrfRes = runCatching { desktopUserStatuses(uid, cursor, xsrfCookie, feature, onDiag) }
                    .onFailure { if (it is CancellationException) throw it }
                xsrfRes.getOrNull()?.let { return it }
                lastError = xsrfRes.exceptionOrNull() ?: lastError
            }
        } else {
            onDiag?.invoke("desktopAuthed missingPrimarySub")
        }
        if (isClientLogin() && refreshClientSession(force = true, bypassCooldown = cursor?.startsWith("wb:") == true)) {
            val refreshed = desktopCookieOrNull()?.takeIf { it.contains("SUB=") }
            if (!refreshed.isNullOrBlank()) {
                val retriedRes = runCatching { desktopUserStatuses(uid, cursor, refreshed, feature, onDiag) }
                    .onFailure { if (it is CancellationException) throw it }
                retriedRes.getOrNull()?.let { return it }
                lastError = retriedRes.exceptionOrNull()
                onDiag?.invoke("desktopAuthed refreshedFail=${lastError?.let(::compactThrowableSummary)}")
            }
        }
        lastError?.let { throw it }
        return null
    }

    private suspend fun desktopUserStatusesWithVisitorFallback(
        uid: String,
        cursor: String?,
        feature: Int? = null,
        onDiag: ((String) -> Unit)? = null,
    ): FeedPage? {
        var authError: Throwable? = null
        try {
            desktopUserStatusesAuthed(uid, cursor, feature, onDiag)?.let { return it }
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            authError = e
        }
        // C12: 已登录态不再降级为桌面访客接口，避免首屏拿到不可续翻的访客 wb: 游标。
        if (session != null) {
            authError?.let { throw it }
            return null
        }
        val visitor = runCatching { visitorFor(null) }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
        if (!visitor.isNullOrBlank()) {
            val guestPage = runCatching { desktopUserStatuses(uid, cursor, visitor, feature, onDiag) }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            if (guestPage != null && guestPage.items.isNotEmpty()) return guestPage
        }
        authError?.let { throw it }
        return null
    }

    private suspend fun desktopUserStatuses(
        uid: String,
        cursor: String?,
        desk: String? = desktopCookieOrNull(),
        feature: Int? = null,
        onDiag: ((String) -> Unit)? = null,
        includeCurrentXsrf: Boolean = true,
    ): FeedPage? {
        if (desk.isNullOrBlank()) return null
        var page = 1
        var since = ""
        if (!cursor.isNullOrBlank()) {
            if (!cursor.startsWith("wb:")) return null
            val rest = cursor.removePrefix("wb:")
            page = rest.substringBefore(':').toIntOrNull()?.coerceAtLeast(1) ?: return null
            since = rest.substringAfter(':', "")
        }
        val params = LinkedHashMap<String, String?>()
        params["uid"] = uid
        params["page"] = page.toString()
        params["feature"] = (feature ?: 0).toString()
        if (since.isNotBlank()) params["since_id"] = since
        val xsrf = if (includeCurrentXsrf && session != null && desk != visitorCookie) desktopXsrf() else null
        val root = Api.getDesktop(
            url = Api.url("https://weibo.com/ajax/statuses/mymblog", params),
            cookie = desk,
            referer = "https://weibo.com/u/$uid",
            xsrfToken = xsrf,
        )
        val ok = root.optInt("ok", 0)
        val code = root.optInt("code", 0)
        if (ok == -100 || code == 100003) {
            val msg = root.str("msg").ifBlank { root.str("message", "桌面端登录态失效") }
            throw ApiException(msg, if (ok == -100) "-100" else code.toString())
        }
        if (ok != 1) {
            val msg = root.str("msg").ifBlank { root.str("message", "加载失败") }
            val errno = root.str("errno").ifBlank { ok.toString() }
            if (msg.contains("登录")) throw ApiException(msg, "-100")
            throw ApiException(msg, errno)
        }
        val data = root.optJSONObject("data") ?: return null
        val list = data.optJSONArray("list") ?: JSONArray()
        val items = statusesOf(list, preserveAuthorUid = uid).distinctBy { it.id }
        val nextSince = data.str("since_id")
            .trim()
            .takeIf { it.isNotBlank() && it != "0" && !it.equals("null", ignoreCase = true) }
        val nextCursor = if (items.isNotEmpty() && nextSince != null) {
            "wb:${page + 1}:$nextSince"
        } else {
            null
        }
        onDiag?.invoke("mymblog page=$page ok=$ok items=${items.size} nextSince=${nextSince ?: "null"}")
        return FeedPage(items, nextCursor)
    }

    /**
     * 主页关键词 / 时间筛选搜索（`https://weibo.com/ajax/statuses/searchProfile`）。
     * - 需要已登录桌面端 `SUB=` Cookie；当会话不可用、首页被拒绝或返回非 `ok == 1` 时返回 `null`，
     *   由调用方回退到常规时间线翻页本地扫描。
     * - 游标一旦进入 `"sp:"` 模式，后续翻页遇到瞬时网络错误会向上抛出，避免静默混用另一套游标。
     */
    internal suspend fun searchUserStatuses(
        uid: String,
        search: ProfileSearchQuery,
        cursor: String? = null,
    ): FeedPage? {
        val parsedCursor = parseSearchProfileCursor(cursor) ?: return null
        if (!hasSession()) return null
        if (isClientLogin()) {
            ensureClientSession()
        }
        if (!hasAuthenticatedDesktopCookie()) return null
        val referer = "https://weibo.com/u/$uid"
        suspend fun fetchOne(reqPage: Int, overrideEndSec: Long?): List<Status>? {
            val url = Api.url(
                "https://weibo.com/ajax/statuses/searchProfile",
                buildSearchProfileParams(uid, search, page = reqPage, overrideEndSec = overrideEndSec),
            )
            val root = try {
                desktopGetAuthenticated(url, referer = referer)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                if (cursor == null) return null else throw e
            } catch (e: ApiHttpException) {
                if (cursor == null) return null else throw e
            }
            if (root.optInt("ok", 0) != 1) return null
            recordProfileAccessWindowFromRoot(uid, root)
            val data = root.optJSONObject("data") ?: return null
            val list = data.optJSONArray("list") ?: JSONArray()
            enrichContainerLongTextArray(list)
            return statusesOf(list, preserveAuthorUid = uid)
        }

        val firstTry = fetchOne(parsedCursor.page, parsedCursor.overrideEndSec) ?: return null
        return resolveSearchProfilePage(
            search = search,
            cursorState = parsedCursor,
            firstTry = firstTry,
            fetchWithShrinkEnd = { shrinkEndSec -> fetchOne(reqPage = 1, overrideEndSec = shrinkEndSec) },
        )
    }

    /**
     * C17 / C22: 从指定年月的月末起通过 `searchProfile` 定位相册或视频条目，返回可续翻的 `"msp:"` 游标；
     * 已访问过的年月优先命中 Repo 级分月缓存（支持跨页面往返瞬时切换），
     * 若当前账号无可用桌面端检索通道则返回 `null`，由调用方回退到顺序分页查找。
     */
    suspend fun jumpUserMediaWallToMonth(
        uid: String,
        isVideo: Boolean,
        year: Int,
        month: Int,
    ): ProfileMediaPage? {
        val clampedMonth = month.coerceIn(1, 12)
        val viewer = mediaCacheViewerKey()
        val exactKey = "$viewer:$uid:$isVideo:$year:$clampedMonth"
        mediaMonthJumpCache[exactKey]?.let { return it }
        val targetYm = MediaWallYearMonth(year, clampedMonth)
        val keyPrefix = "$viewer:$uid:$isVideo:"
        val overlapHit = mediaMonthJumpCache.toMap().entries.firstOrNull { (key, page) ->
            key.startsWith(keyPrefix) &&
                findMediaWallJumpTarget(groupMediaWallItemsByMonth(page.items), targetYm, 0)?.exact == true
        }?.value
        if (overlapHit != null) return overlapHit

        val endMillis = if (clampedMonth == 12) {
            epochMillisOfDate(year + 1, 1, 1)
        } else {
            epochMillisOfDate(year, clampedMonth + 1, 1)
        }
        val fetched = fetchMediaWallViaSearchProfile(uid = uid, isVideo = isVideo, endMillis = endMillis, spCursor = null)
        if (fetched != null && fetched.items.isNotEmpty()) {
            if (mediaMonthJumpCache.size >= 80) {
                mediaMonthJumpCache.toMap().keys.firstOrNull()?.let { mediaMonthJumpCache.remove(it) }
            }
            mediaMonthJumpCache[exactKey] = fetched
        }
        return fetched
    }

    private suspend fun fetchMediaWallViaSearchProfile(
        uid: String,
        isVideo: Boolean,
        endMillis: Long?,
        spCursor: String?,
    ): ProfileMediaPage? {
        val search = ProfileSearchQuery(
            endMillis = endMillis,
            serverFeature = if (isVideo) 3 else 2,
        )
        var cursor = spCursor
        val collected = ArrayList<MediaWallItem>()
        val seenTokens = HashSet<String>()
        var attempts = 0
        while (attempts < 4) {
            attempts++
            val page = searchUserStatuses(uid, search, cursor) ?: return if (collected.isNotEmpty()) {
                ProfileMediaPage(collected, cursor?.let { "msp:${endMillis ?: 0L}:$it" })
            } else {
                null
            }
            val extracted = if (isVideo) {
                extractProfileVideoWallItems(uid, page).first
            } else {
                val filtered = filterUserStatusesPage(uid, page)
                extractMediaWallItems(filtered.items, includeRetweeted = false, filter = MediaWallFilter.Images)
            }
            extracted.forEach { item ->
                if (seenTokens.add(mediaWallDedupToken(item))) collected.add(item)
            }
            cursor = page.sinceId?.takeIf { it.isNotBlank() && it != cursor }
            if (collected.isNotEmpty() || cursor == null) break
        }
        val nextCursor = cursor?.let { "msp:${endMillis ?: 0L}:$it" }
        return ProfileMediaPage(collected, nextCursor)
    }

    private fun monthRangeEndMillis(year: Int, month: Int): Long {
        val clamped = month.coerceIn(1, 12)
        return if (clamped == 12) {
            epochMillisOfDate(year + 1, 1, 1)
        } else {
            epochMillisOfDate(year, clamped + 1, 1)
        }
    }

    /** C22: 同步读取本地已缓存的某账号某页签有数据年份集合（未全部覆盖时返回 null）。 */
    fun cachedPopulatedMediaYears(
        uid: String,
        isVideo: Boolean,
        candidateYears: List<Int>,
        loadedYears: Set<Int>,
    ): Set<Int>? {
        if (uid.isBlank() || candidateYears.isEmpty()) return null
        val viewer = mediaCacheViewerKey()
        val out = HashSet(loadedYears)
        for (y in candidateYears) {
            if (y in loadedYears) continue
            val has = mediaYearHasDataCache["$viewer:$uid:$isVideo:$y"] ?: return null
            if (has) out.add(y)
        }
        return out
    }

    /**
     * C20 / C22: 轻量按年确认目标账号在可访问窗口内真正有图片/视频数据的年份，
     * 逐年写入 Repo 会话缓存（单年最多 1 次轻量请求，已缓存或已在本地列表中出现的年份零请求，切轮滚动不发请求）。
     */
    suspend fun discoverPopulatedMediaYears(
        uid: String,
        isVideo: Boolean,
        candidateYears: List<Int>,
        loadedYearMonths: Set<MediaWallYearMonth>,
        minBound: MediaWallYearMonth,
        maxBound: MediaWallYearMonth,
    ): Set<Int>? {
        if (uid.isBlank()) return null
        val viewer = mediaCacheViewerKey()
        val loadedYears = loadedYearMonths.map { it.year }.toSet()
        loadedYears.forEach { y ->
            mediaYearHasDataCache["$viewer:$uid:$isVideo:$y"] = true
        }
        val scopedCandidates = candidateYears.filter { it in minBound.year..maxBound.year }
        cachedPopulatedMediaYears(uid, isVideo, scopedCandidates, loadedYears)?.let { return it }

        val remaining = scopedCandidates.filter { y ->
            y !in loadedYears && mediaYearHasDataCache["$viewer:$uid:$isVideo:$y"] == null
        }
        if (remaining.isEmpty()) {
            return scopedCandidates.filter {
                it in loadedYears || mediaYearHasDataCache["$viewer:$uid:$isVideo:$it"] == true
            }.toSet()
        }

        if (!hasSession()) return null
        if (isClientLogin()) {
            ensureClientSession()
        }
        if (!hasAuthenticatedDesktopCookie()) return null

        var anyConfirmed = loadedYears.isNotEmpty()
        for ((batchIdx, batch) in remaining.chunked(2).withIndex()) {
            if (batchIdx > 0) kotlinx.coroutines.delay(60)
            val batchResults = coroutineScope {
                batch.map { y ->
                    async {
                        val sMonth = if (y == minBound.year) minBound.month else 1
                        val eMonth = if (y == maxBound.year) maxBound.month else 12
                        val search = ProfileSearchQuery(
                            startMillis = epochMillisOfDate(y, sMonth, 1),
                            endMillis = monthRangeEndMillis(y, eMonth),
                            serverFeature = if (isVideo) 3 else 2,
                        )
                        val page = searchUserStatuses(uid, search, cursor = null)
                        val hasData = if (page == null) {
                            null
                        } else if (isVideo) {
                            extractProfileVideoWallItems(uid, page).first.isNotEmpty()
                        } else {
                            val filtered = filterUserStatusesPage(uid, page)
                            extractMediaWallItems(filtered.items, includeRetweeted = false, filter = MediaWallFilter.Images).isNotEmpty()
                        }
                        y to hasData
                    }
                }.map { it.await() }
            }
            for ((y, hasData) in batchResults) {
                if (hasData != null) {
                    mediaYearHasDataCache["$viewer:$uid:$isVideo:$y"] = hasData
                    if (hasData) anyConfirmed = true
                }
            }
        }
        val collected = scopedCandidates.filter { y ->
            y in loadedYears || mediaYearHasDataCache["$viewer:$uid:$isVideo:$y"] == true
        }.toSet()
        return if (collected.isNotEmpty() || anyConfirmed) collected else null
    }

    /**
     * 个人主页「相册」专用接口：
     * - 优先走官方相册图片墙容器 `107803<uid>_-_photoall`（客户端 `cardlist` / 移动端 `getSecond`，每页 24 张直出，附带原微博与实况图元数据）；
     * - 不可用或无翻页游标时自动补充对比移动端 `getSecond` 与桌面端 `weibo.com/ajax/profile/getImageWall`，避免被单页预览截断。
     */
    suspend fun userAlbumWall(uid: String, cursor: String? = null, force: Boolean = false): ProfileMediaPage {
        suspend fun fetchClientPhotoAll(page: Int, sinceId: String? = null): ProfileMediaPage {
            val params = LinkedHashMap<String, String?>()
            params["containerid"] = "107803${uid}_-_photoall"
            params["count"] = "24"
            if (!sinceId.isNullOrBlank()) {
                params["since_id"] = sinceId
            } else {
                params["page"] = page.toString()
            }
            val root = containerGet("cardlist", params)
            recordProfileAccessWindowFromRoot(uid, root)
            return parseProfilePhotoAllPage(root, currentPage = page, cursorPrefix = "cpa", preserveAuthorUid = uid)
        }

        suspend fun fetchMobilePhotoAll(page: Int, sinceId: String? = null): ProfileMediaPage {
            val params = LinkedHashMap<String, String?>()
            params["containerid"] = "107803${uid}_-_photoall"
            params["count"] = "24"
            if (!sinceId.isNullOrBlank()) {
                params["since_id"] = sinceId
            } else {
                params["page"] = page.toString()
            }
            val url = Api.url("https://m.weibo.cn/api/container/getSecond", params)
            val root = get(url, cookie(), force)
            recordProfileAccessWindowFromRoot(uid, root)
            return parseProfilePhotoAllPage(root, currentPage = page, cursorPrefix = "mpa", preserveAuthorUid = uid)
        }

        suspend fun fetchDesktopImageWall(sinceId: String): ProfileMediaPage {
            val url = Api.url(
                "https://weibo.com/ajax/profile/getImageWall",
                mapOf("uid" to uid, "sinceid" to sinceId.ifBlank { "0" }),
            )
            val root = desktopGetWithFallback(
                url = url,
                allowVisitorFallback = true,
                treatNonOkAsRetryable = true,
            )
            recordProfileAccessWindowFromRoot(uid, root)
            return parseProfileImageWallPage(root)
        }

        if (!cursor.isNullOrBlank()) {
            if (cursor.startsWith("msp:")) {
                val rest = cursor.removePrefix("msp:")
                val endMs = rest.substringBefore(':').toLongOrNull()?.takeIf { it > 0L }
                val spCursor = rest.substringAfter(':', "").takeIf { it.isNotBlank() }
                return fetchMediaWallViaSearchProfile(uid, isVideo = false, endMillis = endMs, spCursor = spCursor)
                    ?: ProfileMediaPage(emptyList(), null)
            }
            return when {
                cursor.startsWith("cpa_s:") -> fetchClientPhotoAll(page = 1, sinceId = cursor.removePrefix("cpa_s:"))
                cursor.startsWith("cpa_p:") -> {
                    val page = cursor.removePrefix("cpa_p:").toIntOrNull()?.coerceAtLeast(1) ?: return ProfileMediaPage(emptyList(), null)
                    fetchClientPhotoAll(page)
                }
                cursor.startsWith("cpa:") -> {
                    val page = cursor.removePrefix("cpa:").toIntOrNull()?.coerceAtLeast(1) ?: return ProfileMediaPage(emptyList(), null)
                    fetchClientPhotoAll(page)
                }
                cursor.startsWith("mpa_s:") -> fetchMobilePhotoAll(page = 1, sinceId = cursor.removePrefix("mpa_s:"))
                cursor.startsWith("mpa_p:") -> {
                    val page = cursor.removePrefix("mpa_p:").toIntOrNull()?.coerceAtLeast(1) ?: return ProfileMediaPage(emptyList(), null)
                    fetchMobilePhotoAll(page)
                }
                cursor.startsWith("mpa:") -> {
                    val page = cursor.removePrefix("mpa:").toIntOrNull()?.coerceAtLeast(1) ?: return ProfileMediaPage(emptyList(), null)
                    fetchMobilePhotoAll(page)
                }
                cursor.startsWith("iw:") -> fetchDesktopImageWall(cursor.removePrefix("iw:"))
                else -> ProfileMediaPage(emptyList(), null)
            }
        }

        var best: ProfileMediaPage? = null
        var lastError: Throwable? = null
        fun consider(candidate: ProfileMediaPage): Boolean {
            if (candidate.items.isNotEmpty() && !candidate.nextCursor.isNullOrBlank()) {
                best = candidate
                return true
            }
            val current = best
            if (current == null || candidate.items.size > current.items.size) {
                best = candidate
            }
            return false
        }

        if (isClientChannel()) {
            runCatching { fetchClientPhotoAll(1) }
                .onSuccess { if (consider(it)) return it }
                .onFailure { lastError = it }
        }
        runCatching { fetchMobilePhotoAll(1) }
            .onSuccess { if (consider(it)) return it }
            .onFailure { lastError = it }
        runCatching { fetchDesktopImageWall("0") }
            .onSuccess { if (consider(it)) return it }
            .onFailure { lastError = it }

        best?.let { return it }
        lastError?.let { throw it }
        return ProfileMediaPage(emptyList(), null)
    }

    /**
     * 个人主页「视频」专用接口：
     * - 不同账号在 `230413<uid>_-_WEIBO_SECOND_PROFILE_WEIBO_VIDEO`、`231567<uid>`、
     *   `mymblog?feature=3` 与 `getWaterFallContent` 下的覆盖范围存在差异（部分大 V 在 230413 仅返回 1–2 条无游标，
     *   而普通/品牌号在 231567 返回 0 条）；首屏按优先级探查并择优选取带分页游标或条数最多的通道，后续翻页锁定该通道。
     */
    suspend fun userVideoWall(uid: String, cursor: String? = null, force: Boolean = false): ProfileMediaPage {
        val secondVideoCid = "230413${uid}_-_WEIBO_SECOND_PROFILE_WEIBO_VIDEO"
        val creatorVideoCid = "231567$uid"

        suspend fun fetchClientVideo(path: String, cid: String, sinceId: String?, prefix: String): ProfileMediaPage {
            val params = LinkedHashMap<String, String?>()
            params["containerid"] = cid
            params["count"] = "20"
            params["isGetLongText"] = "1"
            if (!sinceId.isNullOrBlank()) params["since_id"] = sinceId
            val root = containerGet(path, params)
            recordProfileAccessWindowFromRoot(uid, root)
            enrichContainerLongTextCardsRoot(root)
            val parsed = parseContainerCards(root, preserveAuthorUid = uid)
            val enriched = parsed.copy(items = enrichDowngradedMultiVideoStatuses(parsed.items))
            val (items, rawNext) = extractProfileVideoWallItems(uid, enriched)
            val next = rawNext?.takeIf { it != sinceId }
            return ProfileMediaPage(items, next?.let { "$prefix:$it" })
        }

        suspend fun fetchDesktopVideoMymblog(page: Int, since: String): ProfileMediaPage? {
            if (!hasDesktopCookie() && !isClientLogin() && uid == currentUidOrNull()) return null
            val params = LinkedHashMap<String, String?>()
            params["uid"] = uid
            params["page"] = page.toString()
            params["feature"] = "3"
            if (since.isNotBlank()) params["since_id"] = since
            val root = desktopGetWithFallback(
                url = Api.url("https://weibo.com/ajax/statuses/mymblog", params),
                referer = "https://weibo.com/u/$uid",
                allowVisitorFallback = uid != currentUidOrNull(),
                treatNonOkAsRetryable = uid != currentUidOrNull(),
                defaultErrorMessage = "主页视频加载失败",
            )
            if (root.optInt("ok", 0) != 1) return null
            recordProfileAccessWindowFromRoot(uid, root)
            val data = root.optJSONObject("data") ?: return null
            val raw = statusesOf(data.optJSONArray("list") ?: JSONArray(), preserveAuthorUid = uid)
            val nextSince = data.str("since_id")
            val nextRaw = if (raw.isNotEmpty() && nextSince.isNotBlank() && nextSince != "0" && nextSince != since) {
                "${page + 1}:$nextSince"
            } else {
                null
            }
            val (items, next) = extractProfileVideoWallItems(uid, FeedPage(raw, nextRaw))
            return ProfileMediaPage(items, next?.let { "wbv:$it" })
        }

        suspend fun fetchMobileVideo(cid: String, sinceId: String?, prefix: String, pageType: String? = null): ProfileMediaPage {
            val params = LinkedHashMap<String, String?>()
            params["containerid"] = cid
            if (!pageType.isNullOrBlank()) params["page_type"] = pageType
            if (!sinceId.isNullOrBlank()) params["since_id"] = sinceId
            val root = get(Api.url("https://m.weibo.cn/api/container/getIndex", params), cookie(), force)
            if (root.optInt("ok", 1) == -100) {
                if (guest) return ProfileMediaPage(emptyList(), null)
                throw ApiException(root.str("msg", LOGIN_REQUIRED), "-100")
            }
            recordProfileAccessWindowFromRoot(uid, root)
            val (items, rawNext) = extractProfileVideoWallItems(uid, parseCards(root, preserveAuthorUid = uid))
            val next = rawNext?.takeIf { it != sinceId }
            return ProfileMediaPage(items, next?.let { "$prefix:$it" })
        }

        suspend fun fetchWaterFall(wfCursor: String): ProfileMediaPage {
            val url = Api.url(
                "https://weibo.com/ajax/profile/getWaterFallContent",
                mapOf("uid" to uid, "cursor" to wfCursor.ifBlank { "0" }),
            )
            val root = desktopGetWithFallback(
                url = url,
                allowVisitorFallback = true,
                treatNonOkAsRetryable = true,
            )
            if (root.optInt("ok", 0) != 1) return ProfileMediaPage(emptyList(), null)
            recordProfileAccessWindowFromRoot(uid, root)
            val data = root.optJSONObject("data") ?: return ProfileMediaPage(emptyList(), null)
            val raw = statusesOf(data.optJSONArray("list") ?: JSONArray(), preserveAuthorUid = uid)
            val nextRaw = data.str("next_cursor").takeIf { it.isNotBlank() && it != "-1" && it != "0" && it != wfCursor }
            val (items, next) = extractProfileVideoWallItems(uid, FeedPage(raw, nextRaw))
            return ProfileMediaPage(items, next?.let { "wf:$it" })
        }

        if (!cursor.isNullOrBlank()) {
            if (cursor.startsWith("msp:")) {
                val rest = cursor.removePrefix("msp:")
                val endMs = rest.substringBefore(':').toLongOrNull()?.takeIf { it > 0L }
                val spCursor = rest.substringAfter(':', "").takeIf { it.isNotBlank() }
                return fetchMediaWallViaSearchProfile(uid, isVideo = true, endMillis = endMs, spCursor = spCursor)
                    ?: ProfileMediaPage(emptyList(), null)
            }
            return when {
                cursor.startsWith("vt:") -> fetchClientVideo("profile/statuses/tab", secondVideoCid, cursor.removePrefix("vt:"), "vt")
                cursor.startsWith("vp:") -> fetchClientVideo("profile/statuses", secondVideoCid, cursor.removePrefix("vp:"), "vp")
                cursor.startsWith("vc:") -> fetchClientVideo("cardlist", creatorVideoCid, cursor.removePrefix("vc:"), "vc")
                cursor.startsWith("wbv:") -> {
                    val rest = cursor.removePrefix("wbv:")
                    val page = rest.substringBefore(':').toIntOrNull()?.coerceAtLeast(1) ?: return ProfileMediaPage(emptyList(), null)
                    val since = rest.substringAfter(':', "")
                    fetchDesktopVideoMymblog(page, since) ?: ProfileMediaPage(emptyList(), null)
                }
                cursor.startsWith("mv:") -> fetchMobileVideo(secondVideoCid, cursor.removePrefix("mv:"), "mv", pageType = "03")
                cursor.startsWith("m23:") -> fetchMobileVideo(creatorVideoCid, cursor.removePrefix("m23:"), "m23")
                cursor.startsWith("wf:") -> fetchWaterFall(cursor.removePrefix("wf:"))
                else -> ProfileMediaPage(emptyList(), null)
            }
        }

        var best: ProfileMediaPage? = null
        var lastError: Throwable? = null
        fun isBetter(candidate: ProfileMediaPage, current: ProfileMediaPage?): Boolean {
            if (current == null) return true
            val candPaginated = candidate.items.isNotEmpty() && !candidate.nextCursor.isNullOrBlank()
            val currPaginated = current.items.isNotEmpty() && !current.nextCursor.isNullOrBlank()
            if (candPaginated != currPaginated) return candPaginated
            return candidate.items.size > current.items.size
        }
        fun consider(candidate: ProfileMediaPage): Boolean {
            if (isBetter(candidate, best)) best = candidate
            return candidate.items.size >= 3 && !candidate.nextCursor.isNullOrBlank()
        }

        if (isClientChannel()) {
            runCatching { fetchClientVideo("profile/statuses/tab", secondVideoCid, null, "vt") }
                .onSuccess { if (consider(it)) return it }
                .onFailure { lastError = it }
            runCatching { fetchClientVideo("profile/statuses", secondVideoCid, null, "vp") }
                .onSuccess { if (consider(it)) return it }
                .onFailure { lastError = it }
            runCatching { fetchClientVideo("cardlist", creatorVideoCid, null, "vc") }
                .onSuccess { if (consider(it)) return it }
                .onFailure { lastError = it }
        }
        if (desktopCookieOrNull() != null) {
            runCatching { fetchDesktopVideoMymblog(1, "") }
                .onSuccess { if (it != null && consider(it)) return it }
                .onFailure { lastError = it }
        }
        runCatching { fetchMobileVideo(secondVideoCid, null, "mv", pageType = "03") }
            .onSuccess { if (consider(it)) return it }
            .onFailure { lastError = it }
        runCatching { fetchWaterFall("0") }
            .onSuccess { if (consider(it)) return it }
            .onFailure { lastError = it }
        runCatching { fetchMobileVideo(creatorVideoCid, null, "m23") }
            .onSuccess { if (consider(it)) return it }
            .onFailure { lastError = it }

        best?.let { return it }
        lastError?.let { throw it }
        return ProfileMediaPage(emptyList(), null)
    }

    /**
     * 关注 / 粉丝列表：客户端通道走 `friendships/friends|followers`，桌面端走 `ajax/friendships/friends`，
     * 移动端走 `selffollowed`/`selffans` 或 `231051`；遇风控拦截（如 HTTP 432）时在三通道间自动回落。
     */
    suspend fun relations(
        uid: String,
        kind: RelationKind,
        page: Int,
        force: Boolean = false,
    ): List<User> {
        val current = page.coerceAtLeast(1)
        val selfUid = currentUidOrNull() ?: runCatching { ownUid() }.getOrNull()
        val own = uid.isNotBlank() && uid == selfUid
        return resolveRelationsWithFallback(
            isClientChannel = isClientChannel(),
            loginMode = loginModeLabel(),
            fetchClient = {
                val cacheKey = "$uid:${kind.name}"
                val cursor = if (current == 1) "0" else relationCursors["$cacheKey:$current"] ?: return@resolveRelationsWithFallback emptyList()
                if (current > 1 && cursor == "0") return@resolveRelationsWithFallback emptyList()
                val path = if (kind == RelationKind.Following) "friendships/friends" else "friendships/followers"
                val root = containerGet(
                    path,
                    mapOf("uid" to uid, "count" to RELATION_PAGE_SIZE.toString(), "cursor" to cursor),
                )
                val nextCursor = root.str("next_cursor").ifBlank { "0" }
                relationCursors["$cacheKey:${current + 1}"] = nextCursor
                val arr = root.optJSONArray("users") ?: return@resolveRelationsWithFallback emptyList()
                buildList(arr.length()) {
                    for (i in 0 until arr.length()) {
                        User.from(arr.optJSONObject(i))?.let(::add)
                    }
                }
            },
            fetchDesktop = if (hasDesktopCookie() || isClientLogin() || !own) {
                { desktopRelations(uid, kind, current, allowVisitorFallback = !own) }
            } else {
                null
            },
            fetchMobile = {
                val cid = when (kind) {
                    RelationKind.Following ->
                        if (own) "231093_-_selffollowed" else "231051_-_followers_-_$uid"
                    RelationKind.Followers ->
                        if (own) "231016_-_selffans" else "231051_-_fans_-_$uid"
                }
                val params = LinkedHashMap<String, String?>()
                params["containerid"] = cid
                when (kind) {
                    RelationKind.Following -> params["page"] = current.toString()
                    RelationKind.Followers -> params["since_id"] = ((current - 1) * RELATION_PAGE_SIZE).toString()
                }
                val root = get(Api.url("https://m.weibo.cn/api/container/getIndex", params), cookie(), force)
                if (root.optInt("ok", 1) == -100) {
                    throw ApiException(root.str("msg").ifBlank { GUEST_BLOCKED }, "-100")
                }
                parseRelationUsers(root)
            },
        )
    }

    private suspend fun desktopRelations(
        uid: String,
        kind: RelationKind,
        page: Int,
        allowVisitorFallback: Boolean,
    ): List<User> {
        val params = LinkedHashMap<String, String?>()
        params["uid"] = uid
        params["page"] = page.toString()
        if (kind == RelationKind.Followers) {
            params["relate"] = "fans"
            params["type"] = "all"
            params["newFollowerCount"] = "0"
        }
        val root = desktopGetWithFallback(
            url = Api.url("https://weibo.com/ajax/friendships/friends", params),
            referer = "https://weibo.com/u/follow/${if (kind == RelationKind.Followers) "fans/" else ""}$uid",
            allowVisitorFallback = allowVisitorFallback,
            treatNonOkAsRetryable = allowVisitorFallback,
            defaultErrorMessage = "关系列表加载失败",
        )
        return parseDesktopRelations(root)
    }

    suspend fun favorites(cursor: String? = null, force: Boolean = false): FeedPage =
        FeedPage(store.favorites(), null)

    private suspend fun desktopCloudFavorites(uid: String, page: Int): FeedPage {
        val root = desktopGetAuthenticated(
            Api.url(
                "https://weibo.com/ajax/favorites/all_fav",
                mapOf(
                    "uid" to uid,
                    "page" to page.toString(),
                    "count" to "20",
                    "with_total" to "true",
                ),
            ),
        )
        val parsed = parseCloudFavoritesPayload(root, page)
        // 锁定桌面端续翻游标，避免切回客户端通道后因每页条数不同造成漏页或重复。
        return parsed.copy(sinceId = parsed.sinceId?.let { "fd:$it" })
    }

    /** 账号云端收藏：客户端通道走 `2/favorites`，网页登录及兜底统一走桌面端 `ajax/favorites/all_fav`。 */
    suspend fun cloudFavorites(
        cursor: String? = null,
        force: Boolean = false,
        onDiag: ((String) -> Unit)? = null,
    ): FeedPage {
        if (!hasSession()) throw ApiException(LOGIN_REQUIRED, errno = "-100")
        fun emitDiag(message: String) {
            logDebug("CoboFavoritesDiag", message)
            onDiag?.invoke(message)
        }
        val useDesktopOnly = cursor?.startsWith("fd:") == true
        val page = cursor?.removePrefix("fd:")?.removePrefix("pg:")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        if (useDesktopOnly) {
            return desktopCloudFavorites(ownUid(), page)
        }
        if (isClientChannel()) {
            try {
                val root = containerGet(
                    "favorites",
                    mapOf("page" to page.toString(), "count" to "20", "isGetLongText" to "1"),
                )
                val payload = root.optJSONObject("data") ?: root
                val favs = payload.optJSONArray("favorites")
                if (favs != null) {
                    val list = ArrayList<JSONObject>(favs.length())
                    for (i in 0 until favs.length()) {
                        val entry = favs.optJSONObject(i) ?: continue
                        (entry.optJSONObject("status") ?: entry).let(list::add)
                    }
                    collectMissingLongTextCandidates(list)
                } else {
                    applyCachedLongTextArray(
                        payload.optJSONArray("status")
                            ?: payload.optJSONArray("statuses")
                            ?: payload.optJSONArray("list"),
                    )
                }
                val parsed = parseCloudFavoritesPayload(root, page)
                val shouldCheckDesktop = hasDesktopCookie() && (
                    (page == 1 && (parsed.items.isEmpty() || parsed.sinceId == null)) ||
                        (page > 1 && parsed.items.isEmpty() && parsed.sinceId == null) ||
                        parsed.partialReason != null
                    )
                if (shouldCheckDesktop) {
                    emitDiag("cloudFavorites p$page client incomplete items=${parsed.items.size} nextSince=${parsed.sinceId ?: "null"}")
                    val desktopFallback = runCatching { desktopCloudFavorites(ownUid(), page) }
                        .onFailure {
                            if (it is CancellationException) throw it
                            emitDiag("cloudFavorites p$page client->desktop err=${compactThrowableSummary(it)}")
                        }
                        .getOrNull()
                    if (desktopFallback != null && shouldPreferDesktopFallbackPage(parsed, desktopFallback)) {
                        emitDiag("cloudFavorites p$page client->desktop used items=${desktopFallback.items.size} nextSince=${desktopFallback.sinceId ?: "null"}")
                        return desktopFallback
                    }
                }
                return parsed
            } catch (e: Throwable) {
                if (e is CancellationException || !hasDesktopCookie() || !shouldFallbackFavoriteToDesktop(e)) {
                    throw e
                }
                emitDiag("cloudFavorites p$page client->desktop err=${compactThrowableSummary(e)}")
                return try {
                    desktopCloudFavorites(ownUid(), page)
                } catch (deskErr: Throwable) {
                    if (deskErr is CancellationException) throw deskErr
                    emitDiag("cloudFavorites p$page desktop err=${compactThrowableSummary(deskErr)}")
                    throw enrichFallbackFailure(
                        e,
                        listOf("客户端" to e, "桌面端" to deskErr),
                        loginModeLabel(),
                    )
                }
            }
        }
        val uid = ownUid()
        if (hasDesktopCookie()) {
            return desktopCloudFavorites(uid, page)
        }
        val extra = if (cursor?.startsWith("pg:") == true) mapOf("page" to page.toString()) else emptyMap()
        val cursorArg = if (cursor?.startsWith("pg:") == true) null else cursor
        val fallback = container("230267", cursorArg, extra = extra, force = force, fallbackPage = page)
        return fallback.copy(
            items = fallback.items.map { if (it.favorited) it else it.copy(favorited = true) },
        )
    }

    /**
     * 我赞过的 / 他的赞微博列表：
     * 客户端通道优先走 `profile/statuses`，非客户端通道优先走桌面端 `ajax/statuses/mylike`；
     * 任一通道被风控拦截（如 HTTP 432）时自动在客户端、桌面端与移动端间回落，并锁定 `ml:` 桌面分页游标。
     */
    suspend fun likedStatuses(
        uid: String,
        cursor: String? = null,
        force: Boolean = false,
        onDiag: ((String) -> Unit)? = null,
    ): FeedPage {
        if (!hasSession()) throw ApiException(LOGIN_REQUIRED, errno = "-100")
        val emitDiag: (String) -> Unit = { message ->
            logDebug("CoboLikeDiag", message)
            onDiag?.invoke(message)
        }
        val isSelf = uid.isNotBlank() && uid == currentUidOrNull()
        val canDesktop = hasDesktopCookie() || isClientLogin() || !isSelf
        val currentPage = likedCursorPage(cursor)?.coerceAtLeast(1) ?: 1
        val rawSinceId = likedCursorRawSinceId(cursor)
        val pageBased = cursor?.startsWith("pg:") == true
        fun applyLikePageFallback(
            parsed: FeedPage,
            root: JSONObject?,
            hasItems: Boolean = parsed.items.isNotEmpty(),
        ): FeedPage {
            if (parsed.sinceId != null) return parsed
            val nextCursor = extractContainerPageFallbackCursor(root, currentPage, hasItems)
            return if (nextCursor != null) parsed.copy(sinceId = nextCursor) else parsed
        }
        fun finalizeContainerPage(parsed: FeedPage, root: JSONObject?, hasItems: Boolean = parsed.items.isNotEmpty()): FeedPage {
            val withCursor = applyLikePageFallback(parsed, root, hasItems)
            val wrapped = withCursor.sinceId?.let { encodeLikedSinceCursor(currentPage + 1, it) }
            val partial = withCursor.partialReason ?: if (
                wrapped == null && containerDeclaresMorePages(root, currentPage) == true
            ) {
                PARTIAL_CONTENT_REASON
            } else {
                null
            }
            return withCursor.copy(sinceId = wrapped, partialReason = partial)
        }
        return resolveLikedStatusesWithFallback(
            cursor = cursor,
            isClientChannel = isClientChannel(),
            loginMode = loginModeLabel(),
            onDiag = emitDiag,
            fetchClient = {
                val cid = runCatching {
                    extractLikeTabContainerId(containerGet("profile", mapOf("uid" to uid)))
                }.onFailure { if (it is CancellationException) throw it }
                    .getOrNull() ?: "230869${uid}_-_mix"
                val params = LinkedHashMap<String, String?>()
                params["containerid"] = cid
                params["count"] = "20"
                params["isGetLongText"] = "1"
                if (pageBased) {
                    params["page"] = currentPage.toString()
                } else if (!rawSinceId.isNullOrBlank()) {
                    params["since_id"] = rawSinceId
                }
                val root = containerGet("profile/statuses", params)
                applyCachedLongTextCardsRoot(root)
                val base = parseContainerCards(root, filterPromoted = false)
                if (base.items.isNotEmpty() || root.optJSONArray("statuses") == null) {
                    return@resolveLikedStatusesWithFallback finalizeContainerPage(base, root)
                }
                val arr = root.optJSONArray("statuses")
                applyCachedLongTextArray(arr)
                val items = ArrayList<Status>(arr?.length() ?: 0)
                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        Status.from(arr.optJSONObject(i))?.let(items::add)
                    }
                }
                finalizeContainerPage(
                    FeedPage(items, extractRawStatusesNextCursor(root)),
                    root,
                    hasItems = (arr?.length() ?: 0) > 0,
                )
            },
            fetchDesktop = if (canDesktop) {
                { deskCursor -> desktopLikedStatuses(uid, deskCursor, allowVisitorFallback = !isSelf) }
            } else {
                null
            },
            fetchMobile = {
                val profileRoot = runCatching {
                    get(
                        Api.url("https://m.weibo.cn/api/container/getIndex", mapOf("type" to "uid", "value" to uid)),
                        cookie(),
                        force,
                    )
                }.onFailure { if (it is CancellationException) throw it }
                    .getOrNull()
                val cid = extractLikeTabContainerId(profileRoot) ?: "230869${uid}_-_mix"
                val extra = if (pageBased) mapOf("page" to currentPage.toString()) else emptyMap()
                val cursorArg = if (pageBased) null else rawSinceId
                val page = container(
                    cid = cid,
                    sinceId = cursorArg,
                    extra = extra,
                    force = force,
                    allowClientChannel = false,
                    fallbackPage = currentPage,
                )
                page.copy(sinceId = page.sinceId?.let { encodeLikedSinceCursor(currentPage + 1, it) })
            },
        )
    }

    private suspend fun desktopLikedStatuses(
        uid: String,
        cursor: String?,
        allowVisitorFallback: Boolean = false,
    ): FeedPage {
        val page = cursor?.removePrefix("ml:")?.toIntOrNull()?.coerceAtLeast(1) ?: 1
        val root = desktopGetWithFallback(
            url = Api.url(
                "https://weibo.com/ajax/statuses/mylike",
                mapOf("uid" to uid, "page" to page.toString(), "feature" to "0"),
            ),
            referer = "https://weibo.com/u/$uid",
            allowVisitorFallback = allowVisitorFallback,
            treatNonOkAsRetryable = allowVisitorFallback,
            defaultErrorMessage = "赞过的微博加载失败",
        )
        return parseDesktopLikedStatuses(root, page)
    }

    /**
     * 官方微博发现页「热点」信息流（容器 `102803_ctg1_1780_-_ctg1_1780`，区别于首页推荐流 `102803`）。
     * 优先走 16.12.2 客户端通道 `statuses/container_timeline_hot`（11.6.3 / 网页登录 / 游客态自动复用 V16 访客会话），
     * 失败或首屏为空时回落桌面端 `weibo.com/ajax/feed/hottimeline`。
     */
    suspend fun discoverHot(
        cursor: String? = null,
        force: Boolean = false,
    ): FeedPage {
        if (cursor?.startsWith(DISCOVER_HOT_DESKTOP_CURSOR_PREFIX) == true) {
            return desktopDiscoverHot(cursor.removePrefix(DISCOVER_HOT_DESKTOP_CURSOR_PREFIX))
        }
        val params = LinkedHashMap<String, String?>()
        params["containerid"] = DISCOVER_HOT_CONTAINER_ID
        params["group_id"] = DISCOVER_HOT_GROUP_ID
        params["refresh_type"] = hotTimelineRefreshType(cursor)
        params["count"] = "25"
        params["isGetLongText"] = "1"
        if (!cursor.isNullOrBlank()) params["max_id"] = cursor

        val v16Result = runCatching {
            val activeV16 = session?.takeIf {
                it.loginType == LOGIN_TYPE_CLIENT &&
                    it.gsid.isNotBlank() &&
                    it.uid.isNotBlank() &&
                    it.effectiveClientProtocol.isV16
            }
            val root = if (activeV16 != null) {
                try {
                    containerGet("statuses/container_timeline_hot", params)
                } catch (e: Throwable) {
                    if (e is CancellationException) throw e
                    ContainerApi.getV16Public("statuses/container_timeline_hot", params)
                }
            } else {
                ContainerApi.getV16Public("statuses/container_timeline_hot", params)
            }
            applyCachedLongTextCardsRoot(root)
            parseDiscoverHotTimelinePage(root, currentCursor = cursor)
        }
        val v16Error = v16Result.exceptionOrNull()
        if (v16Error is CancellationException) throw v16Error
        val v16Page = v16Result.getOrNull()
        if (v16Page != null && (v16Page.items.isNotEmpty() || !cursor.isNullOrBlank())) {
            return v16Page
        }
        return runCatching {
            desktopDiscoverHot(maxId = cursor)
        }.getOrElse { fallbackErr ->
            if (fallbackErr is CancellationException) throw fallbackErr
            if (v16Page != null) v16Page else throw (v16Error ?: fallbackErr)
        }
    }

    private suspend fun desktopDiscoverHot(maxId: String?): FeedPage {
        val page = desktopHotTimeline(
            groupId = DISCOVER_HOT_GROUP_ID,
            containerId = DISCOVER_HOT_CONTAINER_ID,
            maxId = maxId,
        )
        val prefixedCursor = page.sinceId?.takeIf { it.isNotBlank() }?.let {
            "$DISCOVER_HOT_DESKTOP_CURSOR_PREFIX$it"
        }
        return page.copy(sinceId = prefixedCursor)
    }

    /**
     * 附近 / 同城流。
     */
    suspend fun nearby(
        lat: String,
        lon: String,
        maxId: String? = null,
        force: Boolean = false,
    ): FeedPage {
        if (isClientChannel() && maxId?.contains("_-_") != true) {
            try {
                return clientHotTimeline(groupId = "102803_2222", cursor = maxId, lat = lat, lon = lon)
            } catch (e: Throwable) {
                if (e is CancellationException || !isAuthRejection(e)) throw e
                return desktopNearby(lat, lon, maxId)
            }
        }
        val useDesktop = isClientLogin() || maxId?.contains("_-_") == true
        if (useDesktop) {
            return desktopNearby(lat, lon, maxId)
        }
        val mobile = runCatching {
            statusFeed(
                "https://m.weibo.cn/api/feed/trendtop?containerid=102803_2222",
                maxId,
                force,
                extra = mapOf("lat" to lat, "lon" to lon),
            )
        }.getOrNull()
        if (mobile != null && (mobile.items.isNotEmpty() || !maxId.isNullOrBlank())) {
            return mobile
        }
        return desktopNearby(lat, lon, maxId)
    }

    private suspend fun desktopNearby(
        lat: String,
        lon: String,
        maxId: String?,
    ): FeedPage = desktopHotTimeline(
        groupId = "1028032222",
        containerId = "102803_2222",
        maxId = maxId,
        lat = lat,
        lon = lon,
    )

    private suspend fun desktopHotTimeline(
        groupId: String,
        containerId: String,
        maxId: String?,
        lat: String? = null,
        lon: String? = null,
    ): FeedPage {
        if (isClientLogin()) ensureClientSession()
        val params = LinkedHashMap<String, String?>()
        params["group_id"] = groupId
        params["containerid"] = containerId
        params["extparam"] = "discover|new_feed"
        params["refresh"] = hotTimelineRefreshType(maxId)
        params["count"] = "15"
        if (!lat.isNullOrBlank() && !lon.isNullOrBlank()) {
            params["lat"] = lat
            params["lon"] = lon
        }
        if (!maxId.isNullOrBlank()) params["max_id"] = maxId
        val url = Api.url("https://weibo.com/ajax/feed/hottimeline", params)
        val root = desktopGetWithFallback(
            url = url,
            allowVisitorFallback = true,
            treatNonOkAsRetryable = true,
            defaultErrorMessage = "推荐流加载失败",
        )
        val page = runCatching { parseDesktopTimeline(root) }.getOrNull()
        if (page != null && page.items.isNotEmpty()) {
            return page
        }
        val visitorRoot = Api.getDesktop(url, visitorFor(null))
        return parseDesktopTimeline(visitorRoot)
    }

    /**
     * 「附近」能选的城市。
     *
     * 微博网页版切城市用的就是 `2306860024` 这个容器，`needlocation=1` 时每条城市链接里的
     * `push_mid=qiehuan_<cityId>_<lon>_<lat>` 直接带着坐标，取出来喂给同城流就能换一座城。
     * 接口抽风或返回空时兜底常见城市列表，保证切换城市弹窗可用。
     */
    suspend fun nearbyCities(force: Boolean = false): List<NearbyPlace> {
        if (isClientChannel()) {
            val places = runCatching {
                val root = containerGet(
                    "cardlist",
                    linkedMapOf(
                        "containerid" to "2306860024_____8008631000000000000",
                        "needlocation" to "1",
                        "extparam" to "city",
                    ),
                )
                parseNearbyPlaces(JSONObject().put("data", root))
            }.getOrDefault(emptyList())
            if (places.isNotEmpty()) return places
            return DEFAULT_NEARBY_PLACES
        }
        val url = Api.url(
            "https://m.weibo.cn/api/container/getIndex",
            linkedMapOf(
                "containerid" to "2306860024_____8008631000000000000",
                "needlocation" to "1",
                "extparam" to "city",
            ),
        )
        val places = runCatching { parseNearbyPlaces(get(url, cookie(), force)) }.getOrDefault(emptyList())
        if (places.isNotEmpty()) return places
        val visitorPlaces = runCatching {
            parseNearbyPlaces(Api.get(url, visitorFor(null), force = true))
        }.getOrDefault(emptyList())
        return visitorPlaces.ifEmpty { DEFAULT_NEARBY_PLACES }
    }

    fun clearLocalHistory() = store.clearHistory()
}

internal fun extractLikeTabContainerId(root: JSONObject?): String? {
    val tabs = root?.optJSONObject("data")?.optJSONObject("tabsInfo")?.optJSONArray("tabs")
        ?: root?.optJSONObject("tabsInfo")?.optJSONArray("tabs")
        ?: return null
    for (i in 0 until tabs.length()) {
        val tab = tabs.optJSONObject(i) ?: continue
        val cid = tab.str("containerid").ifBlank { tab.str("container_id") }
        if (cid.isBlank()) continue
        val tabKey = tab.str("tabKey")
        val tabType = tab.str("tab_type")
        val title = tab.str("title")
        if (tabKey == "like" || tabType == "like" || title == "赞" || cid.startsWith("230869")) {
            return cid
        }
    }
    return null
}

internal fun extractRawStatusesNextCursor(root: JSONObject?): String? {
    if (root == null) return null
    val data = root.optJSONObject("data") ?: root
    return extractNextCursorAlias(
        root,
        data,
        data.optJSONObject("cardlistInfo"),
        data.optJSONObject("loadedInfo"),
        data.optJSONObject("pageData"),
        data.optJSONObject("pageInfo"),
    )
}

private fun hasMoreForPagedResponse(
    root: JSONObject,
    payload: JSONObject?,
    page: Int,
    rawCount: Int,
    pageSize: Int,
    responseCount: Int,
    preferLooserHeuristic: Boolean,
): Boolean {
    if (rawCount <= 0) return false
    val totalPage = root.int("total_page").takeIf { it > 0 }
        ?: payload?.int("total_page")?.takeIf { it > 0 }
        ?: root.int("max_page").takeIf { it > 0 }
        ?: payload?.int("max_page")
        ?: 0
    if (totalPage > 0) return page < totalPage
    val hasMoreFlag = payload?.optBooleanFlag("has_more") ?: root.optBooleanFlag("has_more")
    if (hasMoreFlag != null) return hasMoreFlag
    val hasNextCursor = extractNextCursorAlias(
        payload,
        root,
        payload?.optJSONObject("cardlistInfo"),
        payload?.optJSONObject("pageInfo"),
    ) != null
    if (hasNextCursor) return true
    val total = payload?.int("total_number")?.takeIf { it > 0 }
        ?: root.int("total_number").takeIf { it > 0 }
        ?: payload?.int("total")?.takeIf { it > 0 }
        ?: root.int("total")
    if (total > 0) {
        // 缺少 count 且单页返回约 10..19 条时，用原始条目数估算每页容量，避免按固定 20 条提前判底。
        val effectivePageSize = when {
            responseCount in 1 until pageSize && rawCount <= responseCount -> responseCount
            responseCount <= 0 && rawCount in 10 until pageSize -> rawCount
            else -> pageSize
        }
        return page * effectivePageSize < total || (page - 1) * effectivePageSize + rawCount < total
    }
    val fallbackPageSize = if (responseCount in 1 until pageSize && rawCount <= responseCount) {
        responseCount
    } else {
        pageSize
    }
    return if (preferLooserHeuristic) {
        rawCount >= minOf(15, fallbackPageSize)
    } else {
        rawCount >= fallbackPageSize
    }
}

internal const val PARTIAL_CONTENT_REASON = "微博服务端限制，内容显示不全（非客户端问题）"

internal fun isServerBlockingError(err: Throwable): Boolean = when (err) {
    is ApiHttpException -> err.code in setOf(403, 418, 429, 432)
    is ApiException -> {
        val message = err.message.orEmpty()
        err.errno in setOf("403", "418", "429", "432") ||
            listOf("风控", "频控", "限制", "频繁", "拒绝").any { message.contains(it) }
    }
    else -> false
}

private fun pagedResponseDeclaresMore(
    root: JSONObject,
    payload: JSONObject?,
    page: Int,
    pageSize: Int,
    responseCount: Int,
): Boolean? {
    val totalPage = root.int("total_page").takeIf { it > 0 }
        ?: payload?.int("total_page")?.takeIf { it > 0 }
        ?: root.int("max_page").takeIf { it > 0 }
        ?: payload?.int("max_page")
        ?: 0
    if (totalPage > 0) return page < totalPage
    val total = payload?.int("total_number")?.takeIf { it > 0 }
        ?: root.int("total_number").takeIf { it > 0 }
        ?: payload?.int("total")?.takeIf { it > 0 }
        ?: root.int("total")
    if (total > 0) {
        val effectivePageSize = if (responseCount in 1 until pageSize) responseCount else pageSize
        return page * effectivePageSize < total
    }
    return null
}

internal fun shouldPreferDesktopFallbackPage(primary: FeedPage, desktop: FeedPage): Boolean =
    (primary.items.isEmpty() && desktop.items.isNotEmpty()) ||
        (primary.sinceId.isNullOrBlank() && !desktop.sinceId.isNullOrBlank()) ||
        desktop.items.size > primary.items.size

internal fun parseCloudFavoritesPayload(root: JSONObject, page: Int, pageSize: Int = 20): FeedPage {
    if (root.has("ok") && root.optInt("ok", 1) != 1) {
        val code = root.str("errno").ifBlank { root.int("ok", 0).toString() }
        val msg = root.str("msg").ifBlank { root.str("message") }.ifBlank {
            if (code == "-100") "微博登录状态已失效，请重新登录" else "加载微博收藏失败"
        }
        throw ApiException(msg, code)
    }
    val dataArray = root.optJSONArray("data")
    val payload = root.optJSONObject("data") ?: root
    val items = ArrayList<Status>()
    var rawCount = 0
    val favs = payload.optJSONArray("favorites")
    if (favs != null) {
        rawCount = favs.length()
        for (i in 0 until favs.length()) {
            val entry = favs.optJSONObject(i) ?: continue
            val statusObj = entry.optJSONObject("status") ?: entry
            val favoritedTimeMillis = parseFavoriteTimeMillis(
                entry.str("favorited_time")
                    .ifBlank { entry.str("fav_time") }
                    .ifBlank { statusObj.str("favorited_time") }
                    .ifBlank { statusObj.str("fav_time") },
            )
            Status.from(statusObj)?.let { s ->
                items.add(
                    if (s.favorited && s.favoritedTimeMillis == favoritedTimeMillis) s
                    else s.copy(favorited = true, favoritedTimeMillis = favoritedTimeMillis),
                )
            }
        }
    } else {
        // weibo.com/ajax/favorites/all_fav:
        // - 不带 with_total 时返回 {"ok":1,"data":[...]}
        // - 带 with_total=true 时返回 {"ok":1,"total_page":N,"data":{"status":[...],"total_number":M}}
        val list = dataArray
            ?: payload.optJSONArray("status")
            ?: payload.optJSONArray("statuses")
            ?: payload.optJSONArray("list")
            ?: if (payload !== root) payload.optJSONArray("data") else null
        if (list != null) {
            rawCount = list.length()
            for (i in 0 until list.length()) {
                val entry = list.optJSONObject(i) ?: continue
                val statusObj = entry.optJSONObject("status")
                    ?.takeIf { entry.str("idstr").isBlank() && entry.str("id").isBlank() && entry.str("mid").isBlank() }
                    ?: entry
                val favoritedTimeMillis = parseFavoriteTimeMillis(
                    entry.str("favorited_time")
                        .ifBlank { entry.str("fav_time") }
                        .ifBlank { statusObj.str("favorited_time") }
                        .ifBlank { statusObj.str("fav_time") },
                )
                // 用户本人收藏的微博不应被信息流推广过滤误删。
                Status.from(statusObj)?.let { s ->
                    val favTime = favoritedTimeMillis.takeIf { it > 0L } ?: s.favoritedTimeMillis
                    items.add(
                        if (s.favorited && s.favoritedTimeMillis == favTime) s
                        else s.copy(favorited = true, favoritedTimeMillis = favTime),
                    )
                }
            }
        }
    }
    val responseCount = root.int("count").takeIf { it > 0 } ?: payload.int("count")
    val hasMore = hasMoreForPagedResponse(
        root = root,
        payload = payload,
        page = page,
        rawCount = rawCount,
        pageSize = pageSize,
        responseCount = responseCount,
        preferLooserHeuristic = false,
    )
    val partialReason = if (
        rawCount == 0 && pagedResponseDeclaresMore(root, payload, page, pageSize, responseCount) == true
    ) {
        PARTIAL_CONTENT_REASON
    } else {
        null
    }
    return FeedPage(items, if (hasMore) (page + 1).toString() else null, partialReason = partialReason)
}

/** 城市链接里的坐标：`qiehuan_8008631000000000000_121.47_31.23` 是 经度_纬度。 */
private val NearbyPlaceScheme = Regex("qiehuan_\\d+_([\\d.]+)_([\\d.]+)")

private fun parseNearbyPlaces(root: JSONObject): List<NearbyPlace> {
    val cards = root.optJSONObject("data")?.optJSONArray("cards") ?: return emptyList()
    val places = LinkedHashMap<String, NearbyPlace>()

    fun add(name: String?, scheme: String?) {
        if (name.isNullOrBlank() || scheme.isNullOrBlank()) return
        val decoded = runCatching { urlDecode(scheme) }.getOrDefault(scheme)
        val match = NearbyPlaceScheme.find(decoded) ?: return
        val lon = match.groupValues[1].toDoubleOrNull() ?: return
        val lat = match.groupValues[2].toDoubleOrNull() ?: return
        if (lon == 0.0 && lat == 0.0) return
        val label = name.trim()
        places.putIfAbsent(label, NearbyPlace(label, lat, lon))
    }

    for (i in 0 until cards.length()) {
        val groups = cards.optJSONObject(i)?.optJSONArray("card_group") ?: continue
        for (j in 0 until groups.length()) {
            val group = groups.optJSONObject(j) ?: continue
            // 历史城市卡：名字在同项 tag 的 display_name 上，链接在 tag_scheme 上。
            val tags = group.optJSONObject("profile_tag")?.optJSONArray("tags")
            if (tags != null) {
                for (k in 0 until tags.length()) {
                    val tag = tags.optJSONObject(k) ?: continue
                    add(tag.str("display_name"), tag.str("tag_scheme"))
                }
            }
            // 省市卡：一格里三个城市，名字在 title_sub、链接在 scheme 上。
            val items = group.optJSONArray("group") ?: continue
            for (k in 0 until items.length()) {
                val item = items.optJSONObject(k) ?: continue
                add(item.str("title_sub"), item.str("scheme"))
            }
        }
    }
    return places.values.toList()
}

private val DEFAULT_NEARBY_PLACES = listOf(
    NearbyPlace("北京", 39.9042, 116.4074),
    NearbyPlace("上海", 31.2304, 121.4737),
    NearbyPlace("广州", 23.1291, 113.2644),
    NearbyPlace("深圳", 22.5431, 114.0579),
    NearbyPlace("成都", 30.5728, 104.0668),
    NearbyPlace("杭州", 30.2741, 120.1551),
    NearbyPlace("重庆", 29.5630, 106.5516),
    NearbyPlace("武汉", 30.5928, 114.3055),
    NearbyPlace("西安", 34.3416, 108.9398),
    NearbyPlace("南京", 32.0603, 118.7969),
    NearbyPlace("苏州", 31.2989, 120.5853),
    NearbyPlace("长沙", 28.2282, 112.9388),
    NearbyPlace("天津", 39.0842, 117.2009),
    NearbyPlace("郑州", 34.7466, 113.6254),
    NearbyPlace("青岛", 36.0671, 120.3826),
    NearbyPlace("厦门", 24.4798, 118.0894),
    NearbyPlace("沈阳", 41.8057, 123.4315),
    NearbyPlace("大连", 38.9140, 121.6147),
    NearbyPlace("昆明", 24.8801, 102.8329),
    NearbyPlace("合肥", 31.8206, 117.2272),
    NearbyPlace("哈尔滨", 45.8038, 126.5349),
    NearbyPlace("济南", 36.6512, 117.1201),
    NearbyPlace("福州", 26.0745, 119.2965),
    NearbyPlace("香港", 22.3193, 114.1694),
    NearbyPlace("台北", 25.0330, 121.5654),
    NearbyPlace("东京", 35.6762, 139.6503),
)

internal fun extractWeiboHttpErrorMessage(body: String): String {
    val trimmed = body.trim()
    if (trimmed.isEmpty()) return ""
    if (trimmed.startsWith("{")) {
        val json = runCatching { JSONObject(trimmed) }.getOrNull()
        if (json != null) {
            val dataObj = json.optJSONObject("data")
            val candidates = listOf(
                json.str("errmsg"),
                json.str("error"),
                json.str("msg"),
                json.str("message"),
                dataObj?.str("msg").orEmpty(),
                dataObj?.str("message").orEmpty(),
            )
            val hit = candidates.firstOrNull { it.isNotBlank() }
            if (!hit.isNullOrBlank()) return hit.trim()
        }
    }
    return ""
}

internal fun isProfileRenameLimitFailure(httpCode: Int?, message: String): Boolean {
    if (httpCode == 400) return true
    return message.contains("次数") ||
        message.contains("上限") ||
        message.contains("频繁") ||
        message.contains("间隔") ||
        message.contains("冷却") ||
        message.contains("改名") ||
        message.contains("修改") && (message.contains("限制") || message.contains("天") || message.contains("年"))
}

internal fun resolveProfileUpdateErrorMessage(
    err: Throwable,
    renaming: Boolean,
    membership: Membership,
    previousErr: Throwable? = null,
): String {
    if (err is ApiHttpException) {
        val parsed = extractWeiboHttpErrorMessage(err.body)
        if (parsed.isNotBlank()) return parsed
        val prevMsg = when (previousErr) {
            is ApiHttpException -> extractWeiboHttpErrorMessage(previousErr.body)
            else -> previousErr?.message.orEmpty().trim()
        }
        if (prevMsg.isNotBlank() && !prevMsg.startsWith("HTTP ") && prevMsg != "请求失败") {
            return prevMsg
        }
        if (err.code == 400) {
            return if (renaming) {
                when (membership) {
                    Membership.None ->
                        "修改失败：非会员每年仅限改名 1 次，当前可能已达上限或处于冷却期（HTTP 400）"
                    Membership.Vip, Membership.Svip, Membership.Vvip ->
                        "修改失败：未达到微博两次改名的时间间隔或已达本年度改名次数上限（HTTP 400）"
                }
            } else {
                "保存失败：请检查填写内容是否合规或稍后再试（HTTP 400）"
            }
        }
        if (err.code == 432) return err.message.orEmpty()
        val diag = err.diagnosticLine()
        return if (diag.isNotBlank()) "修改资料失败（HTTP ${err.code}）\n诊断：$diag" else "修改资料失败（HTTP ${err.code}）"
    }
    val raw = err.message.orEmpty().trim()
    return raw.ifBlank { "修改资料失败" }
}

internal fun shouldRetryMobilePostForSt(
    ok: Int,
    msg: String,
    errmsg: String,
    errorCode: String?,
    isCsrf: Boolean,
): Boolean {
    if (ok == 1 || ok == -100) return false
    val emptyFailure = msg.isBlank() && errmsg.isBlank() && errorCode.isNullOrBlank()
    return msg.contains("st", ignoreCase = true) || isCsrf || emptyFailure
}

internal fun shouldFallbackLikeToDesktop(err: Throwable): Boolean {
    if (isRiskVerificationRequired(err)) return false
    if (err is ApiHttpException) {
        return err.code in setOf(400, 403, 412, 418, 429, 432)
    }
    if (err is ApiException) {
        val errno = err.errno.orEmpty()
        if (errno == "-100") return false
        val msg = extractLikeHeadlineText(err)
        if (msg == LOGIN_REQUIRED || msg.contains("未登录")) return false
        return errno in setOf("100005", "100006", "20016", "20031") ||
            msg.contains("频繁") ||
            msg.contains("too fast", ignoreCase = true) ||
            msg.contains("非法") ||
            msg.contains("验证") ||
            msg == "操作失败"
    }
    return false
}

internal fun isAlreadyMatchingFavoriteState(err: Throwable, targetFavorited: Boolean): Boolean {
    val errno = (err as? ApiException)?.errno.orEmpty()
    val raw = when (err) {
        is ApiHttpException -> extractWeiboHttpErrorMessage(err.body).ifBlank { err.body }
        else -> err.message.orEmpty()
    }
    val lower = raw.lowercase()
    return if (targetFavorited) {
        errno == "20704" ||
            lower.contains("have collected") ||
            lower.contains("already collected") ||
            raw.contains("已收藏") ||
            raw.contains("已经收藏")
    } else {
        errno == "20705" ||
            lower.contains("not collected") ||
            lower.contains("have not collected") ||
            lower.contains("not exist") ||
            raw.contains("未收藏") ||
            raw.contains("没有收藏")
    }
}

internal fun shouldFallbackFavoriteToDesktop(err: Throwable): Boolean {
    if (err is ApiHttpException) {
        return err.code in setOf(400, 403, 404, 412, 418, 429, 432)
    }
    if (err is ApiException) {
        val errno = err.errno.orEmpty()
        if (errno == "-100") return false
        val msg = extractLikeHeadlineText(err)
        if (msg == LOGIN_REQUIRED || msg.contains("未登录")) return false
        return true
    }
    return false
}

internal fun formatFavoriteErrorMessage(err: Throwable): String {
    if (err is ApiHttpException) {
        val parsed = extractWeiboHttpErrorMessage(err.body)
        if (parsed.isNotBlank()) return parsed
        return when (err.code) {
            432 -> err.message.orEmpty()
            403, 418 -> {
                val diag = err.diagnosticLine()
                val base = "微博登录状态受限（HTTP ${err.code}），请尝试重新登录"
                if (diag.isNotBlank()) "$base\n诊断：$diag" else base
            }
            else -> {
                val diag = err.diagnosticLine()
                if (diag.isNotBlank()) "操作失败（HTTP ${err.code}）\n诊断：$diag" else "操作失败（HTTP ${err.code}）"
            }
        }
    }
    val raw = err.message.orEmpty().trim()
    return raw.ifBlank { "操作失败" }
}

internal suspend fun collectDesktopUserStatusesAfterCutoff(
    cutoffId: Long?,
    excludeIds: Set<String> = emptySet(),
    maxPages: Int = 15,
    fetchPage: suspend (cursor: String?) -> FeedPage?,
): FeedPage? {
    var cursor: String? = null
    val collected = ArrayList<Status>()
    val seenIds = HashSet<String>(excludeIds)
    var lastNextCursor: String? = null
    for (attempt in 0 until maxPages) {
        val page = try {
            fetchPage(cursor)
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (collected.isNotEmpty()) break
            throw e
        } ?: break
        page.items.forEach { status ->
            // C12: 置顶微博常为更早历史 ID，跨通道续翻切桌面时跳过置顶和已展示条目避免误停。
            if (cutoffId != null && status.isTop) return@forEach
            val idNum = status.id.toLongOrNull()
            val olderThanCutoff = cutoffId == null || idNum == null || idNum < cutoffId
            if (olderThanCutoff && seenIds.add(status.id)) {
                collected.add(status)
            }
        }
        lastNextCursor = page.sinceId
        if (collected.isNotEmpty() || lastNextCursor.isNullOrBlank() || lastNextCursor == cursor) break
        cursor = lastNextCursor
    }
    if (collected.isEmpty()) return null
    return FeedPage(collected, lastNextCursor)
}

internal fun extractProfileContainerUid(cid: String): String? {
    val prefix = when {
        cid.startsWith("107603") -> "107603"
        cid.startsWith("231002") -> "231002"
        cid.startsWith("230283") -> "230283"
        cid.startsWith("231567") -> "231567"
        else -> return null
    }
    val raw = cid.removePrefix(prefix).substringBefore("_-_").trim()
    return raw.takeIf { it.isNotEmpty() && it.all(Char::isDigit) }
}

internal suspend fun resolveUserStatusesWithFallback(
    uid: String,
    sinceId: String?,
    isClientChannel: Boolean,
    preferDesktopForClient: Boolean,
    allowDesktopFallbackOnContinuation: Boolean = false,
    excludeIds: Set<String> = emptySet(),
    loginMode: String? = null,
    onDiag: ((String) -> Unit)? = null,
    fetchClient: suspend () -> FeedPage,
    fetchMobile: suspend () -> FeedPage,
    fetchDesktop: suspend () -> FeedPage?,
    fetchPublicFallback: (suspend () -> FeedPage?)? = null,
): FeedPage {
    fun diagResult(route: String, page: FeedPage): FeedPage {
        onDiag?.invoke(
            "resolve route=$route items=${page.items.size} " +
                "range=${page.items.firstOrNull()?.id ?: "-"}..${page.items.lastOrNull()?.id ?: "-"} " +
                "nextSince=${page.sinceId ?: "null"}",
        )
        return page
    }
    if (sinceId?.startsWith("wb:") == true) {
        val page = try {
            fetchDesktop() ?: throw ApiException("加载失败")
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            onDiag?.invoke("resolve wb: err=${compactThrowableSummary(e)}")
            throw enrichFallbackFailure(e, listOf("桌面端" to e), loginMode)
        }
        return diagResult("desktop(wb)", filterUserStatusesPage(uid, page))
    }
    fun hasNewItems(page: FeedPage?): Boolean {
        if (page == null || page.items.isEmpty()) return false
        if (excludeIds.isEmpty()) return true
        return page.items.any { it.id !in excludeIds }
    }
    fun mergeWithDesktopFallback(primary: FeedPage, desktop: FeedPage?): FeedPage {
        if (desktop == null) return primary
        if (primary.items.isEmpty()) return desktop
        val merged = ArrayList<Status>(primary.items.size + desktop.items.size)
        val seen = HashSet<String>(primary.items.size + desktop.items.size)
        primary.items.forEach { if (seen.add(it.id)) merged.add(it) }
        var addedFromDesktop = 0
        desktop.items.forEach {
            if (seen.add(it.id)) {
                merged.add(it)
                addedFromDesktop++
            }
        }
        if (addedFromDesktop == 0 && desktop.sinceId.isNullOrBlank()) return primary
        return FeedPage(
            items = merged,
            sinceId = desktop.sinceId ?: primary.sinceId,
            recommendedUsers = primary.recommendedUsers.ifEmpty { desktop.recommendedUsers },
            featuredUsers = primary.featuredUsers.ifEmpty { desktop.featuredUsers },
        )
    }
    val canTryDesktop = sinceId == null || allowDesktopFallbackOnContinuation
    if (isClientChannel) {
        var primaryError: Throwable? = null
        val attempts = ArrayList<Pair<String, Throwable>>(3)
        val clientPage = try {
            filterUserStatusesPage(uid, fetchClient())
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            primaryError = e
            attempts.add("客户端" to e)
            onDiag?.invoke("client err=${compactThrowableSummary(e)}")
            null
        }
        if (clientPage != null) {
            onDiag?.invoke("client filtered=${clientPage.items.size} hasNew=${hasNewItems(clientPage)} nextSince=${clientPage.sinceId ?: "null"}")
        }
        if (hasNewItems(clientPage)) {
            val resolvedClient = clientPage!!
            if (resolvedClient.sinceId != null) return diagResult("client", resolvedClient)
            if (canTryDesktop) {
                val deskRes = runCatching { fetchDesktop()?.let { filterUserStatusesPage(uid, it) } }
                    .onFailure { if (it is CancellationException) throw it }
                deskRes.exceptionOrNull()?.let { onDiag?.invoke("client->desktopMerge err=${compactThrowableSummary(it)}") }
                val desktopFallback = deskRes.getOrNull()
                if (desktopFallback != null && (hasNewItems(desktopFallback) || !desktopFallback.sinceId.isNullOrBlank())) {
                    return diagResult("client+desktop", mergeWithDesktopFallback(resolvedClient, desktopFallback))
                }
            }
            return diagResult("client(noCursor)", resolvedClient)
        }
        val mobileRes = runCatching { filterUserStatusesPage(uid, fetchMobile()) }
            .onFailure { if (it is CancellationException) throw it }
        val mobileFallback = mobileRes.getOrNull()
        mobileRes.exceptionOrNull()?.let {
            attempts.add("移动端" to it)
            onDiag?.invoke("mobileFallback err=${compactThrowableSummary(it)}")
        }
        if (mobileFallback != null) {
            onDiag?.invoke("mobileFallback filtered=${mobileFallback.items.size} hasNew=${hasNewItems(mobileFallback)} nextSince=${mobileFallback.sinceId ?: "null"}")
        }
        if (hasNewItems(mobileFallback)) {
            val resolvedMobile = mobileFallback!!
            if (resolvedMobile.sinceId != null) return diagResult("mobileFallback", resolvedMobile)
            if (canTryDesktop) {
                val deskRes = runCatching { fetchDesktop()?.let { filterUserStatusesPage(uid, it) } }
                    .onFailure { if (it is CancellationException) throw it }
                deskRes.exceptionOrNull()?.let { onDiag?.invoke("mobile->desktopMerge err=${compactThrowableSummary(it)}") }
                val desktopFallback = deskRes.getOrNull()
                if (desktopFallback != null && (hasNewItems(desktopFallback) || !desktopFallback.sinceId.isNullOrBlank())) {
                    return diagResult("mobile+desktop", mergeWithDesktopFallback(resolvedMobile, desktopFallback))
                }
            }
            return diagResult("mobileFallback(noCursor)", resolvedMobile)
        }
        if (canTryDesktop) {
            val deskRes = runCatching { fetchDesktop()?.let { filterUserStatusesPage(uid, it) } }
                .onFailure { if (it is CancellationException) throw it }
            val desktopFallback = deskRes.getOrNull()
            deskRes.exceptionOrNull()?.let {
                attempts.add("桌面端" to it)
                onDiag?.invoke("desktopFallback err=${compactThrowableSummary(it)}")
            }
            if (desktopFallback != null) {
                onDiag?.invoke("desktopFallback filtered=${desktopFallback.items.size} hasNew=${hasNewItems(desktopFallback)} nextSince=${desktopFallback.sinceId ?: "null"}")
            }
            if (hasNewItems(desktopFallback)) {
                return diagResult("desktopFallback", desktopFallback!!)
            }
        }
        if (sinceId != null && attempts.isNotEmpty()) {
            throw enrichFallbackFailure(primaryError ?: attempts.first().second, attempts, loginMode)
        }
        if (sinceId == null && (clientPage != null || mobileFallback != null) && fetchPublicFallback != null) {
            fetchPublicFallback()?.let { filterUserStatusesPage(uid, it) }
                ?.takeIf { hasNewItems(it) }
                ?.let { return diagResult("publicFallback", it) }
        }
        if (clientPage != null) return diagResult("client(end)", clientPage)
        if (mobileFallback != null) return diagResult("mobile(end)", mobileFallback)
        if (sinceId == null && fetchPublicFallback != null) {
            val rescued = runCatching { fetchPublicFallback()?.let { filterUserStatusesPage(uid, it) } }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            if (hasNewItems(rescued)) return diagResult("publicFallbackOnErr", rescued!!)
        }
        throw enrichFallbackFailure(primaryError ?: ApiException("加载失败"), attempts, loginMode)
    }
    if (preferDesktopForClient && sinceId == null) {
        val desktop = runCatching { fetchDesktop()?.let { filterUserStatusesPage(uid, it) } }
            .onFailure { if (it is CancellationException) throw it }
            .getOrNull()
        if (hasNewItems(desktop)) return diagResult("preferDesktop", desktop!!)
    }
    val mobilePage = try {
        val page = filterUserStatusesPage(uid, fetchMobile())
        onDiag?.invoke("mobile filtered=${page.items.size} hasNew=${hasNewItems(page)} nextSince=${page.sinceId ?: "null"}")
        if (canTryDesktop && (!hasNewItems(page) || page.sinceId == null)) {
            val deskRes = runCatching { fetchDesktop()?.let { filterUserStatusesPage(uid, it) } }
                .onFailure { if (it is CancellationException) throw it }
            val desktop = deskRes.getOrNull()
            val deskErr = deskRes.exceptionOrNull()
            if (deskErr != null) onDiag?.invoke("mobile->desktop err=${compactThrowableSummary(deskErr)}")
            if (desktop != null && (hasNewItems(desktop) || !desktop.sinceId.isNullOrBlank())) {
                return if (!hasNewItems(page)) {
                    diagResult("desktopAfterEmptyMobile", desktop)
                } else {
                    diagResult("mobile+desktop", mergeWithDesktopFallback(page, desktop))
                }
            }
            // C12: 续翻时主通道无新增且桌面兜底抛出异常，向上抛错触发可重试状态，避免误判为「没有更多了」。
            if (sinceId != null && !hasNewItems(page) && deskErr != null) {
                throw enrichFallbackFailure(deskErr, listOf("桌面端" to deskErr), loginMode)
            }
        }
        page
    } catch (e: Throwable) {
        if (e is CancellationException) throw e
        onDiag?.invoke("mobile err=${compactThrowableSummary(e)}")
        val attempts = mutableListOf("移动端" to e)
        if (canTryDesktop) {
            val deskRes = runCatching { fetchDesktop()?.let { filterUserStatusesPage(uid, it) } }
                .onFailure { if (it is CancellationException) throw it }
            deskRes.getOrNull()?.takeIf { hasNewItems(it) }?.let { return diagResult("desktopOnMobileErr", it) }
            deskRes.exceptionOrNull()?.let {
                attempts.add("桌面端" to it)
                onDiag?.invoke("desktopOnMobileErr err=${compactThrowableSummary(it)}")
            }
        }
        if (sinceId == null && fetchPublicFallback != null) {
            val rescued = runCatching { fetchPublicFallback()?.let { filterUserStatusesPage(uid, it) } }
                .onFailure { if (it is CancellationException) throw it }
                .getOrNull()
            if (hasNewItems(rescued)) return diagResult("publicFallbackOnErr", rescued!!)
        }
        throw enrichFallbackFailure(e, attempts, loginMode)
    }
    if (sinceId == null && !hasNewItems(mobilePage) && fetchPublicFallback != null) {
        fetchPublicFallback()?.let { filterUserStatusesPage(uid, it) }
            ?.takeIf { hasNewItems(it) }
            ?.let { return diagResult("publicFallback", it) }
    }
    return diagResult("mobile", mobilePage)
}

private suspend fun <T> resolveChannelSequence(
    vararg steps: Pair<String, (suspend () -> T)?>,
    loginMode: String? = null,
    onDiag: ((String) -> Unit)? = null,
    defaultError: () -> Throwable,
): T {
    var primaryError: Throwable? = null
    val attempts = ArrayList<Pair<String, Throwable>>(steps.size)
    for ((label, step) in steps) {
        if (step == null) continue
        try {
            return step()
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            if (primaryError == null) primaryError = e
            attempts.add(label to e)
            onDiag?.invoke("$label err=${compactThrowableSummary(e)}")
        }
    }
    throw enrichFallbackFailure(primaryError ?: defaultError(), attempts, loginMode)
}

/**
 * 转发列表三通道回落解析：客户端通道优先走容器接口，被拒（如 432）时依次回落桌面端与移动端；
 * 非客户端通道优先走桌面端并在失败时回落移动端，避免 `m.weibo.cn/api/statuses/repostTimeline` 单点报 HTTP 432。
 */
internal suspend fun resolveRepostsWithFallback(
    isClientChannel: Boolean,
    loginMode: String? = null,
    fetchClient: suspend () -> RepostPage,
    fetchDesktop: suspend () -> RepostPage,
    fetchMobile: suspend () -> RepostPage,
): RepostPage = resolveChannelSequence(
    "客户端" to (if (isClientChannel) fetchClient else null),
    "桌面端" to fetchDesktop,
    "移动端" to fetchMobile,
    loginMode = loginMode,
    defaultError = { ApiException("转发加载失败") },
)

/**
 * 我赞过的列表多通道回落解析：
 * - `ml:` 游标直连桌面端分页，避免混用客户端/移动端 `since_id`；
 * - 首屏加载时，客户端通道依次尝试容器 → 桌面端 → 移动端，非客户端通道优先桌面端并在失败时回落移动端；
 * - 携带非桌面游标续翻时按当前游标归属通道续拉，不误把 `since_id` 当成桌面页码。
 */
private const val LIKED_PAGE_HINT_PREFIX = "lp:"

internal fun encodeLikedSinceCursor(nextPage: Int, sinceId: String): String {
    val trimmed = sinceId.trim()
    if (trimmed.isEmpty()) return trimmed
    if (trimmed.startsWith("ml:") || trimmed.startsWith("pg:") || trimmed.startsWith(LIKED_PAGE_HINT_PREFIX)) {
        return trimmed
    }
    return "$LIKED_PAGE_HINT_PREFIX${nextPage.coerceAtLeast(1)}:$trimmed"
}

internal fun likedCursorPage(cursor: String?): Int? = when {
    cursor == null -> 1
    cursor.startsWith("ml:") -> cursor.removePrefix("ml:").toIntOrNull()
    cursor.startsWith("pg:") -> cursor.removePrefix("pg:").toIntOrNull()
    cursor.startsWith(LIKED_PAGE_HINT_PREFIX) ->
        cursor.removePrefix(LIKED_PAGE_HINT_PREFIX).substringBefore(":").toIntOrNull()
    else -> null
}

internal fun likedCursorRawSinceId(cursor: String?): String? = when {
    cursor == null -> null
    cursor.startsWith(LIKED_PAGE_HINT_PREFIX) ->
        cursor.removePrefix(LIKED_PAGE_HINT_PREFIX).substringAfter(":", "").takeIf { it.isNotBlank() }
    cursor.startsWith("ml:") || cursor.startsWith("pg:") -> null
    else -> cursor
}

internal suspend fun resolveLikedStatusesWithFallback(
    cursor: String?,
    isClientChannel: Boolean,
    loginMode: String? = null,
    onDiag: ((String) -> Unit)? = null,
    fetchClient: suspend () -> FeedPage,
    fetchDesktop: (suspend (String?) -> FeedPage)?,
    fetchMobile: suspend () -> FeedPage,
): FeedPage {
    if (cursor?.startsWith("ml:") == true) {
        val loader = fetchDesktop ?: throw ApiException("赞过的微博加载失败")
        return try {
            loader(cursor)
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            onDiag?.invoke("liked ml err=${compactThrowableSummary(e)}")
            throw e
        }
    }
    if (!cursor.isNullOrBlank()) {
        var primaryError: Throwable? = null
        val primaryPage = try {
            resolveChannelSequence(
                "客户端" to (if (isClientChannel) fetchClient else null),
                "移动端" to fetchMobile,
                loginMode = loginMode,
                onDiag = onDiag,
                defaultError = { ApiException("赞过的微博加载失败") },
            )
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            primaryError = e
            null
        }
        if (primaryPage != null && primaryPage.items.isNotEmpty() && primaryPage.partialReason == null) {
            return primaryPage
        }
        val desktopPage = likedCursorPage(cursor)?.takeIf { it > 1 }
        val desktopFallback = if (fetchDesktop != null) {
            runCatching { fetchDesktop(desktopPage?.let { "ml:$it" }) }
                .onFailure {
                    if (it is CancellationException) throw it
                    onDiag?.invoke("liked cont->desktop err=${compactThrowableSummary(it)}")
                }
                .getOrNull()
        } else {
            null
        }
        if (desktopFallback != null && (desktopFallback.items.isNotEmpty() || !desktopFallback.sinceId.isNullOrBlank())) {
            if (primaryPage == null || shouldPreferDesktopFallbackPage(primaryPage, desktopFallback)) {
                onDiag?.invoke("liked cont->desktop used page=${desktopPage ?: 1} items=${desktopFallback.items.size} nextSince=${desktopFallback.sinceId ?: "null"}")
                return desktopFallback
            }
        }
        if (primaryPage != null) return primaryPage
        throw primaryError ?: ApiException("赞过的微博加载失败")
    }
    if (isClientChannel && fetchDesktop != null) {
        var primaryError: Throwable? = null
        val clientPage = try {
            fetchClient()
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            primaryError = e
            onDiag?.invoke("liked client err=${compactThrowableSummary(e)}")
            null
        }
        if (clientPage != null) {
            if (clientPage.items.isNotEmpty() && !clientPage.sinceId.isNullOrBlank()) {
                return clientPage
            }
            onDiag?.invoke("liked client incomplete items=${clientPage.items.size} nextSince=${clientPage.sinceId ?: "null"}")
            val desktopFallback = runCatching { fetchDesktop(null) }
                .onFailure {
                    if (it is CancellationException) throw it
                    onDiag?.invoke("liked client->desktop err=${compactThrowableSummary(it)}")
                }
                .getOrNull()
            return if (desktopFallback != null && shouldPreferDesktopFallbackPage(clientPage, desktopFallback)) {
                onDiag?.invoke("liked client->desktop used items=${desktopFallback.items.size} nextSince=${desktopFallback.sinceId ?: "null"}")
                desktopFallback
            } else {
                clientPage
            }
        }
        val attempts = mutableListOf<Pair<String, Throwable>>("客户端" to primaryError!!)
        try {
            return fetchDesktop(null)
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            onDiag?.invoke("liked desktop err=${compactThrowableSummary(e)}")
            attempts.add("桌面端" to e)
        }
        return try {
            fetchMobile()
        } catch (e: Throwable) {
            if (e is CancellationException) throw e
            onDiag?.invoke("liked mobile err=${compactThrowableSummary(e)}")
            attempts.add("移动端" to e)
            throw enrichFallbackFailure(primaryError, attempts, loginMode)
        }
    }
    return resolveChannelSequence(
        "客户端" to (if (isClientChannel) fetchClient else null),
        "桌面端" to fetchDesktop?.let { loader -> { loader(null) } },
        "移动端" to fetchMobile,
        loginMode = loginMode,
        onDiag = onDiag,
        defaultError = { ApiException("赞过的微博加载失败") },
    )
}

internal fun parseDesktopLikedStatuses(root: JSONObject, page: Int, pageSize: Int = 20): FeedPage {
    if (root.optInt("ok", 0) != 1) {
        val msg = root.str("msg").ifBlank { root.str("message", "赞过的微博加载失败") }
        val errno = root.str("errno").ifBlank { if (root.has("ok")) root.optInt("ok").toString() else "" }
            .ifBlank { null }
        throw ApiException(msg, errno)
    }
    val data = root.optJSONObject("data")
    val list = data?.optJSONArray("list")
        ?: root.optJSONArray("list")
        ?: JSONArray()
    val rawCount = list.length()
    val items = ArrayList<Status>(rawCount)
    // 用户本人赞过的微博不应被信息流推广过滤误删。
    for (i in 0 until rawCount) {
        Status.from(list.optJSONObject(i))?.let(items::add)
    }
    val responseCount = data?.int("count")?.takeIf { it > 0 } ?: root.int("count")
    val hasMore = hasMoreForPagedResponse(
        root = root,
        payload = data,
        page = page,
        rawCount = rawCount,
        pageSize = pageSize,
        responseCount = responseCount,
        preferLooserHeuristic = true,
    )
    val partialReason = if (
        rawCount == 0 && pagedResponseDeclaresMore(root, data, page, pageSize, responseCount) == true
    ) {
        PARTIAL_CONTENT_REASON
    } else {
        null
    }
    return FeedPage(items, if (hasMore) "ml:${page + 1}" else null, partialReason = partialReason)
}

/** 关注 / 粉丝列表三通道回落解析：客户端通道优先容器，非客户端优先桌面端，遇 432 自动回落可用通道。 */
internal suspend fun resolveRelationsWithFallback(
    isClientChannel: Boolean,
    loginMode: String? = null,
    fetchClient: suspend () -> List<User>,
    fetchDesktop: (suspend () -> List<User>)?,
    fetchMobile: suspend () -> List<User>,
): List<User> = resolveChannelSequence(
    "客户端" to (if (isClientChannel) fetchClient else null),
    "桌面端" to fetchDesktop,
    "移动端" to fetchMobile,
    loginMode = loginMode,
    defaultError = { ApiException("关系列表加载失败") },
)

internal fun parseDesktopRelations(root: JSONObject): List<User> {
    if (root.has("ok") && root.optInt("ok", 1) != 1) {
        val msg = root.str("msg").ifBlank { root.str("message", "关系列表加载失败") }
        val errno = root.str("errno").ifBlank { root.optInt("ok").toString() }.ifBlank { null }
        throw ApiException(msg, errno)
    }
    val arr = root.optJSONArray("users") ?: return emptyList()
    return buildList(arr.length()) {
        for (i in 0 until arr.length()) {
            User.from(arr.optJSONObject(i))?.let(::add)
        }
    }
}

/**
 * C10: 按时间查看评论的加载与回落策略：
 * - 携带 `dc:` 游标翻页时直连桌面端 `flow=1` 续翻；
 * - 开启「合并楼中楼」且拉首屏时优先走桌面端 `flow=1`（按时间排一级评论并折叠楼中楼），失败时依次回落客户端/移动端平铺时间流；
 * - 关闭「合并楼中楼」或从平铺首屏继续翻页时，走客户端 → 移动端平铺接口，仅在首屏受限时回落桌面端。
 */
internal suspend fun resolveTimeCommentsWithFallback(
    curPage: Int,
    maxId: String?,
    mergeTimeReplies: Boolean,
    isClientChannel: Boolean,
    loginMode: String? = null,
    fetchDesktop: suspend (String?) -> CommentPage,
    fetchClientFlat: suspend () -> CommentPage,
    fetchMobileFlat: suspend () -> CommentPage,
): CommentPage {
    if (maxId?.startsWith("dc:") == true) {
        return fetchDesktop(maxId.removePrefix("dc:"))
    }
    if (mergeTimeReplies && maxId.isNullOrBlank() && curPage == 1) {
        return resolveChannelSequence(
            "桌面端" to { fetchDesktop(null) },
            "客户端" to (if (isClientChannel) fetchClientFlat else null),
            "移动端" to fetchMobileFlat,
            loginMode = loginMode,
            defaultError = { ApiException("评论加载失败") },
        )
    }
    return resolveChannelSequence(
        "客户端" to (if (isClientChannel) fetchClientFlat else null),
        "移动端" to fetchMobileFlat,
        "桌面端" to (if (maxId.isNullOrBlank() && curPage == 1) { { fetchDesktop(null) } } else null),
        loginMode = loginMode,
        defaultError = { ApiException("评论加载失败") },
    )
}

internal fun parseDesktopComments(
    root: JSONObject,
    curPage: Int,
    isChronological: Boolean,
    currentMaxId: String? = null,
): CommentPage {
    if (root.has("ok") && root.optInt("ok", 1) != 1) {
        val msg = root.str("msg").ifBlank { root.str("message", "评论加载失败") }
        val errno = root.str("errno").ifBlank { root.optInt("ok").toString() }.ifBlank { null }
        throw ApiException(msg, errno)
    }
    val arr = root.optJSONArray("data") ?: JSONArray()
    val items = ArrayList<Comment>(arr.length())
    for (i in 0 until arr.length()) {
        Comment.from(arr.optJSONObject(i))?.let(items::add)
    }
    val rawNext = root.str("max_id_str")
        .ifBlank { root.str("max_id") }
        .let { if (it == "0" || it == currentMaxId) "" else it }
    val nextMax = if (items.isNotEmpty() && rawNext.isNotBlank()) "dc:$rawNext" else ""
    return CommentPage(
        items = items,
        maxId = nextMax,
        maxIdType = 0,
        nextPage = if (isChronological && nextMax.isNotBlank()) curPage + 1 else 0,
    )
}

internal fun parseDesktopCommentReplies(root: JSONObject): CommentPage {
    if (root.has("ok") && root.optInt("ok", 1) != 1) {
        val msg = root.str("msg").ifBlank { root.str("message", "回复加载失败") }
        val errno = root.str("errno").ifBlank { root.optInt("ok").toString() }.ifBlank { null }
        throw ApiException(msg, errno)
    }
    val arr = root.optJSONArray("data") ?: JSONArray()
    val items = ArrayList<Comment>(arr.length())
    for (i in 0 until arr.length()) {
        Comment.from(arr.optJSONObject(i), depth = 1)?.let(items::add)
    }
    val total = root.optInt("total_number", 0)
    val rawNext = root.str("max_id_str").ifBlank { root.str("max_id") }.let { if (it == "0") "" else it }
    val nextMax = if (items.isNotEmpty() && rawNext.isNotBlank()) "dc:$rawNext" else ""
    return CommentPage(
        items = items,
        maxId = nextMax,
        maxIdType = 0,
        nextPage = if (total > 0) total else 0,
    )
}

internal fun hotTimelineRefreshType(cursor: String?): String =
    if (cursor.isNullOrBlank()) "0" else "2"

internal fun extractHotTimelineNextCursor(root: JSONObject, currentCursor: String?): String? =
    root.str("max_id_str")
        .ifBlank { root.str("max_id") }
        .takeIf { it.isNotBlank() && it != "0" && it != currentCursor }

internal fun computeAvailableGroupSettingTypes(
    validateType: Int,
    ownerId: String,
    affiliationFirstId: String,
    ownUid: String,
): List<String> {
    val types = mutableListOf("5", "6")
    if (validateType != 4 && affiliationFirstId.isBlank()) return types
    if (ownUid.isNotBlank() && (ownerId == ownUid || affiliationFirstId == ownUid)) {
        types.add(0, "2")
    }
    if (affiliationFirstId != ownUid || ownUid.isBlank()) {
        types.add(0, "4")
    }
    return types
}

internal fun parseGroupDetailInfo(
    root: JSONObject,
    gid: String,
    ownUid: String,
): GroupDetailInfo {
    val resolvedId = root.str("id").ifBlank { root.str("gid") }.ifBlank { gid }
    val ownerId = root.str("owner").ifBlank {
        root.optJSONObject("owner")?.str("id").orEmpty()
    }.ifBlank { root.str("creator") }
    val adminIds = HashSet<String>()
    root.optJSONArray("admins")?.let { arr ->
        for (i in 0 until arr.length()) {
            val raw = arr.opt(i)
            val id = when (raw) {
                is JSONObject -> raw.str("id").ifBlank { raw.str("uid") }
                null, JSONObject.NULL -> ""
                else -> raw.toString()
            }.trim()
            if (id.isNotBlank() && id != "0") adminIds.add(id)
        }
    }
    val memberArr = root.optJSONArray("member_infos") ?: JSONArray()
    val members = ArrayList<GroupMemberInfo>(memberArr.length())
    var maleCount = 0
    var femaleCount = 0
    var unknownGenderCount = 0
    val titleCounts = LinkedHashMap<String, Int>()
    var selfNickFromMembers = ""
    val seenMemberIds = HashSet<String>()
    for (i in 0 until memberArr.length()) {
        val m = memberArr.optJSONObject(i) ?: continue
        val uid = m.str("uid").ifBlank { m.str("idstr") }.ifBlank { m.str("id") }.trim()
        if (uid.isBlank() || uid == "0" || !seenMemberIds.add(uid)) continue
        val name = m.str("screen_name").ifBlank { m.str("name") }.trim().ifBlank { "群成员" }
        val groupNick = sequenceOf(
            m.str("group_nick"),
            m.str("nick"),
            m.str("nickname"),
            m.str("card"),
            m.str("group_nickname"),
        ).firstOrNull { it.isNotBlank() && it != "null" }.orEmpty().trim()
        if (uid == ownUid && groupNick.isNotBlank()) selfNickFromMembers = groupNick
        val customTitle = sequenceOf(
            m.str("custom_title"),
            m.str("special_title"),
            m.str("member_title"),
            m.str("group_title"),
        ).firstOrNull { it.isNotBlank() && it != "null" }.orEmpty().trim()
        val activeTitle = sequenceOf(
            m.str("active_title"),
            m.str("title"),
            m.optJSONObject("title_info")?.str("title").orEmpty(),
            m.optJSONObject("member_title")?.str("title").orEmpty(),
            m.optJSONObject("badge")?.str("title").orEmpty(),
        ).firstOrNull { it.isNotBlank() && it != "null" }.orEmpty().trim()
        val resolvedTitle = customTitle.ifBlank { activeTitle }
        val titleKind = when {
            customTitle.isNotBlank() -> "custom"
            activeTitle.isNotBlank() -> "active"
            else -> ""
        }
        if (resolvedTitle.isNotBlank()) {
            titleCounts[resolvedTitle] = (titleCounts[resolvedTitle] ?: 0) + 1
        }
        val level = sequenceOf(
            m.int("level", 0),
            m.int("active_level", 0),
            m.int("group_level", 0),
        ).firstOrNull { it > 0 } ?: 0
        val joinTime = m.str("join_time").takeUnless { it == "null" || it == "0" }.orEmpty().trim()
        val avatar = normalizeSinaPictureUrl(
            m.str("avatar_large").ifBlank { m.str("profile_image_url") },
        ).ifBlank { m.str("profile_image_url") }
        val rawGender = m.str("gender").ifBlank { m.str("sex") }.trim().lowercase()
        val gender = when (rawGender) {
            "m", "1", "男" -> {
                maleCount++
                "m"
            }
            "f", "2", "女" -> {
                femaleCount++
                "f"
            }
            else -> {
                unknownGenderCount++
                ""
            }
        }
        val role = when {
            uid == ownerId -> 2
            uid in adminIds -> 1
            else -> 0
        }
        members.add(
            GroupMemberInfo(
                id = uid,
                name = name,
                avatar = avatar,
                gender = gender,
                verified = m.bool("verified"),
                verifiedType = m.int("verified_type", -1),
                role = role,
                groupNick = groupNick.takeUnless { it == name }.orEmpty(),
                title = resolvedTitle,
                titleKind = titleKind,
                level = level,
                joinTime = joinTime,
            ),
        )
    }
    members.sortWith(compareByDescending<GroupMemberInfo> { it.role }.thenByDescending { it.title.isNotBlank() }.thenByDescending { it.level })
    val memberCount = root.int("member_count", members.size).coerceAtLeast(members.size)
    val maxMemberCount = root.int("max_member", 0).let { if (it > 0) it else root.int("max_member_count", 0) }
    val shortNo = root.str("no").takeUnless { it == "null" || it == "0" }.orEmpty().trim()
    val affiTopicObj = root.optJSONObject("affi_topic")
    val linkedTopic = affiTopicObj?.let { obj ->
        obj.str("title").ifBlank { obj.str("name") }.ifBlank { obj.str("topic") }
    } ?: root.str("affi_topic").takeUnless { it == "null" || it.startsWith("{") || it.startsWith("[") }.orEmpty().trim()
    val linkedTopicContainerId = affiTopicObj?.let { obj ->
        obj.str("containerid")
            .ifBlank { obj.str("container_id") }
            .ifBlank { obj.str("page_id") }
            .ifBlank { obj.str("object_id") }
            .ifBlank { obj.str("id") }
    }.orEmpty().trim()
    val linkedTopicUrl = affiTopicObj?.let { obj ->
        obj.str("scheme").ifBlank { obj.str("url") }.ifBlank { obj.str("page_url") }
    }.orEmpty().trim()
    val bulletinObj = root.optJSONObject("bulletin")
    val bulletin = bulletinObj?.let { b ->
        b.str("content").ifBlank { b.str("text") }.ifBlank { b.str("title") }
    } ?: root.str("bulletin").takeUnless { it == "null" }.orEmpty()
    val bulletinAuthor = bulletinObj?.let { b ->
        b.str("author").ifBlank { b.str("screen_name") }.ifBlank { b.optJSONObject("user")?.str("screen_name").orEmpty() }
    }.orEmpty().trim()
    val bulletinTime = bulletinObj?.let { b ->
        b.str("create_time").ifBlank { b.str("time") }.ifBlank { b.str("updated_at") }
    }.orEmpty().trim()
    val firstAffiliation = root.optJSONArray("affiliation")?.opt(0)
    val affiliationFirstId = when (firstAffiliation) {
        is JSONObject -> firstAffiliation.str("id").ifBlank { firstAffiliation.str("uid") }
        null, JSONObject.NULL -> ""
        else -> firstAffiliation.toString()
    }.trim().takeUnless { it == "0" || it == "null" }.orEmpty()
    val affiliationName = (firstAffiliation as? JSONObject)?.str("screen_name")
        ?.ifBlank { firstAffiliation.str("name") }.orEmpty()
        .ifBlank { members.firstOrNull { it.id == affiliationFirstId }?.name.orEmpty() }
    val createTime = root.str("create_time").takeUnless { it == "null" || it == "0" }.orEmpty().trim()
    val groupUrl = root.str("group_url").takeUnless { it == "null" }.orEmpty().trim()
        .ifBlank { if (resolvedId.isNotBlank()) "https://weibo.com/p/230491$resolvedId" else "" }
    val myGroupNick = sequenceOf(
        root.str("self_nick"),
        root.str("my_nick"),
        root.str("user_nick"),
        selfNickFromMembers,
    ).firstOrNull { it.isNotBlank() && it != "null" }.orEmpty().trim()
    val allowEarlyMsg = if (root.has("allow_early_msg")) {
        root.int("allow_early_msg", 0) != 0 || root.bool("allow_early_msg", false)
    } else null
    val availableTypes = computeAvailableGroupSettingTypes(
        validateType = root.int("validate_type", 0),
        ownerId = ownerId,
        affiliationFirstId = affiliationFirstId,
        ownUid = ownUid,
    )
    return GroupDetailInfo(
        id = resolvedId,
        name = root.str("name").ifBlank { root.str("screen_name") }.trim().ifBlank { "群聊" },
        avatar = normalizeSinaPictureUrl(
            root.str("avatar_large").ifBlank { root.str("profile_image_url") }.ifBlank { root.str("avatar") },
        ).ifBlank { root.str("profile_image_url") },
        description = root.str("summary").takeUnless { it == "null" }.orEmpty()
            .ifBlank { root.str("description").takeUnless { it == "null" }.orEmpty() }.trim(),
        bulletin = bulletin.trim(),
        memberCount = memberCount,
        maxMemberCount = maxMemberCount,
        ownerId = ownerId,
        adminIds = adminIds,
        userCustomMsgSetting = root.str("user_custom_msg_setting").ifBlank { "0" },
        availableSettingTypes = availableTypes,
        members = members,
        maleCount = maleCount,
        femaleCount = femaleCount,
        unknownGenderCount = unknownGenderCount,
        membersTruncated = memberCount > members.size && members.isNotEmpty(),
        shortNo = shortNo,
        linkedTopic = linkedTopic,
        linkedTopicContainerId = linkedTopicContainerId,
        linkedTopicUrl = linkedTopicUrl,
        affiliationUid = affiliationFirstId,
        affiliationName = affiliationName,
        createTime = createTime,
        groupUrl = groupUrl,
        publicity = root.int("publicity", 0),
        validateType = root.int("validate_type", 0),
        groupType = root.int("group_type", 0),
        superGroupType = root.int("super_group_type", 0),
        affiJoinType = root.int("affi_join_type", 0),
        allowEarlyMsg = allowEarlyMsg,
        activeCount = root.int("active_count", 0),
        myGroupNick = myGroupNick,
        bulletinAuthor = bulletinAuthor,
        bulletinTime = bulletinTime,
        groupAdminScheme = root.str("groupadmin_scheme").takeUnless { it == "null" }.orEmpty().trim(),
        totalMemberTitles = titleCounts.values.sum(),
        titleStats = titleCounts.entries.sortedByDescending { it.value }.associate { it.key to it.value },
    )
}

internal fun parseWebImContacts(arr: JSONArray): List<MessageItem> {
    val out = ArrayList<MessageItem>(arr.length())
    for (i in 0 until arr.length()) {
        val entry = arr.optJSONObject(i) ?: continue
        val userObj = entry.optJSONObject("user")
        val dm = entry.optJSONObject("message") ?: entry.optJSONObject("direct_message")
        val user = User.from(userObj) ?: continue
        val numericId = user.id.toLongOrNull()
        if (numericId != null && numericId <= 0L) continue
        val userType = userObj?.int("type", 1) ?: 1
        if (userType !in 1..2) continue
        val folderId = dm?.str("folder_id").orEmpty()
        if (folderId.isNotBlank() && folderId != "0") continue
        val isGroup = userObj?.optJSONArray("members") != null ||
            (userObj?.int("max_member_count") ?: 0) > 0 ||
            userType == 2
        val gid = dm?.str("gid").orEmpty().ifBlank { if (isGroup) user.id else "" }
        val scheme = if (gid.isNotBlank()) {
            "/message/chat?gid=$gid"
        } else {
            "/message/chat?uid=${user.id}"
        }
        val msgId = dm?.str("idstr").orEmpty()
            .ifBlank { dm?.str("mid").orEmpty() }
            .ifBlank { dm?.str("id").orEmpty() }
            .ifBlank { user.id }
        val rawText = dm?.str("text").orEmpty()
            .ifBlank { dm?.str("content").orEmpty() }
            .ifBlank {
                if (dm?.int("type") == 499) {
                    runCatching { JSONObject(dm.str("msg")).str("content1") }.getOrNull().orEmpty()
                } else {
                    ""
                }.ifBlank { dm?.str("msg").orEmpty() }
            }
        val previewText = rawText.ifBlank {
            when (dm?.int("media_type")) {
                1 -> "[图片]"
                4 -> "[视频]"
                5 -> "[文件]"
                else -> ""
            }
        }
        val groupSetting = userObj?.str("user_custom_msg_setting").orEmpty()
            .ifBlank { entry.str("user_custom_msg_setting") }
        val isMuted = if (isGroup && groupSetting.isNotBlank()) {
            groupSetting != "0"
        } else {
            userObj?.int("remindSetting") == 1
        }
        val notices = if (isGroup) readSignificantGroupNotices(entry.optJSONArray("significant_msgs"), gid) else emptyMap()
        val msgMid = normalizeWebImRefId(dm?.opt("mid") ?: dm?.opt("id"))
        val groupNotice = notices[msgMid].orEmpty()
            .ifBlank { if (isGroup && dm != null) resolveNativeAirborneNotice(dm) else "" }
        val unread = entry.int("unread_count")
        val hasMention = unread > 0 && dm?.optJSONObject("group_chat_xinfo")?.int("at") == 1
        val fromUser = dm?.optJSONObject("from_user") ?: dm?.optJSONObject("sender")
        val senderName = if (isGroup) {
            dm?.str("sender_screen_name").orEmpty()
                .ifBlank { fromUser?.str("screen_name").orEmpty() }
                .ifBlank { fromUser?.str("name").orEmpty() }
        } else {
            ""
        }
        val bulletin = entry.optJSONObject("bulletin")?.let { b ->
            b.str("content").ifBlank { b.str("text") }.ifBlank { b.str("title") }
        } ?: entry.str("bulletin").takeUnless { it == "null" }.orEmpty()
        out.add(
            MessageItem(
                id = msgId,
                text = previewText,
                createdAt = dm?.str("created_at").orEmpty().ifBlank {
                    dm?.optLong("time", 0L)?.takeIf { it > 0L }?.let { (it * 1000L).toString() }.orEmpty()
                },
                user = user,
                unread = unread,
                scheme = scheme,
                gid = gid,
                isTop = entry.bool("is_top"),
                isMuted = isMuted,
                hasMention = hasMention,
                memberCount = userObj?.int("member_count") ?: 0,
                bulletin = bulletin.trim(),
                senderName = senderName.trim(),
                groupNotice = groupNotice,
            )
        )
    }
    return out
}

internal fun parseWebImChatPage(
    root: JSONObject,
    arr: JSONArray,
    isGroup: Boolean,
    conversationId: String,
    requestedCount: Int = 0,
): ChatPage {
    val notices = if (isGroup) readSignificantGroupNotices(root.optJSONArray("significant_msgs"), conversationId) else emptyMap()
    val messages = ArrayList<ChatMessage>(arr.length())
    val users = HashMap<String, User>()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        if (isChatBroadcastNotice(o)) continue
        val mid = normalizeWebImRefId(o.opt("mid") ?: o.opt("id"))
        ChatMessage.fromClient(o, noticeOverride = notices[mid].orEmpty())?.let { messages.add(it) }
        User.from(o.optJSONObject("sender"))?.let { u -> users[u.id] = u }
        User.from(o.optJSONObject("from_user"))?.let { u -> users[u.id] = u }
        User.from(o.optJSONObject("recipient"))?.let { u -> users[u.id] = u }
    }
    // 统一保证最新在前（index 0 落在 reverseLayout 底部）。
    if (messages.size >= 2) {
        val firstId = messages.first().id.toLongOrNull() ?: 0L
        val lastId = messages.last().id.toLongOrNull() ?: 0L
        if (firstId in 1 until lastId) messages.reverse()
    }
    val lastReadMid = normalizeWebImRefId(root.opt("last_read_mid"))
    val hasMore = if (requestedCount > 0) arr.length() >= requestedCount else arr.length() > 0
    return ChatPage(
        messages = messages,
        users = users,
        title = "",
        total = messages.size,
        lastReadMid = lastReadMid,
        hasMore = hasMore,
    )
}

internal fun buildWebImDeleteConversationRequest(
    uid: String,
    gid: String,
): Pair<String, Map<String, String>> {
    val cleanGid = gid.trim()
    val cleanUid = uid.trim()
    return if (cleanGid.isNotBlank()) {
        "https://api.weibo.com/webim/groupchat/delete_message.json" to linkedMapOf(
            "id" to cleanGid,
            "keep_entrance" to "0",
            "source" to WEBIM_SOURCE,
        )
    } else {
        "https://api.weibo.com/webim/2/direct_messages/destroy_batch.json" to linkedMapOf(
            "uid" to cleanUid,
            "source" to WEBIM_SOURCE,
        )
    }
}

internal fun buildWebImDeletePublicConversationRequest(
    uid: String,
): Pair<String, Map<String, String>> =
    "https://api.weibo.com/webim/2/direct_messages/public/destroy_batch.json" to linkedMapOf(
        "uid" to uid.trim(),
        "source" to WEBIM_SOURCE,
    )

internal fun buildWebImDeleteMessageRequest(
    messageId: String,
    gid: String,
): Pair<String, Map<String, String>> {
    val cleanMid = messageId.trim()
    val cleanGid = gid.trim()
    return if (cleanGid.isNotBlank()) {
        "https://api.weibo.com/webim/groupchat/delete_message.json" to linkedMapOf(
            "id" to cleanGid,
            "mid" to cleanMid,
            "source" to WEBIM_SOURCE,
        )
    } else {
        "https://api.weibo.com/webim/2/direct_messages/destroy.json" to linkedMapOf(
            "id" to cleanMid,
            "source" to WEBIM_SOURCE,
        )
    }
}

internal fun buildWebImRecallMessageRequest(
    messageId: String,
    gid: String,
): Pair<String, Map<String, String>> {
    val cleanMid = messageId.trim()
    val cleanGid = gid.trim()
    return if (cleanGid.isNotBlank()) {
        "https://api.weibo.com/webim/groupchat/recall.json" to linkedMapOf(
            "gid" to cleanGid,
            "mid" to cleanMid,
            "source" to WEBIM_SOURCE,
        )
    } else {
        "https://api.weibo.com/webim/2/direct_messages/recall.json" to linkedMapOf(
            "id" to cleanMid,
            "source" to WEBIM_SOURCE,
        )
    }
}

internal fun isWebImRecallExpiredError(message: String?): Boolean {
    val normalized = message?.trim().orEmpty()
    return normalized == "只能撤销三分钟之内的消息" ||
        normalized.equals("recall msg not allowed, over 3 mins!", ignoreCase = true)
}

internal fun normalizeWebImRecallError(error: Throwable): Throwable {
    if (error is ApiException && isWebImRecallExpiredError(error.message)) {
        return ApiException("无法撤回超过 3 分钟的消息", error.errno)
    }
    return error
}

internal fun parseWebImRecallResponse(
    root: JSONObject,
    defaultMessage: String = "撤回失败",
): String {
    val errCode = root.int("error_code", 0)
    val errMsg = root.str("error").trim()
    if (errCode != 0 || errMsg.isNotBlank()) {
        val friendly = if (isWebImRecallExpiredError(errMsg)) {
            "无法撤回超过 3 分钟的消息"
        } else {
            errMsg.ifBlank { "$defaultMessage（$errCode）" }
        }
        throw ApiException(friendly, errCode.takeIf { it != 0 }?.toString())
    }
    if (!root.keys().hasNext()) {
        throw ApiException(defaultMessage)
    }
    if (root.has("ok") && root.optInt("ok", 1) != 1) {
        throw ApiException(root.str("msg").ifBlank { defaultMessage })
    }
    if (root.has("result") && !root.optBoolean("result", true)) {
        throw ApiException(root.str("msg").ifBlank { defaultMessage })
    }
    val rawRecallText = root.optJSONObject("info")?.str("recall_text").orEmpty()
        .ifBlank { root.str("recall_text") }
        .trim()
        .removeSuffix("。")
    return rawRecallText.ifBlank { "你撤回了一条消息" }
}

internal fun shouldFallbackFromContainerDelete(
    error: Throwable,
    isAppkey: (Throwable) -> Boolean,
): Boolean {
    if (isAppkey(error)) return true
    if (error is ApiHttpException && error.code in setOf(404, 405, 501, 502, 503)) return true
    val errno = (error as? ApiException)?.errno
    return errno in setOf("10008", "10014", "10020")
}

internal fun ensureDirectMessageDeleteOk(
    root: JSONObject,
    defaultMessage: String,
    requireNonEmptyItems: Boolean = false,
) {
    val errCode = root.int("error_code", 0)
    val errMsg = root.str("error").trim()
    if (errCode != 0 || errMsg.isNotBlank()) {
        throw ApiException(errMsg.ifBlank { "$defaultMessage（$errCode）" }, errCode.takeIf { it != 0 }?.toString())
    }
    if (!root.keys().hasNext()) {
        throw ApiException(defaultMessage)
    }
    if (root.has("ok") && root.optInt("ok", 1) != 1) {
        throw ApiException(root.str("msg").ifBlank { defaultMessage })
    }
    if (root.has("result") && !root.optBoolean("result", true)) {
        throw ApiException(root.str("msg").ifBlank { defaultMessage })
    }
    if (requireNonEmptyItems && root.has("items") && root.optJSONArray("items")?.length() == 0) {
        throw ApiException(defaultMessage)
    }
}

internal fun preferredDirectMessageDeleteError(
    primary: Throwable?,
    fallback: Throwable,
    isAppkey: (Throwable) -> Boolean,
    defaultMessage: String,
): Throwable {
    if (fallback is ApiException && !isAppkey(fallback)) return fallback
    if (primary is ApiException && !isAppkey(primary)) return primary
    return if (fallback.message?.isNotBlank() == true) fallback else ApiException(defaultMessage)
}

internal fun shouldOfferLocalConversationDelete(error: Throwable, gid: String): Boolean {
    if (gid.trim().isBlank()) return false
    val message = error.message.orEmpty()
    return message.contains("群不存在") || message.contains("群聊不存在")
}

internal data class ProfileSearchQuery(
    val query: String = "",
    val startMillis: Long? = null,
    val endMillis: Long? = null,
    val originalOnly: Boolean = false,
    val serverFeature: Int? = null,
)

internal data class SearchProfileCursorState(
    val page: Int = 1,
    val overrideEndSec: Long? = null,
    val prevSignature: String = "",
)

internal fun parseSearchProfileCursor(cursor: String?): SearchProfileCursorState? {
    if (cursor.isNullOrBlank()) return SearchProfileCursorState()
    if (!cursor.startsWith("sp:")) return null
    val parts = cursor.split(':', limit = 4)
    val page = parts.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: return null
    val endSec = parts.getOrNull(2)?.takeIf { it.isNotBlank() }?.toLongOrNull()
    val prevSig = parts.getOrNull(3).orEmpty()
    return SearchProfileCursorState(page = page, overrideEndSec = endSec, prevSignature = prevSig)
}

internal fun encodeSearchProfileCursor(
    page: Int,
    overrideEndSec: Long? = null,
    prevSignature: String = "",
): String = "sp:$page:${overrideEndSec?.toString().orEmpty()}:$prevSignature"

internal fun buildSearchProfileParams(
    uid: String,
    search: ProfileSearchQuery,
    page: Int = 1,
    overrideEndSec: Long? = null,
): LinkedHashMap<String, String?> {
    val params = LinkedHashMap<String, String?>()
    params["uid"] = uid
    params["page"] = page.coerceAtLeast(1).toString()
    val keyword = search.query.trim()
    if (keyword.isNotEmpty()) {
        params["q"] = keyword
    }
    val startSec = search.startMillis?.let { it / 1000L }
    if (startSec != null) {
        params["starttime"] = startSec.toString()
    }
    val baseEndSec = search.endMillis?.let { (it / 1000L) - 1L }
    val effectiveEndSec = overrideEndSec ?: baseEndSec
    if (effectiveEndSec != null) {
        params["endtime"] = effectiveEndSec.toString()
    }
    params["hasori"] = "1"
    params["hasret"] = if (search.originalOnly) "0" else "1"
    when (search.serverFeature) {
        3 -> {
            params["hastext"] = "0"
            params["haspic"] = "0"
            params["hasvideo"] = "1"
            params["hasmusic"] = "0"
        }
        2 -> {
            params["hastext"] = "0"
            params["haspic"] = "1"
            params["hasvideo"] = "0"
            params["hasmusic"] = "0"
        }
        else -> {
            params["hastext"] = "1"
            params["haspic"] = "1"
            params["hasvideo"] = "1"
            params["hasmusic"] = "1"
        }
    }
    return params
}

internal fun searchProfilePageSignature(items: List<Status>): String =
    if (items.isEmpty()) "" else "${items.first().id}_${items.last().id}"

internal fun oldestStatusEpochSec(items: List<Status>): Long? =
    items.asSequence()
        .mapNotNull { status ->
            parseWeiboTimeMillis(status.createdAt).takeIf { it > 0L }?.div(1000L)
        }
        .minOrNull()

internal suspend fun resolveSearchProfilePage(
    search: ProfileSearchQuery,
    cursorState: SearchProfileCursorState,
    firstTry: List<Status>,
    fetchWithShrinkEnd: suspend (Long) -> List<Status>?,
): FeedPage? {
    if (firstTry.isEmpty()) return FeedPage(emptyList(), null)
    val startSec = search.startMillis?.div(1000L)
    val sig = searchProfilePageSignature(firstTry)
    val repeatedPage = cursorState.page > 1 &&
        cursorState.overrideEndSec == null &&
        cursorState.prevSignature.isNotBlank() &&
        sig == cursorState.prevSignature
    if (repeatedPage) {
        val baseEndSec = search.endMillis?.let { (it / 1000L) - 1L }
        val oldestMinusOne = oldestStatusEpochSec(firstTry)?.minus(1L)
            ?: return FeedPage(emptyList(), null)
        val shrinkEndSec = if (baseEndSec != null) minOf(oldestMinusOne, baseEndSec) else oldestMinusOne
        if (startSec != null && shrinkEndSec < startSec) {
            return FeedPage(emptyList(), null)
        }
        val retried = fetchWithShrinkEnd(shrinkEndSec) ?: return null
        if (retried.isEmpty()) return FeedPage(emptyList(), null)
        val retriedSig = searchProfilePageSignature(retried)
        if (retriedSig == sig) return FeedPage(emptyList(), null)
        val nextShrink = oldestStatusEpochSec(retried)?.minus(1L)?.let { minOf(it, shrinkEndSec - 1L) }
        val nextCursor = if (nextShrink != null && (startSec == null || nextShrink >= startSec)) {
            encodeSearchProfileCursor(page = 1, overrideEndSec = nextShrink, prevSignature = retriedSig)
        } else {
            null
        }
        return FeedPage(retried, nextCursor)
    }

    val nextCursor = if (cursorState.overrideEndSec != null) {
        val nextShrink = oldestStatusEpochSec(firstTry)?.minus(1L)
            ?.let { minOf(it, cursorState.overrideEndSec - 1L) }
        if (nextShrink != null && (startSec == null || nextShrink >= startSec)) {
            encodeSearchProfileCursor(page = 1, overrideEndSec = nextShrink, prevSignature = sig)
        } else {
            null
        }
    } else {
        encodeSearchProfileCursor(page = cursorState.page + 1, overrideEndSec = null, prevSignature = sig)
    }
    return FeedPage(firstTry, nextCursor)
}

private fun staticPhotoDedupKey(pic: Pic): String =
    pic.resolvedPicId().ifBlank { canonicalMediaUrl(pic.large.ifBlank { pic.thumb }) }

internal fun mergeMultiVideoPicEntries(base: List<Pic>, extra: List<Pic>): List<Pic> {
    val cleanBase = dedupeStatusPics(base)
    val cleanExtra = dedupeStatusPics(extra)
    if (cleanExtra.isEmpty()) return cleanBase
    if (cleanBase.isEmpty()) return cleanExtra
    val extraVideos = cleanExtra.filter { it.isVideo }
    val byFid = HashMap<String, Pic>(extraVideos.size)
    val byUrl = HashMap<String, Pic>(extraVideos.size)
    val byCover = HashMap<String, Pic>(extraVideos.size)
    extraVideos.forEach { pic ->
        val fid = pic.resolvedVideoFid()
        if (fid.isNotBlank() && fid !in byFid) byFid[fid] = pic
        val urlKey = canonicalMediaUrl(pic.videoUrl)
        if (urlKey.isNotBlank() && urlKey !in byUrl) byUrl[urlKey] = pic
        val coverKey = canonicalVideoCoverKey(pic.large.ifBlank { pic.thumb })
        if (coverKey.isNotBlank() && coverKey !in byCover) byCover[coverKey] = pic
    }
    var videoIndex = -1
    val merged = cleanBase.map { pic ->
        if (!pic.isVideo) return@map pic
        videoIndex++
        val fid = pic.resolvedVideoFid()
        val urlKey = canonicalMediaUrl(pic.videoUrl)
        val coverKey = canonicalVideoCoverKey(pic.large.ifBlank { pic.thumb })
        val positional = extraVideos.getOrNull(videoIndex)?.takeIf { candidate ->
            val candidateFid = candidate.resolvedVideoFid()
            fid.isBlank() || candidateFid.isBlank() || fid == candidateFid
        }
        val match = (if (fid.isNotBlank()) byFid[fid] else null)
            ?: (if (urlKey.isNotBlank()) byUrl[urlKey] else null)
            ?: (if (coverKey.isNotBlank()) byCover[coverKey] else null)
            ?: positional
        if (match == null) pic else mergeDuplicateVideoPic(pic, match)
    }
    val basePhotoKeys = merged.filterNot { it.isVideo }.mapNotNull {
        staticPhotoDedupKey(it).takeIf(String::isNotBlank)
    }.toHashSet()
    val missingPhotos = cleanExtra.filter { pic ->
        !pic.isVideo && staticPhotoDedupKey(pic).let { it.isBlank() || it !in basePhotoKeys }
    }
    return dedupeStatusPics(if (missingPhotos.isEmpty()) merged else merged + missingPhotos)
}

internal fun absorbMultiVideoPicCandidate(
    currentBest: List<Pic>,
    rawIncoming: List<Pic>,
    scoreOf: (List<Pic>) -> Int = { list ->
        videoCoverCount(list) * 1_000_000 +
            list.count { it.isVideo && it.durationSec > 0 } * 1_000 +
            list.count { it.isVideo }
    },
): List<Pic> {
    val pics = dedupeStatusPics(rawIncoming)
    if (pics.isEmpty()) return currentBest
    if (currentBest.isEmpty()) return pics
    val incomingVideos = pics.count { it.isVideo }
    val currentVideos = currentBest.count { it.isVideo }
    val incomingPhotos = pics.count { !it.isVideo }
    val currentPhotos = currentBest.count { !it.isVideo }
    return when {
        incomingVideos > currentVideos -> mergeMultiVideoPicEntries(pics, currentBest)
        incomingVideos == currentVideos && incomingPhotos >= currentPhotos && scoreOf(pics) > scoreOf(currentBest) ->
            mergeMultiVideoPicEntries(pics, currentBest)
        else -> mergeMultiVideoPicEntries(currentBest, pics)
    }
}

internal fun findGroupIdByTitle(root: JSONObject?, vararg titles: String): String? {
    val groups = root?.optJSONArray("groups") ?: return null
    for (wanted in titles) {
        for (i in 0 until groups.length()) {
            val items = groups.optJSONObject(i)?.optJSONArray("group") ?: continue
            for (j in 0 until items.length()) {
                val item = items.optJSONObject(j) ?: continue
                val label = item.str("title").ifBlank { item.str("name") }
                if (label == wanted) {
                    val id = item.str("gid")
                        .ifBlank { item.str("list_id") }
                        .ifBlank { item.str("idstr") }
                        .ifBlank { item.str("id") }
                    if (id.isNotBlank()) return id
                }
            }
        }
    }
    return null
}

internal fun withPrefixedCursor(page: FeedPage, prefix: String): FeedPage {
    val cursor = page.sinceId?.takeIf { it.isNotBlank() } ?: return page
    return if (cursor.startsWith(prefix)) page else page.copy(sinceId = "$prefix$cursor")
}

internal fun withSpecialDesktopCursor(page: FeedPage): FeedPage =
    withPrefixedCursor(page, SPECIAL_DESKTOP_CURSOR_PREFIX)

internal fun mergeFeedPagesDescending(primary: FeedPage, extraItems: List<Status>): FeedPage {
    if (extraItems.isEmpty()) return primary
    val merged = LinkedHashMap<String, Status>(primary.items.size + extraItems.size)
    primary.items.forEach { merged.putIfAbsent(it.id, it) }
    extraItems.forEach { merged.putIfAbsent(it.id, it) }
    val sorted = merged.values.sortedByDescending { it.id.toLongOrNull() ?: 0L }
    return FeedPage(sorted, primary.sinceId)
}

internal fun collectStatusAuthorIds(statuses: JSONArray?, into: MutableSet<String>) {
    if (statuses == null) return
    for (i in 0 until statuses.length()) {
        val user = statuses.optJSONObject(i)?.optJSONObject("user") ?: continue
        val uid = user.str("idstr").ifBlank { user.str("id") }
        if (uid.isNotBlank()) into.add(uid)
    }
}
