package com.cobo.app.ui

import com.cobo.app.platform.BackDispatcher
import com.cobo.app.platform.LocalBackDispatcher
import com.cobo.app.platform.LocalBackRouteIsTop
import com.cobo.app.platform.SafeAreaInsetsDp
import com.cobo.app.platform.ScreenCornerRadiiDp
import com.cobo.app.platform.VerticalBarEdge
import com.cobo.app.platform.copyToClipboard
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.parseUrlQueryParam
import com.cobo.app.platform.rememberDuoWindowGeometry
import com.cobo.app.platform.resolveActiveDivisionGap
import com.cobo.app.platform.resolveEffectiveVerticalBarEdge
import com.cobo.app.platform.resolveExpandedInlineHeader
import com.cobo.app.platform.resolveVerticalRailCameraCenterY
import com.cobo.app.platform.resolveVerticalRailCenterOffsetX
import com.cobo.app.platform.resolveVerticalRailTopOffset
import com.cobo.app.platform.scopedToHorizontalPane
import com.cobo.app.platform.setScreenOrientation

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.cobo.app.App
import com.cobo.app.data.AnywhereButtonTarget
import com.cobo.app.data.AnywhereContext
import com.cobo.app.data.AnywhereEngine
import com.cobo.app.data.BottomBarItem
import com.cobo.app.data.DetectedWeiboLink
import com.cobo.app.data.LandscapeLayoutMode
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.Pic
import com.cobo.app.data.ProfileGroupSelection
import com.cobo.app.data.ShareAction
import com.cobo.app.data.StatusMemory
import com.cobo.app.data.Updater
import com.cobo.app.data.decideShareAction
import com.cobo.app.data.normalizeWeiboMediaUrl
import com.cobo.app.data.PredictiveBackBackdropStyle
import com.cobo.app.data.superTopicId
import com.cobo.app.screen.AboutScreen
import com.cobo.app.screen.AccountsScreen
import com.cobo.app.screen.AnywhereActionSelectScreen
import com.cobo.app.screen.AnywherePageSelectScreen
import com.cobo.app.screen.AnywhereQuickPickerDialog
import com.cobo.app.screen.AnywhereRuleEditorScreen
import com.cobo.app.screen.AnywhereSettingsScreen
import com.cobo.app.screen.AnywhereSuperTopicSelectScreen
import com.cobo.app.screen.ChangelogScreen
import com.cobo.app.screen.ChatScreen
import com.cobo.app.screen.GroupHistorySearchScreen
import com.cobo.app.screen.GroupInfoScreen
import com.cobo.app.screen.GroupMembersScreen
import com.cobo.app.screen.ContainerScreen
import com.cobo.app.mcp.McpAppBridge
import com.cobo.app.screen.ContentFilterSettingsScreen
import com.cobo.app.screen.McpSettingsScreen
import com.cobo.app.screen.DetailScreen
import com.cobo.app.screen.DraftsScreen
import com.cobo.app.screen.EditHistoryScreen
import com.cobo.app.screen.FavoritesScreen
import com.cobo.app.screen.HistoryScreen
import com.cobo.app.screen.HotSearchScreen
import com.cobo.app.screen.ImageViewerScreen
import com.cobo.app.screen.LoginScreen
import com.cobo.app.screen.RiskVerifyPrompt
import com.cobo.app.screen.MessagesRouteScreen
import com.cobo.app.screen.MyLikesScreen
import com.cobo.app.screen.NearbyScreen
import com.cobo.app.screen.NotificationsScreen
import com.cobo.app.screen.MediaTopBarSettingsScreen
import com.cobo.app.screen.BottomBarOrderSettingsScreen
import com.cobo.app.screen.CenterMenuSettingsScreen
import com.cobo.app.screen.StatusMoreMenuSettingsScreen
import com.cobo.app.screen.ProfileMoreMenuSettingsScreen
import com.cobo.app.screen.PredictiveBackSettingsScreen
import com.cobo.app.screen.WallpaperSettingsScreen
import com.cobo.app.screen.ProfileScreen
import com.cobo.app.screen.PublishScreen
import com.cobo.app.screen.ReadLaterScreen
import com.cobo.app.screen.RelationsScreen
import com.cobo.app.screen.SettingsGroupScreen
import com.cobo.app.screen.SettingsSubPageScreen
import com.cobo.app.screen.SettingsScreen
import com.cobo.app.screen.SmsLoginScreen
import com.cobo.app.screen.TopicFeedScreen
import com.cobo.app.screen.TopicScreen
import com.cobo.app.screen.SuperTopicScreen
import com.cobo.app.screen.VideoScreen
import com.cobo.app.screen.VoteScreen
import com.cobo.app.screen.WebScreen
import com.cobo.app.ui.components.ComposerBottomSheet
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ImageSaver
import com.cobo.app.ui.components.LocalImageSaver
import com.cobo.app.ui.components.ProfileGroupDialogHost
import com.cobo.app.ui.components.SaveImageItem
import com.cobo.app.ui.components.SaveImagesMenu
import com.cobo.app.ui.components.UpdateDialog
import com.cobo.app.ui.components.rememberImageSaveState
import io.github.suqi8.coui.kmp.basic.LocalPlatformAppBarMaterialEnabled
import io.github.suqi8.coui.kmp.basic.LocalPlatformBottomBarMaterialEnabled
import io.github.suqi8.coui.kmp.basic.PreciseClickState
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.ToastHost
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.rememberToastHostState
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.layerBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Messages
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.squircle.SquircleDefaults
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.addSquircleRoundRect
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.COUIPopupUtils.Companion.COUIPopupHost
import io.github.suqi8.coui.kmp.utils.CardExpandBackdropStyle
import io.github.suqi8.coui.kmp.utils.PredictiveBackDragTracker
import io.github.suqi8.coui.kmp.utils.PredictiveBackMotionDefaults
import io.github.suqi8.coui.kmp.utils.CardExpandTransitionDefaults
import io.github.suqi8.coui.kmp.utils.isPredictiveBackBlurSupported
import io.github.suqi8.coui.kmp.utils.predictiveBackBackgroundScrim
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.time.TimeSource

/**
 * How far a back gesture must pull before the page sits back on its card. A release from there
 * returns for good: the frame is already home, so springing the page open again reads as a bug.
 */
internal const val LandedProgress = 0.2f

/**
 * The list's share of a wide window. Weights are relative: 0.72 against the pane's 1 leaves the
 * list about 42% — roughly 250dp on a 600dp window, 350dp on a phone in landscape.
 */
private const val ListPaneWeight = 0.72f
private const val DetailPaneWeight = 1f

