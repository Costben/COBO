package com.cobo.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asComposeCanvas
import androidx.compose.ui.graphics.asComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.logDebug
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.interpretCPointer
import kotlinx.cinterop.objcPtr
import org.jetbrains.skia.BackendRenderTarget
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Color
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorInfo
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.DirectContext
import org.jetbrains.skia.ImageInfo
import org.jetbrains.skia.Paint
import org.jetbrains.skia.RRect
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.jetbrains.skia.SurfaceColorFormat
import org.jetbrains.skia.SurfaceOrigin
import platform.Metal.MTLCommandQueueProtocol
import platform.Metal.MTLCreateSystemDefaultDevice
import platform.Metal.MTLDeviceProtocol
import platform.Metal.MTLPixelFormatBGRA8Unorm
import platform.Metal.MTLRegionMake2D
import platform.Metal.MTLStorageModeShared
import platform.Metal.MTLTextureDescriptor
import platform.Metal.MTLTextureProtocol
import platform.Metal.MTLTextureUsageRenderTarget
import platform.Metal.MTLTextureUsageShaderRead
import platform.Metal.MTLTextureUsageShaderWrite
import platform.MetalPerformanceShaders.MPSImageBilinearScale
import platform.MetalPerformanceShaders.MPSImageEdgeModeClamp
import platform.MetalPerformanceShaders.MPSImageGaussianBlur
import kotlin.math.roundToInt
import kotlin.math.sqrt

internal actual val platformUsesNativeOffscreenLayerCache: Boolean = false

@OptIn(ExperimentalForeignApi::class)
private object IosMetalTransitionEngine {
    private const val MAX_RASTER_LONG_EDGE_PX = 3072
    private const val LIGHT_DOWNSCALE = 0.5f
    private const val MID_DOWNSCALE = 0.35f
    private const val MAX_LIGHT_LONG_EDGE_PX = 1536
    private const val BLUR_SIGMA_SCALE = 0.57735f

    private class RasterTarget(
        val surface: Surface,
        val sharedTexture: MTLTextureProtocol?,
        val backendRT: BackendRenderTarget?,
    ) {
        fun close() {
            surface.close()
            backendRT?.close()
        }
    }

    private class BackdropTierSet(
        val lightW: Int,
        val lightH: Int,
        val midW: Int,
        val midH: Int,
        val srcSurface: Surface,
        val srcTexture: MTLTextureProtocol,
        val srcBackendRT: BackendRenderTarget,
        val lightTexture: MTLTextureProtocol,
        val midSrcTexture: MTLTextureProtocol,
        val midTexture: MTLTextureProtocol,
        val heavyTexture: MTLTextureProtocol,
    ) {
        fun close() {
            srcSurface.close()
            srcBackendRT.close()
        }
    }

    private val device: MTLDeviceProtocol? by lazy(LazyThreadSafetyMode.NONE) {
        MTLCreateSystemDefaultDevice()
    }

    private val commandQueue: MTLCommandQueueProtocol? by lazy(LazyThreadSafetyMode.NONE) {
        device?.newCommandQueue()
    }

    private val context: DirectContext? by lazy(LazyThreadSafetyMode.NONE) {
        val dev = device ?: return@lazy null
        val queue = commandQueue ?: return@lazy null
        runCatching { DirectContext.makeMetal(dev.objcPtr(), queue.objcPtr()) }.getOrNull()
    }

    private val bilinearScale: MPSImageBilinearScale? by lazy(LazyThreadSafetyMode.NONE) {
        val dev = device ?: return@lazy null
        MPSImageBilinearScale(device = dev).apply {
            edgeMode = MPSImageEdgeModeClamp
        }
    }

    private val drawScope = CanvasDrawScope()
    private val rasterTargets = LinkedHashMap<Long, RasterTarget>(4)
    private val backdropSets = LinkedHashMap<Long, BackdropTierSet>(2)
    private val blurKernels = HashMap<Int, MPSImageGaussianBlur>(16)

    // 记录最近一次 rasterizeLayer 对应的显存 MTLTexture，紧接着生成底层模糊时可直接 GPU 零拷贝复用。
    private var lastRasterBitmap: ImageBitmap? = null
    private var lastRasterTexture: MTLTextureProtocol? = null

