package com.cobo.app.data

import com.cobo.app.platform.SynchronizedMap
import com.cobo.app.platform.putIfAbsent

import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.epochYear
import com.cobo.app.platform.formatEpochMillis
import com.cobo.app.platform.parseWeiboDateMillis
import com.cobo.app.platform.stripHtmlToPlainText
import com.cobo.app.platform.urlDecode
import com.cobo.app.platform.urlEncode

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import kotlin.math.roundToInt

private fun String.kmpCodePointAt(index: Int): Int {
    val c1 = this[index]
    if (c1.isHighSurrogate() && index + 1 < length) {
        val c2 = this[index + 1]
        if (c2.isLowSurrogate()) {
            return 0x10000 + ((c1.code - 0xD800) shl 10) + (c2.code - 0xDC00)
        }
    }
    return c1.code
}
private fun kmpCharCount(cp: Int): Int = if (cp >= 0x10000) 2 else 1
private fun kmpIsWhitespace(cp: Int): Boolean = cp <= 0xFFFF && cp.toChar().isWhitespace()
private fun kmpIsLetterOrDigit(cp: Int): Boolean = cp >= 0x10000 || cp.toChar().isLetterOrDigit()
private fun kmpIsIdeographic(cp: Int): Boolean = cp in 0x4E00..0x9FFF || cp in 0x3400..0x4DBF || cp in 0x20000..0x2A6DF || cp in 0xF900..0xFAFF

fun JSONObject.str(key: String, def: String = ""): String {
    val v = opt(key) ?: return def
    if (v == JSONObject.NULL) return def
    return v.toString()
}

fun JSONObject.int(key: String, def: Int = 0): Int {
    val v = opt(key) ?: return def
    if (v == JSONObject.NULL) return def
    return when (v) {
        is Number -> v.toInt()
        is Boolean -> if (v) 1 else 0
        else -> v.toString().toIntOrNull() ?: def
    }
}

fun JSONObject.bool(key: String, def: Boolean = false): Boolean {
    val v = opt(key) ?: return def
    if (v == JSONObject.NULL) return def
    return when (v) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v.equals("true", ignoreCase = true) || v == "1"
        else -> def
    }
}

/**
 * m.weibo.cn 把「粉丝」这类可能上亿的计数按中文习惯压缩成展示字符串下发，
 * 例如 `"followers_count": "72.3万"` / `"1.2亿"` / `"26"`，直接走 [int] 会得到 0
 * （主页就变成「0 粉丝」）。这里按 万/亿/千 还原成数值。
 */
fun parseCount(raw: String?): Int? {
    val text = raw?.trim()?.replace(",", "")?.replace("+", "") ?: return null
    if (text.isEmpty()) return null
    val unit = when {
        text.endsWith("亿") -> 100_000_000.0
        text.endsWith("万") -> 10_000.0
        text.endsWith("千") -> 1_000.0
        text.endsWith("w", true) -> 10_000.0
        text.endsWith("k", true) -> 1_000.0
        else -> 1.0
    }
    val digits = text.dropLastWhile { it == '亿' || it == '万' || it == '千' || it == 'w' || it == 'W' || it == 'k' || it == 'K' }
    val value = digits.trim().toDoubleOrNull() ?: return null
    return (value * unit).toInt()
}

fun JSONObject.count(key: String, def: Int = 0): Int {
    val v = opt(key) ?: return def
    if (v == JSONObject.NULL) return def
    return when (v) {
        is Number -> v.toInt()
        is Boolean -> if (v) 1 else 0
        else -> parseCount(v.toString()) ?: def
    }
}

private val StripHtmlTagFallbackRegex = Regex("<[^>]+>")
private val ChatPlainImgAltRegex = Regex("""<(?:img|image)[^>]*\balt\s*=\s*(?:"([^"]*)"|'([^']*)')[^>]*>""", RegexOption.IGNORE_CASE)
private val ChatPlainInvisibleCharsRegex = Regex("[\u200B\u200C\u200D\uFEFF\uFFFC]")

fun stripHtml(html: String?): String {
    if (html.isNullOrBlank()) return ""
    return try {
        stripHtmlToPlainText(html).trim()
    } catch (_: Throwable) {
        html.replace(StripHtmlTagFallbackRegex, "").trim()
    }
}

/** 私信正文里的 emoji 是 `<img alt="[可爱]">`，[stripHtml] 会把它变成 U+FFFC 方块，这里换成 alt 文本。 */
fun chatPlainText(html: String?): String {
    if (html.isNullOrBlank()) return ""
    val withAlt = html.replace(ChatPlainImgAltRegex) { it.groupValues[1].ifEmpty { it.groupValues[2] } }
    return stripHtml(withAlt)
        .replace('\u00A0', ' ')
        .replace(ChatPlainInvisibleCharsRegex, "")
        .trim()
}

internal fun formatIpRegionLabel(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return when {
        trimmed.startsWith("发布于") || trimmed.startsWith("IP", ignoreCase = true) || trimmed.startsWith("来自") -> trimmed
        else -> "发布于 $trimmed"
    }
}

private val EditableImgAltRegex = Regex("""<(?:img|image)[^>]*\balt\s*=\s*(?:"([^"]*)"|'([^']*)')[^>]*>""", RegexOption.IGNORE_CASE)
private val EditableShortLinkRegex = Regex(
    """<a\b[^>]*\bhref\s*=\s*(?:"(https?://t\.cn/[A-Za-z0-9]+)"|'(https?://t\.cn/[A-Za-z0-9]+)')[^>]*>(.*?)</a>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val EditableBrRegex = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
private val EditableTagRegex = Regex("""<[^>]+>""")
private val SinaPicIdRegex = Regex("""^[A-Za-z0-9]{16,40}$""")

/** 把微博富文本 HTML 还原成适合在编辑器里继续修改的纯文本（保留表情短码、换行、短链，去掉零宽占位符）。 */
fun editableStatusText(html: String?): String {
    if (html.isNullOrBlank()) return ""
    val withEmojis = html.replace(EditableImgAltRegex) { m ->
        m.groupValues[1].ifEmpty { m.groupValues[2] }
    }
    val withLinks = withEmojis.replace(EditableShortLinkRegex) { m ->
        val url = m.groupValues[1].ifEmpty { m.groupValues[2] }
        val inner = m.groupValues[3].replace(EditableTagRegex, "").trim()
        when {
            inner == "查看图片" -> ""
            inner.startsWith("http://", ignoreCase = true) || inner.startsWith("https://", ignoreCase = true) -> inner
            else -> url
        }
    }
    val normalizedBreaks = withLinks.replace(EditableBrRegex, "\n")
    val plain = normalizedBreaks
        .replace(EditableTagRegex, "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("\uFFFC", "")
        .replace("\u200B", "")
    return plain.trim()
}

/**
 * 组装转发输入栏的预填链条 (C5)：转发他人的转发微博时，服务端只挂载被转发原博，
 * 因此必须在发布文案右侧带上上游转发人与转发文本（`//@用户名:内容`），
 * 转发评论时亦同步保留该微博上游的转发链。
 */
internal fun buildRepostInitialText(
    status: Status?,
    quotingComment: Comment? = null,
): String {
    val commentSegment = quotingComment?.let { comment ->
        val author = comment.user?.name.orEmpty().trim()
        if (author.isBlank()) {
            ""
        } else {
            "//@$author:${editableStatusText(stripTrailingFullTextMarker(comment.textHtml))}"
        }
    }.orEmpty()
    val statusSegment = status?.takeIf { it.retweeted != null }?.let { reposted ->
        val author = reposted.user?.name.orEmpty().trim()
        if (author.isBlank()) {
            ""
        } else {
            "//@$author:${editableStatusText(stripTrailingFullTextMarker(reposted.textHtml))}"
        }
    }.orEmpty()
    return buildString {
        append(commentSegment)
        append(statusSegment)
    }
}

internal fun extractPicIdFromUrl(url: String): String {
    if (url.isBlank()) return ""
    val fileName = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
    val stem = fileName.substringBeforeLast('.', fileName)
    return if (SinaPicIdRegex.matches(stem)) stem else ""
}

internal fun extractLiveVideoUsid(liveUrl: String): String {
    if (liveUrl.isBlank()) return ""
    val decoded = if (liveUrl.contains("livephoto=")) {
        val rawParam = liveUrl.substringAfter("livephoto=").substringBefore('&')
        runCatching { urlDecode(rawParam) }.getOrDefault(rawParam)
    } else {
        liveUrl
    }
    val clean = decoded.substringBefore('?').substringBefore('#')
    val fileName = clean.substringAfterLast('/')
    if (!fileName.endsWith(".mov", ignoreCase = true) && !fileName.endsWith(".mp4", ignoreCase = true)) {
        return ""
    }
    val stem = fileName.substringBeforeLast('.')
    return stem.takeIf { it.isNotBlank() && !it.contains('/') && !it.contains('&') }.orEmpty()
}

/**
 * 微博会员。接口给的四个字段：`mbtype`（0 从未开通，2 开通过但已过期，大于 2 为在期（实测 11 / 12，12 是年费））、
 * `mbrank`（会员等级，1 起步，常见 1–10+）、`svip`（1 = 超级会员）、`vvip`（1 = 黑金/VVIP，优先级高于 svip）。
 * 判定：`mbtype > 2 && mbrank > 0` 才算在期；不在期时 `svip` / `vvip` 一律不看。
 */
enum class Membership { None, Vip, Svip, Vvip }

/** 微博账号认证类型：未认证、金V（个人大V，verified_type 0 等）、蓝V（官方/机构，verified_type 1..8）。 */
enum class VerifiedKind { None, Gold, Blue }

/** 主页上的两种关系列表：关注了谁、谁在关注。 */
enum class RelationKind { Following, Followers }

data class User(
    val id: String,
    val name: String,
    val avatar: String,
    val verified: Boolean = false,
    val verifiedType: Int = -1,
    val gender: String = "",
    val verifiedReason: String = "",
    val following: Boolean = false,
    val description: String = "",
    val followers: Int = 0,
    val friends: Int = 0,
    val statuses: Int = 0,
    /** 主页封面原图；官方号常配好几张轮播，接口里用 `;` 拼在一起。 */
    val covers: List<String> = emptyList(),
    /** 当前登录者是否把这个用户设成了「特别关注」；m.weibo.cn 每条 status 的 user 都带这个字段。 */
    val specialFollow: Boolean = false,
    val mbtype: Int = 0,
    val mbrank: Int = 0,
    val svip: Boolean = false,
    val vvip: Boolean = false,
) {
    val membership: Membership
        get() = when {
            mbtype <= 2 || mbrank <= 0 -> Membership.None
            vvip -> Membership.Vvip
            svip -> Membership.Svip
            else -> Membership.Vip
        }

    val verifiedKind: VerifiedKind
        get() = when {
            !verified -> VerifiedKind.None
            verifiedType in 1..8 -> VerifiedKind.Blue
            else -> VerifiedKind.Gold
        }

    companion object {
        fun from(o: JSONObject?): User? {
            if (o == null) return null
            val id = o.str("id")
            if (id.isBlank()) return null
            val vipData = vipIconDataOf(o)
            val mbtype = o.int("mbtype").let { if (it > 0) it else vipData?.int("mbtype") ?: 0 }
            val mbrank = o.int("mbrank").let { if (it > 0) it else vipData?.int("mbrank") ?: 0 }
            val svip = o.int("svip") > 0 || (vipData?.int("svip") ?: 0) > 0
            val vvip = o.int("vvip") > 0 || (vipData?.int("vvip") ?: 0) > 0
            val user = User(
                id = id,
                name = o.str("screen_name").ifBlank { o.str("name") },
                // 没换过头像的账号，`avatar_hd` 会给 `.../default_avatar_male_180&690` 这种占位地址（404），
                // 直接取会一直显示灰圈；跳过占位项落到 `profile_image_url` 的默认头像。
                avatar = listOf(
                    o.str("avatar_hd"),
                    o.str("avatar_large"),
                    o.str("profile_image_url"),
                    o.str("avatar"),
                    o.str("round_avatar_large"),
                    o.str("round_profile_image_url"),
                ).firstOrNull { !isPlaceholderWeiboMediaUrl(it) }.orEmpty(),
                verified = o.bool("verified", false),
                verifiedType = o.optInt("verified_type", -1),
                gender = o.str("gender").ifBlank { o.str("sex") }.trim().lowercase()
                    .let { raw ->
                        when (raw) {
                            "m", "male", "1", "男" -> "m"
                            "f", "female", "2", "女" -> "f"
                            else -> ""
                        }
                    },
                verifiedReason = o.str("verified_reason").trim(),
                following = o.bool("following", false),
                description = o.str("description"),
                followers = o.count("followers_count", o.count("followers_count_str")),
                friends = o.int("follow_count", o.int("friends_count", o.count("friends_count_str"))),
                statuses = o.count("statuses_count"),
                covers = extractUserCovers(o),
                specialFollow = o.optBoolean("special_follow", false),
                mbtype = mbtype,
                mbrank = mbrank,
                svip = svip,
                vvip = vvip,
            )
            recordUserPreview(user)
            return user
        }
    }
}

private const val USER_PREVIEW_CACHE_MAX = 400
private val userPreviewCache = SynchronizedMap<String, User>()

internal fun mergeUserPreview(existing: User?, incoming: User): User {
    if (existing == null || existing.id != incoming.id) return incoming
    return User(
        id = incoming.id,
        name = incoming.name.ifBlank { existing.name },
        avatar = incoming.avatar.ifBlank { existing.avatar },
        verified = incoming.verified || existing.verified,
        verifiedType = if (incoming.verifiedType >= 0) incoming.verifiedType else existing.verifiedType,
        gender = incoming.gender.ifBlank { existing.gender },
        verifiedReason = incoming.verifiedReason.ifBlank { existing.verifiedReason },
        following = incoming.following,
        description = incoming.description.ifBlank { existing.description },
        followers = if (incoming.followers > 0) incoming.followers else existing.followers,
        friends = if (incoming.friends > 0) incoming.friends else existing.friends,
        statuses = if (incoming.statuses > 0) incoming.statuses else existing.statuses,
        covers = if (incoming.covers.isNotEmpty()) incoming.covers else existing.covers,
        specialFollow = incoming.specialFollow || existing.specialFollow,
        mbtype = if (incoming.mbtype > 0) incoming.mbtype else existing.mbtype,
        mbrank = if (incoming.mbrank > 0) incoming.mbrank else existing.mbrank,
        svip = incoming.svip || existing.svip,
        vvip = incoming.vvip || existing.vvip,
    )
}

fun recordUserPreview(user: User) {
    val id = user.id.trim()
    if (id.isEmpty()) return
    if (userPreviewCache.size >= USER_PREVIEW_CACHE_MAX && userPreviewCache[id] == null) {
        val drop = userPreviewCache.toMap().keys.take(USER_PREVIEW_CACHE_MAX / 4)
        drop.forEach { userPreviewCache.remove(it) }
    }
    userPreviewCache[id] = mergeUserPreview(userPreviewCache[id], user)
}

fun peekUserPreview(uid: String?): User? {
    val id = uid?.trim().orEmpty()
    if (id.isEmpty()) return null
    return userPreviewCache[id]
}

internal fun clearUserPreviewCacheForTest() {
    userPreviewCache.clear()
}

private fun vipIconDataOf(o: JSONObject): JSONObject? {
    val arr = o.optJSONArray("icon_list") ?: return null
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        if (item.str("type") == "vip") return item.optJSONObject("data")
    }
    return null
}

private val CoverCrop = Regex("""^(https?://[^/]+)/crop\.[^/]+/(.+)$""")
private val SinaCoverKeyRegex = Regex("""https?://[^/]+(?:/[^/]+)+/([0-9a-zA-Z]{16,}(?:\.[a-zA-Z0-9]+)?)(?:\?.*)?$""")

/**
 * 提取封面图片的去重键：同一张微博图床封面在不同接口字段（`cover_image_phone` / `covers` / `cover_images`）里
 * 可能以不同域名（如 `wx1` / `wx3`）、协议（`http` / `https`）、尺寸段（`crop...` / `large` / `orj1080`）或查询参数出现。
 */
internal fun canonicalCoverKey(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    val match = SinaCoverKeyRegex.find(trimmed)
    if (match != null && (trimmed.contains("sinaimg.", ignoreCase = true) || trimmed.contains("weibocdn.", ignoreCase = true))) {
        return match.groupValues[1].lowercase()
    }
    return trimmed
        .substringBefore('?')
        .substringBefore('#')
        .removePrefix("https://")
        .removePrefix("http://")
        .lowercase()
}

internal fun distinctCoverUrls(urls: Iterable<String>): List<String> {
    val seen = HashSet<String>()
    val out = ArrayList<String>()
    for (url in urls) {
        if (url.isBlank()) continue
        if (seen.add(canonicalCoverKey(url))) {
            out.add(url)
        }
    }
    return out
}

/**
 * `cover_image_phone` 给的是 `crop.0.0.640.640.640/<pid>.jpg` 这种 640 方图，可能多张用 `;` 拼接。
 * 拆开后把裁剪段换成 `large`，拿到同一张的原图。
 */
internal fun coverUrls(raw: String): List<String> =
    distinctCoverUrls(
        raw.split(';')
            .map { it.trim() }
            .filter { it.startsWith("http") }
            .map { url -> CoverCrop.replace(url) { "${it.groupValues[1]}/large/${it.groupValues[2]}" } },
    )

/**
 * 兼容个人主页接口的多封面字段：
 * 1. `cover_image_phone`（`;` 拼接字符串或数组）；
 * 2. 客户端 `api.weibo.cn/2/profile` 的 `userInfo.covers` 数组（元素含 `cover` / `cover_thumbnails` / `pid`）；
 * 3. `cover_images`（字符串或含 `url` / `pic_url` / `cover_image_phone` / `cover` / `image` / `large_url` 的对象）。
 */
internal fun extractUserCovers(o: JSONObject): List<String> {
    val collected = ArrayList<String>()
    fun appendRaw(value: Any?) {
        when (value) {
            is String -> collected.addAll(coverUrls(value))
            is JSONObject -> {
                val preferred = listOf("cover", "cover_image_phone", "large_url", "url", "pic_url", "image")
                var found = false
                for (key in preferred) {
                    val v = value.opt(key)
                    if (v is String && v.isNotBlank()) {
                        val parsed = coverUrls(v)
                        if (parsed.isNotEmpty()) {
                            collected.addAll(parsed)
                            found = true
                            break
                        }
                    } else if (v is JSONObject) {
                        val before = collected.size
                        appendRaw(v)
                        if (collected.size > before) {
                            found = true
                            break
                        }
                    }
                }
                if (!found) {
                    val thumb = value.opt("cover_thumbnails")
                    if (thumb != null) appendRaw(thumb)
                }
            }
            is JSONArray -> {
                for (i in 0 until value.length()) {
                    val item = value.opt(i)
                    when (item) {
                        is String -> collected.addAll(coverUrls(item))
                        is JSONObject -> appendRaw(item)
                    }
                }
            }
        }
    }
    appendRaw(o.opt("cover_image_phone"))
    appendRaw(o.opt("covers"))
    appendRaw(o.opt("cover_images"))
    return distinctCoverUrls(collected)
}

data class Pic(
    val thumb: String,
    val large: String,
    val width: Int = 0,
    val height: Int = 0,
    /**
     * 实况图（`type=livephoto`）附带的短视频。静图、GIF 都是空串：GIF 在看图页仍按静图打开。
     * 地址可能是 `video.weibo.com/media/play?livephoto=` 这种播放页，真正的 mov 在参数里。
     */
    val live: String = "",
    /** 混排图集（`mix_media_info`）里的内嵌视频地址；非空时缩略图按九宫格占位，点开按视频播放。 */
    val videoUrl: String = "",
    val videoTitle: String = "",
    /** 视频时长（秒），> 0 时在混排缩略图右下角显示时长角标。 */
    val durationSec: Int = 0,
    /** 为 true 时看图页与保存直接沿用原始卡片/签名地址，不再把路径段改写成 `/large/`。 */
    val preserveUrl: Boolean = false,
    /** 微博图片唯一 ID（`pid` / `fid`），编辑微博保留原图时直接复用。 */
    val pid: String = "",
    /** 混排内嵌视频的稳定标识（如 `1034:...`），直链签名过期时用于换取最新播放流。 */
    val videoFid: String = "",
    /** 混排内嵌视频所属微博 ID，用于缺少 [videoFid] 时兜底刷新。 */
    val videoStatusId: String = "",
) {
    val isLive: Boolean get() = live.isNotBlank()
    val isVideo: Boolean get() = videoUrl.isNotBlank()
    fun resolvedPicId(): String = pid.ifBlank { extractPicIdFromUrl(large.ifBlank { thumb }) }
    fun resolvedVideoFid(): String = videoFid.trim().ifBlank {
        com.cobo.app.screen.extractWeiboVideoFid(videoUrl).orEmpty().trim()
    }
    fun resolvedLiveVideoUsid(): String = extractLiveVideoUsid(live)
}

/** 归一化视频封面图标识，优先抽取微博图床 pid，其次退回规范 URL，用于同条微博内视频去重。 */
internal fun canonicalVideoCoverKey(url: String): String {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return ""
    val pid = extractPicIdFromUrl(trimmed)
    if (pid.isNotBlank()) return "pid:$pid"
    val key = canonicalMediaUrl(trimmed)
    return if (key.isNotBlank()) "url:$key" else ""
}

private fun isVideoShowPageUrl(url: String): Boolean =
    url.contains("video.weibo.com/show", ignoreCase = true) ||
        url.contains("/s/video/index", ignoreCase = true)

private fun videoStreamQualityRank(url: String): Int {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return 0
    if (isVideoShowPageUrl(trimmed)) return 1
    val lower = trimmed.lowercase()
    return when {
        lower.contains("1080") || lower.contains("2160") || lower.contains("4k") -> 5
        lower.contains("720") || lower.contains("_hd") || lower.contains("hd.") ||
            lower.contains("hd_") || lower.contains("mp4_hd") -> 4
        lower.contains("_ld") || lower.contains("ld.") || lower.contains("ld_") ||
            lower.contains("mp4_ld") || lower.contains("_sd") || lower.contains("sd.") ||
            lower.contains("360") || lower.contains("480") -> 2
        else -> 3
    }
}

/** 合并同条视频的两个候选条目，保留首次出现位置并补全缺失的封面、时长、标题、fid 与更高质量直链。 */
internal fun mergeDuplicateVideoPic(
    existing: Pic,
    incoming: Pic,
    preferIncomingUrl: Boolean = false,
): Pic {
    val mergedThumb = existing.thumb.ifBlank { incoming.thumb }
    val mergedLarge = existing.large.ifBlank { incoming.large.ifBlank { mergedThumb } }
    val existingRank = videoStreamQualityRank(existing.videoUrl)
    val incomingRank = videoStreamQualityRank(incoming.videoUrl)
    val mergedUrl = when {
        existing.videoUrl.isBlank() -> incoming.videoUrl
        incoming.videoUrl.isBlank() -> existing.videoUrl
        incomingRank > existingRank -> incoming.videoUrl
        preferIncomingUrl && incomingRank == existingRank && !isVideoShowPageUrl(incoming.videoUrl) ->
            incoming.videoUrl
        else -> existing.videoUrl
    }
    val mergedFid = existing.videoFid.ifBlank { incoming.videoFid }
    return existing.copy(
        thumb = mergedThumb,
        large = mergedLarge,
        width = if (existing.width > 0) existing.width else incoming.width,
        height = if (existing.height > 0) existing.height else incoming.height,
        videoUrl = mergedUrl,
        videoTitle = existing.videoTitle.ifBlank { incoming.videoTitle },
        durationSec = if (existing.durationSec > 0) existing.durationSec else incoming.durationSec,
        pid = existing.pid.ifBlank { incoming.pid },
        videoFid = mergedFid,
        videoStatusId = existing.videoStatusId.ifBlank { incoming.videoStatusId },
    )
}

/** 判断两条视频条目是否指向同一视频：双方都有非空 fid 时严格按 fid 判定，避免误合并不同视频。 */
private fun isSameVideoPic(a: Pic, b: Pic): Boolean {
    if (!a.isVideo || !b.isVideo) return false
    val fidA = a.resolvedVideoFid()
    val fidB = b.resolvedVideoFid()
    if (fidA.isNotBlank() && fidB.isNotBlank()) {
        return fidA == fidB
    }
    val urlA = canonicalMediaUrl(a.videoUrl)
    val urlB = canonicalMediaUrl(b.videoUrl)
    if (urlA.isNotBlank() && urlA == urlB) return true
    val coverA = canonicalVideoCoverKey(a.large.ifBlank { a.thumb })
    val coverB = canonicalVideoCoverKey(b.large.ifBlank { b.thumb })
    return coverA.isNotBlank() && coverA == coverB
}

/** 对单条微博的配图/混排视频列表去重，保持原有顺序并合并重复视频的完整元数据。 */
internal fun dedupeStatusPics(pics: List<Pic>): List<Pic> {
    if (pics.size <= 1) return pics
    val out = ArrayList<Pic>(pics.size)
    for (pic in pics) {
        if (!pic.isVideo) {
            out.add(pic)
            continue
        }
        val dupIndex = out.indexOfFirst { existing -> isSameVideoPic(existing, pic) }
        if (dupIndex >= 0) {
            out[dupIndex] = mergeDuplicateVideoPic(out[dupIndex], pic)
        } else {
            out.add(pic)
        }
    }
    return out
}

/** 图集里有封面的视频数；搜索、话题等列表通道降级时除首条外都是 0。 */
internal fun videoCoverCount(pics: List<Pic>): Int = pics.count { it.isVideo && it.thumb.isNotBlank() }

/** 多视频图集里还有视频没拿到封面，说明这份数据被列表通道降级过。 */
internal fun videoPicsMissingCovers(pics: List<Pic>): Boolean {
    val videos = pics.count { it.isVideo }
    return videos >= 2 && videoCoverCount(pics) < videos
}

// 实况视频地址：m.weibo.cn 放在 videoSrc，weibo.com 的 pic_infos 放在 video。
internal fun liveVideoUrl(pic: JSONObject, fallbackType: String = ""): String {
    val type = pic.str("type")
        .ifBlank { pic.str("pic_type") }
        .ifBlank { pic.str("object_type") }
        .ifBlank { fallbackType }
        .trim()
        .lowercase()
    if (type == "gif" || type == "video") return ""
    val nestedLive = pic.optJSONObject("livephoto") ?: pic.optJSONObject("live_photo")
    val raw = pic.str("videoSrc")
        .ifBlank { pic.str("video") }
        .ifBlank { pic.str("video_hd") }
        .ifBlank { pic.str("live_photo") }
        .ifBlank { pic.str("livephoto") }
        .ifBlank { nestedLive?.str("videoSrc").orEmpty() }
        .ifBlank { nestedLive?.str("video").orEmpty() }
        .ifBlank { nestedLive?.str("url").orEmpty() }
        .trim()
    if (raw.isBlank()) return ""
    val declaredLive = type == "livephoto" || type == "live_photo" || type == "live"
    val path = raw.substringBefore('?').substringBefore('#').lowercase()
    val looksLikeLiveMov = raw.contains("livephoto=", ignoreCase = true) ||
        raw.contains("livephoto.", ignoreCase = true) ||
        path.endsWith(".mov")
    if (!declaredLive && !looksLikeLiveMov) return ""
    return unwrapLivePhoto(raw)
}

private fun upgradeWeiboMediaScheme(url: String): String {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return ""
    val absolute = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
    if (!absolute.startsWith("http://", ignoreCase = true)) return absolute
    val host = absolute.substringAfter("://").substringBefore('/').substringBefore(':').lowercase()
    return if (
        host.endsWith("sinaimg.cn") ||
        host.endsWith("sinaimg.com") ||
        host.endsWith("weibo.com") ||
        host.endsWith("weibo.cn") ||
        host.endsWith("weibocdn.com")
    ) {
        "https://" + absolute.substring("http://".length)
    } else {
        absolute
    }
}

// 裸 mov 直接请求 403，要先走 video.weibo.com 的播放页拿签名地址。已签名的原样返回（统一 https）。
internal fun livePlayUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val normalized = upgradeWeiboMediaScheme(trimmed)
    if (normalized.contains("livephoto=", ignoreCase = true)) {
        val rawParam = normalized.substringAfter("livephoto=").substringBefore('&')
        val decoded = runCatching { urlDecode(rawParam) }.getOrDefault(rawParam)
        val upgradedInner = upgradeWeiboMediaScheme(decoded)
        if (upgradedInner.isNotBlank() && upgradedInner != decoded) {
            return "https://video.weibo.com/media/play?livephoto=" + urlEncode(upgradedInner)
        }
        return normalized
    }
    if (normalized.contains("Expires=", ignoreCase = true) || normalized.contains("ssig=", ignoreCase = true)) {
        return normalized
    }
    val path = normalized.substringBefore('?').substringBefore('#').lowercase()
    if (!normalized.contains("sinaimg.cn", ignoreCase = true) || !path.endsWith(".mov")) return normalized
    return "https://video.weibo.com/media/play?livephoto=" +
        urlEncode(normalized)
}

/**
 * 为实况视频下载构造候选地址列表：优先规范化后的主地址；当已带 `Expires`/`ssig` 的地址过期返回 403 时，
 * 自动剥离旧签名并通过 `video.weibo.com/media/play?livephoto=...` 重新获取签名地址，同时兼容
 * `us.sinaimg.cn` 与 `livephoto.us.sinaimg.cn` 互切。
 */
internal fun refreshableLivePlayUrls(raw: String): List<String> {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return emptyList()
    val out = LinkedHashSet<String>()
    val primary = livePlayUrl(trimmed)
    if (primary.isNotBlank()) out.add(primary)

    val innerRaw = if (primary.contains("livephoto=", ignoreCase = true)) {
        val param = primary.substringAfter("livephoto=").substringBefore('&')
        runCatching { urlDecode(param) }.getOrDefault(param)
    } else {
        primary
    }
    val cleanInner = upgradeWeiboMediaScheme(innerRaw).substringBefore('?').substringBefore('#')
    if (cleanInner.contains("sinaimg.cn", ignoreCase = true) && cleanInner.endsWith(".mov", ignoreCase = true)) {
        out.add("https://video.weibo.com/media/play?livephoto=" + urlEncode(cleanInner))
        val altHost = when {
            cleanInner.contains("://livephoto.us.sinaimg.cn/", ignoreCase = true) ->
                cleanInner.replace("://livephoto.us.sinaimg.cn/", "://us.sinaimg.cn/", ignoreCase = true)
            cleanInner.contains("://us.sinaimg.cn/", ignoreCase = true) ->
                cleanInner.replace("://us.sinaimg.cn/", "://livephoto.us.sinaimg.cn/", ignoreCase = true)
            else -> ""
        }
        if (altHost.isNotBlank()) {
            out.add("https://video.weibo.com/media/play?livephoto=" + urlEncode(altHost))
        }
    }
    return out.toList()
}

private fun unwrapLivePhoto(raw: String): String = livePlayUrl(raw)

/**
 * 一条微博的配图。优先走 `pics[]`（m.weibo.cn 的卡片和详情都有），没有时退回
 * `pic_ids` + `pic_infos`（weibo.com 的 ajax 接口）。实况视频跟在对应那张静图上。
 */
internal fun picsOf(o: JSONObject): List<Pic> {
    val ids = o.optJSONArray("pic_ids")
    val infos = o.optJSONObject("pic_infos")
    val arr = o.optJSONArray("pics")
    if (arr != null && arr.length() > 0) {
        val parsed = buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                picOf(p)?.let(::add)
            }
        }
        // `pics` 可能整组都是占位项（图片评论的客户端通道就是这样），此时继续看 `pic_ids` / `pic_infos`。
        if (parsed.isNotEmpty()) {
            // 信息流接口可能只在 `pics[]` 中返回前 9 张，完整列表则放在 `pic_ids[]`
            // 或 `pic_infos{}` 中；且部分客户端响应只在 `pic_infos{}` 里携带实况图 `video`。
            // 先按 pid 回填已有条目的实况/尺寸信息，再合并追加缺失条目。
            val enriched = if (infos != null && infos.length() > 0) {
                parsed.map { pic ->
                    val infoObj = pic.pid.takeIf(String::isNotBlank)?.let { infos.optJSONObject(it) }
                    if (infoObj == null) {
                        pic
                    } else {
                        val rich = picOf(infoObj)
                        val enrichedLive = pic.live.ifBlank { rich?.live.orEmpty() }.ifBlank { liveVideoUrl(infoObj) }
                        pic.copy(
                            live = enrichedLive,
                            width = if (pic.width > 0) pic.width else (rich?.width ?: 0),
                            height = if (pic.height > 0) pic.height else (rich?.height ?: 0),
                        )
                    }
                }
            } else {
                parsed
            }
            val seenPids = enriched.mapNotNull { it.pid.takeIf(String::isNotBlank) }.toHashSet()
            val merged = ArrayList<Pic>(maxOf(enriched.size, ids?.length() ?: 0, infos?.length() ?: 0))
            merged.addAll(enriched)
            fun appendExtra(id: String, source: JSONObject?) {
                if (id.isBlank() || id in seenPids) return
                val extra = source?.let(::picOf)
                merged.add(
                    if (extra != null) {
                        if (extra.pid.isBlank()) extra.copy(pid = id) else extra
                    } else {
                        Pic(
                            thumb = "https://wx1.sinaimg.cn/orj360/$id.jpg",
                            large = "https://wx1.sinaimg.cn/large/$id.jpg",
                            pid = id,
                        )
                    },
                )
                seenPids.add(id)
            }
            if (ids != null) {
                for (i in 0 until ids.length()) {
                    val id = ids.optString(i).orEmpty().trim()
                    appendExtra(id, infos?.optJSONObject(id))
                }
            }
            if (infos != null) {
                val keys = infos.keys()
                while (keys.hasNext()) {
                    val id = keys.next().trim()
                    appendExtra(id, infos.optJSONObject(id))
                }
            }
            if (merged.size > enriched.size) {
                return merged
            }
            return enriched
        }
    }
    if (ids != null && ids.length() > 0) {
        return buildList {
            for (i in 0 until ids.length()) {
                val id = ids.optString(i).orEmpty()
                if (id.isBlank()) continue
                val parsed = infos?.optJSONObject(id)?.let { picOf(it) }
                if (parsed != null) {
                    add(if (parsed.pid.isBlank()) parsed.copy(pid = id) else parsed)
                } else {
                    add(
                        Pic(
                            thumb = "https://wx1.sinaimg.cn/orj360/$id.jpg",
                            large = "https://wx1.sinaimg.cn/large/$id.jpg",
                            pid = id,
                        ),
                    )
                }
            }
        }
    }
    if (infos == null || infos.length() == 0) return emptyList()
    return buildList {
        val keys = infos.keys()
        while (keys.hasNext()) {
            val id = keys.next()
            infos.optJSONObject(id)?.let { picOf(it) }?.let(::add)
        }
    }
}

