package com.cobo.app.data

import com.cobo.app.platform.PlatformContext
import com.cobo.app.platform.PlatformPrefs
import com.cobo.app.platform.syncNotificationSchedule
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cobo.app.json.JSONArray
import kotlin.math.roundToInt

enum class FeedTabItem(val key: String, val label: String, val tag: String) {
    None("none", "隐藏", "feed_tab_none"),
    Follow("follow", "关注", "feed_tab_follow"),
    Circle("circle", "好友圈", "feed_tab_circle"),
    Recommend("recommend", "推荐", "feed_tab_recommend"),
    Hot("hot", "热点", "feed_tab_hot"),
    Local("local", "本地关注", "feed_tab_local"),
    Original("original", "原创微博", "feed_tab_original"),
    Special("special", "特别关注", "feed_tab_special"),
    Secret("secret", "悄悄关注", "feed_tab_secret"),
    Favorites("favorites", "收藏", "feed_tab_favorites"),
    Nearby("nearby", "附近", "feed_tab_nearby"),
    Messages("messages", "聚合消息", "feed_tab_messages"),

    /**
     * 自建的关注分组。分组本身是账号里的数据，页面上按分组逐个列出，选中哪个由
     * [FeedTabSelection.group] 决定；单独留下这一项只用来表示「分组」这一类。
     */
    Group("group", "关注分组", "feed_tab_group"),
    ;

    companion object {
        val DefaultCenterMenuItems: List<FeedTabItem> =
            entries.filter { it != None && it != Group && it != Messages }

        fun centerMenuLabel(item: FeedTabItem): String =
            if (item == Follow) "全部" else item.label

        fun normalizeCenterMenuItems(items: List<FeedTabItem>): List<FeedTabItem> {
            val cleaned = items.filter { it != None && it != Group && it != Messages }.distinct()
            return cleaned.ifEmpty { listOf(Follow) }
        }

        fun fromKey(key: String?, default: FeedTabItem): FeedTabItem {
            return entries.firstOrNull { it.key == key } ?: default
        }
    }
}

/**
 * 首页某一栏看什么。内置流直接用 [item]；关注分组是 [item] 为 [FeedTabItem.Group]
 * 再加上具体那一组的 gid 与名字 —— 分组是账号里的数据，不能写进枚举。
 */
data class FeedTabSelection(
    val item: FeedTabItem,
    val group: FollowGroup? = null,
) {
    /** 分组跟着 gid 走：同一栏里换个分组就是换了一条流。 */
    val key: String
        get() = when {
            item != FeedTabItem.Group -> item.key
            group != null -> "group_${group.gid}"
            else -> FeedTabItem.Group.key
        }

    val label: String
        get() = when {
            item != FeedTabItem.Group -> item.label
            group != null -> group.title.ifBlank { FeedTabItem.Group.label }
            else -> FeedTabItem.Group.label
        }

    val isGroup: Boolean get() = item == FeedTabItem.Group && group != null
}

/**
 * 设置与顶栏「更多」菜单共用的一份选项：内置流在前，关注分组跟在后。
 *
 * 当前选中的分组即使这次没拉到（分组被删了、或者还没加载完）也留在列表里，
 * 否则那一栏会突然没有对应项、而且没法改回去。
 */
fun feedTabOptions(
    groups: List<FollowGroup>,
    allowNone: Boolean,
    current: FeedTabSelection? = null,
    allowMessages: Boolean = false,
): List<FeedTabSelection> = buildList {
    if (allowNone) add(FeedTabSelection(FeedTabItem.None))
    FeedTabItem.entries
        .filter {
            it != FeedTabItem.None &&
                it != FeedTabItem.Group &&
                (allowMessages || it != FeedTabItem.Messages)
        }
        .forEach { add(FeedTabSelection(it)) }
    groups.forEach { add(FeedTabSelection(FeedTabItem.Group, it)) }
    current?.takeIf { it.isGroup && groups.none { group -> group.gid == it.group?.gid } }
        ?.let { add(it) }
}

/**
 * C11: 构建首页中间栏下拉列表选项：按 [centerMenuItems] 自定义顺序与可见集合列出内置分类，
 * 并按 [hiddenGroupIds] 过滤不用的自建关注分组。
 */
fun feedCenterMenuOptions(
    groups: List<FollowGroup>,
    centerMenuItems: List<FeedTabItem>,
    hiddenGroupIds: Set<String> = emptySet(),
    current: FeedTabSelection? = null,
): List<FeedTabSelection> = buildList {
    FeedTabItem.normalizeCenterMenuItems(centerMenuItems).forEach { add(FeedTabSelection(it)) }
    val visibleGroups = groups.filter { it.gid.isNotBlank() && it.gid !in hiddenGroupIds }
    visibleGroups.forEach { add(FeedTabSelection(FeedTabItem.Group, it)) }
    current?.takeIf {
        it.isGroup &&
            it.group?.gid !in hiddenGroupIds &&
            visibleGroups.none { group -> group.gid == it.group?.gid }
    }?.let { add(it) }
}

/** 首页搜索面板展开、收回的方式。 */
enum class SearchPanelAnimation(val key: String, val label: String) {
    Vertical("vertical", "上下扩展"),
    Fade("fade", "淡入淡出"),
    ;

    companion object {
        fun fromKey(key: String?): SearchPanelAnimation {
            return entries.firstOrNull { it.key == key } ?: Fade
        }
    }
}

/** 主页顶栏样式：默认双行、极简（迷你）或极简（标准）。 */
enum class FeedTopBarStyle(val key: String, val label: String) {
    Default("default", "双行（默认）"),
    MinimalTiny("minimal_tiny", "极简（迷你）"),
    MinimalFull("minimal_full", "极简（标准）"),
    ;

    companion object {
        fun fromKey(key: String?, legacyMinimal: Boolean = false): FeedTopBarStyle =
            entries.firstOrNull { it.key == key }
                ?: if (legacyMinimal) MinimalFull else Default
    }
}

/** 微博卡片长按与右上角三点菜单中可开关显示的操作项（顺序与弹窗一致）。 */
enum class StatusMoreMenuItem(
    val key: String,
    val label: String,
    val summary: String? = null,
) {
    ShareCard("share_card", "图文分享", "生成微博长图或卡片分享"),
    ShareLink("share_link", "分享微博链接", "调用系统分享面板发送链接"),
    ShareToDm("share_to_dm", "分享到微博私信", "需登录，选择会话直接发送"),
    CopyText("copy_text", "复制微博正文"),
    CopyLink("copy_link", "复制微博链接"),
    LocalFavorite("local_favorite", "收藏到本地"),
    CloudFavorite("cloud_favorite", "收藏到微博账号", "需登录"),
    ReadLater("read_later", "稍后再看"),
    Follow("follow", "关注 / 取消关注", "非自己发出的微博显示"),
    NotInterested("not_interested", "不感兴趣", "推荐流中减少此类内容推荐"),
    LocalMute("local_mute", "本地屏蔽", "非自己发出的微博显示"),
    Report("report", "举报微博", "需登录，非自己发出的微博显示"),
    Edit("edit", "编辑微博", "仅自己发出的微博显示"),
    Delete("delete", "删除微博", "仅自己发出的微博显示"),
    ;

    companion object {
        val DefaultOrder: List<StatusMoreMenuItem> = entries.toList()

        fun fromKey(key: String?): StatusMoreMenuItem? =
            entries.firstOrNull { it.key == key }

        /** C31: 规范化自定义菜单顺序：保留去重后的自定义顺序并补齐新增枚举项。 */
        fun normalizeOrder(items: List<StatusMoreMenuItem>): List<StatusMoreMenuItem> = buildList(entries.size) {
            items.forEach { item -> if (item !in this) add(item) }
            entries.forEach { item -> if (item !in this) add(item) }
        }
    }
}

/** C31: 个人主页右上角三点菜单中可排序与开关显示的操作项（默认顺序与经典菜单分组一致）。 */
enum class ProfileMoreMenuItem(
    val key: String,
    val label: String,
    val summary: String? = null,
    val defaultGroup: Int = 2,
) {
    SearchProfile("search_profile", "搜索主页微博", "开启「将搜索收进更多」时显示", defaultGroup = 0),
    FilterProfile("filter_profile", "筛选与显示", "开启「将筛选收进更多」时显示", defaultGroup = 0),
    SpecialFollow("special_follow", "特别关注", "本地特别关注标记", defaultGroup = 1),
    SecretFollow("secret_follow", "悄悄关注", "本地悄悄关注标记", defaultGroup = 1),
    LocalFollow("local_follow", "本地关注", "本地关注标记", defaultGroup = 1),
    EditFollowGroup("edit_follow_group", "编辑关注分组", "需登录，仅他人主页显示", defaultGroup = 1),
    Settings("settings", "设置", "仅自己的主页显示", defaultGroup = 2),
    EditProfile("edit_profile", "编辑资料", "仅自己的主页显示", defaultGroup = 2),
    WebEditProfile("web_edit_profile", "网页端编辑资料", "仅自己的主页显示", defaultGroup = 2),
    DirectMessage("direct_message", "发私信", "部分头部样式下仅他人主页显示", defaultGroup = 2),
    BasicInfo("basic_info", "基本资料", defaultGroup = 2),
    LocalRemark("local_remark", "设置本地备注", "仅他人主页显示（已设备注时显示为修改本地备注）", defaultGroup = 2),
    CopyLink("copy_link", "复制链接", defaultGroup = 2),
    QrCode("qr_code", "二维码", defaultGroup = 2),
    CopyDiagLog("copy_diag_log", "复制加载日志", defaultGroup = 2),
    LocalMute("local_mute", "本地静音", "仅他人主页显示", defaultGroup = 3),
    MuteReposts("mute_reposts", "屏蔽其转发", "仅他人主页显示", defaultGroup = 3),
    Report("report", "举报", "需登录，仅他人主页显示", defaultGroup = 4),
    BlockUser("block_user", "加入黑名单", "需登录，仅他人主页显示", defaultGroup = 4),
    ;

    val isAlert: Boolean
        get() = this == Report || this == BlockUser

    companion object {
        val DefaultOrder: List<ProfileMoreMenuItem> = entries.toList()

        fun fromKey(key: String?): ProfileMoreMenuItem? =
            entries.firstOrNull { it.key == key }

        /** C31: 规范化个人主页三点菜单顺序：保留去重后的自定义顺序并补齐新增枚举项。 */
        fun normalizeOrder(items: List<ProfileMoreMenuItem>): List<ProfileMoreMenuItem> = buildList(entries.size) {
            items.forEach { item -> if (item !in this) add(item) }
            entries.forEach { item -> if (item !in this) add(item) }
        }
    }
}

enum class PredictiveBackBackdropStyle(val key: String, val label: String) {
    Coui("coui", "COUI 风格"),
    Blur("blur", "统一模糊"),
    Dim("dim", "统一压暗"),
    None("none", "关闭"),
    ;

    companion object {
        fun fromKey(key: String?): PredictiveBackBackdropStyle =
            entries.firstOrNull { it.key == key } ?: Coui
    }
}

enum class ProfileHeaderStyle(val key: String, val label: String, val summary: String) {
    RightSingleRow("right_single_row", "右侧单行", "统计与按钮单行齐平"),
    RightStacked("right_stacked", "右侧双层", "上行统计，下行按钮"),
    CoverAction("cover_action", "按钮上封面", "按钮上封面，纯统计"),
    Centered("centered", "居中对称", "头像与信息整体居中"),
    ;

    companion object {
        fun fromKey(key: String?): ProfileHeaderStyle =
            entries.firstOrNull { it.key == key } ?: RightSingleRow
    }
}

/** 看图页默认加载画质。 */
enum class ImageBrowseQuality(val key: String, val label: String) {
    Default("default", "默认"),
    Original("original", "原图"),
    ;

    companion object {
        fun fromKey(key: String?): ImageBrowseQuality {
            return entries.firstOrNull { it.key == key } ?: Default
        }
    }
}

/** 底栏「微博」标签页点击行为。 */
enum class FeedTabTapAction(val key: String, val label: String) {
    DoubleTapRefresh("double_tap_refresh", "双击回顶并刷新"),
    SingleTapTopReturn("single_tap_top_return", "单击回顶/返回原位，双击刷新"),
    SingleTapRefresh("single_tap_refresh", "单击回顶并刷新"),
    ;

    companion object {
        fun fromKey(key: String?): FeedTabTapAction {
            return entries.firstOrNull { it.key == key } ?: DoubleTapRefresh
        }
    }
}

/** 视频播放默认清晰度。 */
enum class VideoDefaultQuality(val key: String, val label: String) {
    Auto("auto", "自动"),
    Original("original", "原画"),
    High("high", "高清"),
    Standard("standard", "标清"),
    ;

    companion object {
        fun fromKey(key: String?): VideoDefaultQuality {
            return entries.firstOrNull { it.key == key } ?: Auto
        }
    }
}

/** 非直播视频播放完毕后的动作。 */
enum class VideoCompleteAction(val key: String, val label: String) {
    None("none", "什么都不做"),
    Exit("exit", "退出播放"),
    Loop("loop", "循环播放"),
    ;

    companion object {
        fun fromKey(key: String?): VideoCompleteAction {
            return entries.firstOrNull { it.key == key } ?: Exit
        }
    }
}

/** 收藏夹排序维度。 */
enum class FavoritesSortMode(val key: String, val label: String) {
    PublishTime("publish_time", "发布时间"),
    FavoriteTime("favorite_time", "收藏时间"),
    ;

    companion object {
        fun fromKey(key: String?): FavoritesSortMode =
            entries.firstOrNull { it.key == key } ?: PublishTime
    }
}

/** 超过 9 张图片的微博在卡片网格中的显示方式。 */
enum class OverNineImageDisplayMode(val key: String, val label: String) {
    CollapseNine("collapse_nine", "折叠成 9 张"),
    CollapseWithCount("collapse_with_count", "覆盖蒙版显示剩余数量"),
    ExpandAll("expand_all", "全部展开"),
    ;

    companion object {
        fun fromKey(key: String?): OverNineImageDisplayMode {
            return entries.firstOrNull { it.key == key } ?: CollapseNine
        }
    }
}

/** 底栏左下角融合球按钮的功能，复用 [BottomBarItem] 的图标、文案与分组，并保留 Anywhere 融合球规则动作。 */
enum class BottomLeftAction(
    val bottomBarItem: BottomBarItem,
    val label: String = bottomBarItem.label,
    val description: String = bottomBarItem.description,
) {
    Refresh(BottomBarItem.Refresh, label = "回到顶部刷新"),
    Search(BottomBarItem.Search),
    Favorites(BottomBarItem.Favorites, label = "打开收藏夹"),
    Anywhere(
        BottomBarItem.AnywhereSettings,
        description = "执行已配置的 Anywhere 融合球规则",
    ),
    Messages(BottomBarItem.Messages),
    Feed(BottomBarItem.Feed),
    Profile(BottomBarItem.Profile),
    Publish(BottomBarItem.Publish),
    Notifications(BottomBarItem.Notifications),
    HotSearch(BottomBarItem.HotSearch),
    Topic(BottomBarItem.Topic),
    Nearby(BottomBarItem.Nearby),
    ReadLater(BottomBarItem.ReadLater),
    History(BottomBarItem.History),
    MyLikes(BottomBarItem.MyLikes),
    Drafts(BottomBarItem.Drafts),
    MyStatuses(BottomBarItem.MyStatuses),
    Accounts(BottomBarItem.Accounts),
    Settings(BottomBarItem.Settings),
    SettingsSearch(BottomBarItem.SettingsSearch),
    BottomBarOrderSettings(BottomBarItem.BottomBarOrderSettings),
    ContentFilter(BottomBarItem.ContentFilter),
    About(BottomBarItem.About),
    Changelog(BottomBarItem.Changelog),
    ;

    val key: String
        get() = bottomBarItem.key

    val category: BottomBarCategory
        get() = bottomBarItem.category

    companion object {
        /** 按底栏分组与 [BottomBarItem] 顺序排列后的选项列表，供弹窗与菜单展示。 */
        val groupedEntries: List<Pair<BottomBarCategory, List<BottomLeftAction>>> by lazy {
            BottomBarCategory.entries.mapNotNull { category ->
                val items = entries
                    .filter { it.category == category }
                    .sortedBy { it.bottomBarItem.ordinal }
                if (items.isEmpty()) null else category to items
            }
        }

        val orderedEntries: List<BottomLeftAction> by lazy {
            groupedEntries.flatMap { it.second }
        }

        fun fromKey(key: String?): BottomLeftAction {
            return entries.firstOrNull { it.key == key } ?: Refresh
        }

        fun fromBottomBarItem(item: BottomBarItem): BottomLeftAction {
            return entries.first { it.bottomBarItem == item }
        }
    }
}

/** 底栏定制页面的分组标签。 */
enum class BottomBarCategory(val label: String) {
    Core("核心与创作"),
    Discovery("常用与发现"),
    Library("我的内容库"),
    Tools("设置与工具"),
}

/**
 * 悬浮底栏可自由组合的栏位项目：前 3 项位于主胶囊内，第 4~10 项收进右下角融合球
 * （第 4 项为融合球单击直达，第 4~10 项均可通过长按右下角融合球选择；至少 3 项，最多 10 项；左下角融合球固定不调）。
 */
