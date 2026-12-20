package com.cobo.app.mcp

import com.cobo.app.platform.AndroidPlatformHolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.security.SecureRandom
import java.util.Base64
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

internal actual class McpCallGate actual constructor(
    private val intervalMillis: Long,
    private val clockNanos: () -> Long,
) {
    private val busy = AtomicBoolean(false)
    private val lastCallNanos = AtomicLong(Long.MIN_VALUE)

    actual fun tryAcquire(): Boolean {
        if (!busy.compareAndSet(false, true)) return false
        val now = clockNanos()
        val prev = lastCallNanos.get()
        val intervalNanos = intervalMillis * 1_000_000L
        if (prev != Long.MIN_VALUE && now - prev < intervalNanos) {
            busy.set(false)
            return false
        }
        lastCallNanos.set(now)
        return true
    }

    actual fun release() {
        busy.set(false)
    }
}

internal actual class PlatformMcpHttpServer actual constructor(
    private val protocol: CoboMcpProtocol,
    private val ioDispatcher: CoroutineDispatcher,
) {
    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var scope: CoroutineScope? = null

    actual val port: Int?
        get() = serverSocket?.localPort?.takeIf { it > 0 }

    actual fun start(port: Int, lan: Boolean) {
        check(protocol.token.length >= 32 && serverSocket == null) { "MCP 服务配置无效" }
        val bindAddress = if (lan) {
            InetAddress.getByName("0.0.0.0")
        } else {
            Inet4Address.getByAddress(byteArrayOf(127, 0, 0, 1))
        }
        val socket = try {
            ServerSocket(port, 50, bindAddress)
        } catch (e: IOException) {
            throw IOException("无法监听端口 $port，请更换端口后重试", e)
        }
        val serverScope = CoroutineScope(SupervisorJob() + ioDispatcher)
        serverSocket = socket
        scope = serverScope
        serverScope.launch {
            while (!socket.isClosed) {
                val client = try {
                    socket.accept()
                } catch (_: SocketException) {
                    break
                } catch (_: IOException) {
                    continue
                }
                serverScope.launch { handleConnection(client) }
            }
        }
    }

    actual fun stop() {
        val socket = serverSocket
        serverSocket = null
        val serverScope = scope
        scope = null
        runCatching { socket?.close() }
        serverScope?.cancel()
    }

    private suspend fun handleConnection(socket: Socket) {
        try {
            socket.soTimeout = SOCKET_TIMEOUT_MILLIS
            socket.use { client ->
                val input = BufferedInputStream(client.getInputStream())
                val output = client.getOutputStream()
                val remote = client.inetAddress
                val remoteIp = remote?.hostAddress.orEmpty()
                val isLoopback = remote?.isLoopbackAddress == true
                if (remote == null || (!isLoopback && !isPrivateIpv4(remoteIp))) {
                    writeResponse(output, McpHttpResponse(403))
                    return
                }
                val parsed = readHttpRequest(input)
                if (parsed == null) {
                    writeResponse(output, McpHttpResponse(400))
                    return
                }
                if (parsed.oversized) {
                    writeResponse(output, McpHttpResponse(413))
                    return
                }
                if (parsed.expectContinue) {
                    output.write("HTTP/1.1 100 Continue\r\n\r\n".toByteArray(Charsets.US_ASCII))
                    output.flush()
                }
                val bodyBytes = readRequestBody(input, parsed)
                if (bodyBytes == null) {
                    writeResponse(output, McpHttpResponse(413))
                    return
                }
                val response = protocol.handleHttpRequest(
                    McpHttpRequest(
                        remoteIp = remoteIp,
                        isLoopback = isLoopback,
                        method = parsed.method,
                        target = parsed.target,
                        headers = parsed.headers,
                        bodyText = bodyBytes.toString(Charsets.UTF_8),
                        oversized = false,
                    ),
                )
                writeResponse(output, response)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Connection closed or timed out.
        }
    }

    private data class ParsedHttp(
        val method: String,
        val target: String,
        val headers: Map<String, List<String>>,
        val contentLength: Int?,
        val chunked: Boolean,
        val expectContinue: Boolean,
        val oversized: Boolean,
    )

    private fun readHttpRequest(input: BufferedInputStream): ParsedHttp? {
        val requestLine = readLineCrlf(input, CoboMcpProtocol.MAX_HEADER_BYTES) ?: return null
        if (requestLine.isEmpty()) return null
        val parts = requestLine.split(' ')
        if (parts.size != 3 || !parts[2].startsWith("HTTP/1.")) return null
        val headers = LinkedHashMap<String, MutableList<String>>()
        var totalBytes = requestLine.length + 2
        while (true) {
            val line = readLineCrlf(input, CoboMcpProtocol.MAX_HEADER_BYTES - totalBytes) ?: return null
            totalBytes += line.length + 2
            if (line.isEmpty()) break
            val colon = line.indexOf(':')
            if (colon <= 0) return null
            val name = line.substring(0, colon).trim().lowercase(Locale.ROOT)
            val value = line.substring(colon + 1).trim()
            headers.getOrPut(name) { mutableListOf() }.add(value)
        }
        val lengthHeader = headers["content-length"]
        val parsedLength = when {
            lengthHeader == null -> null
            lengthHeader.size != 1 -> return null
            else -> {
                val longVal = lengthHeader.single().toLongOrNull() ?: return null
                if (longVal < 0) return null
                if (longVal > CoboMcpProtocol.MAX_BODY_BYTES) {
                    return ParsedHttp(
                        method = parts[0],
                        target = parts[1],
                        headers = headers,
                        contentLength = null,
                        chunked = false,
                        expectContinue = false,
                        oversized = true,
                    )
                }
                longVal.toInt()
            }
        }
        val chunked = headers["transfer-encoding"].orEmpty()
            .any { it.lowercase(Locale.ROOT).contains("chunked") }
        val expectContinue = headers["expect"].orEmpty()
            .any { it.equals("100-continue", ignoreCase = true) }
        return ParsedHttp(
            method = parts[0],
            target = parts[1],
            headers = headers,
            contentLength = parsedLength,
            chunked = chunked,
            expectContinue = expectContinue,
            oversized = false,
        )
    }

    private fun readRequestBody(input: BufferedInputStream, request: ParsedHttp): ByteArray? {
        if (request.chunked) return readChunkedBody(input)
        val length = request.contentLength ?: return ByteArray(0)
        if (length == 0) return ByteArray(0)
        if (length > CoboMcpProtocol.MAX_BODY_BYTES) return null
        val buffer = ByteArray(length)
        var offset = 0
        while (offset < length) {
            val read = input.read(buffer, offset, length - offset)
            if (read < 0) throw EOFException("Unexpected EOF")
            offset += read
        }
        return buffer
    }

    private fun readChunkedBody(input: InputStream): ByteArray? {
        val out = ByteArrayOutputStream()
        while (true) {
            val sizeLine = readLineCrlf(input, 128) ?: throw EOFException("Invalid chunk header")
            val chunkSize = sizeLine.substringBefore(';').trim().toIntOrNull(16)
                ?: throw IOException("Invalid chunk size")
            if (chunkSize == 0) {
                while (true) {
                    val trailer = readLineCrlf(input, CoboMcpProtocol.MAX_HEADER_BYTES) ?: break
                    if (trailer.isEmpty()) break
                }
                return out.toByteArray()
            }
            if (out.size() + chunkSize > CoboMcpProtocol.MAX_BODY_BYTES) return null
            val buf = ByteArray(chunkSize)
            var offset = 0
            while (offset < chunkSize) {
                val read = input.read(buf, offset, chunkSize - offset)
                if (read < 0) throw EOFException("Unexpected EOF in chunk")
                offset += read
            }
            out.write(buf)
            val crlf = readLineCrlf(input, 4) ?: throw EOFException("Missing chunk terminator")
            if (crlf.isNotEmpty()) throw IOException("Invalid chunk terminator")
        }
    }

    private fun readLineCrlf(input: InputStream, maxLength: Int): String? {
        val buf = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0) return if (buf.size() == 0) null else buf.toString(Charsets.ISO_8859_1.name())
            if (b == '\n'.code) {
                val raw = buf.toByteArray()
                val end = if (raw.isNotEmpty() && raw.last() == '\r'.code.toByte()) raw.size - 1 else raw.size
                return String(raw, 0, end, Charsets.ISO_8859_1)
            }
            buf.write(b)
            if (buf.size() > maxLength) return null
        }
    }

    private fun writeResponse(output: OutputStream, response: McpHttpResponse) {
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
        }
        output.write(header.toByteArray(Charsets.US_ASCII))
        if (response.body.isNotEmpty()) output.write(response.body)
        output.flush()
    }

    private companion object {
        const val SOCKET_TIMEOUT_MILLIS = 30_000
    }
}

internal actual fun generateMcpSecureToken(): String {
    val bytes = ByteArray(32)
    SecureRandom().nextBytes(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
}

internal actual fun discoverMcpLanAddresses(): List<String> = runCatching {
    buildList {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@buildList
        while (interfaces.hasMoreElements()) {
            val nic = interfaces.nextElement()
            val addrs = nic.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress) {
                    val ip = addr.hostAddress.orEmpty()
                    if (isPrivateIpv4(ip) && ip !in this) add(ip)
                }
            }
        }
    }
}.getOrDefault(emptyList())

internal actual fun syncMcpForegroundService(running: Boolean, port: Int, lan: Boolean) {
    AndroidPlatformHolder.onSyncMcpForegroundService?.invoke(running, port, lan)
}
