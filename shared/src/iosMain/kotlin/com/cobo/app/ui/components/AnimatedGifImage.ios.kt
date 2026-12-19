package com.cobo.app.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.cobo.app.platform.PlatformHttp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.jetbrains.skia.AnimationDisposalMode
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import org.jetbrains.skia.Image as SkImage

private class GifFrames(
    val width: Int,
    val height: Int,
    val images: List<ImageBitmap>,
    val durations: IntArray,
)

private object GifFrameCache {
    private const val MAX_ENTRIES = 16
    private val entries = LinkedHashMap<String, GifFrames>()

    fun get(url: String): GifFrames? = entries.remove(url)?.also { entries[url] = it }

    fun put(url: String, frames: GifFrames) {
        entries.remove(url)
        entries[url] = frames
        while (entries.size > MAX_ENTRIES) {
            entries.remove(entries.keys.first())
        }
    }
}

private const val GIF_MAX_EDGE = 480f
private const val GIF_FRAME_BUDGET_BYTES = 48L * 1024L * 1024L

private fun decodeGifFrames(bytes: ByteArray): GifFrames? = runCatching {
    val codec = Codec.makeFromData(Data.makeFromBytes(bytes))
    val srcW = codec.width
    val srcH = codec.height
    if (srcW <= 0 || srcH <= 0) return null
    val scale = min(1f, GIF_MAX_EDGE / max(srcW, srcH))
    val dstW = max(1, (srcW * scale).roundToInt())
    val dstH = max(1, (srcH * scale).roundToInt())
    val totalFrames = max(1, codec.frameCount)
    val budgetFrames = max(1, (GIF_FRAME_BUDGET_BYTES / (dstW.toLong() * dstH * 4L)).toInt())
    val count = min(totalFrames, budgetFrames)
    val infos = if (totalFrames > 1) codec.framesInfo else emptyArray()
    val src = Bitmap().apply { allocPixels(codec.imageInfo) }
    val surface = if (scale < 1f) Surface.makeRasterN32Premul(dstW, dstH) else null
    val images = ArrayList<ImageBitmap>(count)
    val durations = IntArray(count)
    for (i in 0 until count) {
        val info = infos.getOrNull(i)
        val prior = i - 1
        val required = info?.requiredFrame ?: -1
        val canReusePrior = i > 0 && required != -1 && prior >= required &&
            infos.getOrNull(prior)?.disposalMethod != AnimationDisposalMode.RESTORE_PREVIOUS
        if (canReusePrior) codec.readPixels(src, i, prior) else codec.readPixels(src, i)
        val frame = SkImage.makeFromBitmap(src)
        val shown = if (surface != null) {
            surface.canvas.clear(0)
            surface.canvas.drawImageRect(frame, Rect.makeWH(dstW.toFloat(), dstH.toFloat()))
            surface.makeImageSnapshot()
        } else {
            frame
        }
        images += shown.toComposeImageBitmap()
        durations[i] = (info?.duration ?: 100).let { if (it <= 10) 100 else it }
    }
    GifFrames(dstW, dstH, images, durations)
}.getOrNull()

@Composable
internal actual fun AnimatedGifImage(
    url: String,
    contentScale: ContentScale,
    alignment: Alignment,
    modifier: Modifier,
    onIntrinsicSize: (Float, Float) -> Unit,
) {
    var frames by remember(url) { mutableStateOf(GifFrameCache.get(url)) }
    LaunchedEffect(url) {
        if (frames != null) return@LaunchedEffect
        val bytes = PlatformHttp.downloadBytes(url, mapOf("Referer" to "https://weibo.com/"))
            ?: return@LaunchedEffect
        val decoded = withContext(Dispatchers.Default) { decodeGifFrames(bytes) } ?: return@LaunchedEffect
        GifFrameCache.put(url, decoded)
        frames = decoded
    }
    val current = frames
    if (current == null) {
        Box(modifier)
        return
    }
    LaunchedEffect(current) { onIntrinsicSize(current.width.toFloat(), current.height.toFloat()) }
    var index by remember(current) { mutableIntStateOf(0) }
    if (current.images.size > 1) {
        LaunchedEffect(current) {
            while (isActive) {
                delay(current.durations[index].toLong())
                index = (index + 1) % current.images.size
            }
        }
    }
    Image(
        bitmap = current.images[index],
        contentDescription = null,
        modifier = modifier,
        alignment = alignment,
        contentScale = contentScale,
    )
}
