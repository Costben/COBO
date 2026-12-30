package com.cobo.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

actual fun supportsGpuSquircleCornerMask(): Boolean = false

actual class GpuSquircleCornerMask actual constructor() {
    actual fun drawMask(
        scope: DrawScope,
        width: Float,
        height: Float,
        topLeft: Float,
        topRight: Float,
        bottomRight: Float,
        bottomLeft: Float,
        weight: Float,
        squircleEnabled: Boolean,
        aaPx: Float,
    ) = Unit

    actual fun drawInverseFill(
        scope: DrawScope,
        width: Float,
        height: Float,
        topLeft: Float,
        topRight: Float,
        bottomRight: Float,
        bottomLeft: Float,
        weight: Float,
        squircleEnabled: Boolean,
        color: Color,
        aaPx: Float,
    ) = Unit
}
