package com.cobo.app.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.AnywhereButtonTarget
import com.cobo.app.data.AnywhereContext
import com.cobo.app.data.AnywhereEngine
import com.cobo.app.data.ApiException
import com.cobo.app.data.ContentFilters
import com.cobo.app.data.DetailInitialSection
import com.cobo.app.data.FeedPage
import com.cobo.app.data.FilterSurface
import com.cobo.app.data.SearchSort
import com.cobo.app.data.Status
import com.cobo.app.data.SuperTopicCheckInResult
import com.cobo.app.data.SuperTopicHotEntry
import com.cobo.app.data.SuperTopicInfo
import com.cobo.app.data.SuperTopicPage
import com.cobo.app.data.SuperTopicTab
import com.cobo.app.data.SuperTopicTabKind
import com.cobo.app.data.buildSuperTopicHotItems
import com.cobo.app.data.buildSuperTopicHotTopicItems
import com.cobo.app.data.buildSuperTopicLocalSuggestions
import com.cobo.app.data.buildSuperTopicMatchedUsers
import com.cobo.app.data.checkInSuperTopic
import com.cobo.app.data.cleanSuperTopicTitle
import com.cobo.app.data.defaultSuperTopicTabs
import com.cobo.app.data.filterStatusesForSuperTopic
import com.cobo.app.data.requestSuperTopicRiskVerify
import com.cobo.app.data.setSuperTopicFollow
import com.cobo.app.data.shouldFilterStatus
import com.cobo.app.data.statusMatchesKeywordLocally
import com.cobo.app.data.superTopicFollowState
import com.cobo.app.data.superTopicId
import com.cobo.app.data.superTopicWebSearchUrl
import com.cobo.app.data.visibleSearchHistory
import com.cobo.app.platform.PlatformBackHandler
import com.cobo.app.platform.PlatformPrefs
import com.cobo.app.platform.urlEncode
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.LocalActiveFeedWallpaper
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.Route
import com.cobo.app.ui.VerticalRailButton
import com.cobo.app.ui.VerticalRailInlineSearchSlot
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.CoboFullPagePullToRefresh
import com.cobo.app.ui.components.CoboRefreshSpinner
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.FoldableIntroText
import com.cobo.app.ui.components.FullPageRefreshHoldMillis
import com.cobo.app.ui.components.FullPageRefreshTexts
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.SectionTitle
import com.cobo.app.ui.components.StatusCard
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.components.performToggleFeedback
import com.cobo.app.ui.expandOrigin
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberExpandOrigin
import com.cobo.app.ui.recordTopStrip
import com.cobo.app.ui.rememberBarDensity
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberSharedTopStripBackdrop
import com.cobo.app.ui.topBarScrollPx
import com.cobo.app.ui.twoRowPagerScrollAlpha
import com.cobo.app.ui.wallpaperCardColors
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.ChipTabData
import io.github.suqi8.coui.kmp.basic.ChipTabDefaults
import io.github.suqi8.coui.kmp.basic.ChipTabGroup
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.SearchHistoryViewDefaults
import io.github.suqi8.coui.kmp.basic.SearchTextMatcher
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBar
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.All
import io.github.suqi8.coui.kmp.icon.extended.Community
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.Favorites
import io.github.suqi8.coui.kmp.icon.extended.GridView
import io.github.suqi8.coui.kmp.icon.extended.Image
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Layers
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.extended.Promotions
import io.github.suqi8.coui.kmp.icon.extended.Recent
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Keeps the existing feed's request serialization, refresh and duplicate filtering. */
class SuperTopicStore(
    containerId: String,
    val readOnly: Boolean = false,
    loader: suspend (String?) -> SuperTopicPage,
) {
    var info by mutableStateOf<SuperTopicInfo?>(null)
        private set
    var tabs by mutableStateOf<List<SuperTopicTab>>(emptyList())
        private set
    var lastRequestWasRefresh = true
        private set
    private val cursors = HashSet<String>()
    val feed = FeedStore(containerId, readOnly = readOnly) { cursor, _ ->
        lastRequestWasRefresh = cursor == null
        val page = loader(cursor)
        if (cursor == null) cursors.clear() else cursors.add(cursor)
        if (page.nextCursor != null && page.nextCursor in cursors) {
            throw ApiException("超话分页游标重复，请刷新或网页查看")
        }
        info = page.info
        if (page.tabs.isNotEmpty()) tabs = page.tabs
        FeedPage(page.items, page.nextCursor)
    }
}

/**
 * 超话内搜索状态持有器：支持本地已加载帖子即时匹配、服务端按综合/最新/最热搜索与翻页、
 * 严格超话归属过滤与一键查看全部结果。
 */
