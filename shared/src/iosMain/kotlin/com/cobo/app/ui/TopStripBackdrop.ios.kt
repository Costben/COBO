package com.cobo.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LayerBackdrop

@Stable
actual class SharedTopStripHost internal constructor(
    private val source: LayerBackdrop,
) {
    actual val backdrop: Backdrop
        get() = source
}

@Composable
actual fun rememberSharedTopStripBackdrop(
    source: LayerBackdrop,
    enabled: Boolean,
    stripHeightPx: () -> Int,
): SharedTopStripHost = remember(source) { SharedTopStripHost(source) }

actual fun Modifier.recordTopStrip(host: SharedTopStripHost): Modifier = this
