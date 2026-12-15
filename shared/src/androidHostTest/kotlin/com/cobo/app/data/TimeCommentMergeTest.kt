package com.cobo.app.data

import com.cobo.app.json.JSONObject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** C10: 按时间查看评论默认合并楼中楼，且支持开关切回平铺时间流与多通道回落。 */
class TimeCommentMergeTest {

    private fun pageOf(vararg ids: String, maxId: String = "", nextPage: Int = 0) = CommentPage(
        items = ids.map { id ->
            Comment(
                id = id,
                textHtml = "评论$id",
                user = User(id = "u$id", name = "用户$id", avatar = ""),
                createdAt = "Tue Dec 15 14:00:00 +0800 2026",
                likes = 0,
            )
        },
        maxId = maxId,
        maxIdType = 0,
        nextPage = nextPage,
    )

    @Test
    fun mergeEnabled_prefersDesktopFirstAndContinuesWithDcCursor() = runBlocking {
        val calls = mutableListOf<String>()
        val page1 = resolveTimeCommentsWithFallback(
            curPage = 1,
            maxId = null,
            mergeTimeReplies = true,
            isClientChannel = true,
            fetchDesktop = { cursor ->
                calls += "desktop:${cursor.orEmpty()}"
                pageOf("100", "90", maxId = "dc:90", nextPage = 2)
            },
            fetchClientFlat = {
                calls += "client"
                pageOf("c1")
            },
            fetchMobileFlat = {
                calls += "mobile"
                pageOf("m1")
            },
        )
        assertEquals(listOf("100", "90"), page1.items.map { it.id })
        assertEquals("dc:90", page1.maxId)
        assertEquals(2, page1.nextPage)

        val page2 = resolveTimeCommentsWithFallback(
            curPage = 2,
            maxId = "dc:90",
            mergeTimeReplies = true,
            isClientChannel = true,
            fetchDesktop = { cursor ->
                calls += "desktop:${cursor.orEmpty()}"
                pageOf("80", maxId = "", nextPage = 0)
            },
            fetchClientFlat = {
                calls += "client"
                pageOf("c2")
            },
            fetchMobileFlat = {
                calls += "mobile"
                pageOf("m2")
            },
        )
        assertEquals(listOf("80"), page2.items.map { it.id })
        assertEquals(listOf("desktop:", "desktop:90"), calls)
    }

    @Test
    fun mergeEnabled_fallsBackToFlatWhenDesktopRejected() = runBlocking {
        val calls = mutableListOf<String>()
        val clientFallback = resolveTimeCommentsWithFallback(
            curPage = 1,
            maxId = null,
            mergeTimeReplies = true,
            isClientChannel = true,
            fetchDesktop = {
                calls += "desktop"
                throw ApiHttpException(432, "desktop 432")
            },
            fetchClientFlat = {
                calls += "client"
                pageOf("c1", nextPage = 2)
            },
            fetchMobileFlat = {
                calls += "mobile"
                pageOf("m1", nextPage = 2)
            },
        )
        assertEquals(listOf("c1"), clientFallback.items.map { it.id })
        assertEquals(listOf("desktop", "client"), calls)

        calls.clear()
        val mobileFallback = resolveTimeCommentsWithFallback(
            curPage = 1,
            maxId = null,
            mergeTimeReplies = true,
            isClientChannel = false,
            fetchDesktop = {
                calls += "desktop"
                throw ApiHttpException(432, "desktop 432")
            },
            fetchClientFlat = {
                calls += "client"
                pageOf("c1")
            },
            fetchMobileFlat = {
                calls += "mobile"
                pageOf("m1", nextPage = 2)
            },
        )
        assertEquals(listOf("m1"), mobileFallback.items.map { it.id })
        assertEquals(listOf("desktop", "mobile"), calls)
    }

    @Test
    fun mergeDisabled_usesFlatChannelsDirectly() = runBlocking {
        val calls = mutableListOf<String>()
        val clientPage = resolveTimeCommentsWithFallback(
            curPage = 1,
            maxId = null,
            mergeTimeReplies = false,
            isClientChannel = true,
            fetchDesktop = {
                calls += "desktop"
                pageOf("d1")
            },
            fetchClientFlat = {
                calls += "client"
                pageOf("c1", nextPage = 2)
            },
            fetchMobileFlat = {
                calls += "mobile"
                pageOf("m1")
            },
        )
        assertEquals(listOf("c1"), clientPage.items.map { it.id })
        assertEquals(listOf("client"), calls)

        calls.clear()
        val webPage = resolveTimeCommentsWithFallback(
            curPage = 1,
            maxId = null,
            mergeTimeReplies = false,
            isClientChannel = false,
            fetchDesktop = {
                calls += "desktop"
                pageOf("d1")
            },
            fetchClientFlat = {
                calls += "client"
                pageOf("c1")
            },
            fetchMobileFlat = {
                calls += "mobile"
                pageOf("m1", nextPage = 2)
            },
        )
        assertEquals(listOf("m1"), webPage.items.map { it.id })
        assertEquals(listOf("mobile"), calls)
    }

    @Test
    fun parseDesktopComments_preservesNestedRepliesAndStopsOnRepeatedCursor() {
        val root = JSONObject(
            """
            {
              "ok": 1,
              "data": [
                {
                  "idstr": "5001",
                  "text": "主评论",
                  "created_at": "Tue Dec 15 13:00:00 +0800 2026",
                  "like_counts": 3,
                  "total_number": 68,
                  "user": {"id": 10, "screen_name": "楼主"},
                  "comments": [
                    {
                      "idstr": "5002",
                      "text": "回复@甲:子回复",
                      "created_at": "Tue Dec 15 16:59:00 +0800 2026",
                      "like_counts": 1,
                      "user": {"id": 11, "screen_name": "回复者"}
                    }
                  ]
                }
              ],
              "max_id": "4999"
            }
            """.trimIndent(),
        )
        val parsed = parseDesktopComments(root, curPage = 1, isChronological = true, currentMaxId = null)
        assertEquals(1, parsed.items.size)
        val comment = parsed.items.first()
        assertEquals(68, comment.replyCount)
        assertEquals(listOf("5002"), comment.replies.map { it.id })
        assertEquals("dc:4999", parsed.maxId)
        assertEquals(2, parsed.nextPage)

        val repeated = parseDesktopComments(root, curPage = 2, isChronological = true, currentMaxId = "4999")
        assertTrue(repeated.maxId.isEmpty())
        assertEquals(0, repeated.nextPage)
    }
}
