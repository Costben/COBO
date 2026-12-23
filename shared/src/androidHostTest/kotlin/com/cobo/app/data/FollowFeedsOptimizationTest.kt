package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowFeedsOptimizationTest {

    private fun status(id: String, uid: String = "u1"): Status = Status(
        id = id,
        mid = id,
        user = User(id = uid, name = "user_$uid", avatar = ""),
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

    private fun superTopicCard(id: String, name: String = "超话$id"): JSONObject = JSONObject()
        .put("card_type", 8)
        .put("scheme", "sinaweibo://pageinfo?containerid=${id}_-_feed")
        .put("title_sub", name)
        .put("buttons", JSONArray().put(JSONObject().put("name", "已关注").put("type", "unfollow")))

    @Test
    fun tagCursorV2_roundTripsDesktopCursorAndMigratesV1() {
        val entries = linkedMapOf(
            "101" to TagUserCursor(serverCursor = "wb:2:999", emittedOldestId = "888", exhausted = false),
            "102" to TagUserCursor(serverCursor = null, emittedOldestId = "555", exhausted = true),
        )
        val encoded = encodeTagCursorV2(entries)
        assertEquals(entries, parseTagCursorV2(encoded))

        val legacy = encodeTagCursor(linkedMapOf("1" to "4870000000000000", "2" to ""))
        val migrated = parseTagCursorV2(legacy)
        assertEquals(
            TagUserCursor(serverCursor = "4870000000000000", emittedOldestId = "4870000000000000", exhausted = false),
            migrated["1"],
        )
        assertEquals(TagUserCursor(exhausted = true), migrated["2"])
        assertTrue(parseTagCursorV2("{broken").isEmpty())
    }

    @Test
    fun partitionTagFeedPool_keepsOverflowAndUnreachedUsersAlive() {
        val uids = listOf("a", "b", "c")
        val pool = linkedMapOf(
            "a" to listOf(status("100", "a"), status("80", "a"), status("60", "a")),
            "b" to listOf(status("90", "b"), status("70", "b")),
            // "c" 模拟超时/失败未返回，不应被标为 exhausted
        )
        val first = partitionTagFeedPool(
            uids = uids,
            poolByUid = pool,
            previousCursors = emptyMap(),
            serverNextCursorByUid = mapOf("a" to "wb:2:60", "b" to null),
            serverExhaustedUids = setOf("b"),
            pageSize = 3,
        )
        assertEquals(listOf("100", "90", "80"), first.pageItems.map { it.id })
        assertEquals(listOf("60"), first.remainingByUid["a"]?.map { it.id })
        assertEquals(listOf("70"), first.remainingByUid["b"]?.map { it.id })
        assertEquals("80", first.nextCursors["a"]?.emittedOldestId)
        assertEquals("wb:2:60", first.nextCursors["a"]?.serverCursor)
        assertTrue(first.nextCursors["b"]!!.serverExhausted)
        assertFalse(first.nextCursors["b"]!!.exhausted) // 还有缓冲 "70" 未吐出
        assertFalse(first.nextCursors["c"]!!.exhausted) // 未拉取到，不得误标到底
        assertTrue(first.hasMore)

        val second = partitionTagFeedPool(
            uids = uids,
            poolByUid = first.remainingByUid,
            previousCursors = first.nextCursors,
            serverNextCursorByUid = mapOf("a" to null, "c" to null),
            serverExhaustedUids = setOf("a", "c"),
            pageSize = 5,
        )
        assertEquals(listOf("70", "60"), second.pageItems.map { it.id })
        assertTrue(second.remainingByUid.isEmpty())
        assertTrue(second.nextCursors["a"]!!.exhausted)
        assertTrue(second.nextCursors["b"]!!.exhausted)
        assertTrue(second.nextCursors["c"]!!.exhausted)
        assertFalse(second.hasMore)
    }

    @Test
    fun secretFollowParsing_preservesUnfollowedAuthorsButDropsAds() {
        val secretPost = JSONObject(
            """
            {
              "id": "9001",
              "text": "secret follow post",
              "user": {"id": "555", "screen_name": "Secret", "following": false}
            }
            """.trimIndent(),
        )
        val adPost = JSONObject(
            """
            {
              "id": "9002",
              "text": "promoted ad",
              "mark": "reallog_mark_ad:123",
              "user": {"id": "666", "screen_name": "Ad", "following": false}
            }
            """.trimIndent(),
        )
        val arr = JSONArray().put(secretPost).put(adPost)
        assertEquals(
            listOf("9001"),
            statusesOf(arr, requireFollowedAuthor = false, selfUid = "777").map { it.id },
        )
    }

    @Test
    fun parseFollowedSuperTopicCardListPage_supportsSinceIdInfoPageTotalAndBounds() {
        val t1 = "100808" + "a".repeat(32)
        val t2 = "100808" + "b".repeat(32)
        val withSince = JSONObject()
            .put("cardlistInfo", JSONObject().put("since_id", "cursor_2"))
            .put("cards", JSONArray().put(superTopicCard(t1)))
        val (pageSince, nextSince) = parseFollowedSuperTopicCardListPage(withSince, page = 1)
        assertEquals(listOf(t1), pageSince.items.map { it.id })
        assertTrue(pageSince.hasMore)
        assertEquals("cursor_2", nextSince)
        assertEquals(2, pageSince.maxPage)

        val withPage = JSONObject()
            .put("cardlistInfo", JSONObject().put("page", 4))
            .put("cards", JSONArray().put(superTopicCard(t1)))
        val (pageInfo, nullSince) = parseFollowedSuperTopicCardListPage(withPage, page = 2)
        assertTrue(pageInfo.hasMore)
        assertEquals(4, pageInfo.maxPage)
        assertNull(nullSince)

        val withTotal = JSONObject()
            .put("cardlistInfo", JSONObject().put("total", 45))
            .put("cards", JSONArray().put(superTopicCard(t2)))
        val (pageTotal, _) = parseFollowedSuperTopicCardListPage(withTotal, page = 2)
        assertTrue(pageTotal.hasMore)

        val emptyRoot = JSONObject()
            .put("cardlistInfo", JSONObject().put("since_id", "ignored"))
            .put("cards", JSONArray())
        assertFalse(parseFollowedSuperTopicCardListPage(emptyRoot, page = 1).first.hasMore)

        val atLimit = JSONObject()
            .put("cardlistInfo", JSONObject().put("since_id", "cursor_51").put("total", 2000))
            .put("cards", JSONArray().put(superTopicCard(t1)))
        assertFalse(
            parseFollowedSuperTopicCardListPage(atLimit, page = FOLLOWED_SUPERTOPICS_PAGE_LIMIT).first.hasMore,
        )
    }

    @Test
    fun resolveLocalFollowAccount_usesCurrentSessionWhenUnsetOrSameUid() {
        val current = Account(uid = "100", name = "Me", avatar = "", cookie = "SUB=stale_copy")
        val otherCookie = Account(uid = "200", name = "Alt", avatar = "", cookie = "SUB=alt_sub")
        val otherGsid = Account(uid = "300", name = "AltClient", avatar = "", cookie = "", gsid = "gsid_300")
        val emptyCreds = Account(uid = "400", name = "Empty", avatar = "", cookie = "", gsid = "")
        val accounts = listOf(current, otherCookie, otherGsid, emptyCreds)

        assertNull(resolveLocalFollowAccount("", "100", accounts))
        assertNull(resolveLocalFollowAccount("   ", "100", accounts))
        assertNull(resolveLocalFollowAccount("100", "100", accounts))
        assertEquals(otherCookie, resolveLocalFollowAccount("200", "100", accounts))
        assertEquals(otherGsid, resolveLocalFollowAccount("300", "100", accounts))
        assertNull(resolveLocalFollowAccount("400", "100", accounts))
        assertNull(resolveLocalFollowAccount("999", "100", accounts))
    }
}
