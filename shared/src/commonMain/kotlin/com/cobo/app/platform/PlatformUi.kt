package com.cobo.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * 供 iOS 双侧边缘返回手势与页内返回处理器协作的返回分发器。
 * 页内浮层（搜索面板、评论详情、弹窗、WebView 后退等）通过 [PlatformBackHandler] 注册；
 * 手势触发时按 LIFO 优先交给栈顶页面内已启用的处理器，未消费时再驱动路由栈跟手返回。
 */
class BackDispatcher {
    private class Entry(
        val isEnabled: () -> Boolean,
        val onBack: () -> Unit,
    )

    private val entries = mutableStateListOf<Entry>()

    fun register(isEnabled: () -> Boolean, onBack: () -> Unit): () -> Unit {
        val entry = Entry(isEnabled, onBack)
        entries += entry
        return { entries.remove(entry) }
    }

    fun hasEnabledHandler(): Boolean = entries.any { it.isEnabled() }

    fun dispatch(): Boolean {
        for (i in entries.lastIndex downTo 0) {
            val entry = entries[i]
            if (entry.isEnabled()) {
                entry.onBack()
                return true
            }
        }
        return false
    }
}

val LocalBackDispatcher = staticCompositionLocalOf<BackDispatcher?> { null }

/** 当前组合子树是否处于导航栈顶路由；非栈顶页注册的 [PlatformBackHandler] 不拦截栈顶手势。 */
val LocalBackRouteIsTop = compositionLocalOf { true }

enum class PlatformOrientation {
    Portrait,
    Landscape,
    LandscapeLeft,
    LandscapeRight,

    /** 跟随设备重力感应自动横竖屏，忽略系统「自动旋转」开关。 */
    Sensor,
    Unspecified,
}

data class PickedMedia(
    val id: String,
    val fileName: String,
    val mime: String,
    val bytes: ByteArray,
    val isVideo: Boolean = false,
    val liveVideoBytes: ByteArray? = null,
    val liveVideoMime: String = "video/quicktime",
    val liveVideoFileName: String? = null,
)

data class ExternalAppTarget(
    val url: String,
    val scheme: String,
    val appName: String = "",
    val packageName: String = "",
    val fallbackUrl: String? = null,
    val isInstalled: Boolean = false,
)

expect fun copyToClipboard(text: String, label: String = "")
expect fun openExternalUrl(url: String)
expect fun inspectExternalAppLink(url: String): ExternalAppTarget?
expect fun launchExternalAppLink(url: String): Boolean
expect fun launchOfficialWeiboScheme(url: String): Boolean
expect fun shareText(text: String, title: String = "")
expect fun shareImageBytes(bytes: ByteArray, fileName: String, mime: String = "image/jpeg")

private val UnsafeShareFileNameChars = Regex("""[:*?"<>|\u0000-\u001F]""")

internal fun imageExtensionForMime(mime: String): String =
    when (mime.substringBefore(';').trim().lowercase()) {
        "image/png" -> "png"
        "image/gif" -> "gif"
        "image/webp" -> "webp"
        "image/heic", "image/heif" -> "heic"
        "image/jpeg", "image/jpg" -> "jpg"
        else -> "jpg"
    }

internal fun sanitizeShareImageFileName(
    fileName: String,
    mime: String,
    fallbackTimeMs: Long = currentTimeMillis(),
): String {
    val ext = imageExtensionForMime(mime)
    val base = fileName
        .replace('\\', '/')
        .substringAfterLast('/')
        .replace(UnsafeShareFileNameChars, "_")
        .trim()
    if (base.isBlank() || base == "." || base == "..") {
        return "cobo_share_${fallbackTimeMs}.$ext"
    }
    return if (base.lastIndexOf('.') > 0) base else "$base.$ext"
}

internal fun pruneExpiredFiles(
    dir: PlatformFile,
    maxAgeMs: Long = 3_600_000L,
    nowMs: Long = currentTimeMillis(),
) {
    val cutoff = nowMs - maxAgeMs
    dir.listFiles().forEach { child ->
        val modified = child.lastModified()
        if (modified in 1L..cutoff) {
            child.delete()
        }
    }
}

