package com.cobo.app.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.view.RoundedCorner
import android.view.Surface
import android.view.View
import android.view.WindowManager
import android.webkit.WebSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.BitmapImage
import coil3.toBitmap
import com.cobo.app.data.Api
import com.cobo.app.data.MotionPhotoParser
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

actual fun copyToClipboard(text: String, label: String) {
    val ctx = AndroidPlatformHolder.appContext ?: return
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label.ifBlank { "Cobo" }, text))
}

actual fun openExternalUrl(url: String) {
    if (url.isBlank()) return
    val ctx = AndroidPlatformHolder.currentActivity() ?: AndroidPlatformHolder.appContext ?: return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            if (ctx !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(intent)
    }
}

private val InternalOrWebSchemes = setOf(
    "http", "https", "about", "javascript", "data", "blob", "file", "content", "cobo",
)

private fun buildExternalAppIntent(url: String): Intent? {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return null
    val rawScheme = trimmed.substringBefore(':', "").lowercase()
    if (rawScheme.isBlank() || rawScheme in InternalOrWebSchemes) return null
    val intent = if (trimmed.startsWith("intent://", ignoreCase = true)) {
        runCatching { Intent.parseUri(trimmed, Intent.URI_INTENT_SCHEME) }.getOrNull() ?: return null
    } else {
        Intent(Intent.ACTION_VIEW, Uri.parse(trimmed))
    }
    intent.component = null
    intent.selector = null
    intent.addCategory(Intent.CATEGORY_BROWSABLE)
    return intent
}

actual fun inspectExternalAppLink(url: String): ExternalAppTarget? {
    val ctx = AndroidPlatformHolder.currentActivity() ?: AndroidPlatformHolder.appContext ?: return null
    val intent = buildExternalAppIntent(url) ?: return null
    val scheme = intent.scheme?.lowercase()
        ?: url.trim().substringBefore(':', "").lowercase()
    if (scheme.isBlank() || scheme in InternalOrWebSchemes) return null
    val fallbackUrl = com.cobo.app.ui.components.extractWebViewFallbackUrl(url)
    val pm = ctx.packageManager
    val resolved = runCatching {
        pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
    }.getOrNull()
    if (resolved != null && resolved.activityInfo?.packageName != ctx.packageName) {
        val pkg = resolved.activityInfo.packageName.orEmpty()
        val label = runCatching { resolved.loadLabel(pm).toString().trim() }.getOrDefault("")
        return ExternalAppTarget(
            url = url,
            scheme = scheme,
            appName = label,
            packageName = pkg,
            fallbackUrl = fallbackUrl,
            isInstalled = true,
        )
    }
    val explicitPkg = intent.`package`?.takeIf { it.isNotBlank() && it != ctx.packageName }.orEmpty()
    if (explicitPkg.isNotBlank()) {
        val appInfo = runCatching { pm.getApplicationInfo(explicitPkg, 0) }.getOrNull()
        val label = if (appInfo != null) {
            runCatching { pm.getApplicationLabel(appInfo).toString().trim() }.getOrDefault("")
        } else {
            ""
        }
        return ExternalAppTarget(
            url = url,
            scheme = scheme,
            appName = label,
            packageName = explicitPkg,
            fallbackUrl = fallbackUrl,
            isInstalled = appInfo != null,
        )
    }
    return ExternalAppTarget(
        url = url,
        scheme = scheme,
        fallbackUrl = fallbackUrl,
        isInstalled = false,
    )
}

actual fun launchExternalAppLink(url: String): Boolean {
    val ctx = AndroidPlatformHolder.currentActivity() ?: AndroidPlatformHolder.appContext ?: return false
    val intent = buildExternalAppIntent(url) ?: return false
    if (ctx !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
        ctx.startActivity(intent)
        true
    }.getOrDefault(false)
}

/**
 * 定向唤起官方微博客户端打开 `sinaweibo://` 微博小程序链接：
 * - 官方微博 Android 16.x 未对外导出 `sinaweibo://wbox` Activity，但对 `https://m.weibo.cn/c/wbox?...`
 *   导出了路由并直接拉起 `WBXPageActivity`；
 * - 显式通过 `setPackage("com.sina.weibo" / "com.sina.weibog3")` 排除 COBO 自身包名，避免自循环。
 */
