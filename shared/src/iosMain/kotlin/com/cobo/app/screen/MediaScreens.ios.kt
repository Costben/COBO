package com.cobo.app.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import com.cobo.app.platform.PlatformFile
import com.cobo.app.platform.appCacheDir
import com.cobo.app.platform.ioDispatcher
import com.cobo.app.platform.sha256Hex
import com.cobo.app.ui.NavState
import com.cobo.app.ui.components.downloadMediaToFile
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas as SkiaCanvas
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.SamplingMode
import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private const val IosLongImageAspect = 0.45f
private const val IosRegionTileEdge = 2048
private const val IosMaxTilePixels = 4_000_000
private const val IosMaxCachedTiles = 8
private const val IosLongImageCacheMaxBytes = 64L * 1024L * 1024L
private val TrilinearSampling: SamplingMode = FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR)

private data class IosTileKey(val col: Int, val row: Int)

private data class IosTilePlan(
    val srcWidth: Int,
    val srcHeight: Int,
    val dstWidth: Int,
    val dstHeight: Int,
    val cols: Int,
    val rows: Int,
) {
    fun srcLeft(col: Int): Int = ((col.toLong() * srcWidth) / cols).toInt().coerceIn(0, srcWidth)
    fun srcRight(col: Int): Int = (((col + 1L) * srcWidth) / cols).toInt().coerceIn(srcLeft(col), srcWidth)
    fun srcTop(row: Int): Int = ((row.toLong() * srcHeight) / rows).toInt().coerceIn(0, srcHeight)
    fun srcBottom(row: Int): Int = (((row + 1L) * srcHeight) / rows).toInt().coerceIn(srcTop(row), srcHeight)

    fun outWidth(col: Int): Int {
        val sliceW = (srcRight(col) - srcLeft(col)).coerceAtLeast(1)
        return (sliceW.toDouble() * dstWidth / srcWidth).roundToInt().coerceIn(1, IosRegionTileEdge)
    }

    fun outHeight(row: Int): Int {
        val sliceH = (srcBottom(row) - srcTop(row)).coerceAtLeast(1)
        return (sliceH.toDouble() * dstHeight / srcHeight).roundToInt().coerceIn(1, IosRegionTileEdge)
    }
}

private data class IosTileWindow(
    val visibleCols: IntRange,
    val visibleRows: IntRange,
    val prefetchCols: IntRange,
    val prefetchRows: IntRange,
)

