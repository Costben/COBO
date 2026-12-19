package com.cobo.app.screen

import com.cobo.app.data.ChatMessage
import com.cobo.app.data.chatPlainText
import com.cobo.app.platform.KeyValueStore

internal const val ChatQuoteDivider = "- - - - - - - - - - - - - - -"
private const val ChatQuoteSnippetMax = 40

internal data class ChatQuote(val name: String, val snippet: String, val reply: String)

private val ChatQuoteRegex = Regex("""^「([^：\n]{1,40})：([^\n]*)」\n$ChatQuoteDivider\n([\s\S]*)$""")

internal fun chatQuoteSnippet(message: ChatMessage): String {
    if (message.isImage) return "[图片]"
    val plain = parseChatQuote(chatPlainText(message.text))?.reply ?: chatPlainText(message.text)
    val flat = plain.replace('\n', ' ').replace("」", "\"").trim()
    return if (flat.length > ChatQuoteSnippetMax) flat.take(ChatQuoteSnippetMax) + "…" else flat
}

internal fun buildChatQuoteText(name: String, snippet: String, reply: String): String =
    "「${name.replace("：", ":").take(40)}：$snippet」\n$ChatQuoteDivider\n$reply"

internal fun parseChatQuote(plain: String): ChatQuote? {
    val m = ChatQuoteRegex.find(plain.replace("\r\n", "\n").trim()) ?: return null
    return ChatQuote(m.groupValues[1], m.groupValues[2], m.groupValues[3])
}

internal fun chatQuoteTargetIndex(
    quote: ChatQuote,
    messages: List<ChatMessage>,
    nameOf: (ChatMessage) -> String,
    fromIndex: Int,
): Int {
    for (i in fromIndex until messages.size) {
        val candidate = messages[i]
        if (candidate.isNotice || candidate.pending) continue
        if (chatQuoteSnippet(candidate) == quote.snippet && nameOf(candidate) == quote.name) return i
    }
    for (i in fromIndex until messages.size) {
        if (chatQuoteSnippet(messages[i]) == quote.snippet) return i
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
            val newer = messages.count { m -> !m.isNotice && (m.id.toLongOrNull()?.let { it > mark } == true) }
            if (newer > 0) return newer
        }
    }
    return unreadHint.coerceIn(0, messages.size)
}
