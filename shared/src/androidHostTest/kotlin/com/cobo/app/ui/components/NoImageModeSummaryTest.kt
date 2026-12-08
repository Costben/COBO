package com.cobo.app.ui.components

import com.cobo.app.data.BigPicInfo
import com.cobo.app.data.Pic
import com.cobo.app.data.Status
import com.cobo.app.data.VideoInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class NoImageModeSummaryTest {

    private fun status(
        id: String = "1",
        textHtml: String = "正文",
        pics: List<Pic> = emptyList(),
        picNum: Int = 0,
        video: VideoInfo? = null,
        bigPic: BigPicInfo? = null,
        retweeted: Status? = null,
    ) = Status(
        id = id,
        mid = id,
        textHtml = textHtml,
        createdAt = "",
        source = "",
        user = null,
        pics = pics,
        picNum = picNum,
        video = video,
        bigPic = bigPic,
        retweeted = retweeted,
    )

    @Test
    fun textOnlyStatusHasNoSummary() {
        val summary = resolveNoImageMediaSummary(status())
        assertFalse(summary.hasAny)
        assertNull(formatNoImageMediaLabel(summary))
    }

    @Test
    fun picsAndOverNinePicNumPreferTotalCount() {
        val ninePics = (1..9).map { Pic(thumb = "t$it", large = "l$it") }
        val summary = resolveNoImageMediaSummary(status(pics = ninePics, picNum = 12))
        assertEquals(12, summary.imageCount)
        assertEquals("包含 12 张图片", formatNoImageMediaLabel(summary))
    }

    @Test
    fun mixMediaCountsImagesAndVideosSeparately() {
        val pics = listOf(
            Pic(thumb = "t1", large = "l1"),
            Pic(thumb = "t2", large = "l2"),
            Pic(thumb = "tv", large = "lv", videoUrl = "https://video.weibo.com/1.mp4"),
        )
        val summary = resolveNoImageMediaSummary(status(pics = pics, picNum = 3))
        assertEquals(2, summary.imageCount)
        assertEquals(1, summary.videoCount)
        assertEquals("包含 2 张图片 · 1 个视频", formatNoImageMediaLabel(summary))
    }

    @Test
    fun standaloneVideoAndLiveProduceClearLabels() {
        val videoSummary = resolveNoImageMediaSummary(
            status(video = VideoInfo(title = "demo", cover = "c", url = "https://v.mp4")),
        )
        assertEquals("包含 1 个视频", formatNoImageMediaLabel(videoSummary))

        val liveSummary = resolveNoImageMediaSummary(
            status(video = VideoInfo(title = "live", cover = "c", url = "https://live.m3u8", isLive = true)),
        )
        assertEquals("包含直播", formatNoImageMediaLabel(liveSummary))
    }

    @Test
    fun retweetMediaAndCombinedMediaAreSummarized() {
        val retweetOnly = resolveNoImageMediaSummary(
            status(
                retweeted = status(
                    id = "2",
                    pics = listOf(Pic("t1", "l1"), Pic("t2", "l2")),
                    picNum = 2,
                ),
            ),
        )
        assertEquals("原博包含 2 张图片", formatNoImageMediaLabel(retweetOnly))

        val both = resolveNoImageMediaSummary(
            status(
                pics = listOf(Pic("t1", "l1")),
                picNum = 1,
                retweeted = status(
                    id = "2",
                    video = VideoInfo(title = "v", cover = "c", url = "https://v.mp4"),
                ),
            ),
        )
        assertEquals("包含 1 张图片（原博含 1 个视频）", formatNoImageMediaLabel(both))
    }

    @Test
    fun largeBigPicCountsAsOneImageWhileSmallLinkCardDoesNot() {
        val largeSummary = resolveNoImageMediaSummary(
            status(bigPic = BigPicInfo(url = "https://img/big.jpg", isLarge = true)),
        )
        assertEquals("包含 1 张图片", formatNoImageMediaLabel(largeSummary))

        val linkCardSummary = resolveNoImageMediaSummary(
            status(bigPic = BigPicInfo(url = "https://img/icon.jpg", isLarge = false)),
        )
        assertFalse(linkCardSummary.hasAny)
        assertNull(formatNoImageMediaLabel(linkCardSummary))
    }
}
