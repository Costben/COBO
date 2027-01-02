package com.cobo.app.screen

import com.cobo.app.generated.resources.Res
import com.cobo.app.generated.resources.ic_live_photo
import com.cobo.app.platform.PickedMediaRegistry
import com.cobo.app.platform.PlatformBackHandler
import com.cobo.app.platform.PlatformUri
import com.cobo.app.platform.ioDispatcher
import com.cobo.app.platform.rememberPhotoPicker
import org.jetbrains.compose.resources.painterResource as kmpPainterResource

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import com.cobo.app.App
import com.cobo.app.data.MotionPhotoParser
import com.cobo.app.data.Pic
import com.cobo.app.data.PublishSuperTopic
import com.cobo.app.data.Repo
import com.cobo.app.data.StatusMemory
import com.cobo.app.data.WeiboVisibility
import com.cobo.app.data.applyComposerReplacement
import com.cobo.app.data.cleanSuperTopicTitle
import com.cobo.app.data.detectComposerTrigger
import com.cobo.app.data.editableStatusText
import com.cobo.app.data.normalizePublishSuperTopicId
import com.cobo.app.data.toWeiboVisibility
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.components.ActionIcon
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.ComposerSuggestPanel
import com.cobo.app.ui.components.LoadingState
import com.cobo.app.ui.components.MentionHighlightVisualTransformation
import com.cobo.app.ui.components.SuperTopicPickerSheet
import com.cobo.app.ui.components.VisibilityPickerDialog
import com.cobo.app.ui.components.VisibilityPill
import com.cobo.app.ui.components.WeiboEmojiPanel
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Scaffold
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Image
import io.github.suqi8.coui.kmp.overlay.OverlayBottomSheet
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.hypot
import kotlin.math.roundToInt

internal const val PUBLISH_GRID_COLUMNS = 3
internal const val PUBLISH_GRID_HYSTERESIS_FRACTION = 0.18f

internal data class PublishGridPoint(
    val x: Float,
    val y: Float,
)

internal fun remainingPublishMediaCount(maxCount: Int, currentCount: Int): Int =
    (maxCount - currentCount).coerceAtLeast(0)

internal fun publishGridRowCount(
    itemCount: Int,
    maxCount: Int,
    columns: Int = PUBLISH_GRID_COLUMNS,
): Int {
    if (columns <= 0) return 0
    val slotCount = if (itemCount < maxCount) itemCount + 1 else itemCount
    if (slotCount <= 0) return 0
    return (slotCount + columns - 1) / columns
}

internal fun publishGridSlotOffset(
    index: Int,
    cellSizePx: Float,
    spacingPx: Float,
    columns: Int = PUBLISH_GRID_COLUMNS,
): PublishGridPoint {
    val step = cellSizePx + spacingPx
    val col = index % columns
    val row = index / columns
    return PublishGridPoint(x = col * step, y = row * step)
}

internal fun publishGridSlotCenter(
    index: Int,
    cellSizePx: Float,
    spacingPx: Float,
    columns: Int = PUBLISH_GRID_COLUMNS,
): PublishGridPoint {
    val topLeft = publishGridSlotOffset(index, cellSizePx, spacingPx, columns)
    val half = cellSizePx / 2f
    return PublishGridPoint(x = topLeft.x + half, y = topLeft.y + half)
}

internal fun hitTestPublishImageIndex(
    x: Float,
    y: Float,
    itemCount: Int,
    cellSizePx: Float,
    spacingPx: Float,
    columns: Int = PUBLISH_GRID_COLUMNS,
): Int? {
    if (itemCount < 2 || cellSizePx <= 0f || spacingPx < 0f || columns <= 0) return null
    if (x < 0f || y < 0f) return null
    val step = cellSizePx + spacingPx
    val col = (x / step).toInt()
    val row = (y / step).toInt()
    if (col !in 0 until columns) return null
    if (x - col * step > cellSizePx || y - row * step > cellSizePx) return null
    val index = row * columns + col
    return index.takeIf { it in 0 until itemCount }
}

internal fun resolvePublishGridTargetIndex(
    pointerX: Float,
    pointerY: Float,
    currentIndex: Int,
    itemCount: Int,
    maxCount: Int,
    cellSizePx: Float,
    spacingPx: Float,
    columns: Int = PUBLISH_GRID_COLUMNS,
    hysteresisFraction: Float = PUBLISH_GRID_HYSTERESIS_FRACTION,
): Int {
    if (itemCount < 2 || cellSizePx <= 0f || spacingPx < 0f || columns <= 0) return currentIndex
    if (currentIndex !in 0 until itemCount) return currentIndex
    val totalRows = publishGridRowCount(itemCount, maxCount, columns)
    if (totalRows <= 0) return currentIndex
    val step = cellSizePx + spacingPx
    val gridWidth = (columns * step - spacingPx).coerceAtLeast(0f)
    val gridHeight = (totalRows * step - spacingPx).coerceAtLeast(0f)
    val clampedX = pointerX.coerceIn(0f, gridWidth)
    val clampedY = pointerY.coerceIn(0f, gridHeight)
    val col = (clampedX / step).toInt().coerceIn(0, columns - 1)
    val row = (clampedY / step).toInt().coerceIn(0, totalRows - 1)
    val rawSlot = row * columns + col
    if (rawSlot !in 0 until itemCount || rawSlot == currentIndex) return currentIndex

    val hysteresisPx = step * hysteresisFraction.coerceAtLeast(0f)
    val currentCenter = publishGridSlotCenter(currentIndex, cellSizePx, spacingPx, columns)
    val candidateCenter = publishGridSlotCenter(rawSlot, cellSizePx, spacingPx, columns)
    val currentDist = hypot(clampedX - currentCenter.x, clampedY - currentCenter.y)
    val candidateDist = hypot(clampedX - candidateCenter.x, clampedY - candidateCenter.y)
    return if (currentDist - candidateDist > hysteresisPx) rawSlot else currentIndex
}

