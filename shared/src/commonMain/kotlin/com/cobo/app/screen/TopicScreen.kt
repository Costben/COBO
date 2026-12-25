package com.cobo.app.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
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
import com.cobo.app.data.AnywhereButtonTarget
import com.cobo.app.data.AnywhereContext
import com.cobo.app.data.AnywhereEngine
import com.cobo.app.data.ApiException
import com.cobo.app.data.FollowedSuperTopic
import com.cobo.app.data.FollowedSuperTopicPage
import com.cobo.app.data.SuperTopicCheckInResult
import com.cobo.app.data.TopicItem
import com.cobo.app.data.checkInSuperTopic
import com.cobo.app.data.followedSuperTopicsPage
import com.cobo.app.data.followedSuperTopicsWebUrl
import com.cobo.app.data.isIronFanCandidate
import com.cobo.app.data.prioritizeAndFilterCheckInTargets
import com.cobo.app.data.requestSuperTopicRiskVerify
import com.cobo.app.data.superTopicId
import com.cobo.app.platform.PlatformPrefs
import com.cobo.app.platform.urlEncode
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.LocalActiveFeedWallpaper
import com.cobo.app.ui.MeIconTint
import com.cobo.app.ui.MeIcons
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.CoboRefreshSpinner
import com.cobo.app.ui.components.SectionTitle
import com.cobo.app.ui.components.inputCapsuleGlass
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.isDarkTheme
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberTopBarOverscrollTracker
import com.cobo.app.ui.resolveWeiboLink
import com.cobo.app.ui.topBarOverscroll
import com.cobo.app.ui.wallpaperCardColors
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.CapsuleOutlineShape
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.cardListPositionOf
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.basic.Close
import io.github.suqi8.coui.kmp.icon.extended.Forward
import io.github.suqi8.coui.kmp.icon.extended.GridView
import io.github.suqi8.coui.kmp.icon.extended.ListView
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.LocalContentColor
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SuperTopicSearchStore(
    private val loader: suspend (String) -> List<TopicItem> = { App.repo.searchSuperTopics(it) },
) {
    var results by mutableStateOf(emptyList<TopicItem>())
        private set
    var loading by mutableStateOf(false)
        private set
    var completed by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var loginRequired by mutableStateOf(false)
        private set
    private var generation = 0

    fun reset() {
        generation++
        results = emptyList()
        loading = false
        completed = false
        error = null
        loginRequired = false
    }

    suspend fun search(query: String): TopicItem? {
        reset()
        val name = query.trim().trim('#').trim()
        if (name.isBlank()) return null
        val request = generation
        loading = true
        try {
            val found = loader(name)
            if (request != generation) return null
            results = found
            completed = true
            val exact = found.filter { normalizedTopicName(it.title) == normalizedTopicName(name) }
            return exact.singleOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (request == generation) {
                loginRequired = e is ApiException && (e.errno == "-100" || e.errno == "432")
                error = if (loginRequired) "请先登录，再搜索超话" else "超话搜索失败，请重试或使用网页搜索"
            }
        } finally {
            if (request == generation) loading = false
        }
        return null
    }
}

private fun normalizedTopicName(name: String): String =
    name.trim().trim('#').trim().removeSuffix("[超话]").removeSuffix("超话").trim().lowercase()

enum class TopicCheckInItemStatus {
    CheckedIn,
    AlreadyCheckedIn,
    Failed,
    RequiresVerify,
}

data class TopicCheckInItemState(
    val status: TopicCheckInItemStatus,
    val message: String,
)

data class BatchCheckInSummary(
    val totalTargets: Int,
    val completed: Int,
    val newlyCheckedIn: Int,
    val alreadyCheckedIn: Int,
    val failed: Int,
    val stoppedReason: String? = null,
    val requiresVerify: Boolean = false,
    val authExpired: Boolean = false,
    val verifyUrl: String? = null,
    val verifyTopicId: String? = null,
)