expect fun generateQrCodeBitmap(content: String, sizePx: Int): ImageBitmap?
expect fun loadAppIconBitmap(darkTheme: Boolean): ImageBitmap?
expect fun decodeImageBitmap(bytes: ByteArray): ImageBitmap?
expect fun decodeBoundedImageBitmap(bytes: ByteArray, maxDimensionPx: Int): ImageBitmap?
expect fun blurWallpaperBitmap(bitmap: ImageBitmap, blurDp: Float, maxDimensionPx: Int): ImageBitmap?
expect fun coilImageToImageBitmap(image: coil3.Image): ImageBitmap?
expect fun encodeImageBitmapToPng(bitmap: ImageBitmap): ByteArray?
expect fun decodeImageDimensions(bytes: ByteArray): Pair<Int, Int>?
expect fun cropAndEncodeJpeg(
    bytes: ByteArray,
    leftFrac: Float,
    topFrac: Float,
    sizeFrac: Float,
    outputPx: Int,
    quality: Int = 92,
): ByteArray?

data class SavedChatFile(
    val localRef: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
)

expect suspend fun saveImageBytesToGallery(bytes: ByteArray, fileName: String, mime: String = "image/jpeg"): Result<Unit>
expect suspend fun saveVideoBytesToGallery(bytes: ByteArray, fileName: String): Result<Unit>
expect suspend fun saveLivePhotoToGallery(imageBytes: ByteArray, videoBytes: ByteArray): Result<Unit>
expect suspend fun saveChatFileToDownloads(
    url: String,
    headers: Map<String, String> = emptyMap(),
    suggestedFileName: String = "",
    mimeType: String = "application/octet-stream",
    onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> },
): Result<SavedChatFile>
expect fun openSavedChatFile(file: SavedChatFile): Result<Unit>

@Composable
expect fun rememberPhotoPicker(
    maxSelection: Int = 1,
    includeVideo: Boolean = false,
    onPicked: (List<PickedMedia>) -> Unit,
): () -> Unit

@Composable
expect fun rememberJsonExportLauncher(
    onResult: (Result<String>?) -> Unit,
): (suggestedFileName: String, content: String, summaryLabel: String) -> Unit

@Composable
expect fun rememberJsonImportLauncher(
    maxBytes: Long,
    onResult: (Result<String>?) -> Unit,
): () -> Unit

expect fun setScreenOrientation(orientation: PlatformOrientation)
internal expect val supportsAppDrivenSeamlessRotation: Boolean
internal expect val prefersExplicitTiltOrientation: Boolean
internal expect fun landscapeOrientationForSide(side: Int): PlatformOrientation
internal expect fun currentWindowLandscapeSide(): Int?

@Composable
internal expect fun rememberLiveWindowLandscapeSide(): Int?

@Composable
internal expect fun rememberDeviceOrientationSide(
    enabled: Boolean,
    requireMatchedSideBeforeFlip: Boolean = false,
    lockedLandscapeSide: Int? = null,
): Int

@Composable
internal expect fun VideoWindowRotationEffect()

internal expect fun setVideoRotateControlsBridge(enabled: Boolean)
expect fun setSystemBarsVisible(visible: Boolean)
expect fun setStatusBarDarkIcons(darkIcons: Boolean?)
internal expect fun platformSystemBarsApplier(): io.github.suqi8.coui.kmp.utils.CouiSystemBarsApplier?
expect fun keepScreenOn(enabled: Boolean)
expect fun readScreenBrightness(): Float
expect fun writeScreenBrightness(value: Float)
expect fun readSystemVolume(): Float
expect fun writeSystemVolume(value: Float)

@Composable
expect fun PlatformBackHandler(
    enabled: Boolean = true,
    onBack: () -> Unit,
)

expect suspend fun platformDeviceCoords(): Pair<Double, Double>?
@Composable
expect fun rememberLocationPermissionRequester(onResult: (Boolean) -> Unit): () -> Unit
expect fun hasLocationPermission(): Boolean

expect fun hsvToArgb(hue: Float, saturation: Float, value: Float): Int

@Composable
expect fun Modifier.platformCausticLight(): Modifier

expect fun defaultWebUserAgent(): String

expect object WebCookieBridge {
    fun inject(cookies: Map<String, String>)
    fun plant(cookies: Map<String, String>)
    fun readDomains(): Map<String, String>
    fun clearAll(onDone: (() -> Unit)? = null)
    fun updateCachedDomains(domains: Map<String, String>)
}

