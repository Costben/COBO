package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.epochYear
import com.cobo.app.platform.formatEpochMillis

/**
 * 个人主页独立「相册 / 视频」接口的分页结果。
 */
data class ProfileMediaPage(
    val items: List<MediaWallItem>,
    val nextCursor: String?,
)

/**
 * 相册墙筛选维度：全部媒体、仅图片（含实况图）或仅视频。
 */
enum class MediaWallFilter(val label: String) {
    All("全部"),
    Images("图片"),
    Videos("视频"),
    ;
}

/**
 * 相册墙网格中的单个媒体条目（单图、实况图或视频封面），保留所属微博以支持长按直达详情页。
 */
sealed interface MediaWallItem {
    val key: String
    val status: Status
    val thumbUrl: String
    val isVideo: Boolean
    val isLivePhoto: Boolean
    val durationSec: Int
    val fallbackMonthLabel: String get() = ""

    data class Photo(
        override val key: String,
        override val status: Status,
        val pic: Pic,
        override val fallbackMonthLabel: String = "",
    ) : MediaWallItem {
        override val thumbUrl: String get() = pic.thumb.ifBlank { pic.large }
        override val isVideo: Boolean get() = false
        override val isLivePhoto: Boolean get() = pic.isLive
        override val durationSec: Int get() = 0
    }

    data class Video(
        override val key: String,
        override val status: Status,
        val video: VideoInfo,
        override val fallbackMonthLabel: String = "",
    ) : MediaWallItem {
        override val thumbUrl: String get() = video.cover
        override val isVideo: Boolean get() = true
        override val isLivePhoto: Boolean get() = false
        override val durationSec: Int get() = video.durationSec
    }
}

/** C17: 相册/视频分组的精确年月标识，支持比较与按当前年份格式化展示标题。 */
data class MediaWallYearMonth(
    val year: Int,
    val month: Int,
) : Comparable<MediaWallYearMonth> {
    override fun compareTo(other: MediaWallYearMonth): Int =
        compareValuesBy(this, other, { it.year }, { it.month })

    fun label(nowMillis: Long = currentTimeMillis()): String =
        if (year == epochYear(nowMillis)) "${month}月" else "${year}年${month}月"
}

/** C14: 按月份聚合后的相册/视频分组，保留原始时间流先后顺序。 */
data class MediaWallMonthGroup(
    val key: String,
    val title: String,
    val items: List<MediaWallItem>,
    val yearMonth: MediaWallYearMonth? = null,
)

/** C17: 月份跳转定位结果（包含目标列表项索引以及是否精确命中目标月份）。 */
data class MediaWallJumpTarget(
    val group: MediaWallMonthGroup,
    val listItemIndex: Int,
    val exact: Boolean,
)

/**
 * C18: 个人主页相册/视频可访问时间窗口。
 * [minYearMonth] 为最早可访问的年月；[reasonText] 为服务端原文（如「博主设置仅展示一年内的微博」）。
 */
data class ProfileMediaAccessWindow(
    val minYearMonth: MediaWallYearMonth? = null,
    val reasonText: String? = null,
)

/** C18: 解析后的月份选择器可用年份范围。 */
data class MediaPickerYearRange(
    val minYearMonth: MediaWallYearMonth,
    val maxYearMonth: MediaWallYearMonth,
    val years: List<Int>,
    val reasonText: String? = null,
)

internal fun shiftYearMonth(ym: MediaWallYearMonth, deltaMonths: Int): MediaWallYearMonth {
    val zeroBased = ym.year * 12 + (ym.month - 1) + deltaMonths
    val targetZero = zeroBased.coerceAtLeast(2009 * 12)
    return MediaWallYearMonth(year = targetZero / 12, month = (targetZero % 12) + 1)
}

internal fun parseProfileCreatedYearMonth(createdAt: String): MediaWallYearMonth? {
    val trimmed = createdAt.trim()
    if (trimmed.isBlank()) return null
    val m = Regex("""(\d{4})[年\-/](\d{1,2})""").find(trimmed)
    if (m != null) {
        val y = m.groupValues[1].toIntOrNull()?.takeIf { it in 2009..2100 } ?: return null
        val mo = m.groupValues[2].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
        return MediaWallYearMonth(y, mo)
    }
    val millis = parseWeiboTimeMillis(trimmed)
    if (millis > 0L) return yearMonthFromEpochMillis(millis)
    return null
}

private val VisibilityScopeYearsRegex = Regex("""(\d+|半|一|两|二|三|四|五|六|七|八|九|十)\s*个?年""")
private val VisibilityScopeMonthsRegex = Regex("""(\d+|一|两|二|三|四|五|六|七|八|九|十|十一|十二)\s*个?月""")
private val VisibilityScopeDaysRegex = Regex("""(\d+|三|七)\s*[天日]""")

private fun parseSimpleChineseCount(token: String): Int? = token.toIntOrNull() ?: when (token) {
    "一" -> 1
    "两", "二" -> 2
    "三" -> 3
    "四" -> 4
    "五" -> 5
    "六" -> 6
    "七" -> 7
    "八" -> 8
    "九" -> 9
    "十" -> 10
    "十一" -> 11
    "十二" -> 12
    else -> null
}

/**
 * C18: 解析微博底部提示里的可访问时间限制（如「博主设置仅展示一年内的微博」「仅展示半年内的微博」「仅展示最近三天微博」），
 * 换算为以 [nowMillis] 为基准的最早可访问年月。
 */
