package com.cobo.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import io.github.suqi8.coui.kmp.blur.Backdrop
import io.github.suqi8.coui.kmp.blur.LayerBackdrop

@Stable
expect class SharedTopStripHost {
    val backdrop: Backdrop
}

@Composable
expect fun rememberSharedTopStripBackdrop(
    source: LayerBackdrop,
    enabled: Boolean,
    stripHeightPx: () -> Int,
): SharedTopStripHost

expect fun Modifier.recordTopStrip(host: SharedTopStripHost): Modifier
