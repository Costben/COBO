package com.cobo.app.screen

import androidx.compose.ui.geometry.Offset
import com.cobo.app.ui.LongImageAspect
import com.cobo.app.ui.isLongImageAspect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LongImageMappingTest {

    @Test
    fun isLongImageAspectMatchesThreshold() {
        assertFalse(isLongImageAspect(null))
        assertFalse(isLongImageAspect(LongImageAspect))
        assertFalse(isLongImageAspect(1f))
        assertTrue(isLongImageAspect(LongImageAspect - 0.01f))
        assertTrue(isLongImageAspect(9f / 30f))
    }

    @Test
    fun scrollLeadsAndReachesCenterBeforeShrinkFinishes() {
        assertEquals(0f, longImageScrollFactor(0f, needsScroll = true), 0.0001f)
        assertEquals(0f, longImageShrinkFactor(0f, needsScroll = true), 0.0001f)

        // Early exit: scrolls smoothly toward thumbnail center before shrink starts
        val scrollEarly = longImageScrollFactor(0.18f, needsScroll = true)
        val shrinkEarly = longImageShrinkFactor(0.18f, needsScroll = true)
        assertEquals(0.25f, scrollEarly, 0.0001f)
        assertEquals(0f, shrinkEarly, 0.0001f)

        // By 0.72, scroll is locked at thumbnail center while shrink continues cleanly
        assertEquals(1f, longImageScrollFactor(0.72f, needsScroll = true), 0.0001f)
        val shrinkAtScrollEnd = longImageShrinkFactor(0.72f, needsScroll = true)
        assertTrue(shrinkAtScrollEnd in 0.6f..0.7f)

        // At completion both reach 1.0
        assertEquals(1f, longImageScrollFactor(1f, needsScroll = true), 0.0001f)
        assertEquals(1f, longImageShrinkFactor(1f, needsScroll = true), 0.0001f)
    }

    @Test
    fun noScrollRequiredShrinksDirectlyWithProgress() {
        assertEquals(1f, longImageScrollFactor(0f, needsScroll = false), 0.0001f)
        assertEquals(0f, longImageShrinkFactor(0f, needsScroll = false), 0.0001f)
        assertEquals(0.4f, longImageShrinkFactor(0.4f, needsScroll = false), 0.0001f)
        assertEquals(1f, longImageShrinkFactor(1f, needsScroll = false), 0.0001f)
    }

    @Test
    fun zoomedNormalImageReturnsToRestScaleAndOriginWithProgress() {
        val baseOffset = Offset(140f, -220f)
        val mid = resolveZoomExitTransform(
            progress = 0.5f,
            scale = 2.5f,
            baseOffset = baseOffset,
            restPos = Offset.Zero,
            isLong = false,
            hasTargetThumb = true,
            needsLongScroll = false,
        )
        assertEquals(1.75f, mid.scale, 0.0001f)
        assertEquals(70f, mid.offset.x, 0.0001f)
        assertEquals(-110f, mid.offset.y, 0.0001f)

        val end = resolveZoomExitTransform(
            progress = 0f,
            scale = 2.5f,
            baseOffset = baseOffset,
            restPos = Offset.Zero,
            isLong = false,
            hasTargetThumb = true,
            needsLongScroll = false,
        )
        assertEquals(1f, end.scale, 0.0001f)
        assertEquals(0f, end.offset.x, 0.0001f)
        assertEquals(0f, end.offset.y, 0.0001f)
    }

    @Test
    fun zoomedLongImageUnzoomsAndAlignsTopBeforeShrinkFinishes() {
        val restPos = Offset(0f, 600f)
        val baseOffset = Offset(-120f, -300f)

        val halfway = resolveZoomExitTransform(
            progress = 0.64f,
            scale = 2.5f,
            baseOffset = baseOffset,
            restPos = restPos,
            isLong = true,
            hasTargetThumb = true,
            needsLongScroll = true,
        )
        assertEquals(1.75f, halfway.scale, 0.0001f)
        assertEquals(-60f, halfway.offset.x, 0.0001f)
        assertEquals(150f, halfway.offset.y, 0.0001f)

        val scrollSettled = resolveZoomExitTransform(
            progress = 0.28f,
            scale = 2.5f,
            baseOffset = baseOffset,
            restPos = restPos,
            isLong = true,
            hasTargetThumb = true,
            needsLongScroll = true,
        )
        assertEquals(1f, scrollSettled.scale, 0.0001f)
        assertEquals(0f, scrollSettled.offset.x, 0.0001f)
        assertEquals(600f, scrollSettled.offset.y, 0.0001f)
    }

    @Test
    fun zoomedLongImageWithoutThumbKeepsScaleForInPlaceFade() {
        val baseOffset = Offset(80f, -150f)
        val res = resolveZoomExitTransform(
            progress = 0.4f,
            scale = 2.5f,
            baseOffset = baseOffset,
            restPos = Offset(0f, 600f),
            isLong = true,
            hasTargetThumb = false,
            needsLongScroll = true,
        )
        assertEquals(2.5f, res.scale, 0.0001f)
        assertEquals(baseOffset, res.offset)
    }
}
