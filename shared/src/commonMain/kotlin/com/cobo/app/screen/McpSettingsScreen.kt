package com.cobo.app.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.mcp.CoboMcpProtocol
import com.cobo.app.ui.AppBarSurface
import com.cobo.app.ui.LocalVerticalRailActive
import com.cobo.app.ui.NavState
import com.cobo.app.ui.PinnedBarDensity
import com.cobo.app.ui.PublishVerticalRailTopButtons
import com.cobo.app.ui.WallpaperBackdropLayer
import com.cobo.app.ui.backRailButton
import com.cobo.app.ui.blurEffectsEnabled
import com.cobo.app.ui.components.BackIconButton
import com.cobo.app.ui.components.ConfirmDialog
import com.cobo.app.ui.components.navBottomPadding
import com.cobo.app.ui.glassBarContentTop
import com.cobo.app.ui.layerBackdropIf
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import com.cobo.app.ui.pinnedHeight
import com.cobo.app.ui.rememberListScrollFraction
import com.cobo.app.ui.rememberTopBarOverscrollTracker
import com.cobo.app.ui.topBarOverscroll
import com.cobo.app.ui.wallpaperCardColors
import io.github.suqi8.coui.kmp.basic.BasicComponent
import io.github.suqi8.coui.kmp.basic.BindScrollToTop
import io.github.suqi8.coui.kmp.blur.LocalBackdrop
import io.github.suqi8.coui.kmp.blur.rememberLayerBackdrop
import io.github.suqi8.coui.kmp.basic.Card
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.CardListPosition
import io.github.suqi8.coui.kmp.basic.LocalEdgeToEdge
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.SmallTopAppBar
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.basic.TextField
import io.github.suqi8.coui.kmp.basic.TextFieldDefaults
import io.github.suqi8.coui.kmp.basic.TextFieldMode
import io.github.suqi8.coui.kmp.basic.TopAppBarDefaults
import io.github.suqi8.coui.kmp.layout.DialogButtonBar
import io.github.suqi8.coui.kmp.layout.DialogButtonBarAction
import io.github.suqi8.coui.kmp.layout.DialogDefaults
import io.github.suqi8.coui.kmp.overlay.OverlayDialog
import io.github.suqi8.coui.kmp.preference.ArrowPreference
import io.github.suqi8.coui.kmp.preference.SwitchPreference
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.utils.overScrollVertical
import io.github.suqi8.coui.kmp.utils.scrollEndHaptic
import kotlinx.coroutines.launch

