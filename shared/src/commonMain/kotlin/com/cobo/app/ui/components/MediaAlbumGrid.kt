@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.cobo.app.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Precision
import com.cobo.app.data.MediaWallItem
import com.cobo.app.data.MediaWallMonthGroup
import com.cobo.app.data.MediaWallPostCluster
import com.cobo.app.data.MediaWallYearMonth
import com.cobo.app.data.Pic
import com.cobo.app.data.PreparedMediaWallData
import com.cobo.app.data.ProfileMediaAccessWindow
import com.cobo.app.data.Status
import com.cobo.app.data.VideoInfo
import com.cobo.app.data.prepareMediaWallData
import com.cobo.app.data.resolveMediaPickerAvailability
import com.cobo.app.data.formatAlbumDuration
import com.cobo.app.data.mediaWallPhotoGallery
import com.cobo.app.screen.todayDateValue
import com.cobo.app.ui.LocalFeedCardAlpha
import com.cobo.app.ui.imageOrigin
import com.cobo.app.ui.isDarkTheme
import io.github.suqi8.coui.kmp.basic.CapsuleOutlineShape
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.DatePickerDefaults
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.NumberPicker
import io.github.suqi8.coui.kmp.basic.PickerSelectionDividers
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.line.ChevronDown
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.squircle.SquircleDefaults
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.squircle.squircleBackground
import io.github.suqi8.coui.kmp.theme.COUITheme

private val InnerTileCornerRadius = 8.dp

/**
 * 3 列方形缩略图相册墙：点击图片进连续看图，点击视频直接播放，长按任意格跳转到原微博详情。
 *
 * [topOuterCornerRadius] 控制首行左上角与右上角的外侧圆角（默认与内侧拼接圆角一致；
 * 个人主页等紧贴卡片布局的场景可传入 [CardDefaults.GroupCornerRadius] 与微博卡片顶角保持统一）。
 */
