package com.cobo.app.screen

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.cobo.app.App
import com.cobo.app.data.AnywhereAction
import com.cobo.app.data.AnywhereActionType
import com.cobo.app.data.AnywhereButtonTarget
import com.cobo.app.data.AnywhereEngine
import com.cobo.app.data.AnywherePageTarget
import com.cobo.app.data.AnywhereRule
import com.cobo.app.data.AnywhereTrigger
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.Route
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.SectionTitle
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.VerticalRailButton
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.textRailButton
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberTopBarOverscrollTracker
import com.cobo.app.ui.topBarOverscroll
import com.cobo.app.ui.wallpaperCardColors
import io.github.suqi8.coui.kmp.basic.BasicComponentDefaults
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.DropdownImpl
import io.github.suqi8.coui.kmp.basic.DropdownItem
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.ListPopupColumn
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.Switch
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Add
import io.github.suqi8.coui.kmp.icon.extended.Search
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.OverlayDropdownPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic

private enum class TriggerKindChoice(val key: String, val label: String) {
    FusionBall("fusion_ball", "点击左侧融合球 Anywhere"),
    EnterPage("enter_page", "进入二级 / 三级页面"),
    ButtonClick("button_click", "点击页面按钮"),
    ;

    companion object {
        fun fromKey(key: String?): TriggerKindChoice =
            entries.firstOrNull { it.key == key } ?: FusionBall
    }
}

private enum class PagePickerTargetRole {
    EnterPage,
    ActionTarget,
}

private enum class SuperTopicPickerRole {
    TriggerFilter,
    PrimaryAction,
    FollowUpAction,
}

@Stable
private object AnywhereEditorSession {
    var editingRuleId by mutableStateOf<String?>(null)
    var name by mutableStateOf("")
    var enabled by mutableStateOf(true)
    var triggerKind by mutableStateOf(TriggerKindChoice.FusionBall)
    var enterPage by mutableStateOf(AnywherePageTarget.SuperTopic)
    var buttonTarget by mutableStateOf(AnywhereButtonTarget.SuperTopicCheckIn)
    var triggerFilter by mutableStateOf("")
    var primaryAction by mutableStateOf(
        AnywhereAction(AnywhereActionType.NavigatePage, page = AnywherePageTarget.Favorites),
    )
    var followUpAction by mutableStateOf<AnywhereAction?>(null)

    var pagePickerRole by mutableStateOf(PagePickerTargetRole.EnterPage)
    var actionPickerStep by mutableStateOf(1) // 1 = primary, 2 = followUp
    var superTopicPickerRole by mutableStateOf(SuperTopicPickerRole.PrimaryAction)

    fun startNew(defaultKind: TriggerKindChoice = TriggerKindChoice.FusionBall) {
        editingRuleId = null
        name = ""
        enabled = true
        triggerKind = defaultKind
        enterPage = AnywherePageTarget.SuperTopic
        buttonTarget = AnywhereButtonTarget.SuperTopicCheckIn
        triggerFilter = ""
        primaryAction = AnywhereAction(
            type = AnywhereActionType.NavigatePage,
            page = AnywherePageTarget.Favorites,
        )
        followUpAction = null
    }

    fun startEdit(rule: AnywhereRule) {
        editingRuleId = rule.id
        name = rule.name
        enabled = rule.enabled
        when (val t = rule.trigger) {
            is AnywhereTrigger.FusionBall -> {
                triggerKind = TriggerKindChoice.FusionBall
                triggerFilter = ""
            }
            is AnywhereTrigger.EnterPage -> {
                triggerKind = TriggerKindChoice.EnterPage
                enterPage = t.page
                triggerFilter = t.targetFilter
            }
            is AnywhereTrigger.ButtonClick -> {
                triggerKind = TriggerKindChoice.ButtonClick
                buttonTarget = t.button
                triggerFilter = t.targetFilter
            }
        }
        primaryAction = rule.actions.firstOrNull()
            ?: AnywhereAction(AnywhereActionType.NavigatePage, page = AnywherePageTarget.Favorites)
        followUpAction = rule.actions.getOrNull(1)
    }

    fun currentTrigger(): AnywhereTrigger = when (triggerKind) {
        TriggerKindChoice.FusionBall -> AnywhereTrigger.FusionBall()
        TriggerKindChoice.EnterPage -> AnywhereTrigger.EnterPage(
            page = enterPage,
            targetFilter = if (enterPage.needsTarget) triggerFilter.trim() else "",
        )
        TriggerKindChoice.ButtonClick -> AnywhereTrigger.ButtonClick(
            button = buttonTarget,
            targetFilter = if (buttonTarget.needsTarget) triggerFilter.trim() else "",
        )
    }

    fun sanitizeActionsForTrigger() {
        val trigger = currentTrigger()
        if (!primaryAction.isValidFor(trigger)) {
            primaryAction = AnywhereAction(
                type = AnywhereActionType.NavigatePage,
                page = AnywherePageTarget.Favorites,
            )
        }
        val follow = followUpAction
        if (follow != null && !follow.isValidFor(trigger)) {
            followUpAction = null
        }
    }