/** MCP 服务设置：本地/局域网监听开关、AI 写入接管权限、端口、配置一键复制、重置密钥与调用记录。 */
@Composable
fun McpSettingsScreen(nav: NavState) {
    val service = App.mcpService
    val scope = rememberCoroutineScope()
    val blurEffects = blurEffectsEnabled()

    val pageColor = pageContainerColor()
    val backdrop = rememberLayerBackdrop()
    val topBarHeight = pinnedHeight(TopAppBarDefaults.SmallTopAppBarCenterHeight)
    val listState = rememberLazyListState()
    val topBarOverscroll = rememberTopBarOverscrollTracker(listState)
    BindScrollToTop(listState)

    var showPortDialog by remember { mutableStateOf(false) }
    var showRotateDialog by remember { mutableStateOf(false) }
    var showCustomTokenDialog by remember { mutableStateOf(false) }
    var capabilityDialogWrite by remember { mutableStateOf<Boolean?>(null) }

    val locked = service.running || service.busy

    fun copyConfig(host: String? = null, tokenOnly: Boolean = false) {
        val ok = runCatching { service.copy(tokenOnly = tokenOnly, host = host) }.getOrDefault(false)
        App.toast(if (ok) "已复制，内容含密钥，请勿分享" else "复制失败")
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    Text(
                        text = "在本地提供 MCP 接口，供 AI 客户端读取或操控微博。",
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = COUITheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }

                item {
                    SmallTitle("服务")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        SwitchPreference(
                            title = "启用 MCP 服务",
                            summary = service.error ?: if (service.running) {
                                "运行中 · ${service.url}"
                            } else {
                                "退出应用后停止"
                            },
                            checked = service.running,
                            enabled = !service.busy,
                            onCheckedChange = { enabled -> scope.launch { service.enable(enabled) } },
                            cardListPosition = CardListPosition.Head,
                            modifier = Modifier.testTag("settings_mcp_enable"),
                        )
                        SwitchPreference(
                            title = "允许 AI 操控与写入",
                            summary = if (service.allowWrite) {
                                "已开启写入与界面操控"
                            } else {
                                "仅只读与诊断"
                            },
                            checked = service.allowWrite,
                            onCheckedChange = { allow -> service.updateAllowWrite(allow) },
                            cardListPosition = CardListPosition.Middle,
                            modifier = Modifier.testTag("settings_mcp_allow_write"),
                        )
                        ArrowPreference(
                            title = "监听端口",
                            summary = if (locked) "停止服务后可修改" else "默认 18766",
                            statusText = "${service.port}",
                            enabled = !locked,
                            cardListPosition = CardListPosition.Middle,
                            onClick = { showPortDialog = true },
                            modifier = Modifier.testTag("settings_mcp_port"),
                        )
                        SwitchPreference(
                            title = "允许局域网连接",
                            summary = "仅限可信局域网（明文传输）",
                            checked = service.lan,
                            enabled = !locked,
                            onCheckedChange = { allow -> service.configure(allowLan = allow) },
                            cardListPosition = CardListPosition.Tail,
                            modifier = Modifier.testTag("settings_mcp_lan"),
                        )
                    }
                }

                if (service.running) {
                    item {
                        SmallTitle("连接")
                        val lanAddresses = if (service.lan) service.addresses else emptyList()
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = CardDefaults.GroupCornerRadius,
                            insideMargin = PaddingValues(0.dp),
                            colors = wallpaperCardColors(),
                            weight = CardDefaults.GroupWeight,
                        ) {
                            BasicComponent(
                                title = "复制本机连接配置",
                                summary = service.url,
                                cardListPosition = CardListPosition.Head,
                                onClick = { copyConfig() },
                            )
                            lanAddresses.forEach { host ->
                                BasicComponent(
                                    title = "复制局域网配置",
                                    summary = "http://$host:${service.port}/mcp",
                                    cardListPosition = CardListPosition.Middle,
                                    onClick = { copyConfig(host = host) },
                                )
                            }
                            BasicComponent(
                                title = "仅复制 Bearer 密钥",
                                summary = "请勿分享给他人",
                                cardListPosition = CardListPosition.Middle,
                                onClick = { copyConfig(tokenOnly = true) },
                            )
                            BasicComponent(
                                title = "自定义密钥",
                                summary = "手动指定 ≥32 位密钥",
                                cardListPosition = CardListPosition.Middle,
                                onClick = { showCustomTokenDialog = true },
                                modifier = Modifier.testTag("settings_mcp_custom_token"),
                            )
                            BasicComponent(
                                title = "重置密钥",
                                summary = "旧密钥立即失效",
                                cardListPosition = CardListPosition.Tail,
                                onClick = { showRotateDialog = true },
                            )
                        }
                    }
                }

                item {
                    SmallTitle("开放能力")
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        ArrowPreference(
                            title = "读取与诊断",
                            summary = "${CoboMcpProtocol.READ_TOOL_COUNT} 项只读工具",
                            cardListPosition = CardListPosition.Head,
                            onClick = { capabilityDialogWrite = false },
                            modifier = Modifier.testTag("settings_mcp_read_caps"),
                        )
                        ArrowPreference(
                            title = "互动与操控",
                            summary = "${CoboMcpProtocol.WRITE_TOOL_COUNT} 项写入工具",
                            cardListPosition = CardListPosition.Tail,
                            onClick = { capabilityDialogWrite = true },
                            modifier = Modifier.testTag("settings_mcp_write_caps"),
                        )
                    }
                }

                item {
                    SmallTitle("调用记录")
                    val entries = service.history
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = CardDefaults.GroupCornerRadius,
                        insideMargin = PaddingValues(0.dp),
                        colors = wallpaperCardColors(),
                        weight = CardDefaults.GroupWeight,
                    ) {
                        BasicComponent(
                            title = "最近调用",
                            summary = if (entries.isEmpty()) "暂无记录" else "本次运行最近 30 条",
                            cardListPosition = if (entries.isEmpty()) CardListPosition.Full else CardListPosition.Head,
                            endActions = {
                                if (entries.isNotEmpty()) {
                                    TextButton(
                                        text = "清空",
                                        onClick = { service.clearHistory() },
                                    )
                                }
                            },
                        )
                        entries.forEachIndexed { index, entry ->
                            BasicComponent(
                                title = entry,
                                cardListPosition = if (index == entries.lastIndex) {
                                    CardListPosition.Tail
                                } else {
                                    CardListPosition.Middle
                                },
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
                val railActive = LocalVerticalRailActive.current
                PublishVerticalRailTopButtons(
                    ownerKey = "mcp_settings",
                    topButtons = listOf(backRailButton { nav.pop() }),
                )
                AppBarSurface(
                    modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    containerColor = pageColor,
                    scrollFraction = rememberListScrollFraction(listState, topBarOverscroll),
                ) {
                    SmallTopAppBar(
                        title = "MCP 服务",
                        color = Color.Transparent,
                        showDivider = false,
                        gradientGlass = false,
                        navigationIcon = { if (!railActive) BackIconButton { nav.pop() } },
                    )
                }
            }
        }
    }

    if (showPortDialog) {
        var portInput by remember(service.port) { mutableStateOf("${service.port}") }
        var portError by remember { mutableStateOf<String?>(null) }
        var show by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { show = true }

        OverlayDialog(
            show = show,
            title = "监听端口",
            outsideMargin = DpSize(16.dp, 8.dp),
            onDismissRequest = { show = false },
            onDismissFinished = { showPortDialog = false },
        ) {
            val textMargin = DialogDefaults.insideMargin.width
            Column(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = textMargin)) {
                    TextField(
                        value = portInput,
                        onValueChange = {
                            portInput = it
                            portError = null
                        },
                        label = "端口（1024 - 65535）",
                        backgroundMode = TextFieldMode.Line,
                        insideMargin = DpSize(0.dp, 8.dp),
                        colors = TextFieldDefaults.textFieldColors(
                            unfocusedBorderColor = COUITheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.45f),
                        ),
                        singleLine = true,
                        showClearButton = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    portError?.let { msg ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = msg,
                            fontSize = 12.sp,
                            color = COUITheme.colorScheme.error,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                DialogButtonBar(
                    negative = DialogButtonBarAction(text = "取消", onClick = { show = false }),
                    positive = DialogButtonBarAction(
                        text = "保存",
                        onClick = {
                            val parsed = portInput.trim().toIntOrNull()
                            if (parsed == null || parsed !in 1024..65535) {
                                portError = "请输入 1024 至 65535 之间的整数"
                            } else {
                                service.configure(newPort = parsed)
                                show = false
                            }
                        },
                    ),
                )
            }
        }
    }

    if (showCustomTokenDialog) {
        var tokenInput by remember { mutableStateOf("") }
        var tokenError by remember { mutableStateOf<String?>(null) }
        var show by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { show = true }

        OverlayDialog(
            show = show,
            title = "自定义密钥",
            outsideMargin = DpSize(16.dp, 8.dp),
            onDismissRequest = { show = false },
            onDismissFinished = { showCustomTokenDialog = false },
        ) {
            val textMargin = DialogDefaults.insideMargin.width
            Column(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(horizontal = textMargin)) {
                    TextField(
                        value = tokenInput,
                        onValueChange = {
                            tokenInput = it
                            tokenError = null
                        },
                        label = "Bearer 密钥（32 - 128 位可见 ASCII）",
                        backgroundMode = TextFieldMode.Line,
                        insideMargin = DpSize(0.dp, 8.dp),
                        colors = TextFieldDefaults.textFieldColors(
                            unfocusedBorderColor = COUITheme.colorScheme.onSurfaceSecondary.copy(alpha = 0.45f),
                        ),
                        singleLine = true,
                        showClearButton = true,
                        modifier = Modifier.fillMaxWidth().testTag("settings_mcp_custom_token_input"),
                    )
                    tokenError?.let { msg ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = msg,
                            fontSize = 12.sp,
                            color = COUITheme.colorScheme.error,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                DialogButtonBar(
                    negative = DialogButtonBarAction(text = "取消", onClick = { show = false }),
                    positive = DialogButtonBarAction(
                        text = "保存",
                        onClick = {
                            if (service.updateCustomToken(tokenInput)) {
                                show = false
                                App.toast("已更新自定义 MCP 密钥")
                            } else {
                                tokenError = "请输入 32 至 128 位不含空格的可见 ASCII 字符"
                            }
                        },
                    ),
                )
            }
        }
    }

    if (showRotateDialog) {
        ConfirmDialog(
            title = "重置密钥？",
            message = "原密钥将立即失效。",
            confirmText = "重置",
            onDismiss = { showRotateDialog = false },
            onConfirm = {
                service.rotate()
                showRotateDialog = false
                App.toast("已生成新的 MCP 密钥")
            },
        )
    }

    capabilityDialogWrite?.let { isWrite ->
        val tools = remember(isWrite) {
            CoboMcpProtocol.TOOL_SUMMARIES.filter { it.requiresWrite == isWrite }
        }
        val title = if (isWrite) "互动与操控（${tools.size} 项）" else "读取与诊断（${tools.size} 项）"
        var show by remember(isWrite) { mutableStateOf(false) }
        LaunchedEffect(isWrite) { show = true }
        val textMargin = DialogDefaults.insideMargin.width
        val scheme = COUITheme.colorScheme
        OverlayDialog(
            show = show,
            title = title,
            outsideMargin = DpSize(16.dp, 8.dp),
            onDismissRequest = { show = false },
            onDismissFinished = { capabilityDialogWrite = null },
        ) {
            Column(Modifier.fillMaxWidth()) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    contentPadding = PaddingValues(horizontal = textMargin, vertical = 4.dp),
                ) {
                    items(tools.size) { index ->
                        val tool = tools[index]
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = tool.name,
                                fontSize = 14.sp,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = tool.description,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = scheme.onSurfaceSecondary,
                            )
                        }
                        if (index < tools.lastIndex) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(0.5.dp)
                                    .background(scheme.dividerLine),
                            )
                        }
                    }
                }
                DialogButtonBar(
                    negative = null,
                    positive = DialogButtonBarAction(
                        text = "知道了",
                        recommended = true,
                        onClick = { show = false },
                    ),
                )
            }
        }
    }
}
