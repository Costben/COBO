package com.cobo.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.cobo.app.App
import com.cobo.app.data.DetailInitialSection
import com.cobo.app.data.LandscapeLayoutMode
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.Pic
import com.cobo.app.data.RelationKind
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.logDebug
import com.cobo.app.screen.SettingsGroup
import com.cobo.app.screen.SettingsSubPage
import io.github.suqi8.coui.kmp.basic.AppBarBlurOverlayDefaults
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.utils.PredictiveBackMotionDefaults
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.math.roundToInt

val ExpandEasing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)
val ExpandInEasing = CubicBezierEasing(0.32f, 0.08f, 0.18f, 1f)
const val ExpandEnterMillis = 420
const val ExpandExitMillis = 320
internal const val ExpandReturnFadeStart = 0.28f
const val RouteSlideMillis = 320
const val PaneSwapFadeMillis = 180
const val RouteParallaxDivisor = 4f

internal val ExpandReturnSpringSpec: SpringSpec<Float> = spring(
    dampingRatio = 0.78f,
    stiffness = 160f,
    visibilityThreshold = 0.001f,
)

internal val ExpandCancelSpringSpec: SpringSpec<Float> = spring(
    dampingRatio = 0.88f,
    stiffness = 280f,
    visibilityThreshold = 0.001f,
)

/**
 * The viewer's own growth out of a thumbnail and back into it. Both ways run at the same rate:
 * a shorter way back read as the picture snapping shut instead of folding away.
 */
const val ImageZoomMillis = 440

/**
 * How far the route being shown is into its own entrance, for a page that draws that entrance
 * itself instead of being moved by the host. 0 is "not there yet", 1 is settled. Meant for layer
 * and draw blocks, so a running transition never recomposes the page.
 */
@Stable
class RouteTransition(
    val progress: () -> Float,
    val exiting: () -> Boolean,
    val offset: () -> Offset = { Offset.Zero },
    val onHasReturnTarget: (Boolean) -> Unit = {},
    val onRegisterPreferredBounds: (((() -> Rect?)?) -> Unit) = {},
    val onAlignOrigin: () -> Unit = {},
    val onSetBelowFrozen: (Boolean) -> Unit = {},
)

val LocalRouteTransition = staticCompositionLocalOf<RouteTransition?> { null }

/**
 * The bounds of the card a detail page grows from. Captured by [expandOrigin] on the
 * feed card and handed to [NavState.push] so the detail page can animate from the card
 * rect instead of sliding in from the right.
 */
@Stable
class ExpandOrigin(
    val layer: GraphicsLayer,
    val cornerRadius: Dp = CardDefaults.GroupCornerRadius,
    val cornerWeight: Float = CardDefaults.GroupWeight,
    val squircle: Boolean = true,
) {
    var bounds by mutableStateOf<Rect?>(null)

    /**
     * 仅在进入/退出卡片展开转场时按需录制 [layer] 快照，列表常规滚动期间直接绘制，
     * 避免每张微博卡片和引用卡片每帧都分配并录制离屏 GraphicsLayer 造成滑动掉帧。
     */
    var recording by mutableStateOf(false)

    /**
     * Bumped to force the card to redraw and re-record [layer]. The snapshot is taken at the
     * moment the card is tapped, so a page leaving later refreshes it to hand back the card as
     * it looks then instead of as it looked under the finger.
     */
    var refreshKey by mutableIntStateOf(0)

    /**
     * Set once the snapshot has been re-recorded after the page settled. Returning then only has to
     * replay that texture instead of re-recording the whole card on the frame the pop starts, which
     * used to cost tens of milliseconds right before the shrink animation could begin.
     */
    var preRecorded by mutableStateOf(false)

    /** iOS 端 Metal 单次光栅化后的原卡片静态快照，避免每帧重放 SkPicture。 */
    var rasterBitmap: ImageBitmap? = null

    /**
     * The list the card lives in. A card that is half scrolled under the floating bar hands the
     * page a rect that reaches under that bar, and the frame the detail page grows from — and
     * shrinks back into — is drawn above the bar. Rather than layering the frame differently, the
     * list is scrolled just far enough to bring the card out from under the bar, so the return
     * lands on a card the bar cannot cover.
     */
    var listState: LazyListState? = null

    /** The staggered grid the card lives in when landscape waterfall mode is active. */
    var staggeredGridState: LazyStaggeredGridState? = null

    /** The bar floating over [listState]; its bottom edge is the line the card has to clear. */
    var topBar: TopBarBounds? = null

    /** The floating bottom bar over [listState]; its top edge is the lower line the card clears. */
    var bottomBar: BottomBarBounds? = null

    /** The card's key in [listState], used to check the card is still on screen before moving it. */
    var rowKey: Any? = null

    /**
     * Distinct identity for hiding the active origin during expand/return transitions.
     * Kept separate from [rowKey] because a retweet card and its nested quoted block share the
     * same LazyColumn [rowKey] but must never hide each other.
     */
    var originKey: Any? = null

    /** How far past the top bar's own edge its material keeps drawing, in pixels. */
    var clearancePx: Float = 0f

    /** Extra gap kept above [bottomBar]'s top edge, in pixels. */
    var bottomClearancePx: Float = 0f

    /**
     * 可选的快照合成垫底色：嵌套卡片（如转发块）本身使用半透明背景，
     * 合成快照时需垫在外层卡片实际颜色上，避免退回页面底色后看起来像原创卡片。
     */
    var snapshotBackdrop: Color = Color.Unspecified
}