actual fun launchOfficialWeiboScheme(url: String): Boolean {
    val ctx = AndroidPlatformHolder.currentActivity() ?: AndroidPlatformHolder.appContext ?: return false
    val trimmed = url.trim()
    if (!trimmed.startsWith("sinaweibo://", ignoreCase = true) &&
        !trimmed.startsWith("https://", ignoreCase = true) &&
        !trimmed.startsWith("http://", ignoreCase = true)
    ) {
        return false
    }
    val pm = ctx.packageManager
    val preferredPackages = listOf("com.sina.weibo", "com.sina.weibog3")
    val installedWeiboPackages = preferredPackages.filter { pkg ->
        pkg != ctx.packageName && runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
    }
    val candidateUrls = buildList {
        if (trimmed.startsWith("sinaweibo://wbox", ignoreCase = true)) {
            val query = trimmed.substringAfter('?', "")
            add(if (query.isNotBlank()) "https://m.weibo.cn/c/wbox?$query" else "https://m.weibo.cn/c/wbox")
        }
        add(trimmed)
    }.distinct()

    for (candidateUrl in candidateUrls) {
        val uri = Uri.parse(candidateUrl)
        for (pkg in installedWeiboPackages) {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                setPackage(pkg)
                if (ctx !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val resolved = runCatching {
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrNull()
            if (resolved != null && resolved.activityInfo?.packageName == pkg) {
                if (runCatching { ctx.startActivity(intent); true }.getOrDefault(false)) {
                    return true
                }
            }
        }
    }

    // 兜底：若设备装了其它非 COBO 的微博客户端（如国际版/第三方兼容包），尝试匹配其导出的非浏览器 Activity。
    for (candidateUrl in candidateUrls) {
        if (!candidateUrl.startsWith("sinaweibo://", ignoreCase = true)) continue
        val probe = Intent(Intent.ACTION_VIEW, Uri.parse(candidateUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        val otherPkg = runCatching {
            pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrDefault(emptyList())
            .mapNotNull { it.activityInfo?.packageName }
            .firstOrNull { it.isNotBlank() && it != ctx.packageName }
            ?: continue
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(candidateUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            setPackage(otherPkg)
            if (ctx !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching { ctx.startActivity(intent); true }.getOrDefault(false)) {
            return true
        }
    }
    return false
}

actual fun shareText(text: String, title: String) {
    val ctx = AndroidPlatformHolder.currentActivity() ?: AndroidPlatformHolder.appContext ?: return
    runCatching {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(send, title.ifBlank { "分享" }).apply {
            if (ctx !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(chooser)
    }
}

actual fun shareImageBytes(bytes: ByteArray, fileName: String, mime: String) {
    val ctx = AndroidPlatformHolder.currentActivity() ?: AndroidPlatformHolder.appContext ?: return
    runCatching {
        val effectiveMime = mime.substringBefore(';').trim().ifBlank { "image/jpeg" }
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        pruneExpiredFiles(PlatformFile(dir.absolutePath))
        val safeName = sanitizeShareImageFileName(fileName, effectiveMime, currentTimeMillis())
        val file = File(dir, safeName)
        file.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = effectiveMime
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(ctx.contentResolver, safeName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "分享图片").apply {
            if (ctx !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        ctx.startActivity(chooser)
    }.onFailure { logWarn("CoboShare", "分享图片失败", it) }
}

actual fun generateQrCodeBitmap(content: String, sizePx: Int): ImageBitmap? = runCatching {
    val safeSize = sizePx.coerceAtLeast(64)
    val hints = mapOf(
        EncodeHintType.CHARACTER_SET to "UTF-8",
        EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
        EncodeHintType.MARGIN to 1,
    )
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, safeSize, safeSize, hints)
    val pixels = IntArray(safeSize * safeSize)
    for (y in 0 until safeSize) {
        val row = y * safeSize
        for (x in 0 until safeSize) {
            pixels[row + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    Bitmap.createBitmap(pixels, safeSize, safeSize, Bitmap.Config.ARGB_8888).asImageBitmap()
}.getOrNull()

actual fun loadAppIconBitmap(darkTheme: Boolean): ImageBitmap? = runCatching {
    val ctx = AndroidPlatformHolder.currentActivity() ?: AndroidPlatformHolder.appContext ?: return null
    val cfg = Configuration(ctx.resources.configuration).apply {
        uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
            if (darkTheme) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
    }
    val themed = ctx.createConfigurationContext(cfg)
    val iconRes = ctx.applicationInfo.icon
    val drawable = if (iconRes != 0) {
        runCatching { themed.resources.getDrawable(iconRes, themed.theme) }.getOrNull()
    } else {
        null
    } ?: ctx.packageManager.getApplicationIcon(ctx.applicationInfo)
    val sizePx = 256
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    drawable.setBounds(0, 0, sizePx, sizePx)
    drawable.draw(canvas)
    bmp.asImageBitmap()
}.getOrNull()

actual fun decodeImageBitmap(bytes: ByteArray): ImageBitmap? = runCatching {
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
}.getOrNull()

actual fun decodeBoundedImageBitmap(bytes: ByteArray, maxDimensionPx: Int): ImageBitmap? = runCatching {
    if (bytes.isEmpty() || maxDimensionPx <= 0) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val srcW = bounds.outWidth
    val srcH = bounds.outHeight
    if (srcW <= 0 || srcH <= 0) return null
    var sampleSize = 1
    while (maxOf(srcW / sampleSize, srcH / sampleSize) > maxDimensionPx) {
        sampleSize *= 2
    }
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()
}.getOrNull()

actual fun blurWallpaperBitmap(
    bitmap: ImageBitmap,
    blurDp: Float,
    maxDimensionPx: Int,
): ImageBitmap? = runCatching {
    if (blurDp <= 0.5f || maxDimensionPx <= 0) return bitmap
    val raw = bitmap.asAndroidBitmap()
    val src = if (raw.config == Bitmap.Config.HARDWARE) {
        raw.copy(Bitmap.Config.ARGB_8888, false) ?: return null
    } else {
        raw
    }
    val srcW = src.width
    val srcH = src.height
    if (srcW <= 0 || srcH <= 0) return null
    val scale = minOf(1f, maxDimensionPx.toFloat() / maxOf(srcW, srcH).toFloat())
    val dstW = (srcW * scale).toInt().coerceAtLeast(1)
    val dstH = (srcH * scale).toInt().coerceAtLeast(1)
    val scaled = if (dstW != srcW || dstH != srcH) {
        Bitmap.createScaledBitmap(src, dstW, dstH, true)
    } else {
        src.copy(Bitmap.Config.ARGB_8888, true) ?: return null
    }
    val radiusPx = (blurDp * (minOf(dstW, dstH) / 400f)).toInt().coerceIn(1, 64)
    val pixels = IntArray(dstW * dstH)
    scaled.getPixels(pixels, 0, dstW, 0, 0, dstW, dstH)
    if (scaled !== src) scaled.recycle()
    com.cobo.app.data.stackBlurArgb(pixels, dstW, dstH, radiusPx)
    Bitmap.createBitmap(pixels, dstW, dstH, Bitmap.Config.ARGB_8888).asImageBitmap()
}.getOrNull()

actual fun coilImageToImageBitmap(image: coil3.Image): ImageBitmap? = runCatching {
    val bmp = (image as? BitmapImage)?.bitmap ?: image.toBitmap()
    val soft = if (bmp.config == Bitmap.Config.HARDWARE) {
        bmp.copy(Bitmap.Config.ARGB_8888, false) ?: return null
    } else {
        bmp
    }
    soft.asImageBitmap()
}.getOrNull()

actual fun encodeImageBitmapToPng(bitmap: ImageBitmap): ByteArray? = runCatching {
    val out = ByteArrayOutputStream()
    bitmap.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
    out.toByteArray()
}.getOrNull()

actual fun decodeImageDimensions(bytes: ByteArray): Pair<Int, Int>? = runCatching {
    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth to opts.outHeight else null
}.getOrNull()

actual fun cropAndEncodeJpeg(
    bytes: ByteArray,
    leftFrac: Float,
    topFrac: Float,
    sizeFrac: Float,
    outputPx: Int,
    quality: Int,
): ByteArray? = runCatching {
    val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    try {
        val w = src.width
        val h = src.height
        val cropSize = (minOf(w, h) * sizeFrac.coerceIn(0.05f, 1f)).roundToInt().coerceAtLeast(1)
        val left = (w * leftFrac).roundToInt().coerceIn(0, (w - cropSize).coerceAtLeast(0))
        val top = (h * topFrac).roundToInt().coerceIn(0, (h - cropSize).coerceAtLeast(0))
        val safeW = cropSize.coerceAtMost(w - left).coerceAtLeast(1)
        val safeH = cropSize.coerceAtMost(h - top).coerceAtLeast(1)
        val outSize = outputPx.coerceAtLeast(64)
        val out = Bitmap.createBitmap(outSize, outSize, Bitmap.Config.ARGB_8888)
        try {
            val canvas = AndroidCanvas(out)
            canvas.drawColor(AndroidColor.BLACK)
            val matrix = Matrix().apply {
                postTranslate(-left.toFloat(), -top.toFloat())
                val scale = max(outSize.toFloat() / safeW, outSize.toFloat() / safeH)
                postScale(scale, scale)
            }
            canvas.drawBitmap(src, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            val bos = ByteArrayOutputStream()
            out.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 100), bos)
            bos.toByteArray()
        } finally {
            out.recycle()
        }
    } finally {
        src.recycle()
    }
}.getOrNull()

actual suspend fun saveImageBytesToGallery(bytes: ByteArray, fileName: String, mime: String): Result<Unit> =
    withContext(ioDispatcher) {
        runCatching {
            val ctx = AndroidPlatformHolder.requireContext()
            val resolver = ctx.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mime.ifBlank { "image/jpeg" })
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Cobo")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("无法创建相册条目")
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IllegalStateException("无法打开相册输出流")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        }
    }

actual suspend fun saveVideoBytesToGallery(bytes: ByteArray, fileName: String): Result<Unit> =
    withContext(ioDispatcher) {
        runCatching {
            val ctx = AndroidPlatformHolder.requireContext()
            val resolver = ctx.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, fileName.ifBlank { "cobo_${currentTimeMillis()}.mp4" })
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/Cobo")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("无法创建视频相册条目")
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw IllegalStateException("无法打开视频输出流")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Video.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        }
    }

actual suspend fun saveLivePhotoToGallery(imageBytes: ByteArray, videoBytes: ByteArray): Result<Unit> =
    withContext(ioDispatcher) {
        val profile = com.cobo.app.data.defaultMotionPhotoExportProfile()
        val combinedResult = com.cobo.app.data.exportAndroidMotionPhotoBytesResult(imageBytes, videoBytes, profile)
        val combined = combinedResult.getOrElse { return@withContext Result.failure(it) }
        val fileName = com.cobo.app.data.motionPhotoFileName(profile, currentTimeMillis())
        saveImageBytesToGallery(combined, fileName, "image/jpeg")
    }

actual suspend fun saveChatFileToDownloads(
    url: String,
    headers: Map<String, String>,
    suggestedFileName: String,
    mimeType: String,
    onProgress: (downloaded: Long, total: Long) -> Unit,
): Result<SavedChatFile> = withContext(ioDispatcher) {
    runCatching {
        val ctx = AndroidPlatformHolder.requireContext()
        val noRedirect = PlatformHttp.sharedOkHttpClient.newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .readTimeout(120, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        var currentUrl = url
        var currentHeaders = headers
        var response: okhttp3.Response? = null
        try {
            repeat(6) { hop ->
                val reqBuilder = okhttp3.Request.Builder().url(currentUrl).get()
                currentHeaders.forEach { (k, v) -> if (v.isNotBlank()) reqBuilder.header(k, v) }
                val resp = noRedirect.newCall(reqBuilder.build()).execute()
                if (resp.code in listOf(301, 302, 303, 307, 308)) {
                    val loc = resp.header("Location")?.trim().orEmpty()
                    resp.close()
                    if (loc.isBlank() || hop == 5) {
                        throw IllegalStateException("文件重定向异常（HTTP ${resp.code}）")
                    }
                    val nextHttpUrl = resp.request.url.resolve(loc)
                        ?: throw IllegalStateException("无法解析文件重定向地址")
                    currentUrl = nextHttpUrl.toString()
                    if (!com.cobo.app.data.CookieVault.isWeibo(nextHttpUrl.host)) {
                        currentHeaders = currentHeaders.filterKeys {
                            !it.equals("Cookie", true) && !it.equals("Origin", true) && !it.equals("Referer", true)
                        }
                    }
                } else {
                    response = resp
                    return@repeat
                }
            }
            val resp = response ?: throw IllegalStateException("未收到文件响应")
            if (!resp.isSuccessful) {
                throw IllegalStateException("下载失败（HTTP ${resp.code}）")
            }
            val headerMime = resp.header("Content-Type")?.substringBefore(';')?.trim().orEmpty()
            val dispName = com.cobo.app.data.extractContentDispositionFileName(resp.header("Content-Disposition"))
            val rawName = dispName?.ifBlank { suggestedFileName } ?: suggestedFileName
            val finalMime = when {
                headerMime.isNotBlank() && !headerMime.equals("application/octet-stream", true) -> headerMime
                mimeType.isNotBlank() && !mimeType.equals("application/octet-stream", true) -> mimeType
                else -> com.cobo.app.data.guessChatFileMimeType(rawName)
            }
            val fidHint = currentUrl.substringAfter("fid=", "").substringBefore('&')
            val displayName = com.cobo.app.data.sanitizeChatFileName(rawName, fidHint, finalMime)
            if (headerMime.equals("application/json", true) && !displayName.endsWith(".json", true)) {
                val errBody = resp.body?.string().orEmpty()
                val msg = runCatching {
                    com.cobo.app.json.JSONObject(errBody).optString("error").ifBlank { "文件鉴权失败或已失效" }
                }.getOrDefault("文件鉴权失败或已失效")
                throw IllegalStateException(msg)
            }
            val body = resp.body ?: throw IllegalStateException("文件响应为空")
            val total = body.contentLength()
            val buffer = ByteArray(16 * 1024)
            var downloaded = 0L
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = ctx.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, displayName)
                    put(MediaStore.Downloads.MIME_TYPE, finalMime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Cobo")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("无法创建下载文件")
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        body.byteStream().use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                                downloaded += read
                                onProgress(downloaded, total)
                            }
                        }
                    } ?: throw IllegalStateException("无法打开下载输出流")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (t: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw t
                }
                SavedChatFile(
                    localRef = uri.toString(),
                    displayName = displayName,
                    mimeType = finalMime,
                    sizeBytes = downloaded,
                )
            } else {
                val dir = java.io.File(ctx.filesDir, "downloads").apply { mkdirs() }
                val target = java.io.File(dir, displayName)
                target.outputStream().use { out ->
                    body.byteStream().use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            out.write(buffer, 0, read)
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                    }
                }
                SavedChatFile(
                    localRef = target.absolutePath,
                    displayName = displayName,
                    mimeType = finalMime,
                    sizeBytes = downloaded,
                )
            }
        } finally {
            response?.close()
        }
    }
}

actual fun openSavedChatFile(file: SavedChatFile): Result<Unit> = runCatching {
    val ctx = AndroidPlatformHolder.requireContext()
    val uri = if (file.localRef.startsWith("content://")) {
        Uri.parse(file.localRef)
    } else {
        FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", java.io.File(file.localRef))
    }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, file.mimeType.ifBlank { "*/*" })
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    ctx.startActivity(Intent.createChooser(intent, "打开 ${file.displayName}").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    })
}

@Composable
actual fun rememberPhotoPicker(
    maxSelection: Int,
    includeVideo: Boolean,
    onPicked: (List<PickedMedia>) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnPicked by rememberUpdatedState(onPicked)

    fun readPickedList(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val result = withContext(ioDispatcher) {
                uris.mapNotNull { uri -> readPickedMediaFromUri(context, uri) }
            }
            if (result.isNotEmpty()) currentOnPicked(result)
        }
    }

    val singleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) readPickedList(listOf(uri)) }

    val multiLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxSelection.coerceAtLeast(2)),
    ) { uris -> readPickedList(uris) }

    return remember(maxSelection, includeVideo, singleLauncher, multiLauncher) {
        {
            val mediaType = if (includeVideo) {
                ActivityResultContracts.PickVisualMedia.ImageAndVideo
            } else {
                ActivityResultContracts.PickVisualMedia.ImageOnly
            }
            val request = PickVisualMediaRequest(mediaType)
            if (maxSelection <= 1) {
                singleLauncher.launch(request)
            } else {
                multiLauncher.launch(request)
            }
        }
    }
}

