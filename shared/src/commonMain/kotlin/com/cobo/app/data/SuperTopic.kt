package com.cobo.app.data

import com.cobo.app.platform.putIfAbsent

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.formatDecimal
import com.cobo.app.platform.parseUrlHost
import com.cobo.app.platform.parseUrlPath
import com.cobo.app.platform.urlDecode
import com.cobo.app.platform.urlEncode

private class SuperTopicParsedUri(raw: String) {
    val scheme: String?
    val host: String?
    val rawUserInfo: String?
    val port: Int
    val path: String?
    val rawPath: String?
    val rawQuery: String?
    val rawFragment: String?

    init {
        val schemeIdx = raw.indexOf("://")
        scheme = if (schemeIdx > 0) raw.substring(0, schemeIdx) else null
        val afterScheme = if (schemeIdx > 0) raw.substring(schemeIdx + 3) else raw
        val hashIdx = afterScheme.indexOf('#')
        val withoutFrag = if (hashIdx >= 0) afterScheme.substring(0, hashIdx) else afterScheme
        rawFragment = if (hashIdx >= 0) afterScheme.substring(hashIdx + 1).ifBlank { null } else null
        val queryIdx = withoutFrag.indexOf('?')
        val authorityAndPath = if (queryIdx >= 0) withoutFrag.substring(0, queryIdx) else withoutFrag
        rawQuery = if (queryIdx >= 0) withoutFrag.substring(queryIdx + 1).ifBlank { null } else null
        val slashIdx = authorityAndPath.indexOf('/')
        val authority = if (slashIdx >= 0) authorityAndPath.substring(0, slashIdx) else authorityAndPath
        val rawPathStr = if (slashIdx >= 0) authorityAndPath.substring(slashIdx) else ""
        val atIdx = authority.lastIndexOf('@')
        rawUserInfo = if (atIdx >= 0) authority.substring(0, atIdx) else null
        val hostPort = if (atIdx >= 0) authority.substring(atIdx + 1) else authority
        val colonIdx = hostPort.lastIndexOf(':')
        if (colonIdx >= 0) {
            host = hostPort.substring(0, colonIdx).ifBlank { null }
            port = hostPort.substring(colonIdx + 1).toIntOrNull() ?: -2
        } else {
            host = hostPort.ifBlank { null }
            port = -1
        }
        rawPath = rawPathStr.ifBlank { null }
        path = rawPath?.let { strictPercentDecode(it) }
    }
}

private fun strictPercentDecode(input: String): String {
    val out = ByteArray(input.length)
    var outLen = 0
    var i = 0
    while (i < input.length) {
        val ch = input[i]
        when {
            ch == '%' -> {
                if (i + 2 >= input.length) throw IllegalArgumentException("Malformed percent escape")
                val hi = input[i + 1].digitToIntOrNull(16) ?: throw IllegalArgumentException("Malformed hex")
                val lo = input[i + 2].digitToIntOrNull(16) ?: throw IllegalArgumentException("Malformed hex")
                out[outLen++] = ((hi shl 4) or lo).toByte()
                i += 3
            }
            ch == '+' -> {
                out[outLen++] = ' '.code.toByte()
                i++
            }
            ch.code < 0x80 -> {
                out[outLen++] = ch.code.toByte()
                i++
            }
            else -> {
                val utf8 = ch.toString().encodeToByteArray()
                // Rare non-ASCII literal in query: handle cleanly via StringBuilder fallback
                return strictPercentDecodeUtf8(input)
            }
        }
    }
    return out.decodeToString(0, outLen)
}

private fun strictPercentDecodeUtf8(input: String): String {
    val bytes = ArrayList<Byte>(input.length)
    var i = 0
    while (i < input.length) {
        val ch = input[i]
        when {
            ch == '%' -> {
                if (i + 2 >= input.length) throw IllegalArgumentException("Malformed percent escape")
                val hi = input[i + 1].digitToIntOrNull(16) ?: throw IllegalArgumentException("Malformed hex")
                val lo = input[i + 2].digitToIntOrNull(16) ?: throw IllegalArgumentException("Malformed hex")
                bytes.add(((hi shl 4) or lo).toByte())
                i += 3
            }
            ch == '+' -> {
                bytes.add(' '.code.toByte())
                i++
            }
            else -> {
                for (b in ch.toString().encodeToByteArray()) bytes.add(b)
                i++
            }
        }
    }
    return bytes.toByteArray().decodeToString()
}

enum class SuperTopicTabKind {
    Feed,
    SortTime,
    Recommend,
    Soul,
    Official,
    Album,
    Video,
    Detail,
    Tag,
}

data class SuperTopicTab(
    val id: String,
    val label: String,
    val containerId: String,
    val kind: SuperTopicTabKind,
)

data class SuperTopicInfo(
    val containerId: String,
    val title: String,
    val description: String,
    val avatar: String = "",
    val readCount: String = "",
    val postCount: String = "",
    val fanCount: String = "",
)

data class SuperTopicPage(
    val info: SuperTopicInfo,
    val items: List<Status>,
    val nextCursor: String?,
    val tabs: List<SuperTopicTab> = emptyList(),
)

