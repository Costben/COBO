package com.cobo.app.screen

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect as AndroidRect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.BitmapImage
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.cobo.app.data.Api
import com.cobo.app.data.CookieVault
import com.cobo.app.platform.AndroidPlatformHolder
import com.cobo.app.platform.PlatformFile
import com.cobo.app.platform.defaultWebUserAgent
import com.cobo.app.platform.keepScreenOn
import com.cobo.app.platform.openExternalUrl
import com.cobo.app.platform.parseUrlHost
import com.cobo.app.platform.sha256Hex
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.NavState
import com.cobo.app.ui.components.ExternalAppPromptDialog
import com.cobo.app.ui.components.cleanMobileChromeUserAgent
import com.cobo.app.ui.components.downloadMediaToFile
import com.cobo.app.ui.components.isStandardWebScheme
import com.cobo.app.ui.components.rememberExternalAppPromptHandler
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Download
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private const val RegionTilePx = 2048
private const val MaxCachedRegionTiles = 12
private const val AndroidLongImageAspect = 0.45f
private const val AndroidLongImageCacheMaxBytes = 64L * 1024L * 1024L

private data class TileKey(val col: Int, val row: Int, val sampleSize: Int)

private class AndroidTileLayerState(
    val decoder: AndroidRegionDecoderHolder,
    val sampleSize: Int,
    val tiles: SnapshotStateMap<TileKey, ImageBitmap> = mutableStateMapOf(),
)

private class AndroidTileLayerSnapshot(
    val tiles: Map<TileKey, ImageBitmap>,
)

private class AndroidRegionDecoderHolder(
    private val decoder: BitmapRegionDecoder,
) {
    private val mutex = Mutex()

    @Volatile
    private var closed = false

    @Volatile
    private var released = false

    suspend fun decodeRegion(rect: AndroidRect, sampleSize: Int): ImageBitmap? =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (closed) {
                    releaseIfClosedLocked()
                    return@withLock null
                }
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val bmp = runCatching { decoder.decodeRegion(rect, opts) }.getOrNull()
                releaseIfClosedLocked()
                bmp?.asImageBitmap()
            }
        }

    private fun releaseIfClosedLocked() {
        if (!closed || released) return
        released = true
        runCatching { decoder.recycle() }
    }

    fun close() {
        if (closed) return
        closed = true
        if (mutex.tryLock()) {
            try {
                releaseIfClosedLocked()
            } finally {
                mutex.unlock()
            }
        }
    }
}

private data class AndroidTileWindow(
    val visibleCols: IntRange,
    val visibleRows: IntRange,
    val prefetchCols: IntRange,
    val prefetchRows: IntRange,
)

private fun computeAndroidTileWindow(
    imgW: Int,
    imgH: Int,
    cols: Int,
    rows: Int,
    box: IntSize,
    scale: Float,
    offset: Offset,
    rest: ComposeSize,
): AndroidTileWindow {
    if (cols <= 0 || rows <= 0 || imgW <= 0 || imgH <= 0 || box.width <= 0 || box.height <= 0 || rest.width <= 0f || rest.height <= 0f || scale <= 0f) {
        return AndroidTileWindow(IntRange.EMPTY, IntRange.EMPTY, IntRange.EMPTY, IntRange.EMPTY)
    }
    val visLeft = ((0f - box.width / 2f - offset.x) / scale + rest.width / 2f).coerceIn(0f, rest.width)
    val visRight = ((box.width - box.width / 2f - offset.x) / scale + rest.width / 2f).coerceIn(0f, rest.width)
    val visTop = ((0f - box.height / 2f - offset.y) / scale + rest.height / 2f).coerceIn(0f, rest.height)
    val visBottom = ((box.height - box.height / 2f - offset.y) / scale + rest.height / 2f).coerceIn(0f, rest.height)
    val marginX = (box.width * 0.25f / scale).coerceAtLeast(0f)
    val marginY = (box.height * 0.5f / scale).coerceAtLeast(0f)

    fun toRange(startPx: Float, endPx: Float, totalPx: Float, count: Int, fullSrc: Int): IntRange {
        val last = count - 1
        val sSrc = ((startPx / totalPx) * fullSrc).toInt().coerceIn(0, fullSrc)
        val eSrc = ((endPx / totalPx) * fullSrc).toInt().coerceIn(sSrc, fullSrc)
        val start = floor(sSrc.toDouble() / RegionTilePx).toInt().coerceIn(0, last)
        val end = (ceil(eSrc.toDouble() / RegionTilePx).toInt() - 1).coerceIn(start, last)
        return start..end
    }

    return AndroidTileWindow(
        visibleCols = toRange(visLeft, visRight, rest.width, cols, imgW),
        visibleRows = toRange(visTop, visBottom, rest.height, rows, imgH),
        prefetchCols = toRange((visLeft - marginX).coerceIn(0f, rest.width), (visRight + marginX).coerceIn(0f, rest.width), rest.width, cols, imgW),
        prefetchRows = toRange((visTop - marginY).coerceIn(0f, rest.height), (visBottom + marginY).coerceIn(0f, rest.height), rest.height, rows, imgH),
    )
}

