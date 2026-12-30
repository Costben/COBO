package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * 服务端插进时间线、热搜的推广内容要在解析层就丢掉。
 *
 * 只认 `mark` 里的 `WeiboAD*`：真实样本里明星、品牌自己发的商业博也带 `ad_state: 1`，
 * 那些不能用同一条规则删掉，否则关注流会少正常内容。
 */
class PromotionFilterTest {

    private fun status(id: String, mark: String? = null, adState: Int? = null) = JSONObject()
        .put("id", id)
        .put("mid", id)
        .put("text", "正文 $id")
        .put("created_at", "Mon Nov 17 10:00:00 +0800 2026")
        .put("user", JSONObject().put("id", "42").put("screen_name", "测试用户"))
        .apply {
            if (mark != null) put("mark", mark)
            if (adState != null) put("ad_state", adState)
        }

    @Test
    fun parseCardsDropsPromotedPosts() {
        val cards = JSONArray()
            .put(JSONObject().put("card_type", 9).put("mblog", status("1")))
            .put(
                JSONObject().put("card_type", 9)
                    .put("mblog", status("2", mark = "999_reallog_mark_ad:999|WeiboADNatural"))
            )
            .put(JSONObject().put("card_type", 9).put("mblog", status("3", adState = 1)))
            .put(
                JSONObject().put("card_type", 11).put(
                    "card_group",
                    JSONArray()
                        .put(
                            JSONObject().put("card_type", 9)
                                .put("mblog", status("4", mark = "999_reallog_mark_ad:999|WeiboAD"))
                        )
                        .put(JSONObject().put("card_type", 9).put("mblog", status("5"))),
                )
            )
        val root = JSONObject().put("ok", 1).put("data", JSONObject().put("cards", cards))

        assertEquals(listOf("1", "3", "5"), parseCards(root).items.map { it.id })
    }

    @Test
    fun statusesOfDropsPromotedPosts() {
        val arr = JSONArray()
            .put(status("1"))
            .put(status("2", mark = "999_reallog_mark_ad:999|WeiboADNatural"))

        assertEquals(listOf("1"), statusesOf(arr).map { it.id })
    }

    @Test
    fun parseHotItemsDropsAdSlotsAndRanksStayContiguous() {
        val group = JSONArray()
            .put(JSONObject().put("card_type", 4).put("desc", "普通热搜一").put("itemid", "seqid:1|cate:5001|t:31|c_type:31"))
            .put(JSONObject().put("card_type", 4).put("desc", "减重多样选择").put("itemid", "seqid:1|adid:366933|is_ad_pos:1|cate:5001"))
            .put(JSONObject().put("card_type", 4).put("desc", "普通热搜二").put("itemid", "seqid:1|qtime:1|cate:5001|t:31"))
        val root = JSONObject().put("ok", 1).put(
            "data",
            JSONObject().put(
                "cards",
                JSONArray().put(JSONObject().put("card_type", 11).put("card_group", group)),
            ),
        )

        val items = parseHotSections(root.optJSONObject("data")?.optJSONArray("cards")).single().items
        assertEquals(listOf("普通热搜一", "普通热搜二"), items.map { it.title })
        assertEquals(listOf(1, 2), items.map { it.rank })
    }

    @Test
    fun promotedPostStillParsesForDetail() {
        val promoted = status("2", mark = "999_reallog_mark_ad:999|WeiboADNatural")
        assertNotNull(Status.from(promoted))
    }

    @Test
    fun isPromotedStatusCatchesClientPromotionPayloadsWithoutBreakingFollowTopOrOrganicAdState() {
        val followTopPost = status("follow_top_mblogtype1", mark = "followtopweibo", adState = 1)
            .put("mblogtype", 1)
            .put("is_ad", 1)
            .put("readtimetype", "adMblog")
            .put("ad_marked", false)
        val realMarkAdWithFollowTopType = status("real_mark_ad_mt1", mark = "3_reallog_mark_ad:10|3_U", adState = 1)
            .put("mblogtype", 1)
            .put("is_ad", 1)
        val arr = JSONArray()
            .put(status("organic_ad_state", adState = 1))
            .put(followTopPost)
            .put(realMarkAdWithFollowTopType)
            .put(status("with_promotion_obj").put("promotion", JSONObject().put("type", "ad")))
            .put(status("ad_marked").put("ad_marked", true))
            .put(status("is_ad_flag").put("is_ad", 1))
            .put(status("ad_title").put("title", JSONObject().put("text", "品牌推广")))
            .put(status("readtimetype_ad").put("readtimetype", "adMblog"))

        assertEquals(listOf("organic_ad_state", "follow_top_mblogtype1"), statusesOf(arr).map { it.id })

        val cards = JSONArray()
            .put(JSONObject().put("card_type", 9).put("mblog", followTopPost))
            .put(JSONObject().put("card_type", 9).put("mblog", realMarkAdWithFollowTopType))
            .put(JSONObject().put("card_type", 9).put("mblog", status("ad_slot", mark = "999_reallog_mark_ad:999|WeiboAD")))
        val root = JSONObject().put("ok", 1).put("data", JSONObject().put("cards", cards))
        assertEquals(listOf("follow_top_mblogtype1"), parseCards(root).items.map { it.id })
    }

