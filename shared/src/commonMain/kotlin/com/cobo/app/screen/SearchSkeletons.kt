package com.cobo.app.screen

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cobo.app.App
import com.cobo.app.ui.components.CoboFeedCardSurface
import com.cobo.app.ui.components.rememberCoboShimmerColors
import com.cobo.app.ui.components.rememberCoboShimmerProgress
import com.cobo.app.ui.components.shimmerPlaceholder
import com.cobo.app.ui.pageContainerColor
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme

internal const val SearchSkeletonRevealDurationMs = 240

internal enum class SearchSkeletonKind {
    StatusFeed,
    PictureFeed,
    VideoFeed,
    Users,
    Topics,
}

internal fun resolveSearchSkeletonKind(tab: SearchTab): SearchSkeletonKind = when (tab) {
    SearchTab.Weibo, SearchTab.Following -> SearchSkeletonKind.StatusFeed
    SearchTab.Pictures -> SearchSkeletonKind.PictureFeed
    SearchTab.Videos -> SearchSkeletonKind.VideoFeed
    SearchTab.Users -> SearchSkeletonKind.Users
    SearchTab.Topics, SearchTab.SuperTopics, SearchTab.Places -> SearchSkeletonKind.Topics
}

internal data class HotSearchSkeletonSpec(
    val titleFraction: Float,
    val detailWidthDp: Int,
    val showBadge: Boolean,
)

internal val HotSearchSkeletonSpecs = listOf(
    HotSearchSkeletonSpec(0.72f, 52, true),
    HotSearchSkeletonSpec(0.84f, 48, true),
    HotSearchSkeletonSpec(0.60f, 46, true),
    HotSearchSkeletonSpec(0.78f, 44, false),
    HotSearchSkeletonSpec(0.64f, 42, true),
    HotSearchSkeletonSpec(0.88f, 50, false),
    HotSearchSkeletonSpec(0.54f, 40, false),
    HotSearchSkeletonSpec(0.76f, 46, true),
    HotSearchSkeletonSpec(0.66f, 44, false),
    HotSearchSkeletonSpec(0.80f, 42, false),
)

private enum class StatusSkeletonMedia {
    None,
    Quote,
    PhotoStrip,
    VideoCover,
}

private data class StatusSkeletonSpec(
    val nameWidthDp: Int,
    val lineFractions: List<Float>,
    val media: StatusSkeletonMedia,
    val showRegion: Boolean = true,
)

private val WeiboSearchSkeletonSpecs = listOf(
    StatusSkeletonSpec(96, listOf(0.95f, 0.76f), StatusSkeletonMedia.PhotoStrip, showRegion = true),
    StatusSkeletonSpec(118, listOf(0.92f, 0.86f, 0.52f), StatusSkeletonMedia.Quote, showRegion = true),
    StatusSkeletonSpec(82, listOf(0.88f, 0.62f), StatusSkeletonMedia.None, showRegion = false),
    StatusSkeletonSpec(106, listOf(0.94f, 0.70f), StatusSkeletonMedia.PhotoStrip, showRegion = true),
)

private val PictureSearchSkeletonSpecs = listOf(
    StatusSkeletonSpec(92, listOf(0.86f, 0.54f), StatusSkeletonMedia.PhotoStrip, showRegion = true),
    StatusSkeletonSpec(112, listOf(0.74f), StatusSkeletonMedia.PhotoStrip, showRegion = false),
    StatusSkeletonSpec(84, listOf(0.90f, 0.64f), StatusSkeletonMedia.PhotoStrip, showRegion = true),
)

private val VideoSearchSkeletonSpecs = listOf(
    StatusSkeletonSpec(102, listOf(0.88f, 0.56f), StatusSkeletonMedia.VideoCover, showRegion = true),
    StatusSkeletonSpec(86, listOf(0.78f), StatusSkeletonMedia.VideoCover, showRegion = false),
    StatusSkeletonSpec(114, listOf(0.92f, 0.48f), StatusSkeletonMedia.VideoCover, showRegion = true),
)

