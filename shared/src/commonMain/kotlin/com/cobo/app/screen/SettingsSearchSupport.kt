package com.cobo.app.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.roundToIntRect
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.cobo.app.App
import com.cobo.app.data.MeIconStyle
import com.cobo.app.platform.LocalBackRouteIsTop
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.LocalVerticalRailCameraCenterY
import com.cobo.app.ui.LocalVerticalRailController
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.VerticalRailButton
import com.cobo.app.ui.VerticalRailContent
import com.cobo.app.ui.VerticalRailInlineSearchSlot
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Back
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Search
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.isDarkTheme
import com.cobo.app.ui.TopBarOverscrollTracker
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.topBarOverscroll
import com.cobo.app.ui.wallpaperCardColors
import io.github.suqi8.coui.kmp.anim.COUIEase
import io.github.suqi8.coui.kmp.anim.COUIMoveEase
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ProvideAppBarMaterialRecorder
import io.github.suqi8.coui.kmp.basic.rememberAppBarVeiledBackdrop
import io.github.suqi8.coui.kmp.basic.SearchResultGroupCardDefaults
import io.github.suqi8.coui.kmp.basic.SearchTextMatcher
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.SliderPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.squircle.squircleSurface
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.LocalContentColor
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.delay

internal enum class SettingsRowType {
    Switch,
    Arrow,
    Dropdown,
    Custom,
}

/** 一条支持搜索过滤的设置项，渲染时按过滤后的实际位置动态分配 [CardListPosition]。 */
internal class SettingsEntry(
    val id: String,
    val title: String,
    val summary: String = "",
    val keywords: String = "",
    val visible: Boolean = true,
    val animateVisibility: Boolean = false,
    val rowType: SettingsRowType = SettingsRowType.Custom,
    val content: @Composable (CardListPosition) -> Unit,
) {
    fun matchScore(groupTitle: String, terms: List<String>): Int = SearchTextMatcher.scoreItem(
        title = title,
        terms = terms,
        summary = summary,
        keywords = keywords,
        groupTitle = groupTitle,
    )
}

internal data class SettingsGroupSection(
    val key: String,
    val title: String,
    val entries: List<SettingsEntry>,
    /** 与前一个卡片共享分组标题（例如「其他」下独立的退出卡片）时传入同一 headerGroupKey，避免重复渲染分组标题。 */
    val headerGroupKey: String = key,
    /** 关联的一级分组枚举，用于在 [SearchResultGroupCard] 顶部绘制对应分组图标。 */
    val group: SettingsGroup? = null,
)

internal class SettingsEntryHighlight(
    val rawTitle: String,
    val rawSummary: String,
    val title: AnnotatedString,
    val summary: AnnotatedString?,
)

internal class SettingsSearchGroupMatch(
    val section: SettingsGroupSection,
    val headerTitle: AnnotatedString,
    val breadcrumb: String,
    val highlightedBreadcrumb: AnnotatedString?,
    val entryHighlights: Map<String, SettingsEntryHighlight>,
)

/** 搜索结果渲染上下文：为空时走普通设置项渲染，非空时启用 COUI 关键词高亮与路径副标题。 */
internal data class SettingsSearchRenderContext(
    val terms: List<String> = emptyList(),
    val breadcrumb: String = "",
    val highlightedBreadcrumb: AnnotatedString? = null,
    val currentHighlight: SettingsEntryHighlight? = null,
) {
    val isSearchResult: Boolean get() = terms.isNotEmpty()
}

internal val LocalSettingsSearchRenderContext = compositionLocalOf { SettingsSearchRenderContext() }

internal fun parseSettingsSearchTerms(query: String): List<String> = SearchTextMatcher.parseTerms(query)

internal fun cardPositionFor(index: Int, total: Int): CardListPosition = when {
    total <= 1 -> CardListPosition.Full
    index == 0 -> CardListPosition.Head
    index == total - 1 -> CardListPosition.Tail
    else -> CardListPosition.Middle
}

internal fun searchResultCardPositionFor(index: Int, total: Int): CardListPosition =
    SearchResultGroupCardDefaults.itemPositionFor(index, total)

/**
 * 按相关性分值过滤并重排设置分组与条目；查询为空时原样返回。
 *
 * 非空查询时对齐 ColorOS 系统设置搜索：共享同一 [SettingsGroupSection.headerGroupKey] 的子卡片
 * （例如「其他」和「退出登录」）会合并到同一张分组结果卡片下，统一由组内最高命中分排序。
 */
