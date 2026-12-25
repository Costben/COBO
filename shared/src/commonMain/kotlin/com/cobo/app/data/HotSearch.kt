package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.urlEncode
import kotlin.concurrent.Volatile

private val rankInItemId = Regex("""(?:^|\|)realpos:(\d+)(?:\||$)""")
private val rankPicture = Regex("""(?:^|_)(?:search|ranking)_(\d+)\.png$""")

internal fun parseHotSections(cards: JSONArray?, channelHeaders: JSONArray? = null): List<HotSection> = buildList {
    if (cards == null) return@buildList
    for (index in 0 until cards.length()) {
        val card = cards.optJSONObject(index) ?: continue
        val group = card.optJSONArray("card_group") ?: continue
        var title = card.str("title").trim()
        var subtitle = ""
        var headerLink: HotLink? = null
        val items = mutableListOf<HotItem>()
        val links = mutableListOf<HotLink>()
        var lastRank = 0
        for (i in 0 until group.length()) {
            val row = group.optJSONObject(i) ?: continue
            val itemId = row.str("itemid")
            if ("is_ad_pos" in itemId) continue
            val scheme = row.str("scheme")
            val desc = row.str("desc").ifBlank { row.str("title_sub") }.trim()
            val cardType = row.int("card_type", 4)
            when (cardType) {
                101 -> {
                    title = row.str("title").trim().ifBlank { title }
                    subtitle = row.str("sub_title").trim().ifBlank { desc.takeUnless { it == "更多" }.orEmpty() }
                    if (title.isNotEmpty() && supportsHotLink(scheme)) {
                        headerLink = HotLink(title, scheme)
                    }
                }
                6 -> if (desc.isNotEmpty() && supportsHotLink(scheme)) links += HotLink(desc, scheme)
                4, 25 -> {
                    val item = parseHotTopic(row, title, cardType, lastRank + 1) ?: continue
                    items += item
                    if (item.marker == HotMarker.Ranked) lastRank = item.rank
                }
            }
        }
        if (items.isNotEmpty() || links.isNotEmpty() || headerLink != null) {
            add(HotSection(title, subtitle, headerLink, items, links))
        }
    }
    // H5 有时只在频道导航中下发同城榜，不带同城词条预览。
    if (channelHeaders != null && none { it.title == "同城热搜" || it.links.any { link -> link.title == "查看更多同城热搜" } }) {
        val city = cityChannelSection(channelHeaders)
        if (city != null) add(indexOfLast { it.items.isNotEmpty() } + 1, city)
    }
}

private val regionFilter = Regex("""(?:&|_-_)filter_type[=:]region(?:&|_-_|$)""")

private fun cityChannelSection(headers: JSONArray): HotSection? {
    for (i in 0 until headers.length()) {
        val channels = headers.optJSONObject(i)?.optJSONArray("channel_list") ?: continue
        for (j in 0 until channels.length()) {
            val channel = channels.optJSONObject(j) ?: continue
            val cid = channel.str("containerid")
            if (!cid.startsWith("106003") || !regionFilter.containsMatchIn(cid)) continue
            val city = channel.str("replaced_name").ifBlank { channel.str("name") }.trim()
            val link = HotLink("同城热搜", "sinaweibo://pageinfo?containerid=${urlEncode(cid)}")
            return HotSection(link.title, city.takeUnless { it == "同城" || it == link.title }.orEmpty(), link, emptyList(), emptyList())
        }
    }
    return null
}

private fun parseHotTopic(row: JSONObject, sectionTitle: String, cardType: Int, fallbackRank: Int): HotItem? {
    // 同城完整榜的 25 型卡把词条放在 title_sub，desc 是热度和来源。
    val title = if (cardType == 25) row.str("title_sub") else row.str("desc").ifBlank { row.str("title_sub") }
    if (title.isBlank()) return null
    val pictureUrl = row.str("pic")
    val picture = hotArtworkFilename(pictureUrl)
    val marker = when {
        "search_stick" in picture -> HotMarker.Pinned
        "plus_new" in picture || sectionTitle.startsWith("实时上升热点") -> HotMarker.Rising
        "point_" in picture || "_dot" in picture -> HotMarker.Bullet
        else -> HotMarker.Ranked
    }
    val picturedRank = rankPicture.find(picture)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }
    val rank = if (marker == HotMarker.Ranked) {
        rankInItemId.find(row.str("itemid"))?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it > 0 }
            ?: picturedRank
            ?: fallbackRank
    } else 0
    return HotItem(
        title = title.trim(),
        scheme = row.str("scheme"),
        rank = rank,
        marker = marker,
        markerUrl = when (marker) {
            HotMarker.Ranked -> pictureUrl.takeIf { picturedRank == rank }.orEmpty()
            HotMarker.Rising -> pictureUrl.takeIf { "plus_new" in picture }.orEmpty()
            else -> pictureUrl
        },
        detail = (if (cardType == 25) row.str("desc") else row.str("desc_extr")).trim(),
        badgeUrl = row.str("icon").ifBlank { row.str("title_flag_pic") },
        label = row.str("card_type_name"),
    )
}

