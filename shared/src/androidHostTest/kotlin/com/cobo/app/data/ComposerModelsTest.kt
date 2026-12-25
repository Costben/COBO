package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ComposerModelsTest {
    @Test
    fun detectsMentionAtEmptyAndWithKeyword() {
        assertEquals(
            ComposerTrigger.Mention(0, 1, ""),
            detectComposerTrigger("@", 1),
        )
        assertEquals(
            ComposerTrigger.Mention(1, 2, ""),
            detectComposerTrigger("@@", 2),
        )
        assertEquals(
            ComposerTrigger.Mention(6, 9, "小王"),
            detectComposerTrigger("hello @小王", 9),
        )
        assertNull(detectComposerTrigger("hello @小王 ", 10))
    }

    @Test
    fun detectsTopicWithAndWithoutClosingHashAndClosesOnEvenHashes() {
        assertEquals(
            ComposerTrigger.Topic(0, 1, "", hasClosingHash = false),
            detectComposerTrigger("#", 1),
        )
        assertEquals(
            ComposerTrigger.Topic(0, 2, "", hasClosingHash = true),
            detectComposerTrigger("##", 1),
        )
        assertEquals(
            ComposerTrigger.Topic(0, 4, "原神", hasClosingHash = true),
            detectComposerTrigger("#原神#", 3),
        )
        assertNull(detectComposerTrigger("#原神# ", 5))
        assertEquals(
            ComposerTrigger.Mention(5, 8, "小明"),
            detectComposerTrigger("#原神# @小明", 8),
        )
    }

    @Test
    fun appliesMentionAndTopicReplacementCorrectly() {
        val mentionTrigger = detectComposerTrigger("hi @原", 5)!!
        assertEquals("hi @原神 ", applyComposerReplacement("hi @原", mentionTrigger, "原神").first)

        val topicTrigger = detectComposerTrigger("聊聊 #原#", 5)!!
        assertEquals("聊聊 #原神# ", applyComposerReplacement("聊聊 #原#", topicTrigger, "原神").first)
    }

    @Test
    fun parsesHotspotTopicsAndVisibilityCodes() {
        val root = JSONObject()
            .put("ok", 1)
            .put(
                "data",
                JSONArray()
                    .put(JSONObject().put("title", "#原神#").put("description", "讨论10万"))
                    .put(JSONObject().put("title", "原神").put("description", "重复"))
                    .put(JSONObject().put("content", "#星穹铁道#").put("category_name", "话题")),
            )
        val parsed = parseHotspotTopics(root)
        assertEquals(listOf("原神", "星穹铁道"), parsed.map { it.title })
        assertEquals(listOf(0, 10, 6, 2, 1), WeiboVisibility.entries.map { it.code })
    }

    @Test
    fun mapsStatusVisibilityToWeiboVisibilityAndBuildsListIdParts() {
        assertEquals(WeiboVisibility.Public, StatusVisibility(0, "公开").toWeiboVisibility())
        assertEquals(WeiboVisibility.Fans, StatusVisibility(10, "仅粉丝可见").toWeiboVisibility())
        assertEquals(WeiboVisibility.Circle, StatusVisibility(6, "仅好友可见").toWeiboVisibility())
        assertEquals(WeiboVisibility.CloseFriends, StatusVisibility(2, "密友可见").toWeiboVisibility())
        assertEquals(WeiboVisibility.Self, StatusVisibility(1, "仅自己可见").toWeiboVisibility())
        assertEquals(
            WeiboVisibility.Group(listId = "42", groupName = ""),
            StatusVisibility(3, "指定分组可见", listId = "42").toWeiboVisibility(),
        )
        assertEquals(
            WeiboVisibility.Public,
            StatusVisibility(3, "指定分组可见", listId = "").toWeiboVisibility(),
        )

        val groupParts = ContainerApi.buildPublishParts("hi", visible = 3, listId = "42")
        assertEquals("3", groupParts["visible"])
        assertEquals("42", groupParts["list_id"])

        val publicParts = ContainerApi.buildPublishParts("hi", visible = 0, listId = "42")
        assertEquals("0", publicParts["visible"])
        assertNull(publicParts["list_id"])

        val repostParts = ContainerApi.buildRepostParts("99", "fwd", visible = 3, listId = "77")
        assertEquals("3", repostParts["visible"])
        assertEquals("77", repostParts["list_id"])
    }

    @Test
    fun findsCompletedMentionRangesWhileSkippingActiveTrigger() {
        // Active typing at cursor -> not highlighted until picked or followed by delimiter.
        assertEquals(emptyList<IntRange>(), findComposerMentionRanges("hi @小王", cursor = 6))

        // After picking from @ list (adds trailing space) -> highlighted.
        val picked = "hi @小王 "
        assertEquals(listOf(3..5), findComposerMentionRanges(picked, cursor = picked.length))

        // Reposting a comment with //@author：body and multiple mentions.
        val repostText = "//@小红：看看 @小明 怎么样"
        assertEquals(listOf(2..4, 9..11), findComposerMentionRanges(repostText, cursor = repostText.length))
    }

    @Test
    fun buildsRepostInitialTextPreservingUpstreamRepostChain() {
        // C5: 转发他人转发时必须保留上游 `//@用户名:内容`，转发原博不预填，转发评论同步保留两级引用。
        val original = Status(
            id = "100",
            mid = "100",
            textHtml = "原博正文",
            user = User(id = "1", name = "原博主", avatar = ""),
            createdAt = "",
            source = "",
            reposts = 0,
            comments = 0,
            attitudes = 0,
        )
        assertEquals("", buildRepostInitialText(original))

        val reposted = Status(
            id = "200",
            mid = "200",
            textHtml = "笑死<img alt=\"[doge]\">//@路人甲:确实<a href=\"https://m.weibo.cn/status/200\">全文</a>",
            user = User(id = "2", name = "转发者B", avatar = ""),
            createdAt = "",
            source = "",
            reposts = 0,
            comments = 0,
            attitudes = 0,
            retweeted = original,
        )
        assertEquals("//@转发者B:笑死[doge]//@路人甲:确实", buildRepostInitialText(reposted))

        val silentRepost = reposted.copy(textHtml = "转发微博")
        assertEquals("//@转发者B:转发微博", buildRepostInitialText(silentRepost))

        val comment = Comment(
            id = "300",
            textHtml = "说得好<img alt=\"[赞]\">",
            user = User(id = "3", name = "评论者C", avatar = ""),
            createdAt = "",
            likes = 0,
        )
        assertEquals("//@评论者C:说得好[赞]", buildRepostInitialText(original, comment))
        assertEquals(
            "//@评论者C:说得好[赞]//@转发者B:笑死[doge]//@路人甲:确实",
            buildRepostInitialText(reposted, comment),
        )
    }

    @Test
    fun resolveListCommentButtonActionRespectsToggleAndGuards() {
        // C27: 默认关闭时始终维持原有跳转详情页评论区的行为。
        assertEquals(
            CommentButtonAction.OpenDetailComments,
            resolveListCommentButtonAction(
                directOpenComposer = false,
                readOnly = false,
                isGuest = false,
                statusId = "5001",
            ),
        )

        // 开启且状态合法时直接唤起评论输入框。
        assertEquals(
            CommentButtonAction.OpenComposer,
            resolveListCommentButtonAction(
                directOpenComposer = true,
                readOnly = false,
                isGuest = false,
                statusId = "5001",
            ),
        )

        // 只读、访客、已删除、禁评或缺失微博 ID 时仍遵循保护逻辑回退。
        assertEquals(
            CommentButtonAction.OpenDetailComments,
            resolveListCommentButtonAction(
                directOpenComposer = true,
                readOnly = true,
                isGuest = false,
                statusId = "5001",
            ),
        )
        assertEquals(
            CommentButtonAction.OpenDetailComments,
            resolveListCommentButtonAction(
                directOpenComposer = true,
                readOnly = false,
                isGuest = true,
                statusId = "5001",
            ),
        )
        assertEquals(
            CommentButtonAction.OpenDetailComments,
            resolveListCommentButtonAction(
                directOpenComposer = true,
                readOnly = false,
                isGuest = false,
                statusId = "   ",
            ),
        )
        assertEquals(
            CommentButtonAction.OpenDetailComments,
            resolveListCommentButtonAction(
                directOpenComposer = true,
                readOnly = false,
                isGuest = false,
                statusId = "5001",
                isDeleted = true,
            ),
        )
        assertEquals(
            CommentButtonAction.OpenDetailComments,
            resolveListCommentButtonAction(
                directOpenComposer = true,
                readOnly = false,
                isGuest = false,
                statusId = "5001",
                commentsDisabled = true,
            ),
        )
    }
}