internal fun parseWeiboVisibilityScopeMinYearMonth(
    text: String,
    nowMillis: Long = currentTimeMillis(),
): MediaWallYearMonth? {
    val clean = text.trim()
    if (clean.isBlank()) return null
    if (!clean.contains("仅") && !clean.contains("最近") && !clean.contains("可见") && !clean.contains("展示")) {
        return null
    }
    val todayYm = yearMonthFromEpochMillis(nowMillis) ?: return null
    if (clean.contains("半年")) {
        return shiftYearMonth(todayYm, -6)
    }
    VisibilityScopeYearsRegex.find(clean)?.groupValues?.getOrNull(1)?.let { token ->
        if (token == "半") return shiftYearMonth(todayYm, -6)
        val years = parseSimpleChineseCount(token)?.coerceIn(1, 20)
        if (years != null) return shiftYearMonth(todayYm, -years * 12)
    }
    VisibilityScopeMonthsRegex.find(clean)?.groupValues?.getOrNull(1)?.let { token ->
        val months = parseSimpleChineseCount(token)?.coerceIn(1, 120)
        if (months != null) return shiftYearMonth(todayYm, -months)
    }
    VisibilityScopeDaysRegex.find(clean)?.groupValues?.getOrNull(1)?.let { token ->
        val days = parseSimpleChineseCount(token)?.coerceIn(1, 3650)
        if (days != null) {
            return yearMonthFromEpochMillis(nowMillis - days.toLong() * 86_400_000L) ?: todayYm
        }
    }
    return null
}

/**
 * C18: 从接口根节点、cardlistInfo 或尾部提示卡片提取可访问范围提示文案（如 `bottom_tips_text`）。
 */
internal fun extractBottomTipsText(root: JSONObject?): String {
    if (root == null) return ""
    val data = root.optJSONObject("data")
    val candidates = listOf(
        root.str("bottom_tips_text"),
        data?.str("bottom_tips_text").orEmpty(),
        root.optJSONObject("cardlistInfo")?.str("bottom_tips_text").orEmpty(),
        data?.optJSONObject("cardlistInfo")?.str("bottom_tips_text").orEmpty(),
    )
    candidates.firstOrNull { it.isNotBlank() }?.let { return it.trim() }
    val cards = data?.optJSONArray("cards") ?: root.optJSONArray("cards") ?: return ""
    for (i in 0 until cards.length()) {
        val card = cards.optJSONObject(i) ?: continue
        val desc = listOf(card.str("desc"), card.str("text"), card.str("title"))
            .firstOrNull { it.contains("仅") && (it.contains("可见") || it.contains("展示")) }
        if (!desc.isNullOrBlank()) return desc.trim()
    }
    return ""
}

/**
 * C18: 计算月份选择器实际应展示的年份与禁用阈值：
 * 结合博主设置的可访问时间窗口（如仅展示最近一年）与已见底的最早年月，隐藏超出范围的更早年份。
 */
fun resolveEffectiveMediaAccessRange(
    todayYear: Int,
    todayMonth: Int,
    loadedYearMonths: Set<MediaWallYearMonth>,
    accessWindow: ProfileMediaAccessWindow? = null,
    minLoadedYearMonthWhenEnded: MediaWallYearMonth? = null,
): MediaPickerYearRange {
    val maxYm = MediaWallYearMonth(todayYear, todayMonth.coerceIn(1, 12))
    val hardBounds = listOfNotNull(
        accessWindow?.minYearMonth,
        minLoadedYearMonthWhenEnded,
    )
    val minYm = if (hardBounds.isNotEmpty()) {
        hardBounds.max().coerceAtMost(maxYm)
    } else {
        val fallbackMinYear = minOf(2010, loadedYearMonths.minOfOrNull { it.year } ?: maxYm.year)
        MediaWallYearMonth(fallbackMinYear, 1).coerceAtMost(maxYm)
    }
    val years = (maxYm.year downTo minYm.year).toList().ifEmpty { listOf(maxYm.year) }
    return MediaPickerYearRange(
        minYearMonth = minYm,
        maxYearMonth = maxYm,
        years = years,
        reasonText = accessWindow?.reasonText?.takeIf { it.isNotBlank() },
    )
}

/**
 * C20: 月份选择器实际可展示的有数据年月集合；
 * 当 [monthsByYear] 存在对应年份键时，表示该年份下有数据的月份已精确读取完毕，无需展示任何空白月份。
 */
data class MediaPickerAvailability(
    val years: List<Int>,
    val monthsByYear: Map<Int, List<Int>>,
    val exactYearsKnown: Boolean,
    val fallbackMinYearMonth: MediaWallYearMonth,
    val fallbackMaxYearMonth: MediaWallYearMonth,
    val reasonText: String? = null,
)

/**
 * C20: 汇总本地已加载、接口触底状态与按年份/月份探测结果，筛选出真正存在数据（或在游客回退下合法）的年月。
 */
fun resolveMediaPickerAvailability(
    todayYear: Int,
    todayMonth: Int,
    loadedYearMonths: Set<MediaWallYearMonth>,
    feedEnded: Boolean,
    accessWindow: ProfileMediaAccessWindow? = null,
    knownYears: Set<Int>? = null,
    knownMonthsByYear: Map<Int, Set<Int>> = emptyMap(),
): MediaPickerAvailability {
    val maxYm = MediaWallYearMonth(todayYear, todayMonth.coerceIn(1, 12))
    if (feedEnded && loadedYearMonths.isNotEmpty()) {
        val exactYears = loadedYearMonths.map { it.year }.distinct().sortedDescending()
        val byYear = exactYears.associateWith { y ->
            loadedYearMonths.filter { it.year == y }.map { it.month }.distinct().sorted()
        }
        return MediaPickerAvailability(
            years = exactYears,
            monthsByYear = byYear,
            exactYearsKnown = true,
            fallbackMinYearMonth = loadedYearMonths.min(),
            fallbackMaxYearMonth = maxYm,
            reasonText = accessWindow?.reasonText?.takeIf { it.isNotBlank() },
        )
    }

    val baseRange = resolveEffectiveMediaAccessRange(
        todayYear = todayYear,
        todayMonth = todayMonth,
        loadedYearMonths = loadedYearMonths,
        accessWindow = accessWindow,
        minLoadedYearMonthWhenEnded = null,
    )
    val loadedYears = loadedYearMonths.map { it.year }.toSet()
    val years = if (knownYears != null) {
        (knownYears + loadedYears)
            .filter { it in baseRange.minYearMonth.year..maxYm.year }
            .distinct()
            .sortedDescending()
            .ifEmpty { loadedYears.sortedDescending().ifEmpty { listOf(maxYm.year) } }
    } else {
        baseRange.years
    }
    val byYear = LinkedHashMap<Int, List<Int>>(years.size)
    years.forEach { y ->
        val discovered = knownMonthsByYear[y]
        if (discovered != null) {
            val loadedInY = loadedYearMonths.filter { it.year == y }.map { it.month }
            val merged = (discovered + loadedInY)
                .filter { m ->
                    val ym = MediaWallYearMonth(y, m)
                    ym >= baseRange.minYearMonth && ym <= maxYm
                }
                .distinct()
                .sorted()
            byYear[y] = merged
        }
    }
    return MediaPickerAvailability(
        years = years,
        monthsByYear = byYear,
        exactYearsKnown = knownYears != null,
        fallbackMinYearMonth = baseRange.minYearMonth,
        fallbackMaxYearMonth = maxYm,
        reasonText = baseRange.reasonText,
    )
}

