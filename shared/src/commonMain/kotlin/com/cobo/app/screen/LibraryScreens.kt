package com.cobo.app.screen

import com.cobo.app.platform.formatEpochMillis
import com.cobo.app.platform.ioDispatcher

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cobo.app.App
import com.cobo.app.data.Account
import com.cobo.app.data.Draft
import com.cobo.app.data.HistoryItem
import com.cobo.app.data.UserRemarks
import com.cobo.app.data.resolveHistoryStatus
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.WeiboRichText
import com.cobo.app.ui.components.coboCardSwipeRevealStyle
import com.cobo.app.ui.components.fmtCount
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.VerticalRailButton
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberTopBarOverscrollTracker
import com.cobo.app.ui.topBarOverscroll
import com.cobo.app.ui.wallpaperCardColors
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SearchTextMatcher
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.SwipeRevealAction
import io.github.suqi8.coui.kmp.basic.SwipeRevealBox
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.basic.rememberSwipeRevealState
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun formatStamp(millis: Long): String =
    formatEpochMillis(millis, "MM-dd HH:mm")

@Composable
fun DraftsScreen(nav: NavState) {
    var drafts by remember { mutableStateOf(App.store.drafts()) }
    val current = nav.current

    LaunchedEffect(current) {
        if (current is Route.Drafts) drafts = App.store.drafts()
    }

    val blurEffects = blurEffectsEnabled()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val overscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(overscroll),
        ) {
            WallpaperBackdropLayer()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().scrollEndHaptic(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 8.dp),
                    end = 12.dp,
                    bottom = 12.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (drafts.isEmpty()) {
                    item { EmptyState("没有草稿") }
                }
                itemsIndexed(drafts, key = { _, draft -> draft.time }) { index, draft ->
                    Card(
                        modifier = Modifier.fillMaxWidth().testTag("draft_row_$index"),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                        onClick = {
                            App.store.removeDraft(draft.time)
                            drafts = App.store.drafts()
                            nav.push(Route.Publish(draft.text))
                        },
                    ) {
                        Text(draft.text, fontSize = 14.sp, maxLines = 4)
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                formatStamp(draft.time),
                                fontSize = 11.sp,
                                color = COUITheme.colorScheme.onSurfaceSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            HighlightedIconButton(
                                onClick = {
                                    App.store.removeDraft(draft.time)
                                    drafts = App.store.drafts()
                                },
                            ) {
                                Icon(COUIIcons.Delete, "删除", Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(ownerKey = "drafts", topButtons = listOf(backRailButton { nav.pop() }))
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageContainerColor(),
                    scrollFraction = rememberListScrollFraction(listState, overscroll),
                ) {
                    SmallTopAppBar(
                        title = "草稿箱",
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

/** 补位的位移：定长缓出，到位置就停，不回弹。 */
private val HistoryPlacementSpec: FiniteAnimationSpec<IntOffset> =
    tween(durationMillis = 220, easing = FastOutSlowInEasing)

@OptIn(ExperimentalCOUIApi::class)
@Composable
fun HistoryScreen(nav: NavState) {
    var history by remember { mutableStateOf(App.store.history()) }
    var confirm by remember { mutableStateOf(false) }
    // 同一时间只展开一行，和通知栏一样：拉开新的一行，上一行自己收回去。
    var openId by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    BindScrollToTop(listState)
    // 点击右上角搜索图标在顶栏内横向展开搜索框，输入即过滤；取消或清空时恢复默认态。
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val searchTerms = remember(query) { SearchTextMatcher.parseTerms(query) }
    val shown = remember(history, searchTerms) {
        filterHistoryItems(history, searchTerms)
    }

    // 从详情页回来时不重排：看过的记录只把浏览时间写回文件，顺序要等离开本页再进来才生效；
    // 但若在详情页里检测到微博已被删除或更新了快照，需原地同步标记与图片信息。
    LaunchedEffect(nav.current) {
        if (nav.current is Route.History) {
            openId = null
            val latestById = withContext(ioDispatcher) {
                App.store.history().associateBy { it.id }
            }
            history = history.mapNotNull { old -> latestById[old.id] }
        }
    }

    val pageColor = pageContainerColor()
    val blurEffects = blurEffectsEnabled()
    // 顶栏玻璃要有东西可采样：把列表录进 backdrop，顶栏浮在上面做渐变模糊。
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val overscroll = rememberTopBarOverscrollTracker(listState)
    val swipeStyle = coboCardSwipeRevealStyle()

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor()),
        ) {
            WallpaperBackdropLayer()
            CompositionLocalProvider(LocalBackdrop provides null) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .topBarOverscroll(overscroll)
                        .scrollEndHaptic(),
                    state = listState,
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        top = glassBarContentTop(topBarHeight, 8.dp),
                        end = 12.dp,
                        bottom = 12.dp + navBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    when {
                        history.isEmpty() -> item { EmptyState("还没有浏览记录") }
                        shown.isEmpty() -> item { EmptyState("没有匹配的记录") }
                        else -> item {
                            Text(
                                "左滑记录可删除",
                                fontSize = 12.sp,
                                color = COUITheme.colorScheme.onSurfaceSecondary,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }
                    itemsIndexed(shown, key = { _, item -> item.id }) { index, item: HistoryItem ->
                        val swipe = rememberSwipeRevealState()
                        val scope = rememberCoroutineScope()
                        LaunchedEffect(swipe.isRevealed) {
                            if (swipe.isRevealed) openId = item.id
                        }
                        LaunchedEffect(openId) {
                            if (openId != item.id && swipe.isRevealed) swipe.close()
                        }
                        SwipeRevealBox(
                            actions = listOf(
                                SwipeRevealAction(
                                    description = "删除这条记录",
                                    onClick = {
                                        App.store.removeHistory(item.id)
                                        history = history.filterNot { it.id == item.id }
                                    },
                                ),
                            ),
                            // 删掉的一行已经滑走淡出，不再要淡出动画；下面的条目按 animateItem 补位。
                            modifier = Modifier
                                .animateItem(fadeInSpec = null, placementSpec = HistoryPlacementSpec, fadeOutSpec = null)
                                .testTag("history_row_$index"),
                            state = swipe,
                            style = swipeStyle,
                            dismissOnFullSwipe = true,
                        ) {
                            HistoryRowBody(
                                item = item,
                                highlightTerms = searchTerms,
                                modifier = Modifier.clickable {
                                    if (swipe.isRevealed) {
                                        scope.launch { swipe.close() }
                                    } else {
                                        nav.push(Route.Detail(item.id, item.mid, fromHistory = true))
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            // 内容铺到状态栏下面，顶栏玻璃才有东西可采样（COUI 17 规范要求 edgeToEdge）。
            LocalEdgeToEdge provides true,
        ) {
            SettingsSearchTopBar(
                title = "浏览历史",
                query = query,
                expanded = searchExpanded,
                onQueryChange = { query = it },
                onExpandedChange = { searchExpanded = it },
                onBack = nav::pop,
                listState = listState,
                modifier = Modifier.align(Alignment.TopCenter),
                overscroll = overscroll,
                placeholder = "搜索浏览历史",
                searchButtonContentDescription = "搜索浏览历史",
                showSearchButton = history.isNotEmpty(),
                searchBarTestTag = "history_filter_input",
                extraActions = if (history.isNotEmpty()) {
                    {
                        HighlightedIconButton(
                            onClick = { confirm = true },
                            modifier = Modifier.couiTopAppBarActionItem().testTag("history_clear"),
                        ) {
                            Icon(
                                imageVector = COUIIcons.Delete,
                                contentDescription = "清空",
                                modifier = Modifier.size(22.dp),
                                tint = COUITheme.colorScheme.error,
                            )
                        }
                    }
                } else {
                    null
                },
            )
        }
    }

    if (confirm) {
        ConfirmDialog(
            title = "清空浏览历史",
            message = "会删除本地保存的全部浏览记录与缓存图片。",
            confirmText = "清空",
            onDismiss = { confirm = false },
            onConfirm = {
                App.store.clearHistory()
                history = emptyList()
                // 清空之后没有东西可筛，搜索框一并收回去。
                searchExpanded = false
                query = ""
                confirm = false
            },
        )
    }
}

/** 筛选匹配作者名、本地备注与正文纯文本，支持设置同款拼音、首字母及多词匹配。 */
private fun filterHistoryItems(
    items: List<HistoryItem>,
    terms: List<String>,
): List<HistoryItem> {
    if (terms.isEmpty()) return items
    return items.mapNotNull { item ->
        val score = item.matchScore(terms)
        if (score > 0) item to score else null
    }.sortedByDescending { it.second }.map { it.first }
}

private fun HistoryItem.matchScore(terms: List<String>): Int {
    val snap = snapshot
    val author = snap?.user
    val authorName = author?.name?.takeIf { it.isNotBlank() } ?: user
    val displayAuthor = UserRemarks.displayName(author?.id, authorName).ifBlank { user }
    val bodyPlain = snap?.plainText?.takeIf { it.isNotBlank() } ?: text
    val remark = author?.id?.let { UserRemarks[it] }.orEmpty()
    val extraKeywords = listOf(user, author?.name.orEmpty(), remark)
        .filter { it.isNotBlank() && it != displayAuthor }
        .distinct()
        .joinToString(" ")
    return SearchTextMatcher.scoreItem(
        title = displayAuthor,
        terms = terms,
        summary = bodyPlain,
        keywords = extraKeywords,
    )
}

/** 一条历史记录的正文与已保存的配图缩略图。 */
@Composable
private fun HistoryRowBody(
    item: HistoryItem,
    modifier: Modifier = Modifier,
    highlightTerms: List<String> = emptyList(),
) {
    val scheme = COUITheme.colorScheme
    val resolvedSnapshot = remember(item) {
        resolveHistoryStatus(item, App.store.historyImagesDir(), maxLocalResolveCount = 4)
    }
    val author = resolvedSnapshot?.user
    val displayAuthor = UserRemarks.displayName(author?.id, author?.name?.ifBlank { item.user } ?: item.user)
        .ifBlank { "未知用户" }
    val isDeleted = item.deleted || App.repo.isDeleted(item.id) || (item.mid.isNotBlank() && App.repo.isDeleted(item.mid))
    val displayHtml = resolvedSnapshot?.textHtml?.takeIf { it.isNotBlank() } ?: item.html
    val displayPlain = resolvedSnapshot?.plainText?.takeIf { it.isNotBlank() } ?: item.text
    val pics = resolvedSnapshot?.pics.orEmpty()
    val authorHighlighted = remember(displayAuthor, highlightTerms, scheme.primary) {
        if (highlightTerms.isEmpty()) {
            AnnotatedString(displayAuthor)
        } else {
            SearchTextMatcher.highlightText(displayAuthor, highlightTerms, scheme.primary)
        }
    }
    val bodyHighlightRanges = remember(displayPlain, highlightTerms) {
        if (highlightTerms.isEmpty() || displayPlain.isBlank()) {
            emptyList()
        } else {
            SearchTextMatcher.findHighlightRanges(displayPlain, highlightTerms)
        }
    }

    Column(modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!author?.avatar.isNullOrBlank()) {
                    Avatar(author?.avatar, 22.dp)
                    Spacer(Modifier.width(7.dp))
                }
                Text(
                    text = authorHighlighted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurfaceSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isDeleted) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "已删除",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.error,
                        modifier = Modifier
                            .testTag("history_deleted_badge_${item.id}")
                            .clip(RoundedCornerShape(6.dp))
                            .background(scheme.error.copy(alpha = 0.14f))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = formatStamp(item.time),
                fontSize = 11.sp,
                color = scheme.onSurfaceSecondary,
            )
        }
        Spacer(Modifier.height(6.dp))
        if (displayHtml.isNotBlank() && bodyHighlightRanges.isEmpty()) {
            WeiboRichText(
                html = displayHtml,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                maxLines = 3,
                selectable = false,
            )
        } else {
            val shownPlain = displayPlain.ifBlank { "（无正文）" }
            val bodyText = remember(shownPlain, bodyHighlightRanges, scheme.primary) {
                SearchTextMatcher.highlightRanges(shownPlain, bodyHighlightRanges, scheme.primary)
            }
            Text(
                text = bodyText,
                fontSize = 14.sp,
                lineHeight = 19.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (pics.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            val previewLimit = 4
            val shownPics = pics.take(previewLimit)
            val overflow = (pics.size - previewLimit).coerceAtLeast(0)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                shownPics.forEachIndexed { idx, pic ->
                    val model = pic.thumb.ifBlank { pic.large }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(scheme.surfaceContainerHigh),
                    ) {
                        AsyncImage(
                            model = model,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (overflow > 0 && idx == shownPics.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.52f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "+$overflow",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun isCurrentAccount(
    account: Account,
    currentUid: String?,
    currentCookie: String?,
    guest: Boolean,
): Boolean {
    if (guest) return false
    if (!currentUid.isNullOrBlank()) return account.uid == currentUid
    return !currentCookie.isNullOrBlank() && account.cookie == currentCookie
}

@OptIn(ExperimentalCOUIApi::class)
@Composable
fun AccountsScreen(nav: NavState) {
    var accounts by remember { mutableStateOf(App.store.accounts()) }
    var currentUid by remember { mutableStateOf(App.repo.takeUnless { it.guest }?.session?.uid) }
    var currentCookie by remember { mutableStateOf(if (App.repo.guest) null else App.repo.cookie()) }
    var pendingDelete by remember { mutableStateOf<Account?>(null) }
    // 同一时间只展开一行，和通知栏一样：拉开新的一行，上一行自己收回去。
    var openUid by remember { mutableStateOf<String?>(null) }
    var renewing by remember { mutableStateOf(false) }
    val screenScope = rememberCoroutineScope()
    val swipeStyle = coboCardSwipeRevealStyle()

    Scaffold(
        containerColor = pageSurfaceColor(),
        topBar = {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                val renewAction: () -> Unit = {
                    val active = App.repo.session
                    val hasGsid = active?.loginType == com.cobo.app.data.LOGIN_TYPE_CLIENT &&
                        active.gsid.isNotBlank()
                    if (hasGsid) {
                        renewing = true
                        App.toast("正在刷新…")
                        screenScope.launch {
                            try {
                                val err = App.repo.refreshClientSessionNow()
                                if (err == null) {
                                    accounts = App.store.accounts()
                                    currentUid = App.repo.takeUnless { it.guest }?.session?.uid
                                    currentCookie = if (App.repo.guest) null else App.repo.cookie()
                                }
                                App.toast(err?.let { "刷新失败：$it" } ?: "已刷新")
                            } finally {
                                renewing = false
                            }
                        }
                    } else {
                        val currentName = accounts.firstOrNull { it.uid == active?.uid }?.name
                        nav.push(Route.SmsLogin(addAccount = true, relogin = currentName))
                    }
                }
                PublishVerticalRailTopButtons(
                    ownerKey = "accounts",
                    topButtons = listOf(
                        backRailButton { nav.pop() },
                        VerticalRailButton(
                            icon = COUIIcons.Refresh,
                            contentDescription = "刷新账号状态",
                            enabled = !renewing,
                            slotKey = "refresh",
                            onClick = renewAction,
                        ),
                        VerticalRailButton(
                            icon = COUIIcons.Add,
                            contentDescription = "添加账号",
                            slotKey = "add",
                            onClick = { nav.push(Route.SmsLogin(addAccount = true)) },
                        ),
                    ),
                )
                SmallTopAppBar(
                    color = pageContainerColor(),
                    title = "账号管理",
                    navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                    actions = {
                        if (!railActive) {
                            HighlightedIconButton(
                                onClick = renewAction,
                                enabled = !renewing,
                                modifier = Modifier.couiTopAppBarActionItem().testTag("accounts_renew"),
                            ) {
                                Icon(COUIIcons.Refresh, "刷新账号状态", Modifier.size(24.dp))
                            }
                            HighlightedIconButton(
                                onClick = { nav.push(Route.SmsLogin(addAccount = true)) },
                                modifier = Modifier.couiTopAppBarActionItem(),
                            ) {
                                Icon(COUIIcons.Add, "添加账号", Modifier.size(24.dp))
                            }
                        }
                    },
                )
            }
        },
    ) { padding ->
        val listState = rememberLazyListState()
        BindScrollToTop(listState)
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().scrollEndHaptic().padding(padding),
            contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp + navBottomPadding()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (accounts.isEmpty()) {
                item { EmptyState("还没有保存的账号") }
            } else {
                item {
                    Text(
                        "左滑账号可重新登录或删除",
                        fontSize = 12.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
            itemsIndexed(accounts, key = { _, account -> account.uid }) { index, account ->
                val current = isCurrentAccount(account, currentUid, currentCookie, App.repo.guest)
                val name = account.name.ifBlank { "微博账号" }
                val swipe = rememberSwipeRevealState()
                val scope = rememberCoroutineScope()
                LaunchedEffect(swipe.isRevealed) {
                    if (swipe.isRevealed) openUid = account.uid
                }
                LaunchedEffect(openUid) {
                    if (openUid != account.uid && swipe.isRevealed) swipe.close()
                }
                SwipeRevealBox(
                    actions = listOf(
                        SwipeRevealAction(
                            icon = COUIIcons.Refresh,
                            description = "重新登录",
                            onClick = {
                                openUid = null
                                nav.push(Route.SmsLogin(addAccount = true, relogin = name))
                            },
                        ),
                        SwipeRevealAction(
                            description = "删除账号",
                            onClick = { pendingDelete = account },
                        ),
                    ),
                    modifier = Modifier
                        .animateItem(fadeInSpec = null, placementSpec = HistoryPlacementSpec, fadeOutSpec = null)
                        .testTag("account_row_$index"),
                    state = swipe,
                    style = swipeStyle,
                    dismissOnFullSwipe = true,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (swipe.isRevealed) {
                                    scope.launch { swipe.close() }
                                } else {
                                    App.repo.switchAccount(account)
                                    currentUid = account.uid
                                    currentCookie = account.cookie
                                    nav.reset(Route.Main)
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(account.avatar, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                if (current) {
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "当前",
                                        fontSize = 10.sp,
                                        color = COUITheme.colorScheme.onPrimary,
                                        modifier = Modifier
                                            .background(COUITheme.colorScheme.primary, CircleShape)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                "UID ${account.uid}",
                                fontSize = 11.sp,
                                color = COUITheme.colorScheme.onSurfaceSecondary,
                            )
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { account ->
        ConfirmDialog(
            title = "移除账号",
            message = "只删除本地保存的登录信息，不会影响微博账号本身。",
            confirmText = "移除",
            onDismiss = {
                pendingDelete = null
                openUid = null
            },
            onConfirm = {
                App.store.removeAccount(account.uid)
                accounts = App.store.accounts()
                pendingDelete = null
            },
        )
    }
}
