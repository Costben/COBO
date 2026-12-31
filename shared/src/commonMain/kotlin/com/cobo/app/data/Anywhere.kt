package com.cobo.app.data

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cobo.app.App
import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.copyToClipboard
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.screen.SettingsGroup
import com.cobo.app.screen.SettingsSubPage
import com.cobo.app.ui.NavEntry
import com.cobo.app.ui.NavState
import com.cobo.app.ui.Route
import com.cobo.app.ui.components.buildWeiboShareUrl
import com.cobo.app.ui.isImageLink
import com.cobo.app.ui.isVideoLink
import com.cobo.app.ui.isWeiboLiveLink
import com.cobo.app.ui.isWeiboPhotoPageLink
import com.cobo.app.ui.isWeiboShortLink
import com.cobo.app.ui.isWeiboWboxLink
import com.cobo.app.ui.resolveWeiboLink
import com.cobo.app.ui.unwrapWeiboLink
import com.cobo.app.ui.weiboMentionName
import com.cobo.app.ui.weiboStatusId
import com.cobo.app.ui.weiboTopicQuery
import com.cobo.app.ui.weiboUserId
import com.cobo.app.ui.weiboVoteId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 可作为 anywhere 触发条件或跳转目标的应用内二级 / 三级页面。
 */
enum class AnywherePageTarget(
    val key: String,
    val label: String,
    val group: String,
    val needsTarget: Boolean = false,
    val targetHint: String = "",
    val navigatable: Boolean = true,
) {
    Detail(
        key = "detail",
        label = "微博正文页",
        group = "动态与互动",
        needsTarget = true,
        targetHint = "微博 ID 或链接（留空则匹配/使用当前微博）",
    ),
    EditHistory(
        key = "edit_history",
        label = "微博编辑记录",
        group = "动态与互动",
        navigatable = false,
    ),
    Profile(
        key = "profile",
        label = "用户主页",
        group = "动态与互动",
        needsTarget = true,
        targetHint = "用户 UID 或昵称（留空匹配任意用户/跳转自己）",
    ),
    Relations(
        key = "relations",
        label = "关注 / 粉丝列表",
        group = "动态与互动",
    ),
    Publish(
        key = "publish",
        label = "发微博",
        group = "动态与互动",
    ),
    Chat(
        key = "chat",
        label = "私信对话",
        group = "动态与互动",
    ),
    Notifications(
        key = "notifications",
        label = "消息通知",
        group = "动态与互动",
    ),
    Vote(
        key = "vote",
        label = "投票页",
        group = "动态与互动",
        navigatable = false,
    ),
    Images(
        key = "images",
        label = "看图大图页",
        group = "动态与互动",
        navigatable = false,
    ),
    Video(
        key = "video",
        label = "视频播放页",
        group = "动态与互动",
        navigatable = false,
    ),
    Web(
        key = "web",
        label = "内置网页",
        group = "动态与互动",
        needsTarget = true,
        targetHint = "网页链接（https://...，留空则匹配任意内置网页）",
    ),

    Topic(
        key = "topic",
        label = "超话广场",
        group = "超话与发现",
    ),
    SuperTopic(
        key = "super_topic",
        label = "超话页面",
        group = "超话与发现",
        needsTarget = true,
        targetHint = "超话名称、链接或 containerId（留空匹配任意超话）",
    ),
    TopicFeed(
        key = "topic_feed",
        label = "话题微博流",
        group = "超话与发现",
        needsTarget = true,
        targetHint = "话题名称（不含 #，留空匹配任意话题）",
    ),
    HotSearch(
        key = "hot_search",
        label = "微博热搜榜",
        group = "超话与发现",
    ),
    Nearby(
        key = "nearby",
        label = "附近微博",
        group = "超话与发现",
    ),

    Favorites(
        key = "favorites",
        label = "我的收藏",
        group = "我的内容库",
    ),
    MyLikes(
        key = "my_likes",
        label = "我赞过的",
        group = "我的内容库",
    ),
    Drafts(
        key = "drafts",
        label = "草稿箱",
        group = "我的内容库",
    ),
    History(
        key = "history",
        label = "浏览历史",
        group = "我的内容库",
    ),
    ReadLater(
        key = "read_later",
        label = "稍后再看",
        group = "我的内容库",
    ),
    Accounts(
        key = "accounts",
        label = "账号管理",
        group = "我的内容库",
    ),

    Settings(
        key = "settings",
        label = "设置主页",
        group = "设置二级 / 三级页",
    ),
    SettingsSearch(
        key = "settings_search",
        label = "设置搜索",
        group = "设置二级 / 三级页",
    ),
    SettingsDisplay(
        key = "settings_display",
        label = "设置 → 外观与导航",
        group = "设置二级 / 三级页",
    ),
    SettingsFeed(
        key = "settings_feed",
        label = "设置 → 微博浏览",
        group = "设置二级 / 三级页",
    ),
    SettingsAccount(
        key = "settings_account",
        label = "设置 → 账号与通知",
        group = "设置二级 / 三级页",
    ),
    SettingsUpdate(
        key = "settings_update",
        label = "设置 → 更新与关于",
        group = "设置二级 / 三级页",
    ),
    SettingsOther(
        key = "settings_other",
        label = "设置 → 更新与关于（兼容）",
        group = "设置二级 / 三级页",
    ),
    SettingsAppearance(
        key = "settings_appearance",
        label = "设置三级 → 宽屏模式",
        group = "设置二级 / 三级页",
    ),
    SettingsBars(
        key = "settings_bars",
        label = "设置三级 → 顶栏与底栏",
        group = "设置二级 / 三级页",
    ),
    SettingsGestures(
        key = "settings_gestures",
        label = "设置三级 → 手势与动效",
        group = "设置二级 / 三级页",
    ),
    SettingsMedia(
        key = "settings_media",
        label = "设置 → 图片与视频",
        group = "设置二级 / 三级页",
    ),
    BottomBarOrder(
        key = "bottom_bar_order",
        label = "设置三级 → 底栏顺序",
        group = "设置二级 / 三级页",
    ),
    ContentFilter(
        key = "content_filter",
        label = "设置三级 → 内容过滤",
        group = "设置二级 / 三级页",
    ),
    PredictiveBack(
        key = "predictive_back",
        label = "设置三级 → 预测性返回",
        group = "设置二级 / 三级页",
    ),
    MediaTopBar(
        key = "media_top_bar",
        label = "设置三级 → 媒体顶栏",
        group = "设置二级 / 三级页",
    ),
    About(
        key = "about",
        label = "关于 Cobo",
        group = "设置二级 / 三级页",
    ),
    Changelog(
        key = "changelog",
        label = "更新日志",
        group = "设置二级 / 三级页",
    ),
    ;

    fun matches(route: Route?, filter: String = ""): Boolean {
        if (route == null) return false
        val trimmed = filter.trim()
        return when (this) {
            Detail -> route is Route.Detail && (
                trimmed.isEmpty() ||
                    route.id == trimmed ||
                    route.mid == trimmed ||
                    weiboStatusId(trimmed)?.let { it == route.id || it == route.mid } == true
                )
            EditHistory -> route is Route.EditHistory
            Profile -> route is Route.Profile && (
                trimmed.isEmpty() ||
                    route.uid == trimmed
                )
            Relations -> route is Route.Relations
            Publish -> route is Route.Publish || route is Route.EditStatus
            Chat -> route is Route.Chat
            Notifications -> route is Route.Notifications
            Vote -> route is Route.Vote
            Images -> route is Route.Images
            Video -> route is Route.Video
            Web -> route is Route.Web && (
                trimmed.isEmpty() ||
                    route.url.contains(trimmed, ignoreCase = true) ||
                    route.title.contains(trimmed, ignoreCase = true)
                )
            Topic -> route is Route.Topic
            SuperTopic -> route is Route.SuperTopic && (
                trimmed.isEmpty() ||
                    superTopicMatchesFilter(route.containerId, route.fallbackUrl, trimmed)
                )
            TopicFeed -> route is Route.TopicFeed && (
                trimmed.isEmpty() ||
                    route.topic.trim('#').equals(trimmed.trim('#'), ignoreCase = true)
                )
            HotSearch -> route is Route.Container && route.cid.startsWith("106003")
            Nearby -> route is Route.Nearby
            Favorites -> route is Route.Favorites || (route is Route.Container && route.cid == "230267")
            MyLikes -> route is Route.MyLikes
            Drafts -> route is Route.Drafts
            History -> route is Route.History
            ReadLater -> route is Route.ReadLater
            Accounts -> route is Route.Accounts
            Settings -> route is Route.Settings
            SettingsSearch -> route is Route.SettingsSearch
            SettingsDisplay -> route is Route.SettingsDetail && route.group == SettingsGroup.Display
            SettingsFeed -> route is Route.SettingsDetail && route.group == SettingsGroup.Feed
            SettingsAccount -> route is Route.SettingsDetail && route.group == SettingsGroup.AccountAndContent
            SettingsUpdate -> route is Route.SettingsDetail && route.group == SettingsGroup.Other
            SettingsOther -> route is Route.SettingsDetail && route.group == SettingsGroup.Other
            SettingsAppearance -> route is Route.SettingsSubDetail && route.page == SettingsSubPage.AppearanceLayout
            SettingsBars -> route is Route.SettingsSubDetail && route.page == SettingsSubPage.BarsAndNavigation
            SettingsGestures -> route is Route.SettingsSubDetail && route.page == SettingsSubPage.GesturesAndMotion
            SettingsMedia -> (route is Route.SettingsDetail && route.group == SettingsGroup.Media) ||
                (route is Route.SettingsSubDetail && route.page == SettingsSubPage.MediaPlayback)
            BottomBarOrder -> route is Route.BottomBarOrderSettings
            ContentFilter -> route is Route.ContentFilterSettings
            PredictiveBack -> route is Route.PredictiveBackSettings
            MediaTopBar -> route is Route.MediaTopBarSettings
            About -> route is Route.About
            Changelog -> route is Route.Changelog
        }
    }

    companion object {
        val navigatableEntries: List<AnywherePageTarget>
            get() = entries.filter { it.navigatable }

        fun fromKey(key: String?): AnywherePageTarget? = entries.firstOrNull { it.key == key }
    }
}

