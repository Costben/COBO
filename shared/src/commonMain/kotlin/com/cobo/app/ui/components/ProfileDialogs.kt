package com.cobo.app.ui.components

import com.cobo.app.platform.PickedMediaRegistry
import com.cobo.app.platform.PlatformUri
import com.cobo.app.platform.rememberPhotoPicker

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.cobo.app.App
import com.cobo.app.data.ContainerApi
import com.cobo.app.data.Membership
import com.cobo.app.data.Pic
import com.cobo.app.data.ProfileDetail
import com.cobo.app.data.ProfileGroup
import com.cobo.app.data.ProfileGroupSelection
import com.cobo.app.data.ProfileRenameRecord
import com.cobo.app.data.ProfileWebFallbackException
import com.cobo.app.data.User
import com.cobo.app.data.computeProfileRenameStatus
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.testTag
import io.github.suqi8.coui.kmp.basic.ButtonDefaults
import io.github.suqi8.coui.kmp.basic.Checkbox
import io.github.suqi8.coui.kmp.basic.DropdownDefaults
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.IconButton
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.ListPopupDefaults
import io.github.suqi8.coui.kmp.basic.PopupPositionProvider
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Delete
import io.github.suqi8.coui.kmp.icon.extended.Edit
import io.github.suqi8.coui.kmp.icon.extended.Ok
import io.github.suqi8.coui.kmp.icon.extended.Rename
import io.github.suqi8.coui.kmp.icon.extended.Undo
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.overlay.OverlayListPopup
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.LocalDismissState
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 与原型一致的曲线：起步快、收尾稳，长度变化时才不会显得「弹」。 */
private val GroupEase = CubicBezierEasing(0.22f, 0.9f, 0.24f, 1f)

/** 底部按钮栏的四种形态，切换时交叉淡入。 */
private enum class GroupBar { Select, Manage, Create, Rename }

/** 托管一次 [ProfileGroupDialog] 的完整建组/改名/删组/排序与提交闭环，供主页菜单与关注后自动弹窗复用。 */
@Composable
fun ProfileGroupDialogHost(
    uid: String,
    selection: ProfileGroupSelection,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var deletedGroupIds by remember(uid, selection) { mutableStateOf<Set<String>>(emptySet()) }
    ProfileGroupDialog(
        selection = selection,
        onCreate = { App.repo.createProfileGroup(it) },
        onRename = { group, name -> App.repo.renameProfileGroup(group.gid, name) },
        onDelete = { group ->
            App.repo.deleteProfileGroup(group.gid)
            deletedGroupIds = deletedGroupIds + group.gid
        },
        onReorder = { App.repo.reorderProfileGroups(it) },
        onDismiss = onClose,
        onConfirm = { selected ->
            val deleted = deletedGroupIds
            onClose()
            val effectiveOrigin = selection.assigned.filterNot { it in deleted }.toSet()
            val effectiveSelected = selected.filterNot { it in deleted }.toSet()
            if (effectiveSelected != effectiveOrigin) {
                scope.launch {
                    runCatching {
                        App.repo.setProfileGroups(uid, effectiveSelected.toList(), effectiveOrigin.toList(), deleted)
                    }
                        .onSuccess { App.toast("已更新关注分组") }
                        .onFailure { App.toast(it.message ?: "设置分组失败") }
                }
            }
        },
    )
}

/**
 * 「关注分组」对话框。
 *
 * 「管理分组」不是另一页，而是同一页里的形变：列表位置不动，行尾的勾选框原地缩掉、
 * 四个操作图标依次淡入；标题、副标题、底部那行和按钮栏都交叉淡入。新建和改名共用
 * 同一个输入区，展开收起都走高度动画，整块面板靠 animateContentSize 跟着长。
 *
 * 确认时把「现在勾的」和「原来在的」一起交给 `ajax/profile/setGroup` 做整组替换；
 * 新建出来的分组会自动勾上。
 */
