package com.cobo.app.mcp

import kotlinx.coroutines.CoroutineDispatcher

internal expect class PlatformMcpHttpServer(
    protocol: CoboMcpProtocol,
    ioDispatcher: CoroutineDispatcher,
) {
    val port: Int?
    fun start(port: Int, lan: Boolean = false)
    fun stop()
}

internal expect fun generateMcpSecureToken(): String

internal expect fun discoverMcpLanAddresses(): List<String>

internal expect fun syncMcpForegroundService(running: Boolean, port: Int, lan: Boolean)
