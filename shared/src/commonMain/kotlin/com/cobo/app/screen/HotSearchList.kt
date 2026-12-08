package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cobo.app.App
import com.cobo.app.data.ContentFilterRules
import com.cobo.app.data.HotItem
import com.cobo.app.data.HotLink
import com.cobo.app.data.HotLocationAction
import com.cobo.app.data.HotMarker
import com.cobo.app.data.HotSection
import com.cobo.app.data.parseCount
import com.cobo.app.data.shouldFilterHotItem
import com.cobo.app.platform.parseUrlQueryParam
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.withMinimumRefreshDuration
import com.cobo.app.ui.components.FullPageRefreshHoldMillis
import com.cobo.app.ui.components.FullPageRefreshTexts
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.components.fmtCount
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefresh
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class HotListContent(private val fetch: suspend (force: Boolean) -> List<HotSection>) {
    var sections by mutableStateOf<List<HotSection>?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var refreshing by mutableStateOf(false)
        private set
    private val lock = Mutex()

    suspend fun load() {
        if (sections != null) return
        lock.withLock { if (sections == null) fetchSections(force = false) }
    }

    suspend fun refresh() {
        if (refreshing) return
        refreshing = true
        try {
            withMinimumRefreshDuration { lock.withLock { fetchSections(force = true) } }
        } finally {
            refreshing = false
        }
    }

    private suspend fun fetchSections(force: Boolean) {
        error = null
        try {
            sections = fetch(force)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "热搜加载失败"
        }
    }
}

class HotListPage private constructor(val cid: String, val extparam: String, val title: String) {
    val scroll = LazyListState()
    internal val content = HotListContent { force -> App.repo.hotSections(cid, extparam, force) }

    companion object {
        fun from(link: HotLink): HotListPage? {
            val cid = parseUrlQueryParam(link.scheme, "containerid")?.takeIf { it.isNotBlank() } ?: return null
            when (link.scheme.substringBefore('?')) {
                "sinaweibo://pageinfo", "sinaweibo://cardlist" -> Unit
                "https://m.weibo.cn/p/index", "http://m.weibo.cn/p/index", "//m.weibo.cn/p/index", "/p/index" ->
                    if (!cid.startsWith("106003type=") && !cid.startsWith("106003_-_")) return null
                else -> return null
            }
            val title = link.title.removePrefix("查看更多").ifBlank { link.title }
            return HotListPage(cid, parseUrlQueryParam(link.scheme, "extparam").orEmpty(), title)
        }
    }
}

@Composable
internal fun HotListRefreshContainer(target: HotListContent?, topInset: Dp, content: @Composable () -> Unit) {
    if (target == null) {
        content()
        return
    }
    val scope = rememberCoroutineScope()
    val pullState = key(target) { rememberFullPagePullToRefreshState() }
    FullPagePullToRefresh(
        state = pullState,
        isRefreshing = target.refreshing,
        onRefresh = { scope.launch { target.refresh() } },
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topInset),
        colors = fullPagePullToRefreshColors(backgroundColor = pageContainerColor()),
        refreshTexts = if (target.error == null) FullPageRefreshTexts else FullPageRefreshTexts.copy(complete = "刷新失败"),
        completeHoldDurationMillis = FullPageRefreshHoldMillis,
        content = content,
    )
}

@Composable
internal fun HotPageHeader(title: String, onBack: () -> Unit) {
    Text(
        "‹  $title",
        modifier = Modifier.fillMaxWidth().clickable(onClick = onBack)
            .semantics { contentDescription = "返回上一级榜单，$title" }
            .padding(horizontal = searchHorizontalPadding(), vertical = 12.dp),
        color = COUITheme.colorScheme.onSurface,
        fontWeight = FontWeight.SemiBold,
    )
}

