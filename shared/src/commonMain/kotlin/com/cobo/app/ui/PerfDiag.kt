package com.cobo.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import com.cobo.app.data.Pic
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.cobo.app.platform.logDebug
import com.cobo.app.platform.platformPerfBenchEnabled
import com.cobo.app.platform.platformPerfBenchMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * 双栏联动滚动协调器：当一侧分栏正在被手指拖拽或惯性滑动时，另一侧静止分栏可通过
 * `ExitSnapshotHost` 复用静态离屏 GPU 纹理，避免两侧多层模糊与复杂卡片同时在 Skia/Metal 中重绘。
 *
 * - 支持 `ReportPaneScrolling` 计数与容器级 `nestedScroll` 脉冲双通道上报；
 * - 滚动结束后保留短暂宽限期（320ms），避免连续多次轻扫反复重新光栅化对侧分栏；
 * - 一旦手指触碰被冻结分栏，当帧立刻解除该侧冻结，保证点击与滑动零延迟响应。
 */
internal object DualPaneScrollCoordinator {
    private const val ReleaseGraceMillis = 320L

    var leftScrollingCount by mutableIntStateOf(0)
    var rightScrollingCount by mutableIntStateOf(0)
    private var leftPulseActive by mutableStateOf(false)
    private var rightPulseActive by mutableStateOf(false)
    private var leftTouching by mutableStateOf(false)
    private var rightTouching by mutableStateOf(false)
    private var leftReleaseJob: Job? = null
    private var rightReleaseJob: Job? = null

    val isLeftScrolling: Boolean
        get() = leftScrollingCount > 0 || leftPulseActive

    val isRightScrolling: Boolean
        get() = rightScrollingCount > 0 || rightPulseActive

    val isLeftFreezeSuppressed: Boolean
        get() = leftTouching

    val isRightFreezeSuppressed: Boolean
        get() = rightTouching

    fun pulseScroll(inDetailPane: Boolean, scope: CoroutineScope) {
        if (inDetailPane) {
            rightPulseActive = true
            rightReleaseJob?.cancel()
            rightReleaseJob = scope.launch {
                delay(ReleaseGraceMillis)
                rightPulseActive = false
            }
        } else {
            leftPulseActive = true
            leftReleaseJob?.cancel()
            leftReleaseJob = scope.launch {
                delay(ReleaseGraceMillis)
                leftPulseActive = false
            }
        }
    }

    fun setPaneTouching(inDetailPane: Boolean, touching: Boolean) {
        if (inDetailPane) {
            if (rightTouching == touching) return
            rightTouching = touching
            if (touching) {
                // 仅在手指刚落到右侧时清理左侧遗留的宽限脉冲，不干扰左侧正在进行的真实触控/滑动。
                leftReleaseJob?.cancel()
                leftPulseActive = false
            }
        } else {
            if (leftTouching == touching) return
            leftTouching = touching
            if (touching) {
                rightReleaseJob?.cancel()
                rightPulseActive = false
            }
        }
    }

    fun beginReportScrolling(inDetailPane: Boolean) {
        if (inDetailPane) {
            rightScrollingCount++
        } else {
            leftScrollingCount++
        }
    }

    fun endReportScrolling(inDetailPane: Boolean, scope: CoroutineScope?) {
        if (inDetailPane) {
            rightScrollingCount = (rightScrollingCount - 1).coerceAtLeast(0)
            if (rightScrollingCount == 0 && scope != null && !leftTouching) {
                pulseScroll(inDetailPane = true, scope = scope)
            }
        } else {
            leftScrollingCount = (leftScrollingCount - 1).coerceAtLeast(0)
            if (leftScrollingCount == 0 && scope != null && !rightTouching) {
                pulseScroll(inDetailPane = false, scope = scope)
            }
        }
    }

    internal fun resetForTest() {
        leftReleaseJob?.cancel()
        rightReleaseJob?.cancel()
        leftReleaseJob = null
        rightReleaseJob = null
        leftScrollingCount = 0
        rightScrollingCount = 0
        leftPulseActive = false
        rightPulseActive = false
        leftTouching = false
        rightTouching = false
    }
}