expect class PlatformWebViewHandle {
    val canGoBack: Boolean
    val currentUrl: String
    fun goBack()
    fun reload()
    fun loadUrl(url: String)
    fun evaluateJavaScript(script: String)
}

@Composable
expect fun PlatformWeiboWebView(
    url: String,
    modifier: Modifier = Modifier,
    useSessionCookie: Boolean = true,
    clearCookies: Boolean = false,
    userAgent: String,
    initialCookies: Map<String, String> = emptyMap(),
    onCreated: (PlatformWebViewHandle) -> Unit = {},
    onBackAvailable: (Boolean) -> Unit = {},
    onUrlLoading: (PlatformWebViewHandle, String) -> Boolean = { _, _ -> false },
    onCustomScheme: (String) -> Boolean = { false },
    onPageStarted: (PlatformWebViewHandle, String) -> Unit = { _, _ -> },
    onPageCommitVisible: (PlatformWebViewHandle, String) -> Unit = { _, _ -> },
    onProgressChanged: (PlatformWebViewHandle, Int) -> Unit = { _, _ -> },
    onPageFinished: (String) -> Unit = {},
    onCloseWindow: () -> Unit = {},
    onConsoleMessage: (String) -> Unit = {},
    onReceivedError: (String, Int, String) -> Unit = { _, _, _ -> },
    onJsBridgeAlt: ((String) -> Unit)? = null,
    onTitleChanged: (String) -> Unit = {},
    onCustomSchemeGesture: ((String, Boolean) -> Boolean)? = null,
)

@Immutable
data class ScreenCornerRadiiDp(
    val topLeft: Float = 0f,
    val topRight: Float = 0f,
    val bottomLeft: Float = 0f,
    val bottomRight: Float = 0f,
)