class FollowedSuperTopicsStore(
    private val checkInTopic: suspend (String) -> SuperTopicCheckInResult = { id -> App.repo.checkInSuperTopic(id) },
    private val checkInDelayMs: Long = 900L,
    private val loader: suspend (Int) -> FollowedSuperTopicPage = { page -> App.repo.followedSuperTopicsPage(page) },
) {
    var items by mutableStateOf<List<FollowedSuperTopic>>(emptyList())
        private set
    var hasLoaded by mutableStateOf(false)
        private set
    var loading by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var hasMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var loadMoreError by mutableStateOf<String?>(null)
        private set
    var loginRequired by mutableStateOf(false)
        private set
    var checkingIn by mutableStateOf(false)
        private set
    var onlyIronFan by mutableStateOf(false)
        private set
    var currentCheckInName by mutableStateOf<String?>(null)
        private set
    var checkInProgressDone by mutableIntStateOf(0)
        private set
    var checkInProgressTotal by mutableIntStateOf(0)
        private set
    val checkInStates = mutableStateMapOf<String, TopicCheckInItemState>()
    var batchSummary by mutableStateOf<BatchCheckInSummary?>(null)
        private set

    private var nextPage = 1
    private var generation = 0
    private val seenIds = LinkedHashSet<String>()
    private var checkInStopRequested = false

    fun reset() {
        generation++
        items = emptyList()
        hasLoaded = false
        loading = false
        loadingMore = false
        hasMore = false
        error = null
        loadMoreError = null
        loginRequired = false
        checkingIn = false
        onlyIronFan = false
        currentCheckInName = null
        checkInProgressDone = 0
        checkInProgressTotal = 0
        checkInStates.clear()
        batchSummary = null
        nextPage = 1
        seenIds.clear()
        checkInStopRequested = false
    }

    fun setIronFanFilter(onlyIronFan: Boolean) {
        this.onlyIronFan = onlyIronFan
    }

    fun hasIronFanCandidates(): Boolean = items.any { it.isIronFanCandidate() }

    fun requestStopCheckIn() {
        if (checkingIn) checkInStopRequested = true
    }

    fun dismissBatchSummary() {
        if (!checkingIn) batchSummary = null
    }

    suspend fun checkInAll(checkedInOverrides: Map<String, String> = emptyMap()): BatchCheckInSummary? {
        if (checkingIn || loading) return null
        val requestGen = generation
        checkingIn = true
        checkInStopRequested = false
        batchSummary = null
        currentCheckInName = null
        checkInProgressDone = 0
        checkInProgressTotal = 0
        try {
            while (hasMore && !checkInStopRequested && requestGen == generation) {
                loadMore()
                if (loadMoreError != null) break
            }
            if (requestGen != generation) return null
            val targets = prioritizeAndFilterCheckInTargets(items, checkedInOverrides, onlyIronFan)
            if (targets.isEmpty()) {
                val summary = BatchCheckInSummary(
                    totalTargets = 0,
                    completed = 0,
                    newlyCheckedIn = 0,
                    alreadyCheckedIn = if (onlyIronFan && !hasIronFanCandidates()) 0 else items.size,
                    failed = 0,
                    stoppedReason = if (onlyIronFan && !hasIronFanCandidates()) "当前没有匹配到铁粉超话" else null,
                )
                batchSummary = summary
                return summary
            }

            checkInProgressTotal = targets.size
            var newlyCheckedIn = 0
            var alreadyCheckedIn = 0
            var failed = 0
            var completed = 0
            var stoppedReason: String? = null
            var requiresVerify = false
            var authExpired = false
            var verifyUrl: String? = null
            var verifyTopicId: String? = null
            var consecutiveVerifies = 0

            for ((index, topic) in targets.withIndex()) {
                if (checkInStopRequested || requestGen != generation) {
                    stoppedReason = "已停止批量签到"
                    break
                }
                currentCheckInName = topic.name
                val result = try {
                    checkInTopic(topic.id)
                } catch (c: CancellationException) {
                    throw c
                } catch (t: Throwable) {
                    SuperTopicCheckInResult.Failure(t.message ?: "签到失败")
                }
                if (requestGen != generation) return null
                completed++
                checkInProgressDone = completed
                when (result) {
                    is SuperTopicCheckInResult.Success -> {
                        consecutiveVerifies = 0
                        if (result.alreadyCheckedIn) {
                            alreadyCheckedIn++
                            checkInStates[topic.id] = TopicCheckInItemState(
                                TopicCheckInItemStatus.AlreadyCheckedIn,
                                result.message,
                            )
                        } else {
                            newlyCheckedIn++
                            checkInStates[topic.id] = TopicCheckInItemState(
                                TopicCheckInItemStatus.CheckedIn,
                                result.message,
                            )
                        }
                        items = items.map { existing ->
                            if (existing.id == topic.id) existing.copy(checkedInToday = true) else existing
                        }
                    }
                    is SuperTopicCheckInResult.Failure -> {
                        failed++
                        checkInStates[topic.id] = TopicCheckInItemState(
                            if (result.requiresVerify) TopicCheckInItemStatus.RequiresVerify else TopicCheckInItemStatus.Failed,
                            result.message,
                        )
                        if (result.authExpired) {
                            authExpired = true
                            stoppedReason = result.message
                            break
                        }
                        if (result.requiresVerify) {
                            requiresVerify = true
                            if (verifyTopicId == null || (verifyUrl.isNullOrBlank() && !result.verifyUrl.isNullOrBlank())) {
                                verifyTopicId = topic.id
                            }
                            if (verifyUrl.isNullOrBlank() && !result.verifyUrl.isNullOrBlank()) {
                                verifyUrl = result.verifyUrl
                            }
                            consecutiveVerifies++
                            if (stoppedReason == null) stoppedReason = result.message
                            if (consecutiveVerifies >= 2) {
                                stoppedReason = result.message
                                break
                            }
                        } else {
                            consecutiveVerifies = 0
                        }
                    }
                }
                if (index < targets.lastIndex && !checkInStopRequested && checkInDelayMs > 0L) {
                    delay(checkInDelayMs)
                }
            }
            val summary = BatchCheckInSummary(
                totalTargets = targets.size,
                completed = completed,
                newlyCheckedIn = newlyCheckedIn,
                alreadyCheckedIn = alreadyCheckedIn,
                failed = failed,
                stoppedReason = stoppedReason,
                requiresVerify = requiresVerify,
                authExpired = authExpired,
                verifyUrl = verifyUrl,
                verifyTopicId = verifyTopicId,
            )
            batchSummary = summary
            return summary
        } finally {
            if (requestGen == generation) {
                checkingIn = false
                currentCheckInName = null
                checkInStopRequested = false
            }
        }
    }

    suspend fun refresh() {
        if (loading) return
        val request = ++generation
        loading = true
        loadingMore = false
        error = null
        loadMoreError = null
        loginRequired = false
        try {
            val page = loader(1)
            if (request != generation) return
            seenIds.clear()
            val deduped = page.items.filter { seenIds.add(it.id) }
            items = deduped
            hasLoaded = true
            hasMore = page.hasMore
            nextPage = 2
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (request == generation) {
                loginRequired = e is ApiException && e.errno in AUTH_ERRNOS
                error = (e as? ApiException)?.message ?: "读取已关注超话失败，可查看官网名单"
            }
        } finally {
            if (request == generation) loading = false
        }
    }

    suspend fun loadMore() {
        if (loading || loadingMore || !hasMore || !hasLoaded) return
        val request = generation
        val targetPage = nextPage
        loadingMore = true
        loadMoreError = null
        try {
            val page = loader(targetPage)
            if (request != generation) return
            val fresh = page.items.filter { seenIds.add(it.id) }
            if (page.items.isNotEmpty() && fresh.isEmpty()) {
                loadMoreError = "已关注超话分页重复，请重试"
                return
            }
            items = items + fresh
            hasMore = page.hasMore
            nextPage = targetPage + 1
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (request == generation) {
                loadMoreError = (e as? ApiException)?.message ?: "加载更多失败，请重试"
            }
        } finally {
            if (request == generation) loadingMore = false
        }
    }

    private companion object {
        val AUTH_ERRNOS = setOf("-100", "401", "403", "432")
    }
}