private fun picOf(p: JSONObject, fallbackType: String = ""): Pic? {
    val large = p.optJSONObject("large") ?: p.optJSONObject("largest") ?: p.optJSONObject("original") ?: p.optJSONObject("mw2000")
    val thumbObj = p.optJSONObject("bmiddle") ?: p.optJSONObject("thumbnail") ?: p.optJSONObject("orj360")
    val directUrl = (p.opt("url") as? String)?.trim().orEmpty()
    val rawPid = (p.opt("pid") as? String)?.trim().orEmpty()
    val pid = if (rawPid.equals("null", ignoreCase = true) || rawPid.equals("undefined", ignoreCase = true)) "" else rawPid
    val url = directUrl
        .ifBlank { (thumbObj?.opt("url") as? String)?.trim().orEmpty() }
        .ifBlank { (large?.opt("url") as? String)?.trim().orEmpty() }
        .ifBlank { if (pid.isNotBlank()) "https://wx1.sinaimg.cn/orj360/$pid.jpg" else "" }
    val isPicVideo = p.str("type").contains("video", ignoreCase = true) ||
        p.optJSONObject("video_info") != null ||
        p.optJSONObject("media_info") != null
    val videoInfo = if (isPicVideo) {
        p.optJSONObject("video_info")?.let { extractVideoInfo(it) }
            ?: extractVideoInfo(p)
            ?: run {
                val rawVideo = p.str("videoSrc").ifBlank { p.str("video") }.ifBlank { p.str("video_hd") }
                val normalized = if (rawVideo.startsWith("//")) "https:$rawVideo" else rawVideo
                if (normalized.isNotBlank()) {
                    val fallbackFid = extractPageVideoFid(
                        page = p,
                        media = p.optJSONObject("media_info"),
                        fallbackPageUrl = normalized,
                        isActiveLive = false,
                    )
                    VideoInfo(
                        title = p.str("title"),
                        cover = url,
                        url = normalized,
                        durationSec = videoDurationSec(p, p.optJSONObject("media_info")),
                        fid = fallbackFid,
                    )
                } else {
                    null
                }
            }
    } else {
        null
    }
    val thumbUrl = normalizeWeiboMediaUrl(url.ifBlank { videoInfo?.cover.orEmpty() })
    val largeCandidate = (large?.opt("url") as? String)?.trim()?.takeIf { it.isNotBlank() }
        ?: if (pid.isNotBlank() && directUrl.isBlank()) "https://wx1.sinaimg.cn/large/$pid.jpg" else com.cobo.app.ui.toLargeSinaImageUrl(thumbUrl)
    val largeUrl = normalizeWeiboMediaUrl(largeCandidate).ifBlank { thumbUrl }
    if (thumbUrl.isBlank() && large == null && videoInfo == null) return null
    val liveUrl = if (videoInfo == null) liveVideoUrl(p, fallbackType = fallbackType) else ""
    // 客户端通道的图片评论会在 `pics` 里塞一条占位项（`{"pid": null, "url": ".../orj360/&690"}`），
    // 真图在旁边的 `pic` 字段。占位地址没有真实文件名，当成配图只会渲染出一个空灰块。
    if (videoInfo == null && liveUrl.isBlank() &&
        isPlaceholderWeiboMediaUrl(thumbUrl) && isPlaceholderWeiboMediaUrl(largeUrl)
    ) {
        return null
    }
    val geo = large?.optJSONObject("geo") ?: p.optJSONObject("geo")
    val resolvedPid = pid.ifBlank { extractPicIdFromUrl(largeUrl.ifBlank { thumbUrl }) }
    return Pic(
        thumb = thumbUrl,
        large = largeUrl,
        width = geo?.int("width") ?: large?.int("width") ?: p.int("width"),
        height = geo?.int("height") ?: large?.int("height") ?: p.int("height"),
        live = liveUrl,
        videoUrl = videoInfo?.url.orEmpty(),
        videoTitle = videoInfo?.title.orEmpty(),
        durationSec = videoInfo?.durationSec ?: 0,
        pid = resolvedPid,
        videoFid = videoInfo?.fid.orEmpty(),
    )
}

/**
 * 微博图床的占位地址（如 `https://ss1.sinaimg.cn/orj360/&690`、`.../default_avatar_male_180&690`）
 * 没有真实文件名，请求一律 404：图片评论的 `pics` 用它凑数（真图在旁边的 `pic` 字段），
 * 没换过头像的账号用它冒充 `avatar_hd`。这类地址不能当成可加载的媒体。
 */
private fun isPlaceholderWeiboMediaUrl(url: String): Boolean {
    if (url.isBlank()) return true
    val name = url.substringBefore('?').substringBefore('#').substringAfterLast('/')
    return name.isBlank() || name.contains('&') || name.equals("null", ignoreCase = true)
}

/**
 * 解析混排图集 `mix_media_info.items`（同时包含图片与视频的九宫格/多图微博）。
 * 返回 `null` 表示该条微博未携带 `mix_media_info`，交由传统 `pics` + `page_info` 流程处理。
 */
internal fun mixMediaPicsOf(o: JSONObject): List<Pic>? {
    val items = o.optJSONObject("mix_media_info")?.optJSONArray("items") ?: return null
    if (items.length() == 0) return null
    val out = ArrayList<Pic>(items.length())
    for (i in 0 until items.length()) {
        val entry = items.optJSONObject(i) ?: continue
        val type = entry.str("type")
        val entryId = entry.str("id")
        val data = entry.optJSONObject("data") ?: continue
        val isVideoEntry = type.contains("video", ignoreCase = true) ||
            data.str("object_type").equals("video", ignoreCase = true) ||
            data.optJSONObject("media_info") != null
        when {
            isVideoEntry -> videoGridPicOf(data, entryId)?.let(out::add)
            else -> picOf(data, fallbackType = type)?.let(out::add)
        }
    }
    return out.takeIf { it.isNotEmpty() }
}

/** 混排视频条目的封面可能挂在 `page_info` 内，逐层兜底，避免九宫格只剩空白占位。 */
private fun videoPayloadCover(data: JSONObject, media: JSONObject?): String {
    val direct = videoCoverUrl(data, media, emptyList())
    if (direct.isNotBlank()) return direct
    val pageInfo = data.optJSONObject("page_info") ?: return ""
    val nested = videoCoverUrl(pageInfo, pageInfo.optJSONObject("media_info"), emptyList())
    if (nested.isNotBlank()) return nested
    return pageInfo.optJSONObject("page_pic")?.str("url").orEmpty()
}

private fun videoGridPicOf(data: JSONObject, fallbackEntryId: String = ""): Pic? {
    val parsed = extractVideoInfo(data)
    val fallbackFid = fallbackEntryId.trim().takeIf { it.contains(":") }
    val info = parsed ?: fallbackFid?.let { fid ->
        val media = data.optJSONObject("media_info")
        VideoInfo(
            title = data.str("page_title").ifBlank { data.str("title") }.ifBlank { data.str("content1") },
            cover = videoPayloadCover(data, media),
            url = "https://video.weibo.com/show?fid=$fid",
            durationSec = videoDurationSec(data, media),
            fid = fid,
        )
    } ?: return null
    val resolvedFid = info.fid.ifBlank { fallbackFid.orEmpty() }
    val media = data.optJSONObject("media_info")
    val pagePic = data.optJSONObject("page_pic")
    val picBig = media?.optJSONObject("pic_info")?.optJSONObject("pic_big")
    val w = pagePic?.int("width")?.takeIf { it > 0 }
        ?: picBig?.int("width")?.takeIf { it > 0 }
        ?: media?.int("video_width") ?: 0
    val h = pagePic?.int("height")?.takeIf { it > 0 }
        ?: picBig?.int("height")?.takeIf { it > 0 }
        ?: media?.int("video_height") ?: 0
    val cover = info.cover.ifBlank { videoPayloadCover(data, media) }
    return Pic(
        thumb = cover,
        large = cover,
        width = w,
        height = h,
        videoUrl = info.url,
        videoTitle = info.title,
        durationSec = info.durationSec,
        videoFid = resolvedFid,
    )
}

internal fun isLivePageInfo(page: JSONObject): Boolean {
    val type = page.str("type").lowercase()
    val objType = page.str("object_type").lowercase()
    if (type == "live" || objType == "live" || objType == "wblive" || objType == "chatroom") return true
    val media = page.optJSONObject("media_info")
    if (media != null && (
            media.str("live_id").isNotBlank() ||
                media.has("live_status") ||
                media.optInt("is_live", 0) == 1 ||
                media.optBoolean("is_live", false)
            )
    ) {
        return true
    }
    val urlCandidates = listOf(
        page.str("page_url"),
        page.str("scheme"),
        page.optJSONObject("page_pic")?.str("scheme").orEmpty(),
        media?.str("open_scheme").orEmpty(),
        media?.str("stream_url").orEmpty(),
        media?.str("h5_url").orEmpty(),
    )
    return urlCandidates.any { it.isNotBlank() && com.cobo.app.ui.isWeiboLiveLink(it) }
}

private fun isRoomPlayWrapperUrl(url: String): Boolean =
    url.contains("wblive-out.api.weibo.com/2/wblive/room/play", ignoreCase = true)

private fun normalizeLiveCandidateUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank() || isRoomPlayWrapperUrl(trimmed)) return ""
    val absolute = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
    if (!absolute.startsWith("http://", ignoreCase = true) && !absolute.startsWith("https://", ignoreCase = true)) {
        return ""
    }
    return if (absolute.startsWith("http://", ignoreCase = true) &&
        (absolute.contains("weibocdn.com", ignoreCase = true) ||
            absolute.contains("weibo.com", ignoreCase = true) ||
            absolute.contains("sinaimg.cn", ignoreCase = true) ||
            absolute.contains("alicdn.com", ignoreCase = true))
    ) {
        "https://" + absolute.substring("http://".length)
    } else {
        absolute
    }
}

private fun firstNonBlankLiveUrl(vararg candidates: String): String {
    for (candidate in candidates) {
        val normalized = normalizeLiveCandidateUrl(candidate)
        if (normalized.isNotBlank()) return normalized
    }
    return ""
}

private fun extractLiveReplayUrl(page: JSONObject, media: JSONObject?): String {
    val streamInfo = media?.optJSONObject("stream_info") ?: page.optJSONObject("stream_info")
    val streamReplayObj = streamInfo?.optJSONObject("replay_url")
    val mediaReplayObj = media?.optJSONObject("replay_url")
    val mediaReplayInfo = media?.optJSONObject("replay_info") ?: page.optJSONObject("replay_info")
    return firstNonBlankLiveUrl(
        media?.str("replay_origin_url").orEmpty(),
        page.str("replay_origin_url"),
        streamReplayObj?.str("origin").orEmpty(),
        streamReplayObj?.str("hd").orEmpty(),
        streamReplayObj?.str("ld").orEmpty(),
        streamReplayObj?.str("hls").orEmpty(),
        streamReplayObj?.str("url").orEmpty(),
        if (streamReplayObj == null) streamInfo?.str("replay_url").orEmpty() else "",
        streamInfo?.str("replay_origin_url").orEmpty(),
        streamInfo?.str("replay_hd").orEmpty(),
        streamInfo?.str("replay_ld").orEmpty(),
        mediaReplayObj?.str("origin").orEmpty(),
        mediaReplayObj?.str("hd").orEmpty(),
        mediaReplayObj?.str("ld").orEmpty(),
        mediaReplayObj?.str("hls").orEmpty(),
        mediaReplayObj?.str("url").orEmpty(),
        if (mediaReplayObj == null) media?.str("replay_url").orEmpty() else "",
        media?.str("replay_hd").orEmpty(),
        page.str("replay_hd"),
        media?.str("replay_ld").orEmpty(),
        page.str("replay_ld"),
        mediaReplayInfo?.str("replay_origin_url").orEmpty(),
        mediaReplayInfo?.str("replay_hd").orEmpty(),
        mediaReplayInfo?.str("replay_ld").orEmpty(),
        mediaReplayInfo?.str("url").orEmpty(),
        mediaReplayInfo?.str("hls").orEmpty(),
        firstPlaybackUrl(media?.optJSONArray("playback_list")),
        firstPlaybackUrl(streamInfo?.optJSONArray("playback_list")),
    )
}

internal fun extractVideoInfo(page: JSONObject, fallbackPics: List<Pic> = emptyList()): VideoInfo? {
    val media = page.optJSONObject("media_info")
    val urlsObj = page.optJSONObject("urls")
    val livePage = isLivePageInfo(page)
    val liveStatus = media?.optInt("live_status", -1)?.takeIf { it >= 0 }
        ?: media?.optInt("real_status", -1)?.takeIf { it >= 0 }
        ?: page.optInt("live_status", -1).takeIf { it >= 0 }
        ?: media?.optInt("status", -1)?.takeIf { it >= 0 }
        ?: -1
    val liveId = if (livePage) {
        media?.str("live_id")?.takeIf { it.isNotBlank() }
            ?: page.str("object_id").takeIf { it.contains(":") && !it.startsWith("1034:") }
            ?: listOf(
                page.str("page_url"),
                page.str("scheme"),
                page.optJSONObject("page_pic")?.str("scheme").orEmpty(),
                media?.str("open_scheme").orEmpty(),
                media?.str("stream_url").orEmpty(),
                media?.str("h5_url").orEmpty(),
            ).firstNotNullOfOrNull { candidate ->
                candidate.takeIf { it.isNotBlank() }?.let { com.cobo.app.ui.extractWeiboLiveId(it) }
            }
    } else {
        null
    }
    val explicitReplayUrl = if (livePage) extractLiveReplayUrl(page, media) else ""
    val liveIsReplay = livePage && (liveStatus == 3 || explicitReplayUrl.isNotBlank())
    val directUrl = if (livePage) {
        if (liveIsReplay) {
            explicitReplayUrl
                .ifBlank { normalizeLiveCandidateUrl(media?.str("stream_url_hd").orEmpty()) }
                .ifBlank { normalizeLiveCandidateUrl(media?.str("stream_url").orEmpty()) }
        } else {
            ""
        }
    } else {
        media?.str("stream_url_hd")
            ?.ifBlank { media.str("stream_url") }
            ?.ifBlank { media.str("mp4_720p_mp4") }
            ?.ifBlank { media.str("mp4_hd_url") }
            ?.ifBlank { media.str("mp4_sd_url") }
            .orEmpty()
            .ifBlank { firstPlaybackUrl(media?.optJSONArray("playback_list")) }
            .ifBlank { urlsObj?.str("mp4_720p_mp4").orEmpty() }
            .ifBlank { urlsObj?.str("mp4_hd_mp4").orEmpty() }
            .ifBlank { urlsObj?.str("mp4_ld_mp4").orEmpty() }
            .ifBlank { urlsObj?.str("hevc_mp4_hd").orEmpty() }
            .ifBlank { urlsObj?.str("stream_url_hd").orEmpty() }
            .ifBlank { urlsObj?.str("stream_url").orEmpty() }
    }
    val fallbackLiveStream = if (livePage && !liveIsReplay) {
        media?.str("live_hd").orEmpty()
            .ifBlank { media?.str("live_ld").orEmpty() }
            .ifBlank { media?.str("stream_url_hd").orEmpty() }
            .ifBlank { media?.str("stream_url").orEmpty() }
    } else {
        ""
    }
    val fallbackPageUrl = if (livePage && liveId != null) {
        "https://weibo.com/l/wblive/m/show/$liveId"
    } else {
        media?.str("h5_url").orEmpty()
            .ifBlank { page.str("page_url") }
            .ifBlank { page.optJSONObject("page_pic")?.str("scheme").orEmpty() }
            .ifBlank { media?.str("open_scheme").orEmpty() }
            .ifBlank {
                page.str("object_id").takeIf { it.isNotBlank() }
                    ?.let { "https://video.weibo.com/show?fid=$it" }
                    .orEmpty()
            }
    }
    val resolvedUrl = directUrl.ifBlank {
        if (livePage && liveId != null) {
            "https://weibo.com/l/wblive/m/show/$liveId"
        } else {
            val unwrapped = com.cobo.app.ui.unwrapWeiboLink(fallbackPageUrl)
            com.cobo.app.ui.resolveWeiboLink(unwrapped)
                ?: unwrapped.ifBlank { fallbackLiveStream }
        }
    }
    if (resolvedUrl.isBlank()) return null
    val title = page.str("page_title")
        .ifBlank { page.str("title") }
        .ifBlank { page.str("content1") }
        .ifBlank { media?.str("kol_title").orEmpty() }
        .ifBlank { media?.str("next_title").orEmpty() }
    val fid = extractPageVideoFid(page, media, fallbackPageUrl, livePage && !liveIsReplay)
    return VideoInfo(
        title = title,
        cover = videoCoverUrl(page, media, fallbackPics),
        url = resolvedUrl,
        durationSec = if (livePage && !liveIsReplay) 0 else videoDurationSec(page, media),
        isLive = livePage && !liveIsReplay,
        fid = fid,
    )
}

private val DigitsOnlyPattern = Regex("""^\d{6,}$""")

private val StrictWeiboVideoFidFullPattern = Regex("""^1034:[0-9a-zA-Z_-]{6,}$""")
private val StrictWeiboVideoFidPattern = Regex("""\b(1034:[0-9a-zA-Z_-]{6,})\b""")

internal fun extractExtraVideosFromUrlStruct(
    urlStruct: JSONArray,
    primaryVideo: VideoInfo?,
    existingPics: List<Pic>,
    statusId: String,
    primaryOwnCoverUrl: String = "",
    onMatchedFidless: ((fid: String, urlKey: String, coverKey: String) -> Unit)? = null,
): List<Pic> {
    val knownFids = HashSet<String>()
    val fidlessUrlKeys = HashSet<String>()
    val fidlessCoverKeys = HashSet<String>()
    val primaryFid = primaryVideo?.fid?.trim().orEmpty().ifBlank {
        primaryVideo?.url?.let { raw ->
            StrictWeiboVideoFidPattern.find(com.cobo.app.platform.urlDecode(raw))?.groupValues?.getOrNull(1)
        }.orEmpty()
    }
    if (primaryFid.isNotBlank()) {
        knownFids.add(primaryFid)
    } else if (primaryVideo != null) {
        canonicalMediaUrl(primaryVideo.url).takeIf { it.isNotBlank() }?.let(fidlessUrlKeys::add)
        canonicalVideoCoverKey(primaryOwnCoverUrl).takeIf { it.isNotBlank() }?.let(fidlessCoverKeys::add)
    }
    existingPics.forEach { p ->
        if (!p.isVideo) return@forEach
        val resolvedFid = p.resolvedVideoFid().ifBlank {
            StrictWeiboVideoFidPattern.find(com.cobo.app.platform.urlDecode(p.videoUrl))?.groupValues?.getOrNull(1)
                .orEmpty()
        }
        if (resolvedFid.isNotBlank()) {
            knownFids.add(resolvedFid)
        } else {
            canonicalMediaUrl(p.videoUrl).takeIf { it.isNotBlank() }?.let(fidlessUrlKeys::add)
            canonicalVideoCoverKey(p.large.ifBlank { p.thumb }).takeIf { it.isNotBlank() }?.let(fidlessCoverKeys::add)
        }
    }

    val out = ArrayList<Pic>()
    for (i in 0 until urlStruct.length()) {
        val entry = urlStruct.optJSONObject(i) ?: continue
        val oriUrl = entry.str("ori_url")
        if (oriUrl.contains("100808") || entry.str("url_title").endsWith("超话")) continue
        val actionOid = entry.optJSONObject("actionlog")?.str("oid").orEmpty()
        val candidates = listOf(
            entry.str("object_id"),
            actionOid,
            oriUrl,
            entry.str("long_url"),
            entry.str("page_url"),
            entry.str("short_url"),
        )
        // 只认微博视频专属对象前缀 1034:...，绝不把超话（1022:100808...）、文章或外部网页链接误判为视频。
        val fid = candidates.firstNotNullOfOrNull { raw ->
            if (raw.isBlank()) return@firstNotNullOfOrNull null
            val decoded = runCatching { com.cobo.app.platform.urlDecode(raw) }.getOrDefault(raw)
            StrictWeiboVideoFidPattern.find(decoded)?.groupValues?.getOrNull(1)
                ?: StrictWeiboVideoFidPattern.find(raw)?.groupValues?.getOrNull(1)
        } ?: continue
        if (!knownFids.add(fid)) continue

        val nestedInfo = entry.optJSONObject("page_info")?.let { extractVideoInfo(it) }
            ?: entry.optJSONObject("media_info")?.let { extractVideoInfo(entry) }
        val title = nestedInfo?.title?.ifBlank { entry.str("url_title") } ?: entry.str("url_title")
        val cover = nestedInfo?.cover.orEmpty()
            .ifBlank { videoPayloadCover(entry, entry.optJSONObject("media_info")) }
        val url = nestedInfo?.url?.ifBlank { "https://video.weibo.com/show?fid=$fid" }
            ?: "https://video.weibo.com/show?fid=$fid"
        val urlKey = canonicalMediaUrl(url)
        val coverKey = canonicalVideoCoverKey(cover)
        val matchesFidless = (urlKey.isNotBlank() && urlKey in fidlessUrlKeys) ||
            (coverKey.isNotBlank() && coverKey in fidlessCoverKeys)
        if (matchesFidless) {
            onMatchedFidless?.invoke(fid, urlKey, coverKey)
            continue
        }
        out.add(
            Pic(
                thumb = cover,
                large = cover,
                videoUrl = url,
                videoTitle = title,
                durationSec = nestedInfo?.durationSec ?: 0,
                videoFid = fid,
                videoStatusId = statusId,
            ),
        )
    }
    return out
}

/** 收集 page_info 下全部清晰度候选视频流的规范键，避免 pics[] 与 page_info 清晰度不同导致去重失配。 */
private fun collectPageVideoUrlKeys(page: JSONObject?, video: VideoInfo): Set<String> {
    val keys = HashSet<String>()
    fun record(raw: String?) {
        val value = raw?.trim().orEmpty()
        if (value.isBlank()) return
        val key = canonicalMediaUrl(value)
        if (key.isNotBlank()) keys.add(key)
    }
    record(video.url)
    if (page == null) return keys
    val media = page.optJSONObject("media_info")
    val urlsObj = page.optJSONObject("urls")
    listOf(
        page.str("page_url"),
        media?.str("stream_url_hd"),
        media?.str("stream_url"),
        media?.str("mp4_720p_mp4"),
        media?.str("mp4_hd_url"),
        media?.str("mp4_sd_url"),
        media?.str("h5_url"),
        urlsObj?.str("mp4_720p_mp4"),
        urlsObj?.str("mp4_hd_mp4"),
        urlsObj?.str("mp4_ld_mp4"),
        urlsObj?.str("hevc_mp4_hd"),
        urlsObj?.str("stream_url_hd"),
        urlsObj?.str("stream_url"),
    ).forEach(::record)
    val playbackList = media?.optJSONArray("playback_list")
    if (playbackList != null) {
        for (i in 0 until playbackList.length()) {
            val item = playbackList.optJSONObject(i) ?: continue
            val playInfo = item.optJSONObject("play_info") ?: continue
            record(playInfo.str("url"))
        }
    }
    return keys
}

internal fun extractPageVideoFid(
    page: JSONObject,
    media: JSONObject?,
    fallbackPageUrl: String,
    isActiveLive: Boolean,
): String {
    if (isActiveLive) return ""
    // 只采纳微博视频对象前缀 1034:...，避免把 1022:... 超话/卡片容器 OID 误判为视频 fid。
    val directCandidates = listOf(
        page.str("object_id"),
        media?.str("object_id").orEmpty(),
        media?.str("fid").orEmpty(),
        page.str("fid"),
        page.optJSONObject("actionlog")?.str("oid").orEmpty(),
        media?.str("oid").orEmpty(),
    )
    for (raw in directCandidates) {
        val trimmed = raw.trim()
        if (trimmed.isNotBlank() && StrictWeiboVideoFidFullPattern.matches(trimmed)) {
            return trimmed
        }
    }
    val urlCandidates = listOf(
        fallbackPageUrl,
        page.str("page_url"),
        media?.str("h5_url").orEmpty(),
        page.str("scheme"),
        media?.str("open_scheme").orEmpty(),
        page.optJSONObject("page_pic")?.str("scheme").orEmpty(),
        media?.str("stream_url_hd").orEmpty(),
        media?.str("stream_url").orEmpty(),
    )
    for (candidate in urlCandidates) {
        if (candidate.isBlank()) continue
        val decoded = runCatching { com.cobo.app.platform.urlDecode(candidate) }.getOrDefault(candidate)
        StrictWeiboVideoFidPattern.find(decoded)?.groupValues?.getOrNull(1)?.let { return it }
        StrictWeiboVideoFidPattern.find(candidate)?.groupValues?.getOrNull(1)?.let { return it }
    }
    val mediaId = media?.str("media_id")?.trim().orEmpty()
    return when {
        StrictWeiboVideoFidFullPattern.matches(mediaId) -> mediaId
        DigitsOnlyPattern.matches(mediaId) -> "1034:$mediaId"
        else -> ""
    }
}

private fun videoDurationSec(page: JSONObject, media: JSONObject?): Int {
    val candidates = listOf(
        media?.optDouble("duration", 0.0) ?: 0.0,
        media?.optDouble("video_duration", 0.0) ?: 0.0,
        page.optDouble("duration", 0.0),
        page.optDouble("video_duration", 0.0),
    )
    val raw = candidates.firstOrNull { !it.isNaN() && it > 0.0 } ?: return 0
    return raw.roundToInt().coerceAtLeast(1)
}

data class VideoInfo(
    val title: String,
    val cover: String,
    val url: String,
    val durationSec: Int = 0,
    val isLive: Boolean = false,
    /** 微博视频稳定标识（如 `1034:...`），直链签名过期时用于重新换取最新播放流。 */
    val fid: String = "",
    /** 所属微博 ID，缺少 [fid] 时（含旧版本地快照）兜底重拉单条微博刷新直链。 */
    val statusId: String = "",
)

data class BigPicInfo(
    val url: String,
    val scheme: String = "",
    val title: String = "",
    val subtitle: String = "",
    /** `true` 表示需要撑满宽度的预览大图卡片（`bigPic`/`wbox`/`card_type=107`）；`false` 表示普通链接/微博小图卡片。 */
    val isLarge: Boolean = true,
)

data class VoteOption(
    val id: String,
    val title: String,
    val pic: String = "",
    val partNum: String = "",
    val partRatio: Float = 0f,
    val selected: Boolean = false,
) {
    /** 保留一位小数，整数比例不带 `.0`。 */
    val ratioLabel: String
        get() {
            val tenths = (partRatio * 10).roundToInt()
            return if (tenths % 10 == 0) "${tenths / 10}%" else "${tenths / 10}.${tenths % 10}%"
        }
}

data class VoteInfo(
    val id: String,
    val title: String,
    val sk: String = "",
    val status: Int = 1,
    val isMultiSelect: Boolean = false,
    val maxSelect: Int = 1,
    val endTimeStr: String = "",
    val partNum: Int = 0,
    val parted: Boolean = false,
    val options: List<VoteOption> = emptyList(),
    val author: User? = null,
) {
    val isExpired: Boolean get() = status == 0

    /** 接口的截止文案自带「截止时间」前缀；其它形式（如剩余时间）原样展示。 */
    val deadlineLabel: String
        get() = endTimeStr.trim().let {
            if (it.startsWith("截止时间")) "${it.removePrefix("截止时间").trim()} 截止" else it
        }
}

private val VoteIdParamRegex = Regex("""vote_id=([0-9a-zA-Z_\-]+)""")
private val VotePageIdRegex = Regex("""231716([0-9a-zA-Z_\-]+)""")

fun extractVoteId(text: String?): String? {
    if (text.isNullOrBlank()) return null
    val match = VoteIdParamRegex.find(text)
    if (match != null) return match.groupValues[1]
    val match2 = VotePageIdRegex.find(text)
    if (match2 != null) return match2.groupValues[1]
    return null
}

fun extractVoteIdFromUrlStruct(arr: JSONArray?): String? {
    if (arr == null) return null
    for (i in 0 until arr.length()) {
        val item = arr.optJSONObject(i) ?: continue
        for (field in listOf("ori_url", "long_url", "h5_target_url", "page_id")) {
            val v = item.str(field)
            val vid = extractVoteId(v)
            if (vid != null) return vid
        }
    }
    return null
}

fun parseVoteInfoJson(voteId: String, sk: String, vi: JSONObject, fallbackAuthor: User? = null): VoteInfo {
    val authorObj = vi.optJSONObject("launch_userinfo")
    val author = if (authorObj != null) {
        User(
            id = authorObj.str("uid"),
            name = authorObj.str("name"),
            avatar = authorObj.str("avatar_large").ifBlank { authorObj.str("avatar") },
            svip = authorObj.str("logo").contains("gold") || authorObj.str("logo").contains("vip"),
        )
    } else fallbackAuthor

    val options = ArrayList<VoteOption>()
    val optArr = vi.optJSONArray("option_list") ?: vi.optJSONArray("vote_list")
    if (optArr != null) {
        for (i in 0 until optArr.length()) {
            val opt = optArr.optJSONObject(i) ?: continue
            val ratio = opt.optDouble("part_ratio", 0.0).toFloat()
            val normalizedRatio = if (ratio in 0.0f..1.0f) ratio * 100f else ratio
            options.add(
                VoteOption(
                    id = opt.str("id"),
                    title = opt.str("title").ifBlank { opt.str("content") },
                    pic = opt.str("pic"),
                    partNum = opt.str("part_num"),
                    partRatio = normalizedRatio,
                    selected = opt.int("selected") > 0,
                )
            )
        }
    }

    val limited = vi.int("limited", vi.int("maximum", 1))
    return VoteInfo(
        id = vi.str("id", voteId),
        title = vi.str("title").ifBlank { vi.str("content") },
        sk = sk,
        status = vi.int("status", vi.int("state", 1)),
        isMultiSelect = limited > 1 || vi.int("is_multi_select") > 0,
        maxSelect = limited,
        endTimeStr = vi.str("end_time_str").ifBlank { vi.str("show_str") },
        partNum = vi.int("part_num", vi.int("part_info")),
        parted = vi.int("parted") > 0,
        options = options,
        author = author,
    )
}

/**
 * 微博发布/可见范围。
 * 对应接口 `visible: { type, list_id }` 与非公开条目的 `title.text`：
 * `0` 公开、`1` 仅自己可见、`2` 密友可见、`3` 指定分组可见、`6` 仅好友可见、`10` 仅粉丝可见。
 */
data class StatusVisibility(
    val type: Int,
    val label: String,
    val listId: String = "",
) {
    val isPublic: Boolean get() = type == 0
}

private fun isVisibilityTitle(title: String): Boolean {
    return title == "公开" ||
        title == "好友圈" ||
        title == "私密" ||
        title.contains("可见") ||
        title.contains("好友") ||
        title.contains("自己") ||
        title.contains("粉丝") ||
        title.contains("密友") ||
        title.contains("分组")
}

internal fun defaultVisibilityLabel(type: Int, hint: String = ""): String = when (type) {
    0 -> "公开"
    1 -> hint.ifBlank { "仅自己可见" }
    2 -> hint.ifBlank { "密友可见" }
    3 -> hint.ifBlank { "指定分组可见" }
    6 -> hint.ifBlank { "仅好友可见" }
    10 -> hint.ifBlank { "仅粉丝可见" }
    else -> hint.ifBlank { "部分可见" }
}

internal fun parseStatusVisibility(o: JSONObject): StatusVisibility? {
    val visObj = o.optJSONObject("visible")
    val rawTitle = o.optJSONObject("title")?.str("text")?.trim().orEmpty()
    val visibilityTitle = rawTitle.takeIf { it.isNotBlank() && isVisibilityTitle(it) }.orEmpty()

    if (visObj == null) {
        return when (visibilityTitle) {
            "公开" -> StatusVisibility(type = 0, label = "公开")
            "仅自己可见", "私密" -> StatusVisibility(type = 1, label = "仅自己可见")
            "密友可见", "密友" -> StatusVisibility(type = 2, label = visibilityTitle)
            "仅好友可见", "好友圈" -> StatusVisibility(type = 6, label = visibilityTitle)
            "仅粉丝可见", "仅粉丝", "粉丝可见" -> StatusVisibility(type = 10, label = visibilityTitle)
            else -> if (visibilityTitle.isNotBlank()) StatusVisibility(type = -1, label = visibilityTitle) else null
        }
    }

    val type = visObj.int("type", 0)
    val listId = visObj.str("list_idstr").ifBlank { visObj.str("list_id") }
        .takeIf { it.isNotBlank() && it != "0" }
        .orEmpty()
    return StatusVisibility(
        type = type,
        label = defaultVisibilityLabel(type, visibilityTitle),
        listId = listId,
    )
}

