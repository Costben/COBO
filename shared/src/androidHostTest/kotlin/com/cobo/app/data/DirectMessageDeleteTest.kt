package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.PlatformContext
import com.cobo.app.platform.PlatformFile
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** C1: 覆盖 Android 与 iOS 共享的私信删除请求构造、响应校验与会话匹配逻辑。 */
class DirectMessageDeleteTest {

    @Test
    fun buildsWebImConversationDeleteRequests() {
        val (dmUrl, dmForm) = buildWebImDeleteConversationRequest(uid = " 123456 ", gid = "")
        assertEquals("https://api.weibo.com/webim/2/direct_messages/destroy_batch.json", dmUrl)
        assertEquals("123456", dmForm["uid"])
        assertEquals("209678993", dmForm["source"])
        assertNull(dmForm["keep_entrance"])

        val (groupUrl, groupForm) = buildWebImDeleteConversationRequest(uid = "123456", gid = " 4891234567 ")
        assertEquals("https://api.weibo.com/webim/groupchat/delete_message.json", groupUrl)
        assertEquals("4891234567", groupForm["id"])
        assertEquals("0", groupForm["keep_entrance"])
        assertEquals("209678993", groupForm["source"])

        val (pubUrl, pubForm) = buildWebImDeletePublicConversationRequest(uid = " 5878659096 ")
        assertEquals("https://api.weibo.com/webim/2/direct_messages/public/destroy_batch.json", pubUrl)
        assertEquals("5878659096", pubForm["uid"])
        assertEquals("209678993", pubForm["source"])
    }

    @Test
    fun buildsWebImSingleMessageDeleteRequests() {
        val (dmUrl, dmForm) = buildWebImDeleteMessageRequest(messageId = " 987654321 ", gid = "")
        assertEquals("https://api.weibo.com/webim/2/direct_messages/destroy.json", dmUrl)
        assertEquals("987654321", dmForm["id"])
        assertEquals("209678993", dmForm["source"])
        assertNull(dmForm["mid"])

        val (groupUrl, groupForm) = buildWebImDeleteMessageRequest(messageId = " 987654321 ", gid = " 4891234567 ")
        assertEquals("https://api.weibo.com/webim/groupchat/delete_message.json", groupUrl)
        assertEquals("4891234567", groupForm["id"])
        assertEquals("987654321", groupForm["mid"])
        assertEquals("209678993", groupForm["source"])
    }

    @Test
    fun parsesJsonObjectsAndArrays() {
        val obj = Api.parseJsonObjectOrArray("""{"result":true}""")
        assertNotNull(obj)
        assertTrue(obj!!.optBoolean("result", false))

        val arr = Api.parseJsonObjectOrArray("""[{"id":101}]""")
        assertNotNull(arr)
        assertEquals(1, arr!!.optJSONArray("items")?.length())

        val emptyArr = Api.parseJsonObjectOrArray("[]")
        assertNotNull(emptyArr)
        assertEquals(0, emptyArr!!.optJSONArray("items")?.length())

        assertNull(Api.parseJsonObjectOrArray("<html>error</html>"))
    }

    @Test
    fun validatesDeleteResponses() {
        ensureDirectMessageDeleteOk(JSONObject().put("result", true), "删除失败")
        ensureDirectMessageDeleteOk(JSONObject().put("id", 1001L), "删除失败")
        ensureDirectMessageDeleteOk(
            JSONObject().put("items", JSONArray().put(JSONObject().put("id", 1001L))),
            "删除失败",
            requireNonEmptyItems = true,
        )

        val errByCode = runCatching {
            ensureDirectMessageDeleteOk(
                JSONObject().put("error_code", 21301).put("error", "auth failed"),
                "删除失败",
            )
        }.exceptionOrNull() as? ApiException
        assertNotNull(errByCode)
        assertEquals("21301", errByCode!!.errno)
        assertEquals("auth failed", errByCode.message)

        val errByResultFalse = runCatching {
            ensureDirectMessageDeleteOk(JSONObject().put("result", false), "删除失败")
        }.exceptionOrNull() as? ApiException
        assertNotNull(errByResultFalse)
        assertEquals("删除失败", errByResultFalse!!.message)

        val errByEmptyItems = runCatching {
            ensureDirectMessageDeleteOk(
                JSONObject().put("items", JSONArray()),
                "删除失败",
                requireNonEmptyItems = true,
            )
        }.exceptionOrNull() as? ApiException
        assertNotNull(errByEmptyItems)

        val errByEmptyObject = runCatching {
            ensureDirectMessageDeleteOk(JSONObject(), "删除失败")
        }.exceptionOrNull() as? ApiException
        assertNotNull(errByEmptyObject)
        assertEquals("删除失败", errByEmptyObject!!.message)
    }

