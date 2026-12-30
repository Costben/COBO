package com.cobo.app.screen

import com.cobo.app.data.Pic
import com.cobo.app.data.Status
import com.cobo.app.data.VideoDefaultQuality
import com.cobo.app.data.VideoInfo
import com.cobo.app.data.VideoTopBarButton
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.CutoutRectDp
import com.cobo.app.platform.PlatformOrientation
import com.cobo.app.platform.ScreenCornerRadiiDp
import com.cobo.app.platform.resolveVideoChromeInsets
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoSupportTest {

    @Test
    fun extractsWeiboFidAndBilibiliBvid() {
        assertEquals(
            "1034:5000123456",
            extractWeiboVideoFid("https://video.weibo.com/show?fid=1034:5000123456"),
        )
        assertEquals(
            "1034:5000123456",
            extractWeiboVideoFid("https://weibo.com/tv/show/1034:5000123456?from=old_pc"),
        )
        assertEquals(
            "BV1xx411c7mD",
            extractBilibiliBvid("https://www.bilibili.com/video/BV1xx411c7mD/?p=1"),
        )
        assertNull(extractBilibiliBvid("https://www.iqiyi.com/v_19rr7abcde.html"))
    }

    @Test
    fun extractsHtmlVideoUrlFromMetaAndVideoTag() {
        val html = """
            <html><head>
            <meta property="og:video:url" content="https://cdn.example.com/video/sample.mp4?a=1&amp;b=2" />
            </head><body></body></html>
        """.trimIndent()
        assertEquals(
            "https://cdn.example.com/video/sample.mp4?a=1&b=2",
            extractHtmlVideoUrl(html, "https://m.example.com/play"),
        )
    }

    @Test
    fun parsesM3u8MasterAndSegmentPlaylists() {
        val master = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=800000
            low/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=2400000
            high/index.m3u8
        """.trimIndent()
        val parsedMaster = parseM3u8Playlist(master, "https://cdn.example.com/v/master.m3u8")
        assertEquals("https://cdn.example.com/v/high/index.m3u8", parsedMaster.variantUrl)

        val media = """
            #EXTM3U
            #EXT-X-KEY:METHOD=AES-128,URI="key.bin",IV=0x01020304
            seg0.ts
            seg1.ts
        """.trimIndent()
        val parsedMedia = parseM3u8Playlist(media, "https://cdn.example.com/v/high/index.m3u8")
        assertEquals("AES-128", parsedMedia.keyMethod)
        assertEquals("https://cdn.example.com/v/high/key.bin", parsedMedia.keyUri)
        assertEquals("01020304", parsedMedia.keyIvHex)
        assertEquals(
            listOf(
                "https://cdn.example.com/v/high/seg0.ts",
                "https://cdn.example.com/v/high/seg1.ts",
            ),
            parsedMedia.segments,
        )
    }

    @Test
    fun detectsIqiyiM3u8StreamAndWeiboReferer() {
        val iqiyiTmts = "https://cache.m.iqiyi.com/tmts/5764865138999700/abc/?type=m3u8&qdv=1"
        assertTrue(isM3u8Stream(iqiyiTmts))
        assertTrue(isSniffableMediaUrl(iqiyiTmts))
        assertFalse(isDirectVideoStream(iqiyiTmts))
        assertEquals(
            "https://weibo.com/",
            defaultRefererFor("https://f.video.weibocdn.com/o0/abc.mp4?Expires=1"),
        )
        assertEquals("", defaultRefererFor("https://cdn.example.com/video.mp4"))
    }

    @Test
    fun formatsVideoTimestamps() {
        assertEquals("00:00", formatVideoTime(-500L))
        assertEquals("00:05", formatVideoTime(5_400L))
        assertEquals("03:05", formatVideoTime(185_000L))
        assertEquals("1:01:05", formatVideoTime(3_665_000L))
    }

    @Test
    fun calculatesHorizontalScrubTargetWithinBounds() {
        // 60s video dragged halfway right (+500 / 1000) -> +30s
        assertEquals(40_000L, calculateHorizontalScrubTargetMs(10_000L, 500f, 1000f, 60_000L))
        // 300s video caps full-width span at 90s -> +45s for half screen
        assertEquals(55_000L, calculateHorizontalScrubTargetMs(10_000L, 500f, 1000f, 300_000L))
        // Clamps to [0, duration]
        assertEquals(0L, calculateHorizontalScrubTargetMs(5_000L, -500f, 1000f, 60_000L))
        assertEquals(60_000L, calculateHorizontalScrubTargetMs(50_000L, 500f, 1000f, 60_000L))
    }

    @Test
    fun parsesWeiboLiveRoomPayloadsAcrossStatuses() {
        val id = "1022:2321325160873118269706"
        val activeJson = JSONObject(
            """
            {
              "code": 100000,
              "data": {
                "item": {
                  "title": "晚间新闻直播",
                  "status": 1,
                  "watch_limit_info": {"type": 0},
                  "stream_info": {
                    "pull": {
                      "live_origin_hls_url": "http://al.pull.live.weibo.com/live/room.m3u8",
                      "live_origin_flv_url": "http://plwb02.live.weibo.com/alicdn/room.flv"
                    }
                  }
                }
              }
            }
            """.trimIndent(),
        )
        val active = parseWeiboLiveRoomJson(activeJson, id) as ResolvedVideo.DirectStream
        assertTrue(active.isLive)
        assertEquals("晚间新闻直播", active.title)
        assertEquals("https://al.pull.live.weibo.com/live/room.m3u8", active.url)
        assertEquals("https://plwb02.live.weibo.com/alicdn/room.flv", active.fallbackUrl)

        val replayJson = JSONObject(
            """
            {
              "code": 100000,
              "data": {
                "status": 3,
                "replay_origin_url": "http://live.video.weibocdn.com/replay_index.m3u8",
                "user_info": {"screen_name": "主播A"}
              }
            }
            """.trimIndent(),
        )
        val replay = parseWeiboLiveRoomJson(replayJson, id) as ResolvedVideo.DirectStream
        assertFalse(replay.isLive)
        assertEquals("主播A的直播", replay.title)
        assertEquals("https://live.video.weibocdn.com/replay_index.m3u8", replay.url)

        val notStartedJson = JSONObject(
            """
            {
              "code": 100000,
              "data": {
                "status": 0,
                "title": "预告直播"
              }
            }
            """.trimIndent(),
        )
        val unavailable = parseWeiboLiveRoomJson(notStartedJson, id) as ResolvedVideo.LiveUnavailable
        assertEquals("直播未开始", unavailable.message)
        assertEquals("https://weibo.com/l/wblive/m/show/$id", unavailable.webUrl)

        val appOnlyJson = JSONObject(
            """
            {
              "code": 100000,
              "data": {
                "status": 1,
                "watch_limit_info": {"type": 1}
              }
            }
            """.trimIndent(),
        )
        val restricted = parseWeiboLiveRoomJson(appOnlyJson, id) as ResolvedVideo.LiveUnavailable
        assertEquals("该直播需在微博官方客户端观看", restricted.message)

        val notExistsJson = JSONObject(
            """
            {
              "code": 999999,
              "msg": "LiveRoom does not exists! ($id).",
              "error_code": 27401,
              "data": []
            }
            """.trimIndent(),
        )
        val missing = parseWeiboLiveRoomJson(notExistsJson, id) as ResolvedVideo.LiveUnavailable
        assertEquals("该直播已结束或直播间已关闭", missing.message)

        // 用户不存在或其他非房间不存在错误应返回 null，以便继续尝试 room/play 等兜底接口
        val apiErrorJson = JSONObject("""{"code":999999,"msg":"User does not exists!","error_code":20003,"data":[]}""")
        assertNull(parseWeiboLiveRoomJson(apiErrorJson, id))

        // 状态仍为 1 或 2 但实际已有回放地址时，应优先识别为回放（isLive = false）
        val staleLiveWithReplay = JSONObject(
            """
            {
              "code": 100000,
              "data": {
                "status": 1,
                "title": "回放已生成但状态未更新",
                "stream_info": {
                  "pull": {"live_origin_hls_url": "http://al.pull.live.weibo.com/live/stale.m3u8"},
                  "replay_url": {"hd": "http://live.video.weibocdn.com/replay_ready.mp4"}
                }
              }
            }
            """.trimIndent(),
        )
        val parsedStale = parseWeiboLiveRoomJson(staleLiveWithReplay, id) as ResolvedVideo.DirectStream
        assertFalse(parsedStale.isLive)
        assertEquals("https://live.video.weibocdn.com/replay_ready.mp4", parsedStale.url)

        val endedWithBoth = JSONObject(
            """
            {
              "code": 100000,
              "data": {
                "status": 2,
                "replay_hd": "http://live.video.weibocdn.com/replay_hd.m3u8",
                "stream_info": {
                  "pull": {"live_origin_hls_url": "http://al.pull.live.weibo.com/live/dead.m3u8"}
                }
              }
            }
            """.trimIndent(),
        )
        val parsedEndedBoth = parseWeiboLiveRoomJson(endedWithBoth, id) as ResolvedVideo.DirectStream
        assertFalse(parsedEndedBoth.isLive)
        assertEquals("https://live.video.weibocdn.com/replay_hd.m3u8", parsedEndedBoth.url)
    }

    @Test
    fun classifiesProbedStreamsByMagicBytesAndHlsEndlist() {
        val base = ResolvedVideo.DirectStream(
            url = "https://live.video.weibocdn.com/001DEXcplx08ejI3Oi48010f1200f6iU0E01a",
            isLive = true,
        )
        assertNull(classifyProbedStreamMedia(base, code = 403, contentType = "", bodyBytes = ByteArray(0)))
        assertNull(classifyProbedStreamMedia(base, code = 404, contentType = "", bodyBytes = ByteArray(0)))
        assertNull(
            classifyProbedStreamMedia(
                base,
                code = 200,
                contentType = "text/html; charset=utf-8",
                bodyBytes = "<html>error</html>".encodeToByteArray(),
            ),
        )
        assertNull(
            classifyProbedStreamMedia(
                base,
                code = 200,
                contentType = "application/json",
                bodyBytes = """{"error":"expired"}""".encodeToByteArray(),
            ),
        )

        val mp4Header = byteArrayOf(0, 0, 0, 20, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())
        val mp4Result = classifyProbedStreamMedia(base, code = 206, contentType = "application/octet-stream", bodyBytes = mp4Header)!!
        assertFalse(mp4Result.isLive)
        assertEquals("video/mp4", mp4Result.mimeTypeHint)

        val vodM3u8 = "#EXTM3U\n#EXT-X-TARGETDURATION:10\n#EXTINF:10.0,\nseg0.ts\n#EXT-X-ENDLIST\n".encodeToByteArray()
        val vodHlsResult = classifyProbedStreamMedia(base, code = 200, contentType = "application/vnd.apple.mpegurl", bodyBytes = vodM3u8)!!
        assertFalse(vodHlsResult.isLive)
        assertEquals("application/x-mpegURL", vodHlsResult.mimeTypeHint)

        val liveM3u8 = "#EXTM3U\n#EXT-X-MEDIA-SEQUENCE:101\n#EXTINF:4.0,\nseg101.ts\n".encodeToByteArray()
        val liveHlsResult = classifyProbedStreamMedia(base.copy(isLive = false), code = 200, contentType = "application/x-mpegURL", bodyBytes = liveM3u8)!!
        assertTrue(liveHlsResult.isLive)
        assertEquals("application/x-mpegURL", liveHlsResult.mimeTypeHint)
    }

    @Test
    fun detectsExpiredSignedWeiboVideoUrls() {
        val now = 1_760_000_000L
        val expiredUrl = "https://f.video.weibocdn.com/o0/abc.mp4?label=mp4_720p&Expires=${now - 10}&ssig=deadbeef"
        val almostExpiredUrl = "https://f.video.weibocdn.com/o0/abc.mp4?Expires=${now + 30}&ssig=deadbeef"
        val freshUrl = "https://f.video.weibocdn.com/o0/abc.mp4?Expires=${now + 3600}&ssig=deadbeef"
        val millisExpiredUrl = "https://cdn.example.com/v.mp4?deadline=${(now - 5) * 1000L}"
        val unsignedUrl = "https://cdn.example.com/static/video.mp4"

        assertEquals(now - 10, extractSignedUrlExpireEpochSec(expiredUrl))
        assertEquals(now - 5, extractSignedUrlExpireEpochSec(millisExpiredUrl))
        assertNull(extractSignedUrlExpireEpochSec(unsignedUrl))
        assertNull(extractSignedUrlExpireEpochSec("file:///tmp/cached.ts"))

        assertTrue(isSignedVideoUrlExpired(expiredUrl, nowEpochSec = now))
        assertTrue(isSignedVideoUrlExpired(almostExpiredUrl, nowEpochSec = now))
        assertFalse(isSignedVideoUrlExpired(freshUrl, nowEpochSec = now))
        assertTrue(isSignedVideoUrlExpired(millisExpiredUrl, nowEpochSec = now))
        assertFalse(isSignedVideoUrlExpired(unsignedUrl, nowEpochSec = now))

        assertTrue(shouldRefreshDirectStreamBeforePlay(url = expiredUrl, fid = "1034:5000123456", nowEpochSec = now))
        assertTrue(shouldRefreshDirectStreamBeforePlay(url = expiredUrl, statusId = "5123456789", nowEpochSec = now))
        assertFalse(shouldRefreshDirectStreamBeforePlay(url = expiredUrl, nowEpochSec = now))
        assertFalse(shouldRefreshDirectStreamBeforePlay(url = freshUrl, fid = "1034:5000123456", nowEpochSec = now))
    }

    @Test
    fun selectsStreamRefreshAndMatchesRefreshedVideo() {
        assertTrue(shouldAttemptStreamRefreshOnError(errorCount = 1, fid = "1034:111111", statusId = "", isLive = false))
        assertFalse(shouldAttemptStreamRefreshOnError(errorCount = 2, fid = "1034:111111", statusId = "", isLive = false))
        assertFalse(shouldAttemptStreamRefreshOnError(errorCount = 1, fid = "", statusId = "", isLive = false))

        val status = Status(
            id = "51001",
            mid = "51001",
            textHtml = "混排视频",
            createdAt = "",
            source = "",
            user = null,
            pics = listOf(
                Pic(
                    thumb = "https://img/c1.jpg",
                    large = "https://img/c1.jpg",
                    videoUrl = "https://f.video.weibocdn.com/o0/clipA.mp4?Expires=9999999999&ssig=new1",
                    videoTitle = "第一段",
                    videoFid = "1034:111111",
                    videoStatusId = "51001",
                ),
                Pic(
                    thumb = "https://img/c2.jpg",
                    large = "https://img/c2.jpg",
                    videoUrl = "https://f.video.weibocdn.com/o0/clipB.mp4?Expires=9999999999&ssig=new2",
                    videoTitle = "第二段",
                    videoFid = "1034:222222",
                    videoStatusId = "51001",
                ),
            ),
        )

        val byFid = pickRefreshedVideoFromStatus(
            status = status,
            oldUrl = "https://f.video.weibocdn.com/o0/other.mp4?Expires=1",
            fid = "1034:222222",
        )
        assertEquals("https://f.video.weibocdn.com/o0/clipB.mp4?Expires=9999999999&ssig=new2", byFid?.url)

        val byPath = pickRefreshedVideoFromStatus(
            status = status,
            oldUrl = "https://g.us.sinaimg.cn/o0/clipA.mp4?Expires=1&ssig=old",
        )
        assertEquals("https://f.video.weibocdn.com/o0/clipA.mp4?Expires=9999999999&ssig=new1", byPath?.url)

        val ambiguous = pickRefreshedVideoFromStatus(
            status = status,
            oldUrl = "https://f.video.weibocdn.com/o0/unknown.mp4?Expires=1",
        )
        assertNull(ambiguous)

        val retweetStatus = Status(
            id = "52002",
            mid = "52002",
            textHtml = "转发",
            createdAt = "",
            source = "",
            user = null,
            retweeted = Status(
                id = "52001",
                mid = "52001",
                textHtml = "原博",
                createdAt = "",
                source = "",
                user = null,
                video = VideoInfo(
                    title = "原博视频",
                    cover = "https://img/cover.jpg",
                    url = "https://f.video.weibocdn.com/o0/origin.mp4?Expires=9999999999",
                    fid = "1034:999999",
                    statusId = "52001",
                ),
            ),
        )
        val matchedRetweet = pickRefreshedVideoFromStatus(
            status = retweetStatus,
            oldUrl = "https://f.video.weibocdn.com/o0/expired.mp4?Expires=1",
        )
        assertEquals("https://f.video.weibocdn.com/o0/origin.mp4?Expires=9999999999", matchedRetweet?.url)
    }

    @Test
    fun keepsScreenOnOnlyWhileVideoIsActivelyPlayingOrBuffering() {
        assertTrue(shouldKeepVideoScreenOn(isPlaying = true, isBuffering = false))
        assertTrue(shouldKeepVideoScreenOn(isPlaying = false, isBuffering = true))
        assertFalse(shouldKeepVideoScreenOn(isPlaying = false, isBuffering = false))
    }

    // C2: 顶栏仅保留窗口/保存类动作且兼容旧版含 speed 的持久化的设置项
    @Test
    fun parsesVideoTopBarButtonsWithoutSpeedAndPreservesLegacyOrder() {
        assertEquals(
            listOf(
                VideoTopBarButton.FloatingWindow,
                VideoTopBarButton.PictureInPicture,
                VideoTopBarButton.Download,
                VideoTopBarButton.Browser,
            ),
            VideoTopBarButton.DefaultOrder,
        )
        assertEquals(
            listOf(
                VideoTopBarButton.Download,
                VideoTopBarButton.FloatingWindow,
                VideoTopBarButton.PictureInPicture,
                VideoTopBarButton.Browser,
            ),
            VideoTopBarButton.parse("speed,download,floating,pip,browser"),
        )
        assertEquals(emptyList<VideoTopBarButton>(), VideoTopBarButton.parse(""))
    }

    // C1, C2: 横竖屏四角圆角避让与非相交居中挖孔/灵动岛不再浪费两侧边缘空间
    @Test
    fun resolvesSymmetricCornerAndBandAwareCutoutInsets() {
        // OnePlus 15 横屏：45.4dp 圆角与居中挖孔 (y=154..174dp)，四角同心圆对称边距 18dp / 20dp
        val op15Land = resolveVideoChromeInsets(
            isLandscape = true,
            screenWidthDp = 715f,
            screenHeightDp = 328f,
            statusBarTopDp = 0f,
            navBarBottomDp = 0f,
            cornerRadii = ScreenCornerRadiiDp(45.4f, 45.4f, 45.4f, 45.4f),
            cutouts = listOf(CutoutRectDp(0f, 154f, 36.4f, 174f)),
        )
        assertEquals(op15Land.topBarLeft, op15Land.topBarRight)
        assertEquals(op15Land.topBarLeft, op15Land.bottomBarLeft)
        assertEquals(op15Land.bottomBarLeft, op15Land.bottomBarRight)
        assertEquals(20f, op15Land.topBarLeft.value)
        assertEquals(18f, op15Land.topBarTop.value)
        assertEquals(18f, op15Land.bottomBarBottom.value)

        // iPhone 17 横屏：62dp 圆角 + 居中灵动岛 (y=138..264dp) + 22dp 上下同心圆对称边距
        val iphone17Land = resolveVideoChromeInsets(
            isLandscape = true,
            screenWidthDp = 874f,
            screenHeightDp = 402f,
            statusBarTopDp = 21f,
            navBarBottomDp = 21f,
            cornerRadii = ScreenCornerRadiiDp(62f, 62f, 62f, 62f),
            cutouts = listOf(CutoutRectDp(0f, 138f, 62f, 264f)),
        )
        assertEquals(iphone17Land.topBarLeft, iphone17Land.topBarRight)
        assertEquals(iphone17Land.topBarLeft, iphone17Land.bottomBarLeft)
        assertTrue(iphone17Land.topBarLeft.value in 24f..27f)
        assertEquals(22f, iphone17Land.topBarTop.value)
        assertEquals(22f, iphone17Land.bottomBarBottom.value)

        // 若挖孔落在左上角顶栏带内，仅推开顶栏左侧，不影响右侧与底栏
        val cornerPunchLand = resolveVideoChromeInsets(
            isLandscape = true,
            screenWidthDp = 800f,
            screenHeightDp = 360f,
            statusBarTopDp = 0f,
            navBarBottomDp = 0f,
            cornerRadii = ScreenCornerRadiiDp(32f, 32f, 32f, 32f),
            cutouts = listOf(CutoutRectDp(8f, 8f, 38f, 38f)),
        )
        assertEquals(46f, cornerPunchLand.topBarLeft.value)
        assertEquals(cornerPunchLand.bottomBarLeft, cornerPunchLand.bottomBarRight)
        assertTrue(cornerPunchLand.topBarRight.value < cornerPunchLand.topBarLeft.value)

        // iPad Pro 横屏：小圆角 18dp 保持 20dp 干净对称边距
        val ipadLand = resolveVideoChromeInsets(
            isLandscape = true,
            screenWidthDp = 1194f,
            screenHeightDp = 834f,
            statusBarTopDp = 0f,
            navBarBottomDp = 20f,
            cornerRadii = ScreenCornerRadiiDp(18f, 18f, 18f, 18f),
            cutouts = emptyList(),
        )
        assertEquals(20f, ipadLand.topBarLeft.value)
        assertEquals(20f, ipadLand.topBarRight.value)
        assertEquals(20f, ipadLand.bottomBarLeft.value)
    }

    // C1, C2: 无缝横竖屏旋转舞台缩放与角度随视频宽高比及物理旋转侧严格连续
    @Test
    fun computesSeamlessVideoStageTransformWithoutFrameZeroJump() {
        // 1080x2400 竖屏播放 16:9 横屏视频：
        // 竖屏渲染宽 1080，横屏 2400x1080 舞台渲染宽 1920 -> 起始缩放 1080 / 1920 = 0.5625
        val start = computeVideoStageTransform(
            progress = 0f,
            stageAngleDegrees = stageAngleDegreesForSide(1),
            portraitWidthPx = 1080f,
            portraitHeightPx = 2400f,
            videoWidth = 1920,
            videoHeight = 1080,
        )
        assertEquals(0.5625f, start.scale, 0.0001f)
        assertEquals(0f, start.rotationDegrees, 0.0001f)

        val end = computeVideoStageTransform(
            progress = 1f,
            stageAngleDegrees = stageAngleDegreesForSide(1),
            portraitWidthPx = 1080f,
            portraitHeightPx = 2400f,
            videoWidth = 1920,
            videoHeight = 1080,
        )
        assertEquals(1f, end.scale, 0.0001f)
        assertEquals(90f, end.rotationDegrees, 0.0001f)

        val reverseMid = computeVideoStageTransform(
            progress = 0.5f,
            stageAngleDegrees = stageAngleDegreesForSide(-1),
            portraitWidthPx = 1080f,
            portraitHeightPx = 2400f,
            videoWidth = 1920,
            videoHeight = 1080,
        )
        assertEquals((0.5625f + 1f) / 2f, reverseMid.scale, 0.0001f)
        assertEquals(-45f, reverseMid.rotationDegrees, 0.0001f)

        // 超宽屏 21:9 视频受横屏容器宽度上限约束，起始缩放为 portW / portH = 0.45
        val ultraWideStart = computeVideoStageTransform(
            progress = 0f,
            stageAngleDegrees = stageAngleDegreesForSide(1),
            portraitWidthPx = 1080f,
            portraitHeightPx = 2400f,
            videoWidth = 2520,
            videoHeight = 1080,
        )
        assertEquals(0.45f, ultraWideStart.scale, 0.0001f)
    }

    // C1, C2: 竖屏锚定舞台变换在 p=0 保持 1.0x/0°、p=1 精准匹配横屏渲染尺寸且不重设播放器视图物理宽高
    @Test
    fun computesPortraitAnchoredStageTransformForZeroRelayoutRotation() {
        val start = computePortraitAnchoredStageTransform(
            progress = 0f,
            stageAngleDegrees = stageAngleDegreesForSide(1),
            portraitWidthPx = 1080f,
            portraitHeightPx = 2400f,
            videoWidth = 1920,
            videoHeight = 1080,
        )
        assertEquals(1f, start.scale, 0.0001f)
        assertEquals(0f, start.rotationDegrees, 0.0001f)

        val end = computePortraitAnchoredStageTransform(
            progress = 1f,
            stageAngleDegrees = stageAngleDegreesForSide(1),
            portraitWidthPx = 1080f,
            portraitHeightPx = 2400f,
            videoWidth = 1920,
            videoHeight = 1080,
        )
        assertEquals(1920f / 1080f, end.scale, 0.0001f)
        assertEquals(90f, end.rotationDegrees, 0.0001f)
    }

    // C15: 清晰度列表按高到低排序，并按默认清晰度与网络类型（自动/原画/高清/标清）匹配流地址
    @Test
    fun buildsSortedQualityOptionsAndPicksPreferredByNetwork() {
        val unsorted = buildQualityOptions(
            listOf(
                "标清" to "https://f.video.weibocdn.com/ld.mp4?label=mp4_ld",
                "高清" to "https://f.video.weibocdn.com/hd.mp4?label=mp4_hd",
                "720P" to "https://f.video.weibocdn.com/720.mp4?label=mp4_720p",
                "1080P" to "https://f.video.weibocdn.com/1080.mp4?label=mp4_1080p",
                "原画" to "https://f.video.weibocdn.com/origin.mp4?label=mp4_origin",
            ),
        )
        assertEquals(listOf("原画", "1080P", "720P", "高清", "标清"), unsorted.map { it.label })

        assertEquals(
            "原画",
            pickPreferredVideoQuality(unsorted, VideoDefaultQuality.Auto, isWifi = true)?.label,
        )
        assertEquals(
            "720P",
            pickPreferredVideoQuality(unsorted, VideoDefaultQuality.Auto, isWifi = false)?.label,
        )
        assertEquals(
            "原画",
            pickPreferredVideoQuality(unsorted, VideoDefaultQuality.Original, isWifi = false)?.label,
        )
        assertEquals(
            "720P",
            pickPreferredVideoQuality(unsorted, VideoDefaultQuality.High, isWifi = true)?.label,
        )
        assertEquals(
            "标清",
            pickPreferredVideoQuality(unsorted, VideoDefaultQuality.Standard, isWifi = true)?.label,
        )
    }

    @Test
    fun resolvesVideoDoubleTapActionRespectingDisableSetting() {
        assertEquals(
            VideoDoubleTapAction.SeekBackward,
            resolveVideoDoubleTapAction(tapX = 100f, width = 900f, disableDoubleTapSeek = false),
        )
        assertEquals(
            VideoDoubleTapAction.TogglePlayPause,
            resolveVideoDoubleTapAction(tapX = 450f, width = 900f, disableDoubleTapSeek = false),
        )
        assertEquals(
            VideoDoubleTapAction.SeekForward,
            resolveVideoDoubleTapAction(tapX = 800f, width = 900f, disableDoubleTapSeek = false),
        )

        assertEquals(
            VideoDoubleTapAction.TogglePlayPause,
            resolveVideoDoubleTapAction(tapX = 100f, width = 900f, disableDoubleTapSeek = true),
        )
        assertEquals(
            VideoDoubleTapAction.TogglePlayPause,
            resolveVideoDoubleTapAction(tapX = 450f, width = 900f, disableDoubleTapSeek = true),
        )
        assertEquals(
            VideoDoubleTapAction.TogglePlayPause,
            resolveVideoDoubleTapAction(tapX = 800f, width = 900f, disableDoubleTapSeek = true),
        )
    }

    @Test
    fun videoRequestHeadersAttachesCookieOnlyForChatMediaHosts() {
        val msget = videoRequestHeaders(
            url = "https://upload.api.weibo.com/2/mss/msget?source=209678993&fid=123",
            cookie = "SUB=abc",
        )
        assertEquals("https://api.weibo.com/chat/", msget["Referer"])
        assertEquals("SUB=abc", msget["Cookie"])

        val publicCdn = videoRequestHeaders(
            url = "https://f.video.weibocdn.com/o0/test.mp4",
            cookie = "SUB=abc",
        )
        assertEquals("https://weibo.com/", publicCdn["Referer"])
        assertNull(publicCdn["Cookie"])
    }

    @Test
    fun largeDisplayKeepsAppOrientationWithoutSeamlessStageOrTiltSensor() {
        assertFalse(
            shouldUseVideoSeamlessStage(
                supportsAppDrivenSeamlessRotation = true,
                isLargeDisplay = true,
            ),
        )
        assertTrue(
            shouldUseVideoSeamlessStage(
                supportsAppDrivenSeamlessRotation = true,
                isLargeDisplay = false,
            ),
        )
        assertFalse(
            shouldEnableVideoTiltSensor(
                isLargeDisplay = true,
                isWideVideo = true,
                orientationOverride = null,
                isLandscapeView = true,
                seamlessStage = false,
                prefersExplicitTiltOrientation = true,
            ),
        )
        assertFalse(
            shouldApplyVideoOrientation(
                isLargeDisplay = true,
                orientationOverride = null,
                hasModifiedOrientation = false,
            ),
        )
        assertTrue(
            shouldApplyVideoOrientation(
                isLargeDisplay = true,
                orientationOverride = PlatformOrientation.Portrait,
                hasModifiedOrientation = false,
            ),
        )
        // 折叠屏从竖屏态展开为大屏时，此前已改过方向，需要再次下发以解除竖屏锁定。
        assertTrue(
            shouldApplyVideoOrientation(
                isLargeDisplay = true,
                orientationOverride = null,
                hasModifiedOrientation = true,
            ),
        )
        // 播放器正在退场时不再重新下发横屏方向，避免返回退出横屏播放器时二次请求横屏。
        assertFalse(
            shouldApplyVideoOrientation(
                isLargeDisplay = false,
                orientationOverride = PlatformOrientation.LandscapeLeft,
                hasModifiedOrientation = false,
                isExiting = true,
            ),
        )
        assertFalse(
            shouldEnableVideoTiltSensor(
                isLargeDisplay = false,
                isWideVideo = true,
                orientationOverride = PlatformOrientation.LandscapeLeft,
                isLandscapeView = true,
                seamlessStage = false,
                prefersExplicitTiltOrientation = true,
                isExiting = true,
            ),
        )

        // 大屏元数据未就绪、竖屏视频、横屏视频在未手动覆盖时均保持 appOrientation，不强锁竖屏。
        assertEquals(
            PlatformOrientation.Unspecified,
            resolveVideoTargetOrientation(
                isLargeDisplay = true,
                appOrientation = PlatformOrientation.Unspecified,
                orientationOverride = null,
                isWideVideo = false,
                prefersExplicitTiltOrientation = true,
                sensorTiltSide = 0,
            ),
        )
        assertEquals(
            PlatformOrientation.Unspecified,
            resolveVideoTargetOrientation(
                isLargeDisplay = true,
                appOrientation = PlatformOrientation.Unspecified,
                orientationOverride = null,
                isWideVideo = true,
                prefersExplicitTiltOrientation = true,
                sensorTiltSide = 0,
            ),
        )
        assertEquals(
            PlatformOrientation.Portrait,
            resolveVideoTargetOrientation(
                isLargeDisplay = true,
                appOrientation = PlatformOrientation.Portrait,
                orientationOverride = null,
                isWideVideo = true,
                prefersExplicitTiltOrientation = false,
                sensorTiltSide = 1,
            ),
        )
        assertEquals(
            PlatformOrientation.Portrait,
            resolveVideoTargetOrientation(
                isLargeDisplay = true,
                appOrientation = PlatformOrientation.Unspecified,
                orientationOverride = PlatformOrientation.Portrait,
                isWideVideo = true,
                prefersExplicitTiltOrientation = true,
                sensorTiltSide = 1,
            ),
        )
        assertEquals(
            PlatformOrientation.Landscape,
            resolveVideoManualToggleOrientation(
                isLandscapeView = false,
                isLargeDisplay = true,
                useExplicitLandscapeSide = true,
                sensorTiltSide = 1,
            ),
        )
        assertEquals(
            PlatformOrientation.Portrait,
            resolveVideoManualToggleOrientation(
                isLandscapeView = true,
                isLargeDisplay = true,
                useExplicitLandscapeSide = true,
                sensorTiltSide = 1,
            ),
        )
    }

    @Test
    fun phonePreservesExistingVideoOrientationRules() {
        assertTrue(
            shouldApplyVideoOrientation(
                isLargeDisplay = false,
                orientationOverride = null,
                hasModifiedOrientation = false,
            ),
        )
        assertTrue(
            shouldEnableVideoTiltSensor(
                isLargeDisplay = false,
                isWideVideo = true,
                orientationOverride = null,
                isLandscapeView = false,
                seamlessStage = true,
                prefersExplicitTiltOrientation = true,
            ),
        )
        assertFalse(
            shouldEnableVideoTiltSensor(
                isLargeDisplay = false,
                isWideVideo = false,
                orientationOverride = null,
                isLandscapeView = false,
                seamlessStage = true,
                prefersExplicitTiltOrientation = true,
            ),
        )
        assertFalse(
            shouldEnableVideoTiltSensor(
                isLargeDisplay = false,
                isWideVideo = true,
                orientationOverride = PlatformOrientation.Portrait,
                isLandscapeView = false,
                seamlessStage = true,
                prefersExplicitTiltOrientation = true,
            ),
        )
        assertTrue(
            shouldEnableVideoTiltSensor(
                isLargeDisplay = false,
                isWideVideo = true,
                orientationOverride = PlatformOrientation.LandscapeLeft,
                isLandscapeView = true,
                seamlessStage = true,
                prefersExplicitTiltOrientation = true,
            ),
        )

        assertEquals(
            PlatformOrientation.Portrait,
            resolveVideoTargetOrientation(
                isLargeDisplay = false,
                appOrientation = PlatformOrientation.Unspecified,
                orientationOverride = null,
                isWideVideo = false,
                prefersExplicitTiltOrientation = false,
                sensorTiltSide = 1,
            ),
        )
        assertEquals(
            PlatformOrientation.Sensor,
            resolveVideoTargetOrientation(
                isLargeDisplay = false,
                appOrientation = PlatformOrientation.Unspecified,
                orientationOverride = null,
                isWideVideo = true,
                prefersExplicitTiltOrientation = false,
                sensorTiltSide = 0,
            ),
        )
        assertEquals(
            PlatformOrientation.Portrait,
            resolveVideoTargetOrientation(
                isLargeDisplay = false,
                appOrientation = PlatformOrientation.Unspecified,
                orientationOverride = null,
                isWideVideo = true,
                prefersExplicitTiltOrientation = true,
                sensorTiltSide = 0,
            ),
        )
        assertEquals(
            PlatformOrientation.LandscapeLeft,
            resolveVideoTargetOrientation(
                isLargeDisplay = false,
                appOrientation = PlatformOrientation.Unspecified,
                orientationOverride = null,
                isWideVideo = true,
                prefersExplicitTiltOrientation = true,
                sensorTiltSide = 1,
                landscapeForSide = { side ->
                    if (side < 0) PlatformOrientation.LandscapeRight else PlatformOrientation.LandscapeLeft
                },
            ),
        )
        // iOS 方向映射：side=1 对应 LandscapeRight，side=-1 对应 LandscapeLeft。
        val iosLandscapeForSide: (Int) -> PlatformOrientation = { side ->
            if (side < 0) PlatformOrientation.LandscapeLeft else PlatformOrientation.LandscapeRight
        }
        assertEquals(
            PlatformOrientation.LandscapeRight,
            resolveVideoTargetOrientation(
                isLargeDisplay = false,
                appOrientation = PlatformOrientation.Unspecified,
                orientationOverride = null,
                isWideVideo = true,
                prefersExplicitTiltOrientation = true,
                sensorTiltSide = 1,
                landscapeForSide = iosLandscapeForSide,
            ),
        )
        assertEquals(
            PlatformOrientation.LandscapeLeft,
            resolveVideoTargetOrientation(
                isLargeDisplay = false,
                appOrientation = PlatformOrientation.Unspecified,
                orientationOverride = null,
                isWideVideo = true,
                prefersExplicitTiltOrientation = true,
                sensorTiltSide = -1,
                landscapeForSide = iosLandscapeForSide,
            ),
        )
        assertEquals(
            PlatformOrientation.LandscapeRight,
            resolveVideoManualToggleOrientation(
                isLandscapeView = false,
                isLargeDisplay = false,
                useExplicitLandscapeSide = true,
                sensorTiltSide = -1,
                landscapeForSide = { side ->
                    if (side < 0) PlatformOrientation.LandscapeRight else PlatformOrientation.LandscapeLeft
                },
            ),
        )
        assertEquals(
            PlatformOrientation.LandscapeLeft,
            resolveVideoManualToggleOrientation(
                isLandscapeView = false,
                isLargeDisplay = false,
                useExplicitLandscapeSide = true,
                sensorTiltSide = 0,
                landscapeForSide = { side ->
                    if (side < 0) PlatformOrientation.LandscapeRight else PlatformOrientation.LandscapeLeft
                },
            ),
        )
        assertEquals(
            PlatformOrientation.Landscape,
            resolveVideoManualToggleOrientation(
                isLandscapeView = false,
                isLargeDisplay = false,
                useExplicitLandscapeSide = false,
                sensorTiltSide = 1,
            ),
        )
    }

    @Test
    fun disableAutoRotatePreventsSensorRotationWhileKeepingManualFullscreen() {
        val landscapeForSide: (Int) -> PlatformOrientation = { side ->
            if (side < 0) PlatformOrientation.LandscapeRight else PlatformOrientation.LandscapeLeft
        }
        assertFalse(
            shouldEnableVideoTiltSensor(
                isLargeDisplay = false,
                isWideVideo = true,
                orientationOverride = null,
                isLandscapeView = false,
                seamlessStage = true,
                prefersExplicitTiltOrientation = true,
                disableAutoRotate = true,
            ),
        )
        assertEquals(
            PlatformOrientation.Portrait,
            resolveVideoTargetOrientation(
                isLargeDisplay = false,
                appOrientation = PlatformOrientation.Portrait,
                orientationOverride = null,
                isWideVideo = true,
                prefersExplicitTiltOrientation = false,
                sensorTiltSide = 1,
                disableAutoRotate = true,
                landscapeForSide = landscapeForSide,
            ),
        )
        assertEquals(
            PlatformOrientation.Portrait,
            resolveVideoTargetOrientation(
                isLargeDisplay = false,
                appOrientation = PlatformOrientation.Portrait,
                orientationOverride = null,
                isWideVideo = true,
                prefersExplicitTiltOrientation = true,
                sensorTiltSide = -1,
                disableAutoRotate = true,
                landscapeForSide = landscapeForSide,
            ),
        )
        val manualLandscape = resolveVideoManualToggleOrientation(
            isLandscapeView = false,
            isLargeDisplay = false,
            useExplicitLandscapeSide = false,
            sensorTiltSide = -1,
            disableAutoRotate = true,
            landscapeForSide = landscapeForSide,
        )
        assertEquals(PlatformOrientation.LandscapeLeft, manualLandscape)
        assertEquals(
            manualLandscape,
            resolveVideoTargetOrientation(
                isLargeDisplay = false,
                appOrientation = PlatformOrientation.Portrait,
                orientationOverride = manualLandscape,
                isWideVideo = true,
                prefersExplicitTiltOrientation = false,
                sensorTiltSide = 0,
                disableAutoRotate = true,
                landscapeForSide = landscapeForSide,
            ),
        )
        assertEquals(
            PlatformOrientation.Portrait,
            resolveVideoManualToggleOrientation(
                isLandscapeView = true,
                isLargeDisplay = false,
                useExplicitLandscapeSide = false,
                sensorTiltSide = 1,
                disableAutoRotate = true,
                landscapeForSide = landscapeForSide,
            ),
        )
    }

    @Test
    fun postedCommentsStayPinnedAtTopAndDeduplicateOnRefresh() {
        val oldHot = com.cobo.app.data.Comment(id = "c1", textHtml = "热评", user = null, createdAt = "1小时前", likes = 100)
        val second = com.cobo.app.data.Comment(id = "c2", textHtml = "二楼", user = null, createdAt = "30分钟前", likes = 20)
        val newlyPosted = com.cobo.app.data.Comment(id = "c3", textHtml = "刚发的新评论", user = null, createdAt = "刚刚", likes = 0)
        val serverFresh = newlyPosted.copy(region = "北京")

        val immediate = prependPostedComment(listOf(oldHot, second), newlyPosted)
        assertEquals(listOf("c3", "c1", "c2"), immediate.map { it.id })

        val afterHotRefresh = mergePostedTopComments(listOf(oldHot, second), listOf(newlyPosted))
        assertEquals(listOf("c3", "c1", "c2"), afterHotRefresh.map { it.id })

        val afterTimeRefresh = mergePostedTopComments(listOf(oldHot, serverFresh, second), listOf(newlyPosted))
        assertEquals(listOf("c3", "c1", "c2"), afterTimeRefresh.map { it.id })
        assertEquals("北京", afterTimeRefresh.first().region)
    }

    @Test
    fun resolveEnrichedDirectStreamUpdatePreservesAutoAndNotifiesFixedQualitySwitch() {
        val base = ResolvedVideo.DirectStream(
            url = "https://f.video.weibocdn.com/o0/feed_720p.mp4?label=mp4_720p",
            referer = "https://weibo.com/",
            isLive = false,
        )
        val enriched = ResolvedVideo.DirectStream(
            url = base.url,
            referer = "https://weibo.com/",
            title = "测试视频",
            qualityOptions = listOf(
                VideoQualityOption("1080P", "https://f.video.weibocdn.com/o0/full_1080p.mp4?label=mp4_1080p"),
                VideoQualityOption("720P", base.url),
                VideoQualityOption("标清", "https://f.video.weibocdn.com/o0/low_ld.mp4?label=mp4_ld"),
            ),
        )

        // C15: 自动模式在 Wi-Fi 与移动网络下都延续当前播放流，仅补齐菜单，不中途热切。
        val autoWifi = resolveEnrichedDirectStreamUpdate(
            current = base,
            enriched = enriched,
            preference = VideoDefaultQuality.Auto,
            isWifi = true,
            allowAutoSwitch = true,
        )
        assertFalse(autoWifi.switched)
        assertNull(autoWifi.switchedLabel)
        assertEquals(base.url, autoWifi.stream.url)
        assertEquals(3, autoWifi.stream.qualityOptions.size)
        assertEquals("测试视频", autoWifi.stream.title)

        // C15: 固定画质（原画/标清）命中不同地址时切换画质、保留原直链兜底，并返回用于弹提示的清晰度标签。
        val original = resolveEnrichedDirectStreamUpdate(
            current = base,
            enriched = enriched,
            preference = VideoDefaultQuality.Original,
            isWifi = false,
            allowAutoSwitch = true,
        )
        assertTrue(original.switched)
        assertEquals("1080P", original.switchedLabel)
        assertEquals("https://f.video.weibocdn.com/o0/full_1080p.mp4?label=mp4_1080p", original.stream.url)
        assertEquals(base.url, original.stream.fallbackUrl)
        assertEquals(3, original.stream.qualityOptions.size)

        val standard = resolveEnrichedDirectStreamUpdate(
            current = base,
            enriched = enriched,
            preference = VideoDefaultQuality.Standard,
            isWifi = true,
            allowAutoSwitch = true,
        )
        assertTrue(standard.switched)
        assertEquals("标清", standard.switchedLabel)
        assertEquals("https://f.video.weibocdn.com/o0/low_ld.mp4?label=mp4_ld", standard.stream.url)
        assertEquals(base.url, standard.stream.fallbackUrl)

        // 固定画质若正好就是当前播放地址，不打断播放也不弹切换提示。
        val highSame = resolveEnrichedDirectStreamUpdate(
            current = base,
            enriched = enriched,
            preference = VideoDefaultQuality.High,
            isWifi = false,
            allowAutoSwitch = true,
        )
        assertFalse(highSame.switched)
        assertNull(highSame.switchedLabel)
        assertEquals(base.url, highSame.stream.url)

        // 从小窗恢复或用户已手动切过画质时（allowAutoSwitch = false），仅补齐清晰度菜单。
        val disallowed = resolveEnrichedDirectStreamUpdate(
            current = base,
            enriched = enriched,
            preference = VideoDefaultQuality.Original,
            isWifi = true,
            allowAutoSwitch = false,
        )
        assertFalse(disallowed.switched)
        assertNull(disallowed.switchedLabel)
        assertEquals(base.url, disallowed.stream.url)
        assertEquals(3, disallowed.stream.qualityOptions.size)
    }

    @Test
    fun feedVideoHandoffKeyMatchingCoversRawStreamFidAndStatusFallback() {
        assertTrue(
            com.cobo.app.ui.matchesFeedVideoHandoffKeys(
                handoffRawUrl = "https://f.video.weibocdn.com/raw.mp4",
                handoffStreamUrl = "https://f.video.weibocdn.com/refreshed.mp4",
                handoffFid = "1034:123456",
                handoffStatusId = "5001",
                rawUrl = "https://f.video.weibocdn.com/raw.mp4",
            ),
        )
        assertTrue(
            com.cobo.app.ui.matchesFeedVideoHandoffKeys(
                handoffRawUrl = "https://f.video.weibocdn.com/raw.mp4",
                handoffStreamUrl = "https://f.video.weibocdn.com/refreshed.mp4",
                handoffFid = "1034:123456",
                handoffStatusId = "5001",
                rawUrl = "https://other.invalid/video.mp4",
                fid = "1034:123456",
            ),
        )
        // 同微博多视频（不同 fid）不得误命中接力。
        assertFalse(
            com.cobo.app.ui.matchesFeedVideoHandoffKeys(
                handoffRawUrl = "https://f.video.weibocdn.com/a.mp4",
                handoffStreamUrl = "https://f.video.weibocdn.com/a.mp4",
                handoffFid = "1034:111111",
                handoffStatusId = "5001",
                rawUrl = "https://f.video.weibocdn.com/b.mp4",
                fid = "1034:222222",
                statusId = "5001",
            ),
        )
    }

    @Test
    fun feedPreviewDefaultQualityResolveHonorsTogglePreferenceAndTimeoutFallback() = runBlocking {
        // C27: 关闭开关或默认清晰度为自动时，信息流预览不发起额外清晰度查询。
        assertFalse(shouldResolveFeedPreviewQuality(false, VideoDefaultQuality.Original, fid = "1034:1", statusId = ""))
        assertFalse(shouldResolveFeedPreviewQuality(true, VideoDefaultQuality.Auto, fid = "1034:1", statusId = ""))
        assertFalse(shouldResolveFeedPreviewQuality(true, VideoDefaultQuality.Original, fid = "", statusId = ""))
        assertTrue(shouldResolveFeedPreviewQuality(true, VideoDefaultQuality.Original, fid = "1034:1", statusId = ""))
        assertTrue(shouldResolveFeedPreviewQuality(true, VideoDefaultQuality.Standard, fid = "", statusId = "5001"))

        val base = ResolvedVideo.DirectStream(
            url = "https://f.video.weibocdn.com/o0/feed_720p.mp4?label=mp4_720p",
            referer = "https://weibo.com/",
            isLive = false,
        )
        val enriched = ResolvedVideo.DirectStream(
            url = base.url,
            referer = "https://weibo.com/",
            title = "预览视频",
            qualityOptions = listOf(
                VideoQualityOption("1080P", "https://f.video.weibocdn.com/o0/full_1080p.mp4?label=mp4_1080p"),
                VideoQualityOption("720P", base.url),
                VideoQualityOption("标清", "https://f.video.weibocdn.com/o0/low_ld.mp4?label=mp4_ld"),
            ),
        )

        val original = resolveFeedPreviewDirectStream(
            base = base,
            preference = VideoDefaultQuality.Original,
            timeoutMs = 500L,
        ) { enriched }
        assertEquals("https://f.video.weibocdn.com/o0/full_1080p.mp4?label=mp4_1080p", original.url)
        assertEquals(base.url, original.fallbackUrl)
        assertEquals(3, original.qualityOptions.size)

        val timedOut = resolveFeedPreviewDirectStream(
            base = base,
            preference = VideoDefaultQuality.Standard,
            timeoutMs = 30L,
        ) {
            delay(200L)
            enriched
        }
        assertEquals(base.url, timedOut.url)
    }

    @Test
    fun tiltFlipGateBlocksImmediateOppositeFlipUntilLockedSideMatches() {
        // 手动进入横屏侧 1 后，若首帧采样即处于相反侧 -1（未先对齐到 1），不触发 180° 二次翻转。
        val manualGate = TiltFlipGate(initialSide = 1, requireMatchedSideBeforeFlip = true)
        assertNull(manualGate.onSample(observedSide = -1, nowMs = 0L, debounceMs = 400L))
        assertNull(manualGate.onSample(observedSide = -1, nowMs = 500L, debounceMs = 400L))
        assertFalse(manualGate.baselineConfirmed)
        assertEquals(1, manualGate.currentSide)

        // 竖屏中性或空采样同样不会提前解除基线保护。
        assertNull(manualGate.onSample(observedSide = 0, nowMs = 700L, debounceMs = 400L))
        assertNull(manualGate.onSample(observedSide = null, nowMs = 900L, debounceMs = 400L))
        assertFalse(manualGate.baselineConfirmed)

        // 实际对齐到锁定侧 1 后武装完成，后续真正倒转 180° 到 -1 仍可正常跟随翻转。
        assertNull(manualGate.onSample(observedSide = 1, nowMs = 1000L, debounceMs = 400L))
        assertTrue(manualGate.baselineConfirmed)
        assertNull(manualGate.onSample(observedSide = -1, nowMs = 1100L, debounceMs = 400L))
        assertNull(manualGate.onSample(observedSide = -1, nowMs = 1499L, debounceMs = 400L))
        assertEquals(-1, manualGate.onSample(observedSide = -1, nowMs = 1500L, debounceMs = 400L))
        assertEquals(-1, manualGate.currentSide)

        // 自动旋转模式（requireMatchedSideBeforeFlip = false）保持即时防抖翻转。
        val autoGate = TiltFlipGate(initialSide = 0, requireMatchedSideBeforeFlip = false)
        assertTrue(autoGate.baselineConfirmed)
        assertNull(autoGate.onSample(observedSide = -1, nowMs = 0L, debounceMs = 400L))
        assertEquals(-1, autoGate.onSample(observedSide = -1, nowMs = 400L, debounceMs = 400L))
    }

    @Test
    fun tiltFlipGateStaysDisarmedWhenInitialSideIsUnavailable() {
        val gate = TiltFlipGate(initialSide = 0, requireMatchedSideBeforeFlip = true)
        assertFalse(gate.baselineConfirmed)
        assertNull(gate.onSample(observedSide = 0, nowMs = 0L, debounceMs = 400L))
        assertNull(gate.onSample(observedSide = 1, nowMs = 400L, debounceMs = 400L))
        assertNull(gate.onSample(observedSide = -1, nowMs = 1000L, debounceMs = 400L))
        assertNull(gate.onSample(observedSide = -1, nowMs = 1600L, debounceMs = 400L))
        assertFalse(gate.baselineConfirmed)
        assertEquals(0, gate.currentSide)
    }

    @Test
    fun lockedLandscapeSideMatchesBothAndroidAndIosSignConventions() {
        val androidLandscapeForSide: (Int) -> PlatformOrientation = { side ->
            if (side < 0) PlatformOrientation.LandscapeRight else PlatformOrientation.LandscapeLeft
        }
        val iosLandscapeForSide: (Int) -> PlatformOrientation = { side ->
            if (side < 0) PlatformOrientation.LandscapeLeft else PlatformOrientation.LandscapeRight
        }

        assertEquals(1, lockedLandscapeSideForOrientation(PlatformOrientation.LandscapeLeft, androidLandscapeForSide))
        assertEquals(-1, lockedLandscapeSideForOrientation(PlatformOrientation.LandscapeRight, androidLandscapeForSide))
        assertEquals(1, lockedLandscapeSideForOrientation(PlatformOrientation.LandscapeRight, iosLandscapeForSide))
        assertEquals(-1, lockedLandscapeSideForOrientation(PlatformOrientation.LandscapeLeft, iosLandscapeForSide))
        assertNull(lockedLandscapeSideForOrientation(PlatformOrientation.Portrait, androidLandscapeForSide))
        assertNull(lockedLandscapeSideForOrientation(PlatformOrientation.Landscape, iosLandscapeForSide))
        assertNull(lockedLandscapeSideForOrientation(PlatformOrientation.Sensor, androidLandscapeForSide))
        assertNull(lockedLandscapeSideForOrientation(null, iosLandscapeForSide))
    }

    @Test
    fun wideVideoStatePersistsAcrossQualitySwitchAndResetsForNewItem() {
        assertFalse(resolveWideVideoState(rememberedWide = false, videoWidth = 0, videoHeight = 0))
        val confirmedWide = resolveWideVideoState(rememberedWide = false, videoWidth = 1920, videoHeight = 1080)
        assertTrue(confirmedWide)
        // 同源切换清晰度期间临时宽高归零，仍保持宽屏判断。
        assertTrue(resolveWideVideoState(rememberedWide = confirmedWide, videoWidth = 0, videoHeight = 0))
        assertTrue(resolveWideVideoState(rememberedWide = confirmedWide, videoWidth = 1280, videoHeight = 720))
        // 切换新条目后重置 rememberedWide，真竖版视频返回 false。
        assertFalse(resolveWideVideoState(rememberedWide = false, videoWidth = 1080, videoHeight = 1920))
    }

    @Test
    fun defersPortraitLockOnlyWhenEnteringLandscapeWithUnknownSize() {
        assertTrue(
            shouldDeferPortraitLockForUnknownSize(
                isVideoSizeKnown = false,
                orientationOverride = null,
                disableAutoRotate = false,
                isLandscapeView = true,
            ),
        )
        assertFalse(
            shouldDeferPortraitLockForUnknownSize(
                isVideoSizeKnown = true,
                orientationOverride = null,
                disableAutoRotate = false,
                isLandscapeView = true,
            ),
        )
        assertFalse(
            shouldDeferPortraitLockForUnknownSize(
                isVideoSizeKnown = false,
                orientationOverride = PlatformOrientation.Portrait,
                disableAutoRotate = false,
                isLandscapeView = true,
            ),
        )
        assertFalse(
            shouldDeferPortraitLockForUnknownSize(
                isVideoSizeKnown = false,
                orientationOverride = null,
                disableAutoRotate = true,
                isLandscapeView = true,
            ),
        )
        assertFalse(
            shouldDeferPortraitLockForUnknownSize(
                isVideoSizeKnown = false,
                orientationOverride = null,
                disableAutoRotate = false,
                isLandscapeView = false,
            ),
        )
    }

    @Test
    fun cancelsEnteringSeamlessStageWhenTargetRevertsToPortrait() {
        assertTrue(
            shouldCancelEnteringSeamlessStage(
                isLandscapeView = false,
                wantedLandscape = false,
                stageEntering = true,
            ),
        )
        assertFalse(
            shouldCancelEnteringSeamlessStage(
                isLandscapeView = false,
                wantedLandscape = true,
                stageEntering = true,
            ),
        )
        assertFalse(
            shouldCancelEnteringSeamlessStage(
                isLandscapeView = true,
                wantedLandscape = false,
                stageEntering = true,
            ),
        )
        assertFalse(
            shouldCancelEnteringSeamlessStage(
                isLandscapeView = false,
                wantedLandscape = false,
                stageEntering = false,
            ),
        )
    }
}