data class Status(
    val id: String,
    val mid: String,
    val textHtml: String,
    val createdAt: String,
    val source: String,
    val user: User?,
    val pics: List<Pic> = emptyList(),
    val video: VideoInfo? = null,
    val bigPic: BigPicInfo? = null,
    val retweeted: Status? = null,
    val reposts: Int = 0,
    val comments: Int = 0,
    val attitudes: Int = 0,
    val liked: Boolean = false,
    val favorited: Boolean = false,
    val region: String = "",
    val editCount: Int = 0,
    val isVote: Boolean = false,
    val voteId: String? = null,
    val visibility: StatusVisibility? = null,
    /** 服务端标记的长微博。信息流按官方 140 字规则折叠时以它为准。 */
    val isLongText: Boolean = false,
    /**
     * 长微博在信息流里的折叠版正文（官方在 280 个半角宽度处截断）。
     * 只有拿得到全文时才有值；拿不到时 [textHtml] 本身就是服务端截断过的版本。
     */
    val foldedTextHtml: String? = null,
    /**
     * 服务端标注的总配图数量；超过 9 张时列表接口常将 `pics` / `pic_ids` 截断为前 9 张，
     * 需要靠该值显示 `+X` 并按需补拉详情。
     */
    val picNum: Int = 0,
    val isTop: Boolean = false,
    /** 收藏时间戳（毫秒）；仅云端收藏响应显式提供 `favorited_time` / `fav_time` 时写入，0 表示未知。 */
    val favoritedTimeMillis: Long = 0L,
) {
    val plainText: String get() = stripHtml(textHtml)

    companion object {
        fun from(o: JSONObject?, fullText: Boolean = false): Status? = parse(o, 0, fullText)

        private fun parse(o: JSONObject?, depth: Int, fullText: Boolean = false): Status? {
            if (o == null) return null
            val id = o.str("idstr").ifBlank { o.str("id") }.ifBlank { o.str("mid") }
            if (id.isBlank()) return null

            val mixPics = mixMediaPicsOf(o)
            var pics = mixPics ?: picsOf(o)
            if (pics.isEmpty() && mixPics == null) {
                val thumbSingle = normalizeWeiboMediaUrl(
                    (o.opt("bmiddle_pic") as? String)
                        ?: (o.opt("thumbnail_pic") as? String)
                        ?: (o.opt("original_pic") as? String)
                        ?: "",
                )
                val largeSingle = normalizeWeiboMediaUrl((o.opt("original_pic") as? String).orEmpty())
                    .ifBlank { thumbSingle }
                if (thumbSingle.isNotBlank()) {
                    pics = listOf(Pic(thumb = thumbSingle, large = largeSingle))
                }
            }

            var video: VideoInfo? = null
            val page = o.optJSONObject("page_info")
            if (mixPics != null) {
                // 混排仅含一条视频时仍按普通单视频大卡呈现；多条（含图片+视频混排）全部进缩略图网格。
                if (mixPics.size == 1 && mixPics[0].isVideo) {
                    val only = mixPics[0]
                    video = VideoInfo(
                        title = only.videoTitle,
                        cover = only.large.ifBlank { only.thumb },
                        url = only.videoUrl,
                        durationSec = only.durationSec,
                        fid = only.videoFid,
                        statusId = only.videoStatusId.ifBlank { id },
                    )
                    pics = emptyList()
                }
            } else if (page != null && (page.str("type") == "video" || page.str("object_type") == "video" || isLivePageInfo(page))) {
                // m.weibo.cn 把视频标成 type=video；weibo.com 网页版（关注分组那条流）给的是
                // type=11 + object_type=video，只认 type 会把视频当成纯文字。
                video = extractVideoInfo(page, pics)?.let { info ->
                    if (info.statusId.isBlank()) info.copy(statusId = id) else info
                }
            } else if (page != null && pics.isEmpty()) {
                val pageUrlRaw = page.str("page_url")
                    .ifBlank { page.optJSONObject("page_pic")?.str("scheme").orEmpty() }
                    .ifBlank { page.str("scheme") }
                val pageUrl = com.cobo.app.ui.unwrapWeiboLink(pageUrlRaw)
                val resolvedTarget = com.cobo.app.ui.resolveWeiboLink(pageUrl) ?: pageUrl
                val isLiveTarget = com.cobo.app.ui.isWeiboLiveLink(resolvedTarget)
                if (isLiveTarget || com.cobo.app.ui.isVideoLink(resolvedTarget)) {
                    video = VideoInfo(
                        title = page.str("page_title").ifBlank { page.str("content1") },
                        cover = videoCoverUrl(page, page.optJSONObject("media_info"), emptyList()),
                        url = resolvedTarget,
                        isLive = isLiveTarget,
                        fid = com.cobo.app.screen.extractWeiboVideoFid(resolvedTarget).orEmpty(),
                        statusId = id,
                    )
                }
            }

            val retweetedObj = o.optJSONObject("retweeted_status")
            var retweeted = if (depth < 2) parse(retweetedObj, depth + 1, fullText = false) else null

            val longTextObj = o.optJSONObject("longText")
            val longContent = extractLongTextContent(o)
            val longTextFlag = hasLongTextFlag(o)
            val hasFullText = fullText || longContent != null
            val serverText = o.str("text")
            // 服务端自己截断的长文尾部带「…展开」标记；正文一旦补上自己的入口，这个尾巴要先去干净。
            // 已有完整正文时保留原文本结构交由 formatContainerTextToHtml 处理，避免误拆 HTML 后二次转义实体，
            // 尾部残留的「…全文 / …展开」在格式化后统一剥离。
            val rawText = when {
                longContent != null -> longContent
                fullText -> serverText
                longTextFlag -> stripServerTruncationMarker(serverText)
                else -> serverText
            }
            val mergedUrlStruct = mergeJsonArrays(
                o.optJSONArray("url_struct"),
                longTextObj?.optJSONArray("url_struct"),
            )
            val mergedTopicStruct = mergeJsonArrays(
                o.optJSONArray("topic_struct"),
                longTextObj?.optJSONArray("topic_struct"),
            )

            var voteId: String? = null
            if (page != null) {
                val cardInfo = page.optJSONObject("card_info")
                val voteObj = cardInfo?.optJSONObject("vote_object")
                voteId = voteObj?.str("id")?.takeIf { it.isNotBlank() }
                    ?: extractVoteId(page.str("page_url"))
                    ?: extractVoteId(page.str("page_id"))
                    ?: extractVoteId(page.str("object_id"))
                    ?: extractVoteId(page.optJSONObject("page_pic")?.str("scheme"))
            }
            if (voteId == null) {
                voteId = extractVoteIdFromUrlStruct(mergedUrlStruct)
            }
            if (voteId == null) {
                voteId = extractVoteId(o.str("text"))
            }

            // 注意：page_info.type == "23" 在微博里也是超话/网页等通用 H5 卡片类型，不能单独当作投票，
            // 否则所有带超话卡片的微博都会误显示「暂未获取到投票详情」。
            var isVote = o.int("is_vote") == 1 ||
                page?.str("object_type") == "hudongvote" ||
                page?.optJSONObject("card_info")?.optJSONObject("vote_object") != null ||
                voteId != null

            var bigPic: BigPicInfo? = extractBigPicInfo(
                o = o,
                page = page,
                pics = pics,
                hasVideo = video != null,
                isVote = isVote,
                urlStructOverride = mergedUrlStruct,
            )

            // 微博转发带视频的原博时，接口常把原博的 page_info 挂在外层转发体上而 retweeted_status 里没有；
            // 转发本身不能附带视频，把被拉出来的外层视频（及大图卡片）回嵌进被转发正文，避免浮在转发框外面。
            if (retweeted != null && (video != null || bigPic != null)) {
                val outerOwnsMedia = outerOwnsPageMedia(rawText, page, retweetedObj)
                if (!outerOwnsMedia) {
                    if (video != null) {
                        if (retweeted.video == null && retweeted.pics.none { it.isVideo }) {
                            val hosted = video.copy(statusId = retweeted.id.ifBlank { video.statusId })
                            retweeted = retweeted.copy(video = hosted)
                        }
                        video = null
                    }
                    if (bigPic != null) {
                        if (retweeted.bigPic == null) {
                            retweeted = retweeted.copy(bigPic = bigPic)
                        }
                        bigPic = null
                    }
                }
            }

            // 投票后自动转发（「我投给了“...”」）或转发带投票的原博时，接口常在外层转发体与
            // retweeted_status 上同时挂出同一个投票（或只把投票卡片挂在外层），统一归并到被转发原博，
            // 避免外层与转发框内重复渲染两张投票卡片。
            if (retweeted != null && isVote) {
                val sameOrSharedVote = retweeted.isVote &&
                    (voteId == null || retweeted.voteId == null || voteId == retweeted.voteId)
                val hoistedVote = !retweeted.isVote && !outerOwnsPageMedia(rawText, page, retweetedObj)
                if (sameOrSharedVote || hoistedVote) {
                    retweeted = retweeted.copy(
                        isVote = true,
                        voteId = retweeted.voteId ?: voteId,
                    )
                    isVote = false
                    voteId = null
                }
            }

            // 兼容同时返回 pics 与 page_info 视频的接口形态（含 m.weibo.cn 多视频 pics[] + 首条 page_info）：
            // 按 fid、page_info 全部清晰度候选流与真实封面图匹配；命中时原地补齐元数据绝不重复追加到末尾。
            val pageOwnCoverUrl = page?.let { videoCoverUrl(it, it.optJSONObject("media_info"), emptyList()) }.orEmpty()
            if (mixPics == null && pics.isNotEmpty() && video != null && video.url.isNotBlank()) {
                val pageUrlKeys = collectPageVideoUrlKeys(page, video)
                val pageCoverKey = canonicalVideoCoverKey(pageOwnCoverUrl)
                val vidFid = video.fid.trim()
                val matchedIdx = pics.indexOfFirst { p ->
                    if (!p.isVideo) return@indexOfFirst false
                    val picFid = p.resolvedVideoFid()
                    if (vidFid.isNotBlank() && picFid.isNotBlank()) {
                        return@indexOfFirst vidFid == picFid
                    }
                    val picUrlKey = canonicalMediaUrl(p.videoUrl)
                    val picCoverKey = canonicalVideoCoverKey(p.large.ifBlank { p.thumb })
                    (picUrlKey.isNotBlank() && picUrlKey in pageUrlKeys) ||
                        (pageCoverKey.isNotBlank() && picCoverKey == pageCoverKey)
                }
                // 仅当 pics.first() 是静图时才允许借用封面，避免 page_info 缺自有封面时借用首条视频封面，
                // 随后在 dedupeStatusPics 中把另一条不同视频按封面误合并掉。
                val fallbackCover = pageOwnCoverUrl.ifBlank {
                    if (pics.first().isVideo) "" else video.cover.ifBlank { pics.first().thumb }
                }
                val pagePic = Pic(
                    thumb = fallbackCover,
                    large = fallbackCover,
                    videoUrl = video.url,
                    videoTitle = video.title,
                    durationSec = video.durationSec,
                    videoFid = video.fid,
                    videoStatusId = video.statusId.ifBlank { id },
                )
                if (matchedIdx >= 0) {
                    pics = pics.toMutableList().also { list ->
                        list[matchedIdx] = mergeDuplicateVideoPic(
                            existing = list[matchedIdx],
                            incoming = pagePic,
                            preferIncomingUrl = true,
                        )
                    }
                    video = null
                } else {
                    pics = pics + pagePic
                    video = null
                }
            }

            // 兼容旧版客户端通道对多视频混排微博的降级：不返回 mix_media_info，仅在 page_info 放第 1 条视频，
            // 同时在 url_struct 里挂出全部视频链接（每条带独立 1034:... fid）。发现额外视频时合并进 pics 网格，
            // 避免正文和个人主页视频墙只渲染出第 1 个视频。
            if (mixPics == null && retweeted == null && mergedUrlStruct != null && mergedUrlStruct.length() > 1) {
                val backfilledFids = ArrayList<Triple<String, String, String>>()
                val extraVideos = extractExtraVideosFromUrlStruct(
                    urlStruct = mergedUrlStruct,
                    primaryVideo = video,
                    existingPics = pics,
                    statusId = id,
                    primaryOwnCoverUrl = pageOwnCoverUrl,
                    onMatchedFidless = { fid, urlKey, coverKey ->
                        backfilledFids.add(Triple(fid, urlKey, coverKey))
                    },
                )
                if (backfilledFids.isNotEmpty()) {
                    backfilledFids.forEach { (fid, urlKey, coverKey) ->
                        val curVideo = video
                        if (curVideo != null && curVideo.fid.isBlank()) {
                            val vUrl = canonicalMediaUrl(curVideo.url)
                            val vCover = canonicalVideoCoverKey(pageOwnCoverUrl)
                            if ((urlKey.isNotBlank() && vUrl == urlKey) ||
                                (coverKey.isNotBlank() && vCover == coverKey)
                            ) {
                                video = curVideo.copy(fid = fid)
                            }
                        }
                        pics = pics.map { p ->
                            if (!p.isVideo || p.resolvedVideoFid().isNotBlank()) {
                                p
                            } else {
                                val pUrl = canonicalMediaUrl(p.videoUrl)
                                val pCover = canonicalVideoCoverKey(p.large.ifBlank { p.thumb })
                                if ((urlKey.isNotBlank() && pUrl == urlKey) ||
                                    (coverKey.isNotBlank() && pCover == coverKey)
                                ) {
                                    p.copy(videoFid = fid)
                                } else {
                                    p
                                }
                            }
                        }
                    }
                }
                if (extraVideos.isNotEmpty()) {
                    val merged = ArrayList<Pic>(pics.size + extraVideos.size + 1)
                    val baseVideo = video
                    if (baseVideo != null && baseVideo.url.isNotBlank()) {
                        merged.add(
                            Pic(
                                thumb = baseVideo.cover,
                                large = baseVideo.cover,
                                videoUrl = baseVideo.url,
                                videoTitle = baseVideo.title,
                                durationSec = baseVideo.durationSec,
                                videoFid = baseVideo.fid,
                                videoStatusId = baseVideo.statusId.ifBlank { id },
                            ),
                        )
                        video = null
                    }
                    merged.addAll(pics)
                    merged.addAll(extraVideos)
                    pics = merged
                }
            }
            if (pics.any { it.isVideo && it.videoStatusId.isBlank() }) {
                pics = pics.map { if (it.isVideo && it.videoStatusId.isBlank()) it.copy(videoStatusId = id) else it }
            }
            pics = dedupeStatusPics(pics)

            val htmlTextBase = formatContainerTextToHtml(
                rawText,
                mergedUrlStruct,
                mergedTopicStruct,
            )
            val cleanedHtmlBase = if (hasFullText) {
                stripTrailingFullTextMarker(htmlTextBase)
            } else {
                htmlTextBase
            }
            val truncatedWithoutLink = longTextFlag &&
                !hasFullText &&
                !isServerTruncatedHtml(cleanedHtmlBase)
            val htmlText = if (truncatedWithoutLink) {
                "$cleanedHtmlBase...<a href=\"/status/${escapeHtmlAttr(id)}\">全文</a>"
            } else {
                cleanedHtmlBase
            }
            val finalHtml = enrichSuperTopicLinks(htmlText, mergedUrlStruct)
            val isServerTruncated = truncatedWithoutLink ||
                (!hasFullText && isServerTruncatedHtml(finalHtml))
            // 官方信息流在 280 个半角宽度（约 140 个汉字）或超过 7 行处截断长正文；有全文时另存一份折叠版，
            // 列表（含搜索结果、热搜/话题、超话与各信息流）按开关决定显示哪一份，详情页始终用 [finalHtml]。
            // 仅有服务端截断版（尾部带「全文」跳详情页）时不再叠加本地折叠。
            val foldedHtml = if (isServerTruncated) {
                null
            } else if (!WeiboHtmlTagRegex.containsMatchIn(rawText)) {
                foldWeiboText(rawText)
                    ?.let { formatContainerTextToHtml(it, mergedUrlStruct, mergedTopicStruct) }
                    ?.let { enrichSuperTopicLinks(it, mergedUrlStruct) }
            } else {
                foldWeiboHtml(finalHtml)
            }
            if (pics.isEmpty() && mixPics == null) {
                val inlinePics = picsFromUrlStruct(mergedUrlStruct).ifEmpty { inlinePicsFromHtml(finalHtml) }
                if (inlinePics.isNotEmpty()) pics = inlinePics
            }
            val rawPicCount = maxOf(
                o.int("pic_num").coerceAtLeast(0),
                o.optJSONArray("mix_media_ids")?.length() ?: 0,
            )
            val picNum = if (pics.isEmpty()) 0 else maxOf(rawPicCount, pics.size)

            val isTop = o.int("isTop") == 1 ||
                o.optBoolean("isTop", false) ||
                o.int("mblogtype") == 2 ||
                o.optJSONObject("title")?.str("text")?.trim()?.contains("置顶") == true

            return Status(
                id = id,
                mid = o.str("mid").ifBlank { id },
                textHtml = finalHtml,
                createdAt = o.str("created_at"),
                source = stripHtml(o.str("source")),
                user = User.from(o.optJSONObject("user")),
                pics = pics,
                video = video,
                bigPic = bigPic,
                retweeted = retweeted,
                reposts = o.int("reposts_count"),
                comments = o.int("comments_count"),
                attitudes = o.int("attitudes_count"),
                liked = parseStatusLiked(o),
                favorited = o.optBoolean("favorited", false),
                region = formatIpRegionLabel(o.str("region_name").trim().ifBlank { o.str("ip_location").trim() }),
                editCount = o.int("edit_count"),
                isVote = isVote,
                voteId = voteId,
                visibility = parseStatusVisibility(o),
                isLongText = longTextFlag || foldedHtml != null,
                foldedTextHtml = foldedHtml,
                picNum = picNum,
                isTop = isTop,
            )
        }
    }
}

private val WeiboHtmlTagRegex = Regex(
    """</?(?:a|br|span|img|p|div|b|i|em|strong)\b""",
    RegexOption.IGNORE_CASE,
)

private val ContainerRichTokenRegex = Regex(
    """(https?://[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]+)|(#[^#\n]+?#)|(@[\p{L}\p{N}_\-\u4e00-\u9fa5·]+)"""
)

private val HtmlSegmentRegex = Regex(
    """<a\b([^>]*)>(.*?)</a>|<[^>]+>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)

private val HtmlHrefAttrRegex = Regex(
    """\bhref\s*=\s*(?:"([^"]*)"|'([^']*)')""",
    RegexOption.IGNORE_CASE,
)

private val EmailDomainSuffixRegex = Regex("""^\.[A-Za-z]{2,}""")

private val ContainerInlineImageTagRegex = Regex(
    """<image\b[^>]*>""",
    RegexOption.IGNORE_CASE,
)

private fun mergeJsonArrays(primary: JSONArray?, secondary: JSONArray?): JSONArray? {
    if (primary == null || primary.length() == 0) return secondary
    if (secondary == null || secondary.length() == 0) return primary
    val merged = JSONArray()
    for (i in 0 until primary.length()) merged.put(primary.opt(i))
    for (i in 0 until secondary.length()) merged.put(secondary.opt(i))
    return merged
}

private fun canonicalShortUrlKey(url: String): String {
    val trimmed = url.trim()
    val schemeSep = trimmed.indexOf("://")
    if (schemeSep <= 0) return trimmed
    val rest = trimmed.substring(schemeSep + 3)
    val slash = rest.indexOf('/')
    return if (slash < 0) {
        rest.lowercase()
    } else {
        rest.substring(0, slash).lowercase() + rest.substring(slash)
    }
}

private fun lookupShortUrl(
    shortUrls: Map<String, Pair<String, String>>,
    url: String,
): Pair<String, String>? {
    val trimmed = url.trim()
    return shortUrls[trimmed] ?: shortUrls[canonicalShortUrlKey(trimmed)]
}

private fun splitUrlAndTrailingPunctuation(
    rawUrl: String,
    shortUrls: Map<String, Pair<String, String>>,
): Pair<String, String> {
    if (lookupShortUrl(shortUrls, rawUrl) != null) return rawUrl to ""
    var end = rawUrl.length
    while (end > 0) {
        val last = rawUrl[end - 1]
        val shouldStrip = when (last) {
            '.', ',', ';', ':', '!', '?', ']', '}' -> true
            ')' -> {
                val sub = rawUrl.substring(0, end)
                sub.count { it == '(' } < sub.count { it == ')' }
            }
            else -> false
        }
        if (!shouldStrip) break
        end--
        val candidate = rawUrl.substring(0, end)
        if (lookupShortUrl(shortUrls, candidate) != null) {
            return candidate to rawUrl.substring(end)
        }
    }
    return rawUrl.substring(0, end) to rawUrl.substring(end)
}

private fun resolveShortUrlLabel(
    rawTitle: String,
    picHint: String,
    short: String,
    target: String,
): String {
    val lowerPic = picHint.lowercase()
    val isWeiboTarget = com.cobo.app.ui.weiboStatusId(target) != null ||
        lowerPic.contains("timeline_card_small_weibo")
    val isLiveTarget = com.cobo.app.ui.isWeiboLiveLink(target) ||
        lowerPic.contains("timeline_card_small_live")
    val isVideoTarget = !isLiveTarget && (
        com.cobo.app.ui.isVideoLink(target) ||
            lowerPic.contains("timeline_card_small_video")
        )
    val isPhotoTarget = lowerPic.contains("timeline_card_small_photo") ||
        lowerPic.contains("card_small_photo") ||
        com.cobo.app.ui.isWeiboPhotoPageLink(target) ||
        com.cobo.app.ui.isImageLink(target)
    return when {
        isWeiboTarget && (rawTitle.isBlank() || rawTitle == "网页链接" || com.cobo.app.ui.isWeiboShortLink(rawTitle)) ->
            "微博正文"
        isLiveTarget && (rawTitle.isBlank() || rawTitle == "网页链接" || com.cobo.app.ui.isWeiboShortLink(rawTitle)) ->
            "微博直播"
        isPhotoTarget && (rawTitle.isBlank() || rawTitle == "网页链接" || com.cobo.app.ui.isWeiboShortLink(rawTitle)) ->
            "查看图片"
        rawTitle.isNotBlank() &&
            !com.cobo.app.ui.isWeiboShortLink(rawTitle) &&
            rawTitle != short &&
            rawTitle != target -> rawTitle
        isVideoTarget -> "微博视频"
        lowerPic.contains("timeline_card_small_web") -> "网页链接"
        rawTitle.isNotBlank() && !com.cobo.app.ui.isWeiboShortLink(rawTitle) -> rawTitle
        else -> ""
    }
}

private fun enrichHtmlShortUrls(
    raw: String,
    shortUrls: Map<String, Pair<String, String>>,
    topicUrls: Map<String, String> = emptyMap(),
    superTopicUrls: Map<String, String> = emptyMap(),
): String {
    val out = StringBuilder(raw.length + 32)
    var cursor = 0
    for (match in HtmlSegmentRegex.findAll(raw)) {
        if (match.range.first > cursor) {
            out.append(
                replaceBareTokensInPlainHtmlSegment(
                    segment = raw.substring(cursor, match.range.first),
                    shortUrls = shortUrls,
                    topicUrls = topicUrls,
                    superTopicUrls = superTopicUrls,
                ),
            )
        }
        val attrs = match.groups[1]?.value
        val inner = match.groups[2]?.value
        if (attrs != null && inner != null) {
            val innerPlain = stripHtml(inner).trim()
            val hrefMatch = HtmlHrefAttrRegex.find(attrs)
            val href = hrefMatch?.let { it.groupValues[1].ifBlank { it.groupValues[2] } }.orEmpty()
            val mapped = if (com.cobo.app.ui.isWeiboShortLink(innerPlain)) {
                lookupShortUrl(shortUrls, innerPlain)
            } else if (com.cobo.app.ui.isWeiboShortLink(href)) {
                lookupShortUrl(shortUrls, href)
            } else {
                null
            }
            if (mapped != null && (com.cobo.app.ui.isWeiboShortLink(innerPlain) || innerPlain.isBlank())) {
                val target = mapped.second.ifBlank { href }.ifBlank { innerPlain }
                val label = mapped.first.takeIf { it.isNotBlank() } ?: run {
                    val unwrapped = com.cobo.app.ui.unwrapSinaUrl(target) ?: target
                    if (com.cobo.app.ui.weiboStatusId(unwrapped) != null) "微博正文" else innerPlain
                }
                val newAttrs = if (hrefMatch != null && target != href) {
                    attrs.replaceRange(hrefMatch.range, "href=\"${escapeHtmlAttr(target)}\"")
                } else {
                    attrs
                }
                out.append("<a").append(newAttrs).append(">").append(escapeHtmlText(label)).append("</a>")
            } else if (com.cobo.app.ui.isWeiboShortLink(innerPlain)) {
                val unwrapped = com.cobo.app.ui.unwrapSinaUrl(href) ?: href
                val replacementLabel = if (com.cobo.app.ui.weiboStatusId(unwrapped) != null) "微博正文" else null
                if (replacementLabel != null) {
                    out.append("<a").append(attrs).append(">").append(replacementLabel).append("</a>")
                } else {
                    out.append(match.value)
                }
            } else {
                out.append(match.value)
            }
        } else {
            out.append(match.value)
        }
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        out.append(
            replaceBareTokensInPlainHtmlSegment(
                segment = raw.substring(cursor),
                shortUrls = shortUrls,
                topicUrls = topicUrls,
                superTopicUrls = superTopicUrls,
            ),
        )
    }
    return out.toString()
}

private val HtmlPlainEntityOrTokenRegex = Regex(
    """(&(?:#\d+|#x[0-9A-Fa-f]+|[A-Za-z][A-Za-z0-9]+);)|(https?://[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]+)|(#[^#\n]+?#)|(@[\p{L}\p{N}_\-\u4e00-\u9fa5·]+)"""
)