@Immutable
data class CutoutRectDp(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

@Immutable
data class VideoChromeInsets(
    val topBarLeft: Dp,
    val topBarTop: Dp,
    val topBarRight: Dp,
    val bottomBarLeft: Dp,
    val bottomBarRight: Dp,
    val bottomBarBottom: Dp,
)

private const val VideoPortraitHorizontalBaseDp = 16f
private const val VideoLandscapeHorizontalMinDp = 20f
private const val VideoTopBarBandHeightDp = 44f
private const val VideoPortraitBottomBarBandHeightDp = 112f
private const val VideoLandscapeBottomBarBandHeightDp = 76f
private const val VideoBezelCornerBufferDp = 8f

internal fun cornerHorizontalClearanceDp(
    cornerRadiusDp: Float,
    verticalOffsetDp: Float,
    bezelBufferDp: Float = VideoBezelCornerBufferDp,
): Float {
    if (cornerRadiusDp <= 0f) return 0f
    val dy = cornerRadiusDp - verticalOffsetDp
    if (dy <= 0f) return 0f
    val rSafe = (cornerRadiusDp - bezelBufferDp).coerceAtLeast(0f)
    val dx = if (dy >= rSafe) 0f else sqrt(rSafe * rSafe - dy * dy)
    return (cornerRadiusDp - dx).coerceAtLeast(0f)
}

/**
 * 计算视频播放页顶栏与底栏的内边距：
 * 1) 结合硬件屏幕四角圆角半径与上下边距，保证四个角的按钮都不会贴近或被圆角裁切；
 * 2) 仅对与顶栏或底栏纵向范围真实相交的挖孔/灵动岛施加避让，横屏居中挖孔/灵动岛不再把整列推空。
 */
internal fun resolveVideoChromeInsets(
    isLandscape: Boolean,
    screenWidthDp: Float,
    screenHeightDp: Float,
    statusBarTopDp: Float,
    navBarBottomDp: Float,
    navBarLeftDp: Float = 0f,
    navBarRightDp: Float = 0f,
    cornerRadii: ScreenCornerRadiiDp = ScreenCornerRadiiDp(),
    cutouts: List<CutoutRectDp> = emptyList(),
): VideoChromeInsets {
    val maxCorner = maxOf(
        cornerRadii.topLeft,
        cornerRadii.topRight,
        cornerRadii.bottomLeft,
        cornerRadii.bottomRight,
    )
    val concentricLandscapeMinV = if (isLandscape && maxCorner >= 36f) {
        (maxCorner * 0.36f).coerceIn(18f, 22f)
    } else {
        0f
    }
    var topBarTop = if (isLandscape) maxOf(statusBarTopDp, 14f, concentricLandscapeMinV) else max(statusBarTopDp, 12f) + 8f
    val bottomBarBottom = maxOf(navBarBottomDp, if (isLandscape) max(16f, concentricLandscapeMinV) else 14f)

    val tlClear = cornerHorizontalClearanceDp(cornerRadii.topLeft, topBarTop)
    val trClear = cornerHorizontalClearanceDp(cornerRadii.topRight, topBarTop)
    val blClear = cornerHorizontalClearanceDp(cornerRadii.bottomLeft, bottomBarBottom)
    val brClear = cornerHorizontalClearanceDp(cornerRadii.bottomRight, bottomBarBottom)

    var topLeft: Float
    var topRight: Float
    var bottomLeft: Float
    var bottomRight: Float
    if (isLandscape) {
        val symmetricH = maxOf(VideoLandscapeHorizontalMinDp, tlClear, trClear, blClear, brClear)
        topLeft = max(symmetricH, navBarLeftDp)
        topRight = max(symmetricH, navBarRightDp)
        bottomLeft = max(symmetricH, navBarLeftDp)
        bottomRight = max(symmetricH, navBarRightDp)
    } else {
        val portraitTopH = maxOf(VideoPortraitHorizontalBaseDp, tlClear, trClear)
        val portraitBottomH = maxOf(VideoPortraitHorizontalBaseDp, blClear, brClear)
        topLeft = max(portraitTopH, navBarLeftDp)
        topRight = max(portraitTopH, navBarRightDp)
        bottomLeft = max(portraitBottomH, navBarLeftDp)
        bottomRight = max(portraitBottomH, navBarRightDp)
    }

    val topBandStart = topBarTop
    val topBandEnd = topBarTop + VideoTopBarBandHeightDp
    val bottomBandHeight = if (isLandscape) VideoLandscapeBottomBarBandHeightDp else VideoPortraitBottomBarBandHeightDp
    val bottomBandEnd = (screenHeightDp - bottomBarBottom).coerceAtLeast(0f)
    val bottomBandStart = (bottomBandEnd - bottomBandHeight).coerceAtLeast(0f)

    for (cutout in cutouts) {
        if (cutout.right <= cutout.left || cutout.bottom <= cutout.top) continue
        if (cutout.bottom > topBandStart && cutout.top < topBandEnd) {
            when {
                cutout.left <= screenWidthDp * 0.25f && cutout.right < screenWidthDp * 0.6f -> {
                    topLeft = max(topLeft, cutout.right + 8f)
                }
                cutout.right >= screenWidthDp * 0.75f && cutout.left > screenWidthDp * 0.4f -> {
                    topRight = max(topRight, (screenWidthDp - cutout.left) + 8f)
                }
                else -> {
                    topBarTop = max(topBarTop, cutout.bottom + 6f)
                }
            }
        }
        if (cutout.bottom > bottomBandStart && cutout.top < bottomBandEnd) {
            when {
                cutout.left <= screenWidthDp * 0.25f && cutout.right < screenWidthDp * 0.6f -> {
                    bottomLeft = max(bottomLeft, cutout.right + 8f)
                }
                cutout.right >= screenWidthDp * 0.75f && cutout.left > screenWidthDp * 0.4f -> {
                    bottomRight = max(bottomRight, (screenWidthDp - cutout.left) + 8f)
                }
            }
        }
    }

    return VideoChromeInsets(
        topBarLeft = topLeft.dp,
        topBarTop = topBarTop.dp,
        topBarRight = topRight.dp,
        bottomBarLeft = bottomLeft.dp,
        bottomBarRight = bottomRight.dp,
        bottomBarBottom = bottomBarBottom.dp,
    )
}

@Immutable
data class SafeAreaInsetsDp(
    val left: Dp = 0.dp,
    val top: Dp = 0.dp,
    val right: Dp = 0.dp,
    val bottom: Dp = 0.dp,
)

enum class VerticalBarEdge { None, Leading, Trailing }

@Immutable
data class ReservedRectDp(
    val left: Dp,
    val top: Dp,
    val right: Dp,
    val bottom: Dp,
    val active: Boolean = true,
)

@Immutable
data class DuoWindowGeometry(
    val safeArea: SafeAreaInsetsDp = SafeAreaInsetsDp(),
    val verticalBarEdge: VerticalBarEdge = VerticalBarEdge.None,
    val occlusions: List<ReservedRectDp> = emptyList(),
    val divisions: List<ReservedRectDp> = emptyList(),
    val cornerRadii: ScreenCornerRadiiDp = ScreenCornerRadiiDp(),
)

@Immutable
data class ExpandedInlineHeaderSpec(
    val topPadding: Dp,
    val rowHeight: Dp,
    val leftClearance: Dp,
    val rightClearance: Dp,
) {
    val totalHeight: Dp get() = topPadding + rowHeight
}

/**
 * 将全窗内联顶栏的左右遮挡留白裁剪到指定水平分栏（如双栏左栏与右栏各自避让物理状态环）。
 */
internal fun ExpandedInlineHeaderSpec.scopedToHorizontalPane(
    windowWidthDp: Float,
    paneStartDp: Float,
    paneEndDp: Float,
): ExpandedInlineHeaderSpec {
    val scopedLeft = (leftClearance.value - paneStartDp).coerceAtLeast(0f)
    val scopedRight = (rightClearance.value - (windowWidthDp - paneEndDp)).coerceAtLeast(0f)
    return copy(
        leftClearance = scopedLeft.dp,
        rightClearance = scopedRight.dp,
    )
}

/** 解析来自 iOS 桥接的 `"l,t,r,b,a;..."` 保留区域列表。 */
internal fun parseReservedRects(encoded: String): List<ReservedRectDp> {
    if (encoded.isBlank()) return emptyList()
    return encoded.split(';').mapNotNull { entry ->
        val parts = entry.split(',')
        if (parts.size < 4) return@mapNotNull null
        val l = parts[0].toFloatOrNull() ?: return@mapNotNull null
        val t = parts[1].toFloatOrNull() ?: return@mapNotNull null
        val r = parts[2].toFloatOrNull() ?: return@mapNotNull null
        val b = parts[3].toFloatOrNull() ?: return@mapNotNull null
        if (r <= l || b <= t) return@mapNotNull null
        val active = parts.getOrNull(4)?.let { it != "0" } ?: true
        ReservedRectDp(l.dp, t.dp, r.dp, b.dp, active)
    }
}

/**
 * 解析侧边垂直系统栏方向（如 iPhone Duo 折叠态与展开横屏态）。
 * 常规 iPhone（竖屏左右为 0、横屏左右对称且 verticalBarEdge 为 None）与 iPad 始终返回 [VerticalBarEdge.None]，零影响。
 */
internal fun resolveEffectiveVerticalBarEdge(
    isLandscape: Boolean,
    geometry: DuoWindowGeometry,
): VerticalBarEdge {
    val left = geometry.safeArea.left.value
    val right = geometry.safeArea.right.value
    val maxSide = maxOf(left, right)
    val diff = abs(left - right)
    // 只有真正存在不对称侧边安全区时才启用垂直栏（防止常规 iPhone 横屏对称灵动岛或无侧栏设备误触发）。
    if (maxSide < 24f || diff < 16f) return VerticalBarEdge.None
    if (isLandscape) {
        return when (geometry.verticalBarEdge) {
            VerticalBarEdge.Leading, VerticalBarEdge.Trailing -> geometry.verticalBarEdge
            VerticalBarEdge.None -> VerticalBarEdge.None
        }
    }
    return when (geometry.verticalBarEdge) {
        VerticalBarEdge.Leading, VerticalBarEdge.Trailing -> geometry.verticalBarEdge
        VerticalBarEdge.None -> if (right >= left) VerticalBarEdge.Trailing else VerticalBarEdge.Leading
    }
}

/**
 * 仅在折叠态外屏（如 iPhone Duo 外屏 466×678 pt，短边 < 550dp 且存在不对称侧边遮挡区）
 * 返回图片/视频顶栏右上/左上需要避让物理挖孔/状态环的 (leftDp, rightDp)；
 * 内屏展开态（短边 >= 550dp）与常规 iPhone/iPad 一律返回 (0f, 0f)（C1）。
 */
internal fun resolveOuterScreenMediaTopCornerClearance(
    screenWidthDp: Float,
    screenHeightDp: Float,
    geometry: DuoWindowGeometry,
): Pair<Float, Float> {
    val shortSide = minOf(screenWidthDp, screenHeightDp)
    if (shortSide >= 550f) return 0f to 0f
    val left = geometry.safeArea.left.value
    val right = geometry.safeArea.right.value
    val maxSide = maxOf(left, right)
    val diff = abs(left - right)
    if (maxSide < 24f || diff < 16f) return 0f to 0f
    return left.coerceAtLeast(0f) to right.coerceAtLeast(0f)
}

/**
 * 解析折叠态垂直栏顶部的系统保留区高度（相机/时间/电池环下方起点）。
 */
internal fun resolveVerticalRailTopOffset(
    edge: VerticalBarEdge,
    windowWidthDp: Float,
    geometry: DuoWindowGeometry,
): Dp {
    val activeSideOcclusions = geometry.occlusions.filter { occ ->
        if (!occ.active) return@filter false
        if (edge == VerticalBarEdge.Trailing) {
            occ.right.value >= windowWidthDp - 96f && occ.top.value < 220f
        } else {
            occ.left.value <= 96f && occ.top.value < 220f
        }
    }
    val fallbackBottom = if (windowWidthDp >= 600f) 118f else 174f
    val maxBottom = activeSideOcclusions.maxOfOrNull { it.bottom.value } ?: fallbackBottom
    // 系统 occlusion 下沿自带透明留白（外屏信号环底 150.3pt vs occlusion 底 174pt；
    // 内屏信号环底 97.7pt 且上方无挖孔），扣除留白并封顶使首个按钮与信号环间距同按钮间 10dp 一致（C1）。
    return if (windowWidthDp >= 600f) {
        (maxBottom - 10f).coerceIn(106f, 112f).dp
    } else {
        (maxBottom - 14f).coerceIn(96f, 220f).dp
    }
}

/**
 * 计算折叠态垂直栏内容相对侧栏几何中线的水平偏移 (Dp, 物理屏幕坐标)，
 * 使其精确对齐系统顶部相机/三合一信号环的真实中轴线（如 iPhone Duo 为 418.17pt vs 424.0pt）。
 * 若无更窄的活跃侧边遮挡区，则返回 0.dp 保持居中。
 */
internal fun resolveVerticalRailCenterOffsetX(
    edge: VerticalBarEdge,
    windowWidthDp: Float,
    railWidthDp: Float,
    geometry: DuoWindowGeometry,
): Dp {
    if (edge == VerticalBarEdge.None || railWidthDp <= 0f) return 0.dp
    val innerOcclusions = geometry.occlusions.filter { occ ->
        if (!occ.active) return@filter false
        val width = occ.right.value - occ.left.value
        val inTopBand = occ.top.value < 220f
        val onRailSide = if (edge == VerticalBarEdge.Trailing) {
            occ.left.value >= windowWidthDp - railWidthDp - 4f
        } else {
            occ.right.value <= railWidthDp + 4f
        }
        inTopBand && onRailSide && width in 8f..(railWidthDp - 8f)
    }
    val anchor = innerOcclusions.minByOrNull { it.right.value - it.left.value }
    if (anchor == null) {
        // 展开横屏态（如 iPhone Duo 内屏 951×669 pt）无前置挖孔窄遮挡区，但三合一信号环中心同样位于距外缘 48pt 处（42 - 48 = -6pt）（C1）。
        return if (railWidthDp >= 72f) {
            (if (edge == VerticalBarEdge.Trailing) -6f else 6f).dp
        } else {
            0.dp
        }
    }
    val targetCenter = (anchor.left.value + anchor.right.value) / 2f
    val railCenter = if (edge == VerticalBarEdge.Trailing) {
        windowWidthDp - railWidthDp / 2f
    } else {
        railWidthDp / 2f
    }
    return (targetCenter - railCenter).coerceIn(-16f, 16f).dp
}

/**
 * 返回折叠态侧栏顶部前置摄像头挖孔的水平中线 Y 坐标（Dp）；
 * 若当前窗口无窄挖孔遮挡（如展开态或常规 iPhone/iPad），返回 null（C1）。
 */
internal fun resolveVerticalRailCameraCenterY(
    edge: VerticalBarEdge,
    windowWidthDp: Float,
    railWidthDp: Float,
    geometry: DuoWindowGeometry,
): Dp? {
    if (edge == VerticalBarEdge.None || railWidthDp <= 0f) return null
    val innerOcclusions = geometry.occlusions.filter { occ ->
        if (!occ.active) return@filter false
        val width = occ.right.value - occ.left.value
        val inTopBand = occ.top.value < 120f
        val onRailSide = if (edge == VerticalBarEdge.Trailing) {
            occ.left.value >= windowWidthDp - railWidthDp - 4f
        } else {
            occ.right.value <= railWidthDp + 4f
        }
        inTopBand && onRailSide && width in 8f..(railWidthDp - 8f)
    }
    val anchor = innerOcclusions.minByOrNull { it.right.value - it.left.value } ?: return null
    return ((anchor.top.value + anchor.bottom.value) / 2f).dp
}

/**
 * 解析展开态（如 iPhone Duo 内屏 669×951 pt）内联顶栏几何：
 * 仅在竖屏、无垂直栏、`safeArea.top >= 68dp` 且存在严格位于左上或右上角的活跃 `.occlusion` 区域时生效。
 * 常规 iPhone（灵动岛居中且 top <= 62dp）与 iPad（top ~ 24dp）恒返回 `null`，保证零影响。
 */
internal fun resolveExpandedInlineHeader(
    isLandscape: Boolean,
    windowWidthDp: Float,
    geometry: DuoWindowGeometry,
): ExpandedInlineHeaderSpec? {
    if (isLandscape) return null
    if (resolveEffectiveVerticalBarEdge(isLandscape, geometry) != VerticalBarEdge.None) return null
    val safeTop = geometry.safeArea.top.value
    if (safeTop < 68f) return null

    // 仅认严格贴在单侧角落的活跃遮挡区（排除居中灵动岛）。
    val cornerOcc = geometry.occlusions.firstOrNull { occ ->
        if (!occ.active) return@firstOrNull false
        val inTopBand = occ.top.value < 56f && occ.bottom.value <= safeTop + 12f && occ.bottom.value > 20f
        val strictlyRight = occ.left.value >= windowWidthDp * 0.55f
        val strictlyLeft = occ.right.value <= windowWidthDp * 0.45f
        inTopBand && (strictlyRight || strictlyLeft)
    } ?: return null

    val rowHeight = 44f
    val topPad = (cornerOcc.top.value + (cornerOcc.bottom.value - cornerOcc.top.value - rowHeight) / 2f)
        .coerceIn(14f, (safeTop - 16f).coerceAtLeast(14f))
    val isRight = cornerOcc.left.value >= windowWidthDp * 0.55f
    val leftClear = if (!isRight) (cornerOcc.right.value + 12f) else 0f
    val rightClear = if (isRight) (windowWidthDp - cornerOcc.left.value + 12f) else 0f
    if (windowWidthDp - leftClear - rightClear < 260f) return null

    return ExpandedInlineHeaderSpec(
        topPadding = topPad.dp,
        rowHeight = rowHeight.dp,
        leftClearance = leftClear.dp,
        rightClearance = rightClear.dp,
    )
}

/**
 * 解析半折态（书本模式）垂直折痕 `.division` 的左右边界 (leftDp, rightDp)；
 * 平铺态或非折叠屏返回 `null`。
 */
internal fun resolveActiveDivisionGap(
    windowWidthDp: Float,
    geometry: DuoWindowGeometry,
): Pair<Float, Float>? {
    val div = geometry.divisions.firstOrNull { r ->
        r.active &&
            r.left.value > 120f &&
            r.right.value < windowWidthDp - 120f &&
            (r.bottom.value - r.top.value) > (r.right.value - r.left.value) * 2f
    } ?: return null
    return div.left.value to div.right.value
}

@Composable
expect fun rememberWindowSafeAreaInsets(): SafeAreaInsetsDp

@Composable
expect fun rememberDuoWindowGeometry(): DuoWindowGeometry

@Composable
expect fun rememberVideoChromeInsets(
    screenWidthDp: Float,
    screenHeightDp: Float,
    isLandscape: Boolean,
): VideoChromeInsets
