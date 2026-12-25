package com.cobo.app.screen

import com.cobo.app.data.ChatMessage
import com.cobo.app.data.ChatQuoteSource
import com.cobo.app.data.DefaultChatUnreadPromptThreshold
import com.cobo.app.data.chatPlainText
import com.cobo.app.platform.KeyValueStore

internal const val ChatQuoteDivider = "- - - - - - - - - - - - - - -"
private const val ChatQuoteSnippetMax = 40

internal data class ChatQuote(
    val name: String,
    val snippet: String,
    val reply: String,
    val id: String = "",
    val source: ChatQuoteSource? = null,
)

private val QuoteInvisibleCharsRegex = Regex("[\u200B\u200C\u200D\uFEFF]")
private val QuoteWhitespaceRegex = Regex("""[\s\u3000]+""")
private val QuoteTrailingEllipsisRegex = Regex("""(?:…+|\.{3,}|⋯+|···+)\s*$""")
private val QuoteTrailingBrokenCharRegex = Regex("""[\uFFFD\uD800-\uDBFF]+$""")
private val QuoteDividerLineRegex = Regex("""^[ \t]*(?:(?:-[ \t]*){3,}|[—–─━_=]{3,})[ \t]*$""")
private val StrongQuoteDividerLineRegex = Regex("""^[ \t]*(?:(?:-[ \t]+){3,}-?|-{8,}|[—–─━]{4,})[ \t]*$""")
private val BracketedQuoteWithAuthorRegex = Regex("""^[「『]\s*(?:回复\s*)?@?([^：\n:]{1,64}?)([:：])\s*([\s\S]*?)\s*[」』]$""")
private val BracketedAuthorThenSnippetRegex = Regex("""^[「『]\s*(?:回复\s*)?@?([^」』\n]{1,64}?)\s*[」』]\s*[:：]\s*([\s\S]+)$""")
private val BracketedPlainQuoteRegex = Regex("""^[「『]\s*([\s\S]+?)\s*[」』]$""")
private val UnbracketedAuthorQuoteRegex = Regex("""^(?:回复\s*)?@([^\n：:]{1,40})[:：]\s*([\s\S]+)$""")
private val QuoteHttpUrlRegex = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
private val ImageQuoteLabels = setOf("图片", "分享图片", "图片消息", "动画表情")
private val VideoQuoteLabels = setOf("视频", "分享视频", "视频消息")
private val LinkQuoteLabels = setOf("链接", "微博", "分享微博", "网页链接", "分享了一条微博")

private fun normalizeQuoteToken(raw: String): String = normalizeQuoteSource(raw)
    .trim('[', ']', '「', '」', '『', '』', '【', '】', ' ')
    .trim()

private fun containsHttpUrl(text: String): Boolean = QuoteHttpUrlRegex.containsMatchIn(text)

private fun truncateQuoteSnippet(text: String, maxChars: Int = ChatQuoteSnippetMax): String {
    if (text.length <= maxChars) return text
    var end = maxChars
    if (end > 0 && end < text.length && text[end - 1].isHighSurrogate() && text[end].isLowSurrogate()) {
        end -= 1
    }
    return text.substring(0, end).trimEnd() + "…"
}

internal fun chatQuoteSnippet(message: ChatMessage): String {
    if (message.isImage || message.collectionPid.isNotBlank()) return "[图片]"
    if (message.isVideo) return "[视频]"
    val plain = parseChatQuote(chatPlainText(message.text))?.reply ?: chatPlainText(message.text)
    val trimmedPlain = plain.trim()
    if (message.linkCards.isNotEmpty() &&
        (trimmedPlain.isEmpty() ||
            trimmedPlain == message.linkCards[0].sourceText ||
            QuoteHttpUrlRegex.matches(trimmedPlain))
    ) {
        val card = message.linkCards[0]
        val cardLabel = card.title.ifBlank { card.summary }.ifBlank {
            if (card.url.contains("weibo.", ignoreCase = true)) "[微博]" else "[链接]"
        }
        val flatCard = cardLabel.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ').replace("」", "\"").trim()
        return truncateQuoteSnippet(flatCard)
    }
    val flat = trimmedPlain.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ').replace("」", "\"").trim()
    return truncateQuoteSnippet(flat)
}

