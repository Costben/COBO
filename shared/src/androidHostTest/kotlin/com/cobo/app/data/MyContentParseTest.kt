package com.cobo.app.data

import com.cobo.app.json.JSONObject
import com.cobo.app.platform.PlatformContext
import com.cobo.app.ui.components.ImageSaveState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class MyContentParseTest {

    @Test
    fun extractLikeTabContainerId_findsLikeTabAcrossShapes() {
        val clientProfile = JSONObject(
            """
            {
              "tabsInfo": {
                "tabs": [
                  {"tabKey": "weibo", "title": "微博", "containerid": "10760312345"},
                  {"tabKey": "like", "title": "赞", "containerid": "23086912345_-_mix"}
                ]
              }
            }
            """.trimIndent()
        )
        assertEquals("23086912345_-_mix", extractLikeTabContainerId(clientProfile))

        val webProfile = JSONObject(
            """
            {
              "ok": 1,
              "data": {
                "tabsInfo": {
                  "tabs": [
                    {"tab_type": "weibo", "title": "微博", "containerid": "10760312345"},
                    {"tab_type": "like", "title": "赞", "containerid": "23086912345"}
                  ]
                }
              }
            }
            """.trimIndent()
        )
        assertEquals("23086912345", extractLikeTabContainerId(webProfile))
        assertNull(extractLikeTabContainerId(JSONObject("{}")))
    }

    @Test
    fun parseCloudFavoritesPayload_parsesClientAndDesktopFormats() {
        val clientRoot = JSONObject(
            """
            {
              "favorites": [
                {"favorited_time": "2026-11-22", "status": {"id": "5001", "text": "第一条收藏"}},
                {"favorited_time": "2026-11-21", "status": {"id": "5002", "text": "第二条收藏"}}
              ],
              "total_number": 25
            }
            """.trimIndent()
        )
        val clientPage = parseCloudFavoritesPayload(clientRoot, page = 1, pageSize = 20)
        assertEquals(listOf("5001", "5002"), clientPage.items.map { it.id })
        assertTrue(clientPage.items.all { it.favorited })
        assertTrue(clientPage.items[0].favoritedTimeMillis > clientPage.items[1].favoritedTimeMillis)
        assertEquals("2", clientPage.sinceId)

        // weibo.com/ajax/favorites/all_fav 不带 with_total 时返回 data 数组
        val desktopArrayRoot = JSONObject(
            """
            {
              "ok": 1,
              "count": 20,
              "data": [
                {"id": "5010", "text": "数组格式收藏一"},
                {"id": "5011", "text": "数组格式收藏二"}
              ]
            }
            """.trimIndent()
        )
        val desktopArrayPage = parseCloudFavoritesPayload(desktopArrayRoot, page = 1, pageSize = 20)
        assertEquals(listOf("5010", "5011"), desktopArrayPage.items.map { it.id })
        assertTrue(desktopArrayPage.items.all { it.favorited })
        assertTrue(desktopArrayPage.items.all { it.favoritedTimeMillis == 0L })
        assertNull(desktopArrayPage.sinceId)

        // weibo.com/ajax/favorites/all_fav 带 with_total=true 时返回 data.status 数组 + total_page
        val desktopWithTotalPage1 = JSONObject(
            """
            {
              "ok": 1,
              "count": 20,
              "total_page": 2,
              "data": {
                "status": [
                  {"id": "5020", "text": "with_total 第一页"}
                ],
                "total_number": 21
              }
            }
            """.trimIndent()
        )
        val withTotal1 = parseCloudFavoritesPayload(desktopWithTotalPage1, page = 1, pageSize = 20)
        assertEquals(listOf("5020"), withTotal1.items.map { it.id })
        assertTrue(withTotal1.items.all { it.favorited })
        assertEquals("2", withTotal1.sinceId)

        val desktopWithTotalPage2 = JSONObject(
            """
            {
              "ok": 1,
              "count": 20,
              "total_page": 2,
              "data": {
                "status": [
                  {"id": "5021", "text": "with_total 第二页"}
                ],
                "total_number": 21
              }
            }
            """.trimIndent()
        )
        val withTotal2 = parseCloudFavoritesPayload(desktopWithTotalPage2, page = 2, pageSize = 20)
        assertEquals(listOf("5021"), withTotal2.items.map { it.id })
        assertNull(withTotal2.sinceId)

        // 兼容旧版 data.list 结构
        val desktopLastPage = JSONObject(
            """
            {
              "ok": 1,
              "data": {
                "list": [
                  {"id": "5003", "text": "最后一条收藏"}
                ],
                "total_number": 21
              }
            }
            """.trimIndent()
        )
        val page2 = parseCloudFavoritesPayload(desktopLastPage, page = 2, pageSize = 20)
        assertEquals(listOf("5003"), page2.items.map { it.id })
        assertNull(page2.sinceId)
    }

    @Test
    fun parseCloudFavoritesPayload_handlesRawCountServerPageSizeTotalAliasAndPromotedPosts() {
        val rawTwentyWithOneInvalid = (1..19).joinToString(",") { idx ->
            """{"id":"900$idx","text":"收藏 $idx"}"""
        } + """,{"text":"缺失 id 的失效占位"}"""
        val noTotalRoot = JSONObject("""{"ok":1,"data":[$rawTwentyWithOneInvalid]}""")
        val noTotalPage = parseCloudFavoritesPayload(noTotalRoot, page = 1, pageSize = 20)
        assertEquals(19, noTotalPage.items.size)
        assertEquals("2", noTotalPage.sinceId)

        val sixteenItems = (1..16).joinToString(",") { idx ->
            """{"id":"910$idx","text":"16条页 $idx"}"""
        }
        val customPageSizeRoot = JSONObject(
            """{"ok":1,"count":16,"data":{"status":[$sixteenItems],"total_number":55}}""",
        )
        val page3 = parseCloudFavoritesPayload(customPageSizeRoot, page = 3, pageSize = 20)
        assertEquals(16, page3.items.size)
        assertEquals("4", page3.sinceId)

        val totalAliasRoot = JSONObject(
            """{"ok":1,"total":40,"data":[{"id":"9201","text":"total 别名"}]}""",
        )
        assertEquals("2", parseCloudFavoritesPayload(totalAliasRoot, page = 1, pageSize = 20).sinceId)

        val nestedDataRoot = JSONObject(
            """
            {
              "ok": 1,
              "total_page": 5,
              "data": {
                "data": [
                  {
                    "favorited_time": "2026-11-22",
                    "status": {"id": "9301", "text": "嵌套收藏", "mblogtypename": "推广", "ad_info": {"id": "1"}}
                  }
                ]
              }
            }
            """.trimIndent(),
        )
        val nestedPage = parseCloudFavoritesPayload(nestedDataRoot, page = 1, pageSize = 20)
        assertEquals(listOf("9301"), nestedPage.items.map { it.id })
        assertTrue(nestedPage.items.single().favoritedTimeMillis > 0L)
        assertEquals("2", nestedPage.sinceId)

        val allInvalidPage = JSONObject("""{"ok":1,"total_page":5,"data":{"status":[{"text":"坏数据"}]}}""")
        assertEquals("3", parseCloudFavoritesPayload(allInvalidPage, page = 2, pageSize = 20).sinceId)

        val emptyServerPage = JSONObject("""{"ok":1,"total_page":5,"data":{"status":[]}}""")
        assertNull(parseCloudFavoritesPayload(emptyServerPage, page = 3, pageSize = 20).sinceId)
    }

    @Test
    fun parseCloudFavoritesPayload_supportsAliasesSixteenPerPageAndStopsOnEmpty() {
        val sixteenItems = (1..16).joinToString(",") { idx ->
            """{"id":"940$idx","text":"16条无count $idx"}"""
        }
        assertEquals(
            "3",
            parseCloudFavoritesPayload(
                JSONObject("""{"ok":1,"data":{"status":[$sixteenItems],"total_number":35}}"""),
                page = 2,
                pageSize = 20,
            ).sinceId,
        )
        assertEquals(
            "2",
            parseCloudFavoritesPayload(
                JSONObject("""{"ok":1,"data":{"status":[$sixteenItems],"total_number":19}}"""),
                page = 1,
                pageSize = 20,
            ).sinceId,
        )
        assertNull(
            parseCloudFavoritesPayload(
                JSONObject("""{"ok":1,"data":{"status":[$sixteenItems],"total_number":32}}"""),
                page = 2,
                pageSize = 20,
            ).sinceId,
        )

        val single = """[{"id":"9501","text":"别名测试"}]"""
        assertEquals("2", parseCloudFavoritesPayload(JSONObject("""{"ok":1,"max_page":3,"data":{"status":$single}}"""), page = 1).sinceId)
        assertNull(parseCloudFavoritesPayload(JSONObject("""{"ok":1,"max_page":2,"data":{"status":$single}}"""), page = 2).sinceId)
        assertEquals("2", parseCloudFavoritesPayload(JSONObject("""{"ok":1,"data":{"status":$single,"has_more":true}}"""), page = 1).sinceId)
        assertNull(parseCloudFavoritesPayload(JSONObject("""{"ok":1,"data":{"status":[$sixteenItems],"has_more":false}}"""), page = 1).sinceId)
        assertEquals("2", parseCloudFavoritesPayload(JSONObject("""{"ok":1,"data":{"status":$single,"next_cursor_str":"5123456789"}}"""), page = 1).sinceId)
        assertEquals("2", parseCloudFavoritesPayload(JSONObject("""{"ok":1,"data":{"status":$single,"next_cursor":"5123456789"}}"""), page = 1).sinceId)
        assertEquals("2", parseCloudFavoritesPayload(JSONObject("""{"ok":1,"data":{"status":$single,"since_id":"5123456789"}}"""), page = 1).sinceId)
        assertEquals("2", parseCloudFavoritesPayload(JSONObject("""{"ok":1,"data":{"status":$single,"max_id":"5123456789"}}"""), page = 1).sinceId)
        assertNull(parseCloudFavoritesPayload(JSONObject("""{"ok":1,"data":{"status":$single,"next_cursor":"0","max_id":"null"}}"""), page = 1).sinceId)

        // 空原始页即使带 has_more / max_page / next_cursor 也必须停止。
        assertNull(
            parseCloudFavoritesPayload(
                JSONObject("""{"ok":1,"max_page":5,"data":{"status":[],"has_more":true,"next_cursor":"5123456789"}}"""),
                page = 1,
            ).sinceId,
        )
    }

    @Test
    fun parseCloudFavoritesPayload_marksPartialWhenServerDeclaresMoreButReturnsEmptyPage() {
        val truncatedRoot = JSONObject("""{"ok":1,"total_page":5,"data":{"status":[]}}""")
        val truncated = parseCloudFavoritesPayload(truncatedRoot, page = 2, pageSize = 20)
        assertNull(truncated.sinceId)
        assertTrue(truncated.items.isEmpty())
        assertEquals(PARTIAL_CONTENT_REASON, truncated.partialReason)

        val totalTruncatedRoot = JSONObject("""{"ok":1,"total_number":45,"data":[]}""")
        val totalTruncated = parseCloudFavoritesPayload(totalTruncatedRoot, page = 2, pageSize = 20)
        assertNull(totalTruncated.sinceId)
        assertEquals(PARTIAL_CONTENT_REASON, totalTruncated.partialReason)

        val naturalEnd = JSONObject("""{"ok":1,"total_page":2,"data":{"status":[]}}""")
        assertNull(parseCloudFavoritesPayload(naturalEnd, page = 2, pageSize = 20).partialReason)
    }

    @Test
    fun mergeSyncedFavorites_preservesNewest500OrderAndLocalFavorites() {
        fun sample(id: String) = Status(
            id = id,
            mid = id,
            textHtml = "fav-$id",
            createdAt = "",
            source = "",
            user = User(id = "u1", name = "tester", avatar = ""),
        )

        val dir = java.nio.file.Files.createTempDirectory("sync-favs-test").toFile()
        try {
            val store = Store(baseDir = com.cobo.app.platform.PlatformFile(dir.path))

            // 1. 超过 500 条（新→旧 550..1）：保留最新 500 条（550..51）且顺序仍为新→旧。
            val over500 = (550 downTo 1).map { sample(it.toString()) }
            val addedInitial = store.mergeSyncedFavorites(over500)
            val savedInitial = store.favorites()
            assertEquals(500, addedInitial)
            assertEquals(500, savedInitial.size)
            assertEquals((550 downTo 51).map { it.toString() }, savedInitial.map { it.id })
            assertTrue(savedInitial.all { it.favorited })

            // 2. 再次同步且云端新增 5 条（555..551）：最新 5 条置顶，最旧 5 条（55..51）自然淘汰。
            val resynced = (555 downTo 51).map { sample(it.toString()) }
            val addedResync = store.mergeSyncedFavorites(resynced)
            val savedResync = store.favorites()
            assertEquals(5, addedResync)
            assertEquals(500, savedResync.size)
            assertEquals((555 downTo 56).map { it.toString() }, savedResync.map { it.id })

            // 3. 常规合并（少于 500 条）：保留既有本地收藏且去重，云端新项保持新→旧顺序。
            val smallDir = java.nio.file.Files.createTempDirectory("sync-favs-small").toFile()
            try {
                val smallStore = Store(baseDir = com.cobo.app.platform.PlatformFile(smallDir.path))
                smallStore.addFavorite(sample("local_only"))
                smallStore.addFavorite(sample("200"))
                val addedSmall = smallStore.mergeSyncedFavorites(listOf(sample("300"), sample("200"), sample("100")))
                assertEquals(2, addedSmall)
                assertEquals(listOf("300", "200", "100", "local_only"), smallStore.favorites().map { it.id })
            } finally {
                smallDir.deleteRecursively()
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun parseCloudFavoritesPayload_throwsOnErrorOk() {
        val expiredRoot = JSONObject("""{"ok": -100, "msg": "登录已过期"}""")
        try {
            parseCloudFavoritesPayload(expiredRoot, page = 1)
            fail("Expected ApiException when ok != 1")
        } catch (e: ApiException) {
            assertEquals("-100", e.errno)
            assertEquals("登录已过期", e.message)
        }
    }

    @Test
    fun favoriteErrorHelpers_handleIdempotentAndReadableErrors() {
        assertTrue(
            isAlreadyMatchingFavoriteState(
                ApiException("you have collected this status!", errno = "20704"),
                targetFavorited = true,
            ),
        )
        assertTrue(
            isAlreadyMatchingFavoriteState(
                ApiHttpException(400, """{"ok":0,"message":"you have collected this status!"}"""),
                targetFavorited = true,
            ),
        )
        assertTrue(
            isAlreadyMatchingFavoriteState(
                ApiException("you have not collected this status!", errno = "20705"),
                targetFavorited = false,
            ),
        )
        assertFalse(
            isAlreadyMatchingFavoriteState(
                ApiException("permission denied", errno = "10008"),
                targetFavorited = true,
            ),
        )
        assertEquals(
            "收藏数量已达上限",
            formatFavoriteErrorMessage(
                ApiHttpException(400, """{"ok":0,"message":"收藏数量已达上限"}"""),
            ),
        )
    }

    @Test
    fun imageSaveState_flashNotifiesToastSink() {
        val messages = mutableListOf<String>()
        val state = ImageSaveState(
            context = PlatformContext(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            onNotify = { messages.add(it) },
        )
        state.flash("已保存到相册")
        state.flash("   ")
        assertEquals(listOf("已保存到相册"), messages)
        assertEquals("已保存到相册", state.hud)
        assertEquals(1, state.tick)
    }

    @Test
    fun imageSaveState_saveOneEmitsSingleResultToast() {
        val messages = mutableListOf<String>()
        val state = ImageSaveState(
            context = PlatformContext(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            onNotify = { messages.add(it) },
            saveStill = { Result.success(Unit) },
            saveLive = { Result.success(Unit) },
        )
        state.saveOne("https://wx1.sinaimg.cn/large/demo.jpg")
        assertEquals(listOf("已保存到相册"), messages)

        messages.clear()
        state.saveOne(
            com.cobo.app.ui.components.SaveImageItem(
                url = "https://wx1.sinaimg.cn/large/demo.jpg",
                liveUrl = "https://video.weibo.com/live.mov",
            ),
        )
        assertEquals(listOf("已保存实况图到相册"), messages)
    }

    @Test
    fun imageSaveState_saveAllEmitsSingleSummaryToast() {
        val messages = mutableListOf<String>()
        val state = ImageSaveState(
            context = PlatformContext(),
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            onNotify = { messages.add(it) },
            saveStill = { Result.success(Unit) },
        )
        state.saveAll(
            listOf(
                com.cobo.app.ui.components.SaveImageItem("https://wx1.sinaimg.cn/large/a.jpg"),
                com.cobo.app.ui.components.SaveImageItem("https://wx1.sinaimg.cn/large/b.jpg"),
            ),
        )
        assertEquals(listOf("已保存 2 张到相册"), messages)
    }
}