@Composable
fun CoboRoot(
    floatingVideoController: FloatingVideoController = remember { FloatingVideoController() },
    onUpdateAutoPip: (Boolean, Float) -> Unit = { _, _ -> },
) {
    val nav = remember { NavState() }
    val mainPaneNav = remember(nav) { nav.mainPaneHost() }
    val backDispatcher = remember { BackDispatcher() }
    val scope = rememberCoroutineScope()
    SideEffect { nav.attach(scope) }
    androidx.compose.runtime.DisposableEffect(nav) {
        McpAppBridge.attachNav(nav)
        onDispose { McpAppBridge.detachNav(nav) }
    }
    TrackRecomposeCount("root")

    // The pane belongs to the tab it was opened from: switching tabs closes it, so the left list
    // and the right page never show two different sections.
    var lastMainTab by remember { mutableIntStateOf(nav.mainTab) }
    LaunchedEffect(nav.mainTab) {
        if (nav.mainTab != lastMainTab) {
            lastMainTab = nav.mainTab
            nav.dismissPane()
        }
    }

    // 启动时顺手续一次网页登录态。
    LaunchedEffect(Unit) { App.repo.refreshSessionIfStale() }

    // 启动时静默查一次更新：开关打开后每次启动应用自动发请求。
    LaunchedEffect(Unit) {
        if (!App.settings.autoCheckUpdate) return@LaunchedEffect
        App.checkUpdate(manual = false)
    }

    // 前台停留期间按设置周期同步一次未读数，供底栏/通知页/「我」页红点与角标实时刷新。
    val lifecycleOwner = LocalLifecycleOwner.current
    var appForeground by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> appForeground = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> appForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val unreadPollingEnabled = App.settings.foregroundUnreadPolling
    val unreadIntervalSec = App.settings.unreadForegroundIntervalSec
    val unreadSessionVersion = App.sessionVersion
    val unreadSessionUid = if (App.isRepoReady()) App.repo.currentUidOrNull() else null
    LaunchedEffect(appForeground, unreadPollingEnabled, unreadIntervalSec, unreadSessionUid, unreadSessionVersion) {
        if (!appForeground || !unreadPollingEnabled || unreadSessionUid.isNullOrBlank()) {
            return@LaunchedEffect
        }
        delay(500L)
        while (true) {
            if (App.isUnreadReady()) {
                // 未读接口必须绕过短期缓存，否则进入应用时拿到的首次数值会一直被复用。
                App.unread.refresh(force = true)
            }
            delay(unreadIntervalSec.coerceAtLeast(15) * 1000L)
        }
    }

    // The search field keeps focus after its result opens a page, and the IME's candidate bar
    // then floats over whatever is on top. Drop focus on every navigation.
    val focusManager = LocalFocusManager.current
    LaunchedEffect(nav.navigationVersion) { focusManager.clearFocus(force = true) }

    CoboPredictiveBackHandler(nav)

    val context = App.context
    val linkHandler = rememberLinkHandler(nav, scope, context)
    val mainLinkHandler = rememberLinkHandler(mainPaneNav, scope, context)

    SideEffect {
        AnywhereEngine.bind(nav, scope, linkHandler)
    }
    val topActiveEntry = nav.stack.lastOrNull { !it.exiting }
    LaunchedEffect(topActiveEntry?.id) {
        AnywhereEngine.onEnterRoute(topActiveEntry)
    }

    LaunchedEffect(App.deepLinkVersion) {
        val deepLink = App.consumeDeepLink() ?: return@LaunchedEffect
        val unwrapped = unwrapWeiboBrowserUrl(deepLink) ?: deepLink
        if (!isWeiboHomeLink(unwrapped)) {
            linkHandler(unwrapped)
        }
    }

    LaunchedEffect(App.openSettingsVersion) {
        if (!App.consumeOpenSettings()) return@LaunchedEffect
        nav.pushUnique(Route.Settings) { a, b -> a is Route.Settings && b is Route.Settings }
    }

    var pendingSharePrompt by remember { mutableStateOf<ShareAction.AskWeiboLinkOrCompose?>(null) }
    LaunchedEffect(App.shareVersion) {
        val share = App.consumeShare() ?: return@LaunchedEffect
        when (val action = decideShareAction(share, App.repo.guest)) {
            ShareAction.Empty -> Unit
            is ShareAction.OpenWeiboLink -> linkHandler(action.link.rawUrl)
            is ShareAction.AskWeiboLinkOrCompose -> pendingSharePrompt = action
            is ShareAction.Compose -> {
                if (App.repo.guest) {
                    App.toast("纯本地模式暂不支持发微博，请先登录")
                } else {
                    nav.push(Route.Publish(draft = action.text, initialMediaUris = action.imageUris))
                }
            }
        }
    }

    // 长按缩略图弹「保存原图 / 保存实况图」的菜单挂在根节点，任何页面都不用自己搭浮层。
    var saveTargets by remember { mutableStateOf<List<SaveImageItem>?>(null) }
    var saveIndex by remember { mutableIntStateOf(0) }
    var savePrecise by remember { mutableStateOf<PreciseClickState?>(null) }
    val saveState = rememberImageSaveState()
    val imageSaver = remember {
        ImageSaver { items, index, precise ->
            saveTargets = items
            saveIndex = index
            savePrecise = precise
        }
    }
    // 玻璃菜单要有一层能采样的底：使用单趟默认录制，避免全应用每帧双趟重绘。
    val rootBackdrop = rememberLayerBackdrop()
    val blur = blurEffectsEnabled()
    // 缩略图把自己的屏幕位置登记在这里，看图页才能从被点的那张长出来、再缩回去。
    val imageOrigins = remember { ImageOrigins() }
    val expandOriginVisibility = remember(nav) {
        ExpandOriginVisibility(nav.stack, isPaneEntry = { nav.isPaneEntry(it) })
    }

    val autoPipSession = floatingVideoController.activePipSession()
    val autoPipEnabled = shouldAutoEnterSystemPip(
        settingEnabled = App.settings.videoAutoFloatOnBack,
        hasActiveVideo = autoPipSession != null,
        isPlaying = autoPipSession?.isPlaying == true,
        isLive = autoPipSession?.request?.isLive == true,
    )
    val autoPipRatio = autoPipSession?.aspectRatio ?: (16f / 9f)
    LaunchedEffect(autoPipEnabled, autoPipRatio) {
        onUpdateAutoPip(autoPipEnabled, autoPipRatio)
    }

    val feedVideoAutoPlay = remember { FeedVideoAutoPlayController() }
    rememberFeedVideoAutoPlayEnvironment(feedVideoAutoPlay, nav, floatingVideoController)

    val duoGeometry = rememberDuoWindowGeometry()
    val windowSafe = duoGeometry.safeArea
    val verticalRailController = remember { VerticalRailController() }
    val topRoute = nav.stack.lastOrNull()?.route
    val fullBleedMediaRoute = topRoute is Route.Images || topRoute is Route.Video

    // 顶栏和底栏在各自的节点里钉密度（见 [PinnedBarDensity]），页面内容跟随系统「显示大小」。
    // 以前这里把整棵树都钉在 360dp 短边，结果正文字号也跟着缩了一档。
    CompositionLocalProvider(
        LocalBackDispatcher provides backDispatcher,
        LocalLinkHandler provides linkHandler,
        LocalStatusEditor provides { target ->
            com.cobo.app.data.StatusMemory.remember(target)
            nav.push(Route.EditStatus(target.id, target.mid))
        },
        LocalStatusMenuCustomizer provides {
            nav.push(Route.StatusMoreMenuSettings)
        },
        LocalImageSaver provides imageSaver,
        LocalImageOrigins provides imageOrigins,
        LocalExpandOriginVisibility provides expandOriginVisibility,
        LocalFloatingVideoController provides floatingVideoController,
        LocalFeedVideoAutoPlay provides feedVideoAutoPlay,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val rootLandscape = maxWidth > maxHeight
            // 区分窗口硬件是否自带垂直系统栏 与 当前栈顶是否为全屏媒体页：
            // 打开全屏视频/图片时只隐藏浮栏本身，绝不撤掉双栏左边栏的水平安全区消费，避免左边栏突然缩小（C1）。
            val rawWindowVerticalEdge = resolveEffectiveVerticalBarEdge(rootLandscape, duoGeometry)
            val rawHasWindowVerticalRail = rawWindowVerticalEdge != VerticalBarEdge.None &&
                (windowSafe.left.value > 0f || windowSafe.right.value > 0f)
            val rawExpandedInlineHeader = resolveExpandedInlineHeader(rootLandscape, maxWidth.value, duoGeometry)
            val rawDivisionGap = resolveActiveDivisionGap(maxWidth.value, duoGeometry)
            // 打开全屏视频/图片（prefersStatusBarHidden = true）时，iPhone Duo 可能同步折叠右侧 84pt 系统栏安全区与分栏 gap；
            // 按窗口尺寸缓存非媒体态几何，确保底层双栏左边栏宽度、垂直栏标记和顶栏布局绝不跳变缩小或闪回底栏（C1）。
            val windowSizeKey = maxWidth.value.roundToInt() to maxHeight.value.roundToInt()
            val stableMetrics = remember(windowSizeKey) {
                object {
                    var hasVerticalRail = rawHasWindowVerticalRail
                    var expandedInlineHeader = rawExpandedInlineHeader
                    var divisionGap = rawDivisionGap
                }
            }
            if (!fullBleedMediaRoute) {
                stableMetrics.hasVerticalRail = rawHasWindowVerticalRail
                stableMetrics.expandedInlineHeader = rawExpandedInlineHeader
                stableMetrics.divisionGap = rawDivisionGap
            }
            val hasWindowVerticalRail = if (fullBleedMediaRoute) {
                stableMetrics.hasVerticalRail || rawHasWindowVerticalRail
            } else {
                rawHasWindowVerticalRail
            }
            val effectiveVerticalEdge = if (fullBleedMediaRoute) {
                VerticalBarEdge.None
            } else {
                rawWindowVerticalEdge
            }
            val (sideLeftDp, sideRightDp) = when {
                fullBleedMediaRoute -> 0f to 0f
                effectiveVerticalEdge != VerticalBarEdge.None ->
                    windowSafe.left.value.coerceAtLeast(0f) to windowSafe.right.value.coerceAtLeast(0f)
                else -> resolvePortraitSideBarSafePadding(
                    isLandscape = rootLandscape,
                    safeLeftDp = windowSafe.left.value,
                    safeRightDp = windowSafe.right.value,
                )
            }
            val expandedInlineHeader = if (fullBleedMediaRoute) {
                stableMetrics.expandedInlineHeader ?: rawExpandedInlineHeader
            } else {
                rawExpandedInlineHeader
            }
            val activeDivisionGap = if (fullBleedMediaRoute) {
                stableMetrics.divisionGap ?: rawDivisionGap
            } else {
                rawDivisionGap
            }
            val verticalRailActive = effectiveVerticalEdge != VerticalBarEdge.None &&
                (sideLeftDp > 0f || sideRightDp > 0f)
            val railWidth = if (effectiveVerticalEdge == VerticalBarEdge.Trailing) sideRightDp.dp else sideLeftDp.dp
            val railTopOffset = if (verticalRailActive) {
                resolveVerticalRailTopOffset(effectiveVerticalEdge, maxWidth.value, duoGeometry)
            } else {
                0.dp
            }
            val railCenterOffsetX = if (verticalRailActive) {
                resolveVerticalRailCenterOffsetX(
                    edge = effectiveVerticalEdge,
                    windowWidthDp = maxWidth.value,
                    railWidthDp = railWidth.value,
                    geometry = duoGeometry,
                )
            } else {
                0.dp
            }
            val railCameraCenterY = if (verticalRailActive) {
                resolveVerticalRailCameraCenterY(
                    edge = effectiveVerticalEdge,
                    windowWidthDp = maxWidth.value,
                    railWidthDp = railWidth.value,
                    geometry = duoGeometry,
                )
            } else {
                null
            }
            val sideLeft = sideLeftDp.dp
            val sideRight = sideRightDp.dp
            val hasSideSafeBar = sideLeft > 0.dp || sideRight > 0.dp
            val rootDirection = LocalLayoutDirection.current
            val rootStartPad = if (rootDirection == LayoutDirection.Rtl) sideRight else sideLeft
            val rootEndPad = if (rootDirection == LayoutDirection.Rtl) sideLeft else sideRight
            val rootSidePadding = remember(rootStartPad, rootEndPad) {
                PaddingValues(start = rootStartPad, end = rootEndPad)
            }
            val consumedSideSafe = remember(sideLeft, sideRight) {
                SafeAreaInsetsDp(left = sideLeft, right = sideRight)
            }
            val activeRootWallpaper = if (hasSideSafeBar) rememberActiveFeedWallpaper() else null
            if (hasSideSafeBar) {
                Box(Modifier.fillMaxSize().background(pageContainerColor())) {
                    if (activeRootWallpaper != null) {
                        FeedWallpaperBackdrop(
                            bitmap = activeRootWallpaper,
                            scrimAlpha = App.settings.feedWallpaperScrimAlpha,
                            blurDp = App.settings.feedWallpaperBlurDp,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
            }
            CompositionLocalProvider(
                // C30 & C32: 全局禁用 ColorOS 原生顶栏/底栏材质，全部由前端库绘制。
                LocalPlatformAppBarMaterialEnabled provides false,
                LocalPlatformBottomBarMaterialEnabled provides false,
                LocalConsumedSideSafePadding provides consumedSideSafe,
                LocalVerticalRailActive provides verticalRailActive,
                LocalVerticalRailCameraCenterY provides railCameraCenterY,
                LocalVerticalRailTopOffset provides railTopOffset,
                LocalVerticalRailController provides if (verticalRailActive) verticalRailController else null,
                LocalExpandedInlineHeader provides expandedInlineHeader,
                LocalActiveDivisionGap provides activeDivisionGap,
            ) {
                // 根 Scaffold 始终保持全屏 466pt（不裁切在右侧 84pt 栏边界），
                // 确保侧滑返回与卡片转场可在整个屏幕下顺畅滑动并从浮动的玻璃侧栏下方穿过（C1）。
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0),
                    popupHost = {
                        CompositionLocalProvider(LocalBackdrop provides if (blur) rootBackdrop else null) {
                            COUIPopupHost()
                            // 1:1 对齐 ColorOS 17 SystemUI 原生 Toast（OplusToastLayout + OplusToastDefaultAnimation）。
                            AppSnackbarHost(
                                nav = nav,
                                onOpenClipboardLink = { link -> linkHandler(link.rawUrl) },
                            )
                        }
                    },
                ) {
            // 压测探针：Compose 只在绘制节点自身被失效时才重跑 draw，根节点会一直复用缓存的
            // 绘制指令，所以这里读一个每帧递增的状态强制它逐帧执行，才能量到真实的出图节奏。
            val probeFrame = remember { mutableIntStateOf(0) }
            if (PerfBenchHooks.enabled) {
                LaunchedEffect(Unit) {
                    while (true) {
                        withFrameNanos { probeFrame.intValue++ }
                    }
                }
            }
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .platformRootSemantics()
                    .then(
                        if (PerfBenchHooks.enabled) {
                            Modifier.drawWithContent {
                                @Suppress("UNUSED_EXPRESSION")
                                probeFrame.intValue
                                val tick = TimeSource.Monotonic.markNow()
                                val intervalMs = RenderProbe.tick(tick)
                                drawContent()
                                RenderProbe.record(
                                    intervalMs = intervalMs,
                                    drawMs = tick.elapsedNow().inWholeMicroseconds / 1000.0,
                                )
                            }
                        } else {
                            Modifier
                        },
                    )
            ) {
            val widthPx = constraints.maxWidth.toFloat()
            val windowWidth = maxWidth
            val windowHeight = maxHeight
            val isLargeDisplay = minOf(windowWidth, windowHeight) >= WideLayoutMinWidthDp.dp
            val isVideoRoute = topRoute is Route.Video
            // 同步宽屏布局与折叠屏模式的屏幕方向锁（与 Android MainActivity 对齐）：
            // iOS 此前仅在退出视频全屏时调用 resolveAppOrientation，折叠后仍会停留在横屏解锁态（C1）。
            LaunchedEffect(
                App.settings.allowLandscape,
                App.settings.foldableMode,
                isLargeDisplay,
                isVideoRoute,
            ) {
                if (!isVideoRoute) {
                    setScreenOrientation(
                        resolveAppOrientation(
                            allowLandscape = App.settings.allowLandscape,
                            foldableMode = App.settings.foldableMode,
                            isLargeDisplay = isLargeDisplay,
                        ),
                    )
                }
            }
            val wide = resolveEffectiveWide(
                windowWidthDp = windowWidth.value,
                allowLandscape = App.settings.allowLandscape,
                foldableMode = App.settings.foldableMode,
                isLargeDisplay = isLargeDisplay,
            )
            val isLandscape = windowWidth > windowHeight
            val screenConfig = remember(windowWidth, windowHeight, wide, isLandscape, isLargeDisplay) {
                ScreenConfig(
                    screenWidth = windowWidth,
                    screenHeight = windowHeight,
                    isLandscape = isLandscape,
                    isWide = wide,
                    isLargeDisplay = isLargeDisplay,
                )
            }
            val dualPaneMode = resolveDualPane(
                isWide = wide,
                mode = App.settings.landscapeLayoutMode,
                mainTab = nav.mainTab,
                waterfallSinglePaneOtherTabs = App.settings.waterfallSinglePaneOtherTabs,
            )
            SideEffect {
                if (nav.wide != dualPaneMode) nav.wide = dualPaneMode
            }
            if (PerfBenchHooks.enabled) {
                LaunchedEffect(PerfBenchHooks.step8Requested) {
                    if (!PerfBenchHooks.step8Requested) return@LaunchedEffect
                    val origMode = App.settings.landscapeLayoutMode
                    val origSpeed = App.settings.animationSpeed
                    val origBackStyle = App.settings.predictiveBackBackdropStyle
                    try {
                        App.settings.applyLandscapeLayoutMode(com.cobo.app.data.LandscapeLayoutMode.Waterfall)
                        App.settings.applyAnimationSpeed(com.cobo.app.data.AnimationSpeed.Slow)
                        kotlinx.coroutines.delay(500L)
                        App.settings.applyPredictiveBackBackdropStyle(PredictiveBackBackdropStyle.Coui)
                        val expandTarget = PerfBenchHooks.sampleExpandTarget
                        if (expandTarget != null) {
                            com.cobo.app.platform.logDebug("PerfBench", "step=8a_slow_expand_coui_push_pop")
                            RenderProbe.beginPhase("expand_push_coui")
                            nav.push(Route.Detail(expandTarget.first, expandTarget.second), expandTarget.third)
                            kotlinx.coroutines.delay(950L)
                            RenderProbe.beginPhase("expand_pop_coui")
                            nav.pop()
                            kotlinx.coroutines.delay(850L)
                            App.settings.applyPredictiveBackBackdropStyle(PredictiveBackBackdropStyle.Dim)
                            com.cobo.app.platform.logDebug("PerfBench", "step=8b_slow_expand_dim_push_pop")
                            RenderProbe.beginPhase("expand_push_dim")
                            nav.push(Route.Detail(expandTarget.first, expandTarget.second), expandTarget.third)
                            kotlinx.coroutines.delay(950L)
                            RenderProbe.beginPhase("expand_pop_dim")
                            nav.pop()
                            kotlinx.coroutines.delay(850L)
                        }
                        com.cobo.app.platform.logDebug("PerfBench", "step=8c_slow_slide_dim_settings_pop")
                        RenderProbe.beginPhase("slide_push_settings")
                        nav.push(Route.Settings)
                        kotlinx.coroutines.delay(750L)
                        RenderProbe.beginPhase("slide_push_predictive")
                        nav.push(Route.PredictiveBackSettings)
                        kotlinx.coroutines.delay(750L)
                        RenderProbe.beginPhase("slide_pop_predictive")
                        nav.pop()
                        kotlinx.coroutines.delay(750L)
                        RenderProbe.beginPhase("slide_pop_main")
                        nav.pop()
                        kotlinx.coroutines.delay(750L)
                        RenderProbe.endPhase()
                    } finally {
                        App.settings.applyPredictiveBackBackdropStyle(origBackStyle)
                        App.settings.applyAnimationSpeed(origSpeed)
                        App.settings.applyLandscapeLayoutMode(origMode)
                        PerfBenchHooks.step8Requested = false
                    }
                    com.cobo.app.platform.logDebug("PerfBench", "BENCH_DONE")
                }
            }
            // Scaffold 已恢复全屏 466pt，读取真实物理四角圆角（如 iPhone Duo 折叠态左小右大）（C1）。
            val screenCorners = rememberScreenCornerRadii()
            val layoutDir = LocalLayoutDirection.current
            LaunchedEffect(screenCorners, dualPaneMode, windowWidth, windowHeight) {
                com.cobo.app.platform.logDebug(
                    "PerfDiag",
                    "root_config width=$windowWidth height=$windowHeight wide=$wide landscape=$isLandscape dualPane=$dualPaneMode corners=$screenCorners",
                )
            }
            val cornerShape = remember(screenCorners, layoutDir) { screenCorners.toSquircleShape(layoutDir) }
            val pageSurface = pageContainerColor()
            val gpuWarmup = rememberLayerPipelineWarmup(nav)
            val rootDensity = LocalDensity.current
            val warmupExitLayer = rememberGraphicsLayer()
            val rootSquircleEnabled = isSquircleEnabled()

            CompositionLocalProvider(LocalScreenConfig provides screenConfig) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val warming = gpuWarmup.active && size.height > 0f
                        clip = warming
                        shape = if (warming) {
                            ExpandShape(
                                widthPx = Float.NaN,
                                heightPx = size.height,
                                topLeftPx = screenCorners.topLeft * rootDensity.density,
                                topRightPx = screenCorners.topRight * rootDensity.density,
                                bottomRightPx = screenCorners.bottomRight * rootDensity.density,
                                bottomLeftPx = screenCorners.bottomLeft * rootDensity.density,
                                squircleEnabled = rootSquircleEnabled,
                            )
                        } else {
                            RectangleShape
                        }
                    },
            ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        compositingStrategy = if (gpuWarmup.active) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                    }
                    .layerBackdropIf(blur, rootBackdrop)
            ) {
                val activeWallpaperBitmap = rememberActiveFeedWallpaper()
                Box(Modifier.fillMaxSize().background(pageSurface)) {
                    if (activeWallpaperBitmap != null) {
                        FeedWallpaperBackdrop(
                            bitmap = activeWallpaperBitmap,
                            scrimAlpha = App.settings.feedWallpaperScrimAlpha,
                            blurDp = App.settings.feedWallpaperBlurDp,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                }
                val dualPaneLayout = dualPaneMode &&
                    nav.stack.isNotEmpty() &&
                    nav.stack[0].route is Route.Main
                val mainRootEntry = nav.stack.firstOrNull()
                val keepWaterfallSplitHost = wide &&
                    App.settings.landscapeLayoutMode == LandscapeLayoutMode.Waterfall &&
                    !App.settings.waterfallSinglePaneOtherTabs &&
                    mainRootEntry != null &&
                    mainRootEntry.route is Route.Main
                val hostMainInDualShell = dualPaneLayout || keepWaterfallSplitHost
                val firstFullscreenIndex = if (dualPaneLayout) nav.firstFullscreenIndexFor(true) else 0
                val overlayStartIndex = when {
                    dualPaneLayout -> firstFullscreenIndex
                    keepWaterfallSplitHost -> 1
                    else -> 0
                }
                val paneEntries = if (dualPaneLayout && firstFullscreenIndex > 1) {
                    nav.stack.subList(1, firstFullscreenIndex).toList()
                } else {
                    emptyList()
                }
                val divisionGap = activeDivisionGap
                val listPaneWidth = if (divisionGap != null) {
                    divisionGap.first.dp
                } else {
                    windowWidth * (ListPaneWeight / (ListPaneWeight + DetailPaneWeight))
                }
                val rightPaneStartX = if (divisionGap != null) {
                    divisionGap.second.dp
                } else {
                    listPaneWidth
                }
                val detailPaneWidth = (windowWidth - rightPaneStartX).coerceAtLeast(1.dp)
                val listPaneWidthPx = with(LocalDensity.current) { listPaneWidth.toPx() }
                val rightPaneStartPx = with(LocalDensity.current) { rightPaneStartX.toPx() }
                val detailPaneWidthPx = (widthPx - rightPaneStartPx).coerceAtLeast(1f)

                if (hostMainInDualShell) {
                    val mainEntry = nav.stack[0]
                    val hasFullscreenOverlay = overlayStartIndex < nav.stack.size
                    val rightPaneAnimating = dualPaneLayout && !hasFullscreenOverlay && paneEntries.any { it.animating || it.exiting }
                    val wideBottomBarAlwaysCentered = App.settings.wideBottomBarAlwaysCentered
                    val autoCenterNarrowDualPaneBottomBar =
                        shouldAutoCenterNarrowDualPaneBottomBar(listPaneWidth.value)
                    val liftBottomBar = !verticalRailActive && (
                        wideBottomBarAlwaysCentered ||
                            ((dualPaneLayout || keepWaterfallSplitHost) && autoCenterNarrowDualPaneBottomBar)
                        )
                    val dualPaneBackdrop = rememberLayerBackdrop()
                    val dualPaneBottomBarHost = remember { DualPaneBottomBarHost() }
                    val activeTopRightRoute = paneEntries.lastOrNull { !it.exiting }?.route
                    val bottomBarPlacement = resolveDualPaneBottomBarPlacement(
                        dualPaneLayout = dualPaneLayout,
                        topRightPaneRoute = activeTopRightRoute,
                        alwaysCentered = wideBottomBarAlwaysCentered,
                        leftPaneWidthDp = listPaneWidth.value,
                    )
                    val fullscreenCoversBelow by remember(nav, overlayStartIndex) {
                        derivedStateOf {
                            if (overlayStartIndex >= nav.stack.size) return@derivedStateOf false
                            for (i in overlayStartIndex until nav.stack.size) {
                                val fs = nav.stack[i]
                                if (!fs.exiting && !fs.previewing && !fs.growsFromImage &&
                                    fs.progress.value >= 1f && fs.fade.value >= 1f
                                ) {
                                    return@derivedStateOf true
                                }
                            }
                            false
                        }
                    }
                    val rightPaneAlpha by animateFloatAsState(
                        targetValue = if (dualPaneLayout) 1f else 0f,
                        animationSpec = tween(220),
                        label = "dualPaneRightAlpha",
                    )
                    // 双栏 + 垂直栏（如展开横屏 iPhone Duo）：左边栏不贴右侧系统栏，扣除右安全区避免多出空白（C1）；
                    // 右边栏紧贴右侧系统栏，由右侧垂直栏承接其返回/刷新/顶栏按钮（C1）。
                    val leftPaneConsumed = if (hasWindowVerticalRail) {
                        SafeAreaInsetsDp(left = windowSafe.left, right = windowSafe.right)
                    } else {
                        consumedSideSafe
                    }
                    val rightPaneConsumed = if (verticalRailActive) {
                        if (effectiveVerticalEdge == VerticalBarEdge.Trailing) {
                            SafeAreaInsetsDp(left = 0.dp, right = sideRight)
                        } else {
                            SafeAreaInsetsDp(left = sideLeft, right = 0.dp)
                        }
                    } else {
                        consumedSideSafe
                    }
                    val leftPaneExpandedInlineHeader = expandedInlineHeader?.scopedToHorizontalPane(
                        windowWidthDp = windowWidth.value,
                        paneStartDp = 0f,
                        paneEndDp = listPaneWidth.value,
                    )
                    val rightPaneExpandedInlineHeader = expandedInlineHeader?.scopedToHorizontalPane(
                        windowWidthDp = windowWidth.value,
                        paneStartDp = rightPaneStartX.value,
                        paneEndDp = windowWidth.value,
                    )
                    val rightPaneBottomBarClearance = if (
                        dualPaneLayout && liftBottomBar && bottomBarPlacement == DualPaneBottomBarPlacement.WindowCenter
                    ) {
                        80.dp
                    } else {
                        0.dp
                    }
                    val mainDualPaneGeometry = if (keepWaterfallSplitHost) {
                        val effectiveLeftPaneWidth = resolveMainShellLeftPaneWidthDp(
                            listPaneWidthDp = listPaneWidth.value,
                            verticalRailActive = verticalRailActive,
                            rootStartPadDp = rootStartPad.value,
                        ).dp
                        remember(
                            effectiveLeftPaneWidth,
                            leftPaneExpandedInlineHeader,
                            leftPaneConsumed,
                            hasWindowVerticalRail,
                        ) {
                            MainShellDualPaneGeometry(
                                leftPaneWidth = effectiveLeftPaneWidth,
                                leftPaneExpandedInlineHeader = leftPaneExpandedInlineHeader,
                                leftPaneConsumedSideSafe = leftPaneConsumed,
                                leftPaneVerticalRailActive = hasWindowVerticalRail,
                            )
                        }
                    } else {
                        null
                    }
                    Box(
                        Modifier
                            .fillMaxSize()
                            // 仅在双栏页签可见且底栏全窗居中时录制跨栏 backdrop；瀑布流单栏页签直接复用主壳自身的 backdrop，
                            // 避免 iPad 高分屏每帧嵌套双层全屏离屏录制导致滑动严重掉帧。
                            .layerBackdropIf(
                                blur && liftBottomBar && dualPaneLayout &&
                                    bottomBarPlacement == DualPaneBottomBarPlacement.WindowCenter &&
                                    !fullscreenCoversBelow,
                                dualPaneBackdrop,
                            )
                            .background(pageSurface)
                            .zIndex(1f),
                    ) {
                        if (activeWallpaperBitmap != null) {
                            FeedWallpaperBackdrop(
                                bitmap = activeWallpaperBitmap,
                                scrimAlpha = App.settings.feedWallpaperScrimAlpha,
                                blurDp = App.settings.feedWallpaperBlurDp,
                                modifier = Modifier.matchParentSize(),
                            )
                        }
                        key(mainEntry.id) {
                            Box(
                                Modifier
                                    .align(Alignment.CenterStart)
                                    .then(
                                        if (keepWaterfallSplitHost) {
                                            Modifier.fillMaxSize()
                                        } else {
                                            Modifier.width(listPaneWidth).fillMaxHeight()
                                        },
                                    )
                                    .then(
                                        if (hasWindowVerticalRail && !keepWaterfallSplitHost) {
                                            // 展开态左边栏顶栏不再额外缩进右侧 84pt 系统栏安全区，且打开视频/图片时不抖动缩小（C1）。
                                            Modifier.consumeWindowInsets(
                                                WindowInsets.displayCutout
                                                    .union(WindowInsets.navigationBars)
                                                    .only(WindowInsetsSides.Horizontal),
                                            )
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .then(
                                        if (dualPaneLayout) {
                                            Modifier.dualPaneScrollAndTouchObserver(inDetailPane = false, scope = scope)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .zIndex(1f),
                            ) {
                                CompositionLocalProvider(
                                    LocalVerticalRailActive provides if (keepWaterfallSplitHost) verticalRailActive else hasWindowVerticalRail,
                                    LocalVerticalRailController provides if (verticalRailActive) verticalRailController else null,
                                    LocalConsumedSideSafePadding provides if (keepWaterfallSplitHost) consumedSideSafe else leftPaneConsumed,
                                    LocalExpandedInlineHeader provides if (keepWaterfallSplitHost) expandedInlineHeader else leftPaneExpandedInlineHeader,
                                    LocalDualPaneBottomBarHost provides if (liftBottomBar) dualPaneBottomBarHost else null,
                                    LocalMainShellDualPaneGeometry provides mainDualPaneGeometry,
                                ) {
                                    RouteLayer(
                                        entry = mainEntry,
                                        index = 0,
                                        lastIndex = 0,
                                        inPane = if (keepWaterfallSplitHost) true else dualPaneLayout,
                                        isRightPaneEntry = false,
                                        fullWidthInSplitHost = keepWaterfallSplitHost,
                                        widthPx = if (keepWaterfallSplitHost) widthPx else listPaneWidthPx,
                                        screenCorners = screenCorners,
                                        nav = nav,
                                        mainPaneNav = mainPaneNav,
                                        mainLinkHandler = mainLinkHandler,
                                        firstFullscreenIndex = overlayStartIndex,
                                        dualPaneFreezeEnabled = dualPaneLayout && !hasFullscreenOverlay && paneEntries.isNotEmpty(),
                                        rightPaneAnimating = rightPaneAnimating,
                                    )
                                }
                            }
                        }

                        if (dualPaneLayout || rightPaneAlpha > 0.001f) {
                            // 右侧分栏：寄宿所有从主页/消息/我的打开的二级页与内部跳转栈；未打开任何右侧页面时显示当前 tab 提示。
                            val rightPaneCoveredByContent by remember(nav, paneEntries.size) {
                                derivedStateOf {
                                    paneEntries.any {
                                        !it.exiting && !it.previewing && !it.growsFromImage &&
                                            it.progress.value >= 1f && it.fade.value >= 1f
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .offset { IntOffset(rightPaneStartPx.roundToInt(), 0) }
                                    .width(detailPaneWidth)
                                    .fillMaxHeight()
                                    .clipToBounds()
                                    .graphicsLayer { alpha = rightPaneAlpha }
                                    .then(
                                        if (dualPaneLayout) {
                                            Modifier.dualPaneScrollAndTouchObserver(inDetailPane = true, scope = scope)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .zIndex(1.5f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(pageSurface)
                                        .zIndex(0f)
                                        .drawWithContent { if (!rightPaneCoveredByContent) drawContent() }
                                        .testTag("dual_pane_empty_placeholder"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (activeWallpaperBitmap != null) {
                                        FeedWallpaperBackdrop(
                                            bitmap = activeWallpaperBitmap,
                                            scrimAlpha = App.settings.feedWallpaperScrimAlpha,
                                            blurDp = App.settings.feedWallpaperBlurDp,
                                            modifier = Modifier.matchParentSize(),
                                        )
                                    }
                                    val (placeholderText, placeholderIcon) = when (nav.mainTab) {
                                        1 -> "请在左边选择会话或通知查看" to COUIIcons.Messages
                                        2 -> "请在左边选择功能或设置" to COUIIcons.Settings
                                        else -> "请在左边选择微博进行浏览" to CoboIcons.FeedOutline
                                    }
                                    EmptyState(
                                        text = placeholderText,
                                        icon = placeholderIcon,
                                    )
                                }

                                val paneLast = paneEntries.lastOrNull()
                                paneEntries.forEachIndexed { paneIndex, entry ->
                                    key(entry.id) {
                                        val isPaneTop = paneIndex == paneEntries.lastIndex
                                        val isPaneBelow = paneIndex == paneEntries.lastIndex - 1
                                        val paneTopProgress: () -> Float = { paneLast?.progress?.value?.coerceIn(0f, 1f) ?: 1f }
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .graphicsLayer {
                                                    when {
                                                        isPaneTop -> {
                                                            val f = entry.progress.value.coerceIn(0f, 1f)
                                                            translationX = (1f - f) * detailPaneWidthPx
                                                            alpha = entry.fade.value.coerceIn(0f, 1f)
                                                        }
                                                        isPaneBelow && !entry.exiting && paneLast != null -> {
                                                            translationX = -paneTopProgress() * detailPaneWidthPx / RouteParallaxDivisor
                                                            alpha = 1f
                                                        }
                                                        else -> {
                                                            translationX = 0f
                                                            alpha = 1f
                                                        }
                                                    }
                                                }
                                                .zIndex(if (isPaneTop) 2f else 1f),
                                        ) {
                                            CompositionLocalProvider(
                                                LocalVerticalRailActive provides verticalRailActive,
                                                LocalVerticalRailController provides if (verticalRailActive) verticalRailController else null,
                                                LocalConsumedSideSafePadding provides rightPaneConsumed,
                                                LocalExpandedInlineHeader provides rightPaneExpandedInlineHeader,
                                                LocalDualPaneBottomBarClearance provides rightPaneBottomBarClearance,
                                            ) {
                                                RouteLayer(
                                                    entry = entry,
                                                    index = paneIndex + 1,
                                                    lastIndex = paneEntries.size,
                                                    inPane = true,
                                                    isRightPaneEntry = true,
                                                    widthPx = detailPaneWidthPx,
                                                    screenCorners = screenCorners,
                                                    nav = nav,
                                                    mainPaneNav = mainPaneNav,
                                                    mainLinkHandler = mainLinkHandler,
                                                    firstFullscreenIndex = overlayStartIndex,
                                                    dualPaneFreezeEnabled = !hasFullscreenOverlay,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // The two panes share one surface tone, so a hairline is what tells the reader
                            // where the list ends.
                            if (!hasFullscreenOverlay) {
                                Box(
                                    Modifier
                                        .align(Alignment.CenterStart)
                                        .width(1.dp)
                                        .fillMaxHeight()
                                        .graphicsLayer {
                                            translationX = listPaneWidthPx
                                            alpha = rightPaneAlpha
                                        }
                                        .background(COUITheme.colorScheme.dividerLine)
                                        .zIndex(2.5f)
                                )
                            }
                        }
                    }

                    if (liftBottomBar) {
                        DualPaneBottomBarOverlay(
                            host = dualPaneBottomBarHost,
                            dualPaneLayout = dualPaneLayout,
                            placement = bottomBarPlacement,
                            windowWidth = windowWidth,
                            listPaneWidth = listPaneWidth,
                            blur = blur,
                            backdrop = dualPaneBackdrop,
                            hiddenByFullscreen = fullscreenCoversBelow,
                            modifier = Modifier.align(Alignment.BottomStart).zIndex(2.8f),
                        )
                    }
                }

                for (index in overlayStartIndex until nav.stack.size) {
                    val entry = nav.stack[index]
                    key(entry.id) {
                        RouteLayer(
                            entry = entry,
                            index = index,
                            lastIndex = nav.stack.lastIndex,
                            inPane = false,
                            isRightPaneEntry = false,
                            widthPx = widthPx,
                            screenCorners = screenCorners,
                            nav = nav,
                            mainPaneNav = mainPaneNav,
                            mainLinkHandler = mainLinkHandler,
                            firstFullscreenIndex = nav.stack.size,
                            dualPaneOverlay = dualPaneLayout,
                        )
                    }
                }
                val cornerMaskCache = remember(cornerShape) {
                    object {
                        var size = Size.Zero
                        var layoutDirection: LayoutDirection? = null
                        var path: Path? = null
                    }
                }
                val showCornerMask by remember(nav, dualPaneLayout) {
                    derivedStateOf {
                        nav.stack.any {
                            !it.expand && it.progress.value < 1f && (!dualPaneLayout || !nav.isPaneEntry(it))
                        }
                    }
                }
                val rootCornerMask = remember {
                    if (supportsGpuSquircleCornerMask()) GpuSquircleCornerMask() else null
                }
                // 横滑转场时补齐四角底色，优先走 AGSL 仅绘制 4 个圆角小块，避免整屏 Difference clipPath。
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(3f)
                        .drawBehind {
                            if (!showCornerMask) return@drawBehind
                            if (rootCornerMask != null) {
                                val isRtl = layoutDirection == LayoutDirection.Rtl
                                val tl = (if (isRtl) screenCorners.topRight else screenCorners.topLeft).dp.toPx()
                                val tr = (if (isRtl) screenCorners.topLeft else screenCorners.topRight).dp.toPx()
                                val br = (if (isRtl) screenCorners.bottomLeft else screenCorners.bottomRight).dp.toPx()
                                val bl = (if (isRtl) screenCorners.bottomRight else screenCorners.bottomLeft).dp.toPx()
                                rootCornerMask.drawInverseFill(
                                    scope = this,
                                    width = size.width,
                                    height = size.height,
                                    topLeft = tl,
                                    topRight = tr,
                                    bottomRight = br,
                                    bottomLeft = bl,
                                    weight = SquircleDefaults.WeightNormal,
                                    squircleEnabled = rootSquircleEnabled,
                                    color = pageSurface,
                                    aaPx = 1f,
                                )
                                return@drawBehind
                            }
                            val cached = cornerMaskCache.path?.takeIf {
                                cornerMaskCache.size == size && cornerMaskCache.layoutDirection == layoutDirection
                            }
                            val cut = cached ?: when (val outline = cornerShape.createOutline(size, layoutDirection, this)) {
                                is Outline.Generic -> outline.path
                                is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                                else -> return@drawBehind
                            }.also {
                                cornerMaskCache.size = size
                                cornerMaskCache.layoutDirection = layoutDirection
                                cornerMaskCache.path = it
                            }
                            clipPath(cut, ClipOp.Difference) { drawRect(pageSurface) }
                        },
                )
            }
            }

            // 预热 ExitSnapshotHost 离屏录制与 Squircle 裁切管线（16x16 极低透明度，不可见）。
            if (gpuWarmup.active) {
                val warmupCornerMask = remember {
                    if (supportsGpuSquircleCornerMask()) GpuSquircleCornerMask() else null
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawBehind {
                            warmupExitLayer.alpha = 0.004f
                            warmupExitLayer.setOffscreenCaching(warmupCornerMask != null)
                            warmupExitLayer.record(size = IntSize(16, 16)) {
                                drawRect(pageSurface, size = Size(16f, 16f))
                                warmupCornerMask?.drawMask(
                                    scope = this,
                                    width = 16f,
                                    height = 16f,
                                    topLeft = 4f,
                                    topRight = 4f,
                                    bottomRight = 4f,
                                    bottomLeft = 4f,
                                    weight = SquircleDefaults.WeightNormal,
                                    squircleEnabled = rootSquircleEnabled,
                                    aaPx = 1f,
                                )
                            }
                            drawLayer(warmupExitLayer)
                            if (warmupCornerMask != null) {
                                warmupCornerMask.drawInverseFill(
                                    scope = this,
                                    width = 16f,
                                    height = 16f,
                                    topLeft = 4f,
                                    topRight = 4f,
                                    bottomRight = 4f,
                                    bottomLeft = 4f,
                                    weight = SquircleDefaults.WeightNormal,
                                    squircleEnabled = rootSquircleEnabled,
                                    color = pageSurface.copy(alpha = 0.004f),
                                    aaPx = 1f,
                                )
                            } else {
                                val patchSize = Size(16f, 16f)
                                val outline = cornerShape.createOutline(patchSize, layoutDirection, this)
                                val cut = when (outline) {
                                    is Outline.Generic -> outline.path
                                    is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                                    else -> null
                                }
                                if (cut != null) {
                                    clipPath(cut, ClipOp.Difference) {
                                        drawRect(pageSurface.copy(alpha = 0.004f), size = patchSize)
                                    }
                                }
                            }
                        },
                )
            }
            if (gpuWarmup.settingsStep > 0) {
                com.cobo.app.screen.SettingsWarmupProbe(step = gpuWarmup.settingsStep)
            }

            if (platformUsesCustomEdgeSwipeBack) {
                // 双侧（左边缘向右、右边缘向左）交互式跟手侧滑返回：仅在 iOS 上启用；Android 走系统预测性返回。
                val canSwipeBack by remember(nav, backDispatcher) {
                    derivedStateOf {
                        nav.stack.count { !it.exiting } > 1 || backDispatcher.hasEnabledHandler()
                    }
                }
                if (canSwipeBack) {
                    EdgeSwipeBackOverlay(
                        widthPx = widthPx,
                        nav = nav,
                        backDispatcher = backDispatcher,
                        scope = scope,
                    )
                }
            }

            // 应用内视频悬浮小窗（系统画中画激活时置顶铺满纯画面）。
            FloatingVideoOverlay(
                controller = floatingVideoController,
                nav = nav,
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(if (floatingVideoController.systemPipActive && floatingVideoController.activeSession != null) 30f else 15f),
            )

            // 保存图片菜单与点赞确认挂在根节点，弹层内容由外层根 Scaffold 的 popupHost 统一承载并采样 rootBackdrop。
            Box(
                Modifier
                    .fillMaxSize()
                    .zIndex(20f)
            ) {
                CompositionLocalProvider(LocalBackdrop provides if (blur) rootBackdrop else null) {
                    SaveImagesMenu(
                        items = saveTargets,
                        index = saveIndex,
                        precise = savePrecise,
                        onDismiss = { saveTargets = null },
                        state = saveState,
                    )
                    // 点赞前确认也挂在根节点：任何页面的爱心都走 App.confirmLike，由这里统一问一句。
                    LikeConfirmPrompt()
                    // 关注博主后按设置开关自动弹出关注分组编辑框，统一挂在根节点以覆盖主页、卡片与搜索。
                    FollowGroupPrompt()
                    // 列表卡片评论按钮直接唤起输入框开关开启时，统一在根节点弹出评论面板并自动拉起键盘（C27）。
                    QuickCommentComposerPrompt()
                    // 正文或卡片里的加群链接统一唤起原生入群弹窗，避免落入内置网页。
                    FanGroupJoinPrompt(nav)
                    // anywhere 多条融合球规则匹配时在根节点弹出原生选择器。
                    AnywhereQuickPickerDialog()
                    // 混合分享（含文案与微博链接）在此询问是打开链接还是作为发微博草稿。
                    pendingSharePrompt?.let { prompt ->
                        key(prompt) {
                            ShareChoiceDialog(
                                prompt = prompt,
                                onDismiss = { pendingSharePrompt = null },
                                onOpenLink = {
                                    pendingSharePrompt = null
                                    linkHandler(prompt.link.rawUrl)
                                },
                                onCompose = {
                                    pendingSharePrompt = null
                                    nav.push(Route.Publish(draft = prompt.text))
                                },
                            )
                        }
                    }
                }
            }

            // 更新提示挂在根节点：自动检查与设置页的手动检查都往 App.pendingUpdate 里写。
            UpdatePrompt()
            // 风控安全验证弹层挂在根节点：点赞、转发、评论、关注或发博触发验证时统一唤起。
            RiskVerifyPrompt()
            // 侧栏锚定弹窗必须挂载在根 Scaffold 内，才能接入根 COUIPopupHost 并以按钮真实物理矩形作为展开原点（C1）。
            if (verticalRailActive) {
                verticalRailController.popupContent?.let { popup ->
                    Box(Modifier.fillMaxSize().zIndex(30f)) {
                        popup()
                    }
                }
            }
            }
            }
        }
            if (verticalRailActive && railWidth > 0.dp) {
                val railAlign = if (effectiveVerticalEdge == VerticalBarEdge.Leading) {
                    Alignment.CenterStart
                } else {
                    Alignment.CenterEnd
                }
                CoboVerticalSystemRail(
                    edge = effectiveVerticalEdge,
                    railWidth = railWidth,
                    topOffset = railTopOffset,
                    bottomPadding = windowSafe.bottom,
                    content = verticalRailController.content,
                    centerOffsetX = railCenterOffsetX,
                    modifier = Modifier.align(railAlign).zIndex(20f),
                )
                verticalRailController.overlayContent?.let { overlay ->
                    Box(Modifier.fillMaxSize().zIndex(25f)) {
                        overlay()
                    }
                }
            }
        }
        }
    }
}

private val ToastFixedBottomOffset = 82.dp

/** 双栏无垂直栏模式下提升到全窗层渲染的主壳悬浮底栏（独立重组以隔离 CoboRoot）。 */
@Composable
private fun DualPaneBottomBarOverlay(
    host: DualPaneBottomBarHost,
    dualPaneLayout: Boolean,
    placement: DualPaneBottomBarPlacement,
    windowWidth: Dp,
    listPaneWidth: Dp,
    blur: Boolean,
    backdrop: LayerBackdrop,
    hiddenByFullscreen: Boolean,
    modifier: Modifier = Modifier,
) {
    val content = host.content ?: return
    val targetWidth = if (placement == DualPaneBottomBarPlacement.WindowCenter) {
        windowWidth
    } else {
        listPaneWidth
    }
    val animatedWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dualPaneBottomBarWidth",
    )
    val sampledBackdrop = if (
        dualPaneLayout && placement == DualPaneBottomBarPlacement.WindowCenter
    ) {
        backdrop
    } else {
        host.leftPaneBackdrop ?: backdrop
    }
    CompositionLocalProvider(
        LocalBackdrop provides if (blur) sampledBackdrop else null,
        LocalPlatformBottomBarMaterialEnabled provides false,
    ) {
        Box(
            modifier
                .width(animatedWidth)
                .drawWithContent {
                    if (!hiddenByFullscreen) drawContent()
                },
        ) {
            content()
        }
    }
}

/** 全局轻提示与剪贴板识别宿主：直接使用上游 COUI 17 原生 [ToastHost]，原生锁定沉浸页导航栏高度并统一固定在底栏上方。 */
@Composable
private fun AppSnackbarHost(
    nav: NavState,
    onOpenClipboardLink: (DetectedWeiboLink) -> Unit,
) {
    val toastState = rememberToastHostState()

    LaunchedEffect(App.likeCooldownUntilMs) {
        val until = App.likeCooldownUntilMs
        if (until <= 0L) {
            App.syncLikeCooldownRemainingSec(0)
            return@LaunchedEffect
        }
        while (true) {
            val remMs = until - currentTimeMillis()
            if (remMs <= 0L) {
                App.clearLikeCooldown()
                break
            }
            val remSec = ((remMs + 999L) / 1000L).toInt().coerceAtLeast(1)
            App.syncLikeCooldownRemainingSec(remSec)
            val nextDelay = ((remMs - 1L) % 1000L) + 1L
            delay(nextDelay.coerceIn(50L, 1000L))
        }
    }

    LaunchedEffect(toastState) {
        App.toastEvents.collect { message ->
            val diagMarker = "\n诊断："
            val splitIdx = message.indexOf(diagMarker)
            if (splitIdx >= 0) {
                val headline = message.substring(0, splitIdx).trim().ifBlank { message }
                toastState.showToast(
                    message = headline,
                    durationMillis = 5_000L,
                    actionLabel = "复制报错",
                    withDismissAction = true,
                    onAction = {
                        copyToClipboard(message, "error")
                        App.toast("已复制报错信息")
                    },
                )
            } else {
                toastState.showToast(message = message)
            }
        }
    }

    val detected = App.pendingClipboardLink
    val topRoute = nav.stack.lastOrNull { !it.exiting }?.route
    val suppressed = topRoute is Route.Login ||
        topRoute is Route.SmsLogin ||
        topRoute is Route.Images ||
        topRoute is Route.Video ||
        topRoute is Route.Publish ||
        topRoute is Route.EditStatus

    LaunchedEffect(detected) {
        val link = detected ?: return@LaunchedEffect
        App.dismissClipboardLink()
        if (suppressed) return@LaunchedEffect
        toastState.showToast(
            message = "剪贴板发现${link.kind.label}",
            durationMillis = 6_000L,
            actionLabel = "打开",
            withDismissAction = true,
            onAction = { onOpenClipboardLink(link) },
        )
    }

    ToastHost(
        state = toastState,
        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = ToastFixedBottomOffset),
    )
}

@Composable
private fun ShareChoiceDialog(
    prompt: ShareAction.AskWeiboLinkOrCompose,
    onDismiss: () -> Unit,
    onOpenLink: () -> Unit,
    onCompose: () -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    var choice by remember { mutableStateOf<Int?>(null) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }

    OverlayDialog(
        show = show,
        title = "识别到${prompt.link.kind.label}",
        summary = "分享内容中包含微博链接（${prompt.link.displayText}），请选择处理方式。",
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                when (choice) {
                    1 -> onOpenLink()
                    2 -> onCompose()
                    else -> onDismiss()
                }
            }
        },
    ) {
        DialogButtonBar(
            negative = DialogButtonBarAction(
                text = "作为发微博草稿",
                onClick = {
                    choice = 2
                    show = false
                },
            ),
            positive = DialogButtonBarAction(
                text = "打开链接",
                recommended = true,
                onClick = {
                    choice = 1
                    show = false
                },
            ),
        )
    }
}

/** 单独一层，只让它读 [App.pendingUpdate]，免得更新状态一变就重组整摞路由。 */
@Composable
private fun UpdatePrompt() {
    val info = App.pendingUpdate ?: return
    UpdateDialog(
        info = info,
        preview = App.previewingUpdate,
        onDismiss = { App.dismissUpdate() },
        onSkip = {
            App.settings.applySkippedUpdate(info.version)
            App.dismissUpdate()
        },
        onDownload = {
            Updater.openDownload(info)
            App.dismissUpdate()
        },
    )
}

/**
 * 点赞前确认。设置里打开后，爱心被点中的那一刻先在这里问一句，答复才回到
 * [App.confirmLike] 挂起的那个动作上。关掉弹窗、或者动作所在的页面被销毁，
 * 都会按「不赞」处理。取消赞不走这里，点了就直接生效。
 */
@Composable
private fun LikeConfirmPrompt() {
    val gate = App.pendingLikeConfirm ?: return
    // 连点两下时上一次的弹窗可能还在收；换一次确认就换一个实例，别复用上一次的 show 状态。
    key(gate) {
        ConfirmDialog(
            title = "点赞",
            message = "确定要点赞吗？",
            confirmText = "点赞",
            centered = true,
            onDismiss = { App.answerLikeConfirm(false) },
            onConfirm = { App.answerLikeConfirm(true) },
        )
    }
}

@Composable
private fun FollowGroupPrompt() {
    var activePrompt by remember { mutableStateOf<Pair<String, ProfileGroupSelection>?>(null) }

    LaunchedEffect(Unit) {
        App.followGroupPromptEvents.collectLatest { uid ->
            try {
                val loaded = App.repo.profileGroups(uid)
                if (!App.repo.guest) {
                    activePrompt = uid to loaded
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                App.toast(t.message ?: "分组加载失败")
            }
        }
    }

    val prompt = activePrompt ?: return
    key(prompt) {
        ProfileGroupDialogHost(
            uid = prompt.first,
            selection = prompt.second,
            onClose = { activePrompt = null },
        )
    }
}

@Composable
private fun QuickCommentComposerPrompt() {
    val request = App.pendingQuickComment ?: return
    val status = request.status
    val targetMid = status.mid.ifBlank { status.id }
    key(request.token) {
        var alsoRepost by remember { mutableStateOf(false) }
        ComposerBottomSheet(
            title = "评论",
            hint = "写评论",
            submitText = "发布",
            maxImages = 1,
            secondaryOptionLabel = "同时转发",
            secondaryOptionChecked = alsoRepost,
            onSecondaryOptionChange = { alsoRepost = it },
            onDismiss = { App.dismissQuickCommentComposer(request.token) },
            onSubmit = { text, images, _ ->
                if (App.repo.guest) {
                    App.toast("请先登录后评论")
                    false
                } else {
                    try {
                        val picIds = images.map { App.repo.uploadImage(it, forPublish = alsoRepost) }
                        val created = App.repo.createComment(
                            id = status.id,
                            mid = targetMid,
                            text = text,
                            picIds = picIds,
                            alsoRepost = alsoRepost,
                        )
                        App.toast("评论成功")
                        App.notifyDetailCommentPosted(status.id, created)
                        App.requestDetailRefresh(status.id)
                        true
                    } catch (e: CancellationException) {
                        throw e
                    } catch (t: Throwable) {
                        if (!App.requestRiskVerify(t, "评论")) {
                            App.toast(t.message ?: "评论失败")
                        }
                        false
                    }
                }
            },
        )
    }
}

@Composable
private fun FanGroupJoinPrompt(nav: NavState) {
    val targetGroup = App.pendingFanGroupJoin ?: return
    key(targetGroup.id) {
        com.cobo.app.screen.FanGroupJoinDialog(
            group = targetGroup,
            onDismiss = { App.dismissFanGroupJoin() },
            onJoined = { joinedGroup ->
                App.dismissFanGroupJoin()
                nav.push(
                    Route.Chat(
                        name = joinedGroup.name,
                        gid = joinedGroup.id,
                        memberCount = joinedGroup.memberCount,
                        bulletin = joinedGroup.summary,
                    ),
                )
            },
        )
    }
}

/**
 * Drives the page-follow back animation. Routes with their own nested back handler (the search
 * page's SearchBar) call this again after that handler so the predictive gesture reaches the
 * navigator instead of collapsing the route without an animation.
 *
 * 设置里关掉预测性返回后，这里换成普通的 [BackHandler]：返回键照常能用，只是页面不再跟着
 * 手指往回收，抬手才走。
 */
internal expect val platformUsesCustomEdgeSwipeBack: Boolean

internal expect fun Modifier.platformRootSemantics(): Modifier

@Composable
expect fun CoboPredictiveBackHandler(nav: NavState)

/**
 * The right-hand page of a wide window. It is already on screen beside the list, so it draws
 * settled: no slide from the edge, no card frame, and no return target to hand back to.
 */
@Composable
private fun RouteLayer(
    entry: NavEntry,
    index: Int,
    lastIndex: Int,
    inPane: Boolean,
    isRightPaneEntry: Boolean,
    widthPx: Float,
    screenCorners: ScreenCornerRadiiDp,
    nav: NavState,
    mainPaneNav: NavState,
    mainLinkHandler: (String) -> Unit,
    firstFullscreenIndex: Int,
    fullWidthInSplitHost: Boolean = false,
    dualPaneOverlay: Boolean = false,
    dualPaneFreezeEnabled: Boolean = false,
    rightPaneAnimating: Boolean = false,
) {
    // Read in layer and draw blocks only, so a running gesture invalidates the layer
    // instead of recomposing the whole route.
    val progress: () -> Float = { entry.progress.value }
    if (entry.route is Route.Detail || entry.route is Route.Images ||
        (PerfBenchHooks.enabled && (entry.route is Route.Settings || entry.route is Route.PredictiveBackSettings))
    ) {
        val transitionTag = when (val r = entry.route) {
            is Route.Detail -> "trans_detail:${r.id}"
            is Route.Images -> "trans_images:${r.pics.size}"
            is Route.Settings -> "trans_settings"
            is Route.PredictiveBackSettings -> "trans_predictive_back"
            else -> "trans_route"
        }
        TrackScrollFramePerf(
            tag = transitionTag,
            active = entry.animating || (entry.route is Route.Images && !entry.exiting && entry.progress.value < 0.999f),
            infoProvider = {
                "inPane=$inPane expand=${entry.expand} p=${(entry.progress.value * 100f).roundToInt()}% f=${(entry.fade.value * 100f).roundToInt()}% belowFrozen=${entry.belowFrozen}"
            },
        )
    }
    val activeTop = nav.stack.lastOrNull { !it.exiting }
    val isTop = index == lastIndex
    val isActiveTop = entry === activeTop
    val top = nav.stack.lastOrNull()
    val slideDriver = if (inPane) {
        top
    } else {
        nav.stack.lastOrNull { it.animating || it.previewing || it.exiting } ?: activeTop
    }
    val driver = slideDriver ?: top
    val belowTop = if (inPane) {
        index == lastIndex - 1
    } else {
        driver != null && driver !== entry && !entry.exiting && (entry === activeTop || index == lastIndex - 1)
    }
    val topProgress: () -> Float = { driver?.progress?.value ?: 1f }
    // The viewer draws its own growth out of the thumbnail, so the host must leave it in place
    // instead of sliding it in from the right. In split-pane mode, the pane container handles slide/fade.
    val slide = !inPane && top != null && !top.expand && !top.growsFromImage
    val routeLayoutDir = LocalLayoutDirection.current
    val cornerShape = remember(screenCorners, routeLayoutDir) { screenCorners.toSquircleShape(routeLayoutDir) }
    val backdropStyle = App.settings.predictiveBackBackdropStyle
    val blurEnabled = blurEffectsEnabled()
    val cardBackdropStyle = when (backdropStyle) {
        PredictiveBackBackdropStyle.Coui, PredictiveBackBackdropStyle.Blur ->
            CardExpandTransitionDefaults.DefaultBackdropStyle.copy(blurEnabled = blurEnabled)
        PredictiveBackBackdropStyle.Dim, PredictiveBackBackdropStyle.None ->
            CardExpandTransitionDefaults.DimOnlyBackdropStyle
    }
    val pageBackdropStyle = when (backdropStyle) {
        PredictiveBackBackdropStyle.Blur -> CardExpandTransitionDefaults.DefaultBackdropStyle.copy(
            blurEnabled = blurEnabled,
            minScale = 1f,
        )
        else -> CardExpandTransitionDefaults.DimOnlyBackdropStyle
    }

    val needsBlurBackdrop = blurEnabled &&
        (backdropStyle == PredictiveBackBackdropStyle.Coui || backdropStyle == PredictiveBackBackdropStyle.Blur)

    // 已被上层静止不透明页面完全遮住的底层路由跳过整棵树绘制，节省 GPU 填充与模糊开销。
    val covered by remember(inPane, isRightPaneEntry, index, nav.stack.size, firstFullscreenIndex) {
        derivedStateOf {
            val checkFrom = when {
                inPane && !isRightPaneEntry -> firstFullscreenIndex
                index >= 0 -> index + 1
                else -> nav.stack.size
            }
            checkFrom < nav.stack.size && nav.stack.drop(checkFrom).any {
                !it.exiting && !it.previewing && !it.growsFromImage &&
                    it.progress.value >= 1f && it.fade.value >= 1f
            }
        }
    }

    // 进场展开 / 退场 / 侧滑预览期间，前景页与底层页均冻结为单张静态 GPU 纹理，
    // 消除转场期间底层 Feed + 顶栏模糊 + 底部熔球玻璃与前景详情页同时逐帧重绘造成的掉帧。
    // 看图页（growsFromImage）由页面自身驱动黑幕淡出与缩回动画，绝不可冻结成静态黑屏快照。
    val feedAutoPlay = LocalFeedVideoAutoPlay.current
    val isSettingsSlide = entry.route is Route.Settings ||
        entry.route is Route.SettingsDetail ||
        entry.route is Route.SettingsSubDetail
    val cacheSettingsSlide = platformUsesNativeOffscreenLayerCache && slide && isTop && isSettingsSlide
    val freezeSelf = !entry.growsFromImage &&
        (((entry.expand || cacheSettingsSlide) && entry.animating) || entry.exiting || entry.previewing)
    val freezeRequested = driver?.belowFrozen == true && driver.landingBottomBar == null
    val freezeBelow = belowTop && !inPane && freezeRequested
    val freezeSnapshot = freezeSelf || freezeBelow
    val hasActiveNativeSurface = entry.hasNativeInteropView ||
        entry.growsFromImage ||
        (entry.route is Route.Main && feedAutoPlay?.activeKey != null)
    val allowPointerThroughWhenFrozen = entry.exiting && !entry.previewing && !hasActiveNativeSurface
    // C7: 退场首帧快照尚未折叠或看图页正在自身缩回期间，将实体树压到下方页面 zIndex 之下并把画面镜像到顶层，
    // 让用户的滑动和点击直接落入下方目标页、立刻打断退场而不吞触控。
    val frozenContentCollapsed = remember(entry) { mutableStateOf(false) }
    val frozenBitmapRef = remember(entry) { arrayOfNulls<ImageBitmap>(1) }
    val scrollReturnTarget = entry.scrollReturnTarget
    val mirrorToOverlay = !inPane &&
        entry.exiting &&
        !entry.previewing &&
        !entry.hasNativeInteropView &&
        (!frozenContentCollapsed.value || scrollReturnTarget != null)
    val decision: () -> RouteBackdropDecision = {
        val currentDriver = driver
        if (currentDriver == null) {
            RouteBackdropDecision(RouteBackdropMode.None, 0f)
        } else {
            resolveRouteBackdropDecision(
                style = backdropStyle,
                belowTop = belowTop,
                inPane = inPane,
                topAnimating = currentDriver.animating,
                topPreviewing = currentDriver.previewing,
                topExiting = currentDriver.exiting,
                topExpand = currentDriver.expand,
                topGrowsFromImage = currentDriver.growsFromImage,
                topProgress = currentDriver.progress.value,
            )
        }
    }
    val mirrorLayer = rememberGraphicsLayer()
    val slideSquircleEnabled = isSquircleEnabled()
    val slideCornerMask = remember {
        if (supportsGpuSquircleCornerMask()) GpuSquircleCornerMask() else null
    }
    val baseZ = when {
        inPane -> 1f
        dualPaneOverlay -> 3.5f
        else -> 1f
    }
    val layerZIndex = when {
        mirrorToOverlay -> 0.5f + index * 0.01f
        inPane -> if (isTop) 2f else 1f
        else -> baseZ + index * 0.01f
    }

    val layer = Modifier
        .fillMaxSize()
        .zIndex(layerZIndex)
        .then(
            if (scrollReturnTarget != null) {
                Modifier.onGloballyPositioned { scrollReturnTarget.sourceOffset = it.positionInRoot() }
            } else {
                Modifier
            },
        )
        .then(
            if (isActiveTop) {
                Modifier
                    .pointerInput(nav, entry) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.any { it.pressed }) {
                                    nav.releaseFrozenBelowOnTouch()
                                }
                            }
                        }
                    }
                    .pointerInput(Unit) { detectTapGestures { } }
            } else {
                Modifier
            },
        )
        .then(
            if (mirrorToOverlay) {
                Modifier.drawWithContent {
                    if (!mirrorLayer.isReleased) {
                        mirrorLayer.record {
                            this@drawWithContent.drawContent()
                        }
                    }
                }
            } else {
                Modifier
            },
        )
        .graphicsLayer {
            if (slide) {
                val isSlidingTop = entry === driver || (!inPane && entry.exiting)
                translationX = when {
                    isSlidingTop -> (1f - progress()) * widthPx
                    belowTop -> -topProgress() * widthPx / RouteParallaxDivisor
                    else -> 0f
                }
                if (isSlidingTop && progress() < 1f) {
                    if (slideCornerMask != null) {
                        clip = false
                        compositingStrategy = CompositingStrategy.Offscreen
                    } else {
                        shape = cornerShape
                        clip = true
                        compositingStrategy = CompositingStrategy.Auto
                    }
                } else {
                    clip = false
                    compositingStrategy = CompositingStrategy.Auto
                }
            }
        }
        .drawWithContent {
            if (!covered) drawContent()
            val isSlidingTop = slide && (entry === driver || (!inPane && entry.exiting))
            if (slideCornerMask != null && isSlidingTop && progress() < 1f) {
                val isRtl = layoutDirection == LayoutDirection.Rtl
                val tl = (if (isRtl) screenCorners.topRight else screenCorners.topLeft).dp.toPx()
                val tr = (if (isRtl) screenCorners.topLeft else screenCorners.topRight).dp.toPx()
                val br = (if (isRtl) screenCorners.bottomLeft else screenCorners.bottomRight).dp.toPx()
                val bl = (if (isRtl) screenCorners.bottomRight else screenCorners.bottomLeft).dp.toPx()
                slideCornerMask.drawMask(
                    scope = this,
                    width = size.width,
                    height = size.height,
                    topLeft = tl,
                    topRight = tr,
                    bottomRight = br,
                    bottomLeft = bl,
                    weight = SquircleDefaults.WeightNormal,
                    squircleEnabled = slideSquircleEnabled,
                    aaPx = 1f,
                )
            }
        }
        .then(
            if (needsBlurBackdrop) {
                Modifier.fastTransitionBackdrop(
                    active = {
                        val mode = decision().mode
                        mode == RouteBackdropMode.CardExpandBackdrop || mode == RouteBackdropMode.PageBlurBackdrop
                    },
                    progress = {
                        val d = decision()
                        if (d.mode == RouteBackdropMode.CardExpandBackdrop || d.mode == RouteBackdropMode.PageBlurBackdrop) {
                            d.progress
                        } else {
                            0f
                        }
                    },
                    style = if (driver?.expand == true) cardBackdropStyle else pageBackdropStyle,
                    surfaceColor = pageContainerColor(),
                    hasWallpaper = rememberActiveFeedWallpaper() != null,
                    freezeKey = freezeRequested,
                    covered = covered,
                    frozenBitmapRef = frozenBitmapRef,
                )
            } else {
                Modifier
            },
        )
        .predictiveBackBackgroundScrim(
            active = {
                val mode = decision().mode
                mode == RouteBackdropMode.PageDimScrim ||
                    (!needsBlurBackdrop && mode == RouteBackdropMode.CardExpandBackdrop)
            },
            backProgress = {
                val d = decision()
                when {
                    d.mode == RouteBackdropMode.PageDimScrim -> d.progress
                    !needsBlurBackdrop && d.mode == RouteBackdropMode.CardExpandBackdrop -> (1f - d.progress).coerceIn(0f, 1f)
                    else -> 1f
                }
            },
            maxAlpha = PredictiveBackMotionDefaults.BACK_SCRIM_MAX_ALPHA,
            color = Color.Black,
        )

    // The viewer reads its own entrance curve through this; everything else is moved by the host.
    val transition = remember(entry) {
        RouteTransition(
            progress = progress,
            exiting = { entry.exiting || entry.previewing },
            offset = { entry.offset.value },
            onHasReturnTarget = { entry.hasReturnTarget = it },
            onRegisterPreferredBounds = { provider -> entry.preferredBoundsProvider = provider },
            onAlignOrigin = { nav.alignOriginNow(entry) },
            onSetBelowFrozen = { frozen -> nav.setBelowFrozen(entry, frozen) },
        )
    }

    // 仅在当前路由为已稳定停靠的栈顶页（无进退场动画、无侧滑预览）时才允许信息流视频自动播放。
    val noFullscreenAbove = !inPane || firstFullscreenIndex >= nav.stack.size
    val feedVideoRouteActive = (isTop || (inPane && !isRightPaneEntry && noFullscreenAbove)) &&
        !entry.animating && !entry.exiting && !entry.previewing
    val routeLinkHandler = if (entry.route is Route.Main) mainLinkHandler else LocalLinkHandler.current
    val routeNav = if (entry.route is Route.Main) mainPaneNav else nav
    val verticalRailActive = LocalVerticalRailActive.current
    val sideSafe = LocalConsumedSideSafePadding.current
    val routeDir = LocalLayoutDirection.current
    val routeFullBleed = entry.route is Route.Images || entry.route is Route.Video
    val needsRouteSidePad = shouldApplyRouteSideSafePadding(
        verticalRailActive = verticalRailActive,
        inPane = inPane,
        isRightPaneEntry = isRightPaneEntry,
        fullWidthInSplitHost = fullWidthInSplitHost,
        routeFullBleed = routeFullBleed,
        sideSafeLeftDp = sideSafe.left.value,
        sideSafeRightDp = sideSafe.right.value,
    )
    val routePadStart = if (routeDir == LayoutDirection.Rtl) sideSafe.right else sideSafe.left
    val routePadEnd = if (routeDir == LayoutDirection.Rtl) sideSafe.left else sideSafe.right
    val routeSurfaceColor = pageContainerColor()
    val routeWallpaper = if (needsRouteSidePad) rememberActiveFeedWallpaper() else null
    val railBleedSlot = remember(entry) { mutableStateOf<(@Composable () -> Unit)?>(null) }
    val stableContent = remember(entry.route, routeNav, needsRouteSidePad, routePadStart, routePadEnd, routeSurfaceColor, routeWallpaper) {
        @Composable {
            if (needsRouteSidePad) {
                // 页面底色/壁纸铺满真实全屏 466pt（侧滑返回不截断），仅内层交互内容避开右侧 84pt 浮栏（C1）。
                Box(Modifier.fillMaxSize().background(routeSurfaceColor)) {
                    if (routeWallpaper != null) {
                        FeedWallpaperBackdrop(
                            bitmap = routeWallpaper,
                            scrimAlpha = App.settings.feedWallpaperScrimAlpha,
                            blurDp = App.settings.feedWallpaperBlurDp,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                    railBleedSlot.value?.invoke()
                    CompositionLocalProvider(LocalVerticalRailBleedSlot provides railBleedSlot) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .padding(start = routePadStart, end = routePadEnd)
                                // 根节点已替子树扣除侧边垂直栏安全区，消费水平 inset 防止 COUI 顶栏二次缩进（C1）。
                                .consumeWindowInsets(
                                    WindowInsets.displayCutout
                                        .union(WindowInsets.navigationBars)
                                        .only(WindowInsetsSides.Horizontal),
                                ),
                        ) {
                            RouteContent(entry.route, routeNav)
                        }
                    }
                }
            } else {
                RouteContent(entry.route, routeNav)
            }
        }
    }

    val parentDispatcherOwner = LocalNavigationEventDispatcherOwner.current
    val entryDispatcherOwner = if (parentDispatcherOwner != null) {
        rememberRouteNavigationEventDispatcherOwner(
            enabled = isActiveTop,
            parent = parentDispatcherOwner,
        )
    } else {
        null
    }

    val imageOrigins = LocalImageOrigins.current
    val returningEntry = driver?.takeIf {
        it !== entry && (isActiveTop || (inPane && isTop)) &&
            it.exiting && !it.previewing && !nav.isPaneEntry(it) &&
            (it.expand || (it.growsFromImage && imageOrigins.viewing?.let(imageOrigins::topBarOverlayOf) == null))
    }
    CompositionLocalProvider(
        LocalRouteTransition provides transition,
        LocalReturningEntry provides returningEntry,
        LocalCurrentNavEntry provides entry,
        LocalBackRouteIsTop provides isActiveTop,
        LocalFeedVideoRouteActive provides feedVideoRouteActive,
        LocalInDetailPane provides isRightPaneEntry,
        LocalLinkHandler provides routeLinkHandler,
    ) {
        ProvideRouteBackDispatcherScope(entryDispatcherOwner) {
            Box(layer) {
                if (entry.expand) {
                    ExpandLayer(entry, screenCorners, progress, { entry.fade.value }, { entry.offset.value }) {
                        DualPaneFreezeHost(
                            dualPaneFreezeEnabled = dualPaneFreezeEnabled,
                            isRightPaneEntry = isRightPaneEntry,
                            isTop = isTop,
                            animating = entry.animating,
                            exiting = entry.exiting,
                            previewing = entry.previewing,
                            rightPaneAnimating = rightPaneAnimating,
                            baseFreeze = freezeSnapshot,
                            hasNativeView = hasActiveNativeSurface,
                            allowPointerThroughWhenFrozen = allowPointerThroughWhenFrozen,
                            collapsedState = frozenContentCollapsed,
                            capturedBitmapOut = frozenBitmapRef,
                            content = stableContent,
                        )
                    }
                } else {
                    DualPaneFreezeHost(
                        dualPaneFreezeEnabled = dualPaneFreezeEnabled,
                        isRightPaneEntry = isRightPaneEntry,
                        isTop = isTop,
                        animating = entry.animating,
                        exiting = entry.exiting,
                        previewing = entry.previewing,
                        rightPaneAnimating = rightPaneAnimating,
                        baseFreeze = freezeSnapshot,
                        hasNativeView = hasActiveNativeSurface,
                        allowPointerThroughWhenFrozen = allowPointerThroughWhenFrozen,
                        collapsedState = frozenContentCollapsed,
                        capturedBitmapOut = frozenBitmapRef,
                        content = stableContent,
                    )
                }
            }
            if (mirrorToOverlay && scrollReturnTarget != null) {
                // C33: 复用原退场层，滚动期间只由下层列表绘制，避免同时在顶栏上方叠画。
                DisposableEffect(scrollReturnTarget, mirrorLayer) {
                    scrollReturnTarget.layer = mirrorLayer
                    onDispose { scrollReturnTarget.layer = null }
                }
            } else if (mirrorToOverlay) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .zIndex(baseZ + index * 0.01f)
                        .drawBehind {
                            progress()
                            entry.fade.value
                            entry.offset.value
                            if (!mirrorLayer.isReleased) {
                                drawLayer(mirrorLayer)
                            }
                        },
                )
            }
        }
    }
}