/**
 * 可作为 anywhere 触发条件的页面按钮操作。
 */
enum class AnywhereButtonTarget(
    val key: String,
    val label: String,
    val needsTarget: Boolean = false,
    val targetHint: String = "",
) {
    SuperTopicCheckIn(
        key = "super_topic_checkin",
        label = "超话签到（当前超话）",
        needsTarget = true,
        targetHint = "限定超话名称/ID（留空匹配任意超话）",
    ),
    SuperTopicBatchCheckIn(
        key = "super_topic_batch_checkin",
        label = "超话一键签到",
    ),
    EnterSuperTopic(
        key = "enter_super_topic",
        label = "进入超话",
        needsTarget = true,
        targetHint = "限定超话名称/ID（留空匹配任意超话）",
    ),
    LikeStatus(
        key = "like_status",
        label = "微博点赞",
    ),
    RepostStatus(
        key = "repost_status",
        label = "微博转发（正文页）",
    ),
    CommentStatus(
        key = "comment_status",
        label = "微博评论（正文页）",
    ),
    FavoriteStatus(
        key = "favorite_status",
        label = "微博收藏（正文页）",
    ),
    PublishButton(
        key = "publish_button",
        label = "点击发微博按钮",
    ),
    SearchButton(
        key = "search_button",
        label = "点击搜索按钮",
    ),
    RefreshFeed(
        key = "refresh_feed",
        label = "点击刷新首页",
    ),
    ;

    fun matches(context: AnywhereContext, filter: String): Boolean {
        val trimmed = filter.trim()
        if (trimmed.isEmpty()) return true
        return when (this) {
            SuperTopicCheckIn, EnterSuperTopic -> {
                val cid = context.superTopicId.orEmpty()
                val title = context.superTopicTitle.orEmpty()
                val url = context.superTopicUrl.orEmpty()
                superTopicMatchesFilter(cid, "$url $title", trimmed) ||
                    title.contains(trimmed, ignoreCase = true)
            }
            else -> true
        }
    }

    companion object {
        fun fromKey(key: String?): AnywhereButtonTarget? = entries.firstOrNull { it.key == key }
    }
}

sealed interface AnywhereTrigger {
    data class FusionBall(
        val pageFilter: AnywherePageTarget? = null,
        val targetFilter: String = "",
    ) : AnywhereTrigger

    data class EnterPage(
        val page: AnywherePageTarget,
        val targetFilter: String = "",
    ) : AnywhereTrigger

    data class ButtonClick(
        val button: AnywhereButtonTarget,
        val targetFilter: String = "",
    ) : AnywhereTrigger

    fun summaryText(): String = when (this) {
        is FusionBall -> "点击左侧融合球 Anywhere"
        is EnterPage -> {
            val detail = targetFilter.trim().takeIf { it.isNotEmpty() }?.let { " · $it" }.orEmpty()
            "进入「${page.label}$detail」"
        }
        is ButtonClick -> {
            val detail = targetFilter.trim().takeIf { it.isNotEmpty() }?.let { " · $it" }.orEmpty()
            "点击「${button.label}$detail」"
        }
    }

    /** 当前触发点是否天然带有单条微博上下文（首页融合球无此上下文）。 */
    fun supportsStatusContext(): Boolean = when (this) {
        is FusionBall -> false
        is EnterPage -> page == AnywherePageTarget.Detail || page == AnywherePageTarget.EditHistory
        is ButtonClick -> button == AnywhereButtonTarget.LikeStatus ||
            button == AnywhereButtonTarget.RepostStatus ||
            button == AnywhereButtonTarget.CommentStatus ||
            button == AnywhereButtonTarget.FavoriteStatus
    }

    /** 当前触发点是否天然带有当前超话上下文（首页融合球无此上下文）。 */
    fun supportsSuperTopicContext(): Boolean = when (this) {
        is FusionBall -> false
        is EnterPage -> page == AnywherePageTarget.SuperTopic
        is ButtonClick -> button == AnywhereButtonTarget.SuperTopicCheckIn ||
            button == AnywhereButtonTarget.EnterSuperTopic
    }

    /** 当前触发点是否天然带有内置网页链接上下文。 */
    fun supportsUrlContext(): Boolean = when (this) {
        is FusionBall -> false
        is EnterPage -> page == AnywherePageTarget.Web
        is ButtonClick -> false
    }

    fun supportsLinkContext(): Boolean =
        supportsStatusContext() || supportsSuperTopicContext() || supportsUrlContext()

    fun dedupSignature(): String = when (this) {
        is FusionBall -> "fusion_ball"
        is EnterPage -> "enter_page|${page.key}|${targetFilter.trim().lowercase()}"
        is ButtonClick -> "button_click|${button.key}|${targetFilter.trim().lowercase()}"
    }
}