/**
 * C20: 若本地已连续加载（未跳月）且已知最老条目年月，则严格晚于它的空月份已无需再次请求探测，
 * 直接从较早的未知上限月份开始向下扫描。
 */
internal fun computeInitialMediaMonthProbeUpperBound(
    targetYear: Int,
    minMonth: Int,
    maxMonth: Int,
    loadedContiguousOldest: MediaWallYearMonth?,
): Int? {
    if (minMonth > maxMonth) return null
    if (loadedContiguousOldest == null) return maxMonth
    return when {
        loadedContiguousOldest.year < targetYear -> null
        loadedContiguousOldest.year == targetYear -> {
            val nextMonth = loadedContiguousOldest.month - 1
            if (nextMonth < minMonth) null else minOf(maxMonth, nextMonth)
        }
        else -> maxMonth
    }
}

internal fun yearMonthFromEpochMillis(epochMillis: Long): MediaWallYearMonth? {
    if (epochMillis <= 0L) return null
    val year = epochYear(epochMillis)
    val month = formatEpochMillis(epochMillis, "M").toIntOrNull()?.takeIf { it in 1..12 } ?: return null
    return MediaWallYearMonth(year = year, month = month)
}

internal fun formatMediaWallMonthLabel(
    epochMillis: Long,
    nowMillis: Long = currentTimeMillis(),
): String = yearMonthFromEpochMillis(epochMillis)?.label(nowMillis).orEmpty()

private val MonthOnlyRegex = Regex("""^(\d{1,2})月$""")
private val YearMonthRegex = Regex("""^(\d{4})[年\-/](\d{1,2})月?$""")

internal fun parseMediaWallMonthLabel(
    rawLabel: String,
    nowMillis: Long = currentTimeMillis(),
): MediaWallYearMonth? {
    val trimmed = rawLabel.trim()
    if (trimmed.isBlank()) return null
    YearMonthRegex.matchEntire(trimmed)?.let { m ->
        val y = m.groupValues[1].toIntOrNull() ?: return null
        val mo = m.groupValues[2].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
        return MediaWallYearMonth(y, mo)
    }
    MonthOnlyRegex.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 }?.let { mo ->
        return MediaWallYearMonth(epochYear(nowMillis), mo)
    }
    return null
}

internal fun normalizeMediaWallFallbackMonthLabel(
    rawYear: String,
    rawMonth: String,
    nowMillis: Long = currentTimeMillis(),
): String {
    val monthTrimmed = rawMonth.trim()
    val yearTrimmed = rawYear.trim()
    if (monthTrimmed.isBlank()) return ""
    val currentYear = epochYear(nowMillis)
    YearMonthRegex.matchEntire(monthTrimmed)?.let { m ->
        val y = m.groupValues[1].toIntOrNull() ?: return monthTrimmed
        val mo = m.groupValues[2].toIntOrNull() ?: return monthTrimmed
        return if (y == currentYear) "${mo}月" else "${y}年${mo}月"
    }
    val mo = MonthOnlyRegex.matchEntire(monthTrimmed)?.groupValues?.getOrNull(1)?.toIntOrNull()
        ?: monthTrimmed.toIntOrNull()?.takeIf { it in 1..12 }
        ?: return ""
    val y = yearTrimmed.toIntOrNull()
    return if (y == null || y == currentYear) "${mo}月" else "${y}年${mo}月"
}

internal fun decodeWeiboMidTimestampMillis(rawMid: String): Long? {
    val mid = rawMid.trim().toLongOrNull() ?: return null
    // 2016 年末起微博 64 位 mid 高位直接编码 (unixSeconds - 515483463) << 22。
    if (mid < 4_000_000_000_000_000L) return null
    val seconds = (mid ushr 22) + 515_483_463L
    if (seconds < 1_450_000_000L || seconds > 4_102_444_800L) return null
    return seconds * 1000L
}

fun resolveMediaWallItemYearMonth(
    item: MediaWallItem,
    nowMillis: Long = currentTimeMillis(),
): MediaWallYearMonth? {
    val millis = parseWeiboTimeMillis(item.status.createdAt)
    if (millis > 0L) return yearMonthFromEpochMillis(millis)
    parseMediaWallMonthLabel(item.fallbackMonthLabel, nowMillis)?.let { return it }
    val midMillis = decodeWeiboMidTimestampMillis(item.status.mid.ifBlank { item.status.id })
    if (midMillis != null) return yearMonthFromEpochMillis(midMillis)
    return null
}

internal fun resolveMediaWallItemMonthLabel(
    item: MediaWallItem,
    nowMillis: Long = currentTimeMillis(),
): String {
    resolveMediaWallItemYearMonth(item, nowMillis)?.let { return it.label(nowMillis) }
    return item.fallbackMonthLabel.trim()
}

