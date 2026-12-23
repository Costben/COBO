package com.cobo.app.screen

import com.cobo.app.data.ChatMessage
import com.cobo.app.data.ChatUnreadPromptThresholdPresets
import com.cobo.app.data.DefaultChatUnreadPromptThreshold
import com.cobo.app.data.LocalBackupBundle
import com.cobo.app.data.LocalBackupSchemaVersion
import com.cobo.app.data.MaxChatUnreadPromptThreshold
import com.cobo.app.data.MinChatUnreadPromptThreshold
import com.cobo.app.data.Settings
import com.cobo.app.data.clampChatUnreadPromptThreshold
import com.cobo.app.data.decodeLocalBackupJson
import com.cobo.app.data.encodeLocalBackupJson
import com.cobo.app.platform.PlatformPrefs
import com.cobo.app.data.parseChatUnreadPromptThresholdInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatUnreadPromptThresholdTest {

    @Test
    fun defaultAndPresetsMatchSpec() {
        assertEquals(1, DefaultChatUnreadPromptThreshold)
        assertEquals(1, MinChatUnreadPromptThreshold)
        assertEquals(999, MaxChatUnreadPromptThreshold)
        assertEquals(listOf(1, 5, 10, 20), ChatUnreadPromptThresholdPresets)
    }

    @Test
    fun clampEnforcesValidBounds() {
        assertEquals(1, clampChatUnreadPromptThreshold(Int.MIN_VALUE))
        assertEquals(1, clampChatUnreadPromptThreshold(-10))
        assertEquals(1, clampChatUnreadPromptThreshold(0))
        assertEquals(1, clampChatUnreadPromptThreshold(1))
        assertEquals(5, clampChatUnreadPromptThreshold(5))
        assertEquals(10, clampChatUnreadPromptThreshold(10))
        assertEquals(20, clampChatUnreadPromptThreshold(20))
        assertEquals(42, clampChatUnreadPromptThreshold(42))
        assertEquals(999, clampChatUnreadPromptThreshold(999))
        assertEquals(999, clampChatUnreadPromptThreshold(1000))
        assertEquals(999, clampChatUnreadPromptThreshold(9999))
        assertEquals(999, clampChatUnreadPromptThreshold(Int.MAX_VALUE))
    }

    @Test
    fun parseCustomInputAcceptsPositiveIntegersInRangeAndRejectsInvalid() {
        assertEquals(1, parseChatUnreadPromptThresholdInput("1"))
        assertEquals(7, parseChatUnreadPromptThresholdInput(" 07 "))
        assertEquals(15, parseChatUnreadPromptThresholdInput("15"))
        assertEquals(999, parseChatUnreadPromptThresholdInput("999"))

        assertNull(parseChatUnreadPromptThresholdInput(""))
        assertNull(parseChatUnreadPromptThresholdInput("   "))
        assertNull(parseChatUnreadPromptThresholdInput("0"))
        assertNull(parseChatUnreadPromptThresholdInput("-1"))
        assertNull(parseChatUnreadPromptThresholdInput("-20"))
        assertNull(parseChatUnreadPromptThresholdInput("1000"))
        assertNull(parseChatUnreadPromptThresholdInput("9999"))
        assertNull(parseChatUnreadPromptThresholdInput("999999999999"))
        assertNull(parseChatUnreadPromptThresholdInput("1.5"))
        assertNull(parseChatUnreadPromptThresholdInput("abc"))
    }

    @Test
    fun shouldShowChatUnreadHintAppliesSharedThresholdForDividerAndJumpPill() {
        // 默认阈值 1 条：保持既有行为（1 条及以上显示，0 或负数不显示）
        assertFalse(shouldShowChatUnreadHint(-1))
        assertFalse(shouldShowChatUnreadHint(0))
        assertTrue(shouldShowChatUnreadHint(1))
        assertTrue(shouldShowChatUnreadHint(2))
        assertTrue(shouldShowChatUnreadHint(999))

        // 常用档位 5 / 10 / 20 与自定义阈值 15 / 999
        for (threshold in listOf(5, 10, 15, 20, 999)) {
            assertFalse("count=0 threshold=$threshold", shouldShowChatUnreadHint(0, threshold))
            assertFalse("count=${threshold - 1} threshold=$threshold", shouldShowChatUnreadHint(threshold - 1, threshold))
            assertTrue("count=$threshold threshold=$threshold", shouldShowChatUnreadHint(threshold, threshold))
            assertTrue("count=${threshold + 1} threshold=$threshold", shouldShowChatUnreadHint(threshold + 1, threshold))
        }

        // 传入越界阈值时先钳制到 1..999，确保分割线和定位胶囊判断一致
        assertFalse(shouldShowChatUnreadHint(0, 0))
        assertTrue(shouldShowChatUnreadHint(1, -5))
        assertFalse(shouldShowChatUnreadHint(998, 5000))
        assertTrue(shouldShowChatUnreadHint(999, 5000))
    }

    @Test
    fun thresholdUsesAccurateUnreadStateExcludingNoticesAndUnloadedBounds() {
        fun msg(id: String, dmType: Int = 0, isRecalled: Boolean = false) = ChatMessage(
            id = id,
            text = "msg-$id",
            senderId = "u1",
            recipientId = "g1",
            createdAt = "",
            dmType = dmType,
            isRecalled = isRecalled,
        )

        // lastReadId=100 以上有 6 条记录，但含 2 条居中提示，准确未读条数为 4
        val mixed = listOf(
            msg("106"),
            msg("105", isRecalled = true),
            msg("104"),
            msg("103", dmType = 9),
            msg("102"),
            msg("101"),
            msg("100"),
        )
        val exact = chatUnreadState(mixed, lastReadId = "100", unreadHint = 10, reachedEnd = false)
        assertEquals(4, exact.count)
        assertFalse(shouldShowChatUnreadHint(exact.count, threshold = 5))
        assertFalse(
            shouldShowChatJumpNewMessages(
                unreadCount = exact.count,
                dismissed = false,
                messageCount = mixed.size,
                topVisibleIndex = 1,
                targetIndex = exact.boundaryIndex,
                threshold = 5,
            ),
        )
        assertTrue(shouldShowChatUnreadHint(exact.count, threshold = 4))
        assertTrue(
            shouldShowChatJumpNewMessages(
                unreadCount = exact.count,
                dismissed = false,
                messageCount = mixed.size,
                topVisibleIndex = 1,
                targetIndex = exact.boundaryIndex,
                threshold = 4,
            ),
        )

        // 未到达真实边界时，阈值按完整 unreadHint/count 判断，不因首屏条数不足误隐藏或误展示
        val firstPage = (180L downTo 161L).map { msg(it.toString()) }
        val unloaded = chatUnreadState(firstPage, lastReadId = "100", unreadHint = 80, reachedEnd = false)
        assertFalse(unloaded.boundaryReached)
        assertEquals(80, unloaded.count)
        assertTrue(
            shouldShowChatJumpNewMessages(
                unreadCount = unloaded.count,
                dismissed = false,
                messageCount = firstPage.size,
                topVisibleIndex = 19,
                targetIndex = unloaded.boundaryIndex,
                threshold = 20,
            ),
        )
        assertFalse(
            shouldShowChatJumpNewMessages(
                unreadCount = unloaded.count,
                dismissed = false,
                messageCount = firstPage.size,
                topVisibleIndex = 19,
                targetIndex = unloaded.boundaryIndex,
                threshold = 100,
            ),
        )
    }

    @Test
    fun settingsPersistsClampsAndRoundTripsChatUnreadPromptThreshold() {
        val prefs = PlatformPrefs("app")
        val hadKey = prefs.contains("chat_unread_prompt_threshold")
        val original = prefs.getInt("chat_unread_prompt_threshold", DefaultChatUnreadPromptThreshold)
        try {
            prefs.edit().remove("chat_unread_prompt_threshold").apply()
            val settings = Settings()
            assertEquals(1, settings.chatUnreadPromptThreshold)

            // 常用档位与自定义值均持久化
            for (preset in listOf(5, 10, 20, 35)) {
                settings.applyChatUnreadPromptThreshold(preset)
                assertEquals(preset, settings.chatUnreadPromptThreshold)
                assertEquals(preset, Settings().chatUnreadPromptThreshold)
            }

            // 写入越界值自动钳制
            settings.applyChatUnreadPromptThreshold(0)
            assertEquals(1, settings.chatUnreadPromptThreshold)
            assertEquals(1, Settings().chatUnreadPromptThreshold)

            settings.applyChatUnreadPromptThreshold(-8)
            assertEquals(1, settings.chatUnreadPromptThreshold)

            settings.applyChatUnreadPromptThreshold(1200)
            assertEquals(999, settings.chatUnreadPromptThreshold)
            assertEquals(999, Settings().chatUnreadPromptThreshold)

            // 存储层被写入越界值时，读取时仍钳制
            prefs.edit().putInt("chat_unread_prompt_threshold", -3).apply()
            assertEquals(1, Settings().chatUnreadPromptThreshold)
            prefs.edit().putInt("chat_unread_prompt_threshold", 9999).apply()
            assertEquals(999, Settings().chatUnreadPromptThreshold)

            // 本地备份导出与恢复
            settings.applyChatUnreadPromptThreshold(12)
            val encoded = encodeLocalBackupJson(
                LocalBackupBundle(
                    version = LocalBackupSchemaVersion,
                    exportedAt = 1_795_660_000_000L,
                    appVersion = "1.4.6",
                    settings = settings.exportBackup(),
                ),
            )
            val decoded = decodeLocalBackupJson(encoded)
            assertEquals(12, decoded.settings?.chatUnreadPromptThreshold)

            settings.applyChatUnreadPromptThreshold(1)
            assertEquals(1, settings.chatUnreadPromptThreshold)

            settings.applyBackup(decoded.settings!!)
            assertEquals(12, settings.chatUnreadPromptThreshold)
        } finally {
            val editor = prefs.edit()
            if (hadKey) editor.putInt("chat_unread_prompt_threshold", original)
            else editor.remove("chat_unread_prompt_threshold")
            editor.apply()
        }
    }
}
