package com.cobo.app.screen

import com.cobo.app.data.ChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatUnreadTest {

    private fun msg(
        id: String,
        dmType: Int = 0,
        isRecalled: Boolean = false,
        isJoinNotice: Boolean = false,
        pending: Boolean = false,
        failed: Boolean = false,
    ) = ChatMessage(
        id = id,
        text = "msg-$id",
        senderId = "u1",
        recipientId = "g1",
        createdAt = "",
        dmType = dmType,
        isRecalled = isRecalled,
        isJoinNotice = isJoinNotice,
        pending = pending,
        failed = failed,
    )

    private fun rangeDescending(fromInclusive: Long, toInclusive: Long): List<ChatMessage> =
        (fromInclusive downTo toInclusive).map { msg(it.toString()) }

    @Test
    fun singlePageExactLastReadExcludesCenteredNoticesAndSeparatesBoundaryIndex() {
        val messages = listOf(
            msg("106"),
            msg("105", isRecalled = true),
            msg("104", dmType = 9),
            msg("103", isJoinNotice = true),
            msg("102"),
            msg("101"),
            msg("100"),
        )
        val state = chatUnreadState(messages, lastReadId = "101", unreadHint = 9, reachedEnd = false)
        assertEquals(2, state.count)
        assertEquals(2, chatNewMessageCount(messages, lastReadId = "101", unreadHint = 9))
        assertEquals(4, state.boundaryIndex)
        assertFalse(state.hasMore)
        assertTrue(state.boundaryReached)

        assertTrue(
            shouldShowChatJumpNewMessages(
                unreadCount = state.count,
                dismissed = false,
                messageCount = messages.size,
                topVisibleIndex = 1,
                targetIndex = state.boundaryIndex,
            ),
        )
        assertFalse(
            shouldDismissChatJumpNewMessages(
                unreadCount = state.count,
                topVisibleIndex = 1,
                targetIndex = state.boundaryIndex,
            ),
        )
        assertTrue(
            shouldDismissChatJumpNewMessages(
                unreadCount = state.count,
                topVisibleIndex = 4,
                targetIndex = state.boundaryIndex,
            ),
        )
    }

    @Test
    fun exactLastReadWithOnlyNoticesReturnsZero() {
        val messages = listOf(
            msg("103", isRecalled = true),
            msg("102", dmType = 9),
            msg("101"),
        )
        val state = chatUnreadState(messages, lastReadId = "101", unreadHint = 3, reachedEnd = false)
        assertEquals(0, state.count)
        assertNull(state.boundaryIndex)
        assertFalse(state.hasMore)
        assertTrue(state.boundaryReached)
    }

    @Test
    fun exactLastReadIgnoresLocalPendingAndFailedMessages() {
        val messages = listOf(
            msg("local-1", pending = true),
            msg("local-2", failed = true),
            msg("105"),
            msg("104"),
            msg("103"),
        )
        val state = chatUnreadState(messages, lastReadId = "103", unreadHint = 0, reachedEnd = false)
        assertEquals(2, state.count)
        assertEquals(3, state.boundaryIndex)
        assertTrue(state.boundaryReached)
        assertFalse(state.hasMore)
    }

    @Test
    fun exactLastReadSkipsOlderNoticeRightAboveReadMark() {
        val messages = listOf(
            msg("105"),
            msg("104"),
            msg("103", dmType = 9),
            msg("102"),
        )
        val state = chatUnreadState(messages, lastReadId = "102", unreadHint = 0, reachedEnd = false)
        assertEquals(2, state.count)
        assertEquals(1, state.boundaryIndex)
        assertTrue(state.boundaryReached)
    }

    @Test
    fun missingLastReadBeforeFirstPageUsesHintWithoutClampingAndHidesPrematureBoundary() {
        val page1 = rangeDescending(180, 161)
        val state = chatUnreadState(page1, lastReadId = "100", unreadHint = 80, reachedEnd = false)
        assertEquals(80, state.count)
        assertFalse(state.hasMore)
        assertNull(state.boundaryIndex)
        assertFalse(state.boundaryReached)
        assertEquals("80 条新消息", formatChatJumpNewMessageLabel(state.count, state.hasMore))

        // 即使滚动到第一页顶部（20 号脚标），未到达真实边界前胶囊也不应提前消失
        assertTrue(
            shouldShowChatJumpNewMessages(
                unreadCount = state.count,
                dismissed = false,
                messageCount = page1.size,
                topVisibleIndex = 20,
                targetIndex = state.boundaryIndex,
            ),
        )
        assertFalse(
            shouldDismissChatJumpNewMessages(
                unreadCount = state.count,
                topVisibleIndex = 20,
                targetIndex = state.boundaryIndex,
            ),
        )
    }

    @Test
    fun missingLastReadWithNoticesDoesNotLosePlusWhenHintNotHigher() {
        val page1 = listOf(msg("180", dmType = 9)) + rangeDescending(179, 160)
        val state = chatUnreadState(page1, lastReadId = "100", unreadHint = 20, reachedEnd = false)
        assertEquals(20, state.count)
        assertTrue(state.hasMore)
        assertNull(state.boundaryIndex)
        assertFalse(state.boundaryReached)
        assertEquals("20+ 条新消息", formatChatJumpNewMessageLabel(state.count, state.hasMore))

        val noHint = chatUnreadState(page1, lastReadId = "100", unreadHint = 0, reachedEnd = false)
        assertEquals(20, noHint.count)
        assertTrue(noHint.hasMore)
        assertEquals("20+ 条新消息", formatChatJumpNewMessageLabel(noHint.count, noHint.hasMore))
    }

    @Test
    fun missingLastReadWithMoreLoadedThanHintShowsActualLowerBoundWithPlus() {
        val loaded = rangeDescending(200, 141)
        val state = chatUnreadState(loaded, lastReadId = "100", unreadHint = 50, reachedEnd = false)
        assertEquals(60, state.count)
        assertTrue(state.hasMore)
        assertNull(state.boundaryIndex)
        assertFalse(state.boundaryReached)
        assertEquals("60+ 条新消息", formatChatJumpNewMessageLabel(state.count, state.hasMore))
    }

    @Test
    fun deletedLastReadIdStopsAtOlderMessageAndDoesNotFallBackToStaleHint() {
        val allOlder = listOf(msg("99"), msg("98"), msg("97"))
        val zeroState = chatUnreadState(allOlder, lastReadId = "100", unreadHint = 5, reachedEnd = false)
        assertEquals(0, zeroState.count)
        assertNull(zeroState.boundaryIndex)
        assertFalse(zeroState.hasMore)
        assertTrue(zeroState.boundaryReached)

        val mixed = listOf(msg("103"), msg("102", isRecalled = true), msg("101"), msg("99"))
        val exactState = chatUnreadState(mixed, lastReadId = "100", unreadHint = 10, reachedEnd = false)
        assertEquals(2, exactState.count)
        assertEquals(2, exactState.boundaryIndex)
        assertFalse(exactState.hasMore)
        assertTrue(exactState.boundaryReached)
    }

    @Test
    fun multiPageLoadTransitionsFromHintToExactBoundary() {
        val loaded = rangeDescending(150, 91).map {
            if (it.id == "125" || it.id == "110") it.copy(dmType = 9) else it
        }
        val state = chatUnreadState(loaded, lastReadId = "100", unreadHint = 50, reachedEnd = false)
        assertEquals(48, state.count)
        assertEquals(49, state.boundaryIndex)
        assertFalse(state.hasMore)
        assertTrue(state.boundaryReached)
    }

    @Test
    fun missingLastReadAtEndReturnsExactLoadedCount() {
        val all = listOf(msg("120"), msg("119", dmType = 9), msg("118"), msg("117"))
        val state = chatUnreadState(all, lastReadId = "100", unreadHint = 50, reachedEnd = true)
        assertEquals(3, state.count)
        assertEquals(3, state.boundaryIndex)
        assertFalse(state.hasMore)
        assertTrue(state.boundaryReached)
    }

    @Test
    fun nullLastReadWithUnreadHintGreaterThanPageSizeKeepsFullCountAndResolvesAfterLoading() {
        val page1 = rangeDescending(200, 181)
        val initial = chatUnreadState(page1, lastReadId = null, unreadHint = 85, reachedEnd = false)
        assertEquals(85, initial.count)
        assertFalse(initial.hasMore)
        assertNull(initial.boundaryIndex)
        assertFalse(initial.boundaryReached)
        assertEquals("85 条新消息", formatChatJumpNewMessageLabel(initial.count, initial.hasMore))

        // 加载到 100 条并混入 3 条居中提示后，第 85 条普通消息落在下标 87
        val noticeIds = setOf("195", "170", "130")
        val fivePages = rangeDescending(200, 101).map {
            if (it.id in noticeIds) it.copy(dmType = 9) else it
        }
        val resolved = chatUnreadState(fivePages, lastReadId = null, unreadHint = 85, reachedEnd = false)
        assertEquals(85, resolved.count)
        assertEquals(87, resolved.boundaryIndex)
        assertFalse(resolved.hasMore)
        assertTrue(resolved.boundaryReached)
        assertEquals("113", fivePages[resolved.boundaryIndex!!].id)

        // 达到历史末尾且总普通消息少于 unreadHint 时收敛为真实条数
        val shortHistory = listOf(msg("10"), msg("9", dmType = 9), msg("8"))
        val atEnd = chatUnreadState(shortHistory, lastReadId = null, unreadHint = 20, reachedEnd = true)
        assertEquals(2, atEnd.count)
        assertEquals(2, atEnd.boundaryIndex)
        assertFalse(atEnd.hasMore)
        assertTrue(atEnd.boundaryReached)
    }

    @Test
    fun zeroHintAndNullLastReadAndEmptyListBoundaries() {
        assertEquals(ChatUnreadState.Empty, chatUnreadState(rangeDescending(10, 1), lastReadId = null, unreadHint = 0))
        assertEquals(ChatUnreadState.Empty, chatUnreadState(rangeDescending(10, 1), lastReadId = "", unreadHint = -3))
        assertEquals(0, chatUnreadState(emptyList(), lastReadId = "100", unreadHint = 50, reachedEnd = false).count)
        assertFalse(chatUnreadState(emptyList(), lastReadId = "100", unreadHint = 50, reachedEnd = false).boundaryReached)
        assertTrue(chatUnreadState(emptyList(), lastReadId = null, unreadHint = 50, reachedEnd = true).boundaryReached)
        assertFalse(
            shouldShowChatJumpNewMessages(
                unreadCount = 5,
                dismissed = false,
                messageCount = 20,
                topVisibleIndex = -1,
                targetIndex = null,
            ),
        )
    }

    @Test
    fun resolvesNewerLastReadIdBetweenLocalAndServer() {
        assertEquals("5000", resolveChatLastReadId(localLastRead = null, serverLastRead = "5000"))
        assertEquals("1000", resolveChatLastReadId(localLastRead = "1000", serverLastRead = null))
        assertEquals("5000", resolveChatLastReadId(localLastRead = "1000", serverLastRead = "5000"))
        assertEquals("5000", resolveChatLastReadId(localLastRead = "5000", serverLastRead = "4900"))
        assertEquals("non-numeric", resolveChatLastReadId(localLastRead = "non-numeric", serverLastRead = "5000"))
        assertNull(resolveChatLastReadId(localLastRead = "", serverLastRead = "  "))
    }

    @Test
    fun anchorIdTracksBoundaryWhenNewMessagesArePrepended() {
        val initial = listOf(msg("105"), msg("104"), msg("103"))
        val state = chatUnreadState(initial, lastReadId = "103", unreadHint = 0)
        assertEquals(1, state.boundaryIndex)
        val anchorId = initial[state.boundaryIndex!!].id

        val afterPrepend = listOf(msg("107"), msg("106")) + initial
        assertEquals(3, chatUnreadTargetIndex(afterPrepend, state, anchorId))
    }

    @Test
    fun jumpLabelAddsPlusWhenCountExceedsDisplayCap() {
        assertEquals("999 条新消息", formatChatJumpNewMessageLabel(999, hasMore = false))
        assertEquals("999+ 条新消息", formatChatJumpNewMessageLabel(999, hasMore = true))
        assertEquals("999+ 条新消息", formatChatJumpNewMessageLabel(1200, hasMore = false))
        assertEquals("999+ 条新消息", formatChatJumpNewMessageLabel(1200, hasMore = true))
    }

    @Test
    fun revealScrollDeltaAlignsTopFromBottomWithoutOverscrolling() {
        // viewport=2400, bottomPadding=250, topPadding=350 -> avail=1800
        // 目标消息在底部（offset=0），高 200，顶留白 36 -> 需向上挪动 1564（负增量）
        val delta = computeChatRevealScrollDelta(
            viewportHeight = 2400,
            beforeContentPadding = 250,
            afterContentPadding = 350,
            itemOffset = 0,
            itemSize = 200,
            alignTop = true,
            topMarginPx = 36f,
        )
        assertEquals(-1564f, delta, 0.001f)
    }

    @Test
    fun revealScrollDeltaAccountsForNonZeroOffsetNearTopEdge() {
        // 上方仅余「加载更多」行（156px）或少量历史消息，scrollToItem 后 itemOffset 已被钳制到 1444
        val delta = computeChatRevealScrollDelta(
            viewportHeight = 2400,
            beforeContentPadding = 250,
            afterContentPadding = 350,
            itemOffset = 1444,
            itemSize = 200,
            alignTop = true,
            topMarginPx = 36f,
        )
        assertEquals(-120f, delta, 0.001f)

        // 若目标消息已经紧贴顶栏下边界（offset=1600），返回正增量（向下回拉），绝不继续上顶进顶栏
        val flushTopDelta = computeChatRevealScrollDelta(
            viewportHeight = 2400,
            beforeContentPadding = 250,
            afterContentPadding = 350,
            itemOffset = 1600,
            itemSize = 200,
            alignTop = true,
            topMarginPx = 36f,
        )
        assertEquals(36f, flushTopDelta, 0.001f)

        // 若目标消息距离顶栏仅 20px（小于 36px 留白），返回 +16f 下移留出完整间隙
        val tightTopDelta = computeChatRevealScrollDelta(
            viewportHeight = 2400,
            beforeContentPadding = 250,
            afterContentPadding = 350,
            itemOffset = 1580,
            itemSize = 200,
            alignTop = true,
            topMarginPx = 36f,
        )
        assertEquals(16f, tightTopDelta, 0.001f)
    }

    @Test
    fun revealScrollDeltaCentersAndProtectsOversizedItems() {
        // 居中模式（引用/搜索定位）从 offset=0 移到 (1800-200)/2 = 800
        assertEquals(
            -800f,
            computeChatRevealScrollDelta(2400, 250, 350, itemOffset = 0, itemSize = 200, alignTop = false, topMarginPx = 36f),
            0.001f,
        )
        // 居中模式在靠近顶部（offset=1200）时不再继续向上推
        assertEquals(
            400f,
            computeChatRevealScrollDelta(2400, 250, 350, itemOffset = 1200, itemSize = 200, alignTop = false, topMarginPx = 36f),
            0.001f,
        )
        // 高于可视区（itemSize=2200 > avail=1800）时向下对齐顶部（desiredOffset=-400），避免开头被顶栏遮挡
        assertEquals(
            400f,
            computeChatRevealScrollDelta(2400, 250, 350, itemOffset = 0, itemSize = 2200, alignTop = true, topMarginPx = 36f),
            0.001f,
        )
        assertEquals(
            400f,
            computeChatRevealScrollDelta(2400, 250, 350, itemOffset = 0, itemSize = 2200, alignTop = false, topMarginPx = 36f),
            0.001f,
        )
        // 无效尺寸直接返回 0
        assertEquals(
            0f,
            computeChatRevealScrollDelta(500, 250, 300, itemOffset = 0, itemSize = 200, alignTop = true, topMarginPx = 36f),
            0.001f,
        )
        assertEquals(
            0f,
            computeChatRevealScrollDelta(2400, 250, 350, itemOffset = 0, itemSize = 0, alignTop = true, topMarginPx = 36f),
            0.001f,
        )
    }
}