internal fun filterSettingsGroups(
    groups: List<SettingsGroupSection>,
    terms: List<String>,
    checkActive: () -> Unit = {},
): List<SettingsGroupSection> {
    if (terms.isEmpty()) return groups

    class GroupBucket(
        val template: SettingsGroupSection,
        val scoredEntries: MutableList<Pair<SettingsEntry, Int>> = ArrayList(),
    )

    val buckets = LinkedHashMap<String, GroupBucket>()
    for (section in groups) {
        for (entry in section.entries) {
            checkActive()
            if (!entry.visible) continue
            val score = entry.matchScore(section.title, terms)
            if (score > 0) {
                val bucket = buckets.getOrPut(section.headerGroupKey) {
                    GroupBucket(template = section.copy(key = section.headerGroupKey))
                }
                bucket.scoredEntries.add(entry to score)
            }
        }
    }

    return buckets.values
        .map { bucket ->
            val sorted = bucket.scoredEntries.sortedByDescending { it.second }
            bucket.template.copy(entries = sorted.map { it.first }) to sorted.first().second
        }
        .sortedByDescending { it.second }
        .map { it.first }
}

internal fun buildSettingsSearchSnapshot(
    groups: List<SettingsGroupSection>,
    trimmedQuery: String,
    parentTitle: String,
    primaryColor: Color,
    checkActive: () -> Unit = {},
): SettingsSearchSnapshot {
    val terms = parseSettingsSearchTerms(trimmedQuery)
    val filtered = filterSettingsGroups(groups, terms, checkActive)
    val matchedGroups = ArrayList<SettingsSearchGroupMatch>(filtered.size)
    for (group in filtered) {
        checkActive()
        val headerTitle = SearchTextMatcher.highlightText(group.title, terms, primaryColor)
        val breadcrumb = if (parentTitle.isNotBlank() && parentTitle != group.title) {
            "$parentTitle > ${group.title}"
        } else {
            group.title
        }
        val highlightedBreadcrumb = breadcrumb.takeIf { it.isNotBlank() }?.let {
            SearchTextMatcher.highlightText(it, terms, primaryColor)
        }
        val entryHighlights = HashMap<String, SettingsEntryHighlight>(group.entries.size)
        for (entry in group.entries) {
            checkActive()
            val hTitle = SearchTextMatcher.highlightText(entry.title, terms, primaryColor)
            val hSummary = entry.summary.takeIf { it.isNotBlank() }?.let {
                SearchTextMatcher.highlightText(it, terms, primaryColor)
            } ?: highlightedBreadcrumb
            entryHighlights[entry.id] = SettingsEntryHighlight(
                rawTitle = entry.title,
                rawSummary = entry.summary,
                title = hTitle,
                summary = hSummary,
            )
        }
        matchedGroups.add(
            SettingsSearchGroupMatch(
                section = group,
                headerTitle = headerTitle,
                breadcrumb = breadcrumb,
                highlightedBreadcrumb = highlightedBreadcrumb,
                entryHighlights = entryHighlights,
            ),
        )
    }
    return SettingsSearchSnapshot(
        query = trimmedQuery,
        terms = terms,
        groups = matchedGroups,
    )
}

internal fun LazyListScope.settingsGroupRows(section: SettingsGroupSection) {
    val entries = section.entries
    val visibleCount = entries.count { it.visible }
    var visibleIndex = 0
    entries.forEach { entry ->
        if (!entry.visible && !entry.animateVisibility) return@forEach
        val position = if (entry.visible) cardPositionFor(visibleIndex++, visibleCount) else null
        item(key = "row-${section.key}-${entry.id}", contentType = entry.rowType) {
            if (entry.animateVisibility) {
                var lastPosition by remember { mutableStateOf(position ?: CardListPosition.Middle) }
                if (position != null) lastPosition = position
                AnimatedVisibility(
                    visible = entry.visible,
                    enter = expandVertically(animationSpec = tween(220)) + fadeIn(animationSpec = tween(180)),
                    exit = shrinkVertically(animationSpec = tween(200)) + fadeOut(animationSpec = tween(150)),
                ) {
                    SettingsCardRow(entry, position ?: lastPosition)
                }
            } else {
                SettingsCardRow(entry, requireNotNull(position))
            }
        }
    }
}

