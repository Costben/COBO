package com.cobo.app.data

import androidx.compose.ui.graphics.ImageBitmap
import com.cobo.app.platform.PlatformFile
import com.cobo.app.platform.appFilesDir
import com.cobo.app.platform.blurWallpaperBitmap
import com.cobo.app.platform.decodeBoundedImageBitmap
import com.cobo.app.platform.ioDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 微博首页全屏自定义壁纸的本地文件存储与内存解码缓存。
 */
object FeedWallpaperStore {
    const val DefaultScrimAlpha = 0.28f
    const val DefaultBlurDp = 0f
    const val DefaultCardAlpha = 0.86f
    private const val MaxWallpaperDimensionPx = 2400
    private const val MaxBlurProxyDimensionPx = 420

    @Volatile
    private var cachedVersion: Int = Int.MIN_VALUE

    @Volatile
    private var cachedBitmap: ImageBitmap? = null

    @Volatile
    private var cachedBlurSource: ImageBitmap? = null

    @Volatile
    private var cachedBlurKey: Int = Int.MIN_VALUE

    @Volatile
    private var cachedBlurredBitmap: ImageBitmap? = null

    @Volatile
    private var cachedHasSavedFile: Boolean? = null

    fun clampScrimAlpha(value: Float): Float = value.coerceIn(0f, 0.85f)

    fun clampBlurDp(value: Float): Float = value.coerceIn(0f, 24f)

    fun clampCardAlpha(value: Float): Float = value.coerceIn(0.45f, 1f)

    fun blurCacheKey(blurDp: Float): Int = (clampBlurDp(blurDp) * 2f).roundToInt()

    fun file(): PlatformFile = appFilesDir().child("wallpaper").child("feed_wallpaper.img")

    fun peekHasSavedFile(): Boolean? = cachedHasSavedFile

    fun hasSavedFile(): Boolean {
        val target = file()
        val exists = target.exists() && target.length() > 0L
        cachedHasSavedFile = exists
        return exists
    }

    fun peekCached(version: Int): ImageBitmap? =
        if (cachedVersion == version) cachedBitmap else null

    fun peekBlurred(source: ImageBitmap, blurDp: Float): ImageBitmap? {
        val clamped = clampBlurDp(blurDp)
        if (clamped <= 0.5f) return source
        val key = blurCacheKey(clamped)
        return if (cachedBlurSource === source && cachedBlurKey == key) {
            cachedBlurredBitmap
        } else {
            null
        }
    }

    suspend fun getOrCreateBlurred(source: ImageBitmap, blurDp: Float): ImageBitmap {
        val clamped = clampBlurDp(blurDp)
        if (clamped <= 0.5f) return source
        peekBlurred(source, clamped)?.let { return it }
        val key = blurCacheKey(clamped)
        return withContext(Dispatchers.Default) {
            peekBlurred(source, clamped)?.let { return@withContext it }
            val rendered = blurWallpaperBitmap(source, clamped, MaxBlurProxyDimensionPx) ?: source
            cachedBlurSource = source
            cachedBlurKey = key
            cachedBlurredBitmap = rendered
            rendered
        }
    }

    private fun clearBlurCache() {
        cachedBlurSource = null
        cachedBlurKey = Int.MIN_VALUE
        cachedBlurredBitmap = null
    }

    suspend fun save(bytes: ByteArray, nextVersion: Int): ImageBitmap? {
        if (bytes.isEmpty()) return null
        return withContext(ioDispatcher) {
            val decoded = decodeBoundedImageBitmap(bytes, MaxWallpaperDimensionPx) ?: return@withContext null
            val target = file()
            appFilesDir().child("wallpaper").mkdirs()
            if (!target.writeBytes(bytes)) return@withContext null
            clearBlurCache()
            cachedBitmap = decoded
            cachedVersion = nextVersion
            cachedHasSavedFile = true
            decoded
        }
    }

    suspend fun load(version: Int): ImageBitmap? {
        peekCached(version)?.let { return it }
        return withContext(ioDispatcher) {
            val target = file()
            if (!target.exists() || target.length() <= 0L) {
                clearBlurCache()
                cachedBitmap = null
                cachedVersion = version
                cachedHasSavedFile = false
                return@withContext null
            }
            val bytes = target.readBytesOrNull() ?: return@withContext null
            val decoded = decodeBoundedImageBitmap(bytes, MaxWallpaperDimensionPx) ?: return@withContext null
            clearBlurCache()
            cachedBitmap = decoded
            cachedVersion = version
            cachedHasSavedFile = true
            decoded
        }
    }

    suspend fun clear() {
        clearBlurCache()
        cachedBitmap = null
        cachedVersion = Int.MIN_VALUE
        cachedHasSavedFile = false
        withContext(ioDispatcher) {
            runCatching { file().delete() }
        }
    }
}

/**
 * 原地对 ARGB 像素数组执行 O(N) StackBlur（边界钳位，避免边缘变黑或漏透明），
 * 供壁纸静态预模糊使用，消除运行时 Modifier.blur 在转场离屏层内造成的黑屏帧。
 */
