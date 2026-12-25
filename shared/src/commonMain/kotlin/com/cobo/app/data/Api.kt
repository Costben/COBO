package com.cobo.app.data

import com.cobo.app.App
import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.PlatformHttp
import com.cobo.app.platform.PlatformHttpResponse
import com.cobo.app.platform.buildUrl
import com.cobo.app.platform.crc32Value
import com.cobo.app.platform.ioDispatcher
import com.cobo.app.platform.parseUrlHost
import com.cobo.app.platform.platformDeviceId
import com.cobo.app.platform.platformDeviceManufacturer
import com.cobo.app.platform.platformDeviceModel
import com.cobo.app.platform.platformNetworkType
import com.cobo.app.platform.platformOsVersion
import com.cobo.app.platform.resolveRelativeUrl
import kotlinx.coroutines.withContext

open class ApiException(
    message: String,
    val errno: String? = null,
    cause: Throwable? = null,
    val verifyUrl: String? = null,
) : Exception(message, cause)

class ApiHttpException(
    val code: Int,
    val body: String,
    val url: String = "",
    val channel: String = "",
    val location: String? = null,
    val diagnostic: String = "",
    cause: Throwable? = null,
) : Exception(
    formatApiHttpErrorMessage(
        code = code,
        body = body,
        url = url,
        channel = channel,
        location = location,
        diagnostic = diagnostic,
    ),
    cause,
) {
    /** 附加登录方式、续签或回落上下文，保留原状态码与响应体，便于用户查看与提 Issue 定位。 */
    fun withDiagnostic(extra: String): ApiHttpException {
        val trimmed = extra.trim()
        if (trimmed.isEmpty()) return this
        val merged = when {
            diagnostic.isBlank() -> trimmed
            diagnostic.contains(trimmed) -> diagnostic
            else -> "$diagnostic · $trimmed"
        }
        return ApiHttpException(
            code = code,
            body = body,
            url = url,
            channel = channel,
            location = location,
            diagnostic = merged,
            cause = this,
        )
    }

    /** 单行紧凑摘要，供多通道回落失败轨迹使用。 */
    fun compactSummary(): String {
        val ch = channel.ifBlank { inferChannelFromUrl(url) }
        val endpoint = sanitizeEndpointForDiagnostic(url)
        val target = listOf(ch, endpoint).filter { it.isNotBlank() }.joinToString(" ")
        val hint = summarizeHttpErrorBody(body, location)
        val reason = if (hint.isNotBlank()) "HTTP $code/$hint" else "HTTP $code"
        return if (target.isNotBlank()) "$target($reason)" else reason
    }

    /** 生成不含换行的诊断行，供自定义提示文案复用。 */
    fun diagnosticLine(extra: String = ""): String =
        buildApiHttpDiagnosticLine(
            url = url,
            channel = channel,
            body = body,
            location = location,
            diagnostic = listOf(extra.trim(), diagnostic.trim()).filter { it.isNotBlank() }.joinToString(" · "),
        )
}

internal fun inferChannelFromUrl(url: String): String {
    if (url.isBlank()) return ""
    val host = parseUrlHost(url).lowercase()
    return when {
        host == "api.weibo.cn" || host.endsWith(".api.weibo.cn") -> "客户端"
        host == "m.weibo.cn" -> "移动端"
        host == "weibo.com" || host == "www.weibo.com" -> "桌面端"
        host == "api.weibo.com" || host == "rm.api.weibo.com" -> "桌面/消息"
        host.contains("visitor.passport") || host.contains("passport.weibo") -> "访客/通行证"
        host.contains("picupload") -> "图床"
        else -> ""
    }
}

private val SAFE_DIAGNOSTIC_QUERY_KEYS = listOf("relate", "type", "flow", "feature", "tab_type", "is_all")
private val SAFE_QUERY_VALUE_REGEX = Regex("^[a-zA-Z0-9_-]{1,20}$")
private val LONG_DIGITS_REGEX = Regex("\\d{7,}")
private val HTML_TITLE_REGEX = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

internal fun sanitizeContainerIdForDiagnostic(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    // 剥离搜索关键词等用户私有输入（如 100103type=1&q=xxx）
    val withoutQuery = trimmed
        .substringBefore("&q=")
        .substringBefore("?q=")
        .substringBefore("&keyword=")
        .substringBefore('#')
    val masked = when {
        withoutQuery.startsWith("100808") && withoutQuery.length > 10 -> {
            val suffix = withoutQuery.substringAfter("_-_", "")
            if (suffix.isNotEmpty()) "100808***_-_${suffix.take(20)}" else "100808***"
        }
        withoutQuery.length > 6 && withoutQuery.take(6).all(Char::isDigit) -> {
            val prefix = withoutQuery.take(6)
            val rest = withoutQuery.drop(6)
            val maskedRest = LONG_DIGITS_REGEX.replace(rest, "***")
            "$prefix$maskedRest"
        }
        else -> LONG_DIGITS_REGEX.replace(withoutQuery, "***")
    }
    return masked.take(36)
}

