package com.cobo.app.ui.components

import com.cobo.app.platform.decodeHtmlEntities

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cobo.app.App
import com.cobo.app.data.WeiboEmojiBitmaps
import com.cobo.app.data.WeiboIntroFoldMaxNewlines
import com.cobo.app.data.WeiboIntroFoldWidth
import com.cobo.app.data.foldWeiboText
import com.cobo.app.data.stripHtml
import com.cobo.app.platform.copyToClipboard
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.LocalLinkHandler
import com.cobo.app.ui.resolveWeiboLink
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme

private const val SuperTopicAlt = "◆"
private const val VideoGlyph = "▶"
private const val ImageGlyph = "[图]"
private const val WeiboGlyph = "[博]"

internal enum class LinkGlyph {
    SuperTopic,
    Video,
    Image,
    Weibo,
}

private class LinkGlyphSpec(
    val tag: String,
    val alt: String,
    val icon: ImageVector,
    val yOffset: Dp,
)

private fun glyphSpec(glyph: LinkGlyph): LinkGlyphSpec = when (glyph) {
    LinkGlyph.SuperTopic -> LinkGlyphSpec("st", SuperTopicAlt, CoboIcons.SuperTopic, 0.dp)
    LinkGlyph.Video -> LinkGlyphSpec("vid", VideoGlyph, CoboIcons.VideoCamera, (-0.5).dp)
    LinkGlyph.Image -> LinkGlyphSpec("img", ImageGlyph, CoboIcons.Image, (-0.5).dp)
    LinkGlyph.Weibo -> LinkGlyphSpec("wb", WeiboGlyph, CoboIcons.Weibo, (-0.5).dp)
}

/**
 * Picks the prefix glyph/icon that belongs in front of a link.
 *
 * - 超话: `https://m.weibo.cn/p/index?extparam=英超&containerid=1008086c62...`、`sinaweibo://pageinfo?...`
 *   以及 `m.weibo.cn/p/index?...`。普通话题链接走 `m.weibo.cn/search`，不加标记（跟微博一致）。
 * - 视频: `https://video.weibo.com/show?fid=...`、`m.weibo.cn/s/video/index?...`、`sinaweibo://video/...`。
 * - 查看图片 / 微博正文: 链接文案为「查看图片」或地址指向 `photo.weibo.com`，以及链接文案为「微博正文」。
 */
internal fun glyphFor(url: String, label: String): LinkGlyph? {
    val lower = url.lowercase()
    val trimmed = label.trim()
    return when {
        lower.contains("100808") ||
            lower.contains("pageinfo") ||
            lower.contains("m.weibo.cn/p/index") ||
            lower.contains("/p/index?") -> LinkGlyph.SuperTopic

        lower.contains("video.weibo.com") ||
            lower.contains("/s/video/") ||
            lower.contains("video/index?") ||
            lower.startsWith("sinaweibo://video") ||
            lower.startsWith("intent://gotovideo") ||
            com.cobo.app.ui.isWeiboLiveLink(url) -> LinkGlyph.Video

        trimmed == "查看图片" ||
            trimmed == "评论配图" ||
            lower.contains("photo.weibo.com") -> LinkGlyph.Image

        trimmed == "微博正文" -> LinkGlyph.Weibo

        else -> null
    }
}

private class ParsedLink(
    val start: Int,
    val end: Int,
    val url: String,
    val glyph: LinkGlyph?,
)

private class ParsedWeiboContent(
    val plain: String,
    val links: List<ParsedLink>,
)

private val HtmlAnchorOpenRegex = Regex("""<a\b[^>]*?href\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))[^>]*>""", RegexOption.IGNORE_CASE)
private val HtmlNumericEntityDoubleEscapeRegex = Regex("&amp;#(\\d+);")
private val HtmlBrRegex = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
private val HtmlClosePRegex = Regex("</p\\s*>", RegexOption.IGNORE_CASE)

private const val ParsedContentCacheLimit = 512
private val parsedContentCache = LinkedHashMap<String, ParsedWeiboContent>(128)

