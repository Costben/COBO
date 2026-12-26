@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package com.cobo.app.platform

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.interpretObjCPointer
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readValue
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.useContents
import kotlinx.cinterop.value
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.AVFoundation.AVAssetReader
import platform.AVFoundation.AVAssetReaderTrackOutput
import platform.AVFoundation.AVAssetTrack
import platform.AVFoundation.AVAssetWriter
import platform.AVFoundation.AVAssetWriterInput
import platform.AVFoundation.AVAssetWriterInputMetadataAdaptor
import platform.AVFoundation.AVAssetWriterStatusCompleted
import platform.AVFoundation.AVFileTypeQuickTimeMovie
import platform.AVFoundation.AVMediaTypeAudio
import platform.AVFoundation.AVMediaTypeMetadata
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.AVMetadataItem
import platform.AVFoundation.AVMetadataKeySpaceQuickTimeMetadata
import platform.AVFoundation.AVMutableMetadataItem
import platform.AVFoundation.AVTimedMetadataGroup
import platform.AVFoundation.AVURLAsset
import platform.AVFoundation.AVVideoCodecKey
import platform.AVFoundation.AVVideoCodecTypeH264
import platform.AVFoundation.AVVideoHeightKey
import platform.AVFoundation.AVVideoWidthKey
import platform.AVFoundation.formatDescriptions
import platform.AVFoundation.metadata
import platform.AVFoundation.naturalSize
import platform.AVFoundation.preferredTransform
import platform.AVFoundation.setKey
import platform.AVFoundation.setKeySpace
import platform.AVFoundation.setTransform
import platform.AVFoundation.stringValue
import platform.AVFoundation.tracksWithMediaType
import platform.CoreFoundation.CFArrayRef
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFStringRef
import platform.CoreFoundation.CFURLRef
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreGraphics.CGImageRelease
import platform.CoreMedia.CMFormatDescriptionRef
import platform.CoreMedia.CMMetadataFormatDescriptionCreateWithMetadataSpecifications
import platform.CoreMedia.CMMetadataFormatDescriptionRefVar
import platform.CoreMedia.CMTimeMake
import platform.CoreMedia.CMTimeRangeMake
import platform.CoreMedia.kCMMetadataFormatDescriptionMetadataSpecificationKey_DataType
import platform.CoreMedia.kCMMetadataFormatDescriptionMetadataSpecificationKey_Identifier
import platform.CoreMedia.kCMMetadataFormatType_Boxed
import platform.CoreMedia.kCMTimeZero
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSDictionary
import platform.Foundation.NSError
import platform.Foundation.NSMutableDictionary
import platform.Foundation.NSNumber
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.Foundation.create
import platform.ImageIO.CGImageDestinationAddImage
import platform.ImageIO.CGImageDestinationAddImageFromSource
import platform.ImageIO.CGImageDestinationCreateWithURL
import platform.ImageIO.CGImageDestinationFinalize
import platform.ImageIO.CGImageSourceCopyPropertiesAtIndex
import platform.ImageIO.CGImageSourceCreateImageAtIndex
import platform.ImageIO.CGImageSourceCreateWithData
import platform.darwin.dispatch_queue_create
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val QuickTimeContentIdentifierKey = "com.apple.quicktime.content.identifier"
private const val QuickTimeStillImageTimeKey = "com.apple.quicktime.still-image-time"

internal data class PreparedIosLivePhoto(
    val photoFile: PlatformFile,
    val videoFile: PlatformFile,
    val tempFiles: List<PlatformFile>,
) {
    fun cleanup() {
        tempFiles.forEach { runCatching { it.delete() } }
    }
}

/**
 * 为 iOS `PHAssetCreationRequest` 构造可被系统相册识别的 Live Photo 配对文件：
 * 1. 若原视频已是 QuickTime `.mov` 且包含 `com.apple.quicktime.content.identifier` 与
 *    `com.apple.quicktime.still-image-time`，直接复用其 identifier 避免无谓重封装；
 * 2. 否则（例如微博服务端 `Lavf` 重封装后的 `isom` 视频或安卓实况视频），用 `AVAssetReader`/`AVAssetWriter`
 *    重新封装为 QuickTime `.mov`，注入统一 `content.identifier` 与 `still-image-time` 元数据轨；
 * 3. 同步向静图 JPEG 的 Apple MakerNote（`{MakerApple}["17"]`）写入同一个 `assetIdentifier`。
 */
