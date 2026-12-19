package com.cobo.app.data

import com.cobo.app.platform.SynchronizedMap
import com.cobo.app.platform.currentTimeMillis
import kotlin.concurrent.Volatile
import kotlin.random.Random

/** C13: 同一目标点赞最短间隔，防止连续点击触发 20016。 */
internal const val LIKE_COOLDOWN_MS = 1500L

/** C13: 跨目标点赞最小基础间隔（>= 2s），配合随机抖动降低短时频控撞线概率。 */
internal const val LIKE_PACING_BASE_MS = 2000L
internal const val LIKE_PACING_JITTER_MS = 1000L

/** C13: 首次收到 20016 时自动延迟 2–3s 重试一次。 */
internal const val LIKE_RETRY_DELAY_BASE_MS = 2000L
internal const val LIKE_RETRY_DELAY_JITTER_MS = 1000L

/** C13: 连续触发频控后的阶梯冷却时长（30s -> 45s -> 60s）。 */
private val LIKE_RATE_LIMIT_STEPS_MS = longArrayOf(30_000L, 45_000L, 60_000L)
private const val LIKE_STRIKE_RESET_WINDOW_MS = 5 * 60_000L

/** C13: 客户端通道触发 20016/appkey 限制并由桌面端接管成功后，短时跳过客户端点赞端点。 */
internal const val CLIENT_LIKE_FALLBACK_BYPASS_MS = 10 * 60_000L

internal fun extractLikeErrorCode(err: Throwable): String {
    val direct = (err as? ApiException)?.errno?.trim().orEmpty()
    if (direct.isNotBlank()) return direct
    if (err is ApiHttpException) {
        val bodyCode = extractHttpJsonMessageAndCode(err.body).second
        if (bodyCode.isNotBlank()) return bodyCode
    }
    return err.cause?.let(::extractLikeErrorCode).orEmpty()
}

internal fun extractLikeHeadlineText(err: Throwable): String =
    err.message.orEmpty().substringBefore("\n诊断：").trim()

internal fun isTransient20016RateLimit(err: Throwable): Boolean {
    val errno = extractLikeErrorCode(err)
    val raw = extractLikeHeadlineText(err)
    return errno == "20016" ||
        raw.contains("too fast", ignoreCase = true) ||
        raw.contains("out of limit", ignoreCase = true)
}

internal fun isLikeCooldownRateLimit(err: Throwable): Boolean {
    if (isTransient20016RateLimit(err)) return true
    val errno = extractLikeErrorCode(err)
    if (errno == "100005" || errno == LIKE_TOO_FAST_ERRNO) return true
    val httpCode = (err as? ApiHttpException)?.code ?: (err.cause as? ApiHttpException)?.code
    if (httpCode == 429) return true
    val raw = extractLikeHeadlineText(err)
    if (httpCode == 432 && (errno == "100003" || raw.contains("频繁") || raw.contains("频率"))) {
        return true
    }
    return raw.contains("操作频繁") || raw.contains("太频繁") || raw.contains("请求过于频繁") || raw.contains("赞得太快")
}

/** C13: 客户端 like/update 评论点赞的「赞得太快了」频控码，需与 20016 一样回落网页端并短时绕过客户端通道。 */
internal const val LIKE_TOO_FAST_ERRNO = "25921"

internal fun isLocalLikeGuardError(err: Throwable): Boolean {
    val errno = (err as? ApiException)?.errno?.trim().orEmpty()
    val raw = extractLikeHeadlineText(err)
    return errno == "-100" ||
        raw.contains("纯本地模式") ||
        raw.contains("未登录") ||
        raw == "正在处理点赞，请稍候" ||
        raw.startsWith("点赞冷却中")
}

internal fun shouldFallbackClientLikeToDesktop(err: Throwable): Boolean {
    if (isLocalLikeGuardError(err)) return false
    // 客户端通道 (api.weibo.cn/2/like/*) 的 20016/100005/429 频控桶与桌面/H5 相互独立，允许回落到网页端兜底。
    if (isLikeCooldownRateLimit(err)) return true
    if (err is ApiHttpException) return err.code in setOf(403, 418, 432)
    val errno = extractLikeErrorCode(err)
    if (errno in setOf("40314", "10005", "432")) return true
    val msg = extractLikeHeadlineText(err)
    return msg.contains("high level appkey", ignoreCase = true)
}

internal fun shouldCacheClientLikeFallback(err: Throwable): Boolean {
    if (isLikeCooldownRateLimit(err)) return true
    val errno = extractLikeErrorCode(err)
    if (errno in setOf("40314", "10005")) return true
    return extractLikeHeadlineText(err).contains("high level appkey", ignoreCase = true)
}