private data class UserSkeletonSpec(
    val nameWidthDp: Int,
    val bioFraction: Float,
    val followersWidthDp: Int,
)

private val UserSearchSkeletonSpecs = listOf(
    UserSkeletonSpec(92, 0.78f, 68),
    UserSkeletonSpec(116, 0.58f, 76),
    UserSkeletonSpec(78, 0.86f, 62),
    UserSkeletonSpec(104, 0.66f, 72),
    UserSkeletonSpec(88, 0.74f, 64),
    UserSkeletonSpec(122, 0.52f, 70),
    UserSkeletonSpec(96, 0.80f, 66),
    UserSkeletonSpec(84, 0.62f, 60),
)

private data class TopicSkeletonSpec(
    val titleFraction: Float,
    val metaFraction: Float,
)

private val TopicSearchSkeletonSpecs = listOf(
    TopicSkeletonSpec(0.54f, 0.72f),
    TopicSkeletonSpec(0.68f, 0.56f),
    TopicSkeletonSpec(0.46f, 0.80f),
    TopicSkeletonSpec(0.62f, 0.64f),
    TopicSkeletonSpec(0.50f, 0.74f),
    TopicSkeletonSpec(0.72f, 0.52f),
    TopicSkeletonSpec(0.44f, 0.68f),
    TopicSkeletonSpec(0.60f, 0.58f),
)

/**
 * 与评论区 / 正文详情一致的原位交叉溶解容器（240ms LinearOutSlowInEasing，零位移动画）：
 * 骨架层在交叉溶解期间保持同一挂载点，避免扫光相位重置；真实内容层同样不重建，避免列表滚动状态丢失。
 */
@Composable
internal fun SearchSkeletonCrossfadeContainer(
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
                animationSpec = tween(
                    durationMillis = SearchSkeletonRevealDurationMs,
                    easing = LinearOutSlowInEasing,
                ),
            )
        }
    }

    val crossfading by remember(revealAlpha) {
        derivedStateOf { revealAlpha.value < 0.999f }
    }
    val keepSkeleton = showSkeleton || crossfading

    Box(modifier) {
        if (!showSkeleton) {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = if (crossfading) revealAlpha.value.coerceIn(0f, 1f) else 1f
                    },
            ) {
                content()
            }
        }
        if (keepSkeleton) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .graphicsLayer {
                        alpha = if (showSkeleton) 1f else (1f - revealAlpha.value).coerceIn(0f, 1f)
                    },
            ) {
                skeleton()
            }
        }
    }
}

@Stable
class HotSearchRevealState internal constructor(
    internal val showSkeleton: Boolean,
    internal val crossfading: Boolean,
    internal val revealAlpha: () -> Float,
    internal val shimmerProgress: State<Float>?,
    internal val shimmerColors: Pair<Color, Color>?,
)

/**
 * 热搜榜与发现页热搜复用的原位交叉溶解状态，节奏与详情评论区骨架保持一致（240ms LinearOutSlowInEasing）。
 */
@Composable
internal fun rememberHotSearchRevealState(
    showSkeleton: Boolean,
    resetKey: Any?,
): HotSearchRevealState {
    val revealAlpha = remember(resetKey) { Animatable(if (showSkeleton) 0f else 1f) }
    val crossfading by remember(revealAlpha) {
        derivedStateOf { revealAlpha.value < 0.999f }
    }
    val keepShimmer = showSkeleton || crossfading
    val shimmerProgress = if (keepShimmer) rememberCoboShimmerProgress() else null
    val shimmerColors = if (keepShimmer) rememberCoboShimmerColors() else null

    LaunchedEffect(resetKey, showSkeleton) {
        if (showSkeleton) {
            if (revealAlpha.value != 0f) revealAlpha.snapTo(0f)
        } else if (revealAlpha.value < 1f) {
            revealAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = SearchSkeletonRevealDurationMs,
                    easing = LinearOutSlowInEasing,
                ),
            )
        }
    }

    return HotSearchRevealState(
        showSkeleton = showSkeleton,
        crossfading = !showSkeleton && crossfading,
        revealAlpha = { revealAlpha.value },
        shimmerProgress = shimmerProgress,
        shimmerColors = shimmerColors,
    )
}

