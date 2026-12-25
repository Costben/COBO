package com.cobo.app.data

import com.cobo.app.json.JSONObject
import com.cobo.app.platform.urlDecode

/** 需要用户完成身份/滑块/安全验证的常见微博错误码。 */
internal val RISK_VERIFY_ERRNOS = setOf("20034", "388000", "-1005", "-1007")

/** 当服务端只返回需要验证身份的错误码/文案而未下发具体链接时的官方兜底入口。 */
internal const val FALLBACK_RISK_VERIFY_URL = "https://help.weibo.com/"

/** 当服务端未下发具体验证链接且未指定业务兜底页时的默认说明文案。 */
internal const val DEFAULT_FALLBACK_RISK_VERIFY_HINT = "（微博未返回直达验证链接，已打开官方帮助与验证中心）"

private val EXPLICIT_VERIFY_URL_KEYS = listOf(
    "verify_url",
    "errurl",
    "error_url",
    "validation_url",
    "check_url",
    "security_url",
    "captcha_url",
)

private val GENERIC_VERIFY_URL_KEYS = listOf(
    "url",
    "scheme",
    "redirect_url",
)

private val NESTED_VERIFY_OBJECTS = listOf(
    "data",
    "annotations",
    "error_data",
    "err_data",
    "validation",
)

private val VERIFY_URL_HINT_REGEX = Regex(
    "(verify|captcha|geetest|security|challenge|validate|anti|passport\\.weibo|unfreeze|appeal|identity|shield|risk|restrict|safe\\.weibo|sms|face)",
    RegexOption.IGNORE_CASE,
)

private val EMBEDDED_HTTP_URL_REGEX = Regex("https?://[^\\s\"'<>）)]+", RegexOption.IGNORE_CASE)

private val EXPLICIT_VERIFY_MESSAGE_KEYWORDS = listOf(
    "验证身份后恢复",
    "验证身份",
    "安全验证",
    "滑块验证",
    "拖动滑块",
    "完成验证",
    "需要验证",
    "图形验证码",
    "短信验证",
    "验证码拦截",
)

private val GENERIC_VERIFY_MESSAGE_KEYWORDS = listOf(
    "验证",
    "滑块",
    "解封",
    "申诉",
    "人脸",
    "身份证",
    "安全拦截",
    "风险",
    "异常操作",
)

internal data class RiskVerifyTarget(
    val url: String,
    val message: String,
    val errno: String? = null,
    val isFallbackUrl: Boolean = false,
)

/** 从微博浏览器 scheme（如 `sinaweibo://browser?url=...`）或原始链接中解出可加载的 http(s) 地址。 */
internal fun normalizeRiskVerifyUrl(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    val lower = trimmed.lowercase()
    if (lower.startsWith("http://") || lower.startsWith("https://")) {
        return trimmed
    }
    if (lower.startsWith("sinaweibo://browser") ||
        lower.startsWith("sinaweibo://slidebrowser") ||
        lower.startsWith("weibo://browser")
    ) {
        val query = trimmed.substringAfter('?', "").substringBefore('#')
        val encoded = query.split('&')
            .firstOrNull { it.substringBefore('=').equals("url", ignoreCase = true) }
            ?.substringAfter('=', "")
            .orEmpty()
        if (encoded.isNotBlank()) {
            val decoded = runCatching { urlDecode(encoded) }.getOrDefault(encoded).trim()
            if (decoded.startsWith("http://", true) || decoded.startsWith("https://", true)) {
                return decoded
            }
        }
    }
    return null
}

internal fun isRiskVerificationUrl(raw: String?): Boolean {
    val normalized = normalizeRiskVerifyUrl(raw) ?: return false
    return VERIFY_URL_HINT_REGEX.containsMatchIn(normalized)
}

private fun hasGenericVerifyHint(message: String): Boolean =
    GENERIC_VERIFY_MESSAGE_KEYWORDS.any { message.contains(it) }

private fun hasExplicitVerifyMessage(message: String): Boolean =
    EXPLICIT_VERIFY_MESSAGE_KEYWORDS.any { message.contains(it) }

