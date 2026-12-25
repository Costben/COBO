package com.cobo.app.data

import com.cobo.app.App
import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.putIfAbsent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class FollowedSuperTopic(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val level: Int? = null,
    val isIronFan: Boolean = false,
    val checkedInToday: Boolean = false,
    val levelText: String = "",
)

data class FollowedSuperTopicPage(
    val items: List<FollowedSuperTopic>,
    val page: Int,
    val maxPage: Int,
    val hasMore: Boolean,
)

sealed interface SuperTopicCheckInResult {
    data class Success(
        val message: String,
        val alreadyCheckedIn: Boolean = false,
    ) : SuperTopicCheckInResult

    data class Failure(
        val message: String,
        val requiresVerify: Boolean = false,
        val authExpired: Boolean = false,
        val verifyUrl: String? = null,
    ) : SuperTopicCheckInResult
}

internal const val FOLLOWED_SUPERTOPICS_TAB = "231093_-_chaohua"
internal const val FOLLOWED_SUPERTOPICS_PAGE_LIMIT = 50
internal const val IRON_FAN_SUPERTOPIC_MIN_LEVEL = 7

private val SUPERTOPIC_LEVEL_REGEX = Regex("(?:lv\\.?\\s*([0-9]+)|([0-9]+)\\s*级)", RegexOption.IGNORE_CASE)

internal fun followedSuperTopicsWebUrl(uid: String): String? =
    uid.takeIf { it.matches(Regex("[0-9]+")) }
        ?.let { "https://weibo.com/u/page/follow/$it/$FOLLOWED_SUPERTOPICS_TAB" }

/**
 * 超话签到触发安全验证且服务端未返回直达验证链接时，按「单超话官方页 → 我关注的超话 → 全局帮助页」顺序兜底。
 */
internal fun superTopicCheckInVerifyFallback(
    superTopicId: String? = null,
    uid: String? = null,
): Pair<String, String> {
    val validTopicId = superTopicId?.let(::superTopicId)
    if (validTopicId != null) {
        return "https://m.weibo.cn/p/index?containerid=$validTopicId" to
            "（微博未返回直达验证链接，已打开对应超话页面，完成验证后点击「已完成验证」）"
    }
    val followedUrl = uid?.let(::followedSuperTopicsWebUrl)
    if (followedUrl != null) {
        return followedUrl to
            "（微博未返回直达验证链接，已打开我关注的超话页面，完成验证后点击「已完成验证」）"
    }
    return FALLBACK_RISK_VERIFY_URL to DEFAULT_FALLBACK_RISK_VERIFY_HINT
}

internal fun buildSuperTopicRiskVerifyException(
    failure: SuperTopicCheckInResult.Failure,
): ApiException {
    val normalizedUrl = normalizeRiskVerifyUrl(failure.verifyUrl)
    return ApiException(
        message = failure.message.ifBlank { "需要安全验证后再签到" },
        errno = "388000",
        verifyUrl = normalizedUrl,
    )
}

internal fun requestSuperTopicRiskVerify(
    failure: SuperTopicCheckInResult.Failure,
    superTopicId: String? = null,
    uid: String? = null,
    onCompleted: (() -> Unit)? = null,
): Boolean {
    if (!failure.requiresVerify) return false
    val (fallbackUrl, fallbackHint) = superTopicCheckInVerifyFallback(superTopicId, uid)
    return App.requestRiskVerify(
        error = buildSuperTopicRiskVerifyException(failure),
        actionLabel = "超话签到",
        fallbackUrl = fallbackUrl,
        fallbackHint = fallbackHint,
        onCompleted = onCompleted,
    )
}

internal fun extractSuperTopicLevel(vararg candidates: String): Int? {
    for (text in candidates) {
        val m = SUPERTOPIC_LEVEL_REGEX.find(text) ?: continue
        val num = (m.groupValues.getOrNull(1)?.ifBlank { null }
            ?: m.groupValues.getOrNull(2)?.ifBlank { null })
            ?.toIntOrNull()
        if (num != null && num > 0) return num
    }
    return null
}

internal fun FollowedSuperTopic.isIronFanCandidate(): Boolean =
    isIronFan || (level != null && level >= IRON_FAN_SUPERTOPIC_MIN_LEVEL)

internal fun mergeFollowedSuperTopicMetadata(
    primary: List<FollowedSuperTopic>,
    enrichment: List<FollowedSuperTopic>,
): List<FollowedSuperTopic> {
    if (enrichment.isEmpty()) return primary
    val byId = enrichment.associateBy { it.id }
    return primary.map { item ->
        val extra = byId[item.id] ?: return@map item
        item.copy(
            level = item.level ?: extra.level,
            isIronFan = item.isIronFan || extra.isIronFan,
            checkedInToday = item.checkedInToday || extra.checkedInToday,
            levelText = item.levelText.ifBlank { extra.levelText },
        )
    }
}

internal fun prioritizeAndFilterCheckInTargets(
    items: List<FollowedSuperTopic>,
    checkedInOverrides: Map<String, String>,
    onlyIronFan: Boolean,
): List<FollowedSuperTopic> {
    val scoped = if (onlyIronFan) {
        items.filter { it.isIronFanCandidate() }
    } else {
        items
    }
    return scoped
        .filter { !it.checkedInToday && it.id !in checkedInOverrides }
        .sortedWith(
            compareByDescending<FollowedSuperTopic> { it.isIronFan }
                .thenByDescending { it.level ?: 0 },
        )
}

/**
 * 解析桌面端 `weibo.com/ajax/profile/topicContent` 单页响应。
 *
 * - 明确区分「已确认空列表」与「鉴权失败 / 结构变化 / 分页不完整」，错误绝不静默返回空列表。
 * - 忽略混入列表的个别非超话/残缺条目；但若当页非空却全部不可解析，则判定格式变化并抛错。
 */
