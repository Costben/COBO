package com.cobo.app.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cobo.app.ui.components.CoboFeedCardSurface
import com.cobo.app.ui.components.rememberCoboShimmerColors
import com.cobo.app.ui.components.rememberCoboShimmerProgress
import com.cobo.app.ui.components.shimmerPlaceholder
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor

private const val NotificationSkeletonRevealDurationMs = 220

/**
 * C6: 骨架图与真实通知列表之间的原位淡入淡出容器；已有缓存直接展示内容时直接跳过骨架阶段。
 */
@Composable
internal fun NotificationSkeletonContainer(
    showSkeleton: Boolean,
    resetKey: Any?,
    modifier: Modifier = Modifier,
    skeleton: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val revealAlpha = remember(resetKey) { Animatable(if (showSkeleton) 0f else 1f) }
    LaunchedEffect(resetKey, showSkeleton) {
        if (showSkeleton) {
            if (revealAlpha.value != 0f) revealAlpha.snapTo(0f)
        } else if (revealAlpha.value < 1f) {
            revealAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = NotificationSkeletonRevealDurationMs, easing = LinearOutSlowInEasing),
            )
        }
    }

    val crossfading = !showSkeleton && revealAlpha.value < 0.999f
    Box(modifier) {
        when {
            showSkeleton -> skeleton()
            crossfading -> {
                val alphaValue = revealAlpha.value.coerceIn(0f, 1f)
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = alphaValue }) {
                    content()
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .graphicsLayer { alpha = 1f - alphaValue },
                ) {
                    skeleton()
                }
            }
            else -> content()
        }
    }
}

@Composable
internal fun AtWeiboSkeletonList(
    topPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val shimmerProgress = rememberCoboShimmerProgress()
    val shimmerColors = rememberCoboShimmerColors()
    Column(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .padding(
                start = 12.dp,
                top = topPadding,
                end = 12.dp,
                bottom = bottomPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(5) { index ->
            AtWeiboSkeletonCard(
                index = index,
                shimmerProgress = shimmerProgress,
                shimmerColors = shimmerColors,
            )
        }
    }
}

@Composable
internal fun NotificationRowSkeletonList(
    topPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val shimmerProgress = rememberCoboShimmerProgress()
    val shimmerColors = rememberCoboShimmerColors()
    Column(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .padding(
                start = 12.dp,
                top = topPadding,
                end = 12.dp,
                bottom = bottomPadding,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(7) { index ->
            NotificationRowSkeletonCard(
                index = index,
                shimmerProgress = shimmerProgress,
                shimmerColors = shimmerColors,
            )
        }
    }
}

@Composable
internal fun DirectMessageSkeletonList(
    topPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
) {
    val shimmerProgress = rememberCoboShimmerProgress()
    val shimmerColors = rememberCoboShimmerColors()
    Column(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .padding(top = topPadding, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        repeat(10) { index ->
            DirectMessageSkeletonRow(
                index = index,
                shimmerProgress = shimmerProgress,
                shimmerColors = shimmerColors,
            )
        }
    }
}

@Composable
private fun AtWeiboSkeletonCard(
    index: Int,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
) {
    val nameWidth = when (index % 3) {
        0 -> 96.dp
        1 -> 118.dp
        else -> 82.dp
    }
    CoboFeedCardSurface(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(38.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
                Spacer(Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        Modifier
                            .width(nameWidth)
                            .height(14.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                    Box(
                        Modifier
                            .width(72.dp)
                            .height(10.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    Modifier
                        .fillMaxWidth(0.94f)
                        .height(13.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
                Box(
                    Modifier
                        .fillMaxWidth(if (index % 2 == 0) 0.78f else 0.58f)
                        .height(13.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
            }
            if (index % 2 == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pageContainerColor(), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.84f)
                            .height(11.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.48f)
                            .height(11.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                repeat(3) {
                    Box(
                        Modifier
                            .width(42.dp)
                            .height(11.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
        }
    }
}

@Composable
private fun NotificationRowSkeletonCard(
    index: Int,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
) {
    val nameWidth = when (index % 3) {
        0 -> 94.dp
        1 -> 76.dp
        else -> 114.dp
    }
    val textWidth = when (index % 3) {
        0 -> 0.88f
        1 -> 0.64f
        else -> 0.78f
    }
    CoboFeedCardSurface(
        modifier = Modifier.fillMaxWidth(),
        insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .size(38.dp)
                    .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .width(nameWidth)
                            .height(14.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier
                            .width(36.dp)
                            .height(10.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .width(78.dp)
                        .height(11.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .fillMaxWidth(textWidth)
                        .height(13.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pageContainerColor(), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .width(64.dp)
                            .height(11.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(if (index % 2 == 0) 0.86f else 0.56f)
                            .height(12.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
        }
    }
}

@Composable
private fun DirectMessageSkeletonRow(
    index: Int,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
) {
    val nameWidth = when (index % 3) {
        0 -> 96.dp
        1 -> 122.dp
        else -> 80.dp
    }
    val previewFraction = when (index % 3) {
        0 -> 0.82f
        1 -> 0.56f
        else -> 0.70f
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(pageSurfaceColor())
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(46.dp)
                .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .width(nameWidth)
                        .height(15.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .width(34.dp)
                        .height(10.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
            }
            Box(
                Modifier
                    .fillMaxWidth(previewFraction)
                    .height(13.dp)
                    .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
            )
        }
    }
}
