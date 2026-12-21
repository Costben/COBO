package com.cobo.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import coil3.memory.MemoryCache
import kotlin.math.roundToInt

/**
 * 主页封面查看期间按需录制的单个前景图层（顶栏、跨界头像、封面操作胶囊等）。
 */
@Stable
class CoverOverlayPart(val layer: GraphicsLayer) {
    var hasContent by mutableStateOf(false)
        internal set
    var rootOffset by mutableStateOf(Offset.Zero)
        internal set
    var lastCapturedTick by mutableIntStateOf(0)
        internal set
}

internal fun shouldRecordCoverOverlayPart(
    captureTick: Int,
    lastCapturedTick: Int,
    active: Boolean,
    hasContent: Boolean,
): Boolean = captureTick != lastCapturedTick || (active && !hasContent)

internal fun shouldHideOriginImage(
    isViewing: Boolean,
    hasCoverOverlay: Boolean,
    captureRequested: Boolean,
    topBarCapturedForCurrentTick: Boolean,
): Boolean {
    if (!isViewing) return false
    if (!hasCoverOverlay || !captureRequested) return true
    return topBarCapturedForCurrentTick
}

/**
 * 个人主页固定顶栏与封面前景元素（跨界头像、封面按钮）的离屏快照，
 * 供封面大图进/退场时画在封面之上，避免封面缩回过程中盖住顶栏图标和头像再突然闪到底下。
 */
@Stable
class CoverTopBarOverlay(
    val layer: GraphicsLayer,
    val avatar: CoverOverlayPart,
    val action: CoverOverlayPart,
) {
    val topBar = CoverOverlayPart(layer)
    var hasContent by mutableStateOf(false)
        internal set
    var actionActive by mutableStateOf(false)
        internal set
    var coverUrls: Set<String> = emptySet()
        internal set
    internal var captureTick by mutableIntStateOf(0)

    fun requestCapture() {
        captureTick++
    }

    internal fun isTopBarCapturedForCurrentTick(): Boolean =
        captureTick > 0 && topBar.lastCapturedTick == captureTick
}

val LocalCoverTopBarOverlay = staticCompositionLocalOf<CoverTopBarOverlay?> { null }

@Composable
fun rememberCoverTopBarOverlay(): CoverTopBarOverlay {
    val topBarLayer = rememberGraphicsLayer()
    val avatarLayer = rememberGraphicsLayer()
    val actionLayer = rememberGraphicsLayer()
    return remember(topBarLayer, avatarLayer, actionLayer) {
        CoverTopBarOverlay(
            layer = topBarLayer,
            avatar = CoverOverlayPart(avatarLayer),
            action = CoverOverlayPart(actionLayer),
        )
    }
}

/** 仅在查看当前主页封面期间按需录制顶栏图层，平时零离屏绘制开销。 */
fun Modifier.recordCoverTopBar(
    overlay: CoverTopBarOverlay,
    active: () -> Boolean,
): Modifier = recordCoverOverlayPart(
    part = overlay.topBar,
    overlay = overlay,
    active = active,
    onCaptured = { overlay.hasContent = true },
)

/** 按需录制跨界头像或封面胶囊等前景元素及其根坐标，供看图页退场期间原位绘在封面之上。 */
fun Modifier.recordCoverOverlayPart(
    part: CoverOverlayPart,
    overlay: CoverTopBarOverlay,
    active: () -> Boolean,
    onCaptured: (() -> Unit)? = null,
): Modifier = onGloballyPositioned { coords ->
    part.rootOffset = coords.positionInRoot()
}.drawWithContent {
    val tick = overlay.captureTick
    val isActive = active()
    val needCapture = shouldRecordCoverOverlayPart(
        captureTick = tick,
        lastCapturedTick = part.lastCapturedTick,
        active = isActive,
        hasContent = part.hasContent,
    )
    if (needCapture && !part.layer.isReleased) {
        val currentSize = IntSize(size.width.roundToInt(), size.height.roundToInt())
        if (currentSize.width > 0 && currentSize.height > 0) {
            part.layer.record(size = currentSize) {
                this@drawWithContent.drawContent()
            }
            part.hasContent = true
            part.lastCapturedTick = tick
            onCaptured?.invoke()
            drawLayer(part.layer)
            return@drawWithContent
        }
    }
    // 封面隐藏期间保持首帧采到真实封面混色的快照，避免重复录制占位灰底导致按钮泛白闪变。
    if (isActive && part.hasContent && !part.layer.isReleased) {
        drawLayer(part.layer)
        return@drawWithContent
    }
    drawContent()
}

