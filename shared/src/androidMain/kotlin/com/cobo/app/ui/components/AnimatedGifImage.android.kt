package com.cobo.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Precision

@Composable
internal actual fun AnimatedGifImage(
    url: String,
    contentScale: ContentScale,
    alignment: Alignment,
    modifier: Modifier,
    onIntrinsicSize: (Float, Float) -> Unit,
) {
    val context = LocalPlatformContext.current
    val request = remember(url, context) {
        ImageRequest.Builder(context)
            .data(url)
            .size(480, 480)
            .precision(Precision.INEXACT)
            .build()
    }
    AsyncImage(
        model = request,
        contentDescription = null,
        contentScale = contentScale,
        alignment = alignment,
        onSuccess = { state ->
            val s = state.painter.intrinsicSize
            if (s.width > 0f && s.height > 0f) onIntrinsicSize(s.width, s.height)
        },
        modifier = modifier,
    )
}
