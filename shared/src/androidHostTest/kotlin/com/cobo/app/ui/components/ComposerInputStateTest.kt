package com.cobo.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** C1 */
class ComposerInputStateTest {
    @Test
    fun insertAfterPlatformTextEditPreservesTypedText() {
        val state = ComposerInputState("")
        state.updateFromPlatform("这条评论很有意思", 8, 8)
        state.insert("[doge]")

        assertEquals("这条评论很有意思[doge]", state.text)
        assertEquals("这条评论很有意思[doge]", state.value.text)
        assertEquals(14, state.cursor)
        assertEquals(14, state.value.selection.start)
        assertEquals(14, state.value.selection.end)
    }

    @Test
    fun insertAtMiddleCursorAndSelectionPreservesSurroundingText() {
        val state = ComposerInputState("")
        state.updateFromPlatform("hello world", 11, 11)
        state.updateSelectionFromPlatform(5, 5)
        state.insert("[微笑]")

        assertEquals("hello[微笑] world", state.text)
        assertEquals(9, state.cursor)

        state.updateSelectionFromPlatform(10, 15)
        state.insert("[doge]")

        assertEquals("hello[微笑] [doge]", state.text)
        assertEquals(16, state.cursor)
    }

    @Test
    fun insertWithCursorBackAndStaleValueFallbackPreservesText() {
        val state = ComposerInputState("")
        state.text = "先打一段字"
        state.cursor = 5

        state.insert("##", cursorBack = 1)

        assertEquals("先打一段字##", state.text)
        assertEquals("先打一段字##", state.value.text)
        assertEquals(6, state.cursor)
    }

    @Test
    fun initialCursorZeroPlacesInputBeforePrefilledRepostChain() {
        // C5: 转发链预填在右侧时，初始光标停在开头，先输入或插表情都会落到最左侧。
        val state = ComposerInputState("//@转发者B:内容", initialCursor = 0)
        assertEquals(0, state.cursor)
        assertEquals(0, state.value.selection.start)
        assertEquals(0, state.value.selection.end)

        state.insert("哈哈")
        assertEquals("哈哈//@转发者B:内容", state.text)
        assertEquals(2, state.cursor)
    }

    @Test
    fun focusUsesPlatformActionOrQueuesPendingRequestAndClearCancelsIt() {
        val state = ComposerInputState("")
        assertFalse(state.pendingFocusRequest)

        state.focus()
        assertTrue(state.pendingFocusRequest)

        var cleared = 0
        state.clearFocusAction = { cleared++ }
        state.clearFocus()
        assertFalse(state.pendingFocusRequest)
        assertEquals(1, cleared)

        var focused = 0
        state.requestFocusAction = { focused++ }
        state.pendingFocusRequest = true
        state.focus()
        assertFalse(state.pendingFocusRequest)
        assertEquals(1, focused)
    }
}
