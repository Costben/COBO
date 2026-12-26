@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi::class,
)

package com.cobo.app.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.ContentFilterRules
import com.cobo.app.data.ContentFilters
import com.cobo.app.data.HotBoardTab
import com.cobo.app.data.HotLink
import com.cobo.app.data.Membership
import com.cobo.app.data.SearchSuggestEntry
import com.cobo.app.data.User
import com.cobo.app.data.buildSearchSuggestEntries
import com.cobo.app.data.visibleSearchHistory
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.MemberBadge
import com.cobo.app.ui.components.fmtCount
import io.github.suqi8.coui.kmp.anim.COUIInEase
import io.github.suqi8.coui.kmp.basic.CapsuleOutlineShape
import io.github.suqi8.coui.kmp.basic.ChipColors
import io.github.suqi8.coui.kmp.basic.ChipDefaults
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.SearchHistoryDeleteIcon
import io.github.suqi8.coui.kmp.basic.SearchHistoryExpandIcon
import io.github.suqi8.coui.kmp.basic.SearchHistoryViewDefaults
import io.github.suqi8.coui.kmp.basic.SearchTextMatcher
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.basic.Close
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Stable
class SearchDiscoverState {
    /** 设置里勾选并排好序的热搜榜（标准榜 + 单个垂类榜混排）；空表示整个热搜区块隐藏。 */
    val boards: List<HotBoardTab>
        get() = App.settings.hotBoardTabs

    /** 用户点过的榜。它被设置页关掉之后要退回可见的第一个，所以单独存一个可空的「心愿」。 */
    private var pickedBoard by mutableStateOf<HotBoardTab?>(null)

    /** 当前显示的榜；一个都没勾时是 null，调用方据此整块不渲染。 */
    val hotBoard: HotBoardTab?
        get() = pickedBoard?.takeIf { it in boards } ?: boards.firstOrNull()

    /** 每个榜按 storageKey 独立缓存，来回切不用重拉。 */
    private val boardContents = mutableMapOf<String, HotListContent>()

    private fun contentFor(tab: HotBoardTab): HotListContent =
        boardContents.getOrPut(tab.storageKey) {
            HotListContent { force -> App.repo.hotSections(tab, force) }
        }

    internal val currentList: HotListContent? get() = page?.content ?: hotBoard?.let(::contentFor)

    private val pages = androidx.compose.runtime.mutableStateListOf<HotListPage>()
    val page: HotListPage? get() = pages.lastOrNull()

    fun openPage(page: HotListPage) {
        if (this.page?.cid != page.cid || this.page?.extparam != page.extparam) pages.add(page)
    }

    fun backToPreviousBoard() {
        if (pages.isNotEmpty()) pages.removeAt(pages.lastIndex)
    }

    fun clearPages() = pages.clear()

    var suggestions by mutableStateOf<List<SearchSuggestEntry>>(emptyList())
        internal set
    var editingHistoryItem by mutableStateOf<String?>(null)

    fun selectHotBoard(board: HotBoardTab) {
        if (board == pickedBoard) return
        pickedBoard = board
    }

    fun clearEditing() {
        editingHistoryItem = null
    }

    suspend fun ensureHotLoaded() {
        hotBoard?.let { contentFor(it).load() }
    }
}

@Composable
fun rememberSearchDiscoverState(): SearchDiscoverState = remember { SearchDiscoverState() }