@Composable
private fun SettingsCardRow(
    entry: SettingsEntry,
    position: CardListPosition,
    context: SettingsSearchRenderContext = LocalSettingsSearchRenderContext.current,
) {
    val colors = wallpaperCardColors()
    val top = position == CardListPosition.Head || position == CardListPosition.Full
    val bottom = position == CardListPosition.Tail || position == CardListPosition.Full
    val radius = CardDefaults.GroupCornerRadius
    val gap = if (bottom && !context.isSearchResult) 8.dp else 0.dp
    val modifier = Modifier.fillMaxWidth().padding(bottom = gap)
    val surface = if (top || bottom) {
        val topRadius = if (top) radius else 0.dp
        val bottomRadius = if (bottom) radius else 0.dp
        modifier.squircleSurface(
            color = colors.color,
            topStart = topRadius,
            topEnd = topRadius,
            bottomStart = bottomRadius,
            bottomEnd = bottomRadius,
            weight = CardDefaults.GroupWeight,
        )
    } else {
        modifier.background(colors.color)
    }
    CompositionLocalProvider(
        LocalContentColor provides colors.contentColor,
        LocalSettingsSearchRenderContext provides context,
    ) {
        Column(surface) { entry.content(position) }
    }
}

@Composable
private fun SettingsSearchHeader(
    groupMatch: SettingsSearchGroupMatch,
    modifier: Modifier,
) {
    val colors = SearchResultGroupCardDefaults.colors(cardColors = wallpaperCardColors())
    val section = groupMatch.section
    Row(
        modifier = modifier
            .testTag("settings_search_group_${section.headerGroupKey}")
            .fillMaxWidth()
            .squircleSurface(
                color = colors.cardColors.color,
                topStart = CardDefaults.GroupCornerRadius,
                topEnd = CardDefaults.GroupCornerRadius,
                bottomEnd = 0.dp,
                bottomStart = 0.dp,
                weight = CardDefaults.GroupWeight,
            )
            .padding(SearchResultGroupCardDefaults.HeaderPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val settingsGroup = section.group
        if (settingsGroup != null) {
            Box(
                modifier = Modifier.size(SearchResultGroupCardDefaults.HeaderIconSize),
                contentAlignment = Alignment.Center,
            ) {
                SettingsSearchGroupIcon(settingsGroup)
            }
            Spacer(Modifier.width(SearchResultGroupCardDefaults.HeaderIconSpacing))
        }
        Text(
            text = groupMatch.headerTitle,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Medium,
            color = colors.headerColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SettingsSearchGroupIcon(group: SettingsGroup) {
    val scheme = COUITheme.colorScheme
    val tint = when (App.settings.meIconStyle) {
        MeIconStyle.Monochrome -> scheme.onBackground
        MeIconStyle.Colorful -> group.hubTint().resolve(isDarkTheme())
        MeIconStyle.Accent -> scheme.primary
    }
    Icon(
        imageVector = group.hubIcon(),
        contentDescription = null,
        modifier = Modifier.size(SearchResultGroupCardDefaults.HeaderIconSize),
        tint = tint,
    )
}

internal data class SettingsSearchSnapshot(
    val query: String,
    val terms: List<String>,
    val groups: List<SettingsSearchGroupMatch>,
)

@Composable
internal fun SettingsSearchResultsLayer(
    results: SettingsSearchSnapshot?,
    searchExpanded: Boolean,
    listState: LazyListState,
    topBarHeight: Dp,
    modifier: Modifier = Modifier,
    overscroll: TopBarOverscrollTracker? = null,
) {
    val density = LocalDensity.current
    val risePx = with(density) { SearchResultGroupCardDefaults.RiseDistance.toPx() }
    val visible = results != null
    var frozenResults by remember { mutableStateOf(results) }
    if (results != null) {
        frozenResults = results
    }
    val progress = remember { Animatable(if (visible) 1f else 0f) }
    var entering by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible) {
            entering = progress.value <= 0.01f
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = SearchResultGroupCardDefaults.EnterDurationMillis,
                    easing = COUIMoveEase,
                ),
            )
        } else {
            entering = false
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = SearchResultGroupCardDefaults.ExitDurationMillis,
                    easing = COUIEase,
                ),
            )
        }
    }

    var warmStage by remember { mutableIntStateOf(0) }
    LaunchedEffect(searchExpanded) {
        if (searchExpanded && warmStage < 4) {
            delay(90L)
            for (step in (warmStage + 1)..4) {
                withFrameNanos { }
                warmStage = step
            }
        }
    }

    val showingOverlay = visible || progress.value > 0.001f
    val displayResults = if (visible) results else frozenResults
    if (!showingOverlay && (!searchExpanded || warmStage == 0)) return

    val hasResults = displayResults != null && displayResults.groups.isNotEmpty()
    val warmSwitchEntries = remember {
        List(4) { idx ->
            SettingsEntry(id = "__warm_switch_$idx", title = " ", summary = " ", rowType = SettingsRowType.Switch) { pos ->
                SettingsSwitchRow(checked = false, onCheckedChange = {}, title = " ", summary = " ", cardListPosition = pos)
            }
        }
    }
    val warmArrowEntries = remember {
        List(3) { idx ->
            SettingsEntry(id = "__warm_arrow_$idx", title = " ", summary = " ", rowType = SettingsRowType.Arrow) { pos ->
                SettingsArrowRow(title = " ", summary = " ", cardListPosition = pos)
            }
        }
    }
    val warmDropdownEntries = remember {
        List(2) { idx ->
            SettingsEntry(id = "__warm_dropdown_$idx", title = " ", summary = " ", rowType = SettingsRowType.Dropdown) { pos ->
                SettingsDropdownRow(
                    items = listOf(" "),
                    selectedIndex = 0,
                    title = " ",
                    summary = " ",
                    cardListPosition = pos,
                    onSelectedIndexChange = {},
                )
            }
        }
    }
    val warmGroupMatch = remember {
        SettingsSearchGroupMatch(
            section = SettingsGroupSection(key = "__warm", title = " ", entries = emptyList()),
            headerTitle = AnnotatedString(" "),
            breadcrumb = " ",
            highlightedBreadcrumb = AnnotatedString(" "),
            entryHighlights = emptyMap(),
        )
    }
    val warmContext = remember {
        SettingsSearchRenderContext(
            terms = listOf(" "),
            breadcrumb = " ",
            highlightedBreadcrumb = AnnotatedString(" "),
            currentHighlight = SettingsEntryHighlight(" ", " ", AnnotatedString(" "), AnnotatedString(" ")),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .then(if (!showingOverlay) Modifier.clearAndSetSemantics {} else Modifier)
            .drawWithContent {
                if (showingOverlay) drawContent()
            }
            .graphicsLayer {
                val p = progress.value.coerceIn(0f, 1f)
                alpha = if (showingOverlay) p else 0f
                translationY = if (showingOverlay && entering) (1f - p) * risePx else 0f
            },
    ) {
        if (showingOverlay && displayResults != null && !hasResults) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = glassBarContentTop(topBarHeight, SearchResultGroupCardDefaults.FirstCardTopSpacing),
                        bottom = 24.dp + navBottomPadding(),
                    ),
            ) {
                EmptyState("未找到与「${displayResults.query}」相关的设置")
            }
        }

        val listPlacedOnScreen = showingOverlay && hasResults
        LazyColumn(
            state = listState,
            userScrollEnabled = listPlacedOnScreen,
            modifier = Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    if (listPlacedOnScreen) {
                        layout(placeable.width, placeable.height) {
                            placeable.place(0, 0)
                        }
                    } else {
                        layout(0, 0) {
                            placeable.place(constraints.maxWidth + 100, 0)
                        }
                    }
                }
                .then(
                    if (listPlacedOnScreen) {
                        Modifier
                            .topBarOverscroll(overscroll)
                            .scrollEndHaptic()
                            .overScrollVertical()
                            .testTag("settings_search_results_list")
                    } else {
                        Modifier.clearAndSetSemantics {}
                    },
                ),
            contentPadding = PaddingValues(
                start = 12.dp,
                top = glassBarContentTop(topBarHeight, SearchResultGroupCardDefaults.FirstCardTopSpacing),
                end = 12.dp,
                bottom = 24.dp + navBottomPadding(),
            ),
        ) {
            if (listPlacedOnScreen && displayResults != null) {
                displayResults.groups.forEachIndexed { groupIndex, groupMatch ->
                    val section = groupMatch.section
                    item(key = "search-group-${section.headerGroupKey}", contentType = "header") {
                        SettingsSearchHeader(
                            groupMatch = groupMatch,
                            modifier = Modifier.padding(
                                top = if (groupIndex == 0) 0.dp else SearchResultGroupCardDefaults.CardSpacing,
                            ),
                        )
                    }
                    itemsIndexed(
                        items = section.entries,
                        key = { _, entry -> "search-row-${section.headerGroupKey}-${entry.id}" },
                        contentType = { _, entry -> entry.rowType },
                    ) { index, entry ->
                        val rowContext = SettingsSearchRenderContext(
                            terms = displayResults.terms,
                            breadcrumb = groupMatch.breadcrumb,
                            highlightedBreadcrumb = groupMatch.highlightedBreadcrumb,
                            currentHighlight = groupMatch.entryHighlights[entry.id],
                        )
                        SettingsCardRow(
                            entry = entry,
                            position = searchResultCardPositionFor(index, section.entries.size),
                            context = rowContext,
                        )
                    }
                }
            } else if (warmStage > 0) {
                item(key = "__warm_header", contentType = "header") {
                    SettingsSearchHeader(groupMatch = warmGroupMatch, modifier = Modifier)
                }
                val switches = if (warmStage >= 2) 4 else 2
                itemsIndexed(
                    items = warmSwitchEntries.subList(0, switches),
                    key = { _, e -> e.id },
                    contentType = { _, e -> e.rowType },
                ) { _, e ->
                    SettingsCardRow(e, CardListPosition.Middle, warmContext)
                }
                if (warmStage >= 2) {
                    val arrows = if (warmStage >= 3) 3 else 1
                    itemsIndexed(
                        items = warmArrowEntries.subList(0, arrows),
                        key = { _, e -> e.id },
                        contentType = { _, e -> e.rowType },
                    ) { _, e ->
                        SettingsCardRow(e, CardListPosition.Middle, warmContext)
                    }
                }
                if (warmStage >= 4) {
                    itemsIndexed(
                        items = warmDropdownEntries,
                        key = { _, e -> e.id },
                        contentType = { _, e -> e.rowType },
                    ) { idx, e ->
                        val pos = if (idx == warmDropdownEntries.lastIndex) CardListPosition.Tail else CardListPosition.Middle
                        SettingsCardRow(e, pos, warmContext)
                    }
                }
            }
        }
    }
}

