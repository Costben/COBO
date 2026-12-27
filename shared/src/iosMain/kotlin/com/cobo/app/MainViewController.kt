package com.cobo.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

@OptIn(ExperimentalComposeUiApi::class)
fun MainViewController(): UIViewController {
    App.ensureInitialized()
    return ComposeUIViewController(
        configure = {
            // 关闭后台并发 Metal 编码，避免切换主标签时离屏玻璃模糊图层与原生视图竞态导致底栏闪断一帧（C1, C2）。
            parallelRendering = false
        },
    ) {
        CoboAppRoot()
    }
}

fun handleIncomingUrl(url: String) {
    App.enqueueDeepLink(url)
}

fun handleShortcutAction(type: String): Boolean = App.handleShortcutAction(type)

fun updateDuoWindowGeometry(
    safeLeft: Double,
    safeTop: Double,
    safeRight: Double,
    safeBottom: Double,
    verticalBarEdge: Int,
    occlusionsEncoded: String,
    divisionsEncoded: String,
    cornerTopLeft: Double,
    cornerTopRight: Double,
    cornerBottomLeft: Double,
    cornerBottomRight: Double,
) {
    com.cobo.app.platform.setIosDuoWindowGeometry(
        safeLeft = safeLeft,
        safeTop = safeTop,
        safeRight = safeRight,
        safeBottom = safeBottom,
        verticalBarEdge = verticalBarEdge,
        occlusionsEncoded = occlusionsEncoded,
        divisionsEncoded = divisionsEncoded,
        cornerTopLeft = cornerTopLeft,
        cornerTopRight = cornerTopRight,
        cornerBottomLeft = cornerBottomLeft,
        cornerBottomRight = cornerBottomRight,
    )
}
