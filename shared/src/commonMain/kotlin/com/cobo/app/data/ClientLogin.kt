package com.cobo.app.data

import com.cobo.app.platform.putIfAbsent

import com.cobo.app.App
import com.cobo.app.platform.md5Hex as platformMd5Hex
import com.cobo.app.platform.platformDeviceManufacturer
import com.cobo.app.platform.platformDeviceModel
import com.cobo.app.platform.platformOsVersion
import com.cobo.app.platform.platformScreenSizePx
import com.cobo.app.platform.randomUuid
import com.cobo.app.platform.rsaEncryptPkcs1Base64
import kotlin.concurrent.Volatile
import com.cobo.app.json.JSONObject

/**
 * 微博客户端（16.12.2 / `10GC295010`，并向后兼容存量 `10B6395010` 会话）登录与长期续签实现：
 * - 第一步：`u` + RSA(`p`) + `s`（16.12.2 使用 v3 签名算法）调 `POST /2/account/login`；
 * - 若触发登录保护（`-1007`）：调 `account/login_smsverify` 下发一次短信，再用 `smsverifycode` 复提 `account/login`；
 * - 也兼容 `-1005` 图形验证码与 `errurl`/`error_url`（`loginWithALT` JSBridge -> `alt`），以及直接手机号短信登录；
 * - 成功后持久化 `gsid`、`clientFrom` 与四域 Cookie 表，后台每 6 小时静默换新 Cookie。
 */
object ClientLogin {

    const val FROM = WeiboClientProtocol.FROM_V16
    const val LEGACY_FROM = WeiboClientProtocol.FROM_LEGACY_V11
    const val FALLBACK_SMS_FROM = "1885396090"
    private val SEND_CHANNELS = listOf(FROM, FALLBACK_SMS_FROM, "10EA095060", LEGACY_FROM)
    private val REFRESH_CHANNELS = listOf(FROM, LEGACY_FROM, FALLBACK_SMS_FROM)
    private val RETRYABLE_CHANNEL_ERRNOS = setOf(8513, 8517, 8599, -105)

    private const val SKIN = "default"
    private const val V_F = "2"
    private const val SHARE_APPKEY = "7501641714"
    private const val SHARE_KEY_HASH = "18da2bf10352443a00a5e046d9fca6bd"

    internal const val RSA_LOGIN_PUBKEY =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQC46y69c1rmEk6btBLCPgxJ" +
            "kCxdDcAH9k7kBLffgG1KWqUErjdv+aMkEZmBaprEW846YEwBn60gyBih3KU518fL3F+sv2b6xEeOxgjWO+NPgSWmT3q1up95HmmLHlgVwqTKqRUHd8+Tr43D5h+J8T69etX0YNdT5ACvm+Ar0HdarwIDAQAB"

    private const val RSA_AID_PUBKEY =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDHHM0Fi2Z6+QYKXqFUX2Cy6AaW" +
            "q3cPi+GSn9oeAwQbPZR75JB7Netm0HtBVVbtPhzT7UO2p1JhFUKWqrqoYuAjkgMVPmA0sFrQohns5EE44Y86XQopD4ZO+dE5KjUZFE6vrPO3rWW3np2BqlgKpjnYZri6TJApmIpGcQg9/G/3zQIDAQAB"

    @Volatile
    private var smsChannel: String = FROM

    @Volatile
    private var xValidator: String = ""

    @Volatile
    private var xValidatorLoaded: Boolean = false

    @Volatile
    private var cachedV16Visitor: V16VisitorSession? = null

    data class V16VisitorSession(
        val uid: String,
        val gsid: String,
        val aid: String,
    )

    data class Result(
        val uid: String,
        val gsid: String,
        val sut: String,
        val cookie: String,
        val accessToken: String,
        val expires: Long,
        /** 服务端按域名下发的 cookie 表。 */
        val cookies: Map<String, String> = emptyMap(),
        /** 签发该 `gsid` 的客户端渠道号（如 `10GC295010`）。 */
        val clientFrom: String = FROM,
    )

