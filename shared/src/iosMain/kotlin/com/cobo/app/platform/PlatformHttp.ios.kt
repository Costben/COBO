@file:OptIn(ExperimentalForeignApi::class)

package com.cobo.app.platform

import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.asImage
import coil3.decode.DecodeResult
import coil3.decode.Decoder
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.SourceFetchResult
import coil3.map.Mapper
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.Options
import coil3.request.maxBitmapSize
import coil3.size.Dimension
import coil3.size.Precision
import coil3.size.Scale
import coil3.size.isOriginal
import coil3.size.pxOrElse
import okio.Path.Companion.toPath
import okio.use
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Canvas as SkiaCanvas
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.SamplingMode
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpSend
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.plugin
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.forms.formData
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.prepareGet
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsChannel
import io.ktor.client.statement.readRawBytes
import io.ktor.utils.io.readAvailable
import io.ktor.http.ContentType
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders
import io.ktor.http.Parameters
import io.ktor.http.content.ByteArrayContent
import io.ktor.http.contentType
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.fileHandleForWritingAtPath
import kotlin.concurrent.Volatile

actual object PlatformHttp {
    @Volatile
    actual var cookieSink: ((url: String, host: String, setCookies: List<String>, hadAuthCookie: Boolean) -> Unit)? = null

    private fun buildClient(followRedirects: Boolean): HttpClient = HttpClient(Darwin) {
        this.followRedirects = followRedirects
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 60_000
            socketTimeoutMillis = 25_000
        }
        engine {
            configureRequest {
                setAllowsCellularAccess(true)
            }
        }
    }

    private val client: HttpClient by lazy { buildClient(followRedirects = true) }
    private val noRedirectClient: HttpClient by lazy { buildClient(followRedirects = false) }

    private suspend fun toResponse(
        requestUrl: String,
        requestHeaders: Map<String, String>,
        resp: HttpResponse,
    ): PlatformHttpResponse {
        val rawBytes = resp.readRawBytes()
        val text = rawBytes.decodeToString()
        val allHeaders = LinkedHashMap<String, List<String>>()
        resp.headers.names().forEach { name ->
            allHeaders[name] = resp.headers.getAll(name).orEmpty()
        }
        val setCookies = resp.headers.getAll(HttpHeaders.SetCookie).orEmpty()
        if (setCookies.isNotEmpty()) {
            val host = parseUrlHost(requestUrl)
            val hadAuth = requestHeaders.entries.any { (k, v) ->
                k.equals("Cookie", ignoreCase = true) && v.contains("SUB=")
            }
            runCatching { cookieSink?.invoke(requestUrl, host, setCookies, hadAuth) }
        }
        val location = resp.headers[HttpHeaders.Location]
        return PlatformHttpResponse(
            code = resp.status.value,
            bodyText = text,
            bodyBytes = rawBytes,
            headers = allHeaders,
            setCookies = setCookies,
            location = location,
        )
    }

    actual suspend fun get(
        url: String,
        headers: Map<String, String>,
        followRedirects: Boolean,
    ): PlatformHttpResponse = withContext(ioDispatcher) {
        val targetClient = if (followRedirects) client else noRedirectClient
        val resp = targetClient.get(url) {
            headers.forEach { (k, v) -> header(k, v) }
        }
        toResponse(url, headers, resp)
    }

    actual suspend fun getPrefix(
        url: String,
        headers: Map<String, String>,
        maxBytes: Int,
    ): PlatformHttpResponse = withContext(ioDispatcher) {
        val cap = maxBytes.coerceAtLeast(1)
        val mergedHeaders = LinkedHashMap<String, String>(headers.size + 1).apply {
            putAll(headers)
            if (keys.none { it.equals("Range", ignoreCase = true) }) {
                put("Range", "bytes=0-${cap - 1}")
            }
        }
        client.prepareGet(url) {
            mergedHeaders.forEach { (k, v) -> header(k, v) }
        }.execute { resp ->
            val channel = resp.bodyAsChannel()
            val buf = ByteArray(cap)
            var total = 0
            while (total < cap) {
                val n = channel.readAvailable(buf, total, cap - total)
                if (n <= 0) break
                total += n
            }
            val rawBytes = if (total == buf.size) buf else buf.copyOf(total)
            val allHeaders = LinkedHashMap<String, List<String>>()
            resp.headers.names().forEach { name ->
                allHeaders[name] = resp.headers.getAll(name).orEmpty()
            }
            PlatformHttpResponse(
                code = resp.status.value,
                bodyText = rawBytes.decodeToString(),
                bodyBytes = rawBytes,
                headers = allHeaders,
                setCookies = resp.headers.getAll(HttpHeaders.SetCookie).orEmpty(),
                location = resp.headers[HttpHeaders.Location],
            )
        }
    }

    actual suspend fun postForm(
        url: String,
        form: Map<String, String>,
        headers: Map<String, String>,
    ): PlatformHttpResponse = withContext(ioDispatcher) {
        val resp = client.post(url) {
            headers.forEach { (k, v) -> header(k, v) }
            setBody(
                FormDataContent(
                    Parameters.build {
                        form.forEach { (k, v) -> append(k, v) }
                    },
                ),
            )
        }
        toResponse(url, headers, resp)
    }

    actual suspend fun postJson(
        url: String,
        jsonBody: String,
        headers: Map<String, String>,
    ): PlatformHttpResponse = withContext(ioDispatcher) {
        val resp = client.post(url) {
            headers.forEach { (k, v) -> header(k, v) }
            contentType(ContentType.Application.Json)
            setBody(jsonBody)
        }
        toResponse(url, headers, resp)
    }

    actual suspend fun postBytes(
        url: String,
        bytes: ByteArray,
        contentType: String,
        headers: Map<String, String>,
    ): PlatformHttpResponse = withContext(ioDispatcher) {
        val parsedType = runCatching { ContentType.parse(contentType) }
            .getOrDefault(ContentType.Application.OctetStream)
        val resp = client.post(url) {
            headers.forEach { (k, v) -> header(k, v) }
            setBody(ByteArrayContent(bytes, parsedType))
        }
        toResponse(url, headers, resp)
    }

    actual suspend fun postMultipart(
        url: String,
        fields: Map<String, String>,
        fileField: String?,
        fileName: String?,
        fileBytes: ByteArray?,
        fileMime: String?,
        headers: Map<String, String>,
    ): PlatformHttpResponse = withContext(ioDispatcher) {
        val resp = client.post(url) {
            headers.forEach { (k, v) -> header(k, v) }
            setBody(
                MultiPartFormDataContent(
                    formData {
                        fields.forEach { (k, v) -> append(k, v) }
                        if (!fileField.isNullOrBlank() && fileBytes != null) {
                            append(
                                key = fileField,
                                value = fileBytes,
                                headers = Headers.build {
                                    append(HttpHeaders.ContentType, fileMime ?: "application/octet-stream")
                                    append(HttpHeaders.ContentDisposition, "filename=\"${fileName ?: "file"}\"")
                                },
                            )
                        }
                    },
                ),
            )
        }
        toResponse(url, headers, resp)
    }

    actual suspend fun downloadBytes(
        url: String,
        headers: Map<String, String>,
    ): ByteArray? = withContext(ioDispatcher) {
        runCatching {
            val resp = client.get(url) {
                headers.forEach { (k, v) -> header(k, v) }
            }
            if (resp.status.value in 200..299) resp.readRawBytes() else null
        }.getOrNull()
    }

    actual suspend fun downloadBytesWithType(
        url: String,
        headers: Map<String, String>,
    ): DownloadedBytes? = withContext(ioDispatcher) {
        try {
            val resp = client.get(url) {
                headers.forEach { (k, v) -> header(k, v) }
            }
            if (resp.status.value !in 200..299) return@withContext null
            val bytes = resp.readRawBytes()
            val contentType = resp.headers[HttpHeaders.ContentType].orEmpty()
            DownloadedBytes(bytes = bytes, contentType = contentType)
        } catch (c: CancellationException) {
            throw c
        } catch (_: Throwable) {
            null
        }
    }

    internal suspend fun downloadToLocalFile(
        url: String,
        headers: Map<String, String>,
        suggestedFileName: String,
        mimeType: String,
        destDirPath: String,
        onProgress: (Long, Long) -> Unit,
    ): SavedChatFile = withContext(ioDispatcher) {
        var currentUrl = url
        var currentHeaders = headers
        repeat(6) { hop ->
            val result = noRedirectClient.prepareGet(currentUrl) {
                currentHeaders.forEach { (k, v) -> if (v.isNotBlank()) header(k, v) }
            }.execute { resp ->
                if (resp.status.value in listOf(301, 302, 303, 307, 308)) {
                    val loc = resp.headers[HttpHeaders.Location]?.trim().orEmpty()
                    if (loc.isBlank() || hop == 5) {
                        throw IllegalStateException("文件重定向异常（HTTP ${resp.status.value}）")
                    }
                    val nextUrl = when {
                        loc.startsWith("http://", true) || loc.startsWith("https://", true) -> loc
                        loc.startsWith("//") -> "https:$loc"
                        loc.startsWith("/") -> {
                            val scheme = currentUrl.substringBefore("://", "https")
                            val host = parseUrlHost(currentUrl)
                            "$scheme://$host$loc"
                        }
                        else -> loc
                    }
                    val nextHost = parseUrlHost(nextUrl)
                    currentUrl = nextUrl
                    if (!com.cobo.app.data.CookieVault.isWeibo(nextHost)) {
                        currentHeaders = currentHeaders.filterKeys {
                            !it.equals("Cookie", true) && !it.equals("Origin", true) && !it.equals("Referer", true)
                        }
                    }
                    null
                } else {
                    if (resp.status.value !in 200..299) {
                        throw IllegalStateException("下载失败（HTTP ${resp.status.value}）")
                    }
                    val headerMime = resp.headers[HttpHeaders.ContentType]?.substringBefore(';')?.trim().orEmpty()
                    val dispName = com.cobo.app.data.extractContentDispositionFileName(
                        resp.headers[HttpHeaders.ContentDisposition],
                    )
                    val rawName = dispName?.ifBlank { suggestedFileName } ?: suggestedFileName
                    val finalMime = when {
                        headerMime.isNotBlank() && !headerMime.equals("application/octet-stream", true) -> headerMime
                        mimeType.isNotBlank() && !mimeType.equals("application/octet-stream", true) -> mimeType
                        else -> com.cobo.app.data.guessChatFileMimeType(rawName)
                    }
                    val fidHint = currentUrl.substringAfter("fid=", "").substringBefore('&')
                    val displayName = com.cobo.app.data.sanitizeChatFileName(rawName, fidHint, finalMime)
                    if (headerMime.equals("application/json", true) && !displayName.endsWith(".json", true)) {
                        val errBody = resp.readRawBytes().decodeToString()
                        val msg = runCatching {
                            com.cobo.app.json.JSONObject(errBody).optString("error").ifBlank { "文件鉴权失败或已失效" }
                        }.getOrDefault("文件鉴权失败或已失效")
                        throw IllegalStateException(msg)
                    }
                    val dir = PlatformFile(destDirPath)
                    dir.mkdirs()
                    val destFile = dir.child(displayName)
                    val fm = NSFileManager.defaultManager
                    if (fm.fileExistsAtPath(destFile.path)) {
                        fm.removeItemAtPath(destFile.path, error = null)
                    }
                    fm.createFileAtPath(destFile.path, contents = null, attributes = null)
                    val handle = NSFileHandle.fileHandleForWritingAtPath(destFile.path)
                        ?: throw IllegalStateException("无法创建下载文件")
                    val total = resp.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1L
                    val channel = resp.bodyAsChannel()
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = 0L
                    try {
                        while (true) {
                            val read = channel.readAvailable(buffer, 0, buffer.size)
                            if (read < 0) break
                            if (read == 0) continue
                            val chunk = if (read == buffer.size) buffer else buffer.copyOf(read)
                            if (!handle.writeData(chunk.toNSData(), error = null)) {
                                throw IllegalStateException("写入文件失败")
                            }
                            downloaded += read
                            onProgress(downloaded, total)
                        }
                    } catch (t: Throwable) {
                        handle.closeAndReturnError(null)
                        fm.removeItemAtPath(destFile.path, error = null)
                        throw t
                    }
                    handle.closeAndReturnError(null)
                    SavedChatFile(
                        localRef = destFile.path,
                        displayName = displayName,
                        mimeType = finalMime,
                        sizeBytes = downloaded,
                    )
                }
            }
            if (result != null) return@withContext result
        }
        throw IllegalStateException("文件重定向次数过多")
    }

    @OptIn(ExperimentalCoilApi::class)
    actual fun installCoilImageLoader(
        weiboHeadersProvider: (host: String) -> Map<String, String>,
    ) {
        val imageHttpClient = HttpClient(Darwin) {
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                requestTimeoutMillis = 30_000
                socketTimeoutMillis = 25_000
            }
        }
        imageHttpClient.plugin(HttpSend).intercept { request ->
            val host = request.url.host.lowercase()
            val extra = weiboHeadersProvider(host)
            extra.forEach { (k, v) ->
                if (!request.headers.contains(k) && v.isNotBlank()) {
                    request.headers.append(k, v)
                }
            }
            execute(request)
        }
        SingletonImageLoader.setSafe { ctx ->
            val cachePath = appCacheDir().child("coil_cache").apply { mkdirs() }.path.toPath()
            ImageLoader.Builder(ctx)
                .memoryCache {
                    MemoryCache.Builder()
                        .maxSizeBytes(128L * 1024L * 1024L)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(cachePath)
                        .maxSizeBytes(200L * 1024L * 1024L)
                        .build()
                }
                .components {
                    add(
                        object : Mapper<PlatformUri, ByteArray> {
                            override fun map(data: PlatformUri, options: Options): ByteArray? =
                                PickedMediaRegistry.readBytes(data)
                        },
                    )
                    add(
                        object : Mapper<String, ByteArray> {
                            override fun map(data: String, options: Options): ByteArray? =
                                if (data.startsWith("cobo-picked://")) PickedMediaRegistry.get(data)?.bytes else null
                        },
                    )
                    add(KtorNetworkFetcherFactory(imageHttpClient))
                    add(LinearSkiaImageDecoder.Factory())
                }
                .build()
        }
    }
}

