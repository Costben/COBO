package com.cobo.app.data

import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DirectMessageRecallTest {

    @Test
    fun buildsWebImRecallRequests() {
        val (dmUrl, dmForm) = buildWebImRecallMessageRequest(messageId = " 987654321 ", gid = "")
        assertEquals("https://api.weibo.com/webim/2/direct_messages/recall.json", dmUrl)
        assertEquals("987654321", dmForm["id"])
        assertEquals("209678993", dmForm["source"])
        assertNull(dmForm["gid"])
        assertNull(dmForm["mid"])

        val (groupUrl, groupForm) = buildWebImRecallMessageRequest(messageId = " 987654321 ", gid = " 4891234567 ")
        assertEquals("https://api.weibo.com/webim/groupchat/recall.json", groupUrl)
        assertEquals("4891234567", groupForm["gid"])
        assertEquals("987654321", groupForm["mid"])
        assertEquals("209678993", groupForm["source"])
        assertNull(groupForm["id"])
    }

    @Test
    fun parsesWebImRecallResponses() {
        val groupWithText = JSONObject()
            .put("result", true)
            .put("ts", 1734858800L)
            .put("info", JSONObject().put("recall_text", "你撤回了一条消息。"))
        assertEquals("你撤回了一条消息", parseWebImRecallResponse(groupWithText))

        assertEquals("你撤回了一条消息", parseWebImRecallResponse(JSONObject().put("result", true)))
        assertEquals("你撤回了一条消息", parseWebImRecallResponse(JSONObject().put("recall_text", "你撤回了一条消息")))
        assertEquals("你撤回了一条消息", parseWebImRecallResponse(JSONObject().put("id", 1001L)))
    }

    @Test
    fun mapsExpiredAndInvalidRecallErrors() {
        assertTrue(isWebImRecallExpiredError("只能撤销三分钟之内的消息"))
        assertTrue(isWebImRecallExpiredError("recall msg not allowed, over 3 mins!"))
        assertFalse(isWebImRecallExpiredError("网络超时"))

        val expiredZh = runCatching {
            parseWebImRecallResponse(JSONObject().put("error_code", 20019).put("error", "只能撤销三分钟之内的消息"))
        }.exceptionOrNull() as? ApiException
        assertNotNull(expiredZh)
        assertEquals("无法撤回超过 3 分钟的消息", expiredZh!!.message)
        assertEquals("20019", expiredZh.errno)

        val expiredEn = normalizeWebImRecallError(
            ApiException("recall msg not allowed, over 3 mins!", errno = "20020"),
        ) as? ApiException
        assertNotNull(expiredEn)
        assertEquals("无法撤回超过 3 分钟的消息", expiredEn!!.message)
        assertEquals("20020", expiredEn.errno)

        val resultFalse = runCatching {
            parseWebImRecallResponse(JSONObject().put("result", false))
        }.exceptionOrNull() as? ApiException
        assertNotNull(resultFalse)
        assertEquals("撤回失败", resultFalse!!.message)

        val okZero = runCatching {
            parseWebImRecallResponse(JSONObject().put("ok", 0).put("msg", "无权撤回"))
        }.exceptionOrNull() as? ApiException
        assertNotNull(okZero)
        assertEquals("无权撤回", okZero!!.message)

        val emptyObj = runCatching {
            parseWebImRecallResponse(JSONObject())
        }.exceptionOrNull() as? ApiException
        assertNotNull(emptyObj)
        assertEquals("撤回失败", emptyObj!!.message)
    }
}