    data class VerifyPhone(
        val phone: String,
        val code: String,
    )

    data class CaptchaChallenge(
        val picUrl: String,
        val cpt: String,
        val entry: String,
        val message: String,
    )

    data class SafetyChallenge(
        val retcode: String,
        val phones: List<VerifyPhone>,
        val message: String,
    )

    data class SafetySmsSent(
        val number: String,
        val message: String,
    )

    sealed interface Outcome {
        data class Success(val result: Result) : Outcome
        data class Captcha(val challenge: CaptchaChallenge) : Outcome
        data class SafetyVerify(val challenge: SafetyChallenge) : Outcome
        data class WebVerify(val url: String, val message: String) : Outcome
    }

    internal sealed interface ParsedResponse {
        data class Done(val result: Result) : ParsedResponse
        data class Challenge(val outcome: Outcome) : ParsedResponse
    }

    /** 账号（手机号/邮箱）+ 密码首步登录，默认走新版 16.12.2 客户端通道。 */
    suspend fun loginWithPassword(
        account: String,
        password: String,
        cpt: String? = null,
        cptCode: String? = null,
        alt: String? = null,
    ): Outcome {
        val protocol = WeiboClientProtocol.V16
        val aid = ensureAid(protocol)
        val query = linkedMapOf<String, String?>()
        if (!alt.isNullOrBlank()) {
            query["alt"] = alt
        } else {
            query["s"] = signInfo(account + password, protocol.from)
            query["u"] = account
            query["p"] = encryptPassword(password)
        }
        val iVal = iValue()
        if (iVal.isNotBlank()) query["i"] = iVal
        if (!cpt.isNullOrBlank() && !cptCode.isNullOrBlank()) {
            query["cpt"] = cpt
            query["cptcode"] = cptCode
        }
        putCommonParams(query, protocol)
        val resp = signedPost("account/login", query, commonFormParams(), aid, protocol)
        val parsed = parseResponse(resp.json, resp.setCookie, protocol.from)
        return resolveOutcome(parsed, protocol.from)
    }

    /** 登录保护（`-1007`）发送短信验证码，`account/login_smsverify`。 */
    suspend fun sendSafetyVerifyCode(phone: VerifyPhone, retcode: String): SafetySmsSent {
        val protocol = WeiboClientProtocol.V16
        val aid = ensureAid(protocol)
        val i = iValue()
        val query = linkedMapOf<String, String?>(
            "c" to "android",
            "from" to protocol.from,
            "i" to i,
            "phone" to phone.phone,
            "retcode" to retcode,
            "code" to phone.code,
        )
        putCommonParams(query, protocol)
        val form = linkedMapOf(
            "phone" to phone.phone,
            "retcode" to retcode,
            "code" to phone.code,
        )
        val resp = signedPost("account/login_smsverify", query, form, aid, protocol)
        val errno = errorCode(resp.json)
        if (errno != null && errno != "0") {
            throw ApiException(errorMessage(resp.json), errno)
        }
        val number = resp.json.optString("number").ifBlank { phone.phone }
        val msg = resp.json.optString("msg").ifBlank { "验证码已发送" }
        return SafetySmsSent(number = number, message = msg)
    }

    /** 登录保护（`-1007`）回填短信验证码。 */
    suspend fun submitSafetyVerifyCode(
        account: String,
        password: String,
        phone: VerifyPhone,
        retcode: String,
        number: String,
        smsCode: String,
    ): Outcome {
        val protocol = WeiboClientProtocol.V16
        val aid = ensureAid(protocol)
        val query = linkedMapOf<String, String?>(
            "c" to "android",
            "from" to protocol.from,
            "i" to iValue(),
            "u" to account,
            "p" to encryptPassword(password),
            "s" to signInfo(account + password, protocol.from),
            "phone" to phone.phone,
            "number" to number,
            "code" to phone.code,
            "retcode" to retcode,
            "smsverifycode" to smsCode,
        )
        putCommonParams(query, protocol)
        val resp = signedPost("account/login", query, commonFormParams(), aid, protocol)
        val parsed = parseResponse(resp.json, resp.setCookie, protocol.from)
        return resolveOutcome(parsed, protocol.from)
    }

