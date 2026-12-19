package com.cobo.app.data

import com.cobo.app.json.JSONObject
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
}
