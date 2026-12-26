package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.ChatLinkCard
import com.cobo.app.data.GroupDetailInfo
import com.cobo.app.data.User
import com.cobo.app.data.VerifiedKind
import com.cobo.app.platform.copyToClipboard
import com.cobo.app.platform.urlEncode
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.WeiboText
import io.github.suqi8.coui.kmp.basic.Checkbox
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.RadioButton
import io.github.suqi8.coui.kmp.basic.Surface
import io.github.suqi8.coui.kmp.basic.TagView
import io.github.suqi8.coui.kmp.basic.TagViewDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.roundToInt

private const val WeiboEmoticonBaseUrl = "https://img.t.sinajs.cn/t4/appstyle/expression/emimage/"

private val HtmlTagOrAnchorRegex = Regex(
    """<a\b[^>]*>.*?</a>|<[^>]+>""",
    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
)
private val ChatInlineTokenRegex = Regex(
    """\[/([0-9a-zA-Z]+\.png)\]|https?://[^\s<>"'【】「」（），。！？；、\[\]]+|@([\w\u4E00-\u9FA5\u3040-\u30FF\uAC00-\uD7AF·\-]{1,40})""",
)
private val IgnoredMentions = setOf("全体成员", "所有人")

/**
 * 将 WebIM 聊天纯文本增强为可供 [com.cobo.app.ui.components.WeiboText] 渲染的 HTML：
 * - 保留既有 HTML 标签（如 `m.weibo.cn` 返回的 `<a>` / `<img>`）；
 * - 将 `[/xx.png]` 转为微博表情 CDN `<img>`（带非空 `alt`）；
 * - 将裸 `http(s)://...` 短链/链接原样保留文字并包成可点击 `<a>`（不改写/翻译链接文案）；
 * - 将 `@昵称` 包成可点击 `<a>`（优先匹配已加载群成员并直跳 `/u/<uid>`，否则走 `/n/<name>`）。
 */
internal fun buildChatRichHtml(
    rawHtmlOrText: String,
    knownUsers: Map<String, User> = emptyMap(),
): String {
    if (rawHtmlOrText.isBlank()) return rawHtmlOrText
    val hasMention = rawHtmlOrText.contains('@')
    if (!hasMention && !rawHtmlOrText.contains("[/") && !rawHtmlOrText.contains("http", ignoreCase = true)) {
        return rawHtmlOrText
    }
    val nameToUid = if (hasMention && knownUsers.isNotEmpty()) {
        buildMap<String, String> {
            knownUsers.values.forEach { user ->
                val n = user.name.trim()
                if (n.isNotBlank() && user.id.isNotBlank() && !containsKey(n)) put(n, user.id)
            }
        }
    } else {
        emptyMap()
    }
    val sortedNames = if (nameToUid.isNotEmpty()) nameToUid.keys.sortedByDescending { it.length } else emptyList()
    val out = StringBuilder(rawHtmlOrText.length + 32)
    var cursor = 0
    HtmlTagOrAnchorRegex.findAll(rawHtmlOrText).forEach { tagMatch ->
        if (tagMatch.range.first > cursor) {
            out.append(decorateChatPlainSegment(rawHtmlOrText.substring(cursor, tagMatch.range.first), sortedNames, nameToUid))
        }
        out.append(tagMatch.value)
        cursor = tagMatch.range.last + 1
    }
    if (cursor < rawHtmlOrText.length) {
        out.append(decorateChatPlainSegment(rawHtmlOrText.substring(cursor), sortedNames, nameToUid))
    }
    return out.toString()
}