internal fun buildChatQuoteText(name: String, snippet: String, reply: String): String {
    val cleanName = name.replace("：", ":").trim().removePrefix("@").take(40)
    return if (cleanName.isNotEmpty()) {
        "「@$cleanName：$snippet」\n$ChatQuoteDivider\n$reply"
    } else {
        "「$snippet」\n$ChatQuoteDivider\n$reply"
    }
}

private fun normalizeQuoteSource(plain: String): String = plain
    .replace("\r\n", "\n")
    .replace('\r', '\n')
    .replace('\u00A0', ' ')
    .replace(QuoteInvisibleCharsRegex, "")
    .trim()

internal fun parseChatQuote(plain: String): ChatQuote? {
    val normalized = normalizeQuoteSource(plain)
    if (normalized.isEmpty()) return null
    val lines = normalized.split('\n')
    val dividerIdx = lines.indexOfFirst { QuoteDividerLineRegex.matches(it) }
    if (dividerIdx <= 0 || dividerIdx >= lines.lastIndex) return null

    val dividerLine = lines[dividerIdx]
    val header = lines.subList(0, dividerIdx).joinToString("\n").trim()
    val reply = lines.subList(dividerIdx + 1, lines.size).joinToString("\n").trim()
    if (header.isEmpty() || reply.isEmpty()) return null

    BracketedQuoteWithAuthorRegex.matchEntire(header)?.let { m ->
        val name = m.groupValues[1].trim().removePrefix("@").trim()
        val sep = m.groupValues[2]
        val snippet = m.groupValues[3].replace('\n', ' ').trim()
        val innerHeader = header.substring(1).trimStart()
        val hasExplicitAuthor = innerHeader.startsWith("@") || innerHeader.startsWith("回复")
        val looksLikeUrlOrTime = !hasExplicitAuthor && sep == ":" && (
            name.equals("http", ignoreCase = true) ||
                name.equals("https", ignoreCase = true) ||
                (name.isNotEmpty() && name.all { it.isDigit() } && snippet.firstOrNull()?.isDigit() == true)
            )
        if (!looksLikeUrlOrTime && (snippet.isNotEmpty() || name.isNotEmpty())) {
            return ChatQuote(
                name = name,
                snippet = snippet.ifBlank { "原消息" },
                reply = reply,
            )
        }
    }

    BracketedAuthorThenSnippetRegex.matchEntire(header)?.let { m ->
        return ChatQuote(
            name = m.groupValues[1].trim().removePrefix("@").trim(),
            snippet = m.groupValues[2].replace('\n', ' ').trim(),
            reply = reply,
        )
    }

    BracketedPlainQuoteRegex.matchEntire(header)?.let { m ->
        val inner = m.groupValues[1].replace('\n', ' ').trim()
            .removePrefix("@：").removePrefix("@:").trim()
        if (inner.isNotEmpty()) {
            return ChatQuote(
                name = "",
                snippet = inner,
                reply = reply,
            )
        }
    }

    if (StrongQuoteDividerLineRegex.matches(dividerLine)) {
        UnbracketedAuthorQuoteRegex.matchEntire(header)?.let { m ->
            return ChatQuote(
                name = m.groupValues[1].trim(),
                snippet = m.groupValues[2].replace('\n', ' ').trim(),
                reply = reply,
            )
        }
        return ChatQuote(
            name = "",
            snippet = header.replace('\n', ' ').trim(),
            reply = reply,
        )
    }

    return null
}

internal fun resolveChatQuote(
    message: ChatMessage,
    rawPlainText: String,
    lookupMessageById: ((String) -> ChatMessage?)? = null,
    nameOf: ((ChatMessage) -> String)? = null,
): ChatQuote? {
    if (message.isImage || message.isCenteredNotice) return null
    val parsed = parseChatQuote(rawPlainText)
    if (message.quoteId.isNotBlank() || message.quoteText.isNotBlank() || message.quoteSource != null) {
        val resolvedId = message.quoteId.ifBlank { message.quoteSource?.id.orEmpty() }
        val original = if (resolvedId.isNotBlank()) lookupMessageById?.invoke(resolvedId) else null
        val resolvedName = message.quoteSender
            .ifBlank { message.quoteSource?.sender.orEmpty() }
            .ifBlank { parsed?.name.orEmpty() }
            .ifBlank { if (original != null && nameOf != null) nameOf(original) else "" }
        val rawSnippet = message.quoteText.trim()
        val resolvedSnippet = when {
            rawSnippet.isNotBlank() && rawSnippet != "原消息" -> rawSnippet
            parsed != null && parsed.snippet.isNotBlank() && parsed.snippet != "原消息" -> parsed.snippet
            original != null -> chatQuoteSnippet(original)
            rawSnippet.isNotBlank() -> rawSnippet
            else -> "原消息"
        }
        return ChatQuote(
            name = resolvedName,
            snippet = resolvedSnippet.ifBlank { "原消息" },
            reply = parsed?.reply ?: rawPlainText,
            id = resolvedId,
            source = message.quoteSource,
        )
    }
    return parsed
}

