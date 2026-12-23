package com.cobo.app.screen

import com.cobo.app.data.NotificationItem
import com.cobo.app.data.Status
import com.cobo.app.data.User
import org.junit.Assert.assertEquals
import org.junit.Test

class MessagesAggregatePreviewTest {

    @Test
    fun collapseAggregatePreviewTextHandlesEmptyAndWhitespaceOnly() {
        assertEquals("", collapseAggregatePreviewText(""))
        assertEquals("", collapseAggregatePreviewText("   "))
        assertEquals("", collapseAggregatePreviewText(" \r\n\t\u00A0\u3000\n "))
    }

    @Test
    fun collapseAggregatePreviewTextFoldsNewlinesAndMultipleSpaces() {
        assertEquals(
            "第一行 第二行 第三行 第四行",
            collapseAggregatePreviewText("  第一行\r\n\r\n第二行\t  \u00A0第三行\u3000\u3000第四行  "),
        )
        assertEquals(
            "单行正文",
            collapseAggregatePreviewText("单行正文"),
        )
        assertEquals(
            "a b c",
            collapseAggregatePreviewText("a\rb\nc"),
        )
    }

    @Test
    fun previewFromNotificationCollapsesBodyNameAndFallbacks() {
        val multiline = NotificationItem(
            id = "n1",
            user = User(id = "u1", name = "  张三\n ", avatar = ""),
            createdAt = "",
            actionLabel = "评论了你",
            textHtml = """<img alt="[可爱]"><p>第一段</p>  <br/>第二行&#10;${"\r\n"}   第三行""",
        )
        assertEquals("张三：[可爱]第一段 第二行 第三行", previewFromNotification(multiline))

        val blankBodyWithAction = NotificationItem(
            id = "n2",
            user = User(id = "u2", name = "李四", avatar = ""),
            createdAt = "",
            actionLabel = "  赞了你的\n评论  ",
            textHtml = " \u200B\r\n\t\u00A0\u3000 ",
        )
        assertEquals("李四：赞了你的 评论", previewFromNotification(blankBodyWithAction))

        val bodyOnly = NotificationItem(
            id = "n3",
            user = null,
            createdAt = "",
            actionLabel = "",
            textHtml = "无昵称\n回复",
        )
        assertEquals("无昵称 回复", previewFromNotification(bodyOnly))

        val nameOnly = NotificationItem(
            id = "n4",
            user = User(id = "u4", name = "  王五\t", avatar = ""),
            createdAt = "",
            actionLabel = "   \n ",
            textHtml = "",
        )
        assertEquals("王五", previewFromNotification(nameOnly))

        val empty = NotificationItem(
            id = "n5",
            user = User(id = "u5", name = " \r\n ", avatar = ""),
            createdAt = "",
            actionLabel = "  ",
            textHtml = "\n\t",
        )
        assertEquals("", previewFromNotification(empty))
    }

    @Test
    fun previewFromStatusCollapsesHtmlBreaksAndHandlesEmptyCases() {
        val status = Status(
            id = "s1",
            mid = "m1",
            textHtml = "@我&nbsp;&nbsp;第一行<br>第二行\r\n\t\u3000第三行",
            createdAt = "",
            source = "",
            user = User(id = "u1", name = "博主\nA", avatar = ""),
        )
        assertEquals("博主 A：@我 第一行 第二行 第三行", previewFromStatus(status))

        val bodyOnly = Status(
            id = "s2",
            mid = "m2",
            textHtml = "  只有\r正文  ",
            createdAt = "",
            source = "",
            user = null,
        )
        assertEquals("只有 正文", previewFromStatus(bodyOnly))

        val nameOnly = Status(
            id = "s3",
            mid = "m3",
            textHtml = " \n\r\t ",
            createdAt = "",
            source = "",
            user = User(id = "u3", name = "仅昵称", avatar = ""),
        )
        assertEquals("仅昵称", previewFromStatus(nameOnly))

        val empty = Status(
            id = "s4",
            mid = "m4",
            textHtml = " \r\n ",
            createdAt = "",
            source = "",
            user = null,
        )
        assertEquals("", previewFromStatus(empty))
    }
}
