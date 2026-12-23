package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.cobo.app.App
import com.cobo.app.data.ChatFileAttachment
import com.cobo.app.data.ChatLinkCard
import com.cobo.app.data.ChatMessage
import com.cobo.app.data.FanGroup
import com.cobo.app.data.GroupDetailInfo
import com.cobo.app.data.GroupHistoryFilter
import com.cobo.app.data.GroupMemberInfo
import com.cobo.app.data.Pic
import com.cobo.app.data.User
import com.cobo.app.data.VerifiedKind
import com.cobo.app.data.chatPlainText
import com.cobo.app.data.extractWeiboLinksFromMessage
import com.cobo.app.data.filterGroupHistoryMessages
import com.cobo.app.data.formatGroupUnixDate
import com.cobo.app.data.formatWeiboTime
import com.cobo.app.data.superTopicId
import com.cobo.app.platform.SavedChatFile
import com.cobo.app.platform.copyToClipboard
import com.cobo.app.platform.openSavedChatFile
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.CoboSearchFilterTopAppBar
import com.cobo.app.ui.LocalFeedCardAlpha
import com.cobo.app.ui.LocalLinkHandler
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.Route
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.Avatar
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.EmptyState
import com.cobo.app.ui.components.ErrorState
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.SectionTitle
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.isDarkTheme
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberTopBarOverscrollTracker
import com.cobo.app.ui.topBarOverscroll
import com.cobo.app.ui.topBarScrollPx
import com.cobo.app.ui.twoRowPagerScrollAlpha
import com.cobo.app.ui.wallpaperCardColors
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.CapsuleOutlineShape
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.ChipTabData
import io.github.suqi8.coui.kmp.basic.DividerDefaults
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.Surface
import io.github.suqi8.coui.kmp.basic.TagView
import io.github.suqi8.coui.kmp.basic.TagViewDefaults
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.InputView
import io.github.suqi8.coui.kmp.basic.InputViewDefaults
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.basic.TopAppBarSearchBar
import io.github.suqi8.coui.kmp.basic.TwoRowTopAppBarDefaults
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Community
import io.github.suqi8.coui.kmp.icon.extended.Copy
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Download
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.Info
import io.github.suqi8.coui.kmp.icon.extended.Location
import io.github.suqi8.coui.kmp.icon.extended.Notes
import io.github.suqi8.coui.kmp.icon.extended.Photos
import io.github.suqi8.coui.kmp.icon.extended.Play
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.icon.extended.Settings
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 群信息二级页面（参考原版微博）：基础信息、成员与设置、查找聊天记录及其他相关内容。 */
@Composable
fun GroupInfoScreen(
    nav: NavState,
    gid: String,
    fallbackName: String = "",
    fallbackBulletin: String = "",
    memberCountHint: Int = 0,
) {
    val scheme = COUITheme.colorScheme
    val scope = rememberCoroutineScope()
    val squircle = isSquircleEnabled()
    val me = remember { App.repo.session?.uid.orEmpty() }
    val backdrop = rememberLayerBackdrop()
    val blur = blurEffectsEnabled()
    val listState = rememberLazyListState()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val contentTop = glassBarContentTop(topBarHeight, 8.dp)
    val overscroll = rememberTopBarOverscrollTracker(listState)
    val scrollFraction = rememberListScrollFraction(listState)
    val linkHandler = LocalLinkHandler.current

    var info by remember(gid) { mutableStateOf(App.cachedGroupDetail(gid)) }
    var loading by remember(gid) { mutableStateOf(info == null) }
    var error by remember(gid) { mutableStateOf<String?>(null) }
    var myNick by remember(gid) { mutableStateOf(info?.myGroupNick.orEmpty()) }
    var affiliationUser by remember(gid) { mutableStateOf<User?>(null) }
    var relatedGroups by remember(gid) { mutableStateOf<List<FanGroup>>(emptyList()) }

    var bulletinDialogOpen by remember { mutableStateOf(false) }
    var editBulletinOpen by remember { mutableStateOf(false) }
    var settingsDialogOpen by remember { mutableStateOf(false) }
    var editNickOpen by remember { mutableStateOf(false) }
    var exitConfirmOpen by remember { mutableStateOf(false) }
    var exiting by remember { mutableStateOf(false) }
    var selectedRelatedGroup by remember { mutableStateOf<FanGroup?>(null) }

    suspend fun reload(force: Boolean = false) {
        if (info == null || force) loading = true
        error = null
        try {
            val detail = App.repo.fetchGroupDetail(gid)
            val mergedDetail = if (
                detail.linkedTopic.isBlank() &&
                !info?.linkedTopic.isNullOrBlank() &&
                detail.linkedTopicContainerId == info?.linkedTopicContainerId
            ) {
                detail.copy(linkedTopic = info!!.linkedTopic)
            } else {
                detail
            }
            info = mergedDetail
            App.cacheGroupDetail(gid, mergedDetail)
            if (mergedDetail.myGroupNick.isNotBlank()) myNick = mergedDetail.myGroupNick
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            error = t.message ?: "群信息加载失败"
        } finally {
            loading = false
        }
        val fetchedNick = runCatching { App.repo.fetchGroupMyNickname(gid) }.getOrDefault("")
        if (fetchedNick.isNotBlank()) myNick = fetchedNick
    }

    LaunchedEffect(gid) {
        reload(force = false)
    }

    val affUid = info?.affiliationUid.orEmpty()
    LaunchedEffect(affUid) {
        if (affUid.isBlank()) return@LaunchedEffect
        if (info?.affiliationName.isNullOrBlank()) {
            affiliationUser = runCatching { App.repo.profile(affUid) }.getOrNull()
        }
        relatedGroups = runCatching { App.repo.fetchProfileFanGroups(affUid) }
            .getOrDefault(emptyList())
            .filter { it.id != gid }
    }

    val rawTopicCid = info?.let { d ->
        superTopicId(d.linkedTopicContainerId)
            ?: superTopicId(d.linkedTopicUrl)
            ?: d.linkedTopicContainerId.takeIf { it.startsWith("100808") }
    }.orEmpty()
    val hasTopicTitle = !info?.linkedTopic.isNullOrBlank()
    var resolvingTopic by remember(gid, rawTopicCid) { mutableStateOf(false) }
    LaunchedEffect(gid, rawTopicCid, hasTopicTitle) {
        if (rawTopicCid.isBlank() || hasTopicTitle) {
            resolvingTopic = false
            return@LaunchedEffect
        }
        resolvingTopic = true
        try {
            val resolvedTitle = runCatching { App.repo.superTopic(rawTopicCid).info.title.trim() }
                .getOrDefault("")
                .removePrefix("#")
                .removeSuffix("#")
                .removeSuffix("[超话]")
                .trim()
            if (resolvedTitle.isNotBlank()) {
                val latest = info ?: return@LaunchedEffect
                if (latest.linkedTopic.isBlank()) {
                    val updated = latest.copy(linkedTopic = resolvedTitle)
                    info = updated
                    App.cacheGroupDetail(gid, updated)
                }
            }
        } finally {
            resolvingTopic = false
        }
    }

    val isAdminOrOwner = remember(info, me) {
        val d = info
        d != null && me.isNotBlank() && (me == d.ownerId || me in d.adminIds)
    }
    val displayTitle = info?.name?.ifBlank { fallbackName } ?: fallbackName.ifBlank { "群聊" }
    val displayNo = info?.shortNo?.ifBlank { info?.id.orEmpty() }.orEmpty().ifBlank { gid }
    val displayMemberCount = info?.memberCount?.takeIf { it > 0 } ?: memberCountHint
    val displayBulletin = info?.bulletin?.ifBlank { fallbackBulletin } ?: fallbackBulletin
    val resolvedAffName = info?.affiliationName?.ifBlank { affiliationUser?.name.orEmpty() }.orEmpty().ifBlank { affUid }

    val pageColor = pageContainerColor()
    val edge = LocalEdgeToEdge.current
    Box(
        Modifier
            .fillMaxSize()
            .background(pageSurfaceColor())
            .testTag("group_info_screen"),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blur, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(overscroll),
        ) {
            WallpaperBackdropLayer()
            BindScrollToTop(listState)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic(),
                contentPadding = PaddingValues(
                    top = contentTop + 8.dp,
                    bottom = navBottomPadding() + 28.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 顶部群概要卡片
                item(key = "header") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(16.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                Avatar(info?.avatar, 58.dp)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = displayTitle,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = scheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val countText = when {
                                        info != null && info!!.maxMemberCount > 0 ->
                                            "${info!!.memberCount}/${info!!.maxMemberCount} 人"
                                        displayMemberCount > 0 -> "$displayMemberCount 人"
                                        else -> "群聊"
                                    }
                                    Text(
                                        text = "群号 $displayNo · $countText",
                                        fontSize = 12.5.sp,
                                        color = scheme.onSurfaceSecondary,
                                    )
                                    if (info != null) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        ) {
                                            val tags = buildGroupBadges(info!!, me)
                                            tags.forEach { (label, highlight) ->
                                                TagView(
                                                    text = label,
                                                    cornerRadius = 4.dp,
                                                    colors = TagViewDefaults.tagViewColors(
                                                        containerColor = if (highlight) scheme.primary.copy(alpha = 0.14f) else scheme.surfaceContainerHigh,
                                                        contentColor = if (highlight) scheme.primary else scheme.onSurfaceSecondary,
                                                    ),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (!info?.description.isNullOrBlank()) {
                                Text(
                                    text = info!!.description,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    color = scheme.onSurface.copy(alpha = 0.88f),
                                )
                            }
                            if (loading && info == null) {
                                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    LoadingState()
                                }
                            } else if (error != null && info == null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = error!!,
                                        fontSize = 12.5.sp,
                                        color = scheme.error,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = "重试",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = scheme.primary,
                                        modifier = Modifier
                                            .clickable { scope.launch { reload(force = true) } }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // 1. 基础信息
                item(key = "basic-title") { SectionTitle("基础信息") }
                item(key = "basic-card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        val basicRows = buildList {
                            add("no")
                            if (affUid.isNotBlank()) add("aff")
                            add("topic")
                            if (!info?.createTime.isNullOrBlank()) add("created")
                        }
                        basicRows.forEachIndexed { idx, rowKey ->
                            val pos = listPositionOf(idx, basicRows.size)
                            when (rowKey) {
                                "no" -> ArrowPreference(
                                    title = "群号",
                                    summary = if (info?.shortNo.orEmpty().isNotBlank() && info?.shortNo != gid) {
                                        "$displayNo（群 ID：$gid）"
                                    } else {
                                        displayNo
                                    },
                                    statusText = "复制",
                                    cardListPosition = pos,
                                    modifier = Modifier.testTag("group_info_copy_no"),
                                    onClick = {
                                        copyToClipboard(displayNo, "群号")
                                        App.toast("已复制群号 $displayNo")
                                    },
                                )
                                "aff" -> ArrowPreference(
                                    title = "关联博主",
                                    summary = resolvedAffName,
                                    statusText = "查看主页",
                                    cardListPosition = pos,
                                    onClick = { nav.push(Route.Profile(affUid)) },
                                )
                                "topic" -> {
                                    val detail = info
                                    val hasTopic = !detail?.linkedTopic.isNullOrBlank() ||
                                        !detail?.linkedTopicContainerId.isNullOrBlank() ||
                                        !detail?.linkedTopicUrl.isNullOrBlank()
                                    val topicSummary = when {
                                        !detail?.linkedTopic.isNullOrBlank() -> detail.linkedTopic
                                        !detail?.linkedTopicContainerId.isNullOrBlank() && resolvingTopic -> "已关联超话"
                                        !detail?.linkedTopicContainerId.isNullOrBlank() -> "已关联超话（点此前往）"
                                        else -> "暂未关联超话"
                                    }
                                    ArrowPreference(
                                        title = "关联超话",
                                        summary = topicSummary,
                                        statusText = if (hasTopic) "前往" else "",
                                        cardListPosition = pos,
                                        enabled = hasTopic,
                                        onClick = {
                                            val d = info ?: return@ArrowPreference
                                            val cid = superTopicId(d.linkedTopicContainerId)
                                                ?: superTopicId(d.linkedTopicUrl)
                                                ?: d.linkedTopicContainerId.takeIf { it.startsWith("100808") }
                                            when {
                                                !cid.isNullOrBlank() -> nav.push(
                                                    Route.SuperTopic(cid, d.linkedTopicUrl.ifBlank { "https://weibo.com/p/$cid" }),
                                                )
                                                d.linkedTopicUrl.isNotBlank() -> linkHandler(d.linkedTopicUrl)
                                                d.linkedTopic.isNotBlank() -> nav.push(Route.TopicFeed(d.linkedTopic))
                                            }
                                        },
                                    )
                                }
                                "created" -> BasicComponent(
                                    title = "建群时间",
                                    summary = formatGroupUnixDate(info!!.createTime),
                                    cardListPosition = pos,
                                )
                            }
                        }
                    }
                }

                // 成员概况
                info?.let { detail ->
                    val knownGender = detail.maleCount + detail.femaleCount
                    val genderTotal = knownGender + detail.unknownGenderCount
                    if (knownGender > 0 || detail.femaleRatioPercent != null || detail.ironFanPercent != null || detail.activeCount > 0 || detail.adminIds.isNotEmpty()) {
                        item(key = "overview-card") {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                insideMargin = PaddingValues(14.dp),
                                colors = wallpaperCardColors(),
                                weight = CardDefaults.GroupWeight,
                            ) {
                                GroupMemberOverviewContent(detail = detail, genderTotal = genderTotal, knownGender = knownGender)
                            }
                        }
                    }
                }

                // 2. 成员与设置
                item(key = "member-title") { SectionTitle("成员与设置") }
                item(key = "members-preview") {
                    val detail = info
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        nav.push(Route.GroupMembers(gid = gid, name = displayTitle, initialFilter = "all"))
                                    }
                                    .padding(horizontal = 16.dp, vertical = 13.dp)
                                    .testTag("group_info_members_entry"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "群成员",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurface,
                                )
                                Text(
                                    text = when {
                                        detail != null && detail.members.isNotEmpty() ->
                                            if (detail.membersTruncated) "已拉取 ${detail.members.size} / ${detail.memberCount} 人 ›"
                                            else "查看全部 ${detail.memberCount} 人 ›"
                                        displayMemberCount > 0 -> "$displayMemberCount 人 ›"
                                        else -> "查看 ›"
                                    },
                                    fontSize = 13.sp,
                                    color = scheme.onSurfaceSecondary,
                                )
                            }
                            if (detail != null && detail.members.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    detail.members.take(12).forEach { member ->
                                        Column(
                                            modifier = Modifier
                                                .width(56.dp)
                                                .clip(SquircleShape(10.dp, squircleEnabled = squircle))
                                                .clickable { nav.push(Route.Profile(member.id)) }
                                                .padding(vertical = 2.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Avatar(
                                                url = member.avatar,
                                                size = 42.dp,
                                                verifiedKind = verifiedKindOf(member),
                                            )
                                            if (member.role == 2 || member.role == 1) {
                                                Box(
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .background(if (member.role == 2) Color(0xFFEA580C) else scheme.primary)
                                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                                ) {
                                                    Text(
                                                        text = if (member.role == 2) "群主" else "管理",
                                                        fontSize = 8.5.sp,
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Medium,
                                                    )
                                                }
                                            }
                                            Text(
                                                text = member.displayName,
                                                fontSize = 11.sp,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                textAlign = TextAlign.Center,
                                            )
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(Modifier.padding(horizontal = DividerDefaults.CardInset))
                            ArrowPreference(
                                title = "本群昵称",
                                summary = myNick.ifBlank { "未设置，点击设置你在本群的昵称" },
                                statusText = if (myNick.isNotBlank()) myNick else "设置",
                                cardListPosition = CardListPosition.Middle,
                                modifier = Modifier.testTag("group_info_my_nick"),
                                onClick = { editNickOpen = true },
                            )
                            ArrowPreference(
                                title = "群公告",
                                summary = displayBulletin.ifBlank { "暂无群公告" },
                                statusText = if (isAdminOrOwner) "编辑" else if (displayBulletin.isNotBlank()) "查看" else "",
                                cardListPosition = CardListPosition.Middle,
                                modifier = Modifier.testTag("group_info_bulletin"),
                                onClick = {
                                    if (isAdminOrOwner) editBulletinOpen = true
                                    else if (displayBulletin.isNotBlank()) bulletinDialogOpen = true
                                    else App.toast("暂无群公告")
                                },
                            )
                            ArrowPreference(
                                title = "群成员头衔",
                                summary = if (detail != null && detail.totalMemberTitles > 0) {
                                    val topTitles = detail.titleStats.entries.take(3).joinToString("、") { "${it.key}(${it.value})" }
                                    "共 ${detail.totalMemberTitles} 人拥有头衔：$topTitles"
                                } else {
                                    "查看拥有头衔及管理身份的群成员"
                                },
                                statusText = if (detail != null && detail.totalMemberTitles > 0) "${detail.totalMemberTitles}" else "查看",
                                cardListPosition = CardListPosition.Middle,
                                modifier = Modifier.testTag("group_info_titles"),
                                onClick = {
                                    nav.push(Route.GroupMembers(gid = gid, name = displayTitle, initialFilter = "title"))
                                },
                            )
                            ArrowPreference(
                                title = "群消息提醒",
                                summary = groupNotifySummary(info?.userCustomMsgSetting.orEmpty()),
                                cardListPosition = CardListPosition.Tail,
                                modifier = Modifier.testTag("group_info_notify"),
                                onClick = {
                                    settingsDialogOpen = true
                                    if (info == null) scope.launch { reload(force = false) }
                                },
                            )
                        }
                    }
                }

                // 3. 查找聊天记录
                item(key = "history-title") { SectionTitle("查找聊天记录") }
                item(key = "history-card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        Column {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                GroupQuickActionCell(
                                    icon = COUIIcons.Photos,
                                    label = "图片与视频",
                                    modifier = Modifier.weight(1f),
                                ) {
                                    nav.push(Route.GroupHistorySearch(gid = gid, name = displayTitle, initialTab = 1))
                                }
                                GroupQuickActionCell(
                                    icon = CoboIcons.Globe,
                                    label = "微博链接",
                                    modifier = Modifier.weight(1f),
                                ) {
                                    nav.push(Route.GroupHistorySearch(gid = gid, name = displayTitle, initialTab = 2))
                                }
                                GroupQuickActionCell(
                                    icon = COUIIcons.Download,
                                    label = "文件",
                                    modifier = Modifier.weight(1f),
                                ) {
                                    nav.push(Route.GroupHistorySearch(gid = gid, name = displayTitle, initialTab = 3))
                                }
                                GroupQuickActionCell(
                                    icon = CoboIcons.ProfileOutline,
                                    label = "按成员",
                                    modifier = Modifier.weight(1f),
                                ) {
                                    nav.push(Route.GroupMembers(gid = gid, name = displayTitle, initialFilter = "all"))
                                }
                            }
                            HorizontalDivider(Modifier.padding(horizontal = DividerDefaults.CardInset))
                            ArrowPreference(
                                title = "搜索全部聊天记录",
                                summary = "按关键词查找文本、图片视频、链接与文件",
                                cardListPosition = CardListPosition.Tail,
                                modifier = Modifier.testTag("group_info_search_history"),
                                onClick = {
                                    nav.push(Route.GroupHistorySearch(gid = gid, name = displayTitle, initialTab = 0))
                                },
                            )
                        }
                    }
                }

                // 4. 其他相关内容
                item(key = "related-title") { SectionTitle("其他相关内容") }
                item(key = "related-card") {
                    val detail = info
                    val groupUrl = detail?.groupUrl.orEmpty().ifBlank { "https://weibo.com/p/230491$gid" }
                    val rows = buildList {
                        add("group_url")
                        if (detail != null) add("join_rule")
                        if (detail?.allowEarlyMsg != null) add("early_msg")
                        if (affUid.isNotBlank()) add("aff_weibo")
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        rows.forEachIndexed { idx, rowKey ->
                            val pos = listPositionOf(idx, rows.size)
                            when (rowKey) {
                                "group_url" -> ArrowPreference(
                                    title = "群主页",
                                    summary = groupUrl,
                                    statusText = "复制",
                                    cardListPosition = pos,
                                    onClick = {
                                        copyToClipboard(groupUrl, "群主页")
                                        App.toast("已复制群主页链接")
                                    },
                                )
                                "join_rule" -> {
                                    val pubLabel = if (detail!!.publicity == 1) "公开群" else "非公开群"
                                    val verifyLabel = if (detail.validateType != 0) "入群需审核或验证" else "支持申请或直接入群"
                                    BasicComponent(
                                        title = "群属性与入群方式",
                                        summary = "$pubLabel · $verifyLabel" +
                                            if (detail.activeCount > 0) " · 近期活跃 ${detail.activeCount} 人" else "",
                                        cardListPosition = pos,
                                    )
                                }
                                "early_msg" -> BasicComponent(
                                    title = "新成员查看历史消息",
                                    summary = if (detail!!.allowEarlyMsg == true) "允许查看入群前的近期聊天记录" else "仅可见入群后的消息",
                                    cardListPosition = pos,
                                )
                                "aff_weibo" -> ArrowPreference(
                                    title = "TA 的微博与动态",
                                    summary = "前往「$resolvedAffName」个人主页查看更多内容",
                                    cardListPosition = pos,
                                    onClick = { nav.push(Route.Profile(affUid)) },
                                )
                            }
                        }
                    }
                }

                if (relatedGroups.isNotEmpty()) {
                    item(key = "related-groups-card") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(14.dp),
                            colors = wallpaperCardColors(),
                            weight = CardDefaults.GroupWeight,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = "「$resolvedAffName」的其他粉丝群（${relatedGroups.size}）",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = scheme.onSurfaceSecondary,
                                )
                                relatedGroups.forEach { other ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(SquircleShape(10.dp, squircleEnabled = squircle))
                                            .clickable {
                                                if (other.joined) {
                                                    nav.push(
                                                        Route.Chat(
                                                            name = other.name,
                                                            gid = other.id,
                                                            memberCount = other.memberCount,
                                                        ),
                                                    )
                                                } else {
                                                    selectedRelatedGroup = other
                                                }
                                            }
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Avatar(other.avatar, 36.dp)
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = other.name,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            val meta = buildList {
                                                if (other.memberCount > 0) add("${other.memberCount} 人")
                                                if (other.summary.isNotBlank()) add(other.summary)
                                            }.joinToString(" · ")
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    fontSize = 12.sp,
                                                    color = scheme.onSurfaceSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        TagView(
                                            text = if (other.joined) "进入" else "查看",
                                            cornerRadius = 4.dp,
                                            colors = TagViewDefaults.tagViewColors(
                                                containerColor = if (other.joined) scheme.surfaceContainerHigh else scheme.primary.copy(alpha = 0.14f),
                                                contentColor = if (other.joined) scheme.onSurfaceSecondary else scheme.primary,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 退出群聊
                item(key = "exit-group") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !exiting) { exitConfirmOpen = true }
                                .padding(vertical = 15.dp)
                                .testTag("group_info_exit"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (exiting) "正在退出…" else "退出该群",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                color = scheme.error,
                            )
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blur) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(ownerKey = "group_info", topButtons = listOf(backRailButton { nav.pop() }))
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, overscroll),
                ) {
                    SmallTopAppBar(
                        title = "群信息",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = {
                            if (!railActive) BackIconButton { nav.pop() }
                        },
                    )
                }
            }
        }
    }

    if (bulletinDialogOpen && displayBulletin.isNotBlank()) {
        GroupBulletinDialog(
            bulletin = displayBulletin,
            onDismiss = { bulletinDialogOpen = false },
        )
    }

    if (editBulletinOpen) {
        GroupEditBulletinDialog(
            initialBulletin = displayBulletin,
            onSave = { content ->
                runCatching { App.repo.updateGroupBulletin(gid, content) }
                    .onSuccess { updated ->
                        info = updated
                        App.cacheGroupDetail(gid, updated)
                    }
            },
            onDelete = if (displayBulletin.isNotBlank()) {
                {
                    runCatching { App.repo.deleteGroupBulletin(gid) }
                        .onSuccess { updated ->
                            info = updated
                            App.cacheGroupDetail(gid, updated)
                        }
                }
            } else {
                null
            },
            onDismiss = { editBulletinOpen = false },
        )
    }

    if (editNickOpen) {
        GroupEditNicknameDialog(
            initialNick = myNick,
            onSave = { nick ->
                runCatching { App.repo.updateGroupMyNickname(gid, nick) }
                    .onSuccess {
                        myNick = nick.trim()
                        info = info?.copy(myGroupNick = myNick)?.also { App.cacheGroupDetail(gid, it) }
                    }
            },
            onDismiss = { editNickOpen = false },
        )
    }

    if (settingsDialogOpen) {
        GroupSettingsDialog(
            info = info,
            loading = loading,
            error = error,
            onRetry = { scope.launch { reload(force = true) } },
            onSave = { nextSetting ->
                runCatching { App.repo.updateGroupNotificationSetting(gid, nextSetting) }
                    .onSuccess { updated ->
                        info = updated
                        App.cacheGroupDetail(gid, updated)
                    }
            },
            onDismiss = { settingsDialogOpen = false },
        )
    }

    if (exitConfirmOpen) {
        GroupExitConfirmDialog(
            groupName = displayTitle,
            onConfirm = {
                exitConfirmOpen = false
                exiting = true
                scope.launch {
                    runCatching { App.repo.exitGroup(gid) }
                        .onSuccess {
                            App.toast("已退出群聊")
                            while (nav.stack.size > 1 && (nav.stack.last().route is Route.GroupInfo || (nav.stack.last().route as? Route.Chat)?.gid == gid)) {
                                nav.popImmediate()
                            }
                        }
                        .onFailure {
                            App.toast(it.message ?: "退出群聊失败")
                        }
                    exiting = false
                }
            },
            onDismiss = { exitConfirmOpen = false },
        )
    }

    selectedRelatedGroup?.let { target ->
        FanGroupJoinDialog(
            group = target,
            onDismiss = { selectedRelatedGroup = null },
            onJoined = { joined ->
                selectedRelatedGroup = null
                relatedGroups = relatedGroups.map { if (it.id == joined.id) joined else it }
                nav.push(Route.Chat(name = joined.name, gid = joined.id, memberCount = joined.memberCount))
            },
        )
    }
}

