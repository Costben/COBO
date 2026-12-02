package com.cobo.app.data

import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets

/**
 * Android 实况图（Motion Photo / 动态照片）各手机厂商私有导出规格枚举。
 */
internal enum class MotionPhotoExportProfile {
    Standard,
    Xiaomi,
    Honor,
    Huawei,
    Oppo,
    VivoSingle,
    Samsung,
    Meizu,
    Nubia,
}

/**
 * 根据设备制造商与品牌自动选择最匹配的实况图导出协议。
 * 优先级按品牌专属特征排列（荣耀需先于华为匹配，避免历史机型制造商为 HUAWEI 时误判）。
 */
internal fun defaultMotionPhotoExportProfile(
    manufacturer: String = Build.MANUFACTURER.orEmpty(),
    brand: String = Build.BRAND.orEmpty(),
): MotionPhotoExportProfile {
    val m = manufacturer.lowercase()
    val b = brand.lowercase()
    fun has(vararg keys: String): Boolean = keys.any { m.contains(it) || b.contains(it) }
    return when {
        has("honor", "hihonor") -> MotionPhotoExportProfile.Honor
        has("huawei") -> MotionPhotoExportProfile.Huawei
        has("xiaomi", "redmi", "poco", "blackshark") -> MotionPhotoExportProfile.Xiaomi
        has("vivo", "iqoo") -> MotionPhotoExportProfile.VivoSingle
        has("oppo", "oneplus", "realme") -> MotionPhotoExportProfile.Oppo
        has("samsung") -> MotionPhotoExportProfile.Samsung
        has("meizu", "mblu") -> MotionPhotoExportProfile.Meizu
        has("nubia", "redmagic", "zte") -> MotionPhotoExportProfile.Nubia
        else -> MotionPhotoExportProfile.Standard
    }
}

/**
 * 按厂商相册扫描惯例生成默认实况图文件名。
 */
internal fun motionPhotoFileName(profile: MotionPhotoExportProfile, timestampMs: Long): String =
    when (profile) {
        MotionPhotoExportProfile.Xiaomi -> "MVIMG_${timestampMs}.jpg"
        MotionPhotoExportProfile.Standard -> "cobo_live_${timestampMs}.MP.jpg"
        else -> "cobo_live_${timestampMs}.jpg"
    }

/**
 * 纯字节级 JPEG EXIF / MPF 修补工具：仅在 APP1 尾部追加新 IFD / 值并原位回填指针，
 * 绝不重编码图像数据，也不破坏既有 MakerNote、GPS 或缩略图偏移。
 */
internal object JpegExifPatcher {

    private val EXIF_PREFIX = "Exif\u0000\u0000".toByteArray(StandardCharsets.US_ASCII)
    private val MPF_PREFIX = "MPF\u0000".toByteArray(StandardCharsets.US_ASCII)
    private const val TAG_EXIF_IFD = 0x8769
    private const val TAG_USER_COMMENT = 0x9286
    private const val TYPE_BYTE = 1
    private const val TYPE_LONG = 4
    private const val TYPE_UNDEFINED = 7
    private const val MAX_APP1_CONTENT_LEN = 65535

    private data class ExifSegment(
        val segStart: Int,
        val totalLen: Int,
        val tiffStart: Int,
    )

    private data class IfdEntry(
        val tag: Int,
        val raw12: ByteArray,
    )

    /**
     * 剥离无 GainMap 的旧版 APP2 MPF 多图索引段，避免干扰小米 / 魅族相册对实况图的识别。
     */
    fun stripMpfApp2(jpeg: ByteArray): ByteArray {
        if (!AndroidMotionPhotoParser.hasJpegHeader(jpeg)) return jpeg
        val out = ByteArrayOutputStream(jpeg.size)
        out.write(0xFF)
        out.write(0xD8)
        var pos = 2
        var modified = false
        while (pos + 1 < jpeg.size) {
            if ((jpeg[pos].toInt() and 0xFF) != 0xFF) break
            var mPos = pos + 1
            while (mPos < jpeg.size && (jpeg[mPos].toInt() and 0xFF) == 0xFF) mPos++
            if (mPos >= jpeg.size) break
            val marker = jpeg[mPos].toInt() and 0xFF
            if (marker == 0xDA || marker == 0xD9) {
                out.write(jpeg, pos, jpeg.size - pos)
                return if (modified) out.toByteArray() else jpeg
            }
            if (marker == 0x01 || marker in 0xD0..0xD8) {
                out.write(jpeg, pos, mPos + 1 - pos)
                pos = mPos + 1
                continue
            }
            if (mPos + 2 >= jpeg.size) break
            val segLen = ((jpeg[mPos + 1].toInt() and 0xFF) shl 8) or (jpeg[mPos + 2].toInt() and 0xFF)
            if (segLen < 2) break
            val segEnd = mPos + 1 + segLen
            if (segEnd > jpeg.size) break
            val payloadStart = mPos + 3
            val payloadLen = segEnd - payloadStart
            val isMpf = marker == 0xE2 &&
                payloadLen >= MPF_PREFIX.size &&
                matchesBytes(jpeg, payloadStart, MPF_PREFIX)
            if (isMpf) {
                modified = true
            } else {
                out.write(jpeg, pos, segEnd - pos)
            }
            pos = segEnd
        }
        return jpeg
    }

    /**
     * 判断 JPEG 的 IFD0 或 ExifIFD（`0x8769`）中是否包含指定 EXIF 标签。
     */
    fun hasExifTag(jpeg: ByteArray, tagId: Int): Boolean {
        val seg = findExifApp1(jpeg) ?: return false
        val tiff = seg.tiffStart
        val le = isLittleEndian(jpeg, tiff) ?: return false
        val ifd0Rel = readU32(jpeg, tiff + 4, le) ?: return false
        val ifd0Abs = tiff + ifd0Rel.toInt()
        val ifd0Count = readU16(jpeg, ifd0Abs, le) ?: return false
        var exifIfdRel: Long? = null
        for (i in 0 until ifd0Count) {
            val e = ifd0Abs + 2 + i * 12
            if (e + 12 > jpeg.size) break
            val t = readU16(jpeg, e, le) ?: break
            if (t == tagId) return true
            if (t == TAG_EXIF_IFD) {
                exifIfdRel = readU32(jpeg, e + 8, le)
            }
        }
        val rel = exifIfdRel ?: return false
        val exifAbs = tiff + rel.toInt()
        val exifCount = readU16(jpeg, exifAbs, le) ?: return false
        for (i in 0 until exifCount) {
            val e = exifAbs + 2 + i * 12
            if (e + 12 > jpeg.size) break
            if (readU16(jpeg, e, le) == tagId) return true
        }
        return false
    }

    /**
     * 读取 JPEG ExifIFD 中的 `UserComment`（`0x9286`）文本，主要用于导出校验与单元测试。
     */
    fun readExifUserComment(jpeg: ByteArray): String? {
        val seg = findExifApp1(jpeg) ?: return null
        val tiff = seg.tiffStart
        val le = isLittleEndian(jpeg, tiff) ?: return null
        val ifd0Rel = readU32(jpeg, tiff + 4, le) ?: return null
        val ifd0Abs = tiff + ifd0Rel.toInt()
        val ifd0Count = readU16(jpeg, ifd0Abs, le) ?: return null
        var exifRel: Long? = null
        for (i in 0 until ifd0Count) {
            val e = ifd0Abs + 2 + i * 12
            if (e + 12 > jpeg.size) break
            if (readU16(jpeg, e, le) == TAG_EXIF_IFD) {
                exifRel = readU32(jpeg, e + 8, le)
                break
            }
        }
        val rel = exifRel ?: return null
        val exifAbs = tiff + rel.toInt()
        val exifCount = readU16(jpeg, exifAbs, le) ?: return null
        for (i in 0 until exifCount) {
            val e = exifAbs + 2 + i * 12
            if (e + 12 > jpeg.size) break
            if (readU16(jpeg, e, le) != TAG_USER_COMMENT) continue
            val count = (readU32(jpeg, e + 4, le) ?: return null).toInt()
            if (count <= 0) return ""
            val raw = if (count <= 4) {
                jpeg.copyOfRange(e + 8, minOf(e + 8 + count, jpeg.size))
            } else {
                val valOff = tiff + (readU32(jpeg, e + 8, le) ?: return null).toInt()
                if (valOff < tiff || valOff + count > seg.segStart + seg.totalLen) return null
                jpeg.copyOfRange(valOff, valOff + count)
            }
            val start = if (raw.size >= 8 &&
                (matchesBytes(raw, 0, "ASCII\u0000\u0000\u0000".toByteArray(StandardCharsets.US_ASCII)) ||
                    matchesBytes(raw, 0, "UNICODE\u0000".toByteArray(StandardCharsets.US_ASCII)))
            ) {
                8
            } else {
                0
            }
            return String(raw, start, raw.size - start, StandardCharsets.UTF_8).trimEnd('\u0000')
        }
        return null
    }

