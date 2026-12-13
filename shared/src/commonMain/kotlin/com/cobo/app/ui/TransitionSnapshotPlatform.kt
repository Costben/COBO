package com.cobo.app.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer

internal const val BackdropLightPivot = 0.22f
internal const val BackdropMidPivot = 0.52f

internal class BackdropBlurTiers(
    val light: ImageBitmap,
    val mid: ImageBitmap,
    val heavy: ImageBitmap,
    val width: Int,
    val height: Int,
)

internal expect val platformUsesNativeOffscreenLayerCache: Boolean

internal expect fun DrawScope.rasterizeLayerToImageBitmap(
    layer: GraphicsLayer,
    scale: Float = 1f,
): ImageBitmap?

internal expect fun DrawScope.captureBlurredBackdropTiers(
    sourceLayer: GraphicsLayer,
    maxBlurRadiusPx: Float,
    sourceBitmap: ImageBitmap? = null,
): BackdropBlurTiers?

internal expect fun warmupTransitionSnapshotEngine(maxBlurRadiusPx: Float)