/** C13: 点赞与评论点赞共用的节流、首次 20016 重试与 30–60s 本地冷却状态机。 */
internal class LikeRateLimiter(
    private val nowMs: () -> Long = ::currentTimeMillis,
    private val jitterMs: (Long) -> Long = { maxInclusive ->
        if (maxInclusive <= 0L) 0L else Random.nextLong(0L, maxInclusive + 1L)
    },
) {
    private val likeBusy = SynchronizedMap<String, Long>()

    @Volatile
    private var lastLikeApiAt: Long = 0L

    @Volatile
    private var cooldownUntilMs: Long = 0L

    @Volatile
    private var cooldownUid: String = ""

    @Volatile
    private var lastRateLimitErrno: String? = null

    private var strikeCount: Int = 0
    private var lastStrikeAtMs: Long = 0L

    @Volatile
    private var clientBypassUntilMs: Long = 0L

    @Volatile
    private var clientBypassUid: String = ""

    fun shouldBypassClientLikeChannel(uid: String?): Boolean {
        val until = clientBypassUntilMs
        if (until <= 0L) return false
        val owner = clientBypassUid
        if (!uid.isNullOrBlank() && owner.isNotBlank() && owner != uid) return false
        if (nowMs() >= until) {
            clientBypassUntilMs = 0L
            clientBypassUid = ""
            return false
        }
        return true
    }

    fun markClientLikeChannelBypass(uid: String?) {
        clientBypassUntilMs = nowMs() + CLIENT_LIKE_FALLBACK_BYPASS_MS
        clientBypassUid = uid.orEmpty()
    }

    fun clearClientLikeChannelBypass(uid: String?) {
        if (uid.isNullOrBlank() || clientBypassUid.isBlank() || clientBypassUid == uid) {
            clientBypassUntilMs = 0L
            clientBypassUid = ""
        }
    }

    fun remainingCooldownSeconds(uid: String?): Int {
        val until = cooldownUntilMs
        if (until <= 0L) return 0
        val owner = cooldownUid
        if (!uid.isNullOrBlank() && owner.isNotBlank() && owner != uid) return 0
        val rem = until - nowMs()
        if (rem <= 0L) return 0
        return ((rem + 999L) / 1000L).toInt().coerceAtLeast(1)
    }

    fun cooldownDeadlineMs(uid: String?): Long =
        if (remainingCooldownSeconds(uid) > 0) cooldownUntilMs else 0L

    fun activeErrno(): String? = lastRateLimitErrno

    fun nextWaitMs(targetKey: String): Long {
        val now = nowMs()
        val sameWait = likeBusy[targetKey]?.let {
            (LIKE_COOLDOWN_MS - (now - it)).coerceAtLeast(0L)
        } ?: 0L
        val pacingWait = if (lastLikeApiAt <= 0L) {
            0L
        } else {
            val targetPacing = LIKE_PACING_BASE_MS + jitterMs(LIKE_PACING_JITTER_MS)
            (targetPacing - (now - lastLikeApiAt)).coerceAtLeast(0L)
        }
        return maxOf(sameWait, pacingWait)
    }

    fun shouldAutoRetry20016(err: Throwable, uid: String?): Boolean {
        if (!isTransient20016RateLimit(err)) return false
        if (remainingCooldownSeconds(uid) > 0) return false
        val now = nowMs()
        val activeStrikes = if (lastStrikeAtMs > 0L && now - lastStrikeAtMs > LIKE_STRIKE_RESET_WINDOW_MS) {
            0
        } else {
            strikeCount
        }
        return activeStrikes == 0
    }

    fun nextRetryDelayMs(): Long = LIKE_RETRY_DELAY_BASE_MS + jitterMs(LIKE_RETRY_DELAY_JITTER_MS)

    fun recordSuccess(targetKey: String) {
        val now = nowMs()
        lastLikeApiAt = now
        likeBusy[targetKey] = now
        cooldownUntilMs = 0L
        cooldownUid = ""
        lastRateLimitErrno = null
        strikeCount = 0
        lastStrikeAtMs = 0L
    }

    fun recordFailure(targetKey: String, uid: String?, err: Throwable): Int {
        val now = nowMs()
        lastLikeApiAt = now
        likeBusy.remove(targetKey)
        if (!isLikeCooldownRateLimit(err)) return 0
        val prevStrikes = if (lastStrikeAtMs > 0L && now - lastStrikeAtMs > LIKE_STRIKE_RESET_WINDOW_MS) {
            0
        } else {
            strikeCount
        }
        val nextStrikes = (prevStrikes + 1).coerceAtMost(LIKE_RATE_LIMIT_STEPS_MS.size)
        strikeCount = nextStrikes
        lastStrikeAtMs = now
        val durationMs = LIKE_RATE_LIMIT_STEPS_MS[nextStrikes - 1]
        cooldownUntilMs = now + durationMs
        cooldownUid = uid.orEmpty()
        lastRateLimitErrno = extractLikeErrorCode(err).ifBlank { null }
        return ((durationMs + 999L) / 1000L).toInt().coerceAtLeast(1)
    }

    fun reset() {
        cooldownUntilMs = 0L
        cooldownUid = ""
        lastRateLimitErrno = null
        strikeCount = 0
        lastStrikeAtMs = 0L
        lastLikeApiAt = 0L
        clientBypassUntilMs = 0L
        clientBypassUid = ""
        likeBusy.clear()
    }
}

