package com.cobo.app.screen

import com.cobo.app.App
import com.cobo.app.data.Api
import com.cobo.app.data.Status
import com.cobo.app.data.VideoDefaultQuality
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.PlatformContext
import com.cobo.app.platform.PlatformHttp
import com.cobo.app.platform.PlatformOrientation
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.ioDispatcher
import com.cobo.app.platform.landscapeOrientationForSide
import com.cobo.app.platform.parseUrlHost
import com.cobo.app.platform.platformNetworkType
import com.cobo.app.platform.resolveRelativeUrl
import com.cobo.app.platform.saveVideoBytesToGallery
import com.cobo.app.platform.urlDecode
import com.cobo.app.platform.urlEncode
import com.cobo.app.ui.extractWeiboLiveId
import com.cobo.app.ui.isWeiboLiveLink
import com.cobo.app.ui.resolveWeiboLink
import com.cobo.app.ui.unwrapWeiboLink
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

internal enum class VideoDoubleTapAction {
    SeekBackward,
    SeekForward,
    TogglePlayPause,
}

internal fun resolveVideoDoubleTapAction(
    tapX: Float,
    width: Float,
    disableDoubleTapSeek: Boolean,
): VideoDoubleTapAction {
    if (disableDoubleTapSeek) return VideoDoubleTapAction.TogglePlayPause
    val w = width.coerceAtLeast(1f)
    return when {
        tapX < w / 3f -> VideoDoubleTapAction.SeekBackward
        tapX > w * 2f / 3f -> VideoDoubleTapAction.SeekForward
        else -> VideoDoubleTapAction.TogglePlayPause
    }
}

/** 单个可切换的清晰度：`label` 是展示名（原画 / 1080P / 720P / 高清 / 标清）。 */
data class VideoQualityOption(
    val label: String,
    val url: String,
)

private val QualityLabelParamRegex = Regex("""[?&]label=([^&]+)""")

/** 从微博播放地址的 `label=` 参数识别清晰度，例如 `label=mp4_1080p`。 */
internal fun qualityLabelFromUrl(url: String): String? {
    val lower = url.lowercase()
    val raw = QualityLabelParamRegex.find(lower)?.groupValues?.getOrNull(1)?.trim().orEmpty()
    return when {
        raw.isBlank() -> null
        raw.contains("origin") -> "原画"
        raw.contains("4k") || raw.contains("2160") -> "4K"
        raw.contains("1080") -> "1080P"
        raw.contains("720") -> "720P"
        raw.contains("hd") -> "高清"
        raw.contains("ld") || raw.contains("sd") -> "标清"
        else -> null
    }
}

/** 从 `urls` 对象的键识别清晰度，例如 `mp4_1080p_mp4`。 */
internal fun qualityLabelFromKey(key: String): String? {
    val lower = key.lowercase()
    return when {
        lower.contains("origin") -> "原画"
        lower.contains("4k") || lower.contains("2160") -> "4K"
        lower.contains("1080") -> "1080P"
        lower.contains("720") -> "720P"
        lower.contains("hd") -> "高清"
        lower.contains("ld") || lower.contains("sd") -> "标清"
        else -> null
    }
}

/** C15: 为清晰度标签赋予由高到低的排序权重，保证无论接口返回键序如何都能稳定识别最高与最低档位。 */
internal fun videoQualityRank(label: String, url: String = ""): Int {
    val normalized = label.trim().lowercase()
    return when {
        normalized == "原画" || normalized.contains("origin") -> 600
        normalized == "4k" || normalized.contains("2160") -> 500
        normalized == "1080p" || normalized.contains("1080") -> 400
        normalized == "720p" || normalized.contains("720") -> 300
        normalized == "高清" || normalized == "hd" -> 200
        normalized == "标清" || normalized == "ld" || normalized == "sd" || normalized.contains("360") || normalized.contains("480") -> 100
        else -> {
            val inferred = qualityLabelFromUrl(url)
            if (inferred != null && inferred != label) videoQualityRank(inferred, "") else 50
        }
    }
}

/**
 * 合并多个候选地址：按地址去重，再按清晰度标签去重并按画质由高到低排序，
 * 只有全部候选都没有可识别标签时才用「源 N」兜底，避免菜单里出现看不懂的条目。
 */
internal fun buildQualityOptions(
    candidates: List<Pair<String?, String>>,
): List<VideoQualityOption> {
    val seenUrls = HashSet<String>()
    val resolved = ArrayList<Pair<String?, String>>(candidates.size)
    candidates.forEach { (explicitLabel, rawUrl) ->
        val url = normalizeStreamHttps(rawUrl)
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return@forEach
        if (!seenUrls.add(url)) return@forEach
        val label = explicitLabel?.trim()?.takeIf { it.isNotBlank() }
            ?: qualityLabelFromUrl(url)
        resolved.add(label to url)
    }
    val named = resolved.filter { it.first != null }
    val pool = named.ifEmpty { resolved }
    val seenLabels = HashSet<String>()
    val out = ArrayList<VideoQualityOption>(pool.size)
    pool.forEachIndexed { index, (label, url) ->
        val finalLabel = label ?: "源${index + 1}"
        if (!seenLabels.add(finalLabel.lowercase())) return@forEachIndexed
        out.add(VideoQualityOption(finalLabel, url))
    }
    return out.sortedWith(compareByDescending { videoQualityRank(it.label, it.url) })
}

/**
 * C15: 根据用户设置的默认清晰度与当前网络类型匹配最佳可用清晰度：
 * - 自动：Wi-Fi 下优先最高清晰度（原画/4K/1080P），移动网络下优先高清（720P/高清/1080P）；
 * - 原画：优先最高清晰度；
 * - 高清：优先 720P / 高清 / 1080P；
 * - 标清：优先最低清晰度（标清）。
 */
internal fun pickPreferredVideoQuality(
    options: List<VideoQualityOption>,
    preference: VideoDefaultQuality,
    isWifi: Boolean,
): VideoQualityOption? {
    if (options.isEmpty()) return null
    val effective = if (preference == VideoDefaultQuality.Auto) {
        if (isWifi) VideoDefaultQuality.Original else VideoDefaultQuality.High
    } else {
        preference
    }
    return when (effective) {
        VideoDefaultQuality.Original, VideoDefaultQuality.Auto ->
            options.maxByOrNull { videoQualityRank(it.label, it.url) }
        VideoDefaultQuality.High -> {
            val priority = listOf(300, 200, 400, 600, 500, 100, 50)
            priority.firstNotNullOfOrNull { targetRank ->
                options.firstOrNull { videoQualityRank(it.label, it.url) == targetRank }
            } ?: options.firstOrNull()
        }
        VideoDefaultQuality.Standard ->
            options.minByOrNull { videoQualityRank(it.label, it.url) }
    }
}

internal fun applyPreferredVideoQuality(
    stream: ResolvedVideo.DirectStream,
    preference: VideoDefaultQuality,
    isWifi: Boolean,
): ResolvedVideo.DirectStream {
    if (stream.qualityOptions.isEmpty()) return stream
    val preferred = pickPreferredVideoQuality(stream.qualityOptions, preference, isWifi) ?: return stream
    val fallback = stream.qualityOptions.firstOrNull { it.url != preferred.url }?.url
        ?: stream.fallbackUrl.takeIf { it != preferred.url }.orEmpty()
    return stream.copy(
        url = preferred.url,
        fallbackUrl = fallback,
    )
}

private fun isWifiNetworkNow(): Boolean =
    platformNetworkType().equals("wifi", ignoreCase = true)

/**
 * 让当前正在播放的地址一定能出现在清晰度里，否则菜单会高亮错误的档位。
 * 优先把同一条流的条目替换成当前地址，其次补一条「当前」放在最前。
 */
internal fun mergeQualityOptionsWithCurrent(
    options: List<VideoQualityOption>,
    currentUrl: String,
): List<VideoQualityOption> {
    if (options.isEmpty()) return options
    val current = normalizeStreamHttps(currentUrl)
    if (options.any { it.url == current }) return options
    val currentPath = current.substringBefore('?')
    val samePathIndex = options.indexOfFirst { it.url.substringBefore('?') == currentPath }
    if (samePathIndex >= 0) {
        return options.toMutableList().also {
            it[samePathIndex] = it[samePathIndex].copy(url = current)
        }
    }
    val label = qualityLabelFromUrl(current) ?: "当前"
    return options.toMutableList().also { it.add(0, VideoQualityOption(label, current)) }
}

