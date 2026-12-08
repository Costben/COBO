package com.cobo.app.screen

import com.cobo.app.data.FeedPage
import com.cobo.app.data.Status
import com.cobo.app.data.User
import com.cobo.app.data.extractHotTimelineNextCursor
import com.cobo.app.data.hotTimelineRefreshType
import com.cobo.app.json.JSONObject
import com.cobo.app.ui.shouldRefreshOnCenterSwitch
import kotlinx.coroutines.CompletableDeferred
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

    private fun sampleStatus(id: String) = Status(
        id = id,
        mid = id,
        textHtml = "post-$id",
        createdAt = "now",
        source = "",
        user = User(id = "u1", name = "user", avatar = ""),
    )
}