    /** 兜底通道：直接发手机号短信验证码（不输密码）。 */
    suspend fun sendCode(phone: String, area: String = "") {
        var failure: Exception? = null
        val reqPhone = if (area.isBlank() || area == "86" || area == "0086") phone else "$area$phone"
        val reqArea = if (area == "86") "" else area
        for (from in SEND_CHANNELS) {
            val protocol = WeiboClientProtocol.forFrom(from)
            val aid = ensureAid(protocol)
            val query = linkedMapOf<String, String?>(
                "c" to "android",
                "from" to protocol.from,
            )
            putCommonParams(query, protocol)
            query["phone"] = reqPhone
            query["area"] = reqArea
            query["getuser"] = "1"
            query["getoauth"] = "1"
            query["getcookie"] = "1"
            val form = linkedMapOf(
                "aid" to aid,
                "pwd" to "",
                "flag" to "1",
                "phone" to reqPhone,
            )
            val resp = try {
                signedPost("account/login_sendcode", query, form, aid, protocol)
            } catch (e: Exception) {
                failure = e
                continue
            }
            val root = resp.json
            val sendsms = root.optBoolean("sendsms", false)
            val errno = errorCode(root)?.toIntOrNull() ?: 0
            if (sendsms) {
                smsChannel = protocol.from
                return
            }
            if (errno !in RETRYABLE_CHANNEL_ERRNOS) throw ApiException(errorMessage(root), errno.toString())
            failure = ApiException(errorMessage(root), errno.toString())
        }
        throw failure ?: ApiException("验证码发送失败")
    }

    /** 兜底通道：直接用短信验证码完成登录。 */
    suspend fun verify(phone: String, area: String = "", code: String): Result {
        val protocol = WeiboClientProtocol.forFrom(smsChannel)
        val aid = ensureAid(protocol)
        val reqPhone = if (area.isBlank() || area == "86" || area == "0086") phone else "$area$phone"
        val reqArea = if (area == "86") "" else area
        val query = linkedMapOf<String, String?>(
            "c" to "android",
            "from" to protocol.from,
            "i" to iValue(),
            "phone" to reqPhone,
            "number" to reqPhone,
            "code" to reqArea,
            "smscode" to code,
        )
        putCommonParams(query, protocol)
        val resp = signedPost("account/login", query, commonFormParams(), aid, protocol)
        val parsed = parseResponse(resp.json, resp.setCookie, protocol.from)
        return when (val out = resolveOutcome(parsed, protocol.from)) {
            is Outcome.Success -> out.result
            is Outcome.Captcha -> throw ApiException(out.challenge.message)
            is Outcome.SafetyVerify -> throw ApiException(out.challenge.message)
            is Outcome.WebVerify -> throw ApiException(out.message)
        }
    }

    internal fun buildRefreshChannels(clientFrom: String): List<String> {
        val preferred = WeiboClientProtocol.resolveSessionProtocol(clientFrom).from
        val out = LinkedHashSet<String>()
        out.add(preferred)
        REFRESH_CHANNELS.forEach(out::add)
        return out.toList()
    }

    /**
     * 用现存 `gsid` 换一份全新四域 Cookie；优先沿用签发该 `gsid` 的协议渠道，
     * 避免存量 11.6.3 会话与新版 16.12.2 会话跨渠道续签报错。
     */
    suspend fun refresh(
        uid: String,
        gsid: String,
        clientFrom: String = "",
        channels: List<String> = buildRefreshChannels(clientFrom),
    ): Result {
        var failure: Exception? = null
        for (from in channels) {
            val protocol = WeiboClientProtocol.forFrom(from)
            val aid = ensureAid(protocol)
            val s = signInfo(uid, protocol.from)
            val query = linkedMapOf<String, String?>(
                "c" to "android",
                "s" to s,
                "i" to iValue(),
                "gsid" to gsid,
                "uid" to uid,
            )
            putCommonParams(query, protocol)
            val resp = signedPost("account/login", query, commonFormParams(), aid, protocol)
            val root = resp.json
            val errno = errorCode(root)?.toIntOrNull() ?: 0
            val parsed = if (errno == 0) parse(root, resp.setCookie, protocol.from) else null
            if (errno != 0) {
                val err = ApiException(errorMessage(root), errno.toString())
                if (errno == -105 || errno == 8599) {
                    failure = err
                    continue
                }
                throw err
            }
            if (parsed != null && parsed.cookie.isNotBlank()) return parsed
            failure = ApiException("续签响应缺少 Cookie")
        }
        throw failure ?: ApiException("续签失败")
    }