internal fun sanitizeLocationForDiagnostic(location: String?): String {
    val raw = location?.trim().orEmpty()
    if (raw.isEmpty()) return ""
    val host = parseUrlHost(raw)
    val path = com.cobo.app.platform.parseUrlPath(raw)
        .let { LONG_DIGITS_REGEX.replace(it, "***") }
        .take(48)
    return when {
        host.isNotBlank() && path.isNotBlank() -> "$host$path"
        host.isNotBlank() -> host
        else -> path.ifBlank { raw.substringBefore('?').take(48) }
    }
}

internal fun sanitizeEndpointForDiagnostic(url: String): String {
    if (url.isBlank()) return ""
    val host = parseUrlHost(url)
    val rawPath = com.cobo.app.platform.parseUrlPath(url)
    val path = LONG_DIGITS_REGEX.replace(rawPath, "***")
    val base = when {
        host.isNotBlank() && path.isNotBlank() -> "$host$path"
        host.isNotBlank() -> host
        else -> url.substringBefore('?').take(64)
    }
    val hints = ArrayList<String>(3)
    val cid = com.cobo.app.platform.parseUrlQueryParam(url, "containerid")
        ?.let(::sanitizeContainerIdForDiagnostic)
        .orEmpty()
    if (cid.isNotBlank()) hints.add("cid=$cid")
    for (key in SAFE_DIAGNOSTIC_QUERY_KEYS) {
        val value = com.cobo.app.platform.parseUrlQueryParam(url, key)?.trim().orEmpty()
        if (value.isNotEmpty() && SAFE_QUERY_VALUE_REGEX.matches(value)) {
            hints.add("$key=$value")
        }
        if (hints.size >= 3) break
    }
    return if (hints.isEmpty()) base else "$base(${hints.joinToString(",")})"
}

internal fun extractHttpJsonMessageAndCode(body: String): Pair<String, String> {
    val trimmed = body.trim()
    if (!trimmed.startsWith("{")) return "" to ""
    val json = runCatching { JSONObject(trimmed) }.getOrNull() ?: return "" to ""
    val dataObj = json.optJSONObject("data")
    val msg = listOf(
        json.str("errmsg"),
        json.str("error"),
        json.str("msg"),
        json.str("message"),
        dataObj?.str("msg").orEmpty(),
        dataObj?.str("message").orEmpty(),
    ).firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    val code = listOf(
        json.str("errno"),
        json.str("error_code"),
        json.str("code"),
        if (json.has("ok") && json.optInt("ok", 1) != 1) json.optInt("ok").toString() else "",
    ).firstOrNull { it.isNotBlank() && it != "0" }?.trim().orEmpty()
    return msg.take(64) to code.take(16)
}

internal fun summarizeHttpErrorBody(body: String, location: String? = null): String {
    val trimmed = body.trim()
    if (trimmed.isEmpty()) {
        val loc = sanitizeLocationForDiagnostic(location)
        return if (loc.isNotBlank()) "重定向至 $loc" else "空响应"
    }
    if (trimmed.startsWith("{")) {
        val (msg, code) = extractHttpJsonMessageAndCode(trimmed)
        return when {
            msg.isNotBlank() && code.isNotBlank() -> "$msg(errno=$code)"
            msg.isNotBlank() -> msg
            code.isNotBlank() -> "errno=$code"
            else -> "JSON(${trimmed.length}B)"
        }
    }
    val lower = trimmed.lowercase()
    val looksHtml = lower.startsWith("<!doctype") ||
        lower.startsWith("<html") ||
        lower.contains("<html") ||
        lower.contains("<head") ||
        lower.contains("<body") ||
        lower.contains("<title")
    if (looksHtml) {
        if (lower.contains("sina visitor system") ||
            lower.contains("passport.weibo") ||
            lower.contains("visitor.passport")
        ) {
            return "访客/通行证验证页"
        }
        if (lower.contains("captcha") ||
            lower.contains("geetest") ||
            lower.contains("安全验证") ||
            lower.contains("验证码")
        ) {
            return "安全验证拦截页"
        }
        val title = HTML_TITLE_REGEX.find(trimmed)
            ?.groupValues?.getOrNull(1)
            ?.replace(Regex("\\s+"), " ")
            ?.trim()
            ?.take(36)
            .orEmpty()
        return if (title.isNotBlank()) "HTML($title)" else "HTML页面(${trimmed.length}B)"
    }
    val plain = trimmed.replace(Regex("\\s+"), " ").take(64)
    return plain.ifBlank { "空响应" }
}

