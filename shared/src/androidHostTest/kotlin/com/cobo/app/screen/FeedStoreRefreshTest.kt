package com.cobo.app.screen

import com.cobo.app.data.FeedPage
import com.cobo.app.data.PARTIAL_CONTENT_REASON
import com.cobo.app.data.Status
import com.cobo.app.data.User
import com.cobo.app.data.extractHotTimelineNextCursor
import com.cobo.app.data.hotTimelineRefreshType
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.ui.components.ImmediatePullRefreshGate
import com.cobo.app.ui.shouldAutoRefreshOnLaunch
import com.cobo.app.ui.shouldRefreshOnCenterSwitch
import io.github.suqi8.coui.kmp.basic.FullPageRefreshState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 下拉手势在松手那一刻就把刷新头拉下来了，随后才调 [FeedStore.refresh]；只要这个调用有可能
 * 提前 return 而没把 `refreshing` 抬起再落下，刷新头就会永远停在「刷新中」。这几个用例把
 * 「加载中再下拉」「刷新中再下拉」两种情况钉住。
 */
class FeedStoreRefreshTest {

    @Test
    fun pullDuringInitialLoadStillLowersTheFlag() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val store = FeedStore("test") { _, _ ->
            calls++
            if (calls == 1) gate.await()
            FeedPage(emptyList(), null)
        }

        val initial = launch { store.loadInitial() }
        while (calls == 0) yield()
        assertFalse("首次加载不该抬刷新头", store.refreshing)

        val pull = launch { store.refresh() }
        while (!store.refreshing) yield()
        assertTrue("下拉之后刷新头必须立刻抬起", store.refreshing)

        gate.complete(Unit)
        pull.join()
        initial.join()