/**
 * 双栏模式下单侧滚动或右侧分栏换页动画期间，是否冻结当前分栏为静态 GPU 纹理（C1, C2）：
 * 仅在双栏稳定展示（本侧无进退场/侧滑动画）且对侧正在滚动或右侧正在换页动画、本侧静止时冻结。
 */
internal fun shouldFreezeDualPane(
    inPane: Boolean,
    isRightPaneEntry: Boolean,
    isTop: Boolean,
    animating: Boolean,
    exiting: Boolean,
    previewing: Boolean,
    leftScrolling: Boolean,
    rightScrolling: Boolean,
    rightPaneAnimating: Boolean = false,
    suppressFreeze: Boolean = false,
): Boolean {
    if (!inPane || animating || exiting || previewing || suppressFreeze) return false
    return if (isRightPaneEntry) {
        isTop && leftScrolling && !rightScrolling
    } else {
        (rightScrolling || rightPaneAnimating) && !leftScrolling
    }
}

@Composable
internal fun ReportPaneScrolling(
    inDetailPane: Boolean,
    active: Boolean,
) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    DisposableEffect(inDetailPane, active) {
        if (!active) {
            onDispose {}
        } else {
            DualPaneScrollCoordinator.beginReportScrolling(inDetailPane)
            onDispose {
                DualPaneScrollCoordinator.endReportScrolling(inDetailPane, scope)
            }
        }
    }
}

/**
 * 轻量诊断日志工具：聚焦双栏导航栈变化、路由层级重组次数与列表滚动帧耗时，
 * 仅在导航事件与真实滚动发生时输出紧凑日志。
 */
internal object PerfDiag {
    private val recomposeCounts = HashMap<String, Int>()

    fun recordRecompose(scopeKey: String): Int {
        val next = (recomposeCounts[scopeKey] ?: 0) + 1
        recomposeCounts[scopeKey] = next
        return next
    }

    fun countOf(scopeKey: String): Int = recomposeCounts[scopeKey] ?: 0

    fun logNav(op: String, nav: NavState, extra: String = "") {
        val summary = formatStack(nav)
        val suffix = if (extra.isBlank()) "" else " | $extra"
        logDebug("PerfDiag", "nav.$op wide=${nav.wide} tab=${nav.mainTab} size=${nav.stack.size} stack=[$summary]$suffix")
    }

    fun formatStack(nav: NavState): String =
        nav.stack.mapIndexed { idx, entry ->
            val routeLabel = when (val r = entry.route) {
                is Route.Detail -> "Detail(${r.id})"
                is Route.Profile -> "Profile(${r.uid ?: "self"})"
                is Route.SettingsDetail -> "Settings(${r.group.name})"
                is Route.SettingsSubDetail -> "SettingsSub(${r.page.name})"
                is Route.Chat -> "Chat(${r.gid.ifBlank { r.uid }})"
                is Route.Notifications -> "Notif(${r.initialTab.name})"
                else -> r::class.simpleName ?: "Route"
            }
            val flags = buildString {
                if (entry.exiting) append("E")
                if (entry.animating) append("A")
                if (entry.previewing) append("P")
                if (entry.belowFrozen) append("F")
            }
            val p = (entry.progress.value * 100f).roundToInt()
            val f = (entry.fade.value * 100f).roundToInt()
            "$idx#${entry.id}:$routeLabel($flags,p=$p%,f=$f%)"
        }.joinToString(", ")
}

@Composable
internal fun TrackRecomposeCount(scopeKey: String) {
    SideEffect {
        val count = PerfDiag.recordRecompose(scopeKey)
        if (count == 1 || count % 25 == 0) {
            logDebug("PerfDiag", "recompose key=$scopeKey count=$count")
        }
    }
}