enum class AnywhereActionType(
    val key: String,
    val label: String,
    val group: String,
    val needsTarget: Boolean = false,
    val targetHint: String = "",
) {
    NavigatePage(
        key = "navigate_page",
        label = "跳转到指定页面",
        group = "页面跳转",
        needsTarget = true,
        targetHint = "目标参数（如超话名/UID/URL，留空自动适配）",
    ),
    OpenSuperTopic(
        key = "open_super_topic",
        label = "进入超话",
        group = "超话操作",
        needsTarget = true,
        targetHint = "超话名称 / 链接 / ID（留空用当前触发的超话）",
    ),
    CheckInSuperTopic(
        key = "checkin_super_topic",
        label = "签到超话",
        group = "超话操作",
        needsTarget = true,
        targetHint = "超话名称 / 链接 / ID（留空签当前触发的超话）",
    ),
    CheckInAllSuperTopics(
        key = "checkin_all_super_topics",
        label = "超话一键签到（全部）",
        group = "超话操作",
    ),
    OpenUrl(
        key = "open_url",
        label = "打开网页 / 微博链接",
        group = "页面跳转",
        needsTarget = true,
        targetHint = "输入 https://... 或 weibo 链接",
    ),
    OpenUserProfile(
        key = "open_user_profile",
        label = "打开用户主页",
        group = "页面跳转",
        needsTarget = true,
        targetHint = "用户 UID 或昵称（留空打开当前微博作者）",
    ),
    OpenStatusDetail(
        key = "open_status_detail",
        label = "打开微博正文",
        group = "页面跳转",
        needsTarget = true,
        targetHint = "微博 ID 或链接（留空打开当前微博）",
    ),
    LikeCurrentStatus(
        key = "like_current_status",
        label = "点赞当前微博",
        group = "微博互动",
    ),
    FavoriteCurrentStatus(
        key = "favorite_current_status",
        label = "收藏当前微博",
        group = "微博互动",
    ),
    RepostCurrentStatus(
        key = "repost_current_status",
        label = "转发当前微博",
        group = "微博互动",
    ),
    CommentCurrentStatus(
        key = "comment_current_status",
        label = "评论当前微博",
        group = "微博互动",
    ),
    CopyCurrentLink(
        key = "copy_current_link",
        label = "复制当前链接",
        group = "微博互动",
    ),
    RefreshFeed(
        key = "refresh_feed",
        label = "回到并刷新微博首页",
        group = "快捷操作",
    ),
    OpenSearch(
        key = "open_search",
        label = "打开搜索面板",
        group = "快捷操作",
    ),
    ToggleDarkMode(
        key = "toggle_dark_mode",
        label = "切换深浅色模式",
        group = "快捷操作",
    ),
    SwitchAccount(
        key = "switch_account",
        label = "切换账号 / 账号管理",
        group = "快捷操作",
    ),
    ShowToast(
        key = "show_toast",
        label = "弹出提示文字",
        group = "提示与流程",
        needsTarget = true,
        targetHint = "输入要显示的提示内容",
    ),
    ShowQuickMenu(
        key = "show_quick_menu",
        label = "弹出 Anywhere 快捷菜单",
        group = "提示与流程",
    ),
    Delay(
        key = "delay",
        label = "等待片刻再继续",
        group = "提示与流程",
        needsTarget = true,
        targetHint = "延迟毫秒数（默认 500）",
    ),
    ;

    fun isAvailableFor(trigger: AnywhereTrigger): Boolean = when (this) {
        LikeCurrentStatus,
        FavoriteCurrentStatus,
        RepostCurrentStatus,
        CommentCurrentStatus,
        -> trigger.supportsStatusContext()
        CopyCurrentLink -> trigger.supportsLinkContext()
        else -> true
    }

    companion object {
        fun availableFor(trigger: AnywhereTrigger): List<AnywhereActionType> =
            entries.filter { it.isAvailableFor(trigger) }

        fun fromKey(key: String?): AnywhereActionType? = entries.firstOrNull { it.key == key }
    }
}

data class AnywhereAction(
    val type: AnywhereActionType,
    val page: AnywherePageTarget? = null,
    val target: String = "",
    val label: String = "",
) {
    fun isValidFor(trigger: AnywhereTrigger): Boolean {
        if (!type.isAvailableFor(trigger)) return false
        if (type == AnywhereActionType.NavigatePage && page != null && !page.navigatable) return false
        return true
    }

    fun missingTargetReason(trigger: AnywhereTrigger): String? {
        val trimmed = target.trim()
        return when (type) {
            AnywhereActionType.NavigatePage -> when (val p = page) {
                null -> "请选择跳转目标页面"
                else -> if (!p.navigatable) {
                    "「${p.label}」不支持直接跳转"
                } else {
                    when (p) {
                        AnywherePageTarget.Web -> if (trimmed.isEmpty() && !trigger.supportsUrlContext()) "请填写网页链接" else null
                        AnywherePageTarget.TopicFeed -> if (trimmed.isEmpty()) "请填写话题名称" else null
                        AnywherePageTarget.Detail -> if (trimmed.isEmpty() && !trigger.supportsStatusContext()) "请填写微博 ID 或链接" else null
                        AnywherePageTarget.SuperTopic -> if (trimmed.isEmpty() && !trigger.supportsSuperTopicContext()) "请选择或输入目标超话" else null
                        else -> null
                    }
                }
            }
            AnywhereActionType.OpenSuperTopic, AnywhereActionType.CheckInSuperTopic ->
                if (trimmed.isEmpty() && !trigger.supportsSuperTopicContext()) "请选择或输入目标超话" else null
            AnywhereActionType.OpenUrl ->
                if (trimmed.isEmpty() && !trigger.supportsUrlContext()) "请填写网页或微博链接" else null
            AnywhereActionType.OpenStatusDetail ->
                if (trimmed.isEmpty() && !trigger.supportsStatusContext()) "请填写微博 ID 或链接" else null
            else -> null
        }
    }

    fun summaryText(): String = when (type) {
        AnywhereActionType.NavigatePage -> {
            val pageLabel = page?.label ?: "指定页面"
            val extra = label.ifBlank { target }.trim()
            if (extra.isNotEmpty()) "前往「$pageLabel · $extra」" else "前往「$pageLabel」"
        }
        AnywhereActionType.OpenSuperTopic -> {
            val extra = label.ifBlank { target }.trim()
            if (extra.isNotEmpty()) "进入超话「$extra」" else "进入当前超话"
        }
        AnywhereActionType.CheckInSuperTopic -> {
            val extra = label.ifBlank { target }.trim()
            if (extra.isNotEmpty()) "签到超话「$extra」" else "签到当前超话"
        }
        AnywhereActionType.ShowToast -> "提示：${target.ifBlank { "已触发 Anywhere" }}"
        AnywhereActionType.Delay -> "等待 ${target.toIntOrNull()?.coerceIn(100, 10_000) ?: 500}ms"
        else -> {
            val extra = label.ifBlank { target }.trim()
            if (extra.isNotEmpty()) "${type.label}（$extra）" else type.label
        }
    }

    fun dedupSignature(): String {
        val trimmedTarget = target.trim()
        return when {
            type == AnywhereActionType.OpenSuperTopic ||
                (type == AnywhereActionType.NavigatePage && page == AnywherePageTarget.SuperTopic) ->
                "nav_super_topic|${superTopicId(trimmedTarget) ?: trimmedTarget.lowercase()}"
            type == AnywhereActionType.CheckInSuperTopic ->
                "checkin_super_topic|${superTopicId(trimmedTarget) ?: trimmedTarget.lowercase()}"
            type == AnywhereActionType.OpenUserProfile ||
                (type == AnywhereActionType.NavigatePage && page == AnywherePageTarget.Profile) ->
                "nav_profile|$trimmedTarget"
            type == AnywhereActionType.OpenStatusDetail ||
                (type == AnywhereActionType.NavigatePage && page == AnywherePageTarget.Detail) -> {
                val sid = trimmedTarget.takeIf { it.isNotEmpty() }?.let { weiboStatusId(it) ?: it }.orEmpty()
                "nav_detail|$sid"
            }
            type == AnywhereActionType.OpenUrl ||
                (type == AnywhereActionType.NavigatePage && page == AnywherePageTarget.Web) ->
                "nav_url|${normalizedWebUrl(trimmedTarget)}"
            type == AnywhereActionType.NavigatePage && page == AnywherePageTarget.TopicFeed ->
                "nav_topic_feed|${trimmedTarget.trim('#').lowercase()}"
            else -> "${type.key}|${page?.key.orEmpty()}|$trimmedTarget"
        }
    }
}

