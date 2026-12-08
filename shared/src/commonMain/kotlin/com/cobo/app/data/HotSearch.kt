package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.urlEncode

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
        scheme.startsWith("sinaweibo://browser?")