private fun parseWeiboContent(html: String): ParsedWeiboContent {
    if (html.isBlank()) return ParsedWeiboContent("", emptyList())
    parsedContentCache[html]?.let { return it }
    val parsed = if (!html.contains('<') && !html.contains('&')) {
        val cleaned = if (html.indexOf('\uFFFC') >= 0 || html.indexOf('\u200B') >= 0 || html.indexOf('\uFEFF') >= 0) {
            html.filter { it != '\uFFFC' && it != '\u200B' && it != '\uFEFF' }
        } else {
            html
        }
        ParsedWeiboContent(cleaned, emptyList())
    } else try {
        var normalized = html
        if (normalized.contains("&amp;#")) {
            while (true) {
                val next = normalized.replace(HtmlNumericEntityDoubleEscapeRegex, "&#$1;")
                if (next == normalized) break
                normalized = next
            }
        }
        if (normalized.contains('<')) {
            normalized = normalized
                .replace(HtmlBrRegex, "\n")
                .replace(HtmlClosePRegex, "\n")
        }

        val plainBuilder = StringBuilder(normalized.length)
        val links = ArrayList<ParsedLink>()
        val anchorStack = ArrayList<Pair<Int, String>>()

        var i = 0
        while (i < normalized.length) {
            if (normalized[i] == '<') {
                val close = normalized.indexOf('>', i + 1)
                if (close > i) {
                    val tag = normalized.substring(i, close + 1)
                    val lower = tag.lowercase()
                    when {
                        lower.startsWith("<a") && (tag.length == 3 || tag[2].isWhitespace()) -> {
                            val m = HtmlAnchorOpenRegex.find(tag)
                            val href = m?.let {
                                it.groupValues[1].ifEmpty { it.groupValues[2].ifEmpty { it.groupValues[3] } }
                            }.orEmpty()
                            anchorStack.add(plainBuilder.length to decodeHtmlEntities(href))
                        }
                        lower.startsWith("</a") -> {
                            if (anchorStack.isNotEmpty()) {
                                val (start, url) = anchorStack.removeAt(anchorStack.lastIndex)
                                val end = plainBuilder.length
                                if (end > start && url.isNotBlank()) {
                                    links.add(ParsedLink(start, end, url, glyphFor(url, plainBuilder.substring(start, end))))
                                }
                            }
                        }
                    }
                    i = close + 1
                    continue
                }
                // 历史记录按固定长度截断时可能正好切在 `<a href=...` / `<img ...` 标签中间，
                // 不处理会导致下方 `indexOf('<', i)` 返回 `i` 陷入主线程死循环。
                val nextCh = normalized.getOrNull(i + 1)
                if (nextCh != null && (nextCh == '/' || nextCh in 'a'..'z' || nextCh in 'A'..'Z')) {
                    break
                }
                plainBuilder.append('<')
                i += 1
                continue
            }
            val nextTag = normalized.indexOf('<', i)
            val endIdx = if (nextTag < 0) normalized.length else nextTag
            val chunk = normalized.substring(i, endIdx)
            val decoded = decodeHtmlEntities(chunk)
            for (c in decoded) {
                if (c != '\uFFFC' && c != '\u200B' && c != '\uFEFF') {
                    plainBuilder.append(c)
                }
            }
            i = if (endIdx > i) endIdx else i + 1
        }
        ParsedWeiboContent(plainBuilder.toString(), links.sortedBy { it.start })
    } catch (_: Throwable) {
        ParsedWeiboContent(stripHtml(html).replace("\uFFFC", ""), emptyList())
    }
    if (parsedContentCache.size >= ParsedContentCacheLimit) {
        parsedContentCache.keys.firstOrNull()?.let { parsedContentCache.remove(it) }
    }
    parsedContentCache[html] = parsed
    return parsed
}

private fun linkStyles(color: Color?): TextLinkStyles? = color?.let {
    TextLinkStyles(
        style = SpanStyle(color = it, textDecoration = TextDecoration.None),
        pressedStyle = SpanStyle(
            color = it.copy(alpha = it.alpha * 0.3f),
            textDecoration = TextDecoration.None,
        ),
    )
}

fun parseWeiboHtml(
    html: String,
    onLink: ((String) -> Unit)? = null,
    glyphColor: Color? = null,
): AnnotatedString {
    val builder = AnnotatedString.Builder()
    appendParsedWeibo(
        builder = builder,
        inlineContent = null,
        parsed = parseWeiboContent(html),
        onLink = onLink,
        linkColor = glyphColor,
    )
    return builder.toAnnotatedString()
}

private fun appendParsedWeibo(
    builder: AnnotatedString.Builder,
    inlineContent: MutableMap<String, InlineTextContent>?,
    parsed: ParsedWeiboContent,
    onLink: ((String) -> Unit)?,
    linkColor: Color?,
    inlineIdPrefix: String = "",
) {
    val plain = parsed.plain
    if (plain.isEmpty()) return
    val styles = linkStyles(linkColor)
    var cursor = 0
    var inlineIndex = 0
    parsed.links.forEach { link ->
        // Nested / overlapping anchors: keep the outer one, skip the rest.
        if (link.start < cursor) return@forEach
        if (link.start > cursor) builder.append(plain.substring(cursor, link.start))

        val annotation = if (onLink != null) {
            LinkAnnotation.Url(
                url = link.url,
                styles = styles,
                linkInteractionListener = LinkInteractionListener { onLink(link.url) },
            )
        } else {
            LinkAnnotation.Url(url = link.url, styles = styles)
        }

        val spec = link.glyph?.let { glyphSpec(it) }
        if (spec != null) {
            // 图标作为独立 inline content 放在链接文本前，icon 自己接点击、文本接 addLink，
            // 避免把占位符和文字塞进同一段 addLink 导致占位符挤偏命中范围。
            if (inlineContent != null) {
                val id = "${inlineIdPrefix}${spec.tag}_${inlineIndex++}"
                builder.appendInlineContent(id, spec.alt)
                inlineContent[id] = linkPrefixInlineContent(
                    icon = spec.icon,
                    url = link.url,
                    linkColor = linkColor,
                    yOffset = spec.yOffset,
                    onLink = onLink,
                )
            } else {
                val glyphStart = builder.length
                builder.append(spec.alt)
                if (linkColor != null) {
                    builder.addStyle(SpanStyle(color = linkColor), glyphStart, builder.length)
                }
            }
            val textStart = builder.length
            builder.append(plain.substring(link.start, link.end))
            builder.addLink(annotation, textStart, builder.length)
        } else {
            val start = builder.length
            builder.append(plain.substring(link.start, link.end))
            builder.addLink(annotation, start, builder.length)
        }
        cursor = link.end
    }
    if (cursor < plain.length) builder.append(plain.substring(cursor))
}