@Composable
private fun DualPaneFreezeHost(
    dualPaneFreezeEnabled: Boolean,
    isRightPaneEntry: Boolean,
    isTop: Boolean,
    animating: Boolean,
    exiting: Boolean,
    previewing: Boolean,
    rightPaneAnimating: Boolean,
    baseFreeze: Boolean,
    hasNativeView: Boolean,
    allowPointerThroughWhenFrozen: Boolean,
    collapsedState: androidx.compose.runtime.MutableState<Boolean>?,
    capturedBitmapOut: Array<ImageBitmap?>?,
    content: @Composable () -> Unit,
) {
    val dualFreeze = if (dualPaneFreezeEnabled) {
        shouldFreezeDualPane(
            inPane = true,
            isRightPaneEntry = isRightPaneEntry,
            isTop = isTop,
            animating = animating,
            exiting = exiting,
            previewing = previewing,
            leftScrolling = DualPaneScrollCoordinator.isLeftScrolling,
            rightScrolling = DualPaneScrollCoordinator.isRightScrolling,
            rightPaneAnimating = rightPaneAnimating,
            suppressFreeze = if (isRightPaneEntry) {
                DualPaneScrollCoordinator.isRightFreezeSuppressed
            } else {
                DualPaneScrollCoordinator.isLeftFreezeSuppressed
            },
        )
    } else {
        false
    }
    ExitSnapshotHost(
        exiting = baseFreeze || dualFreeze,
        hasNativeView = hasNativeView,
        allowPointerThroughWhenFrozen = if (baseFreeze) allowPointerThroughWhenFrozen else false,
        collapsedState = collapsedState,
        capturedBitmapOut = capturedBitmapOut,
        content = content,
    )
}