    private suspend fun resolveOutcome(parsed: ParsedResponse, clientFrom: String): Outcome = when (parsed) {
        is ParsedResponse.Challenge -> parsed.outcome
        is ParsedResponse.Done -> {
            val res = parsed.result
            if (res.cookie.isBlank() && res.gsid.isNotBlank() && res.uid.isNotBlank()) {
                val refreshed = refresh(res.uid, res.gsid, clientFrom = clientFrom)
                Outcome.Success(
                    refreshed.copy(
                        uid = refreshed.uid.ifBlank { res.uid },
                        gsid = refreshed.gsid.ifBlank { res.gsid },
                        sut = refreshed.sut.ifBlank { res.sut },
                        accessToken = refreshed.accessToken.ifBlank { res.accessToken },
                        expires = if (refreshed.expires > 0L) refreshed.expires else res.expires,
                        clientFrom = refreshed.clientFrom.ifBlank { clientFrom },
                    ),
                )
            } else {
                Outcome.Success(res)
            }
        }
    }

    private suspend fun requestGuestLogin(protocol: WeiboClientProtocol): JSONObject {
        val did = App.store.clientDid()
        val checkToken = md5Hex("/$did/obiew")
        val (screenW, screenH) = platformScreenSizePx()
        val sdkUa = "${platformDeviceManufacturer()}-${platformDeviceModel()}__weibosdk__0041005000__android__android${protocol.uaAndroidRelease}"
        val mfpJson = JSONObject()
            .put("1", "Android ${protocol.uaAndroidRelease}")
            .apply {
                val aidStr = Api.androidId()
                if (aidStr.isNotBlank()) put("10", aidStr)
            }
            .put("13", "arm64-v8a")
            .put("14", platformDeviceModel())
            .put("15", "137438953472")
            .put("16", "${screenW}*${screenH}")
            .put("17", "<unknown ssid>")
            .put("18", platformDeviceManufacturer())
            .put("19", Api.networkType())
            .put("20", sdkUa)
            .toString()
        val mfp = "01" + encryptRsaBase64(mfpJson.encodeToByteArray(), RSA_AID_PUBKEY)
        val query = linkedMapOf<String, String?>()
        putCommonParams(query, protocol)
        query["s"] = signInfo("", protocol.from)
        val iVal = iValue()
        if (iVal.isNotBlank()) query["i"] = iVal
        val form = linkedMapOf(
            "did" to did,
            "device_name" to Api.deviceName(),
            "checktoken" to checkToken,
            "key_hash" to SHARE_KEY_HASH,
            "appkey" to SHARE_APPKEY,
            "mfp" to mfp,
            "packagename" to "com.sina.weibo",
        )
        val resp = signedPost("guest/login", query, form, aid = "", protocol = protocol)
        return resp.json
    }

    /** 按协议版本向 `guest/login` 领取一次 `aid` 并落盘复用。 */
    internal suspend fun ensureAid(protocol: WeiboClientProtocol = WeiboClientProtocol.V16): String {
        val cached = App.store.clientAid(protocol.from)
        if (cached.isNotBlank()) return cached
        return runCatching {
            val json = requestGuestLogin(protocol)
            val aid = json.optString("aid")
            if (aid.isNotBlank()) App.store.saveClientAid(aid, protocol.from)
            if (protocol.isV16) {
                val uid = json.optString("uid")
                val gsid = json.optString("gsid")
                if (uid.isNotBlank() && gsid.isNotBlank() && aid.isNotBlank()) {
                    cachedV16Visitor = V16VisitorSession(uid = uid, gsid = gsid, aid = aid)
                }
            }
            aid
        }.getOrDefault("")
    }