    fun buildRule(): AnywhereRule {
        val trigger = currentTrigger()
        val actionList = buildList {
            add(primaryAction)
            followUpAction?.let { add(it) }
        }
        return AnywhereRule(
            id = editingRuleId ?: "rule_${currentTimeMillis()}",
            name = name.trim(),
            enabled = enabled,
            trigger = trigger,
            actions = actionList,
        )
    }
}

private enum class SaveRuleOutcome {
    Saved,
    MergedDuplicate,
    DeactivatedSameTriggerConflict,
}

private fun saveRuleToSettings(rule: AnywhereRule): SaveRuleOutcome {
    val normalizedRule = rule.normalized()
    val sig = normalizedRule.dedupSignature()
    val triggerSig = normalizedRule.trigger.dedupSignature()
    val current = App.settings.anywhereRules
    val otherDup = current.firstOrNull { it.id != normalizedRule.id && it.dedupSignature() == sig }
    val targetId = otherDup?.id ?: normalizedRule.id
    val hadSameTriggerActive = normalizedRule.enabled && current.any {
        it.id != normalizedRule.id &&
            it.id != targetId &&
            it.enabled &&
            it.trigger.dedupSignature() == triggerSig
    }
    val updated = if (otherDup != null) {
        current
            .filterNot { it.id == normalizedRule.id }
            .map { existing ->
                when {
                    existing.id == otherDup.id -> normalizedRule.copy(id = otherDup.id)
                    normalizedRule.enabled && existing.enabled && existing.trigger.dedupSignature() == triggerSig ->
                        existing.copy(enabled = false)
                    else -> existing
                }
            }
    } else {
        val deactivated = current.map { existing ->
            if (normalizedRule.enabled &&
                existing.id != normalizedRule.id &&
                existing.enabled &&
                existing.trigger.dedupSignature() == triggerSig
            ) {
                existing.copy(enabled = false)
            } else {
                existing
            }
        }
        val idx = deactivated.indexOfFirst { it.id == normalizedRule.id }
        if (idx >= 0) {
            deactivated.toMutableList().also { it[idx] = normalizedRule }
        } else {
            deactivated + normalizedRule
        }
    }
    App.settings.applyAnywhereRules(updated)
    if (!App.settings.anywhereEnabled) {
        App.settings.applyAnywhereEnabled(true)
    }
    return when {
        otherDup != null -> SaveRuleOutcome.MergedDuplicate
        hadSameTriggerActive -> SaveRuleOutcome.DeactivatedSameTriggerConflict
        else -> SaveRuleOutcome.Saved
    }
}

private fun toggleRuleEnabledInSettings(ruleId: String, checked: Boolean): Boolean {
    val current = App.settings.anywhereRules
    val target = current.firstOrNull { it.id == ruleId } ?: return false
    val triggerSig = target.trigger.dedupSignature()
    var deactivatedOther = false
    val next = current.map { item ->
        when {
            item.id == ruleId -> item.copy(enabled = checked)
            checked && item.enabled && item.trigger.dedupSignature() == triggerSig -> {
                deactivatedOther = true
                item.copy(enabled = false)
            }
            else -> item
        }
    }
    App.settings.applyAnywhereRules(next)
    return deactivatedOther
}

private fun listPositionAt(index: Int, size: Int): CardListPosition = when {
    size <= 1 -> CardListPosition.Full
    index == 0 -> CardListPosition.Head
    index == size - 1 -> CardListPosition.Tail
    else -> CardListPosition.Middle
}

