package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cobo.app.App
import com.cobo.app.data.ContentFilterRules
import com.cobo.app.data.ContentFilters
import com.cobo.app.data.HotBoard
import com.cobo.app.data.HotBoardTab
import com.cobo.app.data.HotItem
import com.cobo.app.data.HotLink
import com.cobo.app.data.HotLocationAction
import com.cobo.app.data.HotMarker
import com.cobo.app.data.HotSection
import com.cobo.app.data.hotArtworkFilename
import com.cobo.app.data.parseCount
import com.cobo.app.data.shouldFilterHotItem
import com.cobo.app.platform.PlatformBackHandler
import com.cobo.app.platform.hasLocationPermission
import com.cobo.app.platform.parseUrlQueryParam
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.components.withMinimumRefreshDuration
import com.cobo.app.ui.components.CoboFullPagePullToRefresh
import com.cobo.app.ui.components.FullPageRefreshHoldMillis
import com.cobo.app.ui.components.FullPageRefreshTexts
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.VerticalRailButton
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.components.fmtCount
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberTopBarOverscrollTracker
import com.cobo.app.ui.resolveWeiboLink
import com.cobo.app.ui.topBarOverscroll
import com.cobo.app.ui.WallpaperBackdropLayer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.platform.testTag
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.TagView
import io.github.suqi8.coui.kmp.basic.TagViewDefaults
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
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

    suspend fun reloadCached() {
        if (sections == null) return
        lock.withLock { fetchSections(force = false) }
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
            error = e.message?.takeIf { it.isNotBlank() } ?: "热搜加载失败"
        }
    }
}

class HotListPage internal constructor(val cid: String, val extparam: String, val title: String) {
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
    CoboFullPagePullToRefresh(
        state = pullState,
        isRefreshing = target.refreshing,
        onRefresh = { scope.launch { target.refresh() } },
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = topInset),
        colors = fullPagePullToRefreshColors(backgroundColor = pageSurfaceColor()),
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
    revealState: HotSearchRevealState? = null,
    rowSpacing: Dp = 0.dp,
) {
    val showDetail = App.settings.showHotDetail
    val showBadge = App.settings.showHotBadge
    val fadeContentModifier = if (revealState != null && revealState.crossfading) {
        Modifier.graphicsLayer { alpha = revealState.revealAlpha().coerceIn(0f, 1f) }
    } else {
        Modifier
    }
    var hasContent = false
    var rowCursor = 0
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
                        .then(fadeContentModifier)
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
        val sectionStartRow = rowCursor
        rowCursor += visible.size
        itemsIndexed(
            visible,
            key = { index, row -> "hot_${sectionIndex}_${index}_${row.title}" },
            contentType = { _, _ -> "hot_topic" },
        ) { index, row ->
            HotSearchRowRevealCrossfade(
                rowIndex = sectionStartRow + index,
                revealState = revealState,
                showDetail = showDetail,
                showBadge = showBadge,
            ) {
                HotSearchRow(
                    row,
                    showDetail = showDetail,
                    showBadge = showBadge,
                ) {
                    onSearch(row.title)
                }
            }
        }
        itemsIndexed(section.links, key = { i, _ -> "hot_more_${sectionIndex}_$i" }, contentType = { _, _ -> "hot_more" }) { _, link ->
            Box(
                Modifier.fillMaxWidth().then(fadeContentModifier).clickable { onLink(link) }.padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(link.title, color = COUITheme.colorScheme.primary, fontSize = 14.sp)
            }
        }
    }
    if (revealState != null && revealState.crossfading && rowCursor < HotSearchSkeletonSpecs.size) {
        item(key = "hot_skeleton_tail_fade", contentType = "hot_skeleton_tail_fade") {
            HotSearchSkeletonFadeOutStack(
                specs = HotSearchSkeletonSpecs.drop(rowCursor),
                revealState = revealState,
                rowSpacing = rowSpacing,
                showDetail = showDetail,
                showBadge = showBadge,
            )
        }
    }
    if (!hasContent) item {
        Box(Modifier.fillMaxWidth().then(fadeContentModifier)) {
            EmptyState(if (sections.any { it.items.isNotEmpty() }) "当前热搜均已被屏蔽规则隐藏" else "这个榜单暂时没有内容")
        }
    }
}

