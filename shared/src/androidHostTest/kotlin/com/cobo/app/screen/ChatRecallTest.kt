package com.cobo.app.screen

import com.cobo.app.data.ChatLinkCard
import com.cobo.app.data.ChatMessage
import com.cobo.app.data.ChatQuoteSource
import com.cobo.app.data.ChatReaction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRecallTest {

    @Test
    fun evaluatesRecallEligibilityAndTimeWindow() {
        val now = 1_700_000_200_000L
        val base = ChatMessage(
            id = "5001",
            text = "你好",
            senderId = "me",
            recipientId = "peer",
            createdAt = (now - 60_000L).toString(),
        )
        assertTrue(canRecallChatMessage(base, currentUid = "me", nowMs = now))
        assertTrue(
            canRecallChatMessage(
                base.copy(createdAt = (now - ChatRecallWindowMillis).toString()),
                currentUid = "me",
                nowMs = now,
            ),
        )
        assertFalse(
            canRecallChatMessage(
                base.copy(createdAt = (now - ChatRecallWindowMillis - 1L).toString()),
                currentUid = "me",
                nowMs = now,
            ),
        )

        val tenDigitRecent = ((now - 90_000L) / 1000L).toString()
        val tenDigitExpired = ((now - ChatRecallWindowMillis - 2_000L) / 1000L).toString()
        assertTrue(canRecallChatMessage(base.copy(createdAt = tenDigitRecent), currentUid = "me", nowMs = now))
        assertFalse(canRecallChatMessage(base.copy(createdAt = tenDigitExpired), currentUid = "me", nowMs = now))

        assertFalse(canRecallChatMessage(base.copy(createdAt = ""), currentUid = "me", nowMs = now))
        assertFalse(canRecallChatMessage(base.copy(createdAt = "not-a-time"), currentUid = "me", nowMs = now))
        assertFalse(canRecallChatMessage(base.copy(senderId = "other"), currentUid = "me", nowMs = now))
        assertFalse(canRecallChatMessage(base, currentUid = "", nowMs = now))
        assertFalse(canRecallChatMessage(base.copy(pending = true), currentUid = "me", nowMs = now))
        assertFalse(canRecallChatMessage(base.copy(failed = true), currentUid = "me", nowMs = now))
        assertFalse(canRecallChatMessage(base.copy(isRecalled = true), currentUid = "me", nowMs = now))
        assertFalse(canRecallChatMessage(base.copy(dmType = 9), currentUid = "me", nowMs = now))
        assertFalse(canRecallChatMessage(base.copy(id = "local-123"), currentUid = "me", nowMs = now))
    }

    @Test
    fun extractsRecallablePlainTextOnlyForTextMessages() {
        val textMsg = ChatMessage(id = "1", text = "原始文本", senderId = "me", recipientId = "peer", createdAt = "")
        assertEquals("原始文本", recallablePlainText(textMsg, " 原始文本 "))
        assertNull(recallablePlainText(textMsg, "   "))
        assertNull(recallablePlainText(textMsg, "占位", hasResolvedImage = true))
        assertNull(
            recallablePlainText(
                textMsg.copy(mediaType = 1, imageUrl = "https://wx1.sinaimg.cn/large/a.jpg"),
                "分享图片",
            ),
        )
        assertNull(
            recallablePlainText(
                textMsg.copy(mediaType = 15, thumbUrl = "https://wx1.sinaimg.cn/orj100/a.gif"),
                "[动画表情]",
            ),
        )
        assertNull(
            recallablePlainText(
                textMsg.copy(mediaType = 10, videoUrl = "https://example.com/v.mp4"),
                "分享视频",
            ),
        )
        assertNull(recallablePlainText(textMsg.copy(collectionPid = "pid123"), "http://t.cn/abc"))
        assertNull(recallablePlainText(textMsg.copy(mediaType = 5), "file.pdf"))
    }

    @Test
    fun buildsRecalledMessageClearingOriginalPayload() {
        val original = ChatMessage(
            id = "9001",
            text = "敏感内容",
            senderId = "me",
            recipientId = "g1",
            createdAt = "1700000000000",
            mediaType = 1,
            imageUrl = "https://wx1.sinaimg.cn/large/a.jpg",
            thumbUrl = "https://wx1.sinaimg.cn/thumb/a.jpg",
            width = 100,
            height = 200,
            quoteId = "8000",
            quoteSender = "对方",
            quoteText = "旧消息",
            quoteSource = ChatQuoteSource(id = "8000", text = "旧消息"),
            reactions = listOf(ChatReaction(name = "good", count = 2, selected = true)),
            isMentioned = true,
            groupNotice = "特别提醒",
            videoUrl = "https://example.com/v.mp4",
            videoFid = "fid1",
            videoCover = "https://example.com/c.jpg",
            collectionPid = "pid1",
            linkCards = listOf(ChatLinkCard(url = "https://example.com", title = "t", summary = "s")),
        )
        val recalled = buildRecalledChatMessage(original, "你撤回了一条消息。")
        assertEquals("9001", recalled.id)
        assertEquals("me", recalled.senderId)
        assertEquals("你撤回了一条消息", recalled.text)
        assertTrue(recalled.isRecalled)
        assertTrue(recalled.isCenteredNotice)
        assertEquals(0, recalled.mediaType)
        assertEquals("", recalled.imageUrl)
        assertEquals("", recalled.thumbUrl)
        assertEquals("", recalled.quoteId)
        assertNull(recalled.quoteSource)
        assertTrue(recalled.reactions.isEmpty())
        assertFalse(recalled.isMentioned)
        assertEquals("", recalled.groupNotice)
        assertEquals("", recalled.videoUrl)
        assertEquals("", recalled.videoFid)
        assertEquals("", recalled.collectionPid)
        assertTrue(recalled.linkCards.isEmpty())
    }

    @Test
    fun cachesConsumesAndClearsRecallDraftsInMemory() {
        val cache = ChatRecallDraftCache()
        cache.record("m1", "  待重新编辑  ")
        cache.record("m2", "   ")
        cache.record(" ", "忽略")

        assertEquals("待重新编辑", cache.get("m1"))
        assertNull(cache.get("m2"))
        assertEquals("待重新编辑", cache.consume("m1"))
        assertNull(cache.get("m1"))
        assertNull(cache.consume("m1"))

        cache.record("m3", "退出清理")
        cache.clear()
        assertNull(cache.get("m3"))
    }
}