@Composable
fun AnywhereSettingsScreen(nav: NavState) {
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val enabled = App.settings.anywhereEnabled
    val rules = App.settings.anywhereRules

    Box(Modifier.fillMaxSize().background(pageSurfaceColor())) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdropIf(blurEffects, backdrop)
                .background(pageSurfaceColor())
                .topBarOverscroll(topBarOverscroll),
        ) {
            WallpaperBackdropLayer()
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "basic_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        SwitchPreference(
                            checked = enabled,
                            onCheckedChange = { App.settings.applyAnywhereEnabled(it) },
                            title = "开启 Anywhere",
                            summary = if (enabled) {
                                "在左侧融合球或设置触发条件后使用"
                            } else {
                                "开启后可响应融合球及页面 / 按钮触发"
                            },
                            modifier = Modifier.testTag("settings_anywhere_enabled"),
                            cardListPosition = CardListPosition.Full,
                        )
                    }
                }

                item(key = "rules_section") {
                    SectionTitle("触发规则")
                }

                item(key = "rules_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        val totalRows = rules.size + 1
                        rules.forEachIndexed { index, rule ->
                            ArrowPreference(
                                title = rule.trigger.summaryText(),
                                summary = rule.actionsSummary(),
                                endActions = {
                                    Switch(
                                        checked = rule.enabled,
                                        onCheckedChange = { checked ->
                                            if (toggleRuleEnabledInSettings(rule.id, checked)) {
                                                App.toast("同一触发条件只能保持打开一个，已自动关闭其余规则")
                                            }
                                        },
                                    )
                                },
                                cardListPosition = listPositionAt(index, totalRows),
                                onClick = {
                                    AnywhereEditorSession.startEdit(rule)
                                    nav.push(Route.AnywhereRuleEditor)
                                },
                            )
                        }
                        ArrowPreference(
                            title = "添加规则",
                            summary = if (rules.isEmpty()) "设定融合球、页面或按钮触发后的跳转与动作" else null,
                            modifier = Modifier.testTag("anywhere_add_rule"),
                            cardListPosition = listPositionAt(rules.size, totalRows),
                            onClick = {
                                val defaultKind = if (rules.none { it.trigger is AnywhereTrigger.FusionBall }) {
                                    TriggerKindChoice.FusionBall
                                } else {
                                    TriggerKindChoice.EnterPage
                                }
                                AnywhereEditorSession.startNew(defaultKind)
                                nav.push(Route.AnywhereRuleEditor)
                            },
                        )
                    }
                }
            }
        }

        CompositionLocalProvider(
            LocalBackdrop provides if (blurEffects) backdrop else null,
            LocalEdgeToEdge provides true,
        ) {
            PinnedBarDensity {
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    val railActive = LocalVerticalRailActive.current
                    val addRuleAction: () -> Unit = {
                        val defaultKind = if (rules.none { it.trigger is AnywhereTrigger.FusionBall }) {
                            TriggerKindChoice.FusionBall
                        } else {
                            TriggerKindChoice.EnterPage
                        }
                        AnywhereEditorSession.startNew(defaultKind)
                        nav.push(Route.AnywhereRuleEditor)
                    }
                    PublishVerticalRailTopButtons(
                        ownerKey = "anywhere_settings",
                        topButtons = listOf(
                            backRailButton { nav.pop() },
                            VerticalRailButton(
                                icon = COUIIcons.Add,
                                contentDescription = "添加规则",
                                slotKey = "add",
                                onClick = addRuleAction,
                            ),
                        ),
                    )
                    SmallTopAppBar(
                        title = "Anywhere",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        actions = {
                            if (!railActive) {
                                HighlightedIconButton(
                                    onClick = addRuleAction,
                                    modifier = Modifier.testTag("anywhere_topbar_add"),
                                ) {
                                    Icon(COUIIcons.Add, "添加规则", Modifier.size(22.dp))
                                }
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun AnywhereRuleEditorScreen(nav: NavState) {
    val scheme = COUITheme.colorScheme
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val session = AnywhereEditorSession
    val currentTrigger = session.currentTrigger()
    val isEditingExisting = session.editingRuleId != null
    var pickButtonTarget by remember { mutableStateOf(false) }
    var editTriggerFilterDialog by remember { mutableStateOf(false) }
    var editActionTargetStep by remember { mutableStateOf<Int?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val triggerNeedsTarget = when (session.triggerKind) {
        TriggerKindChoice.FusionBall -> false
        TriggerKindChoice.EnterPage -> session.enterPage.needsTarget
        TriggerKindChoice.ButtonClick -> session.buttonTarget.needsTarget
    }
    val triggerIsSuperTopic = when (session.triggerKind) {
        TriggerKindChoice.FusionBall -> false
        TriggerKindChoice.EnterPage -> session.enterPage == AnywherePageTarget.SuperTopic
        TriggerKindChoice.ButtonClick -> session.buttonTarget == AnywhereButtonTarget.SuperTopicCheckIn ||
            session.buttonTarget == AnywhereButtonTarget.EnterSuperTopic
    }
    val triggerFilterHint = when (session.triggerKind) {
        TriggerKindChoice.FusionBall -> ""
        TriggerKindChoice.EnterPage -> session.enterPage.targetHint
        TriggerKindChoice.ButtonClick -> session.buttonTarget.targetHint
    }

    fun actionNeedsTarget(action: AnywhereAction): Boolean = when (action.type) {
        AnywhereActionType.NavigatePage -> action.page?.needsTarget == true
        else -> action.type.needsTarget
    }

    fun actionIsSuperTopic(action: AnywhereAction): Boolean =
        action.type == AnywhereActionType.OpenSuperTopic ||
            action.type == AnywhereActionType.CheckInSuperTopic ||
            (action.type == AnywhereActionType.NavigatePage && action.page == AnywherePageTarget.SuperTopic)

    fun actionTargetHint(action: AnywhereAction): String = when {
        action.type == AnywhereActionType.NavigatePage && action.page == AnywherePageTarget.Detail ->
            if (currentTrigger.supportsStatusContext()) "微博 ID 或链接（留空使用当前微博）" else "微博 ID 或链接（必填，如 https://weibo.com/...）"
        action.type == AnywhereActionType.OpenStatusDetail ->
            if (currentTrigger.supportsStatusContext()) "微博 ID 或链接（留空打开当前微博）" else "微博 ID 或链接（必填，如 https://weibo.com/...）"
        action.type == AnywhereActionType.NavigatePage && action.page == AnywherePageTarget.Profile ->
            if (currentTrigger.supportsStatusContext()) "用户 UID 或昵称（留空打开当前作者）" else "用户 UID 或昵称（留空打开自己的主页）"
        action.type == AnywhereActionType.OpenUserProfile ->
            if (currentTrigger.supportsStatusContext()) "用户 UID 或昵称（留空打开当前微博作者）" else "用户 UID 或昵称（留空打开自己的主页）"
        action.type == AnywhereActionType.NavigatePage && action.page == AnywherePageTarget.Web ->
            if (currentTrigger.supportsUrlContext()) "网页链接（留空使用当前网页）" else "网页链接（必填，https://...）"
        action.type == AnywhereActionType.OpenUrl ->
            if (currentTrigger.supportsUrlContext()) "输入 https://... 或微博链接（留空用当前网页）" else "输入 https://... 或微博链接（必填）"
        actionIsSuperTopic(action) ->
            if (currentTrigger.supportsSuperTopicContext()) "超话名称 / 链接 / ID（留空使用当前超话）" else "请选择或输入目标超话（必填）"
        action.type == AnywhereActionType.NavigatePage ->
            action.page?.targetHint.orEmpty()
        else -> action.type.targetHint
    }

    fun validateRule(): String? {
        session.primaryAction.missingTargetReason(currentTrigger)?.let { return it }
        session.followUpAction?.missingTargetReason(currentTrigger)?.let { return it }
        return null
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
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "trigger_section") {
                    SectionTitle("触发条件")
                }

                item(key = "trigger_card") {
                    val rowCount = when (session.triggerKind) {
                        TriggerKindChoice.FusionBall -> 1
                        else -> 2 + if (triggerNeedsTarget) 1 else 0
                    }
                    var rowIdx = 0
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        OverlayDropdownPreference(
                            items = TriggerKindChoice.entries.map { it.label },
                            selectedIndex = session.triggerKind.ordinal,
                            title = "触发方式",
                            cardListPosition = listPositionAt(rowIdx++, rowCount),
                            onSelectedIndexChange = { index ->
                                val picked = TriggerKindChoice.entries.getOrElse(index) { TriggerKindChoice.FusionBall }
                                if (picked != session.triggerKind) {
                                    session.triggerKind = picked
                                    session.triggerFilter = ""
                                    session.sanitizeActionsForTrigger()
                                }
                            },
                        )
                        when (session.triggerKind) {
                            TriggerKindChoice.FusionBall -> Unit
                            TriggerKindChoice.EnterPage -> {
                                ArrowPreference(
                                    title = "目标二 / 三级页面",
                                    summary = "${session.enterPage.group} · ${session.enterPage.label}",
                                    cardListPosition = listPositionAt(rowIdx++, rowCount),
                                    onClick = {
                                        session.pagePickerRole = PagePickerTargetRole.EnterPage
                                        nav.push(Route.AnywherePageSelect)
                                    },
                                )
                            }
                            TriggerKindChoice.ButtonClick -> {
                                ArrowPreference(
                                    title = "目标按钮",
                                    summary = session.buttonTarget.label,
                                    cardListPosition = listPositionAt(rowIdx++, rowCount),
                                    onClick = { pickButtonTarget = true },
                                )
                            }
                        }
                        if (triggerNeedsTarget) {
                            ArrowPreference(
                                title = "限定具体目标（可选）",
                                summary = session.triggerFilter.ifBlank { "不限（匹配所有）" },
                                cardListPosition = listPositionAt(rowIdx, rowCount),
                                onClick = {
                                    if (triggerIsSuperTopic) {
                                        session.superTopicPickerRole = SuperTopicPickerRole.TriggerFilter
                                        nav.push(Route.AnywhereSuperTopicSelect)
                                    } else {
                                        editTriggerFilterDialog = true
                                    }
                                },
                            )
                        }
                    }
                }

                item(key = "action_section") {
                    SectionTitle("执行动作")
                }

                item(key = "action_card") {
                    val primary = session.primaryAction
                    val followUp = session.followUpAction
                    val hasPrimaryPage = primary.type == AnywhereActionType.NavigatePage
                    val hasPrimaryTarget = actionNeedsTarget(primary)
                    val hasFollowPage = followUp?.type == AnywhereActionType.NavigatePage
                    val hasFollowTarget = followUp != null && actionNeedsTarget(followUp)
                    val rowCount = 2 +
                        (if (hasPrimaryPage) 1 else 0) +
                        (if (hasPrimaryTarget) 1 else 0) +
                        (if (hasFollowPage) 1 else 0) +
                        (if (hasFollowTarget) 1 else 0)
                    var rowIdx = 0

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        ArrowPreference(
                            title = "执行动作",
                            summary = primary.summaryText(),
                            modifier = Modifier.testTag("anywhere_primary_action"),
                            cardListPosition = listPositionAt(rowIdx++, rowCount),
                            onClick = {
                                session.actionPickerStep = 1
                                nav.push(Route.AnywhereActionSelect)
                            },
                        )
                        if (hasPrimaryPage) {
                            ArrowPreference(
                                title = "跳转目标页面",
                                summary = primary.page?.label ?: "选择页面",
                                cardListPosition = listPositionAt(rowIdx++, rowCount),
                                onClick = {
                                    session.pagePickerRole = PagePickerTargetRole.ActionTarget
                                    session.actionPickerStep = 1
                                    nav.push(Route.AnywherePageSelect)
                                },
                            )
                        }
                        if (hasPrimaryTarget) {
                            val missingReason = primary.missingTargetReason(currentTrigger)
                            ArrowPreference(
                                title = "动作参数 / 目标",
                                summary = primary.label.ifBlank { primary.target }.ifBlank {
                                    if (missingReason != null) "必填 · 点击填写或选择" else "点击填写或选择（可留空自动适配）"
                                },
                                cardListPosition = listPositionAt(rowIdx++, rowCount),
                                onClick = {
                                    if (actionIsSuperTopic(primary)) {
                                        session.superTopicPickerRole = SuperTopicPickerRole.PrimaryAction
                                        nav.push(Route.AnywhereSuperTopicSelect)
                                    } else {
                                        editActionTargetStep = 1
                                    }
                                },
                            )
                        }
                        ArrowPreference(
                            title = "追加第二步动作（可选）",
                            summary = followUp?.summaryText() ?: "不追加（单步直接完成）",
                            cardListPosition = listPositionAt(rowIdx++, rowCount),
                            onClick = {
                                session.actionPickerStep = 2
                                nav.push(Route.AnywhereActionSelect)
                            },
                        )
                        if (followUp != null && hasFollowPage) {
                            ArrowPreference(
                                title = "第二步跳转页面",
                                summary = followUp.page?.label ?: "选择页面",
                                cardListPosition = listPositionAt(rowIdx++, rowCount),
                                onClick = {
                                    session.pagePickerRole = PagePickerTargetRole.ActionTarget
                                    session.actionPickerStep = 2
                                    nav.push(Route.AnywherePageSelect)
                                },
                            )
                        }
                        if (followUp != null && hasFollowTarget) {
                            val missingReason = followUp.missingTargetReason(currentTrigger)
                            ArrowPreference(
                                title = "第二步参数 / 目标",
                                summary = followUp.label.ifBlank { followUp.target }.ifBlank {
                                    if (missingReason != null) "必填 · 点击填写或选择" else "点击填写或选择"
                                },
                                cardListPosition = listPositionAt(rowIdx, rowCount),
                                onClick = {
                                    if (actionIsSuperTopic(followUp)) {
                                        session.superTopicPickerRole = SuperTopicPickerRole.FollowUpAction
                                        nav.push(Route.AnywhereSuperTopicSelect)
                                    } else {
                                        editActionTargetStep = 2
                                    }
                                },
                            )
                        }
                    }
                }

                if (isEditingExisting) {
                    item(key = "ops_card") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = CardDefaults.GroupCornerRadius,
                            insideMargin = PaddingValues(0.dp),
                            colors = wallpaperCardColors(),
                            weight = CardDefaults.GroupWeight,
                        ) {
                            ArrowPreference(
                                title = "立即试触发",
                                cardListPosition = CardListPosition.Head,
                                onClick = {
                                    val err = validateRule()
                                    if (err != null) App.toast(err) else AnywhereEngine.runRuleNow(session.buildRule())
                                },
                            )
                            ArrowPreference(
                                title = "删除规则",
                                titleColor = BasicComponentDefaults.titleColor(
                                    color = scheme.error,
                                ),
                                cardListPosition = CardListPosition.Tail,
                                onClick = { confirmDelete = true },
                            )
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
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    val railActive = LocalVerticalRailActive.current
                    val saveRuleAction: () -> Unit = {
                        val err = validateRule()
                        if (err != null) {
                            App.toast(err)
                        } else {
                            val message = when (saveRuleToSettings(session.buildRule())) {
                                SaveRuleOutcome.MergedDuplicate -> "已合并重复的 Anywhere 规则"
                                SaveRuleOutcome.DeactivatedSameTriggerConflict -> "已保存，同一触发条件只保持打开一个"
                                SaveRuleOutcome.Saved -> "已保存 Anywhere 规则"
                            }
                            App.toast(message)
                            nav.pop()
                        }
                    }
                    PublishVerticalRailTopButtons(
                        ownerKey = "anywhere_rule_editor",
                        topButtons = listOf(
                            backRailButton { nav.pop() },
                            textRailButton("保存", onClick = saveRuleAction, slotKey = "save"),
                        ),
                    )
                    SmallTopAppBar(
                        title = if (isEditingExisting) "编辑规则" else "新建规则",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                        actions = {
                            if (!railActive) {
                                TextButton(
                                    text = "保存",
                                    onClick = saveRuleAction,
                                    modifier = Modifier.testTag("anywhere_save_rule"),
                                )
                            }
                        },
                    )
                }
            }
        }
    }

    if (pickButtonTarget) {
        AnywhereOptionPickerDialog(
            title = "选择触发按钮",
            options = AnywhereButtonTarget.entries.map { it.key to it.label },
            selectedKey = session.buttonTarget.key,
            groupKey = "anywhere_button_target",
            onDismiss = { pickButtonTarget = false },
            onPick = { key ->
                session.buttonTarget = AnywhereButtonTarget.fromKey(key) ?: AnywhereButtonTarget.SuperTopicCheckIn
                session.triggerFilter = ""
                session.sanitizeActionsForTrigger()
                pickButtonTarget = false
            },
        )
    }

    if (editTriggerFilterDialog) {
        AnywhereTextInputDialog(
            title = "限定触发目标",
            label = triggerFilterHint,
            initialValue = session.triggerFilter,
            allowEmpty = true,
            onDismiss = { editTriggerFilterDialog = false },
            onConfirm = { value ->
                session.triggerFilter = value
                editTriggerFilterDialog = false
            },
        )
    }

    editActionTargetStep?.let { step ->
        val action = if (step == 1) session.primaryAction else session.followUpAction
        if (action != null) {
            AnywhereTextInputDialog(
                title = "设定动作目标",
                label = actionTargetHint(action),
                initialValue = action.target,
                allowEmpty = true,
                onDismiss = { editActionTargetStep = null },
                onConfirm = { value ->
                    val updated = action.copy(target = value, label = "")
                    if (step == 1) session.primaryAction = updated else session.followUpAction = updated
                    editActionTargetStep = null
                },
            )
        }
    }

    if (confirmDelete) {
        val ruleId = session.editingRuleId
        ConfirmDialog(
            title = "删除规则",
            message = "确定删除这条 Anywhere 规则吗？",
            confirmText = "删除",
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                if (ruleId != null) {
                    App.settings.applyAnywhereRules(App.settings.anywhereRules.filterNot { it.id == ruleId })
                }
                nav.pop()
            },
        )
    }
}

