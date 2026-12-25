package com.cobo.app.data

import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RiskVerifyTest {

    @Test
    fun extractsExplicitVerifyUrlFieldsFromJson() {
        val topErrUrl = JSONObject()
            .put("errno", "20034")
            .put("errmsg", "需要验证身份")
            .put("errurl", "https://passport.weibo.cn/security/verify?from=repost")
        assertEquals(
            "https://passport.weibo.cn/security/verify?from=repost",
            extractVerifyUrlFromJson(topErrUrl),
        )

        val nestedVerifyUrl = JSONObject()
            .put("ok", 0)
            .put("msg", "安全验证")
            .put("data", JSONObject().put("verify_url", "https://m.weibo.cn/captcha/check?t=1"))
        assertEquals(
            "https://m.weibo.cn/captcha/check?t=1",
            extractVerifyUrlFromJson(nestedVerifyUrl),
        )
    }

    @Test
    fun unwrapsWeiboBrowserSchemeAndIgnoresUnrelatedUrls() {
        val schemeJson = JSONObject()
            .put("errno", "388000")
            .put("msg", "请完成验证")
            .put(
                "scheme",
                "sinaweibo://browser?url=https%3A%2F%2Fpassport.weibo.cn%2Fsignin%2Fverify%3Fcode%3D1",
            )
        assertEquals(
            "https://passport.weibo.cn/signin/verify?code=1",
            extractVerifyUrlFromJson(schemeJson),
        )

        val unrelated = JSONObject()
            .put("errno", "20101")
            .put("errmsg", "目标微博不存在")
            .put("url", "https://weibo.com/123456/profile")
        assertNull(extractVerifyUrlFromJson(unrelated))
    }

    @Test
    fun extractsVerifyUrlFromHttpErrorBodyAndLocation() {
        val bodyErr = ApiHttpException(
            code = 432,
            body = """{"errno":"20034","errmsg":"需完成安全验证","error_url":"https://passport.weibo.cn/security/check"}""",
        )
        assertEquals("https://passport.weibo.cn/security/check", extractRiskVerifyUrl(bodyErr))

        val locErr = ApiHttpException(
            code = 302,
            body = "",
            location = "https://passport.weibo.cn/visitor/visitor?entry=verify",
        )
        assertEquals("https://passport.weibo.cn/visitor/visitor?entry=verify", extractRiskVerifyUrl(locErr))
    }

    @Test
    fun distinguishesRiskVerificationFromPureRateLimits() {
        assertFalse(isRiskVerificationRequired(ApiException("操作频繁，请稍后再试", errno = "20016")))
        assertFalse(isRiskVerificationRequired(ApiException("赞得太快了", errno = "25921")))
        assertFalse(isRiskVerificationRequired(ApiException("操作频繁", errno = "100005")))
        assertFalse(isRiskVerificationRequired(ApiHttpException(429, "too many requests")))

        val verify20034 = ApiException(
            "你的账号暂时无法进行发博、发评、关注、点赞等操作，可在验证身份后恢复。",
            errno = "20034",
        )
        assertTrue(isRiskVerificationRequired(verify20034))
        val target = resolveRiskVerifyTarget(verify20034)
        assertNotNull(target)
        assertTrue(target!!.isFallbackUrl)
        assertEquals(FALLBACK_RISK_VERIFY_URL, target.url)

        val explicit = ApiException(
            "请求被限制",
            errno = "432",
            verifyUrl = "https://passport.weibo.cn/security/index",
        )
        assertTrue(isRiskVerificationRequired(explicit))
        assertFalse(shouldFallbackClientLikeToDesktop(explicit))
        assertFalse(shouldFallbackLikeToDesktop(explicit))
        assertFalse(shouldFallbackClientLikeToDesktop(verify20034))
        assertFalse(shouldFallbackLikeToDesktop(verify20034))
    }

    @Test
    fun containerCheckSuccessPreservesVerifyUrl() {
        val json = JSONObject()
            .put("errno", "20034")
            .put("errmsg", "请先验证身份")
            .put("error_url", "https://passport.weibo.cn/security/repost")
        val err = runCatching { ContainerApi.checkSuccess(json) }.exceptionOrNull() as? ApiException
        assertNotNull(err)
        assertEquals("20034", err!!.errno)
        assertEquals("https://passport.weibo.cn/security/repost", err.verifyUrl)
    }

    @Test
    fun diagnosticEnrichmentPreservesVerifyUrl() {
        val base = ApiException(
            "需要安全验证",
            errno = "20034",
            verifyUrl = "https://passport.weibo.cn/security/like",
        )
        val wrapped = attachEndpointDiagnostic(base, "客户端", "https://api.weibo.cn/2/like/set_like", "客户端登录")
        assertEquals("https://passport.weibo.cn/security/like", extractRiskVerifyUrl(wrapped))

        val trail = enrichFallbackFailure(base, listOf("客户端" to base), "客户端登录")
        assertEquals("https://passport.weibo.cn/security/like", extractRiskVerifyUrl(trail))
    }

    @Test
    fun resolvesCustomFallbackUrlOnlyWhenNoExplicitVerifyUrlExists() {
        val noUrl = ApiException("需要验证", errno = "388000")
        val fallbackTarget = resolveRiskVerifyTarget(
            error = noUrl,
            fallbackUrl = "https://m.weibo.cn/p/index?containerid=100808abc",
            fallbackHint = "（已打开对应超话页面）",
        )
        assertNotNull(fallbackTarget)
        assertTrue(fallbackTarget!!.isFallbackUrl)
        assertEquals("https://m.weibo.cn/p/index?containerid=100808abc", fallbackTarget.url)
        assertEquals("需要验证\n（已打开对应超话页面）", fallbackTarget.message)

        val explicit = ApiException(
            "需要验证",
            errno = "388000",
            verifyUrl = "https://passport.weibo.cn/security/explicit",
        )
        val explicitTarget = resolveRiskVerifyTarget(
            error = explicit,
            fallbackUrl = "https://m.weibo.cn/p/index?containerid=100808abc",
            fallbackHint = "（已打开对应超话页面）",
        )
        assertNotNull(explicitTarget)
        assertFalse(explicitTarget!!.isFallbackUrl)
        assertEquals("https://passport.weibo.cn/security/explicit", explicitTarget.url)
        assertEquals("需要验证", explicitTarget.message)
    }

    @Test
    fun localBackupRoundTripsPureBlackMode() {
        val bundle = LocalBackupBundle(
            version = LocalBackupSchemaVersion,
            exportedAt = 1L,
            appVersion = "1.4.2",
            settings = SettingsBackup(darkMode = 2, pureBlackMode = true),
        )
        val decoded = decodeLocalBackupJson(encodeLocalBackupJson(bundle))
        assertEquals(true, decoded.settings?.pureBlackMode)
    }
}
