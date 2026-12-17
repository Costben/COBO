package com.cobo.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedWallpaperTest {
    @Test
    fun clampFunctionsEnforceValidRanges() {
        assertEquals(0f, FeedWallpaperStore.clampScrimAlpha(-0.5f), 0.0001f)
        assertEquals(0.85f, FeedWallpaperStore.clampScrimAlpha(1.2f), 0.0001f)
        assertEquals(0.35f, FeedWallpaperStore.clampScrimAlpha(0.35f), 0.0001f)

        assertEquals(0f, FeedWallpaperStore.clampBlurDp(-4f), 0.0001f)
        assertEquals(24f, FeedWallpaperStore.clampBlurDp(50f), 0.0001f)
        assertEquals(12f, FeedWallpaperStore.clampBlurDp(12f), 0.0001f)

        assertEquals(0.45f, FeedWallpaperStore.clampCardAlpha(0.1f), 0.0001f)
        assertEquals(1f, FeedWallpaperStore.clampCardAlpha(1.4f), 0.0001f)
        assertEquals(0.86f, FeedWallpaperStore.clampCardAlpha(0.86f), 0.0001f)
    }

    @Test
    fun stackBlurSmoothsPixelsAndPreservesOpaqueAlpha() {
        val w = 16
        val h = 16
        val pixels = IntArray(w * h) { idx ->
            val x = idx % w
            if (x < w / 2) 0xFFFF0000.toInt() else 0xFF0000FF.toInt()
        }
        stackBlurArgb(pixels, w, h, radius = 3)
        // 边界保持不透明（不衰减成黑色或半透明）
        for (p in pixels) {
            assertEquals(0xFF, (p ushr 24) and 0xFF)
        }
        // 中缝两侧应出现平滑过渡色，而不是保留纯红/纯蓝阶跃
        val leftCenter = pixels[8 * w + 7]
        val blueChannel = leftCenter and 0xFF
        val redChannel = (leftCenter ushr 16) and 0xFF
        assertTrue(redChannel in 100..220)
        assertTrue(blueChannel in 35..150)
    }
}