internal fun hotArtworkFilename(url: String): String =
    url.substringBefore('?').substringBefore('#').substringAfterLast('/')

internal const val HotLocationAction = "sinaweibo://checkpermission?key=location"

private fun supportsHotLink(scheme: String): Boolean =
    scheme == HotLocationAction || scheme.startsWith("https://") || scheme.startsWith("http://") || scheme.startsWith("/") ||
        scheme.startsWith("sinaweibo://pageinfo?") || scheme.startsWith("sinaweibo://cardlist?") ||
        scheme.startsWith("sinaweibo://browser?") || com.cobo.app.ui.isWeiboWboxLink(scheme)

private val VerticalBoardMeta: List<Pair<String, String>> = listOf(
    "movie" to "电影榜",
    "tv" to "剧集榜",
    "show" to "综艺榜",
    "music" to "音乐榜",
    "actor" to "演员榜",
    "drama" to "短剧榜",
    "performance" to "演出榜",
    "starIp2" to "文娱热议榜",
    "acgnAnimation" to "动漫榜",
    "acgnGame" to "游戏热榜",
    "acgnToy" to "潮玩榜",
    "gameInfluence" to "热游影响力榜",
    "eShopAbility" to "好物推荐榜",
    "cei_phone" to "手机品牌榜",
    "cei_car" to "汽车品牌榜",
    "cei_appliances" to "家电品牌榜",
    "cei_beauty" to "美妆品牌榜",
    "cei_clothing" to "运动鞋服榜",
    "cei_drink" to "现制茶咖榜",
    "cei_luxury" to "奢侈品榜",
    "cei_restaurant" to "餐饮连锁榜",
    "cei_dairy" to "乳品品牌榜",
    "sport" to "体育榜",
    "car" to "汽车榜",
    "phone" to "手机榜",
    "beauty" to "美妆榜",
    "home" to "家居榜",
    "babymother" to "母婴榜",
    "starBrand" to "星品榜",
    "starBrand2" to "星品榜",
)

private val VerticalBoardLabelMap: Map<String, String> = VerticalBoardMeta.toMap()

@Volatile
private var dynamicVerticalBoardLabels: Map<String, String> = emptyMap()

/** 微博 232992 聚合接口下的单个垂类子榜选项。 */
data class VerticalHotBoardOption(
    val key: String,
    val label: String,
)

internal fun verticalBoardDisplayName(key: String, board: JSONObject? = null): String {
    val trimmed = key.trim()
    VerticalBoardLabelMap[trimmed]?.let { return it }
    val industryName = board?.str("industry_name").orEmpty().trim()
    if (industryName.isNotBlank()) {
        val label = "${industryName}品牌榜"
        if (dynamicVerticalBoardLabels[trimmed] != label) {
            dynamicVerticalBoardLabels = dynamicVerticalBoardLabels + (trimmed to label)
        }
        return label
    }
    val boardName = board?.str("name").orEmpty().trim()
    if (boardName.isNotBlank()) {
        val label = if (boardName.endsWith("榜")) boardName else "${boardName}榜"
        if (dynamicVerticalBoardLabels[trimmed] != label) {
            dynamicVerticalBoardLabels = dynamicVerticalBoardLabels + (trimmed to label)
        }
        return label
    }
    return dynamicVerticalBoardLabels[trimmed] ?: trimmed
}

/**
 * 提取 232992 响应里当前所有有数据的垂类子榜（按预设顺序 + 新增动态键），
 * 供设置页自动发现、勾选与拖拽排序。
 */
