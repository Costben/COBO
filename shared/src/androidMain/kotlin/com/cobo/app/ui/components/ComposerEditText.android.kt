package com.cobo.app.ui.components

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.InputFilter
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.DynamicDrawableSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import com.cobo.app.App
import com.cobo.app.data.WeiboEmojiBitmaps
import com.cobo.app.data.findComposerMentionRanges
import io.github.suqi8.coui.kmp.theme.COUITheme
import java.util.WeakHashMap

private val androidEmojiPattern = Regex("\\[[^\\]]+\\]")
private val editTextRegistry = WeakHashMap<ComposerInputState, EmojiSpanEditText>()

@Composable
internal actual fun PlatformComposerEditText(
    state: ComposerInputState,
    modifier: Modifier,
    hint: String,
    maxCount: Int,
    minLines: Int,
    maxLines: Int,
    textStyle: TextStyle,
    onFocused: (() -> Unit)?,
) {
    val textColor = COUITheme.colorScheme.onSurface.toArgb()
    val hintColor = COUITheme.colorScheme.onSurfaceSecondary.toArgb()
    val mentionColor = COUITheme.colorScheme.primary.toArgb()
    val fontSizeSp = textStyle.fontSize.let { if (it.type == TextUnitType.Sp) it.value else 16f }
    val emojiSizePx = with(LocalDensity.current) { (fontSizeSp * 1.2f).sp.toPx() }.toInt().coerceAtLeast(16)
    val currentOnFocused by rememberUpdatedState(onFocused)
    val appContext = LocalContext.current.applicationContext

    LaunchedEffect(state.text, emojiSizePx) {
        val codes = androidEmojiPattern.findAll(state.text).map { it.value }.distinct().toList()
        if (codes.isEmpty()) return@LaunchedEffect
        if (codes.any { !WeiboEmojiBitmaps.hasUrl(it) }) {
            App.repo.emotions()
        }
        var changed = false
        for (code in codes) {
            if (WeiboEmojiBitmaps.getCached(code) != null || WeiboEmojiBitmaps.hasFailed(code)) continue
            val url = WeiboEmojiBitmaps.urlOf(code)
            val fromCoil = if (url != null) {
                val request = ImageRequest.Builder(appContext)
                    .data(url)
                    .allowHardware(false)
                    .build()
                val result = appContext.imageLoader.execute(request) as? SuccessResult
                result?.image?.let { WeiboEmojiBitmaps.cacheFromCoil(code, it) } ?: false
            } else {
                false
            }
            if (fromCoil || WeiboEmojiBitmaps.ensureLoaded(code) || WeiboEmojiBitmaps.hasFailed(code)) {
                changed = true
            }
        }
        if (changed) {
            editTextRegistry[state]?.reRenderEmoji(emojiSizePx)
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            EmojiSpanEditText(context).apply {
                val verticalPadding = (10 * resources.displayMetrics.density).toInt()
                setBackgroundColor(AndroidColor.TRANSPARENT)
                gravity = Gravity.TOP or Gravity.START
                inputType = android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                imeOptions = EditorInfo.IME_FLAG_NO_ENTER_ACTION
                setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSizeSp)
                setLineSpacing(0f, 1.158f)
                setTextColor(textColor)
                setHintTextColor(hintColor)
                this.hint = hint
                this.minLines = minLines
                this.maxLines = maxLines
                filters = arrayOf(InputFilter.LengthFilter(maxCount))
                setPadding(0, verticalPadding, 0, verticalPadding)
                isFocusableInTouchMode = true
                includeFontPadding = false
                lastMentionColor = mentionColor
                isSyncingFromState = true
                try {
                    val selStart = state.value.selection.start.coerceIn(0, state.text.length)
                    val selEnd = state.value.selection.end.coerceIn(0, state.text.length)
                    val initialSpannable = buildStyledText(state.text, emojiSizePx, mentionColor, selEnd)
                    setText(initialSpannable)
                    setSelection(selStart.coerceAtMost(text.length), selEnd.coerceAtMost(text.length))
                } finally {
                    isSyncingFromState = false
                }
                onSelectionUpdated = { selStart, selEnd ->
                    if (!isSyncingFromState && text?.toString() == state.text) {
                        state.updateSelectionFromPlatform(selStart, selEnd)
                    }
                }
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        if (s == null || isSyncingFromState) return
                        val selStart = selectionStart.coerceIn(0, s.length)
                        val selEnd = selectionEnd.coerceIn(0, s.length)
                        state.updateFromPlatform(s.toString(), selStart, selEnd)
                        renderEmojiSpans(s, emojiSizePx)
                        renderMentionSpans(s, lastMentionColor, selEnd)
                    }
                })
                setOnFocusChangeListener { _, focused ->
                    if (focused) currentOnFocused?.invoke()
                }
                editTextRegistry[state] = this
                state.requestFocusAction = { requestFocusAndShowKeyboard() }
                state.clearFocusAction = {
                    cancelPendingFocus()
                    clearFocus()
                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                    imm?.hideSoftInputFromWindow(windowToken, 0)
                }
                if (state.pendingFocusRequest) {
                    state.pendingFocusRequest = false
                    requestFocusAndShowKeyboard()
                }
            }
        },
        update = { view ->
            view.setTextColor(textColor)
            view.setHintTextColor(hintColor)
            val colorChanged = view.lastMentionColor != mentionColor
            view.lastMentionColor = mentionColor
            if (view.text.toString() != state.text) {
                val selStart = state.value.selection.start.coerceIn(0, state.text.length)
                val selEnd = state.value.selection.end.coerceIn(0, state.text.length)
                val styled = view.buildStyledText(state.text, emojiSizePx, mentionColor, selEnd)
                view.isSyncingFromState = true
                try {
                    view.setText(styled)
                    val maxLen = view.text.length
                    view.setSelection(selStart.coerceAtMost(maxLen), selEnd.coerceAtMost(maxLen))
                } finally {
                    view.isSyncingFromState = false
                }
                val actualText = view.text.toString()
                if (actualText != state.text) {
                    state.updateFromPlatform(actualText, view.selectionStart, view.selectionEnd)
                    view.reRenderSpans(emojiSizePx, mentionColor)
                }
            } else if (colorChanged) {
                view.reRenderMentions(mentionColor)
            }
            editTextRegistry[state] = view
            state.requestFocusAction = { view.requestFocusAndShowKeyboard() }
            if (state.pendingFocusRequest) {
                state.pendingFocusRequest = false
                view.requestFocusAndShowKeyboard()
            }
        },
    )

    DisposableEffect(state) {
        onDispose {
            editTextRegistry.remove(state)?.cancelPendingFocus()
            state.requestFocusAction = null
            state.clearFocusAction = null
        }
    }
}