@Composable
fun BindSearchSuggestionsEffect(
    state: SearchDiscoverState,
    query: String,
    active: Boolean,
    submitted: String = "",
) {
    LaunchedEffect(state, query, active, submitted) {
        val keyword = query.trim()
        if (!active || keyword.isBlank() || keyword == submitted) {
            state.suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(250)
        state.suggestions = try {
            val result = App.repo.suggestResult(keyword)
            buildSearchSuggestEntries(result.keywords, result.users)
        } catch (c: CancellationException) {
            throw c
        } catch (_: Throwable) {
            emptyList()
        }
    }
}

fun Modifier.dismissHistoryEditingOnTap(state: SearchDiscoverState): Modifier =
    this.pointerInput(state) {
        detectTapGestures(
            onTap = {
                if (state.editingHistoryItem != null) {
                    state.clearEditing()
                }
            },
        )
    }

internal fun filterSearchHistoryItems(
    history: List<String>,
    terms: List<String>,
): List<String> {
    if (terms.isEmpty()) return history
    return history.mapNotNull { keyword ->
        val score = SearchTextMatcher.scoreItem(title = keyword, terms = terms)
        if (score > 0) keyword to score else null
    }.sortedByDescending { it.second }.map { it.first }
}

fun LazyListScope.searchDiscoverItems(
    state: SearchDiscoverState,
    suggesting: Boolean,
    locationGranted: Boolean,
    history: List<String>,
    onSelectKeyword: (String) -> Unit,
    onRetryHot: () -> Unit,
    onOpenLink: (HotLink) -> Unit,
    onSelectUser: (User) -> Unit = { onSelectKeyword(it.name) },
    filterRules: ContentFilterRules = ContentFilters.rules,
    query: String = "",
    onSelectHotKeyword: (String) -> Unit = onSelectKeyword,
    hotRevealState: HotSearchRevealState? = null,
) {
    val foldHistory = App.settings.foldSearchHistory
    val displayedHistory = visibleSearchHistory(history, App.settings.searchHistoryEnabled)
    if (suggesting) {
        val terms = SearchTextMatcher.parseTerms(query)
        val matchedHistory = filterSearchHistoryItems(displayedHistory, terms)
        if (matchedHistory.isNotEmpty()) {
            item(key = "search_history_filtered_panel") {
                CoboSearchHistoryPanel(
                    items = matchedHistory,
                    editingItem = state.editingHistoryItem,
                    onItemClick = { keyword -> onSelectKeyword(keyword) },
                    onStartEditing = { keyword -> state.editingHistoryItem = keyword },
                    onCancelEditing = { state.clearEditing() },
                    onRemoveItem = { keyword ->
                        if (state.editingHistoryItem == keyword) state.clearEditing()
                        App.settings.removeSearchHistory(keyword)
                    },
                    onDeleteAllClick = {
                        state.clearEditing()
                        App.settings.clearSearchHistory()
                    },
                    title = "搜索历史",
                    deleteIconDescription = "清空搜索历史",
                    foldable = foldHistory,
                    highlightTerms = terms,
                )
            }
        }
        itemsIndexed(
            state.suggestions,
            key = { index, entry ->
                when (entry) {
                    is SearchSuggestEntry.Keyword -> "kw_${index}_${entry.term}"
                    is SearchSuggestEntry.Account -> "user_${entry.user.id}"
                }
            },
        ) { _, entry ->
            when (entry) {
                is SearchSuggestEntry.Keyword -> SuggestionRow(entry.term) {
                    state.clearEditing()
                    onSelectKeyword(entry.term)
                }
                is SearchSuggestEntry.Account -> SuggestedUserRow(entry.user) {
                    state.clearEditing()
                    onSelectUser(entry.user)
                }
            }
        }
        return
    }
    val page = state.page
    if (page != null) {
        item(key = "hot_subpage_header") {
            HotPageHeader(page.title, state::backToPreviousBoard)
        }
    } else {
        if (displayedHistory.isNotEmpty()) {
            item(key = "search_history_panel") {
                CoboSearchHistoryPanel(
                    items = displayedHistory,
                    editingItem = state.editingHistoryItem,
                    onItemClick = { keyword -> onSelectKeyword(keyword) },
                    onStartEditing = { keyword -> state.editingHistoryItem = keyword },
                    onCancelEditing = { state.clearEditing() },
                    onRemoveItem = { keyword ->
                        if (state.editingHistoryItem == keyword) state.clearEditing()
                        App.settings.removeSearchHistory(keyword)
                    },
                    onDeleteAllClick = {
                        state.clearEditing()
                        App.settings.clearSearchHistory()
                    },
                    title = "搜索历史",
                    deleteIconDescription = "清空搜索历史",
                    foldable = foldHistory,
                )
            }
        }
        if (state.boards.isEmpty()) return
        item(key = "hot_search_header") {
            HotSearchSectionHeader(state)
        }
    }
    val list = state.currentList ?: return
    val sections = list.sections
    if (sections == null || (sections.isEmpty() && list.error != null)) {
        val error = list.error
        if (error == null && hotRevealState != null) {
            hotSearchSkeletonItems(revealState = hotRevealState)
        } else {
            item(key = "hot_search_state") {
                Box(Modifier.fillMaxWidth()) {
                    if (hotRevealState != null && hotRevealState.crossfading) {
                        HotSearchSkeletonFadeOutStack(
                            specs = HotSearchSkeletonSpecs,
                            revealState = hotRevealState,
                            rowSpacing = 8.dp,
                        )
                    }
                    if (error != null) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    alpha = if (hotRevealState != null && hotRevealState.crossfading) {
                                        hotRevealState.revealAlpha().coerceIn(0f, 1f)
                                    } else {
                                        1f
                                    }
                                },
                        ) {
                            ErrorState(error, onRetry = onRetryHot)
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
            onSearch = onSelectHotKeyword,
            onLink = onOpenLink,
            revealState = hotRevealState,
            rowSpacing = 8.dp,
        )
    }
}

/**
 * 热搜区块头部：勾了多个榜时显示迷你标签栏（COUI `SegmentButton.Tiny` 那一档）；
 * 只勾一个榜时没有可切的东西，在标签栏位置显示「`<榜单名>`热搜」小标题，样式同「搜索历史」。
 *
 * 标签里切的是 [HotBoardTab]：标准榜切 `106003` 的 `filter_type`，垂类榜直接拉取对应单个垂类分榜。
 */
@Composable
private fun HotSearchSectionHeader(state: SearchDiscoverState) {
    val boards = state.boards
    val current = state.hotBoard ?: return
    val horizontalPadding = searchHorizontalPadding()
    // 只勾了一个榜时没有可切的东西，在原本标签栏位置改用和「搜索历史」同款的小标题。
    if (boards.size == 1) {
        Text(
            text = current.singleTitle,
            color = SearchHistoryViewDefaults.colors().titleColor,
            style = SearchHistoryViewDefaults.titleTextStyle(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = horizontalPadding,
                    vertical = SearchHistoryViewDefaults.TitleMarginVertical,
                ),
        )
        return
    }
    TabRowWithContour(
        tabs = boards.map { it.label },
        selectedTabIndex = boards.indexOf(current).coerceAtLeast(0),
        onTabSelected = { index -> state.selectHotBoard(boards[index]) },
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 8.dp),
        height = TabRowDefaults.TabRowWithContourTinyHeight,
        cornerRadius = TabRowDefaults.TabRowWithContourTinyCornerRadius,
        contourPadding = TabRowDefaults.TabRowWithContourTinyPadding,
        // 五个格子挤在整行里时用 4dp 避免「全部热搜」放不下；超过五个时放宽交给控件内部横向滚动。
        segmentPadding = if (boards.size > 5) 10.dp else 4.dp,
    )
}

@Composable
fun SuggestionRow(
    term: String,
    horizontalPadding: androidx.compose.ui.unit.Dp = searchHorizontalPadding(),
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            COUIIcons.Search,
            null,
            Modifier.size(16.dp),
            tint = scheme.onSurfaceSecondary,
        )
        Spacer(Modifier.width(10.dp))
        Text(
            term,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 搜索联想第 5–7 位的推荐大V/官方号行：头像+认证标、昵称、会员标与粉丝数，点击直达主页。 */
@Composable
private fun SuggestedUserRow(
    user: User,
    horizontalPadding: Dp = searchHorizontalPadding(),
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = horizontalPadding, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(user.avatar, 28.dp, verifiedKind = user.verifiedKind)
        Spacer(Modifier.width(10.dp))
        Text(
            text = user.name,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        if (user.membership != Membership.None) {
            Spacer(Modifier.width(5.dp))
            MemberBadge(user.membership, compact = true, rank = user.mbrank)
        }
        if (user.followers > 0) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "粉丝: ${fmtCount(user.followers)}",
                fontSize = 12.sp,
                color = scheme.onSurfaceSecondary,
                maxLines = 1,
            )
        }
    }
}

