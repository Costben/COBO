package com.cobo.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import com.cobo.app.App
import com.cobo.app.data.FeedVideoCandidate
import com.cobo.app.data.VideoInfo
import com.cobo.app.data.pickBestFeedVideoCandidate
import com.cobo.app.data.shouldAutoPlayFeedVideo
import com.cobo.app.platform.PlatformVideoPlayer
import com.cobo.app.screen.ResolvedVideo
import com.cobo.app.screen.VideoQualityOption
import com.cobo.app.screen.defaultRefererFor
import com.cobo.app.screen.enrichDirectStreamQuality
import com.cobo.app.screen.isDirectVideoStream
import com.cobo.app.screen.isSignedVideoUrlExpired
import com.cobo.app.screen.resolveFeedPreviewDirectStream
import com.cobo.app.screen.resolvePlayableVideo
import com.cobo.app.screen.shouldRefreshDirectStreamBeforePlay
import com.cobo.app.screen.shouldResolveFeedPreviewQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

val LocalFeedVideoAutoPlay = staticCompositionLocalOf<FeedVideoAutoPlayController?> { null }
val LocalFeedVideoRouteActive = compositionLocalOf { false }

private const val AutoPlaySettleDelayMillis = 220L
private const val ActiveKeepVisibleRatio = 0.45f
private const val PendingHandoffExpireMillis = 3_000L
private const val MaxPreviewQualityCacheSize = 48

/**
 * 信息流预览点击进入全屏时的播放器接力载体：保留已缓冲的流地址、清晰度列表与原生播放器实例，
 * 让全屏视频页无需重新建连即可直接续播。
 */
internal class FeedVideoHandoff(
    val rawUrl: String,
    val streamUrl: String,
    val fallbackUrl: String = "",
    val referer: String = "",
    val title: String = "",
    val fid: String = "",
    val statusId: String = "",
    val qualityOptions: List<VideoQualityOption> = emptyList(),
    val player: PlatformVideoPlayer,
)

internal fun matchesFeedVideoHandoffKeys(
    handoffRawUrl: String,
    handoffStreamUrl: String,
    handoffFid: String,
    handoffStatusId: String,
    rawUrl: String,
    fid: String = "",
    statusId: String = "",
): Boolean {
    if (rawUrl.isNotBlank() && (handoffRawUrl == rawUrl || handoffStreamUrl == rawUrl)) return true
    if (fid.isNotBlank() && handoffFid == fid) return true
    if (statusId.isNotBlank() && handoffStatusId == statusId && handoffFid.isBlank() && fid.isBlank()) return true
    return false
}

internal fun matchesFeedVideoHandoff(
    handoff: FeedVideoHandoff?,
    rawUrl: String,
    fid: String = "",
    statusId: String = "",
): Boolean {
    if (handoff == null) return false
    return matchesFeedVideoHandoffKeys(
        handoffRawUrl = handoff.rawUrl,
        handoffStreamUrl = handoff.streamUrl,
        handoffFid = handoff.fid,
        handoffStatusId = handoff.statusId,
        rawUrl = rawUrl,
        fid = fid,
        statusId = statusId,
    )
}

/**
 * 全局信息流短视频内联预览调度器：同一时刻只允许视口中最居中的一张非直播视频卡片播放。
 */
@Stable
class FeedVideoAutoPlayController {
    private var seq = 0L
    private val candidates = LinkedHashMap<String, FeedVideoCandidate>()
    private var viewportTopPx = 0f
    private var viewportBottomPx = 0f
    private var scope: CoroutineScope? = null
    private var pendingJob: Job? = null
    private val handoffProviders = HashMap<String, () -> FeedVideoHandoff?>()
    private val previewQualityCache = LinkedHashMap<String, ResolvedVideo.DirectStream>()
    private var pendingHandoff: FeedVideoHandoff? = null
    private var handoffExpireJob: Job? = null

    internal fun getCachedPreviewStream(key: String): ResolvedVideo.DirectStream? {
        val cached = previewQualityCache[key] ?: return null
        if (isSignedVideoUrlExpired(cached.url)) {
            previewQualityCache.remove(key)
            return null
        }
        return cached
    }

