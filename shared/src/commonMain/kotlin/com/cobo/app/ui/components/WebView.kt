package com.cobo.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.cobo.app.App
import com.cobo.app.data.Api
import com.cobo.app.data.CookieVault
import com.cobo.app.platform.ExternalAppTarget
import com.cobo.app.platform.PlatformWebViewHandle
import com.cobo.app.platform.PlatformWeiboWebView
import com.cobo.app.platform.inspectExternalAppLink
import com.cobo.app.platform.launchExternalAppLink
import com.cobo.app.platform.urlDecode
import com.cobo.app.ui.resolveWeiboLink

@Composable
fun WeiboWebView(
    url: String,
    modifier: Modifier = Modifier,
    useSessionCookie: Boolean = true,
    clearCookies: Boolean = false,
    userAgent: String = Api.WEB_UA,
    onConfigure: (PlatformWebViewHandle) -> Unit = {},
    onCreated: (PlatformWebViewHandle) -> Unit = {},
    onBackAvailable: (Boolean) -> Unit = {},
    onUrlLoading: (PlatformWebViewHandle, String) -> Boolean = { _, _ -> false },
    onCustomScheme: (String) -> Boolean = { false },
    onPageStarted: (PlatformWebViewHandle, String) -> Unit = { _, _ -> },
    onPageCommitVisible: (PlatformWebViewHandle, String) -> Unit = { _, _ -> },
    onProgressChanged: (PlatformWebViewHandle, Int) -> Unit = { _, _ -> },
    onPageFinished: (String) -> Unit = {},
    onCloseWindow: () -> Unit = {},
    onConsoleMessage: (String) -> Unit = {},
    onReceivedError: (String, Int, String) -> Unit = { _, _, _ -> },
    onJsBridgeAlt: ((String) -> Unit)? = null,
    onTitleChanged: (String) -> Unit = {},
    onCustomSchemeGesture: ((String, Boolean) -> Boolean)? = null,
) {
    val cookies = if (useSessionCookie && !clearCookies) {
        val sessionCookies = App.repo.session?.cookies
        if (!sessionCookies.isNullOrEmpty()) {
            sessionCookies
        } else {
            App.repo.cookie()?.let { CookieVault.seed(it) }.orEmpty()
        }
    } else {
        emptyMap()
    }
    PlatformWeiboWebView(
        url = url,
        modifier = modifier,
        useSessionCookie = useSessionCookie,
        clearCookies = clearCookies,
        userAgent = userAgent,
        initialCookies = cookies,
        onCreated = { handle ->
            onConfigure(handle)
            onCreated(handle)
        },
        onBackAvailable = onBackAvailable,
        onUrlLoading = onUrlLoading,
        onCustomScheme = onCustomScheme,
        onPageStarted = onPageStarted,
        onPageCommitVisible = onPageCommitVisible,
        onProgressChanged = onProgressChanged,
        onPageFinished = onPageFinished,
        onCloseWindow = onCloseWindow,
        onConsoleMessage = onConsoleMessage,
        onReceivedError = onReceivedError,
        onJsBridgeAlt = onJsBridgeAlt,
        onTitleChanged = onTitleChanged,
        onCustomSchemeGesture = onCustomSchemeGesture,
    )
}

@Stable
class ExternalAppPromptHandler(
    private val onLoadFallback: (String) -> Unit,
    private val onNotify: (String) -> Unit,
) {
    internal var pendingTarget by mutableStateOf<ExternalAppTarget?>(null)
    private val dismissedAutoKeys = HashSet<String>()

    fun handle(target: String, hasGesture: Boolean): Boolean {
        val trimmed = target.trim()
        if (trimmed.isBlank()) return false
        val lower = trimmed.lowercase()
        if (lower.startsWith("sinaweibo://") || lower.startsWith("weibo://")) {
            val resolved = resolveWeiboLink(trimmed)
            if (resolved != null && (resolved.startsWith("http://", true) || resolved.startsWith("https://", true))) {
                onLoadFallback(resolved)
                return true
            }
        }
        val appTarget = inspectExternalAppLink(trimmed) ?: run {
            val fallback = extractWebViewFallbackUrl(trimmed)
            if (fallback != null) {
                onLoadFallback(fallback)
                return true
            }
            return false
        }
        if (!appTarget.isInstalled && !hasGesture) {
            appTarget.fallbackUrl?.let(onLoadFallback)
            return true
        }
        val key = appTarget.packageName.ifBlank { appTarget.scheme }
        if (pendingTarget != null) return true
        if (!hasGesture && key.isNotBlank() && key in dismissedAutoKeys) {
            appTarget.fallbackUrl?.let(onLoadFallback)
            return true
        }
        pendingTarget = appTarget
        return true
    }

    internal fun dismiss(target: ExternalAppTarget) {
        val key = target.packageName.ifBlank { target.scheme }
        if (key.isNotBlank()) dismissedAutoKeys.add(key)
        if (pendingTarget === target) pendingTarget = null
    }

    internal fun confirm(target: ExternalAppTarget) {
        if (pendingTarget === target) pendingTarget = null
        if (!launchExternalAppLink(target.url)) {
            val fb = target.fallbackUrl
            if (!fb.isNullOrBlank()) {
                onLoadFallback(fb)
            } else {
                onNotify("未安装可打开此链接的应用")
            }
        }
    }
}