private fun normalizeQuoteMatchText(raw: String): String = normalizeQuoteSource(raw)
    .replace("」", "\"")
    .replace(QuoteWhitespaceRegex, " ")
    .trim()

private fun snippetMatches(candidateSnippet: String, targetSnippet: String): Boolean {
    val c = normalizeQuoteMatchText(candidateSnippet)
    val t = normalizeQuoteMatchText(targetSnippet)
    if (c.isEmpty() || t.isEmpty()) return false
    if (c == t) return true
    val cTruncated = QuoteTrailingEllipsisRegex.containsMatchIn(c)
    val tTruncated = QuoteTrailingEllipsisRegex.containsMatchIn(t)
    val tBase = t.replace(QuoteTrailingEllipsisRegex, "").trim()
    val cBase = c.replace(QuoteTrailingEllipsisRegex, "").trim()
    if (tBase.length >= 2 && (c.startsWith(tBase) || cBase.startsWith(tBase))) return true
    // 长文字引用可能被其他客户端按更长上限（或全文）保留，而本地摘要固定截断到 40 字。
    if (cTruncated && cBase.length >= 10 && tBase.startsWith(cBase)) return true
    if (tTruncated) {
        // 兼容历史截断在代理对中间导致服务端替换为 U+FFFD 或保留孤立高代理的摘要。
        val cleanTBase = tBase.replace(QuoteTrailingBrokenCharRegex, "").trimEnd()
        if (cleanTBase.length >= 8 && (c.startsWith(cleanTBase) || cBase.startsWith(cleanTBase))) return true
    }
    val targetUrl = QuoteHttpUrlRegex.find(t)?.value?.trimEnd(')', '.', ',', ';', '。')
    if (!targetUrl.isNullOrBlank() && c.contains(targetUrl, ignoreCase = true)) return true
    return false
}

private fun candidateMatchesQuote(candidate: ChatMessage, quote: ChatQuote): Boolean {
    val rawSnippet = quote.snippet
    val token = normalizeQuoteToken(rawSnippet)
    if (token in ImageQuoteLabels) {
        return candidate.isImage || candidate.collectionPid.isNotBlank()
    }
    if (token in VideoQuoteLabels) {
        return candidate.isVideo
    }
    if (token in LinkQuoteLabels) {
        return candidate.linkCards.isNotEmpty() || containsHttpUrl(chatPlainText(candidate.text))
    }
    if (snippetMatches(chatQuoteSnippet(candidate), rawSnippet)) return true
    val candidatePlain = chatPlainText(candidate.text)
    if (snippetMatches(candidatePlain, rawSnippet)) return true
    for (card in candidate.linkCards) {
        if (snippetMatches(card.title, rawSnippet) ||
            snippetMatches(card.summary, rawSnippet) ||
            snippetMatches(card.url, rawSnippet) ||
            snippetMatches(card.sourceText, rawSnippet) ||
            (card.title.isNotBlank() && card.summary.isNotBlank() &&
                snippetMatches("${card.title}：${card.summary}", rawSnippet))
        ) {
            return true
        }
    }
    return false
}

internal fun chatQuoteTargetIndex(
    quote: ChatQuote,
    messages: List<ChatMessage>,
    nameOf: (ChatMessage) -> String,
    fromIndex: Int,
): Int {
    if (quote.id.isNotBlank()) {
        // 有明确引用 ID 时只做精确匹配，避免原消息尚未加载时误命中离当前消息最近的同类消息（例如图片）。
        return messages.indexOfFirst { it.id == quote.id }
    }
    val start = fromIndex.coerceIn(0, messages.size)
    for (i in start until messages.size) {
        val candidate = messages[i]
        if (candidate.isCenteredNotice || candidate.pending) continue
        if (candidateMatchesQuote(candidate, quote) &&
            (quote.name.isBlank() || nameOf(candidate) == quote.name)
        ) {
            return i
        }
    }
    for (i in start until messages.size) {
        val candidate = messages[i]
        if (candidate.isCenteredNotice || candidate.pending) continue
        if (candidateMatchesQuote(candidate, quote)) return i
    }
    return -1
}

