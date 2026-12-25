package com.cobo.app.screen

import com.cobo.app.data.ApiException
import com.cobo.app.data.FollowedSuperTopic
import com.cobo.app.data.FollowedSuperTopicPage
import com.cobo.app.data.SuperTopicCheckInResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowedSuperTopicsStoreTest {
    private val id1 = "100808" + "1".repeat(32)
    private val id2 = "100808" + "2".repeat(32)
    private val id3 = "100808" + "3".repeat(32)

    private fun topic(id: String, name: String) = FollowedSuperTopic(id, name, "https://example.test/$name.jpg")

    @Test
    fun paginatesAndDeduplicatesAcrossPages() = runBlocking {
        val requested = mutableListOf<Int>()
        val store = FollowedSuperTopicsStore { page ->
            requested += page
            when (page) {
                1 -> FollowedSuperTopicPage(listOf(topic(id1, "甲")), page = 1, maxPage = 2, hasMore = true)
                else -> FollowedSuperTopicPage(
                    listOf(topic(id1, "重复甲"), topic(id2, "乙")),
                    page = 2,
                    maxPage = 2,
                    hasMore = false,
                )
            }
        }

        store.refresh()
        assertEquals(listOf(1), requested)
        assertEquals(listOf(id1), store.items.map { it.id })
        assertTrue(store.hasLoaded)
        assertTrue(store.hasMore)

        store.loadMore()
        assertEquals(listOf(1, 2), requested)
        assertEquals(listOf(id1, id2), store.items.map { it.id })
        assertEquals(listOf("甲", "乙"), store.items.map { it.name })
        assertFalse(store.hasMore)
        assertNull(store.loadMoreError)
    }

    @Test
    fun failureNeverMarksLoadedAndAuthErrorSetsLoginRequired() = runBlocking {
        val store = FollowedSuperTopicsStore {
            throw ApiException("登录态已失效", "-100")
        }

        store.refresh()
        assertFalse(store.hasLoaded)
        assertTrue(store.items.isEmpty())
        assertTrue(store.loginRequired)
        assertEquals("登录态已失效", store.error)
    }

    @Test
    fun emptyRetryEntersLoadingStateInsteadOfShowingEmpty() = runBlocking {
        var calls = 0
        val secondAttempt = CompletableDeferred<FollowedSuperTopicPage>()
        val store = FollowedSuperTopicsStore {
            calls++
            when (calls) {
                1 -> FollowedSuperTopicPage(emptyList(), page = 1, maxPage = 0, hasMore = false)
                2 -> throw ApiException("网络波动")
                else -> secondAttempt.await()
            }
        }

        store.refresh()
        assertTrue(store.hasLoaded)
        assertTrue(store.items.isEmpty())

        store.refresh()
        assertNotNull(store.error)

        val retryJob = launch { store.refresh() }
        yield()
        assertTrue(store.loading)
        assertNull(store.error)

        secondAttempt.complete(FollowedSuperTopicPage(listOf(topic(id3, "丙")), page = 1, maxPage = 1, hasMore = false))
        retryJob.join()
        assertFalse(store.loading)
        assertEquals(listOf(id3), store.items.map { it.id })
    }

    @Test
    fun loadMoreFailureAndDuplicatePagePreserveLoadedItems() = runBlocking {
        var failPage2 = true
        val store = FollowedSuperTopicsStore { page ->
            when (page) {
                1 -> FollowedSuperTopicPage(listOf(topic(id1, "甲")), page = 1, maxPage = 2, hasMore = true)
                else -> if (failPage2) {
                    throw ApiException("分页超时")
                } else {
                    FollowedSuperTopicPage(listOf(topic(id1, "重复甲")), page = 2, maxPage = 2, hasMore = false)
                }
            }
        }

        store.refresh()
        store.loadMore()
        assertEquals(listOf(id1), store.items.map { it.id })
        assertEquals("分页超时", store.loadMoreError)
        assertTrue(store.hasMore)

        failPage2 = false
        store.loadMore()
        assertEquals(listOf(id1), store.items.map { it.id })
        assertEquals("已关注超话分页重复，请重试", store.loadMoreError)
    }

    @Test
    fun batchCheckInLoadsAllPagesPrioritizesIronFanAndStopsOnVerify() = runBlocking {
        val checkedOrder = mutableListOf<String>()
        val store = FollowedSuperTopicsStore(
            loader = { page ->
                when (page) {
                    1 -> FollowedSuperTopicPage(
                        items = listOf(
                            FollowedSuperTopic(id1, "普通超话", null, level = 3, isIronFan = false),
                            FollowedSuperTopic(id2, "已签超话", null, level = 9, isIronFan = true, checkedInToday = true),
                        ),
                        page = 1,
                        maxPage = 2,
                        hasMore = true,
                    )
                    else -> FollowedSuperTopicPage(
                        items = listOf(
                            FollowedSuperTopic(id3, "铁粉超话", null, level = 10, isIronFan = true),
                        ),
                        page = 2,
                        maxPage = 2,
                        hasMore = false,
                    )
                }
            },
            checkInTopic = { id ->
                checkedOrder += id
                when (id) {
                    id3 -> SuperTopicCheckInResult.Success("经验+6")
                    id1 -> SuperTopicCheckInResult.Failure("需要安全验证", requiresVerify = true)
                    else -> SuperTopicCheckInResult.Success("今天已签到", alreadyCheckedIn = true)
                }
            },
            checkInDelayMs = 0L,
        )

        store.refresh()
        val summary = store.checkInAll()!!
        // 应先补拉第 2 页，再跳过已签的 id2，并优先签到铁粉超话 id3
        assertEquals(listOf(id3, id1), checkedOrder)
        assertEquals(2, summary.totalTargets)
        assertEquals(1, summary.newlyCheckedIn)
        assertEquals(1, summary.failed)
        assertTrue(summary.requiresVerify)
        assertTrue(store.items.first { it.id == id3 }.checkedInToday)
        assertEquals(TopicCheckInItemStatus.CheckedIn, store.checkInStates[id3]?.status)
        assertEquals(TopicCheckInItemStatus.RequiresVerify, store.checkInStates[id1]?.status)
    }

    @Test
    fun batchCheckInContinuesOnSingleVerifyAndStopsAfterTwoConsecutiveVerifies() = runBlocking {
        val id3 = "100808" + "c".repeat(32)
        val id4 = "100808" + "d".repeat(32)
        val checkedOrder = mutableListOf<String>()
        val store = FollowedSuperTopicsStore(
            loader = {
                FollowedSuperTopicPage(
                    items = listOf(
                        FollowedSuperTopic(id1, "单一验证", null, level = 10, isIronFan = true),
                        FollowedSuperTopic(id2, "可签超话", null, level = 9, isIronFan = true),
                        FollowedSuperTopic(id3, "连续验证一", null, level = 8, isIronFan = true),
                        FollowedSuperTopic(id4, "连续验证二", null, level = 7, isIronFan = true),
                    ),
                    page = 1,
                    maxPage = 1,
                    hasMore = false,
                )
            },
            checkInTopic = { id ->
                checkedOrder += id
                when (id) {
                    id2 -> SuperTopicCheckInResult.Success("签到成功")
                    else -> SuperTopicCheckInResult.Failure("需要安全验证", requiresVerify = true)
                }
            },
            checkInDelayMs = 0L,
        )

        store.refresh()
        val summary = store.checkInAll()!!
        // id1 单次验证后仍继续签到 id2，连续两次(id3, id4)遇到验证后才提前中止
        assertEquals(listOf(id1, id2, id3, id4), checkedOrder)
        assertEquals(1, summary.newlyCheckedIn)
        assertEquals(3, summary.failed)
        assertTrue(summary.requiresVerify)
    }

    @Test
    fun batchCheckInHonorsIronFanFilter() = runBlocking {
        val checkedOrder = mutableListOf<String>()
        val store = FollowedSuperTopicsStore(
            loader = {
                FollowedSuperTopicPage(
                    items = listOf(
                        FollowedSuperTopic(id1, "普通超话", null, level = 2, isIronFan = false),
                        FollowedSuperTopic(id2, "铁粉超话", null, level = 8, isIronFan = true),
                    ),
                    page = 1,
                    maxPage = 1,
                    hasMore = false,
                )
            },
            checkInTopic = { id ->
                checkedOrder += id
                SuperTopicCheckInResult.Success("签到成功")
            },
            checkInDelayMs = 0L,
        )

        store.refresh()
        store.setIronFanFilter(true)
        val summary = store.checkInAll()!!
        assertEquals(listOf(id2), checkedOrder)
        assertEquals(1, summary.newlyCheckedIn)
        assertEquals(1, summary.totalTargets)
    }

    @Test
    fun batchCheckInCapturesConcreteVerifyUrlAndTopicId() = runBlocking {
        val store = FollowedSuperTopicsStore(
            loader = {
                FollowedSuperTopicPage(
                    items = listOf(
                        FollowedSuperTopic(id1, "无链接验证", null, level = 10, isIronFan = true),
                        FollowedSuperTopic(id2, "带链接验证", null, level = 9, isIronFan = true),
                    ),
                    page = 1,
                    maxPage = 1,
                    hasMore = false,
                )
            },
            checkInTopic = { id ->
                when (id) {
                    id1 -> SuperTopicCheckInResult.Failure("需要安全验证", requiresVerify = true, verifyUrl = null)
                    else -> SuperTopicCheckInResult.Failure(
                        "需要安全验证",
                        requiresVerify = true,
                        verifyUrl = "https://passport.weibo.cn/security/checkin",
                    )
                }
            },
            checkInDelayMs = 0L,
        )

        store.refresh()
        val summary = store.checkInAll()!!
        assertTrue(summary.requiresVerify)
        assertEquals(id2, summary.verifyTopicId)
        assertEquals("https://passport.weibo.cn/security/checkin", summary.verifyUrl)
    }
}