internal fun LazyListScope.hotSearchSkeletonItems(
    revealState: HotSearchRevealState,
    showDetail: Boolean = App.settings.showHotDetail,
    showBadge: Boolean = App.settings.showHotBadge,
) {
    val shimmerProgress = revealState.shimmerProgress ?: return
    val shimmerColors = revealState.shimmerColors ?: return
    itemsIndexed(
        HotSearchSkeletonSpecs,
        key = { index, _ -> "hot_search_skeleton_$index" },
        contentType = { _, _ -> "hot_search_skeleton" },
    ) { index, spec ->
        HotSearchSkeletonRow(
            spec = spec,
            shimmerProgress = shimmerProgress,
            shimmerColors = shimmerColors,
            showDetail = showDetail,
            showBadge = showBadge,
            modifier = if (index == 0) Modifier.testTag("hot_search_skeleton") else Modifier,
        )
    }
}

@Composable
internal fun HotSearchRowRevealCrossfade(
    rowIndex: Int,
    revealState: HotSearchRevealState?,
    showDetail: Boolean,
    showBadge: Boolean,
    content: @Composable () -> Unit,
) {
    if (revealState == null || !revealState.crossfading) {
        content()
        return
    }
    val spec = HotSearchSkeletonSpecs.getOrNull(rowIndex)
    val shimmerProgress = revealState.shimmerProgress
    val shimmerColors = revealState.shimmerColors
    Box(Modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = revealState.revealAlpha().coerceIn(0f, 1f) },
        ) {
            content()
        }
        if (spec != null && shimmerProgress != null && shimmerColors != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clipToBounds()
                    .graphicsLayer { alpha = (1f - revealState.revealAlpha()).coerceIn(0f, 1f) },
                contentAlignment = Alignment.CenterStart,
            ) {
                HotSearchSkeletonRow(
                    spec = spec,
                    shimmerProgress = shimmerProgress,
                    shimmerColors = shimmerColors,
                    showDetail = showDetail,
                    showBadge = showBadge,
                )
            }
        }
    }
}

@Composable
internal fun HotSearchSkeletonFadeOutStack(
    specs: List<HotSearchSkeletonSpec>,
    revealState: HotSearchRevealState,
    rowSpacing: Dp,
    showDetail: Boolean = App.settings.showHotDetail,
    showBadge: Boolean = App.settings.showHotBadge,
) {
    val shimmerProgress = revealState.shimmerProgress ?: return
    val shimmerColors = revealState.shimmerColors ?: return
    if (specs.isEmpty()) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = (1f - revealState.revealAlpha()).coerceIn(0f, 1f) },
        verticalArrangement = Arrangement.spacedBy(rowSpacing),
    ) {
        specs.forEach { spec ->
            HotSearchSkeletonRow(
                spec = spec,
                shimmerProgress = shimmerProgress,
                shimmerColors = shimmerColors,
                showDetail = showDetail,
                showBadge = showBadge,
            )
        }
    }
}

