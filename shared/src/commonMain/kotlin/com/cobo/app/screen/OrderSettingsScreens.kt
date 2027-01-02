package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.cobo.app.App
import com.cobo.app.data.BottomBarCategory
import com.cobo.app.data.BottomBarItem
import com.cobo.app.data.BottomLeftAction
import com.cobo.app.data.SettingsEntryGuardMessage
import com.cobo.app.data.canApplyBottomBarOrder
import com.cobo.app.data.FeedTabItem
import com.cobo.app.data.FeedTabSelection
import com.cobo.app.data.FollowGroup
import com.cobo.app.data.HotBoardTab
import com.cobo.app.data.ImageTopBarButton
import com.cobo.app.data.ProfileMoreMenuItem
import com.cobo.app.data.StatusMoreMenuItem
import com.cobo.app.data.VideoTopBarButton
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.bottomBarItemIcon
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.SectionTitle
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberTopBarOverscrollTracker
import com.cobo.app.ui.textRailButton
import com.cobo.app.ui.topBarOverscroll
import com.cobo.app.ui.wallpaperCardColors
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.Switch
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.cardListPositionOf
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Back
import io.github.suqi8.coui.kmp.icon.extended.Blocklist
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Contacts
import io.github.suqi8.coui.kmp.icon.extended.Copy
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Download
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.Filter
import io.github.suqi8.coui.kmp.icon.extended.Folder
import io.github.suqi8.coui.kmp.icon.extended.Forward
import io.github.suqi8.coui.kmp.icon.extended.Hide
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Link
import io.github.suqi8.coui.kmp.icon.extended.More
import io.github.suqi8.coui.kmp.icon.extended.Notes
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.icon.extended.Rename
import io.github.suqi8.coui.kmp.icon.extended.Report
import io.github.suqi8.coui.kmp.icon.extended.Scan
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.icon.extended.Share
import io.github.suqi8.coui.kmp.icon.extended.VolumeOff
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.launch