internal suspend fun prepareIosLivePhotoPair(
    imageBytes: ByteArray,
    videoBytes: ByteArray,
): PreparedIosLivePhoto = withContext(ioDispatcher) {
    require(isIsoBmffBytes(videoBytes)) { "实况视频流格式无效" }

    val ts = currentTimeMillis()
    val suffix = NSUUID().UUIDString.take(8)
    val srcExt = if (ftypBrandOf(videoBytes) == "qt  ") "mov" else "mp4"
    val srcVideoFile = appCacheDir().child("live_src_${ts}_$suffix.$srcExt")
    val outVideoFile = appCacheDir().child("live_out_${ts}_$suffix.mov")
    val outPhotoFile = appCacheDir().child("live_out_${ts}_$suffix.jpg")
    val temps = mutableListOf(srcVideoFile, outVideoFile, outPhotoFile)

    try {
        require(srcVideoFile.writeBytes(videoBytes)) { "写入实况视频缓存失败" }
        val srcUrl = NSURL.fileURLWithPath(srcVideoFile.path)
        val existingId = detectExistingQuickTimeLiveId(videoBytes, srcUrl)

        val (assetIdentifier, finalVideoFile) = if (existingId != null) {
            existingId to srcVideoFile
        } else {
            val freshId = NSUUID().UUIDString
            remuxVideoForIosLivePhoto(
                sourceUrl = srcUrl,
                destinationUrl = NSURL.fileURLWithPath(outVideoFile.path),
                assetIdentifier = freshId,
            )
            freshId to outVideoFile
        }

        writeJpegWithAppleAssetIdentifier(
            imageBytes = imageBytes,
            destinationUrl = NSURL.fileURLWithPath(outPhotoFile.path),
            assetIdentifier = assetIdentifier,
        )

        PreparedIosLivePhoto(
            photoFile = outPhotoFile,
            videoFile = finalVideoFile,
            tempFiles = temps,
        )
    } catch (t: Throwable) {
        temps.forEach { runCatching { it.delete() } }
        throw t
    }
}

private fun isIsoBmffBytes(bytes: ByteArray): Boolean =
    bytes.size >= 12 &&
        bytes[4] == 'f'.code.toByte() &&
        bytes[5] == 't'.code.toByte() &&
        bytes[6] == 'y'.code.toByte() &&
        bytes[7] == 'p'.code.toByte()

private fun ftypBrandOf(bytes: ByteArray): String? {
    if (!isIsoBmffBytes(bytes)) return null
    return bytes.copyOfRange(8, 12).decodeToString()
}

private fun isJpegBytes(bytes: ByteArray): Boolean =
    bytes.size >= 3 &&
        (bytes[0].toInt() and 0xFF) == 0xFF &&
        (bytes[1].toInt() and 0xFF) == 0xD8 &&
        (bytes[2].toInt() and 0xFF) == 0xFF

private fun containsAscii(haystack: ByteArray, needle: String): Boolean {
    val pattern = needle.encodeToByteArray()
    if (pattern.isEmpty() || haystack.size < pattern.size) return false
    val limit = haystack.size - pattern.size
    outer@ for (i in 0..limit) {
        for (j in pattern.indices) {
            if (haystack[i + j] != pattern[j]) continue@outer
        }
        return true
    }
    return false
}

private fun detectExistingQuickTimeLiveId(videoBytes: ByteArray, srcUrl: NSURL): String? {
    if (ftypBrandOf(videoBytes) != "qt  ") return null
    if (!containsAscii(videoBytes, "com.apple.quicktime.still-image-time")) return null
    val asset = AVURLAsset.URLAssetWithURL(srcUrl, options = null)
    val metadataItems = asset.metadata.filterIsInstance<AVMetadataItem>()
    val contentId = metadataItems.firstOrNull { item ->
        item.identifier.orEmpty().endsWith(QuickTimeContentIdentifierKey)
    }?.stringValue()?.trim().orEmpty()
    if (contentId.isBlank()) return null
    val hasMetaTrack = asset.tracksWithMediaType(AVMediaTypeMetadata).isNotEmpty()
    return contentId.takeIf { hasMetaTrack }
}

private fun nsStr(value: String): NSString = NSString.create(string = value)

