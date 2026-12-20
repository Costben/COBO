@file:OptIn(ExperimentalForeignApi::class)

package com.cobo.app.mcp

import com.cobo.app.platform.base64Encode
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import platform.Foundation.NSLock
import platform.darwin.freeifaddrs
import platform.darwin.getifaddrs
import platform.darwin.ifaddrs
import platform.posix.AF_INET
import platform.posix.INADDR_ANY
import platform.posix.INADDR_LOOPBACK
import platform.posix.INET_ADDRSTRLEN
import platform.posix.SHUT_RDWR
import platform.posix.SOCK_STREAM
import platform.posix.SOL_SOCKET
import platform.posix.SO_NOSIGPIPE
import platform.posix.SO_RCVTIMEO
import platform.posix.SO_REUSEADDR
import platform.posix.SO_SNDTIMEO
import platform.posix.accept
import platform.posix.arc4random_buf
import platform.posix.bind
import platform.posix.close
import platform.posix.getsockname
import platform.posix.listen
import platform.posix.recv
import platform.posix.send
import platform.posix.setsockopt
import platform.posix.shutdown
import platform.posix.sockaddr
import platform.posix.sockaddr_in
import platform.posix.socket
import platform.posix.socklen_tVar
import platform.posix.timeval
import kotlin.concurrent.Volatile

internal actual class McpCallGate actual constructor(
    private val intervalMillis: Long,
    private val clockNanos: () -> Long,
) {
    private val lock = NSLock()
    private var busy = false
    private var lastCallNanos = Long.MIN_VALUE

    actual fun tryAcquire(): Boolean {
        lock.lock()
        try {
            if (busy) return false
            val now = clockNanos()
            val intervalNanos = intervalMillis * 1_000_000L
            if (lastCallNanos != Long.MIN_VALUE && now - lastCallNanos < intervalNanos) {
                return false
            }
            busy = true
            lastCallNanos = now
            return true
        } finally {
            lock.unlock()
        }
    }

    actual fun release() {
        lock.lock()
        try {
            busy = false
        } finally {
            lock.unlock()
        }
    }
}

