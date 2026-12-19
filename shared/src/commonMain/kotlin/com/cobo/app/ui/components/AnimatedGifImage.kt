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

internal fun isWeiboGifUrl(url: String): Boolean {
    val clean = url.substringBefore('?').substringBefore('#')
    if (clean.endsWith(".gif", ignoreCase = true)) return true
    val file = clean.substringAfterLast('/')
    val pid = file.substringBefore('.')
    return pid.length == 32 && pid[21] == 'g'
}

internal fun weiboGifLargeUrl(url: String): String {
    val clean = url.substringBefore('?').substringBefore('#')
    val host = clean.substringAfter("://", "").substringBefore('/')
        .takeIf { it.endsWith("sinaimg.cn") } ?: return url
    val pid = clean.substringAfterLast('/').substringBefore('.')
    if (pid.length == 32 && pid[21] == 'g') return "https://$host/large/$pid.gif"
    return url
}

internal fun weiboGifDisplayUrl(pic: Pic): String {
    val pid = pic.resolvedPicId()
    val source = pic.large.ifBlank { pic.thumb }
    val host = source.substringAfter("://", "").substringBefore('/')
        .takeIf { it.endsWith("sinaimg.cn") }
    // 微博 CDN 的 /bmiddle/ 与 /mw690/ 都会把大尺寸动图压成单帧 GIF87a，只有 /large/ 稳定返回完整 GIF89a 动图。
    if (pid.isNotBlank() && host != null) return "https://$host/large/$pid.gif"
    return source
}

internal fun weiboGifStaticUrl(pic: Pic): String {
    val pid = pic.resolvedPicId()
    val source = pic.thumb.ifBlank { pic.large }
    val host = source.substringAfter("://", "").substringBefore('/')
        .takeIf { it.endsWith("sinaimg.cn") }
    if (pid.isNotBlank() && host != null) return "https://$host/orj360/$pid.jpg"
    return source
}

@Composable
internal expect fun AnimatedGifImage(
    url: String,
    contentScale: ContentScale,
    alignment: Alignment,
    modifier: Modifier = Modifier,
    maxEdgePx: Int = 480,
    onIntrinsicSize: (Float, Float) -> Unit = { _, _ -> },
)