private val superTopicContainer = Regex("100808[0-9a-fA-F]{32}")
private val superTopicCount = Regex("(阅读|帖子|粉丝)([0-9]+(?:\\.[0-9]+)?[万亿千]?\\+?)(?=阅读|帖子|粉丝|$)")
private val superTopicVideoMid = Regex("(?:mid=|status/)([0-9]+)")

private fun normalizedSuperTopicId(value: String): String? =
    value.removeSuffix("_-_feed").takeIf { superTopicContainer.matches(it) }?.lowercase()

fun defaultSuperTopicTabs(baseContainerId: String): List<SuperTopicTab> {
    val id = normalizedSuperTopicId(baseContainerId.trim()) ?: baseContainerId.trim().lowercase()
    return listOf(
        SuperTopicTab("feed", "最新评论", "${id}_-_feed", SuperTopicTabKind.Feed),
        SuperTopicTab("sort_time", "最新发帖", "${id}_-_sort_time", SuperTopicTabKind.SortTime),
        SuperTopicTab("recommend", "热门", "${id}_-_recommend", SuperTopicTabKind.Recommend),
        SuperTopicTab("soul", "精华", "${id}_-_soul", SuperTopicTabKind.Soul),
    )
}

internal fun superTopicTabKind(containerId: String, channelId: String = ""): SuperTopicTabKind {
    val lower = containerId.lowercase()
    return when {
        lower.endsWith("_-_feed") || channelId == "feed" -> SuperTopicTabKind.Feed
        lower.endsWith("_-_sort_time") -> SuperTopicTabKind.SortTime
        lower.endsWith("_-_recommend") -> SuperTopicTabKind.Recommend
        lower.endsWith("_-_soul") -> SuperTopicTabKind.Soul
        lower.endsWith("_-_official") || channelId == "official" -> SuperTopicTabKind.Official
        lower.endsWith("_-_album") || channelId == "album" -> SuperTopicTabKind.Album
        lower.endsWith("_-_video") || channelId == "video" -> SuperTopicTabKind.Video
        lower.endsWith("_-_detail") || channelId == "detail" -> SuperTopicTabKind.Detail
        else -> SuperTopicTabKind.Tag
    }
}

/** Resolve only known supertopic links. Ordinary topic/search links keep their existing route. */
fun superTopicId(raw: String): String? {
    val value = raw.trim()
    if (superTopicContainer.matches(value)) return value.lowercase()
    val uriInput = if (value.startsWith("//")) "https:$value" else value
    val uri = runCatching { SuperTopicParsedUri(uriInput) }.getOrNull() ?: return null
    if (uri.rawUserInfo != null || uri.port != -1) return null
    val scheme = uri.scheme?.lowercase() ?: return null
    val host = uri.host?.lowercase() ?: return null
    val path = uri.rawPath.orEmpty()
    val isWeiboPageHost = host == "weibo.com" || host == "www.weibo.com" || host == "m.weibo.cn" || host == "weibo.cn"
    val desktopId = if ((scheme == "https" || scheme == "http") && isWeiboPageHost) {
        when {
            path.startsWith("/page/") -> normalizedSuperTopicId(path.removePrefix("/page/")) ?: return null
            path.startsWith("/p/") && path != "/p/index" -> {
                val tail = path.removePrefix("/p/")
                val idSeg = tail.substringBefore('/')
                val rest = tail.substringAfter('/', "").trimEnd('/')
                if (rest.isNotEmpty() && rest != "super_index" && rest != "home") return null
                normalizedSuperTopicId(idSeg) ?: return null
            }
            else -> null
        }
    } else null
    when (scheme) {
        "https", "http" -> {
            if (uri.rawFragment != null) return null
            if (desktopId == null && (!isWeiboPageHost || path != "/p/index")) return null
        }
        "sinaweibo" -> {
            if (host != "pageinfo" || path.isNotEmpty() || uri.rawFragment != null) return null
        }
        "intent" -> {
            if (host != "pageinfo" || path.isNotEmpty()) return null
            val parts = uri.rawFragment?.split(';') ?: return null
            if (parts.firstOrNull() != "Intent" || parts.lastOrNull() != "end" ||
                parts.count { it == "scheme=sinaweibo" } != 1 ||
                parts.any { it.startsWith("scheme=") && it != "scheme=sinaweibo" }
            ) return null
        }
        else -> return null
    }
    val params = runCatching {
        uri.rawQuery.orEmpty().split('&').map { part ->
            val pair = part.split('=', limit = 2)
            strictPercentDecode(pair[0]) to
                strictPercentDecode(pair.getOrElse(1) { "" })
        }
    }.getOrNull() ?: return null
    val ids = params.filter { it.first == "containerid" || (scheme == "sinaweibo" && it.first == "pageid") }
    if (desktopId != null) {
        if (ids.size > 1) return null
        if (ids.isNotEmpty() && normalizedSuperTopicId(ids.single().second) != desktopId) return null
        return desktopId
    }
    if (ids.size != 1) return null
    return normalizedSuperTopicId(ids.single().second)
}