@Composable
fun AnywherePageSelectScreen(nav: NavState) {
    val scheme = COUITheme.colorScheme
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val session = AnywhereEditorSession
    val role = session.pagePickerRole
    val availablePages = remember(role) {
        when (role) {
            PagePickerTargetRole.EnterPage -> AnywherePageTarget.entries
            PagePickerTargetRole.ActionTarget -> AnywherePageTarget.navigatableEntries
        }
    }
    val selectedPage = when (role) {
        PagePickerTargetRole.EnterPage -> session.enterPage
        PagePickerTargetRole.ActionTarget -> {
            if (session.actionPickerStep == 1) session.primaryAction.page else session.followUpAction?.page
        }
    }
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, availablePages) {
        val q = query.trim()
        if (q.isEmpty()) availablePages
        else availablePages.filter {
            it.label.contains(q, ignoreCase = true) || it.group.contains(q, ignoreCase = true)
        }
    }
    val grouped = remember(filtered) { filtered.groupBy { it.group } }

    fun choosePage(picked: AnywherePageTarget) {
        when (role) {
            PagePickerTargetRole.EnterPage -> {
                session.enterPage = picked
                session.triggerFilter = ""
                session.sanitizeActionsForTrigger()
            }
            PagePickerTargetRole.ActionTarget -> {
                if (session.actionPickerStep == 1) {
                    session.primaryAction = session.primaryAction.copy(page = picked, target = "", label = "")
                } else {
                    session.followUpAction = session.followUpAction?.copy(page = picked, target = "", label = "")
                }
            }
        }
        nav.pop()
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
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "search_box") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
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
                                value = query,
                                onValueChange = { query = it },
                                label = "筛选页面（如 收藏 / 超话 / 设置）",
                                backgroundMode = TextFieldMode.None,
                                insideMargin = DpSize(6.dp, 12.dp),
                                showClearButton = true,
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                grouped.forEach { (groupName, pages) ->
                    item(key = "sec_$groupName") {
                        SectionTitle(groupName)
                    }
                    item(key = "card_$groupName") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = CardDefaults.GroupCornerRadius,
                            insideMargin = PaddingValues(0.dp),
                            colors = wallpaperCardColors(),
                            weight = CardDefaults.GroupWeight,
                        ) {
                            pages.forEachIndexed { idx, page ->
                                val isSel = page == selectedPage
                                ArrowPreference(
                                    title = page.label,
                                    endActions = {
                                        if (isSel) {
                                            Icon(CoboIcons.Check, null, Modifier.size(18.dp), tint = scheme.primary)
                                        }
                                    },
                                    cardListPosition = listPositionAt(idx, pages.size),
                                    onClick = { choosePage(page) },
                                )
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
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    val railActive = LocalVerticalRailActive.current
                    PublishVerticalRailTopButtons(ownerKey = "anywhere_page_select", topButtons = listOf(backRailButton { nav.pop() }))
                    SmallTopAppBar(
                        title = "选择二 / 三级页面",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                    )
                }
            }
        }
    }
}