internal fun mergeChatQuoteDetail(quote: ChatQuote, detailMsg: ChatMessage?): ChatQuote {
    if (detailMsg == null) return quote
    val detailSource = detailMsg.quoteSource
    val exactId = detailMsg.quoteId.ifBlank { detailSource?.id.orEmpty() }
    if (exactId.isBlank() && !(quote.source == null && detailSource != null)) return quote
    return quote.copy(
        id = exactId.ifBlank { quote.id },
        name = quote.name
            .ifBlank { detailMsg.quoteSender }
            .ifBlank { detailSource?.sender.orEmpty() },
        snippet = if (quote.snippet.isBlank() || quote.snippet == "原消息") {
            detailMsg.quoteText.ifBlank { quote.snippet }
        } else {
            quote.snippet
        },
        source = quote.source ?: detailSource,
    )
}

internal fun chatQuoteSearchStartIndex(
    messages: List<ChatMessage>,
    replyMessageId: String,
    fallbackIndex: Int,
): Int {
    if (replyMessageId.isNotBlank()) {
        val replyIndex = messages.indexOfFirst { it.id == replyMessageId }
        if (replyIndex >= 0) return replyIndex + 1
    }
    return fallbackIndex
}

internal fun shouldLoadOlderForQuotePreview(
    targetIndex: Int,
    fetched: ChatMessage?,
    quote: ChatQuote,
): Boolean {
    if (targetIndex >= 0 || fetched != null || quote.id.isBlank()) return false
    val src = quote.source ?: return true
    if (src.isImage || src.isVideo || src.collectionPid.isNotBlank() || src.linkCards.isNotEmpty()) return false
    val srcPlain = chatPlainText(src.text).trim()
    if (srcPlain.isBlank()) return true
    val token = normalizeQuoteToken(srcPlain)
    return src.mediaType == 1 ||
        src.mediaType == 15 ||
        src.mediaType == 4 ||
        src.mediaType == 10 ||
        token in ImageQuoteLabels ||
        token in VideoQuoteLabels
}

internal object ChatReadMarks {
    private val store by lazy { KeyValueStore("chat_read_marks") }

    fun key(uid: String, gid: String): String = if (gid.isNotBlank()) "gid:$gid" else "uid:$uid"

    fun lastRead(uid: String, gid: String): String? = store.getString(key(uid, gid))

    fun markRead(uid: String, gid: String, messageId: String) {
        if (messageId.isBlank() || messageId.startsWith("local-")) return
        store.putString(key(uid, gid), messageId)
    }
}

internal data class ChatUnreadState(
    val count: Int,
    val hasMore: Boolean,
    val boundaryIndex: Int?,
    val boundaryReached: Boolean,
) {
    companion object {
        val Empty = ChatUnreadState(
            count = 0,
            hasMore = false,
            boundaryIndex = null,
            boundaryReached = true,
        )
    }
}

internal fun isCountableUnreadMessage(message: ChatMessage): Boolean =
    !message.isCenteredNotice && !message.pending && !message.failed && !message.id.startsWith("local-")

internal fun resolveChatLastReadId(localLastRead: String?, serverLastRead: String?): String? {
    val local = localLastRead?.trim().orEmpty().ifBlank { null }
    val server = serverLastRead?.trim().orEmpty().ifBlank { null }
    if (local == null) return server
    if (server == null) return local
    val localNum = local.toLongOrNull()
    val serverNum = server.toLongOrNull()
    if (localNum != null && serverNum != null) {
        return if (serverNum > localNum) server else local
    }
    return local
}

