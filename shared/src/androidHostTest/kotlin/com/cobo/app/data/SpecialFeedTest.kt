package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecialFeedTest {

    private fun status(id: String): Status = Status(
        id = id,
        mid = id,
        user = User(id = "u$id", name = "user$id", avatar = ""),
        textHtml = "post $id",
        createdAt = "",
        source = "",
        reposts = 0,
        comments = 0,
        attitudes = 0,
        liked = false,
        pics = emptyList(),
        video = null,
        retweeted = null,
    )

    @Test
    fun findGroupIdByTitle_supportsGidListIdIdstrAndName() {
        val root = JSONObject(
            """
            {
              "groups": [
                {
                  "title": "默认分组",
                  "group": [
                    {"title": "好友圈", "list_id": "10009001"},
                    {"name": "特别关注", "idstr": "4040233714204024"}
                  ]
                }
              ]
            }
            """.trimIndent(),
        )
        assertEquals("10009001", findGroupIdByTitle(root, "好友圈"))
        assertEquals("4040233714204024", findGroupIdByTitle(root, "特别关注"))
        assertNull(findGroupIdByTitle(root, "不存在的组"))
    }

    @Test
    fun withSpecialDesktopCursor_prefixesNonEmptyCursorOnce() {
        val raw = FeedPage(listOf(status("100")), "99")
        val prefixed = withSpecialDesktopCursor(raw)
        assertEquals("sg:99", prefixed.sinceId)
        assertEquals("sg:99", withSpecialDesktopCursor(prefixed).sinceId)
        assertNull(withSpecialDesktopCursor(FeedPage(listOf(status("100")), null)).sinceId)
    }

    @Test
    fun mergeFeedPagesDescending_dedupesAndKeepsPrimaryCursor() {
        val primary = FeedPage(listOf(status("300"), status("100")), "sg:100")
        val merged = mergeFeedPagesDescending(primary, listOf(status("400"), status("300"), status("200")))
        assertEquals(listOf("400", "300", "200", "100"), merged.items.map { it.id })
        assertEquals("sg:100", merged.sinceId)
    }

    @Test
    fun specialFollowFlag_protectsAuthorFromFollowFeedDrop() {
        val specialPost = JSONObject(
            """
            {
              "id": "5001",
              "text": "special author post",
              "user": {"id": "123", "screen_name": "Special", "following": false, "special_follow": true},
              "promotion": {"type": "self"}
            }
            """.trimIndent(),
        )
        val injectedAd = JSONObject(
            """
            {
              "id": "5002",
              "text": "injected ad",
              "user": {"id": "999", "screen_name": "Ad", "following": false, "special_follow": false}
            }
            """.trimIndent(),
        )
        assertFalse(specialPost.isUnfollowedInjectedInFollowFeed(selfUid = "777"))
        assertFalse(specialPost.shouldDropAsPromoted(requireFollowedAuthor = true, selfUid = "777"))
        assertTrue(injectedAd.isUnfollowedInjectedInFollowFeed(selfUid = "777"))

        val arr = JSONArray().put(specialPost).put(injectedAd)
        assertEquals(
            listOf("5001"),
            statusesOf(arr, requireFollowedAuthor = true, selfUid = "777").map { it.id },
        )
    }

    @Test
    fun collectStatusAuthorIds_readsIdstrThenId() {
        val arr = JSONArray()
            .put(JSONObject("""{"user":{"idstr":"111","id":222}}"""))
            .put(JSONObject("""{"user":{"id":333}}"""))
            .put(JSONObject("""{"id":"no_user"}"""))
        val out = LinkedHashSet<String>()
        collectStatusAuthorIds(arr, out)
        assertEquals(listOf("111", "333"), out.toList())
    }
}