private fun replaceBareTokensInPlainHtmlSegment(
    segment: String,
    shortUrls: Map<String, Pair<String, String>>,
    topicUrls: Map<String, String>,
    superTopicUrls: Map<String, String>,
): String {
    val hasUrl = segment.contains("http://", ignoreCase = true) || segment.contains("https://", ignoreCase = true)
    val hasTopic = segment.contains('#')
    val hasMention = segment.contains('@')
    if (!hasUrl && !hasTopic && !hasMention) return segment

    val out = StringBuilder(segment.length + 24)
    var cursor = 0
    for (match in HtmlPlainEntityOrTokenRegex.findAll(segment)) {
        if (match.range.first < cursor) continue
        if (match.range.first > cursor) out.append(segment.substring(cursor, match.range.first))
        val token = match.value
        when {
            match.groups[1] != null -> {
                // 先完整跳过 HTML 实体（如 &#39; / &#x23; / &amp;），防止其中的 # 与后续真实 #话题# 误配。
                out.append(token)
            }

            match.groups[2] != null -> {
                val (urlToken, trailing) = splitUrlAndTrailingPunctuation(token, shortUrls)
                val mapped = lookupShortUrl(shortUrls, urlToken)
                if (mapped != null) {
                    val target = mapped.second
                    val label = mapped.first.takeIf { it.isNotBlank() } ?: urlToken
                    out.append("<a href=\"")
                        .append(escapeHtmlAttr(target))
                        .append("\">")
                        .append(escapeHtmlText(label))
                        .append("</a>")
                        .append(trailing)
                } else {
                    out.append(token)
                }
            }

            match.groups[3] != null -> {
                val prevChar = segment.getOrNull(match.range.first - 1)
                val inner = token.substring(1, token.length - 1)
                val looksLikeEntityFragment = prevChar == '&' ||
                    inner.isBlank() ||
                    inner.contains('&') ||
                    inner.contains('<') ||
                    inner.contains('>')
                if (looksLikeEntityFragment) {
                    out.append(token)
                } else if (inner.endsWith("[超话]")) {
                    val name = inner.removeSuffix("[超话]").trim()
                    val encoded = runCatching { urlEncode(name) }.getOrDefault(name)
                    val target = superTopicUrls[name]
                        ?: superTopicUrls["${name}超话"]
                        ?: "https://m.weibo.cn/k/$encoded"
                    out.append("<a href=\"")
                        .append(escapeHtmlAttr(target))
                        .append("\">")
                        .append(escapeHtmlText(name))
                        .append("</a>")
                } else {
                    val encoded = runCatching { urlEncode(inner) }.getOrDefault(inner)
                    val target = topicUrls[inner] ?: "https://m.weibo.cn/k/$encoded"
                    out.append("<a href=\"")
                        .append(escapeHtmlAttr(target))
                        .append("\">#")
                        .append(escapeHtmlText(inner))
                        .append("#</a>")
                }
            }

            match.groups[4] != null -> {
                val prevChar = segment.getOrNull(match.range.first - 1)
                val looksLikeEmail = prevChar != null &&
                    isAsciiEmailLocalChar(prevChar) &&
                    EmailDomainSuffixRegex.containsMatchIn(segment.substring(match.range.last + 1))
                if (looksLikeEmail) {
                    out.append(token)
                } else {
                    val name = token.substring(1)
                    val encoded = runCatching { urlEncode(name) }.getOrDefault(name)
                    out.append("<a href=\"/n/")
                        .append(escapeHtmlAttr(encoded))
                        .append("\">@")
                        .append(escapeHtmlText(name))
                        .append("</a>")
                }
            }

            else -> out.append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < segment.length) out.append(segment.substring(cursor))
    return out.toString()
}

private fun isAsciiEmailLocalChar(c: Char): Boolean =
    c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '.' || c == '_' || c == '+' || c == '-'

private fun escapeHtmlText(text: String): String = text
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\n", "<br/>")

private fun escapeHtmlAttr(attr: String): String = attr
    .replace("&", "&amp;")
    .replace("\"", "&quot;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")

/**
 * 容器端（`api.weibo.cn/2/`）下发的正文与评论是纯文本 + `url_struct` / `topic_struct`，
 * 没有网页端的 `<a href>` 标签和 `<br/>`。这里在保留已有 HTML 不动的前提下，
 * 把纯文本里的超话、话题、`@用户`、`http://t.cn/...` 与换行转换成统一 HTML，
 * 让现有的富文本渲染、链接跳转与历史记录直接复用。
 */
internal fun formatContainerTextToHtml(
    raw: String,
    urlStruct: JSONArray? = null,
    topicStruct: JSONArray? = null,
): String {
    if (raw.isBlank()) return raw
    val shortUrls = HashMap<String, Pair<String, String>>()
    val superTopicUrls = HashMap<String, String>()
    if (urlStruct != null) {
        for (i in 0 until urlStruct.length()) {
            val entry = urlStruct.optJSONObject(i) ?: continue
            val short = entry.str("short_url").trim()
            val ori = entry.str("ori_url").trim()
            val long = entry.str("long_url").trim()
            val pageId = entry.str("page_id").trim()
            val rawTitle = entry.str("url_title").trim()
            val rawTarget = when {
                pageId.startsWith("231601") && entry.str("h5_target_url").isNotBlank() ->
                    entry.str("h5_target_url").trim()
                pageId.startsWith("100808", ignoreCase = true) ->
                    "https://weibo.com/p/${pageId.lowercase()}"
                ori.isNotBlank() -> ori
                long.isNotBlank() -> long
                else -> short
            }
            // 客户端通道的「查看图片 / 评论配图」有时把 ori_url 写成无法解析的 sinaweibo://commentimage?...，
            // 若继续覆盖 short_url 会丢失可解析的 t.cn 短链；此时保留 short_url 或提取其中携带的 pid。
            val target = if (rawTarget.startsWith("sinaweibo://", ignoreCase = true) &&
                com.cobo.app.ui.resolveWeiboLink(rawTarget) == null
            ) {
                val embeddedPid = com.cobo.app.ui.extractWeiboPhotoPid(rawTarget)
                when {
                    !embeddedPid.isNullOrBlank() -> "https://wx1.sinaimg.cn/large/$embeddedPid.jpg"
                    short.startsWith("http", ignoreCase = true) -> short
                    else -> rawTarget
                }
            } else {
                rawTarget
            }
            val label = resolveShortUrlLabel(
                rawTitle = rawTitle,
                picHint = entry.str("url_type_pic"),
                short = short,
                target = target,
            )
            if (short.isNotBlank() && target.isNotBlank()) {
                val pair = label to target
                shortUrls[short] = pair
                shortUrls[canonicalShortUrlKey(short)] = pair
            }
            val isSuper = pageId.startsWith("100808", ignoreCase = true) ||
                ori.contains("100808") ||
                entry.str("url_type_pic").contains("super", ignoreCase = true)
            if (isSuper && target.isNotBlank() && rawTitle.isNotBlank()) {
                superTopicUrls[rawTitle] = target
                superTopicUrls[rawTitle.removeSuffix("超话").trim()] = target
            }
        }
    }

    val topicUrls = HashMap<String, String>()
    if (topicStruct != null) {
        for (i in 0 until topicStruct.length()) {
            val entry = topicStruct.optJSONObject(i) ?: continue
            val title = entry.str("topic_title").trim('#', ' ')
            val url = entry.str("topic_url").trim()
            if (title.isNotBlank() && url.isNotBlank()) {
                topicUrls[title] = url
            }
        }
    }

    if (WeiboHtmlTagRegex.containsMatchIn(raw)) {
        return if (shortUrls.isNotEmpty() || raw.contains("t.cn/", ignoreCase = true) || raw.contains('#') || raw.contains('@')) {
            enrichHtmlShortUrls(raw, shortUrls, topicUrls, superTopicUrls)
        } else {
            raw
        }
    }
    val hasRichHints = urlStruct != null || topicStruct != null ||
        raw.contains('\n') || raw.contains('@') || raw.contains('#') ||
        raw.contains("http://", ignoreCase = true) || raw.contains("https://", ignoreCase = true)
    if (!hasRichHints) return raw

    val out = StringBuilder(raw.length + 64)
    fun appendFormattedSegment(segment: String) {
        if (segment.isEmpty()) return
        var cursor = 0
        for (match in ContainerRichTokenRegex.findAll(segment)) {
            if (match.range.first < cursor) continue
            if (match.range.first > cursor) {
                out.append(escapeHtmlText(segment.substring(cursor, match.range.first)))
            }
            val token = match.value
            when {
                match.groups[1] != null -> {
                    val (urlToken, trailing) = splitUrlAndTrailingPunctuation(token, shortUrls)
                    val mapped = lookupShortUrl(shortUrls, urlToken)
                    val target = mapped?.second ?: urlToken
                    val label = mapped?.first?.takeIf { it.isNotBlank() } ?: urlToken
                    out.append("<a href=\"")
                        .append(escapeHtmlAttr(target))
                        .append("\">")
                        .append(escapeHtmlText(label))
                        .append("</a>")
                    if (trailing.isNotEmpty()) out.append(escapeHtmlText(trailing))
                }

                match.groups[2] != null -> {
                    val inner = token.substring(1, token.length - 1)
                    if (inner.endsWith("[超话]")) {
                        val name = inner.removeSuffix("[超话]").trim()
                        val encoded = runCatching { urlEncode(name) }.getOrDefault(name)
                        val target = superTopicUrls[name]
                            ?: superTopicUrls["${name}超话"]
                            ?: "https://m.weibo.cn/k/$encoded"
                        out.append("<a href=\"")
                            .append(escapeHtmlAttr(target))
                            .append("\">")
                            .append(escapeHtmlText(name))
                            .append("</a>")
                    } else {
                        val encoded = runCatching { urlEncode(inner) }.getOrDefault(inner)
                        val target = topicUrls[inner] ?: "https://m.weibo.cn/k/$encoded"
                        out.append("<a href=\"")
                            .append(escapeHtmlAttr(target))
                            .append("\">#")
                            .append(escapeHtmlText(inner))
                            .append("#</a>")
                    }
                }

                match.groups[3] != null -> {
                    val prevChar = segment.getOrNull(match.range.first - 1)
                    val looksLikeEmail = prevChar != null &&
                        isAsciiEmailLocalChar(prevChar) &&
                        EmailDomainSuffixRegex.containsMatchIn(segment.substring(match.range.last + 1))
                    if (looksLikeEmail) {
                        out.append(escapeHtmlText(token))
                    } else {
                        val name = token.substring(1)
                        val encoded = runCatching { urlEncode(name) }.getOrDefault(name)
                        out.append("<a href=\"/n/")
                            .append(escapeHtmlAttr(encoded))
                            .append("\">@")
                            .append(escapeHtmlText(name))
                            .append("</a>")
                    }
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < segment.length) {
            out.append(escapeHtmlText(segment.substring(cursor)))
        }
    }

    var tagCursor = 0
    for (tagMatch in ContainerInlineImageTagRegex.findAll(raw)) {
        if (tagMatch.range.first > tagCursor) {
            appendFormattedSegment(raw.substring(tagCursor, tagMatch.range.first))
        }
        out.append(tagMatch.value)
        tagCursor = tagMatch.range.last + 1
    }
    if (tagCursor < raw.length) {
        appendFormattedSegment(raw.substring(tagCursor))
    }
    return out.toString()
}

/**
 * 官方信息流把长正文压在 280 个半角宽度（约 140 个汉字）以内，再补「…展开」。
 * 这里按同一条规则把全文截短，供列表折叠显示。
 */
internal const val WeiboFeedFoldWidth = 280
internal const val WeiboFeedFoldMaxNewlines = 6
internal const val WeiboIntroFoldWidth = 140
internal const val WeiboIntroFoldMaxNewlines = 2

private val FoldUrlRegex = Regex("""https?://[^\s\u4e00-\u9fff]+""")
private val FoldEmojiRegex = Regex("""\[[^\[\]\s]{1,8}\]""")
private val FoldHtmlEntityRegex = Regex("""&(?:#\d+|#x[0-9a-fA-F]+|[A-Za-z][A-Za-z0-9]+);""")
private val FoldHtmlTagNameRegex = Regex("""^<\s*(/?)\s*([A-Za-z][A-Za-z0-9]*)""")
private val FoldTrailingBrRegex = Regex("""(?:<br\s*/?>|\s)+$""", RegexOption.IGNORE_CASE)
private val FoldVoidTags = setOf("br", "img", "image", "hr", "input", "meta", "link", "wbr")
private const val FoldUrlTrailing = ".,;:!?)]}）】》〉」』\"'"

private val TrailingFullTextLinkRegex = Regex(
    """(?:[\s\u200b\uFEFF.…]|&nbsp;)*<a\b[^>]*>(?:[\s\u200b\uFEFF]|<span\b[^>]*>|</span>)*(?:全文|展开全文)(?:[\s\u200b\uFEFF]|<span\b[^>]*>|</span>)*</a>(?:[\s\u200b\uFEFF]|<br\s*/?>|&nbsp;)*$""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val ServerExpandSpanRegex = Regex(
    """<span[^>]*class=["']?expand["']?[^>]*>.*?</span>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val TrailingExpandSpanRegex = Regex(
    """(?:[\s\u200b\uFEFF.…]|&nbsp;)*<span[^>]*class=["']?expand["']?[^>]*>.*?</span>(?:[\s\u200b\uFEFF]|<br\s*/?>|&nbsp;)*$""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)

/** 服务端已截断并附带「全文」详情跳转链接的正文，避免再叠加一次本地「展开全文」。 */
internal fun isServerTruncatedHtml(html: String): Boolean =
    TrailingFullTextLinkRegex.containsMatchIn(html)

/** 服务端原始或格式化正文尾部带「全文」链接或「展开」标记，说明正文本身仍处于截断态。 */
internal fun hasServerTruncationMarker(html: String): Boolean =
    TrailingFullTextLinkRegex.containsMatchIn(html) || TrailingExpandSpanRegex.containsMatchIn(html)

/**
 * 提取服务端 `longText` 对象中的完整正文：
 * 信息流与 `statuses/extend` 常用 `longText.longTextContent`，而客户端 `statuses/show`
 * 对转发长链（`has_extra_text=true`）则把完整正文放在 `longText.content`。
 */
internal fun extractLongTextContent(o: JSONObject?): String? {
    val longTextObj = o?.optJSONObject("longText") ?: return null
    return longTextObj.str("longTextContent")
        .ifBlank { longTextObj.str("content") }
        .takeIf { it.isNotBlank() }
}

/** 服务端标记存在超长/扩展正文：除 `isLongText` / `truncated` 外，转发超长链会标记 `has_extra_text`。 */
internal fun hasLongTextFlag(o: JSONObject?): Boolean =
    o != null && (o.optBoolean("isLongText") || o.optBoolean("truncated") || o.optBoolean("has_extra_text"))

/**
 * 判断详情接口返回的微博 JSON 是否仍然处于服务端截断态。
 * - 若已携带 `longText.longTextContent` / `longText.content`，直接视为完整正文。
 * - 若尾部带「全文 / 展开」截断标记，则优先对比可见宽度与服务端声明的 `textLength`，
 *   缺失 `textLength` 时按足够宽松的 400 半角宽度预算判断是否仅为短预览（避免 7+ 短行预览被 `maxNewlines=6` 误判为全文）。
 * - 若无截断标记但仍带长文标记：区分 `has_extra_text`、`textLength` 缺口与移动端直出完整正文。
 */
internal fun isDetailPayloadStillTruncated(payload: JSONObject, isMobile: Boolean): Boolean {
    if (!extractLongTextContent(payload).isNullOrBlank()) return false
    val rawText = payload.str("text")
    if (rawText.isBlank()) return false
    val hasMarker = hasServerTruncationMarker(rawText)
    val flag = hasLongTextFlag(payload)
    if (!hasMarker && !flag) return false
    val stripped = stripTrailingFullTextMarker(rawText)
    val plainWidth = displayWidthOf(chatPlainText(stripped))
    val declaredLen = payload.int("textLength", 0)
    return if (hasMarker) {
        if (declaredLen > 0) {
            plainWidth + 40 < declaredLen
        } else {
            foldWeiboHtml(stripped, budget = 400, maxNewlines = Int.MAX_VALUE) == null
        }
    } else {
        when {
            payload.optBoolean("has_extra_text") -> true
            declaredLen > 0 -> plainWidth + 40 < declaredLen
            isMobile -> false
            else -> foldWeiboHtml(stripped, budget = 400, maxNewlines = Int.MAX_VALUE) == null
        }
    }
}

/**
 * 将 `statuses/extend` 或 `ajax/statuses/longtext` 返回的完整正文应用到既有 [Status] 上，
 * 保留列表/详情原有的配图、计数、互动状态与折叠态。
 */
internal fun applyExpandedLongTextToStatus(status: Status, ext: JSONObject): Status? {
    val payload = ext.optJSONObject("data") ?: ext
    val longContent = payload.str("longTextContent")
        .ifBlank { ext.str("longTextContent") }
        .ifBlank { extractLongTextContent(payload).orEmpty() }
        .ifBlank { extractLongTextContent(ext).orEmpty() }
    if (longContent.isBlank()) return null
    val extUrls = payload.optJSONArray("url_struct")
        ?: ext.optJSONArray("url_struct")
        ?: payload.optJSONObject("longText")?.optJSONArray("url_struct")
    val extTopics = payload.optJSONArray("topic_struct")
        ?: ext.optJSONArray("topic_struct")
        ?: payload.optJSONObject("longText")?.optJSONArray("topic_struct")
    val htmlTextBase = formatContainerTextToHtml(longContent, extUrls, extTopics)
    val cleanedHtml = stripTrailingFullTextMarker(htmlTextBase)
    val finalHtml = enrichSuperTopicLinks(cleanedHtml, extUrls)
    if (finalHtml.isBlank()) return null
    val foldedHtml = if (!WeiboHtmlTagRegex.containsMatchIn(longContent)) {
        foldWeiboText(longContent)
            ?.let { formatContainerTextToHtml(it, extUrls, extTopics) }
            ?.let { stripTrailingFullTextMarker(it) }
            ?.let { enrichSuperTopicLinks(it, extUrls) }
    } else {
        foldWeiboHtml(finalHtml)
    }
    return status.copy(
        textHtml = finalHtml,
        foldedTextHtml = foldedHtml,
        isLongText = true,
    )
}

/**
 * 详情接口若偶发仍返回服务端截断版（无本地折叠版且尾部带「全文」截断标记），
 * 不要用截断版覆盖掉列表页已经拿到的完整正文（含转发外层与被转发原博）。
 */
internal fun mergeDetailStatusWithSeeded(loaded: Status?, seeded: Status?): Status? {
    if (loaded == null) return seeded
    if (seeded == null || loaded.id != seeded.id) return loaded
    val loadedTruncated = loaded.foldedTextHtml == null && isServerTruncatedHtml(loaded.textHtml)
    val seededFull = !isServerTruncatedHtml(seeded.textHtml) && seeded.plainText.length > loaded.plainText.length
    val mergedRetweet = if (loaded.retweeted != null && seeded.retweeted != null && loaded.retweeted.id == seeded.retweeted.id) {
        mergeDetailStatusWithSeeded(loaded.retweeted, seeded.retweeted)
    } else {
        loaded.retweeted
    }
    val mergedPics = if (loaded.pics.size >= seeded.pics.size) loaded.pics else seeded.pics
    val mergedPicNum = if (loaded.picNum > 0 || seeded.picNum > 0 || mergedPics.size > 9) {
        maxOf(loaded.picNum, seeded.picNum, mergedPics.size)
    } else {
        maxOf(loaded.picNum, seeded.picNum)
    }
    val useSeededText = loadedTruncated && seededFull
    return if (useSeededText || mergedRetweet != loaded.retweeted || mergedPics != loaded.pics || mergedPicNum != loaded.picNum) {
        loaded.copy(
            textHtml = if (useSeededText) seeded.textHtml else loaded.textHtml,
            foldedTextHtml = if (useSeededText) seeded.foldedTextHtml else loaded.foldedTextHtml,
            isLongText = if (useSeededText) (loaded.isLongText || seeded.isLongText) else loaded.isLongText,
            pics = mergedPics,
            picNum = mergedPicNum,
            retweeted = mergedRetweet,
        )
    } else {
        loaded
    }
}

/**
 * 把微博正文截到 [budget] 个半角宽度或最多 [maxNewlines] 个换行（约 7 行）：
 * 汉字 / 全角标点 / emoji 记 2，ASCII 记 1，零宽字符不计；链接按 URL 原长计入
 * （官方就是这么数的，只是显示成「网页链接」）。表情 `[微笑]` 按一个宽字符处理。
 * 原文本来就够短时返回 null。
 */
internal fun foldWeiboText(
    raw: String,
    budget: Int = WeiboFeedFoldWidth,
    maxNewlines: Int = WeiboFeedFoldMaxNewlines,
): String? {
    if (raw.isEmpty()) return null
    var index = 0
    var width = 0
    var newlines = 0
    while (index < raw.length) {
        val ch = raw[index]
        if (ch == '\r') {
            index++
            continue
        }
        if (ch == '\n') {
            if (newlines >= maxNewlines) break
            newlines++
            if (width + 1 > budget) break
            width += 1
            index++
            continue
        }
        val url = FoldUrlRegex.matchAt(raw, index)
        if (url != null) {
            val token = url.value.trimEnd { it in FoldUrlTrailing }
            val w = displayWidthOf(token)
            if (width + w > budget) break
            width += w
            index += token.length
            continue
        }
        val emoji = FoldEmojiRegex.matchAt(raw, index)
        if (emoji != null) {
            if (width + 2 > budget) break
            width += 2
            index += emoji.value.length
            continue
        }
        val codePoint = raw.kmpCodePointAt(index)
        val w = displayWidthOf(codePoint)
        if (width + w > budget) break
        width += w
        index += kmpCharCount(codePoint)
    }
    if (index >= raw.length) return null
    val remaining = raw.substring(index).trim { it == '\u200b' || it.isWhitespace() }
    if (remaining.isEmpty()) return null
    val folded = raw.substring(0, index).trimEnd { it == '\u200b' || it.isWhitespace() }
    return folded.ifEmpty { null }
}

private data class FoldOpenTag(
    val name: String,
    val startIndex: Int,
    var hasContent: Boolean = false,
)

private fun hasVisibleHtmlContent(html: String, startIndex: Int): Boolean {
    var i = startIndex
    while (i < html.length) {
        if (html[i] == '<') {
            val close = html.indexOf('>', i + 1)
            if (close < 0) return true
            i = close + 1
            continue
        }
        val entity = FoldHtmlEntityRegex.matchAt(html, i)
        if (entity != null) {
            val v = entity.value.lowercase()
            if (v != "&nbsp;" && v != "&#10;" && v != "&#13;" && v != "&#x0a;" && v != "&#xa;") {
                return true
            }
            i += entity.value.length
            continue
        }
        val c = html[i]
        if (c != '\u200b' && c != '\ufeff' && !c.isWhitespace()) return true
        i++
    }
    return false
}

/**
 * 对带 HTML 标签的微博正文（搜索结果高亮 `<em>`、网页/桌面端 `<a>`/`<br/>`/`<span>` 等）
 * 按同一半角宽度与行数预算截断，并保持所有外层标签闭合完整、不把实体或标签截断。
 */
internal fun foldWeiboHtml(
    html: String,
    budget: Int = WeiboFeedFoldWidth,
    maxNewlines: Int = WeiboFeedFoldMaxNewlines,
): String? {
    if (html.isBlank()) return null
    val out = StringBuilder(html.length.coerceAtMost(budget * 3))
    val openTags = ArrayList<FoldOpenTag>()
    var index = 0
    var width = 0
    var newlines = 0
    var cut = false

    fun markContent() {
        for (tag in openTags) tag.hasContent = true
    }

    while (index < html.length) {
        if (html[index] == '<') {
            val close = html.indexOf('>', index + 1)
            if (close > index) {
                val tagText = html.substring(index, close + 1)
                val match = FoldHtmlTagNameRegex.find(tagText)
                val isClosing = match?.groupValues?.get(1) == "/"
                val tagName = match?.groupValues?.get(2)?.lowercase().orEmpty()
                val isSelfClosing = tagText.endsWith("/>") || tagName in FoldVoidTags
                if (tagName == "br") {
                    if (newlines >= maxNewlines) {
                        cut = true
                        break
                    }
                    newlines++
                    out.append(tagText)
                } else if (isClosing) {
                    val idx = openTags.indexOfLast { it.name == tagName }
                    if (idx >= 0) openTags.removeAt(idx)
                    out.append(tagText)
                } else if (!isSelfClosing && tagName.isNotEmpty()) {
                    openTags.add(FoldOpenTag(tagName, out.length))
                    out.append(tagText)
                } else {
                    out.append(tagText)
                }
                index = close + 1
                continue
            }
        }
        if (html[index] == '&') {
            val entity = FoldHtmlEntityRegex.matchAt(html, index)
            if (entity != null) {
                val lower = entity.value.lowercase()
                if (lower == "&#10;" || lower == "&#x0a;" || lower == "&#xa;") {
                    if (newlines >= maxNewlines) {
                        cut = true
                        break
                    }
                    newlines++
                    out.append(entity.value)
                    index += entity.value.length
                    continue
                }
                if (width + 1 > budget) {
                    cut = true
                    break
                }
                width += 1
                markContent()
                out.append(entity.value)
                index += entity.value.length
                continue
            }
        }
        val ch = html[index]
        if (ch == '\r') {
            index++
            continue
        }
        if (ch == '\n') {
            if (newlines >= maxNewlines) {
                cut = true
                break
            }
            newlines++
            if (width + 1 > budget) {
                cut = true
                break
            }
            width += 1
            out.append(ch)
            index++
            continue
        }
        val emoji = FoldEmojiRegex.matchAt(html, index)
        if (emoji != null) {
            if (width + 2 > budget) {
                cut = true
                break
            }
            width += 2
            markContent()
            out.append(emoji.value)
            index += emoji.value.length
            continue
        }
        val inAnchor = openTags.any { it.name == "a" }
        if (!inAnchor) {
            val url = FoldUrlRegex.matchAt(html, index)
            if (url != null) {
                val token = url.value.trimEnd { it in FoldUrlTrailing }
                val w = displayWidthOf(token)
                if (width + w > budget) {
                    cut = true
                    break
                }
                width += w
                markContent()
                out.append(token)
                index += token.length
                continue
            }
        }
        val codePoint = html.kmpCodePointAt(index)
        val w = displayWidthOf(codePoint)
        if (width + w > budget) {
            cut = true
            break
        }
        width += w
        if (w > 0 && !kmpIsWhitespace(codePoint)) markContent()
        val charCount = kmpCharCount(codePoint)
        out.append(html, index, index + charCount)
        index += charCount
    }

    if (!cut || !hasVisibleHtmlContent(html, index)) return null

    // 截断点前面若有刚打开但尚无内容的标签，直接回退掉避免产出空标签。
    for (i in openTags.lastIndex downTo 0) {
        val tag = openTags[i]
        if (!tag.hasContent && tag.startIndex <= out.length) {
            out.setLength(tag.startIndex)
            openTags.removeAt(i)
        } else {
            break
        }
    }
    val trimmed = out.toString()
        .replace(FoldTrailingBrRegex, "")
        .trimEnd { it == '\u200b' || it.isWhitespace() }
    if (trimmed.isEmpty()) return null
    val result = StringBuilder(trimmed)
    for (i in openTags.lastIndex downTo 0) {
        result.append("</").append(openTags[i].name).append('>')
    }
    return result.toString()
}

private fun displayWidthOf(text: String): Int {
    var width = 0
    var i = 0
    while (i < text.length) {
        val codePoint = text.kmpCodePointAt(i)
        width += displayWidthOf(codePoint)
        i += kmpCharCount(codePoint)
    }
    return width
}

private fun displayWidthOf(codePoint: Int): Int {
    if (codePoint == 0x200B || codePoint == 0x200C || codePoint == 0x200D || codePoint == 0xFEFF) return 0
    val combining = codePoint in 0x0300..0x036F || codePoint in 0x1AB0..0x1AFF || codePoint in 0x1DC0..0x1DFF || codePoint in 0x20D0..0x20FF || codePoint in 0xFE00..0xFE0F || codePoint in 0xFE20..0xFE2F
    return if (combining) 0 else if (isWideCodePoint(codePoint)) 2 else 1
}

/** 东亚宽字符 + 中文语境下按全角算的歧义字符（引号、破折号、省略号等）。 */
private fun isWideCodePoint(codePoint: Int): Boolean = when (codePoint) {
    in 0x1100..0x115F -> true
    in 0x2010..0x201F -> true
    in 0x2026..0x2027, 0x2030, 0x2032, 0x2033 -> true
    in 0x2E80..0x303E -> true
    in 0x3041..0x33FF -> true
    in 0x3400..0x4DBF -> true
    in 0x4E00..0x9FFF -> true
    in 0xA000..0xA4CF -> true
    in 0xAC00..0xD7A3 -> true
    in 0xF900..0xFAFF -> true
    in 0xFE30..0xFE4F -> true
    in 0xFF00..0xFF60 -> true
    in 0xFFE0..0xFFE6 -> true
    in 0x1F000..0x1FAFF -> true
    in 0x20000..0x3FFFD -> true
    else -> false
}

/**
 * 剥离完整正文或详情页正文末尾残留的「...全文」跳转标签或「...展开」标记，
 * 仅在尾部确实存在对应截断标签时一并清理紧邻的省略号与空白，避免误伤作者原文末尾的省略号。
 */
internal fun stripTrailingFullTextMarker(html: String): String {
    if (html.isBlank()) return html
    var current = html
    while (true) {
        val next = current
            .replace(TrailingFullTextLinkRegex, "")
            .replace(TrailingExpandSpanRegex, "")
        if (next == current) break
        current = next
    }
    return current
}

/**
 * 服务端截断的长文尾部是 ` \u200b ...<span class="expand">展开</span>`，把这段标记去掉，
 * 免得后面再补「全文」入口时出现「…展开…全文」。若已带尾部 `<a ...>全文</a>` 则保留给后续识别。
 */
private fun stripServerTruncationMarker(html: String): String {
    val withoutExpand = html.replace(ServerExpandSpanRegex, "")
    if (TrailingFullTextLinkRegex.containsMatchIn(withoutExpand)) {
        return withoutExpand.trimEnd { it == '\u200b' || it == '\uFEFF' || it.isWhitespace() }
    }
    return withoutExpand.trimEnd { it == '\u200b' || it == '\uFEFF' || it == '.' || it == '…' || it.isWhitespace() }
}

private fun enrichSuperTopicLinks(textHtml: String, urlStruct: JSONArray?): String {
    if (textHtml.isBlank() || urlStruct == null || urlStruct.length() == 0) return textHtml
    var out = textHtml
    for (i in 0 until urlStruct.length()) {
        val entry = urlStruct.optJSONObject(i) ?: continue
        val pageId = entry.str("page_id").takeIf { it.startsWith("100808", ignoreCase = true) }
            ?: superTopicId(entry.str("ori_url"))
            ?: superTopicId(entry.str("long_url"))
            ?: continue
        val target = "https://weibo.com/p/${pageId.lowercase()}"
        val shortUrl = entry.str("short_url")
        if (shortUrl.isNotBlank() && out.contains(shortUrl)) {
            out = out.replace("href=\"$shortUrl\"", "href=\"$target\"")
                .replace("href='$shortUrl'", "href='$target'")
        }
    }
    return out
}

internal fun normalizeWeiboMediaUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val absolute = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
    return if (absolute.startsWith("http://") &&
        (absolute.contains("sinaimg.") || absolute.contains("weibocdn.com"))
    ) {
        "https://" + absolute.removePrefix("http://")
    } else {
        absolute
    }
}

internal fun isGenericCardIcon(url: String): Boolean {
    val lower = url.lowercase()
    return lower.contains("timeline_card_small_") ||
        (lower.contains("h5.sinaimg.cn/upload/") &&
            (lower.contains("_default.") || lower.contains("card_small")))
}

private fun firstWboxUrlFromStruct(urlStruct: JSONArray?): String {
    if (urlStruct == null) return ""
    for (i in 0 until urlStruct.length()) {
        val entry = urlStruct.optJSONObject(i) ?: continue
        val candidates = listOf(
            entry.str("h5_target_url"),
            entry.str("ori_url"),
            entry.str("long_url"),
            entry.str("short_url"),
        )
        val match = candidates.firstOrNull { com.cobo.app.ui.isWeiboWboxLink(it) }
        if (!match.isNullOrBlank()) return match
    }
    return ""
}

private fun pageCardImageUrl(page: JSONObject): String {
    val pagePicObj = page.optJSONObject("page_pic")
    val picInfo = page.optJSONObject("pic_info")
    val cardInfo = page.optJSONObject("card_info")
    val firstSubCard = cardInfo?.optJSONArray("cards")?.optJSONObject(0)
        ?: page.optJSONArray("cards")?.optJSONObject(0)
    // 优先取卡片大图字段（card_info.pic_url / media_pic_url / page_pic），跳过微博小链接占位灰图标（timeline_card_small_*）。
    val candidates = listOf(
        cardInfo?.str("pic_url").orEmpty(),
        cardInfo?.optJSONObject("page_pic")?.str("url").orEmpty(),
        page.str("media_pic_url"),
        pagePicObj?.str("url").orEmpty(),
        (page.opt("page_pic") as? String).orEmpty(),
        picInfo?.optJSONObject("pic_big")?.str("url").orEmpty(),
        picInfo?.optJSONObject("pic_middle")?.str("url").orEmpty(),
        picInfo?.optJSONObject("pic_small")?.str("url").orEmpty(),
        cardInfo?.str("pic").orEmpty(),
        firstSubCard?.optJSONObject("page_pic")?.str("url").orEmpty(),
        firstSubCard?.str("pic_url").orEmpty(),
        firstSubCard?.str("pic").orEmpty(),
        page.str("pic"),
        page.str("thumb_pic"),
    )
    return candidates
        .map { normalizeWeiboMediaUrl(it) }
        .firstOrNull { it.isNotBlank() && !isGenericCardIcon(it) }
        .orEmpty()
}

private fun isPlainSuperTopicOrUserPageInfo(page: JSONObject, schemeUrl: String): Boolean {
    val objType = page.str("object_type").lowercase()
    if (objType == "user" || objType == "super_topic" || objType == "topic") return true
    val pageId = page.str("page_id").trim().lowercase()
    if (pageId.startsWith("100808")) return true
    if (superTopicId(schemeUrl) != null) return true
    return false
}

/**
 * 提取微博 `page_info` 附带的大图/卡片预览图（兼容网页端 `type=bigPic` 与客户端容器端 `wbox`/`card_type=107` 卡片）。
 */
internal fun extractBigPicInfo(
    o: JSONObject,
    page: JSONObject?,
    pics: List<Pic>,
    hasVideo: Boolean,
    isVote: Boolean,
    urlStructOverride: JSONArray? = null,
): BigPicInfo? {
    if (page == null || hasVideo || isVote) return null
    val pageType = page.str("type").lowercase()
    val objType = page.str("object_type").lowercase()
    if (pageType == "video" || objType == "video" || isLivePageInfo(page) || objType == "hudongvote") return null

    val picUrl = pageCardImageUrl(page)
    if (picUrl.isBlank()) return null

    val pagePic = page.optJSONObject("page_pic")
    val cardInfo = page.optJSONObject("card_info")
    val buttonScheme = page.optJSONArray("buttons")
        ?.optJSONObject(0)
        ?.let { btn ->
            btn.optJSONObject("params")?.str("scheme").orEmpty()
                .ifBlank { btn.str("scheme") }
        }
        .orEmpty()
    val rawScheme = pagePic?.str("scheme").orEmpty()
        .ifBlank { page.str("page_url") }
        .ifBlank { page.str("scheme") }
        .ifBlank { cardInfo?.str("scheme").orEmpty() }
        .ifBlank { buttonScheme }
    val wboxFromStruct = firstWboxUrlFromStruct(urlStructOverride ?: o.optJSONArray("url_struct"))
    val groupIdFallback = extractGroupIdFromScheme(rawScheme)
        .ifBlank { extractGroupIdFromScheme(buttonScheme) }
        .ifBlank { extractGroupIdFromScheme(page.str("page_id")) }
        .ifBlank { extractGroupIdFromScheme(page.str("object_id")) }
    val schemeUrl = when {
        com.cobo.app.ui.isWeiboWboxLink(rawScheme) -> rawScheme
        wboxFromStruct.isNotBlank() && (rawScheme.isBlank() || com.cobo.app.ui.isWeiboShortLink(rawScheme)) -> wboxFromStruct
        groupIdFallback.isNotBlank() && (rawScheme.isBlank() || extractGroupIdFromScheme(rawScheme).isBlank()) ->
            "https://m.weibo.cn/p/index?containerid=230491$groupIdFallback"
        else -> rawScheme
    }

    val pageId = page.str("page_id").trim()
    val objectId = page.str("object_id").trim()
    val cardType = cardInfo?.str("card_type").orEmpty().trim()
    val isBigPicCard = cardType == "107" ||
        pageId.startsWith("231601") ||
        objectId.contains(":231601_")

    val isExplicitBigOrWbox = isBigPicCard ||
        pageType == "photo" || objType == "photo" || objType == "picture" ||
        com.cobo.app.ui.isWeiboPhotoPageLink(schemeUrl) ||
        pageType == "bigpic" || pageType == "big_pic" ||
        objType == "bigpic" || objType == "big_pic" ||
        pageType == "wbox" || objType == "wbox" || objType == "mini_program" ||
        com.cobo.app.ui.isWeiboWboxLink(schemeUrl) ||
        objectId.contains("wbox", ignoreCase = true)

    if (!isExplicitBigOrWbox) {
        if (pics.isNotEmpty() || isPlainSuperTopicOrUserPageInfo(page, schemeUrl)) {
            return null
        }
    }

    val title = page.str("page_title")
        .ifBlank { page.str("title") }
        .ifBlank { cardInfo?.str("title").orEmpty() }
        .trim()
    val rawSubtitle = page.str("content1")
        .ifBlank { page.str("tips") }
        .trim()
    val subtitle = if (rawSubtitle == title) {
        page.str("content2")
            .ifBlank { cardInfo?.str("content1").orEmpty() }
            .trim()
            .takeIf { it != title }
            .orEmpty()
    } else {
        rawSubtitle
    }
    return BigPicInfo(
        url = picUrl,
        scheme = schemeUrl,
        title = title,
        subtitle = subtitle,
        isLarge = isExplicitBigOrWbox,
    )
}

private fun videoCoverUrl(page: JSONObject, media: JSONObject?, pics: List<Pic>): String {
    val pagePicObj = page.optJSONObject("page_pic")
    val picInfo = media?.optJSONObject("pic_info")
    val raw = pagePicObj?.str("url").orEmpty()
        .ifBlank { (page.opt("page_pic") as? String).orEmpty() }
        .ifBlank { picInfo?.optJSONObject("pic_big")?.str("url").orEmpty() }
        .ifBlank { picInfo?.optJSONObject("pic_middle")?.str("url").orEmpty() }
        .ifBlank { picInfo?.optJSONObject("pic_small")?.str("url").orEmpty() }
        .ifBlank { page.str("pic") }
        .ifBlank { page.str("thumb_pic") }
        .ifBlank { pics.firstOrNull()?.thumb.orEmpty() }
        .trim()
    return normalizeWeiboMediaUrl(raw)
}

private fun firstPlaybackUrl(arr: JSONArray?): String {
    if (arr == null) return ""
    var fallback = ""
    for (i in 0 until arr.length()) {
        val play = arr.optJSONObject(i)?.optJSONObject("play_info") ?: continue
        val url = play.str("url")
        if (url.isBlank()) continue
        if (fallback.isBlank()) fallback = url
        val mime = play.str("mime")
        if (mime.contains("mp4", ignoreCase = true) || url.contains(".mp4", ignoreCase = true)) {
            return url
        }
    }
    return fallback
}

data class EditVersion(
    val createdAt: String,
    val textHtml: String,
    val pics: List<String> = emptyList(),
    /** Visibility-only history rows have no body; this holds their one-line description. */
    val note: String = "",
) {
    companion object {
        fun from(o: JSONObject?): EditVersion? {
            if (o == null) return null
            val note = if (o.has("history_type")) stripHtml(o.str("text")) else ""
            val text = if (note.isBlank()) {
                formatContainerTextToHtml(
                    o.str("text"),
                    o.optJSONArray("url_struct"),
                    o.optJSONArray("topic_struct"),
                )
            } else {
                ""
            }
            val ids = o.optJSONArray("pic_ids")
            val pics = if (ids == null) {
                emptyList()
            } else {
                buildList {
                    for (i in 0 until ids.length()) {
                        val id = ids.optString(i).orEmpty()
                        if (id.isNotBlank()) add("https://wx1.sinaimg.cn/large/$id.jpg")
                    }
                }
            }
            val created = o.str("created_at")
            if (note.isBlank() && text.isBlank() && pics.isEmpty()) return null
            return EditVersion(created, text, pics, note)
        }
    }
}

private val CommentNonRegionSourceRegex = Regex(
    """微博|客户端|网页版|浏览器|超话|手机|平板|iPhone|iPad|iPod|Android|Harmony|HUAWEI|华为|小米|Xiaomi|Redmi|红米|OPPO|vivo|OnePlus|一加|HONOR|荣耀|realme|真我|iQOO|魅族|Meizu|Samsung|三星|Pixel|Sony|索尼|Windows|Mac|Linux|Pro|Max|Ultra|Plus|Note|Fold|Flip|[0-9]""",
    RegexOption.IGNORE_CASE,
)

internal fun extractCommentRegion(o: JSONObject): String {
    val explicit = o.str("region_name").trim().ifBlank { o.str("ip_location").trim() }
    if (explicit.isNotBlank()) {
        return explicit
            .removePrefix("发布于")
            .removePrefix("来自")
            .removePrefix("IP属地：")
            .removePrefix("IP属地:")
            .removePrefix("IP属地")
            .trim()
    }
    val src = stripHtml(o.str("source")).trim()
    if (src.isBlank()) return ""
    if (src.startsWith("来自")) {
        val place = src.removePrefix("来自").trim()
        return if (place.isNotBlank() && !CommentNonRegionSourceRegex.containsMatchIn(place)) place else ""
    }
    if (src.startsWith("发布于")) {
        return src.removePrefix("发布于").trim()
    }
    return if (src.length in 1..16 && !CommentNonRegionSourceRegex.containsMatchIn(src)) src else ""
}

data class Comment(
    val id: String,
    val textHtml: String,
    val user: User?,
    val createdAt: String,
    val likes: Int,
    val liked: Boolean = false,
    /** 评论自带的配图（图片评论），按上传顺序。 */
    val pics: List<Pic> = emptyList(),
    /** 评论自带的语音（如评论罗伯特的 `[语音评论3"]`），桌面端 `comment_audio` 字段提供真实 MP3 直链。 */
    val audio: CommentAudio? = null,
    /** ID 后面那串粉丝标识（铁粉 / 钻粉…）。接口给的是现成的小图，直接按图渲染。 */
    val badges: List<CommentBadge> = emptyList(),
    /** 接口没给 `comment_badge` 小图但给了 `comment_bubble` / `comment_dynamic_message` 时的粉丝等级兜底（如「铁粉」「金粉」「钻粉」）。 */
    val fanTier: String = "",
    val reply: Comment? = null,
    /** The replies Weibo inlines under a comment, oldest first. */
    val replies: List<Comment> = emptyList(),
    /** How many replies the comment has in total; [replies] is only a preview. */
    val replyCount: Int = 0,
    val region: String = "",
) {
    companion object {
        fun from(o: JSONObject?, depth: Int = 0): Comment? {
            if (o == null) return null
            val id = o.str("id").ifBlank { o.str("idstr") }
            if (id.isBlank()) return null
            val children = if (depth < 1) o.optJSONArray("comments") else null
            val replies = if (children == null) {
                emptyList()
            } else {
                buildList {
                    for (i in 0 until children.length()) {
                        from(children.optJSONObject(i), depth + 1)?.let(::add)
                    }
                }
            }
            val audio = parseCommentAudio(o)
            val rawTextHtml = formatContainerTextToHtml(
                o.str("text"),
                o.optJSONArray("url_struct"),
                o.optJSONArray("topic_struct"),
            )
            val textHtml = if (audio != null) stripVoiceCommentPlaceholder(rawTextHtml) else rawTextHtml
            val parsedPics = commentPicsOf(o)
                .ifEmpty { picsFromUrlStruct(o.optJSONArray("url_struct")) }
                .ifEmpty { inlinePicsFromHtml(textHtml) }
            return Comment(
                id = id,
                textHtml = textHtml,
                user = User.from(o.optJSONObject("user")),
                createdAt = o.str("created_at"),
                // The hot list spells it `like_count`, the chronological one `like_counts`.
                likes = if (o.has("like_count")) o.int("like_count") else o.int("like_counts"),
                liked = parseCommentLiked(o),
                pics = parsedPics,
                audio = audio,
                badges = commentBadgesOf(o),
                fanTier = commentFanTierOf(o),
                reply = if (depth < 1) from(o.optJSONObject("reply") ?: o.optJSONObject("reply_comment"), depth + 1) else null,
                replies = replies,
                replyCount = o.optInt("total_number", replies.size),
                region = extractCommentRegion(o),
            )
        }
    }
}

internal fun parseStatusLiked(o: JSONObject): Boolean =
    o.optBoolean("liked", false) ||
        o.int("liked") > 0 ||
        o.int("attitudes_status") > 0

internal fun parseCommentLiked(o: JSONObject): Boolean =
    o.optBoolean("liked", false) ||
        o.int("liked") > 0 ||
        o.int("like_state") > 0 ||
        o.optBoolean("isLiked", false)

data class CommentAudio(
    val url: String,
    val durationMs: Long = 0L,
    val mediaId: String = "",
)

private val VoiceCommentPlaceholderRegex = Regex("""\s*\[语音评论\s*\d+\s*(?:&quot;|"|″|')?\]""")

internal fun stripVoiceCommentPlaceholder(html: String): String =
    VoiceCommentPlaceholderRegex.replace(html, "").trim()

private fun parseCommentAudio(o: JSONObject): CommentAudio? {
    val obj = o.optJSONObject("comment_audio") ?: return null
    val rawUrl = obj.str("media_url").trim()
    if (rawUrl.isBlank()) return null
    val url = when {
        rawUrl.startsWith("//") -> "https:$rawUrl"
        rawUrl.startsWith("http://", ignoreCase = true) && rawUrl.contains("weibocdn.com", ignoreCase = true) ->
            "https://" + rawUrl.removePrefix("http://")
        else -> rawUrl
    }
    return CommentAudio(
        url = url,
        durationMs = obj.optLong("duration", 0L).coerceAtLeast(0L),
        mediaId = obj.str("media_id").trim(),
    )
}

private fun picsFromUrlStruct(urlStruct: JSONArray?): List<Pic> {
    if (urlStruct == null || urlStruct.length() == 0) return emptyList()
    val out = LinkedHashMap<String, Pic>()
    fun addPic(pic: Pic) {
        val key = pic.large.ifBlank { pic.thumb }
        if (key.isNotBlank()) out.putIfAbsent(key, pic)
    }
    for (i in 0 until urlStruct.length()) {
        val entry = urlStruct.optJSONObject(i) ?: continue
        picsOf(entry).forEach(::addPic)
        entry.optJSONObject("pic")?.let(::picOf)?.let(::addPic)
        entry.optJSONObject("pic_info")?.let(::picOf)?.let(::addPic)
        for (field in listOf("ori_url", "long_url", "h5_target_url")) {
            val rawUrl = entry.str(field).trim()
            if (rawUrl.isBlank()) continue
            val unwrapped = com.cobo.app.ui.unwrapWeiboLink(rawUrl)
            when {
                com.cobo.app.ui.isImageLink(unwrapped) -> {
                    val thumb = normalizeWeiboMediaUrl(unwrapped)
                    addPic(Pic(thumb = thumb, large = com.cobo.app.ui.toLargeSinaImageUrl(thumb)))
                }
                com.cobo.app.ui.isWeiboPhotoPageLink(unwrapped) -> {
                    com.cobo.app.ui.extractWeiboPhotoPid(unwrapped)?.let { pid ->
                        addPic(
                            Pic(
                                thumb = "https://wx1.sinaimg.cn/orj360/$pid.jpg",
                                large = "https://wx1.sinaimg.cn/large/$pid.jpg",
                            ),
                        )
                    }
                }
            }
        }
    }
    return out.values.toList()
}

private fun inlinePicsFromHtml(html: String): List<Pic> =
    com.cobo.app.ui.extractDirectImageUrlsFromHtml(html)
        .map { (thumb, large) -> Pic(thumb = thumb, large = large) }

/**
 * 评论配图。H5 的评论带 `pic_ids` + `pic_infos`（也偶尔直接给 `pics`），客户端通道只回一个
 * `pic` 字段，字符串或对象两种写法都有；都收，没图就是空表。
 */
private fun commentPicsOf(o: JSONObject): List<Pic> {
    val pics = picsOf(o)
    if (pics.isNotEmpty()) return pics
    // 优先按 JSONObject/JSONArray 解析 `pic`，不能直接调 `o.str("pic")`——JSONObject.toString() 会把对象拼成 `{"pid":...}` 当作图片地址。
    o.optJSONObject("pic")?.let { obj ->
        picOf(obj)?.let { return listOf(it) }
    }
    o.optJSONArray("pic")?.let { arr ->
        val parsed = buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let(::picOf)?.let(::add)
            }
        }
        if (parsed.isNotEmpty()) return parsed
    }
    o.optJSONObject("pic_info")?.let { info ->
        picOf(info)?.let { return listOf(it) }
    }
    val singlePid = (o.opt("pic_id") as? String)?.trim().orEmpty()
    if (singlePid.isNotBlank() && !singlePid.equals("null", ignoreCase = true)) {
        return listOf(
            Pic(
                thumb = "https://wx1.sinaimg.cn/orj360/$singlePid.jpg",
                large = "https://wx1.sinaimg.cn/large/$singlePid.jpg",
            ),
        )
    }
    val single = (o.opt("pic") as? String)?.trim().orEmpty()
    if (single.isNotBlank() && !single.equals("null", ignoreCase = true)) {
        val url = normalizeWeiboMediaUrl(single)
        if (url.isNotBlank()) {
            return listOf(Pic(thumb = url, large = com.cobo.app.ui.toLargeSinaImageUrl(url)))
        }
    }
    return emptyList()
}

/**
 * 评论 ID 后面的粉丝标识。`comment_badge`（H5 / 网页）与 `user.icons`（客户端通道）里放的都是现成小图：
 * `{"pic_url": ".../member_7_bigfan2_4.png", "name": "loyal_fans", "type_and_level": "2_4"}`。
 * 兼容放在 `comment` 或 `user` 下、单对象或数组、`icons` 里的粉丝勋章，以及 `//` 协议相对地址。
 */
private fun commentBadgesOf(o: JSONObject): List<CommentBadge> {
    val userObj = o.optJSONObject("user")
    val badgeArrays = listOfNotNull(
        o.optJSONArray("comment_badge"),
        userObj?.optJSONArray("comment_badge"),
    )
    val singleObjects = listOfNotNull(
        o.optJSONObject("comment_badge"),
        userObj?.optJSONObject("comment_badge"),
    )
    val iconArrays = listOfNotNull(
        o.optJSONArray("icons"),
        userObj?.optJSONArray("icons"),
    )
    return buildList {
        val seen = HashSet<String>()
        fun addBadge(b: JSONObject?, requireFansIcon: Boolean) {
            if (b == null) return
            if (b.int("hide") == 1) return
            val rawPic = b.str("pic_url")
                .ifBlank { b.str("url") }
                .ifBlank { b.str("pic") }
                .ifBlank { b.str("icon_url") }
                .ifBlank { b.str("icon") }
                .trim()
            if (rawPic.isBlank()) return
            val pic = if (rawPic.startsWith("//")) "https:$rawPic" else rawPic
            if (requireFansIcon && !isFansIconObject(b, pic)) return
            val name = b.str("type").ifBlank { b.str("name") }
            if (seen.add(pic)) add(CommentBadge(pic = pic, name = name))
        }
        for (arr in badgeArrays) {
            for (i in 0 until arr.length()) addBadge(arr.optJSONObject(i), requireFansIcon = false)
        }
        for (obj in singleObjects) addBadge(obj, requireFansIcon = false)
        for (arr in iconArrays) {
            for (i in 0 until arr.length()) addBadge(arr.optJSONObject(i), requireFansIcon = true)
        }
    }
}

private fun isFansIconObject(b: JSONObject, picUrl: String): Boolean {
    val type = b.str("type").lowercase()
    val name = b.str("name").lowercase()
    val ext = b.optJSONObject("actionlog")?.str("ext").orEmpty().lowercase()
    val scheme = b.str("scheme").lowercase()
    val lowerUrl = picUrl.lowercase()
    return type in FANS_ICON_NAMES ||
        name in FANS_ICON_NAMES ||
        ext == "status:fans" ||
        scheme.contains("bigfans") ||
        lowerUrl.contains("bigfan") ||
        lowerUrl.contains("loyal_fans")
}

private val FANS_ICON_NAMES = setOf(
    "loyal_fans",
    "diamond_fans",
    "gold_fans",
    "iron_fans",
    "super_fans",
    "fans",
)

private fun commentFanTierOf(o: JSONObject): String {
    fun extract(obj: JSONObject?): String {
        if (obj == null) return ""
        val obtainType = obj.optInt("obtain_type", -1)
        val id = obj.str("id").trim()
        val rawName = (obj.optJSONObject("name")?.str("zh_CN")?.takeIf { it.isNotBlank() }
            ?: obj.str("name"))
            .trim()
        val idLower = id.lowercase()
        val isFanBubble = obtainType == 3 ||
            rawName.endsWith("专属") ||
            rawName.contains("粉") ||
            idLower.startsWith("tie") ||
            idLower.startsWith("jin") ||
            idLower.startsWith("zuan") ||
            idLower.startsWith("zhiai") ||
            idLower.startsWith("fan")
        if (!isFanBubble) return ""
        val cleaned = rawName.removeSuffix("专属").trim()
        if (cleaned.isNotBlank() && cleaned != "会员") return cleaned
        return when {
            idLower.startsWith("zuan") -> "钻粉"
            idLower.startsWith("jin") -> "金粉"
            idLower.startsWith("tie") -> "铁粉"
            idLower.startsWith("zhiai") -> "挚爱粉"
            else -> ""
        }
    }
    return extract(o.optJSONObject("comment_bubble"))
        .ifBlank { extract(o.optJSONObject("comment_dynamic_message")) }
}

private fun outerOwnsPageMedia(
    outerRawText: String,
    page: JSONObject?,
    retweetedObj: JSONObject?,
): Boolean {
    if (retweetedObj == null) return true
    val retweetText = extractLongTextContent(retweetedObj)
        ?: retweetedObj.str("text")
    val outerHasUrl = outerRawText.contains("http://") || outerRawText.contains("https://")
    val retweetHasUrl = retweetText.contains("http://") || retweetText.contains("https://")
    if (!outerHasUrl || retweetHasUrl) return false
    val pageUrl = page?.str("page_url").orEmpty()
    return pageUrl.isBlank() || outerRawText.contains(pageUrl)
}

/** 评论 ID 后面的一枚粉丝标识，比如「铁粉」「钻粉」。 */
data class CommentBadge(val pic: String, val name: String = "")

data class SearchFeaturedUser(
    val user: User,
    val desc1: String = "",
    val desc2: String = "",
    val desc2Scheme: String = "",
)

data class FeedPage(
    val items: List<Status>,
    val sinceId: String?,
    val recommendedUsers: List<User> = emptyList(),
    val featuredUsers: List<SearchFeaturedUser> = emptyList(),
    val partialReason: String? = null,
)

/** How the detail page orders its comments: the hot list, or every comment in time order. */
enum class CommentSort { Hot, Time }

/** 详情页打开时的默认定位区域：正文顶端、评论区或转发区。 */
enum class DetailInitialSection { Body, Comments, Reposts }

/** 详情页下方互动区当前激活的标签页。 */
enum class DetailSectionTab { Comments, Reposts }

/**
 * 详情页「转发」列表的分页结果；[nextPage] 为 0 时表示已无更多转发。
 */
data class RepostPage(
    val items: List<Status>,
    val nextPage: Int = 0,
)

/** 详情页 LazyColumn 中「评论 / 转发」分组头所在的条目索引。 */
internal fun detailSectionHeaderIndex(hasEditHistory: Boolean): Int =
    if (hasEditHistory) 2 else 1

/**
 * 计算详情页互动区底部所需的最小占位高度（px），确保从外侧直达评论/转发区或原地切换筛选/标签时，
 * 分组头下方内容总高度不低于可视区高度，避免 LazyColumn 反向夹紧滚动位置将画面拉回正文顶部。
 */
internal fun computeDetailSectionFillerHeightPx(
    usableViewportPx: Int,
    activeItemCount: Int,
    preservePosition: Boolean,
    headerAndFooterPx: Int,
    minItemHeightPx: Int,
): Int {
    if (!preservePosition || usableViewportPx <= 0) return 0
    val estimatedBodyPx = headerAndFooterPx.coerceAtLeast(0) +
        activeItemCount.coerceAtLeast(0) * minItemHeightPx.coerceAtLeast(0)
    return (usableViewportPx - estimatedBodyPx).coerceAtLeast(0)
}

/** 解析 Share 客户端 `statuses/repost_timeline` 返回的一页转发微博。 */
internal fun parseRepostsClient(root: JSONObject, curPage: Int): RepostPage {
    val arr = root.optJSONArray("reposts") ?: JSONArray()
    val items = statusesOf(arr)
    val total = root.optInt("total_number", 0)
    val nextCursor = root.optLong("next_cursor", 0L)
    val hasMore = items.isNotEmpty() && (nextCursor > 0L || curPage * 20 < total)
    return RepostPage(
        items = items,
        nextPage = if (hasMore) curPage + 1 else 0,
    )
}

/** 解析 H5 `api/statuses/repostTimeline` 返回的一页转发微博。 */
internal fun parseRepostsWeb(root: JSONObject, curPage: Int): RepostPage {
    val data = root.optJSONObject("data") ?: return RepostPage(emptyList(), 0)
    val arr = data.optJSONArray("data") ?: JSONArray()
    val items = statusesOf(arr)
    val last = data.optInt("max", 0)
    return RepostPage(
        items = items,
        nextPage = if (items.isNotEmpty() && curPage < last) curPage + 1 else 0,
    )
}

/** 解析桌面端 `ajax/statuses/repostTimeline` 返回的一页转发微博。 */
internal fun parseRepostsDesktop(root: JSONObject, curPage: Int): RepostPage {
    if (root.optInt("ok", 0) != 1) return RepostPage(emptyList(), 0)
    val arr = root.optJSONArray("data") ?: JSONArray()
    val items = statusesOf(arr)
    val last = root.optInt("max_page", 0)
    return RepostPage(
        items = items,
        nextPage = if (items.isNotEmpty() && curPage < last) curPage + 1 else 0,
    )
}

/**
 * One page of comments. [maxId]/[maxIdType] carry the hot list's cursor, [nextPage] the
 * chronological list's next page number (0 when there is none left).
 */
data class CommentPage(
    val items: List<Comment>,
    val maxId: String,
    val maxIdType: Int,
    val nextPage: Int = 0,
)

enum class HotMarker { Ranked, Pinned, Rising, Bullet }

data class HotItem(
    val title: String,
    val scheme: String,
    val label: String = "",
    val rank: Int = 0,
    val marker: HotMarker = HotMarker.Ranked,
    val detail: String = "",
    val badgeUrl: String = "",
    val markerUrl: String = "",
)

data class HotLink(val title: String, val scheme: String)

data class HotSection(
    val title: String,
    val subtitle: String,
    val headerLink: HotLink?,
    val items: List<HotItem>,
    val links: List<HotLink>,
)

/**
 * 热搜的榜单。[filterType] 就是 `106003type=25` 容器认的 `filter_type`。
 *
 * 官方微博热搜页顶栏主分类包含全部热搜、文娱、社会、生活、个性化、科技、体育、ACG 与同城；
 * 同城（`region`）要配合城市参数，由 `cardlist_head_cards` 单独解析出入口。
 * 新增的科技、体育、ACG 按 C27 默认不在搜索面板勾选（[defaultEnabled] = false），可在设置里按需开启。
 */
enum class HotBoard(
    val label: String,
    val filterType: String,
    val defaultEnabled: Boolean = true,
) {
    Realtime("全部热搜", "realtimehot"),
    Fun("文娱", "fun"),
    Social("社会", "social"),
    Life("生活", "lifenav"),
    Mine("个性化", "mineband"),
    Tech("科技", "technologynav", defaultEnabled = false),
    Sports("体育", "sportnav", defaultEnabled = false),
    Acg("ACG", "gamenav", defaultEnabled = false),
    ;

    /** 只勾选这一个榜时在标签栏位置显示的小标题。 */
    val singleTitle: String
        get() = if (label.endsWith("热搜") || label.endsWith("榜")) label else "${label}热搜"
}

/**
 * 搜索页与热搜页标签栏里的单个榜单：既可以是标准 `106003` 热搜榜，
 * 也可以是 `232992` 下的单个独立垂类榜（如「电影榜」「动漫榜」「手机品牌榜」），
 * 两者可在热搜榜单设置页内平级混排、自由拖拽排序，并在标签栏里独立展示。
 */
sealed interface HotBoardTab {
    /** 持久化与去重用的稳定键：标准榜直接用 `filterType`，垂类榜用 `vertical:<key>`。 */
    val storageKey: String
    val label: String
    val isVertical: Boolean
    val singleTitle: String
        get() = if (label.endsWith("热搜") || label.endsWith("榜")) label else "${label}热搜"

    data class Standard(val board: HotBoard) : HotBoardTab {
        override val storageKey: String get() = board.filterType
        override val label: String get() = board.label
        override val isVertical: Boolean get() = false
        override val singleTitle: String get() = board.singleTitle
    }

    data class Vertical(val key: String) : HotBoardTab {
        override val storageKey: String get() = "$VerticalKeyPrefix$key"
        override val label: String get() = verticalBoardDisplayName(key)
        override val isVertical: Boolean get() = true
    }

    companion object {
        const val VerticalKeyPrefix = "vertical:"
        val DefaultTabs: List<HotBoardTab> =
            HotBoard.entries.filter { it.defaultEnabled }.map(::Standard)
        val AllStandardTabs: List<HotBoardTab.Standard> =
            HotBoard.entries.map(::Standard)

        fun fromStorageKey(raw: String): HotBoardTab? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            if (trimmed.startsWith(VerticalKeyPrefix)) {
                val key = trimmed.removePrefix(VerticalKeyPrefix).trim()
                return key.takeIf { it.isNotEmpty() }?.let(::Vertical)
            }
            return HotBoard.entries.firstOrNull { it.filterType == trimmed }?.let(::Standard)
        }
    }
}

/** 搜索「话题 / 超话 / 地点」分类的一条结果。标题去掉了两侧的 #，[desc1]/[desc2] 是阅读、讨论或打卡数。 */
data class TopicItem(
    val title: String,
    val desc1: String = "",
    val desc2: String = "",
    val scheme: String = "",
    val containerId: String? = null,
    val pic: String = "",
)

data class MessageItem(
    val id: String,
    val text: String,
    val createdAt: String,
    val user: User?,
    val unread: Int,
    val scheme: String,
    /** 群聊会话的 gid；一对一私信为空串。 */
    val gid: String = "",
    val isTop: Boolean = false,
    val isMuted: Boolean = false,
    val hasMention: Boolean = false,
    val memberCount: Int = 0,
    val bulletin: String = "",
    val senderName: String = "",
    val groupNotice: String = "",
) {
    val isGroup: Boolean get() = gid.isNotBlank()

    fun sameConversation(other: MessageItem): Boolean {
        if (gid.isNotBlank() || other.gid.isNotBlank()) return gid == other.gid
        val uid = user?.id.orEmpty()
        val otherUid = other.user?.id.orEmpty()
        if (uid.isNotBlank() && otherUid.isNotBlank()) return uid == otherUid
        if (scheme.isNotBlank() && other.scheme.isNotBlank()) return scheme == other.scheme
        return id.isNotBlank() && id == other.id
    }
}

data class ChatReaction(
    val name: String,
    val count: Int,
    val selected: Boolean = false,
)

data class ChatLinkCard(
    val url: String,
    val title: String,
    val summary: String = "",
    val imageUrl: String = "",
    val sourceText: String = "",
)

data class GroupMemberInfo(
    val id: String,
    val name: String,
    val avatar: String,
    val gender: String = "",
    val verified: Boolean = false,
    val verifiedType: Int = -1,
    val role: Int = 0, // 0 member, 1 admin, 2 owner
    val groupNick: String = "",
    val title: String = "",
    val titleKind: String = "", // "custom" | "active" | ""
    val level: Int = 0,
    val joinTime: String = "",
) {
    val displayName: String get() = groupNick.ifBlank { name }
}

data class GroupDetailInfo(
    val id: String,
    val name: String,
    val avatar: String,
    val description: String,
    val bulletin: String,
    val memberCount: Int,
    val maxMemberCount: Int,
    val ownerId: String,
    val adminIds: Set<String>,
    val userCustomMsgSetting: String,
    val availableSettingTypes: List<String>,
    val members: List<GroupMemberInfo>,
    val maleCount: Int,
    val femaleCount: Int,
    val unknownGenderCount: Int,
    val membersTruncated: Boolean,
    val shortNo: String = "",
    val linkedTopic: String = "",
    val linkedTopicContainerId: String = "",
    val linkedTopicUrl: String = "",
    val affiliationUid: String = "",
    val affiliationName: String = "",
    val createTime: String = "",
    val groupUrl: String = "",
    val publicity: Int = 0,
    val validateType: Int = 0,
    val groupType: Int = 0,
    val superGroupType: Int = 0,
    val affiJoinType: Int = 0,
    val allowEarlyMsg: Boolean? = null,
    val activeCount: Int = 0,
    val myGroupNick: String = "",
    val bulletinAuthor: String = "",
    val bulletinTime: String = "",
    val groupAdminScheme: String = "",
    val totalMemberTitles: Int = 0,
    val titleStats: Map<String, Int> = emptyMap(),
    val femaleRatioPercent: Int? = null,
    val femaleStatCount: Int? = null,
    val ironFanPercent: Int? = null,
    val ironFanCount: Int? = null,
)

enum class GroupHistoryFilter(val label: String) {
    All("全部"),
    Media("图片与视频"),
    Links("微博链接"),
    Files("文件"),
}

private val ChatWeiboLinkExtractRegex = Regex(
    """https?://(?:(?:www|m|s|video|h5)\.)?(?:weibo\.com|weibo\.cn|t\.cn)/[^\s<>"]+""",
    RegexOption.IGNORE_CASE,
)

internal fun formatGroupUnixDate(raw: String, pattern: String = "yyyy-MM-dd"): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank() || trimmed == "0" || trimmed == "null") return ""
    val numeric = trimmed.toLongOrNull()
    if (numeric != null && numeric > 0L) {
        val millis = if (numeric < 10_000_000_000L) numeric * 1000L else numeric
        return runCatching { com.cobo.app.platform.formatEpochMillis(millis, pattern) }.getOrDefault(trimmed)
    }
    val parsed = parseWeiboTimeMillis(trimmed)
    if (parsed > 0L) {
        return runCatching { com.cobo.app.platform.formatEpochMillis(parsed, pattern) }.getOrDefault(trimmed)
    }
    return trimmed
}

internal fun extractWeiboLinksFromMessage(msg: ChatMessage): List<ChatLinkCard> {
    if (msg.isCenteredNotice) return emptyList()
    val seen = LinkedHashSet<String>()
    val out = ArrayList<ChatLinkCard>(msg.linkCards.size + 1)
    for (card in msg.linkCards) {
        val key = card.url.trim().trimEnd('/', ')', ']', '，', '。')
        if (key.isNotBlank() && seen.add(key)) {
            out.add(card)
        }
    }
    val plain = msg.text
    if (plain.contains("http", ignoreCase = true)) {
        for (match in ChatWeiboLinkExtractRegex.findAll(plain)) {
            val url = match.value.trim().trimEnd('.', ',', ';', ')', ']', '，', '。', '！', '？')
            if (url.isBlank() || !seen.add(url.trimEnd('/'))) continue
            val isWeiboPost = url.contains("weibo.com/", ignoreCase = true) ||
                url.contains("m.weibo.cn/status/", ignoreCase = true) ||
                url.contains("m.weibo.cn/detail/", ignoreCase = true)
            val label = when {
                isWeiboPost -> "微博链接"
                url.contains("t.cn/", ignoreCase = true) -> "微博短链"
                else -> "链接"
            }
            out.add(
                ChatLinkCard(
                    url = url,
                    title = url.removePrefix("https://").removePrefix("http://"),
                    sourceText = label,
                ),
            )
        }
    }
    return out
}

internal fun filterGroupHistoryMessages(
    messages: List<ChatMessage>,
    filter: GroupHistoryFilter,
    query: String = "",
    memberUid: String = "",
    users: Map<String, User> = emptyMap(),
    memberNames: Map<String, String> = emptyMap(),
): List<ChatMessage> {
    val cleanQuery = query.trim().lowercase()
    val cleanUid = memberUid.trim()
    return messages.filter { msg ->
        if (msg.isCenteredNotice) return@filter false
        if (cleanUid.isNotBlank() && msg.senderId != cleanUid) return@filter false
        val typeMatch = when (filter) {
            GroupHistoryFilter.All -> true
            GroupHistoryFilter.Media -> msg.isImage || msg.isVideo
            GroupHistoryFilter.Links -> extractWeiboLinksFromMessage(msg).isNotEmpty()
            GroupHistoryFilter.Files -> msg.isFile
        }
        if (!typeMatch) return@filter false
        if (cleanQuery.isBlank()) return@filter true
        val senderName = memberNames[msg.senderId].orEmpty()
            .ifBlank { users[msg.senderId]?.name.orEmpty() }
        val fileName = msg.fileAttachment?.name.orEmpty()
        val linkText = msg.linkCards.joinToString(" ") { "${it.title} ${it.url} ${it.sourceText}" }
        msg.text.contains(cleanQuery, ignoreCase = true) ||
            senderName.contains(cleanQuery, ignoreCase = true) ||
            fileName.contains(cleanQuery, ignoreCase = true) ||
            linkText.contains(cleanQuery, ignoreCase = true)
    }
}

/**
 * 会话 scheme 里的群聊 id。
 *
 * 一对一私信是 `/message/chat?uid=<uid>`，群聊是 `/message/chat?gid=<gid>`；
 * 列表接口不给单独字段，只能从 scheme 里拆。群聊的 `user` 是群主或系统号，
 * 拿它当 uid 去调私信接口会得到 20003「用户不存在」。
 */
internal fun chatGidOf(scheme: String): String =
    scheme.substringAfter('?', "")
        .split('&')
        .firstOrNull { it.startsWith("gid=") }
        ?.substringAfter('=')
        ?.takeIf { it.isNotBlank() }
        .orEmpty()

internal fun conversationStorageKey(item: MessageItem): String {
    val gid = item.gid.trim()
    if (gid.isNotBlank()) return "gid:$gid"
    val uid = item.user?.id?.trim().orEmpty()
    if (uid.isNotBlank()) return "uid:$uid"
    val scheme = item.scheme.trim()
    if (scheme.isNotBlank()) return "scheme:$scheme"
    val id = item.id.trim()
    if (id.isNotBlank()) return "id:$id"
    return ""
}

internal fun filterVisibleConversations(
    items: List<MessageItem>,
    hiddenKeys: Set<String>,
): List<MessageItem> {
    if (hiddenKeys.isEmpty()) return items
    return items.filter { conversationStorageKey(it) !in hiddenKeys }
}

/**
 * 一条私信。
 *
 * - [mediaType] 1 是图片，正文在 [imageUrl] / [thumbUrl]，[text] 只是占位；
 * - [dmType] 9 是系统提示（居中的灰条，不是气泡）；
 * - [pending] / [failed] 只用于本地乐观发送的那条，服务端回来的消息两者都是 false。
 */
private val RecallTombstoneRegex = Regex("""^.{0,40}撤回了一条消息。?$""")
private val GroupNoticeWrapperRegex = Regex("""^(?:\[(.+)\]|【(.+)】|［(.+)］)$""")
private val PositiveIntIdRegex = Regex("""^[1-9]\d{0,18}$""")
private val SinaPicIdSafeRegex = Regex("""^[A-Za-z0-9_-]{1,128}$""")
private val ChatBroadcastSenders = setOf("粉丝群助手", "系统通知", "微博群助手", "微博管理员")
private val AllowedGroupNotices = setOf("特别提醒", "红包通知", "空降通知")

internal fun normalizeSinaPictureUrl(raw: String): String {
    val candidate = raw.trim().let { if (it.startsWith("//")) "https:$it" else it }
    if (!candidate.startsWith("http://", true) && !candidate.startsWith("https://", true)) return ""
    val lower = candidate.lowercase()
    return if (lower.startsWith("http://") && lower.contains("sinaimg.cn")) {
        "https://" + candidate.removePrefix("http://").removePrefix("HTTP://")
    } else {
        candidate
    }
}

internal fun extractChatPictureInfos(raw: JSONArray?): Triple<String, String, String> {
    if (raw == null || raw.length() == 0) return Triple("", "", "")
    for (i in 0 until raw.length()) {
        val item = raw.optJSONObject(i) ?: continue
        val thumb = normalizeSinaPictureUrl(item.str("thumbnail_pic"))
        val mid = normalizeSinaPictureUrl(item.str("bmiddle_pic"))
        val orig = normalizeSinaPictureUrl(item.str("original_pic"))
        val large = orig.ifBlank { mid }.ifBlank { thumb }
        val preview = mid.ifBlank { orig }.ifBlank { thumb }
        val pid = item.str("pid").trim().takeIf { SinaPicIdSafeRegex.matches(it) }.orEmpty()
        if (large.isNotBlank()) return Triple(large, preview, pid)
    }
    return Triple("", "", "")
}

internal fun extractChatUrlObjects(
    arr: JSONArray?,
    rawBody: String,
    skipVideoCards: Boolean = false,
): Pair<String, List<ChatLinkCard>> {
    if (arr == null || arr.length() == 0) return "" to emptyList()
    val trimmedBody = rawBody.trim()
    var collectionPid = ""
    val cards = ArrayList<ChatLinkCard>()
    for (i in 0 until arr.length()) {
        val entry = arr.optJSONObject(i) ?: continue
        val outerObj = entry.optJSONObject("object")
        val innerObj = outerObj?.optJSONObject("object")
        val objType = outerObj?.str("object_type").orEmpty()
        if (skipVideoCards && objType.equals("video", ignoreCase = true)) {
            continue
        }
        if (objType == "collection") {
            if (collectionPid.isBlank()) {
                val ids = innerObj?.optJSONArray("pic_ids") ?: outerObj?.optJSONArray("pic_ids")
                if (ids != null) {
                    for (j in 0 until ids.length()) {
                        val id = ids.optString(j).trim()
                        if (SinaPicIdSafeRegex.matches(id)) {
                            collectionPid = id
                            break
                        }
                    }
                }
            }
            continue
        }
        val statusObj = entry.optJSONObject("status")
        val infoObj = entry.optJSONObject("info")
        if (outerObj == null && statusObj == null) continue
        val url = listOf(
            innerObj?.str("target_url").orEmpty(),
            infoObj?.str("url_long").orEmpty(),
            innerObj?.str("url").orEmpty(),
            entry.str("url_ori"),
            infoObj?.str("url_short").orEmpty(),
        ).firstOrNull { it.startsWith("http://", true) || it.startsWith("https://", true) }.orEmpty()
        if (url.isBlank()) continue
        val statusUser = statusObj?.optJSONObject("user")
        val title = statusUser?.str("screen_name").orEmpty()
            .ifBlank { innerObj?.str("display_name").orEmpty() }
            .ifBlank { outerObj?.str("display_name").orEmpty() }
            .ifBlank { infoObj?.str("title").orEmpty() }
        val summary = statusObj?.str("text").orEmpty()
            .ifBlank { innerObj?.str("summary").orEmpty() }
            .ifBlank { infoObj?.str("description").orEmpty() }
        val img = normalizeSinaPictureUrl(
            innerObj?.optJSONObject("image")?.str("url").orEmpty()
                .ifBlank { statusObj?.str("thumbnail_pic").orEmpty() }
                .ifBlank { statusObj?.str("bmiddle_pic").orEmpty() }
                .ifBlank { statusObj?.str("original_pic").orEmpty() },
        )
        val sourceText = if (trimmedBody.isNotBlank() && trimmedBody in setOf(url, entry.str("url_ori"), infoObj?.str("url_short").orEmpty())) {
            trimmedBody
        } else {
            ""
        }
        cards.add(ChatLinkCard(url = url, title = title, summary = summary, imageUrl = img, sourceText = sourceText))
    }
    return collectionPid to cards
}

internal fun normalizeWebImRefId(raw: Any?): String {
    if (raw == null || raw == JSONObject.NULL) return ""
    val s = raw.toString().trim()
    if (!PositiveIntIdRegex.matches(s)) return ""
    return if (s.length < 19 || s <= "9223372036854775807") s else ""
}

internal fun parseChatReactions(raw: JSONArray?): List<ChatReaction> {
    if (raw == null || raw.length() == 0) return emptyList()
    val out = ArrayList<ChatReaction>(raw.length())
    for (i in 0 until raw.length()) {
        val entry = raw.optJSONObject(i) ?: continue
        val name = entry.str("name").trim()
        val count = entry.int("count")
        if (name.isBlank() || count <= 0) continue
        out.add(ChatReaction(name = name, count = count, selected = entry.int("selected") == 1))
    }
    return out
}

internal fun readSignificantGroupNotices(raw: JSONArray?, groupId: String = ""): Map<String, String> {
    if (raw == null || raw.length() == 0) return emptyMap()
    val out = HashMap<String, String>()
    for (i in 0 until raw.length()) {
        val entry = raw.optJSONObject(i) ?: continue
        val entryGid = entry.str("gid").trim()
        if (groupId.isNotBlank() && entryGid.isNotBlank() && entryGid != groupId) continue
        val mid = normalizeWebImRefId(entry.opt("mid"))
        if (mid.isBlank()) continue
        val rawTitle = entry.str("title").trim()
        val title = GroupNoticeWrapperRegex.find(rawTitle)?.let { m ->
            m.groupValues[1].ifBlank { m.groupValues[2] }.ifBlank { m.groupValues[3] }
        } ?: rawTitle
        if (title in AllowedGroupNotices) out[mid] = title
    }
    return out
}

internal fun resolveNativeAirborneNotice(o: JSONObject): String =
    if (o.int("subtype") == 9 && o.int("group_chat_message_type") != 348) "空降通知" else ""

internal fun isChatBroadcastNotice(o: JSONObject): Boolean {
    val type = o.int("type", -1)
    val subType = o.int("sub_type", -1)
    if (type == 3 || type == 12 || subType == 102) return true
    val fromUser = o.optJSONObject("from_user") ?: o.optJSONObject("sender")
    val senderName = o.str("sender_screen_name")
        .ifBlank { fromUser?.str("screen_name").orEmpty() }
        .ifBlank { fromUser?.str("name").orEmpty() }
    if (senderName in ChatBroadcastSenders) return true
    val senderId = (o.str("from_uid").ifBlank { o.str("sender_id") }.ifBlank { fromUser?.str("id").orEmpty() }).toLongOrNull() ?: 0L
    return senderId <= 0L && (senderName.contains("系统") || senderName.contains("助手"))
}

private enum class ClassifiedChatKind { SystemNotice, JoinNotice, Recalled, Chat }

private fun classifyChatMessage(o: JSONObject, text: String, effectiveType: Int): ClassifiedChatKind {
    if (isChatBroadcastNotice(o)) return ClassifiedChatKind.SystemNotice
    if (effectiveType == 322) return ClassifiedChatKind.JoinNotice
    val subType = o.int("sub_type", -1)
    val trimmed = text.trim()
    if (effectiveType == 344 && (subType != 101 || RecallTombstoneRegex.matches(trimmed))) {
        return ClassifiedChatKind.Recalled
    }
    if (subType == 101) return ClassifiedChatKind.SystemNotice
    if (o.int("recall_status") == 1 || RecallTombstoneRegex.matches(trimmed)) {
        return ClassifiedChatKind.Recalled
    }
    return ClassifiedChatKind.Chat
}

data class ChatFileAttachment(
    val fid: String,
    val name: String = "",
    val sizeBytes: Long = 0L,
    val mimeType: String = "",
    val downloadUrl: String = "",
)

data class ChatQuoteSource(
    val id: String = "",
    val sender: String = "",
    val text: String = "",
    val createdAt: String = "",
    val mediaType: Int = 0,
    val imageUrl: String = "",
    val thumbUrl: String = "",
    val videoUrl: String = "",
    val videoFid: String = "",
    val videoCover: String = "",
    val collectionPid: String = "",
    val linkCards: List<ChatLinkCard> = emptyList(),
    val fileAttachment: ChatFileAttachment? = null,
) {
    val isImage: Boolean get() = (mediaType == 1 || mediaType == 15) && (imageUrl.isNotBlank() || thumbUrl.isNotBlank())
    val isVideo: Boolean get() = videoUrl.isNotBlank() || videoFid.isNotBlank()
    val isFile: Boolean get() = fileAttachment != null
}

data class ChatMessage(
    val id: String,
    val text: String,
    val senderId: String,
    val recipientId: String,
    val createdAt: String,
    val mediaType: Int = 0,
    val dmType: Int = 0,
    val imageUrl: String = "",
    val thumbUrl: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val pending: Boolean = false,
    val failed: Boolean = false,
    val quoteId: String = "",
    val quoteSender: String = "",
    val quoteText: String = "",
    val quoteSource: ChatQuoteSource? = null,
    val reactions: List<ChatReaction> = emptyList(),
    val isRecalled: Boolean = false,
    val isJoinNotice: Boolean = false,
    val isMentioned: Boolean = false,
    val groupNotice: String = "",
    val videoUrl: String = "",
    val videoFid: String = "",
    val videoCover: String = "",
    val collectionPid: String = "",
    val linkCards: List<ChatLinkCard> = emptyList(),
    val fileAttachment: ChatFileAttachment? = null,
) {
    val isImage: Boolean get() = (mediaType == 1 || mediaType == 15) && (imageUrl.isNotBlank() || thumbUrl.isNotBlank())
    val isVideo: Boolean get() = videoUrl.isNotBlank() || videoFid.isNotBlank()
    val isFile: Boolean get() = fileAttachment != null
    val isNotice: Boolean get() = dmType == 9 || isJoinNotice
    val isCenteredNotice: Boolean get() = isNotice || isRecalled

    companion object {
        private val ChatVideoExtRegex = Regex("""\.(?:mp4|m3u8|flv|mov|m4v|webm)(?:\?|$)""", RegexOption.IGNORE_CASE)
        private val ChatImageExtRegex = Regex("""\.(?:jpg|jpeg|png|gif|webp|bmp|heic|heif)(?:\?|$)""", RegexOption.IGNORE_CASE)
        private val ChatFileNameHintRegex = Regex("""^[^\r\n/\\]{1,120}\.[A-Za-z0-9]{1,8}$""")

        private fun parseOptionalJsonObject(raw: Any?): JSONObject? = when (raw) {
            is JSONObject -> raw
            is String -> raw.trim().takeIf { it.startsWith("{") }?.let { runCatching { JSONObject(it) }.getOrNull() }
            else -> null
        }

        private fun firstAttachmentFid(o: JSONObject): String {
            val fidsArr = o.optJSONArray("fids")
            if (fidsArr != null && fidsArr.length() > 0) {
                val id = fidsArr.opt(0)?.toString()?.trim().orEmpty()
                if (id.isNotBlank() && id != "0" && id != "null") return id
            }
            val attIdsArr = o.optJSONArray("att_ids")
            if (attIdsArr != null && attIdsArr.length() > 0) {
                val id = attIdsArr.opt(0)?.toString()?.trim().orEmpty()
                if (id.isNotBlank() && id != "0" && id != "null") return id
            }
            return ""
        }

        private fun buildQuoteSource(sourceObj: JSONObject): ChatQuoteSource {
            val srcUser = sourceObj.optJSONObject("from_user") ?: sourceObj.optJSONObject("sender")
            val sourceId = sequenceOf(
                sourceObj.opt("idstr"),
                sourceObj.opt("id"),
                sourceObj.opt("mid"),
            ).map(::normalizeWebImRefId).firstOrNull { it.isNotBlank() }.orEmpty()
            val sender = sourceObj.str("sender_screen_name")
                .ifBlank { srcUser?.str("screen_name").orEmpty() }
                .ifBlank { srcUser?.str("name").orEmpty() }
            val rawText = sourceObj.str("text").ifBlank { sourceObj.str("content") }
            val rawMediaType = sourceObj.int("media_type")
            val (videoUrl, videoFid, videoCover) = extractChatVideoInfo(sourceObj, rawMediaType)
            val hasVideo = videoUrl.isNotBlank() || videoFid.isNotBlank()
            val (picLarge, picThumb, _) = extractChatPictureInfos(sourceObj.optJSONArray("pic_infos"))
            val (collectionPid, linkCards) = extractChatUrlObjects(sourceObj.optJSONArray("url_objects"), rawText, skipVideoCards = hasVideo)
            val attachment = sourceObj.optJSONObject("attachment")
            val origImg = attachment?.optJSONObject("original_image")?.str("url").orEmpty()
            val attachArr = sourceObj.optJSONArray("attachinfo")
            val firstAttach = attachArr?.optJSONObject(0)
            val s3Url = firstAttach?.str("s3_url").orEmpty()
            val attFid = firstAttach?.str("fid").orEmpty().ifBlank {
                if (rawMediaType == 1 && !hasVideo) firstAttachmentFid(sourceObj) else ""
            }
            val imageUrl = when {
                picLarge.isNotBlank() && rawMediaType != 5 && rawMediaType != 10 -> picLarge
                origImg.isNotBlank() && !hasVideo -> origImg
                s3Url.isNotBlank() && (rawMediaType == 0 || rawMediaType == 1) && !hasVideo -> s3Url
                attFid.isNotBlank() && (rawMediaType == 0 || rawMediaType == 1) && !hasVideo ->
                    "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=$attFid"
                else -> ""
            }
            val rawThumb = attachment?.optJSONObject("thumbnail")?.str("url").orEmpty()
                .ifBlank { firstAttach?.str("thumbnail_720").orEmpty() }
                .ifBlank { firstAttach?.str("thumbnail_240").orEmpty() }
                .ifBlank { firstAttach?.str("thumbnail").orEmpty() }
            val thumbUrl = when {
                picThumb.isNotBlank() && rawMediaType != 5 && rawMediaType != 10 -> picThumb
                rawThumb.isNotBlank() && (rawMediaType == 0 || rawMediaType == 1) && !hasVideo -> rawThumb
                attFid.isNotBlank() && (rawMediaType == 0 || rawMediaType == 1) && !hasVideo ->
                    "https://upload.api.weibo.com/2/mss/msget_thumbnail?source=209678993&fid=$attFid&high=720&width=720"
                else -> imageUrl
            }
            val mediaType = when {
                hasVideo && (rawMediaType == 0 || rawMediaType == 5) -> 10
                rawMediaType == 0 && (imageUrl.isNotBlank() || thumbUrl.isNotBlank()) -> 1
                else -> rawMediaType
            }
            val hasImage = (mediaType == 1 || mediaType == 15) && (imageUrl.isNotBlank() || thumbUrl.isNotBlank())
            val fileAttachment = extractChatFileAttachment(sourceObj, rawMediaType, hasVideo, hasImage)
            val createdAt = sourceObj.str("created_at").ifBlank {
                sourceObj.optLong("time", 0L).takeIf { it > 0L }?.let { (it * 1000L).toString() }.orEmpty()
            }
            return ChatQuoteSource(
                id = sourceId,
                sender = sender,
                text = rawText,
                createdAt = createdAt,
                mediaType = mediaType,
                imageUrl = imageUrl,
                thumbUrl = thumbUrl,
                videoUrl = videoUrl,
                videoFid = videoFid,
                videoCover = videoCover,
                collectionPid = collectionPid,
                linkCards = linkCards,
                fileAttachment = fileAttachment,
            )
        }

        private fun normalizeVideoStreamUrl(raw: String): String {
            val candidate = raw.trim().let { if (it.startsWith("//")) "https:$it" else it }
            if (!candidate.startsWith("http://", true) && !candidate.startsWith("https://", true)) return ""
            val lower = candidate.lowercase()
            return if (lower.startsWith("http://") &&
                (lower.contains("weibocdn.com") || lower.contains("weibo.com") || lower.contains("sinaimg.cn") || lower.contains("sina.com.cn"))
            ) {
                "https://" + candidate.substring("http://".length)
            } else {
                candidate
            }
        }

        private fun firstHttpUrl(vararg raw: String): String =
            raw.asSequence().map(::normalizeVideoStreamUrl).firstOrNull { it.isNotBlank() }.orEmpty()

        private fun quoteSourceSnippet(source: ChatQuoteSource, sourceId: String): String {
            val plain = chatPlainText(source.text).trim()
            return when {
                source.isImage || source.collectionPid.isNotBlank() || source.mediaType == 1 || source.mediaType == 15 -> "[图片]"
                source.isVideo || source.mediaType == 4 || source.mediaType == 10 -> "[视频]"
                source.fileAttachment != null -> {
                    val fileName = source.fileAttachment.name.trim()
                    if (fileName.isNotBlank()) "[文件] $fileName" else "[文件]"
                }
                source.linkCards.isNotEmpty() && (plain.isBlank() || plain == source.linkCards[0].sourceText) -> {
                    val card = source.linkCards[0]
                    card.title.ifBlank { card.summary }.ifBlank { "[链接]" }
                }
                plain.isNotBlank() -> plain
                sourceId.isNotBlank() -> "原消息"
                else -> ""
            }
        }

        private fun extractQuoteFields(o: JSONObject): Triple<Triple<String, String, String>, ChatQuoteSource?, Boolean> {
            val groupInfo = parseOptionalJsonObject(o.opt("group_chat_xinfo"))
            val annotations = parseOptionalJsonObject(o.opt("annotations"))
            val extensions = parseOptionalJsonObject(o.opt("extensions"))
            val sourceObj = sequenceOf(
                o.opt("source_msg"),
                o.opt("reply_msg"),
                o.opt("quote_msg"),
                o.opt("source_message"),
                o.opt("reply_message"),
                extensions?.opt("source_msg"),
                annotations?.opt("source_msg"),
                groupInfo?.opt("source_msg"),
            ).mapNotNull(::parseOptionalJsonObject).firstOrNull()
            val sourceId = sequenceOf(
                groupInfo?.opt("source_mid"),
                groupInfo?.opt("reply_mid"),
                o.opt("source_mid"),
                o.opt("source_msg_id"),
                o.opt("reply_mid"),
                o.opt("reply_msg_id"),
                o.opt("quote_mid"),
                o.opt("quote_msg_id"),
                sourceObj?.opt("idstr"),
                sourceObj?.opt("id"),
                sourceObj?.opt("mid"),
                annotations?.opt("source_msg_id"),
                annotations?.opt("source_mid"),
                annotations?.opt("reply_msg_id"),
                extensions?.opt("source_msg_id"),
                extensions?.opt("source_mid"),
                extensions?.opt("reply_msg_id"),
            ).map(::normalizeWebImRefId).firstOrNull { it.isNotBlank() }.orEmpty()
            var sourceSender = ""
            var sourceText = ""
            var quoteSource: ChatQuoteSource? = null
            if (sourceObj != null) {
                quoteSource = buildQuoteSource(sourceObj)
                sourceSender = quoteSource.sender
                sourceText = quoteSourceSnippet(quoteSource, sourceId)
            }
            return Triple(Triple(sourceId, sourceSender, sourceText), quoteSource, true)
        }

        private fun extractChatVideoInfo(o: JSONObject, rawMediaType: Int): Triple<String, String, String> {
            var videoUrl = ""
            var videoFid = ""
            var videoCover = ""

            val urlObjects = o.optJSONArray("url_objects")
            if (urlObjects != null) {
                for (i in 0 until urlObjects.length()) {
                    val entry = urlObjects.optJSONObject(i) ?: continue
                    val outerObj = entry.optJSONObject("object")
                    val innerObj = outerObj?.optJSONObject("object") ?: outerObj
                    val objType = outerObj?.str("object_type").orEmpty()
                    val statusPageInfo = entry.optJSONObject("status")?.optJSONObject("page_info")
                    val stream = innerObj?.optJSONObject("stream") ?: outerObj?.optJSONObject("stream")
                    val urls = innerObj?.optJSONObject("urls")
                    val mediaInfo = innerObj?.optJSONObject("media_info") ?: statusPageInfo?.optJSONObject("media_info")
                    val isVideoEntry = objType.equals("video", ignoreCase = true) ||
                        stream != null ||
                        mediaInfo != null ||
                        statusPageInfo?.str("type").equals("video", ignoreCase = true)
                    if (!isVideoEntry) continue

                    if (videoUrl.isBlank()) {
                        videoUrl = firstHttpUrl(
                            stream?.str("mp4_1080p_mp4").orEmpty(),
                            stream?.str("mp4_720p_mp4").orEmpty(),
                            stream?.str("hd_url").orEmpty(),
                            stream?.str("mp4_hd_url").orEmpty(),
                            stream?.str("url").orEmpty(),
                            stream?.str("sd_url").orEmpty(),
                            stream?.str("ld_url").orEmpty(),
                            stream?.str("h5_url").orEmpty(),
                            urls?.str("mp4_1080p_mp4").orEmpty(),
                            urls?.str("mp4_720p_mp4").orEmpty(),
                            urls?.str("mp4_hd_mp4").orEmpty(),
                            urls?.str("mp4_hd_url").orEmpty(),
                            urls?.str("mp4_ld_mp4").orEmpty(),
                            urls?.str("mp4_sd_url").orEmpty(),
                            mediaInfo?.str("mp4_1080p_mp4").orEmpty(),
                            mediaInfo?.str("mp4_720p_mp4").orEmpty(),
                            mediaInfo?.str("stream_url_hd").orEmpty(),
                            mediaInfo?.str("stream_url").orEmpty(),
                            mediaInfo?.str("h5_url").orEmpty(),
                            innerObj?.str("url").orEmpty(),
                            innerObj?.str("target_url").orEmpty(),
                            entry.str("url_ori"),
                        )
                    }
                    if (videoFid.isBlank()) {
                        val candidateFid = sequenceOf(
                            innerObj?.str("oid").orEmpty(),
                            outerObj?.str("object_id").orEmpty(),
                            mediaInfo?.str("media_id").orEmpty(),
                            com.cobo.app.screen.extractWeiboVideoFid(videoUrl).orEmpty(),
                            com.cobo.app.screen.extractWeiboVideoFid(entry.str("url_ori")).orEmpty(),
                        ).firstOrNull { com.cobo.app.screen.extractWeiboVideoFid(it) != null }.orEmpty()
                        videoFid = candidateFid
                    }
                    if (videoCover.isBlank()) {
                        videoCover = firstHttpUrl(
                            stream?.str("cover_url").orEmpty(),
                            innerObj?.optJSONObject("image")?.str("url").orEmpty(),
                            innerObj?.optJSONObject("cover_image")?.str("url").orEmpty(),
                            outerObj?.optJSONObject("image")?.str("url").orEmpty(),
                            statusPageInfo?.optJSONObject("page_pic")?.str("url").orEmpty(),
                        )
                    }
                    if (videoUrl.isNotBlank() || videoFid.isNotBlank()) break
                }
            }

            val attachArr = o.optJSONArray("attachinfo")
            val firstAttach = attachArr?.optJSONObject(0)
            val bodyHint = o.str("text").ifBlank { o.str("content") }.trim()
            if (firstAttach != null && videoUrl.isBlank()) {
                val attachType = firstAttach.str("type").lowercase()
                val mimeType = firstAttach.str("mime_type").lowercase()
                val attachName = firstAttach.str("name").ifBlank { firstAttach.str("filename") }
                val s3Url = normalizeVideoStreamUrl(firstAttach.str("s3_url"))
                val attachFid = firstAttach.str("fid").trim()
                val looksLikeVideo = rawMediaType == 4 ||
                    rawMediaType == 10 ||
                    attachType.contains("video") ||
                    mimeType.startsWith("video/") ||
                    ChatVideoExtRegex.containsMatchIn(s3Url) ||
                    ChatVideoExtRegex.containsMatchIn(attachName) ||
                    (rawMediaType == 5 && ChatVideoExtRegex.containsMatchIn(bodyHint))
                if (looksLikeVideo) {
                    videoUrl = when {
                        s3Url.isNotBlank() -> s3Url
                        attachFid.isNotBlank() -> "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=$attachFid"
                        else -> ""
                    }
                    if (videoCover.isBlank()) {
                        videoCover = firstHttpUrl(
                            firstAttach.str("cover"),
                            firstAttach.str("thumbnail_240"),
                            firstAttach.str("thumbnail"),
                        )
                    }
                }
            }

            val isTypedVideo = rawMediaType == 4 ||
                rawMediaType == 10 ||
                (rawMediaType == 5 && ChatVideoExtRegex.containsMatchIn(bodyHint))
            if (videoUrl.isBlank() && isTypedVideo) {
                val fid = firstAttachmentFid(o)
                if (fid.isNotBlank()) {
                    videoUrl = "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=$fid"
                }
            }

            if (videoCover.isBlank()) {
                val annotations = parseOptionalJsonObject(o.opt("annotations"))
                val extensions = parseOptionalJsonObject(o.opt("extensions"))
                val posterFid = sequenceOf(
                    annotations?.opt("video_pic_fid"),
                    extensions?.opt("video_pic_fid"),
                    o.opt("video_pic_fid"),
                ).map(::normalizeWebImRefId).firstOrNull { it.isNotBlank() }.orEmpty()
                if (posterFid.isNotBlank()) {
                    videoCover = "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=$posterFid"
                }
            }

            if (videoUrl.isBlank()) {
                val attachment = o.optJSONObject("attachment")
                val attVideo = attachment?.optJSONObject("video") ?: attachment?.optJSONObject("original_video")
                val pageMedia = o.optJSONObject("page_info")?.optJSONObject("media_info")
                videoUrl = firstHttpUrl(
                    attVideo?.str("url").orEmpty(),
                    attachment?.str("stream_url").orEmpty(),
                    pageMedia?.str("stream_url_hd").orEmpty(),
                    pageMedia?.str("stream_url").orEmpty(),
                    pageMedia?.str("h5_url").orEmpty(),
                )
                if (videoCover.isBlank()) {
                    videoCover = firstHttpUrl(
                        attVideo?.str("cover_url").orEmpty(),
                        o.optJSONObject("page_info")?.optJSONObject("page_pic")?.str("url").orEmpty(),
                    )
                }
                if (videoFid.isBlank()) {
                    videoFid = com.cobo.app.screen.extractWeiboVideoFid(videoUrl).orEmpty()
                }
            }

            return Triple(videoUrl, videoFid, videoCover)
        }

        private fun extractChatFileAttachment(
            o: JSONObject,
            rawMediaType: Int,
            hasVideo: Boolean,
            hasImage: Boolean,
        ): ChatFileAttachment? {
            if (hasVideo || hasImage || rawMediaType == 1 || rawMediaType == 4 || rawMediaType == 10 || rawMediaType == 15) {
                return null
            }
            val attachArr = o.optJSONArray("attachinfo")
            val firstAttach = attachArr?.optJSONObject(0)
            val attachmentObj = o.optJSONObject("attachment")
            val fileObj = attachmentObj?.optJSONObject("file") ?: o.optJSONObject("file")
            val fid = sequenceOf(
                firstAttach?.str("fid"),
                fileObj?.str("fid"),
                attachmentObj?.str("fid"),
                firstAttachmentFid(o),
            ).map { it.orEmpty().trim() }.firstOrNull { it.isNotBlank() && it != "0" && it != "null" }.orEmpty()
            val s3Url = normalizeVideoStreamUrl(
                firstAttach?.str("s3_url").orEmpty()
                    .ifBlank { fileObj?.str("url").orEmpty() }
                    .ifBlank { fileObj?.str("download_url").orEmpty() },
            )
            if (fid.isBlank() && s3Url.isBlank()) return null

            val attachType = firstAttach?.str("type").orEmpty().lowercase()
            val mimeType = firstAttach?.str("mime_type").orEmpty()
                .ifBlank { firstAttach?.str("content_type").orEmpty() }
                .ifBlank { fileObj?.str("mime_type").orEmpty() }
                .ifBlank { fileObj?.str("content_type").orEmpty() }
                .trim()
            val bodyPlain = chatPlainText(o.str("text").ifBlank { o.str("content") }).trim()
            val rawName = firstAttach?.str("name").orEmpty()
                .ifBlank { firstAttach?.str("filename").orEmpty() }
                .ifBlank { firstAttach?.str("file_name").orEmpty() }
                .ifBlank { fileObj?.str("filename").orEmpty() }
                .ifBlank { fileObj?.str("file_name").orEmpty() }
                .ifBlank { fileObj?.str("name").orEmpty() }
                .ifBlank { attachmentObj?.str("filename").orEmpty() }
                .ifBlank { attachmentObj?.str("name").orEmpty() }
                .ifBlank {
                    if (rawMediaType == 5 && ChatFileNameHintRegex.matches(bodyPlain)) bodyPlain else ""
                }
                .trim()
            val ext = firstAttach?.str("extension").orEmpty()
                .ifBlank { firstAttach?.str("ext").orEmpty() }
                .ifBlank { fileObj?.str("extension").orEmpty() }
                .ifBlank { fileObj?.str("ext").orEmpty() }
                .trim()
                .trimStart('.')
            val name = if (rawName.isNotBlank() && ext.isNotBlank() && !rawName.contains('.')) {
                "$rawName.$ext"
            } else {
                rawName
            }
            val looksLikeFile = rawMediaType == 5 ||
                attachType.contains("file") ||
                attachType.contains("doc") ||
                attachType.contains("archive") ||
                (mimeType.isNotBlank() && !mimeType.startsWith("image/", true) && !mimeType.startsWith("video/", true)) ||
                (name.isNotBlank() && !ChatVideoExtRegex.containsMatchIn(name) && !ChatImageExtRegex.containsMatchIn(name))
            if (!looksLikeFile) return null
            if (ChatVideoExtRegex.containsMatchIn(name) || ChatVideoExtRegex.containsMatchIn(s3Url)) return null
            val sizeBytes = sequenceOf(
                firstAttach?.optLong("filesize", -1L),
                firstAttach?.optLong("file_size", -1L),
                firstAttach?.optLong("size", -1L),
                firstAttach?.optLong("length", -1L),
                fileObj?.optLong("filesize", -1L),
                fileObj?.optLong("file_size", -1L),
                fileObj?.optLong("size", -1L),
                attachmentObj?.optLong("filesize", -1L),
                attachmentObj?.optLong("size", -1L),
            ).firstOrNull { it != null && it > 0L } ?: 0L
            val downloadUrl = s3Url.ifBlank {
                "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=$fid"
            }
            val effectiveMime = mimeType.ifBlank { guessChatFileMimeType(name) }
            return ChatFileAttachment(
                fid = fid,
                name = name,
                sizeBytes = sizeBytes,
                mimeType = effectiveMime,
                downloadUrl = downloadUrl,
            )
        }

        fun from(o: JSONObject?): ChatMessage? {
            if (o == null) return null
            val id = o.str("id").ifBlank { o.str("mid") }
            if (id.isBlank()) return null
            val attachment = o.optJSONObject("attachment")
            val original = attachment?.optJSONObject("original_image")
            // 群聊消息的发送者有时不出 sender_id，只给一个 from_user 对象。
            val fromUser = o.optJSONObject("from_user")
            val text = o.str("text").ifBlank { o.str("content") }
            val effectiveType = o.int("type", o.int("group_chat_message_type", -1))
            val kind = classifyChatMessage(o, chatPlainText(text), effectiveType)
            val (quoteTriple, quoteSource) = if (kind == ClassifiedChatKind.Recalled) {
                Triple("", "", "") to null
            } else {
                val extracted = extractQuoteFields(o)
                extracted.first to extracted.second
            }
            val (quoteId, quoteSender, quoteText) = quoteTriple
            val reactions = parseChatReactions(o.optJSONObject("attitude_info")?.optJSONArray("attitudes"))
            val isMentioned = parseOptionalJsonObject(o.opt("group_chat_xinfo"))?.int("at") == 1
            val rawMediaType = o.int("media_type")
            val (videoUrl, videoFid, videoCover) = extractChatVideoInfo(o, rawMediaType)
            val hasVideo = videoUrl.isNotBlank() || videoFid.isNotBlank()
            val (picLarge, picThumb, _) = extractChatPictureInfos(o.optJSONArray("pic_infos"))
            val (collectionPid, linkCards) = extractChatUrlObjects(o.optJSONArray("url_objects"), text, skipVideoCards = hasVideo)
            val resolvedImage = original?.str("url").orEmpty().ifBlank { picLarge }
            val resolvedThumb = attachment?.optJSONObject("thumbnail")?.str("url").orEmpty().ifBlank { picThumb }.ifBlank { resolvedImage }
            val resolvedMediaType = rawMediaType.let {
                when {
                    (it == 0 || it == 5) && hasVideo -> 10
                    it == 0 && resolvedImage.isNotBlank() -> 1
                    else -> it
                }
            }
            val hasImage = (resolvedMediaType == 1 || resolvedMediaType == 15) &&
                (resolvedImage.isNotBlank() || resolvedThumb.isNotBlank())
            val fileAttachment = extractChatFileAttachment(o, rawMediaType, hasVideo, hasImage)
            return ChatMessage(
                id = id,
                text = text,
                senderId = o.str("sender_id").ifBlank { fromUser?.str("id").orEmpty() },
                recipientId = o.str("recipient_id"),
                createdAt = o.str("created_at"),
                mediaType = resolvedMediaType,
                dmType = if (kind == ClassifiedChatKind.SystemNotice) 9 else o.int("dm_type"),
                imageUrl = resolvedImage,
                thumbUrl = resolvedThumb,
                width = original?.int("width") ?: 0,
                height = original?.int("height") ?: 0,
                quoteId = quoteId,
                quoteSender = quoteSender,
                quoteText = quoteText,
                quoteSource = quoteSource,
                reactions = reactions,
                isRecalled = kind == ClassifiedChatKind.Recalled,
                isJoinNotice = kind == ClassifiedChatKind.JoinNotice,
                isMentioned = isMentioned,
                groupNotice = resolveNativeAirborneNotice(o),
                videoUrl = videoUrl,
                videoFid = videoFid,
                videoCover = videoCover,
                collectionPid = collectionPid,
                linkCards = linkCards,
                fileAttachment = fileAttachment,
            )
        }

        /** 解析开放/客户端接口（`api.weibo.cn/2/direct_messages/...`）及 WebIM 接口的单条消息。 */
        fun fromClient(o: JSONObject?, gsid: String = "", noticeOverride: String = ""): ChatMessage? {
            if (o == null) return null
            val id = o.str("idstr").ifBlank { o.str("mid") }.ifBlank { o.str("id") }
            if (id.isBlank()) return null
            val sender = o.optJSONObject("sender") ?: o.optJSONObject("from_user")
            val recipient = o.optJSONObject("recipient")
            val senderId = o.str("sender_id")
                .ifBlank { o.str("from_uid") }
                .ifBlank { sender?.str("idstr").orEmpty() }
                .ifBlank { sender?.str("id").orEmpty() }
            val recipientId = o.str("recipient_id")
                .ifBlank { o.str("gid") }
                .ifBlank { recipient?.str("idstr").orEmpty() }
                .ifBlank { recipient?.str("id").orEmpty() }
            val attachArr = o.optJSONArray("attachinfo")
            val firstAttach = attachArr?.optJSONObject(0)
            val rawMediaType = o.int("media_type")
            val rawText = o.str("text").ifBlank { o.str("content") }
            val (videoUrl, videoFid, videoCover) = extractChatVideoInfo(o, rawMediaType)
            val hasVideo = videoUrl.isNotBlank() || videoFid.isNotBlank()
            val fid = firstAttach?.str("fid").orEmpty().ifBlank {
                if (rawMediaType == 1 && !hasVideo) firstAttachmentFid(o) else ""
            }
            val s3Url = firstAttach?.str("s3_url").orEmpty()
            val rawThumb = firstAttach?.str("thumbnail_720").orEmpty()
                .ifBlank { firstAttach?.str("thumbnail_600").orEmpty() }
                .ifBlank { firstAttach?.str("thumbnail_480").orEmpty() }
                .ifBlank { firstAttach?.str("bmiddle_pic").orEmpty() }
                .ifBlank { firstAttach?.str("thumbnail_240").orEmpty() }
                .ifBlank { firstAttach?.str("thumbnail").orEmpty() }
            val (picLarge, picThumb, _) = extractChatPictureInfos(o.optJSONArray("pic_infos"))
            val (collectionPid, linkCards) = extractChatUrlObjects(o.optJSONArray("url_objects"), rawText, skipVideoCards = hasVideo)
            val imageUrl = when {
                picLarge.isNotBlank() && rawMediaType != 5 && rawMediaType != 10 -> picLarge
                s3Url.isNotBlank() && (rawMediaType == 0 || rawMediaType == 1) && !hasVideo -> s3Url
                fid.isNotBlank() && (rawMediaType == 0 || rawMediaType == 1) && !hasVideo ->
                    "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=$fid"
                else -> ""
            }
            val thumbUrl = when {
                picThumb.isNotBlank() && rawMediaType != 5 && rawMediaType != 10 -> picThumb
                rawThumb.isNotBlank() && (rawMediaType == 0 || rawMediaType == 1) && !hasVideo -> rawThumb
                fid.isNotBlank() && (rawMediaType == 0 || rawMediaType == 1) && !hasVideo ->
                    "https://upload.api.weibo.com/2/mss/msget_thumbnail?source=209678993&fid=$fid&high=720&width=720"
                else -> imageUrl
            }
            val mediaType = rawMediaType.let {
                when {
                    (it == 0 || it == 5) && hasVideo -> 10
                    it == 0 && (imageUrl.isNotBlank() || thumbUrl.isNotBlank()) -> 1
                    else -> it
                }
            }
            val effectiveType = o.int("type", o.int("group_chat_message_type", -1))
            val kind = classifyChatMessage(o, chatPlainText(rawText), effectiveType)
            val (quoteTriple, quoteSource) = if (kind == ClassifiedChatKind.Recalled) {
                Triple("", "", "") to null
            } else {
                val extracted = extractQuoteFields(o)
                extracted.first to extracted.second
            }
            val (quoteId, quoteSender, quoteText) = quoteTriple
            val reactions = parseChatReactions(o.optJSONObject("attitude_info")?.optJSONArray("attitudes"))
            val isMentioned = parseOptionalJsonObject(o.opt("group_chat_xinfo"))?.int("at") == 1
            val createdAt = o.str("created_at").ifBlank {
                o.optLong("time", 0L).takeIf { it > 0L }?.let { (it * 1000L).toString() }.orEmpty()
            }
            val hasImage = (mediaType == 1 || mediaType == 15) &&
                (imageUrl.isNotBlank() || thumbUrl.isNotBlank())
            val fileAttachment = extractChatFileAttachment(o, rawMediaType, hasVideo, hasImage)
            return ChatMessage(
                id = id,
                text = rawText,
                senderId = senderId,
                recipientId = recipientId,
                createdAt = createdAt,
                mediaType = mediaType,
                dmType = if (kind == ClassifiedChatKind.SystemNotice) 9 else o.int("dm_type"),
                imageUrl = imageUrl,
                thumbUrl = thumbUrl,
                quoteId = quoteId,
                quoteSender = quoteSender,
                quoteText = quoteText,
                quoteSource = quoteSource,
                reactions = reactions,
                isRecalled = kind == ClassifiedChatKind.Recalled,
                isJoinNotice = kind == ClassifiedChatKind.JoinNotice,
                isMentioned = isMentioned,
                groupNotice = noticeOverride.ifBlank { resolveNativeAirborneNotice(o) },
                videoUrl = videoUrl,
                videoFid = videoFid,
                videoCover = videoCover,
                collectionPid = collectionPid,
                linkCards = linkCards,
                fileAttachment = fileAttachment,
            )
        }
    }
}

/** 一次 `api/chat/list` 或 WebIM 历史接口的结果。列表本身是最新在前，界面按 reverseLayout 铺。 */
data class ChatPage(
    val messages: List<ChatMessage>,
    val users: Map<String, User>,
    val title: String,
    val total: Int,
    val lastReadMid: String = "",
    val hasMore: Boolean = true,
)

/**
 * 聊天记录响应 → [ChatPage]。
 *
 * 私信接口返回最新在前，群聊接口（`api/groupchat/list`）返回旧→新，这里统一翻成最新在前，
 * 界面只认一种顺序。
 */
internal fun parseChatPage(data: JSONObject, isGroup: Boolean): ChatPage {
    val messages = ArrayList<ChatMessage>()
    val arr = data.optJSONArray("msgs")
    if (arr != null) {
        for (i in 0 until arr.length()) {
            ChatMessage.from(arr.optJSONObject(i))?.let { messages.add(it) }
        }
    }
    if (isGroup) messages.reverse()
    val users = LinkedHashMap<String, User>()
    data.optJSONObject("users")?.let { o ->
        o.keys().forEach { key -> User.from(o.optJSONObject(key))?.let { users[key] = it } }
    }
    return ChatPage(
        messages = messages,
        users = users,
        title = data.str("title"),
        total = data.int("total_number"),
    )
}

/** 微博「关注分组」：gid 是分组 id，title 是分组名。分组属于账号，换账号就是另一套。 */
data class FollowGroup(val gid: String, val title: String)

/** 主页「添加到关注分组」里的一行：分组本身 + 当前用户是否已经在里面。 */
data class ProfileGroup(
    val gid: String,
    val name: String,
    val memberCount: Int = 0,
    val joined: Boolean = false,
)

/**
 * `getGroupList` 和 `allGroups` 一起给出来的结果：
 * [groups] 是能勾选的自建分组，[assigned] 是他当前已在的分组，提交时原样当 `origin_list_ids`。
 */
data class ProfileGroupSelection(
    val groups: List<ProfileGroup>,
    val assigned: List<String>,
)

/** 主页「基本资料」从网页版 `ajax/profile/detail` 里抽出来的几项，缺什么就留空。 */
data class ProfileDetail(
    val gender: String = "",
    val birthday: String = "",
    val location: String = "",
    val ipLocation: String = "",
    val createdAt: String = "",
    val education: String = "",
    val company: String = "",
    val credit: String = "",
    val labels: List<String> = emptyList(),
    val description: String = "",
)

/** 博主个人主页关联的微博群（真爱粉群 / 粉丝群 / 交流群）。 */
data class FanGroup(
    val id: String,
    val name: String,
    val avatar: String = "",
    val summary: String = "",
    val memberCount: Int = 0,
    val maxMember: Int = 0,
    val ownerUid: String = "",
    val validateType: Int = 0,
    val validateQuestion: String = "",
    val superGroupType: Int = 0,
    val groupType: Int = 0,
    val joined: Boolean = false,
    val payScheme: String = "",
    val groupUrl: String = "",
    val affiliationUids: Set<String> = emptySet(),
) {
    val isTrueLoveGroup: Boolean
        get() = name.contains("真爱") || name.contains("铁粉") || superGroupType == 1

    val needsApproval: Boolean
        get() = validateType != 0

    val isFull: Boolean
        get() = maxMember > 0 && memberCount >= maxMember
}

sealed interface JoinGroupOutcome {
    data class Joined(val gid: String) : JoinGroupOutcome
    data class Applied(val message: String) : JoinGroupOutcome
}

private val FanGroupContainerRegex = Regex("""230491(\d{10,22})""")
private val FanGroupQueryIdRegex = Regex("""(?:[?&]|%3[fF]|%26)(?:gid|group_id|groupid)(?:=|%3[dD])(\d{10,22})""", RegexOption.IGNORE_CASE)
private val FanGroupPlainIdRegex = Regex("""(?:[?&]|%3[fF]|%26)id(?:=|%3[dD])(\d{12,22})""", RegexOption.IGNORE_CASE)
private val FanGroupNameHintRegex = Regex("""粉丝群|真爱粉|铁粉群|交流群|群聊|后援会|粉丝俱乐部""")

internal fun extractGroupIdFromScheme(raw: String): String {
    if (raw.isBlank()) return ""
    FanGroupContainerRegex.find(raw)?.groupValues?.getOrNull(1)?.let { return it }
    FanGroupQueryIdRegex.find(raw)?.groupValues?.getOrNull(1)?.let { return it }
    val lower = raw.lowercase()
    if (lower.contains("groupchat") ||
        lower.contains("userchat") ||
        lower.contains("groupinfo") ||
        lower.contains("group/info") ||
        lower.contains("group_info") ||
        lower.contains("/group/join")
    ) {
        FanGroupPlainIdRegex.find(raw)?.groupValues?.getOrNull(1)?.let { return it }
    }
    return ""
}

private val ContentDispositionStarRegex = Regex("""filename\*\s*=\s*(?:UTF-8''|utf-8'')([^;\r\n]+)""", RegexOption.IGNORE_CASE)
private val ContentDispositionPlainRegex = Regex("""filename\s*=\s*(?:"([^"\r\n]+)"|([^;\r\n]+))""", RegexOption.IGNORE_CASE)
private val InvalidFileNameCharsRegex = Regex("""[\\/:*?"<>|\u0000-\u001F]""")

internal fun parseChatFileMetaJson(raw: String, fallbackFid: String): ChatFileAttachment? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null
    val jsonText = if (trimmed.startsWith("{")) {
        trimmed
    } else {
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) trimmed.substring(start, end + 1) else return null
    }
    val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return null
    val target = sequenceOf(
        root.optJSONObject("data"),
        root.optJSONObject("file"),
        root.optJSONObject("meta"),
        root.optJSONObject("info"),
        root,
    ).firstOrNull { obj ->
        obj != null && (
            obj.str("filename").isNotBlank() ||
                obj.str("file_name").isNotBlank() ||
                obj.str("name").isNotBlank() ||
                obj.str("title").isNotBlank() ||
                obj.optLong("filesize", -1L) > 0L ||
                obj.optLong("file_size", -1L) > 0L ||
                obj.optLong("size", -1L) > 0L ||
                obj.optLong("length", -1L) > 0L
            )
    } ?: return null
    val rawName = target.str("filename")
        .ifBlank { target.str("file_name") }
        .ifBlank { target.str("name") }
        .ifBlank { target.str("title") }
        .trim()
    val ext = target.str("extension").ifBlank { target.str("ext") }.trim().trimStart('.')
    val name = if (rawName.isNotBlank() && ext.isNotBlank() && !rawName.contains('.')) {
        "$rawName.$ext"
    } else {
        rawName
    }
    val sizeBytes = sequenceOf(
        target.optLong("filesize", -1L),
        target.optLong("file_size", -1L),
        target.optLong("size", -1L),
        target.optLong("length", -1L),
    ).firstOrNull { it > 0L } ?: 0L
    val mimeType = target.str("mime_type")
        .ifBlank { target.str("content_type") }
        .trim()
        .ifBlank { guessChatFileMimeType(name) }
    val fid = fallbackFid.trim().ifBlank { target.str("fid").trim() }
    if (name.isBlank() && sizeBytes <= 0L) return null
    return ChatFileAttachment(
        fid = fid,
        name = name,
        sizeBytes = sizeBytes,
        mimeType = mimeType,
        downloadUrl = if (fid.isNotBlank()) "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=$fid" else "",
    )
}

