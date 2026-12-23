package com.cobo.app.data

import com.cobo.app.json.JSONObject
import com.cobo.app.platform.PlatformPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpecialFollowNotifyTest {

    private fun status(
        id: String,
        authorId: String = "2001",
        authorName: String = "Tester",
        textHtml: String = "测试正文 $id",
        pics: List<Pic> = emptyList(),
        video: VideoInfo? = null,
        retweeted: Status? = null,
    ): Status = Status(
        id = id,
        mid = id,
        textHtml = textHtml,
        createdAt = "",
        source = "",
        user = User(id = authorId, name = authorName, avatar = ""),
        pics = pics,
        video = video,
        retweeted = retweeted,
    )

    @Test
    fun modeDefaultsToOffAndHandlesInvalidValues() {
        assertEquals(SpecialFollowNotifyMode.Off, SpecialFollowNotifyMode.fromKey(null))
        assertEquals(SpecialFollowNotifyMode.Off, SpecialFollowNotifyMode.fromKey("unknown"))
        assertEquals(SpecialFollowNotifyMode.PowerSave, SpecialFollowNotifyMode.fromKey("power_save"))
        assertEquals(SpecialFollowNotifyMode.HighFreq, SpecialFollowNotifyMode.fromKey("high_freq"))
        assertEquals(SpecialFollowNotifyMode.Off, SpecialFollowNotifyMode.fromCode(-1))
        assertEquals(SpecialFollowNotifyMode.PowerSave, SpecialFollowNotifyMode.fromCode(1))
        assertEquals(SpecialFollowNotifyMode.HighFreq, SpecialFollowNotifyMode.fromCode(2))
    }

    @Test
    fun settingsDefaultOffPersistAndRoundTripBackupWithLegacyCompatibility() {
        val prefs = PlatformPrefs("app")
        prefs.edit().remove("special_follow_notify_mode").apply()
        try {
            val fresh = Settings()
            assertEquals(SpecialFollowNotifyMode.Off, fresh.specialFollowNotifyMode)

            fresh.applySpecialFollowNotifyMode(SpecialFollowNotifyMode.HighFreq)
            assertEquals(SpecialFollowNotifyMode.HighFreq, Settings().specialFollowNotifyMode)

            val encoded = encodeLocalBackupJson(
                LocalBackupBundle(
                    version = LocalBackupSchemaVersion,
                    exportedAt = 1_795_660_000_000L,
                    appVersion = "1.4.6",
                    settings = fresh.exportBackup(),
                ),
            )
            val decoded = decodeLocalBackupJson(encoded)
            assertEquals("high_freq", decoded.settings?.specialFollowNotifyModeKey)

            fresh.applySpecialFollowNotifyMode(SpecialFollowNotifyMode.Off)
            assertEquals(SpecialFollowNotifyMode.Off, fresh.specialFollowNotifyMode)

            fresh.applyBackup(decoded.settings!!)
            assertEquals(SpecialFollowNotifyMode.HighFreq, fresh.specialFollowNotifyMode)

            // 旧备份缺少该字段时解码为 null，不影响现有设置
            val legacyRaw = """
                {
                  "format": "$LocalBackupFormatId",
                  "version": 1,
                  "exportedAt": 1000,
                  "appVersion": "1.4.0",
                  "settings": {
                    "backgroundNotifications": true
                  }
                }
            """.trimIndent()
            val legacy = decodeLocalBackupJson(legacyRaw)
            assertNull(legacy.settings?.specialFollowNotifyModeKey)
            fresh.applyBackup(legacy.settings!!)
            assertEquals(SpecialFollowNotifyMode.HighFreq, fresh.specialFollowNotifyMode)
        } finally {
            prefs.edit().remove("special_follow_notify_mode").apply()
        }
    }

    @Test
    fun alarmIntervalShortensOnlyWhenBackgroundAndHighFreqBothActive() {
        assertEquals(
            SPECIAL_FOLLOW_DEFAULT_ALARM_INTERVAL_MS,
            resolveUnreadAlarmIntervalMs(backgroundEnabled = false, mode = SpecialFollowNotifyMode.Off),
        )
        assertEquals(
            SPECIAL_FOLLOW_DEFAULT_ALARM_INTERVAL_MS,
            resolveUnreadAlarmIntervalMs(backgroundEnabled = false, mode = SpecialFollowNotifyMode.HighFreq),
        )
        assertEquals(
            SPECIAL_FOLLOW_DEFAULT_ALARM_INTERVAL_MS,
            resolveUnreadAlarmIntervalMs(backgroundEnabled = true, mode = SpecialFollowNotifyMode.Off),
        )
        assertEquals(
            SPECIAL_FOLLOW_DEFAULT_ALARM_INTERVAL_MS,
            resolveUnreadAlarmIntervalMs(backgroundEnabled = true, mode = SpecialFollowNotifyMode.PowerSave),
        )
        assertEquals(
            SPECIAL_FOLLOW_HIGH_FREQ_ALARM_INTERVAL_MS,
            resolveUnreadAlarmIntervalMs(backgroundEnabled = true, mode = SpecialFollowNotifyMode.HighFreq),
        )
    }

    @Test
    fun throttleRespectsModeCooldownManualScreenOnAndAccountSwitch() {
        assertFalse(
            shouldCheckSpecialFollow(
                mode = SpecialFollowNotifyMode.Off,
                nowElapsedMs = 1_000_000L,
                lastCheckElapsedMs = 0L,
                lastCheckUid = "",
                currentUid = "1001",
                isManualTrigger = true,
                isScreenOnTrigger = true,
            ),
        )
        // 1 分钟保活心跳在省电档与高频档均被节流
        assertFalse(
            shouldCheckSpecialFollow(
                mode = SpecialFollowNotifyMode.PowerSave,
                nowElapsedMs = 160_000L,
                lastCheckElapsedMs = 100_000L,
                lastCheckUid = "1001",
                currentUid = "1001",
                isManualTrigger = false,
                isScreenOnTrigger = false,
            ),
        )
        assertFalse(
            shouldCheckSpecialFollow(
                mode = SpecialFollowNotifyMode.HighFreq,
                nowElapsedMs = 160_000L,
                lastCheckElapsedMs = 100_000L,
                lastCheckUid = "1001",
                currentUid = "1001",
                isManualTrigger = false,
                isScreenOnTrigger = false,
            ),
        )
        // 高频档到达约 2 分钟即放行
        assertTrue(
            shouldCheckSpecialFollow(
                mode = SpecialFollowNotifyMode.HighFreq,
                nowElapsedMs = 220_000L,
                lastCheckElapsedMs = 100_000L,
                lastCheckUid = "1001",
                currentUid = "1001",
                isManualTrigger = false,
                isScreenOnTrigger = false,
            ),
        )
        // 手动触发、亮屏或切换账号不受上一账号冷却影响
        assertTrue(
            shouldCheckSpecialFollow(
                mode = SpecialFollowNotifyMode.PowerSave,
                nowElapsedMs = 105_000L,
                lastCheckElapsedMs = 100_000L,
                lastCheckUid = "1001",
                currentUid = "1001",
                isManualTrigger = true,
                isScreenOnTrigger = false,
            ),
        )
        assertTrue(
            shouldCheckSpecialFollow(
                mode = SpecialFollowNotifyMode.PowerSave,
                nowElapsedMs = 105_000L,
                lastCheckElapsedMs = 100_000L,
                lastCheckUid = "1001",
                currentUid = "1001",
                isManualTrigger = false,
                isScreenOnTrigger = true,
            ),
        )
        assertTrue(
            shouldCheckSpecialFollow(
                mode = SpecialFollowNotifyMode.PowerSave,
                nowElapsedMs = 105_000L,
                lastCheckElapsedMs = 100_000L,
                lastCheckUid = "1001",
                currentUid = "1002",
                isManualTrigger = false,
                isScreenOnTrigger = false,
            ),
        )
    }

    @Test
    fun firstEnableEstablishesHighestBaselineWithoutBlastingHistoryOrPinnedPost() {
        val items = listOf(
            status(id = "5000000000000010"), // 置顶旧帖
            status(id = "5000000000000100"),
            status(id = "5000000000000080"),
        )
        val diff = computeSpecialFollowAlerts(previous = null, items = items, selfUid = "9999", nowMs = 100L)
        assertEquals(0, diff.totalNewCount)
        assertTrue(diff.previewStatuses.isEmpty())
        assertEquals("5000000000000100", diff.nextCursor?.lastSeenId)
        assertEquals(5000000000000100L, diff.nextCursor?.lastSeenNumericId)
        assertTrue(diff.nextCursor?.initialized == true)

        // 空响应不应建立 0 基线，避免下次误把历史旧帖全推出来
        val emptyDiff = computeSpecialFollowAlerts(previous = null, items = emptyList(), selfUid = "9999", nowMs = 200L)
        assertNull(emptyDiff.nextCursor)
        assertEquals(0, emptyDiff.totalNewCount)
    }

    @Test
    fun detectsSingleAndMergedBurstPostsAndNeverRegressesCursor() {
        val base = SpecialFollowCursor(
            lastSeenId = "5000000000000100",
            lastSeenNumericId = 5000000000000100L,
            initialized = true,
            updatedAtMs = 1L,
        )

        // 单条新帖 + 自身帖子过滤 + 置顶旧帖
        val singleDiff = computeSpecialFollowAlerts(
            previous = base,
            items = listOf(
                status(id = "5000000000000005"),
                status(id = "5000000000000105", authorId = "9999", textHtml = "自己发的"),
                status(id = "5000000000000102", authorName = "小王", textHtml = "<p>hello <b>world</b></p>"),
                status(id = "5000000000000100"),
            ),
            selfUid = "9999",
            nowMs = 2L,
        )
        assertEquals(1, singleDiff.totalNewCount)
        assertEquals(listOf("5000000000000102"), singleDiff.previewStatuses.map { it.id })
        assertEquals("5000000000000102", singleDiff.nextCursor?.lastSeenId)

        val singlePayload = buildSpecialFollowNotificationContent(singleDiff)!!
        assertEquals("小王 发了新微博", singlePayload.title)
        assertEquals("hello world", singlePayload.body)
        assertEquals("https://m.weibo.cn/detail/5000000000000102", singlePayload.deepLinkUri)
        assertTrue(singlePayload.lines.isEmpty())

        // 多条突发新帖（5 条），合并为 1 条通知并最多展示 3 行
        val burstDiff = computeSpecialFollowAlerts(
            previous = singleDiff.nextCursor,
            items = listOf(
                status(id = "5000000000000111", authorName = "A", textHtml = "1"),
                status(id = "5000000000000115", authorName = "E", textHtml = "5"),
                status(id = "5000000000000113", authorName = "C", textHtml = "3"),
                status(id = "5000000000000114", authorName = "D", textHtml = "4"),
                status(id = "5000000000000112", authorName = "B", textHtml = "2"),
                status(id = "5000000000000102"),
            ),
            nowMs = 3L,
        )
        assertEquals(5, burstDiff.totalNewCount)
        assertEquals(
            listOf("5000000000000115", "5000000000000114", "5000000000000113"),
            burstDiff.previewStatuses.map { it.id },
        )
        val mergedPayload = buildSpecialFollowNotificationContent(burstDiff)!!
        assertEquals("特别关注有 5 条新微博", mergedPayload.title)
        assertEquals("cobo://special", mergedPayload.deepLinkUri)
        assertEquals(listOf("E：5", "D：4", "C：3"), mergedPayload.lines)
        assertEquals("共 5 条新微博", mergedPayload.summaryText)

        // 旧分页不应让游标回退或重复推送
        val olderDiff = computeSpecialFollowAlerts(
            previous = burstDiff.nextCursor,
            items = listOf(status(id = "5000000000000100")),
            nowMs = 4L,
        )
        assertEquals(0, olderDiff.totalNewCount)
        assertEquals("5000000000000115", olderDiff.nextCursor?.lastSeenId)
    }

    @Test
    fun handlesNonNumericIdsAndCursorAccountIsolationJson() {
        val prev = SpecialFollowCursor(lastSeenId = "m_old", lastSeenNumericId = 0L, initialized = true, updatedAtMs = 1L)
        val found = computeSpecialFollowAlerts(
            previous = prev,
            items = listOf(status(id = "m_new2"), status(id = "m_new1"), status(id = "m_old")),
            nowMs = 2L,
        )
        assertEquals(2, found.totalNewCount)
        assertEquals(listOf("m_new2", "m_new1"), found.previewStatuses.map { it.id })

        // 找不到旧非数字游标时静默重置基线，不误报
        val lost = computeSpecialFollowAlerts(
            previous = prev,
            items = listOf(status(id = "x2"), status(id = "x1")),
            nowMs = 3L,
        )
        assertEquals(0, lost.totalNewCount)
        assertEquals("x2", lost.nextCursor?.lastSeenId)

        // 账号级 JSON 存储结构隔离（与 Store.unread-state.json 相同）
        val cursorA = SpecialFollowCursor("5000000000000200", 5000000000000200L, true, 10L)
        val cursorB = SpecialFollowCursor("5000000000000900", 5000000000000900L, true, 20L)
        val storeMap = JSONObject()
            .put("1001", JSONObject().put("specialFollow", cursorA.toJson()))
            .put("1002", JSONObject().put("specialFollow", cursorB.toJson()))
        assertEquals(cursorA, SpecialFollowCursor.fromJson(storeMap.optJSONObject("1001")?.optJSONObject("specialFollow")))
        assertEquals(cursorB, SpecialFollowCursor.fromJson(storeMap.optJSONObject("1002")?.optJSONObject("specialFollow")))
        assertNull(SpecialFollowCursor.fromJson(storeMap.optJSONObject("1003")?.optJSONObject("specialFollow")))
    }

    @Test
    fun snippetFallsBackForMediaAndRepost() {
        assertEquals("转发了微博", formatSpecialFollowSnippet(status(id = "1", textHtml = "  ", retweeted = status(id = "2"))))
        assertEquals("[视频]", formatSpecialFollowSnippet(status(id = "1", textHtml = "", video = VideoInfo(url = "https://example.com/v.mp4", cover = "", title = "", durationSec = 10))))
        assertEquals("[图片]", formatSpecialFollowSnippet(status(id = "1", textHtml = "", pics = listOf(Pic(thumb = "t", large = "l")))))
        assertEquals("点击查看新微博", formatSpecialFollowSnippet(status(id = "1", textHtml = "")))
    }
}