/** C31: 统一选项排序设置页外壳（单页模式，顶部应用栏 + 严格三段式内容）。 */
@Composable
private fun OptionOrderPageScaffold(
    nav: NavState,
    title: String,
    ownerKey: String,
    onReset: () -> Unit,
    draggingAny: Boolean,
    rootModifier: Modifier = Modifier,
    previewTitle: String = "效果预览",
    previewContent: @Composable ColumnScope.() -> Unit,
    optionsTitle: String,
    optionsContent: @Composable ColumnScope.() -> Unit,
    orderTitle: String,
    orderContent: @Composable () -> Unit,
) {
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    Box(rootModifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            OptionOrderThreeSectionList(
                listState = listState,
                contentTopPadding = glassBarContentTop(topBarHeight, 8.dp),
                draggingAny = draggingAny,
                previewTitle = previewTitle,
                previewContent = previewContent,
                optionsTitle = optionsTitle,
                optionsContent = optionsContent,
                orderTitle = orderTitle,
                orderContent = orderContent,
            )
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(
                    ownerKey = ownerKey,
                    topButtons = listOf(
                        backRailButton { nav.pop() },
                        textRailButton("重置", onClick = onReset, slotKey = "reset"),
                    ),
                )
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    SmallTopAppBar(
                        title = title,
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        actions = {
                            if (!railActive) {
                                TextButton(
                                    text = "重置",
                                    onClick = onReset,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

/** C31: 统一选项排序设置页三段主体：顶部预览 → 中间排序项 → 底部开关与选项，固定三段并配三个小标题。 */
@Composable
private fun OptionOrderThreeSectionList(
    listState: LazyListState,
    contentTopPadding: Dp,
    draggingAny: Boolean,
    previewTitle: String,
    previewContent: @Composable ColumnScope.() -> Unit,
    optionsTitle: String,
    optionsContent: @Composable ColumnScope.() -> Unit,
    orderTitle: String,
    orderContent: @Composable () -> Unit,
) {
    LazyColumn(
        state = listState,
        userScrollEnabled = !draggingAny,
        modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
        contentPadding = PaddingValues(
            start = 12.dp,
            top = contentTopPadding,
            end = 12.dp,
            bottom = 24.dp + navBottomPadding(),
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "section_preview_title") {
            SectionTitle(text = previewTitle, topPadding = 4.dp)
        }
        item(key = "section_preview_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = CardDefaults.GroupCornerRadius,
                insideMargin = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                colors = wallpaperCardColors(),
                weight = CardDefaults.GroupWeight,
                content = previewContent,
            )
        }

        item(key = "section_order_title") {
            SectionTitle(text = orderTitle, topPadding = 14.dp)
        }
        item(key = "section_order_card") {
            orderContent()
        }

        item(key = "section_options_title") {
            SectionTitle(text = optionsTitle, topPadding = 14.dp)
        }
        item(key = "section_options_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = CardDefaults.GroupCornerRadius,
                insideMargin = PaddingValues(0.dp),
                colors = wallpaperCardColors(),
                weight = CardDefaults.GroupWeight,
                content = optionsContent,
            )
        }
    }
}

/** C31: 底部「选项与开关」卡片内部的轻量分组小标签（不新增页面级小标题，维持整页三段结构）。 */
@Composable
private fun OptionCardGroupLabel(
    text: String,
    showTopDivider: Boolean,
) {
    val scheme = COUITheme.colorScheme
    if (showTopDivider) {
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp),
            thickness = 0.5.dp,
            color = scheme.dividerLine.copy(alpha = 0.55f),
        )
    }
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = scheme.onSurfaceSecondary,
        modifier = Modifier.padding(
            start = 16.dp,
            top = if (showTopDivider) 10.dp else 12.dp,
            end = 16.dp,
            bottom = 2.dp,
        ),
    )
}

@Composable
private fun DragHandleIndicator(active: Boolean) {
    val tint = if (active) {
        COUITheme.colorScheme.primary
    } else {
        COUITheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.45f)
    }
    Column(
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        repeat(3) {
            Box(
                Modifier
                    .width(16.dp)
                    .height(1.8.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(tint),
            )
        }
    }
}

/** C31: 统一长按上下拖动排序卡片（所有选项排序设置页共用）。 */
@Composable
private fun <T : Any> DraggableOrderCard(
    items: List<T>,
    emptyText: String = "暂无已开启项目，在下方开启后可在此长按拖动排序",
    onPreviewChange: (List<T>) -> Unit,
    onCommit: (List<T>) -> Unit,
    onDraggingChange: (Boolean) -> Unit = {},
    rowContent: @Composable RowScope.(index: Int, item: T, isDragging: Boolean) -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val currentOrder by rememberUpdatedState(items)
    val currentOnPreview by rememberUpdatedState(onPreviewChange)
    val currentOnCommit by rememberUpdatedState(onCommit)
    val currentOnDragging by rememberUpdatedState(onDraggingChange)

    var draggingItem by remember { mutableStateOf<T?>(null) }
    var dragOrder by remember { mutableStateOf<List<T>?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    val rowHeights = remember { mutableStateMapOf<T, Float>() }

    val displayOrder = dragOrder ?: currentOrder

    fun finishDrag(commit: Boolean) {
        val result = dragOrder
        draggingItem = null
        dragOrder = null
        dragOffsetY = 0f
        currentOnDragging(false)
        if (commit && result != null && result != currentOrder) {
            currentOnCommit(result)
        } else {
            currentOnPreview(currentOrder)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = CardDefaults.GroupCornerRadius,
        insideMargin = PaddingValues(vertical = 4.dp),
        colors = wallpaperCardColors(),
        weight = CardDefaults.GroupWeight,
    ) {
        if (displayOrder.isEmpty()) {
            Text(
                text = emptyText,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = scheme.onSurfaceSecondary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        } else {
            displayOrder.forEachIndexed { index, item ->
                key(item) {
                    val isDragging = draggingItem == item
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { rowHeights[item] = it.size.height.toFloat() }
                            .zIndex(if (isDragging) 1f else 0f)
                            .graphicsLayer {
                                if (isDragging) {
                                    translationY = dragOffsetY
                                    scaleX = 1.02f
                                    scaleY = 1.02f
                                    alpha = 0.94f
                                }
                            }
                            .then(
                                if (isDragging) {
                                    Modifier
                                        .padding(horizontal = 6.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(scheme.primary.copy(alpha = 0.08f))
                                } else {
                                    Modifier
                                },
                            )
                            .pointerInput(item) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        draggingItem = item
                                        dragOrder = currentOrder
                                        dragOffsetY = 0f
                                        currentOnDragging(true)
                                    },
                                    onDrag = { change, dragAmount ->
                                        if (draggingItem != item) return@detectDragGesturesAfterLongPress
                                        change.consume()
                                        dragOffsetY += dragAmount.y
                                        var cur = dragOrder ?: currentOrder
                                        var idx = cur.indexOf(item)
                                        while (idx in 0 until cur.lastIndex) {
                                            val nextH = rowHeights[cur[idx + 1]] ?: break
                                            if (dragOffsetY > nextH * 0.5f) {
                                                cur = cur.toMutableList().apply { add(idx + 1, removeAt(idx)) }
                                                dragOrder = cur
                                                currentOnPreview(cur)
                                                dragOffsetY -= nextH
                                                idx++
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else {
                                                break
                                            }
                                        }
                                        while (idx > 0) {
                                            val prevH = rowHeights[cur[idx - 1]] ?: break
                                            if (dragOffsetY < -prevH * 0.5f) {
                                                cur = cur.toMutableList().apply { add(idx - 1, removeAt(idx)) }
                                                dragOrder = cur
                                                currentOnPreview(cur)
                                                dragOffsetY += prevH
                                                idx--
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            } else {
                                                break
                                            }
                                        }
                                    },
                                    onDragEnd = { finishDrag(commit = true) },
                                    onDragCancel = { finishDrag(commit = false) },
                                )
                            }
                            .padding(
                                horizontal = if (isDragging) 10.dp else 16.dp,
                                vertical = 12.dp,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        rowContent(index, item, isDragging)
                    }
                }
            }
        }
    }
}

/** C31: 统一排序行排版（图标 + 标题/位置说明 + 移除按钮 + 拖拽手柄）。 */
@Composable
private fun RowScope.DraggableOrderRowContent(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isDragging: Boolean,
    canRemove: Boolean,
    removeDescription: String,
    removeTestTag: String? = null,
    alertTint: Boolean = false,
    onRemove: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val iconTint = when {
        isDragging -> scheme.primary
        alertTint -> scheme.error
        else -> scheme.onSurface
    }
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(20.dp),
    )
    Spacer(Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = if (alertTint && !isDragging) scheme.error else scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = scheme.onSurfaceSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(onClick = onRemove)
            .then(if (removeTestTag != null) Modifier.testTag(removeTestTag) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = COUIIcons.Close,
            contentDescription = removeDescription,
            tint = scheme.onSurfaceSecondary.copy(alpha = if (canRemove) 0.85f else 0.3f),
            modifier = Modifier.size(16.dp),
        )
    }
    Spacer(Modifier.width(4.dp))
    DragHandleIndicator(active = isDragging)
}

// ---------------------------------------------------------------------------
// 1. 媒体顶栏（视频播放 / 看图页，采用 TabRowWithContour 分页，每页严格三段结构）
// ---------------------------------------------------------------------------

private fun videoTopBarButtonIcon(btn: VideoTopBarButton): ImageVector = when (btn) {
    VideoTopBarButton.FloatingWindow -> CoboIcons.FloatingWindow
    VideoTopBarButton.PictureInPicture -> CoboIcons.PictureInPicture
    VideoTopBarButton.Download -> COUIIcons.Download
    VideoTopBarButton.Browser -> CoboIcons.Globe
}

private fun videoTopBarButtonSummary(btn: VideoTopBarButton): String = when (btn) {
    VideoTopBarButton.FloatingWindow -> "以应用内小窗悬浮播放"
    VideoTopBarButton.PictureInPicture -> "切出应用时进入系统画中画"
    VideoTopBarButton.Download -> "保存非直播视频到本地"
    VideoTopBarButton.Browser -> "在外部浏览器中打开视频页"
}

private fun imageTopBarButtonIcon(btn: ImageTopBarButton): ImageVector = when (btn) {
    ImageTopBarButton.Original -> CoboIcons.Image
    ImageTopBarButton.Save -> COUIIcons.Download
    ImageTopBarButton.Share -> COUIIcons.Share
}

private fun imageTopBarButtonSummary(btn: ImageTopBarButton): String =
    btn.summary.takeIf { it.isNotBlank() } ?: when (btn) {
        ImageTopBarButton.Original -> "切换原图与标准尺寸加载"
        ImageTopBarButton.Save -> "保存原图或实况图到相册"
        ImageTopBarButton.Share -> "打开分享面板（私信或外部应用）"
    }

/** C31: 「设置 → 图片与视频 → 媒体顶栏」页面，使用分段标签切换「视频播放」与「看图页」，每页统一三段式结构。 */
@Composable
fun MediaTopBarSettingsScreen(nav: NavState) {
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val tabRowHeight = TabRowDefaults.TabRowWithContourHeight
    val tabsTopGap = 6.dp
    val tabsBottomGap = 8.dp
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val videoListState = rememberLazyListState()
    val imageListState = rememberLazyListState()
    val activeListState = if (pagerState.currentPage == 1) imageListState else videoListState
    val topBarOverscroll = rememberTopBarOverscrollTracker(activeListState)
    BindScrollToTop(activeListState)

    val savedVideoButtons = App.settings.videoTopBarButtons
    val savedImageButtons = App.settings.imageTopBarButtons
    val showCounter = App.settings.imageTopBarShowCounter
    val hideByDefault = App.settings.mediaTopBarHideByDefault
    var previewVideoButtons by remember(savedVideoButtons) { mutableStateOf(savedVideoButtons) }
    var previewImageButtons by remember(savedImageButtons) { mutableStateOf(savedImageButtons) }
    var draggingAny by remember { mutableStateOf(false) }

    val resetMediaTopBar = {
        App.settings.resetMediaTopBarSettings()
        previewVideoButtons = VideoTopBarButton.DefaultOrder
        previewImageButtons = ImageTopBarButton.DefaultOrder
        App.toast("已恢复默认媒体顶栏")
    }

    val contentTopPadding = glassBarContentTop(
        topBarHeight + tabsTopGap + tabRowHeight + tabsBottomGap,
        8.dp,
    )

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !draggingAny,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                if (page == 0) {
                    OptionOrderThreeSectionList(
                        listState = videoListState,
                        contentTopPadding = contentTopPadding,
                        draggingAny = draggingAny,
                        previewTitle = "效果预览",
                        previewContent = {
                            VideoTopBarPreviewContent(buttons = previewVideoButtons)
                        },
                        optionsTitle = "选项与开关（已选 ${previewVideoButtons.size}/${VideoTopBarButton.entries.size}）",
                        optionsContent = {
                            val entries = VideoTopBarButton.entries
                            OptionCardGroupLabel(text = "显示行为", showTopDivider = false)
                            SwitchPreference(
                                checked = hideByDefault,
                                onCheckedChange = { App.settings.applyMediaTopBarHideByDefault(it) },
                                title = "打开时默认隐藏顶栏",
                                summary = "点开图片或视频后先隐藏顶栏，轻点屏幕显示",
                                modifier = Modifier.testTag("media_topbar_hide_by_default"),
                                cardListPosition = cardListPositionOf(0, 1),
                            )
                            OptionCardGroupLabel(text = "顶栏按钮", showTopDivider = true)
                            entries.forEachIndexed { idx, btn ->
                                val selected = btn in savedVideoButtons
                                SwitchPreference(
                                    checked = selected,
                                    onCheckedChange = { enable ->
                                        val next = if (enable) {
                                            if (btn in savedVideoButtons) savedVideoButtons else savedVideoButtons + btn
                                        } else {
                                            savedVideoButtons.filter { it != btn }
                                        }
                                        previewVideoButtons = next
                                        App.settings.applyVideoTopBarButtons(next)
                                    },
                                    title = btn.label,
                                    summary = videoTopBarButtonSummary(btn),
                                    startAction = {
                                        Icon(
                                            imageVector = videoTopBarButtonIcon(btn),
                                            contentDescription = null,
                                            tint = if (selected) COUITheme.colorScheme.primary else COUITheme.colorScheme.onSurfaceSecondary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag("video_topbar_option_${btn.key}"),
                                    cardListPosition = cardListPositionOf(idx, entries.size),
                                )
                            }
                        },
                        orderTitle = "排序项（长按拖动）",
                        orderContent = {
                            DraggableOrderCard(
                                items = savedVideoButtons,
                                emptyText = "暂未开启视频顶栏按钮，在下方开启后可在此长按拖动排序",
                                onPreviewChange = { previewVideoButtons = it },
                                onCommit = {
                                    previewVideoButtons = it
                                    App.settings.applyVideoTopBarButtons(it)
                                },
                                onDraggingChange = { draggingAny = it },
                            ) { index, btn, isDragging ->
                                val slotCaption = if (index < 2) {
                                    "第 ${index + 1} 位 · 竖屏直出"
                                } else {
                                    "第 ${index + 1} 位 · 竖屏收进「更多」，横屏直出"
                                }
                                DraggableOrderRowContent(
                                    icon = videoTopBarButtonIcon(btn),
                                    title = btn.label,
                                    subtitle = slotCaption,
                                    isDragging = isDragging,
                                    canRemove = true,
                                    removeDescription = "移出视频顶栏",
                                    removeTestTag = "video_topbar_remove_${btn.key}",
                                    onRemove = {
                                        val next = savedVideoButtons.filter { it != btn }
                                        previewVideoButtons = next
                                        App.settings.applyVideoTopBarButtons(next)
                                    },
                                )
                            }
                        },
                    )
                } else {
                    OptionOrderThreeSectionList(
                        listState = imageListState,
                        contentTopPadding = contentTopPadding,
                        draggingAny = draggingAny,
                        previewTitle = "效果预览",
                        previewContent = {
                            ImageTopBarPreviewContent(
                                buttons = previewImageButtons,
                                showCounter = showCounter,
                            )
                        },
                        optionsTitle = "选项与开关（已选 ${previewImageButtons.size}/${ImageTopBarButton.entries.size}）",
                        optionsContent = {
                            val entries = ImageTopBarButton.entries
                            OptionCardGroupLabel(text = "显示行为", showTopDivider = false)
                            SwitchPreference(
                                checked = hideByDefault,
                                onCheckedChange = { App.settings.applyMediaTopBarHideByDefault(it) },
                                title = "打开时默认隐藏顶栏",
                                summary = "点开图片或视频后先隐藏顶栏，轻点屏幕显示",
                                modifier = Modifier.testTag("media_topbar_hide_by_default"),
                                cardListPosition = cardListPositionOf(0, 2),
                            )
                            SwitchPreference(
                                checked = showCounter,
                                onCheckedChange = { App.settings.applyImageTopBarShowCounter(it) },
                                title = "多图显示页码",
                                summary = "单图自动隐藏",
                                modifier = Modifier.testTag("image_topbar_show_counter"),
                                cardListPosition = cardListPositionOf(1, 2),
                            )
                            OptionCardGroupLabel(text = "顶栏按钮", showTopDivider = true)
                            entries.forEachIndexed { idx, btn ->
                                val selected = btn in savedImageButtons
                                SwitchPreference(
                                    checked = selected,
                                    onCheckedChange = { enable ->
                                        val next = if (enable) {
                                            if (btn in savedImageButtons) savedImageButtons else savedImageButtons + btn
                                        } else {
                                            savedImageButtons.filter { it != btn }
                                        }
                                        previewImageButtons = next
                                        App.settings.applyImageTopBarButtons(next)
                                    },
                                    title = btn.label,
                                    summary = imageTopBarButtonSummary(btn),
                                    startAction = {
                                        Icon(
                                            imageVector = imageTopBarButtonIcon(btn),
                                            contentDescription = null,
                                            tint = if (selected) COUITheme.colorScheme.primary else COUITheme.colorScheme.onSurfaceSecondary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag("image_topbar_option_${btn.key}"),
                                    cardListPosition = cardListPositionOf(idx, entries.size),
                                )
                            }
                        },
                        orderTitle = "排序项（长按拖动）",
                        orderContent = {
                            DraggableOrderCard(
                                items = savedImageButtons,
                                emptyText = "暂未开启看图顶栏按钮，在下方开启后可在此长按拖动排序",
                                onPreviewChange = { previewImageButtons = it },
                                onCommit = {
                                    previewImageButtons = it
                                    App.settings.applyImageTopBarButtons(it)
                                },
                                onDraggingChange = { draggingAny = it },
                            ) { index, btn, isDragging ->
                                DraggableOrderRowContent(
                                    icon = imageTopBarButtonIcon(btn),
                                    title = btn.label,
                                    subtitle = "顶部第 ${index + 1} 位",
                                    isDragging = isDragging,
                                    canRemove = true,
                                    removeDescription = "移出看图顶栏",
                                    removeTestTag = "image_topbar_remove_${btn.key}",
                                    onRemove = {
                                        val next = savedImageButtons.filter { it != btn }
                                        previewImageButtons = next
                                        App.settings.applyImageTopBarButtons(next)
                                    },
                                )
                            }
                        },
                    )
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(
                    ownerKey = "media_topbar_settings",
                    topButtons = listOf(
                        backRailButton { nav.pop() },
                        textRailButton("重置", onClick = resetMediaTopBar, slotKey = "reset"),
                    ),
                )
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(activeListState, topBarOverscroll),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        SmallTopAppBar(
                            title = "媒体顶栏",
                            color = Color.Transparent,
                            showDivider = false,
                            gradientGlass = false,
                            navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                            actions = {
                                if (!railActive) {
                                    TextButton(
                                        text = "重置",
                                        onClick = resetMediaTopBar,
                                    )
                                }
                            },
                        )
                        TabRowWithContour(
                            tabs = listOf("视频播放", "看图页"),
                            selectedTabIndex = pagerState.currentPage,
                            onTabSelected = { index ->
                                if (index != pagerState.currentPage) {
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = tabsTopGap, end = 12.dp, bottom = tabsBottomGap)
                                .testTag("media_topbar_tabs"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoTopBarPreviewContent(buttons: List<VideoTopBarButton>) {
    val scheme = COUITheme.colorScheme
    val portraitDirect = if (buttons.size <= 2) buttons else buttons.take(2)
    val portraitOverflowCount = (buttons.size - 2).coerceAtLeast(0)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MediaDarkTopBarStrip(
            tag = "竖屏",
            leadingTitle = "示例视频",
        ) {
            portraitDirect.forEach { btn ->
                MediaPreviewIconCircle(videoTopBarButtonIcon(btn), btn.label)
            }
            if (portraitOverflowCount > 0) {
                Box(contentAlignment = Alignment.Center) {
                    MediaPreviewIconCircle(COUIIcons.More, "更多")
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(scheme.primary)
                            .padding(horizontal = 4.dp, vertical = 0.5.dp),
                    ) {
                        Text(
                            text = "+$portraitOverflowCount",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onPrimary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        MediaDarkTopBarStrip(
            tag = "横屏",
            leadingTitle = "示例视频",
        ) {
            buttons.forEach { btn ->
                MediaPreviewIconCircle(videoTopBarButtonIcon(btn), btn.label)
            }
        }

        Text(
            text = "倍速固定在底栏；竖屏前 2 个按钮直出，其余自动收进「更多」，横屏全部展开。",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = scheme.onSurfaceSecondary,
        )
    }
}

@Composable
private fun ImageTopBarPreviewContent(
    buttons: List<ImageTopBarButton>,
    showCounter: Boolean,
) {
    val scheme = COUITheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MediaDarkTopBarStrip(
            tag = null,
            leadingTitle = if (showCounter) "1 / 9" else "",
            counterStyle = showCounter,
        ) {
            buttons.forEach { btn ->
                when (btn) {
                    ImageTopBarButton.Original -> {
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.16f))
                                .padding(horizontal = 11.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "原图",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                    ImageTopBarButton.Save -> MediaPreviewIconCircle(COUIIcons.Download, "保存")
                    ImageTopBarButton.Share -> MediaPreviewIconCircle(COUIIcons.Share, "分享")
                }
            }
        }

        Text(
            text = if (buttons.isEmpty()) {
                "当前仅显示返回键${if (showCounter) "与多图页码" else ""}，可在下方开启按钮并调整顺序。"
            } else {
                "按钮按从左到右顺序显示在看图页右上角。"
            },
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = scheme.onSurfaceSecondary,
        )
    }
}

@Composable
private fun MediaDarkTopBarStrip(
    tag: String?,
    leadingTitle: String,
    counterStyle: Boolean = false,
    actions: @Composable RowScope.() -> Unit,
) {
    val darkBarBrush = remember {
        Brush.horizontalGradient(
            colors = listOf(Color(0xFF1A1D24), Color(0xFF101217)),
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(darkBarBrush)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MediaPreviewIconCircle(COUIIcons.Back, "返回")
        if (tag != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.14f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = tag,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                )
            }
        }
        if (leadingTitle.isNotEmpty()) {
            if (counterStyle) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = leadingTitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.weight(1f))
            } else {
                Text(
                    text = leadingTitle,
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Spacer(Modifier.weight(1f))
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            content = actions,
        )
    }
}

@Composable
private fun MediaPreviewIconCircle(
    icon: ImageVector,
    description: String,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = Color.White,
            modifier = Modifier.size(17.dp),
        )
    }
}

// ---------------------------------------------------------------------------
// 2. 底栏自定义（严格三段结构：效果预览 → 排序项 → 选项与开关）
// ---------------------------------------------------------------------------

private fun bottomBarPreviewIcon(item: BottomBarItem) = bottomBarItemIcon(item)

private fun bottomLeftPreviewIcon(action: BottomLeftAction) = bottomBarItemIcon(action.bottomBarItem)

/** C31: 「设置 → 顶栏与底栏 → 底栏自定义」页面。 */
@Composable
fun BottomBarOrderSettingsScreen(nav: NavState) {
    val savedOrder = App.settings.bottomBarOrder
    val leftAction = App.settings.bottomLeftAction
    val showHomeBottomLeftBall = App.settings.showHomeBottomLeftBall
    var previewOrder by remember(savedOrder) { mutableStateOf(savedOrder) }
    var draggingAny by remember { mutableStateOf(false) }

    val resetBottomBar = {
        App.settings.resetBottomBarOrder()
        previewOrder = BottomBarItem.DefaultOrder
        App.toast("已恢复默认底栏配置")
    }

    val removeBottomBarItem: (BottomBarItem) -> Unit = { target ->
        if (savedOrder.size <= BottomBarItem.MinCount) {
            App.toast("底栏至少保留 ${BottomBarItem.MinCount} 个项目")
        } else {
            val next = savedOrder.filter { it != target }
            if (!canApplyBottomBarOrder(savedOrder, next, showHomeBottomLeftBall)) {
                App.toast(SettingsEntryGuardMessage)
            } else {
                previewOrder = next
                App.settings.applyBottomBarOrder(next)
            }
        }
    }

    OptionOrderPageScaffold(
        nav = nav,
        title = "底栏自定义",
        ownerKey = "bottom_bar_order_settings",
        onReset = resetBottomBar,
        draggingAny = draggingAny,
        previewTitle = "效果预览",
        previewContent = {
            BottomBarOrderPreviewContent(
                order = previewOrder,
                leftAction = leftAction,
                showLeftBall = showHomeBottomLeftBall,
            )
        },
        optionsTitle = "选项与开关（已选 ${previewOrder.size}/${BottomBarItem.MaxCount}）",
        optionsContent = {
            var firstCategory = true
            BottomBarCategory.entries.forEach { category ->
                val categoryItems = BottomBarItem.entries.filter { it.category == category }
                if (categoryItems.isNotEmpty()) {
                    OptionCardGroupLabel(
                        text = category.label,
                        showTopDivider = !firstCategory,
                    )
                    firstCategory = false
                    categoryItems.forEachIndexed { idx, option ->
                        val selected = option in savedOrder
                        SwitchPreference(
                            checked = selected,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    if (option !in savedOrder) {
                                        if (savedOrder.size >= BottomBarItem.MaxCount) {
                                            App.toast("底栏最多放置 ${BottomBarItem.MaxCount} 项（主栏 ${BottomBarItem.MinCount} 项 + 右下角融合球 ${BottomBarItem.MaxCount - BottomBarItem.MinCount} 项），请先移出 1 项")
                                        } else {
                                            val next = savedOrder + option
                                            previewOrder = next
                                            App.settings.applyBottomBarOrder(next)
                                        }
                                    }
                                } else {
                                    if (option in savedOrder) {
                                        removeBottomBarItem(option)
                                    }
                                }
                            },
                            title = option.label,
                            summary = option.description,
                            startAction = {
                                Icon(
                                    imageVector = bottomBarPreviewIcon(option),
                                    contentDescription = null,
                                    tint = if (selected) COUITheme.colorScheme.primary else COUITheme.colorScheme.onSurfaceSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            modifier = Modifier.testTag("bottom_bar_option_${option.key}"),
                            cardListPosition = cardListPositionOf(idx, categoryItems.size),
                        )
                    }
                }
            }
        },
        orderTitle = "排序项（长按拖动，至少 ${BottomBarItem.MinCount} 项）",
        orderContent = {
            val normalized = BottomBarItem.normalize(savedOrder)
            val canRemove = normalized.size > BottomBarItem.MinCount
            DraggableOrderCard(
                items = normalized,
                onPreviewChange = { previewOrder = it },
                onCommit = {
                    previewOrder = it
                    App.settings.applyBottomBarOrder(it)
                },
                onDraggingChange = { draggingAny = it },
            ) { index, item, isDragging ->
                val slotCaption = when (index) {
                    0 -> "主栏第 1 位"
                    1 -> "主栏第 2 位"
                    2 -> "主栏第 3 位"
                    3 -> if (normalized.size > 4) "右下角融合球（单击直达 · 长按第 1 项）" else "右下角独立圆钮"
                    else -> "长按右下角融合球 · 第 ${index - 2} 项"
                }
                DraggableOrderRowContent(
                    icon = bottomBarPreviewIcon(item),
                    title = item.label,
                    subtitle = slotCaption,
                    isDragging = isDragging,
                    canRemove = canRemove,
                    removeDescription = "移出底栏",
                    removeTestTag = "bottom_bar_remove_${item.key}",
                    onRemove = { removeBottomBarItem(item) },
                )
            }
        },
    )
}

@Composable
private fun BottomBarOrderPreviewContent(
    order: List<BottomBarItem>,
    leftAction: BottomLeftAction,
    showLeftBall: Boolean = true,
) {
    val normalized = BottomBarItem.normalize(order)
    val scheme = COUITheme.colorScheme
    val pillBg = scheme.surfaceContainerHigh
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (showLeftBall) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(pillBg)
                        .border(1.dp, scheme.dividerLine.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = bottomLeftPreviewIcon(leftAction),
                        contentDescription = leftAction.label,
                        tint = scheme.onSurfaceSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            val primaryItems = normalized.take(BottomBarItem.MinCount)
            val highlightedItem = primaryItems.firstOrNull { it == BottomBarItem.Feed } ?: primaryItems.firstOrNull()
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(pillBg)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                primaryItems.forEach { item ->
                    val highlighted = item == highlightedItem
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = bottomBarPreviewIcon(item),
                            contentDescription = item.label,
                            tint = if (highlighted) scheme.primary else scheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (highlighted) scheme.primary else scheme.onSurfaceSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            val trailing = normalized.getOrNull(BottomBarItem.MinCount)
            val extraTrailingCount = (normalized.size - BottomBarItem.MinCount - 1).coerceAtLeast(0)
            if (trailing != null) {
                Box(
                    modifier = Modifier.size(46.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(pillBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = bottomBarPreviewIcon(trailing),
                            contentDescription = trailing.label,
                            tint = scheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    if (extraTrailingCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(scheme.primary)
                                .padding(horizontal = 4.dp, vertical = 1.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "+$extraTrailingCount",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        Text(
            text = "前 3 项显示在主底栏，第 4 项作为右下角融合球单击功能，第 4～10 项可长按右下角融合球选择。",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = scheme.onSurfaceSecondary,
        )
    }
}

// ---------------------------------------------------------------------------
// 3. 编辑中间栏列表（严格三段结构：效果预览 → 排序项 → 选项与开关）
// ---------------------------------------------------------------------------

private fun centerMenuItemIcon(item: FeedTabItem): ImageVector = when (item) {
    FeedTabItem.Follow -> CoboIcons.FeedOutline
    FeedTabItem.Circle -> COUIIcons.Contacts
    FeedTabItem.Recommend -> CoboIcons.HotFlame
    FeedTabItem.Hot -> CoboIcons.Globe
    FeedTabItem.Local -> CoboIcons.Bookmark
    FeedTabItem.Original -> COUIIcons.Edit
    FeedTabItem.Special -> CoboIcons.Heart
    FeedTabItem.Secret -> CoboIcons.Follow
    FeedTabItem.Favorites -> CoboIcons.Star
    FeedTabItem.Nearby -> CoboIcons.LocationOutline
    else -> CoboIcons.Weibo
}

/** C11, C31: 「设置 → 微博浏览 → 编辑中间栏列表」页面。 */
@Composable
fun CenterMenuSettingsScreen(nav: NavState) {
    val scope = rememberCoroutineScope()
    val guest = App.repo.guest
    val savedItems = App.settings.centerMenuItems
    val hiddenGroupIds = App.settings.hiddenCenterGroupIds
    val collapseFollowGroups = App.settings.collapseFollowGroups
    var previewItems by remember(savedItems) { mutableStateOf(savedItems) }
    var draggingAny by remember { mutableStateOf(false) }

    var followGroups by remember { mutableStateOf<List<FollowGroup>>(emptyList()) }
    var groupsLoading by remember { mutableStateOf(false) }
    var groupsError by remember { mutableStateOf<String?>(null) }
    var deletingGroup by remember { mutableStateOf<FollowGroup?>(null) }
    var deletingBusy by remember { mutableStateOf(false) }

    fun loadGroups(force: Boolean = false) {
        if (guest || groupsLoading) return
        scope.launch {
            groupsLoading = true
            groupsError = null
            runCatching { App.repo.followGroups(force = force) }
                .onSuccess { followGroups = it }
                .onFailure { groupsError = it.message ?: "关注分组加载失败" }
            groupsLoading = false
        }
    }

    LaunchedEffect(guest) {
        if (!guest) loadGroups(force = false)
    }

    val visibleFollowGroups = followGroups.filter { it.gid.isNotBlank() && it.gid !in hiddenGroupIds }
    val canRemoveBuiltin = savedItems.size > 1

    val resetCenterMenu = {
        App.settings.resetCenterMenuItems()
        previewItems = FeedTabItem.DefaultCenterMenuItems
        App.toast("已恢复默认中间栏列表")
    }

    OptionOrderPageScaffold(
        nav = nav,
        title = "编辑中间栏列表",
        ownerKey = "center_menu_settings",
        onReset = resetCenterMenu,
        draggingAny = draggingAny,
        previewTitle = "效果预览",
        previewContent = {
            CenterMenuPreviewContent(
                items = previewItems,
                visibleGroups = if (guest) emptyList() else visibleFollowGroups,
                collapseFollowGroups = collapseFollowGroups,
            )
        },
        optionsTitle = "选项与开关（内置 ${previewItems.size}/${FeedTabItem.DefaultCenterMenuItems.size}）",
        optionsContent = {
            if (!guest) {
                OptionCardGroupLabel(text = "分组展示", showTopDivider = false)
                SwitchPreference(
                    checked = collapseFollowGroups,
                    onCheckedChange = { App.settings.applyCollapseFollowGroups(it) },
                    title = "收纳关注分组",
                    summary = "开启后将自建关注分组收进二级菜单",
                    modifier = Modifier.testTag("center_menu_collapse_groups"),
                    cardListPosition = cardListPositionOf(0, 1),
                )
            }

            OptionCardGroupLabel(text = "内置分类", showTopDivider = !guest)
            val builtins = FeedTabItem.DefaultCenterMenuItems
            builtins.forEachIndexed { idx, item ->
                val enabled = item in savedItems
                SwitchPreference(
                    checked = enabled,
                    onCheckedChange = { enable ->
                        if (enable) {
                            if (item !in savedItems) {
                                val next = savedItems + item
                                previewItems = next
                                App.settings.applyCenterMenuItems(next)
                            }
                        } else {
                            if (item in savedItems) {
                                if (!canRemoveBuiltin) {
                                    App.toast("中间栏列表至少保留 1 个分类")
                                } else {
                                    val next = savedItems.filter { it != item }
                                    previewItems = next
                                    App.settings.applyCenterMenuItems(next)
                                }
                            }
                        }
                    },
                    title = FeedTabItem.centerMenuLabel(item),
                    summary = if (enabled) "显示在中间栏菜单" else "已隐藏",
                    startAction = {
                        Icon(
                            imageVector = centerMenuItemIcon(item),
                            contentDescription = null,
                            tint = if (enabled) COUITheme.colorScheme.primary else COUITheme.colorScheme.onSurfaceSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    modifier = Modifier.testTag(if (enabled) "center_menu_option_${item.key}" else "center_menu_add_${item.key}"),
                    cardListPosition = cardListPositionOf(idx, builtins.size),
                )
            }

            if (!guest) {
                OptionCardGroupLabel(text = "自建关注分组（垃圾桶图标可删除账号分组）", showTopDivider = true)
                when {
                    groupsLoading && followGroups.isEmpty() -> {
                        Text(
                            text = "正在加载关注分组…",
                            fontSize = 14.sp,
                            color = COUITheme.colorScheme.onSurfaceSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                    groupsError != null && followGroups.isEmpty() -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { loadGroups(force = true) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${groupsError}（点此重试）",
                                fontSize = 14.sp,
                                color = COUITheme.colorScheme.onSurfaceSecondary,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = COUIIcons.Refresh,
                                contentDescription = "重试",
                                tint = COUITheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    followGroups.isEmpty() -> {
                        Text(
                            text = "当前账号暂无自建关注分组",
                            fontSize = 14.sp,
                            color = COUITheme.colorScheme.onSurfaceSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        )
                    }
                    else -> {
                        followGroups.forEach { group ->
                            val visibleInMenu = group.gid !in hiddenGroupIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .testTag("center_menu_group_${group.gid}"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = group.title,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = COUITheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (visibleInMenu) "显示在中间栏菜单" else "已从中间栏菜单隐藏",
                                        fontSize = 12.sp,
                                        color = COUITheme.colorScheme.onSurfaceSecondary,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable(enabled = !deletingBusy) { deletingGroup = group }
                                        .testTag("center_menu_delete_group_${group.gid}"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = COUIIcons.Delete,
                                        contentDescription = "删除自建分组",
                                        tint = COUITheme.colorScheme.onSurfaceSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Switch(
                                    checked = visibleInMenu,
                                    onCheckedChange = { showInMenu ->
                                        val nextHidden = if (showInMenu) {
                                            hiddenGroupIds - group.gid
                                        } else {
                                            hiddenGroupIds + group.gid
                                        }
                                        App.settings.applyHiddenCenterGroupIds(nextHidden)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        },
        orderTitle = "排序项（长按拖动，至少 1 项）",
        orderContent = {
            DraggableOrderCard(
                items = savedItems,
                onPreviewChange = { previewItems = it },
                onCommit = { next ->
                    previewItems = next
                    App.settings.applyCenterMenuItems(next)
                },
                onDraggingChange = { draggingAny = it },
            ) { index, item, isDragging ->
                DraggableOrderRowContent(
                    icon = centerMenuItemIcon(item),
                    title = FeedTabItem.centerMenuLabel(item),
                    subtitle = "菜单第 ${index + 1} 位",
                    isDragging = isDragging,
                    canRemove = canRemoveBuiltin,
                    removeDescription = "移除分类",
                    removeTestTag = "center_menu_remove_${item.key}",
                    onRemove = {
                        if (!canRemoveBuiltin) {
                            App.toast("中间栏列表至少保留 1 个分类")
                        } else {
                            val next = savedItems.filter { it != item }
                            previewItems = next
                            App.settings.applyCenterMenuItems(next)
                        }
                    },
                )
            }
        },
    )

    deletingGroup?.let { target ->
        ConfirmDialog(
            title = "删除自建关注分组",
            message = "确定删除「${target.title}」？组内关注的人会回到未分组，且该操作会同步到微博账号。",
            confirmText = if (deletingBusy) "删除中…" else "删除",
            onDismiss = { if (!deletingBusy) deletingGroup = null },
            onConfirm = {
                if (deletingBusy) return@ConfirmDialog
                scope.launch {
                    deletingBusy = true
                    runCatching { App.repo.deleteProfileGroup(target.gid) }
                        .onSuccess {
                            followGroups = followGroups.filterNot { it.gid == target.gid }
                            App.settings.applyHiddenCenterGroupIds(hiddenGroupIds - target.gid)
                            if (App.settings.feedCenterTab.group?.gid == target.gid) {
                                App.settings.applyFeedCenterTab(
                                    FeedTabSelection(savedItems.firstOrNull() ?: FeedTabItem.Follow),
                                )
                            }
                            deletingGroup = null
                            App.toast("已删除分组「${target.title}」")
                        }
                        .onFailure {
                            App.toast(it.message ?: "删除分组失败")
                        }
                    deletingBusy = false
                }
            },
        )
    }
}

@Composable
private fun CenterMenuPreviewContent(
    items: List<FeedTabItem>,
    visibleGroups: List<FollowGroup>,
    collapseFollowGroups: Boolean,
) {
    val scheme = COUITheme.colorScheme
    val normalized = FeedTabItem.normalizeCenterMenuItems(items)
    val firstLabel = FeedTabItem.centerMenuLabel(normalized.first())
    var expanded by remember { mutableStateOf(false) }
    val previewLimit = 5
    val shownBuiltins = if (expanded || normalized.size <= previewLimit) normalized else normalized.take(previewLimit)
    val hiddenBuiltinCount = (normalized.size - shownBuiltins.size).coerceAtLeast(0)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // 模拟主页顶栏三栏切换条
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(scheme.surfaceContainerHigh)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Text(
                text = App.settings.feedLeftTab.takeIf { it.item != FeedTabItem.None }?.label ?: "好友圈",
                fontSize = 13.sp,
                color = scheme.onSurfaceSecondary,
                maxLines = 1,
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(scheme.primary.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = firstLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary,
                    maxLines = 1,
                )
                Icon(
                    imageVector = CoboIcons.ChevronDown,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = App.settings.feedRightTab.takeIf { it.item != FeedTabItem.None }?.label ?: "推荐",
                fontSize = 13.sp,
                color = scheme.onSurfaceSecondary,
                maxLines = 1,
            )
        }

        // 模拟中间栏下拉菜单弹窗
        Column(
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .clip(RoundedCornerShape(16.dp))
                .background(scheme.surfaceContainerHigh)
                .border(0.5.dp, scheme.dividerLine.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(vertical = 4.dp),
        ) {
            val splitAfterFollow = shownBuiltins.firstOrNull() == FeedTabItem.Follow && shownBuiltins.size > 1
            shownBuiltins.forEachIndexed { index, item ->
                val isSelected = index == 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = FeedTabItem.centerMenuLabel(item),
                        fontSize = 13.5.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) scheme.primary else scheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = CoboIcons.Check,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                if (splitAfterFollow && index == 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                        thickness = 0.5.dp,
                        color = scheme.dividerLine.copy(alpha = 0.65f),
                    )
                }
            }

            if (hiddenBuiltinCount > 0 || (expanded && normalized.size > previewLimit)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (expanded) "收起预览" else "展开其余 $hiddenBuiltinCount 项内置分类",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.primary,
                    )
                }
            }

            if (visibleGroups.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    thickness = 0.5.dp,
                    color = scheme.dividerLine.copy(alpha = 0.65f),
                )
                if (collapseFollowGroups) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = FeedTabItem.Group.label,
                            fontSize = 13.5.sp,
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${visibleGroups.size} 个 ›",
                            fontSize = 12.sp,
                            color = scheme.onSurfaceSecondary,
                        )
                    }
                } else {
                    val shownGroups = visibleGroups.take(2)
                    shownGroups.forEach { group ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = group.title,
                                fontSize = 13.5.sp,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "分组",
                                fontSize = 11.sp,
                                color = scheme.onSurfaceSecondary,
                            )
                        }
                    }
                    if (visibleGroups.size > shownGroups.size) {
                        Text(
                            text = "还有 ${visibleGroups.size - shownGroups.size} 个关注分组",
                            fontSize = 11.5.sp,
                            color = scheme.onSurfaceSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 4. 自定义微博菜单（严格三段结构：效果预览 → 排序项 → 选项与开关）
// ---------------------------------------------------------------------------

private fun statusMoreMenuItemIcon(item: StatusMoreMenuItem): ImageVector = when (item) {
    StatusMoreMenuItem.ShareCard -> COUIIcons.Forward
    StatusMoreMenuItem.ShareLink -> COUIIcons.Share
    StatusMoreMenuItem.ShareToDm -> CoboIcons.MessagesOutline
    StatusMoreMenuItem.CopyText -> COUIIcons.Copy
    StatusMoreMenuItem.CopyLink -> COUIIcons.Copy
    StatusMoreMenuItem.LocalFavorite -> CoboIcons.Star
    StatusMoreMenuItem.CloudFavorite -> CoboIcons.Cloud
    StatusMoreMenuItem.ReadLater -> CoboIcons.Bookmark
    StatusMoreMenuItem.Follow -> CoboIcons.Follow
    StatusMoreMenuItem.NotInterested -> CoboIcons.Block
    StatusMoreMenuItem.LocalMute -> CoboIcons.Block
    StatusMoreMenuItem.Report -> COUIIcons.Report
    StatusMoreMenuItem.Edit -> COUIIcons.Edit
    StatusMoreMenuItem.Delete -> COUIIcons.Delete
}

/** C31: 「设置 → 微博浏览 → 卡片与正文 → 自定义微博菜单」页面（也可由微博菜单底部「自定义」直达）。 */
@Composable
fun StatusMoreMenuSettingsScreen(nav: NavState) {
    val hiddenItems = App.settings.hiddenStatusMoreMenuItems
    val savedOrder = App.settings.statusMoreMenuOrder
    val visibleSavedOrder = remember(savedOrder, hiddenItems) {
        StatusMoreMenuItem.normalizeOrder(savedOrder).filter { it !in hiddenItems }
    }
    var previewVisibleOrder by remember(visibleSavedOrder) { mutableStateOf(visibleSavedOrder) }
    var draggingAny by remember { mutableStateOf(false) }

    val total = StatusMoreMenuItem.entries.size

    val resetMenu = {
        App.settings.resetStatusMoreMenuItems()
        previewVisibleOrder = StatusMoreMenuItem.DefaultOrder
        App.toast("已恢复默认微博菜单")
    }

    OptionOrderPageScaffold(
        nav = nav,
        title = "自定义微博菜单",
        ownerKey = "status_more_menu_settings",
        onReset = resetMenu,
        draggingAny = draggingAny,
        previewTitle = "效果预览",
        previewContent = {
            StatusMoreMenuPreviewContent(visibleItems = previewVisibleOrder)
        },
        optionsTitle = "选项与开关（已显示 ${previewVisibleOrder.size}/$total）",
        optionsContent = {
            val allItems = StatusMoreMenuItem.entries
            allItems.forEachIndexed { idx, item ->
                val visible = item !in hiddenItems
                val isAlert = item == StatusMoreMenuItem.Report || item == StatusMoreMenuItem.Delete
                SwitchPreference(
                    checked = visible,
                    onCheckedChange = { show ->
                        val nextHidden = if (show) hiddenItems - item else hiddenItems + item
                        App.settings.applyHiddenStatusMoreMenuItems(nextHidden)
                    },
                    title = item.label,
                    summary = item.summary,
                    startAction = {
                        Icon(
                            imageVector = statusMoreMenuItemIcon(item),
                            contentDescription = null,
                            tint = when {
                                !visible -> COUITheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.45f)
                                isAlert -> COUITheme.colorScheme.error
                                else -> COUITheme.colorScheme.primary
                            },
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    modifier = Modifier.testTag("status_menu_item_${item.key}"),
                    cardListPosition = cardListPositionOf(idx, allItems.size),
                )
            }
        },
        orderTitle = "排序项（长按拖动）",
        orderContent = {
            DraggableOrderCard(
                items = visibleSavedOrder,
                emptyText = "已隐藏全部普通操作项，仅保留底部「自定义」入口；在下方开启后可长按拖动排序",
                onPreviewChange = { previewVisibleOrder = it },
                onCommit = { reorderedVisible ->
                    previewVisibleOrder = reorderedVisible
                    val merged = reorderedVisible + savedOrder.filter { it in hiddenItems }
                    App.settings.applyStatusMoreMenuOrder(merged)
                },
                onDraggingChange = { draggingAny = it },
            ) { index, item, isDragging ->
                val isAlert = item == StatusMoreMenuItem.Report || item == StatusMoreMenuItem.Delete
                DraggableOrderRowContent(
                    icon = statusMoreMenuItemIcon(item),
                    title = item.label,
                    subtitle = "菜单第 ${index + 1} 位",
                    isDragging = isDragging,
                    canRemove = true,
                    removeDescription = "隐藏操作项",
                    removeTestTag = "status_menu_remove_${item.key}",
                    alertTint = isAlert,
                    onRemove = {
                        App.settings.applyHiddenStatusMoreMenuItems(hiddenItems + item)
                    },
                )
            }
        },
    )
}

@Composable
private fun StatusMoreMenuPreviewContent(visibleItems: List<StatusMoreMenuItem>) {
    val scheme = COUITheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    val previewLimit = 6
    val shownItems = if (expanded || visibleItems.size <= previewLimit) visibleItems else visibleItems.take(previewLimit)
    val hiddenPreviewCount = (visibleItems.size - shownItems.size).coerceAtLeast(0)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .clip(RoundedCornerShape(16.dp))
                .background(scheme.surfaceContainerHigh)
                .border(0.5.dp, scheme.dividerLine.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(vertical = 4.dp),
        ) {
            if (shownItems.isEmpty()) {
                Text(
                    text = "已隐藏所有普通操作项",
                    fontSize = 12.5.sp,
                    color = scheme.onSurfaceSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            } else {
                shownItems.forEach { item ->
                    val isAlert = item == StatusMoreMenuItem.Report || item == StatusMoreMenuItem.Delete
                    val tint = if (isAlert) scheme.error else scheme.onSurfaceContainer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = statusMoreMenuItemIcon(item),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = item.label,
                            fontSize = 13.5.sp,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (hiddenPreviewCount > 0 || (expanded && visibleItems.size > previewLimit)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (expanded) "收起预览" else "展开其余 $hiddenPreviewCount 项",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.primary,
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                thickness = 0.5.dp,
                color = scheme.dividerLine.copy(alpha = 0.65f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = CoboIcons.TuneOutline,
                    contentDescription = null,
                    tint = scheme.onSurfaceContainer,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "自定义",
                    fontSize = 13.5.sp,
                    color = scheme.onSurfaceContainer,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "固定",
                    fontSize = 11.sp,
                    color = scheme.onSurfaceSecondary,
                )
            }
        }

        Text(
            text = "长按微博或点右上角三点菜单按以上顺序显示，底部「自定义」入口始终保留。",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = scheme.onSurfaceSecondary,
        )
    }
}

// ---------------------------------------------------------------------------
// 4b. 自定义个人主页菜单（严格三段结构：效果预览 → 排序项 → 选项与开关）
// ---------------------------------------------------------------------------

private fun isProfileMoreMenuItemActiveInConfig(
    item: ProfileMoreMenuItem,
    foldSearchToMore: Boolean,
    foldFilterToMore: Boolean,
): Boolean = when (item) {
    ProfileMoreMenuItem.SearchProfile -> foldSearchToMore
    ProfileMoreMenuItem.FilterProfile -> foldFilterToMore
    else -> true
}

private fun isProfileMoreMenuItemForSelf(item: ProfileMoreMenuItem): Boolean = when (item) {
    ProfileMoreMenuItem.EditFollowGroup,
    ProfileMoreMenuItem.DirectMessage,
    ProfileMoreMenuItem.LocalRemark,
    ProfileMoreMenuItem.LocalMute,
    ProfileMoreMenuItem.MuteReposts,
    ProfileMoreMenuItem.Report,
    ProfileMoreMenuItem.BlockUser,
    -> false
    else -> true
}

private fun isProfileMoreMenuItemForOther(item: ProfileMoreMenuItem): Boolean = when (item) {
    ProfileMoreMenuItem.Settings,
    ProfileMoreMenuItem.EditProfile,
    ProfileMoreMenuItem.WebEditProfile,
    -> false
    else -> true
}

private fun profileMoreMenuItemScopeTag(item: ProfileMoreMenuItem): String? = when (item) {
    ProfileMoreMenuItem.SearchProfile,
    ProfileMoreMenuItem.FilterProfile,
    -> "顶栏收纳"
    ProfileMoreMenuItem.Settings,
    ProfileMoreMenuItem.EditProfile,
    ProfileMoreMenuItem.WebEditProfile,
    -> "仅我的主页"
    ProfileMoreMenuItem.EditFollowGroup,
    ProfileMoreMenuItem.DirectMessage,
    ProfileMoreMenuItem.LocalRemark,
    ProfileMoreMenuItem.LocalMute,
    ProfileMoreMenuItem.MuteReposts,
    ProfileMoreMenuItem.Report,
    ProfileMoreMenuItem.BlockUser,
    -> "仅他人主页"
    else -> null
}

internal fun formatProfileMoreMenuSummary(): String {
    val foldSearch = App.settings.profileFoldSearchToMore
    val foldFilter = App.settings.profileFoldFilterToMore
    val activeAll = ProfileMoreMenuItem.entries.filter {
        isProfileMoreMenuItemActiveInConfig(it, foldSearch, foldFilter)
    }
    val total = activeAll.size
    val hidden = activeAll.count { it in App.settings.hiddenProfileMoreMenuItems }
    val visible = (total - hidden).coerceAtLeast(0)
    return when {
        hidden > 0 -> "已显示 $visible/$total 项"
        App.settings.profileMoreMenuOrder != ProfileMoreMenuItem.DefaultOrder -> "已调整顺序（$total 项）"
        else -> "全部显示（$total 项）"
    }
}

internal fun profileMoreMenuItemIcon(
    item: ProfileMoreMenuItem,
    selected: Boolean = false,
): ImageVector = when (item) {
    ProfileMoreMenuItem.SearchProfile -> COUIIcons.Search
    ProfileMoreMenuItem.FilterProfile -> COUIIcons.Filter
    ProfileMoreMenuItem.SpecialFollow -> if (selected) CoboIcons.StarFill else CoboIcons.Star
    ProfileMoreMenuItem.SecretFollow -> COUIIcons.Hide
    ProfileMoreMenuItem.LocalFollow -> CoboIcons.Follow
    ProfileMoreMenuItem.EditFollowGroup -> COUIIcons.Folder
    ProfileMoreMenuItem.Settings -> COUIIcons.Settings
    ProfileMoreMenuItem.EditProfile -> COUIIcons.Edit
    ProfileMoreMenuItem.WebEditProfile -> CoboIcons.Globe
    ProfileMoreMenuItem.DirectMessage -> CoboIcons.MessagesOutline
    ProfileMoreMenuItem.BasicInfo -> COUIIcons.Info
    ProfileMoreMenuItem.LocalRemark -> COUIIcons.Rename
    ProfileMoreMenuItem.CopyLink -> COUIIcons.Link
    ProfileMoreMenuItem.QrCode -> COUIIcons.Scan
    ProfileMoreMenuItem.CopyDiagLog -> COUIIcons.Notes
    ProfileMoreMenuItem.LocalMute -> COUIIcons.VolumeOff
    ProfileMoreMenuItem.MuteReposts -> CoboIcons.Block
    ProfileMoreMenuItem.Report -> COUIIcons.Report
    ProfileMoreMenuItem.BlockUser -> COUIIcons.Blocklist
}

/** C31: 「设置 → 外观 → 个人主页头部样式 → 自定义「更多」菜单」（也可由个人主页三点菜单底部「自定义」直达）。 */
@Composable
fun ProfileMoreMenuSettingsScreen(nav: NavState) {
    val hiddenItems = App.settings.hiddenProfileMoreMenuItems
    val savedOrder = App.settings.profileMoreMenuOrder
    val foldSearch = App.settings.profileFoldSearchToMore
    val foldFilter = App.settings.profileFoldFilterToMore
    val activeAllItems = remember(foldSearch, foldFilter) {
        ProfileMoreMenuItem.entries.filter {
            isProfileMoreMenuItemActiveInConfig(it, foldSearch, foldFilter)
        }
    }
    val visibleSavedOrder = remember(savedOrder, hiddenItems, foldSearch, foldFilter) {
        ProfileMoreMenuItem.normalizeOrder(savedOrder).filter {
            isProfileMoreMenuItemActiveInConfig(it, foldSearch, foldFilter) && it !in hiddenItems
        }
    }
    var previewVisibleOrder by remember(visibleSavedOrder) { mutableStateOf(visibleSavedOrder) }
    var draggingAny by remember { mutableStateOf(false) }

    val total = activeAllItems.size

    val resetMenu = {
        App.settings.resetProfileMoreMenuItems()
        previewVisibleOrder = ProfileMoreMenuItem.DefaultOrder.filter {
            isProfileMoreMenuItemActiveInConfig(it, foldSearch, foldFilter)
        }
        App.toast("已恢复默认个人主页菜单")
    }

    OptionOrderPageScaffold(
        nav = nav,
        title = "自定义个人主页菜单",
        ownerKey = "profile_more_menu_settings",
        onReset = resetMenu,
        draggingAny = draggingAny,
        rootModifier = Modifier.testTag("profile_more_menu_settings_screen"),
        previewTitle = "效果预览",
        previewContent = {
            ProfileMoreMenuPreviewContent(visibleItems = previewVisibleOrder)
        },
        optionsTitle = "选项与开关（已显示 ${previewVisibleOrder.size}/$total）",
        optionsContent = {
            val commonItems = activeAllItems.filter {
                isProfileMoreMenuItemForOther(it) && isProfileMoreMenuItemForSelf(it)
            }
            val otherOnlyItems = activeAllItems.filter {
                isProfileMoreMenuItemForOther(it) && !isProfileMoreMenuItemForSelf(it)
            }
            val selfOnlyItems = activeAllItems.filter {
                isProfileMoreMenuItemForSelf(it) && !isProfileMoreMenuItemForOther(it)
            }
            val sections = listOf(
                "通用操作" to commonItems,
                "他人主页专属" to otherOnlyItems,
                "我的主页专属" to selfOnlyItems,
            ).filter { it.second.isNotEmpty() }
            sections.forEachIndexed { sectionIdx, (sectionTitle, sectionItems) ->
                OptionCardGroupLabel(text = sectionTitle, showTopDivider = sectionIdx > 0)
                sectionItems.forEachIndexed { idx, item ->
                    val visible = item !in hiddenItems
                    SwitchPreference(
                        checked = visible,
                        onCheckedChange = { show ->
                            val nextHidden = if (show) hiddenItems - item else hiddenItems + item
                            App.settings.applyHiddenProfileMoreMenuItems(nextHidden)
                        },
                        title = item.label,
                        summary = item.summary,
                        startAction = {
                            Icon(
                                imageVector = profileMoreMenuItemIcon(item),
                                contentDescription = null,
                                tint = when {
                                    !visible -> COUITheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.45f)
                                    item.isAlert -> COUITheme.colorScheme.error
                                    else -> COUITheme.colorScheme.primary
                                },
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        modifier = Modifier.testTag("profile_menu_item_${item.key}"),
                        cardListPosition = cardListPositionOf(idx, sectionItems.size),
                    )
                }
            }
        },
        orderTitle = "排序项（长按拖动）",
        orderContent = {
            DraggableOrderCard(
                items = visibleSavedOrder,
                emptyText = "已隐藏全部普通操作项，仅保留底部「自定义」入口；在下方开启后可长按拖动排序",
                onPreviewChange = { previewVisibleOrder = it },
                onCommit = { reorderedVisible ->
                    previewVisibleOrder = reorderedVisible
                    val reorderedSet = reorderedVisible.toSet()
                    val merged = reorderedVisible + savedOrder.filter { it !in reorderedSet }
                    App.settings.applyProfileMoreMenuOrder(merged)
                },
                onDraggingChange = { draggingAny = it },
            ) { index, item, isDragging ->
                val scopeTag = profileMoreMenuItemScopeTag(item)
                DraggableOrderRowContent(
                    icon = profileMoreMenuItemIcon(item),
                    title = item.label,
                    subtitle = if (scopeTag != null) "菜单第 ${index + 1} 位 · $scopeTag" else "菜单第 ${index + 1} 位",
                    isDragging = isDragging,
                    canRemove = true,
                    removeDescription = "隐藏操作项",
                    removeTestTag = "profile_menu_remove_${item.key}",
                    alertTint = item.isAlert,
                    onRemove = {
                        App.settings.applyHiddenProfileMoreMenuItems(hiddenItems + item)
                    },
                )
            }
        },
    )
}

@Composable
private fun ProfileMoreMenuPreviewContent(visibleItems: List<ProfileMoreMenuItem>) {
    val scheme = COUITheme.colorScheme
    var previewSelf by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val scopedItems = remember(visibleItems, previewSelf) {
        visibleItems.filter {
            if (previewSelf) isProfileMoreMenuItemForSelf(it) else isProfileMoreMenuItemForOther(it)
        }
    }
    val previewLimit = 6
    val shownItems = if (expanded || scopedItems.size <= previewLimit) scopedItems else scopedItems.take(previewLimit)
    val hiddenPreviewCount = (scopedItems.size - shownItems.size).coerceAtLeast(0)

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TabRowWithContour(
            tabs = listOf("他人主页", "我的主页"),
            selectedTabIndex = if (previewSelf) 1 else 0,
            onTabSelected = { previewSelf = it == 1 },
            modifier = Modifier.fillMaxWidth(0.72f),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .clip(RoundedCornerShape(16.dp))
                .background(scheme.surfaceContainerHigh)
                .border(0.5.dp, scheme.dividerLine.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .padding(vertical = 4.dp),
        ) {
            if (shownItems.isEmpty()) {
                Text(
                    text = "已隐藏所有普通操作项",
                    fontSize = 12.5.sp,
                    color = scheme.onSurfaceSecondary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            } else {
                shownItems.forEach { item ->
                    val tint = if (item.isAlert) scheme.error else scheme.onSurfaceContainer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = profileMoreMenuItemIcon(item),
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = item.label,
                            fontSize = 13.5.sp,
                            color = tint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (item == ProfileMoreMenuItem.FilterProfile) {
                            Text(
                                text = "›",
                                fontSize = 14.sp,
                                color = scheme.onSurfaceSecondary,
                            )
                        }
                    }
                }
            }

            if (hiddenPreviewCount > 0 || (expanded && scopedItems.size > previewLimit)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { expanded = !expanded }
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (expanded) "收起预览" else "展开其余 $hiddenPreviewCount 项",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.primary,
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                thickness = 0.5.dp,
                color = scheme.dividerLine.copy(alpha = 0.65f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = CoboIcons.TuneOutline,
                    contentDescription = null,
                    tint = scheme.onSurfaceContainer,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "自定义",
                    fontSize = 13.5.sp,
                    color = scheme.onSurfaceContainer,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = "固定",
                    fontSize = 11.sp,
                    color = scheme.onSurfaceSecondary,
                )
            }
        }

        Text(
            text = "个人主页右上角三点菜单按以上顺序与图标显示，底部「自定义」入口始终保留。",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = scheme.onSurfaceSecondary,
        )
    }
}

// ---------------------------------------------------------------------------
// 5. 热搜榜单（严格三段结构：效果预览 → 排序项 → 选项与开关）
// ---------------------------------------------------------------------------

private fun hotBoardTabIcon(tab: HotBoardTab): ImageVector =
    if (tab.isVertical) CoboIcons.Topic else CoboIcons.HotFlame

/** C31: 「设置 → 微博浏览 → 搜索与热搜 → 搜索页热搜榜单」页面。 */
@Composable
internal fun HotBoardsSettingsScreen(nav: NavState) {
    val scope = rememberCoroutineScope()
    val addVertical = App.settings.addVerticalHotBoards
    val enabledTabs = App.settings.hotBoardTabs
    var previewTabs by remember(enabledTabs) { mutableStateOf(enabledTabs) }
    var draggingAny by remember { mutableStateOf(false) }

    var discoveredVertical by remember { mutableStateOf(App.repo.cachedVerticalHotBoardOptions()) }
    var verticalLoading by remember { mutableStateOf(false) }
    var verticalError by remember { mutableStateOf<String?>(null) }

    fun reloadVertical(force: Boolean) {
        scope.launch {
            verticalLoading = true
            verticalError = null
            runCatching { App.repo.fetchVerticalHotBoardOptions(force = force) }
                .onSuccess { options -> discoveredVertical = options }
                .onFailure { err ->
                    verticalError = err.message?.takeIf { it.isNotBlank() } ?: "拉取失败"
                }
            verticalLoading = false
        }
    }

    LaunchedEffect(addVertical) {
        if (!addVertical) return@LaunchedEffect
        if (discoveredVertical.isNotEmpty()) return@LaunchedEffect
        reloadVertical(force = false)
    }

    val allVerticalTabs = remember(discoveredVertical, enabledTabs) {
        val byKey = LinkedHashMap<String, HotBoardTab.Vertical>()
        discoveredVertical.forEach { byKey[it.key] = HotBoardTab.Vertical(it.key) }
        enabledTabs.filterIsInstance<HotBoardTab.Vertical>().forEach { tab ->
            if (tab.key !in byKey) byKey[tab.key] = tab
        }
        byKey.values.toList()
    }
    val addedVerticalCount = remember(previewTabs) { previewTabs.count { it.isVertical } }
    val switchSummary = when {
        !addVertical -> "开启后自动拉取电影、剧集、动漫、品牌等垂类分榜，可在下方开启并在上方自由排序"
        verticalLoading && allVerticalTabs.isEmpty() -> "正在自动拉取可用垂类榜…"
        verticalError != null && allVerticalTabs.isEmpty() -> "自动拉取失败（$verticalError），可在下方重试"
        allVerticalTabs.isNotEmpty() -> "已自动拉取 ${allVerticalTabs.size} 个垂类榜 · 已添加 $addedVerticalCount 个"
        else -> "暂未发现可用垂类榜，可点下方重新拉取"
    }

    val resetHotBoards = {
        App.settings.resetHotBoards()
        previewTabs = HotBoardTab.DefaultTabs
        App.toast("已恢复默认热搜榜单")
    }

    OptionOrderPageScaffold(
        nav = nav,
        title = "热搜榜单",
        ownerKey = "hot_boards_settings",
        onReset = resetHotBoards,
        draggingAny = draggingAny,
        rootModifier = Modifier.testTag("hot_boards_settings_screen"),
        previewTitle = "效果预览",
        previewContent = {
            HotBoardsPreviewContent(tabs = previewTabs)
        },
        orderTitle = "排序项（长按拖动）",
        orderContent = {
            DraggableOrderCard(
                items = enabledTabs,
                emptyText = "暂未开启任何热搜榜单，搜索页热搜区块已隐藏；在下方开启后可在此长按拖动排序",
                onPreviewChange = { previewTabs = it },
                onCommit = {
                    previewTabs = it
                    App.settings.applyHotBoardTabs(it)
                },
                onDraggingChange = { draggingAny = it },
            ) { index, tab, isDragging ->
                val kindCaption = if (tab.isVertical) "垂类分榜" else "常规榜单"
                DraggableOrderRowContent(
                    icon = hotBoardTabIcon(tab),
                    title = tab.label,
                    subtitle = "第 ${index + 1} 位 · $kindCaption",
                    isDragging = isDragging,
                    canRemove = true,
                    removeDescription = "移出热搜榜单",
                    removeTestTag = "hot_board_remove_${tab.storageKey}",
                    onRemove = {
                        val next = enabledTabs.filter { it != tab }
                        previewTabs = next
                        App.settings.applyHotBoardTabs(next)
                    },
                )
            }
        },
        optionsTitle = "选项与开关（已选 ${previewTabs.size} 项）",
        optionsContent = {
            OptionCardGroupLabel(text = "常规榜单", showTopDivider = false)
            val standards = HotBoardTab.AllStandardTabs
            standards.forEachIndexed { idx, tab ->
                val selected = tab in enabledTabs
                SwitchPreference(
                    checked = selected,
                    onCheckedChange = { enable ->
                        val next = if (enable) {
                            if (tab in enabledTabs) enabledTabs else enabledTabs + tab
                        } else {
                            enabledTabs.filter { it != tab }
                        }
                        previewTabs = next
                        App.settings.applyHotBoardTabs(next)
                    },
                    title = tab.label,
                    summary = if (selected) "显示在热搜标签栏" else "已隐藏",
                    startAction = {
                        Icon(
                            imageVector = hotBoardTabIcon(tab),
                            contentDescription = null,
                            tint = if (selected) COUITheme.colorScheme.primary else COUITheme.colorScheme.onSurfaceSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    modifier = Modifier.testTag("hot_board_option_${tab.storageKey}"),
                    cardListPosition = cardListPositionOf(idx, standards.size),
                )
            }

            OptionCardGroupLabel(text = "垂类榜", showTopDivider = true)
            SwitchPreference(
                checked = addVertical,
                onCheckedChange = { App.settings.applyAddVerticalHotBoards(it) },
                title = "添加垂类榜",
                summary = switchSummary,
                modifier = Modifier.testTag("hot_boards_add_vertical_switch"),
                cardListPosition = cardListPositionOf(0, 1),
            )

            if (addVertical) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 4.dp)
                        .testTag("hot_boards_vertical_divider"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (allVerticalTabs.isNotEmpty()) {
                            "可用垂类分榜（共 ${allVerticalTabs.size} 项）"
                        } else {
                            "可用垂类分榜"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (verticalLoading) "拉取中…" else "重新拉取",
                        fontSize = 12.sp,
                        color = COUITheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = !verticalLoading) { reloadVertical(force = true) }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                if (allVerticalTabs.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val statusText = when {
                            verticalLoading -> "正在自动拉取可用垂类榜…"
                            verticalError != null -> "垂类榜拉取失败（$verticalError）"
                            else -> "暂未获取到可用垂类榜"
                        }
                        Text(
                            text = statusText,
                            fontSize = 13.sp,
                            color = COUITheme.colorScheme.onSurfaceSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        if (!verticalLoading) {
                            Text(
                                text = "重试",
                                fontSize = 13.sp,
                                color = COUITheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { reloadVertical(force = true) }
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                } else {
                    allVerticalTabs.forEachIndexed { idx, tab ->
                        val selected = tab in enabledTabs
                        SwitchPreference(
                            checked = selected,
                            onCheckedChange = { enable ->
                                val next = if (enable) {
                                    if (tab in enabledTabs) enabledTabs else enabledTabs + tab
                                } else {
                                    enabledTabs.filter { it != tab }
                                }
                                previewTabs = next
                                App.settings.applyHotBoardTabs(next)
                            },
                            title = tab.label,
                            summary = if (selected) "已加入上方排序列表" else "垂类分榜",
                            startAction = {
                                Icon(
                                    imageVector = hotBoardTabIcon(tab),
                                    contentDescription = null,
                                    tint = if (selected) COUITheme.colorScheme.primary else COUITheme.colorScheme.onSurfaceSecondary,
                                    modifier = Modifier.size(20.dp),
                                )
                            },
                            modifier = Modifier.testTag("hot_board_option_${tab.storageKey}"),
                            cardListPosition = cardListPositionOf(idx, allVerticalTabs.size),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun HotBoardsPreviewContent(tabs: List<HotBoardTab>) {
    val scheme = COUITheme.colorScheme
    val scrollState = rememberScrollState()
    val verticalCount = tabs.count { it.isVertical }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (tabs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.surfaceContainerHigh)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "热搜标签栏已隐藏",
                    fontSize = 13.sp,
                    color = scheme.onSurfaceSecondary,
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.surfaceContainerHigh)
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val selected = idx == 0
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) scheme.primary.copy(alpha = 0.14f) else Color.Transparent)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tab.label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) scheme.primary else scheme.onSurfaceSecondary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        val hint = if (tabs.isEmpty()) {
            "关闭所有榜单后，搜索页将不展示热搜榜单区域。"
        } else {
            val extra = if (verticalCount > 0) "（含 $verticalCount 个垂类榜）" else ""
            "共 ${tabs.size} 个榜单$extra，按从左到右顺序展示在搜索页热搜标签栏。"
        }
        Text(
            text = hint,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = scheme.onSurfaceSecondary,
        )
    }
}