internal fun extractContentDispositionFileName(header: String?): String? {
    val raw = header?.trim().orEmpty()
    if (raw.isEmpty()) return null
    ContentDispositionStarRegex.find(raw)?.groupValues?.getOrNull(1)?.trim()?.let { encoded ->
        val decoded = runCatching { com.cobo.app.platform.urlDecode(encoded) }.getOrDefault(encoded).trim()
        if (decoded.isNotBlank()) return decoded
    }
    val plainMatch = ContentDispositionPlainRegex.find(raw) ?: return null
    return plainMatch.groupValues[1].ifBlank { plainMatch.groupValues[2] }.trim().takeIf { it.isNotBlank() }
}

internal fun guessChatFileMimeType(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase()) {
    "pdf" -> "application/pdf"
    "txt", "log", "md" -> "text/plain"
    "csv" -> "text/csv"
    "json" -> "application/json"
    "doc" -> "application/msword"
    "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    "xls" -> "application/vnd.ms-excel"
    "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    "ppt" -> "application/vnd.ms-powerpoint"
    "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    "zip" -> "application/zip"
    "rar" -> "application/vnd.rar"
    "7z" -> "application/x-7z-compressed"
    "apk" -> "application/vnd.android.package-archive"
    "mp3" -> "audio/mpeg"
    "m4a" -> "audio/mp4"
    "wav" -> "audio/wav"
    "ogg" -> "audio/ogg"
    "flac" -> "audio/flac"
    "jpg", "jpeg" -> "image/jpeg"
    "png" -> "image/png"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    else -> "application/octet-stream"
}

