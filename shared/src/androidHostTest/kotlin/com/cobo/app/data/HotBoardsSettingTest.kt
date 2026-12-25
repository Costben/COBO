package com.cobo.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HotBoardsSettingTest {

    @Test
    fun missingKey_meansDefaultBoardsOnly() {
        // C27: newly added boards default to OFF unless explicitly enabled by the user.
        assertEquals(
            listOf(
                HotBoardTab.Standard(HotBoard.Realtime),
                HotBoardTab.Standard(HotBoard.Fun),
                HotBoardTab.Standard(HotBoard.Social),
                HotBoardTab.Standard(HotBoard.Life),
                HotBoardTab.Standard(HotBoard.Mine),
            ),
            parseHotBoardTabs(null),
        )
    }

    @Test
    fun emptyString_meansNoBoardAtAll() {
        assertEquals(emptyList<HotBoardTab>(), parseHotBoardTabs(""))
        assertEquals(emptyList<HotBoardTab>(), parseHotBoardTabs("   "))
    }

    @Test
    fun storedKeys_preserveMixedStandardAndVerticalOrderAndIgnoreUnknownOrDuplicates() {
        assertEquals(
            listOf(
                HotBoardTab.Vertical("movie"),
                HotBoardTab.Standard(HotBoard.Acg),
                HotBoardTab.Standard(HotBoard.Mine),
                HotBoardTab.Vertical("cei_phone"),
                HotBoardTab.Standard(HotBoard.Tech),
                HotBoardTab.Standard(HotBoard.Fun),
                HotBoardTab.Standard(HotBoard.Sports),
            ),
            parseHotBoardTabs(
                "vertical:movie, gamenav, mineband, vertical:cei_phone, technologynav, fun, sportnav, fun, vertical:movie, vertical232992, not-a-board",
            ),
        )
        assertEquals(
            HotBoardTab.AllStandardTabs,
            parseHotBoardTabs(HotBoard.entries.joinToString(",") { it.filterType }),
        )
        assertNull(HotBoardTab.fromStorageKey("vertical:"))
        assertNull(HotBoardTab.fromStorageKey("vertical:   "))
        assertNull(HotBoardTab.fromStorageKey("vertical232992"))
    }

    @Test
    fun singleTitle_appendsHotSuffixExceptRealtimeAndVerticalBoards() {
        assertEquals("全部热搜", HotBoardTab.Standard(HotBoard.Realtime).singleTitle)
        assertEquals("文娱热搜", HotBoardTab.Standard(HotBoard.Fun).singleTitle)
        assertEquals("社会热搜", HotBoardTab.Standard(HotBoard.Social).singleTitle)
        assertEquals("生活热搜", HotBoardTab.Standard(HotBoard.Life).singleTitle)
        assertEquals("个性化热搜", HotBoardTab.Standard(HotBoard.Mine).singleTitle)
        assertEquals("科技热搜", HotBoardTab.Standard(HotBoard.Tech).singleTitle)
        assertEquals("体育热搜", HotBoardTab.Standard(HotBoard.Sports).singleTitle)
        assertEquals("ACG热搜", HotBoardTab.Standard(HotBoard.Acg).singleTitle)
        assertEquals("电影榜", HotBoardTab.Vertical("movie").singleTitle)
        assertEquals("手机品牌榜", HotBoardTab.Vertical("cei_phone").singleTitle)
    }
}