    internal fun putCachedPreviewStream(key: String, stream: ResolvedVideo.DirectStream) {
        if (key.isBlank() || stream.url.isBlank()) return
        previewQualityCache.remove(key)
        previewQualityCache[key] = stream
        while (previewQualityCache.size > MaxPreviewQualityCacheSize) {
            val oldest = previewQualityCache.entries.firstOrNull()?.key ?: break
            previewQualityCache.remove(oldest)
        }
    }

    var activeKey by mutableStateOf<String?>(null)
        private set

    var environmentAllowed by mutableStateOf(false)
        private set

    internal fun registerHandoffProvider(key: String, provider: () -> FeedVideoHandoff?) {
        if (key.isBlank()) return
        handoffProviders[key] = provider
    }

    internal fun unregisterHandoffProvider(key: String) {
        if (key.isBlank()) return
        handoffProviders.remove(key)
    }

    /** 点击正在预览的视频卡片时，同步领走预览播放器实例暂存，供紧随其后的全屏页无缝接管。 */
    internal fun prepareHandoff(key: String): Boolean {
        val provider = handoffProviders[key] ?: return false
        val handoff = runCatching { provider() }.getOrNull() ?: return false
        handoffExpireJob?.cancel()
        pendingHandoff?.let { stale ->
            if (stale.player !== handoff.player) {
                stale.player.release()
            }
        }
        pendingHandoff = handoff
        handoffExpireJob = scope?.launch {
            delay(PendingHandoffExpireMillis)
            if (pendingHandoff === handoff) {
                pendingHandoff = null
                handoff.player.release()
            }
        }
        return true
    }

    internal fun peekHandoff(rawUrl: String, fid: String = "", statusId: String = ""): FeedVideoHandoff? =
        pendingHandoff?.takeIf { matchesFeedVideoHandoff(it, rawUrl, fid, statusId) }

    internal fun takeHandoff(rawUrl: String, fid: String = "", statusId: String = ""): FeedVideoHandoff? {
        val current = pendingHandoff ?: return null
        if (!matchesFeedVideoHandoff(current, rawUrl, fid, statusId)) return null
        handoffExpireJob?.cancel()
        handoffExpireJob = null
        pendingHandoff = null
        return current
    }

    internal fun clearPendingHandoff() {
        handoffExpireJob?.cancel()
        handoffExpireJob = null
        pendingHandoff?.player?.release()
        pendingHandoff = null
    }

    fun nextKey(): String {
        seq += 1L
        return "fv_$seq"
    }

    fun attach(scope: CoroutineScope) {
        this.scope = scope
    }

    fun updateEnvironment(allowed: Boolean) {
        environmentAllowed = allowed
        if (!allowed) {
            pendingJob?.cancel()
            pendingJob = null
            activeKey = null
        } else {
            scheduleRecompute(immediate = false)
        }
    }

    fun updateCandidate(
        candidate: FeedVideoCandidate,
        viewportTop: Float,
        viewportBottom: Float,
    ) {
        viewportTopPx = viewportTop
        viewportBottomPx = viewportBottom
        candidates[candidate.key] = candidate
        if (!environmentAllowed) {
            if (activeKey != null) activeKey = null
            return
        }
        if (candidate.key == activeKey && candidate.visibleRatio < ActiveKeepVisibleRatio) {
            activeKey = null
        }
        scheduleRecompute(immediate = false)
    }

    fun unregister(key: String) {
        candidates.remove(key)
        handoffProviders.remove(key)
        if (activeKey == key) {
            pendingJob?.cancel()
            pendingJob = null
            activeKey = null
        }
        scheduleRecompute(immediate = false)
    }

    fun pauseAll() {
        pendingJob?.cancel()
        pendingJob = null
        activeKey = null
    }