sealed interface ResolvedVideo {
    data class DirectStream(
        val url: String,
        val fallbackUrl: String = "",
        val referer: String = "",
        val title: String = "",
        val isLive: Boolean = false,
        val mimeTypeHint: String = "",
        /** 同一视频可用的清晰度，顺序保持接口返回的高到低。 */
        val qualityOptions: List<VideoQualityOption> = emptyList(),
    ) : ResolvedVideo

    data class WebPage(
        val url: String,
        val title: String = "",
    ) : ResolvedVideo

    data class LiveUnavailable(
        val message: String,
        val title: String = "",
        val webUrl: String = "",
    ) : ResolvedVideo
}

private val WeiboFidPattern = Regex("""\b(\d{4}:[0-9a-fA-F]{6,})\b""")
private val BiliBvidPattern = Regex("""\b(BV[0-9A-Za-z]{10})\b""")
private val VideoUrlExtPattern = Regex("""\.(?:mp4|m3u8|flv|mov|webm)(?:\?|$)""", RegexOption.IGNORE_CASE)

internal fun defaultRefererFor(url: String): String {
    val host = parseUrlHost(url)
    return when {
        host.contains("bilivideo") || host.contains("bilibili") -> "https://www.bilibili.com/"
        host == "upload.api.weibo.com" || host == "attachment.api.weibo.com" -> "https://api.weibo.com/chat/"
        host.contains("weibo") || host.contains("weibocdn") || host.contains("sina") -> "https://weibo.com/"
        else -> ""
    }
}

internal fun videoRequestHeaders(
    url: String,
    referer: String = "",
    cookie: String? = null,
): Map<String, String> = buildMap {
    put("User-Agent", Api.WEB_UA)
    val effectiveReferer = referer.ifBlank { defaultRefererFor(url) }
    if (effectiveReferer.isNotBlank()) put("Referer", effectiveReferer)
    val host = parseUrlHost(url).lowercase()
    if ((host == "upload.api.weibo.com" || host == "attachment.api.weibo.com") && !cookie.isNullOrBlank()) {
        put("Cookie", cookie)
    }
}

private fun videoCookieFor(url: String): String? {
    val host = parseUrlHost(url).lowercase()
    if (host != "upload.api.weibo.com" && host != "attachment.api.weibo.com") return null
    return if (App.isRepoReady()) {
        runCatching { App.repo.desktopCookieOrNull() ?: App.repo.cookie() }.getOrNull()
    } else {
        null
    }
}

internal fun isDirectVideoStream(url: String): Boolean {
    val lower = url.trim().lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
    if (VideoUrlExtPattern.containsMatchIn(lower)) return true
    if (lower.contains("f.video.weibocdn.com") || lower.contains("live.video.weibocdn.com")) return true
    if (lower.contains("upload.api.weibo.com/2/mss/msget")) return true
    return false
}

internal fun isM3u8Stream(url: String): Boolean {
    val lower = url.trim().lowercase()
    return lower.substringBefore('?').substringBefore('#').endsWith(".m3u8") ||
        lower.contains("type=m3u8") ||
        lower.contains("format=m3u8")
}

internal fun isSniffableMediaUrl(url: String): Boolean = isDirectVideoStream(url) || isM3u8Stream(url)

internal fun extractWeiboVideoFid(raw: String): String? {
    val decoded = runCatching { urlDecode(raw) }.getOrDefault(raw)
    return WeiboFidPattern.find(decoded)?.groupValues?.getOrNull(1)
        ?: WeiboFidPattern.find(raw)?.groupValues?.getOrNull(1)
}

internal fun extractBilibiliBvid(raw: String): String? =
    BiliBvidPattern.find(raw)?.groupValues?.getOrNull(1)

