package com.cobo.app.ui.components

import com.cobo.app.data.ImageTopBarButton
import com.cobo.app.data.MessageItem
import com.cobo.app.data.User
import com.cobo.app.platform.imageExtensionForMime
import com.cobo.app.platform.sanitizeShareImageFileName
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageShareTest {

    @Test
    fun imageTopBarDefaultOrderIncludesShareAndPreservesCustomOrder() {
        assertEquals(
            listOf(
                ImageTopBarButton.Original,
                ImageTopBarButton.Save,
                ImageTopBarButton.Share,
            ),
            ImageTopBarButton.DefaultOrder,
        )
        assertEquals(ImageTopBarButton.DefaultOrder, ImageTopBarButton.parse(null))
        assertEquals(emptyList<ImageTopBarButton>(), ImageTopBarButton.parse(""))
        assertEquals(
            listOf(ImageTopBarButton.Save, ImageTopBarButton.Original),
            ImageTopBarButton.parse("save,original"),
        )
        assertEquals("打开分享面板（私信或外部应用）", ImageTopBarButton.Share.summary)
    }

    @Test
    fun detectImageMediaTypePrefersMagicBytesOverHeaderAndUrl() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00)
        assertEquals(
            ImageMediaType("image/png", "png"),
            detectImageMediaType(png, url = "https://example.com/a.jpg", headerMime = "image/jpeg"),
        )

        val gif89a = "GIF89a".encodeToByteArray() + byteArrayOf(0x01, 0x00)
        assertEquals(
            ImageMediaType("image/gif", "gif"),
            detectImageMediaType(gif89a, url = "https://example.com/a.jpg", headerMime = "image/jpeg"),
        )

        val gif87a = "GIF87a".encodeToByteArray()
        assertEquals(ImageMediaType("image/gif", "gif"), detectImageMediaType(gif87a))

        val webp = "RIFF".encodeToByteArray() + byteArrayOf(0, 0, 0, 0) + "WEBP".encodeToByteArray()
        assertEquals(
            ImageMediaType("image/webp", "webp"),
            detectImageMediaType(webp, url = "https://example.com/a.png"),
        )

        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte())
        assertEquals(
            ImageMediaType("image/jpeg", "jpg"),
            detectImageMediaType(jpeg, url = "https://example.com/a.webp", headerMime = "image/png"),
        )

        val heic = byteArrayOf(0, 0, 0, 24) + "ftypheic".encodeToByteArray()
        assertEquals(ImageMediaType("image/heic", "heic"), detectImageMediaType(heic))
    }

    @Test
    fun detectImageMediaTypeFallsBackToHeaderThenUrlThenJpeg() {
        val unknown = byteArrayOf(0x01, 0x02, 0x03)
        assertEquals(
            ImageMediaType("image/webp", "webp"),
            detectImageMediaType(unknown, url = "https://example.com/a.jpg", headerMime = "image/webp; charset=binary"),
        )
        assertEquals(
            ImageMediaType("image/png", "png"),
            detectImageMediaType(unknown, url = "https://example.com/a.PNG?foo=bar#baz", headerMime = "application/octet-stream"),
        )
        assertEquals(
            ImageMediaType("image/gif", "gif"),
            detectImageMediaType(unknown, url = "https://example.com/anim.gif?t=1"),
        )
        assertEquals(
            ImageMediaType("image/heic", "heic"),
            detectImageMediaType(unknown, url = "https://example.com/photo.heif"),
        )
        assertEquals(
            ImageMediaType("image/jpeg", "jpg"),
            detectImageMediaType(unknown, url = "https://example.com/noext"),
        )
    }

    @Test
    fun buildAndSanitizeShareFileNames() {
        assertEquals("cobo_share_1234.webp", buildShareImageFileName(ImageMediaType("image/webp", "webp"), 1234L))
        assertEquals("png", imageExtensionForMime("image/png; charset=utf-8"))
        assertEquals("gif", imageExtensionForMime("image/gif"))
        assertEquals("webp", imageExtensionForMime("image/webp"))
        assertEquals("heic", imageExtensionForMime("image/heif"))
        assertEquals("jpg", imageExtensionForMime("image/jpeg"))
        assertEquals("jpg", imageExtensionForMime("application/octet-stream"))

        assertEquals("pic.png", sanitizeShareImageFileName("../../dir/pic.png", "image/jpeg", 99L))
        assertEquals("pic.webp", sanitizeShareImageFileName("dir\\pic", "image/webp", 99L))
        assertEquals("a_b_c.gif", sanitizeShareImageFileName("a:b?c.gif", "image/gif", 99L))
        assertEquals("cobo_share_99.png", sanitizeShareImageFileName("..", "image/png", 99L))
        assertEquals("cobo_share_99.jpg", sanitizeShareImageFileName("   ", "", 99L))
    }

    @Test
    fun filtersDeduplicatesLimitsAndNamesConversations() {
        fun dm(id: String, uid: String, name: String, gid: String = "") = MessageItem(
            id = id,
            text = "",
            createdAt = "",
            user = User(id = uid, name = name, avatar = ""),
            unread = 0,
            scheme = "",
            gid = gid,
        )

        val raw = listOf(
            dm("1", "", "无效会话"),
            dm("2", "u1", "Alice"),
            dm("2b", "u1", "Alice 重复"),
            dm("3", "", "技术交流群", gid = "g1"),
            dm("4", "u2", "  "),
            dm("5", "", "   ", gid = "g2"),
        ) + (3..10).map { idx -> dm("m$idx", "u$idx", "联系人$idx") }

        val filtered = filterDirectMessageConversations(raw)
        assertEquals(12, filtered.size)
        assertEquals("Alice", directMessageTargetName(filtered[0]))
        assertEquals("技术交流群", directMessageTargetName(filtered[1]))
        assertEquals("私信对象", directMessageTargetName(filtered[2]))
        assertEquals("群聊", directMessageTargetName(filtered[3]))

        val searched = filterDirectMessageConversations(raw, "ALICE")
        assertEquals(listOf("u1"), searched.map { it.user?.id })

        val groupSearch = filterDirectMessageConversations(raw, "交流")
        assertEquals(listOf("g1"), groupSearch.map { it.gid })

        val recent = recentDirectMessageConversations(raw, limit = 8)
        assertEquals(8, recent.size)
        assertEquals("u1", recent.first().user?.id)
        assertEquals("u6", recent.last().user?.id)
    }
}