internal fun buildApiHttpDiagnosticLine(
    url: String,
    channel: String,
    body: String,
    location: String? = null,
    diagnostic: String = "",
): String {
    val extra = diagnostic.trim()
    if (extra.contains("尝试通道：")) return extra
    val parts = ArrayList<String>(4)
    if (extra.isNotBlank()) parts.add(extra)
    val ch = channel.ifBlank { inferChannelFromUrl(url) }
    val endpoint = sanitizeEndpointForDiagnostic(url)
    val target = listOf(ch, endpoint).filter { it.isNotBlank() }.joinToString(" ")
    if (target.isNotBlank()) parts.add(target)
    val hint = summarizeHttpErrorBody(body, location)
    if (hint.isNotBlank()) parts.add("响应：$hint")
    if (body.isNotBlank()) {
        val loc = sanitizeLocationForDiagnostic(location)
        if (loc.isNotBlank()) parts.add("跳转：$loc")
    }
    return parts.joinToString(" · ")
}

internal fun formatApiHttpErrorMessage(
    code: Int,
    body: String,
    url: String = "",
    channel: String = "",
    location: String? = null,
    diagnostic: String = "",
): String {
    val (jsonMsg, _) = extractHttpJsonMessageAndCode(body)
    val headline = when (code) {
        432 -> "微博触发风控拦截或登录凭证受限（HTTP 432），请稍后重试或重新登录"
        401 -> "登录态已失效（HTTP 401），请重新登录"
        403 -> "请求被微博拒绝（HTTP 403），可能是登录态失效或触发风控"
        418 -> "微博触发频率限制或安全拦截（HTTP 418），请稍后重试"
        429 -> "请求过于频繁（HTTP 429），请稍后再试"
        in 500..599 -> "微博服务器暂时异常（HTTP $code），请稍后重试"
        else -> if (jsonMsg.isNotBlank()) "$jsonMsg（HTTP $code）" else "请求失败（HTTP $code）"
    }
    val diag = buildApiHttpDiagnosticLine(
        url = url,
        channel = channel,
        body = body,
        location = location,
        diagnostic = diagnostic,
    )
    return if (diag.isNotBlank()) "$headline\n诊断：$diag" else headline
}

internal fun compactThrowableSummary(t: Throwable): String = when (t) {
    is ApiHttpException -> t.compactSummary()
    is ApiException -> {
        val firstLine = t.message.orEmpty().substringBefore('\n').trim().take(48)
        val errno = t.errno?.trim().orEmpty()
        when {
            errno.isNotBlank() && firstLine.isNotBlank() -> "$firstLine(errno=$errno)"
            errno.isNotBlank() -> "errno=$errno"
            firstLine.isNotBlank() -> firstLine
            else -> "请求失败"
        }
    }
    else -> {
        val firstLine = t.message.orEmpty().substringBefore('\n').trim().take(48)
        if (firstLine.isNotBlank()) "${t::class.simpleName ?: "Error"}($firstLine)"
        else (t::class.simpleName ?: "Error")
    }
}

internal fun enrichFallbackFailure(
    primary: Throwable,
    attempts: List<Pair<String, Throwable>>,
    loginMode: String? = null,
): Throwable {
    val mode = loginMode?.trim().orEmpty()
    if (attempts.size <= 1 && mode.isEmpty()) return primary
    val trail = if (attempts.size > 1) {
        "尝试通道：" + attempts.joinToString(" → ") { (label, err) ->
            val summary = compactThrowableSummary(err)
            if (summary.startsWith(label)) summary else "$label:$summary"
        }
    } else {
        ""
    }
    val diag = listOf(mode, trail).filter { it.isNotBlank() }.joinToString(" · ")
    if (diag.isBlank()) return primary
    return when (primary) {
        is ApiHttpException -> {
            val effectiveDiag = listOf(
                mode.takeIf { it.isNotEmpty() && !primary.diagnostic.contains(it) }.orEmpty(),
                trail,
            ).filter { it.isNotBlank() }.joinToString(" · ")
            if (effectiveDiag.isBlank()) primary else primary.withDiagnostic(effectiveDiag)
        }
        is ApiException -> {
            val base = primary.message.orEmpty().ifBlank { "请求失败" }
            val existingDiag = base.substringAfter("\n诊断：", "")
            val effectiveDiag = listOf(
                mode.takeIf { it.isNotEmpty() && !existingDiag.startsWith(it) }.orEmpty(),
                trail,
            ).filter { it.isNotBlank() }.joinToString(" · ")
            val nextMsg = when {
                effectiveDiag.isBlank() -> base
                base.contains("\n诊断：") -> "$base · $effectiveDiag"
                else -> "$base\n诊断：$effectiveDiag"
            }
            ApiException(nextMsg, primary.errno, primary, verifyUrl = primary.verifyUrl ?: extractRiskVerifyUrl(primary))
        }
        else -> {
            val base = primary.message.orEmpty().ifBlank { "加载失败" }
            ApiException("$base\n诊断：$diag", null, primary)
        }
    }
}