@Composable
private fun Modifier.dualPaneScrollAndTouchObserver(
    inDetailPane: Boolean,
    scope: kotlinx.coroutines.CoroutineScope,
): Modifier {
    val connection = remember(inDetailPane, scope) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (abs(available.x) > 0.5f || abs(available.y) > 0.5f) {
                    DualPaneScrollCoordinator.pulseScroll(inDetailPane, scope)
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (abs(consumed.x) > 0.5f || abs(consumed.y) > 0.5f) {
                    DualPaneScrollCoordinator.pulseScroll(inDetailPane, scope)
                }
                return Offset.Zero
            }
        }
    }
    return this
        .pointerInput(inDetailPane) {
            try {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        DualPaneScrollCoordinator.setPaneTouching(
                            inDetailPane = inDetailPane,
                            touching = event.changes.any { it.pressed },
                        )
                    }
                }
            } finally {
                DualPaneScrollCoordinator.setPaneTouching(inDetailPane = inDetailPane, touching = false)
            }
        }
        .nestedScroll(connection)
}

@Composable
private fun ProvideRouteBackDispatcherScope(
    owner: NavigationEventDispatcherOwner?,
    content: @Composable () -> Unit,
) {
    if (owner != null) {
        CompositionLocalProvider(LocalNavigationEventDispatcherOwner provides owner, content = content)
    } else {
        content()
    }
}

