package com.cobo.app.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import com.cobo.app.App
import com.cobo.app.data.Status
import com.cobo.app.data.parseWeiboTimeMillis
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.epochMillisOfDate
import com.cobo.app.platform.epochYear
import com.cobo.app.platform.formatEpochMillis
import com.cobo.app.ui.PublishRailAnchoredPopup
import com.cobo.app.ui.verticalRailPopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Button
import io.github.suqi8.coui.kmp.basic.DatePicker
import io.github.suqi8.coui.kmp.basic.DateValue
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.basic.couiTopAppBarActionItem
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Filter
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.LocalContentColor

/** 发布类型。原创走服务端 `feature=1`，赞走单独接口，其余是「不限定」。 */
enum class ProfilePublishFilter(val label: String, val feature: Int?, val fromLikes: Boolean = false) {
    All("全部微博", null),
    Original("原创微博", 1),
    Likes("他的赞", null, fromLikes = true),
    ;

    /** 下拉菜单里展示给用户的选项文案；查看自己主页时显示为「我的赞」。 */
    fun displayLabel(isSelf: Boolean): String = if (this == Likes && isSelf) "我的赞" else label

    /** 顶部分段胶囊「微博」格上显示的标签文案；默认态简写为「微博」。 */
    fun tabLabel(isSelf: Boolean): String = when (this) {
        All -> "微博"
        Original -> "原创微博"
        Likes -> if (isSelf) "我的赞" else "他的赞"
    }
}

/** 内容类型。服务端只认一个 feature 值，其余组合在本地再筛一遍。 */
enum class ProfileContentFilter(val label: String, val feature: Int?) {
    All("全部", null),
    Video("视频", 3),
    Image("图片", 2),
}

/**
 * 起始与结束日期范围筛选（闭区间 `[start 00:00:00, end 次日 00:00:00)`）。
 * 支持只设起始时间、只设结束时间或同时设置起止时间；若 `start > end`，通过 [normalized] 自动纠正顺序。
 */
data class ProfileDateFilter(
    val start: DateValue? = null,
    val end: DateValue? = null,
) {
    val active: Boolean get() = start != null || end != null

    val startMillis: Long?
        get() = normalized().start?.let { epochMillisOfDate(it.year, it.month, it.day) }

    val endMillis: Long?
        get() = normalized().end?.let { nextDateValue(it) }?.let { epochMillisOfDate(it.year, it.month, it.day) }

    fun normalized(): ProfileDateFilter {
        val s = start
        val e = end
        return if (s != null && e != null && compareDateValue(s, e) > 0) {
            ProfileDateFilter(start = e, end = s)
        } else {
            this
        }
    }

    fun describe(): String? {
        val norm = normalized()
        val s = norm.start
        val e = norm.end
        return when {
            s != null && e != null -> if (s == e) formatDateValue(s) else "${formatDateValue(s)} - ${formatDateValue(e)}"
            s != null -> "${formatDateValue(s)} 起"
            e != null -> "至 ${formatDateValue(e)}"
            else -> null
        }
    }

    /** 解析不出时间的条目按「保留」处理，宁可多给一条，也不因为格式差异把内容吞掉。 */
    internal fun contains(millis: Long): Boolean {
        if (!active || millis <= 0L) return true
        val startMs = startMillis
        val endMs = endMillis
        if (startMs != null && millis < startMs) return false
        if (endMs != null && millis >= endMs) return false
        return true
    }
}

/** 个人主页筛选状态。revision 变化时主页列表会清空并按新条件重拉。 */
@Stable
class ProfileFilterState {
    var publish by mutableStateOf(ProfilePublishFilter.All)
        private set
    var content by mutableStateOf(ProfileContentFilter.All)
        private set
    var date by mutableStateOf(ProfileDateFilter())
        private set
    var query by mutableStateOf("")
        private set
    var revision by mutableIntStateOf(0)
        private set

    val active: Boolean
        get() = publish != ProfilePublishFilter.All ||
            content != ProfileContentFilter.All ||
            date.active ||
            query.isNotEmpty()

    /** 仅弹窗里的内容类型 / 时间条件是否生效（发布类型已收进「微博 ⌄」分段下拉）。 */
    val sheetFilterActive: Boolean
        get() = content != ProfileContentFilter.All || date.active

    /** 交给列表接口的 feature；她的赞走自己的接口，不用这个值。 */
    val serverFeature: Int?
        get() = if (publish.fromLikes) null else content.feature ?: publish.feature