/**
 * A thumbnail as the viewer sees it: where it sits in the viewer's own coordinates, how round its
 * corners are, the picture's true aspect ratio when the feed knows it, and the address the feed
 * itself drew — so the viewer can put that same already-decoded image on screen for the first
 * frame instead of an empty frame.
 */
internal class ThumbBounds(
    val rect: Rect,
    val cornerRadius: Float,
    val aspect: Float?,
    val model: String?,
    val topBarOverlay: CoverTopBarOverlay? = null,
)

internal class ThumbSlot {
    var coordinates: LayoutCoordinates? = null
    var cornerRadius: Dp = 0.dp
    var aspect: Float? = null
    var model: String? = null
    var cacheKey: MemoryCache.Key? = null
    var topBarOverlay: CoverTopBarOverlay? = null
}

/** 缩略图左下角实况标记的直径。 */
internal val LiveBadgeSize = 17.dp

/** 宽高比低于此值时视为竖向长图（缩略图与看图页均以顶部对齐裁切）。 */
internal const val LongImageAspect = 9f / 22f

internal fun isLongImageAspect(aspect: Float?): Boolean =
    aspect != null && aspect > 0f && aspect < LongImageAspect

/**
 * Where the thumbnails on screen sit, by picture URL, so the viewer can grow out of the one that
 * was tapped and shrink back into the one it ends on. Keyed by URL rather than by route argument
 * because a feed can show the same picture in several places and the viewer only knows its URLs.
 */
@Stable
class ImageOrigins {
    // 同一张图可能在列表页、详情页、评论浮层同时挂载，按栈保留所有活跃槽位；
    // 顶层页面退场注销自己的槽位后，下层页面原有缩略图位置会自动恢复生效。
    private val slots = HashMap<String, MutableList<ThumbSlot>>()
    private val fallbackSlots = HashMap<String, ThumbSlot>()
    private val cacheKeys = HashMap<String, MemoryCache.Key>()
    private val highResCacheKeys = HashMap<String, MemoryCache.Key>()
    private var viewingOwner: Any? = null

    /**
     * 看图页此刻正在显示的那张图，没有打开看图页时为空。
     *
     * 看图页是一整块照片落在缩略图上的，退场一路盖着那一格，直到最后一帧才整层撤掉，所以画在
     * 它上面的角标得等这一页走了再淡回来。只有这一张会这样，别的缩略图不受影响。
     */
    var viewing by mutableStateOf<String?>(null)

    fun beginViewing(owner: Any, url: String?) {
        viewingOwner = owner
        viewing = url
    }

    fun endViewing(owner: Any) {
        if (viewingOwner === owner) {
            viewing?.let { fallbackSlots.remove(it) }
            viewingOwner = null
            viewing = null
        }
    }

    private fun activeSlotOf(url: String): ThumbSlot? {
        val list = slots[url]
        return list?.lastOrNull { it.coordinates?.isAttached == true }
            ?: fallbackSlots[url]?.takeIf { it.coordinates?.isAttached == true }
            ?: list?.lastOrNull()
    }

    internal fun putFallback(
        url: String,
        coordinates: LayoutCoordinates?,
        cornerRadius: Dp,
        aspect: Float? = null,
        model: String? = null,
    ) {
        if (url.isBlank() || coordinates == null || !coordinates.isAttached) return
        fallbackSlots[url] = ThumbSlot().apply {
            this.coordinates = coordinates
            this.cornerRadius = cornerRadius
            this.aspect = aspect
            this.model = model
        }
    }

    internal fun put(url: String, slot: ThumbSlot) {
        val list = slots.getOrPut(url) { mutableListOf() }
        if (list.lastOrNull() !== slot) {
            list.remove(slot)
            list.add(slot)
        }
        cacheKeys[url]?.let { if (slot.cacheKey == null) slot.cacheKey = it }
    }

    internal fun putCacheKey(url: String, key: MemoryCache.Key?) {
        if (key != null) {
            cacheKeys[url] = key
            slots[url]?.forEach { slot -> slot.cacheKey = key }
        }
    }

    internal fun putHighResCacheKey(targetUrl: String, key: MemoryCache.Key?) {
        if (key != null) {
            highResCacheKeys[targetUrl] = key
        }
    }