private const val MAX_PICKED_VIDEO_BYTES = 100L * 1024L * 1024L

private fun readPickedMediaFromUri(context: Context, uri: Uri): PickedMedia? = runCatching {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri).orEmpty().ifBlank { "image/jpeg" }
    val isVideo = mime.startsWith("video/")
    var reportedSize = -1L
    val displayName = resolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null,
        null,
        null,
    )?.use { c ->
        if (c.moveToFirst()) {
            reportedSize = if (!c.isNull(1)) c.getLong(1) else -1L
            c.getString(0)
        } else {
            null
        }
    }.orEmpty().ifBlank {
        val ext = if (isVideo) "mp4" else "jpg"
        "upload_${randomUuid().take(8)}.$ext"
    }
    if (isVideo && reportedSize > MAX_PICKED_VIDEO_BYTES) return null
    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    if (bytes.isEmpty()) return null
    if (isVideo) {
        if (bytes.size.toLong() > MAX_PICKED_VIDEO_BYTES) return null
        return@runCatching PickedMedia(
            id = randomUuid(),
            fileName = displayName,
            mime = mime,
            bytes = bytes,
            isVideo = true,
        )
    }
    val motion = MotionPhotoParser.extract(bytes)
    PickedMedia(
        id = randomUuid(),
        fileName = displayName,
        mime = mime,
        bytes = motion?.stillBytes ?: bytes,
        isVideo = false,
        liveVideoBytes = motion?.videoBytes,
        liveVideoMime = motion?.videoMime ?: "video/mp4",
        liveVideoFileName = if (motion != null) displayName.substringBeforeLast('.') + ".mp4" else null,
    )
}.getOrNull()

