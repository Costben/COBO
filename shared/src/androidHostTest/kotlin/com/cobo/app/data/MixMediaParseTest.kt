package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MixMediaParseTest {
    @Test
    fun parsesMixMediaInfoWithPicsAndVideosIntoGrid() {
        val json = JSONObject().apply {
            put("idstr", "5001")
            put("text", "混排测试")
            put("mix_media_info", JSONObject().apply {
                put("items", JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "pic")
                        put("data", JSONObject().apply {
                            put("pic_id", "p1")
                            put("thumbnail", JSONObject().apply {
                                put("url", "https://img/p1_thumb.jpg")
                                put("width", 360)
                                put("height", 360)
                            })
                            put("large", JSONObject().apply {
                                put("url", "https://img/p1_large.jpg")
                                put("width", 1080)
                                put("height", 1080)
                            })
                        })
                    })
                    put(JSONObject().apply {
                        put("type", "video")
                        put("data", JSONObject().apply {
                            put("title", "测试视频")
                            put("object_id", "1034:50011223344")
                            put("page_pic", JSONObject().apply {
                                put("url", "https://img/v1_cover.jpg")
                                put("width", 720)
                                put("height", 1280)
                            })
                            put("media_info", JSONObject().apply {
                                put("mp4_720p_mp4", "https://video/v1_720.mp4")
                                put("duration", 125)
                            })
                        })
                    })
                })
            })
        }

        val status = Status.from(json)
        assertNotNull(status)
        assertNull(status!!.video)
        assertEquals(2, status.pics.size)

        assertFalse(status.pics[0].isVideo)
        assertEquals("https://img/p1_thumb.jpg", status.pics[0].thumb)
        assertEquals("https://img/p1_large.jpg", status.pics[0].large)

        assertTrue(status.pics[1].isVideo)
        assertEquals("https://img/v1_cover.jpg", status.pics[1].thumb)
        assertEquals("https://video/v1_720.mp4", status.pics[1].videoUrl)
        assertEquals("测试视频", status.pics[1].videoTitle)
        assertEquals("1034:50011223344", status.pics[1].videoFid)
        assertEquals("5001", status.pics[1].videoStatusId)
        assertEquals(125, status.pics[1].durationSec)
        assertEquals("2:05", com.cobo.app.ui.components.formatVideoDuration(status.pics[1].durationSec))
        assertEquals("1:01:01", com.cobo.app.ui.components.formatVideoDuration(3661))
    }

    @Test
    fun singleVideoInMixMediaInfoRendersAsStandaloneVideo() {
        val json = JSONObject().apply {
            put("idstr", "5002")
            put("text", "单视频 mix_media_info")
            put("mix_media_info", JSONObject().apply {
                put("items", JSONArray().apply {
                    put(JSONObject().apply {
                        put("type", "video")
                        put("data", JSONObject().apply {
                            put("title", "单独视频")
                            put("page_pic", JSONObject().apply {
                                put("url", "https://img/single_cover.jpg")
                            })
                            put("media_info", JSONObject().apply {
                                put("media_id", "5002987654")
                                put("stream_url", "https://video/single.mp4")
                            })
                        })
                    })
                })
            })
        }

        val status = Status.from(json)
        assertNotNull(status)
        assertTrue(status!!.pics.isEmpty())
        val video = status.video
        assertNotNull(video)
        assertEquals("https://video/single.mp4", video!!.url)
        assertEquals("https://img/single_cover.jpg", video.cover)
        assertEquals("单独视频", video.title)
        assertEquals("1034:5002987654", video.fid)
        assertEquals("5002", video.statusId)
    }

    @Test
    fun mergesPicsAndPageInfoVideoIntoMixedGrid() {
        val json = JSONObject().apply {
            put("idstr", "5003")
            put("text", "pics + page_info 视频")
            put("pics", JSONArray().apply {
                put(JSONObject().apply {
                    put("url", "https://img/p1.jpg")
                    put("large", JSONObject().apply {
                        put("url", "https://img/p1_l.jpg")
                    })
                })
            })
            put("page_info", JSONObject().apply {
                put("type", "video")
                put("title", "附带视频")
                put("page_pic", JSONObject().apply {
                    put("url", "https://img/page_cover.jpg")
                })
                put("media_info", JSONObject().apply {
                    put("mp4_hd_url", "https://video/page.mp4")
                })
            })
        }

        val status = Status.from(json)
        assertNotNull(status)
        assertNull(status!!.video)
        assertEquals(2, status.pics.size)
        assertFalse(status.pics[0].isVideo)
        assertTrue(status.pics[1].isVideo)
        assertEquals("https://img/page_cover.jpg", status.pics[1].thumb)
        assertEquals("https://video/page.mp4", status.pics[1].videoUrl)
        assertEquals("附带视频", status.pics[1].videoTitle)
    }

    @Test
    fun dedupesFirstVideoWhenPicsAndPageInfoUseDifferentStreamQualitiesAndMissingFid() {
        val json = JSONObject().apply {
            put("idstr", "5004")
            put("text", "多图多视频首尾不重复")
            put("pics", JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "video")
                    put("url", "https://wx1.sinaimg.cn/orj360/006cover1.jpg")
                    put("videoSrc", "https://f.video.weibocdn.com/o0/v1_ld.mp4?Expires=100")
                })
                put(JSONObject().apply {
                    put("pid", "006photo1")
                    put("url", "https://wx1.sinaimg.cn/orj360/006photo1.jpg")
                })
                put(JSONObject().apply {
                    put("type", "video")
                    put("url", "https://wx1.sinaimg.cn/orj360/006cover2.jpg")
                    put("videoSrc", "https://f.video.weibocdn.com/o0/v2_ld.mp4?Expires=100")
                })
            })
            put("page_info", JSONObject().apply {
                put("type", "video")
                put("object_id", "1034:5004000001")
                put("title", "首条视频标题")
                put("page_pic", JSONObject().apply {
                    put("url", "https://wx2.sinaimg.cn/large/006cover1.jpg")
                })
                put("media_info", JSONObject().apply {
                    put("stream_url_hd", "https://f.video.weibocdn.com/o0/v1_hd.mp4?Expires=200")
                    put("stream_url", "https://f.video.weibocdn.com/o0/v1_ld.mp4?Expires=200")
                    put("duration", 32)
                })
            })
        }

        val status = Status.from(json)
        assertNotNull(status)
        assertNull(status!!.video)
        assertEquals(3, status.pics.size)
        assertTrue(status.pics[0].isVideo)
        assertEquals("1034:5004000001", status.pics[0].videoFid)
        assertEquals("https://f.video.weibocdn.com/o0/v1_hd.mp4?Expires=200", status.pics[0].videoUrl)
        assertEquals("首条视频标题", status.pics[0].videoTitle)
        assertEquals(32, status.pics[0].durationSec)
        assertFalse(status.pics[1].isVideo)
        assertTrue(status.pics[2].isVideo)
        assertEquals("https://f.video.weibocdn.com/o0/v2_ld.mp4?Expires=100", status.pics[2].videoUrl)
    }

    @Test
    fun dedupesFirstVideoWhenPicsHasPhotoAndPageInfoOverlapsUrlStruct() {
        val json = JSONObject().apply {
            put("idstr", "5005")
            put("text", "图加双视频降级")
            put("pics", JSONArray().apply {
                put(JSONObject().apply {
                    put("pid", "006photo2")
                    put("url", "https://wx1.sinaimg.cn/orj360/006photo2.jpg")
                })
            })
            put("page_info", JSONObject().apply {
                put("type", "video")
                put("title", "第一段视频")
                put("page_pic", JSONObject().apply {
                    put("url", "https://wx1.sinaimg.cn/large/006v1cover.jpg")
                })
                put("media_info", JSONObject().apply {
                    put("stream_url_hd", "https://f.video.weibocdn.com/o0/v1_hd.mp4?Expires=100")
                })
            })
            put("url_struct", JSONArray().apply {
                put(JSONObject().apply {
                    put("object_id", "1034:5005000001")
                    put("url_title", "第一段视频")
                    put("page_info", JSONObject().apply {
                        put("type", "video")
                        put("page_pic", JSONObject().apply {
                            put("url", "https://wx3.sinaimg.cn/orj360/006v1cover.jpg")
                        })
                        put("media_info", JSONObject().apply {
                            put("stream_url_hd", "https://f.video.weibocdn.com/o0/v1_hd.mp4?Expires=200")
                        })
                    })
                })
                put(JSONObject().apply {
                    put("object_id", "1034:5005000002")
                    put("url_title", "第二段视频")
                })
            })
        }

        val status = Status.from(json)
        assertNotNull(status)
        assertNull(status!!.video)
        assertEquals(3, status.pics.size)
        assertFalse(status.pics[0].isVideo)
        assertEquals(2, status.pics.count { it.isVideo })
        assertEquals("1034:5005000001", status.pics[1].videoFid)
        assertEquals("1034:5005000002", status.pics[2].videoFid)
    }

    @Test
    fun pageInfoWithoutOwnCoverDoesNotMergeIntoDifferentFirstVideo() {
        val json = JSONObject().apply {
            put("idstr", "5007")
            put("text", "缺自有封面的不同视频不应借首条视频封面后被误合并")
            put("pics", JSONArray().apply {
                put(JSONObject().apply {
                    put("type", "video")
                    put("url", "https://wx1.sinaimg.cn/orj360/006sharedcover.jpg")
                    put("videoSrc", "https://f.video.weibocdn.com/o0/v_first.mp4?Expires=100")
                })
            })
            put("page_info", JSONObject().apply {
                put("type", "video")
                put("object_id", "1034:5007000002")
                put("title", "第二条不同视频")
                put("media_info", JSONObject().apply {
                    put("stream_url_hd", "https://f.video.weibocdn.com/o0/v_second_hd.mp4?Expires=200")
                    put("duration", 19)
                })
            })
        }

        val status = Status.from(json)
        assertNotNull(status)
        assertNull(status!!.video)
        assertEquals(2, status.pics.size)
        assertEquals("https://f.video.weibocdn.com/o0/v_first.mp4?Expires=100", status.pics[0].videoUrl)
        assertEquals("1034:5007000002", status.pics[1].videoFid)
        assertEquals("https://f.video.weibocdn.com/o0/v_second_hd.mp4?Expires=200", status.pics[1].videoUrl)
    }

    @Test
    fun extractExtraVideosFromUrlStructPreservesDistinctFidVideosSharingCover() {
        val existingPics = listOf(
            Pic(
                thumb = "https://wx1.sinaimg.cn/orj360/006samecover123456.jpg",
                large = "https://wx1.sinaimg.cn/large/006samecover123456.jpg",
                videoUrl = "https://f.video.weibocdn.com/o0/v1.mp4",
                videoFid = "1034:5008000001",
            ),
        )
        val urlStruct = JSONArray().apply {
            put(JSONObject().apply {
                put("object_id", "1034:5008000001")
                put("url_title", "视频一")
            })
            put(JSONObject().apply {
                put("object_id", "1034:5008000002")
                put("url_title", "视频二")
                put("page_info", JSONObject().apply {
                    put("type", "video")
                    put("page_pic", JSONObject().apply {
                        put("url", "https://wx2.sinaimg.cn/large/006samecover123456.jpg")
                    })
                    put("media_info", JSONObject().apply {
                        put("stream_url_hd", "https://f.video.weibocdn.com/o0/v2_hd.mp4")
                    })
                })
            })
        }

        val extras = extractExtraVideosFromUrlStruct(
            urlStruct = urlStruct,
            primaryVideo = null,
            existingPics = existingPics,
            statusId = "5008",
        )
        assertEquals(1, extras.size)
        assertEquals("1034:5008000002", extras[0].videoFid)
        assertEquals("https://f.video.weibocdn.com/o0/v2_hd.mp4", extras[0].videoUrl)
    }

    @Test
    fun extractPageVideoFidRejectsNonVideo1022PrefixAndAccepts1034() {
        val nonVideoPage = JSONObject().apply {
            put("object_id", "1022:100808abcdef123456")
            put("actionlog", JSONObject().apply {
                put("oid", "1022:230444999999")
            })
            put("page_url", "https://weibo.com/p/1022:100808abcdef123456")
            put("media_info", JSONObject().apply {
                put("oid", "1022:100808abcdef123456")
                put("media_id", "1022:100808abcdef123456")
            })
        }
        assertEquals(
            "",
            extractPageVideoFid(
                page = nonVideoPage,
                media = nonVideoPage.optJSONObject("media_info"),
                fallbackPageUrl = "https://weibo.com/p/1022:100808abcdef123456",
                isActiveLive = false,
            ),
        )

        val validPage = JSONObject().apply {
            put("object_id", "1022:100808ignored")
            put("actionlog", JSONObject().apply {
                put("oid", "1034:5009123456")
            })
        }
        assertEquals(
            "1034:5009123456",
            extractPageVideoFid(
                page = validPage,
                media = null,
                fallbackPageUrl = "",
                isActiveLive = false,
            ),
        )
    }

    @Test
    fun absorbMultiVideoPicCandidatePreservesStaticPhotosWhenIncomingHasHigherVideoScore() {
        val currentWithPhoto = listOf(
            Pic(
                thumb = "https://wx1.sinaimg.cn/orj360/006staticphoto0001.jpg",
                large = "https://wx1.sinaimg.cn/large/006staticphoto0001.jpg",
                pid = "006staticphoto0001",
            ),
            Pic(
                thumb = "",
                large = "",
                videoUrl = "https://video.weibo.com/show?fid=1034:5010000001",
                videoFid = "1034:5010000001",
            ),
            Pic(
                thumb = "",
                large = "",
                videoUrl = "https://video.weibo.com/show?fid=1034:5010000002",
                videoFid = "1034:5010000002",
            ),
        )
        val incomingVideosOnly = listOf(
            Pic(
                thumb = "https://wx1.sinaimg.cn/orj360/006vc1.jpg",
                large = "https://wx1.sinaimg.cn/large/006vc1.jpg",
                videoUrl = "https://f.video.weibocdn.com/o0/v1_hd.mp4",
                durationSec = 25,
                videoFid = "1034:5010000001",
            ),
            Pic(
                thumb = "https://wx1.sinaimg.cn/orj360/006vc2.jpg",
                large = "https://wx1.sinaimg.cn/large/006vc2.jpg",
                videoUrl = "https://f.video.weibocdn.com/o0/v2_hd.mp4",
                durationSec = 30,
                videoFid = "1034:5010000002",
            ),
        )

        val merged = absorbMultiVideoPicCandidate(currentWithPhoto, incomingVideosOnly)
        assertEquals(3, merged.size)
        assertFalse(merged[0].isVideo)
        assertEquals("006staticphoto0001", merged[0].pid)
        assertEquals("https://wx1.sinaimg.cn/orj360/006vc1.jpg", merged[1].thumb)
        assertEquals("https://f.video.weibocdn.com/o0/v1_hd.mp4", merged[1].videoUrl)
        assertEquals(25, merged[1].durationSec)
        assertEquals("https://wx1.sinaimg.cn/orj360/006vc2.jpg", merged[2].thumb)
        assertEquals(30, merged[2].durationSec)
    }

    @Test
    fun dedupeStatusPicsPreservesDistinctFidsAndMergesDuplicateMetadataInOrder() {
        val distinct = listOf(
            Pic(
                thumb = "https://wx1.sinaimg.cn/orj360/samecover.jpg",
                large = "https://wx1.sinaimg.cn/large/samecover.jpg",
                videoUrl = "https://video.weibo.com/show?fid=1034:111111",
                videoFid = "1034:111111",
            ),
            Pic(
                thumb = "https://wx1.sinaimg.cn/orj360/samecover.jpg",
                large = "https://wx1.sinaimg.cn/large/samecover.jpg",
                videoUrl = "https://video.weibo.com/show?fid=1034:222222",
                videoFid = "1034:222222",
            ),
        )
        assertEquals(2, dedupeStatusPics(distinct).size)

        val duplicatedTail = listOf(
            Pic(
                thumb = "",
                large = "",
                videoUrl = "https://video.weibo.com/show?fid=1034:333333",
                videoFid = "1034:333333",
            ),
            Pic(
                thumb = "https://wx1.sinaimg.cn/orj360/photo_mid.jpg",
                large = "https://wx1.sinaimg.cn/large/photo_mid.jpg",
                pid = "photo_mid",
            ),
            Pic(
                thumb = "https://wx1.sinaimg.cn/orj360/v2_cover.jpg",
                large = "https://wx1.sinaimg.cn/large/v2_cover.jpg",
                videoUrl = "https://f.video.weibocdn.com/o0/v2.mp4",
                videoFid = "1034:444444",
            ),
            Pic(
                thumb = "https://wx1.sinaimg.cn/orj360/v1_cover.jpg",
                large = "https://wx1.sinaimg.cn/large/v1_cover.jpg",
                videoUrl = "https://f.video.weibocdn.com/o0/v1.mp4",
                videoTitle = "完整标题",
                durationSec = 45,
                videoFid = "1034:333333",
            ),
        )
        val deduped = dedupeStatusPics(duplicatedTail)
        assertEquals(3, deduped.size)
        assertEquals("1034:333333", deduped[0].videoFid)
        assertEquals("https://f.video.weibocdn.com/o0/v1.mp4", deduped[0].videoUrl)
        assertEquals("https://wx1.sinaimg.cn/orj360/v1_cover.jpg", deduped[0].thumb)
        assertEquals("完整标题", deduped[0].videoTitle)
        assertEquals(45, deduped[0].durationSec)
        assertFalse(deduped[1].isVideo)
        assertEquals("1034:444444", deduped[2].videoFid)
    }

    @Test
    fun statusFromSnapshotDeduplicatesLegacyCachedDuplicateVideos() {
        val legacyStatus = Status(
            id = "5006",
            mid = "5006",
            textHtml = "旧快照重复视频",
            createdAt = "",
            source = "",
            user = null,
            pics = listOf(
                Pic(
                    thumb = "https://wx1.sinaimg.cn/orj360/v1_cover.jpg",
                    large = "https://wx1.sinaimg.cn/large/v1_cover.jpg",
                    videoUrl = "https://f.video.weibocdn.com/o0/v1_ld.mp4",
                ),
                Pic(
                    thumb = "https://wx1.sinaimg.cn/orj360/mid_photo.jpg",
                    large = "https://wx1.sinaimg.cn/large/mid_photo.jpg",
                    pid = "mid_photo",
                ),
                Pic(
                    thumb = "https://wx1.sinaimg.cn/orj360/v1_cover.jpg",
                    large = "https://wx1.sinaimg.cn/large/v1_cover.jpg",
                    videoUrl = "https://f.video.weibocdn.com/o0/v1_hd.mp4",
                    videoFid = "1034:5006000001",
                ),
            ),
        )
        val restored = statusFromSnapshot(statusToSnapshot(legacyStatus))
        assertNotNull(restored)
        assertEquals(2, restored!!.pics.size)
        assertTrue(restored.pics[0].isVideo)
        assertEquals("1034:5006000001", restored.pics[0].videoFid)
        assertFalse(restored.pics[1].isVideo)
    }
}