    private fun composeBlurRadiusToSigma(radiusPx: Float): Float =
        if (radiusPx > 0f) radiusPx * BLUR_SIGMA_SCALE + 0.5f else 0f

    private fun obtainBlurKernel(dev: MTLDeviceProtocol, sigma: Float): MPSImageGaussianBlur {
        val clamped = sigma.coerceAtLeast(0.5f)
        val key = (clamped * 4f).roundToInt().coerceAtLeast(2)
        blurKernels[key]?.let { return it }
        if (blurKernels.size >= 24) {
            blurKernels.clear()
        }
        return MPSImageGaussianBlur(device = dev, sigma = key / 4f).apply {
            edgeMode = MPSImageEdgeModeClamp
            blurKernels[key] = this
        }
    }

    private fun computeTierSigmas(
        maxBlurRadiusPx: Float,
        lightScale: Float,
        midScale: Float,
    ): Triple<Float, Float, Float> {
        val full1 = composeBlurRadiusToSigma(maxBlurRadiusPx * BackdropLightPivot)
        val full2 = composeBlurRadiusToSigma(maxBlurRadiusPx * BackdropMidPivot)
        val full3 = composeBlurRadiusToSigma(maxBlurRadiusPx)

        val sigma1Light = (full1 * lightScale).coerceAtLeast(0.5f)
        val sigma1Mid = (full1 * midScale).coerceAtLeast(0.5f)
        val sigma2Mid = (full2 * midScale).coerceAtLeast(sigma1Mid + 0.5f)
        val sigma3Mid = (full3 * midScale).coerceAtLeast(sigma2Mid + 0.5f)

        val delta12Mid = sqrt((sigma2Mid * sigma2Mid - sigma1Mid * sigma1Mid).coerceAtLeast(0.25f))
        val delta23Mid = sqrt((sigma3Mid * sigma3Mid - sigma2Mid * sigma2Mid).coerceAtLeast(0.25f))
        return Triple(sigma1Light, delta12Mid, delta23Mid)
    }

    private fun newSharedTexture(
        dev: MTLDeviceProtocol,
        w: Int,
        h: Int,
        usage: ULong,
    ): MTLTextureProtocol? {
        val desc = MTLTextureDescriptor.texture2DDescriptorWithPixelFormat(
            pixelFormat = MTLPixelFormatBGRA8Unorm,
            width = w.toULong(),
            height = h.toULong(),
            mipmapped = false,
        )
        desc.storageMode = MTLStorageModeShared
        desc.usage = usage
        return dev.newTextureWithDescriptor(desc)
    }

    private fun createRasterTarget(ctx: DirectContext, w: Int, h: Int): RasterTarget? {
        val dev = device
        if (dev != null) {
            val shared = runCatching {
                val tex = newSharedTexture(
                    dev = dev,
                    w = w,
                    h = h,
                    usage = MTLTextureUsageRenderTarget or MTLTextureUsageShaderRead,
                ) ?: return@runCatching null
                val rt = BackendRenderTarget.makeMetal(w, h, tex.objcPtr())
                val surf = Surface.makeFromBackendRenderTarget(
                    context = ctx,
                    rt = rt,
                    origin = SurfaceOrigin.TOP_LEFT,
                    colorFormat = SurfaceColorFormat.BGRA_8888,
                    colorSpace = ColorSpace.sRGB,
                    surfaceProps = null,
                )
                if (surf == null) {
                    rt.close()
                    null
                } else {
                    RasterTarget(surface = surf, sharedTexture = tex, backendRT = rt)
                }
            }.getOrNull()
            if (shared != null) return shared
        }
        val fallbackInfo = ImageInfo(ColorInfo(ColorType.N32, ColorAlphaType.PREMUL, ColorSpace.sRGB), w, h)
        val fallbackSurface = runCatching {
            Surface.makeRenderTarget(ctx, budgeted = true, imageInfo = fallbackInfo)
        }.getOrNull() ?: return null
        return RasterTarget(surface = fallbackSurface, sharedTexture = null, backendRT = null)
    }