internal fun parseFollowedSuperTopicPage(root: JSONObject, page: Int): FollowedSuperTopicPage {
    val ok = root.int("ok", 0)
    if (ok == -100) throw ApiException("登录态已失效，请重新登录后查看", "-100")
    if (ok != 1) throw ApiException("微博没有返回已关注超话")

    val data = root.optJSONObject("data") ?: throw ApiException("已关注超话响应格式有变")
    val cards = data.optJSONArray("list") ?: throw ApiException("已关注超话响应格式有变")
    val maxPage = data.int("max_page", -1)
    if (maxPage < 0 || (maxPage == 0 && cards.length() > 0)) {
        throw ApiException("无法确认已关注超话的分页信息")
    }
    if (page == 1 && maxPage > 1 && cards.length() == 0) {
        throw ApiException("已关注超话分页不完整，请重试")
    }
    if (page > 1 && page <= maxPage && cards.length() == 0) {
        throw ApiException("已关注超话分页不完整，请重试")
    }
    if (page > maxPage && cards.length() == 0) {
        return FollowedSuperTopicPage(
            items = emptyList(),
            page = page,
            maxPage = maxPage,
            hasMore = false,
        )
    }

    val topics = linkedMapOf<String, FollowedSuperTopic>()
    for (i in 0 until cards.length()) {
        val card = cards.optJSONObject(i) ?: continue
        val rawOid = card.str("oid").removePrefix("1022:").trim()
        val id = superTopicId(rawOid)
            ?: superTopicId(card.str("scheme"))
            ?: superTopicId(card.str("containerid"))
            ?: continue
        val name = card.str("topic_name").trim().ifEmpty { card.str("title_sub").trim() }
        if (name.isEmpty()) continue
        val avatarUrl = sequenceOf("icon", "portrait", "pic", "pic_url", "avatar")
            .map { normalizeWeiboMediaUrl(card.str(it)) }
            .firstOrNull { it.startsWith("https://") || it.startsWith("http://") }
        val content1 = card.str("content1").trim()
        val content2 = card.str("content2").trim()
        val desc1 = card.str("desc1").trim()
        val fansLevelName = card.str("fans_level_name").trim()
        val levelName = card.str("level_name").trim()
        val level = card.int("level", 0).takeIf { it > 0 }
            ?: extractSuperTopicLevel(levelName, fansLevelName, content1, content2, desc1)
        val isIronFan = card.bool("is_iron_fan") ||
            card.bool("iron_fan") ||
            listOf(fansLevelName, levelName, content1, content2, card.str("tag")).any { it.contains("铁粉") }
        val btnName = card.optJSONObject("button")?.str("name")?.trim()
            ?: card.optJSONArray("buttons")?.optJSONObject(0)?.str("name")?.trim()
            ?: ""
        val checkedInToday = card.int("is_sign", -1) == 1 ||
            card.int("sign_status", -1) == 1 ||
            card.int("check_in", -1) == 1 ||
            card.int("sign_in", -1) == 1 ||
            card.bool("is_checkin") ||
            isAlreadyCheckedInText(btnName)
        val levelText = when {
            fansLevelName.isNotBlank() -> fansLevelName
            levelName.isNotBlank() -> levelName
            content1.contains("Lv", ignoreCase = true) || content1.contains("级") || content1.contains("铁粉") -> content1
            level != null -> "Lv.$level"
            else -> ""
        }
        topics.putIfAbsent(
            id,
            FollowedSuperTopic(
                id = id,
                name = name,
                avatarUrl = avatarUrl,
                level = level,
                isIronFan = isIronFan,
                checkedInToday = checkedInToday,
                levelText = levelText,
            ),
        )
    }

    if (cards.length() > 0 && topics.isEmpty()) {
        throw ApiException("已关注超话条目格式有变")
    }

    val hasMore = page < maxPage && page < FOLLOWED_SUPERTOPICS_PAGE_LIMIT && cards.length() > 0
    return FollowedSuperTopicPage(
        items = topics.values.toList(),
        page = page,
        maxPage = maxPage,
        hasMore = hasMore,
    )
}

/**
 * 解析客户端 `cardlist`（`100803_-_followsuper`）中的已关注超话卡片（跳过未关注的推荐卡片）。
 */
internal fun parseFollowedSuperTopicCardList(root: JSONObject): List<FollowedSuperTopic> {
    val topics = linkedMapOf<String, FollowedSuperTopic>()
    fun handleCard(card: JSONObject) {
        if (card.int("card_type", 0) == 8) {
            val buttons = card.optJSONArray("buttons")
            val firstBtn = buttons?.optJSONObject(0)
            val btnType = firstBtn?.str("type")?.trim().orEmpty()
            val btnName = firstBtn?.str("name")?.trim().orEmpty()
            if (btnType == "follow" || btnName == "关注") return
            val id = superTopicId(card.str("scheme"))
                ?: superTopicId(card.str("openurl"))
                ?: superTopicId(card.str("itemid"))
                ?: return
            val name = card.str("title_sub").trim().ifEmpty { card.str("title").trim() }
            if (name.isEmpty()) return
            val avatarUrl = normalizeWeiboMediaUrl(card.str("pic"))
                .takeIf { it.startsWith("https://") || it.startsWith("http://") }
            val desc1 = card.str("desc1").trim()
            val desc2 = card.str("desc2").trim()
            val level = extractSuperTopicLevel(desc1, desc2)
            val isIronFan = desc1.contains("铁粉") || desc2.contains("铁粉")
            val checkedIn = isAlreadyCheckedInText(btnName) ||
                card.int("is_sign", -1) == 1 ||
                card.int("sign_status", -1) == 1 ||
                firstBtn?.int("is_sign", -1) == 1
            val levelText = when {
                desc1.contains("铁粉") || desc1.contains("Lv", ignoreCase = true) || desc1.contains("级") -> desc1
                level != null -> "Lv.$level"
                else -> ""
            }
            topics.putIfAbsent(
                id,
                FollowedSuperTopic(
                    id = id,
                    name = name,
                    avatarUrl = avatarUrl,
                    level = level,
                    isIronFan = isIronFan,
                    checkedInToday = checkedIn,
                    levelText = levelText,
                ),
            )
            return
        }
        val group = card.optJSONArray("card_group") ?: return
        for (j in 0 until group.length()) {
            group.optJSONObject(j)?.let(::handleCard)
        }
    }

    val cards = root.optJSONArray("cards") ?: return emptyList()
    for (i in 0 until cards.length()) {
        cards.optJSONObject(i)?.let(::handleCard)
    }
    return topics.values.toList()
}