@Composable
fun ProfileGroupDialog(
    selection: ProfileGroupSelection,
    onDismiss: () -> Unit,
    onCreate: suspend (String) -> ProfileGroup,
    onRename: suspend (ProfileGroup, String) -> ProfileGroup,
    onDelete: suspend (ProfileGroup) -> Unit,
    onReorder: suspend (List<String>) -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    var groups by remember(selection) { mutableStateOf(selection.groups) }
    var selected by remember(selection) {
        mutableStateOf<Set<String>>(groups.filter { it.joined }.map { it.gid }.toSet())
    }
    var managing by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var renaming by remember { mutableStateOf<ProfileGroup?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf<ProfileGroup?>(null) }
    var freshGid by remember { mutableStateOf<String?>(null) }
    var freshVisible by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var draggingGid by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragStartOrder by remember { mutableStateOf<List<ProfileGroup>?>(null) }
    val rowHeights = remember { mutableStateMapOf<String, Float>() }
    val listScroll = rememberScrollState()
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val inputFocus = remember { FocusRequester() }
    var show by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Set<String>?>(null) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }

    LaunchedEffect(managing) {
        if (!managing) {
            draggingGid = null
            dragOffsetY = 0f
            dragStartOrder = null
        }
    }

    val editing = creating || renaming != null

    /** 新行先以 0 高组合，下一帧再打开，[AnimatedVisibility] 才会真的播入场动画。 */
    LaunchedEffect(freshGid) {
        if (freshGid == null) return@LaunchedEffect
        freshVisible = false
        withFrameNanos { }
        freshVisible = true
    }

    /** 展开动画起帧之后再要焦点，太早会被这一帧的布局变化打断，键盘不会弹。 */
    LaunchedEffect(editing) {
        if (!editing) return@LaunchedEffect
        delay(90)
        runCatching { inputFocus.requestFocus() }
    }

    fun submitNew() {
        val name = draft.trim()
        if (name.isEmpty() || busy) return
        scope.launch {
            busy = true
            runCatching { onCreate(name) }
                .onSuccess { group ->
                    groups = groups + group
                    selected = selected + group.gid
                    freshGid = group.gid
                    draft = ""
                    creating = false
                }
                .onFailure { App.toast(it.message ?: "新建分组失败") }
            busy = false
        }
    }

    fun submitRename() {
        val target = renaming ?: return
        val name = renameDraft.trim()
        if (name.isEmpty() || busy) return
        scope.launch {
            busy = true
            runCatching { onRename(target, name) }
                .onSuccess { updated ->
                    groups = groups.map { if (it.gid == updated.gid) it.copy(name = updated.name) else it }
                    renaming = null
                    renameDraft = ""
                }
                .onFailure { App.toast(it.message ?: "重命名分组失败") }
            busy = false
        }
    }

    /** 拖放松手后把新顺序发给服务端；失败回滚，别让界面和服务端各说各话。 */
    fun finishDrag() {
        val before = dragStartOrder
        val after = groups
        draggingGid = null
        dragOffsetY = 0f
        dragStartOrder = null
        if (before == null || before.map { it.gid } == after.map { it.gid }) return
        scope.launch {
            busy = true
            runCatching { onReorder(after.map { it.gid }) }
                .onFailure {
                    groups = before
                    App.toast(it.message ?: "调整分组顺序失败")
                }
            busy = false
        }
    }

    fun cancelDrag() {
        dragStartOrder?.let { groups = it }
        draggingGid = null
        dragOffsetY = 0f
        dragStartOrder = null
    }

    val bar = when {
        creating -> GroupBar.Create
        renaming != null -> GroupBar.Rename
        managing -> GroupBar.Manage
        else -> GroupBar.Select
    }

    OverlayDialog(
        show = show,
        // 标题和副标题自己画，才能跟着状态交叉淡入；内置的那两个只能整段换字符串。
        title = null,
        summary = null,
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                val value = result
                if (value != null) onConfirm(value) else onDismiss()
            }
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = tween(320, easing = GroupEase)),
        ) {
            GroupDialogHeader(managing)

            if (groups.isEmpty()) {
                GroupEmptyHint(managing)
            } else {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp)
                        .scrollEndHaptic()
                        .verticalScroll(listScroll, enabled = draggingGid == null)
                        .padding(horizontal = 8.dp),
                ) {
                    groups.forEach { group ->
                        key(group.gid) {
                            val dragging = draggingGid == group.gid
                            val rowModifier = Modifier
                                .onGloballyPositioned { rowHeights[group.gid] = it.size.height.toFloat() }
                                .zIndex(if (dragging) 1f else 0f)
                                .graphicsLayer {
                                    if (dragging) {
                                        translationY = dragOffsetY
                                        scaleX = 1.02f
                                        scaleY = 1.02f
                                        alpha = 0.94f
                                    }
                                }
                                .then(
                                    if (dragging) {
                                        Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(COUITheme.colorScheme.primary.copy(alpha = 0.08f))
                                    } else {
                                        Modifier
                                    },
                                )
                                .then(
                                    if (managing) {
                                        Modifier.pointerInput(managing, group.gid) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    if (busy) return@detectDragGesturesAfterLongPress
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    draggingGid = group.gid
                                                    dragOffsetY = 0f
                                                    dragStartOrder = groups
                                                },
                                                onDrag = { change, dragAmount ->
                                                    if (draggingGid != group.gid) return@detectDragGesturesAfterLongPress
                                                    change.consume()
                                                    dragOffsetY += dragAmount.y
                                                    var cur = groups
                                                    var idx = cur.indexOfFirst { it.gid == group.gid }
                                                    while (idx in 0 until cur.lastIndex) {
                                                        val nextH = rowHeights[cur[idx + 1].gid] ?: break
                                                        if (dragOffsetY > nextH * 0.5f) {
                                                            cur = cur.toMutableList().apply { add(idx + 1, removeAt(idx)) }
                                                            groups = cur
                                                            dragOffsetY -= nextH
                                                            idx++
                                                        } else break
                                                    }
                                                    while (idx > 0) {
                                                        val prevH = rowHeights[cur[idx - 1].gid] ?: break
                                                        if (dragOffsetY < -prevH * 0.5f) {
                                                            cur = cur.toMutableList().apply { add(idx - 1, removeAt(idx)) }
                                                            groups = cur
                                                            dragOffsetY += prevH
                                                            idx--
                                                        } else break
                                                    }
                                                },
                                                onDragEnd = { finishDrag() },
                                                onDragCancel = { cancelDrag() },
                                            )
                                        }
                                    } else {
                                        Modifier
                                    },
                                )
                            val row: @Composable () -> Unit = {
                                GroupRow(
                                    group = group,
                                    checked = group.gid in selected,
                                    managing = managing,
                                    busy = busy,
                                    modifier = rowModifier,
                                    onToggle = { on ->
                                        selected = if (on) selected + group.gid else selected - group.gid
                                    },
                                    onRename = {
                                        creating = false
                                        renaming = group
                                        renameDraft = group.name
                                    },
                                    onDelete = { deleting = group },
                                )
                            }
                            if (group.gid == freshGid) {
                                AnimatedVisibility(
                                    visible = freshVisible,
                                    enter = expandVertically(tween(320, easing = GroupEase)) + fadeIn(tween(220)),
                                ) {
                                    row()
                                }
                            } else {
                                row()
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = editing,
                enter = expandVertically(tween(320, easing = GroupEase)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(260, easing = GroupEase)) + fadeOut(tween(140)),
            ) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 2.dp)) {
                    TextField(
                        value = if (creating) draft else renameDraft,
                        onValueChange = { value ->
                            if (creating) draft = value.take(20) else renameDraft = value.take(20)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(inputFocus),
                        label = "分组名称",
                        backgroundMode = TextFieldMode.Line,
                        singleLine = true,
                        showClearButton = true,
                    )
                }
            }

            AnimatedVisibility(
                visible = !editing,
                enter = expandVertically(tween(300, easing = GroupEase)) + fadeIn(tween(180, delayMillis = 60)),
                exit = shrinkVertically(tween(220, easing = GroupEase)) + fadeOut(tween(120)),
            ) {
                AnimatedContent(
                    targetState = managing,
                    transitionSpec = {
                        (fadeIn(tween(200)) +
                            slideInVertically(tween(300, easing = GroupEase)) { it / 3 }) togetherWith
                            (fadeOut(tween(150)) +
                                slideOutVertically(tween(300, easing = GroupEase)) { -it / 3 })
                    },
                    label = "groupBottomRow",
                ) { mgr ->
                    Text(
                        text = if (mgr) "＋ 新建分组" else "管理分组",
                        fontSize = 15.sp,
                        color = COUITheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !busy) {
                                if (mgr) {
                                    renaming = null
                                    draft = ""
                                    creating = true
                                } else {
                                    managing = true
                                }
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                    )
                }
            }

            AnimatedContent(
                targetState = bar,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
                label = "groupBar",
            ) { state ->
                when (state) {
                    GroupBar.Select -> DialogButtonBar(
                        negative = DialogButtonBarAction(text = "取消", onClick = { show = false }),
                        positive = DialogButtonBarAction(
                            text = "保存",
                            enabled = !busy,
                            onClick = {
                                result = selected
                                show = false
                            },
                        ),
                    )
                    GroupBar.Manage -> DialogButtonBar(
                        negative = null,
                        positive = DialogButtonBarAction(
                            text = "完成",
                            recommended = true,
                            onClick = { managing = false },
                        ),
                    )
                    GroupBar.Create -> DialogButtonBar(
                        negative = DialogButtonBarAction(
                            text = "取消",
                            onClick = {
                                creating = false
                                draft = ""
                            },
                        ),
                        positive = DialogButtonBarAction(
                            text = "新建",
                            enabled = draft.isNotBlank() && !busy,
                            onClick = ::submitNew,
                        ),
                    )
                    GroupBar.Rename -> DialogButtonBar(
                        negative = DialogButtonBarAction(
                            text = "取消",
                            onClick = {
                                renaming = null
                                renameDraft = ""
                            },
                        ),
                        positive = DialogButtonBarAction(
                            text = "保存",
                            enabled = renameDraft.isNotBlank() && !busy,
                            onClick = ::submitRename,
                        ),
                    )
                }
            }
        }
    }

    deleting?.let { target ->
        ConfirmDialog(
            title = "删除分组",
            message = "确定删除「${target.name}」吗？组里的关注会回到未分组。",
            confirmText = "删除",
            onDismiss = { deleting = null },
            onConfirm = {
                deleting = null
                scope.launch {
                    busy = true
                    runCatching { onDelete(target) }
                        .onSuccess {
                            groups = groups.filterNot { it.gid == target.gid }
                            selected = selected - target.gid
                        }
                        .onFailure { App.toast(it.message ?: "删除分组失败") }
                    busy = false
                }
            },
        )
    }
}