    @Test
    fun followFeedDropsUnfollowedInjectedPostsWhileKeepingFollowedAndSelfAndRetweets() {
        fun statusWithUser(id: String, uid: String, following: Boolean?, adState: Int? = null): JSONObject {
            val u = JSONObject().put("id", uid).put("screen_name", "用户$uid")
            if (following != null) u.put("following", following)
            return status(id, adState = adState).put("user", u)
        }

        val retweetOfUnfollowed = statusWithUser("retweet_ok", uid = "100", following = true).put(
            "retweeted_status",
            statusWithUser("inner_unfollowed", uid = "999", following = false),
        )
        val arr = JSONArray()
            .put(statusWithUser("followed_organic", uid = "100", following = true))
            .put(statusWithUser("followed_brand_ad_state", uid = "101", following = true, adState = 1))
            .put(statusWithUser("self_post", uid = "777", following = false))
            .put(statusWithUser("no_following_field", uid = "102", following = null))
            .put(retweetOfUnfollowed)
            .put(statusWithUser("huawei_unfollowed_ad", uid = "888", following = false, adState = 1))
            .put(statusWithUser("stealth_unfollowed_inject", uid = "889", following = false))

        assertEquals(
            listOf("followed_organic", "followed_brand_ad_state", "self_post", "no_following_field", "retweet_ok"),
            statusesOf(arr, requireFollowedAuthor = true, selfUid = "777").map { it.id },
        )
    }

    @Test
    fun followedAuthorsAndProfileOwnersKeepCommercialAdsInFollowFeedAndProfile() {
        fun statusWithUser(id: String, uid: String, following: Boolean?, mark: String? = null): JSONObject {
            val u = JSONObject().put("id", uid).put("screen_name", "用户$uid")
            if (following != null) u.put("following", following)
            return status(id, mark = mark, adState = 1).put("user", u)
        }

        val followedWithReallogAd = statusWithUser("followed_reallog_ad", uid = "3828809034", following = true, mark = "3_reallog_mark_ad:10|3_U")
            .put("mblogtype", 1)
            .put("is_ad", 1)
        val followedWithPromotion = statusWithUser("followed_promo_obj", uid = "3828809034", following = true)
            .put("promotion", JSONObject().put("type", "fanstop"))
            .put("ad_type", 1)
        val unfollowedWithReallogAd = statusWithUser("unfollowed_reallog_ad", uid = "999", following = false, mark = "3_reallog_mark_ad:10|3_U")
            .put("mblogtype", 1)
            .put("is_ad", 1)
        val unfollowedNoFlagAd = statusWithUser("unfollowed_no_flag", uid = "998", following = false)

        val arr = JSONArray()
            .put(followedWithReallogAd)
            .put(followedWithPromotion)
            .put(unfollowedWithReallogAd)
            .put(unfollowedNoFlagAd)

        // 关注流中：已关注博主的商业/广告内容全部保留，未关注作者的投放拦截
        assertEquals(
            listOf("followed_reallog_ad", "followed_promo_obj"),
            statusesOf(arr, requireFollowedAuthor = true, selfUid = "777").map { it.id },
        )

        // 个人主页中：即使未关注且带 reallog_mark_ad/promotion，只要作者就是目标主页博主就全部保留
        val profileCards = JSONArray()
            .put(JSONObject().put("card_type", 9).put("mblog", unfollowedWithReallogAd.apply {
                getJSONObject("user").put("id", "3828809034")
            }))
            .put(JSONObject().put("card_type", 9).put("mblog", statusWithUser("third_party_ad", uid = "888", following = false, mark = "999_reallog_mark_ad:999|WeiboAD")))
        val profileRoot = JSONObject().put("ok", 1).put("data", JSONObject().put("cards", profileCards))
        assertEquals(
            listOf("unfollowed_reallog_ad"),
            parseCards(profileRoot, preserveAuthorUid = "3828809034").items.map { it.id },
        )
    }