@Composable
fun rememberExpandOrigin(
    cornerRadius: Dp = CardDefaults.GroupCornerRadius,
    cornerWeight: Float = CardDefaults.GroupWeight,
    squircle: Boolean = true,
): ExpandOrigin {
    val layer = rememberGraphicsLayer()
    val density = LocalDensity.current
    val clearance = with(density) { AppBarBlurOverlayDefaults.ExtraHeight.toPx() }
    val bottomClearance = with(density) { 8.dp.toPx() }
    return remember(layer, cornerRadius, cornerWeight, squircle, clearance, bottomClearance) {
        ExpandOrigin(layer, cornerRadius, cornerWeight, squircle).apply {
            clearancePx = clearance
            bottomClearancePx = bottomClearance
        }
    }
}

@Stable
internal class ExpandOriginVisibility(
    private val stack: List<NavEntry>,
    private val isPaneEntry: (NavEntry) -> Boolean = { false },
) {
    fun isHidden(origin: ExpandOrigin, currentEntry: NavEntry?): Boolean {
        val startIndex = if (currentEntry != null) {
            val idx = stack.indexOfFirst { it === currentEntry }
            if (idx >= 0) idx + 1 else 1
        } else {
            1
        }
        for (i in stack.lastIndex downTo startIndex) {
            val entry = stack[i]
            // A page in the right pane sits beside the list, not over it: the card it was opened
            // from stays visible, so its snapshot must keep drawing.
            if (isPaneEntry(entry)) continue
            if (!entry.expand) continue
            if (!entry.originHidden) continue
            if (matches(entry.origin, origin)) return true
        }
        return false
    }

    private fun matches(active: ExpandOrigin?, candidate: ExpandOrigin): Boolean {
        if (active == null) return false
        if (active === candidate) return true
        val key = active.originKey
        return key != null && key == candidate.originKey
    }
}

internal val LocalExpandOriginVisibility = staticCompositionLocalOf<ExpandOriginVisibility?> { null }
internal val LocalCurrentNavEntry = staticCompositionLocalOf<NavEntry?> { null }

@Composable
internal fun rememberIsTopRoute(nav: NavState): Boolean {
    val current = LocalCurrentNavEntry.current ?: return false
    return nav.stack.lastOrNull { !it.exiting } === current
}

@Composable
fun Modifier.expandOrigin(origin: ExpandOrigin): Modifier {
    val visibility = LocalExpandOriginVisibility.current
    val currentEntry = LocalCurrentNavEntry.current
    val recordedState = remember(origin) {
        object {
            var key = -1
            var size = IntSize.Zero
        }
    }
    // The full rect, not the part left visible by the list viewport: a card scrolled half off
    // the screen would otherwise hand the page a shorter frame than the card it grows from.
    return onGloballyPositioned {
        origin.bounds = Rect(
            it.positionInRoot(),
            Size(it.size.width.toFloat(), it.size.height.toFloat()),
        )
    }
        .drawWithContent {
            val hidden = visibility?.isHidden(origin, currentEntry) == true
            if (origin.recording || hidden) {
                val currentSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
                origin.layer.setOffscreenCaching(platformUsesNativeOffscreenLayerCache)
                if (recordedState.key != origin.refreshKey || recordedState.size != currentSize) {
                    if (PerfBenchHooks.enabled) {
                        val startedAt = currentTimeMillis()
                        origin.layer.record(size = currentSize) { this@drawWithContent.drawContent() }
                        origin.rasterBitmap = if (platformUsesNativeOffscreenLayerCache) {
                            null
                        } else {
                            rasterizeLayerToImageBitmap(origin.layer, scale = 1f)
                        }
                        val costMs = (currentTimeMillis() - startedAt).toDouble()
                        logDebug(
                            "PerfDiag",
                            "card_record cost=${(costMs * 10).roundToInt() / 10.0}ms " +
                                "size=${currentSize.width}x${currentSize.height} hidden=$hidden",
                        )
                    } else {
                        origin.layer.record(size = currentSize) { this@drawWithContent.drawContent() }
                        origin.rasterBitmap = if (platformUsesNativeOffscreenLayerCache) {
                            null
                        } else {
                            rasterizeLayerToImageBitmap(origin.layer, scale = 1f)
                        }
                    }
                    recordedState.key = origin.refreshKey
                    recordedState.size = currentSize
                }
                if (!hidden) {
                    val bmp = origin.rasterBitmap
                    if (bmp != null && currentSize.width > 0 && currentSize.height > 0) {
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset.Zero,
                            dstSize = currentSize,
                        )
                    } else {
                        origin.layer.alpha = 1f
                        drawLayer(origin.layer)
                    }
                }
            } else {
                origin.layer.setOffscreenCaching(false)
                origin.layer.alpha = 1f
                origin.rasterBitmap = null
                recordedState.key = -1
                drawContent()
            }
        }
}

