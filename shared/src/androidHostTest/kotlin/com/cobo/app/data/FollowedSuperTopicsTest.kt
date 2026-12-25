package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.PlatformContext
import com.cobo.app.platform.PlatformFile
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowedSuperTopicsTest {
    private val first = "100808" + "1".repeat(32)
    private val second = "100808" + "2".repeat(32)

    private fun card(
        id: String,
        name: Any? = "测试超话",
        icon: Any? = "//example.test/avatar.jpg",
    ): JSONObject = JSONObject()
        .put("oid", "1022:$id")
        .put("topic_name", name ?: JSONObject.NULL)
        .put("icon", icon ?: JSONObject.NULL)

    private fun pageJson(maxPage: Any, vararg cards: JSONObject): JSONObject =
        JSONObject().put("ok", 1).put(
            "data",
            JSONObject().put("max_page", maxPage).put("list", JSONArray(cards.toList())),
        )

    @Test
    fun parsesPageDeduplicatesAndNormalizesAvatarUrls() {
        val httpSinaCard = card(second, "测试乙", "http://tvax1.sinaimg.cn/crop.0.0.100.100/avatar.jpg")
        val root = pageJson(
            2,
            card(first, "测试甲", "//wx1.sinaimg.cn/thumb.jpg"),
            card(first, "重复项", "//wx1.sinaimg.cn/dup.jpg"),
            httpSinaCard,
        )

        val page = parseFollowedSuperTopicPage(root, page = 1)
        assertEquals(listOf(first, second), page.items.map { it.id })
        assertEquals(listOf("测试甲", "测试乙"), page.items.map { it.name })
        assertEquals(
            listOf(
                "https://wx1.sinaimg.cn/thumb.jpg",
                "https://tvax1.sinaimg.cn/crop.0.0.100.100/avatar.jpg",
            ),
            page.items.map { it.avatarUrl },
        )
        assertTrue(page.hasMore)
        assertEquals(2, page.maxPage)
    }

    @Test
    fun skipsIsolatedMalformedCardButRejectsAllInvalidPage() {
        val mixed = pageJson(
            1,
            card("not-a-supertopic", "坏卡片"),
            card(first, JSONObject.NULL),
            card(second, "正常超话"),
        )
        val parsed = parseFollowedSuperTopicPage(mixed, page = 1)
        assertEquals(listOf(second), parsed.items.map { it.id })
        assertEquals(listOf("正常超话"), parsed.items.map { it.name })
        assertFalse(parsed.hasMore)

        val allInvalid = pageJson(1, card("123", "错误 ID"), card(first, JSONObject.NULL))
        val err = runCatching { parseFollowedSuperTopicPage(allInvalid, page = 1) }.exceptionOrNull()
        assertEquals(ApiException::class.java, err?.javaClass)
    }

    @Test
    fun handlesConfirmedEmptyPagesAndUidValidation() {
        val emptyZero = parseFollowedSuperTopicPage(pageJson(0), page = 1)
        assertTrue(emptyZero.items.isEmpty())
        assertFalse(emptyZero.hasMore)

        val emptyOne = parseFollowedSuperTopicPage(pageJson(1), page = 1)
        assertTrue(emptyOne.items.isEmpty())
        assertFalse(emptyOne.hasMore)

        val shrunkLast = parseFollowedSuperTopicPage(pageJson(1), page = 2)
        assertTrue(shrunkLast.items.isEmpty())
        assertFalse(shrunkLast.hasMore)

        assertEquals(
            "https://weibo.com/u/page/follow/12345/231093_-_chaohua",
            followedSuperTopicsWebUrl("12345"),
        )
        assertNull(followedSuperTopicsWebUrl("../456"))
        assertNull(followedSuperTopicsWebUrl(""))
    }

    @Test
    fun capsHasMoreAtPageLimitInsteadOfFailing() {
        val page50 = parseFollowedSuperTopicPage(
            pageJson(FOLLOWED_SUPERTOPICS_PAGE_LIMIT + 5, card(first, "第50页")),
            page = FOLLOWED_SUPERTOPICS_PAGE_LIMIT,
        )
        assertEquals(1, page50.items.size)
        assertFalse(page50.hasMore)
    }

    @Test
    fun authRejectionAndIncompletePagesThrowApiException() {
        val authErr = runCatching {
            parseFollowedSuperTopicPage(JSONObject().put("ok", -100), page = 1)
        }.exceptionOrNull() as? ApiException
        assertEquals("-100", authErr?.errno)

        val badPayloads = listOf(
            JSONObject().put("error", "Forbidden") to 1,
            JSONObject().put("ok", 1) to 1,
            pageJson(0, card(first, "矛盾页数")) to 1,
            pageJson(2) to 1,
            pageJson(2) to 2,
        )
        for ((payload, page) in badPayloads) {
            val failure = runCatching { parseFollowedSuperTopicPage(payload, page) }.exceptionOrNull()
            assertEquals(ApiException::class.java, failure?.javaClass)
        }
    }

    @Test
    fun parsesSuperTopicFollowStateFromExtendPayload() {
        assertTrue(parseSuperTopicFollowState(JSONObject().put("is_followed", true)))
        assertFalse(parseSuperTopicFollowState(JSONObject().put("is_followed", false)))
        assertTrue(parseSuperTopicFollowState(JSONObject().put("is_followed", 1)))
        assertTrue(parseSuperTopicFollowState(JSONObject().put("follow_btn_text", "已关注")))
        assertFalse(parseSuperTopicFollowState(JSONObject().put("follow_btn_text", "关注")))

        val authErr = runCatching {
            parseSuperTopicFollowState(JSONObject().put("code", 100003).put("msg", "请先登录"))
        }.exceptionOrNull() as? ApiException
        assertEquals("-100", authErr?.errno)

        val unknownErr = runCatching { parseSuperTopicFollowState(JSONObject()) }.exceptionOrNull()
        assertEquals(ApiException::class.java, unknownErr?.javaClass)
    }

    @Test
    fun parsesSuperTopicFollowAndUnfollowMutations() {
        assertTrue(
            parseSuperTopicFollowMutation(
                JSONObject().put("code", 100000).put("follow_btn_text", "已关注"),
                targetFollow = true,
            ),
        )
        assertFalse(
            parseSuperTopicFollowMutation(
                JSONObject().put("code", 10000).put("follow_btn_text", "关注"),
                targetFollow = false,
            ),
        )

        val redirectErr = runCatching {
            parseSuperTopicFollowMutation(
                JSONObject().put("code", 100000).put("scheme", "https://passport.weibo.com/verify"),
                targetFollow = true,
            )
        }.exceptionOrNull()
        assertEquals(ApiException::class.java, redirectErr?.javaClass)

        val rejectedFollow = runCatching {
            parseSuperTopicFollowMutation(
                JSONObject().put("code", 100000).put("follow_btn_text", "关注").put("msg", "操作过于频繁"),
                targetFollow = true,
            )
        }.exceptionOrNull()
        assertEquals("操作过于频繁", rejectedFollow?.message)

        val authErr = runCatching {
            parseSuperTopicFollowMutation(
                JSONObject().put("code", 100003).put("msg", "请先登录"),
                targetFollow = false,
            )
        }.exceptionOrNull() as? ApiException
        assertEquals("-100", authErr?.errno)
    }

    @Test
    fun parsesIronFanLevelAndCheckInStateFromTopicContentAndCardList() {
        val richCard = card(first, "测试甲")
            .put("level", 11)
            .put("fans_level_name", "铁粉 Lv.11")
            .put("is_iron_fan", true)
            .put("is_sign", 1)
        val normalCard = card(second, "测试乙")
            .put("content1", "Lv.5")
            .put("is_sign", 0)
        val parsed = parseFollowedSuperTopicPage(pageJson(1, richCard, normalCard), page = 1)
        assertEquals(2, parsed.items.size)
        assertTrue(parsed.items[0].isIronFan)
        assertEquals(11, parsed.items[0].level)
        assertTrue(parsed.items[0].checkedInToday)
        assertEquals("铁粉 Lv.11", parsed.items[0].levelText)
        assertFalse(parsed.items[1].isIronFan)
        assertEquals(5, parsed.items[1].level)
        assertFalse(parsed.items[1].checkedInToday)

        val cardListRoot = JSONObject().put(
            "cards",
            JSONArray().put(
                JSONObject().put("card_type", 11).put(
                    "card_group",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("card_type", 8)
                                .put("title_sub", "已关注超话")
                                .put("desc1", "超话等级 Lv.9")
                                .put("scheme", "sinaweibo://pageinfo?containerid=$first")
                                .put("buttons", JSONArray().put(JSONObject().put("type", "default").put("name", "签到"))),
                        )
                        .put(
                            JSONObject()
                                .put("card_type", 8)
                                .put("title_sub", "推荐未关注")
                                .put("desc1", "粉丝 10万")
                                .put("scheme", "sinaweibo://pageinfo?containerid=$second")
                                .put("buttons", JSONArray().put(JSONObject().put("type", "follow").put("name", "关注"))),
                        ),
                ),
            ),
        )
        val cardItems = parseFollowedSuperTopicCardList(cardListRoot)
        assertEquals(listOf(first), cardItems.map { it.id })
        assertEquals(9, cardItems[0].level)
        assertFalse(cardItems[0].checkedInToday)
    }

    @Test
    fun parsesDesktopAndClientSuperTopicCheckInResponses() {
        val desktopOk = parseDesktopSuperTopicCheckIn(
            JSONObject().put("code", "100000").put("data", JSONObject().put("alert_title", "经验+6")),
        )
        assertEquals(SuperTopicCheckInResult.Success("经验+6", alreadyCheckedIn = false), desktopOk)

        val desktopAlready = parseDesktopSuperTopicCheckIn(
            JSONObject().put("code", 382004).put("msg", "今天已签到(382004)"),
        )
        assertEquals(SuperTopicCheckInResult.Success("今天已签到(382004)", alreadyCheckedIn = true), desktopAlready)

        val desktopVerify = parseDesktopSuperTopicCheckIn(
            JSONObject().put("code", 388000).put("msg", "需要验证"),
        ) as SuperTopicCheckInResult.Failure
        assertTrue(desktopVerify.requiresVerify)

        val clientOk = parseClientSuperTopicCheckIn(JSONObject().put("result", 1).put("msg", "签到成功\n经验+8"))
        assertEquals(SuperTopicCheckInResult.Success("签到成功 经验+8", alreadyCheckedIn = false), clientOk)

        val clientAlready = parseClientSuperTopicCheckIn(JSONObject().put("errno", "382004").put("errmsg", "今天已签到"))
        assertEquals(SuperTopicCheckInResult.Success("今天已签到", alreadyCheckedIn = true), clientAlready)

        val clientAuth = parseClientSuperTopicCheckIn(JSONObject().put("errno", "-100").put("errmsg", "未登录"))
        assertTrue((clientAuth as SuperTopicCheckInResult.Failure).authExpired)

        val clientSuccessWithScheme = parseClientSuperTopicCheckIn(
            JSONObject()
                .put("result", 1)
                .put("msg", "签到成功")
                .put("scheme", "sinaweibo://cardlist?containerid=100808abc"),
        )
        assertEquals(SuperTopicCheckInResult.Success("签到成功", alreadyCheckedIn = false), clientSuccessWithScheme)

        val desktopSuccessWithScheme = parseDesktopSuperTopicCheckIn(
            JSONObject()
                .put("code", "100000")
                .put("msg", "经验+6")
                .put("data", JSONObject().put("scheme", "https://huati.weibo.com/super/index")),
        )
        assertEquals(SuperTopicCheckInResult.Success("经验+6", alreadyCheckedIn = false), desktopSuccessWithScheme)

        val clientVerifyScheme = parseClientSuperTopicCheckIn(
            JSONObject()
                .put("result", 0)
                .put("scheme", "https://passport.weibo.cn/captcha/verify"),
        ) as SuperTopicCheckInResult.Failure
        assertTrue(clientVerifyScheme.requiresVerify)
    }

    @Test
    fun prioritizesIronFanAndSkipsAlreadyCheckedInTargets() {
        val signedIron = FollowedSuperTopic(first, "已签铁粉", null, level = 12, isIronFan = true, checkedInToday = true)
        val lowNormal = FollowedSuperTopic(second, "普通低级", null, level = 3, isIronFan = false, checkedInToday = false)
        val third = "100808" + "3".repeat(32)
        val highIron = FollowedSuperTopic(third, "未签铁粉", null, level = 8, isIronFan = true, checkedInToday = false)

        val allTargets = prioritizeAndFilterCheckInTargets(
            items = listOf(signedIron, lowNormal, highIron),
            checkedInOverrides = emptyMap(),
            onlyIronFan = false,
        )
        assertEquals(listOf(third, second), allTargets.map { it.id })

        val ironOnly = prioritizeAndFilterCheckInTargets(
            items = listOf(signedIron, lowNormal, highIron),
            checkedInOverrides = emptyMap(),
            onlyIronFan = true,
        )
        assertEquals(listOf(third), ironOnly.map { it.id })
    }

    @Test
    fun detectsSignedStateFromPageInfoAndVariantWording() {
        val pageSigned = JSONObject().put(
            "pageInfo",
            JSONObject().put(
                "buttons",
                JSONArray().put(JSONObject().put("name", "已签到")),
            ),
        )
        assertTrue(extractCheckedInFromPageInfo(pageSigned))

        val pageUnsigned = JSONObject().put(
            "pageInfo",
            JSONObject().put(
                "buttons",
                JSONArray().put(JSONObject().put("name", "签到")),
            ),
        )
        assertFalse(extractCheckedInFromPageInfo(pageUnsigned))

        val clientVariant = parseClientSuperTopicCheckIn(
            JSONObject().put("result", 1).put("msg", "今日已签"),
        )
        assertEquals(SuperTopicCheckInResult.Success("今日已签", alreadyCheckedIn = true), clientVariant)
    }

    @Test
    fun persistsDailyCheckInsPerAccountAndExpiresAcrossDates() {
        val dir = Files.createTempDirectory("cobo-checkin-store").toFile()
        try {
            val baseDir = PlatformFile(dir.absolutePath)
            val store1 = Store(PlatformContext(), baseDir)
            store1.saveSuperTopicCheckIns("1001", "2026-12-08", mapOf(first to "经验+6"))
            store1.saveSuperTopicCheckIns("1002", "2026-12-08", mapOf(second to "今天已签到"))

            val reopened = Store(PlatformContext(), baseDir)
            assertEquals(mapOf(first to "经验+6"), reopened.superTopicCheckIns("1001", "2026-12-08"))
            assertEquals(mapOf(second to "今天已签到"), reopened.superTopicCheckIns("1002", "2026-12-08"))
            assertEquals(emptyMap<String, String>(), reopened.superTopicCheckIns("1001", "2026-12-09"))

            reopened.clearSuperTopicCheckIns("1001")
            assertEquals(emptyMap<String, String>(), reopened.superTopicCheckIns("1001", "2026-12-08"))
            assertEquals(mapOf(second to "今天已签到"), reopened.superTopicCheckIns("1002", "2026-12-08"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun parsesPermissionError382006AndPicksInformativeFailure() {
        val perm = parseDesktopSuperTopicCheckIn(
            JSONObject().put("code", 382006).put("msg", "权限错误（382006）"),
        ) as SuperTopicCheckInResult.Failure
        assertFalse(perm.authExpired)
        assertFalse(perm.requiresVerify)
        assertTrue(isSuperTopicPermissionFailure(perm))

        val proxySuccess = parseDesktopSuperTopicCheckIn(
            JSONObject()
                .put("code", "100000")
                .put("data", JSONObject().put("toast_msg", "签到成功 经验+8")),
        )
        assertEquals(SuperTopicCheckInResult.Success("签到成功 经验+8", alreadyCheckedIn = false), proxySuccess)

        val picked = pickSuperTopicFailure(
            clientOutcome = SuperTopicCheckInResult.Failure("需要安全验证", requiresVerify = true),
            desktopProxyOutcome = SuperTopicCheckInResult.Failure("权限错误（382006）"),
            desktopLegacyOutcome = SuperTopicCheckInResult.Failure("权限错误（382006）"),
        )
        assertTrue(picked.requiresVerify)
        assertEquals("需要安全验证", picked.message)
    }

    @Test
    fun buildsOfficialDesktopCheckInFormAndParsesHttp400BodyAndExtendState() {
        val form = buildDesktopSuperTopicCheckInForm(first, userAgent = "TestUA")
        assertEquals("pc_checkin", form["scene_id"])
        assertEquals(first, form["page_id"])
        assertEquals("Asia/Shanghai", form["timezone"])
        assertEquals("zh-cn", form["lang"])
        assertEquals("MacIntel", form["plat"])
        assertEquals("TestUA", form["ua"])

        assertTrue(isExtendCheckedIn(JSONObject().put("is_checked", true)))
        assertTrue(isExtendCheckedIn(JSONObject().put("data", JSONObject().put("is_checked", 1))))
        assertFalse(isExtendCheckedIn(JSONObject().put("is_checked", false)))

        val titleOk = parseDesktopSuperTopicCheckIn(
            JSONObject().put("code", 100000).put("title", "签到成功").put("sub_title", "经验+6"),
        )
        assertEquals(SuperTopicCheckInResult.Success("签到成功 经验+6", alreadyCheckedIn = false), titleOk)

        val http400WithMsg = parseDesktopHttpCheckInResult(
            400,
            """{"code":100001,"msg":"缺少必要参数"}""",
        ) as SuperTopicCheckInResult.Failure
        assertFalse(http400WithMsg.authExpired)
        assertEquals("缺少必要参数（HTTP 400）", http400WithMsg.message)

        val http400AlreadySigned = parseDesktopHttpCheckInResult(
            400,
            """{"code":382004,"msg":"今日已签到"}""",
        )
        assertEquals(SuperTopicCheckInResult.Success("今日已签到", alreadyCheckedIn = true), http400AlreadySigned)

        val pickedOverBare400 = pickSuperTopicFailure(
            clientOutcome = SuperTopicCheckInResult.Failure("权限错误（382006）"),
            desktopProxyOutcome = SuperTopicCheckInResult.Failure("签到失败（HTTP 400）"),
            desktopLegacyOutcome = SuperTopicCheckInResult.Failure("签到失败（HTTP 400）"),
        )
        assertEquals("权限错误（382006）", pickedOverBare400.message)
    }

    @Test
    fun extractsVerifyUrlFromCheckInResponsesAndHttpHeaders() {
        val desktopErrUrl = parseDesktopSuperTopicCheckIn(
            JSONObject()
                .put("code", 388000)
                .put("msg", "需要完成安全验证")
                .put("errurl", "https://passport.weibo.cn/security/verify?from=checkin"),
        ) as SuperTopicCheckInResult.Failure
        assertTrue(desktopErrUrl.requiresVerify)
        assertEquals("https://passport.weibo.cn/security/verify?from=checkin", desktopErrUrl.verifyUrl)

        val desktopNestedScheme = parseDesktopSuperTopicCheckIn(
            JSONObject()
                .put("code", 20034)
                .put("msg", "请验证身份")
                .put(
                    "data",
                    JSONObject().put(
                        "scheme",
                        "sinaweibo://browser?url=https%3A%2F%2Fsecurity.weibo.com%2Fcaptcha%2Fcheck%3Fid%3D9",
                    ),
                ),
        ) as SuperTopicCheckInResult.Failure
        assertTrue(desktopNestedScheme.requiresVerify)
        assertEquals("https://security.weibo.com/captcha/check?id=9", desktopNestedScheme.verifyUrl)

        val clientVerify = parseClientSuperTopicCheckIn(
            JSONObject()
                .put("errno", "388000")
                .put("errmsg", "需要安全验证")
                .put("verify_url", "https://m.weibo.cn/captcha/index?t=2"),
        ) as SuperTopicCheckInResult.Failure
        assertTrue(clientVerify.requiresVerify)
        assertEquals("https://m.weibo.cn/captcha/index?t=2", clientVerify.verifyUrl)

        val http432VerifyJson = parseDesktopHttpCheckInResult(
            httpCode = 432,
            body = """{"errno":"20034","errmsg":"需安全验证","error_url":"https://passport.weibo.cn/security/check"}""",
        ) as SuperTopicCheckInResult.Failure
        assertTrue(http432VerifyJson.requiresVerify)
        assertFalse(http432VerifyJson.authExpired)
        assertEquals("https://passport.weibo.cn/security/check", http432VerifyJson.verifyUrl)

        val http302Location = parseDesktopHttpCheckInResult(
            httpCode = 302,
            body = "",
            location = "https://passport.weibo.cn/visitor/visitor?entry=verify",
        ) as SuperTopicCheckInResult.Failure
        assertTrue(http302Location.requiresVerify)
        assertEquals("https://passport.weibo.cn/visitor/visitor?entry=verify", http302Location.verifyUrl)

        val http432NoVerify = parseDesktopHttpCheckInResult(432, "forbidden") as SuperTopicCheckInResult.Failure
        assertTrue(http432NoVerify.authExpired)
        assertFalse(http432NoVerify.requiresVerify)
    }

    @Test
    fun preservesVerifyUrlAndResolvesFallbackPrecedence() {
        val picked = pickSuperTopicFailure(
            clientOutcome = SuperTopicCheckInResult.Failure("需要安全验证", requiresVerify = true, verifyUrl = null),
            desktopProxyOutcome = SuperTopicCheckInResult.Failure(
                "需要安全验证",
                requiresVerify = true,
                verifyUrl = "https://passport.weibo.cn/security/topic",
            ),
            desktopLegacyOutcome = null,
        )
        assertTrue(picked.requiresVerify)
        assertEquals("https://passport.weibo.cn/security/topic", picked.verifyUrl)

        val (topicFallback, topicHint) = superTopicCheckInVerifyFallback(superTopicId = first, uid = "12345")
        assertEquals("https://m.weibo.cn/p/index?containerid=$first", topicFallback)
        assertTrue(topicHint.contains("对应超话"))

        val (listFallback, listHint) = superTopicCheckInVerifyFallback(superTopicId = "invalid", uid = "12345")
        assertEquals("https://weibo.com/u/page/follow/12345/231093_-_chaohua", listFallback)
        assertTrue(listHint.contains("我关注的超话"))

        val (globalFallback, globalHint) = superTopicCheckInVerifyFallback(superTopicId = null, uid = null)
        assertEquals(FALLBACK_RISK_VERIFY_URL, globalFallback)
        assertEquals(DEFAULT_FALLBACK_RISK_VERIFY_HINT, globalHint)

        val nonHttpScheme = buildSuperTopicRiskVerifyException(
            SuperTopicCheckInResult.Failure(
                message = "需要安全验证",
                requiresVerify = true,
                verifyUrl = "sinaweibo://cardlist?containerid=$first",
            ),
        )
        assertNull(nonHttpScheme.verifyUrl)
        val fallbackTarget = resolveRiskVerifyTarget(nonHttpScheme, topicFallback, topicHint)
        assertTrue(fallbackTarget!!.isFallbackUrl)
        assertEquals(topicFallback, fallbackTarget.url)

        val explicitWrapped = buildSuperTopicRiskVerifyException(
            SuperTopicCheckInResult.Failure(
                message = "需要安全验证",
                requiresVerify = true,
                verifyUrl = "sinaweibo://browser?url=https%3A%2F%2Fpassport.weibo.cn%2Fsecurity%2Fok",
            ),
        )
        val explicitTarget = resolveRiskVerifyTarget(explicitWrapped, topicFallback, topicHint)
        assertFalse(explicitTarget!!.isFallbackUrl)
        assertEquals("https://passport.weibo.cn/security/ok", explicitTarget.url)
    }
}