/** pageInfo identity is mandatory, including on an empty or final page. */
fun parseSuperTopic(root: JSONObject, expectedContainerId: String): SuperTopicPage =
    parseSuperTopicInternal(root, expectedContainerId, tabContainerId = null, currentPage = 1)

/** Parses any supertopic channel/sub-tab (`_-_feed`, `_-_sort_time`, `_-_recommend`, `_-_soul`, `_-_official`, `_-_album`, `_-_video`, tag channels). */
fun parseSuperTopicTab(
    root: JSONObject,
    expectedContainerId: String,
    tabContainerId: String,
    currentPage: Int = 1,
): SuperTopicPage =
    parseSuperTopicInternal(root, expectedContainerId, tabContainerId = tabContainerId, currentPage = currentPage)

/** 容器端 `api.weibo.cn/2/page` 直接返回 `{pageInfo, cards, ...}`，包成同一结构复用解析。 */
fun parseContainerSuperTopic(
    root: JSONObject,
    expectedContainerId: String,
    tabContainerId: String,
    currentPage: Int = 1,
): SuperTopicPage {
    val wrapped = JSONObject().put("ok", 1).put("data", root)
    return if (tabContainerId.equals("${normalizedSuperTopicId(expectedContainerId)}_-_feed", ignoreCase = true)) {
        parseSuperTopic(wrapped, expectedContainerId)
    } else {
        parseSuperTopicTab(wrapped, expectedContainerId, tabContainerId, currentPage)
    }
}

private fun parseSuperTopicInternal(
    root: JSONObject,
    expectedContainerId: String,
    tabContainerId: String?,
    currentPage: Int,
): SuperTopicPage {
    val expected = normalizedSuperTopicId(expectedContainerId)
        ?: throw ApiException("无效的超话地址")
    if (root.optInt("ok", 0) == -100) throw ApiException("超话需要登录后查看", "-100")
    if (root.optInt("ok", 0) != 1) throw ApiException("超话加载失败")
    val data = root.optJSONObject("data") ?: throw ApiException("超话数据缺失")
    val page = data.optJSONObject("pageInfo") ?: throw ApiException("超话信息缺失")
    val actualCid = page.str("containerid").trim().lowercase()
    val validIdentity = if (tabContainerId == null) {
        normalizedSuperTopicId(actualCid) == expected
    } else {
        val expectedTab = tabContainerId.trim().lowercase()
        actualCid == expectedTab ||
            (expectedTab == "${expected}_-_feed" && actualCid == expected) ||
            actualCid.startsWith("${expected}_-_") ||
            actualCid.startsWith("${expected}__")
    }
    if (!validIdentity) throw ApiException("超话身份校验失败")
    val title = page.str("page_title").trim()
    if (title.isBlank()) throw ApiException("超话名称缺失")
    val items = LinkedHashMap<String, Status>()
    collectSuperTopicCards(data.optJSONArray("cards"), items)
    val rawSince = page.str("since_id").trim()
    val cursor = if (tabContainerId == null) {
        // Read as a string directly. These numeric cursors exceed Int and must never pass through Double.
        rawSince.takeIf { it.matches(Regex("[0-9]+")) && it.any { digit -> digit != '0' } }
    } else {
        resolveSuperTopicTabCursor(rawSince, tabContainerId, items.size, currentPage)
    }
    val counts = LinkedHashMap<String, String>()
    val descriptions = page.optJSONArray("desc_more")
    if (descriptions != null) {
        for (i in 0 until descriptions.length()) {
            val text = (descriptions.opt(i) as? String)?.replace(Regex("[\\s\u3000]+"), "") ?: continue
            for (match in superTopicCount.findAll(text)) {
                counts.putIfAbsent(match.groupValues[1], match.groupValues[2])
            }
        }
    }
    val tabs = extractSuperTopicTabs(data, page, expected)
    return SuperTopicPage(
        info = SuperTopicInfo(
            containerId = expected,
            title = title,
            description = page.str("desc"),
            avatar = page.str("portrait_hd").ifBlank { page.str("portrait") },
            readCount = counts["阅读"].orEmpty(),
            postCount = counts["帖子"] ?: page.str("total").takeIf { it.matches(Regex("[0-9]+")) }.orEmpty(),
            fanCount = counts["粉丝"].orEmpty(),
        ),
        items = items.values.toList(),
        nextCursor = cursor,
        tabs = tabs,
    )
}

private fun resolveSuperTopicTabCursor(
    rawSince: String,
    tabContainerId: String,
    itemCount: Int,
    currentPage: Int,
): String? {
    if (itemCount <= 0) return null
    if (rawSince.isBlank() || rawSince.equals("null", ignoreCase = true) || rawSince.startsWith("-")) return null
    if (rawSince.all { it == '0' }) return null
    if (tabContainerId.lowercase().endsWith("_-_recommend") && rawSince == "1") {
        return "page:${currentPage + 1}"
    }
    return rawSince
}

