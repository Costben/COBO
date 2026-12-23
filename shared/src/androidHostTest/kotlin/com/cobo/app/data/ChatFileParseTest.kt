package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatFileParseTest {

    @Test
    fun parsesMediaType5GroupFileMessageWithoutMisclassifyingVideo() {
        val pdfJson = JSONObject()
            .put("idstr", "9001")
            .put("sender_id", "12345")
            .put("recipient_id", "4671234567890123")
            .put("media_type", 5)
            .put("content", "[文件]")
            .put("fids", JSONArray().put("500123456789"))
            .put(
                "attachinfo",
                JSONArray().put(
                    JSONObject()
                        .put("fid", "500123456789")
                        .put("filename", "赛前分析报告.pdf")
                        .put("filesize", 2_516_582L),
                ),
            )
        val parsed = ChatMessage.fromClient(pdfJson)
        assertNotNull(parsed)
        assertTrue(parsed!!.isFile)
        assertFalse(parsed.isVideo)
        assertFalse(parsed.isImage)
        assertEquals("500123456789", parsed.fileAttachment?.fid)
        assertEquals("赛前分析报告.pdf", parsed.fileAttachment?.name)
        assertEquals(2_516_582L, parsed.fileAttachment?.sizeBytes)
        assertEquals("application/pdf", parsed.fileAttachment?.mimeType)
        assertEquals(
            "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=500123456789",
            parsed.fileAttachment?.downloadUrl,
        )

        val videoJson = JSONObject()
            .put("id", "9002")
            .put("sender_id", "12345")
            .put("media_type", 5)
            .put("text", "精彩集锦.mp4")
            .put("fids", JSONArray().put("500999888777"))
        val videoMsg = ChatMessage.from(videoJson)
        assertNotNull(videoMsg)
        assertTrue(videoMsg!!.isVideo)
        assertFalse(videoMsg.isFile)
    }

    @Test
    fun parsesPlainAndJsonpMetaQueryResponses() {
        val plain = """{"filename":"统计表","extension":"xlsx","filesize":20480}"""
        val meta = parseChatFileMetaJson(plain, "fid_1")
        assertNotNull(meta)
        assertEquals("统计表.xlsx", meta!!.name)
        assertEquals(20480L, meta.sizeBytes)
        assertEquals(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            meta.mimeType,
        )

        val jsonp = """cb_123({"data":{"file_name":"说明文档.docx","file_size":1048576}});"""
        val meta2 = parseChatFileMetaJson(jsonp, "fid_2")
        assertNotNull(meta2)
        assertEquals("说明文档.docx", meta2!!.name)
        assertEquals(1048576L, meta2.sizeBytes)
        assertEquals("fid_2", meta2.fid)

        assertNull(parseChatFileMetaJson("not json at all", "fid_3"))
    }

    @Test
    fun handlesContentDispositionSanitizeAndSizeFormatting() {
        assertEquals(
            "赛程表 2026.pdf",
            extractContentDispositionFileName("attachment; filename*=UTF-8''%E8%B5%9B%E7%A8%8B%E8%A1%A8%202026.pdf"),
        )
        assertEquals(
            "notes.txt",
            extractContentDispositionFileName("""attachment; filename="notes.txt""""),
        )
        assertEquals("a_b_c.pdf", sanitizeChatFileName("a/b:c.pdf", "12345678"))
        assertEquals("weibo_file_12345678.pdf", sanitizeChatFileName("群文件", "999912345678", "application/pdf"))
        assertEquals("512 B", formatChatFileSize(512L))
        assertEquals("1.5 KB", formatChatFileSize(1536L))
        assertEquals("2 MB", formatChatFileSize(2L * 1024L * 1024L))
    }

    @Test
    fun extractsGroupSchemeFallbackFromPageInfoButtonOrPageId() {
        val statusObj = JSONObject()
        val pageInfo = JSONObject()
            .put("type", "group")
            .put("page_title", "足球推荐分析4群")
            .put("content1", "784人")
            .put("page_id", "2304914671234567890123")
            .put("page_pic", JSONObject().put("url", "https://wx1.sinaimg.cn/orj360/avatar.jpg"))
        val bigPic = extractBigPicInfo(statusObj, pageInfo, emptyList(), hasVideo = false, isVote = false)
        assertNotNull(bigPic)
        assertEquals("https://m.weibo.cn/p/index?containerid=2304914671234567890123", bigPic!!.scheme)
    }
}