@Composable
fun AnywhereActionSelectScreen(nav: NavState) {
    val scheme = COUITheme.colorScheme
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val session = AnywhereEditorSession
    val step = session.actionPickerStep
    val currentTrigger = session.currentTrigger()
    val currentType = if (step == 1) session.primaryAction.type else session.followUpAction?.type
    val grouped = remember(currentTrigger) {
        AnywhereActionType.availableFor(currentTrigger).groupBy { it.group }
    }

    fun applyType(type: AnywhereActionType?) {
        if (step == 2 && type == null) {
            session.followUpAction = null
            nav.pop()
            return
        }
        if (type == null) return
        val next = AnywhereAction(
            type = type,
            page = if (type == AnywhereActionType.NavigatePage) AnywherePageTarget.Favorites else null,
        )
        if (step == 1) session.primaryAction = next else session.followUpAction = next
        nav.pop()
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
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (step == 2) {
                    item(key = "clear_step2") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = CardDefaults.GroupCornerRadius,
                            insideMargin = PaddingValues(0.dp),
                            colors = wallpaperCardColors(),
                            weight = CardDefaults.GroupWeight,
                        ) {
                            ArrowPreference(
                                title = "不追加第二步动作",
                                summary = "只执行主要动作",
                                endActions = {
                                    if (currentType == null) {
                                        Icon(CoboIcons.Check, null, Modifier.size(18.dp), tint = scheme.primary)
                                    }
                                },
                                cardListPosition = CardListPosition.Full,
                                onClick = { applyType(null) },
                            )
                        }
                    }
                }

                grouped.forEach { (groupName, types) ->
                    item(key = "sec_$groupName") {
                        SectionTitle(groupName)
                    }
                    item(key = "card_$groupName") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = CardDefaults.GroupCornerRadius,
                            insideMargin = PaddingValues(0.dp),
                            colors = wallpaperCardColors(),
                            weight = CardDefaults.GroupWeight,
                        ) {
                            types.forEachIndexed { idx, type ->
                                val isSel = type == currentType
                                ArrowPreference(
                                    title = type.label,
                                    endActions = {
                                        if (isSel) {
                                            Icon(CoboIcons.Check, null, Modifier.size(18.dp), tint = scheme.primary)
                                        }
                                    },
                                    cardListPosition = listPositionAt(idx, types.size),
                                    onClick = { applyType(type) },
                                )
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
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    val railActive = LocalVerticalRailActive.current
                    PublishVerticalRailTopButtons(ownerKey = "anywhere_action_select", topButtons = listOf(backRailButton { nav.pop() }))
                    SmallTopAppBar(
                        title = if (step == 1) "选择执行动作" else "选择第二步动作",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                    )
                }
            }
        }
    }
}