internal fun extractSuperTopicTabs(
    data: JSONObject,
    page: JSONObject,
    expectedContainerId: String,
): List<SuperTopicTab> {
    val result = LinkedHashMap<String, SuperTopicTab>()
    fun addTab(id: String, name: String, containerId: String) {
        val label = name.trim()
        val cid = containerId.trim()
        val lower = cid.lowercase()
        if (label.isBlank() || cid.isBlank()) return
        if (!lower.startsWith(expectedContainerId)) return
        result.putIfAbsent(
            lower,
            SuperTopicTab(
                id = id.ifBlank { cid },
                label = label,
                containerId = cid,
                kind = superTopicTabKind(lower, id),
            ),
        )
    }

    val cards = data.optJSONArray("cards")
    if (cards != null) {
        for (i in 0 until cards.length()) {
            val card = cards.optJSONObject(i) ?: continue
            val group = card.optJSONArray("card_group") ?: continue
            for (j in 0 until group.length()) {
                val sub = group.optJSONObject(j) ?: continue
                if (sub.str("itemid") != "page_feed_child_tab" && sub.str("card_type") != "121") continue
                val filters = sub.optJSONArray("filter_group") ?: continue
                for (k in 0 until filters.length()) {
                    val f = filters.optJSONObject(k) ?: continue
                    val cid = f.str("containerid")
                    addTab(cid.substringAfter("_-_", "feed"), f.str("name"), cid)
                }
            }
        }
    }

    if (result.isEmpty()) {
        for (tab in defaultSuperTopicTabs(expectedContainerId)) {
            result.putIfAbsent(tab.containerId.lowercase(), tab)
        }
    }

    val headCards = page.optJSONArray("cardlist_head_cards")
    if (headCards != null) {
        for (i in 0 until headCards.length()) {
            val hc = headCards.optJSONObject(i) ?: continue
            val channels = hc.optJSONArray("channel_list") ?: continue
            for (j in 0 until channels.length()) {
                val ch = channels.optJSONObject(j) ?: continue
                val chId = ch.str("id")
                val cid = ch.str("containerid")
                if (chId == "feed" || cid.lowercase() == "${expectedContainerId}_-_feed") continue
                addTab(chId, ch.str("name"), cid)
            }
        }
    }
    return result.values.toList()
}

private fun collectSuperTopicCards(cards: JSONArray?, items: MutableMap<String, Status>) {
    if (cards == null) return
    for (i in 0 until cards.length()) {
        val card = cards.optJSONObject(i) ?: continue
        card.optJSONObject("mblog")?.takeUnless { it.isPromotedStatus() }
            ?.let { Status.from(it)?.let { status -> items.putIfAbsent(status.id, status) } }
        val cardType = card.str("card_type")
        if (cardType == "47") {
            val pics = card.optJSONArray("pics")
            if (pics != null) {
                for (p in 0 until pics.length()) {
                    val picObj = pics.optJSONObject(p) ?: continue
                    picObj.optJSONObject("mblog")?.takeUnless { it.isPromotedStatus() }
                        ?.let { Status.from(it)?.let { status -> items.putIfAbsent(status.id, status) } }
                }
            }
        } else if (cardType == "52") {
            val videoItems = card.optJSONArray("items")
            if (videoItems != null) {
                for (v in 0 until videoItems.length()) {
                    val item = videoItems.optJSONObject(v) ?: continue
                    superTopicVideoStatus(item)?.let { items.putIfAbsent(it.id, it) }
                }
            }
        } else {
            superTopicWboxCardStatus(card)?.let { items.putIfAbsent(it.id, it) }
        }
        collectSuperTopicCards(card.optJSONArray("card_group"), items)
    }
}

private fun superTopicWboxCardStatus(card: JSONObject): Status? {
    val scheme = card.str("scheme").trim()
    if (!com.cobo.app.ui.isWeiboWboxLink(scheme)) return null
    val pic = normalizeWeiboMediaUrl(
        card.str("pic")
            .ifBlank { card.str("item_pic") }
            .ifBlank { card.optJSONObject("page_pic")?.str("url").orEmpty() },
    )
    if (pic.isBlank() || isGenericCardIcon(pic)) return null
    val title = card.str("title_sub")
        .ifBlank { card.str("title") }
        .ifBlank { card.str("item_title") }
        .ifBlank { card.str("desc1") }
        .ifBlank { "超话卡片" }
        .trim()
    val subtitle = card.str("desc1")
        .ifBlank { card.str("desc") }
        .takeIf { it.isNotBlank() && it != title }
        .orEmpty()
    val itemId = card.str("itemid").ifBlank { scheme.hashCode().toUInt().toString() }
    val id = "st_card_$itemId"
    return Status(
        id = id,
        mid = id,
        textHtml = title,
        createdAt = "",
        source = "超话卡片",
        user = null,
        bigPic = BigPicInfo(
            url = pic,
            scheme = scheme,
            title = title,
            subtitle = subtitle,
        ),
    )
}

