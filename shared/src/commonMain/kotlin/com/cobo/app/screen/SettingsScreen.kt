package com.cobo.app.screen

import com.cobo.app.platform.PlatformBackHandler
import com.cobo.app.platform.PlatformContext
import com.cobo.app.platform.WebCookieBridge
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.appCacheDir
import com.cobo.app.platform.hsvToArgb
import coil3.compose.LocalPlatformContext

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.SingletonImageLoader
import com.cobo.app.App
import com.cobo.app.data.Account
import com.cobo.app.data.BottomBarCategory
import com.cobo.app.data.BottomBarItem
import com.cobo.app.data.BottomLeftAction
import com.cobo.app.data.ChatUnreadPromptThresholdPresets
import com.cobo.app.data.ContentFilters
import com.cobo.app.data.DefaultChatUnreadPromptThreshold
import com.cobo.app.data.FeedTabItem
import com.cobo.app.data.StatusMoreMenuItem
import com.cobo.app.data.FeedTabSelection
import com.cobo.app.data.FeedTopBarStyle
import com.cobo.app.data.FeedWallpaperStore
import com.cobo.app.data.FeedTabTapAction
import com.cobo.app.data.FollowGroup
import com.cobo.app.data.ForegroundUnreadInterval
import com.cobo.app.data.HotBoard
import com.cobo.app.data.HotBoardTab
import com.cobo.app.data.ImageBrowseQuality
import com.cobo.app.data.LandscapeLayoutMode
import com.cobo.app.data.MaxChatUnreadPromptThreshold
import com.cobo.app.data.MaxLandscapeFeedColumns
import com.cobo.app.data.MaxPinchZoomSensitivity
import com.cobo.app.data.MinChatUnreadPromptThreshold
import com.cobo.app.data.MinLandscapeFeedColumns
import com.cobo.app.data.MinPinchZoomSensitivity
import com.cobo.app.data.PinchStepMode
import com.cobo.app.data.SpecialFollowNotifyMode
import com.cobo.app.data.clampChatUnreadPromptThreshold
import com.cobo.app.data.parseChatUnreadPromptThresholdInput
import com.cobo.app.data.OverNineImageDisplayMode
import com.cobo.app.data.PredictiveBackBackdropStyle
import com.cobo.app.data.ProfileHeaderStyle
import com.cobo.app.data.ImageTopBarButton
import com.cobo.app.data.AnimationSpeed
import com.cobo.app.data.FullBackupBundle
import com.cobo.app.data.LocalBackupBundle
import com.cobo.app.data.MaxFullBackupImportBytes
import com.cobo.app.data.MeIconStyle
import com.cobo.app.data.MessagesTabContent
import com.cobo.app.data.ReadLater
import com.cobo.app.data.RecommendSeenRetention
import com.cobo.app.data.SearchPanelAnimation
import com.cobo.app.data.Updater
import com.cobo.app.data.VideoCompleteAction
import com.cobo.app.data.VideoDefaultQuality
import com.cobo.app.data.VideoTopBarButton
import com.cobo.app.data.applyFullBackup
import com.cobo.app.data.applyLocalBackup
import com.cobo.app.data.createFullBackup
import com.cobo.app.data.createLocalBackup
import com.cobo.app.data.decodeFullBackupJson
import com.cobo.app.data.decodeLocalBackupJson
import com.cobo.app.data.defaultBackupFileName
import com.cobo.app.data.defaultFullBackupFileName
import com.cobo.app.data.encodeFullBackupJson
import com.cobo.app.data.encodeLocalBackupJson
import com.cobo.app.data.feedTabOptions
import com.cobo.app.data.formatBackupSummary
import com.cobo.app.data.formatContentFilterSummary
import com.cobo.app.data.formatFullBackupSummary
import com.cobo.app.data.summary
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.hasNotificationPermission
import com.cobo.app.platform.ioDispatcher
import com.cobo.app.platform.isIgnoringBatteryOptimizations
import com.cobo.app.platform.rememberJsonExportLauncher
import com.cobo.app.platform.rememberJsonImportLauncher
import com.cobo.app.platform.rememberNotificationPermissionLauncher
import com.cobo.app.platform.rememberPhotoPicker
import com.cobo.app.platform.requestIgnoreBatteryOptimizations
import com.cobo.app.platform.supportsBackgroundNotifications
import com.cobo.app.platform.triggerImmediateBackgroundNotificationCheck
import com.cobo.app.ui.AccentHueCycle
import com.cobo.app.ui.AccentPresets
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.FeedWallpaperBackdrop
import com.cobo.app.ui.LocalFeedCardAlpha
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.wallpaperCardColors
import com.cobo.app.ui.rememberFeedWallpaperBitmap
import com.cobo.app.ui.bottomBarItemIcon
import com.cobo.app.ui.DefaultAccentSwatchColor
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.accentColorSummary
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.CoboFeedCardSurface
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.SectionTitle
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.formatHexColor
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.hueCycleArgb
import com.cobo.app.ui.isDarkTheme
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.openExternalUrl
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.parseHexColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberTopBarOverscrollTracker
import com.cobo.app.ui.textRailButton
import com.cobo.app.ui.topBarOverscroll
import io.github.suqi8.coui.kmp.basic.BasicComponentDefaults
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.RadioButton
import io.github.suqi8.coui.kmp.basic.Checkbox
import io.github.suqi8.coui.kmp.basic.cardListPositionOf
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.Slider
import io.github.suqi8.coui.kmp.basic.SliderDefaults
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.Switch
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldDefaults
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.rememberTopAppBarSearchState
import io.github.suqi8.coui.kmp.basic.topAppBarSearchContent
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Copy
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.Forward
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.Report
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.icon.extended.Share
import io.github.suqi8.coui.kmp.icon.extended.Undo
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.SliderPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MaxBackupImportBytes = 20L * 1024L * 1024L

/**
 * 设置页分组定义，用于在「我」一级页面展示分组目录，并跳转到对应的二级设置页。
 */
enum class SettingsGroup(val title: String, val summary: String) {
    Display("外观与导航", "外观主题、宽屏、顶栏底栏与手势"),
    Feed("微博浏览", "主页分栏、卡片正文、阅读互动、屏蔽与热搜"),
    Media("图片与视频", "媒体顶栏、图片画质与裁剪、实况图与视频播放"),
    AccountAndContent("账号与通知", "账号管理、消息提醒、本地同步与备份缓存"),
    Other("更新与关于", "应用更新、更新频道、关于与退出"),
    Lab("实验室", "全量备份与 MCP 服务"),
}

/**
 * 设置项二级专题页：把同类设置按使用场景收纳进独立页面，保持主列表清爽。
 */
enum class SettingsSubPage(val title: String, val group: SettingsGroup) {
    AppearanceLayout("宽屏模式", SettingsGroup.Display),
    ProfileHeaderStyle("个人主页头部样式", SettingsGroup.Display),
    BarsAndNavigation("顶栏与底栏", SettingsGroup.Display),
    FusionBallSettings("融合球设置", SettingsGroup.Display),
    GesturesAndMotion("手势与动效", SettingsGroup.Display),
    MediaPlayback("图片与视频", SettingsGroup.Media),
    FeedTabs("主页分栏", SettingsGroup.Feed),
    FeedCardStyle("卡片与正文", SettingsGroup.Feed),
    UserBadges("用户标识显示", SettingsGroup.Feed),
    SearchAndHot("搜索与热搜", SettingsGroup.Feed),
    HotBoards("热搜榜单", SettingsGroup.Feed),
    NotificationsAndReminders("消息与提醒", SettingsGroup.AccountAndContent),
    ContentLibrary("内容与记录", SettingsGroup.AccountAndContent),
}

@Stable
private class SettingsUiState(context: PlatformContext) {
    val version: String = Updater.currentVersion(context)
    var guest by mutableStateOf(App.repo.guest)

    var darkMode by mutableIntStateOf(App.settings.darkMode)
    var pureBlackMode by mutableStateOf(App.settings.pureBlackMode)
    var accentColor by mutableIntStateOf(App.settings.accentColor)
    var meIconStyle by mutableStateOf(App.settings.meIconStyle)
    var fontScale by mutableStateOf(App.settings.fontScale)
    var autoCheckUpdate by mutableStateOf(App.settings.autoCheckUpdate)
    var acceptPrerelease by mutableStateOf(App.settings.acceptPrerelease)
    var inAppUpdate by mutableStateOf(App.settings.inAppUpdate)
    var blurEffects by mutableStateOf(App.settings.blurEffects)
    var autoHideFloatingBars by mutableStateOf(App.settings.autoHideFloatingBars)
    var feedTabTapAction by mutableStateOf(App.settings.feedTabTapAction)
    var allowLandscape by mutableStateOf(App.settings.allowLandscape)
    var foldableMode by mutableStateOf(App.settings.foldableMode)
    var landscapeLayoutMode by mutableStateOf(App.settings.landscapeLayoutMode)
    var landscapeFeedColumns by mutableIntStateOf(App.settings.landscapeFeedColumns)
    var wideBottomBarAlwaysCentered by mutableStateOf(App.settings.wideBottomBarAlwaysCentered)
    var waterfallSinglePaneOtherTabs by mutableStateOf(App.settings.waterfallSinglePaneOtherTabs)
    var pinchZoomEnabled by mutableStateOf(App.settings.pinchZoomEnabled)
    var pinchCardReflowEnabled by mutableStateOf(App.settings.pinchCardReflowEnabled)
    var pinchStepMode by mutableStateOf(App.settings.pinchStepMode)
    var pinchZoomSensitivity by mutableIntStateOf(App.settings.pinchZoomSensitivity)
    var searchPanelAnimation by mutableStateOf(App.settings.searchPanelAnimation)
    var confirmLike by mutableStateOf(App.settings.confirmLike)
    var autoPromptFollowGroup by mutableStateOf(App.settings.autoPromptFollowGroup)
    var mergeTimeCommentReplies by mutableStateOf(App.settings.mergeTimeCommentReplies)
    var inAppBrowser by mutableStateOf(App.settings.inAppBrowser)
    var clipboardLinkDetect by mutableStateOf(App.settings.clipboardLinkDetect)
    var messagesShowNotifications by mutableStateOf(App.settings.messagesShowNotifications)
    var messagesAggregatePage by mutableStateOf(App.settings.messagesAggregatePage)
    var autoRefreshOnMessagesSwitch by mutableStateOf(App.settings.autoRefreshOnMessagesSwitch)
    var foregroundUnreadPolling by mutableStateOf(App.settings.foregroundUnreadPolling)
    var unreadForegroundIntervalSec by mutableIntStateOf(App.settings.unreadForegroundIntervalSec)
    var chatUnreadPromptThreshold by mutableIntStateOf(App.settings.chatUnreadPromptThreshold)
    var backgroundNotifications by mutableStateOf(App.settings.backgroundNotifications)
    var notifyOnScreenOn by mutableStateOf(App.settings.notifyOnScreenOn)
    var backgroundKeepAlive by mutableStateOf(App.settings.backgroundKeepAlive)
    var notifyComment by mutableStateOf(App.settings.notifyComment)
    var notifyMention by mutableStateOf(App.settings.notifyMention)
    var notifyLike by mutableStateOf(App.settings.notifyLike)
    var notifyDm by mutableStateOf(App.settings.notifyDm)
    var specialFollowNotifyMode by mutableStateOf(App.settings.specialFollowNotifyMode)
    var quickSwitchAccount by mutableStateOf(App.settings.quickSwitchAccount)
    var profileTabAvatar by mutableStateOf(App.settings.profileTabAvatar)
    var profileShowStatuses by mutableStateOf(App.settings.profileShowStatuses)
    var profileHeaderStyle by mutableStateOf(App.settings.profileHeaderStyle)
    var selfProfileHeaderStyle by mutableStateOf(App.settings.selfProfileHeaderStyle)
    var profileCoverCarousel by mutableStateOf(App.settings.profileCoverCarousel)
    var reverseBrowse by mutableStateOf(App.settings.reverseBrowse)
    var searchAutoFocus by mutableStateOf(App.settings.searchAutoFocus)
    var searchHistoryEnabled by mutableStateOf(App.settings.searchHistoryEnabled)
    var foldSearchHistory by mutableStateOf(App.settings.foldSearchHistory)
    var showHotDetail by mutableStateOf(App.settings.showHotDetail)
    var showHotBadge by mutableStateOf(App.settings.showHotBadge)
    var filterSeenRecommend by mutableStateOf(App.settings.filterSeenRecommend)
    var recommendSeenRetentionDays by mutableIntStateOf(App.settings.recommendSeenRetentionDays)
    var collapseFollowGroups by mutableStateOf(App.settings.collapseFollowGroups)
    var autoRefreshOnLaunch by mutableStateOf(App.settings.autoRefreshOnLaunch)
    var showFeedRefreshCountBanner by mutableStateOf(App.settings.showFeedRefreshCountBanner)
    var autoRefreshOnGroupSwitch by mutableStateOf(App.settings.autoRefreshOnGroupSwitch)
    var showFeedCenterArrow by mutableStateOf(App.settings.showFeedCenterArrow)
    var feedTopBarStyle by mutableStateOf(App.settings.feedTopBarStyle)
    var feedTopBarAvatar by mutableStateOf(App.settings.feedTopBarAvatar)
    var feedCardFrame by mutableStateOf(App.settings.feedCardFrame)
    var detailCardFrame by mutableStateOf(App.settings.detailCardFrame)
    var foldLongText by mutableStateOf(App.settings.foldLongText)
    var hideRepostPreview by mutableStateOf(App.settings.hideRepostPreview)
    var statusLongPressMoreMenu by mutableStateOf(App.settings.statusLongPressMoreMenu)
    var linkLongPressCopy by mutableStateOf(App.settings.linkLongPressCopy)
    var showVipLevel by mutableStateOf(App.settings.showVipLevel)
    var showFanLevel by mutableStateOf(App.settings.showFanLevel)
    var showVerifiedBadge by mutableStateOf(App.settings.showVerifiedBadge)
    var showGenderBadge by mutableStateOf(App.settings.showGenderBadge)
    var message by mutableStateOf("")
    var logout by mutableStateOf(false)
    var localFollowUid by mutableStateOf(App.settings.localFollowUid)
    var feedLeftTab by mutableStateOf(App.settings.feedLeftTab)
    var feedCenterTab by mutableStateOf(App.settings.feedCenterTab)
    var feedRightTab by mutableStateOf(App.settings.feedRightTab)
    var feedGroups by mutableStateOf<List<FollowGroup>>(emptyList())
    var pickLocalFollow by mutableStateOf(false)
    var pickFeedLeft by mutableStateOf(false)
    var pickFeedCenter by mutableStateOf(false)
    var pickFeedRight by mutableStateOf(false)
    var imageBrowseQuality by mutableStateOf(App.settings.imageBrowseQuality)
    var overNineImageDisplayMode by mutableStateOf(App.settings.overNineImageDisplayMode)
    var videoDefaultQuality by mutableStateOf(App.settings.videoDefaultQuality)
    var videoCompleteAction by mutableStateOf(App.settings.videoCompleteAction)
    var checkingNotificationsNow by mutableStateOf(false)
    var pickAccentColor by mutableStateOf(false)
    var pickSpecialFollowNotifyMode by mutableStateOf(false)
    var pickChatUnreadPromptThreshold by mutableStateOf(false)
    var syncingLocalFavorites by mutableStateOf(false)
    var backupBusy by mutableStateOf(false)
    var pendingImportBackup by mutableStateOf<LocalBackupBundle?>(null)
    var pendingImportFullBackup by mutableStateOf<FullBackupBundle?>(null)
    var exportBackupRequestId by mutableIntStateOf(0)
    var importBackupRequestId by mutableIntStateOf(0)
    var exportFullBackupRequestId by mutableIntStateOf(0)
    var importFullBackupRequestId by mutableIntStateOf(0)

    fun syncFromSettings() {
        guest = App.repo.guest
        darkMode = App.settings.darkMode
        pureBlackMode = App.settings.pureBlackMode
        accentColor = App.settings.accentColor
        meIconStyle = App.settings.meIconStyle
        fontScale = App.settings.fontScale
        autoCheckUpdate = App.settings.autoCheckUpdate
        acceptPrerelease = App.settings.acceptPrerelease
        inAppUpdate = App.settings.inAppUpdate
        blurEffects = App.settings.blurEffects
        autoHideFloatingBars = App.settings.autoHideFloatingBars
        feedTabTapAction = App.settings.feedTabTapAction
        allowLandscape = App.settings.allowLandscape
        foldableMode = App.settings.foldableMode
        landscapeLayoutMode = App.settings.landscapeLayoutMode
        landscapeFeedColumns = App.settings.landscapeFeedColumns
        wideBottomBarAlwaysCentered = App.settings.wideBottomBarAlwaysCentered
        waterfallSinglePaneOtherTabs = App.settings.waterfallSinglePaneOtherTabs
        pinchZoomEnabled = App.settings.pinchZoomEnabled
        pinchCardReflowEnabled = App.settings.pinchCardReflowEnabled
        pinchStepMode = App.settings.pinchStepMode
        pinchZoomSensitivity = App.settings.pinchZoomSensitivity
        searchPanelAnimation = App.settings.searchPanelAnimation
        confirmLike = App.settings.confirmLike
        autoPromptFollowGroup = App.settings.autoPromptFollowGroup
        mergeTimeCommentReplies = App.settings.mergeTimeCommentReplies
        inAppBrowser = App.settings.inAppBrowser
        clipboardLinkDetect = App.settings.clipboardLinkDetect
        messagesShowNotifications = App.settings.messagesShowNotifications
        messagesAggregatePage = App.settings.messagesAggregatePage
        autoRefreshOnMessagesSwitch = App.settings.autoRefreshOnMessagesSwitch
        foregroundUnreadPolling = App.settings.foregroundUnreadPolling
        unreadForegroundIntervalSec = App.settings.unreadForegroundIntervalSec
        chatUnreadPromptThreshold = App.settings.chatUnreadPromptThreshold
        backgroundNotifications = App.settings.backgroundNotifications
        notifyOnScreenOn = App.settings.notifyOnScreenOn
        backgroundKeepAlive = App.settings.backgroundKeepAlive
        notifyComment = App.settings.notifyComment
        notifyMention = App.settings.notifyMention
        notifyLike = App.settings.notifyLike
        notifyDm = App.settings.notifyDm
        specialFollowNotifyMode = App.settings.specialFollowNotifyMode
        quickSwitchAccount = App.settings.quickSwitchAccount
        profileTabAvatar = App.settings.profileTabAvatar
        profileShowStatuses = App.settings.profileShowStatuses
        profileHeaderStyle = App.settings.profileHeaderStyle
        selfProfileHeaderStyle = App.settings.selfProfileHeaderStyle
        profileCoverCarousel = App.settings.profileCoverCarousel
        reverseBrowse = App.settings.reverseBrowse
        searchAutoFocus = App.settings.searchAutoFocus
        searchHistoryEnabled = App.settings.searchHistoryEnabled
        foldSearchHistory = App.settings.foldSearchHistory
        showHotDetail = App.settings.showHotDetail
        showHotBadge = App.settings.showHotBadge
        filterSeenRecommend = App.settings.filterSeenRecommend
        recommendSeenRetentionDays = App.settings.recommendSeenRetentionDays
        collapseFollowGroups = App.settings.collapseFollowGroups
        autoRefreshOnLaunch = App.settings.autoRefreshOnLaunch
        showFeedRefreshCountBanner = App.settings.showFeedRefreshCountBanner
        autoRefreshOnGroupSwitch = App.settings.autoRefreshOnGroupSwitch
        showFeedCenterArrow = App.settings.showFeedCenterArrow
        feedTopBarStyle = App.settings.feedTopBarStyle
        feedTopBarAvatar = App.settings.feedTopBarAvatar
        feedCardFrame = App.settings.feedCardFrame
        detailCardFrame = App.settings.detailCardFrame
        foldLongText = App.settings.foldLongText
        hideRepostPreview = App.settings.hideRepostPreview
        statusLongPressMoreMenu = App.settings.statusLongPressMoreMenu
        linkLongPressCopy = App.settings.linkLongPressCopy
        showVipLevel = App.settings.showVipLevel
        showFanLevel = App.settings.showFanLevel
        showVerifiedBadge = App.settings.showVerifiedBadge
        showGenderBadge = App.settings.showGenderBadge
        localFollowUid = App.settings.localFollowUid
        feedLeftTab = App.settings.feedLeftTab
        feedCenterTab = App.settings.feedCenterTab
        feedRightTab = App.settings.feedRightTab
        imageBrowseQuality = App.settings.imageBrowseQuality
        overNineImageDisplayMode = App.settings.overNineImageDisplayMode
        videoDefaultQuality = App.settings.videoDefaultQuality
        videoCompleteAction = App.settings.videoCompleteAction
    }
}

@Composable
private fun rememberSettingsUiState(): SettingsUiState {
    val context = App.context
    val state = remember { SettingsUiState(context) }
    // 关注分组是账号里的数据：只在真的要选栏位内容时才去网页版拉一次，拉不到就只列内置流。
    LaunchedEffect(state.pickFeedLeft, state.pickFeedCenter, state.pickFeedRight) {
        if (state.guest || !(state.pickFeedLeft || state.pickFeedCenter || state.pickFeedRight)) {
            return@LaunchedEffect
        }
        runCatching { App.repo.followGroups() }.onSuccess { state.feedGroups = it }
    }
    return state
}