    /** 需要通过桌面端 `searchProfile` 直查服务端的复合条件：关键词、日期区间，或“原创 + 图片/视频”组合。 */
    val usesProfileSearch: Boolean
        get() = !publish.fromLikes && (
            query.isNotBlank() ||
                date.active ||
                (publish == ProfilePublishFilter.Original && content != ProfileContentFilter.All)
            )

    internal fun toSearchQuery(): com.cobo.app.data.ProfileSearchQuery =
        com.cobo.app.data.ProfileSearchQuery(
            query = query,
            startMillis = date.startMillis,
            endMillis = date.endMillis,
            originalOnly = publish == ProfilePublishFilter.Original,
            serverFeature = content.feature ?: publish.feature,
        )

    fun update(
        publish: ProfilePublishFilter = this.publish,
        content: ProfileContentFilter = this.content,
        date: ProfileDateFilter = this.date,
        query: String = this.query,
    ) {
        val normalizedDate = date.normalized()
        val normalizedQuery = query.trim()
        if (
            this.publish == publish &&
            this.content == content &&
            this.date == normalizedDate &&
            this.query == normalizedQuery
        ) return
        this.publish = publish
        this.content = content
        this.date = normalizedDate
        this.query = normalizedQuery
        revision++
    }

    fun clear() = update(ProfilePublishFilter.All, ProfileContentFilter.All, ProfileDateFilter(), "")

    /** 仅清除弹窗条件（内容类型与时间），保留「微博 ⌄」下拉选择的发布类型。 */
    fun clearSheetFilters() = update(content = ProfileContentFilter.All, date = ProfileDateFilter())
}

internal fun ProfileFilterState.matches(status: Status, matchQuery: Boolean = true): Boolean {
    if (!matchesContent(status, content)) return false
    if (!matchesPublish(status, publish)) return false
    if (date.active) {
        val millis = parseWeiboTimeMillis(status.createdAt)
        if (!date.contains(millis)) return false
    }
    if (matchQuery && query.isNotEmpty() && !matchesQuery(status, query)) return false
    return true
}

internal data class ProfileLoadBatchOutcome(
    val end: Boolean,
    val filterScanPaused: Boolean,
)

internal fun evaluateProfileLoadBatchOutcome(
    filterActive: Boolean,
    ended: Boolean,
    added: Int,
    pages: Int,
    hasNextCursor: Boolean,
): ProfileLoadBatchOutcome {
    val end = ended || (added == 0 && !filterActive && pages >= 3)
    val scanPaused = !end && filterActive && added == 0 && hasNextCursor
    return ProfileLoadBatchOutcome(end = end, filterScanPaused = scanPaused)
}

private fun matchesContent(status: Status, content: ProfileContentFilter): Boolean = when (content) {
    ProfileContentFilter.All -> true
    ProfileContentFilter.Video -> status.video != null
    ProfileContentFilter.Image -> status.pics.isNotEmpty()
}

private fun matchesPublish(status: Status, publish: ProfilePublishFilter): Boolean = when (publish) {
    ProfilePublishFilter.All -> true
    ProfilePublishFilter.Original -> status.retweeted == null
    // 赞列表本身就是来源约束，这里不再按转发与否过滤。
    ProfilePublishFilter.Likes -> true
}

private fun matchesQuery(status: Status, query: String): Boolean {
    val keyword = query.trim()
    if (keyword.isEmpty()) return true
    if (status.plainText.contains(keyword, ignoreCase = true)) return true
    if (status.video?.title?.contains(keyword, ignoreCase = true) == true) return true
    val quoted = status.retweeted ?: return false
    if (quoted.plainText.contains(keyword, ignoreCase = true)) return true
    return quoted.video?.title?.contains(keyword, ignoreCase = true) == true
}

