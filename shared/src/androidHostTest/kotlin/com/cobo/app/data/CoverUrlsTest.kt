package com.cobo.app.data

import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class CoverUrlsTest {

    @Test
    fun cropUrl_becomesLargeOriginal() {
        assertEquals(
            listOf("https://wx3.sinaimg.cn/large/b06cab5egy1ideik76lxhj21o01o0kjl.jpg"),
            coverUrls("https://wx3.sinaimg.cn/crop.0.0.640.640.640/b06cab5egy1ideik76lxhj21o01o0kjl.jpg"),
        )
    }

    @Test
    fun semicolonJoinedCovers_areSplit() {
        assertEquals(
            listOf(
                "https://wx1.sinaimg.cn/large/74ada239gy1igm8i0gv8lj20wi0wi756.jpg",
                "https://wx1.sinaimg.cn/large/74ada239gy1ih1kzb2d5qj20wi0wi41y.jpg",
            ),
            coverUrls(
                "https://wx1.sinaimg.cn/crop.0.0.640.640.640/74ada239gy1igm8i0gv8lj20wi0wi756.jpg;" +
                    "https://wx1.sinaimg.cn/crop.0.0.640.640.640/74ada239gy1ih1kzb2d5qj20wi0wi41y.jpg",
            ),
        )
    }

    @Test
    fun blank_isEmpty() {
        assertEquals(emptyList<String>(), coverUrls(""))
    }

    @Test
    fun extractUserCovers_mergesPhoneAndCoverImagesAndDeduplicates() {
        val obj = JSONObject(
            """
            {
              "cover_image_phone": "https://wx1.sinaimg.cn/crop.0.0.640.640.640/a.jpg;https://wx2.sinaimg.cn/crop.0.0.640.640.640/b.jpg",
              "cover_images": [
                "https://wx2.sinaimg.cn/large/b.jpg",
                {"url": "https://wx3.sinaimg.cn/crop.0.0.640.640.640/c.jpg"},
                {"pic_url": "https://wx4.sinaimg.cn/large/d.jpg"}
              ]
            }
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                "https://wx1.sinaimg.cn/large/a.jpg",
                "https://wx2.sinaimg.cn/large/b.jpg",
                "https://wx3.sinaimg.cn/large/c.jpg",
                "https://wx4.sinaimg.cn/large/d.jpg",
            ),
            extractUserCovers(obj),
        )
    }

    @Test
    fun parseProfileCovers_extractsPidAndNormalizedUrl() {
        val obj = JSONObject(
            """
            {
              "code": 100000,
              "covers": [
                {
                  "pid": "pid_1",
                  "cover": "https://wx1.sinaimg.cn/crop.0.0.640.640.640/a.jpg",
                  "cover_thumbnails": "https://wx1.sinaimg.cn/thumb150/a.jpg"
                },
                {
                  "pid": "pid_2",
                  "cover_thumbnails": "https://wx2.sinaimg.cn/large/b.jpg"
                }
              ]
            }
            """.trimIndent(),
        )
        val parsed = ContainerApi.parseProfileCovers(obj)
        assertEquals(2, parsed.size)
        assertEquals("pid_1", parsed[0].pid)
        assertEquals("https://wx1.sinaimg.cn/large/a.jpg", parsed[0].url)
        assertEquals("https://wx1.sinaimg.cn/thumb150/a.jpg", parsed[0].thumbnail)
        assertEquals("pid_2", parsed[1].pid)
        assertEquals("https://wx2.sinaimg.cn/large/b.jpg", parsed[1].url)
    }

    @Test
    fun extractUserCovers_deduplicatesSameAssetAcrossCdnHostsAndSizes() {
        val obj = JSONObject(
            """
            {
              "cover_image_phone": "https://wx1.sinaimg.cn/crop.0.0.640.640.640/74ada239gy1igm8i0gv8lj20wi0wi756.jpg",
              "covers": [
                {
                  "pid": "74ada239gy1igm8i0gv8lj20wi0wi756",
                  "cover": "http://wx3.sinaimg.cn/orj1080/74ada239gy1igm8i0gv8lj20wi0wi756.jpg?expires=123"
                }
              ]
            }
            """.trimIndent(),
        )
        assertEquals(
            listOf("https://wx1.sinaimg.cn/large/74ada239gy1igm8i0gv8lj20wi0wi756.jpg"),
            extractUserCovers(obj),
        )
    }

    @Test
    fun extractUserCovers_supportsCoverImagePhoneArray() {
        val obj = JSONObject(
            """
            {
              "cover_image_phone": [
                "https://wx1.sinaimg.cn/crop.0.0.640.640.640/first.jpg",
                {"cover_image_phone": "https://wx2.sinaimg.cn/crop.0.0.640.640.640/second.jpg"}
              ]
            }
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                "https://wx1.sinaimg.cn/large/first.jpg",
                "https://wx2.sinaimg.cn/large/second.jpg",
            ),
            extractUserCovers(obj),
        )
    }

    @Test
    fun extractUserCovers_supportsClientProfileCoversArray() {
        val obj = JSONObject(
            """
            {
              "cover_image_phone": "https://wx1.sinaimg.cn/crop.0.0.640.640.640/a.jpg",
              "covers": [
                {
                  "pid": "a",
                  "cover": "https://wx1.sinaimg.cn/crop.0.0.640.640.640/a.jpg",
                  "cover_thumbnails": "https://wx1.sinaimg.cn/thumbnail/a.jpg"
                },
                {
                  "pid": "b",
                  "cover": "https://wx2.sinaimg.cn/crop.0.0.640.640.640/b.jpg",
                  "cover_thumbnails": "https://wx2.sinaimg.cn/thumbnail/b.jpg"
                }
              ]
            }
            """.trimIndent(),
        )
        assertEquals(
            listOf(
                "https://wx1.sinaimg.cn/large/a.jpg",
                "https://wx2.sinaimg.cn/large/b.jpg",
            ),
            extractUserCovers(obj),
        )
    }
}
