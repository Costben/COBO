package com.cobo.app.data

import com.cobo.app.json.JSONObject

const val SPECIAL_FOLLOW_DEFAULT_ALARM_INTERVAL_MS = 5 * 60_000L
const val SPECIAL_FOLLOW_HIGH_FREQ_ALARM_INTERVAL_MS = 2 * 60_000L
const val SPECIAL_FOLLOW_POWER_SAVE_MIN_CHECK_INTERVAL_MS = 4 * 60_000L + 30_000L
const val SPECIAL_FOLLOW_HIGH_FREQ_MIN_CHECK_INTERVAL_MS = 105_000L
const val SPECIAL_FOLLOW_MAX_PREVIEW_ITEMS = 3

/**
 * 特别关注新微博后台轮询提醒档位。
 *
 * 默认 [Off]，确保不改变现有体验；[HighFreq] 仅在总开关「后台消息通知提醒」同时开启时
 * 才会将 AlarmManager 检查间隔缩短至约 2 分钟。
 */
enum class SpecialFollowNotifyMode(
    val code: Int,
    val key: String,
    val label: String,
    val shortLabel: String,
    val summary: String,
) {
    Off(
        code = 0,
        key = "off",
        label = "关闭",
        shortLabel = "关闭",
        summary = "不检查特别关注新微博",
    ),
    PowerSave(
        code = 1,
        key = "power_save",
        label = "省电（跟随后台检查）",
        shortLabel = "省电",
        summary = "复用现有 5～15 分钟轮询与亮屏检查节奏",
    ),
    HighFreq(
        code = 2,
        key = "high_freq",
        label = "高频检查（约 2 分钟）",
        shortLabel = "高频",
        summary = "非零延迟实时推送，耗电略增，建议开启保活",
    ),
    ;

    companion object {
        fun fromKey(key: String?): SpecialFollowNotifyMode =
            entries.firstOrNull { it.key == key } ?: Off

        fun fromCode(code: Int): SpecialFollowNotifyMode =
            entries.firstOrNull { it.code == code } ?: Off
    }
}

/** 按账号 UID 隔离存储的特别关注提醒基线。 */
data class SpecialFollowCursor(
    val lastSeenId: String = "",
    val lastSeenNumericId: Long = 0L,
    val initialized: Boolean = false,
    val updatedAtMs: Long = 0L,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("lastSeenId", lastSeenId)
        .put("lastSeenNumericId", lastSeenNumericId)
        .put("initialized", initialized)
        .put("updatedAtMs", updatedAtMs)

    companion object {
        fun fromJson(o: JSONObject?): SpecialFollowCursor? {
            if (o == null) return null
            val lastSeenId = o.optString("lastSeenId", "")
            val parsedNumeric = lastSeenId.toLongOrNull() ?: 0L
            val storedNumeric = o.optLong("lastSeenNumericId", parsedNumeric).coerceAtLeast(0L)
            return SpecialFollowCursor(
                lastSeenId = lastSeenId,
                lastSeenNumericId = maxOf(storedNumeric, parsedNumeric),
                initialized = o.optBoolean("initialized", false),
                updatedAtMs = o.optLong("updatedAtMs", 0L),
            )
        }
    }
}

data class SpecialFollowDiff(
    val nextCursor: SpecialFollowCursor?,
    val previewStatuses: List<Status>,
    val totalNewCount: Int,
)

data class SpecialFollowNotificationPayload(
    val title: String,
    val body: String,
    val lines: List<String>,
    val summaryText: String?,
    val deepLinkUri: String,
)

/**
 * 仅在后台总开关开启且处于高频档时缩短 AlarmManager 间隔至 2 分钟，
 * 其余情况一律恢复原有 5 分钟间隔，避免持续耗电。
 */
fun resolveUnreadAlarmIntervalMs(
    backgroundEnabled: Boolean,
    mode: SpecialFollowNotifyMode,
): Long = if (backgroundEnabled && mode == SpecialFollowNotifyMode.HighFreq) {
    SPECIAL_FOLLOW_HIGH_FREQ_ALARM_INTERVAL_MS
} else {
    SPECIAL_FOLLOW_DEFAULT_ALARM_INTERVAL_MS
}

/**
 * 判断本轮后台检查是否应当顺带拉取特别关注第一页：
 * 即使开启了 1 分钟一次的常驻保活，也严格按所选档位节流。
 */
fun shouldCheckSpecialFollow(
    mode: SpecialFollowNotifyMode,
    nowElapsedMs: Long,
    lastCheckElapsedMs: Long,
    lastCheckUid: String,
    currentUid: String,
    isManualTrigger: Boolean,
    isScreenOnTrigger: Boolean,
): Boolean {
    if (mode == SpecialFollowNotifyMode.Off || currentUid.isBlank()) return false
    if (isManualTrigger || isScreenOnTrigger) return true
    if (lastCheckUid != currentUid || lastCheckElapsedMs <= 0L) return true
    val minInterval = when (mode) {
        SpecialFollowNotifyMode.Off -> return false
        SpecialFollowNotifyMode.PowerSave -> SPECIAL_FOLLOW_POWER_SAVE_MIN_CHECK_INTERVAL_MS
        SpecialFollowNotifyMode.HighFreq -> SPECIAL_FOLLOW_HIGH_FREQ_MIN_CHECK_INTERVAL_MS
    }
    return nowElapsedMs - lastCheckElapsedMs >= minInterval
}

