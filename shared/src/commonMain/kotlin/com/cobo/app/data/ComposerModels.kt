package com.cobo.app.data

import com.cobo.app.json.JSONObject

sealed interface WeiboVisibility {
    val code: Int
    val label: String
    val summary: String
    val listId: String? get() = null

    data object Public : WeiboVisibility {
        override val code: Int = 0
        override val label: String = "公开"
        override val summary: String = "所有人可见"
    }

    data object Fans : WeiboVisibility {
        override val code: Int = 10
        override val label: String = "仅粉丝"
        override val summary: String = "仅关注你的粉丝可见"
    }

    data object Circle : WeiboVisibility {
        override val code: Int = 6
        override val label: String = "好友圈"
        override val summary: String = "仅互关好友可见"
    }

    data object CloseFriends : WeiboVisibility {
        override val code: Int = 2
        override val label: String = "密友"
        override val summary: String = "仅密友可见"
    }

    data class Group(
        override val listId: String,
        val groupName: String = "",
    ) : WeiboVisibility {
        override val code: Int = 3
        override val label: String = if (groupName.isNotBlank()) groupName else "指定分组"
        override val summary: String = "仅该关注分组内的好友可见"
    }

    data object Self : WeiboVisibility {
        override val code: Int = 1
        override val label: String = "私密"
        override val summary: String = "仅自己可见"
    }

    companion object {
        val entries: List<WeiboVisibility> by lazy {
            listOf(
                Public,
                Fans,
                Circle,
                CloseFriends,
                Self,
            )
        }
    }
}

fun StatusVisibility?.toWeiboVisibility(): WeiboVisibility = when (this?.type) {
    1 -> WeiboVisibility.Self
    2 -> WeiboVisibility.CloseFriends
    3 -> if (listId.isNotBlank()) {
        WeiboVisibility.Group(
            listId = listId,
            groupName = label.takeUnless { it == "指定分组可见" }.orEmpty(),
        )
    } else {
        WeiboVisibility.Public
    }
    6 -> WeiboVisibility.Circle
    10 -> WeiboVisibility.Fans
    else -> WeiboVisibility.Public
}

data class TopicSuggestion(
    val title: String,
    val desc: String = "",
    val icon: String = "",
)

data class PublishSuperTopic(
    val containerId: String,
    val title: String,
    val syncToTimeline: Boolean = true,
)

/** 规范化发博绑定的超话容器 ID（剥离可选 `1022:` 前缀，返回小写 `100808...`）。 */
fun normalizePublishSuperTopicId(raw: String?): String? {
    val cleaned = raw?.trim().orEmpty()
    if (cleaned.isEmpty()) return null
    val withoutPrefix = if (cleaned.startsWith("1022:", ignoreCase = true)) {
        cleaned.substring(5).trim()
    } else {
        cleaned
    }
    return superTopicId(withoutPrefix)?.lowercase()
}

/** 构造发博接口使用的 `topic_id`（`1022:<100808...>`）。 */
fun formatSuperTopicApiTopicId(raw: String?): String? =
    normalizePublishSuperTopicId(raw)?.let { "1022:$it" }

/** 构造超话发帖正文标签 `#超话名[超话]#`。 */
fun formatSuperTopicTag(title: String): String {
    val clean = cleanSuperTopicTitle(title).ifBlank { title.trim().trim('#').trim() }
    return if (clean.isNotEmpty()) "#${clean}[超话]#" else ""
}

/** 确保发往超话的正文包含 `#超话名[超话]#` 标签（忽略大小写去重）。 */
fun formatSuperTopicPublishContent(text: String, title: String): String {
    val trimmed = text.trim()
    val tag = formatSuperTopicTag(title)
    if (tag.isEmpty()) return trimmed
    if (trimmed.contains(tag, ignoreCase = true)) return trimmed
    return if (trimmed.isEmpty()) tag else "$tag $trimmed"
}

sealed interface ComposerTrigger {
    val replaceStart: Int
    val replaceEnd: Int
    val query: String

    data class Mention(
        override val replaceStart: Int,
        override val replaceEnd: Int,
        override val query: String,
    ) : ComposerTrigger

    data class Topic(
        override val replaceStart: Int,
        override val replaceEnd: Int,
        override val query: String,
        val hasClosingHash: Boolean,
    ) : ComposerTrigger
}

