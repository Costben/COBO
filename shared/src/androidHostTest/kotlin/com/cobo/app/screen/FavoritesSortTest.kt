package com.cobo.app.screen

import com.cobo.app.data.FavoritesSortMode
import com.cobo.app.data.Status
import com.cobo.app.data.User
import com.cobo.app.data.parseCloudFavoritesPayload
import com.cobo.app.data.parseFavoriteTimeMillis
import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FavoritesSortTest {

    private fun sampleStatus(
        id: String,
        createdAt: String,
        text: String = "测试内容 $id",
        authorName: String = "测试用户",
        favoritedTimeMillis: Long = 0L,
    ): Status = Status(
        id = id,
        mid = id,
        textHtml = text,
        createdAt = createdAt,
        source = "",
        user = User(id = "u_$id", name = authorName, avatar = ""),
        favorited = true,
        favoritedTimeMillis = favoritedTimeMillis,
    )

    @Test
    fun sortStateTransitionsAndSummariesMatchSpec() {
        val initial = FavoritesSortState()
        assertEquals(FavoritesSortMode.PublishTime, initial.mode)
        assertTrue(initial.descending)
        assertEquals("发布时间 · 新到旧", initial.summary)

        val publishAsc = nextFavoritesSortState(initial, FavoritesSortMode.PublishTime)
        assertEquals(FavoritesSortMode.PublishTime, publishAsc.mode)
        assertEquals(false, publishAsc.descending)
        assertEquals("发布时间 · 旧到新", publishAsc.summary)

        val publishDescAgain = nextFavoritesSortState(publishAsc, FavoritesSortMode.PublishTime)
        assertEquals(FavoritesSortMode.PublishTime, publishDescAgain.mode)
        assertEquals(true, publishDescAgain.descending)
        assertEquals("发布时间 · 新到旧", publishDescAgain.summary)

        val favDescFromPublishAsc = nextFavoritesSortState(publishAsc, FavoritesSortMode.FavoriteTime)
        assertEquals(FavoritesSortMode.FavoriteTime, favDescFromPublishAsc.mode)
        assertEquals(true, favDescFromPublishAsc.descending)
        assertEquals("收藏时间 · 新到旧", favDescFromPublishAsc.summary)

        val favAsc = nextFavoritesSortState(favDescFromPublishAsc, FavoritesSortMode.FavoriteTime)
        assertEquals(FavoritesSortMode.FavoriteTime, favAsc.mode)
        assertEquals(false, favAsc.descending)
        assertEquals("收藏时间 · 旧到新", favAsc.summary)

        val favDescAgain = nextFavoritesSortState(favAsc, FavoritesSortMode.FavoriteTime)
        assertEquals(FavoritesSortMode.FavoriteTime, favDescAgain.mode)
        assertEquals(true, favDescAgain.descending)
        assertEquals("收藏时间 · 新到旧", favDescAgain.summary)

        val publishDescFromFavAsc = nextFavoritesSortState(favAsc, FavoritesSortMode.PublishTime)
        assertEquals(FavoritesSortMode.PublishTime, publishDescFromFavAsc.mode)
        assertEquals(true, publishDescFromFavAsc.descending)
        assertEquals("发布时间 · 新到旧", publishDescFromFavAsc.summary)

        assertEquals(FavoritesSortMode.PublishTime, FavoritesSortMode.fromKey(null))
        assertEquals(FavoritesSortMode.PublishTime, FavoritesSortMode.fromKey("unknown"))
        assertEquals(FavoritesSortMode.FavoriteTime, FavoritesSortMode.fromKey("favorite_time"))
    }

    @Test
    fun parseFavoriteTimeMillis_supportsCommonFormats() {
        val weiboFormat = parseFavoriteTimeMillis("Sun Nov 22 10:00:00 +0800 2026")
        val isoUtc = parseFavoriteTimeMillis("2026-11-22T02:00:00Z")
        val dateTime = parseFavoriteTimeMillis("2026-11-22 10:00:00")
        val dateOnlyNew = parseFavoriteTimeMillis("2026-11-22")
        val dateOnlyOld = parseFavoriteTimeMillis("2026-11-21")
        val unixSeconds = parseFavoriteTimeMillis("1732233600")
        val unixMillis = parseFavoriteTimeMillis("1732233600000")

        assertTrue(weiboFormat > 0L)
        assertEquals(weiboFormat, isoUtc)
        assertTrue(dateTime > 0L)
        assertTrue(dateOnlyNew > dateOnlyOld)
        assertEquals(unixMillis, unixSeconds)
        assertEquals(0L, parseFavoriteTimeMillis(null))
        assertEquals(0L, parseFavoriteTimeMillis(""))
        assertEquals(0L, parseFavoriteTimeMillis("not-a-date"))
    }

    @Test
    fun filterAndSortFavorites_sortsByPublishTimeAndFavoriteTimeWithFallback() {
        // 发布时间与收藏时间故意错开，以验证两个维度独立排序
        val oldestPubNewestFav = sampleStatus(
            id = "1001",
            createdAt = "2026-01-01 09:00:00",
            text = "关键词 早期发布但最新收藏",
            favoritedTimeMillis = 3000L,
        )
        val midPubMidFav = sampleStatus(
            id = "1002",
            createdAt = "2026-06-01 09:00:00",
            text = "普通内容 已删除",
            favoritedTimeMillis = 2000L,
        )
        val newestPubOldestFav = sampleStatus(
            id = "1003",
            createdAt = "2026-12-01 09:00:00",
            text = "关键词 最新发布但最早收藏",
            favoritedTimeMillis = 1000L,
        )
        val input = listOf(midPubMidFav, oldestPubNewestFav, newestPubOldestFav)

        assertEquals(
            listOf("1003", "1002", "1001"),
            filterAndSortFavorites(
                items = input,
                sortState = FavoritesSortState(FavoritesSortMode.PublishTime, descending = true),
                hideExpired = false,
                query = "",
                isDeleted = { false },
            ).map { it.id },
        )
        assertEquals(
            listOf("1001", "1002", "1003"),
            filterAndSortFavorites(
                items = input,
                sortState = FavoritesSortState(FavoritesSortMode.PublishTime, descending = false),
                hideExpired = false,
                query = "",
                isDeleted = { false },
            ).map { it.id },
        )

        // 全量含 favoritedTimeMillis 时严格按收藏时间排序
        assertEquals(
            listOf("1001", "1002", "1003"),
            filterAndSortFavorites(
                items = input,
                sortState = FavoritesSortState(FavoritesSortMode.FavoriteTime, descending = true),
                hideExpired = false,
                query = "",
                isDeleted = { false },
            ).map { it.id },
        )
        assertEquals(
            listOf("1003", "1002", "1001"),
            filterAndSortFavorites(
                items = input,
                sortState = FavoritesSortState(FavoritesSortMode.FavoriteTime, descending = false),
                hideExpired = false,
                query = "",
                isDeleted = { false },
            ).map { it.id },
        )

        // 结合过滤失效与搜索关键词
        assertEquals(
            listOf("1001", "1003"),
            filterAndSortFavorites(
                items = input,
                sortState = FavoritesSortState(FavoritesSortMode.FavoriteTime, descending = true),
                hideExpired = true,
                query = "关键词",
                isDeleted = { it == "1002" },
            ).map { it.id },
        )

        // 发布时间缺失 createdAt 时兜底使用数字 id
        val idOnly = listOf(
            sampleStatus(id = "500", createdAt = ""),
            sampleStatus(id = "900", createdAt = ""),
        )
        assertEquals(
            listOf("900", "500"),
            filterAndSortFavorites(
                items = idOnly,
                sortState = FavoritesSortState(FavoritesSortMode.PublishTime, descending = true),
                hideExpired = false,
                query = "",
                isDeleted = { false },
            ).map { it.id },
        )

        // 无 favorited_time 字段（如本地收藏 / 桌面端无时间戳响应）：保序为从新到旧，反转即为从旧到新
        val withoutFavTime = listOf(
            sampleStatus(id = "a", createdAt = "2026-01-01 00:00:00"),
            sampleStatus(id = "b", createdAt = "2026-12-01 00:00:00"),
            sampleStatus(id = "c", createdAt = "2026-06-01 00:00:00"),
        )
        assertEquals(
            listOf("a", "b", "c"),
            filterAndSortFavorites(
                items = withoutFavTime,
                sortState = FavoritesSortState(FavoritesSortMode.FavoriteTime, descending = true),
                hideExpired = false,
                query = "",
                isDeleted = { false },
            ).map { it.id },
        )
        assertEquals(
            listOf("c", "b", "a"),
            filterAndSortFavorites(
                items = withoutFavTime,
                sortState = FavoritesSortState(FavoritesSortMode.FavoriteTime, descending = false),
                hideExpired = false,
                query = "",
                isDeleted = { false },
            ).map { it.id },
        )

        // 仅部分条目含 favorited_time 时避免缺失项被视作 0 跳到极早/极晚，回退原始顺序/反转
        val mixedFavTime = listOf(
            sampleStatus(id = "first", createdAt = "2026-01-01 00:00:00", favoritedTimeMillis = 0L),
            sampleStatus(id = "second", createdAt = "2026-06-01 00:00:00", favoritedTimeMillis = 5000L),
            sampleStatus(id = "third", createdAt = "2026-12-01 00:00:00", favoritedTimeMillis = 1000L),
        )
        assertEquals(
            listOf("first", "second", "third"),
            filterAndSortFavorites(
                items = mixedFavTime,
                sortState = FavoritesSortState(FavoritesSortMode.FavoriteTime, descending = true),
                hideExpired = false,
                query = "",
                isDeleted = { false },
            ).map { it.id },
        )
        assertEquals(
            listOf("third", "second", "first"),
            filterAndSortFavorites(
                items = mixedFavTime,
                sortState = FavoritesSortState(FavoritesSortMode.FavoriteTime, descending = false),
                hideExpired = false,
                query = "",
                isDeleted = { false },
            ).map { it.id },
        )
    }

    @Test
    fun parseCloudFavoritesPayload_extractsFavoriteTimestampAcrossFormats() {
        val clientOutOfOrder = JSONObject(
            """
            {
              "favorites": [
                {"favorited_time": "2026-11-20", "status": {"id": "7001", "text": "旧收藏"}},
                {"fav_time": "2026-11-23", "status": {"id": "7002", "text": "新收藏"}}
              ]
            }
            """.trimIndent(),
        )
        val parsedClient = parseCloudFavoritesPayload(clientOutOfOrder, page = 1)
        assertEquals(
            listOf("7002", "7001"),
            filterAndSortFavorites(
                items = parsedClient.items,
                sortState = FavoritesSortState(FavoritesSortMode.FavoriteTime, descending = true),
                hideExpired = false,
                query = "",
                isDeleted = { false },
            ).map { it.id },
        )

        val desktopWithFavTime = JSONObject(
            """
            {
              "ok": 1,
              "data": [
                {"id": "8001", "text": "条目一", "favorited_time": 1732233600},
                {"id": "8002", "text": "条目二", "favorited_time": 1732320000}
              ]
            }
            """.trimIndent(),
        )
        val parsedDesktop = parseCloudFavoritesPayload(desktopWithFavTime, page = 1)
        assertEquals(
            listOf("8002", "8001"),
            filterAndSortFavorites(
                items = parsedDesktop.items,
                sortState = FavoritesSortState(FavoritesSortMode.FavoriteTime, descending = true),
                hideExpired = false,
                query = "",
                isDeleted = { false },
            ).map { it.id },
        )
    }
}