private fun decorateChatPlainSegment(
    text: String,
    sortedNames: List<String>,
    nameToUid: Map<String, String>,
): String {
    if (!text.contains("[/") && !text.contains("http", ignoreCase = true) && !text.contains('@')) {
        return text
    }
    val out = StringBuilder(text.length + 24)
    var cursor = 0
    while (cursor < text.length) {
        val m = ChatInlineTokenRegex.find(text, cursor) ?: break
        val start = m.range.first
        if (start > cursor) out.append(text, cursor, start)
        val emoticonFile = m.groupValues[1]
        val rawMention = m.groupValues[2]
        when {
            emoticonFile.isNotEmpty() -> {
                out.append("<img src=\"")
                out.append(WeiboEmoticonBaseUrl)
                out.append(emoticonFile.lowercase())
                out.append("\" alt=\"[表情]\" />")
                cursor = m.range.last + 1
            }

            rawMention.isNotEmpty() -> {
                val prev = text.getOrNull(start - 1)
                val looksLikeEmail = prev != null && (prev.isLetterOrDigit() || prev in "._%+@-")
                if (looksLikeEmail || rawMention in IgnoredMentions) {
                    out.append(m.value)
                    cursor = m.range.last + 1
                } else {
                    val matchedName = sortedNames.firstOrNull { known ->
                        rawMention.startsWith(known) &&
                            (known.length == rawMention.length || rawMention[known.length] in '\u4E00'..'\u9FA5')
                    } ?: rawMention
                    val uid = nameToUid[matchedName]
                    val href = if (!uid.isNullOrBlank()) {
                        "https://weibo.com/u/$uid"
                    } else {
                        "https://weibo.com/n/${urlEncode(matchedName)}"
                    }
                    out.append("<a href=\"")
                    out.append(href)
                    out.append("\">@")
                    out.append(matchedName)
                    out.append("</a>")
                    cursor = start + 1 + matchedName.length
                }
            }

            else -> {
                val trimmedUrl = trimTrailingUrlPunctuation(m.value)
                out.append("<a href=\"")
                out.append(trimmedUrl)
                out.append("\">")
                out.append(trimmedUrl)
                out.append("</a>")
                cursor = start + trimmedUrl.length
            }
        }
    }
    if (cursor < text.length) out.append(text, cursor, text.length)
    return out.toString()
}

private fun trimTrailingUrlPunctuation(raw: String): String {
    var s = raw
    while (s.isNotEmpty() && s.last() in ".,;:!?") {
        s = s.dropLast(1)
    }
    while (s.endsWith(')')) {
        val opens = s.count { it == '(' }
        val closes = s.count { it == ')' }
        if (closes > opens) s = s.dropLast(1) else break
    }
    return s
}

@Composable
internal fun GroupBulletinDialog(
    bulletin: String,
    onOpenAllBulletins: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }
    OverlayDialog(
        show = show,
        title = "群公告",
        summary = bulletin,
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                onDismiss()
            }
        },
    ) {
        DialogButtonBar(
            negative = onOpenAllBulletins?.let { openAll ->
                DialogButtonBarAction(
                    text = "查看全部公告",
                    onClick = {
                        show = false
                        openAll()
                    },
                )
            },
            positive = DialogButtonBarAction(text = "知道了", recommended = true, onClick = { show = false }),
        )
    }
}