/** 支持搜索高亮的箭头设置项，直接复用 COUI [ArrowPreference] 的 String / AnnotatedString 重载。 */
@Composable
internal fun SettingsArrowRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    endActions: @Composable RowScope.() -> Unit = {},
    cardListPosition: CardListPosition = CardListPosition.None,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    val searchCtx = LocalSettingsSearchRenderContext.current
    if (!searchCtx.isSearchResult) {
        ArrowPreference(
            title = title,
            modifier = modifier,
            summary = summary,
            endActions = endActions,
            cardListPosition = cardListPosition,
            onClick = onClick,
            enabled = enabled,
        )
        return
    }
    val primaryColor = COUITheme.colorScheme.primary
    val cached = searchCtx.currentHighlight
    val highlightedTitle = if (cached != null && cached.rawTitle == title) {
        cached.title
    } else {
        remember(title, searchCtx.terms, primaryColor) {
            SearchTextMatcher.highlightText(title, searchCtx.terms, primaryColor)
        }
    }
    val nonBlankSummary = summary?.takeIf { it.isNotBlank() }
    val highlightedSummary = when {
        nonBlankSummary == null && searchCtx.highlightedBreadcrumb != null -> searchCtx.highlightedBreadcrumb
        cached != null && nonBlankSummary != null && cached.rawSummary == nonBlankSummary -> cached.summary
        else -> {
            val resolvedSummary = nonBlankSummary ?: searchCtx.breadcrumb.takeIf { it.isNotBlank() }
            remember(resolvedSummary, searchCtx.terms, primaryColor) {
                resolvedSummary?.let { SearchTextMatcher.highlightText(it, searchCtx.terms, primaryColor) }
            }
        }
    }
    ArrowPreference(
        title = highlightedTitle,
        modifier = modifier,
        summary = highlightedSummary,
        endActions = endActions,
        cardListPosition = cardListPosition,
        onClick = onClick,
        enabled = enabled,
    )
}

