@file:OptIn(InternalCouiBlurApi::class)

package com.cobo.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.BackdropEffectScope
import io.github.suqi8.coui.kmp.blur.DelegatingBackdrop
import io.github.suqi8.coui.kmp.blur.InternalCouiBlurApi
import io.github.suqi8.coui.kmp.blur.LayerBackdrop
import io.github.suqi8.coui.kmp.blur.isReadyForSampling

private const val TOP_STRIP_SCALE = 4

@Stable
actual class SharedTopStripHost internal constructor(
    internal val source: LayerBackdrop,
    internal val stripLayer: GraphicsLayer,
    internal var enabled: Boolean,
    internal var stripHeightPxProvider: () -> Int,
) {
    internal var sourceCoordinates: LayoutCoordinates? = null
    internal var recordedFullWidthPx: Int = 0
    internal var recordedFullHeightPx: Int = 0
    internal var hasStripRecorded: Boolean = false

    private val sharedBackdrop = SharedQuarterTopStripBackdrop(this)

    actual val backdrop: Backdrop
        get() = sharedBackdrop

    internal fun recordAfterSourceDraw(scope: ContentDrawScope) {
        if (!enabled || stripLayer.isReleased) {
            hasStripRecorded = false
            return
        }
        if (!source.isReadyForSampling || source.graphicsLayer.isReleased) {
            hasStripRecorded = false
            return
        }
        val fullW = scope.size.width.toInt()
        val fullH = scope.size.height.toInt()
        if (fullW <= 0 || fullH <= 0) {
            hasStripRecorded = false
            return
        }
        val stripH = stripHeightPxProvider().coerceIn(0, fullH)
        if (stripH <= 0) {
            hasStripRecorded = false
            return
        }
        val qW = ((fullW + TOP_STRIP_SCALE - 1) / TOP_STRIP_SCALE).coerceAtLeast(1)
        val qH = ((stripH + TOP_STRIP_SCALE - 1) / TOP_STRIP_SCALE).coerceAtLeast(1)
        if (stripLayer.compositingStrategy != CompositingStrategy.Offscreen) {
            stripLayer.compositingStrategy = CompositingStrategy.Offscreen
        }
        val inv = 1f / TOP_STRIP_SCALE
        stripLayer.record(
            density = scope,
            layoutDirection = scope.layoutDirection,
            size = IntSize(qW, qH),
        ) {
            scale(inv, inv, Offset.Zero) {
                drawLayer(source.graphicsLayer)
            }
        }
        recordedFullWidthPx = fullW
        recordedFullHeightPx = stripH
        hasStripRecorded = true
    }

    internal fun canServeRegion(
        coordinates: LayoutCoordinates?,
        consumerHeightPx: Float,
    ): Offset? {
        if (!enabled || !hasStripRecorded || stripLayer.isReleased) return null
        val target = coordinates?.takeIf { it.isAttached } ?: return null
        val src = sourceCoordinates?.takeIf { it.isAttached } ?: return null
        val offset = try {
            src.localPositionOf(target, Offset.Zero)
        } catch (_: Exception) {
            target.positionInWindow() - src.positionInWindow()
        }
        if (!offset.x.isFinite() || !offset.y.isFinite()) return null
        if (offset.y + consumerHeightPx <= 0f) return null
        if (offset.y + consumerHeightPx > recordedFullHeightPx + 8f) return null
        return offset
    }
}

private class SharedQuarterTopStripBackdrop(
    private val host: SharedTopStripHost,
) : DelegatingBackdrop {

    override val upstreamBackdrop: Backdrop
        get() = host.source

    override val isCoordinatesDependent: Boolean = true

    override val offsetResidualX: Float = 0f
    override val offsetResidualY: Float = 0f

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
        downscaleFactor: Int,
    ) {
        val consumerHeightPx = (density as? BackdropEffectScope)?.size?.height
            ?: (coordinates?.takeIf { it.isAttached }?.size?.height?.toFloat() ?: (size.height * downscaleFactor))
        val offset = if (layerBlock == null) {
            host.canServeRegion(coordinates, consumerHeightPx)
        } else {
            null
        }
        if (offset == null) {
            with(host.source) {
                drawBackdrop(
                    density = density,
                    coordinates = coordinates,
                    layerBlock = layerBlock,
                    downscaleFactor = downscaleFactor,
                )
            }
            return
        }
        val strip = host.stripLayer
        val inv = if (downscaleFactor > 1) 1f / downscaleFactor else 1f
        val s = TOP_STRIP_SCALE.toFloat() * inv
        translate(-offset.x * inv, -offset.y * inv) {
            if (s == 1f) {
                drawLayer(strip)
            } else {
                scale(s, s, Offset.Zero) {
                    drawLayer(strip)
                }
            }
        }
    }
}

@Composable
actual fun rememberSharedTopStripBackdrop(
    source: LayerBackdrop,
    enabled: Boolean,
    stripHeightPx: () -> Int,
): SharedTopStripHost {
    val stripLayer = rememberGraphicsLayer()
    val currentHeight = rememberUpdatedState(stripHeightPx)
    val host = remember(source, stripLayer) {
        SharedTopStripHost(
            source = source,
            stripLayer = stripLayer,
            enabled = enabled,
            stripHeightPxProvider = { currentHeight.value() },
        )
    }
    SideEffect {
        host.enabled = enabled
        host.stripHeightPxProvider = { currentHeight.value() }
    }
    DisposableEffect(host) {
        onDispose {
            host.sourceCoordinates = null
            host.hasStripRecorded = false
        }
    }
    return host
}

actual fun Modifier.recordTopStrip(host: SharedTopStripHost): Modifier = this
    .onGloballyPositioned { coords ->
        if (coords.isAttached) {
            host.sourceCoordinates = coords
        }
    }
    .drawWithContent {
        drawContent()
        host.recordAfterSourceDraw(this)
    }
