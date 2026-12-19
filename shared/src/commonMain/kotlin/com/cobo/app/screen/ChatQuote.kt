package com.cobo.app.screen

import com.cobo.app.data.ChatMessage
import com.cobo.app.data.chatPlainText
import com.cobo.app.platform.KeyValueStore

internal const val ChatQuoteDivider = "- - - - - - - - - - - - - - -"
private const val ChatQuoteSnippetMax = 40

internal data class ChatQuote(
    val name: String,
    val snippet: String,
    val reply: String,
    val id: String = "",
)

// Compatible with both weibo-im ("「@sender：text」") and Cobo legacy ("「sender：text」") quote formats.
private val ChatQuoteRegex = Regex("""^「@?([^@：\n:]{1,64})[:：]\s?([^\n]*)」\n$ChatQuoteDivider\n([\s\S]*)$""")

internal fun chatQuoteSnippet(message: ChatMessage): String {
    if (message.isImage) return "[图片]"
    if (message.isVideo) return "[视频]"
    val plain = parseChatQuote(chatPlainText(message.text))?.reply ?: chatPlainText(message.text)
    val flat = plain.replace('\n', ' ').replace("」", "\"").trim()
    return if (flat.length > ChatQuoteSnippetMax) flat.take(ChatQuoteSnippetMax) + "…" else flat
}

internal fun buildChatQuoteText(name: String, snippet: String, reply: String): String {
    val cleanName = name.replace("：", ":").trim().removePrefix("@").take(40)
    return "「@$cleanName：$snippet」\n$ChatQuoteDivider\n$reply"
}

internal fun parseChatQuote(plain: String): ChatQuote? {
    val normalized = plain.replace("\r\n", "\n").trim()
    val m = ChatQuoteRegex.find(normalized) ?: return null
    val reply = m.groupValues[3]
    if (reply.isBlank()) return null
    return ChatQuote(
        name = m.groupValues[1].trim(),
        snippet = m.groupValues[2].trim(),
        reply = reply,
    )
}

internal fun resolveChatQuote(message: ChatMessage, rawPlainText: String): ChatQuote? {
    if (message.isImage || message.isCenteredNotice) return null
    val parsed = parseChatQuote(rawPlainText)
    if (message.quoteId.isNotBlank() || message.quoteText.isNotBlank()) {
        return ChatQuote(
            name = message.quoteSender.ifBlank { parsed?.name.orEmpty() },
            snippet = message.quoteText.ifBlank { parsed?.snippet ?: "原消息" },
            reply = parsed?.reply ?: rawPlainText,
            id = message.quoteId,
        )
    }
    return parsed
}

internal fun chatQuoteTargetIndex(
    quote: ChatQuote,
    messages: List<ChatMessage>,
    nameOf: (ChatMessage) -> String,
    fromIndex: Int,
): Int {
    if (quote.id.isNotBlank()) {
        val exact = messages.indexOfFirst { it.id == quote.id }
        if (exact >= 0) return exact
    }
    val start = fromIndex.coerceIn(0, messages.size)
    for (i in start until messages.size) {
        val candidate = messages[i]
        if (candidate.isCenteredNotice || candidate.pending) continue
        if (chatQuoteSnippet(candidate) == quote.snippet &&
            (quote.name.isBlank() || nameOf(candidate) == quote.name)
        ) {
            return i
        }
    }
    for (i in start until messages.size) {
        val candidate = messages[i]
        if (candidate.isCenteredNotice || candidate.pending) continue
        if (chatQuoteSnippet(candidate) == quote.snippet) return i
    }
    return -1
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

internal fun chatNewMessageCount(messages: List<ChatMessage>, lastReadId: String?, unreadHint: Int): Int {
    if (!lastReadId.isNullOrBlank()) {
        val at = messages.indexOfFirst { it.id == lastReadId }
        if (at >= 0) return at
        val mark = lastReadId.toLongOrNull()
        if (mark != null) {
            val newer = messages.count { m -> !m.isCenteredNotice && (m.id.toLongOrNull()?.let { it > mark } == true) }
            if (newer > 0) return newer
        }
    }
    return unreadHint.coerceIn(0, messages.size)
}