private fun isAlreadyCheckedInText(text: String): Boolean {
    val t = text.trim()
    if (t.isEmpty()) return false
    return t.contains("已签") || t.contains("已经签") || t.contains("签过") || t.contains("重复签到")
}

internal fun extractCheckedInFromPageInfo(root: JSONObject): Boolean {
    val pageInfo = root.optJSONObject("pageInfo") ?: return false
    fun hasSignedButton(arr: JSONArray?): Boolean {
        if (arr == null) return false
        for (i in 0 until arr.length()) {
            val btn = arr.optJSONObject(i) ?: continue
            val name = btn.str("name").ifBlank { btn.str("title") }.trim()
            if (isAlreadyCheckedInText(name)) return true
            if (btn.int("is_sign", -1) == 1 || btn.int("sign_status", -1) == 1) return true
        }
        return false
    }
    return pageInfo.int("is_sign", -1) == 1 ||
        pageInfo.int("sign_status", -1) == 1 ||
        hasSignedButton(pageInfo.optJSONArray("buttons")) ||
        hasSignedButton(pageInfo.optJSONArray("toolbar_menus"))
}

private fun isVerificationScheme(scheme: String): Boolean {
    val lower = scheme.trim().lowercase()
    if (lower.isEmpty()) return false
    return lower.contains("verify") ||
        lower.contains("captcha") ||
        lower.contains("geetest") ||
        lower.contains("security") ||
        lower.contains("passport") ||
        lower.contains("challenge") ||
        lower.contains("validate") ||
        lower.contains("anti")
}

private fun extractCheckInRequestUrl(root: JSONObject, superTopicId: String): String {
    val fallback = "http://i.huati.weibo.com/mobile/super/active_checkin?pageid=$superTopicId"
    fun findInButtons(arr: JSONArray?): String? {
        if (arr == null) return null
        for (i in 0 until arr.length()) {
            val btn = arr.optJSONObject(i) ?: continue
            val params = btn.optJSONObject("params")
            val candidates = listOf(
                params?.str("request_url").orEmpty(),
                btn.str("request_url"),
                btn.str("scheme"),
            )
            val matched = candidates.firstOrNull { url ->
                url.contains("checkin", ignoreCase = true) &&
                    (url.startsWith("http://") || url.startsWith("https://"))
            }
            if (!matched.isNullOrBlank()) return matched
        }
        return null
    }
    fun findInCards(cards: JSONArray?): String? {
        if (cards == null) return null
        for (i in 0 until cards.length()) {
            val card = cards.optJSONObject(i) ?: continue
            findInButtons(card.optJSONArray("buttons"))?.let { return it }
            findInCards(card.optJSONArray("card_group"))?.let { return it }
        }
        return null
    }
    val pageInfo = root.optJSONObject("pageInfo")
    return findInButtons(pageInfo?.optJSONArray("buttons"))
        ?: findInButtons(pageInfo?.optJSONArray("toolbar_menus"))
        ?: findInCards(root.optJSONArray("cards"))
        ?: fallback
}

/** 组装桌面端 `/ajax_proxy/chaohua/page/checkin` 所需表单，与官网网页版保持一致。 */
internal fun buildDesktopSuperTopicCheckInForm(
    pageId: String,
    userAgent: String = Api.DESKTOP_UA,
): Map<String, String> = linkedMapOf(
    "scene_id" to "pc_checkin",
    "page_id" to pageId,
    "timezone" to "Asia/Shanghai",
    "lang" to "zh-cn",
    "plat" to "MacIntel",
    "ua" to userAgent,
)

/** 解析桌面端超话 `page/extend` 响应里的今日是否已签到标记。 */
internal fun isExtendCheckedIn(root: JSONObject): Boolean {
    fun checkedInObject(obj: JSONObject?): Boolean {
        if (obj == null) return false
        if (obj.optBoolean("is_checked", false) || obj.int("is_checked", 0) == 1) return true
        if (obj.int("is_sign", -1) == 1 || obj.int("sign_status", -1) == 1) return true
        return isAlreadyCheckedInText(obj.str("sign_btn_text"))
    }
    return checkedInObject(root) || checkedInObject(root.optJSONObject("data"))
}