@Stable
class SuperTopicInSearchStore(
    private val containerId: String,
    private val titleProvider: () -> String,
    private val minMatchedPerLoad: Int = 8,
    private val maxPagesPerLoad: Int = 3,
    private val loader: suspend (
        title: String,
        keyword: String,
        page: Int,
        sort: SearchSort,
        force: Boolean,
    ) -> FeedPage,
) {
    var expanded by mutableStateOf(false)
        private set
    var input by mutableStateOf("")
        private set
    var submitted by mutableStateOf("")
        private set
    var sort by mutableStateOf(SearchSort.Comprehensive)
        private set
    var strictMatch by mutableStateOf(true)
        private set
    val matchedItems = mutableStateListOf<Status>()
    val rawItems = mutableStateListOf<Status>()
    var page by mutableIntStateOf(1)
        private set
    var end by mutableStateOf(false)
        private set
    var completed by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var loginRequired by mutableStateOf(false)
        private set
    private var generation = 0

    val activeItems: List<Status>
        get() = if (strictMatch) matchedItems else rawItems

    val filteredOutCount: Int
        get() = (rawItems.size - matchedItems.size).coerceAtLeast(0)

    val isShowingSubmitted: Boolean
        get() = submitted.isNotBlank() && input.trim() == submitted

    fun open() {
        expanded = true
    }

    fun updateInput(next: String) {
        input = next
        if (next.isBlank()) {
            generation++
            clearResults()
        }
    }

    fun cancel() {
        generation++
        expanded = false
        input = ""
        clearResults()
    }

    fun selectSort(newSort: SearchSort): Boolean {
        if (newSort == sort) return false
        sort = newSort
        return submitted.isNotBlank()
    }

    fun setStrictMatchMode(strict: Boolean) {
        strictMatch = strict
    }

    fun replaceStatus(updated: Status) {
        val rawIdx = rawItems.indexOfFirst { it.id == updated.id }
        if (rawIdx >= 0) rawItems[rawIdx] = updated
        val matchedIdx = matchedItems.indexOfFirst { it.id == updated.id }
        if (matchedIdx >= 0) matchedItems[matchedIdx] = updated
    }

    fun removeStatus(id: String) {
        rawItems.removeAll { it.id == id }
        matchedItems.removeAll { it.id == id }
    }

    private fun clearResults() {
        submitted = ""
        strictMatch = true
        matchedItems.clear()
        rawItems.clear()
        page = 1
        end = false
        completed = false
        loading = false
        loadingMore = false
        refreshing = false
        error = null
        loginRequired = false
    }

    suspend fun search(
        rawKeyword: String = input,
        refresh: Boolean = false,
        force: Boolean = true,
    ) {
        val keyword = rawKeyword.trim()
        if (keyword.isBlank()) return
        input = keyword
        submitted = keyword
        val reqGen = ++generation
        val currentSort = sort
        val currentTitle = titleProvider()
        if (refresh) {
            refreshing = true
        } else {
            loading = true
            strictMatch = true
            completed = false
            rawItems.clear()
            matchedItems.clear()
        }
        loadingMore = false
        error = null
        loginRequired = false
        end = false
        page = 1
        try {
            var nextPage = 1
            var scanned = 0
            val seenRaw = HashSet<String>()
            val seenMatched = HashSet<String>()
            val collectedRaw = ArrayList<Status>()
            val collectedMatched = ArrayList<Status>()
            var reachedEnd = false
            while (scanned < maxPagesPerLoad && !reachedEnd) {
                val res = loader(currentTitle, keyword, nextPage, currentSort, if (nextPage == 1) force else false)
                if (reqGen != generation) return
                val newlyAdded = res.items.filter { seenRaw.add(it.id) }
                collectedRaw.addAll(newlyAdded)
                filterStatusesForSuperTopic(newlyAdded, containerId, currentTitle).forEach { status ->
                    if (seenMatched.add(status.id)) collectedMatched.add(status)
                }
                nextPage++
                scanned++
                if (res.items.isEmpty()) {
                    reachedEnd = true
                } else if (collectedMatched.size >= minMatchedPerLoad) {
                    break
                }
            }
            rawItems.clear()
            rawItems.addAll(collectedRaw)
            matchedItems.clear()
            matchedItems.addAll(collectedMatched)
            page = nextPage
            end = reachedEnd
            completed = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (reqGen == generation) {
                loginRequired = e is ApiException && (e.errno == "-100" || e.errno == "432")
                error = if (loginRequired) {
                    "请先登录后再搜索超话内容"
                } else {
                    e.message?.takeIf { it.isNotBlank() } ?: "超话内搜索失败，请重试"
                }
            }
        } finally {
            if (reqGen == generation) {
                loading = false
                refreshing = false
            }
        }
    }

    suspend fun loadMore() {
        if (submitted.isBlank() || loading || loadingMore || refreshing || end || error != null) return
        val reqGen = generation
        val nextPage = page
        val keyword = submitted
        val currentSort = sort
        val currentTitle = titleProvider()
        loadingMore = true
        try {
            val existingIds = rawItems.mapTo(HashSet()) { it.id }
            val existingMatchedIds = matchedItems.mapTo(HashSet()) { it.id }
            var addedMatched = 0
            var scanned = 0
            var curPage = nextPage
            var reachedEnd = false
            while (scanned < maxPagesPerLoad && !reachedEnd) {
                val res = loader(currentTitle, keyword, curPage, currentSort, false)
                if (reqGen != generation) return
                val newlyAdded = res.items.filter { existingIds.add(it.id) }
                rawItems.addAll(newlyAdded)
                filterStatusesForSuperTopic(newlyAdded, containerId, currentTitle).forEach { status ->
                    if (existingMatchedIds.add(status.id)) {
                        matchedItems.add(status)
                        addedMatched++
                    }
                }
                curPage++
                scanned++
                if (res.items.isEmpty()) {
                    reachedEnd = true
                } else if (!strictMatch || addedMatched >= minMatchedPerLoad) {
                    break
                }
            }
            page = curPage
            if (reachedEnd) end = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            if (reqGen == generation) {
                loginRequired = e is ApiException && (e.errno == "-100" || e.errno == "432")
                error = if (loginRequired) {
                    "请先登录后再搜索超话内容"
                } else {
                    e.message?.takeIf { it.isNotBlank() } ?: "加载更多失败"
                }
            }
        } finally {
            if (reqGen == generation) loadingMore = false
        }
    }
}

private val SuperTopicSearchSortTabs = listOf(
    ChipTabData(label = SearchSort.Comprehensive.label, icon = COUIIcons.All),
    ChipTabData(label = SearchSort.Latest.label, icon = COUIIcons.Recent),
    ChipTabData(label = SearchSort.Hot.label, icon = COUIIcons.Promotions),
)

