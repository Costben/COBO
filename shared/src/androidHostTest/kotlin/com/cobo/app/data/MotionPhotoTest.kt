package com.cobo.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Base64

class MotionPhotoTest {

    @Test
    fun exportsPlainJpegAndMp4AsReadableMotionPhoto() {
        val image = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG), ".jpg")
        val video = tempFile(mp4Bytes("mp42"), ".mp4")
        val output = File.createTempFile("cobo-motion-export-", ".jpg").apply { delete() }

        try {
            MotionPhotoExporter.export(image, video, output, 1_295_000L)

            val parsed = AndroidMotionPhotoParser.parse(output)
            val raw = output.readBytes()
            val text = raw.toString(Charsets.ISO_8859_1)
            assertTrue(parsed.hasMotionPhoto)
            assertEquals(video.length(), parsed.declaredVideoLength)
            assertEquals(video.length(), parsed.embeddedVideoLength)
            assertEquals(1_295_000L, parsed.presentationTimestampUs)
            assertTrue(text.contains("GCamera:MotionPhoto=\"1\""))
            assertTrue(text.contains("rdf:about=\"\""))
            assertTrue(text.contains("Item:Length=\"${video.length()}\""))
            assertFalse(text.contains("GCamera:MicroVideo"))
            // XMP APP1 段必须位于 DQT (0xFFDB) 之前的头部区域，确保系统相册扫描器可读。
            val xmpPos = text.indexOf("http://ns.adobe.com/xap/1.0/")
            val dqtPos = (0 until raw.size - 1).first { raw[it] == 0xff.toByte() && raw[it + 1] == 0xdb.toByte() }
            assertTrue("XMP should precede DQT: xmp=$xmpPos dqt=$dqtPos", xmpPos in 1 until dqtPos)
            assertEquals(0, text.split("xmlns:GCamera=").size - 2)
        } finally {
            image.delete()
            video.delete()
            output.delete()
        }
    }

    @Test
    fun preservesUltraHdrGainMapWhenAddingMotionPhotoMetadata() {
        val gainMapTail = Base64.getDecoder().decode(ONE_PIXEL_JPEG)
        val xmp = """
            <x:xmpmeta xmlns:x="adobe:ns:meta/">
              <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                <rdf:Description
                    xmlns:hdrgm="http://ns.adobe.com/hdr-gain-map/1.0/"
                    xmlns:Container="http://ns.google.com/photos/1.0/container/"
                    xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
                    hdrgm:Version="1.0">
                  <Container:Directory>
                    <rdf:Seq>
                      <rdf:li rdf:parseType="Resource">
                        <Container:Item Item:Mime="image/jpeg" Item:Semantic="Primary" Item:Length="0" Item:Padding="0"/>
                      </rdf:li>
                      <rdf:li rdf:parseType="Resource">
                        <Container:Item Item:Mime="image/jpeg" Item:Semantic="GainMap" Item:Length="${gainMapTail.size}" Item:Padding="0"/>
                      </rdf:li>
                    </rdf:Seq>
                  </Container:Directory>
                </rdf:Description>
              </rdf:RDF>
            </x:xmpmeta>
        """.trimIndent()
        val image = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG).withXmp(xmp) + gainMapTail, ".jpg")
        val video = tempFile(mp4Bytes("isom"), ".mp4")
        val output = File.createTempFile("cobo-motion-hdr-", ".jpg").apply { delete() }

        try {
            MotionPhotoExporter.export(image, video, output, 0L)

            val parsed = AndroidMotionPhotoParser.parse(output)
            val text = output.readBytes().toString(Charsets.ISO_8859_1)
            assertTrue(parsed.hasUltraHdr)
            assertTrue(parsed.hasMotionPhoto)
            assertEquals(video.length(), parsed.embeddedVideoLength)
            assertTrue(text.contains("Item:Semantic=\"GainMap\""))
            assertTrue(text.contains("Item:Length=\"${gainMapTail.size}\""))
            assertTrue(text.contains("Item:Semantic=\"MotionPhoto\""))
            assertTrue(text.contains("Item:Length=\"${video.length()}\""))
        } finally {
            image.delete()
            video.delete()
            output.delete()
        }
    }

    @Test
    fun alreadyEmbeddedMotionPhotoIsKeptWithoutDuplicatingTail() {
        val baseImage = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG), ".jpg")
        val video = tempFile(mp4Bytes("mp42"), ".mp4")
        val embedded = File.createTempFile("cobo-motion-embedded-", ".jpg").apply { delete() }
        val reexported = File.createTempFile("cobo-motion-reexport-", ".jpg").apply { delete() }

        try {
            MotionPhotoExporter.export(baseImage, video, embedded, 500_000L)
            MotionPhotoExporter.export(embedded, null, reexported, null)

            assertEquals(embedded.length(), reexported.length())
            val parsed = AndroidMotionPhotoParser.parse(reexported)
            assertEquals(video.length(), parsed.embeddedVideoLength)
            assertEquals(500_000L, parsed.presentationTimestampUs)
        } finally {
            baseImage.delete()
            video.delete()
            embedded.delete()
            reexported.delete()
        }
    }

    @Test
    fun detectsFtypMajorBrandsCorrectly() {
        val mov = tempFile(mp4Bytes("qt  "), ".mov")
        val mp4 = tempFile(mp4Bytes("mp42"), ".mp4")
        val jpg = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG), ".jpg")
        try {
            assertTrue(AndroidMotionPhotoParser.isIsoBmff(mov))
            assertEquals("qt  ", AndroidMotionPhotoParser.ftypMajorBrand(mov))
            assertTrue(AndroidMotionPhotoParser.isIsoBmff(mp4))
            assertEquals("mp42", AndroidMotionPhotoParser.ftypMajorBrand(mp4))
            assertFalse(AndroidMotionPhotoParser.isIsoBmff(jpg))
            assertNull(AndroidMotionPhotoParser.ftypMajorBrand(jpg))
            assertTrue(AndroidMotionPhotoParser.hasJpegHeader(jpg))
            assertFalse(AndroidMotionPhotoParser.hasJpegHeader(mov))
        } finally {
            mov.delete()
            mp4.delete()
            jpg.delete()
        }
    }

    @Test
    fun extractsStillJpegAndEmbeddedMp4FromMotionPhotoBytes() {
        val image = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG), ".jpg")
        val videoBytes = mp4Bytes("mp42")
        val video = tempFile(videoBytes, ".mp4")
        val output = File.createTempFile("cobo-motion-split-", ".jpg").apply { delete() }

        try {
            MotionPhotoExporter.export(image, video, output, 800_000L)
            val allBytes = output.readBytes()

            val info = AndroidMotionPhotoParser.parse(allBytes)
            assertTrue(info.hasMotionPhoto)
            assertEquals(videoBytes.size.toLong(), info.embeddedVideoLength)

            val parts = AndroidMotionPhotoParser.extract(allBytes)
            assertTrue("Expected non-null extracted parts", parts != null)
            assertTrue(AndroidMotionPhotoParser.hasJpegHeader(parts!!.stillBytes))
            assertTrue(AndroidMotionPhotoParser.isIsoBmff(parts.videoBytes))
            assertEquals(allBytes.size - videoBytes.size, parts.stillBytes.size)
            assertTrue(videoBytes.contentEquals(parts.videoBytes))

            val plainJpeg = Base64.getDecoder().decode(ONE_PIXEL_JPEG)
            assertFalse(AndroidMotionPhotoParser.parse(plainJpeg).hasMotionPhoto)
            assertNull(AndroidMotionPhotoParser.extract(plainJpeg))
        } finally {
            image.delete()
            video.delete()
            output.delete()
        }
    }

    @Test
    fun selectsVendorProfileAndFileNameByManufacturerAndBrand() {
        assertEquals(MotionPhotoExportProfile.Honor, defaultMotionPhotoExportProfile("HONOR", "HONOR"))
        assertEquals(MotionPhotoExportProfile.Honor, defaultMotionPhotoExportProfile("HUAWEI", "HONOR"))
        assertEquals(MotionPhotoExportProfile.Honor, defaultMotionPhotoExportProfile("HONOR", "HiHonor"))
        assertEquals(MotionPhotoExportProfile.Huawei, defaultMotionPhotoExportProfile("HUAWEI", "HUAWEI"))
        assertEquals(MotionPhotoExportProfile.Xiaomi, defaultMotionPhotoExportProfile("Xiaomi", "Xiaomi"))
        assertEquals(MotionPhotoExportProfile.Xiaomi, defaultMotionPhotoExportProfile("Xiaomi", "Redmi"))
        assertEquals(MotionPhotoExportProfile.Xiaomi, defaultMotionPhotoExportProfile("Xiaomi", "POCO"))
        assertEquals(MotionPhotoExportProfile.Xiaomi, defaultMotionPhotoExportProfile("blackshark", "blackshark"))
        assertEquals(MotionPhotoExportProfile.VivoSingle, defaultMotionPhotoExportProfile("vivo", "vivo"))
        assertEquals(MotionPhotoExportProfile.VivoSingle, defaultMotionPhotoExportProfile("VIVO", "iQOO"))
        assertEquals(MotionPhotoExportProfile.Oppo, defaultMotionPhotoExportProfile("OPPO", "OPPO"))
        assertEquals(MotionPhotoExportProfile.Oppo, defaultMotionPhotoExportProfile("OnePlus", "OnePlus"))
        assertEquals(MotionPhotoExportProfile.Oppo, defaultMotionPhotoExportProfile("realme", "realme"))
        assertEquals(MotionPhotoExportProfile.Samsung, defaultMotionPhotoExportProfile("samsung", "samsung"))
        assertEquals(MotionPhotoExportProfile.Meizu, defaultMotionPhotoExportProfile("Meizu", "meizu"))
        assertEquals(MotionPhotoExportProfile.Meizu, defaultMotionPhotoExportProfile("meizu", "mblu"))
        assertEquals(MotionPhotoExportProfile.Nubia, defaultMotionPhotoExportProfile("nubia", "nubia"))
        assertEquals(MotionPhotoExportProfile.Nubia, defaultMotionPhotoExportProfile("nubia", "RedMagic"))
        assertEquals(MotionPhotoExportProfile.Nubia, defaultMotionPhotoExportProfile("ZTE", "ZTE"))
        assertEquals(MotionPhotoExportProfile.Standard, defaultMotionPhotoExportProfile("Google", "google"))
        assertEquals(MotionPhotoExportProfile.Standard, defaultMotionPhotoExportProfile("Sony", "sony"))

        assertEquals("MVIMG_12345.jpg", motionPhotoFileName(MotionPhotoExportProfile.Xiaomi, 12345L))
        assertEquals("cobo_live_12345.MP.jpg", motionPhotoFileName(MotionPhotoExportProfile.Standard, 12345L))
        for (p in listOf(
            MotionPhotoExportProfile.Honor,
            MotionPhotoExportProfile.Huawei,
            MotionPhotoExportProfile.Oppo,
            MotionPhotoExportProfile.VivoSingle,
            MotionPhotoExportProfile.Samsung,
            MotionPhotoExportProfile.Meizu,
            MotionPhotoExportProfile.Nubia,
        )) {
            assertEquals("cobo_live_12345.jpg", motionPhotoFileName(p, 12345L))
        }
    }

    @Test
    fun exportsVivoSingleMotionPhotoAndShiftsStcoOffsets() {
        val image = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG), ".jpg")
        val mp4FastStart = mp4WithStcoAndMdat(moovFirst = true, initialChunkOffset = 200)
        val video = tempFile(mp4FastStart, ".mp4")
        val output = File.createTempFile("cobo-motion-vivo-", ".jpg").apply { delete() }

        try {
            MotionPhotoExporter.export(
                sourceImage = image,
                video = video,
                destination = output,
                presentationTimestampUs = 500_000L,
                profile = MotionPhotoExportProfile.VivoSingle,
                photoWidth = 1080,
                photoHeight = 1440,
                videoWidth = 1080,
                videoHeight = 1440,
                videoRotation = 0,
                imageTime = 15,
            )

            val raw = output.readBytes()
            val text = raw.toString(Charsets.ISO_8859_1)
            val parsed = AndroidMotionPhotoParser.parse(raw)
            assertTrue(parsed.hasMotionPhoto)
            assertTrue(text.contains("VCamera:VMotionPhotoVersion=\"1\""))
            assertTrue(text.contains("VCamera:VMediaKitVersion=\"1.0.0.9\""))
            assertTrue(text.contains("GCamera:MotionPhoto=\"1\""))
            assertTrue(text.contains("Camera:MotionPhoto=\"1\""))
            assertTrue(text.contains("vivoMediaExtInfovivo"))
            assertTrue(text.contains("cameralbum!"))
            assertTrue(text.contains("LivePhotoExtension"))

            val parts = AndroidMotionPhotoParser.extract(raw)!!
            assertTrue(AndroidMotionPhotoParser.hasJpegHeader(parts.stillBytes))
            assertTrue(AndroidMotionPhotoParser.isIsoBmff(parts.videoBytes))
            assertEquals(parsed.declaredVideoLength, parsed.embeddedVideoLength)
            assertEquals(parts.videoBytes.size.toLong(), parsed.embeddedVideoLength)

            // 验证 stco 偏移在插入 lpex 后同步平移，且 mdat 在 moov 之前时不误移
            val mdatFirst = mp4WithStcoAndMdat(moovFirst = false, initialChunkOffset = 20)
            val mdatFirstWithLpex = VivoMotionPhotoSupport.insertLpexIntoMoov(mdatFirst, 1080, 1440, 1080, 1440, 0, 500_000L)
            assertTrue(mdatFirstWithLpex.toString(Charsets.ISO_8859_1).contains("LivePhotoExtension"))
            val stcoAtMdatFirst = mdatFirstWithLpex.toString(Charsets.ISO_8859_1).indexOf("stco")
            val chunkOffsetAfter = readBe32(mdatFirstWithLpex, stcoAtMdatFirst + 12)
            assertEquals(20L, chunkOffsetAfter)

            val moovFirstWithLpex = VivoMotionPhotoSupport.insertLpexIntoMoov(mp4FastStart, 1080, 1440, 1080, 1440, 0, 500_000L)
            val addedBytes = moovFirstWithLpex.size - mp4FastStart.size
            assertTrue(addedBytes > 0)
            val stcoAtMoovFirst = moovFirstWithLpex.toString(Charsets.ISO_8859_1).indexOf("stco")
            val shiftedOffset = readBe32(moovFirstWithLpex, stcoAtMoovFirst + 12)
            assertEquals(200L + addedBytes, shiftedOffset)
        } finally {
            image.delete()
            video.delete()
            output.delete()
        }
    }

    @Test
    fun exportsAndExtractsXiaomiWithDualXmpExifTagsAndStrippedMpf() {
        val baseJpeg = Base64.getDecoder().decode(ONE_PIXEL_JPEG)
        val mp4 = mp4Bytes("mp42")
        val variants = listOf(
            baseJpeg.withFakeMpfApp2(),
            baseJpeg.withExifSegment(littleEndian = true),
            baseJpeg.withExifSegment(littleEndian = false),
        )
        for (srcBytes in variants) {
            val image = tempFile(srcBytes, ".jpg")
            val video = tempFile(mp4, ".mp4")
            val output = File.createTempFile("cobo-motion-xiaomi-", ".jpg").apply { delete() }
            try {
                MotionPhotoExporter.export(
                    sourceImage = image,
                    video = video,
                    destination = output,
                    presentationTimestampUs = 600_000L,
                    profile = MotionPhotoExportProfile.Xiaomi,
                )
                val raw = output.readBytes()
                val text = raw.toString(Charsets.ISO_8859_1)
                assertTrue(text.contains("GCamera:MotionPhoto=\"1\""))
                assertTrue(text.contains("GCamera:MicroVideo=\"1\""))
                assertTrue(text.contains("GCamera:MicroVideoOffset=\"${mp4.size}\""))
                assertTrue(text.contains("GCamera:MicroVideoPresentationTimestampUs=\"600000\""))
                assertFalse("MPF APP2 should be stripped when no GainMap", text.contains("MPF\u0000"))
                assertTrue(JpegExifPatcher.hasExifTag(raw, 0x8897))
                assertTrue(JpegExifPatcher.hasExifTag(raw, 0x889F))
                assertTrue(JpegExifPatcher.hasExifTag(raw, 0x9A01))
                // 既有小端/大端 EXIF 中的原有 0x010F Make 标签应完好保留
                if (srcBytes.contentEquals(variants[1]) || srcBytes.contentEquals(variants[2])) {
                    assertTrue(JpegExifPatcher.hasExifTag(raw, 0x010F))
                }
                val parsed = AndroidMotionPhotoParser.parse(raw)
                val parsedFile = AndroidMotionPhotoParser.parse(output)
                assertEquals(mp4.size.toLong(), parsed.embeddedVideoLength)
                assertEquals(mp4.size.toLong(), parsedFile.embeddedVideoLength)
                assertEquals(600_000L, parsed.presentationTimestampUs)
                val parts = AndroidMotionPhotoParser.extract(raw)!!
                assertTrue(mp4.contentEquals(parts.videoBytes))
            } finally {
                image.delete()
                video.delete()
                output.delete()
            }
        }
    }

    @Test
    fun exportsAndExtractsHonorWithEisUuidBoxAnd60ByteLiveTail() {
        val image = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG), ".jpg")
        val mp4 = mp4WithStcoAndMdat(moovFirst = true, initialChunkOffset = 200)
        val video = tempFile(mp4, ".mp4")
        val output = File.createTempFile("cobo-motion-honor-", ".jpg").apply { delete() }
        try {
            MotionPhotoExporter.export(
                sourceImage = image,
                video = video,
                destination = output,
                presentationTimestampUs = 400_000L,
                profile = MotionPhotoExportProfile.Honor,
                videoWidth = 1080,
                videoHeight = 1920,
                imageTime = 12,
                frameCount = 3,
            )
            val raw = output.readBytes()
            val text = raw.toString(Charsets.ISO_8859_1)
            assertTrue(text.contains("Container:Directory"))
            assertFalse("Honor XMP does not declare MotionPhoto directly", text.contains("GCamera:MotionPhoto=\"1\""))
            assertTrue(text.contains(" honor.org.video"))
            assertTrue(text.contains("\"frameNum\":3"))
            assertTrue(text.contains("""\"srcDstWh\":[1080,1920,1080,1920]"""))

            val tail60 = raw.copyOfRange(raw.size - 60, raw.size).toString(Charsets.US_ASCII)
            assertEquals("v2_f12", tail60.substring(0, 20).trim())
            assertEquals("100:1000", tail60.substring(20, 40).trim())
            val liveMatch = Regex("""LIVE_(\d+)""").find(tail60.substring(40, 60))!!
            val liveLen = liveMatch.groupValues[1].toInt()
            val ftypStart = raw.size - 40 - liveLen
            assertEquals("ftyp", raw.copyOfRange(ftypStart + 4, ftypStart + 8).toString(Charsets.US_ASCII))

            val parsedMem = AndroidMotionPhotoParser.parse(raw)
            val parsedFile = AndroidMotionPhotoParser.parse(output)
            assertTrue(parsedMem.hasMotionPhoto)
            assertTrue(parsedFile.hasMotionPhoto)
            assertEquals((raw.size - ftypStart).toLong(), parsedMem.embeddedVideoLength)
            assertEquals((raw.size - ftypStart).toLong(), parsedFile.embeddedVideoLength)

            val parts = AndroidMotionPhotoParser.extract(raw)!!
            assertEquals(ftypStart, parts.stillBytes.size)
            assertTrue(AndroidMotionPhotoParser.hasJpegHeader(parts.stillBytes))
            assertTrue(AndroidMotionPhotoParser.isIsoBmff(parts.videoBytes))
            assertFalse(parts.videoBytes.toString(Charsets.ISO_8859_1).contains("LIVE_"))
        } finally {
            image.delete()
            video.delete()
            output.delete()
        }
    }

    @Test
    fun exportsAndExtractsHuaweiWithXmpAnd60ByteLiveTail() {
        val image = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG), ".jpg")
        val mp4 = mp4Bytes("mp42")
        val video = tempFile(mp4, ".mp4")
        val output = File.createTempFile("cobo-motion-huawei-", ".jpg").apply { delete() }
        try {
            MotionPhotoExporter.export(
                sourceImage = image,
                video = video,
                destination = output,
                presentationTimestampUs = 500_000L,
                profile = MotionPhotoExportProfile.Huawei,
                imageTime = 8,
            )
            val raw = output.readBytes()
            val text = raw.toString(Charsets.ISO_8859_1)
            assertTrue(text.contains("GCamera:MotionPhoto=\"1\""))
            assertTrue(text.contains("Item:Length=\"${mp4.size + 60}\""))
            val tail60 = raw.copyOfRange(raw.size - 60, raw.size).toString(Charsets.US_ASCII)
            assertEquals("v2_f8", tail60.substring(0, 20).trim())
            assertEquals("0:0", tail60.substring(20, 40).trim())
            assertEquals("LIVE_${mp4.size + 20}", tail60.substring(40, 60).trim())

            val parsed = AndroidMotionPhotoParser.parse(raw)
            val parsedFile = AndroidMotionPhotoParser.parse(output)
            assertEquals((mp4.size + 60).toLong(), parsed.embeddedVideoLength)
            assertEquals((mp4.size + 60).toLong(), parsedFile.embeddedVideoLength)

            val parts = AndroidMotionPhotoParser.extract(raw)!!
            assertTrue(AndroidMotionPhotoParser.hasJpegHeader(parts.stillBytes))
            assertTrue(mp4.contentEquals(parts.videoBytes))
        } finally {
            image.delete()
            video.delete()
            output.delete()
        }
    }

    @Test
    fun exportsAndExtractsOppoWithOpCameraXmpLpexAndTrailer() {
        val image = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG), ".jpg")
        val mp4 = mp4WithStcoAndMdat(moovFirst = true, initialChunkOffset = 200)
        val video = tempFile(mp4, ".mp4")
        val output = File.createTempFile("cobo-motion-oppo-", ".jpg").apply { delete() }
        try {
            MotionPhotoExporter.export(
                sourceImage = image,
                video = video,
                destination = output,
                presentationTimestampUs = 700_000L,
                profile = MotionPhotoExportProfile.Oppo,
                photoWidth = 1080,
                photoHeight = 1440,
                videoWidth = 1080,
                videoHeight = 1440,
                imageTime = 21,
            )
            val raw = output.readBytes()
            val text = raw.toString(Charsets.ISO_8859_1)
            assertTrue(text.contains("OpCamera:OLivePhotoVersion=\"2\""))
            assertTrue(text.contains("OpCamera:MotionPhotoOwner=\"oplus\""))
            assertTrue(text.contains("OpCamera:MotionPhotoPrimaryPresentationTimestampUs=\"700000\""))
            assertTrue(text.contains("GCamera:MotionPhoto=\"1\""))
            assertFalse("OPPO ColorOS XMP must not contain MicroVideo", text.contains("GCamera:MicroVideo"))
            assertTrue(text.contains("LivePhotoExtension"))
            assertTrue(text.contains("vivoMediaExtInfovivo"))
            val opVideoLen = Regex("""OpCamera:VideoLength="(\d+)"""").find(text)!!.groupValues[1].toLong()
            val parsed = AndroidMotionPhotoParser.parse(raw)
            assertTrue(parsed.embeddedVideoLength!! > opVideoLen)
            val parts = AndroidMotionPhotoParser.extract(raw)!!
            assertTrue(AndroidMotionPhotoParser.hasJpegHeader(parts.stillBytes))
            assertTrue(AndroidMotionPhotoParser.isIsoBmff(parts.videoBytes))
            assertEquals(parsed.embeddedVideoLength, parts.videoBytes.size.toLong())
        } finally {
            image.delete()
            video.delete()
            output.delete()
        }
    }

    @Test
    fun exportsAndExtractsSamsungWithSefHeaderAndFooter() {
        val image = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG), ".jpg")
        val mp4 = mp4Bytes("mp42")
        val video = tempFile(mp4, ".mp4")
        val output = File.createTempFile("cobo-motion-samsung-", ".jpg").apply { delete() }
        try {
            MotionPhotoExporter.export(
                sourceImage = image,
                video = video,
                destination = output,
                presentationTimestampUs = 300_000L,
                profile = MotionPhotoExportProfile.Samsung,
            )
            val raw = output.readBytes()
            val text = raw.toString(Charsets.ISO_8859_1)
            assertTrue(text.contains("GCamera:MotionPhoto=\"1\""))
            assertTrue(text.contains("Item:Padding=\"24\""))
            assertTrue(text.contains("Item:Length=\"${mp4.size + 32}\""))
            assertTrue(text.contains("MotionPhoto_Data"))
            assertTrue(text.contains("SEFH"))
            assertTrue(text.endsWith("SEFT"))

            val parsed = AndroidMotionPhotoParser.parse(raw)
            val parsedFile = AndroidMotionPhotoParser.parse(output)
            assertEquals((mp4.size + 32).toLong(), parsed.embeddedVideoLength)
            assertEquals((mp4.size + 32).toLong(), parsedFile.embeddedVideoLength)

            val parts = AndroidMotionPhotoParser.extract(raw)!!
            assertTrue(AndroidMotionPhotoParser.hasJpegHeader(parts.stillBytes))
            assertFalse(parts.stillBytes.toString(Charsets.ISO_8859_1).contains("MotionPhoto_Data"))
            assertTrue(mp4.contentEquals(parts.videoBytes))
        } finally {
            image.delete()
            video.delete()
            output.delete()
        }
    }

    @Test
    fun exportsAndExtractsMeizuWithMzCameraAndStrippedMpf() {
        val image = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG).withFakeMpfApp2(), ".jpg")
        val mp4 = mp4Bytes("mp42")
        val video = tempFile(mp4, ".mp4")
        val output = File.createTempFile("cobo-motion-meizu-", ".jpg").apply { delete() }
        try {
            MotionPhotoExporter.export(
                sourceImage = image,
                video = video,
                destination = output,
                presentationTimestampUs = 800_000L,
                profile = MotionPhotoExportProfile.Meizu,
            )
            val raw = output.readBytes()
            val text = raw.toString(Charsets.ISO_8859_1)
            val expectedLiveAttr = "0000000800_${mp4.size.toString().padStart(10, '0')}"
            assertTrue(text.contains("MZCamera:LivePhoto=\"$expectedLiveAttr\""))
            assertTrue(text.contains("Camera:MotionPhoto=\"1\""))
            assertTrue(text.contains("GCamera:MotionPhoto=\"1\""))
            assertTrue(text.contains("Item:Padding=\"8\""))
            assertFalse(text.contains("MPF\u0000"))

            val parsed = AndroidMotionPhotoParser.parse(raw)
            assertEquals(mp4.size.toLong(), parsed.embeddedVideoLength)
            val parts = AndroidMotionPhotoParser.extract(raw)!!
            assertTrue(mp4.contentEquals(parts.videoBytes))
        } finally {
            image.delete()
            video.delete()
            output.delete()
        }
    }

    @Test
    fun exportsAndExtractsNubiaWithUserCommentAnd30ByteTail() {
        val baseJpeg = Base64.getDecoder().decode(ONE_PIXEL_JPEG)
        val mp4 = mp4Bytes("mp42")
        for (srcBytes in listOf(baseJpeg, baseJpeg.withExifSegment(littleEndian = true))) {
            val image = tempFile(srcBytes, ".jpg")
            val video = tempFile(mp4, ".mp4")
            val output = File.createTempFile("cobo-motion-nubia-", ".jpg").apply { delete() }
            try {
                MotionPhotoExporter.export(
                    sourceImage = image,
                    video = video,
                    destination = output,
                    presentationTimestampUs = 250_000L,
                    profile = MotionPhotoExportProfile.Nubia,
                )
                val raw = output.readBytes()
                val text = raw.toString(Charsets.ISO_8859_1)
                assertTrue(text.contains("GCamera:MotionPhoto=\"1\""))
                assertTrue(text.contains("Item:Padding=\"1\""))
                assertTrue(text.contains("Item:Length=\"${mp4.size + 30}\""))

                val parts = AndroidMotionPhotoParser.extract(raw)!!
                assertEquals("livep", JpegExifPatcher.readExifUserComment(parts.stillBytes))
                assertEquals(0.toByte(), raw[parts.stillBytes.size])
                assertTrue(mp4.contentEquals(parts.videoBytes))

                val parsed = AndroidMotionPhotoParser.parse(raw)
                val parsedFile = AndroidMotionPhotoParser.parse(output)
                assertEquals((mp4.size + 30).toLong(), parsed.embeddedVideoLength)
                assertEquals((mp4.size + 30).toLong(), parsedFile.embeddedVideoLength)
            } finally {
                image.delete()
                video.delete()
                output.delete()
            }
        }
    }

    @Test
    fun preservesUltraHdrGainMapAcrossVendorProfiles() {
        val gainMapTail = Base64.getDecoder().decode(ONE_PIXEL_JPEG)
        val xmp = """
            <x:xmpmeta xmlns:x="adobe:ns:meta/">
              <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
                <rdf:Description
                    xmlns:hdrgm="http://ns.adobe.com/hdr-gain-map/1.0/"
                    xmlns:Container="http://ns.google.com/photos/1.0/container/"
                    xmlns:Item="http://ns.google.com/photos/1.0/container/item/"
                    hdrgm:Version="1.0">
                  <Container:Directory>
                    <rdf:Seq>
                      <rdf:li rdf:parseType="Resource">
                        <Container:Item Item:Mime="image/jpeg" Item:Semantic="Primary" Item:Length="0" Item:Padding="0"/>
                      </rdf:li>
                      <rdf:li rdf:parseType="Resource">
                        <Container:Item Item:Mime="image/jpeg" Item:Semantic="GainMap" Item:Length="${gainMapTail.size}" Item:Padding="0"/>
                      </rdf:li>
                    </rdf:Seq>
                  </Container:Directory>
                </rdf:Description>
              </rdf:RDF>
            </x:xmpmeta>
        """.trimIndent()
        val mp4 = mp4Bytes("mp42")
        for (profile in listOf(
            MotionPhotoExportProfile.Xiaomi,
            MotionPhotoExportProfile.Oppo,
            MotionPhotoExportProfile.Honor,
            MotionPhotoExportProfile.Huawei,
            MotionPhotoExportProfile.Samsung,
            MotionPhotoExportProfile.Meizu,
            MotionPhotoExportProfile.Nubia,
        )) {
            val image = tempFile(Base64.getDecoder().decode(ONE_PIXEL_JPEG).withXmp(xmp) + gainMapTail, ".jpg")
            val video = tempFile(mp4, ".mp4")
            val output = File.createTempFile("cobo-motion-hdr-${profile.name.lowercase()}-", ".jpg").apply { delete() }
            try {
                MotionPhotoExporter.export(image, video, output, 500_000L, profile = profile)
                val raw = output.readBytes()
                val text = raw.toString(Charsets.ISO_8859_1)
                val parsed = AndroidMotionPhotoParser.parse(raw)
                assertTrue("Expected UltraHDR for $profile", parsed.hasUltraHdr)
                assertTrue("Expected MotionPhoto for $profile", parsed.hasMotionPhoto)
                assertTrue("Expected GainMap item for $profile", text.contains("Item:Semantic=\"GainMap\""))
                val parts = AndroidMotionPhotoParser.extract(raw)!!
                assertTrue(AndroidMotionPhotoParser.hasJpegHeader(parts.stillBytes))
                assertTrue(AndroidMotionPhotoParser.isIsoBmff(parts.videoBytes))
            } finally {
                image.delete()
                video.delete()
                output.delete()
            }
        }
    }

    private fun ByteArray.withFakeMpfApp2(): ByteArray {
        val mpfPayload = "MPF\u0000\u0000\u0000\u0000\u0000".toByteArray(Charsets.US_ASCII)
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { stream ->
            stream.write(this, 0, 2)
            stream.writeByte(0xff)
            stream.writeByte(0xe2)
            stream.writeShort(mpfPayload.size + 2)
            stream.write(mpfPayload)
            stream.write(this, 2, size - 2)
        }
        return out.toByteArray()
    }

    private fun ByteArray.withExifSegment(littleEndian: Boolean): ByteArray {
        val bos = ByteArrayOutputStream()
        fun u16(v: Int) {
            if (littleEndian) {
                bos.write(v and 0xFF); bos.write((v ushr 8) and 0xFF)
            } else {
                bos.write((v ushr 8) and 0xFF); bos.write(v and 0xFF)
            }
        }
        fun u32(v: Int) {
            if (littleEndian) {
                bos.write(v and 0xFF); bos.write((v ushr 8) and 0xFF)
                bos.write((v ushr 16) and 0xFF); bos.write((v ushr 24) and 0xFF)
            } else {
                bos.write((v ushr 24) and 0xFF); bos.write((v ushr 16) and 0xFF)
                bos.write((v ushr 8) and 0xFF); bos.write(v and 0xFF)
            }
        }
        bos.write("Exif\u0000\u0000".toByteArray(Charsets.US_ASCII))
        if (littleEndian) {
            bos.write('I'.code); bos.write('I'.code)
        } else {
            bos.write('M'.code); bos.write('M'.code)
        }
        u16(0x002A)
        u32(8) // IFD0 offset
        // IFD0: 1 entry -> 0x010F Make ("Cobo" 4 bytes inline)
        u16(1)
        u16(0x010F); u16(2); u32(4); bos.write("Cobo".toByteArray(Charsets.US_ASCII))
        u32(0)
        val payload = bos.toByteArray()
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { stream ->
            stream.write(this, 0, 2)
            stream.writeByte(0xff)
            stream.writeByte(0xe1)
            stream.writeShort(payload.size + 2)
            stream.write(payload)
            stream.write(this, 2, size - 2)
        }
        return out.toByteArray()
    }

    private fun readBe32(bytes: ByteArray, offset: Int): Long =
        ((bytes[offset].toLong() and 0xFFL) shl 24) or
            ((bytes[offset + 1].toLong() and 0xFFL) shl 16) or
            ((bytes[offset + 2].toLong() and 0xFFL) shl 8) or
            (bytes[offset + 3].toLong() and 0xFFL)

    private fun mp4WithStcoAndMdat(moovFirst: Boolean, initialChunkOffset: Int): ByteArray {
        fun box(type: String, payload: ByteArray): ByteArray {
            val out = ByteArray(8 + payload.size)
            val sz = out.size
            out[0] = ((sz ushr 24) and 0xFF).toByte()
            out[1] = ((sz ushr 16) and 0xFF).toByte()
            out[2] = ((sz ushr 8) and 0xFF).toByte()
            out[3] = (sz and 0xFF).toByte()
            type.toByteArray(StandardCharsets.US_ASCII).copyInto(out, 4)
            payload.copyInto(out, 8)
            return out
        }
        val ftyp = box("ftyp", "mp42\u0000\u0000\u0000\u0000mp42".toByteArray(StandardCharsets.US_ASCII))
        val stcoPayload = ByteArray(12).apply {
            this[7] = 1
            this[8] = ((initialChunkOffset ushr 24) and 0xFF).toByte()
            this[9] = ((initialChunkOffset ushr 16) and 0xFF).toByte()
            this[10] = ((initialChunkOffset ushr 8) and 0xFF).toByte()
            this[11] = (initialChunkOffset and 0xFF).toByte()
        }
        val stbl = box("stbl", box("stco", stcoPayload))
        val minf = box("minf", stbl)
        val mdia = box("mdia", minf)
        val trak = box("trak", mdia)
        val moov = box("moov", trak)
        val mdat = box("mdat", ByteArray(120))
        return if (moovFirst) ftyp + moov + mdat else ftyp + mdat + moov
    }

    private fun tempFile(bytes: ByteArray, suffix: String): File =
        File.createTempFile("cobo-mp-test-", suffix).apply { writeBytes(bytes) }

    private fun mp4Bytes(brand: String): ByteArray {
        val brandBytes = brand.toByteArray(StandardCharsets.US_ASCII)
        require(brandBytes.size == 4)
        return byteArrayOf(
            0, 0, 0, 20,
            'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte(),
            brandBytes[0], brandBytes[1], brandBytes[2], brandBytes[3],
            0, 0, 0, 0,
            brandBytes[0], brandBytes[1], brandBytes[2], brandBytes[3],
            0, 0, 0, 12,
            'm'.code.toByte(), 'o'.code.toByte(), 'o'.code.toByte(), 'v'.code.toByte(),
            0, 0, 0, 0,
        )
    }

    private fun ByteArray.withXmp(xmp: String): ByteArray {
        val payload = "http://ns.adobe.com/xap/1.0/\u0000".toByteArray(Charsets.US_ASCII) +
            xmp.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        DataOutputStream(out).use { stream ->
            stream.write(this, 0, 2)
            stream.writeByte(0xff)
            stream.writeByte(0xe1)
            stream.writeShort(payload.size + 2)
            stream.write(payload)
            stream.write(this, 2, size - 2)
        }
        return out.toByteArray()
    }

    companion object {
        private const val ONE_PIXEL_JPEG =
            "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsLDBkSEw8UHRofHh0aHBwgJC4nICIsIxwcKDcpLDAxNDQ0Hyc5PTgyPC4zNDL/wAALCAABAAEBAREA/8QAFAABAAAAAAAAAAAAAAAAAAAACf/EABQQAQAAAAAAAAAAAAAAAAAAAAD/2gAIAQEAAD8AVN//2Q=="
    }
}