enum class BottomBarItem(
    val key: String,
    val label: String,
    val category: BottomBarCategory,
    val description: String,
) {
    Messages("messages", "消息", BottomBarCategory.Core, "打开消息与私信页面"),
    Feed("feed", "微博", BottomBarCategory.Core, "切换至首页微博信息流"),
    Profile("profile", "我", BottomBarCategory.Core, "切换至「我」页面"),
    Publish("publish", "发微博", BottomBarCategory.Core, "打开发布新微博编辑器"),
    Refresh("refresh", "刷新", BottomBarCategory.Core, "回到顶部并刷新当前信息流或消息列表"),
    Search("search", "搜索", BottomBarCategory.Discovery, "展开首页微博与用户搜索"),
    Notifications("notifications", "通知", BottomBarCategory.Discovery, "跳转 @我、评论与赞通知页"),
    HotSearch("hot_search", "热搜榜", BottomBarCategory.Discovery, "跳转微博实时热搜榜"),
    Topic("topic", "超话", BottomBarCategory.Discovery, "跳转超话广场"),
    Nearby("nearby", "附近", BottomBarCategory.Discovery, "跳转附近微博"),
    Favorites("favorites", "收藏夹", BottomBarCategory.Library, "跳转微博与本地收藏夹"),
    ReadLater("read_later", "稍后再看", BottomBarCategory.Library, "跳转稍后再看离线列表"),
    History("history", "浏览历史", BottomBarCategory.Library, "跳转最近浏览历史"),
    MyLikes("my_likes", "我赞过的", BottomBarCategory.Library, "跳转我赞过的微博列表"),
    Drafts("drafts", "草稿箱", BottomBarCategory.Library, "跳转未发送的微博草稿箱"),
    MyStatuses("my_statuses", "我的微博", BottomBarCategory.Library, "直达个人微博主页"),
    Accounts("accounts", "账号管理", BottomBarCategory.Tools, "跳转账号切换与管理页"),
    Settings("settings", "设置", BottomBarCategory.Tools, "跳转应用设置主页"),
    SettingsSearch("settings_search", "设置搜索", BottomBarCategory.Tools, "直接搜索应用设置项"),
    BottomBarOrderSettings("bottom_bar_order", "跳转到底栏自定义设置", BottomBarCategory.Tools, "快速打开底栏自定义设置页"),
    AnywhereSettings("anywhere", "Anywhere", BottomBarCategory.Tools, "跳转 Anywhere 快捷规则页"),
    ContentFilter("content_filter", "内容过滤", BottomBarCategory.Tools, "跳转屏蔽词与内容过滤设置"),
    About("about", "关于", BottomBarCategory.Tools, "跳转关于 Cobo 页面"),
    Changelog("changelog", "更新日志", BottomBarCategory.Tools, "跳转版本更新日志"),
    ;

    companion object {
        const val MinCount: Int = 3
        const val MaxCount: Int = 10

        val DefaultOrder: List<BottomBarItem> = listOf(Messages, Feed, Profile, Publish)

        fun fromKey(key: String?): BottomBarItem? =
            entries.firstOrNull { it.key == key }

        /** 始终保证去重、至少保留 [MinCount] 项且不超过 [MaxCount] 项。 */
        fun normalize(items: List<BottomBarItem>): List<BottomBarItem> = buildList(MaxCount) {
            items.forEach { item ->
                if (item !in this && size < MaxCount) add(item)
            }
            if (size < MinCount) {
                DefaultOrder.forEach { item ->
                    if (item !in this && size < MinCount) add(item)
                }
            }
        }

        fun parse(raw: String?): List<BottomBarItem> {
            if (raw.isNullOrBlank()) return DefaultOrder
            val parsed = raw.split(',').mapNotNull { fromKey(it.trim()) }
            if (parsed.isEmpty()) return DefaultOrder
            return normalize(parsed)
        }

        fun encode(items: List<BottomBarItem>): String =
            normalize(items).joinToString(",") { it.key }

        fun summary(items: List<BottomBarItem>): String =
            normalize(items).joinToString(" · ") { it.label }
    }
}

/** 能够直接进入设置（或设置搜索）的底栏项目集合。 */
val SettingsEntryBottomBarItems: Set<BottomBarItem> = setOf(
    BottomBarItem.Profile,
    BottomBarItem.Settings,
    BottomBarItem.SettingsSearch,
)

const val SettingsEntryGuardMessage: String =
    "至少保留「我」、底栏「设置」或首页左下角融合球之一作为设置入口"

/**
 * 判断当前底栏项与首页左下角融合球配置下，应用内是否仍至少保留一个可达设置入口。
 *
 * 消息页左下角融合球在登录态仅提供通知分类菜单，不含设置入口，因此不纳入判定；
 * 底栏仅按去重与上限 [BottomBarItem.MaxCount] 裁切，不对少于 3 项的输入自动补全。
 */
fun hasAccessibleSettingsEntry(
    bottomBarOrder: List<BottomBarItem>,
    showHomeBottomLeftBall: Boolean,
): Boolean =
    showHomeBottomLeftBall ||
        bottomBarOrder.distinct().take(BottomBarItem.MaxCount).any { it in SettingsEntryBottomBarItems }

/**
 * 校验底栏修改是否安全：修改前存在可达设置入口时，修改后仍须至少保留一个；
 * 若因历史配置或备份已处于无入口状态，则允许继续调整以便重新加回入口。
 */
fun canApplyBottomBarOrder(
    currentOrder: List<BottomBarItem>,
    nextOrder: List<BottomBarItem>,
    showHomeBottomLeftBall: Boolean,
): Boolean =
    !hasAccessibleSettingsEntry(currentOrder, showHomeBottomLeftBall) ||
        hasAccessibleSettingsEntry(nextOrder, showHomeBottomLeftBall)

/** 「我」页入口与一级设置选项左侧图标的配色样式，默认使用 ColorOS 17 语义彩色。 */
enum class MeIconStyle(val key: String, val label: String) {
    Colorful("colorful", "默认"),
    Monochrome("monochrome", "黑白"),
    Accent("accent", "强调色"),
    ;

    companion object {
        fun fromKey(key: String?): MeIconStyle {
            return entries.firstOrNull { it.key == key } ?: Colorful
        }
    }
}

/** 前台自动同步未读消息数的轮询间隔。 */
enum class ForegroundUnreadInterval(val seconds: Int, val label: String) {
    Sec15(15, "15 秒"),
    Sec30(30, "30 秒"),
    Sec45(45, "45 秒"),
    Sec60(60, "60 秒"),
    Sec120(120, "2 分钟"),
    ;

    companion object {
        fun fromSeconds(seconds: Int): ForegroundUnreadInterval =
            entries.firstOrNull { it.seconds == seconds } ?: Sec30
    }
}

/** 底栏「消息」标签页默认展示内容。 */
enum class MessagesTabContent(val key: String, val label: String) {
    DirectMessages("messages", "私信"),
    Notifications("notifications", "通知"),
    ;

    companion object {
        fun fromShowNotifications(showNotifications: Boolean): MessagesTabContent =
            if (showNotifications) Notifications else DirectMessages

        fun fromKey(key: String?): MessagesTabContent =
            entries.firstOrNull { it.key == key } ?: DirectMessages
    }
}

/** 页面切换与卡片展开/返回动画的播放速度（三档）。 */
enum class AnimationSpeed(
    val key: String,
    val label: String,
    val durationScale: Float,
) {
    Fast("fast", "快速", 0.75f),
    Standard("standard", "标准", 1.0f),
    Slow("slow", "舒缓", 1.35f),
    ;

    fun scaleDuration(baseMillis: Int): Int =
        (baseMillis * durationScale).roundToInt().coerceAtLeast(1)

    companion object {
        fun fromKey(key: String?): AnimationSpeed {
            return entries.firstOrNull { it.key == key } ?: Standard
        }
    }
}

/**
 * 微博页在横屏 / 宽屏下的排版模式：瀑布流（多列瀑布流 + 正文左文右评）或双栏（左列表 + 右详情）。
 * 该模式只作用于微博页；「消息」与「我」页在宽屏下始终使用左右双栏。
 */
enum class LandscapeLayoutMode(val key: String, val label: String) {
    Waterfall("waterfall", "瀑布流"),
    DualPane("dual_pane", "双栏"),
    ;

    companion object {
        fun fromKey(key: String?): LandscapeLayoutMode =
            entries.firstOrNull { it.key == key } ?: Waterfall
    }
}

const val MinLandscapeFeedColumns = 1
const val MaxLandscapeFeedColumns = 4
const val DefaultLandscapeFeedColumns = 2

const val MinPinchZoomSensitivity = 20
const val MaxPinchZoomSensitivity = 150
const val DefaultPinchZoomSensitivity = 65

const val MinChatUnreadPromptThreshold = 1
const val MaxChatUnreadPromptThreshold = 999
const val DefaultChatUnreadPromptThreshold = 1
val ChatUnreadPromptThresholdPresets: List<Int> = listOf(1, 5, 10, 20)

fun clampChatUnreadPromptThreshold(value: Int): Int =
    value.coerceIn(MinChatUnreadPromptThreshold, MaxChatUnreadPromptThreshold)

fun parseChatUnreadPromptThresholdInput(raw: String): Int? {
    val parsed = raw.trim().toIntOrNull() ?: return null
    return parsed.takeIf { it in MinChatUnreadPromptThreshold..MaxChatUnreadPromptThreshold }
}

/** 宽屏双指缩放切换列数时的步进模式。 */
enum class PinchStepMode(
    val code: Int,
    val label: String,
    val summary: String,
) {
    OneByOne(
        0,
        "单次切换",
        "每次双指缩放最多切换 1 列，松手后再继续切换下一列",
    ),
    Continuous(
        1,
        "连续切换",
        "单次双指缩放不松手即可连续跨越多个列数",
    ),
    ;

    companion object {
        fun fromCode(
            code: Int,
            default: PinchStepMode = OneByOne,
        ): PinchStepMode = entries.firstOrNull { it.code == code } ?: default
    }
}

/** 宽屏双指缩放切换列数时的动效风格（默认 ColorOS 17 相册原生版）。 */
enum class PinchReflowStyle(
    val code: Int,
    val label: String,
    val summary: String,
) {
    ClassicBounce(
        0,
        "高弹原版（中点适应）",
        "围绕双指中点缩放回弹 + 卡片错峰过冲弹簧，锁定手指标的卡片不跑偏",
    ),
    GentleElastic(
        1,
        "温柔弹性版（中点适应）",
        "围绕双指中点 ±5% 轻柔跟手，全卡同步低过冲温柔落位并锚定当前卡片",
    ),
    MicroSync(
        2,
        "微跟手同步版（中点适应）",
        "围绕双指中点 ±6% 实时微跟手与轻拖动，换列后无回弹同步平滑落位",
    ),
    LinearNoBounce(
        3,
        "零回弹直线版（中点适应）",
        "无外层缩放，临界阻尼直线滑移落位，同时锁定双指中点卡片不跳位置",
    ),
    FocalContinuous(
        4,
        "焦点中心连续重排",
        "以两指中点为绝对中心向四周发散/聚拢，逐卡实时跟随手指连续过渡并锁定焦点",
    ),
    Dokar3Continuous(
        5,
        "逐卡跟手重排",
        "跟随手指进度 0→100% 逐卡位移与等比缩放，松手按捏合速度自动吸附或回弹",
    ),
    AldefyBreath(
        6,
        "呼吸淡入切换",
        "带防抖死区与 15% 张开灵敏度补偿，围绕双指中点 ±10% 呼吸缩放并柔淡入换列",
    ),
    UiKitTransition(
        7,
        "平滑过渡插值",
        "实时插值两套格子坐标与尺寸并减速停稳",
    ),
    ColorOsGallery(
        8,
        "ColorOS 17 相册原生版",
        "双指平滑滤波与中心锚点整块缩放 + COUIEase 交叉过渡，前快后柔停稳无过冲",
    ),
    ;

    val isContinuous: Boolean
        get() = this == FocalContinuous || this == Dokar3Continuous || this == UiKitTransition

    companion object {
        fun fromCode(
            code: Int,
            default: PinchReflowStyle = ColorOsGallery,
        ): PinchReflowStyle = entries.firstOrNull { it.code == code } ?: default
    }
}

class Settings(@Suppress("UNUSED_PARAMETER") context: PlatformContext = PlatformContext()) {
    private val sp = PlatformPrefs("app")

    private companion object {
        const val SearchHistoryLimit = 10

        /** 续看位置在 SharedPreferences 里的前缀，后面接流的 key（旧版不分账号）。 */
        const val ScrollKeyPrefix = "scroll_"

        /** 按账号区分的续看位置前缀，格式 `scroll_v2_<uid>_<key>`。 */
        const val ScopedScrollKeyPrefix = "scroll_v2_"

        /** 首页停在某个关注分组时 [feedTabKey] 里的标记，见 [FeedTabSelection.key]。 */
        const val GroupKeyMarker = "group_"
    }

    /** Recent queries, newest first. Backed by `search_history` as a JSON array. */
    val searchHistory = mutableStateListOf<String>().also { list ->
        list.addAll(parseSearchHistoryJson(sp.getString("search_history", null)))
    }

    // 0 = follow system, 1 = light, 2 = dark
    var darkMode by mutableIntStateOf(
        if (sp.contains("dark_mode")) sp.getInt("dark_mode", 0)
        else if (sp.contains("dark")) if (sp.getBoolean("dark", false)) 2 else 1 else 0
    )
        private set

    /** 深色模式下是否把页面背景换成纯黑（卡片、胶囊与弹窗保持原色）；默认关闭（C27）。 */
    var pureBlackMode by mutableStateOf(sp.getBoolean("pure_black_mode", false))
        private set

    /** 收藏夹排序维度（默认发布时间，不改变现有默认行为）。 */
    var favoritesSortMode by mutableStateOf(
        FavoritesSortMode.fromKey(sp.getString("favorites_sort_mode", null)),
    )
        private set

    /** 收藏夹排序方向（默认 true：从新到旧）。 */
    var favoritesSortDescending by mutableStateOf(sp.getBoolean("favorites_sort_descending", true))
        private set

    var fontScale by mutableFloatStateOf(sp.getFloat("font_scale", 1f))
        private set

    /** 自定义强调色（ARGB 整型）；`0` 表示使用 COUI 默认蓝。 */
    var accentColor by mutableIntStateOf(sp.getInt("accent_color", 0))
        private set

    /** 「我」页入口及一级设置选项图标配色样式。 */
    var meIconStyle by mutableStateOf(MeIconStyle.fromKey(sp.getString("me_icon_style", null)))
        private set

    var mainTab by mutableIntStateOf(sp.getInt("main_tab", 0))
        private set

    // 0 = 好友圈, 1 = 关注, 2 = 推荐. New installs open on 关注; the v2 key stored 0 = 关注 and
    // 1 = 推荐, so its value shifts up by one when no v3 value exists yet.
    var feedTab by mutableIntStateOf(
        sp.getInt("feed_tab_v3", (sp.getInt("feed_tab_v2", 0) + 1).coerceIn(0, 2))
    )
        private set

    /** 自定义微博页左侧栏浏览内容（默认好友圈，可设为隐藏、内置流或某个关注分组）。 */
    var feedLeftTab by mutableStateOf(loadFeedSelection("feed_left", FeedTabItem.Circle))
        private set

    /** 自定义微博页中间栏浏览内容（默认关注，不可设为隐藏）。 */
    var feedCenterTab by mutableStateOf(loadFeedSelection("feed_center", FeedTabItem.Follow))
        private set

    /** 自定义微博页右侧栏浏览内容（默认推荐，可设为隐藏、内置流或某个关注分组）。 */
    var feedRightTab by mutableStateOf(loadFeedSelection("feed_right", FeedTabItem.Recommend))
        private set

    /** C11: 首页中间栏下拉列表保留的内置分类顺序与可见集合（默认全部显示）。 */
    var centerMenuItems by mutableStateOf(parseCenterMenuItems(sp.getString("center_menu_items", null)))
        private set

    /** C11: 首页中间栏下拉列表中隐藏的自建关注分组 gid 集合（绑定账号）。 */
    var hiddenCenterGroupIds by mutableStateOf(parseStringSet(sp.getString("hidden_center_group_ids", null)))
        private set

    /** 记录当前停留的微博页栏标识（例如 "left_circle", "follow", "right_recommend"）。 */
    var feedTabKey by mutableStateOf(sp.getString("feed_tab_key", "follow").orEmpty())
        private set

    /**
     * 「本地关注」固定用这个账号的 cookie 取数；空串表示跟随当前登录账号。
     * 标记表本身与账号无关，这条只决定拿谁的身份去拉那批人的内容。
     */
    var localFollowUid by mutableStateOf(sp.getString("local_follow_uid", "").orEmpty())
        private set

    /** 用户在登录页选了「不登录，纯本地浏览」；有登录账号时以账号为准，这条不起作用。 */
    var localMode by mutableStateOf(sp.getBoolean("local_mode", false))
        private set

    /**
     * 附近看哪座城：默认跟着设备定位走；[nearbyCustom] 打开后固定看 [nearbyPlaceName]，
     * 坐标存在下面两项里。微博的同城流只认坐标，选城市也就是换一组坐标。
     */
    var nearbyCustom by mutableStateOf(sp.getBoolean("nearby_custom", false))
        private set