/** 为顶栏「更多」菜单折叠后的「筛选与显示」二级菜单生成选项列表。 */
fun buildProfileFilterMenuItems(
    filter: ProfileFilterState,
    onOpenDateFilter: () -> Unit,
    groupByTime: Boolean = App.settings.profileMediaGroupByTime,
    onToggleGroupByTime: () -> Unit = {
        App.settings.applyProfileMediaGroupByTime(!App.settings.profileMediaGroupByTime)
    },
    waterfallAggregate: Boolean = App.settings.profileMediaWaterfallAggregate,
    onToggleWaterfallAggregate: () -> Unit = {
        App.settings.applyProfileMediaWaterfallAggregate(!App.settings.profileMediaWaterfallAggregate)
    },
    onDismiss: () -> Unit = {},
): List<DropdownItem> = buildList {
    ProfileContentFilter.entries.forEach { option ->
        add(
            DropdownItem(
                text = option.label,
                selected = filter.content == option,
                onClick = {
                    onDismiss()
                    filter.update(content = option)
                },
            ),
        )
    }
    add(
        DropdownItem(
            text = "按时间过滤",
            summary = filter.date.describe(),
            selected = filter.date.active,
            onClick = {
                onDismiss()
                onOpenDateFilter()
            },
        ),
    )
    add(
        DropdownItem(
            text = "按时间分组",
            selected = groupByTime,
            onClick = {
                onDismiss()
                onToggleGroupByTime()
            },
        ),
    )
    add(
        DropdownItem(
            text = "瀑布流聚合",
            selected = waterfallAggregate,
            onClick = {
                onDismiss()
                onToggleWaterfallAggregate()
            },
        ),
    )
}

