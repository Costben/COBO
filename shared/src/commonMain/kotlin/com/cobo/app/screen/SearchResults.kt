@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi::class,
)

package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import com.cobo.app.platform.platformScreenSizePx
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Scale
import com.cobo.app.App
import com.cobo.app.data.ContentFilterRules
import com.cobo.app.data.ContentFilters
import com.cobo.app.data.DetailInitialSection
import com.cobo.app.data.FeedPage
import com.cobo.app.data.FilterSurface
import com.cobo.app.data.FollowTags
import com.cobo.app.data.Membership
import com.cobo.app.data.SearchFeaturedUser
import com.cobo.app.data.SearchSort
import com.cobo.app.data.Status
import com.cobo.app.data.TopicItem
import com.cobo.app.data.User
import com.cobo.app.data.shouldFilterStatus
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.LocalActiveDivisionGap
import com.cobo.app.ui.LocalBottomBarBounds
import com.cobo.app.ui.LocalLinkHandler
import com.cobo.app.ui.LocalTopBarBounds
import com.cobo.app.ui.NavState
import com.cobo.app.ui.Route
import com.cobo.app.ui.attachToGridRow
import com.cobo.app.ui.attachToRow
import com.cobo.app.ui.components.PinchColumnsContainer
import com.cobo.app.ui.components.pinchReflowItemScale
import com.cobo.app.ui.components.rememberPinchReflowPlacementSpec
import com.cobo.app.ui.rememberHorizontalSafePadding
import com.cobo.app.ui.rememberSingleColumnHorizontalPadding
import com.cobo.app.ui.resolveWaterfallColumns
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.CoboFeedCardSurface
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.FoldableIntroText
import com.cobo.app.ui.components.FollowTagBadge
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.MemberBadge
import com.cobo.app.ui.components.StatusCard
import com.cobo.app.ui.components.UserRow
import com.cobo.app.ui.components.fmtCount
import com.cobo.app.ui.components.performToggleFeedback
import com.cobo.app.ui.expandOrigin
import com.cobo.app.ui.rememberExpandOrigin
import com.cobo.app.ui.resolveWeiboLink
import io.github.suqi8.coui.kmp.basic.ButtonDefaults
import io.github.suqi8.coui.kmp.basic.ButtonSize
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.ChipTabData
import io.github.suqi8.coui.kmp.basic.ChipTabDefaults
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Community
import io.github.suqi8.coui.kmp.icon.extended.Contacts
import io.github.suqi8.coui.kmp.icon.extended.Image
import io.github.suqi8.coui.kmp.icon.extended.Location
import io.github.suqi8.coui.kmp.icon.extended.Notes
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.extended.Sort
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * 统一的水平内边距：以 COUI 搜索历史规范为准，手机端 16dp，w600dp 以上宽屏 20dp。
 */
@Composable
fun searchHorizontalPadding(): Dp {
    val widthDp = platformScreenSizePx().first / LocalDensity.current.density
    return if (widthDp >= 600f) 20.dp else 16.dp
}

/**
 * 搜索结果分类。前 3 项保持「微博 / 用户 / 话题」，其余分类在胶囊栏可横向滚动或点左侧菜单切换。
 */
enum class SearchTab(val label: String) {
    Weibo("微博"),
    Users("用户"),
    Topics("话题"),
    Pictures("图片"),
    Videos("视频"),
    Following("关注"),
    SuperTopics("超话"),
    Places("地点"),
}

private const val MAX_DUPLICATE_SEARCH_RETRIES = 2

internal fun normalizeSearchCursor(raw: String?): String? =
    raw?.trim()?.takeIf { it.isNotBlank() && it != "0" && !it.equals("null", ignoreCase = true) }

internal fun resolveNextSearchRequest(currentPage: Int, currentCursor: String?): Pair<Int, String?> {
    val page = currentPage.coerceAtLeast(1)
    val cursor = normalizeSearchCursor(currentCursor) ?: return page to null
    if (cursor.startsWith("pg:")) {
        val nextPage = cursor.removePrefix("pg:").toIntOrNull()?.takeIf { it > 0 } ?: page
        return nextPage to null
    }
    return page to cursor
}

/**
 * 一个分类自己的翻页状态。
 */
interface SearchTabState {
    val count: Int
    var page: Int
    var sinceId: String?
    var end: Boolean
    var started: Boolean
    var autoLoadMorePaused: Boolean
    fun reset()
}

@Stable
class SearchTabItems<T> : SearchTabState {
    val items = mutableStateListOf<T>()
    override val count: Int get() = items.size
    override var page by mutableIntStateOf(1)
    override var sinceId by mutableStateOf<String?>(null)
    override var end by mutableStateOf(false)
    override var started by mutableStateOf(false)
    override var autoLoadMorePaused by mutableStateOf(false)

    override fun reset() {
        items.clear()
        page = 1
        sinceId = null
        end = false
        started = false
        autoLoadMorePaused = false
    }
}

/**
 * 首页搜索面板的搜索结果状态持有器。
 */