/**
 * C14: 按连续月份将相册/视频条目拆分为分组，不重排原有顺序；
 * 若当前列表所有条目均缺少时间戳，则返回空标题单组以回退为平铺网格。
 */
fun groupMediaWallItemsByMonth(
    items: List<MediaWallItem>,
    nowMillis: Long = currentTimeMillis(),
): List<MediaWallMonthGroup> {
    if (items.isEmpty()) return emptyList()
    val yearMonths = items.map { resolveMediaWallItemYearMonth(it, nowMillis) }
    val labels = items.mapIndexed { idx, item ->
        yearMonths[idx]?.label(nowMillis) ?: item.fallbackMonthLabel.trim()
    }
    if (labels.all { it.isBlank() }) {
        return listOf(MediaWallMonthGroup(key = "all", title = "", items = items, yearMonth = null))
    }
    val groups = ArrayList<MediaWallMonthGroup>()
    var currentTitle = ""
    var currentYm: MediaWallYearMonth? = null
    var bucket = ArrayList<MediaWallItem>()
    items.forEachIndexed { index, item ->
        val title = labels[index].ifBlank { "未知时间" }
        val ym = yearMonths[index]
        if (bucket.isNotEmpty() && title != currentTitle) {
            groups.add(
                MediaWallMonthGroup(
                    key = "m_${groups.size}_$currentTitle",
                    title = currentTitle,
                    items = bucket,
                    yearMonth = currentYm,
                ),
            )
            bucket = ArrayList()
        }
        currentTitle = title
        currentYm = ym
        bucket.add(item)
    }
    if (bucket.isNotEmpty()) {
        groups.add(
            MediaWallMonthGroup(
                key = "m_${groups.size}_$currentTitle",
                title = currentTitle,
                items = bucket,
                yearMonth = currentYm,
            ),
        )
    }
    return groups
}

/**
 * C23: 按微博维度聚合后的相册/视频瀑布流卡片条目。
 * 同一微博内的多图或多视频合并为单张卡片，首屏显示 [primary]，同时保留 [items] 供展开或连看。
 */
data class MediaWallPostCluster(
    val key: String,
    val status: Status,
    val primary: MediaWallItem,
    val items: List<MediaWallItem>,
    val aspectRatio: Float,
    val caption: String,
)

private val FallbackPhotoRatios = floatArrayOf(0.76f, 0.88f, 1.0f, 1.16f, 1.32f)
private val FallbackVideoRatios = floatArrayOf(0.80f, 1.0f, 1.24f, 1.40f)

internal fun extractMediaPostCaption(status: Status): String {
    val raw = stripHtml(status.textHtml).trim().ifBlank {
        status.retweeted?.let { stripHtml(it.textHtml).trim() }.orEmpty()
    }
    return raw.replace(Regex("\\s+"), " ").trim()
}

internal fun resolveMediaClusterAspectRatio(
    primary: MediaWallItem,
    stableKey: String,
): Float {
    if (primary is MediaWallItem.Photo && primary.pic.width > 0 && primary.pic.height > 0) {
        return (primary.pic.width.toFloat() / primary.pic.height.toFloat()).coerceIn(0.66f, 1.45f)
    }
    val h = (stableKey.hashCode() and 0x7fffffff)
    return if (primary.isVideo) {
        FallbackVideoRatios[h % FallbackVideoRatios.size]
    } else {
        FallbackPhotoRatios[h % FallbackPhotoRatios.size]
    }
}

/**
 * C23: 按微博 ID 聚合同一组图片/视频墙条目，保留首次出现的先后顺序。
 */
fun aggregateMediaWallItemsByPost(items: List<MediaWallItem>): List<MediaWallPostCluster> {
    if (items.isEmpty()) return emptyList()
    val buckets = LinkedHashMap<String, MutableList<MediaWallItem>>()
    for (item in items) {
        val postId = item.status.id.ifBlank { item.status.mid }
        val clusterKey = if (postId.isNotBlank()) "post:$postId" else "item:${item.key}"
        buckets.getOrPut(clusterKey) { ArrayList(2) }.add(item)
    }
    return buckets.entries.map { (clusterKey, groupItems) ->
        val primary = groupItems.first()
        MediaWallPostCluster(
            key = clusterKey,
            status = primary.status,
            primary = primary,
            items = groupItems,
            aspectRatio = resolveMediaClusterAspectRatio(primary, clusterKey),
            caption = extractMediaPostCaption(primary.status),
        )
    }
}

/** C17 / C23: 计算目标年月分组标题在列表或瀑布流中的索引；未精确命中时返回最接近的已有月份。 */
fun findMediaWallJumpTarget(
    groups: List<MediaWallMonthGroup>,
    target: MediaWallYearMonth,
    headerOffsetInList: Int = 0,
    waterfallAggregate: Boolean = false,
): MediaWallJumpTarget? {
    if (groups.isEmpty()) return null
    val startIndices = ArrayList<Int>(groups.size)
    var cursor = headerOffsetInList
    for (g in groups) {
        startIndices.add(cursor)
        if (g.title.isNotBlank()) cursor += 1
        cursor += if (waterfallAggregate) {
            aggregateMediaWallItemsByPost(g.items).size
        } else {
            (g.items.size + 2) / 3
        }
    }
    val exactIdx = groups.indexOfFirst { it.yearMonth == target }
    if (exactIdx >= 0) {
        return MediaWallJumpTarget(groups[exactIdx], startIndices[exactIdx], exact = true)
    }
    val olderOrEqualIdx = groups.indexOfFirst { g ->
        val ym = g.yearMonth ?: return@indexOfFirst false
        ym <= target
    }
    val pickedIdx = when {
        olderOrEqualIdx >= 0 -> olderOrEqualIdx
        else -> groups.indexOfLast { it.yearMonth != null }
    }.takeIf { it >= 0 } ?: return null
    return MediaWallJumpTarget(groups[pickedIdx], startIndices[pickedIdx], exact = false)
}

