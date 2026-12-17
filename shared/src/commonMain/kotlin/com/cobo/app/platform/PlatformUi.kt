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
expect fun shareText(text: String, title: String = "")
expect fun shareImageBytes(bytes: ByteArray, fileName: String, mime: String = "image/jpeg")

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

expect suspend fun saveImageBytesToGallery(bytes: ByteArray, fileName: String, mime: String = "image/jpeg"): Result<Unit>
expect suspend fun saveVideoBytesToGallery(bytes: ByteArray, fileName: String): Result<Unit>
expect suspend fun saveLivePhotoToGallery(imageBytes: ByteArray, videoBytes: ByteArray): Result<Unit>

@Composable
expect fun rememberPhotoPicker(
    maxSelection: Int = 1,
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
internal expect fun rememberDeviceOrientationSide(enabled: Boolean): Int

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
    var topBarTop = if (isLandscape) maxOf(statusBarTopDp, 14f, concentricLandscapeMinV) else max(statusBarTopDp, 12f) + 6f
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

@Composable
expect fun rememberVideoChromeInsets(
    screenWidthDp: Float,
    screenHeightDp: Float,
    isLandscape: Boolean,
): VideoChromeInsets
