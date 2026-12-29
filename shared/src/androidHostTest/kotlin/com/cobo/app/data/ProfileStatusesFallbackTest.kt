package com.cobo.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileStatusesFallbackTest {

    private fun statusOf(id: String, uid: String = "2803301701", isTop: Boolean = false): Status = Status(
        id = id,
        mid = id,
        textHtml = "微博 $id",
        createdAt = "",
        source = "",
        user = User(id = uid, name = "央视新闻", avatar = ""),
        isTop = isTop,
    )

    @Test
    fun clientChannel432FallsBackToMobileAndFiltersForeignPosts() = runBlocking {
        var mobileCalled = 0
        var desktopCalled = 0
        val page = resolveUserStatusesWithFallback(
            uid = "2803301701",
            sinceId = null,
            isClientChannel = true,
            preferDesktopForClient = true,
            fetchClient = { throw ApiHttpException(432, "blocked") },
            fetchMobile = {
                mobileCalled++
                FeedPage(
                    items = listOf(statusOf("1001"), statusOf("9999", uid = "other")),
                    sinceId = "cursor_m2",
                )
            },
            fetchDesktop = {
                desktopCalled++
                FeedPage(listOf(statusOf("2001")), "wb:2:2001")
            },
        )

        assertEquals(1, mobileCalled)
        assertEquals(0, desktopCalled)
        assertEquals(listOf("1001"), page.items.map { it.id })
        assertEquals("cursor_m2", page.sinceId)
    }

    @Test
    fun clientChannelFallsBackToDesktopWhenBothClientAndMobileFailWith432() = runBlocking {
        val page = resolveUserStatusesWithFallback(
            uid = "2803301701",
            sinceId = null,
            isClientChannel = true,
            preferDesktopForClient = true,
            fetchClient = { throw ApiHttpException(432, "client blocked") },
            fetchMobile = { throw ApiHttpException(432, "mobile blocked") },
            fetchDesktop = {
                FeedPage(listOf(statusOf("2001")), "wb:2:2001")
            },
        )

        assertEquals(listOf("2001"), page.items.map { it.id })
        assertEquals("wb:2:2001", page.sinceId)
    }

    @Test
    fun desktopCursorRoutesDirectlyToDesktopChannel() = runBlocking {
        var clientCalled = 0
        var mobileCalled = 0
        var desktopCalled = 0
        val page = resolveUserStatusesWithFallback(
            uid = "2803301701",
            sinceId = "wb:2:2001",
            isClientChannel = true,
            preferDesktopForClient = false,
            fetchClient = {
                clientCalled++
                FeedPage(emptyList(), null)
            },
            fetchMobile = {
                mobileCalled++
                FeedPage(emptyList(), null)
            },
            fetchDesktop = {
                desktopCalled++
                FeedPage(listOf(statusOf("2000")), "wb:3:2000")
            },
        )

        assertEquals(0, clientCalled)
        assertEquals(0, mobileCalled)
        assertEquals(1, desktopCalled)
        assertEquals(listOf("2000"), page.items.map { it.id })
        assertEquals("wb:3:2000", page.sinceId)
    }

    @Test
    fun webLogin432FallsBackToDesktopAndEmptyMobileAlsoChecksDesktop() = runBlocking {
        val from432 = resolveUserStatusesWithFallback(
            uid = "2803301701",
            sinceId = null,
            isClientChannel = false,
            preferDesktopForClient = false,
            fetchClient = { error("not used") },
            fetchMobile = { throw ApiHttpException(432, "web blocked") },
            fetchDesktop = { FeedPage(listOf(statusOf("3001")), "wb:2:3001") },
        )
        assertEquals(listOf("3001"), from432.items.map { it.id })

        val fromEmptyMobile = resolveUserStatusesWithFallback(
            uid = "2803301701",
            sinceId = null,
            isClientChannel = false,
            preferDesktopForClient = false,
            fetchClient = { error("not used") },
            fetchMobile = { FeedPage(emptyList(), null) },
            fetchDesktop = { FeedPage(listOf(statusOf("3002")), "wb:2:3002") },
        )
        assertEquals(listOf("3002"), fromEmptyMobile.items.map { it.id })
    }

    @Test
    fun allChannelsFailingPreservesOriginalPrimaryError() = runBlocking {
        val primary = ApiHttpException(432, "primary 432")
        val thrown = runCatching {
            resolveUserStatusesWithFallback(
                uid = "2803301701",
                sinceId = null,
                isClientChannel = true,
                preferDesktopForClient = true,
                fetchClient = { throw primary },
                fetchMobile = { throw ApiHttpException(432, "mobile 432") },
                fetchDesktop = { null },
            )
        }.exceptionOrNull() as? ApiHttpException

        assertEquals(432, thrown?.code)
        assertSame(primary, thrown?.cause)
        assertTrue(thrown?.message.orEmpty().contains("尝试通道："))
    }

    @Test
    fun cancellationIsRethrownImmediatelyWithoutFallback() = runBlocking {
        var fallbackCalled = false
        val thrown = runCatching {
            resolveUserStatusesWithFallback(
                uid = "2803301701",
                sinceId = null,
                isClientChannel = true,
                preferDesktopForClient = true,
                fetchClient = { throw CancellationException("cancelled") },
                fetchMobile = {
                    fallbackCalled = true
                    FeedPage(emptyList(), null)
                },
                fetchDesktop = {
                    fallbackCalled = true
                    null
                },
            )
        }.exceptionOrNull()

        assertTrue(thrown is CancellationException)
        assertTrue(!fallbackCalled)
    }

    @Test
    fun continuationFallsBackToDesktopWhenMobileOrClientReturnsEmpty() = runBlocking {
        var desktopCalled = 0
        val page = resolveUserStatusesWithFallback(
            uid = "2803301701",
            sinceId = "5100000000000000",
            isClientChannel = false,
            preferDesktopForClient = false,
            allowDesktopFallbackOnContinuation = true,
            fetchClient = { error("not used") },
            fetchMobile = { FeedPage(emptyList(), null) },
            fetchDesktop = {
                desktopCalled++
                FeedPage(listOf(statusOf("5099999999999999")), "wb:2:5099999999999999")
            },
        )

        assertEquals(1, desktopCalled)
        assertEquals(listOf("5099999999999999"), page.items.map { it.id })
        assertEquals("wb:2:5099999999999999", page.sinceId)
    }

    @Test
    fun containerPageFallbackCursorIgnoresZeroAndFallsBackToPageNumber() {
        val zeroSinceWithPage = com.cobo.app.json.JSONObject(
            """{"cardlistInfo":{"since_id":"0","page":2}}""",
        )
        assertEquals("pg:2", extractContainerPageFallbackCursor(zeroSinceWithPage, currentPage = 1, hasItems = true))
        assertEquals(null, extractContainerPageFallbackCursor(zeroSinceWithPage, currentPage = 2, hasItems = true))
        assertEquals(null, extractContainerPageFallbackCursor(zeroSinceWithPage, currentPage = 1, hasItems = false))

        val validSince = com.cobo.app.json.JSONObject(
            """{"data":{"cardlistInfo":{"since_id":"5123456789","page":2}}}""",
        )
        assertEquals("5123456789", extractContainerPageFallbackCursor(validSince, currentPage = 1, hasItems = true))
    }

    // C12
    @Test
    fun firstPageEmptyClientFallsBackToMobileAndDesktop() = runBlocking {
        var desktopCalled = 0
        val page = resolveUserStatusesWithFallback(
            uid = "2803301701",
            sinceId = null,
            isClientChannel = true,
            preferDesktopForClient = true,
            fetchClient = { FeedPage(emptyList(), null) },
            fetchMobile = { FeedPage(listOf(statusOf("1001"), statusOf("1002")), "pg:2") },
            fetchDesktop = {
                desktopCalled++
                FeedPage(listOf(statusOf("2001")), "wb:2:2001")
            },
        )

        assertEquals(0, desktopCalled)
        assertEquals(listOf("1001", "1002"), page.items.map { it.id })
        assertEquals("pg:2", page.sinceId)
    }

    @Test
    fun truncatedPageWithoutNextCursorMergesDesktopContinuation() = runBlocking {
        val mobileTruncatedFirstPage = resolveUserStatusesWithFallback(
            uid = "2803301701",
            sinceId = null,
            isClientChannel = false,
            preferDesktopForClient = false,
            allowDesktopFallbackOnContinuation = true,
            fetchClient = { error("not used") },
            fetchMobile = { FeedPage(listOf(statusOf("1010"), statusOf("1009")), null) },
            fetchDesktop = {
                FeedPage(
                    listOf(statusOf("1010"), statusOf("1009"), statusOf("1008")),
                    "wb:2:1008",
                )
            },
        )

        assertEquals(listOf("1010", "1009", "1008"), mobileTruncatedFirstPage.items.map { it.id })
        assertEquals("wb:2:1008", mobileTruncatedFirstPage.sinceId)

        val clientContinuationTruncated = resolveUserStatusesWithFallback(
            uid = "2803301701",
            sinceId = "pg:2",
            isClientChannel = true,
            preferDesktopForClient = true,
            allowDesktopFallbackOnContinuation = true,
            fetchClient = {
                FeedPage(
                    listOf(
                        statusOf("1007"),
                        statusOf("9991", uid = "other"),
                        statusOf("9992", uid = "other"),
                    ),
                    "pg:3",
                )
            },
            fetchMobile = { FeedPage(emptyList(), null) },
            fetchDesktop = {
                FeedPage(listOf(statusOf("1006"), statusOf("1005")), "wb:2:1005")
            },
        )

        assertEquals(listOf("1007", "1006", "1005"), clientContinuationTruncated.items.map { it.id })
        assertEquals("wb:2:1005", clientContinuationTruncated.sinceId)
    }

    @Test
    fun desktopCursorErrorIsEnrichedWithDiagnosticContext() = runBlocking {
        val thrown = runCatching {
            resolveUserStatusesWithFallback(
                uid = "2803301701",
                sinceId = "wb:2:1005",
                isClientChannel = true,
                preferDesktopForClient = true,
                loginMode = "客户端登录",
                fetchClient = { error("not used") },
                fetchMobile = { error("not used") },
                fetchDesktop = { throw ApiHttpException(432, "blocked", url = "https://weibo.com/ajax/statuses/mymblog") },
            )
        }.exceptionOrNull() as? ApiHttpException

        assertEquals(432, thrown?.code)
        assertTrue(thrown?.message.orEmpty().contains("客户端登录"))
    }

    // C12
    @Test
    fun continuationWithOnlyAlreadyKnownItemsFallsBackToDesktop() = runBlocking {
        var desktopCalled = 0
        val page = resolveUserStatusesWithFallback(
            uid = "2803301701",
            sinceId = "pg:2",
            isClientChannel = false,
            preferDesktopForClient = false,
            allowDesktopFallbackOnContinuation = true,
            excludeIds = setOf("5100", "5099"),
            fetchClient = { error("not used") },
            fetchMobile = { FeedPage(listOf(statusOf("5100"), statusOf("5099")), "pg:3") },
            fetchDesktop = {
                desktopCalled++
                FeedPage(listOf(statusOf("5098"), statusOf("5097")), "wb:2:5097")
            },
        )

        assertEquals(1, desktopCalled)
        assertEquals(listOf("5098", "5097"), page.items.map { it.id })
        assertEquals("wb:2:5097", page.sinceId)
    }

    // C12
    @Test
    fun desktopCutoffScanSkipsOldPinnedPostAndKnownIdsUntilNewOlderPostsFound() = runBlocking {
        var calls = 0
        val page = collectDesktopUserStatusesAfterCutoff(
            cutoffId = 5100L,
            excludeIds = setOf("4000", "5102", "5101", "5100"),
            fetchPage = { cursor ->
                calls++
                when (cursor) {
                    null -> FeedPage(
                        items = listOf(
                            statusOf("4000", isTop = true),
                            statusOf("5102"),
                            statusOf("5101"),
                            statusOf("5100"),
                        ),
                        sinceId = "wb:2:5100",
                    )
                    "wb:2:5100" -> FeedPage(
                        items = listOf(
                            statusOf("5099"),
                            statusOf("5098"),
                        ),
                        sinceId = "wb:3:5098",
                    )
                    else -> null
                }
            },
        )

        assertEquals(2, calls)
        assertEquals(listOf("5099", "5098"), page?.items?.map { it.id })
        assertEquals("wb:3:5098", page?.sinceId)
    }

    // C12
    @Test
    fun continuationEmptyPrimaryDoesNotSwallowDesktopFallbackFailure() = runBlocking {
        val diag = ArrayList<String>()
        val thrown = runCatching {
            resolveUserStatusesWithFallback(
                uid = "2803301701",
                sinceId = "pg:2",
                isClientChannel = false,
                preferDesktopForClient = false,
                allowDesktopFallbackOnContinuation = true,
                loginMode = "网页登录",
                onDiag = { diag.add(it) },
                fetchClient = { error("not used") },
                fetchMobile = { FeedPage(emptyList(), null) },
                fetchDesktop = { throw ApiHttpException(432, "blocked", url = "https://weibo.com/ajax/statuses/mymblog") },
            )
        }.exceptionOrNull() as? ApiHttpException

        assertEquals(432, thrown?.code)
        assertTrue(thrown?.message.orEmpty().contains("网页登录"))
        assertTrue(diag.any { it.contains("mobile->desktop err=") })
    }

    @Test
    fun emptyFirstPageUsesPublicFallbackWithoutBreakingGenuineEmpty() = runBlocking {
        var publicCalls = 0
        val recovered = resolveUserStatusesWithFallback(
            uid = "6395846936",
            sinceId = null,
            isClientChannel = false,
            preferDesktopForClient = false,
            fetchClient = { error("not used") },
            fetchMobile = { FeedPage(emptyList(), null) },
            fetchDesktop = { null },
            fetchPublicFallback = {
                publicCalls++
                FeedPage(listOf(statusOf("5381401735332406", uid = "6395846936")), null)
            },
        )
        assertEquals(1, publicCalls)
        assertEquals(listOf("5381401735332406"), recovered.items.map { it.id })

        val genuineEmpty = resolveUserStatusesWithFallback(
            uid = "6395846936",
            sinceId = null,
            isClientChannel = false,
            preferDesktopForClient = false,
            fetchClient = { error("not used") },
            fetchMobile = { FeedPage(emptyList(), null) },
            fetchDesktop = { null },
            fetchPublicFallback = { null },
        )
        assertTrue(genuineEmpty.items.isEmpty())
    }

    @Test
    fun publicFallbackLoginGateExceptionPropagatesAndSkipsContinuation() = runBlocking {
        var desktopCalls = 0
        val gateError = ApiException("当前未登录，该账号需登录后查看微博", "-100")
        val thrown = runCatching {
            resolveUserStatusesWithFallback(
                uid = "6395846936",
                sinceId = null,
                isClientChannel = false,
                preferDesktopForClient = false,
                loginMode = "未登录/访客",
                fetchClient = { error("not used") },
                fetchMobile = { FeedPage(emptyList(), null) },
                fetchDesktop = {
                    desktopCalls++
                    null
                },
                fetchPublicFallback = { throw gateError },
            )
        }.exceptionOrNull()
        assertSame(gateError, thrown)
        assertEquals(1, desktopCalls)

        var continuationFallbackCalled = false
        val contEmpty = resolveUserStatusesWithFallback(
            uid = "6395846936",
            sinceId = "pg:2",
            isClientChannel = false,
            preferDesktopForClient = false,
            fetchClient = { error("not used") },
            fetchMobile = { FeedPage(emptyList(), null) },
            fetchDesktop = { null },
            fetchPublicFallback = {
                continuationFallbackCalled = true
                FeedPage(listOf(statusOf("1")), null)
            },
        )
        assertTrue(contEmpty.items.isEmpty())
        assertTrue(!continuationFallbackCalled)
    }

    @Test
    fun clientChannelEmptyFirstPageFallsBackToPublicFallback() = runBlocking {
        val page = resolveUserStatusesWithFallback(
            uid = "6395846936",
            sinceId = null,
            isClientChannel = true,
            preferDesktopForClient = false,
            fetchClient = { FeedPage(emptyList(), null) },
            fetchMobile = { FeedPage(emptyList(), null) },
            fetchDesktop = { null },
            fetchPublicFallback = { FeedPage(listOf(statusOf("5380676989485398", uid = "6395846936")), null) },
        )
        assertEquals(listOf("5380676989485398"), page.items.map { it.id })
    }

    // C12
    @Test
    fun extractProfileContainerUidHandlesAllProfileFallbackContainers() {
        assertEquals("6395846936", extractProfileContainerUid("1076036395846936"))
        assertEquals("6395846936", extractProfileContainerUid("2310026395846936_-_HOTMBLOG"))
        assertEquals("6395846936", extractProfileContainerUid("2302836395846936"))
        assertEquals("6395846936", extractProfileContainerUid("2302836395846936_-_INFO"))
        assertEquals("6395846936", extractProfileContainerUid("2315676395846936"))
        assertEquals(null, extractProfileContainerUid("102803"))
        assertEquals(null, extractProfileContainerUid("100103type=3&q=test"))
    }
}