    var nearbyPlaceName by mutableStateOf(sp.getString("nearby_place_name", "").orEmpty())
        private set

    var nearbyPlaceLat by mutableFloatStateOf(sp.getFloat("nearby_place_lat", 0f))
        private set

    var nearbyPlaceLon by mutableFloatStateOf(sp.getFloat("nearby_place_lon", 0f))
        private set

    /** 启动时自动查更新，默认开。 */
    var autoCheckUpdate by mutableStateOf(sp.getBoolean("auto_check_update", true))
        private set

    /** 接收预发布版本；关闭后更新检查只认正式版。默认开，和以前的更新行为一致。 */
    var acceptPrerelease by mutableStateOf(sp.getBoolean("accept_prerelease", true))
        private set

    /** 应用内更新：开启后在应用内直接拉取 release 中的 APK 并发起安装请求。 */
    var inAppUpdate by mutableStateOf(sp.getBoolean("in_app_update", false))
        private set

    /**
     * 预测性返回手势：返回时页面跟着手指往回收。关掉之后退回普通返回——按一下才走，
     * 没有跟手的预览动画。默认开。
     */
    var predictiveBack by mutableStateOf(sp.getBoolean("predictive_back", true))
        private set

    /**
     * 动态卡片返回跟手轨迹：卡片详情预测性返回时跟随手指偏移，并顺着甩出方向回缩。默认关。
     */
    var predictiveBackCardFling by mutableStateOf(sp.getBoolean("predictive_back_card_fling", false))
        private set

    /**
     * 图片返回跟手轨迹：看图页预测性返回时跟随手指偏移，并顺着甩出方向缩回原图。默认关。
     */
    var predictiveBackImageFling by mutableStateOf(sp.getBoolean("predictive_back_image_fling", false))
        private set

    /**
     * 返回背景模糊：预测性返回时保持最上层卡片清晰，将背景层高斯模糊并随返回过程逐渐变清晰。默认开。
     */
    var predictiveBackBlur by mutableStateOf(sp.getBoolean("predictive_back_blur", true))
        private set

    /**
     * 返回背景阴影：返回与页面切换过渡时，底层页面叠加由暗渐亮的阴影遮罩。默认开。
     */
    var predictiveBackScrim by mutableStateOf(sp.getBoolean("predictive_back_scrim", true))
        private set

    var predictiveBackBackdropStyle by mutableStateOf(
        PredictiveBackBackdropStyle.fromKey(sp.getString("predictive_back_backdrop_style", null)),
    )
        private set

    /**
     * 模糊效果：顶栏的渐变玻璃和页面里的玻璃面都要每帧采样背后的内容。
     * 关掉之后改为纯色，页面也不再录制 backdrop。默认开，和以前的外观一致。
     */
    var blurEffects by mutableStateOf(sp.getBoolean("blur_effects", true))
        private set

    /** 微博首页全屏自定义背景壁纸开关与调参。 */
    var feedWallpaperEnabled by mutableStateOf(sp.getBoolean("feed_wallpaper_enabled", false))
        private set

    var feedWallpaperVersion by mutableIntStateOf(sp.getInt("feed_wallpaper_version", 0))
        private set

    var feedWallpaperScrimAlpha by mutableFloatStateOf(
        FeedWallpaperStore.clampScrimAlpha(
            sp.getFloat("feed_wallpaper_scrim_alpha", FeedWallpaperStore.DefaultScrimAlpha),
        ),
    )
        private set

    var feedWallpaperBlurDp by mutableFloatStateOf(
        FeedWallpaperStore.clampBlurDp(
            sp.getFloat("feed_wallpaper_blur_dp", FeedWallpaperStore.DefaultBlurDp),
        ),
    )
        private set

    var feedWallpaperCardAlpha by mutableFloatStateOf(
        FeedWallpaperStore.clampCardAlpha(
            sp.getFloat("feed_wallpaper_card_alpha", FeedWallpaperStore.DefaultCardAlpha),
        ),
    )
        private set

    /**
     * 滑动自动隐藏浮动栏：开启后向下浏览时自动收起顶部分段栏、悬浮底栏与详情页底部工具栏，
     * 向上滑动或回到顶部时恢复。默认关。
     */
    var autoHideFloatingBars by mutableStateOf(sp.getBoolean("auto_hide_floating_bars", false))
        private set

    /**
     * 底栏「微博」点击行为：默认双击回顶并刷新；也可选单击回顶/返回原位（双击刷新），
     * 或单击直接回顶并刷新。兼容旧版 `feed_tab_tap_to_top_and_return` 布尔键。
     */
    var feedTabTapAction by mutableStateOf(
        sp.getString("feed_tab_tap_action", null)?.let(FeedTabTapAction::fromKey)
            ?: if (sp.getBoolean("feed_tab_tap_to_top_and_return", false)) {
                FeedTabTapAction.SingleTapTopReturn
            } else {
                FeedTabTapAction.DoubleTapRefresh
            },
    )
        private set

    val feedTabTapToTopAndReturn: Boolean
        get() = feedTabTapAction == FeedTabTapAction.SingleTapTopReturn

    /**
     * 宽屏布局：关掉之后锁定竖屏，也不再进入宽屏双栏或瀑布流排版。默认开。
     */
    var allowLandscape by mutableStateOf(sp.getBoolean("allow_landscape", true))
        private set

    /**
     * 折叠屏模式：开启后外屏（竖屏窄屏）禁用横屏旋转，展开大屏后自动恢复宽屏显示。默认关。
     */
    var foldableMode by mutableStateOf(sp.getBoolean("foldable_mode", false))
        private set

    /** 横屏微博页排版模式：瀑布流（主页多列 + 详情左文右评）或双栏（左微博列表 + 右详情）。 */
    var landscapeLayoutMode by mutableStateOf(
        LandscapeLayoutMode.fromKey(sp.getString("landscape_layout_mode", null)),
    )
        private set

    /** 横屏瀑布流模式下主页显示的列数（1~4 列），默认 2 列。 */
    var landscapeFeedColumns by mutableIntStateOf(
        sp.getInt("landscape_feed_columns", DefaultLandscapeFeedColumns)
            .coerceIn(MinLandscapeFeedColumns, MaxLandscapeFeedColumns),
    )
        private set

    /** 宽屏双栏模式下底部导航栏始终全窗居中（聊天与正文页自动退回左栏避让）。默认关（C27）。 */
    var wideBottomBarAlwaysCentered by mutableStateOf(sp.getBoolean("wide_bottom_bar_always_centered", false))
        private set

    /** 瀑布流模式下「消息」与「我」页也使用单栏全宽显示（关闭时保持双栏）。默认关（C27）。 */
    var waterfallSinglePaneOtherTabs by mutableStateOf(sp.getBoolean("waterfall_single_pane_other_tabs", false))
        private set

    /** 宽屏瀑布流下是否启用双指捏合切换列数。默认关（C27）。 */
    var pinchZoomEnabled by mutableStateOf(sp.getBoolean("pinch_zoom_enabled", false))
        private set

    /** 双指捏合切换列数时是否保留卡片重排位移动画；关闭则仅保留整体缩放与淡入切换。 */
    var pinchCardReflowEnabled by mutableStateOf(sp.getBoolean("pinch_card_reflow_enabled", true))
        private set

    /** 宽屏双指缩放换列的步进模式（单次切换 / 连续切换）。 */
    var pinchStepMode by mutableStateOf(
        PinchStepMode.fromCode(sp.getInt("pinch_step_mode", PinchStepMode.OneByOne.code)),
    )
        private set