sealed interface Route {
    data object Main : Route
    /** [relogin] 是要重新登录的那个已保存账号的名字，用来提示该登哪个号。 */
    data class Login(val addAccount: Boolean = false, val fresh: Boolean = false, val relogin: String? = null) : Route
    /** 手机号 + 短信验证码登录（Share 方案）：拿到 gsid 后可长期自动换取新 Cookie。 */
    data class SmsLogin(val addAccount: Boolean = false, val relogin: String? = null) : Route
    data class Detail(
        val id: String,
        val mid: String,
        val readOnly: Boolean = false,
        val initialSection: DetailInitialSection = DetailInitialSection.Body,
        val fromHistory: Boolean = false,
        val targetCommentId: String = "",
        val targetRootCommentId: String = "",
    ) : Route
    data class EditHistory(val mid: String) : Route
    data class Profile(val uid: String?) : Route
    data class Relations(val uid: String, val kind: RelationKind) : Route
    data class Publish(
        val draft: String = "",
        val initialMediaUris: List<String> = emptyList(),
        val superTopicId: String = "",
        val superTopicTitle: String = "",
    ) : Route
    data class EditStatus(val id: String, val mid: String = "") : Route
    data class Chat(
        val uid: String = "",
        val name: String,
        val gid: String = "",
        val unread: Int = 0,
        val memberCount: Int = 0,
        val bulletin: String = "",
    ) : Route
    data class GroupInfo(
        val gid: String,
        val name: String = "",
        val bulletin: String = "",
        val memberCount: Int = 0,
    ) : Route
    data class GroupMembers(
        val gid: String,
        val name: String = "",
        val initialFilter: String = "all",
    ) : Route
    data class GroupHistorySearch(
        val gid: String,
        val name: String = "",
        val initialTab: Int = 0,
        val initialMemberUid: String = "",
    ) : Route
    data class Messages(val initialTab: NotificationTab = NotificationTab.AtWeibo) : Route
    data class Notifications(val initialTab: NotificationTab = NotificationTab.AtWeibo) : Route
    data class Web(val url: String, val title: String) : Route
    data class Container(val cid: String, val title: String) : Route
    data class SuperTopic(val containerId: String, val fallbackUrl: String) : Route
    data class TopicFeed(val topic: String) : Route
    data object Drafts : Route
    data object History : Route
    data object ReadLater : Route
    data object Accounts : Route
    data object Favorites : Route
    data object MyLikes : Route
    data object Settings : Route
    data object SettingsSearch : Route
    data class SettingsDetail(val group: SettingsGroup) : Route
    data class SettingsSubDetail(val page: SettingsSubPage) : Route
    data object PredictiveBackSettings : Route
    data object WallpaperSettings : Route
    data object MediaTopBarSettings : Route
    data object BottomBarOrderSettings : Route
    data object CenterMenuSettings : Route
    data object StatusMoreMenuSettings : Route
    data object ProfileMoreMenuSettings : Route
    data object AnywhereSettings : Route
    data object AnywhereRuleEditor : Route
    data object AnywherePageSelect : Route
    data object AnywhereActionSelect : Route
    data object AnywhereSuperTopicSelect : Route
    data object ContentFilterSettings : Route
    data object McpSettings : Route
    data object About : Route
    data object Changelog : Route
    data object Nearby : Route
    data class Topic(val name: String = "") : Route
    data class Images(
        val pics: List<Pic>,
        val index: Int,
        val editableAvatar: Boolean = false,
    ) : Route
    data class Video(
        val url: String,
        val title: String,
        val isLive: Boolean = false,
        val fid: String = "",
        val statusId: String = "",
        /** 封面图地址，用于系统媒体通知与「正在播放」大图。 */
        val cover: String = "",
    ) : Route
    data class Vote(val voteId: String) : Route
    /** 临时对比页，验完删。 */
    data object TabLab : Route
}

/**
 * 双栏模式下仍需全屏覆盖展示的路由（看图大图浏览、全屏视频/直播、登录与发布编辑页）。
 * 其余所有二级页面在双栏模式下均寄宿在右侧分栏中。
 */
internal fun Route.isFullscreenOnlyRoute(): Boolean = when (this) {
    Route.Main,
    is Route.Login,
    is Route.SmsLogin,
    is Route.Publish,
    is Route.EditStatus,
    is Route.Images,
    is Route.Video,
    Route.TabLab,
    -> true
    else -> false
}

class NavEntry(
    val route: Route,
    val origin: ExpandOrigin? = null,
    initialProgress: Float = 1f,
    initialFade: Float = 1f,
) {
    val id = nextId++
    val progress = Animatable(initialProgress)
    val fade = Animatable(initialFade)
    val offset = Animatable(Offset.Zero, Offset.VectorConverter)
    var exiting by mutableStateOf(false)

    /** True while a back gesture is pulling this entry away, before it is actually popped. */
    var previewing by mutableStateOf(false)

    /** Bumped on each predictive-back attempt so an interrupted cancel ease-back won't clear a newer gesture. */
    var previewGeneration = 0

    /** Whether an image viewer entry has a thumbnail origin to return into when flinging back. */
    var hasReturnTarget = true

    /** True while predictive back is running with follow-finger trajectory enabled. */
    var followFlingActive by mutableStateOf(false)

    /** True while push/pop progress animation is actively running (after initial compose / bar alignment). */
    var animating by mutableStateOf(false)

    /** True once the page beneath this route is safe to freeze as a single static GPU snapshot. */
    var belowFrozen by mutableStateOf(false)

    /** True once touching the underlying route during exit animation has released belowFrozen. */
    var belowFreezeReleasedByTouch by mutableStateOf(false)

    internal val originHidden by derivedStateOf {
        progress.value > 0.0005f || exiting || previewing
    }

    internal val transitionBusy by derivedStateOf {
        animating || exiting || previewing || (expand && progress.value < 0.999f)
    }

    // C33: 只有实际接到纵向滚动的列表才能接手正在退场的画面。
    internal var scrollReturnTarget by mutableStateOf<ScrollReturnTarget?>(null)

    // C34: 先按原逻辑避让。开始从详情淡回卡片时，只接管仍与底栏相交的落点。
    internal val landingBottomBar by derivedStateOf {
        if ((!exiting && !previewing) || route !is Route.Detail || scrollReturnTarget != null) {
            return@derivedStateOf null
        }
        val bounds = origin?.bounds ?: return@derivedStateOf null
        origin.bottomBar?.takeIf {
            it.acceptsReturningCard(bounds, progress.value) && origin.isRowVisible() != false
        }
    }

    /** Active push/pop/swap transition job so a newer navigation cleanly cancels any previous one. */
    internal var transitionJob: Job? = null

    /** Optional unclipped root rect provider for the active image inside an oversized card. */
    internal var preferredBoundsProvider: (() -> Rect?)? = null

    val expand: Boolean get() = route is Route.Detail && origin?.bounds != null

    /**
     * The viewer grows out of the thumbnail that was tapped rather than sliding in from the right.
     * It draws that growth itself, so it needs the entry's own progress (see [LocalRouteTransition])
     * and the host must leave the page where it is.
     */
    val growsFromImage: Boolean get() = route is Route.Images

    /** 含有原生 UIKitView（AVPlayer / WKWebView）的页面不走离屏快照，避免黑屏或截断原生图层。 */
    val hasNativeInteropView: Boolean
        get() = route is Route.Video || route is Route.Web || route is Route.Login || route is Route.SmsLogin

    suspend fun returnFlingOffset(initialVelocity: Offset = Offset.Zero) {
        offset.animateTo(
            targetValue = Offset.Zero,
            animationSpec = PredictiveBackMotionDefaults.flingReturnSpringSpec(),
            initialVelocity = initialVelocity,
        )
    }

    private companion object {
        var nextId = 0
    }
}