/** 支持搜索高亮的开关设置项，直接复用 COUI [SwitchPreference] 的 String / AnnotatedString 重载。 */
@Composable
internal fun SettingsSwitchRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    cardListPosition: CardListPosition = CardListPosition.None,
    enabled: Boolean = true,
) {
    val searchCtx = LocalSettingsSearchRenderContext.current
    if (!searchCtx.isSearchResult) {
        SwitchPreference(
            checked = checked,
            onCheckedChange = onCheckedChange,
            title = title,
            summary = summary,
            modifier = modifier,
            cardListPosition = cardListPosition,
            enabled = enabled,
        )
        return
    }
    val primaryColor = COUITheme.colorScheme.primary
    val cached = searchCtx.currentHighlight
    val highlightedTitle = if (cached != null && cached.rawTitle == title) {
        cached.title
    } else {
        remember(title, searchCtx.terms, primaryColor) {
            SearchTextMatcher.highlightText(title, searchCtx.terms, primaryColor)
        }
    }
    val nonBlankSummary = summary?.takeIf { it.isNotBlank() }
    val highlightedSummary = when {
        nonBlankSummary == null && searchCtx.highlightedBreadcrumb != null -> searchCtx.highlightedBreadcrumb
        cached != null && nonBlankSummary != null && cached.rawSummary == nonBlankSummary -> cached.summary
        else -> {
            val resolvedSummary = nonBlankSummary ?: searchCtx.breadcrumb.takeIf { it.isNotBlank() }
            remember(resolvedSummary, searchCtx.terms, primaryColor) {
                resolvedSummary?.let { SearchTextMatcher.highlightText(it, searchCtx.terms, primaryColor) }
            }
        }
    }
    SwitchPreference(
        checked = checked,
        onCheckedChange = onCheckedChange,
        title = highlightedTitle,
        summary = highlightedSummary,
        modifier = modifier,
        cardListPosition = cardListPosition,
        enabled = enabled,
    )
}