internal fun sanitizeChatFileName(raw: String, fallbackFid: String, mimeType: String = ""): String {
    val cleaned = InvalidFileNameCharsRegex.replace(raw.trim(), "_").trim('.', ' ')
    if (cleaned.isNotBlank() && cleaned != "群文件") return cleaned.take(120)
    val ext = when (mimeType.substringBefore(';').trim().lowercase()) {
        "application/pdf" -> ".pdf"
        "text/plain" -> ".txt"
        "application/zip" -> ".zip"
        "application/vnd.android.package-archive" -> ".apk"
        "audio/mpeg" -> ".mp3"
        "image/jpeg" -> ".jpg"
        "image/png" -> ".png"
        else -> ""
    }
    val suffix = fallbackFid.trim().takeLast(8).ifBlank { "file" }
    return "weibo_file_$suffix$ext"
}

internal fun formatChatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> {
            val kb10 = (bytes * 10L) / 1024L
            if (kb10 % 10L == 0L) "${kb10 / 10L} KB" else "${kb10 / 10L}.${kb10 % 10L} KB"
        }
        bytes < 1024L * 1024L * 1024L -> {
            val mb10 = (bytes * 10L) / (1024L * 1024L)
            if (mb10 % 10L == 0L) "${mb10 / 10L} MB" else "${mb10 / 10L}.${mb10 % 10L} MB"
        }
        else -> {
            val gb100 = (bytes * 100L) / (1024L * 1024L * 1024L)
            "${gb100 / 100L}.${((gb100 % 100L).toString()).padStart(2, '0')} GB"
        }
    }
}