internal actual class PlatformMcpHttpServer actual constructor(
    private val protocol: CoboMcpProtocol,
    private val ioDispatcher: CoroutineDispatcher,
) {
    @Volatile
    private var listenFd: Int = -1

    @Volatile
    private var boundPort: Int? = null

    @Volatile
    private var scope: CoroutineScope? = null

    actual val port: Int?
        get() = boundPort

    actual fun start(port: Int, lan: Boolean) {
        check(protocol.token.length >= 32 && listenFd < 0) { "MCP 服务配置无效" }
        val fd = socket(AF_INET, SOCK_STREAM, 0)
        if (fd < 0) throw IllegalStateException("无法创建监听套接字")

        var started = false
        try {
            memScoped {
                val yes = alloc<IntVar>().apply { value = 1 }
                setsockopt(fd, SOL_SOCKET, SO_REUSEADDR, yes.ptr, sizeOf<IntVar>().convert())
                setsockopt(fd, SOL_SOCKET, SO_NOSIGPIPE, yes.ptr, sizeOf<IntVar>().convert())

                val addr = alloc<sockaddr_in>()
                addr.sin_len = sizeOf<sockaddr_in>().toUByte()
                addr.sin_family = AF_INET.toUByte()
                addr.sin_port = hostToNetShort(port)
                addr.sin_addr.s_addr = hostToNetInt(if (lan) INADDR_ANY else INADDR_LOOPBACK)

                if (bind(fd, addr.ptr.reinterpret<sockaddr>(), sizeOf<sockaddr_in>().convert()) != 0) {
                    throw IllegalStateException("无法监听端口 $port，请更换端口后重试")
                }
                if (listen(fd, 32) != 0) {
                    throw IllegalStateException("监听端口 $port 失败")
                }

                val boundAddr = alloc<sockaddr_in>()
                val len = alloc<socklen_tVar>().apply { value = sizeOf<sockaddr_in>().convert() }
                if (getsockname(fd, boundAddr.ptr.reinterpret<sockaddr>(), len.ptr) == 0) {
                    boundPort = netToHostShort(boundAddr.sin_port)
                } else {
                    boundPort = port
                }
            }

            val serverScope = CoroutineScope(SupervisorJob() + ioDispatcher)
            listenFd = fd
            scope = serverScope
            started = true

            serverScope.launch {
                while (listenFd == fd) {
                    var clientFd = -1
                    var remoteIp = ""
                    memScoped {
                        val clientAddr = alloc<sockaddr_in>()
                        val addrLen = alloc<socklen_tVar>().apply { value = sizeOf<sockaddr_in>().convert() }
                        clientFd = accept(fd, clientAddr.ptr.reinterpret<sockaddr>(), addrLen.ptr)
                        if (clientFd >= 0) {
                            remoteIp = formatIpv4(clientAddr.sin_addr.s_addr)
                        }
                    }
                    if (clientFd < 0) {
                        if (listenFd != fd) break
                        continue
                    }
                    val acceptedFd = clientFd
                    val acceptedIp = remoteIp
                    serverScope.launch { handleClient(acceptedFd, acceptedIp) }
                }
            }
        } finally {
            if (!started) {
                boundPort = null
                close(fd)
            }
        }
    }

    actual fun stop() {
        val fd = listenFd
        listenFd = -1
        boundPort = null
        val serverScope = scope
        scope = null
        if (fd >= 0) {
            shutdown(fd, SHUT_RDWR)
            close(fd)
        }
        serverScope?.cancel()
    }

    private suspend fun handleClient(clientFd: Int, remoteIp: String) {
        try {
            memScoped {
                val yes = alloc<IntVar>().apply { value = 1 }
                setsockopt(clientFd, SOL_SOCKET, SO_NOSIGPIPE, yes.ptr, sizeOf<IntVar>().convert())
                val tv = alloc<timeval>().apply {
                    tv_sec = 30
                    tv_usec = 0
                }
                setsockopt(clientFd, SOL_SOCKET, SO_RCVTIMEO, tv.ptr, sizeOf<timeval>().convert())
                setsockopt(clientFd, SOL_SOCKET, SO_SNDTIMEO, tv.ptr, sizeOf<timeval>().convert())
            }
            val isLoopback = remoteIp == "127.0.0.1"
            if (!isLoopback && !isPrivateIpv4(remoteIp)) {
                writeResponse(clientFd, McpHttpResponse(403))
                return
            }
            val rawReq = readRawHttpRequest(clientFd)
            if (rawReq == null) {
                writeResponse(clientFd, McpHttpResponse(400))
                return
            }
            val response = protocol.handleHttpRequest(
                rawReq.copy(remoteIp = remoteIp, isLoopback = isLoopback),
            )
            writeResponse(clientFd, response)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Connection closed or timed out.
        } finally {
            close(clientFd)
        }
    }

    private fun readRawHttpRequest(fd: Int): McpHttpRequest? {
        val maxTotal = CoboMcpProtocol.MAX_HEADER_BYTES + CoboMcpProtocol.MAX_BODY_BYTES + 16
        val collected = ArrayList<Byte>(4096)
        val chunk = ByteArray(4096)
        var headerEndIndex = -1
        var contentLength: Int? = null
        var oversized = false

        while (true) {
            val n = chunk.usePinned { pinned ->
                recv(fd, pinned.addressOf(0), chunk.size.convert(), 0).toInt()
            }
            if (n <= 0) break
            for (i in 0 until n) collected.add(chunk[i])
            if (headerEndIndex < 0) {
                headerEndIndex = findHeaderEnd(collected)
                if (headerEndIndex >= 0) {
                    val headerText = collected.subList(0, headerEndIndex).toByteArray().decodeToString()
                    val parsedLen = parseContentLength(headerText)
                    if (parsedLen == -2) return null
                    if (parsedLen > CoboMcpProtocol.MAX_BODY_BYTES) {
                        oversized = true
                        break
                    }
                    if (parsedLen >= 0) contentLength = parsedLen
                } else if (collected.size > CoboMcpProtocol.MAX_HEADER_BYTES) {
                    return null
                }
            }
            if (headerEndIndex >= 0 && contentLength != null) {
                val bodyLen = collected.size - (headerEndIndex + 4)
                if (bodyLen >= contentLength) break
            }
            if (collected.size > maxTotal) {
                oversized = true
                break
            }
        }
        if (headerEndIndex < 0) return null
        val headerBytes = ByteArray(headerEndIndex) { collected[it] }
        val headerLines = headerBytes.decodeToString().split("\r\n")
        if (headerLines.isEmpty()) return null
        val reqParts = headerLines.first().split(' ')
        if (reqParts.size != 3 || !reqParts[2].startsWith("HTTP/1.")) return null
        val headers = LinkedHashMap<String, MutableList<String>>()
        for (line in headerLines.drop(1)) {
            if (line.isEmpty()) continue
            val colon = line.indexOf(':')
            if (colon <= 0) return null
            val name = line.substring(0, colon).trim().lowercase()
            val value = line.substring(colon + 1).trim()
            headers.getOrPut(name) { mutableListOf() }.add(value)
        }
        if (oversized) {
            return McpHttpRequest(
                remoteIp = "",
                isLoopback = false,
                method = reqParts[0],
                target = reqParts[1],
                headers = headers,
                bodyText = "",
                oversized = true,
            )
        }
        val bodyStart = headerEndIndex + 4
        val expectedLen = contentLength ?: (collected.size - bodyStart).coerceAtLeast(0)
        if (expectedLen > CoboMcpProtocol.MAX_BODY_BYTES) {
            return McpHttpRequest("", false, reqParts[0], reqParts[1], headers, "", oversized = true)
        }
        val available = (collected.size - bodyStart).coerceAtLeast(0).coerceAtMost(expectedLen)
        val bodyBytes = ByteArray(available) { collected[bodyStart + it] }
        return McpHttpRequest(
            remoteIp = "",
            isLoopback = false,
            method = reqParts[0],
            target = reqParts[1],
            headers = headers,
            bodyText = bodyBytes.decodeToString(),
            oversized = false,
        )
    }

    private fun findHeaderEnd(bytes: List<Byte>): Int {
        for (i in 0..bytes.size - 4) {
            if (bytes[i] == '\r'.code.toByte() &&
                bytes[i + 1] == '\n'.code.toByte() &&
                bytes[i + 2] == '\r'.code.toByte() &&
                bytes[i + 3] == '\n'.code.toByte()
            ) {
                return i
            }
        }
        return -1
    }

    private fun parseContentLength(headerText: String): Int {
        var found: Int? = null
        for (line in headerText.split("\r\n").drop(1)) {
            val colon = line.indexOf(':')
            if (colon <= 0) continue
            if (line.substring(0, colon).trim().equals("content-length", ignoreCase = true)) {
                if (found != null) return -2
                val v = line.substring(colon + 1).trim().toLongOrNull() ?: return -2
                if (v < 0) return -2
                found = v.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
        }
        return found ?: -1
    }

    private fun writeResponse(fd: Int, response: McpHttpResponse) {
        val reason = when (response.status) {
            200 -> "OK"
            202 -> "Accepted"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            413 -> "Payload Too Large"
            415 -> "Unsupported Media Type"
            else -> "Error"
        }
        val header = buildString {
            append("HTTP/1.1 ").append(response.status).append(' ').append(reason).append("\r\n")
            append("Connection: close\r\n")
            append("Cache-Control: no-store\r\n")
            response.extraHeaders.forEach { (k, v) -> append(k).append(": ").append(v).append("\r\n") }
            if (response.contentType != null) append("Content-Type: ").append(response.contentType).append("\r\n")
            append("Content-Length: ").append(response.body.size).append("\r\n\r\n")
        }.encodeToByteArray()
        sendAll(fd, header)
        if (response.body.isNotEmpty()) sendAll(fd, response.body)
    }

    private fun sendAll(fd: Int, data: ByteArray) {
        var offset = 0
        data.usePinned { pinned ->
            while (offset < data.size) {
                val written = send(fd, pinned.addressOf(offset), (data.size - offset).convert(), 0).toInt()
                if (written <= 0) break
                offset += written
            }
        }
    }

    private fun hostToNetShort(port: Int): UShort =
        (((port and 0xFF) shl 8) or ((port ushr 8) and 0xFF)).toUShort()

    private fun netToHostShort(raw: UShort): Int {
        val v = raw.toInt()
        return ((v and 0xFF) shl 8) or ((v ushr 8) and 0xFF)
    }

    private fun hostToNetInt(v: UInt): UInt =
        ((v and 0xFFu) shl 24) or
            ((v and 0xFF00u) shl 8) or
            ((v and 0xFF0000u) shr 8) or
            ((v and 0xFF000000u) shr 24)
}

internal actual fun generateMcpSecureToken(): String {
    val bytes = ByteArray(32)
    bytes.usePinned { pinned ->
        arc4random_buf(pinned.addressOf(0), bytes.size.convert())
    }
    return base64Encode(bytes)
        .replace('+', '-')
        .replace('/', '_')
        .trimEnd('=')
}

internal actual fun discoverMcpLanAddresses(): List<String> = runCatching {
    val result = mutableListOf<String>()
    memScoped {
        val ifapVar = alloc<kotlinx.cinterop.CPointerVar<ifaddrs>>()
        if (getifaddrs(ifapVar.ptr) != 0) return@memScoped
        try {
            var cur = ifapVar.value
            while (cur != null) {
                val ifa = cur.pointed
                val sa = ifa.ifa_addr
                if (sa != null && sa.pointed.sa_family.toInt() == AF_INET) {
                    val sin = sa.reinterpret<sockaddr_in>()
                    val ip = formatIpv4(sin.pointed.sin_addr.s_addr)
                    if (ip != "127.0.0.1" && isPrivateIpv4(ip) && ip !in result) {
                        result.add(ip)
                    }
                }
                cur = ifa.ifa_next
            }
        } finally {
            freeifaddrs(ifapVar.value)
        }
    }
    result
}.getOrDefault(emptyList())

private fun formatIpv4(networkOrder: UInt): String {
    val b0 = networkOrder and 0xFFu
    val b1 = (networkOrder shr 8) and 0xFFu
    val b2 = (networkOrder shr 16) and 0xFFu
    val b3 = (networkOrder shr 24) and 0xFFu
    return "$b0.$b1.$b2.$b3"
}

internal actual fun syncMcpForegroundService(running: Boolean, port: Int, lan: Boolean) {
    // iOS 宿主无需 Android 前台保活服务；前台及短时后台直接运行 POSIX HTTP 监听。
}