/** C13: 为单通道非 HTTP 异常补充渠道、脱敏接口路径与登录方式诊断上下文。 */
internal fun attachEndpointDiagnostic(
    err: Throwable,
    channel: String,
    url: String,
    loginMode: String = "",
): Throwable {
    if (err is ApiHttpException) return err.withDiagnostic(loginMode)
    val base = err.message.orEmpty().trim().ifBlank { "请求失败" }
    if (base.contains("\n诊断：")) return err
    val endpoint = sanitizeEndpointForDiagnostic(url)
    val target = listOf(channel.trim(), endpoint).filter { it.isNotBlank() }.joinToString(" ")
    val summary = compactThrowableSummary(err)
    val diag = listOf(
        loginMode.trim(),
        target,
        if (summary.isNotBlank()) "响应：$summary" else "",
    ).filter { it.isNotBlank() }.joinToString(" · ")
    if (diag.isBlank()) return err
    val errno = (err as? ApiException)?.errno
    val verifyUrl = (err as? ApiException)?.verifyUrl ?: extractRiskVerifyUrl(err)
    return ApiException("$base\n诊断：$diag", errno, err, verifyUrl = verifyUrl)
}

object Api {
    const val WEB_UA =
        "Mozilla/5.0 (Linux; Android 13; MI 9) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"

    const val DESKTOP_UA =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

    var cookieSink: ((String, List<String>, Boolean) -> Unit)? = null
        set(value) {
            field = value
            PlatformHttp.cookieSink = if (value == null) {
                null
            } else {
                { url, host, setCookies, hadAuth ->
                    if (CookieVault.isWeibo(host)) value(url, setCookies, hadAuth)
                }
            }
        }

    fun url(base: String, params: Map<String, String?> = emptyMap()): String = buildUrl(base, params)

    private fun weiboHeaders(
        cookie: String?,
        st: String? = null,
        includeOrigin: Boolean = false,
    ): Map<String, String> = buildMap {
        put("User-Agent", WEB_UA)
        put("Accept", "application/json")
        put("Referer", "https://m.weibo.cn/")
        if (includeOrigin) put("Origin", "https://m.weibo.cn")
        put("X-Requested-With", "XMLHttpRequest")
        put("MWeibo-Pwa", "1")
        if (!cookie.isNullOrBlank()) put("Cookie", cookie)
        if (!st.isNullOrBlank()) put("X-XSRF-TOKEN", st)
    }

    private fun parseJsonResponse(
        resp: PlatformHttpResponse,
        url: String,
        channel: String = "",
    ): Pair<JSONObject, List<String>> {
        val text = resp.bodyText
        if (!resp.isSuccessful) {
            throw ApiHttpException(
                code = resp.code,
                body = text,
                url = url,
                channel = channel,
                location = resp.location,
            )
        }
        if (text.isBlank()) throw ApiException("空响应")
        val json = runCatching { JSONObject(text) }.getOrElse { throw ApiException("响应不是 JSON") }
        return json to resp.setCookies
    }

    suspend fun get(url: String, cookie: String?, force: Boolean = false): JSONObject =
        withContext(ioDispatcher) {
            if (!force) {
                App.cache.read(url, cookie)?.let { return@withContext it }
            }
            val resp = PlatformHttp.get(url, headers = weiboHeaders(cookie))
            val json = parseJsonResponse(resp, url, "移动端").first
            if (json.optInt("ok", 1) == 1 && !json.has("errno")) {
                App.cache.write(url, cookie, json)
            }
            json
        }

    suspend fun getWithSt(url: String, cookie: String?, st: String?): JSONObject =
        withContext(ioDispatcher) {
            parseJsonResponse(PlatformHttp.get(url, headers = weiboHeaders(cookie, st)), url, "移动端").first
        }

