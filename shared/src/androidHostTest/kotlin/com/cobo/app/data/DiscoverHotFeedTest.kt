package com.cobo.app.data

import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiscoverHotFeedTest {

    @Test
    fun parseDiscoverHotTimelinePage_extractsPureFeedsFiltersAdsAndReadsMoreInfoCursor() {
        val root = JSONObject(
            """
            {
              "items": [
                {
                  "category": "card",
                  "data": { "card_type": 101, "title": "热点流头卡" }
                },
                {
                  "category": "feed",
                  "data": {
                    "idstr": "500001",
                    "text": "正常热点微博 1",
                    "user": { "idstr": "1001", "screen_name": "热点媒体" }
                  }
                },
                {
                  "category": "feed",
                  "data": {
                    "idstr": "500002",
                    "text": "广告位微博",
                    "ad_state": 1,
                    "user": { "idstr": "1002", "screen_name": "广告主" }
                  }
                },
                {
                  "category": "feed",
                  "data": {
                    "idstr": "500003",
                    "text": "商业推广微博",
                    "promotion": { "adid": "999" },
                    "user": { "idstr": "1003", "screen_name": "推广号" }
                  }
                },
                {
                  "category": "feed",
                  "data": {
                    "idstr": "500001",
                    "text": "重复 ID 微博",
                    "user": { "idstr": "1001", "screen_name": "热点媒体" }
                  }
                },
                {
                  "category": "feed",
                  "data": {
                    "idstr": "500004",
                    "text": "正常热点微博 2",
                    "user": { "idstr": "1004", "screen_name": "大V博主" }
                  }
                }
              ],
              "moreInfo": {
                "pagingType": "cursor",
                "params": {
                  "max_id": 2,
                  "count": "25"
                }
              }
            }
            """.trimIndent(),
        )

        val page = parseDiscoverHotTimelinePage(root, currentCursor = "1")
        assertEquals(listOf("500001", "500004"), page.items.map { it.id })
        assertEquals("2", page.sinceId)
    }

    @Test
    fun parseDiscoverHotTimelinePage_dropsRepeatedOrZeroCursor() {
        val sameCursorRoot = JSONObject(
            """
            {
              "items": [
                {
                  "category": "feed",
                  "data": {
                    "idstr": "500010",
                    "text": "末页热点",
                    "user": { "idstr": "1010", "screen_name": "媒体号" }
                  }
                }
              ],
              "moreInfo": {
                "params": { "max_id": 3 }
              }
            }
            """.trimIndent(),
        )
        assertNull(parseDiscoverHotTimelinePage(sameCursorRoot, currentCursor = "3").sinceId)

        val zeroCursorRoot = JSONObject(
            """
            {
              "items": [],
              "moreInfo": {
                "params": { "max_id": 0 }
              }
            }
            """.trimIndent(),
        )
        assertNull(parseDiscoverHotTimelinePage(zeroCursorRoot, currentCursor = null).sinceId)
    }
}