private val HistoryEase = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)
private val HistoryPressSpring = spring<Float>(dampingRatio = 1f, stiffness = 438.65f)
private val HistoryChipPressedLight = Color(0x1F000000)
private val HistoryChipPressedDark = Color(0x33FFFFFF)

private fun Density.historyChipPressScale(size: Size): Float {
    val area = size.width.toDp().value * size.height.toDp().value
    val minArea = 48f * 48f
    val maxArea = 328f * 220f
    return when {
        area <= minArea -> 0.92f
        area >= maxArea -> 0.98f
        else -> {
            val t = COUIInEase.transform((area - minArea) / (maxArea - minArea))
            0.92f + (0.98f - 0.92f) * t
        }
    }
}

@Composable
fun CoboSearchHistoryPanel(
    items: List<String>,
    editingItem: String?,
    onItemClick: (String) -> Unit,
    onStartEditing: (String) -> Unit,
    onCancelEditing: () -> Unit,
    onRemoveItem: (String) -> Unit,
    onDeleteAllClick: () -> Unit,
    title: String,
    deleteIconDescription: String,
    foldable: Boolean = true,
    highlightTerms: List<String> = emptyList(),
) {
    val scope = rememberCoroutineScope()
    val viewAlpha = remember { Animatable(1f) }
    var clearingAll by remember { mutableStateOf(false) }
    var expanded by remember(highlightTerms, foldable) { mutableStateOf(false) }
    var hasOverflow by remember(highlightTerms, foldable) { mutableStateOf(false) }
    LaunchedEffect(hasOverflow) {
        if (!hasOverflow) expanded = false
    }
    val colors = SearchHistoryViewDefaults.colors()
    val anyEditing = editingItem != null

    LaunchedEffect(items.isEmpty()) {
        if (items.isNotEmpty() && !clearingAll && viewAlpha.value < 1f) {
            viewAlpha.snapTo(1f)
        }
    }

    val horizontalPadding = searchHorizontalPadding()

    val reveal by animateFloatAsState(
        targetValue = if (foldable && expanded) 1f else 0f,
        animationSpec = tween(durationMillis = 240, easing = HistoryEase),
        label = "searchHistoryReveal",
    )
    HistoryPanelLayout(
        foldable = foldable,
        reveal = { reveal },
        modifier = Modifier
            .graphicsLayer { alpha = viewAlpha.value }
            .padding(
                start = horizontalPadding,
                top = 0.dp,
                end = horizontalPadding,
                bottom = 12.dp,
            ),
        header = { overflow ->
            SideEffect { hasOverflow = overflow }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = SearchHistoryViewDefaults.TitleMarginVertical),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val canToggle = foldable && overflow
                val actionLabel = if (expanded) "收起搜索历史" else "展开搜索历史"
                val toggleInteraction = remember { MutableInteractionSource() }
                Row(
                    modifier = if (canToggle) {
                        Modifier
                            .testTag("search_history_expand_toggle")
                            .clickable(
                                interactionSource = toggleInteraction,
                                indication = null,
                                enabled = !clearingAll,
                                role = Role.Button,
                                onClickLabel = actionLabel,
                            ) {
                                if (anyEditing) {
                                    onCancelEditing()
                                } else {
                                    expanded = !expanded
                                }
                            }
                    } else {
                        Modifier
                    },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        color = colors.titleColor,
                        style = SearchHistoryViewDefaults.titleTextStyle(),
                    )
                    if (canToggle) {
                        Box(
                            modifier = Modifier
                                .padding(start = 2.dp)
                                .size(SearchHistoryViewDefaults.ExpandButtonSize),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = SearchHistoryExpandIcon,
                                contentDescription = actionLabel,
                                modifier = Modifier
                                    .size(SearchHistoryViewDefaults.ExpandIconSize)
                                    .graphicsLayer { rotationZ = 180f * reveal },
                                tint = colors.expandIconColor,
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .padding(end = SearchHistoryViewDefaults.DeleteIconEndMargin)
                        .size(SearchHistoryViewDefaults.DeleteIconSize)
                        .clickable(enabled = !clearingAll) {
                            clearingAll = true
                            onCancelEditing()
                            scope.launch {
                                viewAlpha.animateTo(
                                    targetValue = 0f,
                                    animationSpec = tween(durationMillis = 300, easing = HistoryEase),
                                )
                                onDeleteAllClick()
                                clearingAll = false
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SearchHistoryDeleteIcon,
                        contentDescription = deleteIconDescription,
                        modifier = Modifier.size(SearchHistoryViewDefaults.DeleteIconSize),
                        tint = colors.deleteIconColor,
                    )
                }
            }
        },
    ) {
        items.forEach { item ->
            key(item) {
                SearchHistoryChip(
                    item = item,
                    isEditing = editingItem == item,
                    anyEditing = anyEditing,
                    highlightTerms = highlightTerms,
                    onClick = { onItemClick(item) },
                    onStartEditing = { onStartEditing(item) },
                    onCancelEditing = onCancelEditing,
                    onCommitRemove = { onRemoveItem(item) },
                )
            }
        }
    }
}

