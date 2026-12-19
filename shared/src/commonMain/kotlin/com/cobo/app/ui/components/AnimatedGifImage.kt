package com.cobo.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import com.cobo.app.data.Pic

internal fun isWeiboGifPic(pic: Pic): Boolean {
    if (pic.isVideo || pic.isLive) return false
    val pid = pic.resolvedPicId()
    if (pid.length == 32 && pid[21] == 'g') return true
    return listOf(pic.large, pic.thumb).any {
        it.substringBefore('?').substringBefore('#').endsWith(".gif", ignoreCase = true)
    }
}

internal fun weiboGifDisplayUrl(pic: Pic): String {
    val pid = pic.resolvedPicId()
    val source = pic.large.ifBlank { pic.thumb }
    val host = source.substringAfter("://", "").substringBefore('/')
        .takeIf { it.endsWith("sinaimg.cn") }
    if (pid.isNotBlank() && host != null) return "https://$host/bmiddle/$pid.gif"
    return source
}

@Composable
internal expect fun AnimatedGifImage(
    url: String,
    contentScale: ContentScale,
    alignment: Alignment,
    modifier: Modifier = Modifier,
    onIntrinsicSize: (Float, Float) -> Unit = { _, _ -> },
)