    /**
     * 向 EXIF ExifIFD（`0x8769`）写入若干 `BYTE`（type=1, count=1）私有标记，例如小米 `0x8897` / `0x889f` / `0x9a01`。
     */
    fun upsertExifIfdByteTags(jpeg: ByteArray, tags: Map<Int, Int>): ByteArray {
        if (tags.isEmpty() || !AndroidMotionPhotoParser.hasJpegHeader(jpeg)) return jpeg
        val sortedTags = tags.entries.sortedBy { it.key and 0xFFFF }
        val seg = findExifApp1(jpeg)
        if (seg == null) {
            val entries = sortedTags.map { (tag, value) ->
                buildInlineByteEntry(le = true, tag = tag, value = value)
            }
            val tiff = buildFreshLittleEndianExifTiff(entries, outOfLineValue = ByteArray(0))
            return insertNewExifApp1(jpeg, tiff)
        }
        return runCatching {
            val le = isLittleEndian(jpeg, seg.tiffStart) ?: return jpeg
            val newEntries = sortedTags.map { (tag, value) ->
                IfdEntry(tag and 0xFFFF, buildInlineByteEntry(le = le, tag = tag, value = value))
            }
            patchExistingExifIfd(jpeg, seg, le, newEntries, outOfLineValue = ByteArray(0))
        }.getOrDefault(jpeg)
    }

    /**
     * 向 EXIF ExifIFD 写入 `UserComment`（`0x9286`，UNDEFINED，`"ASCII\0\0\0" + text`），用于努比亚/红魔 `livep` 识别。
     */
    fun upsertExifIfdUserComment(jpeg: ByteArray, asciiText: String): ByteArray {
        if (!AndroidMotionPhotoParser.hasJpegHeader(jpeg)) return jpeg
        val payload = "ASCII\u0000\u0000\u0000".toByteArray(StandardCharsets.US_ASCII) +
            asciiText.toByteArray(StandardCharsets.UTF_8)
        val seg = findExifApp1(jpeg)
        if (seg == null) {
            val valueOffsetRel = 8 + 18 + (2 + 12 + 4)
            val entry = buildEntryBytes(
                le = true,
                tag = TAG_USER_COMMENT,
                type = TYPE_UNDEFINED,
                count = payload.size.toLong(),
                valueOrOffset = if (payload.size <= 4) 0L else valueOffsetRel.toLong(),
            )
            if (payload.size <= 4) {
                payload.copyInto(entry, destinationOffset = 8)
            }
            val tiff = buildFreshLittleEndianExifTiff(listOf(entry), outOfLineValue = if (payload.size <= 4) ByteArray(0) else payload)
            return insertNewExifApp1(jpeg, tiff)
        }
        return runCatching {
            val le = isLittleEndian(jpeg, seg.tiffStart) ?: return jpeg
            val existingExifCount = findExistingExifIfdEntryCount(jpeg, seg, le)
            // 估算出追加后的 ExifIFD 相对偏移：先放置新 ExifIFD（不含重名旧 0x9286），再紧跟 value 数据。
            val info = readExifStructure(jpeg, seg, le) ?: return jpeg
            val keptExifEntries = info.exifEntries.filter { (it.tag and 0xFFFF) != TAG_USER_COMMENT }
            val newExifCount = keptExifEntries.size + 1
            val needNewIfd0 = info.exifPtrEntryOffset < 0
            val newIfd0Size = if (needNewIfd0) 2 + (info.ifd0Entries.size + 1) * 12 + 4 else 0
            val newExifIfdRel = info.appendRel + newIfd0Size
            val newExifIfdSize = 2 + newExifCount * 12 + 4
            val valueRel = newExifIfdRel + newExifIfdSize
            val entry = buildEntryBytes(
                le = le,
                tag = TAG_USER_COMMENT,
                type = TYPE_UNDEFINED,
                count = payload.size.toLong(),
                valueOrOffset = if (payload.size <= 4) 0L else valueRel.toLong(),
            )
            if (payload.size <= 4) {
                payload.copyInto(entry, destinationOffset = 8)
            }
            val _unused = existingExifCount
            patchExistingExifIfd(
                jpeg = jpeg,
                seg = seg,
                le = le,
                upsertedEntries = listOf(IfdEntry(TAG_USER_COMMENT, entry)),
                outOfLineValue = if (payload.size <= 4) ByteArray(0) else payload,
            )
        }.getOrDefault(jpeg)
    }

    private data class ExifStructure(
        val appendRel: Int,
        val ifd0Entries: List<IfdEntry>,
        val ifd0NextOffset: Long,
        val exifPtrEntryOffset: Int,
        val exifIfdAbs: Int,
        val exifEntries: List<IfdEntry>,
    )

    private fun readExifStructure(jpeg: ByteArray, seg: ExifSegment, le: Boolean): ExifStructure? {
        val tiff = seg.tiffStart
        val segEnd = seg.segStart + seg.totalLen
        if (tiff + 8 > segEnd) return null
        val ifd0Rel = readU32(jpeg, tiff + 4, le) ?: return null
        val ifd0Abs = tiff + ifd0Rel.toInt()
        val ifd0Count = readU16(jpeg, ifd0Abs, le) ?: return null
        if (ifd0Abs + 2 + ifd0Count * 12 + 4 > segEnd) return null

        val ifd0Entries = ArrayList<IfdEntry>(ifd0Count)
        var exifPtrEntryOff = -1
        var exifIfdRel = -1L
        for (i in 0 until ifd0Count) {
            val e = ifd0Abs + 2 + i * 12
            val tag = readU16(jpeg, e, le) ?: return null
            val raw = jpeg.copyOfRange(e, e + 12)
            ifd0Entries.add(IfdEntry(tag, raw))
            if (tag == TAG_EXIF_IFD) {
                exifPtrEntryOff = e
                exifIfdRel = readU32(jpeg, e + 8, le) ?: return null
            }
        }
        val ifd0NextOffset = readU32(jpeg, ifd0Abs + 2 + ifd0Count * 12, le) ?: 0L

        val exifEntries = ArrayList<IfdEntry>()
        var exifIfdAbs = -1
        if (exifPtrEntryOff >= 0 && exifIfdRel >= 8) {
            exifIfdAbs = tiff + exifIfdRel.toInt()
            val exifCount = readU16(jpeg, exifIfdAbs, le) ?: return null
            if (exifIfdAbs + 2 + exifCount * 12 + 4 > segEnd) return null
            for (i in 0 until exifCount) {
                val e = exifIfdAbs + 2 + i * 12
                val tag = readU16(jpeg, e, le) ?: return null
                exifEntries.add(IfdEntry(tag, jpeg.copyOfRange(e, e + 12)))
            }
        }
        return ExifStructure(
            appendRel = segEnd - tiff,
            ifd0Entries = ifd0Entries,
            ifd0NextOffset = ifd0NextOffset,
            exifPtrEntryOffset = exifPtrEntryOff,
            exifIfdAbs = exifIfdAbs,
            exifEntries = exifEntries,
        )
    }

    private fun findExistingExifIfdEntryCount(jpeg: ByteArray, seg: ExifSegment, le: Boolean): Int {
        val info = readExifStructure(jpeg, seg, le) ?: return 0
        return info.exifEntries.size
    }