internal fun formatLikeCooldownMessage(remainingSeconds: Int, errno: String? = null): String {
    val codeTag = errno?.trim()?.takeIf { it.isNotBlank() }?.let { "（errno=$it）" }.orEmpty()
    return "点赞冷却中${codeTag}，请 ${remainingSeconds.coerceAtLeast(1)} 秒后重试"
}

/** C13: 统一格式化点赞失败提示，保留 errno、冷却剩余秒数与脱敏诊断信息。 */
internal fun formatLikeErrorMessage(
    err: Throwable,
    cooldownRemainingSec: Int = 0,
): String {
    val fullRaw = err.message.orEmpty().trim()
    val existingDiag = fullRaw.substringAfter("\n诊断：", "").trim()
    val raw = fullRaw.substringBefore("\n诊断：").trim()
    val errno = extractLikeErrorCode(err)
    val localGuard = isLocalLikeGuardError(err)

    val diag = if (localGuard) {
        ""
    } else {
        when {
            err is ApiHttpException -> existingDiag.ifBlank { err.diagnosticLine() }
            existingDiag.isNotBlank() -> existingDiag
            err.cause is ApiHttpException -> (err.cause as ApiHttpException).diagnosticLine()
            else -> compactThrowableSummary(err).takeIf { it.isNotBlank() }?.let { "响应：$it" }.orEmpty()
        }
    }

    val codeTag = if (errno.isNotBlank()) "（errno=$errno）" else ""
    val headline = when {
        isTransient20016RateLimit(err) -> {
            if (cooldownRemainingSec > 0) {
                "微博限制点赞频率${codeTag}，请 ${cooldownRemainingSec} 秒后重试"
            } else {
                "点赞太频繁了${codeTag}，请稍后再试"
            }
        }
        errno == "20019" || raw.contains("too greedy", ignoreCase = true) -> {
            "请勿重复操作${codeTag}"
        }
        err is ApiHttpException -> {
            val parsed = extractWeiboHttpErrorMessage(err.body)
            when (err.code) {
                429 -> if (cooldownRemainingSec > 0) {
                    "点赞太频繁了（HTTP 429），请 ${cooldownRemainingSec} 秒后重试"
                } else {
                    "点赞太频繁了（HTTP 429），请稍后再试"
                }
                432 -> "微博风控拦截（HTTP 432），请重试或重新登录"
                401 -> "登录态已失效（HTTP 401），请重新登录"
                403 -> if (parsed.isNotBlank()) "$parsed（HTTP 403）" else "请求被微博拒绝（HTTP 403），请重试或重新登录"
                418 -> if (parsed.isNotBlank()) "$parsed（HTTP 418）" else "微博触发安全拦截（HTTP 418），请稍后重试"
                in 500..599 -> "微博服务器暂时异常（HTTP ${err.code}），请稍后重试"
                else -> if (parsed.isNotBlank()) "$parsed（HTTP ${err.code}）" else "操作失败（HTTP ${err.code}）"
            }
        }
        errno == "100005" || errno == LIKE_TOO_FAST_ERRNO || raw.contains("操作频繁") || raw.contains("太频繁") || raw.contains("请求过于频繁") || raw.contains("赞得太快") -> {
            if (cooldownRemainingSec > 0) {
                "微博限制点赞频率${codeTag}，请 ${cooldownRemainingSec} 秒后重试"
            } else {
                val base = raw.ifBlank { "操作频繁" }
                if (codeTag.isNotBlank() && !base.contains(errno)) "$base$codeTag" else base
            }
        }
        else -> {
            val base = raw.ifBlank { "操作失败" }
            if (!localGuard && errno.isNotBlank() && !base.contains(errno)) "$base$codeTag" else base
        }
    }

    return if (diag.isNotBlank()) "$headline\n诊断：$diag" else headline
}