private const val CollapsedHistoryRows = 2

@Composable
private fun HistoryPanelLayout(
    modifier: Modifier,
    foldable: Boolean,
    reveal: () -> Float,
    header: @Composable (hasOverflow: Boolean) -> Unit,
    chips: @Composable () -> Unit,
) {
    SubcomposeLayout(modifier.fillMaxWidth().clipToBounds()) { constraints ->
        val spacing = SearchHistoryViewDefaults.FlowItemSpacing.roundToPx()
        val lineSpacing = SearchHistoryViewDefaults.FlowLineSpacing.roundToPx()
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val rows = mutableListOf<MutableList<Placeable>>()
        var used = 0
        for (node in subcompose("chips", chips)) {
            val chip = node.measure(loose)
            if (rows.isEmpty() || used + spacing + chip.width > constraints.maxWidth) {
                rows.add(mutableListOf())
                used = 0
            }
            if (rows.last().isNotEmpty()) used += spacing
            rows.last().add(chip)
            used += chip.width
        }

        val title = subcompose("header") { header(foldable && rows.size > CollapsedHistoryRows) }.single().measure(loose)
        val heights = rows.map { line -> line.maxOf { it.height } }
        val folded = if (foldable) heights.take(CollapsedHistoryRows) else heights
        val foldedHeight = folded.sum() + lineSpacing * (folded.size - 1).coerceAtLeast(0)
        val fullHeight = heights.sum() + lineSpacing * (heights.size - 1).coerceAtLeast(0)
        val visibleHeight = foldedHeight + ((fullHeight - foldedHeight) * reveal()).roundToInt()
        val chipsTop = title.height + SearchHistoryViewDefaults.FlowMarginTop.roundToPx()
        layout(constraints.maxWidth, chipsTop + visibleHeight) {
            title.placeRelative(0, 0)
            var y = 0
            for ((index, line) in rows.withIndex()) {
                if (y >= visibleHeight) break
                var x = 0
                for (chip in line) {
                    chip.placeRelative(x, chipsTop + y + (heights[index] - chip.height) / 2)
                    x += chip.width + spacing
                }
                y += heights[index] + lineSpacing
            }
        }
    }
}