@Composable
fun AnywhereSuperTopicSelectScreen(nav: NavState) {
    val scheme = COUITheme.colorScheme
    val blurEffects = blurEffectsEnabled()
    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    val session = AnywhereEditorSession
    val role = session.superTopicPickerRole
    val allowCurrentContext = role == SuperTopicPickerRole.TriggerFilter ||
        session.currentTrigger().supportsSuperTopicContext()
    val store = remember { FollowedSuperTopicsStore() }
    var manualInputOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (!App.repo.guest) store.refresh()
    }

    val currentTarget = when (role) {
        SuperTopicPickerRole.TriggerFilter -> session.triggerFilter
        SuperTopicPickerRole.PrimaryAction -> session.primaryAction.target
        SuperTopicPickerRole.FollowUpAction -> session.followUpAction?.target.orEmpty()
    }

    fun applyPicked(targetValue: String, displayLabel: String) {
        when (role) {
            SuperTopicPickerRole.TriggerFilter -> session.triggerFilter = targetValue
            SuperTopicPickerRole.PrimaryAction -> {
                session.primaryAction = session.primaryAction.copy(target = targetValue, label = displayLabel)
            }
            SuperTopicPickerRole.FollowUpAction -> {
                session.followUpAction = session.followUpAction?.copy(target = targetValue, label = displayLabel)
            }
        }
        nav.pop()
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
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize().scrollEndHaptic().overScrollVertical(),
                contentPadding = PaddingValues(
                    start = 12.dp,
                    top = glassBarContentTop(topBarHeight, 10.dp),
                    end = 12.dp,
                    bottom = 24.dp + navBottomPadding(),
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "preset_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        if (allowCurrentContext) {
                            ArrowPreference(
                                title = if (role == SuperTopicPickerRole.TriggerFilter) "不限超话（匹配任意）" else "跟随当前触发的超话",
                                summary = "不指定固定超话，自动匹配当前上下文",
                                endActions = {
                                    if (currentTarget.isBlank()) {
                                        Icon(CoboIcons.Check, null, Modifier.size(18.dp), tint = scheme.primary)
                                    }
                                },
                                cardListPosition = CardListPosition.Head,
                                onClick = { applyPicked("", "") },
                            )
                        }
                        ArrowPreference(
                            title = "手动输入超话名称 / 链接 / ID",
                            summary = currentTarget.takeIf { it.isNotBlank() },
                            cardListPosition = if (allowCurrentContext) CardListPosition.Tail else CardListPosition.Full,
                            onClick = { manualInputOpen = true },
                        )
                    }
                }

                item(key = "followed_section") {
                    SectionTitle("已关注的超话")
                }

                item(key = "followed_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        when {
                            App.repo.guest -> {
                                ArrowPreference(
                                    title = "访客模式无法拉取已关注超话",
                                    summary = "请使用上方「手动输入超话名称 / 链接 / ID」",
                                    enabled = false,
                                    cardListPosition = CardListPosition.Full,
                                )
                            }
                            store.loading -> {
                                ArrowPreference(
                                    title = "正在读取已关注超话…",
                                    enabled = false,
                                    cardListPosition = CardListPosition.Full,
                                )
                            }
                            store.error != null -> {
                                ArrowPreference(
                                    title = store.error!!,
                                    summary = "可使用上方手动输入，或请先登录账号",
                                    enabled = false,
                                    cardListPosition = CardListPosition.Full,
                                )
                            }
                            store.items.isEmpty() -> {
                                ArrowPreference(
                                    title = "暂无已关注超话",
                                    summary = "请使用上方手动输入超话名称或链接",
                                    enabled = false,
                                    cardListPosition = CardListPosition.Full,
                                )
                            }
                            else -> {
                                store.items.forEachIndexed { idx, topic ->
                                    val isSel = currentTarget == topic.id
                                    ArrowPreference(
                                        title = topic.name,
                                        summary = if (topic.checkedInToday) "今日已签到" else null,
                                        endActions = {
                                            if (isSel) {
                                                Icon(CoboIcons.Check, null, Modifier.size(18.dp), tint = scheme.primary)
                                            }
                                        },
                                        cardListPosition = listPositionAt(idx, store.items.size),
                                        onClick = { applyPicked(topic.id, topic.name) },
                                    )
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
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    val railActive = LocalVerticalRailActive.current
                    PublishVerticalRailTopButtons(ownerKey = "anywhere_super_topic_select", topButtons = listOf(backRailButton { nav.pop() }))
                    SmallTopAppBar(
                        title = "选择超话",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                    )
                }
            }
        }
    }

    if (manualInputOpen) {
        AnywhereTextInputDialog(
            title = "输入超话",
            label = "超话名称、链接或 containerId",
            initialValue = currentTarget,
            allowEmpty = true,
            onDismiss = { manualInputOpen = false },
            onConfirm = { value ->
                manualInputOpen = false
                applyPicked(value, "")
            },
        )
    }
}