private fun writeJpegWithAppleAssetIdentifier(
    imageBytes: ByteArray,
    destinationUrl: NSURL,
    assetIdentifier: String,
) {
    val cfData: CFDataRef = CFBridgingRetain(imageBytes.toNSData())!!.reinterpret()
    val cfDestUrl: CFURLRef = CFBridgingRetain(destinationUrl)!!.reinterpret()
    val cfJpegUti: CFStringRef = CFBridgingRetain(nsStr("public.jpeg"))!!.reinterpret()
    val source = CGImageSourceCreateWithData(cfData, null)
    val dest = CGImageDestinationCreateWithURL(cfDestUrl, cfJpegUti, 1u, null)
    var cfProps: CFDictionaryRef? = null
    try {
        requireNotNull(source) { "无法解码实况静图" }
        requireNotNull(dest) { "无法创建实况静图目标文件" }

        val rawProps = CGImageSourceCopyPropertiesAtIndex(source, 0u, null)
        val propsDict = (rawProps?.let { CFBridgingRelease(it) as? NSDictionary }?.mutableCopy() as? NSMutableDictionary)
            ?: NSMutableDictionary()
        val makerAppleKey = nsStr("{MakerApple}")
        val appleDict = (propsDict.objectForKey(makerAppleKey) as? NSDictionary)?.mutableCopy() as? NSMutableDictionary
            ?: NSMutableDictionary()
        appleDict.setObject(nsStr(assetIdentifier), forKey = nsStr("17"))
        propsDict.setObject(appleDict, forKey = makerAppleKey)
        if (!isJpegBytes(imageBytes)) {
            propsDict.setObject(NSNumber(double = 0.95), forKey = nsStr("kCGImageDestinationLossyCompressionQuality"))
        }
        cfProps = CFBridgingRetain(propsDict)!!.reinterpret()

        if (isJpegBytes(imageBytes)) {
            CGImageDestinationAddImageFromSource(dest, source, 0u, cfProps)
        } else {
            val cgImage = CGImageSourceCreateImageAtIndex(source, 0u, null)
                ?: throw IllegalStateException("无法解码非 JPEG 实况静图")
            try {
                CGImageDestinationAddImage(dest, cgImage, cfProps)
            } finally {
                CGImageRelease(cgImage)
            }
        }
        check(CGImageDestinationFinalize(dest)) { "写入实况静图元数据失败" }
    } finally {
        cfProps?.let { CFRelease(it) }
        dest?.let { CFRelease(it) }
        source?.let { CFRelease(it) }
        CFRelease(cfJpegUti)
        CFRelease(cfDestUrl)
        CFRelease(cfData)
    }
}

private suspend fun remuxVideoForIosLivePhoto(
    sourceUrl: NSURL,
    destinationUrl: NSURL,
    assetIdentifier: String,
) {
    // 1. 优先尝试视频 + 音频无损直通重封装为 QuickTime .mov
    val firstAttempt = runCatching {
        runAvAssetRemux(
            sourceUrl = sourceUrl,
            destinationUrl = destinationUrl,
            assetIdentifier = assetIdentifier,
            passthroughVideo = true,
            includeAudio = true,
        )
    }
    if (firstAttempt.isSuccess) return

    // 2. 音轨不兼容时降级为纯视频轨直通
    val secondAttempt = runCatching {
        runAvAssetRemux(
            sourceUrl = sourceUrl,
            destinationUrl = destinationUrl,
            assetIdentifier = assetIdentifier,
            passthroughVideo = true,
            includeAudio = false,
        )
    }
    if (secondAttempt.isSuccess) return

    // 3. 源视频编码不被 QuickTime 直通接受时转码为 H.264 QuickTime .mov
    runAvAssetRemux(
        sourceUrl = sourceUrl,
        destinationUrl = destinationUrl,
        assetIdentifier = assetIdentifier,
        passthroughVideo = false,
        includeAudio = false,
    )
}