internal fun stackBlurArgb(pixels: IntArray, width: Int, height: Int, radius: Int) {
    val rRadius = radius.coerceIn(0, 48)
    if (width <= 0 || height <= 0 || rRadius < 1 || pixels.size < width * height) return
    val wm = width - 1
    val hm = height - 1
    val wh = width * height
    val div = rRadius + rRadius + 1

    val a = IntArray(wh)
    val r = IntArray(wh)
    val g = IntArray(wh)
    val b = IntArray(wh)
    val vmin = IntArray(maxOf(width, height))
    var divSum = (div + 1) ushr 1
    divSum *= divSum
    val stack = Array(div) { IntArray(4) }
    val r1 = rRadius + 1

    var yw = 0
    var yi = 0
    for (y in 0 until height) {
        var asum = 0
        var rsum = 0
        var gsum = 0
        var bsum = 0
        var ain = 0
        var rin = 0
        var gin = 0
        var bin = 0
        var aout = 0
        var rout = 0
        var gout = 0
        var bout = 0

        for (i in -rRadius..rRadius) {
            val p = pixels[yi + minOf(wm, maxOf(i, 0))]
            val sir = stack[i + rRadius]
            sir[0] = (p ushr 24) and 0xff
            sir[1] = (p ushr 16) and 0xff
            sir[2] = (p ushr 8) and 0xff
            sir[3] = p and 0xff
            val rbs = r1 - abs(i)
            asum += sir[0] * rbs
            rsum += sir[1] * rbs
            gsum += sir[2] * rbs
            bsum += sir[3] * rbs
            if (i > 0) {
                ain += sir[0]
                rin += sir[1]
                gin += sir[2]
                bin += sir[3]
            } else {
                aout += sir[0]
                rout += sir[1]
                gout += sir[2]
                bout += sir[3]
            }
        }
        var stackPointer = rRadius
        for (x in 0 until width) {
            a[yi] = asum / divSum
            r[yi] = rsum / divSum
            g[yi] = gsum / divSum
            b[yi] = bsum / divSum

            asum -= aout
            rsum -= rout
            gsum -= gout
            bsum -= bout

            val stackStart = stackPointer - rRadius + div
            val sir = stack[stackStart % div]

            aout -= sir[0]
            rout -= sir[1]
            gout -= sir[2]
            bout -= sir[3]

            if (y == 0) {
                vmin[x] = minOf(x + r1, wm)
            }
            val p = pixels[yw + vmin[x]]
            sir[0] = (p ushr 24) and 0xff
            sir[1] = (p ushr 16) and 0xff
            sir[2] = (p ushr 8) and 0xff
            sir[3] = p and 0xff

            ain += sir[0]
            rin += sir[1]
            gin += sir[2]
            bin += sir[3]

            asum += ain
            rsum += rin
            gsum += gin
            bsum += bin

            stackPointer = (stackPointer + 1) % div
            val sirNext = stack[stackPointer % div]

            aout += sirNext[0]
            rout += sirNext[1]
            gout += sirNext[2]
            bout += sirNext[3]

            ain -= sirNext[0]
            rin -= sirNext[1]
            gin -= sirNext[2]
            bin -= sirNext[3]

            yi++
        }
        yw += width
    }

    for (x in 0 until width) {
        var asum = 0
        var rsum = 0
        var gsum = 0
        var bsum = 0
        var ain = 0
        var rin = 0
        var gin = 0
        var bin = 0
        var aout = 0
        var rout = 0
        var gout = 0
        var bout = 0

        var yp = -rRadius * width
        for (i in -rRadius..rRadius) {
            yi = maxOf(0, yp) + x
            val sir = stack[i + rRadius]
            sir[0] = a[yi]
            sir[1] = r[yi]
            sir[2] = g[yi]
            sir[3] = b[yi]
            val rbs = r1 - abs(i)
            asum += a[yi] * rbs
            rsum += r[yi] * rbs
            gsum += g[yi] * rbs
            bsum += b[yi] * rbs
            if (i > 0) {
                ain += sir[0]
                rin += sir[1]
                gin += sir[2]
                bin += sir[3]
            } else {
                aout += sir[0]
                rout += sir[1]
                gout += sir[2]
                bout += sir[3]
            }
            if (i < hm) {
                yp += width
            }
        }
        yi = x
        var stackPointer = rRadius
        for (y in 0 until height) {
            pixels[yi] = ((asum / divSum) shl 24) or
                ((rsum / divSum) shl 16) or
                ((gsum / divSum) shl 8) or
                (bsum / divSum)

            asum -= aout
            rsum -= rout
            gsum -= gout
            bsum -= bout

            val stackStart = stackPointer - rRadius + div
            val sir = stack[stackStart % div]

            aout -= sir[0]
            rout -= sir[1]
            gout -= sir[2]
            bout -= sir[3]

            if (x == 0) {
                vmin[y] = minOf(y + r1, hm) * width
            }
            val p = x + vmin[y]
            sir[0] = a[p]
            sir[1] = r[p]
            sir[2] = g[p]
            sir[3] = b[p]

            ain += sir[0]
            rin += sir[1]
            gin += sir[2]
            bin += sir[3]

            asum += ain
            rsum += rin
            gsum += gin
            bsum += bin

            stackPointer = (stackPointer + 1) % div
            val sirNext = stack[stackPointer]

            aout += sirNext[0]
            rout += sirNext[1]
            gout += sirNext[2]
            bout += sirNext[3]

            ain -= sirNext[0]
            rin -= sirNext[1]
            gin -= sirNext[2]
            bin -= sirNext[3]

            yi += width
        }
    }
}