    private fun patchExistingExifIfd(
        jpeg: ByteArray,
        seg: ExifSegment,
        le: Boolean,
        upsertedEntries: List<IfdEntry>,
        outOfLineValue: ByteArray,
    ): ByteArray {
        val info = readExifStructure(jpeg, seg, le) ?: return jpeg
        val upsertedIds = upsertedEntries.map { it.tag and 0xFFFF }.toSet()

        // 若全部为 inline 小字段且原 ExifIFD 已存在全部标签，则原地覆盖 4 字节值即可（零增长）。
        if (outOfLineValue.isEmpty() && info.exifIfdAbs >= 0 &&
            upsertedIds.all { id -> info.exifEntries.any { (it.tag and 0xFFFF) == id } }
        ) {
            val patched = jpeg.copyOf()
            for (up in upsertedEntries) {
                val idx = info.exifEntries.indexOfFirst { (it.tag and 0xFFFF) == (up.tag and 0xFFFF) }
                if (idx >= 0) {
                    val entryOff = info.exifIfdAbs + 2 + idx * 12
                    up.raw12.copyInto(patched, destinationOffset = entryOff)
                }
            }
            return patched
        }

        val mergedExifEntries = (info.exifEntries.filter { (it.tag and 0xFFFF) !in upsertedIds } + upsertedEntries)
            .sortedBy { it.tag and 0xFFFF }
        val newExifIfdSize = 2 + mergedExifEntries.size * 12 + 4

        val needNewIfd0 = info.exifPtrEntryOffset < 0
        val appended = ByteArrayOutputStream()
        var newIfd0Rel: Int = -1
        var newExifRel: Int
        if (needNewIfd0) {
            newIfd0Rel = info.appendRel
            val mergedIfd0 = (info.ifd0Entries.filter { (it.tag and 0xFFFF) != TAG_EXIF_IFD } +
                IfdEntry(
                    TAG_EXIF_IFD,
                    buildEntryBytes(
                        le = le,
                        tag = TAG_EXIF_IFD,
                        type = TYPE_LONG,
                        count = 1L,
                        valueOrOffset = 0L, // 稍后写入实际偏移
                    ),
                )).sortedBy { it.tag and 0xFFFF }
            val newIfd0Size = 2 + mergedIfd0.size * 12 + 4
            newExifRel = info.appendRel + newIfd0Size
            val ifd0Stream = ByteArrayOutputStream(newIfd0Size)
            ifd0Stream.write(packU16(le, mergedIfd0.size))
            for (entry in mergedIfd0) {
                if ((entry.tag and 0xFFFF) == TAG_EXIF_IFD) {
                    ifd0Stream.write(
                        buildEntryBytes(
                            le = le,
                            tag = TAG_EXIF_IFD,
                            type = TYPE_LONG,
                            count = 1L,
                            valueOrOffset = newExifRel.toLong(),
                        ),
                    )
                } else {
                    ifd0Stream.write(entry.raw12)
                }
            }
            ifd0Stream.write(packU32(le, info.ifd0NextOffset))
            appended.write(ifd0Stream.toByteArray())
        } else {
            newExifRel = info.appendRel
        }

        appended.write(packU16(le, mergedExifEntries.size))
        for (entry in mergedExifEntries) {
            appended.write(entry.raw12)
        }
        appended.write(packU32(le, 0L))
        if (outOfLineValue.isNotEmpty()) {
            appended.write(outOfLineValue)
        }

        val appendBytes = appended.toByteArray()
        val newContentLen = (seg.totalLen - 2) + appendBytes.size
        if (newContentLen > MAX_APP1_CONTENT_LEN) return jpeg

        val insertPos = seg.segStart + seg.totalLen
        val result = ByteArray(jpeg.size + appendBytes.size)
        jpeg.copyInto(result, destinationOffset = 0, startIndex = 0, endIndex = insertPos)
        appendBytes.copyInto(result, destinationOffset = insertPos)
        jpeg.copyInto(result, destinationOffset = insertPos + appendBytes.size, startIndex = insertPos, endIndex = jpeg.size)

        // 更新 APP1 段长（大端 16 位）
        result[seg.segStart + 2] = ((newContentLen ushr 8) and 0xFF).toByte()
        result[seg.segStart + 3] = (newContentLen and 0xFF).toByte()

        if (needNewIfd0) {
            packU32(le, newIfd0Rel.toLong()).copyInto(result, destinationOffset = seg.tiffStart + 4)
        } else {
            packU32(le, newExifRel.toLong()).copyInto(result, destinationOffset = info.exifPtrEntryOffset + 8)
        }
        return result
    }

    private fun buildFreshLittleEndianExifTiff(
        exifEntries: List<ByteArray>,
        outOfLineValue: ByteArray,
    ): ByteArray {
        val ifd0Size = 2 + 12 + 4
        val exifRel = 8 + ifd0Size
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf('I'.code.toByte(), 'I'.code.toByte(), 0x2A, 0x00))
        out.write(packU32(le = true, v = 8L))
        // IFD0: 仅含 0x8769 (ExifIFD)
        out.write(packU16(le = true, v = 1))
        out.write(
            buildEntryBytes(
                le = true,
                tag = TAG_EXIF_IFD,
                type = TYPE_LONG,
                count = 1L,
                valueOrOffset = exifRel.toLong(),
            ),
        )
        out.write(packU32(le = true, v = 0L))
        // ExifIFD
        out.write(packU16(le = true, v = exifEntries.size))
        for (entry in exifEntries) {
            out.write(entry)
        }
        out.write(packU32(le = true, v = 0L))
        if (outOfLineValue.isNotEmpty()) {
            out.write(outOfLineValue)
        }
        return out.toByteArray()
    }

    private fun insertNewExifApp1(jpeg: ByteArray, tiffBytes: ByteArray): ByteArray {
        val contentLen = 2 + EXIF_PREFIX.size + tiffBytes.size
        if (contentLen > MAX_APP1_CONTENT_LEN) return jpeg
        val segment = ByteArray(4 + EXIF_PREFIX.size + tiffBytes.size)
        segment[0] = 0xFF.toByte()
        segment[1] = 0xE1.toByte()
        segment[2] = ((contentLen ushr 8) and 0xFF).toByte()
        segment[3] = (contentLen and 0xFF).toByte()
        EXIF_PREFIX.copyInto(segment, destinationOffset = 4)
        tiffBytes.copyInto(segment, destinationOffset = 4 + EXIF_PREFIX.size)

        val out = ByteArray(jpeg.size + segment.size)
        jpeg.copyInto(out, destinationOffset = 0, startIndex = 0, endIndex = 2)
        segment.copyInto(out, destinationOffset = 2)
        jpeg.copyInto(out, destinationOffset = 2 + segment.size, startIndex = 2, endIndex = jpeg.size)
        return out
    }

    private fun buildInlineByteEntry(le: Boolean, tag: Int, value: Int): ByteArray {
        val entry = buildEntryBytes(le = le, tag = tag, type = TYPE_BYTE, count = 1L, valueOrOffset = 0L)
        entry[8] = (value and 0xFF).toByte()
        return entry
    }

    private fun buildEntryBytes(
        le: Boolean,
        tag: Int,
        type: Int,
        count: Long,
        valueOrOffset: Long,
    ): ByteArray {
        val b = ByteArray(12)
        packU16(le, tag).copyInto(b, 0)
        packU16(le, type).copyInto(b, 2)
        packU32(le, count).copyInto(b, 4)
        packU32(le, valueOrOffset).copyInto(b, 8)
        return b
    }

    private fun findExifApp1(jpeg: ByteArray): ExifSegment? {
        if (!AndroidMotionPhotoParser.hasJpegHeader(jpeg)) return null
        var pos = 2
        while (pos + 1 < jpeg.size) {
            if ((jpeg[pos].toInt() and 0xFF) != 0xFF) break
            var mPos = pos + 1
            while (mPos < jpeg.size && (jpeg[mPos].toInt() and 0xFF) == 0xFF) mPos++
            if (mPos >= jpeg.size) break
            val marker = jpeg[mPos].toInt() and 0xFF
            if (marker == 0xDA || marker == 0xD9) break
            if (marker == 0x01 || marker in 0xD0..0xD8) {
                pos = mPos + 1
                continue
            }
            if (mPos + 2 >= jpeg.size) break
            val segLen = ((jpeg[mPos + 1].toInt() and 0xFF) shl 8) or (jpeg[mPos + 2].toInt() and 0xFF)
            if (segLen < 2) break
            val segEnd = mPos + 1 + segLen
            if (segEnd > jpeg.size) break
            val payloadStart = mPos + 3
            if (marker == 0xE1 &&
                segEnd - payloadStart >= EXIF_PREFIX.size + 8 &&
                matchesBytes(jpeg, payloadStart, EXIF_PREFIX)
            ) {
                return ExifSegment(
                    segStart = pos,
                    totalLen = segEnd - pos,
                    tiffStart = payloadStart + EXIF_PREFIX.size,
                )
            }
            pos = segEnd
        }
        return null
    }

    private fun isLittleEndian(data: ByteArray, tiffStart: Int): Boolean? {
        if (tiffStart + 8 > data.size) return null
        val b0 = data[tiffStart]
        val b1 = data[tiffStart + 1]
        return when {
            b0 == 'I'.code.toByte() && b1 == 'I'.code.toByte() -> true
            b0 == 'M'.code.toByte() && b1 == 'M'.code.toByte() -> false
            else -> null
        }
    }

    private fun readU16(data: ByteArray, offset: Int, le: Boolean): Int? {
        if (offset < 0 || offset + 2 > data.size) return null
        val a = data[offset].toInt() and 0xFF
        val b = data[offset + 1].toInt() and 0xFF
        return if (le) a or (b shl 8) else (a shl 8) or b
    }

    private fun readU32(data: ByteArray, offset: Int, le: Boolean): Long? {
        if (offset < 0 || offset + 4 > data.size) return null
        val b0 = data[offset].toLong() and 0xFFL
        val b1 = data[offset + 1].toLong() and 0xFFL
        val b2 = data[offset + 2].toLong() and 0xFFL
        val b3 = data[offset + 3].toLong() and 0xFFL
        return if (le) {
            b0 or (b1 shl 8) or (b2 shl 16) or (b3 shl 24)
        } else {
            (b0 shl 24) or (b1 shl 16) or (b2 shl 8) or b3
        }
    }

    private fun packU16(le: Boolean, v: Int): ByteArray = if (le) {
        byteArrayOf((v and 0xFF).toByte(), ((v ushr 8) and 0xFF).toByte())
    } else {
        byteArrayOf(((v ushr 8) and 0xFF).toByte(), (v and 0xFF).toByte())
    }

    private fun packU32(le: Boolean, v: Long): ByteArray = if (le) {
        byteArrayOf(
            (v and 0xFFL).toByte(),
            ((v ushr 8) and 0xFFL).toByte(),
            ((v ushr 16) and 0xFFL).toByte(),
            ((v ushr 24) and 0xFFL).toByte(),
        )
    } else {
        byteArrayOf(
            ((v ushr 24) and 0xFFL).toByte(),
            ((v ushr 16) and 0xFFL).toByte(),
            ((v ushr 8) and 0xFFL).toByte(),
            (v and 0xFFL).toByte(),
        )
    }

    private fun matchesBytes(data: ByteArray, offset: Int, prefix: ByteArray): Boolean {
        if (offset < 0 || offset + prefix.size > data.size) return false
        for (i in prefix.indices) {
            if (data[offset + i] != prefix[i]) return false
        }
        return true
    }
}

