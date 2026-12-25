package com.cobo.app.data

import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationsParseTest {

    @Test
    fun parsesAtWeiboMentionsAndCursor() {
        val root = JSONObject(
            """
            {
              "ok": 1,
              "data": {
                "next_cursor": 998877,
                "statuses": [
                  {
                    "idstr": "5001",
                    "mid": "5001",
                    "text": "@测试号 你好",
                    "created_at": "Wed Nov 19 19:00:00 +0800 2026",
                    "user": {"id": 101, "screen_name": "张三"}
                  }
                ]
              }
            }
            """.trimIndent(),
        )

        val page = parseDesktopNotifications(root, NotificationTab.AtWeibo)
        assertEquals(1, page.statuses.size)
        assertEquals("5001", page.statuses[0].id)
        assertEquals("张三", page.statuses[0].user?.name)
        assertEquals("998877", page.nextCursor)
    }

    @Test
    fun parsesCommentsAndReplyContext() {
        val root = JSONObject(
            """
            {
              "ok": 1,
              "data": {
                "next_cursor": 0,
                "comments": [
                  {
                    "idstr": "7001",
                    "text": "我也觉得",
                    "created_at": "Wed Nov 19 19:01:00 +0800 2026",
                    "user": {"id": 202, "screen_name": "李四"},
                    "reply_comment": {
                      "idstr": "6999",
                      "text": "原评论内容",
                      "user": {"id": 100, "screen_name": "我自己"}
                    },
                    "status": {
                      "idstr": "4001",
                      "mid": "4001",
                      "text": "主贴正文",
                      "user": {"id": 300, "screen_name": "博主A"}
                    }
                  }
                ]
              }
            }
            """.trimIndent(),
        )

        val page = parseDesktopNotifications(root, NotificationTab.Comment)
        assertEquals(1, page.notifications.size)
        val item = page.notifications[0]
        assertEquals("回复了你的评论", item.actionLabel)
        assertEquals("我也觉得", item.textHtml)
        assertEquals("原评论内容", item.replyTextHtml)
        assertEquals("我自己", item.replyUserName)
        assertEquals("4001", item.targetStatus?.id)
        assertEquals("7001", item.commentId)
        assertEquals("6999", item.rootCommentId)
        assertNull(page.nextCursor)
    }

    @Test
    fun parsesRootCommentIdWithPriorityAndFiltersStatusOrSelfIds() {
        val root = JSONObject(
            """
            {
              "ok": 1,
              "data": {
                "comments": [
                  {
                    "idstr": "7101",
                    "rootidstr": "6100",
                    "text": "楼中楼回复",
                    "user": {"id": 202, "screen_name": "李四"},
                    "reply_comment": {
                      "idstr": "6105",
                      "rootidstr": "6100",
                      "text": "被回复的子评论",
                      "user": {"id": 100, "screen_name": "我自己"}
                    },
                    "status": {"idstr": "4001", "mid": "4001", "text": "主贴"}
                  },
                  {
                    "idstr": "7102",
                    "rootidstr": "4002",
                    "text": "顶层评论但 rootid 指向原微博",
                    "user": {"id": 203, "screen_name": "王五"},
                    "status": {"idstr": "4002", "mid": "4002", "text": "主贴"}
                  },
                  {
                    "idstr": "7103",
                    "rootidstr": "7103",
                    "text": "顶层评论且 rootid 指向自己",
                    "user": {"id": 204, "screen_name": "赵六"},
                    "status": {"idstr": "4003", "mid": "4003", "text": "主贴"}
                  },
                  {
                    "idstr": "7104",
                    "rootidstr": "0",
                    "text": "缺少顶层 rootid 但 reply_comment 带有 rootid",
                    "user": {"id": 205, "screen_name": "周七"},
                    "reply_comment": {
                      "idstr": "6205",
                      "rootidstr": "6200",
                      "text": "子评论"
                    },
                    "status": {"idstr": "4004", "mid": "4004", "text": "主贴"}
                  }
                ]
              }
            }
            """.trimIndent(),
        )
        val items = parseDesktopNotifications(root, NotificationTab.Comment).notifications
        assertEquals(4, items.size)
        assertEquals("6100", items[0].rootCommentId)
        assertEquals("", items[1].rootCommentId)
        assertEquals("", items[2].rootCommentId)
        assertEquals("6200", items[3].rootCommentId)
    }

    @Test
    fun parsesRootCommentIdForLikedSubReplyComment() {
        val root = JSONObject(
            """
            {
              "ok": 1,
              "data": {
                "attitudes": [
                  {
                    "idstr": "8201",
                    "user": {"id": 206, "screen_name": "吴八"},
                    "comment": {
                      "idStr": "7202",
                      "rootidstr": "7200",
                      "text": "我的子回复",
                      "status": {"idstr": "4201", "mid": "4201", "text": "原微博"}
                    }
                  }
                ]
              }
            }
            """.trimIndent(),
        )
        val item = parseDesktopNotifications(root, NotificationTab.Like).notifications.single()
        assertEquals("7202", item.commentId)
        assertEquals("7200", item.rootCommentId)
    }

    @Test
    fun parsesLikeForCommentAndStatus() {
        val root = JSONObject(
            """
            {
              "ok": 1,
              "data": {
                "next_cursor": 12345,
                "attitudes": [
                  {
                    "idstr": "8001",
                    "created_at": "Wed Nov 19 19:02:00 +0800 2026",
                    "user": {"id": 203, "screen_name": "王五"},
                    "comment": {
                      "idstr": "7002",
                      "text": "我写的评论",
                      "user": {"id": 100, "screen_name": "我自己"},
                      "status": {
                        "idstr": "4002",
                        "mid": "4002",
                        "text": "原微博内容"
                      }
                    }
                  },
                  {
                    "idstr": "8002",
                    "created_at": "Wed Nov 19 19:03:00 +0800 2026",
                    "user": {"id": 204, "screen_name": "赵六"},
                    "status": {
                      "idstr": "4003",
                      "mid": "4003",
                      "text": "我发的微博"
                    }
                  }
                ]
              }
            }
            """.trimIndent(),
        )

        val page = parseDesktopNotifications(root, NotificationTab.Like)
        assertEquals(2, page.notifications.size)
        assertEquals("赞了你的评论", page.notifications[0].actionLabel)
        assertEquals("我写的评论", page.notifications[0].replyTextHtml)
        assertEquals("4002", page.notifications[0].targetStatus?.id)
        assertEquals("赞了你的微博", page.notifications[1].actionLabel)
        assertEquals("4003", page.notifications[1].targetStatus?.id)
        assertEquals("12345", page.nextCursor)
    }

    @Test
    fun parsesCommentLikeWithImageOrDeletedFallbackAndStringCursor() {
        // C4: 收到的赞需覆盖桌面端 ajax/message/attitudes 中的评论被赞（含仅配图/已删除评论）与字符串游标。
        val root = JSONObject(
            """
            {
              "ok": 1,
              "data": {
                "next_cursor": 9007199254740993,
                "next_cursor_str": "9007199254740993",
                "attitudes": [
                  {
                    "idStr": "8101",
                    "created_at": "Wed Nov 19 19:04:00 +0800 2026",
                    "user": {"id": 205, "screen_name": "周七"},
                    "comment": {
                      "idStr": "7101",
                      "text": "",
                      "pic": {"url": "https://wx1.sinaimg.cn/orj360/abc.jpg"},
                      "user": {"id": 100, "screen_name": "我自己"},
                      "status": {
                        "idstr": "4101",
                        "mid": "4101",
                        "text": "原微博"
                      }
                    }
                  },
                  {
                    "idstr": "8102",
                    "created_at": "Wed Nov 19 19:05:00 +0800 2026",
                    "user": {"id": 206, "screen_name": "吴八"},
                    "comment": {
                      "idstr": "7102",
                      "text": "",
                      "deleted": true,
                      "user": {"id": 100, "screen_name": "我自己"}
                    }
                  }
                ]
              }
            }
            """.trimIndent(),
        )

        val page = parseDesktopNotifications(root, NotificationTab.Like)
        assertEquals(2, page.notifications.size)
        assertEquals("8101", page.notifications[0].id)
        assertEquals("7101", page.notifications[0].commentId)
        assertEquals("赞了你的评论", page.notifications[0].actionLabel)
        assertEquals("[图片]", page.notifications[0].replyTextHtml)
        assertEquals("4101", page.notifications[0].targetStatus?.id)
        assertEquals("（评论已删除）", page.notifications[1].replyTextHtml)
        assertEquals("9007199254740993", page.nextCursor)
    }
}