/** 标题与副标题：字号、行高、颜色对齐 COUI 内置标题，只是换成可以交叉淡入的实现。 */
@Composable
private fun GroupDialogHeader(managing: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
    ) {
        AnimatedContent(
            targetState = managing,
            transitionSpec = {
                (fadeIn(tween(200)) +
                    slideInVertically(tween(320, easing = GroupEase)) { -it / 8 }) togetherWith
                    (fadeOut(tween(150)) +
                        slideOutVertically(tween(320, easing = GroupEase)) { it / 8 })
            },
            label = "groupTitle",
        ) { mgr ->
            Text(
                text = if (mgr) "管理分组" else "关注分组",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                fontSize = COUITheme.textStyles.title4.fontSize,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 1.37.em,
                textAlign = TextAlign.Center,
                color = DialogDefaults.titleColor(),
            )
        }
        AnimatedContent(
            targetState = managing,
            transitionSpec = {
                (fadeIn(tween(200, delayMillis = 50)) +
                    slideInVertically(tween(320, easing = GroupEase)) { it / 8 }) togetherWith
                    (fadeOut(tween(150)) +
                        slideOutVertically(tween(320, easing = GroupEase)) { -it / 8 })
            },
            label = "groupSummary",
        ) { mgr ->
            Text(
                text = if (mgr) {
                    "长按上下拖动调整顺序，改名和删除只影响分组本身"
                } else {
                    "勾选要加入的分组，取消勾选即移出"
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(top = 2.dp, bottom = 12.dp),
                fontSize = COUITheme.textStyles.footnote1.fontSize,
                lineHeight = 1.37.em,
                textAlign = TextAlign.Center,
                color = DialogDefaults.summaryColor(),
            )
        }
    }
}

@Composable
private fun GroupEmptyHint(managing: Boolean) {
    AnimatedContent(
        targetState = managing,
        transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
        label = "groupEmpty",
    ) { mgr ->
        Text(
            text = if (mgr) "还没有自建关注分组" else "这个账号还没有自建关注分组，可以在「管理分组」里新建",
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            fontSize = 14.sp,
            color = COUITheme.colorScheme.onSurfaceSecondary,
        )
    }
}

/**
 * 一行分组。勾选态和管理态共用同一行：行尾槽位宽度从 24dp 过渡到 68dp，
 * 勾选框原地缩掉，重命名与删除两个图标依次淡入，所以列表位置不会跳。
 */
@Composable
private fun GroupRow(
    group: ProfileGroup,
    checked: Boolean,
    managing: Boolean,
    busy: Boolean,
    modifier: Modifier = Modifier,
    onToggle: (Boolean) -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val slotWidth by animateDpAsState(
        targetValue = if (managing) 68.dp else 24.dp,
        animationSpec = tween(durationMillis = 340, easing = GroupEase),
        label = "groupSlotWidth",
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (managing) 0f else 1f,
        animationSpec = tween(160, easing = GroupEase),
        label = "groupCheckAlpha",
    )
    val checkScale by animateFloatAsState(
        targetValue = if (managing) 0.72f else 1f,
        animationSpec = tween(300, easing = GroupEase),
        label = "groupCheckScale",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (managing) {
                    Modifier
                } else {
                    Modifier.toggleable(
                        value = checked,
                        interactionSource = null,
                        indication = null,
                        role = Role.Checkbox,
                        onValueChange = onToggle,
                    )
                },
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(group.name, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (group.memberCount > 0) {
                Text(
                    "${group.memberCount} 人",
                    fontSize = 12.sp,
                    color = COUITheme.colorScheme.onSurfaceSecondary,
                )
            }
        }
        Box(
            Modifier
                .width(slotWidth)
                .height(34.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                Modifier.graphicsLayer {
                    alpha = checkAlpha
                    scaleX = checkScale
                    scaleY = checkScale
                },
            ) {
                Checkbox(
                    state = if (checked) ToggleableState.On else ToggleableState.Off,
                    onClick = null,
                )
            }
            Row {
                GroupActionButton(
                    icon = COUIIcons.Rename,
                    label = "重命名",
                    shown = managing,
                    enabled = managing && !busy,
                    order = 0,
                    onClick = onRename,
                )
                GroupActionButton(
                    icon = COUIIcons.Delete,
                    label = "删除",
                    shown = managing,
                    enabled = managing && !busy,
                    order = 1,
                    onClick = onDelete,
                )
            }
        }
    }
}