@Composable
internal fun TrackScrollFramePerf(
    tag: String,
    active: Boolean,
    infoProvider: () -> String,
) {
    var session by remember(tag) { mutableIntStateOf(0) }
    LaunchedEffect(tag, active) {
        if (!active) return@LaunchedEffect
        val sid = ++session
        var lastNs = 0L
        var frames = 0
        var totalMs = 0.0
        var maxMs = 0.0
        var jankOver16 = 0
        var jankOver33 = 0
        val startRootRecomp = PerfDiag.countOf("root")
        val startMainRecomp = PerfDiag.countOf("main")
        val startSelfRecomp = PerfDiag.countOf(tag)
        logDebug("PerfDiag", "scroll_start tag=$tag session=$sid ${infoProvider()}")
        try {
            while (true) {
                withFrameNanos { frameNs ->
                    if (lastNs != 0L) {
                        val dtMs = (frameNs - lastNs) / 1_000_000.0
                        frames++
                        totalMs += dtMs
                        if (dtMs > maxMs) maxMs = dtMs
                        if (dtMs > 16.7) jankOver16++
                        if (dtMs > 33.4) {
                            jankOver33++
                            logDebug(
                                "PerfDiag",
                                "SLOW_FRAME tag=$tag dt=${(dtMs * 10).roundToInt() / 10.0}ms frame=$frames ${infoProvider()} rootRecomp=${PerfDiag.countOf("root") - startRootRecomp} mainRecomp=${PerfDiag.countOf("main") - startMainRecomp} selfRecomp=${PerfDiag.countOf(tag) - startSelfRecomp}",
                            )
                        }
                        if (frames % 45 == 0) {
                            val avg = ((totalMs / frames) * 10).roundToInt() / 10.0
                            val max = (maxMs * 10).roundToInt() / 10.0
                            logDebug(
                                "PerfDiag",
                                "scroll_tick tag=$tag frames=$frames avg=${avg}ms max=${max}ms >16.7=$jankOver16 >33.4=$jankOver33 rootRecomp=${PerfDiag.countOf("root") - startRootRecomp} mainRecomp=${PerfDiag.countOf("main") - startMainRecomp} selfRecomp=${PerfDiag.countOf(tag) - startSelfRecomp} ${infoProvider()}",
                            )
                        }
                    }
                    lastNs = frameNs
                }
            }
        } finally {
            if (frames > 0) {
                val avg = ((totalMs / frames) * 10).roundToInt() / 10.0
                val max = (maxMs * 10).roundToInt() / 10.0
                logDebug(
                    "PerfDiag",
                    "scroll_end tag=$tag session=$sid frames=$frames avg=${avg}ms max=${max}ms >16.7=$jankOver16 >33.4=$jankOver33 rootRecomp=${PerfDiag.countOf("root") - startRootRecomp} mainRecomp=${PerfDiag.countOf("main") - startMainRecomp} selfRecomp=${PerfDiag.countOf(tag) - startSelfRecomp} ${infoProvider()}",
                )
            }
        }
    }
}

/**
 * 渲染探针：在根节点包一层 `drawWithContent`，记录每一次真实绘制之间的间隔与本次绘制耗时。
 *
 * [TrackScrollFramePerf] 量的是 Compose 帧时钟（主线程）节奏：只要主线程空着，即使 Skiko 的
 * 出图线程或 GPU 跟不上，帧回调照样按 120Hz 打点，数据会「很漂亮但屏幕在卡」。
 * 这里的打点发生在绘制阶段，直接反映「真正出图」的节奏与单帧绘制成本。
 */
internal object RenderProbe {
    private var lastTick: TimeMark? = null
    private var frames = 0
    private var totalInterval = 0.0
    private var maxInterval = 0.0
    private var totalDraw = 0.0
    private var maxDraw = 0.0
    private var over16 = 0
    private var over33 = 0
    private var phase = "idle"

    /** 在绘制阶段开头调用，返回距上一次绘制开头的间隔（毫秒），首帧返回 -1。 */
    fun tick(now: TimeMark): Double {
        val prev = lastTick
        lastTick = now
        return if (prev == null) -1.0 else prev.elapsedNow().inWholeMicroseconds / 1000.0
    }