    suspend fun getDesktop(
        url: String,
        cookie: String?,
        referer: String = "https://weibo.com/",
        xsrfToken: String? = null,
    ): JSONObject =
        withContext(ioDispatcher) {
            val headers = buildMap {
                put("User-Agent", DESKTOP_UA)
                put("Accept", "application/json, text/plain, */*")
                put("Referer", referer)
                put("X-Requested-With", "XMLHttpRequest")
                if (!cookie.isNullOrBlank()) put("Cookie", cookie)
                if (!xsrfToken.isNullOrBlank()) put("X-XSRF-TOKEN", xsrfToken)
            }
            parseJsonResponse(PlatformHttp.get(url, headers = headers), url, "桌面端").first
        }

    suspend fun postDesktopJson(
        url: String,
        jsonBody: String,
        cookie: String?,
        xsrfToken: String?,
    ): JSONObject = withContext(ioDispatcher) {
        val headers = buildMap {
            put("User-Agent", DESKTOP_UA)
            put("Accept", "application/json, text/plain, */*")
            put("Referer", "https://weibo.com/")
            put("Origin", "https://weibo.com")
            put("X-Requested-With", "XMLHttpRequest")
            if (!cookie.isNullOrBlank()) put("Cookie", cookie)
            if (!xsrfToken.isNullOrBlank()) put("X-XSRF-TOKEN", xsrfToken)
        }
        parseJsonResponse(PlatformHttp.postJson(url, jsonBody, headers), url, "桌面端").first
    }

    suspend fun postDesktopForm(
        url: String,
        form: Map<String, String>,
        cookie: String?,
        xsrfToken: String?,
        referer: String = "https://weibo.com/",
    ): JSONObject = withContext(ioDispatcher) {
        val headers = buildMap {
            put("User-Agent", DESKTOP_UA)
            put("Accept", "application/json, text/plain, */*")
            put("Referer", referer)
            put("Origin", "https://weibo.com")
            put("X-Requested-With", "XMLHttpRequest")
            if (!cookie.isNullOrBlank()) put("Cookie", cookie)
            if (!xsrfToken.isNullOrBlank()) put("X-XSRF-TOKEN", xsrfToken)
        }
        parseJsonResponse(PlatformHttp.postForm(url, form, headers), url, "桌面端").first
    }

    internal fun parseJsonObjectOrArray(text: String): JSONObject? {
        val trimmed = text.trimStart()
        return when {
            trimmed.startsWith("{") -> runCatching { JSONObject(trimmed) }.getOrNull()
            trimmed.startsWith("[") -> runCatching {
                JSONObject().put("items", JSONArray(trimmed))
            }.getOrNull()
            else -> null
        }
    }

    private fun parseWebImResponse(resp: PlatformHttpResponse, url: String): JSONObject {
        val text = resp.bodyText
        val trimmed = text.trimStart()
        if (trimmed.startsWith("{")) {
            runCatching { JSONObject(trimmed) }.getOrNull()?.let { return it }
        }
        if (!resp.isSuccessful) {
            throw ApiHttpException(
                code = resp.code,
                body = text,
                url = url,
                channel = "私信",
                location = resp.location,
            )
        }
        if (text.isBlank()) throw ApiException("空响应")
        return parseJsonObjectOrArray(text) ?: throw ApiException("响应不是 JSON")
    }

    suspend fun getWebIm(url: String, cookie: String?): JSONObject =
        withContext(ioDispatcher) {
            val headers = buildMap {
                put("User-Agent", DESKTOP_UA)
                put("Accept", "application/json, text/plain, */*")
                put("Referer", "https://api.weibo.com/chat/")
                put("Origin", "https://api.weibo.com")
                if (!cookie.isNullOrBlank()) put("Cookie", cookie)
            }
            parseWebImResponse(PlatformHttp.get(url, headers = headers), url)
        }

    suspend fun getWebImText(url: String, cookie: String?): String =
        withContext(ioDispatcher) {
            val headers = buildMap {
                put("User-Agent", DESKTOP_UA)
                put("Accept", "application/json, text/plain, */*")
                put("Referer", "https://api.weibo.com/chat/")
                put("Origin", "https://api.weibo.com")
                if (!cookie.isNullOrBlank()) put("Cookie", cookie)
            }
            val resp = PlatformHttp.get(url, headers = headers)
            if (!resp.isSuccessful) {
                throw ApiHttpException(
                    code = resp.code,
                    body = resp.bodyText,
                    url = url,
                    channel = "私信",
                    location = resp.location,
                )
            }
            resp.bodyText
        }

