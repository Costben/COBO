package com.cobo.app.ui

import android.graphics.RuntimeShader as AndroidRuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.min

private const val CIRCLE_BLEND_START = 0.7853982f

private const val G2_SQUIRCLE_MASK_AGSL = """
    uniform float2 in_size;
    uniform float4 in_radii;
    uniform float4 in_exps;
    uniform float in_aa;

    half4 main(float2 xy) {
        float2 halfSize = in_size * 0.5;
        float2 p = xy - halfSize;
        bool isRight = p.x >= 0.0;
        bool isBottom = p.y >= 0.0;
        float r = isBottom ? (isRight ? in_radii.z : in_radii.w) : (isRight ? in_radii.y : in_radii.x);
        float n = isBottom ? (isRight ? in_exps.z : in_exps.w) : (isRight ? in_exps.y : in_exps.x);
        if (r <= 0.5) return half4(0.0, 0.0, 0.0, 1.0);
        float2 q = max(abs(p) - (halfSize - r), float2(0.0));
        if (q.x <= 0.0 && q.y <= 0.0) return half4(0.0, 0.0, 0.0, 1.0);
        float2 u = q / r;
        float f = pow(u.x, n) + pow(u.y, n);
        float g = f > 0.0 ? pow(f, 1.0 / n) : 0.0;
        float invG = g > 1e-4 ? (1.0 / g) : 0.0;
        float nm1 = n - 1.0;
        float gx = u.x > 1e-4 ? pow(u.x * invG, nm1) : 0.0;
        float gy = u.y > 1e-4 ? pow(u.y * invG, nm1) : 0.0;
        float grad = max(sqrt(gx * gx + gy * gy), 0.25);
        float dist = (g - 1.0) * r / grad;
        float a = clamp(0.5 - dist / max(in_aa, 0.25), 0.0, 1.0);
        return half4(0.0, 0.0, 0.0, half(a));
    }
"""

private const val G2_SQUIRCLE_INVERSE_FILL_AGSL = """
    uniform float2 in_size;
    uniform float4 in_radii;
    uniform float4 in_exps;
    uniform float in_aa;
    uniform half4 in_color;

    half4 main(float2 xy) {
        float2 halfSize = in_size * 0.5;
        float2 p = xy - halfSize;
        bool isRight = p.x >= 0.0;
        bool isBottom = p.y >= 0.0;
        float r = isBottom ? (isRight ? in_radii.z : in_radii.w) : (isRight ? in_radii.y : in_radii.x);
        float n = isBottom ? (isRight ? in_exps.z : in_exps.w) : (isRight ? in_exps.y : in_exps.x);
        if (r <= 0.5) return half4(0.0);
        float2 q = max(abs(p) - (halfSize - r), float2(0.0));
        if (q.x <= 0.0 && q.y <= 0.0) return half4(0.0);
        float2 u = q / r;
        float f = pow(u.x, n) + pow(u.y, n);
        float g = f > 0.0 ? pow(f, 1.0 / n) : 0.0;
        float invG = g > 1e-4 ? (1.0 / g) : 0.0;
        float nm1 = n - 1.0;
        float gx = u.x > 1e-4 ? pow(u.x * invG, nm1) : 0.0;
        float gy = u.y > 1e-4 ? pow(u.y * invG, nm1) : 0.0;
        float grad = max(sqrt(gx * gx + gy * gy), 0.25);
        float dist = (g - 1.0) * r / grad;
        float a = clamp(0.5 - dist / max(in_aa, 0.25), 0.0, 1.0);
        half invA = half(1.0 - a);
        return half4(in_color.rgb * invA, in_color.a * invA);
    }
"""