/** 折叠到「更多」菜单后在「筛选与显示」项下方展示当前激活筛选摘要。 */
fun profileFilterMenuSummary(
    filter: ProfileFilterState,
    groupByTime: Boolean = App.settings.profileMediaGroupByTime,
    waterfallAggregate: Boolean = App.settings.profileMediaWaterfallAggregate,
): String? {
    val parts = buildList {
        if (filter.content != ProfileContentFilter.All) add(filter.content.label)
        if (filter.date.active) add(filter.date.describe() ?: "时间范围")
        if (groupByTime) add("按时间分组")
        if (waterfallAggregate) add("瀑布流聚合")
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

/** 主页右上角「微博筛选」下拉菜单（全部 / 视频 / 图片 + 底部「按时间过滤」/「按时间分组」），复用顶栏「更多」下拉菜单样式。 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
fun ProfileContentFilterAction(
    filter: ProfileFilterState,
    onOpenDateFilter: () -> Unit,
    modifier: Modifier = Modifier,
    groupByTime: Boolean = App.settings.profileMediaGroupByTime,
    onToggleGroupByTime: () -> Unit = {
        App.settings.applyProfileMediaGroupByTime(!App.settings.profileMediaGroupByTime)
    },
    waterfallAggregate: Boolean = App.settings.profileMediaWaterfallAggregate,
    onToggleWaterfallAggregate: () -> Unit = {
        App.settings.applyProfileMediaWaterfallAggregate(!App.settings.profileMediaWaterfallAggregate)
    },
    railAnchored: Boolean = false,
    expandedOverride: Boolean? = null,
    onExpandedChange: ((Boolean) -> Unit)? = null,
    anchorBounds: IntRect = IntRect.Zero,
) {
    var internalExpanded by remember { mutableStateOf(false) }
    val expanded = expandedOverride ?: internalExpanded
    val setExpanded: (Boolean) -> Unit = onExpandedChange ?: { internalExpanded = it }
    val active = filter.sheetFilterActive
    val latestBounds by rememberUpdatedState(anchorBounds)
    val entries = listOf(
        DropdownEntry(
            items = ProfileContentFilter.entries.map { option ->
                DropdownItem(
                    text = option.label,
                    selected = filter.content == option,
                    onClick = {
                        setExpanded(false)
                        filter.update(content = option)
                    },
                )
            },
        ),
        DropdownEntry(
            items = listOf(
                DropdownItem(
                    text = "按时间过滤",
                    summary = filter.date.describe(),
                    selected = filter.date.active,
                    onClick = {
                        setExpanded(false)
                        onOpenDateFilter()
                    },
                ),
                DropdownItem(
                    text = "按时间分组",
                    selected = groupByTime,
                    onClick = {
                        setExpanded(false)
                        onToggleGroupByTime()
                    },
                ),
                DropdownItem(
                    text = "瀑布流聚合",
                    selected = waterfallAggregate,
                    onClick = {
                        setExpanded(false)
                        onToggleWaterfallAggregate()
                    },
                ),
            ),
        ),
    )
    if (railAnchored) {
        var popupMounted by remember { mutableStateOf(false) }
        if (expanded) popupMounted = true
        PublishRailAnchoredPopup(
            ownerKey = "profile_filter_popup",
            buttonBounds = anchorBounds,
            active = popupMounted,
        ) {
            OverlayCascadingListPopup(
                show = expanded,
                entries = entries,
                popupPositionProvider = remember { verticalRailPopupPositionProvider { latestBounds } },
                onDismissRequest = { setExpanded(false) },
                onDismissFinished = { if (!expanded) popupMounted = false },
            )
        }
        return
    }
    Box(modifier) {
        HighlightedIconButton(
            onClick = { setExpanded(true) },
            modifier = Modifier
                .couiTopAppBarActionItem()
                .testTag("profile_filter"),
        ) {
            Icon(
                imageVector = COUIIcons.Filter,
                contentDescription = "微博筛选",
                tint = if (active) COUITheme.colorScheme.primary else LocalContentColor.current,
            )
        }
        OverlayCascadingListPopup(
            show = expanded,
            entries = entries,
            popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
            onDismissRequest = { setExpanded(false) },
        )
    }
}

/** 个人主页、超话页与「我」页共用的可展开微博关键词搜索顶栏。 */
@Composable
fun ProfileTopAppBarSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSearch: (String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "搜索微博关键词",
    searchButtonContentDescription: String = "搜索微博",
    showSearchButton: Boolean = true,
    cancelText: String? = "取消",
    backdrop: Backdrop? = LocalBackdrop.current,
    titleContent: @Composable () -> Unit,
    extraActions: (@Composable RowScope.() -> Unit)? = null,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    TopAppBarSearchBar(
        query = query,
        onQueryChange = onQueryChange,
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = modifier
            .fillMaxWidth()
            .onPreviewKeyEvent { event ->
                val enter = event.key == Key.Enter ||
                    event.key == Key.NumPadEnter ||
                    event.key == Key.Search
                if (expanded && event.type == KeyEventType.KeyDown && enter) {
                    keyboard?.hide()
                    focusManager.clearFocus()
                    onSearch(query)
                    true
                } else {
                    false
                }
            },
        placeholder = placeholder,
        cancelText = cancelText,
        onSearch = onSearch,
        onCancel = onCancel,
        showSearchButton = showSearchButton,
        searchButtonContentDescription = searchButtonContentDescription,
        backdrop = backdrop,
        gradientColor = Color.Transparent,
        titleContent = titleContent,
        extraActions = extraActions,
        trailingIcon = {
            if (query.isNotEmpty()) {
                ProfileSearchClearButton(onClick = { onQueryChange("") })
            }
        },
    )
}

@Composable
private fun ProfileSearchClearButton(onClick: () -> Unit) {
    val clearTint = COUITheme.colorScheme.onSurface.copy(alpha = 0.28f)
    Canvas(
        modifier = Modifier
            .size(36.dp)
            .semantics { contentDescription = "清除" }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        val unit = size.width / 36f
        drawCircle(clearTint, radius = 9f * unit)
        val path = Path().apply {
            moveTo(18f, 16.868f)
            lineTo(15.031f, 13.898f)
            lineTo(13.899f, 15.03f)
            lineTo(16.869f, 18f)
            lineTo(13.898f, 20.97f)
            lineTo(15.03f, 22.101f)
            lineTo(18f, 19.131f)
            lineTo(20.97f, 22.101f)
            lineTo(22.102f, 20.969f)
            lineTo(19.132f, 18f)
            lineTo(22.101f, 15.03f)
            lineTo(20.969f, 13.899f)
            close()
        }
        withTransform({ scale(unit, unit, Offset.Zero) }) {
            drawPath(path, Color.White)
        }
    }
}

private enum class DateRangeField { Start, End }

/** 个人主页时间范围选择底栏面板，使用 COUI [DatePicker] 选择起始与结束时间。 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
fun ProfileDateRangeSheet(
    show: Boolean,
    filter: ProfileFilterState,
    onDismissRequest: () -> Unit,
) {
    val today = remember(show) { todayDateValue() }
    val minYear = 2010
    val yearRange = remember(today.year) { minYear..maxOf(today.year, minYear) }
    val defaultStart = remember(today) {
        oneMonthBefore(today).let { if (it.year < minYear) DateValue(minYear, 1, 1) else it }
    }
    var editingField by remember(show) { mutableStateOf(DateRangeField.Start) }
    var startDate by remember(show) { mutableStateOf(filter.date.start ?: defaultStart) }
    var endDate by remember(show) { mutableStateOf(filter.date.end ?: today) }

    OverlayBottomSheet(
        show = show,
        title = "按时间筛选",
        showDragHandle = true,
        endAction = {
            if (filter.date.active) {
                TextButton(
                    text = "清除",
                    onClick = {
                        filter.update(date = ProfileDateFilter())
                        onDismissRequest()
                    },
                )
            } else {
                TextButton(
                    text = "重置",
                    onClick = {
                        startDate = defaultStart
                        endDate = today
                        editingField = DateRangeField.Start
                    },
                )
            }
        },
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DateRangeFieldCard(
                    label = "起始时间",
                    value = formatDateValue(startDate),
                    selected = editingField == DateRangeField.Start,
                    onClick = { editingField = DateRangeField.Start },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_date_start"),
                )
                Text(
                    text = "至",
                    style = COUITheme.textStyles.footnote1,
                    color = COUITheme.colorScheme.onSurfaceSecondary,
                )
                DateRangeFieldCard(
                    label = "结束时间",
                    value = formatDateValue(endDate),
                    selected = editingField == DateRangeField.End,
                    onClick = { editingField = DateRangeField.End },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("profile_date_end"),
                )
            }
            key(editingField) {
                DatePicker(
                    value = if (editingField == DateRangeField.Start) startDate else endDate,
                    onValueChange = { picked ->
                        if (editingField == DateRangeField.Start) {
                            startDate = picked
                            if (compareDateValue(picked, endDate) > 0) {
                                endDate = picked
                            }
                        } else {
                            endDate = picked
                            if (compareDateValue(picked, startDate) < 0) {
                                startDate = picked
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_date_picker"),
                    yearRange = yearRange,
                    yearLabel = { "${it}年" },
                    monthLabel = { "${it}月" },
                    dayLabel = { "${it}日" },
                    yearColumnWidth = 88.dp,
                    monthColumnWidth = 76.dp,
                    dayColumnWidth = 76.dp,
                )
            }
            Button(
                onClick = {
                    filter.update(date = ProfileDateFilter(start = startDate, end = endDate).normalized())
                    onDismissRequest()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_date_apply"),
            ) {
                Text("应用时间筛选")
            }
        }
    }
}

@Composable
private fun DateRangeFieldCard(
    label: String,
    value: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    val bgColor = if (selected) {
        COUITheme.colorScheme.primary.copy(alpha = 0.08f)
    } else {
        COUITheme.colorScheme.surfaceContainer
    }
    val borderColor = if (selected) COUITheme.colorScheme.primary else COUITheme.colorScheme.dividerLine
    val borderWidth = if (selected) 1.5.dp else 1.dp
    Column(
        modifier = modifier
            .clip(shape)
            .background(bgColor)
            .border(borderWidth, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = COUITheme.textStyles.footnote1,
            color = if (selected) COUITheme.colorScheme.primary else COUITheme.colorScheme.onSurfaceSecondary,
        )
        Text(
            text = value,
            style = COUITheme.textStyles.title4,
            fontWeight = FontWeight.Medium,
            color = COUITheme.colorScheme.onSurface,
        )
    }
}

internal fun compareDateValue(a: DateValue, b: DateValue): Int =
    compareValuesBy(a, b, { it.year }, { it.month }, { it.day })

internal fun formatDateValue(d: DateValue): String =
    "${d.year}-${d.month.toString().padStart(2, '0')}-${d.day.toString().padStart(2, '0')}"

internal fun nextDateValue(d: DateValue): DateValue {
    val maxDay = daysInMonth(d.year, d.month)
    return when {
        d.day < maxDay -> d.copy(day = d.day + 1)
        d.month < 12 -> DateValue(d.year, d.month + 1, 1)
        else -> DateValue(d.year + 1, 1, 1)
    }
}

internal fun todayDateValue(nowMillis: Long = currentTimeMillis()): DateValue {
    val parts = formatEpochMillis(nowMillis, "yyyy-M-d").split('-')
    val y = parts.getOrNull(0)?.toIntOrNull()
    val m = parts.getOrNull(1)?.toIntOrNull()
    val d = parts.getOrNull(2)?.toIntOrNull()
    return if (y != null && m != null && d != null) {
        val clampedM = m.coerceIn(1, 12)
        DateValue(y, clampedM, d.coerceIn(1, daysInMonth(y, clampedM)))
    } else {
        DateValue(epochYear(nowMillis), 1, 1)
    }
}

internal fun oneMonthBefore(date: DateValue): DateValue {
    val (prevYear, prevMonth) = if (date.month <= 1) (date.year - 1) to 12 else date.year to (date.month - 1)
    val clampedDay = date.day.coerceAtMost(daysInMonth(prevYear, prevMonth))
    return DateValue(prevYear, prevMonth, clampedDay)
}

private fun daysInMonth(year: Int, month: Int): Int = when (month) {
    1, 3, 5, 7, 8, 10, 12 -> 31
    4, 6, 9, 11 -> 30
    else -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
}
