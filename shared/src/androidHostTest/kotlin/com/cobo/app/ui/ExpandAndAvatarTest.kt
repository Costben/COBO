package com.cobo.app.ui

import coil3.memory.MemoryCache
import com.cobo.app.data.AnimationSpeed
import com.cobo.app.ui.components.AvatarMemoryKeyCache
import com.cobo.app.ui.components.canonicalAvatarCacheKey
import com.cobo.app.ui.components.canonicalAvatarMediaId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpandAndAvatarTest {
    @Test
    fun canonicalAvatarCacheKeyNormalizesWeiboCdnHostAndRotatingSignatureQuery() {
        val timelineUrl = "https://tvax2.sinaimg.cn/crop.0.0.512.512.180/006abcde1234.jpg?KID=imgbed,tva&Expires=1795585000&ssig=AAA111"
        val detailUrl = "https://tvax4.sinaimg.cn/crop.0.0.512.512.180/006abcde1234.jpg?KID=imgbed,tva&Expires=1795589999&ssig=BBB222"
        val otherAvatar = "https://tvax4.sinaimg.cn/crop.0.0.512.512.180/006different.jpg?KID=imgbed,tva&Expires=1795589999&ssig=BBB222"

        assertEquals(
            canonicalAvatarCacheKey(timelineUrl),
            canonicalAvatarCacheKey(detailUrl),
        )
        assertNotEquals(
            canonicalAvatarCacheKey(timelineUrl),
            canonicalAvatarCacheKey(otherAvatar),
        )
    }

    @Test
    fun canonicalAvatarMediaIdMatchesSameUserAcrossResolutionPathsAndExcludesDefaults() {
        val timelineUrl = "https://tvax2.sinaimg.cn/crop.0.0.512.512.180/006abcde1234.jpg?KID=imgbed,tva&Expires=1795585000&ssig=AAA111"
        val hdDetailUrl = "https://wx1.sinaimg.cn/orj480/006abcde1234.jpg"
        val otherAvatar = "https://tvax4.sinaimg.cn/orj480/006different.jpg"
        val defaultAvatar = "https://tvax1.sinaimg.cn/default/images/default_avatar_male_180.gif?Expires=1795459984"
        val nonSinaUrl = "https://example.com/avatar/006abcde1234.jpg"

        assertEquals("006abcde1234.jpg", canonicalAvatarMediaId(timelineUrl))
        assertEquals(canonicalAvatarMediaId(timelineUrl), canonicalAvatarMediaId(hdDetailUrl))
        assertNotEquals(canonicalAvatarMediaId(timelineUrl), canonicalAvatarMediaId(otherAvatar))
        assertNull(canonicalAvatarMediaId(defaultAvatar))
        assertNull(canonicalAvatarMediaId(nonSinaUrl))
    }

    @Test
    fun avatarMemoryKeyCachePreservesExactKeyAndEvictsOldestBeyondCapacity() {
        AvatarMemoryKeyCache.clear()
        try {
            val firstKey = MemoryCache.Key("avatar:first", mapOf("coil#size" to "256x256"))
            AvatarMemoryKeyCache.put("avatar:first", firstKey)
            assertEquals(firstKey, AvatarMemoryKeyCache.get("avatar:first"))

            for (i in 1..256) {
                AvatarMemoryKeyCache.put("avatar:$i", MemoryCache.Key("avatar:$i"))
            }
            assertNull(AvatarMemoryKeyCache.get("avatar:first"))
            assertEquals(MemoryCache.Key("avatar:256"), AvatarMemoryKeyCache.get("avatar:256"))
        } finally {
            AvatarMemoryKeyCache.clear()
        }
    }

    @Test
    fun predictivePopPreparationAndResetManageBelowFrozenCleanly() {
        val entry = NavEntry(Route.Profile("1001")).apply {
            previewing = true
            followFlingActive = true
        }
        assertFalse(prepareExpandPredictivePop(entry))
        assertTrue(entry.belowFrozen)

        resetPredictivePopState(entry, exiting = false)
        assertFalse(entry.exiting)
        assertFalse(entry.previewing)
        assertFalse(entry.followFlingActive)
        assertFalse(entry.belowFrozen)

        entry.previewing = true
        entry.followFlingActive = true
        entry.belowFrozen = true
        resetPredictivePopState(entry, exiting = true)
        assertTrue(entry.exiting)
        assertFalse(entry.previewing)
        assertFalse(entry.followFlingActive)
        assertFalse(entry.belowFrozen)
    }

    @Test
    fun animationSpeedProvidesThreeOrderedTiers() {
        assertEquals(3, AnimationSpeed.entries.size)
        assertEquals(AnimationSpeed.Standard, AnimationSpeed.fromKey(null))
        assertEquals(AnimationSpeed.Slow, AnimationSpeed.fromKey("slow"))
        assertTrue(AnimationSpeed.Fast.scaleDuration(ExpandEnterMillis) < AnimationSpeed.Standard.scaleDuration(ExpandEnterMillis))
        assertTrue(AnimationSpeed.Standard.scaleDuration(ExpandEnterMillis) < AnimationSpeed.Slow.scaleDuration(ExpandEnterMillis))
    }
}