/**
 * 构造 vivo / iQOO（OriginOS）单文件实况相册识别所需的 MP4 `lpex` box、尾部 `vivoMediaExtInfo` UUID box
 * 与兼容 XMP 元数据（同步兼容 Google Photos / 通用 Motion Photo）。
 */
internal object VivoMotionPhotoSupport {

    private const val VIVO_SINGLE_VERSION = 2200
    private const val FIXED_LIVE_PHOTO_ID = "motionphoto00000000000000000"
    private val EXT_PREFIX = "vivoMediaExtInfovivo".toByteArray(StandardCharsets.US_ASCII)
    private val VIVO_UUID_TAG = "vivoMediaExtInfo".toByteArray(StandardCharsets.US_ASCII)
    private val ALBUM_MARKER = "cameralbum!".toByteArray(StandardCharsets.US_ASCII)
    private val LPEX_HEADER = "LivePhotoExtension".toByteArray(StandardCharsets.US_ASCII)
    private val TRAILER_MAGIC = byteArrayOf(
        0x1B, 0x2A, 0x39, 0x48, 0x57, 0x66, 0x75,
        0x84.toByte(), 0x93.toByte(), 0xA2.toByte(), 0xB3.toByte(),
    )
    private val MP4_CONTAINER_TYPES = setOf("trak", "mdia", "minf", "stbl")

    private data class Mp4Box(
        val start: Int,
        val end: Int,
        val headerLen: Int,
        val type: String,
    ) {
        val payloadStart: Int get() = start + headerLen
    }

    fun buildVivoUuidTrailer(imageTime: Int): ByteArray = buildMediaExtUuidTrailer(
        imageTime = imageTime,
        includeRotationFields = true,
    )

    internal fun buildMediaExtUuidTrailer(
        imageTime: Int,
        includeRotationFields: Boolean,
    ): ByteArray {
        val safeImageTime = imageTime.coerceAtLeast(0)
        val rotationPrefix = if (includeRotationFields) {
            "\"com.vivo.gallery.livePhoto.otherPhone.MotionRotationOffset\":0," +
                "\"com.android.camera.imageTime\":$safeImageTime," +
                "\"com.vivo.gallery.file.convert\":10004," +
                "\"com.vivo.gallery.livePhoto.otherPhone.MotionRotationCheck\":1,"
        } else {
            "\"com.android.camera.imageTime\":$safeImageTime," +
                "\"com.vivo.gallery.file.convert\":10004,"
        }
        val jsonBytes = (
            "{$rotationPrefix" +
                "\"com.android.camera.livephoto\":\"$FIXED_LIVE_PHOTO_ID\"," +
                "\"version\":$VIVO_SINGLE_VERSION}"
            ).toByteArray(StandardCharsets.UTF_8)
        val idBytes = FIXED_LIVE_PHOTO_ID.toByteArray(StandardCharsets.US_ASCII)
        val tail = ByteArray(idBytes.size + 4 + TRAILER_MAGIC.size)
        idBytes.copyInto(tail, destinationOffset = 0)
        tail[idBytes.size] = 0xFF.toByte()
        tail[idBytes.size + 1] = 0xFF.toByte()
        tail[idBytes.size + 2] = 0xFF.toByte()
        tail[idBytes.size + 3] = 0xFF.toByte()
        TRAILER_MAGIC.copyInto(tail, destinationOffset = idBytes.size + 4)

        val footer = ByteArray(EXT_PREFIX.size + jsonBytes.size + 4 + ALBUM_MARKER.size + 4 + tail.size)
        var pos = 0
        EXT_PREFIX.copyInto(footer, pos); pos += EXT_PREFIX.size
        jsonBytes.copyInto(footer, pos); pos += jsonBytes.size
        writeU32BE(footer, pos, jsonBytes.size.toLong()); pos += 4
        ALBUM_MARKER.copyInto(footer, pos); pos += ALBUM_MARKER.size
        writeU32BE(footer, pos, (tail.size + 4).toLong()); pos += 4
        tail.copyInto(footer, pos)

        val box = ByteArray(8 + footer.size)
        writeU32BE(box, 0, box.size.toLong())
        "uuid".toByteArray(StandardCharsets.US_ASCII).copyInto(box, 4)
        footer.copyInto(box, 8)
        return box
    }

    fun stripTrailingVivoUuid(mp4Bytes: ByteArray): ByteArray {
        val boxes = iterateBoxes(mp4Bytes, 0, mp4Bytes.size)
        val last = boxes.lastOrNull() ?: return mp4Bytes
        if (last.type == "uuid" &&
            last.payloadStart + VIVO_UUID_TAG.size <= last.end &&
            mp4Bytes.copyOfRange(last.payloadStart, last.payloadStart + VIVO_UUID_TAG.size)
                .contentEquals(VIVO_UUID_TAG)
        ) {
            return mp4Bytes.copyOfRange(0, last.start)
        }
        return mp4Bytes
    }

    fun insertLpexIntoMoov(
        mp4Bytes: ByteArray,
        photoWidth: Int,
        photoHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
        rotation: Int,
        ptsUs: Long,
    ): ByteArray {
        if (mp4Bytes.size < 16) return mp4Bytes
        val topBoxes = iterateBoxes(mp4Bytes, 0, mp4Bytes.size)
        val moov = topBoxes.firstOrNull { it.type == "moov" } ?: return mp4Bytes
        if (moov.headerLen != 8) return mp4Bytes
        val moovChildren = iterateBoxes(mp4Bytes, moov.payloadStart, moov.end)
        if (moovChildren.any { it.type == "lpex" }) return mp4Bytes

        val safePhotoW = photoWidth.coerceAtLeast(0)
        val safePhotoH = photoHeight.coerceAtLeast(0)
        val safeVideoW = videoWidth.coerceAtLeast(0)
        val safeVideoH = videoHeight.coerceAtLeast(0)
        val safeRot = ((rotation % 360) + 360) % 360
        val coverFramePts = (ptsUs / 1000L).coerceAtLeast(0L)
        val json = (
            "{\"coverFramePts\":$coverFramePts," +
                "\"cropRect\":[0,0,$safePhotoW,$safePhotoH]," +
                "\"desc\":\"OppoMotionVideoExt\",\"matrixCount\":0," +
                "\"originPhotoSize\":[$safePhotoW,$safePhotoH]," +
                "\"photoCropFactor\":1.0," +
                "\"photoCropMatrix\":[1,0,0,0,1,0,0,0,1]," +
                "\"photoCropRect\":[0,0,$safePhotoW,$safePhotoH]," +
                "\"photoEisCropFactor\":[1.0,1.0]," +
                "\"photoEisMatrix\":[1,0,0,0,1,0,0,0,1]," +
                "\"subVideoScaleFactor\":0.5," +
                "\"version\":1," +
                "\"videoOrientation\":$safeRot," +
                "\"videoSize\":[$safeVideoW,$safeVideoH]}"
            ).toByteArray(StandardCharsets.UTF_8)

        val lpexBox = ByteArray(8 + LPEX_HEADER.size + json.size)
        writeU32BE(lpexBox, 0, lpexBox.size.toLong())
        "lpex".toByteArray(StandardCharsets.US_ASCII).copyInto(lpexBox, 4)
        LPEX_HEADER.copyInto(lpexBox, 8)
        json.copyInto(lpexBox, 8 + LPEX_HEADER.size)

        val insertAt = moov.end
        val delta = lpexBox.size
        val newMoovSize = (moov.end - moov.start + delta).toLong()
        if (newMoovSize > 0xFFFF_FFFFL) return mp4Bytes

        val out = ByteArray(mp4Bytes.size + delta)
        mp4Bytes.copyInto(out, destinationOffset = 0, startIndex = 0, endIndex = insertAt)
        lpexBox.copyInto(out, destinationOffset = insertAt)
        mp4Bytes.copyInto(out, destinationOffset = insertAt + delta, startIndex = insertAt, endIndex = mp4Bytes.size)
        writeU32BE(out, moov.start, newMoovSize)

        val descendants = ArrayList<Mp4Box>()
        collectDescendants(out, moov.payloadStart, moov.end, descendants)
        for (box in descendants) {
            if (box.type == "stco") {
                val body = box.payloadStart
                if (body + 8 > box.end) continue
                val count = readU32BE(out, body + 4)
                val maxEntries = ((box.end - (body + 8)) / 4).toLong()
                val n = minOf(count, maxEntries).toInt()
                for (i in 0 until n) {
                    val entryOff = body + 8 + i * 4
                    val chunkOff = readU32BE(out, entryOff)
                    if (chunkOff >= insertAt.toLong()) {
                        val shifted = chunkOff + delta.toLong()
                        if (shifted > 0xFFFF_FFFFL) return mp4Bytes
                        writeU32BE(out, entryOff, shifted)
                    }
                }
            } else if (box.type == "co64") {
                val body = box.payloadStart
                if (body + 8 > box.end) continue
                val count = readU32BE(out, body + 4)
                val maxEntries = ((box.end - (body + 8)) / 8).toLong()
                val n = minOf(count, maxEntries).toInt()
                for (i in 0 until n) {
                    val entryOff = body + 8 + i * 8
                    val chunkOff = readU64BE(out, entryOff)
                    if (chunkOff >= insertAt.toLong()) {
                        writeU64BE(out, entryOff, chunkOff + delta.toLong())
                    }
                }
            }
        }
        return out
    }