    suspend fun postWebIm(url: String, form: Map<String, String>, cookie: String?): JSONObject =
        withContext(ioDispatcher) {
            val headers = buildMap {
                put("User-Agent", DESKTOP_UA)
                put("Accept", "application/json, text/plain, */*")
                put("Referer", "https://api.weibo.com/chat/")
                put("Origin", "https://api.weibo.com")
                if (!cookie.isNullOrBlank()) put("Cookie", cookie)
            }
            parseWebImResponse(PlatformHttp.postForm(url, form, headers), url)
        }

    suspend fun uploadWebIm(
        url: String,
        cookie: String?,
        fields: Map<String, String> = emptyMap(),
        fileField: String,
        fileName: String,
        fileBytes: ByteArray,
        fileMime: String,
    ): JSONObject = withContext(ioDispatcher) {
        val headers = buildMap {
            put("User-Agent", DESKTOP_UA)
            put("Accept", "application/json, text/plain, */*")
            put("Referer", "https://api.weibo.com/chat/")
            put("Origin", "https://api.weibo.com")
            if (!cookie.isNullOrBlank()) put("Cookie", cookie)
        }
        parseWebImResponse(
            PlatformHttp.postMultipart(
                url = url,
                fields = fields,
                fileField = fileField,
                fileName = fileName,
                fileBytes = fileBytes,
                fileMime = fileMime,
                headers = headers,
            ),
            url,
        )
    }

    suspend fun uploadDesktopPic(
        bytes: ByteArray,
        uid: String,
        rawMd5: String,
        mime: String,
        cookie: String,
    ): JSONObject = withContext(ioDispatcher) {
        val target = url(
            "https://picupload.weibo.com/interface/upload.php",
            linkedMapOf(
                "file_source" to "1",
                "cs" to crc32Value(bytes).toString(),
                "ent" to "miniblog",
                "appid" to "339644097",
                "uid" to uid,
                "raw_md5" to rawMd5,
                "ori" to "1",
                "data" to "1",
            ),
        )
        val headers = mapOf(
            "User-Agent" to DESKTOP_UA,
            "Referer" to "https://weibo.com/",
            "Origin" to "https://weibo.com",
            "Cookie" to cookie,
        )
        parseJsonResponse(PlatformHttp.postBytes(target, bytes, mime, headers), target, "图床").first
    }

    suspend fun post(
        url: String,
        form: Map<String, String>,
        cookie: String?,
        st: String?,
    ): JSONObject = withContext(ioDispatcher) {
        parseJsonResponse(PlatformHttp.postForm(url, form, weiboHeaders(cookie, st, includeOrigin = true)), url, "移动端").first
    }

    suspend fun getHtml(url: String, cookie: String?, desktop: Boolean = false): String =
        withContext(ioDispatcher) {
            val headers = buildMap {
                put("User-Agent", if (desktop) DESKTOP_UA else WEB_UA)
                put("Referer", if (desktop) "https://weibo.com/" else "https://m.weibo.cn/")
                if (!cookie.isNullOrBlank()) put("Cookie", cookie)
            }
            val resp = PlatformHttp.get(url, headers = headers)
            if (!resp.isSuccessful) {
                throw ApiHttpException(
                    code = resp.code,
                    body = resp.bodyText,
                    url = url,
                    channel = if (desktop) "桌面端" else "移动端",
                    location = resp.location,
                )
            }
            resp.bodyText
        }

    suspend fun resolveRedirect(
        url: String,
        cookie: String?,
        cookieForHost: ((String) -> String?)? = null,
    ): String = withContext(ioDispatcher) {
        var current = com.cobo.app.ui.unwrapSinaUrl(url) ?: url
        repeat(6) {
            if (!current.startsWith("http://", ignoreCase = true) &&
                !current.startsWith("https://", ignoreCase = true)
            ) {
                return@withContext current
            }
            if (superTopicId(current) != null) return@withContext current
            val next = runCatching {
                val host = parseUrlHost(current)
                val isDesktopHost = host == "weibo.com" || host.endsWith(".weibo.com")
                val effectiveCookie = cookieForHost?.invoke(host) ?: cookie
                val headers = buildMap {
                    put("User-Agent", if (isDesktopHost) DESKTOP_UA else WEB_UA)
                    if (!effectiveCookie.isNullOrBlank() && CookieVault.isWeibo(host)) {
                        put("Cookie", effectiveCookie)
                    }
                }
                val resp = PlatformHttp.get(current, headers = headers, followRedirects = false)
                val location = resp.location?.trim().orEmpty()
                if (location.isEmpty()) return@runCatching null
                val resolvedLocation = resolveRelativeUrl(current, location)
                if (resolvedLocation.contains("passport.weibo.com/visitor/", ignoreCase = true) ||
                    resolvedLocation.contains("visitor.passport.weibo.cn/", ignoreCase = true)
                ) {
                    return@withContext current
                }
                com.cobo.app.ui.unwrapSinaUrl(resolvedLocation) ?: resolvedLocation
            }.getOrNull() ?: return@withContext current
            if (next == current) return@withContext current
            current = next
        }
        current
    }