@Composable
private fun rememberRouteNavigationEventDispatcherOwner(
    enabled: Boolean,
    parent: NavigationEventDispatcherOwner,
): NavigationEventDispatcherOwner {
    val dispatcher = remember(parent) {
        NavigationEventDispatcher(parent = parent.navigationEventDispatcher).also { it.isEnabled = enabled }
    }
    SideEffect {
        try {
            dispatcher.isEnabled = enabled
        } catch (_: IllegalStateException) {
            // 祖先 dispatcher 已级联释放时忽略迟到的状态同步。
        }
    }
    DisposableEffect(dispatcher) {
        onDispose {
            try {
                dispatcher.dispose()
            } catch (_: IllegalStateException) {
                // 祖先节点级联 dispose 后保持幂等。
            }
        }
    }
    return remember(dispatcher) {
        object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher: NavigationEventDispatcher = dispatcher
        }
    }
}

private val BounceShrinkDp = 2.5.dp
private val BounceShiftDp = 3.5.dp

internal class ExpandFrameRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val pClamped: Float,
)

internal class DetailExpandCrop(
    val left: Float,
    val right: Float,
    val top: Float,
)

internal fun computeDetailExpandCrop(
    enabled: Boolean,
    leftInsetPx: Float,
    rightInsetPx: Float,
    topInsetPx: Float,
    p: Float,
    exiting: Boolean,
): DetailExpandCrop {
    val pClamped = p.coerceIn(0f, 1f)
    if (!enabled) {
        return DetailExpandCrop(
            left = 0f,
            right = 0f,
            top = topInsetPx * (1f - pClamped),
        )
    }
    // 退场高度在 p = 0.24 收到卡片尺寸，交叉淡入在 p = 0.28 -> 0.06 进行；
    // 同步裁掉顶栏与左右深色边距，避免回落途中露出一圈深底和顶栏残影。
    val cropFraction = if (exiting) {
        1f - ((pClamped - 0.24f) / 0.76f).coerceIn(0f, 1f).pow(1.6f)
    } else {
        1f - pClamped
    }
    return DetailExpandCrop(
        left = leftInsetPx * cropFraction,
        right = rightInsetPx * cropFraction,
        top = topInsetPx * cropFraction,
    )
}

internal fun interpolateExpandCornerWeight(originWeight: Float, pClamped: Float): Float =
    lerp(originWeight, SquircleDefaults.WeightNormal, pClamped.coerceIn(0f, 1f))

internal fun Density.computeExpandFrame(
    bounds: Rect,
    stageWidth: Float,
    stageHeight: Float,
    dragOffset: Offset,
    p: Float,
    exiting: Boolean,
): ExpandFrameRect {
    val pClamped = p.coerceIn(0f, 1f)
    val width: Float
    val height: Float
    val left: Float
    val top: Float
    if (p < 0f) {
        val bounceFraction = (-p / 0.0189f).coerceIn(0f, 1.3f)
        val shrinkPx = BounceShrinkDp.toPx() * bounceFraction
        val maxShiftPx = BounceShiftDp.toPx() * bounceFraction
        width = (bounds.width - shrinkPx).coerceAtLeast(bounds.width * 0.85f)
        height = (bounds.height - shrinkPx).coerceAtLeast(bounds.height * 0.85f)
        val dirX = if (stageWidth > 0f) {
            ((bounds.center.x - stageWidth * 0.5f) / (stageWidth * 0.5f)).coerceIn(-1f, 1f)
        } else {
            0f
        }
        val dirY = if (stageHeight > 0f) {
            ((bounds.center.y - stageHeight * 0.5f) / (stageHeight * 0.5f)).coerceIn(-1f, 1f)
        } else {
            0f
        }
        left = bounds.left + (bounds.width - width) * 0.5f + dirX * maxShiftPx
        top = bounds.top + (bounds.height - height) * 0.5f + dirY * maxShiftPx
    } else {
        width = lerp(bounds.width, stageWidth, pClamped)
        val cardH = if (bounds.width > 0f) {
            bounds.height * (width / bounds.width)
        } else {
            lerp(bounds.height, stageHeight, pClamped)
        }
        val boundedCardH = if (bounds.height <= stageHeight) cardH.coerceAtMost(stageHeight) else cardH
        height = if (exiting) {
            val t = ((pClamped - 0.24f) / 0.76f).coerceIn(0f, 1f)
            lerp(boundedCardH, stageHeight, t.pow(1.6f))
        } else {
            lerp(bounds.height, stageHeight, pClamped)
        }
        left = lerp(bounds.left, 0f, pClamped) + dragOffset.x
        top = lerp(bounds.top, 0f, pClamped) + dragOffset.y
    }
    return ExpandFrameRect(left = left, top = top, width = width, height = height, pClamped = pClamped)
}