fun detectComposerTrigger(text: String, cursor: Int): ComposerTrigger? {
    val safeCursor = cursor.coerceIn(0, text.length)
    if (safeCursor == 0) return null

    var i = safeCursor - 1
    while (i >= 0) {
        val ch = text[i]
        if (ch == '@') {
            val query = text.substring(i + 1, safeCursor)
            if (query.length <= 30 && !query.any { it.isWhitespace() }) {
                return ComposerTrigger.Mention(
                    replaceStart = i,
                    replaceEnd = safeCursor,
                    query = query,
                )
            }
            break
        }
        if (ch.isWhitespace() || ch == '#' || ch == '[' || ch == ']') break
        if (safeCursor - i > 30) break
        i--
    }

    val lineStart = text.lastIndexOf('\n', safeCursor - 1).let { if (it < 0) 0 else it + 1 }
    var hashCountBefore = 0
    var lastHashIndex = -1
    for (pos in lineStart until safeCursor) {
        if (text[pos] == '#') {
            hashCountBefore++
            lastHashIndex = pos
        }
    }
    if (hashCountBefore % 2 == 1 && lastHashIndex >= 0) {
        val query = text.substring(lastHashIndex + 1, safeCursor)
        if (query.length <= 40 && !query.contains('@')) {
            val hasClosingHash = safeCursor < text.length && text[safeCursor] == '#'
            val replaceEnd = if (hasClosingHash) safeCursor + 1 else safeCursor
            return ComposerTrigger.Topic(
                replaceStart = lastHashIndex,
                replaceEnd = replaceEnd,
                query = query,
                hasClosingHash = hasClosingHash,
            )
        }
    }

    return null
}

private val ComposerMentionRegex = Regex("""@[\p{L}\p{N}_\-\u4e00-\u9fa5·]{1,30}""")

fun findComposerMentionRanges(
    text: String,
    cursor: Int? = null,
): List<IntRange> {
    if (text.isEmpty()) return emptyList()
    val activeMention = if (cursor != null) {
        detectComposerTrigger(text, cursor) as? ComposerTrigger.Mention
    } else {
        null
    }
    val activeRange = activeMention?.let { it.replaceStart until it.replaceEnd }
    return ComposerMentionRegex.findAll(text)
        .map { it.range }
        .filter { range ->
            activeRange == null || range.last < activeRange.first || range.first > activeRange.last
        }
        .toList()
}

fun applyComposerReplacement(
    text: String,
    trigger: ComposerTrigger,
    chosenValue: String,
): Pair<String, Int> {
    val start = trigger.replaceStart.coerceIn(0, text.length)
    val end = trigger.replaceEnd.coerceIn(start, text.length)
    val token = when (trigger) {
        is ComposerTrigger.Mention -> "@${chosenValue.trim().removePrefix("@")} "
        is ComposerTrigger.Topic -> "#${chosenValue.trim().trim('#')}# "
    }
    val next = buildString {
        append(text, 0, start)
        append(token)
        append(text, end, text.length)
    }
    return next to (start + token.length)
}

/** 点击微博列表卡片评论按钮时的目标动作。 */
enum class CommentButtonAction {
    OpenDetailComments,
    OpenComposer,
}

/** 根据开关状态与只读、访客、已删除或禁评保护条件决定列表评论按钮行为（C27）。 */
fun resolveListCommentButtonAction(
    directOpenComposer: Boolean,
    readOnly: Boolean,
    isGuest: Boolean,
    statusId: String,
    isDeleted: Boolean = false,
    commentsDisabled: Boolean = false,
): CommentButtonAction {
    if (!directOpenComposer) return CommentButtonAction.OpenDetailComments
    if (readOnly || isGuest || isDeleted || commentsDisabled || statusId.isBlank()) {
        return CommentButtonAction.OpenDetailComments
    }
    return CommentButtonAction.OpenComposer
}

fun parseHotspotTopics(root: JSONObject?): List<TopicSuggestion> {
    if (root == null || root.optInt("ok", 0) != 1) return emptyList()
    val arr = root.optJSONArray("data") ?: return emptyList()
    val seen = HashSet<String>()
    val out = ArrayList<TopicSuggestion>(arr.length())
    for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val title = obj.optString("title", "").trim().trim('#')
            .ifBlank { obj.optString("content", "").trim().trim('#') }
        if (title.isBlank() || !seen.add(title)) continue
        val desc = obj.optString("description", "").trim()
            .ifBlank { obj.optString("category_name", "").trim() }
        val icon = obj.optString("image", "").trim()
            .ifBlank { obj.optString("icon", "").trim() }
        out.add(TopicSuggestion(title = title, desc = desc, icon = icon))
    }
    return out
}