internal fun parseVerticalHotBoardOptions(root: JSONObject?): List<VerticalHotBoardOption> = buildList {
    val data = root?.optJSONObject("data") ?: return@buildList
    val visited = HashSet<String>()
    val orderedKeys = ArrayList<String>()
    VerticalBoardMeta.forEach { (key, _) ->
        if (data.has(key) && visited.add(key)) orderedKeys.add(key)
    }
    val iter = data.keys()
    while (iter.hasNext()) {
        val key = iter.next()
        if (visited.add(key)) orderedKeys.add(key)
    }
    for (key in orderedKeys) {
        val board = data.optJSONObject(key) ?: continue
        val list = board.optJSONArray("list")
            ?: board.optJSONArray("rank_data")
            ?: board.optJSONArray("item_list")
            ?: continue
        if (list.length() == 0) continue
        var hasValidItem = false
        for (i in 0 until list.length()) {
            val row = list.optJSONObject(i) ?: continue
            if (parseVerticalHotItem(key, row, fallbackRank = i + 1) != null) {
                hasValidItem = true
                break
            }
        }
        if (!hasValidItem) continue
        add(VerticalHotBoardOption(key = key, label = verticalBoardDisplayName(key, board)))
    }
}

/**
 * 解析微博 `232992` 响应里的单个垂类子榜（供独立标签页直接展示）。
 * 每个榜单包含服务端返回的词条（目前固定前 5 条），以及指向完整榜的 `wbox` 入口（若服务端下发）。
 */
internal fun parseVerticalHotSection(root: JSONObject?, key: String): HotSection? {
    val trimmedKey = key.trim()
    if (trimmedKey.isEmpty()) return null
    val board = root?.optJSONObject("data")?.optJSONObject(trimmedKey) ?: return null
    val list = board.optJSONArray("list")
        ?: board.optJSONArray("rank_data")
        ?: board.optJSONArray("item_list")
        ?: return null
    if (list.length() == 0) return null

    val items = ArrayList<HotItem>(list.length())
    for (i in 0 until list.length()) {
        val row = list.optJSONObject(i) ?: continue
        parseVerticalHotItem(trimmedKey, row, fallbackRank = i + 1)?.let(items::add)
    }
    if (items.isEmpty()) return null

    val boardTitle = verticalBoardDisplayName(trimmedKey, board)
    val boardScheme = board.str("mapp_scheme")
        .ifBlank { board.str("rank_scheme") }
        .ifBlank { board.str("rank_url") }
        .ifBlank { board.str("scheme") }
        .ifBlank { board.str("title_scheme") }
        .ifBlank { board.str("url") }
        .trim()
    val headerLink = boardScheme.takeIf { it.isNotBlank() && supportsHotLink(it) }?.let {
        HotLink("查看完整榜", it)
    }
    val rankingTime = board.str("ranking_time").trim()
    val subtitle = when {
        headerLink != null && com.cobo.app.ui.isWeiboWboxLink(headerLink.scheme) -> "完整榜 · 微博打开"
        headerLink != null -> "完整榜"
        rankingTime.isNotBlank() -> rankingTime
        else -> ""
    }
    val footerLinks = headerLink?.let {
        val label = if (com.cobo.app.ui.isWeiboWboxLink(it.scheme)) "在微博打开完整${boardTitle}" else "查看完整${boardTitle}"
        listOf(HotLink(label, it.scheme))
    }.orEmpty()
    return HotSection(boardTitle, subtitle, headerLink, items, footerLinks)
}

/**
 * 解析各垂类分榜独立完整接口（`wbindex.sina.com.cn`、`shop.sc.weibo.com`、`brandengine`、`games.weibo.cn`）
 * 返回的完整条目数组（通常为 Top 20–50，远超 `232992` 聚合摘要的前 5 条）。
 */
internal fun parseVerticalFullBoardSection(
    key: String,
    rows: JSONArray?,
    rankingTime: String = "",
    headerLink: HotLink? = null,
): HotSection? {
    val trimmedKey = key.trim()
    if (trimmedKey.isEmpty() || rows == null || rows.length() == 0) return null
    val items = ArrayList<HotItem>(rows.length())
    for (i in 0 until rows.length()) {
        val row = rows.optJSONObject(i) ?: continue
        parseVerticalHotItem(trimmedKey, row, fallbackRank = i + 1)?.let(items::add)
    }
    if (items.isEmpty()) return null
    val boardTitle = verticalBoardDisplayName(trimmedKey)
    val countText = "共 ${items.size} 条"
    val subtitle = listOf(rankingTime.trim(), countText).filter { it.isNotBlank() }.joinToString(" · ")
    val footerLinks = headerLink?.let {
        val label = if (com.cobo.app.ui.isWeiboWboxLink(it.scheme)) "在微博打开完整${boardTitle}" else "查看完整${boardTitle}"
        listOf(HotLink(label, it.scheme))
    }.orEmpty()
    return HotSection(boardTitle, subtitle, headerLink, items, footerLinks)
}

