package com.cobo.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

expect fun supportsGpuSquircleCornerMask(): Boolean

expect class GpuSquircleCornerMask() {
    fun drawMask(
        scope: DrawScope,
        width: Float,
        height: Float,
        topLeft: Float,
        topRight: Float,
        bottomRight: Float,
        bottomLeft: Float,
        weight: Float,
        squircleEnabled: Boolean,
        aaPx: Float = 1f,
    )

    fun drawInverseFill(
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
        aaPx: Float = 1f,
    )
}
