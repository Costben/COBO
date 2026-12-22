package com.cobo.app.screen

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatMentionTest {

    @Test
    fun emptyDraftInsertsMentionWithTrailingSpace() {
        val result = insertChatMention(TextFieldValue(""), "阿夏")
        assertEquals("@阿夏 ", result.text)
        assertEquals(TextRange(4), result.selection)
    }

    @Test
    fun insertsAtStartWithoutLeadingSpace() {
        val result = insertChatMention(TextFieldValue("明天见", TextRange(0)), "阿夏")
        assertEquals("@阿夏 明天见", result.text)
        assertEquals(TextRange(4), result.selection)
    }

    @Test
    fun insertsAtEndAddingLeadingAndTrailingSpace() {
        val result = insertChatMention(TextFieldValue("你好", TextRange(2)), "阿夏")
        assertEquals("你好 @阿夏 ", result.text)
        assertEquals(TextRange(7), result.selection)
    }

    @Test
    fun insertsInMiddleWithoutAdjacentSpaces() {
        val result = insertChatMention(TextFieldValue("你好世界", TextRange(2)), "阿夏")
        assertEquals("你好 @阿夏 世界", result.text)
        assertEquals(TextRange(7), result.selection)
    }

    @Test
    fun doesNotDuplicateExistingLeadingSpace() {
        val result = insertChatMention(TextFieldValue("你好 ", TextRange(3)), "阿夏")
        assertEquals("你好 @阿夏 ", result.text)
        assertEquals(TextRange(7), result.selection)
    }

    @Test
    fun doesNotDuplicateExistingTrailingSpaceAndAdvancesCursor() {
        val result = insertChatMention(TextFieldValue("你好 世界", TextRange(2)), "阿夏")
        assertEquals("你好 @阿夏 世界", result.text)
        assertEquals(TextRange(7), result.selection)
    }

    @Test
    fun doesNotDuplicateSpacesWhenCursorIsBetweenSpaces() {
        val result = insertChatMention(TextFieldValue("a  b", TextRange(2)), "阿夏")
        assertEquals("a @阿夏 b", result.text)
        assertEquals(TextRange(6), result.selection)
    }

    @Test
    fun replacesSelectedRangeAndReversedSelection() {
        val forward = insertChatMention(TextFieldValue("你好 旧文本!", TextRange(3, 6)), "阿夏")
        assertEquals("你好 @阿夏 !", forward.text)
        assertEquals(TextRange(7), forward.selection)

        val reversed = insertChatMention(TextFieldValue("你好", TextRange(2, 0)), "阿夏")
        assertEquals("@阿夏 ", reversed.text)
        assertEquals(TextRange(4), reversed.selection)
    }

    @Test
    fun stripsLeadingAtSymbolsWhitespaceAndNewlines() {
        val result = insertChatMention(TextFieldValue("你好", TextRange(2)), " @@ 阿\r\n夏 \n")
        assertEquals("你好 @阿夏 ", result.text)
        assertEquals(TextRange(7), result.selection)
    }

    @Test
    fun skipsBlankAndAtOnlyNames() {
        val original = TextFieldValue("你好世界", TextRange(2))
        assertEquals(original, insertChatMention(original, ""))
        assertEquals(original, insertChatMention(original, "   \r\n\t "))
        assertEquals(original, insertChatMention(original, "@@@"))
        assertEquals(original, insertChatMention(original, " @ \n @ "))
    }

    @Test
    fun handlesNewlinesAroundCursor() {
        val afterNewline = insertChatMention(TextFieldValue("第一行\n", TextRange(4)), "阿夏")
        assertEquals("第一行\n@阿夏 ", afterNewline.text)
        assertEquals(TextRange(8), afterNewline.selection)

        val beforeNewline = insertChatMention(TextFieldValue("第一行\n第二行", TextRange(3)), "阿夏")
        assertEquals("第一行 @阿夏 \n第二行", beforeNewline.text)
        assertEquals(TextRange(8), beforeNewline.selection)
    }

    @Test
    fun resolveGroupMentionNameRejectsBlankAndFallbackLabel() {
        assertNull(resolveGroupMentionName(null))
        assertNull(resolveGroupMentionName(""))
        assertNull(resolveGroupMentionName("  @ \n "))
        assertNull(resolveGroupMentionName("群成员"))
        assertNull(resolveGroupMentionName(" @群成员 "))
        assertEquals("阿夏", resolveGroupMentionName(" @@阿\r\n夏 "))
    }
}