/** 解析桌面端超话签到响应（`/ajax_proxy/chaohua/page/checkin` 与 `weibo.com/p/aj/general/button`）。 */
internal fun parseDesktopSuperTopicCheckIn(root: JSONObject): SuperTopicCheckInResult {
    val code = root.str("code").ifBlank { root.opt("code")?.toString().orEmpty() }.trim()
    val errno = root.str("errno").trim()
    val effectiveCode = code.ifBlank { errno }
    val ok = root.int("ok", 1)
    val msg = root.str("msg").ifBlank { root.str("errmsg") }.ifBlank { root.str("message") }.trim()
    val dataObj = root.optJSONObject("data")
    val titleMsg = listOf(
        root.str("title"),
        root.str("sub_title"),
    ).filter { it.isNotBlank() }.joinToString(" ").trim()
    val detailMsg = listOf(
        dataObj?.str("alert_title").orEmpty(),
        dataObj?.str("tipMessage").orEmpty(),
        dataObj?.str("toast_msg").orEmpty(),
        dataObj?.str("tip_msg").orEmpty(),
        titleMsg,
        msg,
    ).firstOrNull { it.isNotBlank() }.orEmpty()
    val scheme = root.str("scheme").ifBlank { dataObj?.str("scheme").orEmpty() }.trim()
    val verifyUrl = extractVerifyUrlFromJson(root, effectiveCode.ifBlank { null }, detailMsg.ifBlank { msg })
        ?: normalizeRiskVerifyUrl(scheme)

    if (code == "100003" || ok == -100 || msg == "请先登录") {
        return SuperTopicCheckInResult.Failure("登录态已失效，请重新登录", authExpired = true)
    }
    if (code == "382004" || isAlreadyCheckedInText(msg) || isAlreadyCheckedInText(detailMsg)) {
        return SuperTopicCheckInResult.Success(
            message = detailMsg.ifBlank { "今天已签到" },
            alreadyCheckedIn = true,
        )
    }
    if (code in RISK_VERIFY_ERRNOS || errno in RISK_VERIFY_ERRNOS || msg.contains("验证") || msg.contains("滑块") || isVerificationScheme(scheme)) {
        return SuperTopicCheckInResult.Failure(
            message = detailMsg.ifBlank { "需要在微博网页完成验证后再签到" },
            requiresVerify = true,
            verifyUrl = verifyUrl,
        )
    }
    if (code == "100000") {
        return SuperTopicCheckInResult.Success(
            message = detailMsg.replace('\n', ' ').trim().ifBlank { "签到成功" },
            alreadyCheckedIn = false,
        )
    }
    if (code == "382006") {
        return SuperTopicCheckInResult.Failure(detailMsg.ifBlank { "权限错误（382006）" })
    }
    if (scheme.isNotBlank()) {
        return SuperTopicCheckInResult.Failure(
            message = detailMsg.ifBlank { "需要在微博网页完成验证后再签到" },
            requiresVerify = true,
            verifyUrl = verifyUrl,
        )
    }
    return SuperTopicCheckInResult.Failure(detailMsg.ifBlank { "签到失败" })
}

/** 保留桌面端非 2xx HTTP 响应体中的真实错误提示或状态分类，避免只展示盲码（如 HTTP 400）。 */
internal fun parseDesktopHttpCheckInResult(
    httpCode: Int,
    body: String,
    location: String? = null,
): SuperTopicCheckInResult {
    val trimmed = body.trim()
    val authHttp = httpCode in setOf(401, 403, 432)
    val locVerifyUrl = normalizeRiskVerifyUrl(location)?.takeIf(::isRiskVerificationUrl)
    if (trimmed.startsWith("{")) {
        val root = runCatching { JSONObject(trimmed) }.getOrNull()
        if (root != null) {
            val parsed = parseDesktopSuperTopicCheckIn(root)
            if (parsed is SuperTopicCheckInResult.Success) return parsed
            val failure = parsed as SuperTopicCheckInResult.Failure
            if (failure.requiresVerify) {
                return if (failure.verifyUrl.isNullOrBlank() && locVerifyUrl != null) {
                    failure.copy(verifyUrl = locVerifyUrl)
                } else {
                    failure
                }
            }
            if (locVerifyUrl != null) {
                val base = failure.message.takeIf { it != "签到失败" } ?: "需要安全验证后再签到"
                return SuperTopicCheckInResult.Failure(
                    message = base,
                    requiresVerify = true,
                    verifyUrl = locVerifyUrl,
                )
            }
            if (failure.authExpired || authHttp) {
                val base = failure.message.takeIf { it != "签到失败" } ?: "登录态已失效，请重新登录"
                return SuperTopicCheckInResult.Failure("$base（HTTP $httpCode）", authExpired = true)
            }
            val detail = failure.message
            return if (detail.isNotBlank() && detail != "签到失败") {
                SuperTopicCheckInResult.Failure("$detail（HTTP $httpCode）")
            } else {
                SuperTopicCheckInResult.Failure("签到失败（HTTP $httpCode）")
            }
        }
    }
    if (locVerifyUrl != null) {
        return SuperTopicCheckInResult.Failure(
            message = "需要安全验证后再签到（HTTP $httpCode）",
            requiresVerify = true,
            verifyUrl = locVerifyUrl,
        )
    }
    if (authHttp) {
        return SuperTopicCheckInResult.Failure("登录态已失效，请重新登录（HTTP $httpCode）", authExpired = true)
    }
    val snippet = trimmed
        .takeIf { it.isNotEmpty() && !it.startsWith("<") }
        ?.replace(Regex("""\s+"""), " ")
        ?.take(60)
    return SuperTopicCheckInResult.Failure(
        if (!snippet.isNullOrBlank()) "签到失败（HTTP $httpCode：$snippet）" else "签到失败（HTTP $httpCode）",
    )
}