private val DownscaleSampling: SamplingMode = FilterMipmap(FilterMode.LINEAR, MipmapMode.LINEAR)

private class LinearSkiaImageDecoder(
    private val source: ImageSource,
    private val options: Options,
) : Decoder {

    override suspend fun decode(): DecodeResult {
        val bytes = source.source().use { it.readByteArray() }
        val image = SkiaImage.makeFromEncoded(bytes)
        val bitmap: Bitmap
        val isSampled: Boolean
        try {
            val srcWidth = image.width
            val srcHeight = image.height
            if (srcWidth <= 0 || srcHeight <= 0) error("Invalid image dimensions: ${srcWidth}x$srcHeight")
            var dstWidth = if (options.size.isOriginal) {
                srcWidth
            } else {
                options.size.width.pxOrElse {
                    if (options.scale == Scale.FILL) Int.MIN_VALUE else Int.MAX_VALUE
                }
            }
            var dstHeight = if (options.size.isOriginal) {
                srcHeight
            } else {
                options.size.height.pxOrElse {
                    if (options.scale == Scale.FILL) Int.MIN_VALUE else Int.MAX_VALUE
                }
            }
            val maxSize = options.maxBitmapSize
            val maxW = maxSize.width
            val maxH = maxSize.height
            if (maxW is Dimension.Pixels && dstWidth != Int.MIN_VALUE && dstWidth != Int.MAX_VALUE) {
                dstWidth = dstWidth.coerceAtMost(maxW.px)
            }
            if (maxH is Dimension.Pixels && dstHeight != Int.MIN_VALUE && dstHeight != Int.MAX_VALUE) {
                dstHeight = dstHeight.coerceAtMost(maxH.px)
            }

            val widthPercent = dstWidth / srcWidth.toDouble()
            val heightPercent = dstHeight / srcHeight.toDouble()
            var multiplier = when (options.scale) {
                Scale.FILL -> maxOf(widthPercent, heightPercent)
                Scale.FIT -> minOf(widthPercent, heightPercent)
            }
            if (maxW is Dimension.Pixels) {
                multiplier = multiplier.coerceAtMost(maxW.px / srcWidth.toDouble())
            }
            if (maxH is Dimension.Pixels) {
                multiplier = multiplier.coerceAtMost(maxH.px / srcHeight.toDouble())
            }
            if (options.precision == Precision.INEXACT) {
                multiplier = multiplier.coerceAtMost(1.0)
            }

            val outWidth = (multiplier * srcWidth).toInt().coerceAtLeast(1)
            val outHeight = (multiplier * srcHeight).toInt().coerceAtLeast(1)
            val samplingMode = when {
                outWidth == srcWidth && outHeight == srcHeight -> SamplingMode.DEFAULT
                outWidth < srcWidth || outHeight < srcHeight -> DownscaleSampling
                else -> SamplingMode.LINEAR
            }

            bitmap = Bitmap()
            bitmap.allocN32Pixels(outWidth, outHeight)
            val canvas = SkiaCanvas(bitmap)
            try {
                canvas.drawImageRect(
                    image = image,
                    srcLeft = 0f,
                    srcTop = 0f,
                    srcRight = srcWidth.toFloat(),
                    srcBottom = srcHeight.toFloat(),
                    dstLeft = 0f,
                    dstTop = 0f,
                    dstRight = outWidth.toFloat(),
                    dstBottom = outHeight.toFloat(),
                    samplingMode = samplingMode,
                    paint = null,
                    strict = false,
                )
            } finally {
                canvas.close()
            }
            bitmap.setImmutable()
            isSampled = outWidth < srcWidth || outHeight < srcHeight
        } finally {
            image.close()
        }
        return DecodeResult(
            image = bitmap.asImage(),
            isSampled = isSampled,
        )
    }

    class Factory : Decoder.Factory {
        override fun create(
            result: SourceFetchResult,
            options: Options,
            imageLoader: ImageLoader,
        ): Decoder = LinearSkiaImageDecoder(result.source, options)
    }
}
