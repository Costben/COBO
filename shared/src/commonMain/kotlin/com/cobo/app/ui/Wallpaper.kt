package com.cobo.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.cobo.app.App
import com.cobo.app.data.FeedWallpaperStore
import io.github.suqi8.coui.kmp.basic.CardColors
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.theme.COUITheme

/** 当首页启用自定义壁纸时，调整卡片底色不透明度以柔和透出壁纸；非壁纸页默认 1f。 */
val LocalFeedCardAlpha = staticCompositionLocalOf { 1f }

/** 标识当前首页时间线是否已挂载自定义壁纸背景。 */
val LocalFeedWallpaperActive = staticCompositionLocalOf { false }

/** 当前路由可用的壁纸位图（仅当壁纸开启且对当前路由生效时非空）。 */
val LocalActiveFeedWallpaper = staticCompositionLocalOf<ImageBitmap?> { null }

/** 根据全局自定义壁纸设置返回适配卡片不透明度的 COUI [CardColors]，未启用时保持默认底色。 */
@Composable
fun wallpaperCardColors(
    baseColor: Color = COUITheme.colorScheme.surfaceContainer,
    contentColor: Color = COUITheme.colorScheme.onSurfaceContainer,
    pressedColor: Color = COUITheme.colorScheme.surfaceContainerHigh,
): CardColors {
    val cardAlpha = LocalFeedCardAlpha.current.coerceIn(0.1f, 1f)
    return if (cardAlpha < 0.999f) {
        val pressedAlpha = (cardAlpha + 0.08f).coerceAtMost(1f)
        CardDefaults.defaultColors(
            color = baseColor.copy(alpha = baseColor.alpha * cardAlpha),
            contentColor = contentColor,
            pressedColor = pressedColor.copy(alpha = pressedColor.alpha * pressedAlpha),
        )
    } else {
        CardDefaults.defaultColors(
            color = baseColor,
            contentColor = contentColor,
            pressedColor = pressedColor,
        )
    }
}

@Composable
fun BoxScope.WallpaperBackdropLayer() {
    val bmp = LocalActiveFeedWallpaper.current ?: return
    FeedWallpaperBackdrop(
        bitmap = bmp,
        scrimAlpha = App.settings.feedWallpaperScrimAlpha,
        blurDp = App.settings.feedWallpaperBlurDp,
        modifier = Modifier.matchParentSize(),
    )
}

@Composable
fun rememberFeedWallpaperBitmap(
    requireEnabled: Boolean = true,
): ImageBitmap? {
    if (!App.isSettingsReady()) return null
    val enabled = App.settings.feedWallpaperEnabled
    val version = App.settings.feedWallpaperVersion
    if (requireEnabled && !enabled) return null
    val blurDp = App.settings.feedWallpaperBlurDp
    val bitmap by produceState<ImageBitmap?>(
        initialValue = FeedWallpaperStore.peekCached(version),
        key1 = version,
        key2 = requireEnabled && !enabled,
    ) {
        val loaded = FeedWallpaperStore.load(version)
        if (loaded != null && blurDp > 0.5f) {
            FeedWallpaperStore.getOrCreateBlurred(loaded, blurDp)
        }
        value = loaded
    }
    return bitmap
}

@Composable
fun rememberActiveFeedWallpaper(): ImageBitmap? =
    rememberFeedWallpaperBitmap(requireEnabled = true)
        ?.takeIf { App.isSettingsReady() && App.settings.feedWallpaperEnabled }

/**
 * 在整页底层铺满用户上传的壁纸，可选高斯模糊与主题色柔光遮罩。
 */
@Composable
fun FeedWallpaperBackdrop(
    bitmap: ImageBitmap,
    scrimAlpha: Float,
    blurDp: Float,
    modifier: Modifier = Modifier,
) {
    val clampedScrim = FeedWallpaperStore.clampScrimAlpha(scrimAlpha)
    val clampedBlur = FeedWallpaperStore.clampBlurDp(blurDp)
    val blurKey = FeedWallpaperStore.blurCacheKey(clampedBlur)
    val cachedBlur = if (clampedBlur > 0.5f) {
        FeedWallpaperStore.peekBlurred(bitmap, clampedBlur)
    } else {
        bitmap
    }
    var lastRendered by remember(bitmap) { mutableStateOf(cachedBlur ?: bitmap) }
    if (cachedBlur != null && lastRendered !== cachedBlur) {
        lastRendered = cachedBlur
    }
    LaunchedEffect(bitmap, blurKey) {
        if (clampedBlur > 0.5f && cachedBlur == null) {
            lastRendered = FeedWallpaperStore.getOrCreateBlurred(bitmap, clampedBlur)
        }
    }
    val displayBitmap = if (clampedBlur <= 0.5f) bitmap else (cachedBlur ?: lastRendered)
    val scrimColor = pageContainerColor()
    Box(modifier.background(scrimColor)) {
        Image(
            bitmap = displayBitmap,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (clampedScrim > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor.copy(alpha = clampedScrim)),
            )
        }
    }
}
