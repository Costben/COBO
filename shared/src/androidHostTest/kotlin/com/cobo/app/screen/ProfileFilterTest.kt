package com.cobo.app.screen

import com.cobo.app.data.Status
import com.cobo.app.data.VideoInfo
import com.cobo.app.platform.epochMillisOfDate
import io.github.suqi8.coui.kmp.basic.DateValue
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
    fun dateRangeCoversStartToEndInclusive() {
        val date = ProfileDateFilter(
            start = DateValue(2024, 5, 1),
            end = DateValue(2024, 5, 15),
        )
        assertTrue(date.contains(epochMillisOfDate(2024, 5, 1)))
        assertTrue(date.contains(epochMillisOfDate(2024, 5, 10)))
        assertTrue(date.contains(epochMillisOfDate(2024, 5, 15) + 23 * 3_600_000L))
        assertFalse(date.contains(epochMillisOfDate(2024, 4, 30) + 23 * 3_600_000L))
        assertFalse(date.contains(epochMillisOfDate(2024, 5, 16)))
    }

    @Test
    fun singleDayRangeIsInclusiveOfWholeDay() {
        val date = ProfileDateFilter(
            start = DateValue(2024, 5, 15),
            end = DateValue(2024, 5, 15),
        )
        assertTrue(date.contains(epochMillisOfDate(2024, 5, 15)))
        assertTrue(date.contains(epochMillisOfDate(2024, 5, 15) + 23 * 3_600_000L))
        assertFalse(date.contains(epochMillisOfDate(2024, 5, 14) + 23 * 3_600_000L))
        assertFalse(date.contains(epochMillisOfDate(2024, 5, 16)))
        assertEquals("2024-05-15", date.describe())
    }

    @Test
    fun openEndedStartAndEndRangesWorkIndependently() {
        val fromMay = ProfileDateFilter(start = DateValue(2024, 5, 1))
        assertFalse(fromMay.contains(epochMillisOfDate(2024, 4, 30)))
        assertTrue(fromMay.contains(epochMillisOfDate(2024, 5, 1)))
        assertTrue(fromMay.contains(epochMillisOfDate(2026, 1, 1)))
        assertEquals("2024-05-01 起", fromMay.describe())

        val untilMidMay = ProfileDateFilter(end = DateValue(2024, 5, 15))
        assertTrue(untilMidMay.contains(epochMillisOfDate(2020, 1, 1)))
        assertTrue(untilMidMay.contains(epochMillisOfDate(2024, 5, 15) + 23 * 3_600_000L))
        assertFalse(untilMidMay.contains(epochMillisOfDate(2024, 5, 16)))
        assertEquals("至 2024-05-15", untilMidMay.describe())
    }

    @Test
    fun reversedRangeIsAutoNormalized() {
        val reversed = ProfileDateFilter(
            start = DateValue(2024, 6, 1),
            end = DateValue(2024, 5, 1),
        )
        assertEquals("2024-05-01 - 2024-06-01", reversed.describe())
        assertTrue(reversed.contains(epochMillisOfDate(2024, 5, 15)))
        assertFalse(reversed.contains(epochMillisOfDate(2024, 6, 2)))
    }

    @Test
    fun unparsableTimeKeepsItem() {
        assertTrue(
            ProfileDateFilter(
                start = DateValue(2024, 1, 1),
                end = DateValue(2024, 12, 31),
            ).contains(0L),
        )
    }

    @Test
    fun describeFormatsRangeStates() {
        assertEquals(null, ProfileDateFilter().describe())
        assertEquals(
            "2024-05-06",
            ProfileDateFilter(start = DateValue(2024, 5, 6), end = DateValue(2024, 5, 6)).describe(),
        )
        assertEquals(
            "2024-05-01 - 2024-05-31",
            ProfileDateFilter(start = DateValue(2024, 5, 1), end = DateValue(2024, 5, 31)).describe(),
        )
        assertEquals("2024-05-01 起", ProfileDateFilter(start = DateValue(2024, 5, 1)).describe())
        assertEquals("至 2024-05-31", ProfileDateFilter(end = DateValue(2024, 5, 31)).describe())
    }

    @Test
    fun nextDateValueRollsAcrossMonthLeapYearAndYear() {
        assertEquals(DateValue(2024, 2, 29), nextDateValue(DateValue(2024, 2, 28)))
        assertEquals(DateValue(2024, 3, 1), nextDateValue(DateValue(2024, 2, 29)))
        assertEquals(DateValue(2025, 3, 1), nextDateValue(DateValue(2025, 2, 28)))
        assertEquals(DateValue(2025, 1, 1), nextDateValue(DateValue(2024, 12, 31)))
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
                date = ProfileDateFilter(
                    start = DateValue(2024, 5, 1),
                    end = DateValue(2024, 5, 31),
                ),
            )
        }
        assertTrue(filter.matches(inRange))
        assertFalse(filter.matches(outOfRange))
        assertEquals(1, filter.revision)
    }

    @Test
    fun publishFilterLabelsDistinguishSelfAndOthers() {
        assertEquals("微博", ProfilePublishFilter.All.tabLabel(isSelf = false))
        assertEquals("原创微博", ProfilePublishFilter.Original.tabLabel(isSelf = false))
        assertEquals("他的赞", ProfilePublishFilter.Likes.tabLabel(isSelf = false))
        assertEquals("我的赞", ProfilePublishFilter.Likes.tabLabel(isSelf = true))
        assertEquals("他的赞", ProfilePublishFilter.Likes.displayLabel(isSelf = false))
        assertEquals("我的赞", ProfilePublishFilter.Likes.displayLabel(isSelf = true))
    }

    @Test
    fun clearSheetFiltersPreservesPublishFilter() {
        val state = ProfileFilterState().also {
            it.update(
                publish = ProfilePublishFilter.Original,
                content = ProfileContentFilter.Video,
                date = ProfileDateFilter(
                    start = DateValue(2025, 1, 1),
                    end = DateValue(2025, 12, 31),
                ),
            )
        }
        assertTrue(state.active)
        assertTrue(state.sheetFilterActive)

        state.clearSheetFilters()

        assertEquals(ProfilePublishFilter.Original, state.publish)
        assertEquals(ProfileContentFilter.All, state.content)
        assertEquals(ProfileDateFilter(), state.date)
        assertFalse(state.sheetFilterActive)
        assertTrue(state.active)

        state.clear()
        assertFalse(state.active)
    }
}
