package com.cobo.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class RepostsFallbackTest {

    private fun repostStatus(id: String): Status = Status(
        id = id,
        mid = id,
        textHtml = "转发 $id",
        createdAt = "",
        source = "",
        user = User(id = "100", name = "测试用户", avatar = ""),
    )

    @Test
    fun clientChannel432FallsBackToDesktop() = runBlocking {
        var desktopCalled = 0
        var mobileCalled = 0
        val page = resolveRepostsWithFallback(
            isClientChannel = true,
            fetchClient = { throw ApiHttpException(432, "blocked") },
            fetchDesktop = {
                desktopCalled++
                RepostPage(items = listOf(repostStatus("2001")), nextPage = 2)
            },
            fetchMobile = {
                mobileCalled++
                RepostPage(items = listOf(repostStatus("3001")), nextPage = 2)
            },
        )

        assertEquals(1, desktopCalled)
        assertEquals(0, mobileCalled)
        assertEquals(listOf("2001"), page.items.map { it.id })
        assertEquals(2, page.nextPage)
    }

    @Test
    fun clientChannel432AndDesktopFailureFallsBackToMobile() = runBlocking {
        var mobileCalled = 0
        val page = resolveRepostsWithFallback(
            isClientChannel = true,
            fetchClient = { throw ApiHttpException(432, "client blocked") },
            fetchDesktop = { throw ApiHttpException(432, "desktop blocked") },
            fetchMobile = {
                mobileCalled++
                RepostPage(items = listOf(repostStatus("3001")), nextPage = 0)
            },
        )

        assertEquals(1, mobileCalled)
        assertEquals(listOf("3001"), page.items.map { it.id })
    }

    @Test
    fun webOrGuestUsesDesktopAndFallsBackToMobileOnFailure() = runBlocking {
        var clientCalled = 0
        var mobileCalled = 0
        val page = resolveRepostsWithFallback(
            isClientChannel = false,
            fetchClient = {
                clientCalled++
                RepostPage(emptyList(), 0)
            },
            fetchDesktop = { throw ApiHttpException(432, "desktop 432") },
            fetchMobile = {
                mobileCalled++
                RepostPage(items = listOf(repostStatus("3002")), nextPage = 2)
            },
        )

        assertEquals(0, clientCalled)
        assertEquals(1, mobileCalled)
        assertEquals(listOf("3002"), page.items.map { it.id })
    }

    @Test
    fun allChannelsFailPreservesPrimaryError() = runBlocking {
        val primary = ApiHttpException(432, "primary")
        var caught: Throwable? = null
        try {
            resolveRepostsWithFallback(
                isClientChannel = true,
                fetchClient = { throw primary },
                fetchDesktop = { throw ApiHttpException(403, "desktop") },
                fetchMobile = { throw ApiHttpException(432, "mobile") },
            )
        } catch (e: Throwable) {
            caught = e
        }

        val httpErr = caught as? ApiHttpException
        assertEquals(432, httpErr?.code)
        assertSame(primary, httpErr?.cause)
        val msg = httpErr?.message.orEmpty()
        assertEquals(true, msg.contains("HTTP 432"))
        assertEquals(true, msg.contains("尝试通道："))
        assertEquals(true, msg.contains("HTTP 403"))
    }

    @Test
    fun cancellationIsPropagatedWithoutFallback() = runBlocking {
        var desktopCalled = 0
        var cancelled = false
        try {
            resolveRepostsWithFallback(
                isClientChannel = true,
                fetchClient = { throw CancellationException("cancelled") },
                fetchDesktop = {
                    desktopCalled++
                    RepostPage(emptyList(), 0)
                },
                fetchMobile = { RepostPage(emptyList(), 0) },
            )
        } catch (_: CancellationException) {
            cancelled = true
        }

        assertEquals(true, cancelled)
        assertEquals(0, desktopCalled)
    }
}