private fun superTopicVideoStatus(item: JSONObject): Status? {
    val rawScheme = item.str("scheme").ifBlank { item.str("pic_scheme") }
    val decodedScheme = runCatching { urlDecode(rawScheme) }.getOrDefault(rawScheme)
    val mid = superTopicVideoMid.find(decodedScheme)?.groupValues?.getOrNull(1).orEmpty()
    if (mid.isBlank()) return null
    val title = item.str("title").ifBlank { "超话视频" }
    val author = item.str("desc1").ifBlank { "超话视频" }
    val pic = item.str("pic")
    val duration = item.optDouble("video_duration", 0.0)
    val durationLabel = if (duration > 0.0) {
        val sec = duration.toInt()
        "${(sec / 60).toString().padStart(2, '0')}:${(sec % 60).toString().padStart(2, '0')}"
    } else ""
    return Status(
        id = mid,
        mid = mid,
        textHtml = title,
        createdAt = durationLabel,
        source = "超话视频",
        user = User(id = "", name = author, avatar = ""),
        pics = if (pic.isNotBlank()) listOf(Pic(thumb = pic, large = pic)) else emptyList(),
    )
}

/** Comprehensive search may contain native supertopic cards alongside ordinary search results. */
fun parseSuperTopicSearch(root: JSONObject?): List<TopicItem> {
    if (root?.optInt("ok", 0) == -100) throw ApiException("超话需要登录后查看", "-100")
    if (root?.optInt("ok", 0) != 1) return emptyList()
    val topics = LinkedHashMap<String, TopicItem>()
    collectSuperTopicSearchCards(root.optJSONObject("data")?.optJSONArray("cards"), topics)
    return topics.values.toList()
}

private fun collectSuperTopicSearchCards(cards: JSONArray?, topics: MutableMap<String, TopicItem>) {
    if (cards == null) return
    for (i in 0 until cards.length()) {
        val card = cards.optJSONObject(i) ?: continue
        if (card.has("mblog")) continue
        val scheme = card.opt("scheme") as? String ?: ""
        val containerId = superTopicId(card.opt("containerid") as? String ?: "") ?: superTopicId(scheme)
        val title = stripHtml(card.opt("title_sub") as? String).trim('#', ' ', '\u00a0')
            .ifBlank { stripHtml(card.opt("title") as? String).trim('#', ' ', '\u00a0') }
            .ifBlank { stripHtml(card.opt("item_title") as? String).trim('#', ' ', '\u00a0') }
        if (containerId != null && title.isNotBlank()) {
            val pic = normalizeWeiboMediaUrl(card.opt("pic") as? String ?: "")
                .takeUnless { isGenericCardIcon(it) }
                .orEmpty()
            topics.putIfAbsent(
                containerId,
                TopicItem(
                    title = title,
                    desc1 = (card.opt("desc1") as? String).orEmpty()
                        .ifBlank { card.opt("item_desc") as? String ?: "" },
                    desc2 = card.opt("desc2") as? String ?: "",
                    scheme = scheme,
                    containerId = containerId,
                    pic = pic,
                ),
            )
        }
        collectSuperTopicSearchCards(card.optJSONArray("card_group"), topics)
        collectSuperTopicSearchCards(card.optJSONArray("group"), topics)
    }
}

/**
 * 解析桌面端超话页（`weibo.com/ajax_proxy/chaohua/page`）的响应。
 *
 * 供 `LOGIN_TYPE_CLIENT` 下读取超话首页与切换频道使用，保持与 [parseSuperTopic] 一致的输出结构。
 */