internal fun parseFanGroupObject(
    o: JSONObject?,
    joinedFallback: Boolean = false,
    ownerFallback: String = "",
    requireGroupSignal: Boolean = false,
): FanGroup? {
    if (o == null) return null
    val buttonScheme = o.optJSONArray("buttons")
        ?.optJSONObject(0)
        ?.let { btn ->
            btn.optJSONObject("params")?.str("scheme").orEmpty()
                .ifBlank { btn.str("scheme") }
        }
        .orEmpty()
    val scheme = o.str("group_url")
        .ifBlank { o.str("scheme") }
        .ifBlank { o.str("url") }
        .ifBlank { buttonScheme }
    val rawId = o.str("idstr")
        .ifBlank { o.str("gid") }
        .ifBlank { o.str("group_id") }
        .ifBlank { o.str("groupid") }
        .ifBlank {
            val idStr = o.str("id")
            if (idStr.all { it.isDigit() } && idStr.length >= 10) idStr else ""
        }
        .ifBlank { extractGroupIdFromScheme(scheme) }
        .ifBlank { extractGroupIdFromScheme(o.str("containerid")) }
        .ifBlank { extractGroupIdFromScheme(o.str("page_id")) }
        .ifBlank { extractGroupIdFromScheme(o.str("object_id")) }
    val id = rawId.trim().takeIf { it.length >= 10 && it.all(Char::isDigit) } ?: return null
    val name = o.str("name")
        .ifBlank { o.str("system_name") }
        .ifBlank { o.str("title_sub") }
        .ifBlank { o.str("title") }
        .ifBlank { o.str("desc") }
        .trim()
    val hasStrongSignal = scheme.contains("230491") ||
        scheme.contains("groupchat", ignoreCase = true) ||
        scheme.contains("userchat", ignoreCase = true) ||
        o.has("group_type") ||
        o.has("super_group_type") ||
        o.has("validate_type") ||
        o.has("max_member") ||
        o.has("member_count") ||
        o.has("members_count") ||
        FanGroupNameHintRegex.containsMatchIn(name)
    if (requireGroupSignal && !hasStrongSignal) return null
    val avatar = normalizeSinaPictureUrl(
        o.str("round_avatar")
            .ifBlank { o.str("avatar") }
            .ifBlank { o.str("avatar_large") }
            .ifBlank { o.str("avatar_s") }
            .ifBlank { o.str("pic") }
            .ifBlank { o.str("icon") },
    )
    val summary = o.str("summary")
        .ifBlank { o.str("desc1") }
        .ifBlank { o.str("desc2") }
        .ifBlank { o.str("desc") }
        .trim()
    val memberCount = o.int("member_count", o.int("members_count", 0))
    val maxMember = o.int("max_member", 0)
    val ownerUid = o.str("owner")
        .ifBlank { o.str("owner_id") }
        .ifBlank { o.optJSONObject("owner_info")?.str("id").orEmpty() }
        .ifBlank { ownerFallback }
    val affi = buildSet {
        val arr = o.optJSONArray("affiliation")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val entry = arr.opt(i)
                when (entry) {
                    is JSONObject -> entry.str("id").ifBlank { entry.str("uid") }.takeIf(String::isNotBlank)?.let(::add)
                    null -> Unit
                    else -> entry.toString().trim().takeIf { it.isNotBlank() && it != "0" }?.let(::add)
                }
            }
        }
    }
    val joined = joinedFallback ||
        o.bool("is_member", false) ||
        o.bool("joined", false) ||
        o.int("is_join", 0) == 1
    val settingsObj = o.optJSONObject("settings")
    val resolvedValidateType = when {
        o.int("validate_type", 0) != 0 -> o.int("validate_type", 0)
        o.int("join_type", 0) != 0 -> o.int("join_type", 0)
        o.int("verify_type", 0) != 0 -> o.int("verify_type", 0)
        o.int("audit_type", 0) != 0 -> o.int("audit_type", 0)
        settingsObj != null && settingsObj.int("validate_type", 0) != 0 -> settingsObj.int("validate_type", 0)
        o.bool("need_validate", false) || o.int("need_validate", 0) != 0 -> 1
        o.bool("is_validate", false) || o.int("is_validate", 0) != 0 -> 1
        o.bool("is_audit", false) || o.int("is_audit", 0) != 0 -> 1
        o.bool("need_audit", false) || o.int("need_audit", 0) != 0 -> 1
        else -> 0
    }
    val validateQuestion = o.str("validate_question")
        .ifBlank { o.str("verify_question") }
        .ifBlank { o.str("question") }
        .ifBlank { settingsObj?.str("validate_question").orEmpty() }
        .trim()
    return FanGroup(
        id = id,
        name = name.ifBlank { "微博群聊" },
        avatar = avatar,
        summary = summary,
        memberCount = memberCount.coerceAtLeast(0),
        maxMember = maxMember.coerceAtLeast(0),
        ownerUid = ownerUid,
        validateType = resolvedValidateType,
        validateQuestion = validateQuestion,
        superGroupType = o.int("super_group_type", 0),
        groupType = o.int("group_type", 0),
        joined = joined,
        payScheme = o.str("pay_scheme"),
        groupUrl = scheme,
        affiliationUids = affi,
    )
}

internal fun joinGroupResponseLooksPending(root: JSONObject): Boolean {
    val hint = root.str("msg")
        .ifBlank { root.str("message") }
        .ifBlank { root.str("tip") }
        .ifBlank { root.str("tips") }
        .ifBlank { root.str("desc") }
        .trim()
    if (hint.contains("审核") ||
        hint.contains("申请") ||
        hint.contains("等待") ||
        hint.contains("批准") ||
        hint.contains("审批") ||
        hint.contains("验证")
    ) {
        return true
    }
    if (root.int("apply_status", 0) > 0) return true
    if (root.int("need_audit", 0) != 0 || root.bool("need_audit", false)) return true
    if (root.int("need_apply", 0) != 0 || root.bool("need_apply", false)) return true
    if (root.int("validate_type", 0) != 0) return true
    if (root.has("is_member") && root.int("is_member", -1) == 0 && !root.bool("is_member", false)) return true
    return false
}

internal fun resolveJoinGroupOutcome(
    root: JSONObject,
    gid: String,
    needsApply: Boolean,
    cleanMsg: String,
    confirmedMember: Boolean?,
): JoinGroupOutcome {
    val hint = root.str("msg")
        .ifBlank { root.str("message") }
        .ifBlank { root.str("tip") }
        .ifBlank { root.str("tips") }
        .ifBlank { root.str("desc") }
        .trim()
    val explicitMember = root.bool("is_member", false) || root.int("is_member", 0) == 1
    val responsePending = joinGroupResponseLooksPending(root)
    val isJoined = !responsePending && (confirmedMember == true || (confirmedMember == null && explicitMember))
    return if (isJoined) {
        JoinGroupOutcome.Joined(gid)
    } else {
        val defaultMsg = when {
            needsApply || cleanMsg.isNotBlank() || responsePending || confirmedMember == false ->
                "入群申请已提交，请等待群主或管理员审核"
            else ->
                "已提交入群请求，如未自动入群请等待管理员审核"
        }
        JoinGroupOutcome.Applied(hint.ifBlank { defaultMsg })
    }
}

/** 从个人主页接口响应（容器卡片/按钮/群列表数组及深层嵌套模块）里抽取微博群入口并按群 ID 去重。 */
internal fun extractFanGroupsFromProfilePayload(
    root: JSONObject?,
    ownerUid: String = "",
): List<FanGroup> {
    if (root == null) return emptyList()
    val found = LinkedHashMap<String, FanGroup>()

    fun record(group: FanGroup?) {
        group ?: return
        val existing = found[group.id]
        found[group.id] = if (existing == null) {
            group
        } else {
            existing.copy(
                name = if (existing.name == "微博群聊" && group.name != "微博群聊") group.name else existing.name,
                avatar = existing.avatar.ifBlank { group.avatar },
                summary = existing.summary.ifBlank { group.summary },
                memberCount = maxOf(existing.memberCount, group.memberCount),
                maxMember = maxOf(existing.maxMember, group.maxMember),
                ownerUid = existing.ownerUid.ifBlank { group.ownerUid },
                validateType = if (existing.validateType != 0) existing.validateType else group.validateType,
                validateQuestion = existing.validateQuestion.ifBlank { group.validateQuestion },
                superGroupType = maxOf(existing.superGroupType, group.superGroupType),
                groupType = maxOf(existing.groupType, group.groupType),
                joined = existing.joined || group.joined,
                payScheme = existing.payScheme.ifBlank { group.payScheme },
                groupUrl = existing.groupUrl.ifBlank { group.groupUrl },
                affiliationUids = existing.affiliationUids + group.affiliationUids,
            )
        }
    }

    val explicitListKeys = setOf(
        "join_groups", "fans_group", "fans_groups", "fansgroup", "fansgroups",
        "group_list", "groups", "chat_groups", "affiliated_groups", "affi_groups",
        "group_infos", "list",
    )
    val nestedArrayKeys = listOf(
        "join_groups", "fans_group", "fans_groups", "fansgroup", "fansgroups",
        "group_list", "groups", "chat_groups", "affiliated_groups", "affi_groups",
        "group_infos", "cards", "card_group", "items", "modules", "buttons", "sub_buttons", "tabs",
        "card_list", "toolbar_menus", "elements",
    )
    val nestedObjectKeys = listOf(
        "data", "userInfo", "header", "user", "profile", "detail", "info",
        "group", "chat_group", "fans_club", "fansgroup", "fans_group",
        "params", "card_info", "tabsInfo", "element",
    )

    fun walkObject(obj: JSONObject?, explicitGroupItem: Boolean, depth: Int) {
        if (obj == null || depth > 8) return
        record(
            parseFanGroupObject(
                o = obj,
                ownerFallback = ownerUid,
                requireGroupSignal = !explicitGroupItem,
            ),
        )
        for (key in nestedArrayKeys) {
            val arr = obj.optJSONArray(key) ?: continue
            val isExplicit = key in explicitListKeys
            for (i in 0 until arr.length()) {
                walkObject(arr.optJSONObject(i), explicitGroupItem = isExplicit, depth = depth + 1)
            }
        }
        val listArr = obj.optJSONArray("list")
        if (listArr != null && (obj.has("group_count") || obj.has("is_owner") || obj.has("request") || obj.has("fansgroup"))) {
            for (i in 0 until listArr.length()) {
                walkObject(listArr.optJSONObject(i), explicitGroupItem = true, depth = depth + 1)
            }
        }
        for (key in nestedObjectKeys) {
            val child = obj.optJSONObject(key) ?: continue
            val childExplicit = key == "chat_group"
            walkObject(child, explicitGroupItem = childExplicit, depth = depth + 1)
        }
    }

    walkObject(root, explicitGroupItem = false, depth = 0)
    return found.values.toList()
}

private val ContainerIdQueryRegex = Regex("""containerid=([^&#\s]+)""", RegexOption.IGNORE_CASE)
private val FanGroupListTitleRegex = Regex("""粉丝群|群聊|TA的群|他的群|她的群|加群|真爱粉|粉丝团""")

/** 从个人主页载荷中寻找指向「粉丝群列表」的子容器 ID（排除单个 `230491` 群聊页）。 */
internal fun extractFanGroupListContainerIds(root: JSONObject?): List<String> {
    if (root == null) return emptyList()
    val out = LinkedHashSet<String>()

    fun considerCandidate(rawCid: String, label: String) {
        if (!FanGroupListTitleRegex.containsMatchIn(label)) return
        val decoded = runCatching { com.cobo.app.platform.urlDecode(rawCid) }.getOrDefault(rawCid).trim()
        if (decoded.isBlank() || decoded.startsWith("230491")) return
        if (decoded.contains("100808") || decoded.startsWith("107603")) return
        if (decoded.length < 6) return
        out.add(decoded)
    }

    fun inspect(obj: JSONObject?, depth: Int) {
        if (obj == null || depth > 8 || out.size >= 4) return
        val label = listOf(
            obj.str("title"),
            obj.str("title_sub"),
            obj.str("name"),
            obj.str("desc"),
            obj.str("desc1"),
            obj.str("card_type_name"),
            obj.str("text"),
        ).joinToString(" ")
        val directCid = obj.str("containerid").ifBlank { obj.str("container_id") }
        if (directCid.isNotBlank()) considerCandidate(directCid, label)
        val scheme = obj.str("scheme")
            .ifBlank { obj.str("url") }
            .ifBlank { obj.str("page_url") }
            .ifBlank { obj.optJSONObject("params")?.str("scheme").orEmpty() }
        if (scheme.isNotBlank()) {
            ContainerIdQueryRegex.find(scheme)?.groupValues?.getOrNull(1)?.let { considerCandidate(it, label) }
        }
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.opt(k)
            when (v) {
                is JSONObject -> inspect(v, depth + 1)
                is JSONArray -> for (i in 0 until minOf(v.length(), 40)) {
                    inspect(v.optJSONObject(i), depth + 1)
                }
            }
        }
    }

    inspect(root, 0)
    return out.toList()
}

internal fun mergeAndSortFanGroups(groups: List<FanGroup>): List<FanGroup> {
    val merged = LinkedHashMap<String, FanGroup>()
    for (g in groups) {
        val existing = merged[g.id]
        merged[g.id] = if (existing == null) {
            g
        } else {
            existing.copy(
                name = if (existing.name == "微博群聊" && g.name != "微博群聊") g.name else existing.name,
                avatar = existing.avatar.ifBlank { g.avatar },
                summary = existing.summary.ifBlank { g.summary },
                memberCount = maxOf(existing.memberCount, g.memberCount),
                maxMember = maxOf(existing.maxMember, g.maxMember),
                ownerUid = existing.ownerUid.ifBlank { g.ownerUid },
                validateType = if (existing.validateType != 0) existing.validateType else g.validateType,
                validateQuestion = existing.validateQuestion.ifBlank { g.validateQuestion },
                superGroupType = maxOf(existing.superGroupType, g.superGroupType),
                groupType = maxOf(existing.groupType, g.groupType),
                joined = existing.joined || g.joined,
                payScheme = existing.payScheme.ifBlank { g.payScheme },
                groupUrl = existing.groupUrl.ifBlank { g.groupUrl },
                affiliationUids = existing.affiliationUids + g.affiliationUids,
            )
        }
    }
    return merged.values.sortedWith(
        compareByDescending<FanGroup> { it.isTrueLoveGroup }
            .thenByDescending { it.joined },
    )
}

data class Account(
    val uid: String,
    val name: String,
    val avatar: String,
    val cookie: String,
    /** 客户端登录拿到的会话 id；网页登录的账号为空，不能静默续期。 */
    val gsid: String = "",
    val gsidAt: Long = 0L,
    /** 签发该账号 `gsid` 的客户端渠道号（如 `10GC295010`）；留空表示升级前的旧版 `10B6395010` 账号。 */
    val clientFrom: String = "",
)

data class Draft(val text: String, val time: Long)

data class HistoryItem(
    val id: String,
    val mid: String,
    val text: String,
    val user: String,
    val time: Long,
    /** 详情页正文的原始 HTML：历史列表靠它还原 emoji 与链接；旧记录没有这一项。 */
    val html: String = "",
    /** 离线保存的精简微博快照：仅保留文字与静态图片，不含评论、转发与视频。 */
    val snapshot: Status? = null,
    /** 本地持久化图片文件名列表（相对 `history-images/` 目录，与 snapshot.pics 顺序对应）。 */
    val localImages: List<String> = emptyList(),
    /** 该微博已被检测到删除（本机删除或服务端返回已删除/不存在）。 */
    val deleted: Boolean = false,
)

/**
 * 登录态。[gsid] 非空表示这个会话是客户端登录来的，可以拿它走 `account/getoauth`
 * 换一份新 cookie；网页登录的会话只有 cookie，靠响应里的 `Set-Cookie` 滚动续命。
 */
data class Session(
    val cookie: String,
    val uid: String,
    val savedAt: Long,
    val gsid: String = "",
    val gsidAt: Long = 0L,
    val accessToken: String = "",
    val expires: Long = 0L,
    val source: String = "web",
    /** 登录渠道，对应 Share 的 `loginType`：1 网页、4 客户端。0 是早于这个字段的旧会话。 */
    val loginType: Int = 0,
    /** 域名 → 该域名下的 cookie（`\n` 分隔），见 [CookieVault]。 */
    val cookies: Map<String, String> = emptyMap(),
    /** 签发当前 `gsid` 的客户端渠道号（如 `10GC295010`）；留空表示升级前的旧版 `10B6395010` 会话。 */
    val clientFrom: String = "",
) {
    /** 有没有 `SUB` 才是真的登录了；只剩 `XSRF-TOKEN` 这类 cookie 的会话是过期的空壳。 */
    val loggedIn: Boolean get() = cookie.contains("SUB=")

    /** 当前客户端会话实际生效的协议版本（旧会话无 `clientFrom` 时回落 11.6.3 避免掉登）。 */
    val effectiveClientProtocol: WeiboClientProtocol
        get() = WeiboClientProtocol.resolveSessionProtocol(clientFrom)
}

data class Config(val uid: String, val st: String, val loggedIn: Boolean)

private val FavoriteDateOnlyRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
private val FavoriteIsoUtcRegex = Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}[Zz]$")

fun parseWeiboTimeMillis(raw: String?): Long {
    if (raw.isNullOrBlank()) return 0L
    return runCatching {
        parseWeiboDateMillis(raw)
    }.getOrNull() ?: raw.toLongOrNull() ?: 0L
}

/**
 * 解析收藏时间字段（兼容微博标准日期、ISO UTC、`yyyy-MM-dd` 以及秒/毫秒级时间戳）。
 * 无法解析时返回 0，交由调用方回退到列表原始顺序。
 */
internal fun parseFavoriteTimeMillis(raw: String?): Long {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return 0L
    val normalized = when {
        FavoriteDateOnlyRegex.matches(trimmed) -> "$trimmed 00:00:00"
        FavoriteIsoUtcRegex.matches(trimmed) -> trimmed.dropLast(1) + "+0000"
        else -> trimmed
    }
    runCatching { parseWeiboDateMillis(normalized) }.getOrNull()?.takeIf { it > 0L }?.let { return it }
    val numeric = trimmed.toLongOrNull()?.takeIf { it > 0L } ?: return 0L
    return if (numeric < 100_000_000_000L) numeric * 1000L else numeric
}

fun formatWeiboTime(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val millis = parseWeiboTimeMillis(raw).takeIf { it > 0L } ?: return raw

    val diff = currentTimeMillis() - millis
    if (diff < 60_000L) return "刚刚"
    if (diff < 3_600_000L) return "${diff / 60_000L}分钟前"
    if (diff < 86_400_000L) return "${diff / 3_600_000L}小时前"
    val pattern = if (epochYear(millis) == epochYear(currentTimeMillis())) "MM-dd" else "yyyy-MM-dd"
    return formatEpochMillis(millis, pattern)
}

private val PromotedTypeNames = setOf("广告", "推广", "品牌推广", "热推", "商业推广")
private val PromotedTitleKeywords = setOf("广告", "推广", "品牌推广", "热推", "商业推广", "为你推荐", "你可能感兴趣", "猜你喜欢")