private class NavCore(
    initialRoute: Route?,
    initialTab: Int?,
) {
    val stack = mutableStateListOf<NavEntry>(
        NavEntry(
            initialRoute ?: when {
                App.startRoute == "tablab" -> Route.TabLab
                App.startRoute == "main" -> Route.Main
                App.repo.hasSession() || App.settings.localMode -> Route.Main
                else -> Route.SmsLogin()
            }
        )
    )

    var host: CoroutineScope? = null

    var mainTab by mutableIntStateOf(initialTab ?: App.settings.mainTab)

    var navigationVersion by mutableIntStateOf(0)

    var wide by mutableStateOf(false)
}

@Stable
class NavState private constructor(
    private val core: NavCore,
    private val fromMainPane: Boolean,
) {
    constructor(
        initialRoute: Route? = null,
        initialTab: Int? = null,
    ) : this(NavCore(initialRoute, initialTab), fromMainPane = false)

    val stack get() = core.stack

    var mainTab: Int
        get() = core.mainTab
        private set(value) { core.mainTab = value }

    /** Bumped on every stack change, including a pane page being swapped for another. */
    var navigationVersion: Int
        get() = core.navigationVersion
        private set(value) { core.navigationVersion = value }

    /**
     * True while the window is wide enough to read a page beside the list. The host sets this from
     * the window configuration, so [push] knows whether a page takes the right pane instead of
     * covering the whole window.
     */
    var wide: Boolean
        get() = core.wide
        set(value) { core.wide = value }

    /**
     * 双栏布局下首个需全屏展示的路由索引（如大图浏览、全屏视频、登录与发帖页）；
     * 不存在全屏覆盖层时等于 `stack.size`。
     */
    internal fun firstFullscreenIndexFor(dualPane: Boolean): Int {
        if (!dualPane || stack.isEmpty() || stack[0].route !is Route.Main) return 0
        for (i in 1 until stack.size) {
            if (stack[i].route.isFullscreenOnlyRoute()) return i
        }
        return stack.size
    }

    val firstFullscreenIndex: Int
        get() = firstFullscreenIndexFor(wide)

    /** 双栏模式下当前寄宿在右侧分栏中的路由列表（不含左侧主壳与上层全屏浮层）。 */
    val paneEntries: List<NavEntry>
        get() {
            val cutoff = firstFullscreenIndex
            return if (cutoff <= 1) emptyList() else stack.subList(1, cutoff).toList()
        }

    /**
     * 右侧分栏当前最顶层的页面（包含正在淡入换页或滑出退场中的页面）；
     * 若未处于双栏模式或右侧为空栏，返回 null。
     */
    val paneEntry: NavEntry?
        get() = paneEntries.lastOrNull()

    fun isPaneEntry(entry: NavEntry): Boolean {
        val cutoff = firstFullscreenIndex
        if (cutoff <= 1) return false
        for (i in 1 until cutoff) {
            if (stack[i] === entry) return true
        }
        return false
    }

    /** 返回共享同一导航核心但标记为「来自左侧主栏」的宿主，用于左侧点击时整体替换右侧分栏。 */
    internal fun mainPaneHost(): NavState =
        if (fromMainPane) this else NavState(core, fromMainPane = true)

    override fun equals(other: Any?): Boolean =
        other is NavState && other.core === core && other.fromMainPane == fromMainPane

    override fun hashCode(): Int = core.hashCode() * 31 + fromMainPane.hashCode()

    val current: Route get() = stack.last().route

    fun attach(scope: CoroutineScope) {
        core.host = scope
    }

    /** C7: 退场途中用户一旦触碰下方目标页，立即解除底层静态快照冻结，恢复即时滑动与点击响应。 */
    fun releaseFrozenBelowOnTouch() {
        var dirty = false
        for (item in stack) {
            if (item.exiting && !item.belowFreezeReleasedByTouch) {
                item.belowFreezeReleasedByTouch = true
                dirty = true
            }
            if (item.belowFrozen) {
                item.belowFrozen = false
                dirty = true
            }
        }
        if (dirty) {
            PerfDiag.logNav("release_frozen_below_on_touch", this)
        }
    }

    /**
     * 当双栏页签切换到单栏页签（如瀑布流模式下从「我」「消息」切回「微博」）时，
     * 必须在 [mainTab] 变更触发 `wide` 归零之前立即移除右侧分栏路由，
     * 否则原分栏页面会滞留在栈中并在单栏模式下被全屏最大化展示。
     */
    internal fun clearPaneOnTabSwitch(
        targetTab: Int,
        mode: LandscapeLayoutMode,
        waterfallSinglePaneOtherTabs: Boolean,
    ) {
        if (targetTab == mainTab || !wide) return
        val targetDualPane = resolveDualPane(
            isWide = true,
            mode = mode,
            mainTab = targetTab,
            waterfallSinglePaneOtherTabs = waterfallSinglePaneOtherTabs,
        )
        if (!targetDualPane) {
            val entries = paneEntries
            if (entries.isNotEmpty()) {
                entries.forEach {
                    it.transitionJob?.cancel()
                    it.origin?.recording = false
                }
                stack.removeAll(entries)
                navigationVersion++
                PerfDiag.logNav("clear_pane_on_tab_switch", this, "targetTab=$targetTab")
            }
        }
    }

    fun setTab(index: Int) {
        clearPaneOnTabSwitch(
            targetTab = index,
            mode = App.settings.landscapeLayoutMode,
            waterfallSinglePaneOtherTabs = App.settings.waterfallSinglePaneOtherTabs,
        )
        mainTab = index
        App.settings.applyMainTab(index)
    }

    /**
     * 导航栈去重压入：若栈中已存在逻辑等价的页面（由 [sameRoute] 判定），则仅保留那一个实例：
     * - 已在栈顶时跳过本次压入；
     * - 在栈中更深层时清理中间页并退回到该已有实例。
     * 返回 true 表示新压入页面，false 表示复用了栈中已有页面。
     */
    fun pushUnique(
        route: Route,
        origin: ExpandOrigin? = null,
        sameRoute: (Route, Route) -> Boolean,
    ): Boolean {
        val active = stack.filter { !it.exiting }
        val existingIdx = active.indexOfLast { sameRoute(it.route, route) }
        if (existingIdx >= 0) {
            if (existingIdx == active.lastIndex) {
                PerfDiag.logNav("push_unique_skip_top", this, "route=$route")
                return false
            }
            val middle = active.subList(existingIdx + 1, active.lastIndex)
            if (middle.isNotEmpty()) {
                middle.forEach { it.transitionJob?.cancel() }
                stack.removeAll(middle)
                navigationVersion++
            }
            pop()
            PerfDiag.logNav("push_unique_reuse", this, "route=$route")
            return false
        }
        push(route, origin)
        return true
    }

    fun push(route: Route, origin: ExpandOrigin? = null) {
        navigationVersion++
        val inSplitBase = wide &&
            stack.firstOrNull()?.route is Route.Main &&
            firstFullscreenIndex == stack.size &&
            !route.isFullscreenOnlyRoute()

        val existingPane = if (inSplitBase) paneEntries else emptyList()
        val activePane = existingPane.lastOrNull { !it.exiting }

        if (inSplitBase && fromMainPane && activePane != null) {
            if (existingPane.size == 1 && activePane.route == route) {
                PerfDiag.logNav("push_skip_same", this, "route=$route")
                return
            }
            // 从左侧主栏点选新页面：清理更深层右侧页面，保留当前活跃右侧页在底层，新页面同栏淡入覆盖后移除旧页。
            val scope = core.host
            if (scope == null) {
                existingPane.forEach { it.transitionJob?.cancel() }
                stack.removeAll(existingPane)
                stack.add(NavEntry(route, initialProgress = 1f, initialFade = 1f))
                PerfDiag.logNav("push_swap_sync", this)
                return
            }
            existingPane.filter { it !== activePane }.forEach {
                it.transitionJob?.cancel()
                stack.remove(it)
            }
            val startProgress = activePane.progress.value.coerceIn(0f, 1f)
            activePane.transitionJob?.cancel()
            activePane.exiting = true
            val entry = NavEntry(
                route = route,
                origin = null,
                initialProgress = startProgress,
                initialFade = 0f,
            )
            stack.add(entry)
            PerfDiag.logNav("push_swap_start", this)
            entry.transitionJob = scope.launch {
                repeat(2) { withFrameNanos { } }
                val speed = App.settings.animationSpeed
                val fadeMillis = speed.scaleDuration(PaneSwapFadeMillis)
                val slideMillis = speed.scaleDuration(RouteSlideMillis)
                entry.animating = true
                try {
                    coroutineScope {
                        launch {
                            entry.fade.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(fadeMillis, easing = ExpandInEasing),
                            )
                        }
                        if (startProgress < 0.999f) {
                            launch {
                                entry.progress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(slideMillis, easing = ExpandEasing),
                                )
                            }
                        }
                    }
                } finally {
                    entry.animating = false
                    stack.remove(activePane)
                    PerfDiag.logNav("push_swap_done", this@NavState, "removed=#${activePane.id}")
                }
            }
            return
        }

        // 若前一条右侧分栏页正在退场滑出途中用户又从左侧点了新项，直接接管当前分栏进度继续滑入。
        val resumingExitingPane = inSplitBase &&
            fromMainPane &&
            existingPane.isNotEmpty() &&
            existingPane.all { it.exiting }
        val resumedProgress = if (resumingExitingPane) {
            val prev = existingPane.last()
            val p = prev.progress.value.coerceIn(0f, 1f)
            existingPane.forEach { it.transitionJob?.cancel() }
            stack.removeAll(existingPane)
            p
        } else {
            0f
        }
        val opensInPane = inSplitBase
        if (!opensInPane) {
            // 若旧全屏退场动画尚未播完用户就点开了新页面，立即中断并清理旧退场页，避免压在新页面下层或错乱栈序。
            val staleExiting = stack.filter { it.exiting }
            if (staleExiting.isNotEmpty()) {
                staleExiting.forEach { stale ->
                    stale.transitionJob?.cancel()
                    stale.animating = false
                    stale.belowFrozen = false
                    stale.origin?.recording = false
                }
                stack.removeAll(staleExiting)
            }
        } else if (!resumingExitingPane) {
            val stalePaneExiting = paneEntries.filter { it.exiting }
            if (stalePaneExiting.isNotEmpty()) {
                stalePaneExiting.forEach { stale ->
                    stale.transitionJob?.cancel()
                    stale.animating = false
                    stale.belowFrozen = false
                    stale.origin?.recording = false
                }
                stack.removeAll(stalePaneExiting)
            }
        }
        val effectiveOrigin = if (opensInPane) null else origin
        val scope = core.host
        val entry = NavEntry(
            route,
            effectiveOrigin,
            initialProgress = if (opensInPane && scope == null) 1f else resumedProgress,
            initialFade = if (opensInPane && scope == null) 1f else 0f,
        )
        stack.add(entry)
        PerfDiag.logNav("push", this, "inPane=$opensInPane fromMain=$fromMainPane")
        if (entry.expand) {
            entry.origin?.let {
                it.recording = true
                it.preRecorded = false
                it.refreshKey++
            }
        }
        if (scope == null) return
        entry.transitionJob = scope.launch {
            // 等待首帧组合、卡片快照录制与布局落盘后再起跑，避免进场首帧被目标页初始化吃掉。
            repeat(2) { withFrameNanos { } }
            val expand = entry.expand
            if (!expand) entry.fade.snapTo(1f)
            if (expand) {
                // 先推进微小进度让原列表卡片隐藏与 ExpandLayer 显示无缝衔接，再冻结双侧图层起跑，消除起手空洞闪烁。
                entry.progress.snapTo(0.002f)
            }
            val speed = App.settings.animationSpeed
            val millis = speed.scaleDuration(
                when {
                    expand -> ExpandEnterMillis
                    entry.growsFromImage -> ImageZoomMillis
                    else -> RouteSlideMillis
                },
            )
            val enterEasing = if (expand) ExpandInEasing else ExpandEasing
            entry.animating = true
            entry.belowFrozen = !opensInPane
            // 让底层与前景在动画时钟起跑前完成单次离屏快照与 MPS 模糊捕获，避免进场首帧被捕获吃掉。
            if (!opensInPane && !platformUsesNativeOffscreenLayerCache) {
                withFrameNanos { }
            }
            val job = coroutineContext[Job]
            try {
                coroutineScope {
                    launch {
                        entry.progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(millis, easing = enterEasing),
                        )
                    }
                    if (expand) {
                        launch {
                            entry.fade.animateTo(
                                targetValue = 1f,
                                animationSpec = tween(millis, easing = ExpandInEasing),
                            )
                        }
                    }
                }
            } finally {
                if (entry.transitionJob === job) {
                    entry.animating = false
                    entry.belowFrozen = false
                    entry.origin?.recording = false
                }
            }
            // The opening page covers the list by now, so moving the row out from under the bar
            // cannot be seen, and the row is already clear when the page shrinks back into it.
            // Yield one frame so aligning the hidden list does not collide with unfreezing and
            // inserting newly arrived comments on the exact landing frame.
            withFrameNanos { }
            alignCardBelowBar(entry.origin, entry.preferredBoundsProvider)
            // Re-record the snapshot while the opening page still covers the list: the texture is
            // then ready before the user goes back, instead of stalling the pop for tens of
            // milliseconds right as the shrink animation should start.
            if (entry.expand) {
                entry.origin?.let { origin ->
                    delay(120)
                    if (!entry.exiting && !entry.previewing && !entry.animating) {
                        origin.refreshKey++
                        origin.preRecorded = true
                    }
                }
            }
        }
    }

    /** 边缘侧滑起手时提前刷新原卡片快照并把卡片对齐到顶/底栏安全区。 */
    fun preparePredictivePop(entry: NavEntry) {
        if (!prepareExpandPredictivePop(entry)) {
            if (entry.growsFromImage && entry.origin != null) {
                core.host?.launch(start = CoroutineStart.UNDISPATCHED) {
                    alignCardBelowBar(entry.origin, entry.preferredBoundsProvider)
                }
            }
            return
        }
        val scope = core.host
        if (scope == null) {
            entry.belowFrozen = true
            return
        }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            alignCardBelowBar(entry.origin, entry.preferredBoundsProvider)
            if (entry.previewing && !entry.exiting) {
                entry.belowFrozen = true
            }
        }
    }

    /** 看图页切图或落定后静默滚动底层列表，让当前图片所在卡片避让顶栏与底栏。 */
    fun alignOriginNow(entry: NavEntry) {
        val origin = entry.origin ?: return
        val scope = core.host ?: return
        scope.launch {
            alignCardBelowBar(origin, entry.preferredBoundsProvider)
        }
    }

    /** 供自驱动拖拽退出的页面（如看图页）同步冻结底层路由，与返回手势保持一致的合成开销。 */
    internal fun setBelowFrozen(entry: NavEntry, frozen: Boolean) {
        if (entry.exiting || entry.previewing || isPaneEntry(entry)) return
        val target = frozen && !entry.belowFreezeReleasedByTouch
        if (entry.belowFrozen != target) {
            entry.belowFrozen = target
        }
    }

    /** 边缘侧滑松手取消后恢复页面常规交互态。 */
    fun cancelPredictivePop(entry: NavEntry) {
        resetPredictivePopState(entry, exiting = false)
    }

    /** Closes all pages hosted in the right pane, sliding out the top active pane page if visible. */
    fun dismissPane() {
        val entries = paneEntries
        if (entries.isEmpty()) return
        val activeTop = entries.lastOrNull { !it.exiting }
        if (activeTop != null && activeTop === stack.lastOrNull { !it.exiting }) {
            val lower = entries.filter { it !== activeTop }
            lower.forEach { it.transitionJob?.cancel() }
            if (lower.isNotEmpty()) stack.removeAll(lower)
            pop()
        } else {
            entries.forEach { it.transitionJob?.cancel() }
            stack.removeAll(entries)
            navigationVersion++
        }
        PerfDiag.logNav("dismissPane", this)
    }

    fun pop(initialVelocity: Offset = Offset.Zero) {
        if (stack.count { !it.exiting } <= 1) return
        val entry = stack.lastOrNull { !it.exiting } ?: return
        navigationVersion++
        val inPane = isPaneEntry(entry)
        if (inPane) {
            // 若右栏正处于换页淡入过程中，清理底层已退场的旧页，保留正常父级页以便返回。
            val staleExiting = paneEntries.filter { it !== entry && it.exiting }
            if (staleExiting.isNotEmpty()) stack.removeAll(staleExiting)
        }
        entry.transitionJob?.cancel()
        val wasPreviewing = entry.previewing
        entry.exiting = true
        entry.previewing = false
        entry.belowFreezeReleasedByTouch = false
        if (entry.expand) {
            entry.origin?.let {
                it.recording = true
                if (!it.preRecorded) it.refreshKey++
            }
        }
        PerfDiag.logNav("pop_start", this, "entry=#${entry.id} inPane=$inPane")
        val popRequestedAt = currentTimeMillis()
        val scope = core.host
        if (scope == null) {
            entry.origin?.recording = false
            stack.remove(entry)
            return
        }
        entry.transitionJob = scope.launch {
            // A row that ended up under the bar while the page was open still has to be clear of it
            // before the frame starts shrinking, or the card would come back drawn over the bar.
            alignCardBelowBar(entry.origin, entry.preferredBoundsProvider)
            val expand = entry.expand
            val baseMillis = App.settings.animationSpeed.scaleDuration(
                when {
                    expand -> ExpandExitMillis
                    entry.growsFromImage -> ImageZoomMillis
                    else -> RouteSlideMillis
                },
            )
            val remaining = entry.progress.value.coerceIn(0f, 1f)
            val hasFlingOffset = entry.offset.value != Offset.Zero || initialVelocity != Offset.Zero
            val baseRemaining = (baseMillis * remaining).roundToInt().coerceAtLeast(1)
            val millis = when {
                expand && hasFlingOffset -> maxOf(baseRemaining, PredictiveBackMotionDefaults.MIN_CARD_FLING_EXIT_MILLIS)
                entry.growsFromImage && hasFlingOffset -> maxOf(baseRemaining, PredictiveBackMotionDefaults.MIN_IMAGE_FLING_EXIT_MILLIS)
                else -> baseRemaining
            }
            val job = coroutineContext[Job]
            entry.animating = true
            entry.belowFrozen = !inPane && !entry.belowFreezeReleasedByTouch
            // 非侧滑跟手起手（例如点击左上角返回按钮）时，先让底层页面唤醒并完成首帧快照与卡片录制，
            // 再启动动画时钟，避免首帧纹理上传吃掉动画开头 30~50ms 导致起手顿挫。
            if (!wasPreviewing) {
                withFrameNanos { }
            }
            logDebug(
                "PerfDiag",
                "pop_startup cost=${(currentTimeMillis() - popRequestedAt).toDouble()}ms " +
                    "expand=$expand preRecorded=${entry.origin?.preRecorded}",
            )
            try {
                coroutineScope {
                    launch {
                        // C7: 迁移 BiliCO 卡片退回弹性曲线，让进度按弹簧自然落位并微幅回弹。
                        val spec = if (expand) {
                            ExpandReturnSpringSpec
                        } else {
                            tween(millis, easing = ExpandEasing)
                        }
                        entry.progress.animateTo(
                            targetValue = 0f,
                            animationSpec = spec,
                        )
                    }
                    if (expand) {
                        launch {
                            entry.fade.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(millis, easing = ExpandEasing),
                            )
                        }
                    }
                    if (hasFlingOffset) {
                        launch {
                            if (entry.growsFromImage && !entry.hasReturnTarget) {
                                entry.offset.animateTo(
                                    targetValue = entry.offset.value + initialVelocity * 0.14f,
                                    animationSpec = PredictiveBackMotionDefaults.flingDecaySpec(millis),
                                )
                            } else {
                                entry.offset.animateTo(
                                    targetValue = Offset.Zero,
                                    animationSpec = PredictiveBackMotionDefaults.flingReturnSpringSpec(),
                                    initialVelocity = initialVelocity,
                                )
                            }
                        }
                    }
                }
            } finally {
                if (entry.transitionJob === job) {
                    entry.animating = false
                    entry.belowFrozen = false
                    entry.origin?.recording = false
                }
            }
            stack.remove(entry)
            PerfDiag.logNav("pop_done", this@NavState, "removed=#${entry.id}")
        }
    }

    fun reset(route: Route) {
        stack.clear()
        stack.add(NavEntry(route))
        navigationVersion++
        PerfDiag.logNav("reset", this)
    }

    /** Removes an entry whose progress was already driven to zero by a back gesture. */
    fun completePredictivePop(entry: NavEntry) {
        if (stack.lastOrNull() === entry) {
            resetPredictivePopState(entry, exiting = true)
            stack.remove(entry)
            navigationVersion++
            PerfDiag.logNav("completePredictivePop", this, "removed=#${entry.id}")
        }
    }

    /** Removes the top entry immediately after a self-driven exit animation (e.g. drag-to-dismiss). */
    fun popImmediate() {
        if (stack.size <= 1) return
        val entry = stack.last()
        if (entry.exiting) return
        entry.exiting = true
        stack.remove(entry)
        navigationVersion++
        PerfDiag.logNav("popImmediate", this, "removed=#${entry.id}")
    }
}