        assertFalse("刷新必须落回，否则页面卡在刷新中", store.refreshing)
        assertTrue(store.loaded)
    }

    @Test
    fun pullDuringRefreshJoinsTheRunningOne() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val store = FeedStore("test") { _, _ ->
            calls++
            gate.await()
            FeedPage(emptyList(), null)
        }

        val first = launch { store.refresh() }
        while (!store.refreshing) yield()

        val second = launch { store.refresh() }
        second.join()
        assertTrue("第二次下拉直接跟第一次收尾，不该把标志提前降下来", store.refreshing)

        gate.complete(Unit)
        first.join()
        assertFalse(store.refreshing)
        assertTrue("同一时间只该有一次取数", calls == 1)
    }

    @Test
    fun shouldAutoRefreshOnLaunchRespectsSettingTriggerAndSnapshot() {
        assertTrue(shouldAutoRefreshOnLaunch(enabled = true, alreadyTriggered = false, resumedFromSnapshot = true))
        assertFalse(shouldAutoRefreshOnLaunch(enabled = false, alreadyTriggered = false, resumedFromSnapshot = true))
        assertFalse(shouldAutoRefreshOnLaunch(enabled = true, alreadyTriggered = true, resumedFromSnapshot = true))
        assertFalse(shouldAutoRefreshOnLaunch(enabled = true, alreadyTriggered = false, resumedFromSnapshot = false))
    }

    @Test
    fun loadMoreIsSkippedWhileRefreshing() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val store = FeedStore("test") { _, _ ->
            calls++
            gate.await()
            FeedPage(emptyList(), null)
        }

        val first = launch { store.refresh() }
        while (!store.refreshing) yield()

        store.loadMore()
        assertTrue("刷新期间不该再排一次翻页", calls == 1)

        gate.complete(Unit)
        first.join()
        assertFalse(store.refreshing)
    }

    @Test
    fun failedRefreshClearsTheFlag() = runBlocking {
        val store = FeedStore("test") { _, _ -> throw IllegalStateException("boom") }

        store.refresh()

        assertFalse(store.refreshing)
        assertTrue(store.error == "boom")
        assertTrue(store.loaded.not())
    }

    @Test
    fun instantLoaderStillExposesTheRaisedFlagToTheUi() = runBlocking {
        // 本地关注没有标记时 loader 立刻返回空页；如果 refresh 也在同一帧里把标志翻回去，
        // COUI 的刷新头看不到 true→false 这一跳，就会永远停在「刷新中」。
        val store = FeedStore("test") { _, _ -> FeedPage(emptyList(), null) }
        var sawRaised = 0
        val watcher = launch {
            while (true) {
                if (store.refreshing) sawRaised++
                yield()
            }
        }

        store.refresh()
        watcher.cancel()

        assertTrue("界面至少要能看到一次 refreshing = true", sawRaised > 0)
        assertFalse(store.refreshing)
        assertTrue(store.loaded)
    }

    @Test
    fun refreshSwapGenerationBumpsOnlyWhenNonReverseRefreshYieldsNewContent() = runBlocking {
        var round = 0
        val store = FeedStore(
            key = "102803",
            supportsReverseBrowse = false,
            reverseBrowseEnabled = { true },
            isStatusDeleted = { false },
        ) { _, _ ->
            when (round++) {
                0 -> FeedPage(listOf(sampleStatus("1"), sampleStatus("2")), sinceId = "c1")
                1 -> FeedPage(listOf(sampleStatus("1"), sampleStatus("2")), sinceId = "c1")
                else -> FeedPage(listOf(sampleStatus("3"), sampleStatus("4")), sinceId = "c2")
            }
        }

        store.loadInitial()
        assertEquals("首次加载不触发淡出淡入交换", 0, store.refreshSwapGeneration)

        store.refresh()
        assertEquals("未刷出新内容时不触发淡出淡入交换", 0, store.refreshSwapGeneration)

        store.refresh()
        assertEquals("刷出新内容时触发一次淡出淡入交换", 1, store.refreshSwapGeneration)
        assertEquals(listOf("3", "4"), store.items.map { it.id })
    }

    @Test
    fun reverseBrowseRefreshNeverBumpsRefreshSwapGeneration() = runBlocking {
        var round = 0
        val store = FeedStore(
            key = "friends",
            supportsReverseBrowse = true,
            reverseBrowseEnabled = { true },
            isStatusDeleted = { false },
        ) { _, _ ->
            when (round++) {
                0 -> FeedPage(listOf(sampleStatus("10"), sampleStatus("9")), sinceId = "c8")
                else -> FeedPage(listOf(sampleStatus("12"), sampleStatus("11"), sampleStatus("10")), sinceId = "c9")
            }
        }

        store.loadInitial()
        val initialGen = store.generation
        store.refresh()

        assertEquals(0, store.refreshSwapGeneration)
        assertEquals(initialGen, store.generation)
        assertEquals(listOf("12", "11", "10", "9"), store.items.map { it.id })
    }

    @Test
    fun filterSeenAllMatchedDoesNotBumpRefreshSwapGeneration() = runBlocking {
        var round = 0
        val seen = setOf("1", "2")
        val store = FeedStore(
            key = "102803",
            supportsReverseBrowse = false,
            snapshotOwner = { "u1" },
            isStatusDeleted = { false },
            filterSeenEnabled = { true },
            isStatusSeen = { _, id -> id in seen },
        ) { _, _ ->
            when (round++) {
                0 -> FeedPage(listOf(sampleStatus("10"), sampleStatus("11")), sinceId = null)
                else -> FeedPage(listOf(sampleStatus("1"), sampleStatus("2")), sinceId = null)
            }
        }

        store.loadInitial()
        store.refresh()

        assertEquals(0, store.refreshSwapGeneration)
        assertEquals(listOf("10", "11"), store.items.map { it.id })
    }

    @Test
    fun ensureLoadedIfEmptySkipsRefreshWhenItemsAlreadyExist() = runBlocking {
        var calls = 0
        val store = FeedStore("group_1", isStatusDeleted = { false }) { _, _ ->
            calls++
            when (calls) {
                1 -> FeedPage(listOf(sampleStatus("1")), sinceId = "c1")
                else -> throw IllegalStateException("pagination failed")
            }
        }

        store.ensureLoadedIfEmpty()
        assertEquals(1, calls)
        assertEquals(listOf("1"), store.items.map { it.id })

        // 已有内容时不该因为切回分组而自动刷新；即使之前翻页报错也不该冲掉现有内容。
        store.loadMore()
        assertEquals(2, calls)
        assertEquals("pagination failed", store.error)

        store.ensureLoadedIfEmpty()
        assertEquals(2, calls)
        assertEquals(listOf("1"), store.items.map { it.id })
    }

    @Test
    fun ensureLoadedIfEmptyRefreshesOnlyWhenEmpty() = runBlocking {
        var calls = 0
        val store = FeedStore("group_2", isStatusDeleted = { false }) { _, _ ->
            calls++
            when (calls) {
                1 -> FeedPage(emptyList(), sinceId = null)
                else -> FeedPage(listOf(sampleStatus("2")), sinceId = null)
            }
        }

        // 首次为空时只拉一次，不在同一次调用里重复刷新。
        store.ensureLoadedIfEmpty()
        assertEquals(1, calls)
        assertTrue(store.loaded)
        assertTrue(store.items.isEmpty())

        // 再次切回时仍为空，才补一次刷新。
        store.ensureLoadedIfEmpty()
        assertEquals(2, calls)
        assertEquals(listOf("2"), store.items.map { it.id })

        // 有内容后再次切回不再刷新。
        store.ensureLoadedIfEmpty()
        assertEquals(2, calls)
    }

    @Test
    fun shouldRefreshOnCenterSwitchRespectsSettingAndExistingItems() {
        // 默认关闭自动刷新：有内容不刷新；未加载过但可能有快照也不强制 refresh（交由 loadInitial 先查快照）。
        assertFalse(shouldRefreshOnCenterSwitch(autoRefresh = false, hasItems = true, loaded = true, hasError = false))
        assertFalse(shouldRefreshOnCenterSwitch(autoRefresh = false, hasItems = true, loaded = true, hasError = true))
        assertFalse(shouldRefreshOnCenterSwitch(autoRefresh = false, hasItems = false, loaded = false, hasError = false))
        // 仅在没有内容且之前加载为空或失败时才主动刷新。
        assertTrue(shouldRefreshOnCenterSwitch(autoRefresh = false, hasItems = false, loaded = true, hasError = false))
        assertTrue(shouldRefreshOnCenterSwitch(autoRefresh = false, hasItems = false, loaded = false, hasError = true))

        // 开启自动刷新：无论是否有内容，切组时都自动刷新。
        assertTrue(shouldRefreshOnCenterSwitch(autoRefresh = true, hasItems = true, loaded = true, hasError = false))
        assertTrue(shouldRefreshOnCenterSwitch(autoRefresh = true, hasItems = false, loaded = false, hasError = false))
    }

    @Test
    fun hotTimelineRefreshTypeAndCursorExtractionHandlePagination() {
        assertEquals("0", hotTimelineRefreshType(null))
        assertEquals("0", hotTimelineRefreshType(""))
        assertEquals("2", hotTimelineRefreshType("1"))
        assertEquals("2", hotTimelineRefreshType("2"))

        assertEquals("2", extractHotTimelineNextCursor(JSONObject().put("max_id", 2), "1"))
        assertEquals("3", extractHotTimelineNextCursor(JSONObject().put("max_id_str", "3"), "2"))
        assertNull(extractHotTimelineNextCursor(JSONObject().put("max_id", 0), "1"))
        assertNull(extractHotTimelineNextCursor(JSONObject().put("max_id", 1), "1"))
    }

    @Test
    fun recommendLoadMoreAdvancesAcrossPagesAndSkipsDuplicateBatch() = runBlocking {
        val store = FeedStore("102803", isStatusDeleted = { false }) { cursor, _ ->
            when (cursor) {
                null -> FeedPage(List(15) { sampleStatus("p1_$it") }, sinceId = "1")
                "1" -> FeedPage(List(15) { sampleStatus("p1_$it") }, sinceId = "2")
                "2" -> FeedPage(List(15) { sampleStatus("p2_$it") }, sinceId = "3")
                else -> FeedPage(emptyList(), sinceId = null)
            }
        }

        store.loadInitial()
        assertEquals(15, store.items.size)
        assertEquals("1", store.sinceId)
        assertFalse(store.end)

        // 当 cursor="1" 返回重复批但游标推进到 "2" 时，应自动顺延拉取 "2" 的新内容。
        store.loadMore()
        assertEquals(30, store.items.size)
        assertEquals("3", store.sinceId)
        assertFalse(store.end)

        store.loadMore()
        assertEquals(30, store.items.size)
        assertTrue(store.end)
    }

    @Test
    fun loadMoreSkipsFullyFilteredIntermediatePageWhenCursorAdvances() = runBlocking {
        val store = FeedStore("cloud_favorites_u1", isStatusDeleted = { false }) { cursor, _ ->
            when (cursor) {
                null -> FeedPage(listOf(sampleStatus("p1_1")), sinceId = "2")
                "2" -> FeedPage(emptyList(), sinceId = "3")
                "3" -> FeedPage(listOf(sampleStatus("p3_1")), sinceId = null)
                else -> FeedPage(emptyList(), sinceId = null)
            }
        }

        store.loadInitial()
        assertEquals(listOf("p1_1"), store.items.map { it.id })
        assertFalse(store.end)

        store.loadMore()
        assertEquals(listOf("p1_1", "p3_1"), store.items.map { it.id })
        assertTrue(store.end)
        assertFalse(store.loadMorePaused)
    }

    @Test
    fun fetchFirstPageEmptyWithCursorDoesNotEndFeed() = runBlocking {
        val store = FeedStore("my_likes_u1", isStatusDeleted = { it == "deleted" }) { cursor, _ ->
            when (cursor) {
                null -> FeedPage(listOf(sampleStatus("deleted")), sinceId = "ml:2")
                "ml:2" -> FeedPage(listOf(sampleStatus("p2_1")), sinceId = null)
                else -> FeedPage(emptyList(), sinceId = null)
            }
        }

        store.loadInitial()
        assertTrue(store.loaded)
        assertTrue(store.items.isEmpty())
        assertEquals("ml:2", store.sinceId)
        assertFalse(store.end)
        assertFalse(store.loadMorePaused)

        store.loadMore()
        assertEquals(listOf("p2_1"), store.items.map { it.id })
        assertTrue(store.end)
    }

    @Test
    fun loadMorePausesAfterThreeEmptyOrDuplicatePagesAndCanResumeManually() = runBlocking {
        var calls = 0
        val store = FeedStore("my_likes_u1", isStatusDeleted = { false }) { cursor, _ ->
            calls++
            when (cursor) {
                null -> FeedPage(listOf(sampleStatus("p1_1")), sinceId = "c2")
                "c2" -> FeedPage(listOf(sampleStatus("p1_1")), sinceId = "c3")
                "c3" -> FeedPage(emptyList(), sinceId = "c4")
                "c4" -> FeedPage(listOf(sampleStatus("p1_1")), sinceId = "c5")
                "c5" -> FeedPage(listOf(sampleStatus("p5_1")), sinceId = null)
                else -> FeedPage(emptyList(), sinceId = null)
            }
        }

        store.loadInitial()
        assertEquals(1, calls)
        assertFalse(store.loadMorePaused)

        store.loadMore()
        assertEquals(4, calls)
        assertEquals(listOf("p1_1"), store.items.map { it.id })
        assertEquals("c5", store.sinceId)
        assertFalse(store.end)
        assertTrue(store.loadMorePaused)

        // 用户手动点击继续加载后，应从 c5 恢复并清除暂停标志。
        store.loadMore()
        assertEquals(5, calls)
        assertEquals(listOf("p1_1", "p5_1"), store.items.map { it.id })
        assertTrue(store.end)
        assertFalse(store.loadMorePaused)
    }

    @Test
    fun loadMoreStopsOnOscillatingCursorCycle() = runBlocking {
        val store = FeedStore("my_likes_u1", isStatusDeleted = { false }) { cursor, _ ->
            when (cursor) {
                null -> FeedPage(listOf(sampleStatus("p1_1")), sinceId = "c2")
                "c2" -> FeedPage(emptyList(), sinceId = "c3")
                "c3" -> FeedPage(emptyList(), sinceId = "c2")
                else -> FeedPage(emptyList(), sinceId = null)
            }
        }

        store.loadInitial()
        store.loadMore()

        assertTrue(store.end)
        assertNull(store.sinceId)
        assertFalse(store.loadMorePaused)
    }

    @Test
    fun loadMoreStopsAndReportsPartialPageNotice() = runBlocking {
        val store = FeedStore("cloud_favorites_partial", isStatusDeleted = { false }) { cursor, _ ->
            when (cursor) {
                null -> FeedPage(listOf(sampleStatus("p1_1")), sinceId = "2")
                "2" -> FeedPage(emptyList(), sinceId = null, partialReason = PARTIAL_CONTENT_REASON)
                else -> FeedPage(emptyList(), sinceId = null)
            }
        }

        store.loadInitial()
        assertFalse(store.end)

        store.loadMore()
        assertTrue(store.end)
        assertNull(store.sinceId)
    }

    @Test
    fun immediatePullRefreshGateStartsOnReleaseAndDeduplicatesContainerCallback() {
        val gate = ImmediatePullRefreshGate()
        assertFalse(gate.onPullStateChanged(FullPageRefreshState.Pulling, externalRefreshing = false))
        assertFalse(gate.onPullStateChanged(FullPageRefreshState.ThresholdReached, externalRefreshing = false))

        assertTrue(gate.onPullStateChanged(FullPageRefreshState.Refreshing, externalRefreshing = false))
        assertTrue(gate.awaitingReleaseCallback)
        assertTrue(gate.effectiveRefreshing(externalRefreshing = false))

        // 即使外部请求在动画归位前提前结束，门控仍把刷新态维持到容器归位回调到达。
        assertTrue(gate.effectiveRefreshing(externalRefreshing = false))

        assertFalse(gate.onContainerReleaseCallback())
        assertFalse(gate.awaitingReleaseCallback)
        assertFalse(gate.effectiveRefreshing(externalRefreshing = false))
    }

    @Test
    fun immediatePullRefreshGateHandlesThresholdExactSnapAndExternalRefresh() {
        val gate = ImmediatePullRefreshGate()
        assertFalse(gate.onPullStateChanged(FullPageRefreshState.ThresholdReached, externalRefreshing = false))

        // 恰好停在阈值时 COUI 同帧直接回调 onRefresh，不走预触发分支。
        assertTrue(gate.onContainerReleaseCallback())
        assertFalse(gate.onPullStateChanged(FullPageRefreshState.Refreshing, externalRefreshing = true))

        gate.reset()
        // 非手势触发（如点击融合球）时不应在门控里重复触发。
        assertFalse(gate.onPullStateChanged(FullPageRefreshState.Refreshing, externalRefreshing = true))
    }

    @Test
    fun refreshStartsLoaderBeforeBarrierAndCommitsOnlyAfterBarrierSettles() = runBlocking {
        var round = 0
        val loaderStarted = CompletableDeferred<Unit>()
        val animationBarrier = CompletableDeferred<Long>()
        val store = FeedStore("test", isStatusDeleted = { false }) { _, _ ->
            when (round++) {
                0 -> FeedPage(listOf(sampleStatus("1")), sinceId = "c1")
                else -> {
                    loaderStarted.complete(Unit)
                    FeedPage(listOf(sampleStatus("2")), sinceId = "c2")
                }
            }
        }

        store.loadInitial()
        assertEquals(listOf("1"), store.items.map { it.id })

        val refreshJob = launch {
            store.refresh(
                minimumSpinMillis = 120L,
                minAfterBarrierMillis = 40L,
                waitBeforeCommit = { animationBarrier.await() },
            )
        }

        // 网络请求必须在动画屏障完成前就已经开始。
        loaderStarted.await()
        yield()
        assertTrue(store.refreshing)
        assertEquals("动画未完成前不应提前替换旧列表", listOf("1"), store.items.map { it.id })
        assertEquals(0, store.refreshSwapGeneration)

        animationBarrier.complete(currentTimeMillis())
        refreshJob.join()

        assertFalse(store.refreshing)
        assertEquals(listOf("2"), store.items.map { it.id })
        assertEquals(1, store.refreshSwapGeneration)
    }

    @Test
    fun slowLoaderCommitsImmediatelyWhenBarrierAlreadyCompleted() = runBlocking {
        var round = 0
        val loaderGate = CompletableDeferred<Unit>()
        val animationBarrier = CompletableDeferred<Long>()
        val store = FeedStore("test", isStatusDeleted = { false }) { _, _ ->
            when (round++) {
                0 -> FeedPage(listOf(sampleStatus("1")), sinceId = "c1")
                else -> {
                    loaderGate.await()
                    FeedPage(listOf(sampleStatus("2")), sinceId = "c2")
                }
            }
        }

        store.loadInitial()
        val refreshJob = launch {
            store.refresh(
                minimumSpinMillis = 80L,
                minAfterBarrierMillis = 80L,
                waitBeforeCommit = { animationBarrier.await() },
            )
        }
        yield()

        animationBarrier.complete(currentTimeMillis())
        delay(100L)
        val releasedAt = currentTimeMillis()
        loaderGate.complete(Unit)
        refreshJob.join()
        val elapsedAfterLoader = currentTimeMillis() - releasedAt

        assertEquals(listOf("2"), store.items.map { it.id })
        assertTrue(
            "网络耗时已超过动画+最短转圈时，不应在回包后额外空等（实际 ${elapsedAfterLoader}ms）",
            elapsedAfterLoader < 40L,
        )
    }

    @Test
    fun countNewStatusIdsAndBannerHelpersWorkAsExpected() {
        assertEquals(0, countNewStatusIds(emptySet(), listOf(sampleStatus("1"), sampleStatus("2"))))
        assertEquals(0, countNewStatusIds(setOf("1"), emptyList()))
        assertEquals(
            0,
            countNewStatusIds(setOf("1", "2"), listOf(sampleStatus("1"), sampleStatus("2"))),
        )
        assertEquals(
            2,
            countNewStatusIds(
                previousIds = setOf("1", "2"),
                incoming = listOf(
                    sampleStatus("2"),
                    sampleStatus("3"),
                    sampleStatus("3"),
                    sampleStatus(""),
                    sampleStatus("4"),
                ),
            ),
        )
        assertEquals("刷新成功，新增 5 条", formatFeedRefreshCountText(5))
        assertTrue(shouldShowFeedRefreshBanner(enabled = true, newCount = 3, isActivePage = true, isMessagesPage = false))
        assertFalse(shouldShowFeedRefreshBanner(enabled = false, newCount = 3, isActivePage = true, isMessagesPage = false))
        assertFalse(shouldShowFeedRefreshBanner(enabled = true, newCount = 0, isActivePage = true, isMessagesPage = false))
        assertFalse(shouldShowFeedRefreshBanner(enabled = true, newCount = 3, isActivePage = false, isMessagesPage = false))
        assertFalse(shouldShowFeedRefreshBanner(enabled = true, newCount = 3, isActivePage = true, isMessagesPage = true))
    }

    @Test
    fun refreshNoticeCountsDeduplicatedNewIdsAndSkipsInitialEmptyOrFailedLoads() = runBlocking {
        var round = 0
        val store = FeedStore(
            key = "friends",
            supportsReverseBrowse = false,
            isStatusDeleted = { it == "deleted" },
        ) { _, _ ->
            when (round++) {
                0 -> FeedPage(emptyList(), sinceId = null)
                1 -> FeedPage(listOf(sampleStatus("1"), sampleStatus("2")), sinceId = "c1")
                2 -> FeedPage(
                    listOf(
                        sampleStatus("1"),
                        sampleStatus("2"),
                        sampleStatus("3"),
                        sampleStatus("3"),
                        sampleStatus("4"),
                        sampleStatus("deleted"),
                    ),
                    sinceId = "c2",
                )
                3 -> FeedPage(listOf(sampleStatus("1"), sampleStatus("3"), sampleStatus("4")), sinceId = "c2")
                else -> throw IllegalStateException("network down")
            }
        }

        // 首次空列表加载不触发。
        store.loadInitial()
        assertEquals(0, store.lastRefreshNewCount)
        assertNull(store.refreshNotice)

        // 从空列表刷新出内容同样不触发，避免首次拉取刷屏。
        store.refresh()
        assertEquals(listOf("1", "2"), store.items.map { it.id })
        assertEquals(0, store.lastRefreshNewCount)
        assertNull(store.refreshNotice)

        // 刷新含重复项、旧项与已删除项时，仅统计真实去重后的新增 ID（3、4）。
        store.refresh()
        assertEquals(2, store.lastRefreshNewCount)
        assertEquals(RefreshNewCountNotice(seq = 1L, count = 2), store.refreshNotice)

        // 无新增时不递增提示序号，并清零 lastRefreshNewCount。
        store.refresh()
        assertEquals(0, store.lastRefreshNewCount)
        assertEquals(RefreshNewCountNotice(seq = 1L, count = 2), store.refreshNotice)

        // 刷新失败时不递增提示序号，并清零 lastRefreshNewCount。
        store.refresh()
        assertEquals(0, store.lastRefreshNewCount)
        assertEquals(RefreshNewCountNotice(seq = 1L, count = 2), store.refreshNotice)
    }

    @Test
    fun reverseBrowseRefreshNoticeDeduplicatesAcrossPagesAndSkipsNoNewItems() = runBlocking {
        var round = 0
        val store = FeedStore(
            key = "friends",
            supportsReverseBrowse = true,
            reverseBrowseEnabled = { true },
            isStatusDeleted = { false },
        ) { cursor, _ ->
            when {
                round == 0 -> {
                    round++
                    FeedPage(listOf(sampleStatus("10"), sampleStatus("9")), sinceId = "c8")
                }
                cursor == null && round == 1 -> {
                    round++
                    FeedPage(listOf(sampleStatus("12"), sampleStatus("12"), sampleStatus("11")), sinceId = "gap1")
                }
                cursor == "gap1" -> {
                    FeedPage(listOf(sampleStatus("11"), sampleStatus("10")), sinceId = "c8")
                }
                else -> {
                    FeedPage(listOf(sampleStatus("12"), sampleStatus("11")), sinceId = "gap1")
                }
            }
        }

        store.loadInitial()
        assertNull(store.refreshNotice)

        store.refresh()
        assertEquals(2, store.lastRefreshNewCount)
        assertEquals(RefreshNewCountNotice(seq = 1L, count = 2), store.refreshNotice)

        store.refresh()
        assertEquals(0, store.lastRefreshNewCount)
        assertEquals(RefreshNewCountNotice(seq = 1L, count = 2), store.refreshNotice)
    }

    @Test
    fun filterSeenRefreshNoticeIgnoresAllFilteredAndCountsOnlyFreshIds() = runBlocking {
        var round = 0
        val seen = setOf("s1", "s2")
        val store = FeedStore(
            key = "102803",
            supportsReverseBrowse = false,
            snapshotOwner = { "u1" },
            isStatusDeleted = { false },
            filterSeenEnabled = { true },
            isStatusSeen = { _, id -> id in seen },
        ) { _, _ ->
            when (round++) {
                0 -> FeedPage(listOf(sampleStatus("10"), sampleStatus("11")), sinceId = null)
                1 -> FeedPage(listOf(sampleStatus("s1"), sampleStatus("s2")), sinceId = null)
                else -> FeedPage(
                    listOf(sampleStatus("10"), sampleStatus("s1"), sampleStatus("12"), sampleStatus("12"), sampleStatus("13")),
                    sinceId = null,
                )
            }
        }

        store.loadInitial()
        assertNull(store.refreshNotice)

        store.refresh()
        assertEquals(0, store.lastRefreshNewCount)
        assertNull(store.refreshNotice)

        store.refresh()
        assertEquals(2, store.lastRefreshNewCount)
        assertEquals(RefreshNewCountNotice(seq = 1L, count = 2), store.refreshNotice)
    }

    @Test
    fun shouldShowPullRefreshIndicatorWaitsUntilListReachesTop() {
        assertFalse(
            shouldShowPullRefreshIndicator(
                storeRefreshing = false,
                atTop = true,
                pullActive = true,
                deferPullVisual = false,
            ),
        )
        assertFalse(
            shouldShowPullRefreshIndicator(
                storeRefreshing = true,
                atTop = false,
                pullActive = false,
                deferPullVisual = true,
            ),
        )
        assertFalse(
            shouldShowPullRefreshIndicator(
                storeRefreshing = true,
                atTop = false,
                pullActive = false,
                deferPullVisual = false,
            ),
        )
        assertFalse(
            shouldShowPullRefreshIndicator(
                storeRefreshing = true,
                atTop = true,
                pullActive = false,
                deferPullVisual = true,
            ),
        )
        assertTrue(
            shouldShowPullRefreshIndicator(
                storeRefreshing = true,
                atTop = true,
                pullActive = false,
                deferPullVisual = false,
            ),
        )
        assertTrue(
            shouldShowPullRefreshIndicator(
                storeRefreshing = true,
                atTop = false,
                pullActive = true,
                deferPullVisual = false,
            ),
        )
    }

    @Test
    fun refreshNotifiesResponseReadyAndSkipsSpinWhenBarrierReturnsNull() = runBlocking {
        var round = 0
        val responseReady = CompletableDeferred<Unit>()
        val barrier = CompletableDeferred<Long?>()
        val store = FeedStore("test", isStatusDeleted = { false }) { _, _ ->
            when (round++) {
                0 -> FeedPage(listOf(sampleStatus("1")), sinceId = "c1")
                else -> FeedPage(listOf(sampleStatus("2")), sinceId = "c2")
            }
        }

        store.loadInitial()
        assertEquals(listOf("1"), store.items.map { it.id })

        val startedAt = currentTimeMillis()
        val job = launch {
            store.refresh(
                minimumSpinMillis = 500L,
                minAfterBarrierMillis = 200L,
                waitBeforeCommit = { barrier.await() },
                onResponseReady = { responseReady.complete(Unit) },
            )
        }

        responseReady.await()
        assertEquals("屏障未放行前不提前提交新列表", listOf("1"), store.items.map { it.id })

        barrier.complete(null)
        job.join()

        val elapsed = currentTimeMillis() - startedAt
        assertEquals(listOf("2"), store.items.map { it.id })
        assertFalse(store.refreshing)
        assertTrue("屏障返回 null 时应跳过多余转圈等待，实际耗时 ${elapsed}ms", elapsed < 400L)
    }

    private fun sampleStatus(id: String) = Status(
        id = id,
        mid = id,
        textHtml = "post-$id",
        createdAt = "now",
        source = "",
        user = User(id = "u1", name = "user", avatar = ""),
    )
}