@Composable
fun SuperTopicScreen(nav: NavState, containerId: String, fallbackUrl: String) {
    val baseId = remember(containerId) { superTopicId(containerId) ?: containerId }
    val scope = rememberCoroutineScope()
    var tabs by remember(baseId) { mutableStateOf(defaultSuperTopicTabs(baseId)) }
    val stores = remember(baseId) { mutableStateMapOf<String, SuperTopicStore>() }
    val listStates = remember(baseId) { mutableStateMapOf<String, LazyListState>() }

    fun storeFor(tab: SuperTopicTab): SuperTopicStore =
        stores.getOrPut(tab.containerId) {
            SuperTopicStore(tab.containerId, readOnly = App.repo.guest) { cursor ->
                App.repo.superTopicTab(baseId, tab.containerId, cursor)
            }
        }

    fun listStateFor(tab: SuperTopicTab): LazyListState =
        listStates.getOrPut(tab.containerId) { LazyListState() }

    val defaultTab = tabs.first()
    val defaultStore = storeFor(defaultTab)
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { tabs.size })
    val backdrop = rememberLayerBackdrop()
    val wallpaperBackdrop = rememberLayerBackdrop()
    val blur = blurEffectsEnabled()
    val hasWallpaper = LocalActiveFeedWallpaper.current != null
    val followBackdrop = if (blur && hasWallpaper) wallpaperBackdrop else null
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val horizontalPadding = searchHorizontalPadding()
    var filterMenuOpen by remember { mutableStateOf(false) }

    val fallbackTopHeight = pinnedHeight(
        TwoRowTopAppBarDefaults.barHeight(
            firstRowHeight = TwoRowTopAppBarDefaults.FirstRowHeight,
            secondRowHeight = TwoRowTopAppBarDefaults.SecondRowHeight,
        ),
    )
    var barHeightPx by remember { mutableIntStateOf(0) }
    val topBarHeight = if (barHeightPx > 0) {
        with(density) { barHeightPx.toDp() }
    } else {
        fallbackTopHeight
    }

    val stripBottomPaddingPx = with(rememberBarDensity()) {
        (TwoRowTopAppBarDefaults.ExtraHeight + 16.dp).roundToPx()
    }
    val topStrip = rememberSharedTopStripBackdrop(
        source = backdrop,
        enabled = blur,
        stripHeightPx = { with(density) { topBarHeight.roundToPx() } + stripBottomPaddingPx },
    )
    val topBarBackdrop = if (blur) topStrip.backdrop else null

    LaunchedEffect(defaultStore.tabs) {
        if (defaultStore.tabs.isNotEmpty()) {
            tabs = defaultStore.tabs
        }
    }

    val headerInfo = defaultStore.info ?: stores.values.firstNotNullOfOrNull { it.info }
    val title = headerInfo?.title ?: "超话"
    val chipTabs = remember(tabs) { tabs.toChipTabData() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val searchStore = remember(baseId) {
        SuperTopicInSearchStore(
            containerId = baseId,
            titleProvider = { headerInfo?.title ?: stores.values.firstNotNullOfOrNull { it.info }?.title.orEmpty() },
            loader = { topicTitle, keyword, pageNum, sortMode, force ->
                App.repo.searchInSuperTopic(
                    title = topicTitle,
                    keyword = keyword,
                    page = pageNum,
                    sort = sortMode,
                    force = force,
                )
            },
        )
    }
    // 展开搜索时顺便预热「热门」页签，保证超话内热搜榜内容充足。
    LaunchedEffect(searchStore.expanded, tabs) {
        if (!searchStore.expanded) return@LaunchedEffect
        val hotTab = tabs.firstOrNull { it.kind == SuperTopicTabKind.Recommend } ?: return@LaunchedEffect
        val hotFeed = storeFor(hotTab).feed
        if (!hotFeed.loaded && !hotFeed.loading) {
            hotFeed.loadInitial()
        }
    }

    val searchListState = remember(baseId) { LazyListState() }
    val searchScrollFraction = rememberListScrollFraction(searchListState)
    // 方案 A：输入/空态隐藏排序胶囊保持清爽，结果态与超话分类标签之间原地纯透明淡出淡入。
    val targetChipsState = when {
        !searchStore.expanded -> 0
        searchStore.isShowingSubmitted -> 1
        else -> -1
    }
    var displayedChipsState by remember(baseId) { mutableIntStateOf(0) }
    val filterSwapAlpha = remember(baseId) { Animatable(1f) }
    LaunchedEffect(targetChipsState) {
        if (targetChipsState == displayedChipsState) {
            val wantAlpha = if (targetChipsState >= 0) 1f else 0f
            if (filterSwapAlpha.value != wantAlpha) {
                filterSwapAlpha.animateTo(
                    targetValue = wantAlpha,
                    animationSpec = tween(durationMillis = 190, easing = LinearOutSlowInEasing),
                )
            }
            return@LaunchedEffect
        }
        filterSwapAlpha.animateTo(
            targetValue = 0f,
            animationSpec = tween(durationMillis = 110, easing = FastOutLinearInEasing),
        )
        displayedChipsState = targetChipsState
        if (targetChipsState >= 0) {
            filterSwapAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 190, easing = LinearOutSlowInEasing),
            )
        }
    }
    val displayedSearchMode = displayedChipsState == 1
    val searchHistoryPrefs = remember(baseId) {
        runCatching { PlatformPrefs("supertopic_search_history") }.getOrNull()
    }
    var searchHistory by remember(baseId) {
        mutableStateOf(loadSuperTopicSearchHistory(searchHistoryPrefs, baseId))
    }
    val pushSearchHistory: (String) -> Unit = { kw ->
        val clean = kw.trim()
        if (App.settings.searchHistoryEnabled && clean.isNotEmpty()) {
            val updated = (listOf(clean) + searchHistory.filterNot { it.equals(clean, ignoreCase = true) }).take(12)
            searchHistory = updated
            saveSuperTopicSearchHistory(searchHistoryPrefs, baseId, updated)
        }
    }
    val removeSearchHistory: (String) -> Unit = { kw ->
        val updated = searchHistory.filterNot { it == kw }
        searchHistory = updated
        saveSuperTopicSearchHistory(searchHistoryPrefs, baseId, updated)
    }
    val clearSearchHistory: () -> Unit = {
        searchHistory = emptyList()
        saveSuperTopicSearchHistory(searchHistoryPrefs, baseId, emptyList())
    }
    val runInTopicSearch: (String, Boolean) -> Unit = { raw, recordHistory ->
        val trimmed = raw.trim()
        if (trimmed.isNotEmpty()) {
            if (recordHistory) pushSearchHistory(trimmed)
            keyboard?.hide()
            focusManager.clearFocus()
            scope.launch {
                searchStore.search(trimmed)
                searchListState.scrollToItem(0)
            }
        }
    }
    val submitInTopicSearch: (String) -> Unit = { raw -> runInTopicSearch(raw, true) }
    val submitInTopicHotSearch: (String) -> Unit = { raw -> runInTopicSearch(raw, false) }
    PlatformBackHandler(enabled = searchStore.expanded) {
        keyboard?.hide()
        focusManager.clearFocus()
        searchStore.cancel()
    }

    DisposableEffect(baseId, title, fallbackUrl) {
        AnywhereEngine.activeSuperTopicContext = Triple(baseId, title, fallbackUrl)
        onDispose {
            if (AnywhereEngine.activeSuperTopicContext?.first == baseId) {
                AnywhereEngine.activeSuperTopicContext = null
            }
        }
    }

    val loggedIn = !App.repo.guest && App.repo.session != null
    var followChecked by remember(baseId) { mutableStateOf(App.repo.superTopicFollowOverrides.containsKey(baseId)) }
    var followBusy by remember(baseId) { mutableStateOf(false) }
    var checkInBusy by remember(baseId) { mutableStateOf(false) }
    val followed = App.repo.superTopicFollowOverrides[baseId]
    val checkedInMsg = App.repo.superTopicCheckInOverrides[baseId]

    LaunchedEffect(baseId, loggedIn) {
        if (!loggedIn) return@LaunchedEffect
        App.repo.syncSuperTopicCheckInsForToday()
        runCatching { App.repo.superTopicFollowState(baseId) }
        followChecked = true
    }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor()).testTag("supertopic_page")) {
        if (followBackdrop != null) {
            Box(Modifier.matchParentSize().layerBackdropIf(true, wallpaperBackdrop)) {
                WallpaperBackdropLayer()
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .then(if (blur) Modifier.recordTopStrip(topStrip) else Modifier)
                .layerBackdropIf(blur, backdrop)
                .background(pageSurfaceColor()),
        ) {
            WallpaperBackdropLayer()
            CompositionLocalProvider(LocalBackdrop provides if (blur) backdrop else null) {
                AnimatedContent(
                    targetState = searchStore.expanded,
                    modifier = Modifier.fillMaxSize(),
                    transitionSpec = {
                        fadeIn(tween(durationMillis = 200, easing = LinearOutSlowInEasing)) togetherWith
                            fadeOut(tween(durationMillis = 140, easing = FastOutLinearInEasing)) using
                            SizeTransform(clip = false)
                    },
                    label = "supertopic_search_content_transition",
                ) { isSearchMode ->
                    if (isSearchMode) {
                        val loadedPool = stores.values.flatMap { it.feed.items }.distinctBy { it.id }
                        SuperTopicInSearchContent(
                            title = title,
                            store = searchStore,
                            listState = searchListState,
                            topBarHeight = topBarHeight,
                            loadedPool = loadedPool,
                            history = searchHistory,
                            onRemoveHistory = removeSearchHistory,
                            onClearHistory = clearSearchHistory,
                            readOnly = App.repo.guest,
                            nav = nav,
                            onSubmit = submitInTopicSearch,
                            onSubmitHot = submitInTopicHotSearch,
                            onOpenWebSearch = { kw ->
                                val url = superTopicWebSearchUrl(title, kw)
                                nav.push(Route.Web(url, "$title · $kw"))
                            },
                            onLogin = { nav.push(Route.SmsLogin()) },
                        )
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 1,
                            modifier = Modifier.fillMaxSize(),
                        ) { pageIndex ->
                        val tab = tabs[pageIndex]
                        val store = storeFor(tab)
                        val feed = store.feed
                        val listState = listStateFor(tab)
                        BindScrollToTop(listState, enabled = pageIndex == pagerState.settledPage)
                        val pullState = rememberFullPagePullToRefreshState()

                        SyncDeletedStatuses(feed)
                        LaunchedEffect(store) {
                            if (!feed.loaded) feed.loadInitial()
                        }
                        LaunchedEffect(listState, feed, feed.items.size) {
                            snapshotFlow {
                                val info = listState.layoutInfo
                                (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
                            }.collect { (last, total) ->
                                if (feed.items.isNotEmpty() && total > 0 && last >= total - 2 && feed.error == null) {
                                    feed.loadMore()
                                }
                            }
                        }
                        LaunchedEffect(feed.generation) {
                            if (feed.loaded) listState.scrollToItem(0)
                        }

                        CoboFullPagePullToRefresh(
                            isRefreshing = feed.refreshing,
                            onRefresh = { scope.launch { feed.refresh() } },
                            modifier = Modifier.fillMaxSize().testTag("supertopic_tab_${tab.id}"),
                            state = pullState,
                            contentPadding = PaddingValues(top = topBarHeight),
                            colors = fullPagePullToRefreshColors(backgroundColor = pageSurfaceColor()),
                            refreshTexts = FullPageRefreshTexts,
                            completeHoldDurationMillis = FullPageRefreshHoldMillis,
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                                contentPadding = PaddingValues(
                                    start = 12.dp,
                                    top = topBarHeight + 8.dp,
                                    end = 12.dp,
                                    bottom = 12.dp + navBottomPadding(),
                                ),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (pageIndex == 0) {
                                    item(key = "header") {
                                        Column(Modifier.padding(8.dp)) {
                                            (store.info ?: headerInfo)?.let { info ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Avatar(info.avatar, 56.dp)
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(info.title, fontSize = 20.sp)
                                                        Spacer(Modifier.height(4.dp))
                                                        val counts = listOf(
                                                            info.readCount.takeIf { it.isNotBlank() }?.let { "阅读 $it" },
                                                            info.postCount.takeIf { it.isNotBlank() }?.let { "帖子 $it" },
                                                            info.fanCount.takeIf { it.isNotBlank() }?.let { "粉丝 $it" },
                                                        ).filterNotNull().joinToString(" · ")
                                                        if (counts.isNotBlank()) Text(counts, fontSize = 12.sp)
                                                    }
                                                    if (loggedIn) {
                                                        Spacer(Modifier.width(8.dp))
                                                        val isFollowed = followed == true
                                                        val label = when {
                                                            followBusy -> if (isFollowed) "取关中…" else "关注中…"
                                                            !followChecked -> "加载中"
                                                            isFollowed -> "已关注"
                                                            else -> "关注"
                                                        }
                                                        FollowCapsule(
                                                            text = label,
                                                            enabled = followChecked && !followBusy,
                                                            backdrop = followBackdrop,
                                                            modifier = Modifier.testTag("supertopic_follow_button"),
                                                            onClick = {
                                                                if (!followBusy) {
                                                                    val targetFollow = !isFollowed
                                                                    haptic.performToggleFeedback(targetFollow)
                                                                    followBusy = true
                                                                    scope.launch {
                                                                        runCatching {
                                                                            App.repo.setSuperTopicFollow(baseId, targetFollow)
                                                                        }.onSuccess { applied ->
                                                                            if (applied) {
                                                                                App.toast(if (targetFollow) "已关注超话" else "已取消关注超话")
                                                                            }
                                                                        }.onFailure { err ->
                                                                            App.toast(err.message ?: "操作失败")
                                                                        }
                                                                        followBusy = false
                                                                    }
                                                                }
                                                            },
                                                        )
                                                    }
                                                }
                                                if (info.description.isNotBlank()) {
                                                    Spacer(Modifier.height(10.dp))
                                                    FoldableIntroText(
                                                        text = info.description,
                                                        fontSize = 14.sp,
                                                        lineHeight = 20.sp,
                                                    )
                                                }
                                                Spacer(Modifier.height(8.dp))
                                            }
                                            if (feed.error?.contains("登录") == true) {
                                                TextButton(text = "前往登录", onClick = { nav.push(Route.SmsLogin()) })
                                            }
                                        }
                                    }
                                }
                                val filterRules = ContentFilters.rules
                                val selfUid = App.repo.session?.uid
                                val visibleIndexed = feed.items.withIndex().filterNot {
                                    shouldFilterStatus(it.value, filterRules, FilterSurface.Feed, selfUid)
                                }
                                if (feed.items.isEmpty()) {
                                    item(key = "state") {
                                        when {
                                            feed.refreshing || (!feed.loaded && feed.error == null) -> LoadingState()
                                            feed.error != null -> Column {
                                                ErrorState(feed.error!!) {
                                                    scope.launch { feed.refresh() }
                                                }
                                                if (pageIndex != 0 && feed.error?.contains("登录") == true) {
                                                    TextButton(text = "前往登录", onClick = { nav.push(Route.SmsLogin()) })
                                                }
                                            }
                                            else -> EmptyState("这个分类暂时没有内容")
                                        }
                                    }
                                } else if (visibleIndexed.isEmpty()) {
                                    item(key = "filtered_empty") { EmptyState("当前内容均已被屏蔽规则隐藏") }
                                }
                                items(visibleIndexed, key = { "${tab.containerId}-${it.value.id}" }) { (index, status) ->
                                    val origin = rememberExpandOrigin()
                                    StatusCard(
                                        status = status,
                                        modifier = Modifier.expandOrigin(origin),
                                        actionsEnabled = !feed.readOnly,
                                        onOpen = { nav.push(Route.Detail(status.id, status.mid, feed.readOnly), origin) },
                                        onOpenQuoted = { quoted, quotedOrigin ->
                                            nav.push(Route.Detail(quoted.id, quoted.mid, feed.readOnly), quotedOrigin)
                                        },
                                        onUser = { if (it.id.isNotBlank()) nav.push(Route.Profile(it.id)) },
                                        onImage = { pics, idx -> nav.push(Route.Images(pics, idx)) },
                                        onVideo = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                                        onLike = { scope.launch { feed.like(index) } },
                                        onRepost = {
                                            nav.push(
                                                Route.Detail(status.id, status.mid, feed.readOnly, DetailInitialSection.Reposts),
                                                origin,
                                            )
                                        },
                                        onComment = {
                                            if (!App.maybeOpenQuickCommentComposer(status, readOnly = feed.readOnly)) {
                                                nav.push(
                                                    Route.Detail(status.id, status.mid, feed.readOnly, DetailInitialSection.Comments),
                                                    origin,
                                                )
                                            }
                                        },
                                    )
                                }
                                if (feed.items.isNotEmpty()) {
                                    item(key = "pagination") {
                                        when {
                                            feed.loading || feed.refreshing -> LoadingState()
                                            feed.error != null -> ErrorState(feed.error!!) {
                                                scope.launch {
                                                    if (store.lastRequestWasRefresh) feed.refresh() else feed.loadMore()
                                                }
                                            }
                                            feed.end || feed.sinceId == null -> EmptyState("已到最后一页")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides topBarBackdrop,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val barDensity = LocalDensity.current
                val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                val currentTab = tabs[pagerState.currentPage.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))]
                val railActive = LocalVerticalRailActive.current
                val publishSuperTopicEnabled = App.settings.publishSuperTopicEnabled
                val openSuperTopicPublish: () -> Unit = {
                    when {
                        App.repo.guest -> App.toast("纯本地模式不能发微博")
                        !loggedIn -> nav.push(Route.SmsLogin())
                        else -> {
                            val resolvedTitle = headerInfo?.title
                                ?.takeIf { it.isNotBlank() && it != "超话" }
                                ?.let(::cleanSuperTopicTitle)
                                .orEmpty()
                            nav.push(Route.Publish(superTopicId = baseId, superTopicTitle = resolvedTitle))
                        }
                    }
                }
                val filterScrollFraction: () -> Float = {
                    if (displayedSearchMode) {
                        searchScrollFraction()
                    } else {
                        twoRowPagerScrollAlpha(
                            pagerState = pagerState,
                            pageCount = tabs.size,
                            density = barDensity,
                            contentGap = 8.dp,
                        ) { idx ->
                            listStateFor(tabs[idx]).topBarScrollPx()
                        }
                    }
                }
                val activeFilters = if (displayedSearchMode) SuperTopicSearchSortTabs else chipTabs
                val selectedFilterIndex = if (displayedSearchMode) {
                    searchStore.sort.ordinal
                } else {
                    pagerState.currentPage.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
                }
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth(),
                ) {
                    PublishVerticalRailTopButtons(
                        ownerKey = "super_topic",
                        topButtons = if (searchStore.expanded) {
                            listOf(
                                VerticalRailButton(
                                    icon = COUIIcons.Close,
                                    contentDescription = "关闭搜索",
                                    active = true,
                                    slotKey = "supertopic_close_search",
                                    onClick = {
                                        keyboard?.hide()
                                        focusManager.clearFocus()
                                        searchStore.cancel()
                                    },
                                ),
                            )
                        } else {
                            buildList {
                                add(backRailButton { nav.pop() })
                                add(
                                    VerticalRailButton(
                                        icon = COUIIcons.Search,
                                        contentDescription = "搜索超话内容",
                                        slotKey = "supertopic_search",
                                        onClick = {
                                            filterMenuOpen = false
                                            searchStore.open()
                                        },
                                    ),
                                )
                                if (publishSuperTopicEnabled) {
                                    add(
                                        VerticalRailButton(
                                            icon = COUIIcons.Edit,
                                            contentDescription = "在超话发微博",
                                            slotKey = "supertopic_publish",
                                            onClick = openSuperTopicPublish,
                                        ),
                                    )
                                }
                            }
                        },
                    )
                    val titleRowContent: @Composable () -> Unit = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!railActive) {
                                BackIconButton { nav.pop() }
                                Spacer(Modifier.width(TopAppBarDefaults.NavigationIconGap))
                            }
                            Text(
                                text = title,
                                color = COUITheme.colorScheme.onSurface,
                                maxLines = 1,
                                fontSize = with(LocalDensity.current) { TopAppBarDefaults.ToolbarTitleTextSize.toSp() },
                                fontWeight = FontWeight(550),
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = TopAppBarDefaults.ActionIconGap),
                            )
                        }
                    }
                    val topBarExtraActions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
                        if (publishSuperTopicEnabled) {
                            HighlightedIconButton(
                                onClick = openSuperTopicPublish,
                                modifier = Modifier.couiTopAppBarActionItem().testTag("supertopic_publish"),
                            ) {
                                Icon(COUIIcons.Edit, "在超话发微博", Modifier.size(22.dp))
                            }
                        } else {
                            HighlightedIconButton(
                                onClick = { nav.push(Route.Web(fallbackUrl, title)) },
                                modifier = Modifier.couiTopAppBarActionItem().testTag("supertopic_web"),
                            ) {
                                Icon(CoboIcons.Globe, "网页查看", Modifier.size(24.dp))
                            }
                        }
                        if (loggedIn && followed == true) {
                            val isSigned = checkedInMsg != null
                            fun performCheckIn(allowVerifyPrompt: Boolean) {
                                if (checkInBusy) return
                                checkInBusy = true
                                scope.launch {
                                    try {
                                        when (val res = App.repo.checkInSuperTopic(baseId)) {
                                            is SuperTopicCheckInResult.Success -> {
                                                App.toast(res.message)
                                            }
                                            is SuperTopicCheckInResult.Failure -> {
                                                val prompted = allowVerifyPrompt && requestSuperTopicRiskVerify(
                                                    failure = res,
                                                    superTopicId = baseId,
                                                    uid = App.repo.currentUidOrNull(),
                                                    onCompleted = { performCheckIn(allowVerifyPrompt = false) },
                                                )
                                                if (!prompted) {
                                                    App.toast(res.message)
                                                }
                                            }
                                        }
                                    } finally {
                                        checkInBusy = false
                                    }
                                    if (allowVerifyPrompt) {
                                        AnywhereEngine.onButtonClick(
                                            AnywhereButtonTarget.SuperTopicCheckIn,
                                            AnywhereContext(
                                                superTopicId = baseId,
                                                superTopicTitle = title,
                                                superTopicUrl = fallbackUrl,
                                            ),
                                        )
                                    }
                                }
                            }
                            HighlightedIconButton(
                                onClick = {
                                    if (!checkInBusy) {
                                        haptic.performToggleFeedback(!isSigned)
                                        performCheckIn(allowVerifyPrompt = true)
                                    }
                                },
                                modifier = Modifier.couiTopAppBarActionItem().testTag("supertopic_checkin_button"),
                            ) {
                                if (checkInBusy) {
                                    CoboRefreshSpinner(size = 18.dp, strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = CoboIcons.CheckIn,
                                        contentDescription = if (isSigned) "今日已签到" else "签到",
                                        modifier = Modifier.size(22.dp),
                                        tint = if (isSigned) COUITheme.colorScheme.primary else COUITheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                    TwoRowTopAppBar(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { barHeightPx = it.height },
                        containerColor = pageContainerColor(),
                        backdrop = topBarBackdrop,
                        scrollFraction = filterScrollFraction,
                        platformRenderer = false,
                        defaultWindowInsetsPadding = false,
                        secondRow = {
                            ChipTabGroup(
                                tabs = activeFilters,
                                selectedIndex = selectedFilterIndex,
                                onSelectedChange = { idx ->
                                    if (filterSwapAlpha.value < 0.5f) return@ChipTabGroup
                                    if (displayedSearchMode) {
                                        val nextSort = SearchSort.entries.getOrNull(idx) ?: return@ChipTabGroup
                                        if (searchStore.selectSort(nextSort)) {
                                            scope.launch {
                                                searchStore.search(searchStore.submitted)
                                                searchListState.scrollToItem(0)
                                            }
                                        }
                                    } else {
                                        scope.launch { pagerState.animateScrollToPage(idx) }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = filterSwapAlpha.value },
                                leadingIcon = if (displayedSearchMode) null else COUIIcons.GridView,
                                onLeadingIconClick = {
                                    if (!displayedSearchMode && filterSwapAlpha.value >= 0.5f) {
                                        filterMenuOpen = true
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = horizontalPadding),
                                backdrop = LocalBackdrop.current,
                            )
                        },
                    ) {
                        if (railActive) {
                            VerticalRailInlineSearchSlot(
                                expanded = searchStore.expanded,
                                titleContent = titleRowContent,
                                searchContent = {
                                    ProfileTopAppBarSearchBar(
                                        query = searchStore.input,
                                        onQueryChange = { searchStore.updateInput(it) },
                                        expanded = true,
                                        onExpandedChange = { isExpanded ->
                                            if (isExpanded) searchStore.open() else searchStore.cancel()
                                        },
                                        onSearch = submitInTopicSearch,
                                        onCancel = { searchStore.cancel() },
                                        placeholder = "搜索超话内容",
                                        searchButtonContentDescription = "搜索超话内容",
                                        showSearchButton = false,
                                        cancelText = null,
                                        modifier = Modifier.testTag("supertopic_search_bar"),
                                        titleContent = {},
                                        extraActions = null,
                                    )
                                },
                            )
                        } else {
                            ProfileTopAppBarSearchBar(
                                query = searchStore.input,
                                onQueryChange = { searchStore.updateInput(it) },
                                expanded = searchStore.expanded,
                                onExpandedChange = { isExpanded ->
                                    if (isExpanded) {
                                        filterMenuOpen = false
                                        searchStore.open()
                                    } else {
                                        searchStore.cancel()
                                    }
                                },
                                onSearch = submitInTopicSearch,
                                onCancel = {
                                    keyboard?.hide()
                                    focusManager.clearFocus()
                                    searchStore.cancel()
                                },
                                placeholder = "搜索超话内容",
                                searchButtonContentDescription = "搜索超话内容",
                                showSearchButton = true,
                                cancelText = "取消",
                                modifier = Modifier.testTag("supertopic_search_bar"),
                                titleContent = titleRowContent,
                                extraActions = topBarExtraActions,
                            )
                        }
                    }
                }
                if (!searchStore.expanded) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                top = statusBarTop +
                                    TwoRowTopAppBarDefaults.FirstRowHeight +
                                    TwoRowTopAppBarDefaults.SecondRowGap,
                            ),
                    ) {
                        SuperTopicFilterMenu(
                            tabs = tabs,
                            currentTab = currentTab,
                            expanded = filterMenuOpen,
                            onExpandedChange = { filterMenuOpen = it },
                            horizontalPadding = horizontalPadding,
                            onSelectTab = { idx ->
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            },
                            onRefresh = {
                                scope.launch { storeFor(currentTab).feed.refresh() }
                            },
                            onOpenWeb = {
                                val url = if (currentTab.containerId == "${baseId}_-_feed") {
                                    fallbackUrl
                                } else {
                                    "https://m.weibo.cn/p/index?containerid=" +
                                        urlEncode(currentTab.containerId)
                                }
                                nav.push(Route.Web(url, title))
                            },
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = horizontalPadding)
                                .size(ChipTabDefaults.Height),
                        )
                    }
                }
            }
        }
    }
}