    suspend fun postVote(
        url: String,
        form: Map<String, String>,
        cookie: String?,
        referer: String,
    ): JSONObject = withContext(ioDispatcher) {
        val headers = buildMap {
            put("User-Agent", WEB_UA)
            put("Referer", referer)
            put("X-Requested-With", "XMLHttpRequest")
            if (!cookie.isNullOrBlank()) put("Cookie", cookie)
        }
        parseJsonResponse(PlatformHttp.postForm(url, form, headers), url, "移动端").first
    }

    suspend fun upload(
        url: String,
        bytes: ByteArray,
        fileName: String,
        mime: String,
        cookie: String?,
        st: String?,
        field: String = "pic",
        extra: Map<String, String> = emptyMap(),
    ): JSONObject = withContext(ioDispatcher) {
        val fields = linkedMapOf("st" to st.orEmpty())
        fields.putAll(extra)
        parseJsonResponse(
            PlatformHttp.postMultipart(
                url = url,
                fields = fields,
                fileField = field,
                fileName = fileName,
                fileBytes = bytes,
                fileMime = mime,
                headers = weiboHeaders(cookie, st, includeOrigin = true),
            ),
            url,
            "移动端",
        ).first
    }

    suspend fun genVisitor(): String = withContext(ioDispatcher) {
        val target = "https://visitor.passport.weibo.cn/visitor/genvisitor2"
        val resp = PlatformHttp.postForm(
            url = target,
            form = mapOf(
                "cb" to "visitor_gray_callback",
                "tid" to "",
                "from" to "weibo",
            ),
            headers = mapOf(
                "User-Agent" to WEB_UA,
                "Referer" to "https://m.weibo.cn/",
            ),
        )
        if (!resp.isSuccessful) {
            throw ApiHttpException(
                code = resp.code,
                body = resp.bodyText,
                url = target,
                channel = "访客",
                location = resp.location,
            )
        }
        val json = resp.bodyText.substringAfter('(', "").substringBeforeLast(')', "")
        val data = runCatching { JSONObject(json).optJSONObject("data") }.getOrNull()
        val sub = data?.str("sub").orEmpty()
        val subp = data?.str("subp").orEmpty()
        if (sub.isBlank()) throw ApiException("领取访客身份失败")
        if (subp.isBlank()) "SUB=$sub" else "SUB=$sub; SUBP=$subp"
    }

    fun jsonRequestUrl(base: String, params: Map<String, String?> = emptyMap()) = url(base, params)

    fun clientUa(protocol: WeiboClientProtocol = WeiboClientProtocol.V16): String =
        "${platformDeviceManufacturer()}-${platformDeviceModel()}__weibo__${protocol.versionName}__android__android${protocol.uaAndroidRelease}"

    fun clientHeaderUa(protocol: WeiboClientProtocol = WeiboClientProtocol.V16): String =
        "${platformDeviceModel()}_${platformOsVersion()}_weibo_${protocol.versionName}_android"

    fun deviceName(): String = "${platformDeviceManufacturer()}-${platformDeviceModel()}"

    fun oldWm(): String = "3333_1001"

    fun androidId(): String = platformDeviceId()

    fun networkType(): String = platformNetworkType()

    suspend fun containerPost(
        path: String,
        query: Map<String, String?>,
        form: Map<String, String>,
        cookie: String? = null,
        ua: String? = null,
    ): JSONObject = containerPostFull(path, query, form, cookie, ua).first

    suspend fun containerPostFull(
        path: String,
        query: Map<String, String?>,
        form: Map<String, String>,
        cookie: String? = null,
        ua: String? = null,
    ): Pair<JSONObject, List<String>> = withContext(ioDispatcher) {
        val target = url("https://api.weibo.cn/2/$path", query)
        val headers = buildMap {
            put("Referer", "https://m.weibo.cn/")
            if (!ua.isNullOrBlank()) put("User-Agent", ua)
            if (!cookie.isNullOrBlank()) put("Cookie", cookie)
        }
        parseJsonResponse(PlatformHttp.postForm(target, form, headers), target, "客户端")
    }

    data class ContainerResponse(
        val json: JSONObject,
        val setCookie: List<String>,
        val xValidator: String? = null,
        val httpCode: Int = 200,
    )

