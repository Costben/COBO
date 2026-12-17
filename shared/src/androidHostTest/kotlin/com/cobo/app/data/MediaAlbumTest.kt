package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.epochMillisOfDate
import com.cobo.app.platform.epochYear
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaAlbumTest {

    private fun status(
        id: String,
        pics: List<Pic> = emptyList(),
        video: VideoInfo? = null,
        bigPic: BigPicInfo? = null,
        retweeted: Status? = null,
    ) = Status(
        id = id,
        mid = id,
        textHtml = "微博 $id",
        createdAt = "Mon Nov 17 10:00:00 +0800 2026",
        source = "",
        user = User(id = "u1", name = "测试", avatar = ""),
        pics = pics,
        video = video,
        bigPic = bigPic,
        retweeted = retweeted,
    )

    @Test
    fun extractsPhotosLivePhotosVideosAndMixMediaInOrder() {
        val posts = listOf(
            status(
                id = "10",
                pics = listOf(
                    Pic("t1", "l1", pid = "p1"),
                    Pic("t2", "l2", live = "https://video.weibo.com/media/play?livephoto=1.mov", pid = "p2"),
                    Pic("vt", "vl", videoUrl = "https://v.example.com/1.mp4", durationSec = 42, videoFid = "1034:1"),
                ),
            ),
            status(
                id = "20",
                video = VideoInfo(title = "独立视频", cover = "c1", url = "https://v.example.com/2.mp4", durationSec = 125),
            ),
            status(
                id = "30",
                bigPic = BigPicInfo(url = "https://img.example.com/big.jpg"),
            ),
        )

        val all = extractMediaWallItems(posts, includeRetweeted = false, filter = MediaWallFilter.All)
        assertEquals(5, all.size)
        assertFalse(all[0].isVideo)
        assertFalse(all[0].isLivePhoto)
        assertTrue(all[1].isLivePhoto)
        assertTrue(all[2].isVideo)
        assertEquals(42, all[2].durationSec)
        assertEquals("10", (all[2] as MediaWallItem.Video).video.statusId)
        assertTrue(all[3].isVideo)
        assertEquals("20", (all[3] as MediaWallItem.Video).video.statusId)
        assertEquals("https://img.example.com/big.jpg", all[4].thumbUrl)

        val imagesOnly = extractMediaWallItems(posts, includeRetweeted = false, filter = MediaWallFilter.Images)
        assertEquals(3, imagesOnly.size)
        assertTrue(imagesOnly.none { it.isVideo })

        val videosOnly = extractMediaWallItems(posts, includeRetweeted = false, filter = MediaWallFilter.Videos)
        assertEquals(2, videosOnly.size)
        assertTrue(videosOnly.all { it.isVideo })
    }

    @Test
    fun includeRetweetedControlsQuotedMediaAndDedupesSameUrl() {
        val origin = status(
            id = "origin",
            pics = listOf(
                Pic("qt", "ql", pid = "same_pid"),
                Pic("qt2", "ql2", pid = "other_pid"),
            ),
        )
        val wrapper = status(
            id = "wrapper",
            pics = listOf(Pic("wt", "wl", pid = "same_pid")),
            retweeted = origin,
        )

        val profileWall = extractMediaWallItems(listOf(wrapper), includeRetweeted = false)
        assertEquals(1, profileWall.size)

        val favoritesWall = extractMediaWallItems(listOf(wrapper), includeRetweeted = true)
        assertEquals(2, favoritesWall.size)
    }

    @Test
    fun galleryMappingAndDurationFormattingWorkCleanly() {
        val posts = listOf(
            status(
                id = "1",
                pics = listOf(
                    Pic("t1", "l1", pid = "a"),
                    Pic("vt", "vl", videoUrl = "https://v.example.com/v.mp4", videoFid = "1034:9"),
                    Pic("t2", "l2", pid = "b"),
                ),
            ),
        )
        val wall = extractMediaWallItems(posts, includeRetweeted = false)
        val (gallery, indexMap) = mediaWallPhotoGallery(wall)
        assertEquals(2, gallery.size)
        assertEquals(0, indexMap[wall[0].key])
        assertEquals(null, indexMap[wall[1].key])
        assertEquals(1, indexMap[wall[2].key])

        assertEquals("", formatAlbumDuration(0))
        assertEquals("0:05", formatAlbumDuration(5))
        assertEquals("1:05", formatAlbumDuration(65))
        assertEquals("1:01:01", formatAlbumDuration(3661))
    }

    @Test
    fun duplicateStatusIdsProduceUniqueGridKeys() {
        val dup = status(id = "99", pics = listOf(Pic("t", "l", pid = "x")))
        val wall = extractMediaWallItems(listOf(dup, dup), includeRetweeted = false)
        assertEquals(2, wall.size)
        assertEquals(2, wall.map { it.key }.distinct().size)
    }

    @Test
    fun parseProfilePhotoAllPageHandlesCard47AndLivePhotoMetadata() {
        val root = JSONObject().put(
            "data",
            JSONObject()
                .put("cardlistInfo", JSONObject().put("page", 2))
                .put(
                    "cards",
                    JSONArray().put(
                        JSONObject()
                            .put("card_type", 47)
                            .put(
                                "pics",
                                JSONArray()
                                    .put(
                                        JSONObject()
                                            .put("pic_id", "pid_live_1")
                                            .put("pic_small", "https://wx1.sinaimg.cn/orj480/pid_live_1.jpg")
                                            .put("pic_big", "https://wx1.sinaimg.cn/woriginal/pid_live_1.jpg")
                                            .put(
                                                "mblog",
                                                JSONObject()
                                                    .put("id", "5001")
                                                    .put("mid", "5001")
                                                    .put("text", "实况图微博")
                                                    .put("pic_ids", JSONArray().put("pid_live_1"))
                                                    .put(
                                                        "pic_infos",
                                                        JSONObject().put(
                                                            "pid_live_1",
                                                            JSONObject()
                                                                .put("type", "livephoto")
                                                                .put("video", "https://video.weibo.com/media/play?livephoto=live1.mov")
                                                                .put("bmiddle", JSONObject().put("url", "https://wx1.sinaimg.cn/orj360/pid_live_1.jpg"))
                                                                .put("large", JSONObject().put("url", "https://wx1.sinaimg.cn/large/pid_live_1.jpg")),
                                                        ),
                                                    ),
                                            ),
                                    )
                                    .put(
                                        JSONObject()
                                            .put("pic_id", "pid_plain_2")
                                            .put("pic_small", "https://wx2.sinaimg.cn/orj480/pid_plain_2.jpg")
                                            .put("pic_big", "https://wx2.sinaimg.cn/woriginal/pid_plain_2.jpg")
                                            .put("mid", "5002"),
                                    ),
                            ),
                    ),
                ),
        )

        val page = parseProfilePhotoAllPage(root, currentPage = 1, cursorPrefix = "mpa")
        assertEquals(2, page.items.size)
        assertEquals("mpa_p:2", page.nextCursor)
        val first = page.items[0] as MediaWallItem.Photo
        assertTrue(first.isLivePhoto)
        assertEquals("5001", first.status.id)
        val second = page.items[1] as MediaWallItem.Photo
        assertFalse(second.isLivePhoto)
        assertEquals("5002", second.status.id)
        assertEquals("https://wx2.sinaimg.cn/woriginal/pid_plain_2.jpg", second.pic.large)
    }

    @Test
    fun parseProfilePhotoAllPageSupportsSinceIdAndPicItems() {
        val root = JSONObject()
            .put("cardlistInfo", JSONObject().put("since_id", "5367000590843952"))
            .put(
                "cards",
                JSONArray().put(
                    JSONObject()
                        .put("card_type", 47)
                        .put(
                            "pic_items",
                            JSONArray().put(
                                JSONObject()
                                    .put("pic_id", "pid_client_1")
                                    .put("pic_small", "https://wx1.sinaimg.cn/orj480/pid_client_1.jpg")
                                    .put("pic_big", "https://wx1.sinaimg.cn/large/pid_client_1.jpg")
                                    .put("mid", "6001"),
                            ),
                        ),
                ),
            )

        val page = parseProfilePhotoAllPage(root, currentPage = 1, cursorPrefix = "cpa")
        assertEquals(1, page.items.size)
        assertEquals("cpa_s:5367000590843952", page.nextCursor)
        assertEquals("6001", page.items[0].status.id)
    }

    @Test
    fun multiVideoMixMediaStatusExtractsEveryVideoInPost() {
        val raw = JSONObject()
            .put("idstr", "7001")
            .put("text", "双视频混排微博")
            .put("user", JSONObject().put("idstr", "u1").put("screen_name", "测试"))
            .put(
                "mix_media_info",
                JSONObject().put(
                    "items",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("type", "video")
                                .put("id", "1034:7001001")
                                .put(
                                    "data",
                                    JSONObject()
                                        .put("title", "视频一")
                                        .put("page_pic", JSONObject().put("url", "https://img/v1.jpg"))
                                        .put("media_info", JSONObject().put("stream_url", "https://video/v1.mp4").put("duration", 15)),
                                ),
                        )
                        .put(
                            JSONObject()
                                .put("type", "video")
                                .put("id", "1034:7001002")
                                .put(
                                    "data",
                                    JSONObject()
                                        .put("title", "视频二")
                                        .put("page_pic", JSONObject().put("url", "https://img/v2.jpg")),
                                ),
                        ),
                ),
            )
        val parsed = Status.from(raw)!!
        val (videos, _) = extractProfileVideoWallItems("u1", FeedPage(listOf(parsed), "next"))
        assertEquals(2, videos.size)
        assertEquals("1034:7001001", (videos[0] as MediaWallItem.Video).video.fid)
        assertEquals("1034:7001002", (videos[1] as MediaWallItem.Video).video.fid)
    }

    @Test
    fun parseProfileImageWallPageExtractsPidsAndSinceId() {
        val root = JSONObject().put(
            "data",
            JSONObject()
                .put("since_id", "5361_cursor")
                .put(
                    "list",
                    JSONArray()
                        .put(JSONObject().put("pid", "001abc").put("mid", "9001").put("type", "pic"))
                        .put(JSONObject().put("pid", "001abc").put("mid", "9001").put("type", "pic"))
                        .put(JSONObject().put("pid", "002def").put("mid", "9002").put("type", "livephoto").put("video", "https://v.example.com/live.mov")),
                ),
        )

        val page = parseProfileImageWallPage(root)
        assertEquals(2, page.items.size)
        assertEquals("iw:5361_cursor", page.nextCursor)
        assertEquals("9001", page.items[0].status.id)
        assertTrue(page.items[1].isLivePhoto)
    }

    @Test
    fun extractProfileVideoWallItemsDropsForeignRecommendations() {
        val ownerVideo = status(
            id = "100",
            video = VideoInfo(title = "本人视频", cover = "c1", url = "https://v.example.com/1.mp4", fid = "1034:1", statusId = "100"),
        )
        val foreign1 = ownerVideo.copy(id = "101", mid = "101", user = User(id = "other1", name = "路人1", avatar = ""))
        val foreign2 = ownerVideo.copy(id = "102", mid = "102", user = User(id = "other2", name = "路人2", avatar = ""))

        val (items, next) = extractProfileVideoWallItems("u1", FeedPage(listOf(ownerVideo, foreign1, foreign2), "next_cursor"))
        assertEquals(1, items.size)
        assertEquals("100", items[0].status.id)
        assertNull(next)
    }

    @Test
    fun dedupTokenIgnoresChangingSignatureParamsAndCdnHosts() {
        val v1 = MediaWallItem.Video(
            key = "v1",
            status = status("1"),
            video = VideoInfo(
                title = "t",
                cover = "https://wx1.sinaimg.cn/orj480/c1.jpg?Expires=111",
                url = "https://f.video.weibocdn.com/o0/Wc2V7n5Ilx08srikZZyE01041200kjRU0E010.mp4?Expires=111&ssig=AAA",
            ),
        )
        val v2 = MediaWallItem.Video(
            key = "v2",
            status = status("1"),
            video = VideoInfo(
                title = "t",
                cover = "https://wx2.sinaimg.cn/orj480/c1.jpg?Expires=222",
                url = "https://g.us.sinaimg.cn/o0/Wc2V7n5Ilx08srikZZyE01041200kjRU0E010.mp4?Expires=222&ssig=BBB",
            ),
        )
        assertEquals(mediaWallDedupToken(v1), mediaWallDedupToken(v2))
    }

    @Test
    fun downgradedClientMultiVideoPostPromotesUrlStructVideosIntoGrid() {
        val raw = JSONObject()
            .put("idstr", "5225411539636791")
            .put("text", "帮我选一个发抖音 http://t.cn/v1 http://t.cn/v2")
            .put("user", JSONObject().put("idstr", "7420226325").put("screen_name", "2026接utd"))
            .put(
                "page_info",
                JSONObject()
                    .put("type", "video")
                    .put("object_id", "1034:5225411265888289")
                    .put("page_pic", JSONObject().put("url", "https://img/v1.jpg"))
                    .put("media_info", JSONObject().put("stream_url", "https://f.video.weibocdn.com/o0/v1.mp4").put("duration", 25)),
            )
            .put(
                "url_struct",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("url_title", "视频一")
                            .put("short_url", "http://t.cn/v1")
                            .put("ori_url", "sinaweibo://video/vvs?object_id=1034%3A5225411265888289"),
                    )
                    .put(
                        JSONObject()
                            .put("url_title", "视频二")
                            .put("short_url", "http://t.cn/v2")
                            .put("ori_url", "sinaweibo://video/vvs?object_id=1034%3A5225411366551579"),
                    ),
            )

        val parsed = Status.from(raw)!!
        assertNull(parsed.video)
        assertEquals(2, parsed.pics.size)
        assertTrue(parsed.pics.all { it.isVideo })
        assertEquals("1034:5225411265888289", parsed.pics[0].videoFid)
        assertEquals("1034:5225411366551579", parsed.pics[1].videoFid)
    }

    @Test
    fun mobileMultiVideoPicsDoNotDuplicatePrimaryPageInfoVideo() {
        val raw = JSONObject()
            .put("idstr", "5225411539636791")
            .put("text", "帮我选一个发抖音")
            .put(
                "pics",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("pid", "p1")
                            .put("url", "https://img/p1.jpg")
                            .put("type", "video")
                            .put("duration", 25)
                            .put("videoSrc", "https://f.video.weibocdn.com/o0/v1.mp4?Expires=1&ssig=a"),
                    )
                    .put(
                        JSONObject()
                            .put("pid", "p2")
                            .put("url", "https://img/p2.jpg")
                            .put("type", "video")
                            .put("duration", 26)
                            .put("videoSrc", "https://f.video.weibocdn.com/o0/v2.mp4?Expires=1&ssig=b"),
                    ),
            )
            .put(
                "page_info",
                JSONObject()
                    .put("type", "video")
                    .put("object_id", "1034:5225411265888289")
                    .put("page_pic", JSONObject().put("url", "https://img/p1.jpg"))
                    .put("media_info", JSONObject().put("stream_url", "https://f.video.weibocdn.com/o0/v1.mp4?Expires=2&ssig=c").put("duration", 25)),
            )

        val parsed = Status.from(raw)!!
        assertNull(parsed.video)
        assertEquals(2, parsed.pics.size)
        assertEquals("1034:5225411265888289", parsed.pics[0].videoFid)
    }

    @Test
    fun superTopicAndWebLinksInUrlStructAreNeverMistakenForVideos() {
        val raw = JSONObject()
            .put("idstr", "5369885504832384")
            .put("text", "2026/27赛季英超第12轮转播信息 http://t.cn/AXp5gyp1 #英超[超话]#")
            .put("pic_ids", JSONArray().put("0041L2zSgy1ijgrxiukadj60u01hc11g02"))
            .put(
                "url_struct",
                JSONArray()
                    .put(
                        JSONObject()
                            .put("url_title", "网页链接")
                            .put("short_url", "http://t.cn/AXp5gyp1")
                            .put("ori_url", "https://m.miguvideo.com/m/home/d41f29dcb45c453da301a8069c516595"),
                    )
                    .put(
                        JSONObject()
                            .put("url_title", "英超超话")
                            .put("ori_url", "sinaweibo://pageinfo?containerid=1008086c62665ba777fd19db5c71c7b94fcce5")
                            .put("actionlog", JSONObject().put("oid", "1022:1008086c62665ba777fd19db5c71c7b94fcce5")),
                    ),
            )

        val parsed = Status.from(raw)!!
        assertNull(parsed.video)
        assertEquals(1, parsed.pics.size)
        assertTrue(parsed.pics.none { it.isVideo })
    }

    // C14: 按时间分组时按当前年份/跨年份拆出月份标题，并保留连续看图全量索引与无时间戳回退
    @Test
    fun groupsMediaWallItemsByMonthPreservingOrderAndGalleryIndex() {
        val now2026 = epochMillisOfDate(2026, 12, 17)
        val decStatus = status(id = "1", pics = listOf(Pic("t1", "l1", pid = "p1")))
            .copy(createdAt = "Thu Dec 17 08:00:00 +0800 2026")
        val novStatus = status(id = "2", pics = listOf(Pic("t2", "l2", pid = "p2")))
            .copy(createdAt = "Tue Nov 17 10:00:00 +0800 2026")
        val prevYearStatus = status(id = "3", pics = listOf(Pic("t3", "l3", pid = "p3")))
            .copy(createdAt = "Wed Dec 10 10:00:00 +0800 2025")

        val items = extractMediaWallItems(
            listOf(decStatus, novStatus, prevYearStatus),
            includeRetweeted = false,
            filter = MediaWallFilter.Images,
        )
        val groups = groupMediaWallItemsByMonth(items, nowMillis = now2026)
        assertEquals(listOf("12月", "11月", "2025年12月"), groups.map { it.title })
        assertEquals(listOf(1, 1, 1), groups.map { it.items.size })

        val (pics, indexByKey) = mediaWallPhotoGallery(items)
        assertEquals(3, pics.size)
        assertEquals(2, indexByKey[groups[2].items.first().key])

        // 全列表无时间戳时回退为空标题单组，避免显示无意义的「未知时间」分组头
        val undated = listOf(
            MediaWallItem.Photo(
                key = "u1",
                status = decStatus.copy(createdAt = ""),
                pic = Pic("t", "l", pid = "px"),
            ),
        )
        val undatedGroups = groupMediaWallItemsByMonth(undated, nowMillis = now2026)
        assertEquals(1, undatedGroups.size)
        assertEquals("", undatedGroups[0].title)
    }

    @Test
    fun parseProfileImageWallPageCapturesTimelineMonthOrTimestampFallback() {
        val root = JSONObject().put(
            "data",
            JSONObject()
                .put("since_id", "cursor_1")
                .put(
                    "list",
                    JSONArray()
                        .put(
                            JSONObject()
                                .put("pid", "001abc")
                                .put("mid", "9001")
                                .put("timeline_year", "2026")
                                .put("timeline_month", "12"),
                        )
                        .put(
                            JSONObject()
                                .put("pid", "002def")
                                .put("mid", "9002")
                                .put("time", 1763344800L),
                        ),
                ),
        )
        val page = parseProfileImageWallPage(root)
        val expected2026Dec = if (epochYear(currentTimeMillis()) == 2026) "12月" else "2026年12月"
        val groups = groupMediaWallItemsByMonth(page.items, nowMillis = currentTimeMillis())
        assertEquals(2, groups.size)
        assertEquals(expected2026Dec, groups[0].title)
        assertTrue(groups[1].title.endsWith("11月"))
    }

    // C14: photoall 容器的 mblog 往往不带 created_at，需通过 64 位 mid 反推精确月份实现相册按月分组
    @Test
    fun parseProfilePhotoAllPageWithoutCreatedAtGroupsByWeiboMidTimestamp() {
        val now2026 = epochMillisOfDate(2026, 12, 17)
        val root = JSONObject().put(
            "data",
            JSONObject().put(
                "cards",
                JSONArray().put(
                    JSONObject()
                        .put("card_type", 47)
                        .put(
                            "pics",
                            JSONArray()
                                .put(
                                    JSONObject()
                                        .put("pic_id", "p_dec")
                                        .put("pic_small", "https://wx1.sinaimg.cn/orj480/p_dec.jpg")
                                        .put("mblog", JSONObject().put("id", "5377128535164516").put("mid", "5377128535164516")),
                                )
                                .put(
                                    JSONObject()
                                        .put("pic_id", "p_aug25")
                                        .put("pic_small", "https://wx1.sinaimg.cn/orj480/p_aug25.jpg")
                                        .put("mblog", JSONObject().put("id", "5200978695689950").put("mid", "5200978695689950")),
                                )
                                .put(
                                    JSONObject()
                                        .put("pic_id", "p_jun23")
                                        .put("pic_small", "https://wx1.sinaimg.cn/orj480/p_jun23.jpg")
                                        .put("mid", "4916451246868313"),
                                ),
                        ),
                ),
            ),
        )
        val page = parseProfilePhotoAllPage(root, currentPage = 1, cursorPrefix = "mpa")
        val groups = groupMediaWallItemsByMonth(page.items, nowMillis = now2026)
        assertEquals(listOf("12月", "2025年8月", "2023年6月"), groups.map { it.title })
    }

    // C17: 月份快速跳转目标定位需精确计算月份头在 3 列网格中的 LazyColumn 索引，并在空月份时回落最近较早月份
    @Test
    fun findMediaWallJumpTargetMatchesExactMonthAndNearestOlderMonthWithOffset() {
        val now2026 = epochMillisOfDate(2026, 12, 17)
        val decItems = (1..4).map { idx ->
            MediaWallItem.Photo(
                key = "dec_$idx",
                pic = Pic(thumb = "t", large = "l"),
                status = status("5377128535164516").copy(
                    createdAt = "2026-12-0$idx 10:00",
                ),
            )
        }
        val augItems = (1..2).map { idx ->
            MediaWallItem.Video(
                key = "aug_$idx",
                video = VideoInfo(title = "v$idx", cover = "c", url = "https://v/$idx.mp4", fid = "f$idx", statusId = "s$idx"),
                status = status("5200978695689950").copy(
                    createdAt = "2025-08-05 10:00",
                ),
            )
        }
        val junItems = listOf(
            MediaWallItem.Photo(
                key = "jun_1",
                pic = Pic(thumb = "t", large = "l"),
                status = status("4916451246868313").copy(
                    createdAt = "2023-06-01 10:00",
                ),
            ),
        )
        val allItems = decItems + augItems + junItems
        assertEquals(MediaWallYearMonth(2026, 12), resolveMediaWallItemYearMonth(decItems[0], now2026))
        assertEquals(MediaWallYearMonth(2025, 8), resolveMediaWallItemYearMonth(augItems[0], now2026))

        val groups = groupMediaWallItemsByMonth(allItems, nowMillis = now2026)
        assertEquals(3, groups.size)

        // dec: 1 header + 2 rows (4 items -> 2 rows) = 3 items in LazyColumn
        val exactAug = findMediaWallJumpTarget(groups, MediaWallYearMonth(2025, 8), headerOffsetInList = 0)
        assertNotNull(exactAug)
        assertTrue(exactAug!!.exact)
        assertEquals(3, exactAug.listItemIndex)

        // aug: 1 header + 1 row = 2 items -> jun starts at index 3 + 2 = 5 (or 6 with banner offset=1)
        val fallbackOct2024 = findMediaWallJumpTarget(groups, MediaWallYearMonth(2024, 10), headerOffsetInList = 1)
        assertNotNull(fallbackOct2024)
        assertFalse(fallbackOct2024!!.exact)
        assertEquals(MediaWallYearMonth(2023, 6), fallbackOct2024.group.yearMonth)
        assertEquals(6, fallbackOct2024.listItemIndex)
    }

    // C18: 识别博主设置的可访问时间提示与注册时间，并在月份选择器中隐藏超出范围的更早年份
    @Test
    fun resolveEffectiveMediaAccessRangeRespectsVisibilityScopeAndEndedFeed() {
        val now2026 = epochMillisOfDate(2026, 12, 17)
        assertEquals(
            MediaWallYearMonth(2025, 12),
            parseWeiboVisibilityScopeMinYearMonth("博主设置仅展示一年内的微博", now2026),
        )
        assertEquals(
            MediaWallYearMonth(2026, 6),
            parseWeiboVisibilityScopeMinYearMonth("博主设置仅展示半年内的微博", now2026),
        )
        assertEquals(
            MediaWallYearMonth(2026, 12),
            parseWeiboVisibilityScopeMinYearMonth("仅展示最近三天微博", now2026),
        )
        assertNull(parseWeiboVisibilityScopeMinYearMonth("长按任意缩略图可查看原微博", now2026))
        assertEquals(MediaWallYearMonth(2016, 10), parseProfileCreatedYearMonth("2016-10-20 10:16:28"))

        val tipsRoot = JSONObject()
            .put("ok", 1)
            .put("bottom_tips_visible", true)
            .put("bottom_tips_text", "博主设置仅展示一年内的微博")
        assertEquals("博主设置仅展示一年内的微博", extractBottomTipsText(tipsRoot))

        val oneYearRange = resolveEffectiveMediaAccessRange(
            todayYear = 2026,
            todayMonth = 12,
            loadedYearMonths = setOf(MediaWallYearMonth(2026, 12)),
            accessWindow = ProfileMediaAccessWindow(
                minYearMonth = MediaWallYearMonth(2025, 12),
                reasonText = "博主设置仅展示一年内的微博",
            ),
            minLoadedYearMonthWhenEnded = null,
        )
        assertEquals(listOf(2026, 2025), oneYearRange.years)
        assertEquals(MediaWallYearMonth(2025, 12), oneYearRange.minYearMonth)
        assertEquals("博主设置仅展示一年内的微博", oneYearRange.reasonText)

        // 当已加载到末尾且最早视频在 2026-01 时，进一步收敛到 [2026]
        val endedVideoRange = resolveEffectiveMediaAccessRange(
            todayYear = 2026,
            todayMonth = 12,
            loadedYearMonths = setOf(MediaWallYearMonth(2026, 11), MediaWallYearMonth(2026, 1)),
            accessWindow = ProfileMediaAccessWindow(
                minYearMonth = MediaWallYearMonth(2025, 12),
                reasonText = "博主设置仅展示一年内的微博",
            ),
            minLoadedYearMonthWhenEnded = MediaWallYearMonth(2026, 1),
        )
        assertEquals(listOf(2026), endedVideoRange.years)
        assertEquals(MediaWallYearMonth(2026, 1), endedVideoRange.minYearMonth)

        val unrestrictedRange = resolveEffectiveMediaAccessRange(
            todayYear = 2026,
            todayMonth = 12,
            loadedYearMonths = setOf(MediaWallYearMonth(2026, 12)),
            accessWindow = null,
            minLoadedYearMonthWhenEnded = null,
        )
        assertEquals((2026 downTo 2010).toList(), unrestrictedRange.years)
    }

    // C20: 仅展示确实存在数据的年份与月份，且连续列表已加载到的头部空月不再重复发网络探针
    @Test
    fun resolveMediaPickerAvailabilityKeepsOnlyPopulatedYearsAndMonths() {
        val loaded = setOf(
            MediaWallYearMonth(2026, 11),
            MediaWallYearMonth(2026, 8),
            MediaWallYearMonth(2024, 3),
        )
        val ended = resolveMediaPickerAvailability(
            todayYear = 2026,
            todayMonth = 12,
            loadedYearMonths = loaded,
            feedEnded = true,
            accessWindow = ProfileMediaAccessWindow(minYearMonth = MediaWallYearMonth(2018, 1)),
        )
        assertTrue(ended.exactYearsKnown)
        assertEquals(listOf(2026, 2024), ended.years)
        assertEquals(listOf(8, 11), ended.monthsByYear[2026])
        assertEquals(listOf(3), ended.monthsByYear[2024])
        assertNull(ended.monthsByYear[2025])

        val probed = resolveMediaPickerAvailability(
            todayYear = 2026,
            todayMonth = 12,
            loadedYearMonths = setOf(MediaWallYearMonth(2026, 12)),
            feedEnded = false,
            accessWindow = ProfileMediaAccessWindow(
                minYearMonth = MediaWallYearMonth(2025, 12),
                reasonText = "博主设置仅展示一年内的微博",
            ),
            knownYears = setOf(2026),
            knownMonthsByYear = mapOf(2026 to setOf(1, 5, 11, 12)),
        )
        assertEquals(listOf(2026), probed.years)
        assertEquals(listOf(1, 5, 11, 12), probed.monthsByYear[2026])

        assertNull(
            computeInitialMediaMonthProbeUpperBound(
                targetYear = 2026,
                minMonth = 1,
                maxMonth = 12,
                loadedContiguousOldest = MediaWallYearMonth(2025, 11),
            ),
        )
        assertEquals(
            7,
            computeInitialMediaMonthProbeUpperBound(
                targetYear = 2026,
                minMonth = 1,
                maxMonth = 12,
                loadedContiguousOldest = MediaWallYearMonth(2026, 8),
            ),
        )
    }

    // C23: 同一微博内多视频/多图聚合为单张瀑布流卡片，保留首项、堆叠数量、配文与分栏跳转索引
    @Test
    fun waterfallAggregateClustersByPostDistributesColumnsAndComputesJumpIndex() {
        val multiVideoStatus = status(
            id = "mv1",
            pics = listOf(
                Pic("c1", "c1", videoUrl = "https://v.example.com/1.mp4", durationSec = 15, videoFid = "1034:1"),
                Pic("c2", "c2", videoUrl = "https://v.example.com/2.mp4", durationSec = 32, videoFid = "1034:2"),
            ),
        ).copy(textHtml = "<p>一条微博发了&nbsp;两个合成视频</p><br/><span>第二行说明</span>")

        val singleVideoStatus = status(
            id = "sv1",
            video = VideoInfo(title = "单视频", cover = "sc1", url = "https://v.example.com/single.mp4", durationSec = 60),
        )

        val videoItems = extractMediaWallItems(
            statuses = listOf(multiVideoStatus, singleVideoStatus),
            includeRetweeted = false,
            filter = MediaWallFilter.Videos,
        )
        assertEquals(3, videoItems.size)
        val videoClusters = aggregateMediaWallItemsByPost(videoItems)
        assertEquals(2, videoClusters.size)
        assertEquals("post:mv1", videoClusters[0].key)
        assertEquals(2, videoClusters[0].items.size)
        assertTrue(videoClusters[0].primary is MediaWallItem.Video)
        assertEquals(15, videoClusters[0].primary.durationSec)
        assertEquals("一条微博发了 两个合成视频 第二行说明", videoClusters[0].caption)
        assertEquals(1, videoClusters[1].items.size)

        val multiPhotoStatus = status(
            id = "mp1",
            pics = listOf(
                Pic("t1", "l1", pid = "p1", width = 1200, height = 1600),
                Pic("t2", "l2", pid = "p2", width = 1000, height = 1000),
                Pic("t3", "l3", pid = "p3", width = 1600, height = 900),
            ),
        ).copy(createdAt = "Tue Oct 06 10:00:00 +0800 2026")
        val photoItems = extractMediaWallItems(
            statuses = listOf(multiPhotoStatus),
            includeRetweeted = false,
            filter = MediaWallFilter.Images,
        )
        val photoClusters = aggregateMediaWallItemsByPost(photoItems)
        assertEquals(1, photoClusters.size)
        assertEquals(3, photoClusters[0].items.size)
        assertEquals(0.75f, photoClusters[0].aspectRatio, 0.001f)

        val combined = videoClusters + photoClusters
        assertEquals(3, combined.size)

        val novItems = extractMediaWallItems(
            statuses = (1..12).map { idx ->
                status(
                    id = "nov_$idx",
                    pics = listOf(
                        Pic("t${idx}a", "l${idx}a", pid = "p${idx}a"),
                        Pic("t${idx}b", "l${idx}b", pid = "p${idx}b"),
                    ),
                )
            },
            includeRetweeted = false,
            filter = MediaWallFilter.Images,
        )
        val octItems = photoItems
        val groups = groupMediaWallItemsByMonth(novItems + octItems)
        // Nov 有 12 个聚合卡片 + 1 个月标题 = 13；offset=1 时 Oct 标题位于 LazyVerticalStaggeredGrid 索引 14
        val octTarget = findMediaWallJumpTarget(
            groups = groups,
            target = MediaWallYearMonth(2026, 10),
            headerOffsetInList = 1,
            waterfallAggregate = true,
        )
        assertNotNull(octTarget)
        assertTrue(octTarget!!.exact)
        assertEquals(14, octTarget.listItemIndex)

        // C14 / C23: 悬浮月份胶囊仅在当前月份的列表内标题滑出顶部后展示
        assertNull(
            resolveStickyMediaMonthGroup(
                groups = groups,
                topVisibleIndex = 1,
                topVisibleOffsetPx = 0,
                headerOffsetInList = 1,
                waterfallAggregate = true,
            ),
        )
        assertEquals(
            groups[0],
            resolveStickyMediaMonthGroup(
                groups = groups,
                topVisibleIndex = 3,
                topVisibleOffsetPx = -120,
                headerOffsetInList = 1,
                waterfallAggregate = true,
            ),
        )
        assertEquals(
            groups[1],
            resolveStickyMediaMonthGroup(
                groups = groups,
                topVisibleIndex = 15,
                topVisibleOffsetPx = -30,
                headerOffsetInList = 1,
                waterfallAggregate = true,
            ),
        )

        val prepared = prepareMediaWallData(
            items = novItems + octItems,
            groupByTime = true,
            waterfallAggregate = true,
            headerOffsetInList = 1,
        )
        assertEquals(2, prepared.sections.size)
        assertEquals(12, prepared.sections[0].displayCount)
        assertEquals(1, prepared.sections[1].displayCount)
        assertEquals(14, prepared.sections[1].headerIdx)
        assertNull(resolveStickyMediaMonthSectionFast(prepared.sections, topVisibleIndex = 1, topVisibleOffsetPx = 0))
        assertEquals(
            groups[0],
            resolveStickyMediaMonthSectionFast(prepared.sections, topVisibleIndex = 3, topVisibleOffsetPx = -120)?.group,
        )
        assertEquals(
            groups[1],
            resolveStickyMediaMonthSectionFast(prepared.sections, topVisibleIndex = 15, topVisibleOffsetPx = -30)?.group,
        )
    }
}
