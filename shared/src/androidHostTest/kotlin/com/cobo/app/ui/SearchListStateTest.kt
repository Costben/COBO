package com.cobo.app.ui

import androidx.compose.foundation.lazy.LazyListState
import org.junit.Assert.assertSame
import org.junit.Test

class SearchListStateTest {
    @Test
    fun keepsHotDiscoverScrollSeparateFromResultsAndSubPages() {
        val discover = LazyListState(firstVisibleItemIndex = 42, firstVisibleItemScrollOffset = 120)
        val subPage = LazyListState(firstVisibleItemIndex = 12, firstVisibleItemScrollOffset = 36)
        val results = LazyListState(firstVisibleItemIndex = 7, firstVisibleItemScrollOffset = 240)

        assertSame(
            discover,
            resolveSearchListState(
                showingHotList = true,
                hotSubPageScroll = null,
                discoverListState = discover,
                resultsListState = results,
            ),
        )
        assertSame(
            subPage,
            resolveSearchListState(
                showingHotList = true,
                hotSubPageScroll = subPage,
                discoverListState = discover,
                resultsListState = results,
            ),
        )
        assertSame(
            results,
            resolveSearchListState(
                showingHotList = false,
                hotSubPageScroll = null,
                discoverListState = discover,
                resultsListState = results,
            ),
        )
        assertSame(
            results,
            resolveSearchListState(
                showingHotList = false,
                hotSubPageScroll = subPage,
                discoverListState = discover,
                resultsListState = results,
            ),
        )
    }
}
