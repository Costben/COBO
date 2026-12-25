package com.cobo.app.screen

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopicFeedStateTest {

    @Test
    fun showsLoadingBeforeInitialLoadCompletesAndDuringRefresh() {
        assertTrue(shouldShowTopicFeedLoading(refreshing = false, loaded = false, error = null))
        assertTrue(shouldShowTopicFeedLoading(refreshing = true, loaded = true, error = null))
        assertTrue(shouldShowTopicFeedLoading(refreshing = true, loaded = false, error = "boom"))
    }

    @Test
    fun stopsLoadingAfterLoadedOrOnError() {
        assertFalse(shouldShowTopicFeedLoading(refreshing = false, loaded = true, error = null))
        assertFalse(shouldShowTopicFeedLoading(refreshing = false, loaded = false, error = "网络错误"))
        assertFalse(shouldShowTopicFeedLoading(refreshing = false, loaded = true, error = "刷新失败"))
    }
}