@Composable
internal fun HotSearchSkeletonRow(
    spec: HotSearchSkeletonSpec,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = searchHorizontalPadding(),
    showDetail: Boolean = App.settings.showHotDetail,
    showBadge: Boolean = App.settings.showHotBadge,
) {
    val rankShape = remember { RoundedCornerShape(4.dp) }
    val badgeShape = remember { RoundedCornerShape(4.dp) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalPadding, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(32.dp)
                .padding(end = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .shimmerPlaceholder(rankShape, shimmerProgress, shimmerColors),
            )
        }
        Box(modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(spec.titleFraction)
                    .height(15.dp)
                    .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
            )
        }
        if (showDetail) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .width(spec.detailWidthDp.dp)
                    .height(11.dp)
                    .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
            )
        }
        if (showBadge) {
            Box(
                modifier = Modifier
                    .padding(start = 6.dp)
                    .defaultMinSize(minWidth = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (spec.showBadge) {
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(16.dp)
                            .shimmerPlaceholder(badgeShape, shimmerProgress, shimmerColors),
                    )
                }
            }
        }
    }
}

/**
 * 搜索结果页按分类适配的扫光骨架图：
 * - 微博 / 关注：与 [StatusCard]（含卡片/无框两种样式）一致的微博卡片骨架
 * - 图片：带三列缩略图占位的卡片骨架
 * - 视频：带 16:9 封面占位的卡片骨架
 * - 用户：与 [UserRow] 一致的头像 + 昵称 + 简介 + 粉丝数骨架
 * - 话题 / 超话 / 地点：与 [TopicRow] 一致的圆角封面 + 标题 + 摘要骨架
 */
