package com.cobo.app.mcp

import com.cobo.app.data.Comment
import com.cobo.app.data.Status
import com.cobo.app.data.User
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.Inet4Address
import java.net.ServerSocket

class CoboMcpServerTest {
    private val key = "a".repeat(43)
    private val httpClient = OkHttpClient()

    private fun rpc(method: String, params: JsonObject? = null): JsonObject = buildJsonObject {
        put("jsonrpc", "2.0")
        put("id", 1)
        put("method", method)
        if (params != null) put("params", params)
    }

    private fun call(tool: String, args: JsonObject = JsonObject(emptyMap())): JsonObject = rpc(
        "tools/call",
        buildJsonObject {
            put("name", tool)
            put("arguments", args)
        },
    )

    private fun sendHttp(
        port: Int,
        body: String,
        method: String = "POST",
        path: String = "/mcp",
        auth: String? = key,
        origin: String? = null,
        version: String? = null,
        contentType: String = "application/json",
    ): Pair<Int, String> {
        val builder = Request.Builder().url("http://127.0.0.1:$port$path")
        if (auth != null) builder.header("Authorization", "Bearer $auth")
        if (origin != null) builder.header("Origin", origin)
        if (version != null) builder.header("MCP-Protocol-Version", version)
        if (method == "POST") {
            builder.post(body.toRequestBody(contentType.toMediaType()))
        } else {
            builder.method(method, null)
        }
        httpClient.newCall(builder.build()).execute().use { response ->
            return response.code to (response.body?.string().orEmpty())
        }
    }

    @Test
    fun authenticatedHttpLifecycleOriginRotationAndSizeLimits() {
        val protocol = CoboMcpProtocol(
            handler = McpToolHandler { name, _ -> McpToolResult("ok:$name", failed = false) },
            token = key,
            allowWrite = true,
            intervalMillis = 0L,
        )
        val server = PlatformMcpHttpServer(protocol, Dispatchers.IO)
        server.start(0)
        try {
            val port = server.port!!
            assertEquals(401, sendHttp(port, "{}", auth = "bad").first)
            assertEquals(403, sendHttp(port, "{}", origin = "http://localhost").first)
            assertEquals(404, sendHttp(port, "{}", path = "/other").first)
            assertEquals(405, sendHttp(port, "", method = "GET").first)
            assertEquals(400, sendHttp(port, "{}", version = "invalid").first)
            assertEquals(415, sendHttp(port, "{}", contentType = "text/plain").first)
            assertEquals(413, sendHttp(port, "\"${"a".repeat(70_000)}\"").first)

            val init = sendHttp(
                port,
                rpc("initialize", buildJsonObject { put("protocolVersion", "2025-06-18") }).toString(),
            )
            assertEquals(200, init.first)
            val initJson = Json.parseToJsonElement(init.second).jsonObject
            assertEquals("2025-06-18", initJson["result"]!!.jsonObject["protocolVersion"]!!.jsonPrimitive.content)
            assertEquals("cobo", initJson["result"]!!.jsonObject["serverInfo"]!!.jsonObject["name"]!!.jsonPrimitive.content)

            val notif = sendHttp(
                port,
                """{"jsonrpc":"2.0","method":"notifications/initialized"}""",
            )
            assertEquals(202, notif.first)

            val tools = sendHttp(port, rpc("tools/list").toString())
            assertEquals(200, tools.first)
            val toolsArr = Json.parseToJsonElement(tools.second).jsonObject["result"]!!.jsonObject["tools"]!!.jsonArray
            assertEquals(CoboMcpProtocol.TOOLS.size, toolsArr.size)
            assertTrue(toolsArr.size >= 30)

            val readRes = sendHttp(port, call("get_status", buildJsonObject { put("id", "5377809364814408") }).toString())
            assertEquals(200, readRes.first)
            assertTrue(readRes.second.contains("ok:get_status"))

            val writeRes = sendHttp(
                port,
                call("like_status", buildJsonObject { put("id", "5377809364814408"); put("liked", true) }).toString(),
            )
            assertEquals(200, writeRes.first)
            assertTrue(writeRes.second.contains("ok:like_status"))

            protocol.token = "b".repeat(43)
            assertEquals(401, sendHttp(port, rpc("ping").toString()).first)
            assertEquals(200, sendHttp(port, rpc("ping").toString(), auth = protocol.token).first)
        } finally {
            server.stop()
        }
    }

    @Test
    fun writeGateBlocksWriteToolsWhenReadOnlyAndAllowsWhenEnabled() = runBlocking {
        val calls = mutableListOf<String>()
        val protocol = CoboMcpProtocol(
            handler = McpToolHandler { name, _ ->
                calls.add(name)
                McpToolResult("ran:$name", failed = false)
            },
            token = key,
            allowWrite = false,
            intervalMillis = 0L,
        )

        // 只读工具正常放行
        val readOut = protocol.dispatch(call("get_session_status"))!!
        assertFalse(readOut["result"]!!.jsonObject["isError"]!!.jsonPrimitive.boolean)
        assertEquals(listOf("get_session_status"), calls)

        // 写入工具在只读模式下被拦截
        val blockedOut = protocol.dispatch(call("like_status", buildJsonObject { put("id", "123") }))!!
        assertTrue(blockedOut["result"]!!.jsonObject["isError"]!!.jsonPrimitive.boolean)
        assertTrue(blockedOut.toString().contains("只读模式"))
        assertEquals(listOf("get_session_status"), calls)

        // 热开启写入权限后立刻放行
        protocol.allowWrite = true
        val allowedOut = protocol.dispatch(call("like_status", buildJsonObject { put("id", "123"); put("liked", true) }))!!
        assertFalse(allowedOut["result"]!!.jsonObject["isError"]!!.jsonPrimitive.boolean)
        assertEquals(listOf("get_session_status", "like_status"), calls)
    }