/**
 * C23 / C24: 预计算个人主页相册与视频墙的分组、瀑布流聚合簇、网格行与悬浮月份索引区间，
 * 避免滚动与重组帧在 UI 线程重复执行正则配文提取与分组遍历。
 */
data class PreparedMediaMonthSection(
    val group: MediaWallMonthGroup,
    val clusters: List<MediaWallPostCluster>,
    val rows: List<List<MediaWallItem>>,
    val headerIdx: Int,
    val endExclusive: Int,
    val displayCount: Int,
)

data class PreparedMediaWallData(
    val items: List<MediaWallItem>,
    val galleryPics: List<Pic>,
    val photoIndexByKey: Map<String, Int>,
    val flatClusters: List<MediaWallPostCluster>,
    val flatRows: List<List<MediaWallItem>>,
    val sections: List<PreparedMediaMonthSection>,
)

fun prepareMediaWallData(
    items: List<MediaWallItem>,
    groupByTime: Boolean,
    waterfallAggregate: Boolean,
    headerOffsetInList: Int = 0,
): PreparedMediaWallData {
    if (items.isEmpty()) {
        return PreparedMediaWallData(
            items = emptyList(),
            galleryPics = emptyList(),
            photoIndexByKey = emptyMap(),
            flatClusters = emptyList(),
            flatRows = emptyList(),
            sections = emptyList(),
        )
    }
    val (galleryPics, photoIndexByKey) = mediaWallPhotoGallery(items)
    if (!groupByTime) {
        val flatClusters = if (waterfallAggregate) aggregateMediaWallItemsByPost(items) else emptyList()
        val flatRows = if (waterfallAggregate) emptyList() else items.chunked(3)
        return PreparedMediaWallData(
            items = items,
            galleryPics = galleryPics,
            photoIndexByKey = photoIndexByKey,
            flatClusters = flatClusters,
            flatRows = flatRows,
            sections = emptyList(),
        )
    }
    val groups = groupMediaWallItemsByMonth(items)
    val sections = ArrayList<PreparedMediaMonthSection>(groups.size)
    var cursor = headerOffsetInList
    for (g in groups) {
        val headerIdx = cursor
        if (g.title.isNotBlank()) cursor += 1
        val clusters = if (waterfallAggregate) aggregateMediaWallItemsByPost(g.items) else emptyList()
        val rows = if (waterfallAggregate) emptyList() else g.items.chunked(3)
        val contentCount = if (waterfallAggregate) clusters.size else rows.size
        val endExclusive = cursor + contentCount
        cursor = endExclusive
        sections.add(
            PreparedMediaMonthSection(
                group = g,
                clusters = clusters,
                rows = rows,
                headerIdx = headerIdx,
                endExclusive = endExclusive,
                displayCount = if (waterfallAggregate) clusters.size else g.items.size,
            ),
        )
    }
    return PreparedMediaWallData(
        items = items,
        galleryPics = galleryPics,
        photoIndexByKey = photoIndexByKey,
        flatClusters = emptyList(),
        flatRows = emptyList(),
        sections = sections,
    )
}

/**
 * C14 / C23: 滚动过程中按预计算好的月份索引区间在 O(月数) 内查找悬浮月份分组，零分配与零正则开销。
 */
fun resolveStickyMediaMonthSectionFast(
    sections: List<PreparedMediaMonthSection>,
    topVisibleIndex: Int,
    topVisibleOffsetPx: Int,
    headerPassThresholdPx: Int = 4,
): PreparedMediaMonthSection? {
    if (sections.isEmpty()) return null
    for (section in sections) {
        if (section.group.title.isBlank()) continue
        if (topVisibleIndex in section.headerIdx until section.endExclusive) {
            val scrolledPastHeader =
                topVisibleIndex > section.headerIdx || topVisibleOffsetPx < -headerPassThresholdPx
            return if (scrolledPastHeader) section else null
        }
    }
    return null
}

/**
 * C14 / C23: 根据当前视口最顶部条目索引与偏移，解析需要悬浮提示的所属月份分组。
 * 当某月份的列表内标题已滑出顶部（[topVisibleIndex] 越过该组标题或标题已上移超过 [headerPassThresholdPx]）
 * 且下一个月份尚未顶替时返回该分组；若标题本身仍可见在顶部则回传 null 避免重复显示。
 */
fun resolveStickyMediaMonthGroup(
    groups: List<MediaWallMonthGroup>,
    topVisibleIndex: Int,
    topVisibleOffsetPx: Int,
    headerOffsetInList: Int = 0,
    waterfallAggregate: Boolean = false,
    headerPassThresholdPx: Int = 4,
): MediaWallMonthGroup? {
    if (groups.isEmpty() || topVisibleIndex < headerOffsetInList) return null
    var cursor = headerOffsetInList
    for (g in groups) {
        val headerIdx = cursor
        val hasHeader = g.title.isNotBlank()
        if (hasHeader) cursor += 1
        val contentCount = if (waterfallAggregate) {
            aggregateMediaWallItemsByPost(g.items).size
        } else {
            (g.items.size + 2) / 3
        }
        val groupEndExclusive = cursor + contentCount
        cursor = groupEndExclusive
        if (!hasHeader) continue
        if (topVisibleIndex in headerIdx until groupEndExclusive) {
            val scrolledPastHeader = topVisibleIndex > headerIdx || topVisibleOffsetPx < -headerPassThresholdPx
            return if (scrolledPastHeader) g else null
        }
    }
    return null
}

/**
 * 规范化媒体地址用于跨分页去重：剥离随请求变化的 `Expires` / `ssig` 签名参数，
 * 对带 `fid` 的播放页地址保留视频 ID，对微博视频 CDN 直链提取稳定文件名。
 */