actual fun setScreenOrientation(orientation: PlatformOrientation) {
    val activity = AndroidPlatformHolder.currentActivity() ?: return
    val requested = when (orientation) {
        PlatformOrientation.Portrait -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        PlatformOrientation.Landscape -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        PlatformOrientation.LandscapeLeft -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        PlatformOrientation.LandscapeRight -> ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        PlatformOrientation.Sensor -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
        PlatformOrientation.Unspecified -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    activity.runOnUiThread {
        activity.requestedOrientation = requested
    }
}

private val SEAMLESS_ROTATION_VENDORS = setOf(
    "oneplus",
    "oppo",
    "realme",
    "xiaomi",
    "redmi",
    "poco",
    "vivo",
    "iqoo",
    "honor",
    "huawei",
)

private val isSeamlessRotationVendor: Boolean by lazy {
    val brand = Build.BRAND.orEmpty().trim().lowercase()
    val manufacturer = Build.MANUFACTURER.orEmpty().trim().lowercase()
    brand in SEAMLESS_ROTATION_VENDORS || manufacturer in SEAMLESS_ROTATION_VENDORS
}

internal actual val supportsAppDrivenSeamlessRotation: Boolean
    get() = isSeamlessRotationVendor

internal actual val prefersExplicitTiltOrientation: Boolean
    get() = isSeamlessRotationVendor

internal actual fun landscapeOrientationForSide(side: Int): PlatformOrientation =
    if (side < 0) PlatformOrientation.LandscapeRight else PlatformOrientation.LandscapeLeft

internal actual fun currentWindowLandscapeSide(): Int? {
    val activity = AndroidPlatformHolder.currentActivity() ?: return null
    val rotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        activity.display?.rotation
    } else {
        @Suppress("DEPRECATION")
        activity.windowManager.defaultDisplay?.rotation
    }
    return when (rotation) {
        Surface.ROTATION_90 -> 1
        Surface.ROTATION_270 -> -1
        else -> null
    }
}

