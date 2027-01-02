package com.cobo.app.screen

import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.ioDispatcher

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.FeedTopAction
import com.cobo.app.data.ContentFilters
import com.cobo.app.data.DetailInitialSection
import com.cobo.app.data.FeedGap
import com.cobo.app.data.FeedPage
import com.cobo.app.data.FilterSurface
import com.cobo.app.data.LandscapeLayoutMode
import com.cobo.app.data.MaxLandscapeFeedColumns
import com.cobo.app.data.MinLandscapeFeedColumns
import com.cobo.app.data.PARTIAL_CONTENT_REASON
import com.cobo.app.data.RecommendFilterMaxExtraPages
import com.cobo.app.data.RecommendLoadMoreMinFreshTarget
import com.cobo.app.data.RecommendRefreshMinFreshTarget
import com.cobo.app.data.RecommendSeenDwellMillis
import com.cobo.app.data.Status
import com.cobo.app.data.evaluateDwellSeenIds
import com.cobo.app.data.fetchUnseenRecommendPages
import com.cobo.app.data.isServerBlockingError
import com.cobo.app.data.shouldFilterStatus
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PerfBenchHooks
import com.cobo.app.ui.ReportPaneScrolling
import com.cobo.app.ui.TrackScrollFramePerf
import com.cobo.app.ui.LocalBottomBarBounds
import com.cobo.app.ui.LocalFeedVideoRouteActive
import com.cobo.app.ui.LocalScreenConfig
import com.cobo.app.ui.LocalTopBarBounds
import com.cobo.app.ui.FeedTitleRowHeight
import com.cobo.app.ui.LocalActiveDivisionGap
import com.cobo.app.ui.LocalFeedWallpaperActive
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.attachToGridRow
import com.cobo.app.ui.attachToRow
import com.cobo.app.ui.rememberExpandOrigin
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.rememberHorizontalSafePadding
import com.cobo.app.ui.rememberSingleColumnHorizontalPadding
import com.cobo.app.ui.resolveWaterfallColumns
import com.cobo.app.ui.shouldUseWaterfallFeed
import com.cobo.app.ui.Route
import com.cobo.app.ui.expandOrigin
import com.cobo.app.ui.components.CoboFeedCardSurface
import com.cobo.app.ui.components.CoboFullPagePullToRefresh
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.CoboRefreshSpinner
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.FullPageRefreshHoldMillis
import com.cobo.app.ui.components.FullPageRefreshTexts
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.PinchColumnsContainer
import com.cobo.app.ui.components.StatusCard
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.components.pinchReflowItemScale
import com.cobo.app.ui.components.rememberPinchReflowPlacementSpec
import com.cobo.app.ui.pageContainerColor
import io.github.suqi8.coui.kmp.anim.COUIInEase
import io.github.suqi8.coui.kmp.anim.COUIOutEase
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.CapsuleOutlineShape
import io.github.suqi8.coui.kmp.basic.ChipTabDefaults
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshDefaults
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshState
import io.github.suqi8.coui.kmp.basic.FullPageRefreshState
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.basic.smoothScrollToTop
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

enum class FeedFilter(val label: String, val emptyText: String) {
    All("全部", "这里还没有微博"),
    Following("关注", "这里还没有微博"),
    Original("原创微博", "还没有原创微博"),
    Unread("未读微博", "还没有未读微博"),
    Favorites("收藏", "还没有收藏的微博"),
    Special("特别关注", "特别关注还没有内容"),
    Circle("好友圈", "好友圈还没有内容"),
    Secret("悄悄关注", "还没有悄悄关注的人"),
    Local("本地关注", "还没有本地关注"),
}

internal sealed interface FeedEntry {
    val key: String

    data class Post(val status: Status, val statusIndex: Int) : FeedEntry {
        override val key: String get() = status.id
    }

    data class Gap(val gap: FeedGap) : FeedEntry {
        override val key: String get() = gapEntryKey(gap.id)
    }

    data class ReadMarker(val beforeStatusId: String) : FeedEntry {
        override val key: String get() = readMarkerEntryKey(beforeStatusId)
    }
}

private fun gapEntryKey(gapId: String): String = "gap:$gapId"

internal fun readMarkerEntryKey(beforeStatusId: String): String = "read_marker:$beforeStatusId"

internal data class PrependAnchor(val key: String, val scrollOffset: Int)

internal sealed interface GapAnchor {
    data class TopItem(val key: String, val scrollOffset: Int) : GapAnchor
    data class ViewportItem(val key: String, val itemOffset: Int) : GapAnchor
}

internal data class PendingGapRestore(val targetIndex: Int, val itemOffset: Int)

internal interface ScrollAnchorController {
    fun captureForPrepend(): PrependAnchor?
    fun restoreAfterPrepend(anchor: PrependAnchor?)
    fun captureForGap(gap: FeedGap): GapAnchor?
    fun restoreAfterGap(anchor: GapAnchor?, beforeStatusId: String, gapId: String)
}

internal data class RefreshNewCountNotice(
    val seq: Long,
    val count: Int,
)

internal const val FeedRefreshCountBannerDurationMillis = 2_000L

internal fun countNewStatusIds(
    previousIds: Set<String>,
    incoming: List<Status>,
): Int {
    if (previousIds.isEmpty() || incoming.isEmpty()) return 0
    val seen = HashSet<String>(incoming.size)
    var count = 0
    for (status in incoming) {
        val id = status.id
        if (id.isNotBlank() && seen.add(id) && id !in previousIds) {
            count++
        }
    }
    return count
}

internal fun formatFeedRefreshCountText(count: Int): String = "刷新成功，新增 $count 条"

internal fun shouldShowFeedRefreshBanner(
    enabled: Boolean,
    newCount: Int,
    isActivePage: Boolean,
    isMessagesPage: Boolean,
): Boolean = enabled && newCount > 0 && isActivePage && !isMessagesPage