@Composable
internal fun GroupInfoDialog(
    gid: String,
    fallbackName: String,
    fallbackBulletin: String,
    info: GroupDetailInfo?,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val squircle = isSquircleEnabled()
    var show by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }
    OverlayDialog(
        show = show,
        title = "群信息",
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                onDismiss()
            }
        },
    ) {
        val textMargin = DialogDefaults.insideMargin.width
        Column(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = textMargin)
                .padding(bottom = 12.dp)
                .testTag("group_info_dialog"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(info?.avatar, 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        info?.name?.ifBlank { fallbackName } ?: fallbackName.ifBlank { "群聊" },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    val displayNo = info?.shortNo?.ifBlank { info.id } ?: gid
                    val countLine = when {
                        info != null && info.maxMemberCount > 0 ->
                            "群号 $displayNo · ${info.memberCount}/${info.maxMemberCount} 人"
                        info != null ->
                            "群号 $displayNo · ${info.memberCount} 人"
                        else -> "群号 $gid"
                    }
                    Text(countLine, fontSize = 12.sp, color = scheme.onSurfaceSecondary)
                }
            }

            if (loading && info == null) {
                Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                    LoadingState()
                }
            } else if (error != null && info == null) {
                Text(error, fontSize = 13.sp, color = scheme.error)
                Text(
                    "点此重试",
                    fontSize = 13.sp,
                    color = scheme.primary,
                    modifier = Modifier.clickable(onClick = onRetry),
                )
            }

            if (info != null) {
                if (info.affiliationUid.isNotBlank() || info.linkedTopic.isNotBlank()) {
                    Surface(
                        shape = SquircleShape(12.dp, squircleEnabled = squircle),
                        color = scheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (info.affiliationUid.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            show = false
                                            onOpenProfile(info.affiliationUid)
                                        },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("关联博主", fontSize = 12.sp, color = scheme.onSurfaceSecondary)
                                    Text(
                                        info.affiliationName.ifBlank { info.affiliationUid },
                                        fontSize = 13.sp,
                                        color = scheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (info.linkedTopic.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("关联超话", fontSize = 12.sp, color = scheme.onSurfaceSecondary)
                                    Text(
                                        info.linkedTopic,
                                        fontSize = 13.sp,
                                        color = scheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
                val knownGenderTotal = info.maleCount + info.femaleCount
                val genderTotal = knownGenderTotal + info.unknownGenderCount
                if (knownGenderTotal > 0 && genderTotal > 0) {
                    Surface(
                        shape = SquircleShape(12.dp, squircleEnabled = squircle),
                        color = scheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val malePct = (info.maleCount * 100f / genderTotal).roundToInt()
                            val femalePct = (info.femaleCount * 100f / genderTotal).roundToInt()
                            Text(
                                if (info.membersTruncated) "男女分布（基于已拉取的 $genderTotal 位成员）"
                                else "男女分布（共 $genderTotal 位成员）",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurfaceSecondary,
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(scheme.dividerLine.copy(alpha = 0.5f)),
                            ) {
                                if (info.maleCount > 0) {
                                    Box(
                                        Modifier
                                            .weight(info.maleCount.toFloat())
                                            .fillMaxHeight()
                                            .background(Color(0xFF3B82F6)),
                                    )
                                }
                                if (info.femaleCount > 0) {
                                    Box(
                                        Modifier
                                            .weight(info.femaleCount.toFloat())
                                            .fillMaxHeight()
                                            .background(Color(0xFFEC4899)),
                                    )
                                }
                                if (info.unknownGenderCount > 0) {
                                    Box(
                                        Modifier
                                            .weight(info.unknownGenderCount.toFloat())
                                            .fillMaxHeight()
                                            .background(scheme.onSurfaceSecondary.copy(alpha = 0.35f)),
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                GenderLegendDot(Color(0xFF3B82F6), "男 ${info.maleCount} ($malePct%)")
                                GenderLegendDot(Color(0xFFEC4899), "女 ${info.femaleCount} ($femalePct%)")
                                if (info.unknownGenderCount > 0) {
                                    GenderLegendDot(scheme.onSurfaceSecondary.copy(alpha = 0.5f), "未填 ${info.unknownGenderCount}")
                                }
                            }
                        }
                    }
                } else if (info.femaleRatioPercent != null || info.ironFanPercent != null) {
                    Surface(
                        shape = SquircleShape(12.dp, squircleEnabled = squircle),
                        color = scheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                "成员概况",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.onSurfaceSecondary,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                                info.femaleRatioPercent?.let { pct ->
                                    Column {
                                        Text("$pct%", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFEC4899))
                                        Text(
                                            buildString {
                                                append("女")
                                                info.femaleStatCount?.let { append(" · $it 人") }
                                            },
                                            fontSize = 11.sp,
                                            color = scheme.onSurfaceSecondary,
                                        )
                                    }
                                }
                                info.ironFanPercent?.let { pct ->
                                    Column {
                                        Text("$pct%", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = scheme.primary)
                                        Text(
                                            buildString {
                                                append("铁粉")
                                                info.ironFanCount?.let { append(" · $it 人") }
                                            },
                                            fontSize = 11.sp,
                                            color = scheme.onSurfaceSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (info.description.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("群简介", fontSize = 12.sp, color = scheme.onSurfaceSecondary, fontWeight = FontWeight.Medium)
                        Text(info.description, fontSize = 13.sp, color = scheme.onSurface)
                    }
                }

                val shownBulletin = info.bulletin.ifBlank { fallbackBulletin }
                if (shownBulletin.isNotBlank()) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("群公告", fontSize = 12.sp, color = scheme.onSurfaceSecondary, fontWeight = FontWeight.Medium)
                        Text(shownBulletin, fontSize = 13.sp, color = scheme.onSurface)
                    }
                }

                if (info.members.isNotEmpty()) {
                    HorizontalDivider(thickness = 0.5.dp, color = scheme.dividerLine.copy(alpha = 0.6f))
                    Text(
                        "群成员（展示前 ${info.members.coerceAtMostCount(30)} / ${info.memberCount}）",
                        fontSize = 12.sp,
                        color = scheme.onSurfaceSecondary,
                        fontWeight = FontWeight.Medium,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        info.members.take(30).forEach { member ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(SquircleShape(10.dp, squircleEnabled = squircle))
                                    .clickable {
                                        show = false
                                        onOpenProfile(member.id)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(
                                    url = member.avatar,
                                    size = 32.dp,
                                    verifiedKind = when {
                                        !member.verified -> VerifiedKind.None
                                        member.verifiedType in 1..8 -> VerifiedKind.Blue
                                        else -> VerifiedKind.Gold
                                    },
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    member.name,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (member.role == 2 || member.role == 1) {
                                    TagView(
                                        text = if (member.role == 2) "群主" else "管理员",
                                        cornerRadius = 4.dp,
                                        colors = TagViewDefaults.tagViewColors(
                                            containerColor = scheme.primary.copy(alpha = 0.14f),
                                            contentColor = scheme.primary,
                                        ),
                                        modifier = Modifier.padding(end = 6.dp),
                                    )
                                }
                                if (App.settings.showGenderBadge && (member.gender == "m" || member.gender == "f")) {
                                    Text(
                                        if (member.gender == "m") "男" else "女",
                                        fontSize = 11.sp,
                                        color = if (member.gender == "m") Color(0xFF3B82F6) else Color(0xFFEC4899),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        HorizontalDivider(
            thickness = 0.5.dp,
            color = scheme.dividerLine,
            modifier = Modifier.padding(horizontal = textMargin),
        )
        Spacer(Modifier.height(8.dp))
        DialogButtonBar(
            negative = null,
            positive = DialogButtonBarAction(text = "关闭", recommended = true, onClick = { show = false }),
        )
        }
    }
}

private fun List<*>.coerceAtMostCount(limit: Int): Int = if (size > limit) limit else size

@Composable
private fun GenderLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.sp, color = COUITheme.colorScheme.onSurfaceSecondary)
    }
}

private enum class GroupNotifyMode(val label: String) {
    All("接收全部消息"),
    Custom("自定义接收类型"),
    Mute("消息免打扰"),
}

private val GroupNotifyTypeLabels = listOf(
    "2" to "接收@我的消息",
    "4" to "接收空降通知",
    "5" to "接收红包通知",
    "6" to "接收特别提醒",
)

@Composable
internal fun GroupSettingsDialog(
    info: GroupDetailInfo?,
    loading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onSave: suspend (String) -> Result<GroupDetailInfo>,
    onDismiss: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    var show by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    val initialSetting = info?.userCustomMsgSetting.orEmpty().ifBlank { "0" }
    var mode by remember(initialSetting) {
        mutableStateOf(
            when (initialSetting) {
                "", "0" -> GroupNotifyMode.All
                "1", "3" -> GroupNotifyMode.Mute
                else -> GroupNotifyMode.Custom
            },
        )
    }
    var selectedTypes by remember(initialSetting) {
        mutableStateOf(
            initialSetting.split(',').map { it.trim() }.filter { it in setOf("2", "4", "5", "6") }.toSet(),
        )
    }
    var saveTrigger by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { show = true }
    LaunchedEffect(saveTrigger) {
        val targetSetting = saveTrigger ?: return@LaunchedEffect
        saving = true
        saveError = null
        val res = onSave(targetSetting)
        saving = false
        saveTrigger = null
        res.onSuccess {
            App.toast("已保存群通知设置")
            show = false
        }.onFailure {
            saveError = it.message ?: "保存失败"
        }
    }

    OverlayDialog(
        show = show,
        title = "群设置",
        summary = info?.name,
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { if (!saving) show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                onDismiss()
            }
        },
    ) {
        val textMargin = DialogDefaults.insideMargin.width
        Column(Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = textMargin)
                .testTag("group_settings_dialog"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (loading && info == null) {
                Box(Modifier.fillMaxWidth().padding(vertical = 18.dp), contentAlignment = Alignment.Center) {
                    LoadingState()
                }
            } else if (error != null && info == null) {
                Text(error, fontSize = 13.sp, color = scheme.error)
                Text("点此重试", fontSize = 13.sp, color = scheme.primary, modifier = Modifier.clickable(onClick = onRetry))
            } else if (info != null) {
                Text("群消息提醒（同步至微博账号）", fontSize = 12.sp, color = scheme.onSurfaceSecondary)
                GroupNotifyMode.entries.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SquircleShape(10.dp, squircleEnabled = isSquircleEnabled()))
                            .clickable(enabled = !saving) {
                                mode = entry
                                if (entry == GroupNotifyMode.Custom && selectedTypes.isEmpty()) {
                                    selectedTypes = info.availableSettingTypes.toSet()
                                }
                            }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = mode == entry,
                            enabled = !saving,
                            onClick = {
                                mode = entry
                                if (entry == GroupNotifyMode.Custom && selectedTypes.isEmpty()) {
                                    selectedTypes = info.availableSettingTypes.toSet()
                                }
                            },
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(entry.label, fontSize = 15.sp)
                    }
                }
                if (mode == GroupNotifyMode.Custom) {
                    Surface(
                        shape = SquircleShape(12.dp, squircleEnabled = isSquircleEnabled()),
                        color = scheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            GroupNotifyTypeLabels
                                .filter { (code, _) -> code in info.availableSettingTypes }
                                .forEach { (code, label) ->
                                    val checked = code in selectedTypes
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = !saving) {
                                                selectedTypes = if (checked) selectedTypes - code else selectedTypes + code
                                            }
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(
                                            state = if (checked) ToggleableState.On else ToggleableState.Off,
                                            enabled = !saving,
                                            onClick = {
                                                selectedTypes = if (checked) selectedTypes - code else selectedTypes + code
                                            },
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(label, fontSize = 14.sp)
                                    }
                                }
                        }
                    }
                }
            }
            if (saveError != null) {
                Text(saveError!!, fontSize = 12.sp, color = scheme.error)
            }
        }
        Spacer(Modifier.height(10.dp))
        DialogButtonBar(
            negative = DialogButtonBarAction(text = "取消", onClick = { if (!saving) show = false }),
            positive = DialogButtonBarAction(
                text = if (saving) "保存中…" else "保存",
                onClick = {
                    if (info == null || saving) return@DialogButtonBarAction
                    val nextSetting = when (mode) {
                        GroupNotifyMode.All -> "0"
                        GroupNotifyMode.Mute -> if (initialSetting == "3") "3" else "1"
                        GroupNotifyMode.Custom -> {
                            val hidden = initialSetting.split(',')
                                .map { it.trim() }
                                .filter { it.isNotBlank() && it !in setOf("0", "1", "3") && it !in info.availableSettingTypes }
                            val merged = (hidden + selectedTypes).toSet().sorted()
                            if (merged.isEmpty()) "1" else merged.joinToString(",")
                        }
                    }
                    saveTrigger = nextSetting
                },
            ),
        )
        }
    }
}

internal data class ChatQuotePreviewData(
    val sender: String,
    val timeLabel: String = "",
    val html: String,
    val plainText: String,
    val linkCards: List<ChatLinkCard> = emptyList(),
    val quote: ChatQuote,
    val fromIndex: Int,
    val replyMessageId: String = "",
)

@Composable
internal fun ChatQuotePreviewDialog(
    data: ChatQuotePreviewData,
    onLocate: () -> Unit,
    onOpenLink: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val squircle = isSquircleEnabled()
    var show by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }
    OverlayDialog(
        show = show,
        title = data.sender.ifBlank { "引用消息预览" },
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                onDismiss()
            }
        },
    ) {
        val textMargin = DialogDefaults.insideMargin.width
        Column(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = textMargin)
                    .padding(bottom = 12.dp)
                    .testTag("chat_quote_preview_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (data.timeLabel.isNotBlank()) {
                    Text(
                        text = data.timeLabel,
                        fontSize = 12.sp,
                        color = scheme.onSurfaceSecondary,
                    )
                }
                if (data.html.isNotBlank()) {
                    WeiboText(
                        html = data.html,
                        color = scheme.onSurface,
                        linkColor = scheme.primary,
                        selectable = true,
                    )
                }
                if (data.linkCards.isNotEmpty()) {
                    data.linkCards.forEach { card ->
                        Surface(
                            onClick = {
                                show = false
                                onOpenLink(card.url)
                            },
                            shape = SquircleShape(10.dp, squircleEnabled = squircle),
                            color = scheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = card.title.ifBlank { card.url },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (card.summary.isNotBlank()) {
                                    Text(
                                        text = card.summary,
                                        fontSize = 12.sp,
                                        color = scheme.onSurfaceSecondary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            DialogButtonBar(
                negative = DialogButtonBarAction(
                    text = if (data.plainText.isNotBlank()) "复制" else "关闭",
                    onClick = {
                        if (data.plainText.isNotBlank()) {
                            copyToClipboard(data.plainText, "quote_preview")
                            App.toast("已复制")
                        }
                        show = false
                    },
                ),
                positive = DialogButtonBarAction(
                    text = "定位原消息",
                    recommended = true,
                    onClick = {
                        show = false
                        onLocate()
                    },
                ),
            )
        }
    }
}