private fun linkPrefixInlineContent(
    icon: ImageVector,
    url: String,
    linkColor: Color?,
    yOffset: Dp,
    onLink: ((String) -> Unit)?,
): InlineTextContent = InlineTextContent(
    Placeholder(1.18.em, 1.05.em, PlaceholderVerticalAlign.TextCenter),
) {
    val tint = linkColor ?: COUITheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxSize()
            .offset(y = yOffset)
            .padding(end = 1.5.dp)
            .let { mod ->
                if (onLink != null) {
                    mod.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onLink(url) },
                    )
                } else {
                    mod
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * 微博富文本：链接可点、超话与视频带图标、`<img>` 表情内联成图片。
 *
 * 表情按 1.0em 内联，不会撑高行盒；同一段 html 的解析结果会记住，列表滚动不会反复重建。
 * 开启「长按链接复制」时，长按链接文字会直接复制链接地址；点击链接仍按原来的路由打开。
 */
@Composable
fun WeiboText(
    html: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
    lineHeight: TextUnit = 21.sp,
    maxLines: Int = Int.MAX_VALUE,
    color: Color = COUITheme.colorScheme.onSurface,
    linkColor: Color = COUITheme.colorScheme.primary,
    selectable: Boolean = true,
    /** 折叠版正文的尾部入口文案，例如「展开全文」；为 null 时不追加。 */
    expandLabel: String? = null,
    onExpand: (() -> Unit)? = null,
) {
    val linkHandler = LocalLinkHandler.current
    // 长按复制后，链接自身的点按检测仍可能在抬手时触发一次，用短时窗口吞掉那一下；
    // 同时对短时间内的同一链接连续触发做防重，确保内置命中与容错命中永不双触发。
    val linkCopyGuard = remember { LinkCopyTapGuard() }
    val linkTapDedupGuard = remember { LinkTapDedupGuard() }
    val currentLinkHandler = rememberUpdatedState(linkHandler)
    val guardedLinkHandler = remember(linkCopyGuard, linkTapDedupGuard) {
        { url: String ->
            if (!linkCopyGuard.shouldIgnore(url) && !linkTapDedupGuard.shouldIgnore(url)) {
                currentLinkHandler.value(url)
            }
        }
    }
    // 表情表加载完后，正文里的 [表情] 要重新拆一遍，否则会一直停在方括号文字上。
    val emojiVersion = WeiboEmojiBitmaps.version
    var inlineAspectRatios by remember(html) { mutableStateOf<Map<String, Float>>(emptyMap()) }
    val (text, inline) = remember(html, guardedLinkHandler, linkColor, emojiVersion, inlineAspectRatios) {
        buildWeiboAnnotated(
            html = html,
            onLink = guardedLinkHandler,
            linkColor = linkColor,
            inlineAspectRatios = inlineAspectRatios,
            onImageAspectRatio = { url, measured ->
                val current = inlineAspectRatios[url]
                if (current == null || abs(current - measured) > 0.05f) {
                    inlineAspectRatios = inlineAspectRatios + (url to measured)
                }
            },
        )
    }
    val expandAction by rememberUpdatedState(onExpand)
    val guardedExpandAction = remember(linkTapDedupGuard) {
        {
            if (!linkTapDedupGuard.shouldIgnore("clickable:fold_expand")) {
                expandAction?.invoke()
            }
        }
    }
    val display = if (expandLabel != null && onExpand != null) {
        remember(text, expandLabel, linkColor, guardedExpandAction) {
            buildAnnotatedString {
                append(text)
                append("…")
                val start = length
                append(expandLabel)
                addLink(
                    LinkAnnotation.Clickable(
                        tag = "fold_expand",
                        styles = linkStyles(linkColor),
                        linkInteractionListener = LinkInteractionListener { guardedExpandAction() },
                    ),
                    start,
                    length,
                )
            }
        }
    } else {
        text
    }
    val hasLinks = remember(display) { display.hasLinkAnnotations(0, display.length) }
    val layoutHolder = remember { WeiboTextLayoutHolder() }
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val cardLongPressGuard = LocalStatusCardLongPressGuard.current
    val longPressHSlopPx = with(density) { LinkLongPressHorizontalSlop.toPx() }
    val longPressVSlopPx = with(density) { LinkLongPressVerticalSlop.toPx() }
    val tapHSlopPx = with(density) { LinkTapHorizontalSlop.toPx() }
    val tapVSlopPx = with(density) { LinkTapVerticalSlop.toPx() }
    val linkLongPressCopyEnabled = App.settings.linkLongPressCopy && hasLinks
    val longPressCopyModifier = if (linkLongPressCopyEnabled) {
        Modifier.pointerInput(
            longPressHSlopPx,
            longPressVSlopPx,
            cardLongPressGuard,
        ) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val layout = layoutHolder.value ?: return@awaitEachGesture
                // 仅当手指真实落在链接字符包围盒内（含极小边界容错）才接管长按，
                // 避免行尾空白钳位，同时屏蔽外层卡片长按防止双触发。
                val link = layout.linkUrlAt(down.position, longPressHSlopPx, longPressVSlopPx) ?: return@awaitEachGesture
                cardLongPressGuard?.activeLinkPress = true
                try {
                    var lastChange = down
                    val movedOrLifted = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        var early = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                early = true
                                break
                            }
                            lastChange = change
                            if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                early = true
                                break
                            }
                        }
                        early
                    } ?: false
                    if (movedOrLifted) return@awaitEachGesture

                    val rawUrl = link.url
                    val copyUrl = resolveWeiboLink(rawUrl) ?: rawUrl
                    if (copyUrl.isBlank()) return@awaitEachGesture
                    lastChange.consume()
                    linkCopyGuard.suppress(rawUrl)
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    copyToClipboard(copyUrl, "url")
                    App.toast("链接已复制")
                    // 吞掉本次手势剩余的事件，避免长按复制后同时进入文本选择或再触发链接点击。
                    while (true) {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                        if (event.changes.none { it.pressed }) break
                    }
                } finally {
                    cardLongPressGuard?.activeLinkPress = false
                }
            }
        }
    } else {
        Modifier
    }
    // 容错单击链接：BasicText 内置 LinkAnnotation 只命中精确字形像素盒，在 13sp 转发正文里点偏 1~2dp
    // 就会冒泡给外层 RetweetBlock 跳去原微博。这里在 Main 阶段承接未被内置链接消费的短按，
    // 按最近字符盒容错命中话题 / 人名 / 链接，既不双触发也不阻断列表滑动与正文空白区跳转。
    val forgivingLinkTapModifier = if (hasLinks) {
        Modifier.pointerInput(tapHSlopPx, tapVSlopPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (down.isConsumed) return@awaitEachGesture
                var moved = false
                var upChange = down
                var lifted = false
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Main)
                    if (event.changes.size > 1) {
                        moved = true
                    }
                    val change = event.changes.firstOrNull { it.id == down.id }
                    if (change == null) break
                    if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                        moved = true
                    }
                    if (!change.pressed) {
                        upChange = change
                        lifted = true
                        break
                    }
                }
                if (
                    !shouldTriggerForgivingLinkTap(
                        downConsumed = down.isConsumed,
                        lifted = lifted,
                        moved = moved,
                        upConsumed = upChange.isConsumed,
                        pressDurationMs = upChange.uptimeMillis - down.uptimeMillis,
                        longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis,
                    )
                ) {
                    return@awaitEachGesture
                }
                val layout = layoutHolder.value ?: return@awaitEachGesture
                val nearLink = layout.findLinkNear(upChange.position, tapHSlopPx, tapVSlopPx) ?: return@awaitEachGesture
                upChange.consume()
                when (nearLink) {
                    is LinkAnnotation.Url -> guardedLinkHandler(nearLink.url)
                    is LinkAnnotation.Clickable -> {
                        val listener = nearLink.linkInteractionListener
                        if (nearLink.tag == "fold_expand") {
                            listener?.onClick(nearLink)
                        } else if (!linkTapDedupGuard.shouldIgnore("clickable:${nearLink.tag}")) {
                            listener?.onClick(nearLink)
                        }
                    }
                }
            }
        }
    } else {
        Modifier
    }
    val body: @Composable () -> Unit = {
        Text(
            text = display,
            modifier = modifier
                .then(longPressCopyModifier)
                .then(forgivingLinkTapModifier),
            color = color,
            fontSize = fontSize,
            fontWeight = FontWeight.Normal,
            lineHeight = lineHeight,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            inlineContent = inline,
            onTextLayout = { layoutHolder.value = it },
        )
    }
    if (selectable) SelectionContainer { body() } else body()
}