/** 解析客户端 `api.weibo.cn/2/page/button` 超话签到响应。 */
internal fun parseClientSuperTopicCheckIn(root: JSONObject): SuperTopicCheckInResult {
    val result = root.str("result").ifBlank { root.opt("result")?.toString().orEmpty() }.trim()
    val errno = ClientLogin.errorCode(root).orEmpty()
    val msg = root.str("msg").ifBlank { root.str("errmsg") }.ifBlank { root.str("message") }.trim()
    val scheme = root.str("scheme").trim()
    val verifyUrl = extractVerifyUrlFromJson(root, errno.ifBlank { result.ifBlank { null } }, msg)
        ?: normalizeRiskVerifyUrl(scheme)

    if (errno in ContainerApi.AUTH_ERRNOS || result == "-100") {
        return SuperTopicCheckInResult.Failure("登录态已失效，请重新登录", authExpired = true)
    }
    if (errno == "382004" || result == "382004" || isAlreadyCheckedInText(msg)) {
        return SuperTopicCheckInResult.Success(
            message = msg.replace('\n', ' ').trim().ifBlank { "今天已签到" },
            alreadyCheckedIn = true,
        )
    }
    if (errno in RISK_VERIFY_ERRNOS || result in RISK_VERIFY_ERRNOS || msg.contains("验证") || msg.contains("滑块") || isVerificationScheme(scheme)) {
        return SuperTopicCheckInResult.Failure(
            message = msg.ifBlank { "需要安全验证，请在网页完成签到" },
            requiresVerify = true,
            verifyUrl = verifyUrl,
        )
    }
    if (result == "1") {
        return SuperTopicCheckInResult.Success(
            message = msg.replace('\n', ' ').trim().ifBlank { "签到成功" },
            alreadyCheckedIn = false,
        )
    }
    if (scheme.isNotBlank()) {
        return SuperTopicCheckInResult.Failure(
            message = msg.ifBlank { "需要安全验证，请在网页完成签到" },
            requiresVerify = true,
            verifyUrl = verifyUrl,
        )
    }
    return SuperTopicCheckInResult.Failure(msg.ifBlank { "签到失败" })
}

/**
 * 解析客户端 `cardlist`（`100803_-_followsuper`）中的已关注超话分页信息（含 `since_id` 续翻游标）。
 */
internal fun parseFollowedSuperTopicCardListPage(
    root: JSONObject,
    page: Int,
): Pair<FollowedSuperTopicPage, String?> {
    val safePage = page.coerceAtLeast(1)
    val items = parseFollowedSuperTopicCardList(root)
    val info = root.optJSONObject("cardlistInfo") ?: root.optJSONObject("data")?.optJSONObject("cardlistInfo")
    val nextSince = info?.str("since_id").orEmpty().trim()
        .takeIf { it.isNotBlank() && it != "0" && !it.equals("null", ignoreCase = true) }
    val infoPage = info?.int("page", 0) ?: 0
    val total = info?.int("total", 0) ?: 0
    val hasMore = items.isNotEmpty() &&
        safePage < FOLLOWED_SUPERTOPICS_PAGE_LIMIT &&
        (nextSince != null || infoPage > safePage || (total > 0 && safePage * 20 < total))
    val maxPage = if (hasMore) maxOf(safePage + 1, infoPage) else safePage
    return FollowedSuperTopicPage(
        items = items,
        page = safePage,
        maxPage = maxPage,
        hasMore = hasMore,
    ) to nextSince
}

/** 读取已关注超话的指定页（1-based）。鉴权失败或结构异常一律抛 [ApiException]，不伪装为空列表。 */
internal suspend fun Repo.followedSuperTopicsPage(page: Int = 1): FollowedSuperTopicPage {
    val safePage = page.coerceAtLeast(1)
    if (!hasSession()) throw ApiException("登录微博后查看已关注超话", "-100")
    val activeUid = currentUidOrNull().orEmpty()
    if (safePage == 1) {
        followedSuperTopicForceClientUid = null
        followedSuperTopicClientSinceIds.clear()
    }
    val useClientOnly = isClientChannel() && safePage > 1 && followedSuperTopicForceClientUid == activeUid
    val desktopResult = if (!useClientOnly) {
        val url = Api.url(
            "https://weibo.com/ajax/profile/topicContent",
            mapOf("tabid" to FOLLOWED_SUPERTOPICS_TAB, "page" to safePage.toString()),
        )
        runCatching {
            val root = desktopGetAuthenticated(url)
            parseFollowedSuperTopicPage(root, safePage)
        }
    } else {
        null
    }
    val clientPair = if (isClientChannel()) {
        runCatching {
            val extra = linkedMapOf<String, String?>("containerid" to "100803_-_followsuper")
            if (safePage > 1) {
                val cachedSince = followedSuperTopicClientSinceIds[safePage]
                if (!cachedSince.isNullOrBlank()) {
                    extra["since_id"] = cachedSince
                } else {
                    extra["page"] = safePage.toString()
                }
            }
            val cardRoot = containerGet("cardlist", extra)
            parseFollowedSuperTopicCardListPage(cardRoot, safePage)
        }.onFailure { if (it is CancellationException) throw it }.getOrNull()
    } else {
        null
    }
    val clientPage = clientPair?.first
    val clientNextSince = clientPair?.second
    if (clientNextSince != null) {
        followedSuperTopicClientSinceIds[safePage + 1] = clientNextSince
    }
    val clientMeta = clientPage?.items.orEmpty()
    if (clientMeta.isNotEmpty()) {
        withContext(Dispatchers.Main.immediate) {
            clientMeta.filter { it.checkedInToday }.forEach {
                recordSuperTopicCheckIn(it.id, "今天已签到")
            }
        }
    }
    val desktopPage = desktopResult?.getOrNull()
    if (desktopPage != null) {
        val merged = mergeFollowedSuperTopicMetadata(desktopPage.items, clientMeta)
        withContext(Dispatchers.Main.immediate) {
            merged.filter { it.checkedInToday }.forEach {
                recordSuperTopicCheckIn(it.id, "今天已签到")
            }
        }
        return desktopPage.copy(items = merged)
    }
    if (clientPage != null && (clientPage.items.isNotEmpty() || useClientOnly)) {
        followedSuperTopicForceClientUid = activeUid
        return clientPage
    }
    val err = desktopResult?.exceptionOrNull()
    if (err is CancellationException) throw err
    if (err is ApiHttpException) {
        val diag = err.diagnosticLine()
        val suffix = if (diag.isNotBlank()) "\n诊断：$diag" else ""
        if (err.code == 432) {
            throw ApiException("微博触发风控拦截或登录凭证受限（HTTP 432），请重新登录或查看官网名单$suffix", "432", err)
        }
        if (err.code == 401 || err.code == 403) {
            throw ApiException("登录态已失效，请重新登录或查看官网名单（HTTP ${err.code}）$suffix", err.code.toString(), err)
        }
        throw ApiException("读取已关注超话失败（HTTP ${err.code}），可查看官网名单$suffix", err.code.toString(), err)
    }
    if (err != null) throw err
    throw ApiException("读取已关注超话失败")
}