@Composable
private fun ExpandLayer(
    entry: NavEntry,
    screenCorners: ScreenCornerRadiiDp,
    progress: () -> Float,
    fade: () -> Float,
    offset: () -> Offset = { Offset.Zero },
    content: @Composable () -> Unit,
) {
    val origin = entry.origin ?: return
    val bounds = origin.bounds ?: return
    val density = LocalDensity.current
    val statusBarTop = with(density) {
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx()
    }
    val screenConfig = LocalScreenConfig.current
    val inDetailPane = LocalInDetailPane.current
    val layoutDirection = LocalLayoutDirection.current
    val safePadding = rememberHorizontalSafePadding()
    val expandedInlineHeader = LocalExpandedInlineHeader.current
    val detailIsSplitLandscape = shouldSplitDetailScreen(
        isLandscape = screenConfig.isWide,
        inDetailPane = inDetailPane,
        mode = App.settings.landscapeLayoutMode,
    )
    val cropDetailCard = entry.route is Route.Detail && !detailIsSplitLandscape
    val detailTopBarHeight = if (expandedInlineHeader != null) {
        expandedInlineHeader.totalHeight
    } else {
        pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    }
    val detailTopInsetPx = with(density) { (detailTopBarHeight + 8.dp).toPx() }
    val detailLeftInsetPx = if (cropDetailCard && App.settings.detailCardFrame) {
        with(density) { (12.dp + safePadding.calculateLeftPadding(layoutDirection)).toPx() }
    } else {
        0f
    }
    val detailRightInsetPx = if (cropDetailCard && App.settings.detailCardFrame) {
        with(density) { (12.dp + safePadding.calculateRightPadding(layoutDirection)).toPx() }
    } else {
        0f
    }
    val surface = pageContainerColor()
    val hasWallpaper = (entry.route !is Route.Images && entry.route !is Route.Video) &&
        rememberActiveFeedWallpaper() != null
    val squircleEnabled = isSquircleEnabled() && origin.squircle
    val exiting = entry.exiting || entry.previewing
    val landingBar = if (inDetailPane) null else entry.landingBottomBar
    val snapshotCompositeLayer = rememberGraphicsLayer()
    val gpuSquircleClip = supportsGpuSquircleCornerMask()
    val detailCornerMask = remember { GpuSquircleCornerMask() }
    val snapshotCornerMask = remember { GpuSquircleCornerMask() }
    // C7: 手势阶段已在 RootEdgeSwipe/Root.android.kt 映射完 LandedProgress，这里直接保留原始 p（含 <0 回弹）。
    fun frameProgress(p: Float): Float = p
    fun contentAlpha(p: Float): Float {
        val pClamped = p.coerceIn(0f, 1f)
        return if (exiting) {
            1f - ((ExpandReturnFadeStart - pClamped) / 0.22f).coerceIn(0f, 1f)
        } else {
            ((fade() - 0.02f) / 0.24f).coerceIn(0f, 1f)
        }
    }
    fun warmingPush(): Boolean =
        !exiting && !entry.animating && !entry.previewing && frameProgress(progress()) <= 0.0005f

    DisposableEffect(origin, snapshotCompositeLayer) {
        onDispose {
            origin.layer.alpha = 1f
            snapshotCompositeLayer.setOffscreenCaching(false)
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        // 图层自身的 size 在首帧可能还没量出来，拿它当分母会退化成 1x 缩放，
        // 于是详情页按原始像素塞进卡片矩形、下面空出一截。用根约束做兜底。
        val rootWidthPx = constraints.maxWidth.toFloat()
        val rootHeightPx = constraints.maxHeight.toFloat()
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = frameProgress(progress())
                    val dragOffset = offset()
                    val stageWidth = if (size.width > 0f) size.width else rootWidthPx
                    val stageHeight = if (size.height > 0f) size.height else rootHeightPx
                    val frame = computeExpandFrame(bounds, stageWidth, stageHeight, dragOffset, p, exiting)
                    val crop = computeDetailExpandCrop(
                        enabled = cropDetailCard,
                        leftInsetPx = detailLeftInsetPx,
                        rightInsetPx = detailRightInsetPx,
                        topInsetPx = if (cropDetailCard) detailTopInsetPx else statusBarTop,
                        p = p,
                        exiting = exiting,
                    )
                    val visibleWidth = (stageWidth - crop.left - crop.right).coerceAtLeast(1f)
                    val visibleHeight = (stageHeight - crop.top).coerceAtLeast(1f)
                    val coverX = if (visibleWidth > 0f && frame.width > 0f) frame.width / visibleWidth else 1f
                    val coverY = if (visibleHeight > 0f && frame.height > 0f) frame.height / visibleHeight else 1f
                    val cover = maxOf(coverX, coverY)
                    val scale = if (cropDetailCard) {
                        coverX
                    } else if (cover > 1f) {
                        minOf(coverX, 1f)
                    } else {
                        cover
                    }
                    transformOrigin = TransformOrigin(0f, 0f)
                    translationX = frame.left
                    translationY = frame.top
                    scaleX = scale
                    scaleY = scale
                    val originPx = origin.cornerRadius.toPx()
                    val tlRadius = lerp(originPx, screenCorners.topLeft.dp.toPx(), frame.pClamped) / scale
                    val trRadius = lerp(originPx, screenCorners.topRight.dp.toPx(), frame.pClamped) / scale
                    val brRadius = lerp(originPx, screenCorners.bottomRight.dp.toPx(), frame.pClamped) / scale
                    val blRadius = lerp(originPx, screenCorners.bottomLeft.dp.toPx(), frame.pClamped) / scale
                    val cornerWeight = interpolateExpandCornerWeight(origin.cornerWeight, frame.pClamped)
                    val localW = frame.width / scale
                    val localH = frame.height / scale
                    val needsClip = p < 1f || dragOffset != Offset.Zero
                    if (needsClip) {
                        val hasCorner = tlRadius > 0.5f || trRadius > 0.5f || brRadius > 0.5f || blRadius > 0.5f
                        if (gpuSquircleClip) {
                            shape = ExpandRectClipShape(widthPx = localW, heightPx = localH)
                            clip = true
                            compositingStrategy = if (hasCorner) {
                                CompositingStrategy.Offscreen
                            } else {
                                CompositingStrategy.Auto
                            }
                        } else {
                            shape = ExpandShape(
                                widthPx = localW,
                                heightPx = localH,
                                topLeftPx = tlRadius,
                                topRightPx = trRadius,
                                bottomRightPx = brRadius,
                                bottomLeftPx = blRadius,
                                weight = cornerWeight,
                                squircleEnabled = squircleEnabled,
                            )
                            clip = true
                            compositingStrategy = CompositingStrategy.Auto
                        }
                    } else {
                        clip = false
                        compositingStrategy = CompositingStrategy.Auto
                    }
                }
                .drawWithContent {
                    val p = frameProgress(progress())
                    val warming = warmingPush()
                    if (!exiting && p <= 0.0005f && (!warming || origin.layer.size.width <= 0 || origin.layer.size.height <= 0)) {
                        return@drawWithContent
                    }
                    drawContent()
                    val dragOffset = offset()
                    if (gpuSquircleClip && (p < 1f || dragOffset != Offset.Zero)) {
                        val stageWidth = if (size.width > 0f) size.width else rootWidthPx
                        val stageHeight = if (size.height > 0f) size.height else rootHeightPx
                        val frame = computeExpandFrame(bounds, stageWidth, stageHeight, dragOffset, p, exiting)
                        val crop = computeDetailExpandCrop(
                            enabled = cropDetailCard,
                            leftInsetPx = detailLeftInsetPx,
                            rightInsetPx = detailRightInsetPx,
                            topInsetPx = if (cropDetailCard) detailTopInsetPx else statusBarTop,
                            p = p,
                            exiting = exiting,
                        )
                        val visibleWidth = (stageWidth - crop.left - crop.right).coerceAtLeast(1f)
                        val visibleHeight = (stageHeight - crop.top).coerceAtLeast(1f)
                        val coverX = if (visibleWidth > 0f && frame.width > 0f) frame.width / visibleWidth else 1f
                        val coverY = if (visibleHeight > 0f && frame.height > 0f) frame.height / visibleHeight else 1f
                        val cover = maxOf(coverX, coverY)
                        val scale = if (cropDetailCard) {
                            coverX
                        } else if (cover > 1f) {
                            minOf(coverX, 1f)
                        } else {
                            cover
                        }
                        val originPx = origin.cornerRadius.toPx()
                        val tlRadius = lerp(originPx, screenCorners.topLeft.dp.toPx(), frame.pClamped) / scale
                        val trRadius = lerp(originPx, screenCorners.topRight.dp.toPx(), frame.pClamped) / scale
                        val brRadius = lerp(originPx, screenCorners.bottomRight.dp.toPx(), frame.pClamped) / scale
                        val blRadius = lerp(originPx, screenCorners.bottomLeft.dp.toPx(), frame.pClamped) / scale
                        val cornerWeight = interpolateExpandCornerWeight(origin.cornerWeight, frame.pClamped)
                        detailCornerMask.drawMask(
                            scope = this,
                            width = frame.width / scale,
                            height = frame.height / scale,
                            topLeft = tlRadius,
                            topRight = trRadius,
                            bottomRight = brRadius,
                            bottomLeft = blRadius,
                            weight = cornerWeight,
                            squircleEnabled = squircleEnabled,
                            aaPx = (1f / scale).coerceAtLeast(0.5f),
                        )
                    }
                },
        ) {
            // 详情页只负责画页面本体与交叉淡入用的纯色遮罩；原卡片快照改由外层覆盖层绘制，
            // 因为这一层会被整体缩小到卡片尺寸，装不下比屏幕高的卡片。
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = frameProgress(progress())
                        val crop = computeDetailExpandCrop(
                            enabled = cropDetailCard,
                            leftInsetPx = detailLeftInsetPx,
                            rightInsetPx = detailRightInsetPx,
                            topInsetPx = if (cropDetailCard) detailTopInsetPx else statusBarTop,
                            p = p,
                            exiting = exiting,
                        )
                        translationX = -crop.left
                        translationY = -crop.top
                        if (hasWallpaper || landingBar != null) {
                            val ca = contentAlpha(p)
                            val warming = warmingPush()
                            val preCapture = !exiting && !entry.previewing && p <= 0.01f
                            compositingStrategy = if (ca in 0.001f..0.999f) {
                                CompositingStrategy.Offscreen
                            } else {
                                CompositingStrategy.Auto
                            }
                            alpha = if (warming || preCapture) 0.001f else ca
                        }
                    }
                    .drawWithContent {
                        val p = frameProgress(progress())
                        val warming = warmingPush()
                        val preCapture = !exiting && !entry.previewing && p <= 0.01f
                        val ca = contentAlpha(p)
                        if (ca > 0.001f || warming || preCapture) {
                            drawContent()
                        }
                        val overlayAlpha = computeExpandDetailOverlayAlpha(
                            hasWallpaper = hasWallpaper,
                            hasSnapshot = hasUsableExpandSnapshot(origin, bounds) && !snapshotCompositeLayer.isReleased,
                            warming = warming,
                            contentAlpha = ca,
                        )
                        if (overlayAlpha > 0.001f) {
                            drawRect(surface.copy(alpha = overlayAlpha))
                        }
                    },
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(if (hasWallpaper) Color.Transparent else surface),
                ) { content() }
            }
        }
        // 原卡片快照：在屏幕坐标系里按「当前落位矩形」裁剪后绘制。
        // 不能塞进上面那个被整体缩放成卡片尺寸的图层——快照要按 screenWidth/cardWidth 预放大
        // 才能抵消图层缩放，而放大后的高度一旦超过图层高度就会被录制裁掉，
        // 于是比屏幕高的卡片返回时只剩上半截、图片整块丢失。
        val snapshotClipPath = remember { Path() }
        val drawSnapshot: DrawScope.() -> Unit = {
            val p = frameProgress(progress())
            val alpha = if (landingBar != null || warmingPush()) 1f else 1f - contentAlpha(p)
            val frame = computeExpandFrame(
                bounds = bounds,
                stageWidth = size.width,
                stageHeight = size.height,
                dragOffset = offset(),
                p = p,
                exiting = exiting,
            )
            val cornerWeight = interpolateExpandCornerWeight(origin.cornerWeight, frame.pClamped)
            val snapshotBackdrop = if (hasWallpaper) {
                null
            } else if (origin.snapshotBackdrop.isSpecified) {
                origin.snapshotBackdrop
            } else {
                surface
            }
            drawCardSnapshot(
                layer = origin.layer,
                rasterBitmap = origin.rasterBitmap,
                compositeLayer = snapshotCompositeLayer,
                backdropSurface = snapshotBackdrop,
                bounds = bounds,
                frame = frame,
                alpha = alpha,
                cornerRadius = origin.cornerRadius,
                screenCorners = screenCorners,
                cornerWeight = cornerWeight,
                squircleEnabled = squircleEnabled,
                clipPathBuffer = snapshotClipPath,
                gpuCornerMask = if (gpuSquircleClip) snapshotCornerMask else null,
            )
        }
        if (landingBar == null) {
            Box(Modifier.fillMaxSize().drawBehind(drawSnapshot))
        } else {
            // C34: 只在底栏下画一份完整卡片，让上方的详情按原曲线淡出，保留卡片回弹。
            DisposableEffect(landingBar, drawSnapshot) {
                landingBar.returningCard = drawSnapshot
                onDispose {
                    if (landingBar.returningCard === drawSnapshot) landingBar.returningCard = null
                }
            }
        }
    }
}

internal fun hasUsableExpandSnapshot(origin: ExpandOrigin, bounds: Rect): Boolean {
    if (bounds.width <= 0f || bounds.height <= 0f) return false
    val srcW = origin.rasterBitmap?.width ?: origin.layer.size.width
    val srcH = origin.rasterBitmap?.height ?: origin.layer.size.height
    return srcW > 0 && srcH > 0
}

/**
 * 详情页本体上方纯色遮罩透明度：
 * 快照覆盖层有效时改为在快照离屏合成层内先铺实色底再一次性按 `1 - contentAlpha` 交叉淡入，
 * 避免双侧各自半透叠加在 `ca = 0.5` 时泄漏 25% 底色造成闪黑（深色）/闪白（浅色）。
 */
internal fun computeExpandDetailOverlayAlpha(
    hasWallpaper: Boolean,
    hasSnapshot: Boolean,
    warming: Boolean,
    contentAlpha: Float,
): Float {
    if (hasWallpaper || hasSnapshot) return 0f
    return if (warming) 1f else (1f - contentAlpha).coerceIn(0f, 1f)
}

private fun DrawScope.drawCardSnapshot(
    layer: GraphicsLayer,
    rasterBitmap: ImageBitmap?,
    compositeLayer: GraphicsLayer,
    backdropSurface: Color?,
    bounds: Rect,
    frame: ExpandFrameRect,
    alpha: Float,
    cornerRadius: Dp,
    screenCorners: ScreenCornerRadiiDp,
    cornerWeight: Float,
    squircleEnabled: Boolean,
    clipPathBuffer: Path,
    gpuCornerMask: GpuSquircleCornerMask? = null,
) {
    if (alpha <= 0.001f) {
        if (rasterBitmap == null && layer.alpha != 1f) layer.alpha = 1f
        compositeLayer.setOffscreenCaching(false)
        return
    }
    val srcW = rasterBitmap?.width ?: layer.size.width
    val srcH = rasterBitmap?.height ?: layer.size.height
    if (srcW <= 0 || srcH <= 0) {
        compositeLayer.setOffscreenCaching(false)
        return
    }
    if (bounds.width <= 0f || bounds.height <= 0f) {
        compositeLayer.setOffscreenCaching(false)
        return
    }
    val width = frame.width
    val height = frame.height
    if (width <= 0f || height <= 0f) {
        compositeLayer.setOffscreenCaching(false)
        return
    }
    val originPx = cornerRadius.toPx()
    val tl = lerp(originPx, screenCorners.topLeft.dp.toPx(), frame.pClamped).coerceAtLeast(0f)
    val tr = lerp(originPx, screenCorners.topRight.dp.toPx(), frame.pClamped).coerceAtLeast(0f)
    val br = lerp(originPx, screenCorners.bottomRight.dp.toPx(), frame.pClamped).coerceAtLeast(0f)
    val bl = lerp(originPx, screenCorners.bottomLeft.dp.toPx(), frame.pClamped).coerceAtLeast(0f)
    // 两轴共用一个比例（取较小的那个），整张卡片等比放进落位矩形：正文和图片不会被拉扁，
    // 也不会被裁掉下半截。横竖屏一致。
    val scale = minOf(width / srcW, height / srcH)
    val drawnWidth = srcW * scale
    val drawnHeight = srcH * scale
    val offsetX = (width - drawnWidth) / 2f
    val offsetY = (height - drawnHeight) / 2f
    fun DrawScope.drawSnapshotContent(contentAlpha: Float) {
        withTransform({ translate(offsetX, offsetY) }) {
            if (rasterBitmap != null) {
                drawImage(
                    image = rasterBitmap,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(
                        drawnWidth.roundToInt().coerceAtLeast(1),
                        drawnHeight.roundToInt().coerceAtLeast(1),
                    ),
                    alpha = contentAlpha,
                )
            } else {
                layer.alpha = contentAlpha
                withTransform({ scale(scale, scale, pivot = Offset.Zero) }) {
                    drawLayer(layer)
                }
            }
        }
    }
    val compositeW = ceil(width).toInt().coerceAtLeast(1)
    val compositeH = ceil(height).toInt().coerceAtLeast(1)
    val hasCorner = tl > 0.5f || tr > 0.5f || br > 0.5f || bl > 0.5f
    if (gpuCornerMask != null && !compositeLayer.isReleased && compositeW <= 4096 && compositeH <= 4096) {
        compositeLayer.setOffscreenCaching(true)
        compositeLayer.alpha = alpha
        compositeLayer.record(size = IntSize(compositeW, compositeH)) {
            if (backdropSurface != null) {
                drawRect(
                    color = backdropSurface,
                    size = Size(compositeW.toFloat(), compositeH.toFloat()),
                )
            }
            drawSnapshotContent(contentAlpha = 1f)
            if (hasCorner) {
                gpuCornerMask.drawMask(
                    scope = this,
                    width = width,
                    height = height,
                    topLeft = tl,
                    topRight = tr,
                    bottomRight = br,
                    bottomLeft = bl,
                    weight = cornerWeight,
                    squircleEnabled = squircleEnabled,
                    aaPx = 1f,
                )
            }
        }
        withTransform({ translate(frame.left, frame.top) }) {
            drawLayer(compositeLayer)
        }
        return
    }
    clipPathBuffer.rewind()
    if (hasCorner) {
        clipPathBuffer.addSquircleRoundRect(
            rect = Rect(0f, 0f, width, height),
            topLeft = tl,
            topRight = tr,
            bottomRight = br,
            bottomLeft = bl,
            squircleEnabled = squircleEnabled,
            capsuleCircleBlend = true,
            weight = cornerWeight,
        )
    } else {
        clipPathBuffer.addRect(Rect(0f, 0f, width, height))
    }
    withTransform({ translate(frame.left, frame.top) }) {
        clipPath(clipPathBuffer) {
            if (backdropSurface != null && alpha < 0.999f && !compositeLayer.isReleased) {
                val compositeSize = IntSize(compositeW, compositeH)
                compositeLayer.setOffscreenCaching(true)
                compositeLayer.alpha = alpha
                compositeLayer.record(size = compositeSize) {
                    drawRect(
                        color = backdropSurface,
                        size = Size(compositeSize.width.toFloat(), compositeSize.height.toFloat()),
                    )
                    drawSnapshotContent(contentAlpha = 1f)
                }
                drawLayer(compositeLayer)
            } else {
                compositeLayer.setOffscreenCaching(false)
                if (backdropSurface != null) {
                    drawRect(
                        color = backdropSurface,
                        size = Size(ceil(width), ceil(height)),
                    )
                }
                drawSnapshotContent(contentAlpha = alpha)
            }
        }
    }
}


@Composable
private fun RouteContent(route: Route, nav: NavState) {
    val activeWallpaperBitmap = rememberActiveFeedWallpaper()
    val showWallpaper = activeWallpaperBitmap != null && route !is Route.Images && route !is Route.Video
    val cardAlpha = if (showWallpaper) App.settings.feedWallpaperCardAlpha else 1f
    val routeRendersInsideBackdrop = when (route) {
        Route.Main,
        is Route.Detail,
        is Route.EditHistory,
        is Route.Profile,
        is Route.Relations,
        is Route.Notifications,
        is Route.Messages,
        is Route.Chat,
        is Route.GroupInfo,
        is Route.GroupMembers,
        is Route.GroupHistorySearch,
        is Route.Container,
        is Route.SuperTopic,
        is Route.Topic,
        is Route.TopicFeed,
        Route.Drafts,
        Route.History,
        Route.ReadLater,
        Route.Favorites,
        Route.MyLikes,
        Route.Settings,
        Route.SettingsSearch,
        is Route.SettingsDetail,
        is Route.SettingsSubDetail,
        Route.PredictiveBackSettings,
        Route.WallpaperSettings,
        Route.MediaTopBarSettings,
        Route.BottomBarOrderSettings,
        Route.CenterMenuSettings,
        Route.StatusMoreMenuSettings,
        Route.ProfileMoreMenuSettings,
        Route.AnywhereSettings,
        Route.AnywhereRuleEditor,
        Route.AnywherePageSelect,
        Route.AnywhereActionSelect,
        Route.AnywhereSuperTopicSelect,
        Route.ContentFilterSettings,
        Route.McpSettings,
        Route.About,
        Route.Changelog,
        Route.Nearby,
        is Route.Vote,
        -> true
        else -> false
    }
    CompositionLocalProvider(
        LocalFeedWallpaperActive provides showWallpaper,
        LocalActiveFeedWallpaper provides if (showWallpaper) activeWallpaperBitmap else null,
        LocalFeedCardAlpha provides cardAlpha,
    ) {
        Box(Modifier.fillMaxSize()) {
            if (showWallpaper && activeWallpaperBitmap != null && !routeRendersInsideBackdrop) {
                FeedWallpaperBackdrop(
                    bitmap = activeWallpaperBitmap,
                    scrimAlpha = App.settings.feedWallpaperScrimAlpha,
                    blurDp = App.settings.feedWallpaperBlurDp,
                    modifier = Modifier.matchParentSize(),
                )
            }
            RouteContentBody(route, nav)
        }
    }
}

