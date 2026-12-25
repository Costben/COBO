package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.cobo.app.App
import com.cobo.app.data.ContentFilters
import com.cobo.app.data.DetailInitialSection
import com.cobo.app.data.FilterSurface
import com.cobo.app.data.shouldFilterStatus
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.expandOrigin
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberExpandOrigin
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.CoboFullPagePullToRefresh
import com.cobo.app.ui.components.FullPageRefreshHoldMillis
import com.cobo.app.ui.components.FullPageRefreshTexts
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.StatusCard
import com.cobo.app.ui.components.navBottomPadding
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.launch

@Composable
fun ContainerScreen(nav: NavState, cid: String, title: String) {
    val scope = rememberCoroutineScope()
    val isFavorites = cid == "230267"
    val store = remember(cid) {
        if (isFavorites) {
            FeedStore(cid) { cursor, force -> App.repo.favorites(cursor, force) }
        } else {
            FeedStore(cid)
        }
    }
    val listState = rememberLazyListState()
    BindScrollToTop(listState)
    val pullState = rememberFullPagePullToRefreshState()
    val backdrop = rememberLayerBackdrop()
    val blur = blurEffectsEnabled()
    val density = LocalDensity.current
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)

    SyncDeletedStatuses(store)
    LaunchedEffect(cid) { store.loadInitial() }
    if (isFavorites) {
        val favVersion = App.repo.favoritesVersion
        LaunchedEffect(favVersion) {
            if (favVersion > 0) store.refresh()
        }
    }
    LaunchedEffect(listState, store) {
        snapshotFlow {
            val info = listState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }.collect { (last, total) ->
            if (total > 0 && last >= total - 2 && store.items.isNotEmpty()) store.loadMore()
        }
    }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blur, backdrop)
                .background(pageSurfaceColor()),
        ) {
            WallpaperBackdropLayer()
            CompositionLocalProvider(LocalBackdrop provides if (blur) backdrop else null) {
                CoboFullPagePullToRefresh(
                isRefreshing = store.refreshing,
                onRefresh = { scope.launch { store.refresh() } },
                modifier = Modifier.fillMaxSize(),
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
                    val filterRules = ContentFilters.rules
                    val selfUid = App.repo.session?.uid
                    val visibleIndexed = store.items.withIndex().filterNot {
                        !isFavorites && shouldFilterStatus(it.value, filterRules, FilterSurface.Feed, selfUid)
                    }
                    if (store.items.isEmpty()) {
                        item {
                            when {
                                store.refreshing -> LoadingState()
                                store.error != null -> ErrorState(store.error!!) {
                                    scope.launch { store.refresh() }
                                }
                                else -> EmptyState(if (isFavorites) "还没有收藏的微博" else "这里还没有内容")
                            }
                        }
                    } else if (visibleIndexed.isEmpty()) {
                        item(key = "filtered_empty") { EmptyState("当前内容均已被屏蔽规则隐藏") }
                    }
                    items(visibleIndexed, key = { it.value.id }) { (index, status) ->
                        val origin = rememberExpandOrigin()
                        StatusCard(
                            status = status,
                            modifier = Modifier.expandOrigin(origin),
                            onOpen = { nav.push(Route.Detail(status.id, status.mid), origin) },
                            onOpenQuoted = { quoted, quotedOrigin ->
                                nav.push(Route.Detail(quoted.id, quoted.mid), quotedOrigin)
                            },
                            onUser = { nav.push(Route.Profile(it.id)) },
                            onImage = { pics, i -> nav.push(Route.Images(pics, i)) },
                            onVideo = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                            onLike = { scope.launch { store.like(index) } },
                            onRepost = {
                                nav.push(
                                    Route.Detail(status.id, status.mid, initialSection = DetailInitialSection.Reposts),
                                    origin,
                                )
                            },
                            onComment = {
                                if (!App.maybeOpenQuickCommentComposer(status)) {
                                    nav.push(
                                        Route.Detail(status.id, status.mid, initialSection = DetailInitialSection.Comments),
                                        origin,
                                    )
                                }
                            },
                        )
                    }
                    if (store.items.isNotEmpty()) {
                        item {
                            if (store.loading) LoadingState()
                        }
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
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(ownerKey = "container", topButtons = listOf(backRailButton { nav.pop() }))
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter),
                    containerColor = pageContainerColor(),
                    scrollFraction = {
                        val scrolled = if (listState.firstVisibleItemIndex > 0) Float.MAX_VALUE
                        else listState.firstVisibleItemScrollOffset.toFloat()
                        AppBarBlurOverlayDefaults.scrollAlpha(scrolled, density)
                    },
                ) {
                    SmallTopAppBar(
                        title = title,
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                    )
                }
            }
        }
    }
}