/** 纯 Kotlin HMAC-SHA1（小写十六进制），用于 `games.weibo.cn` 垂类分榜完整接口签名。 */
internal fun hmacSha1Hex(key: String, message: String): String {
    val blockSize = 64
    val rawKey = key.encodeToByteArray()
    val normalizedKey = if (rawKey.size > blockSize) sha1Bytes(rawKey) else rawKey
    val ipad = ByteArray(blockSize) { i -> ((if (i < normalizedKey.size) normalizedKey[i].toInt() else 0) xor 0x36).toByte() }
    val opad = ByteArray(blockSize) { i -> ((if (i < normalizedKey.size) normalizedKey[i].toInt() else 0) xor 0x5c).toByte() }
    val inner = sha1Bytes(ipad + message.encodeToByteArray())
    val mac = sha1Bytes(opad + inner)
    val hex = "0123456789abcdef"
    val out = CharArray(mac.size * 2)
    for (i in mac.indices) {
        val b = mac[i].toInt() and 0xff
        out[i * 2] = hex[b ushr 4]
        out[i * 2 + 1] = hex[b and 0x0f]
    }
    return out.concatToString()
}

private fun sha1Bytes(data: ByteArray): ByteArray {
    val bitLen = data.size.toLong() * 8L
    val paddedLen = ((data.size + 9 + 63) / 64) * 64
    val msg = ByteArray(paddedLen)
    data.copyInto(msg)
    msg[data.size] = 0x80.toByte()
    for (i in 0..7) {
        msg[paddedLen - 1 - i] = ((bitLen ushr (i * 8)) and 0xffL).toByte()
    }
    var h0 = 0x67452301
    var h1 = 0xEFCDAB89.toInt()
    var h2 = 0x98BADCFE.toInt()
    var h3 = 0x10325476
    var h4 = 0xC3D2E1F0.toInt()
    val w = IntArray(80)
    var offset = 0
    while (offset < paddedLen) {
        for (i in 0 until 16) {
            val j = offset + i * 4
            w[i] = ((msg[j].toInt() and 0xff) shl 24) or
                ((msg[j + 1].toInt() and 0xff) shl 16) or
                ((msg[j + 2].toInt() and 0xff) shl 8) or
                (msg[j + 3].toInt() and 0xff)
        }
        for (i in 16 until 80) {
            val v = w[i - 3] xor w[i - 8] xor w[i - 14] xor w[i - 16]
            w[i] = (v shl 1) or (v ushr 31)
        }
        var a = h0
        var b = h1
        var c = h2
        var d = h3
        var e = h4
        for (i in 0 until 80) {
            val f: Int
            val k: Int
            when {
                i < 20 -> {
                    f = (b and c) or (b.inv() and d)
                    k = 0x5A827999
                }
                i < 40 -> {
                    f = b xor c xor d
                    k = 0x6ED9EBA1
                }
                i < 60 -> {
                    f = (b and c) or (b and d) or (c and d)
                    k = 0x8F1BBCDC.toInt()
                }
                else -> {
                    f = b xor c xor d
                    k = 0xCA62C1D6.toInt()
                }
            }
            val temp = ((a shl 5) or (a ushr 27)) + f + e + k + w[i]
            e = d
            d = c
            c = (b shl 30) or (b ushr 2)
            b = a
            a = temp
        }
        h0 += a
        h1 += b
        h2 += c
        h3 += d
        h4 += e
        offset += 64
    }
    return ByteArray(20).also { out ->
        val hs = intArrayOf(h0, h1, h2, h3, h4)
        for (i in hs.indices) {
            out[i * 4] = (hs[i] ushr 24).toByte()
            out[i * 4 + 1] = (hs[i] ushr 16).toByte()
            out[i * 4 + 2] = (hs[i] ushr 8).toByte()
            out[i * 4 + 3] = hs[i].toByte()
        }
    }
}

/**
 * 解析微博 16.12.2 专属 `cardlist?containerid=232992` 返回的 30 个垂类热搜榜单。
 * 每个非空榜单映射为一个 [HotSection]（含 Top 5 词条，及完整榜 `wbox` 跳转入口）。
 *
 * @param selectedKeys `null` 表示未自定义（显示全部可用垂类榜）；非 `null` 时按该列表筛选并严格保持用户排序。
 */
internal fun parseVerticalHotSections(
    root: JSONObject?,
    selectedKeys: List<String>? = null,
): List<HotSection> = buildList {
    val data = root?.optJSONObject("data") ?: return@buildList
    if (selectedKeys != null && selectedKeys.isEmpty()) return@buildList
    val orderedKeys: List<String> = if (selectedKeys != null) {
        selectedKeys.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    } else {
        val visited = HashSet<String>()
        val keys = ArrayList<String>()
        VerticalBoardMeta.forEach { (key, _) ->
            if (data.has(key) && visited.add(key)) keys.add(key)
        }
        val iter = data.keys()
        while (iter.hasNext()) {
            val key = iter.next()
            if (visited.add(key)) keys.add(key)
        }
        keys
    }
    for (key in orderedKeys) {
        parseVerticalHotSection(root, key)?.let(::add)
    }
}