/**
 * 计算特别关注新微博增量：
 * - 首次建立基线时（`previous == null || !previous.initialized`）只落基线、不推送历史旧帖；
 * - 若本轮返回空列表且尚未建基线，不落空基线，避免网络异常/空响应导致下次炸旧帖；
 * - 按数字 ID 降序排序并保持游标单调不回退，防止置顶旧帖误触发或倒灌游标；
 * - 单次出现多条新帖时保留最新 [maxPreviewItems] 条用于合并展示，避免刷屏。
 */
fun computeSpecialFollowAlerts(
    previous: SpecialFollowCursor?,
    items: List<Status>,
    selfUid: String? = null,
    nowMs: Long = 0L,
    maxPreviewItems: Int = SPECIAL_FOLLOW_MAX_PREVIEW_ITEMS,
): SpecialFollowDiff {
    val cleaned = items
        .asSequence()
        .filter { it.id.isNotBlank() && (selfUid.isNullOrBlank() || it.user?.id != selfUid) }
        .distinctBy { it.id }
        .toList()

    if (cleaned.isEmpty()) {
        return SpecialFollowDiff(
            nextCursor = previous,
            previewStatuses = emptyList(),
            totalNewCount = 0,
        )
    }

    val allNumeric = cleaned.all { (it.id.toLongOrNull() ?: 0L) > 0L }
    val ordered = if (allNumeric) {
        cleaned.sortedByDescending { it.id.toLongOrNull() ?: 0L }
    } else {
        cleaned
    }
    val newest = ordered.first()
    val newestNumeric = newest.id.toLongOrNull() ?: 0L

    if (previous == null || !previous.initialized) {
        return SpecialFollowDiff(
            nextCursor = SpecialFollowCursor(
                lastSeenId = newest.id,
                lastSeenNumericId = newestNumeric,
                initialized = true,
                updatedAtMs = nowMs,
            ),
            previewStatuses = emptyList(),
            totalNewCount = 0,
        )
    }

    val cap = maxPreviewItems.coerceAtLeast(1)
    if (previous.lastSeenNumericId > 0L && allNumeric) {
        val nextNumeric = maxOf(previous.lastSeenNumericId, newestNumeric)
        val nextId = if (newestNumeric >= previous.lastSeenNumericId) newest.id else previous.lastSeenId
        val fresh = ordered.filter { (it.id.toLongOrNull() ?: 0L) > previous.lastSeenNumericId }
        val nextCursor = SpecialFollowCursor(
            lastSeenId = nextId,
            lastSeenNumericId = nextNumeric,
            initialized = true,
            updatedAtMs = nowMs,
        )
        return SpecialFollowDiff(
            nextCursor = nextCursor,
            previewStatuses = fresh.take(cap),
            totalNewCount = fresh.size,
        )
    }

    if (previous.lastSeenId.isBlank()) {
        return SpecialFollowDiff(
            nextCursor = SpecialFollowCursor(
                lastSeenId = newest.id,
                lastSeenNumericId = newestNumeric,
                initialized = true,
                updatedAtMs = nowMs,
            ),
            previewStatuses = emptyList(),
            totalNewCount = 0,
        )
    }

    val seenIndex = ordered.indexOfFirst { it.id == previous.lastSeenId }
    val fresh = if (seenIndex >= 0) ordered.take(seenIndex) else emptyList()
    val nextCursor = SpecialFollowCursor(
        lastSeenId = newest.id,
        lastSeenNumericId = maxOf(previous.lastSeenNumericId, newestNumeric),
        initialized = true,
        updatedAtMs = nowMs,
    )
    return SpecialFollowDiff(
        nextCursor = nextCursor,
        previewStatuses = fresh.take(cap),
        totalNewCount = fresh.size,
    )
}

fun formatSpecialFollowSnippet(status: Status): String {
    val plain = stripHtml(status.textHtml)
        .replace(Regex("\\s+"), " ")
        .trim()
    if (plain.isNotEmpty()) return plain
    if (status.retweeted != null) return "转发了微博"
    if (status.video != null) return "[视频]"
    if (status.pics.isNotEmpty()) return "[图片]"
    return "点击查看新微博"
}

/**
 * 组装系统通知文案与跳转地址：
 * - 单条新微博直接跳到详情页；
 * - 多条新微博合并为一条通知（InboxStyle），点击跳到特别关注流避免刷屏。
 */
fun buildSpecialFollowNotificationContent(
    diff: SpecialFollowDiff,
): SpecialFollowNotificationPayload? {
    if (diff.totalNewCount <= 0 || diff.previewStatuses.isEmpty()) return null
    if (diff.totalNewCount == 1) {
        val status = diff.previewStatuses.first()
        val author = status.user?.name?.takeIf { it.isNotBlank() } ?: "特别关注"
        val snippet = formatSpecialFollowSnippet(status)
        return SpecialFollowNotificationPayload(
            title = "$author 发了新微博",
            body = snippet,
            lines = emptyList(),
            summaryText = null,
            deepLinkUri = "https://m.weibo.cn/detail/${status.id}",
        )
    }
    val lines = diff.previewStatuses.map { status ->
        val author = status.user?.name?.takeIf { it.isNotBlank() } ?: "特别关注"
        "$author：${formatSpecialFollowSnippet(status)}"
    }
    val overflow = diff.totalNewCount > diff.previewStatuses.size
    return SpecialFollowNotificationPayload(
        title = "特别关注有 ${diff.totalNewCount} 条新微博",
        body = lines.firstOrNull().orEmpty().ifBlank { "点击查看全部特别关注更新" },
        lines = lines,
        summaryText = if (overflow) "共 ${diff.totalNewCount} 条新微博" else null,
        deepLinkUri = "cobo://special",
    )
}
