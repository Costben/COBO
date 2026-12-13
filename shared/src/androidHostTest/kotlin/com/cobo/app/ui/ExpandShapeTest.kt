package com.cobo.app.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.squircle.SquircleDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

// C7
class ExpandShapeTest {

    @Test
    fun interpolatesCornerWeightSmoothlyFromCardToScreen() {
        val originWeight = CardDefaults.GroupWeight
        assertEquals(originWeight, interpolateExpandCornerWeight(originWeight, 0f), 0.0001f)
        assertEquals(SquircleDefaults.WeightNormal, interpolateExpandCornerWeight(originWeight, 1f), 0.0001f)
        assertEquals(originWeight, interpolateExpandCornerWeight(originWeight, -0.02f), 0.0001f)
    }

    @Test
    fun exitTrajectoryConvergesHeightAndAppliesBounceWhenProgressOvershootsNegative() {
        val density = Density(2f)
        val bounds = Rect(left = 24f, top = 300f, right = 1056f, bottom = 900f)

        val midExit = with(density) {
            computeExpandFrame(
                bounds = bounds,
                stageWidth = 1080f,
                stageHeight = 2400f,
                dragOffset = Offset.Zero,
                p = 0.5f,
                exiting = true,
            )
        }
        val midEnter = with(density) {
            computeExpandFrame(
                bounds = bounds,
                stageWidth = 1080f,
                stageHeight = 2400f,
                dragOffset = Offset.Zero,
                p = 0.5f,
                exiting = false,
            )
        }
        assertTrue(midExit.height < midEnter.height)

        val bounced = with(density) {
            computeExpandFrame(
                bounds = bounds,
                stageWidth = 1080f,
                stageHeight = 2400f,
                dragOffset = Offset.Zero,
                p = -0.015f,
                exiting = true,
            )
        }
        assertEquals(0f, bounced.pClamped, 0.0001f)
        assertTrue(bounced.width < bounds.width)
        assertTrue(bounced.height < bounds.height)
    }

    @Test
    fun returnsRectangleWhenRadiusCollapsesToZero() {
        val shape = ExpandShape(
            widthPx = 320f,
            heightPx = 480f,
            radiusPx = 0.25f,
            weight = 0.5f,
            squircleEnabled = true,
        )
        val outline = shape.createOutline(
            size = Size(320f, 480f),
            layoutDirection = LayoutDirection.Ltr,
            density = Density(2f),
        )
        assertTrue(outline is Outline.Rectangle)
    }
}