@Composable
internal fun HotSearchRow(
    item: HotItem,
    showDetail: Boolean = true,
    showBadge: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = COUITheme.colorScheme
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = searchHorizontalPadding(), vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(32.dp).padding(end = 8.dp), contentAlignment = Alignment.Center) {
            HotRankMarker(item)
        }
        Text(
            item.title,
            modifier = Modifier.weight(1f),
            color = colors.onSurface,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (showDetail && item.detail.isNotBlank()) {
            Text(
                formatHotDetail(item.detail),
                modifier = Modifier.padding(start = 8.dp).widthIn(max = 100.dp),
                style = TextStyle(fontFeatureSettings = "tnum"),
                fontSize = 12.sp,
                color = colors.onSurfaceSecondary,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showBadge) {
            Box(
                Modifier.padding(start = 6.dp).defaultMinSize(minWidth = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                HotBadge(item)
            }
        }
    }
}

private val HotPinnedDualToneIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "HotPinnedDualTone",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = addPathNodes(
                "M4.5,4.2H19.5A1.1,1.1 0 0,1 20.6,5.3A1.1,1.1 0 0,1 19.5,6.4H4.5A1.1,1.1 0 0,1 3.4,5.3A1.1,1.1 0 0,1 4.5,4.2Z",
            ),
            fill = SolidColor(Color.Black),
            fillAlpha = 0.38f,
            pathFillType = PathFillType.NonZero,
        )
        addPath(
            pathData = addPathNodes("M12,19.8V9.2M7.2,14.0L12,9.2L16.8,14.0"),
            stroke = SolidColor(Color.Black),
            strokeAlpha = 1f,
            strokeLineWidth = 2.0f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}

private val HotRisingDualToneIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "HotRisingDualTone",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        addPath(
            pathData = addPathNodes(
                "M5.5,16.2L10.3,11.4L13.4,14.3L18.2,8.8V17.4A1.4,1.4 0 0,1 16.8,18.8H6.9A1.4,1.4 0 0,1 5.5,17.4Z",
            ),
            fill = SolidColor(Color.Black),
            fillAlpha = 0.34f,
            pathFillType = PathFillType.NonZero,
        )
        addPath(
            pathData = addPathNodes("M5.5,16.0L10.3,11.2L13.4,14.1L18.4,8.6M13.8,8.6H18.4V13.2"),
            stroke = SolidColor(Color.Black),
            strokeAlpha = 1f,
            strokeLineWidth = 2.0f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        )
    }.build()
}