data class AnywhereRule(
    val id: String,
    val name: String = "",
    val enabled: Boolean = true,
    val trigger: AnywhereTrigger,
    val actions: List<AnywhereAction>,
) {
    fun displayTitle(): String =
        name.trim().ifEmpty { trigger.summaryText() }

    fun actionsSummary(): String =
        if (actions.isEmpty()) "未设定动作" else actions.joinToString(" → ") { it.summaryText() }

    fun normalized(): AnywhereRule =
        copy(actions = actions.distinctBy { it.dedupSignature() })

    fun dedupSignature(): String {
        val norm = normalized()
        return "${norm.trigger.dedupSignature()}>>${norm.actions.joinToString(";") { it.dedupSignature() }}"
    }
}

data class AnywhereContext(
    val route: Route? = null,
    val superTopicId: String? = null,
    val superTopicTitle: String? = null,
    val superTopicUrl: String? = null,
    val status: Status? = null,
    val uid: String? = null,
    val userName: String? = null,
    val url: String? = null,
)

private fun normalizedWebUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    return (resolveWeiboLink(trimmed) ?: trimmed).trimEnd('/')
}

private fun currentSelfUid(): String? =
    runCatching { App.repo.session?.uid }.getOrNull()

internal fun isSameLogicalRoute(
    a: Route,
    b: Route,
    selfUid: String? = currentSelfUid(),
): Boolean = when (a) {
    Route.Main -> b is Route.Main
    is Route.Login -> b is Route.Login && a.addAccount == b.addAccount && a.fresh == b.fresh && a.relogin == b.relogin
    is Route.SmsLogin -> b is Route.SmsLogin && a.addAccount == b.addAccount && a.relogin == b.relogin
    is Route.Detail -> b is Route.Detail && (
        a.id == b.id || (a.mid.isNotBlank() && a.mid == b.mid)
        )
    is Route.EditHistory -> b is Route.EditHistory && a.mid == b.mid
    is Route.Profile -> b is Route.Profile && (
        a.uid == b.uid ||
            (!selfUid.isNullOrBlank() && (
                (a.uid.isNullOrBlank() && b.uid == selfUid) ||
                    (b.uid.isNullOrBlank() && a.uid == selfUid)
                ))
        )
    is Route.Relations -> b is Route.Relations && a.uid == b.uid && a.kind == b.kind
    is Route.Publish -> b is Route.Publish && a.draft == b.draft && a.superTopicId == b.superTopicId
    is Route.EditStatus -> b is Route.EditStatus && a.id == b.id
    is Route.Chat -> b is Route.Chat && a.uid == b.uid && a.gid == b.gid
    is Route.GroupInfo -> b is Route.GroupInfo && a.gid == b.gid
    is Route.GroupMembers -> b is Route.GroupMembers && a.gid == b.gid
    is Route.GroupHistorySearch -> b is Route.GroupHistorySearch && a.gid == b.gid
    is Route.Messages -> b is Route.Messages
    is Route.Notifications -> b is Route.Notifications
    is Route.Web -> b is Route.Web && normalizedWebUrl(a.url) == normalizedWebUrl(b.url)
    is Route.Container -> when (b) {
        is Route.Container -> a.cid == b.cid
        Route.Favorites -> a.cid == "230267"
        else -> false
    }
    is Route.SuperTopic -> b is Route.SuperTopic && (
        (superTopicId(a.containerId) ?: a.containerId) == (superTopicId(b.containerId) ?: b.containerId)
        )
    is Route.TopicFeed -> b is Route.TopicFeed && a.topic.trim('#').equals(b.topic.trim('#'), ignoreCase = true)
    Route.Favorites -> b is Route.Favorites || (b is Route.Container && b.cid == "230267")
    Route.MyLikes -> b is Route.MyLikes
    Route.Drafts -> b is Route.Drafts
    Route.History -> b is Route.History
    Route.ReadLater -> b is Route.ReadLater
    Route.Accounts -> b is Route.Accounts
    Route.Settings -> b is Route.Settings
    Route.SettingsSearch -> b is Route.SettingsSearch
    is Route.SettingsDetail -> b is Route.SettingsDetail && a.group == b.group
    is Route.SettingsSubDetail -> b is Route.SettingsSubDetail && a.page == b.page
    Route.PredictiveBackSettings -> b is Route.PredictiveBackSettings
    Route.WallpaperSettings -> b is Route.WallpaperSettings
    Route.MediaTopBarSettings -> b is Route.MediaTopBarSettings
    Route.BottomBarOrderSettings -> b is Route.BottomBarOrderSettings
    Route.CenterMenuSettings -> b is Route.CenterMenuSettings
    Route.StatusMoreMenuSettings -> b is Route.StatusMoreMenuSettings
    Route.ProfileMoreMenuSettings -> b is Route.ProfileMoreMenuSettings
    Route.AnywhereSettings -> b is Route.AnywhereSettings
    Route.AnywhereRuleEditor -> b is Route.AnywhereRuleEditor
    Route.AnywherePageSelect -> b is Route.AnywherePageSelect
    Route.AnywhereActionSelect -> b is Route.AnywhereActionSelect
    Route.AnywhereSuperTopicSelect -> b is Route.AnywhereSuperTopicSelect
    Route.ContentFilterSettings -> b is Route.ContentFilterSettings
    Route.McpSettings -> b is Route.McpSettings
    Route.About -> b is Route.About
    Route.Changelog -> b is Route.Changelog
    Route.Nearby -> b is Route.Nearby
    is Route.Topic -> b is Route.Topic
    is Route.Images -> b is Route.Images && a.pics == b.pics
    is Route.Video -> b is Route.Video && a.url == b.url
    is Route.Vote -> b is Route.Vote && a.voteId == b.voteId
    Route.TabLab -> b is Route.TabLab
}

fun normalizeAnywhereRules(rules: List<AnywhereRule>): List<AnywhereRule> {
    val ordered = ArrayList<AnywhereRule>(rules.size)
    val idxByRuleSig = HashMap<String, Int>()
    for (raw in rules) {
        val rule = raw.normalized()
        val sig = rule.dedupSignature()
        val prevIdx = idxByRuleSig[sig]
        if (prevIdx == null) {
            idxByRuleSig[sig] = ordered.size
            ordered += rule
        } else if (!ordered[prevIdx].enabled && rule.enabled) {
            ordered[prevIdx] = rule
        }
    }
    // 同一触发条件只能同时保持开启一个规则：若仍有多条同触发规则为开启状态，仅保留最后开启的那条。
    val lastEnabledByTrigger = HashMap<String, Int>()
    ordered.forEachIndexed { idx, rule ->
        if (rule.enabled) {
            lastEnabledByTrigger[rule.trigger.dedupSignature()] = idx
        }
    }
    return ordered.mapIndexed { idx, rule ->
        val winnerIdx = lastEnabledByTrigger[rule.trigger.dedupSignature()]
        if (rule.enabled && winnerIdx != null && winnerIdx != idx) {
            rule.copy(enabled = false)
        } else {
            rule
        }
    }
}