/** 解析桌面端超话扩展接口（`/ajax_proxy/chaohua/page/extend`）中的当前关注状态。 */
internal fun parseSuperTopicFollowState(root: JSONObject): Boolean {
    val code = root.int("code", 0)
    val ok = root.int("ok", 1)
    if (code == 100003 || ok == -100) {
        throw ApiException("登录态已失效，请重新登录", "-100")
    }
    if (root.has("is_followed") && root.opt("is_followed") != JSONObject.NULL) {
        return root.bool("is_followed")
    }
    if (root.has("is_follow") && root.opt("is_follow") != JSONObject.NULL) {
        return root.bool("is_follow")
    }
    val btnText = root.str("follow_btn_text").trim()
    if (btnText == "已关注") return true
    if (btnText == "关注") return false
    throw ApiException("无法确认超话关注状态")
}

/**
 * 解析桌面端超话关注 / 取消关注响应：
 * - 关注（`/ajax_proxy/chaohua/page/follow`）：成功返回 `code == 100000` 且无 `scheme` 拦截、文案为 `已关注`（或未下发兼容文案）。
 * - 取消关注（`/ajax_proxy/chaohua/page/unfollow`）：成功返回 `code == 10000`。
 * - 未登录 / 会话失效：`code == 100003` 或 `ok == -100`。
 */
internal fun parseSuperTopicFollowMutation(root: JSONObject, targetFollow: Boolean): Boolean {
    val code = root.int("code", 0)
    val ok = root.int("ok", 0)
    val msg = root.str("msg").ifBlank { root.str("message") }.trim()
    if (code == 100003 || ok == -100 || msg == "请先登录") {
        throw ApiException("登录态已失效，请重新登录", "-100")
    }
    if (targetFollow) {
        if (code == 100000) {
            if (root.str("scheme").isNotBlank()) {
                throw ApiException(msg.ifBlank { "需要在微博网页完成验证后再关注" })
            }
            val btnText = root.str("follow_btn_text").trim()
            if (btnText.isEmpty() || btnText == "已关注" || root.bool("is_followed")) {
                return true
            }
            throw ApiException(msg.ifBlank { "关注超话失败" })
        }
        if (code == 10000 && (root.bool("is_followed") || root.str("follow_btn_text").trim() == "已关注")) {
            return true
        }
        throw ApiException(msg.ifBlank { "关注超话失败" })
    } else {
        if (code == 10000) return false
        if (code == 100000 && root.str("scheme").isBlank()) {
            val btnText = root.str("follow_btn_text").trim()
            if (btnText == "关注" || (root.has("is_followed") && !root.bool("is_followed"))) {
                return false
            }
        }
        throw ApiException(msg.ifBlank { "取消关注超话失败" })
    }
}

/** 查询当前账号是否已关注指定超话，并同步到本地内存覆盖表。 */
internal suspend fun Repo.superTopicFollowState(containerId: String): Boolean {
    val id = superTopicId(containerId) ?: throw ApiException("无效的超话地址")
    if (!hasSession()) throw ApiException("请先登录微博", "-100")
    val url = Api.url(
        "https://weibo.com/ajax_proxy/chaohua/page/extend",
        mapOf("page_id" to id),
    )
    val root = try {
        desktopGetAuthenticated(url)
    } catch (e: ApiHttpException) {
        val diag = e.diagnosticLine()
        val suffix = if (diag.isNotBlank()) "\n诊断：$diag" else ""
        if (e.code == 432) {
            throw ApiException("微博触发风控拦截或登录凭证受限（HTTP 432），请重试或重新登录$suffix", "432", e)
        }
        if (e.code == 401 || e.code == 403) {
            throw ApiException("登录态已失效，请重新登录（HTTP ${e.code}）$suffix", e.code.toString(), e)
        }
        throw ApiException("查询超话关注状态失败（HTTP ${e.code}）$suffix", e.code.toString(), e)
    }
    val followed = parseSuperTopicFollowState(root)
    val checkedIn = isExtendCheckedIn(root)
    withContext(Dispatchers.Main.immediate) {
        recordSuperTopicFollowState(id, followed, bumpVersion = false)
        if (checkedIn) recordSuperTopicCheckIn(id, "今天已签到")
    }
    return followed
}

/** 关注或取消关注指定超话。成功时更新本地覆盖表并递增版本号，触发已关注列表自动刷新。 */
internal suspend fun Repo.setSuperTopicFollow(containerId: String, follow: Boolean): Boolean {
    val id = superTopicId(containerId) ?: throw ApiException("无效的超话地址")
    if (!hasSession()) throw ApiException("请先登录微博", "-100")
    if (!superTopicFollowInFlight.add(id)) return false
    try {
        val path = if (follow) {
            "/ajax_proxy/chaohua/page/follow"
        } else {
            "/ajax_proxy/chaohua/page/unfollow"
        }
        val root = try {
            desktopPostFormAuthenticated(path, form = mapOf("page_id" to id))
        } catch (e: ApiHttpException) {
            val diag = e.diagnosticLine()
            val suffix = if (diag.isNotBlank()) "\n诊断：$diag" else ""
            if (e.code == 432) {
                throw ApiException("微博触发风控拦截或登录凭证受限（HTTP 432），请重试或重新登录$suffix", "432", e)
            }
            if (e.code == 401 || e.code == 403) {
                throw ApiException("登录态已失效，请重新登录（HTTP ${e.code}）$suffix", e.code.toString(), e)
            }
            throw ApiException("${if (follow) "关注" else "取消关注"}超话失败（HTTP ${e.code}）$suffix", e.code.toString(), e)
        }
        val actual = parseSuperTopicFollowMutation(root, targetFollow = follow)
        withContext(Dispatchers.Main.immediate) {
            recordSuperTopicFollowState(id, actual, bumpVersion = true)
        }
        return true
    } finally {
        superTopicFollowInFlight.remove(id)
    }
}