    private fun obtainRasterTarget(ctx: DirectContext, w: Int, h: Int): RasterTarget? {
        val key = (w.toLong() shl 32) or (h.toLong() and 0xFFFFFFFFL)
        rasterTargets[key]?.let { return it }
        if (rasterTargets.size >= 4) {
            val oldest = rasterTargets.keys.first()
            val removed = rasterTargets.remove(oldest)
            if (removed != null && removed.sharedTexture === lastRasterTexture) {
                lastRasterBitmap = null
                lastRasterTexture = null
            }
            removed?.close()
        }
        val created = createRasterTarget(ctx, w, h) ?: return null
        rasterTargets[key] = created
        return created
    }

    private fun evictRasterTarget(w: Int, h: Int) {
        val key = (w.toLong() shl 32) or (h.toLong() and 0xFFFFFFFFL)
        val removed = rasterTargets.remove(key)
        if (removed != null && removed.sharedTexture === lastRasterTexture) {
            lastRasterBitmap = null
            lastRasterTexture = null
        }
        removed?.close()
    }

    private fun createBackdropTierSet(
        dev: MTLDeviceProtocol,
        ctx: DirectContext,
        lightW: Int,
        lightH: Int,
        midW: Int,
        midH: Int,
    ): BackdropTierSet? = runCatching {
        val srcTex = newSharedTexture(
            dev = dev,
            w = lightW,
            h = lightH,
            usage = MTLTextureUsageRenderTarget or MTLTextureUsageShaderRead or MTLTextureUsageShaderWrite,
        ) ?: return@runCatching null
        val rwUsage = MTLTextureUsageShaderRead or MTLTextureUsageShaderWrite
        val lightTex = newSharedTexture(dev, lightW, lightH, rwUsage) ?: return@runCatching null
        val midSrcTex = newSharedTexture(dev, midW, midH, rwUsage) ?: return@runCatching null
        val midTex = newSharedTexture(dev, midW, midH, rwUsage) ?: return@runCatching null
        val heavyTex = newSharedTexture(dev, midW, midH, rwUsage) ?: return@runCatching null
        val rt = BackendRenderTarget.makeMetal(lightW, lightH, srcTex.objcPtr())
        val surf = Surface.makeFromBackendRenderTarget(
            context = ctx,
            rt = rt,
            origin = SurfaceOrigin.TOP_LEFT,
            colorFormat = SurfaceColorFormat.BGRA_8888,
            colorSpace = ColorSpace.sRGB,
            surfaceProps = null,
        )
        if (surf == null) {
            rt.close()
            return@runCatching null
        }
        BackdropTierSet(
            lightW = lightW,
            lightH = lightH,
            midW = midW,
            midH = midH,
            srcSurface = surf,
            srcTexture = srcTex,
            srcBackendRT = rt,
            lightTexture = lightTex,
            midSrcTexture = midSrcTex,
            midTexture = midTex,
            heavyTexture = heavyTex,
        )
    }.getOrNull()

    private fun obtainBackdropTierSet(
        dev: MTLDeviceProtocol,
        ctx: DirectContext,
        lightW: Int,
        lightH: Int,
        midW: Int,
        midH: Int,
    ): BackdropTierSet? {
        val key = (lightW.toLong() shl 32) or (lightH.toLong() and 0xFFFFFFFFL)
        backdropSets[key]?.let { return it }
        if (backdropSets.size >= 2) {
            val oldest = backdropSets.keys.first()
            backdropSets.remove(oldest)?.close()
        }
        val created = createBackdropTierSet(dev, ctx, lightW, lightH, midW, midH) ?: return null
        backdropSets[key] = created
        return created
    }

    private fun evictBackdropTierSet(lightW: Int, lightH: Int) {
        val key = (lightW.toLong() shl 32) or (lightH.toLong() and 0xFFFFFFFFL)
        backdropSets.remove(key)?.close()
    }

