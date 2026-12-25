package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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

    @Test
    fun parsesVerticalHotSectionsFrom232992Payload() {
        val root = JSONObject(
            """
            {
              "data": {
                "movie": {
                  "name": "电影榜",
                  "mapp_scheme": "sinaweibo://wbox?id=aewe4s7baz&page=pages/rank/rank",
                  "list": [
                    {"film_name": "复仇者联盟5", "index_value": 29570698, "sort": 1}
                  ]
                },
                "music": {
                  "list": [
                    {"songname": "梦", "artist": [{"artistname": "时代少年团"}], "index_value": 33322758, "sort": 1}
                  ]
                },
                "acgnAnimation": {
                  "rank_url": "sinaweibo://wbox?id=d7m0w4ekto&theme_id=1&type=2",
                  "rank_data": [
                    {"name": "喜羊羊与灰太狼", "evaluation_score": "9.9", "show_score": "4,517", "show_score_units": "万", "rank": 1}
                  ]
                },
                "cei_phone": {
                  "industry_name": "手机",
                  "list": [
                    {"brand_name": "小米", "index_value": 96595168, "sort": 1}
                  ]
                },
                "beauty": null,
                "starBrand2": {"item_list": []}
              }
            }
            """.trimIndent(),
        )
        val sections = parseVerticalHotSections(root)
        assertEquals(listOf("电影榜", "音乐榜", "动漫榜", "手机品牌榜"), sections.map { it.title })

        val movie = sections[0]
        assertEquals("完整榜 · 微博打开", movie.subtitle)
        assertNotNull(movie.headerLink)
        assertEquals("sinaweibo://wbox?id=aewe4s7baz&page=pages/rank/rank", movie.headerLink?.scheme)
        assertEquals("复仇者联盟5", movie.items.single().title)
        assertEquals("2957万", movie.items.single().detail)

        assertEquals("梦 - 时代少年团", sections[1].items.single().title)
        assertEquals("喜羊羊与灰太狼", sections[2].items.single().title)
        assertEquals("9.9分 · 4517万", sections[2].items.single().detail)
        assertEquals("小米", sections[3].items.single().title)

        // 自动发现可用垂类子榜清单
        val options = parseVerticalHotBoardOptions(root)
        assertEquals(
            listOf(
                VerticalHotBoardOption("movie", "电影榜"),
                VerticalHotBoardOption("music", "音乐榜"),
                VerticalHotBoardOption("acgnAnimation", "动漫榜"),
                VerticalHotBoardOption("cei_phone", "手机品牌榜"),
            ),
            options,
        )

        // 单个垂类分榜独立解析（供独立标签页直接加载）
        val singleMovie = parseVerticalHotSection(root, "movie")
        assertNotNull(singleMovie)
        assertEquals("电影榜", singleMovie?.title)
        assertEquals("在微博打开完整电影榜", singleMovie?.links?.single()?.title)
        assertEquals("复仇者联盟5", singleMovie?.items?.single()?.title)
        assertEquals(null, parseVerticalHotSection(root, "beauty"))

        // 按用户自定义筛选与排序输出
        val customOrdered = parseVerticalHotSections(root, selectedKeys = listOf("cei_phone", "acgnAnimation"))
        assertEquals(listOf("手机品牌榜", "动漫榜"), customOrdered.map { it.title })
        assertEquals(emptyList<HotSection>(), parseVerticalHotSections(root, selectedKeys = emptyList()))
    }

    @Test
    fun parsesFullVerticalBoardPayloadAndComputesRfc2202HmacSha1() {
        // RFC 2202 Test Case 2: key = "Jefe", data = "what do ya want for nothing?"
        assertEquals(
            "effcdf6ae5eb2fa2d27416d5f184df9c259a7c79",
            hmacSha1Hex("Jefe", "what do ya want for nothing?"),
        )

        val rows = JSONArray(
            """
            [
              {"brand_name": "心相印", "star_name": "成毅", "total_score": 6877.38, "rank": 1},
              {"brand_name": "趣多多", "star_name": "王安宇", "total_score": 36580727, "rank": 2}
            ]
            """.trimIndent(),
        )
        val section = parseVerticalFullBoardSection(
            key = "starBrand2",
            rows = rows,
            rankingTime = "2026-12-25",
        )
        assertNotNull(section)
        assertEquals("星品榜", section?.title)
        assertEquals("2026-12-25 · 共 2 条", section?.subtitle)
        assertEquals(listOf("心相印 · 成毅", "趣多多 · 王安宇"), section?.items?.map { it.title })
        assertEquals(listOf("6877", "3658万"), section?.items?.map { it.detail })
    }
}
