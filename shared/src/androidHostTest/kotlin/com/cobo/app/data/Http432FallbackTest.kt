package com.cobo.app.data

import com.cobo.app.json.JSONObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class Http432FallbackTest {

    private fun statusOf(id: String): Status = Status(
        id = id,
        mid = id,
        textHtml = "微博 $id",
        createdAt = "",
        source = "",
        user = User(id = "100", name = "测试用户", avatar = ""),
    )

    private fun userOf(id: String): User = User(
        id = id,
        name = "用户$id",
        avatar = "",
    )

    @Test
    fun likedStatuses_webLoginPrefersDesktopAndFallsBackToMobileOn432() = runBlocking {
        var clientCalled = 0
        var mobileCalled = 0
        val desktopPage = resolveLikedStatusesWithFallback(
            cursor = null,
            isClientChannel = false,
            fetchClient = {
                clientCalled++
                FeedPage(emptyList(), null)
            },
            fetchDesktop = {
                FeedPage(listOf(statusOf("1001")), "ml:2")
            },
            fetchMobile = {
                mobileCalled++
                FeedPage(listOf(statusOf("2001")), null)
            },
        )
        assertEquals(0, clientCalled)
        assertEquals(0, mobileCalled)
        assertEquals(listOf("1001"), desktopPage.items.map { it.id })
        assertEquals("ml:2", desktopPage.sinceId)

        var fallbackMobileCalled = 0
        val mobilePage = resolveLikedStatusesWithFallback(
            cursor = null,
            isClientChannel = false,
            fetchClient = { FeedPage(emptyList(), null) },
            fetchDesktop = { throw ApiHttpException(432, "desktop blocked") },
            fetchMobile = {
                fallbackMobileCalled++
                FeedPage(listOf(statusOf("2002")), "since_2")
            },
        )
        assertEquals(1, fallbackMobileCalled)
        assertEquals(listOf("2002"), mobilePage.items.map { it.id })
        assertEquals("since_2", mobilePage.sinceId)
    }

    @Test
    fun likedStatuses_clientChannel432FallsBackToDesktopAndThenMobile() = runBlocking {
        val fromDesktop = resolveLikedStatusesWithFallback(
            cursor = null,
            isClientChannel = true,
            fetchClient = { throw ApiHttpException(432, "client 432") },
            fetchDesktop = { FeedPage(listOf(statusOf("3001")), "ml:2") },
            fetchMobile = { FeedPage(listOf(statusOf("4001")), null) },
        )
        assertEquals(listOf("3001"), fromDesktop.items.map { it.id })
        assertEquals("ml:2", fromDesktop.sinceId)

        val fromMobile = resolveLikedStatusesWithFallback(
            cursor = null,
            isClientChannel = true,
            fetchClient = { throw ApiHttpException(432, "client 432") },
            fetchDesktop = { throw ApiHttpException(432, "desktop 432") },
            fetchMobile = { FeedPage(listOf(statusOf("4002")), null) },
        )
        assertEquals(listOf("4002"), fromMobile.items.map { it.id })
    }

    @Test
    fun likedStatuses_cursorsStayPinnedToOriginChannel() = runBlocking {
        var clientCalled = 0
        var mobileCalled = 0
        var receivedDesktopCursor: String? = null
        val desktopContinuation = resolveLikedStatusesWithFallback(
            cursor = "ml:2",
            isClientChannel = true,
            fetchClient = {
                clientCalled++
                FeedPage(emptyList(), null)
            },
            fetchDesktop = { deskCursor ->
                receivedDesktopCursor = deskCursor
                FeedPage(listOf(statusOf("5001")), "ml:3")
            },
            fetchMobile = {
                mobileCalled++
                FeedPage(emptyList(), null)
            },
        )
        assertEquals(0, clientCalled)
        assertEquals(0, mobileCalled)
        assertEquals("ml:2", receivedDesktopCursor)
        assertEquals("ml:3", desktopContinuation.sinceId)

        var desktopCalledForSinceId = 0
        val mobileContinuation = resolveLikedStatusesWithFallback(
            cursor = "51234567890",
            isClientChannel = true,
            fetchClient = { throw ApiHttpException(432, "client 432") },
            fetchDesktop = {
                desktopCalledForSinceId++
                FeedPage(emptyList(), null)
            },
            fetchMobile = { FeedPage(listOf(statusOf("5002")), null) },
        )
        assertEquals(0, desktopCalledForSinceId)
        assertEquals(listOf("5002"), mobileContinuation.items.map { it.id })
    }

    @Test
    fun likedStatuses_cancellationAndPrimaryErrorPreserved() = runBlocking {
        var desktopCalled = 0
        val cancelled = runCatching {
            resolveLikedStatusesWithFallback(
                cursor = null,
                isClientChannel = true,
                fetchClient = { throw CancellationException("cancelled") },
                fetchDesktop = {
                    desktopCalled++
                    FeedPage(emptyList(), null)
                },
                fetchMobile = { FeedPage(emptyList(), null) },
            )
        }.exceptionOrNull()
        assertTrue(cancelled is CancellationException)
        assertEquals(0, desktopCalled)

        val primary = ApiHttpException(432, "primary", url = "https://api.weibo.cn/2/profile/statuses?containerid=2308691234567890&gsid=secret_gsid")
        val thrown = runCatching {
            resolveLikedStatusesWithFallback(
                cursor = null,
                isClientChannel = true,
                loginMode = "客户端登录",
                fetchClient = { throw primary },
                fetchDesktop = { throw ApiHttpException(403, "desktop", url = "https://weibo.com/ajax/statuses/mylike?uid=1234567890") },
                fetchMobile = { throw ApiHttpException(432, "", url = "https://m.weibo.cn/api/container/getIndex?containerid=2308691234567890") },
            )
        }.exceptionOrNull() as? ApiHttpException
        assertEquals(432, thrown?.code)
        assertSame(primary, thrown?.cause)
        val diagMsg = thrown?.message.orEmpty()
        assertTrue(diagMsg.contains("风控拦截") && diagMsg.contains("HTTP 432"))
        assertTrue(diagMsg.contains("客户端登录"))
        assertTrue(diagMsg.contains("尝试通道："))
        assertTrue(diagMsg.contains("api.weibo.cn/2/profile/statuses(cid=230869***)"))
        assertTrue(diagMsg.contains("weibo.com/ajax/statuses/mylike"))
        assertTrue(diagMsg.contains("m.weibo.cn/api/container/getIndex(cid=230869***)"))
        assertTrue(!diagMsg.contains("secret_gsid"))
        assertTrue(!diagMsg.contains("1234567890"))
    }

    @Test
    fun parseDesktopLikedStatuses_marksPartialWhenServerDeclaresMoreButReturnsEmptyPage() {
        val truncatedRoot = JSONObject("""{"ok":1,"total_page":4,"data":{"list":[]}}""")
        val truncated = parseDesktopLikedStatuses(truncatedRoot, page = 2)
        assertNull(truncated.sinceId)
        assertEquals(PARTIAL_CONTENT_REASON, truncated.partialReason)

        val totalTruncatedRoot = JSONObject("""{"ok":1,"data":{"list":[],"total_number":60}}""")
        val totalTruncated = parseDesktopLikedStatuses(totalTruncatedRoot, page = 2)
        assertNull(totalTruncated.sinceId)
        assertEquals(PARTIAL_CONTENT_REASON, totalTruncated.partialReason)

        val naturalEnd = JSONObject("""{"ok":1,"total_page":2,"data":{"list":[]}}""")
        assertNull(parseDesktopLikedStatuses(naturalEnd, page = 2).partialReason)
    }

    @Test
    fun likedStatuses_continuationStalledPrimaryFallsBackToDesktopFromHintedPage() = runBlocking {
        var desktopCursor: String? = null
        val fromEmptyClient = resolveLikedStatusesWithFallback(
            cursor = encodeLikedSinceCursor(3, "since_abc"),
            isClientChannel = true,
            fetchClient = { FeedPage(emptyList(), null) },
            fetchDesktop = { deskCursor ->
                desktopCursor = deskCursor
                FeedPage(listOf(statusOf("7101")), "ml:4")
            },
            fetchMobile = { FeedPage(emptyList(), null) },
        )
        assertEquals("ml:3", desktopCursor)
        assertEquals(listOf("7101"), fromEmptyClient.items.map { it.id })
        assertEquals("ml:4", fromEmptyClient.sinceId)

        var desktopCalls = 0
        val fromBlockedClient = resolveLikedStatusesWithFallback(
            cursor = "pg:2",
            isClientChannel = true,
            fetchClient = { throw ApiHttpException(432, "blocked") },
            fetchDesktop = { deskCursor ->
                desktopCalls++
                assertEquals("ml:2", deskCursor)
                FeedPage(listOf(statusOf("7102")), "ml:3")
            },
            fetchMobile = { FeedPage(emptyList(), null) },
        )
        assertEquals(1, desktopCalls)
        assertEquals(listOf("7102"), fromBlockedClient.items.map { it.id })

        val hinted = "lp:5:1400001234567_-_mix"
        assertEquals(5, likedCursorPage(hinted))
        assertEquals("1400001234567_-_mix", likedCursorRawSinceId(hinted))
        assertEquals(hinted, encodeLikedSinceCursor(6, hinted))
        assertEquals("pg:4", encodeLikedSinceCursor(4, "pg:4"))
    }

    @Test
    fun parseDesktopLikedStatuses_parsesItemsAndPagination() {
        val page1Items = (1..20).joinToString(",") { idx ->
            """{"id":"600$idx","text":"赞过的第$idx 条"}"""
        }
        val root1 = JSONObject("""{"ok":1,"data":{"list":[$page1Items],"total_number":35}}""")
        val parsed1 = parseDesktopLikedStatuses(root1, page = 1)
        assertEquals(20, parsed1.items.size)
        assertEquals("ml:2", parsed1.sinceId)

        val rootLast = JSONObject("""{"ok":1,"data":{"list":[{"id":"6999","text":"最后一条"}],"total_number":21}}""")
        val parsedLast = parseDesktopLikedStatuses(rootLast, page = 2)
        assertEquals(listOf("6999"), parsedLast.items.map { it.id })
        assertNull(parsedLast.sinceId)

        val expired = runCatching {
            parseDesktopLikedStatuses(JSONObject("""{"ok":-100,"msg":"登录已过期"}"""), page = 1)
        }.exceptionOrNull() as? ApiException
        assertEquals("-100", expired?.errno)
    }

    @Test
    fun likedStatuses_clientEmptyOrTruncatedFallsBackToDesktop() = runBlocking {
        var desktopCalls = 0
        val fromEmptyClient = resolveLikedStatusesWithFallback(
            cursor = null,
            isClientChannel = true,
            fetchClient = { FeedPage(emptyList(), null) },
            fetchDesktop = {
                desktopCalls++
                FeedPage(listOf(statusOf("7001")), "ml:2")
            },
            fetchMobile = { FeedPage(emptyList(), null) },
        )
        assertEquals(1, desktopCalls)
        assertEquals(listOf("7001"), fromEmptyClient.items.map { it.id })
        assertEquals("ml:2", fromEmptyClient.sinceId)

        val fromTruncatedClient = resolveLikedStatusesWithFallback(
            cursor = null,
            isClientChannel = true,
            fetchClient = { FeedPage(listOf(statusOf("7002")), null) },
            fetchDesktop = {
                desktopCalls++
                FeedPage(listOf(statusOf("7002"), statusOf("7003")), "ml:2")
            },
            fetchMobile = { FeedPage(emptyList(), null) },
        )
        assertEquals(2, desktopCalls)
        assertEquals(listOf("7002", "7003"), fromTruncatedClient.items.map { it.id })
        assertEquals("ml:2", fromTruncatedClient.sinceId)

        val keepClientWhenPaginated = resolveLikedStatusesWithFallback(
            cursor = null,
            isClientChannel = true,
            fetchClient = { FeedPage(listOf(statusOf("7004")), "c2") },
            fetchDesktop = {
                desktopCalls++
                FeedPage(emptyList(), null)
            },
            fetchMobile = { FeedPage(emptyList(), null) },
        )
        assertEquals(2, desktopCalls)
        assertEquals("c2", keepClientWhenPaginated.sinceId)

        val keepClientWhenDesktopFails = resolveLikedStatusesWithFallback(
            cursor = null,
            isClientChannel = true,
            fetchClient = { FeedPage(listOf(statusOf("7005")), null) },
            fetchDesktop = { throw ApiHttpException(432, "blocked") },
            fetchMobile = { FeedPage(emptyList(), null) },
        )
        assertEquals(listOf("7005"), keepClientWhenDesktopFails.items.map { it.id })
    }

    @Test
    fun parseDesktopLikedStatuses_usesRawCountTotalPageAndKeepsCommercialPosts() {
        val rawSixteenWithFourInvalid = (1..12).joinToString(",") { idx ->
            """{"id":"800$idx","text":"点赞 $idx","mblogtypename":"推广","ad_info":{"id":"$idx"}}"""
        } + "," + (1..4).joinToString(",") { """{"text":"缺少id占位"}""" }
        val noTotalRoot = JSONObject("""{"ok":1,"data":{"list":[$rawSixteenWithFourInvalid]}}""")
        val noTotalPage = parseDesktopLikedStatuses(noTotalRoot, page = 1)
        assertEquals(12, noTotalPage.items.size)
        assertEquals("ml:2", noTotalPage.sinceId)

        val twelveItems = (1..12).joinToString(",") { idx ->
            """{"id":"810$idx","text":"分页 $idx"}"""
        }
        val customCountRoot = JSONObject("""{"ok":1,"data":{"count":16,"list":[$twelveItems],"total_number":55}}""")
        assertEquals("ml:4", parseDesktopLikedStatuses(customCountRoot, page = 3).sinceId)

        val allInvalidWithTotalPage = JSONObject("""{"ok":1,"total_page":4,"data":{"list":[{"text":"坏条目"}]}}""")
        assertEquals("ml:3", parseDesktopLikedStatuses(allInvalidWithTotalPage, page = 2).sinceId)

        val finalTotalPage = JSONObject("""{"ok":1,"total_page":2,"data":{"list":[$twelveItems]}}""")
        assertNull(parseDesktopLikedStatuses(finalTotalPage, page = 2).sinceId)
    }

    @Test
    fun likeContainerParsing_keepsLikedCommercialPostsAndExtractsPageFallback() {
        val root = JSONObject(
            """
            {
              "cardlistInfo": {"since_id": "0"},
              "pageData": {"page": 2},
              "pageInfo": {"since_id": "999999"},
              "cards": [
                {"card_type": 9, "itemid": "is_ad_pos:1", "mblog": {"id": "100", "text": "广告位"}},
                {"card_type": 9, "mblog": {"id": "200", "text": "赞过的推广微博", "mblogtypename": "推广", "ad_info": {"id": "1"}}}
              ]
            }
            """.trimIndent(),
        )
        val parsed = parseContainerCards(root, filterPromoted = false)
        assertEquals(listOf("200"), parsed.items.map { it.id })
        assertEquals("999999", parsed.sinceId)

        val pageDataOnly = JSONObject("""{"cardlistInfo":{"since_id":"0"},"pageData":{"page":2}}""")
        assertEquals("pg:2", extractContainerPageFallbackCursor(pageDataOnly, currentPage = 1, hasItems = true))
        assertEquals("999999", extractRawStatusesNextCursor(root))

        val nextCursorAlias = JSONObject("""{"cardlistInfo":{"next_cursor_str":"888777666"}}""")
        assertEquals("888777666", extractContainerPageFallbackCursor(nextCursorAlias, currentPage = 1, hasItems = true))
        assertEquals("888777666", extractRawStatusesNextCursor(nextCursorAlias))

        val currentPageWithTotal = JSONObject("""{"cardlistInfo":{"since_id":"0","page":2,"total":55}}""")
        assertEquals("pg:3", extractContainerPageFallbackCursor(currentPageWithTotal, currentPage = 2, hasItems = true))
        val currentPageWithMaxPage = JSONObject("""{"cardlistInfo":{"since_id":"0","page":2,"max_page":2}}""")
        assertNull(extractContainerPageFallbackCursor(currentPageWithMaxPage, currentPage = 2, hasItems = true))
        val currentPageWithHasMore = JSONObject("""{"cardlistInfo":{"since_id":"0","page":2,"has_more":true}}""")
        assertEquals("pg:3", extractContainerPageFallbackCursor(currentPageWithHasMore, currentPage = 2, hasItems = true))
    }

    @Test
    fun parseDesktopLikedStatuses_supportsAliasesSixteenPerPageAndStopsOnEmpty() {
        val sixteenItems = (1..16).joinToString(",") { idx ->
            """{"id":"820$idx","text":"每页16条 $idx"}"""
        }
        val sixteenNoCount = JSONObject("""{"ok":1,"data":{"list":[$sixteenItems],"total_number":35}}""")
        assertEquals("ml:3", parseDesktopLikedStatuses(sixteenNoCount, page = 2).sinceId)

        val sixteenExactEnd = JSONObject("""{"ok":1,"data":{"list":[$sixteenItems],"total_number":32}}""")
        assertNull(parseDesktopLikedStatuses(sixteenExactEnd, page = 2).sinceId)

        val threeTail = (1..3).joinToString(",") { idx -> """{"id":"830$idx","text":"尾页 $idx"}""" }
        assertNull(parseDesktopLikedStatuses(JSONObject("""{"ok":1,"data":{"list":[$threeTail],"total_number":35}}"""), page = 3).sinceId)

        val singleItem = """[{"id":"8401","text":"别名测试"}]"""
        assertEquals("ml:2", parseDesktopLikedStatuses(JSONObject("""{"ok":1,"max_page":3,"data":{"list":$singleItem}}"""), page = 1).sinceId)
        assertNull(parseDesktopLikedStatuses(JSONObject("""{"ok":1,"max_page":2,"data":{"list":$singleItem}}"""), page = 2).sinceId)
        assertEquals("ml:2", parseDesktopLikedStatuses(JSONObject("""{"ok":1,"data":{"list":$singleItem,"has_more":true}}"""), page = 1).sinceId)
        assertNull(parseDesktopLikedStatuses(JSONObject("""{"ok":1,"data":{"list":[$sixteenItems],"has_more":false}}"""), page = 1).sinceId)
        assertEquals("ml:2", parseDesktopLikedStatuses(JSONObject("""{"ok":1,"data":{"list":$singleItem,"next_cursor_str":"5123456789012"}}"""), page = 1).sinceId)
        assertEquals("ml:2", parseDesktopLikedStatuses(JSONObject("""{"ok":1,"data":{"list":$singleItem,"next_cursor":"5123456789012"}}"""), page = 1).sinceId)
        assertEquals("ml:2", parseDesktopLikedStatuses(JSONObject("""{"ok":1,"data":{"list":$singleItem,"since_id":"5123456789012"}}"""), page = 1).sinceId)
        assertEquals("ml:2", parseDesktopLikedStatuses(JSONObject("""{"ok":1,"data":{"list":$singleItem,"max_id":"5123456789012"}}"""), page = 1).sinceId)
        assertNull(parseDesktopLikedStatuses(JSONObject("""{"ok":1,"data":{"list":$singleItem,"next_cursor":"0","max_id":"null"}}"""), page = 1).sinceId)

        // 空原始页即使带 has_more / max_page / next_cursor 也必须停止，防止无限翻页。
        assertNull(parseDesktopLikedStatuses(JSONObject("""{"ok":1,"max_page":5,"data":{"list":[],"has_more":true,"next_cursor":"5123456789012"}}"""), page = 1).sinceId)
    }

    @Test
    fun likedStatuses_recordsDiagnosticsOnDesktopFallbackFailureAndContinuation() = runBlocking {
        val diag = ArrayList<String>()
        val kept = resolveLikedStatusesWithFallback(
            cursor = null,
            isClientChannel = true,
            onDiag = { diag.add(it) },
            fetchClient = { FeedPage(listOf(statusOf("9001")), null) },
            fetchDesktop = { throw ApiHttpException(432, "desktop blocked") },
            fetchMobile = { FeedPage(emptyList(), null) },
        )
        assertEquals(listOf("9001"), kept.items.map { it.id })
        assertTrue(diag.any { it.contains("liked client->desktop err=") })

        val contDiag = ArrayList<String>()
        var desktopCalled = 0
        val cont = resolveLikedStatusesWithFallback(
            cursor = "51234567890",
            isClientChannel = true,
            onDiag = { contDiag.add(it) },
            fetchClient = { throw ApiHttpException(432, "client 432") },
            fetchDesktop = {
                desktopCalled++
                FeedPage(emptyList(), null)
            },
            fetchMobile = { FeedPage(listOf(statusOf("9002")), null) },
        )
        assertEquals(0, desktopCalled)
        assertEquals(listOf("9002"), cont.items.map { it.id })
        assertTrue(contDiag.any { it.contains("客户端 err=") })
    }

    @Test
    fun relationsFallback_coversClient432AndWebDesktopFirst() = runBlocking {
        val fromDesktop = resolveRelationsWithFallback(
            isClientChannel = true,
            fetchClient = { throw ApiHttpException(432, "client 432") },
            fetchDesktop = { listOf(userOf("11"), userOf("12")) },
            fetchMobile = { listOf(userOf("21")) },
        )
        assertEquals(listOf("11", "12"), fromDesktop.map { it.id })

        val webFallbackToMobile = resolveRelationsWithFallback(
            isClientChannel = false,
            fetchClient = { error("unused") },
            fetchDesktop = { throw ApiHttpException(432, "desktop 432") },
            fetchMobile = { listOf(userOf("22")) },
        )
        assertEquals(listOf("22"), webFallbackToMobile.map { it.id })
    }

    @Test
    fun parseDesktopRelationsAndComments_handleNextCursorAndErrors() {
        val relRoot = JSONObject("""{"ok":1,"users":[{"id":1,"screen_name":"甲"},{"id":2,"screen_name":"乙"}]}""")
        assertEquals(listOf("1", "2"), parseDesktopRelations(relRoot).map { it.id })

        val cmtRoot = JSONObject(
            """
            {
              "ok": 1,
              "data": [
                {"id": "801", "text": "热评一", "like_counts": 5, "user": {"id": 10, "screen_name": "评论者"}}
              ],
              "max_id": 799,
              "total_number": 12
            }
            """.trimIndent(),
        )
        val timeComments = parseDesktopComments(cmtRoot, curPage = 1, isChronological = true)
        assertEquals(listOf("801"), timeComments.items.map { it.id })
        assertEquals("dc:799", timeComments.maxId)
        assertEquals(2, timeComments.nextPage)

        val replies = parseDesktopCommentReplies(cmtRoot)
        assertEquals(listOf("801"), replies.items.map { it.id })
        assertEquals("dc:799", replies.maxId)
        assertEquals(12, replies.nextPage)
    }

    @Test
    fun http432DiagnosticMessage_explainsCauseAndSanitizesSensitiveParams() {
        val emptyMobile = ApiHttpException(
            code = 432,
            body = "",
            url = "https://m.weibo.cn/api/container/getIndex?containerid=2308691234567890&st=secret_st&uid=1234567890",
            channel = "移动端",
        )
        val msg1 = emptyMobile.message.orEmpty()
        assertTrue(msg1.contains("微博触发风控拦截或登录凭证受限（HTTP 432）"))
        assertTrue(msg1.contains("诊断：移动端 m.weibo.cn/api/container/getIndex(cid=230869***)"))
        assertTrue(msg1.contains("响应：空响应"))
        assertTrue(!msg1.contains("secret_st"))
        assertTrue(!msg1.contains("1234567890"))

        val jsonErr = ApiHttpException(
            code = 432,
            body = """{"ok":0,"errno":"100003","msg":"用户请求频率过高"}""",
            url = "https://weibo.com/ajax/friendships/friends?uid=9876543210&relate=fans&type=all",
            channel = "桌面端",
        )
        val msg2 = jsonErr.message.orEmpty()
        assertTrue(msg2.contains("weibo.com/ajax/friendships/friends(relate=fans,type=all)"))
        assertTrue(msg2.contains("用户请求频率过高(errno=100003)"))
        assertTrue(!msg2.contains("9876543210"))

        val visitorHtml = ApiHttpException(
            code = 432,
            body = "<html><head><title>Sina Visitor System</title></head><body>passport.weibo.com</body></html>",
            url = "https://m.weibo.cn/api/container/getIndex?containerid=100103type=1&q=我的隐私搜索词",
            channel = "移动端",
            location = "https://passport.weibo.com/visitor/visitor?a=enter&cookie=secret",
        )
        val msg3 = visitorHtml.message.orEmpty()
        assertTrue(msg3.contains("响应：访客/通行证验证页"))
        assertTrue(msg3.contains("跳转：passport.weibo.com/visitor/visitor"))
        assertTrue(!msg3.contains("我的隐私搜索词"))
        assertTrue(!msg3.contains("cookie=secret"))
    }
}