    @Test
    fun fallsBackFromContainerOnlyOnAppkeyOrEndpointErrors() {
        val isAppkey: (Throwable) -> Boolean = { (it as? ApiException)?.errno == "40314" }
        assertTrue(shouldFallbackFromContainerDelete(ApiException("Need high level appkey", "40314"), isAppkey))
        assertTrue(shouldFallbackFromContainerDelete(ApiHttpException(404, "not found"), isAppkey))
        assertTrue(shouldFallbackFromContainerDelete(ApiException("param error", "10008"), isAppkey))
        assertFalse(
            shouldFallbackFromContainerDelete(
                ApiException("你的账号暂时无法进行发博、发评、关注、点赞等操作，可在验证身份后恢复。", "20034"),
                isAppkey,
            ),
        )
    }

    @Test
    fun prefersActionableDeleteErrorOverAppkeyRejection() {
        val appkeyErr = ApiException("Need a high level appkey!", errno = "40314")
        val fallbackErr = ApiException("登录已失效", errno = "21301")
        val picked = preferredDirectMessageDeleteError(
            primary = appkeyErr,
            fallback = fallbackErr,
            isAppkey = { (it as? ApiException)?.errno == "40314" },
            defaultMessage = "删除失败",
        )
        assertEquals("登录已失效", picked.message)
    }

    @Test
    fun matchesSameConversationAcrossDirectAndGroupRows() {
        val alice1 = MessageItem(
            id = "m1",
            text = "hi",
            createdAt = "",
            user = User(id = "100", name = "Alice", avatar = ""),
            unread = 0,
            scheme = "/message/chat?uid=100",
        )
        val alice2 = alice1.copy(id = "m2", text = "hello")
        val bob = alice1.copy(user = User(id = "200", name = "Bob", avatar = ""), scheme = "/message/chat?uid=200")
        val group1 = MessageItem(
            id = "g1",
            text = "group",
            createdAt = "",
            user = User(id = "100", name = "Group A", avatar = ""),
            unread = 0,
            scheme = "/message/chat?gid=9001",
            gid = "9001",
        )
        val group2 = group1.copy(scheme = "/message/chat?gid=9002", gid = "9002")

        assertTrue(alice1.sameConversation(alice2))
        assertFalse(alice1.sameConversation(bob))
        assertFalse(alice1.sameConversation(group1))
        assertTrue(group1.sameConversation(group1.copy(id = "g99")))
        assertFalse(group1.sameConversation(group2))
    }

    @Test
    fun offersLocalDeleteOnlyWhenGroupMissing() {
        assertTrue(
            shouldOfferLocalConversationDelete(
                ApiException("群不存在，有疑问请咨询微博客服"),
                gid = "9001",
            ),
        )
        assertTrue(
            shouldOfferLocalConversationDelete(
                ApiException("群聊不存在"),
                gid = "9001",
            ),
        )
        assertFalse(
            shouldOfferLocalConversationDelete(
                ApiException("登录已失效", "21301"),
                gid = "9001",
            ),
        )
        assertFalse(
            shouldOfferLocalConversationDelete(
                ApiException("群不存在，有疑问请咨询微博客服"),
                gid = "",
            ),
        )
    }

    @Test
    fun persistsAndFiltersHiddenConversationsPerAccount() {
        val dir = Files.createTempDirectory("cobo-hidden-dm").toFile()
        try {
            val baseDir = PlatformFile(dir.absolutePath)
            val alice = MessageItem(
                id = "m1",
                text = "hi",
                createdAt = "",
                user = User(id = "100", name = "Alice", avatar = ""),
                unread = 0,
                scheme = "/message/chat?uid=100",
            )
            val deadGroup = MessageItem(
                id = "g1",
                text = "group",
                createdAt = "",
                user = User(id = "100", name = "Dead Group", avatar = ""),
                unread = 0,
                scheme = "/message/chat?gid=9001",
                gid = "9001",
            )
            val liveGroup = deadGroup.copy(id = "g2", scheme = "/message/chat?gid=9002", gid = "9002")

            val store1 = Store(PlatformContext(), baseDir)
            store1.hideConversation(deadGroup, accountUid = "1001")

            val reopened = Store(PlatformContext(), baseDir)
            assertEquals(setOf("gid:9001"), reopened.hiddenConversationKeys("1001"))
            assertEquals(emptySet<String>(), reopened.hiddenConversationKeys("1002"))

            val visibleFor1001 = filterVisibleConversations(
                listOf(alice, deadGroup, liveGroup),
                reopened.hiddenConversationKeys("1001"),
            )
            assertEquals(listOf(alice, liveGroup), visibleFor1001)
            assertEquals(
                listOf(alice, deadGroup, liveGroup),
                filterVisibleConversations(
                    listOf(alice, deadGroup, liveGroup),
                    reopened.hiddenConversationKeys("1002"),
                ),
            )
        } finally {
            dir.deleteRecursively()
        }
    }
}
