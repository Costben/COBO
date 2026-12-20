package com.cobo.app.mcp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cobo.app.platform.KeyValueStore
import com.cobo.app.platform.PlatformSecretStore
import com.cobo.app.platform.copyToClipboard
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.formatEpochMillis
import com.cobo.app.platform.ioDispatcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 管理本地 MCP 服务的生命周期、持久化配置、Bearer 密钥轮换、写权限开关与调用历史。
 * 默认监听 18766 端口（与酷安默认 18765 错开，支持同机共存）。
 */
class McpService(
    private val handler: McpToolHandler = WeiboMcpExecutor(),
) {
    private val kv = KeyValueStore("cobo_mcp")
    private val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var protocol: CoboMcpProtocol? = null
    private var server: PlatformMcpHttpServer? = null

    var running by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var port by mutableIntStateOf(kv.getInt(KEY_PORT, DEFAULT_PORT).takeIf { it in 1024..65535 } ?: DEFAULT_PORT)
        private set
    var lan by mutableStateOf(kv.getBoolean(KEY_LAN, false))
        private set
    var allowWrite by mutableStateOf(kv.getBoolean(KEY_ALLOW_WRITE, true))
        private set
    var addresses by mutableStateOf<List<String>>(emptyList())
        private set
    var history by mutableStateOf<List<String>>(emptyList())
        private set

    val url: String
        get() = "http://127.0.0.1:$port/mcp"

    private var token: String
        get() {
            val raw = kv.getString(KEY_TOKEN).orEmpty()
            if (raw.isBlank()) return ""
            return PlatformSecretStore.open(raw)?.takeIf { it.isNotBlank() } ?: raw
        }
        set(value) {
            val stored = runCatching { PlatformSecretStore.seal(value) }.getOrDefault(value)
            kv.putString(KEY_TOKEN, stored)
        }

    suspend fun restore() {
        if (kv.getBoolean(KEY_ENABLED, false)) {
            enable(true)
        }
    }

    suspend fun enable(value: Boolean) {
        if (busy || running == value) return
        busy = true
        error = null
        var candidate: PlatformMcpHttpServer? = null
        try {
            if (value) {
                val activePort = port
                if (activePort !in 1024..65535) throw IllegalStateException("端口无效")
                if (token.length < 32) rotate()
                val activeToken = token
                lateinit var proto: CoboMcpProtocol
                proto = CoboMcpProtocol(
                    handler = handler,
                    token = activeToken,
                    allowWrite = allowWrite,
                    onCall = { name, ok ->
                        val time = formatEpochMillis(currentTimeMillis(), "HH:mm:ss")
                        val entry = "$time   $name   ${if (ok) "成功" else "失败"}"
                        mainScope.launch {
                            history = (listOf(entry) + history).take(MAX_HISTORY)
                        }
                    },
                    isActive = { candidate?.port != null },
                )
                candidate = PlatformMcpHttpServer(proto, ioDispatcher)
                val lanHosts = if (lan) {
                    withContext(ioDispatcher) { discoverMcpLanAddresses() }
                } else {
                    emptyList()
                }
                withContext(ioDispatcher) {
                    candidate.start(activePort, lan = lan)
                }
                syncMcpForegroundService(running = true, port = activePort, lan = lan)
                addresses = lanHosts
                protocol = proto
                server = candidate
                running = true
            } else {
                val active = server
                server = null
                protocol = null
                running = false
                addresses = emptyList()
                withContext(ioDispatcher) { active?.stop() }
                syncMcpForegroundService(running = false, port = port, lan = lan)
            }
            kv.putBoolean(KEY_ENABLED, value)
        } catch (e: CancellationException) {
            withContext(ioDispatcher) { candidate?.stop() }
            throw e
        } catch (e: Throwable) {
            withContext(ioDispatcher) { candidate?.stop() }
            server = null
            protocol = null
            running = false
            addresses = emptyList()
            kv.putBoolean(KEY_ENABLED, false)
            runCatching { syncMcpForegroundService(running = false, port = port, lan = lan) }
            error = e.message?.takeIf { it.isNotBlank() } ?: "无法监听端口，请更换端口后重试"
        } finally {
            busy = false
        }
    }

    fun configure(newPort: Int? = null, allowLan: Boolean? = null) {
        if (running || busy) return
        if (newPort != null && newPort in 1024..65535) {
            port = newPort
            kv.putInt(KEY_PORT, newPort)
        }
        if (allowLan != null) {
            lan = allowLan
            kv.putBoolean(KEY_LAN, allowLan)
        }
        error = null
    }

    /** 写权限支持运行期即时热切换，无需重启监听端口。 */
    fun updateAllowWrite(enabled: Boolean) {
        allowWrite = enabled
        kv.putBoolean(KEY_ALLOW_WRITE, enabled)
        protocol?.allowWrite = enabled
    }

    fun rotate() {
        val next = generateMcpSecureToken()
        token = next
        protocol?.token = next
    }

    /** 设置用户自定义的 Bearer 密钥（至少 32 位且不含空白/控制字符），运行期即时生效。 */
    fun updateCustomToken(raw: String): Boolean {
        val cleaned = raw.trim()
        if (cleaned.length < 32 || cleaned.length > 128) return false
        if (cleaned.any { it <= ' ' || it.code > 126 }) return false
        token = cleaned
        protocol?.token = cleaned
        return true
    }

    fun copy(tokenOnly: Boolean = false, host: String? = null): Boolean {
        if (!running) return false
        val activeToken = token
        if (activeToken.length < 32) return false
        val targetUrl = if (host == null) url else "http://$host:$port/mcp"
        val payload = if (tokenOnly) activeToken else buildCoboMcpClientConfigJson(targetUrl, activeToken)
        copyToClipboard(payload, label = "cobo_mcp")
        return true
    }

    fun clearHistory() {
        history = emptyList()
    }

    companion object {
        private const val KEY_ENABLED = "mcpEnabled"
        private const val KEY_PORT = "mcpPort"
        private const val KEY_LAN = "mcpLan"
        private const val KEY_ALLOW_WRITE = "mcpAllowWrite"
        private const val KEY_TOKEN = "mcpToken"
        const val DEFAULT_PORT = 18766
        private const val MAX_HISTORY = 30
    }
}