@Composable
private fun RouteContentBody(route: Route, nav: NavState) {
    when (route) {
        Route.Main -> MainShell(nav)
        is Route.Login -> LoginScreen(nav, route.addAccount, route.fresh, route.relogin)
        is Route.SmsLogin -> SmsLoginScreen(nav, route.addAccount, route.relogin)
        is Route.Detail -> DetailScreen(
            nav,
            route.id,
            route.mid,
            route.readOnly || App.repo.guest,
            route.initialSection,
            route.fromHistory,
            route.targetCommentId,
            route.targetRootCommentId,
        )
        is Route.EditHistory -> EditHistoryScreen(nav, route.mid)
        is Route.Profile -> ProfileScreen(nav, route.uid)
        is Route.Relations -> RelationsScreen(nav, route.uid, route.kind)
        is Route.Publish -> PublishScreen(
            nav = nav,
            draft = route.draft,
            initialMediaUris = route.initialMediaUris,
            initialSuperTopicId = route.superTopicId,
            initialSuperTopicTitle = route.superTopicTitle,
        )
        is Route.EditStatus -> PublishScreen(nav, draft = "", editStatusId = route.id, editStatusMid = route.mid)
        is Route.Chat -> ChatScreen(
            nav = nav,
            uid = route.uid,
            name = route.name,
            gid = route.gid,
            unreadHint = route.unread,
            memberCount = route.memberCount,
            bulletin = route.bulletin,
        )
        is Route.GroupInfo -> GroupInfoScreen(
            nav = nav,
            gid = route.gid,
            fallbackName = route.name,
            fallbackBulletin = route.bulletin,
            memberCountHint = route.memberCount,
        )
        is Route.GroupMembers -> GroupMembersScreen(
            nav = nav,
            gid = route.gid,
            fallbackName = route.name,
            initialFilter = route.initialFilter,
        )
        is Route.GroupHistorySearch -> GroupHistorySearchScreen(
            nav = nav,
            gid = route.gid,
            fallbackName = route.name,
            initialTab = route.initialTab,
            initialMemberUid = route.initialMemberUid,
        )
        is Route.Messages -> MessagesRouteScreen(nav, route.initialTab)
        is Route.Notifications -> NotificationsScreen(nav, route.initialTab)
        is Route.Web -> WebScreen(nav, route.url, route.title)
        is Route.Container -> when {
            route.cid == "230267" -> FavoritesScreen(nav)
            route.cid.startsWith("106003") -> HotSearchScreen(nav, route.cid, route.title)
            else -> ContainerScreen(nav, route.cid, route.title)
        }
        is Route.SuperTopic -> SuperTopicScreen(nav, route.containerId, route.fallbackUrl)
        Route.Drafts -> DraftsScreen(nav)
        Route.History -> HistoryScreen(nav)
        Route.ReadLater -> ReadLaterScreen(nav)
        Route.Accounts -> AccountsScreen(nav)
        Route.Favorites -> FavoritesScreen(nav)
        Route.MyLikes -> MyLikesScreen(nav)
        Route.Settings -> SettingsScreen(nav)
        Route.SettingsSearch -> SettingsScreen(nav, initialSearchExpanded = true, popOnSearchCancel = true)
        is Route.SettingsDetail -> SettingsGroupScreen(nav, route.group)
        is Route.SettingsSubDetail -> SettingsSubPageScreen(nav, route.page)
        Route.PredictiveBackSettings -> PredictiveBackSettingsScreen(nav)
        Route.WallpaperSettings -> WallpaperSettingsScreen(nav)
        Route.MediaTopBarSettings -> MediaTopBarSettingsScreen(nav)
        Route.BottomBarOrderSettings -> BottomBarOrderSettingsScreen(nav)
        Route.CenterMenuSettings -> CenterMenuSettingsScreen(nav)
        Route.StatusMoreMenuSettings -> StatusMoreMenuSettingsScreen(nav)
        Route.ProfileMoreMenuSettings -> ProfileMoreMenuSettingsScreen(nav)
        Route.AnywhereSettings -> AnywhereSettingsScreen(nav)
        Route.AnywhereRuleEditor -> AnywhereRuleEditorScreen(nav)
        Route.AnywherePageSelect -> AnywherePageSelectScreen(nav)
        Route.AnywhereActionSelect -> AnywhereActionSelectScreen(nav)
        Route.AnywhereSuperTopicSelect -> AnywhereSuperTopicSelectScreen(nav)
        Route.ContentFilterSettings -> ContentFilterSettingsScreen(nav)
        Route.McpSettings -> McpSettingsScreen(nav)
        Route.About -> AboutScreen(nav)
        Route.Changelog -> ChangelogScreen(nav)
        Route.Nearby -> NearbyScreen(nav)
        is Route.Topic -> TopicScreen(nav, route.name)
        is Route.TopicFeed -> TopicFeedScreen(nav, route.topic)
        is Route.Images -> ImageViewerScreen(nav, route.pics, route.index, route.editableAvatar)
        is Route.Video -> VideoScreen(nav, route.url, route.title, route.isLive, route.fid, route.statusId, route.cover)
        is Route.Vote -> VoteScreen(nav, route.voteId)
        Route.TabLab -> TabBarLabScreen()
    }
}

private data class ExpandRectClipShape(
    private val widthPx: Float,
    private val heightPx: Float,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val w = widthPx.coerceAtLeast(0f)
        val h = heightPx.coerceAtLeast(0f)
        return if (w <= 0f || h <= 0f) Outline.Rectangle(Rect.Zero) else Outline.Rectangle(Rect(0f, 0f, w, h))
    }
}

internal data class ExpandShape(
    private val widthPx: Float,
    private val heightPx: Float,
    private val topLeftPx: Float,
    private val topRightPx: Float,
    private val bottomRightPx: Float,
    private val bottomLeftPx: Float,
    private val weight: Float = SquircleDefaults.WeightNormal,
    private val squircleEnabled: Boolean = true,
) : Shape {
    constructor(
        widthPx: Float,
        heightPx: Float,
        radiusPx: Float,
        weight: Float = SquircleDefaults.WeightNormal,
        squircleEnabled: Boolean = true,
    ) : this(widthPx, heightPx, radiusPx, radiusPx, radiusPx, radiusPx, weight, squircleEnabled)

    /** 宽度跟随图层自身宽度（整屏超椭圆圆角用）。 */
    constructor(heightPx: Float, radiusPx: Float, squircleEnabled: Boolean = true) :
        this(Float.NaN, heightPx, radiusPx, radiusPx, radiusPx, radiusPx, SquircleDefaults.WeightNormal, squircleEnabled)

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        // widthPx / heightPx 都是「图层局部坐标」，会被图层的缩放矩阵再乘一次。
        // 转场时图层按 cover 缩放，局部宽度必须传「落位宽度 / 缩放」，
        // 否则乘回缩放后比落位矩形还宽，超出的部分会盖住旁边的页面。
        // 高度可以大于图层自身高度（卡片比屏幕高时就是这样），不能按 size.height 截断，
        // 否则返回动画的落位矩形会被裁成半截。
        val width = if (widthPx.isNaN()) size.width else widthPx.coerceAtLeast(0f)
        val height = heightPx.coerceAtLeast(0f)
        val tl = topLeftPx.coerceAtLeast(0f)
        val tr = topRightPx.coerceAtLeast(0f)
        val br = bottomRightPx.coerceAtLeast(0f)
        val bl = bottomLeftPx.coerceAtLeast(0f)
        if (width <= 0f || height <= 0f) return Outline.Rectangle(Rect.Zero)
        if (tl <= 0.5f && tr <= 0.5f && br <= 0.5f && bl <= 0.5f) return Outline.Rectangle(Rect(0f, 0f, width, height))
        // C7: 全程使用连续曲率圆角而非正圆，避免退回卡片收尾瞬间发生圆角跳变。
        val path = Path().apply {
            addSquircleRoundRect(
                rect = Rect(0f, 0f, width, height),
                topLeft = tl,
                topRight = tr,
                bottomRight = br,
                bottomLeft = bl,
                squircleEnabled = squircleEnabled,
                capsuleCircleBlend = true,
                weight = weight,
            )
        }
        return Outline.Generic(path)
    }
}

private fun ScreenCornerRadiiDp.toSquircleShape(layoutDirection: LayoutDirection): SquircleShape =
    if (layoutDirection == LayoutDirection.Rtl) {
        SquircleShape(
            topStart = topRight.dp,
            topEnd = topLeft.dp,
            bottomEnd = bottomLeft.dp,
            bottomStart = bottomRight.dp,
        )
    } else {
        SquircleShape(
            topStart = topLeft.dp,
            topEnd = topRight.dp,
            bottomEnd = bottomRight.dp,
            bottomStart = bottomLeft.dp,
        )
    }

private class BlurTierBuffer {
    var width: Int = 0
    var height: Int = 0

    fun reset(layer: GraphicsLayer) {
        width = 0
        height = 0
        layer.setOffscreenCaching(false)
        if (!layer.isReleased) {
            layer.renderEffect = null
        }
    }
}

private class FastBackdropCaptureState {
    var captured: Boolean = false
    var freezeKey: Boolean = false
    var mpsTiers: BackdropBlurTiers? = null
    var sourceWidth: Int = 0
    var sourceHeight: Int = 0
    var maxBlurRadiusPx: Float = 0f
    val mid = BlurTierBuffer()
    val heavy = BlurTierBuffer()
    private var featherSize: Size = Size.Zero
    private var featherSurface: Color = Color.Unspecified
    private var featherEdgeX: Float = 0f
    private var featherEdgeY: Float = 0f
    private var topBrush: Brush? = null
    private var bottomBrush: Brush? = null
    private var leftBrush: Brush? = null
    private var rightBrush: Brush? = null

    fun reset(midLayer: GraphicsLayer, heavyLayer: GraphicsLayer) {
        captured = false
        freezeKey = false
        mpsTiers = null
        sourceWidth = 0
        sourceHeight = 0
        maxBlurRadiusPx = 0f
        mid.reset(midLayer)
        heavy.reset(heavyLayer)
    }

    fun drawEdgeFeathers(
        scope: DrawScope,
        drawSize: Size,
        surface: Color,
        edgeX: Float,
        edgeY: Float,
        alpha: Float,
    ) {
        if (alpha <= 0.005f || (edgeX <= 0f && edgeY <= 0f)) return
        if (topBrush == null ||
            featherSize != drawSize ||
            featherSurface != surface ||
            featherEdgeX != edgeX ||
            featherEdgeY != edgeY
        ) {
            featherSize = drawSize
            featherSurface = surface
            featherEdgeX = edgeX
            featherEdgeY = edgeY
            val pad = 2f
            topBrush = if (edgeY > 0f) {
                Brush.verticalGradient(
                    0.0f to surface,
                    0.35f to surface.copy(alpha = surface.alpha * 0.65f),
                    0.70f to surface.copy(alpha = surface.alpha * 0.22f),
                    1.0f to Color.Transparent,
                    startY = pad.coerceAtMost(edgeY * 0.5f),
                    endY = edgeY,
                )
            } else {
                null
            }
            bottomBrush = if (edgeY > 0f) {
                val startY = (drawSize.height - edgeY).coerceAtLeast(0f)
                val endY = (drawSize.height - pad).coerceAtLeast(startY + 1f)
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.30f to surface.copy(alpha = surface.alpha * 0.22f),
                    0.65f to surface.copy(alpha = surface.alpha * 0.65f),
                    1.0f to surface,
                    startY = startY,
                    endY = endY,
                )
            } else {
                null
            }
            leftBrush = if (edgeX > 0f) {
                Brush.horizontalGradient(
                    0.0f to surface,
                    0.35f to surface.copy(alpha = surface.alpha * 0.65f),
                    0.70f to surface.copy(alpha = surface.alpha * 0.22f),
                    1.0f to Color.Transparent,
                    startX = pad.coerceAtMost(edgeX * 0.5f),
                    endX = edgeX,
                )
            } else {
                null
            }
            rightBrush = if (edgeX > 0f) {
                val startX = (drawSize.width - edgeX).coerceAtLeast(0f)
                val endX = (drawSize.width - pad).coerceAtLeast(startX + 1f)
                Brush.horizontalGradient(
                    0.0f to Color.Transparent,
                    0.30f to surface.copy(alpha = surface.alpha * 0.22f),
                    0.65f to surface.copy(alpha = surface.alpha * 0.65f),
                    1.0f to surface,
                    startX = startX,
                    endX = endX,
                )
            } else {
                null
            }
        }
        val bleed = 8f
        topBrush?.let {
            scope.drawRect(
                brush = it,
                topLeft = Offset(-bleed, -bleed),
                size = Size(drawSize.width + bleed * 2f, edgeY + bleed),
                alpha = alpha,
            )
        }
        bottomBrush?.let {
            val y = (drawSize.height - edgeY).coerceAtLeast(0f)
            scope.drawRect(
                brush = it,
                topLeft = Offset(-bleed, y),
                size = Size(drawSize.width + bleed * 2f, drawSize.height - y + bleed),
                alpha = alpha,
            )
        }
        leftBrush?.let {
            scope.drawRect(
                brush = it,
                topLeft = Offset(-bleed, -bleed),
                size = Size(edgeX + bleed, drawSize.height + bleed * 2f),
                alpha = alpha,
            )
        }
        rightBrush?.let {
            val x = (drawSize.width - edgeX).coerceAtLeast(0f)
            scope.drawRect(
                brush = it,
                topLeft = Offset(x, -bleed),
                size = Size(drawSize.width - x + bleed, drawSize.height + bleed * 2f),
                alpha = alpha,
            )
        }
    }
}

private fun ContentDrawScope.recordBlurTier(
    layer: GraphicsLayer,
    buffer: BlurTierBuffer,
    downscale: Float,
    effect: BlurEffect,
) {
    val scaledW = (size.width * downscale).roundToInt().coerceAtLeast(1)
    val scaledH = (size.height * downscale).roundToInt().coerceAtLeast(1)
    val sx = scaledW / size.width
    val sy = scaledH / size.height
    layer.setRectOutline(Offset.Zero, Size(scaledW.toFloat(), scaledH.toFloat()))
    layer.clip = true
    layer.setOffscreenCaching(platformUsesNativeOffscreenLayerCache)
    layer.renderEffect = effect
    layer.record(size = IntSize(scaledW, scaledH)) {
        withTransform({ scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) }) {
            this@recordBlurTier.drawContent()
        }
    }
    buffer.width = scaledW
    buffer.height = scaledH
}

private fun DrawScope.drawBlurTier(
    layer: GraphicsLayer,
    buffer: BlurTierBuffer,
    alpha: Float,
) {
    if (buffer.width > 0 && buffer.height > 0 && !layer.isReleased) {
        layer.alpha = alpha
        val invX = size.width / buffer.width
        val invY = size.height / buffer.height
        withTransform({ scale(scaleX = invX, scaleY = invY, pivot = Offset.Zero) }) {
            drawLayer(layer)
        }
    }
}

private fun DrawScope.drawBackdropLayers(
    p: Float,
    canBlur: Boolean,
    captureState: FastBackdropCaptureState,
    midLayer: GraphicsLayer,
    heavyLayer: GraphicsLayer,
    drawOriginal: () -> Unit,
) {
    if (!canBlur || !captureState.captured) {
        drawOriginal()
        return
    }
    val mpsTiers = captureState.mpsTiers
    if (mpsTiers != null) {
        val dstSize = IntSize(
            size.width.roundToInt().coerceAtLeast(1),
            size.height.roundToInt().coerceAtLeast(1),
        )
        when {
            p < BackdropLightPivot -> {
                drawOriginal()
                val lightAlpha = (p / BackdropLightPivot).coerceIn(0f, 1f)
                if (lightAlpha > 0.005f) {
                    drawImage(
                        image = mpsTiers.light,
                        dstOffset = IntOffset.Zero,
                        dstSize = dstSize,
                        alpha = lightAlpha,
                    )
                }
            }
            p < BackdropMidPivot -> {
                val midAlpha = ((p - BackdropLightPivot) / (BackdropMidPivot - BackdropLightPivot)).coerceIn(0f, 1f)
                if (midAlpha < 0.99f) {
                    drawImage(
                        image = mpsTiers.light,
                        dstOffset = IntOffset.Zero,
                        dstSize = dstSize,
                        alpha = 1f,
                    )
                }
                if (midAlpha > 0.005f) {
                    drawImage(
                        image = mpsTiers.mid,
                        dstOffset = IntOffset.Zero,
                        dstSize = dstSize,
                        alpha = midAlpha,
                    )
                }
            }
            else -> {
                val heavyAlpha = ((p - BackdropMidPivot) / (1f - BackdropMidPivot)).coerceIn(0f, 1f)
                if (heavyAlpha < 0.99f) {
                    drawImage(
                        image = mpsTiers.mid,
                        dstOffset = IntOffset.Zero,
                        dstSize = dstSize,
                        alpha = 1f,
                    )
                }
                if (heavyAlpha > 0.005f) {
                    drawImage(
                        image = mpsTiers.heavy,
                        dstOffset = IntOffset.Zero,
                        dstSize = dstSize,
                        alpha = heavyAlpha,
                    )
                }
            }
        }
        return
    }
    val hasMidTier = captureState.mid.width > 0 && !midLayer.isReleased
    val midPivot = 0.25f
    if (hasMidTier) {
        if (p < midPivot) {
            drawOriginal()
            val midAlpha = (p / midPivot).coerceIn(0f, 1f)
            if (midAlpha > 0.005f) {
                drawBlurTier(midLayer, captureState.mid, midAlpha)
            }
        } else {
            val heavyAlpha = ((p - midPivot) / (1f - midPivot)).coerceIn(0f, 1f)
            if (heavyAlpha < 0.99f) {
                drawBlurTier(midLayer, captureState.mid, 1f)
            }
            if (heavyAlpha > 0.005f) {
                drawBlurTier(heavyLayer, captureState.heavy, heavyAlpha)
            }
        }
    } else {
        if (p < 0.99f) drawOriginal()
        drawBlurTier(heavyLayer, captureState.heavy, p)
    }
}

