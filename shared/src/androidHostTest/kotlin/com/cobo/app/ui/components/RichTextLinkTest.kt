package com.cobo.app.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import com.cobo.app.data.formatContainerTextToHtml
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RichTextLinkTest {

    private val annotated: AnnotatedString = buildAnnotatedString {
        append("前缀") // 0..1
        append("链接") // 2..3
        addLink(LinkAnnotation.Url("https://example.com/a"), 2, 4)
        append("中间") // 4..5
        append("尾部") // 6..7
        addLink(LinkAnnotation.Url("https://example.com/b"), 6, 8)
        append("展开") // 8..9
        addLink(LinkAnnotation.Clickable(tag = "fold_expand", linkInteractionListener = null), 8, 10)
    }

    @Test
    fun resolvesUrlInsideLinkRange() {
        assertEquals("https://example.com/a", linkUrlAtIndex(annotated, 2)?.url)
        assertEquals("https://example.com/a", linkUrlAtIndex(annotated, 3)?.url)
        assertEquals("https://example.com/b", linkUrlAtIndex(annotated, 6)?.url)
        assertEquals("https://example.com/b", linkUrlAtIndex(annotated, 7)?.url)
    }

    @Test
    fun ignoresPlainTextAndClickableAnnotations() {
        assertNull(linkUrlAtIndex(annotated, 0))
        assertNull(linkUrlAtIndex(annotated, 4))
        assertNull(linkUrlAtIndex(annotated, 8))
        assertNull(linkUrlAtIndex(annotated, 9))
    }

    @Test
    fun clampsOutOfRangeLookups() {
        assertNull(linkUrlAtIndex(annotated, -20))
        assertNull(linkUrlAtIndex(annotated, 999))
        assertNull(linkUrlAtIndex(AnnotatedString(""), 0))
    }

    @Test
    fun pickNearestLinkRectHitsExactAndEdgeSlopAndRejectsFarBlankSpace() {
        val candidates = listOf(
            LinkRectCandidate("topic_a", left = 10f, top = 0f, right = 110f, bottom = 36f),
            LinkRectCandidate("full_text", left = 160f, top = 40f, right = 220f, bottom = 76f),
        )
        assertEquals("topic_a", pickNearestLinkRect(50f, 18f, candidates, horizontalSlopPx = 20f, verticalSlopPx = 12f))
        assertEquals("topic_a", pickNearestLinkRect(122f, 39f, candidates, horizontalSlopPx = 20f, verticalSlopPx = 12f))
        assertNull(pickNearestLinkRect(380f, 58f, candidates, horizontalSlopPx = 12f, verticalSlopPx = 9f))
    }

    @Test
    fun pickNearestLinkRectArbitratesAdjacentLinksByDistance() {
        val candidates = listOf(
            LinkRectCandidate("topic_left", left = 0f, top = 0f, right = 80f, bottom = 36f),
            LinkRectCandidate("user_right", left = 92f, top = 0f, right = 180f, bottom = 36f),
        )
        assertEquals("topic_left", pickNearestLinkRect(83f, 18f, candidates, horizontalSlopPx = 20f, verticalSlopPx = 10f))
        assertEquals("user_right", pickNearestLinkRect(89f, 18f, candidates, horizontalSlopPx = 20f, verticalSlopPx = 10f))
    }

    @Test
    fun linkTapDedupGuardSuppressesImmediateDuplicateAndAllowsLaterOrDifferentUrl() {
        var now = 1_000L
        val guard = LinkTapDedupGuard(clock = { now })
        assertFalse(guard.shouldIgnore("https://m.weibo.cn/k/topicA"))
        now = 1_120L
        assertTrue(guard.shouldIgnore("https://m.weibo.cn/k/topicA"))
        assertFalse(guard.shouldIgnore("https://m.weibo.cn/n/userB"))
        now = 1_500L
        assertFalse(guard.shouldIgnore("https://m.weibo.cn/n/userB"))
    }

    @Test
    fun formatContainerTextToHtmlEnrichesBareTopicAndMentionInMixedHtml() {
        val raw = "第一行<br/>#测试话题# 欢迎 @测试用户 以及 <a href=\"/k/已有\">#已有#</a> 和 &#39;引号&#39; test@example.com"
        val formatted = formatContainerTextToHtml(raw)
        assertTrue(formatted.contains("<a href=\"https://m.weibo.cn/k/"))
        assertTrue(formatted.contains(">#测试话题#</a>"))
        assertTrue(formatted.contains("<a href=\"/n/"))
        assertTrue(formatted.contains(">@测试用户</a>"))
        assertTrue(formatted.contains("<a href=\"/k/已有\">#已有#</a>"))
        assertTrue(formatted.contains("&#39;引号&#39;"))
        assertFalse(formatted.contains("example.com</a>"))
    }
}