@Composable
fun SettingsScreen(
    nav: NavState,
    initialSearchExpanded: Boolean = false,
    popOnSearchCancel: Boolean = false,
) {
    val context = App.context
    val scope = rememberCoroutineScope()
    val state = rememberSettingsUiState()

    val groups = buildAllSettingsGroups(
        nav = nav,
        state = state,
        scope = scope,
        context = context,
        includeLibraryShortcuts = true,
    )
    val searchGroups = buildAllSearchableSettingsGroups(
        nav = nav,
        state = state,
        scope = scope,
        context = context,
        includeLibraryShortcuts = true,
    )

    SettingsScaffold(
        nav = nav,
        title = "设置",
        state = state,
        groups = groups,
        searchGroups = searchGroups,
        showGroupHeaders = true,
        initialSearchExpanded = initialSearchExpanded,
        popOnSearchCancel = popOnSearchCancel,
        footerContent = {
            if (state.message.isNotBlank()) {
                item(key = "settings-message") {
                    Text(
                        state.message,
                        fontSize = 12.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
            item(key = "settings-disclaimer") {
                Text(
                    "基于 m.weibo.cn Web API 的第三方微博客户端。\n仅用于个人学习与研究。",
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = COUITheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                )
            }
        },
    )
}

/**
 * 分组二级设置页：从「我」一级页面点进具体设置分组时使用，复用同一套设置项与弹窗。
 */
@Composable
fun SettingsGroupScreen(nav: NavState, group: SettingsGroup) {
    val context = App.context
    val scope = rememberCoroutineScope()
    val state = rememberSettingsUiState()

    val groups = when (group) {
        SettingsGroup.Display -> displayOverviewSections(nav = nav, state = state)
        SettingsGroup.Feed -> feedOverviewSections(nav = nav, state = state)
        SettingsGroup.Media -> mediaOverviewSections(nav = nav, state = state)
        SettingsGroup.AccountAndContent -> accountOverviewSections(
            nav = nav,
            state = state,
            scope = scope,
            includeLibraryShortcuts = false,
        )
        SettingsGroup.Other -> otherOverviewSections(
            nav = nav,
            state = state,
            scope = scope,
            context = context,
        )
        SettingsGroup.Lab -> labOverviewSections(
            nav = nav,
            state = state,
        )
    }

    val searchGroups = when (group) {
        SettingsGroup.Display -> listOf(
            SettingsGroupSection(
                key = "display_all",
                title = group.title,
                entries = displayAllSearchableEntries(nav = nav, state = state),
                group = group,
            ),
        )
        SettingsGroup.Feed -> listOf(
            SettingsGroupSection(
                key = "feed_all",
                title = group.title,
                entries = feedAllSearchableEntries(nav = nav, state = state),
                group = group,
            ),
        )
        SettingsGroup.Media -> listOf(
            SettingsGroupSection(
                key = "media_all",
                title = group.title,
                entries = mediaAllSearchableEntries(nav = nav, state = state),
                group = group,
            ),
        )
        SettingsGroup.AccountAndContent -> listOf(
            SettingsGroupSection(
                key = "account_all",
                title = group.title,
                entries = accountAllSearchableEntries(
                    nav = nav,
                    state = state,
                    scope = scope,
                    includeLibraryShortcuts = false,
                ),
                group = group,
            ),
        )
        SettingsGroup.Other -> listOf(
            SettingsGroupSection(
                key = "other_all",
                title = group.title,
                entries = otherAllSearchableEntries(
                    nav = nav,
                    state = state,
                    scope = scope,
                    context = context,
                ),
                group = group,
            ),
        )
        SettingsGroup.Lab -> listOf(
            SettingsGroupSection(
                key = "lab_all",
                title = group.title,
                entries = labAllSearchableEntries(
                    nav = nav,
                    state = state,
                ),
                group = group,
            ),
        )
    }

    SettingsScaffold(
        nav = nav,
        title = group.title,
        state = state,
        groups = groups,
        searchGroups = searchGroups,
        showGroupHeaders = true,
        footerContent = {
            if ((group == SettingsGroup.AccountAndContent || group == SettingsGroup.Lab) && state.message.isNotBlank()) {
                item(key = "settings-message") {
                    Text(
                        state.message,
                        fontSize = 12.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp),
                    )
                }
            }
        },
    )
}

/**
 * 专题子设置页：承接从各一级分组拆出的专题页面；多分组子页直接通过小标题分卡展示。
 */
@Composable
fun SettingsSubPageScreen(nav: NavState, page: SettingsSubPage) {
    when (page) {
        SettingsSubPage.ProfileHeaderStyle -> {
            ProfileHeaderStyleScreen(nav = nav)
            return
        }
        SettingsSubPage.HotBoards -> {
            HotBoardsSettingsScreen(nav = nav)
            return
        }
        else -> Unit
    }
    val scope = rememberCoroutineScope()
    val state = rememberSettingsUiState()

    val groups = when (page) {
        SettingsSubPage.ProfileHeaderStyle,
        SettingsSubPage.HotBoards,
        -> emptyList()
        SettingsSubPage.AppearanceLayout -> listOf(
            SettingsGroupSection(
                key = "sub_${page.name}",
                title = "",
                entries = displayAppearanceSubEntries(state = state),
                group = page.group,
            ),
            SettingsGroupSection(
                key = "sub_${page.name}_pinch",
                title = "双指缩放列数",
                entries = displayPinchColumnsSubEntries(state = state),
                group = page.group,
            ),
        )
        SettingsSubPage.BarsAndNavigation -> displayBarsSubSections(nav = nav, state = state)
        SettingsSubPage.FusionBallSettings -> listOf(
            SettingsGroupSection(
                key = "sub_${page.name}",
                title = "",
                entries = displayFusionBallSubEntries(),
                group = page.group,
            ),
        )
        SettingsSubPage.GesturesAndMotion -> listOf(
            SettingsGroupSection(
                key = "sub_${page.name}",
                title = "",
                entries = displayGesturesSubEntries(nav = nav, state = state),
                group = page.group,
            ),
        )
        SettingsSubPage.MediaPlayback -> mediaOverviewSections(nav = nav, state = state)
        SettingsSubPage.FeedTabs -> listOf(
            SettingsGroupSection(
                key = "sub_${page.name}",
                title = "",
                entries = feedTabsSubEntries(nav = nav, state = state),
                group = page.group,
            ),
        )
        SettingsSubPage.FeedCardStyle -> feedCardStyleSubSections(nav = nav, state = state)
        SettingsSubPage.UserBadges -> listOf(
            SettingsGroupSection(
                key = "sub_${page.name}",
                title = "",
                entries = feedUserBadgesSubEntries(state = state),
                group = page.group,
            ),
        )
        SettingsSubPage.SearchAndHot -> listOf(
            SettingsGroupSection(
                key = "sub_${page.name}",
                title = "",
                entries = feedSearchHotSubEntries(nav = nav, state = state),
                group = page.group,
            ),
        )
        SettingsSubPage.NotificationsAndReminders -> notificationsRemindersSubSections(state = state, scope = scope)
        SettingsSubPage.ContentLibrary -> listOf(
            SettingsGroupSection(
                key = "sub_${page.name}",
                title = "",
                entries = contentLibrarySubEntries(nav = nav, state = state),
                group = page.group,
            ),
        )
    }

    val searchGroups = listOf(
        SettingsGroupSection(
            key = "sub_search_${page.name}",
            title = page.title,
            entries = groups.flatMap { it.entries },
            group = page.group,
        ),
    )

    SettingsScaffold(
        nav = nav,
        title = page.title,
        state = state,
        groups = groups,
        searchGroups = searchGroups,
        showGroupHeaders = true,
    )
}

@Composable
private fun buildAllSettingsGroups(
    nav: NavState,
    state: SettingsUiState,
    scope: CoroutineScope,
    context: PlatformContext,
    includeLibraryShortcuts: Boolean,
): List<SettingsGroupSection> = buildList {
    fun addGroupSections(group: SettingsGroup, sections: List<SettingsGroupSection>) {
        sections.forEach { section ->
            add(section.copy(group = group))
        }
    }
    addGroupSections(SettingsGroup.Display, displayOverviewSections(nav = nav, state = state))
    addGroupSections(SettingsGroup.Feed, feedOverviewSections(nav = nav, state = state))
    addGroupSections(SettingsGroup.Media, mediaOverviewSections(nav = nav, state = state))
    addGroupSections(
        SettingsGroup.AccountAndContent,
        accountOverviewSections(
            nav = nav,
            state = state,
            scope = scope,
            includeLibraryShortcuts = includeLibraryShortcuts,
        ),
    )
    addGroupSections(
        SettingsGroup.Other,
        otherOverviewSections(
            nav = nav,
            state = state,
            scope = scope,
            context = context,
        ),
    )
    if (App.labUnlocked) {
        addGroupSections(
            SettingsGroup.Lab,
            labOverviewSections(
                nav = nav,
                state = state,
            ),
        )
    }
}

@Composable
private fun buildAllSearchableSettingsGroups(
    nav: NavState,
    state: SettingsUiState,
    scope: CoroutineScope,
    context: PlatformContext,
    includeLibraryShortcuts: Boolean,
): List<SettingsGroupSection> = buildList {
    add(
        SettingsGroupSection(
            key = "display",
            title = SettingsGroup.Display.title,
            entries = displayAllSearchableEntries(nav = nav, state = state),
            group = SettingsGroup.Display,
        ),
    )
    add(
        SettingsGroupSection(
            key = "feed",
            title = SettingsGroup.Feed.title,
            entries = feedAllSearchableEntries(nav = nav, state = state),
            group = SettingsGroup.Feed,
        ),
    )
    add(
        SettingsGroupSection(
            key = "media",
            title = SettingsGroup.Media.title,
            entries = mediaAllSearchableEntries(nav = nav, state = state),
            group = SettingsGroup.Media,
        ),
    )
    add(
        SettingsGroupSection(
            key = "account",
            title = SettingsGroup.AccountAndContent.title,
            entries = accountAllSearchableEntries(
                nav = nav,
                state = state,
                scope = scope,
                includeLibraryShortcuts = includeLibraryShortcuts,
            ),
            group = SettingsGroup.AccountAndContent,
        ),
    )
    add(
        SettingsGroupSection(
            key = "other",
            title = SettingsGroup.Other.title,
            entries = otherAllSearchableEntries(
                nav = nav,
                state = state,
                scope = scope,
                context = context,
            ),
            group = SettingsGroup.Other,
        ),
    )
    if (App.labUnlocked) {
        add(
            SettingsGroupSection(
                key = "lab",
                title = SettingsGroup.Lab.title,
                entries = labAllSearchableEntries(
                    nav = nav,
                    state = state,
                ),
                group = SettingsGroup.Lab,
            ),
        )
    }
}

@Composable
private fun SettingsScaffold(
    nav: NavState,
    title: String,
    state: SettingsUiState,
    groups: List<SettingsGroupSection>,
    searchGroups: List<SettingsGroupSection> = groups,
    showGroupHeaders: Boolean,
    initialSearchExpanded: Boolean = false,
    popOnSearchCancel: Boolean = false,
    footerContent: LazyListScope.() -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberJsonExportLauncher { result ->
        state.backupBusy = false
        result
            ?.onSuccess { detail -> App.toast("已导出本地备份（$detail）") }
            ?.onFailure { err -> App.toast(err.message ?: "导出备份失败") }
    }
    val importLauncher = rememberJsonImportLauncher(maxBytes = MaxBackupImportBytes) { result ->
        if (result == null) {
            state.backupBusy = false
            return@rememberJsonImportLauncher
        }
        scope.launch {
            try {
                val raw = result.getOrThrow()
                val bundle = withContext(ioDispatcher) { decodeLocalBackupJson(raw) }
                state.pendingImportBackup = bundle
            } catch (c: CancellationException) {
                throw c
            } catch (err: Throwable) {
                App.toast(err.message ?: "解析备份文件失败")
            } finally {
                state.backupBusy = false
            }
        }
    }
    val fullExportLauncher = rememberJsonExportLauncher { result ->
        state.backupBusy = false
        result
            ?.onSuccess { detail -> App.toast("已导出全量备份（$detail）") }
            ?.onFailure { err -> App.toast(err.message ?: "导出全量备份失败") }
    }
    val fullImportLauncher = rememberJsonImportLauncher(maxBytes = MaxFullBackupImportBytes) { result ->
        if (result == null) {
            state.backupBusy = false
            return@rememberJsonImportLauncher
        }
        scope.launch {
            try {
                val raw = result.getOrThrow()
                val bundle = withContext(ioDispatcher) { decodeFullBackupJson(raw) }
                state.pendingImportFullBackup = bundle
            } catch (c: CancellationException) {
                throw c
            } catch (err: Throwable) {
                App.toast(err.message ?: "解析全量备份文件失败")
            } finally {
                state.backupBusy = false
            }
        }
    }
    LaunchedEffect(state.exportBackupRequestId) {
        if (state.exportBackupRequestId == 0) return@LaunchedEffect
        state.backupBusy = true
        try {
            val (fileName, encoded, detail) = withContext(ioDispatcher) {
                val bundle = createLocalBackup(App.settings, App.store, state.version)
                Triple(
                    defaultBackupFileName(currentTimeMillis()),
                    encodeLocalBackupJson(bundle),
                    formatBackupSummary(bundle.summary()),
                )
            }
            exportLauncher(fileName, encoded, detail)
        } catch (c: CancellationException) {
            state.backupBusy = false
            throw c
        } catch (err: Throwable) {
            state.backupBusy = false
            App.toast(err.message ?: "导出备份失败")
        }
    }
    LaunchedEffect(state.importBackupRequestId) {
        if (state.importBackupRequestId == 0) return@LaunchedEffect
        state.backupBusy = true
        try {
            importLauncher()
        } catch (c: CancellationException) {
            state.backupBusy = false
            throw c
        } catch (err: Throwable) {
            state.backupBusy = false
            App.toast(err.message ?: "打开备份文件失败")
        }
    }
    LaunchedEffect(state.exportFullBackupRequestId) {
        if (state.exportFullBackupRequestId == 0) return@LaunchedEffect
        state.backupBusy = true
        try {
            val (fileName, encoded, detail) = withContext(ioDispatcher) {
                val bundle = createFullBackup(App.settings, App.store, state.version)
                Triple(
                    defaultFullBackupFileName(currentTimeMillis()),
                    encodeFullBackupJson(bundle),
                    formatFullBackupSummary(bundle),
                )
            }
            fullExportLauncher(fileName, encoded, detail)
        } catch (c: CancellationException) {
            state.backupBusy = false
            throw c
        } catch (err: Throwable) {
            state.backupBusy = false
            App.toast(err.message ?: "导出全量备份失败")
        }
    }
    LaunchedEffect(state.importFullBackupRequestId) {
        if (state.importFullBackupRequestId == 0) return@LaunchedEffect
        state.backupBusy = true
        try {
            fullImportLauncher()
        } catch (c: CancellationException) {
            state.backupBusy = false
            throw c
        } catch (err: Throwable) {
            state.backupBusy = false
            App.toast(err.message ?: "打开全量备份文件失败")
        }
    }

    val pageColor = pageContainerColor()
    // 顶栏玻璃要有东西可采样：把列表录进 backdrop，顶栏浮在上面做渐变模糊。
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val mainListState = rememberLazyListState()
    val searchListState = rememberLazyListState()
    val mainOverscroll = rememberTopBarOverscrollTracker(mainListState)
    val searchOverscroll = rememberTopBarOverscrollTracker(searchListState)

    var searchQuery by rememberSaveable(title) { mutableStateOf("") }
    var searchExpanded by rememberSaveable(title, initialSearchExpanded) {
        mutableStateOf(initialSearchExpanded)
    }
    val trimmedQuery = searchQuery.trim()
    val inSearchResults = trimmedQuery.isNotEmpty()
    val searchTerms = remember(trimmedQuery) { parseSettingsSearchTerms(trimmedQuery) }
    val filteredGroups = filterSettingsGroups(searchGroups, searchTerms)
    val searchTransition = rememberTopAppBarSearchState(active = inSearchResults)

    val activeListState = if (inSearchResults) searchListState else mainListState
    val activeOverscroll = if (inSearchResults) searchOverscroll else mainOverscroll
    BindScrollToTop(activeListState)

    LaunchedEffect(trimmedQuery) {
        if (inSearchResults && (searchListState.firstVisibleItemIndex != 0 || searchListState.firstVisibleItemScrollOffset != 0)) {
            searchListState.scrollToItem(0)
        }
    }

    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    if (popOnSearchCancel) {
        DisposableEffect(Unit) {
            onDispose {
                keyboard?.hide()
                focusManager.clearFocus()
            }
        }
    }

    PlatformBackHandler(enabled = searchExpanded && !popOnSearchCancel) {
        searchQuery = ""
        searchExpanded = false
    }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(Modifier.fillMaxSize().layerBackdropIf(state.blurEffects, backdrop).background(pageSurfaceColor())) {
            WallpaperBackdropLayer()
            if (searchTransition.isContentVisible) {
                LazyColumn(
                    state = mainListState,
                    modifier = Modifier
                        .fillMaxSize()
                        .topBarOverscroll(mainOverscroll)
                        .topAppBarSearchContent(searchTransition)
                        .scrollEndHaptic()
                        .overScrollVertical(),
                    // 列表铺到屏幕最底，滚到末页时卡片从系统导航条下方穿过（沉浸），
                    // 末项靠 contentPadding 抬到导航条之上，不会被挡住。
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        top = glassBarContentTop(topBarHeight, 10.dp),
                        end = 12.dp,
                        bottom = 24.dp + navBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val shownHeaders = HashSet<String>()
                    groups.forEachIndexed { index, group ->
                        if (showGroupHeaders && group.title.isNotBlank() && shownHeaders.add(group.headerGroupKey)) {
                            val isFirstItem = index == 0 && shownHeaders.size == 1
                            item(key = "${group.headerGroupKey}-title") {
                                SectionTitle(
                                    text = group.title,
                                    topPadding = if (isFirstItem) 4.dp else 14.dp,
                                )
                            }
                        }
                        item(key = group.key) {
                            SettingsGroupCard(entries = group.entries)
                        }
                    }
                    footerContent()
                }
            }

            SettingsSearchResultsLayer(
                visible = inSearchResults,
                query = trimmedQuery,
                terms = searchTerms,
                filteredGroups = filteredGroups,
                parentTitle = title,
                listState = searchListState,
                topBarHeight = topBarHeight,
                overscroll = searchOverscroll,
            )
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (state.blurEffects) backdrop else null,
            // 内容铺到状态栏下面，顶栏玻璃才有东西可采样（COUI 17 规范要求 edgeToEdge）。
            LocalEdgeToEdge provides true,
        ) {
            SettingsSearchTopBar(
                title = title,
                query = searchQuery,
                expanded = searchExpanded,
                onQueryChange = { searchQuery = it },
                onExpandedChange = { searchExpanded = it },
                onBack = nav::pop,
                listState = activeListState,
                modifier = Modifier.align(Alignment.TopCenter),
                overscroll = activeOverscroll,
                onSearchCancel = if (popOnSearchCancel) {
                    {
                        if (nav.stack.lastOrNull { !it.exiting }?.route is Route.SettingsSearch) nav.pop()
                    }
                } else {
                    null
                },
            )
        }
    }

    SettingsDialogs(nav = nav, state = state)
}

@Composable
private fun displayCoreEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> {
    val accentSummary = accentColorSummary(state.accentColor)
    val fontSummary = "${(state.fontScale * 100f).roundToInt()}%"
    val wallpaperHasFile = remember(App.settings.feedWallpaperVersion) { FeedWallpaperStore.hasSavedFile() }
    val wallpaperSummary = when {
        !wallpaperHasFile -> "未设置"
        App.settings.feedWallpaperEnabled -> "已开启 · 遮罩 ${(App.settings.feedWallpaperScrimAlpha * 100).roundToInt()}%"
        else -> "已关闭"
    }
    return listOf(
        SettingsEntry(
            id = "dark_mode",
            title = "深色模式",
            keywords = "暗黑 夜间 黑夜 主题 浅色 日间 跟随系统 dark theme night",
        ) { pos ->
            SettingsDropdownRow(
                items = listOf("跟随系统", "浅色", "深色"),
                selectedIndex = state.darkMode.coerceIn(0, 2),
                title = "深色模式",
                modifier = Modifier.testTag("settings_dark"),
                cardListPosition = pos,
                onSelectedIndexChange = {
                    state.darkMode = it
                    App.settings.applyDarkMode(it)
                },
            )
        },
        SettingsEntry(
            id = "pure_black_mode",
            title = "纯黑模式",
            summary = "深色模式下使用纯黑背景",
            keywords = "黑屏 纯黑 黑色 背景 OLED 省电 深色 夜间 pure black amoled",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.pureBlackMode,
                onCheckedChange = {
                    state.pureBlackMode = it
                    App.settings.applyPureBlackMode(it)
                },
                title = "纯黑模式",
                summary = "深色模式下使用纯黑背景",
                modifier = Modifier.testTag("settings_pure_black"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "accent_color",
            title = "强调色",
            summary = accentSummary,
            keywords = "主题色 配色 颜色 色彩 accent color",
        ) { pos ->
            SettingsArrowRow(
                title = "强调色",
                modifier = Modifier.testTag("settings_accent_color"),
                summary = accentSummary,
                endActions = {
                    Box(
                        Modifier
                            .padding(end = 6.dp)
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(COUITheme.colorScheme.primary)
                            .border(1.dp, COUITheme.colorScheme.outline, CircleShape),
                    )
                },
                cardListPosition = pos,
                onClick = { state.pickAccentColor = true },
            )
        },
        SettingsEntry(
            id = "font_scale",
            title = "字号",
            summary = fontSummary,
            keywords = "字体 大小 缩放 font size scale",
        ) { pos ->
            val haptic = LocalHapticFeedback.current
            var draftFontScale by remember { mutableFloatStateOf(state.fontScale.coerceIn(0.7f, 1.5f)) }
            LaunchedEffect(state.fontScale) {
                draftFontScale = state.fontScale.coerceIn(0.7f, 1.5f)
            }
            SliderPreference(
                value = draftFontScale,
                onValueChange = { raw ->
                    val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.7f, 1.5f)
                    if (abs(snapped - draftFontScale) > 0.001f) {
                        draftFontScale = snapped
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                },
                onValueChangeFinished = {
                    val committed = ((draftFontScale * 20f).roundToInt() / 20f).coerceIn(0.7f, 1.5f)
                    draftFontScale = committed
                    if (abs(committed - state.fontScale) > 0.001f) {
                        state.fontScale = committed
                        App.settings.applyFontScale(committed)
                    }
                },
                title = "字号",
                valueText = "${(draftFontScale * 100f).roundToInt()}%",
                valueRange = 0.7f..1.5f,
                steps = 15,
                showKeyPoints = true,
                keyPoints = listOf(1.0f),
                modifier = Modifier.testTag("settings_font"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "me_icon_style",
            title = "「我」页图标样式",
            summary = state.meIconStyle.label,
            keywords = "彩色 单色 主题色 图标 页面样式 icon",
        ) { pos ->
            SettingsDropdownRow(
                items = MeIconStyle.entries.map { it.label },
                selectedIndex = state.meIconStyle.ordinal,
                title = "「我」页图标样式",
                modifier = Modifier.testTag("settings_me_icon_style"),
                cardListPosition = pos,
                onSelectedIndexChange = { index ->
                    val picked = MeIconStyle.entries.getOrElse(index) { MeIconStyle.Colorful }
                    state.meIconStyle = picked
                    App.settings.applyMeIconStyle(picked)
                },
            )
        },
        SettingsEntry(
            id = "profile_header_style",
            title = "个人主页头部样式",
            summary = if (App.settings.selfProfileHeaderStyle == App.settings.profileHeaderStyle) {
                App.settings.profileHeaderStyle.label
            } else {
                "我的 ${App.settings.selfProfileHeaderStyle.label} · 博主 ${App.settings.profileHeaderStyle.label}"
            },
            keywords = "个人主页 头部 样式 布局 头像 统计 关注 居中 预览 profile header",
        ) { pos ->
            val headerStyleSummary = if (App.settings.selfProfileHeaderStyle == App.settings.profileHeaderStyle) {
                App.settings.profileHeaderStyle.label
            } else {
                "我的 ${App.settings.selfProfileHeaderStyle.label} · 博主 ${App.settings.profileHeaderStyle.label}"
            }
            SettingsArrowRow(
                title = "个人主页头部样式",
                summary = headerStyleSummary,
                modifier = Modifier.testTag("settings_profile_header_style"),
                cardListPosition = pos,
                onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.ProfileHeaderStyle)) },
            )
        },
        SettingsEntry(
            id = "blur_effects",
            title = "模糊效果",
            summary = "关闭后顶栏与玻璃面改为纯色",
            keywords = "毛玻璃 高斯 透明 玻璃 省电 blur glass",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.blurEffects,
                onCheckedChange = {
                    state.blurEffects = it
                    App.settings.applyBlurEffects(it)
                },
                title = "模糊效果",
                summary = "关闭后顶栏与玻璃面改为纯色",
                modifier = Modifier.testTag("settings_blur"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "feed_wallpaper",
            title = "自定义背景",
            summary = wallpaperSummary,
            keywords = "壁纸 自定义背景 微博背景 页面背景 主题 图片 模糊 透明度 wallpaper background",
        ) { pos ->
            SettingsArrowRow(
                title = "自定义背景",
                summary = wallpaperSummary,
                modifier = Modifier.testTag("settings_feed_wallpaper"),
                cardListPosition = pos,
                onClick = { nav.push(Route.WallpaperSettings) },
            )
        },
    )
}

@Composable
private fun displayAppearanceSubEntries(
    state: SettingsUiState,
): List<SettingsEntry> = buildList {
    add(
        SettingsEntry(
            id = "allow_landscape",
            title = "宽屏布局",
            summary = "开启后支持横屏与宽屏排版",
            keywords = "宽屏 横屏 允许横屏 旋转 竖屏 双页 分栏 瀑布流 平板 landscape wide rotate",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.allowLandscape,
                onCheckedChange = {
                    state.allowLandscape = it
                    App.settings.applyAllowLandscape(it)
                },
                title = "宽屏布局",
                summary = "开启后支持横屏与宽屏排版",
                modifier = Modifier.testTag("settings_allow_landscape"),
                cardListPosition = pos,
            )
        },
    )
    add(
        SettingsEntry(
            id = "foldable_mode",
            title = "折叠屏模式",
            summary = "外屏竖屏禁用横屏，展开恢复宽屏",
            keywords = "折叠屏 外屏 内屏 展开 宽屏 竖屏 禁用横屏 双屏 foldable fold",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.foldableMode,
                onCheckedChange = {
                    state.foldableMode = it
                    App.settings.applyFoldableMode(it)
                },
                title = "折叠屏模式",
                summary = "外屏竖屏禁用横屏，展开恢复宽屏",
                enabled = state.allowLandscape,
                modifier = Modifier.testTag("settings_foldable_mode"),
                cardListPosition = pos,
            )
        },
    )
    add(
        SettingsEntry(
            id = "landscape_layout_mode",
            title = "宽屏微博页布局",
            summary = when (state.landscapeLayoutMode) {
                LandscapeLayoutMode.Waterfall -> "多列瀑布流，详情左右分栏"
                LandscapeLayoutMode.DualPane -> "左侧列表、右侧正文"
            },
            keywords = "宽屏 横屏 布局 瀑布流 双栏 分栏 平板 landscape wide waterfall dual pane split",
        ) { pos ->
            val modeSummary = when (state.landscapeLayoutMode) {
                LandscapeLayoutMode.Waterfall -> "多列瀑布流，详情左右分栏"
                LandscapeLayoutMode.DualPane -> "左侧列表、右侧正文"
            }
            SettingsDropdownRow(
                items = LandscapeLayoutMode.entries.map { it.label },
                selectedIndex = state.landscapeLayoutMode.ordinal,
                title = "宽屏微博页布局",
                summary = modeSummary,
                enabled = state.allowLandscape,
                modifier = Modifier.testTag("settings_landscape_layout_mode"),
                cardListPosition = pos,
                onSelectedIndexChange = { index ->
                    val picked = LandscapeLayoutMode.entries.getOrElse(index) { LandscapeLayoutMode.Waterfall }
                    state.landscapeLayoutMode = picked
                    App.settings.applyLandscapeLayoutMode(picked)
                },
            )
        },
    )
    val showWaterfallOptions = state.landscapeLayoutMode == LandscapeLayoutMode.Waterfall
    add(
        SettingsEntry(
            id = "landscape_feed_columns",
            title = "宽屏微博页列数",
            summary = "",
            keywords = "宽屏 横屏 瀑布流 列数 双列 三列 四列 排版 网格 columns waterfall grid",
            visible = showWaterfallOptions,
        ) { pos ->
            val columnOptions = remember {
                (MinLandscapeFeedColumns..MaxLandscapeFeedColumns).map { "${it} 列" }
            }
            SettingsDropdownRow(
                items = columnOptions,
                selectedIndex = (state.landscapeFeedColumns - MinLandscapeFeedColumns)
                    .coerceIn(0, columnOptions.lastIndex),
                title = "宽屏微博页列数",
                summary = null,
                enabled = state.allowLandscape,
                modifier = Modifier.testTag("settings_landscape_feed_columns"),
                cardListPosition = pos,
                onSelectedIndexChange = { index ->
                    val cols = MinLandscapeFeedColumns + index
                    state.landscapeFeedColumns = cols
                    App.settings.applyLandscapeFeedColumns(cols)
                },
            )
        },
    )
    add(
        SettingsEntry(
            id = "waterfall_single_pane_other_tabs",
            title = "瀑布流模式「消息」与「我」单栏显示",
            summary = "开启后「消息」与「我」取消双栏，改用全宽单栏",
            keywords = "宽屏 横屏 瀑布流 消息 我 双栏 单栏 分栏 平板 折叠屏 waterfall dual pane single pane messages profile",
            visible = showWaterfallOptions,
        ) { pos ->
            SettingsSwitchRow(
                checked = state.waterfallSinglePaneOtherTabs,
                onCheckedChange = {
                    state.waterfallSinglePaneOtherTabs = it
                    App.settings.applyWaterfallSinglePaneOtherTabs(it)
                },
                title = "瀑布流模式「消息」与「我」单栏显示",
                summary = "开启后「消息」与「我」取消双栏，改用全宽单栏",
                enabled = state.allowLandscape,
                modifier = Modifier.testTag("settings_waterfall_single_pane_other_tabs"),
                cardListPosition = pos,
            )
        },
    )
    add(
        SettingsEntry(
            id = "wide_bottom_bar_always_centered",
            title = "宽屏底栏始终居中",
            summary = "双栏模式下底栏保持全窗居中（聊天与正文页自动避让）",
            keywords = "宽屏 横屏 双栏 底栏 居中 导航栏 平板 折叠屏 wide bottom bar center",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.wideBottomBarAlwaysCentered,
                onCheckedChange = {
                    state.wideBottomBarAlwaysCentered = it
                    App.settings.applyWideBottomBarAlwaysCentered(it)
                },
                title = "宽屏底栏始终居中",
                summary = "双栏模式下底栏保持全窗居中（聊天与正文页自动避让）",
                enabled = state.allowLandscape,
                modifier = Modifier.testTag("settings_wide_bottom_bar_always_centered"),
                cardListPosition = pos,
            )
        },
    )
}

@Composable
private fun displayPinchColumnsSubEntries(
    state: SettingsUiState,
): List<SettingsEntry> = listOf(
    SettingsEntry(
        id = "pinch_zoom_enabled",
        title = "双指缩放列数",
        summary = "在宽屏瀑布流页面使用双指捏合切换列数",
        keywords = "双指 捏合 缩放 列数 瀑布流 手势 pinch zoom columns waterfall",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.pinchZoomEnabled,
            onCheckedChange = {
                state.pinchZoomEnabled = it
                App.settings.applyPinchZoomEnabled(it)
            },
            title = "双指缩放列数",
            summary = "在宽屏瀑布流页面使用双指捏合切换列数",
            enabled = state.allowLandscape,
            modifier = Modifier.testTag("settings_pinch_zoom_enabled"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "pinch_card_reflow_enabled",
        title = "卡片重排",
        summary = "切列时保留卡片位移重排动画；关闭则仅整体缩放淡入",
        keywords = "双指 捏合 缩放 卡片 重排 动画 pinch reflow",
        visible = state.pinchZoomEnabled,
    ) { pos ->
        SettingsSwitchRow(
            checked = state.pinchCardReflowEnabled,
            onCheckedChange = {
                state.pinchCardReflowEnabled = it
                App.settings.applyPinchCardReflowEnabled(it)
            },
            title = "卡片重排",
            summary = "切列时保留卡片位移重排动画；关闭则仅整体缩放淡入",
            enabled = state.allowLandscape,
            modifier = Modifier.testTag("settings_pinch_card_reflow_enabled"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "pinch_step_mode",
        title = "切换模式",
        summary = state.pinchStepMode.summary,
        keywords = "双指 捏合 缩放 切换模式 单次 连续 pinch step mode",
        visible = state.pinchZoomEnabled,
    ) { pos ->
        SettingsDropdownRow(
            items = PinchStepMode.entries.map { it.label },
            selectedIndex = state.pinchStepMode.ordinal,
            title = "切换模式",
            summary = state.pinchStepMode.summary,
            enabled = state.allowLandscape,
            modifier = Modifier.testTag("settings_pinch_step_mode"),
            cardListPosition = pos,
            onSelectedIndexChange = { index ->
                val picked = PinchStepMode.entries.getOrElse(index) { PinchStepMode.OneByOne }
                state.pinchStepMode = picked
                App.settings.applyPinchStepMode(picked)
            },
        )
    },
    SettingsEntry(
        id = "pinch_zoom_sensitivity",
        title = "灵敏度",
        summary = "数值越小越稳，越大切换越快",
        keywords = "双指 捏合 缩放 灵敏度 阈值 pinch sensitivity",
        visible = state.pinchZoomEnabled,
    ) { pos ->
        val haptic = LocalHapticFeedback.current
        var draftSensitivity by remember {
            mutableFloatStateOf(
                state.pinchZoomSensitivity.coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity).toFloat(),
            )
        }
        LaunchedEffect(state.pinchZoomSensitivity) {
            draftSensitivity = state.pinchZoomSensitivity
                .coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity)
                .toFloat()
        }
        SliderPreference(
            value = draftSensitivity,
            onValueChange = { raw ->
                val next = raw.roundToInt().coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity)
                if (next != draftSensitivity.roundToInt()) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                draftSensitivity = raw.coerceIn(MinPinchZoomSensitivity.toFloat(), MaxPinchZoomSensitivity.toFloat())
            },
            onValueChangeFinished = {
                val committed = draftSensitivity.roundToInt().coerceIn(MinPinchZoomSensitivity, MaxPinchZoomSensitivity)
                draftSensitivity = committed.toFloat()
                if (committed != state.pinchZoomSensitivity) {
                    state.pinchZoomSensitivity = committed
                    App.settings.applyPinchZoomSensitivity(committed)
                }
            },
            title = "灵敏度",
            summary = "数值越小越稳，越大切换越快",
            valueText = "${draftSensitivity.roundToInt()}%",
            valueRange = MinPinchZoomSensitivity.toFloat()..MaxPinchZoomSensitivity.toFloat(),
            enabled = state.allowLandscape,
            modifier = Modifier.testTag("settings_pinch_zoom_sensitivity"),
            cardListPosition = pos,
        )
    },
)