internal fun HotSection.visibleForLocationPermission(granted: Boolean): HotSection? {
    if (!granted) return this
    val header = headerLink?.takeUnless { it.scheme == HotLocationAction }
    val visibleLinks = links.filterNot { it.scheme == HotLocationAction }
    if (header == headerLink && visibleLinks.size == links.size) return this
    if (items.isEmpty() && header == null && visibleLinks.isEmpty()) return null
    return copy(headerLink = header, links = visibleLinks)
}

internal fun LazyListScope.hotSectionItems(
    sections: List<HotSection>,
    rules: ContentFilterRules,
    locationGranted: Boolean,
    onSearch: (String) -> Unit,
    onLink: (HotLink) -> Unit,
) {
    var hasContent = false
    sections.forEachIndexed { sectionIndex, source ->
        val section = source.visibleForLocationPermission(locationGranted) ?: return@forEachIndexed
        val visible = section.items.filterNot { shouldFilterHotItem(it, rules) }
        if (section.items.isNotEmpty() && visible.isEmpty()) return@forEachIndexed
        hasContent = true
        if (section.title.isNotBlank()) {
            item(key = "hot_header_$sectionIndex", contentType = "hot_header") {
                val colors = COUITheme.colorScheme
                val link = section.headerLink
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .then(if (link != null) Modifier.clickable { onLink(link) } else Modifier)
                        .semantics { heading() }
                        .padding(horizontal = searchHorizontalPadding(), vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(section.title, color = colors.onSurfaceSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    Text(section.subtitle, modifier = Modifier.weight(1f), color = colors.onSurfaceSecondary, fontSize = 12.sp)
                    if (link != null) Text("›", color = colors.onSurfaceSecondary)
                }
            }
        }
        itemsIndexed(
            visible,
            key = { index, row -> "hot_${sectionIndex}_${index}_${row.title}" },
            contentType = { _, _ -> "hot_topic" },
        ) { _, row -> HotSearchRow(row) { onSearch(row.title) } }
        itemsIndexed(section.links, key = { i, _ -> "hot_more_${sectionIndex}_$i" }, contentType = { _, _ -> "hot_more" }) { _, link ->
            Box(Modifier.fillMaxWidth().clickable { onLink(link) }.padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                Text(link.title, color = COUITheme.colorScheme.primary, fontSize = 14.sp)
            }
        }
    }
    if (!hasContent) item {
        EmptyState(if (sections.any { it.items.isNotEmpty() }) "当前热搜均已被屏蔽规则隐藏" else "这个榜单暂时没有内容")
    }
}

@Composable
internal fun HotSearchRow(item: HotItem, onClick: () -> Unit) {
    val colors = COUITheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = searchHorizontalPadding(), vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(32.dp).padding(end = 8.dp), contentAlignment = Alignment.Center) {
            HotRankMarker(item)
        }
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Text(item.title, modifier = Modifier.weight(1f, fill = false), color = colors.onSurface,
                fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (item.detail.isNotBlank()) {
                Text(formatHotDetail(item.detail), modifier = Modifier.padding(start = 4.dp).widthIn(max = 100.dp),
                    fontSize = 12.sp, color = colors.onSurfaceSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        HotBadge(item)
    }
}

@Composable
private fun HotRankMarker(item: HotItem) {
    val glyph = when (item.marker) {
        HotMarker.Ranked -> item.rank.toString()
        HotMarker.Pinned -> "⤒"
        HotMarker.Rising -> "↗"
        HotMarker.Bullet -> "•"
    }
    val description = when (item.marker) {
        HotMarker.Ranked -> "第${item.rank}名"
        HotMarker.Pinned -> "置顶"
        HotMarker.Rising -> "上升"
        HotMarker.Bullet -> ""
    }
    // 同城榜的 NO. 序号和普通数字使用不同素材，只放大位图，保留序号栏与行高。
    val numberedArtwork = item.marker == HotMarker.Ranked &&
        item.markerUrl.substringBefore('?').substringBefore('#').endsWith("entertainment_ranking_${item.rank}.png")
    HotArtwork(
        item.markerUrl, description, Modifier.size(24.dp),
        imageModifier = if (numberedArtwork) Modifier.requiredSize(36.dp) else Modifier,
    ) {
        val emphasized = item.marker == HotMarker.Pinned || item.rank in 1..3
        val colors = COUITheme.colorScheme
        val dark = colors.onSurface.luminance() > 0.5f
        Text(
            glyph,
            color = when {
                item.marker == HotMarker.Bullet -> colors.onSurfaceSecondary
                emphasized -> if (dark) Color(0xFFFF8880) else Color(0xFFCE4943)
                else -> if (dark) Color(0xFFFFB16E) else Color(0xFFBF6415)
            },
            style = TextStyle(fontStyle = if (item.marker == HotMarker.Ranked) FontStyle.Italic else FontStyle.Normal),
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Normal,
            fontSize = 16.sp,
        )
    }
}

/** Keep the artwork slot stable; use text only when the server or loader has no image. */
@Composable
private fun HotArtwork(
    url: String,
    description: String,
    modifier: Modifier,
    imageModifier: Modifier = Modifier,
    fallback: @Composable () -> Unit,
) {
    var failed by remember(url) { mutableStateOf(false) }
    Box(
        modifier.clearAndSetSemantics { if (description.isNotEmpty()) contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (url.isBlank() || failed) fallback()
        if (url.isNotBlank()) {
            AsyncImage(
                model = if (url.startsWith("//")) "https:$url" else url,
                contentDescription = null,
                modifier = Modifier.matchParentSize().then(imageModifier),
                onLoading = { failed = false },
                onSuccess = { failed = false },
                onError = { failed = true },
            )
        }
    }
}

private val trailingCount = Regex("""^(.*?)([0-9]+)$""")

internal fun formatHotDetail(detail: String): String {
    if (detail.startsWith("同城热度")) {
        val heat = detail.removePrefix("同城热度").substringBefore('|').substringBefore('｜').trim().removeSuffix("次")
        parseCount(heat)?.let { return "${fmtCount(it)}次" }
    }
    val match = trailingCount.matchEntire(detail) ?: return detail
    val count = match.groupValues[2].toIntOrNull() ?: return detail
    return match.groupValues[1] + fmtCount(count) + "次"
}

private fun hotBadgeFilename(url: String): String =
    url.substringBefore('?').substringBefore('#').substringAfterLast('/')

internal fun hotBadgeImageInset(url: String): Dp {
    // Standard flags contain 42px of artwork on a 72px canvas. The _small variant is cropped to 42px.
    return if (hotBadgeFilename(url).endsWith("_small.png", ignoreCase = true)) 5.dp else 0.dp
}

internal fun hotBadgeLabel(item: HotItem): String =
    when (hotBadgeFilename(item.badgeUrl).lowercase().removeSuffix(".png").removeSuffix("_small")) {
        "1_0" -> "新"
        "2_0" -> "热"
        "4_0" -> "爆"
        "32_0" -> "↑"
        else -> item.label
    }

@Composable
private fun HotBadge(item: HotItem) {
    val label = hotBadgeLabel(item)
    if (item.badgeUrl.isBlank() && label.isBlank()) return
    val description = when (label) {
        "" -> "热点标记"
        "↑" -> "热度飙升"
        else -> label
    }
    HotArtwork(
        url = item.badgeUrl,
        description = description,
        modifier = Modifier.padding(start = 4.dp).size(24.dp),
        imageModifier = Modifier.padding(hotBadgeImageInset(item.badgeUrl)),
    ) {
        if (label.isNotBlank()) {
            val tint = when (label) {
                "热" -> Color(0xFFE68300)
                "爆" -> Color(0xFFC91833)
                else -> Color(0xFFEB4773)
            }
            Text(
                label,
                modifier = Modifier.background(tint, androidx.compose.foundation.shape.RoundedCornerShape(3.dp))
                    .padding(horizontal = 2.dp),
                fontSize = 11.sp,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}