    fun buildVivoSingleXmp(
        ptsUs: Long,
        videoLength: Long,
        gainMapLength: Long? = null,
    ): String {
        val safePts = ptsUs.coerceAtLeast(0L)
        val hdrAttrs = if (gainMapLength != null) {
            "\n        xmlns:hdrgm=\"http://ns.adobe.com/hdr-gain-map/1.0/\""
        } else {
            ""
        }
        val hdrVersionAttr = if (gainMapLength != null) {
            "\n      hdrgm:Version=\"1.0\""
        } else {
            ""
        }
        val gainMapItem = if (gainMapLength != null) {
            """
          <rdf:li rdf:parseType="Resource">
            <Container:Item
              Item:Semantic="GainMap"
              Item:Mime="image/jpeg"
              Item:Length="$gainMapLength"/>
          </rdf:li>"""
        } else {
            ""
        }
        return """
<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.0-jc003">
  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
    <rdf:Description rdf:about=""$hdrAttrs
        xmlns:Container="http://ns.google.com/photos/1.0/container/"
        xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
        xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
        xmlns:VCamera="http://ns.vivo.com/photos/1.0/camera/"
        xmlns:Camera="http://ns.google.com/photos/1.0/camera/"$hdrVersionAttr
      GCamera:MotionPhoto="1"
      GCamera:MotionPhotoVersion="1"
      GCamera:MotionPhotoPresentationTimestampUs="$safePts"
      VCamera:VMotionPhotoVersion="1"
      VCamera:VMediaKitVersion="1.0.0.9"
      Camera:MotionPhoto="1"
      Camera:MotionPhotoVersion="1"
      Camera:MotionPhotoPresentationTimestampUs="$safePts">
      <Container:Directory>
        <rdf:Seq>
          <rdf:li rdf:parseType="Resource">
            <Container:Item
              Item:Semantic="Primary"
              Item:Mime="image/jpeg"/>
          </rdf:li>$gainMapItem
          <rdf:li rdf:parseType="Resource">
            <Container:Item
              Item:Mime="video/mp4"
              Item:Semantic="MotionPhoto"
              Item:Length="$videoLength"
              Item:Padding="0"/>
          </rdf:li>
        </rdf:Seq>
      </Container:Directory>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>
        """.trimIndent()
    }

    private fun iterateBoxes(data: ByteArray, from: Int, to: Int): List<Mp4Box> {
        val out = ArrayList<Mp4Box>()
        var pos = from
        val limit = minOf(to, data.size)
        while (pos + 8 <= limit) {
            val size32 = readU32BE(data, pos)
            val type = String(data, pos + 4, 4, StandardCharsets.US_ASCII)
            val (size, headerLen) = when (size32) {
                0L -> (limit - pos).toLong() to 8
                1L -> {
                    if (pos + 16 > limit) break
                    readU64BE(data, pos + 8) to 16
                }
                else -> size32 to 8
            }
            if (size < headerLen || size > (limit - pos).toLong()) break
            val end = pos + size.toInt()
            out.add(Mp4Box(pos, end, headerLen, type))
            pos = end
        }
        return out
    }

    private fun collectDescendants(data: ByteArray, from: Int, to: Int, out: MutableList<Mp4Box>) {
        for (child in iterateBoxes(data, from, to)) {
            out.add(child)
            if (child.type in MP4_CONTAINER_TYPES) {
                collectDescendants(data, child.payloadStart, child.end, out)
            }
        }
    }

    private fun readU32BE(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 0xFFL) shl 24) or
            ((data[offset + 1].toLong() and 0xFFL) shl 16) or
            ((data[offset + 2].toLong() and 0xFFL) shl 8) or
            (data[offset + 3].toLong() and 0xFFL)

    private fun readU64BE(data: ByteArray, offset: Int): Long =
        (readU32BE(data, offset) shl 32) or readU32BE(data, offset + 4)

    private fun writeU32BE(data: ByteArray, offset: Int, value: Long) {
        data[offset] = ((value ushr 24) and 0xFFL).toByte()
        data[offset + 1] = ((value ushr 16) and 0xFFL).toByte()
        data[offset + 2] = ((value ushr 8) and 0xFFL).toByte()
        data[offset + 3] = (value and 0xFFL).toByte()
    }

    private fun writeU64BE(data: ByteArray, offset: Int, value: Long) {
        writeU32BE(data, offset, value ushr 32)
        writeU32BE(data, offset + 4, value and 0xFFFF_FFFFL)
    }
}

/**
 * 覆盖小米、荣耀、华为、OPPO / OnePlus / realme、三星、魅族、努比亚/红魔 等主流安卓厂商的
 * 实况图导出元数据、MP4 容器扩展与尾部结构读写工具。
 */
internal object MotionPhotoVendorSupport {

    val XIAOMI_EXIF_TAGS: Map<Int, Int> = mapOf(
        0x8897 to 1,
        0x889F to 1,
        0x9A01 to 1,
    )

    const val SAMSUNG_SEF_RECORD_HEADER_SIZE = 24
    const val SAMSUNG_SEF_FOOTER_SIZE = 32
    const val NUBIA_TAIL_LEN = 30
    const val NUBIA_LIVE_MARK = "livep"

    private val HONOR_VIDEO_UUID_USERTYPE = " honor.org.video".toByteArray(StandardCharsets.US_ASCII)
    private val SAMSUNG_RECORD_TYPE_LE = byteArrayOf(0x00, 0x00, 0x30, 0x0A)
    private val SAMSUNG_MOTION_PHOTO_DATA = "MotionPhoto_Data".toByteArray(StandardCharsets.US_ASCII)
    private val SAMSUNG_SEFH = "SEFH".toByteArray(StandardCharsets.US_ASCII)
    private val SAMSUNG_SEFT = "SEFT".toByteArray(StandardCharsets.US_ASCII)
    private val NUBIA_MAGIC_UTF16BE = "nubiaVpfile".toByteArray(StandardCharsets.UTF_16BE)
    private val LIVE_TAIL_REGEX = Regex("""^LIVE_(\d+)\s*$""")
    private val KNOWN_TOP_MP4_BOXES = setOf(
        "ftyp", "moov", "mdat", "free", "wide", "skip", "uuid", "meta",
        "moof", "styp", "sidx", "pdin", "emsg", "prft", "mfra", "udta",
    )

    internal data class VendorEmbeddedRange(
        val stillEnd: Int,
        val videoStart: Int,
        val pureVideoLength: Int,
        val tailLengthFromVideoStart: Long,
    )

    /**
     * 从 [startOffset] 开始步进解析连续顶层 ISO-BMFF box，返回纯 MP4 数据流字节长度（不包含非 box 尾标）。
     */
    fun measurePureMp4Length(data: ByteArray, startOffset: Int): Int? {
        if (startOffset < 0 || startOffset + 12 > data.size) return null
        if (!hasBoxTypeAt(data, startOffset, "ftyp")) return null
        var pos = startOffset
        while (pos + 8 <= data.size) {
            val size32 = readU32BE(data, pos)
            val type = String(data, pos + 4, 4, StandardCharsets.US_ASCII)
            if (pos > startOffset && type !in KNOWN_TOP_MP4_BOXES) break
            val (boxSize, headerLen) = when (size32) {
                0L -> break
                1L -> {
                    if (pos + 16 > data.size) break
                    readU64BE(data, pos + 8) to 16
                }
                else -> size32 to 8
            }
            if (boxSize < headerLen || pos.toLong() + boxSize > data.size.toLong()) break
            pos += boxSize.toInt()
        }
        val len = pos - startOffset
        return if (len >= 12) len else null
    }

    /**
     * 小米（HyperOS / MIUI）：Google Motion Photo v1 + MicroVideo v1 双写 XMP，
     * 配合 EXIF `0x8897`/`0x889F`/`0x9A01` 与 `MVIMG_` 文件名。
     */
    fun buildXiaomiXmp(
        ptsUs: Long,
        videoLength: Long,
        gainMapLength: Long? = null,
    ): String {
        val safePts = ptsUs.coerceAtLeast(0L)
        val hdrNs = if (gainMapLength != null) "\n        xmlns:hdrgm=\"http://ns.adobe.com/hdr-gain-map/1.0/\"" else ""
        val hdrVer = if (gainMapLength != null) "\n      hdrgm:Version=\"1.0\"" else ""
        val gainMapItem = if (gainMapLength != null) {
            """
          <rdf:li rdf:parseType="Resource">
            <Container:Item Item:Mime="image/jpeg" Item:Semantic="GainMap" Item:Length="$gainMapLength" Item:Padding="0"/>
          </rdf:li>"""
        } else {
            ""
        }
        return """
<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.0-jc003">
  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
    <rdf:Description rdf:about=""$hdrNs
        xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
        xmlns:Container="http://ns.google.com/photos/1.0/container/"
        xmlns:Item="http://ns.google.com/photos/1.0/container/item/"$hdrVer
      GCamera:MotionPhoto="1"
      GCamera:MotionPhotoVersion="1"
      GCamera:MotionPhotoPresentationTimestampUs="$safePts"
      GCamera:MicroVideo="1"
      GCamera:MicroVideoVersion="1"
      GCamera:MicroVideoOffset="$videoLength"
      GCamera:MicroVideoPresentationTimestampUs="$safePts">
      <Container:Directory>
        <rdf:Seq>
          <rdf:li rdf:parseType="Resource">
            <Container:Item Item:Mime="image/jpeg" Item:Semantic="Primary" Item:Length="0" Item:Padding="0"/>
          </rdf:li>$gainMapItem
          <rdf:li rdf:parseType="Resource">
            <Container:Item Item:Mime="video/mp4" Item:Semantic="MotionPhoto" Item:Length="$videoLength" Item:Padding="0"/>
          </rdf:li>
        </rdf:Seq>
      </Container:Directory>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>
        """.trimIndent()
    }