    private fun scheduleRecompute(immediate: Boolean) {
        if (!environmentAllowed) {
            pendingJob?.cancel()
            pendingJob = null
            activeKey = null
            return
        }
        val desired = pickBestFeedVideoCandidate(
            candidates = candidates.values,
            viewportTopPx = viewportTopPx,
            viewportBottomPx = viewportBottomPx,
            currentActiveKey = activeKey,
        )
        if (desired == activeKey) {
            pendingJob?.cancel()
            pendingJob = null
            return
        }
        if (desired == null || immediate || scope == null) {
            pendingJob?.cancel()
            pendingJob = null
            activeKey = desired
            return
        }
        pendingJob?.cancel()
        pendingJob = scope?.launch {
            delay(AutoPlaySettleDelayMillis)
            if (!environmentAllowed) {
                activeKey = null
                return@launch
            }
            activeKey = pickBestFeedVideoCandidate(
                candidates = candidates.values,
                viewportTopPx = viewportTopPx,
                viewportBottomPx = viewportBottomPx,
                currentActiveKey = activeKey,
            )
        }
    }
}

/**
 * 监听 Wi-Fi 状态、前后台生命周期、路由焦点与悬浮窗冲突，并同步到 [controller]。
 */
@Composable
fun rememberFeedVideoAutoPlayEnvironment(
    controller: FeedVideoAutoPlayController,
    nav: NavState,
    floatingVideoController: FloatingVideoController,
) {
    val scope = rememberCoroutineScope()
    SideEffect { controller.attach(scope) }

    val (isWifi, foreground) = rememberPlatformAutoPlayEnvironmentState()

    val topEntry = nav.stack.lastOrNull()
    val topSettled = topEntry != null && !topEntry.exiting && !topEntry.animating && !topEntry.previewing
    val topRoute = if (topSettled) topEntry.route else null
    val routeEligible = when (topRoute) {
        Route.Main -> nav.mainTab == 0
        is Route.Profile,
        Route.Favorites,
        is Route.TopicFeed,
        is Route.SuperTopic,
        Route.Nearby,
        is Route.Container,
        Route.MyLikes,
        is Route.Detail,
        -> true
        else -> false
    }
    val hasFloating = floatingVideoController.activeSession != null ||
        floatingVideoController.fullscreenSession != null
    val settingEnabled = App.settings.feedVideoAutoPlay

    LaunchedEffect(settingEnabled, isWifi, foreground, routeEligible, hasFloating) {
        controller.updateEnvironment(
            shouldAutoPlayFeedVideo(
                settingEnabled = settingEnabled,
                isWifi = isWifi,
                isForeground = foreground,
                isRouteActive = routeEligible,
                isLive = false,
                url = "eligible",
                hasFloatingVideo = hasFloating,
            ),
        )
    }
}

/**
 * 信息流卡片内的轻量短视频预览层：播放前自动补拉过期直链，渲染交给各平台原生轻量播放器。
 */