/** 初始化非卡片展开页的侧滑底层冻结；返回 true 表示卡片展开页仍需同步/异步对齐后再冻结。 */
internal fun prepareExpandPredictivePop(entry: NavEntry): Boolean {
    if (!entry.expand) {
        entry.belowFrozen = true
        return false
    }
    entry.origin?.let {
        it.recording = true
        if (!it.preRecorded) it.refreshKey++
    }
    return true
}

/** 统一清理侧滑取消或完结落盘后的预测性返回标志，避免底层路由一直停留在冻结态。 */
internal fun resetPredictivePopState(entry: NavEntry, exiting: Boolean) {
    entry.exiting = exiting
    entry.previewing = false
    entry.followFlingActive = false
    entry.belowFrozen = false
    entry.origin?.recording = false
}

/**
 * Points [origin] at the row it is drawn in, so a page returning into it can move that row clear of
 * the bar. A whole card is composed knowing its row; a quoted block inside a card lives in the same
 * row as that card, so it borrows the card's row when it is tapped.
 */
fun ExpandOrigin.attachToRow(
    listState: LazyListState?,
    rowKey: Any?,
    topBar: TopBarBounds?,
    bottomBar: BottomBarBounds? = null,
) {
    this.listState = listState
    this.staggeredGridState = null
    this.rowKey = rowKey
    this.topBar = topBar
    this.bottomBar = bottomBar
}

