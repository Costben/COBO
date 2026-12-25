package com.cobo.app.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.cobo.app.App
import com.cobo.app.RiskVerifyRequest
import com.cobo.app.data.Api
import com.cobo.app.data.ClientLogin
import com.cobo.app.data.CookieVault
import com.cobo.app.data.WeiboClientProtocol
import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.PlatformBackHandler
import com.cobo.app.platform.PlatformWebViewHandle
import com.cobo.app.platform.copyToClipboard
import com.cobo.app.platform.defaultWebUserAgent
import com.cobo.app.platform.readBundledAssetText
import com.cobo.app.ui.CoboIcons
import com.cobo.app.ui.components.WeiboWebView
import com.cobo.app.ui.components.extractWebViewFallbackUrl
import com.cobo.app.ui.openExternalUrl
import com.cobo.app.ui.pageContainerColor
import com.cobo.app.ui.pageSurfaceColor
import io.github.suqi8.coui.kmp.basic.ButtonDefaults
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.HorizontalDivider
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Close
import io.github.suqi8.coui.kmp.icon.extended.Copy
import io.github.suqi8.coui.kmp.icon.extended.Refresh
import io.github.suqi8.coui.kmp.theme.COUITheme

/**
 * 全局风控安全验证弹层：当点赞、转发、评论、关注或发博触发微博安全验证时，
 * 弹出可见的内嵌网页验证窗口供用户本人直接完成验证，并同步更新后的 Cookie 回当前会话。
 */
@Composable
fun RiskVerifyPrompt() {
    val request = App.pendingRiskVerify
    AnimatedVisibility(
        visible = request != null,
        enter = fadeIn() + slideInVertically { it / 6 },
        exit = fadeOut() + slideOutVertically { it / 6 },
        modifier = Modifier
            .fillMaxSize()
            .zIndex(25f),
    ) {
        if (request != null) {
            key(request.id) {
                RiskVerifyOverlayContent(request = request)
            }
        }
    }
}