    /** 宽屏双指缩放换列的灵敏度百分比（20~150，默认 65）。 */
    var pinchZoomSensitivity by mutableIntStateOf(
        sp.getInt("pinch_zoom_sensitivity", DefaultPinchZoomSensitivity)
            .coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity),
    )
        private set

    /** 宽屏双指缩放换列的动效风格（默认 ColorOS 17 相册原生版）。 */
    var pinchReflowStyle by mutableStateOf(
        PinchReflowStyle.fromCode(sp.getInt("pinch_reflow_style", PinchReflowStyle.ColorOsGallery.code)),
    )
        private set

    /** 点赞前确认：点爱心之后先弹窗问一句，避免手滑。默认关，和以前一样点一下就赞；取消赞不拦。 */
    var confirmLike by mutableStateOf(sp.getBoolean("confirm_like", false))
        private set

    /** 自动弹出关注分组编辑菜单：关注博主后自动弹出分组编辑框以便勾选分组。默认关。 */
    var autoPromptFollowGroup by mutableStateOf(sp.getBoolean("auto_prompt_follow_group", false))
        private set

    /** 按时间查看评论时是否将楼中楼回复合并折叠在主评论下方（与官方版一致）。默认开。 */
    var mergeTimeCommentReplies by mutableStateOf(sp.getBoolean("merge_time_comment_replies", true))
        private set

    /** 点击微博列表与详情页评论按钮时是否直接唤起评论输入框并弹出键盘。默认关（C27）。 */
    var commentButtonOpensComposer by mutableStateOf(sp.getBoolean("comment_button_opens_composer", false))
        private set

    /** 使用内置浏览器打开外部网页：开启后在应用内 WebView 打开，关闭后直接跳转系统浏览器。默认开。 */
    var inAppBrowser by mutableStateOf(sp.getBoolean("in_app_browser", true))
        private set

    /** 底栏「消息」页是否直接显示通知页（开启后私信作为其中一个标签纳入通知页）。默认关（显示私信）。 */
    var messagesShowNotifications by mutableStateOf(sp.getBoolean("messages_show_notifications", false))
        private set

    /** 消息聚合页：开启后按赞、评论、通知和展开私信聚合在同一页（类 Share / 微博），默认关。 */
    var messagesAggregatePage by mutableStateOf(sp.getBoolean("messages_aggregate_page", false))
        private set

    /** 切换到消息页时自动刷新未读与列表，默认关。 */
    var autoRefreshOnMessagesSwitch by mutableStateOf(sp.getBoolean("auto_refresh_on_messages_switch", false))
        private set

    /** 前台停留期间定时同步未读消息数（评论 / @ / 赞 / 私信），默认开。 */
    var foregroundUnreadPolling by mutableStateOf(sp.getBoolean("foreground_unread_polling", true))
        private set

    /** 前台轮询未读间隔（秒），默认 30 秒。 */
    var unreadForegroundIntervalSec by mutableIntStateOf(
        ForegroundUnreadInterval.fromSeconds(sp.getInt("unread_foreground_interval_sec", 30)).seconds,
    )
        private set

    /** 聊天页未读分割线与右上角定位提示胶囊共用的最小未读条数阈值，默认 1 条（保持既有默认行为）。 */
    var chatUnreadPromptThreshold by mutableIntStateOf(
        clampChatUnreadPromptThreshold(
            sp.getInt("chat_unread_prompt_threshold", DefaultChatUnreadPromptThreshold),
        ),
    )
        private set

    /** 后台消息通知提醒（通过系统 WorkManager 定期检查增量并弹出本地通知），默认关，开启时按需申请通知权限。 */
    var backgroundNotifications by mutableStateOf(sp.getBoolean("background_notifications", false))
        private set

    /** 启用后台消息提醒后，解锁亮屏时顺手检查一次未读（带防抖，比死循环更省电），默认开。 */
    var notifyOnScreenOn by mutableStateOf(sp.getBoolean("notify_on_screen_on", true))
        private set

    /** 通过静默前台服务保持后台存活并每分钟拉取未读（对抗 ColorOS 等国产系统墓碑冻结），默认关。 */
    var backgroundKeepAlive by mutableStateOf(sp.getBoolean("background_keep_alive", false))
        private set

    /** 后台通知分项开关：收到评论 / @我的 / 收到的赞 / 私信。 */
    var notifyComment by mutableStateOf(sp.getBoolean("notify_comment", true))
        private set

    var notifyMention by mutableStateOf(sp.getBoolean("notify_mention", true))
        private set

    var notifyLike by mutableStateOf(sp.getBoolean("notify_like", true))
        private set

    var notifyDm by mutableStateOf(sp.getBoolean("notify_dm", true))
        private set

    /** 特别关注新微博后台轮询提醒档位（关闭 / 省电 / 高频），默认关闭。 */
    var specialFollowNotifyMode by mutableStateOf(
        SpecialFollowNotifyMode.fromKey(sp.getString("special_follow_notify_mode", null)),
    )
        private set

    /** 切回应用时识别剪贴板里的微博链接并提示打开，默认开。 */
    var clipboardLinkDetect by mutableStateOf(sp.getBoolean("clipboard_link_detect", true))
        private set

    /** 长按悬浮底栏的「我」是否显示快捷切换账号菜单。默认开。 */
    var quickSwitchAccount by mutableStateOf(sp.getBoolean("quick_switch_account", true))
        private set

    /** 悬浮底栏的「我」是否显示当前账号头像（代替默认图标）。默认开。 */
    var profileTabAvatar by mutableStateOf(sp.getBoolean("profile_tab_avatar", true))
        private set

    /** 「我」页面是否直接展示自己的全部微博；关闭时改造成个人互动中心与设置一级页面。 */
    var profileShowStatuses by mutableStateOf(sp.getBoolean("profile_show_statuses", false))
        private set

    var profileHeaderStyle by mutableStateOf(
        ProfileHeaderStyle.fromKey(sp.getString("profile_header_style", null)),
    )
        private set

    var selfProfileHeaderStyle by mutableStateOf(
        ProfileHeaderStyle.fromKey(
            sp.getString("self_profile_header_style", null) ?: sp.getString("profile_header_style", null),
        ),
    )
        private set

    var showSelfEditProfileButton by mutableStateOf(sp.getBoolean("show_self_edit_profile_button", true))
        private set

    /** 个人主页及博主主页有多张封面时自动轮播切换；关闭后仅支持手动滑动。默认关。 */
    var profileCoverCarousel by mutableStateOf(sp.getBoolean("profile_cover_carousel", false))
        private set

    /** C27: 将个人主页顶栏的独立「搜索」按钮收进右上角「更多」菜单，默认关闭。 */
    var profileFoldSearchToMore by mutableStateOf(sp.getBoolean("profile_fold_search_to_more", false))
        private set

    /** C27: 将个人主页顶栏的独立「筛选」按钮收进右上角「更多」菜单，默认关闭。 */
    var profileFoldFilterToMore by mutableStateOf(sp.getBoolean("profile_fold_filter_to_more", false))
        private set

    /** C27: 个人主页向上滑动吸顶时在顶栏显示与按钮等高的玻璃头像胶囊，默认关闭（默认显示纯昵称跑马灯）。 */
    var profileTopBarAvatarCapsule by mutableStateOf(sp.getBoolean("profile_top_bar_avatar_capsule", false))
        private set

    var labUnlocked by mutableStateOf(sp.getBoolean("lab_unlocked", false))
        private set

    /**
     * 首页信息流的微博是否保留最外层卡片外框。关掉后卡片背景与圆角去掉，正文横向撑到与顶栏
     * 按钮对齐；卡片内部的区块（转发块、投票卡、媒体、楼中楼）仍保留各自的外框。默认保留。
     */
    var feedCardFrame by mutableStateOf(sp.getBoolean("feed_card_frame", true))
        private set

    /** 详情页主贴与热门评论是否保留最外层卡片外框。默认保留，与首页分开设置。 */
    var detailCardFrame by mutableStateOf(sp.getBoolean("detail_card_frame", true))
        private set

    /**
     * 信息流长文折叠：按官方规则在 140 字（280 个半角宽度）处截断，点「展开全文」再看完整内容。
     * 详情页始终显示全文。默认开。
     */
    var foldLongText by mutableStateOf(sp.getBoolean("fold_long_text", true))
        private set

    /** 转发时隐藏编辑框中自动预填的转发预览，但发布时仍保留必要的 `//@` 转发链。默认关。 */
    var hideRepostPreview by mutableStateOf(sp.getBoolean("hide_repost_preview", false))
        private set

    /** 长按信息流微博卡片默认弹出更多菜单；关闭后长按卡片直接复制本条微博链接。默认开启。 */
    var statusLongPressMoreMenu by mutableStateOf(sp.getBoolean("status_long_press_more_menu", true))
        private set

    /** 长按正文中的话题、@用户或普通链接时复制链接地址。默认开启。 */
    var linkLongPressCopy by mutableStateOf(sp.getBoolean("link_long_press_copy", true))
        private set

    /** 微博长按与右上角三点菜单中隐藏的操作项集合（默认全部显示；「自定义」入口始终保留）。 */
    var hiddenStatusMoreMenuItems by mutableStateOf(
        parseHiddenStatusMoreMenuItems(sp.getString("hidden_status_more_menu_items", null)),
    )
        private set

    /** C31: 微博长按与右上角三点菜单的操作项排列顺序。 */
    var statusMoreMenuOrder by mutableStateOf(
        parseStatusMoreMenuOrder(sp.getString("status_more_menu_order", null)),
    )
        private set

    /** C31: 个人主页右上角三点菜单中隐藏的操作项集合（默认全部显示；底部「自定义」入口始终保留）。 */
    var hiddenProfileMoreMenuItems by mutableStateOf(
        parseHiddenProfileMoreMenuItems(sp.getString("hidden_profile_more_menu_items", null)),
    )
        private set

    /** C31: 个人主页右上角三点菜单的操作项排列顺序。 */
    var profileMoreMenuOrder by mutableStateOf(
        parseProfileMoreMenuOrder(sp.getString("profile_more_menu_order", null)),
    )
        private set

    /** 昵称旁是否显示 VIP / SVIP / VVIP 等级标识。默认开启。 */
    var showVipLevel by mutableStateOf(sp.getBoolean("show_vip_level", true))
        private set

    /** 评论区昵称旁是否显示铁粉 / 金粉 / 钻粉等粉丝等级标识。默认开启。 */
    var showFanLevel by mutableStateOf(sp.getBoolean("show_fan_level", true))
        private set

    /** 认证用户头像右下角是否显示金 V / 蓝 V 角标。默认开启。 */
    var showVerifiedBadge by mutableStateOf(sp.getBoolean("show_verified_badge", true))
        private set

    /** 个人主页与群成员列表是否显示男女标识。默认开启。 */
    var showGenderBadge by mutableStateOf(sp.getBoolean("show_gender_badge", true))
        private set

    /** 倒序浏览：刷新先回顶，再将新微博补在原顶部上方，补齐后停在原顶部不回顶并支持断点补拉。默认关。 */
    var reverseBrowse by mutableStateOf(sp.getBoolean("reverse_browse", false))
        private set

    /** 过滤看过的推荐微博（实验性）：本地记录已阅推荐微博 ID 并在后续刷新翻页时跳过。默认关。 */
    var filterSeenRecommend by mutableStateOf(sp.getBoolean("filter_seen_recommend", false))
        private set

    /** 显示关注流热推与置顶推送：关闭时隐藏已关注博主逆序插队的旧热推与超话置顶推送，开启后按服务端原序显示。默认关（C27 / C35）。 */
    var showFollowFeedPromotedTop by mutableStateOf(sp.getBoolean("show_follow_feed_promoted_top", false))
        private set

    /** 发微博支持选择超话：开启后发微博工具栏显示超话入口，超话页顶栏显示发微博按钮。默认关（C27）。 */
    var publishSuperTopicEnabled by mutableStateOf(sp.getBoolean("publish_super_topic_enabled", false))
        private set

    /** C36: 自定义发帖设备模式（默认跟随当前设备，C27）。 */
    var publishDeviceMode by mutableStateOf(
        PublishDeviceMode.fromKey(sp.getString("publish_device_mode", PublishDeviceMode.Default.key)),
    )
        private set

    /** C36: 自定义发帖设备所选内置机型 key。 */
    var publishDevicePresetKey by mutableStateOf(
        findPublishDevicePreset(sp.getString("publish_device_preset_key", DefaultPublishDevicePresetKey)).key,
    )
        private set

    /** C36: 自定义发帖设备输入的机型或标准微博 UA 格式。 */
    var publishDeviceCustomValue by mutableStateOf(
        sanitizePublishDeviceInput(sp.getString("publish_device_custom_value", "").orEmpty()),
    )
        private set

    val publishDeviceConfig: PublishDeviceConfig
        get() = PublishDeviceConfig(
            mode = publishDeviceMode,
            presetKey = publishDevicePresetKey,
            customValue = publishDeviceCustomValue,
        )

    /** 推荐已看记录保留天数，默认 7 天（可选 3 / 7 / 14 / 30 天）。 */
    var recommendSeenRetentionDays by mutableIntStateOf(
        RecommendSeenRetention.fromDays(
            sp.getInt("recommend_seen_retention_days", RecommendSeenRetention.Days7.days)
        ).days
    )
        private set

    /** 收纳关注分组：开启后首页中间栏菜单将关注分组收进二级菜单，关闭后直接平铺展开在一级菜单中。默认开。 */
    var collapseFollowGroups by mutableStateOf(sp.getBoolean("collapse_follow_groups", true))
        private set

    /** 启动时自动刷新：重启应用恢复快照后自动刷新当前首页（或起始消息页）内容。默认关。 */
    var autoRefreshOnLaunch by mutableStateOf(sp.getBoolean("auto_refresh_on_launch", false))
        private set

    /** 刷新微博信息流且有新增时，在顶栏下方弹出新增条数胶囊浮条。默认关（C27）。 */
    var showFeedRefreshCountBanner by mutableStateOf(sp.getBoolean("show_feed_refresh_count_banner", false))
        private set

    /** 切换分组自动刷新：开启后从首页中间栏菜单切换分组或分类时自动刷新最新内容；关闭时仅在当前没有内容时加载。默认关。 */
    var autoRefreshOnGroupSwitch by mutableStateOf(sp.getBoolean("auto_refresh_on_group_switch", false))
        private set

    /** 显示微博中间栏箭头：开启后在微博中间栏名称旁显示筛选箭头。默认开。 */
    var showFeedCenterArrow by mutableStateOf(sp.getBoolean("show_feed_center_arrow", true))
        private set

    /** 主页顶栏样式：双行（默认）、极简（迷你）或极简（标准）。 */
    var feedTopBarStyle by mutableStateOf(
        FeedTopBarStyle.fromKey(
            key = sp.getString("feed_top_bar_style", null),
            legacyMinimal = sp.getBoolean("minimal_top_bar", false),
        ),
    )
        private set

    val minimalTopBar: Boolean
        get() = feedTopBarStyle != FeedTopBarStyle.Default

    val minimalTopBarTiny: Boolean
        get() = feedTopBarStyle == FeedTopBarStyle.MinimalTiny

    /** 主页顶栏显示登录头像：开启后主页顶栏左上角显示当前登录账号头像，关闭后显示「Cobo」。默认关。 */
    var feedTopBarAvatar by mutableStateOf(sp.getBoolean("feed_top_bar_avatar", false))
        private set

    /** 首页搜索面板的展开方式：上下扩展、淡入淡出、从搜索按钮展开。默认淡入淡出。 */
    var searchPanelAnimation by mutableStateOf(
        SearchPanelAnimation.fromKey(sp.getString("search_panel_animation", null))
    )
        private set

    /** 页面切换、卡片展开/返回与看图动画速度，默认标准档。 */
    var animationSpeed by mutableStateOf(
        AnimationSpeed.fromKey(sp.getString("animation_speed", null))
    )
        private set

    /** 底栏左下角融合球按钮的功能，默认回到顶部刷新。 */
    var bottomLeftAction by mutableStateOf(
        BottomLeftAction.fromKey(sp.getString("bottom_left_action", null))
    )
        private set

    var bottomBarOrder by mutableStateOf(
        BottomBarItem.parse(sp.getString("bottom_bar_order", null))
    )
        private set

    /** 始终显示右下角融合球：开启后通知页和「我」页也保留右下角「发微博」融合球，默认关。 */
    var alwaysShowBottomEndBall by mutableStateOf(sp.getBoolean("always_show_bottom_end_ball", false))
        private set

    /** 「我」页左下角快捷搜索融合球：开启后在「我」页显示左下角融合球用于快捷搜索设置项，默认关。 */
    var profileBottomLeftSearch by mutableStateOf(sp.getBoolean("profile_bottom_left_search", false))
        private set

    /** 首页左下角融合球：关闭后在首页隐藏左下角快捷操作圆钮，默认开。 */
    var showHomeBottomLeftBall by mutableStateOf(sp.getBoolean("show_home_bottom_left_ball", true))
        private set

    /** 消息页左下角融合球：关闭后在消息页隐藏左下角更多菜单圆钮，默认开（按维护者在 Issue #127 的确认保留默认开启）。 */
    var showMessagesBottomLeftBall by mutableStateOf(sp.getBoolean("show_messages_bottom_left_ball", true))
        private set

    var anywhereEnabled by mutableStateOf(sp.getBoolean("anywhere_enabled", false))
        private set

    var anywhereRules by mutableStateOf(parseAnywhereRules(sp.getString("anywhere_rules", null)))
        private set

    /** 看图页默认加载画质：默认（适配屏幕尺寸） / 原图。 */
    var imageBrowseQuality by mutableStateOf(
        ImageBrowseQuality.fromKey(sp.getString("image_browse_quality", null))
    )
        private set

    /** 实况图滑动自动播放：开启后进入或滑动到实况图时自动播放一次，结束后仅支持长按重播。默认开。 */
    var livePhotoAutoPlay by mutableStateOf(sp.getBoolean("live_photo_auto_play", true))
        private set

    /** 实况图声音播放：开启后播放实况图附带的视频声音，关闭时静音播放。默认开。 */
    var livePhotoSound by mutableStateOf(sp.getBoolean("live_photo_sound", true))
        private set

    /** GIF 动图自动播放：开启后在微博正文与评论区自动播放 GIF，关闭时仅显示静态缩略图以减少卡顿。默认开。 */
    var gifAutoPlay by mutableStateOf(sp.getBoolean("gif_auto_play", true))
        private set

    /** Wi-Fi 下信息流短视频静音自动播放：仅在 Wi-Fi 环境静音预览屏幕中的非直播短视频，默认关。 */
    var feedVideoAutoPlay by mutableStateOf(sp.getBoolean("feed_video_auto_play", false))
        private set

    /** C27: 信息流正在预览的视频点进全屏时是否无缝接力续播，默认关。 */
    var feedVideoSeamlessHandoff by mutableStateOf(sp.getBoolean("feed_video_seamless_handoff", false))
        private set

    /** C27: 信息流视频预览前是否按「视频默认清晰度」拉取并匹配画质，默认关。 */
    var feedVideoApplyDefaultQuality by mutableStateOf(sp.getBoolean("feed_video_apply_default_quality", false))
        private set

    /**
     * 视频播放时返回自动悬浮：开启后播放视频时按返回自动转入应用内悬浮小窗，
     * 切至后台自动进入系统画中画；关闭时按返回直接退出播放。默认关。
     */
    var videoAutoFloatOnBack by mutableStateOf(sp.getBoolean("video_auto_float_on_back", false))
        private set

    /** 个人主页相册与视频页签是否按月份分组展示，默认关。 */
    var profileMediaGroupByTime by mutableStateOf(sp.getBoolean("profile_media_group_by_time", false))
        private set

    /** C23: 个人主页相册与视频页签是否开启微博维度的瀑布流聚合展示，默认关。 */
    var profileMediaWaterfallAggregate by mutableStateOf(sp.getBoolean("profile_media_waterfall_aggregate", false))
        private set

    /** 视频默认清晰度：自动（按网络调节） / 原画 / 高清 / 标清，默认自动。 */
    var videoDefaultQuality by mutableStateOf(
        VideoDefaultQuality.fromKey(sp.getString("video_default_quality", null)),
    )
        private set

    /**
     * 视频播放完毕后的行为：什么都不做 / 退出播放 / 循环播放。
     * 兼容旧版 `video_auto_close_on_complete` 布尔键（true -> 退出播放，false -> 什么都不做）。
     */
    var videoCompleteAction by mutableStateOf(
        sp.getString("video_complete_action", null)?.let(VideoCompleteAction::fromKey)
            ?: if (sp.getBoolean("video_auto_close_on_complete", true)) {
                VideoCompleteAction.Exit
            } else {
                VideoCompleteAction.None
            },
    )
        private set

    /** 兼容旧调用方：当前播完动作是否为「退出播放」。 */
    val videoAutoCloseOnComplete: Boolean
        get() = videoCompleteAction == VideoCompleteAction.Exit

    /** 视频中区上下滑手势：开启后播放视频时在屏幕中间区域上滑可呼出应用内小窗与系统画中画，下滑可关闭视频；关闭后恢复左半调亮度、右半调音量。默认开。 */
    var videoCenterSwipeActions by mutableStateOf(sp.getBoolean("video_center_swipe_actions", true))
        private set

    /** 关闭视频播放页双击左右区域快进/快退手势，开启后双击任意区域均切换播放/暂停。默认关（C27）。 */
    var videoDisableDoubleTapSeek by mutableStateOf(sp.getBoolean("video_disable_double_tap_seek", false))
        private set

    /** 隐藏视频播放页控制栏里的 -5s / +5s 按钮，减少误触。默认关（C27）。 */
    var videoHideSeekButtons by mutableStateOf(sp.getBoolean("video_hide_seek_buttons", false))
        private set

    /** 禁用视频播放页随重力感应自动旋转横竖屏，仍允许点击按钮手动切换全屏。默认关（C27）。 */
    var videoDisableAutoRotate by mutableStateOf(sp.getBoolean("video_disable_auto_rotate", false))
        private set

    /** 横屏切换时带着控件一起旋转：开启后旋转切换横屏时控件随画面一同旋转并保留显示；关闭则在切入横屏时收起控件，切回竖屏后再显示。默认关。 */
    var videoRotateControlsOnLandscape by mutableStateOf(sp.getBoolean("video_rotate_controls_on_landscape", false))
        private set

    /** 滑动调节亮度与音量震动：开启后在全屏播放页上下滑动调节亮度或音量时提供触觉反馈。默认开。 */
    var videoGestureHaptic by mutableStateOf(sp.getBoolean("video_gesture_haptic", true))
        private set

    /** 视频播放页顶栏右侧按钮与顺序（空列表表示全部隐藏）。 */
    var videoTopBarButtons by mutableStateOf(VideoTopBarButton.parse(sp.getString("video_top_bar_buttons", null)))
        private set

    /** 看图页顶栏右侧按钮与顺序（空列表表示全部隐藏）。 */
    var imageTopBarButtons by mutableStateOf(ImageTopBarButton.parse(sp.getString("image_top_bar_buttons", null)))
        private set

    /** 看图页顶部居中页码胶囊（仅多图时显示，单图不显示 1/1）。 */
    var imageTopBarShowCounter by mutableStateOf(sp.getBoolean("image_top_bar_show_counter", true))
        private set

    /** 打开图片或视频时默认隐藏顶栏，轻点屏幕显示。默认关（C27）。 */
    var mediaTopBarHideByDefault by mutableStateOf(sp.getBoolean("media_top_bar_hide_by_default", false))
        private set

    /** 无图浏览模式：开启后信息流不加载图片与视频封面，仅在卡片底部提示媒体数量，进入详情后正常加载。默认关。 */
    var noImageMode by mutableStateOf(sp.getBoolean("no_image_mode", false))
        private set

    /** 转发图片显示压缩：开启后转发微博时自身附带的配图按九宫格单格缩略图尺寸缩小显示（不影响被转发原博配图）。默认关。 */
    var retweetImageCompact by mutableStateOf(sp.getBoolean("retweet_image_compact", false))
        private set

    /** 单图裁剪为正方形：开启后单张配图按四宫格（两列）单格大小裁剪为正方形显示。默认关。 */
    var singleImageSquareCrop by mutableStateOf(sp.getBoolean("single_image_square_crop", false))
        private set

    /** 超过 9 张图片的微博在卡片网格中的显示方式：折叠成 9 张 / 覆盖蒙版显示剩余数量 / 全部展开。 */
    var overNineImageDisplayMode by mutableStateOf(
        OverNineImageDisplayMode.fromKey(sp.getString("over_nine_image_display_mode", null)),
    )
        private set

    /**
     * 搜索面板与热搜页里用户保存的热搜榜及排序（可混合标准 `106003` 榜与单个 `232992` 垂类榜）。
     *
     * 没存过键时是默认 5 个标准榜；存成空串表示一个都不选，此时整个热搜区块都不显示。
     */
    private var savedHotBoardTabs by mutableStateOf(parseHotBoardTabs(sp.getString("hot_boards", null)))

    /** 是否开启「添加垂类榜」开关：关闭时热搜标签栏与设置列表隐藏垂类分榜。按 C27 默认关闭。 */
    var addVerticalHotBoards by mutableStateOf(sp.getBoolean("add_vertical_hot_boards", false))
        private set

    /** 当前生效的热搜标签栏榜单（按用户自定义顺序）；「添加垂类榜」关闭时自动过滤掉垂类分榜。 */
    val hotBoardTabs: List<HotBoardTab>
        get() = if (addVerticalHotBoards) savedHotBoardTabs else savedHotBoardTabs.filterNot { it.isVertical }

    /** 进入搜索/热搜页时是否自动聚焦输入框并弹出键盘。默认开启。 */
    var searchAutoFocus by mutableStateOf(sp.getBoolean("search_auto_focus", true))
        private set

    /** 是否启用搜索历史记录与展示；用户明确要求默认开启。 */
    var searchHistoryEnabled by mutableStateOf(sp.getBoolean("search_history_enabled", true))
        private set

    /** 搜索历史超过两行时是否默认收纳并显示展开箭头。默认关闭，保留全量平铺。 */
    var foldSearchHistory by mutableStateOf(sp.getBoolean("fold_search_history", false))
        private set

    /** 热搜条目右侧是否显示「多少万次」等热度信息。默认开启。 */
    var showHotDetail by mutableStateOf(sp.getBoolean("show_hot_detail", true))
        private set

    /** 热搜条目最右侧是否显示「新 / 热 / 爆」等状态徽标。默认开启。 */
    var showHotBadge by mutableStateOf(sp.getBoolean("show_hot_badge", true))
        private set

    /** 上次检查更新的时间戳。 */
    var updateCheckedAt by mutableLongStateOf(sp.getLong("update_checked_at", 0L))
        private set

    /** 点过「跳过此版本」的版本号：自动检查时不再拿它打扰。 */
    var skippedUpdate by mutableStateOf(sp.getString("skipped_update", "").orEmpty())
        private set

    fun applyNoImageMode(value: Boolean) {
        noImageMode = value
        sp.edit().putBoolean("no_image_mode", value).apply()
    }

    fun applyRetweetImageCompact(value: Boolean) {
        retweetImageCompact = value
        sp.edit().putBoolean("retweet_image_compact", value).apply()
    }

    fun applySingleImageSquareCrop(value: Boolean) {
        singleImageSquareCrop = value
        sp.edit().putBoolean("single_image_square_crop", value).apply()
    }

    fun applyOverNineImageDisplayMode(value: OverNineImageDisplayMode) {
        overNineImageDisplayMode = value
        sp.edit().putString("over_nine_image_display_mode", value.key).apply()
    }

    fun applyMainTab(value: Int) {
        mainTab = value
        sp.edit().putInt("main_tab", value).apply()
    }

    /** Records a submitted query when [searchHistoryEnabled] is on, newest first, keeping at most [SearchHistoryLimit] entries. */
    fun pushSearchHistory(keyword: String) {
        if (!pushSearchHistoryItem(searchHistory, keyword, SearchHistoryLimit, enabled = searchHistoryEnabled)) return
        saveSearchHistory()
    }

    /** Removes a single entry from [searchHistory] and persists the change. */
    fun removeSearchHistory(keyword: String) {
        if (!removeSearchHistoryItem(searchHistory, keyword)) return
        saveSearchHistory()
    }

    fun clearSearchHistory() {
        searchHistory.clear()
        saveSearchHistory()
    }

    internal fun replaceSearchHistory(items: List<String>) {
        searchHistory.clear()
        searchHistory.addAll(items.take(SearchHistoryLimit))
        saveSearchHistory()
    }

    private fun saveSearchHistory() {
        sp.edit().putString("search_history", encodeSearchHistoryJson(searchHistory)).apply()
    }

    fun applyFeedTab(value: Int) {
        feedTab = value.coerceIn(0, 2)
        sp.edit().putInt("feed_tab_v3", feedTab).apply()
    }

    fun applyFeedLeftTab(selection: FeedTabSelection) {
        feedLeftTab = selection
        saveFeedSelection("feed_left", selection)
    }

    fun applyFeedCenterTab(selection: FeedTabSelection) {
        if (selection.item == FeedTabItem.None || selection.item == FeedTabItem.Messages) return
        feedCenterTab = selection
        saveFeedSelection("feed_center", selection)
    }

    fun applyFeedRightTab(selection: FeedTabSelection) {
        feedRightTab = selection
        saveFeedSelection("feed_right", selection)
    }

    fun applyCenterMenuItems(items: List<FeedTabItem>) {
        val normalized = FeedTabItem.normalizeCenterMenuItems(items)
        centerMenuItems = normalized
        sp.edit().putString("center_menu_items", normalized.joinToString(",") { it.key }).apply()
        if (!feedCenterTab.isGroup && feedCenterTab.item !in normalized) {
            applyFeedCenterTab(FeedTabSelection(normalized.first()))
        }
    }

    fun applyHiddenCenterGroupIds(ids: Set<String>) {
        val normalized = ids.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        hiddenCenterGroupIds = normalized
        sp.edit().putString("hidden_center_group_ids", normalized.joinToString(",")).apply()
        if (feedCenterTab.isGroup && feedCenterTab.group?.gid in normalized) {
            applyFeedCenterTab(FeedTabSelection(centerMenuItems.firstOrNull() ?: FeedTabItem.Follow))
        }
    }

    fun resetCenterMenuItems() {
        centerMenuItems = FeedTabItem.DefaultCenterMenuItems
        hiddenCenterGroupIds = emptySet()
        sp.edit()
            .remove("center_menu_items")
            .remove("hidden_center_group_ids")
            .apply()
    }

    /**
     * 某个账号的首页栏上次停在哪儿：卡片下标与偏了几像素。按账号和流分开记，
     * 切换账号后各保持各自的阅读位置，不会互相带跑。
     */
    fun feedScroll(owner: String, key: String): Pair<Int, Int>? {
        val raw = sp.getString(scopedFeedScrollPrefKey(owner, key), null)
            ?: sp.getString(ScrollKeyPrefix + key, null)
            ?: return null
        val parts = raw.split(',')
        if (parts.size != 2) return null
        val index = parts[0].toIntOrNull() ?: return null
        val offset = parts[1].toIntOrNull() ?: return null
        return index.coerceAtLeast(0) to offset.coerceAtLeast(0)
    }

    fun applyFeedScroll(owner: String, key: String, index: Int, offset: Int) {
        val editor = sp.edit()
            .putString(
                scopedFeedScrollPrefKey(owner, key),
                "${index.coerceAtLeast(0)},${offset.coerceAtLeast(0)}",
            )
        val legacy = ScrollKeyPrefix + key
        if (sp.contains(legacy)) editor.remove(legacy)
        editor.apply()
    }

    /** 切号时只清旧版未按账号区分的滚动位置，避免串到新账号，保留各账号自己的位置。 */
    fun clearLegacyFeedScrolls() {
        val editor = sp.edit()
        sp.allStrings().keys
            .filter { it.startsWith(ScrollKeyPrefix) && !it.startsWith(ScopedScrollKeyPrefix) }
            .forEach(editor::remove)
        editor.apply()
    }

    /** 退出登录时清掉所有账号的续看位置。 */
    fun clearFeedScrolls() {
        val editor = sp.edit()
        sp.allStrings().keys.filter { it.startsWith(ScrollKeyPrefix) }.forEach(editor::remove)
        editor.apply()
    }

    /**
     * 换账号 / 退出登录时把三栏内容复位。关注分组是账号里的数据，gid 换了账号就不存在，
     * 留着只会让首页出现一条打不开的空栏（中间栏不可隐藏，还会顶掉「关注」）。
     */
    fun clearGroupFeedTabs() {
        if (feedLeftTab.isGroup) applyFeedLeftTab(FeedTabSelection(FeedTabItem.Circle))
        if (feedCenterTab.isGroup) applyFeedCenterTab(FeedTabSelection(centerMenuItems.firstOrNull() ?: FeedTabItem.Follow))
        if (feedRightTab.isGroup) applyFeedRightTab(FeedTabSelection(FeedTabItem.Recommend))
        applyHiddenCenterGroupIds(emptySet())
        // 栏标识形如 "center_group_5012345"：带上位置前缀，用 contains 才兜得住。
        if (feedTabKey.isEmpty() || feedTabKey.contains(GroupKeyMarker)) {
            applyFeedTabKey(FeedTabItem.Follow.key)
        }
    }

    private fun loadFeedSelection(prefix: String, default: FeedTabItem): FeedTabSelection {
        val item = FeedTabItem.fromKey(sp.getString("${prefix}_tab", null), default)
        if (item != FeedTabItem.Group) return FeedTabSelection(item)
        val gid = sp.getString("${prefix}_group_gid", "").orEmpty()
        val title = sp.getString("${prefix}_group_title", "").orEmpty()
        // 只存到「分组」这一档但没有具体组时退回内置的默认流，免得首页出现一条空栏。
        return if (gid.isBlank()) FeedTabSelection(default) else FeedTabSelection(item, FollowGroup(gid, title))
    }

    private fun saveFeedSelection(prefix: String, selection: FeedTabSelection) {
        sp.edit()
            .putString("${prefix}_tab", selection.item.key)
            .putString("${prefix}_group_gid", selection.group?.gid.orEmpty())
            .putString("${prefix}_group_title", selection.group?.title.orEmpty())
            .apply()
    }

    /** 附近改回跟设备定位走。 */
    fun applyNearbyDevice() {
        nearbyCustom = false
        sp.edit().putBoolean("nearby_custom", false).apply()
    }

    /** 附近固定看某座城：名字只用来在界面上说明现在看的是哪儿。 */
    fun applyNearbyPlace(name: String, lat: Double, lon: Double) {
        nearbyCustom = true
        nearbyPlaceName = name
        nearbyPlaceLat = lat.toFloat()
        nearbyPlaceLon = lon.toFloat()
        sp.edit()
            .putBoolean("nearby_custom", true)
            .putString("nearby_place_name", name)
            .putFloat("nearby_place_lat", lat.toFloat())
            .putFloat("nearby_place_lon", lon.toFloat())
            .apply()
    }

    fun applyFeedTabKey(key: String) {
        feedTabKey = key
        sp.edit().putString("feed_tab_key", key).apply()
    }

    fun applyAutoCheckUpdate(value: Boolean) {
        autoCheckUpdate = value
        sp.edit().putBoolean("auto_check_update", value).apply()
    }

    fun applyAcceptPrerelease(value: Boolean) {
        acceptPrerelease = value
        sp.edit().putBoolean("accept_prerelease", value).apply()
    }

    fun applyInAppUpdate(value: Boolean) {
        inAppUpdate = value
        sp.edit().putBoolean("in_app_update", value).apply()
    }

    fun applyPredictiveBack(value: Boolean) {
        predictiveBack = value
        sp.edit().putBoolean("predictive_back", value).apply()
    }

    fun applyPredictiveBackCardFling(value: Boolean) {
        predictiveBackCardFling = value
        sp.edit().putBoolean("predictive_back_card_fling", value).apply()
    }

    fun applyPredictiveBackImageFling(value: Boolean) {
        predictiveBackImageFling = value
        sp.edit().putBoolean("predictive_back_image_fling", value).apply()
    }

    fun applyPredictiveBackBlur(value: Boolean) {
        predictiveBackBlur = value
        sp.edit().putBoolean("predictive_back_blur", value).apply()
    }

    fun applyPredictiveBackScrim(value: Boolean) {
        predictiveBackScrim = value
        sp.edit().putBoolean("predictive_back_scrim", value).apply()
    }

    fun applyPredictiveBackBackdropStyle(value: PredictiveBackBackdropStyle) {
        predictiveBackBackdropStyle = value
        sp.edit().putString("predictive_back_backdrop_style", value.key).apply()
    }

    fun applyBlurEffects(value: Boolean) {
        blurEffects = value
        sp.edit().putBoolean("blur_effects", value).apply()
    }

    fun applyAutoHideFloatingBars(value: Boolean) {
        autoHideFloatingBars = value
        sp.edit().putBoolean("auto_hide_floating_bars", value).apply()
    }

    fun applyFeedTabTapAction(value: FeedTabTapAction) {
        feedTabTapAction = value
        sp.edit()
            .putString("feed_tab_tap_action", value.key)
            .putBoolean("feed_tab_tap_to_top_and_return", value == FeedTabTapAction.SingleTapTopReturn)
            .apply()
    }

    fun applyFeedTabTapToTopAndReturn(value: Boolean) {
        applyFeedTabTapAction(if (value) FeedTabTapAction.SingleTapTopReturn else FeedTabTapAction.DoubleTapRefresh)
    }

    fun applyAllowLandscape(value: Boolean) {
        allowLandscape = value
        sp.edit().putBoolean("allow_landscape", value).apply()
    }

    fun applyFoldableMode(value: Boolean) {
        foldableMode = value
        sp.edit().putBoolean("foldable_mode", value).apply()
    }

    fun applyLandscapeLayoutMode(value: LandscapeLayoutMode) {
        landscapeLayoutMode = value
        sp.edit().putString("landscape_layout_mode", value.key).apply()
    }

    fun applyLandscapeFeedColumns(columns: Int) {
        val resolved = columns.coerceIn(MinLandscapeFeedColumns, MaxLandscapeFeedColumns)
        landscapeFeedColumns = resolved
        sp.edit().putInt("landscape_feed_columns", resolved).apply()
    }

    fun applyWideBottomBarAlwaysCentered(value: Boolean) {
        wideBottomBarAlwaysCentered = value
        sp.edit().putBoolean("wide_bottom_bar_always_centered", value).apply()
    }

    fun applyWaterfallSinglePaneOtherTabs(value: Boolean) {
        waterfallSinglePaneOtherTabs = value
        sp.edit().putBoolean("waterfall_single_pane_other_tabs", value).apply()
    }

    fun applyPinchZoomEnabled(value: Boolean) {
        pinchZoomEnabled = value
        sp.edit().putBoolean("pinch_zoom_enabled", value).apply()
    }

    fun applyPinchCardReflowEnabled(value: Boolean) {
        pinchCardReflowEnabled = value
        sp.edit().putBoolean("pinch_card_reflow_enabled", value).apply()
    }

    fun applyPinchStepMode(value: PinchStepMode) {
        pinchStepMode = value
        sp.edit().putInt("pinch_step_mode", value.code).apply()
    }

    fun applyPinchZoomSensitivity(value: Int) {
        val resolved = value.coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity)
        pinchZoomSensitivity = resolved
        sp.edit().putInt("pinch_zoom_sensitivity", resolved).apply()
    }

    fun applyPinchReflowStyle(value: PinchReflowStyle) {
        pinchReflowStyle = value
        sp.edit().putInt("pinch_reflow_style", value.code).apply()
    }

    fun applyConfirmLike(value: Boolean) {
        confirmLike = value
        sp.edit().putBoolean("confirm_like", value).apply()
    }

    fun applyAutoPromptFollowGroup(value: Boolean) {
        autoPromptFollowGroup = value
        sp.edit().putBoolean("auto_prompt_follow_group", value).apply()
    }

    fun applyMergeTimeCommentReplies(value: Boolean) {
        mergeTimeCommentReplies = value
        sp.edit().putBoolean("merge_time_comment_replies", value).apply()
    }

    fun applyCommentButtonOpensComposer(value: Boolean) {
        commentButtonOpensComposer = value
        sp.edit().putBoolean("comment_button_opens_composer", value).apply()
    }

    fun applyInAppBrowser(value: Boolean) {
        inAppBrowser = value
        sp.edit().putBoolean("in_app_browser", value).apply()
    }

    fun applyMessagesShowNotifications(value: Boolean) {
        messagesShowNotifications = value
        sp.edit().putBoolean("messages_show_notifications", value).apply()
    }

    fun applyMessagesAggregatePage(value: Boolean) {
        messagesAggregatePage = value
        sp.edit().putBoolean("messages_aggregate_page", value).apply()
    }

    fun applyAutoRefreshOnMessagesSwitch(value: Boolean) {
        autoRefreshOnMessagesSwitch = value
        sp.edit().putBoolean("auto_refresh_on_messages_switch", value).apply()
    }

    fun applyForegroundUnreadPolling(value: Boolean) {
        foregroundUnreadPolling = value
        sp.edit().putBoolean("foreground_unread_polling", value).apply()
    }

    fun applyUnreadForegroundIntervalSec(seconds: Int) {
        val resolved = ForegroundUnreadInterval.fromSeconds(seconds).seconds
        unreadForegroundIntervalSec = resolved
        sp.edit().putInt("unread_foreground_interval_sec", resolved).apply()
    }

    fun applyChatUnreadPromptThreshold(value: Int) {
        val resolved = clampChatUnreadPromptThreshold(value)
        chatUnreadPromptThreshold = resolved
        sp.edit().putInt("chat_unread_prompt_threshold", resolved).apply()
    }

    fun applyBackgroundNotifications(value: Boolean) {
        val wasEnabled = backgroundNotifications
        backgroundNotifications = value
        sp.edit().putBoolean("background_notifications", value).apply()
        syncNotificationSchedule(
            enabled = value,
            screenOnEnabled = notifyOnScreenOn,
            keepAliveEnabled = backgroundKeepAlive,
            specialFollowHighFreq = specialFollowNotifyMode == SpecialFollowNotifyMode.HighFreq,
            clearSpecialFollowBaseline = !value && wasEnabled,
        )
    }

    fun applyNotifyOnScreenOn(value: Boolean) {
        notifyOnScreenOn = value
        sp.edit().putBoolean("notify_on_screen_on", value).apply()
        syncNotificationSchedule(
            enabled = backgroundNotifications,
            screenOnEnabled = value,
            keepAliveEnabled = backgroundKeepAlive,
            specialFollowHighFreq = specialFollowNotifyMode == SpecialFollowNotifyMode.HighFreq,
        )
    }

    fun applyBackgroundKeepAlive(value: Boolean) {
        backgroundKeepAlive = value
        sp.edit().putBoolean("background_keep_alive", value).apply()
        syncNotificationSchedule(
            enabled = backgroundNotifications,
            screenOnEnabled = notifyOnScreenOn,
            keepAliveEnabled = value,
            specialFollowHighFreq = specialFollowNotifyMode == SpecialFollowNotifyMode.HighFreq,
        )
    }

    fun applySpecialFollowNotifyMode(value: SpecialFollowNotifyMode) {
        val previous = specialFollowNotifyMode
        specialFollowNotifyMode = value
        sp.edit().putString("special_follow_notify_mode", value.key).apply()
        syncNotificationSchedule(
            enabled = backgroundNotifications,
            screenOnEnabled = notifyOnScreenOn,
            keepAliveEnabled = backgroundKeepAlive,
            specialFollowHighFreq = value == SpecialFollowNotifyMode.HighFreq,
            clearSpecialFollowBaseline = value == SpecialFollowNotifyMode.Off || previous == SpecialFollowNotifyMode.Off,
        )
    }

    fun applyNotifyComment(value: Boolean) {
        notifyComment = value
        sp.edit().putBoolean("notify_comment", value).apply()
    }

    fun applyNotifyMention(value: Boolean) {
        notifyMention = value
        sp.edit().putBoolean("notify_mention", value).apply()
    }

    fun applyNotifyLike(value: Boolean) {
        notifyLike = value
        sp.edit().putBoolean("notify_like", value).apply()
    }

    fun applyNotifyDm(value: Boolean) {
        notifyDm = value
        sp.edit().putBoolean("notify_dm", value).apply()
    }

    fun applyClipboardLinkDetect(value: Boolean) {
        clipboardLinkDetect = value
        sp.edit().putBoolean("clipboard_link_detect", value).apply()
    }

    fun applyQuickSwitchAccount(value: Boolean) {
        quickSwitchAccount = value
        sp.edit().putBoolean("quick_switch_account", value).apply()
    }

    fun applyProfileTabAvatar(value: Boolean) {
        profileTabAvatar = value
        sp.edit().putBoolean("profile_tab_avatar", value).apply()
    }

    fun applyProfileShowStatuses(value: Boolean) {
        profileShowStatuses = value
        sp.edit().putBoolean("profile_show_statuses", value).apply()
    }

    fun applyProfileHeaderStyle(style: ProfileHeaderStyle) {
        profileHeaderStyle = style
        sp.edit().putString("profile_header_style", style.key).apply()
    }

    fun applySelfProfileHeaderStyle(style: ProfileHeaderStyle) {
        selfProfileHeaderStyle = style
        sp.edit().putString("self_profile_header_style", style.key).apply()
    }

    fun applyShowSelfEditProfileButton(value: Boolean) {
        showSelfEditProfileButton = value
        sp.edit().putBoolean("show_self_edit_profile_button", value).apply()
    }

    fun applyProfileCoverCarousel(value: Boolean) {
        profileCoverCarousel = value
        sp.edit().putBoolean("profile_cover_carousel", value).apply()
    }

    fun applyProfileFoldSearchToMore(value: Boolean) {
        profileFoldSearchToMore = value
        sp.edit().putBoolean("profile_fold_search_to_more", value).apply()
    }

    fun applyProfileFoldFilterToMore(value: Boolean) {
        profileFoldFilterToMore = value
        sp.edit().putBoolean("profile_fold_filter_to_more", value).apply()
    }

    fun applyProfileTopBarAvatarCapsule(value: Boolean) {
        profileTopBarAvatarCapsule = value
        sp.edit().putBoolean("profile_top_bar_avatar_capsule", value).apply()
    }

    fun applyLabUnlocked(value: Boolean) {
        labUnlocked = value
        sp.edit().putBoolean("lab_unlocked", value).apply()
    }

    fun applyFeedCardFrame(value: Boolean) {
        feedCardFrame = value
        sp.edit().putBoolean("feed_card_frame", value).apply()
    }

    fun applyDetailCardFrame(value: Boolean) {
        detailCardFrame = value
        sp.edit().putBoolean("detail_card_frame", value).apply()
    }

    fun applyFoldLongText(value: Boolean) {
        foldLongText = value
        sp.edit().putBoolean("fold_long_text", value).apply()
    }

    fun applyHideRepostPreview(value: Boolean) {
        hideRepostPreview = value
        sp.edit().putBoolean("hide_repost_preview", value).apply()
    }

    fun applyStatusLongPressMoreMenu(value: Boolean) {
        statusLongPressMoreMenu = value
        sp.edit().putBoolean("status_long_press_more_menu", value).apply()
    }

    fun applyLinkLongPressCopy(value: Boolean) {
        linkLongPressCopy = value
        sp.edit().putBoolean("link_long_press_copy", value).apply()
    }

    fun applyHiddenStatusMoreMenuItems(items: Set<StatusMoreMenuItem>) {
        val ordered = StatusMoreMenuItem.entries.filter { it in items }.toSet()
        hiddenStatusMoreMenuItems = ordered
        if (ordered.isEmpty()) {
            sp.edit().remove("hidden_status_more_menu_items").apply()
        } else {
            sp.edit()
                .putString("hidden_status_more_menu_items", ordered.joinToString(",") { it.key })
                .apply()
        }
    }

    fun applyStatusMoreMenuOrder(order: List<StatusMoreMenuItem>) {
        val normalized = StatusMoreMenuItem.normalizeOrder(order)
        statusMoreMenuOrder = normalized
        if (normalized == StatusMoreMenuItem.DefaultOrder) {
            sp.edit().remove("status_more_menu_order").apply()
        } else {
            sp.edit()
                .putString("status_more_menu_order", normalized.joinToString(",") { it.key })
                .apply()
        }
    }

    fun resetStatusMoreMenuItems() {
        applyHiddenStatusMoreMenuItems(emptySet())
        applyStatusMoreMenuOrder(StatusMoreMenuItem.DefaultOrder)
    }

    fun applyHiddenProfileMoreMenuItems(items: Set<ProfileMoreMenuItem>) {
        val ordered = ProfileMoreMenuItem.entries.filter { it in items }.toSet()
        hiddenProfileMoreMenuItems = ordered
        if (ordered.isEmpty()) {
            sp.edit().remove("hidden_profile_more_menu_items").apply()
        } else {
            sp.edit()
                .putString("hidden_profile_more_menu_items", ordered.joinToString(",") { it.key })
                .apply()
        }
    }

    fun applyProfileMoreMenuOrder(order: List<ProfileMoreMenuItem>) {
        val normalized = ProfileMoreMenuItem.normalizeOrder(order)
        profileMoreMenuOrder = normalized
        if (normalized == ProfileMoreMenuItem.DefaultOrder) {
            sp.edit().remove("profile_more_menu_order").apply()
        } else {
            sp.edit()
                .putString("profile_more_menu_order", normalized.joinToString(",") { it.key })
                .apply()
        }
    }

    fun resetProfileMoreMenuItems() {
        applyHiddenProfileMoreMenuItems(emptySet())
        applyProfileMoreMenuOrder(ProfileMoreMenuItem.DefaultOrder)
    }

    fun applyShowVipLevel(value: Boolean) {
        showVipLevel = value
        sp.edit().putBoolean("show_vip_level", value).apply()
    }

    fun applyShowFanLevel(value: Boolean) {
        showFanLevel = value
        sp.edit().putBoolean("show_fan_level", value).apply()
    }

    fun applyShowVerifiedBadge(value: Boolean) {
        showVerifiedBadge = value
        sp.edit().putBoolean("show_verified_badge", value).apply()
    }

    fun applyShowGenderBadge(value: Boolean) {
        showGenderBadge = value
        sp.edit().putBoolean("show_gender_badge", value).apply()
    }

    fun applyReverseBrowse(value: Boolean) {
        reverseBrowse = value
        sp.edit().putBoolean("reverse_browse", value).apply()
    }

    fun applyFilterSeenRecommend(value: Boolean) {
        filterSeenRecommend = value
        sp.edit().putBoolean("filter_seen_recommend", value).apply()
    }

    fun applyShowFollowFeedPromotedTop(value: Boolean) {
        showFollowFeedPromotedTop = value
        sp.edit().putBoolean("show_follow_feed_promoted_top", value).apply()
    }

    fun applyPublishSuperTopicEnabled(value: Boolean) {
        publishSuperTopicEnabled = value
        sp.edit().putBoolean("publish_super_topic_enabled", value).apply()
    }

    fun applyPublishDeviceConfig(config: PublishDeviceConfig) {
        val normalized = config.normalized()
        publishDeviceMode = normalized.mode
        publishDevicePresetKey = normalized.presetKey
        publishDeviceCustomValue = normalized.customValue
        sp.edit()
            .putString("publish_device_mode", normalized.mode.key)
            .putString("publish_device_preset_key", normalized.presetKey)
            .putString("publish_device_custom_value", normalized.customValue)
            .apply()
    }

    fun applyRecommendSeenRetentionDays(days: Int) {
        val normalized = RecommendSeenRetention.fromDays(days).days
        recommendSeenRetentionDays = normalized
        sp.edit().putInt("recommend_seen_retention_days", normalized).apply()
    }

    fun applyCollapseFollowGroups(value: Boolean) {
        collapseFollowGroups = value
        sp.edit().putBoolean("collapse_follow_groups", value).apply()
    }

    fun applyAutoRefreshOnLaunch(value: Boolean) {
        autoRefreshOnLaunch = value
        sp.edit().putBoolean("auto_refresh_on_launch", value).apply()
    }

    fun applyShowFeedRefreshCountBanner(value: Boolean) {
        showFeedRefreshCountBanner = value
        sp.edit().putBoolean("show_feed_refresh_count_banner", value).apply()
    }

    fun applyAutoRefreshOnGroupSwitch(value: Boolean) {
        autoRefreshOnGroupSwitch = value
        sp.edit().putBoolean("auto_refresh_on_group_switch", value).apply()
    }

    fun applyShowFeedCenterArrow(value: Boolean) {
        showFeedCenterArrow = value
        sp.edit().putBoolean("show_feed_center_arrow", value).apply()
    }

    fun applyFeedTopBarStyle(value: FeedTopBarStyle) {
        feedTopBarStyle = value
        sp.edit()
            .putString("feed_top_bar_style", value.key)
            .putBoolean("minimal_top_bar", value != FeedTopBarStyle.Default)
            .apply()
    }

    fun applyMinimalTopBar(value: Boolean) {
        applyFeedTopBarStyle(if (value) FeedTopBarStyle.MinimalFull else FeedTopBarStyle.Default)
    }

    fun applyFeedTopBarAvatar(value: Boolean) {
        feedTopBarAvatar = value
        sp.edit().putBoolean("feed_top_bar_avatar", value).apply()
    }

    fun applySearchPanelAnimation(value: SearchPanelAnimation) {
        searchPanelAnimation = value
        sp.edit().putString("search_panel_animation", value.key).apply()
    }

    fun applyAnimationSpeed(value: AnimationSpeed) {
        animationSpeed = value
        sp.edit().putString("animation_speed", value.key).apply()
    }

    fun applyBottomLeftAction(value: BottomLeftAction) {
        bottomLeftAction = value
        sp.edit().putString("bottom_left_action", value.key).apply()
    }

    fun applyBottomBarOrder(value: List<BottomBarItem>) {
        val normalized = BottomBarItem.normalize(value)
        bottomBarOrder = normalized
        sp.edit().putString("bottom_bar_order", BottomBarItem.encode(normalized)).apply()
    }

    fun resetBottomBarOrder() {
        applyBottomBarOrder(BottomBarItem.DefaultOrder)
    }

    fun applyAlwaysShowBottomEndBall(value: Boolean) {
        alwaysShowBottomEndBall = value
        sp.edit().putBoolean("always_show_bottom_end_ball", value).apply()
    }

    fun applyProfileBottomLeftSearch(value: Boolean) {
        profileBottomLeftSearch = value
        sp.edit().putBoolean("profile_bottom_left_search", value).apply()
    }

    fun applyShowHomeBottomLeftBall(value: Boolean) {
        showHomeBottomLeftBall = value
        sp.edit().putBoolean("show_home_bottom_left_ball", value).apply()
    }

    fun applyShowMessagesBottomLeftBall(value: Boolean) {
        showMessagesBottomLeftBall = value
        sp.edit().putBoolean("show_messages_bottom_left_ball", value).apply()
    }

    fun applyFeedWallpaperEnabled(value: Boolean) {
        feedWallpaperEnabled = value
        sp.edit().putBoolean("feed_wallpaper_enabled", value).apply()
    }

    fun markFeedWallpaperUpdated(enable: Boolean = true): Int {
        val nextVersion = feedWallpaperVersion + 1
        feedWallpaperVersion = nextVersion
        feedWallpaperEnabled = enable
        sp.edit()
            .putInt("feed_wallpaper_version", nextVersion)
            .putBoolean("feed_wallpaper_enabled", enable)
            .apply()
        return nextVersion
    }

    fun applyFeedWallpaperScrimAlpha(value: Float) {
        val clamped = FeedWallpaperStore.clampScrimAlpha(value)
        feedWallpaperScrimAlpha = clamped
        sp.edit().putFloat("feed_wallpaper_scrim_alpha", clamped).apply()
    }

    fun applyFeedWallpaperBlurDp(value: Float) {
        val clamped = FeedWallpaperStore.clampBlurDp(value)
        feedWallpaperBlurDp = clamped
        sp.edit().putFloat("feed_wallpaper_blur_dp", clamped).apply()
    }

    fun applyFeedWallpaperCardAlpha(value: Float) {
        val clamped = FeedWallpaperStore.clampCardAlpha(value)
        feedWallpaperCardAlpha = clamped
        sp.edit().putFloat("feed_wallpaper_card_alpha", clamped).apply()
    }

    fun resetFeedWallpaperParameters() {
        applyFeedWallpaperScrimAlpha(FeedWallpaperStore.DefaultScrimAlpha)
        applyFeedWallpaperBlurDp(FeedWallpaperStore.DefaultBlurDp)
        applyFeedWallpaperCardAlpha(FeedWallpaperStore.DefaultCardAlpha)
    }

    fun clearFeedWallpaper() {
        val nextVersion = feedWallpaperVersion + 1
        feedWallpaperVersion = nextVersion
        feedWallpaperEnabled = false
        sp.edit()
            .putInt("feed_wallpaper_version", nextVersion)
            .putBoolean("feed_wallpaper_enabled", false)
            .apply()
    }

    fun applyAnywhereEnabled(value: Boolean) {
        anywhereEnabled = value
        sp.edit().putBoolean("anywhere_enabled", value).apply()
    }

    fun applyAnywhereRules(rules: List<AnywhereRule>) {
        val normalized = normalizeAnywhereRules(rules)
        anywhereRules = normalized
        sp.edit().putString("anywhere_rules", encodeAnywhereRules(normalized)).apply()
    }

    fun applyImageBrowseQuality(value: ImageBrowseQuality) {
        imageBrowseQuality = value
        sp.edit().putString("image_browse_quality", value.key).apply()
    }

    fun applyLivePhotoAutoPlay(value: Boolean) {
        livePhotoAutoPlay = value
        sp.edit().putBoolean("live_photo_auto_play", value).apply()
    }

    fun applyLivePhotoSound(value: Boolean) {
        livePhotoSound = value
        sp.edit().putBoolean("live_photo_sound", value).apply()
    }

    fun applyGifAutoPlay(value: Boolean) {
        gifAutoPlay = value
        sp.edit().putBoolean("gif_auto_play", value).apply()
    }

    fun applyFeedVideoAutoPlay(value: Boolean) {
        feedVideoAutoPlay = value
        sp.edit().putBoolean("feed_video_auto_play", value).apply()
    }

    fun applyFeedVideoSeamlessHandoff(value: Boolean) {
        feedVideoSeamlessHandoff = value
        sp.edit().putBoolean("feed_video_seamless_handoff", value).apply()
    }

    fun applyFeedVideoApplyDefaultQuality(value: Boolean) {
        feedVideoApplyDefaultQuality = value
        sp.edit().putBoolean("feed_video_apply_default_quality", value).apply()
    }

    fun applyVideoAutoFloatOnBack(value: Boolean) {
        videoAutoFloatOnBack = value
        sp.edit().putBoolean("video_auto_float_on_back", value).apply()
    }

    fun applyProfileMediaGroupByTime(value: Boolean) {
        profileMediaGroupByTime = value
        sp.edit().putBoolean("profile_media_group_by_time", value).apply()
    }

    fun applyProfileMediaWaterfallAggregate(value: Boolean) {
        profileMediaWaterfallAggregate = value
        sp.edit().putBoolean("profile_media_waterfall_aggregate", value).apply()
    }

    fun applyVideoDefaultQuality(value: VideoDefaultQuality) {
        videoDefaultQuality = value
        sp.edit().putString("video_default_quality", value.key).apply()
    }

    fun applyVideoCompleteAction(value: VideoCompleteAction) {
        videoCompleteAction = value
        sp.edit()
            .putString("video_complete_action", value.key)
            .putBoolean("video_auto_close_on_complete", value == VideoCompleteAction.Exit)
            .apply()
    }

    fun applyVideoAutoCloseOnComplete(value: Boolean) {
        applyVideoCompleteAction(if (value) VideoCompleteAction.Exit else VideoCompleteAction.None)
    }

    fun applyVideoCenterSwipeActions(value: Boolean) {
        videoCenterSwipeActions = value
        sp.edit().putBoolean("video_center_swipe_actions", value).apply()
    }

    fun applyVideoDisableDoubleTapSeek(value: Boolean) {
        videoDisableDoubleTapSeek = value
        sp.edit().putBoolean("video_disable_double_tap_seek", value).apply()
    }

    fun applyVideoHideSeekButtons(value: Boolean) {
        videoHideSeekButtons = value
        sp.edit().putBoolean("video_hide_seek_buttons", value).apply()
    }

    fun applyVideoDisableAutoRotate(value: Boolean) {
        videoDisableAutoRotate = value
        sp.edit().putBoolean("video_disable_auto_rotate", value).apply()
    }

    fun applyVideoRotateControlsOnLandscape(value: Boolean) {
        videoRotateControlsOnLandscape = value
        sp.edit().putBoolean("video_rotate_controls_on_landscape", value).apply()
    }

    fun applyVideoGestureHaptic(value: Boolean) {
        videoGestureHaptic = value
        sp.edit().putBoolean("video_gesture_haptic", value).apply()
    }

    fun applyVideoTopBarButtons(value: List<VideoTopBarButton>) {
        val normalized = value.distinct()
        videoTopBarButtons = normalized
        sp.edit().putString("video_top_bar_buttons", VideoTopBarButton.encode(normalized)).apply()
    }

    fun applyImageTopBarButtons(value: List<ImageTopBarButton>) {
        val normalized = value.distinct()
        imageTopBarButtons = normalized
        sp.edit().putString("image_top_bar_buttons", ImageTopBarButton.encode(normalized)).apply()
    }

    fun applyImageTopBarShowCounter(value: Boolean) {
        imageTopBarShowCounter = value
        sp.edit().putBoolean("image_top_bar_show_counter", value).apply()
    }

    fun applyMediaTopBarHideByDefault(value: Boolean) {
        mediaTopBarHideByDefault = value
        sp.edit().putBoolean("media_top_bar_hide_by_default", value).apply()
    }

    fun resetMediaTopBarSettings() {
        applyVideoTopBarButtons(VideoTopBarButton.DefaultOrder)
        applyImageTopBarButtons(ImageTopBarButton.DefaultOrder)
        applyImageTopBarShowCounter(true)
        applyMediaTopBarHideByDefault(false)
    }

    /** [value] 为空时热搜区块整个隐藏，所以空列表也要落盘（存成空串），不能靠删键。 */
    fun applyHotBoardTabs(value: List<HotBoardTab>) {
        val ordered = value.distinctBy { it.storageKey }
        savedHotBoardTabs = ordered
        sp.edit().putString("hot_boards", ordered.joinToString(",") { it.storageKey }).apply()
    }

    fun applyAddVerticalHotBoards(value: Boolean) {
        addVerticalHotBoards = value
        sp.edit().putBoolean("add_vertical_hot_boards", value).apply()
    }

    fun resetHotBoards() {
        savedHotBoardTabs = HotBoardTab.DefaultTabs
        addVerticalHotBoards = false
        sp.edit()
            .remove("hot_boards")
            .remove("vertical_hot_boards")
            .putBoolean("add_vertical_hot_boards", false)
            .apply()
    }

    fun applySearchAutoFocus(value: Boolean) {
        searchAutoFocus = value
        sp.edit().putBoolean("search_auto_focus", value).apply()
    }

    fun applySearchHistoryEnabled(value: Boolean) {
        searchHistoryEnabled = value
        sp.edit().putBoolean("search_history_enabled", value).apply()
    }

    fun applyFoldSearchHistory(value: Boolean) {
        foldSearchHistory = value
        sp.edit().putBoolean("fold_search_history", value).apply()
    }

    fun applyShowHotDetail(value: Boolean) {
        showHotDetail = value
        sp.edit().putBoolean("show_hot_detail", value).apply()
    }

    fun applyShowHotBadge(value: Boolean) {
        showHotBadge = value
        sp.edit().putBoolean("show_hot_badge", value).apply()
    }

    fun applyLocalFollowUid(uid: String) {
        localFollowUid = uid
        sp.edit().putString("local_follow_uid", uid).apply()
    }

    fun applyLocalMode(value: Boolean) {
        localMode = value
        sp.edit().putBoolean("local_mode", value).apply()
    }

    fun applyUpdateCheckedAt(value: Long) {
        updateCheckedAt = value
        sp.edit().putLong("update_checked_at", value).apply()
    }

    fun applySkippedUpdate(value: String) {
        skippedUpdate = value
        sp.edit().putString("skipped_update", value).apply()
    }

    fun applyDarkMode(value: Int) {
        darkMode = value
        sp.edit().putInt("dark_mode", value).apply()
    }

    fun applyPureBlackMode(value: Boolean) {
        pureBlackMode = value
        sp.edit().putBoolean("pure_black_mode", value).apply()
    }

    fun applyFavoritesSort(mode: FavoritesSortMode, descending: Boolean) {
        favoritesSortMode = mode
        favoritesSortDescending = descending
        sp.edit()
            .putString("favorites_sort_mode", mode.key)
            .putBoolean("favorites_sort_descending", descending)
            .apply()
    }

    fun applyFontScale(value: Float) {
        fontScale = value
        sp.edit().putFloat("font_scale", value).apply()
    }

    fun applyAccentColor(argb: Int) {
        val normalized = when (argb) {
            0, com.cobo.app.ui.AccentHueCycle -> argb
            else -> argb or 0xFF000000.toInt()
        }
        accentColor = normalized
        sp.edit().putInt("accent_color", normalized).apply()
    }

    fun applyMeIconStyle(value: MeIconStyle) {
        meIconStyle = value
        sp.edit().putString("me_icon_style", value.key).apply()
    }

    fun cycleFontScale(): Float {
        val scales = listOf(0.85f, 1f, 1.15f, 1.3f)
        val index = scales.indexOfFirst { kotlin.math.abs(it - fontScale) < 0.01f }
        val next = scales[(if (index < 0) 1 else index + 1) % scales.size]
        applyFontScale(next)
        return next
    }

    fun cycleDarkMode(): Int {
        val next = (darkMode + 1) % 3
        applyDarkMode(next)
        return next
    }

    /** 导出显式白名单内的偏好设置；关注分组绑定账号 gid，不写入跨账号备份。 */
    internal fun exportBackup(): SettingsBackup = SettingsBackup(
        darkMode = darkMode,
        pureBlackMode = pureBlackMode,
        fontScale = fontScale,
        accentColor = accentColor,
        meIconStyleKey = meIconStyle.key,
        blurEffects = blurEffects,
        allowLandscape = allowLandscape,
        foldableMode = foldableMode,
        landscapeLayoutModeKey = landscapeLayoutMode.key,
        landscapeFeedColumns = landscapeFeedColumns,
        wideBottomBarAlwaysCentered = wideBottomBarAlwaysCentered,
        waterfallSinglePaneOtherTabs = waterfallSinglePaneOtherTabs,
        pinchZoomEnabled = pinchZoomEnabled,
        pinchCardReflowEnabled = pinchCardReflowEnabled,
        pinchStepModeCode = pinchStepMode.code,
        pinchZoomSensitivity = pinchZoomSensitivity,
        animationSpeedKey = animationSpeed.key,
        searchPanelAnimationKey = searchPanelAnimation.key,
        predictiveBack = predictiveBack,
        predictiveBackCardFling = predictiveBackCardFling,
        predictiveBackImageFling = predictiveBackImageFling,
        predictiveBackBlur = predictiveBackBlur,
        predictiveBackScrim = predictiveBackScrim,
        predictiveBackBackdropStyleKey = predictiveBackBackdropStyle.key,
        autoHideFloatingBars = autoHideFloatingBars,
        feedTabTapToTopAndReturn = feedTabTapToTopAndReturn,
        feedTabTapActionKey = feedTabTapAction.key,
        bottomLeftActionKey = bottomLeftAction.key,
        bottomBarOrderKeys = bottomBarOrder.map { it.key },
        alwaysShowBottomEndBall = alwaysShowBottomEndBall,
        profileBottomLeftSearch = profileBottomLeftSearch,
        showHomeBottomLeftBall = showHomeBottomLeftBall,
        showMessagesBottomLeftBall = showMessagesBottomLeftBall,
        anywhereEnabled = anywhereEnabled,
        anywhereRulesJson = encodeAnywhereRules(anywhereRules),
        feedLeftTabKey = feedLeftTab.takeIf { !it.isGroup }?.item?.key,
        feedCenterTabKey = feedCenterTab.takeIf { !it.isGroup }?.item?.key,
        feedRightTabKey = feedRightTab.takeIf { !it.isGroup }?.item?.key,
        centerMenuItemKeys = centerMenuItems.map { it.key },
        collapseFollowGroups = collapseFollowGroups,
        autoRefreshOnLaunch = autoRefreshOnLaunch,
        showFeedRefreshCountBanner = showFeedRefreshCountBanner,
        autoRefreshOnGroupSwitch = autoRefreshOnGroupSwitch,
        showFeedCenterArrow = showFeedCenterArrow,
        minimalTopBar = minimalTopBar,
        feedTopBarStyleKey = feedTopBarStyle.key,
        feedTopBarAvatar = feedTopBarAvatar,
        hotBoardKeys = savedHotBoardTabs.map { it.storageKey },
        addVerticalHotBoards = addVerticalHotBoards,
        searchAutoFocus = searchAutoFocus,
        searchHistoryEnabled = searchHistoryEnabled,
        foldSearchHistory = foldSearchHistory,
        showHotDetail = showHotDetail,
        showHotBadge = showHotBadge,
        reverseBrowse = reverseBrowse,
        filterSeenRecommend = filterSeenRecommend,
        showFollowFeedPromotedTop = showFollowFeedPromotedTop,
        publishSuperTopicEnabled = publishSuperTopicEnabled,
        publishDeviceModeKey = publishDeviceMode.key,
        publishDevicePresetKey = publishDevicePresetKey,
        publishDeviceCustomValue = publishDeviceCustomValue,
        recommendSeenRetentionDays = recommendSeenRetentionDays,
        feedCardFrame = feedCardFrame,
        detailCardFrame = detailCardFrame,
        foldLongText = foldLongText,
        hideRepostPreview = hideRepostPreview,
        statusLongPressMoreMenu = statusLongPressMoreMenu,
        linkLongPressCopy = linkLongPressCopy,
        hiddenStatusMoreMenuKeys = hiddenStatusMoreMenuItems.map { it.key },
        statusMoreMenuOrderKeys = statusMoreMenuOrder.map { it.key },
        hiddenProfileMoreMenuKeys = hiddenProfileMoreMenuItems.map { it.key },
        profileMoreMenuOrderKeys = profileMoreMenuOrder.map { it.key },
        showVipLevel = showVipLevel,
        showFanLevel = showFanLevel,
        showVerifiedBadge = showVerifiedBadge,
        showGenderBadge = showGenderBadge,
        confirmLike = confirmLike,
        autoPromptFollowGroup = autoPromptFollowGroup,
        mergeTimeCommentReplies = mergeTimeCommentReplies,
        commentButtonOpensComposer = commentButtonOpensComposer,
        inAppBrowser = inAppBrowser,
        messagesShowNotifications = messagesShowNotifications,
        messagesAggregatePage = messagesAggregatePage,
        autoRefreshOnMessagesSwitch = autoRefreshOnMessagesSwitch,
        foregroundUnreadPolling = foregroundUnreadPolling,
        unreadForegroundIntervalSec = unreadForegroundIntervalSec,
        chatUnreadPromptThreshold = chatUnreadPromptThreshold,
        backgroundNotifications = backgroundNotifications,
        notifyOnScreenOn = notifyOnScreenOn,
        backgroundKeepAlive = backgroundKeepAlive,
        notifyComment = notifyComment,
        notifyMention = notifyMention,
        notifyLike = notifyLike,
        notifyDm = notifyDm,
        specialFollowNotifyModeKey = specialFollowNotifyMode.key,
        quickSwitchAccount = quickSwitchAccount,
        profileTabAvatar = profileTabAvatar,
        profileShowStatuses = profileShowStatuses,
        profileHeaderStyleKey = profileHeaderStyle.key,
        selfProfileHeaderStyleKey = selfProfileHeaderStyle.key,
        showSelfEditProfileButton = showSelfEditProfileButton,
        profileCoverCarousel = profileCoverCarousel,
        profileFoldSearchToMore = profileFoldSearchToMore,
        profileFoldFilterToMore = profileFoldFilterToMore,
        profileTopBarAvatarCapsule = profileTopBarAvatarCapsule,
        profileMediaGroupByTime = profileMediaGroupByTime,
        profileMediaWaterfallAggregate = profileMediaWaterfallAggregate,
        imageBrowseQualityKey = imageBrowseQuality.key,
        noImageMode = noImageMode,
        retweetImageCompact = retweetImageCompact,
        singleImageSquareCrop = singleImageSquareCrop,
        overNineImageDisplayModeKey = overNineImageDisplayMode.key,
        livePhotoAutoPlay = livePhotoAutoPlay,
        livePhotoSound = livePhotoSound,
        videoDefaultQualityKey = videoDefaultQuality.key,
        feedVideoSeamlessHandoff = feedVideoSeamlessHandoff,
        feedVideoApplyDefaultQuality = feedVideoApplyDefaultQuality,
        videoAutoFloatOnBack = videoAutoFloatOnBack,
        videoAutoCloseOnComplete = videoAutoCloseOnComplete,
        videoCompleteActionKey = videoCompleteAction.key,
        videoCenterSwipeActions = videoCenterSwipeActions,
        videoDisableDoubleTapSeek = videoDisableDoubleTapSeek,
        videoHideSeekButtons = videoHideSeekButtons,
        videoDisableAutoRotate = videoDisableAutoRotate,
        videoRotateControlsOnLandscape = videoRotateControlsOnLandscape,
        videoGestureHaptic = videoGestureHaptic,
        mediaTopBarHideByDefault = mediaTopBarHideByDefault,
        localMode = localMode,
        localFollowUid = localFollowUid,
        nearbyCustom = nearbyCustom,
        nearbyPlaceName = nearbyPlaceName,
        nearbyPlaceLat = nearbyPlaceLat,
        nearbyPlaceLon = nearbyPlaceLon,
        autoCheckUpdate = autoCheckUpdate,
        acceptPrerelease = acceptPrerelease,
        inAppUpdate = inAppUpdate,
    )

    /** 仅恢复备份中存在且合法的偏好键，未知或非法字段自动跳过。 */
    internal fun applyBackup(backup: SettingsBackup) {
        backup.darkMode?.let { applyDarkMode(it.coerceIn(0, 2)) }
        backup.pureBlackMode?.let(::applyPureBlackMode)
        backup.fontScale?.takeIf { it.isFinite() && it in 0.5f..2.0f }?.let(::applyFontScale)
        backup.accentColor?.let(::applyAccentColor)
        backup.meIconStyleKey?.let { key ->
            MeIconStyle.entries.firstOrNull { it.key == key }?.let(::applyMeIconStyle)
        }
        backup.blurEffects?.let(::applyBlurEffects)
        backup.allowLandscape?.let(::applyAllowLandscape)
        backup.foldableMode?.let(::applyFoldableMode)
        backup.landscapeLayoutModeKey?.let { key ->
            LandscapeLayoutMode.entries.firstOrNull { it.key == key }?.let(::applyLandscapeLayoutMode)
        }
        backup.landscapeFeedColumns?.let(::applyLandscapeFeedColumns)
        backup.wideBottomBarAlwaysCentered?.let(::applyWideBottomBarAlwaysCentered)
        backup.waterfallSinglePaneOtherTabs?.let(::applyWaterfallSinglePaneOtherTabs)
        backup.pinchZoomEnabled?.let(::applyPinchZoomEnabled)
        backup.pinchCardReflowEnabled?.let(::applyPinchCardReflowEnabled)
        backup.pinchStepModeCode?.let { applyPinchStepMode(PinchStepMode.fromCode(it)) }
        backup.pinchZoomSensitivity?.let(::applyPinchZoomSensitivity)
        backup.animationSpeedKey?.let { key ->
            AnimationSpeed.entries.firstOrNull { it.key == key }?.let(::applyAnimationSpeed)
        }
        backup.searchPanelAnimationKey?.let { key ->
            SearchPanelAnimation.entries.firstOrNull { it.key == key }?.let(::applySearchPanelAnimation)
        }
        backup.predictiveBack?.let(::applyPredictiveBack)
        backup.predictiveBackCardFling?.let(::applyPredictiveBackCardFling)
        backup.predictiveBackImageFling?.let(::applyPredictiveBackImageFling)
        backup.predictiveBackBlur?.let(::applyPredictiveBackBlur)
        backup.predictiveBackScrim?.let(::applyPredictiveBackScrim)
        when {
            backup.predictiveBackBackdropStyleKey != null -> {
                PredictiveBackBackdropStyle.entries
                    .firstOrNull { it.key == backup.predictiveBackBackdropStyleKey }
                    ?.let(::applyPredictiveBackBackdropStyle)
            }
            backup.predictiveBackBlur != null || backup.predictiveBackScrim != null -> {
                when {
                    backup.predictiveBackBlur == false && backup.predictiveBackScrim == false -> PredictiveBackBackdropStyle.None
                    backup.predictiveBackBlur == true && backup.predictiveBackScrim == false -> PredictiveBackBackdropStyle.Blur
                    backup.predictiveBackBlur == false && backup.predictiveBackScrim == true -> PredictiveBackBackdropStyle.Dim
                    else -> PredictiveBackBackdropStyle.Coui
                }.let(::applyPredictiveBackBackdropStyle)
            }
        }
        backup.autoHideFloatingBars?.let(::applyAutoHideFloatingBars)
        when {
            backup.feedTabTapActionKey != null -> {
                FeedTabTapAction.entries
                    .firstOrNull { it.key == backup.feedTabTapActionKey }
                    ?.let(::applyFeedTabTapAction)
            }
            backup.feedTabTapToTopAndReturn != null -> {
                applyFeedTabTapToTopAndReturn(backup.feedTabTapToTopAndReturn)
            }
        }
        backup.bottomLeftActionKey?.let { key ->
            BottomLeftAction.entries.firstOrNull { it.key == key }?.let(::applyBottomLeftAction)
        }
        backup.bottomBarOrderKeys?.let { keys ->
            val items = keys.mapNotNull(BottomBarItem::fromKey)
            if (items.isNotEmpty()) applyBottomBarOrder(items)
        }
        backup.alwaysShowBottomEndBall?.let(::applyAlwaysShowBottomEndBall)
        backup.profileBottomLeftSearch?.let(::applyProfileBottomLeftSearch)
        backup.showHomeBottomLeftBall?.let(::applyShowHomeBottomLeftBall)
        backup.showMessagesBottomLeftBall?.let(::applyShowMessagesBottomLeftBall)
        backup.anywhereEnabled?.let(::applyAnywhereEnabled)
        backup.anywhereRulesJson?.let { raw -> applyAnywhereRules(parseAnywhereRules(raw)) }
        backup.feedLeftTabKey?.let { key ->
            FeedTabItem.entries.firstOrNull { it.key == key && it != FeedTabItem.Group }
                ?.let { applyFeedLeftTab(FeedTabSelection(it)) }
        }
        backup.feedCenterTabKey?.let { key ->
            FeedTabItem.entries.firstOrNull {
                it.key == key && it != FeedTabItem.Group && it != FeedTabItem.None && it != FeedTabItem.Messages
            }?.let { applyFeedCenterTab(FeedTabSelection(it)) }
        }
        backup.feedRightTabKey?.let { key ->
            FeedTabItem.entries.firstOrNull { it.key == key && it != FeedTabItem.Group }
                ?.let { applyFeedRightTab(FeedTabSelection(it)) }
        }
        backup.centerMenuItemKeys?.let { keys ->
            val items = keys.mapNotNull { key ->
                FeedTabItem.entries.firstOrNull {
                    it.key == key && it != FeedTabItem.None && it != FeedTabItem.Group && it != FeedTabItem.Messages
                }
            }
            if (items.isNotEmpty()) applyCenterMenuItems(items)
        }
        backup.collapseFollowGroups?.let(::applyCollapseFollowGroups)
        backup.autoRefreshOnLaunch?.let(::applyAutoRefreshOnLaunch)
        backup.showFeedRefreshCountBanner?.let(::applyShowFeedRefreshCountBanner)
        backup.autoRefreshOnGroupSwitch?.let(::applyAutoRefreshOnGroupSwitch)
        backup.showFeedCenterArrow?.let(::applyShowFeedCenterArrow)
        when {
            backup.feedTopBarStyleKey != null -> {
                FeedTopBarStyle.entries
                    .firstOrNull { it.key == backup.feedTopBarStyleKey }
                    ?.let(::applyFeedTopBarStyle)
            }
            backup.minimalTopBar != null -> applyMinimalTopBar(backup.minimalTopBar)
        }
        backup.feedTopBarAvatar?.let(::applyFeedTopBarAvatar)
        val restoredHotTabs = backup.hotBoardKeys?.let { keys ->
            keys.mapNotNull(HotBoardTab::fromStorageKey).distinctBy { it.storageKey }
        }
        restoredHotTabs?.let(::applyHotBoardTabs)
        val restoredAddVertical = backup.addVerticalHotBoards
            ?: restoredHotTabs?.any { it.isVertical }?.takeIf { it }
        restoredAddVertical?.let(::applyAddVerticalHotBoards)
        backup.searchAutoFocus?.let(::applySearchAutoFocus)
        backup.searchHistoryEnabled?.let(::applySearchHistoryEnabled)
        backup.foldSearchHistory?.let(::applyFoldSearchHistory)
        backup.showHotDetail?.let(::applyShowHotDetail)
        backup.showHotBadge?.let(::applyShowHotBadge)
        backup.reverseBrowse?.let(::applyReverseBrowse)
        backup.filterSeenRecommend?.let(::applyFilterSeenRecommend)
        backup.showFollowFeedPromotedTop?.let(::applyShowFollowFeedPromotedTop)
        backup.publishSuperTopicEnabled?.let(::applyPublishSuperTopicEnabled)
        if (backup.publishDeviceModeKey != null ||
            backup.publishDevicePresetKey != null ||
            backup.publishDeviceCustomValue != null
        ) {
            applyPublishDeviceConfig(
                PublishDeviceConfig(
                    mode = backup.publishDeviceModeKey?.let(PublishDeviceMode::fromKey) ?: publishDeviceMode,
                    presetKey = backup.publishDevicePresetKey ?: publishDevicePresetKey,
                    customValue = backup.publishDeviceCustomValue ?: publishDeviceCustomValue,
                ),
            )
        }
        backup.recommendSeenRetentionDays?.let(::applyRecommendSeenRetentionDays)
        backup.feedCardFrame?.let(::applyFeedCardFrame)
        backup.detailCardFrame?.let(::applyDetailCardFrame)
        backup.foldLongText?.let(::applyFoldLongText)
        backup.hideRepostPreview?.let(::applyHideRepostPreview)
        backup.statusLongPressMoreMenu?.let(::applyStatusLongPressMoreMenu)
        backup.linkLongPressCopy?.let(::applyLinkLongPressCopy)
        backup.hiddenStatusMoreMenuKeys?.let { keys ->
            applyHiddenStatusMoreMenuItems(keys.mapNotNull(StatusMoreMenuItem::fromKey).toSet())
        }
        backup.statusMoreMenuOrderKeys?.let { keys ->
            applyStatusMoreMenuOrder(keys.mapNotNull(StatusMoreMenuItem::fromKey))
        }
        backup.hiddenProfileMoreMenuKeys?.let { keys ->
            applyHiddenProfileMoreMenuItems(keys.mapNotNull(ProfileMoreMenuItem::fromKey).toSet())
        }
        backup.profileMoreMenuOrderKeys?.let { keys ->
            applyProfileMoreMenuOrder(keys.mapNotNull(ProfileMoreMenuItem::fromKey))
        }
        backup.showVipLevel?.let(::applyShowVipLevel)
        backup.showFanLevel?.let(::applyShowFanLevel)
        backup.showVerifiedBadge?.let(::applyShowVerifiedBadge)
        backup.showGenderBadge?.let(::applyShowGenderBadge)
        backup.confirmLike?.let(::applyConfirmLike)
        backup.autoPromptFollowGroup?.let(::applyAutoPromptFollowGroup)
        backup.mergeTimeCommentReplies?.let(::applyMergeTimeCommentReplies)
        backup.commentButtonOpensComposer?.let(::applyCommentButtonOpensComposer)
        backup.inAppBrowser?.let(::applyInAppBrowser)
        backup.messagesShowNotifications?.let(::applyMessagesShowNotifications)
        backup.messagesAggregatePage?.let(::applyMessagesAggregatePage)
        backup.autoRefreshOnMessagesSwitch?.let(::applyAutoRefreshOnMessagesSwitch)
        backup.foregroundUnreadPolling?.let(::applyForegroundUnreadPolling)
        backup.unreadForegroundIntervalSec?.let(::applyUnreadForegroundIntervalSec)
        backup.chatUnreadPromptThreshold?.let(::applyChatUnreadPromptThreshold)
        backup.backgroundNotifications?.let(::applyBackgroundNotifications)
        backup.notifyOnScreenOn?.let(::applyNotifyOnScreenOn)
        backup.backgroundKeepAlive?.let(::applyBackgroundKeepAlive)
        backup.notifyComment?.let(::applyNotifyComment)
        backup.notifyMention?.let(::applyNotifyMention)
        backup.notifyLike?.let(::applyNotifyLike)
        backup.notifyDm?.let(::applyNotifyDm)
        backup.specialFollowNotifyModeKey?.let { key ->
            SpecialFollowNotifyMode.entries.firstOrNull { it.key == key }
                ?.let(::applySpecialFollowNotifyMode)
        }
        backup.quickSwitchAccount?.let(::applyQuickSwitchAccount)
        backup.profileTabAvatar?.let(::applyProfileTabAvatar)
        backup.profileShowStatuses?.let(::applyProfileShowStatuses)
        backup.profileHeaderStyleKey?.let { key ->
            ProfileHeaderStyle.entries.firstOrNull { it.key == key }?.let(::applyProfileHeaderStyle)
        }
        backup.selfProfileHeaderStyleKey?.let { key ->
            ProfileHeaderStyle.entries.firstOrNull { it.key == key }?.let(::applySelfProfileHeaderStyle)
        }
        backup.showSelfEditProfileButton?.let(::applyShowSelfEditProfileButton)
        backup.profileCoverCarousel?.let(::applyProfileCoverCarousel)
        backup.profileFoldSearchToMore?.let(::applyProfileFoldSearchToMore)
        backup.profileFoldFilterToMore?.let(::applyProfileFoldFilterToMore)
        backup.profileTopBarAvatarCapsule?.let(::applyProfileTopBarAvatarCapsule)
        backup.profileMediaGroupByTime?.let(::applyProfileMediaGroupByTime)
        backup.profileMediaWaterfallAggregate?.let(::applyProfileMediaWaterfallAggregate)
        backup.imageBrowseQualityKey?.let { key ->
            ImageBrowseQuality.entries.firstOrNull { it.key == key }?.let(::applyImageBrowseQuality)
        }
        backup.noImageMode?.let(::applyNoImageMode)
        backup.retweetImageCompact?.let(::applyRetweetImageCompact)
        backup.singleImageSquareCrop?.let(::applySingleImageSquareCrop)
        backup.overNineImageDisplayModeKey?.let { key ->
            OverNineImageDisplayMode.entries.firstOrNull { it.key == key }?.let(::applyOverNineImageDisplayMode)
        }
        backup.livePhotoAutoPlay?.let(::applyLivePhotoAutoPlay)
        backup.livePhotoSound?.let(::applyLivePhotoSound)
        backup.videoDefaultQualityKey?.let { key ->
            VideoDefaultQuality.entries.firstOrNull { it.key == key }?.let(::applyVideoDefaultQuality)
        }
        backup.feedVideoSeamlessHandoff?.let(::applyFeedVideoSeamlessHandoff)
        backup.feedVideoApplyDefaultQuality?.let(::applyFeedVideoApplyDefaultQuality)
        backup.videoAutoFloatOnBack?.let(::applyVideoAutoFloatOnBack)
        when {
            backup.videoCompleteActionKey != null -> {
                VideoCompleteAction.entries
                    .firstOrNull { it.key == backup.videoCompleteActionKey }
                    ?.let(::applyVideoCompleteAction)
            }
            backup.videoAutoCloseOnComplete != null -> {
                applyVideoAutoCloseOnComplete(backup.videoAutoCloseOnComplete)
            }
        }
        backup.videoCenterSwipeActions?.let(::applyVideoCenterSwipeActions)
        backup.videoDisableDoubleTapSeek?.let(::applyVideoDisableDoubleTapSeek)
        backup.videoHideSeekButtons?.let(::applyVideoHideSeekButtons)
        backup.videoDisableAutoRotate?.let(::applyVideoDisableAutoRotate)
        backup.videoRotateControlsOnLandscape?.let(::applyVideoRotateControlsOnLandscape)
        backup.videoGestureHaptic?.let(::applyVideoGestureHaptic)
        backup.mediaTopBarHideByDefault?.let(::applyMediaTopBarHideByDefault)
        backup.localMode?.let(::applyLocalMode)
        backup.localFollowUid?.let(::applyLocalFollowUid)
        if (backup.nearbyCustom == false) {
            applyNearbyDevice()
        } else if (backup.nearbyCustom == true) {
            val place = backup.nearbyPlaceName
            val lat = backup.nearbyPlaceLat
            val lon = backup.nearbyPlaceLon
            if (!place.isNullOrBlank() && lat != null && lon != null && lat.isFinite() && lon.isFinite()) {
                applyNearbyPlace(place, lat.toDouble(), lon.toDouble())
            }
        }
        backup.autoCheckUpdate?.let(::applyAutoCheckUpdate)
        backup.acceptPrerelease?.let(::applyAcceptPrerelease)
        backup.inAppUpdate?.let(::applyInAppUpdate)
    }
}