/** 支持搜索高亮的下拉设置项，直接复用 COUI [OverlayDropdownPreference] 的 String / AnnotatedString 重载。 */
@Composable
internal fun SettingsDropdownRow(
    items: List<String>,
    selectedIndex: Int,
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    cardListPosition: CardListPosition = CardListPosition.None,
    enabled: Boolean = true,
    onSelectedIndexChange: (Int) -> Unit,
) {
    val searchCtx = LocalSettingsSearchRenderContext.current
    if (!searchCtx.isSearchResult) {
        OverlayDropdownPreference(
            items = items,
            selectedIndex = selectedIndex,
            title = title,
            summary = summary,
            modifier = modifier,
            cardListPosition = cardListPosition,
            enabled = enabled,
            onSelectedIndexChange = onSelectedIndexChange,
        )
        return
    }
    val primaryColor = COUITheme.colorScheme.primary
    val cached = searchCtx.currentHighlight
    val highlightedTitle = if (cached != null && cached.rawTitle == title) {
        cached.title
    } else {
        remember(title, searchCtx.terms, primaryColor) {
            SearchTextMatcher.highlightText(title, searchCtx.terms, primaryColor)
        }
    }
    val nonBlankSummary = summary?.takeIf { it.isNotBlank() }
    val highlightedSummary = when {
        nonBlankSummary == null && searchCtx.highlightedBreadcrumb != null -> searchCtx.highlightedBreadcrumb
        cached != null && nonBlankSummary != null && cached.rawSummary == nonBlankSummary -> cached.summary
        else -> {
            val resolvedSummary = nonBlankSummary ?: searchCtx.breadcrumb.takeIf { it.isNotBlank() }
            remember(resolvedSummary, searchCtx.terms, primaryColor) {
                resolvedSummary?.let { SearchTextMatcher.highlightText(it, searchCtx.terms, primaryColor) }
            }
        }
    }
    OverlayDropdownPreference(
        items = items,
        selectedIndex = selectedIndex,
        title = highlightedTitle,
        summary = highlightedSummary,
        modifier = modifier,
        cardListPosition = cardListPosition,
        enabled = enabled,
        onSelectedIndexChange = onSelectedIndexChange,
    )
}

/**
 * 设置页顶部栏：默认展示返回与标题、右上角搜索按钮，点击后展开 COUI 搜索栏实时过滤设置项。
 */