@Composable
fun AnywhereQuickPickerDialog() {
    val rules = AnywhereEngine.pickerRules
    if (rules.isEmpty()) return
    var show by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<AnywhereRule?>(null) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(rules) {
        picked = null
        settled = false
        show = true
    }

    OverlayDialog(
        show = show,
        title = "选择要触发的 Anywhere",
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                val chosen = picked
                val ctx = AnywhereEngine.pickerContext
                AnywhereEngine.dismissPicker()
                if (chosen != null) AnywhereEngine.runRuleNow(chosen, ctx)
            }
        },
    ) {
        Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) {
            ListPopupColumn {
                rules.forEachIndexed { idx, rule ->
                    DropdownImpl(
                        item = DropdownItem(
                            text = rule.displayTitle(),
                            summary = rule.actionsSummary(),
                        ),
                        optionSize = rules.size,
                        isSelected = false,
                        index = idx,
                        groupKey = "anywhere_quick_picker",
                        onSelectedIndexChange = {
                            picked = rules[it]
                            show = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AnywhereOptionPickerDialog(
    title: String,
    options: List<Pair<String, String>>,
    selectedKey: String,
    groupKey: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }

    OverlayDialog(
        show = show,
        title = title,
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                val picked = result
                if (picked != null) onPick(picked) else onDismiss()
            }
        },
    ) {
        Box(Modifier.fillMaxWidth(), propagateMinConstraints = true) {
            ListPopupColumn {
                options.forEachIndexed { index, (key, label) ->
                    DropdownImpl(
                        item = DropdownItem(text = label),
                        optionSize = options.size,
                        isSelected = key == selectedKey,
                        index = index,
                        groupKey = groupKey,
                        onSelectedIndexChange = {
                            result = options[it].first
                            show = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AnywhereTextInputDialog(
    title: String,
    label: String,
    initialValue: String,
    allowEmpty: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    var show by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf<String?>(null) }
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { show = true }

    val canConfirm = allowEmpty || text.isNotBlank()

    OverlayDialog(
        show = show,
        title = title,
        outsideMargin = DpSize(16.dp, 8.dp),
        onDismissRequest = { show = false },
        onDismissFinished = {
            if (!settled) {
                settled = true
                val result = submitted
                if (result != null) onConfirm(result) else onDismiss()
            }
        },
    ) {
        Column {
            TextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                label = label,
                backgroundMode = TextFieldMode.Line,
                insideMargin = DpSize(0.dp, 8.dp),
                showClearButton = true,
                singleLine = true,
            )
            Spacer(Modifier.height(4.dp))
            DialogButtonBar(
                negative = DialogButtonBarAction(text = "取消", onClick = { show = false }),
                positive = DialogButtonBarAction(
                    text = "确定",
                    enabled = canConfirm,
                    onClick = {
                        if (canConfirm) {
                            submitted = text.trim()
                            show = false
                        }
                    },
                ),
            )
        }
    }
}