    private fun readSharedTextureToImageBitmap(
        texture: MTLTextureProtocol,
        w: Int,
        h: Int,
    ): ImageBitmap? {
        val imageInfo = ImageInfo(ColorInfo(ColorType.BGRA_8888, ColorAlphaType.PREMUL, ColorSpace.sRGB), w, h)
        val bitmap = Bitmap()
        if (!bitmap.allocPixelsFlags(imageInfo, zeroPixels = false)) {
            bitmap.close()
            return null
        }
        val pixmap = bitmap.peekPixels()
        val dstPtr = pixmap?.let { interpretCPointer<ByteVar>(it.addr) }
        if (pixmap == null || dstPtr == null) {
            bitmap.close()
            return null
        }
        texture.getBytes(
            pixelBytes = dstPtr,
            bytesPerRow = pixmap.rowBytes.toULong(),
            fromRegion = MTLRegionMake2D(0uL, 0uL, w.toULong(), h.toULong()),
            mipmapLevel = 0uL,
        )
        bitmap.setImmutable()
        return bitmap.asComposeImageBitmap()
    }

    fun warmup(maxBlurRadiusPx: Float) {
        val dev = device ?: return
        val queue = commandQueue ?: return
        val ctx = context ?: return
        val scaler = bilinearScale ?: return
        val set = createBackdropTierSet(dev, ctx, 64, 64, 44, 44) ?: return
        val paint = Paint()
        try {
            val canvas = set.srcSurface.canvas
            canvas.clear(Color.TRANSPARENT)
            paint.color = Color.WHITE
            canvas.drawRect(Rect.makeXYWH(8f, 8f, 48f, 48f), paint)
            canvas.drawRRect(RRect.makeXYWH(10f, 10f, 44f, 44f, 12f), paint)
            set.srcSurface.flushAndSubmit(syncCpu = false)
            val (s1, d12, d23) = computeTierSigmas(
                maxBlurRadiusPx = maxBlurRadiusPx.coerceAtLeast(30f),
                lightScale = LIGHT_DOWNSCALE,
                midScale = MID_DOWNSCALE,
            )
            val cmdBuf = queue.commandBuffer()
            if (cmdBuf != null) {
                obtainBlurKernel(dev, s1).encodeToCommandBuffer(
                    commandBuffer = cmdBuf,
                    sourceTexture = set.srcTexture,
                    destinationTexture = set.lightTexture,
                )
                scaler.encodeToCommandBuffer(
                    commandBuffer = cmdBuf,
                    sourceTexture = set.lightTexture,
                    destinationTexture = set.midSrcTexture,
                )
                obtainBlurKernel(dev, d12).encodeToCommandBuffer(
                    commandBuffer = cmdBuf,
                    sourceTexture = set.midSrcTexture,
                    destinationTexture = set.midTexture,
                )
                obtainBlurKernel(dev, d23).encodeToCommandBuffer(
                    commandBuffer = cmdBuf,
                    sourceTexture = set.midTexture,
                    destinationTexture = set.heavyTexture,
                )
                cmdBuf.commit()
            }
        } catch (_: Throwable) {
            // 预热失败不影响运行时按需初始化。
        } finally {
            paint.close()
            set.close()
        }
    }