/** 协调正文链接长按、嵌套转发块长按与外层微博卡片长按：链接按住时屏蔽卡片长按，同一手势只触发一次。 */
internal class StatusCardLongPressGuard(
    private val clock: () -> Long = ::currentTimeMillis,
) {
    var activeLinkPress: Boolean = false
    private var lastCardLongPressAt: Long = Long.MIN_VALUE

    fun tryConsumeCardLongPress(): Boolean {
        if (activeLinkPress) return false
        val now = clock()
        if (lastCardLongPressAt != Long.MIN_VALUE && now - lastCardLongPressAt in 0L..CardLongPressDedupWindowMs) {
            return false
        }
        lastCardLongPressAt = now
        return true
    }
}

private const val CardLongPressDedupWindowMs = 350L

internal val LocalStatusCardLongPressGuard = staticCompositionLocalOf<StatusCardLongPressGuard?> { null }

private class WeiboTextLayoutHolder {
    var value: TextLayoutResult? = null
}

/** 长按复制链接后，链接自身的点击检测可能还会在抬手时触发，这里用 700ms 窗口吞掉同一条链接的那次点击。 */
private class LinkCopyTapGuard {
    private var rawUrl: String? = null
    private var suppressedAt: Long = 0L

    fun suppress(url: String) {
        rawUrl = url
        suppressedAt = currentTimeMillis()
    }

    fun shouldIgnore(url: String): Boolean {
        if (rawUrl != url) return false
        rawUrl = null
        return currentTimeMillis() - suppressedAt <= LinkCopyTapGuardWindowMs
    }
}

/** 短时间内同一链接的二次触发防重窗口，兜底跨平台手势事件分发差异。 */
internal class LinkTapDedupGuard(
    private val clock: () -> Long = ::currentTimeMillis,
) {
    private var lastUrl: String? = null
    private var lastAt: Long = 0L

    fun shouldIgnore(url: String): Boolean {
        val now = clock()
        if (lastUrl == url && now - lastAt in 0L..LinkTapDedupWindowMs) {
            return true
        }
        lastUrl = url
        lastAt = now
        return false
    }
}

private const val LinkCopyTapGuardWindowMs = 700L
private const val LinkTapDedupWindowMs = 250L
private val LinkLongPressHorizontalSlop = 4.dp
private val LinkLongPressVerticalSlop = 3.dp
private val LinkTapHorizontalSlop = 8.dp
private val LinkTapVerticalSlop = 6.dp