actual fun supportsGpuSquircleCornerMask(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

// C7: GPU 解析式 G2 连续曲率四角裁剪掩码，避免动态 Generic Path 逐帧触发软件裁剪光栅化。
actual class GpuSquircleCornerMask actual constructor() {
    private val shader: AndroidRuntimeShader? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AndroidRuntimeShader(G2_SQUIRCLE_MASK_AGSL)
        } else {
            null
        }
    private val maskBrush: ShaderBrush? = shader?.let(::ShaderBrush)

    private val inverseShader: AndroidRuntimeShader? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            AndroidRuntimeShader(G2_SQUIRCLE_INVERSE_FILL_AGSL)
        } else {
            null
        }
    private val inverseBrush: ShaderBrush? = inverseShader?.let(::ShaderBrush)

    private fun expFor(r: Float, halfMin: Float, weight: Float, squircleEnabled: Boolean): Float {
        if (!squircleEnabled) return 2.0f
        val base = weight.coerceAtLeast(2.0f)
        val threshold = halfMin * CIRCLE_BLEND_START
        val range = halfMin - threshold
        val cw = if (range <= 0f) 1f else ((r - threshold) / range).coerceIn(0f, 1f)
        return base + (2.0f - base) * cw
    }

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
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val s = shader ?: return
        val brush = maskBrush ?: return
        if (width <= 0f || height <= 0f) return
        val halfMin = min(width, height) * 0.5f
        val tl = topLeft.coerceIn(0f, halfMin)
        val tr = topRight.coerceIn(0f, halfMin)
        val br = bottomRight.coerceIn(0f, halfMin)
        val bl = bottomLeft.coerceIn(0f, halfMin)
        if (tl <= 0.5f && tr <= 0.5f && br <= 0.5f && bl <= 0.5f) return

        drawCornersApi33(
            scope = scope,
            shader = s,
            brush = brush,
            blendMode = BlendMode.DstIn,
            width = width,
            height = height,
            tl = tl,
            tr = tr,
            br = br,
            bl = bl,
            eTL = expFor(tl, halfMin, weight, squircleEnabled),
            eTR = expFor(tr, halfMin, weight, squircleEnabled),
            eBR = expFor(br, halfMin, weight, squircleEnabled),
            eBL = expFor(bl, halfMin, weight, squircleEnabled),
            aaPx = aaPx.coerceAtLeast(0.5f),
        )
    }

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
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val s = inverseShader ?: return
        val brush = inverseBrush ?: return
        if (width <= 0f || height <= 0f || color.alpha <= 0f) return
        val halfMin = min(width, height) * 0.5f
        val tl = topLeft.coerceIn(0f, halfMin)
        val tr = topRight.coerceIn(0f, halfMin)
        val br = bottomRight.coerceIn(0f, halfMin)
        val bl = bottomLeft.coerceIn(0f, halfMin)
        if (tl <= 0.5f && tr <= 0.5f && br <= 0.5f && bl <= 0.5f) return

        setInverseColorUniformApi33(s, color)
        drawCornersApi33(
            scope = scope,
            shader = s,
            brush = brush,
            blendMode = BlendMode.SrcOver,
            width = width,
            height = height,
            tl = tl,
            tr = tr,
            br = br,
            bl = bl,
            eTL = expFor(tl, halfMin, weight, squircleEnabled),
            eTR = expFor(tr, halfMin, weight, squircleEnabled),
            eBR = expFor(br, halfMin, weight, squircleEnabled),
            eBL = expFor(bl, halfMin, weight, squircleEnabled),
            aaPx = aaPx.coerceAtLeast(0.5f),
        )
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun setInverseColorUniformApi33(
        shader: AndroidRuntimeShader,
        color: Color,
    ) {
        shader.setFloatUniform("in_color", color.red, color.green, color.blue, color.alpha)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun drawCornersApi33(
        scope: DrawScope,
        shader: AndroidRuntimeShader,
        brush: ShaderBrush,
        blendMode: BlendMode,
        width: Float,
        height: Float,
        tl: Float,
        tr: Float,
        br: Float,
        bl: Float,
        eTL: Float,
        eTR: Float,
        eBR: Float,
        eBL: Float,
        aaPx: Float,
    ) {
        shader.setFloatUniform("in_size", width, height)
        shader.setFloatUniform("in_radii", tl, tr, br, bl)
        shader.setFloatUniform("in_exps", eTL, eTR, eBR, eBL)
        shader.setFloatUniform("in_aa", aaPx)
        with(scope) {
            if (tl > 0.5f) {
                drawRect(brush = brush, topLeft = Offset.Zero, size = Size(tl, tl), blendMode = blendMode)
            }
            if (tr > 0.5f) {
                drawRect(brush = brush, topLeft = Offset(width - tr, 0f), size = Size(tr, tr), blendMode = blendMode)
            }
            if (br > 0.5f) {
                drawRect(brush = brush, topLeft = Offset(width - br, height - br), size = Size(br, br), blendMode = blendMode)
            }
            if (bl > 0.5f) {
                drawRect(brush = brush, topLeft = Offset(0f, height - bl), size = Size(bl, bl), blendMode = blendMode)
            }
        }
    }
}