fun ExpandOrigin.attachToGridRow(
    gridState: LazyStaggeredGridState?,
    rowKey: Any?,
    topBar: TopBarBounds?,
    bottomBar: BottomBarBounds? = null,
) {
    this.listState = null
    this.staggeredGridState = gridState
    this.rowKey = rowKey
    this.topBar = topBar
    this.bottomBar = bottomBar
}

/**
 * Scrolls the list that owns [origin] just far enough to bring the card clear of both the top bar
 * and any floating bottom bar.
 *
 * The frame a detail page grows from and shrinks back into is drawn on the page's own layer, above
 * the bars the covered list keeps underneath it, so a card sitting half under the top or bottom bar
 * comes back drawn over that bar. Moving the row instead of restacking the frame leaves both bars
 * where they are: the card ends up clear of them and nothing has to be raised or reordered.
 *
 * Scrolling the list can bring the top bar's collapsing title row back, which moves the line the
 * top bar ends at, so the move is measured again until the bars and card agree.
 */
internal fun computeBarAvoidanceScrollDelta(
    cardTop: Float,
    cardBottom: Float,
    topLine: Float,
    bottomLine: Float,
    preferredTop: Float? = null,
    preferredBottom: Float? = null,
): Float {
    val cardTooTall = topLine > 0f && bottomLine > 0f && (cardBottom - cardTop) > (bottomLine - topLine)
    if (cardTooTall && preferredTop != null && preferredBottom != null) {
        return when {
            preferredTop < topLine - 0.5f -> -(topLine - preferredTop)
            preferredBottom > bottomLine + 0.5f -> {
                val need = preferredBottom - bottomLine
                val maxLift = (preferredTop - topLine).coerceAtLeast(0f)
                minOf(need, maxLift)
            }
            else -> 0f
        }
    }
    return when {
        topLine > 0f && cardTop < topLine - 0.5f -> -(topLine - cardTop)
        bottomLine > 0f && cardBottom > bottomLine + 0.5f -> {
            val need = cardBottom - bottomLine
            // Never push the card's top edge back under the top bar when lifting it clear of the bottom bar.
            val maxLift = if (topLine > 0f) (cardTop - topLine).coerceAtLeast(0f) else need
            minOf(need, maxLift)
        }
        else -> 0f
    }
}