class FeedStore(
    /** 这条流的标识：默认取数容器用它，快照与滚动位置也按它分文件。 */
    val key: String,
    /** 只读的流：卡片照常展示，但不给点赞 / 评论 / 转发。 */
    val readOnly: Boolean = false,
    /**
     * 把已经拉到的列表和游标存盘，冷启动时接着上次看到的地方继续。
     * 只给首页那几栏开：别的地方进来应该是一条新流，不该沿用上次的列表。
     */
    val resumable: Boolean = false,
    /** 时间排序流才支持「倒序浏览」（刷新时将新微博补在上方，补齐后不回顶并支持断点补拉）。 */
    val supportsReverseBrowse: Boolean = false,
    /** 是否追踪并持久化信息流曝光记录（仅推荐流开启）。 */
    val tracksSeen: Boolean = false,
    private val reverseBrowseEnabled: () -> Boolean = { App.isReverseBrowseEnabled() },
    private val snapshotOwner: () -> String = { App.repo.session?.uid.orEmpty() },
    private val isStatusDeleted: (String) -> Boolean = { id -> App.isRepoReady() && App.repo.isDeleted(id) },
    private val filterSeenEnabled: () -> Boolean = { false },
    private val isStatusSeen: (owner: String, id: String) -> Boolean = { _, _ -> false },
    private val onMarkSeen: ((owner: String, ids: Collection<String>) -> Unit)? = null,
    private val onAllSeenFiltered: ((filteredCount: Int) -> Unit)? = null,
    private val loader: suspend (cursor: String?, force: Boolean) -> FeedPage = { cursor, force ->
        App.repo.container(key, sinceId = cursor, force = force)
    },
) {
    val items = mutableStateListOf<Status>()
    val gaps = mutableStateListOf<FeedGap>()
    var lastReadBeforeStatusId by mutableStateOf<String?>(null)
        private set
    var sinceId by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var end by mutableStateOf(false)
        private set
    var loadMorePaused by mutableStateOf(false)
        private set
    var loaded by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /**
     * Bumped every time [fetch] swaps the whole list. The screen watches it to put the list back on
     * the first card: a keyed LazyColumn keeps the card that was on top glued to the viewport when
     * it reappears further down, so a refresh started mid-feed would otherwise leave the reader
     * staring at the same card with the new posts hidden above it.
     */
    var generation by mutableIntStateOf(0)
        private set

    /**
     * 非倒序模式下刷新出新内容时递增：界面据此把旧列表原地淡出、在透明时切换为新批次并回顶，
     * 再淡入展示；倒序浏览或未刷出新内容时不递增，维持原样。
     */
    var refreshSwapGeneration by mutableIntStateOf(0)
        private set

    /** 最近一次主动刷新真实去重后的新增微博条数（失败、首次空列表加载或无新增时为 0）。 */
    var lastRefreshNewCount by mutableIntStateOf(0)
        private set

    /** 主动刷新且确实有新增时递增序号，供首页胶囊浮条按需消费。 */
    internal var refreshNotice by mutableStateOf<RefreshNewCountNotice?>(null)
        private set

    private fun recordRefreshResult(newCount: Int) {
        lastRefreshNewCount = newCount
        if (newCount > 0) {
            val nextSeq = (refreshNotice?.seq ?: 0L) + 1L
            refreshNotice = RefreshNewCountNotice(seq = nextSeq, count = newCount)
        }
    }

    internal var scrollAnchorController: ScrollAnchorController? = null
    internal var pendingGapRestore: PendingGapRestore? = null
    internal var gapRestoreGeneration by mutableIntStateOf(0)
        private set

    private var nextGapSeq = 0L

    /** 这一份列表是从上次的快照填回来的，不是这次新拉的。 */
    var resumed by mutableStateOf(false)
        private set

    /** 快照恢复后要落到的位置，由界面取走一次。 */
    private var pendingScroll: Pair<Int, Int>? = null

    fun takePendingScroll(): Pair<Int, Int>? = pendingScroll.also { pendingScroll = null }

    internal fun takePendingGapRestore(): PendingGapRestore? =
        pendingGapRestore.also { pendingGapRestore = null }

    internal fun requestGapRestore(targetIndex: Int, itemOffset: Int) {
        pendingGapRestore = PendingGapRestore(targetIndex, itemOffset)
        gapRestoreGeneration++
    }

    internal fun entries(): List<FeedEntry> = buildList(items.size + gaps.size + 1) {
        val gapByBefore = gaps.associateBy { it.beforeStatusId }
        val markerBefore = lastReadBeforeStatusId
        items.forEachIndexed { index, status ->
            val gap = gapByBefore[status.id]
            if (gap != null) {
                add(FeedEntry.Gap(gap))
            } else if (index > 0 && status.id == markerBefore) {
                add(FeedEntry.ReadMarker(status.id))
            }
            add(FeedEntry.Post(status, index))
        }
    }

    internal fun entryKeys(): List<String> = buildList(items.size + gaps.size + 1) {
        val gapByBefore = gaps.associateBy { it.beforeStatusId }
        val markerBefore = lastReadBeforeStatusId
        items.forEachIndexed { index, status ->
            val gap = gapByBefore[status.id]
            if (gap != null) {
                add(gapEntryKey(gap.id))
            } else if (index > 0 && status.id == markerBefore) {
                add(readMarkerEntryKey(status.id))
            }
            add(status.id)
        }
    }

    internal fun entryCount(): Int {
        val markerBefore = lastReadBeforeStatusId
        val hasMarker = markerBefore != null &&
            gaps.none { it.beforeStatusId == markerBefore } &&
            items.indexOfFirst { it.id == markerBefore } > 0
        return items.size + gaps.size + if (hasMarker) 1 else 0
    }

    internal fun owner(): String = snapshotOwner()

    private fun isReverseBrowse(): Boolean = supportsReverseBrowse && reverseBrowseEnabled()

    private fun nextGapId(): String = "${currentTimeMillis()}_${++nextGapSeq}"

    // 静默加载与主动刷新分开：只有后者驱动下拉动画，切 tab 触发的首次加载不播。
    private var fetching = false
    internal var lastAppliedLikeSeq: Long = if (App.isRepoReady()) App.repo.currentLikeSeq() else 0L

    /**
     * 所有取数排同一队。
     *
     * 下拉手势在松手那一刻就把刷新头拉下来了，接着调 [refresh]；如果这时恰好有一次加载在跑
     * （切筛选的首次加载、关注/取关触发的自动刷新、上拉翻页），老代码直接 return，刷新头就
     * 永远停在「刷新中」，页面再也不回落。现在改成排队等前一次收尾，再补一次强制刷新。
     */
    private val lock = Mutex()
    private val seenWriteScope = CoroutineScope(SupervisorJob() + ioDispatcher)
    private val seenLock = Mutex()
    private val persistLock = Mutex()

    internal fun isSeenFilterActive(): Boolean = filterSeenEnabled()

    internal suspend fun markSeenBatch(ids: Collection<String>) {
        val handler = onMarkSeen ?: return
        val distinct = ids.asSequence().filter { it.isNotBlank() }.distinct().toList()
        if (distinct.isEmpty()) return
        val ownerId = snapshotOwner()
        seenLock.withLock {
            withContext(ioDispatcher) {
                handler(ownerId, distinct)
            }
        }
    }

    internal fun markSeenDetached(ids: Collection<String>) {
        if (onMarkSeen == null || ids.isEmpty()) return
        val batch = ids.toList()
        seenWriteScope.launch { markSeenBatch(batch) }
    }

    suspend fun loadInitial() {
        if (loaded) return
        lock.withLock {
            if (loaded) return@withLock
            if (resumable) resume()
            if (!loaded) fetch(force = false)
        }
    }

    /**
     * 切到当前流时调用：已有内容或正在加载/刷新时不自动刷新；没有内容时优先恢复快照，仍为空（含此前加载为空或失败）才拉取。
     */
    suspend fun ensureLoadedIfEmpty() {
        if (items.isNotEmpty() || loading || refreshing) return
        if (!loaded && error == null) {
            loadInitial()
            return
        }
        if (items.isEmpty() && !loading && !refreshing) {
            refresh()
        }
    }

    /**
     * 冷启动把上一次的列表填回来：翻过几页、游标在哪、有没有到底，全都跟关掉之前一样，
     * 不再重发请求；位置由 [App.settings] 里记的那一条补上。
     */
    private suspend fun resume() {
        val ownerId = snapshotOwner()
        val snapshot = withContext(ioDispatcher) {
            runCatching { App.snapshots.load(ownerId, key) }.getOrNull()
        } ?: return
        if (snapshot.items.isEmpty()) return
        items.clear()
        items.addAll(snapshot.items)
        gaps.clear()
        gaps.addAll(snapshot.gaps)
        lastReadBeforeStatusId = snapshot.lastReadBeforeStatusId
        sinceId = snapshot.sinceId
        end = snapshot.end
        loaded = true
        resumed = true
        pendingScroll = App.settings.feedScroll(ownerId, key)
    }

    private fun persistDetached() {
        if (!resumable || items.isEmpty()) return
        val ownerId = snapshotOwner()
        val snapshotItems = items.toList()
        val snapshotGaps = gaps.toList()
        val snapshotMarker = lastReadBeforeStatusId
        val cursor = sinceId
        val atEnd = end
        seenWriteScope.launch {
            persistLock.withLock {
                runCatching {
                    App.snapshots.save(
                        ownerId,
                        key,
                        snapshotItems,
                        cursor,
                        atEnd,
                        snapshotGaps,
                        snapshotMarker,
                    )
                }
            }
        }
    }

    fun removeDeleted(deletedIds: Map<String, Boolean>) {
        if (deletedIds.isEmpty()) return
        val removedIds = items.asSequence()
            .filter { it.id in deletedIds || (it.mid.isNotBlank() && it.mid in deletedIds) }
            .mapTo(HashSet()) { it.id }
        if (removedIds.isEmpty()) return
        val marker = lastReadBeforeStatusId
        if (marker != null && marker in removedIds) {
            val markerIdx = items.indexOfFirst { it.id == marker }
            lastReadBeforeStatusId = if (markerIdx >= 0) {
                items.subList(markerIdx + 1, items.size)
                    .firstOrNull { it.id !in removedIds }
                    ?.id
            } else {
                null
            }
        }
        items.removeAll { it.id in removedIds }
        gaps.removeAll { it.beforeStatusId in removedIds }
    }

    fun removeById(statusId: String) {
        items.removeAll { it.id == statusId }
        gaps.removeAll { it.beforeStatusId == statusId }
        if (tracksSeen) markSeenDetached(listOf(statusId))
    }

    suspend fun refresh(
        minimumSpinMillis: Long = DefaultRefreshMinimumSpinMillis,
        minAfterBarrierMillis: Long = 0L,
        waitBeforeCommit: (suspend () -> Long?)? = null,
        onResponseReady: (() -> Unit)? = null,
    ) {
        // 已经有一次刷新在跑：它的 finally 会把 refreshing 降下来，这里直接跟它收尾。
        if (refreshing) return
        refreshing = true
        val startedAt = currentTimeMillis()
        try {
            lock.withLock {
                fetch(
                    force = true,
                    isRefresh = true,
                    startedAt = startedAt,
                    minimumSpinMillis = minimumSpinMillis,
                    minAfterBarrierMillis = minAfterBarrierMillis,
                    waitBeforeCommit = waitBeforeCommit,
                    onResponseReady = onResponseReady,
                )
            }
        } finally {
            refreshing = false
        }
    }

    private suspend fun awaitChoreographyAndSpin(
        startedAt: Long,
        minimumSpinMillis: Long,
        minAfterBarrierMillis: Long,
        waitBeforeCommit: (suspend () -> Long?)?,
        onResponseReady: (() -> Unit)? = null,
    ) {
        onResponseReady?.invoke()
        var barrierReturnedNull = false
        val barrierCompletedAt = if (waitBeforeCommit != null) {
            var timedOut = true
            val result = withTimeoutOrNull(RefreshBarrierTimeoutMillis) {
                val value = waitBeforeCommit()
                timedOut = false
                value
            }
            if (timedOut) {
                currentTimeMillis()
            } else {
                if (result == null) barrierReturnedNull = true
                result
            }
        } else {
            null
        }
        if (barrierReturnedNull) return
        val now = currentTimeMillis()
        val totalRemaining = if (minimumSpinMillis > 0L) (startedAt + minimumSpinMillis) - now else 0L
        val postBarrierRemaining = if (barrierCompletedAt != null && minAfterBarrierMillis > 0L) {
            (barrierCompletedAt + minAfterBarrierMillis) - now
        } else {
            0L
        }
        val remaining = maxOf(totalRemaining, postBarrierRemaining)
        if (remaining > 0L) delay(remaining)
    }

    private suspend fun fetch(
        force: Boolean,
        isRefresh: Boolean = false,
        startedAt: Long = currentTimeMillis(),
        minimumSpinMillis: Long = 0L,
        minAfterBarrierMillis: Long = 0L,
        waitBeforeCommit: (suspend () -> Long?)? = null,
        onResponseReady: (() -> Unit)? = null,
    ) {
        fetching = true
        error = null
        try {
            if (isReverseBrowse() && items.isNotEmpty()) {
                fetchReverse(
                    force = force,
                    isRefresh = isRefresh,
                    startedAt = startedAt,
                    minimumSpinMillis = minimumSpinMillis,
                    minAfterBarrierMillis = minAfterBarrierMillis,
                    waitBeforeCommit = waitBeforeCommit,
                    onResponseReady = onResponseReady,
                )
                return
            }
            val previousIds = items.mapTo(HashSet()) { it.id }
            val previousHeadId = items.firstOrNull()?.id
            if (filterSeenEnabled()) {
                val ownerId = snapshotOwner()
                val batch = fetchUnseenRecommendPages(
                    initialCursor = null,
                    forceFirst = force,
                    existingIds = emptySet(),
                    isDeleted = isStatusDeleted,
                    isSeen = { id -> isStatusSeen(ownerId, id) },
                    minFreshTarget = RecommendRefreshMinFreshTarget,
                    maxExtraPages = RecommendFilterMaxExtraPages,
                    loader = loader,
                )
                awaitChoreographyAndSpin(startedAt, minimumSpinMillis, minAfterBarrierMillis, waitBeforeCommit, onResponseReady)
                if (batch.freshItems.isEmpty() && batch.filteredCount > 0) {
                    if (items.isNotEmpty()) {
                        // 候选池暂全部命中已看：保留原有推荐列表与位置不动，避免整屏刷新成空白。
                        if (isRefresh) recordRefreshResult(0)
                        onAllSeenFiltered?.invoke(batch.filteredCount)
                        return
                    }
                    val nextCursor = batch.nextCursor?.takeIf { it.isNotBlank() }
                    sinceId = nextCursor
                    end = batch.exhausted && nextCursor == null
                    loadMorePaused = false
                    lastAppliedLikeSeq = if (App.isRepoReady()) App.repo.currentLikeSeq() else 0L
                    loaded = true
                    resumed = false
                    if (isRefresh) recordRefreshResult(0)
                    persistDetached()
                    onAllSeenFiltered?.invoke(batch.filteredCount)
                    return
                }
                val newCount = countNewStatusIds(previousIds, batch.freshItems)
                val hasNewContent = newCount > 0
                gaps.clear()
                items.clear()
                items.addAll(batch.freshItems)
                lastReadBeforeStatusId = if (
                    previousHeadId != null && batch.freshItems.indexOfFirst { it.id == previousHeadId } > 0
                ) {
                    previousHeadId
                } else {
                    null
                }
                val nextCursor = batch.nextCursor?.takeIf { it.isNotBlank() }
                sinceId = nextCursor
                end = (batch.freshItems.isEmpty() && nextCursor == null) || (batch.exhausted && nextCursor == null)
                loadMorePaused = false
                lastAppliedLikeSeq = if (App.isRepoReady()) App.repo.currentLikeSeq() else 0L
                loaded = true
                // 这次是真的拉回来了，列表不再代表「上次的快照」，后面的刷新该照常回顶。
                resumed = false
                generation++
                if (hasNewContent) refreshSwapGeneration++
                if (isRefresh) recordRefreshResult(newCount)
                persistDetached()
                return
            }
            val page = loader(null, force)
            page.partialReason?.let { App.toast(it) }
            awaitChoreographyAndSpin(startedAt, minimumSpinMillis, minAfterBarrierMillis, waitBeforeCommit, onResponseReady)
            val known = HashSet<String>()
            val unique = page.items.filter { !isStatusDeleted(it.id) && known.add(it.id) }
            val newCount = countNewStatusIds(previousIds, unique)
            val hasNewContent = newCount > 0
            gaps.clear()
            items.clear()
            items.addAll(unique)
            lastReadBeforeStatusId = if (
                previousHeadId != null && unique.indexOfFirst { it.id == previousHeadId } > 0
            ) {
                previousHeadId
            } else {
                null
            }
            val nextCursor = page.sinceId?.takeIf { it.isNotBlank() }
            sinceId = nextCursor
            // 对齐 loadMore()：首屏过滤后为空但仍有有效推进游标时，不得提前判定结束。
            end = nextCursor == null
            loadMorePaused = false
            lastAppliedLikeSeq = if (App.isRepoReady()) App.repo.currentLikeSeq() else 0L
            loaded = true
            // 这次是真的拉回来了，列表不再代表「上次的快照」，后面的刷新该照常回顶。
            resumed = false
            generation++
            if (hasNewContent) refreshSwapGeneration++
            if (isRefresh) recordRefreshResult(newCount)
            persistDetached()
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            awaitChoreographyAndSpin(startedAt, minimumSpinMillis, minAfterBarrierMillis, waitBeforeCommit, onResponseReady)
            if (isRefresh) lastRefreshNewCount = 0
            error = t.message ?: "加载失败"
            if (isServerBlockingError(t)) {
                App.toast(PARTIAL_CONTENT_REASON)
            } else if (items.isNotEmpty()) {
                App.toast(error!!)
            }
        } finally {
            fetching = false
        }
    }

    /**
     * 倒序浏览模式下的增量刷新：把最新拉到的微博插在当前列表上方并锚定原来的可视卡片。
     * 若新微博跨越多页导致与旧头部暂时脱节，自动补拉最多 [AutoBridgeMaxExtraPages] 页；
     * 仍未接上时在交界处插入 [FeedGap]，供用户在需要时继续补拉中间未读微博。
     */
    private suspend fun fetchReverse(
        force: Boolean,
        isRefresh: Boolean,
        startedAt: Long,
        minimumSpinMillis: Long,
        minAfterBarrierMillis: Long,
        waitBeforeCommit: (suspend () -> Long?)?,
        onResponseReady: (() -> Unit)? = null,
    ) {
        val firstPage = loader(null, force)
        val firstUnique = firstPage.items.distinctBy { it.id }
        if (firstUnique.isEmpty()) {
            awaitChoreographyAndSpin(startedAt, minimumSpinMillis, minAfterBarrierMillis, waitBeforeCommit, onResponseReady)
            lastReadBeforeStatusId = null
            loaded = true
            resumed = false
            if (isRefresh) recordRefreshResult(0)
            persistDetached()
            return
        }

        val existingIds = items.mapTo(HashSet()) { it.id }
        val firstGapIndex = gaps.firstOrNull()
            ?.let { gap -> items.indexOfFirst { it.id == gap.beforeStatusId } }
            ?.takeIf { it >= 0 }
            ?: items.size
        val topBlockHeadIds = items.subList(0, firstGapIndex)
            .take(HeadOverlapWindow)
            .mapTo(HashSet()) { it.id }

        fun overlapsHead(pageItems: List<Status>): Boolean {
            if (pageItems.isEmpty()) return false
            if (pageItems.size == 1) return pageItems[0].id in topBlockHeadIds
            // 首条可能是服务端置顶/推广插队，跳过首条再判衔接更稳妥。
            return pageItems.drop(1).any { it.id in topBlockHeadIds }
        }

        val collected = ArrayList<Status>()
        val seenNew = HashSet<String>(existingIds)
        for (s in firstUnique) {
            if (seenNew.add(s.id)) collected.add(s)
        }
        if (collected.isEmpty()) {
            awaitChoreographyAndSpin(startedAt, minimumSpinMillis, minAfterBarrierMillis, waitBeforeCommit, onResponseReady)
            lastReadBeforeStatusId = null
            loaded = true
            resumed = false
            if (isRefresh) recordRefreshResult(0)
            persistDetached()
            return
        }

        var bridged = overlapsHead(firstUnique)
        var gapCursor = firstPage.sinceId?.takeIf { it.isNotBlank() }
        var extraPages = 0
        while (!bridged && gapCursor != null && extraPages < AutoBridgeMaxExtraPages) {
            extraPages++
            val nextPage = runCatching { loader(gapCursor, false) }.getOrNull() ?: break
            val nextUnique = nextPage.items.distinctBy { it.id }
            if (nextUnique.isEmpty()) {
                gapCursor = null
                break
            }
            for (s in nextUnique) {
                if (seenNew.add(s.id)) collected.add(s)
            }
            if (overlapsHead(nextUnique)) {
                bridged = true
            }
            val nextCursor = nextPage.sinceId?.takeIf { it.isNotBlank() }
            if (nextCursor == gapCursor) {
                gapCursor = null
                break
            }
            gapCursor = nextCursor
        }

        awaitChoreographyAndSpin(startedAt, minimumSpinMillis, minAfterBarrierMillis, waitBeforeCommit, onResponseReady)
        val anchor = scrollAnchorController?.captureForPrepend()
        val oldHeadId = items.first().id
        items.addAll(0, collected)
        lastReadBeforeStatusId = oldHeadId
        if (!bridged && gapCursor != null) {
            gaps.add(0, FeedGap(id = nextGapId(), cursor = gapCursor, beforeStatusId = oldHeadId))
        }
        loaded = true
        resumed = false
        scrollAnchorController?.restoreAfterPrepend(anchor)
        if (isRefresh) recordRefreshResult(collected.size)
        persistDetached()
    }

    /** 点击中间断点卡片继续补拉未读区间，与下面已有微博接上后自动消除断点。 */
    suspend fun loadGap(gapId: String) {
        val currentIdx = gaps.indexOfFirst { it.id == gapId }
        if (currentIdx < 0) return
        val currentGap = gaps[currentIdx]
        if (currentGap.loading) return
        gaps[currentIdx] = currentGap.copy(loading = true, error = null)
        try {
            lock.withLock {
                val lockedIdx = gaps.indexOfFirst { it.id == gapId }
                val gap = gaps.getOrNull(lockedIdx) ?: return@withLock
                val page = loader(gap.cursor, false)
                val anchorIndex = items.indexOfFirst { it.id == gap.beforeStatusId }
                if (anchorIndex < 0) {
                    gaps.removeAt(lockedIdx)
                    persistDetached()
                    return@withLock
                }

                val belowIds = items.subList(anchorIndex, items.size)
                    .take(HeadOverlapWindow)
                    .mapTo(HashSet()) { it.id }
                val hitIdx = page.items.indexOfFirst { it.id in belowIds }
                val slice = if (hitIdx >= 0) page.items.take(hitIdx) else page.items
                val existingIds = items.mapTo(HashSet()) { it.id }
                val newItems = slice.distinctBy { it.id }.filter { it.id !in existingIds }
                val nextCursor = page.sinceId?.takeIf { it.isNotBlank() }
                val exhausted = hitIdx >= 0 || nextCursor == null || nextCursor == gap.cursor

                val anchor = scrollAnchorController?.captureForGap(gap)
                if (newItems.isNotEmpty()) {
                    items.addAll(anchorIndex, newItems)
                }
                if (exhausted) {
                    gaps.removeAt(lockedIdx)
                } else {
                    gaps[lockedIdx] = gap.copy(
                        cursor = nextCursor,
                        loading = false,
                        error = null,
                        loadedCount = gap.loadedCount + newItems.size,
                    )
                }
                scrollAnchorController?.restoreAfterGap(anchor, gap.beforeStatusId, gapId)
                persistDetached()
            }
        } catch (c: CancellationException) {
            val idx = gaps.indexOfFirst { it.id == gapId }
            if (idx >= 0) gaps[idx] = gaps[idx].copy(loading = false)
            throw c
        } catch (t: Throwable) {
            val idx = gaps.indexOfFirst { it.id == gapId }
            if (idx >= 0) {
                gaps[idx] = gaps[idx].copy(loading = false, error = t.message ?: "加载失败")
            }
        }
    }

    suspend fun loadMore() {
        if (loading || end || refreshing || fetching) return
        val cursor = sinceId ?: return
        loading = true
        loadMorePaused = false
        error = null
        try {
            lock.withLock {
                if (filterSeenEnabled()) {
                    val ownerId = snapshotOwner()
                    val batch = fetchUnseenRecommendPages(
                        initialCursor = cursor,
                        forceFirst = false,
                        existingIds = items.mapTo(HashSet()) { it.id },
                        isDeleted = isStatusDeleted,
                        isSeen = { id -> isStatusSeen(ownerId, id) },
                        minFreshTarget = RecommendLoadMoreMinFreshTarget,
                        maxExtraPages = RecommendFilterMaxExtraPages,
                        loader = loader,
                    )
                    val nextCursor = batch.nextCursor?.takeIf { it.isNotBlank() }
                    if (batch.freshItems.isNotEmpty()) {
                        items.addAll(batch.freshItems)
                        sinceId = nextCursor
                        if (batch.exhausted && nextCursor == null) end = true
                        loadMorePaused = false
                        persistDetached()
                    } else {
                        // 即使本批均被过滤也要推进游标，防止停留在旧游标死循环。
                        sinceId = nextCursor
                        if (nextCursor == null || batch.exhausted) {
                            end = true
                            loadMorePaused = false
                        } else {
                            loadMorePaused = true
                        }
                        persistDetached()
                        if (batch.filteredCount > 0) {
                            onAllSeenFiltered?.invoke(batch.filteredCount)
                        }
                    }
                    return@withLock
                }
                val known = items.mapTo(HashSet()) { it.id }
                val seenCursors = HashSet<String>().apply { add(cursor) }
                var nextCursor: String? = cursor
                var added = 0
                var lastPageEmpty = false
                // 若某页内容均与已加载条目重复且游标仍在推进，最多顺延补拉 2 页避免触底停滞。
                for (attempt in 0..2) {
                    val activeCursor = nextCursor ?: break
                    val page = loader(activeCursor, false)
                    page.partialReason?.let { App.toast(it) }
                    var pageAdded = 0
                    page.items.forEach {
                        if (!isStatusDeleted(it.id) && known.add(it.id)) {
                            items.add(it)
                            pageAdded++
                        }
                    }
                    added += pageAdded
                    val advanced = page.sinceId?.takeIf { it.isNotBlank() && it != activeCursor && seenCursors.add(it) }
                    nextCursor = advanced
                    lastPageEmpty = page.items.isEmpty() && nextCursor == null
                    if (added > 0 || lastPageEmpty || nextCursor == null) break
                }
                sinceId = nextCursor
                if (lastPageEmpty || nextCursor == null) {
                    end = true
                    loadMorePaused = false
                } else {
                    loadMorePaused = added == 0
                }
                persistDetached()
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            error = t.message ?: "加载失败"
            if (isServerBlockingError(t)) App.toast(PARTIAL_CONTENT_REASON)
        } finally {
            loading = false
        }
    }

    suspend fun like(index: Int) {
        if (readOnly) return
        val status = items.getOrNull(index) ?: return
        val updated = App.toggleStatusLike(status) ?: return
        val currentIdx = items.indexOfFirst { it.id == status.id }
        if (currentIdx >= 0) {
            items[currentIdx] = updated
        }
        lastAppliedLikeSeq = if (App.isRepoReady()) App.repo.currentLikeSeq() else 0L
    }

    internal fun syncLikedStatuses(events: Map<String, com.cobo.app.data.Repo.StatusLikeEvent>) {
        if (events.isEmpty()) return
        val maxSeq = applyLikeEventsToList(items, events, lastAppliedLikeSeq)
        if (maxSeq > lastAppliedLikeSeq) lastAppliedLikeSeq = maxSeq
    }
}

/**
 * 每一页的位置记忆。左右滑会把整页拆掉重装，滚动位置本身记在 `LazyListState` 里；这里只记
 * 这一格上一次交给的是哪个流，以及已经为哪一次刷新回到过顶部。
 */
internal data class FeedScrollAnchor(val index: Int, val offset: Int)

internal class PageMemory {
    var store: FeedStore? = null
    var generation = -1
    var swapGeneration = 0
    /** 这一格是不是已经装载过一次；第一次装载不算刷新，不该把人拉回顶部。 */
    var seen = false
    /** 单击底栏「微博」回顶前记录的浏览位置，再点一次时返回；手动滚动或刷新后清空。 */
    var returnAnchor: FeedScrollAnchor? = null
}

private class RenderedEntriesSnapshot(
    var entries: List<FeedEntry> = emptyList(),
    var hasRawPosts: Boolean = false,
)

/**
 * 首页信息流各栏的滚动位置与页面记忆，提升到主壳里持有，切去「消息」「我」再切回主页时
 * 保留原来的浏览位置，不再重新建在顶部。
 */
@Stable
class TimelineScrollHolder {
    private val listStates = HashMap<String, LazyListState>()
    private val gridStates = HashMap<String, LazyStaggeredGridState>()
    private val pageMemories = HashMap<String, PageMemory>()

    internal fun listStateFor(slotKey: String): LazyListState =
        listStates.getOrPut(slotKey) { LazyListState() }

    internal fun gridStateFor(slotKey: String): LazyStaggeredGridState =
        gridStates.getOrPut(slotKey) { LazyStaggeredGridState() }

    internal fun memoryFor(slotKey: String): PageMemory =
        pageMemories.getOrPut(slotKey) { PageMemory() }

    internal fun isNearTopFor(slotKey: String, waterfall: Boolean, topSafeZonePx: Float): Boolean =
        if (waterfall) {
            val s = gridStateFor(slotKey)
            s.firstVisibleItemIndex == 0 && s.firstVisibleItemScrollOffset <= topSafeZonePx
        } else {
            val s = listStateFor(slotKey)
            s.firstVisibleItemIndex == 0 && s.firstVisibleItemScrollOffset <= topSafeZonePx
        }

    internal fun isScrollInProgressFor(slotKey: String, waterfall: Boolean): Boolean =
        if (waterfall) gridStateFor(slotKey).isScrollInProgress
        else listStateFor(slotKey).isScrollInProgress
}

@Composable
fun TimelineScreen(
    nav: NavState,
    pagerState: PagerState,
    /** One store per pager page, in the order of the header segments. */
    stores: List<FeedStore>,
    emptyTexts: List<String>,
    followStore: FeedStore,
    recommendStore: FeedStore,
    topInset: Dp,
    onScrollOffset: (Float) -> Unit,
    syncTopFold: Boolean = true,
    slotKeys: List<String> = stores.indices.map { it.toString() },
    scrollHolder: TimelineScrollHolder = remember { TimelineScrollHolder() },
    messageTabIndices: Set<Int> = emptySet(),
    messagesState: MessagesTabState? = null,
    guest: Boolean = false,
) {
    val screenConfig = LocalScreenConfig.current
    val isWaterfall = shouldUseWaterfallFeed(
        isWide = screenConfig.isWide,
        mode = App.settings.landscapeLayoutMode,
    )
    val waterfallColumns = resolveWaterfallColumns(App.settings.landscapeFeedColumns)
    val verticalRailActive = LocalVerticalRailActive.current
    val embeddedMessagesRefresh = remember { kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1) }

    // The list/grid states live in scrollHolder so bottom-tab switches keep each page's position.
    val listStates = stores.indices.map { index ->
        scrollHolder.listStateFor(slotKeys.getOrElse(index) { index.toString() })
    }
    val gridStates = stores.indices.map { index ->
        scrollHolder.gridStateFor(slotKeys.getOrElse(index) { index.toString() })
    }
    val refreshScope = rememberCoroutineScope()
    val pullStates = remember(stores.size) {
        mutableStateListOf<FullPagePullToRefreshState?>().apply { repeat(stores.size) { add(null) } }
    }
    val pullDeferred = remember(stores.size) {
        mutableStateListOf<Boolean>().apply { repeat(stores.size) { add(false) } }
    }
    val pageMemory = stores.indices.map { index ->
        scrollHolder.memoryFor(slotKeys.getOrElse(index) { index.toString() })
    }
    fun useGridFor(page: Int): Boolean = isWaterfall && page !in messageTabIndices
    fun firstIndexFor(page: Int): Int = if (useGridFor(page)) {
        gridStates.getOrNull(page)?.firstVisibleItemIndex ?: 0
    } else {
        listStates.getOrNull(page)?.firstVisibleItemIndex ?: 0
    }
    fun firstOffsetFor(page: Int): Int = if (useGridFor(page)) {
        gridStates.getOrNull(page)?.firstVisibleItemScrollOffset ?: 0
    } else {
        listStates.getOrNull(page)?.firstVisibleItemScrollOffset ?: 0
    }
    fun isScrollingFor(page: Int): Boolean = if (useGridFor(page)) {
        gridStates.getOrNull(page)?.isScrollInProgress == true
    } else {
        listStates.getOrNull(page)?.isScrollInProgress == true
    }
    fun requestScrollFor(page: Int, index: Int, offset: Int) {
        if (useGridFor(page)) {
            gridStates.getOrNull(page)?.requestScrollToItem(index, offset)
        } else {
            listStates.getOrNull(page)?.requestScrollToItem(index, offset)
        }
    }
    suspend fun animateScrollFor(page: Int, index: Int, offset: Int) {
        if (useGridFor(page)) {
            gridStates.getOrNull(page)?.animateScrollToItem(index, offset)
        } else {
            listStates.getOrNull(page)?.animateScrollToItem(index, offset)
        }
    }
    val density = LocalDensity.current
    val refreshThresholdPx = with(density) { FullPagePullToRefreshDefaults.refreshThreshold.toPx() }
    val foldPx = with(density) { FeedTitleRowHeight.toPx() }
    suspend fun glideToTopFor(page: Int) {
        if (useGridFor(page)) {
            gridStates.getOrNull(page)?.smoothScrollToTop()
        } else {
            listStates.getOrNull(page)?.smoothScrollToTop()
        }
    }
    suspend fun scrollToTopWithMomentumFor(
        page: Int,
        shouldOvershoot: () -> Boolean,
    ): ScrollToTopMomentumExit = if (useGridFor(page)) {
        gridStates.getOrNull(page)?.scrollToTopWithMomentum(
            overshootThresholdPx = refreshThresholdPx,
            shouldOvershoot = shouldOvershoot,
        ) ?: ScrollToTopMomentumExit.Zero
    } else {
        listStates.getOrNull(page)?.scrollToTopWithMomentum(
            overshootThresholdPx = refreshThresholdPx,
            shouldOvershoot = shouldOvershoot,
        ) ?: ScrollToTopMomentumExit.Zero
    }

    // The header folds its title row away one pixel per pixel scrolled; past the first item the
    // row is already gone, so a large sentinel collapses it fully.
    // 左右那几页跟着当前页一起走，但只补第一行收进去的那一段：滑到多深，两边也只停在收满一行
    // 的位置。翻页前两边就已经在各自该在的地方，滑过去不会跳，也就用不着动画。回到顶部时
    // 两边一起回去。
    LaunchedEffect(pagerState, listStates, gridStates, isWaterfall, foldPx, syncTopFold) {
        snapshotFlow {
            val current = pagerState.currentPage
            val hasState = if (useGridFor(current)) gridStates.getOrNull(current) != null else listStates.getOrNull(current) != null
            val offset = when {
                !hasState -> 0f
                firstIndexFor(current) > 0 -> Float.MAX_VALUE
                else -> firstOffsetFor(current).toFloat()
            }
            current to offset
        }.collect { (current, offset) ->
            if (syncTopFold) {
                val synced = offset.coerceAtMost(foldPx).roundToInt()
                stores.indices.forEach { index ->
                    if (index == current) return@forEach
                    // 只动还停在顶部那一段的页；已经滚到深处的那几页有自己的位置，不能碰。
                    if (firstIndexFor(index) != 0 || firstOffsetFor(index) > foldPx) {
                        return@forEach
                    }
                    if (firstOffsetFor(index) != synced) requestScrollFor(index, 0, synced)
                }
            }
            onScrollOffset(offset)
        }
    }
    val currentFollowStore by rememberUpdatedState(followStore)
    val currentStores by rememberUpdatedState(stores)
    DisposableEffect(stores, listStates, gridStates, isWaterfall, pagerState.currentPage) {
        val bindings = ArrayList<Pair<FeedStore, ScrollAnchorController>>()
        fun attach(index: Int) {
            val store = stores.getOrNull(index) ?: return
            val listState = listStates.getOrNull(index) ?: return
            val gridState = gridStates.getOrNull(index) ?: return
            val controller = object : ScrollAnchorController {
                override fun captureForPrepend(): PrependAnchor? {
                    if (store.items.isEmpty()) return null
                    val keys = store.entryKeys()
                    val firstIdx = if (isWaterfall) gridState.firstVisibleItemIndex else listState.firstVisibleItemIndex
                    val firstOff = if (isWaterfall) gridState.firstVisibleItemScrollOffset else listState.firstVisibleItemScrollOffset
                    val idx = firstIdx.coerceIn(0, (keys.size - 1).coerceAtLeast(0))
                    val key = keys.getOrNull(idx) ?: return null
                    return PrependAnchor(key, firstOff)
                }

                override fun restoreAfterPrepend(anchor: PrependAnchor?) {
                    if (anchor == null) return
                    val newIndex = store.entryKeys().indexOf(anchor.key)
                    if (newIndex >= 0) {
                        if (isWaterfall) {
                            gridState.requestScrollToItem(newIndex, anchor.scrollOffset)
                        } else {
                            listState.requestScrollToItem(newIndex, anchor.scrollOffset)
                        }
                    }
                }

                override fun captureForGap(gap: FeedGap): GapAnchor? {
                    val gapKey = gapEntryKey(gap.id)
                    val keys = store.entryKeys()
                    if (isWaterfall) {
                        val layout = gridState.layoutInfo
                        val visible = layout.visibleItemsInfo
                        val gapInfo = visible.firstOrNull { it.key == gapKey }
                        val viewportH = layout.viewportSize.height
                        if (gapInfo != null && viewportH > 0 && gapInfo.offset.y > viewportH * 0.55f) {
                            val firstKey = keys.getOrNull(gridState.firstVisibleItemIndex) ?: return null
                            return GapAnchor.TopItem(firstKey, gridState.firstVisibleItemScrollOffset)
                        }
                        val beforeInfo = visible.firstOrNull { it.key == gap.beforeStatusId }
                        if (beforeInfo != null) {
                            return GapAnchor.ViewportItem(gap.beforeStatusId, beforeInfo.offset.y)
                        }
                        if (gapInfo != null) {
                            return GapAnchor.ViewportItem(gapKey, gapInfo.offset.y)
                        }
                        val firstKey = keys.getOrNull(gridState.firstVisibleItemIndex) ?: return null
                        return GapAnchor.TopItem(firstKey, gridState.firstVisibleItemScrollOffset)
                    }
                    val layout = listState.layoutInfo
                    val visible = layout.visibleItemsInfo
                    val gapInfo = visible.firstOrNull { it.key == gapKey }
                    val viewportH = layout.viewportSize.height
                    if (gapInfo != null && viewportH > 0 && gapInfo.offset > viewportH * 0.55f) {
                        val firstKey = keys.getOrNull(listState.firstVisibleItemIndex) ?: return null
                        return GapAnchor.TopItem(firstKey, listState.firstVisibleItemScrollOffset)
                    }
                    val beforeInfo = visible.firstOrNull { it.key == gap.beforeStatusId }
                    if (beforeInfo != null) {
                        return GapAnchor.ViewportItem(gap.beforeStatusId, beforeInfo.offset)
                    }
                    if (gapInfo != null) {
                        return GapAnchor.ViewportItem(gapKey, gapInfo.offset)
                    }
                    val firstKey = keys.getOrNull(listState.firstVisibleItemIndex) ?: return null
                    return GapAnchor.TopItem(firstKey, listState.firstVisibleItemScrollOffset)
                }

                override fun restoreAfterGap(
                    anchor: GapAnchor?,
                    beforeStatusId: String,
                    gapId: String,
                ) {
                    if (anchor == null) return
                    val newKeys = store.entryKeys()
                    when (anchor) {
                        is GapAnchor.TopItem -> {
                            val newIndex = newKeys.indexOf(anchor.key)
                            if (newIndex >= 0) {
                                if (isWaterfall) {
                                    gridState.requestScrollToItem(newIndex, anchor.scrollOffset)
                                } else {
                                    listState.requestScrollToItem(newIndex, anchor.scrollOffset)
                                }
                            }
                        }
                        is GapAnchor.ViewportItem -> {
                            val targetKey = anchor.key.takeIf { it in newKeys } ?: beforeStatusId
                            val targetIndex = newKeys.indexOf(targetKey)
                            if (targetIndex >= 0) {
                                if (anchor.itemOffset <= 0) {
                                    if (isWaterfall) {
                                        gridState.requestScrollToItem(targetIndex, -anchor.itemOffset)
                                    } else {
                                        listState.requestScrollToItem(targetIndex, -anchor.itemOffset)
                                    }
                                } else {
                                    store.requestGapRestore(targetIndex, anchor.itemOffset)
                                }
                            }
                        }
                    }
                }
            }
            store.scrollAnchorController = controller
            bindings.add(store to controller)
        }
        val activePage = pagerState.currentPage
        stores.indices.forEach { idx -> if (idx != activePage) attach(idx) }
        attach(activePage)
        onDispose {
            for ((store, controller) in bindings) {
                if (store.scrollAnchorController === controller) {
                    store.scrollAnchorController = null
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        App.feedRefreshEvents.collect { currentFollowStore.refresh() }
    }
    var topActionJob by remember { mutableStateOf<Job?>(null) }
    var programmaticScrollDepth by remember { mutableIntStateOf(0) }
    LaunchedEffect(pagerState, listStates, gridStates, isWaterfall, pageMemory) {
        snapshotFlow {
            val current = pagerState.currentPage
            val hasState = if (useGridFor(current)) gridStates.getOrNull(current) != null else listStates.getOrNull(current) != null
            if (!hasState) {
                Triple(current, false, true)
            } else {
                Triple(
                    current,
                    isScrollingFor(current),
                    isFeedAtTop(firstIndexFor(current), firstOffsetFor(current)),
                )
            }
        }.collect { (current, scrolling, atTop) ->
            if (scrolling && programmaticScrollDepth == 0 && !atTop) {
                pageMemory.getOrNull(current)?.returnAnchor = null
            }
        }
    }
    LaunchedEffect(isWaterfall) {
        suspend fun runProgrammaticScroll(block: suspend () -> Unit) {
            programmaticScrollDepth++
            try {
                block()
            } finally {
                programmaticScrollDepth = (programmaticScrollDepth - 1).coerceAtLeast(0)
            }
        }
        App.feedTopEvents.collect { action ->
            val running = topActionJob?.isActive == true
            if (running && (action == FeedTopAction.ToggleTopOrReturn || action == FeedTopAction.LegacyDoubleTap)) {
                // 回顶或返回原位动画进行中时忽略重入点击，避免事件缓冲并在完成后误触发下一步或刷新。
                return@collect
            }
            if (running) {
                topActionJob?.cancel()
            }
            val page = pagerState.currentPage
            val isMessagesPage = page in messageTabIndices
            val store = currentStores.getOrNull(page) ?: return@collect
            val hasState = if (useGridFor(page)) gridStates.getOrNull(page) != null else listStates.getOrNull(page) != null
            val memory = pageMemory.getOrNull(page)
            val atTop = !hasState || isFeedAtTop(firstIndexFor(page), firstOffsetFor(page))
            val effect = resolveFeedTopEffect(
                action = action,
                atTop = atTop,
                hasSavedAnchor = memory?.returnAnchor != null,
            )
            if (effect == FeedTopEffect.NoOp) return@collect
            topActionJob = refreshScope.launch {
                when (effect) {
                    FeedTopEffect.NoOp -> Unit
                    FeedTopEffect.GlideToTopAndSaveAnchor -> {
                        if (hasState && memory != null) {
                            memory.returnAnchor = FeedScrollAnchor(
                                index = firstIndexFor(page),
                                offset = firstOffsetFor(page),
                            )
                        }
                        runProgrammaticScroll { glideToTopFor(page) }
                    }
                    FeedTopEffect.ReturnToSavedAnchor -> {
                        val target = memory?.returnAnchor
                        memory?.returnAnchor = null
                        val maxCount = if (isMessagesPage) {
                            (messagesState?.items?.size ?: 0) + 2
                        } else {
                            store.entryCount()
                        }
                        if (target != null && hasState && maxCount > 0) {
                            val clampedIndex = target.index.coerceIn(0, maxCount - 1)
                            runProgrammaticScroll {
                                animateScrollFor(page, clampedIndex, target.offset.coerceAtLeast(0))
                            }
                        }
                    }
                    FeedTopEffect.GlideToTopThenRefresh -> {
                        memory?.returnAnchor = null
                        if (isMessagesPage) {
                            runProgrammaticScroll { glideToTopFor(page) }
                            if (!guest && messagesState != null) {
                                embeddedMessagesRefresh.tryEmit(Unit)
                            }
                            return@launch
                        }
                        if (store.refreshing) {
                            runProgrammaticScroll { glideToTopFor(page) }
                            return@launch
                        }
                        val pull = pullStates.getOrNull(page)
                        val choreographyDone = CompletableDeferred<Long?>()
                        val responseReady = CompletableDeferred<Unit>()
                        val deferPull = !atTop && page in pullDeferred.indices
                        if (deferPull) {
                            pullDeferred[page] = true
                        }
                        // 点融合球/标签页刷新时立刻并行发起网络请求，不等待回顶与下拉动画结束；
                        // 列表未在顶部时先保持刷新头不下拉，回顶途中不刹停：
                        // - 若回顶到达顶部时接口已返回：直接平滑停顶并就地换新，跳过多余下拉；
                        // - 若接口仍在拉取：把回顶末尾余速与余量无缝交接给 FullPagePullToRefresh 做短促惯性过冲，
                        //   速率连续且上方无卡片被实心区域裁切。
                        val refreshJob = refreshScope.launch {
                            try {
                                store.refresh(
                                    minimumSpinMillis = TopActionRefreshMinSpinMillis,
                                    minAfterBarrierMillis = RefreshPostSettleSpinMillis,
                                    waitBeforeCommit = { choreographyDone.await() },
                                    onResponseReady = { responseReady.complete(Unit) },
                                )
                            } finally {
                                responseReady.complete(Unit)
                                choreographyDone.complete(null)
                            }
                        }
                        try {
                            if (atTop) {
                                if (pull != null && store.refreshing) {
                                    pull.startRefreshWithMomentum(
                                        initialVelocityPxPerSec = 0f,
                                        maxDurationMillis = MomentumMaxDurationMillis,
                                    )
                                    waitForPullSettle(pull)
                                }
                                choreographyDone.complete(currentTimeMillis())
                            } else {
                                var exit = ScrollToTopMomentumExit.Zero
                                runProgrammaticScroll {
                                    exit = scrollToTopWithMomentumFor(page) { !responseReady.isCompleted }
                                }
                                if (deferPull && responseReady.isCompleted) {
                                    choreographyDone.complete(null)
                                    refreshJob.join()
                                } else {
                                    if (pull != null && store.refreshing) {
                                        pull.startRefreshWithMomentum(
                                            initialVelocityPxPerSec = exit.velocityPxPerSec,
                                            initialOffsetPx = exit.overflowPx,
                                            maxDurationMillis = MomentumMaxDurationMillis,
                                        )
                                    }
                                    if (deferPull && page in pullDeferred.indices) {
                                        pullDeferred[page] = false
                                    }
                                    if (pull != null && store.refreshing) {
                                        waitForPullSettle(pull)
                                    }
                                    choreographyDone.complete(currentTimeMillis())
                                }
                            }
                        } finally {
                            choreographyDone.complete(null)
                            if (deferPull && page in pullDeferred.indices) {
                                pullDeferred[page] = false
                            }
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        App.followEvents.collect { currentFollowStore.refresh() }
    }
    var lastFeedVersion by remember { mutableIntStateOf(App.feedVersion) }
    LaunchedEffect(App.feedVersion) {
        if (App.feedVersion > lastFeedVersion) {
            lastFeedVersion = App.feedVersion
            recommendStore.refresh()
        }
    }

    val activeListScrolling = isScrollingFor(pagerState.currentPage)
    if (PerfBenchHooks.enabled) {
        val currentPage = pagerState.currentPage
        val curListState = listStates.getOrNull(currentPage)
        val curStore = currentStores.getOrNull(currentPage)
        SideEffect {
            PerfBenchHooks.activeFeedListState = curListState
            PerfBenchHooks.activeFeedPagerState = pagerState
            PerfBenchHooks.pickDetailCandidate = {
                val items = curStore?.items.orEmpty()
                val allItems = currentStores.flatMap { it.items }
                val picked = items.firstOrNull { it.comments >= 8 && it.pics.isNotEmpty() }
                    ?: allItems.firstOrNull { it.comments >= 8 && it.pics.isNotEmpty() }
                    ?: items.firstOrNull { it.comments >= 5 }
                    ?: allItems.firstOrNull { it.comments >= 5 }
                    ?: items.firstOrNull()
                    ?: allItems.firstOrNull()
                picked?.let { it.id to it.mid }
            }
            PerfBenchHooks.pickImageCandidate = {
                val items = curStore?.items.orEmpty()
                items.firstOrNull { it.pics.isNotEmpty() }?.pics
            }
        }
    }
    ReportPaneScrolling(
        inDetailPane = false,
        active = pagerState.isScrollInProgress || activeListScrolling,
    )
    TrackScrollFramePerf(
        tag = "feed_pager",
        active = pagerState.isScrollInProgress,
        infoProvider = {
            "page=${pagerState.currentPage} offset=${(pagerState.currentPageOffsetFraction * 100).roundToInt()}% blur=${App.settings.blurEffects} wf=$isWaterfall"
        },
    )
    TrackScrollFramePerf(
        tag = "feed_list:${pagerState.currentPage}",
        active = !pagerState.isScrollInProgress && activeListScrolling,
        infoProvider = {
            val idx = firstIndexFor(pagerState.currentPage)
            val off = firstOffsetFor(pagerState.currentPage)
            "page=${pagerState.currentPage} idx=$idx:$off blur=${App.settings.blurEffects} wf=$isWaterfall"
        },
    )

    val feedVideoRouteActive = LocalFeedVideoRouteActive.current
    val bannerEnabled = App.isSettingsReady() && App.settings.showFeedRefreshCountBanner
    val activePage = pagerState.currentPage
    val activeStore = stores.getOrNull(activePage)
    val activeIsMessages = activePage in messageTabIndices
    val seenNoticeSeqs = remember { HashMap<FeedStore, Long>() }
    var lastBannerPage by remember { mutableIntStateOf(activePage) }
    var bannerVisible by remember { mutableStateOf(false) }
    var bannerCount by remember { mutableIntStateOf(0) }
    var bannerEventId by remember { mutableLongStateOf(0L) }
    val noticeSnapshot = stores.map { it to it.refreshNotice }

    LaunchedEffect(noticeSnapshot, activePage, activeIsMessages, bannerEnabled) {
        if (lastBannerPage != activePage) {
            lastBannerPage = activePage
            bannerVisible = false
        }
        if (!bannerEnabled || activeIsMessages) {
            bannerVisible = false
        }
        for ((store, notice) in noticeSnapshot) {
            val latestSeq = notice?.seq ?: 0L
            val seenSeq = seenNoticeSeqs[store]
            if (seenSeq == null) {
                seenNoticeSeqs[store] = latestSeq
                continue
            }
            if (latestSeq > seenSeq) {
                seenNoticeSeqs[store] = latestSeq
                val count = notice?.count ?: 0
                if (shouldShowFeedRefreshBanner(
                        enabled = bannerEnabled,
                        newCount = count,
                        isActivePage = store === activeStore,
                        isMessagesPage = activeIsMessages,
                    )
                ) {
                    bannerCount = count
                    bannerEventId++
                    bannerVisible = true
                }
            }
        }
    }
    LaunchedEffect(bannerEventId) {
        if (bannerEventId <= 0L) return@LaunchedEffect
        delay(FeedRefreshCountBannerDurationMillis)
        bannerVisible = false
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = (stores.size - 1).coerceIn(1, 2),
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            val store = stores.getOrNull(page) ?: return@HorizontalPager
            val emptyText = emptyTexts.getOrNull(page).orEmpty()
            val listState = listStates.getOrNull(page) ?: return@HorizontalPager
            val gridState = gridStates.getOrNull(page) ?: return@HorizontalPager
            val isMessagesPage = page in messageTabIndices
            if (useGridFor(page)) {
                BindScrollToTop(gridState, enabled = page == pagerState.settledPage)
            } else {
                BindScrollToTop(listState, enabled = page == pagerState.settledPage)
            }
            CompositionLocalProvider(
                LocalFeedVideoRouteActive provides (feedVideoRouteActive && page == pagerState.settledPage && !isMessagesPage),
            ) {
                if (isMessagesPage) {
                    if (guest) {
                        LocalMessagesPlaceholder(nav = nav, topInset = topInset)
                    } else {
                        val effectiveMessagesState = messagesState ?: remember { MessagesTabState() }
                        MessagesAggregateContent(
                            nav = nav,
                            state = effectiveMessagesState,
                            listState = listState,
                            topInset = topInset,
                            listTopPadding = topInset + 16.dp,
                            bottomPadding = (if (verticalRailActive) 16.dp else 96.dp) + navBottomPadding(),
                            active = page == pagerState.settledPage,
                            refreshEvents = embeddedMessagesRefresh,
                            onPullState = { if (page < pullStates.size) pullStates[page] = it },
                            testTag = "feed_tab_messages_aggregate",
                        )
                    }
                } else {
                    TimelinePage(
                        nav = nav,
                        store = store,
                        page = page,
                        topInset = topInset,
                        emptyText = emptyText,
                        listState = listState,
                        gridState = gridState,
                        isWaterfall = isWaterfall,
                        waterfallColumns = waterfallColumns,
                        memory = pageMemory.getOrNull(page) ?: return@CompositionLocalProvider,
                        onPullState = { if (page < pullStates.size) pullStates[page] = it },
                        deferPullVisual = pullDeferred.getOrElse(page) { false },
                        isActivePage = page == pagerState.settledPage,
                    )
                }
            }
        }
        FeedRefreshCountBanner(
            visible = bannerVisible,
            count = bannerCount,
            topInset = topInset,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

@Composable
private fun FeedRefreshCountBanner(
    visible: Boolean,
    count: Int,
    topInset: Dp,
    modifier: Modifier = Modifier,
) {
    val safe = rememberHorizontalSafePadding()
    val layoutDirection = LocalLayoutDirection.current
    val squircleEnabled = isSquircleEnabled()
    val pillShape = remember(squircleEnabled) {
        CapsuleOutlineShape(cornerRadius = 18.dp, squircleEnabled = squircleEnabled)
    }
    val scheme = COUITheme.colorScheme
    // 复用主题强调色与对应前景对比色，在浅色、深色及纯黑模式下保持清晰可读。
    val containerColor = scheme.primary.copy(alpha = scheme.primary.alpha * 0.92f)
    val contentColor = scheme.onPrimary
    val borderColor = contentColor.copy(alpha = contentColor.alpha * 0.16f)

    Box(
        modifier = modifier
            .padding(top = topInset)
            .fillMaxWidth()
            .clipToBounds(),
        contentAlignment = Alignment.TopCenter,
    ) {
        AnimatedVisibility(
            visible = visible && count > 0,
            enter = slideInVertically(
                animationSpec = tween(260, easing = COUIOutEase),
                initialOffsetY = { -it },
            ) + fadeIn(animationSpec = tween(200, easing = COUIOutEase)),
            exit = slideOutVertically(
                animationSpec = tween(200, easing = COUIInEase),
                targetOffsetY = { -it },
            ) + fadeOut(animationSpec = tween(160, easing = COUIInEase)),
        ) {
            Box(
                modifier = Modifier.padding(
                    top = 10.dp,
                    bottom = 12.dp,
                    start = 16.dp + safe.calculateLeftPadding(layoutDirection),
                    end = 16.dp + safe.calculateRightPadding(layoutDirection),
                ),
            ) {
                Row(
                    modifier = Modifier
                        .dropShadow(pillShape) {
                            val shadow = ChipTabDefaults.CheckedShadow
                            radius = shadow.radius.toPx()
                            color = shadow.color
                            offset = Offset(shadow.offset.x.toPx(), shadow.offset.y.toPx())
                            alpha = shadow.alpha
                        }
                        .clip(pillShape)
                        .background(containerColor, pillShape)
                        .border(0.5.dp, borderColor, pillShape)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .testTag("feed_refresh_count_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = formatFeedRefreshCountText(count),
                        color = contentColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun SyncDeletedStatuses(store: FeedStore) {
    val version = App.repo.deletedVersion
    LaunchedEffect(store, version) {
        if (App.repo.deletedStatusIds.isNotEmpty()) {
            store.removeDeleted(App.repo.deletedStatusIds)
        }
    }
    SyncLikedStatuses(store)
}

@Composable
fun SyncDeletedStatuses(items: SnapshotStateList<Status>) {
    val version = App.repo.deletedVersion
    LaunchedEffect(items, version) {
        val deleted = App.repo.deletedStatusIds
        if (deleted.isNotEmpty()) {
            items.removeAll { it.id in deleted || (it.mid.isNotBlank() && it.mid in deleted) }
        }
    }
    SyncLikedStatuses(items)
}

@Composable
fun SyncLikedStatuses(store: FeedStore) {
    val version = App.repo.likeVersion
    LaunchedEffect(store, version) {
        store.syncLikedStatuses(App.repo.statusLikeEvents)
    }
}

@Composable
fun SyncLikedStatuses(vararg lists: SnapshotStateList<Status>) {
    val version = App.repo.likeVersion
    var appliedSeq by remember(*lists) { mutableLongStateOf(App.repo.currentLikeSeq()) }
    LaunchedEffect(*lists, version) {
        val events = App.repo.statusLikeEvents
        if (events.isEmpty()) return@LaunchedEffect
        var maxSeq = appliedSeq
        for (items in lists) {
            maxSeq = maxOf(maxSeq, applyLikeEventsToList(items, events, appliedSeq))
        }
        if (maxSeq > appliedSeq) appliedSeq = maxSeq
    }
}

private fun applyLikeEventsToList(
    items: MutableList<Status>,
    events: Map<String, com.cobo.app.data.Repo.StatusLikeEvent>,
    sinceSeq: Long,
): Long {
    var maxSeq = sinceSeq
    for (idx in items.indices) {
        val current = items[idx]
        val event = events[current.id]?.takeIf { it.seq > sinceSeq }
        val retweet = current.retweeted
        val retweetEvent = retweet?.let { rt -> events[rt.id]?.takeIf { it.seq > sinceSeq } }
        if (event == null && retweetEvent == null) continue
        if (event != null && event.seq > maxSeq) maxSeq = event.seq
        if (retweetEvent != null && retweetEvent.seq > maxSeq) maxSeq = retweetEvent.seq
        val nextRetweeted = if (retweetEvent != null) {
            retweet.copy(
                liked = retweetEvent.liked,
                attitudes = retweetEvent.attitudes,
            )
        } else {
            retweet
        }
        items[idx] = current.copy(
            liked = event?.liked ?: current.liked,
            attitudes = event?.attitudes ?: current.attitudes,
            retweeted = nextRetweeted,
        )
    }
    return maxOf(maxSeq, events.values.maxOfOrNull { it.seq } ?: maxSeq)
}

@Composable
private fun TimelinePage(
    nav: NavState,
    store: FeedStore,
    page: Int,
    topInset: Dp,
    emptyText: String,
    listState: LazyListState,
    gridState: LazyStaggeredGridState,
    isWaterfall: Boolean,
    waterfallColumns: Int,
    memory: PageMemory,
    onPullState: (FullPagePullToRefreshState) -> Unit,
    deferPullVisual: Boolean = false,
    isActivePage: Boolean = true,
) {
    val scope = rememberCoroutineScope()
    val pullState = rememberFullPagePullToRefreshState()
    val filterRules = ContentFilters.rules
    val selfUid = App.repo.session?.uid
    val rawEntries = store.entries()
    val liveEntries = rawEntries.filter { entry ->
        entry !is FeedEntry.Post ||
            !shouldFilterStatus(entry.status, filterRules, FilterSurface.Feed, selfUid)
    }
    val liveHasRawPosts = rawEntries.any { it is FeedEntry.Post }

    val listAlpha = remember(store) { Animatable(1f) }
    var frozenSwap by remember(store) { mutableStateOf<Pair<List<FeedEntry>, Boolean>?>(null) }
    val lastLiveSnapshot = remember(store) { RenderedEntriesSnapshot() }

    val pendingSwap = memory.store === store &&
        store.refreshSwapGeneration > memory.swapGeneration &&
        memory.seen &&
        lastLiveSnapshot.entries.isNotEmpty()

    val activeFrozen = frozenSwap
    val (entries, rawHasPosts) = when {
        activeFrozen != null -> activeFrozen
        pendingSwap -> lastLiveSnapshot.entries to lastLiveSnapshot.hasRawPosts
        else -> liveEntries to liveHasRawPosts
    }

    if (activeFrozen == null && !pendingSwap) {
        SideEffect {
            lastLiveSnapshot.entries = liveEntries
            lastLiveSnapshot.hasRawPosts = liveHasRawPosts
        }
    }

    LaunchedEffect(pullState) { onPullState(pullState) }

    // 横竖屏在单列与瀑布流之间切换时，同步首条可见索引，避免切横屏/竖屏回到列表顶部。
    var wasWaterfall by remember(store) { mutableStateOf(isWaterfall) }
    LaunchedEffect(store, isWaterfall) {
        if (isWaterfall != wasWaterfall) {
            if (isWaterfall) {
                gridState.scrollToItem(
                    listState.firstVisibleItemIndex.coerceAtLeast(0),
                    listState.firstVisibleItemScrollOffset.coerceAtLeast(0),
                )
            } else {
                listState.scrollToItem(
                    gridState.firstVisibleItemIndex.coerceAtLeast(0),
                    gridState.firstVisibleItemScrollOffset.coerceAtLeast(0),
                )
            }
            wasWaterfall = isWaterfall
        }
    }

    LaunchedEffect(store) {
        val previous = memory.store
        memory.store = store
        // 滑走会把整页拆掉，滑回来是重新组合；位置记在 LazyListState / LazyStaggeredGridState 里，
        // 只有这一格换成了别的流（换筛选）才该从头来。
        if (previous !== store) {
            memory.generation = store.generation
            memory.swapGeneration = store.refreshSwapGeneration
            memory.seen = store.loaded
            memory.returnAnchor = null
            if (previous != null) {
                // 使用非挂起的 requestScrollToItem，避免单列模式下未挂载的 gridState.scrollToItem
                // 一直等待首次布局而卡死，导致后续 store.loadInitial() 永远不被执行。
                listState.requestScrollToItem(0)
                gridState.requestScrollToItem(0)
            }
        }
        store.ensureLoadedIfEmpty()
    }
    // 刷新出新内容时，先让旧列表原地淡出，在完全透明时换上新批次并回到第一条，再淡入。
    // 这样既不会在顶上闪现新旧混排，也不影响倒序阅读时的原地增量插入。
    LaunchedEffect(store, store.refreshSwapGeneration, isWaterfall) {
        if (memory.store === store && store.refreshSwapGeneration > memory.swapGeneration) {
            val canSwapFade = memory.seen && lastLiveSnapshot.entries.isNotEmpty()
            if (canSwapFade) {
                if (frozenSwap == null) {
                    frozenSwap = lastLiveSnapshot.entries to lastLiveSnapshot.hasRawPosts
                }
                listAlpha.animateTo(0f, tween(SwapFadeOutMillis))
                memory.swapGeneration = store.refreshSwapGeneration
                memory.generation = store.generation
                memory.returnAnchor = null
                memory.seen = true
                frozenSwap = null
                if (isWaterfall) {
                    gridState.scrollToItem(0)
                    withFrameNanos { }
                    if (gridState.firstVisibleItemIndex != 0 || gridState.firstVisibleItemScrollOffset != 0) {
                        gridState.scrollToItem(0)
                    }
                } else {
                    listState.scrollToItem(0)
                    withFrameNanos { }
                    if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                        listState.scrollToItem(0)
                    }
                }
                listAlpha.animateTo(1f, tween(SwapFadeInMillis))
            } else {
                memory.swapGeneration = store.refreshSwapGeneration
                memory.generation = store.generation
                memory.returnAnchor = null
                frozenSwap = null
                if (memory.seen) {
                    if (isWaterfall) gridState.scrollToItem(0) else listState.scrollToItem(0)
                }
                listAlpha.snapTo(1f)
            }
        }
    }
    // Every completed load of a fresh page lands the reader on the first card, including a
    // refresh started from the bottom accessory while scrolled deep in the list. 滑回来时
    // generation 没变，位置要留着，不能跟着再回一次顶。
    LaunchedEffect(store.generation, isWaterfall) {
        if (store.generation > memory.generation) {
            if (memory.store === store &&
                store.refreshSwapGeneration > memory.swapGeneration &&
                memory.seen &&
                lastLiveSnapshot.entries.isNotEmpty()
            ) {
                return@LaunchedEffect
            }
            memory.generation = store.generation
            memory.returnAnchor = null
            // 第一次装载不算刷新：这一页要么本来就停在第一条，要么刚被顶到模糊的下沿，
            // 两种位置都不该再被拉回顶部。
            if (memory.seen) {
                if (isWaterfall) gridState.smoothScrollToTop() else listState.smoothScrollToTop()
            }
            memory.seen = true
        }
    }
    SyncDeletedStatuses(store)
    LaunchedEffect(store.gapRestoreGeneration, isWaterfall) {
        val restore = store.takePendingGapRestore() ?: return@LaunchedEffect
        val total = store.entryCount()
        if (restore.targetIndex in 0 until total) {
            if (isWaterfall) {
                gridState.scrollToItem(restore.targetIndex, 0)
                gridState.scrollBy(-restore.itemOffset.toFloat())
            } else {
                listState.scrollToItem(restore.targetIndex, 0)
                listState.scrollBy(-restore.itemOffset.toFloat())
            }
        }
    }
    LaunchedEffect(listState, gridState, isWaterfall, store) {
        snapshotFlow {
            val (last, total) = if (isWaterfall) {
                val info = gridState.layoutInfo
                (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
            } else {
                val info = listState.layoutInfo
                (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
            }
            val canLoadMore = !store.loading &&
                !store.refreshing &&
                !store.end &&
                !store.loadMorePaused &&
                store.sinceId != null &&
                store.error == null
            Triple(last, total, canLoadMore)
        }.collect { (last, total, canLoadMore) ->
            if (canLoadMore && total > 0 && last >= total - 2 && store.items.isNotEmpty()) {
                store.loadMore()
            }
        }
    }
    // 快照恢复之后落回上次停下的那张卡片。只落一次：之后的位置归 LazyListState / LazyStaggeredGridState 自己管。
    // 落位之前不能开始记位置：那一刻列表还是空的，(0,0) 会把存档里的位置直接盖掉。
    var scrollReady by remember(store) { mutableStateOf(false) }
    LaunchedEffect(store, store.loaded) {
        if (!store.loaded) return@LaunchedEffect
        // 从快照填回来的列表算「已经看过」：下一次刷新要回到顶部，不能把人留在旧位置上。
        if (store.resumed) memory.seen = true
        val target = store.takePendingScroll()
        if (target != null) {
            val last = store.entryCount() - 1
            if (last >= 0) {
                val clamped = target.first.coerceIn(0, last)
                if (isWaterfall) {
                    gridState.scrollToItem(clamped, target.second)
                } else {
                    listState.scrollToItem(clamped, target.second)
                }
            }
        }
        scrollReady = true
    }
    // 停在哪要记住：进程被杀或切换账号后再回来，快照填好就直接落到这里。滚动中不写，停稳一会儿再写，
    // 离开页面或切换账号时立刻补写一次，避免刚停下来就切号丢失位置。
    val scrollOwner = remember(store) { store.owner() }
    val seenOwner = store.owner()
    val seenClearVersion = if (App.isRecommendSeenReady()) App.recommendSeen.clearVersion else 0
    val seenTrackingActive = store.tracksSeen && store.isSeenFilterActive() && isActivePage
    val trackedEnterAt = remember(store, seenOwner, seenClearVersion) { HashMap<String, Long>() }
    val recordedSeenIds = remember(store, seenOwner, seenClearVersion) { HashSet<String>() }
    val pendingSeenFlush = remember(store, seenOwner, seenClearVersion) { LinkedHashSet<String>() }
    val currentPostIds by remember(store) {
        derivedStateOf { store.items.mapTo(HashSet()) { it.id } }
    }
    LaunchedEffect(listState, gridState, isWaterfall, store, seenOwner, seenClearVersion, seenTrackingActive) {
        if (!seenTrackingActive) {
            trackedEnterAt.clear()
            return@LaunchedEffect
        }
        snapshotFlow {
            val postIds = currentPostIds
            if (isWaterfall) {
                gridState.layoutInfo.visibleItemsInfo
                    .mapNotNull { info -> (info.key as? String)?.takeIf { it in postIds } }
                    .toSet()
            } else {
                listState.layoutInfo.visibleItemsInfo
                    .mapNotNull { info -> (info.key as? String)?.takeIf { it in postIds } }
                    .toSet()
            }
        }.collectLatest { visibleIds ->
            val now = currentTimeMillis()
            val newlyReady = evaluateDwellSeenIds(visibleIds, trackedEnterAt, now, RecommendSeenDwellMillis)
                .filter { recordedSeenIds.add(it) }
            pendingSeenFlush.addAll(newlyReady)
            if (visibleIds.isNotEmpty()) {
                delay(RecommendSeenDwellMillis)
                val afterDelay = evaluateDwellSeenIds(
                    visibleIds,
                    trackedEnterAt,
                    currentTimeMillis(),
                    RecommendSeenDwellMillis,
                ).filter { recordedSeenIds.add(it) }
                pendingSeenFlush.addAll(afterDelay)
            }
            if (pendingSeenFlush.isNotEmpty()) {
                val batch = pendingSeenFlush.toList()
                pendingSeenFlush.clear()
                store.markSeenBatch(batch)
            }
        }
    }
    DisposableEffect(store, seenOwner, seenClearVersion, seenTrackingActive) {
        onDispose {
            // 直接使用进入本 Effect 时捕获的 seenTrackingActive（旧值），
            // 避免切走推荐页时被 rememberUpdatedState 提前改写为 false 而跳过补写。
            val now = currentTimeMillis()
            if (seenTrackingActive && trackedEnterAt.isNotEmpty()) {
                val flushedOnExit = evaluateDwellSeenIds(emptySet(), trackedEnterAt, now, RecommendSeenDwellMillis)
                    .filter { recordedSeenIds.add(it) }
                pendingSeenFlush.addAll(flushedOnExit)
            }
            if (pendingSeenFlush.isNotEmpty()) {
                val batch = pendingSeenFlush.toList()
                pendingSeenFlush.clear()
                store.markSeenDetached(batch)
            }
        }
    }
    LaunchedEffect(listState, gridState, isWaterfall, store, scrollReady, scrollOwner) {
        if (!store.resumable || !scrollReady) return@LaunchedEffect
        snapshotFlow {
            if (isWaterfall) {
                Triple(
                    gridState.firstVisibleItemIndex,
                    gridState.firstVisibleItemScrollOffset,
                    gridState.isScrollInProgress,
                )
            } else {
                Triple(
                    listState.firstVisibleItemIndex,
                    listState.firstVisibleItemScrollOffset,
                    listState.isScrollInProgress,
                )
            }
        }.collectLatest { (index, offset, scrolling) ->
            if (scrolling) return@collectLatest
            delay(ScrollSaveDelayMillis)
            App.settings.applyFeedScroll(scrollOwner, store.key, index, offset)
        }
    }
    DisposableEffect(listState, gridState, isWaterfall, store, scrollReady, scrollOwner) {
        onDispose {
            if (store.resumable && scrollReady) {
                val index = if (isWaterfall) gridState.firstVisibleItemIndex else listState.firstVisibleItemIndex
                val offset = if (isWaterfall) gridState.firstVisibleItemScrollOffset else listState.firstVisibleItemScrollOffset
                App.settings.applyFeedScroll(scrollOwner, store.key, index, offset)
            }
        }
    }

    var pendingReleaseSettle by remember(store) { mutableStateOf<CompletableDeferred<Long>?>(null) }
    DisposableEffect(store) {
        onDispose {
            pendingReleaseSettle?.complete(currentTimeMillis())
            pendingReleaseSettle = null
        }
    }

    val isAtTop by remember(listState, gridState, isWaterfall) {
        derivedStateOf {
            if (isWaterfall) {
                isFeedAtTop(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset)
            } else {
                isFeedAtTop(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
            }
        }
    }
    val showPullRefresh = shouldShowPullRefreshIndicator(
        storeRefreshing = store.refreshing,
        atTop = isAtTop,
        pullActive = pullState.refreshState == FullPageRefreshState.Refreshing,
        deferPullVisual = deferPullVisual,
    )

    CoboFullPagePullToRefresh(
        isRefreshing = showPullRefresh,
        onRefresh = {
            val settled = CompletableDeferred<Long>()
            pendingReleaseSettle?.complete(currentTimeMillis())
            pendingReleaseSettle = settled
            scope.launch {
                try {
                    store.refresh(
                        minimumSpinMillis = GestureRefreshMinSpinMillis,
                        minAfterBarrierMillis = RefreshPostSettleSpinMillis,
                        waitBeforeCommit = { settled.await() },
                    )
                } finally {
                    settled.complete(currentTimeMillis())
                    if (pendingReleaseSettle === settled) {
                        pendingReleaseSettle = null
                    }
                }
            }
        },
        onSettled = {
            pendingReleaseSettle?.complete(currentTimeMillis())
            pendingReleaseSettle = null
        },
        modifier = Modifier.fillMaxSize().testTag("feed_page_$page"),
        state = pullState,
        contentPadding = PaddingValues(top = topInset),
        colors = fullPagePullToRefreshColors(
            backgroundColor = if (LocalFeedWallpaperActive.current) Color.Transparent else pageContainerColor(),
        ),
        refreshTexts = FullPageRefreshTexts,
        completeHoldDurationMillis = FullPageRefreshHoldMillis,
    ) {
        val feedCardFrame = App.settings.feedCardFrame
        val showEmpty = activeFrozen == null && !pendingSwap && store.items.isEmpty()
        val showFilteredEmpty = rawHasPosts && entries.none { it is FeedEntry.Post }
        val showFooter = activeFrozen != null || pendingSwap || store.items.isNotEmpty()

        if (isWaterfall) {
            val divisionGap = LocalActiveDivisionGap.current
            val gridSpacing = if (divisionGap != null && waterfallColumns == 2) {
                (divisionGap.second - divisionGap.first).coerceAtLeast(10f).dp
            } else if (waterfallColumns >= 3) 8.dp else 10.dp
            val verticalRailActive = LocalVerticalRailActive.current
            val layoutDirection = LocalLayoutDirection.current
            val horizontalPadding = if (waterfallColumns <= 1) {
                rememberSingleColumnHorizontalPadding()
            } else {
                val safe = rememberHorizontalSafePadding()
                PaddingValues(
                    start = safe.calculateLeftPadding(layoutDirection) + 12.dp,
                    end = safe.calculateRightPadding(layoutDirection) + 12.dp,
                )
            }
            val effectiveKeepFrame = feedCardFrame || waterfallColumns >= 2
            val compactCards = waterfallColumns >= 3
            val pinchZoomEnabled = App.settings.pinchZoomEnabled
            PinchColumnsContainer(
                enabled = true,
                columns = waterfallColumns,
                onColumnsChange = App.settings::applyLandscapeFeedColumns,
                scrollableState = gridState,
                hudTopOffset = topInset + 16.dp,
                modifier = Modifier.fillMaxSize(),
            ) {
                val placementSpec = rememberPinchReflowPlacementSpec()
                LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(waterfallColumns),
                    state = gridState,
                    modifier = Modifier
                        .fillMaxSize()
                        .scrollEndHaptic()
                        .overScrollVertical()
                        .graphicsLayer { alpha = listAlpha.value }
                        .testTag("feed_waterfall_$page"),
                    contentPadding = PaddingValues(
                        start = horizontalPadding.calculateLeftPadding(layoutDirection),
                        top = topInset + 16.dp,
                        end = horizontalPadding.calculateRightPadding(layoutDirection),
                        bottom = (if (verticalRailActive) 16.dp else 96.dp) + navBottomPadding(),
                    ),
                    horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                    verticalItemSpacing = 8.dp,
                ) {
                    if (showEmpty) {
                        item(key = "empty_state", span = StaggeredGridItemSpan.FullLine) {
                            FeedEmptyOrErrorBlock(store = store, emptyText = emptyText, scope = scope)
                        }
                    }
                    if (showFilteredEmpty) {
                        item(key = "filtered_empty", span = StaggeredGridItemSpan.FullLine) {
                            EmptyState("当前页微博均已被屏蔽规则隐藏")
                        }
                    }
                    staggeredItemsIndexed(
                        items = entries,
                        key = { _, entry -> entry.key },
                        contentType = { _, entry -> entry.contentTypeName() },
                        span = { _, entry ->
                            when (entry) {
                                is FeedEntry.Gap, is FeedEntry.ReadMarker -> StaggeredGridItemSpan.FullLine
                                is FeedEntry.Post -> StaggeredGridItemSpan.SingleLane
                            }
                        },
                    ) { entryIndex, entry ->
                        val itemContent: @Composable () -> Unit = {
                            TimelineEntryItem(
                                entry = entry,
                                entryIndex = entryIndex,
                                entries = entries,
                                store = store,
                                nav = nav,
                                scope = scope,
                                feedCardFrame = effectiveKeepFrame,
                                compact = compactCards,
                                recordedSeenIds = recordedSeenIds,
                                listState = null,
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
                                        index = entryIndex,
                                        itemKey = entry.key,
                                    ),
                            ) {
                                itemContent()
                            }
                        } else {
                            itemContent()
                        }
                    }
                    if (showFooter) {
                        item(key = "footer", span = StaggeredGridItemSpan.FullLine) {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                FeedFooterBlock(
                                    store = store,
                                    onLoadMore = { scope.launch { store.loadMore() } },
                                    onRefresh = { scope.launch { store.refresh() } },
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val safe = rememberHorizontalSafePadding()
            val verticalRailActive = LocalVerticalRailActive.current
            val layoutDirection = LocalLayoutDirection.current
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .graphicsLayer { alpha = listAlpha.value },
                contentPadding = PaddingValues(
                    start = 12.dp + safe.calculateLeftPadding(layoutDirection),
                    top = topInset + 16.dp,
                    end = 12.dp + safe.calculateRightPadding(layoutDirection),
                    bottom = (if (verticalRailActive) 16.dp else 96.dp) + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(if (feedCardFrame) 8.dp else 0.dp),
            ) {
                if (showEmpty) {
                    item { FeedEmptyOrErrorBlock(store = store, emptyText = emptyText, scope = scope) }
                }
                if (showFilteredEmpty) {
                    item(key = "filtered_empty") { EmptyState("当前页微博均已被屏蔽规则隐藏") }
                }
                itemsIndexed(
                    items = entries,
                    key = { _, entry -> entry.key },
                    contentType = { _, entry -> entry.contentTypeName() },
                ) { entryIndex, entry ->
                    TimelineEntryItem(
                        entry = entry,
                        entryIndex = entryIndex,
                        entries = entries,
                        store = store,
                        nav = nav,
                        scope = scope,
                        feedCardFrame = feedCardFrame,
                        compact = false,
                        recordedSeenIds = recordedSeenIds,
                        listState = listState,
                        gridState = null,
                    )
                }
                if (showFooter) {
                    item {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            FeedFooterBlock(
                                store = store,
                                onLoadMore = { scope.launch { store.loadMore() } },
                                onRefresh = { scope.launch { store.refresh() } },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun FeedEntry.contentTypeName(): String = when (this) {
    is FeedEntry.Gap -> "gap"
    is FeedEntry.ReadMarker -> "read_marker"
    is FeedEntry.Post -> "post"
}

@Composable
private fun FeedEmptyOrErrorBlock(
    store: FeedStore,
    emptyText: String,
    scope: CoroutineScope,
) {
    when {
        store.refreshing -> LoadingState()
        store.error != null -> ErrorState(store.error!!) {
            scope.launch { store.refresh() }
        }
        store.loaded && !store.end && store.sinceId != null -> {
            if (store.loading) {
                LoadingState()
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    EmptyState(emptyText)
                    TextButton(
                        text = if (store.loadMorePaused) "未发现新内容，轻点继续加载" else "轻点继续加载",
                        onClick = { scope.launch { store.loadMore() } },
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
        }
        store.loaded -> EmptyState(emptyText)
        else -> LoadingState()
    }
}

@Composable
private fun FeedFooterBlock(
    store: FeedStore,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
) {
    when {
        store.loading -> LoadingState()
        store.error != null -> ErrorState(store.error!!, onRetry = onLoadMore)
        store.end -> Text(
            text = "没有更多了",
            color = COUITheme.colorScheme.onSurfaceSecondary,
            fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 16.dp),
        )
        store.sinceId != null -> TextButton(
            text = if (store.loadMorePaused) "未发现新内容，轻点继续加载" else "轻点继续加载",
            onClick = onLoadMore,
            modifier = Modifier.padding(vertical = 8.dp),
        )
        else -> TextButton(
            text = "轻点重新加载",
            onClick = onRefresh,
            modifier = Modifier.padding(vertical = 8.dp),
        )
    }
}

@Composable
private fun TimelineEntryItem(
    entry: FeedEntry,
    entryIndex: Int,
    entries: List<FeedEntry>,
    store: FeedStore,
    nav: NavState,
    scope: CoroutineScope,
    feedCardFrame: Boolean,
    compact: Boolean,
    recordedSeenIds: MutableSet<String>,
    listState: LazyListState?,
    gridState: LazyStaggeredGridState?,
) {
    when (entry) {
        is FeedEntry.Gap -> {
            FeedGapCard(
                gap = entry.gap,
                modifier = if (feedCardFrame) Modifier else Modifier.padding(vertical = 6.dp),
                onClick = { scope.launch { store.loadGap(entry.gap.id) } },
            )
        }
        is FeedEntry.ReadMarker -> {
            FeedReadMarker(
                keepFrame = feedCardFrame,
                refreshing = store.refreshing,
                onClick = { scope.launch { store.refresh() } },
            )
        }
        is FeedEntry.Post -> {
            val status = entry.status
            val index = entry.statusIndex
            val origin = rememberExpandOrigin()
            val topBar = LocalTopBarBounds.current
            val bottomBar = LocalBottomBarBounds.current
            val showDivider = if (gridState == null && !feedCardFrame) {
                var nextEntry: FeedEntry? = null
                for (i in (entryIndex + 1) until entries.size) {
                    val candidate = entries[i]
                    if (candidate !is FeedEntry.Post || !App.repo.isDeleted(candidate.status.id)) {
                        nextEntry = candidate
                        break
                    }
                }
                nextEntry is FeedEntry.Post
            } else {
                false
            }
            // Hand the card's list/grid and bars to the origin so a return can lift the row out from
            // under either the top bar or the floating bottom bar instead of drawing over them.
            SideEffect {
                if (gridState != null) {
                    origin.attachToGridRow(gridState, status.id, topBar, bottomBar)
                } else {
                    origin.attachToRow(listState, status.id, topBar, bottomBar)
                }
                origin.originKey = "card:${status.id}"
            }
            if (PerfBenchHooks.enabled && index == 0) {
                PerfBenchHooks.sampleExpandTarget = Triple(status.id, status.mid, origin)
            }
            val recordInteractionSeen: () -> Unit = {
                if (store.tracksSeen && store.isSeenFilterActive() && recordedSeenIds.add(status.id)) {
                    store.markSeenDetached(listOf(status.id))
                }
            }
            StatusCard(
                status = status,
                modifier = Modifier.expandOrigin(origin).testTag("feed_card_$index"),
                onOpen = {
                    recordInteractionSeen()
                    nav.push(Route.Detail(status.id, status.mid, store.readOnly), origin)
                },
                onUser = { nav.push(Route.Profile(it.id)) },
                onImage = { pics, i ->
                    recordInteractionSeen()
                    nav.push(Route.Images(pics, i), origin)
                },
                onVideo = {
                    recordInteractionSeen()
                    nav.push(Route.Video(it.url, it.title, it.isLive, it.fid, it.statusId, it.cover))
                },
                onLike = {
                    recordInteractionSeen()
                    scope.launch { store.like(index) }
                },
                onRepost = {
                    recordInteractionSeen()
                    nav.push(
                        Route.Detail(status.id, status.mid, store.readOnly, DetailInitialSection.Reposts),
                        origin,
                    )
                },
                onComment = {
                    recordInteractionSeen()
                    if (!App.maybeOpenQuickCommentComposer(status, readOnly = store.readOnly)) {
                        nav.push(
                            Route.Detail(status.id, status.mid, store.readOnly, DetailInitialSection.Comments),
                            origin,
                        )
                    }
                },
                compact = compact,
                actionsEnabled = !store.readOnly,
                onNotInterested = if (store.tracksSeen && !store.readOnly && !App.repo.guest && App.repo.isClientChannel()) {
                    {
                        scope.launch {
                            runCatching {
                                App.repo.submitNotInterested(status)
                            }.onSuccess {
                                store.removeById(status.id)
                                App.toast("已减少此类内容推荐")
                            }.onFailure { err ->
                                App.toast(err.message?.takeIf { it.isNotBlank() } ?: "提交反馈失败")
                            }
                        }
                    }
                } else {
                    null
                },
                onOpenQuoted = { quoted, quotedOrigin ->
                    recordInteractionSeen()
                    if (gridState != null) {
                        quotedOrigin.attachToGridRow(gridState, status.id, topBar, bottomBar)
                    } else {
                        quotedOrigin.attachToRow(listState, status.id, topBar, bottomBar)
                    }
                    nav.push(Route.Detail(quoted.id, quoted.mid, store.readOnly), quotedOrigin)
                },
                keepFrame = feedCardFrame,
                showBottomDivider = showDivider,
            )
        }
    }
}

@Composable
private fun FeedGapCard(
    gap: FeedGap,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    CoboFeedCardSurface(
        modifier = modifier.fillMaxWidth().testTag("feed_gap_${gap.id}"),
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        onClick = if (gap.loading) null else onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (gap.loading) {
                CoboRefreshSpinner(size = 16.dp, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "正在加载中间未读微博…",
                    color = scheme.onSurfaceSecondary,
                    fontSize = 13.sp,
                )
            } else if (gap.error != null) {
                Text(
                    text = "加载失败（${gap.error}），点击重试",
                    color = scheme.error,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            } else {
                val label = if (gap.loadedCount > 0) {
                    "已补拉 ${gap.loadedCount} 条 · 点击继续加载未读微博"
                } else {
                    "点击加载中间未读微博"
                }
                Text(
                    text = label,
                    color = scheme.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

/**
 * 「上次阅读到这里，点击刷新」分割标记：
 * - 关闭首页卡片外框时：复刻 Share 的直线分割样式（左右横线 + 居中文字，无外框）。
 * - 开启首页卡片外框时：套一层单行 Card 外框，仅居中显示文字。
 */
@Composable
private fun FeedReadMarker(
    keepFrame: Boolean,
    refreshing: Boolean,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val markerModifier = Modifier.fillMaxWidth().testTag("feed_read_marker")
    if (keepFrame) {
        CoboFeedCardSurface(
            modifier = markerModifier,
            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            onClick = if (refreshing) null else onClick,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (refreshing) {
                    CoboRefreshSpinner(size = 16.dp, strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "正在刷新…",
                        color = scheme.onSurfaceSecondary,
                        fontSize = 13.sp,
                    )
                } else {
                    Text(
                        text = "上次阅读到这里，点击刷新",
                        color = scheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    } else {
        val lineColor = scheme.primary.copy(alpha = 0.65f)
        Row(
            modifier = markerModifier
                .clickable(enabled = !refreshing, onClick = onClick)
                .padding(horizontal = 4.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).height(1.dp).background(lineColor))
            Spacer(Modifier.width(12.dp))
            if (refreshing) {
                CoboRefreshSpinner(size = 14.dp, strokeWidth = 1.8.dp)
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "正在刷新…",
                    color = scheme.onSurfaceSecondary,
                    fontSize = 13.sp,
                )
            } else {
                Text(
                    text = "上次阅读到这里，点击刷新",
                    color = scheme.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.weight(1f).height(1.dp).background(lineColor))
        }
    }
}

/** 刷新换批时旧列表淡出、新列表淡入的时长。 */
private const val SwapFadeOutMillis = 50
private const val SwapFadeInMillis = 100

private const val DefaultRefreshMinimumSpinMillis = 48L
private const val GestureRefreshMinSpinMillis = 200L
private const val TopActionRefreshMinSpinMillis = 220L
private const val RefreshPostSettleSpinMillis = 80L
private const val RefreshBarrierTimeoutMillis = 2_500L

private suspend fun waitForPullSettle(
    pull: FullPagePullToRefreshState,
    timeoutMs: Long = 700L,
) {
    val startedAt = currentTimeMillis()
    while (currentTimeMillis() - startedAt < timeoutMs) {
        if (pull.pullProgress >= 0.98f) break
        if (pull.refreshState != FullPageRefreshState.Refreshing &&
            currentTimeMillis() - startedAt > 120L
        ) {
            break
        }
        withFrameNanos { }
    }
}

/** 列表停稳多久才记位置：一路划过去只留最后一处。 */
private const val ScrollSaveDelayMillis = 260L

/** 倒序浏览刷新遇断层时自动顺着游标补拉的最多额外页数，避免一直转圈。 */
private const val AutoBridgeMaxExtraPages = 2

/** 判断新页是否与旧块接上的头部样本窗口大小（容忍前几条偶发被删）。 */
private const val HeadOverlapWindow = 15

internal const val FeedAtTopTolerancePx = 2

internal fun isFeedAtTop(
    firstVisibleItemIndex: Int,
    firstVisibleItemScrollOffset: Int,
): Boolean = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset <= FeedAtTopTolerancePx

internal fun shouldShowPullRefreshIndicator(
    storeRefreshing: Boolean,
    atTop: Boolean,
    pullActive: Boolean,
    deferPullVisual: Boolean,
): Boolean {
    if (!storeRefreshing) return false
    if (pullActive) return true
    return !deferPullVisual && atTop
}

internal data class ScrollToTopMomentumExit(
    val velocityPxPerSec: Float,
    val overflowPx: Float,
) {
    companion object {
        val Zero = ScrollToTopMomentumExit(0f, 0f)
    }
}

private const val MomentumJumpMinItems = 3
private const val MomentumJumpMaxItems = 6
private const val MomentumMaxCruiseScreensPerSec = 7.0f
private const val MomentumRampUpSeconds = 0.035f
private const val MomentumDecelTauSeconds = 0.09f
private const val MomentumMaxDecelSeconds = 0.055f
private const val MomentumMinFinishSpeedPxPerSec = 360f
private const val MomentumOvershootTargetFactor = 1.15f
private const val MomentumSnapEpsilonPx = 2f
internal const val MomentumMaxDurationMillis = 240

internal suspend fun LazyListState.scrollToTopWithMomentum(
    overshootThresholdPx: Float,
    shouldOvershoot: () -> Boolean = { true },
): ScrollToTopMomentumExit = runScrollToTopWithMomentum(
    firstVisibleIndex = { firstVisibleItemIndex },
    firstVisibleOffset = { firstVisibleItemScrollOffset },
    visibleItemCount = { layoutInfo.visibleItemsInfo.size },
    viewportMainAxisSize = {
        val info = layoutInfo
        if (info.orientation == Orientation.Horizontal) info.viewportSize.width else info.viewportSize.height
    },
    itemZeroMainAxisOffset = { layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }?.offset },
    overshootThresholdPx = overshootThresholdPx,
    shouldOvershoot = shouldOvershoot,
    scrollToItem = { scrollToItem(it) },
    runScroll = { block -> scroll(block = block) },
)

internal suspend fun LazyStaggeredGridState.scrollToTopWithMomentum(
    overshootThresholdPx: Float,
    shouldOvershoot: () -> Boolean = { true },
): ScrollToTopMomentumExit = runScrollToTopWithMomentum(
    firstVisibleIndex = { firstVisibleItemIndex },
    firstVisibleOffset = { firstVisibleItemScrollOffset },
    visibleItemCount = { layoutInfo.visibleItemsInfo.size },
    viewportMainAxisSize = {
        val info = layoutInfo
        if (info.orientation == Orientation.Horizontal) info.viewportSize.width else info.viewportSize.height
    },
    itemZeroMainAxisOffset = {
        val info = layoutInfo
        val item = info.visibleItemsInfo.firstOrNull { it.index == 0 }
        if (info.orientation == Orientation.Horizontal) item?.offset?.x else item?.offset?.y
    },
    overshootThresholdPx = overshootThresholdPx,
    shouldOvershoot = shouldOvershoot,
    scrollToItem = { scrollToItem(it) },
    runScroll = { block -> scroll(block = block) },
)

private suspend fun runScrollToTopWithMomentum(
    firstVisibleIndex: () -> Int,
    firstVisibleOffset: () -> Int,
    visibleItemCount: () -> Int,
    viewportMainAxisSize: () -> Int,
    itemZeroMainAxisOffset: () -> Int?,
    overshootThresholdPx: Float,
    shouldOvershoot: () -> Boolean,
    scrollToItem: suspend (Int) -> Unit,
    runScroll: suspend (suspend ScrollScope.() -> Unit) -> Unit,
): ScrollToTopMomentumExit {
    if (firstVisibleIndex() == 0 && firstVisibleOffset() == 0) {
        return ScrollToTopMomentumExit.Zero
    }

    val jumpIndex = (visibleItemCount().coerceAtLeast(1) + 1)
        .coerceIn(MomentumJumpMinItems, MomentumJumpMaxItems)
    if (firstVisibleIndex() > jumpIndex) {
        scrollToItem(jumpIndex)
    }

    var exitVelocity = 0f
    var overflowPx = 0f

    runScroll {
        val viewportPx = viewportMainAxisSize().coerceAtLeast(1000).toFloat()
        val maxSpeed = viewportPx * MomentumMaxCruiseScreensPerSec
        val maxAccel = maxSpeed / MomentumRampUpSeconds
        val maxDecel = maxSpeed / MomentumMaxDecelSeconds

        var speed = 0f
        var elapsedSec = 0f
        var lastFrameNanos = 0L
        var stalledFrames = 0

        while (true) {
            val frameNanos = withFrameNanos { it }
            val dt = if (lastFrameNanos == 0L) {
                1f / 120f
            } else {
                ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            }
            lastFrameNanos = frameNanos
            elapsedSec += dt

            val overshoot = shouldOvershoot()
            val overshootLead = if (overshoot) overshootThresholdPx * MomentumOvershootTargetFactor else 0f
            val item0Offset = itemZeroMainAxisOffset()
            val exactRemaining = item0Offset?.let { (-it).toFloat().coerceAtLeast(0f) }

            if (!overshoot && exactRemaining != null && exactRemaining <= MomentumSnapEpsilonPx) {
                if (exactRemaining > 0.01f) {
                    scrollBy(-exactRemaining)
                }
                exitVelocity = 0f
                overflowPx = 0f
                break
            }

            val desiredSpeed = if (exactRemaining != null) {
                ((exactRemaining + overshootLead) / MomentumDecelTauSeconds)
                    .coerceIn(MomentumMinFinishSpeedPxPerSec, maxSpeed)
            } else if (!overshoot && firstVisibleIndex() <= 1 && firstVisibleOffset() < viewportPx * 0.45f) {
                maxSpeed * 0.65f
            } else {
                maxSpeed
            }

            val rampFactor = (elapsedSec / MomentumRampUpSeconds).coerceIn(0.25f, 1f)
            val targetSpeed = desiredSpeed * rampFactor

            speed = when {
                targetSpeed > speed -> minOf(targetSpeed, speed + maxAccel * dt)
                exactRemaining != null -> maxOf(targetSpeed, speed - maxDecel * dt)
                else -> maxOf(targetSpeed, speed - (maxDecel * 0.6f) * dt)
            }

            val rawStep = speed * dt
            if (overshoot && exactRemaining != null && rawStep >= exactRemaining) {
                if (exactRemaining > 0.01f) {
                    scrollBy(-exactRemaining)
                }
                exitVelocity = speed
                overflowPx = (rawStep - exactRemaining).coerceAtLeast(0f)
                break
            }

            val step = if (exactRemaining != null) minOf(rawStep, exactRemaining) else rawStep
            if (step <= 0.01f) break

            val consumed = scrollBy(-step)
            if (abs(consumed) < 0.5f) {
                stalledFrames += 1
                if (stalledFrames >= 2) {
                    if (overshoot) {
                        exitVelocity = speed
                        overflowPx = 0f
                    }
                    break
                }
            } else {
                stalledFrames = 0
            }
        }
    }

    if (firstVisibleIndex() == 0 && firstVisibleOffset() in 1..4) {
        scrollToItem(0)
    }

    return ScrollToTopMomentumExit(
        velocityPxPerSec = exitVelocity,
        overflowPx = overflowPx,
    )
}

internal enum class FeedTopEffect {
    NoOp,
    GlideToTopAndSaveAnchor,
    ReturnToSavedAnchor,
    GlideToTopThenRefresh,
}

internal fun resolveFeedTopEffect(
    action: FeedTopAction,
    atTop: Boolean,
    hasSavedAnchor: Boolean,
    @Suppress("UNUSED_PARAMETER") reverseBrowse: Boolean = false,
): FeedTopEffect = when (action) {
    FeedTopAction.ToggleTopOrReturn -> when {
        !atTop -> FeedTopEffect.GlideToTopAndSaveAnchor
        hasSavedAnchor -> FeedTopEffect.ReturnToSavedAnchor
        else -> FeedTopEffect.NoOp
    }
    FeedTopAction.RefreshFromTab,
    FeedTopAction.LegacyDoubleTap,
    FeedTopAction.RefreshFromAccessory -> FeedTopEffect.GlideToTopThenRefresh
}
