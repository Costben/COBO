package com.cobo.app.data

import com.cobo.app.json.JSONObject
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LikeSupportTest {

    @Test
    fun statusFromReadsAttitudesStatusWhenLikedMissing() {
        val clientStatus = Status.from(
            JSONObject(
                """
                {
                  "id": "5364298395682028",
                  "text": "hello",
                  "attitudes_count": 12,
                  "attitudes_status": 1
                }
                """.trimIndent(),
            ),
        )!!
        assertTrue(clientStatus.liked)

        val unliked = Status.from(
            JSONObject(
                """
                {
                  "id": "5364298395682029",
                  "text": "hello",
                  "attitudes_count": 0,
                  "attitudes_status": 0
                }
                """.trimIndent(),
            ),
        )!!
        assertFalse(unliked.liked)
    }

    @Test
    fun commentFromReadsLikeStateAndNumericLiked() {
        val byLikeState = Comment.from(
            JSONObject(
                """
                {
                  "id": "1001",
                  "text": "nice",
                  "like_count": 3,
                  "like_state": 1
                }
                """.trimIndent(),
            ),
        )!!
        assertTrue(byLikeState.liked)

        val byNumericLiked = Comment.from(
            JSONObject(
                """
                {
                  "id": "1002",
                  "text": "nice",
                  "like_counts": 1,
                  "liked": 1
                }
                """.trimIndent(),
            ),
        )!!
        assertTrue(byNumericLiked.liked)
    }

    @Test
    fun shouldFallbackLikeToDesktopFiltersAuthErrors() {
        assertFalse(shouldFallbackLikeToDesktop(ApiException("纯本地模式不能这样操作，登录后可用", errno = "-100")))
        assertFalse(shouldFallbackLikeToDesktop(ApiException("未登录")))
        assertTrue(shouldFallbackLikeToDesktop(ApiException("操作频繁，请稍后再试", errno = "100005")))
        assertTrue(shouldFallbackLikeToDesktop(ApiException("update weibo too fast!", errno = "20016")))
        assertTrue(shouldFallbackLikeToDesktop(ApiHttpException(403, "")))
        assertTrue(shouldFallbackLikeToDesktop(ApiHttpException(429, "")))
    }

    @Test
    fun formatLikeErrorMessageMapsRateLimitCodesAndDiagnostics() {
        // C13: 20016/429/432 等失败均须保留错误码、剩余秒数与诊断信息。
        val err20016 = attachEndpointDiagnostic(
            ApiException("update weibo too fast!", errno = "20016"),
            channel = "客户端",
            url = "https://api.weibo.cn/2/like/set_like",
            loginMode = "客户端登录",
        )
        val msg20016 = formatLikeErrorMessage(err20016, cooldownRemainingSec = 30)
        assertTrue(msg20016.contains("errno=20016"))
        assertTrue(msg20016.contains("30 秒后重试"))
        assertTrue(msg20016.contains("\n诊断：客户端登录 · 客户端 api.weibo.cn/2/like/set_like · 响应：update weibo too fast!(errno=20016)"))

        val msg20019 = formatLikeErrorMessage(ApiException("Don't be too greedy", errno = "20019"))
        assertTrue(msg20019.contains("请勿重复操作"))
        assertTrue(msg20019.contains("20019"))
        assertTrue(msg20019.contains("\n诊断："))

        val msg429 = formatLikeErrorMessage(
            ApiHttpException(429, "", url = "https://m.weibo.cn/api/attitudes/create", channel = "移动端"),
            cooldownRemainingSec = 45,
        )
        assertTrue(msg429.contains("HTTP 429"))
        assertTrue(msg429.contains("45 秒后重试"))
        assertTrue(msg429.contains("\n诊断：移动端 m.weibo.cn/api/attitudes/create · 响应：空响应"))

        val msg432Json = formatLikeErrorMessage(
            ApiHttpException(
                code = 432,
                body = """{"ok":0,"errno":"100003","msg":"用户请求频率过高"}""",
                url = "https://m.weibo.cn/api/attitudes/create",
                channel = "移动端",
            ).withDiagnostic("客户端登录"),
        )
        assertTrue(msg432Json.contains("HTTP 432"))
        assertTrue(msg432Json.contains("\n诊断：客户端登录 · 移动端 m.weibo.cn/api/attitudes/create · 响应：用户请求频率过高(errno=100003)"))

        val localGuard = formatLikeErrorMessage(ApiException("纯本地模式不能这样操作，登录后可用", errno = "-100"))
        assertFalse(localGuard.contains("\n诊断："))
    }

    @Test
    fun likeRateLimiterEnforcesPacingRetryAndSteppedCooldown() {
        // C13: 验证跨帖 >=2s+抖动节流、首次 20016 延迟 2–3s 自动重试与 30->45->60s 冷却退避。
        var now = 10_000L
        var jitter = 500L
        val limiter = LikeRateLimiter(nowMs = { now }, jitterMs = { jitter })

        assertEquals(0L, limiter.nextWaitMs("s:1"))
        limiter.recordSuccess("s:1")

        now = 10_400L
        // 2000 + 500 - 400 = 2100ms
        assertEquals(2100L, limiter.nextWaitMs("s:2"))

        val err20016 = ApiException("update weibo too fast!", errno = "20016")
        assertTrue(limiter.shouldAutoRetry20016(err20016, "u1"))
        assertEquals(2500L, limiter.nextRetryDelayMs())

        // 首次重试仍失败 -> 进入 30s 冷却
        assertEquals(30, limiter.recordFailure("s:2", "u1", err20016))
        assertEquals(30, limiter.remainingCooldownSeconds("u1"))
        assertEquals(0, limiter.remainingCooldownSeconds("u2"))
        assertFalse(limiter.shouldAutoRetry20016(err20016, "u1"))

        now += 15_000L
        assertEquals(15, limiter.remainingCooldownSeconds("u1"))

        now += 15_001L
        assertEquals(0, limiter.remainingCooldownSeconds("u1"))
        // 5 分钟窗口内再次触发 20016 不再自动重试，直接升档至 45s -> 60s
        assertFalse(limiter.shouldAutoRetry20016(err20016, "u1"))
        assertEquals(45, limiter.recordFailure("s:3", "u1", err20016))
        now += 45_001L
        assertEquals(60, limiter.recordFailure("s:4", "u1", ApiException("操作频繁", errno = "100005")))

        now += 60_001L
        limiter.recordSuccess("s:5")
        assertTrue(limiter.shouldAutoRetry20016(err20016, "u1"))
    }

    @Test
    fun clientLikeFallbackCoversRateLimitsAndManagesChannelBypass() {
        // C13: 客户端通道触发 20016/100005/429 时允许回落桌面端，并仅在真实冷却前短时绕过受限客户端通道。
        assertTrue(shouldFallbackClientLikeToDesktop(ApiException("操作频繁，请您稍后再试", errno = "20016")))
        assertTrue(shouldFallbackClientLikeToDesktop(ApiException("操作频繁", errno = "100005")))
        assertTrue(shouldFallbackClientLikeToDesktop(ApiHttpException(429, "")))
        // C13: 客户端评论点赞 like/update 的「赞得太快了(errno=25921)」同样回落网页端并缓存绕过。
        val tooFast = ApiException("赞得太快了", errno = "25921")
        assertTrue(shouldFallbackClientLikeToDesktop(tooFast))
        assertTrue(shouldCacheClientLikeFallback(tooFast))
        assertTrue(formatLikeErrorMessage(tooFast, cooldownRemainingSec = 30).contains("30 秒后重试"))
        assertTrue(shouldFallbackClientLikeToDesktop(ApiHttpException(432, "")))
        assertTrue(shouldFallbackClientLikeToDesktop(ApiException("need a high level appkey", errno = "40314")))
        assertFalse(shouldFallbackClientLikeToDesktop(ApiException("纯本地模式不能这样操作，登录后可用", errno = "-100")))
        assertFalse(shouldFallbackClientLikeToDesktop(ApiException("正在处理点赞，请稍候")))
        assertFalse(shouldFallbackClientLikeToDesktop(ApiException("点赞冷却中（errno=20016），请 30 秒后重试")))

        var now = 50_000L
        val limiter = LikeRateLimiter(nowMs = { now }, jitterMs = { 0L })
        assertFalse(limiter.shouldBypassClientLikeChannel("u1"))
        limiter.markClientLikeChannelBypass("u1")
        assertTrue(limiter.shouldBypassClientLikeChannel("u1"))
        assertFalse(limiter.shouldBypassClientLikeChannel("u2"))

        now += CLIENT_LIKE_FALLBACK_BYPASS_MS - 1L
        assertTrue(limiter.shouldBypassClientLikeChannel("u1"))
        now += 1L
        assertFalse(limiter.shouldBypassClientLikeChannel("u1"))

        limiter.markClientLikeChannelBypass("u1")
        assertTrue(limiter.shouldBypassClientLikeChannel("u1"))
        limiter.clearClientLikeChannelBypass("u1")
        assertFalse(limiter.shouldBypassClientLikeChannel("u1"))

        val clientErr = attachEndpointDiagnostic(
            ApiException("操作频繁，请您稍后再试", errno = "20016"),
            channel = "客户端",
            url = "https://api.weibo.cn/2/like/set_like",
            loginMode = "客户端登录",
        )
        val deskErr = attachEndpointDiagnostic(
            ApiException("操作频繁，请您稍后再试", errno = "20016"),
            channel = "桌面端",
            url = "https://weibo.com/ajax/statuses/setLike",
            loginMode = "客户端登录",
        )
        val combined = enrichFallbackFailure(deskErr, listOf("客户端" to clientErr, "桌面端" to deskErr), "客户端登录")
        val msg = formatLikeErrorMessage(combined, cooldownRemainingSec = 30)
        assertTrue(msg.contains("errno=20016"))
        assertTrue(msg.contains("30 秒后重试"))
        assertTrue(msg.contains("尝试通道：客户端:"))
        assertTrue(msg.contains("→ 桌面端:"))
        assertEquals(1, Regex("客户端登录").findAll(msg).count())
    }

    @Test
    fun http400FrequencyBodyIsRateLimitedAndShowsCooldown() {
        val err = ApiHttpException(
            code = 400,
            body = """{"ok":0,"msg":"操作频繁，请您稍后再试"}""",
            url = "https://api.weibo.cn/2/like/set_like",
            channel = "客户端",
        )
        assertTrue(isLikeCooldownRateLimit(err))
        assertTrue(shouldFallbackClientLikeToDesktop(err))
        val message = formatLikeErrorMessage(err, cooldownRemainingSec = 30)
        assertTrue(message.contains("HTTP 400"))
        assertTrue(message.contains("30 秒后重试"))
    }

    @Test
    fun reloginKeepsSameAccountCooldownButSwitchingAccountResetsIt() {
        var now = 80_000L
        val limiter = LikeRateLimiter(nowMs = { now }, jitterMs = { 0L })
        val err = ApiException("操作频繁，请您稍后再试", errno = "100005")
        limiter.bindAccount("u1")
        limiter.recordFailure("s:1", "u1", err)
        limiter.bindAccount("u1")
        assertEquals(30, limiter.remainingCooldownSeconds("u1"))
        limiter.bindAccount("u2")
        assertEquals(0, limiter.remainingCooldownSeconds("u2"))
    }

    @Test
    fun withMobileXsrfCookieUpsertsFreshToken() {
        // C13: 确保 m.weibo.cn 回落请求携带与当次 st 一致的 XSRF-TOKEN，避免令牌错配导致 ok=0。
        assertEquals(
            "SUB=abc; XSRF-TOKEN=fresh123",
            withMobileXsrfCookie("SUB=abc", "fresh123"),
        )
        assertEquals(
            "SUB=abc; SUBP=xyz; XSRF-TOKEN=new999",
            withMobileXsrfCookie("SUB=abc; XSRF-TOKEN=old111; SUBP=xyz", "new999"),
        )
        assertEquals(
            "SUB=abc",
            withMobileXsrfCookie("SUB=abc", ""),
        )
    }

    @Test
    fun executeLikeChannelsFallsBackClientToDesktopToMobileAndPreservesRateLimit() = runBlocking {
        // C13: 客户端与桌面端均返回 HTTP 400 频控时继续尝试移动端；移动端成功则整条链路成功且保留客户端绕过。
        val limiter = LikeRateLimiter(nowMs = { 100_000L }, jitterMs = { 0L })
        val trace1 = mutableListOf<String>()
        val http400 = ApiHttpException(
            code = 400,
            body = """{"ok":0,"msg":"操作频繁，请您稍后再试"}""",
            url = "https://weibo.com/ajax/statuses/setLike",
            channel = "桌面端",
        )
        executeLikeChannels(
            isClientChannel = true,
            hasDesktopCookie = true,
            hasMobileCookie = true,
            activeUid = "u1",
            loginMode = "客户端登录",
            limiter = limiter,
            runClient = {
                trace1.add("client")
                throw ApiHttpException(400, """{"ok":0,"msg":"操作频繁，请您稍后再试"}""", "https://api.weibo.cn/2/like/set_like", "客户端")
            },
            runDesktop = {
                trace1.add("desktop")
                throw http400
            },
            runMobile = {
                trace1.add("mobile")
            },
        )
        assertEquals(listOf("client", "desktop", "mobile"), trace1)
        assertTrue(limiter.shouldBypassClientLikeChannel("u1"))

        // 客户端处于绕过状态时：桌面端再报 HTTP 400 频控 → 继续尝试移动端，不回头撞客户端；全失败时保留 HTTP 400 为主错。
        val trace2 = mutableListOf<String>()
        val err2 = runCatching {
            executeLikeChannels(
                isClientChannel = true,
                hasDesktopCookie = true,
                hasMobileCookie = true,
                activeUid = "u1",
                loginMode = "客户端登录",
                limiter = limiter,
                runClient = { trace2.add("client") },
                runDesktop = {
                    trace2.add("desktop")
                    throw http400
                },
                runMobile = {
                    trace2.add("mobile")
                    throw attachEndpointDiagnostic(ApiException("操作失败"), "移动端", "https://m.weibo.cn/api/attitudes/create", "客户端登录")
                },
            )
        }.exceptionOrNull()!!
        assertEquals(listOf("desktop", "mobile"), trace2)
        assertTrue(limiter.shouldBypassClientLikeChannel("u1"))
        assertTrue(isLikeCooldownRateLimit(err2))
        val formatted2 = formatLikeErrorMessage(err2, cooldownRemainingSec = 30)
        assertTrue(formatted2.contains("HTTP 400"))
        assertTrue(formatted2.contains("30 秒后重试"))
        assertTrue(formatted2.contains("尝试通道：桌面端 weibo.com/ajax/statuses/setLike"))
        assertTrue(formatted2.contains("→ 移动端:"))
        assertEquals(1, Regex("客户端登录").findAll(formatted2).count())

        // 绕过状态下遇到「该微博不存在(20101)」等目标业务错误时，直接透出且不清除客户端绕过、不重试客户端。
        val traceBiz = mutableListOf<String>()
        val errBiz = runCatching {
            executeLikeChannels(
                isClientChannel = true,
                hasDesktopCookie = true,
                hasMobileCookie = true,
                activeUid = "u1",
                loginMode = "客户端登录",
                limiter = limiter,
                runClient = { traceBiz.add("client") },
                runDesktop = {
                    traceBiz.add("desktop")
                    throw ApiException("该微博不存在", errno = "20101")
                },
                runMobile = { traceBiz.add("mobile") },
            )
        }.exceptionOrNull()!!
        assertEquals(listOf("desktop"), traceBiz)
        assertTrue(limiter.shouldBypassClientLikeChannel("u1"))
        assertEquals("20101", extractLikeErrorCode(errBiz))

        // 绕过状态下桌面端若因非频控错误失败，则清除绕过并回退客户端成功。
        val trace3 = mutableListOf<String>()
        executeLikeChannels(
            isClientChannel = true,
            hasDesktopCookie = true,
            hasMobileCookie = true,
            activeUid = "u1",
            loginMode = "客户端登录",
            limiter = limiter,
            runClient = { trace3.add("client") },
            runDesktop = {
                trace3.add("desktop")
                throw ApiHttpException(502, "bad gateway", "https://weibo.com/ajax/statuses/setLike", "桌面端")
            },
            runMobile = { trace3.add("mobile") },
        )
        assertEquals(listOf("desktop", "client"), trace3)
        assertFalse(limiter.shouldBypassClientLikeChannel("u1"))
    }

    @Test
    fun shouldAutoRetry20016SkipsMultiChannelFailures() = runBlocking {
        // C13: 多通道回落失败包含尝试通道轨迹时，外层不再触发 20016 整链重复自动重试；单通道失败仍保留一次重试。
        val limiter = LikeRateLimiter(nowMs = { 200_000L }, jitterMs = { 0L })
        val err20016Client = attachEndpointDiagnostic(
            ApiException("操作频繁，请您稍后再试", errno = "20016"),
            channel = "客户端",
            url = "https://api.weibo.cn/2/like/set_like",
            loginMode = "客户端登录",
        )
        val err20016Desktop = attachEndpointDiagnostic(
            ApiException("操作频繁，请您稍后再试", errno = "20016"),
            channel = "桌面端",
            url = "https://weibo.com/ajax/statuses/setLike",
            loginMode = "客户端登录",
        )
        val errMobileExpired = attachEndpointDiagnostic(
            ApiException("移动端登录态失效", errno = "-100"),
            channel = "移动端",
            url = "https://m.weibo.cn/api/attitudes/create",
            loginMode = "客户端登录",
        )

        val multiRateLimitErr = runCatching {
            executeLikeChannels(
                isClientChannel = true,
                hasDesktopCookie = true,
                hasMobileCookie = true,
                activeUid = "u1",
                loginMode = "客户端登录",
                limiter = limiter,
                runClient = { throw err20016Client },
                runDesktop = { throw err20016Desktop },
                runMobile = { throw errMobileExpired },
            )
        }.exceptionOrNull()!!
        assertTrue(isMultiChannelLikeFailure(multiRateLimitErr))
        assertFalse(limiter.shouldAutoRetry20016(multiRateLimitErr, "u1"))

        limiter.reset()
        val client20016Desktop502Err = runCatching {
            executeLikeChannels(
                isClientChannel = true,
                hasDesktopCookie = true,
                hasMobileCookie = true,
                activeUid = "u1",
                loginMode = "客户端登录",
                limiter = limiter,
                runClient = { throw err20016Client },
                runDesktop = {
                    throw ApiHttpException(502, "bad gateway", "https://weibo.com/ajax/statuses/setLike", "桌面端")
                },
                runMobile = { throw errMobileExpired },
            )
        }.exceptionOrNull()!!
        assertTrue(isTransient20016RateLimit(client20016Desktop502Err))
        assertTrue(isMultiChannelLikeFailure(client20016Desktop502Err))
        assertFalse(limiter.shouldAutoRetry20016(client20016Desktop502Err, "u1"))

        limiter.reset()
        val singleChannelErr = runCatching {
            executeLikeChannels(
                isClientChannel = true,
                hasDesktopCookie = false,
                hasMobileCookie = false,
                activeUid = "u1",
                loginMode = "客户端登录",
                limiter = limiter,
                runClient = { throw err20016Client },
                runDesktop = { },
                runMobile = { },
            )
        }.exceptionOrNull()!!
        assertFalse(isMultiChannelLikeFailure(singleChannelErr))
        assertTrue(limiter.shouldAutoRetry20016(singleChannelErr, "u1"))

        limiter.reset()
        val webMultiErr = runCatching {
            executeLikeChannels(
                isClientChannel = false,
                hasDesktopCookie = true,
                hasMobileCookie = true,
                activeUid = "u1",
                loginMode = "网页登录",
                limiter = limiter,
                runClient = { },
                runDesktop = { throw err20016Desktop },
                runMobile = {
                    throw attachEndpointDiagnostic(
                        ApiException("update weibo too fast!", errno = "20016"),
                        channel = "移动端",
                        url = "https://m.weibo.cn/api/attitudes/create",
                        loginMode = "网页登录",
                    )
                },
            )
        }.exceptionOrNull()!!
        assertTrue(isMultiChannelLikeFailure(webMultiErr))
        assertFalse(limiter.shouldAutoRetry20016(webMultiErr, "u1"))

        val httpMultiErr = ApiHttpException(
            code = 400,
            body = """{"ok":0,"errno":"20016","msg":"操作频繁"}""",
            url = "https://weibo.com/ajax/statuses/setLike",
            channel = "桌面端",
            diagnostic = "客户端登录 · 尝试通道：客户端:操作频繁(errno=20016) → 桌面端 weibo.com/ajax/statuses/setLike(HTTP 400/操作频繁(errno=20016))",
        )
        assertTrue(isMultiChannelLikeFailure(httpMultiErr))
        assertFalse(limiter.shouldAutoRetry20016(httpMultiErr, "u1"))
    }

    @Test
    fun shouldRetryMobilePostForStSkipsLoginExpiredOkMinus100() {
        assertFalse(shouldRetryMobilePostForSt(ok = -100, msg = "", errmsg = "", errorCode = null, isCsrf = false))
        assertFalse(shouldRetryMobilePostForSt(ok = -100, msg = "st invalid", errmsg = "", errorCode = null, isCsrf = false))
        assertFalse(shouldRetryMobilePostForSt(ok = 1, msg = "", errmsg = "", errorCode = null, isCsrf = false))
        assertTrue(shouldRetryMobilePostForSt(ok = 0, msg = "", errmsg = "", errorCode = null, isCsrf = false))
        assertTrue(shouldRetryMobilePostForSt(ok = 0, msg = "invalid st", errmsg = "", errorCode = "100006", isCsrf = true))
    }

    @Test
    fun executeLikeChannelsPreservesDesktopRiskVerification() = runBlocking {
        // C13: 桌面端命中安全验证时立即终止回落并保留验证链接，避免继续打移动端或被客户端 20016 覆盖。
        val limiter = LikeRateLimiter(nowMs = { 300_000L }, jitterMs = { 0L })
        val verifyErr = ApiException(
            message = "需要完成身份验证",
            errno = "20034",
            verifyUrl = "https://passport.weibo.cn/security/verify?from=like",
        )
        val traceFallback = mutableListOf<String>()
        val caughtFallback = runCatching {
            executeLikeChannels(
                isClientChannel = true,
                hasDesktopCookie = true,
                hasMobileCookie = true,
                activeUid = "u1",
                loginMode = "客户端登录",
                limiter = limiter,
                runClient = {
                    traceFallback.add("client")
                    throw ApiException("操作频繁，请您稍后再试", errno = "20016")
                },
                runDesktop = {
                    traceFallback.add("desktop")
                    throw verifyErr
                },
                runMobile = {
                    traceFallback.add("mobile")
                },
            )
        }.exceptionOrNull()!!
        assertEquals(listOf("client", "desktop"), traceFallback)
        assertTrue(isRiskVerificationRequired(caughtFallback))
        assertEquals("https://passport.weibo.cn/security/verify?from=like", extractRiskVerifyUrl(caughtFallback))
        assertTrue(caughtFallback.message.orEmpty().contains("尝试通道：客户端:"))

        val traceBypass = mutableListOf<String>()
        val caughtBypass = runCatching {
            executeLikeChannels(
                isClientChannel = true,
                hasDesktopCookie = true,
                hasMobileCookie = true,
                activeUid = "u1",
                loginMode = "客户端登录",
                limiter = limiter,
                runClient = { traceBypass.add("client") },
                runDesktop = {
                    traceBypass.add("desktop")
                    throw verifyErr
                },
                runMobile = { traceBypass.add("mobile") },
            )
        }.exceptionOrNull()!!
        assertEquals(listOf("desktop"), traceBypass)
        assertTrue(limiter.shouldBypassClientLikeChannel("u1"))
        assertTrue(isRiskVerificationRequired(caughtBypass))
        assertEquals("https://passport.weibo.cn/security/verify?from=like", extractRiskVerifyUrl(caughtBypass))
    }
}
