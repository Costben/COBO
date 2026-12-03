package com.cobo.app.screen

import com.cobo.app.data.Status
import com.cobo.app.data.VideoInfo
import com.cobo.app.platform.epochMillisOfDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileFilterTest {

    private fun status(
        createdAt: String = "Mon Dec 01 12:00:00 +0800 2025",
        video: VideoInfo? = null,
        retweeted: Status? = null,
    ) = Status(
        id = "s1",
        mid = "s1",
        textHtml = "",
        createdAt = createdAt,
        source = "",
        user = null,
        video = video,
        retweeted = retweeted,
    )

    @Test
    fun yearFilterCoversWholeYear() {
        val date = ProfileDateFilter(year = 2024)
        assertTrue(date.contains(epochMillisOfDate(2024, 1, 1)))
        assertTrue(date.contains(epochMillisOfDate(2024, 12, 31) + 3_600_000L))
        assertFalse(date.contains(epochMillisOfDate(2023, 12, 31)))
        assertFalse(date.contains(epochMillisOfDate(2025, 1, 1)))
    }

    @Test
    fun monthFilterStopsAtNextMonth() {
        val date = ProfileDateFilter(year = 2024, month = 5)
        assertTrue(date.contains(epochMillisOfDate(2024, 5, 1)))
        assertFalse(date.contains(epochMillisOfDate(2024, 4, 30)))
        assertFalse(date.contains(epochMillisOfDate(2024, 6, 1)))
    }

    @Test
    fun dayFilterIsInclusiveOfThatDay() {
        val date = ProfileDateFilter(year = 2024, month = 5, day = 15)
        assertTrue(date.contains(epochMillisOfDate(2024, 5, 15)))
        assertTrue(date.contains(epochMillisOfDate(2024, 5, 15) + 23 * 3_600_000L))
        assertFalse(date.contains(epochMillisOfDate(2024, 5, 16)))
    }

    @Test
    fun unparsableTimeKeepsItem() {
        assertTrue(ProfileDateFilter(year = 2024).contains(0L))
    }

    @Test
    fun describeUsesCoarsestChosenUnit() {
        assertEquals("2024年", ProfileDateFilter(year = 2024).describe())
        assertEquals("2024年5月", ProfileDateFilter(year = 2024, month = 5).describe())
        assertEquals("2024年5月6日", ProfileDateFilter(year = 2024, month = 5, day = 6).describe())
        assertEquals(null, ProfileDateFilter().describe())
    }

    @Test
    fun contentFilterMatchesOnlyItsOwnKind() {
        val video = VideoInfo(title = "t", cover = "c", url = "u")
        val videoStatus = status(video = video)
        val plainStatus = status()

        val videoFilter = ProfileFilterState().also { it.update(content = ProfileContentFilter.Video) }
        assertTrue(videoFilter.matches(videoStatus))
        assertFalse(videoFilter.matches(plainStatus))

        val imageFilter = ProfileFilterState().also { it.update(content = ProfileContentFilter.Image) }
        assertFalse(imageFilter.matches(videoStatus))
    }

    @Test
    fun originalFilterDropsReposts() {
        val repost = status(retweeted = status())
        val original = status()
        val filter = ProfileFilterState().also { it.update(publish = ProfilePublishFilter.Original) }
        assertTrue(filter.matches(original))
        assertFalse(filter.matches(repost))
    }

    @Test
    fun dateFilterCombinesWithContentType() {
        val inRange = status(createdAt = "Wed May 15 08:00:00 +0800 2024", video = VideoInfo("t", "c", "u"))
        val outOfRange = status(createdAt = "Wed Jun 15 08:00:00 +0800 2024", video = VideoInfo("t", "c", "u"))
        val filter = ProfileFilterState().also {
            it.update(
                content = ProfileContentFilter.Video,
                date = ProfileDateFilter(year = 2024, month = 5),
            )
        }
        assertTrue(filter.matches(inRange))
        assertFalse(filter.matches(outOfRange))
        assertEquals(1, filter.revision)
    }
}