private class SkiaTiledImageSource(
    private val image: SkiaImage,
) {
    val width: Int = image.width
    val height: Int = image.height

    private val mutex = Mutex()

    @Volatile
    private var closed = false

    @Volatile
    private var released = false

    suspend fun decodeTile(
        srcLeft: Int,
        srcTop: Int,
        srcRight: Int,
        srcBottom: Int,
        outWidth: Int,
        outHeight: Int,
    ): ImageBitmap? = withContext(ioDispatcher) {
        mutex.withLock {
            if (closed || srcRight <= srcLeft || srcBottom <= srcTop || outWidth <= 0 || outHeight <= 0) {
                releaseIfClosedLocked()
                return@withLock null
            }
            val sliceW = srcRight - srcLeft
            val sliceH = srcBottom - srcTop
            val samplingMode = when {
                outWidth == sliceW && outHeight == sliceH -> SamplingMode.DEFAULT
                outWidth < sliceW || outHeight < sliceH -> TrilinearSampling
                else -> SamplingMode.LINEAR
            }
            val bitmap = Bitmap()
            bitmap.allocN32Pixels(outWidth, outHeight)
            try {
                val canvas = SkiaCanvas(bitmap)
                try {
                    canvas.drawImageRect(
                        image = image,
                        srcLeft = srcLeft.toFloat(),
                        srcTop = srcTop.toFloat(),
                        srcRight = srcRight.toFloat(),
                        srcBottom = srcBottom.toFloat(),
                        dstLeft = 0f,
                        dstTop = 0f,
                        dstRight = outWidth.toFloat(),
                        dstBottom = outHeight.toFloat(),
                        samplingMode = samplingMode,
                        paint = null,
                        strict = true,
                    )
                } finally {
                    canvas.close()
                }
                bitmap.setImmutable()
                bitmap.asComposeImageBitmap()
            } catch (_: Throwable) {
                bitmap.close()
                null
            } finally {
                releaseIfClosedLocked()
            }
        }
    }

    private fun releaseIfClosedLocked() {
        if (!closed || released) return
        released = true
        runCatching { image.close() }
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

private class IosTileLayerState(
    val source: SkiaTiledImageSource,
    val plan: IosTilePlan,
    val tiles: SnapshotStateMap<IosTileKey, ImageBitmap> = mutableStateMapOf(),
)

private class IosTileLayerSnapshot(
    val plan: IosTilePlan,
    val tiles: Map<IosTileKey, ImageBitmap>,
)

private fun isGifBytes(bytes: ByteArray): Boolean =
    bytes.size >= 6 &&
        bytes[0] == 'G'.code.toByte() &&
        bytes[1] == 'I'.code.toByte() &&
        bytes[2] == 'F'.code.toByte() &&
        bytes[3] == '8'.code.toByte() &&
        (bytes[4] == '7'.code.toByte() || bytes[4] == '9'.code.toByte()) &&
        bytes[5] == 'a'.code.toByte()

private fun trimLongImageCache(dir: PlatformFile, keepPath: String) {
    val files = dir.listFiles().filter { it.length() > 0L }
    var total = files.sumOf { it.length() }
    if (total <= IosLongImageCacheMaxBytes) return
    files.filter { it.path != keepPath }
        .sortedBy { it.lastModified() }
        .forEach { file ->
            if (total <= IosLongImageCacheMaxBytes) return
            val len = file.length()
            if (file.delete()) total -= len
        }
}

private fun buildIosTilePlan(
    srcWidth: Int,
    srcHeight: Int,
    original: Boolean,
    screenWidthPx: Int,
): IosTilePlan? {
    if (srcWidth <= 0 || srcHeight <= 0) return null
    val isLong = srcWidth.toFloat() / srcHeight < IosLongImageAspect
    val needsTiling = (srcHeight > 4096 || srcWidth > 4096) && (original || isLong)
    if (!needsTiling) return null
    val dstWidth = if (original) srcWidth else minOf(srcWidth, maxOf(screenWidthPx, 1080)).coerceAtLeast(1)
    val dstHeight = if (original) {
        srcHeight
    } else {
        (srcHeight.toLong() * dstWidth / srcWidth).toInt().coerceAtLeast(1)
    }
    val cols = ceil(dstWidth.toDouble() / IosRegionTileEdge).toInt().coerceAtLeast(1)
    val avgTileW = (dstWidth.toDouble() / cols).coerceAtLeast(1.0)
    val maxTileH = minOf(IosRegionTileEdge, (IosMaxTilePixels / avgTileW).toInt().coerceAtLeast(256))
    val rows = ceil(dstHeight.toDouble() / maxTileH).toInt().coerceAtLeast(1)
    return IosTilePlan(
        srcWidth = srcWidth,
        srcHeight = srcHeight,
        dstWidth = dstWidth,
        dstHeight = dstHeight,
        cols = cols,
        rows = rows,
    )
}

private fun computeTileWindow(
    box: IntSize,
    scale: Float,
    offset: Offset,
    rest: ComposeSize,
    cols: Int,
    rows: Int,
): IosTileWindow {
    if (cols <= 0 || rows <= 0 || box.width <= 0 || box.height <= 0 || rest.width <= 0f || rest.height <= 0f || scale <= 0f) {
        return IosTileWindow(IntRange.EMPTY, IntRange.EMPTY, IntRange.EMPTY, IntRange.EMPTY)
    }
    val visLeft = ((0f - box.width / 2f - offset.x) / scale + rest.width / 2f).coerceIn(0f, rest.width)
    val visRight = ((box.width - box.width / 2f - offset.x) / scale + rest.width / 2f).coerceIn(0f, rest.width)
    val visTop = ((0f - box.height / 2f - offset.y) / scale + rest.height / 2f).coerceIn(0f, rest.height)
    val visBottom = ((box.height - box.height / 2f - offset.y) / scale + rest.height / 2f).coerceIn(0f, rest.height)
    val marginX = (box.width * 0.25f / scale).coerceAtLeast(0f)
    val marginY = (box.height * 0.5f / scale).coerceAtLeast(0f)

    fun toRange(startPx: Float, endPx: Float, totalPx: Float, count: Int): IntRange {
        val last = count - 1
        val start = floor((startPx / totalPx) * count).toInt().coerceIn(0, last)
        val end = (ceil((endPx / totalPx) * count).toInt() - 1).coerceIn(start, last)
        return start..end
    }

    return IosTileWindow(
        visibleCols = toRange(visLeft, visRight, rest.width, cols),
        visibleRows = toRange(visTop, visBottom, rest.height, rows),
        prefetchCols = toRange((visLeft - marginX).coerceIn(0f, rest.width), (visRight + marginX).coerceIn(0f, rest.width), rest.width, cols),
        prefetchRows = toRange((visTop - marginY).coerceIn(0f, rest.height), (visBottom + marginY).coerceIn(0f, rest.height), rest.height, rows),
    )
}

internal actual suspend fun platformTopBandIsLight(
    url: String,
    screenWidthDp: Int,
    screenHeightDp: Int,
): Boolean = false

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
    val coilContext = LocalPlatformContext.current
    val currentBox by rememberUpdatedState(box)
    val currentScale by rememberUpdatedState(scale)
    val currentOffset by rememberUpdatedState(offset)
    val currentRest by rememberUpdatedState(rest)
    val currentOnAspect by rememberUpdatedState(onAspect)

    var activeLayer by remember(url) { mutableStateOf<IosTileLayerState?>(null) }
    var fallbackSnapshot by remember(url) { mutableStateOf<IosTileLayerSnapshot?>(null) }

    DisposableEffect(url) {
        onDispose {
            activeLayer?.source?.close()
            activeLayer = null
            fallbackSnapshot = null
        }
    }

    LaunchedEffect(url, original, screenWidthPx) {
        val existing = activeLayer
        val opened = if (existing != null) {
            existing.source
        } else {
            val bytes = withContext(ioDispatcher) {
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    return@withContext PlatformFile(url.removePrefix("file://")).readBytesOrNull()
                }
                val diskCache = runCatching { SingletonImageLoader.get(coilContext).diskCache }.getOrNull()
                val fromDisk = runCatching {
                    diskCache?.openSnapshot(url)?.use { snap ->
                        diskCache.fileSystem.read(snap.data) { readByteArray() }
                    }
                }.getOrNull()
                if (fromDisk != null && fromDisk.isNotEmpty()) return@withContext fromDisk

                val dir = appCacheDir().child("long_img").apply { mkdirs() }
                val dest = dir.child("${sha256Hex(url)}.img")
                if (dest.exists() && dest.length() > 0L) {
                    return@withContext dest.readBytesOrNull()
                }
                val downloaded = downloadMediaToFile(url, dest) ?: return@withContext null
                trimLongImageCache(dir, keepPath = downloaded.path)
                downloaded.readBytesOrNull()
            } ?: return@LaunchedEffect
            if (bytes.isEmpty() || isGifBytes(bytes)) return@LaunchedEffect
            val skiaImage = runCatching { SkiaImage.makeFromEncoded(bytes) }.getOrNull() ?: return@LaunchedEffect
            if (skiaImage.width <= 0 || skiaImage.height <= 0) {
                skiaImage.close()
                return@LaunchedEffect
            }
            SkiaTiledImageSource(skiaImage)
        }

        try {
            currentCoroutineContext().ensureActive()
            currentOnAspect(opened.width.toFloat() / opened.height.toFloat())
            val plan = buildIosTilePlan(
                srcWidth = opened.width,
                srcHeight = opened.height,
                original = original,
                screenWidthPx = screenWidthPx,
            )
            if (plan == null) {
                if (existing == null) opened.close()
                return@LaunchedEffect
            }
            if (existing != null) {
                if (existing.plan == plan) return@LaunchedEffect
                if (existing.tiles.isNotEmpty()) {
                    fallbackSnapshot = IosTileLayerSnapshot(
                        plan = existing.plan,
                        tiles = existing.tiles.toMap(),
                    )
                }
            }
            activeLayer = IosTileLayerState(source = opened, plan = plan)
        } catch (t: Throwable) {
            if (existing == null && activeLayer?.source !== opened) opened.close()
            throw t
        }
    }

    val currentLayer = activeLayer ?: return

    LaunchedEffect(currentLayer) {
        snapshotFlow {
            computeTileWindow(
                box = currentBox,
                scale = currentScale,
                offset = currentOffset,
                rest = currentRest,
                cols = currentLayer.plan.cols,
                rows = currentLayer.plan.rows,
            )
        }
            .distinctUntilChanged()
            .collectLatest { window ->
                if (window.visibleCols.isEmpty() || window.visibleRows.isEmpty()) return@collectLatest
                val centerCol = (window.visibleCols.first + window.visibleCols.last) / 2f
                val centerRow = (window.visibleRows.first + window.visibleRows.last) / 2f

                fun distance(k: IosTileKey): Float = abs(k.row - centerRow) + abs(k.col - centerCol)

                val visibleKeys = buildList {
                    for (r in window.visibleRows) {
                        for (c in window.visibleCols) add(IosTileKey(c, r))
                    }
                }.sortedBy(::distance)

                val prefetchKeys = buildList {
                    for (r in window.prefetchRows) {
                        for (c in window.prefetchCols) {
                            if (r !in window.visibleRows || c !in window.visibleCols) add(IosTileKey(c, r))
                        }
                    }
                }.sortedBy(::distance)

                val plan = currentLayer.plan
                for (key in visibleKeys + prefetchKeys) {
                    if (!currentLayer.tiles.containsKey(key)) {
                        val bmp = currentLayer.source.decodeTile(
                            srcLeft = plan.srcLeft(key.col),
                            srcTop = plan.srcTop(key.row),
                            srcRight = plan.srcRight(key.col),
                            srcBottom = plan.srcBottom(key.row),
                            outWidth = plan.outWidth(key.col),
                            outHeight = plan.outHeight(key.row),
                        )
                        if (bmp != null) {
                            currentLayer.tiles[key] = bmp
                            if (currentLayer.tiles.size > IosMaxCachedTiles) {
                                val candidates = currentLayer.tiles.keys
                                    .filter { it !in visibleKeys && it != key }
                                    .sortedByDescending { candidate ->
                                        val outsidePrefetch =
                                            if (candidate.row !in window.prefetchRows || candidate.col !in window.prefetchCols) 10_000f else 0f
                                        outsidePrefetch + distance(candidate)
                                    }
                                var overflow = currentLayer.tiles.size - IosMaxCachedTiles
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

        fun drawTiles(plan: IosTilePlan, tiles: Map<IosTileKey, ImageBitmap>) {
            val aspect = plan.srcWidth.toFloat() / plan.srcHeight.toFloat()
            val fitScale = minOf(size.width / aspect, size.height)
            val fittedW = aspect * fitScale
            val fittedH = fitScale
            val left0 = (size.width - fittedW) / 2f
            val top0 = (size.height - fittedH) / 2f
            tiles.forEach { (key, bmp) ->
                val dx0 = (left0 + plan.srcLeft(key.col).toFloat() / plan.srcWidth * fittedW).roundToInt()
                val dy0 = (top0 + plan.srcTop(key.row).toFloat() / plan.srcHeight * fittedH).roundToInt()
                val dx1 = (left0 + plan.srcRight(key.col).toFloat() / plan.srcWidth * fittedW).roundToInt()
                val dy1 = (top0 + plan.srcBottom(key.row).toFloat() / plan.srcHeight * fittedH).roundToInt()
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

        fallbackSnapshot?.let { drawTiles(it.plan, it.tiles) }
        drawTiles(currentLayer.plan, currentLayer.tiles)
    }
}

@Composable
internal actual fun PlatformWebVideoPlayer(
    nav: NavState,
    pageUrl: String,
    title: String,
    onDownload: (String) -> Unit,
    onFlash: (String) -> Unit,
) {
    WebScreen(nav = nav, url = pageUrl, title = title.ifBlank { "视频" })
}
