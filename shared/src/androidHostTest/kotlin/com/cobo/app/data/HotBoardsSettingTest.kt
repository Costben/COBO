package com.cobo.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class HotBoardsSettingTest {

    @Test
    fun missingKey_meansDefaultBoardsOnly() {
        // C27: newly added boards default to OFF unless explicitly enabled by the user.
        assertEquals(
            setOf(HotBoard.Realtime, HotBoard.Fun, HotBoard.Social, HotBoard.Life, HotBoard.Mine),
            parseHotBoards(null),
        )
    }

    @Test
    fun emptyString_meansNoBoardAtAll() {
        assertEquals(emptySet<HotBoard>(), parseHotBoards(""))
        assertEquals(emptySet<HotBoard>(), parseHotBoards("   "))
    }

    @Test
    fun storedKeys_keepDeclarationOrderAndIgnoreTheRest() {
        assertEquals(
            listOf(HotBoard.Fun, HotBoard.Mine, HotBoard.Tech, HotBoard.Sports, HotBoard.Acg),
            parseHotBoards("gamenav, mineband, technologynav, fun, sportnav, not-a-board").toList(),
        )
        assertEquals(
            HotBoard.entries.toList(),
            parseHotBoards(HotBoard.entries.joinToString(",") { it.filterType }).toList(),
        )
    }

    @Test
    fun singleTitle_appendsHotSuffixExceptRealtime() {
        assertEquals("全部热搜", HotBoard.Realtime.singleTitle)
        assertEquals("文娱热搜", HotBoard.Fun.singleTitle)
        assertEquals("社会热搜", HotBoard.Social.singleTitle)
        assertEquals("生活热搜", HotBoard.Life.singleTitle)
        assertEquals("个性化热搜", HotBoard.Mine.singleTitle)
        assertEquals("科技热搜", HotBoard.Tech.singleTitle)
        assertEquals("体育热搜", HotBoard.Sports.singleTitle)
        assertEquals("ACG热搜", HotBoard.Acg.singleTitle)
    }
}
