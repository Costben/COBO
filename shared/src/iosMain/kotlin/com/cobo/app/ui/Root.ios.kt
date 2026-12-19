package com.cobo.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.cobo.app.platform.ScreenCornerRadiiDp
import com.cobo.app.platform.rememberDuoWindowGeometry
import io.github.suqi8.coui.kmp.utils.getRoundedCorner

internal actual val platformUsesCustomEdgeSwipeBack: Boolean = true

internal actual fun Modifier.platformRootSemantics(): Modifier = this

@Composable
internal actual fun rememberScreenCornerRadii(): ScreenCornerRadiiDp {
    val bridged = rememberDuoWindowGeometry().cornerRadii
    val hasBridged = bridged.topLeft > 0f || bridged.topRight > 0f || bridged.bottomLeft > 0f || bridged.bottomRight > 0f
    if (hasBridged) return bridged
    val fallback = getRoundedCorner().value
    return remember(fallback) {
        ScreenCornerRadiiDp(
            topLeft = fallback,
            topRight = fallback,
            bottomLeft = fallback,
            bottomRight = fallback,
        )
    }
}

@Composable
actual fun CoboPredictiveBackHandler(nav: NavState) {
    // iOS 路由栈返回由根节点双侧 EdgeSwipeBackOverlay 交互式驱动。
    @Suppress("UNUSED_EXPRESSION")
    nav
}
