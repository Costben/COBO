package com.cobo.app.screen

import com.cobo.app.platform.PlatformBackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.DetailInitialSection
import com.cobo.app.data.FavoritesSortMode
import com.cobo.app.data.MediaWallFilter
import com.cobo.app.data.ReadLater
import com.cobo.app.data.ReadLaterFilter
import com.cobo.app.data.Status
import com.cobo.app.data.extractMediaWallItems
import com.cobo.app.data.parseWeiboTimeMillis
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.CoboTwoRowSegmentTopAppBar
import com.cobo.app.ui.LocalTopBarBounds
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.TopBarBounds
import com.cobo.app.ui.attachToRow
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.CoboFullPagePullToRefresh
import com.cobo.app.ui.components.FullPageRefreshHoldMillis
import com.cobo.app.ui.components.FullPageRefreshTexts
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.MediaWallFooter
import com.cobo.app.ui.components.MediaWallFooterState
import com.cobo.app.ui.components.StatusCard
import com.cobo.app.ui.components.mediaAlbumGridItems
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.expandOrigin
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.LocalActiveFeedWallpaper
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishRailAnchoredPopup
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.VerticalRailButton
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.verticalRailPopupPositionProvider
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberExpandOrigin
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberTopBarOverscrollTracker
import com.cobo.app.ui.reportTopBarBottom
import com.cobo.app.ui.topBarOverscroll
import com.cobo.app.ui.topBarScrollPx
import com.cobo.app.ui.twoRowPagerScrollAlpha
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.InputField
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.GridView
import io.github.suqi8.coui.kmp.icon.extended.Hide
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Notes
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.icon.extended.Sort
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

internal fun defaultFavoritesInitialTab(
    requestedTab: Int?,
    readLaterTabIndex: Int,
    hasReadLater: Boolean,
): Int {
    val target = requestedTab ?: if (hasReadLater) readLaterTabIndex else 0
    return target.coerceIn(0, readLaterTabIndex.coerceAtLeast(0))
}

/**
 * 收藏页面：已登录账号提供「微博」「本地」「稍后再看」三栏，纯本地模式提供「本地收藏」「稍后再看」两栏。
 * 若外部未指定初始标签且当前存在稍后再看条目，优先默认定位到「稍后再看」。
 */
