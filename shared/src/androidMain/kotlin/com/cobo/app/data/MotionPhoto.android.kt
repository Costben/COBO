package com.cobo.app.data

import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Build
import com.cobo.app.platform.AndroidPlatformHolder
import java.io.File
import kotlin.math.roundToInt

internal actual fun platformExtractMotionPhoto(bytes: ByteArray): MotionPhotoParts? =
    AndroidMotionPhotoParser.extract(bytes)

/**
 * 将静图 + 实况视频字节流经 [MotionPhotoRemuxer] 规范化后由 [MotionPhotoExporter] 按设备品牌
 * 合成对应厂商系统相册可直接识别的实况图 JPEG 字节。
 */
internal fun exportAndroidMotionPhotoBytes(
    imageBytes: ByteArray,
    videoBytes: ByteArray,
    profile: MotionPhotoExportProfile = defaultMotionPhotoExportProfile(),
): ByteArray? = exportAndroidMotionPhotoBytesResult(imageBytes, videoBytes, profile).getOrNull()

internal fun exportAndroidMotionPhotoBytesResult(
    imageBytes: ByteArray,
    videoBytes: ByteArray,
    profile: MotionPhotoExportProfile = defaultMotionPhotoExportProfile(),
): Result<ByteArray> {
    val ctx = AndroidPlatformHolder.appContext
        ?: return Result.failure(IllegalStateException("应用上下文不可用"))
    val workDir = File(ctx.cacheDir, "live_export_${System.nanoTime()}").apply { mkdirs() }
    return try {
        require(AndroidMotionPhotoParser.isIsoBmff(videoBytes)) {
            "实况视频流格式无效"
        }
        val stillIn = File(workDir, "still_in.bin").apply { writeBytes(imageBytes) }
        val videoIn = File(workDir, "video_in.mov").apply { writeBytes(videoBytes) }
        val jpegFile = MotionPhotoRemuxer.ensureJpeg(stillIn, File(workDir, "still.jpg"))
        val mp4File = runCatching {
            MotionPhotoRemuxer.prepareMp4(videoIn, File(workDir, "motion.mp4"))
        }.onFailure { err ->
            com.cobo.app.platform.logWarn("CoboLiveSave", "实况视频重封装 MP4 失败，尝试直接使用原视频流", err)
        }.getOrElse { videoIn }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(jpegFile.absolutePath, bounds)
        val photoWidth = bounds.outWidth.coerceAtLeast(0)
        val photoHeight = bounds.outHeight.coerceAtLeast(0)

        var videoWidth = 0
        var videoHeight = 0
        var videoRotation = 0
        var durationMs = 0L
        var frameCount = 0
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(mp4File.absolutePath)
            videoWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            videoHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            videoRotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            frameCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT)?.toIntOrNull() ?: 0
            } else {
                0
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }
        val ptsUs = if (durationMs > 0L) durationMs * 500L else 0L
        val imageTime = if (frameCount > 0) {
            frameCount / 2
        } else {
            ((ptsUs / 1_000_000.0) * 30.0).roundToInt().coerceAtLeast(0)
        }

        val outFile = File(workDir, "out.jpg")
        MotionPhotoExporter.export(
            sourceImage = jpegFile,
            video = mp4File,
            destination = outFile,
            presentationTimestampUs = ptsUs,
            profile = profile,
            photoWidth = photoWidth,
            photoHeight = photoHeight,
            videoWidth = videoWidth,
            videoHeight = videoHeight,
            videoRotation = ((videoRotation % 360) + 360) % 360,
            imageTime = imageTime,
            frameCount = frameCount,
        )
        val bytes = outFile.takeIf { it.isFile && it.length() > 0L }?.readBytes()
            ?: throw IllegalStateException("实况合成输出为空")
        Result.success(bytes)
    } catch (t: Throwable) {
        com.cobo.app.platform.logWarn("CoboLiveSave", "合成 Android Motion Photo 失败", t)
        Result.failure(IllegalStateException(t.message?.takeIf { it.isNotBlank() } ?: "实况照片合成失败", t))
    } finally {
        workDir.deleteRecursively()
    }
}