@Stable
class SearchResultsState(
    private val scope: CoroutineScope,
    private val searchWeibo: suspend (keyword: String, page: Int, sinceId: String?, force: Boolean, sort: SearchSort) -> FeedPage =
        { keyword, page, sinceId, force, sort ->
            App.repo.search(keyword, page, force = force, sort = sort, sinceId = sinceId)
        },
    private val searchUsersApi: suspend (keyword: String, page: Int, force: Boolean) -> List<User> =
        { keyword, page, force -> App.repo.searchUsers(keyword, page, force = force) },
    private val searchTopicsApi: suspend (keyword: String, page: Int, force: Boolean) -> List<TopicItem> =
        { keyword, page, force -> App.repo.searchTopics(keyword, page, force = force) },
    private val searchPicturesApi: suspend (keyword: String, page: Int, sinceId: String?, force: Boolean) -> FeedPage =
        { keyword, page, _, force -> App.repo.searchPictures(keyword, page, force = force) },
    private val searchVideosApi: suspend (keyword: String, page: Int, sinceId: String?, force: Boolean) -> FeedPage =
        { keyword, page, _, force -> App.repo.searchVideos(keyword, page, force = force) },
    private val searchFollowingApi: suspend (keyword: String, page: Int, sinceId: String?, force: Boolean) -> FeedPage =
        { keyword, page, _, force -> App.repo.searchFollowing(keyword, page, force = force) },
    private val searchSuperTopicsApi: suspend (keyword: String, page: Int, force: Boolean) -> List<TopicItem> =
        { keyword, page, force -> App.repo.searchSuperTopicCards(keyword, page, force = force) },
    private val searchPlacesApi: suspend (keyword: String, page: Int, force: Boolean) -> List<TopicItem> =
        { keyword, page, force -> App.repo.searchPlaces(keyword, page, force = force) },
) {
    var submitted by mutableStateOf("")
    var tab by mutableStateOf(SearchTab.Weibo)
    var sort by mutableStateOf(SearchSort.Comprehensive)

    val featuredUsers = mutableStateListOf<SearchFeaturedUser>()
    val weibo = SearchTabItems<Status>()
    val users = SearchTabItems<User>()
    val topics = SearchTabItems<TopicItem>()
    val pictures = SearchTabItems<Status>()
    val videos = SearchTabItems<Status>()
    val following = SearchTabItems<Status>()
    val superTopics = SearchTabItems<TopicItem>()
    val places = SearchTabItems<TopicItem>()

    var loading by mutableStateOf(false)
    var loadingMore by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)

    private var requestToken = 0

    fun stateFor(t: SearchTab): SearchTabState = when (t) {
        SearchTab.Weibo -> weibo
        SearchTab.Users -> users
        SearchTab.Topics -> topics
        SearchTab.Pictures -> pictures
        SearchTab.Videos -> videos
        SearchTab.Following -> following
        SearchTab.SuperTopics -> superTopics
        SearchTab.Places -> places
    }

    private suspend fun loadFeedTab(
        target: SearchTabItems<Status>,
        reset: Boolean,
        token: Int,
        onResetFeatured: ((List<SearchFeaturedUser>) -> Unit)? = null,
        fetch: suspend (page: Int, sinceId: String?) -> FeedPage,
    ) {
        if (reset) {
            val pageResult = fetch(1, null)
            if (token != requestToken) return
            target.items.clear()
            onResetFeatured?.invoke(pageResult.featuredUsers)
            val known = HashSet<String>()
            pageResult.items.forEach { if (known.add(it.id)) target.items.add(it) }
            target.page = 2
            target.sinceId = normalizeSearchCursor(pageResult.sinceId)
            target.started = true
            target.autoLoadMorePaused = false
            target.end = pageResult.items.isEmpty()
            return
        }
        val known = target.items.mapTo(HashSet()) { it.id }
        var requestPage = target.page.coerceAtLeast(1)
        var requestCursor = normalizeSearchCursor(target.sinceId)
        var added = 0
        var lastPageEmpty = false
        var cursorStuck = false
        var prevPageIds: Set<String>? = null
        var repeatedSamePage = false
        var exhaustedAttempts = false
        // 实时搜索新帖可能挤移页界导致整页重复，游标/页码仍在推进时最多顺延补拉 2 页避免停滞。
        for (attempt in 0..MAX_DUPLICATE_SEARCH_RETRIES) {
            val (actualPage, actualCursor) = resolveNextSearchRequest(requestPage, requestCursor)
            val pageResult = fetch(actualPage, actualCursor)
            if (token != requestToken) return
            val pageIds = pageResult.items.mapTo(LinkedHashSet()) { it.id }
            var pageAdded = 0
            pageResult.items.forEach {
                if (known.add(it.id)) {
                    target.items.add(it)
                    pageAdded++
                }
            }
            added += pageAdded
            lastPageEmpty = pageResult.items.isEmpty()
            val rawNextCursor = normalizeSearchCursor(pageResult.sinceId)
            cursorStuck = actualCursor != null && rawNextCursor == actualCursor
            val nextCursor = rawNextCursor?.takeUnless { it == actualCursor }
            repeatedSamePage = prevPageIds != null && pageIds == prevPageIds && nextCursor == null
            prevPageIds = pageIds
            requestPage = actualPage + 1
            requestCursor = nextCursor
            if (added > 0 || lastPageEmpty || cursorStuck || repeatedSamePage) break
            if (attempt == MAX_DUPLICATE_SEARCH_RETRIES) exhaustedAttempts = true
        }
        target.page = requestPage
        target.sinceId = requestCursor
        target.started = true
        target.autoLoadMorePaused = exhaustedAttempts
        if (lastPageEmpty || (added == 0 && (cursorStuck || repeatedSamePage))) {
            target.end = true
        }
    }

    private suspend fun loadTopicTab(
        target: SearchTabItems<TopicItem>,
        reset: Boolean,
        token: Int,
        fetch: suspend (page: Int) -> List<TopicItem>,
    ) {
        val nextPage = if (reset) 1 else target.page
        val pageItems = fetch(nextPage)
        if (token != requestToken) return
        if (reset) target.items.clear()
        val known = target.items.mapTo(HashSet()) { it.containerId ?: it.scheme.ifBlank { it.title } }
        pageItems.forEach { item ->
            val key = item.containerId ?: item.scheme.ifBlank { item.title }
            if (known.add(key)) target.items.add(item)
        }
        target.page = nextPage + 1
        target.started = true
        if (pageItems.isEmpty()) target.end = true
    }

    suspend fun load(which: SearchTab, reset: Boolean, force: Boolean = true) {
        val keyword = submitted
        if (keyword.isBlank()) return
        if (!reset && (loading || loadingMore || stateFor(which).end)) return
        val token = if (reset) ++requestToken else requestToken
        if (reset) {
            loading = true
            error = null
            loadingMore = false
        } else {
            loadingMore = true
            error = null
        }
        try {
            // 续页始终强制请求最新数据，避免无 TTL 的 HTTP 缓存永久冻结旧结果或空页。
            val f = if (reset) force else true
            when (which) {
                SearchTab.Weibo -> loadFeedTab(
                    target = weibo,
                    reset = reset,
                    token = token,
                    onResetFeatured = { list ->
                        featuredUsers.clear()
                        if (sort == SearchSort.Comprehensive) featuredUsers.addAll(list)
                    },
                ) { nextPage, sinceId -> searchWeibo(keyword, nextPage, sinceId, f, sort) }

                SearchTab.Users -> {
                    val nextPage = if (reset) 1 else users.page
                    val pageItems = searchUsersApi(keyword, nextPage, f)
                    if (token != requestToken) return
                    if (reset) users.items.clear()
                    val known = users.items.mapTo(HashSet()) { it.id }
                    pageItems.forEach { if (known.add(it.id)) users.items.add(it) }
                    users.page = nextPage + 1
                    users.started = true
                    if (pageItems.isEmpty()) users.end = true
                }

                SearchTab.Topics -> loadTopicTab(topics, reset, token) { nextPage ->
                    searchTopicsApi(keyword, nextPage, f)
                }

                SearchTab.Pictures -> loadFeedTab(pictures, reset, token) { nextPage, sinceId ->
                    searchPicturesApi(keyword, nextPage, sinceId, f)
                }

                SearchTab.Videos -> loadFeedTab(videos, reset, token) { nextPage, sinceId ->
                    searchVideosApi(keyword, nextPage, sinceId, f)
                }

                SearchTab.Following -> loadFeedTab(following, reset, token) { nextPage, sinceId ->
                    searchFollowingApi(keyword, nextPage, sinceId, f)
                }

                SearchTab.SuperTopics -> loadTopicTab(superTopics, reset, token) { nextPage ->
                    searchSuperTopicsApi(keyword, nextPage, f)
                }

                SearchTab.Places -> loadTopicTab(places, reset, token) { nextPage ->
                    searchPlacesApi(keyword, nextPage, f)
                }
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            if (token == requestToken && (!reset || which == tab)) {
                error = t.message ?: "搜索失败"
            }
        } finally {
            if (token == requestToken) {
                if (reset) {
                    if (which == tab) loading = false
                } else {
                    loadingMore = false
                }
            }
        }
    }

    private fun resetAllTabs() {
        featuredUsers.clear()
        weibo.reset()
        users.reset()
        topics.reset()
        pictures.reset()
        videos.reset()
        following.reset()
        superTopics.reset()
        places.reset()
    }

    fun runSearch(
        keyword: String,
        discoverState: SearchDiscoverState? = null,
        recordHistory: Boolean = true,
    ) {
        val q = keyword.trim()
        if (q.isEmpty()) return
        discoverState?.clearEditing()
        if (recordHistory) App.settings.pushSearchHistory(q)
        resetAllTabs()
        submitted = q
        // 「加载中」要在这一次组合里就摆上：结果容器下一帧才读得到 loading，
        // 否则会先按「已有数据」把结果推上来，再被转圈打断。
        loading = true
        scope.launch {
            load(tab, reset = true, force = true)
        }
    }

    fun selectTab(next: SearchTab) {
        if (next == tab) return
        tab = next
        error = null
        loadingMore = false
        if (submitted.isNotBlank() && !stateFor(next).started) {
            loading = true
            scope.launch { load(next, reset = true) }
        } else {
            ++requestToken
            loading = false
        }
    }

    fun selectSort(next: SearchSort) {
        if (next == sort) return
        sort = next
        error = null
        if (submitted.isBlank()) return
        tab = SearchTab.Weibo
        featuredUsers.clear()
        weibo.reset()
        loading = true
        scope.launch { load(SearchTab.Weibo, reset = true, force = true) }
    }

    fun clearResults() {
        ++requestToken
        submitted = ""
        error = null
        loading = false
        loadingMore = false
        resetAllTabs()
    }
}