@Composable
fun TopicScreen(nav: NavState, initial: String = "") {
    var query by remember { mutableStateOf(initial) }
    val store = remember { SuperTopicSearchStore() }
    val scope = rememberCoroutineScope()
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // 监听当前路由变化，确保从登录页返回后重新读取 App.repo.session。
    val currentRoute = nav.current
    val activeSession = App.repo.session?.takeUnless { App.repo.guest }
    val loggedIn = activeSession != null
    val sessionKey = if (loggedIn) {
        activeSession.uid.ifBlank { "cookie:${activeSession.cookie.hashCode()}" }
    } else {
        ""
    }
    val followedStore = remember(sessionKey) { FollowedSuperTopicsStore() }
    var officialList by remember(sessionKey) {
        mutableStateOf(followedSuperTopicsWebUrl(activeSession?.uid.orEmpty()))
    }
    val superTopicFollowVersion = App.repo.superTopicFollowVersion
    var seenFollowVersion by remember(sessionKey) { mutableStateOf(superTopicFollowVersion) }

    LaunchedEffect(sessionKey, query.isBlank(), currentRoute is Route.Topic, superTopicFollowVersion) {
        if (!loggedIn) return@LaunchedEffect
        App.repo.syncSuperTopicCheckInsForToday()
        if (!query.isBlank() || currentRoute !is Route.Topic) return@LaunchedEffect
        if (officialList == null) {
            officialList = runCatching { App.repo.ownUid() }.getOrNull()?.let(::followedSuperTopicsWebUrl)
        }
        val followChanged = seenFollowVersion != superTopicFollowVersion
        if (followChanged) {
            seenFollowVersion = superTopicFollowVersion
            followedStore.refresh()
        } else if (!followedStore.hasLoaded && !followedStore.loading && followedStore.error == null) {
            followedStore.refresh()
        }
    }

    fun openTopic(topic: TopicItem) {
        val id = topic.containerId ?: return
        val original = topic.scheme.takeIf { it != id && superTopicId(it) == id }
        val fallback = original?.let(::resolveWeiboLink) ?: "https://m.weibo.cn/p/index?containerid=$id"
        nav.push(Route.SuperTopic(id, fallback))
        AnywhereEngine.onButtonClick(
            AnywhereButtonTarget.EnterSuperTopic,
            AnywhereContext(superTopicId = id, superTopicTitle = topic.title, superTopicUrl = fallback),
        )
    }

    fun submit() {
        val name = query.trim()
        if (name.isBlank()) return
        keyboard?.hide()
        focusManager.clearFocus()
        val id = superTopicId(name)
        if (id != null) {
            openTopic(TopicItem(name, scheme = name, containerId = id))
            return
        }
        if (isDirectWeiboUrl(name)) {
            resolveWeiboLink(name)?.let { nav.push(Route.Web(it, "网页")) }
            return
        }
        searchJob?.cancel()
        searchJob = scope.launch {
            store.search(name)
        }
    }

    fun openWebSearch() {
        val name = query.trim()
        if (name.isBlank()) return
        keyboard?.hide()
        focusManager.clearFocus()
        val cid = "100103type=1&q=$name"
        val url = "https://m.weibo.cn/search?containerid=" + urlEncode(cid)
        nav.push(Route.Web(url, name))
    }

    val scheme = COUITheme.colorScheme
    val pageColor = pageContainerColor()
    val blurEffects = blurEffectsEnabled()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val topicPrefs = remember { runCatching { PlatformPrefs("topic_ui") }.getOrNull() }
    var gridMode by remember {
        mutableStateOf(runCatching { topicPrefs?.getBoolean("grid_mode", false) }.getOrNull() ?: false)
    }

    val trimmedQuery = query.trim()
    val recognizedId = remember(trimmedQuery) { superTopicId(trimmedQuery) }
    val isDirectUrl = remember(trimmedQuery, recognizedId) {
        recognizedId == null && isDirectWeiboUrl(trimmedQuery)
    }
    val localMatches = remember(trimmedQuery, followedStore.items, recognizedId, isDirectUrl) {
        if (trimmedQuery.isBlank() || recognizedId != null || isDirectUrl) {
            emptyList()
        } else {
            val key = trimmedQuery.trim('#').trim()
            if (key.isEmpty()) emptyList() else followedStore.items.filter { it.name.contains(key, ignoreCase = true) }
        }
    }
    val density = LocalDensity.current
    val stageShiftPx = remember(density) { with(density) { 10.dp.roundToPx() } }
    val contentStage = when {
        recognizedId != null || isDirectUrl -> TopicContentStage.DirectJump
        trimmedQuery.isNotBlank() -> when {
            store.loading -> TopicContentStage.SearchLoading
            store.error != null -> TopicContentStage.SearchError
            store.completed && store.results.isEmpty() -> TopicContentStage.SearchEmpty
            store.results.isNotEmpty() -> TopicContentStage.SearchResults
            else -> TopicContentStage.SearchTyping
        }
        !loggedIn -> TopicContentStage.FollowedGuest
        followedStore.loading && followedStore.items.isEmpty() -> TopicContentStage.FollowedLoading
        followedStore.error != null && followedStore.items.isEmpty() -> TopicContentStage.FollowedError
        !followedStore.hasLoaded -> TopicContentStage.FollowedLoading
        followedStore.items.isEmpty() -> TopicContentStage.FollowedEmpty
        else -> TopicContentStage.FollowedContent
    }
    val checkInOverrides = App.repo.superTopicCheckInOverrides
    val checkInVersion = App.repo.superTopicCheckInVersion
    val hasIronFan = followedStore.hasIronFanCandidates()
    val ironFanCount = remember(followedStore.items) {
        followedStore.items.count { it.isIronFanCandidate() }
    }
    val displayedItems = remember(followedStore.items, followedStore.onlyIronFan, hasIronFan) {
        if (followedStore.onlyIronFan && hasIronFan) {
            followedStore.items.filter { it.isIronFanCandidate() }
        } else {
            followedStore.items
        }
    }
    val pendingTargets = remember(
        displayedItems,
        checkInVersion,
        followedStore.checkInStates.size,
    ) {
        displayedItems.count { topic ->
            !topic.checkedInToday && topic.id !in checkInOverrides
        }
    }
    val signedCount = displayedItems.size - pendingTargets
    val allSigned = displayedItems.isNotEmpty() && pendingTargets == 0 && !followedStore.hasMore
    val showTopCheckInAction = loggedIn && query.isBlank() &&
        (followedStore.items.isNotEmpty() || followedStore.checkingIn)
    lateinit var runBatchCheckIn: (Boolean) -> Unit
    fun openBatchVerify(summary: BatchCheckInSummary): Boolean {
        if (!summary.requiresVerify) return false
        return requestSuperTopicRiskVerify(
            failure = SuperTopicCheckInResult.Failure(
                message = summary.stoppedReason ?: "需要安全验证后继续签到",
                requiresVerify = true,
                verifyUrl = summary.verifyUrl,
            ),
            superTopicId = summary.verifyTopicId,
            uid = App.repo.currentUidOrNull() ?: activeSession?.uid,
            onCompleted = {
                if (!followedStore.checkingIn && !followedStore.loading) {
                    runBatchCheckIn(false)
                }
            },
        )
    }
    runBatchCheckIn = { allowVerifyPrompt ->
        if (followedStore.checkingIn) {
            followedStore.requestStopCheckIn()
        } else if (!followedStore.loading) {
            scope.launch {
                App.repo.syncSuperTopicCheckInsForToday()
                val result = followedStore.checkInAll(App.repo.superTopicCheckInOverrides)
                if (result != null) {
                    val prompted = allowVerifyPrompt && openBatchVerify(result)
                    if (!prompted) {
                        val toast = when {
                            result.authExpired -> "登录态已失效，请重新登录"
                            result.requiresVerify && result.newlyCheckedIn > 0 ->
                                "新签 ${result.newlyCheckedIn} 个，部分超话需安全验证"
                            result.requiresVerify -> result.stoppedReason ?: "需要安全验证后继续签到"
                            result.totalTargets == 0 && result.alreadyCheckedIn > 0 -> "当前超话今天已全部签到"
                            result.newlyCheckedIn > 0 -> "一键签到完成：新签 ${result.newlyCheckedIn} 个"
                            result.failed > 0 -> "签到结束：成功 ${result.newlyCheckedIn} 个，失败 ${result.failed} 个"
                            else -> "已完成超话签到"
                        }
                        App.toast(toast)
                    }
                }
                if (allowVerifyPrompt) {
                    AnywhereEngine.onButtonClick(AnywhereButtonTarget.SuperTopicBatchCheckIn)
                }
            }
        }
    }
    fun triggerBatchCheckIn() = runBatchCheckIn(true)

    val wallpaperBackdrop = rememberLayerBackdrop()
    val hasWallpaper = LocalActiveFeedWallpaper.current != null
    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        if (blurEffects && hasWallpaper) {
            Box(Modifier.matchParentSize().layerBackdropIf(true, wallpaperBackdrop)) {
                WallpaperBackdropLayer()
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            // 外层正在向 backdrop 录制，列表内部必须隔离 LocalBackdrop 并禁用模糊采样，避免递归自采样导致 RenderThread 栈溢出。
            CompositionLocalProvider(LocalBackdrop provides null) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().scrollEndHaptic(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        top = glassBarContentTop(topBarHeight, 8.dp),
                        end = 12.dp,
                        bottom = 24.dp + navBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "search_hero") {
                        TopicSearchCapsuleBar(
                            query = query,
                            recognizedId = recognizedId,
                            isDirectUrl = isDirectUrl,
                            loading = store.loading,
                            backdrop = if (blurEffects && hasWallpaper) wallpaperBackdrop else null,
                            onQueryChange = {
                                query = it
                                searchJob?.cancel()
                                store.reset()
                            },
                            onSubmit = ::submit,
                        )
                    }

                    item(key = "topic_stage") {
                        AnimatedContent(
                            targetState = contentStage,
                            transitionSpec = {
                                (fadeIn(tween(220, easing = LinearOutSlowInEasing)) +
                                    slideInVertically(tween(240, easing = FastOutSlowInEasing)) { stageShiftPx }) togetherWith
                                    (fadeOut(tween(140, easing = LinearEasing)) +
                                        slideOutVertically(tween(140, easing = LinearEasing)) { -stageShiftPx / 2 }) using
                                    SizeTransform(clip = false)
                            },
                            label = "topic_stage_transition",
                        ) { stage ->
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                when (stage) {
                                    TopicContentStage.DirectJump -> {
                                        DirectTopicJumpCard(
                                            title = if (recognizedId != null) "打开识别到的超话" else "打开粘贴的微博链接",
                                            subtitle = recognizedId ?: trimmedQuery,
                                            onClick = ::submit,
                                        )
                                    }

                                    TopicContentStage.SearchTyping -> {
                                        if (localMatches.isNotEmpty()) {
                                            SectionTitle(
                                                text = "已关注中匹配 · ${localMatches.size}",
                                                topPadding = 10.dp,
                                            )
                                            TopicFollowedLayoutSwitcher(
                                                items = localMatches,
                                                gridMode = gridMode,
                                                listSummary = "已关注超话 · 点击直接进入",
                                                staggerKey = null,
                                                onOpen = { topic ->
                                                    openTopic(TopicItem(topic.name, containerId = topic.id))
                                                },
                                            )
                                        }
                                        TopicWebFallbackCard(
                                            title = "全网搜索 “$trimmedQuery”",
                                            subtitle = "点击查找全部微博超话",
                                            isWebSearch = false,
                                            onClick = ::submit,
                                        )
                                        TopicWebFallbackCard(
                                            title = "在微博网页中搜索",
                                            subtitle = "查看 “$trimmedQuery” 完整网页结果",
                                            isWebSearch = true,
                                            onClick = ::openWebSearch,
                                        )
                                    }

                                    TopicContentStage.SearchLoading -> {
                                        TopicSearchLoadingSection()
                                    }

                                    TopicContentStage.SearchError -> {
                                        TopicStateCard(
                                            title = store.error.orEmpty(),
                                            description = if (store.loginRequired) {
                                                "登录后可搜索全部超话，或先通过网页搜索查看。"
                                            } else {
                                                "请检查网络连接后重试，也可以直接转入微博网页搜索。"
                                            },
                                            isError = true,
                                            primaryLabel = if (store.loginRequired) "前往登录" else "重试",
                                            onPrimary = {
                                                if (store.loginRequired) nav.push(Route.SmsLogin()) else submit()
                                            },
                                            secondaryLabel = "网页搜索",
                                            onSecondary = ::openWebSearch,
                                        )
                                    }

                                    TopicContentStage.SearchEmpty -> {
                                        TopicStateCard(
                                            title = "未找到 “$trimmedQuery” 相关超话",
                                            description = "可以换个完整名称重试，或直接用微博网页搜索查找对应话题。",
                                            isError = false,
                                            primaryLabel = "使用网页搜索",
                                            onPrimary = ::openWebSearch,
                                        )
                                    }

                                    TopicContentStage.SearchResults -> {
                                        val list = store.results
                                        SectionTitle(
                                            text = "搜索候选 · ${list.size}",
                                            topPadding = 10.dp,
                                        )
                                        Card(
                                            modifier = Modifier.fillMaxWidth(),
                                            cornerRadius = CardDefaults.GroupCornerRadius,
                                            insideMargin = PaddingValues(0.dp),
                                            colors = wallpaperCardColors(),
                                            weight = CardDefaults.GroupWeight,
                                        ) {
                                            list.forEachIndexed { index, topic ->
                                                val description = listOf(topic.desc1, topic.desc2)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString(" · ")
                                                TopicStaggeredRow(
                                                    index = index,
                                                    key = list,
                                                ) {
                                                    ArrowPreference(
                                                        title = topic.title,
                                                        summary = description.ifBlank { null },
                                                        startAction = {
                                                            TopicSquircleAvatar(
                                                                picUrl = topic.pic,
                                                                title = topic.title,
                                                                size = 42.dp,
                                                            )
                                                            Spacer(Modifier.width(12.dp))
                                                        },
                                                        centerStartAction = true,
                                                        cardListPosition = cardListPositionOf(index, list.size),
                                                        onClick = { openTopic(topic) },
                                                    )
                                                }
                                            }
                                        }
                                        TopicStaggeredRow(
                                            index = list.size,
                                            key = list,
                                        ) {
                                            TopicWebFallbackCard(
                                                title = "没找到想要的超话？",
                                                subtitle = "在微博网页搜索 “$trimmedQuery”",
                                                isWebSearch = true,
                                                onClick = ::openWebSearch,
                                            )
                                        }
                                    }

                                    TopicContentStage.FollowedGuest -> {
                                        FollowedSuperTopicsHeaderRow(
                                            count = null,
                                            showRefresh = false,
                                            refreshing = false,
                                            onRefresh = {},
                                        )
                                        TopicStateCard(
                                            title = "登录后查看已关注超话",
                                            description = "未登录状态下仍可在上方直接搜索超话名称，或粘贴超话链接进入阅读。",
                                            isError = false,
                                            primaryLabel = "前往登录",
                                            onPrimary = { nav.push(Route.SmsLogin()) },
                                        )
                                    }

                                    TopicContentStage.FollowedLoading -> {
                                        FollowedSuperTopicsHeaderRow(
                                            count = null,
                                            showRefresh = loggedIn,
                                            refreshing = followedStore.loading,
                                            onRefresh = {},
                                        )
                                        TopicFollowedSkeletonSection(gridMode = gridMode)
                                    }

                                    TopicContentStage.FollowedError -> {
                                        FollowedSuperTopicsHeaderRow(
                                            count = null,
                                            showRefresh = loggedIn,
                                            refreshing = followedStore.loading,
                                            onRefresh = {
                                                if (!followedStore.loading) {
                                                    scope.launch { followedStore.refresh() }
                                                }
                                            },
                                        )
                                        TopicStateCard(
                                            title = "读取已关注超话失败",
                                            description = followedStore.error.orEmpty(),
                                            isError = true,
                                            primaryLabel = if (followedStore.loginRequired) "前往登录" else "重试加载",
                                            onPrimary = {
                                                if (followedStore.loginRequired) {
                                                    nav.push(Route.SmsLogin())
                                                } else {
                                                    scope.launch { followedStore.refresh() }
                                                }
                                            },
                                            secondaryLabel = if (officialList != null) "官网名单" else null,
                                            onSecondary = officialList?.let { url ->
                                                { nav.push(Route.Web(url, "我关注的超话")) }
                                            },
                                        )
                                    }

                                    TopicContentStage.FollowedEmpty -> {
                                        FollowedSuperTopicsHeaderRow(
                                            count = 0,
                                            showRefresh = loggedIn,
                                            refreshing = followedStore.loading,
                                            onRefresh = {
                                                if (!followedStore.loading) {
                                                    scope.launch { followedStore.refresh() }
                                                }
                                            },
                                        )
                                        TopicStateCard(
                                            title = "还没有关注超话",
                                            description = "在上方搜索并关注你感兴趣的超话后，会同步展示在这里。",
                                            isError = false,
                                        )
                                    }

                                    TopicContentStage.FollowedContent -> {
                                        val signedLabel = when {
                                            allSigned -> "今日已签"
                                            signedCount > 0 -> "今日已签 $signedCount"
                                            else -> null
                                        }
                                        FollowedSuperTopicsHeaderRow(
                                            count = displayedItems.size.takeIf { it > 0 },
                                            signedText = signedLabel,
                                            allSigned = allSigned,
                                            showRefresh = loggedIn,
                                            refreshing = followedStore.loading,
                                            checkingIn = followedStore.checkingIn,
                                            onRefresh = {
                                                if (!followedStore.loading && !followedStore.checkingIn) {
                                                    scope.launch { followedStore.refresh() }
                                                }
                                            },
                                        )
                                        if (hasIronFan) {
                                            TopicIronFanFilterRow(
                                                onlyIronFan = followedStore.onlyIronFan,
                                                totalCount = followedStore.items.size,
                                                ironFanCount = ironFanCount,
                                                enabled = !followedStore.checkingIn,
                                                onSelect = { followedStore.setIronFanFilter(it) },
                                            )
                                        }
                                        if (followedStore.checkingIn || followedStore.batchSummary != null) {
                                            TopicBatchCheckInCard(
                                                checkingIn = followedStore.checkingIn,
                                                currentName = followedStore.currentCheckInName,
                                                done = followedStore.checkInProgressDone,
                                                total = followedStore.checkInProgressTotal,
                                                summary = followedStore.batchSummary,
                                                onStop = { followedStore.requestStopCheckIn() },
                                                onRetry = { runBatchCheckIn(true) },
                                                onVerify = {
                                                    val summary = followedStore.batchSummary ?: return@TopicBatchCheckInCard
                                                    openBatchVerify(summary)
                                                },
                                                onLogin = { nav.push(Route.SmsLogin()) },
                                                onOpenOfficial = officialList?.let { url ->
                                                    { nav.push(Route.Web(url, "我关注的超话")) }
                                                },
                                                onDismiss = { followedStore.dismissBatchSummary() },
                                            )
                                        }
                                        if (followedStore.error != null) {
                                            Card(
                                                modifier = Modifier.fillMaxWidth(),
                                                cornerRadius = CardDefaults.GroupCornerRadius,
                                                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                                colors = wallpaperCardColors(),
                                                weight = CardDefaults.GroupWeight,
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    Text(
                                                        text = followedStore.error.orEmpty(),
                                                        fontSize = 12.sp,
                                                        color = scheme.onSurfaceSecondary,
                                                        modifier = Modifier.weight(1f),
                                                    )
                                                    TextButton(
                                                        text = "重试",
                                                        onClick = { scope.launch { followedStore.refresh() } },
                                                    )
                                                }
                                            }
                                        }

                                        TopicFollowedLayoutSwitcher(
                                            items = displayedItems,
                                            gridMode = gridMode,
                                            listSummary = null,
                                            staggerKey = Unit,
                                            checkInStates = followedStore.checkInStates,
                                            checkedInOverrides = checkInOverrides,
                                            onOpen = { topic ->
                                                openTopic(TopicItem(topic.name, containerId = topic.id))
                                            },
                                        )

                                        if (followedStore.hasMore || followedStore.loadingMore || followedStore.loadMoreError != null) {
                                            LaunchedEffect(
                                                followedStore.items.size,
                                                followedStore.hasMore,
                                                followedStore.loadMoreError,
                                            ) {
                                                if (followedStore.hasMore && !followedStore.loadingMore && followedStore.loadMoreError == null) {
                                                    followedStore.loadMore()
                                                }
                                            }
                                            when {
                                                followedStore.loadingMore -> Box(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    CoboRefreshSpinner(size = 20.dp)
                                                }
                                                followedStore.loadMoreError != null -> TopicStateCard(
                                                    title = followedStore.loadMoreError.orEmpty(),
                                                    description = "继续加载剩余已关注超话时出现异常。",
                                                    isError = true,
                                                    primaryLabel = "重试",
                                                    onPrimary = { scope.launch { followedStore.loadMore() } },
                                                )
                                                followedStore.hasMore -> Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.Center,
                                                ) {
                                                    TextButton(
                                                        text = "加载更多",
                                                        onClick = { scope.launch { followedStore.loadMore() } },
                                                    )
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = "已显示全部 ${followedStore.items.size} 个已关注超话",
                                                fontSize = 11.5.sp,
                                                color = scheme.onSurfaceSecondary.copy(alpha = 0.72f),
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 6.dp, bottom = 2.dp),
                                            )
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
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    val railActive = LocalVerticalRailActive.current
                    val topicBackAction: () -> Unit = {
                        searchJob?.cancel()
                        store.reset()
                        nav.pop()
                    }
                    PublishVerticalRailTopButtons(ownerKey = "topic", topButtons = listOf(backRailButton(onClick = topicBackAction)))
                    SmallTopAppBar(
                        title = "话题 / 超话",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = {
                            if (!railActive) BackIconButton(topicBackAction)
                        },
                        actions = {
                            HighlightedIconButton(
                                onClick = {
                                    val next = !gridMode
                                    gridMode = next
                                    runCatching { topicPrefs?.edit()?.putBoolean("grid_mode", next)?.apply() }
                                },
                                modifier = Modifier.couiTopAppBarActionItem().testTag("topic_view_toggle"),
                            ) {
                                AnimatedContent(
                                    targetState = gridMode,
                                    transitionSpec = {
                                        (fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.78f)) togetherWith
                                            (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.78f))
                                    },
                                    label = "topic_view_icon_swap",
                                ) { isGrid ->
                                    Icon(
                                        imageVector = if (isGrid) COUIIcons.ListView else COUIIcons.GridView,
                                        contentDescription = if (isGrid) "切换为列表视图" else "切换为九宫格视图",
                                        modifier = Modifier.size(22.dp),
                                        tint = if (isGrid) scheme.primary else LocalContentColor.current,
                                    )
                                }
                            }
                            officialList?.let { url ->
                                HighlightedIconButton(
                                    onClick = { nav.push(Route.Web(url, "我关注的超话")) },
                                    modifier = Modifier.couiTopAppBarActionItem().testTag("topic_official_list"),
                                ) {
                                    Icon(CoboIcons.Globe, "查看官网关注列表", Modifier.size(22.dp))
                                }
                            }
                            if (showTopCheckInAction) {
                                HighlightedIconButton(
                                    onClick = ::triggerBatchCheckIn,
                                    modifier = Modifier.couiTopAppBarActionItem().testTag("topic_batch_checkin"),
                                ) {
                                    if (followedStore.checkingIn) {
                                        CoboRefreshSpinner(size = 18.dp, strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            imageVector = CoboIcons.CheckIn,
                                            contentDescription = if (allSigned) "今日已全部签到" else "超话一键签到",
                                            modifier = Modifier.size(22.dp),
                                            tint = if (allSigned) scheme.primary else LocalContentColor.current,
                                        )
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

private enum class TopicContentStage {
    DirectJump,
    SearchLoading,
    SearchError,
    SearchEmpty,
    SearchResults,
    SearchTyping,
    FollowedGuest,
    FollowedLoading,
    FollowedError,
    FollowedEmpty,
    FollowedContent,
}

private fun isDirectWeiboUrl(value: String): Boolean =
    value.startsWith("https://") ||
        value.startsWith("http://") ||
        value.startsWith("sinaweibo://") ||
        value.startsWith("intent://")

@Composable
private fun TopicSearchCapsuleBar(
    query: String,
    recognizedId: String?,
    isDirectUrl: Boolean,
    loading: Boolean,
    backdrop: Backdrop? = null,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val isDark = isDarkTheme()
    val squircleEnabled = isSquircleEnabled()
    val capsuleShape = remember(squircleEnabled) {
        CapsuleOutlineShape(cornerRadius = 21.dp, squircleEnabled = squircleEnabled)
    }
    val trimmed = query.trim()
    val canSubmit = trimmed.isNotBlank() && !loading
    val isDirect = recognizedId != null || isDirectUrl
    val submitAlpha by animateFloatAsState(
        targetValue = if (canSubmit) 1f else 0.38f,
        animationSpec = tween(180),
        label = "topic_search_submit_alpha",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .inputCapsuleGlass(
                backdrop = backdrop,
                isDark = isDark,
                cornerRadius = 21.dp,
            )
            .clip(capsuleShape)
            .padding(start = 14.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnimatedContent(
            targetState = isDirect,
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
            label = "topic_search_leading_icon",
        ) { direct ->
            Icon(
                imageVector = if (direct) CoboIcons.SuperTopic else COUIIcons.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = if (direct) scheme.primary else scheme.onSurfaceSecondary,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "搜索超话、粘贴链接或 ID",
                    fontSize = 14.5.sp,
                    color = scheme.onSurfaceSecondary.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = scheme.onSurface,
                    fontSize = 14.5.sp,
                ),
                cursorBrush = SolidColor(scheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { if (canSubmit) onSubmit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("topic_search_input"),
            )
        }
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(tween(160)) + scaleIn(tween(180), initialScale = 0.78f) + expandHorizontally(tween(180)),
            exit = fadeOut(tween(120)) + scaleOut(tween(140), targetScale = 0.78f) + shrinkHorizontally(tween(140)),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(2.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { onQueryChange("") }
                        .testTag("topic_search_clear"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = COUIIcons.Basic.Close,
                        contentDescription = "清空",
                        modifier = Modifier.size(16.dp),
                        tint = scheme.onSurfaceSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .then(if (canSubmit) Modifier.clickable(onClick = onSubmit) else Modifier)
                        .testTag("topic_search_submit"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = COUIIcons.Search,
                        contentDescription = if (isDirect) "直达超话" else "搜索",
                        modifier = Modifier.size(19.dp),
                        tint = scheme.primary.copy(alpha = submitAlpha),
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberTopicShimmerBrush(): Brush {
    val scheme = COUITheme.colorScheme
    val dark = isDarkTheme()
    val transition = rememberInfiniteTransition(label = "topic_skeleton_shimmer")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "topic_shimmer_progress",
    )
    val base = scheme.onSurface.copy(alpha = if (dark) 0.08f else 0.065f)
    val highlight = scheme.onSurface.copy(alpha = if (dark) 0.165f else 0.025f)
    val startX = -320f + progress * 1440f
    return Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = Offset(startX, 0f),
        end = Offset(startX + 420f, 160f),
    )
}

private val TopicSearchSkeletonWidths = listOf<Pair<Float, Float?>>(
    0.38f to 0.64f,
    0.46f to 0.52f,
    0.32f to 0.70f,
    0.42f to 0.58f,
)

private val TopicFollowedSkeletonWidths = listOf<Pair<Float, Float?>>(
    0.34f to null,
    0.48f to null,
    0.28f to null,
    0.42f to null,
    0.36f to null,
)

@Composable
private fun TopicSearchLoadingSection() {
    val scheme = COUITheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, top = 10.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "正在搜索超话",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurfaceSecondary,
            )
            CoboRefreshSpinner(size = 16.dp, strokeWidth = 1.6.dp, color = scheme.primary)
        }
        TopicSkeletonListCard(
            rows = TopicSearchSkeletonWidths,
            avatarSize = 42.dp,
        )
    }
}

@Composable
private fun TopicFollowedSkeletonSection(gridMode: Boolean) {
    AnimatedContent(
        targetState = gridMode,
        transitionSpec = {
            (fadeIn(tween(200)) + scaleIn(tween(200), initialScale = 0.96f)) togetherWith
                (fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.96f)) using
                SizeTransform(clip = false)
        },
        label = "topic_followed_skeleton_layout",
    ) { isGrid ->
        if (isGrid) {
            TopicSkeletonGrid()
        } else {
            TopicSkeletonListCard(
                rows = TopicFollowedSkeletonWidths,
                avatarSize = 40.dp,
            )
        }
    }
}

@Composable
private fun TopicSkeletonListCard(
    rows: List<Pair<Float, Float?>>,
    avatarSize: Dp,
) {
    val scheme = COUITheme.colorScheme
    val squircleEnabled = isSquircleEnabled()
    val avatarShape = remember(squircleEnabled) { SquircleShape(11.dp, squircleEnabled = squircleEnabled) }
    val shimmerBrush = rememberTopicShimmerBrush()
    val dividerStart = 16.dp + avatarSize + 12.dp

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = CardDefaults.GroupCornerRadius,
        insideMargin = PaddingValues(0.dp),
        colors = wallpaperCardColors(),
        weight = CardDefaults.GroupWeight,
    ) {
        rows.forEachIndexed { index, (titleFraction, subFraction) ->
            if (index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = dividerStart, end = 16.dp),
                    thickness = 0.5.dp,
                    color = scheme.dividerLine,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(avatarSize)
                        .clip(avatarShape)
                        .background(shimmerBrush),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(titleFraction)
                            .height(13.dp)
                            .clip(CircleShape)
                            .background(shimmerBrush),
                    )
                    if (subFraction != null) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(subFraction)
                                .height(10.dp)
                                .clip(CircleShape)
                                .background(shimmerBrush),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicSkeletonGrid(count: Int = 6) {
    val squircleEnabled = isSquircleEnabled()
    val avatarShape = remember(squircleEnabled) { SquircleShape(13.dp, squircleEnabled = squircleEnabled) }
    val shimmerBrush = rememberTopicShimmerBrush()
    val rows = remember(count) { (0 until count).toList().chunked(3) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEach { rowIndices ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowIndices.forEach {
                    Card(
                        modifier = Modifier.weight(1f),
                        cornerRadius = 18.dp,
                        insideMargin = PaddingValues(horizontal = 8.dp, vertical = 14.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(avatarShape)
                                    .background(shimmerBrush),
                            )
                            Spacer(Modifier.height(9.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.64f)
                                    .height(12.dp)
                                    .clip(CircleShape)
                                    .background(shimmerBrush),
                            )
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.42f)
                                    .height(10.dp)
                                    .clip(CircleShape)
                                    .background(shimmerBrush),
                            )
                        }
                    }
                }
                repeat(3 - rowIndices.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TopicStaggeredRow(
    index: Int,
    key: Any,
    delayPerItemMs: Int = 38,
    content: @Composable () -> Unit,
) {
    val progress = remember(key, index) { Animatable(0f) }
    val density = LocalDensity.current
    val slidePx = remember(density) { with(density) { 8.dp.toPx() } }
    LaunchedEffect(key, index) {
        val delayMs = index.coerceAtMost(6) * delayPerItemMs
        if (delayMs > 0) delay(delayMs.toLong())
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
        )
    }
    Box(
        modifier = Modifier.graphicsLayer {
            val p = progress.value
            alpha = p
            translationY = (1f - p) * slidePx
        },
    ) {
        content()
    }
}

@Composable
private fun TopicFollowedLayoutSwitcher(
    items: List<FollowedSuperTopic>,
    gridMode: Boolean,
    listSummary: String?,
    staggerKey: Any?,
    checkInStates: Map<String, TopicCheckInItemState> = emptyMap(),
    checkedInOverrides: Map<String, String> = emptyMap(),
    onOpen: (FollowedSuperTopic) -> Unit,
) {
    AnimatedContent(
        targetState = gridMode,
        transitionSpec = {
            (fadeIn(tween(220, easing = LinearOutSlowInEasing)) +
                scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = 0.96f)) togetherWith
                (fadeOut(tween(150, easing = LinearEasing)) +
                    scaleOut(tween(150, easing = LinearEasing), targetScale = 0.96f)) using
                SizeTransform(clip = false)
        },
        label = "topic_followed_layout_mode",
    ) { isGrid ->
        if (isGrid) {
            val rows = items.chunked(3)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rows.forEachIndexed { rowIndex, rowItems ->
                    val tile = @Composable {
                        FollowedSuperTopicGridRow(
                            rowItems = rowItems,
                            checkInStates = checkInStates,
                            checkedInOverrides = checkedInOverrides,
                            onOpen = onOpen,
                        )
                    }
                    if (staggerKey != null) {
                        TopicStaggeredRow(
                            index = rowIndex,
                            key = staggerKey,
                            delayPerItemMs = 30,
                            content = tile,
                        )
                    } else {
                        tile()
                    }
                }
            }
        } else {
            FollowedSuperTopicListCard(
                list = items,
                summary = listSummary,
                staggerKey = staggerKey,
                checkInStates = checkInStates,
                checkedInOverrides = checkedInOverrides,
                onOpen = onOpen,
            )
        }
    }
}

@Composable
private fun FollowedSuperTopicsHeaderRow(
    count: Int?,
    signedText: String? = null,
    allSigned: Boolean = false,
    showRefresh: Boolean,
    refreshing: Boolean,
    checkingIn: Boolean = false,
    onRefresh: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 4.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Text(
                text = "已关注超话",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurfaceSecondary,
            )
            if (count != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(scheme.onSurface.copy(alpha = if (isDarkTheme()) 0.10f else 0.06f))
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = count.toString(),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurfaceSecondary,
                    )
                }
            }
            if (!signedText.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (allSigned) {
                                scheme.primary.copy(alpha = 0.12f)
                            } else {
                                scheme.onSurface.copy(alpha = if (isDarkTheme()) 0.08f else 0.05f)
                            },
                        )
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                        .testTag("topic_signed_summary"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = signedText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (allSigned) scheme.primary else scheme.onSurfaceSecondary,
                    )
                }
            }
        }
        if (showRefresh) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(enabled = !refreshing && !checkingIn, onClick = onRefresh)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .testTag("topic_refresh"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (refreshing) {
                    CoboRefreshSpinner(size = 14.dp, strokeWidth = 1.6.dp)
                } else {
                    Icon(
                        imageVector = COUIIcons.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = scheme.onSurfaceSecondary,
                    )
                }
                Text(
                    text = if (refreshing) "刷新中" else "刷新",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurfaceSecondary,
                )
            }
        }
    }
}

@Composable
private fun TopicIronFanFilterRow(
    onlyIronFan: Boolean,
    totalCount: Int,
    ironFanCount: Int,
    enabled: Boolean,
    onSelect: (Boolean) -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val dark = isDarkTheme()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tabs = listOf(
            false to "全部超话 $totalCount",
            true to "铁粉超话 $ironFanCount",
        )
        tabs.forEach { (selectedValue, label) ->
            val selected = onlyIronFan == selectedValue
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (selected) {
                            scheme.primary.copy(alpha = 0.14f)
                        } else {
                            scheme.onSurface.copy(alpha = if (dark) 0.08f else 0.05f)
                        },
                    )
                    .clickable(enabled = enabled) { onSelect(selectedValue) }
                    .padding(horizontal = 12.dp, vertical = 5.dp)
                    .testTag(if (selectedValue) "topic_filter_iron_fan" else "topic_filter_all"),
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) scheme.primary else scheme.onSurfaceSecondary,
                )
            }
        }
    }
}

