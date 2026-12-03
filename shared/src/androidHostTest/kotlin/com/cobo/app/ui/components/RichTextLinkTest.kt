package com.cobo.app.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