internal fun <T> movePublishGridItem(
    items: List<T>,
    fromIndex: Int,
    toIndex: Int,
): List<T> {
    if (items.size < 2) return items
    if (fromIndex !in items.indices || toIndex !in items.indices) return items
    if (fromIndex == toIndex) return items
    return items.toMutableList().apply {
        add(toIndex, removeAt(fromIndex))
    }
}

private sealed interface ComposerMediaItem {
    val key: String

    data class Existing(val pic: Pic, override val key: String) : ComposerMediaItem
    data class Local(val uri: PlatformUri) : ComposerMediaItem {
        override val key: String get() = "local:$uri"
    }
}

private fun List<Pic>.toExistingComposerMedia(): List<ComposerMediaItem.Existing> =
    filter { !it.isVideo }.mapIndexed { index, pic ->
        val token = pic.resolvedPicId().ifBlank { pic.thumb.ifBlank { pic.large } }
        ComposerMediaItem.Existing(pic = pic, key = "existing:$index:$token")
    }

@Composable
fun PublishScreen(
    nav: NavState,
    draft: String = "",
    editStatusId: String? = null,
    editStatusMid: String = "",
    initialMediaUris: List<String> = emptyList(),
    initialSuperTopicId: String = "",
    initialSuperTopicTitle: String = "",
) {
    val isEditMode = !editStatusId.isNullOrBlank()
    val initialStatus = remember(editStatusId, editStatusMid) {
        if (editStatusId.isNullOrBlank()) {
            null
        } else {
            App.repo.editedStatus(editStatusId, editStatusMid)
                ?: StatusMemory.find(editStatusId)
                ?: StatusMemory.find(editStatusMid)
        }
    }
    val initialText = remember(draft, editStatusId, initialStatus) {
        if (isEditMode) editableStatusText(initialStatus?.textHtml) else draft
    }

    val scope = rememberCoroutineScope()
    val pageScrollState = rememberScrollState()
    BindScrollToTop(pageScrollState)

    var editingStatus by remember(editStatusId, editStatusMid) { mutableStateOf(initialStatus) }
    var loadingEditTarget by remember(editStatusId) { mutableStateOf(isEditMode && initialStatus == null) }
    var userEditedText by remember(editStatusId) { mutableStateOf(false) }
    var userEditedMedia by remember(editStatusId) { mutableStateOf(false) }
    var userEditedVisibility by remember(editStatusId) { mutableStateOf(false) }
    var isDraggingMedia by remember(editStatusId) { mutableStateOf(false) }
    var deferredFreshPics by remember(editStatusId) { mutableStateOf<List<Pic>?>(null) }

    var field by rememberSaveable(editStatusId, draft, initialMediaUris, stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initialText, TextRange(initialText.length)))
    }
    var mediaItems by remember(editStatusId, initialMediaUris) {
        mutableStateOf<List<ComposerMediaItem>>(
            if (isEditMode) {
                initialStatus?.pics.orEmpty().toExistingComposerMedia()
            } else {
                initialMediaUris.distinct().take(9).map { ComposerMediaItem.Local(PlatformUri(it)) }
            },
        )
    }
    var liveDetected by remember(editStatusId) { mutableStateOf<Map<PlatformUri, Boolean>>(emptyMap()) }
    var liveEnabled by remember(editStatusId) {
        mutableStateOf(
            if (isEditMode) {
                initialStatus?.pics.orEmpty()
                    .toExistingComposerMedia()
                    .filter { it.pic.isLive }
                    .associate { it.key to true }
            } else {
                emptyMap()
            },
        )
    }
    var publishing by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var emojiOpen by remember { mutableStateOf(false) }
    var visibility by remember(editStatusId) {
        mutableStateOf(
            if (isEditMode) initialStatus?.visibility.toWeiboVisibility() else WeiboVisibility.Public,
        )
    }
    var visibilityDialog by remember { mutableStateOf(false) }
    val superTopicFeatureEnabled = !isEditMode && (App.settings.publishSuperTopicEnabled || initialSuperTopicId.isNotBlank())
    var selectedSuperTopic by remember(editStatusId, initialSuperTopicId, initialSuperTopicTitle) {
        val normalizedId = if (isEditMode) null else normalizePublishSuperTopicId(initialSuperTopicId)
        val initialTopic = normalizedId?.let { id ->
            PublishSuperTopic(
                containerId = id,
                title = cleanSuperTopicTitle(initialSuperTopicTitle).ifBlank { initialSuperTopicTitle.trim() },
                syncToTimeline = true,
            )
        }
        mutableStateOf(initialTopic)
    }
    var superTopicSheetOpen by remember { mutableStateOf(false) }
    val supportsLivePhoto = remember(App.repo.session, App.settings.publishDeviceMode, isEditMode) {
        if (isEditMode) App.repo.supportsEditStatus() else App.repo.supportsLivePhotoPublish()
    }
    val supportsEdit = remember(App.repo.session) { App.repo.supportsEditStatus() }
    val maxMediaCount = if (isEditMode && editingStatus?.retweeted != null) 1 else 9

    LaunchedEffect(selectedSuperTopic?.containerId) {
        val current = selectedSuperTopic ?: return@LaunchedEffect
        if (current.title.isNotBlank()) return@LaunchedEffect
        val fetched = runCatching { App.repo.superTopic(current.containerId).info.title }.getOrNull()
            ?.let { cleanSuperTopicTitle(it).ifBlank { it.trim() } }
            ?.takeIf { it.isNotBlank() && it != "超话" }
        if (!fetched.isNullOrBlank() && selectedSuperTopic?.containerId == current.containerId) {
            selectedSuperTopic = selectedSuperTopic?.copy(title = fetched)
        }
    }

    LaunchedEffect(editStatusId, editStatusMid) {
        if (!isEditMode || editStatusId.isNullOrBlank()) return@LaunchedEffect
        try {
            val fresh = App.repo.detail(editStatusId, force = true)
            if (fresh != null) {
                editingStatus = fresh
                if (!userEditedText) {
                    val freshText = editableStatusText(fresh.textHtml)
                    field = TextFieldValue(freshText, TextRange(freshText.length))
                }
                if (!userEditedMedia) {
                    if (isDraggingMedia) {
                        deferredFreshPics = fresh.pics
                    } else {
                        val existing = fresh.pics.toExistingComposerMedia()
                        mediaItems = existing
                        liveEnabled = existing
                            .filter { it.pic.isLive }
                            .associate { it.key to true } + liveEnabled
                    }
                }
                if (!userEditedVisibility) {
                    val mapped = fresh.visibility.toWeiboVisibility()
                    visibility = if (mapped is WeiboVisibility.Group && mapped.groupName.isBlank()) {
                        val groupTitle = runCatching {
                            App.repo.followGroups().firstOrNull { it.gid == mapped.listId }?.title
                        }.getOrNull().orEmpty()
                        if (groupTitle.isNotBlank()) mapped.copy(groupName = groupTitle) else mapped
                    } else {
                        mapped
                    }
                }
            } else if (editingStatus == null) {
                error = "未获取到微博详情"
            }
        } catch (t: Throwable) {
            if (editingStatus == null) {
                error = t.message ?: "加载微博详情失败"
            }
        } finally {
            loadingEditTarget = false
        }
    }

    LaunchedEffect(isDraggingMedia, deferredFreshPics, userEditedMedia) {
        val pendingPics = deferredFreshPics ?: return@LaunchedEffect
        if (userEditedMedia) {
            deferredFreshPics = null
            return@LaunchedEffect
        }
        if (isDraggingMedia) return@LaunchedEffect
        deferredFreshPics = null
        val existing = pendingPics.toExistingComposerMedia()
        mediaItems = existing
        liveEnabled = existing
            .filter { it.pic.isLive }
            .associate { it.key to true } + liveEnabled
    }

    LaunchedEffect(mediaItems, supportsLivePhoto) {
        val currentLocalUris = mediaItems.filterIsInstance<ComposerMediaItem.Local>().map { it.uri }.toSet()
        val currentKeys = mediaItems.map { it.key }.toSet()
        if (liveDetected.keys.any { it !in currentLocalUris }) {
            liveDetected = liveDetected.filterKeys { it in currentLocalUris }
        }
        if (liveEnabled.keys.any { it !in currentKeys }) {
            liveEnabled = liveEnabled.filterKeys { it in currentKeys }
        }
        val pending = currentLocalUris.filter { it !in liveDetected }
        if (pending.isNotEmpty()) {
            val inspected = withContext(ioDispatcher) {
                pending.associateWith { uri ->
                    MotionPhotoParser.inspect(App.context, uri).hasMotionPhoto
                }
            }
            liveDetected = liveDetected + inspected
            val newEnabled = inspected
                .filterValues { it }
                .entries
                .associate { (uri, _) -> ComposerMediaItem.Local(uri).key to supportsLivePhoto }
            if (newEnabled.isNotEmpty()) {
                liveEnabled = newEnabled + liveEnabled
            }
        }
    }

    val activeTrigger = remember(field.text, field.selection) {
        detectComposerTrigger(field.text, field.selection.end)
    }

    fun insertAtSelection(snippet: String, cursorBack: Int = 0) {
        val current = field.text
        val start = field.selection.min.coerceIn(0, current.length)
        val end = field.selection.max.coerceIn(start, current.length)
        val next = buildString {
            append(current, 0, start)
            append(snippet)
            append(current, end, current.length)
        }
        val nextPos = (start + snippet.length - cursorBack).coerceIn(0, next.length)
        userEditedText = true
        field = TextFieldValue(next, TextRange(nextPos))
    }

    val remainingMediaCount = remainingPublishMediaCount(maxMediaCount, mediaItems.size)
    val picker = rememberPhotoPicker(maxSelection = remainingMediaCount.coerceAtLeast(1)) { picked ->
        val uris = picked.map { PickedMediaRegistry.register(it) }
        if (uris.isNotEmpty()) {
            userEditedMedia = true
            val existingLocal = mediaItems.filterIsInstance<ComposerMediaItem.Local>().map { it.uri }.toSet()
            val additions = uris.distinct().filter { it !in existingLocal }.map { ComposerMediaItem.Local(it) }
            mediaItems = (mediaItems + additions).take(maxMediaCount)
        }
    }

    fun openPhotoPicker() {
        if (remainingMediaCount <= 0) {
            App.toast("最多只能选择 $maxMediaCount 张图片")
            return
        }
        picker()
    }

    fun leave() {
        if (!isEditMode && field.text.isNotBlank()) App.store.addDraft(field.text)
        nav.pop()
    }

    PlatformBackHandler {
        if (!publishing) leave()
    }

    val canSubmit = !publishing &&
        !loadingEditTarget &&
        (!isEditMode || (supportsEdit && editingStatus != null)) &&
        (field.text.isNotBlank() || mediaItems.isNotEmpty() || (isEditMode && editingStatus?.retweeted != null))

    Scaffold(
        containerColor = pageSurfaceColor(),
        topBar = {
            PinnedBarDensity {
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(ownerKey = "publish", topButtons = listOf(backRailButton { leave() }))
                SmallTopAppBar(
                    color = pageContainerColor(),
                    title = if (isEditMode) "编辑微博" else "发微博",
                    navigationIcon = { if (!railActive) BackIconButton { leave() } },
                    actions = {
                        TextButton(
                            text = when {
                                isEditMode && publishing -> "保存中…"
                                isEditMode -> "保存"
                                publishing -> "发布中…"
                                else -> "发布"
                            },
                            modifier = Modifier.testTag("publish_send"),
                            enabled = canSubmit,
                            onClick = {
                                scope.launch {
                                    publishing = true
                                    error = null
                                    try {
                                        val activeTopic = if (isEditMode) null else selectedSuperTopic
                                        val resolvedTopic = if (activeTopic != null && activeTopic.title.isBlank()) {
                                            val fetched = runCatching { App.repo.superTopic(activeTopic.containerId).info.title }
                                                .getOrNull()
                                                ?.let { cleanSuperTopicTitle(it).ifBlank { it.trim() } }
                                                ?.takeIf { it.isNotBlank() && it != "超话" }
                                            if (fetched.isNullOrBlank()) {
                                                throw IllegalStateException("正在获取超话名称，请稍候再试")
                                            }
                                            activeTopic.copy(title = fetched).also { selectedSuperTopic = it }
                                        } else {
                                            activeTopic
                                        }
                                        val localItems = mediaItems.filterIsInstance<ComposerMediaItem.Local>()
                                        val uploadedByKey = HashMap<String, String>(localItems.size)
                                        localItems.forEachIndexed { index, item ->
                                            val isMotionPhoto = liveDetected[item.uri] ?: withContext(ioDispatcher) {
                                                MotionPhotoParser.inspect(App.context, item.uri).hasMotionPhoto
                                            }
                                            val sendAsLive = isMotionPhoto &&
                                                supportsLivePhoto &&
                                                (liveEnabled[item.key] ?: true)
                                            progress = if (sendAsLive) {
                                                "上传实况图 ${index + 1}/${localItems.size}"
                                            } else {
                                                "上传图片 ${index + 1}/${localItems.size}"
                                            }
                                            uploadedByKey[item.key] = App.repo.uploadImage(
                                                uri = item.uri,
                                                asLivePhoto = sendAsLive,
                                                preferDesktop = resolvedTopic != null,
                                                forPublish = !isEditMode,
                                            )
                                        }
                                        if (isEditMode) {
                                            val target = editingStatus ?: throw IllegalStateException("未获取到微博详情")
                                            val entries = mediaItems.mapNotNull { item ->
                                                when (item) {
                                                    is ComposerMediaItem.Existing -> Repo.EditableStatusMedia.Existing(
                                                        pic = item.pic,
                                                        keepLive = item.pic.isLive && (liveEnabled[item.key] ?: true),
                                                    )
                                                    is ComposerMediaItem.Local -> uploadedByKey[item.key]?.let {
                                                        Repo.EditableStatusMedia.Uploaded(it)
                                                    }
                                                }
                                            }
                                            progress = "正在保存…"
                                            App.repo.editStatus(
                                                status = target,
                                                text = field.text.trim(),
                                                mediaEntries = entries,
                                                visible = visibility.code,
                                                listId = visibility.listId,
                                            )
                                            App.toast("已保存修改")
                                            nav.pop()
                                        } else {
                                            val ids = mediaItems.mapNotNull { uploadedByKey[it.key] }
                                            progress = "正在发布…"
                                            App.repo.publish(
                                                text = field.text.trim(),
                                                picIds = ids,
                                                visible = if (resolvedTopic != null) 0 else visibility.code,
                                                listId = if (resolvedTopic != null) null else visibility.listId,
                                                superTopic = resolvedTopic,
                                            )
                                            App.toast("发布成功")
                                            App.notifyPublished()
                                            nav.pop()
                                        }
                                    } catch (t: Throwable) {
                                        val actionLabel = if (isEditMode) "保存" else "发布"
                                        val msg = t.message ?: if (isEditMode) "保存失败" else "发布失败"
                                        error = msg
                                        if (!App.requestRiskVerify(t, actionLabel)) {
                                            App.toast(msg)
                                        }
                                    } finally {
                                        progress = ""
                                        publishing = false
                                    }
                                }
                            },
                        )
                    },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .scrollEndHaptic()
                .verticalScroll(pageScrollState, enabled = !isDraggingMedia)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            if (loadingEditTarget) {
                LoadingState()
            }
            if (isEditMode && !supportsEdit) {
                Text(
                    "网页登录暂不支持编辑微博，请使用客户端登录后再试",
                    fontSize = 12.sp,
                    color = COUITheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            val mentionHighlightColor = COUITheme.colorScheme.primary
            TextField(
                value = field,
                onValueChange = {
                    userEditedText = true
                    field = it
                },
                modifier = Modifier.fillMaxWidth().testTag("publish_input"),
                label = if (isEditMode) "修改微博内容…" else "分享新鲜事…",
                backgroundMode = TextFieldMode.Line,
                minLines = 7,
                maxLines = 14,
                visualTransformation = remember(mentionHighlightColor, field.selection.end) {
                    MentionHighlightVisualTransformation(mentionHighlightColor, field.selection.end)
                },
            )
            if (activeTrigger != null) {
                Spacer(Modifier.height(8.dp))
                ComposerSuggestPanel(
                    trigger = activeTrigger,
                    onPickMention = { user ->
                        val (next, nextCursor) = applyComposerReplacement(field.text, activeTrigger, user.name)
                        userEditedText = true
                        field = TextFieldValue(next, TextRange(nextCursor))
                    },
                    onPickTopic = { topic ->
                        val (next, nextCursor) = applyComposerReplacement(field.text, activeTrigger, topic.title)
                        userEditedText = true
                        field = TextFieldValue(next, TextRange(nextCursor))
                    },
                )
            }
            val quoted = editingStatus?.retweeted
            if (isEditMode && quoted != null) {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(COUITheme.colorScheme.surfaceContainerHigh)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    val quotedAuthor = quoted.user?.name.orEmpty()
                    val quotedBody = editableStatusText(quoted.textHtml).ifBlank { "原微博" }
                    Text(
                        text = if (quotedAuthor.isNotBlank()) "原微博 @$quotedAuthor" else "原微博",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = quotedBody,
                        fontSize = 13.sp,
                        color = COUITheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            if (mediaItems.isNotEmpty()) {
                ImagePickerGrid(
                    items = mediaItems,
                    maxCount = maxMediaCount,
                    enabled = !publishing,
                    liveDetected = liveDetected,
                    liveEnabled = liveEnabled,
                    supportsLivePhoto = supportsLivePhoto,
                    modifier = Modifier.zIndex(if (isDraggingMedia) 1f else 0f),
                    onDraggingChange = { isDraggingMedia = it },
                    onReorder = { reordered ->
                        if (reordered != mediaItems) {
                            userEditedMedia = true
                            mediaItems = reordered
                        }
                    },
                    onToggleLive = { item ->
                        if (supportsLivePhoto) {
                            userEditedMedia = true
                            val current = liveEnabled[item.key] ?: true
                            liveEnabled = liveEnabled + (item.key to !current)
                        }
                    },
                    onRemove = { item ->
                        userEditedMedia = true
                        mediaItems = mediaItems.filterNot { it.key == item.key }
                    },
                    onAdd = {
                        openPhotoPicker()
                    },
                )
                val hasLocalMotion = mediaItems.any { it is ComposerMediaItem.Local && liveDetected[it.uri] == true }
                if (!supportsLivePhoto && hasLocalMotion) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "网页登录暂不支持发布实况图，已自动按静态图上传",
                        fontSize = 12.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(COUITheme.colorScheme.surfaceContainerHigh)
                            .clickable {
                                openPhotoPicker()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(COUIIcons.Image, "添加图片", Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (maxMediaCount == 1) "最多 1 张图片" else "最多 9 张图片，支持实况图",
                        fontSize = 12.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                    )
                }
            }
            val boundTopic = if (isEditMode) null else selectedSuperTopic
            if (boundTopic != null) {
                Spacer(Modifier.height(10.dp))
                val scheme = COUITheme.colorScheme
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.surfaceContainerHigh)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("publish_selected_supertopic"),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = CoboIcons.SuperTopic,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = scheme.primary,
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = boundTopic.title.ifBlank { "加载超话名称…" },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { superTopicSheetOpen = true },
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (boundTopic.syncToTimeline) {
                                    scheme.primary.copy(alpha = 0.14f)
                                } else {
                                    scheme.secondaryContainer
                                },
                            )
                            .clickable {
                                selectedSuperTopic = boundTopic.copy(syncToTimeline = !boundTopic.syncToTimeline)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("publish_supertopic_sync_toggle"),
                    ) {
                        Text(
                            text = if (boundTopic.syncToTimeline) "同步到主页" else "仅发超话",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (boundTopic.syncToTimeline) scheme.primary else scheme.onSurfaceSecondary,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .clickable { selectedSuperTopic = null }
                            .testTag("publish_supertopic_clear"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = COUIIcons.Close,
                            contentDescription = "移除超话",
                            modifier = Modifier.size(14.dp),
                            tint = scheme.onSurfaceSecondary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ActionIcon(COUIIcons.Image, "", onClick = {
                    openPhotoPicker()
                })
                ActionIcon(CoboIcons.Emoji, "", onClick = { emojiOpen = true })
                ActionIcon(CoboIcons.At, "", onClick = { insertAtSelection("@") })
                ActionIcon(CoboIcons.Topic, "", onClick = { insertAtSelection("##", cursorBack = 1) })
                if (superTopicFeatureEnabled) {
                    ActionIcon(
                        icon = CoboIcons.SuperTopic,
                        text = "",
                        modifier = Modifier.testTag("publish_supertopic"),
                        tint = if (boundTopic != null) {
                            COUITheme.colorScheme.primary
                        } else {
                            COUITheme.colorScheme.onSurfaceSecondary
                        },
                        contentDescription = "选择超话",
                        onClick = { superTopicSheetOpen = true },
                    )
                }
                Spacer(Modifier.weight(1f))
                VisibilityPill(visibility = if (boundTopic != null) WeiboVisibility.Public else visibility) {
                    if (boundTopic != null) {
                        App.toast("超话微博仅支持公开可见")
                    } else {
                        visibilityDialog = true
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    "${field.text.length}",
                    fontSize = 12.sp,
                    color = COUITheme.colorScheme.onSurfaceSecondary,
                )
            }
            if (progress.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(progress, fontSize = 13.sp, color = COUITheme.colorScheme.primary)
            }
            if (publishing) {
                LoadingState()
            }
            if (error != null) {
                Spacer(Modifier.height(10.dp))
                Text(error!!, fontSize = 13.sp, color = COUITheme.colorScheme.error)
            }
        }
    }

    OverlayBottomSheet(
        show = emojiOpen,
        title = "表情",
        onDismissRequest = { emojiOpen = false },
    ) {
        WeiboEmojiPanel(
            modifier = Modifier.height(260.dp),
            onPick = { emoji -> insertAtSelection(emoji.phrase) },
        )
    }

    VisibilityPickerDialog(
        show = visibilityDialog,
        selected = visibility,
        onPick = {
            userEditedVisibility = true
            visibility = it
            visibilityDialog = false
        },
        onDismiss = { visibilityDialog = false },
    )

    if (superTopicFeatureEnabled) {
        SuperTopicPickerSheet(
            show = superTopicSheetOpen,
            selected = selectedSuperTopic,
            onSelect = { picked -> selectedSuperTopic = picked },
            onClear = { selectedSuperTopic = null },
            onDismiss = { superTopicSheetOpen = false },
        )
    }
}

@Composable
private fun ImagePickerGrid(
    items: List<ComposerMediaItem>,
    maxCount: Int,
    enabled: Boolean,
    liveDetected: Map<PlatformUri, Boolean>,
    liveEnabled: Map<String, Boolean>,
    supportsLivePhoto: Boolean,
    modifier: Modifier = Modifier,
    onDraggingChange: (Boolean) -> Unit,
    onReorder: (List<ComposerMediaItem>) -> Unit,
    onToggleLive: (ComposerMediaItem) -> Unit,
    onRemove: (ComposerMediaItem) -> Unit,
    onAdd: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val spacingDp = 6.dp
    val spacingPx = with(density) { spacingDp.toPx() }
    val tileShape = remember { RoundedCornerShape(10.dp) }
    val reorderSpring = remember {
        spring<Offset>(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow,
            visibilityThreshold = Offset(0.5f, 0.5f),
        )
    }
    val liftSpring = remember {
        spring<Float>(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow,
        )
    }

    var draggedKey by remember { mutableStateOf<String?>(null) }
    var dragOrder by remember { mutableStateOf<List<ComposerMediaItem>?>(null) }
    var grabOffset by remember { mutableStateOf(Offset.Zero) }
    var draggedTileTopLeft by remember { mutableStateOf(Offset.Zero) }
    var settlingKey by remember { mutableStateOf<String?>(null) }
    var settlingStartOffset by remember { mutableStateOf(Offset.Zero) }
    var releaseSeq by remember { mutableIntStateOf(0) }

    val isDragging = draggedKey != null
    val displayItems = dragOrder ?: items
    val canDrag = enabled && items.size >= 2

    val currentItems by rememberUpdatedState(items)
    val currentDisplayItems by rememberUpdatedState(displayItems)
    val currentDraggedKey by rememberUpdatedState(draggedKey)
    val currentDraggedTileTopLeft by rememberUpdatedState(draggedTileTopLeft)
    val currentGrabOffset by rememberUpdatedState(grabOffset)
    val currentMaxCount by rememberUpdatedState(maxCount)
    val currentReleaseSeq by rememberUpdatedState(releaseSeq)
    val currentOnDraggingChange by rememberUpdatedState(onDraggingChange)
    val currentOnReorder by rememberUpdatedState(onReorder)

    DisposableEffect(canDrag) {
        if (!canDrag && currentDraggedKey != null) {
            draggedKey = null
            dragOrder = null
            currentOnDraggingChange(false)
        }
        onDispose {
            if (currentDraggedKey != null) {
                currentOnDraggingChange(false)
            }
        }
    }

    val overlayAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "publish_grid_overlay_alpha",
    )
    val indexBadgeAlpha by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "publish_grid_index_alpha",
    )
    val addTileAlpha by animateFloatAsState(
        targetValue = if (isDragging) 0.4f else 1f,
        animationSpec = tween(durationMillis = 120),
        label = "publish_grid_add_alpha",
    )

    fun finishDrag(commit: Boolean) {
        val activeKey = currentDraggedKey
        val result = dragOrder
        val releaseTopLeft = currentDraggedTileTopLeft
        if (activeKey != null) {
            settlingKey = activeKey
            settlingStartOffset = releaseTopLeft
            releaseSeq += 1
        }
        if (commit && result != null && result != currentItems) {
            currentOnReorder(result)
        }
        draggedKey = null
        dragOrder = null
        currentOnDraggingChange(false)
        if (commit && activeKey != null) {
            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val gridWidthPx = with(density) { maxWidth.toPx() }
        val cellSizePx = ((gridWidthPx - spacingPx * (PUBLISH_GRID_COLUMNS - 1)) / PUBLISH_GRID_COLUMNS)
            .coerceAtLeast(0f)
        val cellSizeDp = with(density) { cellSizePx.toDp() }
        val rows = publishGridRowCount(displayItems.size, maxCount, PUBLISH_GRID_COLUMNS)
        val gridHeightDp = cellSizeDp * rows + spacingDp * (rows - 1).coerceAtLeast(0)
        val currentCellSizePx by rememberUpdatedState(cellSizePx)
        val currentSpacingPx by rememberUpdatedState(spacingPx)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(gridHeightDp)
                .then(
                    if (canDrag) {
                        Modifier.pointerInput(canDrag) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { startOffset ->
                                    val cell = currentCellSizePx
                                    val spacing = currentSpacingPx
                                    val snapshot = currentItems
                                    val startIdx = hitTestPublishImageIndex(
                                        x = startOffset.x,
                                        y = startOffset.y,
                                        itemCount = snapshot.size,
                                        cellSizePx = cell,
                                        spacingPx = spacing,
                                    ) ?: return@detectDragGesturesAfterLongPress
                                    val targetItem = snapshot[startIdx]
                                    val slotPt = publishGridSlotOffset(startIdx, cell, spacing)
                                    val slotTopLeft = Offset(slotPt.x, slotPt.y)
                                    draggedKey = targetItem.key
                                    dragOrder = snapshot
                                    grabOffset = startOffset - slotTopLeft
                                    draggedTileTopLeft = slotTopLeft
                                    settlingKey = null
                                    currentOnDraggingChange(true)
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                },
                                onDrag = { change, _ ->
                                    val activeKey = currentDraggedKey ?: return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    val cell = currentCellSizePx
                                    val spacing = currentSpacingPx
                                    val newTopLeft = change.position - currentGrabOffset
                                    draggedTileTopLeft = newTopLeft
                                    val halfCell = cell / 2f
                                    val curOrder = currentDisplayItems
                                    val curIdx = curOrder.indexOfFirst { it.key == activeKey }
                                    if (curIdx < 0) return@detectDragGesturesAfterLongPress
                                    val targetIdx = resolvePublishGridTargetIndex(
                                        pointerX = newTopLeft.x + halfCell,
                                        pointerY = newTopLeft.y + halfCell,
                                        currentIndex = curIdx,
                                        itemCount = curOrder.size,
                                        maxCount = currentMaxCount,
                                        cellSizePx = cell,
                                        spacingPx = spacing,
                                    )
                                    if (targetIdx != curIdx) {
                                        val nextOrder = movePublishGridItem(curOrder, curIdx, targetIdx)
                                        if (nextOrder !== curOrder) {
                                            dragOrder = nextOrder
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    }
                                },
                                onDragEnd = { finishDrag(commit = true) },
                                onDragCancel = { finishDrag(commit = false) },
                            )
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            if (displayItems.size < maxCount) {
                val addSlot = publishGridSlotOffset(displayItems.size, cellSizePx, spacingPx)
                Box(
                    modifier = Modifier
                        .size(cellSizeDp)
                        .zIndex(-1f)
                        .offset { IntOffset(addSlot.x.roundToInt(), addSlot.y.roundToInt()) }
                        .graphicsLayer { alpha = addTileAlpha }
                        .clip(tileShape)
                        .background(scheme.surfaceContainerHigh)
                        .clickable(enabled = !isDragging && enabled, onClick = onAdd),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(COUIIcons.Add, "添加图片", Modifier.size(26.dp))
                }
            }

            displayItems.forEachIndexed { index, item ->
                key(item.key) {
                    val isLivePhoto = when (item) {
                        is ComposerMediaItem.Existing -> item.pic.isLive
                        is ComposerMediaItem.Local -> liveDetected[item.uri] == true
                    }
                    val isLiveActive = isLivePhoto && supportsLivePhoto && (liveEnabled[item.key] ?: true)
                    val previewModel: Any = when (item) {
                        is ComposerMediaItem.Existing -> item.pic.thumb.ifBlank { item.pic.large }
                        is ComposerMediaItem.Local -> item.uri
                    }
                    val slotPt = publishGridSlotOffset(index, cellSizePx, spacingPx)
                    val targetOffset = Offset(slotPt.x, slotPt.y)
                    val geometryKey = cellSizePx.roundToInt() * 31 + spacingPx.roundToInt()
                    val isThisDragging = draggedKey == item.key
                    val isThisSettling = settlingKey == item.key

                    val itemOffset = remember { Animatable(targetOffset, Offset.VectorConverter) }
                    var lastGeometryKey by remember { mutableIntStateOf(geometryKey) }
                    var snappedReleaseSeq by remember { mutableIntStateOf(0) }
                    val needsReleaseSnap = isThisSettling && snappedReleaseSeq != releaseSeq

                    LaunchedEffect(isThisDragging, releaseSeq, targetOffset, geometryKey) {
                        if (isThisDragging) return@LaunchedEffect
                        val shouldSnapRelease = settlingKey == item.key && snappedReleaseSeq != releaseSeq
                        if (lastGeometryKey != geometryKey) {
                            lastGeometryKey = geometryKey
                            if (shouldSnapRelease) snappedReleaseSeq = releaseSeq
                            itemOffset.snapTo(targetOffset)
                            if (settlingKey == item.key && currentReleaseSeq == releaseSeq) {
                                settlingKey = null
                            }
                            return@LaunchedEffect
                        }
                        if (shouldSnapRelease) {
                            itemOffset.snapTo(settlingStartOffset)
                            snappedReleaseSeq = releaseSeq
                        }
                        if (itemOffset.value != targetOffset) {
                            itemOffset.animateTo(targetOffset, reorderSpring)
                        }
                        if (settlingKey == item.key && currentReleaseSeq == releaseSeq) {
                            settlingKey = null
                        }
                    }

                    val tileScale by animateFloatAsState(
                        targetValue = if (isThisDragging) 1.08f else 1f,
                        animationSpec = liftSpring,
                        label = "publish_grid_scale",
                    )
                    val tileAlpha by animateFloatAsState(
                        targetValue = if (isThisDragging) 0.96f else 1f,
                        animationSpec = tween(durationMillis = 120),
                        label = "publish_grid_alpha",
                    )
                    val elevationDp by animateDpAsState(
                        targetValue = if (isThisDragging) 10.dp else 0.dp,
                        animationSpec = tween(durationMillis = 120),
                        label = "publish_grid_elevation",
                    )
                    val borderAlpha by animateFloatAsState(
                        targetValue = if (isThisDragging) 0.9f else 0f,
                        animationSpec = tween(durationMillis = 120),
                        label = "publish_grid_border",
                    )
                    val tileZIndex = when {
                        isThisDragging -> 10f
                        isThisSettling -> 5f
                        else -> 0f
                    }

                    Box(
                        modifier = Modifier
                            .size(cellSizeDp)
                            .zIndex(tileZIndex)
                            .offset {
                                val current = when {
                                    isThisDragging -> draggedTileTopLeft
                                    needsReleaseSnap -> settlingStartOffset
                                    else -> itemOffset.value
                                }
                                IntOffset(current.x.roundToInt(), current.y.roundToInt())
                            }
                            .graphicsLayer {
                                scaleX = tileScale
                                scaleY = tileScale
                                alpha = tileAlpha
                                shadowElevation = elevationDp.toPx()
                                shape = tileShape
                                clip = true
                            }
                            .background(scheme.surfaceContainerHigh)
                            .then(
                                if (borderAlpha > 0.01f) {
                                    Modifier.border(
                                        width = 1.5.dp,
                                        color = scheme.primary.copy(alpha = borderAlpha),
                                        shape = tileShape,
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                    ) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (indexBadgeAlpha > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(5.dp)
                                    .graphicsLayer { alpha = indexBadgeAlpha }
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.62f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                )
                            }
                        }
                        if (isLivePhoto && overlayAlpha > 0.01f) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(5.dp)
                                    .graphicsLayer { alpha = overlayAlpha }
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = if (isLiveActive) 0.62f else 0.42f))
                                    .then(
                                        if (supportsLivePhoto && !isDragging) {
                                            Modifier.clickable { onToggleLive(item) }
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                                    .testTag("publish_live_toggle_$index"),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = kmpPainterResource(Res.drawable.ic_live_photo),
                                    contentDescription = if (isLiveActive) "实况已开启" else "实况已关闭",
                                    modifier = Modifier.size(12.dp),
                                    tint = if (isLiveActive) Color.White else Color.White.copy(alpha = 0.62f),
                                )
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    text = if (isLiveActive) "实况" else "静图",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (isLiveActive) Color.White else Color.White.copy(alpha = 0.68f),
                                )
                            }
                        }
                        if (overlayAlpha > 0.01f) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .graphicsLayer { alpha = overlayAlpha }
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(scheme.background.copy(alpha = 0.85f))
                                    .clickable(enabled = !isDragging) { onRemove(item) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(COUIIcons.Close, "移除", Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