@Composable
internal actual fun rememberLiveWindowLandscapeSide(): Int? {
    val context = LocalContext.current
    var liveSide by remember { mutableStateOf(currentWindowLandscapeSide()) }
    DisposableEffect(context) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        if (dm == null) {
            return@DisposableEffect onDispose {}
        }
        liveSide = currentWindowLandscapeSide()
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                liveSide = currentWindowLandscapeSide()
            }
        }
        dm.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose {
            dm.unregisterDisplayListener(listener)
        }
    }
    return liveSide
}

@Composable
internal actual fun rememberDeviceOrientationSide(
    enabled: Boolean,
    requireMatchedSideBeforeFlip: Boolean,
): Int {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var side by remember { mutableIntStateOf(currentWindowLandscapeSide() ?: 0) }

    DisposableEffect(enabled, requireMatchedSideBeforeFlip, context, lifecycleOwner) {
        if (!enabled) {
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }
        val gate = com.cobo.app.screen.TiltFlipGate(
            initialSide = currentWindowLandscapeSide() ?: 0,
            requireMatchedSideBeforeFlip = requireMatchedSideBeforeFlip,
        )
        side = gate.currentSide

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val values = event.values
                if (values.size < 3) return
                val ax = values[0]
                val ay = values[1]
                val az = values[2]
                val total = sqrt(ax * ax + ay * ay + az * az)
                val observedSide: Int? = if (total < 3f || abs(az) > 8.6f) {
                    null
                } else {
                    val absAx = abs(ax)
                    val currentSide = gate.currentSide
                    if (!gate.baselineConfirmed) {
                        when {
                            currentSide == 1 && absAx > abs(ay) * 1.45f && ax > 5.0f -> 1
                            currentSide == -1 && absAx > abs(ay) * 1.45f && ax < -5.0f -> -1
                            else -> null
                        }
                    } else {
                        when {
                            currentSide == 0 && absAx > abs(ay) * 1.45f && absAx > 5.0f ->
                                if (ax >= 0f) 1 else -1
                            currentSide != 0 && ay > absAx * 1.35f && ay > 4.8f -> 0
                            currentSide != 0 && absAx > abs(ay) * 1.55f &&
                                ((currentSide == 1 && ax < -5.5f) || (currentSide == -1 && ax > 5.5f)) ->
                                if (ax >= 0f) 1 else -1
                            else -> currentSide
                        }
                    }
                }
                val emitted = gate.onSample(
                    observedSide = observedSide,
                    nowMs = SystemClock.uptimeMillis(),
                    debounceMs = 400L,
                )
                if (emitted != null) {
                    side = emitted
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun registerSensor() {
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }

        fun unregisterSensor() {
            sensorManager.unregisterListener(listener)
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registerSensor()
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerSensor()
                Lifecycle.Event.ON_PAUSE -> unregisterSensor()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregisterSensor()
        }
    }
    return side
}

@Composable
internal actual fun VideoWindowRotationEffect() {
    val activity = AndroidPlatformHolder.currentActivity() ?: return
    val useSeamless = isSeamlessRotationVendor
    DisposableEffect(activity, useSeamless) {
        val window = activity.window
        val prevRotationAnimation = window.attributes.rotationAnimation
        val prevCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode
        } else {
            0
        }
        val attrs = window.attributes
        if (useSeamless) {
            attrs.rotationAnimation = WindowManager.LayoutParams.ROTATION_ANIMATION_SEAMLESS
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            attrs.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            attrs.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        window.attributes = attrs
        onDispose {
            val restore = window.attributes
            restore.rotationAnimation = prevRotationAnimation
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                restore.layoutInDisplayCutoutMode = prevCutoutMode
            }
            window.attributes = restore
        }
    }
}