/** `null` 表示从没设置过（默认显示全部内置分类）。 */
internal fun parseCenterMenuItems(raw: String?): List<FeedTabItem> {
    if (raw == null) return FeedTabItem.DefaultCenterMenuItems
    val items = raw.split(',').mapNotNull { token ->
        val key = token.trim()
        FeedTabItem.entries.firstOrNull {
            it.key == key && it != FeedTabItem.None && it != FeedTabItem.Group && it != FeedTabItem.Messages
        }
    }
    return FeedTabItem.normalizeCenterMenuItems(items)
}

internal fun parseStringSet(raw: String?): Set<String> {
    if (raw.isNullOrBlank()) return emptySet()
    return raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
}

internal fun parseHiddenStatusMoreMenuItems(raw: String?): Set<StatusMoreMenuItem> {
    if (raw.isNullOrBlank()) return emptySet()
    return raw.split(',')
        .mapNotNull { StatusMoreMenuItem.fromKey(it.trim()) }
        .toSet()
}

/** C31: 解析微博菜单操作项顺序；空串或 null 返回默认顺序，同时补齐未列出的枚举项。 */
internal fun parseStatusMoreMenuOrder(raw: String?): List<StatusMoreMenuItem> {
    if (raw.isNullOrBlank()) return StatusMoreMenuItem.DefaultOrder
    val parsed = raw.split(',').mapNotNull { StatusMoreMenuItem.fromKey(it.trim()) }
    return StatusMoreMenuItem.normalizeOrder(parsed)
}

