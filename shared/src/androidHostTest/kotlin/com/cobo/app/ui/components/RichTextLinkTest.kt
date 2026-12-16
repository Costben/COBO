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

    @Test
    fun formatContainerTextToHtmlLinksTopicsAfterOddDecimalAndHexEntities() {
        val raw = "It&#39;s #单引号后话题# 和 &#x23;1 #十六进制实体后话题# &amp; @测试人名<br/>结束"
        val formatted = formatContainerTextToHtml(raw)
        assertTrue(formatted.contains("It&#39;s "))
        assertTrue(formatted.contains(">#单引号后话题#</a>"))
        assertTrue(formatted.contains("&#x23;1 "))
        assertTrue(formatted.contains(">#十六进制实体后话题#</a>"))
        assertTrue(formatted.contains("&amp; "))
        assertTrue(formatted.contains(">@测试人名</a>"))
    }

    @Test
    fun buildLinkRectCandidateIgnoresEmojiZeroWidthAndNonFiniteBoxes() {
        // 模拟「前缀普通文本 #🔥话题#」中 Emoji 低代理项返回 Rect.Zero (0f..0f) 与非法坐标
        val candidate = buildLinkRectCandidate(
            value = "emoji_topic",
            top = 0f,
            bottom = 36f,
            horizontalBoxes = listOf(
                180f to 200f,
                0f to 0f,
                Float.NaN to 220f,
                200f to Float.POSITIVE_INFINITY,
                200f to 260f,
            ),
        )
        assertEquals(LinkRectCandidate("emoji_topic", left = 180f, top = 0f, right = 260f, bottom = 36f), candidate)

        val candidates = listOf(candidate!!)
        // 点击左侧普通正文（远离 180f 超过容错半径）绝不能被拉伸到 0f 而误命中
        assertNull(pickNearestLinkRect(40f, 18f, candidates, horizontalSlopPx = 20f, verticalSlopPx = 12f))
        assertNull(pickNearestLinkRect(150f, 18f, candidates, horizontalSlopPx = 20f, verticalSlopPx = 12f))
        // 点击 Emoji 话题本身及容错边缘正常命中
        assertEquals("emoji_topic", pickNearestLinkRect(172f, 18f, candidates, horizontalSlopPx = 20f, verticalSlopPx = 12f))
        assertEquals("emoji_topic", pickNearestLinkRect(220f, 18f, candidates, horizontalSlopPx = 20f, verticalSlopPx = 12f))
    }

    @Test
    fun forgivingLinkTapRejectsFlingStopLongPressDragAndConsumedUp() {
        // 惯性滚动刹停（down 已被滚动容器消费）绝不触发链接
        assertFalse(
            shouldTriggerForgivingLinkTap(
                downConsumed = true,
                lifted = true,
                moved = false,
                upConsumed = false,
                pressDurationMs = 80L,
                longPressTimeoutMs = 400L,
            ),
        )
        // 长按不触发短按容错
        assertFalse(
            shouldTriggerForgivingLinkTap(
                downConsumed = false,
                lifted = true,
                moved = false,
                upConsumed = false,
                pressDurationMs = 400L,
                longPressTimeoutMs = 400L,
            ),
        )
        // 拖拽或已消费的抬手不触发
        assertFalse(
            shouldTriggerForgivingLinkTap(
                downConsumed = false,
                lifted = true,
                moved = true,
                upConsumed = false,
                pressDurationMs = 80L,
                longPressTimeoutMs = 400L,
            ),
        )
        assertFalse(
            shouldTriggerForgivingLinkTap(
                downConsumed = false,
                lifted = true,
                moved = false,
                upConsumed = true,
                pressDurationMs = 80L,
                longPressTimeoutMs = 400L,
            ),
        )
        // 正常短按允许触发
        assertTrue(
            shouldTriggerForgivingLinkTap(
                downConsumed = false,
                lifted = true,
                moved = false,
                upConsumed = false,
                pressDurationMs = 120L,
                longPressTimeoutMs = 400L,
            ),
        )
    }

    @Test
    fun linkTapDedupGuardAlsoSuppressesDuplicateClickableAnnotationKey() {
        var now = 2_000L
        val guard = LinkTapDedupGuard(clock = { now })
        assertFalse(guard.shouldIgnore("clickable:fold_expand"))
        now = 2_050L
        assertTrue(guard.shouldIgnore("clickable:fold_expand"))
        now = 2_300L
        assertFalse(guard.shouldIgnore("clickable:fold_expand"))
    }
}