private fun superTopicMatchesFilter(containerId: String, fallbackUrl: String, filter: String): Boolean {
    val trimmed = filter.trim()
    if (trimmed.isEmpty()) return true
    val targetId = superTopicId(trimmed)
    val baseContainer = superTopicId(containerId) ?: containerId
    if (targetId != null) {
        return baseContainer == targetId || containerId == targetId
    }
    return containerId.equals(trimmed, ignoreCase = true) ||
        fallbackUrl.contains(trimmed, ignoreCase = true)
}

fun encodeAnywhereRules(rules: List<AnywhereRule>): String {
    val arr = JSONArray()
    rules.forEach { rule ->
        val obj = JSONObject()
            .put("id", rule.id)
            .put("name", rule.name)
            .put("enabled", rule.enabled)
        val triggerObj = when (val t = rule.trigger) {
            is AnywhereTrigger.FusionBall -> JSONObject()
                .put("kind", "fusion_ball")
                .put("page", t.pageFilter?.key.orEmpty())
                .put("filter", t.targetFilter)
            is AnywhereTrigger.EnterPage -> JSONObject()
                .put("kind", "enter_page")
                .put("page", t.page.key)
                .put("filter", t.targetFilter)
            is AnywhereTrigger.ButtonClick -> JSONObject()
                .put("kind", "button_click")
                .put("button", t.button.key)
                .put("filter", t.targetFilter)
        }
        obj.put("trigger", triggerObj)
        val actionsArr = JSONArray()
        rule.actions.forEach { action ->
            actionsArr.put(
                JSONObject()
                    .put("type", action.type.key)
                    .put("page", action.page?.key.orEmpty())
                    .put("target", action.target)
                    .put("label", action.label),
            )
        }
        obj.put("actions", actionsArr)
        arr.put(obj)
    }
    return arr.toString()
}

fun parseAnywhereRules(raw: String?): List<AnywhereRule> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        val parsed = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").ifBlank { "rule_$i" }
                val name = obj.optString("name", "")
                val enabled = obj.optBoolean("enabled", true)
                val tObj = obj.optJSONObject("trigger") ?: continue
                val trigger = when (tObj.optString("kind", "")) {
                    "fusion_ball" -> AnywhereTrigger.FusionBall(
                        pageFilter = AnywherePageTarget.fromKey(tObj.optString("page", "")),
                        targetFilter = tObj.optString("filter", ""),
                    )
                    "enter_page" -> {
                        val page = AnywherePageTarget.fromKey(tObj.optString("page", "")) ?: continue
                        AnywhereTrigger.EnterPage(
                            page = page,
                            targetFilter = tObj.optString("filter", ""),
                        )
                    }
                    "button_click" -> {
                        val btn = AnywhereButtonTarget.fromKey(tObj.optString("button", "")) ?: continue
                        AnywhereTrigger.ButtonClick(
                            button = btn,
                            targetFilter = tObj.optString("filter", ""),
                        )
                    }
                    else -> continue
                }
                val actionsArr = obj.optJSONArray("actions") ?: JSONArray()
                val actions = buildList {
                    for (j in 0 until actionsArr.length()) {
                        val aObj = actionsArr.optJSONObject(j) ?: continue
                        val type = AnywhereActionType.fromKey(aObj.optString("type", "")) ?: continue
                        add(
                            AnywhereAction(
                                type = type,
                                page = AnywherePageTarget.fromKey(aObj.optString("page", "")),
                                target = aObj.optString("target", ""),
                                label = aObj.optString("label", ""),
                            ),
                        )
                    }
                }
                add(
                    AnywhereRule(
                        id = id,
                        name = name,
                        enabled = enabled,
                        trigger = trigger,
                        actions = actions,
                    ),
                )
            }
        }
        normalizeAnywhereRules(parsed)
    }.getOrDefault(emptyList())
}

@Stable
object AnywhereEngine {
    var pickerRules by mutableStateOf<List<AnywhereRule>>(emptyList())
        private set
    var pickerContext by mutableStateOf(AnywhereContext())
        private set
    var activeStatusContext by mutableStateOf<Status?>(null)
    var activeSuperTopicContext by mutableStateOf<Triple<String, String, String>?>(null)

    private var boundNav: NavState? = null
    private var boundScope: CoroutineScope? = null
    private var boundLinkHandler: ((String) -> Unit)? = null
    private var boundOpenSearch: (() -> Unit)? = null
    private var suppressDepth = 0
    private val seenEntryIds = LinkedHashSet<Int>()
    private var lastAutoRunAtMs = 0L

    val isSuppressed: Boolean get() = suppressDepth > 0

    fun bind(
        nav: NavState,
        scope: CoroutineScope,
        linkHandler: (String) -> Unit,
    ) {
        boundNav = nav
        boundScope = scope
        boundLinkHandler = linkHandler
    }

    fun registerOpenSearch(handler: (() -> Unit)?) {
        boundOpenSearch = handler
    }

    fun dismissPicker() {
        pickerRules = emptyList()
    }

    fun onEnterRoute(entry: NavEntry?) {
        if (entry == null) return
        if (!seenEntryIds.add(entry.id)) return
        if (seenEntryIds.size > 128) {
            val iter = seenEntryIds.iterator()
            if (iter.hasNext()) {
                iter.next()
                iter.remove()
            }
        }
        if (suppressDepth > 0) return
        if (!App.isSettingsReady() || !App.settings.anywhereEnabled) return
        val route = entry.route
        if (route is Route.AnywhereSettings) return

        val matches = App.settings.anywhereRules.filter { rule ->
            rule.enabled &&
                rule.actions.isNotEmpty() &&
                rule.trigger is AnywhereTrigger.EnterPage &&
                rule.trigger.page.matches(route, rule.trigger.targetFilter)
        }
        if (matches.isEmpty()) return
        val ctx = contextForRoute(route)
        runRulesSequential(matches, ctx, isAutomatic = true)
    }

    fun onButtonClick(button: AnywhereButtonTarget, context: AnywhereContext = AnywhereContext()) {
        if (suppressDepth > 0) return
        if (!App.isSettingsReady() || !App.settings.anywhereEnabled) return
        val merged = mergeContext(context)
        val matches = App.settings.anywhereRules.filter { rule ->
            rule.enabled &&
                rule.actions.isNotEmpty() &&
                rule.trigger is AnywhereTrigger.ButtonClick &&
                rule.trigger.button == button &&
                button.matches(merged, rule.trigger.targetFilter)
        }
        if (matches.isEmpty()) return
        runRulesSequential(matches, merged, isAutomatic = true)
    }

    fun onFusionBallClick(context: AnywhereContext = AnywhereContext()) {
        val merged = mergeContext(context)
        if (!App.isSettingsReady() || !App.settings.anywhereEnabled) {
            App.toast("请先开启 Anywhere")
            val top = boundNav?.stack?.lastOrNull { !it.exiting }?.route
            if (top !is Route.AnywhereSettings) {
                boundNav?.push(Route.AnywhereSettings)
            }
            return
        }
        val candidates = App.settings.anywhereRules.filter { rule ->
            rule.enabled && rule.actions.isNotEmpty() && rule.trigger is AnywhereTrigger.FusionBall
        }
        when {
            candidates.size == 1 -> {
                runRulesSequential(candidates, merged, isAutomatic = false)
            }
            candidates.size > 1 -> {
                pickerContext = merged
                pickerRules = candidates
            }
            else -> {
                App.toast("请先设置点击融合球后要执行的动作")
                val top = boundNav?.stack?.lastOrNull { !it.exiting }?.route
                if (top !is Route.AnywhereSettings) {
                    boundNav?.push(Route.AnywhereSettings)
                }
            }
        }
    }

