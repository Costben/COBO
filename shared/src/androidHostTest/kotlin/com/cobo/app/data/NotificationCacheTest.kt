package com.cobo.app.data

import com.cobo.app.platform.PlatformFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

// C6
class NotificationCacheTest {

    private lateinit var dir: File

    @Before
    fun setUp() {
        dir = Files.createTempDirectory("notification-cache").toFile()
    }

    @After
    fun tearDown() {
        dir.deleteRecursively()
    }

    @Test
    fun roundTripsNotificationAndDirectMessageSnapshotsPerOwner() = runBlocking {
        val writer = NotificationCacheStore(PlatformFile(dir.path), mainDispatcher = Dispatchers.Unconfined)
        val user = User(id = "1001", name = "测试用户", avatar = "https://example.com/a.jpg")
        val target = Status(id = "9001", mid = "9001", textHtml = "原微博内容", createdAt = "12-13", source = "iPhone", user = user)
        val notif = NotificationItem(
            id = "n1",
            user = user,
            createdAt = "12-13",
            actionLabel = "赞了我的评论",
            textHtml = "赞的评论",
            targetStatus = target,
            commentId = "c1",
            rootCommentId = "r1",
            likes = 3,
            liked = true,
        )
        val dm = MessageItem(
            id = "m1",
            text = "私信你好",
            createdAt = "12-13",
            user = user,
            unread = 2,
            scheme = "/message/chat?uid=1001",
        )

        writer.putTab("u1", NotificationTab.AtWeibo, NotificationTabSnapshot(statuses = listOf(target), nextCursor = "c-at", end = false))
        writer.putTab("u1", NotificationTab.Like, NotificationTabSnapshot(notifications = listOf(notif), nextCursor = "c-like", end = true))
        writer.putMessages("u1", DirectMessageSnapshot(items = listOf(dm), nextPage = 2, end = true))
        writer.flushWritesForTest()

        val coldReader = NotificationCacheStore(PlatformFile(dir.path), mainDispatcher = Dispatchers.Unconfined)
        coldReader.attachAsync("u1")
        assertTrue(coldReader.isAttached("u1"))

        val restoredAt = coldReader.peekTab("u1", NotificationTab.AtWeibo)!!
        assertEquals(listOf("9001"), restoredAt.statuses.map { it.id })
        assertEquals("c-at", restoredAt.nextCursor)

        val restoredLike = coldReader.peekTab("u1", NotificationTab.Like)!!
        assertEquals(1, restoredLike.notifications.size)
        assertEquals("赞了我的评论", restoredLike.notifications[0].actionLabel)
        assertEquals("9001", restoredLike.notifications[0].targetStatus?.id)
        assertEquals("c1", restoredLike.notifications[0].commentId)
        assertEquals("r1", restoredLike.notifications[0].rootCommentId)
        assertTrue(restoredLike.end)

        val restoredDm = coldReader.peekMessages("u1")!!
        assertEquals(listOf("m1"), restoredDm.items.map { it.id })
        assertEquals("私信你好", restoredDm.items[0].text)

        coldReader.attachAsync("u2")
        assertNull(coldReader.peekTab("u2", NotificationTab.Like))
        assertNull(coldReader.peekMessages("u2"))

        coldReader.clear()
        coldReader.flushWritesForTest()
        val afterClear = NotificationCacheStore(PlatformFile(dir.path), mainDispatcher = Dispatchers.Unconfined)
        afterClear.attachAsync("u1")
        assertNull(afterClear.peekTab("u1", NotificationTab.AtWeibo))
        assertNull(afterClear.peekMessages("u1"))
    }

    @Test
    fun mergePreservesPaginationTailWhenFreshPageOverlapsOldItems() {
        val old = listOf(
            NotificationItem(id = "3", user = null, createdAt = "3", actionLabel = "赞", textHtml = "3"),
            NotificationItem(id = "2", user = null, createdAt = "2", actionLabel = "赞", textHtml = "2"),
            NotificationItem(id = "1", user = null, createdAt = "1", actionLabel = "赞", textHtml = "1"),
        )
        val overlappingFresh = listOf(
            NotificationItem(id = "4", user = null, createdAt = "4", actionLabel = "赞", textHtml = "4"),
            NotificationItem(id = "3", user = null, createdAt = "3", actionLabel = "赞", textHtml = "3"),
        )
        val merged = mergeNotificationItems(
            old = old,
            oldNextCursor = "cursor-page-2",
            oldEnd = false,
            fresh = overlappingFresh,
            freshNextCursor = "cursor-page-1",
        )
        assertEquals(listOf("4", "3", "2", "1"), merged.items.map { it.id })
        assertEquals("cursor-page-2", merged.nextCursor)
        assertEquals(false, merged.end)

        val covered = mergeNotificationItems(
            old = old,
            oldNextCursor = "cursor-page-2",
            oldEnd = false,
            fresh = listOf(NotificationItem(id = "10", user = null, createdAt = "10", actionLabel = "赞", textHtml = "10")),
            freshNextCursor = "cursor-only-10",
        )
        assertEquals(listOf("10"), covered.items.map { it.id })
        assertEquals("cursor-only-10", covered.nextCursor)
    }
}
