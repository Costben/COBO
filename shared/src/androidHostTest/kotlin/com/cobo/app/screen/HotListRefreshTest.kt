package com.cobo.app.screen

import com.cobo.app.data.HotSection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HotListRefreshTest {
    private fun section(title: String) = HotSection(title, "", null, emptyList(), emptyList())

    @Test
    fun pullDuringInitialLoadForcesOneFreshRequest() = runBlocking {
        val initialResponse = CompletableDeferred<Unit>()
        val calls = mutableListOf<Boolean>()
        val list = HotListContent { force ->
            calls += force
            if (!force) initialResponse.await()
            listOf(section(if (force) "刷新后" else "原榜单"))
        }
        val initial = launch(start = CoroutineStart.UNDISPATCHED) { list.load() }
        val pull = launch(start = CoroutineStart.UNDISPATCHED) { list.refresh() }
        assertTrue(list.refreshing)
        list.refresh()
        assertEquals(listOf(false), calls)

        initialResponse.complete(Unit)
        initial.join()
        pull.join()
        list.load()
        assertEquals(listOf(false, true), calls)
        assertEquals("刷新后", list.sections?.single()?.title)
        assertFalse(list.refreshing)
    }

    @Test
    fun failedRefreshKeepsPreviousSectionsAndCanBeRetried() = runBlocking {
        var fail = true
        val list = HotListContent { force ->
            if (force && fail) error("网络不可用")
            listOf(section(if (force) "新榜单" else "旧榜单"))
        }
        list.load()
        list.refresh()
        assertEquals("旧榜单", list.sections?.single()?.title)
        assertEquals("网络不可用", list.error)
        assertFalse(list.refreshing)
        fail = false
        list.refresh()
        assertNull(list.error)
        assertEquals("新榜单", list.sections?.single()?.title)
    }
}