private fun isGifFile(file: File): Boolean = runCatching {
    val header = ByteArray(6)
    file.inputStream().use { if (it.read(header) < 6) return false }
    header[0] == 'G'.code.toByte() &&
        header[1] == 'I'.code.toByte() &&
        header[2] == 'F'.code.toByte() &&
        header[3] == '8'.code.toByte() &&
        (header[4] == '7'.code.toByte() || header[4] == '9'.code.toByte()) &&
        header[5] == 'a'.code.toByte()
}.getOrDefault(false)

private fun trimAndroidLongImageCache(dir: File, keepPath: String) {
    val files = dir.listFiles()?.filter { it.isFile && !it.name.endsWith(".tmp") } ?: return
    var total = files.sumOf { it.length() }
    if (total <= AndroidLongImageCacheMaxBytes) return
    files.filter { it.absolutePath != keepPath }
        .sortedBy { it.lastModified() }
        .forEach { file ->
            if (total <= AndroidLongImageCacheMaxBytes) return
            val len = file.length()
            if (file.delete()) total -= len
        }
}

internal actual suspend fun platformTopBandIsLight(
    url: String,
    screenWidthDp: Int,
    screenHeightDp: Int,
): Boolean = runCatching {
    val context = AndroidPlatformHolder.appContext ?: return false
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(72)
        .build()
    val sampled = ((context.imageLoader.execute(request) as? SuccessResult)?.image as? BitmapImage)
        ?.bitmap ?: return false
    val bitmap = if (sampled.config == Bitmap.Config.HARDWARE) {
        sampled.copy(Bitmap.Config.ARGB_8888, false) ?: return false
    } else {
        sampled
    }
    val width = bitmap.width
    val height = bitmap.height
    if (width <= 0 || height <= 0) return false
    val fit = minOf(screenWidthDp.toFloat() / width, screenHeightDp.toFloat() / height)
    val top = (screenHeightDp - height * fit) / 2f
    val band = screenHeightDp * 0.11f
    if (top >= band) return false
    val y0 = ((0f - top) / fit).toInt().coerceIn(0, height - 1)
    val y1 = ((band - top) / fit).toInt().coerceIn(0, height - 1)
    var sum = 0.0
    var count = 0
    for (y in y0..y1) {
        for (x in 0 until width) {
            val color = bitmap.getPixel(x, y)
            val r = (color shr 16) and 0xFF
            val g = (color shr 8) and 0xFF
            val b = color and 0xFF
            sum += (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
            count++
        }
    }
    count > 0 && sum / count > 0.62
}.getOrDefault(false)

/**
 * 超过 GPU 单张纹理上限（4096px）的超长图 / 超大图分块渲染层：
 * 用 [BitmapRegionDecoder] 仅按可视区解码 2048px 切片，避免 Coil 压缩变糊或爆纹理上限。
 */
@Composable
internal actual fun PlatformTiledLongImageOverlay(
    url: String,
    original: Boolean,
    screenWidthPx: Int,
    box: IntSize,
    scale: Float,
    offset: Offset,
    rest: ComposeSize,
    onAspect: (Float) -> Unit,
) {
    val context = LocalContext.current
    val currentBox by rememberUpdatedState(box)
    val currentScale by rememberUpdatedState(scale)
    val currentOffset by rememberUpdatedState(offset)
    val currentRest by rememberUpdatedState(rest)
    val currentOnAspect by rememberUpdatedState(onAspect)
    var cachedFile by remember(url) { mutableStateOf<File?>(null) }

    LaunchedEffect(url) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            val local = File(url.removePrefix("file://"))
            if (local.isFile && local.length() > 0L) cachedFile = local
            return@LaunchedEffect
        }
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "long_img").apply { mkdirs() }
            val dest = File(dir, "${sha256Hex(url)}.img")
            if (dest.isFile && dest.length() > 0L) {
                dest.setLastModified(System.currentTimeMillis())
                return@withContext dest
            }
            val tmp = File(dir, "${dest.name}.tmp")
            val fromDisk = runCatching {
                context.imageLoader.diskCache?.openSnapshot(url)?.use { snap ->
                    val src = snap.data.toFile()
                    if (src.isFile && src.length() > 0L) {
                        src.copyTo(tmp, overwrite = true)
                        tmp.length() > 0L
                    } else false
                } ?: false
            }.getOrDefault(false)
            if (fromDisk) {
                if (!tmp.renameTo(dest)) {
                    runCatching { tmp.copyTo(dest, overwrite = true) }
                    runCatching { tmp.delete() }
                }
                trimAndroidLongImageCache(dir, dest.absolutePath)
                return@withContext dest.takeIf { it.isFile && it.length() > 0L }
            }
            runCatching { tmp.delete() }
            val downloaded = downloadMediaToFile(url, PlatformFile(tmp.path))?.let { File(it.path) }
            if (downloaded != null && downloaded.isFile && downloaded.length() > 0L) {
                if (!downloaded.renameTo(dest)) {
                    runCatching { downloaded.copyTo(dest, overwrite = true) }
                    runCatching { downloaded.delete() }
                }
                trimAndroidLongImageCache(dir, dest.absolutePath)
                dest.takeIf { it.isFile && it.length() > 0L }
            } else {
                runCatching { tmp.delete() }
                null
            }
        }
        currentCoroutineContext().ensureActive()
        cachedFile = file
    }

    val file = cachedFile ?: return
    var bounds by remember(file) { mutableStateOf<Pair<Int, Int>?>(null) }
    LaunchedEffect(file) {
        val measured = withContext(Dispatchers.IO) {
            if (isGifFile(file)) return@withContext null
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, opts)
                if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
            }.getOrNull()
        }
        currentCoroutineContext().ensureActive()
        if (measured == null && url.startsWith("http") && !isGifFile(file)) {
            withContext(Dispatchers.IO) { runCatching { file.delete() } }
        }
        bounds = measured
        if (measured != null) {
            currentOnAspect(measured.first.toFloat() / measured.second.toFloat())
        }
    }

    val (imgW, imgH) = bounds ?: return
    val isLong = imgW.toFloat() / imgH < AndroidLongImageAspect
    val needsTiling = (imgH > 3072 || imgW > 4096) && (original || isLong)
    if (!needsTiling) return

    val sampleSize = remember(imgW, original, screenWidthPx) {
        if (original) {
            1
        } else {
            var s = 1
            val targetW = screenWidthPx.coerceAtLeast(1080)
            while (imgW / (s * 2) >= targetW) s *= 2
            s
        }
    }

    var decoderHolder by remember(file) { mutableStateOf<AndroidRegionDecoderHolder?>(null) }
    var activeLayer by remember(file) { mutableStateOf<AndroidTileLayerState?>(null) }
    var fallbackSnapshot by remember(file) { mutableStateOf<AndroidTileLayerSnapshot?>(null) }

    DisposableEffect(file) {
        onDispose {
            decoderHolder?.close()
            decoderHolder = null
            activeLayer = null
            fallbackSnapshot = null
        }
    }

    LaunchedEffect(file) {
        val dec = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    BitmapRegionDecoder.newInstance(file.absolutePath)
                } else {
                    @Suppress("DEPRECATION")
                    BitmapRegionDecoder.newInstance(file.absolutePath, false)
                }
            }.getOrNull()
        }
        if (dec != null) {
            val holder = AndroidRegionDecoderHolder(dec)
            try {
                currentCoroutineContext().ensureActive()
                decoderHolder = holder
            } catch (t: Throwable) {
                holder.close()
                throw t
            }
        }
    }

    val activeDecoder = decoderHolder ?: return
    LaunchedEffect(activeDecoder, sampleSize) {
        val existing = activeLayer
        if (existing != null && existing.decoder === activeDecoder && existing.sampleSize == sampleSize) {
            return@LaunchedEffect
        }
        if (existing != null && existing.tiles.isNotEmpty()) {
            fallbackSnapshot = AndroidTileLayerSnapshot(existing.tiles.toMap())
        }
        activeLayer = AndroidTileLayerState(decoder = activeDecoder, sampleSize = sampleSize)
    }

    val currentLayer = activeLayer ?: return
    val cols = (imgW + RegionTilePx - 1) / RegionTilePx
    val rows = (imgH + RegionTilePx - 1) / RegionTilePx

    LaunchedEffect(currentLayer, cols, rows) {
        snapshotFlow {
            computeAndroidTileWindow(
                imgW = imgW,
                imgH = imgH,
                cols = cols,
                rows = rows,
                box = currentBox,
                scale = currentScale,
                offset = currentOffset,
                rest = currentRest,
            )
        }
            .distinctUntilChanged()
            .collectLatest { window ->
                if (window.visibleCols.isEmpty() || window.visibleRows.isEmpty()) return@collectLatest
                val centerCol = (window.visibleCols.first + window.visibleCols.last) / 2f
                val centerRow = (window.visibleRows.first + window.visibleRows.last) / 2f
                fun dist(k: TileKey): Float = abs(k.row - centerRow) + abs(k.col - centerCol)

                val visibleKeys = buildList {
                    for (r in window.visibleRows) {
                        for (c in window.visibleCols) add(TileKey(c, r, currentLayer.sampleSize))
                    }
                }.sortedBy(::dist)

                val prefetchKeys = buildList {
                    for (r in window.prefetchRows) {
                        for (c in window.prefetchCols) {
                            if (r !in window.visibleRows || c !in window.visibleCols) {
                                add(TileKey(c, r, currentLayer.sampleSize))
                            }
                        }
                    }
                }.sortedBy(::dist)

                for (key in visibleKeys + prefetchKeys) {
                    if (!currentLayer.tiles.containsKey(key)) {
                        val sx0 = key.col * RegionTilePx
                        val sy0 = key.row * RegionTilePx
                        val sx1 = minOf(imgW, sx0 + RegionTilePx)
                        val sy1 = minOf(imgH, sy0 + RegionTilePx)
                        val decoded = currentLayer.decoder.decodeRegion(AndroidRect(sx0, sy0, sx1, sy1), key.sampleSize)
                        if (decoded != null) {
                            currentLayer.tiles[key] = decoded
                            if (currentLayer.tiles.size > MaxCachedRegionTiles) {
                                val candidates = currentLayer.tiles.keys
                                    .filter { it !in visibleKeys && it != key }
                                    .sortedByDescending { candidate ->
                                        val outsidePrefetch =
                                            if (candidate.row !in window.prefetchRows || candidate.col !in window.prefetchCols) 10_000f else 0f
                                        outsidePrefetch + dist(candidate)
                                    }
                                var overflow = currentLayer.tiles.size - MaxCachedRegionTiles
                                for (evict in candidates) {
                                    if (overflow <= 0) break
                                    currentLayer.tiles.remove(evict)
                                    overflow--
                                }
                            }
                        }
                    }
                    if (fallbackSnapshot != null && visibleKeys.all { currentLayer.tiles.containsKey(it) }) {
                        fallbackSnapshot = null
                    }
                }
                if (fallbackSnapshot != null && visibleKeys.all { currentLayer.tiles.containsKey(it) }) {
                    fallbackSnapshot = null
                }
            }
    }

    Canvas(Modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val aspect = imgW.toFloat() / imgH.toFloat()
        val fitScale = minOf(size.width / aspect, size.height)
        val fittedW = aspect * fitScale
        val fittedH = fitScale
        val left0 = (size.width - fittedW) / 2f
        val top0 = (size.height - fittedH) / 2f

        fun drawTileMap(map: Map<TileKey, ImageBitmap>) {
            map.forEach { (key, bmp) ->
                val sx0 = key.col * RegionTilePx
                val sy0 = key.row * RegionTilePx
                val sx1 = minOf(imgW, sx0 + RegionTilePx)
                val sy1 = minOf(imgH, sy0 + RegionTilePx)
                val dx0 = (left0 + sx0.toFloat() / imgW * fittedW).roundToInt()
                val dy0 = (top0 + sy0.toFloat() / imgH * fittedH).roundToInt()
                val dx1 = (left0 + sx1.toFloat() / imgW * fittedW).roundToInt()
                val dy1 = (top0 + sy1.toFloat() / imgH * fittedH).roundToInt()
                if (dx1 > dx0 && dy1 > dy0) {
                    drawImage(
                        image = bmp,
                        srcOffset = IntOffset.Zero,
                        srcSize = IntSize(bmp.width, bmp.height),
                        dstOffset = IntOffset(dx0, dy0),
                        dstSize = IntSize(dx1 - dx0, dy1 - dy0),
                        filterQuality = FilterQuality.Low,
                    )
                }
            }
        }

        fallbackSnapshot?.let { drawTileMap(it.tiles) }
        drawTileMap(currentLayer.tiles)
    }
}