@Composable
fun FavoritesScreen(
    nav: NavState,
    initialTab: Int? = null,
) {
    val guest = App.repo.guest
    val accountKey = App.repo.session?.uid.orEmpty()
    val localStore = remember {
        FeedStore("local_favorites") { cursor, force -> App.repo.favorites(cursor, force) }
    }
    val favVersion = App.repo.favoritesVersion
    LaunchedEffect(favVersion) {
        if (favVersion > 0) localStore.refresh()
    }

    val scope = rememberCoroutineScope()
    val cloudStore = remember(guest, accountKey) {
        if (guest) null else FeedStore("cloud_favorites_$accountKey") { cursor, force -> App.repo.cloudFavorites(cursor, force) }
    }
    val cloudFavVersion = App.repo.cloudFavoritesVersion
    LaunchedEffect(cloudFavVersion, cloudStore) {
        if (cloudFavVersion > 0 && cloudStore != null && cloudStore.loaded) {
            cloudStore.refresh()
        }
    }
    val tabs = remember(guest) {
        if (guest) listOf("本地收藏", "稍后再看") else listOf("微博", "本地", "稍后再看")
    }
    val stores = remember(guest, cloudStore, localStore) {
        if (guest) listOf<FeedStore?>(localStore, null) else listOf(cloudStore, localStore, null)
    }
    val readLaterTabIndex = tabs.lastIndex
    val startPage = remember(tabs.size, initialTab) {
        defaultFavoritesInitialTab(
            requestedTab = initialTab,
            readLaterTabIndex = readLaterTabIndex,
            hasReadLater = ReadLater.all().isNotEmpty(),
        )
    }
    val listStates = remember(tabs.size) { List(tabs.size) { LazyListState() } }
    val pagerState = rememberPagerState(
        initialPage = startPage,
        pageCount = { tabs.size },
    )
    val backdrop = rememberLayerBackdrop()
    val wallpaperBackdrop = rememberLayerBackdrop()
    val blur = blurEffectsEnabled()
    val hasWallpaper = LocalActiveFeedWallpaper.current != null
    val topBarBounds = remember { TopBarBounds() }
    val topBarHeight = pinnedHeight(
        TwoRowTopAppBarDefaults.segmentBarHeight(firstRowHeight = TwoRowTopAppBarDefaults.FirstRowHeight),
    )

    var menuExpanded by remember { mutableStateOf(false) }
    var albumMode by remember { mutableStateOf(false) }
    var albumFilter by remember { mutableStateOf(MediaWallFilter.All) }
    val sortState = FavoritesSortState(
        mode = App.settings.favoritesSortMode,
        descending = App.settings.favoritesSortDescending,
    )
    var hideExpired by remember { mutableStateOf(false) }
    var readLaterFilter by remember { mutableStateOf(ReadLaterFilter.All) }
    var confirmClearReadLater by remember { mutableStateOf(false) }
    var filterOpen by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var filterRowPx by remember { mutableIntStateOf(0) }
    val filterRowHeight = with(LocalDensity.current) { filterRowPx.toDp() }
    val filterInset by animateDpAsState(
        targetValue = if (filterOpen) filterRowHeight else 0.dp,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "favoritesFilterInset",
    )

    PlatformBackHandler(enabled = filterOpen) {
        filterOpen = false
        query = ""
    }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor()).testTag("favorites_page")) {
        if (blur && hasWallpaper) {
            Box(Modifier.matchParentSize().layerBackdropIf(true, wallpaperBackdrop)) {
                WallpaperBackdropLayer()
            }
        }
        CompositionLocalProvider(LocalTopBarBounds provides topBarBounds) {
            Box(
                Modifier
                    .fillMaxSize()
                    .layerBackdropIf(blur, backdrop)
                    .background(pageSurfaceColor()),
            ) {
                WallpaperBackdropLayer()
                CompositionLocalProvider(LocalBackdrop provides if (blur) backdrop else null) {
                    HorizontalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        modifier = Modifier.fillMaxSize(),
                    ) { page ->
                        val listState = listStates[page]
                        BindScrollToTop(listState, enabled = page == pagerState.settledPage)
                        if (page == readLaterTabIndex) {
                            ReadLaterTabContent(
                                nav = nav,
                                listState = listState,
                                topInset = topBarHeight,
                                extraTopInset = filterInset,
                                query = query,
                                filter = readLaterFilter,
                                onFilterChange = { readLaterFilter = it },
                                tabRowBackdrop = if (blur && hasWallpaper) wallpaperBackdrop else null,
                            )
                        } else {
                            val store = stores[page] ?: return@HorizontalPager
                            StatusFeedList(
                                nav = nav,
                                store = store,
                                listState = listState,
                                topInset = topBarHeight,
                                extraTopInset = filterInset,
                                emptyText = if (!guest && page == 0) "微博账号里还没有收藏" else "还没有本地收藏",
                                filteredEmptyText = when {
                                    query.isNotBlank() -> "没有匹配的收藏"
                                    hideExpired -> "当前列表均为已失效微博"
                                    else -> null
                                },
                                albumMode = albumMode,
                                albumFilter = albumFilter,
                                onAlbumFilterChange = { albumFilter = it },
                                itemKeyPrefix = "${sortState.mode.key}_${if (sortState.descending) "desc" else "asc"}",
                                transformItems = { items ->
                                    filterAndSortFavorites(
                                        items = items,
                                        sortState = sortState,
                                        hideExpired = hideExpired,
                                        query = query,
                                    )
                                },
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
                val barDensity = LocalDensity.current
                val menuScheme = COUITheme.colorScheme
                val selectedIdx = pagerState.currentPage.coerceIn(0, tabs.lastIndex)
                val railActive = LocalVerticalRailActive.current
                var railMoreBounds by remember { mutableStateOf(IntRect.Zero) }
                PublishVerticalRailTopButtons(
                    ownerKey = "favorites",
                    topButtons = listOf(
                        backRailButton { nav.pop() },
                        VerticalRailButton(
                            icon = COUIIcons.More,
                            contentDescription = "更多",
                            slotKey = "more",
                            onClick = { menuExpanded = !menuExpanded },
                            onBoundsChanged = { railMoreBounds = it },
                        ),
                    ),
                )
                val onReadLaterTab = selectedIdx == readLaterTabIndex
                Column(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                    CoboTwoRowSegmentTopAppBar(
                        title = "收藏",
                        tabs = tabs,
                        selectedTabIndex = selectedIdx,
                        onTabSelected = { idx ->
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        },
                        modifier = Modifier.fillMaxWidth().reportTopBarBottom(topBarBounds),
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        scrollFraction = {
                            twoRowPagerScrollAlpha(
                                pagerState = pagerState,
                                pageCount = listStates.size,
                                density = barDensity,
                                contentGap = AppBarBlurOverlayDefaults.ExtraHeight + 4.dp,
                            ) { idx ->
                                listStates[idx].topBarScrollPx()
                            }
                        },
                        tabTestTag = "favorites_tabs",
                        actions = {
                                Box {
                                    if (!railActive) {
                                        HighlightedIconButton(
                                            onClick = { menuExpanded = true },
                                            modifier = Modifier.couiTopAppBarActionItem().testTag("favorites_more"),
                                        ) {
                                            Icon(COUIIcons.More, "更多", Modifier.size(22.dp))
                                        }
                                    }
                                    val menuEntries = if (onReadLaterTab) {
                                        val readLaterEntries = ReadLater.all()
                                        val hasRead = readLaterEntries.any { it.read }
                                        listOf(
                                            DropdownEntry(
                                                items = buildList {
                                                    add(
                                                        DropdownItem(
                                                            text = "搜索",
                                                            summary = query.trim().takeIf { it.isNotEmpty() },
                                                            selected = filterOpen,
                                                            icon = { iconModifier ->
                                                                Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                    Icon(
                                                                        imageVector = COUIIcons.Search,
                                                                        contentDescription = null,
                                                                        modifier = Modifier.size(18.dp),
                                                                        tint = menuScheme.onSurfaceContainer,
                                                                    )
                                                                }
                                                            },
                                                            onClick = {
                                                                filterOpen = !filterOpen
                                                                if (!filterOpen) query = ""
                                                            },
                                                        ),
                                                    )
                                                    if (hasRead) {
                                                        add(
                                                            DropdownItem(
                                                                text = "清空已读",
                                                                icon = { iconModifier ->
                                                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                        Icon(
                                                                            imageVector = COUIIcons.Delete,
                                                                            contentDescription = null,
                                                                            modifier = Modifier.size(18.dp),
                                                                            tint = menuScheme.onSurfaceContainer,
                                                                        )
                                                                    }
                                                                },
                                                                onClick = {
                                                                    ReadLater.clearRead()
                                                                    App.toast("已清空已读")
                                                                },
                                                            ),
                                                        )
                                                    }
                                                    if (readLaterEntries.isNotEmpty()) {
                                                        add(
                                                            DropdownItem(
                                                                text = "清空稍后再看",
                                                                alert = true,
                                                                icon = { iconModifier ->
                                                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                        Icon(
                                                                            imageVector = COUIIcons.Delete,
                                                                            contentDescription = null,
                                                                            modifier = Modifier.size(18.dp),
                                                                            tint = menuScheme.error,
                                                                        )
                                                                    }
                                                                },
                                                                onClick = { confirmClearReadLater = true },
                                                            ),
                                                        )
                                                    }
                                                },
                                            ),
                                        )
                                    } else {
                                        listOf(
                                            DropdownEntry(
                                                items = listOf(
                                                    DropdownItem(
                                                        text = "排序",
                                                        summary = sortState.summary,
                                                        icon = { iconModifier ->
                                                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    imageVector = COUIIcons.Sort,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(18.dp),
                                                                    tint = menuScheme.onSurfaceContainer,
                                                                )
                                                            }
                                                        },
                                                        children = FavoritesSortMode.entries.map { mode ->
                                                            val isCurrent = sortState.mode == mode
                                                            // 不传 selected = true，避免 DropdownImpl 在右侧额外绘制对勾；
                                                            // 选中状态统一由左侧方向箭头表示，未选中项保留同等宽度占位以对齐两行文字。
                                                            DropdownItem(
                                                                text = mode.label,
                                                                selected = false,
                                                                icon = { iconModifier ->
                                                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                        if (isCurrent) {
                                                                            Icon(
                                                                                imageVector = if (sortState.descending) {
                                                                                    CoboIcons.ArrowDown
                                                                                } else {
                                                                                    CoboIcons.ArrowUp
                                                                                },
                                                                                contentDescription = if (sortState.descending) "从新到旧" else "从旧到新",
                                                                                modifier = Modifier.size(18.dp),
                                                                                tint = menuScheme.primary,
                                                                            )
                                                                        } else {
                                                                            Spacer(Modifier.size(18.dp))
                                                                        }
                                                                    }
                                                                },
                                                                onClick = {
                                                                    val next = nextFavoritesSortState(sortState, mode)
                                                                    App.settings.applyFavoritesSort(next.mode, next.descending)
                                                                },
                                                            )
                                                        },
                                                    ),
                                                    DropdownItem(
                                                        text = "过滤失效的微博",
                                                        selected = hideExpired,
                                                        icon = { iconModifier ->
                                                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    imageVector = COUIIcons.Hide,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(18.dp),
                                                                    tint = if (hideExpired) menuScheme.primary else menuScheme.onSurfaceContainer,
                                                                )
                                                            }
                                                        },
                                                        onClick = { hideExpired = !hideExpired },
                                                    ),
                                                    DropdownItem(
                                                        text = "相册墙视图",
                                                        selected = albumMode,
                                                        icon = { iconModifier ->
                                                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    imageVector = COUIIcons.GridView,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(18.dp),
                                                                    tint = if (albumMode) menuScheme.primary else menuScheme.onSurfaceContainer,
                                                                )
                                                            }
                                                        },
                                                        onClick = { albumMode = !albumMode },
                                                    ),
                                                    DropdownItem(
                                                        text = "搜索",
                                                        summary = query.trim().takeIf { it.isNotEmpty() },
                                                        selected = filterOpen,
                                                        icon = { iconModifier ->
                                                            Box(iconModifier, contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    imageVector = COUIIcons.Search,
                                                                    contentDescription = null,
                                                                    modifier = Modifier.size(18.dp),
                                                                    tint = if (filterOpen) menuScheme.primary else menuScheme.onSurfaceContainer,
                                                                )
                                                            }
                                                        },
                                                        onClick = {
                                                            filterOpen = !filterOpen
                                                            if (!filterOpen) query = ""
                                                        },
                                                    ),
                                                ),
                                            ),
                                        )
                                    }
                                    if (railActive) {
                                        PublishRailAnchoredPopup(
                                            ownerKey = "favorites_more_popup",
                                            buttonBounds = railMoreBounds,
                                            active = menuExpanded,
                                        ) {
                                            OverlayCascadingListPopup(
                                                show = menuExpanded,
                                                entries = menuEntries,
                                                popupPositionProvider = verticalRailPopupPositionProvider { railMoreBounds },
                                                onDismissRequest = { menuExpanded = false },
                                            )
                                        }
                                    } else {
                                        OverlayCascadingListPopup(
                                            show = menuExpanded,
                                            entries = menuEntries,
                                            popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                                            onDismissRequest = { menuExpanded = false },
                                        )
                                    }
                                }
                        },
                    )
                    if (filterOpen || filterInset > 0.dp) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(filterInset)
                                .clipToBounds(),
                        ) {
                            Column(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onSizeChanged { filterRowPx = it.height }
                                        .padding(
                                            start = TopAppBarDefaults.NavigationIconPadding,
                                            end = TopAppBarDefaults.ActionIconPadding,
                                            top = 6.dp,
                                            bottom = 6.dp,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    InputField(
                                        query = query,
                                        onQueryChange = { query = it },
                                        onSearch = {},
                                        expanded = filterOpen,
                                        onExpandedChange = {},
                                        modifier = Modifier.weight(1f).testTag("favorites_filter_input"),
                                        label = if (onReadLaterTab) "搜索稍后再看正文、作者或备注" else "搜索收藏内容或作者",
                                        backdrop = LocalBackdrop.current,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "取消",
                                        fontSize = 14.sp,
                                        color = menuScheme.primary,
                                        modifier = Modifier
                                            .clickable {
                                                filterOpen = false
                                                query = ""
                                            }
                                            .padding(horizontal = 4.dp, vertical = 6.dp)
                                            .testTag("favorites_filter_cancel"),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClearReadLater) {
        ConfirmDialog(
            title = "清空稍后再看",
            message = "将移除本机保存的全部稍后再看离线快照。",
            confirmText = "清空",
            onDismiss = { confirmClearReadLater = false },
            onConfirm = {
                confirmClearReadLater = false
                ReadLater.clearAll()
                filterOpen = false
                query = ""
                App.toast("已清空稍后再看")
            },
        )
    }
}

/** 我赞过的微博列表页面。 */
@Composable
fun MyLikesScreen(nav: NavState) {
    val accountKey = App.repo.session?.uid.orEmpty()
    val store = remember(accountKey) {
        FeedStore("my_likes_$accountKey") { cursor, force ->
            val uid = accountKey.ifBlank { App.repo.ownUid() }
            App.repo.likedStatuses(uid, cursor, force)
        }
    }
    SimpleStatusFeedScreen(
        nav = nav,
        title = "我赞过的",
        store = store,
        emptyText = "还没有赞过的微博",
        testTag = "my_likes_page",
    )
}

@Composable
private fun SimpleStatusFeedScreen(
    nav: NavState,
    title: String,
    store: FeedStore,
    emptyText: String,
    testTag: String,
    enableAlbumWall: Boolean = false,
) {
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)
    val backdrop = rememberLayerBackdrop()
    val blur = blurEffectsEnabled()
    val density = LocalDensity.current
    val topBarBounds = remember { TopBarBounds() }
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    var albumMode by remember { mutableStateOf(false) }
    var albumFilter by remember { mutableStateOf(MediaWallFilter.All) }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor()).testTag(testTag)) {
        CompositionLocalProvider(LocalTopBarBounds provides topBarBounds) {
            Box(
                Modifier
                    .fillMaxSize()
                    .layerBackdropIf(blur, backdrop)
                    .background(pageSurfaceColor())
                    .topBarOverscroll(topBarOverscroll),
            ) {
                WallpaperBackdropLayer()
                CompositionLocalProvider(LocalBackdrop provides if (blur) backdrop else null) {
                    StatusFeedList(
                        nav = nav,
                        store = store,
                        listState = listState,
                        topInset = topBarHeight,
                        emptyText = emptyText,
                        albumMode = enableAlbumWall && albumMode,
                        albumFilter = albumFilter,
                        onAlbumFilterChange = { albumFilter = it },
                    )
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blur) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).reportTopBarBottom(topBarBounds),
                    containerColor = pageContainerColor(),
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    val railActive = LocalVerticalRailActive.current
                    PublishVerticalRailTopButtons(
                        ownerKey = "simple_status_feed_$title",
                        topButtons = buildList {
                            add(backRailButton { nav.pop() })
                            if (enableAlbumWall) {
                                add(
                                    VerticalRailButton(
                                        icon = if (albumMode) COUIIcons.Notes else COUIIcons.GridView,
                                        contentDescription = if (albumMode) "切换列表视图" else "切换相册墙",
                                        slotKey = "album_toggle",
                                        onClick = { albumMode = !albumMode },
                                    ),
                                )
                            }
                        },
                    )
                    SmallTopAppBar(
                        title = title,
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        actions = {
                            if (!railActive && enableAlbumWall) {
                                HighlightedIconButton(
                                    onClick = { albumMode = !albumMode },
                                    modifier = Modifier.couiTopAppBarActionItem().testTag("favorites_album_toggle"),
                                ) {
                                    Icon(
                                        imageVector = if (albumMode) COUIIcons.Notes else COUIIcons.GridView,
                                        contentDescription = if (albumMode) "切换列表视图" else "切换相册墙",
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusFeedList(
    nav: NavState,
    store: FeedStore,
    listState: LazyListState,
    topInset: Dp,
    emptyText: String,
    extraTopInset: Dp = 0.dp,
    filteredEmptyText: String? = null,
    albumMode: Boolean = false,
    albumFilter: MediaWallFilter = MediaWallFilter.All,
    onAlbumFilterChange: (MediaWallFilter) -> Unit = {},
    itemKeyPrefix: String = "",
    transformItems: (List<Status>) -> List<Status> = { it },
) {
    val scope = rememberCoroutineScope()
    val pullState = rememberFullPagePullToRefreshState()
    val shownItems = transformItems(store.items)
    var autoFilling by remember(store, albumMode, albumFilter) { mutableStateOf(false) }
    var autoFillExhausted by remember(store, albumMode, albumFilter) { mutableStateOf(false) }

    suspend fun loadAlbumBurst(maxPages: Int = 4) {
        if (autoFilling || store.end) return
        autoFilling = true
        autoFillExhausted = false
        try {
            if (store.loading) {
                snapshotFlow { store.loading }.first { !it }
                withFrameNanos { }
                withFrameNanos { }
            }
            var fetched = 0
            while (fetched < maxPages && !store.end && store.error == null) {
                val info = listState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                val total = info.totalItemsCount
                if (fetched > 0 && total > 0 && last < total - 3) break
                if (fetched >= 2) delay(180)
                store.loadMore()
                fetched++
                withFrameNanos { }
                withFrameNanos { }
                if (store.loadMorePaused) break
            }
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            val total = info.totalItemsCount
            if (!store.end && store.error == null && (store.loadMorePaused || (total > 0 && last >= total - 3))) {
                autoFillExhausted = true
            }
        } finally {
            autoFilling = false
        }
    }

    SyncDeletedStatuses(store)
    LaunchedEffect(store) {
        if (!store.loaded) store.loadInitial()
    }
    LaunchedEffect(listState, store, albumMode, albumFilter, store.items.isNotEmpty()) {
        snapshotFlow {
            val info = listState.layoutInfo
            val canAutoLoad = !store.end && store.error == null && !store.loadMorePaused
            Triple(
                info.visibleItemsInfo.lastOrNull()?.index ?: -1,
                info.totalItemsCount,
                canAutoLoad,
            )
        }.collect { (last, total, canAutoLoad) ->
            if (total > 0 && last >= total - 3 && store.items.isNotEmpty() && canAutoLoad) {
                if (!albumMode) {
                    if (!store.loading) store.loadMore()
                } else if (!autoFillExhausted && !autoFilling) {
                    loadAlbumBurst()
                }
            }
        }
    }

    CoboFullPagePullToRefresh(
        isRefreshing = store.refreshing,
        onRefresh = {
            scope.launch {
                autoFillExhausted = false
                store.refresh()
            }
        },
        modifier = Modifier.fillMaxSize(),
        state = pullState,
        contentPadding = PaddingValues(top = topInset + extraTopInset),
        colors = fullPagePullToRefreshColors(backgroundColor = pageSurfaceColor()),
        refreshTexts = FullPageRefreshTexts,
        completeHoldDurationMillis = FullPageRefreshHoldMillis,
    ) {
        val feedCardFrame = App.settings.feedCardFrame
        val wallItems = if (albumMode) {
            extractMediaWallItems(
                statuses = shownItems,
                includeRetweeted = true,
                filter = albumFilter,
            )
        } else {
            emptyList()
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
            contentPadding = PaddingValues(
                start = 12.dp,
                top = glassBarContentTop(topInset, 4.dp) + extraTopInset,
                end = 12.dp,
                bottom = 16.dp + navBottomPadding(),
            ),
            verticalArrangement = Arrangement.spacedBy(if (albumMode) 3.dp else if (feedCardFrame) 8.dp else 0.dp),
        ) {
            if (albumMode) {
                item(key = "album_filter_tabs") {
                    TabRowWithContour(
                        tabs = MediaWallFilter.entries.map { it.label },
                        selectedTabIndex = albumFilter.ordinal,
                        onTabSelected = { idx -> onAlbumFilterChange(MediaWallFilter.entries[idx]) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 5.dp)
                            .testTag("favorites_album_tabs"),
                        height = TabRowDefaults.TabRowWithContourTinyHeight,
                        cornerRadius = TabRowDefaults.TabRowWithContourTinyCornerRadius,
                        contourPadding = TabRowDefaults.TabRowWithContourTinyPadding,
                        segmentPadding = 6.dp,
                    )
                }
            }
            val pendingAlbumAutoFill = albumMode &&
                store.items.isNotEmpty() &&
                !store.end &&
                store.error == null &&
                !autoFillExhausted &&
                wallItems.isEmpty()
            val isLoadingMore = store.loading || autoFilling || pendingAlbumAutoFill
            if (store.items.isEmpty()) {
                item(key = "my_content_empty_state") {
                    when {
                        store.refreshing || store.loading || (!store.loaded && store.error == null) -> LoadingState()
                        store.error != null -> ErrorState(store.error!!) {
                            scope.launch { store.refresh() }
                        }
                        !store.end && store.sinceId != null -> Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            EmptyState(emptyText)
                            Text(
                                text = if (store.loadMorePaused) "未发现新内容，轻点继续加载更多" else "轻点继续加载更多",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = COUITheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { scope.launch { store.loadMore() } }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                        else -> EmptyState(emptyText)
                    }
                }
            } else if (albumMode) {
                if (wallItems.isEmpty() && !isLoadingMore && store.error == null) {
                    item(key = "album_filtered_empty") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            EmptyState(
                                if (shownItems.isEmpty() && filteredEmptyText != null) filteredEmptyText
                                else "当前收藏中暂无匹配的图片或视频",
                            )
                            if (!store.end) {
                                Text(
                                    text = "轻点继续加载更多",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = COUITheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { scope.launch { loadAlbumBurst() } }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                } else if (wallItems.isNotEmpty()) {
                    mediaAlbumGridItems(
                        items = wallItems,
                        horizontalPadding = 0.dp,
                        onPhotoClick = { pics, idx -> nav.push(Route.Images(pics, idx)) },
                        onVideoClick = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                        onOpenPost = { nav.push(Route.Detail(it.id, it.mid, store.readOnly)) },
                        rowKeyPrefix = itemKeyPrefix,
                    )
                }
            } else if (shownItems.isEmpty()) {
                item(key = "my_content_filtered_empty") { EmptyState(filteredEmptyText ?: emptyText) }
            } else {
                itemsIndexed(
                    shownItems,
                    key = { _, s -> if (itemKeyPrefix.isEmpty()) s.id else "${itemKeyPrefix}_${s.id}" },
                ) { index, status ->
                    val rowKey = if (itemKeyPrefix.isEmpty()) status.id else "${itemKeyPrefix}_${status.id}"
                    val origin = rememberExpandOrigin()
                    val topBar = LocalTopBarBounds.current
                    val showDivider = !feedCardFrame && shownItems.drop(index + 1).any { !App.repo.isDeleted(it.id) }
                    SideEffect {
                        origin.listState = listState
                        origin.rowKey = rowKey
                        origin.originKey = "card:${status.id}"
                        origin.topBar = topBar
                    }
                    StatusCard(
                        status = status,
                        modifier = Modifier.expandOrigin(origin),
                        onOpen = { nav.push(Route.Detail(status.id, status.mid, store.readOnly), origin) },
                        onUser = { nav.push(Route.Profile(it.id)) },
                        onImage = { pics, i -> nav.push(Route.Images(pics, i)) },
                        onVideo = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                        onLike = {
                            val rawIdx = store.items.indexOfFirst { it.id == status.id }
                            if (rawIdx >= 0) scope.launch { store.like(rawIdx) }
                        },
                        onRepost = {
                            nav.push(
                                Route.Detail(status.id, status.mid, store.readOnly, DetailInitialSection.Reposts),
                                origin,
                            )
                        },
                        onComment = {
                            if (!App.maybeOpenQuickCommentComposer(status, readOnly = store.readOnly)) {
                                nav.push(
                                    Route.Detail(status.id, status.mid, store.readOnly, DetailInitialSection.Comments),
                                    origin,
                                )
                            }
                        },
                        actionsEnabled = !store.readOnly,
                        onOpenQuoted = { quoted, quotedOrigin ->
                            quotedOrigin.attachToRow(listState, rowKey, topBar)
                            nav.push(Route.Detail(quoted.id, quoted.mid, store.readOnly), quotedOrigin)
                        },
                        keepFrame = feedCardFrame,
                        showBottomDivider = showDivider,
                    )
                }
            }
            val manualLoadMore = !store.end &&
                store.sinceId != null &&
                (store.loadMorePaused || (albumMode && autoFillExhausted && wallItems.isNotEmpty()))
            if (store.items.isNotEmpty() && (isLoadingMore || store.error != null || manualLoadMore || (shownItems.isNotEmpty() && (!albumMode || wallItems.isNotEmpty())))) {
                val footerMode = when {
                    isLoadingMore -> MediaWallFooterState.Loading
                    store.error != null -> MediaWallFooterState.ErrorRetry
                    manualLoadMore -> MediaWallFooterState.ManualLoadMore
                    store.end -> MediaWallFooterState.End
                    else -> MediaWallFooterState.Hidden
                }
                item(key = "my_content_footer") {
                    MediaWallFooter(
                        state = footerMode,
                        loadingText = "正在加载更多…",
                        loadMoreText = if (store.loadMorePaused && !albumMode) "未发现新内容，轻点继续加载更多" else "轻点继续加载更多",
                        errorText = "加载失败，轻点重试",
                        endText = if (albumMode) "长按任意缩略图可查看原微博" else "没有更多了",
                        onLoadMore = {
                            scope.launch {
                                if (albumMode) loadAlbumBurst() else store.loadMore()
                            }
                        },
                    )
                }
            }
        }
    }
}

internal data class FavoritesSortState(
    val mode: FavoritesSortMode = FavoritesSortMode.PublishTime,
    val descending: Boolean = true,
) {
    val summary: String
        get() = "${mode.label} · ${if (descending) "新到旧" else "旧到新"}"
}

internal fun nextFavoritesSortState(
    current: FavoritesSortState,
    clicked: FavoritesSortMode,
): FavoritesSortState = if (current.mode == clicked) {
    current.copy(descending = !current.descending)
} else {
    FavoritesSortState(mode = clicked, descending = true)
}

internal fun filterAndSortFavorites(
    items: List<Status>,
    sortState: FavoritesSortState,
    hideExpired: Boolean,
    query: String,
    isDeleted: (String) -> Boolean = { App.repo.isDeleted(it) },
): List<Status> {
    val key = query.trim()
    val filtered = items.filter { status ->
        (!hideExpired || !isExpiredFavorite(status, isDeleted)) &&
            (key.isEmpty() || statusMatchesQuery(status, key))
    }
    return when (sortState.mode) {
        FavoritesSortMode.PublishTime -> if (sortState.descending) {
            filtered.sortedByDescending(::statusTimestampKey)
        } else {
            filtered.sortedBy(::statusTimestampKey)
        }
        FavoritesSortMode.FavoriteTime -> {
            val hasAllFavoriteTimes = filtered.isNotEmpty() && filtered.all { it.favoritedTimeMillis > 0L }
            if (hasAllFavoriteTimes) {
                if (sortState.descending) {
                    filtered.sortedByDescending { it.favoritedTimeMillis }
                } else {
                    filtered.sortedBy { it.favoritedTimeMillis }
                }
            } else {
                // 缺失 favorited_time 时保持来源原始顺序为「从新到旧」，反转即为「从旧到新」。
                if (sortState.descending) filtered else filtered.asReversed()
            }
        }
    }
}

private fun statusTimestampKey(status: Status): Long =
    parseWeiboTimeMillis(status.createdAt).takeIf { it > 0L }
        ?: status.id.toLongOrNull()
        ?: 0L

private fun statusMatchesQuery(status: Status, keyword: String): Boolean {
    if (status.plainText.contains(keyword, ignoreCase = true)) return true
    if (status.user?.name?.contains(keyword, ignoreCase = true) == true) return true
    val quoted = status.retweeted ?: return false
    if (quoted.plainText.contains(keyword, ignoreCase = true)) return true
    return quoted.user?.name?.contains(keyword, ignoreCase = true) == true
}

private fun isExpiredFavorite(
    status: Status,
    isDeleted: (String) -> Boolean,
): Boolean {
    if (isDeleted(status.id)) return true
    val author = status.user
    if (author == null || (author.id.isBlank() && author.name.isBlank())) return true
    val text = status.plainText.trim()
    val hasMedia = status.pics.isNotEmpty() || status.video != null || status.bigPic != null
    if (!hasMedia && status.retweeted == null && text.isBlank()) return true
    if (!hasMedia && isWeiboExpiredNotice(text)) return true
    val quoted = status.retweeted
    if (!hasMedia && quoted != null && (text.isBlank() || text == "转发微博")) {
        return isExpiredFavorite(quoted, isDeleted)
    }
    return false
}

private val WeiboExpiredNoticeMarkers = listOf(
    "抱歉，此微博已被",
    "此微博已被作者删除",
    "该微博已被删除",
    "该微博已删除",
    "原微博已删除",
    "此条微博已被删除",
    "此微博已不可见",
    "该微博已不可见",
    "暂时没有这条微博的查看权限",
    "由于作者设置",
    "由于博主设置",
    "微博已不存在",
    "该内容暂时无法查看",
    "内容暂不可见",
    "此内容暂不可见",
    "该账号因被投诉违反",
    "根据相关法律法规和政策",
)

private fun isWeiboExpiredNotice(text: String): Boolean =
    text.length <= 80 && WeiboExpiredNoticeMarkers.any { text.contains(it) }