internal fun parseHiddenProfileMoreMenuItems(raw: String?): Set<ProfileMoreMenuItem> {
    if (raw.isNullOrBlank()) return emptySet()
    return raw.split(',')
        .mapNotNull { ProfileMoreMenuItem.fromKey(it.trim()) }
        .toSet()
}

/** C31: 解析个人主页三点菜单操作项顺序；空串或 null 返回默认顺序，同时补齐未列出的枚举项。 */
internal fun parseProfileMoreMenuOrder(raw: String?): List<ProfileMoreMenuItem> {
    if (raw.isNullOrBlank()) return ProfileMoreMenuItem.DefaultOrder
    val parsed = raw.split(',').mapNotNull { ProfileMoreMenuItem.fromKey(it.trim()) }
    return ProfileMoreMenuItem.normalizeOrder(parsed)
}

/**
 * `null` 表示从没设置过（默认显示 [HotBoard.defaultEnabled] 为 true 的标准榜，新增分类按 C27 默认关闭）；
 * 空串表示用户明确全不勾，热搜区块隐藏；非空时严格保留用户排序（支持标准榜与 `vertical:<key>` 混排）。
 */
internal fun parseHotBoardTabs(raw: String?): List<HotBoardTab> {
    if (raw == null) return HotBoardTab.DefaultTabs
    if (raw.isBlank()) return emptyList()
    return raw.split(',')
        .mapNotNull(HotBoardTab::fromStorageKey)
        .distinctBy { it.storageKey }
}

