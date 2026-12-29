package com.cobo.app.screen

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.cobo.app.App
import com.cobo.app.data.ProfileHeaderStyle
import com.cobo.app.data.User
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.Route
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.fmtCount
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.components.performToggleFeedback
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.isDarkTheme
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberTopBarOverscrollTracker
import com.cobo.app.ui.topBarOverscroll
import com.cobo.app.ui.wallpaperCardColors
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Ok
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.launch
import coil3.compose.AsyncImage

/** 个人主页头部样式切换页：使用 COUI `TabRowWithContour` 配合 `HorizontalPager` 左右滑动切换「常规博主」与「我的主页」头部样式。 */
@Composable
fun ProfileHeaderStyleScreen(nav: NavState) {
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val tabRowHeight = TabRowDefaults.TabRowWithContourHeight
    val tabsTopGap = 6.dp
    val tabsBottomGap = 8.dp
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val normalListState = rememberLazyListState()
    val selfListState = rememberLazyListState()
    val activeListState = if (pagerState.currentPage == 1) selfListState else normalListState
    val topBarOverscroll = rememberTopBarOverscrollTracker(activeListState)
    BindScrollToTop(activeListState)

    val haptic = LocalHapticFeedback.current
    val showSelfEditButton = App.settings.showSelfEditProfileButton
    val coverCarouselEnabled = App.settings.profileCoverCarousel
    val foldSearchToMore = App.settings.profileFoldSearchToMore
    val foldFilterToMore = App.settings.profileFoldFilterToMore
    val topBarAvatarCapsule = App.settings.profileTopBarAvatarCapsule
    var selfProfile by remember { mutableStateOf<User?>(null) }
    var bloggerProfile by remember { mutableStateOf<User?>(null) }
    val selfUid = App.repo.session?.uid.orEmpty()
    LaunchedEffect(selfUid) {
        if (selfUid.isNotBlank()) {
            selfProfile = runCatching { App.repo.profile(selfUid) }.getOrNull()
        }
    }
    LaunchedEffect(Unit) {
        bloggerProfile = runCatching { App.repo.profile(CommentRobertUid) }.getOrNull()
    }
    val selfInfo = remember(selfProfile) {
        selfProfile?.toMockProfile(actionLabel = "编辑资料") ?: MockProfile(
            name = "我的主页",
            avatar = "",
            cover = "",
            bio = "",
            verifiedReason = "",
            statuses = 0,
            friends = 0,
            followers = 0,
            actionLabel = "编辑资料",
        )
    }
    val bloggerInfo = remember(bloggerProfile) {
        bloggerProfile?.toMockProfile(actionLabel = "已关注") ?: MockProfile(
            name = "评论罗伯特",
            avatar = "",
            cover = "",
            bio = "微博官方认证AI机器人",
            verifiedReason = "互联网科技博主",
            statuses = 145,
            friends = 20,
            followers = 2039225,
            actionLabel = "已关注",
        )
    }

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
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                val isSelfPage = page == 1
                val pageListState: LazyListState = if (isSelfPage) selfListState else normalListState
                val pageSelectedStyle = if (isSelfPage) {
                    App.settings.selfProfileHeaderStyle
                } else {
                    App.settings.profileHeaderStyle
                }
                val pageProfile = if (isSelfPage) selfInfo else bloggerInfo
                val pageShowAction = !isSelfPage || showSelfEditButton
                LazyColumn(
                    state = pageListState,
                    modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                    contentPadding = PaddingValues(
                        start = 12.dp,
                        top = glassBarContentTop(topBarHeight + tabsTopGap + tabRowHeight + tabsBottomGap, 8.dp),
                        end = 12.dp,
                        bottom = 28.dp + navBottomPadding(),
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        SmallTitle("当前效果预览")
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = CardDefaults.GroupCornerRadius,
                            insideMargin = PaddingValues(12.dp),
                            colors = wallpaperCardColors(),
                            weight = CardDefaults.GroupWeight,
                        ) {
                            ProfileHeaderMockup(
                                style = pageSelectedStyle,
                                profile = pageProfile,
                                showAction = pageShowAction,
                                showDirectMessage = !isSelfPage && pageShowAction,
                                compact = false,
                                topBarRightCount = 1 + (if (!foldSearchToMore) 1 else 0) + (if (!foldFilterToMore) 1 else 0),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    if (isSelfPage) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = CardDefaults.GroupCornerRadius,
                                insideMargin = PaddingValues(0.dp),
                                colors = wallpaperCardColors(),
                                weight = CardDefaults.GroupWeight,
                            ) {
                                SwitchPreference(
                                    title = "显示「编辑资料」按钮",
                                    summary = "关闭后仍可在右上角菜单中编辑资料",
                                    checked = showSelfEditButton,
                                    onCheckedChange = { App.settings.applyShowSelfEditProfileButton(it) },
                                    modifier = Modifier.testTag("toggle_self_edit_profile_button"),
                                )
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = CardDefaults.GroupCornerRadius,
                            insideMargin = PaddingValues(0.dp),
                            colors = wallpaperCardColors(),
                            weight = CardDefaults.GroupWeight,
                        ) {
                            SwitchPreference(
                                title = "多封面自动轮播",
                                summary = "个人主页及博主主页有多张封面时自动切换，关闭后仅手动滑动；需客户端登录，网页登录下可能仅返回 1 张封面",
                                checked = coverCarouselEnabled,
                                onCheckedChange = { App.settings.applyProfileCoverCarousel(it) },
                                modifier = Modifier.testTag("toggle_profile_cover_carousel"),
                            )
                        }
                    }

                    item {
                        SmallTitle("顶栏与标题")
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = CardDefaults.GroupCornerRadius,
                            insideMargin = PaddingValues(0.dp),
                            colors = wallpaperCardColors(),
                            weight = CardDefaults.GroupWeight,
                        ) {
                            SwitchPreference(
                                title = "将「搜索」按钮收进「更多」",
                                summary = "隐藏主页顶栏独立的搜索按钮，并在右上角「更多」菜单中提供「搜索主页微博」入口",
                                checked = foldSearchToMore,
                                onCheckedChange = { App.settings.applyProfileFoldSearchToMore(it) },
                                modifier = Modifier.testTag("toggle_profile_fold_search_to_more"),
                            )
                            SwitchPreference(
                                title = "将「筛选」按钮收进「更多」",
                                summary = "隐藏主页顶栏独立的筛选按钮，并在右上角「更多」菜单中提供「筛选与显示」子菜单",
                                checked = foldFilterToMore,
                                onCheckedChange = { App.settings.applyProfileFoldFilterToMore(it) },
                                modifier = Modifier.testTag("toggle_profile_fold_filter_to_more"),
                            )
                            SwitchPreference(
                                title = "吸顶顶栏显示头像胶囊",
                                summary = "开启后上滑吸顶时在顶栏显示与按钮等高的头像胶囊；小屏高缩放宽度不足时自动回退为纯昵称跑马灯",
                                checked = topBarAvatarCapsule,
                                onCheckedChange = { App.settings.applyProfileTopBarAvatarCapsule(it) },
                                modifier = Modifier.testTag("toggle_profile_top_bar_avatar_capsule"),
                            )
                            ArrowPreference(
                                title = "自定义「更多」菜单",
                                summary = formatProfileMoreMenuSummary(),
                                onClick = { nav.push(Route.ProfileMoreMenuSettings) },
                                modifier = Modifier.testTag("entry_profile_more_menu_settings"),
                            )
                        }
                    }

                    item {
                        SmallTitle("选择样式")
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileHeaderStyle.entries.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Max),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    rowItems.forEach { style ->
                                        ProfileHeaderStyleOptionCard(
                                            style = style,
                                            selected = style == pageSelectedStyle,
                                            profile = pageProfile,
                                            showAction = pageShowAction,
                                            showDirectMessage = !isSelfPage && pageShowAction,
                                            onClick = {
                                                if (style != pageSelectedStyle) {
                                                    haptic.performToggleFeedback(true)
                                                    if (isSelfPage) {
                                                        App.settings.applySelfProfileHeaderStyle(style)
                                                    } else {
                                                        App.settings.applyProfileHeaderStyle(style)
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .testTag("profile_header_style_${style.key}"),
                                        )
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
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
                    ownerKey = "profile_header_style",
                    topButtons = listOf(backRailButton { nav.pop() }),
                )
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(activeListState, topBarOverscroll),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        SmallTopAppBar(
                            title = "个人主页头部样式",
                            color = Color.Transparent,
                            showDivider = false,
                            gradientGlass = false,
                            navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        )
                        TabRowWithContour(
                            tabs = listOf("常规博主", "我的主页"),
                            selectedTabIndex = pagerState.currentPage,
                            onTabSelected = { index ->
                                if (index != pagerState.currentPage) {
                                    scope.launch { pagerState.animateScrollToPage(index) }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, top = tabsTopGap, end = 12.dp, bottom = tabsBottomGap)
                                .testTag("preview_scene_tabs"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileHeaderStyleOptionCard(
    style: ProfileHeaderStyle,
    selected: Boolean,
    profile: MockProfile,
    showAction: Boolean,
    showDirectMessage: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    val isDark = isDarkTheme()
    val borderColor by animateColorAsState(
        targetValue = if (selected) scheme.primary else Color.Transparent,
        animationSpec = tween(180),
        label = "styleBorder",
    )
    val cardBg = if (isDark) Color(0xFF1A1D24) else Color.White
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(cardBg)
            .border(width = if (selected) 2.dp else 0.5.dp, color = if (selected) borderColor else scheme.dividerLine, shape = shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ProfileHeaderMockup(
            style = style,
            profile = profile,
            showAction = showAction,
            showDirectMessage = showDirectMessage,
            compact = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.weight(1f))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = style.label,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = style.summary,
                    fontSize = 10.5.sp,
                    lineHeight = 14.sp,
                    color = scheme.onSurfaceSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (selected) scheme.primary else Color.Transparent)
                    .border(
                        width = if (selected) 0.dp else 1.5.dp,
                        color = if (selected) Color.Transparent else scheme.onSurfaceSecondary.copy(alpha = 0.4f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = COUIIcons.Ok,
                        contentDescription = "已选中",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

private const val CommentRobertUid = "5762999670"

private data class MockProfile(
    val name: String,
    val avatar: String,
    val cover: String,
    val bio: String,
    val verifiedReason: String,
    val statuses: Int,
    val friends: Int,
    val followers: Int,
    val actionLabel: String,
)

private fun User.toMockProfile(actionLabel: String) = MockProfile(
    name = name,
    avatar = avatar,
    cover = covers.firstOrNull().orEmpty(),
    bio = description,
    verifiedReason = if (verified) verifiedReason else "",
    statuses = statuses,
    friends = friends,
    followers = followers,
    actionLabel = actionLabel,
)

@Composable
private fun ProfileHeaderMockup(
    style: ProfileHeaderStyle,
    profile: MockProfile,
    showAction: Boolean,
    compact: Boolean,
    showDirectMessage: Boolean = false,
    topBarRightCount: Int = if (compact) 2 else 3,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    val isDark = isDarkTheme()
    val frameShape = RoundedCornerShape(if (compact) 12.dp else 18.dp)
    val frameBg = if (isDark) Color(0xFF101218) else Color(0xFFF3F4F8)
    val ringColor = frameBg
    val coverBrush = if (isDark) {
        Brush.linearGradient(
            listOf(Color(0xFF2B2D42), Color(0xFF5D3A4D), Color(0xFF1E2D36)),
        )
    } else {
        Brush.linearGradient(
            listOf(Color(0xFFC5D5DB), Color(0xFFF2C6CE), Color(0xFFCBD8C2)),
        )
    }
    val avatarBrush = Brush.radialGradient(
        listOf(Color(0xFF4FB6FF), Color(0xFF1B5CD6), Color(0xFF0A1D4D)),
    )
    val pillBg = if (isDark) Color.White.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.88f)
    val pillBorder = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val coverPillBg = if (isDark) Color(0x8A181A20) else Color(0xCCFFFFFF)
    val segBg = if (isDark) Color(0xFF1B1F29) else Color(0xFFE7E9EF)
    val segActiveBg = if (isDark) Color(0xFF2D3342) else Color.White

    val coverHeight = when {
        compact && style == ProfileHeaderStyle.CoverAction -> 42.dp
        compact -> 34.dp
        else -> 74.dp
    }
    val isRightStacked = style == ProfileHeaderStyle.RightStacked
    val isCoverAction = style == ProfileHeaderStyle.CoverAction
    val avatarSize = when {
        compact && (isRightStacked || isCoverAction) -> 30.dp
        compact -> 27.dp
        isRightStacked || isCoverAction -> 56.dp
        style == ProfileHeaderStyle.Centered -> 54.dp
        else -> 52.dp
    }
    val avatarOverlap = when {
        isRightStacked -> 0.dp
        isCoverAction -> avatarSize / 2f
        else -> avatarSize * 0.48f
    }
    val coverPillHeight = if (compact) 12.dp else 22.dp
    val coverPillBottom = (avatarOverlap - coverPillHeight).coerceAtLeast(if (compact) 2.dp else 4.dp)
    val padH = if (compact) 6.dp else 14.dp
    val gapPxDp = if (compact) 4.dp else 10.dp
    val isCentered = style == ProfileHeaderStyle.Centered
    val displayName = profile.name
    val bio = profile.bio
    val verifiedReason = profile.verifiedReason
    val stats = listOf(
        fmtCount(profile.statuses) to "微博",
        fmtCount(profile.friends) to "关注",
        fmtCount(profile.followers) to "粉丝",
    )
    val actionLabel = profile.actionLabel

    Column(
        modifier = modifier
            .clip(frameShape)
            .background(frameBg)
            .border(0.5.dp, scheme.dividerLine, frameShape),
    ) {
        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                Box(
                    modifier = Modifier
                        .layoutId("cover")
                        .background(coverBrush),
                ) {
                    if (profile.cover.isNotBlank()) {
                        AsyncImage(
                            model = profile.cover,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    // 封面顶栏示意圆钮
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(horizontal = padH, vertical = if (compact) 6.dp else 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(if (compact) 11.dp else 20.dp)
                                .clip(CircleShape)
                                .background(coverPillBg),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp)) {
                            repeat(topBarRightCount.coerceIn(1, 3)) {
                                Box(
                                    Modifier
                                        .size(if (compact) 11.dp else 20.dp)
                                        .clip(CircleShape)
                                        .background(coverPillBg),
                                )
                            }
                        }
                    }
                    // 封面底部圆角衔接示意（与真实主页连续圆角一致）
                    val mockArchHeight = if (compact) 7.dp else 13.dp
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(mockArchHeight)
                            .clip(
                                RoundedCornerShape(
                                    topStart = mockArchHeight,
                                    topEnd = mockArchHeight,
                                ),
                            )
                            .background(frameBg),
                    )
                    if (style == ProfileHeaderStyle.CoverAction && showAction) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(
                                    end = if (compact) 6.dp else 12.dp,
                                    bottom = coverPillBottom + mockArchHeight / 2,
                                ),
                            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (showDirectMessage) {
                                MockDirectMessageCircle(
                                    size = coverPillHeight,
                                    compact = compact,
                                    pillBg = coverPillBg,
                                    pillBorder = pillBorder,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .height(coverPillHeight)
                                    .clip(CircleShape)
                                    .background(coverPillBg)
                                    .border(0.5.dp, pillBorder, CircleShape)
                                    .padding(horizontal = if (compact) 6.dp else 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = actionLabel,
                                    fontSize = if (compact) 7.sp else 10.5.sp,
                                    lineHeight = if (compact) 8.sp else 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .layoutId("avatar")
                        .size(avatarSize)
                        .clip(CircleShape)
                        .background(ringColor)
                        .padding(if (compact) 2.dp else 3.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(avatarBrush),
                    )
                    if (profile.avatar.isNotBlank()) {
                        AsyncImage(
                            model = profile.avatar,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                        )
                    }
                }
                if (!isCentered) {
                    Box(Modifier.layoutId("right")) {
                        when (style) {
                            ProfileHeaderStyle.RightSingleRow -> {
                                if (showAction) {
                                    MockRightSingleRow(
                                        stats = stats,
                                        compact = compact,
                                        pillBg = pillBg,
                                        pillBorder = pillBorder,
                                        actionLabel = actionLabel,
                                    )
                                } else {
                                    MockStatRow(
                                        stats = stats,
                                        compact = compact,
                                        centered = true,
                                        spacedEvenly = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            ProfileHeaderStyle.RightStacked -> {
                                val stackedMinGap = if (compact) 2.dp else 4.dp
                                val stackedArrangement = remember(stackedMinGap) {
                                    object : Arrangement.Vertical {
                                        override val spacing: Dp = stackedMinGap
                                        override fun Density.arrange(totalSize: Int, sizes: IntArray, outPositions: IntArray) {
                                            if (sizes.isEmpty()) return
                                            if (sizes.size == 1) {
                                                outPositions[0] = (totalSize - sizes[0]) / 2
                                                return
                                            }
                                            val used = sizes.sum()
                                            val gap = ((totalSize - used) / (sizes.size - 1)).coerceAtLeast(spacing.roundToPx())
                                            var y = 0
                                            sizes.forEachIndexed { index, size ->
                                                outPositions[index] = y
                                                y += size + gap
                                            }
                                        }
                                    }
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = avatarSize),
                                    verticalArrangement = if (showAction) stackedArrangement else Arrangement.Center,
                                ) {
                                    MockStatRow(
                                        stats = stats,
                                        compact = compact,
                                        centered = true,
                                        spacedEvenly = true,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    if (showAction) {
                                        val stackedBtnHeight = if (compact) 11.dp else 22.dp
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            MockFollowPill(
                                                compact = compact,
                                                pillBg = pillBg,
                                                pillBorder = pillBorder,
                                                label = actionLabel,
                                                height = stackedBtnHeight,
                                                modifier = Modifier.weight(1f),
                                            )
                                            if (showDirectMessage) {
                                                MockDirectMessageCircle(
                                                    size = stackedBtnHeight,
                                                    compact = compact,
                                                    pillBg = pillBg,
                                                    pillBorder = pillBorder,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            ProfileHeaderStyle.CoverAction -> {
                                MockStatRow(
                                    stats = stats,
                                    compact = compact,
                                    centered = true,
                                    spacedEvenly = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            ProfileHeaderStyle.Centered -> Unit
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val maxW = constraints.maxWidth
            val coverH = coverHeight.roundToPx()
            val coverP = measurables.first { it.layoutId == "cover" }.measure(Constraints.fixed(maxW, coverH))
            val avaPx = avatarSize.roundToPx()
            val overlapPx = avatarOverlap.roundToPx()
            val avaP = measurables.first { it.layoutId == "avatar" }.measure(Constraints.fixed(avaPx, avaPx))
            val avaBelow = (avaPx - overlapPx).coerceAtLeast(0)
            val padPx = padH.roundToPx()
            val gapPx = gapPxDp.roundToPx()
            val vPad = when {
                isRightStacked -> if (compact) 4.dp.roundToPx() else 6.dp.roundToPx()
                isCoverAction -> 0
                compact -> 3.dp.roundToPx()
                else -> 6.dp.roundToPx()
            }
            val rightP = measurables.firstOrNull { it.layoutId == "right" }?.measure(
                Constraints(
                    minWidth = 0,
                    maxWidth = (maxW - padPx * 2 - avaPx - gapPx).coerceAtLeast(0),
                    minHeight = 0,
                    maxHeight = Constraints.Infinity,
                ),
            )
            val belowH = when {
                rightP == null -> avaBelow
                isRightStacked -> vPad + maxOf(avaPx, rightP.height) + vPad
                else -> maxOf(avaBelow, rightP.height + vPad * 2)
            }
            layout(maxW, coverH + belowH) {
                coverP.placeRelative(0, 0)
                val avaX = if (isCentered) (maxW - avaPx) / 2 else padPx
                val avaY = if (isRightStacked) {
                    coverH + vPad + ((belowH - vPad * 2 - avaPx).coerceAtLeast(0) / 2)
                } else {
                    coverH - overlapPx
                }
                avaP.placeRelative(avaX, avaY)
                if (rightP != null) {
                    val rightX = padPx + avaPx + gapPx
                    val rightY = if (isRightStacked) {
                        coverH + vPad + ((belowH - vPad * 2 - rightP.height).coerceAtLeast(0) / 2)
                    } else {
                        coverH + ((belowH - rightP.height).coerceAtLeast(0) / 2)
                    }
                    rightP.placeRelative(rightX, rightY)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = padH, vertical = if (compact) 5.dp else 8.dp),
            horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp),
        ) {
            Text(
                text = displayName,
                fontSize = if (compact) 9.sp else 15.sp,
                lineHeight = if (compact) 11.sp else 19.sp,
                fontWeight = FontWeight.Bold,
                color = scheme.onSurface,
                textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (verifiedReason.isNotBlank()) {
                Text(
                    text = "V $verifiedReason",
                    fontSize = if (compact) 5.5.sp else 10.sp,
                    lineHeight = if (compact) 7.sp else 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.primary,
                    textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (bio.isNotBlank()) {
                Text(
                    text = bio,
                    fontSize = if (compact) 6.5.sp else 11.sp,
                    lineHeight = if (compact) 8.5.sp else 15.sp,
                    color = scheme.onSurfaceSecondary,
                    textAlign = if (isCentered) TextAlign.Center else TextAlign.Start,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isCentered) {
                Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                MockStatRow(
                    stats = stats,
                    compact = compact,
                    centered = true,
                    spacedEvenly = false,
                    gap = if (compact) 12.dp else 24.dp,
                )
                if (showAction) {
                    Spacer(Modifier.height(if (compact) 2.dp else 4.dp))
                    val centeredBtnHeight = if (compact) 12.dp else 22.dp
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MockFollowPill(
                            compact = compact,
                            pillBg = pillBg,
                            pillBorder = pillBorder,
                            label = actionLabel,
                            height = centeredBtnHeight,
                            extraHorizontalPadding = if (compact) 10.dp else 20.dp,
                        )
                        if (showDirectMessage) {
                            MockDirectMessageCircle(
                                size = centeredBtnHeight,
                                compact = compact,
                                pillBg = pillBg,
                                pillBorder = pillBorder,
                            )
                        }
                    }
                }
            }
        }

        // 底部分段标签栏示意
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = padH)
                .padding(bottom = if (compact) 7.dp else 10.dp)
                .clip(CircleShape)
                .background(segBg)
                .padding(if (compact) 2.dp else 3.dp),
        ) {
            listOf("微博", "相册", "视频").forEachIndexed { idx, tab ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(if (idx == 0) segActiveBg else Color.Transparent)
                        .padding(vertical = if (compact) 2.dp else 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = tab,
                        fontSize = if (compact) 6.5.sp else 10.5.sp,
                        fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (idx == 0) scheme.onSurface else scheme.onSurfaceSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun MockRightSingleRow(
    stats: List<Pair<String, String>>,
    compact: Boolean,
    pillBg: Color,
    pillBorder: Color,
    actionLabel: String,
) {
    val scheme = COUITheme.colorScheme
    val numSize = if (compact) 6.sp else 12.sp
    val numLine = if (compact) 7.5.sp else 14.sp
    val lblSize = if (compact) 5.sp else 9.sp
    val lblLine = if (compact) 6.sp else 11.sp
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            stats.forEach { (num, lbl) ->
                Column(
                    modifier = Modifier.layoutId("stat"),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = num,
                        fontSize = numSize,
                        lineHeight = numLine,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                    Text(
                        text = lbl,
                        fontSize = lblSize,
                        lineHeight = lblLine,
                        color = scheme.onSurfaceSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
            Box(Modifier.layoutId("pill")) {
                MockFollowPill(
                    compact = compact,
                    pillBg = pillBg,
                    pillBorder = pillBorder,
                    label = actionLabel,
                )
            }
        },
    ) { measurables, constraints ->
        val unconstrained = Constraints(
            minWidth = 0,
            maxWidth = Constraints.Infinity,
            minHeight = 0,
            maxHeight = constraints.maxHeight,
        )
        val statPs = measurables.filter { it.layoutId == "stat" }.map { it.measure(unconstrained) }
        val pillP = measurables.first { it.layoutId == "pill" }.measure(unconstrained)
        val count = statPs.size
        val itemsW = statPs.sumOf { it.width }
        val maxStatH = statPs.maxOfOrNull { it.height } ?: 0
        val totalH = maxOf(maxStatH, pillP.height)
        val minGapPx = (if (compact) 2.dp else 4.dp).roundToPx()
        val pillGapPx = (if (compact) 2.dp else 8.dp).roundToPx()
        val minPillGapPx = (if (compact) 2.dp else 4.dp).roundToPx()
        val layoutW = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            itemsW + minGapPx * (count - 1).coerceAtLeast(0) + pillGapPx + pillP.width
        }
        val availForEven = layoutW - pillP.width - pillGapPx
        val useEven = itemsW + minGapPx * (count - 1).coerceAtLeast(0) <= availForEven
        val gapPx: Int
        val scale: Float
        val startX: Float
        if (useEven) {
            val space = ((availForEven - itemsW) / (count + 1)).coerceAtLeast(0)
            gapPx = space
            scale = 1f
            startX = space.toFloat()
        } else {
            val avail = (layoutW - pillP.width - minPillGapPx).coerceAtLeast(0)
            val minNeed = (itemsW + minGapPx * (count - 1).coerceAtLeast(0)).coerceAtLeast(1)
            gapPx = minGapPx
            scale = (avail.toFloat() / minNeed).coerceIn(0.55f, 1f)
            startX = 0f
        }
        layout(layoutW, totalH) {
            var x = startX
            statPs.forEach { p ->
                val y = (totalH - p.height) / 2
                if (scale >= 0.999f) {
                    p.placeRelative(x.roundToInt(), y)
                    x += p.width + gapPx
                } else {
                    p.placeRelativeWithLayer(x.roundToInt(), y) {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    x += (p.width + gapPx) * scale
                }
            }
            pillP.placeRelative(
                x = (layoutW - pillP.width).coerceAtLeast(0),
                y = (totalH - pillP.height) / 2,
            )
        }
    }
}

@Composable
private fun MockStatRow(
    stats: List<Pair<String, String>>,
    compact: Boolean,
    centered: Boolean,
    spacedEvenly: Boolean,
    modifier: Modifier = Modifier,
    gap: Dp = if (compact) 6.dp else 14.dp,
    numFontSize: TextUnit = if (compact) 6.sp else 12.sp,
    numLineHeight: TextUnit = if (compact) 7.5.sp else 14.sp,
    lblFontSize: TextUnit = if (compact) 5.sp else 9.sp,
    lblLineHeight: TextUnit = if (compact) 6.sp else 11.sp,
) {
    val scheme = COUITheme.colorScheme
    Row(
        modifier = modifier,
        horizontalArrangement = if (spacedEvenly) {
            Arrangement.SpaceEvenly
        } else {
            Arrangement.spacedBy(gap)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        stats.forEach { (num, lbl) ->
            Column(horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
                Text(
                    text = num,
                    fontSize = numFontSize,
                    lineHeight = numLineHeight,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
                Text(
                    text = lbl,
                    fontSize = lblFontSize,
                    lineHeight = lblLineHeight,
                    color = scheme.onSurfaceSecondary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

@Composable
private fun MockFollowPill(
    compact: Boolean,
    pillBg: Color,
    pillBorder: Color,
    label: String,
    fullWidth: Boolean = false,
    height: Dp? = null,
    extraHorizontalPadding: Dp = if (compact) 4.dp else 10.dp,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    Box(
        modifier = modifier
            .then(if (fullWidth) Modifier.fillMaxWidth() else Modifier)
            .then(if (height != null) Modifier.height(height) else Modifier)
            .clip(CircleShape)
            .background(pillBg)
            .border(0.5.dp, pillBorder, CircleShape)
            .padding(
                horizontal = extraHorizontalPadding,
                vertical = if (height != null) 0.dp else if (compact) 2.dp else 5.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = if (compact) 5.5.sp else 10.5.sp,
            lineHeight = if (compact) 6.5.sp else 12.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurface,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun MockDirectMessageCircle(
    size: Dp,
    compact: Boolean,
    pillBg: Color,
    pillBorder: Color,
) {
    val scheme = COUITheme.colorScheme
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(pillBg)
            .border(0.5.dp, pillBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = CoboIcons.MessagesOutline,
            contentDescription = null,
            tint = scheme.onSurface,
            modifier = Modifier.size(if (compact) 6.5.dp else 12.dp),
        )
    }
}
