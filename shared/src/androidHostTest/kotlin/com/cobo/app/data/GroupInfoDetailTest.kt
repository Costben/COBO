package com.cobo.app.data

import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GroupInfoDetailTest {

    @Test
    fun parsesExtendedGroupDetailAndMemberTitles() {
        val root = JSONObject(
            """
            {
              "id": "5324299004287807",
              "no": "75749466",
              "name": "足球推荐分析4群",
              "summary": "交流讨论",
              "member_count": 784,
              "max_member": 1000,
              "owner": "5214464656",
              "admins": ["7294600568"],
              "publicity": 1,
              "validate_type": 0,
              "group_type": 5,
              "super_group_type": 1,
              "affi_join_type": 1,
              "allow_early_msg": 1,
              "active_count": 42,
              "create_time": "1784895267",
              "affiliation": ["5214464656"],
              "affi_topic": {
                "title": "足球分析",
                "containerid": "100808abcdef123456",
                "scheme": "https://weibo.com/p/100808abcdef123456"
              },
              "bulletin": {
                "content": "文明发言",
                "author": "群主",
                "create_time": "1790000000"
              },
              "member_infos": [
                {
                  "id": "5214464656",
                  "screen_name": "小张聊球分析",
                  "gender": "m",
                  "custom_title": "首席分析",
                  "level": 9
                },
                {
                  "id": "999000111",
                  "screen_name": "测试用户",
                  "group_nick": "场外解说",
                  "gender": "f",
                  "active_title": "话痨达人",
                  "level": 5
                }
              ]
            }
            """.trimIndent(),
        )
        val detail = parseGroupDetailInfo(root, "5324299004287807", ownUid = "999000111")
        assertEquals("75749466", detail.shortNo)
        assertEquals("足球分析", detail.linkedTopic)
        assertEquals("100808abcdef123456", detail.linkedTopicContainerId)
        assertEquals("文明发言", detail.bulletin)
        assertEquals("群主", detail.bulletinAuthor)
        assertEquals(1, detail.publicity)
        assertEquals(true, detail.allowEarlyMsg)
        assertEquals(42, detail.activeCount)
        assertEquals("场外解说", detail.myGroupNick)
        assertEquals(2, detail.totalMemberTitles)
        assertEquals(1, detail.titleStats["首席分析"])
        assertEquals(1, detail.titleStats["话痨达人"])
        assertEquals("首席分析", detail.members.first().title)
        assertEquals("custom", detail.members.first().titleKind)
        assertEquals("场外解说", detail.members.last().displayName)
    }

    @Test
    fun filtersGroupHistoryByTypeQueryAndMember() {
        val imageMsg = ChatMessage(
            id = "1",
            text = "看图",
            senderId = "u1",
            recipientId = "g1",
            createdAt = "now",
            mediaType = 1,
            imageUrl = "https://wx1.sinaimg.cn/large/a.jpg",
        )
        val linkMsg = ChatMessage(
            id = "2",
            text = "快看 https://weibo.com/5214464656/AbCdEf123",
            senderId = "u2",
            recipientId = "g1",
            createdAt = "now",
        )
        val fileMsg = ChatMessage(
            id = "3",
            text = "资料",
            senderId = "u1",
            recipientId = "g1",
            createdAt = "now",
            mediaType = 5,
            fileAttachment = ChatFileAttachment(fid = "f1", name = "赛程.pdf", sizeBytes = 1024L),
        )
        val all = listOf(imageMsg, linkMsg, fileMsg)

        assertEquals(listOf("1"), filterGroupHistoryMessages(all, GroupHistoryFilter.Media).map { it.id })
        assertEquals(listOf("2"), filterGroupHistoryMessages(all, GroupHistoryFilter.Links).map { it.id })
        assertEquals(listOf("3"), filterGroupHistoryMessages(all, GroupHistoryFilter.Files).map { it.id })
        assertEquals(listOf("3"), filterGroupHistoryMessages(all, GroupHistoryFilter.Files, query = "赛程").map { it.id })
        assertEquals(listOf("1", "3"), filterGroupHistoryMessages(all, GroupHistoryFilter.All, memberUid = "u1").map { it.id })
        assertTrue(extractWeiboLinksFromMessage(linkMsg).any { it.url == "https://weibo.com/5214464656/AbCdEf123" })
    }

    @Test
    fun parsesAffiTopicIdOnlyAndGroupAdminScheme() {
        val root = JSONObject(
            """
            {
              "id": "5238793205716882",
              "name": "测试群",
              "affi_topic": {
                "id": "100808d33a432d76cf8ac1c5963e0add326efe",
                "scheme": "sinaweibo://pageinfo?containerid=100808d33a432d76cf8ac1c5963e0add326efe"
              },
              "groupadmin_scheme": "https://m.weibo.cn/c/wbox?id=4265682188&page=pages/notification/notification&page_id=101010095238793205716882"
            }
            """.trimIndent(),
        )
        val detail = parseGroupDetailInfo(root, "5238793205716882", ownUid = "")
        assertEquals("100808d33a432d76cf8ac1c5963e0add326efe", detail.linkedTopicContainerId)
        assertTrue(detail.groupAdminScheme.contains("pages/notification/notification"))
    }
}