@Composable
private fun HotRankMarker(item: HotItem) {
    val colors = COUITheme.colorScheme
    val dark = colors.onSurface.luminance() > 0.5f
    val description = when (item.marker) {
        HotMarker.Ranked -> "第${item.rank}名"
        HotMarker.Pinned -> "置顶"
        HotMarker.Rising -> "上升"
        HotMarker.Bullet -> ""
    }
    Box(
        Modifier
            .size(24.dp)
            .clearAndSetSemantics { if (description.isNotEmpty()) contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        when (item.marker) {
            HotMarker.Pinned -> Icon(
                imageVector = HotPinnedDualToneIcon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (dark) Color(0xFFFF6C61) else Color(0xFFEB3B2F),
            )
            HotMarker.Rising -> Icon(
                imageVector = HotRisingDualToneIcon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (dark) Color(0xFFFF944D) else Color(0xFFE86F1C),
            )
            HotMarker.Bullet -> Box(
                Modifier
                    .size(5.dp)
                    .background(colors.onSurfaceSecondary, CircleShape),
            )
            HotMarker.Ranked -> {
                val topThree = item.rank in 1..3
                val color = when (item.rank) {
                    1 -> if (dark) Color(0xFFFF6C61) else Color(0xFFEB3B2F)
                    2 -> if (dark) Color(0xFFFF944D) else Color(0xFFE86F1C)
                    3 -> if (dark) Color(0xFFFFB74D) else Color(0xFFDE9214)
                    else -> colors.onSurfaceSecondary
                }
                Text(
                    item.rank.toString(),
                    color = color,
                    style = TextStyle(
                        fontStyle = FontStyle.Normal,
                        fontFeatureSettings = "tnum",
                    ),
                    fontWeight = if (topThree) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = if (topThree) 15.sp else 14.sp,
                    maxLines = 1,
                )
            }
        }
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

internal fun hotBadgeImageInset(url: String): Dp {
    // Standard flags contain 42px of artwork on a 72px canvas. The _small variant is cropped to 42px.
    return if (hotArtworkFilename(url).endsWith("_small.png", ignoreCase = true)) 5.dp else 0.dp
}

internal fun hotBadgeLabel(item: HotItem): String =
    when (hotArtworkFilename(item.badgeUrl).lowercase().removeSuffix(".png").removeSuffix("_small")) {
        "1_0" -> "新"
        "2_0" -> "热"
        "4_0" -> "爆"
        "8_0" -> "同城"
        "16_0" -> "沸"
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
    if (label.isNotBlank()) {
        val colors = COUITheme.colorScheme
        val dark = colors.onSurface.luminance() > 0.5f
        val (container, content) = when (label) {
            "新", "↑" -> if (dark) {
                Color(0x401A8CFF) to Color(0xFF66B2FF)
            } else {
                Color(0x240066FF) to Color(0xFF0066FF)
            }
            "热" -> if (dark) {
                Color(0x3DFF9533) to Color(0xFFFFA64D)
            } else {
                Color(0x26EB7610) to Color(0xFFCC5E00)
            }
            "爆" -> if (dark) {
                Color(0x40EB493D) to Color(0xFFFF6C61)
            } else {
                Color(0x26EB3B2F) to Color(0xFFDB382C)
            }
            "同城" -> if (dark) {
                Color(0x4034C77B) to Color(0xFF65DB98)
            } else {
                Color(0x2416A65F) to Color(0xFF087D46)
            }
            "沸" -> if (dark) {
                Color(0x40FF7340) to Color(0xFFFF8C61)
            } else {
                Color(0x26F05223) to Color(0xFFD64015)
            }
            else -> (if (dark) Color(0x1AFFFFFF) else Color(0x14000000)) to colors.onSurfaceSecondary
        }
        Box(
            Modifier.clearAndSetSemantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            if (label == "同城") {
                Icon(
                    imageVector = CoboIcons.LocationOutline,
                    contentDescription = null,
                    modifier = Modifier
                        .size(16.dp)
                        .background(container, SquircleShape(4.dp, squircleEnabled = isSquircleEnabled()))
                        .padding(1.dp),
                    tint = content,
                )
                return@Box
            }
            TagView(
                text = label,
                modifier = Modifier.defaultMinSize(minHeight = 16.dp),
                cornerRadius = 4.dp,
                strokeWidth = 0.dp,
                colors = TagViewDefaults.tagViewColors(
                    containerColor = container,
                    contentColor = content,
                ),
            )
        }
        return
    }
    HotArtwork(
        url = item.badgeUrl,
        description = description,
        modifier = Modifier.size(24.dp),
        imageModifier = Modifier.padding(hotBadgeImageInset(item.badgeUrl)),
    ) {}
}

/**
 * 独立二级路由「热搜榜」页面：使用 [App.repo.hotSections] 解析 `106003` 热搜容器，
 * 避免落入通用微博流 [ContainerScreen] 报错。
 */
@Composable
fun HotSearchScreen(
    nav: NavState,
    cid: String,
    title: String = "热搜榜",
) {
    val scope = rememberCoroutineScope()
    val blur = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)

    val requestedFilterType = remember(cid) {
        parseUrlQueryParam("?$cid", "filter_type")
    }
    val initialBoard: HotBoardTab = remember(requestedFilterType) {
        val board = HotBoard.entries.firstOrNull { it.filterType == requestedFilterType } ?: HotBoard.Realtime
        HotBoardTab.Standard(board)
    }
    val startsInCustomSubPage = remember(cid, requestedFilterType) {
        !requestedFilterType.isNullOrBlank() &&
            HotBoard.entries.none { it.filterType == requestedFilterType }
    }

    val configuredOrder = App.settings.hotBoardTabs
    val boards = remember(configuredOrder) {
        configuredOrder + HotBoardTab.AllStandardTabs.filter { it !in configuredOrder }
    }
    var selectedBoard by remember(initialBoard) { mutableStateOf(initialBoard) }
    val effectiveBoard = selectedBoard.takeIf { it in boards } ?: boards.first()
    val boardContents = remember { mutableMapOf<String, HotListContent>() }
    val boardScrolls = remember { mutableMapOf<String, LazyListState>() }
    val subPages = remember(cid, title) {
        mutableStateListOf<HotListPage>().apply {
            if (startsInCustomSubPage) {
                add(HotListPage(cid, "", title.ifBlank { "热搜榜" }))
            }
        }
    }
    val activePage = subPages.lastOrNull()
    val activeContent = activePage?.content ?: boardContents.getOrPut(effectiveBoard.storageKey) {
        HotListContent { force -> App.repo.hotSections(effectiveBoard, force) }
    }
    val listState = activePage?.scroll ?: boardScrolls.getOrPut(effectiveBoard.storageKey) { LazyListState() }
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    LaunchedEffect(activeContent) {
        activeContent.load()
    }
    val locationGranted = remember(nav.current) { hasLocationPermission() }
    val filterRules = ContentFilters.rules
    val showHotSkeleton = activeContent.sections == null && activeContent.error == null
    val hotRevealState = rememberHotSearchRevealState(
        showSkeleton = showHotSkeleton,
        resetKey = activeContent,
    )

    PlatformBackHandler(enabled = subPages.isNotEmpty() && !(startsInCustomSubPage && subPages.size == 1)) {
        subPages.removeAt(subPages.lastIndex)
    }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor()).testTag("hot_search_screen")) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blur, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            CompositionLocalProvider(LocalBackdrop provides if (blur) backdrop else null) {
                HotListRefreshContainer(
                    target = activeContent,
                    topInset = topBarHeight,
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                        contentPadding = PaddingValues(
                            top = glassBarContentTop(topBarHeight, 8.dp),
                            bottom = 16.dp + navBottomPadding(),
                        ),
                    ) {
                        if (activePage == null) {
                            item(key = "hot_board_tabs") {
                                TabRowWithContour(
                                    tabs = boards.map { it.label },
                                    selectedTabIndex = boards.indexOf(effectiveBoard).coerceAtLeast(0),
                                    onTabSelected = { index -> selectedBoard = boards[index] },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = searchHorizontalPadding(), vertical = 8.dp),
                                    height = TabRowDefaults.TabRowWithContourTinyHeight,
                                    cornerRadius = TabRowDefaults.TabRowWithContourTinyCornerRadius,
                                    contourPadding = TabRowDefaults.TabRowWithContourTinyPadding,
                                    // 超过 5 个榜时放宽内边距，让 SegmentedControl 内部横向滚动而不挤扁标签。
                                    segmentPadding = if (boards.size > 5) 10.dp else 4.dp,
                                )
                            }
                        } else if (!(startsInCustomSubPage && subPages.size == 1)) {
                            item(key = "hot_subpage_header") {
                                HotPageHeader(activePage.title) {
                                    subPages.removeAt(subPages.lastIndex)
                                }
                            }
                        }

                        val sections = activeContent.sections
                        if (sections == null || (sections.isEmpty() && activeContent.error != null)) {
                            val error = activeContent.error
                            if (error == null) {
                                hotSearchSkeletonItems(revealState = hotRevealState)
                            } else {
                                item(key = "hot_search_state") {
                                    Box(Modifier.fillMaxWidth()) {
                                        if (hotRevealState.crossfading) {
                                            HotSearchSkeletonFadeOutStack(
                                                specs = HotSearchSkeletonSpecs,
                                                revealState = hotRevealState,
                                                rowSpacing = 0.dp,
                                            )
                                        }
                                        Box(
                                            Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    alpha = if (hotRevealState.crossfading) {
                                                        hotRevealState.revealAlpha().coerceIn(0f, 1f)
                                                    } else {
                                                        1f
                                                    }
                                                },
                                        ) {
                                            ErrorState(error) {
                                                scope.launch { activeContent.refresh() }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            hotSectionItems(
                                sections = sections,
                                rules = filterRules,
                                locationGranted = locationGranted,
                                onSearch = { keyword -> nav.push(Route.TopicFeed(keyword)) },
                                onLink = openLink@{ link ->
                                    if (link.scheme == HotLocationAction) {
                                        nav.push(Route.Nearby)
                                        return@openLink
                                    }
                                    if (com.cobo.app.ui.isWeiboWboxLink(link.scheme)) {
                                        com.cobo.app.ui.openWeiboWboxInOfficialApp(link.scheme)
                                        return@openLink
                                    }
                                    val next = HotListPage.from(link)
                                    if (next != null) {
                                        if (subPages.lastOrNull()?.cid != next.cid || subPages.lastOrNull()?.extparam != next.extparam) {
                                            subPages.add(next)
                                        }
                                    } else {
                                        resolveWeiboLink(link.scheme)?.let { nav.push(Route.Web(it, link.title)) }
                                    }
                                },
                                revealState = hotRevealState,
                                rowSpacing = 0.dp,
                            )
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blur) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    val railActive = LocalVerticalRailActive.current
                    val backHotSearch: () -> Unit = {
                        if (subPages.isNotEmpty() && !(startsInCustomSubPage && subPages.size == 1)) {
                            subPages.removeAt(subPages.lastIndex)
                        } else {
                            nav.pop()
                        }
                    }
                    PublishVerticalRailTopButtons(
                        ownerKey = "hot_search",
                        topButtons = listOf(
                            backRailButton(onClick = backHotSearch),
                            VerticalRailButton(
                                icon = COUIIcons.Refresh,
                                contentDescription = "刷新",
                                slotKey = "refresh",
                                onClick = { scope.launch { activeContent.refresh() } },
                            ),
                        ),
                    )
                    SmallTopAppBar(
                        title = activePage?.title ?: title.ifBlank { "热搜榜" },
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = {
                            if (!railActive) BackIconButton(backHotSearch)
                        },
                        actions = {
                            if (!railActive) {
                                HighlightedIconButton(
                                    onClick = { scope.launch { activeContent.refresh() } },
                                    modifier = Modifier.couiTopAppBarActionItem().testTag("hot_search_refresh"),
                                ) {
                                    Icon(COUIIcons.Refresh, "刷新", Modifier.size(22.dp))
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}