fun parseDesktopSuperTopic(
    root: JSONObject,
    expectedContainerId: String,
    tabContainerId: String? = null,
): SuperTopicPage {
    val expected = normalizedSuperTopicId(expectedContainerId)
        ?: throw ApiException("无效的超话地址")
    val headerData = root.optJSONObject("header")?.optJSONObject("data")
    val itemsArr = root.optJSONArray("items")
    if (headerData == null && itemsArr == null) {
        val code = root.int("code")
        val msg = root.str("msg").ifBlank { "超话加载失败" }
        if (code == -100) throw ApiException("超话需要登录后查看", "-100")
        throw ApiException(msg)
    }
    val oid = headerData?.str("oid").orEmpty()
    if (oid.isNotBlank()) {
        val actualId = normalizedSuperTopicId(oid.removePrefix("1022:"))
        if (actualId != null && actualId != expected) {
            throw ApiException("超话身份校验失败")
        }
    }
    val title = headerData?.str("nick").orEmpty()
        .ifBlank { headerData?.str("page_title").orEmpty() }
        .ifBlank { if (tabContainerId != null) "超话" else "" }
        .trim()
    if (title.isBlank()) throw ApiException("超话名称缺失")

    var description = headerData?.str("desc").orEmpty()
    if (description.isBlank()) {
        val descList = headerData?.optJSONArray("desc_list")
        if (descList != null) {
            for (i in 0 until descList.length()) {
                val entry = descList.optJSONObject(i) ?: continue
                val text = entry.str("text")
                if (text.startsWith("简介：")) {
                    description = text.removePrefix("简介：").trim()
                    break
                }
            }
        }
    }

    var postCount = ""
    var fanCount = ""
    val descMore = headerData?.optJSONArray("desc_more")
    if (descMore != null) {
        for (i in 0 until descMore.length()) {
            val entry = descMore.optJSONObject(i) ?: continue
            val label = entry.str("desc").trim()
            val num = entry.str("desc_num").trim()
            if (num.isBlank() || label.isBlank()) continue
            when {
                label.contains("帖") -> if (postCount.isBlank()) postCount = num
                else -> if (fanCount.isBlank()) fanCount = num
            }
        }
    }

    val statuses = LinkedHashMap<String, Status>()
    collectDesktopChaohuaItems(itemsArr, statuses)

    val tabs = LinkedHashMap<String, SuperTopicTab>()
    val channels = root.optJSONObject("channelInfo")?.optJSONArray("channels")
    if (channels != null) {
        for (i in 0 until channels.length()) {
            val ch = channels.optJSONObject(i) ?: continue
            val flowId = ch.str("flowId").trim()
            val label = ch.str("title").trim()
            val chId = ch.str("channelId").trim()
            if (flowId.isBlank() || label.isBlank()) continue
            val lower = flowId.lowercase()
            if (!lower.startsWith(expected)) continue
            tabs.putIfAbsent(
                lower,
                SuperTopicTab(
                    id = chId.ifBlank { flowId },
                    label = label,
                    containerId = flowId,
                    kind = superTopicTabKind(lower, chId),
                ),
            )
        }
    }
    if (tabs.isEmpty()) {
        for (tab in defaultSuperTopicTabs(expected)) {
            tabs.putIfAbsent(tab.containerId.lowercase(), tab)
        }
    }

    val moreParams = root.optJSONObject("moreInfo")?.optJSONObject("params")
    val nextCursor = if (statuses.isNotEmpty() && moreParams != null && moreParams.length() > 0) {
        "ch:$moreParams"
    } else {
        null
    }

    return SuperTopicPage(
        info = SuperTopicInfo(
            containerId = expected,
            title = title,
            description = description,
            avatar = headerData?.str("portrait_hd").orEmpty().ifBlank { headerData?.str("portrait").orEmpty() },
            readCount = "",
            postCount = postCount,
            fanCount = fanCount,
        ),
        items = statuses.values.toList(),
        nextCursor = nextCursor,
        tabs = tabs.values.toList(),
    )
}

private fun collectDesktopChaohuaItems(arr: JSONArray?, out: MutableMap<String, Status>) {
    if (arr == null) return
    for (i in 0 until arr.length()) {
        val node = arr.optJSONObject(i) ?: continue
        if (node.str("category") == "feed") {
            node.optJSONObject("data")?.takeUnless { it.isPromotedStatus() }?.let { data ->
                Status.from(data)?.let { out.putIfAbsent(it.id, it) }
            }
        }
        collectDesktopChaohuaItems(node.optJSONArray("items"), out)
    }
}

enum class SuperTopicMatchLevel {
    ExactId,
    TitleTag,
    None,
}

internal fun cleanSuperTopicTitle(title: String): String =
    title.trim().trim('#').trim().removeSuffix("[超话]").removeSuffix("超话").trim()

/** 组装超话内搜索查询词：「<超话名>超话 <关键词>」，避免重复拼接“超话”。 */
internal fun superTopicSearchKeyword(title: String, keyword: String): String {
    val cleanKeyword = keyword.trim()
    if (cleanKeyword.isBlank()) return ""
    val cleanTitle = cleanSuperTopicTitle(title)
    if (cleanTitle.isBlank()) return cleanKeyword
    return "${cleanTitle}超话 $cleanKeyword"
}

/** 构造在微博移动网页中打开的超话关键词搜索链接。 */
internal fun superTopicWebSearchUrl(title: String, keyword: String): String {
    val q = superTopicSearchKeyword(title, keyword).ifBlank { keyword.trim() }
    return "https://m.weibo.cn/search?containerid=" + urlEncode("100103type=1&q=$q")
}

/** 判断单条微博与目标超话的归属匹配程度。 */
internal fun matchStatusToSuperTopic(
    status: Status,
    containerId: String,
    title: String,
): SuperTopicMatchLevel {
    val expectedId = normalizedSuperTopicId(containerId)
    val cleanTitle = cleanSuperTopicTitle(title)
    if (expectedId != null && (
            status.textHtml.contains(expectedId, ignoreCase = true) ||
                status.bigPic?.scheme?.contains(expectedId, ignoreCase = true) == true
            )
    ) {
        return SuperTopicMatchLevel.ExactId
    }
    if (cleanTitle.isNotBlank()) {
        val normalizedSource = stripHtml(status.source).trim()
        if (normalizedSource.equals("${cleanTitle}超话", ignoreCase = true) ||
            normalizedSource.equals("${cleanTitle}[超话]", ignoreCase = true)
        ) {
            return SuperTopicMatchLevel.ExactId
        }
        val plain = status.plainText
        if (plain.contains("${cleanTitle}超话", ignoreCase = true) ||
            plain.contains("${cleanTitle}[超话]", ignoreCase = true) ||
            hasSuperTopicAnchor(status.textHtml, cleanTitle)
        ) {
            return SuperTopicMatchLevel.TitleTag
        }
    }
    return SuperTopicMatchLevel.None
}

