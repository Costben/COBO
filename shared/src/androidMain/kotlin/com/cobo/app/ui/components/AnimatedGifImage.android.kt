package com.cobo.app.ui.components

import android.content.Context
import android.graphics.drawable.Animatable
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.widget.ImageView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.viewinterop.AndroidView
import coil3.asDrawable
import coil3.gif.repeatCount
import coil3.imageLoader
import coil3.request.Disposable
import coil3.request.ImageRequest
import coil3.size.Precision
import coil3.size.Size

private class CoboGifImageView(context: Context) : ImageView(context) {
    var requestKey: String? = null
    var disposable: Disposable? = null
}

@Composable
internal actual fun AnimatedGifImage(
    url: String,
    contentScale: ContentScale,
    alignment: Alignment,
    modifier: Modifier,
    maxEdgePx: Int,
    onIntrinsicSize: (Float, Float) -> Unit,
) {
    val currentOnIntrinsicSize by rememberUpdatedState(onIntrinsicSize)
    val scaleType = when (contentScale) {
        ContentScale.Crop -> ImageView.ScaleType.CENTER_CROP
        ContentScale.Fit -> ImageView.ScaleType.FIT_CENTER
        ContentScale.FillBounds -> ImageView.ScaleType.FIT_XY
        else -> ImageView.ScaleType.FIT_CENTER
    }
    AndroidView(
        factory = { ctx ->
            CoboGifImageView(ctx).apply {
                this.scaleType = scaleType
                adjustViewBounds = false
            }
        },
        update = { view ->
            view.scaleType = scaleType
            val key = "$url#$maxEdgePx"
            if (view.requestKey == key) return@AndroidView
            view.disposable?.dispose()
            view.requestKey = key
            val request = ImageRequest.Builder(view.context)
                .data(url)
                .repeatCount(-1)
                .apply {
                    if (maxEdgePx <= 0) {
                        size(Size.ORIGINAL)
                    } else {
                        size(maxEdgePx, maxEdgePx)
                        precision(Precision.INEXACT)
                    }
                }
                .target(
                    onSuccess = { image ->
                        val drawable: Drawable = image.asDrawable(view.resources)
                        view.setImageDrawable(drawable)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable is AnimatedImageDrawable) {
                            drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            drawable.start()
                        } else if (drawable is Animatable) {
                            drawable.start()
                        }
                        val w = drawable.intrinsicWidth.toFloat()
                        val h = drawable.intrinsicHeight.toFloat()
                        if (w > 0f && h > 0f) currentOnIntrinsicSize(w, h)
                    },
                )
                .build()
            view.disposable = view.context.imageLoader.enqueue(request)
        },
        onRelease = { view ->
            view.disposable?.dispose()
            view.disposable = null
            view.requestKey = null
            (view.drawable as? Animatable)?.stop()
            view.setImageDrawable(null)
        },
        modifier = modifier,
    )
}