@Composable
internal fun SettingsSearchTopBar(
    title: String,
    query: String,
    expanded: Boolean,
    onQueryChange: (String) -> Unit,
    onExpandedChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    overscroll: TopBarOverscrollTracker? = null,
    onSearchCancel: (() -> Unit)? = null,
    placeholder: String = "搜索设置、拼音或首字母",
    searchButtonContentDescription: String = "搜索设置",
    showSearchButton: Boolean = true,
    searchBarTestTag: String = "settings_search_bar",
    extraActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val pageColor = pageContainerColor()
    val verticalRailActive = LocalVerticalRailActive.current
    val railController = LocalVerticalRailController.current
    val isTopRoute = LocalBackRouteIsTop.current
    val closeSearchAction: () -> Unit = onSearchCancel ?: {
        onQueryChange("")
        onExpandedChange(false)
    }
    if (verticalRailActive && railController != null && isTopRoute) {
        val railOwnerKey = "settings_topbar_$title"
        val railOwnerToken = remember(title) { Any() }
        val railContent = VerticalRailContent(
            ownerKey = railOwnerKey,
            topButtons = if (expanded) {
                listOf(
                    VerticalRailButton(
                        icon = COUIIcons.Close,
                        contentDescription = "关闭搜索",
                        active = true,
                        slotKey = "close_search",
                        onClick = closeSearchAction,
                    ),
                )
            } else {
                buildList {
                    add(
                        VerticalRailButton(
                            icon = COUIIcons.Back,
                            contentDescription = "返回",
                            slotKey = "back",
                            onClick = onBack,
                        ),
                    )
                    if (showSearchButton) {
                        add(
                            VerticalRailButton(
                                icon = COUIIcons.Search,
                                contentDescription = searchButtonContentDescription,
                                slotKey = "search",
                                onClick = { onExpandedChange(true) },
                            ),
                        )
                    }
                }
            },
            bottomButtons = emptyList(),
        )
        SideEffect { railController.publish(railContent, railOwnerToken) }
        DisposableEffect(railController, railOwnerKey, railOwnerToken) {
            onDispose { railController.clear(railOwnerKey, railOwnerToken) }
        }
    }
    PinnedBarDensity {
        val rawStatusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val barRowHeight = TopAppBarDefaults.SmallTopAppBarCenterHeight
        val cameraCenterY = LocalVerticalRailCameraCenterY.current
        val statusBarTop = when {
            verticalRailActive && cameraCenterY != null -> (cameraCenterY - barRowHeight / 2f).coerceAtLeast(12.dp)
            verticalRailActive -> maxOf(rawStatusTop, 12.dp)
            else -> rawStatusTop
        }
        val pageBarHeight = statusBarTop + barRowHeight
        val scrollFraction = rememberListScrollFraction(listState, overscroll)
        val blur = com.cobo.app.ui.blurEffectsEnabled()
        val upstream = LocalBackdrop.current
        val searchBarBackdrop = if (blur && upstream != null) {
            rememberAppBarVeiledBackdrop(
                scrollFraction = scrollFraction,
                containerColor = pageColor,
                backdrop = upstream,
            ) ?: upstream
        } else {
            null
        }
        Box(
            modifier.fillMaxWidth(),
        ) {
            ProvideAppBarMaterialRecorder(null) {
                AppBarSurface(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = scrollFraction,
                ) {
                    Box(Modifier.fillMaxWidth().height(pageBarHeight))
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusBarTop)
                    .height(barRowHeight),
                contentAlignment = Alignment.Center,
            ) {
                val settingsTitleContent: @Composable () -> Unit = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!verticalRailActive) {
                            BackIconButton(onClick = onBack)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = title,
                            fontSize = with(LocalDensity.current) { TopAppBarDefaults.ToolbarTitleTextSize.toSp() },
                            fontWeight = FontWeight(550),
                            color = COUITheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (verticalRailActive) {
                    VerticalRailInlineSearchSlot(
                        expanded = expanded,
                        titleContent = settingsTitleContent,
                        searchContent = {
                            TopAppBarSearchBar(
                                query = query,
                                onQueryChange = onQueryChange,
                                expanded = true,
                                onExpandedChange = { active ->
                                    if (!active) onQueryChange("")
                                    onExpandedChange(active)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag(searchBarTestTag),
                                placeholder = placeholder,
                                cancelText = null,
                                onSearch = { /* 输入即实时过滤，无需额外提交动作 */ },
                                onCancel = closeSearchAction,
                                showSearchButton = false,
                                searchButtonContentDescription = searchButtonContentDescription,
                                backdrop = searchBarBackdrop,
                                gradientColor = Color.Transparent,
                                extraActions = null,
                                titleContent = {},
                                trailingIcon = {
                                    if (query.isNotEmpty()) {
                                        SettingsSearchClearButton(onClick = { onQueryChange("") })
                                    }
                                },
                            )
                        },
                    )
                } else {
                TopAppBarSearchBar(
                    query = query,
                    onQueryChange = onQueryChange,
                    expanded = expanded,
                    onExpandedChange = { active ->
                        if (!active) onQueryChange("")
                        onExpandedChange(active)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(searchBarTestTag),
                    placeholder = placeholder,
                    cancelText = "取消",
                    onSearch = { /* 输入即实时过滤，无需额外提交动作 */ },
                    onCancel = closeSearchAction,
                    showSearchButton = showSearchButton,
                    searchButtonContentDescription = searchButtonContentDescription,
                    backdrop = searchBarBackdrop,
                    gradientColor = Color.Transparent,
                    extraActions = extraActions,
                    titleContent = settingsTitleContent,
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            SettingsSearchClearButton(onClick = { onQueryChange("") })
                        }
                    },
                )
                }
            }
        }
    }
}