internal fun extractHtmlVideoUrl(html: String, baseUrl: String): String? {
    val patterns = listOf(
        Regex("""["'](https?:\\?/\\?/[^"'\s<>]+\.mp4[^"'\s<>]*)["']""", RegexOption.IGNORE_CASE),
        Regex("""["'](https?:\\?/\\?/[^"'\s<>]+\.m3u8[^"'\s<>]*)["']""", RegexOption.IGNORE_CASE),
        Regex("""<video[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<source[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
    )
    for (p in patterns) {
        val m = p.find(html)?.groupValues?.getOrNull(1) ?: continue
        val cleaned = m.replace("\\/", "/").replace("&amp;", "&").trim()
        val resolved = resolveRelativeUrl(baseUrl, cleaned)
        if (resolved.startsWith("http://", true) || resolved.startsWith("https://", true)) {
            return resolved
        }
    }
    return null
}

private fun normalizeStreamHttps(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    val absolute = if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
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

private fun collectUniqueHttpUrls(vararg rawCandidates: String?): List<String> {
    val out = ArrayList<String>()
    val seen = HashSet<String>()
    for (raw in rawCandidates) {
        val candidate = normalizeStreamHttps(raw.orEmpty())
        if ((candidate.startsWith("http://", true) || candidate.startsWith("https://", true)) &&
            !candidate.contains("wblive-out.api.weibo.com/2/wblive/room/play", ignoreCase = true) &&
            seen.add(candidate)
        ) {
            out.add(candidate)
        }
    }
    return out
}

private fun playbackListQualityCandidates(arr: com.cobo.app.json.JSONArray?): List<Pair<String?, String>> {
    if (arr == null) return emptyList()
    val out = ArrayList<Pair<String?, String>>()
    for (i in 0 until arr.length()) {
        val entry = arr.optJSONObject(i) ?: continue
        val play = entry.optJSONObject("play_info") ?: entry
        val url = play.optString("url").trim()
        if (url.isBlank()) continue
        val desc = play.optString("quality_desc")
            .ifBlank { play.optString("quality_label") }
            .ifBlank { play.optString("label") }
        val inferred = desc.takeIf { it.isNotBlank() }?.let { qualityLabelFromKey(it) ?: it }
            ?: play.optInt("height", 0).takeIf { it > 0 }?.let { h ->
                when {
                    h >= 2160 -> "4K"
                    h >= 1080 -> "1080P"
                    h >= 720 -> "720P"
                    h >= 480 -> "高清"
                    else -> "标清"
                }
            }
            ?: qualityLabelFromUrl(url)
        out.add(inferred to url)
    }
    return out
}

private fun playbackListUrls(arr: com.cobo.app.json.JSONArray?): List<String> {
    if (arr == null) return emptyList()
    val mp4s = ArrayList<String>()
    val others = ArrayList<String>()
    for (i in 0 until arr.length()) {
        val entry = arr.optJSONObject(i) ?: continue
        val play = entry.optJSONObject("play_info") ?: entry
        val url = play.optString("url").trim()
        if (url.isBlank()) continue
        val mime = play.optString("mime")
        if (mime.contains("mp4", ignoreCase = true) || url.contains(".mp4", ignoreCase = true)) {
            mp4s.add(url)
        } else {
            others.add(url)
        }
    }
    return mp4s + others
}

internal fun parseWeiboLiveRoomJson(root: JSONObject, fallbackUrl: String = ""): ResolvedVideo? {
    val defaultWebUrl = when {
        fallbackUrl.startsWith("http://", true) || fallbackUrl.startsWith("https://", true) -> fallbackUrl
        fallbackUrl.isNotBlank() -> "https://weibo.com/l/wblive/m/show/$fallbackUrl"
        else -> ""
    }
    val code = root.optInt("code", -1)
    val errorCode = root.optInt("error_code", 0)
    val msg = root.optString("msg")
    if (errorCode == 27401 ||
        (code != -1 &&
            code != 100000 &&
            msg.contains("LiveRoom", ignoreCase = true) &&
            msg.contains("not exists", ignoreCase = true))
    ) {
        return ResolvedVideo.LiveUnavailable(
            message = "该直播已结束或直播间已关闭",
            webUrl = defaultWebUrl,
        )
    }
    if (errorCode != 0 || (code != -1 && code != 100000)) return null
    val data = root.optJSONObject("data") ?: return null
    val item = data.optJSONObject("item") ?: data
    val userInfo = data.optJSONObject("user_info")
        ?: data.optJSONObject("anchor_info")
        ?: item.optJSONObject("user_info")
    val screenName = userInfo?.optString("screen_name").orEmpty()
        .ifBlank { userInfo?.optString("name").orEmpty() }
    val title = item.optString("title")
        .ifBlank { item.optString("desc") }
        .ifBlank { data.optString("title") }
        .ifBlank { data.optString("desc") }
        .ifBlank { if (screenName.isNotBlank()) "${screenName}的直播" else "" }
    val status = item.optInt("status", -1).takeIf { it >= 0 }
        ?: item.optInt("live_status", -1).takeIf { it >= 0 }
        ?: data.optInt("status", -1).takeIf { it >= 0 }
        ?: data.optInt("live_status", -1)

    val streamInfo = item.optJSONObject("stream_info") ?: data.optJSONObject("stream_info")
    val pull = streamInfo?.optJSONObject("pull")
    val streamReplayObj = streamInfo?.optJSONObject("replay_url")
    val itemReplayObj = item.optJSONObject("replay_url")
    val replayInfo = item.optJSONObject("replay_info") ?: data.optJSONObject("replay_info")

    val replayCandidates = collectUniqueHttpUrls(
        item.optString("replay_origin_url"),
        data.optString("replay_origin_url"),
        streamReplayObj?.optString("origin"),
        streamReplayObj?.optString("hd"),
        streamReplayObj?.optString("ld"),
        streamReplayObj?.optString("hls"),
        streamReplayObj?.optString("url"),
        if (streamReplayObj == null) streamInfo?.optString("replay_url") else null,
        streamInfo?.optString("replay_origin_url"),
        streamInfo?.optString("replay_hd"),
        streamInfo?.optString("replay_ld"),
        item.optString("replay_hd"),
        data.optString("replay_hd"),
        itemReplayObj?.optString("origin"),
        itemReplayObj?.optString("hd"),
        itemReplayObj?.optString("ld"),
        itemReplayObj?.optString("hls"),
        itemReplayObj?.optString("url"),
        if (itemReplayObj == null) item.optString("replay_url") else null,
        item.optString("replay_hd_url"),
        item.optString("replay_ld"),
        data.optString("replay_ld"),
        item.optString("replay_ld_url"),
        replayInfo?.optString("replay_origin_url"),
        replayInfo?.optString("replay_hd"),
        replayInfo?.optString("replay_ld"),
        replayInfo?.optString("url"),
        replayInfo?.optString("hls"),
        *playbackListUrls(item.optJSONArray("playback_list")).toTypedArray(),
        *playbackListUrls(streamInfo?.optJSONArray("playback_list")).toTypedArray(),
        *playbackListUrls(data.optJSONArray("playback_list")).toTypedArray(),
    )

    val liveCandidates = collectUniqueHttpUrls(
        pull?.optString("live_origin_hls_url"),
        item.optString("live_origin_hls_url"),
        pull?.optString("live_hd_hls_url"),
        pull?.optString("live_ld_hls_url"),
        pull?.optString("live_hls"),
        item.optString("live_hd"),
        item.optString("live_ld"),
        pull?.optString("live_origin_flv_url"),
        item.optString("live_origin_flv_url"),
        pull?.optString("live_flv"),
        item.optString("hls"),
        data.optString("hls"),
    )

    if (replayCandidates.isNotEmpty()) {
        return ResolvedVideo.DirectStream(
            url = replayCandidates.first(),
            fallbackUrl = replayCandidates.getOrNull(1) ?: liveCandidates.firstOrNull().orEmpty(),
            referer = "https://weibo.com/",
            title = title,
            isLive = false,
            qualityOptions = buildQualityOptions(replayCandidates.map { null to it }),
        )
    }
    if (liveCandidates.isNotEmpty() && (status == 1 || status < 0)) {
        return ResolvedVideo.DirectStream(
            url = liveCandidates.first(),
            fallbackUrl = liveCandidates.getOrNull(1).orEmpty(),
            referer = "https://weibo.com/",
            title = title,
            isLive = true,
            qualityOptions = buildQualityOptions(liveCandidates.map { null to it }),
        )
    }

    val limitType = item.optJSONObject("watch_limit_info")?.optInt("type", 0)
        ?: data.optJSONObject("watch_limit_info")?.optInt("type", 0)
        ?: 0
    if (limitType > 0) {
        return ResolvedVideo.LiveUnavailable(
            message = "该直播需在微博官方客户端观看",
            title = title,
            webUrl = defaultWebUrl,
        )
    }
    if (status == 0) {
        return ResolvedVideo.LiveUnavailable(
            message = "直播未开始",
            title = title,
            webUrl = defaultWebUrl,
        )
    }
    if (status >= 2) {
        return ResolvedVideo.LiveUnavailable(
            message = "直播已结束，暂无回放",
            title = title,
            webUrl = defaultWebUrl,
        )
    }
    return null
}

internal fun classifyProbedStreamMedia(
    stream: ResolvedVideo.DirectStream,
    code: Int,
    contentType: String,
    bodyBytes: ByteArray,
    fullPlaylistText: String? = null,
): ResolvedVideo.DirectStream? {
    if (code == 403 || code == 404 || code == 410 || code >= 500) return null
    val text = fullPlaylistText ?: bodyBytes.decodeToString()
    val trimmed = text.trimStart()
    val lowerCt = contentType.lowercase()
    if (lowerCt.contains("text/html") ||
        lowerCt.contains("application/json") ||
        trimmed.startsWith("<!doctype", ignoreCase = true) ||
        trimmed.startsWith("<html", ignoreCase = true) ||
        trimmed.startsWith("{")
    ) {
        return null
    }
    if (trimmed.startsWith("#EXTM3U", ignoreCase = true) ||
        lowerCt.contains("mpegurl") ||
        isM3u8Stream(stream.url)
    ) {
        val isMaster = text.contains("#EXT-X-STREAM-INF:", ignoreCase = true)
        val isVod = text.contains("#EXT-X-ENDLIST", ignoreCase = true) ||
            text.contains("#EXT-X-PLAYLIST-TYPE:VOD", ignoreCase = true)
        val inferredLive = when {
            isMaster -> stream.isLive
            isVod -> false
            trimmed.startsWith("#EXTM3U", ignoreCase = true) -> true
            else -> stream.isLive
        }
        return stream.copy(
            isLive = inferredLive,
            mimeTypeHint = "application/x-mpegURL",
        )
    }
    if ((bodyBytes.size >= 8 &&
            bodyBytes[4] == 'f'.code.toByte() &&
            bodyBytes[5] == 't'.code.toByte() &&
            bodyBytes[6] == 'y'.code.toByte() &&
            bodyBytes[7] == 'p'.code.toByte()) ||
        lowerCt.contains("video/mp4")
    ) {
        return stream.copy(isLive = false, mimeTypeHint = "video/mp4")
    }
    if ((bodyBytes.size >= 3 &&
            bodyBytes[0] == 'F'.code.toByte() &&
            bodyBytes[1] == 'L'.code.toByte() &&
            bodyBytes[2] == 'V'.code.toByte()) ||
        lowerCt.contains("video/x-flv")
    ) {
        return stream.copy(mimeTypeHint = "video/x-flv")
    }
    return stream
}

private suspend fun probeStreamMedia(stream: ResolvedVideo.DirectStream): ResolvedVideo.DirectStream? {
    if (!stream.url.startsWith("http://", true) && !stream.url.startsWith("https://", true)) {
        return stream
    }
    val headers = videoRequestHeaders(
        url = stream.url,
        referer = stream.referer,
        cookie = videoCookieFor(stream.url),
    )
    val resp = runCatching {
        PlatformHttp.getPrefix(stream.url, headers, maxBytes = 4096)
    }.getOrNull() ?: return stream

    val contentType = resp.header("Content-Type").orEmpty()
    val initialText = resp.bodyBytes.decodeToString()
    val looksLikeM3u8 = initialText.trimStart().startsWith("#EXTM3U", ignoreCase = true) ||
        contentType.contains("mpegurl", ignoreCase = true) ||
        isM3u8Stream(stream.url)
    var fullPlaylistText: String? = null
    if (looksLikeM3u8 &&
        !initialText.contains("#EXT-X-ENDLIST", ignoreCase = true) &&
        !initialText.contains("#EXT-X-PLAYLIST-TYPE:VOD", ignoreCase = true) &&
        resp.bodyBytes.size >= 4096
    ) {
        val fullResp = runCatching {
            PlatformHttp.getPrefix(stream.url, headers, maxBytes = 512 * 1024)
        }.getOrNull()
        if (fullResp != null && fullResp.code in 200..299 && fullResp.bodyBytes.isNotEmpty()) {
            fullPlaylistText = fullResp.bodyBytes.decodeToString()
        }
    }
    return classifyProbedStreamMedia(
        stream = stream,
        code = resp.code,
        contentType = contentType,
        bodyBytes = resp.bodyBytes,
        fullPlaylistText = fullPlaylistText,
    )
}

internal fun extractSignedUrlExpireEpochSec(url: String): Long? {
    if (url.startsWith("file:", ignoreCase = true)) return null
    val patterns = listOf(
        Regex("""[?&]Expires=(\d{9,13})\b""", RegexOption.IGNORE_CASE),
        Regex("""[?&]exp=(\d{9,13})\b""", RegexOption.IGNORE_CASE),
        Regex("""[?&]deadline=(\d{9,13})\b""", RegexOption.IGNORE_CASE),
    )
    for (p in patterns) {
        val v = p.find(url)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (v != null && v > 0L) {
            return if (v > 9_999_999_999L) v / 1000L else v
        }
    }
    return null
}

internal fun isSignedVideoUrlExpired(
    url: String,
    nowEpochSec: Long = currentTimeMillis() / 1000L,
): Boolean {
    val exp = extractSignedUrlExpireEpochSec(url) ?: return false
    return exp <= nowEpochSec + 30L
}

internal fun canRefreshVideoSource(fid: String, statusId: String, isLive: Boolean): Boolean =
    fid.isNotBlank() || statusId.isNotBlank() || isLive

internal fun shouldRefreshDirectStreamBeforePlay(
    url: String,
    fid: String = "",
    statusId: String = "",
    isLive: Boolean = false,
    nowEpochSec: Long = currentTimeMillis() / 1000L,
): Boolean = isSignedVideoUrlExpired(url, nowEpochSec) && canRefreshVideoSource(fid, statusId, isLive)

internal fun shouldAttemptStreamRefreshOnError(
    errorCount: Int,
    fid: String,
    statusId: String,
    isLive: Boolean,
): Boolean = errorCount <= 1 && canRefreshVideoSource(fid, statusId, isLive)

internal fun shouldKeepVideoScreenOn(isPlaying: Boolean, isBuffering: Boolean): Boolean =
    isPlaying || isBuffering

internal fun videoStreamPathKey(url: String): String =
    com.cobo.app.platform.parseUrlPath(url).ifBlank { url.substringBefore('?').substringBefore('#') }

internal fun pickRefreshedVideoFromStatus(
    status: Status,
    oldUrl: String = "",
    fid: String = "",
): ResolvedVideo.DirectStream? {
    val all = buildList {
        status.video?.let {
            if (it.url.isNotBlank()) add(Triple(it.url, it.fid, ResolvedVideo.DirectStream(it.url, referer = defaultRefererFor(it.url), title = it.title, isLive = it.isLive)))
        }
        status.pics.forEach { pic ->
            if (pic.videoUrl.isNotBlank()) {
                add(Triple(pic.videoUrl, pic.videoFid, ResolvedVideo.DirectStream(pic.videoUrl, referer = defaultRefererFor(pic.videoUrl), title = pic.videoTitle, isLive = false)))
            }
        }
        status.retweeted?.video?.let {
            if (it.url.isNotBlank()) add(Triple(it.url, it.fid, ResolvedVideo.DirectStream(it.url, referer = defaultRefererFor(it.url), title = it.title, isLive = it.isLive)))
        }
        status.retweeted?.pics?.forEach { pic ->
            if (pic.videoUrl.isNotBlank()) {
                add(Triple(pic.videoUrl, pic.videoFid, ResolvedVideo.DirectStream(pic.videoUrl, referer = defaultRefererFor(pic.videoUrl), title = pic.videoTitle, isLive = false)))
            }
        }
    }.filter { isDirectVideoStream(it.first) }
    if (all.isEmpty()) return null
    if (fid.isNotBlank()) {
        all.firstOrNull { it.second == fid }?.let { return it.third }
    }
    if (oldUrl.isNotBlank()) {
        val targetPath = videoStreamPathKey(oldUrl)
        all.firstOrNull { videoStreamPathKey(it.first) == targetPath }?.let { return it.third }
        return if (all.size == 1) all.first().third else null
    }
    return all.first().third
}

private suspend fun resolveWeiboFid(fid: String, probe: Boolean = true): ResolvedVideo? {
    val cookie = App.repo.desktopCookieOrNull() ?: App.repo.cookie()
    val mobileCookie = App.repo.cookie()
    val payload = JSONObject()
        .put("Component_Play_Playinfo", JSONObject().put("oid", fid))
        .toString()

    suspend fun parseComponent(url: String, ua: String, referer: String, origin: String, ck: String?): ResolvedVideo? {
        val headers = buildMap {
            put("User-Agent", ua)
            put("Referer", referer)
            put("Origin", origin)
            put("X-Requested-With", "XMLHttpRequest")
            if (!ck.isNullOrBlank()) put("Cookie", ck)
        }
        val resp = runCatching { PlatformHttp.postForm(url, mapOf("data" to payload), headers) }.getOrNull() ?: return null
        val root = runCatching { JSONObject(resp.bodyText) }.getOrNull() ?: return null
        val info = root.optJSONObject("data")?.optJSONObject("Component_Play_Playinfo") ?: return null
        val liveIdFromPlay = info.optString("live_id").takeIf { it.isNotBlank() }
            ?: info.optJSONObject("live_info")?.optString("live_id")?.takeIf { it.isNotBlank() }
        if (liveIdFromPlay != null) {
            resolveWeiboLive(liveIdFromPlay)?.takeIf { it is ResolvedVideo.DirectStream }?.let { return it }
        }
        val title = info.optString("title")
        val urls = info.optJSONObject("urls")
        val rawUrls = ArrayList<String>()
        val keyedCandidates = ArrayList<Pair<String?, String>>()
        if (urls != null) {
            for (k in urls.keys()) {
                val value = urls.optString(k)
                rawUrls.add(value)
                keyedCandidates.add(qualityLabelFromKey(k) to value)
            }
        }
        val preferred = collectUniqueHttpUrls(
            *rawUrls.toTypedArray(),
            info.optString("replay_origin_url"),
            info.optString("replay_hd"),
            info.optString("replay_ld"),
            *playbackListUrls(info.optJSONArray("playback_list")).toTypedArray(),
            info.optString("stream_url_hd"),
            info.optString("stream_url"),
        )
        val best = preferred.firstOrNull() ?: return null
        val fallback = preferred.getOrNull(1).orEmpty()
        val liveStatus = info.optInt("live_status", -1)
        val isLivePlay = (info.optInt("is_live", 0) == 1 ||
            info.optBoolean("is_live", false) ||
            info.optString("object_type").equals("live", ignoreCase = true)) &&
            liveStatus != 3 &&
            info.optString("replay_hd").isBlank() &&
            info.optString("replay_origin_url").isBlank()
        val options = buildQualityOptions(
            keyedCandidates +
                playbackListQualityCandidates(info.optJSONArray("playback_list")) +
                listOf(
                    "原画" to info.optString("replay_origin_url"),
                    "高清" to info.optString("replay_hd"),
                    "标清" to info.optString("replay_ld"),
                    "高清" to info.optString("stream_url_hd"),
                    null to info.optString("stream_url"),
                ) +
                preferred.map { null to it },
        )
        val raw = applyPreferredVideoQuality(
            stream = ResolvedVideo.DirectStream(
                url = best,
                fallbackUrl = fallback,
                referer = "https://weibo.com/",
                title = title,
                isLive = isLivePlay,
                qualityOptions = options,
            ),
            preference = App.settings.videoDefaultQuality,
            isWifi = isWifiNetworkNow(),
        )
        if (!probe) return raw
        return probeStreamMedia(raw) ?: raw.fallbackUrl.takeIf { it.isNotBlank() }?.let {
            probeStreamMedia(raw.copy(url = it, fallbackUrl = ""))
        }
    }

    parseComponent(
        url = "https://weibo.com/tv/api/component?page=${urlEncode("/tv/show/$fid")}",
        ua = Api.DESKTOP_UA,
        referer = "https://weibo.com/tv/show/$fid",
        origin = "https://weibo.com",
        ck = cookie,
    )?.let { return it }

    parseComponent(
        url = "https://h5.video.weibo.com/api/component?page=${urlEncode("/show/$fid")}",
        ua = Api.WEB_UA,
        referer = "https://h5.video.weibo.com/show/$fid",
        origin = "https://h5.video.weibo.com",
        ck = mobileCookie,
    )?.let { return it }

    val objResp = runCatching {
        val objHeaders = buildMap {
            put("User-Agent", Api.WEB_UA)
            put("Referer", "https://m.weibo.cn/")
            if (!mobileCookie.isNullOrBlank()) put("Cookie", mobileCookie)
        }
        PlatformHttp.get("https://m.weibo.cn/s/video/object?object_id=${urlEncode(fid)}", objHeaders)
    }.getOrNull()
    val objRoot = objResp?.let { runCatching { JSONObject(it.bodyText) }.getOrNull() }
    val obj = objRoot?.optJSONObject("data")?.optJSONObject("object")
    if (obj != null) {
        val objLiveId = obj.optString("live_id").takeIf { it.isNotBlank() }
        if (objLiveId != null) {
            resolveWeiboLive(objLiveId)?.takeIf { it is ResolvedVideo.DirectStream }?.let { return it }
        }
        val stream = obj.optJSONObject("stream")
        val candidates = collectUniqueHttpUrls(
            stream?.optString("hd_url"),
            stream?.optString("url"),
            stream?.optString("ld_url"),
        )
        val best = candidates.firstOrNull()
        if (best != null) {
            val isLiveObj = obj.optString("object_type").equals("live", ignoreCase = true) ||
                stream?.optInt("live_status", -1) == 1
            val options = buildQualityOptions(
                listOf(
                    "高清" to stream?.optString("hd_url").orEmpty(),
                    null to stream?.optString("url").orEmpty(),
                    "标清" to stream?.optString("ld_url").orEmpty(),
                ) + candidates.map { null to it },
            )
            val raw = applyPreferredVideoQuality(
                stream = ResolvedVideo.DirectStream(
                    url = best,
                    fallbackUrl = candidates.getOrNull(1).orEmpty(),
                    referer = "https://m.weibo.cn/",
                    title = obj.optString("summary"),
                    isLive = isLiveObj,
                    qualityOptions = options,
                ),
                preference = App.settings.videoDefaultQuality,
                isWifi = isWifiNetworkNow(),
            )
            if (!probe) return raw
            return probeStreamMedia(raw) ?: raw
        }
    }
    return null
}

private suspend fun resolveWeiboLive(rawUrl: String): ResolvedVideo? {
    val liveId = extractWeiboLiveId(rawUrl) ?: return null
    val encodedId = urlEncode(liveId)
    val desktopCookie = App.repo.desktopCookieOrNull() ?: App.repo.cookie()
    val mobileCookie = App.repo.cookie()
    var unavailableFallback: ResolvedVideo.LiveUnavailable? = null

    suspend fun verifyCandidateStream(stream: ResolvedVideo.DirectStream): ResolvedVideo.DirectStream? {
        probeStreamMedia(stream)?.let { return it }
        if (stream.fallbackUrl.isNotBlank() && stream.fallbackUrl != stream.url) {
            val fallbackLooksReplay = !stream.isLive ||
                stream.fallbackUrl.contains("replay", ignoreCase = true) ||
                stream.fallbackUrl.endsWith(".mp4", ignoreCase = true)
            probeStreamMedia(
                stream.copy(
                    url = stream.fallbackUrl,
                    fallbackUrl = "",
                    isLive = if (fallbackLooksReplay) false else stream.isLive,
                ),
            )?.let { return it }
        }
        return null
    }

    val roomEndpoints = listOf(
        Triple(
            "https://weibo.com/l/!/2/wblive/room/show_pc_live.json?live_id=$encodedId",
            Api.DESKTOP_UA,
            "https://weibo.com/l/wblive/p/show/$encodedId" to desktopCookie,
        ),
        Triple(
            "https://weibo.com/l/pc/anchor/live?live_id=$encodedId",
            Api.WEB_UA,
            "https://weibo.com/l/wblive/m/show/$encodedId" to (mobileCookie ?: desktopCookie),
        ),
    )

    for ((endpoint, ua, refAndCookie) in roomEndpoints) {
        val (referer, ck) = refAndCookie
        val headers = buildMap {
            put("User-Agent", ua)
            put("Referer", referer)
            put("X-Requested-With", "XMLHttpRequest")
            if (!ck.isNullOrBlank()) put("Cookie", ck)
        }
        val resp = runCatching { PlatformHttp.get(endpoint, headers) }.getOrNull() ?: continue
        val root = runCatching { JSONObject(resp.bodyText) }.getOrNull() ?: continue
        when (val parsed = parseWeiboLiveRoomJson(root, rawUrl)) {
            is ResolvedVideo.DirectStream -> verifyCandidateStream(
                applyPreferredVideoQuality(parsed, App.settings.videoDefaultQuality, isWifiNetworkNow()),
            )?.let { return it }
            is ResolvedVideo.LiveUnavailable -> if (unavailableFallback == null) unavailableFallback = parsed
            else -> Unit
        }
    }

    // 兜底调 room/play（即便 show_pc_live 报错，公开回放往往仍能 302 跳转到 live.video.weibocdn.com 直链）。
    val playHeaders = buildMap {
        put("User-Agent", Api.WEB_UA)
        put("Referer", "https://weibo.com/")
        if (!mobileCookie.isNullOrBlank()) put("Cookie", mobileCookie)
    }
    val playResp = runCatching {
        PlatformHttp.get(
            "https://wblive-out.api.weibo.com/2/wblive/room/play?id=$encodedId",
            headers = playHeaders,
            followRedirects = false,
        )
    }.getOrNull()
    if (playResp != null) {
        val loc = normalizeStreamHttps(playResp.location.orEmpty())
        if (loc.startsWith("http://", true) || loc.startsWith("https://", true)) {
            val candidate = ResolvedVideo.DirectStream(
                url = loc,
                referer = "https://weibo.com/",
                isLive = false,
            )
            probeStreamMedia(candidate)?.let { return it }
        }
        if (playResp.isSuccessful && playResp.bodyText.trimStart().startsWith("{")) {
            val root = runCatching { JSONObject(playResp.bodyText) }.getOrNull()
            val media = root?.optJSONObject("media_info") ?: root
            if (media != null) {
                val replays = collectUniqueHttpUrls(
                    media.optString("replay_origin_url"),
                    media.optString("replay_hd"),
                    media.optString("replay_ld"),
                )
                val lives = collectUniqueHttpUrls(
                    media.optString("live_hd"),
                    media.optString("live_ld"),
                    media.optString("stream_url_hd"),
                    media.optString("stream_url"),
                )
                val isReplay = replays.isNotEmpty() ||
                    media.optInt("live_status", -1) == 3 ||
                    media.optInt("real_status", -1) == 3
                val primaryList = if (replays.isNotEmpty()) replays else lives
                val first = primaryList.firstOrNull()
                if (first != null) {
                    val candidate = ResolvedVideo.DirectStream(
                        url = first,
                        fallbackUrl = primaryList.getOrNull(1).orEmpty(),
                        referer = "https://weibo.com/",
                        isLive = !isReplay,
                    )
                    verifyCandidateStream(candidate)?.let { return it }
                }
            }
        }
    }

    return unavailableFallback
}

private suspend fun resolveBilibiliVideo(bvid: String): ResolvedVideo? {
    val headers = mapOf(
        "User-Agent" to Api.DESKTOP_UA,
        "Referer" to "https://www.bilibili.com/video/$bvid",
    )
    val viewResp = runCatching {
        PlatformHttp.get("https://api.bilibili.com/x/web-interface/view?bvid=$bvid", headers)
    }.getOrNull() ?: return null
    val viewRoot = runCatching { JSONObject(viewResp.bodyText) }.getOrNull() ?: return null
    val data = viewRoot.optJSONObject("data") ?: return null
    val cid = data.optLong("cid")
    val title = data.optString("title")
    if (cid <= 0L) return null
    val playResp = runCatching {
        PlatformHttp.get(
            "https://api.bilibili.com/x/player/playurl?bvid=$bvid&cid=$cid&qn=64&fnval=1&platform=html5&high_quality=1",
            headers,
        )
    }.getOrNull() ?: return null
    val playRoot = runCatching { JSONObject(playResp.bodyText) }.getOrNull() ?: return null
    val durl = playRoot.optJSONObject("data")?.optJSONArray("durl") ?: return null
    val streamUrl = durl.optJSONObject(0)?.optString("url").orEmpty()
    if (streamUrl.isBlank()) return null
    return ResolvedVideo.DirectStream(
        url = streamUrl,
        referer = "https://www.bilibili.com/",
        title = title,
        isLive = false,
    )
}

suspend fun refreshPlayableVideo(
    url: String,
    fid: String = "",
    statusId: String = "",
    isLive: Boolean = false,
    probe: Boolean = true,
): ResolvedVideo? = withContext(ioDispatcher) {
    if (isLive || (!isDirectVideoStream(url) && !isM3u8Stream(url) && isWeiboLiveLink(url))) {
        resolveWeiboLive(url)?.takeIf { it is ResolvedVideo.DirectStream }?.let { return@withContext it }
    }
    val effectiveFid = fid.ifBlank { extractWeiboVideoFid(url).orEmpty() }
    if (effectiveFid.isNotBlank()) {
        resolveWeiboFid(effectiveFid, probe = probe)?.let { return@withContext it }
    }
    if (statusId.isNotBlank()) {
        val status = runCatching { App.repo.detail(statusId, force = true) }.getOrNull()
        if (status != null) {
            pickRefreshedVideoFromStatus(status)?.let { refreshed ->
                return@withContext if (probe) probeStreamMedia(refreshed) ?: refreshed else refreshed
            }
            val statusFid = status.video?.fid.orEmpty()
            if (statusFid.isNotBlank() && statusFid != effectiveFid) {
                resolveWeiboFid(statusFid, probe = probe)?.let { return@withContext it }
            }
        }
    }
    null
}

/**
 * 直链播放时接口只返回一条流，按 fid / 微博 ID 再拉一次完整列表补上清晰度，
 * 跳过冗余 CDN 探针请求以缩短起播前匹配耗时，播放地址本身保持不变。
 */
internal suspend fun enrichDirectStreamQuality(
    base: ResolvedVideo.DirectStream,
    fid: String,
    statusId: String,
): ResolvedVideo.DirectStream? {
    if (fid.isBlank() && statusId.isBlank()) return null
    val resolved = runCatching {
        refreshPlayableVideo(base.url, fid, statusId, base.isLive, probe = false)
    }.getOrNull() as? ResolvedVideo.DirectStream ?: return null
    if (resolved.qualityOptions.size < 2) return null
    return resolved.copy(
        url = base.url,
        fallbackUrl = base.fallbackUrl.ifBlank {
            resolved.qualityOptions.firstOrNull { it.url != base.url }?.url.orEmpty()
        },
        qualityOptions = mergeQualityOptionsWithCurrent(resolved.qualityOptions, base.url),
    )
}

internal data class EnrichedQualityDecision(
    val stream: ResolvedVideo.DirectStream,
    val switched: Boolean,
    val switchedLabel: String?,
)

/**
 * C15: 直链视频后台补齐清晰度列表后的策略决策：
 * - 默认清晰度为「自动」时延续当前播放流，仅补齐菜单，避免中途热切打断流畅体验；
 * - 默认清晰度为固定档位（原画/高清/标清）且允许自动切换时，命中不同地址则切换到目标画质，
 *   保留已知可用的当前直链作为首选回落源，并返回切换提示标签。
 */
internal fun resolveEnrichedDirectStreamUpdate(
    current: ResolvedVideo.DirectStream,
    enriched: ResolvedVideo.DirectStream,
    preference: VideoDefaultQuality,
    isWifi: Boolean,
    allowAutoSwitch: Boolean,
): EnrichedQualityDecision {
    if (!allowAutoSwitch || preference == VideoDefaultQuality.Auto) {
        return EnrichedQualityDecision(
            stream = mergeQualityOptionsOnly(current, enriched),
            switched = false,
            switchedLabel = null,
        )
    }
    val preferred = applyPreferredVideoQuality(enriched, preference, isWifi)
    if (preferred.url == current.url) {
        return EnrichedQualityDecision(
            stream = mergeQualityOptionsOnly(current, enriched),
            switched = false,
            switchedLabel = null,
        )
    }
    val label = preferred.qualityOptions.firstOrNull { it.url == preferred.url }?.label
        ?: qualityLabelFromUrl(preferred.url)
        ?: preference.label
    val mergedOptions = mergeQualityOptionsWithCurrent(preferred.qualityOptions, current.url)
    return EnrichedQualityDecision(
        stream = preferred.copy(
            fallbackUrl = current.url,
            title = preferred.title.ifBlank { current.title },
            qualityOptions = mergedOptions,
        ),
        switched = true,
        switchedLabel = label,
    )
}

internal const val FeedPreviewQualityResolveTimeoutMs = 1500L

/** 判断信息流预览在起播前是否需要先按「视频默认清晰度」拉取清晰度列表。 */
internal fun shouldResolveFeedPreviewQuality(
    applyDefaultQuality: Boolean,
    preference: VideoDefaultQuality,
    fid: String,
    statusId: String,
): Boolean = applyDefaultQuality &&
    preference != VideoDefaultQuality.Auto &&
    canRefreshVideoSource(fid, statusId, isLive = false)

/**
 * 开启「预览应用默认清晰度」时，在信息流预览起播前限时匹配目标清晰度；
 * 超时或失败时自动回落到原始直链，避免预览长时间无法出画。
 */
internal suspend fun resolveFeedPreviewDirectStream(
    base: ResolvedVideo.DirectStream,
    preference: VideoDefaultQuality,
    isWifi: Boolean = true,
    timeoutMs: Long = FeedPreviewQualityResolveTimeoutMs,
    enrich: suspend () -> ResolvedVideo.DirectStream?,
): ResolvedVideo.DirectStream {
    if (preference == VideoDefaultQuality.Auto) return base
    val enriched = withTimeoutOrNull(timeoutMs) { enrich() }
        ?: return base
    if (enriched.qualityOptions.size < 2) return base
    val preferred = applyPreferredVideoQuality(enriched, preference, isWifi)
    val mergedOptions = mergeQualityOptionsWithCurrent(preferred.qualityOptions, base.url)
    return if (preferred.url != base.url) {
        preferred.copy(
            fallbackUrl = base.url,
            title = preferred.title.ifBlank { base.title },
            qualityOptions = mergedOptions,
        )
    } else {
        preferred.copy(
            title = preferred.title.ifBlank { base.title },
            qualityOptions = mergedOptions,
        )
    }
}

internal fun mergeQualityOptionsOnly(
    current: ResolvedVideo.DirectStream,
    enriched: ResolvedVideo.DirectStream,
): ResolvedVideo.DirectStream = current.copy(
    fallbackUrl = current.fallbackUrl.ifBlank {
        enriched.qualityOptions.firstOrNull { it.url != current.url }?.url.orEmpty()
    },
    title = current.title.ifBlank { enriched.title },
    qualityOptions = mergeQualityOptionsWithCurrent(enriched.qualityOptions, current.url),
)

suspend fun resolvePlayableVideo(
    rawUrl: String,
    isLive: Boolean = false,
    fid: String = "",
    statusId: String = "",
): ResolvedVideo = withContext(ioDispatcher) {
    val unwrapped = unwrapWeiboLink(rawUrl)
    val target = resolveWeiboLink(unwrapped) ?: unwrapped
    val normalizedTarget = normalizeStreamHttps(target).ifBlank { target }
    val liveId = extractWeiboLiveId(rawUrl) ?: extractWeiboLiveId(normalizedTarget)
    var liveUnavailable: ResolvedVideo.LiveUnavailable? = null
    if (isLive || (!isDirectVideoStream(normalizedTarget) && !isM3u8Stream(normalizedTarget) && (liveId != null || isWeiboLiveLink(normalizedTarget)))) {
        when (val liveRes = resolveWeiboLive(normalizedTarget.takeIf { extractWeiboLiveId(it) != null } ?: liveId ?: normalizedTarget)) {
            is ResolvedVideo.DirectStream -> return@withContext liveRes
            is ResolvedVideo.LiveUnavailable -> liveUnavailable = liveRes
            else -> Unit
        }
    }
    if (isDirectVideoStream(normalizedTarget) || isM3u8Stream(normalizedTarget)) {
        if (shouldRefreshDirectStreamBeforePlay(normalizedTarget, fid, statusId, isLive)) {
            refreshPlayableVideo(normalizedTarget, fid, statusId, isLive)?.let { return@withContext it }
        }
        val base = ResolvedVideo.DirectStream(
            url = normalizedTarget,
            referer = defaultRefererFor(normalizedTarget),
            isLive = isLive,
        )
        if (isLive || isM3u8Stream(normalizedTarget) || normalizedTarget.contains("live.video.weibocdn.com", ignoreCase = true)) {
            probeStreamMedia(base)?.let { return@withContext it }
        } else {
            return@withContext base
        }
    }
    val effectiveFid = fid.ifBlank { extractWeiboVideoFid(normalizedTarget).orEmpty() }
    if (effectiveFid.isNotBlank()) {
        resolveWeiboFid(effectiveFid)?.let { return@withContext it }
    }
    extractBilibiliBvid(normalizedTarget)?.let { bvid ->
        resolveBilibiliVideo(bvid)?.let { return@withContext it }
    }
    if (statusId.isNotBlank()) {
        val status = runCatching { App.repo.detail(statusId, force = true) }.getOrNull()
        if (status != null) {
            pickRefreshedVideoFromStatus(status)?.let { picked ->
                probeStreamMedia(picked)?.let { return@withContext it }
            }
            val refreshedFid = status.video?.fid.orEmpty()
            if (refreshedFid.isNotBlank() && refreshedFid != effectiveFid) {
                resolveWeiboFid(refreshedFid)?.let { return@withContext it }
            }
            val refreshedUrl = status.video?.url.orEmpty()
            if (refreshedUrl.isNotBlank() && refreshedUrl != normalizedTarget && isWeiboLiveLink(refreshedUrl)) {
                resolveWeiboLive(refreshedUrl)?.takeIf { it is ResolvedVideo.DirectStream }?.let { return@withContext it }
            }
        }
    }
    if (liveUnavailable != null) return@withContext liveUnavailable
    val finalUrl = runCatching { Api.resolveRedirect(normalizedTarget, App.repo.cookie()) }.getOrDefault(normalizedTarget)
    if (isDirectVideoStream(finalUrl) || isM3u8Stream(finalUrl)) {
        val base = ResolvedVideo.DirectStream(
            url = normalizeStreamHttps(finalUrl).ifBlank { finalUrl },
            referer = defaultRefererFor(finalUrl),
            isLive = isLive,
        )
        probeStreamMedia(base)?.let { return@withContext it }
    }
    extractWeiboVideoFid(finalUrl)?.let { resolvedFid ->
        resolveWeiboFid(resolvedFid)?.let { return@withContext it }
    }
    extractBilibiliBvid(finalUrl)?.let { bvid ->
        resolveBilibiliVideo(bvid)?.let { return@withContext it }
    }
    val html = runCatching {
        val cookie = App.repo.cookie()
        Api.getHtml(finalUrl, cookie, desktop = parseUrlHost(finalUrl).contains("weibo.com"))
    }.getOrNull()
    if (!html.isNullOrBlank()) {
        extractHtmlVideoUrl(html, finalUrl)?.let { extracted ->
            val base = ResolvedVideo.DirectStream(
                url = extracted,
                referer = defaultRefererFor(extracted).ifBlank { finalUrl },
                isLive = isLive,
            )
            probeStreamMedia(base)?.let { return@withContext it }
        }
    }
    ResolvedVideo.WebPage(url = finalUrl)
}

internal data class M3u8Playlist(
    val variantUrl: String? = null,
    val segments: List<String> = emptyList(),
    val keyMethod: String? = null,
    val keyUri: String? = null,
    val keyIvHex: String? = null,
)

internal fun parseM3u8Playlist(content: String, baseUrl: String): M3u8Playlist {
    fun resolve(ref: String): String =
        if (ref.startsWith("http://", true) || ref.startsWith("https://", true)) ref
        else resolveRelativeUrl(baseUrl, ref)

    val lines = content.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
    var bestVariant: String? = null
    var bestBandwidth = -1L
    val segments = ArrayList<String>()
    var keyMethod: String? = null
    var keyUri: String? = null
    var keyIvHex: String? = null

    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        if (line.startsWith("#EXT-X-STREAM-INF:")) {
            val bw = Regex("""BANDWIDTH=(\d+)""").find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
            val next = lines.getOrNull(i + 1)
            if (next != null && !next.startsWith("#") && bw >= bestBandwidth) {
                bestBandwidth = bw
                bestVariant = resolve(next)
            }
        } else if (line.startsWith("#EXT-X-KEY:")) {
            keyMethod = Regex("""METHOD=([^,]+)""").find(line)?.groupValues?.getOrNull(1)?.trim()
            val rawUri = Regex("""URI="([^"]+)"""").find(line)?.groupValues?.getOrNull(1)
            if (!rawUri.isNullOrBlank()) keyUri = resolve(rawUri)
            keyIvHex = Regex("""IV=0x([0-9a-fA-F]+)""").find(line)?.groupValues?.getOrNull(1)
        } else if (!line.startsWith("#")) {
            segments.add(resolve(line))
        }
        i++
    }
    return M3u8Playlist(bestVariant, segments, keyMethod, keyUri, keyIvHex)
}

suspend fun downloadVideoToGallery(
    @Suppress("UNUSED_PARAMETER") context: PlatformContext,
    videoUrl: String,
    referer: String = "",
    onProgress: (Float?) -> Unit = {},
): Result<Unit> = withContext(ioDispatcher) {
    runCatching {
        val headers = videoRequestHeaders(
            url = videoUrl,
            referer = referer,
            cookie = videoCookieFor(videoUrl),
        )
        if (isM3u8Stream(videoUrl)) {
            onProgress(0.05f)
            var targetUrl = videoUrl
            val firstResp = PlatformHttp.get(targetUrl, headers)
            if (!firstResp.isSuccessful) error("获取播放列表失败（HTTP ${firstResp.code}）")
            var parsed = parseM3u8Playlist(firstResp.bodyText, targetUrl)
            val variant = parsed.variantUrl
            if (variant != null && parsed.segments.isEmpty()) {
                targetUrl = variant
                val varResp = PlatformHttp.get(targetUrl, headers)
                if (!varResp.isSuccessful) error("获取清晰度列表失败（HTTP ${varResp.code}）")
                parsed = parseM3u8Playlist(varResp.bodyText, targetUrl)
            }
            if (parsed.segments.isEmpty()) error("未解析到视频分片")
            val method = parsed.keyMethod?.uppercase()
            if (method != null && method != "NONE") {
                error("暂不支持直接保存加密 HLS 流视频")
            }
            val chunks = ArrayList<ByteArray>(parsed.segments.size)
            var totalBytes = 0
            parsed.segments.forEachIndexed { idx, segUrl ->
                val segBytes = PlatformHttp.downloadBytes(segUrl, headers) ?: error("视频分片下载失败")
                chunks.add(segBytes)
                totalBytes += segBytes.size
                onProgress(0.05f + 0.85f * ((idx + 1).toFloat() / parsed.segments.size.toFloat()))
            }
            val merged = ByteArray(totalBytes)
            var offset = 0
            for (c in chunks) {
                c.copyInto(merged, destinationOffset = offset)
                offset += c.size
            }
            val name = "cobo_video_${currentTimeMillis()}.ts"
            saveVideoBytesToGallery(merged, name).getOrThrow()
            onProgress(1f)
            return@runCatching
        }
        onProgress(0.15f)
        val bytes = PlatformHttp.downloadBytes(videoUrl, headers) ?: error("视频下载失败")
        onProgress(0.85f)
        val name = "cobo_video_${currentTimeMillis()}.mp4"
        saveVideoBytesToGallery(bytes, name).getOrThrow()
        onProgress(1f)
    }
}

internal data class VideoStageTransform(
    val scale: Float,
    val rotationDegrees: Float,
)

/** C1, C2: 根据统一物理旋转侧（1=左置前摄/逆时针90°，-1=右置前摄/顺时针90°）返回 Android 舞台目标旋转角。 */
internal fun stageAngleDegreesForSide(side: Int): Float =
    if (side < 0) -90f else 90f

internal fun computeVideoStageTransform(
    progress: Float,
    stageAngleDegrees: Float,
    portraitWidthPx: Float,
    portraitHeightPx: Float,
    videoWidth: Int = 0,
    videoHeight: Int = 0,
): VideoStageTransform {
    val p = progress.coerceIn(0f, 1f)
    if (portraitWidthPx <= 0f || portraitHeightPx <= 0f) {
        return VideoStageTransform(scale = 1f, rotationDegrees = 0f)
    }
    val landscapeWidthPx = portraitHeightPx
    val landscapeHeightPx = portraitWidthPx
    val aspect = if (videoWidth > 0 && videoHeight > 0) {
        videoWidth.toFloat() / videoHeight.toFloat()
    } else {
        16f / 9f
    }
    // C1, C2: 使用 RESIZE_MODE_FIT 在竖屏容器与横屏舞台内的实际渲染宽度比作为起始缩放，
    // 确保全屏页竖屏切换到横屏舞台第 0 帧尺寸与画面完全一致，不产生缩放跳变。
    val portContentWidth = if (aspect >= portraitWidthPx / portraitHeightPx) {
        portraitWidthPx
    } else {
        portraitHeightPx * aspect
    }
    val landContentWidth = if (aspect >= landscapeWidthPx / landscapeHeightPx) {
        landscapeWidthPx
    } else {
        landscapeHeightPx * aspect
    }
    val fromScale = (portContentWidth / landContentWidth.coerceAtLeast(1f)).coerceIn(0.25f, 2.5f)
    val scale = fromScale + (1f - fromScale) * p
    return VideoStageTransform(
        scale = scale,
        rotationDegrees = stageAngleDegrees * p,
    )
}

/**
 * C1, C2: 在保持竖屏播放容器物理尺寸不变（避免重设 TextureView 尺寸引起停帧与卡顿）的前提下，
 * 计算纯 GPU 图层从竖屏尺寸缩放并旋转到横屏目标可视尺寸的变换参数。
 */
internal fun computePortraitAnchoredStageTransform(
    progress: Float,
    stageAngleDegrees: Float,
    portraitWidthPx: Float,
    portraitHeightPx: Float,
    videoWidth: Int = 0,
    videoHeight: Int = 0,
): VideoStageTransform {
    val p = progress.coerceIn(0f, 1f)
    if (portraitWidthPx <= 0f || portraitHeightPx <= 0f) {
        return VideoStageTransform(scale = 1f, rotationDegrees = 0f)
    }
    val landscapeWidthPx = portraitHeightPx
    val landscapeHeightPx = portraitWidthPx
    val aspect = if (videoWidth > 0 && videoHeight > 0) {
        videoWidth.toFloat() / videoHeight.toFloat()
    } else {
        16f / 9f
    }
    val portContentWidth = if (aspect >= portraitWidthPx / portraitHeightPx) {
        portraitWidthPx
    } else {
        portraitHeightPx * aspect
    }
    val landContentWidth = if (aspect >= landscapeWidthPx / landscapeHeightPx) {
        landscapeWidthPx
    } else {
        landscapeHeightPx * aspect
    }
    val targetScale = (landContentWidth / portContentWidth.coerceAtLeast(1f)).coerceIn(0.4f, 4f)
    val scale = 1f + (targetScale - 1f) * p
    return VideoStageTransform(
        scale = scale,
        rotationDegrees = stageAngleDegrees * p,
    )
}

/** 大屏/平板不启用手机端竖屏锚定旋转舞台，避免误触发 90°/180° 旋转动画与等待超时。 */
internal fun shouldUseVideoSeamlessStage(
    supportsAppDrivenSeamlessRotation: Boolean,
    isLargeDisplay: Boolean,
): Boolean = supportsAppDrivenSeamlessRotation && !isLargeDisplay

/** 是否需要注册设备倾角传感器；大屏或开启禁用自动旋转时均不监听重力传感器。 */
internal fun shouldEnableVideoTiltSensor(
    isLargeDisplay: Boolean,
    isWideVideo: Boolean,
    orientationOverride: PlatformOrientation?,
    isLandscapeView: Boolean,
    seamlessStage: Boolean,
    prefersExplicitTiltOrientation: Boolean,
    disableAutoRotate: Boolean = false,
    isExiting: Boolean = false,
): Boolean {
    if (isExiting || isLargeDisplay || disableAutoRotate) return false
    return isWideVideo &&
        (orientationOverride == null || (isLandscapeView && orientationOverride != PlatformOrientation.Portrait)) &&
        (seamlessStage || prefersExplicitTiltOrientation)
}

/**
 * 解析全屏视频播放器的目标屏幕方向。
 * 手动点击旋转按钮（`orientationOverride`）优先级最高；
 * 大屏/平板在未手动旋转覆盖时保持应用级方向（避免元数据加载前或竖屏视频强转竖屏）；
 * 手机端开启「禁用视频自动旋转」后保持竖屏，不随重力感应自动切横屏。
 */
internal fun resolveVideoTargetOrientation(
    isLargeDisplay: Boolean,
    appOrientation: PlatformOrientation,
    orientationOverride: PlatformOrientation?,
    isWideVideo: Boolean,
    prefersExplicitTiltOrientation: Boolean,
    sensorTiltSide: Int,
    disableAutoRotate: Boolean = false,
    landscapeForSide: (Int) -> PlatformOrientation = ::landscapeOrientationForSide,
): PlatformOrientation {
    if (orientationOverride != null) return orientationOverride
    if (isLargeDisplay) return appOrientation
    if (disableAutoRotate) return PlatformOrientation.Portrait
    if (!isWideVideo) return PlatformOrientation.Portrait
    return if (prefersExplicitTiltOrientation) {
        when (sensorTiltSide) {
            1, -1 -> landscapeForSide(sensorTiltSide)
            else -> PlatformOrientation.Portrait
        }
    } else {
        PlatformOrientation.Sensor
    }
}

/** 大屏/平板未手动覆盖且播放器未改过方向时，或播放器正在退出时，跳过方向请求以避免退场二次转屏。 */
internal fun shouldApplyVideoOrientation(
    isLargeDisplay: Boolean,
    orientationOverride: PlatformOrientation?,
    hasModifiedOrientation: Boolean,
    isExiting: Boolean = false,
): Boolean = !isExiting && (!isLargeDisplay || orientationOverride != null || hasModifiedOrientation)

/**
 * 解析点击视频旋转按钮后的手动锁定方向。
 * 大屏/平板在横屏与竖屏之间直接切换（横屏侧交给系统传感器）；手机端启用禁用自动旋转或显式方向侧时
 * 锁定到固定横屏侧，避免手动切全屏后因侧躺再次 180° 翻转。
 */
internal fun resolveVideoManualToggleOrientation(
    isLandscapeView: Boolean,
    isLargeDisplay: Boolean,
    useExplicitLandscapeSide: Boolean,
    sensorTiltSide: Int,
    disableAutoRotate: Boolean = false,
    landscapeForSide: (Int) -> PlatformOrientation = ::landscapeOrientationForSide,
): PlatformOrientation {
    if (isLandscapeView) return PlatformOrientation.Portrait
    if (!isLargeDisplay && (useExplicitLandscapeSide || disableAutoRotate)) {
        val preferredSide = if (!disableAutoRotate && sensorTiltSide != 0) sensorTiltSide else 1
        return landscapeForSide(preferredSide)
    }
    return PlatformOrientation.Landscape
}

/**
 * 将手动锁定的横屏方向映射为当前平台统一的物理旋转侧（1 / -1），
 * 避免切换过渡期窗口尚未离开竖屏时回落为 `null` 而绕过翻转门控。
 */
internal fun lockedLandscapeSideForOrientation(
    orientation: PlatformOrientation?,
    landscapeForSide: (Int) -> PlatformOrientation = ::landscapeOrientationForSide,
): Int? = when (orientation) {
    PlatformOrientation.LandscapeLeft,
    PlatformOrientation.LandscapeRight -> if (orientation == landscapeForSide(-1)) -1 else 1
    else -> null
}

/** 同一视频条目一旦确认过宽大于高，在同源切清晰度或备流期间保持宽屏判断。 */
internal fun resolveWideVideoState(
    rememberedWide: Boolean,
    videoWidth: Int,
    videoHeight: Int,
): Boolean = rememberedWide || (videoWidth > 0 && videoHeight > 0 && videoWidth > videoHeight)

/** 横屏进场且元数据尚未就绪时暂不下发强制竖屏，避免横版视频先竖后横二次旋转。 */
internal fun shouldDeferPortraitLockForUnknownSize(
    isVideoSizeKnown: Boolean,
    orientationOverride: PlatformOrientation?,
    disableAutoRotate: Boolean,
    isLandscapeView: Boolean,
): Boolean = !isVideoSizeKnown &&
    orientationOverride == null &&
    !disableAutoRotate &&
    isLandscapeView

/**
 * 倾角传感器翻转门控：
 * 手动点击旋转按钮进入横屏时（`requireMatchedSideBeforeFlip = true`），
 * 须先观测到设备物理倾角与当前锁定横屏侧一致后才武装 180° 自动翻转，
 * 避免刚切入横屏就被滞后的相反侧采样覆盖而发生二次旋转。
 */
internal class TiltFlipGate(
    initialSide: Int,
    requireMatchedSideBeforeFlip: Boolean,
) {
    var currentSide: Int = initialSide
        private set
    var baselineConfirmed: Boolean = !requireMatchedSideBeforeFlip
        private set
    private var pendingSide: Int? = null
    private var pendingSinceMs: Long = 0L

    fun onSample(
        observedSide: Int?,
        nowMs: Long,
        debounceMs: Long,
    ): Int? {
        if (!baselineConfirmed) {
            if (currentSide != 0 && observedSide != null && observedSide == currentSide) {
                baselineConfirmed = true
            }
            pendingSide = null
            pendingSinceMs = 0L
            return null
        }
        if (observedSide == null || observedSide == currentSide) {
            pendingSide = null
            pendingSinceMs = 0L
            return null
        }
        if (pendingSide != observedSide) {
            pendingSide = observedSide
            pendingSinceMs = nowMs
            return null
        }
        if (nowMs - pendingSinceMs >= debounceMs) {
            currentSide = observedSide
            pendingSide = null
            pendingSinceMs = 0L
            return currentSide
        }
        return null
    }
}

/** 竖屏锚定舞台正在执行进入动画但目标方向已退回竖屏时，应取消进入并平滑回正，避免先横后竖二次旋转。 */
internal fun shouldCancelEnteringSeamlessStage(
    isLandscapeView: Boolean,
    wantedLandscape: Boolean,
    stageEntering: Boolean,
): Boolean = !isLandscapeView && !wantedLandscape && stageEntering