/** 完整群成员与头衔二级页面：搜索、筛选全部/管理/有头衔/男女、点击看资料或查找该成员聊天记录。 */
@Composable
fun GroupMembersScreen(
    nav: NavState,
    gid: String,
    fallbackName: String = "",
    initialFilter: String = "all",
) {
    val scheme = COUITheme.colorScheme
    val scope = rememberCoroutineScope()
    val squircle = isSquircleEnabled()
    val backdrop = rememberLayerBackdrop()
    val blur = blurEffectsEnabled()
    val listState = rememberLazyListState()
    val barDensity = androidx.compose.ui.platform.LocalDensity.current
    val horizontalPadding = searchHorizontalPadding()
    val firstRowHeight = TwoRowTopAppBarDefaults.FirstRowHeight
    val twoRowHeight = TwoRowTopAppBarDefaults.barHeight(
        firstRowHeight = firstRowHeight,
        secondRowHeight = TwoRowTopAppBarDefaults.SecondRowHeight,
    )
    val topBarHeight = pinnedHeight(twoRowHeight)
    val contentTop = glassBarContentTop(topBarHeight, 8.dp)
    val overscroll = rememberTopBarOverscrollTracker(listState)
    val scrollFraction = rememberListScrollFraction(listState, overscroll)

    var info by remember(gid) { mutableStateOf(App.cachedGroupDetail(gid)) }
    var loading by remember(gid) { mutableStateOf(info == null) }
    var error by remember(gid) { mutableStateOf<String?>(null) }
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var filter by remember(initialFilter) { mutableStateOf(initialFilter) }
    var selectedTitle by remember { mutableStateOf("") }

    LaunchedEffect(gid) {
        if (info == null) {
            loading = true
            runCatching { App.repo.fetchGroupDetail(gid) }
                .onSuccess {
                    info = it
                    App.cacheGroupDetail(gid, it)
                }
                .onFailure { error = it.message ?: "成员列表加载失败" }
            loading = false
        }
    }

    val members = info?.members.orEmpty()
    val filtered = remember(members, query, filter, selectedTitle) {
        val q = query.trim().lowercase()
        members.filter { m ->
            val filterOk = when (filter) {
                "admin" -> m.role >= 1
                "title" -> m.title.isNotBlank() || m.role >= 1
                "male" -> m.gender == "m"
                "female" -> m.gender == "f"
                else -> true
            }
            if (!filterOk) return@filter false
            if (selectedTitle.isNotBlank() && m.title != selectedTitle) return@filter false
            if (q.isBlank()) return@filter true
            m.name.contains(q, ignoreCase = true) ||
                m.groupNick.contains(q, ignoreCase = true) ||
                m.title.contains(q, ignoreCase = true) ||
                m.id.contains(q)
        }
    }

    val memberFilterKeys = remember { listOf("all", "admin", "title", "male", "female") }
    val memberFilterTabs = remember {
        listOf(
            ChipTabData(label = "全部"),
            ChipTabData(label = "管理"),
            ChipTabData(label = "头衔"),
            ChipTabData(label = "男"),
            ChipTabData(label = "女"),
        )
    }
    val selectedFilterIdx = memberFilterKeys.indexOf(filter).coerceAtLeast(0)
    val pageColor = pageContainerColor()
    Box(
        Modifier
            .fillMaxSize()
            .background(pageSurfaceColor())
            .testTag("group_members_screen"),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blur, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(overscroll),
        ) {
            WallpaperBackdropLayer()
            BindScrollToTop(listState)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .scrollEndHaptic(),
                contentPadding = PaddingValues(
                    top = contentTop + 4.dp,
                    bottom = navBottomPadding() + 24.dp,
                    start = 12.dp,
                    end = 12.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val titleStats = info?.titleStats.orEmpty()
                if (filter == "title" && titleStats.isNotEmpty()) {
                    item(key = "title-stats") {
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            GroupFilterChip(
                                label = "全部头衔",
                                selected = selectedTitle.isBlank(),
                                onClick = { selectedTitle = "" },
                            )
                            titleStats.forEach { (titleName, count) ->
                                GroupFilterChip(
                                    label = "$titleName ($count)",
                                    selected = selectedTitle == titleName,
                                    onClick = { selectedTitle = if (selectedTitle == titleName) "" else titleName },
                                )
                            }
                        }
                    }
                }
                if (info?.membersTruncated == true) {
                    item(key = "truncated-hint") {
                        Text(
                            text = "接口已返回 ${members.size} / ${info!!.memberCount} 位成员",
                            fontSize = 12.sp,
                            color = scheme.onSurfaceSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
                if (loading && members.isEmpty()) {
                    item(key = "loading") {
                        Box(Modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                            LoadingState()
                        }
                    }
                } else if (error != null && members.isEmpty()) {
                    item(key = "error") {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(error!!, fontSize = 13.sp, color = scheme.error)
                            Text(
                                "重试",
                                fontSize = 13.sp,
                                color = scheme.primary,
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        loading = true
                                        error = null
                                        runCatching { App.repo.fetchGroupDetail(gid) }
                                            .onSuccess {
                                                info = it
                                                App.cacheGroupDetail(gid, it)
                                            }
                                            .onFailure { error = it.message ?: "加载失败" }
                                        loading = false
                                    }
                                },
                            )
                        }
                    }
                } else if (filtered.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            text = if (filter == "title") "暂未检测到带自定义或活跃头衔的成员" else "没有匹配的群成员",
                            fontSize = 13.sp,
                            color = scheme.onSurfaceSecondary,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { member ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            insideMargin = PaddingValues(0.dp),
                            colors = wallpaperCardColors(),
                            weight = CardDefaults.GroupWeight,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { nav.push(Route.Profile(member.id)) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Avatar(
                                    url = member.avatar,
                                    size = 40.dp,
                                    verifiedKind = verifiedKindOf(member),
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = member.displayName,
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = scheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        if (member.role == 2 || member.role == 1) {
                                            TagView(
                                                text = if (member.role == 2) "群主" else "管理员",
                                                cornerRadius = 4.dp,
                                                colors = TagViewDefaults.tagViewColors(
                                                    containerColor = scheme.primary.copy(alpha = 0.14f),
                                                    contentColor = scheme.primary,
                                                ),
                                            )
                                        }
                                        if (member.title.isNotBlank()) {
                                            TagView(
                                                text = member.title,
                                                cornerRadius = 4.dp,
                                                colors = TagViewDefaults.tagViewColors(
                                                    containerColor = Color(0x1FEA580C),
                                                    contentColor = Color(0xFFC2410C),
                                                ),
                                            )
                                        }
                                        if (App.settings.showGenderBadge && (member.gender == "m" || member.gender == "f")) {
                                            Text(
                                                text = if (member.gender == "m") "男" else "女",
                                                fontSize = 11.sp,
                                                color = if (member.gender == "m") Color(0xFF3B82F6) else Color(0xFFEC4899),
                                            )
                                        }
                                    }
                                    val sub = buildList {
                                        if (member.groupNick.isNotBlank() && member.groupNick != member.name) add("微博：${member.name}")
                                        if (member.level > 0) add("活跃 Lv.${member.level}")
                                        if (member.joinTime.isNotBlank()) add("${formatGroupUnixDate(member.joinTime)} 入群")
                                    }.joinToString(" · ")
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            fontSize = 11.5.sp,
                                            color = scheme.onSurfaceSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                Surface(
                                    onClick = {
                                        nav.push(
                                            Route.GroupHistorySearch(
                                                gid = gid,
                                                name = fallbackName,
                                                initialTab = 0,
                                                initialMemberUid = member.id,
                                            ),
                                        )
                                    },
                                    shape = CapsuleOutlineShape(squircleEnabled = squircle),
                                    color = scheme.surfaceContainerHigh,
                                ) {
                                    Text(
                                        text = "发言记录",
                                        fontSize = 11.sp,
                                        color = scheme.onSurfaceSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blur) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(ownerKey = "group_members", topButtons = listOf(backRailButton { nav.pop() }))
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                    CoboSearchFilterTopAppBar(
                        filters = memberFilterTabs,
                        selectedFilter = selectedFilterIdx,
                        onFilterSelected = { idx ->
                            val next = memberFilterKeys.getOrElse(idx) { "all" }
                            filter = next
                            if (next != "title") selectedTitle = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        firstRowHeight = firstRowHeight,
                        filterRowHeight = TwoRowTopAppBarDefaults.SecondRowHeight,
                        rowGap = TwoRowTopAppBarDefaults.SecondRowGap,
                        filterContentPadding = PaddingValues(horizontal = horizontalPadding),
                        containerColor = pageColor,
                        scrollFraction = scrollFraction,
                    ) {
                        Spacer(Modifier.fillMaxWidth().height(firstRowHeight))
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .height(firstRowHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        TopAppBarSearchBar(
                            query = query,
                            onQueryChange = { query = it },
                            expanded = searchExpanded,
                            onExpandedChange = { searchExpanded = it },
                            onSearch = { searchExpanded = false },
                            onCancel = {
                                query = ""
                                searchExpanded = false
                            },
                            placeholder = "搜索昵称、本群昵称、头衔或 UID",
                            cancelText = "取消",
                            showSearchButton = true,
                            searchButtonContentDescription = "搜索群成员",
                            backdrop = if (blur) backdrop else null,
                            gradientColor = Color.Transparent,
                            modifier = Modifier.fillMaxWidth().testTag("group_members_search_bar"),
                            titleContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!railActive) {
                                        BackIconButton { nav.pop() }
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Text(
                                        text = if (filter == "title") "群成员头衔" else "群成员",
                                        color = scheme.onSurface,
                                        fontSize = with(barDensity) { TopAppBarDefaults.ToolbarTitleTextSize.toSp() },
                                        fontWeight = FontWeight(550),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        softWrap = false,
                                    )
                                }
                            },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { query = "" },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = COUIIcons.Close,
                                            contentDescription = "清空搜索",
                                            modifier = Modifier.size(16.dp),
                                            tint = scheme.onSurfaceSecondary,
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

/** 查找聊天记录二级页面：对齐消息页双行筛选顶栏 + 横向分页 + 分组卡片 / 媒体宫格样式。 */
@Composable
fun GroupHistorySearchScreen(
    nav: NavState,
    gid: String,
    fallbackName: String = "",
    initialTab: Int = 0,
    initialMemberUid: String = "",
) {
    val scheme = COUITheme.colorScheme
    val scope = rememberCoroutineScope()
    val squircle = isSquircleEnabled()
    val backdrop = rememberLayerBackdrop()
    val blur = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val surfaceColor = pageSurfaceColor()
    val linkHandler = LocalLinkHandler.current
    val horizontalPadding = searchHorizontalPadding()
    val barDensity = androidx.compose.ui.platform.LocalDensity.current
    val firstRowHeight = TwoRowTopAppBarDefaults.FirstRowHeight
    val twoRowHeight = TwoRowTopAppBarDefaults.barHeight(
        firstRowHeight = firstRowHeight,
        secondRowHeight = TwoRowTopAppBarDefaults.SecondRowHeight,
    )
    val topBarHeight = pinnedHeight(twoRowHeight)
    val listTopPadding = glassBarContentTop(topBarHeight, 8.dp)
    val bottomPadding = navBottomPadding() + 24.dp

    val allMessages = remember(gid) { mutableStateListOf<ChatMessage>() }
    val users = remember(gid) { mutableStateMapOf<String, User>() }
    val memberNames = remember(gid) {
        App.cachedGroupDetail(gid)?.members?.associate { it.id to it.displayName }.orEmpty()
    }
    val initialPage = initialTab.coerceIn(0, GroupHistoryFilter.entries.lastIndex)
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { GroupHistoryFilter.entries.size })
    val listStates = remember { List(GroupHistoryFilter.entries.size) { LazyListState() } }
    val mediaGridState = rememberLazyGridState()
    var searchExpanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var memberUid by remember(initialMemberUid) { mutableStateOf(initialMemberUid) }
    var scanning by remember { mutableStateOf(false) }
    var autoScanPaused by remember { mutableStateOf(false) }
    var reachedEnd by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }

    val resolvedFileMetas = remember(gid) { mutableStateMapOf<String, ChatFileAttachment>() }
    val downloadedFiles = remember(gid) { mutableStateMapOf<String, SavedChatFile>() }
    val fileDownloadProgress = remember(gid) { mutableStateMapOf<String, Float>() }
    val fileDownloadErrors = remember(gid) { mutableStateMapOf<String, String>() }
    val downloadingFileKeys = remember(gid) { mutableStateMapOf<String, Boolean>() }

    suspend fun scanOlderPages(pages: Int) {
        if (scanning || reachedEnd) return
        scanning = true
        scanError = null
        try {
            repeat(pages) {
                if (reachedEnd || autoScanPaused) return@repeat
                val cursor = allMessages.lastOrNull()?.id
                val page = App.repo.chat(uid = "", gid = gid, maxId = cursor, count = 50, force = false)
                users.putAll(page.users)
                val known = allMessages.mapTo(HashSet()) { it.id }
                val fresh = page.messages.filter { known.add(it.id) }
                allMessages.addAll(fresh)
                if (page.messages.isEmpty() || !page.hasMore || fresh.isEmpty()) {
                    reachedEnd = true
                }
            }
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            scanError = t.message ?: "历史消息加载失败"
        } finally {
            scanning = false
        }
    }

    LaunchedEffect(gid) {
        val cached = App.cachedGroupMessages(gid)
        if (cached != null) {
            allMessages.addAll(cached.first)
            users.putAll(cached.second)
        }
        App.cachedGroupDetail(gid)?.members?.forEach { m ->
            if (m.id !in users) {
                users[m.id] = User(id = m.id, name = m.name, avatar = m.avatar, verified = m.verified, verifiedType = m.verifiedType)
            }
        }
        if (allMessages.size < 100) {
            scanOlderPages(pages = 2)
        }
    }

    fun jumpToMessage(mid: String) {
        App.requestChatJump(gid, mid)
        while (nav.stack.size > 1 && nav.stack.last().route !is Route.Chat) {
            nav.popImmediate()
        }
    }

    val snapshotMessages = allMessages.toList()
    val snapshotUsers = users.toMap()
    val tabResults = remember(snapshotMessages, query, memberUid, snapshotUsers) {
        GroupHistoryFilter.entries.map { tab ->
            filterGroupHistoryMessages(
                messages = snapshotMessages,
                filter = tab,
                query = query,
                memberUid = memberUid,
                users = snapshotUsers,
                memberNames = memberNames,
            )
        }
    }
    val chipTabs = remember {
        GroupHistoryFilter.entries.map { tab ->
            ChipTabData(label = tab.label)
        }
    }
    val selectedIdx = pagerState.currentPage.coerceIn(0, GroupHistoryFilter.entries.lastIndex)
    val scrollFraction: () -> Float = {
        twoRowPagerScrollAlpha(
            pagerState = pagerState,
            pageCount = GroupHistoryFilter.entries.size,
            density = barDensity,
        ) { idx ->
            if (GroupHistoryFilter.entries[idx] == GroupHistoryFilter.Media) {
                if (mediaGridState.firstVisibleItemIndex > 0) 200f
                else mediaGridState.firstVisibleItemScrollOffset.toFloat()
            } else {
                listStates[idx].topBarScrollPx()
            }
        }
    }
    val activeMemberLabel = if (memberUid.isNotBlank()) {
        memberNames[memberUid].orEmpty().ifBlank { users[memberUid]?.name.orEmpty() }.ifBlank { memberUid }
    } else ""

    // 切换分类 / 输入关键词 / 筛选成员时，若当前命中较少且未触底，自动后台继续向后拉取，无需手动反复点击。
    val latestTabResults by rememberUpdatedState(tabResults)
    LaunchedEffect(selectedIdx, query, memberUid, reachedEnd, autoScanPaused) {
        if (reachedEnd || autoScanPaused || scanError != null) return@LaunchedEffect
        val targetMin = when {
            query.isNotBlank() || memberUid.isNotBlank() -> 10
            GroupHistoryFilter.entries[selectedIdx] == GroupHistoryFilter.Media -> 18
            GroupHistoryFilter.entries[selectedIdx] == GroupHistoryFilter.Links -> 10
            GroupHistoryFilter.entries[selectedIdx] == GroupHistoryFilter.Files -> 8
            else -> 0
        }
        if (targetMin <= 0) return@LaunchedEffect
        var rounds = 0
        while (latestTabResults[selectedIdx].size < targetMin && !reachedEnd && !autoScanPaused && scanError == null && allMessages.size < 1200 && rounds < 6) {
            if (scanning) {
                snapshotFlow { scanning }.first { !it }
                continue
            }
            val before = allMessages.size
            scanOlderPages(pages = 2)
            rounds++
            if (allMessages.size == before || scanError != null) break
        }
    }

    // 滚动到列表/宫格末尾时自动继续拉取更早记录（不在 scanning/error 上重触发，避免无限循环闪烁）。
    val nearBottom by remember(selectedIdx, mediaGridState, listStates) {
        derivedStateOf {
            if (GroupHistoryFilter.entries[selectedIdx] == GroupHistoryFilter.Media) {
                val info = mediaGridState.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                (mediaGridState.canScrollForward || mediaGridState.canScrollBackward) &&
                    info.totalItemsCount > 0 && last >= info.totalItemsCount - 6
            } else {
                val state = listStates[selectedIdx]
                val info = state.layoutInfo
                val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                (state.canScrollForward || state.canScrollBackward) &&
                    info.totalItemsCount > 0 && last >= info.totalItemsCount - 4
            }
        }
    }
    LaunchedEffect(nearBottom, selectedIdx) {
        if (nearBottom && !reachedEnd && !autoScanPaused && !scanning && scanError == null && allMessages.isNotEmpty()) {
            scanOlderPages(pages = 2)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(surfaceColor)
            .testTag("group_history_search_screen"),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blur, backdrop)
                .background(surfaceColor),
        ) {
            WallpaperBackdropLayer()
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize().testTag("group_history_pager"),
            ) { pageIndex ->
                val tab = GroupHistoryFilter.entries[pageIndex]
                val filtered = tabResults[pageIndex]

                @Composable
                fun ScanStatusBar() {
                    Surface(
                        shape = CapsuleOutlineShape(squircleEnabled = squircle),
                        color = scheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = buildString {
                                    append("已扫描 ${allMessages.size} 条 · 命中 ${filtered.size} 条")
                                    if (reachedEnd) append("（已到最早）")
                                },
                                fontSize = 12.sp,
                                color = scheme.onSurfaceSecondary,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (activeMemberLabel.isNotBlank()) {
                                Surface(
                                    onClick = { memberUid = "" },
                                    shape = CapsuleOutlineShape(squircleEnabled = squircle),
                                    color = scheme.primary.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = "$activeMemberLabel ×",
                                        fontSize = 11.sp,
                                        color = scheme.primary,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            if (!reachedEnd) {
                                Surface(
                                    onClick = {
                                        if (scanning) {
                                            autoScanPaused = true
                                        } else {
                                            autoScanPaused = false
                                            scope.launch { scanOlderPages(4) }
                                        }
                                    },
                                    shape = CapsuleOutlineShape(squircleEnabled = squircle),
                                    color = if (scanning) scheme.surfaceContainer else scheme.primary.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = when {
                                            scanning -> "停止扫描"
                                            autoScanPaused -> "继续加载"
                                            else -> "加载更早"
                                        },
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (scanning) scheme.onSurfaceSecondary else scheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (tab == GroupHistoryFilter.Media) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        state = mediaGridState,
                        modifier = Modifier.fillMaxSize().scrollEndHaptic(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = listTopPadding,
                            bottom = bottomPadding,
                        ),
                    ) {
                        item(key = "scan-header", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                            Column(
                                modifier = Modifier.padding(bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                ScanStatusBar()
                                if (scanError != null) {
                                    ErrorState(scanError!!) { scope.launch { scanOlderPages(2) } }
                                }
                            }
                        }
                        if (filtered.isEmpty()) {
                            item(key = "media-empty", span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                                Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                                    if (scanning) LoadingState()
                                    else EmptyState(
                                        if (reachedEnd) "暂无图片或视频"
                                        else "已扫描记录中暂无图片或视频，可继续扫描",
                                    )
                                }
                            }
                        } else {
                            gridItems(filtered, key = { it.id }) { msg ->
                                val isVid = msg.isVideo
                                val coverUrl = if (isVid) {
                                    msg.videoCover.ifBlank { msg.thumbUrl }.ifBlank { msg.imageUrl }
                                } else {
                                    msg.thumbUrl.ifBlank { msg.imageUrl }
                                }
                                Box(
                                    modifier = Modifier
                                        .aspectRatio(1f)
                                        .clip(SquircleShape(10.dp, squircleEnabled = squircle))
                                        .background(scheme.surfaceContainerHigh)
                                        .combinedClickable(
                                            onClick = {
                                                if (isVid) {
                                                    val vUrl = msg.videoUrl.ifBlank {
                                                        if (msg.videoFid.isNotBlank()) "https://video.weibo.com/show?fid=${msg.videoFid}" else ""
                                                    }
                                                    if (vUrl.isNotBlank()) {
                                                        nav.push(
                                                            Route.Video(
                                                                url = vUrl,
                                                                title = memberNames[msg.senderId].orEmpty().ifBlank { fallbackName },
                                                                fid = msg.videoFid,
                                                                cover = msg.videoCover,
                                                            ),
                                                        )
                                                    } else {
                                                        jumpToMessage(msg.id)
                                                    }
                                                } else {
                                                    val imgUrl = msg.imageUrl.ifBlank { msg.thumbUrl }
                                                    nav.push(
                                                        Route.Images(
                                                            pics = listOf(Pic(thumb = msg.thumbUrl.ifBlank { imgUrl }, large = imgUrl, width = msg.width, height = msg.height)),
                                                            index = 0,
                                                        ),
                                                    )
                                                }
                                            },
                                            onLongClick = { jumpToMessage(msg.id) },
                                        ),
                                ) {
                                    if (coverUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = coverUrl,
                                            contentDescription = if (isVid) "视频" else "图片",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    if (isVid) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(Color(0x8C000000)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(COUIIcons.Play, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(5.dp)
                                            .clip(CircleShape)
                                            .background(Color(0x8C000000))
                                            .clickable { jumpToMessage(msg.id) }
                                            .padding(4.dp),
                                    ) {
                                        Icon(COUIIcons.Location, contentDescription = "定位", tint = Color.White, modifier = Modifier.size(12.dp))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val tabListState = listStates[pageIndex]
                    val cardAlpha = LocalFeedCardAlpha.current.coerceIn(0.1f, 1f)
                    val rowCardColor = if (cardAlpha < 0.999f) {
                        scheme.surfaceContainer.copy(alpha = scheme.surfaceContainer.alpha * cardAlpha)
                    } else {
                        scheme.surfaceContainer
                    }
                    LazyColumn(
                        state = tabListState,
                        modifier = Modifier.fillMaxSize().scrollEndHaptic(),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = listTopPadding,
                            bottom = bottomPadding,
                        ),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        item(key = "scan-header-${tab.name}") {
                            Box(Modifier.padding(bottom = 8.dp)) {
                                ScanStatusBar()
                            }
                        }
                        if (scanError != null) {
                            item(key = "err-${tab.name}") {
                                Box(Modifier.padding(bottom = 8.dp)) {
                                    ErrorState(scanError!!) {
                                        autoScanPaused = false
                                        scope.launch { scanOlderPages(2) }
                                    }
                                }
                            }
                        }
                        if (filtered.isEmpty()) {
                            item(key = "empty-${tab.name}") {
                                if (scanning) {
                                    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                                        LoadingState()
                                    }
                                } else {
                                    EmptyState(
                                        if (reachedEnd) "暂无匹配的${tab.label}"
                                        else "已扫描记录中暂无匹配的${tab.label}",
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(
                                items = filtered,
                                key = { _, msg -> "${tab.name}_${msg.id}" },
                            ) { idx, msg ->
                                val isFirst = idx == 0
                                val isLast = idx == filtered.lastIndex
                                val topRadius = if (isFirst) CardDefaults.GroupCornerRadius else 0.dp
                                val bottomRadius = if (isLast) CardDefaults.GroupCornerRadius else 0.dp
                                val rowShape = SquircleShape(
                                    topStart = topRadius,
                                    topEnd = topRadius,
                                    bottomEnd = bottomRadius,
                                    bottomStart = bottomRadius,
                                    squircleEnabled = squircle,
                                )
                                val sender = memberNames[msg.senderId].orEmpty()
                                    .ifBlank { users[msg.senderId]?.name.orEmpty() }
                                    .ifBlank { "群成员" }
                                val timeStr = formatWeiboTime(msg.createdAt)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(rowShape)
                                        .background(rowCardColor),
                                ) {
                                    if (!isFirst) {
                                        HorizontalDivider(Modifier.padding(horizontal = DividerDefaults.CardInset))
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = tab == GroupHistoryFilter.All) { jumpToMessage(msg.id) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Avatar(users[msg.senderId]?.avatar, 28.dp)
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = sender,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = scheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                if (timeStr.isNotBlank()) {
                                                    Text(text = timeStr, fontSize = 11.sp, color = scheme.onSurfaceSecondary)
                                                }
                                            }
                                            Surface(
                                                onClick = { jumpToMessage(msg.id) },
                                                shape = CapsuleOutlineShape(squircleEnabled = squircle),
                                                color = scheme.primary.copy(alpha = 0.12f),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                ) {
                                                    Icon(COUIIcons.Location, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(12.dp))
                                                    Text("定位", fontSize = 11.5.sp, color = scheme.primary, fontWeight = FontWeight.Medium)
                                                }
                                            }
                                        }
                                        when (tab) {
                                            GroupHistoryFilter.Links -> {
                                                val links = extractWeiboLinksFromMessage(msg)
                                                links.forEach { card ->
                                                    GroupHistoryLinkRow(card = card) {
                                                        linkHandler(card.url)
                                                    }
                                                }
                                            }
                                            GroupHistoryFilter.Files -> {
                                                val baseFile = msg.fileAttachment
                                                if (baseFile != null) {
                                                    val fileKey = "${msg.id}:${baseFile.fid.ifBlank { baseFile.downloadUrl }}"
                                                    LaunchedEffect(fileKey) {
                                                        if (baseFile.fid.isNotBlank() && fileKey !in resolvedFileMetas && (baseFile.name.isBlank() || baseFile.sizeBytes <= 0L)) {
                                                            App.repo.fetchChatFileMeta(baseFile.fid)?.let { meta ->
                                                                resolvedFileMetas[fileKey] = baseFile.copy(
                                                                    name = meta.name.ifBlank { baseFile.name },
                                                                    sizeBytes = if (meta.sizeBytes > 0L) meta.sizeBytes else baseFile.sizeBytes,
                                                                    mimeType = meta.mimeType.ifBlank { baseFile.mimeType },
                                                                )
                                                            }
                                                        }
                                                    }
                                                    val activeFile = resolvedFileMetas[fileKey] ?: baseFile
                                                    val saved = downloadedFiles[fileKey]
                                                    val downloading = downloadingFileKeys[fileKey] == true
                                                    ChatFileCardView(
                                                        file = activeFile,
                                                        mine = false,
                                                        savedFile = saved,
                                                        downloading = downloading,
                                                        progress = fileDownloadProgress[fileKey],
                                                        errorText = fileDownloadErrors[fileKey],
                                                        onClick = {
                                                            if (saved != null) {
                                                                openSavedChatFile(saved)
                                                                return@ChatFileCardView
                                                            }
                                                            if (downloading) return@ChatFileCardView
                                                            downloadingFileKeys[fileKey] = true
                                                            fileDownloadErrors.remove(fileKey)
                                                            scope.launch {
                                                                var lastPct = -1
                                                                val res = App.repo.downloadChatFile(activeFile) { read, total ->
                                                                    if (total > 0L) {
                                                                        val pct = ((read * 100L) / total).toInt().coerceIn(0, 100)
                                                                        if (pct != lastPct) {
                                                                            lastPct = pct
                                                                            scope.launch { fileDownloadProgress[fileKey] = pct / 100f }
                                                                        }
                                                                    }
                                                                }
                                                                res.onSuccess { savedFile ->
                                                                    downloadedFiles[fileKey] = savedFile
                                                                    fileDownloadProgress.remove(fileKey)
                                                                    App.toast("已保存 ${savedFile.displayName}")
                                                                }.onFailure { err ->
                                                                    fileDownloadErrors[fileKey] = err.message?.take(24) ?: "下载失败"
                                                                }
                                                                downloadingFileKeys.remove(fileKey)
                                                            }
                                                        },
                                                    )
                                                }
                                            }
                                            else -> {
                                                val bodyText = chatPlainText(msg.text).ifBlank {
                                                    when {
                                                        msg.isImage -> "[图片]"
                                                        msg.isVideo -> "[视频]"
                                                        msg.isFile -> "[文件] ${msg.fileAttachment?.name.orEmpty()}"
                                                        else -> ""
                                                    }
                                                }
                                                Text(
                                                    text = bodyText,
                                                    fontSize = 13.5.sp,
                                                    lineHeight = 19.sp,
                                                    color = scheme.onSurface,
                                                    maxLines = 4,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blur) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(ownerKey = "group_history", topButtons = listOf(backRailButton { nav.pop() }))
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                    CoboSearchFilterTopAppBar(
                        filters = chipTabs,
                        selectedFilter = selectedIdx,
                        onFilterSelected = { idx ->
                            scope.launch { pagerState.animateScrollToPage(idx) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        firstRowHeight = firstRowHeight,
                        filterRowHeight = TwoRowTopAppBarDefaults.SecondRowHeight,
                        rowGap = TwoRowTopAppBarDefaults.SecondRowGap,
                        filterContentPadding = PaddingValues(horizontal = horizontalPadding),
                        containerColor = pageColor,
                        scrollFraction = scrollFraction,
                    ) {
                        Spacer(Modifier.fillMaxWidth().height(firstRowHeight))
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .height(firstRowHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        TopAppBarSearchBar(
                            query = query,
                            onQueryChange = { query = it },
                            expanded = searchExpanded,
                            onExpandedChange = { searchExpanded = it },
                            onSearch = { searchExpanded = false },
                            onCancel = {
                                query = ""
                                searchExpanded = false
                            },
                            placeholder = "搜索消息、文件名、链接或发送者",
                            cancelText = "取消",
                            showSearchButton = true,
                            searchButtonContentDescription = "搜索聊天记录",
                            backdrop = if (blur) backdrop else null,
                            gradientColor = Color.Transparent,
                            modifier = Modifier.fillMaxWidth().testTag("group_history_search_bar"),
                            titleContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (!railActive) {
                                        BackIconButton { nav.pop() }
                                        Spacer(Modifier.width(10.dp))
                                    }
                                    Column {
                                        Text(
                                            text = "查找聊天记录",
                                            color = scheme.onSurface,
                                            fontSize = with(barDensity) { TopAppBarDefaults.ToolbarTitleTextSize.toSp() },
                                            fontWeight = FontWeight(550),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            softWrap = false,
                                        )
                                    }
                                }
                            },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable { query = "" },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = COUIIcons.Close,
                                            contentDescription = "清空搜索",
                                            modifier = Modifier.size(16.dp),
                                            tint = scheme.onSurfaceSecondary,
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GroupMemberOverviewContent(
    detail: GroupDetailInfo,
    genderTotal: Int,
    knownGender: Int,
) {
    val scheme = COUITheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "成员概况",
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            color = scheme.onSurfaceSecondary,
        )
        if (knownGender > 0 && genderTotal > 0) {
            val malePct = (detail.maleCount * 100f / genderTotal).roundToInt()
            val femalePct = (detail.femaleCount * 100f / genderTotal).roundToInt()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(scheme.onSurface.copy(alpha = 0.08f)),
            ) {
                if (detail.maleCount > 0) {
                    Box(Modifier.weight(detail.maleCount.toFloat()).fillMaxHeight().background(Color(0xFF3B82F6)))
                }
                if (detail.femaleCount > 0) {
                    Box(Modifier.weight(detail.femaleCount.toFloat()).fillMaxHeight().background(Color(0xFFEC4899)))
                }
                if (detail.unknownGenderCount > 0) {
                    Box(Modifier.weight(detail.unknownGenderCount.toFloat()).fillMaxHeight().background(scheme.onSurfaceSecondary.copy(alpha = 0.35f)))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                OverviewDot(Color(0xFF3B82F6), "男 ${detail.maleCount} ($malePct%)")
                OverviewDot(Color(0xFFEC4899), "女 ${detail.femaleCount} ($femalePct%)")
                if (detail.unknownGenderCount > 0) {
                    OverviewDot(scheme.onSurfaceSecondary.copy(alpha = 0.5f), "未填 ${detail.unknownGenderCount}")
                }
            }
        }
        val summaryBits = buildList {
            if (detail.ownerId.isNotBlank()) add("群主 1")
            if (detail.adminIds.isNotEmpty()) add("管理员 ${detail.adminIds.size}")
            if (detail.activeCount > 0) add("近期活跃 ${detail.activeCount}")
            if (detail.totalMemberTitles > 0) add("有头衔 ${detail.totalMemberTitles}")
            detail.ironFanPercent?.let { add("铁粉 $it%") }
        }
        if (summaryBits.isNotEmpty()) {
            Text(
                text = summaryBits.joinToString(" · "),
                fontSize = 12.sp,
                color = scheme.onSurfaceSecondary,
            )
        }
    }
}

@Composable
private fun OverviewDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.5.sp, color = COUITheme.colorScheme.onSurfaceSecondary)
    }
}

@Composable
private fun GroupQuickActionCell(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val squircle = isSquircleEnabled()
    Column(
        modifier = modifier
            .clip(SquircleShape(12.dp, squircleEnabled = squircle))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(SquircleShape(12.dp, squircleEnabled = squircle))
                .background(scheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = scheme.primary)
        }
        Text(label, fontSize = 12.sp, color = scheme.onSurface, maxLines = 1)
    }
}

@Composable
private fun GroupFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val squircle = isSquircleEnabled()
    Surface(
        onClick = onClick,
        shape = CapsuleOutlineShape(squircleEnabled = squircle),
        color = if (selected) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceContainerHigh,
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) scheme.primary else scheme.onSurfaceSecondary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun GroupHistoryLinkRow(
    card: ChatLinkCard,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val squircle = isSquircleEnabled()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SquircleShape(10.dp, squircleEnabled = squircle))
            .background(scheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (card.imageUrl.isNotBlank()) {
            AsyncImage(
                model = card.imageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(44.dp).clip(SquircleShape(8.dp, squircleEnabled = squircle)),
            )
        } else {
            Box(
                modifier = Modifier.size(44.dp).clip(SquircleShape(8.dp, squircleEnabled = squircle)).background(scheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(CoboIcons.Globe, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = card.title.ifBlank { card.url },
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = card.sourceText.ifBlank { card.summary.ifBlank { card.url } },
                fontSize = 11.5.sp,
                color = scheme.onSurfaceSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun GroupEditNicknameDialog(
    initialNick: String,
    onSave: suspend (String) -> Result<Unit>,
    onDismiss: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    var show by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    var text by remember(initialNick) { mutableStateOf(initialNick) }
    var saving by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var trigger by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }
    LaunchedEffect(trigger) {
        if (!trigger) return@LaunchedEffect
        saving = true
        err = null
        onSave(text)
            .onSuccess {
                App.toast("已更新本群昵称")
                show = false
            }
            .onFailure {
                err = it.message ?: "微博接口暂未开放修改本群昵称"
            }
        saving = false
        trigger = false
    }
    OverlayDialog(
        show = show,
        title = "本群昵称",
        summary = "设置后仅在本群聊内展示",
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { if (!saving) show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                onDismiss()
            }
        },
    ) {
        val margin = DialogDefaults.insideMargin.width
        Column(Modifier.fillMaxWidth().padding(horizontal = margin), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InputView(
                value = text,
                onValueChange = { text = it },
                label = "输入本群昵称",
                colors = InputViewDefaults.inputViewColors(cardColor = scheme.surfaceContainerHigh),
                singleLine = true,
                showClearButton = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!err.isNullOrBlank()) {
                Text(err!!, fontSize = 12.sp, color = scheme.error)
            }
            Spacer(Modifier.height(4.dp))
            DialogButtonBar(
                negative = DialogButtonBarAction("取消", onClick = { if (!saving) show = false }),
                positive = DialogButtonBarAction(if (saving) "保存中…" else "保存", recommended = true, onClick = { if (!saving) trigger = true }),
            )
        }
    }
}

@Composable
private fun GroupEditBulletinDialog(
    initialBulletin: String,
    onSave: suspend (String) -> Result<GroupDetailInfo>,
    onDelete: (suspend () -> Result<GroupDetailInfo>)?,
    onDismiss: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    var show by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    var text by remember(initialBulletin) { mutableStateOf(initialBulletin) }
    var saving by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf<String?>(null) }
    var action by remember { mutableIntStateOf(0) } // 1 save, 2 delete
    LaunchedEffect(Unit) { show = true }
    LaunchedEffect(action) {
        if (action == 0) return@LaunchedEffect
        saving = true
        err = null
        val res = if (action == 1) onSave(text) else onDelete?.invoke()
        res?.onSuccess {
            App.toast(if (action == 1) "已更新群公告" else "已清空群公告")
            show = false
        }?.onFailure {
            err = it.message ?: "操作失败"
        }
        saving = false
        action = 0
    }
    OverlayDialog(
        show = show,
        title = "群公告",
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { if (!saving) show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                onDismiss()
            }
        },
    ) {
        val margin = DialogDefaults.insideMargin.width
        Column(Modifier.fillMaxWidth().padding(horizontal = margin), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InputView(
                value = text,
                onValueChange = { text = it },
                label = "输入群公告内容",
                colors = InputViewDefaults.inputViewColors(cardColor = scheme.surfaceContainerHigh),
                singleLine = false,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!err.isNullOrBlank()) {
                Text(err!!, fontSize = 12.sp, color = scheme.error)
            }
            if (onDelete != null) {
                Text(
                    text = "清空群公告",
                    fontSize = 12.5.sp,
                    color = scheme.error,
                    modifier = Modifier.clickable(enabled = !saving) { action = 2 }.padding(vertical = 4.dp),
                )
            }
            DialogButtonBar(
                negative = DialogButtonBarAction("取消", onClick = { if (!saving) show = false }),
                positive = DialogButtonBarAction(if (saving) "发布中…" else "发布", recommended = true, onClick = { if (!saving) action = 1 }),
            )
        }
    }
}

@Composable
private fun GroupExitConfirmDialog(
    groupName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }
    OverlayDialog(
        show = show,
        title = "退出该群",
        summary = "确定退出「$groupName」吗？退出后将不再接收该群消息。",
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                onDismiss()
            }
        },
    ) {
        DialogButtonBar(
            negative = DialogButtonBarAction("取消", onClick = { show = false }),
            positive = DialogButtonBarAction(
                text = "退出",
                recommended = false,
                onClick = {
                    show = false
                    onConfirm()
                },
            ),
        )
    }
}

private fun listPositionOf(index: Int, size: Int): CardListPosition = when {
    size <= 1 -> CardListPosition.None
    index == 0 -> CardListPosition.Head
    index == size - 1 -> CardListPosition.Tail
    else -> CardListPosition.Middle
}

private fun verifiedKindOf(member: GroupMemberInfo): VerifiedKind = when {
    !member.verified -> VerifiedKind.None
    member.verifiedType in 1..8 -> VerifiedKind.Blue
    else -> VerifiedKind.Gold
}

private fun buildGroupBadges(info: GroupDetailInfo, me: String): List<Pair<String, Boolean>> = buildList {
    when {
        me.isNotBlank() && me == info.ownerId -> add("我是群主" to true)
        me.isNotBlank() && me in info.adminIds -> add("我是管理员" to true)
    }
    if (info.groupType == 5) add("铁粉群" to true)
    else if (info.superGroupType > 0 || info.affiliationUid.isNotBlank()) add("粉丝群" to false)
    if (info.publicity == 1) add("公开" to false)
    if (info.validateType != 0) add("需审核" to false)
}

private fun groupNotifySummary(setting: String): String = when (setting.trim()) {
    "", "0" -> "接收全部消息"
    "1", "3" -> "消息免打扰"
    else -> "自定义接收类型"
}
