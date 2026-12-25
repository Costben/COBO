package com.cobo.app.data

import com.cobo.app.json.JSONObject
import com.cobo.app.platform.PlatformFile
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * 覆盖微博 16.12.2（`from=10GC295010` / `s` v3）客户端协议升级与旧版 `10B6395010` 向后兼容：
 * - 真机 `libslib.so` `newCalculateS(info, 3)` 与 `libwbutil.so` v1 黄金向量；
 * - 协议识别、公共参数与刷新渠道排序；
 * - `Store` 旧会话平滑回退 + 新会话 `clientFrom` 持久化 + 双版本 `aid` 隔离；
 * - `searchall` v3 POST 参数拆包、熔断/空降级识别与 `items[]` 卡片/用户/话题/游标解析。
 */
class ClientProtocolV16Test {

    private lateinit var tempDir: File
    private lateinit var store: Store

    @Before
    fun setUp() {
        tempDir = Files.createTempDirectory("cobo-protocol-v16").toFile()
        store = Store(baseDir = PlatformFile(tempDir.path))
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    @Test
    fun v3AndLegacyV1SignaturesMatchDeviceGoldenVectors() {
        val v3Vectors = listOf(
            "" to "cb4a67a7",
            "123456" to "d29bc88c",
            "1234567890" to "daa0b69a",
            "2015876998797" to "1d2ec636",
        )
        for ((input, expected) in v3Vectors) {
            assertEquals("WeiboSign.s v3 for '$input'", expected, WeiboSign.s(input, WeiboClientProtocol.FROM_V16))
            assertEquals("WeiboNativePure.s v3 for '$input'", expected, WeiboNativePure.s(input, WeiboClientProtocol.FROM_V16))
            assertEquals("WeiboNative.s v3 for '$input'", expected, WeiboNative.s(input, WeiboClientProtocol.FROM_V16))
        }

        val v1Vectors = listOf(
            "" to "2bfa3d98",
            "123456" to "30abff71",
            "1234567890" to "ca903adb",
            "2015876998797" to "3da02d8b",
        )
        for ((input, expected) in v1Vectors) {
            assertEquals("WeiboNativePure.s v1 for '$input'", expected, WeiboNativePure.s(input, WeiboClientProtocol.FROM_LEGACY_V11))
            assertEquals("WeiboNative.s v1 for '$input'", expected, WeiboNative.s(input, WeiboClientProtocol.FROM_LEGACY_V11))
        }
    }

    @Test
    fun protocolResolutionPreservesLegacySessionsAndSupportsHarmonyV16() {
        assertEquals(WeiboClientProtocol.V16, WeiboClientProtocol.forFrom(""))
        assertEquals(WeiboClientProtocol.V16, WeiboClientProtocol.forFrom("10GC295010"))
        assertEquals(WeiboClientProtocol.LEGACY_V11, WeiboClientProtocol.forFrom("10B6395010"))

        val harmony = WeiboClientProtocol.forFrom("10GC295060")
        assertEquals("10GC295060", harmony.from)
        assertEquals(3, harmony.signVersion)
        assertEquals("93", harmony.vP)
        assertEquals("8323", harmony.wbVersion)

        // 历史未落盘 clientFrom 的客户端会话必须回退到旧版 10B6395010，避免升级强退。
        assertEquals(WeiboClientProtocol.LEGACY_V11, WeiboClientProtocol.resolveSessionProtocol(""))
        assertEquals(WeiboClientProtocol.V16, WeiboClientProtocol.resolveSessionProtocol("10GC295010"))

        val legacySession = Session(cookie = "SUB=x", uid = "1", savedAt = 0L, gsid = "_2A", loginType = 4, clientFrom = "")
        val v16Session = Session(cookie = "SUB=x", uid = "1", savedAt = 0L, gsid = "_2A", loginType = 4, clientFrom = "10GC295010")
        assertEquals(WeiboClientProtocol.LEGACY_V11, legacySession.effectiveClientProtocol)
        assertEquals(WeiboClientProtocol.V16, v16Session.effectiveClientProtocol)
    }

    @Test
    fun putCommonParamsAndRefreshChannelsMatchProtocolVersion() {
        val v16Query = LinkedHashMap<String, String?>()
        ClientLogin.putCommonParams(v16Query, WeiboClientProtocol.V16)
        assertEquals("10GC295010", v16Query["from"])
        assertEquals("93", v16Query["v_p"])
        assertEquals("8323", v16Query["wb_version"])
        assertEquals("3333_1001", v16Query["wm"])
        assertTrue(v16Query["ua"].orEmpty().contains("__weibo__16.12.2__android__android15"))

        val legacyQuery = LinkedHashMap<String, String?>()
        ClientLogin.putCommonParams(legacyQuery, WeiboClientProtocol.LEGACY_V11)
        assertEquals("10B6395010", legacyQuery["from"])
        assertEquals("89", legacyQuery["v_p"])
        assertEquals("5005", legacyQuery["wb_version"])
        assertEquals("2468_1001", legacyQuery["wm"])
        assertTrue(legacyQuery["ua"].orEmpty().contains("__weibo__11.6.3__android__android13"))

        assertEquals(
            listOf("10GC295010", "10B6395010", "1885396090"),
            ClientLogin.buildRefreshChannels("10GC295010"),
        )
        assertEquals(
            listOf("10B6395010", "10GC295010", "1885396090"),
            ClientLogin.buildRefreshChannels("10B6395010"),
        )
        assertEquals(
            listOf("10B6395010", "10GC295010", "1885396090"),
            ClientLogin.buildRefreshChannels(""),
        )
    }

    @Test
    fun storeRoundTripsClientFromAndIsolatesV16AndLegacyAid() {
        // 1. 模拟升级前未写 clientFrom 的旧 session.json
        File(tempDir, "session.json").writeText(
            """
            {
              "source": "client",
              "cookie": "SUB=old_sub; SUBP=old_subp",
              "uid": "10001",
              "gsid": "_2A_legacy",
              "gsidAt": 1700000000000,
              "loginType": 4
            }
            """.trimIndent(),
        )
        val loadedLegacy = store.session()!!
        assertEquals("", loadedLegacy.clientFrom)
        assertEquals(WeiboClientProtocol.LEGACY_V11, loadedLegacy.effectiveClientProtocol)

        // 2. 新版 16.12.2 登录保存并读回 clientFrom
        store.saveClientSession(
            uid = "10002",
            gsid = "_2A_v16",
            cookie = "SUB=v16_sub; SUBP=v16_subp",
            accessToken = "tok",
            expires = 3600L,
            clientFrom = WeiboClientProtocol.FROM_V16,
        )
        val loadedV16 = store.session()!!
        assertEquals(WeiboClientProtocol.FROM_V16, loadedV16.clientFrom)
        assertEquals(WeiboClientProtocol.V16, loadedV16.effectiveClientProtocol)

        // 3. 账号切换表同步保存 clientFrom
        store.saveAccount(
            Account(
                uid = "10002",
                name = "V16User",
                avatar = "",
                cookie = "SUB=v16_sub",
                gsid = "_2A_v16",
                gsidAt = 1700000000001L,
                clientFrom = WeiboClientProtocol.FROM_V16,
            ),
        )
        assertEquals(WeiboClientProtocol.FROM_V16, store.accounts().single().clientFrom)

        // 4. 新旧两版 aid 独立存放、互不覆盖
        store.saveClientAid("aid-legacy-11", WeiboClientProtocol.FROM_LEGACY_V11)
        store.saveClientAid("aid-new-16", WeiboClientProtocol.FROM_V16)
        assertEquals("aid-legacy-11", store.clientAid(WeiboClientProtocol.FROM_LEGACY_V11))
        assertEquals("aid-new-16", store.clientAid(WeiboClientProtocol.FROM_V16))

        // 重新实例化 Store 验证持久化读取隔离
        val reloaded = Store(baseDir = PlatformFile(tempDir.path))
        assertEquals("aid-legacy-11", reloaded.clientAid(WeiboClientProtocol.FROM_LEGACY_V11))
        assertEquals("aid-new-16", reloaded.clientAid(WeiboClientProtocol.FROM_V16))
    }

    @Test
    fun splitSearchAllV16ParamsMovesBodyKeysAndDetectsFusedOrGatewayCache() {
        val (query, body) = ContainerApi.splitSearchAllV16Params(
            mapOf(
                "containerid" to "100103type=1&q=小米",
                "page" to "2",
                "count" to "20",
                "extparam" to "title=综合",
                "flowId" to "abc",
                "fid" to "100103type=1&q=小米",
            ),
        )
        assertEquals(mapOf("page" to "2", "count" to "20"), query)
        assertEquals(
            mapOf(
                "containerid" to "100103type=1&q=小米",
                "extparam" to "title=综合",
                "flowId" to "abc",
                "fid" to "100103type=1&q=小米",
            ),
            body,
        )

        val fused = JSONObject("""{"action":"mi/mi_fuse.json","msg":"inner error!","items":[]}""")
        val gatewayCache = JSONObject(
            """{"pageData":{"containerid":"100103type=1&q=gateway_cache"},"items":[]}""",
        )
        val normal = JSONObject(
            """{"pageData":{"containerid":"100103type=1&q=小米"},"items":[{"category":"feed","data":{"id":"5001","text":"ok"}}]}""",
        )

        assertTrue(ContainerApi.isSearchAllFusedOrGatewayCache(fused))
        assertTrue(ContainerApi.isSearchAllFusedOrGatewayCache(gatewayCache))
        assertTrue(ContainerApi.isSearchAllFusedOrGatewayCache(JSONObject("{}")))
        assertFalse(ContainerApi.isSearchAllFusedOrGatewayCache(normal))
        assertTrue(ContainerApi.hasSearchResults(normal))
        assertFalse(ContainerApi.hasSearchResults(JSONObject("""{"cards":[]}""")))
        assertTrue(
            com.cobo.app.ui.isWeiboWboxLink(
                "sinaweibo://mppopupwindow?wbx_hide_close_btn=true&scheme=sinaweibo%3A%2F%2Fwbox%3Fid%3Dc5morp96",
            ),
        )
        assertEquals(
            "sinaweibo://wbox?id=twxpgvrllf&page=pages/rank/rank",
            com.cobo.app.ui.toOfficialWeiboWboxScheme(
                "https://m.weibo.cn/c/wbox?id=twxpgvrllf&page=pages/rank/rank",
            ),
        )
        assertEquals(
            "sinaweibo://wbox?id=c5morp96",
            com.cobo.app.ui.toOfficialWeiboWboxScheme(
                "sinaweibo://mppopupwindow?wbx_hide_close_btn=true&scheme=sinaweibo%3A%2F%2Fwbox%3Fid%3Dc5morp96",
            ),
        )
        assertEquals(
            "sinaweibo://wbox?id=d7m0w4ekto&theme_id=1",
            com.cobo.app.ui.toOfficialWeiboWboxScheme("sinaweibo://wbox?id=d7m0w4ekto&theme_id=1"),
        )
        assertNull(com.cobo.app.ui.toOfficialWeiboWboxScheme("https://m.weibo.cn/status/123456"))
    }

    @Test
    fun parsesSearchV3ItemsForStatusesUsersTopicsAndFallbackCursor() {
        val searchV3 = JSONObject(
            """
            {
              "loadedInfo": {
                "q": "小米",
                "pageData": {
                  "since_id": "v3_cursor_2"
                }
              },
              "items": [
                {
                  "category": "card",
                  "data": {
                    "card_type": 10,
                    "user": {
                      "id": 1771925961,
                      "screen_name": "小米手机",
                      "verified": true,
                      "verified_type": 2,
                      "followers_count": 20000000
                    }
                  }
                },
                {
                  "category": "feed",
                  "data": {
                    "idstr": "5123456789012345",
                    "mid": "5123456789012345",
                    "text": "16.12.2 搜索 v3 微博正文",
                    "created_at": "Fri Dec 25 09:00:00 +0800 2026",
                    "user": {
                      "id": 1771925961,
                      "screen_name": "小米手机"
                    }
                  }
                },
                {
                  "category": "group",
                  "items": [
                    {
                      "category": "feed",
                      "data": {
                        "idstr": "5123456789012346",
                        "mid": "5123456789012346",
                        "text": "分组内嵌套微博",
                        "created_at": "Fri Dec 25 08:50:00 +0800 2026",
                        "user": {
                          "id": 1771925961,
                          "screen_name": "小米手机"
                        }
                      }
                    },
                    {
                      "category": "card",
                      "data": {
                        "card_type": 8,
                        "title_sub": "#小米新品#",
                        "desc1": "讨论 10万",
                        "scheme": "sinaweibo://searchall?containerid=100103type%3D38%26q%3D%E5%B0%8F%E7%B1%B3%E6%96%B0%E5%93%81"
                      }
                    }
                  ]
                }
              ]
            }
            """.trimIndent(),
        )

        val feedPage = parseContainerCards(searchV3)
        assertEquals(listOf("5123456789012345", "5123456789012346"), feedPage.items.map { it.id })
        assertEquals(listOf("1771925961"), feedPage.recommendedUsers.map { it.id })
        assertEquals(listOf("1771925961"), feedPage.featuredUsers.map { it.user.id })
        assertEquals("v3_cursor_2", feedPage.sinceId)

        val users = parseUserCards(searchV3)
        assertEquals(listOf("1771925961"), users.map { it.id })
        val wrappedUsers = parseUserCards(JSONObject().put("ok", 1).put("data", searchV3))
        assertEquals(listOf("1771925961"), wrappedUsers.map { it.id })

        val topics = parseTopicCards(searchV3)
        assertEquals(1, topics.size)
        assertEquals("小米新品", topics.single().title)
        val wrappedTopics = parseTopicCards(JSONObject().put("ok", 1).put("data", searchV3))
        assertEquals("小米新品", wrappedTopics.single().title)

        // 当 since_id 缺失但 loadedInfo.pageData 有 next_cursor 时，fallback cursor 应能提取
        val fallbackJson = JSONObject(
            """
            {
              "loadedInfo": {
                "pageData": {
                  "next_cursor": "v3_next_99"
                }
              },
              "items": []
            }
            """.trimIndent(),
        )
        assertEquals("v3_next_99", extractContainerPageFallbackCursor(fallbackJson, currentPage = 1, hasItems = true))
        assertEquals(
            "pg:3",
            extractContainerPageFallbackCursor(
                JSONObject("""{"pageData":{"page":3},"items":[]}"""),
                currentPage = 2,
                hasItems = true,
            ),
        )
        assertNull(extractContainerPageFallbackCursor(JSONObject("""{"items":[]}"""), currentPage = 1, hasItems = true))
        assertNull(extractContainerPageFallbackCursor(fallbackJson, currentPage = 1, hasItems = false))
    }
}
