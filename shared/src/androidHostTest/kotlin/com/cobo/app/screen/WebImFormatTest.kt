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
        assertEquals("https://wx1.sinaimg.cn/large/006abc123.jpg", thumb)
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

    @Test
    fun parsesFlexibleQuoteFormatsAndResolvesMissingOriginalFromMessages() {
        // C1: 兼容不同分隔线长度、尾随空格、空行、换行引用与无括号「引用+分隔线」格式。
        val spacedTrailing = "「@阿夏：明天一起去看展」 \r\n\r\n- - - - - - - - - - - - - - - \r\n好呀"
        val p1 = parseChatQuote(spacedTrailing)
        assertNotNull(p1)
        assertEquals("阿夏", p1?.name)
        assertEquals("明天一起去看展", p1?.snippet)
        assertEquals("好呀", p1?.reply)

        val solidDivider = "「@小林：第一行\n第二行」\n---------------\n收到！"
        val p2 = parseChatQuote(solidDivider)
        assertNotNull(p2)
        assertEquals("小林", p2?.name)
        assertEquals("第一行 第二行", p2?.snippet)
        assertEquals("收到！", p2?.reply)

        val unbracketed = "原来的消息内容\n$ChatQuoteDivider\n这是回复"
        val p3 = parseChatQuote(unbracketed)
        assertNotNull(p3)
        assertEquals("", p3?.name)
        assertEquals("原来的消息内容", p3?.snippet)
        assertEquals("这是回复", p3?.reply)

        val msgWithStringAnnotations = ChatMessage.fromClient(
            JSONObject()
                .put("mid", "200")
                .put("content", "「@阿夏：你好」\n$ChatQuoteDivider\n收到")
                .put("annotations", """{"source_msg_id":"100"}"""),
        )!!
        assertEquals("100", msgWithStringAnnotations.quoteId)

        val original = ChatMessage(id = "100", text = "你好呀世界", senderId = "u2", recipientId = "g1", createdAt = "")
        val resolved = resolveChatQuote(
            message = msgWithStringAnnotations,
            rawPlainText = "「@阿夏：你好」\n$ChatQuoteDivider\n收到",
            lookupMessageById = { if (it == "100") original else null },
            nameOf = { if (it.senderId == "u2") "阿夏" else "我" },
        )
        assertNotNull(resolved)
        assertEquals("收到", resolved?.reply)
        assertEquals("阿夏", resolved?.name)
        assertEquals("你好", resolved?.snippet)
    }

    @Test
    fun extractsChatVideosFromAttachInfoAndUrlObjects() {
        val fromAttach = ChatMessage.fromClient(
            JSONObject()
                .put("mid", "801")
                .put("media_type", 4)
                .put("text", "[视频]")
                .put(
                    "attachinfo",
                    JSONArray().put(
                        JSONObject()
                            .put("fid", "fid_video_1")
                            .put("thumbnail_240", "http://wx1.sinaimg.cn/thumb/cover.jpg"),
                    ),
                ),
        )!!
        assertTrue(fromAttach.isVideo)
        assertEquals("https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=fid_video_1", fromAttach.videoUrl)
        assertEquals("https://wx1.sinaimg.cn/thumb/cover.jpg", fromAttach.videoCover)
        assertEquals("https://api.weibo.com/chat/", defaultRefererFor(fromAttach.videoUrl))
        assertTrue(isDirectVideoStream(fromAttach.videoUrl))

        val fromUrlObject = ChatMessage.fromClient(
            JSONObject()
                .put("mid", "802")
                .put("media_type", 0)
                .put("content", "分享了一个视频")
                .put(
                    "url_objects",
                    JSONArray().put(
                        JSONObject().put(
                            "object",
                            JSONObject()
                                .put("object_type", "video")
                                .put("object_id", "1034:abc123def456")
                                .put(
                                    "object",
                                    JSONObject()
                                        .put("stream", JSONObject().put("hd_url", "//f.video.weibocdn.com/o0/test.mp4"))
                                        .put("image", JSONObject().put("url", "http://wx2.sinaimg.cn/large/vcover.jpg")),
                                ),
                        ),
                    ),
                ),
        )!!
        assertTrue(fromUrlObject.isVideo)
        assertEquals("https://f.video.weibocdn.com/o0/test.mp4", fromUrlObject.videoUrl)
        assertEquals("1034:abc123def456", fromUrlObject.videoFid)
        assertEquals("https://wx2.sinaimg.cn/large/vcover.jpg", fromUrlObject.videoCover)
        assertTrue(fromUrlObject.linkCards.isEmpty())
    }

    @Test
    fun formatsIpRegionAndDmShareText() {
        assertEquals("发布于 广东", com.cobo.app.data.formatIpRegionLabel("广东"))
        assertEquals("发布于 陕西", com.cobo.app.data.formatIpRegionLabel("发布于 陕西"))
        assertEquals("来自上海", com.cobo.app.data.formatIpRegionLabel("来自上海"))

        val commentWithIp = com.cobo.app.data.Comment.from(
            JSONObject().put("id", "c1").put("text", "不错").put("source", "来自北京"),
        )!!
        assertEquals("北京", commentWithIp.region)

        val commentWithBareIp = com.cobo.app.data.Comment.from(
            JSONObject().put("id", "c1b").put("text", "不错").put("source", "黑龙江"),
        )!!
        assertEquals("黑龙江", commentWithBareIp.region)

        val commentWithDevice = com.cobo.app.data.Comment.from(
            JSONObject().put("id", "c2").put("text", "不错").put("source", "微博网页版"),
        )!!
        assertEquals("", commentWithDevice.region)

        val status = com.cobo.app.data.Status(
            id = "123",
            mid = "123",
            textHtml = "今天的晚霞真好看",
            createdAt = "",
            source = "",
            user = User("u1", "阿夏", ""),
        )
        val dmText = com.cobo.app.ui.components.buildStatusDmShareText(
            status = status,
            shareUrl = "https://m.weibo.cn/status/123",
            note = "快看",
        )
        assertEquals("快看\n@阿夏：今天的晚霞真好看\nhttps://m.weibo.cn/status/123", dmText)
    }

    @Test
    fun parsesHiddenStatusMoreMenuItems() {
        assertTrue(com.cobo.app.data.parseHiddenStatusMoreMenuItems(null).isEmpty())
        assertTrue(com.cobo.app.data.parseHiddenStatusMoreMenuItems("   ").isEmpty())
        val parsed = com.cobo.app.data.parseHiddenStatusMoreMenuItems("share_card, unknown, report, copy_link")
        assertEquals(
            setOf(
                com.cobo.app.data.StatusMoreMenuItem.ShareCard,
                com.cobo.app.data.StatusMoreMenuItem.Report,
                com.cobo.app.data.StatusMoreMenuItem.CopyLink,
            ),
            parsed,
        )
    }

    // C31: 验证微博菜单自定义顺序解析（去重、跳过未知项、补齐未列出枚举项）
    @Test
    fun parsesAndNormalizesStatusMoreMenuOrder() {
        val defaults = com.cobo.app.data.StatusMoreMenuItem.DefaultOrder
        assertEquals(defaults, com.cobo.app.data.parseStatusMoreMenuOrder(null))
        assertEquals(defaults, com.cobo.app.data.parseStatusMoreMenuOrder("  "))

        val parsed = com.cobo.app.data.parseStatusMoreMenuOrder("copy_text, unknown, delete, copy_text, share_link")
        assertEquals(com.cobo.app.data.StatusMoreMenuItem.CopyText, parsed[0])
        assertEquals(com.cobo.app.data.StatusMoreMenuItem.Delete, parsed[1])
        assertEquals(com.cobo.app.data.StatusMoreMenuItem.ShareLink, parsed[2])
        assertEquals(defaults.size, parsed.size)
        assertEquals(defaults.toSet(), parsed.toSet())
    }

    @Test
    fun prefersSharpChatImagePreviewUrls() {
        val (large, preview, pid) = com.cobo.app.data.extractChatPictureInfos(
            JSONArray().put(
                JSONObject()
                    .put("pid", "006abc123")
                    .put("thumbnail_pic", "http://wx1.sinaimg.cn/thumbnail/006abc123.jpg")
                    .put("bmiddle_pic", "http://wx1.sinaimg.cn/bmiddle/006abc123.jpg")
                    .put("original_pic", "http://wx1.sinaimg.cn/large/006abc123.jpg"),
            ),
        )
        assertEquals("https://wx1.sinaimg.cn/large/006abc123.jpg", large)
        assertEquals("https://wx1.sinaimg.cn/bmiddle/006abc123.jpg", preview)
        assertEquals("006abc123", pid)

        val msg = ChatMessage.fromClient(
            JSONObject()
                .put("mid", "901")
                .put("media_type", 1)
                .put("fids", JSONArray().put("fid_img_1")),
        )!!
        assertEquals("https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=fid_img_1", msg.imageUrl)
        assertEquals(
            "https://upload.api.weibo.com/2/mss/msget_thumbnail?source=209678993&fid=fid_img_1&high=720&width=720",
            msg.thumbUrl,
        )
    }

    @Test
    fun parsesWebImMediaType10VideoAttIdsAndSourceMsgQuote() {
        val videoMsg = ChatMessage.fromClient(
            JSONObject()
                .put("mid", "910")
                .put("media_type", 10)
                .put("text", "分享视频")
                .put("fids", JSONArray().put("555666777"))
                .put("annotations", JSONObject().put("video_pic_fid", "888999000")),
        )!!
        assertTrue(videoMsg.isVideo)
        assertEquals("https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=555666777", videoMsg.videoUrl)
        assertEquals("https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=888999000", videoMsg.videoCover)

        val fileVideoMsg = ChatMessage.fromClient(
            JSONObject()
                .put("mid", "911")
                .put("media_type", 5)
                .put("text", "clip.mp4")
                .put("att_ids", JSONArray().put("111222333")),
        )!!
        assertTrue(fileVideoMsg.isVideo)
        assertEquals("https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=111222333", fileVideoMsg.videoUrl)

        val dmAttIdImage = ChatMessage.fromClient(
            JSONObject()
                .put("mid", "912")
                .put("media_type", 1)
                .put("text", "分享图片")
                .put("att_ids", JSONArray().put("444555666")),
        )!!
        assertTrue(dmAttIdImage.isImage)
        assertEquals("https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=444555666", dmAttIdImage.imageUrl)

        val replyWithSource = ChatMessage.fromClient(
            JSONObject()
                .put("mid", "920")
                .put("text", "好看")
                .put(
                    "source_msg",
                    JSONObject()
                        .put("idstr", "910")
                        .put("sender_screen_name", "阿夏")
                        .put("media_type", 10)
                        .put("text", "分享视频")
                        .put("fids", JSONArray().put("555666777")),
                ),
        )!!
        assertEquals("910", replyWithSource.quoteId)
        assertEquals("阿夏", replyWithSource.quoteSender)
        assertEquals("[视频]", replyWithSource.quoteText)
        assertNotNull(replyWithSource.quoteSource)
        assertTrue(replyWithSource.quoteSource!!.isVideo)
    }

    @Test
    fun locatesQuotedImageVideoAndLinkCardMessages() {
        val imageMsg = ChatMessage(
            id = "m_img",
            text = "分享图片",
            senderId = "u2",
            recipientId = "g1",
            createdAt = "",
            mediaType = 1,
            imageUrl = "https://wx1.sinaimg.cn/large/abc.jpg",
        )
        val videoMsg = ChatMessage(
            id = "m_vid",
            text = "分享视频",
            senderId = "u2",
            recipientId = "g1",
            createdAt = "",
            mediaType = 10,
            videoUrl = "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=555",
        )
        val linkMsg = ChatMessage(
            id = "m_link",
            text = "http://t.cn/A6test",
            senderId = "u3",
            recipientId = "g1",
            createdAt = "",
            linkCards = listOf(
                com.cobo.app.data.ChatLinkCard(
                    url = "https://weibo.com/123/abc",
                    title = "博主A",
                    summary = "今天的晚霞真好看",
                    sourceText = "http://t.cn/A6test",
                ),
            ),
        )
        val messages = listOf(
            ChatMessage(id = "m_reply", text = "赞", senderId = "u1", recipientId = "g1", createdAt = ""),
            imageMsg,
            videoMsg,
            linkMsg,
        )
        val nameOf: (ChatMessage) -> String = { if (it.senderId == "u2") "阿夏" else "小林" }

        assertEquals(1, chatQuoteTargetIndex(ChatQuote("阿夏", "图片", "赞"), messages, nameOf, fromIndex = 1))
        assertEquals(1, chatQuoteTargetIndex(ChatQuote("阿夏", "[图片]", "赞"), messages, nameOf, fromIndex = 1))
        assertEquals(2, chatQuoteTargetIndex(ChatQuote("阿夏", "视频", "赞"), messages, nameOf, fromIndex = 1))
        assertEquals(2, chatQuoteTargetIndex(ChatQuote("阿夏", "[视频]", "赞"), messages, nameOf, fromIndex = 1))
        assertEquals(3, chatQuoteTargetIndex(ChatQuote("小林", "微博", "赞"), messages, nameOf, fromIndex = 1))
        assertEquals(3, chatQuoteTargetIndex(ChatQuote("小林", "博主A", "赞"), messages, nameOf, fromIndex = 1))
        assertEquals(3, chatQuoteTargetIndex(ChatQuote("小林", "http://t.cn/A6test", "赞"), messages, nameOf, fromIndex = 1))
    }

    @Test
    fun quoteWithExactIdDoesNotFallbackToNearestImageWhenNotLoaded() {
        val nearImageSameSender = ChatMessage(
            id = "m_img_near",
            text = "分享图片",
            senderId = "u2",
            recipientId = "g1",
            createdAt = "",
            mediaType = 1,
            imageUrl = "https://wx1.sinaimg.cn/large/near.jpg",
        )
        val nearImageOtherSender = ChatMessage(
            id = "m_img_other",
            text = "分享图片",
            senderId = "u3",
            recipientId = "g1",
            createdAt = "",
            mediaType = 1,
            imageUrl = "https://wx1.sinaimg.cn/large/other.jpg",
        )
        val farImage = ChatMessage(
            id = "m_img_far",
            text = "分享图片",
            senderId = "u2",
            recipientId = "g1",
            createdAt = "",
            mediaType = 1,
            imageUrl = "https://wx1.sinaimg.cn/large/far.jpg",
        )
        val reply = ChatMessage(id = "m_reply", text = "赞", senderId = "u1", recipientId = "g1", createdAt = "")
        val nameOf: (ChatMessage) -> String = { if (it.senderId == "u2") "阿夏" else "小林" }
        val imageQuote = ChatQuote(name = "阿夏", snippet = "[图片]", reply = "赞", id = "m_img_far")

        // 只加载了较近的图片时必须返回 -1，触发继续翻页/详情查询，不能误命中最近一张图片。
        assertEquals(
            -1,
            chatQuoteTargetIndex(
                quote = imageQuote,
                messages = listOf(reply, nearImageSameSender, nearImageOtherSender),
                nameOf = nameOf,
                fromIndex = 1,
            ),
        )
        // 加载到更早的历史消息后应精确命中被引用的远端图片。
        assertEquals(
            3,
            chatQuoteTargetIndex(
                quote = imageQuote,
                messages = listOf(reply, nearImageSameSender, nearImageOtherSender, farImage),
                nameOf = nameOf,
                fromIndex = 1,
            ),
        )
        // quoteId 缺失但 quoteSource 携带 id 时仍保留精确引用 ID。
        val resolvedFromSource = resolveChatQuote(
            message = ChatMessage(
                id = "m_reply_src",
                text = "好看",
                senderId = "u1",
                recipientId = "g1",
                createdAt = "",
                quoteSource = com.cobo.app.data.ChatQuoteSource(
                    id = "m_img_far",
                    sender = "阿夏",
                    mediaType = 1,
                ),
            ),
            rawPlainText = "好看",
        )
        assertEquals("m_img_far", resolvedFromSource?.id)

        // 预览在未命中且缺少可预览媒体数据时应继续按精确 ID 加载更早消息。
        assertTrue(shouldLoadOlderForQuotePreview(targetIndex = -1, fetched = null, quote = imageQuote))
        assertTrue(
            shouldLoadOlderForQuotePreview(
                targetIndex = -1,
                fetched = null,
                quote = imageQuote.copy(source = com.cobo.app.data.ChatQuoteSource(id = "m_img_far", mediaType = 1, text = "[图片]")),
            ),
        )
        assertFalse(
            shouldLoadOlderForQuotePreview(
                targetIndex = -1,
                fetched = null,
                quote = imageQuote.copy(
                    source = com.cobo.app.data.ChatQuoteSource(
                        id = "m_img_far",
                        mediaType = 1,
                        imageUrl = "https://wx1.sinaimg.cn/large/far.jpg",
                    ),
                ),
            ),
        )
        assertFalse(shouldLoadOlderForQuotePreview(targetIndex = -1, fetched = farImage, quote = imageQuote))
        assertFalse(shouldLoadOlderForQuotePreview(targetIndex = 3, fetched = null, quote = imageQuote))
        assertFalse(shouldLoadOlderForQuotePreview(targetIndex = -1, fetched = null, quote = imageQuote.copy(id = "")))
        assertFalse(
            shouldLoadOlderForQuotePreview(
                targetIndex = -1,
                fetched = null,
                quote = ChatQuote(
                    name = "阿夏",
                    snippet = "你好",
                    reply = "嗯嗯",
                    id = "m_txt",
                    source = com.cobo.app.data.ChatQuoteSource(id = "m_txt", text = "你好"),
                ),
            ),
        )
    }

    @Test
    fun controlsChatScrollToBottomVisibility() {
        assertFalse(shouldShowChatScrollToBottom(firstVisibleItemIndex = 10, messageCount = 0))
        assertFalse(shouldShowChatScrollToBottom(firstVisibleItemIndex = 0, messageCount = 40))
        assertFalse(shouldShowChatScrollToBottom(firstVisibleItemIndex = 5, messageCount = 40))
        assertTrue(shouldShowChatScrollToBottom(firstVisibleItemIndex = 6, messageCount = 40))
    }
}