    /**
     * 荣耀（MagicOS）：Container 目录描述图像项，视频起点由尾部 EIS `uuid` box + 60 字节 `LIVE_<N>` 定位。
     */
    fun buildHonorXmp(gainMapLength: Long? = null): String {
        val hdrNs = if (gainMapLength != null) "\n        xmlns:hdrgm=\"http://ns.adobe.com/hdr-gain-map/1.0/\"" else ""
        val hdrVer = if (gainMapLength != null) "\n      hdrgm:Version=\"1.0\"" else ""
        val gainMapItem = if (gainMapLength != null) {
            val padded = gainMapLength.toString().padStart(8, '0')
            """
          <rdf:li rdf:parseType="Resource">
            <Container:Item
             Item:Semantic="GainMap"
             Item:Mime="image/jpeg"
             Item:Length="$padded"/>
          </rdf:li>"""
        } else {
            ""
        }
        return """
<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.2">
  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
    <rdf:Description rdf:about=""$hdrNs
     xmlns:Container="http://ns.google.com/photos/1.0/container/"
     xmlns:Item="http://ns.google.com/photos/1.0/container/item/"$hdrVer>
      <Container:Directory>
        <rdf:Seq>
          <rdf:li rdf:parseType="Resource">
            <Container:Item
             Item:Semantic="Primary"
             Item:Mime="image/jpeg"/>
          </rdf:li>$gainMapItem
        </rdf:Seq>
      </Container:Directory>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>
        """.trimIndent()
    }

    /**
     * 构造荣耀 EIS 矩阵 `uuid` box（usertype = `" honor.org.video"` 含前导空格）。
     */
    fun buildHonorEisUuidBox(videoWidth: Int, videoHeight: Int, frameCount: Int): ByteArray {
        val w = videoWidth.coerceAtLeast(0)
        val h = videoHeight.coerceAtLeast(0)
        val frames = frameCount.coerceIn(1, 180)
        val matrixEscaped =
            """{\"decayGain\":0.0,\"eis3x3Matrix\":[0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0,0.0],\"mctf3x3Matrix\":[1.0,0.0,0.0,0.0,1.0,0.0,0.0,0.0,1.0],\"srcDstWh\":[$w,$h,$w,$h]}\n"""
        val json = StringBuilder(frames * 180).apply {
            append('[')
            for (i in 1..frames) {
                if (i > 1) append(',')
                append("{\"frameNum\":")
                append(i)
                append(",\"matrixInfo\":\"")
                append(matrixEscaped)
                append("\"}")
            }
            append(']')
        }.toString().toByteArray(StandardCharsets.UTF_8)

        val totalSize = 8 + HONOR_VIDEO_UUID_USERTYPE.size + json.size
        val box = ByteArray(totalSize)
        writeU32BE(box, 0, totalSize.toLong())
        "uuid".toByteArray(StandardCharsets.US_ASCII).copyInto(box, 4)
        HONOR_VIDEO_UUID_USERTYPE.copyInto(box, 8)
        json.copyInto(box, 8 + HONOR_VIDEO_UUID_USERTYPE.size)
        return box
    }

    /**
     * 构造华为 / 荣耀通用 60 字节尾部标记：`[version 20B][ratio 20B][LIVE_<N> 20B]`，右侧空格补齐。
     */
    fun buildLive60ByteTail(versionSeg: String, ratioSeg: String, liveLength: Long): ByteArray {
        val tail = ByteArray(60) { ' '.code.toByte() }
        writePaddedAsciiSegment(tail, 0, versionSeg)
        writePaddedAsciiSegment(tail, 20, ratioSeg)
        writePaddedAsciiSegment(tail, 40, "LIVE_$liveLength")
        return tail
    }

    /**
     * 华为（HarmonyOS / EMUI）：Google Container XMP（总尾长度含 60 字节尾标）+ `v2_f...` / `0:0` / `LIVE_` 60B 尾标。
     */
    fun buildHuaweiXmp(
        ptsUs: Long,
        totalVideoAndTailLength: Long,
        gainMapLength: Long? = null,
    ): String = buildStandardGoogleXmp(
        ptsUs = ptsUs,
        primaryPadding = 0,
        gainMapLength = gainMapLength,
        gainMapPadding = 0,
        motionPhotoLength = totalVideoAndTailLength,
    )

    /**
     * OPPO / OnePlus / realme（ColorOS）：`lpex` + `vivoMediaExtInfo` 尾块 + `OpCamera` / `OLivePhotoVersion="2"` / `GCamera` XMP。
     */
    fun buildOppoUuidTrailer(imageTime: Int): ByteArray =
        VivoMotionPhotoSupport.buildMediaExtUuidTrailer(
            imageTime = imageTime,
            includeRotationFields = false,
        )

    fun buildOppoXmp(
        ptsUs: Long,
        mp4Length: Long,
        totalVideoAndTrailerLength: Long,
        gainMapLength: Long? = null,
    ): String {
        val safePts = ptsUs.coerceAtLeast(0L)
        val hdrNs = if (gainMapLength != null) "\n        xmlns:hdrgm=\"http://ns.adobe.com/hdr-gain-map/1.0/\"" else ""
        val hdrVer = if (gainMapLength != null) "\n      hdrgm:Version=\"1.0\"" else ""
        val gainMapItem = if (gainMapLength != null) {
            """
          <rdf:li rdf:parseType="Resource">
            <Container:Item
              Item:Mime="image/jpeg"
              Item:Semantic="GainMap"
              Item:Length="$gainMapLength"
              Item:Padding="0"/>
          </rdf:li>"""
        } else {
            ""
        }
        return """
<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.0-jc003">
  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
    <rdf:Description rdf:about=""$hdrNs
        xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
        xmlns:OpCamera="http://ns.oplus.com/photos/1.0/camera/"
        xmlns:Container="http://ns.google.com/photos/1.0/container/"
        xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
        xmlns:VCamera="http://ns.vivo.com/photos/1.0/camera/"
        xmlns:Camera="http://ns.google.com/photos/1.0/camera/"$hdrVer
      GCamera:MotionPhoto="1"
      GCamera:MotionPhotoVersion="1"
      GCamera:MotionPhotoPresentationTimestampUs="$safePts"
      OpCamera:MotionPhotoPrimaryPresentationTimestampUs="$safePts"
      OpCamera:MotionPhotoOwner="oplus"
      OpCamera:OLivePhotoVersion="2"
      OpCamera:VideoLength="$mp4Length"
      OpCamera:MotionPhotoEnable="True"
      VCamera:VMotionPhotoVersion="1"
      VCamera:VMediaKitVersion="1.0.0.8"
      Camera:MotionPhoto="1"
      Camera:MotionPhotoVersion="1"
      Camera:MotionPhotoPresentationTimestampUs="$safePts">
      <Container:Directory>
        <rdf:Seq>
          <rdf:li rdf:parseType="Resource">
            <Container:Item
              Item:Mime="image/jpeg"
              Item:Semantic="Primary"
              Item:Length="0"
              Item:Padding="0"/>
          </rdf:li>$gainMapItem
          <rdf:li rdf:parseType="Resource">
            <Container:Item
              Item:Mime="video/mp4"
              Item:Semantic="MotionPhoto"
              Item:Length="$totalVideoAndTrailerLength"
              Item:Padding="0"/>
          </rdf:li>
        </rdf:Seq>
      </Container:Directory>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>
        """.trimIndent()
    }

    /**
     * 三星（One UI）：24 字节 `MotionPhoto_Data` 记录头 + MP4 + 32 字节 `SEFH...SEFT` 尾目录 + Google XMP。
     */
    fun buildSamsungSefRecordHeader(): ByteArray {
        val header = ByteArray(SAMSUNG_SEF_RECORD_HEADER_SIZE)
        SAMSUNG_RECORD_TYPE_LE.copyInto(header, 0)
        writeU32LE(header, 4, SAMSUNG_MOTION_PHOTO_DATA.size.toLong())
        SAMSUNG_MOTION_PHOTO_DATA.copyInto(header, 8)
        return header
    }

