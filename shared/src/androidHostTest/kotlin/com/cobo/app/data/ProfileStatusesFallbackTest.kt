package com.cobo.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileStatusesFallbackTest {

    private fun statusOf(id: String, uid: String = "2803301701"): Status = Status(
        id = id,
        mid = id,
        textHtml = "微博 $id",
        createdAt = "",
        source = "",
        user = User(id = uid, name = "央视新闻", avatar = ""),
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
}