internal fun parseSearchHistoryJson(raw: String?): List<String> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(raw)
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty() && item !in this) add(item)
            }
        }
    }.getOrDefault(emptyList())
}

internal fun encodeSearchHistoryJson(history: List<String>): String {
    val arr = JSONArray()
    history.forEach(arr::put)
    return arr.toString()
}

internal fun pushSearchHistoryItem(
    history: MutableList<String>,
    keyword: String,
    limit: Int = 10,
    enabled: Boolean = true,
): Boolean {
    if (!enabled) return false
    val query = keyword.trim()
    if (query.isEmpty()) return false
    history.remove(query)
    history.add(0, query)
    while (history.size > limit) {
        history.removeAt(history.lastIndex)
    }
    return true
}

internal fun visibleSearchHistory(
    history: List<String>,
    enabled: Boolean,
): List<String> = if (enabled) history else emptyList()

internal fun removeSearchHistoryItem(
    history: MutableList<String>,
    keyword: String,
): Boolean = history.remove(keyword)

internal fun scopedFeedScrollPrefKey(owner: String, key: String): String =
    "scroll_v2_${snapshotOwnerKey(owner)}_$key"

enum class VideoTopBarButton(val key: String, val label: String) {
    FloatingWindow("floating", "小窗播放"),
    PictureInPicture("pip", "画中画"),
    Download("download", "下载视频"),
    Browser("browser", "浏览器打开");