@Composable
internal fun FeedInlineVideoPreview(
    video: VideoInfo,
    cardKey: String = "",
    controller: FeedVideoAutoPlayController? = null,
    muted: Boolean,
    onFirstFrame: () -> Unit,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val seamlessHandoffEnabled = App.settings.feedVideoSeamlessHandoff
    val applyDefaultQuality = App.settings.feedVideoApplyDefaultQuality
    val defaultQuality = App.settings.videoDefaultQuality
    val needsPreviewQualityResolve = shouldResolveFeedPreviewQuality(
        applyDefaultQuality = applyDefaultQuality,
        preference = defaultQuality,
        fid = video.fid,
        statusId = video.statusId,
    )
    val previewCacheKey = remember(video.url, video.fid, defaultQuality) {
        "${video.fid.ifBlank { video.url }}|${defaultQuality.key}"
    }
    val directBase = remember(video.url, video.fid, video.statusId, video.title) {
        if (
            isDirectVideoStream(video.url) &&
            !shouldRefreshDirectStreamBeforePlay(video.url, video.fid, video.statusId, false)
        ) {
            ResolvedVideo.DirectStream(
                url = video.url,
                referer = defaultRefererFor(video.url),
                title = video.title,
                isLive = false,
            )
        } else {
            null
        }
    }

    var resolved by remember(video.url, video.fid, video.statusId, needsPreviewQualityResolve, defaultQuality) {
        val cached = if (needsPreviewQualityResolve) controller?.getCachedPreviewStream(previewCacheKey) else null
        mutableStateOf<ResolvedVideo.DirectStream?>(
            when {
                cached != null -> cached
                directBase != null && !needsPreviewQualityResolve -> directBase
                else -> null
            },
        )
    }

    LaunchedEffect(video.url, video.fid, video.statusId, needsPreviewQualityResolve, defaultQuality) {
        if (resolved != null) return@LaunchedEffect
        if (directBase != null && needsPreviewQualityResolve) {
            val matched = resolveFeedPreviewDirectStream(
                base = directBase,
                preference = defaultQuality,
                isWifi = true,
            ) {
                enrichDirectStreamQuality(directBase, video.fid, video.statusId)
            }
            if (matched.qualityOptions.size >= 2) {
                controller?.putCachedPreviewStream(previewCacheKey, matched)
            }
            resolved = matched
            return@LaunchedEffect
        }
        val result = resolvePlayableVideo(
            rawUrl = video.url,
            isLive = false,
            fid = video.fid,
            statusId = video.statusId,
        )
        if (result is ResolvedVideo.DirectStream && !result.isLive && result.url.isNotBlank()) {
            if (needsPreviewQualityResolve && result.qualityOptions.size >= 2) {
                controller?.putCachedPreviewStream(previewCacheKey, result)
            }
            resolved = result
        } else {
            onFailed()
        }
    }

    val initialUrl = resolved?.url.orEmpty()
    val referer = resolved?.referer
    val fallbackUrl = resolved?.fallbackUrl
    if (initialUrl.isBlank()) return

    var platformHandoffProvider by remember(cardKey) { mutableStateOf<(() -> Pair<PlatformVideoPlayer, String>?)?>(null) }
    androidx.compose.runtime.DisposableEffect(
        controller,
        cardKey,
        video,
        resolved,
        platformHandoffProvider,
        seamlessHandoffEnabled,
    ) {
        val provider = platformHandoffProvider
        if (seamlessHandoffEnabled && controller != null && cardKey.isNotEmpty() && provider != null) {
            controller.registerHandoffProvider(cardKey) {
                val (adoptedPlayer, activeStreamUrl) = provider() ?: return@registerHandoffProvider null
                FeedVideoHandoff(
                    rawUrl = video.url,
                    streamUrl = activeStreamUrl.ifBlank { initialUrl },
                    fallbackUrl = fallbackUrl.orEmpty().takeIf { it != activeStreamUrl }.orEmpty(),
                    referer = referer.orEmpty().ifBlank { defaultRefererFor(activeStreamUrl.ifBlank { initialUrl }) },
                    title = resolved?.title.orEmpty().ifBlank { video.title },
                    fid = video.fid,
                    statusId = video.statusId,
                    qualityOptions = resolved?.qualityOptions.orEmpty(),
                    player = adoptedPlayer,
                )
            }
        }
        onDispose {
            if (controller != null && cardKey.isNotEmpty()) {
                controller.unregisterHandoffProvider(cardKey)
            }
        }
    }

    PlatformInlineVideoPreview(
        initialUrl = initialUrl,
        referer = referer,
        fallbackUrl = fallbackUrl,
        muted = muted,
        onFirstFrame = onFirstFrame,
        onFailed = onFailed,
        onRegisterHandoff = { platformHandoffProvider = it },
        modifier = modifier,
    )
}

@Composable
internal expect fun rememberPlatformAutoPlayEnvironmentState(): Pair<Boolean, Boolean>

@Composable
internal expect fun PlatformInlineVideoPreview(
    initialUrl: String,
    referer: String?,
    fallbackUrl: String?,
    muted: Boolean,
    onFirstFrame: () -> Unit,
    onFailed: () -> Unit,
    onRegisterHandoff: ((() -> Pair<PlatformVideoPlayer, String>?)?) -> Unit = {},
    modifier: Modifier = Modifier,
)