fun LazyListScope.mediaAlbumGridItems(
    items: List<MediaWallItem>,
    horizontalPadding: Dp = 12.dp,
    topOuterCornerRadius: Dp = InnerTileCornerRadius,
    topOuterWeight: Float = CardDefaults.GroupWeight,
    groupByTime: Boolean = false,
    onMonthHeaderClick: ((MediaWallMonthGroup) -> Unit)? = null,
    rowModifier: Modifier = Modifier,
    onPhotoClick: (pics: List<Pic>, index: Int) -> Unit,
    onVideoClick: (VideoInfo) -> Unit,
    onOpenPost: (Status) -> Unit,
    prepared: PreparedMediaWallData? = null,
    rowKeyPrefix: String = "",
) {
    // C14: 无论是否按月份分组，都在全量平铺条目上预先建立看图索引，保证看图页左右连续翻页不跨月截断。
    val data = prepared ?: prepareMediaWallData(items, groupByTime = groupByTime, waterfallAggregate = false)
    val galleryPics = data.galleryPics
    val photoIndexByKey = data.photoIndexByKey

    fun handleItemClick(item: MediaWallItem) {
        when (item) {
            is MediaWallItem.Photo -> {
                val idx = photoIndexByKey[item.key] ?: 0
                onPhotoClick(galleryPics, idx)
            }
            is MediaWallItem.Video -> onVideoClick(item.video)
        }
    }

    fun emitGridRows(
        groupKey: String,
        rows: List<List<MediaWallItem>>,
    ) {
        itemsIndexed(
            items = rows,
            key = { _, row ->
                if (rowKeyPrefix.isEmpty()) "album_row_${groupKey}_${row.first().key}"
                else "album_row_${rowKeyPrefix}_${groupKey}_${row.first().key}"
            },
            contentType = { _, _ -> "album_row" },
        ) { rowIndex, row ->
            Row(
                modifier = rowModifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                for (col in 0 until 3) {
                    val item = row.getOrNull(col)
                    if (item != null) {
                        val isTopStartOuter = rowIndex == 0 && col == 0
                        val isTopEndOuter = rowIndex == 0 && col == 2
                        MediaAlbumTile(
                            item = item,
                            topStartRadius = if (isTopStartOuter) topOuterCornerRadius else InnerTileCornerRadius,
                            topEndRadius = if (isTopEndOuter) topOuterCornerRadius else InnerTileCornerRadius,
                            cornerWeight = if ((isTopStartOuter || isTopEndOuter) && topOuterCornerRadius != InnerTileCornerRadius) {
                                topOuterWeight
                            } else {
                                SquircleDefaults.Weight
                            },
                            modifier = Modifier.weight(1f),
                            onClick = { handleItemClick(item) },
                            onLongClick = { onOpenPost(item.status) },
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (!groupByTime) {
        emitGridRows(groupKey = "flat", rows = data.flatRows)
        return
    }

    data.sections.forEachIndexed { groupIndex, section ->
        val group = section.group
        if (group.title.isNotBlank()) {
            item(
                key = "album_header_${group.key}",
                contentType = "album_month_header",
            ) {
                MediaMonthHeaderRow(
                    group = group,
                    count = section.displayCount,
                    horizontalPadding = horizontalPadding,
                    topPadding = if (groupIndex == 0) 6.dp else 14.dp,
                    onMonthHeaderClick = onMonthHeaderClick,
                )
            }
        }
        emitGridRows(groupKey = group.key, rows = section.rows)
    }
}

/**
 * C23: 真瀑布流（LazyVerticalStaggeredGrid）版本的相册/视频列表内容。
 * 按微博维度聚合并逐项懒加载回收，避免长列表一次性组合大量卡片导致掉帧，同时消除分块水平断层。
 */
fun LazyStaggeredGridScope.mediaAlbumStaggeredItems(
    items: List<MediaWallItem>,
    groupByTime: Boolean = false,
    onMonthHeaderClick: ((MediaWallMonthGroup) -> Unit)? = null,
    onPhotoClick: (pics: List<Pic>, index: Int) -> Unit,
    onVideoClick: (VideoInfo) -> Unit,
    onClusterClick: ((MediaWallPostCluster) -> Unit)? = null,
    onOpenPost: (Status) -> Unit,
    prepared: PreparedMediaWallData? = null,
) {
    val data = prepared ?: prepareMediaWallData(items, groupByTime = groupByTime, waterfallAggregate = true)
    val galleryPics = data.galleryPics
    val photoIndexByKey = data.photoIndexByKey

    fun handleClusterClick(cluster: MediaWallPostCluster) {
        val hasMultipleVideosOrMixed = cluster.items.size >= 2 && cluster.items.any { it.isVideo }
        if (hasMultipleVideosOrMixed && onClusterClick != null) {
            onClusterClick(cluster)
        } else {
            when (val primary = cluster.primary) {
                is MediaWallItem.Photo -> {
                    val idx = photoIndexByKey[primary.key] ?: 0
                    onPhotoClick(galleryPics, idx)
                }
                is MediaWallItem.Video -> onVideoClick(primary.video)
            }
        }
    }

    fun emitClusters(
        groupKey: String,
        clusters: List<MediaWallPostCluster>,
    ) {
        staggeredItemsIndexed(
            items = clusters,
            key = { _, cluster -> "album_wf_${groupKey}_${cluster.key}" },
            contentType = { _, _ -> "album_wf_card" },
            span = { _, _ -> StaggeredGridItemSpan.SingleLane },
        ) { _, cluster ->
            MediaWaterfallClusterCard(
                cluster = cluster,
                onClick = { handleClusterClick(cluster) },
                onLongClick = { onOpenPost(cluster.status) },
            )
        }
    }

    if (!groupByTime) {
        emitClusters(groupKey = "flat", clusters = data.flatClusters)
        return
    }

    data.sections.forEachIndexed { groupIndex, section ->
        val group = section.group
        if (group.title.isNotBlank()) {
            item(
                key = "album_header_${group.key}",
                contentType = "album_month_header",
                span = StaggeredGridItemSpan.FullLine,
            ) {
                MediaMonthHeaderRow(
                    group = group,
                    count = section.displayCount,
                    horizontalPadding = 0.dp,
                    topPadding = if (groupIndex == 0) 6.dp else 14.dp,
                    onMonthHeaderClick = onMonthHeaderClick,
                )
            }
        }
        emitClusters(groupKey = group.key, clusters = section.clusters)
    }
}

@Composable
private fun MediaMonthHeaderRow(
    group: MediaWallMonthGroup,
    count: Int,
    horizontalPadding: Dp,
    topPadding: Dp,
    onMonthHeaderClick: ((MediaWallMonthGroup) -> Unit)?,
) {
    val scheme = COUITheme.colorScheme
    val canPickMonth = onMonthHeaderClick != null && group.yearMonth != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = horizontalPadding,
                end = horizontalPadding,
                top = topPadding,
                bottom = 4.dp,
            )
            .clip(RoundedCornerShape(8.dp))
            .then(
                if (canPickMonth) {
                    Modifier.clickable(role = Role.Button) {
                        onMonthHeaderClick(group)
                    }
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = group.title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onBackground,
            )
            if (canPickMonth) {
                Icon(
                    imageVector = COUIIcons.Line.ChevronDown,
                    contentDescription = "选择年份月份",
                    tint = scheme.onSurfaceSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        Text(
            text = "$count 项",
            fontSize = 12.sp,
            color = scheme.onSurfaceSecondary,
        )
    }
}

/**
 * C23: 瀑布流聚合卡片。采用「顶部阶梯堆叠」展示多图或多视频的叠层质感，
 * 主缩略图固定展示首张图片或首个视频封面，下方保留最多 2 行微博配文摘要。
 */
@Composable
private fun MediaWaterfallClusterCard(
    cluster: MediaWallPostCluster,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    val dark = isDarkTheme()
    val cardAlpha = LocalFeedCardAlpha.current.coerceIn(0.1f, 1f)
    val haptic = LocalHapticFeedback.current
    val platformContext = LocalPlatformContext.current
    val squircleEnabled = isSquircleEnabled()
    val count = cluster.items.size
    val hasCaption = cluster.caption.isNotBlank()
    val thumbShape = remember(hasCaption) {
        if (hasCaption) {
            RoundedCornerShape(topStart = 15.dp, topEnd = 15.dp)
        } else {
            RoundedCornerShape(15.dp)
        }
    }
    val deckShape2 = RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp)
    val deckShape3 = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
    val topCardOffset = when {
        count >= 3 -> 10.dp
        count == 2 -> 6.dp
        else -> 0.dp
    }
    val cardBg = remember(dark, cardAlpha) {
        val base = if (dark) Color(0xFF1F1F22) else Color.White
        if (cardAlpha < 0.999f) base.copy(alpha = cardAlpha) else base
    }
    val deck2Bg = if (dark) Color(0xFF2B2B2F) else Color(0xFFEBECEF)
    val deck3Bg = if (dark) Color(0xFF222226) else Color(0xFFDFE2E6)
    val thumbBg = if (dark) Color(0xFF262629) else Color(0xFFF0F1F4)
    val captionColor = if (dark) Color(0xEBFFFFFF) else Color(0xE6000000)

    val item = cluster.primary
    val secondUrl = cluster.items.getOrNull(1)?.thumbUrl.orEmpty()
    val thirdUrl = cluster.items.getOrNull(2)?.thumbUrl.orEmpty()
    val originUrl = when (item) {
        is MediaWallItem.Photo -> item.pic.large.ifBlank { item.pic.thumb }
        is MediaWallItem.Video -> item.video.cover
    }
    val thumbRequest = remember(item.thumbUrl, platformContext) { buildWaterfallThumbRequest(item.thumbUrl, 360, 480, platformContext) }
    val deck2Request = remember(secondUrl, platformContext) { buildWaterfallThumbRequest(secondUrl, 144, 48, platformContext) }
    val deck3Request = remember(thirdUrl, platformContext) { buildWaterfallThumbRequest(thirdUrl, 128, 44, platformContext) }

    Box(modifier = modifier.fillMaxWidth()) {
        if (count >= 3) {
            WaterfallDeckPeekLayer(
                request = deck3Request,
                fallbackColor = deck3Bg,
                dimAlpha = if (dark) 0.34f else 0.16f,
                shape = deckShape3,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.80f)
                    .height(20.dp),
            )
        }
        if (count >= 2) {
            WaterfallDeckPeekLayer(
                request = deck2Request,
                fallbackColor = deck2Bg,
                dimAlpha = if (dark) 0.18f else 0.08f,
                shape = deckShape2,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (count >= 3) 4.dp else 0.dp)
                    .fillMaxWidth(0.90f)
                    .height(20.dp),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = topCardOffset)
                .squircleBackground(
                    color = cardBg,
                    cornerRadius = 15.dp,
                    weight = SquircleDefaults.Weight,
                )
                .combinedClickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongClick()
                    },
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(cluster.aspectRatio)
                    .clip(thumbShape)
                    .background(thumbBg)
                    .let { base ->
                        if (item is MediaWallItem.Photo && originUrl.isNotBlank()) {
                            base.imageOrigin(originUrl, 15.dp, aspect = cluster.aspectRatio, model = item.thumbUrl)
                        } else {
                            base
                        }
                    },
            ) {
                if (thumbRequest != null) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (item is MediaWallItem.Video) {
                    Icon(
                        imageVector = COUIIcons.Play,
                        contentDescription = null,
                        tint = scheme.onSurfaceSecondary,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(28.dp),
                    )
                }

                if (count >= 2) {
                    val hasVideo = item.isVideo || cluster.items.any { it.isVideo }
                    val stackText = if (hasVideo) "$count 视频" else "$count 图"
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.62f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        // 双层小方框图标示意多项内容堆叠。
                        Box(modifier = Modifier.size(10.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .align(Alignment.TopStart)
                                    .border(1.dp, Color.White.copy(alpha = 0.78f), RoundedCornerShape(2.dp)),
                            )
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .align(Alignment.BottomEnd)
                                    .background(Color.White, RoundedCornerShape(2.dp)),
                            )
                        }
                        Text(
                            text = stackText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }

                if (item is MediaWallItem.Video) {
                    val badgeText = if (item.video.isLive) {
                        "直播"
                    } else {
                        formatAlbumDuration(item.durationSec).ifEmpty { "视频" }
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color.Black.copy(alpha = 0.60f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = COUIIcons.Play,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(10.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White,
                        )
                    }
                } else if (item.isLivePhoto) {
                    Text(
                        text = "实况",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(7.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color.Black.copy(alpha = 0.56f))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            if (cluster.caption.isNotBlank()) {
                Text(
                    text = cluster.caption,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Normal,
                    color = captionColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun MediaAlbumTile(
    item: MediaWallItem,
    topStartRadius: Dp,
    topEndRadius: Dp,
    cornerWeight: Float,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val squircleEnabled = isSquircleEnabled()
    val shape = remember(topStartRadius, topEndRadius, cornerWeight, squircleEnabled) {
        SquircleShape(
            topStart = topStartRadius,
            topEnd = topEndRadius,
            bottomEnd = InnerTileCornerRadius,
            bottomStart = InnerTileCornerRadius,
            squircleEnabled = squircleEnabled,
            weight = cornerWeight,
        )
    }
    val originUrl = when (item) {
        is MediaWallItem.Photo -> item.pic.large.ifBlank { item.pic.thumb }
        is MediaWallItem.Video -> ""
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .let { base ->
                if (item is MediaWallItem.Photo && originUrl.isNotBlank()) {
                    base.imageOrigin(originUrl, InnerTileCornerRadius, aspect = 1f, model = item.thumbUrl)
                } else {
                    base
                }
            }
            .clip(shape)
            .background(scheme.surfaceContainer)
            .combinedClickable(
                role = Role.Image,
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                },
            ),
    ) {
        if (item.thumbUrl.isNotBlank()) {
            AsyncImage(
                model = item.thumbUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (item is MediaWallItem.Video) {
            Icon(
                imageVector = COUIIcons.Play,
                contentDescription = null,
                tint = scheme.onSurfaceSecondary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(24.dp),
            )
        }

        if (item is MediaWallItem.Video) {
            val badgeText = if (item.video.isLive) {
                "直播"
            } else {
                formatAlbumDuration(item.durationSec).ifEmpty { "视频" }
            }
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.56f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = COUIIcons.Play,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(10.dp),
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = badgeText,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
            }
        } else if (item.isLivePhoto) {
            Text(
                text = "实况",
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.52f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
    }
}

/**
 * C14 / C23: 个人主页相册与视频页签滑出顶部月份标题后的轻量悬浮月份胶囊，
 * 让瀑布流长列表滚动中始终可辨识当前所属月份，并可直接点击切换月份。
 */
@Composable
internal fun MediaStickyMonthPill(
    group: MediaWallMonthGroup,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isDarkTheme()
    // COUI 深色配色里 surfaceContainerHigh 是半透明白，直接在图面上 copy(alpha=0.94f) 会发白并和白字撞色。
    val pillBg = if (dark) Color(0xFF2A2A2D).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.94f)
    val borderColor = if (dark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
    val titleColor = if (dark) Color(0xF0FFFFFF) else Color(0xE6000000)
    val subColor = if (dark) Color(0xA6FFFFFF) else Color(0x80000000)
    val squircleEnabled = isSquircleEnabled()
    val pillShape = remember(squircleEnabled) { CapsuleOutlineShape(squircleEnabled = squircleEnabled) }
    Row(
        modifier = modifier
            .clip(pillShape)
            .background(pillBg)
            .border(0.6.dp, borderColor, pillShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Text(
            text = group.title,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = titleColor,
        )
        Icon(
            imageVector = COUIIcons.Line.ChevronDown,
            contentDescription = "选择年份月份",
            tint = subColor,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = "$count 项",
            fontSize = 11.sp,
            color = subColor,
        )
    }
}

private fun buildWaterfallThumbRequest(
    url: String,
    width: Int,
    height: Int,
    context: coil3.PlatformContext,
): ImageRequest? {
    if (url.isBlank()) return null
    return ImageRequest.Builder(context)
        .data(url)
        .size(width, height)
        .precision(Precision.INEXACT)
        .build()
}

@Composable
private fun WaterfallDeckPeekLayer(
    request: ImageRequest?,
    fallbackColor: Color,
    dimAlpha: Float,
    shape: androidx.compose.ui.graphics.Shape,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(fallbackColor),
    ) {
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = ColorFilter.tint(Color.Black.copy(alpha = dimAlpha), BlendMode.SrcAtop),
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

internal enum class MediaWallFooterState {
    Hidden,
    Loading,
    ManualLoadMore,
    ErrorRetry,
    End,
}

/**
 * 个人主页与相册/视频墙底部的统一状态栏：固定最小高度并通过柔和交叉淡入淡出切换，
 * 消除分页加载中、手动继续与底部提示交替时的高度跳动与闪烁感。
 */
@Composable
internal fun MediaWallFooter(
    state: MediaWallFooterState,
    loadingText: String = "正在加载更多…",
    loadMoreText: String = "轻点继续加载更多",
    errorText: String = "加载失败，轻点重试",
    endText: String = "长按任意缩略图可查看原微博",
    onLoadMore: () -> Unit,
    onRetry: () -> Unit = onLoadMore,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(
            targetState = state,
            animationSpec = tween(durationMillis = 180),
            label = "media_wall_footer",
        ) { target ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                when (target) {
                    MediaWallFooterState.Hidden -> Unit
                    MediaWallFooterState.Loading -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            CoboRefreshSpinner(
                                size = 16.dp,
                                strokeWidth = 2.dp,
                                color = scheme.onSurfaceSecondary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = loadingText,
                                fontSize = 13.sp,
                                color = scheme.onSurfaceSecondary,
                            )
                        }
                    }
                    MediaWallFooterState.ManualLoadMore -> {
                        Text(
                            text = loadMoreText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onLoadMore)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    MediaWallFooterState.ErrorRetry -> {
                        Text(
                            text = errorText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = scheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(onClick = onRetry)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    MediaWallFooterState.End -> {
                        Text(
                            text = endText,
                            fontSize = 12.sp,
                            color = scheme.onSurfaceSecondary,
                        )
                    }
                }
            }
        }
    }
}

/**
 * C17 / C18 / C20 / C22: 月份快速跳转对话框（COUI OverlayDialog）。
 * 使用 COUI 原生 [NumberPicker] 实现左年右月双列上下滚轮，仅列出可访问且实际有数据的年份与月份，
 * 界面无额外角标与多余状态文案；处于跳转视图时通过底部按钮栏提供「回到最新」。
 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
internal fun MediaMonthPickerDialog(
    show: Boolean,
    initialYearMonth: MediaWallYearMonth?,
    loadedYearMonths: Set<MediaWallYearMonth>,
    feedEnded: Boolean,
    accessWindow: ProfileMediaAccessWindow? = null,
    knownYears: Set<Int>? = null,
    knownMonthsByYear: Map<Int, Set<Int>> = emptyMap(),
    probingAvailability: Boolean = false,
    hasJumpedRange: Boolean,
    onFocusedYearChange: (Int) -> Unit = {},
    onSelectMonth: (year: Int, month: Int) -> Unit,
    onResetToLatest: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val today = remember(show) { todayDateValue() }
    val availability = remember(
        today.year,
        today.month,
        loadedYearMonths,
        feedEnded,
        accessWindow,
        knownYears,
        knownMonthsByYear,
    ) {
        resolveMediaPickerAvailability(
            todayYear = today.year,
            todayMonth = today.month,
            loadedYearMonths = loadedYearMonths,
            feedEnded = feedEnded,
            accessWindow = accessWindow,
            knownYears = knownYears,
            knownMonthsByYear = knownMonthsByYear,
        )
    }
    val yearsAscending = remember(availability.years) {
        availability.years.distinct().sorted().ifEmpty { listOf(today.year) }
    }
    val initialYear = (initialYearMonth?.year ?: today.year).let { target ->
        yearsAscending.minByOrNull { kotlin.math.abs(it - target) } ?: today.year
    }
    var selectedYear by remember(show) { mutableIntStateOf(initialYear) }
    var selectedMonth by remember(show) {
        mutableIntStateOf((initialYearMonth?.month ?: today.month).coerceIn(1, 12))
    }

    LaunchedEffect(show, yearsAscending) {
        if (!show) return@LaunchedEffect
        if (selectedYear !in yearsAscending) {
            selectedYear = yearsAscending.minByOrNull { kotlin.math.abs(it - selectedYear) }
                ?: yearsAscending.last()
        }
    }

    LaunchedEffect(show, selectedYear) {
        if (show) {
            onFocusedYearChange(selectedYear)
        }
    }

    val monthsForSelectedYear = remember(
        selectedYear,
        availability,
    ) {
        val exact = availability.monthsByYear[selectedYear]
        exact?.distinct()?.sorted() ?: (1..12).filter { m ->
            val ym = MediaWallYearMonth(selectedYear, m)
            ym >= availability.fallbackMinYearMonth && ym <= availability.fallbackMaxYearMonth
        }
    }
    val wheelMonths = remember(monthsForSelectedYear, today.month) {
        monthsForSelectedYear.ifEmpty { listOf(today.month) }
    }

    LaunchedEffect(selectedYear, wheelMonths) {
        if (selectedMonth !in wheelMonths) {
            selectedMonth = wheelMonths.minByOrNull { kotlin.math.abs(it - selectedMonth) }
                ?: wheelMonths.last()
        }
    }

    OverlayDialog(
        show = show,
        title = "跳转到月份",
        outsideMargin = DpSize(16.dp, 8.dp),
        messageBottomPadding = DialogDefaults.MessageBottomPaddingWithCustomContent,
        onDismissRequest = onDismissRequest,
    ) {
        val scheme = COUITheme.colorScheme
        val yearIndex = yearsAscending.indexOf(selectedYear).coerceAtLeast(0)
        val monthIndex = wheelMonths.indexOf(selectedMonth).coerceAtLeast(0)
        val currentMonth = wheelMonths[monthIndex]
        val hasConfirmableMonth = monthsForSelectedYear.isNotEmpty()

        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                // 使用从 COUI-Kit 迁移到 coui-ui 的选择线与双裁剪滚轮，去掉中间选中背景阴影（C22）。
                PickerSelectionDividers(Modifier.matchParentSize())
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(DatePickerDefaults.InsideMargin),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NumberPicker(
                        value = yearIndex,
                        onValueChange = { idx ->
                            yearsAscending.getOrNull(idx)?.let { selectedYear = it }
                        },
                        modifier = Modifier.width(120.dp),
                        enabled = true,
                        range = 0..yearsAscending.lastIndex,
                        label = { idx -> "${yearsAscending.getOrElse(idx) { selectedYear }}年" },
                        visibleItemCount = 3,
                        wrapAround = true,
                    )
                    key(wheelMonths) {
                        NumberPicker(
                            value = monthIndex,
                            onValueChange = { idx ->
                                wheelMonths.getOrNull(idx)?.let { selectedMonth = it }
                            },
                            modifier = Modifier.width(120.dp),
                            enabled = hasConfirmableMonth,
                            range = 0..wheelMonths.lastIndex,
                            label = { idx -> "${wheelMonths.getOrElse(idx) { currentMonth }}月" },
                            visibleItemCount = 3,
                            wrapAround = true,
                        )
                    }
                }
            }

            val footerText = when {
                probingAvailability -> "正在确认可访问年份…"
                !availability.reasonText.isNullOrBlank() -> availability.reasonText
                else -> ""
            }
            if (footerText.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    if (probingAvailability) {
                        CoboRefreshSpinner(
                            size = 13.dp,
                            strokeWidth = 1.8.dp,
                            color = scheme.onSurfaceSecondary,
                        )
                    }
                    Text(
                        text = footerText,
                        fontSize = 12.sp,
                        color = scheme.onSurfaceSecondary,
                    )
                }
            }

            DialogButtonBar(
                negative = DialogButtonBarAction(
                    text = "取消",
                    onClick = onDismissRequest,
                ),
                neutral = if (hasJumpedRange) {
                    DialogButtonBarAction(
                        text = "回到最新",
                        onClick = {
                            onResetToLatest()
                            onDismissRequest()
                        },
                    )
                } else {
                    null
                },
                positive = DialogButtonBarAction(
                    text = if (hasConfirmableMonth) {
                        "跳转到 ${selectedYear}年${currentMonth}月"
                    } else {
                        "暂无可跳转月份"
                    },
                    enabled = hasConfirmableMonth,
                    recommended = true,
                    onClick = {
                        if (hasConfirmableMonth) {
                            onSelectMonth(selectedYear, currentMonth)
                            onDismissRequest()
                        }
                    },
                ),
                hasContentAbove = true,
            )
        }
    }
}

/**
 * C23: 点击含多个视频或混排媒体的堆叠聚合卡片时弹出底栏，展示该条微博内的全部视频与图片条目并可直接播放/查看。
 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
internal fun MediaClusterSheet(
    cluster: MediaWallPostCluster?,
    onPhotoClick: (pics: List<Pic>, index: Int) -> Unit,
    onVideoClick: (VideoInfo) -> Unit,
    onOpenPost: (Status) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val active = cluster
    val title = remember(active) {
        if (active == null) {
            "原微博内容"
        } else if (active.items.all { it.isVideo }) {
            "共 ${active.items.size} 个视频"
        } else {
            "共 ${active.items.size} 项媒体"
        }
    }
    OverlayBottomSheet(
        show = active != null,
        title = title,
        showDragHandle = true,
        endAction = if (active != null) {
            {
                TextButton(
                    text = "查看原微博",
                    onClick = {
                        onOpenPost(active.status)
                        onDismissRequest()
                    },
                )
            }
        } else {
            null
        },
        onDismissRequest = onDismissRequest,
    ) {
        if (active == null) return@OverlayBottomSheet
        val scheme = COUITheme.colorScheme
        val (clusterPics, clusterPhotoIndex) = remember(active) { mediaWallPhotoGallery(active.items) }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (active.caption.isNotBlank()) {
                Text(
                    text = active.caption,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    color = scheme.onSurfaceSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            active.items.chunked(3).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (col in 0 until 3) {
                        val item = row.getOrNull(col)
                        if (item != null) {
                            MediaAlbumTile(
                                item = item,
                                topStartRadius = InnerTileCornerRadius,
                                topEndRadius = InnerTileCornerRadius,
                                cornerWeight = SquircleDefaults.Weight,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    when (item) {
                                        is MediaWallItem.Photo -> {
                                            val idx = clusterPhotoIndex[item.key] ?: 0
                                            onPhotoClick(clusterPics, idx)
                                        }
                                        is MediaWallItem.Video -> onVideoClick(item.video)
                                    }
                                    onDismissRequest()
                                },
                                onLongClick = {
                                    onOpenPost(item.status)
                                    onDismissRequest()
                                },
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private val WaterfallSkeletonRatios = floatArrayOf(0.76f, 1.06f, 1.18f, 0.84f, 1.24f, 0.90f)

/**
 * C24: 个人主页「相册 / 视频」3 列缩略图加载前骨架占位。
 */
internal fun LazyListScope.mediaWallGridSkeletonItems(
    groupByTime: Boolean,
    isVideo: Boolean,
    horizontalPadding: Dp = 12.dp,
) {
    if (groupByTime) {
        item(key = "album_grid_skeleton_header", contentType = "album_month_header_skeleton") {
            MediaMonthHeaderSkeletonRow(horizontalPadding = horizontalPadding)
        }
    }
    items(4, key = { "album_grid_skeleton_row_$it" }, contentType = { "album_row_skeleton" }) { rowIndex ->
        val shimmerProgress = rememberCoboShimmerProgress()
        val shimmerColors = rememberCoboShimmerColors()
        val dark = isDarkTheme()
        val squircleEnabled = isSquircleEnabled()
        val tileBg = if (dark) Color(0xFF1E1E21) else Color(0xFFF2F3F6)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            for (col in 0 until 3) {
                val topLeft = if (rowIndex == 0 && col == 0) CardDefaults.GroupCornerRadius else InnerTileCornerRadius
                val topRight = if (rowIndex == 0 && col == 2) CardDefaults.GroupCornerRadius else InnerTileCornerRadius
                val weight = if ((rowIndex == 0 && (col == 0 || col == 2)) && CardDefaults.GroupCornerRadius != InnerTileCornerRadius) {
                    CardDefaults.GroupWeight
                } else {
                    SquircleDefaults.Weight
                }
                val shape = remember(topLeft, topRight, squircleEnabled, weight) {
                    SquircleShape(
                        topStart = topLeft,
                        topEnd = topRight,
                        bottomEnd = InnerTileCornerRadius,
                        bottomStart = InnerTileCornerRadius,
                        squircleEnabled = squircleEnabled,
                        weight = weight,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .clip(shape)
                        .background(tileBg)
                        .shimmerPlaceholder(shape, shimmerProgress, shimmerColors),
                ) {
                    if (isVideo) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                                .width(34.dp)
                                .height(14.dp)
                                .shimmerPlaceholder(RoundedCornerShape(5.dp), shimmerProgress, shimmerColors),
                        )
                    }
                }
            }
        }
    }
}

/**
 * C24: 个人主页「相册 / 视频」开启瀑布流聚合时的 2 列错落骨架占位。
 */
internal fun LazyStaggeredGridScope.mediaWallWaterfallSkeletonItems(
    groupByTime: Boolean,
    isVideo: Boolean,
) {
    if (groupByTime) {
        item(
            key = "album_wf_skeleton_header",
            contentType = "album_month_header_skeleton",
            span = StaggeredGridItemSpan.FullLine,
        ) {
            MediaMonthHeaderSkeletonRow(horizontalPadding = 0.dp)
        }
    }
    staggeredItemsIndexed(
        items = WaterfallSkeletonRatios.toList(),
        key = { index, _ -> "album_wf_skeleton_card_$index" },
        contentType = { _, _ -> "album_wf_skeleton" },
        span = { _, _ -> StaggeredGridItemSpan.SingleLane },
    ) { index, ratio ->
        MediaWaterfallSkeletonCard(
            aspectRatio = ratio,
            hasTwoLines = index % 2 == 0,
            isVideo = isVideo,
        )
    }
}

@Composable
private fun MediaMonthHeaderSkeletonRow(horizontalPadding: Dp) {
    val shimmerProgress = rememberCoboShimmerProgress()
    val shimmerColors = rememberCoboShimmerColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, end = horizontalPadding, top = 6.dp, bottom = 4.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(16.dp)
                .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
        )
        Box(
            modifier = Modifier
                .width(34.dp)
                .height(12.dp)
                .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
        )
    }
}

@Composable
private fun MediaWaterfallSkeletonCard(
    aspectRatio: Float,
    hasTwoLines: Boolean,
    isVideo: Boolean,
) {
    val shimmerProgress = rememberCoboShimmerProgress()
    val shimmerColors = rememberCoboShimmerColors()
    val dark = isDarkTheme()
    val cardAlpha = LocalFeedCardAlpha.current.coerceIn(0.1f, 1f)
    val squircleEnabled = isSquircleEnabled()
    val cardShape = remember(squircleEnabled) {
        SquircleShape(
            topStart = 15.dp,
            topEnd = 15.dp,
            bottomEnd = 15.dp,
            bottomStart = 15.dp,
            squircleEnabled = squircleEnabled,
            weight = SquircleDefaults.Weight,
        )
    }
    val cardBg = remember(dark, cardAlpha) {
        val base = if (dark) Color(0xFF1F1F22) else Color.White
        if (cardAlpha < 0.999f) base.copy(alpha = cardAlpha) else base
    }
    val mediaBg = if (dark) Color(0xFF262629) else Color(0xFFF0F1F4)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(cardBg),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .background(mediaBg)
                .shimmerPlaceholder(RoundedCornerShape(0.dp), shimmerProgress, shimmerColors),
        ) {
            if (isVideo) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                        .width(40.dp)
                        .height(16.dp)
                        .shimmerPlaceholder(RoundedCornerShape(6.dp), shimmerProgress, shimmerColors),
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(12.dp)
                    .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
            )
            if (hasTwoLines) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.58f)
                        .height(12.dp)
                        .shimmerPlaceholder(CircleShape, shimmerProgress, shimmerColors),
                )
            }
        }
    }
}
