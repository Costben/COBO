package com.cobo.app.ui.components

import com.cobo.app.data.Status
import com.cobo.app.data.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusCardCopyTest {

    @Test
    fun statusShareUrlPrefersMidAndFallsBackToId() {
        val withMid = Status(
            id = "100",
            mid = "200",
            textHtml = "正文",
            createdAt = "",
            source = "",
            user = null,
        )
        assertEquals("https://m.weibo.cn/status/200", statusShareUrl(withMid))

        val idOnly = withMid.copy(mid = "")
        assertEquals("https://m.weibo.cn/status/100", statusShareUrl(idOnly))

        val empty = withMid.copy(id = "", mid = "")
        assertEquals("", statusShareUrl(empty))
    }

    @Test
    fun statusCopyPlainTextFallsBackToQuotedStatusWhenOwnTextBlank() {
        val quoted = Status(
            id = "9001",
            mid = "9001",
            textHtml = "原博第一行<br/>原博第二行",
            createdAt = "",
            source = "",
            user = User(id = "u1", name = "原作者", avatar = ""),
        )
        val repostBlank = Status(
            id = "9002",
            mid = "9002",
            textHtml = "   ",
            createdAt = "",
            source = "",
            user = User(id = "u2", name = "转发者", avatar = ""),
            retweeted = quoted,
        )
        assertEquals("@原作者：原博第一行\n原博第二行", statusCopyPlainText(repostBlank))

        val normal = repostBlank.copy(textHtml = "转发评论<br/>第二行")
        assertEquals("转发评论\n第二行", statusCopyPlainText(normal))

        val emojiOnly = repostBlank.copy(textHtml = "<img alt=\"[doge]\" src=\"https://face.t.sinajs.cn/doge.png\"/>")
        assertEquals("[doge]", statusCopyPlainText(emojiOnly))

        val textWithEmojiAndFullText = repostBlank.copy(
            textHtml = "笑死<img alt=\"[doge]\" src=\"https://face.t.sinajs.cn/doge.png\"/><br/>第二行…<a href=\"https://m.weibo.cn/status/9002\">全文</a>",
        )
        assertEquals("笑死[doge]\n第二行", statusCopyPlainText(textWithEmojiAndFullText))

        val zeroWidthOwn = repostBlank.copy(textHtml = "\u200B\uFEFF ")
        assertEquals("@原作者：原博第一行\n原博第二行", statusCopyPlainText(zeroWidthOwn))
    }

    @Test
    fun statusCardLongPressGuardTracksLinkAndDeduplicatesNestedTriggers() {
        var now = 1_000L
        val guard = StatusCardLongPressGuard(clock = { now })
        assertFalse(guard.activeLinkPress)
        guard.activeLinkPress = true
        assertTrue(guard.activeLinkPress)
        assertFalse(guard.tryConsumeCardLongPress())

        guard.activeLinkPress = false
        assertTrue(guard.tryConsumeCardLongPress())
        // 嵌套转发块与外层卡片在同一手势周期内先后触发时，只放行一次
        now = 1_020L
        assertFalse(guard.tryConsumeCardLongPress())
        now = 1_400L
        assertTrue(guard.tryConsumeCardLongPress())
    }
}