@Composable
private fun SearchHistoryChip(
    item: String,
    isEditing: Boolean,
    anyEditing: Boolean,
    highlightTerms: List<String>,
    onClick: () -> Unit,
    onStartEditing: () -> Unit,
    onCancelEditing: () -> Unit,
    onCommitRemove: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val insideMargin = COUITheme.dimens.chip.insideMargin
    val chipColors: ChipColors = ChipDefaults.chipColors()
    val containerColor = chipColors.containerColor
    val contentColor = chipColors.contentColor

    var removing by remember(item) { mutableStateOf(false) }
    var committed by remember(item) { mutableStateOf(false) }
    val latestRemoving by rememberUpdatedState(removing)
    val latestCommitted by rememberUpdatedState(committed)
    val latestCommit by rememberUpdatedState(onCommitRemove)

    val removeProgress = remember(item) { Animatable(1f) }
    LaunchedEffect(removing) {
        if (removing) {
            removeProgress.animateTo(0f, tween(durationMillis = 250, easing = HistoryEase))
            committed = true
            latestCommit()
        }
    }
    DisposableEffect(item) {
        onDispose {
            if (latestRemoving && !latestCommitted) {
                latestCommit()
            }
        }
    }

    val reveal by animateFloatAsState(
        targetValue = if (isEditing) 1f else 0f,
        animationSpec = tween(durationMillis = 280, easing = HistoryEase),
        label = "historyChipDeleteReveal",
    )

    val interactionSource = remember { MutableInteractionSource() }
    val dismissInteractionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scaleProgress by animateFloatAsState(
        targetValue = if (!removing && isPressed) 1f else 0f,
        animationSpec = HistoryPressSpring,
        label = "historyChipPressScale",
    )
    val tintProgress = remember { Animatable(0f) }
    LaunchedEffect(removing, isPressed) {
        if (!removing && isPressed) {
            tintProgress.animateTo(1f, HistoryPressSpring)
        } else if (removing) {
            tintProgress.snapTo(0f)
        } else if (tintProgress.value > 0f) {
            tintProgress.animateTo(0f, HistoryPressSpring)
        }
    }

    val dark = COUITheme.colorScheme.background.luminance() < 0.5f
    val pressTint = if (dark) HistoryChipPressedDark else HistoryChipPressedLight
    val fillColor = if (tintProgress.value > 0f) {
        pressTint.copy(alpha = pressTint.alpha * tintProgress.value).compositeOver(containerColor)
    } else {
        containerColor
    }

    val squircleEnabled = isSquircleEnabled()
    val shape = remember(squircleEnabled) {
        CapsuleOutlineShape(cornerRadius = null, squircleEnabled = squircleEnabled)
    }
    var chipSize by remember { mutableStateOf(Size.Zero) }
    val pressEndRatio = remember(chipSize, density) {
        if (chipSize == Size.Zero) 0.94f else with(density) { historyChipPressScale(chipSize) }
    }

    val startPadding = insideMargin.calculateStartPadding(layoutDirection)
    val endPadding = insideMargin.calculateEndPadding(layoutDirection)
    val topPadding = insideMargin.calculateTopPadding()
    val bottomPadding = insideMargin.calculateBottomPadding()
    val dismissStartPadding = ChipDefaults.DismissIconStartPadding
    val dismissEndPadding = ChipDefaults.DismissIconEndPadding
    val dismissIconSize = ChipDefaults.DismissIconSize

    val removeScale = removeProgress.value
    Layout(
        content = {
            Box(
                modifier = Modifier
                    .onSizeChanged { chipSize = Size(it.width.toFloat(), it.height.toFloat()) }
                    .graphicsLayer {
                        val pressScale = 1f - (1f - pressEndRatio) * scaleProgress
                        val shrinkScale = 0.8f + 0.2f * removeScale
                        val scale = pressScale * shrinkScale
                        scaleX = scale
                        scaleY = scale
                        alpha = removeScale
                    }
                    .widthIn(max = ChipDefaults.MaxWidth)
                    .clip(CircleShape)
                    .drawBehind {
                        drawOutline(shape.createOutline(size, layoutDirection, this), fillColor)
                    }
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = !removing,
                        onClick = {
                            if (anyEditing) {
                                onCancelEditing()
                            } else {
                                onClick()
                            }
                        },
                        onLongClick = {
                            if (!removing) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onStartEditing()
                            }
                        },
                    ),
            ) {
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = SearchHistoryViewDefaults.ChipHeight)
                        .padding(start = startPadding, top = topPadding, bottom = bottomPadding),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val highlightColor = COUITheme.colorScheme.primary
                    val displayText = remember(item, highlightTerms, highlightColor) {
                        if (highlightTerms.isEmpty()) {
                            AnnotatedString(item)
                        } else {
                            SearchTextMatcher.highlightText(item, highlightTerms, highlightColor)
                        }
                    }
                    Text(
                        text = displayText,
                        color = contentColor,
                        style = ChipDefaults.textStyle(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = ChipDefaults.TextMaxWidth),
                    )
                    Layout(
                        content = {
                            if (isEditing || reveal > 0.01f) {
                                Box(
                                    modifier = Modifier
                                        .size(dismissIconSize)
                                        .graphicsLayer {
                                            val f = reveal.coerceIn(0f, 1f)
                                            val iconScale = 0.3f + 0.7f * f
                                            scaleX = iconScale
                                            scaleY = iconScale
                                            alpha = f
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = COUIIcons.Basic.Close,
                                        contentDescription = null,
                                        modifier = Modifier.size(dismissIconSize),
                                        tint = contentColor,
                                    )
                                }
                            }
                            if (isEditing && !removing) {
                                Box(
                                    modifier = Modifier
                                        .size(ChipDefaults.DismissButtonSize)
                                        .testTag("search_history_delete")
                                        .semantics {
                                            contentDescription = "删除 $item"
                                        }
                                        .clickable(
                                            interactionSource = dismissInteractionSource,
                                            indication = null,
                                            role = Role.Button,
                                            onClick = { removing = true },
                                        ),
                                )
                            }
                        },
                    ) { measurables, constraints ->
                        val endPx = endPadding.roundToPx()
                        val fullSlotPx = dismissStartPadding.roundToPx() +
                            dismissIconSize.roundToPx() +
                            dismissEndPadding.roundToPx()
                        val slotWidth = (endPx + (fullSlotPx - endPx) * reveal)
                            .roundToInt()
                            .coerceIn(0, constraints.maxWidth)
                        val slotHeight = SearchHistoryViewDefaults.ChipHeight.roundToPx()
                        val loose = Constraints(
                            minWidth = 0,
                            maxWidth = constraints.maxWidth,
                            minHeight = 0,
                            maxHeight = constraints.maxHeight,
                        )
                        val iconPlaceable = if (isEditing || reveal > 0.01f) {
                            measurables.firstOrNull()?.measure(loose)
                        } else {
                            null
                        }
                        val hitPlaceable = if (isEditing && !removing) {
                            val hitIdx = if (iconPlaceable != null) 1 else 0
                            measurables.getOrNull(hitIdx)?.measure(loose)
                        } else {
                            null
                        }
                        layout(slotWidth, slotHeight) {
                            val iconX = (dismissStartPadding.toPx() * reveal).roundToInt()
                            iconPlaceable?.let { icon ->
                                val iconY = (slotHeight - icon.height) / 2
                                icon.place(iconX, iconY)
                                hitPlaceable?.let { hit ->
                                    val hitX = iconX + (icon.width - hit.width) / 2
                                    val hitY = (slotHeight - hit.height) / 2
                                    hit.place(hitX, hitY)
                                }
                            }
                        }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val placeable = measurables.single().measure(constraints)
        val width = if (removeScale >= 0.999f) {
            placeable.width
        } else {
            (placeable.width * removeScale).roundToInt().coerceAtLeast(0)
        }
        layout(width, placeable.height) {
            placeable.place((width - placeable.width) / 2, 0)
        }
    }
}