    @Test
    fun rejectsInvalidInputsConcurrentCallsAndBursts() = runBlocking {
        var count = 0
        var fakeClock = 10_000_000_000L
        val pending = CompletableDeferred<McpToolResult>()
        val protocol = CoboMcpProtocol(
            handler = McpToolHandler { _, _ ->
                count++
                pending.await()
            },
            token = key,
            allowWrite = true,
            intervalMillis = 500L,
            clockNanos = { fakeClock },
        )

        val invalidInputs = listOf(
            call("unknown_tool"),
            call("get_status", buildJsonObject { put("id", "1&x=2") }),
            call("search", buildJsonObject { put("query", "   ") }),
            call("search", buildJsonObject { put("query", "weibo"); put("page", 51) }),
            call("get_user", buildJsonObject { put("uid", "1"); put("extra", "nope") }),
            call("publish_status", buildJsonObject { put("text", "hi"); put("visible", 99) }),
            call("navigate_app", buildJsonObject { put("target", "invalid_target") }),
        )
        for (input in invalidInputs) {
            val res = protocol.dispatch(input)!!
            assertEquals(-32602, res["error"]!!.jsonObject["code"]!!.jsonPrimitive.int)
        }
        assertEquals(0, count)

        val valid = call("get_hot_search", buildJsonObject { put("board", "realtime") })
        val first = async(start = CoroutineStart.UNDISPATCHED) { protocol.dispatch(valid) }
        val second = protocol.dispatch(valid)!!
        assertTrue(second["result"]!!.jsonObject["isError"]!!.jsonPrimitive.boolean)

        pending.complete(McpToolResult("ok", failed = false))
        val firstRes = first.await()!!
        assertFalse(firstRes["result"]!!.jsonObject["isError"]!!.jsonPrimitive.boolean)

        // 间隔不足 500ms 被节流
        val third = protocol.dispatch(valid)!!
        assertTrue(third["result"]!!.jsonObject["isError"]!!.jsonPrimitive.boolean)
        assertEquals(1, count)

        // 超过 500ms 后放行
        fakeClock += 600_000_000L
        val fourth = protocol.dispatch(valid)!!
        assertFalse(fourth["result"]!!.jsonObject["isError"]!!.jsonPrimitive.boolean)
        assertEquals(2, count)
    }

    @Test
    fun validatesPrivateAddressesTokenConfigFormattingAndPortConflict() {
        assertTrue(isPrivateIpv4("10.0.0.1"))
        assertTrue(isPrivateIpv4("192.168.1.10"))
        assertTrue(isPrivateIpv4("172.16.0.1"))
        assertTrue(isPrivateIpv4("172.31.255.254"))
        assertFalse(isPrivateIpv4("172.15.0.1"))
        assertFalse(isPrivateIpv4("172.32.0.1"))
        assertFalse(isPrivateIpv4("8.8.8.8"))

        val token = generateMcpSecureToken()
        assertTrue(token.length >= 43)
        assertFalse(token.contains("="))

        val configJson = buildCoboMcpClientConfigJson("http://127.0.0.1:18766/mcp", token)
        val parsed = Json.parseToJsonElement(configJson).jsonObject["mcpServers"]!!.jsonObject["cobo"]!!.jsonObject
        assertEquals("http", parsed["type"]!!.jsonPrimitive.content)
        assertEquals("http://127.0.0.1:18766/mcp", parsed["url"]!!.jsonPrimitive.content)
        assertEquals("Bearer $token", parsed["headers"]!!.jsonObject["Authorization"]!!.jsonPrimitive.content)

        val occupied = ServerSocket(0, 50, Inet4Address.getByAddress(byteArrayOf(127, 0, 0, 1)))
        val conflictPort = occupied.localPort
        val protocol = CoboMcpProtocol(
            handler = McpToolHandler { _, _ -> McpToolResult("ok", false) },
            token = key,
        )
        val server = PlatformMcpHttpServer(protocol, Dispatchers.IO)
        var failed = false
        try {
            server.start(conflictPort)
        } catch (_: Exception) {
            failed = true
        } finally {
            server.stop()
            occupied.close()
        }
        assertTrue(failed)
        assertNull(server.port)
    }

    @Test
    fun formatsStatusAndCommentCleanlyWithoutHtmlTags() {
        val status = Status(
            id = "5001",
            mid = "5001",
            textHtml = "测试<b>正文</b><br/>第二行 &amp; 换行",
            createdAt = "刚刚",
            source = "Cobo",
            user = User(id = "100", name = "测试用户", avatar = ""),
            reposts = 3,
            comments = 5,
            attitudes = 9,
            liked = true,
        )
        val summary = WeiboMcpExecutor.formatStatusSummary(status)
        assertTrue(summary.contains("微博 5001"))
        assertTrue(summary.contains("测试用户 (UID 100)"))
        assertTrue(summary.contains("[已赞]"))
        assertTrue(summary.contains("测试正文\n第二行 & 换行"))
        assertFalse(summary.contains("<b>"))

        val comment = Comment(
            id = "9001",
            textHtml = "回复<a href=\"#\">@某人</a>: 收到",
            user = User(id = "200", name = "评论人", avatar = ""),
            createdAt = "1分钟前",
            likes = 4,
            liked = false,
        )
        val formattedComment = WeiboMcpExecutor.formatComment(comment)
        assertTrue(formattedComment.contains("cid=9001"))
        assertTrue(formattedComment.contains("回复@某人: 收到"))
        assertFalse(formattedComment.contains("<a "))
    }
}