internal fun canonicalMediaUrl(url: String): String {
    val trimmed = url.trim().substringBefore('#')
    if (trimmed.isBlank()) return ""
    val fid = com.cobo.app.screen.extractWeiboVideoFid(trimmed)
    if (!fid.isNullOrBlank()) return "fid:$fid"
    val base = trimmed.substringBefore('?')
    val fileName = base.substringAfterLast('/')
    if (fileName.isNotBlank() && (
            base.contains("weibocdn.com", ignoreCase = true) ||
                base.contains("sinaimg.cn", ignoreCase = true)
            )
    ) {
        return "file:$fileName"
    }
    return base
}

internal fun canonicalVideoToken(fid: String, url: String, cover: String = "", fallback: String = ""): String {
    val cleanFid = fid.trim()
    if (cleanFid.isNotBlank()) return "v:$cleanFid"
    val urlKey = canonicalMediaUrl(url)
    if (urlKey.isNotBlank()) return "v:$urlKey"
    val coverKey = canonicalMediaUrl(cover)
    if (coverKey.isNotBlank()) return "vc:$coverKey"
    return "vk:$fallback"
}

internal fun mediaWallDedupToken(item: MediaWallItem): String = when (item) {
    is MediaWallItem.Photo -> {
        val pid = item.pic.resolvedPicId()
        if (pid.isNotBlank()) "p:$pid"
        else "p:" + canonicalMediaUrl(item.pic.large.ifBlank { item.thumbUrl })
    }
    is MediaWallItem.Video -> canonicalVideoToken(
        fid = item.video.fid,
        url = item.video.url,
        cover = item.video.cover,
        fallback = "${item.status.id}:${item.key}",
    )
}

/**
 * 将视频秒数格式化为 `m:ss` 或 `h:mm:ss`，<= 0 时返回空串。
 */
fun formatAlbumDuration(seconds: Int): String {
    if (seconds <= 0) return ""
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) {
        "$h:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}"
    } else {
        "$m:${s.toString().padStart(2, '0')}"
    }
}

/**
 * 从微博列表中提取相册墙媒体条目：
 * - 个人主页传 `includeRetweeted = false`（仅展示本人发布的图文与视频）；
 * - 收藏夹传 `includeRetweeted = true`（保留原博图片与视频）。
 */
fun extractMediaWallItems(
    statuses: List<Status>,
    includeRetweeted: Boolean,
    filter: MediaWallFilter = MediaWallFilter.All,
): List<MediaWallItem> {
    if (statuses.isEmpty()) return emptyList()
    val result = ArrayList<MediaWallItem>()
    val seenKeys = HashSet<String>()

    fun addUnique(item: MediaWallItem) {
        val uniqueKey = if (seenKeys.add(item.key)) {
            item.key
        } else {
            "${item.key}#${result.size}"
        }
        val finalItem = if (uniqueKey == item.key) item else when (item) {
            is MediaWallItem.Photo -> item.copy(key = uniqueKey)
            is MediaWallItem.Video -> item.copy(key = uniqueKey)
        }
        val matches = when (filter) {
            MediaWallFilter.All -> true
            MediaWallFilter.Images -> !finalItem.isVideo
            MediaWallFilter.Videos -> finalItem.isVideo
        }
        if (matches) result.add(finalItem)
    }

    statuses.forEachIndexed { statusIdx, status ->
        val ownerKey = status.id.ifBlank { "idx_$statusIdx" }
        val sources = buildList {
            add(status)
            if (includeRetweeted) {
                status.retweeted?.let(::add)
            }
        }
        val seenMediaInPost = HashSet<String>()
        sources.forEachIndexed { sourceIdx, src ->
            val srcId = src.id.ifBlank { "${ownerKey}_s$sourceIdx" }
            val statusVideo = src.video?.takeIf { it.url.isNotBlank() }
            if (statusVideo != null) {
                val resolvedVideo = if (statusVideo.statusId.isBlank() && src.id.isNotBlank()) {
                    statusVideo.copy(statusId = src.id)
                } else {
                    statusVideo
                }
                val dedupToken = canonicalVideoToken(resolvedVideo.fid, resolvedVideo.url, resolvedVideo.cover, srcId)
                if (seenMediaInPost.add(dedupToken)) {
                    addUnique(
                        MediaWallItem.Video(
                            key = "v_${ownerKey}_${sourceIdx}_$srcId",
                            status = status,
                            video = resolvedVideo,
                        ),
                    )
                }
            }

            src.pics.forEachIndexed { picIdx, pic ->
                if (pic.isVideo) {
                    val cover = pic.thumb.ifBlank { pic.large }
                    val dedupToken = canonicalVideoToken(pic.videoFid, pic.videoUrl, cover, "${srcId}_$picIdx")
                    if (seenMediaInPost.add(dedupToken)) {
                        addUnique(
                            MediaWallItem.Video(
                                key = "mv_${ownerKey}_${sourceIdx}_$picIdx",
                                status = status,
                                video = VideoInfo(
                                    title = pic.videoTitle,
                                    cover = cover,
                                    url = pic.videoUrl,
                                    durationSec = pic.durationSec,
                                    fid = pic.videoFid,
                                    statusId = pic.videoStatusId.ifBlank { src.id },
                                ),
                            ),
                        )
                    }
                } else {
                    val thumb = pic.thumb.ifBlank { pic.large }
                    val dedupToken = "p:" + (pic.resolvedPicId().ifBlank { canonicalMediaUrl(pic.large.ifBlank { thumb }) })
                    if (thumb.isNotBlank() && seenMediaInPost.add(dedupToken)) {
                        addUnique(
                            MediaWallItem.Photo(
                                key = "p_${ownerKey}_${sourceIdx}_$picIdx",
                                status = status,
                                pic = pic,
                            ),
                        )
                    }
                }
            }

            if (statusVideo == null && src.pics.isEmpty()) {
                val bigUrl = src.bigPic?.url.orEmpty().trim()
                if (bigUrl.isNotBlank() && seenMediaInPost.add("p:$bigUrl")) {
                    addUnique(
                        MediaWallItem.Photo(
                            key = "bp_${ownerKey}_${sourceIdx}_$srcId",
                            status = status,
                            pic = Pic(thumb = bigUrl, large = bigUrl),
                        ),
                    )
                }
            }
        }
    }
    return result
}

