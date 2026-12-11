package com.cobo.app.data

import com.cobo.app.screen.ProfileContentFilter
import com.cobo.app.screen.ProfileDateFilter
import com.cobo.app.screen.ProfileFilterState
import com.cobo.app.screen.ProfilePublishFilter
import com.cobo.app.screen.evaluateProfileLoadBatchOutcome
import com.cobo.app.screen.matches
import io.github.suqi8.coui.kmp.basic.DateValue
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileSearchTest {

    private fun testStatus(
        id: String,
        textHtml: String = "测试正文",
        createdAt: String = "Fri Oct 17 12:00:00 +0800 2025",
        retweeted: Status? = null,
        pics: List<Pic> = emptyList(),
    ): Status = Status(
        id = id,
        mid = id,
        textHtml = textHtml,
        createdAt = createdAt,
        source = "",
        user = null,
        pics = pics,
        retweeted = retweeted,
    )

    @Test
    fun buildSearchProfileParamsEncodesKeywordDatesAndFlags() {
        val params = buildSearchProfileParams(
            uid = "1744323505",
            search = ProfileSearchQuery(
                query = "  iPhone 18  ",
                startMillis = 1_760_000_000_000L,
                endMillis = 1_760_086_400_000L,
                originalOnly = true,
                serverFeature = 2,
            ),
            page = 2,
        )
        assertEquals("1744323505", params["uid"])
        assertEquals("2", params["page"])
        assertEquals("iPhone 18", params["q"])
        assertEquals("1760000000", params["starttime"])
        assertEquals("1760086399", params["endtime"])
        assertEquals("1", params["hasori"])
        assertEquals("0", params["hasret"])
        assertEquals("1", params["haspic"])
        assertEquals("0", params["hasvideo"])
        assertEquals("0", params["hastext"])
        assertEquals("0", params["hasmusic"])
    }

    @Test
    fun parseSearchProfileCursorAcceptsSpAndRejectsTimelineCursors() {
        assertNull(parseSearchProfileCursor("wb:2:123456"))
        assertNull(parseSearchProfileCursor("5123456789"))
        assertEquals(
            SearchProfileCursorState(page = 1, overrideEndSec = null, prevSignature = ""),
            parseSearchProfileCursor(null),
        )

        val encoded = encodeSearchProfileCursor(page = 3, overrideEndSec = 1_760_000_123L, prevSignature = "a_b")
        val parsed = parseSearchProfileCursor(encoded)
        assertNotNull(parsed)
        assertEquals(3, parsed!!.page)
        assertEquals(1_760_000_123L, parsed.overrideEndSec)
        assertEquals("a_b", parsed.prevSignature)
    }

    @Test
    fun resolveSearchProfilePageHandlesNormalAndRepeatedPageFallback() = runBlocking {
        val search = ProfileSearchQuery(query = "18")
        val page1Items = listOf(
            testStatus("100", createdAt = "Fri Oct 17 12:00:00 +0800 2025"),
            testStatus("99", createdAt = "Fri Oct 17 10:00:00 +0800 2025"),
        )
        val first = resolveSearchProfilePage(
            search = search,
            cursorState = SearchProfileCursorState(page = 1),
            firstTry = page1Items,
            fetchWithShrinkEnd = { error("should not shrink on page 1") },
        )!!
        assertEquals(listOf("100", "99"), first.items.map { it.id })
        assertEquals("sp:2::100_99", first.sinceId)

        var shrunkTo: Long? = null
        val olderItems = listOf(
            testStatus("80", createdAt = "Thu Oct 16 12:00:00 +0800 2025"),
            testStatus("79", createdAt = "Thu Oct 16 09:00:00 +0800 2025"),
        )
        val second = resolveSearchProfilePage(
            search = search,
            cursorState = parseSearchProfileCursor(first.sinceId)!!,
            firstTry = page1Items,
            fetchWithShrinkEnd = { endSec ->
                shrunkTo = endSec
                olderItems
            },
        )!!
        assertNotNull(shrunkTo)
        assertEquals(listOf("80", "79"), second.items.map { it.id })
        val nextCursor = parseSearchProfileCursor(second.sinceId)!!
        assertEquals(1, nextCursor.page)
        assertNotNull(nextCursor.overrideEndSec)
        assertEquals("80_79", nextCursor.prevSignature)

        val emptyEnd = resolveSearchProfilePage(
            search = search,
            cursorState = nextCursor,
            firstTry = emptyList(),
            fetchWithShrinkEnd = { null },
        )!!
        assertTrue(emptyEnd.items.isEmpty())
        assertNull(emptyEnd.sinceId)
    }

    @Test
    fun evaluateProfileLoadBatchOutcomeNeverEndsEarlyWhenFilteredCursorAdvances() {
        val activeEmptyBatch = evaluateProfileLoadBatchOutcome(
            filterActive = true,
            ended = false,
            added = 0,
            pages = 4,
            hasNextCursor = true,
        )
        assertFalse(activeEmptyBatch.end)
        assertTrue(activeEmptyBatch.filterScanPaused)

        val activeTrueEnd = evaluateProfileLoadBatchOutcome(
            filterActive = true,
            ended = true,
            added = 0,
            pages = 4,
            hasNextCursor = false,
        )
        assertTrue(activeTrueEnd.end)
        assertFalse(activeTrueEnd.filterScanPaused)

        val unfilteredDuplicateGuard = evaluateProfileLoadBatchOutcome(
            filterActive = false,
            ended = false,
            added = 0,
            pages = 3,
            hasNextCursor = true,
        )
        assertTrue(unfilteredDuplicateGuard.end)
        assertFalse(unfilteredDuplicateGuard.filterScanPaused)
    }

    @Test
    fun profileFilterStateUsesSearchProfileAndPreservesNonQueryChecks() {
        val state = ProfileFilterState()
        assertFalse(state.usesProfileSearch)

        state.update(query = "一加")
        assertTrue(state.usesProfileSearch)

        val onlyQueryMatchedByServer = testStatus("1", textHtml = "桌面长文本展开前未包含关键字")
        assertFalse(state.matches(onlyQueryMatchedByServer, matchQuery = true))
        assertTrue(state.matches(onlyQueryMatchedByServer, matchQuery = false))

        state.update(publish = ProfilePublishFilter.Original, content = ProfileContentFilter.Image, query = "")
        assertTrue(state.usesProfileSearch)
        assertFalse(state.matches(onlyQueryMatchedByServer, matchQuery = false))
        assertTrue(
            state.matches(
                testStatus(
                    id = "2",
                    pics = listOf(Pic(thumb = "https://example.com/1.jpg", large = "https://example.com/1.jpg")),
                ),
                matchQuery = false,
            ),
        )

        state.update(
            publish = ProfilePublishFilter.Likes,
            content = ProfileContentFilter.All,
            date = ProfileDateFilter(start = DateValue(2025, 10, 1)),
            query = "一加",
        )
        assertFalse(state.usesProfileSearch)
    }
}