private fun parseVerticalHotItem(boardKey: String, row: JSONObject, fallbackRank: Int): HotItem? {
    val songName = row.str("songname").trim()
    val firstArtist = row.optJSONArray("artist")?.optJSONObject(0)?.str("artistname").orEmpty().trim()
    val brandName = row.str("brand_name").trim()
    val starName = row.str("star_name").trim()
    val rawTitle = when (boardKey) {
        "movie" -> row.str("film_name").ifBlank { row.str("name") }
        "music" -> if (songName.isNotBlank() && firstArtist.isNotBlank()) "$songName - $firstArtist" else songName
        "actor" -> row.str("real_name").ifBlank { row.str("nick") }
        "performance" -> row.str("group_name").ifBlank { row.str("project_name") }.ifBlank { row.str("artist_name") }
        "starIp2" -> row.str("topic").ifBlank { row.str("mblog_info") }
        "eShopAbility" -> row.str("nick_name").ifBlank { row.str("name") }
        "starBrand", "starBrand2" -> when {
            brandName.isNotBlank() && starName.isNotBlank() -> "$brandName · $starName"
            brandName.isNotBlank() -> brandName
            else -> starName
        }
        else -> brandName
            .ifBlank { row.str("name") }
            .ifBlank { row.str("film_name") }
            .ifBlank { row.str("songname") }
            .ifBlank { row.str("real_name") }
            .ifBlank { row.str("nick") }
            .ifBlank { row.str("nick_name") }
            .ifBlank { row.str("topic") }
    }.trim()
    if (rawTitle.isBlank()) return null

    val rank = row.int("sort", 0).takeIf { it > 0 }
        ?: row.int("rank", 0).takeIf { it > 0 }
        ?: fallbackRank

    val scoreText = formatVerticalHotScore(row)
    val extraHint = when (boardKey) {
        "acgnAnimation" -> row.str("evaluation_score").takeIf { it.isNotBlank() && it != "0" && it != "0.0" }?.let { "${it}分" }.orEmpty()
        "acgnGame" -> row.str("game_score").takeIf { it.isNotBlank() && it != "0" && it != "0.0" }?.let { "${it}分" }.orEmpty()
        "tv", "show" -> row.str("dp_score").takeIf { it.isNotBlank() && it != "0" && it != "0.0" }?.let { "${it}分" }.orEmpty()
        "acgnToy" -> row.str("manufacturer_name").trim()
        "gameInfluence" -> row.str("manufacturer").trim()
        "performance" -> row.str("city").trim()
        "starIp2" -> row.str("kind_name").trim()
        else -> ""
    }
    val detail = listOf(extraHint, scoreText).filter { it.isNotBlank() }.joinToString(" · ")
    val scheme = row.str("scheme_topic")
        .ifBlank { row.str("scheme") }
        .ifBlank { row.str("mapp_scheme") }
        .ifBlank { row.str("detail_url") }
        .ifBlank { row.str("url") }
        .ifBlank { row.str("shopUrl") }
        .ifBlank { row.str("profile") }
        .trim()
    return HotItem(
        title = rawTitle,
        scheme = scheme,
        rank = rank,
        marker = HotMarker.Ranked,
        detail = detail,
    )
}

private fun formatVerticalHotScore(row: JSONObject): String {
    val readCount = row.str("read_count").trim()
    if (readCount.isNotBlank()) return readCount
    val showScore = row.str("show_score").trim()
    if (showScore.isNotBlank()) return (showScore + row.str("show_score_units").trim()).replace(",", "")
    val scoreFormat = row.str("score_format").trim()
    if (scoreFormat.isNotBlank()) return (scoreFormat + row.str("score_unit").trim()).replace(",", "")
    val numeric = row.optLong("index_value", 0L).takeIf { it > 0L }
        ?: row.optLong("hot_num", 0L).takeIf { it > 0L }
        ?: row.str("score").replace(",", "").toLongOrNull()?.takeIf { it > 0L }
        ?: row.optDouble("total_score", 0.0).takeIf { it > 0.0 }?.toLong()?.takeIf { it > 0L }
        ?: return ""
    return when {
        numeric >= 100_000_000L -> "${numeric / 10_000_000L / 10.0}亿"
        numeric >= 10_000L -> "${numeric / 10_000L}万"
        else -> numeric.toString()
    }
}
