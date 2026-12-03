package com.cobo.app.screen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import com.cobo.app.data.Status
import com.cobo.app.data.parseWeiboTimeMillis
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.epochMillisOfDate
import com.cobo.app.platform.epochYear
import io.github.suqi8.coui.kmp.basic.Button
import io.github.suqi8.coui.kmp.basic.Chip
import io.github.suqi8.coui.kmp.basic.DropdownEntry
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.FlowLayout
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.overlay.OverlayCascadingListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme

/** 发布类型。原创走服务端 `feature=1`，赞走单独接口，其余是「不限定」。 */
enum class ProfilePublishFilter(val label: String, val feature: Int?, val fromLikes: Boolean = false) {
    All("全部微博", null),
    Original("原创微博", 1),
    Likes("她的赞", null, fromLikes = true),
}

/** 内容类型。服务端只认一个 feature 值，其余组合在本地再筛一遍。 */
enum class ProfileContentFilter(val label: String, val feature: Int?) {
    All("全部", null),
    Video("视频", 3),
    Image("图片", 2),
}

/**
 * 按年 / 月 / 日筛选，缺哪一级就放宽到哪一级：
 * 只选年 = 整年，选到月 = 整月，选到日 = 当天。
 */
data class ProfileDateFilter(
    val year: Int? = null,
    val month: Int? = null,
    val day: Int? = null,
) {
    val active: Boolean get() = year != null

    val startMillis: Long?
        get() {
            val y = year ?: return null
            return epochMillisOfDate(y, month ?: 1, day ?: 1)
        }

    val endMillis: Long?
        get() {
            val y = year ?: return null
            val m = month
            val d = day
            return when {
                m == null -> epochMillisOfDate(y + 1, 1, 1)
                d == null -> if (m == 12) epochMillisOfDate(y + 1, 1, 1) else epochMillisOfDate(y, m + 1, 1)
                else -> epochMillisOfDate(y, m, d) + DayMillis
            }
        }

    fun describe(): String? {
        val y = year ?: return null
        return when {
            day != null -> "${y}年${month ?: 1}月${day}日"
            month != null -> "${y}年${month}月"
            else -> "${y}年"
        }
    }

    /** 解析不出时间的条目按「保留」处理，宁可多给一条，也不因为格式差异把内容吞掉。 */
    internal fun contains(millis: Long): Boolean {
        if (!active || millis <= 0L) return true
        val start = startMillis
        val end = endMillis
        if (start != null && millis < start) return false
        if (end != null && millis >= end) return false
        return true
    }

    private companion object {
        const val DayMillis = 86_400_000L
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
    var revision by mutableIntStateOf(0)
        private set

    val active: Boolean
        get() = publish != ProfilePublishFilter.All || content != ProfileContentFilter.All || date.active

    /** 交给列表接口的 feature；她的赞走自己的接口，不用这个值。 */
    val serverFeature: Int?
        get() = if (publish.fromLikes) null else content.feature ?: publish.feature

    fun update(
        publish: ProfilePublishFilter = this.publish,
        content: ProfileContentFilter = this.content,
        date: ProfileDateFilter = this.date,
    ) {
        if (this.publish == publish && this.content == content && this.date == date) return
        this.publish = publish
        this.content = content
        this.date = date
        revision++
    }

    fun clear() = update(ProfilePublishFilter.All, ProfileContentFilter.All, ProfileDateFilter())
}

internal fun ProfileFilterState.matches(status: Status): Boolean {
    if (!matchesContent(status, content)) return false
    if (!matchesPublish(status, publish)) return false
    if (date.active) {
        val millis = parseWeiboTimeMillis(status.createdAt)
        if (!date.contains(millis)) return false
    }
    return true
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

/** 已选条件的摘要条，吸在三栏 Tab 下面；每个条件可以单独关掉。 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
fun ProfileFilterSummaryRow(filter: ProfileFilterState, onEdit: () -> Unit = {}) {
    if (!filter.active) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (filter.publish != ProfilePublishFilter.All) {
            Chip(
                selected = false,
                onClick = onEdit,
                label = filter.publish.label,
                onDismiss = { filter.update(publish = ProfilePublishFilter.All) },
            )
        }
        if (filter.content != ProfileContentFilter.All) {
            Chip(
                selected = false,
                onClick = onEdit,
                label = filter.content.label,
                onDismiss = { filter.update(content = ProfileContentFilter.All) },
            )
        }
        filter.date.describe()?.let { label ->
            Chip(
                selected = false,
                onClick = onEdit,
                label = label,
                onDismiss = { filter.update(date = ProfileDateFilter()) },
            )
        }
        TextButton(
            text = "清除",
            onClick = { filter.clear() },
        )
    }
}

/** 底栏筛选面板：发布类型 / 内容类型 / 时间三组，一次应用。 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
fun ProfileFilterSheet(
    show: Boolean,
    filter: ProfileFilterState,
    onDismissRequest: () -> Unit,
) {
    var publish by remember(show) { mutableStateOf(filter.publish) }
    var content by remember(show) { mutableStateOf(filter.content) }
    var date by remember(show) { mutableStateOf(filter.date) }

    OverlayBottomSheet(
        show = show,
        title = "筛选",
        showDragHandle = true,
        endAction = {
            TextButton(
                text = "重置",
                onClick = {
                    publish = ProfilePublishFilter.All
                    content = ProfileContentFilter.All
                    date = ProfileDateFilter()
                },
            )
        },
        onDismissRequest = onDismissRequest,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FilterSection(title = "发布类型") {
                ProfilePublishFilter.entries.forEach { option ->
                    Chip(
                        selected = publish == option,
                        onClick = { publish = option },
                        label = option.label,
                    )
                }
            }
            FilterSection(title = "内容类型") {
                ProfileContentFilter.entries.forEach { option ->
                    Chip(
                        selected = content == option,
                        onClick = { content = option },
                        label = option.label,
                    )
                }
            }
            FilterSection(title = "时间") {
                DatePill(
                    label = date.year?.let { "${it}年" } ?: "年份",
                    selected = date.year != null,
                    options = buildList {
                        add(DropdownItem(text = "不限", selected = date.year == null, onClick = { date = ProfileDateFilter() }))
                        val nowYear = epochYear(currentTimeMillis())
                        for (y in nowYear downTo 2010) {
                            add(DropdownItem(text = "${y}年", selected = date.year == y, onClick = {
                                date = ProfileDateFilter(year = y)
                            }))
                        }
                    },
                )
                DatePill(
                    label = date.month?.let { "${it}月" } ?: "月份",
                    selected = date.month != null,
                    enabled = date.year != null,
                    options = buildList {
                        add(DropdownItem(text = "不限", selected = date.month == null, onClick = {
                            date = date.copy(month = null, day = null)
                        }))
                        for (m in 1..12) {
                            add(DropdownItem(text = "${m}月", selected = date.month == m, onClick = {
                                date = date.copy(month = m, day = null)
                            }))
                        }
                    },
                )
                DatePill(
                    label = date.day?.let { "${it}日" } ?: "日期",
                    selected = date.day != null,
                    enabled = date.month != null,
                    options = buildList {
                        add(DropdownItem(text = "不限", selected = date.day == null, onClick = {
                            date = date.copy(day = null)
                        }))
                        val maxDay = daysInMonth(date.year ?: 2000, date.month ?: 1)
                        for (d in 1..maxDay) {
                            add(DropdownItem(text = "${d}日", selected = date.day == d, onClick = {
                                date = date.copy(day = d)
                            }))
                        }
                    },
                )
            }
            Button(
                onClick = {
                    filter.update(publish = publish, content = content, date = date)
                    onDismissRequest()
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("应用筛选")
            }
        }
    }
}

@OptIn(ExperimentalCOUIApi::class)
@Composable
private fun FilterSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = COUITheme.textStyles.footnote1,
            color = COUITheme.colorScheme.onSurfaceSecondary,
        )
        FlowLayout(
            modifier = Modifier.fillMaxWidth(),
            itemSpacing = 8.dp,
            lineSpacing = 8.dp,
            expandable = false,
            content = content,
        )
    }
}

/** 时间下拉胶囊：点开是一列选项，锚在胶囊自己身上。 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
private fun DatePill(
    label: String,
    selected: Boolean,
    options: List<DropdownItem>,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val positionProvider = remember {
        ListPopupDefaults.dropdownPositionProvider(horizontalMargin = 16.dp)
    }
    androidx.compose.foundation.layout.Box {
        Chip(
            selected = selected,
            enabled = enabled,
            onClick = { expanded = true },
            label = label,
        )
        OverlayCascadingListPopup(
            show = expanded,
            entries = listOf(DropdownEntry(items = options)),
            onDismissRequest = { expanded = false },
            popupPositionProvider = positionProvider,
            alignment = PopupPositionProvider.Align.Start,
            collapseOnSelection = true,
        )
    }
}

private fun daysInMonth(year: Int, month: Int): Int = when (month) {
    1, 3, 5, 7, 8, 10, 12 -> 31
    4, 6, 9, 11 -> 30
    else -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
}
