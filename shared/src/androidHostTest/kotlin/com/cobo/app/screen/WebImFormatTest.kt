package com.cobo.app.screen

import com.cobo.app.data.ChatMessage
import com.cobo.app.data.MessageItem
import com.cobo.app.data.User
import com.cobo.app.data.extractChatPictureInfos
import com.cobo.app.data.extractChatUrlObjects
import com.cobo.app.data.parseGroupDetailInfo
import com.cobo.app.data.parseWebImChatPage
import com.cobo.app.data.parseWebImContacts
import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebImFormatTest {

    @Test
    fun parsesWeiboImAndLegacyQuotes() {
        val weiboIm = buildChatQuoteText("阿夏", "明天一起去看展", "好呀，几点见")
        val parsedNew = parseChatQuote(weiboIm)
        assertNotNull(parsedNew)
        assertEquals("阿夏", parsedNew?.name)
        assertEquals("明天一起去看展", parsedNew?.snippet)
        assertEquals("好呀，几点见", parsedNew?.reply)

        val legacy = "「小林：记得带书」\n$ChatQuoteDivider\n收到！"
        val parsedLegacy = parseChatQuote(legacy)
        assertNotNull(parsedLegacy)
        assertEquals("小林", parsedLegacy?.name)
        assertEquals("记得带书", parsedLegacy?.snippet)
        assertEquals("收到！", parsedLegacy?.reply)
    }

    @Test
    fun quoteTargetPrefersExactIdEvenWithDuplicateText() {
        val messages = listOf(
            ChatMessage(id = "300", text = "赞同", senderId = "u1", recipientId = "g1", createdAt = ""),
            ChatMessage(id = "200", text = "收到", senderId = "u2", recipientId = "g1", createdAt = ""),
            ChatMessage(id = "100", text = "收到", senderId = "u2", recipientId = "g1", createdAt = ""),
        )
        val idx = chatQuoteTargetIndex(
            quote = ChatQuote(name = "阿夏", snippet = "收到", reply = "好的", id = "100"),
            messages = messages,
            nameOf = { if (it.senderId == "u2") "阿夏" else "小林" },
            fromIndex = 0,
        )
        assertEquals(2, idx)
    }

    @Test
    fun parsesWebImContactsMetadataAndNotices() {
        val raw = JSONArray().put(
            JSONObject()
                .put("is_top", true)
                .put("unread_count", 3)
                .put("bulletin", JSONObject().put("content", "欢迎加入读书会"))
                .put(
                    "user",
                    JSONObject()
                        .put("id", "9001")
                        .put("name", "河湾读书会")
                        .put("type", 2)
                        .put("member_count", 42)
                        .put("remindSetting", 1),
                )
                .put(
                    "message",
                    JSONObject()
                        .put("mid", "5001")
                        .put("text", "下一场讨论周六")
                        .put("sender_screen_name", "阿夏")
                        .put("group_chat_xinfo", JSONObject().put("at", 1)),
                )
                .put(
                    "significant_msgs",
                    JSONArray().put(
                        JSONObject().put("gid", "9001").put("mid", "5001").put("title", "【特别提醒】"),
                    ),
                ),
        )
        val item = parseWebImContacts(raw).single()
        assertTrue(item.isGroup)
        assertTrue(item.isTop)
        assertTrue(item.isMuted)
        assertTrue(item.hasMention)
        assertEquals(42, item.memberCount)
        assertEquals("欢迎加入读书会", item.bulletin)
        assertEquals("阿夏", item.senderName)
        assertEquals("特别提醒", item.groupNotice)
        assertEquals(3, item.unread)
    }

    @Test
    fun parsesWebImGroupReactionsQuotesAndNoticeVsRecall() {
        val root = JSONObject()
            .put("last_read_mid", "1001")
            .put(
                "significant_msgs",
                JSONArray().put(
                    JSONObject().put("gid", "9001").put("mid", "1002").put("title", "[红包通知]"),
                ),
            )
            .put(
                "messages",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("mid", "1000")
                            .put("type", 344)
                            .put("sub_type", 101)
                            .put("recall_status", 0)
                            .put("content", "涉及资金问题请务必提高警惕"),
                    )
                    .put(
                        JSONObject()
                            .put("mid", "1001")
                            .put("type", 344)
                            .put("recall_status", 1)
                            .put("content", "阿夏撤回了一条消息"),
                    )
                    .put(
                        JSONObject()
                            .put("mid", "1002")
                            .put("content", "回复你了")
                            .put("from_user", JSONObject().put("id", "u2").put("screen_name", "阿夏"))
                            .put("group_chat_xinfo", JSONObject().put("at", 1).put("source_mid", "1000"))
                            .put(
                                "attitude_info",
                                JSONObject().put(
                                    "attitudes",
                                    JSONArray().put(
                                        JSONObject().put("name", "good").put("count", 5).put("selected", 1),
                                    ),
                                ),
                            ),
                    ),
            )
        val page = parseWebImChatPage(root, root.optJSONArray("messages")!!, isGroup = true, conversationId = "9001")
        assertEquals("1001", page.lastReadMid)
        assertEquals(listOf("1002", "1001", "1000"), page.messages.map { it.id })

        val reply = page.messages[0]
        assertEquals("1000", reply.quoteId)
        assertTrue(reply.isMentioned)
        assertEquals("红包通知", reply.groupNotice)
        assertEquals(1, reply.reactions.size)
        assertEquals("good", reply.reactions[0].name)
        assertEquals(5, reply.reactions[0].count)
        assertTrue(reply.reactions[0].selected)

        val recalled = page.messages[1]
        assertTrue(recalled.isRecalled)
        assertTrue(recalled.isCenteredNotice)

        val safetyTip = page.messages[2]
        assertFalse(safetyTip.isRecalled)
        assertTrue(safetyTip.isNotice)
    }

    @Test
    fun filtersAndSortsPinnedConversationsFirst() {
        val dmRead = MessageItem("1", "hi", "", User("u1", "小林", ""), unread = 0, scheme = "/message/chat?uid=u1")
        val groupUnread = MessageItem("2", "周六见", "", User("g1", "读书会", ""), unread = 2, scheme = "/message/chat?gid=g1", gid = "g1", senderName = "阿夏")
        val dmPinned = MessageItem("3", "置顶消息", "", User("u2", "重要联系人", ""), unread = 0, scheme = "/message/chat?uid=u2", isTop = true)
        val items = listOf(dmRead, groupUnread, dmPinned)

        assertEquals(listOf("3", "1", "2"), filterConversations(items, ConversationFilter.All, "").map { it.id })
        assertEquals(listOf("2"), filterConversations(items, ConversationFilter.Unread, "").map { it.id })
        assertEquals(listOf("2"), filterConversations(items, ConversationFilter.Group, "").map { it.id })
        assertEquals(listOf("3", "1"), filterConversations(items, ConversationFilter.Direct, "").map { it.id })
        assertEquals(listOf("2"), filterConversations(items, ConversationFilter.All, "阿夏").map { it.id })
    }

    @Test
    fun dedupesUnreadGroupAcrossTabSwitchesWhenLastMessageIdChanges() {
        val oldGroup = MessageItem("1001", "旧消息", "", User("g1", "读书会", ""), unread = 1, scheme = "/message/chat?gid=g1", gid = "g1")
        val dm = MessageItem("2001", "hi", "", User("u1", "小林", ""), unread = 0, scheme = "/message/chat?uid=u1")
        val newGroup = MessageItem("1002", "新消息", "", User("g1", "读书会", ""), unread = 2, scheme = "/message/chat?gid=g1", gid = "g1")

        // Also verifies stale duplicated cache entries are collapsed cleanly.
        val merged = mergeRefreshedConversations(
            current = listOf(oldGroup, oldGroup.copy(id = "1000"), dm),
            fresh = listOf(newGroup, dm),
        )
        assertEquals(2, merged.size)
        assertEquals(listOf("1002", "2001"), merged.map { it.id })
        assertEquals(2, merged.sumOf { it.unread })
    }

    @Test
    fun parsesGroupDetailRolesGenderAndSettingTypes() {
        val root = JSONObject()
            .put("id", "9001")
            .put("no", "92381857")
            .put("name", "河湾读书会")
            .put("summary", "每周共读")
            .put("affi_topic", JSONObject().put("title", "读书会超话"))
            .put("owner", "u_owner")
            .put("admins", JSONArray().put("u_admin"))
            .put("member_count", 5)
            .put("max_member", 200)
            .put("validate_type", 4)
            .put("user_custom_msg_setting", "2,5")
            .put(
                "member_infos",
                JSONArray()
                    .put(JSONObject().put("uid", "u_m1").put("screen_name", "小林").put("gender", "m"))
                    .put(JSONObject().put("uid", "u_admin").put("screen_name", "阿夏").put("gender", "f"))
                    .put(JSONObject().put("uid", "u_owner").put("screen_name", "群主大大").put("sex", "2"))
                    .put(JSONObject().put("uid", "u_unknown").put("screen_name", "路人").put("gender", "")),
            )
        val info = parseGroupDetailInfo(root, gid = "9001", ownUid = "u_owner")
        assertEquals(listOf("u_owner", "u_admin", "u_m1", "u_unknown"), info.members.map { it.id })
        assertEquals(1, info.maleCount)
        assertEquals(2, info.femaleCount)
        assertEquals(1, info.unknownGenderCount)
        assertTrue(info.membersTruncated)
        assertEquals(200, info.maxMemberCount)
        assertEquals("92381857", info.shortNo)
        assertEquals("每周共读", info.description)
        assertEquals("读书会超话", info.linkedTopic)
        assertTrue("2" in info.availableSettingTypes)
        assertTrue("5" in info.availableSettingTypes)
        assertTrue("6" in info.availableSettingTypes)

        val animatedEmojiMsg = ChatMessage.fromClient(
            JSONObject()
                .put("mid", "777")
                .put("media_type", 15)
                .put("content", "[动画表情]")
                .put(
                    "pic_infos",
                    JSONArray().put(
                        JSONObject()
                            .put("pid", "009testgif")
                            .put("thumbnail_pic", "http://wx4.sinaimg.cn/orj100/009testgif.gif")
                            .put("original_pic", "http://wx4.sinaimg.cn/large/009testgif.gif"),
                    ),
                ),
        )
        assertNotNull(animatedEmojiMsg)
        assertTrue(animatedEmojiMsg!!.isImage)
        assertEquals("https://wx4.sinaimg.cn/large/009testgif.gif", animatedEmojiMsg.imageUrl)
    }

    @Test
    fun extractsChatPicturesCollectionPidAndLinkCards() {
        val pics = JSONArray().put(
            JSONObject()
                .put("pid", "006abc123")
                .put("thumbnail_pic", "http://wx1.sinaimg.cn/orj360/006abc123.jpg")
                .put("original_pic", "http://wx1.sinaimg.cn/large/006abc123.jpg"),
        )
        val (large, thumb, pid) = extractChatPictureInfos(pics)
        assertEquals("https://wx1.sinaimg.cn/large/006abc123.jpg", large)
        assertEquals("https://wx1.sinaimg.cn/orj360/006abc123.jpg", thumb)
        assertEquals("006abc123", pid)

        val urlObjects = JSONArray()
            .put(
                JSONObject().put(
                    "object",
                    JSONObject()
                        .put("object_type", "collection")
                        .put("object", JSONObject().put("pic_ids", JSONArray().put("pid_from_shortlink"))),
                ),
            )
            .put(
                JSONObject()
                    .put("url_ori", "http://t.cn/A6test")
                    .put(
                        "status",
                        JSONObject()
                            .put("text", "分享一条微博正文")
                            .put("user", JSONObject().put("screen_name", "博主A"))
                            .put("thumbnail_pic", "http://wx2.sinaimg.cn/thumb150/x.jpg"),
                    ),
            )
        val (collectionPid, cards) = extractChatUrlObjects(urlObjects, "http://t.cn/A6test")
        assertEquals("pid_from_shortlink", collectionPid)
        assertEquals(1, cards.size)
        assertEquals("博主A", cards[0].title)
        assertEquals("https://wx2.sinaimg.cn/thumb150/x.jpg", cards[0].imageUrl)
        assertEquals("http://t.cn/A6test", cards[0].sourceText)
    }

    @Test
    fun buildsRichChatHtmlWithEmoticonsMentionsAndVerbatimShortLinks() {
        val known = mapOf(
            "12345" to User(id = "12345", name = "小明", avatar = ""),
        )
        val html = buildChatRichHtml(
            "[/ee809b.png] @小明你好 @陌生人 @全体成员 http://t.cn/A6XyZ。",
            knownUsers = known,
        )
        assertTrue(html.contains("<img src=\"https://img.t.sinajs.cn/t4/appstyle/expression/emimage/ee809b.png\" alt=\"[表情]\" />"))
        assertTrue(html.contains("<a href=\"https://weibo.com/u/12345\">@小明</a>你好"))
        assertTrue(html.contains("<a href=\"https://weibo.com/n/%E9%99%8C%E7%94%9F%E4%BA%BA\">@陌生人</a>"))
        assertTrue(html.contains("@全体成员"))
        assertFalse(html.contains(">@全体成员</a>"))
        assertTrue(html.contains("<a href=\"http://t.cn/A6XyZ\">http://t.cn/A6XyZ</a>。"))

        val alreadyHtml = """<a href="https://weibo.com/u/9">@已有</a> [/aa11.png]"""
        val decorated = buildChatRichHtml(alreadyHtml, knownUsers = known)
        assertTrue(decorated.startsWith("""<a href="https://weibo.com/u/9">@已有</a> """))
        assertTrue(decorated.contains("emimage/aa11.png"))
    }
}