@Composable
private fun SettingsSearchClearButton(onClick: () -> Unit) {
    val clearTint = COUITheme.colorScheme.onSurface.copy(alpha = 0.28f)
    Canvas(
        modifier = Modifier
            .size(36.dp)
            .semantics { contentDescription = "清除" }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        val unit = size.width / 36f
        drawCircle(clearTint, radius = 9f * unit)
        val path = Path().apply {
            moveTo(18f, 16.868f)
            lineTo(15.031f, 13.898f)
            lineTo(13.899f, 15.03f)
            lineTo(16.869f, 18f)
            lineTo(13.898f, 20.97f)
            lineTo(15.03f, 22.101f)
            lineTo(18f, 19.131f)
            lineTo(20.97f, 22.101f)
            lineTo(22.102f, 20.969f)
            lineTo(19.132f, 18f)
            lineTo(22.101f, 15.03f)
            lineTo(20.969f, 13.899f)
            close()
        }
        withTransform({ scale(unit, unit, Offset.Zero) }) {
            drawPath(path, Color.White)
        }
    }
}

@Composable
internal fun SettingsWarmupProbe(step: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {}
            .drawWithContent {}
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(0, 0) {
                    placeable.place(constraints.maxWidth + 100, 0)
                }
            },
    ) {
        if (step == 1) {
            val e1 = remember {
                SettingsEntry(id = "__probe_sw", title = " ", summary = " ", rowType = SettingsRowType.Switch) { pos ->
                    SettingsSwitchRow(checked = false, onCheckedChange = {}, title = " ", summary = " ", cardListPosition = pos)
                }
            }
            val e2 = remember {
                SettingsEntry(id = "__probe_ar", title = " ", summary = " ", rowType = SettingsRowType.Arrow) { pos ->
                    SettingsArrowRow(title = " ", summary = " ", cardListPosition = pos)
                }
            }
            SettingsCardRow(e1, CardListPosition.Head)
            SettingsCardRow(e2, CardListPosition.Tail)
        } else if (step == 2) {
            val e3 = remember {
                SettingsEntry(id = "__probe_dd", title = " ", summary = " ", rowType = SettingsRowType.Dropdown) { pos ->
                    SettingsDropdownRow(
                        items = listOf(" "),
                        selectedIndex = 0,
                        title = " ",
                        cardListPosition = pos,
                        onSelectedIndexChange = {},
                    )
                }
            }
            SettingsCardRow(e3, CardListPosition.Full)
            SliderPreference(
                value = 1f,
                onValueChange = {},
                title = " ",
                valueRange = 0.7f..1.5f,
                steps = 15,
            )
            val probeBackdrop = if (com.cobo.app.ui.blurEffectsEnabled()) rememberLayerBackdrop() else null
            TopAppBarSearchBar(
                query = "",
                onQueryChange = {},
                expanded = false,
                onExpandedChange = {},
                modifier = Modifier.fillMaxWidth(),
                backdrop = probeBackdrop,
                gradientColor = Color.Transparent,
            )
        }
    }
}
