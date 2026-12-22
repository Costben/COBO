package com.cobo.app.screen

import com.cobo.app.data.ApiException
import com.cobo.app.data.FeedPage
import com.cobo.app.data.SearchSort
import com.cobo.app.data.Status
import com.cobo.app.data.User
import com.cobo.app.data.buildSearchRequestParams
import com.cobo.app.data.shouldFallbackSearchallToCardlist
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchPaginationTest {

    private fun status(id: String) = Status(
        id = id,
        mid = id,
        textHtml = "微博 $id",
        createdAt = "",
        source = "",
        user = User(id = "u_$id", name = "用户$id", avatar = ""),
    )

    @Test
    fun buildSearchRequestParams_handlesPageCursorAndPageType() {
        val (s1, p1) = buildSearchRequestParams(page = 1, sinceId = null)
        assertNull(s1)
        assertEquals(mapOf("page_type" to "searchall"), p1)

        val (s2, p2) = buildSearchRequestParams(page = 2, sinceId = null)
        assertNull(s2)
        assertEquals(mapOf("page_type" to "searchall", "page" to "2"), p2)

        val (sPg, pPg) = buildSearchRequestParams(page = 2, sinceId = "pg:3")
        assertNull(sPg)
        assertEquals(mapOf("page_type" to "searchall", "page" to "3"), pPg)

        val (sReal, pReal) = buildSearchRequestParams(page = 2, sinceId = "4981234567890")
        assertEquals("4981234567890", sReal)
        assertEquals(mapOf("page_type" to "searchall"), pReal)

        val (sZero, pZero) = buildSearchRequestParams(page = 2, sinceId = "0")
        assertNull(sZero)
        assertEquals(mapOf("page_type" to "searchall", "page" to "2"), pZero)

        val (sNull, pNull) = buildSearchRequestParams(page = 2, sinceId = "null")
        assertNull(sNull)
        assertEquals(mapOf("page_type" to "searchall", "page" to "2"), pNull)
    }

    @Test
    fun shouldFallbackSearchallToCardlist_coversComprehensiveLatestAndHot() {
        assertTrue(shouldFallbackSearchallToCardlist(432, "searchall", "100103type=1&q=test"))
        assertTrue(shouldFallbackSearchallToCardlist(432, "searchall", "100103type=61&q=test"))
        assertTrue(shouldFallbackSearchallToCardlist(432, "searchall", "100103type=60&q=test"))

        assertFalse(shouldFallbackSearchallToCardlist(432, "searchall", "100103type=3&q=test"))
        assertFalse(shouldFallbackSearchallToCardlist(432, "cardlist", "100103type=61&q=test"))
        assertFalse(shouldFallbackSearchallToCardlist(500, "searchall", "100103type=61&q=test"))
        assertFalse(shouldFallbackSearchallToCardlist(432, "searchall", null))
    }

    @Test
    fun latestSearch_advancesAcrossDuplicatePageAndForcesFreshLoadMore() = runBlocking {
        val calls = mutableListOf<Triple<Int, String?, Boolean>>()
        val state = SearchResultsState(
            scope = this,
            searchWeibo = { _, page, sinceId, force, sort ->
                assertEquals(SearchSort.Latest, sort)
                calls.add(Triple(page, sinceId, force))
                when (page) {
                    1 -> FeedPage(listOf(status("1"), status("2")), sinceId = "pg:2")
                    2 -> FeedPage(listOf(status("1"), status("2")), sinceId = null)
                    3 -> FeedPage(listOf(status("3"), status("4")), sinceId = null)
                    else -> FeedPage(emptyList(), sinceId = null)
                }
            },
        )
        state.sort = SearchSort.Latest
        state.submitted = "微博"

        state.load(SearchTab.Weibo, reset = true, force = true)
        assertEquals(listOf("1", "2"), state.weibo.items.map { it.id })
        assertEquals("pg:2", state.weibo.sinceId)
        assertFalse(state.weibo.end)

        state.load(SearchTab.Weibo, reset = false, force = false)
        assertEquals(listOf("1", "2", "3", "4"), state.weibo.items.map { it.id })
        assertEquals(4, state.weibo.page)
        assertFalse(state.weibo.end)
        assertFalse(state.weibo.autoLoadMorePaused)
        assertEquals(
            listOf(
                Triple(1, null, true),
                Triple(2, null, true),
                Triple(3, null, true),
            ),
            calls,
        )
    }

    @Test
    fun latestSearch_forwardsRealCursorAndStopsWhenCursorStuck() = runBlocking {
        val calls = mutableListOf<Pair<Int, String?>>()
        val state = SearchResultsState(
            scope = this,
            searchWeibo = { _, page, sinceId, _, _ ->
                calls.add(page to sinceId)
                when (sinceId) {
                    null -> FeedPage(listOf(status("10")), sinceId = "cursor_1")
                    "cursor_1" -> FeedPage(listOf(status("11")), sinceId = "cursor_2")
                    "cursor_2" -> FeedPage(listOf(status("11")), sinceId = "cursor_2")
                    else -> FeedPage(emptyList(), sinceId = null)
                }
            },
        )
        state.sort = SearchSort.Latest
        state.submitted = "test"

        state.load(SearchTab.Weibo, reset = true, force = true)
        assertEquals("cursor_1", state.weibo.sinceId)

        state.load(SearchTab.Weibo, reset = false, force = false)
        assertEquals(listOf("10", "11"), state.weibo.items.map { it.id })
        assertEquals("cursor_2", state.weibo.sinceId)
        assertFalse(state.weibo.end)

        state.load(SearchTab.Weibo, reset = false, force = false)
        assertEquals(listOf("10", "11"), state.weibo.items.map { it.id })
        assertTrue(state.weibo.end)
        assertEquals(
            listOf(1 to null, 2 to "cursor_1", 3 to "cursor_2"),
            calls,
        )
    }

    @Test
    fun latestSearch_preservesItemsOnLoadMoreErrorAndClearsErrorOnRetry() = runBlocking {
        var failSecond = true
        val state = SearchResultsState(
            scope = this,
            searchWeibo = { _, page, _, _, _ ->
                when {
                    page == 1 -> FeedPage(listOf(status("1"), status("2")), sinceId = null)
                    page == 2 && failSecond -> throw ApiException("微博移动端登录凭证受限（ok:-100），请重试或重新登录", errno = "-100")
                    page == 2 -> FeedPage(listOf(status("3")), sinceId = null)
                    else -> FeedPage(emptyList(), sinceId = null)
                }
            },
        )
        state.sort = SearchSort.Latest
        state.submitted = "test"

        state.load(SearchTab.Weibo, reset = true, force = true)
        assertEquals(listOf("1", "2"), state.weibo.items.map { it.id })
        assertNull(state.error)

        state.load(SearchTab.Weibo, reset = false, force = false)
        assertEquals(listOf("1", "2"), state.weibo.items.map { it.id })
        assertFalse(state.weibo.end)
        assertFalse(state.loadingMore)
        assertTrue(state.error.orEmpty().contains("ok:-100"))

        failSecond = false
        state.load(SearchTab.Weibo, reset = false, force = true)
        assertNull(state.error)
        assertEquals(listOf("1", "2", "3"), state.weibo.items.map { it.id })
    }

    @Test
    fun latestSearch_pausesAutoLoadMoreAfterThreeDistinctDuplicatePages() = runBlocking {
        val state = SearchResultsState(
            scope = this,
            searchWeibo = { _, page, _, _, _ ->
                when (page) {
                    1 -> FeedPage(listOf(status("1"), status("2"), status("3")), sinceId = null)
                    2 -> FeedPage(listOf(status("1")), sinceId = null)
                    3 -> FeedPage(listOf(status("2")), sinceId = null)
                    4 -> FeedPage(listOf(status("3")), sinceId = null)
                    else -> FeedPage(listOf(status("4")), sinceId = null)
                }
            },
        )
        state.sort = SearchSort.Latest
        state.submitted = "test"

        state.load(SearchTab.Weibo, reset = true, force = true)
        state.load(SearchTab.Weibo, reset = false, force = false)

        assertFalse(state.weibo.end)
        assertTrue(state.weibo.autoLoadMorePaused)
        assertEquals(5, state.weibo.page)

        state.load(SearchTab.Weibo, reset = false, force = true)
        assertEquals(listOf("1", "2", "3", "4"), state.weibo.items.map { it.id })
        assertFalse(state.weibo.autoLoadMorePaused)
    }

    @Test
    fun latestSearch_marksEndWhenConsecutiveRetriesRepeatIdenticalPage() = runBlocking {
        val state = SearchResultsState(
            scope = this,
            searchWeibo = { _, page, _, _, _ ->
                when (page) {
                    1 -> FeedPage(listOf(status("1"), status("2")), sinceId = null)
                    else -> FeedPage(listOf(status("1"), status("2")), sinceId = null)
                }
            },
        )
        state.sort = SearchSort.Latest
        state.submitted = "test"

        state.load(SearchTab.Weibo, reset = true, force = true)
        state.load(SearchTab.Weibo, reset = false, force = false)

        assertEquals(listOf("1", "2"), state.weibo.items.map { it.id })
        assertTrue(state.weibo.end)
    }
}