    fun rasterizeLayer(
        drawScopeHost: DrawScope,
        layer: GraphicsLayer,
        scale: Float,
    ): ImageBitmap? {
        val ctx = context ?: return null
        val srcW = layer.size.width
        val srcH = layer.size.height
        if (srcW <= 0 || srcH <= 0 || layer.isReleased) return null
        val clampedScale = scale.coerceIn(0.1f, 1f)
        val maxDim = maxOf(srcW, srcH)
        val capScale = if (maxDim > MAX_RASTER_LONG_EDGE_PX) {
            MAX_RASTER_LONG_EDGE_PX.toFloat() / maxDim.toFloat()
        } else {
            1f
        }
        val effectiveScale = minOf(clampedScale, capScale)
        val w = (srcW * effectiveScale).roundToInt().coerceAtLeast(1)
        val h = (srcH * effectiveScale).roundToInt().coerceAtLeast(1)
        val sx = w.toFloat() / srcW.toFloat()
        val sy = h.toFloat() / srcH.toFloat()
        val target = obtainRasterTarget(ctx, w, h) ?: return null
        val surface = target.surface
        val sharedTexture = target.sharedTexture
        if (sharedTexture != null && sharedTexture === lastRasterTexture) {
            lastRasterBitmap = null
            lastRasterTexture = null
        }
        val prevAlpha = layer.alpha
        val startedAt = if (PerfBenchHooks.enabled) currentTimeMillis() else 0L
        return try {
            layer.alpha = 1f
            surface.canvas.clear(Color.TRANSPARENT)
            drawScope.draw(
                density = drawScopeHost,
                layoutDirection = drawScopeHost.layoutDirection,
                canvas = surface.canvas.asComposeCanvas(),
                size = Size(w.toFloat(), h.toFloat()),
            ) {
                if (w != srcW || h != srcH) {
                    scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
                        drawLayer(layer)
                    }
                } else {
                    drawLayer(layer)
                }
            }
            surface.flushAndSubmit(syncCpu = true)
            val result = if (sharedTexture != null) {
                readSharedTextureToImageBitmap(sharedTexture, w, h)?.also {
                    lastRasterBitmap = it
                    lastRasterTexture = sharedTexture
                }
            } else {
                val info = ImageInfo(ColorInfo(ColorType.N32, ColorAlphaType.PREMUL, ColorSpace.sRGB), w, h)
                val bmp = Bitmap()
                if (!bmp.allocPixelsFlags(info, zeroPixels = false) || !surface.readPixels(bmp, 0, 0)) {
                    bmp.close()
                    null
                } else {
                    bmp.setImmutable()
                    bmp.asComposeImageBitmap()
                }
            }
            if (PerfBenchHooks.enabled) {
                val costMs = (currentTimeMillis() - startedAt).toDouble()
                logDebug("PerfDiag", "ios_metal_raster size=${w}x${h} cost=${costMs}ms ok=${result != null}")
            }
            result
        } catch (_: Throwable) {
            evictRasterTarget(w, h)
            null
        } finally {
            layer.alpha = prevAlpha
        }
    }

    fun captureBlurredBackdropTiers(
        drawScopeHost: DrawScope,
        sourceLayer: GraphicsLayer,
        maxBlurRadiusPx: Float,
        sourceBitmap: ImageBitmap?,
    ): BackdropBlurTiers? {
        val dev = device ?: return null
        val queue = commandQueue ?: return null
        val ctx = context ?: return null
        val scaler = bilinearScale ?: return null
        val srcW = sourceLayer.size.width
        val srcH = sourceLayer.size.height
        if (srcW <= 0 || srcH <= 0 || sourceLayer.isReleased || maxBlurRadiusPx <= 0f) return null

        val maxDim = maxOf(srcW, srcH)
        val lightScale = if (maxDim * LIGHT_DOWNSCALE > MAX_LIGHT_LONG_EDGE_PX) {
            MAX_LIGHT_LONG_EDGE_PX.toFloat() / maxDim.toFloat()
        } else {
            LIGHT_DOWNSCALE
        }
        val midScale = minOf(MID_DOWNSCALE, lightScale)
        val lightW = (srcW * lightScale).roundToInt().coerceAtLeast(1)
        val lightH = (srcH * lightScale).roundToInt().coerceAtLeast(1)
        val midW = (srcW * midScale).roundToInt().coerceAtLeast(1)
        val midH = (srcH * midScale).roundToInt().coerceAtLeast(1)
        val actualLightScale = ((lightW.toFloat() / srcW) + (lightH.toFloat() / srcH)) * 0.5f
        val actualMidScale = ((midW.toFloat() / srcW) + (midH.toFloat() / srcH)) * 0.5f

        val set = obtainBackdropTierSet(dev, ctx, lightW, lightH, midW, midH) ?: return null
        val prevAlpha = sourceLayer.alpha
        val startedAt = if (PerfBenchHooks.enabled) currentTimeMillis() else 0L
        val directGpuTex = if (sourceBitmap != null && sourceBitmap === lastRasterBitmap) {
            lastRasterTexture
        } else {
            null
        }
        return try {
            val (sigma1Light, delta12Mid, delta23Mid) = computeTierSigmas(
                maxBlurRadiusPx = maxBlurRadiusPx,
                lightScale = actualLightScale,
                midScale = actualMidScale,
            )
            if (directGpuTex == null) {
                val sx = lightW.toFloat() / srcW.toFloat()
                val sy = lightH.toFloat() / srcH.toFloat()
                sourceLayer.alpha = 1f
                set.srcSurface.canvas.clear(Color.TRANSPARENT)
                drawScope.draw(
                    density = drawScopeHost,
                    layoutDirection = drawScopeHost.layoutDirection,
                    canvas = set.srcSurface.canvas.asComposeCanvas(),
                    size = Size(lightW.toFloat(), lightH.toFloat()),
                ) {
                    scale(scaleX = sx, scaleY = sy, pivot = Offset.Zero) {
                        drawLayer(sourceLayer)
                    }
                }
                set.srcSurface.flushAndSubmit(syncCpu = false)
            }

            val cmdBuf = queue.commandBuffer() ?: return null
            if (directGpuTex != null) {
                scaler.encodeToCommandBuffer(
                    commandBuffer = cmdBuf,
                    sourceTexture = directGpuTex,
                    destinationTexture = set.srcTexture,
                )
            }
            obtainBlurKernel(dev, sigma1Light).encodeToCommandBuffer(
                commandBuffer = cmdBuf,
                sourceTexture = set.srcTexture,
                destinationTexture = set.lightTexture,
            )
            scaler.encodeToCommandBuffer(
                commandBuffer = cmdBuf,
                sourceTexture = set.lightTexture,
                destinationTexture = set.midSrcTexture,
            )
            obtainBlurKernel(dev, delta12Mid).encodeToCommandBuffer(
                commandBuffer = cmdBuf,
                sourceTexture = set.midSrcTexture,
                destinationTexture = set.midTexture,
            )
            obtainBlurKernel(dev, delta23Mid).encodeToCommandBuffer(
                commandBuffer = cmdBuf,
                sourceTexture = set.midTexture,
                destinationTexture = set.heavyTexture,
            )
            cmdBuf.commit()
            cmdBuf.waitUntilCompleted()

            val lightBmp = readSharedTextureToImageBitmap(set.lightTexture, lightW, lightH) ?: return null
            val midBmp = readSharedTextureToImageBitmap(set.midTexture, midW, midH) ?: return null
            val heavyBmp = readSharedTextureToImageBitmap(set.heavyTexture, midW, midH) ?: return null

            if (PerfBenchHooks.enabled) {
                val costMs = (currentTimeMillis() - startedAt).toDouble()
                logDebug(
                    "PerfDiag",
                    "ios_mps_backdrop size=${lightW}x${lightH}->${midW}x${midH} directGpu=${directGpuTex != null} " +
                        "sigma=[${sigma1Light.roundToInt()},${delta12Mid.roundToInt()},${delta23Mid.roundToInt()}] cost=${costMs}ms",
                )
            }
            BackdropBlurTiers(
                light = lightBmp,
                mid = midBmp,
                heavy = heavyBmp,
                width = lightW,
                height = lightH,
            )
        } catch (_: Throwable) {
            evictBackdropTierSet(lightW, lightH)
            null
        } finally {
            sourceLayer.alpha = prevAlpha
        }
    }
}

internal actual fun DrawScope.rasterizeLayerToImageBitmap(
    layer: GraphicsLayer,
    scale: Float,
): ImageBitmap? = IosMetalTransitionEngine.rasterizeLayer(this, layer, scale)

internal actual fun DrawScope.captureBlurredBackdropTiers(
    sourceLayer: GraphicsLayer,
    maxBlurRadiusPx: Float,
    sourceBitmap: ImageBitmap?,
): BackdropBlurTiers? = IosMetalTransitionEngine.captureBlurredBackdropTiers(
    drawScopeHost = this,
    sourceLayer = sourceLayer,
    maxBlurRadiusPx = maxBlurRadiusPx,
    sourceBitmap = sourceBitmap,
)

internal actual fun warmupTransitionSnapshotEngine(maxBlurRadiusPx: Float) {
    IosMetalTransitionEngine.warmup(maxBlurRadiusPx)
}