    fun runRuleNow(rule: AnywhereRule, context: AnywhereContext = AnywhereContext()) {
        if (rule.actions.isEmpty()) {
            App.toast("该规则尚未配置执行动作")
            return
        }
        runRulesSequential(listOf(rule), mergeContext(context), isAutomatic = false)
    }

    private fun mergeContext(raw: AnywhereContext): AnywhereContext {
        val nav = boundNav
        val currentRoute = raw.route ?: nav?.stack?.lastOrNull { !it.exiting }?.route
        val stCtx = activeSuperTopicContext
        return AnywhereContext(
            route = currentRoute,
            superTopicId = raw.superTopicId ?: (currentRoute as? Route.SuperTopic)?.containerId ?: stCtx?.first,
            superTopicTitle = raw.superTopicTitle ?: stCtx?.second,
            superTopicUrl = raw.superTopicUrl ?: (currentRoute as? Route.SuperTopic)?.fallbackUrl ?: stCtx?.third,
            status = raw.status ?: activeStatusContext,
            uid = raw.uid ?: (currentRoute as? Route.Profile)?.uid ?: raw.status?.user?.id ?: activeStatusContext?.user?.id,
            userName = raw.userName ?: raw.status?.user?.name ?: activeStatusContext?.user?.name,
            url = raw.url ?: (currentRoute as? Route.Web)?.url,
        )
    }

    private fun contextForRoute(route: Route): AnywhereContext {
        val st = route as? Route.SuperTopic
        val detail = route as? Route.Detail
        val rememberedStatus = detail?.let { StatusMemory.find(it.id) }
        return mergeContext(
            AnywhereContext(
                route = route,
                superTopicId = st?.containerId,
                superTopicUrl = st?.fallbackUrl,
                status = rememberedStatus,
                uid = (route as? Route.Profile)?.uid ?: rememberedStatus?.user?.id,
                userName = rememberedStatus?.user?.name,
                url = (route as? Route.Web)?.url,
            ),
        )
    }

    private fun pushRouteUnique(nav: NavState?, route: Route): Boolean {
        if (nav == null) return false
        return nav.pushUnique(route) { a, b -> isSameLogicalRoute(a, b) }
    }

    private fun resolveDirectRouteForUrl(rawUrl: String): Route? {
        val unwrapped = unwrapWeiboLink(rawUrl)
        if (unwrapped.startsWith("cobo://", ignoreCase = true)) return null
        val topicId = superTopicId(unwrapped)
        if (topicId != null) {
            val fallback = resolveWeiboLink(unwrapped) ?: "https://m.weibo.cn/p/index?containerid=$topicId"
            return Route.SuperTopic(topicId, fallback)
        }
        weiboTopicQuery(unwrapped)?.let { return Route.TopicFeed(it) }
        weiboVoteId(unwrapped)?.let { voteId ->
            return if (App.repo.guest) {
                Route.Web("https://vote.weibo.com/h5/index/index?vote_id=$voteId", "投票")
            } else {
                Route.Vote(voteId)
            }
        }
        if (
            isImageLink(unwrapped) ||
            isWeiboPhotoPageLink(unwrapped) ||
            isWeiboLiveLink(unwrapped) ||
            isVideoLink(unwrapped) ||
            isWeiboWboxLink(unwrapped) ||
            unwrapped.contains("containerid=231601_", ignoreCase = true) ||
            weiboMentionName(unwrapped) != null ||
            isWeiboShortLink(unwrapped)
        ) {
            return null
        }
        weiboStatusId(unwrapped)?.let { sid ->
            return Route.Detail(sid, "", App.repo.guest)
        }
        weiboUserId(unwrapped)?.let { uid ->
            return Route.Profile(uid)
        }
        return resolveWeiboLink(unwrapped)?.let { Route.Web(it, "网页") }
    }