    fun buildSamsungSefFooter(recordSize: Int): ByteArray {
        val footer = ByteArray(SAMSUNG_SEF_FOOTER_SIZE)
        SAMSUNG_SEFH.copyInto(footer, 0)
        writeU32LE(footer, 4, 106L)
        writeU32LE(footer, 8, 1L)
        SAMSUNG_RECORD_TYPE_LE.copyInto(footer, 12)
        writeU32LE(footer, 16, recordSize.toLong())
        writeU32LE(footer, 20, recordSize.toLong())
        writeU32LE(footer, 24, 24L)
        SAMSUNG_SEFT.copyInto(footer, 28)
        return footer
    }

    fun buildSamsungXmp(
        ptsUs: Long,
        mp4AndFooterLength: Long,
        gainMapLength: Long? = null,
    ): String = buildStandardGoogleXmp(
        ptsUs = ptsUs,
        primaryPadding = if (gainMapLength == null) SAMSUNG_SEF_RECORD_HEADER_SIZE else 0,
        gainMapLength = gainMapLength,
        gainMapPadding = if (gainMapLength != null) SAMSUNG_SEF_RECORD_HEADER_SIZE else 0,
        motionPhotoLength = mp4AndFooterLength,
    )

    /**
     * 魅族（Flyme）：`MZCamera` 命名空间 + `Camera` / `GCamera` 双标。
     */
    fun buildMeizuXmp(
        ptsUs: Long,
        videoLength: Long,
        gainMapLength: Long? = null,
    ): String {
        val safePts = ptsUs.coerceAtLeast(0L)
        val ptsMs = safePts / 1000L
        val livePhotoAttr = "${ptsMs.toString().padStart(10, '0')}_${videoLength.toString().padStart(10, '0')}"
        val hdrNs = if (gainMapLength != null) "\n        xmlns:hdrgm=\"http://ns.adobe.com/hdr-gain-map/1.0/\"" else ""
        val hdrVer = if (gainMapLength != null) "\n      hdrgm:Version=\"1.0\"" else ""
        val gainMapItem = if (gainMapLength != null) {
            """
          <rdf:li rdf:parseType="Resource">
            <Container:Item
              Item:Mime="image/jpeg"
              Item:Semantic="GainMap"
              Item:Length="$gainMapLength"
              Item:Padding="0"/>
          </rdf:li>"""
        } else {
            ""
        }
        return """
<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.0-jc003">
  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
    <rdf:Description rdf:about=""$hdrNs
        xmlns:MZCamera="http://com.meizu.media/camera/2.0"
        xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
        xmlns:Camera="http://ns.google.com/photos/1.0/camera/"
        xmlns:Container="http://ns.google.com/photos/1.0/container/"
        xmlns:Item="http://ns.google.com/photos/1.0/container/item/"$hdrVer
      MZCamera:CaptureMode="AUTO"
      MZCamera:IsHDRActive="False"
      MZCamera:LensFacing="Back"
      MZCamera:SceneType="-1"
      MZCamera:LivePhoto="$livePhotoAttr"
      GCamera:MotionPhoto="1"
      GCamera:MotionPhotoVersion="1"
      GCamera:MotionPhotoPresentationTimestampUs="$safePts"
      Camera:MotionPhoto="1"
      Camera:MotionPhotoVersion="1"
      Camera:MotionPhotoPresentationTimestampUs="$safePts">
      <Container:Directory>
        <rdf:Seq>
          <rdf:li rdf:parseType="Resource">
            <Container:Item
              Item:Mime="image/jpeg"
              Item:Semantic="Primary"
              Item:Length="0"
              Item:Padding="8"/>
          </rdf:li>$gainMapItem
          <rdf:li rdf:parseType="Resource">
            <Container:Item
              Item:Mime="video/mp4"
              Item:Semantic="MotionPhoto"
              Item:Length="$videoLength"
              Item:Padding="0"/>
          </rdf:li>
        </rdf:Seq>
      </Container:Directory>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>
        """.trimIndent()
    }

    /**
     * 努比亚 / 红魔（MyOS）：EXIF `UserComment="livep"` + 1B `0x00` 间隔 + MP4 + 30B `nubiaVpfile` 尾块。
     */
    fun buildNubiaXmp(
        ptsUs: Long,
        mp4AndTailLength: Long,
        gainMapLength: Long? = null,
    ): String = buildStandardGoogleXmp(
        ptsUs = ptsUs,
        primaryPadding = if (gainMapLength == null) 1 else 0,
        gainMapLength = gainMapLength,
        gainMapPadding = if (gainMapLength != null) 1 else 0,
        motionPhotoLength = mp4AndTailLength,
    )

    fun buildNubiaTail(jpegLength: Long): ByteArray {
        val tail = ByteArray(NUBIA_TAIL_LEN)
        writeU64BE(tail, 0, jpegLength)
        NUBIA_MAGIC_UTF16BE.copyInto(tail, 8)
        return tail
    }