internal fun isSuperTopicPermissionFailure(result: SuperTopicCheckInResult?): Boolean {
    val failure = result as? SuperTopicCheckInResult.Failure ?: return false
    return failure.message.contains("382006") || failure.message.contains("权限错误")
}

private fun isBareHttpFailure(failure: SuperTopicCheckInResult.Failure): Boolean =
    failure.message.startsWith("签到失败（HTTP ") && !failure.message.contains("：")

internal fun pickSuperTopicFailure(
    clientOutcome: SuperTopicCheckInResult.Failure?,
    desktopProxyOutcome: SuperTopicCheckInResult.Failure?,
    desktopLegacyOutcome: SuperTopicCheckInResult.Failure?,
): SuperTopicCheckInResult.Failure {
    val candidates = listOfNotNull(clientOutcome, desktopProxyOutcome, desktopLegacyOutcome)
    val picked = candidates.firstOrNull { !it.authExpired && !isSuperTopicPermissionFailure(it) && !isBareHttpFailure(it) }
        ?: candidates.firstOrNull { !it.authExpired && !isBareHttpFailure(it) }
        ?: candidates.firstOrNull { !it.authExpired }
        ?: desktopProxyOutcome
        ?: clientOutcome
        ?: desktopLegacyOutcome
        ?: SuperTopicCheckInResult.Failure("签到失败")
    return if (picked.requiresVerify && picked.verifyUrl.isNullOrBlank()) {
        val fallbackVerifyUrl = candidates.firstOrNull { it.requiresVerify && !it.verifyUrl.isNullOrBlank() }?.verifyUrl
        if (fallbackVerifyUrl != null) picked.copy(verifyUrl = fallbackVerifyUrl) else picked
    } else {
        picked
    }
}

private fun mergeCheckInRetryOutcome(
    previous: SuperTopicCheckInResult?,
    retried: SuperTopicCheckInResult.Failure,
): SuperTopicCheckInResult.Failure {
    val prevFailure = previous as? SuperTopicCheckInResult.Failure ?: return retried
    if (retried.requiresVerify && retried.verifyUrl.isNullOrBlank() && !prevFailure.verifyUrl.isNullOrBlank()) {
        return retried.copy(verifyUrl = prevFailure.verifyUrl)
    }
    if (prevFailure.requiresVerify && !retried.requiresVerify && isBareHttpFailure(retried)) {
        return prevFailure
    }
    return retried
}

/**
 * 签到单个超话。客户端登录优先走 `page/button`，随后依次尝试桌面端新版 `/ajax_proxy/chaohua/page/checkin`
 * 与旧版 `p/aj/general/button`，并在触发风控/权限错误（如 382006）时先预热页面状态与真实签到链接后重试。
 */