/**
 * 管理页每行右侧那颗小图标按钮：默认 48dp 的点击框在四连排里太占地方，收到 34dp；
 * 进出管理态时按 [order] 级联淡入，动画结束（alpha 归零）后整颗按钮从组合里移除。
 */
@Composable
private fun GroupActionButton(
    icon: ImageVector,
    label: String,
    shown: Boolean,
    enabled: Boolean,
    order: Int,
    onClick: () -> Unit,
) {
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(
            durationMillis = 220,
            delayMillis = if (shown) order * 22 else 0,
            easing = GroupEase,
        ),
        label = "groupIcon$order",
    )
    if (!shown && progress <= 0.001f) return
    IconButton(
        onClick = onClick,
        enabled = enabled,
        minWidth = 34.dp,
        minHeight = 34.dp,
        modifier = Modifier.graphicsLayer {
            alpha = progress
            translationX = (1f - progress) * 6.dp.toPx()
        },
    ) {
        Icon(icon, label, Modifier.size(18.dp))
    }
}

/** `ajax/profile/detail` 的白名单字段 + 本地已有的基础信息，拼成一张只读表。 */
@Composable
fun ProfileInfoDialog(
    user: User?,
    detail: ProfileDetail?,
    loading: Boolean,
    onEdit: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    var triggerEditOnFinish by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }
    OverlayDialog(
        show = show,
        title = "基本资料",
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                onDismiss()
                if (triggerEditOnFinish) onEdit?.invoke()
            }
        },
    ) {
        Column {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .scrollEndHaptic()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                InfoRow("昵称", user?.name.orEmpty())
                InfoRow("微博 UID", user?.id.orEmpty())
                if (user?.verified == true) InfoRow("认证", "已认证")
                InfoRow("微博", fmtCount(user?.statuses ?: 0))
                InfoRow("关注", fmtCount(user?.friends ?: 0))
                InfoRow("粉丝", fmtCount(user?.followers ?: 0))
                if (detail != null) {
                    InfoRow("性别", detail.gender)
                    InfoRow("生日", detail.birthday)
                    InfoRow("所在地", detail.location)
                    InfoRow("IP 属地", detail.ipLocation)
                    InfoRow("注册时间", detail.createdAt)
                    InfoRow("教育", detail.education)
                    InfoRow("公司", detail.company)
                    InfoRow("阳光信用", detail.credit)
                    InfoRow("标签", detail.labels.joinToString("、"))
                    InfoRow("简介", detail.description.ifBlank { user?.description.orEmpty() })
                } else if (loading) {
                    Text(
                        "正在读取…",
                        fontSize = 14.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    InfoRow("简介", user?.description.orEmpty())
                }
            }
            DialogButtonBar(
                negative = onEdit?.let {
                    DialogButtonBarAction(
                        text = "编辑资料",
                        onClick = {
                            triggerEditOnFinish = true
                            show = false
                        },
                    )
                },
                positive = DialogButtonBarAction(
                    text = "完成",
                    recommended = true,
                    onClick = { show = false },
                ),
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/** 个人主页「编辑资料」底部面板（方案 A · 沉浸画廊型）：顶置主图实时预览、横向胶片带浏览全部已上传背景图、编辑头像/昵称/简介及网页版兜底。 */
@Composable
fun ProfileEditDialog(
    user: User?,
    onOpenWeb: () -> Unit,
    onDismiss: () -> Unit,
    onOpenCover: ((List<Pic>, Int) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val scheme = COUITheme.colorScheme
    val initialName = remember(user?.id) { user?.name.orEmpty() }
    val initialDesc = remember(user?.id) { user?.description.orEmpty() }

    var show by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    var nameDraft by remember(user?.id) { mutableStateOf(initialName) }
    var descDraft by remember(user?.id) { mutableStateOf(initialDesc) }
    var avatarUrl by remember(user?.id) { mutableStateOf(user?.avatar.orEmpty()) }
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    var heroNameFocused by remember { mutableStateOf(false) }
    var heroDescFocused by remember { mutableStateOf(false) }
    var localCoverItems by remember(user?.id, user?.covers) {
        mutableStateOf(
            user?.covers.orEmpty().map { url ->
                ContainerApi.ProfileCoverItem(pid = "", url = url, thumbnail = url)
            },
        )
    }
    var coverLoadError by remember(user?.id) { mutableStateOf<String?>(null) }
    var showVipCoverGate by remember { mutableStateOf(false) }
    var menuCoverIndex by remember { mutableStateOf<Int?>(null) }
    var previewCoverIndex by remember { mutableStateOf<Int?>(null) }
    var pendingDeleteCoverIndex by remember { mutableStateOf<Int?>(null) }
    var updatingCovers by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var uploadingMedia by remember { mutableStateOf(false) }
    var cropUri by remember { mutableStateOf<PlatformUri?>(null) }
    var coverCropUri by remember { mutableStateOf<PlatformUri?>(null) }
    var pendingSave by remember { mutableStateOf<Pair<String?, String?>?>(null) }
    var webFallbackMessage by remember { mutableStateOf<String?>(null) }

    val localCovers = localCoverItems.map { it.url }
    val activeCoverUrl = localCoverItems.firstOrNull()?.url.orEmpty()
    val isNonVipCoverRestricted = (user != null && user.membership == Membership.None) ||
        coverLoadError?.contains("会员") == true

    val avatarPicker = rememberPhotoPicker(maxSelection = 1) { list -> list.firstOrNull()?.let { cropUri = PickedMediaRegistry.register(it) } }
    val coverPicker = rememberPhotoPicker(maxSelection = 1) { list -> list.firstOrNull()?.let { coverCropUri = PickedMediaRegistry.register(it) } }

    val requestUploadCover: () -> Unit = {
        if (!uploadingMedia && !saving && !updatingCovers) {
            if (isNonVipCoverRestricted) {
                showVipCoverGate = true
            } else {
                coverPicker()
            }
        }
    }

    suspend fun ensureCoverItemsWithPids(): List<ContainerApi.ProfileCoverItem>? {
        if (localCoverItems.isNotEmpty() && localCoverItems.all { it.pid.isNotBlank() }) {
            return localCoverItems
        }
        return runCatching { App.repo.myProfileCovers() }
            .onSuccess { fetched ->
                coverLoadError = null
                if (fetched.isNotEmpty()) {
                    localCoverItems = fetched
                }
            }
            .onFailure { err ->
                coverLoadError = err.message ?: "获取背景图列表失败"
            }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() && it.all { item -> item.pid.isNotBlank() } }
    }

    fun applyCoverAsFirst(index: Int) {
        if (updatingCovers || uploadingMedia || saving) return
        if (isNonVipCoverRestricted) {
            showVipCoverGate = true
            return
        }
        if (index == 0) return
        updatingCovers = true
        scope.launch {
            val items = ensureCoverItemsWithPids()
            if (items == null) {
                App.toast(coverLoadError ?: "未获取到背景图 ID，请使用客户端登录后重试")
                updatingCovers = false
                return@launch
            }
            val target = items.getOrNull(index)
            if (target == null) {
                updatingCovers = false
                return@launch
            }
            val reordered = buildList {
                add(target)
                items.forEachIndexed { i, item ->
                    if (i != index) add(item)
                }
            }
            runCatching {
                App.repo.setMyProfileCovers(reordered.map { it.pid })
            }.onSuccess { (serverItems, _) ->
                localCoverItems = if (serverItems.isNotEmpty()) serverItems else reordered
                App.toast("已设为首图")
            }.onFailure { err ->
                val msg = err.message.orEmpty()
                if (msg.contains("会员") || msg.contains("400003") || msg.contains("没有权限")) {
                    showVipCoverGate = true
                } else {
                    App.toast(msg.ifBlank { "设为首图失败" })
                }
            }
            updatingCovers = false
        }
    }

    val openCurrentCover: () -> Unit = {
        if (previewCoverIndex == null) {
            if (localCoverItems.isNotEmpty()) {
                previewCoverIndex = 0
            } else {
                requestUploadCover()
            }
        }
    }

    LaunchedEffect(Unit) {
        show = true
        runCatching { App.repo.syncServerRenameHint() }
        runCatching { App.repo.myProfileCovers() }
            .onSuccess { fetched ->
                coverLoadError = null
                if (fetched.isNotEmpty()) {
                    localCoverItems = fetched
                }
            }
            .onFailure { err ->
                coverLoadError = err.message ?: "获取背景图列表失败"
            }
    }

    val isDark = scheme.background.luminance() < 0.5f
    val sheetBgColor = if (isDark) scheme.background else scheme.surfaceContainer
    val cardColor = if (isDark) scheme.surfaceContainer else scheme.surface

    OverlayBottomSheet(
        show = show,
        title = "编辑资料",
        backgroundColor = sheetBgColor,
        showDragHandle = true,
        allowDismiss = !saving && !uploadingMedia,
        enablePullUp = true,
        enableNestedScroll = true,
        insideMargin = DpSize(14.dp, 0.dp),
        endAction = {
            HighlightedIconButton(
                onClick = { if (!saving && !uploadingMedia) show = false },
                modifier = Modifier.testTag("edit_profile_close"),
            ) {
                Icon(COUIIcons.Close, contentDescription = "关闭", modifier = Modifier.size(20.dp))
            }
        },
        onDismissRequest = { if (!saving && !uploadingMedia) show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                onDismiss()
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .scrollEndHaptic()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 顶置实时预览卡：封面 + 重叠头像（带编辑角标） + 实时昵称/简介
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardColor),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .clickable(enabled = !uploadingMedia && !saving) { openCurrentCover() }
                            .testTag("edit_profile_hero_cover"),
                    ) {
                        if (activeCoverUrl.isNotBlank()) {
                            AsyncImage(
                                model = activeCoverUrl,
                                contentDescription = "当前主页背景图",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Black.copy(alpha = 0.08f),
                                                Color.Black.copy(alpha = 0.36f),
                                            ),
                                        ),
                                    ),
                            )
                            Text(
                                text = "查看当前封面",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.44f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(scheme.onSurface.copy(alpha = 0.06f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "尚未设置主页背景图，点击上传",
                                    fontSize = 12.sp,
                                    color = scheme.onSurfaceSecondary,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clickable(enabled = !uploadingMedia && !saving) { avatarPicker() }
                                .testTag("edit_profile_avatar"),
                        ) {
                            Avatar(avatarUrl, 54.dp)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(scheme.primary)
                                    .border(2.dp, cardColor, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = COUIIcons.Edit,
                                    contentDescription = "更换头像",
                                    tint = Color.White,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            BasicTextField(
                                value = nameDraft,
                                onValueChange = { nameDraft = it.take(30) },
                                enabled = !uploadingMedia && !saving,
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (heroNameFocused) scheme.onSurface else Color.Transparent,
                                ),
                                cursorBrush = SolidColor(scheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        keyboard?.hide()
                                    },
                                ),
                                decorationBox = { inner ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .then(
                                                if (heroNameFocused) {
                                                    Modifier
                                                        .background(scheme.onSurface.copy(alpha = 0.06f))
                                                        .border(1.dp, scheme.primary.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                                } else {
                                                    Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
                                                },
                                            ),
                                    ) {
                                        if (!heroNameFocused || nameDraft.isEmpty()) {
                                            Text(
                                                text = nameDraft.ifBlank { "未填写昵称" },
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (nameDraft.isEmpty()) scheme.onSurfaceSecondary else scheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { heroNameFocused = it.isFocused }
                                    .testTag("edit_profile_hero_name"),
                            )
                            BasicTextField(
                                value = descDraft,
                                onValueChange = { descDraft = it.take(140) },
                                enabled = !uploadingMedia && !saving,
                                singleLine = !heroDescFocused,
                                maxLines = if (heroDescFocused) 4 else 1,
                                textStyle = TextStyle(
                                    fontSize = 12.sp,
                                    color = if (heroDescFocused) scheme.onSurface else Color.Transparent,
                                ),
                                cursorBrush = SolidColor(scheme.primary),
                                decorationBox = { inner ->
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .then(
                                                if (heroDescFocused) {
                                                    Modifier
                                                        .background(scheme.onSurface.copy(alpha = 0.06f))
                                                        .border(1.dp, scheme.primary.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                                } else {
                                                    Modifier.padding(horizontal = 2.dp, vertical = 1.dp)
                                                },
                                            ),
                                    ) {
                                        if (!heroDescFocused || descDraft.isEmpty()) {
                                            Text(
                                                text = when {
                                                    uploadingMedia && !heroDescFocused -> "正在处理上传…"
                                                    else -> descDraft.ifBlank { "暂无简介" }
                                                },
                                                fontSize = 12.sp,
                                                color = scheme.onSurfaceSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        inner()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { heroDescFocused = it.isFocused }
                                    .testTag("edit_profile_hero_desc"),
                            )
                        }
                    }
                }

                // 主页背景图横向胶片带
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "主页背景图",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = when {
                            localCovers.isEmpty() -> "暂无已上传背景图"
                            localCovers.size == 1 -> "共 1 张 · 点按预览"
                            else -> "共 ${localCovers.size} 张 · 点按预览，长按更多"
                        },
                        fontSize = 11.5.sp,
                        color = scheme.onSurfaceSecondary,
                    )
                }

                coverLoadError?.takeIf { it.isNotBlank() }?.let { errMsg ->
                    Text(
                        text = if (errMsg.contains("会员")) {
                            "微博限制：多背景图管理（查看列表/排序/删除）仅对会员用户开放"
                        } else {
                            "背景图管理暂不可用：$errMsg"
                        },
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = scheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp).testTag("edit_profile_cover_limit_hint"),
                    )
                }

                if (localCovers.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardColor)
                            .padding(vertical = 18.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "还没有上传主页背景图",
                            fontSize = 12.5.sp,
                            color = scheme.onSurfaceSecondary,
                        )
                        TextButton(
                            text = "+ 上传第一张背景图",
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            onClick = requestUploadCover,
                            modifier = Modifier.testTag("edit_profile_cover_upload"),
                        )
                    }
                } else {
                    val dashedColor = scheme.onSurfaceSecondary.copy(alpha = 0.45f)
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_cover_strip"),
                        contentPadding = PaddingValues(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(localCovers) { index, url ->
                            val isFirst = index == 0
                            val canDelete = localCoverItems.size > 1
                            val hasMenu = !isFirst || canDelete
                            Box {
                                Box(
                                    modifier = Modifier
                                        .size(width = 86.dp, height = 62.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .then(
                                            if (isFirst) {
                                                Modifier.border(2.dp, scheme.primary, RoundedCornerShape(12.dp))
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .combinedClickable(
                                            enabled = !uploadingMedia && !saving && !updatingCovers && previewCoverIndex == null,
                                            onClick = { previewCoverIndex = index },
                                            onLongClick = if (hasMenu) {
                                                {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    menuCoverIndex = index
                                                }
                                            } else {
                                                null
                                            },
                                        )
                                        .testTag("edit_profile_cover_item_$index"),
                                ) {
                                    AsyncImage(
                                        model = url,
                                        contentDescription = "背景图 ${index + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    Text(
                                        text = if (isFirst) "首图" else "${index + 1}",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(4.dp)
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(if (isFirst) scheme.primary else Color.Black.copy(alpha = 0.56f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }

                                if (hasMenu) {
                                    OverlayListPopup(
                                        show = menuCoverIndex == index,
                                        popupPositionProvider = ListPopupDefaults.DropdownPositionProvider,
                                        alignment = PopupPositionProvider.Align.BottomStart,
                                        onDismissRequest = { if (menuCoverIndex == index) menuCoverIndex = null },
                                    ) {
                                        val dismiss = LocalDismissState.current
                                        val optionSize = (if (!isFirst) 1 else 0) + (if (canDelete) 1 else 0)
                                        var optionIdx = 0
                                        ListPopupColumn {
                                            if (!isFirst) {
                                                DropdownImpl(
                                                    item = DropdownItem(
                                                        text = "设为首图",
                                                        icon = { iconModifier ->
                                                            Icon(
                                                                imageVector = COUIIcons.Ok,
                                                                contentDescription = null,
                                                                tint = scheme.onSurfaceContainer,
                                                                modifier = iconModifier,
                                                            )
                                                        },
                                                    ),
                                                    optionSize = optionSize,
                                                    isSelected = false,
                                                    index = optionIdx++,
                                                    onSelectedIndexChange = {
                                                        dismiss?.invoke()
                                                        menuCoverIndex = null
                                                        applyCoverAsFirst(index)
                                                    },
                                                )
                                            }
                                            if (canDelete) {
                                                DropdownImpl(
                                                    item = DropdownItem(
                                                        text = "删除",
                                                        icon = { iconModifier ->
                                                            Icon(
                                                                imageVector = COUIIcons.Delete,
                                                                contentDescription = null,
                                                                tint = scheme.error,
                                                                modifier = iconModifier,
                                                            )
                                                        },
                                                    ),
                                                    dropdownColors = DropdownDefaults.dropdownColors(contentColor = scheme.error),
                                                    optionSize = optionSize,
                                                    isSelected = false,
                                                    index = optionIdx,
                                                    onSelectedIndexChange = {
                                                        dismiss?.invoke()
                                                        menuCoverIndex = null
                                                        if (isNonVipCoverRestricted) {
                                                            showVipCoverGate = true
                                                        } else {
                                                            pendingDeleteCoverIndex = index
                                                        }
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item(key = "add_cover") {
                            Box(
                                modifier = Modifier
                                    .size(width = 86.dp, height = 62.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(cardColor)
                                    .drawBehind {
                                        drawRoundRect(
                                            color = dashedColor,
                                            style = Stroke(
                                                width = 1.5.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                                            ),
                                            cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                                        )
                                    }
                                    .clickable(enabled = !uploadingMedia && !saving && !updatingCovers) { requestUploadCover() }
                                    .testTag("edit_profile_cover_upload"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = COUIIcons.Add,
                                        contentDescription = "上传新背景图",
                                        tint = scheme.onSurfaceSecondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "上传新图",
                                        fontSize = 10.5.sp,
                                        color = scheme.onSurfaceSecondary,
                                    )
                                }
                            }
                        }
                    }
                }

                // 昵称与个人简介卡片
                val renameVersion = App.profileRenameVersion
                val renameUid = user?.id.orEmpty().ifBlank { runCatching { App.repo.session?.uid.orEmpty() }.getOrDefault("") }
                val renameRecord = remember(renameUid, renameVersion) {
                    runCatching { App.store.profileRenameRecord(renameUid) }.getOrDefault(ProfileRenameRecord())
                }
                val renameStatus = remember(renameRecord, user?.membership) {
                    computeProfileRenameStatus(renameRecord, user?.membership ?: Membership.None)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardColor)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextField(
                        value = nameDraft,
                        onValueChange = { nameDraft = it.take(30) },
                        label = "昵称",
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = { nameDraft = initialName },
                                enabled = !saving && nameDraft != initialName,
                                modifier = Modifier.testTag("edit_profile_name_restore"),
                            ) {
                                Icon(
                                    imageVector = COUIIcons.Undo,
                                    contentDescription = "恢复昵称",
                                    modifier = Modifier.size(18.dp),
                                    tint = if (!saving && nameDraft != initialName) {
                                        scheme.primary
                                    } else {
                                        scheme.onSurfaceSecondary.copy(alpha = 0.4f)
                                    },
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_name"),
                    )

                    Text(
                        text = renameStatus.summary,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = if (renameStatus.limited) scheme.error else scheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp).testTag("edit_profile_name_hint"),
                    )

                    TextField(
                        value = descDraft,
                        onValueChange = { descDraft = it.take(140) },
                        label = "个人简介 (${descDraft.length}/140)",
                        singleLine = false,
                        maxLines = 4,
                        trailingIcon = if (descDraft != initialDesc) {
                            {
                                IconButton(
                                    onClick = { descDraft = initialDesc },
                                    enabled = !saving,
                                    modifier = Modifier.testTag("edit_profile_desc_restore"),
                                ) {
                                    Icon(
                                        imageVector = COUIIcons.Undo,
                                        contentDescription = "恢复简介",
                                        modifier = Modifier.size(18.dp),
                                        tint = scheme.primary,
                                    )
                                }
                            }
                        } else null,
                        modifier = Modifier.fillMaxWidth().testTag("edit_profile_desc"),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    text = "取消",
                    onClick = { if (!saving && !uploadingMedia) show = false },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = if (saving) "保存中…" else "保存修改",
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = {
                        if (saving || uploadingMedia) return@TextButton
                        val nextName = nameDraft.trim()
                        val nextDesc = descDraft.trim()
                        if (nextName.isEmpty()) {
                            App.toast("昵称不能为空")
                            return@TextButton
                        }
                        val nameArg = if (nextName != initialName) nextName else null
                        val descArg = if (nextDesc != initialDesc) nextDesc else null
                        if (nameArg == null && descArg == null) {
                            show = false
                            return@TextButton
                        }
                        pendingSave = nameArg to descArg
                    },
                    modifier = Modifier.weight(1f).testTag("edit_profile_save"),
                )
            }

            Text(
                text = "更多完整资料 → 前往微博网页版",
                fontSize = 12.sp,
                color = scheme.primary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        show = false
                        onOpenWeb()
                    }
                    .padding(vertical = 4.dp),
            )
        }
    }

    pendingSave?.let { (nameArg, descArg) ->
        val summaryLines = buildList {
            if (nameArg != null) add("昵称改为「$nameArg」")
            if (descArg != null) add("简介更新为「${descArg.ifBlank { "（清空）" }}」")
        }.joinToString("，")
        ConfirmDialog(
            title = "确认保存资料",
            message = "确定将$summaryLines 并同步到微博账号吗？",
            confirmText = "确认保存",
            onDismiss = { pendingSave = null },
            onConfirm = {
                pendingSave = null
                if (!saving) {
                    saving = true
                    scope.launch {
                        runCatching {
                            App.repo.updateProfileBasic(
                                screenName = nameArg,
                                description = descArg,
                                membership = user?.membership ?: Membership.None,
                            )
                        }.onSuccess {
                            App.toast("资料已同步到微博")
                            show = false
                        }.onFailure { err ->
                            App.toast(err.message ?: "修改资料失败")
                        }
                        saving = false
                    }
                }
            },
        )
    }

    cropUri?.let { uri ->
        AvatarCropDialog(
            sourceUri = uri,
            uploading = uploadingMedia,
            onDismiss = { if (!uploadingMedia) cropUri = null },
            onConfirm = { bytes, cropWidth ->
                if (!uploadingMedia) {
                    uploadingMedia = true
                    scope.launch {
                        runCatching {
                            App.repo.updateAvatar(bytes = bytes, cropWidth = cropWidth)
                        }.onSuccess { updated ->
                            cropUri = null
                            if (updated.avatar.isNotBlank()) avatarUrl = updated.avatar
                            App.toast("头像已更新")
                        }.onFailure { err ->
                            if (err is ProfileWebFallbackException) {
                                cropUri = null
                                webFallbackMessage = err.message
                            } else {
                                App.toast(err.message ?: "更换头像失败")
                            }
                        }
                        uploadingMedia = false
                    }
                }
            },
        )
    }

    coverCropUri?.let { uri ->
        CoverCropDialog(
            sourceUri = uri,
            uploading = uploadingMedia,
            onDismiss = { if (!uploadingMedia) coverCropUri = null },
            onConfirm = { bytes ->
                if (!uploadingMedia) {
                    uploadingMedia = true
                    scope.launch {
                        runCatching {
                            App.repo.updateCover(bytes = bytes)
                        }.onSuccess { updated ->
                            coverCropUri = null
                            val fetched = runCatching { App.repo.myProfileCovers() }.getOrDefault(emptyList())
                            if (fetched.isNotEmpty()) {
                                localCoverItems = fetched
                            } else if (updated.covers.isNotEmpty()) {
                                localCoverItems = updated.covers.map { url ->
                                    ContainerApi.ProfileCoverItem(pid = "", url = url, thumbnail = url)
                                }
                            }
                            App.toast("背景图已更新")
                        }.onFailure { err ->
                            val msg = err.message.orEmpty()
                            when {
                                err is ProfileWebFallbackException -> {
                                    coverCropUri = null
                                    webFallbackMessage = err.message
                                }
                                msg.contains("会员") || msg.contains("400003") || msg.contains("没有权限") -> {
                                    coverCropUri = null
                                    showVipCoverGate = true
                                }
                                else -> App.toast(msg.ifBlank { "更换背景图失败" })
                            }
                        }
                        uploadingMedia = false
                    }
                }
            },
        )
    }

    webFallbackMessage?.let { msg ->
        ConfirmDialog(
            title = "未能直接修改",
            message = "$msg。是否打开微博网页版编辑资料？",
            confirmText = "打开网页版",
            onDismiss = { webFallbackMessage = null },
            onConfirm = {
                webFallbackMessage = null
                show = false
                onOpenWeb()
            },
        )
    }

    previewCoverIndex?.let { initialIdx ->
        if (localCoverItems.isNotEmpty()) {
            val safeIdx = initialIdx.coerceIn(0, localCoverItems.lastIndex)
            CoverPreviewLightboxDialog(
                covers = localCovers,
                initialIndex = safeIdx,
                onDismiss = { previewCoverIndex = null },
            )
        }
    }

    pendingDeleteCoverIndex?.let { delIdx ->
        ConfirmDialog(
            title = "删除主页背景图",
            message = "确定删除这张主页背景图吗？删除后将立即同步到微博。",
            confirmText = "删除",
            onDismiss = { if (!updatingCovers) pendingDeleteCoverIndex = null },
            onConfirm = {
                if (updatingCovers) return@ConfirmDialog
                pendingDeleteCoverIndex = null
                updatingCovers = true
                scope.launch {
                    val items = ensureCoverItemsWithPids()
                    if (items == null) {
                        App.toast(coverLoadError ?: "未获取到背景图 ID，请使用客户端登录后重试")
                        updatingCovers = false
                        return@launch
                    }
                    if (items.size <= 1) {
                        App.toast("至少保留 1 张主页背景图")
                        updatingCovers = false
                        return@launch
                    }
                    val remaining = items.filterIndexed { i, _ -> i != delIdx }
                    if (remaining.isEmpty()) {
                        App.toast("至少保留 1 张主页背景图")
                        updatingCovers = false
                        return@launch
                    }
                    runCatching {
                        App.repo.setMyProfileCovers(remaining.map { it.pid })
                    }.onSuccess { (serverItems, _) ->
                        localCoverItems = if (serverItems.isNotEmpty()) serverItems else remaining
                        App.toast("已删除背景图")
                    }.onFailure { err ->
                        val msg = err.message.orEmpty()
                        if (msg.contains("会员") || msg.contains("400003") || msg.contains("没有权限")) {
                            showVipCoverGate = true
                        } else {
                            App.toast(msg.ifBlank { "删除背景图失败" })
                        }
                    }
                    updatingCovers = false
                }
            },
        )
    }

    if (showVipCoverGate) {
        ConfirmDialog(
            title = "仅限微博会员",
            message = "微博限制：仅微博会员可使用多背景图管理（上传新背景图、设为首图与删除）。你仍可前往微博网页版查看或调整。",
            confirmText = "打开网页版",
            onDismiss = { showVipCoverGate = false },
            onConfirm = {
                showVipCoverGate = false
                show = false
                onOpenWeb()
            },
        )
    }
}

/** 渲染在底部面板之上的纯全屏背景图预览弹窗（点按缩略图只预览，管理操作在缩略图原地长按菜单中完成）。 */
@Composable
private fun CoverPreviewLightboxDialog(
    covers: List<String>,
    initialIndex: Int,
    onDismiss: () -> Unit,
) {
    val pagerState = rememberPagerState(initialPage = initialIndex, pageCount = { covers.size })
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .clickable(onClick = onDismiss),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        model = covers[page],
                        contentDescription = "背景图 ${page + 1}",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${covers.size}",
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                HighlightedIconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("cover_preview_close"),
                ) {
                    Icon(
                        imageVector = COUIIcons.Close,
                        contentDescription = "关闭预览",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}

/** 个人主页二维码：内容是 `https://weibo.com/u/<uid>`，官方客户端扫出来就是同一个人。 */
@Composable
fun ProfileQrDialog(user: User?, url: String, onDismiss: () -> Unit) {
    var show by remember { mutableStateOf(false) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }
    OverlayDialog(
        show = show,
        title = "二维码",
        summary = user?.name?.takeIf { it.isNotBlank() },
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                onDismiss()
            }
        },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            QrCodeImage(url, 190.dp, Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                url,
                fontSize = 12.sp,
                color = COUITheme.colorScheme.onSurfaceSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            DialogButtonBar(
                negative = null,
                positive = DialogButtonBarAction(
                    text = "完成",
                    recommended = true,
                    onClick = { show = false },
                ),
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    if (value.isBlank()) return
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
        Text(
            label,
            fontSize = 13.sp,
            color = COUITheme.colorScheme.onSurfaceSecondary,
            modifier = Modifier.padding(end = 12.dp),
        )
        Text(value, fontSize = 14.sp, modifier = Modifier.weight(1f))
    }
}