    private fun containerHeaders(headers: Map<String, String>, ua: String): Map<String, String> = buildMap {
        if (ua.isNotBlank()) put("User-Agent", ua)
        headers.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
    }

    private fun parseContainerShare(resp: PlatformHttpResponse, url: String): ContainerResponse {
        val text = resp.bodyText
        val xValidator = resp.header("X-Validator")?.takeIf { it.isNotBlank() }
        val trimmed = text.trimStart()
        if (trimmed.startsWith("{")) {
            val json = runCatching { JSONObject(trimmed) }.getOrNull()
            if (json != null) return ContainerResponse(json, resp.setCookies, xValidator, resp.code)
        }
        if (!resp.isSuccessful) {
            throw ApiHttpException(
                code = resp.code,
                body = text,
                url = url,
                channel = "客户端",
                location = resp.location,
            )
        }
        if (text.isBlank()) throw ApiException("空响应")
        val parsed = parseJsonObjectOrArray(text)
            ?: throw ApiException("响应不是 JSON")
        return ContainerResponse(parsed, resp.setCookies, xValidator, resp.code)
    }

    suspend fun containerGetShare(
        path: String,
        query: Map<String, String?>,
        headers: Map<String, String> = emptyMap(),
        ua: String = clientHeaderUa(),
    ): ContainerResponse = withContext(ioDispatcher) {
        val target = url("https://api.weibo.cn/2/$path", query)
        parseContainerShare(PlatformHttp.get(target, headers = containerHeaders(headers, ua)), target)
    }

    suspend fun containerGetRawShare(
        path: String,
        query: Map<String, String?>,
        headers: Map<String, String> = emptyMap(),
        ua: String = clientHeaderUa(),
    ): Pair<String, String?> = withContext(ioDispatcher) {
        val target = url("https://api.weibo.cn/2/$path", query)
        val resp = PlatformHttp.get(target, headers = containerHeaders(headers, ua))
        val xValidator = resp.header("X-Validator")?.takeIf { it.isNotBlank() }
        if (!resp.isSuccessful) {
            throw ApiHttpException(
                code = resp.code,
                body = resp.bodyText,
                url = target,
                channel = "客户端",
                location = resp.location,
            )
        }
        resp.bodyText to xValidator
    }

    suspend fun containerPostShare(
        path: String,
        query: Map<String, String?>,
        form: Map<String, String>,
        headers: Map<String, String> = emptyMap(),
        ua: String = clientHeaderUa(),
        multipart: Boolean = false,
    ): ContainerResponse = withContext(ioDispatcher) {
        val target = url("https://api.weibo.cn/2/$path", query)
        val hdrs = containerHeaders(headers, ua)
        val resp = if (multipart) {
            PlatformHttp.postMultipart(target, fields = form, headers = hdrs)
        } else {
            PlatformHttp.postForm(target, form = form, headers = hdrs)
        }
        parseContainerShare(resp, target)
    }

    suspend fun containerPostFileShare(
        path: String,
        query: Map<String, String?>,
        form: Map<String, String>,
        fileField: String,
        fileName: String,
        bytes: ByteArray,
        mimeType: String = "image/jpeg",
        headers: Map<String, String> = emptyMap(),
        ua: String = clientHeaderUa(),
    ): ContainerResponse = withContext(ioDispatcher) {
        val target = url("https://api.weibo.cn/2/$path", query)
        val resp = PlatformHttp.postMultipart(
            url = target,
            fields = form,
            fileField = fileField,
            fileName = fileName,
            fileBytes = bytes,
            fileMime = mimeType,
            headers = containerHeaders(headers, ua),
        )
        parseContainerShare(resp, target)
    }

    suspend fun containerUrlGetShare(
        fullUrl: String,
        query: Map<String, String?>,
        headers: Map<String, String> = emptyMap(),
        ua: String = clientHeaderUa(),
    ): ContainerResponse = withContext(ioDispatcher) {
        val target = url(fullUrl, query)
        parseContainerShare(PlatformHttp.get(target, headers = containerHeaders(headers, ua)), target)
    }

    suspend fun containerUrlPostBytesShare(
        fullUrl: String,
        query: Map<String, String?>,
        bytes: ByteArray,
        contentType: String = "application/octet-stream",
        headers: Map<String, String> = emptyMap(),
        ua: String = clientHeaderUa(),
    ): ContainerResponse = withContext(ioDispatcher) {
        val target = url(fullUrl, query)
        parseContainerShare(PlatformHttp.postBytes(target, bytes, contentType, containerHeaders(headers, ua)), target)
    }
}