/**
 * 提取相册墙中所有图片用于看图页连续左右翻页，同时返回 `itemKey -> photoIndex` 映射。
 */
fun mediaWallPhotoGallery(items: List<MediaWallItem>): Pair<List<Pic>, Map<String, Int>> {
    val pics = ArrayList<Pic>()
    val indexByKey = HashMap<String, Int>()
    for (item in items) {
        if (item is MediaWallItem.Photo) {
            indexByKey[item.key] = pics.size
            pics.add(item.pic)
        }
    }
    return pics to indexByKey
}

private fun stubStatusForMid(mid: String, createdAt: String = ""): Status = Status(
    id = mid,
    mid = mid,
    textHtml = "",
    createdAt = createdAt,
    source = "",
    user = null,
)

private fun epochSecondsToCreatedAt(seconds: Long): String =
    if (seconds > 0L) formatEpochMillis(seconds * 1000L, "yyyy-MM-dd HH:mm:ss") else ""

/**
 * 解析个人主页官方相册容器（`107803<uid>_-_photoall`）单页响应：
 * 同时兼容客户端 `api.weibo.cn/2/cardlist`（顶层 `cards`/`cardlistInfo`）与
 * 移动端 `m.weibo.cn/api/container/getSecond`（包裹在 `data` 内）。
 *
 * 每个 `card_type=47` 卡片带有一组 `pics[]`，其中内嵌了对应微博的 `mblog`（含 `pic_infos`
 * 实况图元信息），长按任意格即可直达原微博详情。
 */
internal fun parseProfilePhotoAllPage(
    root: JSONObject?,
    currentPage: Int,
    cursorPrefix: String = "pa",
    preserveAuthorUid: String? = null,
): ProfileMediaPage {
    val container = root?.optJSONObject("data") ?: root ?: return ProfileMediaPage(emptyList(), null)
    val cards = container.optJSONArray("cards") ?: return ProfileMediaPage(emptyList(), null)
    val items = ArrayList<MediaWallItem>()
    val seen = HashSet<String>()

    fun addPicEntry(picObj: JSONObject, cardFallbackMonth: String) {
        val mblogObj = picObj.optJSONObject("mblog")
        val parsedStatus = mblogObj?.let { Status.from(it) }
        val mid = parsedStatus?.id?.ifBlank { parsedStatus.mid }
            ?: mblogObj?.str("id")?.ifBlank { mblogObj.str("mid") }
            ?: picObj.str("mid").ifBlank { picObj.str("mblogid") }
        val fallbackCreatedAt = picObj.str("created_at")
            .ifBlank { epochSecondsToCreatedAt(picObj.optLong("timestamp", 0L).takeIf { it > 0L } ?: picObj.optLong("time", 0L)) }
        val fallbackMonth = normalizeMediaWallFallbackMonthLabel(
            rawYear = picObj.str("timeline_year"),
            rawMonth = picObj.str("timeline_month").ifBlank { cardFallbackMonth },
        )
        val ownerStatus = parsedStatus ?: stubStatusForMid(mid, fallbackCreatedAt)

        val picId = picObj.str("pic_id").ifBlank { picObj.str("pid") }
        val small = picObj.str("pic_small").ifBlank { picObj.str("pic_middle") }
        val middle = picObj.str("pic_middle").ifBlank { small }
        val big = picObj.str("pic_big")
            .ifBlank { picObj.str("pic_mw2000") }
            .ifBlank { picObj.str("pic_ori") }
            .ifBlank { middle }
            .ifBlank { small }
        val thumb = small.ifBlank { middle }.ifBlank { big }

        val matchedRich = if (picId.isNotBlank() && parsedStatus != null) {
            parsedStatus.pics.firstOrNull { it.resolvedPicId() == picId || it.pid == picId }
        } else {
            null
        }

        if (matchedRich != null && matchedRich.isVideo) {
            val dedup = "v:" + (matchedRich.videoFid.ifBlank { matchedRich.videoUrl })
            if (seen.add(dedup)) {
                items.add(
                    MediaWallItem.Video(
                        key = "pa_v_${mid}_${picId.ifBlank { items.size.toString() }}",
                        status = ownerStatus,
                        video = VideoInfo(
                            title = matchedRich.videoTitle,
                            cover = matchedRich.thumb.ifBlank { thumb },
                            url = matchedRich.videoUrl,
                            durationSec = matchedRich.durationSec,
                            fid = matchedRich.videoFid,
                            statusId = matchedRich.videoStatusId.ifBlank { ownerStatus.id },
                        ),
                        fallbackMonthLabel = fallbackMonth,
                    ),
                )
            }
            return
        }

        val resolvedThumb = matchedRich?.thumb?.ifBlank { thumb } ?: thumb
        val resolvedLarge = matchedRich?.large?.ifBlank { big } ?: big
        if (resolvedThumb.isBlank() && resolvedLarge.isBlank()) return
        val fallbackLive = liveVideoUrl(picObj).ifBlank {
            val rawVideo = picObj.str("video").ifBlank { picObj.str("videoSrc") }.ifBlank { picObj.str("video_hd") }
            if (rawVideo.isNotBlank() && !picObj.str("type").equals("gif", ignoreCase = true)) {
                livePlayUrl(rawVideo)
            } else {
                ""
            }
        }
        val resolvedPic = matchedRich?.copy(
            thumb = resolvedThumb.ifBlank { resolvedLarge },
            large = resolvedLarge.ifBlank { resolvedThumb },
            live = matchedRich.live.ifBlank { fallbackLive },
            pid = matchedRich.pid.ifBlank { picId },
        ) ?: Pic(
            thumb = resolvedThumb.ifBlank { resolvedLarge },
            large = resolvedLarge.ifBlank { resolvedThumb },
            live = fallbackLive,
            pid = picId,
        )
        val dedup = "p:" + (picId.ifBlank { resolvedPic.large.ifBlank { resolvedPic.thumb } })
        if (!seen.add(dedup)) return
        items.add(
            MediaWallItem.Photo(
                key = "pa_${mid}_${picId.ifBlank { items.size.toString() }}",
                status = ownerStatus,
                pic = resolvedPic,
                fallbackMonthLabel = fallbackMonth,
            ),
        )
    }

    fun inspectCard(card: JSONObject) {
        val cardMonth = normalizeMediaWallFallbackMonthLabel(
            rawYear = card.str("timeline_year"),
            rawMonth = card.str("timeline_month").ifBlank { card.str("title") },
        )
        val pics = card.optJSONArray("pics") ?: card.optJSONArray("pic_items")
        if (pics != null && pics.length() > 0) {
            for (i in 0 until pics.length()) {
                pics.optJSONObject(i)?.let { addPicEntry(it, cardMonth) }
            }
            return
        }
        val mblog = card.optJSONObject("mblog")?.takeUnless { it.shouldDropAsPromoted(preserveAuthorUid = preserveAuthorUid) }
        if (mblog != null) {
            Status.from(mblog)?.let { st ->
                extractMediaWallItems(listOf(st), includeRetweeted = false, filter = MediaWallFilter.Images)
                    .forEach { entry ->
                        val dedup = when (entry) {
                            is MediaWallItem.Photo -> "p:" + (entry.pic.resolvedPicId().ifBlank { entry.pic.large.ifBlank { entry.thumbUrl } })
                            is MediaWallItem.Video -> "v:" + (entry.video.fid.ifBlank { entry.video.url })
                        }
                        if (seen.add(dedup)) items.add(entry)
                    }
            }
        }
    }

    for (i in 0 until cards.length()) {
        val card = cards.optJSONObject(i) ?: continue
        inspectCard(card)
        val group: JSONArray? = card.optJSONArray("card_group")
        if (group != null) {
            for (j in 0 until group.length()) {
                group.optJSONObject(j)?.let(::inspectCard)
            }
        }
    }

    val info = container.optJSONObject("cardlistInfo")
    val nextSince = info?.str("since_id")?.trim()?.takeIf { it.isNotBlank() && it != "0" }
    val nextPage = info?.optInt("page", 0) ?: 0
    val nextCursor = when {
        items.isEmpty() -> null
        nextSince != null -> "${cursorPrefix}_s:$nextSince"
        nextPage > currentPage -> "${cursorPrefix}_p:$nextPage"
        else -> null
    }
    return ProfileMediaPage(items = items, nextCursor = nextCursor)
}