internal fun chatUnreadState(
    messages: List<ChatMessage>,
    lastReadId: String?,
    unreadHint: Int,
    reachedEnd: Boolean = false,
): ChatUnreadState {
    if (messages.isEmpty()) {
        return ChatUnreadState(
            count = 0,
            hasMore = false,
            boundaryIndex = null,
            boundaryReached = reachedEnd,
        )
    }
    val safeHint = unreadHint.coerceAtLeast(0)
    if (!lastReadId.isNullOrBlank()) {
        val at = messages.indexOfFirst { it.id == lastReadId }
        if (at >= 0) {
            var count = 0
            var boundaryIndex: Int? = null
            for (i in 0 until at) {
                if (isCountableUnreadMessage(messages[i])) {
                    count++
                    boundaryIndex = i
                }
            }
            return ChatUnreadState(
                count = count,
                hasMore = false,
                boundaryIndex = boundaryIndex,
                boundaryReached = true,
            )
        }
        val mark = lastReadId.toLongOrNull()
        if (mark != null) {
            var newerCount = 0
            var oldestNewerIndex: Int? = null
            var hasOlderOrEqual = false
            for (i in messages.indices) {
                val m = messages[i]
                val idNum = m.id.toLongOrNull() ?: continue
                if (idNum <= mark) {
                    hasOlderOrEqual = true
                } else if (isCountableUnreadMessage(m)) {
                    newerCount++
                    oldestNewerIndex = i
                }
            }
            if (hasOlderOrEqual || reachedEnd) {
                return ChatUnreadState(
                    count = newerCount,
                    hasMore = false,
                    boundaryIndex = oldestNewerIndex,
                    boundaryReached = true,
                )
            }
            val count = maxOf(newerCount, safeHint)
            return ChatUnreadState(
                count = count,
                hasMore = count > 0 && newerCount >= safeHint,
                boundaryIndex = null,
                boundaryReached = false,
            )
        }
    }
    if (safeHint <= 0) return ChatUnreadState.Empty
    var countableSeen = 0
    var lastCountableIndex: Int? = null
    for (i in messages.indices) {
        if (!isCountableUnreadMessage(messages[i])) continue
        countableSeen++
        lastCountableIndex = i
        if (countableSeen == safeHint) {
            return ChatUnreadState(
                count = safeHint,
                hasMore = false,
                boundaryIndex = i,
                boundaryReached = true,
            )
        }
    }
    if (reachedEnd) {
        return ChatUnreadState(
            count = countableSeen,
            hasMore = false,
            boundaryIndex = lastCountableIndex,
            boundaryReached = true,
        )
    }
    return ChatUnreadState(
        count = safeHint,
        hasMore = false,
        boundaryIndex = null,
        boundaryReached = false,
    )
}

internal fun chatNewMessageCount(
    messages: List<ChatMessage>,
    lastReadId: String?,
    unreadHint: Int,
    reachedEnd: Boolean = false,
): Int = chatUnreadState(messages, lastReadId, unreadHint, reachedEnd).count

internal fun chatUnreadTargetIndex(
    messages: List<ChatMessage>,
    state: ChatUnreadState,
    anchorMessageId: String?,
): Int? {
    if (!anchorMessageId.isNullOrBlank()) {
        val anchored = messages.indexOfFirst { it.id == anchorMessageId }
        if (anchored >= 0) return anchored
    }
    return state.boundaryIndex?.takeIf { it in messages.indices }
}

internal fun shouldShowChatJumpNewMessages(
    unreadCount: Int,
    dismissed: Boolean,
    messageCount: Int,
    topVisibleIndex: Int,
    targetIndex: Int?,
    threshold: Int = DefaultChatUnreadPromptThreshold,
): Boolean = shouldShowChatUnreadHint(unreadCount, threshold) &&
    !dismissed &&
    messageCount > 0 &&
    topVisibleIndex >= 0 &&
    (targetIndex == null || topVisibleIndex < targetIndex)

internal fun shouldDismissChatJumpNewMessages(
    unreadCount: Int,
    topVisibleIndex: Int,
    targetIndex: Int?,
): Boolean = unreadCount > 0 && targetIndex != null && topVisibleIndex >= targetIndex

internal fun formatChatJumpNewMessageLabel(count: Int, hasMore: Boolean): String {
    val shown = count.coerceIn(0, 999)
    val plus = hasMore || count > 999
    return "$shown${if (plus) "+" else ""} 条新消息"
}

internal const val ChatScrollToBottomThreshold = 6

internal fun shouldShowChatScrollToBottom(
    firstVisibleItemIndex: Int,
    messageCount: Int,
): Boolean = messageCount > 0 && firstVisibleItemIndex >= ChatScrollToBottomThreshold
