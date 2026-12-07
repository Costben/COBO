package com.cobo.app

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

@OptIn(ExperimentalComposeUiApi::class)
fun MainViewController(): UIViewController {
    App.ensureInitialized()
    val syncBench = com.cobo.app.platform.platformPerfBenchMode() == "sync"
    return ComposeUIViewController(
        configure = {
            if (syncBench) parallelRendering = false
        },
    ) {
        CoboAppRoot()
    }
}

fun handleIncomingUrl(url: String) {
    App.enqueueDeepLink(url)
}