private suspend fun runAvAssetRemux(
    sourceUrl: NSURL,
    destinationUrl: NSURL,
    assetIdentifier: String,
    passthroughVideo: Boolean,
    includeAudio: Boolean,
) {
    destinationUrl.path?.let { PlatformFile(it).delete() }
    val asset = AVURLAsset.URLAssetWithURL(sourceUrl, options = null)
    val videoTracks = asset.tracksWithMediaType(AVMediaTypeVideo).filterIsInstance<AVAssetTrack>()
    val videoTrack = videoTracks.maxByOrNull { track ->
        track.naturalSize.useContents { width * height }
    } ?: throw IllegalStateException("实况视频中未找到视频轨")
    val audioTrack = if (includeAudio) {
        asset.tracksWithMediaType(AVMediaTypeAudio).filterIsInstance<AVAssetTrack>().firstOrNull()
    } else {
        null
    }

    val (reader, writer) = memScoped {
        val readerErr = alloc<ObjCObjectVar<NSError?>>()
        val r = AVAssetReader(asset = asset, error = readerErr.ptr)
        readerErr.value?.let { throw IllegalStateException(it.localizedDescription) }
        val writerErr = alloc<ObjCObjectVar<NSError?>>()
        val w = AVAssetWriter(uRL = destinationUrl, fileType = AVFileTypeQuickTimeMovie, error = writerErr.ptr)
        writerErr.value?.let { throw IllegalStateException(it.localizedDescription) }
        r to w
    }

    val contentIdItem = AVMutableMetadataItem().apply {
        setKey(nsStr(QuickTimeContentIdentifierKey))
        setKeySpace(AVMetadataKeySpaceQuickTimeMetadata)
        setValue(nsStr(assetIdentifier))
        setDataType("com.apple.metadata.datatype.UTF-8")
    }
    writer.metadata = listOf(contentIdItem)

    val videoOutput = AVAssetReaderTrackOutput(
        track = videoTrack,
        outputSettings = if (passthroughVideo) null else mapOf(
            "PixelFormatType" to NSNumber(unsignedInt = 0x34323076u),
        ),
    )
    require(reader.canAddOutput(videoOutput)) { "无法读取实况视频轨" }
    reader.addOutput(videoOutput)

    val videoFormatHint: CMFormatDescriptionRef? = if (passthroughVideo) {
        videoTrack.formatDescriptions().firstOrNull()?.let { desc ->
            CFBridgingRetain(desc)?.reinterpret()
        }
    } else {
        null
    }
    val writerVideoInput = try {
        val settings: Map<Any?, *>? = if (passthroughVideo) {
            null
        } else {
            val (w, h) = videoTrack.naturalSize.useContents {
                width.toInt().coerceAtLeast(16) to height.toInt().coerceAtLeast(16)
            }
            mapOf<Any?, Any?>(
                AVVideoCodecKey to AVVideoCodecTypeH264,
                AVVideoWidthKey to NSNumber(int = w),
                AVVideoHeightKey to NSNumber(int = h),
            )
        }
        AVAssetWriterInput(
            mediaType = AVMediaTypeVideo,
            outputSettings = settings,
            sourceFormatHint = videoFormatHint,
        ).apply {
            expectsMediaDataInRealTime = false
            setTransform(videoTrack.preferredTransform)
        }
    } finally {
        videoFormatHint?.let { CFRelease(it) }
    }
    require(writer.canAddInput(writerVideoInput)) { "无法写入实况视频轨" }
    writer.addInput(writerVideoInput)

    var audioOutput: AVAssetReaderTrackOutput? = null
    var writerAudioInput: AVAssetWriterInput? = null
    if (audioTrack != null) {
        val out = AVAssetReaderTrackOutput(track = audioTrack, outputSettings = null)
        val audioFormatHint: CMFormatDescriptionRef? = audioTrack.formatDescriptions().firstOrNull()?.let { desc ->
            CFBridgingRetain(desc)?.reinterpret()
        }
        val input = try {
            AVAssetWriterInput(
                mediaType = AVMediaTypeAudio,
                outputSettings = null,
                sourceFormatHint = audioFormatHint,
            ).apply {
                expectsMediaDataInRealTime = false
            }
        } finally {
            audioFormatHint?.let { CFRelease(it) }
        }
        if (reader.canAddOutput(out) && writer.canAddInput(input)) {
            reader.addOutput(out)
            writer.addInput(input)
            audioOutput = out
            writerAudioInput = input
        }
    }

    val metaFormatDesc = createStillImageTimeFormatDescription()
    val metaInput = try {
        AVAssetWriterInput(
            mediaType = AVMediaTypeMetadata,
            outputSettings = null,
            sourceFormatHint = metaFormatDesc,
        ).apply {
            expectsMediaDataInRealTime = false
        }
    } finally {
        CFRelease(metaFormatDesc)
    }
    val metaAdaptor = AVAssetWriterInputMetadataAdaptor(assetWriterInput = metaInput)
    require(writer.canAddInput(metaInput)) { "无法写入实况元数据轨" }
    writer.addInput(metaInput)

    check(writer.startWriting()) { writer.error?.localizedDescription ?: "无法启动实况视频写入" }
    check(reader.startReading()) { reader.error?.localizedDescription ?: "无法启动实况视频读取" }
    writer.startSessionAtSourceTime(kCMTimeZero.readValue())

    val stillTimeItem = AVMutableMetadataItem().apply {
        setKey(nsStr(QuickTimeStillImageTimeKey))
        setKeySpace(AVMetadataKeySpaceQuickTimeMetadata)
        setValue(NSNumber(char = 0))
        setDataType("com.apple.metadata.datatype.int8")
    }
    val stillTimeGroup = AVTimedMetadataGroup(
        items = listOf(stillTimeItem),
        timeRange = CMTimeRangeMake(start = CMTimeMake(0, 1000), duration = CMTimeMake(200, 3000)),
    )
    metaAdaptor.appendTimedMetadataGroup(stillTimeGroup)
    metaInput.markAsFinished()

    coroutineScope {
        val videoJob = async { pumpTrack(videoOutput, writerVideoInput, "com.cobo.livephoto.video") }
        val audioJob = if (audioOutput != null && writerAudioInput != null) {
            async { pumpTrack(audioOutput, writerAudioInput, "com.cobo.livephoto.audio") }
        } else {
            null
        }
        videoJob.await()
        audioJob?.await()
    }

    suspendCancellableCoroutine<Unit> { cont ->
        writer.finishWritingWithCompletionHandler {
            if (!cont.isActive) return@finishWritingWithCompletionHandler
            if (writer.status == AVAssetWriterStatusCompleted) {
                cont.resume(Unit)
            } else {
                cont.resumeWithException(
                    IllegalStateException(writer.error?.localizedDescription ?: "实况视频封装失败"),
                )
            }
        }
    }
}