    /**
     * 获取可复用的 16.12.2 访客会话（用于 `232992` 等仅对 16.12.2 放行的公开只读容器，
     * 使存量 11.6.3 登录、网页登录与游客模式均可无感拉取）。
     */
    internal suspend fun ensureV16Visitor(forceRefresh: Boolean = false): V16VisitorSession {
        if (!forceRefresh) {
            cachedV16Visitor?.let { return it }
        }
        val json = requestGuestLogin(WeiboClientProtocol.V16)
        val errno = errorCode(json)
        if (errno != null) throw ApiException(errorMessage(json), errno)
        val uid = json.optString("uid")
        val gsid = json.optString("gsid")
        val aid = json.optString("aid").ifBlank { App.store.clientAid(FROM) }
        if (uid.isBlank() || gsid.isBlank()) throw ApiException("初始化 16.12.2 访客会话失败")
        if (aid.isNotBlank()) App.store.saveClientAid(aid, FROM)
        return V16VisitorSession(uid = uid, gsid = gsid, aid = aid).also { cachedV16Visitor = it }
    }

    internal fun clearV16Visitor() {
        cachedV16Visitor = null
    }

    private suspend fun signedPost(
        path: String,
        query: LinkedHashMap<String, String?>,
        form: Map<String, String>,
        aid: String,
        protocol: WeiboClientProtocol = WeiboClientProtocol.V16,
    ): Api.ContainerResponse {
        signQuery(path, query, aid)
        val headers = validatorHeaders(App.repo.session?.uid.orEmpty())
        val resp = Api.containerPostShare(path, query, form, headers, ua = Api.clientHeaderUa(protocol))
        recordValidator(resp.xValidator)
        return resp
    }

    internal fun signQuery(
        path: String,
        query: LinkedHashMap<String, String?>,
        aid: String,
    ) {
        if (aid.isNotBlank() && !query.containsKey("aid")) {
            query["aid"] = aid
        }
        val unsignedUrl = Api.url("https://api.weibo.cn/2/$path", query)
        val slash = unsignedUrl.indexOf('/', 9)
        if (slash >= 0) {
            val cum = WeiboNative.cumFrom(unsignedUrl.substring(slash))
            if (!cum.isNullOrBlank()) query["cum"] = cum
        }
    }

    internal fun validatorHeaders(uid: String): LinkedHashMap<String, String> {
        val headers = LinkedHashMap<String, String>()
        if (!xValidatorLoaded) {
            xValidatorLoaded = true
            if (xValidator.isBlank()) {
                val persisted = runCatching { App.store.clientValidator() }.getOrDefault("")
                if (persisted.isNotBlank()) xValidator = persisted
            }
        }
        val validator = xValidator
        if (validator.isNotBlank()) {
            headers["X-Log-Uid"] = uid
            headers["X-Sessionid"] = randomUuid()
            headers["X-Validator"] = validator
        }
        return headers
    }