    private fun runRulesSequential(
        rules: List<AnywhereRule>,
        context: AnywhereContext,
        isAutomatic: Boolean,
    ) {
        val scope = boundScope ?: return
        if (isAutomatic) {
            val now = currentTimeMillis()
            if (now - lastAutoRunAtMs < 180L) return
            lastAutoRunAtMs = now
        }
        scope.launch {
            suppressDepth++
            try {
                val executedKeys = HashSet<String>()
                for (rule in rules) {
                    for (action in rule.actions) {
                        val key = action.dedupSignature()
                        if (!executedKeys.add(key)) continue
                        executeAction(action, context)
                    }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                App.toast(t.message ?: "Anywhere 执行失败")
            } finally {
                suppressDepth = (suppressDepth - 1).coerceAtLeast(0)
            }
        }
    }

    private suspend fun executeAction(action: AnywhereAction, context: AnywhereContext) {
        val nav = boundNav
        val linkHandler = boundLinkHandler
        when (action.type) {
            AnywhereActionType.NavigatePage -> {
                val targetPage = action.page ?: return
                navigateToPage(targetPage, action.target, context, nav, linkHandler)
            }
            AnywhereActionType.OpenSuperTopic -> {
                openSuperTopic(action.target, context, nav)
            }
            AnywhereActionType.CheckInSuperTopic -> {
                checkInSuperTopicAction(action.target, context)
            }
            AnywhereActionType.CheckInAllSuperTopics -> {
                checkInAllSuperTopicsAction()
            }
            AnywhereActionType.OpenUrl -> {
                val rawUrl = action.target.trim().ifBlank { context.url.orEmpty() }
                if (rawUrl.isNotBlank()) {
                    val direct = resolveDirectRouteForUrl(rawUrl)
                    if (direct != null) {
                        pushRouteUnique(nav, direct)
                    } else {
                        linkHandler?.invoke(rawUrl)
                    }
                }
            }
            AnywhereActionType.OpenUserProfile -> {
                val raw = action.target.trim()
                val resolvedUid = when {
                    raw.isBlank() -> context.uid
                    raw.all { it.isDigit() } -> raw
                    else -> runCatching { App.repo.uidForName(raw) }.getOrNull()
                }
                pushRouteUnique(nav, Route.Profile(resolvedUid))
            }
            AnywhereActionType.OpenStatusDetail -> {
                val raw = action.target.trim()
                val sid = when {
                    raw.isNotBlank() -> weiboStatusId(raw) ?: raw
                    else -> context.status?.id
                }
                if (!sid.isNullOrBlank()) {
                    val mid = if (raw.isBlank()) context.status?.mid.orEmpty() else ""
                    pushRouteUnique(nav, Route.Detail(sid, mid))
                } else {
                    App.toast("未指定微博，且当前不在微博上下文中")
                }
            }
            AnywhereActionType.LikeCurrentStatus -> {
                val s = context.status
                if (s != null) {
                    App.toggleStatusLike(s)
                } else {
                    App.toast("当前没有可点赞的微博")
                }
            }
            AnywhereActionType.FavoriteCurrentStatus -> {
                val s = context.status
                if (s != null) {
                    val added = App.repo.toggleLocalFavorite(s)
                    App.toast(if (added) "已收藏到本地" else "已取消本地收藏")
                } else {
                    App.toast("当前没有可收藏的微博")
                }
            }
            AnywhereActionType.RepostCurrentStatus -> {
                val s = context.status
                if (s != null) {
                    App.requestDetailComposer(s.id, isRepost = true)
                    pushRouteUnique(nav, Route.Detail(s.id, s.mid))
                } else {
                    App.toast("当前没有可转发的微博")
                }
            }
            AnywhereActionType.CommentCurrentStatus -> {
                val s = context.status
                if (s != null) {
                    App.requestDetailComposer(s.id, isRepost = false)
                    pushRouteUnique(nav, Route.Detail(s.id, s.mid, initialSection = DetailInitialSection.Comments))
                } else {
                    App.toast("当前没有可评论的微博")
                }
            }
            AnywhereActionType.CopyCurrentLink -> {
                val urlToCopy = when {
                    context.status != null -> buildWeiboShareUrl(context.status)
                    !context.superTopicUrl.isNullOrBlank() -> context.superTopicUrl
                    !context.superTopicId.isNullOrBlank() -> "https://m.weibo.cn/p/index?containerid=${context.superTopicId}"
                    !context.url.isNullOrBlank() -> context.url
                    else -> null
                }
                if (!urlToCopy.isNullOrBlank()) {
                    copyToClipboard(urlToCopy, "链接")
                    App.toast("已复制链接")
                } else {
                    App.toast("当前页面无可复制链接")
                }
            }
            AnywhereActionType.RefreshFeed -> {
                if (nav != null && !(nav.stack.count { !it.exiting } == 1 && nav.stack.firstOrNull()?.route is Route.Main)) {
                    nav.reset(Route.Main)
                }
                nav?.setTab(0)
                App.requestFeedRefresh()
            }
            AnywhereActionType.OpenSearch -> {
                if (nav != null && nav.stack.lastOrNull { !it.exiting }?.route !is Route.Main) {
                    nav.reset(Route.Main)
                }
                nav?.setTab(0)
                boundOpenSearch?.invoke()
            }
            AnywhereActionType.ToggleDarkMode -> {
                val next = App.settings.cycleDarkMode()
                val label = when (next) {
                    1 -> "浅色模式"
                    2 -> "深色模式"
                    else -> "跟随系统"
                }
                App.toast("已切换为$label")
            }
            AnywhereActionType.SwitchAccount -> {
                val accounts = App.store.accounts()
                val currentUid = App.repo.session?.uid
                if (accounts.size > 1) {
                    val idx = accounts.indexOfFirst { it.uid == currentUid }
                    val next = accounts[(idx + 1) % accounts.size]
                    App.repo.switchAccount(next)
                    nav?.reset(Route.Main)
                    App.toast("已切换到 ${next.name.ifBlank { next.uid }}")
                } else {
                    pushRouteUnique(nav, Route.Accounts)
                }
            }
            AnywhereActionType.ShowToast -> {
                App.toast(action.target.ifBlank { "Anywhere 已触发" })
            }
            AnywhereActionType.ShowQuickMenu -> {
                val enabled = App.settings.anywhereRules.filter { it.enabled && it.actions.isNotEmpty() }
                if (enabled.isNotEmpty()) {
                    pickerContext = context
                    pickerRules = enabled
                } else {
                    pushRouteUnique(nav, Route.AnywhereSettings)
                }
            }
            AnywhereActionType.Delay -> {
                val ms = action.target.toLongOrNull()?.coerceIn(50L, 10_000L) ?: 500L
                delay(ms)
            }
        }
    }

    private suspend fun navigateToPage(
        page: AnywherePageTarget,
        target: String,
        context: AnywhereContext,
        nav: NavState?,
        linkHandler: ((String) -> Unit)?,
    ) {
        if (nav == null) return
        val trimmed = target.trim()
        when (page) {
            AnywherePageTarget.Detail -> {
                val sid = trimmed.takeIf { it.isNotEmpty() }?.let { weiboStatusId(it) ?: it }
                    ?: context.status?.id
                if (!sid.isNullOrBlank()) {
                    pushRouteUnique(nav, Route.Detail(sid, context.status?.mid.orEmpty()))
                } else {
                    App.toast("请填写微博 ID 或链接")
                }
            }
            AnywherePageTarget.EditHistory -> {
                val mid = trimmed.ifEmpty { context.status?.mid.orEmpty().ifBlank { context.status?.id.orEmpty() } }
                if (mid.isNotBlank()) pushRouteUnique(nav, Route.EditHistory(mid))
                else App.toast("当前没有微博可查看编辑记录")
            }
            AnywherePageTarget.Profile -> {
                val uid = when {
                    trimmed.isBlank() -> null
                    trimmed.all { it.isDigit() } -> trimmed
                    else -> runCatching { App.repo.uidForName(trimmed) }.getOrNull()
                }
                pushRouteUnique(nav, Route.Profile(uid))
            }
            AnywherePageTarget.Relations -> {
                val uid = trimmed.ifEmpty { context.uid ?: App.repo.session?.uid.orEmpty() }
                if (uid.isNotBlank()) {
                    pushRouteUnique(nav, Route.Relations(uid, RelationKind.Following))
                } else {
                    App.toast("请先登录后再查看关注 / 粉丝列表")
                }
            }
            AnywherePageTarget.Publish -> {
                if (App.repo.guest) App.toast("纯本地模式不能发微博") else pushRouteUnique(nav, Route.Publish(draft = trimmed))
            }
            AnywherePageTarget.Chat -> {
                val uid = trimmed.ifEmpty { context.uid.orEmpty() }
                if (uid.isNotBlank()) {
                    pushRouteUnique(nav, Route.Chat(uid = uid, name = context.userName ?: uid))
                } else {
                    nav.reset(Route.Main)
                    if (BottomBarItem.Messages in App.settings.bottomBarOrder) {
                        nav.setTab(1)
                    } else {
                        nav.push(Route.Messages(NotificationTab.DirectMessage))
                    }
                }
            }
            AnywherePageTarget.Notifications -> pushRouteUnique(nav, Route.Notifications())
            AnywherePageTarget.Vote -> {
                if (trimmed.isNotBlank()) pushRouteUnique(nav, Route.Vote(trimmed))
                else App.toast("未指定投票 ID")
            }
            AnywherePageTarget.Images, AnywherePageTarget.Video -> {
                App.toast("该页面需要具体媒体上下文才能打开")
            }
            AnywherePageTarget.Web -> {
                val url = trimmed.ifEmpty { context.url.orEmpty() }
                if (url.isNotBlank()) {
                    val resolved = resolveWeiboLink(url) ?: url
                    pushRouteUnique(nav, Route.Web(resolved, "网页"))
                } else {
                    App.toast("请填写网页链接")
                }
            }
            AnywherePageTarget.Topic -> pushRouteUnique(nav, Route.Topic())
            AnywherePageTarget.SuperTopic -> openSuperTopic(trimmed, context, nav)
            AnywherePageTarget.TopicFeed -> {
                val topicName = trimmed.trim('#')
                if (topicName.isNotBlank()) pushRouteUnique(nav, Route.TopicFeed(topicName))
                else App.toast("请填写话题名称")
            }
            AnywherePageTarget.HotSearch -> pushRouteUnique(
                nav,
                Route.Container("106003type=25&t=3&disable_hot=1&filter_type=realtimehot", "热搜榜"),
            )
            AnywherePageTarget.Nearby -> pushRouteUnique(nav, Route.Nearby)
            AnywherePageTarget.Favorites -> pushRouteUnique(nav, Route.Favorites)
            AnywherePageTarget.MyLikes -> pushRouteUnique(nav, Route.MyLikes)
            AnywherePageTarget.Drafts -> pushRouteUnique(nav, Route.Drafts)
            AnywherePageTarget.History -> pushRouteUnique(nav, Route.History)
            AnywherePageTarget.ReadLater -> pushRouteUnique(nav, Route.ReadLater)
            AnywherePageTarget.Accounts -> pushRouteUnique(nav, Route.Accounts)
            AnywherePageTarget.Settings -> pushRouteUnique(nav, Route.Settings)
            AnywherePageTarget.SettingsSearch -> pushRouteUnique(nav, Route.SettingsSearch)
            AnywherePageTarget.SettingsDisplay -> pushRouteUnique(nav, Route.SettingsDetail(SettingsGroup.Display))
            AnywherePageTarget.SettingsFeed -> pushRouteUnique(nav, Route.SettingsDetail(SettingsGroup.Feed))
            AnywherePageTarget.SettingsAccount -> pushRouteUnique(nav, Route.SettingsDetail(SettingsGroup.AccountAndContent))
            AnywherePageTarget.SettingsUpdate -> pushRouteUnique(nav, Route.SettingsDetail(SettingsGroup.Other))
            AnywherePageTarget.SettingsOther -> pushRouteUnique(nav, Route.SettingsDetail(SettingsGroup.Other))
            AnywherePageTarget.SettingsAppearance -> pushRouteUnique(nav, Route.SettingsSubDetail(SettingsSubPage.AppearanceLayout))
            AnywherePageTarget.SettingsBars -> pushRouteUnique(nav, Route.SettingsSubDetail(SettingsSubPage.BarsAndNavigation))
            AnywherePageTarget.SettingsGestures -> pushRouteUnique(nav, Route.SettingsSubDetail(SettingsSubPage.GesturesAndMotion))
            AnywherePageTarget.SettingsMedia -> pushRouteUnique(nav, Route.SettingsDetail(SettingsGroup.Media))
            AnywherePageTarget.BottomBarOrder -> pushRouteUnique(nav, Route.BottomBarOrderSettings)
            AnywherePageTarget.ContentFilter -> pushRouteUnique(nav, Route.ContentFilterSettings)
            AnywherePageTarget.PredictiveBack -> pushRouteUnique(nav, Route.PredictiveBackSettings)
            AnywherePageTarget.MediaTopBar -> pushRouteUnique(nav, Route.MediaTopBarSettings)
            AnywherePageTarget.About -> pushRouteUnique(nav, Route.About)
            AnywherePageTarget.Changelog -> pushRouteUnique(nav, Route.Changelog)
        }
    }

    private suspend fun resolveSuperTopicIdAndUrl(
        rawTarget: String,
        context: AnywhereContext,
    ): Pair<String, String>? {
        val trimmed = rawTarget.trim()
        if (trimmed.isEmpty()) {
            val cid = context.superTopicId?.takeIf { it.isNotBlank() } ?: return null
            val url = context.superTopicUrl?.takeIf { it.isNotBlank() }
                ?: "https://m.weibo.cn/p/index?containerid=$cid"
            return cid to url
        }
        val directId = superTopicId(trimmed)
        if (directId != null) {
            val fallback = resolveWeiboLink(trimmed) ?: "https://m.weibo.cn/p/index?containerid=$directId"
            return directId to fallback
        }
        val hits = runCatching { App.repo.searchSuperTopics(trimmed) }.getOrDefault(emptyList())
        val match = hits.firstOrNull { !it.containerId.isNullOrBlank() }
        val cid = match?.containerId ?: return null
        val fallback = match.scheme.takeIf { it.isNotBlank() && superTopicId(it) == cid }
            ?.let(::resolveWeiboLink)
            ?: "https://m.weibo.cn/p/index?containerid=$cid"
        return cid to fallback
    }

    private suspend fun openSuperTopic(
        rawTarget: String,
        context: AnywhereContext,
        nav: NavState?,
    ) {
        if (nav == null) return
        val resolved = resolveSuperTopicIdAndUrl(rawTarget, context)
        if (resolved == null) {
            App.toast("未找到指定超话")
            return
        }
        val (cid, url) = resolved
        pushRouteUnique(nav, Route.SuperTopic(cid, url))
    }

    private suspend fun checkInSuperTopicAction(
        rawTarget: String,
        context: AnywhereContext,
        allowVerifyPrompt: Boolean = true,
    ) {
        if (App.repo.guest) {
            App.toast("请先登录后再签到超话")
            return
        }
        val resolved = resolveSuperTopicIdAndUrl(rawTarget, context)
        if (resolved == null) {
            App.toast("未找到可签到的超话")
            return
        }
        when (val res = App.repo.checkInSuperTopic(resolved.first)) {
            is SuperTopicCheckInResult.Success -> App.toast(res.message)
            is SuperTopicCheckInResult.Failure -> {
                val scope = boundScope
                val prompted = allowVerifyPrompt && requestSuperTopicRiskVerify(
                    failure = res,
                    superTopicId = resolved.first,
                    uid = App.repo.currentUidOrNull(),
                    onCompleted = scope?.let { s ->
                        { s.launch { checkInSuperTopicAction(rawTarget, context, allowVerifyPrompt = false) } }
                    },
                )
                if (!prompted) {
                    App.toast(res.message)
                }
            }
        }
    }

    private suspend fun checkInAllSuperTopicsAction(allowVerifyPrompt: Boolean = true) {
        if (App.repo.guest) {
            App.toast("请先登录后再签到超话")
            return
        }
        val collected = ArrayList<FollowedSuperTopic>()
        val seen = HashSet<String>()
        var page = 1
        var hasMore = true
        while (hasMore && page <= FOLLOWED_SUPERTOPICS_PAGE_LIMIT) {
            val res = runCatching { App.repo.followedSuperTopicsPage(page) }.getOrNull() ?: break
            val before = seen.size
            for (item in res.items) {
                if (seen.add(item.id)) collected += item
            }
            if (seen.size == before) break
            hasMore = res.hasMore && res.items.isNotEmpty()
            page++
        }
        val checkedInOverrides = App.repo.superTopicCheckInOverrides
        val targets = collected.filter { !it.checkedInToday && it.id !in checkedInOverrides }
        if (targets.isEmpty()) {
            App.toast(if (collected.isEmpty()) "未获取到已关注超话" else "今日超话已全部签到")
            return
        }
        var ok = 0
        var fail = 0
        var verifyTarget: Pair<String, SuperTopicCheckInResult.Failure>? = null
        var consecutiveVerifies = 0
        for (item in targets) {
            when (val res = App.repo.checkInSuperTopic(item.id)) {
                is SuperTopicCheckInResult.Success -> {
                    ok++
                    consecutiveVerifies = 0
                }
                is SuperTopicCheckInResult.Failure -> {
                    fail++
                    if (res.requiresVerify) {
                        if (verifyTarget == null ||
                            (verifyTarget.second.verifyUrl.isNullOrBlank() && !res.verifyUrl.isNullOrBlank())
                        ) {
                            verifyTarget = item.id to res
                        }
                        consecutiveVerifies++
                        if (consecutiveVerifies >= 2) break
                    } else {
                        consecutiveVerifies = 0
                    }
                }
            }
            delay(600L)
        }
        val scope = boundScope
        val prompted = allowVerifyPrompt && verifyTarget != null && requestSuperTopicRiskVerify(
            failure = verifyTarget.second,
            superTopicId = verifyTarget.first,
            uid = App.repo.currentUidOrNull(),
            onCompleted = scope?.let { s ->
                { s.launch { checkInAllSuperTopicsAction(allowVerifyPrompt = false) } }
            },
        )
        if (!prompted) {
            val base = "超话一键签到完成：成功 $ok 个" + if (fail > 0) "，失败 $fail 个" else ""
            App.toast(if (verifyTarget != null) "$base（需完成安全验证）" else base)
        }
    }
}