@Composable
private fun RiskVerifyOverlayContent(request: RiskVerifyRequest) {
    val scheme = COUITheme.colorScheme
    var webViewRef by remember { mutableStateOf<PlatformWebViewHandle?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var progress by remember { mutableIntStateOf(0) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var pageTitle by remember { mutableStateOf(request.title) }
    var finished by remember { mutableStateOf(false) }

    val shareWebUa = remember {
        val base = runCatching { defaultWebUserAgent() }.getOrDefault(Api.WEB_UA)
        "$base Weibo (${Api.clientUa()})"
    }
    val wbjsBody = remember {
        runCatching {
            (readBundledAssetText("wbjs.js") ?: "").trim().removePrefix("!")
        }.getOrDefault("")
    }

    fun syncCookiesAndFinish(completed: Boolean) {
        if (finished) return
        finished = true
        runCatching {
            val domains = CookieVault.readDomains()
            if (domains.isNotEmpty()) {
                App.repo.absorbWebCookies(domains)
            }
        }
        App.dismissRiskVerify(completed = completed)
        if (completed && request.onCompleted == null) {
            App.toast("验证窗口已关闭，请重试${request.actionLabel}")
        }
    }

    fun injectWbjs(wv: PlatformWebViewHandle) {
        if (wbjsBody.isBlank()) return
        val env = JSONObject()
            .put("aid", App.store.clientAid())
            .put("initTextPercent", 100)
        wv.evaluateJavaScript("if(!window.WeiboJSBridge){($wbjsBody)($env);}")
    }

    fun replyBridge(
        wv: PlatformWebViewHandle,
        cbId: String,
        eventName: String = "",
        params: JSONObject = JSONObject(),
        ok: Boolean = true,
        status: Int = if (ok) 200 else 500,
    ) {
        if (cbId.isBlank()) return
        val msg = JSONObject()
            .put("__msg_type", "callback")
            .put("__callback_id", cbId)
            .put("__event_name", eventName)
            .put("status", status)
            .put("failed", !ok)
            .put("params", params)
        wv.evaluateJavaScript("window.__WeiboJSBridge && window.__WeiboJSBridge._handleMessage($msg);")
    }

    lateinit var dispatchBridgeTransfer: (PlatformWebViewHandle, String) -> Unit

    fun handleVerifyRedirect(wv: PlatformWebViewHandle?, target: String): Boolean {
        return when (val action = parseVerifyRedirectAction(target)) {
            is VerifyRedirectAction.SubmitAlt,
            is VerifyRedirectAction.CloseAndRetry,
            -> {
                syncCookiesAndFinish(completed = true)
                true
            }
            is VerifyRedirectAction.LoadUrl -> {
                wv?.loadUrl(action.url)
                true
            }
            is VerifyRedirectAction.BridgeInvoke -> {
                wv?.evaluateJavaScript("window.__WeiboJSBridge && window.__WeiboJSBridge._messageQueue();")
                true
            }
            is VerifyRedirectAction.BridgeTransfer -> {
                if (wv != null) {
                    val wrapped = JSONObject()
                        .put("scene", action.scene)
                        .put("data", action.data)
                        .toString()
                    dispatchBridgeTransfer(wv, wrapped)
                }
                true
            }
            VerifyRedirectAction.Ignore -> false
        }
    }

    fun handleBridgeAction(wv: PlatformWebViewHandle, item: JSONObject) {
        val action = item.optString("action")
        val cbId = item.optString("__callback_id")
        val protocol = App.repo.activeClientProtocol()
        when (action) {
            "getAid" -> replyBridge(wv, cbId, action, JSONObject().put("aid", App.store.clientAid(protocol.from)))
            "getWM" -> replyBridge(wv, cbId, action, JSONObject().put("wm", protocol.wm))
            "getNetworkType" -> {
                val netType = when (Api.networkType()) {
                    "wifi" -> "wifi"
                    "none" -> "fail"
                    else -> "wwan"
                }
                replyBridge(wv, cbId, action, JSONObject().put("network_type", netType))
            }
            "CheckCanOpenUrl" -> replyBridge(wv, cbId, action, JSONObject().put("canOpenUrl", false))
            "getBrowserInfo" -> replyBridge(
                wv,
                cbId,
                action,
                JSONObject()
                    .put("clientVersion", protocol.versionName)
                    .put("browserType", "normal")
                    .put("from", protocol.from)
                    .put("wm", protocol.wm)
                    .put("oldwm", Api.oldWm())
                    .put("ua", Api.clientUa(protocol))
                    .put("c", "android")
                    .put("uid", App.repo.currentUidOrNull().orEmpty())
                    .put("lang", "zh_CN")
                    .put("networktype", Api.networkType()),
            )
            // 探测 loginWeiboAccount 时返回失败，避免页面误以为已完成会话同步而停在空白页。
            "loginWeiboAccount" -> replyBridge(wv, cbId, action, ok = false, status = 500)
            "closeBrowser", "close", "closePlatformWebViewHandle", "dismiss", "loginWithALT" -> {
                replyBridge(wv, cbId, action)
                syncCookiesAndFinish(completed = true)
            }
            "openURL", "openBrowser", "openScheme", "openWindow" -> {
                val targetUrl = extractBridgeTargetUrl(item).orEmpty()
                replyBridge(wv, cbId, action)
                if (targetUrl.isNotBlank() && !handleVerifyRedirect(wv, targetUrl)) {
                    val resolved = extractWebViewFallbackUrl(targetUrl) ?: targetUrl
                    if (resolved.startsWith("http://", true) || resolved.startsWith("https://", true)) {
                        wv.loadUrl(resolved)
                    }
                }
            }
            "setBrowserTitle",
            "setImmersiveStyle",
            "setBrowserGestureBackEnable",
            "setTopNavigationOptionItems",
            "privateChangeFont",
            "visibilityChange",
            -> replyBridge(wv, cbId, action)
            else -> replyBridge(wv, cbId, action, ok = false, status = 501)
        }
    }

    dispatchBridgeTransfer = { wv, raw ->
        val json = runCatching { JSONObject(raw) }.getOrNull()
        if (json != null) {
            val scene = json.optString("scene")
            if (scene == "SCENE_MESSAGEQUEUE") {
                val items = runCatching { JSONArray(json.optString("data")) }.getOrNull()
                if (items != null) {
                    for (i in 0 until items.length()) {
                        items.optJSONObject(i)?.let { handleBridgeAction(wv, it) }
                    }
                }
            } else if (extractAltFromBridgeItem(json) != null) {
                syncCookiesAndFinish(completed = true)
            }
        }
    }

    PlatformBackHandler {
        if (canGoBack) {
            webViewRef?.goBack()
        } else {
            syncCookiesAndFinish(completed = false)
        }
    }

    val currentUrl: () -> String = {
        webViewRef?.currentUrl
            ?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
            ?: request.url
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pageSurfaceColor())
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .testTag("risk_verify_overlay"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(pageContainerColor())
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HighlightedIconButton(
                onClick = { syncCookiesAndFinish(completed = false) },
                modifier = Modifier.testTag("risk_verify_close"),
            ) {
                Icon(COUIIcons.Close, contentDescription = "关闭验证", modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageTitle,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = request.message.substringBefore('\n'),
                    fontSize = 11.sp,
                    color = scheme.onSurfaceSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HighlightedIconButton(
                onClick = {
                    copyToClipboard(currentUrl(), "verify_url")
                    App.toast("已复制验证链接")
                },
                modifier = Modifier.testTag("risk_verify_copy"),
            ) {
                Icon(COUIIcons.Copy, contentDescription = "复制验证链接", modifier = Modifier.size(20.dp))
            }
            HighlightedIconButton(
                onClick = { openExternalUrl(App.context, currentUrl()) },
                modifier = Modifier.testTag("risk_verify_open_external"),
            ) {
                Icon(CoboIcons.Globe, contentDescription = "在浏览器中打开", modifier = Modifier.size(22.dp))
            }
            HighlightedIconButton(
                onClick = {
                    loadError = null
                    webViewRef?.reload()
                },
                modifier = Modifier.testTag("risk_verify_reload"),
            ) {
                Icon(COUIIcons.Refresh, contentDescription = "刷新验证页", modifier = Modifier.size(20.dp))
            }
        }
        HorizontalDivider()
        if (request.isFallbackUrl) {
            Text(
                text = request.message,
                fontSize = 12.sp,
                color = scheme.onSurfaceSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(scheme.surfaceContainer)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            WeiboWebView(
                url = request.url,
                modifier = Modifier.fillMaxSize(),
                useSessionCookie = true,
                clearCookies = false,
                userAgent = shareWebUa,
                onConfigure = { webViewRef = it },
                onBackAvailable = { canGoBack = it },
                onTitleChanged = { newTitle ->
                    val trimmed = newTitle.trim()
                    if (trimmed.isNotEmpty() && !trimmed.startsWith("http", ignoreCase = true)) {
                        pageTitle = trimmed
                    }
                },
                onUrlLoading = { wv, target ->
                    val action = parseVerifyRedirectAction(target)
                    if (action != VerifyRedirectAction.Ignore) {
                        handleVerifyRedirect(wv, target)
                    } else {
                        false
                    }
                },
                onCustomScheme = { target -> handleVerifyRedirect(webViewRef, target) },
                onPageStarted = { _, _ -> loadError = null },
                onPageCommitVisible = { wv, committedUrl ->
                    if (!handleVerifyRedirect(wv, committedUrl)) injectWbjs(wv)
                },
                onProgressChanged = { wv, newProgress ->
                    progress = newProgress
                    if (newProgress >= 10) injectWbjs(wv)
                },
                onPageFinished = { finishedUrl ->
                    val wv = webViewRef ?: return@WeiboWebView
                    if (!handleVerifyRedirect(wv, finishedUrl)) injectWbjs(wv)
                },
                onCloseWindow = { syncCookiesAndFinish(completed = true) },
                onReceivedError = { _, code, desc ->
                    loadError = if (desc.isNotBlank()) "验证页面加载异常（$code）：$desc" else "验证页面加载异常（$code）"
                },
            )
            if (progress in 1..99) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth(progress / 100f)
                        .height(2.dp)
                        .background(scheme.primary),
                )
            }
        }
        HorizontalDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(pageContainerColor())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!loadError.isNullOrBlank()) {
                Text(
                    text = loadError.orEmpty(),
                    fontSize = 12.sp,
                    color = scheme.error,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    text = "重新加载",
                    onClick = {
                        loadError = null
                        webViewRef?.reload()
                    },
                    modifier = Modifier.weight(1f).testTag("risk_verify_retry_load"),
                )
                TextButton(
                    text = "已完成验证",
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                    onClick = { syncCookiesAndFinish(completed = true) },
                    modifier = Modifier.weight(1f).testTag("risk_verify_done"),
                )
            }
        }
    }
}
