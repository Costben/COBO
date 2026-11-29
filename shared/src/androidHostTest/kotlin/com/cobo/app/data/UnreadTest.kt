package com.cobo.app.data

import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnreadTest {

    @Test
    fun parsesContainerUnreadCountAndSubtractsCommonComments() {
        val root = JSONObject(
            """
            {
              "all_cmt": 7,
              "common_cmt": 3,
              "mention_status": 2,
              "mention_cmt": 1,
              "attitude": 5,
              "dm_single": 4,
              "follower": 9,
              "msgbox": 2,
              "status_home": 12
            }
            """.trimIndent(),
        )
        val parsed = parseUnreadState(root, nowMs = 12345L)
        assertEquals(4, parsed.comment)
        assertEquals(2, parsed.mentionStatus)
        assertEquals(1, parsed.mentionComment)
        assertEquals(5, parsed.attitude)
        assertEquals(4, parsed.dmSingle)
        assertEquals(9, parsed.follower)
        assertEquals(2, parsed.msgBox)
        assertEquals(12, parsed.statusHome)
        assertEquals(12, parsed.notificationTotal)
        assertEquals(16, parsed.messagesBadgeTotal)
        assertEquals(12345L, parsed.updatedAtMs)
    }

    @Test
    fun fallsBackToCmtAndClampsNegativeDifference() {
        val fallbackRoot = JSONObject(
            """
            {
              "data": {
                "cmt": 3,
                "dm": 2,
                "attitude": 1
              }
            }
            """.trimIndent(),
        )
        val fallback = parseUnreadState(fallbackRoot, nowMs = 1L)
        assertEquals(3, fallback.comment)
        assertEquals(2, fallback.dmSingle)
        assertEquals(1, fallback.attitude)

        val negativeRoot = JSONObject("""{"all_cmt": 1, "common_cmt": 4}""")
        val clamped = parseUnreadState(negativeRoot, nowMs = 2L)
        assertEquals(0, clamped.comment)
    }

    @Test
    fun parsesRmApiRemindUnreadCountResponse() {
        val rmApiRoot = JSONObject(
            """
            {
              "status": 0,
              "follower": 1,
              "cmt": 2,
              "dm": 3,
              "mention_status": 4,
              "mention_cmt": 5,
              "attitude": 6,
              "msgbox": 1
            }
            """.trimIndent(),
        )
        val parsed = parseUnreadState(rmApiRoot, nowMs = 54321L)
        assertEquals(2, parsed.comment)
        assertEquals(4, parsed.mentionStatus)
        assertEquals(5, parsed.mentionComment)
        assertEquals(6, parsed.attitude)
        assertEquals(3, parsed.dmSingle)
        assertEquals(1, parsed.follower)
        assertEquals(1, parsed.msgBox)
        assertEquals(0, parsed.statusHome)
        assertEquals(17, parsed.notificationTotal)
        assertEquals(20, parsed.messagesBadgeTotal)
        assertEquals(54321L, parsed.updatedAtMs)
    }

    @Test
    fun computesNotificationDeltasAndRespectsBaselineAndToggles() {
        val current = UnreadState(
            comment = 3,
            mentionStatus = 1,
            mentionComment = 2,
            attitude = 4,
            dmSingle = 1,
        )
        // 首次建立基线时默认不轰炸旧未读
        assertTrue(
            computeUnreadNotificationAlerts(
                previous = null,
                current = current,
                toggle = UnreadNotificationToggle(),
                notifyOnMissingBaseline = false,
            ).isEmpty(),
        )

        val previous = UnreadState(
            comment = 3,
            mentionStatus = 2,
            mentionComment = 1,
            attitude = 4,
            dmSingle = 0,
        )
        val alerts = computeUnreadNotificationAlerts(
            previous = previous,
            current = current,
            toggle = UnreadNotificationToggle(
                comment = true,
                mention = true,
                like = false,
                dm = true,
            ),
        )
        assertEquals(2, alerts.size)
        assertEquals(UnreadNotifyKind.MentionComment, alerts[0].kind)
        assertEquals(1, alerts[0].delta)
        assertEquals(2, alerts[0].newCount)
        assertEquals(UnreadNotifyKind.Dm, alerts[1].kind)
        assertEquals(1, alerts[1].delta)
    }

    @Test
    fun clearsTabCountsAndRoundTripsJson() {
        val state = UnreadState(
            comment = 4,
            mentionStatus = 2,
            mentionComment = 1,
            attitude = 6,
            dmSingle = 3,
            updatedAtMs = 999L,
        )
        val clearedComment = state.clearing(NotificationTab.Comment)
        assertEquals(0, clearedComment.comment)
        assertEquals(2, clearedComment.mentionStatus)
        assertEquals("cmt", unreadClearTypeFor(NotificationTab.Comment))
        assertEquals("attitude", unreadClearTypeFor(NotificationTab.Like))
        assertEquals(null, unreadClearTypeFor(NotificationTab.SentComment))
        assertEquals(3, state.countFor(NotificationTab.DirectMessage))
        assertEquals(0, state.clearing(NotificationTab.DirectMessage).dmSingle)
        assertEquals("dm", unreadClearTypeFor(NotificationTab.DirectMessage))
        assertEquals(5, NotificationTab.standardTabs.size)
        assertFalse(NotificationTab.DirectMessage in NotificationTab.standardTabs)
        assertEquals(6, NotificationTab.embeddedTabs.size)
        assertEquals(NotificationTab.DirectMessage, NotificationTab.embeddedTabs.last())

        val decoded = UnreadState.fromJson(state.toJson())
        assertEquals(state, decoded)
    }

    @Test
    fun firstUnreadTabMatchesBottomBarNavigationTarget() {
        assertEquals(
            NotificationTab.Like,
            UnreadState(attitude = 1).firstUnreadTab(),
        )
        assertEquals(
            NotificationTab.Comment,
            UnreadState(comment = 2, dmSingle = 1).firstUnreadTab(),
        )
        assertEquals(
            NotificationTab.DirectMessage,
            UnreadState(dmSingle = 1).firstUnreadTab(),
        )
        assertEquals(null, UnreadState().firstUnreadTab())
    }
}