private fun ExpandOrigin.isRowVisible(): Boolean? {
    val key = rowKey ?: return null
    listState?.let { return it.layoutInfo.visibleItemsInfo.any { item -> item.key == key } }
    staggeredGridState?.let { return it.layoutInfo.visibleItemsInfo.any { item -> item.key == key } }
    return null
}

internal fun NavEntry.hasVisibleScrollOrigin(viewport: Rect): Boolean {
    // C33: 快滑时列表会回收之前的行，已缓存的落点不能继续画在下一条微博上。
    if (origin?.isRowVisible() == false) return false
    val bounds = if (growsFromImage) preferredBoundsProvider?.invoke() else origin?.bounds
    return bounds != null && !bounds.isEmpty && bounds.overlaps(viewport)
}

internal suspend fun alignCardBelowBar(
    origin: ExpandOrigin?,
    preferredBoundsProvider: (() -> Rect?)? = null,
) {
    if (origin == null) return
    val listState = origin.listState
    val gridState = origin.staggeredGridState
    if (listState == null && gridState == null) return
    val topBar = origin.topBar
    val bottomBar = origin.bottomBar
    if (topBar == null && bottomBar == null) return
    val startedAt = currentTimeMillis()
    var iterations = 0
    try {
    repeat(4) {
        val topLine = topBar?.bottom?.takeIf { it > 0f }?.let { it + origin.clearancePx } ?: 0f
        val bottomLine = bottomBar?.top?.takeIf { it > 0f }?.let { it - origin.bottomClearancePx } ?: 0f
        if (topLine <= 0f && bottomLine <= 0f) return
        // The row may have been dropped by a refresh while the page was open; a stale rect would
        // scroll the list to nowhere.
        if (origin.isRowVisible() != true) return
        val rect = origin.bounds ?: return
        val preferred = preferredBoundsProvider?.invoke()
        val scrollDelta = computeBarAvoidanceScrollDelta(
            cardTop = rect.top,
            cardBottom = rect.bottom,
            topLine = topLine,
            bottomLine = bottomLine,
            preferredTop = preferred?.top,
            preferredBottom = preferred?.bottom,
        )
        if (kotlin.math.abs(scrollDelta) <= 0.5f) return
        val scrolled = when {
            listState != null -> listState.scrollBy(scrollDelta)
            gridState != null -> gridState.scrollBy(scrollDelta)
            else -> 0f
        }
        if (scrolled == 0f) return
        iterations++
        // One frame for the list to lay out again, one for the bar to report its new edge.
        withFrameNanos { }
        withFrameNanos { }
    }
    } finally {
        if (iterations > 0) {
            logDebug(
                "PerfDiag",
                "card_align iterations=$iterations cost=${(currentTimeMillis() - startedAt).toDouble()}ms",
            )
        }
    }
}