    // C35
    @Test
    fun followFeedDropsOutOfOrderOldPromotedPostsFromFollowedAuthorsWhileKeepingInOrderOnes() {
        fun followedStatus(
            id: String,
            createdAt: String,
            mark: String? = null,
            adState: Int? = null,
            mblogType: Int? = null,
            isAd: Int? = null,
            promotionType: String? = null,
            isTop: Int? = null,
        ): JSONObject = JSONObject()
            .put("id", id)
            .put("mid", id)
            .put("text", "正文 $id")
            .put("created_at", createdAt)
            .put("user", JSONObject().put("id", "101").put("screen_name", "已关注博主").put("following", true))
            .apply {
                if (mark != null) put("mark", mark)
                if (adState != null) put("ad_state", adState)
                if (mblogType != null) put("mblogtype", mblogType)
                if (isAd != null) put("is_ad", isAd)
                if (promotionType != null) put("promotion", JSONObject().put("type", promotionType))
                if (isTop != null) put("isTop", isTop)
            }

        val arr = JSONArray()
            // 11 小时前粉丝头条插队到顶部 -> 过滤
            .put(
                followedStatus(
                    id = "old_fanstop_head",
                    createdAt = "Tue Dec 29 22:06:00 +0800 2026",
                    mark = "followtopweibo",
                    adState = 1,
                    mblogType = 1,
                    isAd = 1,
                    promotionType = "fanstop",
                ),
            )
            // 连续第二条旧热推（6 小时前，仅带 reallog_mark_ad）-> 过滤
            .put(
                followedStatus(
                    id = "old_reallog_head_2",
                    createdAt = "Wed Dec 30 03:06:00 +0800 2026",
                    mark = "3_reallog_mark_ad:10|3_U",
                ),
            )
            // 刚刚正常发的商业博（比后面正常博新）-> 保留
            .put(
                followedStatus(
                    id = "fresh_in_order_commercial",
                    createdAt = "Wed Dec 30 08:55:00 +0800 2026",
                    adState = 1,
                    promotionType = "fanstop",
                ),
            )
            // 17 分钟前正常博 -> 保留
            .put(
                followedStatus(
                    id = "organic_17m",
                    createdAt = "Wed Dec 30 08:49:00 +0800 2026",
                ),
            )
            // 5 分钟容差内的商业博（比后一条正常博早 3 分钟）-> 保留
            .put(
                followedStatus(
                    id = "within_tolerance_commercial",
                    createdAt = "Wed Dec 30 08:42:00 +0800 2026",
                    adState = 1,
                ),
            )
            // 插在中间位置的 10 小时前商业热推 -> 过滤
            .put(
                followedStatus(
                    id = "old_mid_injected_ad_state",
                    createdAt = "Tue Dec 29 23:00:00 +0800 2026",
                    adState = 1,
                ),
            )
            // 21 分钟前正常博 -> 保留
            .put(
                followedStatus(
                    id = "organic_21m",
                    createdAt = "Wed Dec 30 08:45:00 +0800 2026",
                ),
            )
            // 按时间顺序排在 21 分钟前之后的商业博（30 分钟前）-> 保留
            .put(
                followedStatus(
                    id = "in_order_commercial_30m",
                    createdAt = "Wed Dec 30 08:36:00 +0800 2026",
                    promotionType = "self",
                ),
            )
            // 普通不带推广标记的微博即使早 1 小时 -> 不误杀
            .put(
                followedStatus(
                    id = "plain_slightly_older",
                    createdAt = "Wed Dec 30 07:30:00 +0800 2026",
                ),
            )
            // 35 分钟前正常博 -> 保留
            .put(
                followedStatus(
                    id = "organic_35m",
                    createdAt = "Wed Dec 30 08:31:00 +0800 2026",
                ),
            )

        assertEquals(
            listOf(
                "fresh_in_order_commercial",
                "organic_17m",
                "within_tolerance_commercial",
                "organic_21m",
                "in_order_commercial_30m",
                "plain_slightly_older",
                "organic_35m",
            ),
            statusesOf(arr, requireFollowedAuthor = true, selfUid = "777").map { it.id },
        )

        // 移动端相对时间格式同样生效
        val mobileArr = JSONArray()
            .put(followedStatus("mobile_old_top", createdAt = "11小时前", adState = 1, mblogType = 1))
            .put(followedStatus("mobile_yesterday_top", createdAt = "昨天 22:00", isTop = 1))
            .put(followedStatus("mobile_fresh_promo", createdAt = "刚刚", promotionType = "fanstop"))
            .put(followedStatus("mobile_organic_17m", createdAt = "17分钟前"))

        assertEquals(
            listOf("mobile_fresh_promo", "mobile_organic_17m"),
            statusesOf(mobileArr, requireFollowedAuthor = true, selfUid = "777").map { it.id },
        )

        // 个人主页（preserveAuthorUid 非空）不受关注流逆序热推过滤影响
        val profileArr = JSONArray()
            .put(followedStatus("profile_pinned_old", createdAt = "Tue Dec 29 22:06:00 +0800 2026", isTop = 1, mblogType = 2))
            .put(followedStatus("profile_latest", createdAt = "Wed Dec 30 08:49:00 +0800 2026"))
        assertEquals(
            listOf("profile_pinned_old", "profile_latest"),
            statusesOf(profileArr, requireFollowedAuthor = true, selfUid = "777", preserveAuthorUid = "101").map { it.id },
        )

        // C35: 开启「显示关注流热推与置顶推送」开关（filterOutOfOrderFollowPromoted = false）时原样保留
        assertEquals(
            listOf("mobile_old_top", "mobile_yesterday_top", "mobile_fresh_promo", "mobile_organic_17m"),
            statusesOf(
                mobileArr,
                requireFollowedAuthor = true,
                selfUid = "777",
                filterOutOfOrderFollowPromoted = false,
            ).map { it.id },
        )
    }
}
