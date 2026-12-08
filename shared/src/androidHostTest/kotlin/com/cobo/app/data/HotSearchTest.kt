package com.cobo.app.data

import com.cobo.app.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Test

class HotSearchTest {
    @Test
    fun showsAdvertisedCityChannelWhenItsPreviewIsMissing() {
        val headers = JSONArray("""[{"channel_list":[
            {"name":"文娱","containerid":"106003type=25&filter_type=fun"},
            {"name":"同城","replaced_name":"杭州","containerid":"106003type=25&t=3&disable_hot=1&filter_type=region"}
        ]}]""")
        val cards = JSONArray("""[{"title":"实时热点","card_group":[{"desc":"词条"}]},
            {"card_group":[{"card_type":101,"title":"规则","scheme":"https://example.com/rules"}]}]""")
        val sections = parseHotSections(cards, headers)
        assertEquals(listOf("实时热点", "同城热搜", "规则"), sections.map { it.title })
        assertEquals("杭州", sections[1].subtitle)
        assertEquals("sinaweibo://pageinfo?containerid=106003type%3D25%26t%3D3%26disable_hot%3D1%26filter_type%3Dregion",
            sections[1].headerLink?.scheme)
        val preview = JSONArray("""[{"title":"同城热搜","card_group":[{"desc":"本地词条"}]}]""")
        assertEquals(parseHotSections(preview), parseHotSections(preview, headers))
        assertEquals(parseHotSections(cards), parseHotSections(cards, JSONArray()))
    }

    @Test
    fun separatesPinnedRankedRisingAndNavigationCards() {
        val sections = parseHotSections(JSONArray("""[
            {"title":"实时热点，每分钟更新一次","card_group":[
                {"pic":"https://example.com/img_search_stick%403x.png","desc":"置顶"},
                {"desc":"甲","pic":"wb_search_img_search_1.png","desc_extr":"综艺 391543","icon":"1_0.png"},
                {"desc":"广告","itemid":"is_ad_pos:1"},
                {"desc":"乙","pic":"wb_search_img_search_2.png","itemid":"seqid:1|realpos:3|pos:2"},
                {"desc":"丙"}
            ]},
            {"title":"实时上升热点","card_group":[
                {"desc":"上升词","desc_extr":"热度飙升","icon":"32_0.png"},
                {"card_type":6,"desc":"查看更多","scheme":"sinaweibo://pageinfo?containerid=spot"}
            ]},
            {"card_group":[
                {"card_type":101,"title":" 同城热搜 ","sub_title":"同城用户在关注","desc":"更多","scheme":"sinaweibo://pageinfo?containerid=city"},
                {"desc":"同城词","pic":"hot_region_dot.png"},
                {"card_type":6,"desc":"开启定位","scheme":"sinaweibo://checkpermission?key=location"}
            ]},
            {"card_group":[{"card_type":101,"title":"规则","scheme":"https://example.com/rules"}]}
        ]"""))
        val main = sections[0].items
        assertEquals(listOf("置顶", "甲", "乙", "丙"), main.map { it.title })
        assertEquals(HotMarker.Pinned, main.first().marker)
        assertEquals(listOf(0, 1, 3, 4), main.map { it.rank })
        assertEquals("综艺 391543", main[1].detail)
        assertEquals("1_0.png", main[1].badgeUrl)
        assertEquals("wb_search_img_search_1.png", main[1].markerUrl)
        assertEquals("", main[2].markerUrl) // realpos takes precedence over a stale numbered picture.
        assertEquals(HotMarker.Rising, sections[1].items.single().marker)
        assertEquals("热度飙升", sections[1].items.single().detail)
        assertEquals(HotLink("查看更多", "sinaweibo://pageinfo?containerid=spot"), sections[1].links.single())
        assertEquals("同城热搜", sections[2].title)
        assertEquals("同城用户在关注", sections[2].subtitle)
        assertEquals("sinaweibo://pageinfo?containerid=city", sections[2].headerLink?.scheme)
        assertEquals(HotMarker.Bullet, sections[2].items.single().marker)
        assertEquals(HotLocationAction, sections[2].links.single().scheme)
        assertEquals("规则", sections[3].headerLink?.title)
    }

    @Test
    fun readsCityRankCardsInTheirOwnFormat() {
        val row = parseHotSections(JSONArray("""[{"card_group":[{
            "card_type":25, "pic":"20201204_entertainment_ranking_3.png",
            "title_sub":"同城词", "desc":"同城热度 6233 | @来源", "title_flag_pic":"1_0_small.png"
        }]}]""")).single().items.single()
        assertEquals("同城词", row.title)
        assertEquals(3, row.rank)
        assertEquals("同城热度 6233 | @来源", row.detail)
        assertEquals("1_0_small.png", row.badgeUrl)
    }

    @Test
    fun stripsFragmentFromMarkerPictureUrls() {
        val items = parseHotSections(JSONArray("""[{"card_group":[
            {"desc":"置顶词","pic":"https://example.com/img_search_stick.png#top"},
            {"desc":"第一名","pic":"https://example.com/wb_search_img_search_1.png#rank"}
        ]}]""")).single().items
        assertEquals(HotMarker.Pinned, items[0].marker)
        assertEquals(1, items[1].rank)
        assertEquals("https://example.com/wb_search_img_search_1.png#rank", items[1].markerUrl)
    }
}