@Composable
internal fun SearchResultsSkeleton(
    tab: SearchTab,
    horizontalPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    topPadding: Dp = 0.dp,
    keepFrame: Boolean = App.settings.feedCardFrame,
    noImageMode: Boolean = App.settings.noImageMode,
) {
    val shimmerProgress = rememberCoboShimmerProgress()
    val shimmerColors = rememberCoboShimmerColors()
    val kind = resolveSearchSkeletonKind(tab)

    Box(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("search_results_skeleton"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                .padding(top = topPadding, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            when (kind) {
                SearchSkeletonKind.StatusFeed -> SearchStatusSkeletonItems(
                    specs = WeiboSearchSkeletonSpecs,
                    keepFrame = keepFrame,
                    noImageMode = noImageMode,
                    horizontalPadding = 12.dp,
                    shimmerProgress = shimmerProgress,
                    shimmerColors = shimmerColors,
                )

                SearchSkeletonKind.PictureFeed -> SearchStatusSkeletonItems(
                    specs = PictureSearchSkeletonSpecs,
                    keepFrame = keepFrame,
                    noImageMode = noImageMode,
                    horizontalPadding = 12.dp,
                    shimmerProgress = shimmerProgress,
                    shimmerColors = shimmerColors,
                )

                SearchSkeletonKind.VideoFeed -> SearchStatusSkeletonItems(
                    specs = VideoSearchSkeletonSpecs,
                    keepFrame = keepFrame,
                    noImageMode = noImageMode,
                    horizontalPadding = 12.dp,
                    shimmerProgress = shimmerProgress,
                    shimmerColors = shimmerColors,
                )

                SearchSkeletonKind.Users -> {
                    UserSearchSkeletonSpecs.forEach { spec ->
                        Box(Modifier.padding(horizontal = horizontalPadding)) {
                            SearchUserSkeletonRow(
                                spec = spec,
                                shimmerProgress = shimmerProgress,
                                shimmerColors = shimmerColors,
                            )
                        }
                    }
                }

                SearchSkeletonKind.Topics -> {
                    TopicSearchSkeletonSpecs.forEach { spec ->
                        Box(Modifier.padding(horizontal = horizontalPadding)) {
                            SearchTopicSkeletonRow(
                                spec = spec,
                                shimmerProgress = shimmerProgress,
                                shimmerColors = shimmerColors,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchStatusSkeletonItems(
    specs: List<StatusSkeletonSpec>,
    keepFrame: Boolean,
    noImageMode: Boolean,
    horizontalPadding: Dp,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
) {
    val lastIdx = specs.lastIndex
    specs.forEachIndexed { index, spec ->
        Box(Modifier.padding(horizontal = horizontalPadding)) {
            SearchStatusSkeletonCard(
                spec = spec,
                keepFrame = keepFrame,
                noImageMode = noImageMode,
                showBottomDivider = !keepFrame && index < lastIdx,
                shimmerProgress = shimmerProgress,
                shimmerColors = shimmerColors,
            )
        }
    }
}

@Composable
private fun SearchStatusSkeletonCard(
    spec: StatusSkeletonSpec,
    keepFrame: Boolean,
    noImageMode: Boolean,
    showBottomDivider: Boolean,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
) {
    val scheme = COUITheme.colorScheme
    val squircleEnabled = isSquircleEnabled()
    val mediaShape = remember(squircleEnabled) { SquircleShape(8.dp, squircleEnabled = squircleEnabled) }
    val videoShape = remember(squircleEnabled) { SquircleShape(10.dp, squircleEnabled = squircleEnabled) }
    val quoteBg = if (keepFrame) pageContainerColor() else scheme.surfaceContainer

    val cardBody: @Composable ColumnScope.() -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(42.dp)
                    .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
            )
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                    Modifier
                        .width(spec.nameWidthDp.dp)
                        .height(14.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
                Box(
                    Modifier
                        .width(86.dp)
                        .height(10.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            spec.lineFractions.forEach { fraction ->
                Box(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(13.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
            }
        }
        when (spec.media) {
            StatusSkeletonMedia.None -> Unit
            StatusSkeletonMedia.Quote -> {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(quoteBg, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .width(74.dp)
                            .height(11.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.86f)
                            .height(12.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.54f)
                            .height(12.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }

            StatusSkeletonMedia.PhotoStrip -> if (!noImageMode) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    repeat(3) {
                        Box(
                            Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .shimmerPlaceholder(mediaShape, shimmerProgress, shimmerColors),
                        )
                    }
                }
            }

            StatusSkeletonMedia.VideoCover -> if (!noImageMode) {
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .shimmerPlaceholder(videoShape, shimmerProgress, shimmerColors),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (spec.showRegion) {
                Box(
                    Modifier
                        .width(46.dp)
                        .height(10.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
            }
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(3) {
                    Box(
                        Modifier
                            .width(36.dp)
                            .height(12.dp)
                            .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                    )
                }
            }
        }
    }

    if (keepFrame) {
        CoboFeedCardSurface(
            modifier = Modifier.fillMaxWidth(),
            insideMargin = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            content = cardBody,
        )
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 12.dp),
                content = cardBody,
            )
            if (showBottomDivider) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 4.dp),
                    thickness = 0.5.dp,
                    color = scheme.dividerLine,
                )
            }
        }
    }
}

@Composable
private fun SearchUserSkeletonRow(
    spec: UserSkeletonSpec,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(46.dp)
                .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Box(
                Modifier
                    .width(spec.nameWidthDp.dp)
                    .height(15.dp)
                    .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
            )
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth(spec.bioFraction)
                    .height(12.dp)
                    .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
            )
            Spacer(Modifier.height(5.dp))
            Box(
                Modifier
                    .width(spec.followersWidthDp.dp)
                    .height(11.dp)
                    .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
            )
        }
    }
}

@Composable
private fun SearchTopicSkeletonRow(
    spec: TopicSkeletonSpec,
    shimmerProgress: State<Float>,
    shimmerColors: Pair<Color, Color>,
) {
    val squircleEnabled = isSquircleEnabled()
    val coverShape = remember(squircleEnabled) { SquircleShape(10.dp, squircleEnabled = squircleEnabled) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .shimmerPlaceholder(coverShape, shimmerProgress, shimmerColors),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Box(
                Modifier
                    .fillMaxWidth(spec.titleFraction)
                    .height(15.dp)
                    .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
            )
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .fillMaxWidth(spec.metaFraction)
                    .height(11.dp)
                    .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
            )
        }
    }
}
