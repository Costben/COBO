package com.cobo.app.screen

import com.cobo.app.data.Pic
import com.cobo.app.data.Status
import com.cobo.app.data.VideoInfo
import com.cobo.app.json.JSONObject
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
}
