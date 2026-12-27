package com.cobo.app.data

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** 版本号比较是更新提示的唯一判据，错一次就会天天弹窗或者永远不弹。 */
class UpdateVersionTest {

    @Test
    fun comparesNumericSegments() {
        assertTrue(Updater.compareVersion("1.0.10", "1.0.9") > 0)
        assertTrue(Updater.compareVersion("1.1.0", "1.0.99") > 0)
        assertTrue(Updater.compareVersion("2", "1.9.9") > 0)
        assertTrue(Updater.compareVersion("1.0.9", "1.0.10") < 0)
    }

    @Test
    fun releaseBeatsPrerelease() {
        assertTrue(Updater.compareVersion("1.0.0", "1.0.0-pre") > 0)
        assertTrue(Updater.compareVersion("1.0.0-pre", "1.0.0") < 0)
        assertTrue(Updater.compareVersion("1.1.0-pre", "1.0.9") > 0)
    }

    @Test
    fun ignoresTagPrefixAndPadding() {
        assertEquals(0, Updater.compareVersion("v1.0.0", "1.0.0"))
        assertEquals(0, Updater.compareVersion("1.0", "1.0.0"))
        assertEquals(0, Updater.compareVersion("1.0.0-pre", "v1.0.0-pre"))
    }

    /** 打真接口确认解析路径通（本地已是最高版本时应返回 null）；CI 下自动携带 GITHUB_TOKEN，限流/离线时跳过。 */
    @Test
    fun fetchesLiveReleases() = runBlocking {
        val prevToken = Updater.requestAuthToken
        Updater.requestAuthToken = System.getenv("GITHUB_TOKEN")?.takeIf { it.isNotBlank() }
        try {
            val info = try {
                Updater.latest("0.0.1", includePrerelease = true)
            } catch (e: ApiException) {
                val msg = e.message.orEmpty()
                assumeTrue("GitHub API 限流或网络不可用，跳过在线探测：$msg", !msg.contains("限流") && !msg.contains("网络"))
                throw e
            }
            assertTrue("线上没有可用的 release", info != null)
            info!!
            assertTrue("版本号为空", info.version.isNotBlank())
            assertTrue("缺少 APK 下载地址", !info.apkUrl.isNullOrBlank())
            assertTrue("缺少 release 页面", info.pageUrl.startsWith("https://github.com/"))
            assertNull("本地比线上还新时不该提示更新", Updater.latest("99.0.0"))

            val stable = Updater.latest("0.0.1", includePrerelease = false)
            assertTrue("线上没有正式版", stable != null)
            assertTrue("正式版通道返回了预发布", !stable!!.prerelease)
        } finally {
            Updater.requestAuthToken = prevToken
        }
    }

    @Test
    fun stableChannelSkipsPrereleases() {
        val body = """
            [
              {"tag_name":"v1.0.7-pre","prerelease":true,"html_url":"https://example.com/pre","assets":[]},
              {"tag_name":"v1.0.6","prerelease":false,"html_url":"https://example.com/stable","assets":[]}
            ]
        """.trimIndent()

        assertEquals("1.0.7-pre", Updater.parseLatest(body, "1.0.5", includePrerelease = true)?.version)
        assertEquals("1.0.6", Updater.parseLatest(body, "1.0.5", includePrerelease = false)?.version)
        assertNull(Updater.parseLatest(body, "1.0.6", includePrerelease = false))
    }

    /** 有些 release 忘了勾 pre-release，靠 `-pre` 后缀也要能识别出来。 */
    @Test
    fun suffixMarksPrereleaseWithoutFlag() {
        val body = """[{"tag_name":"v1.0.7-pre","prerelease":false,"html_url":"x","assets":[]}]"""
        assertNull(Updater.parseLatest(body, "1.0.5", includePrerelease = false))
        assertEquals("1.0.7-pre", Updater.parseLatest(body, "1.0.5", includePrerelease = true)?.version)
    }

    @Test
    fun parseApkUrlFromReleaseAssets() {
        val body = """
            [
              {
                "tag_name": "v1.0.12-pre",
                "prerelease": true,
                "html_url": "https://github.com/Costben/COBO/releases/tag/v1.0.12-pre",
                "assets": [
                  {
                    "name": "source.zip",
                    "browser_download_url": "https://github.com/.../source.zip"
                  },
                  {
                    "name": "Cobo-1.0.12-pre.apk",
                    "browser_download_url": "https://github.com/Costben/COBO/releases/download/v1.0.12-pre/Cobo-1.0.12-pre.apk"
                  }
                ]
              }
            ]
        """.trimIndent()
        val update = Updater.parseLatest(body, "1.0.11", includePrerelease = true)
        assertEquals("1.0.12-pre", update?.version)
        assertEquals(
            "https://github.com/Costben/COBO/releases/download/v1.0.12-pre/Cobo-1.0.12-pre.apk",
            update?.apkUrl,
        )
    }

    /** 更新日志页要的是整份列表：顺序照 GitHub 给的（新的在前），日期取自 published_at。 */
    @Test
    fun changelogKeepsEveryReleaseInOrder() {
        val body = """
            [
              {"tag_name":"v1.0.13-pre","prerelease":true,"html_url":"x","assets":[],
               "published_at":"2026-10-30T02:31:12Z","body":"- 浏览历史支持筛选"},
              {"tag_name":"v1.0.12-pre","prerelease":true,"html_url":"x","assets":[],
               "published_at":"2026-10-29T12:00:00Z","body":"- 应用内更新"}
            ]
        """.trimIndent()

        val all = Updater.parseReleases(body, includePrerelease = true)
        assertEquals(listOf("1.0.13-pre", "1.0.12-pre"), all.map { it.version })
        assertEquals("2026-10-30", all[0].publishedAt.take(10))
        assertTrue("正文没解析出来", all[0].notes.contains("浏览历史"))
        // 关掉预发布时整份列表都应该空掉，而不是只留最后一版。
        assertTrue(Updater.parseReleases(body, includePrerelease = false).isEmpty())
    }

    /** C1: Android 与 iOS 共用正式版兜底接口 `/releases/latest` 的单对象解析。 */
    @Test
    fun parseSingleLatestReleaseObject() {
        val stableBody = """
            {
              "tag_name": "v1.2.0",
              "prerelease": false,
              "html_url": "https://github.com/Costben/COBO/releases/tag/v1.2.0",
              "assets": [
                {
                  "name": "Cobo-1.2.0.apk",
                  "browser_download_url": "https://github.com/Costben/COBO/releases/download/v1.2.0/Cobo-1.2.0.apk"
                }
              ]
            }
        """.trimIndent()
        val parsed = Updater.parseRelease(stableBody, includePrerelease = false)
        assertEquals("1.2.0", parsed?.version)
        assertEquals(
            "https://github.com/Costben/COBO/releases/download/v1.2.0/Cobo-1.2.0.apk",
            parsed?.apkUrl,
        )

        val preBody = """{"tag_name":"v1.2.1-pre","prerelease":true,"html_url":"x","assets":[]}"""
        assertNull(Updater.parseRelease(preBody, includePrerelease = false))
    }
}