    internal fun recordValidator(value: String?) {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isNotBlank()) {
            xValidatorLoaded = true
            if (trimmed != xValidator) {
                xValidator = trimmed
                runCatching { App.store.saveClientValidator(trimmed) }
            }
        }
    }

    internal fun resetValidator() {
        xValidator = ""
        xValidatorLoaded = false
    }

    internal fun putCommonParams(
        query: LinkedHashMap<String, String?>,
        protocol: WeiboClientProtocol = WeiboClientProtocol.V16,
        uaOverride: String? = null,
    ) {
        query.putIfAbsent("lang", "zh_CN")
        query.putIfAbsent("networktype", Api.networkType())
        query.putIfAbsent("c", "android")
        query["from"] = protocol.from
        query.putIfAbsent("wm", protocol.wm)
        query.putIfAbsent("oldwm", Api.oldWm())
        query.putIfAbsent("ua", uaOverride?.takeIf { it.isNotBlank() } ?: Api.clientUa(protocol))
        query.putIfAbsent("v_p", protocol.vP)
        query.putIfAbsent("android_id", Api.androidId())
        query.putIfAbsent("wb_version", protocol.wbVersion)
        query.putIfAbsent("skin", SKIN)
        query.putIfAbsent("v_f", V_F)
    }

    internal fun putCommonParams(query: LinkedHashMap<String, String?>, from: String) {
        putCommonParams(query, WeiboClientProtocol.forFrom(from))
    }

    private fun commonFormParams(): Map<String, String> = linkedMapOf(
        "getuser" to "1",
        "getoauth" to "1",
        "getcookie" to "1",
        "device_name" to Api.deviceName(),
    )

    internal fun signInfo(info: String, from: String = FROM): String =
        WeiboNative.s(info, from) ?: WeiboSign.s(info, from)

    internal fun iValue(): String = WeiboNative.i().orEmpty()

    internal fun encryptPassword(password: String): String =
        encryptRsaBase64(password.encodeToByteArray(), RSA_LOGIN_PUBKEY)

    internal fun encryptRsaBase64(plain: ByteArray, publicKeyBase64: String): String =
        rsaEncryptPkcs1Base64(plain, publicKeyBase64)

    internal fun parseResponse(
        root: JSONObject,
        setCookie: List<String> = emptyList(),
        clientFrom: String = FROM,
    ): ParsedResponse {
        val code = errorCode(root)
        val errUrl = root.optString("errurl").ifBlank { root.optString("error_url") }
        val msg = errorMessage(root)
        if (code == null || code == "0") {
            val parsed = parse(root, setCookie, clientFrom)
            if (parsed != null) return ParsedResponse.Done(parsed)
            if (errUrl.isNotBlank()) return ParsedResponse.Challenge(Outcome.WebVerify(errUrl, msg))
            throw ApiException(msg)
        }
        if (errUrl.isNotBlank()) {
            return ParsedResponse.Challenge(Outcome.WebVerify(errUrl, msg))
        }
        if (code == "-1005") {
            val ann = root.optJSONObject("annotations")
            val pic = ann?.optString("pic").orEmpty()
            val cpt = ann?.optString("cpt").orEmpty()
            val entry = ann?.optString("entry").orEmpty()
            if (pic.isNotBlank() || cpt.isNotBlank()) {
                return ParsedResponse.Challenge(
                    Outcome.Captcha(CaptchaChallenge(picUrl = pic, cpt = cpt, entry = entry, message = msg)),
                )
            }
        }
        if (code == "-1007") {
            val phones = parseSafetyPhones(root)
            val retcode = root.optString("retcode")
            if (phones.isNotEmpty() && retcode.isNotBlank()) {
                return ParsedResponse.Challenge(
                    Outcome.SafetyVerify(SafetyChallenge(retcode = retcode, phones = phones, message = msg)),
                )
            }
        }
        throw ApiException(msg, code)
    }

    internal fun parseSafetyPhones(root: JSONObject): List<VerifyPhone> {
        val out = ArrayList<VerifyPhone>()
        val seen = HashSet<String>()
        fun add(phone: String, code: String) {
            if (phone.isBlank() || !seen.add("$code:$phone")) return
            out.add(VerifyPhone(phone = phone, code = code))
        }
        val list = root.optJSONArray("phone_list")
        if (list != null) {
            for (i in 0 until list.length()) {
                val item = list.optJSONObject(i) ?: continue
                add(item.optString("phone"), item.optString("code"))
            }
        }
        add(root.optString("phone"), root.optString("code"))
        return out
    }

    fun maskPhone(raw: String): String =
        if (raw.length >= 7) raw.take(3) + "*****" + raw.takeLast(3) else "*****"

    internal fun parse(
        root: JSONObject,
        setCookie: List<String> = emptyList(),
        clientFrom: String = FROM,
    ): Result? {
        val gsid = root.optString("gsid")
        val cookies = domainMap(root.opt("cookie"), setCookie)
        val cookie = CookieVault.authHeader(cookies, "m.weibo.cn")
        if (gsid.isBlank() && cookie.isBlank()) return null
        val oauth = root.optJSONObject("oauth2.0")
        return Result(
            uid = root.optString("uid"),
            gsid = gsid,
            sut = root.optString("sut"),
            cookie = cookie,
            accessToken = oauth?.optString("access_token").orEmpty(),
            expires = oauth?.optLong("expires") ?: 0L,
            cookies = cookies,
            clientFrom = clientFrom,
        )
    }

    private fun setCookiePairs(headers: List<String>): List<String> = headers.mapNotNull { header ->
        header.substringBefore(';').trim().takeIf { it.contains('=') }
    }

    /**
     * 解析 `account/login` 返回的 `cookie`：典型结构为
     * `{uid: "...", cookie: {".sina.com.cn": "SUB=...; expires=...\nSUBP=...; ...", ".weibo.cn": "..."}}`。
     * 每条 cookie 之间以 `\n` 分隔，各自带着 `expires` / `path` / `domain` 等属性；
     * 也兼容旧式只用 `;` 拼接的键值对。
     */
    internal fun domainMap(raw: Any?, setCookie: List<String>): Map<String, String> {
        val out = LinkedHashMap<String, String>()

        fun put(domain: String, pairs: List<String>) {
            if (pairs.isEmpty()) return
            val lines = out[domain].orEmpty().split('\n').filter { it.isNotBlank() }.toMutableList()
            for (pair in pairs) {
                val name = pair.substringBefore('=').trim()
                lines.removeAll { it.substringBefore('=').trim().equals(name, ignoreCase = true) }
                lines.add(pair)
            }
            out[domain] = lines.joinToString("\n")
        }

        when (raw) {
            is String -> put(CookieVault.WEIBO_CN, splitPairs(raw))
            is JSONObject -> {
                val inner = raw.opt("cookie")
                val table: JSONObject? = when (inner) {
                    is String -> {
                        put(CookieVault.WEIBO_CN, splitPairs(inner))
                        null
                    }
                    is JSONObject -> inner
                    else -> raw
                }
                if (table != null) {
                    for (key in table.keys()) {
                        val value = table.optString(key)
                        if (value.isBlank()) continue
                        if (key.contains('.')) {
                            put(key, splitPairs(value))
                        } else if (value.contains('=')) {
                            put(CookieVault.WEIBO_CN, splitPairs(value))
                        } else {
                            put(CookieVault.WEIBO_CN, listOf("$key=$value"))
                        }
                    }
                }
            }
            else -> Unit
        }
        if (setCookie.isNotEmpty()) put(CookieVault.WEIBO_CN, setCookiePairs(setCookie))
        return out
    }

    private val COOKIE_ATTRS = setOf("expires", "path", "domain", "max-age", "samesite", "priority", "partitioned")

    internal fun splitPairs(text: String): List<String> = buildList {
        for (line in text.split('\n')) {
            for (segment in line.split(';')) {
                val trimmed = segment.trim()
                val eq = trimmed.indexOf('=')
                if (eq <= 0) continue
                val name = trimmed.substring(0, eq).trim().lowercase()
                if (name in COOKIE_ATTRS) continue
                add(trimmed)
            }
        }
    }

    private fun md5Hex(text: String): String = platformMd5Hex(text)

    internal fun errorCode(root: JSONObject): String? {
        val errno = root.optString("errno")
        if (errno.isNotBlank() && errno != "0") return errno
        val errorCode = root.optString("error_code")
        if (errorCode.isNotBlank() && errorCode != "0") return errorCode
        return null
    }

    internal fun errorMessage(root: JSONObject): String {
        val text = root.optString("errmsg")
            .ifBlank { root.optString("error") }
            .ifBlank { root.optString("msg") }
        if (text.isNotBlank()) return text
        val code = errorCode(root)
        return if (code != null) "请求失败（$code）" else "请求失败"
    }
}