/**
 * 识别被 `Models.kt` 转为 `<a href="...m.weibo.cn/k/...">超话名</a>` 的超话标记。
 * 普通 `#话题#` 会保留前后 `#`，不会命中此规则。
 */
private fun hasSuperTopicAnchor(textHtml: String, cleanTitle: String): Boolean {
    if (textHtml.isBlank() || cleanTitle.isBlank()) return false
    val escaped = Regex.escape(cleanTitle)
    val bareAnchor = Regex(
        """<a[^>]+href=["']https?://(?:m\.weibo\.cn/k/|weibo\.com/p/|www\.weibo\.com/p/)[^"']*["'][^>]*>\s*(?:<span[^>]*>)?$escaped(?:超话|\[超话\])?(?:</span>)?\s*</a>""",
        RegexOption.IGNORE_CASE,
    )
    return bareAnchor.containsMatchIn(textHtml)
}

internal fun filterStatusesForSuperTopic(
    items: List<Status>,
    containerId: String,
    title: String,
): List<Status> = items.filter {
    matchStatusToSuperTopic(it, containerId, title) != SuperTopicMatchLevel.None
}

/** 已加载帖子本地关键词过滤（支持空格分词 AND 匹配，覆盖正文、作者与引用内容）。 */
internal fun statusMatchesKeywordLocally(status: Status, keyword: String): Boolean {
    val terms = keyword.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (terms.isEmpty()) return false
    val haystacks = listOf(
        status.plainText,
        status.user?.name.orEmpty(),
        status.retweeted?.plainText.orEmpty(),
        status.retweeted?.user?.name.orEmpty(),
    )
    return terms.all { term -> haystacks.any { it.contains(term, ignoreCase = true) } }
}

private val superTopicHashtagRegex = Regex("#([^#\\n\\r]{2,16})#")

/** 超话内热搜条目：热帖保留原微博用于直达详情，热议话题用于发起搜索。 */
data class SuperTopicHotEntry(
    val item: HotItem,
    val status: Status? = null,
    val query: String = "",
)

/** 从当前超话已加载帖子中提取按互动热度排序的「超话热帖」榜单。 */
internal fun buildSuperTopicHotItems(
    items: List<Status>,
    topicTitle: String,
    limit: Int = 12,
): List<SuperTopicHotEntry> {
    if (items.isEmpty() || limit <= 0) return emptyList()
    val cleanTopic = cleanSuperTopicTitle(topicTitle)
    val seenTitles = HashSet<String>()
    val ranked = items
        .map { status ->
            val score = status.attitudes.toLong() +
                status.comments.toLong() * 2L +
                status.reposts.toLong() * 3L
            status to score
        }
        .sortedByDescending { it.second }
    val out = ArrayList<SuperTopicHotEntry>(limit)
    for ((status, score) in ranked) {
        val rawTitle = status.plainText
            .replace(Regex("\\s+"), " ")
            .trim()
            .let { text ->
                if (cleanTopic.isNotBlank()) {
                    text.removePrefix("${cleanTopic}超话")
                        .removePrefix("${cleanTopic}[超话]")
                        .removePrefix("#${cleanTopic}#")
                        .removePrefix(cleanTopic)
                        .trim(' ', '·', '-', ':', '：', '，', ',', '｜', '|', '【', '】')
                        .ifBlank { text }
                } else {
                    text
                }
            }
            .take(36)
        if (rawTitle.length < 2) continue
        if (!seenTitles.add(rawTitle.lowercase())) continue
        val rank = out.size + 1
        val detail = if (score > 0L) formatHotScore(score) else ""
        val label = when {
            rank == 1 && score >= 50L -> "热"
            rank <= 3 && status.isTop -> "新"
            else -> ""
        }
        out.add(
            SuperTopicHotEntry(
                item = HotItem(
                    title = rawTitle,
                    scheme = "",
                    label = label,
                    rank = rank,
                    marker = HotMarker.Ranked,
                    detail = detail,
                ),
                status = status,
                query = rawTitle.take(16),
            ),
        )
        if (out.size >= limit) break
    }
    return out
}

