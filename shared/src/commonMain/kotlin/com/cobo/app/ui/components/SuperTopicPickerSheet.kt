package com.cobo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.PublishSuperTopic
import com.cobo.app.data.cleanSuperTopicTitle
import com.cobo.app.data.normalizePublishSuperTopicId
import com.cobo.app.screen.FollowedSuperTopicsStore
import com.cobo.app.screen.SuperTopicSearchStore
import com.cobo.app.ui.CoboIcons
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.TabRowDefaults
import io.github.suqi8.coui.kmp.basic.TabRowWithContour
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val SuperTopicPickerTabs = listOf("已关注", "搜索")

/**
 * 发微博半屏双分页超话选择器（已关注 / 搜索）。
 * 搜索框遵守 C28：使用无边框填充卡片容器包 [TextFieldMode.None]。
 */
@Composable
internal fun SuperTopicPickerSheet(
    show: Boolean,
    selected: PublishSuperTopic?,
    onSelect: (PublishSuperTopic) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    var activeTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    val followedStore = remember { FollowedSuperTopicsStore() }
    val searchStore = remember { SuperTopicSearchStore() }
    val followedListState = rememberLazyListState()
    val currentSync = selected?.syncToTimeline ?: true
    val selectedId = remember(selected?.containerId) { normalizePublishSuperTopicId(selected?.containerId) }

    LaunchedEffect(show, activeTab) {
        if (show && activeTab == 0 && !App.repo.guest && !followedStore.hasLoaded && !followedStore.loading) {
            followedStore.refresh()
        }
    }

    LaunchedEffect(followedListState, followedStore.items.size, followedStore.hasMore, show, activeTab) {
        if (!show || activeTab != 0) return@LaunchedEffect
        snapshotFlow {
            val info = followedListState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: -1) to info.totalItemsCount
        }.collect { (last, total) ->
            if (followedStore.items.isNotEmpty() && total > 0 && last >= total - 2 && followedStore.hasMore && !followedStore.loadingMore && followedStore.loadMoreError == null) {
                followedStore.loadMore()
            }
        }
    }

    LaunchedEffect(show, activeTab, searchQuery) {
        if (!show || activeTab != 1) return@LaunchedEffect
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            searchStore.reset()
            return@LaunchedEffect
        }
        delay(350)
        searchStore.search(trimmed)
    }

    OverlayBottomSheet(
        show = show,
        showDragHandle = true,
        insideMargin = DpSize(16.dp, 0.dp),
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(top = 4.dp, bottom = 14.dp)
                .testTag("supertopic_picker_sheet"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "选择超话",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (selected != null) {
                    TextButton(
                        text = "取消超话",
                        modifier = Modifier.testTag("supertopic_picker_clear"),
                        onClick = {
                            onClear()
                            onDismiss()
                        },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            TabRowWithContour(
                tabs = SuperTopicPickerTabs,
                selectedTabIndex = activeTab,
                onTabSelected = { activeTab = it },
                modifier = Modifier.fillMaxWidth().testTag("supertopic_picker_tabs"),
                height = TabRowDefaults.TabRowWithContourTinyHeight,
                cornerRadius = TabRowDefaults.TabRowWithContourTinyCornerRadius,
                contourPadding = TabRowDefaults.TabRowWithContourTinyPadding,
                segmentPadding = 4.dp,
            )
            Spacer(Modifier.height(10.dp))
            if (activeTab == 0) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 380.dp),
                ) {
                    when {
                        App.repo.guest -> Box(
                            Modifier.fillMaxWidth().height(240.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState("纯本地模式无法拉取已关注超话")
                        }
                        followedStore.items.isEmpty() && followedStore.loading -> Box(
                            Modifier.fillMaxWidth().height(240.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            LoadingState()
                        }
                        followedStore.items.isEmpty() && followedStore.error != null -> Box(
                            Modifier.fillMaxWidth().height(240.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ErrorState(followedStore.error!!) {
                                scope.launch { followedStore.refresh() }
                            }
                        }
                        followedStore.items.isEmpty() -> Box(
                            Modifier.fillMaxWidth().height(240.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            EmptyState("暂无已关注超话，可切到搜索页查找")
                        }
                        else -> LazyColumn(
                            state = followedListState,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 380.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            items(followedStore.items, key = { it.id }) { topic ->
                                val normalized = normalizePublishSuperTopicId(topic.id) ?: topic.id
                                val subtitle = buildList {
                                    if (topic.levelText.isNotBlank()) add(topic.levelText)
                                    if (topic.checkedInToday) add("今日已签到")
                                }.joinToString(" · ")
                                SuperTopicPickerRow(
                                    title = cleanSuperTopicTitle(topic.name).ifBlank { topic.name },
                                    subtitle = subtitle,
                                    avatarUrl = topic.avatarUrl,
                                    selected = selectedId == normalized,
                                    onClick = {
                                        onSelect(
                                            PublishSuperTopic(
                                                containerId = normalized,
                                                title = cleanSuperTopicTitle(topic.name).ifBlank { topic.name },
                                                syncToTimeline = currentSync,
                                            ),
                                        )
                                        onDismiss()
                                    },
                                )
                            }
                            if (followedStore.loadingMore) {
                                item(key = "followed_loading_more") {
                                    LoadingState()
                                }
                            } else if (followedStore.loadMoreError != null) {
                                item(key = "followed_load_more_error") {
                                    ErrorState(followedStore.loadMoreError!!) {
                                        scope.launch { followedStore.loadMore() }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // C28: 页面/面板内搜索输入严禁下划线或细线框，使用无边框填充卡片容器包 TextFieldMode.None。
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(scheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = COUIIcons.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = scheme.onSurfaceSecondary,
                        )
                        Spacer(Modifier.width(4.dp))
                        TextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = "输入超话名称搜索",
                            backgroundMode = TextFieldMode.None,
                            insideMargin = DpSize(6.dp, 12.dp),
                            showClearButton = true,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    val trimmed = searchQuery.trim()
                                    if (trimmed.isNotEmpty()) {
                                        keyboard?.hide()
                                        scope.launch { searchStore.search(trimmed) }
                                    }
                                },
                            ),
                            modifier = Modifier.weight(1f).testTag("supertopic_picker_search_input"),
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val searchItems = remember(searchStore.results) {
                        searchStore.results.filter { !it.containerId.isNullOrBlank() }
                    }
                    Box(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 380.dp),
                    ) {
                        when {
                            searchQuery.isBlank() -> Box(
                                Modifier.fillMaxWidth().height(240.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                EmptyState("输入超话名称搜索")
                            }
                            searchStore.loading -> Box(
                                Modifier.fillMaxWidth().height(240.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                LoadingState()
                            }
                            searchStore.error != null -> Box(
                                Modifier.fillMaxWidth().height(240.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                ErrorState(searchStore.error!!) {
                                    val trimmed = searchQuery.trim()
                                    if (trimmed.isNotEmpty()) {
                                        scope.launch { searchStore.search(trimmed) }
                                    }
                                }
                            }
                            searchStore.completed && searchItems.isEmpty() -> Box(
                                Modifier.fillMaxWidth().height(240.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                EmptyState("没有找到相关超话")
                            }
                            else -> LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 380.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                items(searchItems, key = { it.containerId!! }) { item ->
                                    val normalized = normalizePublishSuperTopicId(item.containerId) ?: item.containerId!!
                                    val cleanTitle = cleanSuperTopicTitle(item.title).ifBlank { item.title }
                                    SuperTopicPickerRow(
                                        title = cleanTitle,
                                        subtitle = item.desc1.ifBlank { item.desc2 },
                                        avatarUrl = item.pic.ifBlank { null },
                                        selected = selectedId == normalized,
                                        onClick = {
                                            keyboard?.hide()
                                            onSelect(
                                                PublishSuperTopic(
                                                    containerId = normalized,
                                                    title = cleanTitle,
                                                    syncToTimeline = currentSync,
                                                ),
                                            )
                                            onDismiss()
                                        },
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

@Composable
private fun SuperTopicPickerRow(
    title: String,
    subtitle: String,
    avatarUrl: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(url = avatarUrl, size = 38.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = scheme.onSurfaceSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = CoboIcons.Check,
                contentDescription = "已选中",
                modifier = Modifier.size(18.dp),
                tint = scheme.primary,
            )
        }
    }
}