    fun record(intervalMs: Double, drawMs: Double) {
        if (intervalMs < 0.0) return
        frames++
        totalInterval += intervalMs
        if (intervalMs > maxInterval) maxInterval = intervalMs
        totalDraw += drawMs
        if (drawMs > maxDraw) maxDraw = drawMs
        if (intervalMs > 16.7) over16++
        if (intervalMs > 33.4) over33++
    }

    /** 结束上一段统计并开始新的一段（每次调用都会先把上一段结果打出来）。 */
    fun beginPhase(label: String) {
        endPhase()
        phase = label
        lastTick = null
    }

    fun endPhase() {
        if (frames > 0) {
            logDebug(
                "PerfRender",
                "render_phase phase=$phase frames=$frames avgInt=${r1(totalInterval / frames)}ms " +
                    "maxInt=${r1(maxInterval)}ms avgDraw=${r1(totalDraw / frames)}ms " +
                    "maxDraw=${r1(maxDraw)}ms >16.7=$over16 >33.4=$over33",
            )
        }
        frames = 0
        totalInterval = 0.0
        maxInterval = 0.0
        totalDraw = 0.0
        maxDraw = 0.0
        over16 = 0
        over33 = 0
    }

    private fun r1(v: Double): Double = (v * 10).roundToInt() / 10.0
}

/**
 * 仅在传入 `COBO_PERF_BENCH=1` 环境变量时激活的实机自动化压测挂钩：
 * 按真实用户操作顺序自动滑信息流、点开高评论微博滑评论区、停在评论区再滑左侧信息流、
 * 以及呼出搜索并滚动搜索结果，配合 [TrackScrollFramePerf] 直接输出可复现的实机帧率数据。
 */
internal object PerfBenchHooks {
    val enabled: Boolean by lazy { platformPerfBenchEnabled() }

    /** `COBO_PERF_BENCH` 原始取值：`1` 全量、`8` 只跑转场、`5` 只跑搜索结果滚动。 */
    val mode: String by lazy { platformPerfBenchMode() }
    var activeFeedListState: LazyListState? = null
    var activeFeedPagerState: PagerState? = null
    var pickDetailCandidate: (() -> Pair<String, String>?)? = null
    var sampleExpandTarget: Triple<String, String, ExpandOrigin>? = null
    var pickImageCandidate: (() -> List<Pic>?)? = null
    var activeDetailListState: LazyListState? = null
    var activeDetailCommentsCount: Int = 0
    var activeSearchListState: LazyListState? = null
    var openSearch: (() -> Unit)? = null
    var submitSearch: ((String) -> Unit)? = null
    var pickSearchKeyword: (() -> String)? = null
    var activeSearchResultsCount: Int = 0
    var benchStarted: Boolean = false
    var step8Requested: Boolean by mutableStateOf(false)

    suspend fun smoothSwipe(state: LazyListState, deltaPx: Float, durationMs: Int = 1100) {
        // 列表的滚动互斥锁偶尔会被页面自己的自动滚动占住，卡死会拖垮整轮压测，这里给个上限。
        withTimeoutOrNull(durationMs + 4000L) {
            state.animateScrollBy(
                value = deltaPx,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
        }
    }

    /**
     * 真实手指甩动的速度：约 9–10 px/ms（120Hz 下每帧 75–85px）。
     * [smoothSwipe] 只有约 2 px/ms，一帧才 16px，几乎不会让新卡片进入视口，
     * 因此测不出「甩动时才出现的新卡片组合、图片解码上传与首帧绘制」这些真正卡顿的来源。
     */
    suspend fun flingSwipe(state: LazyListState, deltaPx: Float, durationMs: Int = 300) {
        withTimeoutOrNull(durationMs + 4000L) {
            state.animateScrollBy(
                value = deltaPx,
                animationSpec = tween(durationMillis = durationMs, easing = LinearEasing),
            )
        }
    }

    suspend fun waitUntil(timeoutMs: Long = 10_000L, predicate: () -> Boolean): Boolean {
        val step = 100L
        var elapsed = 0L
        while (elapsed < timeoutMs) {
            if (predicate()) return true
            delay(step)
            elapsed += step
        }
        return predicate()
    }
}