private const val SuperTopicHistorySep = "\n"

private fun loadSuperTopicSearchHistory(prefs: PlatformPrefs?, containerId: String): List<String> =
    runCatching {
        prefs?.getString("h_$containerId", null)
            ?.split(SuperTopicHistorySep)
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
    }.getOrDefault(emptyList())

private fun saveSuperTopicSearchHistory(prefs: PlatformPrefs?, containerId: String, items: List<String>) {
    runCatching {
        prefs?.edit()?.putString("h_$containerId", items.joinToString(SuperTopicHistorySep))?.apply()
    }
}

@Composable
private fun SuperTopicInSearchContent(
    title: String,
    store: SuperTopicInSearchStore,
    listState: LazyListState,
    topBarHeight: Dp,
    loadedPool: List<Status>,
    history: List<String>,
    onRemoveHistory: (String) -> Unit,
    onClearHistory: () -> Unit,
    readOnly: Boolean,
    nav: NavState,
    onSubmit: (String) -> Unit,
    onSubmitHot: (String) -> Unit = onSubmit,
    onOpenWebSearch: (String) -> Unit,
    onLogin: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pullState = rememberFullPagePullToRefreshState()
    val trimmedInput = store.input.trim()
    val filterRules = ContentFilters.rules
    val selfUid = App.repo.session?.uid
    val showingSubmitted = store.isShowingSubmitted
    val horizontalPadding = searchHorizontalPadding()
    val scheme = COUITheme.colorScheme
    var editingHistoryItem by remember { mutableStateOf<String?>(null) }
    var selectedBoardIndex by remember { mutableIntStateOf(0) }

    val filteredPool = remember(loadedPool, filterRules, selfUid) {
        loadedPool.filterNot { shouldFilterStatus(it, filterRules, FilterSurface.SearchAndHot, selfUid) }
    }
    val hotPosts = remember(filteredPool, title) {
        buildSuperTopicHotItems(filteredPool, title, limit = 15)
    }
    val hotTopics = remember(filteredPool, title) {
        buildSuperTopicHotTopicItems(filteredPool, title, limit = 15)
    }
    val boardTabs = remember(hotPosts.isNotEmpty(), hotTopics.isNotEmpty()) {
        buildList {
            if (hotPosts.isNotEmpty()) add("超话热帖" to hotPosts)
            if (hotTopics.isNotEmpty()) add("热门话题" to hotTopics)
        }
    }
    val safeBoardIndex = selectedBoardIndex.coerceIn(0, (boardTabs.size - 1).coerceAtLeast(0))

    val searchTerms = remember(trimmedInput) { SearchTextMatcher.parseTerms(trimmedInput) }
    val historyEnabled = App.settings.searchHistoryEnabled
    val visibleHistory = visibleSearchHistory(history, historyEnabled)
    LaunchedEffect(historyEnabled) {
        if (!historyEnabled) editingHistoryItem = null
    }
    val matchedHistory = remember(visibleHistory, searchTerms) {
        filterSearchHistoryItems(visibleHistory, searchTerms)
    }
    val localSuggestions = remember(filteredPool, trimmedInput, title) {
        buildSuperTopicLocalSuggestions(filteredPool, trimmedInput, title, limit = 6)
    }
    val matchedUsers = remember(filteredPool, trimmedInput) {
        buildSuperTopicMatchedUsers(filteredPool, trimmedInput, limit = 3)
    }

    val visibleSubmitted = remember(store.activeItems.toList(), filterRules, selfUid) {
        store.activeItems.filterNot {
            shouldFilterStatus(it, filterRules, FilterSurface.SearchAndHot, selfUid)
        }
    }
    val cleanTitle = remember(title) { cleanSuperTopicTitle(title).ifBlank { title } }

    BindScrollToTop(listState, enabled = true)

    LaunchedEffect(listState, showingSubmitted, store.activeItems.size, store.rawItems.size, store.error) {
        if (!showingSubmitted) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }.collect { (last, total) ->
            if (store.rawItems.isNotEmpty() && total > 0 && last >= total - 2 && store.error == null && !store.end) {
                store.loadMore()
            }
        }
    }

    val showSubmittedSkeleton = showingSubmitted &&
        visibleSubmitted.isEmpty() &&
        (store.loading || store.refreshing)
    CoboFullPagePullToRefresh(
        isRefreshing = store.refreshing,
        onRefresh = {
            if (showingSubmitted) {
                scope.launch { store.search(store.submitted, refresh = true, force = true) }
            }
        },
        modifier = Modifier.fillMaxSize().testTag("supertopic_search_content"),
        state = pullState,
        contentPadding = PaddingValues(top = topBarHeight),
        colors = fullPagePullToRefreshColors(backgroundColor = pageSurfaceColor()),
        refreshTexts = FullPageRefreshTexts,
        completeHoldDurationMillis = FullPageRefreshHoldMillis,
    ) {
        SearchSkeletonCrossfadeContainer(
            showSkeleton = showSubmittedSkeleton,
            resetKey = Triple(showingSubmitted, store.submitted, store.sort),
            modifier = Modifier.fillMaxSize(),
            skeleton = {
                SearchResultsSkeleton(
                    tab = SearchTab.Weibo,
                    horizontalPadding = horizontalPadding,
                    topPadding = topBarHeight + 6.dp,
                    bottomPadding = 16.dp + navBottomPadding(),
                )
            },
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
            contentPadding = PaddingValues(
                top = if (showingSubmitted) topBarHeight + 6.dp else topBarHeight - TwoRowTopAppBarDefaults.SecondRowHeight,
                bottom = 16.dp + navBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(if (showingSubmitted) 8.dp else 4.dp),
        ) {
            if (!showingSubmitted) {
                if (trimmedInput.isBlank()) {
                    // 1:1 复刻主搜索页 SearchDiscoverPanel：搜索历史 + 超话内热搜榜（零分割线）
                    if (visibleHistory.isNotEmpty()) {
                        item(key = "st_search_history") {
                            CoboSearchHistoryPanel(
                                items = visibleHistory,
                                editingItem = editingHistoryItem,
                                onItemClick = { kw ->
                                    editingHistoryItem = null
                                    onSubmit(kw)
                                },
                                onStartEditing = { editingHistoryItem = it },
                                onCancelEditing = { editingHistoryItem = null },
                                onRemoveItem = { kw ->
                                    if (editingHistoryItem == kw) editingHistoryItem = null
                                    onRemoveHistory(kw)
                                },
                                onDeleteAllClick = {
                                    editingHistoryItem = null
                                    onClearHistory()
                                },
                                title = "搜索历史",
                                deleteIconDescription = "清空超话搜索历史",
                                foldable = true,
                            )
                        }
                    }
                    if (boardTabs.isNotEmpty()) {
                        item(key = "st_hot_header") {
                            if (boardTabs.size == 1) {
                                Text(
                                    text = boardTabs.first().first,
                                    color = SearchHistoryViewDefaults.colors().titleColor,
                                    style = SearchHistoryViewDefaults.titleTextStyle(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = horizontalPadding,
                                            vertical = SearchHistoryViewDefaults.TitleMarginVertical,
                                        ),
                                )
                            } else {
                                TabRowWithContour(
                                    tabs = boardTabs.map { it.first },
                                    selectedTabIndex = safeBoardIndex,
                                    onTabSelected = { selectedBoardIndex = it },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = horizontalPadding, vertical = 8.dp),
                                    height = TabRowDefaults.TabRowWithContourTinyHeight,
                                    cornerRadius = TabRowDefaults.TabRowWithContourTinyCornerRadius,
                                    contourPadding = TabRowDefaults.TabRowWithContourTinyPadding,
                                    segmentPadding = 4.dp,
                                )
                            }
                        }
                        val entries = boardTabs[safeBoardIndex].second
                        itemsIndexed(
                            entries,
                            key = { idx, e -> "st_hot_${safeBoardIndex}_${idx}_${e.item.title}" },
                        ) { _, entry ->
                            val origin = rememberExpandOrigin()
                            Box(Modifier.expandOrigin(origin)) {
                                HotSearchRow(
                                    item = entry.item,
                                    showDetail = true,
                                    showBadge = true,
                                    onClick = {
                                        val status = entry.status
                                        if (status != null) {
                                            nav.push(Route.Detail(status.id, status.mid, readOnly), origin)
                                        } else {
                                            onSubmitHot(entry.query)
                                        }
                                    },
                                )
                            }
                        }
                    } else if (visibleHistory.isEmpty()) {
                        item(key = "st_hot_empty") {
                            EmptyState("暂无超话热帖，输入关键词搜索")
                        }
                    }
                } else {
                    // 1:1 复刻主搜索页输入态：匹配历史胶囊 + 纯净 SuggestionRow + 活跃博主行（零分割线）
                    if (matchedHistory.isNotEmpty()) {
                        item(key = "st_search_history_filtered") {
                            CoboSearchHistoryPanel(
                                items = matchedHistory,
                                editingItem = editingHistoryItem,
                                onItemClick = { kw ->
                                    editingHistoryItem = null
                                    onSubmit(kw)
                                },
                                onStartEditing = { editingHistoryItem = it },
                                onCancelEditing = { editingHistoryItem = null },
                                onRemoveItem = { kw ->
                                    if (editingHistoryItem == kw) editingHistoryItem = null
                                    onRemoveHistory(kw)
                                },
                                onDeleteAllClick = {
                                    editingHistoryItem = null
                                    onClearHistory()
                                },
                                title = "搜索历史",
                                deleteIconDescription = "清空超话搜索历史",
                                foldable = true,
                                highlightTerms = searchTerms,
                            )
                        }
                    }
                    item(key = "st_sug_query") {
                        SuggestionRow(
                            term = trimmedInput,
                            horizontalPadding = horizontalPadding,
                        ) {
                            editingHistoryItem = null
                            onSubmit(trimmedInput)
                        }
                    }
                    items(localSuggestions, key = { "st_sug_$it" }) { term ->
                        SuggestionRow(
                            term = term,
                            horizontalPadding = horizontalPadding,
                        ) {
                            editingHistoryItem = null
                            onSubmit(term)
                        }
                    }
                    items(matchedUsers, key = { "st_user_${it.id}" }) { user ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { nav.push(Route.Profile(user.id)) }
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
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "本超话活跃",
                                fontSize = 12.sp,
                                color = scheme.onSurfaceSecondary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            } else {
                item(key = "search_scope_bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = horizontalPadding, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                store.loading || store.refreshing -> "正在搜索「$cleanTitle」…"
                                store.strictMatch -> "仅「$cleanTitle」超话 · ${store.sort.label}"
                                else -> "全部相关结果 · ${store.sort.label}"
                            },
                            fontSize = 12.sp,
                            color = scheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (store.filteredOutCount > 0 || !store.strictMatch) {
                            Text(
                                text = if (store.strictMatch) {
                                    "已过滤 ${store.filteredOutCount} 条 · 查看全部"
                                } else {
                                    "仅看本超话"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.primary,
                                modifier = Modifier
                                    .clickable { store.setStrictMatchMode(!store.strictMatch) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("supertopic_search_scope_toggle"),
                            )
                        }
                    }
                }

                if (visibleSubmitted.isEmpty()) {
                    item(key = "search_result_state") {
                        Box(Modifier.padding(horizontal = 12.dp)) {
                            when {
                                store.loading || store.refreshing -> Unit
                                store.error != null -> Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    ErrorState(store.error!!) {
                                        scope.launch { store.search(store.submitted) }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (store.loginRequired) {
                                            TextButton(text = "前往登录", onClick = onLogin)
                                        }
                                        TextButton(
                                            text = "网页搜索",
                                            onClick = { onOpenWebSearch(store.submitted) },
                                        )
                                    }
                                }
                                store.completed && store.strictMatch && store.rawItems.isNotEmpty() -> Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    EmptyState("未确认到严格属于本超话的帖子")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(
                                            text = "查看全部 (${store.rawItems.size})",
                                            onClick = { store.setStrictMatchMode(false) },
                                        )
                                        TextButton(
                                            text = "网页搜索",
                                            onClick = { onOpenWebSearch(store.submitted) },
                                        )
                                    }
                                }
                                store.completed && store.activeItems.isNotEmpty() ->
                                    EmptyState("当前结果均已被屏蔽规则隐藏")
                                else -> Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    EmptyState("没有找到“${store.submitted}”相关内容")
                                    TextButton(
                                        text = "在微博网页搜索",
                                        onClick = { onOpenWebSearch(store.submitted) },
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(visibleSubmitted, key = { "st_search_${it.id}" }) { status ->
                        val origin = rememberExpandOrigin()
                        Box(Modifier.padding(horizontal = 12.dp)) {
                            StatusCard(
                                status = status,
                                modifier = Modifier.expandOrigin(origin),
                                actionsEnabled = !readOnly,
                                onOpen = { nav.push(Route.Detail(status.id, status.mid, readOnly), origin) },
                                onDeleted = { store.removeStatus(status.id) },
                                onOpenQuoted = { quoted, quotedOrigin ->
                                    nav.push(Route.Detail(quoted.id, quoted.mid, readOnly), quotedOrigin)
                                },
                                onUser = { if (it.id.isNotBlank()) nav.push(Route.Profile(it.id)) },
                                onImage = { pics, idx -> nav.push(Route.Images(pics, idx)) },
                                onVideo = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                                onLike = {
                                    scope.launch {
                                        App.toggleStatusLike(status)?.let { store.replaceStatus(it) }
                                    }
                                },
                                onRepost = {
                                    nav.push(
                                        Route.Detail(status.id, status.mid, readOnly, DetailInitialSection.Reposts),
                                        origin,
                                    )
                                },
                                onComment = {
                                    if (!App.maybeOpenQuickCommentComposer(status, readOnly = readOnly)) {
                                        nav.push(
                                            Route.Detail(status.id, status.mid, readOnly, DetailInitialSection.Comments),
                                            origin,
                                        )
                                    }
                                },
                            )
                        }
                    }
                    if (store.loadingMore || store.loading || store.error != null || store.end) {
                        item(key = "search_pagination") {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                when {
                                    store.loadingMore || store.loading -> LoadingState()
                                    store.error != null -> ErrorState(store.error!!) {
                                        scope.launch { store.loadMore() }
                                    }
                                    store.end -> EmptyState("已到最后一页")
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun SuperTopicFilterMenu(
    tabs: List<SuperTopicTab>,
    currentTab: SuperTopicTab,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    horizontalPadding: Dp,
    onSelectTab: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenWeb: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val iconTint = COUITheme.colorScheme.onSurfaceContainer
    val selectedTint = COUITheme.colorScheme.primary
    val dropdownPositionProvider = remember(horizontalPadding) {
        ListPopupDefaults.dropdownPositionProvider(horizontalMargin = horizontalPadding)
    }
    val menuEntries = remember(tabs, currentTab, hapticFeedback, iconTint, selectedTint) {
        val categoryItems = tabs.mapIndexed { index, tab ->
            val selected = tab == currentTab
            val tint = if (selected) selectedTint else iconTint
            DropdownItem(
                text = tab.label,
                selected = selected,
                icon = filterMenuItemIcon(tab.kind.icon(), tint),
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                    onSelectTab(index)
                },
            )
        }
        val actionItems = listOf(
            DropdownItem(
                text = "刷新当前分类",
                icon = filterMenuItemIcon(COUIIcons.Refresh, iconTint),
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                    onRefresh()
                },
            ),
            DropdownItem(
                text = "在网页中打开",
                icon = filterMenuItemIcon(CoboIcons.Globe, iconTint),
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                    onOpenWeb()
                },
            ),
        )
        listOf(
            DropdownEntry(items = categoryItems),
            DropdownEntry(items = actionItems),
        )
    }

    Box(modifier) {
        OverlayCascadingListPopup(
            show = expanded,
            entries = menuEntries,
            onDismissRequest = { onExpandedChange(false) },
            popupPositionProvider = dropdownPositionProvider,
            alignment = PopupPositionProvider.Align.Start,
            maxHeight = 440.dp,
            collapseOnSelection = true,
        )
    }
}

private fun SuperTopicTabKind.icon(): ImageVector = when (this) {
    SuperTopicTabKind.Feed -> COUIIcons.All
    SuperTopicTabKind.SortTime -> COUIIcons.Recent
    SuperTopicTabKind.Recommend -> COUIIcons.Promotions
    SuperTopicTabKind.Soul -> COUIIcons.Favorites
    SuperTopicTabKind.Official -> COUIIcons.Community
    SuperTopicTabKind.Album -> COUIIcons.Image
    SuperTopicTabKind.Video -> COUIIcons.Play
    SuperTopicTabKind.Detail -> COUIIcons.Info
    SuperTopicTabKind.Tag -> COUIIcons.Layers
}

private fun List<SuperTopicTab>.toChipTabData(): List<ChipTabData> = map { tab ->
    ChipTabData(label = tab.label, icon = tab.kind.icon())
}