private const val VideoSnifferJs = """
(function() {
  if (window.__coboSnifferInstalled) return;
  window.__coboSnifferInstalled = true;
  function report(u) {
    if (u && typeof u === 'string' && window.CoboVideoSniffer) {
      window.CoboVideoSniffer.onMediaUrl(u);
    }
  }
  function bindVideo(v) {
    if (!v || v.__coboBound) return;
    v.__coboBound = true;
    if (v.currentSrc) report(v.currentSrc);
    if (v.src) report(v.src);
    v.addEventListener('play', function() {
      if (v.currentSrc) report(v.currentSrc);
      if (window.CoboVideoSniffer) window.CoboVideoSniffer.onPlaybackState(true);
    });
    v.addEventListener('pause', function() {
      if (window.CoboVideoSniffer) window.CoboVideoSniffer.onPlaybackState(false);
    });
    v.addEventListener('ended', function() {
      if (window.CoboVideoSniffer) window.CoboVideoSniffer.onPlaybackState(false);
    });
  }
  document.querySelectorAll('video').forEach(bindVideo);
  new MutationObserver(function() {
    document.querySelectorAll('video').forEach(bindVideo);
  }).observe(document.documentElement, { childList: true, subtree: true });
})();
"""

@SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
@Composable
internal actual fun PlatformWebVideoPlayer(
    nav: NavState,
    pageUrl: String,
    title: String,
    onDownload: (String) -> Unit,
    onFlash: (String) -> Unit,
) {
    var sniffedMp4 by remember(pageUrl) { mutableStateOf<String?>(null) }
    var sniffedM3u8 by remember(pageUrl) { mutableStateOf<String?>(null) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var pageTitle by remember(pageUrl) { mutableStateOf(title.ifBlank { "视频" }) }
    var customView by remember { mutableStateOf<View?>(null) }
    var customCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var webVideoPlaying by remember(pageUrl) { mutableStateOf(false) }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val pendingPopups = remember { mutableListOf<WebView>() }
    val appPrompt = rememberExternalAppPromptHandler(
        onLoadFallback = { webView?.loadUrl(it) },
        onNotify = onFlash,
    )

    LaunchedEffect(webVideoPlaying, customView != null) {
        keepScreenOn(webVideoPlaying || customView != null)
    }
    DisposableEffect(Unit) {
        onDispose { keepScreenOn(false) }
    }

    fun recordMedia(candidate: String) {
        if (!isSniffableMediaUrl(candidate)) return
        if (isM3u8Stream(candidate)) {
            if (sniffedM3u8 == null) sniffedM3u8 = candidate
        } else {
            sniffedMp4 = candidate
        }
    }

    BackHandler {
        when {
            customView != null -> customCallback?.onCustomViewHidden()
            canGoBack -> webView?.goBack()
            else -> nav.pop()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF141414))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HighlightedIconButton(onClick = { nav.pop() }, size = 38.dp) {
                    Icon(COUIIcons.Close, "关闭", Modifier.size(18.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    pageTitle,
                    color = Color.White,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                )
                HighlightedIconButton(
                    size = 38.dp,
                    onClick = {
                        val direct = sniffedMp4 ?: sniffedM3u8
                        if (direct != null) {
                            onDownload(direct)
                        } else {
                            val view = webView
                            if (view == null) {
                                onFlash("未检测到可下载的视频流")
                            } else {
                                view.evaluateJavascript(
                                    "(() => { const v = document.querySelector('video'); return v ? (v.currentSrc || v.src || '') : ''; })()",
                                ) { raw ->
                                    val cleaned = raw.trim('"').replace("\\/", "/")
                                    if (cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)) {
                                        onDownload(cleaned)
                                    } else {
                                        onFlash("未检测到可下载的视频流，请先点击播放后再试")
                                    }
                                }
                            }
                        }
                    },
                ) {
                    Icon(COUIIcons.Download, "下载视频", Modifier.size(18.dp))
                }
                Spacer(Modifier.width(6.dp))
                HighlightedIconButton(
                    size = 38.dp,
                    onClick = {
                        val liveUrl = webView?.url?.takeIf {
                            it.startsWith("http://", true) || it.startsWith("https://", true)
                        } ?: pageUrl
                        openExternalUrl(liveUrl)
                    },
                ) {
                    Icon(CoboIcons.Globe, "用浏览器打开", Modifier.size(18.dp))
                }
            }

            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        val wv = this
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        CookieManager.getInstance().apply {
                            setAcceptCookie(true)
                            setAcceptThirdPartyCookies(wv, true)
                        }
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.databaseEnabled = true
                        settings.useWideViewPort = true
                        settings.loadWithOverviewMode = true
                        settings.allowContentAccess = true
                        settings.loadsImagesAutomatically = true
                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                        settings.textZoom = 100
                        settings.setSupportZoom(true)
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.javaScriptCanOpenWindowsAutomatically = true
                        settings.setSupportMultipleWindows(true)
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        val isWeiboPage = CookieVault.isWeibo(parseUrlHost(pageUrl))
                        settings.userAgentString = if (isWeiboPage) {
                            Api.WEB_UA
                        } else {
                            cleanMobileChromeUserAgent(defaultWebUserAgent())
                        }
                        addJavascriptInterface(
                            object {
                                @JavascriptInterface
                                fun onMediaUrl(url: String) {
                                    post { recordMedia(url) }
                                }

                                @JavascriptInterface
                                fun onPlaybackState(playing: Boolean) {
                                    post { webVideoPlaying = playing }
                                }
                            },
                            "CoboVideoSniffer",
                        )
                        webChromeClient = object : WebChromeClient() {
                            override fun onReceivedTitle(view: WebView?, t: String?) {
                                if (!t.isNullOrBlank()) pageTitle = t
                            }

                            override fun onCreateWindow(
                                view: WebView?,
                                isDialog: Boolean,
                                isUserGesture: Boolean,
                                resultMsg: Message?,
                            ): Boolean {
                                val parent = view ?: return false
                                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                                val popupWebView = WebView(parent.context)
                                pendingPopups.add(popupWebView)
                                var routed = false
                                fun routeOnce(popup: WebView, target: String, gesture: Boolean) {
                                    if (routed || target.isBlank() || target.equals("about:blank", ignoreCase = true)) return
                                    routed = true
                                    popup.stopLoading()
                                    if (isStandardWebScheme(target)) {
                                        parent.loadUrl(target)
                                    } else {
                                        appPrompt.handle(target, gesture)
                                    }
                                    mainHandler.post {
                                        pendingPopups.remove(popup)
                                        popup.destroy()
                                    }
                                }
                                popupWebView.settings.javaScriptEnabled = true
                                popupWebView.settings.userAgentString = parent.settings.userAgentString
                                popupWebView.webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        popup: WebView,
                                        request: WebResourceRequest,
                                    ): Boolean {
                                        val target = request.url?.toString().orEmpty()
                                        if (target.isBlank() || target.equals("about:blank", ignoreCase = true)) return false
                                        routeOnce(popup, target, request.hasGesture() || isUserGesture)
                                        return true
                                    }

                                    override fun onPageStarted(popup: WebView, url: String?, favicon: Bitmap?) {
                                        routeOnce(popup, url.orEmpty(), isUserGesture)
                                    }
                                }
                                transport.webView = popupWebView
                                resultMsg.sendToTarget()
                                return true
                            }

                            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                if (customView != null) {
                                    callback?.onCustomViewHidden()
                                    return
                                }
                                customView = view
                                customCallback = callback
                            }

                            override fun onHideCustomView() {
                                customView = null
                                customCallback = null
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest,
                            ): Boolean {
                                val target = request.url?.toString().orEmpty()
                                val host = request.url?.host?.lowercase().orEmpty()
                                if (host == "app.iqiyi.com" || host == "d.iqiyi.com" || host == "mbdapp.iqiyi.com") {
                                    return true
                                }
                                if (isStandardWebScheme(target)) {
                                    return false
                                }
                                appPrompt.handle(target, request.hasGesture())
                                return true
                            }

                            override fun onLoadResource(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) recordMedia(url)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                canGoBack = view?.canGoBack() == true
                                view?.evaluateJavascript(VideoSnifferJs, null)
                            }
                        }
                        webView = this
                        loadUrl(pageUrl)
                    }
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                onRelease = { view ->
                    pendingPopups.forEach { popup ->
                        runCatching {
                            popup.stopLoading()
                            popup.destroy()
                        }
                    }
                    pendingPopups.clear()
                    view.stopLoading()
                    view.destroy()
                    if (webView === view) webView = null
                },
            )
        }

        customView?.let { fullView ->
            AndroidView(
                factory = { fullView },
                modifier = Modifier.fillMaxSize().background(Color.Black),
            )
        }

        ExternalAppPromptDialog(appPrompt)
    }
}