@Composable
private fun displayTopBarSubEntries(
    state: SettingsUiState,
): List<SettingsEntry> = listOf(
    SettingsEntry(
        id = "feed_top_bar_style",
        title = "顶栏样式",
        summary = state.feedTopBarStyle.label,
        keywords = "顶栏样式 极简顶栏 顶栏融合 迷你 标准 双行 分段 标签栏 融合 顶栏",
    ) { pos ->
        SettingsDropdownRow(
            items = FeedTopBarStyle.entries.map { it.label },
            selectedIndex = state.feedTopBarStyle.ordinal,
            title = "顶栏样式",
            modifier = Modifier.testTag("settings_feed_top_bar_style"),
            cardListPosition = pos,
            onSelectedIndexChange = { index ->
                val picked = FeedTopBarStyle.entries.getOrElse(index) { FeedTopBarStyle.Default }
                state.feedTopBarStyle = picked
                App.settings.applyFeedTopBarStyle(picked)
            },
        )
    },
    SettingsEntry(
        id = "feed_top_bar_avatar",
        title = "顶栏显示登录头像",
        summary = "点击主页左上角头像可切号",
        keywords = "顶栏 头像 登录 账号 cobo 徽标 个人 avatar",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.feedTopBarAvatar,
            onCheckedChange = {
                state.feedTopBarAvatar = it
                App.settings.applyFeedTopBarAvatar(it)
            },
            title = "顶栏显示登录头像",
            summary = "点击主页左上角头像可切号",
            modifier = Modifier.testTag("settings_feed_top_bar_avatar"),
            cardListPosition = pos,
        )
    },
)

@Composable
private fun displayTabPresentationSubEntries(
    state: SettingsUiState,
): List<SettingsEntry> {
    val tabContent = MessagesTabContent.fromShowNotifications(state.messagesShowNotifications)
    return buildList {
        if (!state.guest) {
            add(
                SettingsEntry(
                    id = "messages_aggregate_page",
                    title = "消息聚合页",
                    summary = "赞、评论、通知与展开的私信聚合在同一页",
                    keywords = "消息 聚合 赞 评论 通知 私信 Share 微博 aggregate hub",
                ) { pos ->
                    SettingsSwitchRow(
                        checked = state.messagesAggregatePage,
                        onCheckedChange = {
                            state.messagesAggregatePage = it
                            App.settings.applyMessagesAggregatePage(it)
                        },
                        title = "消息聚合页",
                        summary = "赞、评论、通知与展开的私信聚合在同一页",
                        modifier = Modifier.testTag("settings_messages_aggregate_page"),
                        cardListPosition = pos,
                    )
                },
            )
            add(
                SettingsEntry(
                    id = "auto_refresh_on_messages_switch",
                    title = "切到消息时自动刷新",
                    summary = "切换到消息页后自动刷新未读与列表",
                    keywords = "消息 切换 自动刷新 refresh messages",
                ) { pos ->
                    SettingsSwitchRow(
                        checked = state.autoRefreshOnMessagesSwitch,
                        onCheckedChange = {
                            state.autoRefreshOnMessagesSwitch = it
                            App.settings.applyAutoRefreshOnMessagesSwitch(it)
                        },
                        title = "切到消息时自动刷新",
                        summary = "切换到消息页后自动刷新未读与列表",
                        modifier = Modifier.testTag("settings_auto_refresh_on_messages_switch"),
                        cardListPosition = pos,
                    )
                },
            )
            add(
                SettingsEntry(
                    id = "messages_tab_content",
                    title = "底栏「消息」显示内容",
                    summary = if (state.messagesAggregatePage) "已开启消息聚合页" else tabContent.label,
                    keywords = "消息 通知 私信 底栏 显示 直接 切换 messages notifications",
                ) { pos ->
                    SettingsDropdownRow(
                        items = MessagesTabContent.entries.map { it.label },
                        selectedIndex = tabContent.ordinal,
                        title = "底栏「消息」显示内容",
                        summary = if (state.messagesAggregatePage) "关闭消息聚合页后生效" else null,
                        enabled = !state.messagesAggregatePage,
                        modifier = Modifier.testTag("settings_messages_tab_content"),
                        cardListPosition = pos,
                        onSelectedIndexChange = { index ->
                            val picked = MessagesTabContent.entries.getOrElse(index) {
                                MessagesTabContent.DirectMessages
                            } == MessagesTabContent.Notifications
                            App.settings.applyMessagesShowNotifications(picked)
                            state.messagesShowNotifications = picked
                        },
                    )
                },
            )
        }
        add(
            SettingsEntry(
                id = "profile_tab_avatar",
                title = "底栏「我」显示头像",
                keywords = "头像 底栏 个人 avatar",
            ) { pos ->
                SettingsSwitchRow(
                    checked = state.profileTabAvatar,
                    onCheckedChange = {
                        state.profileTabAvatar = it
                        App.settings.applyProfileTabAvatar(it)
                    },
                    title = "底栏「我」显示头像",
                    modifier = Modifier.testTag("settings_profile_tab_avatar"),
                    cardListPosition = pos,
                )
            },
        )
        add(
            SettingsEntry(
                id = "quick_switch_account",
                title = "长按「我」切换账号",
                keywords = "快捷 切号 多账号 switch account",
            ) { pos ->
                SettingsSwitchRow(
                    checked = state.quickSwitchAccount,
                    onCheckedChange = {
                        state.quickSwitchAccount = it
                        App.settings.applyQuickSwitchAccount(it)
                    },
                    title = "长按「我」切换账号",
                    modifier = Modifier.testTag("settings_quick_switch_account"),
                    cardListPosition = pos,
                )
            },
        )
        add(
            SettingsEntry(
                id = "profile_show_statuses",
                title = "「我」页展示我的微博",
                summary = "关闭时展示互动与设置入口",
                keywords = "个人主页 互动中心 设置入口 布局 profile",
            ) { pos ->
                SettingsSwitchRow(
                    checked = state.profileShowStatuses,
                    onCheckedChange = {
                        state.profileShowStatuses = it
                        App.settings.applyProfileShowStatuses(it)
                    },
                    title = "「我」页展示我的微博",
                    summary = "关闭时展示互动与设置入口",
                    modifier = Modifier.testTag("settings_profile_show_statuses"),
                    cardListPosition = pos,
                )
            },
        )
    }
}