// C35: 关注流中允许逆序热推判定的标记与时间解析。
private val FollowFeedOutOfOrderTypeNames = PromotedTypeNames + setOf("粉丝头条", "置顶")
private val FollowFeedOutOfOrderTitleKeywords = PromotedTitleKeywords + setOf("粉丝头条", "置顶")
private const val FOLLOW_FEED_OUT_OF_ORDER_PROMO_TOLERANCE_MS = 5 * 60 * 1000L
private val RelativeSecondsRegex = Regex("""^(\d+)\s*秒前$""")
private val RelativeMinutesRegex = Regex("""^(\d+)\s*分钟前$""")
private val RelativeHoursRegex = Regex("""^(\d+)\s*小时前$""")
private val RelativeYesterdayRegex = Regex("""^昨天\s+(\d{1,2}):(\d{2})$""")
private val ShortMonthDayRegex = Regex("""^(\d{1,2})-(\d{1,2})$""")
private val FullDateOnlyRegex = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""")

internal fun parseFollowFeedTimeMillis(
    raw: String?,
    nowMs: Long = currentTimeMillis(),
): Long {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return 0L
    val direct = parseWeiboTimeMillis(trimmed)
    if (direct > 0L) return direct
    if (trimmed == "刚刚") return nowMs
    RelativeSecondsRegex.matchEntire(trimmed)?.groupValues?.get(1)?.toLongOrNull()?.let { n ->
        return (nowMs - n * 1_000L).coerceAtLeast(1L)
    }
    RelativeMinutesRegex.matchEntire(trimmed)?.groupValues?.get(1)?.toLongOrNull()?.let { n ->
        return (nowMs - n * 60_000L).coerceAtLeast(1L)
    }
    RelativeHoursRegex.matchEntire(trimmed)?.groupValues?.get(1)?.toLongOrNull()?.let { n ->
        return (nowMs - n * 3_600_000L).coerceAtLeast(1L)
    }
    RelativeYesterdayRegex.matchEntire(trimmed)?.let { m ->
        val dayStr = formatEpochMillis(nowMs - 86_400_000L, "yyyy-MM-dd")
        val hh = m.groupValues[1].padStart(2, '0')
        val mm = m.groupValues[2].padStart(2, '0')
        return runCatching { parseWeiboDateMillis("$dayStr $hh:$mm:00") }.getOrNull()?.takeIf { it > 0L } ?: 0L
    }
    ShortMonthDayRegex.matchEntire(trimmed)?.let { m ->
        val year = epochYear(nowMs)
        val mo = m.groupValues[1].padStart(2, '0')
        val da = m.groupValues[2].padStart(2, '0')
        val candidate = runCatching { parseWeiboDateMillis("$year-$mo-$da 00:00:00") }.getOrNull() ?: 0L
        if (candidate > nowMs + 86_400_000L) {
            return runCatching { parseWeiboDateMillis("${year - 1}-$mo-$da 00:00:00") }.getOrNull()?.takeIf { it > 0L } ?: candidate
        }
        return candidate.takeIf { it > 0L } ?: 0L
    }
    FullDateOnlyRegex.matchEntire(trimmed)?.let { m ->
        val yr = m.groupValues[1]
        val mo = m.groupValues[2].padStart(2, '0')
        val da = m.groupValues[3].padStart(2, '0')
        return runCatching { parseWeiboDateMillis("$yr-$mo-$da 00:00:00") }.getOrNull()?.takeIf { it > 0L } ?: 0L
    }
    return 0L
}

// C35: 关注流中用于识别已关注博主热推/粉丝头条/超话置顶推送插队候选的标记判定。
internal fun JSONObject.hasFollowFeedPromotedOrTopMarker(): Boolean {
    if (isPromotedStatus()) return true
    val mark = optString("mark")
    if (mark.contains("followtop", ignoreCase = true) || mark.contains("topweibo", ignoreCase = true)) return true
    val mblogType = optInt("mblogtype", 0)
    if (mblogType == 1 || mblogType == 2) return true
    if (optInt("ad_state", 0) == 1) return true
    if (optInt("is_ad", 0) == 1) return true
    if (str("readtimetype").equals("adMblog", ignoreCase = true)) return true
    if (optInt("isTop", 0) == 1 || optBoolean("isTop", false)) return true
    if (optInt("is_top", 0) == 1 || optBoolean("is_top", false)) return true
    val typeName = str("mblogtypename").trim()
    if (typeName in FollowFeedOutOfOrderTypeNames) return true
    val titleText = optJSONObject("title")?.str("text")?.trim().orEmpty()
    if (titleText.isNotEmpty() && (titleText in FollowFeedOutOfOrderTitleKeywords || titleText.contains("热推") || titleText.contains("置顶") || titleText.contains("推荐"))) {
        return true
    }
    return false
}

/**
 * 服务端塞进时间线的推广博 / 信息流广告。
 *
 * 除 `mark` 里的 `reallog_mark_ad` / `WeiboAD*` 外，客户端与网页接口还可能通过 `promotion`、
 * `promotion_info`、`ad_info`、`ad_marked`、`is_ad`、`ad_type`、
 * `mblogtypename` 或 `title.text` 标记商业投放。
 *
 * 单独的 `ad_state == 1`、`mblogtype == 1` 以及客户端 `profile/statuses` 给博主本人发布的
 * `followtopweibo` 商业合作/热推博同时打上的 `is_ad == 1` / `readtimetype == "adMblog"`（且无
 * `reallog_mark_ad`/`WeiboAD`/`promotion`/`ad_marked=true` 等第三方广告位标记）均不作为全局删除条件，
 * 以免个人主页与关注流丢失正常微博；未关注账号硬塞内容由关注流的 [isUnfollowedInjectedInFollowFeed] 兜底拦截。
 */
internal fun JSONObject.promotedReason(): String? {
    val mark = optString("mark")
    if (mark.contains("reallog_mark_ad", ignoreCase = true)) return "mark:reallog_mark_ad"
    if (mark.contains("WeiboAD", ignoreCase = true)) return "mark:WeiboAD"
    if (mark.contains("_ad:", ignoreCase = true)) return "mark:_ad"
    if (mark.contains("is_ad_pos", ignoreCase = true)) return "mark:is_ad_pos"
    if (optJSONObject("promotion") != null) return "promotion"
    if (optJSONObject("promotion_info") != null) return "promotion_info"
    if (optJSONObject("ad_info") != null) return "ad_info"
    if (optBoolean("ad_marked", false)) return "ad_marked"
    val adType = optInt("ad_type", 0)
    if (adType != 0) return "ad_type=$adType"
    val typeName = str("mblogtypename").trim()
    if (typeName in PromotedTypeNames) return "mblogtypename=$typeName"
    val titleText = optJSONObject("title")?.str("text")?.trim().orEmpty()
    if (titleText.isNotEmpty() && (titleText in PromotedTitleKeywords || titleText.startsWith("广告") || titleText.startsWith("推广"))) {
        return "title=$titleText"
    }
    val isFollowTop = mark.equals("followtopweibo", ignoreCase = true) || optInt("mblogtype", 0) == 1
    if (!isFollowTop && optInt("is_ad", 0) == 1) return "is_ad"
    if (!isFollowTop && str("readtimetype").equals("adMblog", ignoreCase = true)) return "readtimetype=adMblog"
    return null
}

internal fun JSONObject.isPromotedStatus(): Boolean = promotedReason() != null

/**
 * 判断外层作者是否为当前登录账号本人或已关注作者（`user.following == true`）。
 * 用于关注流中保护已关注博主的商业合作/自发推广内容不被信息流去广告误杀。
 */
internal fun JSONObject.isFollowedOrSelfAuthor(selfUid: String? = null): Boolean {
    val user = optJSONObject("user") ?: return false
    val authorId = user.str("idstr").ifBlank { user.str("id") }
    if (!selfUid.isNullOrBlank() && authorId == selfUid) return true
    return user.optBoolean("following", false) || user.optBoolean("special_follow", false)
}

/**
 * 统一的广告投放过滤判定：
 * - 指定个人主页作者 [preserveAuthorUid] 时，凡外层作者即该博主的微博一律保留（即使带 `reallog_mark_ad`、`promotion` 等商业标记）；
 * - 关注流（[requireFollowedAuthor] = true）中，外层作者为本人或已关注博主（`user.following == true`）的微博一律保留；
 * - 其余场景继续按 [isPromotedStatus] 拦截第三方广告/推广位。
 */
internal fun JSONObject.shouldDropAsPromoted(
    requireFollowedAuthor: Boolean = false,
    selfUid: String? = null,
    preserveAuthorUid: String? = null,
): Boolean {
    val user = optJSONObject("user")
    val authorId = user?.str("idstr").orEmpty().ifBlank { user?.str("id").orEmpty() }
    if (!preserveAuthorUid.isNullOrBlank() && authorId == preserveAuthorUid) return false
    if (requireFollowedAuthor && isFollowedOrSelfAuthor(selfUid)) return false
    return isPromotedStatus()
}

internal fun summarizeContainerCardSkips(root: JSONObject?, preserveAuthorUid: String? = null): String {
    val cards = root?.optJSONArray("cards") ?: return "no_cards"
    val skips = ArrayList<String>()
    for (i in 0 until cards.length()) {
        val card = cards.optJSONObject(i) ?: continue
        val ct = card.optInt("card_type", -1)
        val itemId = card.str("itemid")
        if (itemId.contains("is_ad_pos") || card.str("card_type_name").trim() in PromotedTypeNames) {
            skips.add("#$i(ct=$ct,cardSkip=${card.str("card_type_name").ifBlank { "is_ad_pos" }})")
            continue
        }
        val m = card.optJSONObject("mblog")
        if (m != null) {
            val drop = m.shouldDropAsPromoted(preserveAuthorUid = preserveAuthorUid)
            if (drop) {
                val reason = m.promotedReason() ?: "promoted"
                skips.add("#$i(id=${m.str("id")},drop=$reason,mt=${m.optInt("mblogtype", -1)},mark=${m.optString("mark").take(24)})")
            } else if (Status.from(m) == null) {
                skips.add("#$i(id=${m.str("id")},statusNull)")
            }
        } else if (card.optJSONArray("card_group") == null && card.optJSONArray("sub_cards") == null) {
            skips.add("#$i(ct=$ct,noMblog)")
        }
    }
    return "cards=${cards.length()} skips=[${skips.joinToString("; ")}]"
}

/**
 * 关注流（关注 / 好友圈 / 特别关注 / 关注分组）专用兜底：
 * 若服务端明确下发了外层作者 `user.following == false` 且不是本人发博，
 * 属于未关注的硬塞广告、粉丝通或平台推荐，直接丢弃（转发博的外层作者仍是已关注好友，不会误伤）。
 */
internal fun JSONObject.isUnfollowedInjectedInFollowFeed(selfUid: String? = null): Boolean {
    val user = optJSONObject("user") ?: return false
    if (!user.has("following") || user.isNull("following")) return false
    if (user.optBoolean("following", true) || user.optBoolean("special_follow", false)) return false
    val authorId = user.str("idstr").ifBlank { user.str("id") }
    if (!selfUid.isNullOrBlank() && authorId == selfUid) return false
    return true
}

/** `statuses` 数组 → 微博列表，顺手丢掉推广博；关注流保留已关注博主内容并拦截未关注作者的硬塞投放及（按开关）逆序插队的旧热推（C35）。 */
internal fun statusesOf(
    arr: JSONArray,
    requireFollowedAuthor: Boolean = false,
    selfUid: String? = null,
    preserveAuthorUid: String? = null,
    filterOutOfOrderFollowPromoted: Boolean = true,
): List<Status> {
    val dropOutOfOrderFollowPromo =
        filterOutOfOrderFollowPromoted && requireFollowedAuthor && preserveAuthorUid.isNullOrBlank()
    if (!dropOutOfOrderFollowPromo) {
        val items = ArrayList<Status>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.shouldDropAsPromoted(requireFollowedAuthor, selfUid, preserveAuthorUid)) continue
            if (requireFollowedAuthor && o.isUnfollowedInjectedInFollowFeed(selfUid)) continue
            Status.from(o)?.let(items::add)
        }
        return items
    }

    val statuses = ArrayList<Status>(arr.length())
    val promotedFlags = BooleanArray(arr.length())
    val timeMillis = LongArray(arr.length())
    val nowMs = currentTimeMillis()
    for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        if (o.shouldDropAsPromoted(requireFollowedAuthor, selfUid, preserveAuthorUid)) continue
        if (o.isUnfollowedInjectedInFollowFeed(selfUid)) continue
        val status = Status.from(o) ?: continue
        val idx = statuses.size
        statuses.add(status)
        promotedFlags[idx] = o.hasFollowFeedPromotedOrTopMarker()
        timeMillis[idx] = parseFollowFeedTimeMillis(status.createdAt, nowMs)
    }
    if (statuses.size < 2) return statuses

    // C35: 从后往前记录后续正常微博的最大发布时间，拦截逆序插队到前面的旧热推/粉丝头条。
    val keep = BooleanArray(statuses.size)
    var maxLaterOrganicMs = 0L
    for (i in statuses.lastIndex downTo 0) {
        val ts = timeMillis[i]
        if (!promotedFlags[i]) {
            keep[i] = true
            if (ts > maxLaterOrganicMs) maxLaterOrganicMs = ts
        } else {
            val outOfOrderOld = ts > 0L &&
                maxLaterOrganicMs > 0L &&
                (maxLaterOrganicMs - ts) > FOLLOW_FEED_OUT_OF_ORDER_PROMO_TOLERANCE_MS
            keep[i] = !outOfOrderOld
        }
    }

    val filtered = ArrayList<Status>(statuses.size)
    for (i in statuses.indices) {
        if (keep[i]) filtered.add(statuses[i])
    }
    return filtered
}

fun parseCards(
    root: JSONObject?,
    preserveAuthorUid: String? = null,
    filterPromoted: Boolean = true,
): FeedPage =
    parseCardsFromData(root?.optJSONObject("data"), preserveAuthorUid, filterPromoted)

fun parseContainerCards(
    root: JSONObject?,
    preserveAuthorUid: String? = null,
    filterPromoted: Boolean = true,
): FeedPage =
    parseCardsFromData(root, preserveAuthorUid, filterPromoted)

private fun parseCardsFromData(
    data: JSONObject?,
    preserveAuthorUid: String? = null,
    filterPromoted: Boolean = true,
): FeedPage {
    val items = ArrayList<Status>()
    val recommended = LinkedHashMap<String, User>()
    val featured = LinkedHashMap<String, SearchFeaturedUser>()

    fun collectCardUsers(obj: JSONObject) {
        val searchUser = searchUserOf(obj)
        if (searchUser != null) {
            if (searchUser.id !in recommended) recommended[searchUser.id] = searchUser
            if (obj.optInt("card_type") == 10 && searchUser.id !in featured) {
                val desc2Scheme = obj.optJSONArray("desc2_struct")
                    ?.optJSONObject(0)
                    ?.str("scheme")
                    .orEmpty()
                featured[searchUser.id] = SearchFeaturedUser(
                    user = searchUser,
                    desc1 = obj.str("desc1"),
                    desc2 = obj.str("desc2"),
                    desc2Scheme = desc2Scheme,
                )
            }
        }
        val userArr = obj.optJSONArray("users") ?: return
        for (k in 0 until userArr.length()) {
            val uObj = userArr.optJSONObject(k) ?: continue
            val u = User.from(uObj) ?: continue
            if (u.id !in recommended) recommended[u.id] = u
        }
    }

    fun collectSubCardsMblogs(obj: JSONObject) {
        val subs = obj.optJSONArray("sub_cards") ?: return
        for (k in 0 until subs.length()) {
            val sub = subs.optJSONObject(k) ?: continue
            sub.optJSONObject("mblog")
                ?.takeUnless { filterPromoted && it.shouldDropAsPromoted(preserveAuthorUid = preserveAuthorUid) }
                ?.let { Status.from(it)?.let(items::add) }
        }
    }

    fun collectCardNode(card: JSONObject) {
        if (card.str("itemid").contains("is_ad_pos") || card.str("card_type_name").trim() in PromotedTypeNames) {
            return
        }
        card.optJSONObject("mblog")
            ?.takeUnless { filterPromoted && it.shouldDropAsPromoted(preserveAuthorUid = preserveAuthorUid) }
            ?.let { Status.from(it)?.let(items::add) }
        collectCardUsers(card)
        collectSubCardsMblogs(card)
        val group = card.optJSONArray("card_group")
        if (group != null) {
            for (j in 0 until group.length()) {
                val g = group.optJSONObject(j) ?: continue
                if (g.str("itemid").contains("is_ad_pos") || g.str("card_type_name").trim() in PromotedTypeNames) {
                    continue
                }
                g.optJSONObject("mblog")
                    ?.takeUnless { filterPromoted && it.shouldDropAsPromoted(preserveAuthorUid = preserveAuthorUid) }
                    ?.let { Status.from(it)?.let(items::add) }
                collectCardUsers(g)
                collectSubCardsMblogs(g)
            }
        }
    }

    /** 兼容微博 16.12.2 Search v3 / `container_timeline` 的 `items[]` 树结构（`feed` / `card` / `group`）。 */
    fun collectV3Items(arr: JSONArray?) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            val node = arr.optJSONObject(i) ?: continue
            val category = node.str("category").lowercase()
            val payload = node.optJSONObject("data")
            when (category) {
                "feed" -> {
                    val mblog = payload?.optJSONObject("mblog") ?: payload
                    mblog?.takeUnless { filterPromoted && it.shouldDropAsPromoted(preserveAuthorUid = preserveAuthorUid) }
                        ?.let { Status.from(it)?.let(items::add) }
                }
                "card" -> if (payload != null) collectCardNode(payload)
                "group" -> {
                    if (payload != null) collectCardNode(payload)
                    collectV3Items(node.optJSONArray("items"))
                }
                else -> {
                    if (payload != null) collectCardNode(payload)
                    collectV3Items(node.optJSONArray("items"))
                }
            }
        }
    }

    val cards: JSONArray? = data?.optJSONArray("cards")
    if (cards != null) {
        for (i in 0 until cards.length()) {
            val card = cards.optJSONObject(i) ?: continue
            collectCardNode(card)
        }
    }
    collectV3Items(data?.optJSONArray("items"))
    val moreInfo = data?.optJSONObject("moreInfo")
    val moreInfoParams = moreInfo?.optJSONObject("params")
    val cardlistInfo = data?.optJSONObject("cardlistInfo")
    val loadedInfo = data?.optJSONObject("loadedInfo")
    val pageData = data?.optJSONObject("pageData") ?: loadedInfo?.optJSONObject("pageData")
    val pageInfo = data?.optJSONObject("pageInfo")
    val since = extractNextCursorAlias(moreInfoParams, moreInfo, cardlistInfo, loadedInfo, pageData, pageInfo, data)
    return FeedPage(items, since, recommended.values.toList(), featured.values.toList())
}

/**
 * 解析官方微博发现页热点流（`statuses/container_timeline_hot`，容器 `102803_ctg1_1780_-_ctg1_1780`）。
 * 仅保留纯博文节点（`items[]` 里的 `category="feed"`，以及兼容回退时的 `cards[].mblog`），
 * 跳过非博文聚合/推广卡及 `ad_state=1` 广告位，并优先从 `moreInfo.params.max_id` 提取下一页游标。
 */
internal fun parseDiscoverHotTimelinePage(
    root: JSONObject?,
    currentCursor: String? = null,
): FeedPage {
    val data = root?.optJSONObject("data") ?: root ?: return FeedPage(emptyList(), null)
    val items = ArrayList<Status>()
    val seenIds = HashSet<String>()

    fun tryAddMblog(mblog: JSONObject?) {
        if (mblog == null) return
        if (mblog.shouldDropAsPromoted() || mblog.optInt("ad_state", 0) == 1) return
        val status = Status.from(mblog) ?: return
        if (seenIds.add(status.id)) items.add(status)
    }

    fun collectV3Feeds(arr: JSONArray?) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            val node = arr.optJSONObject(i) ?: continue
            val category = node.str("category").lowercase()
            val payload = node.optJSONObject("data")
            when (category) {
                "feed" -> tryAddMblog(payload?.optJSONObject("mblog") ?: payload)
                "group" -> collectV3Feeds(node.optJSONArray("items"))
            }
        }
    }

    val v3Items = data.optJSONArray("items")
    if (v3Items != null) {
        collectV3Feeds(v3Items)
    } else {
        val cards = data.optJSONArray("cards")
        if (cards != null) {
            for (i in 0 until cards.length()) {
                val card = cards.optJSONObject(i) ?: continue
                if (card.str("itemid").contains("is_ad_pos") || card.str("card_type_name").trim() in PromotedTypeNames) {
                    continue
                }
                tryAddMblog(card.optJSONObject("mblog"))
            }
        }
    }

    val moreInfo = data.optJSONObject("moreInfo")
    val moreInfoParams = moreInfo?.optJSONObject("params")
    val cardlistInfo = data.optJSONObject("cardlistInfo")
    val loadedInfo = data.optJSONObject("loadedInfo")
    val pageData = data.optJSONObject("pageData") ?: loadedInfo?.optJSONObject("pageData")
    val pageInfo = data.optJSONObject("pageInfo")
    val nextCursor = extractNextCursorAlias(
        moreInfoParams,
        moreInfo,
        cardlistInfo,
        loadedInfo,
        pageData,
        pageInfo,
        data,
    )?.takeIf { it != currentCursor }
    return FeedPage(items, nextCursor)
}

internal fun JSONObject.nonEmptyCursor(vararg keys: String): String? {
    for (key in keys) {
        val value = str(key).trim()
        if (value.isNotBlank() && value != "0" && !value.equals("null", ignoreCase = true)) {
            return value
        }
    }
    return null
}

internal fun JSONObject.optBooleanFlag(key: String): Boolean? {
    if (!has(key) || isNull(key)) return null
    return when (val raw = opt(key)) {
        is Boolean -> raw
        is Number -> raw.toInt() != 0
        is String -> when (raw.trim().lowercase()) {
            "true", "1" -> true
            "false", "0" -> false
            else -> null
        }
        else -> null
    }
}

internal fun extractNextCursorAlias(vararg objects: JSONObject?): String? {
    for (obj in objects) {
        val hit = obj?.nonEmptyCursor("since_id", "next_cursor_str", "next_cursor", "max_id_str", "max_id")
        if (hit != null) return hit
    }
    return null
}

internal fun extractContainerPageFallbackCursor(
    root: JSONObject?,
    currentPage: Int,
    hasItems: Boolean,
): String? {
    if (!hasItems || root == null) return null
    val data = root.optJSONObject("data") ?: root
    val info = data.optJSONObject("cardlistInfo")
    val loadedInfo = data.optJSONObject("loadedInfo")
    val pageData = data.optJSONObject("pageData") ?: loadedInfo?.optJSONObject("pageData")
    val pageInfo = data.optJSONObject("pageInfo")
    val since = extractNextCursorAlias(info, loadedInfo, pageData, pageInfo, data, root)
    if (since != null) return since
    val nextPage = info?.int("page", 0)?.takeIf { it > 0 }
        ?: pageData?.int("page", 0)?.takeIf { it > 0 }
        ?: pageInfo?.int("page", 0)?.takeIf { it > 0 }
        ?: 0
    if (nextPage > currentPage) return "pg:$nextPage"
    // 部分容器的 cardlistInfo.page 回传当前页号而非下一页号，结合 total_page/max_page/has_more/total 推算。
    val sources = listOfNotNull(info, pageData, pageInfo, data, root)
    val totalPage = sources.firstNotNullOfOrNull { src ->
        src.int("total_page", 0).takeIf { it > 0 } ?: src.int("max_page", 0).takeIf { it > 0 }
    } ?: 0
    if (totalPage > 0) {
        return if (currentPage < totalPage) "pg:${currentPage + 1}" else null
    }
    val hasMoreFlag = sources.firstNotNullOfOrNull { it.optBooleanFlag("has_more") }
    if (hasMoreFlag != null) {
        return if (hasMoreFlag) "pg:${currentPage + 1}" else null
    }
    if (nextPage > 0 && nextPage == currentPage) {
        val total = sources.firstNotNullOfOrNull { src ->
            src.int("total_number", 0).takeIf { it > 0 } ?: src.int("total", 0).takeIf { it > 0 }
        } ?: 0
        if (total > 0) {
            val responseCount = sources.firstNotNullOfOrNull { it.int("count", 0).takeIf { c -> c > 0 } } ?: 0
            val effectivePageSize = if (responseCount in 1 until 20) responseCount else 20
            if (currentPage * effectivePageSize < total) return "pg:${currentPage + 1}"
        }
    }
    return null
}

internal fun containerDeclaresMorePages(root: JSONObject?, currentPage: Int, pageSize: Int = 20): Boolean? {
    if (root == null) return null
    val data = root.optJSONObject("data") ?: root
    val cardlistInfo = data.optJSONObject("cardlistInfo")
    val loadedInfo = data.optJSONObject("loadedInfo")
    val pageData = data.optJSONObject("pageData") ?: loadedInfo?.optJSONObject("pageData")
    val pageInfo = data.optJSONObject("pageInfo")
    val objects = listOf(cardlistInfo, loadedInfo, pageData, pageInfo, data, root)
    fun positiveInt(key: String): Int? = objects.firstNotNullOfOrNull { it?.optInt(key, 0)?.takeIf { value -> value > 0 } }
    val totalPage = positiveInt("total_page") ?: positiveInt("max_page")
    if (totalPage != null) return currentPage < totalPage
    val total = positiveInt("total_number") ?: positiveInt("total")
    if (total != null) return currentPage * pageSize < total
    return null
}

/**
 * 过滤个人主页时间线分页结果，只保留目标用户 [uid] 本人发布的微博。
 *
 * 微博 `profile/statuses` 与 `107603<uid>` 在本人可见微博展示完毕后，会继续下发其他用户的
 * 推荐微博并附带推荐流游标；这里统一剔除非该用户的条目，并在整页无本人微博或尾部已进入
 * 推荐流（连续 2 条及以上非本人微博）时截断后续游标（`sinceId = null`），让主页自然停在底端。
 */
internal fun filterUserStatusesPage(uid: String, page: FeedPage): FeedPage {
    val targetUid = uid.trim()
    if (targetUid.isBlank()) return page
    val raw = page.items
    fun isForeign(status: Status): Boolean {
        val authorId = status.user?.id?.trim().orEmpty()
        return authorId.isNotBlank() && authorId != targetUid
    }
    val own = raw.filterNot(::isForeign)
    val trailingForeignCount = raw.asReversed().takeWhile(::isForeign).size
    val nextSince = if (own.isEmpty() || trailingForeignCount >= 2) null else page.sinceId
    return page.copy(items = own, sinceId = nextSince)
}

/**
 * 判断移动端容器响应是否为「登录注册后查看更多微博」拦截页（`card_type == 7` 且无任何 `mblog`）。
 */
internal fun isMobileLoginGateResponse(root: JSONObject?): Boolean {
    if (root == null) return false
    val data = root.optJSONObject("data") ?: root
    val cards = data.optJSONArray("cards") ?: return false
    if (cards.length() == 0) return false
    var hasLoginGate = false
    fun inspectCard(card: JSONObject?): Boolean {
        if (card == null) return false
        if (card.optJSONObject("mblog") != null) return true
        if (card.optInt("card_type") == 7) {
            val scheme = card.str("scheme")
            val desc = card.str("desc")
            if (scheme.contains("wblogin", ignoreCase = true) || desc.contains("登录")) {
                hasLoginGate = true
            }
        }
        return false
    }
    for (i in 0 until cards.length()) {
        val card = cards.optJSONObject(i) ?: continue
        if (inspectCard(card)) return false
        val group = card.optJSONArray("card_group") ?: continue
        for (j in 0 until group.length()) {
            if (inspectCard(group.optJSONObject(j))) return false
        }
    }
    return hasLoginGate
}

/**
 * 合并个人主页公开兜底容器（`231002<uid>_-_HOTMBLOG` 热门、`230283<uid>` 精选与 `231567<uid>` 视频）结果：
 * - 剔除非目标作者的条目并按 `id` 去重；
 * - 若调用方指定了 `feature`（1=原创 / 2=图片 / 3=视频），在本地补做一致筛选；
 * - 置顶优先、其余按 `id` 倒序排列，且固定 `sinceId = null`（避免把子容器游标混回 `107603`）。
 */
internal fun mergePublicProfileFallbackPages(
    uid: String,
    feature: Int?,
    vararg pages: FeedPage?,
): FeedPage = mergePublicProfileFallbackPages(uid, feature, pages.filterNotNull())

internal fun mergePublicProfileFallbackPages(
    uid: String,
    feature: Int?,
    pages: List<FeedPage>,
): FeedPage {
    val dedup = LinkedHashMap<String, Status>()
    for (page in pages) {
        val filtered = filterUserStatusesPage(uid, page)
        for (status in filtered.items) {
            val matchesFeature = when (feature) {
                1 -> status.retweeted == null
                2 -> status.pics.isNotEmpty()
                3 -> status.video != null
                else -> true
            }
            if (matchesFeature && status.id.isNotBlank()) {
                dedup.putIfAbsent(status.id, status)
            }
        }
    }
    val ordered = dedup.values.sortedWith(
        compareByDescending<Status> { it.isTop }
            .thenByDescending { it.id.toLongOrNull() ?: 0L },
    )
    return FeedPage(items = ordered, sinceId = null)
}

/**
 * 搜索联想列表里的单项：普通关键词建议，或第 5–7 位的大V/官方号直达项。
 */
sealed interface SearchSuggestEntry {
    data class Keyword(val term: String) : SearchSuggestEntry
    data class Account(val user: User) : SearchSuggestEntry
}

data class SearchSuggestResult(
    val keywords: List<String>,
    val users: List<User> = emptyList(),
)

/**
 * 清洗搜索联想词：复用 [stripHtml] 剥离高亮等内联 HTML 标签并解码常见实体，
 * 同时将换行折叠为空格，确保展示、去重及点击提交的关键词均为干净纯文本。
 */
internal fun normalizeSearchSuggestKeyword(raw: String?): String {
    val plain = stripHtml(raw)
    if (plain.isEmpty()) return ""
    return if ('\n' in plain || '\r' in plain) {
        plain.replace('\r', ' ').replace('\n', ' ').trim()
    } else {
        plain
    }
}

/**
 * 若命中推荐大V/官方号，将其放在第 5、6、7 位（1-based，最多 3 个），其余关键词顺延且去重；
 * 未命中或不足时有几个显示几个，无命中则全部正常显示关键词。
 */
fun buildSearchSuggestEntries(
    keywords: List<String>,
    users: List<User>,
): List<SearchSuggestEntry> {
    val cleanedSet = LinkedHashSet<String>(keywords.size)
    for (raw in keywords) {
        val term = normalizeSearchSuggestKeyword(raw)
        if (term.isNotEmpty()) cleanedSet.add(term)
    }
    val cleanedKeywords = cleanedSet.toList()
    val recs = users.distinctBy { it.id }.take(3)
    if (recs.isEmpty()) return cleanedKeywords.map { SearchSuggestEntry.Keyword(it) }
    val head = cleanedKeywords.take(4).map { SearchSuggestEntry.Keyword(it) }
    val recNames = recs.mapTo(HashSet()) { it.name.lowercase() }
    val tail = cleanedKeywords.drop(4)
        .filterNot { it.lowercase() in recNames }
        .map { SearchSuggestEntry.Keyword(it) }
    return head + recs.map { SearchSuggestEntry.Account(it) } + tail
}

/**
 * 为搜索联想第 5、6、7 位筛选命中的大V/官方推荐账号（最多 3 个）：
 * - 优先采纳联想接口直接带回的认证/高粉账号；
 * - 再用 `searchUsers` 顶部搜索结果补充：要求是认证账号（官方蓝V / 个人大V）或 10 万+ 粉丝大V，
 *   且昵称/简介与关键词相关（或首位 5 万+ 粉丝认证号，兼容拼音/英文检索如 xiaomi -> 小米公司）。
 */
internal fun filterRecommendedSearchUsers(
    query: String,
    users: List<User>,
    directRecommendations: List<User> = emptyList(),
    limit: Int = 3,
): List<User> {
    val q = query.trim().removePrefix("@").trim()
    if (q.isEmpty() || limit <= 0) return emptyList()
    val picked = LinkedHashMap<String, User>()
    for (u in directRecommendations) {
        if (picked.size >= limit) break
        if (u.verified || u.followers >= 10_000) {
            picked[u.id] = u
        }
    }
    users.forEachIndexed { index, u ->
        if (picked.size >= limit) return@forEachIndexed
        val isBigVOrOfficial = u.verified || u.followers >= 100_000
        if (!isBigVOrOfficial) return@forEachIndexed
        val nameMatches = u.name.contains(q, ignoreCase = true) || q.contains(u.name, ignoreCase = true)
        val descMatches = u.verified && u.description.contains(q, ignoreCase = true)
        val topVerifiedLead = index == 0 && u.verified && u.followers >= 50_000
        if (nameMatches || descMatches || topVerifiedLead) {
            picked.putIfAbsent(u.id, u)
        }
    }
    return picked.values.take(limit)
}

/**
 * 用户搜索（`100103type=3`）的卡片。用户挂在 `cards[].card_group[].user` 上，
 * 首页还可能多一张 `card_type` 不是 11 的筛选卡，所以逐张扫、只认带 user 的项。
 *
 * 搜索结果里的简介和粉丝数不总在 user 对象里：卡片项的 `desc1` 是简介、`desc2` 是
 * 「粉丝：58.8万」这种展示串，user 上没有对应字段时用它们补。
 */
fun parseUserCards(root: JSONObject?): List<User> {
    val data = root?.optJSONObject("data") ?: root ?: return emptyList()
    val users = LinkedHashMap<String, User>()
    val cards = data.optJSONArray("cards")
    if (cards != null) {
        for (i in 0 until cards.length()) {
            val card = cards.optJSONObject(i) ?: continue
            searchUserOf(card)?.let { if (it.id !in users) users[it.id] = it }
            val group = card.optJSONArray("card_group") ?: continue
            for (j in 0 until group.length()) {
                val item = group.optJSONObject(j) ?: continue
                searchUserOf(item)?.let { if (it.id !in users) users[it.id] = it }
            }
        }
    }
    fun collectV3UserItems(arr: JSONArray?) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            val node = arr.optJSONObject(i) ?: continue
            val payload = node.optJSONObject("data")
            if (payload != null) {
                searchUserOf(payload)?.let { if (it.id !in users) users[it.id] = it }
                val group = payload.optJSONArray("card_group")
                if (group != null) {
                    for (j in 0 until group.length()) {
                        val item = group.optJSONObject(j) ?: continue
                        searchUserOf(item)?.let { if (it.id !in users) users[it.id] = it }
                    }
                }
            }
            collectV3UserItems(node.optJSONArray("items"))
        }
    }
    collectV3UserItems(data.optJSONArray("items"))
    return users.values.toList()
}

private fun searchUserOf(item: JSONObject): User? {
    val user = User.from(item.optJSONObject("user")) ?: return null
    val description = item.str("desc1").ifBlank { user.description }
    val followers = if (user.followers > 0) {
        user.followers
    } else {
        val raw = item.str("desc2").substringAfter("粉丝", "").trim('：', ':', ' ')
        parseCount(raw) ?: 0
    }
    return user.copy(description = description, followers = followers)
}

/**
 * 关注 / 粉丝列表的卡片。只认 `card_type` 11 且没有 `card_style` 的那几张：
 * 同一页里还夹着「相关用户」「推荐关注」这类卡，它们的用户挂在 `users` 数组上，
 * 混进来会把关系列表变成推荐页。列表项里的 `desc1` 才是简介。
 */
fun parseRelationUsers(root: JSONObject?): List<User> {
    val data = root?.optJSONObject("data") ?: return emptyList()
    val cards = data.optJSONArray("cards") ?: return emptyList()
    val users = LinkedHashMap<String, User>()
    for (i in 0 until cards.length()) {
        val card = cards.optJSONObject(i) ?: continue
        if (card.optInt("card_type") != 11 || !card.isNull("card_style")) continue
        User.from(card.optJSONObject("user"))?.let { if (it.id !in users) users[it.id] = it }
        val group = card.optJSONArray("card_group") ?: continue
        for (j in 0 until group.length()) {
            val item = group.optJSONObject(j) ?: continue
            val user = User.from(item.optJSONObject("user")) ?: continue
            val description = item.str("desc1").ifBlank { user.description }
            if (user.id !in users) users[user.id] = user.copy(description = description)
        }
    }
    return users.values.toList()
}

/**
 * 话题搜索（`100103type=38`）的卡片：`card_type` 11 的卡里，`card_type` 8 的项才是话题，
 * 名字在 `title_sub`（形如 `#话题#`），阅读/讨论数在 `desc1` / `desc2`。
 */
fun parseTopicCards(root: JSONObject?): List<TopicItem> {
    val data = root?.optJSONObject("data") ?: root ?: return emptyList()
    val topics = LinkedHashMap<String, TopicItem>()
    fun collectTopic(item: JSONObject) {
        val title = item.str("title_sub").trim('#', ' ', '\u00a0')
        if (title.isBlank()) return
        val scheme = item.str("scheme")
        val containerId = superTopicId(item.str("containerid")) ?: superTopicId(scheme)
        val key = containerId ?: scheme.ifBlank { title }
        if (key in topics) return
        val pic = normalizeWeiboMediaUrl(item.str("pic")).takeUnless { isGenericCardIcon(it) }.orEmpty()
        topics[key] = TopicItem(
            title = title,
            desc1 = item.str("desc1"),
            desc2 = item.str("desc2"),
            scheme = scheme,
            containerId = containerId,
            pic = pic,
        )
    }
    val cards = data.optJSONArray("cards")
    if (cards != null) {
        for (i in 0 until cards.length()) {
            val card = cards.optJSONObject(i) ?: continue
            collectTopic(card)
            val group = card.optJSONArray("card_group") ?: continue
            for (j in 0 until group.length()) {
                val item = group.optJSONObject(j) ?: continue
                collectTopic(item)
            }
        }
    }
    fun collectV3TopicItems(arr: JSONArray?) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            val node = arr.optJSONObject(i) ?: continue
            val payload = node.optJSONObject("data")
            if (payload != null) {
                collectTopic(payload)
                val group = payload.optJSONArray("card_group")
                if (group != null) {
                    for (j in 0 until group.length()) {
                        val item = group.optJSONObject(j) ?: continue
                        collectTopic(item)
                    }
                }
            }
            collectV3TopicItems(node.optJSONArray("items"))
        }
    }
    collectV3TopicItems(data.optJSONArray("items"))
    return topics.values.toList()
}