/** 从已加载帖子中提取高频 `#话题#`，构造「热门话题」榜单条目。 */
internal fun buildSuperTopicHotTopicItems(
    items: List<Status>,
    topicTitle: String,
    limit: Int = 12,
): List<SuperTopicHotEntry> {
    if (items.isEmpty() || limit <= 0) return emptyList()
    val cleanTitle = cleanSuperTopicTitle(topicTitle).lowercase()
    val counts = LinkedHashMap<String, Int>()
    for (status in items) {
        val seenInPost = HashSet<String>()
        for (match in superTopicHashtagRegex.findAll(status.plainText)) {
            val raw = match.groupValues[1].trim()
            val cleaned = cleanSuperTopicTitle(raw)
            if (cleaned.length < 2 || cleaned.length > 16) continue
            val lower = cleaned.lowercase()
            if (lower == cleanTitle || lower == "超话" || lower.contains("[超话]")) continue
            if (raw.contains("超话")) continue
            if (seenInPost.add(lower)) {
                counts[cleaned] = (counts[cleaned] ?: 0) + 1
            }
        }
    }
    return counts.entries
        .sortedByDescending { it.value }
        .take(limit)
        .mapIndexed { idx, (topic, count) ->
            SuperTopicHotEntry(
                item = HotItem(
                    title = topic,
                    scheme = "",
                    label = if (idx == 0 && count >= 3) "热" else if (idx == 1 && count >= 2) "新" else "",
                    rank = idx + 1,
                    marker = HotMarker.Ranked,
                    detail = "${count}条讨论",
                ),
                status = null,
                query = topic,
            )
        }
}

/** 输入时从已加载超话帖子的话题与高频短句中提取匹配联想词。 */
internal fun buildSuperTopicLocalSuggestions(
    items: List<Status>,
    query: String,
    topicTitle: String,
    limit: Int = 6,
): List<String> {
    val q = query.trim()
    if (q.isBlank() || items.isEmpty() || limit <= 0) return emptyList()
    val qLower = q.lowercase()
    val cleanTopic = cleanSuperTopicTitle(topicTitle).lowercase()
    val out = LinkedHashSet<String>()
    for (status in items) {
        for (match in superTopicHashtagRegex.findAll(status.plainText)) {
            val tag = cleanSuperTopicTitle(match.groupValues[1])
            val tagLower = tag.lowercase()
            if (tag.length in 2..20 && tagLower != cleanTopic && tagLower.contains(qLower) && !tagLower.equals(qLower)) {
                out.add(tag)
                if (out.size >= limit) return out.toList()
            }
        }
    }
    for (status in items) {
        val plain = status.plainText.replace(Regex("\\s+"), " ").trim()
        val idx = plain.indexOf(q, ignoreCase = true)
        if (idx >= 0) {
            val end = plain.indexOfAny(charArrayOf('。', '！', '？', '，', ',', '；', ';', '\n'), startIndex = idx + q.length)
                .takeIf { it in (idx + q.length)..(idx + 22) }
                ?: (idx + 18).coerceAtMost(plain.length)
            val start = (idx - 2).coerceAtLeast(0).let { s ->
                val p = plain.lastIndexOfAny(charArrayOf('。', '！', '？', '，', ',', '；', ';', ' '), startIndex = idx)
                if (p in 0 until idx && idx - p <= 6) p + 1 else s
            }
            val snippet = plain.substring(start, end).trim(' ', '·', '-', ':', '：', '#', '[', ']')
            if (snippet.length in (q.length + 1)..22 && !snippet.equals(q, ignoreCase = true)) {
                out.add(snippet)
                if (out.size >= limit) return out.toList()
            }
        }
    }
    return out.toList()
}

/** 输入时从已加载超话帖子中提取昵称命中关键词的活跃博主。 */
internal fun buildSuperTopicMatchedUsers(
    items: List<Status>,
    query: String,
    limit: Int = 3,
): List<User> {
    val q = query.trim()
    if (q.isBlank() || items.isEmpty() || limit <= 0) return emptyList()
    val seen = HashSet<String>()
    val out = ArrayList<User>(limit)
    for (status in items) {
        val u = status.user ?: continue
        if (u.id.isBlank() || u.name.isBlank()) continue
        if (!u.name.contains(q, ignoreCase = true)) continue
        if (seen.add(u.id)) {
            out.add(u)
            if (out.size >= limit) break
        }
    }
    return out
}

private fun formatHotScore(score: Long): String = when {
    score >= 10_000L -> "${formatDecimal(score / 10_000.0, 1)}万"
    else -> score.toString()
}

/** 从已加载的超话帖子正文中提取高频 `#话题#` 作为「超话热词」快捷标签。 */
internal fun extractSuperTopicHotWords(
    items: List<Status>,
    topicTitle: String,
    limit: Int = 8,
): List<String> {
    if (items.isEmpty() || limit <= 0) return emptyList()
    val cleanTitle = cleanSuperTopicTitle(topicTitle).lowercase()
    val counts = LinkedHashMap<String, Int>()
    for (status in items) {
        val text = status.plainText
        val seenInPost = HashSet<String>()
        for (match in superTopicHashtagRegex.findAll(text)) {
            val raw = match.groupValues[1].trim()
            val cleaned = cleanSuperTopicTitle(raw)
            if (cleaned.length < 2 || cleaned.length > 14) continue
            val lower = cleaned.lowercase()
            if (lower == cleanTitle || lower == "超话" || lower.contains("[超话]")) continue
            if (raw.contains("超话")) continue
            if (seenInPost.add(lower)) {
                counts[cleaned] = (counts[cleaned] ?: 0) + 1
            }
        }
    }
    return counts.entries
        .sortedByDescending { it.value }
        .take(limit)
        .map { it.key }
}