@Composable
fun rememberSearchResultsState(
    scope: CoroutineScope = rememberCoroutineScope(),
): SearchResultsState {
    val state = remember(scope) { SearchResultsState(scope) }
    SyncLikedStatuses(state.weibo.items, state.pictures.items, state.videos.items, state.following.items)
    return state
}

@Composable
fun ResultState(
    loading: Boolean,
    error: String?,
    emptyText: String,
    onRetry: () -> Unit,
) {
    when {
        loading -> LoadingState()
        error != null -> ErrorState(error, onRetry = onRetry)
        else -> EmptyState(emptyText)
    }
}

@Composable
fun TopicRow(
    topic: TopicItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hashWrap: Boolean = true,
) {
    val scheme = COUITheme.colorScheme
    val squircleEnabled = isSquircleEnabled()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (topic.pic.isNotBlank()) {
            val shape = remember(squircleEnabled) { SquircleShape(10.dp, squircleEnabled = squircleEnabled) }
            val platformContext = LocalPlatformContext.current
            val topicPicRequest = remember(topic.pic, platformContext) {
                ImageRequest.Builder(platformContext)
                    .data(topic.pic)
                    .size(160, 160)
                    .scale(Scale.FILL)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(
                model = topicPicRequest,
                contentDescription = topic.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(44.dp)
                    .clip(shape)
                    .background(scheme.surfaceContainerHigh),
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                if (hashWrap) "#${topic.title}#" else topic.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOf(topic.desc1, topic.desc2)
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (meta.isNotBlank()) {
                Text(
                    meta,
                    fontSize = 11.sp,
                    color = scheme.onSurfaceSecondary,
                    maxLines = if (App.settings.foldLongText) 2 else Int.MAX_VALUE,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchFeaturedUserCard(
    featured: SearchFeaturedUser,
    onOpenProfile: () -> Unit,
    onFollowClick: () -> Unit,
    onOpenLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    val user = featured.user
    val tag = FollowTags[user.id]
    val canFollow = !App.repo.guest && user.id != App.repo.session?.uid
    CoboFeedCardSurface(
        modifier = modifier,
        insideMargin = PaddingValues(14.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onOpenProfile),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(user.avatar, 52.dp, verifiedKind = user.verifiedKind)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = user.name,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (tag != null) {
                            FollowTagBadge(tag, compact = true)
                        }
                        if (user.membership != Membership.None) {
                            MemberBadge(user.membership, compact = true, rank = user.mbrank)
                        }
                    }
                    val subtitle = featured.desc1.ifBlank { user.description }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = 12.sp,
                            color = scheme.onSurfaceSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
                if (canFollow) {
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        text = if (user.following) "已关注" else "关注",
                        onClick = onFollowClick,
                        colors = if (user.following) ButtonDefaults.textButtonColors() else ButtonDefaults.textButtonColorsPrimary(),
                        size = ButtonSize.Small,
                        modifier = Modifier.testTag("search_featured_follow"),
                    )
                }
            }

            val stats = buildList {
                if (user.statuses > 0) add("微博 ${fmtCount(user.statuses)}")
                if (user.friends > 0) add("关注 ${fmtCount(user.friends)}")
                if (user.followers > 0) add("粉丝 ${fmtCount(user.followers)}")
            }.joinToString(" · ")
            if (stats.isNotBlank()) {
                Text(
                    text = stats,
                    fontSize = 12.sp,
                    color = scheme.onSurfaceSecondary,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            if (user.description.isNotBlank() && user.description != featured.desc1) {
                FoldableIntroText(
                    text = user.description,
                    budget = 100,
                    maxNewlines = 1,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (featured.desc2.isNotBlank()) {
                Text(
                    text = featured.desc2,
                    fontSize = 12.sp,
                    color = scheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .then(
                            if (featured.desc2Scheme.isNotBlank()) {
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onOpenLink(featured.desc2Scheme) }
                            } else {
                                Modifier
                            },
                        ),
                )
            }
        }
    }
}

fun openTopicDestination(
    nav: NavState,
    topic: TopicItem,
    onSearchKeyword: (String) -> Unit,
) {
    val id = topic.containerId
    if (id != null) {
        nav.push(
            Route.SuperTopic(
                id,
                resolveWeiboLink(topic.scheme) ?: "https://m.weibo.cn/p/index?containerid=$id",
            ),
        )
        return
    }
    if (topic.scheme.isNotBlank()) {
        val topicQuery = com.cobo.app.ui.weiboTopicQuery(topic.scheme)
        if (topicQuery != null) {
            nav.push(Route.TopicFeed(topicQuery))
            return
        }
    }
    val cleanTitle = topic.title.trim()
    if (cleanTitle.isNotEmpty()) {
        val formatted = if (cleanTitle.startsWith("#") && cleanTitle.endsWith("#")) cleanTitle else "#$cleanTitle#"
        nav.push(Route.TopicFeed(formatted))
        return
    }
    onSearchKeyword(topic.title)
}

private fun SearchTab.icon(): androidx.compose.ui.graphics.vector.ImageVector = when (this) {
    SearchTab.Weibo -> COUIIcons.Notes
    SearchTab.Users -> COUIIcons.Contacts
    SearchTab.Topics -> CoboIcons.Topic
    SearchTab.Pictures -> COUIIcons.Image
    SearchTab.Videos -> COUIIcons.Play
    SearchTab.Following -> COUIIcons.Community
    SearchTab.SuperTopics -> CoboIcons.SuperTopic
    SearchTab.Places -> COUIIcons.Location
}

/** 搜索结果的分类胶囊：分类名 + 图标，交给顶栏的筛选行画。 */
@Composable
fun rememberSearchFilterTabs(): List<ChipTabData> = remember {
    SearchTab.entries.map { tabItem ->
        ChipTabData(label = tabItem.label, icon = tabItem.icon())
    }
}

/**
 * 分类胶囊左侧四宫格圆钮弹出的级联菜单：分类与排序方式。
 *
 * 胶囊由顶栏组件画、菜单由调用方挂，所以锚点由调用方给：把这块放在那颗
 * [ChipTabDefaults.Height] 见方的圆钮所在的位置即可。
 */
@Composable
fun SearchFilterMenu(
    state: SearchResultsState,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val hapticFeedback = LocalHapticFeedback.current
    val iconTint = COUITheme.colorScheme.onSurfaceContainer
    val selectedTint = COUITheme.colorScheme.primary
    val dropdownPositionProvider = remember(horizontalPadding) {
        ListPopupDefaults.dropdownPositionProvider(horizontalMargin = horizontalPadding)
    }
    val menuEntries = remember(state.tab, state.sort, hapticFeedback, iconTint, selectedTint) {
        val categoryItems = SearchTab.entries.map { tabItem ->
            val selected = state.tab == tabItem
            val tint = if (selected) selectedTint else iconTint
            DropdownItem(
                text = tabItem.label,
                selected = selected,
                icon = filterMenuItemIcon(tabItem.icon(), tint),
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                    state.selectTab(tabItem)
                },
            )
        }
        val sortChildren = SearchSort.entries.map { sortItem ->
            DropdownItem(
                text = sortItem.label,
                selected = sortItem == state.sort,
                onClick = {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                    state.selectSort(sortItem)
                },
            )
        }
        val sortEntry = DropdownItem(
            text = "排序方式",
            enabled = state.tab == SearchTab.Weibo,
            icon = filterMenuItemIcon(COUIIcons.Sort, iconTint),
            children = sortChildren,
        )
        listOf(
            DropdownEntry(items = categoryItems),
            DropdownEntry(items = listOf(sortEntry)),
        )
    }

    Box(modifier) {
        OverlayCascadingListPopup(
            show = expanded,
            entries = menuEntries,
            onDismissRequest = { onExpandedChange(false) },
            popupPositionProvider = dropdownPositionProvider,
            alignment = PopupPositionProvider.Align.Start,
            collapseOnSelection = true,
        )
    }
}

/**
 * 在 LazyListScope 中添加搜索结果各项。
 */
fun LazyListScope.searchResultsItems(
    state: SearchResultsState,
    nav: NavState,
    horizontalPadding: Dp,
    scope: CoroutineScope,
    onSelectKeyword: (String) -> Unit,
    filterRules: ContentFilterRules = ContentFilters.rules,
    selfUid: String? = App.repo.session?.uid,
    listState: LazyListState? = null,
) {
    if (state.loading) return

    // 分类胶囊挂在顶栏的筛选行上（见 SearchFilterTopAppBar），不再跟着列表滚走。
    when (state.tab) {
        SearchTab.Weibo -> {
            if (state.sort == SearchSort.Comprehensive && state.featuredUsers.isNotEmpty()) {
                itemsIndexed(
                    state.featuredUsers,
                    key = { _, f -> "featured_${f.user.id}" },
                    contentType = { _, _ -> "search_featured_user" },
                ) { idx, featured ->
                    val linkHandler = LocalLinkHandler.current
                    val haptic = LocalHapticFeedback.current
                    val effectiveUser = featured.user.copy(
                        following = App.repo.isFollowingUser(featured.user.id, featured.user.following),
                    )
                    Box(Modifier.padding(horizontal = 12.dp)) {
                        SearchFeaturedUserCard(
                            featured = featured.copy(user = effectiveUser),
                            onOpenProfile = { nav.push(Route.Profile(featured.user.id)) },
                            onFollowClick = {
                                val target = effectiveUser
                                if (!App.repo.isFollowInFlight(target.id)) {
                                    val targetFollow = !target.following
                                    haptic.performToggleFeedback(targetFollow)
                                    scope.launch {
                                        runCatching { App.repo.follow(target.id, targetFollow) }
                                            .onSuccess { applied ->
                                                if (applied) {
                                                    val realIdx = state.featuredUsers.indexOfFirst { it.user.id == target.id }
                                                    if (realIdx >= 0) {
                                                        state.featuredUsers[realIdx] = state.featuredUsers[realIdx].copy(
                                                            user = target.copy(following = targetFollow),
                                                        )
                                                    }
                                                    App.notifyFollowChanged()
                                                    App.toast(if (targetFollow) "已关注" else "已取消关注")
                                                    if (targetFollow) App.maybePromptFollowGroup(target.id)
                                                }
                                            }
                                            .onFailure {
                                                if (!App.requestRiskVerify(it, "关注")) {
                                                    App.toast(it.message ?: "操作失败")
                                                }
                                            }
                                    }
                                }
                            },
                            onOpenLink = { url -> linkHandler(url) },
                            modifier = Modifier.testTag("search_featured_user_$idx"),
                        )
                    }
                }
            }
            searchStatusTabItems(
                items = state.weibo.items,
                started = state.weibo.started,
                error = state.error,
                tabKey = "weibo",
                emptyText = "没有找到相关微博",
                horizontalPadding = horizontalPadding,
                nav = nav,
                scope = scope,
                filterRules = filterRules,
                selfUid = selfUid,
                listState = listState,
                onRetry = { scope.launch { state.load(SearchTab.Weibo, reset = true, force = true) } },
            )
        }

        SearchTab.Pictures -> searchStatusTabItems(
            items = state.pictures.items,
            started = state.pictures.started,
            error = state.error,
            tabKey = "pictures",
            emptyText = "没有找到相关图片微博",
            horizontalPadding = horizontalPadding,
            nav = nav,
            scope = scope,
            filterRules = filterRules,
            selfUid = selfUid,
            listState = listState,
            onRetry = { scope.launch { state.load(SearchTab.Pictures, reset = true, force = true) } },
        )

        SearchTab.Videos -> searchStatusTabItems(
            items = state.videos.items,
            started = state.videos.started,
            error = state.error,
            tabKey = "videos",
            emptyText = "没有找到相关视频",
            horizontalPadding = horizontalPadding,
            nav = nav,
            scope = scope,
            filterRules = filterRules,
            selfUid = selfUid,
            listState = listState,
            onRetry = { scope.launch { state.load(SearchTab.Videos, reset = true, force = true) } },
        )

        SearchTab.Following -> searchStatusTabItems(
            items = state.following.items,
            started = state.following.started,
            error = state.error,
            tabKey = "following",
            emptyText = if (App.repo.guest) "登录后可查看关注的人里的搜索结果" else "关注的人里没有找到相关微博",
            horizontalPadding = horizontalPadding,
            nav = nav,
            scope = scope,
            filterRules = filterRules,
            selfUid = selfUid,
            listState = listState,
            onRetry = { scope.launch { state.load(SearchTab.Following, reset = true, force = true) } },
        )

        SearchTab.Users -> {
            if (state.users.items.isEmpty()) {
                if (state.error != null || state.users.started) {
                    item(key = "search_users_empty") {
                        Box(Modifier.padding(horizontal = horizontalPadding)) {
                            ResultState(
                                loading = false,
                                error = state.error,
                                emptyText = "没有找到相关用户",
                            ) { scope.launch { state.load(SearchTab.Users, reset = true, force = true) } }
                        }
                    }
                }
            } else {
                itemsIndexed(
                    state.users.items,
                    key = { _, u -> "user_${u.id}" },
                    contentType = { _, _ -> "search_user" },
                ) { index, user ->
                    Box(Modifier.padding(horizontal = horizontalPadding)) {
                        UserRow(
                            user = user,
                            modifier = Modifier.testTag("search_user_$index"),
                            onClick = { nav.push(Route.Profile(user.id)) },
                        )
                    }
                }
            }
        }

        SearchTab.Topics -> searchTopicTabItems(
            items = state.topics.items,
            started = state.topics.started,
            error = state.error,
            tabKey = "topic",
            emptyText = "没有找到相关话题",
            hashWrap = true,
            horizontalPadding = horizontalPadding,
            onRetry = { scope.launch { state.load(SearchTab.Topics, reset = true, force = true) } },
            onClick = { topic ->
                openTopicDestination(nav = nav, topic = topic, onSearchKeyword = onSelectKeyword)
            },
        )

        SearchTab.SuperTopics -> searchTopicTabItems(
            items = state.superTopics.items,
            started = state.superTopics.started,
            error = state.error,
            tabKey = "supertopic",
            emptyText = "没有找到相关超话",
            hashWrap = false,
            horizontalPadding = horizontalPadding,
            onRetry = { scope.launch { state.load(SearchTab.SuperTopics, reset = true, force = true) } },
            onClick = { topic ->
                openTopicDestination(nav = nav, topic = topic, onSearchKeyword = onSelectKeyword)
            },
        )

        SearchTab.Places -> searchTopicTabItems(
            items = state.places.items,
            started = state.places.started,
            error = state.error,
            tabKey = "place",
            emptyText = "没有找到相关地点",
            hashWrap = false,
            horizontalPadding = horizontalPadding,
            onRetry = { scope.launch { state.load(SearchTab.Places, reset = true, force = true) } },
            onClick = { place ->
                val url = resolveWeiboLink(place.scheme)
                if (url != null) {
                    nav.push(Route.Web(url, place.title))
                } else {
                    onSelectKeyword(place.title)
                }
            },
        )
    }

    item(key = "search_loading_more_or_end") {
        val tabState = state.stateFor(state.tab)
        val scheme = COUITheme.colorScheme
        when {
            state.loadingMore -> LoadingState()
            state.error != null && tabState.count > 0 -> Box(Modifier.padding(horizontal = horizontalPadding)) {
                ErrorState(
                    message = state.error!!,
                    onRetry = {
                        tabState.autoLoadMorePaused = false
                        scope.launch { state.load(state.tab, reset = false, force = true) }
                    },
                )
            }
            tabState.end && (tabState.count > 0 || (state.tab == SearchTab.Weibo && state.featuredUsers.isNotEmpty())) -> Text(
                "没有更多了",
                fontSize = 12.sp,
                color = scheme.onSurfaceSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding, vertical = 16.dp),
            )
            tabState.started && !tabState.end && tabState.count > 0 -> Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TextButton(
                    text = "轻点继续加载",
                    onClick = {
                        tabState.autoLoadMorePaused = false
                        scope.launch { state.load(state.tab, reset = false, force = true) }
                    },
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        }
    }
}

private fun LazyListScope.searchStatusTabItems(
    items: MutableList<Status>,
    started: Boolean,
    error: String?,
    tabKey: String,
    emptyText: String,
    horizontalPadding: Dp,
    nav: NavState,
    scope: CoroutineScope,
    filterRules: ContentFilterRules,
    selfUid: String?,
    listState: LazyListState? = null,
    onRetry: () -> Unit,
) {
    if (items.isEmpty()) {
        if (error != null || started) {
            item(key = "search_${tabKey}_empty") {
                Box(Modifier.padding(horizontal = horizontalPadding)) {
                    ResultState(
                        loading = false,
                        error = error,
                        emptyText = emptyText,
                        onRetry = onRetry,
                    )
                }
            }
        }
        return
    }
    val visibleItems = items.filterNot {
        shouldFilterStatus(it, filterRules, FilterSurface.SearchAndHot, selfUid)
    }
    if (visibleItems.isEmpty()) {
        item(key = "search_${tabKey}_filtered_empty") {
            Box(Modifier.padding(horizontal = horizontalPadding)) {
                EmptyState("当前结果均已被屏蔽规则隐藏")
            }
        }
        return
    }
    val feedCardFrame = App.settings.feedCardFrame
    val lastVisibleIdx = visibleItems.indexOfLast { !App.repo.isDeleted(it.id) }
    itemsIndexed(
        visibleItems,
        key = { _, s -> "${tabKey}_${s.id}" },
        contentType = { _, _ -> "search_status_$tabKey" },
    ) { idx, status ->
        SearchStatusCardItem(
            status = status,
            idx = idx,
            feedCardFrame = feedCardFrame,
            showBottomDivider = !feedCardFrame && idx < lastVisibleIdx,
            compact = false,
            tabKey = tabKey,
            items = items,
            nav = nav,
            scope = scope,
            listState = listState,
        )
    }
}

@Composable
private fun rememberWaterfallGridLayout(columns: Int): Pair<Dp, PaddingValues> {
    val divisionGap = LocalActiveDivisionGap.current
    val gridSpacing = if (divisionGap != null && columns == 2) {
        (divisionGap.second - divisionGap.first).coerceAtLeast(10f).dp
    } else if (columns >= 3) {
        8.dp
    } else {
        10.dp
    }
    val layoutDirection = LocalLayoutDirection.current
    val horizontalPadding = if (columns <= 1) {
        rememberSingleColumnHorizontalPadding()
    } else {
        val safe = rememberHorizontalSafePadding()
        PaddingValues(
            start = safe.calculateLeftPadding(layoutDirection) + 12.dp,
            end = safe.calculateRightPadding(layoutDirection) + 12.dp,
        )
    }
    return gridSpacing to horizontalPadding
}

@Composable
private fun SearchStatusCardItem(
    status: Status,
    idx: Int,
    feedCardFrame: Boolean,
    showBottomDivider: Boolean,
    compact: Boolean,
    tabKey: String,
    items: MutableList<Status>,
    nav: NavState,
    scope: CoroutineScope,
    listState: LazyListState? = null,
    gridState: LazyStaggeredGridState? = null,
) {
    val origin = rememberExpandOrigin()
    val topBar = LocalTopBarBounds.current
    val bottomBar = LocalBottomBarBounds.current
    val rowKey = "${tabKey}_${status.id}"
    SideEffect {
        if (gridState != null) {
            origin.attachToGridRow(gridState, rowKey, topBar, bottomBar)
        } else {
            origin.attachToRow(listState, rowKey, topBar, bottomBar)
        }
        origin.originKey = "card:${status.id}"
    }
    Box(Modifier.padding(horizontal = if (gridState != null) 0.dp else 12.dp)) {
        StatusCard(
            status = status,
            modifier = Modifier
                .expandOrigin(origin)
                .then(if (tabKey == "weibo") Modifier.testTag("search_card_$idx") else Modifier.testTag("search_${tabKey}_$idx")),
            keepFrame = feedCardFrame,
            showBottomDivider = showBottomDivider,
            compact = compact,
            onOpen = { nav.push(Route.Detail(status.id, status.mid), origin) },
            onDeleted = { items.removeAll { it.id == status.id } },
            onOpenQuoted = { quoted, quotedOrigin ->
                if (gridState != null) {
                    quotedOrigin.attachToGridRow(gridState, rowKey, topBar, bottomBar)
                } else {
                    quotedOrigin.attachToRow(listState, rowKey, topBar, bottomBar)
                }
                nav.push(Route.Detail(quoted.id, quoted.mid), quotedOrigin)
            },
            onUser = { nav.push(Route.Profile(it.id)) },
            onImage = { pics, i -> nav.push(Route.Images(pics, i), origin) },
            onVideo = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
            onLike = {
                scope.launch {
                    val updated = App.toggleStatusLike(status) ?: return@launch
                    val realIdx = items.indexOfFirst { it.id == status.id }
                    if (realIdx >= 0) {
                        items[realIdx] = updated
                    }
                }
            },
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
}

/**
 * 宽屏瀑布流模式下的搜索结果网格：微博卡片按多列瀑布流展示，其他内容（用户/话题/超话/地点）跨列排布。
 */
@Composable
fun SearchWaterfallResultsGrid(
    state: SearchResultsState,
    gridState: LazyStaggeredGridState,
    nav: NavState,
    scope: CoroutineScope,
    onSelectKeyword: (String) -> Unit,
    topPadding: Dp,
    bottomPadding: Dp,
    filterRules: ContentFilterRules = ContentFilters.rules,
    selfUid: String? = App.repo.session?.uid,
    modifier: Modifier = Modifier,
) {
    val columns = resolveWaterfallColumns(App.settings.landscapeFeedColumns)
    val (gridSpacing, horizontalInsets) = rememberWaterfallGridLayout(columns)
    val direction = LocalLayoutDirection.current
    val fullLineExtraPadding = if (columns >= 2) (searchHorizontalPadding() - 12.dp).coerceAtLeast(0.dp) else 0.dp
    val effectiveKeepFrame = App.settings.feedCardFrame || columns >= 2
    val compactCards = columns >= 3
    val pinchZoomEnabled = App.settings.pinchZoomEnabled
    val isStatusTab = state.tab != SearchTab.Users &&
        state.tab != SearchTab.Topics &&
        state.tab != SearchTab.SuperTopics &&
        state.tab != SearchTab.Places

    LaunchedEffect(state.submitted, state.tab, state.sort, state.stateFor(state.tab).count, gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val tabState = state.stateFor(state.tab)
            val canLoadMore = state.submitted.isNotBlank() &&
                tabState.started &&
                !tabState.end &&
                !tabState.autoLoadMorePaused &&
                tabState.count > 0 &&
                !state.loading &&
                !state.loadingMore &&
                state.error == null
            Triple(info.visibleItemsInfo.lastOrNull()?.index ?: -1, info.totalItemsCount, canLoadMore)
        }.collect { (last, total, canLoadMore) ->
            if (canLoadMore && total > 0 && last >= total - 3) {
                state.load(state.tab, reset = false, force = true)
            }
        }
    }

    PinchColumnsContainer(
        enabled = isStatusTab,
        columns = columns,
        onColumnsChange = App.settings::applyLandscapeFeedColumns,
        scrollableState = gridState,
        hudTopOffset = topPadding + 8.dp,
        modifier = modifier.fillMaxSize(),
    ) {
        val placementSpec = rememberPinchReflowPlacementSpec()
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical()
                .testTag("search_waterfall_grid"),
            contentPadding = PaddingValues(
                start = horizontalInsets.calculateLeftPadding(direction),
                top = topPadding,
                end = horizontalInsets.calculateRightPadding(direction),
                bottom = bottomPadding,
            ),
            horizontalArrangement = Arrangement.spacedBy(gridSpacing),
            verticalItemSpacing = 8.dp,
        ) {
            if (state.loading) return@LazyVerticalStaggeredGrid
            if (isStatusTab) {
                searchStatusStaggeredItems(
                    state = state,
                    fullLineExtraPadding = fullLineExtraPadding,
                    feedCardFrame = effectiveKeepFrame,
                    compactCards = compactCards,
                    pinchZoomEnabled = pinchZoomEnabled,
                    placementSpec = placementSpec,
                    scope = scope,
                    filterRules = filterRules,
                    selfUid = selfUid,
                    nav = nav,
                    gridState = gridState,
                )
            } else {
                searchOtherStaggeredItems(
                    state = state,
                    fullLineExtraPadding = fullLineExtraPadding,
                    scope = scope,
                    nav = nav,
                    onSelectKeyword = onSelectKeyword,
                )
            }
            item(key = "search_waterfall_footer", span = StaggeredGridItemSpan.FullLine) {
                val tabState = state.stateFor(state.tab)
                val scheme = COUITheme.colorScheme
                when {
                    state.loadingMore -> LoadingState()
                    state.error != null && tabState.count > 0 -> Box(Modifier.padding(horizontal = fullLineExtraPadding)) {
                        ErrorState(
                            message = state.error!!,
                            onRetry = {
                                tabState.autoLoadMorePaused = false
                                scope.launch { state.load(state.tab, reset = false, force = true) }
                            },
                        )
                    }
                    tabState.end && (tabState.count > 0 || (state.tab == SearchTab.Weibo && state.featuredUsers.isNotEmpty())) -> Text(
                        "没有更多了",
                        fontSize = 12.sp,
                        color = scheme.onSurfaceSecondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = fullLineExtraPadding, vertical = 16.dp),
                    )
                    tabState.started && !tabState.end && tabState.count > 0 -> Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        TextButton(
                            text = "轻点继续加载",
                            onClick = {
                                tabState.autoLoadMorePaused = false
                                scope.launch { state.load(state.tab, reset = false, force = true) }
                            },
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun LazyStaggeredGridScope.searchStatusStaggeredItems(
    state: SearchResultsState,
    fullLineExtraPadding: Dp,
    feedCardFrame: Boolean,
    compactCards: Boolean,
    pinchZoomEnabled: Boolean,
    placementSpec: androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.unit.IntOffset>,
    scope: CoroutineScope,
    filterRules: ContentFilterRules,
    selfUid: String?,
    nav: NavState,
    gridState: LazyStaggeredGridState,
) {
    val items = when (state.tab) {
        SearchTab.Weibo -> state.weibo.items
        SearchTab.Pictures -> state.pictures.items
        SearchTab.Videos -> state.videos.items
        SearchTab.Following -> state.following.items
        else -> state.weibo.items
    }
    val tabKey = when (state.tab) {
        SearchTab.Weibo -> "weibo"
        SearchTab.Pictures -> "pictures"
        SearchTab.Videos -> "videos"
        SearchTab.Following -> "following"
        else -> "weibo"
    }
    val emptyText = when (state.tab) {
        SearchTab.Weibo -> "没有找到相关微博"
        SearchTab.Pictures -> "没有找到相关图片微博"
        SearchTab.Videos -> "没有找到相关视频"
        else -> if (App.repo.guest) "登录后可查看关注的人里的搜索结果" else "关注的人里没有找到相关微博"
    }
    if (state.tab == SearchTab.Weibo && state.sort == SearchSort.Comprehensive && state.featuredUsers.isNotEmpty()) {
        staggeredItemsIndexed(
            items = state.featuredUsers,
            key = { _, f -> "featured_${f.user.id}" },
            contentType = { _, _ -> "search_featured_user" },
            span = { _, _ -> StaggeredGridItemSpan.FullLine },
        ) { idx, featured ->
            val linkHandler = LocalLinkHandler.current
            val haptic = LocalHapticFeedback.current
            val effectiveUser = featured.user.copy(
                following = App.repo.isFollowingUser(featured.user.id, featured.user.following),
            )
            Box(Modifier.fillMaxWidth()) {
                SearchFeaturedUserCard(
                    featured = featured.copy(user = effectiveUser),
                    onOpenProfile = { nav.push(Route.Profile(featured.user.id)) },
                    onFollowClick = {
                        val target = effectiveUser
                        if (!App.repo.isFollowInFlight(target.id)) {
                            val targetFollow = !target.following
                            haptic.performToggleFeedback(targetFollow)
                            scope.launch {
                                runCatching { App.repo.follow(target.id, targetFollow) }
                                    .onSuccess { applied ->
                                        if (applied) {
                                            val realIdx = state.featuredUsers.indexOfFirst { it.user.id == target.id }
                                            if (realIdx >= 0) {
                                                state.featuredUsers[realIdx] = state.featuredUsers[realIdx].copy(
                                                    user = target.copy(following = targetFollow),
                                                )
                                            }
                                            App.notifyFollowChanged()
                                            App.toast(if (targetFollow) "已关注" else "已取消关注")
                                            if (targetFollow) App.maybePromptFollowGroup(target.id)
                                        }
                                    }
                                    .onFailure {
                                        if (!App.requestRiskVerify(it, "关注")) {
                                            App.toast(it.message ?: "操作失败")
                                        }
                                    }
                            }
                        }
                    },
                    onOpenLink = { url -> linkHandler(url) },
                    modifier = Modifier.testTag("search_featured_user_$idx"),
                )
            }
        }
    }
    if (items.isEmpty()) {
        if (state.error != null || state.stateFor(state.tab).started) {
            item(key = "search_wf_${tabKey}_empty", span = StaggeredGridItemSpan.FullLine) {
                Box(Modifier.fillMaxWidth().padding(horizontal = fullLineExtraPadding)) {
                    ResultState(
                        loading = false,
                        error = state.error,
                        emptyText = emptyText,
                        onRetry = { scope.launch { state.load(state.tab, reset = true, force = true) } },
                    )
                }
            }
        }
        return
    }
    val visibleItems = items.filterNot {
        shouldFilterStatus(it, filterRules, FilterSurface.SearchAndHot, selfUid)
    }
    if (visibleItems.isEmpty()) {
        item(key = "search_wf_${tabKey}_filtered_empty", span = StaggeredGridItemSpan.FullLine) {
            Box(Modifier.fillMaxWidth().padding(horizontal = fullLineExtraPadding)) {
                EmptyState("当前结果均已被屏蔽规则隐藏")
            }
        }
        return
    }
    staggeredItemsIndexed(
        items = visibleItems,
        key = { _, s -> "${tabKey}_${s.id}" },
        contentType = { _, _ -> "search_status_wf_$tabKey" },
    ) { idx, status ->
        val itemContent: @Composable () -> Unit = {
            SearchStatusCardItem(
                status = status,
                idx = idx,
                feedCardFrame = feedCardFrame,
                showBottomDivider = false,
                compact = compactCards,
                tabKey = tabKey,
                items = items,
                nav = nav,
                scope = scope,
                gridState = gridState,
            )
        }
        if (pinchZoomEnabled) {
            Box(
                modifier = Modifier
                    .animateItem(
                        fadeInSpec = null,
                        placementSpec = placementSpec,
                        fadeOutSpec = null,
                    )
                    .pinchReflowItemScale(
                        index = idx,
                        itemKey = "${tabKey}_${status.id}",
                    ),
            ) {
                itemContent()
            }
        } else {
            itemContent()
        }
    }
}

private fun LazyStaggeredGridScope.searchOtherStaggeredItems(
    state: SearchResultsState,
    fullLineExtraPadding: Dp,
    scope: CoroutineScope,
    nav: NavState,
    onSelectKeyword: (String) -> Unit,
) {
    when (state.tab) {
        SearchTab.Users -> {
            if (state.users.items.isEmpty()) {
                if (state.error != null || state.users.started) {
                    item(key = "search_users_empty", span = StaggeredGridItemSpan.FullLine) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = fullLineExtraPadding)) {
                            ResultState(
                                loading = false,
                                error = state.error,
                                emptyText = "没有找到相关用户",
                            ) { scope.launch { state.load(SearchTab.Users, reset = true, force = true) } }
                        }
                    }
                }
            } else {
                staggeredItemsIndexed(
                    items = state.users.items,
                    key = { _, u -> "user_${u.id}" },
                    contentType = { _, _ -> "search_user" },
                    span = { _, _ -> StaggeredGridItemSpan.FullLine },
                ) { index, user ->
                    Box(Modifier.fillMaxWidth().padding(horizontal = fullLineExtraPadding)) {
                        UserRow(
                            user = user,
                            modifier = Modifier.testTag("search_user_$index"),
                            onClick = { nav.push(Route.Profile(user.id)) },
                        )
                    }
                }
            }
        }
        else -> {
            val config = when (state.tab) {
                SearchTab.Topics -> SearchTopicTabConfig(state.topics.items, state.topics.started, "topic", "没有找到相关话题", true) { t ->
                    openTopicDestination(nav = nav, topic = t, onSearchKeyword = onSelectKeyword)
                }
                SearchTab.SuperTopics -> SearchTopicTabConfig(state.superTopics.items, state.superTopics.started, "supertopic", "没有找到相关超话", false) { t ->
                    openTopicDestination(nav = nav, topic = t, onSearchKeyword = onSelectKeyword)
                }
                else -> SearchTopicTabConfig(state.places.items, state.places.started, "place", "没有找到相关地点", false) { t ->
                    val url = resolveWeiboLink(t.scheme)
                    if (url != null) nav.push(Route.Web(url, t.title)) else onSelectKeyword(t.title)
                }
            }
            if (config.items.isEmpty()) {
                if (state.error != null || config.started) {
                    item(key = "search_wf_${config.tabKey}_empty", span = StaggeredGridItemSpan.FullLine) {
                        Box(Modifier.fillMaxWidth().padding(horizontal = fullLineExtraPadding)) {
                            ResultState(
                                loading = false,
                                error = state.error,
                                emptyText = config.emptyText,
                            ) { scope.launch { state.load(state.tab, reset = true, force = true) } }
                        }
                    }
                }
            } else {
                staggeredItemsIndexed(
                    items = config.items,
                    key = { idx, t -> "${config.tabKey}_${idx}_${t.containerId ?: t.title}" },
                    contentType = { _, _ -> "search_topic_wf_${config.tabKey}" },
                    span = { _, _ -> StaggeredGridItemSpan.FullLine },
                ) { index, topic ->
                    Box(Modifier.fillMaxWidth().padding(horizontal = fullLineExtraPadding)) {
                        TopicRow(
                            topic = topic,
                            hashWrap = config.hashWrap,
                            modifier = Modifier.testTag("search_${config.tabKey}_$index"),
                            onClick = { config.onClick(topic) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StatusWaterfallGrid(
    items: List<Status>,
    gridState: LazyStaggeredGridState,
    loading: Boolean,
    loadingMore: Boolean,
    endReached: Boolean,
    error: String?,
    emptyText: String,
    topPadding: Dp,
    bottomPadding: Dp,
    onLoadMore: () -> Unit,
    onRetry: () -> Unit,
    onDeleteItem: (Status) -> Unit,
    onLikeItem: (Status) -> Unit,
    nav: NavState,
    modifier: Modifier = Modifier,
) {
    val columns = resolveWaterfallColumns(App.settings.landscapeFeedColumns)
    val (gridSpacing, horizontalInsets) = rememberWaterfallGridLayout(columns)
    val direction = LocalLayoutDirection.current
    val effectiveKeepFrame = App.settings.feedCardFrame || columns >= 2
    val compactCards = columns >= 3
    val pinchZoomEnabled = App.settings.pinchZoomEnabled
    val filterRules = ContentFilters.rules
    val selfUid = App.repo.session?.uid
    val visibleItems = items.filterNot {
        shouldFilterStatus(it, filterRules, FilterSurface.SearchAndHot, selfUid)
    }

    LaunchedEffect(items.size, loadingMore, endReached, error, gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last to info.totalItemsCount
        }.collect { (last, total) ->
            if (total > 0 && last >= total - 3 && items.isNotEmpty() && !loadingMore && !endReached && error == null) {
                onLoadMore()
            }
        }
    }

    PinchColumnsContainer(
        enabled = true,
        columns = columns,
        onColumnsChange = App.settings::applyLandscapeFeedColumns,
        scrollableState = gridState,
        hudTopOffset = topPadding + 16.dp,
        modifier = modifier.fillMaxSize(),
    ) {
        val placementSpec = rememberPinchReflowPlacementSpec()
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(columns),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .scrollEndHaptic()
                .overScrollVertical()
                .testTag("status_waterfall_grid"),
            contentPadding = PaddingValues(
                start = horizontalInsets.calculateLeftPadding(direction),
                top = topPadding + 8.dp,
                end = horizontalInsets.calculateRightPadding(direction),
                bottom = bottomPadding,
            ),
            horizontalArrangement = Arrangement.spacedBy(gridSpacing),
            verticalItemSpacing = 8.dp,
        ) {
            if (visibleItems.isEmpty()) {
                item(key = "wf_empty", span = StaggeredGridItemSpan.FullLine) {
                    when {
                        loading -> LoadingState()
                        error != null -> ErrorState(error, onRetry = onRetry)
                        items.isNotEmpty() -> EmptyState("当前内容均已被屏蔽规则隐藏")
                        else -> EmptyState(emptyText)
                    }
                }
            } else {
                staggeredItemsIndexed(
                    items = visibleItems,
                    key = { _, s -> s.id },
                    contentType = { _, _ -> "status_wf" },
                ) { idx, status ->
                    val origin = rememberExpandOrigin()
                    val topBar = LocalTopBarBounds.current
                    val bottomBar = LocalBottomBarBounds.current
                    SideEffect {
                        origin.attachToGridRow(gridState, status.id, topBar, bottomBar)
                        origin.originKey = "card:${status.id}"
                    }
                    val itemContent: @Composable () -> Unit = {
                        StatusCard(
                            status = status,
                            modifier = Modifier
                                .expandOrigin(origin)
                                .testTag("status_wf_card_$idx"),
                            keepFrame = effectiveKeepFrame,
                            compact = compactCards,
                            showBottomDivider = false,
                            onOpen = { nav.push(Route.Detail(status.id, status.mid), origin) },
                            onDeleted = { onDeleteItem(status) },
                            onOpenQuoted = { quoted, quotedOrigin ->
                                quotedOrigin.attachToGridRow(gridState, status.id, topBar, bottomBar)
                                nav.push(Route.Detail(quoted.id, quoted.mid), quotedOrigin)
                            },
                            onUser = { nav.push(Route.Profile(it.id)) },
                            onImage = { pics, i -> nav.push(Route.Images(pics, i), origin) },
                            onVideo = { nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover)) },
                            onLike = { onLikeItem(status) },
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
                    if (pinchZoomEnabled) {
                        Box(
                            modifier = Modifier
                                .animateItem(
                                    fadeInSpec = null,
                                    placementSpec = placementSpec,
                                    fadeOutSpec = null,
                                )
                                .pinchReflowItemScale(
                                    index = idx,
                                    itemKey = status.id,
                                ),
                        ) {
                            itemContent()
                        }
                    } else {
                        itemContent()
                    }
                }
            }
            if (items.isNotEmpty()) {
                item(key = "wf_footer", span = StaggeredGridItemSpan.FullLine) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        when {
                            loadingMore -> LoadingState()
                            error != null -> ErrorState(error, onRetry = onLoadMore)
                            endReached -> Text(
                                "没有更多了",
                                fontSize = 12.sp,
                                color = COUITheme.colorScheme.onSurfaceSecondary,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class SearchTopicTabConfig(
    val items: List<TopicItem>,
    val started: Boolean,
    val tabKey: String,
    val emptyText: String,
    val hashWrap: Boolean,
    val onClick: (TopicItem) -> Unit,
)

private fun LazyListScope.searchTopicTabItems(
    items: List<TopicItem>,
    started: Boolean,
    error: String?,
    tabKey: String,
    emptyText: String,
    hashWrap: Boolean,
    horizontalPadding: Dp,
    onRetry: () -> Unit,
    onClick: (TopicItem) -> Unit,
) {
    if (items.isEmpty()) {
        if (error != null || started) {
            item(key = "search_${tabKey}_empty") {
                Box(Modifier.padding(horizontal = horizontalPadding)) {
                    ResultState(
                        loading = false,
                        error = error,
                        emptyText = emptyText,
                        onRetry = onRetry,
                    )
                }
            }
        }
        return
    }
    itemsIndexed(
        items,
        key = { idx, t -> "${tabKey}_${idx}_${t.containerId ?: t.title}" },
        contentType = { _, _ -> "search_topic_$tabKey" },
    ) { index, topic ->
        Box(Modifier.padding(horizontal = horizontalPadding)) {
            TopicRow(
                topic = topic,
                hashWrap = hashWrap,
                modifier = Modifier.testTag("search_${tabKey}_$index"),
                onClick = { onClick(topic) },
            )
        }
    }
}