/**
 * 解析网页端相册墙接口（`weibo.com/ajax/profile/getImageWall`）单页响应。
 */
internal fun parseProfileImageWallPage(root: JSONObject?): ProfileMediaPage {
    val data = root?.optJSONObject("data") ?: return ProfileMediaPage(emptyList(), null)
    val list = data.optJSONArray("list") ?: return ProfileMediaPage(emptyList(), null)
    val items = ArrayList<MediaWallItem>(list.length())
    val seen = HashSet<String>()
    for (i in 0 until list.length()) {
        val entry = list.optJSONObject(i) ?: continue
        val pid = entry.str("pid")
        if (pid.isBlank() || !seen.add(pid)) continue
        val mid = entry.str("mid")
        val live = liveVideoUrl(entry).ifBlank {
            val rawVideo = entry.str("video").ifBlank { entry.str("videoSrc") }.ifBlank { entry.str("video_hd") }
            if (rawVideo.isNotBlank() && !entry.str("type").equals("gif", ignoreCase = true)) {
                livePlayUrl(rawVideo)
            } else {
                ""
            }
        }
        val fallbackCreatedAt = entry.str("created_at")
            .ifBlank { epochSecondsToCreatedAt(entry.optLong("time", 0L).takeIf { it > 0L } ?: entry.optLong("timestamp", 0L)) }
        val fallbackMonth = normalizeMediaWallFallbackMonthLabel(
            rawYear = entry.str("timeline_year"),
            rawMonth = entry.str("timeline_month"),
        )
        val pic = Pic(
            thumb = "https://wx3.sinaimg.cn/orj480/$pid.jpg",
            large = "https://wx3.sinaimg.cn/large/$pid.jpg",
            live = live,
            pid = pid,
        )
        items.add(
            MediaWallItem.Photo(
                key = "iw_${mid}_$pid",
                status = stubStatusForMid(mid, fallbackCreatedAt),
                pic = pic,
                fallbackMonthLabel = fallbackMonth,
            ),
        )
    }
    val nextSince = data.str("since_id")
    val nextCursor = if (items.isNotEmpty() && nextSince.isNotBlank() && nextSince != "0") {
        "iw:$nextSince"
    } else {
        null
    }
    return ProfileMediaPage(items = items, nextCursor = nextCursor)
}

/**
 * 从个人主页专用视频分页结果中提取视频墙条目，自动过滤尾部的非本人推荐视频并去重。
 */
internal fun extractProfileVideoWallItems(uid: String, page: FeedPage): Pair<List<MediaWallItem>, String?> {
    val filtered = filterUserStatusesPage(uid, page)
    if (filtered.items.isEmpty()) return emptyList<MediaWallItem>() to null
    val out = ArrayList<MediaWallItem>()
    val seen = HashSet<String>()
    for (status in filtered.items) {
        val own = extractMediaWallItems(listOf(status), includeRetweeted = false, filter = MediaWallFilter.Videos)
        val picked = own.ifEmpty {
            extractMediaWallItems(listOf(status), includeRetweeted = true, filter = MediaWallFilter.Videos)
        }
        for (item in picked) {
            if (seen.add(mediaWallDedupToken(item))) out.add(item)
        }
    }
    return out to filtered.sinceId
}