    /**
     * 从内存字节识别厂商专有尾部容器（努比亚 `nubiaVpfile` / 荣耀华为 `LIVE_<N>` / 三星 `SEFH..SEFT`），
     * 精准给出静图终点、纯 MP4 起点/长度及总尾段长度，支持无损双向解析拆解。
     */
    fun detectVendorTrailerRange(bytes: ByteArray): VendorEmbeddedRange? {
        val len = bytes.size
        // 1. 努比亚 / 红魔：30 字节尾标（8B u64BE jpegLen + 22B UTF-16BE "nubiaVpfile"）
        if (len >= NUBIA_TAIL_LEN + 20 &&
            matchesBytes(bytes, len - NUBIA_MAGIC_UTF16BE.size, NUBIA_MAGIC_UTF16BE)
        ) {
            val jpegLenL = readU64BE(bytes, len - NUBIA_TAIL_LEN)
            if (jpegLenL in 16L until (len - NUBIA_TAIL_LEN - 13).toLong()) {
                val jpegLen = jpegLenL.toInt()
                val videoStart = jpegLen + 1
                if (bytes[jpegLen] == 0.toByte() && hasBoxTypeAt(bytes, videoStart, "ftyp")) {
                    val pureLen = measurePureMp4Length(bytes, videoStart)
                        ?: (len - NUBIA_TAIL_LEN - videoStart)
                    return VendorEmbeddedRange(
                        stillEnd = jpegLen,
                        videoStart = videoStart,
                        pureVideoLength = pureLen,
                        tailLengthFromVideoStart = (len - videoStart).toLong(),
                    )
                }
            }
        }

        // 2. 华为 / 荣耀：60 字节尾部，末 20 字节为 "LIVE_<N>"
        if (len >= 76) {
            val last20 = String(bytes, len - 20, 20, StandardCharsets.US_ASCII)
            val match = LIVE_TAIL_REGEX.matchEntire(last20)
            if (match != null) {
                val liveLen = match.groupValues[1].toLongOrNull()
                if (liveLen != null && liveLen in 20L..(len - 56).toLong()) {
                    val videoStartL = len.toLong() - 40L - liveLen
                    val videoStart = videoStartL.toInt()
                    if (videoStart in 16 until (len - 60) && hasBoxTypeAt(bytes, videoStart, "ftyp")) {
                        val pureLen = measurePureMp4Length(bytes, videoStart)
                            ?: (len - 60 - videoStart)
                        return VendorEmbeddedRange(
                            stillEnd = videoStart,
                            videoStart = videoStart,
                            pureVideoLength = pureLen,
                            tailLengthFromVideoStart = (len - videoStart).toLong(),
                        )
                    }
                }
            }
        }

        // 3. 三星 SEF：末尾 4 字节为 "SEFT"
        if (len >= 64 && matchesBytes(bytes, len - 4, SAMSUNG_SEFT)) {
            val dirSize = readU32LE(bytes, len - 8)
            if (dirSize in 24L..4096L) {
                val sefhPos = len - 8 - dirSize.toInt()
                if (sefhPos >= 32 && matchesBytes(bytes, sefhPos, SAMSUNG_SEFH)) {
                    val count = readU32LE(bytes, sefhPos + 8)
                    if (count in 1L..100L) {
                        val n = count.toInt()
                        if (sefhPos + 12 + n * 12 <= len - 8) {
                            for (i in 0 until n) {
                                val entryOff = sefhPos + 12 + i * 12
                                val type = (readU32LE(bytes, entryOff) ushr 16).toInt() and 0xFFFF
                                val option = if ((readU32LE(bytes, entryOff) and 0x8000L) != 0L) 1 else 0
                                val offsetBack = readU32LE(bytes, entryOff + 4)
                                val recLen = readU32LE(bytes, entryOff + 8)
                                if (type == 0x0A30 && offsetBack in 24L..sefhPos.toLong() && recLen >= 24L) {
                                    val recStart = sefhPos - offsetBack.toInt()
                                    val nameLen = readU32LE(bytes, recStart + 4).toInt()
                                    val recHdrLen = 8 + (if (option != 0) 4 else 0) + nameLen
                                    if (recStart + recHdrLen + 12 <= sefhPos &&
                                        nameLen == SAMSUNG_MOTION_PHOTO_DATA.size &&
                                        matchesBytes(bytes, recStart + 8 + (if (option != 0) 4 else 0), SAMSUNG_MOTION_PHOTO_DATA)
                                    ) {
                                        val videoStart = recStart + recHdrLen
                                        if (hasBoxTypeAt(bytes, videoStart, "ftyp")) {
                                            val pureLen = measurePureMp4Length(bytes, videoStart)
                                                ?: (sefhPos - videoStart)
                                            return VendorEmbeddedRange(
                                                stillEnd = recStart,
                                                videoStart = videoStart,
                                                pureVideoLength = pureLen,
                                                tailLengthFromVideoStart = (len - videoStart).toLong(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        return null
    }

    /**
     * 仅读取文件尾部 4KB 判断厂商尾部格式并返回视频起点距文件尾的字节长度。
     */
    fun detectVendorTailLengthFromFile(file: File): Long? = runCatching {
        val fileLen = file.length()
        if (!file.isFile || fileLen < 76L) return null
        val tailReadLen = minOf(fileLen, 4096L).toInt()
        val tail = ByteArray(tailReadLen)
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(fileLen - tailReadLen.toLong())
            raf.readFully(tail)
            val tLen = tail.size
            // 努比亚
            if (tLen >= NUBIA_TAIL_LEN &&
                matchesBytes(tail, tLen - NUBIA_MAGIC_UTF16BE.size, NUBIA_MAGIC_UTF16BE)
            ) {
                val jpegLenL = readU64BE(tail, tLen - NUBIA_TAIL_LEN)
                val videoStart = jpegLenL + 1L
                val candidateTail = fileLen - videoStart
                if (videoStart in 16L until fileLen - NUBIA_TAIL_LEN && hasFileBoxAt(raf, videoStart, "ftyp")) {
                    return@runCatching candidateTail
                }
            }
            // 华为 / 荣耀 LIVE_
            if (tLen >= 60) {
                val last20 = String(tail, tLen - 20, 20, StandardCharsets.US_ASCII)
                val liveLen = LIVE_TAIL_REGEX.matchEntire(last20)?.groupValues?.get(1)?.toLongOrNull()
                if (liveLen != null && liveLen in 20L..fileLen - 56L) {
                    val candidateTail = 40L + liveLen
                    val videoStart = fileLen - candidateTail
                    if (videoStart >= 16L && hasFileBoxAt(raf, videoStart, "ftyp")) {
                        return@runCatching candidateTail
                    }
                }
            }
            // 三星 SEFT
            if (tLen >= 32 && matchesBytes(tail, tLen - 4, SAMSUNG_SEFT)) {
                val dirSize = readU32LE(tail, tLen - 8)
                val sefhInTail = tLen - 8 - dirSize.toInt()
                if (dirSize in 24L..4096L && sefhInTail >= 0 && matchesBytes(tail, sefhInTail, SAMSUNG_SEFH)) {
                    val sefhFilePos = fileLen - 8L - dirSize
                    val count = readU32LE(tail, sefhInTail + 8).toInt()
                    if (count in 1..100 && sefhInTail + 12 + count * 12 <= tLen - 8) {
                        for (i in 0 until count) {
                            val entryOff = sefhInTail + 12 + i * 12
                            val type = (readU32LE(tail, entryOff) ushr 16).toInt() and 0xFFFF
                            val offsetBack = readU32LE(tail, entryOff + 4)
                            if (type == 0x0A30 && offsetBack in 24L..sefhFilePos) {
                                val recStart = sefhFilePos - offsetBack
                                val hdrBuf = ByteArray(28)
                                raf.seek(recStart)
                                raf.readFully(hdrBuf)
                                val nameLen = readU32LE(hdrBuf, 4).toInt()
                                val option = if ((readU32LE(hdrBuf, 0) and 0x8000L) != 0L) 1 else 0
                                val hdrLen = 8 + (if (option != 0) 4 else 0) + nameLen
                                if (nameLen == SAMSUNG_MOTION_PHOTO_DATA.size &&
                                    hdrLen <= hdrBuf.size &&
                                    matchesBytes(hdrBuf, 8 + (if (option != 0) 4 else 0), SAMSUNG_MOTION_PHOTO_DATA)
                                ) {
                                    val videoStart = recStart + hdrLen.toLong()
                                    if (hasFileBoxAt(raf, videoStart, "ftyp")) {
                                        return@runCatching fileLen - videoStart
                                    }
                                }
                            }
                        }
                    }
                }
            }
            null
        }
    }.getOrNull()

    private fun buildStandardGoogleXmp(
        ptsUs: Long,
        primaryPadding: Int,
        gainMapLength: Long?,
        gainMapPadding: Int,
        motionPhotoLength: Long,
    ): String {
        val safePts = ptsUs.coerceAtLeast(0L)
        val hdrNs = if (gainMapLength != null) "\n        xmlns:hdrgm=\"http://ns.adobe.com/hdr-gain-map/1.0/\"" else ""
        val hdrVer = if (gainMapLength != null) "\n      hdrgm:Version=\"1.0\"" else ""
        val gainMapItem = if (gainMapLength != null) {
            """
          <rdf:li rdf:parseType="Resource">
            <Container:Item Item:Mime="image/jpeg" Item:Semantic="GainMap" Item:Length="$gainMapLength" Item:Padding="$gainMapPadding"/>
          </rdf:li>"""
        } else {
            ""
        }
        return """
<x:xmpmeta xmlns:x="adobe:ns:meta/" x:xmptk="Adobe XMP Core 5.1.0-jc003">
  <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
    <rdf:Description rdf:about=""$hdrNs
        xmlns:GCamera="http://ns.google.com/photos/1.0/camera/"
        xmlns:Container="http://ns.google.com/photos/1.0/container/"
        xmlns:Item="http://ns.google.com/photos/1.0/container/item/"$hdrVer
      GCamera:MotionPhoto="1"
      GCamera:MotionPhotoVersion="1"
      GCamera:MotionPhotoPresentationTimestampUs="$safePts">
      <Container:Directory>
        <rdf:Seq>
          <rdf:li rdf:parseType="Resource">
            <Container:Item Item:Mime="image/jpeg" Item:Semantic="Primary" Item:Length="0" Item:Padding="$primaryPadding"/>
          </rdf:li>$gainMapItem
          <rdf:li rdf:parseType="Resource">
            <Container:Item Item:Mime="video/mp4" Item:Semantic="MotionPhoto" Item:Length="$motionPhotoLength" Item:Padding="0"/>
          </rdf:li>
        </rdf:Seq>
      </Container:Directory>
    </rdf:Description>
  </rdf:RDF>
</x:xmpmeta>
        """.trimIndent()
    }

    private fun writePaddedAsciiSegment(buf: ByteArray, offset: Int, text: String) {
        val bytes = text.toByteArray(StandardCharsets.US_ASCII)
        val len = minOf(bytes.size, 20)
        bytes.copyInto(buf, destinationOffset = offset, startIndex = 0, endIndex = len)
    }

    private fun hasFileBoxAt(raf: RandomAccessFile, fileOffset: Long, type: String): Boolean {
        if (fileOffset < 0L) return false
        val buf = ByteArray(8)
        raf.seek(fileOffset)
        if (raf.read(buf) < 8) return false
        return matchesBytes(buf, 4, type.toByteArray(StandardCharsets.US_ASCII))
    }

    private fun hasBoxTypeAt(data: ByteArray, boxStart: Int, type: String): Boolean =
        boxStart >= 0 && boxStart + 8 <= data.size &&
            matchesBytes(data, boxStart + 4, type.toByteArray(StandardCharsets.US_ASCII))

    private fun matchesBytes(data: ByteArray, offset: Int, prefix: ByteArray): Boolean {
        if (offset < 0 || offset + prefix.size > data.size) return false
        for (i in prefix.indices) {
            if (data[offset + i] != prefix[i]) return false
        }
        return true
    }

    private fun readU32LE(data: ByteArray, offset: Int): Long =
        (data[offset].toLong() and 0xFFL) or
            ((data[offset + 1].toLong() and 0xFFL) shl 8) or
            ((data[offset + 2].toLong() and 0xFFL) shl 16) or
            ((data[offset + 3].toLong() and 0xFFL) shl 24)

    private fun readU32BE(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 0xFFL) shl 24) or
            ((data[offset + 1].toLong() and 0xFFL) shl 16) or
            ((data[offset + 2].toLong() and 0xFFL) shl 8) or
            (data[offset + 3].toLong() and 0xFFL)

    private fun readU64BE(data: ByteArray, offset: Int): Long =
        (readU32BE(data, offset) shl 32) or readU32BE(data, offset + 4)

    private fun writeU32LE(data: ByteArray, offset: Int, value: Long) {
        data[offset] = (value and 0xFFL).toByte()
        data[offset + 1] = ((value ushr 8) and 0xFFL).toByte()
        data[offset + 2] = ((value ushr 16) and 0xFFL).toByte()
        data[offset + 3] = ((value ushr 24) and 0xFFL).toByte()
    }

    private fun writeU32BE(data: ByteArray, offset: Int, value: Long) {
        data[offset] = ((value ushr 24) and 0xFFL).toByte()
        data[offset + 1] = ((value ushr 16) and 0xFFL).toByte()
        data[offset + 2] = ((value ushr 8) and 0xFFL).toByte()
        data[offset + 3] = (value and 0xFFL).toByte()
    }

    private fun writeU64BE(data: ByteArray, offset: Int, value: Long) {
        writeU32BE(data, offset, value ushr 32)
        writeU32BE(data, offset + 4, value and 0xFFFF_FFFFL)
    }
}