    internal fun highResCacheKeyOf(targetUrl: String): MemoryCache.Key? = highResCacheKeys[targetUrl]

    internal fun remove(url: String, slot: ThumbSlot) {
        val list = slots[url] ?: return
        list.remove(slot)
        if (list.isEmpty()) slots.remove(url)
    }

    /** The address the feed drew for [url], so the viewer can reuse that decoded image. */
    internal fun modelOf(url: String): String? = activeSlotOf(url)?.model

    /** 卡片登记的真实宽高比，未携带尺寸字段时可先于大图解码对齐容器大小。 */
    internal fun aspectOf(url: String): Float? = activeSlotOf(url)?.aspect

    /** Memory cache key of the decoded thumbnail for [url], for synchronous first-frame painting. */
    internal fun cacheKeyOf(url: String): MemoryCache.Key? = activeSlotOf(url)?.cacheKey ?: cacheKeys[url]

    /** 返回当前图片关联的主页封面前景快照，供看图页首帧组合阶段直接挂载覆盖层。 */
    internal fun topBarOverlayOf(url: String): CoverTopBarOverlay? = activeSlotOf(url)?.topBarOverlay

    /** Read live, so a closing viewer shrinks into where the thumbnail is now. */
    internal fun boundsOf(url: String, host: LayoutCoordinates, density: Float): ThumbBounds? {
        val slot = activeSlotOf(url) ?: return null
        val coordinates = slot.coordinates?.takeIf { it.isAttached } ?: return null
        if (!host.isAttached) return null
        val rect = host.localBoundingBoxOf(coordinates, clipBounds = false)
        if (rect.width <= 0f || rect.height <= 0f) return null
        // A circle asks for more radius than fits; the shorter side's half is as round as it gets.
        val radius = (slot.cornerRadius.value * density)
            .coerceAtMost(minOf(rect.width, rect.height) / 2f)
        return ThumbBounds(rect, radius, slot.aspect, slot.model, slot.topBarOverlay)
    }

    /** 根坐标下的未裁切缩略图矩形，用于超高卡片避让顶/底栏时精准定位当前图片。 */
    internal fun rootBoundsOf(url: String): Rect? {
        val slot = activeSlotOf(url) ?: return null
        val coordinates = slot.coordinates?.takeIf { it.isAttached } ?: return null
        if (coordinates.size.width <= 0 || coordinates.size.height <= 0) return null
        return Rect(
            coordinates.localToRoot(Offset.Zero),
            Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat()),
        )
    }
}

val LocalImageOrigins = staticCompositionLocalOf { ImageOrigins() }

/**
 * Marks this element as the thumbnail of [url]: tapping it opens the viewer, which grows out of it.
 *
 * [aspect] is the picture's own width over height when the feed already knows it — the viewer needs
 * it on the very first frame to reproduce the thumbnail's centre crop, before the full picture has
 * decoded. [model] is whatever the element actually draws, so the viewer can show that image while
 * the full one loads.
 */
@Composable
fun Modifier.imageOrigin(
    url: String,
    cornerRadius: Dp,
    aspect: Float? = null,
    model: String? = null,
    topBarOverlay: CoverTopBarOverlay? = null,
): Modifier {
    val origins = LocalImageOrigins.current
    val slot = remember(url) { ThumbSlot() }
    SideEffect {
        slot.cornerRadius = cornerRadius
        slot.aspect = aspect
        slot.model = model
        slot.topBarOverlay = topBarOverlay
    }
    DisposableEffect(origins, url, slot) { onDispose { origins.remove(url, slot) } }
    return this
        .onPlaced {
            slot.coordinates = it
            origins.put(url, slot)
        }
        // 看图页正在展示或拖拽这张图时隐藏底层原图，避免半透明背景透出两张一样的图。
        // 封面图在本次打开首帧先保持可见，让顶栏/封面按钮玻璃模糊先采到真实封面颜色后再隐藏。
        .graphicsLayer {
            val hide = shouldHideOriginImage(
                isViewing = origins.viewing == url,
                hasCoverOverlay = topBarOverlay != null,
                captureRequested = topBarOverlay != null && topBarOverlay.captureTick > 0,
                topBarCapturedForCurrentTick = topBarOverlay?.isTopBarCapturedForCurrentTick() == true,
            )
            alpha = if (hide) 0f else 1f
        }
}