/**
 * C7: 迁移 BiliCO 两档降采样模糊与边缘羽化背景过渡，缩放底层时不露出页面外框裁切边界；
 * iOS 端改由 Metal Performance Shaders 原生高斯模糊单次捕获 3 档高清纹理，避免 Skiko 每帧重放与全屏模糊。
 */
@Composable
private fun Modifier.fastTransitionBackdrop(
    active: () -> Boolean,
    progress: () -> Float,
    style: CardExpandBackdropStyle,
    surfaceColor: Color,
    hasWallpaper: Boolean,
    freezeKey: Boolean,
    covered: Boolean,
    frozenBitmapRef: Array<ImageBitmap?>,
): Modifier {
    val density = LocalDensity.current
    val maxBlurRadiusPx = with(density) { style.maxBlurRadius.toPx() }
    val useBlur = style.blurEnabled && isPredictiveBackBlurSupported() && maxBlurRadiusPx > 0f
    val sourceLayer = rememberGraphicsLayer()
    val midLayer = rememberGraphicsLayer()
    val heavyLayer = rememberGraphicsLayer()
    val useOffscreen = platformUsesNativeOffscreenLayerCache
    val midDownscale = if (useOffscreen) 0.3f else 0.25f
    val heavyDownscale = if (useOffscreen) 0.2f else 0.15f
    val midBlurRadiusPx = with(density) { 10.dp.toPx() }.coerceAtMost(maxBlurRadiusPx * 0.45f)
    val featherEdgeXPx = with(density) { 28.dp.toPx() }
    val featherEdgeYPx = with(density) { 38.dp.toPx() }
    val blurEffectCache = remember { HashMap<Int, BlurEffect>(64) }
    fun obtainBlurEffect(radiusPx: Float): BlurEffect {
        val quantized = (kotlin.math.round(radiusPx * 2f) / 2f).coerceAtLeast(1.2f)
        val key = (quantized * 2f).roundToInt()
        blurEffectCache[key]?.let { return it }
        if (blurEffectCache.size >= 128) blurEffectCache.clear()
        return BlurEffect(quantized, quantized, TileMode.Clamp).also { blurEffectCache[key] = it }
    }
    val midEffect = remember(midBlurRadiusPx, useBlur) {
        if (useBlur && midBlurRadiusPx > 0f) {
            val r = (midBlurRadiusPx * midDownscale).coerceAtLeast(1f)
            BlurEffect(r, r, TileMode.Clamp)
        } else {
            null
        }
    }
    val heavyEffect = remember(maxBlurRadiusPx, useBlur) {
        if (useBlur) {
            val r = (maxBlurRadiusPx * heavyDownscale).coerceAtLeast(1f)
            BlurEffect(r, r, TileMode.Clamp)
        } else {
            null
        }
    }
    val captureState = remember { FastBackdropCaptureState() }
    // 上层页面完全遮住底层时立即释放模糊纹理，既节省内存也保证退场首帧重新捕获对齐后的页面与底页快照。
    SideEffect {
        if (covered && captureState.captured) {
            captureState.reset(midLayer, heavyLayer)
            sourceLayer.setOffscreenCaching(false)
            if (!sourceLayer.isReleased) sourceLayer.renderEffect = null
        }
    }

    return drawWithContent {
        if (!active()) {
            if (captureState.captured) {
                captureState.reset(midLayer, heavyLayer)
                sourceLayer.setOffscreenCaching(false)
                if (!sourceLayer.isReleased) sourceLayer.renderEffect = null
            }
            drawContent()
            return@drawWithContent
        }
        val p = progress().coerceIn(0f, 1f)
        if (!useBlur) {
            drawContent()
            val scrimAlpha = (style.fallbackScrimMaxAlpha * p).coerceIn(0f, 1f)
            if (scrimAlpha > 0.001f) {
                drawRect(style.fallbackScrimColor, alpha = style.fallbackScrimColor.alpha * scrimAlpha)
            }
            return@drawWithContent
        }

        val minScale = style.minScale.coerceIn(0.5f, 1f)
        val scale = 1f - (1f - minScale) * p
        val edgeX = minOf(featherEdgeXPx, size.width * 0.12f)
        val edgeY = minOf(featherEdgeYPx, size.height * 0.10f)
        val infiniteBackdropScale = minScale < 0.999f
        val layerReady = !sourceLayer.isReleased && !midLayer.isReleased && !heavyLayer.isReleased &&
            size.width >= 4f && size.height >= 4f && heavyEffect != null
        val canBlur = p > 0.01f && layerReady
        val shouldCapture = layerReady && if (useOffscreen) {
            p > OffscreenBackdropMinProgress || freezeKey
        } else {
            p > 0.01f || freezeKey
        }

        if (!freezeKey && captureState.freezeKey) {
            captureState.freezeKey = false
        }
        if (shouldCapture) {
            val enteredFreeze = !captureState.freezeKey && freezeKey
            if (!useOffscreen) {
                val srcW = size.width.roundToInt().coerceAtLeast(1)
                val srcH = size.height.roundToInt().coerceAtLeast(1)
                if (!captureState.captured ||
                    captureState.sourceWidth != srcW ||
                    captureState.sourceHeight != srcH ||
                    captureState.maxBlurRadiusPx != maxBlurRadiusPx ||
                    enteredFreeze
                ) {
                    midLayer.setRectOutline(Offset.Zero, Size(srcW.toFloat(), srcH.toFloat()))
                    midLayer.clip = true
                    midLayer.setOffscreenCaching(false)
                    midLayer.renderEffect = null
                    midLayer.record(size = IntSize(srcW, srcH)) {
                        this@drawWithContent.drawContent()
                    }
                    val tiers = captureBlurredBackdropTiers(
                        sourceLayer = midLayer,
                        maxBlurRadiusPx = maxBlurRadiusPx,
                        sourceBitmap = frozenBitmapRef[0],
                    )
                    if (tiers != null) {
                        captureState.mpsTiers = tiers
                        captureState.mid.reset(midLayer)
                        captureState.heavy.reset(heavyLayer)
                    } else {
                        captureState.mpsTiers = null
                        if (midEffect != null) {
                            recordBlurTier(midLayer, captureState.mid, midDownscale, midEffect)
                        } else {
                            captureState.mid.reset(midLayer)
                        }
                        recordBlurTier(heavyLayer, captureState.heavy, heavyDownscale, heavyEffect)
                    }
                    captureState.sourceWidth = srcW
                    captureState.sourceHeight = srcH
                    captureState.maxBlurRadiusPx = maxBlurRadiusPx
                    captureState.captured = true
                    captureState.freezeKey = freezeKey
                }
            } else {
                val srcW = size.width.roundToInt().coerceAtLeast(1)
                val srcH = size.height.roundToInt().coerceAtLeast(1)
                if (!captureState.captured ||
                    captureState.sourceWidth != srcW ||
                    captureState.sourceHeight != srcH ||
                    captureState.maxBlurRadiusPx != maxBlurRadiusPx ||
                    enteredFreeze
                ) {
                    val onsetPivot = OffscreenBackdropOnsetPivot
                    val scaledW = (size.width * midDownscale).roundToInt().coerceAtLeast(1)
                    val scaledH = (size.height * midDownscale).roundToInt().coerceAtLeast(1)
                    val sx = scaledW / size.width
                    val sy = scaledH / size.height
                    captureState.mpsTiers = null
                    captureState.heavy.reset(heavyLayer)
                    sourceLayer.setRectOutline(Offset.Zero, Size(srcW.toFloat(), srcH.toFloat()))
                    sourceLayer.clip = true
                    sourceLayer.setOffscreenCaching(false)
                    sourceLayer.renderEffect = null
                    sourceLayer.record(size = IntSize(srcW, srcH)) {
                        this@drawWithContent.drawContent()
                    }
                    midLayer.setRectOutline(Offset.Zero, Size(scaledW.toFloat(), scaledH.toFloat()))
                    midLayer.clip = true
                    midLayer.setOffscreenCaching(true)
                    midLayer.renderEffect = obtainBlurEffect((maxBlurRadiusPx * onsetPivot * midDownscale).coerceAtLeast(1.2f))
                    midLayer.record(size = IntSize(scaledW, scaledH)) {
                        withTransform({ scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) }) {
                            drawLayer(sourceLayer)
                        }
                    }
                    captureState.mid.width = scaledW
                    captureState.mid.height = scaledH
                    captureState.sourceWidth = srcW
                    captureState.sourceHeight = srcH
                    captureState.maxBlurRadiusPx = maxBlurRadiusPx
                    captureState.captured = true
                    captureState.freezeKey = freezeKey
                }
            }
        }

        if (!hasWallpaper && infiniteBackdropScale && scale < 0.999f) {
            drawRect(surfaceColor)
        }

        withTransform({
            if (scale != 1f) scale(scaleX = scale, scaleY = scale, pivot = center)
        }) {
            if (useOffscreen) {
                when (
                    resolveOffscreenBackdropDrawMode(
                        captured = captureState.captured,
                        freezeKey = freezeKey,
                        progress = p,
                    )
                ) {
                    OffscreenBackdropDrawMode.LiveContentOnly -> {
                        this@drawWithContent.drawContent()
                    }
                    OffscreenBackdropDrawMode.CachedSourceOnly -> {
                        sourceLayer.alpha = 1f
                        drawLayer(sourceLayer)
                    }
                    OffscreenBackdropDrawMode.LiveContentWithBlur -> {
                        val effect = obtainBlurEffect((maxBlurRadiusPx * OffscreenBackdropOnsetPivot * midDownscale).coerceAtLeast(1.2f))
                        if (midLayer.renderEffect != effect) midLayer.renderEffect = effect
                        this@drawWithContent.drawContent()
                        drawBlurTier(midLayer, captureState.mid, (p / OffscreenBackdropOnsetPivot).coerceIn(0f, 1f))
                    }
                    OffscreenBackdropDrawMode.CachedSourceWithBlur -> {
                        val effect = obtainBlurEffect((maxBlurRadiusPx * OffscreenBackdropOnsetPivot * midDownscale).coerceAtLeast(1.2f))
                        if (midLayer.renderEffect != effect) midLayer.renderEffect = effect
                        sourceLayer.alpha = 1f
                        drawLayer(sourceLayer)
                        drawBlurTier(midLayer, captureState.mid, (p / OffscreenBackdropOnsetPivot).coerceIn(0f, 1f))
                    }
                    OffscreenBackdropDrawMode.BlurOnly -> {
                        val effect = obtainBlurEffect((maxBlurRadiusPx * p * midDownscale).coerceAtLeast(1.2f))
                        if (midLayer.renderEffect != effect) midLayer.renderEffect = effect
                        drawBlurTier(midLayer, captureState.mid, 1f)
                    }
                }
            } else {
                drawBackdropLayers(p, canBlur, captureState, midLayer, heavyLayer) {
                    this@drawWithContent.drawContent()
                }
            }
            if (!hasWallpaper && infiniteBackdropScale && scale < 0.999f) {
                captureState.drawEdgeFeathers(
                    scope = this,
                    drawSize = size,
                    surface = surfaceColor,
                    edgeX = edgeX,
                    edgeY = edgeY,
                    alpha = (p / 0.12f).coerceIn(0f, 1f),
                )
            }
        }

        val scrimAlpha = (style.blurScrimMaxAlpha * p).coerceIn(0f, 1f)
        if (scrimAlpha > 0.001f) {
            drawRect(style.blurScrimColor, alpha = style.blurScrimColor.alpha * scrimAlpha)
        }
    }
}

@Composable
private fun rememberLinkHandler(
    nav: NavState,
    scope: kotlinx.coroutines.CoroutineScope,
    context: com.cobo.app.platform.PlatformContext,
): (String) -> Unit = remember(nav, scope, context) {
    { raw: String ->
        val current = nav.stack.lastOrNull()?.route
        val readOnly = (current is Route.Detail && current.readOnly) || App.repo.guest
        fun openWebPage(target: String) {
            if (!App.settings.inAppBrowser && isExternalWebLink(target)) {
                openExternalUrl(context, target)
            } else {
                val title = if (target.contains("service.account.weibo.com/reportspam", ignoreCase = true)) {
                    "举报"
                } else {
                    "网页"
                }
                nav.push(Route.Web(target, title))
            }
        }
        fun openImageViewer(imageUrl: String) {
            val normalized = normalizeWeiboMediaUrl(imageUrl)
            nav.push(Route.Images(listOf(Pic(thumb = normalized, large = normalized)), 0))
        }
        fun dispatchResolved(url: String, allowShortLink: Boolean) {
            val voteId = weiboVoteId(url)
            val statusId = weiboStatusId(url)
            val uid = weiboUserId(url)
            val mention = weiboMentionName(url)
            val topicId = superTopicId(url)
            val topicQuery = weiboTopicQuery(url)
            when {
                topicId != null -> {
                    val resolvedTopicUrl = resolveWeiboLink(url) ?: "https://m.weibo.cn/p/index?containerid=$topicId"
                    nav.push(Route.SuperTopic(topicId, resolvedTopicUrl))
                    AnywhereEngine.onButtonClick(
                        AnywhereButtonTarget.EnterSuperTopic,
                        AnywhereContext(superTopicId = topicId, superTopicUrl = resolvedTopicUrl, url = url),
                    )
                }
                topicQuery != null -> nav.push(Route.TopicFeed(topicQuery))
                voteId != null -> nav.push(
                    if (readOnly) {
                        Route.Web("https://vote.weibo.com/h5/index/index?vote_id=$voteId", "投票")
                    } else Route.Vote(voteId),
                )
                isImageLink(url) -> openImageViewer(url)
                isWeiboPhotoPageLink(url) -> scope.launch {
                    val resolvedTarget = resolveWeiboLink(url) ?: url
                    val pics = App.repo.resolveWeiboPhotoPics(resolvedTarget)
                    if (pics.isNotEmpty()) {
                        nav.push(Route.Images(pics, 0))
                    } else {
                        openWebPage(resolvedTarget)
                    }
                }
                isWeiboLiveLink(url) -> nav.push(Route.Video(resolveWeiboLink(url) ?: url, "直播", isLive = true))
                isVideoLink(url) -> nav.push(Route.Video(resolveWeiboLink(url) ?: url, "视频"))
                extractWeiboGroupId(url) != null -> {
                    val gid = extractWeiboGroupId(url).orEmpty()
                    if (readOnly) {
                        App.toast("登录后可查看或加入微博群")
                    } else {
                        App.requestFanGroupJoin(gid)
                    }
                }
                isWeiboWboxLink(url) ->
                    openWeiboWboxInOfficialApp(url)
                url.contains("containerid=231601_", ignoreCase = true) ->
                    App.toast("该微博卡片详情暂不支持在第三方客户端打开，可直接查看上方卡片图")
                statusId != null -> if (current is Route.Detail && run {
                    val remembered = StatusMemory.find(current.id)
                    current.id == statusId ||
                        (current.mid.isNotBlank() && current.mid == statusId) ||
                        (remembered != null && (remembered.id == statusId || remembered.mid == statusId))
                }) {
                    App.requestDetailRefresh(current.id)
                } else {
                    nav.push(Route.Detail(statusId, "", readOnly))
                }
                uid != null -> {
                    nav.push(Route.Profile(uid))
                }
                // @ 只有昵称，得先换成 uid；换不到才退回内置 WebView。
                mention != null -> scope.launch {
                    val target = runCatching { App.repo.uidForName(mention) }.getOrNull()
                    if (target != null) {
                        nav.push(Route.Profile(target))
                    } else {
                        resolveWeiboLink(raw)?.let { nav.push(Route.Web(it, mention)) }
                    }
                }
                allowShortLink && isWeiboShortLink(url) -> scope.launch {
                    val rawResolved = App.repo.resolveShortUrl(url)
                    val resolved = unwrapWeiboLink(rawResolved)
                    dispatchResolved(resolved, allowShortLink = false)
                }
                else -> resolveWeiboLink(url)?.let(::openWebPage)
            }
        }
        // 「评论配图」是 weibo.cn/sinaurl?u=<图片直链>，流体云深链会包一层 sinaweibo://browser?url=<真实地址>，
        // 或 m.weibo.cn/feature/openapp?scheme=...，先统一拆出真实地址再决定去哪。
        when {
            raw.startsWith("cobo://special", ignoreCase = true) -> {
                nav.reset(Route.Main)
                nav.setTab(0)
                App.requestSpecialFeed()
            }
            raw.startsWith("cobo://messages", ignoreCase = true) -> {
                nav.reset(Route.Main)
                if (BottomBarItem.Messages in App.settings.bottomBarOrder) {
                    nav.setTab(1)
                    if (!App.settings.messagesAggregatePage && App.settings.messagesShowNotifications) {
                        App.requestMessagesNotificationTab(NotificationTab.DirectMessage)
                    }
                } else {
                    nav.push(Route.Messages(NotificationTab.DirectMessage))
                }
            }
            raw.startsWith("cobo://notifications", ignoreCase = true) -> {
                val tabName = parseUrlQueryParam(raw, "tab")
                val targetTab = NotificationTab.entries.firstOrNull {
                    it.name.equals(tabName, ignoreCase = true)
                } ?: NotificationTab.AtWeibo
                val messagesInBar = BottomBarItem.Messages in App.settings.bottomBarOrder
                if (App.settings.messagesAggregatePage && targetTab == NotificationTab.DirectMessage) {
                    nav.reset(Route.Main)
                    if (messagesInBar) nav.setTab(1) else nav.push(Route.Messages(targetTab))
                } else if (!App.settings.messagesAggregatePage && App.settings.messagesShowNotifications) {
                    nav.reset(Route.Main)
                    if (messagesInBar) {
                        nav.setTab(1)
                        App.requestMessagesNotificationTab(targetTab)
                    } else {
                        nav.push(Route.Messages(targetTab))
                    }
                } else if (targetTab == NotificationTab.DirectMessage) {
                    nav.reset(Route.Main)
                    if (messagesInBar) {
                        nav.setTab(1)
                    } else {
                        nav.push(Route.Messages(NotificationTab.DirectMessage))
                    }
                } else {
                    if (current is Route.Notifications) {
                        nav.popImmediate()
                    }
                    nav.push(Route.Notifications(targetTab))
                }
            }
            else -> dispatchResolved(unwrapWeiboLink(raw), allowShortLink = true)
        }
    }
}

@Composable
internal expect fun rememberScreenCornerRadii(): ScreenCornerRadiiDp