@Composable
private fun TopicBatchCheckInCard(
    checkingIn: Boolean,
    currentName: String?,
    done: Int,
    total: Int,
    summary: BatchCheckInSummary?,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onVerify: (() -> Unit)? = null,
    onLogin: () -> Unit,
    onOpenOfficial: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val dark = isDarkTheme()
    Card(
        modifier = Modifier.fillMaxWidth().testTag("topic_batch_checkin_card"),
        cornerRadius = CardDefaults.GroupCornerRadius,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        colors = wallpaperCardColors(),
        weight = CardDefaults.GroupWeight,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (checkingIn) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CoboRefreshSpinner(size = 16.dp, strokeWidth = 2.dp)
                        Text(
                            text = if (!currentName.isNullOrBlank()) "正在签到：$currentName" else "正在拉取全部已关注超话…",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (total > 0) {
                            Text(
                                text = "$done/$total",
                                fontSize = 12.sp,
                                color = scheme.onSurfaceSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(scheme.onSurface.copy(alpha = if (dark) 0.10f else 0.06f))
                                .clickable(onClick = onStop)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "停止",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurfaceSecondary,
                            )
                        }
                    }
                }
                if (total > 0) {
                    val progress = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(scheme.onSurface.copy(alpha = if (dark) 0.10f else 0.08f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(scheme.primary),
                        )
                    }
                }
            } else if (summary != null) {
                val headline = when {
                    summary.authExpired -> "签到中断：登录态已失效"
                    summary.requiresVerify && (summary.newlyCheckedIn > 0 || summary.alreadyCheckedIn > 0) -> "部分超话需要安全验证"
                    summary.requiresVerify -> "需要安全验证"
                    summary.totalTargets == 0 && summary.alreadyCheckedIn > 0 -> "今日超话已全部签到"
                    summary.totalTargets == 0 -> summary.stoppedReason ?: "没有需要签到的超话"
                    summary.stoppedReason != null -> summary.stoppedReason
                    else -> "一键签到完成"
                }
                val stats = buildList {
                    if (summary.newlyCheckedIn > 0) add("新签 ${summary.newlyCheckedIn} 个")
                    if (summary.alreadyCheckedIn > 0) add("已签 ${summary.alreadyCheckedIn} 个")
                    if (summary.failed > 0) add("失败 ${summary.failed} 个")
                }.joinToString(" · ")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = headline,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (summary.authExpired || summary.requiresVerify || summary.failed > 0) {
                                scheme.error
                            } else {
                                scheme.onSurface
                            },
                        )
                        val detail = listOfNotNull(
                            stats.takeIf { it.isNotBlank() },
                            summary.stoppedReason?.takeIf { it != headline },
                        ).joinToString(" · ")
                        if (detail.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = detail,
                                fontSize = 12.sp,
                                color = scheme.onSurfaceSecondary,
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val actionPill: Pair<String, () -> Unit>? = when {
                            summary.authExpired -> "重新登录" to onLogin
                            summary.requiresVerify -> null
                            summary.failed > 0 -> "重试" to onRetry
                            else -> null
                        }
                        if (actionPill != null) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(scheme.primary.copy(alpha = 0.12f))
                                    .clickable(onClick = actionPill.second)
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Text(
                                    text = actionPill.first,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.primary,
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(onClick = onDismiss)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "收起",
                                fontSize = 12.sp,
                                color = scheme.onSurfaceSecondary,
                            )
                        }
                    }
                }
                if (summary.requiresVerify && (onVerify != null || onOpenOfficial != null)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onOpenOfficial != null) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(scheme.onSurface.copy(alpha = if (dark) 0.10f else 0.06f))
                                    .clickable(onClick = onOpenOfficial)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("topic_batch_checkin_web"),
                            ) {
                                Text(
                                    text = "网页签到",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurfaceSecondary,
                                )
                            }
                        }
                        if (onVerify != null) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(scheme.primary.copy(alpha = 0.12f))
                                    .clickable(onClick = onVerify)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("topic_batch_checkin_verify"),
                            ) {
                                Text(
                                    text = "去验证",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = scheme.primary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatFollowedSuperTopicSummary(
    topic: FollowedSuperTopic,
    fallbackSummary: String?,
    itemState: TopicCheckInItemState?,
    overrideMsg: String?,
): String? {
    if (fallbackSummary != null) return fallbackSummary
    val parts = ArrayList<String>(3)
    if (topic.isIronFan) parts.add("铁粉")
    if (topic.levelText.isNotBlank()) parts.add(topic.levelText)
    when {
        itemState != null -> when (itemState.status) {
            TopicCheckInItemStatus.CheckedIn -> parts.add(itemState.message.ifBlank { "已签到" })
            TopicCheckInItemStatus.AlreadyCheckedIn -> parts.add("今日已签")
            TopicCheckInItemStatus.RequiresVerify -> parts.add("需网页验证")
            TopicCheckInItemStatus.Failed -> parts.add(itemState.message.ifBlank { "签到失败" })
        }
        topic.checkedInToday || !overrideMsg.isNullOrBlank() -> parts.add("今日已签")
    }
    return parts.joinToString(" · ").ifBlank { null }
}

@Composable
private fun FollowedSuperTopicListCard(
    list: List<FollowedSuperTopic>,
    summary: String?,
    staggerKey: Any? = null,
    checkInStates: Map<String, TopicCheckInItemState> = emptyMap(),
    checkedInOverrides: Map<String, String> = emptyMap(),
    onOpen: (FollowedSuperTopic) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = CardDefaults.GroupCornerRadius,
        insideMargin = PaddingValues(0.dp),
        colors = wallpaperCardColors(),
        weight = CardDefaults.GroupWeight,
    ) {
        list.forEachIndexed { index, topic ->
            val rowSummary = formatFollowedSuperTopicSummary(
                topic = topic,
                fallbackSummary = summary,
                itemState = checkInStates[topic.id],
                overrideMsg = checkedInOverrides[topic.id],
            )
            val row = @Composable {
                ArrowPreference(
                    title = topic.name,
                    summary = rowSummary,
                    modifier = Modifier.testTag("followed_supertopic_${topic.id}"),
                    startAction = {
                        TopicSquircleAvatar(
                            picUrl = topic.avatarUrl,
                            title = topic.name,
                            size = 40.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                    },
                    centerStartAction = true,
                    cardListPosition = cardListPositionOf(index, list.size),
                    onClick = { onOpen(topic) },
                )
            }
            if (staggerKey != null) {
                TopicStaggeredRow(
                    index = index,
                    key = staggerKey,
                    delayPerItemMs = 24,
                    content = row,
                )
            } else {
                row()
            }
        }
    }
}

@Composable
private fun FollowedSuperTopicGridRow(
    rowItems: List<FollowedSuperTopic>,
    checkInStates: Map<String, TopicCheckInItemState> = emptyMap(),
    checkedInOverrides: Map<String, String> = emptyMap(),
    onOpen: (FollowedSuperTopic) -> Unit,
) {
    val scheme = COUITheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rowItems.forEach { topic ->
            val itemState = checkInStates[topic.id]
            val signed = topic.checkedInToday ||
                topic.id in checkedInOverrides ||
                itemState?.status == TopicCheckInItemStatus.CheckedIn ||
                itemState?.status == TopicCheckInItemStatus.AlreadyCheckedIn
            val badgeText = when {
                itemState?.status == TopicCheckInItemStatus.RequiresVerify -> "需验证"
                itemState?.status == TopicCheckInItemStatus.Failed -> "失败"
                signed -> "已签到"
                topic.levelText.isNotBlank() -> topic.levelText
                else -> null
            }
            Card(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("followed_supertopic_${topic.id}"),
                cornerRadius = 18.dp,
                insideMargin = PaddingValues(horizontal = 8.dp, vertical = 14.dp),
                colors = wallpaperCardColors(),
                weight = CardDefaults.GroupWeight,
                onClick = { onOpen(topic) },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TopicSquircleAvatar(
                        picUrl = topic.avatarUrl,
                        title = topic.name,
                        size = 52.dp,
                    )
                    Spacer(Modifier.height(9.dp))
                    Text(
                        text = topic.name,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (badgeText != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = badgeText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = when {
                                itemState?.status == TopicCheckInItemStatus.Failed ||
                                    itemState?.status == TopicCheckInItemStatus.RequiresVerify -> scheme.error
                                signed -> scheme.primary
                                else -> scheme.onSurfaceSecondary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        repeat(3 - rowItems.size) {
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun DirectTopicJumpCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val squircleEnabled = isSquircleEnabled()
    val cardShape = remember(squircleEnabled) {
        SquircleShape(CardDefaults.GroupCornerRadius, squircleEnabled = squircleEnabled)
    }
    val iconShape = remember(squircleEnabled) {
        SquircleShape(11.dp, squircleEnabled = squircleEnabled)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(scheme.primary.copy(alpha = 0.10f))
            .border(1.dp, scheme.primary.copy(alpha = 0.28f), cardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(iconShape)
                .background(scheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = CoboIcons.SuperTopic,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = scheme.onPrimary,
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = scheme.onSurfaceSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = COUIIcons.Forward,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = scheme.primary,
        )
    }
}

@Composable
private fun TopicWebFallbackCard(
    title: String,
    subtitle: String,
    isWebSearch: Boolean,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = CardDefaults.GroupCornerRadius,
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        colors = wallpaperCardColors(),
        weight = CardDefaults.GroupWeight,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (isWebSearch) CoboIcons.Globe else COUIIcons.Search,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = scheme.primary,
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = scheme.onSurfaceSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = COUIIcons.Forward,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = scheme.onSurfaceSecondary.copy(alpha = 0.55f),
            )
        }
    }
}

@Composable
private fun TopicStateCard(
    title: String,
    description: String,
    isError: Boolean,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    val scheme = COUITheme.colorScheme
    val dark = isDarkTheme()
    val squircleEnabled = isSquircleEnabled()
    val emblemShape = remember(squircleEnabled) {
        SquircleShape(16.dp, squircleEnabled = squircleEnabled)
    }
    val emblemTint = if (isError) {
        MeIconTint.Red.resolve(dark)
    } else {
        MeIconTint.Yellow.resolve(dark)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = CardDefaults.GroupCornerRadius,
        insideMargin = PaddingValues(horizontal = 20.dp, vertical = 26.dp),
        colors = wallpaperCardColors(),
        weight = CardDefaults.GroupWeight,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(emblemShape)
                    .background(emblemTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isError) COUIIcons.Refresh else MeIcons.Topic,
                    contentDescription = null,
                    modifier = Modifier.size(if (isError) 26.dp else 30.dp),
                    tint = emblemTint,
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = description,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = scheme.onSurfaceSecondary,
                textAlign = TextAlign.Center,
            )
            if (primaryLabel != null && onPrimary != null) {
                Spacer(Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(scheme.primary)
                            .clickable(onClick = onPrimary)
                            .padding(horizontal = 20.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = primaryLabel,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onPrimary,
                        )
                    }
                    if (secondaryLabel != null && onSecondary != null) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(scheme.surfaceContainerHigh)
                                .clickable(onClick = onSecondary)
                                .padding(horizontal = 16.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = secondaryLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

private val TopicMonogramGradients = listOf(
    Color(0xFF4F8CFF) to Color(0xFF6A5AF9),
    Color(0xFF0080FF) to Color(0xFF00C6FF),
    Color(0xFF00A86B) to Color(0xFF1DD1A1),
    Color(0xFFFF7700) to Color(0xFFFFB200),
    Color(0xFFEC4899) to Color(0xFF8B5CF6),
    Color(0xFF6366F1) to Color(0xFFA855F7),
)

@Composable
private fun TopicSquircleAvatar(
    picUrl: String?,
    title: String,
    size: Dp,
) {
    val scheme = COUITheme.colorScheme
    val squircleEnabled = isSquircleEnabled()
    val shape = remember(squircleEnabled) { SquircleShape(11.dp, squircleEnabled = squircleEnabled) }
    val cleanUrl = picUrl?.trim().orEmpty()
    val paletteIndex = remember(title) { (title.hashCode() and 0x7fffffff) % TopicMonogramGradients.size }
    val (startColor, endColor) = TopicMonogramGradients[paletteIndex]
    val glyph = remember(title) {
        title.trim().trim('#').trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(startColor, endColor)))
            .border(0.5.dp, scheme.onSurface.copy(alpha = 0.08f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = glyph,
            fontSize = (size.value * 0.42f).sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
        )
        if (cleanUrl.isNotEmpty()) {
            val platformContext = LocalPlatformContext.current
            val request = remember(cleanUrl, platformContext) {
                ImageRequest.Builder(platformContext)
                    .data(cleanUrl)
                    .size(160, 160)
                    .scale(Scale.FILL)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