    companion object {
        val DefaultOrder: List<VideoTopBarButton> = listOf(
            FloatingWindow,
            PictureInPicture,
            Download,
            Browser,
        )

        fun parse(raw: String?): List<VideoTopBarButton> {
            if (raw == null) return DefaultOrder
            if (raw.isBlank()) return emptyList()
            val byKey = entries.associateBy { it.key }
            return raw.split(',').mapNotNull { byKey[it.trim()] }.distinct()
        }

        fun encode(list: List<VideoTopBarButton>): String =
            list.distinct().joinToString(",") { it.key }
    }
}

enum class ImageTopBarButton(val key: String, val label: String, val summary: String = "") {
    Original("original", "原图"),
    Save("save", "保存"),
    Share("share", "分享", "打开分享面板（私信或外部应用）");

    companion object {
        val DefaultOrder: List<ImageTopBarButton> = listOf(
            Original,
            Save,
            Share,
        )

        fun parse(raw: String?): List<ImageTopBarButton> {
            if (raw == null) return DefaultOrder
            if (raw.isBlank()) return emptyList()
            val byKey = entries.associateBy { it.key }
            return raw.split(',').mapNotNull { byKey[it.trim()] }.distinct()
        }

        fun encode(list: List<ImageTopBarButton>): String =
            list.distinct().joinToString(",") { it.key }
    }
}
