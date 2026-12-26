package com.cobo.app.screen

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchSkeletonsTest {
    @Test
    fun mapsEverySearchTabToMatchingSkeletonKind() {
        val expected = mapOf(
            SearchTab.Weibo to SearchSkeletonKind.StatusFeed,
            SearchTab.Following to SearchSkeletonKind.StatusFeed,
            SearchTab.Pictures to SearchSkeletonKind.PictureFeed,
            SearchTab.Videos to SearchSkeletonKind.VideoFeed,
            SearchTab.Users to SearchSkeletonKind.Users,
            SearchTab.Topics to SearchSkeletonKind.Topics,
            SearchTab.SuperTopics to SearchSkeletonKind.Topics,
            SearchTab.Places to SearchSkeletonKind.Topics,
        )
        assertEquals(SearchTab.entries.toSet(), expected.keys)
        expected.forEach { (tab, kind) ->
            assertEquals("Unexpected skeleton kind for $tab", kind, resolveSearchSkeletonKind(tab))
        }
    }

    @Test
    fun hotSearchSkeletonSpecsHaveValidProportions() {
        assertTrue(HotSearchSkeletonSpecs.size >= 8)
        HotSearchSkeletonSpecs.forEach { spec ->
            assertTrue(spec.titleFraction in 0.4f..0.95f)
            assertTrue(spec.detailWidthDp in 32..64)
        }
        assertTrue(HotSearchSkeletonSpecs.any { it.showBadge })
        assertTrue(HotSearchSkeletonSpecs.any { !it.showBadge })
    }
}