/** 从微博 API 的 JSON 响应体中提取风控验证链接（支持顶层及常见嵌套字段）。 */
internal fun extractVerifyUrlFromJson(
    root: JSONObject,
    errno: String? = null,
    message: String = "",
): String? {
    val effectiveErrno = errno?.trim().orEmpty().ifBlank {
        listOf(root.str("errno"), root.str("error_code"), root.str("code"))
            .firstOrNull { it.isNotBlank() && it != "0" }
            .orEmpty()
    }
    val effectiveMessage = message.ifBlank {
        listOf(root.str("errmsg"), root.str("error"), root.str("msg"), root.str("message"))
            .firstOrNull { it.isNotBlank() }
            .orEmpty()
    }
    val forceAcceptGeneric = effectiveErrno in RISK_VERIFY_ERRNOS || hasGenericVerifyHint(effectiveMessage)

    val containers = buildList<JSONObject> {
        add(root)
        for (key in NESTED_VERIFY_OBJECTS) {
            root.optJSONObject(key)?.let(::add)
        }
    }

    for (obj in containers) {
        for (key in EXPLICIT_VERIFY_URL_KEYS) {
            val candidate = normalizeRiskVerifyUrl(obj.optString(key))
            if (candidate != null) return candidate
        }
    }

    for (obj in containers) {
        for (key in GENERIC_VERIFY_URL_KEYS) {
            val candidate = normalizeRiskVerifyUrl(obj.optString(key)) ?: continue
            if (isRiskVerificationUrl(candidate) || forceAcceptGeneric) {
                return candidate
            }
        }
    }

    val messageTexts = containers.flatMap { obj ->
        listOf(obj.optString("errmsg"), obj.optString("error"), obj.optString("msg"), obj.optString("message"))
    }
    for (text in messageTexts) {
        if (text.isBlank()) continue
        for (match in EMBEDDED_HTTP_URL_REGEX.findAll(text)) {
            val candidate = match.value.trimEnd('.', ',', ';', '。', '，', '；', ')', '）', ']')
            if (isRiskVerificationUrl(candidate) || forceAcceptGeneric) {
                return candidate
            }
        }
    }
    return null
}

/** 沿着异常链提取风控验证地址（兼容 [ApiException.verifyUrl]、[ApiHttpException.body] 与 `Location`）。 */
internal fun extractRiskVerifyUrl(error: Throwable): String? {
    val visited = HashSet<Throwable>()
    var current: Throwable? = error
    var depth = 0
    while (current != null && depth < 8 && visited.add(current)) {
        when (current) {
            is ApiException -> {
                normalizeRiskVerifyUrl(current.verifyUrl)?.let { return it }
            }
            is ApiHttpException -> {
                val loc = normalizeRiskVerifyUrl(current.location)
                if (loc != null && isRiskVerificationUrl(loc)) return loc
                val trimmedBody = current.body.trimStart()
                if (trimmedBody.startsWith("{")) {
                    val json = runCatching { JSONObject(trimmedBody) }.getOrNull()
                    if (json != null) {
                        extractVerifyUrlFromJson(json)?.let { return it }
                    }
                }
            }
        }
        current = current.cause
        depth++
    }
    return null
}

private fun extractRiskVerifyErrno(error: Throwable): String? {
    val direct = extractLikeErrorCode(error)
    return direct.takeIf { it.isNotBlank() }
}

/** 判断异常是否需要弹出可见的安全验证窗口供用户本人完成校验（排除纯频率冷却错误）。 */
internal fun isRiskVerificationRequired(error: Throwable): Boolean {
    if (extractRiskVerifyUrl(error) != null) return true
    if (isLocalLikeGuardError(error) || isLikeCooldownRateLimit(error)) return false
    val errno = extractRiskVerifyErrno(error)
    if (errno in RISK_VERIFY_ERRNOS) return true
    val headline = extractLikeHeadlineText(error)
    return hasExplicitVerifyMessage(headline)
}

/** 解析风控验证弹窗所需的目标地址与提示信息；无需弹窗验证时返回 `null`。 */
internal fun resolveRiskVerifyTarget(
    error: Throwable,
    fallbackUrl: String = FALLBACK_RISK_VERIFY_URL,
    fallbackHint: String = DEFAULT_FALLBACK_RISK_VERIFY_HINT,
): RiskVerifyTarget? {
    if (!isRiskVerificationRequired(error)) return null
    val explicitUrl = extractRiskVerifyUrl(error)
    val errno = extractRiskVerifyErrno(error)
    val rawMessage = extractLikeHeadlineText(error)
        .ifBlank { "当前操作触发微博安全验证，请完成验证后重试。" }
    return if (explicitUrl != null) {
        RiskVerifyTarget(
            url = explicitUrl,
            message = rawMessage,
            errno = errno,
            isFallbackUrl = false,
        )
    } else {
        RiskVerifyTarget(
            url = fallbackUrl.ifBlank { FALLBACK_RISK_VERIFY_URL },
            message = "$rawMessage\n$fallbackHint",
            errno = errno,
            isFallbackUrl = true,
        )
    }
}