private suspend fun pumpTrack(
    output: AVAssetReaderTrackOutput,
    input: AVAssetWriterInput,
    queueLabel: String,
) = suspendCancellableCoroutine<Unit> { cont ->
    val queue = dispatch_queue_create(queueLabel, null)
    var finished = false
    input.requestMediaDataWhenReadyOnQueue(queue) {
        while (!finished && input.readyForMoreMediaData) {
            val sample = output.copyNextSampleBuffer()
            if (sample != null) {
                val ok = input.appendSampleBuffer(sample)
                CFRelease(sample)
                if (!ok) {
                    finished = true
                    input.markAsFinished()
                    if (cont.isActive) cont.resume(Unit)
                    return@requestMediaDataWhenReadyOnQueue
                }
            } else {
                finished = true
                input.markAsFinished()
                if (cont.isActive) cont.resume(Unit)
                return@requestMediaDataWhenReadyOnQueue
            }
        }
    }
}

private fun createStillImageTimeFormatDescription(): CMFormatDescriptionRef = memScoped {
    val idKey = kCMMetadataFormatDescriptionMetadataSpecificationKey_Identifier
        ?.let { interpretObjCPointer<NSString>(it.rawValue) }
        ?: nsStr("Identifier")
    val dtKey = kCMMetadataFormatDescriptionMetadataSpecificationKey_DataType
        ?.let { interpretObjCPointer<NSString>(it.rawValue) }
        ?: nsStr("DataType")
    val specDict = NSMutableDictionary().apply {
        setObject(nsStr("mdta/com.apple.quicktime.still-image-time"), forKey = idKey)
        setObject(nsStr("com.apple.metadata.datatype.int8"), forKey = dtKey)
    }
    val specs = listOf(specDict)
    val cfSpecs: CFArrayRef = CFBridgingRetain(specs)!!.reinterpret()
    val outDesc = alloc<CMMetadataFormatDescriptionRefVar>()
    try {
        val status = CMMetadataFormatDescriptionCreateWithMetadataSpecifications(
            allocator = kCFAllocatorDefault,
            metadataType = kCMMetadataFormatType_Boxed,
            metadataSpecifications = cfSpecs,
            formatDescriptionOut = outDesc.ptr,
        )
        check(status == 0 && outDesc.value != null) { "创建实况元数据轨描述失败（status=$status）" }
        outDesc.value!!
    } finally {
        CFRelease(cfSpecs)
    }
}