internal suspend fun Repo.checkInSuperTopic(containerId: String): SuperTopicCheckInResult {
    val id = superTopicId(containerId) ?: return SuperTopicCheckInResult.Failure("无效的超话地址")
    if (!hasSession()) return SuperTopicCheckInResult.Failure("请先登录微博", authExpired = true)
    if (!superTopicCheckInInFlight.add(id)) {
        return SuperTopicCheckInResult.Failure("正在签到中，请稍候")
    }
    try {
        suspend fun runClientCheckIn(requestUrl: String): SuperTopicCheckInResult = try {
            val root = containerGet("page/button", mapOf("request_url" to requestUrl))
            parseClientSuperTopicCheckIn(root)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            val extractedVerifyUrl = extractRiskVerifyUrl(e)
            when {
                e.errno == "382004" || e.message?.contains("已签到") == true ->
                    SuperTopicCheckInResult.Success("今天已签到", alreadyCheckedIn = true)
                extractedVerifyUrl != null || e.errno in RISK_VERIFY_ERRNOS || e.message?.contains("验证") == true || e.message?.contains("滑块") == true ->
                    SuperTopicCheckInResult.Failure(
                        e.message ?: "需要安全验证",
                        requiresVerify = true,
                        verifyUrl = extractedVerifyUrl,
                    )
                e.errno in ContainerApi.AUTH_ERRNOS ->
                    SuperTopicCheckInResult.Failure("登录态已失效，请重新登录", authExpired = true)
                else ->
                    SuperTopicCheckInResult.Failure(e.message ?: "签到失败")
            }
        } catch (e: Throwable) {
            SuperTopicCheckInResult.Failure(e.message ?: "签到失败")
        }

        val superPageReferer = "https://weibo.com/page/$id"
        val superIndexReferer = "https://weibo.com/p/$id/super_index"

        suspend fun runDesktopProxyCheckIn(): SuperTopicCheckInResult = try {
            val root = desktopPostFormAuthenticated(
                path = "/ajax_proxy/chaohua/page/checkin",
                form = buildDesktopSuperTopicCheckInForm(id),
                referer = superPageReferer,
            )
            parseDesktopSuperTopicCheckIn(root)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiException) {
            val extractedVerifyUrl = extractRiskVerifyUrl(e)
            if (extractedVerifyUrl != null || isRiskVerificationRequired(e)) {
                SuperTopicCheckInResult.Failure(
                    e.message ?: "需要在微博网页完成验证后再签到",
                    requiresVerify = true,
                    verifyUrl = extractedVerifyUrl,
                )
            } else {
                val auth = e.errno in setOf("-100", "401", "403", "432")
                SuperTopicCheckInResult.Failure(e.message ?: "签到失败", authExpired = auth)
            }
        } catch (e: ApiHttpException) {
            parseDesktopHttpCheckInResult(e.code, e.body, e.location)
        } catch (e: Throwable) {
            SuperTopicCheckInResult.Failure(e.message ?: "签到失败")
        }

        suspend fun runDesktopLegacyCheckIn(): SuperTopicCheckInResult {
            val url = Api.url(
                "https://weibo.com/p/aj/general/button",
                linkedMapOf(
                    "ajwvr" to "6",
                    "api" to "http://i.huati.weibo.com/aj/super/checkin",
                    "texta" to "签到",
                    "textb" to "已签到",
                    "status" to "0",
                    "id" to id,
                    "location" to "page_100808_super_index",
                    "timezone" to "GMT 0800",
                    "lang" to "zh-cn",
                    "plat" to "Win32",
                    "__rnd" to currentTimeMillis().toString(),
                ),
            )
            return try {
                val root = desktopGetAuthenticated(url, referer = superIndexReferer)
                parseDesktopSuperTopicCheckIn(root)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                val extractedVerifyUrl = extractRiskVerifyUrl(e)
                if (extractedVerifyUrl != null || isRiskVerificationRequired(e)) {
                    SuperTopicCheckInResult.Failure(
                        e.message ?: "需要在微博网页完成验证后再签到",
                        requiresVerify = true,
                        verifyUrl = extractedVerifyUrl,
                    )
                } else {
                    val auth = e.errno in setOf("-100", "401", "403", "432")
                    SuperTopicCheckInResult.Failure(e.message ?: "签到失败", authExpired = auth)
                }
            } catch (e: ApiHttpException) {
                parseDesktopHttpCheckInResult(e.code, e.body, e.location)
            } catch (e: Throwable) {
                SuperTopicCheckInResult.Failure(e.message ?: "签到失败")
            }
        }

        suspend fun recordSuccess(outcome: SuperTopicCheckInResult.Success): SuperTopicCheckInResult.Success {
            withContext(Dispatchers.Main.immediate) {
                recordSuperTopicCheckIn(id, outcome.message)
            }
            return outcome
        }

        var clientOutcome: SuperTopicCheckInResult? = null
        if (isClientChannel()) {
            val requestUrl = "http://i.huati.weibo.com/mobile/super/active_checkin?pageid=$id"
            clientOutcome = runClientCheckIn(requestUrl)
            if (clientOutcome is SuperTopicCheckInResult.Success) {
                return recordSuccess(clientOutcome)
            }
        }

        var desktopProxyOutcome = runDesktopProxyCheckIn()
        if (desktopProxyOutcome is SuperTopicCheckInResult.Success) {
            return recordSuccess(desktopProxyOutcome)
        }

        var desktopLegacyOutcome: SuperTopicCheckInResult? = null
        val proxyFailure = desktopProxyOutcome as? SuperTopicCheckInResult.Failure
        if (proxyFailure != null && !proxyFailure.authExpired && !proxyFailure.requiresVerify) {
            desktopLegacyOutcome = runDesktopLegacyCheckIn()
            if (desktopLegacyOutcome is SuperTopicCheckInResult.Success) {
                return recordSuccess(desktopLegacyOutcome)
            }
        }

        // 若直接签到触发安全验证、权限错误（如 382006）或 HTTP 4xx，先按官网顺序预热 page/extend 与首页状态后再试一次。
        val needsWarmupRetry = listOfNotNull(clientOutcome, desktopProxyOutcome, desktopLegacyOutcome).any { outcome ->
            val failure = outcome as? SuperTopicCheckInResult.Failure
            failure != null && (failure.requiresVerify || isSuperTopicPermissionFailure(failure) || failure.message.contains("HTTP 4"))
        }
        if (needsWarmupRetry) {
            var extendSucceeded = false
            val extendChecked = runCatching {
                val extendUrl = Api.url(
                    "https://weibo.com/ajax_proxy/chaohua/page/extend",
                    mapOf("page_id" to id, "show_recommend" to "1"),
                )
                val extendRoot = desktopGetAuthenticated(extendUrl, referer = superPageReferer, includeXsrf = true)
                extendSucceeded = true
                isExtendCheckedIn(extendRoot)
            }.getOrDefault(false)
            if (extendChecked) {
                return recordSuccess(SuperTopicCheckInResult.Success("今天已签到", alreadyCheckedIn = true))
            }
            if (isClientChannel()) {
                val pageRoot = try {
                    containerGet("page", mapOf("containerid" to "${id}_-_feed"))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    null
                }
                if (pageRoot != null && extractCheckedInFromPageInfo(pageRoot)) {
                    return recordSuccess(SuperTopicCheckInResult.Success("今天已签到", alreadyCheckedIn = true))
                }
                val retryUrl = pageRoot?.let { extractCheckInRequestUrl(it, id) }
                if (!retryUrl.isNullOrBlank()) {
                    val retried = runClientCheckIn(retryUrl)
                    if (retried is SuperTopicCheckInResult.Success) {
                        return recordSuccess(retried)
                    }
                    clientOutcome = mergeCheckInRetryOutcome(clientOutcome, retried as SuperTopicCheckInResult.Failure)
                }
            }
            if (proxyFailure?.authExpired != true || extendSucceeded) {
                val retriedDesktop = runDesktopProxyCheckIn()
                if (retriedDesktop is SuperTopicCheckInResult.Success) {
                    return recordSuccess(retriedDesktop)
                }
                desktopProxyOutcome = mergeCheckInRetryOutcome(
                    desktopProxyOutcome,
                    retriedDesktop as SuperTopicCheckInResult.Failure,
                )
            }
        }

        return pickSuperTopicFailure(
            clientOutcome = clientOutcome as? SuperTopicCheckInResult.Failure,
            desktopProxyOutcome = desktopProxyOutcome as? SuperTopicCheckInResult.Failure,
            desktopLegacyOutcome = desktopLegacyOutcome as? SuperTopicCheckInResult.Failure,
        )
    } finally {
        superTopicCheckInInFlight.remove(id)
    }
}
