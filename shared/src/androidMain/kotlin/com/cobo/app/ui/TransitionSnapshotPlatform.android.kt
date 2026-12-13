package com.cobo.app.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer

internal actual val platformUsesNativeOffscreenLayerCache: Boolean = true

internal actual fun DrawScope.rasterizeLayerToImageBitmap(
    layer: GraphicsLayer,
    scale: Float,
): ImageBitmap? = null

internal actual fun DrawScope.captureBlurredBackdropTiers(
    sourceLayer: GraphicsLayer,
    maxBlurRadiusPx: Float,
    sourceBitmap: ImageBitmap?,
): BackdropBlurTiers? = null

internal actual fun warmupTransitionSnapshotEngine(maxBlurRadiusPx: Float) = Unit