private class EmojiImageSpan(
    drawable: Drawable,
    val phrase: String,
    val sizePx: Int,
    val isPlaceholder: Boolean,
) : ImageSpan(drawable, DynamicDrawableSpan.ALIGN_CENTER)

private data class DesiredEmojiSpan(
    val start: Int,
    val end: Int,
    val phrase: String,
    val drawable: Drawable,
    val isPlaceholder: Boolean,
)

internal fun EditText.buildStyledText(
    source: String,
    emojiSizePx: Int,
    mentionColor: Int,
    cursor: Int,
): SpannableStringBuilder = SpannableStringBuilder(source).apply {
    renderEmojiSpans(this, emojiSizePx)
    renderMentionSpans(this, mentionColor, cursor)
}

internal fun EditText.renderEmojiSpans(editable: Spannable?, sizePx: Int) {
    if (editable == null) return
    runCatching {
        if (editable.isEmpty()) {
            editable.getSpans(0, 0, ImageSpan::class.java).forEach(editable::removeSpan)
            return
        }
        val desired = ArrayList<DesiredEmojiSpan>()
        for (match in androidEmojiPattern.findAll(editable)) {
            val cached = WeiboEmojiBitmaps.getCached(match.value)?.asAndroidBitmap()
            val (drawable, isPlaceholder) = when {
                cached != null -> BitmapDrawable(resources, cached).apply {
                    setBounds(0, 0, sizePx, sizePx)
                } to false
                WeiboEmojiBitmaps.hasUrl(match.value) && !WeiboEmojiBitmaps.hasFailed(match.value) ->
                    ColorDrawable(AndroidColor.TRANSPARENT).apply {
                        setBounds(0, 0, sizePx, sizePx)
                    } to true
                else -> continue
            }
            desired += DesiredEmojiSpan(
                start = match.range.first,
                end = match.range.last + 1,
                phrase = match.value,
                drawable = drawable,
                isPlaceholder = isPlaceholder,
            )
        }
        val existing = editable.getSpans(0, editable.length, ImageSpan::class.java)
        val existingSorted = existing.sortedBy { editable.getSpanStart(it) }
        val unchanged = existingSorted.size == desired.size && existingSorted.indices.all { idx ->
            val span = existingSorted[idx] as? EmojiImageSpan ?: return@all false
            val target = desired[idx]
            span.phrase == target.phrase &&
                span.sizePx == sizePx &&
                span.isPlaceholder == target.isPlaceholder &&
                editable.getSpanStart(span) == target.start &&
                editable.getSpanEnd(span) == target.end
        }
        if (unchanged) return

        val reusableByKey = HashMap<Triple<Int, Int, String>, EmojiImageSpan>()
        for (span in existing) {
            val emojiSpan = span as? EmojiImageSpan
            if (emojiSpan != null && emojiSpan.sizePx == sizePx) {
                val start = editable.getSpanStart(emojiSpan)
                val end = editable.getSpanEnd(emojiSpan)
                val key = Triple(start, end, emojiSpan.phrase)
                val matchTarget = desired.firstOrNull {
                    it.start == start && it.end == end && it.phrase == emojiSpan.phrase && it.isPlaceholder == emojiSpan.isPlaceholder
                }
                if (matchTarget != null && key !in reusableByKey) {
                    reusableByKey[key] = emojiSpan
                    continue
                }
            }
            editable.removeSpan(span)
        }
        for (target in desired) {
            val key = Triple(target.start, target.end, target.phrase)
            if (key in reusableByKey) continue
            editable.setSpan(
                EmojiImageSpan(target.drawable, target.phrase, sizePx, target.isPlaceholder),
                target.start,
                target.end,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
    }
}

private class MentionColorSpan(color: Int) : ForegroundColorSpan(color)

internal fun renderMentionSpans(editable: Spannable?, mentionColor: Int, cursor: Int) {
    if (editable == null || mentionColor == 0) return
    runCatching {
        val ranges = findComposerMentionRanges(editable.toString(), cursor)
        val existing = editable.getSpans(0, editable.length, MentionColorSpan::class.java)
        val unchanged = existing.size == ranges.size && existing.indices.all { idx ->
            val span = existing[idx]
            val range = ranges[idx]
            span.foregroundColor == mentionColor &&
                editable.getSpanStart(span) == range.first &&
                editable.getSpanEnd(span) == range.last + 1
        }
        if (unchanged) return
        existing.forEach(editable::removeSpan)
        for (range in ranges) {
            editable.setSpan(
                MentionColorSpan(mentionColor),
                range.first,
                range.last + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
            )
        }
    }
}

private fun emojiRangeAt(text: CharSequence, offset: Int): IntRange? {
    for (match in androidEmojiPattern.findAll(text)) {
        if (WeiboEmojiBitmaps.getCached(match.value) == null && !WeiboEmojiBitmaps.hasUrl(match.value)) continue
        if (offset > match.range.first && offset <= match.range.last + 1) return match.range
    }
    return null
}

internal class EmojiSpanEditText(context: Context) : EditText(context) {
    var onSelectionUpdated: ((Int, Int) -> Unit)? = null
    var lastMentionColor: Int = 0
    var isSyncingFromState: Boolean = false
    private var focusRequested: Boolean = false
    private var focusRetryCount: Int = 0
    private val showKeyboardRunnable: Runnable = object : Runnable {
        override fun run() {
            if (!focusRequested || !isAttachedToWindow || !isFocusableInTouchMode) return
            if (!hasFocus()) {
                requestFocus()
            }
            if (!hasWindowFocus()) return
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            val shown = imm?.showSoftInput(this@EmojiSpanEditText, InputMethodManager.SHOW_IMPLICIT) == true
            if (shown || focusRetryCount >= 3) {
                focusRequested = false
                focusRetryCount = 0
            } else {
                focusRetryCount++
                postDelayed(this, 60L)
            }
        }
    }

    fun requestFocusAndShowKeyboard() {
        focusRequested = true
        focusRetryCount = 0
        removeCallbacks(showKeyboardRunnable)
        post(showKeyboardRunnable)
    }

    fun cancelPendingFocus() {
        focusRequested = false
        focusRetryCount = 0
        removeCallbacks(showKeyboardRunnable)
    }

    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus && focusRequested) {
            removeCallbacks(showKeyboardRunnable)
            post(showKeyboardRunnable)
        }
    }

    override fun onDetachedFromWindow() {
        cancelPendingFocus()
        super.onDetachedFromWindow()
    }

    fun reRenderEmoji(sizePx: Int) {
        renderEmojiSpans(text, sizePx)
    }

    fun reRenderMentions(mentionColor: Int) {
        renderMentionSpans(text, mentionColor, selectionEnd.coerceAtLeast(0))
    }

    fun reRenderSpans(sizePx: Int, mentionColor: Int) {
        renderEmojiSpans(text, sizePx)
        renderMentionSpans(text, mentionColor, selectionEnd.coerceAtLeast(0))
    }

    override fun onSelectionChanged(selStart: Int, selEnd: Int) {
        super.onSelectionChanged(selStart, selEnd)
        if (!isSyncingFromState && selStart >= 0 && selEnd >= 0) {
            onSelectionUpdated?.invoke(selStart, selEnd)
            renderMentionSpans(text, lastMentionColor, selEnd)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DEL && selectionStart == selectionEnd && selectionStart > 0) {
            val range = emojiRangeAt(text ?: return super.onKeyDown(keyCode, event), selectionStart)
            if (range != null) {
                text?.delete(range.first, range.last + 1)
                setSelection(range.first.coerceAtMost(text?.length ?: 0))
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? {
        val base = super.onCreateInputConnection(outAttrs) ?: return null
        return object : InputConnectionWrapper(base, true) {
            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                if (deleteWholeEmoji(beforeLength)) return true
                return super.deleteSurroundingText(beforeLength, afterLength)
            }

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
                if (deleteWholeEmoji(beforeLength)) return true
                return super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)
            }
        }
    }

    private fun deleteWholeEmoji(beforeLength: Int): Boolean {
        if (beforeLength <= 0 || selectionStart != selectionEnd || selectionStart <= 0) return false
        val editable = text ?: return false
        val caret = selectionStart
        val range = emojiRangeAt(editable, caret) ?: return false
        if (caret - beforeLength > range.first) {
            editable.delete(range.first, caret)
            setSelection(range.first.coerceAtMost(editable.length))
            return true
        }
        return false
    }
}