@Composable
private fun displayBarsSubSections(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsGroupSection> = listOf(
    SettingsGroupSection(
        key = "bars_top",
        title = "顶栏",
        entries = displayTopBarSubEntries(state = state),
        group = SettingsGroup.Display,
    ),
    SettingsGroupSection(
        key = "bars_bottom",
        title = "底栏与融合球",
        entries = displayBarsSubEntries(nav = nav, state = state),
        group = SettingsGroup.Display,
    ),
    SettingsGroupSection(
        key = "bars_tab_presentation",
        title = "标签页展示",
        entries = displayTabPresentationSubEntries(state = state),
        group = SettingsGroup.Display,
    ),
)

@Composable
private fun displayFusionBallSubEntries(): List<SettingsEntry> = listOf(
    SettingsEntry(
        id = "show_home_bottom_left_ball",
        title = "首页左下角融合球",
        summary = "关闭后隐藏左侧快捷圆钮",
        keywords = "底栏 左下角 融合球 刷新 左侧 圆钮 隐藏 显示 关闭 首页 home bottom left ball",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.showHomeBottomLeftBall,
            onCheckedChange = { App.settings.applyShowHomeBottomLeftBall(it) },
            title = "首页左下角融合球",
            summary = "关闭后隐藏左侧快捷圆钮",
            modifier = Modifier.testTag("settings_show_home_bottom_left_ball"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "show_messages_bottom_left_ball",
        title = "消息页左下角融合球",
        summary = "关闭后隐藏更多菜单圆钮",
        keywords = "底栏 左下角 融合球 消息页 更多 左侧 圆钮 隐藏 显示 关闭 messages bottom left ball",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.showMessagesBottomLeftBall,
            onCheckedChange = { App.settings.applyShowMessagesBottomLeftBall(it) },
            title = "消息页左下角融合球",
            summary = "关闭后隐藏更多菜单圆钮",
            modifier = Modifier.testTag("settings_show_messages_bottom_left_ball"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "always_show_bottom_end_ball",
        title = "始终显示右下角融合球",
        summary = "通知页与「我」页也保留发微博球",
        keywords = "底栏 右下角 融合球 发微博 始终显示 常驻 不收起 bottom end ball",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.alwaysShowBottomEndBall,
            onCheckedChange = { App.settings.applyAlwaysShowBottomEndBall(it) },
            title = "始终显示右下角融合球",
            summary = "通知页与「我」页也保留发微博球",
            modifier = Modifier.testTag("settings_always_show_bottom_end_ball"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "profile_bottom_left_search",
        title = "「我」页左下角快捷搜索融合球",
        summary = "点击快速搜索设置项",
        keywords = "底栏 左下角 融合球 我页 快捷搜索 设置搜索 profile search ball",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.profileBottomLeftSearch,
            onCheckedChange = { App.settings.applyProfileBottomLeftSearch(it) },
            title = "「我」页左下角快捷搜索融合球",
            summary = "点击快速搜索设置项",
            modifier = Modifier.testTag("settings_profile_bottom_left_search"),
            cardListPosition = pos,
        )
    },
)

@Composable
private fun displayBarsSubEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> {
    val bottomOrderSummary = BottomBarItem.summary(App.settings.bottomBarOrder)
    return listOf(
        SettingsEntry(
            id = "bottom_bar_order",
            title = "底栏自定义",
            summary = bottomOrderSummary,
            keywords = "底栏 顺序 内容 自定义 定制 设置 导航 调整 排序 交换 消息 微博 我 发微博 加号 搜索 收藏夹 稍后再看 历史 赞过 草稿 通知 热搜 超话 附近 账号 bottom bar order",
        ) { pos ->
            SettingsArrowRow(
                title = "底栏自定义",
                modifier = Modifier.testTag("settings_bottom_bar_order"),
                summary = bottomOrderSummary,
                cardListPosition = pos,
                onClick = { nav.push(Route.BottomBarOrderSettings) },
            )
        },
        SettingsEntry(
            id = "sub_fusion_ball_settings",
            title = SettingsSubPage.FusionBallSettings.title,
            summary = "控制首页、消息页与「我」页融合球显示",
            keywords = "融合球 融合球设置 左下角 右下角 消息页 更多 快捷搜索 圆钮 显示 隐藏 fusion ball",
        ) { pos ->
            SettingsArrowRow(
                title = SettingsSubPage.FusionBallSettings.title,
                modifier = Modifier.testTag("settings_sub_fusion_ball"),
                summary = "控制首页、消息页与「我」页融合球显示",
                cardListPosition = pos,
                onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.FusionBallSettings)) },
            )
        },
        SettingsEntry(
            id = "bottom_left_action",
            title = "底栏左下角按钮",
            summary = App.settings.bottomLeftAction.label,
            keywords = "底部 悬浮栏 快捷 按钮 搜索 刷新 bottom",
        ) { pos ->
            SettingsDropdownRow(
                items = BottomLeftAction.entries.map { it.label },
                selectedIndex = App.settings.bottomLeftAction.ordinal,
                title = "底栏左下角按钮",
                modifier = Modifier.testTag("settings_bottom_left_action"),
                cardListPosition = pos,
                onSelectedIndexChange = { index ->
                    val picked = BottomLeftAction.entries.getOrElse(index) { BottomLeftAction.Refresh }
                    App.settings.applyBottomLeftAction(picked)
                },
            )
        },
        SettingsEntry(
            id = "auto_hide_floating_bars",
            title = "滑动自动隐藏浮动栏",
            summary = "下滑收起顶栏与底栏，上滑恢复",
            keywords = "顶栏 底栏 工具栏 沉浸 隐藏 收起 float bar",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.autoHideFloatingBars,
                onCheckedChange = {
                    state.autoHideFloatingBars = it
                    App.settings.applyAutoHideFloatingBars(it)
                },
                title = "滑动自动隐藏浮动栏",
                summary = "下滑收起顶栏与底栏，上滑恢复",
                modifier = Modifier.testTag("settings_auto_hide_floating_bars"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "feed_tab_tap_to_top_and_return",
            title = "底栏「微博」点击行为",
            summary = state.feedTabTapAction.label,
            keywords = "底栏 微博 按钮 单击 双击 回顶 返回 原位置 刷新 自定义 feed tab top return refresh",
        ) { pos ->
            SettingsDropdownRow(
                items = FeedTabTapAction.entries.map { it.label },
                selectedIndex = state.feedTabTapAction.ordinal,
                title = "底栏「微博」点击行为",
                modifier = Modifier.testTag("settings_feed_tab_tap_to_top_and_return"),
                cardListPosition = pos,
                onSelectedIndexChange = { index ->
                    val picked = FeedTabTapAction.entries.getOrElse(index) { FeedTabTapAction.DoubleTapRefresh }
                    state.feedTabTapAction = picked
                    App.settings.applyFeedTabTapAction(picked)
                },
            )
        },
    )
}

@Composable
private fun displayGesturesSubEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> {
    val predictiveSummary = "${if (App.settings.predictiveBack) "已开启" else "已关闭"} · ${App.settings.predictiveBackBackdropStyle.label}"
    return listOf(
        SettingsEntry(
            id = "predictive_back",
            title = "预测性返回手势设置",
            summary = predictiveSummary,
            keywords = "侧滑 返回 手势 轨迹 模糊 阴影 压暗 遮罩 跟手 背景过渡 底层 COUI 风格 predictive back gesture scrim blur",
        ) { pos ->
            SettingsArrowRow(
                title = "预测性返回手势设置",
                summary = predictiveSummary,
                modifier = Modifier.testTag("settings_predictive_back_entry"),
                cardListPosition = pos,
                onClick = { nav.push(Route.PredictiveBackSettings) },
            )
        },
        SettingsEntry(
            id = "animation_speed",
            title = "动画速度",
            summary = App.settings.animationSpeed.label,
            keywords = "快慢 动效 展开 切换 速度 animation speed",
        ) { pos ->
            SettingsDropdownRow(
                items = AnimationSpeed.entries.map { it.label },
                selectedIndex = App.settings.animationSpeed.ordinal,
                title = "动画速度",
                modifier = Modifier.testTag("settings_animation_speed"),
                cardListPosition = pos,
                onSelectedIndexChange = { index ->
                    val picked = AnimationSpeed.entries.getOrElse(index) { AnimationSpeed.Standard }
                    App.settings.applyAnimationSpeed(picked)
                },
            )
        },
        SettingsEntry(
            id = "search_panel_animation",
            title = "搜索面板动画",
            summary = state.searchPanelAnimation.label,
            keywords = "搜索 弹出 动效 样式 search animation",
        ) { pos ->
            SettingsDropdownRow(
                items = SearchPanelAnimation.entries.map { it.label },
                selectedIndex = state.searchPanelAnimation.ordinal,
                title = "搜索面板动画",
                modifier = Modifier.testTag("settings_search_panel_anim"),
                cardListPosition = pos,
                onSelectedIndexChange = { index ->
                    val picked = SearchPanelAnimation.entries.getOrElse(index) { SearchPanelAnimation.Fade }
                    App.settings.applySearchPanelAnimation(picked)
                    state.searchPanelAnimation = picked
                },
            )
        },
    )
}

@Composable
private fun mediaTopBarEntries(
    nav: NavState,
): List<SettingsEntry> = listOf(
    SettingsEntry(
        id = "media_top_bar",
        title = "媒体顶栏",
        summary = "视频 ${App.settings.videoTopBarButtons.size} 项 · 看图 ${App.settings.imageTopBarButtons.size} 项",
        keywords = "媒体顶栏 视频顶栏 顶栏 按钮 排序 视频 看图 原图 保存 分享 小窗 画中画 下载 浏览器 topbar",
    ) { pos ->
        SettingsArrowRow(
            title = "媒体顶栏",
            modifier = Modifier.testTag("settings_media_top_bar"),
            summary = "视频 ${App.settings.videoTopBarButtons.size} 项 · 看图 ${App.settings.imageTopBarButtons.size} 项",
            cardListPosition = pos,
            onClick = { nav.push(Route.MediaTopBarSettings) },
        )
    },
)

@Composable
private fun mediaImageEntries(
    state: SettingsUiState,
): List<SettingsEntry> = listOf(
    SettingsEntry(
        id = "no_image_mode",
        title = "无图浏览模式",
        summary = "信息流隐藏配图，点进详情正常加载",
        keywords = "无图 省流 浏览 模式 图片 视频 封面 媒体 no image data saver",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.noImageMode,
            onCheckedChange = { App.settings.applyNoImageMode(it) },
            title = "无图浏览模式",
            summary = "信息流隐藏配图，点进详情正常加载",
            modifier = Modifier.testTag("settings_no_image_mode"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "image_browse_quality",
        title = "浏览图片画质选择",
        summary = state.imageBrowseQuality.label,
        keywords = "浏览图片 画质 原图 高清 缩略图 流量 省流 看图 image quality",
    ) { pos ->
        SettingsDropdownRow(
            items = ImageBrowseQuality.entries.map { it.label },
            selectedIndex = state.imageBrowseQuality.ordinal,
            title = "浏览图片画质选择",
            modifier = Modifier.testTag("settings_image_browse_quality"),
            cardListPosition = pos,
            onSelectedIndexChange = { index ->
                val picked = ImageBrowseQuality.entries.getOrElse(index) { ImageBrowseQuality.Default }
                state.imageBrowseQuality = picked
                App.settings.applyImageBrowseQuality(picked)
            },
        )
    },
    SettingsEntry(
        id = "single_image_square_crop",
        title = "单图裁剪为正方形",
        keywords = "单图 裁剪 正方形 四宫格 方图 缩略图 尺寸 图片 single image square crop",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.singleImageSquareCrop,
            onCheckedChange = { App.settings.applySingleImageSquareCrop(it) },
            title = "单图裁剪为正方形",
            modifier = Modifier.testTag("settings_single_image_square_crop"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "over_nine_image_display_mode",
        title = "超过 9 张图片显示方式",
        summary = state.overNineImageDisplayMode.label,
        keywords = "超过9张 九图 超九图 多图 折叠 展开 蒙版 剩余数量 图片 over nine multi image",
    ) { pos ->
        SettingsDropdownRow(
            items = OverNineImageDisplayMode.entries.map { it.label },
            selectedIndex = state.overNineImageDisplayMode.ordinal,
            title = "超过 9 张图片显示方式",
            modifier = Modifier.testTag("settings_over_nine_image_display_mode"),
            cardListPosition = pos,
            onSelectedIndexChange = { index ->
                val picked = OverNineImageDisplayMode.entries.getOrElse(index) { OverNineImageDisplayMode.CollapseNine }
                state.overNineImageDisplayMode = picked
                App.settings.applyOverNineImageDisplayMode(picked)
            },
        )
    },
    SettingsEntry(
        id = "retweet_image_compact",
        title = "转发图片显示压缩",
        summary = "转发配图按九宫格缩略图显示",
        keywords = "转发 图片 压缩 缩略图 九宫格 尺寸 缩小 retweet image compact",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.retweetImageCompact,
            onCheckedChange = { App.settings.applyRetweetImageCompact(it) },
            title = "转发图片显示压缩",
            summary = "转发配图按九宫格缩略图显示",
            modifier = Modifier.testTag("settings_retweet_image_compact"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "live_photo_auto_play",
        title = "实况图自动播放",
        summary = "进入时自动播一次，长按可重播",
        keywords = "实况 动态图 播放 live photo livephoto",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.livePhotoAutoPlay,
            onCheckedChange = { App.settings.applyLivePhotoAutoPlay(it) },
            title = "实况图自动播放",
            summary = "进入时自动播一次，长按可重播",
            modifier = Modifier.testTag("settings_live_photo_auto_play"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "live_photo_sound",
        title = "实况图播放声音",
        keywords = "实况 静音 音频 音量 声音 live photo sound",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.livePhotoSound,
            onCheckedChange = { App.settings.applyLivePhotoSound(it) },
            title = "实况图播放声音",
            modifier = Modifier.testTag("settings_live_photo_sound"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "gif_auto_play",
        title = "自动播放 GIF",
        summary = "开启后在微博正文与评论区自动播放动图，关闭可减少卡顿",
        keywords = "gif 动图 自动播放 卡顿 流畅 省流量",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.gifAutoPlay,
            onCheckedChange = { App.settings.applyGifAutoPlay(it) },
            title = "自动播放 GIF",
            summary = "开启后在微博正文与评论区自动播放动图，关闭可减少卡顿",
            modifier = Modifier.testTag("settings_gif_auto_play"),
            cardListPosition = pos,
        )
    },
)

@Composable
private fun mediaVideoEntries(
    state: SettingsUiState,
): List<SettingsEntry> = listOf(
    SettingsEntry(
        id = "video_default_quality",
        title = "视频默认清晰度",
        summary = state.videoDefaultQuality.label,
        keywords = "视频 默认 清晰度 画质 自动 原画 高清 标清 1080p 720p 网络 video quality",
    ) { pos ->
        SettingsDropdownRow(
            items = VideoDefaultQuality.entries.map { it.label },
            selectedIndex = state.videoDefaultQuality.ordinal,
            title = "视频默认清晰度",
            summary = "自动模式在 Wi-Fi 下优先最高画质",
            modifier = Modifier.testTag("settings_video_default_quality"),
            cardListPosition = pos,
            onSelectedIndexChange = { index ->
                val picked = VideoDefaultQuality.entries.getOrElse(index) { VideoDefaultQuality.Auto }
                state.videoDefaultQuality = picked
                App.settings.applyVideoDefaultQuality(picked)
            },
        )
    },
    SettingsEntry(
        id = "feed_video_auto_play",
        title = "信息流视频自动播放",
        summary = "仅 Wi-Fi 下静音预览",
        keywords = "视频 自动播放 静音 wifi 预览 video autoplay",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.feedVideoAutoPlay,
            onCheckedChange = { App.settings.applyFeedVideoAutoPlay(it) },
            title = "信息流视频自动播放",
            summary = "仅 Wi-Fi 下静音预览",
            modifier = Modifier.testTag("settings_feed_video_auto_play"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "video_auto_float_on_back",
        title = "视频播放时返回自动悬浮",
        summary = "返回进小窗，切后台进画中画",
        keywords = "小窗 画中画 悬浮窗 后台 播放 video pip",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.videoAutoFloatOnBack,
            onCheckedChange = { App.settings.applyVideoAutoFloatOnBack(it) },
            title = "视频播放时返回自动悬浮",
            summary = "返回进小窗，切后台进画中画",
            modifier = Modifier.testTag("settings_video_auto_float_on_back"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "video_complete_action",
        title = "视频播完后",
        summary = state.videoCompleteAction.label,
        keywords = "播放结束 自动关闭 退出 循环播放 什么都不做 video loop complete",
    ) { pos ->
        SettingsDropdownRow(
            items = VideoCompleteAction.entries.map { it.label },
            selectedIndex = state.videoCompleteAction.ordinal,
            title = "视频播完后",
            modifier = Modifier.testTag("settings_video_auto_close_on_complete"),
            cardListPosition = pos,
            onSelectedIndexChange = { index ->
                val picked = VideoCompleteAction.entries.getOrElse(index) { VideoCompleteAction.Exit }
                state.videoCompleteAction = picked
                App.settings.applyVideoCompleteAction(picked)
            },
        )
    },
    SettingsEntry(
        id = "video_center_swipe_actions",
        title = "视频中区滑动手势",
        summary = "上滑小窗/画中画，下滑关闭",
        keywords = "小窗 画中画 上滑 下滑 手势 video pip gesture",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.videoCenterSwipeActions,
            onCheckedChange = { App.settings.applyVideoCenterSwipeActions(it) },
            title = "视频中区滑动手势",
            summary = "上滑小窗/画中画，下滑关闭",
            modifier = Modifier.testTag("settings_video_center_swipe_actions"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "video_disable_double_tap_seek",
        title = "关闭双击快进快退",
        summary = "双击视频任意区域仅暂停或播放",
        keywords = "视频 双击 快进 快退 暂停 播放 5秒 误触 关闭 禁用 手势 video double tap seek pause",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.videoDisableDoubleTapSeek,
            onCheckedChange = { App.settings.applyVideoDisableDoubleTapSeek(it) },
            title = "关闭双击快进快退",
            summary = "双击视频任意区域仅暂停或播放",
            modifier = Modifier.testTag("settings_video_disable_double_tap_seek"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "video_hide_seek_buttons",
        title = "隐藏快进/快退按钮",
        summary = "隐藏播放器底栏的 -5s 与 +5s 按钮",
        keywords = "视频 隐藏 快进 快退 -5s +5s 按钮 误触 暂停 播放 控制栏 video seek buttons",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.videoHideSeekButtons,
            onCheckedChange = { App.settings.applyVideoHideSeekButtons(it) },
            title = "隐藏快进/快退按钮",
            summary = "隐藏播放器底栏的 -5s 与 +5s 按钮",
            modifier = Modifier.testTag("settings_video_hide_seek_buttons"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "video_gesture_haptic",
        title = "亮度与音量滑动震动",
        summary = "滑动调节亮度或音量时震动反馈",
        keywords = "震动 触觉 反馈 亮度 音量 滑动 手势 视频 haptic vibrate",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.videoGestureHaptic,
            onCheckedChange = { App.settings.applyVideoGestureHaptic(it) },
            title = "亮度与音量滑动震动",
            summary = "滑动调节亮度或音量时震动反馈",
            modifier = Modifier.testTag("settings_video_gesture_haptic"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "video_rotate_controls_on_landscape",
        title = "横屏切换时带着控件一起旋转",
        summary = "关闭后切横屏时自动收起控件",
        keywords = "横屏 竖屏 旋转 控件 控制栏 随画面 video rotate controls landscape",
    ) { pos ->
        SettingsSwitchRow(
            checked = App.settings.videoRotateControlsOnLandscape,
            onCheckedChange = { App.settings.applyVideoRotateControlsOnLandscape(it) },
            title = "横屏切换时带着控件一起旋转",
            summary = "关闭后切横屏时自动收起控件",
            modifier = Modifier.testTag("settings_video_rotate_controls_on_landscape"),
            cardListPosition = pos,
        )
    },
)

@Composable
private fun mediaOverviewSections(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsGroupSection> = listOf(
    SettingsGroupSection(
        key = "media_top_bar",
        title = "顶栏",
        entries = mediaTopBarEntries(nav = nav),
        group = SettingsGroup.Media,
    ),
    SettingsGroupSection(
        key = "media_images",
        title = "图片",
        entries = mediaImageEntries(state = state),
        group = SettingsGroup.Media,
    ),
    SettingsGroupSection(
        key = "media_videos",
        title = "视频",
        entries = mediaVideoEntries(state = state),
        group = SettingsGroup.Media,
    ),
)

@Composable
private fun mediaAllSearchableEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> =
    mediaTopBarEntries(nav = nav) +
        mediaImageEntries(state = state) +
        mediaVideoEntries(state = state)

@Composable
private fun displayLinkOpenEntries(
    state: SettingsUiState,
): List<SettingsEntry> = listOf(
    SettingsEntry(
        id = "in_app_browser",
        title = "使用内置浏览器打开外部网页",
        keywords = "外链 网页 浏览器 系统浏览器 web browser",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.inAppBrowser,
            onCheckedChange = {
                state.inAppBrowser = it
                App.settings.applyInAppBrowser(it)
            },
            title = "使用内置浏览器打开外部网页",
            modifier = Modifier.testTag("settings_in_app_browser"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "clipboard_link_detect",
        title = "识别剪贴板微博链接",
        keywords = "剪贴板 链接 自动识别 跳转 复制 clipboard",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.clipboardLinkDetect,
            onCheckedChange = {
                state.clipboardLinkDetect = it
                App.settings.applyClipboardLinkDetect(it)
                if (!it) App.dismissClipboardLink()
            },
            title = "识别剪贴板微博链接",
            modifier = Modifier.testTag("settings_clipboard_link_detect"),
            cardListPosition = pos,
        )
    },
)

@Composable
private fun displayOverviewSections(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsGroupSection> {
    val wideModeSummary = when {
        !state.allowLandscape -> "已关闭"
        state.foldableMode -> "折叠屏模式 · ${state.landscapeLayoutMode.label}"
        else -> state.landscapeLayoutMode.label
    }
    val visualEntries = displayCoreEntries(nav, state) + SettingsEntry(
        id = "sub_appearance_layout",
        title = SettingsSubPage.AppearanceLayout.title,
        summary = wideModeSummary,
        keywords = "宽屏 横屏 折叠屏 布局 瀑布流 双栏 分栏 平板 wide landscape foldable",
    ) { pos ->
        SettingsArrowRow(
            title = SettingsSubPage.AppearanceLayout.title,
            summary = wideModeSummary,
            modifier = Modifier.testTag("settings_sub_appearance_layout"),
            cardListPosition = pos,
            onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.AppearanceLayout)) },
        )
    }
    val navAndGestureEntries = listOf(
        SettingsEntry(
            id = "sub_bars_navigation",
            title = SettingsSubPage.BarsAndNavigation.title,
            summary = "顶栏、底栏、融合球与标签页",
            keywords = "顶栏 底栏 导航 融合球 浮动栏 回顶 头像 切号",
        ) { pos ->
            SettingsArrowRow(
                title = SettingsSubPage.BarsAndNavigation.title,
                summary = "顶栏、底栏、融合球与标签页",
                modifier = Modifier.testTag("settings_sub_bars_navigation"),
                cardListPosition = pos,
                onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.BarsAndNavigation)) },
            )
        },
        SettingsEntry(
            id = "sub_gestures_motion",
            title = SettingsSubPage.GesturesAndMotion.title,
            summary = "预测性返回与动画速度",
            keywords = "手势 返回 动画 速度 搜索",
        ) { pos ->
            SettingsArrowRow(
                title = SettingsSubPage.GesturesAndMotion.title,
                summary = "预测性返回与动画速度",
                modifier = Modifier.testTag("settings_sub_gestures_motion"),
                cardListPosition = pos,
                onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.GesturesAndMotion)) },
            )
        },
        anywhereOverviewEntry(nav),
    )

    return listOf(
        SettingsGroupSection(
            key = "display_visual",
            title = "外观",
            entries = visualEntries,
            group = SettingsGroup.Display,
        ),
        SettingsGroupSection(
            key = "display_nav_gesture",
            title = "栏位与手势",
            entries = navAndGestureEntries,
            group = SettingsGroup.Display,
        ),
        SettingsGroupSection(
            key = "display_links",
            title = "链接打开",
            entries = displayLinkOpenEntries(state),
            group = SettingsGroup.Display,
        ),
    )
}

@Composable
private fun anywhereOverviewEntry(nav: NavState): SettingsEntry {
    val enabled = App.settings.anywhereEnabled
    val rulesCount = App.settings.anywhereRules.count { it.enabled }
    val summaryText = if (enabled) {
        if (rulesCount > 0) "已开启 · $rulesCount 条规则生效"
        else "已开启 · 暂无生效规则"
    } else {
        "自定义融合球与快捷动作"
    }
    return SettingsEntry(
        id = "anywhere",
        title = "Anywhere",
        summary = summaryText,
        keywords = "Anywhere anywhere 融合球 触发 动作 快捷 超话 签到 二级页面 三级页面",
    ) { pos ->
        SettingsArrowRow(
            title = "Anywhere",
            summary = summaryText,
            modifier = Modifier.testTag("settings_anywhere"),
            endActions = {
                Switch(
                    checked = App.settings.anywhereEnabled,
                    onCheckedChange = { App.settings.applyAnywhereEnabled(it) },
                )
            },
            cardListPosition = pos,
            onClick = { nav.push(Route.AnywhereSettings) },
        )
    }
}

@Composable
private fun displayAllSearchableEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> =
    displayCoreEntries(nav, state) +
        SettingsEntry(
            id = "profile_cover_carousel",
            title = "多封面自动轮播",
            summary = "个人主页及博主主页有多张封面时自动切换；需客户端登录，网页登录下可能仅返回 1 张封面",
            keywords = "封面 多封面 轮播 自动轮播 个人主页 博主主页 背景 cover carousel",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.profileCoverCarousel,
                onCheckedChange = {
                    state.profileCoverCarousel = it
                    App.settings.applyProfileCoverCarousel(it)
                },
                title = "多封面自动轮播",
                summary = "个人主页及博主主页有多张封面时自动切换；需客户端登录，网页登录下可能仅返回 1 张封面",
                modifier = Modifier.testTag("settings_profile_cover_carousel"),
                cardListPosition = pos,
            )
        } +
        displayAppearanceSubEntries(state) +
        displayPinchColumnsSubEntries(state) +
        displayTopBarSubEntries(state) +
        displayBarsSubEntries(nav, state) +
        displayFusionBallSubEntries() +
        displayTabPresentationSubEntries(state) +
        displayGesturesSubEntries(nav, state) +
        anywhereOverviewEntry(nav) +
        displayLinkOpenEntries(state)

@Composable
private fun feedTabsSubEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> = listOf(
    SettingsEntry(
        id = "feed_left_tab",
        title = "微博左侧栏",
        summary = state.feedLeftTab.label,
        keywords = "主页 分栏 顶栏 标签 关注 推荐 好友圈 tab",
    ) { pos ->
        SettingsArrowRow(
            title = "微博左侧栏",
            modifier = Modifier.testTag("settings_feed_left_tab"),
            summary = state.feedLeftTab.label,
            cardListPosition = pos,
            onClick = { state.pickFeedLeft = true },
        )
    },
    SettingsEntry(
        id = "feed_center_tab",
        title = "微博中间栏",
        summary = state.feedCenterTab.label,
        keywords = "主页 分栏 顶栏 标签 关注 推荐 全部 tab",
    ) { pos ->
        SettingsArrowRow(
            title = "微博中间栏",
            modifier = Modifier.testTag("settings_feed_center_tab"),
            summary = state.feedCenterTab.label,
            cardListPosition = pos,
            onClick = { state.pickFeedCenter = true },
        )
    },
    SettingsEntry(
        id = "center_menu_items",
        title = "编辑中间栏列表",
        summary = formatCenterMenuSummary(),
        keywords = "中间栏 列表 编辑 分组 删除 隐藏 排序 全部 好友圈 推荐 本地关注 原创 特别关注 悄悄关注 收藏 附近 center menu",
    ) { pos ->
        SettingsArrowRow(
            title = "编辑中间栏列表",
            modifier = Modifier.testTag("settings_center_menu_items"),
            summary = formatCenterMenuSummary(),
            cardListPosition = pos,
            onClick = { nav.push(Route.CenterMenuSettings) },
        )
    },
    SettingsEntry(
        id = "feed_right_tab",
        title = "微博右侧栏",
        summary = state.feedRightTab.label,
        keywords = "主页 分栏 顶栏 标签 关注 推荐 附近 tab",
    ) { pos ->
        SettingsArrowRow(
            title = "微博右侧栏",
            modifier = Modifier.testTag("settings_feed_right_tab"),
            summary = state.feedRightTab.label,
            cardListPosition = pos,
            onClick = { state.pickFeedRight = true },
        )
    },
    SettingsEntry(
        id = "collapse_follow_groups",
        title = "收纳关注分组",
        summary = "收进中间栏二级菜单",
        keywords = "分组 折叠 二级菜单 菜单 group",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.collapseFollowGroups,
            onCheckedChange = {
                state.collapseFollowGroups = it
                App.settings.applyCollapseFollowGroups(it)
            },
            title = "收纳关注分组",
            summary = "收进中间栏二级菜单",
            modifier = Modifier.testTag("settings_collapse_follow_groups"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "auto_refresh_on_group_switch",
        title = "切换分组自动刷新",
        summary = "关闭后仅在无内容时加载",
        keywords = "分组 切换 自动刷新 刷新 菜单 group refresh",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.autoRefreshOnGroupSwitch,
            onCheckedChange = {
                state.autoRefreshOnGroupSwitch = it
                App.settings.applyAutoRefreshOnGroupSwitch(it)
            },
            title = "切换分组自动刷新",
            summary = "关闭后仅在无内容时加载",
            modifier = Modifier.testTag("settings_auto_refresh_on_group_switch"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "show_feed_center_arrow",
        title = "显示中间栏箭头",
        keywords = "中间栏 箭头 图标 下拉 筛选 arrow",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.showFeedCenterArrow,
            onCheckedChange = {
                state.showFeedCenterArrow = it
                App.settings.applyShowFeedCenterArrow(it)
            },
            title = "显示中间栏箭头",
            modifier = Modifier.testTag("settings_show_feed_center_arrow"),
            cardListPosition = pos,
        )
    },
)

@Composable
private fun feedCardAppearanceSubEntries(
    state: SettingsUiState,
): List<SettingsEntry> {
    return listOf(
        SettingsEntry(
            id = "feed_card_frame",
            title = "首页卡片外框",
            summary = "关闭后去掉卡片底色与圆角",
            keywords = "卡片 边框 圆角 扁平 对齐 card frame",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.feedCardFrame,
                onCheckedChange = {
                    state.feedCardFrame = it
                    App.settings.applyFeedCardFrame(it)
                },
                title = "首页卡片外框",
                summary = "关闭后去掉卡片底色与圆角",
                modifier = Modifier.testTag("settings_feed_card_frame"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "detail_card_frame",
            title = "详情页卡片外框",
            summary = "关闭后去掉主贴与热评外框",
            keywords = "正文 评论 边框 圆角 扁平 card frame",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.detailCardFrame,
                onCheckedChange = {
                    state.detailCardFrame = it
                    App.settings.applyDetailCardFrame(it)
                },
                title = "详情页卡片外框",
                summary = "关闭后去掉主贴与热评外框",
                modifier = Modifier.testTag("settings_detail_card_frame"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "fold_long_text",
            title = "长文折叠",
            summary = "长微博与较长简介默认折叠",
            keywords = "展开全文 收纳 截断 简介 超话 话题 fold long text",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.foldLongText,
                onCheckedChange = {
                    state.foldLongText = it
                    App.settings.applyFoldLongText(it)
                },
                title = "长文折叠",
                summary = "长微博与较长简介默认折叠",
                modifier = Modifier.testTag("settings_fold_long_text"),
                cardListPosition = pos,
            )
        },
    )
}

@Composable
private fun feedCardActionSubEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> {
    return listOf(
        SettingsEntry(
            id = "status_long_press_more_menu",
            title = "长按微博弹出更多菜单",
            summary = "关闭后长按直接复制链接",
            keywords = "长按 卡片 更多 菜单 复制 链接 long press menu copy",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.statusLongPressMoreMenu,
                onCheckedChange = {
                    state.statusLongPressMoreMenu = it
                    App.settings.applyStatusLongPressMoreMenu(it)
                },
                title = "长按微博弹出更多菜单",
                summary = "关闭后长按直接复制链接",
                modifier = Modifier.testTag("settings_status_long_press_more_menu"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "link_long_press_copy",
            title = "长按链接复制",
            summary = "关闭后长按话题、@用户和链接不再复制",
            keywords = "长按 链接 话题 用户 艾特 复制 误触 link topic mention copy",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.linkLongPressCopy,
                onCheckedChange = {
                    state.linkLongPressCopy = it
                    App.settings.applyLinkLongPressCopy(it)
                },
                title = "长按链接复制",
                summary = "关闭后长按话题、@用户和链接不再复制",
                modifier = Modifier.testTag("settings_link_long_press_copy"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "status_more_menu_settings",
            title = "自定义微博菜单",
            summary = formatStatusMoreMenuSummary(),
            keywords = "自定义 长按 三点 更多 菜单 隐藏 精简 显示 分享 复制 收藏 关注 屏蔽 举报 编辑 删除 menu customize",
        ) { pos ->
            SettingsArrowRow(
                title = "自定义微博菜单",
                summary = formatStatusMoreMenuSummary(),
                modifier = Modifier.testTag("settings_status_more_menu"),
                cardListPosition = pos,
                onClick = { nav.push(Route.StatusMoreMenuSettings) },
            )
        },
        SettingsEntry(
            id = "hide_repost_preview",
            title = "隐藏转发预览",
            summary = "编辑框不预填 //@ 转发链",
            keywords = "转发 预览 隐藏 转发链 //@ repost preview",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.hideRepostPreview,
                onCheckedChange = {
                    state.hideRepostPreview = it
                    App.settings.applyHideRepostPreview(it)
                },
                title = "隐藏转发预览",
                summary = "编辑框不预填 //@ 转发链",
                modifier = Modifier.testTag("settings_hide_repost_preview"),
                cardListPosition = pos,
            )
        },
    )
}

@Composable
private fun feedCardStyleSubSections(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsGroupSection> = listOf(
    SettingsGroupSection(
        key = "feed_card_appearance",
        title = "卡片外观",
        entries = feedCardAppearanceSubEntries(state),
        group = SettingsGroup.Feed,
    ),
    SettingsGroupSection(
        key = "feed_card_actions",
        title = "卡片操作与发博",
        entries = feedCardActionSubEntries(nav = nav, state = state),
        group = SettingsGroup.Feed,
    ),
)

@Composable
private fun feedUserBadgesSubEntries(
    state: SettingsUiState,
): List<SettingsEntry> = listOf(
    SettingsEntry(
        id = "show_vip_level",
        title = "显示 VIP 等级",
        keywords = "会员 svip vvip 标识 勋章 badge",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.showVipLevel,
            onCheckedChange = {
                state.showVipLevel = it
                App.settings.applyShowVipLevel(it)
            },
            title = "显示 VIP 等级",
            modifier = Modifier.testTag("settings_show_vip_level"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "show_fan_level",
        title = "显示粉丝等级",
        summary = "评论区显示铁粉、金粉、钻粉",
        keywords = "铁粉 金粉 钻粉 挚爱粉 评论 标识 fan",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.showFanLevel,
            onCheckedChange = {
                state.showFanLevel = it
                App.settings.applyShowFanLevel(it)
            },
            title = "显示粉丝等级",
            summary = "评论区显示铁粉、金粉、钻粉",
            modifier = Modifier.testTag("settings_show_fan_level"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "show_verified_badge",
        title = "显示认证 V 标",
        keywords = "金v 蓝v 黄v 认证 头像 verified",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.showVerifiedBadge,
            onCheckedChange = {
                state.showVerifiedBadge = it
                App.settings.applyShowVerifiedBadge(it)
            },
            title = "显示认证 V 标",
            modifier = Modifier.testTag("settings_show_verified_badge"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "show_gender_badge",
        title = "显示性别标识",
        summary = "控制个人主页与群成员中的男女标识",
        keywords = "性别 男女 男 女 标识 徽章 gender",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.showGenderBadge,
            onCheckedChange = {
                state.showGenderBadge = it
                App.settings.applyShowGenderBadge(it)
            },
            title = "显示性别标识",
            summary = "控制个人主页与群成员中的男女标识",
            modifier = Modifier.testTag("settings_show_gender_badge"),
            cardListPosition = pos,
        )
    },
)

@Composable
private fun feedSearchHotSubEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> {
    val pickedBoards = App.settings.hotBoardTabs
    val hotBoardsSummary = when {
        pickedBoards.isEmpty() -> "已隐藏"
        pickedBoards.size <= 5 -> pickedBoards.joinToString("、") { it.label }
        else -> "${pickedBoards.take(4).joinToString("、") { it.label }} 等 ${pickedBoards.size} 项"
    }
    return listOf(
        SettingsEntry(
            id = "hot_boards",
            title = "搜索页热搜榜单",
            summary = hotBoardsSummary,
            keywords = "热搜 榜单 实时 文娱 垂类榜 电影 剧集 动漫 游戏 品牌 排序 隐藏 hot board vertical",
        ) { pos ->
            SettingsArrowRow(
                title = "搜索页热搜榜单",
                modifier = Modifier.testTag("settings_hot_boards"),
                summary = hotBoardsSummary,
                cardListPosition = pos,
                onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.HotBoards)) },
            )
        },
        SettingsEntry(
            id = "search_auto_focus",
            title = "搜索自动弹出键盘",
            summary = "进入搜索与热搜页面时自动聚焦输入框",
            keywords = "搜索 热搜 自动 弹出 键盘 输入法 聚焦 search auto focus keyboard",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.searchAutoFocus,
                onCheckedChange = {
                    state.searchAutoFocus = it
                    App.settings.applySearchAutoFocus(it)
                },
                title = "搜索自动弹出键盘",
                summary = "进入搜索与热搜页面时自动聚焦输入框",
                modifier = Modifier.testTag("settings_search_auto_focus"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "search_history_enabled",
            title = "搜索历史",
            summary = "记录并展示手动搜索的关键词",
            keywords = "搜索历史 历史记录 记录 开关 search history enable",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.searchHistoryEnabled,
                onCheckedChange = {
                    state.searchHistoryEnabled = it
                    App.settings.applySearchHistoryEnabled(it)
                },
                title = "搜索历史",
                summary = "记录并展示手动搜索的关键词",
                modifier = Modifier.testTag("settings_search_history_enabled"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "fold_search_history",
            title = "折叠搜索历史",
            summary = "超过两行时默认收起",
            keywords = "搜索历史 折叠 展开 收起 箭头 search history fold",
            visible = state.searchHistoryEnabled,
        ) { pos ->
            SettingsSwitchRow(
                checked = state.foldSearchHistory,
                onCheckedChange = {
                    state.foldSearchHistory = it
                    App.settings.applyFoldSearchHistory(it)
                },
                title = "折叠搜索历史",
                summary = "超过两行时默认收起",
                modifier = Modifier.testTag("settings_fold_search_history"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "show_hot_detail",
            title = "显示热搜热度",
            keywords = "热搜 热度 次数 数量 万次 hot detail count",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.showHotDetail,
                onCheckedChange = {
                    state.showHotDetail = it
                    App.settings.applyShowHotDetail(it)
                },
                title = "显示热搜热度",
                modifier = Modifier.testTag("settings_show_hot_detail"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "show_hot_badge",
            title = "显示热搜徽标",
            keywords = "热搜 徽标 标签 角标 新 热 爆 沸 hot badge tag",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.showHotBadge,
                onCheckedChange = {
                    state.showHotBadge = it
                    App.settings.applyShowHotBadge(it)
                },
                title = "显示热搜徽标",
                modifier = Modifier.testTag("settings_show_hot_badge"),
                cardListPosition = pos,
            )
        },
    )
}

@Composable
private fun feedReadingInteractionEntries(
    state: SettingsUiState,
): List<SettingsEntry> = listOf(
    SettingsEntry(
        id = "auto_refresh_on_launch",
        title = "启动时自动刷新",
        summary = "重启应用恢复快照后自动刷新当前内容",
        keywords = "启动 重启 自动刷新 刷新 冷启动 首页 信息流 launch startup refresh",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.autoRefreshOnLaunch,
            onCheckedChange = {
                state.autoRefreshOnLaunch = it
                App.settings.applyAutoRefreshOnLaunch(it)
            },
            title = "启动时自动刷新",
            summary = "重启应用恢复快照后自动刷新当前内容",
            modifier = Modifier.testTag("settings_auto_refresh_on_launch"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "show_feed_refresh_count_banner",
        title = "显示刷新新增条数提示",
        summary = "首页刷新有新增时，在顶栏下方弹出数量浮条",
        keywords = "刷新 新增 数量 条数 浮条 胶囊 提示 refresh count banner",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.showFeedRefreshCountBanner,
            onCheckedChange = {
                state.showFeedRefreshCountBanner = it
                App.settings.applyShowFeedRefreshCountBanner(it)
            },
            title = "显示刷新新增条数提示",
            summary = "首页刷新有新增时，在顶栏下方弹出数量浮条",
            modifier = Modifier.testTag("settings_show_feed_refresh_count_banner"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "reverse_browse",
        title = "倒序浏览",
        summary = "刷新先回顶，新微博补在上方，便于向上补看",
        keywords = "时间线 回顶 不回顶 补看 新微博 reverse",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.reverseBrowse,
            onCheckedChange = {
                state.reverseBrowse = it
                App.settings.applyReverseBrowse(it)
            },
            title = "倒序浏览",
            summary = "刷新先回顶，新微博补在上方，便于向上补看",
            modifier = Modifier.testTag("settings_reverse_browse"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "confirm_like",
        title = "点赞前确认",
        keywords = "防误触 手滑 点赞 确认 like confirm",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.confirmLike,
            onCheckedChange = {
                state.confirmLike = it
                App.settings.applyConfirmLike(it)
            },
            title = "点赞前确认",
            modifier = Modifier.testTag("settings_confirm_like"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "auto_prompt_follow_group",
        title = "自动弹出关注分组编辑菜单",
        keywords = "关注 分组 弹窗 弹框 自动 弹出 编辑 菜单 follow group",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.autoPromptFollowGroup,
            onCheckedChange = {
                state.autoPromptFollowGroup = it
                App.settings.applyAutoPromptFollowGroup(it)
            },
            title = "自动弹出关注分组编辑菜单",
            modifier = Modifier.testTag("settings_auto_prompt_follow_group"),
            cardListPosition = pos,
        )
    },
    SettingsEntry(
        id = "merge_time_comment_replies",
        title = "按时间评论合并楼中楼",
        summary = "关闭后平铺展示全部评论与回复",
        keywords = "评论 按时间 时间排序 楼中楼 回复 合并 折叠 平铺 comment time merge",
    ) { pos ->
        SettingsSwitchRow(
            checked = state.mergeTimeCommentReplies,
            onCheckedChange = {
                state.mergeTimeCommentReplies = it
                App.settings.applyMergeTimeCommentReplies(it)
            },
            title = "按时间评论合并楼中楼",
            summary = "关闭后平铺展示全部评论与回复",
            modifier = Modifier.testTag("settings_merge_time_comment_replies"),
            cardListPosition = pos,
        )
    },
)

@Composable
private fun feedFilterCoreEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> {
    val filterSummary = formatContentFilterSummary(ContentFilters.rules)
    return listOf(
        SettingsEntry(
            id = "content_filter",
            title = "内容屏蔽",
            summary = filterSummary,
            keywords = "屏蔽 过滤 关键词 正则 话题 静音 拉黑 filter mute",
        ) { pos ->
            SettingsArrowRow(
                title = "内容屏蔽",
                modifier = Modifier.testTag("settings_content_filter"),
                summary = filterSummary,
                cardListPosition = pos,
                onClick = { nav.push(Route.ContentFilterSettings) },
            )
        },
        SettingsEntry(
            id = "filter_seen_recommend",
            title = "过滤看过的推荐微博",
            summary = "实验性 · 本地隐藏已看推荐",
            keywords = "推荐 过滤 去重 看过 已看 重复 实验 recommend seen filter",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.filterSeenRecommend,
                onCheckedChange = {
                    state.filterSeenRecommend = it
                    App.settings.applyFilterSeenRecommend(it)
                },
                title = "过滤看过的推荐微博",
                summary = "实验性 · 本地隐藏已看推荐",
                modifier = Modifier.testTag("settings_filter_seen_recommend"),
                cardListPosition = pos,
            )
        },
    ) + run {
        val retention = RecommendSeenRetention.fromDays(state.recommendSeenRetentionDays)
        val seenOwner = App.repo.session?.uid.orEmpty()
        val seenVersion = if (App.isRecommendSeenReady()) App.recommendSeen.version else 0
        var seenCount by remember(seenOwner, retention, seenVersion) {
            mutableIntStateOf(
                if (App.isRecommendSeenReady()) {
                    App.recommendSeen.countLoadedOrNull(seenOwner, retention.millis) ?: 0
                } else {
                    0
                },
            )
        }
        LaunchedEffect(seenOwner, retention, seenVersion) {
            if (App.isRecommendSeenReady()) {
                seenCount = withContext(ioDispatcher) {
                    App.recommendSeen.count(seenOwner, retention.millis)
                }
            }
        }
        buildList {
            if (state.filterSeenRecommend) {
                add(
                    SettingsEntry(
                        id = "recommend_seen_retention",
                        title = "推荐已看记录保留时长",
                        summary = retention.label,
                        keywords = "推荐 已看 保留 时长 天数 recommend seen retention",
                    ) { pos ->
                        SettingsDropdownRow(
                            items = RecommendSeenRetention.entries.map { it.label },
                            selectedIndex = retention.ordinal,
                            title = "推荐已看记录保留时长",
                            modifier = Modifier.testTag("settings_recommend_seen_retention"),
                            cardListPosition = pos,
                            onSelectedIndexChange = { index ->
                                val picked = RecommendSeenRetention.entries.getOrElse(index) {
                                    RecommendSeenRetention.Days7
                                }
                                App.settings.applyRecommendSeenRetentionDays(picked.days)
                                state.recommendSeenRetentionDays = picked.days
                            },
                        )
                    },
                )
            }
            if (state.filterSeenRecommend || seenCount > 0) {
                val clearSummary = if (seenCount > 0) "已记录 $seenCount 条" else "暂无记录"
                add(
                    SettingsEntry(
                        id = "clear_recommend_seen",
                        title = "清空已看推荐记录",
                        summary = clearSummary,
                        keywords = "清空 重置 推荐 已看 记录 recommend seen clear",
                    ) { pos ->
                        SettingsArrowRow(
                            title = "清空已看推荐记录",
                            summary = clearSummary,
                            modifier = Modifier.testTag("settings_clear_recommend_seen"),
                            cardListPosition = pos,
                            onClick = {
                                if (App.isRecommendSeenReady() && seenCount > 0) {
                                    App.recommendSeen.clear(seenOwner)
                                    App.toast("已清空推荐已看记录")
                                } else {
                                    App.toast("当前没有可清空的已看记录")
                                }
                            },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun feedOverviewSections(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsGroupSection> {
    val badgeCount = listOf(
        App.settings.showVipLevel,
        App.settings.showFanLevel,
        App.settings.showVerifiedBadge,
        App.settings.showGenderBadge,
    ).count { it }
    val homeAndCardEntries = listOf(
        SettingsEntry(
            id = "sub_feed_tabs",
            title = SettingsSubPage.FeedTabs.title,
            summary = "左/中/右栏位与中间栏列表",
            keywords = "主页 分栏 左侧栏 中间栏 右侧栏 分组 箭头 tab",
        ) { pos ->
            SettingsArrowRow(
                title = SettingsSubPage.FeedTabs.title,
                summary = "左/中/右栏位与中间栏列表",
                modifier = Modifier.testTag("settings_sub_feed_tabs"),
                cardListPosition = pos,
                onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.FeedTabs)) },
            )
        },
        SettingsEntry(
            id = "sub_feed_card_style",
            title = SettingsSubPage.FeedCardStyle.title,
            summary = "外框、长文折叠、长按菜单与转发",
            keywords = "卡片 正文 外框 长文 折叠 长按 三点 菜单 自定义 转发 预览",
        ) { pos ->
            SettingsArrowRow(
                title = SettingsSubPage.FeedCardStyle.title,
                summary = "外框、长文折叠、长按菜单与转发",
                modifier = Modifier.testTag("settings_sub_feed_card_style"),
                cardListPosition = pos,
                onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.FeedCardStyle)) },
            )
        },
        SettingsEntry(
            id = "sub_user_badges",
            title = SettingsSubPage.UserBadges.title,
            summary = "已开启 $badgeCount/4",
            keywords = "VIP 会员 铁粉 认证 V标 性别 男女 标识",
        ) { pos ->
            SettingsArrowRow(
                title = SettingsSubPage.UserBadges.title,
                summary = "已开启 $badgeCount/4",
                modifier = Modifier.testTag("settings_sub_user_badges"),
                cardListPosition = pos,
                onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.UserBadges)) },
            )
        },
    )
    val filterAndHotEntries = feedFilterCoreEntries(nav = nav, state = state) + SettingsEntry(
        id = "sub_search_and_hot",
        title = SettingsSubPage.SearchAndHot.title,
        summary = "热搜榜单、历史与标签",
        keywords = "搜索 热搜 榜单 历史 热度 徽标 hot search",
    ) { pos ->
        SettingsArrowRow(
            title = SettingsSubPage.SearchAndHot.title,
            summary = "热搜榜单、历史与标签",
            modifier = Modifier.testTag("settings_sub_search_and_hot"),
            cardListPosition = pos,
            onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.SearchAndHot)) },
        )
    }

    return listOf(
        SettingsGroupSection(
            key = "feed_home_card",
            title = "主页与卡片",
            entries = homeAndCardEntries,
            group = SettingsGroup.Feed,
        ),
        SettingsGroupSection(
            key = "feed_reading_interaction",
            title = "阅读与互动",
            entries = feedReadingInteractionEntries(state = state),
            group = SettingsGroup.Feed,
        ),
        SettingsGroupSection(
            key = "feed_filter_hot",
            title = "筛选与热搜",
            entries = filterAndHotEntries,
            group = SettingsGroup.Feed,
        ),
    )
}

@Composable
private fun feedAllSearchableEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> =
    feedTabsSubEntries(nav = nav, state = state) +
        feedCardAppearanceSubEntries(state) +
        feedCardActionSubEntries(nav = nav, state = state) +
        feedUserBadgesSubEntries(state) +
        feedReadingInteractionEntries(state) +
        feedFilterCoreEntries(nav = nav, state = state) +
        feedSearchHotSubEntries(nav = nav, state = state)

@Composable
private fun notificationsForegroundSubEntries(
    state: SettingsUiState,
    scope: CoroutineScope,
): List<SettingsEntry> = buildList {
    val intervalOption = ForegroundUnreadInterval.fromSeconds(state.unreadForegroundIntervalSec)
    add(
        SettingsEntry(
            id = "foreground_unread_polling",
            title = "前台自动刷新未读数",
            keywords = "未读 角标 轮询 前台 同步 通知 评论 赞 unread polling",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.foregroundUnreadPolling,
                onCheckedChange = {
                    state.foregroundUnreadPolling = it
                    App.settings.applyForegroundUnreadPolling(it)
                    if (it) {
                        scope.launch { App.unread.refresh(force = true) }
                    }
                },
                title = "前台自动刷新未读数",
                modifier = Modifier.testTag("settings_foreground_unread_polling"),
                cardListPosition = pos,
            )
        },
    )
    if (state.foregroundUnreadPolling) {
        add(
            SettingsEntry(
                id = "unread_foreground_interval",
                title = "前台同步间隔",
                summary = "每 ${intervalOption.label}",
                keywords = "间隔 频率 秒 分钟 轮询 unread interval",
            ) { pos ->
                SettingsDropdownRow(
                    items = ForegroundUnreadInterval.entries.map { it.label },
                    selectedIndex = intervalOption.ordinal,
                    title = "前台同步间隔",
                    modifier = Modifier.testTag("settings_unread_foreground_interval"),
                    cardListPosition = pos,
                    onSelectedIndexChange = { index ->
                        val picked = ForegroundUnreadInterval.entries.getOrElse(index) {
                            ForegroundUnreadInterval.Sec30
                        }
                        App.settings.applyUnreadForegroundIntervalSec(picked.seconds)
                        state.unreadForegroundIntervalSec = picked.seconds
                    },
                )
            },
        )
    }
}

@Composable
private fun notificationsBackgroundSubEntries(
    state: SettingsUiState,
    scope: CoroutineScope,
): List<SettingsEntry> {
    if (!supportsBackgroundNotifications()) return emptyList()
    val requestPermission = rememberNotificationPermissionLauncher { granted ->
        if (granted) {
            state.backgroundNotifications = true
            App.settings.applyBackgroundNotifications(true)
            App.toast("已开启后台消息提醒")
        } else {
            state.backgroundNotifications = false
            App.settings.applyBackgroundNotifications(false)
            App.toast("未授予通知权限，无法发送后台提醒")
        }
    }
    return buildList {
        add(
            SettingsEntry(
                id = "background_notifications",
                title = "后台消息通知提醒",
                summary = "后台定期检查新消息并推送",
                keywords = "推送 通知 后台 WorkManager 评论 点赞 私信 background notification",
            ) { pos ->
                SettingsSwitchRow(
                    checked = state.backgroundNotifications,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            if (hasNotificationPermission()) {
                                state.backgroundNotifications = true
                                App.settings.applyBackgroundNotifications(true)
                            } else {
                                requestPermission()
                            }
                        } else {
                            state.backgroundNotifications = false
                            App.settings.applyBackgroundNotifications(false)
                        }
                    },
                    title = "后台消息通知提醒",
                    summary = "后台定期检查新消息并推送",
                    modifier = Modifier.testTag("settings_background_notifications"),
                    cardListPosition = pos,
                )
            },
        )
        if (state.backgroundNotifications) {
            add(
                SettingsEntry(
                    id = "battery_optimization_whitelist",
                    title = "后台保活与省电白名单",
                    keywords = "省电 白名单 电池 优化 完全允许后台 杀后台 ColorOS battery optimization",
                ) { pos ->
                    val lifecycleOwner = LocalLifecycleOwner.current
                    var ignoringBatteryOpt by remember { mutableStateOf(isIgnoringBatteryOptimizations()) }
                    DisposableEffect(lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            if (event == Lifecycle.Event.ON_RESUME) {
                                ignoringBatteryOpt = isIgnoringBatteryOptimizations()
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                    SettingsArrowRow(
                        title = "后台保活与省电白名单",
                        summary = if (ignoringBatteryOpt) {
                            "已加入白名单 · ColorOS 需开后台与自启"
                        } else {
                            "未加入白名单 · 点此去系统设置"
                        },
                        modifier = Modifier.testTag("settings_battery_optimization_whitelist"),
                        cardListPosition = pos,
                        onClick = { requestIgnoreBatteryOptimizations() },
                    )
                },
            )
            add(
                SettingsEntry(
                    id = "background_keep_alive",
                    title = "后台常驻保活",
                    summary = "静默前台服务防冻结（推荐 ColorOS）",
                    keywords = "保活 常驻 前台服务 墓碑 冻结 ColorOS 通知 keep alive",
                ) { pos ->
                    SettingsSwitchRow(
                        checked = state.backgroundKeepAlive,
                        onCheckedChange = {
                            state.backgroundKeepAlive = it
                            App.settings.applyBackgroundKeepAlive(it)
                        },
                        title = "后台常驻保活",
                        summary = "静默前台服务防冻结（推荐 ColorOS）",
                        modifier = Modifier.testTag("settings_background_keep_alive"),
                        cardListPosition = pos,
                    )
                },
            )
            add(
                SettingsEntry(
                    id = "notify_on_screen_on",
                    title = "亮屏时检查一次",
                    summary = "解锁亮屏后检查增量",
                    keywords = "亮屏 解锁 检查 及时 省电 screen on",
                ) { pos ->
                    SettingsSwitchRow(
                        checked = state.notifyOnScreenOn,
                        onCheckedChange = {
                            state.notifyOnScreenOn = it
                            App.settings.applyNotifyOnScreenOn(it)
                        },
                        title = "亮屏时检查一次",
                        summary = "解锁亮屏后检查增量",
                        modifier = Modifier.testTag("settings_notify_on_screen_on"),
                        cardListPosition = pos,
                    )
                },
            )
            add(
                SettingsEntry(
                    id = "notify_comment",
                    title = "通知：收到的评论",
                    keywords = "通知 评论 回复 comment",
                ) { pos ->
                    SettingsSwitchRow(
                        checked = state.notifyComment,
                        onCheckedChange = {
                            state.notifyComment = it
                            App.settings.applyNotifyComment(it)
                        },
                        title = "通知：收到的评论",
                        modifier = Modifier.testTag("settings_notify_comment"),
                        cardListPosition = pos,
                    )
                },
            )
            add(
                SettingsEntry(
                    id = "notify_mention",
                    title = "通知：@我的微博与评论",
                    keywords = "通知 @ 提及 mention",
                ) { pos ->
                    SettingsSwitchRow(
                        checked = state.notifyMention,
                        onCheckedChange = {
                            state.notifyMention = it
                            App.settings.applyNotifyMention(it)
                        },
                        title = "通知：@我的微博与评论",
                        modifier = Modifier.testTag("settings_notify_mention"),
                        cardListPosition = pos,
                    )
                },
            )
            add(
                SettingsEntry(
                    id = "notify_like",
                    title = "通知：收到的赞",
                    keywords = "通知 赞 点赞 like",
                ) { pos ->
                    SettingsSwitchRow(
                        checked = state.notifyLike,
                        onCheckedChange = {
                            state.notifyLike = it
                            App.settings.applyNotifyLike(it)
                        },
                        title = "通知：收到的赞",
                        modifier = Modifier.testTag("settings_notify_like"),
                        cardListPosition = pos,
                    )
                },
            )
            add(
                SettingsEntry(
                    id = "notify_dm",
                    title = "通知：私信消息",
                    keywords = "通知 私信 聊天 dm",
                ) { pos ->
                    SettingsSwitchRow(
                        checked = state.notifyDm,
                        onCheckedChange = {
                            state.notifyDm = it
                            App.settings.applyNotifyDm(it)
                        },
                        title = "通知：私信消息",
                        modifier = Modifier.testTag("settings_notify_dm"),
                        cardListPosition = pos,
                    )
                },
            )
            add(
                SettingsEntry(
                    id = "special_follow_notify_mode",
                    title = "特别关注新微博",
                    summary = "无官方推送，后台轮询检查",
                    keywords = "特别关注 新微博 轮询 推送 通知 高频 省电 special follow notify",
                ) { pos ->
                    SettingsArrowRow(
                        title = "特别关注新微博",
                        summary = "无官方推送，后台轮询检查",
                        endActions = {
                            Text(
                                text = state.specialFollowNotifyMode.shortLabel,
                                fontSize = 13.sp,
                                color = COUITheme.colorScheme.onSurfaceSecondary,
                                modifier = Modifier.padding(end = 4.dp),
                            )
                        },
                        modifier = Modifier.testTag("settings_special_follow_notify_mode"),
                        cardListPosition = pos,
                        onClick = { state.pickSpecialFollowNotifyMode = true },
                    )
                },
            )
            val checkSummary = if (state.checkingNotificationsNow) "正在检查…" else null
            add(
                SettingsEntry(
                    id = "check_notifications_now",
                    title = "立即检查新消息",
                    summary = checkSummary.orEmpty(),
                    keywords = "检查 测试 通知 立即 check unread now",
                ) { pos ->
                    SettingsArrowRow(
                        title = "立即检查新消息",
                        summary = checkSummary,
                        modifier = Modifier.testTag("settings_check_notifications_now"),
                        cardListPosition = pos,
                        onClick = {
                            if (!state.checkingNotificationsNow) {
                                state.checkingNotificationsNow = true
                                scope.launch {
                                    val count = runCatching { triggerImmediateBackgroundNotificationCheck() }
                                        .getOrDefault(-1)
                                    state.checkingNotificationsNow = false
                                    when {
                                        count > 0 -> App.toast("发现 $count 类新消息增量，已发送提醒")
                                        count == 0 -> App.toast("当前没有比上次更多的新未读消息")
                                        else -> App.toast("检查未读消息失败")
                                    }
                                }
                            }
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun notificationsChatUnreadSubEntries(
    state: SettingsUiState,
): List<SettingsEntry> {
    val threshold = clampChatUnreadPromptThreshold(state.chatUnreadPromptThreshold)
    val valueText = if (threshold == DefaultChatUnreadPromptThreshold) {
        "$threshold 条（默认）"
    } else {
        "$threshold 条"
    }
    return listOf(
        SettingsEntry(
            id = "chat_unread_prompt_threshold",
            title = "未读提示最小条数",
            summary = "未读分割线与定位提示共用",
            keywords = "未读 分割线 提示 阈值 最小条数 新消息 定位 胶囊 聊天 私信 群聊 自定义 unread divider threshold",
        ) { pos ->
            SettingsArrowRow(
                title = "未读提示最小条数",
                summary = "未读分割线与定位提示共用",
                endActions = {
                    Text(
                        text = valueText,
                        fontSize = 13.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                },
                modifier = Modifier.testTag("settings_chat_unread_prompt_threshold"),
                cardListPosition = pos,
                onClick = { state.pickChatUnreadPromptThreshold = true },
            )
        },
    )
}

@Composable
private fun notificationsRemindersSubSections(
    state: SettingsUiState,
    scope: CoroutineScope,
): List<SettingsGroupSection> = buildList {
    add(
        SettingsGroupSection(
            key = "notifications_foreground",
            title = "前台同步",
            entries = notificationsForegroundSubEntries(state = state, scope = scope),
            group = SettingsGroup.AccountAndContent,
        ),
    )
    add(
        SettingsGroupSection(
            key = "notifications_chat_unread",
            title = "聊天未读提示",
            entries = notificationsChatUnreadSubEntries(state = state),
            group = SettingsGroup.AccountAndContent,
        ),
    )
    val bgEntries = notificationsBackgroundSubEntries(state = state, scope = scope)
    if (bgEntries.isNotEmpty()) {
        add(
            SettingsGroupSection(
                key = "notifications_background",
                title = "后台提醒",
                entries = bgEntries,
                group = SettingsGroup.AccountAndContent,
            ),
        )
    }
}

@Composable
private fun localContentDataSubEntries(
    state: SettingsUiState,
    scope: CoroutineScope,
): List<SettingsEntry> {
    val accounts = remember(state.localFollowUid) { App.store.accounts() }
    val localFollowAccount = accounts.firstOrNull { it.uid == state.localFollowUid }
    val localFollowSummary = if (localFollowAccount == null) {
        "跟随当前账号"
    } else {
        "用 ${localFollowAccount.name.ifBlank { "UID ${localFollowAccount.uid}" }} 的身份取数"
    }
    val syncFavSummary = if (state.syncingLocalFavorites) {
        "正在同步…"
    } else {
        "将微博收藏复制到本地"
    }
    if (state.guest) return emptyList()
    return listOf(
        SettingsEntry(
            id = "local_follow",
            title = "本地关注使用账号",
            summary = localFollowSummary,
            keywords = "本地关注 特别关注 悄悄关注 取数 follow",
        ) { pos ->
            SettingsArrowRow(
                title = "本地关注使用账号",
                modifier = Modifier.testTag("settings_local_follow"),
                summary = localFollowSummary,
                cardListPosition = pos,
                onClick = { state.pickLocalFollow = true },
            )
        },
        SettingsEntry(
            id = "sync_local_favorites",
            title = "同步本地收藏",
            summary = syncFavSummary,
            keywords = "云端收藏 微博收藏 复制 同步 favorite sync",
        ) { pos ->
            SettingsArrowRow(
                title = "同步本地收藏",
                summary = syncFavSummary,
                modifier = Modifier.testTag("settings_sync_local_favorites"),
                cardListPosition = pos,
                onClick = {
                    if (!state.syncingLocalFavorites) {
                        state.syncingLocalFavorites = true
                        scope.launch {
                            runCatching { App.repo.syncLocalFavorites() }
                                .onSuccess { count -> App.toast("已同步 $count 条微博到本地收藏") }
                                .onFailure { App.toast(it.message ?: "同步失败") }
                            state.syncingLocalFavorites = false
                        }
                    }
                },
            )
        },
    )
}

@Composable
private fun localBackupAndCacheEntries(
    state: SettingsUiState,
): List<SettingsEntry> {
    val baseEntries = listOf(
        SettingsEntry(
            id = "backup_export",
            title = "导出本地备份",
            summary = "导出设置与本地数据（不含凭据）",
            keywords = "备份 导出 json 数据 迁移 backup export",
        ) { pos ->
            SettingsArrowRow(
                title = "导出本地备份",
                modifier = Modifier.testTag("settings_backup_export"),
                summary = "导出设置与本地数据（不含凭据）",
                cardListPosition = pos,
                onClick = { if (!state.backupBusy) state.exportBackupRequestId++ },
            )
        },
        SettingsEntry(
            id = "backup_import",
            title = "导入本地备份",
            summary = "从 JSON 备份恢复并合并",
            keywords = "恢复 导入 json 数据 迁移 restore import",
        ) { pos ->
            SettingsArrowRow(
                title = "导入本地备份",
                modifier = Modifier.testTag("settings_backup_import"),
                summary = "从 JSON 备份恢复并合并",
                cardListPosition = pos,
                onClick = { if (!state.backupBusy) state.importBackupRequestId++ },
            )
        },
        SettingsEntry(
            id = "clear_cache",
            title = "清理缓存",
            summary = state.message,
            keywords = "清除 图片缓存 磁盘 空间 释放 cache clear storage",
        ) { pos ->
            val coilCtx = LocalPlatformContext.current
            SettingsArrowRow(
                title = "清理缓存",
                modifier = Modifier.testTag("settings_clear_cache"),
                cardListPosition = pos,
                onClick = {
                    runCatching {
                        val loader = SingletonImageLoader.get(coilCtx)
                        loader.memoryCache?.clear()
                        loader.diskCache?.clear()
                        appCacheDir().child("live").deleteRecursively()
                    }
                    App.cache.clear()
                    if (App.isNotificationCacheReady()) App.notificationCache.clear()
                    state.message = "已清理图片与内容缓存"
                    App.toast("已清理图片与内容缓存")
                },
            )
        },
    )
    return baseEntries
}

@Composable
private fun contentLibrarySubEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> {
    val draftsSummary = "${App.store.drafts().size} 条草稿"
    val historySummary = "${App.store.history().size} 条记录"
    val readLaterEntries = ReadLater.all()
    val readLaterUnread = readLaterEntries.count { !it.read }
    val readLaterSummary = if (readLaterUnread > 0) {
        "${readLaterEntries.size} 条（${readLaterUnread} 未读）"
    } else {
        "${readLaterEntries.size} 条快照"
    }
    val favoritesSummary = "${App.repo.localFavoriteIds.size} 条收藏"
    return buildList {
        add(
            SettingsEntry(
                id = "drafts",
                title = "草稿箱",
                summary = draftsSummary,
                keywords = "草稿 未发布 draft",
            ) { pos ->
                SettingsArrowRow(
                    title = "草稿箱",
                    modifier = Modifier.testTag("settings_drafts"),
                    summary = draftsSummary,
                    cardListPosition = pos,
                    onClick = { nav.push(Route.Drafts) },
                )
            },
        )
        add(
            SettingsEntry(
                id = "history",
                title = "浏览历史",
                summary = historySummary,
                keywords = "历史记录 看过 history",
            ) { pos ->
                SettingsArrowRow(
                    title = "浏览历史",
                    modifier = Modifier.testTag("settings_history"),
                    summary = historySummary,
                    cardListPosition = pos,
                    onClick = { nav.push(Route.History) },
                )
            },
        )
        add(
            SettingsEntry(
                id = "read_later",
                title = "稍后再看",
                summary = readLaterSummary,
                keywords = "稍后再看 离线 快照 书签 阅读 read later",
            ) { pos ->
                SettingsArrowRow(
                    title = "稍后再看",
                    modifier = Modifier.testTag("settings_read_later"),
                    summary = readLaterSummary,
                    cardListPosition = pos,
                    onClick = { nav.push(Route.ReadLater) },
                )
            },
        )
        // 本地收藏全局共用，纯本地模式下同样可直接打开。
        add(
            SettingsEntry(
                id = "favorites",
                title = "收藏",
                summary = favoritesSummary,
                keywords = "本地收藏 书签 favorite",
            ) { pos ->
                SettingsArrowRow(
                    title = "收藏",
                    modifier = Modifier.testTag("settings_favorites"),
                    summary = favoritesSummary,
                    cardListPosition = pos,
                    onClick = { nav.push(Route.Favorites) },
                )
            },
        )
        add(
            SettingsEntry(
                id = "topic",
                title = "话题 / 超话",
                keywords = "超话 话题 广场 topic supertopic",
            ) { pos ->
                SettingsArrowRow(
                    title = "话题 / 超话",
                    modifier = Modifier.testTag("settings_topic"),
                    cardListPosition = pos,
                    onClick = { nav.push(Route.Topic()) },
                )
            },
        )
        if (!state.guest) {
            add(
                SettingsEntry(
                    id = "nearby",
                    title = "附近",
                    keywords = "同城 定位 位置 nearby location",
                ) { pos ->
                    SettingsArrowRow(
                        title = "附近",
                        modifier = Modifier.testTag("settings_nearby"),
                        cardListPosition = pos,
                        onClick = { nav.push(Route.Nearby) },
                    )
                },
            )
        }
    }
}

@Composable
private fun accountsManagementEntry(nav: NavState): SettingsEntry = SettingsEntry(
    id = "accounts",
    title = "账号管理",
    keywords = "切号 多账号 添加 登录 account",
) { pos ->
    SettingsArrowRow(
        title = "账号管理",
        modifier = Modifier.testTag("settings_accounts"),
        cardListPosition = pos,
        onClick = { nav.push(Route.Accounts) },
    )
}

@Composable
private fun accountOverviewSections(
    nav: NavState,
    state: SettingsUiState,
    scope: CoroutineScope,
    includeLibraryShortcuts: Boolean,
): List<SettingsGroupSection> = buildList {
    val accountAndNotifyEntries = buildList {
        add(accountsManagementEntry(nav))
        if (!state.guest) {
            add(
                SettingsEntry(
                    id = "sub_notifications_reminders",
                    title = SettingsSubPage.NotificationsAndReminders.title,
                    summary = if (state.backgroundNotifications) "后台提醒已开启" else "前台同步与后台提醒",
                    keywords = "通知 提醒 未读 角标 推送 评论 赞 私信",
                ) { pos ->
                    SettingsArrowRow(
                        title = SettingsSubPage.NotificationsAndReminders.title,
                        summary = if (state.backgroundNotifications) "后台提醒已开启" else "前台同步与后台提醒",
                        modifier = Modifier.testTag("settings_sub_notifications_reminders"),
                        cardListPosition = pos,
                        onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.NotificationsAndReminders)) },
                    )
                },
            )
        }
    }
    add(
        SettingsGroupSection(
            key = "account_manage",
            title = if (state.guest) "账号" else "账号与提醒",
            entries = accountAndNotifyEntries,
            group = SettingsGroup.AccountAndContent,
        ),
    )
    val localDataEntries = buildList {
        addAll(localContentDataSubEntries(state = state, scope = scope))
        addAll(localBackupAndCacheEntries(state = state))
        if (includeLibraryShortcuts) {
            add(
                SettingsEntry(
                    id = "sub_content_library",
                    title = SettingsSubPage.ContentLibrary.title,
                    summary = "草稿箱、浏览历史、收藏与话题广场",
                    keywords = "草稿 历史 收藏 话题 超话 附近",
                ) { pos ->
                    SettingsArrowRow(
                        title = SettingsSubPage.ContentLibrary.title,
                        summary = "草稿箱、浏览历史、收藏与话题广场",
                        modifier = Modifier.testTag("settings_sub_content_library"),
                        cardListPosition = pos,
                        onClick = { nav.push(Route.SettingsSubDetail(SettingsSubPage.ContentLibrary)) },
                    )
                },
            )
        }
    }
    add(
        SettingsGroupSection(
            key = "account_local_data",
            title = "本地数据与备份",
            entries = localDataEntries,
            group = SettingsGroup.AccountAndContent,
        ),
    )
}

@Composable
private fun accountAllSearchableEntries(
    nav: NavState,
    state: SettingsUiState,
    scope: CoroutineScope,
    includeLibraryShortcuts: Boolean,
): List<SettingsEntry> = buildList {
    add(accountsManagementEntry(nav))
    if (!state.guest) {
        addAll(notificationsForegroundSubEntries(state = state, scope = scope))
        addAll(notificationsChatUnreadSubEntries(state = state))
        addAll(notificationsBackgroundSubEntries(state = state, scope = scope))
    }
    addAll(localContentDataSubEntries(state = state, scope = scope))
    addAll(localBackupAndCacheEntries(state = state))
    if (includeLibraryShortcuts) {
        addAll(contentLibrarySubEntries(nav = nav, state = state))
    }
}

@Composable
private fun updateSettingsEntries(
    nav: NavState,
    state: SettingsUiState,
    scope: CoroutineScope,
): List<SettingsEntry> {
    val updateSummary = if (App.checkingUpdate) "正在检查…" else "当前版本 ${state.version}"
    return listOf(
        SettingsEntry(
            id = "check_update",
            title = "检查更新",
            summary = updateSummary,
            keywords = "新版本 升级 版本号 update version",
        ) { pos ->
            SettingsArrowRow(
                title = "检查更新",
                modifier = Modifier.testTag("settings_update"),
                summary = updateSummary,
                cardListPosition = pos,
                onClick = { scope.launch { App.checkUpdate(manual = true) } },
            )
        },
        SettingsEntry(
            id = "changelog",
            title = "更新日志",
            keywords = "版本历史 改动 changelog",
        ) { pos ->
            SettingsArrowRow(
                title = "更新日志",
                modifier = Modifier.testTag("settings_changelog"),
                cardListPosition = pos,
                onClick = { nav.push(Route.Changelog) },
            )
        },
        SettingsEntry(
            id = "auto_update",
            title = "自动检查更新",
            keywords = "启动 检查 升级 auto update",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.autoCheckUpdate,
                onCheckedChange = {
                    state.autoCheckUpdate = it
                    App.settings.applyAutoCheckUpdate(it)
                },
                title = "自动检查更新",
                modifier = Modifier.testTag("settings_auto_update"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "prerelease",
            title = "接收预发布版本",
            keywords = "测试版 预览版 pre beta prerelease",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.acceptPrerelease,
                onCheckedChange = {
                    state.acceptPrerelease = it
                    App.settings.applyAcceptPrerelease(it)
                },
                title = "接收预发布版本",
                modifier = Modifier.testTag("settings_prerelease"),
                cardListPosition = pos,
            )
        },
        SettingsEntry(
            id = "in_app_update",
            title = "应用内更新",
            keywords = "下载 安装 apk 升级 in app update",
        ) { pos ->
            SettingsSwitchRow(
                checked = state.inAppUpdate,
                onCheckedChange = {
                    state.inAppUpdate = it
                    App.settings.applyInAppUpdate(it)
                },
                title = "应用内更新",
                modifier = Modifier.testTag("settings_in_app_update"),
                cardListPosition = pos,
            )
        },
    )
}

@Composable
private fun communityAndAboutEntries(
    nav: NavState,
    state: SettingsUiState,
    context: PlatformContext,
): List<SettingsEntry> {
    val aboutSummary = "v${state.version}"
    return listOf(
        SettingsEntry(
            id = "telegram_channel",
            title = "更新频道",
            summary = "https://t.me/coui_unofficial_release",
            keywords = "telegram tg 频道 更新 发布 channel release",
        ) { pos ->
            SettingsArrowRow(
                title = "更新频道",
                modifier = Modifier.testTag("settings_telegram_channel"),
                summary = "https://t.me/coui_unofficial_release",
                cardListPosition = pos,
                onClick = { openExternalUrl(context, "https://t.me/coui_unofficial_release") },
            )
        },
        SettingsEntry(
            id = "telegram_group",
            title = "讨论群",
            summary = "https://t.me/coui_unofficial",
            keywords = "telegram tg 讨论 群 交流 反馈 group chat",
        ) { pos ->
            SettingsArrowRow(
                title = "讨论群",
                modifier = Modifier.testTag("settings_telegram_group"),
                summary = "https://t.me/coui_unofficial",
                cardListPosition = pos,
                onClick = { openExternalUrl(context, "https://t.me/coui_unofficial") },
            )
        },
        SettingsEntry(
            id = "about",
            title = "关于",
            summary = aboutSummary,
            keywords = "版本 开源 致谢 协议 许可证 about",
        ) { pos ->
            SettingsArrowRow(
                title = "关于",
                modifier = Modifier.testTag("settings_about"),
                summary = aboutSummary,
                cardListPosition = pos,
                onClick = { nav.push(Route.About) },
            )
        },
    )
}

@Composable
private fun otherOverviewSections(
    nav: NavState,
    state: SettingsUiState,
    scope: CoroutineScope,
    context: PlatformContext,
): List<SettingsGroupSection> = listOf(
    SettingsGroupSection(
        key = "other_update",
        title = "更新",
        entries = updateSettingsEntries(nav = nav, state = state, scope = scope),
        group = SettingsGroup.Other,
    ),
    SettingsGroupSection(
        key = "other_community_about",
        title = "社区与关于",
        entries = communityAndAboutEntries(nav = nav, state = state, context = context),
        group = SettingsGroup.Other,
    ),
    SettingsGroupSection(
        key = "other_logout",
        title = "",
        entries = logoutSettingsEntries(nav = nav, state = state),
        group = SettingsGroup.Other,
    ),
)

@Composable
private fun mcpSettingsEntries(nav: NavState): List<SettingsEntry> {
    val mcp = App.mcpService
    val statusText = if (mcp.running) "运行中 · :${mcp.port}" else "已关闭"
    val summary = if (mcp.running) {
        if (mcp.allowWrite) "已开启完全接管（读写与界面操控）" else "只读模式运行中"
    } else {
        "本地 Streamable HTTP 接口，支持 AI 接管读取、互动与调试"
    }
    return listOf(
        SettingsEntry(
            id = "mcp_service",
            title = "MCP 服务",
            summary = summary,
            keywords = "mcp acmcp ai agent 接管 调试 接口 服务 端口 密钥 局域网 streamable http",
        ) { pos ->
            SettingsArrowRow(
                title = "MCP 服务",
                modifier = Modifier.testTag("settings_mcp_entry"),
                summary = summary,
                endActions = {
                    Text(
                        text = statusText,
                        fontSize = 13.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                },
                cardListPosition = pos,
                onClick = { nav.push(Route.McpSettings) },
            )
        },
    )
}

@Composable
private fun otherAllSearchableEntries(
    nav: NavState,
    state: SettingsUiState,
    scope: CoroutineScope,
    context: PlatformContext,
): List<SettingsEntry> =
    updateSettingsEntries(nav = nav, state = state, scope = scope) +
        communityAndAboutEntries(nav = nav, state = state, context = context) +
        logoutSettingsEntries(nav = nav, state = state)

@Composable
private fun labOverviewSections(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsGroupSection> = listOf(
    SettingsGroupSection(
        key = "lab_full_backup",
        title = "全量备份",
        entries = hiddenFullBackupEntries(state = state),
        group = SettingsGroup.Lab,
    ),
    SettingsGroupSection(
        key = "lab_mcp",
        title = "AI 与调试",
        entries = mcpSettingsEntries(nav = nav),
        group = SettingsGroup.Lab,
    ),
)

@Composable
private fun labAllSearchableEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> =
    hiddenFullBackupEntries(state = state) +
        mcpSettingsEntries(nav = nav)

@Composable
private fun hiddenFullBackupEntries(state: SettingsUiState): List<SettingsEntry> = listOf(
    SettingsEntry(
        id = "full_backup_export",
        title = "导出本地备份",
        summary = "含登录 Cookie，请妥善保管",
        keywords = "全量 全部 登录 凭据 cookie 备份 导出 full backup export",
    ) { pos ->
        SettingsArrowRow(
            title = "导出本地备份",
            modifier = Modifier.testTag("settings_full_backup_export"),
            summary = "含登录 Cookie，请妥善保管",
            cardListPosition = pos,
            onClick = { if (!state.backupBusy) state.exportFullBackupRequestId++ },
        )
    },
    SettingsEntry(
        id = "full_backup_import",
        title = "导入本地备份",
        summary = "恢复凭据与全部数据（将覆盖）",
        keywords = "全量 全部 登录 凭据 cookie 恢复 导入 full backup restore import",
    ) { pos ->
        SettingsArrowRow(
            title = "导入本地备份",
            modifier = Modifier.testTag("settings_full_backup_import"),
            summary = "恢复凭据与全部数据（将覆盖）",
            cardListPosition = pos,
            onClick = { if (!state.backupBusy) state.importFullBackupRequestId++ },
        )
    },
)

@Composable
private fun logoutSettingsEntries(
    nav: NavState,
    state: SettingsUiState,
): List<SettingsEntry> = if (state.guest) {
    listOf(
        SettingsEntry(
            id = "leave_local",
            title = "退出纯本地模式",
            summary = "保留本地关注名单",
            keywords = "登出 注销 登录 退出 logout exit",
        ) { pos ->
            SettingsArrowRow(
                title = "退出纯本地模式",
                modifier = Modifier.testTag("settings_leave_local"),
                summary = "保留本地关注名单",
                cardListPosition = pos,
                onClick = {
                    App.settings.applyLocalMode(false)
                    nav.reset(Route.SmsLogin())
                },
            )
        },
    )
} else {
    listOf(
        SettingsEntry(
            id = "logout",
            title = "退出登录",
            keywords = "登出 注销 退出 账号 logout exit",
        ) { pos ->
            SettingsArrowRow(
                title = "退出登录",
                modifier = Modifier.testTag("settings_logout"),
                cardListPosition = pos,
                onClick = { state.logout = true },
            )
        },
    )
}

@Composable
private fun SettingsDialogs(
    nav: NavState,
    state: SettingsUiState,
) {
    val accounts = remember(state.localFollowUid) { App.store.accounts() }
    val leftOptions = feedTabOptions(
        state.feedGroups,
        allowNone = true,
        current = if (state.guest) null else state.feedLeftTab,
        allowMessages = true,
    )
    val centerOptions = feedTabOptions(
        state.feedGroups,
        allowNone = false,
        current = if (state.guest) null else state.feedCenterTab,
        allowMessages = false,
    )
    val rightOptions = feedTabOptions(
        state.feedGroups,
        allowNone = true,
        current = if (state.guest) null else state.feedRightTab,
        allowMessages = true,
    )

    state.pendingImportBackup?.let { bundle ->
        ConfirmDialog(
            title = "导入本地备份",
            message = "检测到 ${formatBackupSummary(bundle.summary())}。导入将覆盖对应偏好设置并合并本地收藏、草稿、历史与关注标记，不影响当前登录账号。是否继续？",
            confirmText = "确认导入",
            onDismiss = { state.pendingImportBackup = null },
            onConfirm = {
                applyLocalBackup(bundle, App.settings, App.store, App.repo)
                state.syncFromSettings()
                state.pendingImportBackup = null
                App.toast("已恢复本地备份")
            },
        )
    }

    state.pendingImportFullBackup?.let { bundle ->
        ConfirmDialog(
            title = "导入全量备份",
            message = "检测到 ${formatFullBackupSummary(bundle)}。导入会覆盖当前登录凭据、账号列表、偏好设置与全部本地数据，并用备份中的账号重新登录。是否继续？",
            confirmText = "确认导入",
            onDismiss = { state.pendingImportFullBackup = null },
            onConfirm = {
                applyFullBackup(bundle, App.settings, App.store, App.repo, App.recommendSeen)
                state.syncFromSettings()
                state.pendingImportFullBackup = null
                App.toast("已恢复全量备份")
            },
        )
    }

    if (state.logout) {
        ConfirmDialog(
            title = "退出登录",
            message = "会清除本地保存的 Cookie，下次需要重新登录。",
            confirmText = "退出",
            onDismiss = { state.logout = false },
            onConfirm = {
                state.logout = false
                WebCookieBridge.clearAll()
                App.repo.logout()
                nav.reset(Route.SmsLogin())
            },
        )
    }

    if (state.pickLocalFollow) {
        LocalFollowPicker(
            accounts = accounts,
            selectedUid = state.localFollowUid,
            onDismiss = { state.pickLocalFollow = false },
            onPick = { uid ->
                App.settings.applyLocalFollowUid(uid)
                state.localFollowUid = uid
                state.pickLocalFollow = false
            },
        )
    }

    if (state.pickFeedLeft) {
        FeedTabPicker(
            title = "微博左侧栏内容",
            selected = state.feedLeftTab,
            options = leftOptions,
            onDismiss = { state.pickFeedLeft = false },
            onPick = { selection ->
                App.settings.applyFeedLeftTab(selection)
                state.feedLeftTab = selection
                state.pickFeedLeft = false
            },
        )
    }

    if (state.pickFeedCenter) {
        FeedTabPicker(
            title = "微博中间栏内容",
            selected = state.feedCenterTab,
            options = centerOptions,
            onDismiss = { state.pickFeedCenter = false },
            onPick = { selection ->
                App.settings.applyFeedCenterTab(selection)
                state.feedCenterTab = selection
                state.pickFeedCenter = false
            },
        )
    }

    if (state.pickFeedRight) {
        FeedTabPicker(
            title = "微博右侧栏内容",
            selected = state.feedRightTab,
            options = rightOptions,
            onDismiss = { state.pickFeedRight = false },
            onPick = { selection ->
                App.settings.applyFeedRightTab(selection)
                state.feedRightTab = selection
                state.pickFeedRight = false
            },
        )
    }

    if (state.pickAccentColor) {
        AccentColorPickerDialog(
            currentArgb = state.accentColor,
            onDismiss = { state.pickAccentColor = false },
            onConfirm = { picked ->
                App.settings.applyAccentColor(picked)
                state.accentColor = picked
                state.pickAccentColor = false
            },
        )
    }

    if (state.pickSpecialFollowNotifyMode) {
        SpecialFollowNotifyModePickerSheet(
            selected = state.specialFollowNotifyMode,
            onDismiss = { state.pickSpecialFollowNotifyMode = false },
            onPick = { mode ->
                state.specialFollowNotifyMode = mode
                App.settings.applySpecialFollowNotifyMode(mode)
                state.pickSpecialFollowNotifyMode = false
            },
        )
    }

    if (state.pickChatUnreadPromptThreshold) {
        ChatUnreadPromptThresholdDialog(
            current = state.chatUnreadPromptThreshold,
            onDismiss = { state.pickChatUnreadPromptThreshold = false },
            onConfirm = { value ->
                state.chatUnreadPromptThreshold = value
                App.settings.applyChatUnreadPromptThreshold(value)
                state.pickChatUnreadPromptThreshold = false
            },
        )
    }
}

@Composable
private fun ChatUnreadPromptThresholdDialog(
    current: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val initial = clampChatUnreadPromptThreshold(current)
    var show by remember { mutableStateOf(false) }
    var apply by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    var useCustom by remember { mutableStateOf(initial !in ChatUnreadPromptThresholdPresets) }
    var selectedPreset by remember {
        mutableIntStateOf(
            if (initial in ChatUnreadPromptThresholdPresets) initial else DefaultChatUnreadPromptThreshold,
        )
    }
    var customInput by remember { mutableStateOf(initial.toString()) }
    var customError by remember { mutableStateOf<String?>(null) }
    var resultValue by remember { mutableIntStateOf(initial) }
    LaunchedEffect(Unit) { show = true }

    val scheme = COUITheme.colorScheme
    val textMargin = DialogDefaults.insideMargin.width

    OverlayDialog(
        show = show,
        title = "未读提示最小条数",
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                if (apply) onConfirm(resultValue) else onDismiss()
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("chat_unread_threshold_dialog"),
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "聊天内未读分割线与右上角定位提示共用该阈值",
                    fontSize = 12.sp,
                    color = scheme.onSurfaceSecondary,
                    modifier = Modifier.padding(start = textMargin, end = textMargin, bottom = 6.dp),
                )
                ChatUnreadPromptThresholdPresets.forEach { preset ->
                    val isSelected = !useCustom && selectedPreset == preset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.RadioButton) {
                                useCustom = false
                                selectedPreset = preset
                                customError = null
                            }
                            .padding(horizontal = textMargin, vertical = 12.dp)
                            .testTag("chat_unread_threshold_preset_$preset"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(
                            text = if (preset == DefaultChatUnreadPromptThreshold) "$preset 条（默认）" else "$preset 条",
                            fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                            color = if (isSelected) scheme.primary else scheme.onSurface,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.RadioButton) {
                            useCustom = true
                            customError = null
                        }
                        .padding(horizontal = textMargin, vertical = 12.dp)
                        .testTag("chat_unread_threshold_custom_option"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = useCustom,
                        onClick = null,
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = "自定义条数",
                        fontWeight = if (useCustom) FontWeight.Medium else FontWeight.Normal,
                        color = if (useCustom) scheme.primary else scheme.onSurface,
                    )
                }
                if (useCustom) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = textMargin, end = textMargin, top = 2.dp, bottom = 8.dp),
                    ) {
                        TextField(
                            value = customInput,
                            onValueChange = { raw ->
                                customInput = raw
                                customError = null
                            },
                            label = "条数（$MinChatUnreadPromptThreshold - $MaxChatUnreadPromptThreshold）",
                            backgroundMode = TextFieldMode.Line,
                            insideMargin = DpSize(0.dp, 8.dp),
                            colors = TextFieldDefaults.textFieldColors(
                                unfocusedBorderColor = scheme.onSurfaceSecondary.copy(alpha = 0.45f),
                            ),
                            singleLine = true,
                            showClearButton = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("chat_unread_threshold_custom_input"),
                        )
                        customError?.let { msg ->
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = msg,
                                fontSize = 12.sp,
                                color = scheme.error,
                            )
                        }
                    }
                }
            }
            DialogButtonBar(
                negative = DialogButtonBarAction(text = "取消", onClick = { show = false }),
                positive = DialogButtonBarAction(
                    text = "确定",
                    onClick = {
                        if (useCustom) {
                            val parsed = parseChatUnreadPromptThresholdInput(customInput)
                            if (parsed == null) {
                                customError = "请输入 $MinChatUnreadPromptThreshold 至 $MaxChatUnreadPromptThreshold 之间的整数"
                            } else {
                                resultValue = parsed
                                apply = true
                                show = false
                            }
                        } else {
                            resultValue = selectedPreset
                            apply = true
                            show = false
                        }
                    },
                ),
            )
        }
    }
}

@Composable
private fun SpecialFollowNotifyModePickerSheet(
    selected: SpecialFollowNotifyMode,
    onDismiss: () -> Unit,
    onPick: (SpecialFollowNotifyMode) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<SpecialFollowNotifyMode?>(null) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }

    val scheme = COUITheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val sheetBgColor = if (isDark) scheme.background else scheme.surfaceContainer
    val cardColor = if (isDark) scheme.surfaceContainer else scheme.surface

    OverlayBottomSheet(
        show = show,
        title = "特别关注新微博",
        backgroundColor = sheetBgColor,
        showDragHandle = true,
        insideMargin = DpSize(16.dp, 0.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                val picked = result
                if (picked != null) onPick(picked) else onDismiss()
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 4.dp, bottom = 16.dp)
                .testTag("special_follow_notify_sheet"),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = CardDefaults.GroupCornerRadius,
                insideMargin = PaddingValues(0.dp),
                colors = CardDefaults.defaultColors(
                    color = cardColor,
                    contentColor = scheme.onSurface,
                    pressedColor = scheme.surfaceContainerHigh,
                ),
                weight = CardDefaults.GroupWeight,
            ) {
                SpecialFollowNotifyMode.entries.forEachIndexed { index, mode ->
                    val isSelected = mode == selected
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.RadioButton) {
                                result = mode
                                show = false
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("special_follow_notify_option_${mode.key}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = mode.label,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                                color = if (isSelected) scheme.primary else scheme.onSurface,
                            )
                            Text(
                                text = mode.summary,
                                fontSize = 12.sp,
                                color = scheme.onSurfaceSecondary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        RadioButton(
                            selected = isSelected,
                            onClick = null,
                        )
                    }
                    if (index < SpecialFollowNotifyMode.entries.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = scheme.dividerLine,
                            thickness = 0.5.dp,
                        )
                    }
                }
            }
        }
    }
}

private val RainbowSwatchColors = listOf(
    Color(0xFFFF3B30),
    Color(0xFFFF9500),
    Color(0xFFFFCC00),
    Color(0xFF34C759),
    Color(0xFF00C7BE),
    Color(0xFF007AFF),
    Color(0xFFAF52DE),
    Color(0xFFFF3B30),
)

/**
 * 自定义强调色弹窗：支持常用色板快选（含「Jeb_」动态循环）、HSV 三通道微调与十六进制色号输入。
 */
@Composable
private fun AccentColorPickerDialog(
    currentArgb: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    var apply by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }

    val dark = isDarkTheme()
    val themePrimary = COUITheme.colorScheme.primary
    var pickedArgb by remember { mutableIntStateOf(currentArgb) }
    val initialColor = when (currentArgb) {
        0 -> DefaultAccentSwatchColor
        AccentHueCycle -> themePrimary
        else -> Color(currentArgb)
    }
    val initialHsv = remember {
        FloatArray(3).also { argbToHsv(initialColor.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var brightness by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexInput by remember { mutableStateOf(formatHexColor(initialColor.toArgb())) }

    val isHueCycle = pickedArgb == AccentHueCycle
    LaunchedEffect(isHueCycle, dark) {
        if (!isHueCycle) return@LaunchedEffect
        val startMs = currentTimeMillis()
        val startHue = hue
        while (true) {
            val elapsed = currentTimeMillis() - startMs
            val nextHue = (startHue + elapsed / 100f) % 360f
            val cycleRgb = hueCycleArgb(nextHue, dark)
            val hsv = FloatArray(3)
            argbToHsv(cycleRgb, hsv)
            hue = hsv[0]
            saturation = hsv[1]
            brightness = hsv[2]
            hexInput = formatHexColor(cycleRgb)
            kotlinx.coroutines.delay(120L)
        }
    }

    val previewColor = when (pickedArgb) {
        0 -> DefaultAccentSwatchColor
        AccentHueCycle -> Color(hueCycleArgb(hue, dark))
        else -> Color(pickedArgb)
    }

    fun selectArgb(argb: Int) {
        pickedArgb = argb
        if (argb == AccentHueCycle) return
        val displayArgb = if (argb == 0) DefaultAccentSwatchColor.toArgb() else argb
        val hsv = FloatArray(3)
        argbToHsv(displayArgb, hsv)
        hue = hsv[0]
        saturation = hsv[1]
        brightness = hsv[2]
        hexInput = formatHexColor(displayArgb)
    }

    fun updateFromHsv() {
        val c = hsvToArgb(hue, saturation, brightness)
        pickedArgb = c
        hexInput = formatHexColor(c)
    }

    OverlayDialog(
        show = show,
        title = null,
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                if (apply) onConfirm(pickedArgb) else onDismiss()
            }
        },
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 6.dp),
            ) {
                Text(
                    text = "强调色",
                    fontSize = COUITheme.textStyles.title4.fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = DialogDefaults.titleColor(),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center),
                )
                val canReset = pickedArgb != 0
                HighlightedIconButton(
                    onClick = { selectArgb(0) },
                    size = 36.dp,
                    enabled = canReset,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .alpha(if (canReset) 1f else 0.36f)
                        .testTag("accent_reset_default"),
                ) {
                    Icon(
                        imageVector = COUIIcons.Undo,
                        contentDescription = "恢复默认",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(previewColor)
                            .border(1.dp, COUITheme.colorScheme.outline, CircleShape),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = accentColorSummary(pickedArgb),
                            fontSize = 14.sp,
                            color = COUITheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = CoboIcons.SuperTopic,
                                contentDescription = null,
                                tint = previewColor,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "超话  #话题#  @用户",
                                fontSize = 12.sp,
                                color = previewColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AccentPresets.chunked(5).forEachIndexed { rowIdx, rowPresets ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            rowPresets.forEachIndexed { colIdx, preset ->
                                val presetIndex = rowIdx * 5 + colIdx
                                val isRainbowPreset = preset.argb == AccentHueCycle
                                val swatchColor = when (preset.argb) {
                                    0 -> DefaultAccentSwatchColor
                                    AccentHueCycle -> previewColor
                                    else -> Color(preset.argb)
                                }
                                val selected = when (preset.argb) {
                                    0 -> pickedArgb == 0
                                    AccentHueCycle -> pickedArgb == AccentHueCycle
                                    else -> pickedArgb != 0 && pickedArgb != AccentHueCycle &&
                                        (pickedArgb or 0xFF000000.toInt()) == preset.argb
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { selectArgb(preset.argb) }
                                        .padding(horizontal = 2.dp, vertical = 4.dp)
                                        .testTag("accent_preset_$presetIndex"),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .then(
                                                if (isRainbowPreset) {
                                                    Modifier.background(Brush.sweepGradient(RainbowSwatchColors))
                                                } else {
                                                    Modifier.background(swatchColor)
                                                },
                                            )
                                            .then(
                                                if (selected) {
                                                    Modifier.border(2.dp, COUITheme.colorScheme.onSurface, CircleShape)
                                                } else {
                                                    Modifier.border(1.dp, COUITheme.colorScheme.outline, CircleShape)
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = CoboIcons.Check,
                                                contentDescription = "已选",
                                                tint = if (!isRainbowPreset && swatchColor.luminance() > 0.55f) {
                                                    Color(0xE6000000)
                                                } else {
                                                    Color.White
                                                },
                                                modifier = Modifier.size(16.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = preset.label,
                                        fontSize = 10.sp,
                                        color = if (selected) {
                                            COUITheme.colorScheme.onSurface
                                        } else {
                                            COUITheme.colorScheme.onSurfaceSecondary
                                        },
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                TextField(
                    value = hexInput,
                    onValueChange = { raw ->
                        val cleaned = raw.uppercase().take(7)
                        hexInput = cleaned
                        parseHexColor(cleaned)?.let { parsed ->
                            pickedArgb = parsed
                            val hsv = FloatArray(3)
                            argbToHsv(parsed, hsv)
                            hue = hsv[0]
                            saturation = hsv[1]
                            brightness = hsv[2]
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("accent_hex_input"),
                    label = "十六进制色号 (#RRGGBB)",
                    backgroundMode = TextFieldMode.Line,
                    showClearButton = true,
                    insideMargin = DpSize(0.dp, 8.dp),
                    colors = TextFieldDefaults.textFieldColors(
                        borderColor = previewColor,
                        unfocusedBorderColor = COUITheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.45f),
                    ),
                    singleLine = true,
                )

                AccentSliderRow(
                    label = "色相",
                    valueText = "${hue.toInt()}°",
                    value = hue,
                    valueRange = 0f..360f,
                    accentColor = previewColor,
                    onValueChange = {
                        hue = it
                        updateFromHsv()
                    },
                )
                AccentSliderRow(
                    label = "饱和度",
                    valueText = "${(saturation * 100).toInt()}%",
                    value = saturation,
                    valueRange = 0f..1f,
                    accentColor = previewColor,
                    onValueChange = {
                        saturation = it
                        updateFromHsv()
                    },
                )
                AccentSliderRow(
                    label = "明度",
                    valueText = "${(brightness * 100).toInt()}%",
                    value = brightness,
                    valueRange = 0f..1f,
                    accentColor = previewColor,
                    onValueChange = {
                        brightness = it
                        updateFromHsv()
                    },
                )
            }
            Spacer(Modifier.height(6.dp))
            DialogButtonBar(
                negative = DialogButtonBarAction(text = "取消", onClick = { show = false }),
                positive = DialogButtonBarAction(
                    text = "确定",
                    onClick = {
                        apply = true
                        show = false
                    },
                ),
            )
        }
    }
}

@Composable
private fun AccentSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, fontSize = 12.sp, color = COUITheme.colorScheme.onSurfaceSecondary)
            Text(valueText, fontSize = 12.sp, color = COUITheme.colorScheme.onSurfaceSecondary)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.sliderColors(foregroundColor = accentColor),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private sealed interface HotBoardEditorRow {
    val key: Any

    data class Board(val tab: HotBoardTab) : HotBoardEditorRow {
        override val key: Any get() = tab
    }

    data object VerticalDividerHeader : HotBoardEditorRow {
        override val key: Any get() = "__vertical_divider_header__"
    }

    data object VerticalStatus : HotBoardEditorRow {
        override val key: Any get() = "__vertical_status__"
    }
}

/**
 * 热搜榜单二级设置页：
 * - 顶部提供「添加垂类榜」开关，开启后自动拉取 `232992` 下所有可用垂类分榜；
 * - 下方同一张列表卡片里通过分割线把垂类榜明细直接列在下方，支持点击勾选或长按直接拖到上方，
 *   与全部热搜、文娱、ACG、科技、体育等常规榜单平级混排，每个选中的垂类榜都会作为独立标签页展示。
 */
@Composable
private fun HotBoardsSettingsScreen(nav: NavState) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)

    val addVertical = App.settings.addVerticalHotBoards
    val enabledTabs = App.settings.hotBoardTabs

    var draggingAny by remember { mutableStateOf(false) }
    var discoveredVertical by remember { mutableStateOf(App.repo.cachedVerticalHotBoardOptions()) }
    var verticalLoading by remember { mutableStateOf(false) }
    var verticalError by remember { mutableStateOf<String?>(null) }
    var listViewportTopPx by remember { mutableFloatStateOf(0f) }
    var listViewportBottomPx by remember { mutableFloatStateOf(0f) }

    fun reloadVertical(force: Boolean) {
        scope.launch {
            verticalLoading = true
            verticalError = null
            runCatching { App.repo.fetchVerticalHotBoardOptions(force = force) }
                .onSuccess { options -> discoveredVertical = options }
                .onFailure { err ->
                    verticalError = err.message?.takeIf { it.isNotBlank() } ?: "拉取失败"
                }
            verticalLoading = false
        }
    }

    LaunchedEffect(addVertical) {
        if (!addVertical) return@LaunchedEffect
        if (discoveredVertical.isNotEmpty()) return@LaunchedEffect
        reloadVertical(force = false)
    }

    // 合并自动拉取的实时垂类榜与用户已保存的垂类榜，避免离线/加载中时丢失已选垂类项。
    val allVerticalTabs = remember(discoveredVertical, enabledTabs) {
        val byKey = LinkedHashMap<String, HotBoardTab.Vertical>()
        discoveredVertical.forEach { byKey[it.key] = HotBoardTab.Vertical(it.key) }
        enabledTabs.filterIsInstance<HotBoardTab.Vertical>().forEach { tab ->
            if (tab.key !in byKey) byKey[tab.key] = tab
        }
        byKey.values.toList()
    }
    val addedVerticalCount = remember(enabledTabs) { enabledTabs.count { it.isVertical } }
    val switchSummary = when {
        !addVertical -> "开启后自动拉取电影、剧集、动漫、品牌等垂类分榜，可在本页直接拖到上方排布"
        verticalLoading && allVerticalTabs.isEmpty() -> "正在自动拉取可用垂类榜…"
        verticalError != null && allVerticalTabs.isEmpty() -> "自动拉取失败（$verticalError），可在下方重试"
        allVerticalTabs.isNotEmpty() -> "已自动拉取 ${allVerticalTabs.size} 个垂类榜 · 已添加 $addedVerticalCount 个"
        else -> "暂未发现可用垂类榜，可点下方重新拉取"
    }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor()).testTag("hot_boards_settings_screen")) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            LazyColumn(
                state = listState,
                userScrollEnabled = !draggingAny,
                modifier = Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords ->
                        val top = coords.positionInWindow().y
                        listViewportTopPx = top
                        listViewportBottomPx = top + coords.size.height.toFloat()
                    }
                    .scrollEndHaptic()
                    .overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = "点击勾选或长按上下拖动即可调整热搜标签栏顺序；开启「添加垂类榜」后，可直接把下方垂类榜逐个点选或长按拖到上方排布。",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        SettingsSwitchRow(
                            checked = addVertical,
                            onCheckedChange = { App.settings.applyAddVerticalHotBoards(it) },
                            title = "添加垂类榜",
                            summary = switchSummary,
                            modifier = Modifier.testTag("hot_boards_add_vertical_switch"),
                            cardListPosition = CardListPosition.Full,
                        )
                    }
                }

                item {
                    HotBoardOrderEditorCard(
                        standardItems = HotBoardTab.AllStandardTabs,
                        verticalItems = allVerticalTabs,
                        showVerticalSection = addVertical,
                        verticalLoading = verticalLoading,
                        verticalError = verticalError,
                        enabledItems = enabledTabs,
                        listState = listState,
                        viewportTopPx = listViewportTopPx,
                        viewportBottomPx = listViewportBottomPx,
                        topBarHeightPx = with(LocalDensity.current) { topBarHeight.toPx() },
                        onUpdate = { App.settings.applyHotBoardTabs(it) },
                        onRefreshVertical = { if (!verticalLoading) reloadVertical(force = true) },
                        onDraggingChange = { draggingAny = it },
                    )
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(
                    ownerKey = "hot_boards_settings",
                    topButtons = listOf(
                        backRailButton { nav.pop() },
                        textRailButton("重置", onClick = { App.settings.resetHotBoards() }, slotKey = "reset"),
                    ),
                )
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    SmallTopAppBar(
                        title = "热搜榜单",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        actions = {
                            if (!railActive) {
                                TextButton(
                                    text = "重置",
                                    onClick = { App.settings.resetHotBoards() },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

/**
 * 统一的热搜榜单排序卡片：
 * - 上方为已启用榜单（标准榜与垂类分榜平级混排，可自由拖拽排序）；
 * - 中间为未启用的标准榜；
 * - 开启「添加垂类榜」后，通过分割线把所有未启用的垂类分榜列在下方，
 *   支持单击直接勾选，也支持长按跨过分割线直接拖入上方任意位置，并带边缘自动滚动。
 */
@Composable
private fun HotBoardOrderEditorCard(
    standardItems: List<HotBoardTab.Standard>,
    verticalItems: List<HotBoardTab.Vertical>,
    showVerticalSection: Boolean,
    verticalLoading: Boolean,
    verticalError: String?,
    enabledItems: List<HotBoardTab>,
    listState: LazyListState,
    viewportTopPx: Float,
    viewportBottomPx: Float,
    topBarHeightPx: Float,
    onUpdate: (List<HotBoardTab>) -> Unit,
    onRefreshVertical: () -> Unit,
    onDraggingChange: (Boolean) -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val currentEnabled by rememberUpdatedState(enabledItems)
    val currentOnUpdate by rememberUpdatedState(onUpdate)
    val currentOnDraggingChange by rememberUpdatedState(onDraggingChange)
    val currentViewportTop by rememberUpdatedState(viewportTopPx)
    val currentViewportBottom by rememberUpdatedState(viewportBottomPx)

    var draggingItem by remember { mutableStateOf<HotBoardTab?>(null) }
    var dragOrder by remember { mutableStateOf<List<HotBoardTab>?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeights = remember { mutableStateMapOf<HotBoardTab, Float>() }
    val rowTops = remember { mutableStateMapOf<HotBoardTab, Float>() }
    val rowWindowTops = remember { mutableStateMapOf<HotBoardTab, Float>() }

    val activeEnabled = dragOrder ?: enabledItems
    val uncheckedStandard = standardItems.filter { it !in activeEnabled }
    val uncheckedVertical = if (showVerticalSection) verticalItems.filter { it !in activeEnabled } else emptyList()

    val rows = buildList<HotBoardEditorRow> {
        activeEnabled.forEach { add(HotBoardEditorRow.Board(it)) }
        uncheckedStandard.forEach { add(HotBoardEditorRow.Board(it)) }
        if (showVerticalSection) {
            add(HotBoardEditorRow.VerticalDividerHeader)
            if (verticalItems.isEmpty()) {
                add(HotBoardEditorRow.VerticalStatus)
            } else {
                uncheckedVertical.forEach { add(HotBoardEditorRow.Board(it)) }
            }
        }
    }

    val emptyPromoteThresholdPx = with(density) { 28.dp.toPx() }
    val autoScrollEdgePx = with(density) { 84.dp.toPx() }
    val autoScrollMaxSpeedPx = with(density) { 14.dp.toPx() }

    fun stepDrag(item: HotBoardTab) {
        var cur = dragOrder ?: currentEnabled
        var idx = cur.indexOf(item)
        // 未勾选的项（含分割线下方垂类榜）往上拖进已启用区域时自动勾选并接管排序。
        if (idx < 0) {
            val origTop = rowTops[item] ?: return
            val draggedTop = origTop + dragOffsetY
            if (cur.isNotEmpty()) {
                val lastEnabled = cur.last()
                val lastTop = rowTops[lastEnabled] ?: return
                val lastH = rowHeights[lastEnabled] ?: return
                val enabledBottom = lastTop + lastH
                if (draggedTop < enabledBottom) {
                    cur = cur + item
                    dragOrder = cur
                    dragOffsetY += (origTop - enabledBottom)
                    idx = cur.lastIndex
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                } else {
                    return
                }
            } else if (dragOffsetY < -emptyPromoteThresholdPx) {
                val topAnchor = rowTops.values.minOrNull() ?: 0f
                cur = listOf(item)
                dragOrder = cur
                dragOffsetY += (origTop - topAnchor)
                idx = 0
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else {
                return
            }
        }

        while (idx in 0 until cur.lastIndex) {
            val nextH = rowHeights[cur[idx + 1]] ?: break
            if (dragOffsetY > nextH * 0.5f) {
                cur = cur.toMutableList().apply { add(idx + 1, removeAt(idx)) }
                dragOrder = cur
                dragOffsetY -= nextH
                idx++
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else {
                break
            }
        }
        while (idx > 0) {
            val prevH = rowHeights[cur[idx - 1]] ?: break
            if (dragOffsetY < -prevH * 0.5f) {
                cur = cur.toMutableList().apply { add(idx - 1, removeAt(idx)) }
                dragOrder = cur
                dragOffsetY += prevH
                idx--
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            } else {
                break
            }
        }
    }

    fun finishDrag(commit: Boolean) {
        val result = dragOrder
        draggingItem = null
        dragOrder = null
        dragOffsetY = 0f
        currentOnDraggingChange(false)
        if (commit && result != null && result != currentEnabled) {
            currentOnUpdate(result)
        }
    }

    // 拖拽到视口上下边缘时自动平滑滚动列表，方便把底部的垂类榜一路拖到顶部。
    LaunchedEffect(draggingItem) {
        val item = draggingItem ?: return@LaunchedEffect
        while (draggingItem == item) {
            withFrameNanos { }
            val winTop = rowWindowTops[item] ?: continue
            val rowH = rowHeights[item] ?: 0f
            val draggedWinTop = winTop + dragOffsetY
            val draggedWinBottom = draggedWinTop + rowH
            val topTrigger = currentViewportTop + topBarHeightPx + autoScrollEdgePx
            val bottomTrigger = currentViewportBottom - autoScrollEdgePx
            val scrollDelta = when {
                topTrigger > 0f && draggedWinTop < topTrigger -> {
                    val ratio = ((topTrigger - draggedWinTop) / autoScrollEdgePx).coerceIn(0.15f, 1f)
                    -autoScrollMaxSpeedPx * ratio
                }
                bottomTrigger > topTrigger && draggedWinBottom > bottomTrigger -> {
                    val ratio = ((draggedWinBottom - bottomTrigger) / autoScrollEdgePx).coerceIn(0.15f, 1f)
                    autoScrollMaxSpeedPx * ratio
                }
                else -> 0f
            }
            if (scrollDelta != 0f) {
                val consumed = listState.scrollBy(scrollDelta)
                if (consumed != 0f) {
                    dragOffsetY += consumed
                    stepDrag(item)
                }
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = CardDefaults.GroupCornerRadius,
        insideMargin = PaddingValues(vertical = 4.dp),
        colors = wallpaperCardColors(),
        weight = CardDefaults.GroupWeight,
    ) {
        rows.forEach { row ->
            key(row.key) {
                when (row) {
                    HotBoardEditorRow.VerticalDividerHeader -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 2.dp)
                                .testTag("hot_boards_vertical_divider"),
                        ) {
                            HorizontalDivider(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (verticalItems.isNotEmpty()) {
                                        "垂类榜（共 ${verticalItems.size} 项）"
                                    } else {
                                        "垂类榜"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = COUITheme.colorScheme.onSurfaceSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (verticalLoading) "拉取中…" else "重新拉取",
                                    fontSize = 12.sp,
                                    color = COUITheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(enabled = !verticalLoading, onClick = onRefreshVertical)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    HotBoardEditorRow.VerticalStatus -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val statusText = when {
                                verticalLoading -> "正在自动拉取可用垂类榜…"
                                verticalError != null -> "垂类榜拉取失败（$verticalError）"
                                else -> "暂未获取到可用垂类榜"
                            }
                            Text(
                                text = statusText,
                                fontSize = 13.sp,
                                color = COUITheme.colorScheme.onSurfaceSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            if (!verticalLoading) {
                                Text(
                                    text = "重试",
                                    fontSize = 13.sp,
                                    color = COUITheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable(onClick = onRefreshVertical)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }

                    is HotBoardEditorRow.Board -> {
                        val item = row.tab
                        val enabledIndex = activeEnabled.indexOf(item)
                        val checked = enabledIndex >= 0
                        val isDragging = draggingItem == item
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    rowHeights[item] = coords.size.height.toFloat()
                                    rowTops[item] = coords.positionInParent().y
                                    rowWindowTops[item] = coords.positionInWindow().y
                                }
                                .zIndex(if (isDragging) 1f else 0f)
                                .graphicsLayer {
                                    if (isDragging) {
                                        translationY = dragOffsetY
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                        alpha = 0.94f
                                    }
                                }
                                .then(
                                    if (isDragging) {
                                        Modifier
                                            .padding(horizontal = 6.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(COUITheme.colorScheme.primary.copy(alpha = 0.08f))
                                    } else {
                                        Modifier
                                    },
                                )
                                // 所有榜单行共用同一调用点与 pointerInput，跨分割线拖入上方时不会打断手势。
                                .pointerInput(item) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggingItem = item
                                            dragOrder = currentEnabled
                                            dragOffsetY = 0f
                                            currentOnDraggingChange(true)
                                        },
                                        onDrag = { change, dragAmount ->
                                            if (draggingItem != item) return@detectDragGesturesAfterLongPress
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            stepDrag(item)
                                        },
                                        onDragEnd = { finishDrag(commit = true) },
                                        onDragCancel = { finishDrag(commit = false) },
                                    )
                                }
                                .clickable(enabled = draggingItem == null) {
                                    val next = if (checked) enabledItems - item else enabledItems + item
                                    onUpdate(next)
                                }
                                .padding(
                                    horizontal = if (isDragging) 10.dp else 16.dp,
                                    vertical = 12.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                state = if (checked) ToggleableState.On else ToggleableState.Off,
                                onClick = null,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = item.label,
                                fontSize = 15.sp,
                                color = if (checked) COUITheme.colorScheme.onSurface else COUITheme.colorScheme.onSurfaceSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            if (checked) {
                                DragHandleIndicator(active = isDragging)
                            } else {
                                Text(
                                    text = if (item.isVertical) "长按拖入" else "已隐藏",
                                    fontSize = 12.sp,
                                    color = COUITheme.colorScheme.onSurfaceSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 「本地关注」取数账号选择。和 [FeedTabPicker] 同一套弹窗：胶囊高亮能按住上下拖着换项，
 * 选中项先记下来，等窗口收完再交出去，避免和关闭动画抢时序。
 */
@Composable
private fun LocalFollowPicker(
    accounts: List<Account>,
    selectedUid: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }
    OverlayDialog(
        show = show,
        title = "本地关注使用账号",
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                val uid = result
                if (uid != null) onPick(uid) else onDismiss()
            }
        },
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth(),
                propagateMinConstraints = true,
            ) {
                ListPopupColumn {
                    val optionCount = accounts.size + 1
                    val actionIconTint = COUITheme.colorScheme.onSurfaceContainer
                    DropdownImpl(
                        item = DropdownItem(
                            text = "跟随当前账号",
                            icon = { iconModifier ->
                                Box(iconModifier.size(28.dp), contentAlignment = Alignment.Center) {
                                    Icon(COUIIcons.Refresh, null, Modifier.size(20.dp), tint = actionIconTint)
                                }
                            },
                        ),
                        optionSize = optionCount,
                        isSelected = selectedUid.isBlank(),
                        index = 0,
                        modifier = Modifier.testTag("local_follow_follow_current"),
                        groupKey = "local-follow-accounts",
                        onSelectedIndexChange = {
                            result = ""
                            show = false
                        },
                    )
                    accounts.forEachIndexed { i, account ->
                        DropdownImpl(
                            item = DropdownItem(
                                text = account.name.ifBlank { "UID ${account.uid}" },
                                summary = if (account.name.isBlank()) null else "UID ${account.uid}",
                                icon = { iconModifier ->
                                    Box(iconModifier, contentAlignment = Alignment.Center) {
                                        Avatar(account.avatar, 28.dp)
                                    }
                                },
                            ),
                            optionSize = optionCount,
                            isSelected = account.uid == selectedUid,
                            index = i + 1,
                            modifier = Modifier.testTag("local_follow_option_${account.uid}"),
                            groupKey = "local-follow-accounts",
                            onSelectedIndexChange = {
                                result = accounts[it - 1].uid
                                show = false
                            },
                        )
                    }
                }
            }
            DialogButtonBar(
                negative = DialogButtonBarAction(text = "取消", onClick = { show = false }),
                positive = null,
            )
        }
    }
}

@Composable
private fun FeedTabPicker(
    title: String,
    selected: FeedTabSelection,
    options: List<FeedTabSelection>,
    onDismiss: () -> Unit,
    onPick: (FeedTabSelection) -> Unit,
) {
    OptionPicker(
        title = title,
        options = options.map { it.key to it.label },
        selectedKey = selected.key,
        tagPrefix = "feed_tab",
        groupKey = "feed-tabs",
        summaryOf = { key -> if (options.firstOrNull { it.key == key }?.isGroup == true) "关注分组" else null },
        onDismiss = onDismiss,
        onPick = { key -> options.firstOrNull { it.key == key }?.let(onPick) ?: onDismiss() },
    )
}

/** 单列选项弹窗：[options] 是 key 到显示文案，选中项等窗口收完再交出去。 */
@Composable
private fun OptionPicker(
    title: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    tagPrefix: String,
    groupKey: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
    /** 第二行小字，没有就不显示。 */
    summaryOf: (String) -> String? = { null },
) {
    var show by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }

    OverlayDialog(
        show = show,
        title = title,
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                val picked = result
                if (picked != null) onPick(picked) else onDismiss()
            }
        },
    ) {
        Column {
            // 和三点菜单同一套：ListPopupColumn 自己铺胶囊高亮和上下拖选的手势，
            // DropdownImpl 负责选中态的勾和蓝字。propagateMinConstraints 把对话框的宽度
            // 传给列，否则列会缩到弹层的最小宽度（约 168dp）。
            // 不给高度设上限：设了就会变成可滚动，而滚动和「按住上下拖选」抢同一个手势，
            // 拖不动。整张表一口气排完才拖得起来。
            Box(
                Modifier
                    .fillMaxWidth(),
                propagateMinConstraints = true,
            ) {
                ListPopupColumn {
                    options.forEachIndexed { index, (key, label) ->
                        DropdownImpl(
                            item = DropdownItem(text = label, summary = summaryOf(key)),
                            optionSize = options.size,
                            isSelected = key == selectedKey,
                            index = index,
                            modifier = Modifier.testTag("${tagPrefix}_option_$key"),
                            groupKey = groupKey,
                            onSelectedIndexChange = {
                                result = options[it].first
                                show = false
                            },
                        )
                    }
                }
            }
            DialogButtonBar(
                negative = DialogButtonBarAction(text = "取消", onClick = { show = false }),
                positive = null,
            )
        }
    }
}

@Composable
fun PredictiveBackSettingsScreen(nav: NavState) {
    var predictiveBack by remember { mutableStateOf(App.settings.predictiveBack) }
    var predictiveBackCardFling by remember { mutableStateOf(App.settings.predictiveBackCardFling) }
    var predictiveBackImageFling by remember { mutableStateOf(App.settings.predictiveBackImageFling) }
    var backdropStyle by remember { mutableStateOf(App.settings.predictiveBackBackdropStyle) }
    var pickBackdropStyle by remember { mutableStateOf(false) }
    val blurEffects = blurEffectsEnabled()

    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val styleSummary: (PredictiveBackBackdropStyle) -> String = { style ->
        val base = when (style) {
            PredictiveBackBackdropStyle.Coui -> "页面切换用遮罩压暗，卡片展开/返回用背景模糊"
            PredictiveBackBackdropStyle.Blur -> "页面切换与卡片展开/返回均使用背景模糊"
            PredictiveBackBackdropStyle.Dim -> "页面切换与卡片展开/返回均使用黑色遮罩压暗"
            PredictiveBackBackdropStyle.None -> "不叠加底层模糊或遮罩"
        }
        val needsBlur = style == PredictiveBackBackdropStyle.Coui || style == PredictiveBackBackdropStyle.Blur
        if (needsBlur && !blurEffects) "$base（当前全局模糊已关闭，将自动降级为压暗）" else base
    }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text(
                        text = "配置侧滑返回、卡片展开缩回的底层过渡与跟手效果。",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        SwitchPreference(
                            checked = predictiveBack,
                            onCheckedChange = {
                                predictiveBack = it
                                App.settings.applyPredictiveBack(it)
                            },
                            title = "预测性返回手势",
                            summary = "侧滑返回时跟手预览",
                            modifier = Modifier.testTag("settings_predictive_back"),
                            cardListPosition = CardListPosition.Full,
                        )
                    }
                }

                item {
                    SectionTitle("背景过渡")
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        ArrowPreference(
                            title = "底层过渡风格",
                            summary = styleSummary(backdropStyle),
                            statusText = backdropStyle.label,
                            modifier = Modifier.testTag("settings_predictive_back_backdrop_style"),
                            cardListPosition = CardListPosition.Full,
                            onClick = { pickBackdropStyle = true },
                        )
                    }
                }

                item {
                    AnimatedVisibility(visible = predictiveBack) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("跟手轨迹")
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = CardDefaults.GroupCornerRadius,
                                insideMargin = PaddingValues(0.dp),
                                colors = wallpaperCardColors(),
                                weight = CardDefaults.GroupWeight,
                            ) {
                                SwitchPreference(
                                    checked = predictiveBackCardFling,
                                    onCheckedChange = {
                                        predictiveBackCardFling = it
                                        App.settings.applyPredictiveBackCardFling(it)
                                    },
                                    title = "卡片返回跟手",
                                    summary = "详情页侧滑顺势回缩",
                                    modifier = Modifier.testTag("settings_predictive_back_card_fling"),
                                    cardListPosition = CardListPosition.Head,
                                )
                                SwitchPreference(
                                    checked = predictiveBackImageFling,
                                    onCheckedChange = {
                                        predictiveBackImageFling = it
                                        App.settings.applyPredictiveBackImageFling(it)
                                    },
                                    title = "看图返回跟手",
                                    summary = "看图页侧滑缩回原图",
                                    modifier = Modifier.testTag("settings_predictive_back_image_fling"),
                                    cardListPosition = CardListPosition.Tail,
                                )
                            }
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(
                    ownerKey = "predictive_back_settings",
                    topButtons = listOf(backRailButton { nav.pop() }),
                )
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    SmallTopAppBar(
                        title = "预测性返回手势设置",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                    )
                }
            }
        }
    }

    if (pickBackdropStyle) {
        OptionPicker(
            title = "底层过渡风格",
            options = PredictiveBackBackdropStyle.entries.map { it.key to it.label },
            selectedKey = backdropStyle.key,
            tagPrefix = "predictive_back_backdrop",
            groupKey = "predictive_back_backdrop_style",
            summaryOf = { key ->
                when (PredictiveBackBackdropStyle.fromKey(key)) {
                    PredictiveBackBackdropStyle.Coui -> "页面切换压暗 · 卡片展开/返回模糊"
                    PredictiveBackBackdropStyle.Blur -> "页面切换与卡片展开/返回均模糊"
                    PredictiveBackBackdropStyle.Dim -> "页面切换与卡片展开/返回均压暗"
                    PredictiveBackBackdropStyle.None -> "关闭底层模糊与遮罩"
                }
            },
            onDismiss = { pickBackdropStyle = false },
            onPick = { key ->
                val picked = PredictiveBackBackdropStyle.fromKey(key)
                backdropStyle = picked
                App.settings.applyPredictiveBackBackdropStyle(picked)
                pickBackdropStyle = false
            },
        )
    }
}

@Composable
fun MediaTopBarSettingsScreen(nav: NavState) {
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val videoButtons = App.settings.videoTopBarButtons
    val imageButtons = App.settings.imageTopBarButtons
    val showCounter = App.settings.imageTopBarShowCounter
    var draggingAny by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            LazyColumn(
                state = listState,
                userScrollEnabled = !draggingAny,
                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = "勾选需要显示的按钮，长按已勾选项目并上下拖动即可调整从左到右的排列顺序。",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                item {
                    SectionTitle("视频播放顶栏")
                }

                item {
                    Text(
                        text = "倍速调节已固定放在播放页底栏；竖屏时前 2 个已选按钮直接显示在右上角，其余自动收进「更多」菜单，横屏时全部直接展开。",
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                item {
                    TopBarOrderEditorCard(
                        allItems = VideoTopBarButton.entries,
                        enabledItems = videoButtons,
                        labelOf = { it.label },
                        onUpdate = { App.settings.applyVideoTopBarButtons(it) },
                        onDraggingChange = { draggingAny = it },
                    )
                }

                item {
                    SectionTitle("看图页顶栏")
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        SwitchPreference(
                            checked = showCounter,
                            onCheckedChange = { App.settings.applyImageTopBarShowCounter(it) },
                            title = "多图显示页码",
                            summary = "单图自动隐藏",
                            cardListPosition = CardListPosition.Full,
                        )
                    }
                }

                item {
                    TopBarOrderEditorCard(
                        allItems = ImageTopBarButton.entries,
                        enabledItems = imageButtons,
                        labelOf = { it.label },
                        summaryOf = { it.summary },
                        onUpdate = { App.settings.applyImageTopBarButtons(it) },
                        onDraggingChange = { draggingAny = it },
                    )
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(
                    ownerKey = "media_topbar_settings",
                    topButtons = listOf(
                        backRailButton { nav.pop() },
                        textRailButton("重置", onClick = { App.settings.resetMediaTopBarSettings() }, slotKey = "reset"),
                    ),
                )
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    SmallTopAppBar(
                        title = "媒体顶栏",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        actions = {
                            if (!railActive) {
                                TextButton(
                                    text = "重置",
                                    onClick = { App.settings.resetMediaTopBarSettings() },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun <T : Any> TopBarOrderEditorCard(
    allItems: List<T>,
    enabledItems: List<T>,
    labelOf: (T) -> String,
    summaryOf: ((T) -> String)? = null,
    onUpdate: (List<T>) -> Unit,
    onDraggingChange: (Boolean) -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val currentEnabled by rememberUpdatedState(enabledItems)
    val currentOnUpdate by rememberUpdatedState(onUpdate)
    val currentOnDraggingChange by rememberUpdatedState(onDraggingChange)

    var draggingItem by remember { mutableStateOf<T?>(null) }
    var dragOrder by remember { mutableStateOf<List<T>?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeights = remember { mutableStateMapOf<T, Float>() }

    val activeEnabled = dragOrder ?: enabledItems
    val orderedRows = activeEnabled + allItems.filter { it !in activeEnabled }

    fun finishDrag(commit: Boolean) {
        val result = dragOrder
        draggingItem = null
        dragOrder = null
        dragOffsetY = 0f
        currentOnDraggingChange(false)
        if (commit && result != null && result != currentEnabled) {
            currentOnUpdate(result)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = CardDefaults.GroupCornerRadius,
        insideMargin = PaddingValues(vertical = 4.dp),
        colors = wallpaperCardColors(),
        weight = CardDefaults.GroupWeight,
    ) {
        orderedRows.forEach { item ->
            key(item) {
                val enabledIndex = activeEnabled.indexOf(item)
                val checked = enabledIndex >= 0
                val isDragging = draggingItem == item
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { rowHeights[item] = it.size.height.toFloat() }
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            if (isDragging) {
                                translationY = dragOffsetY
                                scaleX = 1.02f
                                scaleY = 1.02f
                                alpha = 0.94f
                            }
                        }
                        .then(
                            if (isDragging) {
                                Modifier
                                    .padding(horizontal = 6.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(COUITheme.colorScheme.primary.copy(alpha = 0.08f))
                            } else {
                                Modifier
                            },
                        )
                        .then(
                            if (checked) {
                                Modifier.pointerInput(item) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            if (item !in currentEnabled) return@detectDragGesturesAfterLongPress
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            draggingItem = item
                                            dragOrder = currentEnabled
                                            dragOffsetY = 0f
                                            currentOnDraggingChange(true)
                                        },
                                        onDrag = { change, dragAmount ->
                                            if (draggingItem != item) return@detectDragGesturesAfterLongPress
                                            change.consume()
                                            dragOffsetY += dragAmount.y
                                            var cur = dragOrder ?: currentEnabled
                                            var idx = cur.indexOf(item)
                                            while (idx in 0 until cur.lastIndex) {
                                                val nextH = rowHeights[cur[idx + 1]] ?: break
                                                if (dragOffsetY > nextH * 0.5f) {
                                                    cur = cur.toMutableList().apply { add(idx + 1, removeAt(idx)) }
                                                    dragOrder = cur
                                                    dragOffsetY -= nextH
                                                    idx++
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                } else {
                                                    break
                                                }
                                            }
                                            while (idx > 0) {
                                                val prevH = rowHeights[cur[idx - 1]] ?: break
                                                if (dragOffsetY < -prevH * 0.5f) {
                                                    cur = cur.toMutableList().apply { add(idx - 1, removeAt(idx)) }
                                                    dragOrder = cur
                                                    dragOffsetY += prevH
                                                    idx--
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                } else {
                                                    break
                                                }
                                            }
                                        },
                                        onDragEnd = { finishDrag(commit = true) },
                                        onDragCancel = { finishDrag(commit = false) },
                                    )
                                }
                            } else {
                                Modifier
                            },
                        )
                        .clickable(enabled = draggingItem == null) {
                            val next = if (checked) enabledItems - item else enabledItems + item
                            onUpdate(next)
                        }
                        .padding(
                            horizontal = if (isDragging) 10.dp else 16.dp,
                            vertical = 12.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        state = if (checked) ToggleableState.On else ToggleableState.Off,
                        onClick = null,
                    )
                    Spacer(Modifier.width(12.dp))
                    val summary = summaryOf?.invoke(item)?.trim().orEmpty()
                    if (summary.isNotEmpty()) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = labelOf(item),
                                fontSize = 15.sp,
                                color = if (checked) COUITheme.colorScheme.onSurface else COUITheme.colorScheme.onSurfaceSecondary,
                            )
                            Text(
                                text = summary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                color = COUITheme.colorScheme.onSurfaceSecondary,
                            )
                        }
                    } else {
                        Text(
                            text = labelOf(item),
                            fontSize = 15.sp,
                            color = if (checked) COUITheme.colorScheme.onSurface else COUITheme.colorScheme.onSurfaceSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (checked) {
                        DragHandleIndicator(active = isDragging)
                    } else {
                        Text(
                            text = "已隐藏",
                            fontSize = 12.sp,
                            color = COUITheme.colorScheme.onSurfaceSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DragHandleIndicator(active: Boolean) {
    val tint = if (active) {
        COUITheme.colorScheme.primary
    } else {
        COUITheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.45f)
    }
    Column(
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        repeat(3) {
            Box(
                Modifier
                    .width(16.dp)
                    .height(1.8.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(tint),
            )
        }
    }
}

@Composable
fun BottomBarOrderSettingsScreen(nav: NavState) {
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val savedOrder = App.settings.bottomBarOrder
    val leftAction = App.settings.bottomLeftAction
    val showHomeBottomLeftBall = App.settings.showHomeBottomLeftBall
    var previewOrder by remember(savedOrder) { mutableStateOf(savedOrder) }
    var draggingAny by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            LazyColumn(
                state = listState,
                userScrollEnabled = !draggingAny,
                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = "自由选择底栏中放置的导航项或二级页面快捷入口（至少 ${BottomBarItem.MinCount} 项，最多 ${BottomBarItem.MaxCount} 项）：前 3 项显示在主底栏，第 4 项作为右下角融合球单击功能，第 4～10 项均可通过长按右下角融合球选择；左下角融合球固定。长按已选项目并上下拖动即可调整顺序。",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                item {
                    SectionTitle("底栏实时预览")
                }

                item {
                    BottomBarOrderPreviewCard(
                        order = previewOrder,
                        leftAction = leftAction,
                        showLeftBall = showHomeBottomLeftBall,
                    )
                }

                item {
                    SectionTitle("已放在底栏（${previewOrder.size} / ${BottomBarItem.MaxCount}，至少 ${BottomBarItem.MinCount} 项）")
                }

                item {
                    BottomBarOrderEditorCard(
                        order = savedOrder,
                        onPreviewChange = { previewOrder = it },
                        onCommit = {
                            previewOrder = it
                            App.settings.applyBottomBarOrder(it)
                        },
                        onRemove = { item ->
                            if (savedOrder.size <= BottomBarItem.MinCount) {
                                App.toast("底栏至少保留 ${BottomBarItem.MinCount} 个项目")
                            } else {
                                val next = savedOrder.filter { it != item }
                                previewOrder = next
                                App.settings.applyBottomBarOrder(next)
                            }
                        },
                        onDraggingChange = { draggingAny = it },
                    )
                }

                BottomBarCategory.entries.forEach { category ->
                    val categoryItems = BottomBarItem.entries.filter { it.category == category }
                    if (categoryItems.isNotEmpty()) {
                        item(key = "header_${category.name}") {
                            SectionTitle("可选项目 · ${category.label}")
                        }
                        item(key = "card_${category.name}") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = CardDefaults.GroupCornerRadius,
                                insideMargin = PaddingValues(0.dp),
                                colors = wallpaperCardColors(),
                                weight = CardDefaults.GroupWeight,
                            ) {
                                categoryItems.forEachIndexed { idx, option ->
                                    val selected = option in savedOrder
                                    SwitchPreference(
                                        checked = selected,
                                        onCheckedChange = { enable ->
                                            if (enable) {
                                                if (option !in savedOrder) {
                                                    if (savedOrder.size >= BottomBarItem.MaxCount) {
                                                        App.toast("底栏最多放置 ${BottomBarItem.MaxCount} 项（主栏 ${BottomBarItem.MinCount} 项 + 右下角融合球 ${BottomBarItem.MaxCount - BottomBarItem.MinCount} 项），请先移出 1 项")
                                                    } else {
                                                        val next = savedOrder + option
                                                        previewOrder = next
                                                        App.settings.applyBottomBarOrder(next)
                                                    }
                                                }
                                            } else {
                                                if (option in savedOrder) {
                                                    if (savedOrder.size <= BottomBarItem.MinCount) {
                                                        App.toast("底栏至少保留 ${BottomBarItem.MinCount} 个项目")
                                                    } else {
                                                        val next = savedOrder.filter { it != option }
                                                        previewOrder = next
                                                        App.settings.applyBottomBarOrder(next)
                                                    }
                                                }
                                            }
                                        },
                                        title = option.label,
                                        summary = option.description,
                                        startAction = {
                                            Icon(
                                                imageVector = bottomBarPreviewIcon(option),
                                                contentDescription = null,
                                                tint = if (selected) COUITheme.colorScheme.primary else COUITheme.colorScheme.onSurfaceSecondary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        },
                                        modifier = Modifier.testTag("bottom_bar_option_${option.key}"),
                                        cardListPosition = cardListPositionOf(idx, categoryItems.size),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                val resetBottomBar = {
                    App.settings.resetBottomBarOrder()
                    previewOrder = BottomBarItem.DefaultOrder
                }
                PublishVerticalRailTopButtons(
                    ownerKey = "bottom_bar_order_settings",
                    topButtons = listOf(
                        backRailButton { nav.pop() },
                        textRailButton("重置", onClick = resetBottomBar, slotKey = "reset"),
                    ),
                )
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    SmallTopAppBar(
                        title = "底栏自定义",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        actions = {
                            if (!railActive) {
                                TextButton(
                                    text = "重置",
                                    onClick = resetBottomBar,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

private fun bottomBarPreviewIcon(item: BottomBarItem) = bottomBarItemIcon(item)

private fun bottomLeftPreviewIcon(action: BottomLeftAction) = when (action) {
    BottomLeftAction.Refresh -> COUIIcons.Refresh
    BottomLeftAction.Search -> COUIIcons.Search
    BottomLeftAction.Favorites -> CoboIcons.Star
    BottomLeftAction.Anywhere -> CoboIcons.Anywhere
}

@Composable
private fun BottomBarOrderPreviewCard(
    order: List<BottomBarItem>,
    leftAction: BottomLeftAction,
    showLeftBall: Boolean = true,
) {
    val normalized = BottomBarItem.normalize(order)
    val scheme = COUITheme.colorScheme
    val pillBg = scheme.surfaceContainerHigh
    CoboFeedCardSurface(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // 左下角融合球（不参与排序；隐藏时不保留左侧占位）
            if (showLeftBall) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(pillBg.copy(alpha = 0.65f))
                        .border(1.dp, scheme.dividerLine.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = bottomLeftPreviewIcon(leftAction),
                        contentDescription = leftAction.label,
                        tint = scheme.onSurfaceSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // 中间主胶囊（前 3 项）
            val primaryItems = normalized.take(BottomBarItem.MinCount)
            val highlightedItem = primaryItems.firstOrNull { it == BottomBarItem.Feed } ?: primaryItems.firstOrNull()
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(pillBg)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                primaryItems.forEach { item ->
                    val highlighted = item == highlightedItem
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = bottomBarPreviewIcon(item),
                            contentDescription = item.label,
                            tint = if (highlighted) scheme.primary else scheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (highlighted) scheme.primary else scheme.onSurfaceSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // 右侧独立圆钮（第 4 项单击；第 4~10 项长按展开）
            val trailing = normalized.getOrNull(BottomBarItem.MinCount)
            val extraTrailingCount = (normalized.size - BottomBarItem.MinCount - 1).coerceAtLeast(0)
            if (trailing != null) {
                Box(
                    modifier = Modifier.size(46.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(pillBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = bottomBarPreviewIcon(trailing),
                            contentDescription = trailing.label,
                            tint = scheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (extraTrailingCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(scheme.primary)
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "+$extraTrailingCount",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBarOrderEditorCard(
    order: List<BottomBarItem>,
    onPreviewChange: (List<BottomBarItem>) -> Unit,
    onCommit: (List<BottomBarItem>) -> Unit,
    onRemove: (BottomBarItem) -> Unit,
    onDraggingChange: (Boolean) -> Unit = {},
) {
    val normalized = BottomBarItem.normalize(order)
    val canRemove = normalized.size > BottomBarItem.MinCount
    DraggableOrderCard(
        items = normalized,
        onPreviewChange = onPreviewChange,
        onCommit = onCommit,
        onDraggingChange = onDraggingChange,
    ) { index, item, isDragging ->
        val slotCaption = when (index) {
            0 -> "主栏第 1 位"
            1 -> "主栏第 2 位"
            2 -> "主栏第 3 位"
            3 -> if (normalized.size > 4) "右下角融合球（单击直达 · 长按第 1 项）" else "右下角独立圆钮"
            else -> "长按右下角融合球 · 第 ${index - 2} 项"
        }
        Icon(
            imageVector = bottomBarPreviewIcon(item),
            contentDescription = null,
            tint = if (isDragging) COUITheme.colorScheme.primary else COUITheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = COUITheme.colorScheme.onSurface,
            )
            Text(
                text = slotCaption,
                fontSize = 12.sp,
                color = COUITheme.colorScheme.onSurfaceSecondary,
            )
        }
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(onClick = { onRemove(item) })
                .testTag("bottom_bar_remove_${item.key}"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = COUIIcons.Close,
                contentDescription = "移出底栏",
                tint = COUITheme.colorScheme.onSurfaceSecondary.copy(alpha = if (canRemove) 0.85f else 0.3f),
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(4.dp))
        DragHandleIndicator(active = isDragging)
    }
}

/** 通用长按上下拖动排序卡片（底栏自定义与中间栏列表编辑共用）。 */
@Composable
private fun <T : Any> DraggableOrderCard(
    items: List<T>,
    onPreviewChange: (List<T>) -> Unit,
    onCommit: (List<T>) -> Unit,
    onDraggingChange: (Boolean) -> Unit = {},
    rowContent: @Composable RowScope.(index: Int, item: T, isDragging: Boolean) -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val currentOrder by rememberUpdatedState(items)
    val currentOnPreview by rememberUpdatedState(onPreviewChange)
    val currentOnCommit by rememberUpdatedState(onCommit)
    val currentOnDragging by rememberUpdatedState(onDraggingChange)

    var draggingItem by remember { mutableStateOf<T?>(null) }
    var dragOrder by remember { mutableStateOf<List<T>?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeights = remember { mutableStateMapOf<T, Float>() }

    val displayOrder = dragOrder ?: currentOrder

    fun finishDrag(commit: Boolean) {
        val result = dragOrder
        draggingItem = null
        dragOrder = null
        dragOffsetY = 0f
        currentOnDragging(false)
        if (commit && result != null && result != currentOrder) {
            currentOnCommit(result)
        } else {
            currentOnPreview(currentOrder)
        }
    }

    CoboFeedCardSurface(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(vertical = 4.dp),
    ) {
        displayOrder.forEachIndexed { index, item ->
            key(item) {
                val isDragging = draggingItem == item
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { rowHeights[item] = it.size.height.toFloat() }
                        .zIndex(if (isDragging) 1f else 0f)
                        .graphicsLayer {
                            if (isDragging) {
                                translationY = dragOffsetY
                                scaleX = 1.02f
                                scaleY = 1.02f
                                alpha = 0.94f
                            }
                        }
                        .then(
                            if (isDragging) {
                                Modifier
                                    .padding(horizontal = 6.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(scheme.primary.copy(alpha = 0.08f))
                            } else {
                                Modifier
                            },
                        )
                        .pointerInput(item) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    draggingItem = item
                                    dragOrder = currentOrder
                                    dragOffsetY = 0f
                                    currentOnDragging(true)
                                },
                                onDrag = { change, dragAmount ->
                                    if (draggingItem != item) return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    dragOffsetY += dragAmount.y
                                    var cur = dragOrder ?: currentOrder
                                    var idx = cur.indexOf(item)
                                    while (idx in 0 until cur.lastIndex) {
                                        val nextH = rowHeights[cur[idx + 1]] ?: break
                                        if (dragOffsetY > nextH * 0.5f) {
                                            cur = cur.toMutableList().apply { add(idx + 1, removeAt(idx)) }
                                            dragOrder = cur
                                            currentOnPreview(cur)
                                            dragOffsetY -= nextH
                                            idx++
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else {
                                            break
                                        }
                                    }
                                    while (idx > 0) {
                                        val prevH = rowHeights[cur[idx - 1]] ?: break
                                        if (dragOffsetY < -prevH * 0.5f) {
                                            cur = cur.toMutableList().apply { add(idx - 1, removeAt(idx)) }
                                            dragOrder = cur
                                            currentOnPreview(cur)
                                            dragOffsetY += prevH
                                            idx--
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        } else {
                                            break
                                        }
                                    }
                                },
                                onDragEnd = { finishDrag(commit = true) },
                                onDragCancel = { finishDrag(commit = false) },
                            )
                        }
                        .padding(
                            horizontal = if (isDragging) 10.dp else 16.dp,
                            vertical = 13.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    rowContent(index, item, isDragging)
                }
            }
        }
    }
}

private fun formatCenterMenuSummary(): String {
    val active = App.settings.centerMenuItems
    val hiddenBuiltin = FeedTabItem.DefaultCenterMenuItems.size - active.size
    val hiddenGroups = App.settings.hiddenCenterGroupIds.size
    val hiddenTotal = hiddenBuiltin + hiddenGroups
    return if (hiddenTotal <= 0) {
        "全部显示（可排序或移除不用的分组）"
    } else {
        "已保留 ${active.size} 项内置分类，已隐藏 $hiddenTotal 项"
    }
}

/** C11: 「设置 → 微博浏览 → 编辑中间栏列表」页面。 */
@Composable
fun CenterMenuSettingsScreen(nav: NavState) {
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val scope = rememberCoroutineScope()
    val guest = App.repo.guest
    val savedItems = App.settings.centerMenuItems
    val hiddenGroupIds = App.settings.hiddenCenterGroupIds
    var draggingAny by remember { mutableStateOf(false) }

    var followGroups by remember { mutableStateOf<List<FollowGroup>>(emptyList()) }
    var groupsLoading by remember { mutableStateOf(false) }
    var groupsError by remember { mutableStateOf<String?>(null) }
    var deletingGroup by remember { mutableStateOf<FollowGroup?>(null) }
    var deletingBusy by remember { mutableStateOf(false) }

    fun loadGroups(force: Boolean = false) {
        if (guest || groupsLoading) return
        scope.launch {
            groupsLoading = true
            groupsError = null
            runCatching { App.repo.followGroups(force = force) }
                .onSuccess { followGroups = it }
                .onFailure { groupsError = it.message ?: "关注分组加载失败" }
            groupsLoading = false
        }
    }

    LaunchedEffect(guest) {
        if (!guest) loadGroups(force = false)
    }

    val removedBuiltins = FeedTabItem.DefaultCenterMenuItems.filter { it !in savedItems }
    val canRemoveBuiltin = savedItems.size > 1

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            LazyColumn(
                state = listState,
                userScrollEnabled = !draggingAny,
                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = "自定义主页顶栏中间菜单中显示的分类与关注分组。点右侧按钮可移除或加回不用的分类，长按可上下拖动调整顺序。",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                item {
                    SectionTitle("已显示在中间栏（${savedItems.size} 项，至少保留 1 项）")
                }

                item {
                    DraggableOrderCard(
                        items = savedItems,
                        onPreviewChange = {},
                        onCommit = { next -> App.settings.applyCenterMenuItems(next) },
                        onDraggingChange = { draggingAny = it },
                    ) { index, item, isDragging ->
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = FeedTabItem.centerMenuLabel(item),
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = COUITheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (index == 0) "菜单第 1 位" else "菜单第 ${index + 1} 位",
                                fontSize = 12.sp,
                                color = COUITheme.colorScheme.onSurfaceSecondary,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable {
                                    if (!canRemoveBuiltin) {
                                        App.toast("中间栏列表至少保留 1 个分类")
                                    } else {
                                        App.settings.applyCenterMenuItems(savedItems.filter { it != item })
                                    }
                                }
                                .testTag("center_menu_remove_${item.key}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = COUIIcons.Close,
                                contentDescription = "移除分类",
                                tint = COUITheme.colorScheme.onSurfaceSecondary.copy(alpha = if (canRemoveBuiltin) 0.85f else 0.3f),
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        DragHandleIndicator(active = isDragging)
                    }
                }

                if (removedBuiltins.isNotEmpty()) {
                    item {
                        SectionTitle("已隐藏的分类（${removedBuiltins.size} 项）")
                    }
                    item {
                        CoboFeedCardSurface(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(vertical = 4.dp),
                        ) {
                            removedBuiltins.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            App.settings.applyCenterMenuItems(savedItems + item)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 13.dp)
                                        .testTag("center_menu_add_${item.key}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = FeedTabItem.centerMenuLabel(item),
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = COUITheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        imageVector = COUIIcons.Add,
                                        contentDescription = "加回列表",
                                        tint = COUITheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (!guest) {
                    item {
                        SectionTitle("自建关注分组（开关控制是否显示在菜单，垃圾桶图标删除账号分组）")
                    }
                    item {
                        CoboFeedCardSurface(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(vertical = 4.dp),
                        ) {
                            when {
                                groupsLoading && followGroups.isEmpty() -> {
                                    Text(
                                        text = "正在加载关注分组…",
                                        fontSize = 14.sp,
                                        color = COUITheme.colorScheme.onSurfaceSecondary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    )
                                }
                                groupsError != null && followGroups.isEmpty() -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { loadGroups(force = true) }
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${groupsError}（点此重试）",
                                            fontSize = 14.sp,
                                            color = COUITheme.colorScheme.onSurfaceSecondary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(
                                            imageVector = COUIIcons.Refresh,
                                            contentDescription = "重试",
                                            tint = COUITheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                followGroups.isEmpty() -> {
                                    Text(
                                        text = "当前账号暂无自建关注分组",
                                        fontSize = 14.sp,
                                        color = COUITheme.colorScheme.onSurfaceSecondary,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    )
                                }
                                else -> {
                                    followGroups.forEach { group ->
                                        val visibleInMenu = group.gid !in hiddenGroupIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 10.dp)
                                                .testTag("center_menu_group_${group.gid}"),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = group.title,
                                                    fontSize = 15.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = COUITheme.colorScheme.onSurface,
                                                )
                                                Text(
                                                    text = if (visibleInMenu) "显示在中间栏菜单" else "已从中间栏菜单隐藏",
                                                    fontSize = 12.sp,
                                                    color = COUITheme.colorScheme.onSurfaceSecondary,
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(CircleShape)
                                                    .clickable(enabled = !deletingBusy) { deletingGroup = group }
                                                    .testTag("center_menu_delete_group_${group.gid}"),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = COUIIcons.Delete,
                                                    contentDescription = "删除自建分组",
                                                    tint = COUITheme.colorScheme.onSurfaceSecondary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Switch(
                                                checked = visibleInMenu,
                                                onCheckedChange = { showInMenu ->
                                                    val nextHidden = if (showInMenu) {
                                                        hiddenGroupIds - group.gid
                                                    } else {
                                                        hiddenGroupIds + group.gid
                                                    }
                                                    App.settings.applyHiddenCenterGroupIds(nextHidden)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                val resetCenterMenu = {
                    App.settings.resetCenterMenuItems()
                    App.toast("已恢复默认中间栏列表")
                }
                PublishVerticalRailTopButtons(
                    ownerKey = "center_menu_settings",
                    topButtons = listOf(
                        backRailButton { nav.pop() },
                        textRailButton("重置", onClick = resetCenterMenu, slotKey = "reset"),
                    ),
                )
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    SmallTopAppBar(
                        title = "编辑中间栏列表",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        actions = {
                            if (!railActive) {
                                TextButton(
                                    text = "重置",
                                    onClick = resetCenterMenu,
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    deletingGroup?.let { target ->
        ConfirmDialog(
            title = "删除自建关注分组",
            message = "确定删除「${target.title}」？组内关注的人会回到未分组，且该操作会同步到微博账号。",
            confirmText = if (deletingBusy) "删除中…" else "删除",
            onDismiss = { if (!deletingBusy) deletingGroup = null },
            onConfirm = {
                if (deletingBusy) return@ConfirmDialog
                scope.launch {
                    deletingBusy = true
                    runCatching { App.repo.deleteProfileGroup(target.gid) }
                        .onSuccess {
                            followGroups = followGroups.filterNot { it.gid == target.gid }
                            App.settings.applyHiddenCenterGroupIds(hiddenGroupIds - target.gid)
                            if (App.settings.feedCenterTab.group?.gid == target.gid) {
                                App.settings.applyFeedCenterTab(
                                    FeedTabSelection(savedItems.firstOrNull() ?: FeedTabItem.Follow),
                                )
                            }
                            deletingGroup = null
                            App.toast("已删除分组「${target.title}」")
                        }
                        .onFailure {
                            App.toast(it.message ?: "删除分组失败")
                        }
                    deletingBusy = false
                }
            },
        )
    }
}

private fun formatStatusMoreMenuSummary(): String {
    val total = StatusMoreMenuItem.entries.size
    val hidden = App.settings.hiddenStatusMoreMenuItems.size
    val visible = (total - hidden).coerceAtLeast(0)
    return if (hidden == 0) "全部显示（$total 项）" else "已显示 $visible/$total 项"
}

private fun statusMoreMenuItemIcon(item: StatusMoreMenuItem) = when (item) {
    StatusMoreMenuItem.ShareCard -> COUIIcons.Forward
    StatusMoreMenuItem.ShareLink -> COUIIcons.Share
    StatusMoreMenuItem.ShareToDm -> CoboIcons.MessagesOutline
    StatusMoreMenuItem.CopyText -> COUIIcons.Copy
    StatusMoreMenuItem.CopyLink -> COUIIcons.Copy
    StatusMoreMenuItem.LocalFavorite -> CoboIcons.Star
    StatusMoreMenuItem.CloudFavorite -> CoboIcons.Cloud
    StatusMoreMenuItem.ReadLater -> CoboIcons.Bookmark
    StatusMoreMenuItem.Follow -> CoboIcons.Follow
    StatusMoreMenuItem.NotInterested -> CoboIcons.Block
    StatusMoreMenuItem.LocalMute -> CoboIcons.Block
    StatusMoreMenuItem.Report -> COUIIcons.Report
    StatusMoreMenuItem.Edit -> COUIIcons.Edit
    StatusMoreMenuItem.Delete -> COUIIcons.Delete
}

/** 「设置 → 微博浏览 → 卡片与正文 → 自定义微博菜单」页面（也可由微博菜单底部「自定义」直达）。 */
@Composable
fun StatusMoreMenuSettingsScreen(nav: NavState) {
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val hiddenItems = App.settings.hiddenStatusMoreMenuItems
    val total = StatusMoreMenuItem.entries.size
    val visibleCount = (total - hiddenItems.size).coerceAtLeast(0)

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = "选择需要在长按微博或右上角三点菜单中显示的选项；菜单底部的「自定义」入口始终保留，方便随时调整。",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                item {
                    SectionTitle("菜单选项（已显示 $visibleCount/$total 项）")
                }

                item {
                    CoboFeedCardSurface(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(vertical = 4.dp),
                    ) {
                        StatusMoreMenuItem.entries.forEach { item ->
                            val visible = item !in hiddenItems
                            val toggle = {
                                val next = if (visible) hiddenItems + item else hiddenItems - item
                                App.settings.applyHiddenStatusMoreMenuItems(next)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { toggle() }
                                    .padding(horizontal = 16.dp, vertical = 11.dp)
                                    .testTag("status_menu_item_${item.key}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = statusMoreMenuItemIcon(item),
                                    contentDescription = null,
                                    tint = if (visible) {
                                        if (item == StatusMoreMenuItem.Report || item == StatusMoreMenuItem.Delete) {
                                            COUITheme.colorScheme.error
                                        } else {
                                            COUITheme.colorScheme.onSurfaceContainer
                                        }
                                    } else {
                                        COUITheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.45f)
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.label,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (visible) {
                                            COUITheme.colorScheme.onSurface
                                        } else {
                                            COUITheme.colorScheme.onSurfaceSecondary
                                        },
                                    )
                                    item.summary?.let { desc ->
                                        Text(
                                            text = desc,
                                            fontSize = 12.sp,
                                            color = COUITheme.colorScheme.onSurfaceSecondary,
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = visible,
                                    onCheckedChange = { show ->
                                        val next = if (show) hiddenItems - item else hiddenItems + item
                                        App.settings.applyHiddenStatusMoreMenuItems(next)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                val resetMenu = {
                    App.settings.resetStatusMoreMenuItems()
                    App.toast("已恢复全部菜单选项")
                }
                PublishVerticalRailTopButtons(
                    ownerKey = "status_more_menu_settings",
                    topButtons = listOf(
                        backRailButton { nav.pop() },
                        textRailButton("重置", onClick = resetMenu, slotKey = "reset"),
                    ),
                )
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    SmallTopAppBar(
                        title = "自定义微博菜单",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        actions = {
                            if (!railActive) {
                                TextButton(
                                    text = "重置",
                                    onClick = resetMenu,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun WallpaperSettingsScreen(nav: NavState) {
    val scheme = COUITheme.colorScheme
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val scope = rememberCoroutineScope()
    val enabled = App.settings.feedWallpaperEnabled
    val version = App.settings.feedWallpaperVersion
    val scrimAlpha = App.settings.feedWallpaperScrimAlpha
    val blurDp = App.settings.feedWallpaperBlurDp
    val cardAlpha = App.settings.feedWallpaperCardAlpha
    val hasFile = remember(version, enabled) { FeedWallpaperStore.hasSavedFile() }
    val previewBitmap = rememberFeedWallpaperBitmap(requireEnabled = false)
    var saving by remember { mutableStateOf(false) }

    val pickWallpaper = rememberPhotoPicker(maxSelection = 1) { picked ->
        val media = picked.firstOrNull() ?: return@rememberPhotoPicker
        if (saving) return@rememberPhotoPicker
        saving = true
        scope.launch {
            try {
                val targetVersion = App.settings.feedWallpaperVersion + 1
                val saved = FeedWallpaperStore.save(media.bytes, nextVersion = targetVersion)
                if (saved != null) {
                    App.settings.markFeedWallpaperUpdated(enable = true)
                    App.toast("已设为微博页面背景")
                } else {
                    App.toast("图片格式不支持或已损坏")
                }
            } finally {
                saving = false
            }
        }
    }

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    SectionTitle("效果预览")
                }

                item {
                    FeedWallpaperPreviewCard(
                        bitmap = previewBitmap,
                        hasFile = hasFile,
                        enabled = enabled,
                        scrimAlpha = scrimAlpha,
                        blurDp = blurDp,
                        cardAlpha = cardAlpha,
                    )
                }

                item {
                    SectionTitle("壁纸图片")
                }

                item {
                    val rowCount = if (hasFile) 3 else 1
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        ArrowPreference(
                            title = if (hasFile) "更换壁纸" else "上传壁纸",
                            summary = if (saving) "正在处理图片…" else "从相册选择图片，作为全局页面背景",
                            enabled = !saving,
                            modifier = Modifier.testTag("wallpaper_pick_image"),
                            cardListPosition = cardListPositionOf(0, rowCount),
                            onClick = { pickWallpaper() },
                        )
                        if (hasFile) {
                            SwitchPreference(
                                checked = enabled,
                                onCheckedChange = { App.settings.applyFeedWallpaperEnabled(it) },
                                title = "启用自定义背景",
                                summary = "开启后显示在各页面底层",
                                modifier = Modifier.testTag("wallpaper_enabled_switch"),
                                cardListPosition = cardListPositionOf(1, rowCount),
                            )
                            ArrowPreference(
                                title = "清除壁纸",
                                summary = "删除已上传的壁纸并恢复默认背景",
                                titleColor = BasicComponentDefaults.titleColor(color = scheme.error),
                                modifier = Modifier.testTag("wallpaper_clear_image"),
                                cardListPosition = cardListPositionOf(2, rowCount),
                                onClick = {
                                    scope.launch {
                                        FeedWallpaperStore.clear()
                                        App.settings.clearFeedWallpaper()
                                        App.toast("已清除自定义背景")
                                    }
                                },
                            )
                        }
                    }
                }

                if (hasFile && enabled) {
                    item {
                        SectionTitle("显示效果")
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = CardDefaults.GroupCornerRadius,
                            insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            colors = wallpaperCardColors(),
                            weight = CardDefaults.GroupWeight,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                AccentSliderRow(
                                    label = "背景遮罩浓度",
                                    valueText = "${(scrimAlpha * 100).roundToInt()}%",
                                    value = scrimAlpha,
                                    valueRange = 0f..0.85f,
                                    accentColor = scheme.primary,
                                    onValueChange = { App.settings.applyFeedWallpaperScrimAlpha(it) },
                                )
                                AccentSliderRow(
                                    label = "背景模糊度",
                                    valueText = "${blurDp.roundToInt()} dp",
                                    value = blurDp,
                                    valueRange = 0f..24f,
                                    accentColor = scheme.primary,
                                    onValueChange = { App.settings.applyFeedWallpaperBlurDp(it) },
                                )
                                AccentSliderRow(
                                    label = "卡片不透明度",
                                    valueText = "${(cardAlpha * 100).roundToInt()}%",
                                    value = cardAlpha,
                                    valueRange = 0.45f..1f,
                                    accentColor = scheme.primary,
                                    onValueChange = { App.settings.applyFeedWallpaperCardAlpha(it) },
                                )
                            }
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(
                    ownerKey = "wallpaper_settings",
                    topButtons = buildList {
                        add(backRailButton { nav.pop() })
                        if (hasFile && enabled) {
                            add(textRailButton("重置", onClick = { App.settings.resetFeedWallpaperParameters() }, slotKey = "reset", contentDescription = "重置参数"))
                        }
                    },
                )
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    SmallTopAppBar(
                        title = "自定义背景",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        actions = {
                            if (!railActive && hasFile && enabled) {
                                TextButton(
                                    text = "重置参数",
                                    onClick = { App.settings.resetFeedWallpaperParameters() },
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FeedWallpaperPreviewCard(
    bitmap: ImageBitmap?,
    hasFile: Boolean,
    enabled: Boolean,
    scrimAlpha: Float,
    blurDp: Float,
    cardAlpha: Float,
) {
    val scheme = COUITheme.colorScheme
    val pageColor = pageContainerColor()
    val previewShape = RoundedCornerShape(CardDefaults.GroupCornerRadius)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(224.dp)
            .clip(previewShape)
            .background(pageColor)
            .border(1.dp, scheme.dividerLine, previewShape),
    ) {
        if (enabled && bitmap != null) {
            FeedWallpaperBackdrop(
                bitmap = bitmap,
                scrimAlpha = scrimAlpha,
                blurDp = blurDp,
                modifier = Modifier.matchParentSize(),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "微博",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "关注 · 推荐",
                        fontSize = 12.sp,
                        color = scheme.onSurfaceSecondary,
                    )
                }

                CompositionLocalProvider(
                    LocalFeedCardAlpha provides (if (enabled && bitmap != null) cardAlpha else 1f),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        repeat(2) { idx ->
                            CoboFeedCardSurface(
                                insideMargin = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(scheme.primary.copy(alpha = if (idx == 0) 0.25f else 0.16f)),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Box(
                                            Modifier
                                                .width(if (idx == 0) 88.dp else 72.dp)
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(scheme.onSurface.copy(alpha = 0.2f)),
                                        )
                                        Box(
                                            Modifier
                                                .fillMaxWidth(if (idx == 0) 0.85f else 0.65f)
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(scheme.onSurfaceSecondary.copy(alpha = 0.18f)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .height(22.dp)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainer.copy(alpha = 0.88f))
                        .border(0.5.dp, scheme.dividerLine, CircleShape),
                )
            }
        }

        if (!hasFile || !enabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 42.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh.copy(alpha = 0.9f))
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
                Text(
                    text = if (!hasFile) "尚未上传壁纸" else "自定义背景已关闭",
                    fontSize = 11.sp,
                    color = scheme.onSurfaceSecondary,
                )
            }
        }
    }
}

private fun argbToHsv(argb: Int, out: FloatArray) {
    val r = ((argb ushr 16) and 0xFF) / 255f
    val g = ((argb ushr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val delta = max - min
    val h = when {
        delta == 0f -> 0f
        max == r -> 60f * (((g - b) / delta) % 6f)
        max == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    val s = if (max == 0f) 0f else delta / max
    out[0] = h
    out[1] = s
    out[2] = max
}