internal actual fun setVideoRotateControlsBridge(enabled: Boolean) = Unit

actual fun setSystemBarsVisible(visible: Boolean) {
    val activity = AndroidPlatformHolder.currentActivity() ?: return
    activity.runOnUiThread {
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (visible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

actual fun setStatusBarDarkIcons(darkIcons: Boolean?) {
    val activity = AndroidPlatformHolder.currentActivity() ?: return
    if (darkIcons == null) return
    activity.runOnUiThread {
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = darkIcons
    }
}

internal actual fun platformSystemBarsApplier(): io.github.suqi8.coui.kmp.utils.CouiSystemBarsApplier? = null

actual fun keepScreenOn(enabled: Boolean) {
    val activity = AndroidPlatformHolder.currentActivity() ?: return
    activity.runOnUiThread {
        if (enabled) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

actual fun readScreenBrightness(): Float {
    val activity = AndroidPlatformHolder.currentActivity() ?: return 0.5f
    val winBrightness = activity.window.attributes.screenBrightness
    if (winBrightness >= 0f) return winBrightness.coerceIn(0f, 1f)
    return runCatching {
        android.provider.Settings.System.getInt(
            activity.contentResolver,
            android.provider.Settings.System.SCREEN_BRIGHTNESS,
        ) / 255f
    }.getOrDefault(0.5f).coerceIn(0f, 1f)
}

internal fun resolveAndroidScreenBrightness(value: Float): Float =
    if (value < 0f) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    else value.coerceIn(0.01f, 1f)

actual fun writeScreenBrightness(value: Float) {
    val activity = AndroidPlatformHolder.currentActivity() ?: return
    val target = resolveAndroidScreenBrightness(value)
    activity.runOnUiThread {
        val lp = activity.window.attributes
        lp.screenBrightness = target
        activity.window.attributes = lp
    }
}

actual fun readSystemVolume(): Float {
    val ctx = AndroidPlatformHolder.appContext ?: return 0.5f
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 0.5f
    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    return (curVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
}

actual fun writeSystemVolume(value: Float) {
    val ctx = AndroidPlatformHolder.appContext ?: return
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val target = (value.coerceIn(0f, 1f) * maxVol).roundToInt().coerceIn(0, maxVol)
    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
}

@Composable
actual fun PlatformBackHandler(
    enabled: Boolean,
    onBack: () -> Unit,
) {
    val routeIsTop = LocalBackRouteIsTop.current
    BackHandler(enabled = enabled && routeIsTop, onBack = onBack)
}

@SuppressLint("MissingPermission")
actual suspend fun platformDeviceCoords(): Pair<Double, Double>? = withContext(ioDispatcher) {
    val ctx = AndroidPlatformHolder.appContext ?: return@withContext null
    val manager = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return@withContext null
    listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    ).mapNotNull { provider ->
        runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
    }.maxByOrNull { it.time }?.let { it.latitude to it.longitude }
}

@Composable
actual fun rememberLocationPermissionRequester(onResult: (Boolean) -> Unit): () -> Unit {
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        currentOnResult(granted)
    }
    return remember(launcher) {
        {
            launcher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }
}

actual fun hasLocationPermission(): Boolean {
    val ctx = AndroidPlatformHolder.appContext ?: return false
    return ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
}

actual fun hsvToArgb(hue: Float, saturation: Float, value: Float): Int =
    AndroidColor.HSVToColor(floatArrayOf(hue, saturation, value))

private val ChipTabCausticDark = Color(0x33FFFFFF)
private val ChipTabCausticBottomOffset = 4.299988.dp
private val ChipTabCausticSdfWidth = 9.22998.dp

private const val CHIP_TAB_CAUSTIC_SHADER = """
uniform float2 in_half;
uniform float in_corner;
uniform float in_bottom;
uniform float in_sdf;
uniform float4 in_color;
uniform float3 in_background;
float RBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + r;
    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;
}
half4 main(float2 pos) {
    float2 pos_optics = pos - in_half - float2(0.0, in_bottom * 0.5);
    float2 halfSizeOptics = in_half + float2(0.0, in_bottom * 0.5);
    float sdf = min(in_sdf, min(in_half.x, in_half.y));
    if (in_color.a <= 0.001 || sdf <= 0.0 || any(greaterThan(abs(pos_optics), halfSizeOptics))) {
        return half4(0.0);
    }
    halfSizeOptics = max(halfSizeOptics - sdf, float2(0.0));
    float cornerOptics = min(in_corner, min(halfSizeOptics.x, halfSizeOptics.y));
    float opticsSdf = RBox(pos_optics, halfSizeOptics, cornerOptics);
    float value = smoothstep(sdf, 0.0, opticsSdf);
    value *= pow(smoothstep(halfSizeOptics.y + sdf, -halfSizeOptics.y - sdf, -pos_optics.y), 18.0);
    value = pow(value, 0.6) * 0.6 + 0.4 * value;
    float gray = clamp((dot(float3(0.299, 0.587, 0.114), in_background) - 0.45) * 0.6, 0.0, 1.0);
    float alpha = in_color.a * value * (1.0 - gray) * (1.0 - gray);
    return half4(in_color.rgb * alpha, alpha);
}
"""

@Composable
actual fun Modifier.platformCausticLight(): Modifier {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return this
    val shaderState = remember {
        runCatching {
            val shader = RuntimeShader(CHIP_TAB_CAUSTIC_SHADER)
            shader to ShaderBrush(shader)
        }.getOrNull()
    } ?: return this
    val cachedLayer = rememberGraphicsLayer()
    val background = COUITheme.colorScheme.background
    return drawWithCache {
        val (shader, brush) = shaderState
        val halfW = size.width / 2f
        val halfH = size.height / 2f
        if (halfW <= 0f || halfH <= 0f) {
            onDrawBehind {}
        } else {
            val bottom = ChipTabCausticBottomOffset.toPx().toInt().toFloat()
            val sdf = ChipTabCausticSdfWidth.toPx().toInt().toFloat()
            val cornerPx = (size.minDimension / 2f) * 1.41421356f
            shader.setFloatUniform("in_half", halfW, halfH)
            shader.setFloatUniform("in_corner", cornerPx)
            shader.setFloatUniform("in_bottom", bottom)
            shader.setFloatUniform("in_sdf", sdf)
            shader.setFloatUniform(
                "in_color",
                ChipTabCausticDark.red,
                ChipTabCausticDark.green,
                ChipTabCausticDark.blue,
                ChipTabCausticDark.alpha,
            )
            shader.setFloatUniform("in_background", background.red, background.green, background.blue)
            val drawSize = Size(size.width, size.height + bottom)
            val cacheSize = IntSize(
                width = ceil(drawSize.width).toInt().coerceAtLeast(1),
                height = ceil(drawSize.height).toInt().coerceAtLeast(1),
            )
            cachedLayer.compositingStrategy = CompositingStrategy.Offscreen
            cachedLayer.blendMode = BlendMode.Plus
            cachedLayer.record(size = cacheSize) {
                drawRect(brush = brush, size = drawSize)
            }
            onDrawBehind {
                if (!cachedLayer.isReleased) {
                    drawLayer(cachedLayer)
                }
            }
        }
    }
}

actual fun defaultWebUserAgent(): String {
    val ctx = AndroidPlatformHolder.appContext
    val raw = ctx?.let { runCatching { WebSettings.getDefaultUserAgent(it) }.getOrNull() }.orEmpty().trim()
    if (raw.isBlank()) return Api.WEB_UA
    return raw
        .replace(Regex(";\\s*wv(?=\\))", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\bVersion/\\S+\\s+", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
}

@Composable
actual fun rememberJsonExportLauncher(
    onResult: (Result<String>?) -> Unit,
): (suggestedFileName: String, content: String, summaryLabel: String) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnResult = rememberUpdatedState(onResult)
    val pending = remember {
        object {
            var content: String = ""
            var summary: String = ""
        }
    }
    val appContext = context.applicationContext
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri == null) {
            currentOnResult.value(null)
            return@rememberLauncherForActivityResult
        }
        val text = pending.content
        val summary = pending.summary
        scope.launch {
            val result = try {
                withContext(ioDispatcher) {
                    appContext.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(text.toByteArray(Charsets.UTF_8))
                        stream.flush()
                    } ?: error("无法写入目标文件")
                }
                Result.success(summary)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                Result.failure(t)
            }
            currentOnResult.value(result)
        }
    }
    return { suggestedFileName, content, summaryLabel ->
        pending.content = content
        pending.summary = summaryLabel
        launcher.launch(suggestedFileName)
    }
}

@Composable
actual fun rememberJsonImportLauncher(
    maxBytes: Long,
    onResult: (Result<String>?) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val currentOnResult = rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) {
            currentOnResult.value(null)
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            val result = try {
                val raw = withContext(ioDispatcher) {
                    appContext.contentResolver.openInputStream(uri)?.use { stream ->
                        val buffer = ByteArray(8192)
                        val out = java.io.ByteArrayOutputStream()
                        var total = 0L
                        while (true) {
                            val read = stream.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > maxBytes) {
                                throw IllegalArgumentException("备份文件过大，已取消读取")
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toString(Charsets.UTF_8.name())
                    } ?: error("无法读取所选文件")
                }
                Result.success(raw)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                Result.failure(t)
            }
            currentOnResult.value(result)
        }
    }
    return {
        launcher.launch(arrayOf("application/json", "text/plain", "*/*"))
    }
}

@Composable
actual fun rememberWindowSafeAreaInsets(): SafeAreaInsetsDp {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val insets = WindowInsets.displayCutout.union(WindowInsets.systemBars)
    return SafeAreaInsetsDp(
        left = with(density) { insets.getLeft(density, layoutDirection).toDp() },
        top = with(density) { insets.getTop(density).toDp() },
        right = with(density) { insets.getRight(density, layoutDirection).toDp() },
        bottom = with(density) { insets.getBottom(density).toDp() },
    )
}

@Composable
actual fun rememberDuoWindowGeometry(): DuoWindowGeometry =
    DuoWindowGeometry(safeArea = rememberWindowSafeAreaInsets())

@Composable
actual fun rememberVideoChromeInsets(
    screenWidthDp: Float,
    screenHeightDp: Float,
    isLandscape: Boolean,
): VideoChromeInsets {
    val view = LocalView.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    var layoutRev by remember(view) { mutableIntStateOf(0) }
    DisposableEffect(view) {
        val listener = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            layoutRev++
        }
        view.addOnLayoutChangeListener(listener)
        onDispose {
            view.removeOnLayoutChangeListener(listener)
        }
    }

    val statusTopPx = WindowInsets.statusBars.getTop(density)
    val cutoutTopPx = WindowInsets.displayCutout.getTop(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val navLeftPx = WindowInsets.navigationBars.getLeft(density, layoutDirection)
    val navRightPx = WindowInsets.navigationBars.getRight(density, layoutDirection)
    val pxPerDp = density.density.coerceAtLeast(1f)

    return remember(
        layoutRev,
        screenWidthDp,
        screenHeightDp,
        isLandscape,
        statusTopPx,
        cutoutTopPx,
        navBottomPx,
        navLeftPx,
        navRightPx,
        pxPerDp,
    ) {
        val rawInsets = view.rootWindowInsets
        val compat = rawInsets?.let { WindowInsetsCompat.toWindowInsetsCompat(it, view) }
        val cornerRadii = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && rawInsets != null) {
            ScreenCornerRadiiDp(
                topLeft = (rawInsets.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT)?.radius ?: 0) / pxPerDp,
                topRight = (rawInsets.getRoundedCorner(RoundedCorner.POSITION_TOP_RIGHT)?.radius ?: 0) / pxPerDp,
                bottomLeft = (rawInsets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT)?.radius ?: 0) / pxPerDp,
                bottomRight = (rawInsets.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_RIGHT)?.radius ?: 0) / pxPerDp,
            )
        } else {
            ScreenCornerRadiiDp(24f, 24f, 24f, 24f)
        }
        val cutouts = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            compat?.displayCutout?.boundingRects.orEmpty().map { rect ->
                CutoutRectDp(
                    left = rect.left / pxPerDp,
                    top = rect.top / pxPerDp,
                    right = rect.right / pxPerDp,
                    bottom = rect.bottom / pxPerDp,
                )
            }
        } else {
            emptyList()
        }
        val matchesViewOrientation = view.width <= 0 || ((view.width >= view.height) == isLandscape)
        val effectiveW = if (matchesViewOrientation && view.width > 0) view.width / pxPerDp else screenWidthDp
        val effectiveH = if (matchesViewOrientation && view.height > 0) view.height / pxPerDp else screenHeightDp
        val effectiveTopDp = if (!matchesViewOrientation) {
            if (isLandscape) 0f else max(statusTopPx, cutoutTopPx) / pxPerDp
        } else {
            (if (isLandscape) statusTopPx else max(statusTopPx, cutoutTopPx)) / pxPerDp
        }
        val effectiveBottomDp = if (!matchesViewOrientation && isLandscape) 0f else navBottomPx / pxPerDp
        resolveVideoChromeInsets(
            isLandscape = isLandscape,
            screenWidthDp = effectiveW,
            screenHeightDp = effectiveH,
            statusBarTopDp = effectiveTopDp,
            navBarBottomDp = effectiveBottomDp,
            navBarLeftDp = if (matchesViewOrientation) navLeftPx / pxPerDp else 0f,
            navBarRightDp = if (matchesViewOrientation) navRightPx / pxPerDp else 0f,
            cornerRadii = cornerRadii,
            cutouts = if (matchesViewOrientation) cutouts else emptyList(),
        )
    }
}
