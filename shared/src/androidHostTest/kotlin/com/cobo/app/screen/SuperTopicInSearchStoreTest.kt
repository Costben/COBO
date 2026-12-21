package com.cobo.app.screen

import com.cobo.app.data.ApiException
import com.cobo.app.data.BigPicInfo
import com.cobo.app.data.FeedPage
import com.cobo.app.data.SearchSort
import com.cobo.app.data.Status
import com.cobo.app.data.SuperTopicMatchLevel
import com.cobo.app.data.User
import com.cobo.app.data.buildSuperTopicHotItems
import com.cobo.app.data.buildSuperTopicHotTopicItems
import com.cobo.app.data.buildSuperTopicLocalSuggestions
import com.cobo.app.data.buildSuperTopicMatchedUsers
import com.cobo.app.data.cleanSuperTopicTitle
import com.cobo.app.data.extractSuperTopicHotWords
import com.cobo.app.data.matchStatusToSuperTopic
import com.cobo.app.data.statusMatchesKeywordLocally
import com.cobo.app.data.superTopicSearchKeyword
import com.cobo.app.data.superTopicWebSearchUrl
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuperTopicInSearchStoreTest {
    private val topicId = "100808fc439dedbb06ca5fd858848e521b8716"
    private val otherTopicId = "100808e1f868bf9980f09ab6908787d7eaf0f0"

    private fun status(
        id: String,
        textHtml: String,
        source: String = "",
        author: String = "测试用户",
        scheme: String = "",
    ) = Status(
        id = id,
        mid = id,
        textHtml = textHtml,
        createdAt = "",
        source = source,
        user = User(id = "u_$id", name = author, avatar = ""),
        bigPic = if (scheme.isNotBlank()) BigPicInfo(url = "https://example.com/a.jpg", scheme = scheme) else null,
    )

    @Test
    fun buildsSearchKeywordWithoutDuplicatingSuperTopicSuffix() {
        assertEquals("原神", cleanSuperTopicTitle(" #原神[超话]# "))
        assertEquals("原神超话 芙宁娜", superTopicSearchKeyword("原神", "芙宁娜"))
        assertEquals("原神超话 芙宁娜", superTopicSearchKeyword("原神超话", " 芙宁娜 "))
        assertEquals("原神超话 芙宁娜", superTopicSearchKeyword("原神[超话]", "芙宁娜"))
        assertEquals("芙宁娜", superTopicSearchKeyword("", "芙宁娜"))
        assertEquals("", superTopicSearchKeyword("原神", "   "))
        assertTrue(superTopicWebSearchUrl("原神", "芙宁娜").startsWith("https://m.weibo.cn/search?containerid="))
    }

    @Test
    fun matchesStatusByContainerIdSourceOrTitleTag() {
        val byId = status("1", "<a href=\"https://weibo.com/p/$topicId\">原神</a> 芙宁娜")
        val byScheme = status("2", "普通正文", scheme = "https://m.weibo.cn/p/index?containerid=$topicId")
        val bySource = status("3", "芙宁娜攻略", source = "原神超话")
        val byTitle = status("4", "【原神超话】芙宁娜配队")
        val other = status("5", "<a href=\"https://weibo.com/p/$otherTopicId\">星穹铁道</a> 芙宁娜", source = "星穹铁道超话")

        assertEquals(SuperTopicMatchLevel.ExactId, matchStatusToSuperTopic(byId, topicId, "原神"))
        assertEquals(SuperTopicMatchLevel.ExactId, matchStatusToSuperTopic(byScheme, topicId, "原神"))
        assertEquals(SuperTopicMatchLevel.ExactId, matchStatusToSuperTopic(bySource, topicId, "原神"))
        assertEquals(SuperTopicMatchLevel.TitleTag, matchStatusToSuperTopic(byTitle, topicId, "原神"))
        assertEquals(SuperTopicMatchLevel.None, matchStatusToSuperTopic(other, topicId, "原神"))
    }

    @Test
    fun localKeywordFilterSupportsMultiTermAndAuthorMatching() {
        val post = status("1", "<p>芙宁娜 圣遗物推荐</p>", author = "提瓦特攻略组")
        assertTrue(statusMatchesKeywordLocally(post, "芙宁娜 圣遗物"))
        assertTrue(statusMatchesKeywordLocally(post, "攻略组 芙宁娜"))
        assertFalse(statusMatchesKeywordLocally(post, "芙宁娜 武器"))
        assertFalse(statusMatchesKeywordLocally(post, "   "))
    }

    @Test
    fun searchesPaginatesDeduplicatesAndTogglesStrictMatch() = runBlocking {
        val calls = mutableListOf<Triple<String, Int, SearchSort>>()
        val s1 = status("1", "<a href=\"https://weibo.com/p/$topicId\">原神</a> 芙宁娜")
        val s2 = status("2", "无关帖子")
        val s3 = status("3", "原神超话 芙宁娜二命")
        val store = SuperTopicInSearchStore(
            containerId = topicId,
            titleProvider = { "原神" },
            minMatchedPerLoad = 1,
            maxPagesPerLoad = 1,
        ) { title, kw, page, sort, _ ->
            calls.add(Triple("$title:$kw", page, sort))
            when (page) {
                1 -> FeedPage(listOf(s1, s2), null)
                2 -> FeedPage(listOf(s1, s3), null)
                else -> FeedPage(emptyList(), null)
            }
        }

        store.open()
        store.search("芙宁娜")
        assertTrue(store.strictMatch)
        assertEquals(listOf("1"), store.activeItems.map { it.id })
        assertEquals(1, store.filteredOutCount)

        store.setStrictMatchMode(false)
        assertEquals(listOf("1", "2"), store.activeItems.map { it.id })

        store.setStrictMatchMode(true)
        store.loadMore()
        assertEquals(listOf("1", "3"), store.matchedItems.map { it.id })
        assertEquals(listOf("1", "2", "3"), store.rawItems.map { it.id })

        store.loadMore()
        assertTrue(store.end)
        assertEquals(
            listOf(
                Triple("原神:芙宁娜", 1, SearchSort.Comprehensive),
                Triple("原神:芙宁娜", 2, SearchSort.Comprehensive),
                Triple("原神:芙宁娜", 3, SearchSort.Comprehensive),
            ),
            calls,
        )
    }

    @Test
    fun sortSwitchRequestsRescanAndCancelDiscardsInFlightResponse() = runBlocking {
        val gate = CompletableDeferred<FeedPage>()
        var callCount = 0
        val store = SuperTopicInSearchStore(
            containerId = topicId,
            titleProvider = { "原神" },
            minMatchedPerLoad = 1,
            maxPagesPerLoad = 1,
        ) { _, _, _, sort, _ ->
            callCount++
            if (sort == SearchSort.Latest) gate.await()
            else FeedPage(listOf(status("1", "原神超话 攻略")), null)
        }

        store.open()
        store.search("攻略")
        assertEquals(1, store.matchedItems.size)
        assertTrue(store.selectSort(SearchSort.Latest))
        assertFalse(store.selectSort(SearchSort.Latest))

        val job = launch { store.search(store.submitted) }
        yield()
        assertTrue(store.loading)
        store.cancel()
        gate.complete(FeedPage(listOf(status("9", "原神超话 旧响应")), null))
        job.join()

        assertFalse(store.expanded)
        assertFalse(store.loading)
        assertEquals("", store.submitted)
        assertTrue(store.rawItems.isEmpty())
        assertTrue(store.matchedItems.isEmpty())
        assertNull(store.error)
        assertEquals(2, callCount)
    }

    @Test
    fun loginRejectionSetsLoginRequiredFlag() = runBlocking {
        val store = SuperTopicInSearchStore(topicId, { "原神" }) { _, _, _, _, _ ->
            throw ApiException("forbidden", "432")
        }
        store.open()
        store.search("攻略")
        assertTrue(store.loginRequired)
        assertFalse(store.error.orEmpty().contains("forbidden"))
        assertFalse(store.loading)
    }

    @Test
    fun matchesBareSuperTopicAnchorButNotOrdinaryHashtag() {
        val superAnchor = status("1", """<a href="https://m.weibo.cn/k/%E6%9B%BC%E5%9F%8E">曼城</a> 哈兰德""")
        val normalTopic = status("2", """<a href="https://m.weibo.cn/k/%E6%9B%BC%E5%9F%8E">#曼城#</a> 哈兰德""")
        assertEquals(SuperTopicMatchLevel.TitleTag, matchStatusToSuperTopic(superAnchor, topicId, "曼城"))
        assertEquals(SuperTopicMatchLevel.None, matchStatusToSuperTopic(normalTopic, topicId, "曼城"))
    }

    @Test
    fun autoScansMultiplePagesWhenStrictMatchesAreSparse() = runBlocking {
        val requestedPages = mutableListOf<Int>()
        val store = SuperTopicInSearchStore(
            containerId = topicId,
            titleProvider = { "曼城" },
            minMatchedPerLoad = 2,
            maxPagesPerLoad = 3,
        ) { _, _, page, _, _ ->
            requestedPages.add(page)
            when (page) {
                1 -> FeedPage(listOf(status("1", "曼城超话 第一条"), status("x1", "无关")), null)
                2 -> FeedPage(listOf(status("2", "曼城超话 第二条"), status("x2", "无关2")), null)
                else -> FeedPage(listOf(status("3", "曼城超话 第三条")), null)
            }
        }
        store.open()
        store.search("mc")
        assertEquals(listOf(1, 2), requestedPages)
        assertEquals(listOf("1", "2"), store.matchedItems.map { it.id })
        assertEquals(3, store.page)
    }

    @Test
    fun buildsHotPostsTopicsSuggestionsAndUsersForDiscoverPanel() {
        val p1 = status("1", "曼城超话 今晚首发名单公布 #欧冠淘汰赛# #曼城#", author = "蓝月前线").copy(attitudes = 120, comments = 30, reposts = 10)
        val p2 = status("2", "曼城超话 哈兰德恢复训练 #欧冠淘汰赛# #冬窗转会#", author = "伊蒂哈德观察").copy(attitudes = 300, comments = 20, reposts = 5)
        val p3 = status("3", "曼城超话 德布劳内复出热身 #欧冠淘汰赛#", author = "蓝月战术").copy(attitudes = 40, comments = 2, reposts = 1)
        val posts = listOf(p1, p2, p3)

        val hotPosts = buildSuperTopicHotItems(posts, "曼城", limit = 3)
        assertEquals(listOf("2", "1", "3"), hotPosts.map { it.status?.id })
        assertEquals(listOf(1, 2, 3), hotPosts.map { it.item.rank })
        assertEquals("热", hotPosts.first().item.label)

        val hotTopics = buildSuperTopicHotTopicItems(posts, "曼城", limit = 3)
        assertEquals(listOf("欧冠淘汰赛", "冬窗转会"), hotTopics.map { it.item.title })
        assertEquals("3条讨论", hotTopics.first().item.detail)

        val suggestions = buildSuperTopicLocalSuggestions(posts, "欧冠", "曼城", limit = 5)
        assertTrue(suggestions.contains("欧冠淘汰赛"))

        val users = buildSuperTopicMatchedUsers(posts, "蓝月", limit = 5)
        assertEquals(listOf("蓝月前线", "蓝月战术"), users.map { it.name })
    }

    @Test
    fun extractsHotWordsExcludingTopicNameAndSuperTopicTags() {
        val posts = listOf(
            status("1", "#曼城# #欧冠# #曼城超话# #德比#"),
            status("2", "#欧冠# #瓜迪奥拉# #转会#"),
            status("3", "#欧冠# #德比# #哈兰德#"),
        )
        val hot = extractSuperTopicHotWords(posts, "曼城", limit = 3)
        assertEquals(listOf("欧冠", "德比", "瓜迪奥拉"), hot)
    }
}