@Composable
fun rememberExternalAppPromptHandler(
    onLoadFallback: (String) -> Unit,
    onNotify: (String) -> Unit = App::toast,
): ExternalAppPromptHandler {
    val currentLoadFallback by rememberUpdatedState(onLoadFallback)
    val currentNotify by rememberUpdatedState(onNotify)
    return remember {
        ExternalAppPromptHandler(
            onLoadFallback = { currentLoadFallback(it) },
            onNotify = { currentNotify(it) },
        )
    }
}

@Composable
fun ExternalAppPromptDialog(handler: ExternalAppPromptHandler) {
    val targetApp = handler.pendingTarget ?: return
    key(targetApp.url, targetApp.scheme, targetApp.packageName) {
        val appTitle = targetApp.appName.ifBlank { "外部应用" }
        val detailSuffix = targetApp.packageName.ifBlank { targetApp.scheme }
        val promptMessage = if (detailSuffix.isNotBlank()) {
            "是否使用 [$appTitle] 打开此链接？\n($detailSuffix)"
        } else {
            "是否使用 [$appTitle] 打开此链接？"
        }
        ConfirmDialog(
            title = appTitle,
            message = promptMessage,
            confirmText = "打开",
            centered = true,
            onDismiss = { handler.dismiss(targetApp) },
            onConfirm = { handler.confirm(targetApp) },
        )
    }
}

fun isStandardWebScheme(raw: String): Boolean {
    val lower = raw.trim().lowercase()
    return lower.startsWith("http://") ||
        lower.startsWith("https://") ||
        lower.startsWith("about:") ||
        lower.startsWith("javascript:") ||
        lower.startsWith("data:") ||
        lower.startsWith("blob:")
}

fun cleanMobileChromeUserAgent(defaultUa: String): String {
    val trimmed = defaultUa.trim()
    if (trimmed.isBlank()) return Api.WEB_UA
    return trimmed
        .replace(Regex(";\\s*wv(?=\\))", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\bVersion/\\S+\\s+", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s{2,}"), " ")
        .trim()
}

fun extractWebViewFallbackUrl(raw: String): String? {
    extractIntentFallbackUrl(raw)?.let { return it }
    val trimmed = raw.trim()
    val lower = trimmed.lowercase()
    val isWeiboBrowserScheme = lower.startsWith("sinaweibo://browser") ||
        lower.startsWith("sinaweibo://slidebrowser") ||
        lower.startsWith("weibo://browser")
    if (!isWeiboBrowserScheme) return null
    val query = trimmed.substringAfter('?', "").substringBefore('#')
    if (query.isBlank()) return null
    val encoded = query.split('&')
        .firstOrNull { it.substringBefore('=').equals("url", ignoreCase = true) }
        ?.substringAfter('=', "")
        .orEmpty()
    if (encoded.isBlank()) return null
    val decoded = runCatching { urlDecode(encoded) }.getOrDefault(encoded).trim()
    return decoded.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
}

internal fun extractIntentFallbackUrl(raw: String): String? {
    if (!raw.startsWith("intent://", ignoreCase = true)) return null
    val marker = "S.browser_fallback_url="
    val at = raw.indexOf(marker)
    if (at < 0) return null
    val encoded = raw.substring(at + marker.length).substringBefore(';')
    val decoded = runCatching { urlDecode(encoded) }.getOrDefault(encoded)
    return decoded.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
}