internal data class LinkRectCandidate<T>(
    val value: T,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/** 判断本次容错短按是否允许触发链接：拦截惯性滚动刹停（down 已消费）、拖拽、长按与已被消费的抬手。 */
internal fun shouldTriggerForgivingLinkTap(
    downConsumed: Boolean,
    lifted: Boolean,
    moved: Boolean,
    upConsumed: Boolean,
    pressDurationMs: Long,
    longPressTimeoutMs: Long,
): Boolean {
    if (downConsumed || !lifted || moved || upConsumed) return false
    return pressDurationMs in 0L until longPressTimeoutMs
}

/** 聚合字符包围盒的水平范围，自动忽略 Emoji 低代理项 / 零宽字符产生的空盒与非有限坐标。 */
internal fun <T> buildLinkRectCandidate(
    value: T,
    top: Float,
    bottom: Float,
    horizontalBoxes: List<Pair<Float, Float>>,
): LinkRectCandidate<T>? {
    if (!top.isFinite() || !bottom.isFinite() || bottom < top) return null
    var minLeft = Float.POSITIVE_INFINITY
    var maxRight = Float.NEGATIVE_INFINITY
    for ((left, right) in horizontalBoxes) {
        if (!left.isFinite() || !right.isFinite() || right <= left) continue
        if (left < minLeft) minLeft = left
        if (right > maxRight) maxRight = right
    }
    if (!minLeft.isFinite() || !maxRight.isFinite() || maxRight <= minLeft) return null
    return LinkRectCandidate(value, minLeft, top, maxRight, bottom)
}

/** 在给定的容错半径内挑选距离触点最近的链接矩形；严格命中的候选直接优先返回。 */
internal fun <T> pickNearestLinkRect(
    x: Float,
    y: Float,
    candidates: List<LinkRectCandidate<T>>,
    horizontalSlopPx: Float,
    verticalSlopPx: Float,
): T? {
    if (candidates.isEmpty()) return null
    val safeHSlop = horizontalSlopPx.coerceAtLeast(0f)
    val safeVSlop = verticalSlopPx.coerceAtLeast(0f)
    var bestValue: T? = null
    var bestScore = Float.POSITIVE_INFINITY
    for (candidate in candidates) {
        val dx = when {
            x < candidate.left -> candidate.left - x
            x > candidate.right -> x - candidate.right
            else -> 0f
        }
        val dy = when {
            y < candidate.top -> candidate.top - y
            y > candidate.bottom -> y - candidate.bottom
            else -> 0f
        }
        if (dx == 0f && dy == 0f) return candidate.value
        if (dx <= safeHSlop && dy <= safeVSlop) {
            val nx = if (safeHSlop > 0f) dx / safeHSlop else 0f
            val ny = if (safeVSlop > 0f) dy / safeVSlop else 0f
            val score = nx * nx + ny * ny
            if (score < bestScore) {
                bestScore = score
                bestValue = candidate.value
            }
        }
    }
    return bestValue
}

/** 找到指定字符位置上的链接；位置落在链接范围外时返回 null。 */
internal fun linkUrlAtIndex(annotated: AnnotatedString, index: Int): LinkAnnotation.Url? {
    if (annotated.isEmpty()) return null
    val safe = index.coerceIn(0, annotated.length - 1)
    return annotated.getLinkAnnotations(safe, safe + 1).firstOrNull()?.item as? LinkAnnotation.Url
}

/** 枚举纵坐标附近各行上所有链接片段的真实渲染包围盒，避免 getOffsetForPosition 将行尾空白钳位到末尾链接。 */
private fun TextLayoutResult.collectLinkRectCandidates(
    y: Float,
    verticalSlopPx: Float,
): List<LinkRectCandidate<LinkAnnotation>> {
    val annotated = layoutInput.text
    if (annotated.isEmpty() || lineCount <= 0) return emptyList()
    val out = ArrayList<LinkRectCandidate<LinkAnnotation>>(4)
    for (line in 0 until lineCount) {
        val lineTop = getLineTop(line)
        val lineBottom = getLineBottom(line)
        val lineHeight = (lineBottom - lineTop).coerceAtLeast(1f)
        val lineVSlop = minOf(verticalSlopPx, lineHeight * 0.42f)
        if (y < lineTop - lineVSlop || y > lineBottom + lineVSlop) continue
        val lineStart = getLineStart(line)
        val lineEnd = getLineEnd(line, visibleEnd = true).coerceAtMost(annotated.length)
        if (lineStart >= lineEnd) continue
        val spans = annotated.getLinkAnnotations(lineStart, lineEnd)
        for (span in spans) {
            val segStart = maxOf(span.start, lineStart)
            val segEnd = minOf(span.end, lineEnd)
            if (segStart >= segEnd) continue
            val horizontalBoxes = ArrayList<Pair<Float, Float>>(segEnd - segStart)
            for (charIdx in segStart until segEnd) {
                val box = getBoundingBox(charIdx)
                horizontalBoxes.add(box.left to box.right)
            }
            buildLinkRectCandidate(span.item, lineTop, lineBottom, horizontalBoxes)?.let(out::add)
        }
    }
    return out
}

/** 找到指定坐标下真实覆盖的 URL 链接，严格遵守行边界与字符包围盒。 */
private fun TextLayoutResult.linkUrlAt(
    position: Offset,
    horizontalSlopPx: Float,
    verticalSlopPx: Float,
): LinkAnnotation.Url? {
    val urlCandidates = collectLinkRectCandidates(position.y, verticalSlopPx)
        .mapNotNull { candidate ->
            val url = candidate.value as? LinkAnnotation.Url ?: return@mapNotNull null
            LinkRectCandidate(url, candidate.left, candidate.top, candidate.right, candidate.bottom)
        }
    return pickNearestLinkRect(position.x, position.y, urlCandidates, horizontalSlopPx, verticalSlopPx)
}

/** 找到单击触点容错范围内的最近链接（包含 URL 链接与展开全文等可点击注解）。 */
private fun TextLayoutResult.findLinkNear(
    position: Offset,
    horizontalSlopPx: Float,
    verticalSlopPx: Float,
): LinkAnnotation? {
    val candidates = collectLinkRectCandidates(position.y, verticalSlopPx)
    return pickNearestLinkRect(position.x, position.y, candidates, horizontalSlopPx, verticalSlopPx)
}

/**
 * 可折叠简介文本：用于超话、话题/热搜、搜索精选卡片与个人主页的较长简介。
 * 受设置中的「长文折叠」（[App.settings.foldLongText]）控制；过长时默认折叠并在尾部附「展开 / 收起」。
 */
@Composable
fun FoldableIntroText(
    text: String,
    modifier: Modifier = Modifier,
    fold: Boolean = App.settings.foldLongText,
    budget: Int = WeiboIntroFoldWidth,
    maxNewlines: Int = WeiboIntroFoldMaxNewlines,
    fontSize: TextUnit = 14.sp,
    lineHeight: TextUnit = 20.sp,
    color: Color = COUITheme.colorScheme.onSurface,
    linkColor: Color = COUITheme.colorScheme.primary,
    textAlign: TextAlign = TextAlign.Unspecified,
) {
    val clean = remember(text) { text.trim() }
    if (clean.isEmpty()) return
    val folded = remember(clean, budget, maxNewlines) {
        foldWeiboText(clean, budget = budget, maxNewlines = maxNewlines)
    }
    val canFold = fold && folded != null && folded != clean
    var expanded by remember(clean) { mutableStateOf(false) }
    val folding = canFold && !expanded
    val display = remember(clean, folded, canFold, folding, linkColor) {
        buildAnnotatedString {
            if (!canFold) {
                append(clean)
            } else if (folding && folded != null) {
                append(folded)
                append("…")
                val start = length
                append("展开")
                addLink(
                    LinkAnnotation.Clickable(
                        tag = "intro_expand",
                        styles = linkStyles(linkColor),
                        linkInteractionListener = LinkInteractionListener { expanded = true },
                    ),
                    start,
                    length,
                )
            } else {
                append(clean)
                append(" ")
                val start = length
                append("收起")
                addLink(
                    LinkAnnotation.Clickable(
                        tag = "intro_collapse",
                        styles = linkStyles(linkColor),
                        linkInteractionListener = LinkInteractionListener { expanded = false },
                    ),
                    start,
                    length,
                )
            }
        }
    }
    Text(
        text = display,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight,
        textAlign = textAlign,
    )
}

private const val AiAssistantAspectRatio = 123f / 42f

internal data class InlineMediaSegment(
    val url: String?,
    val text: String,
    val isBadgeIcon: Boolean = false,
    val defaultAspectRatio: Float = 1.0f,
)

private fun inlineMediaTextContent(
    url: String,
    label: String,
    heightEm: Float,
    isBadgeIcon: Boolean,
    aspectRatio: Float,
    onImageAspectRatio: ((String, Float) -> Unit)? = null,
): InlineTextContent {
    val safeRatio = if (isBadgeIcon) aspectRatio.coerceIn(0.8f, 5.0f) else 1.0f
    return InlineTextContent(
        Placeholder((heightEm * safeRatio).em, heightEm.em, PlaceholderVerticalAlign.Center),
    ) {
        if (isBadgeIcon) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 1.5.dp),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = url,
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    onSuccess = { state ->
                        val s = state.painter.intrinsicSize
                        if (s.width > 0f && s.height > 0f) {
                            val measured = (s.width / s.height).coerceIn(0.8f, 5.0f)
                            if (abs(safeRatio - measured) > 0.05f) {
                                onImageAspectRatio?.invoke(url, measured)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            AsyncImage(
                model = url,
                contentDescription = label,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * 把微博 HTML 变成一段带内联内容的文本。
 *
 * 链接、超话、视频图标走 [appendParsedWeibo]；`<img>` 表情按 1.0em 内联成图片，
 * `<image>` / 评论内联徽标（如 AI 小助理）按纵横比等高内联展示，避免撑高行盒或被误提为大图附件。
 */
private fun buildWeiboAnnotated(
    html: String,
    onLink: (String) -> Unit,
    linkColor: Color,
    inlineAspectRatios: Map<String, Float> = emptyMap(),
    onImageAspectRatio: ((String, Float) -> Unit)? = null,
): Pair<AnnotatedString, Map<String, InlineTextContent>> {
    val inlineContent = LinkedHashMap<String, InlineTextContent>()
    val builder = AnnotatedString.Builder()
    splitInlineMedia(html, WeiboEmojiBitmaps::urlOf).forEachIndexed { index, segment ->
        val url = segment.url
        if (url == null) {
            appendParsedWeibo(
                builder = builder,
                inlineContent = inlineContent,
                parsed = parseWeiboContent(segment.text),
                onLink = onLink,
                linkColor = linkColor,
                inlineIdPrefix = "seg_${index}_",
            )
        } else {
            val id = "emoji_$index"
            builder.appendInlineContent(id, segment.text)
            inlineContent[id] = inlineMediaTextContent(
                url = url,
                label = segment.text,
                heightEm = if (segment.isBadgeIcon) 1.05f else 1.0f,
                isBadgeIcon = segment.isBadgeIcon,
                aspectRatio = inlineAspectRatios[url] ?: segment.defaultAspectRatio,
                onImageAspectRatio = onImageAspectRatio,
            )
        }
    }
    return builder.toAnnotatedString() to inlineContent
}

private val ImgTag = Regex("<(img|image)\\b[^>]*>", RegexOption.IGNORE_CASE)
private val ImgAttr = Regex("([A-Za-z-]+)\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')")

/**
 * 把正文切成「文本 / 表情与内联图标」片段。
 *
 * - `<img alt="[可爱]" src="...">`：常规表情图（保持要求 `alt` 非空，以免拆断 `<a>` 内的 `<span class="url-icon"><img></span>`）。
 * - `<image src="..." class="cmt-ai-assistant-icon" />` 或显式评论徽标类（非 `url-icon`）：即使没有 `alt` 也识别为行内图标。
 */
internal fun splitInlineMedia(html: String, urlOf: (String) -> String?): List<InlineMediaSegment> {
    if (!html.contains('<') && !html.contains('[')) {
        return listOf(InlineMediaSegment(url = null, text = html))
    }
    val out = ArrayList<InlineMediaSegment>()
    var cursor = 0
    if (html.contains('<')) {
        ImgTag.findAll(html).forEach { match ->
            val tagName = match.groupValues[1].lowercase()
            val attrs = ImgAttr.findAll(match.value).associate {
                it.groupValues[1].lowercase() to (it.groupValues[2].ifEmpty { it.groupValues[3] })
            }
            val alt = attrs["alt"].orEmpty()
            val src = attrs["src"].orEmpty()
            val cls = attrs["class"].orEmpty()
            if (src.isBlank()) return@forEach
            val isExplicitBadgeClass =
                cls.contains("assistant", ignoreCase = true) || cls.contains("cmt-", ignoreCase = true)
            val isBadgeIcon = tagName == "image" || isExplicitBadgeClass
            if (tagName == "img" && alt.isBlank() && !isExplicitBadgeClass) return@forEach
            if (match.range.first > cursor) appendPlain(out, html.substring(cursor, match.range.first), urlOf)
            val normalizedSrc = normalizeImageUrl(src)
            val isAiAssistant =
                cls.contains("assistant", ignoreCase = true) || normalizedSrc.contains("zhuli", ignoreCase = true)
            val resolvedAlt = alt.ifBlank { if (isAiAssistant) "[AI小助理]" else "[图标]" }
            val defaultRatio = when {
                isAiAssistant -> AiAssistantAspectRatio
                isBadgeIcon -> 2.6f
                else -> 1.0f
            }
            out.add(
                InlineMediaSegment(
                    url = normalizedSrc,
                    text = resolvedAlt,
                    isBadgeIcon = isBadgeIcon,
                    defaultAspectRatio = defaultRatio,
                ),
            )
            cursor = match.range.last + 1
        }
    }
    if (cursor < html.length) appendPlain(out, html.substring(cursor), urlOf)
    return out
}

internal fun splitEmoji(html: String, urlOf: (String) -> String?): List<Pair<String?, String>> =
    splitInlineMedia(html, urlOf).map { it.url to it.text }

private val EmojiPhrase = Regex("\\[[^\\[\\]\\n]{1,12}\\]")

/**
 * 纯文字里出现的 `[表情]` 也拆成图。
 *
 * 走 H5 通道时正文里的表情本来就是 `<img>`；换成客户端通道以后同一个表情只剩 `[笑而不语]`
 * 这样的文字，正文就成了一串方括号。这里按表情表把认得的换成图，不认识的照旧当文字留着。
 */
private fun appendPlain(
    out: MutableList<InlineMediaSegment>,
    text: String,
    urlOf: (String) -> String?,
) {
    var cursor = 0
    EmojiPhrase.findAll(text).forEach { match ->
        val url = urlOf(match.value) ?: return@forEach
        if (match.range.first > cursor) out.add(InlineMediaSegment(url = null, text = text.substring(cursor, match.range.first)))
        out.add(InlineMediaSegment(url = url, text = match.value))
        cursor = match.range.last + 1
    }
    if (cursor < text.length) out.add(InlineMediaSegment(url = null, text = text.substring(cursor)))
}

/** 微博图床允许 https；省略协议和 http 的地址统一补成 https，免得被明文策略挡掉。 */
private fun normalizeImageUrl(url: String): String = when {
    url.startsWith("//") -> "https:$url"
    url.startsWith("http://") -> "https://" + url.removePrefix("http://")
    else -> url
}

/**
 * 带表情的微博富文本。现在 [WeiboText] 自己也渲染表情，这个重载只是保留原来的调用点与默认行高，
 * 并允许单独指定链接色和是否可选中。
 *
 * @param linkColor 超话图标 / 视频三角这些链接文字与前缀的色值，默认主题主色。
 * @param selectable 是否包一层 [SelectionContainer]。放在可左滑、可点进详情的列表行里时关掉，
 *   免得长按选中和行手势互相抢。
 */
@Composable
fun WeiboRichText(
    html: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 15.sp,
    lineHeight: TextUnit = 22.sp,
    maxLines: Int = Int.MAX_VALUE,
    color: Color = COUITheme.colorScheme.onSurface,
    linkColor: Color = COUITheme.colorScheme.primary,
    selectable: Boolean = true,
) {
    WeiboText(
        html = html,
        modifier = modifier,
        fontSize = fontSize,
        lineHeight = lineHeight,
        maxLines = maxLines,
        color = color,
        linkColor = linkColor,
        selectable = selectable,
    )
}

private val ShareParagraphBreakRegex = Regex("(?i)</p>\\s*<p[^>]*>")
private val ShareParagraphTagRegex = Regex("(?i)</?p[^>]*>")
private val SharePlainHighlightRegex = Regex(
    """https?://[^\s<>'"\u4E00-\u9FA5]+|#[^#\n]{1,40}#|@[\w\u4E00-\u9FA5\-_·]{1,30}""",
)

/**
 * 构建用于图文分享海报的富文本与内联内容表：
 * - 完整渲染微博表情包（`<img alt="[...]" src="...">` 与客户端 `[表情]` 短码）；
 * - 完整渲染 HTML `<a>` 超链接（含超话/视频/图片/正文前缀图标）并统一着 [linkColor]；
 * - 对非 `<a>` 包裹的裸链接（`http(s)://...`）、`#话题#` 与 `@提及` 同样补充 [linkColor] 高亮。
 */
internal fun buildShareWeiboAnnotated(
    html: String,
    linkColor: Color,
    prefixAuthor: String? = null,
    emojiUrlOf: (String) -> String? = WeiboEmojiBitmaps::urlOf,
): Pair<AnnotatedString, Map<String, InlineTextContent>> {
    val inlineContent = LinkedHashMap<String, InlineTextContent>()
    val builder = AnnotatedString.Builder()
    val linkSpanStyle = SpanStyle(color = linkColor, fontWeight = FontWeight.Medium)

    val trimmedAuthor = prefixAuthor?.trim().orEmpty()
    if (trimmedAuthor.isNotEmpty()) {
        val start = builder.length
        builder.append("@")
        builder.append(trimmedAuthor)
        builder.addStyle(linkSpanStyle, start, builder.length)
        if (html.isNotBlank()) builder.append("：")
    }

    val normalizedHtml = html
        .replace(ShareParagraphBreakRegex, "<br/><br/>")
        .replace(ShareParagraphTagRegex, "")
        .trim()

    fun appendPlainWithTokens(chunk: String) {
        if (chunk.isEmpty()) return
        val baseOffset = builder.length
        builder.append(chunk)
        SharePlainHighlightRegex.findAll(chunk).forEach { match ->
            builder.addStyle(
                style = linkSpanStyle,
                start = baseOffset + match.range.first,
                end = baseOffset + match.range.last + 1,
            )
        }
    }

    splitInlineMedia(normalizedHtml, emojiUrlOf).forEachIndexed { index, segment ->
        val url = segment.url
        if (url == null) {
            val parsed = parseWeiboContent(segment.text)
            val plain = parsed.plain
            var cursor = 0
            var inlineIndex = 0
            parsed.links.forEach { link ->
                if (link.start < cursor) return@forEach
                if (link.start > cursor) {
                    appendPlainWithTokens(plain.substring(cursor, link.start))
                }
                val spec = link.glyph?.let { glyphSpec(it) }
                if (spec != null) {
                    val id = "share_seg_${index}_${spec.tag}_${inlineIndex++}"
                    builder.appendInlineContent(id, spec.alt)
                    inlineContent[id] = linkPrefixInlineContent(
                        icon = spec.icon,
                        url = link.url,
                        linkColor = linkColor,
                        yOffset = spec.yOffset,
                        onLink = null,
                    )
                }
                val textStart = builder.length
                builder.append(plain.substring(link.start, link.end))
                builder.addStyle(linkSpanStyle, textStart, builder.length)
                cursor = link.end
            }
            if (cursor < plain.length) {
                appendPlainWithTokens(plain.substring(cursor))
            }
        } else {
            val id = "share_emoji_$index"
            builder.appendInlineContent(id, segment.text)
            inlineContent[id] = inlineMediaTextContent(
                url = url,
                label = segment.text,
                heightEm = 1.05f,
                isBadgeIcon = segment.isBadgeIcon,
                aspectRatio = segment.defaultAspectRatio,
            )
        }
    }
    return builder.toAnnotatedString() to inlineContent
}

/** 图文分享海报专用富文本：保留表情包内联图片、全部超链接配色与字体族设置，不可点击且不可选区。 */
@Composable
internal fun ShareWeiboText(
    html: String,
    color: Color,
    linkColor: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily = FontFamily.Default,
    prefixAuthor: String? = null,
) {
    val emojiVersion = WeiboEmojiBitmaps.version
    val (annotated, inline) = remember(html, linkColor, prefixAuthor, emojiVersion) {
        buildShareWeiboAnnotated(
            html = html,
            linkColor = linkColor,
            prefixAuthor = prefixAuthor,
        )
    }
    if (annotated.text.isBlank() && inline.isEmpty()) return
    Text(
        text = annotated,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight,
        fontFamily = fontFamily,
        fontWeight = FontWeight.Normal,
        inlineContent = inline,
    )
}
