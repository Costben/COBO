package com.cobo.app.data

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.net.InetSocketAddress

/**
 * 把「探测线路 → 分块并发 → 合并 → 清理中间分块」整条下载路径跑一遍。
 * 使用本地支持 HTTP Range 的服务端，避免受 GitHub API 匿名限流或外网波动影响。
 */
class UpdateDownloadTest {

    @Test
    fun downloadsAndMergesSegments() = runBlocking {
        val payloadSize = 1_500_000
        val payload = ByteArray(payloadSize) { idx -> ((idx * 31 + 7) and 0xFF).toByte() }
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/release/Cobo-test.apk") { exchange ->
            try {
                val method = exchange.requestMethod.uppercase()
                val rangeHeader = exchange.requestHeaders.getFirst("Range")
                exchange.responseHeaders.add("Accept-Ranges", "bytes")
                exchange.responseHeaders.add("Content-Type", "application/vnd.android.package-archive")
                if (method == "HEAD") {
                    exchange.responseHeaders.add("Content-Length", payloadSize.toString())
                    exchange.sendResponseHeaders(200, -1L)
                    return@createContext
                }
                if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                    val spec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
                    val start = spec.substringBefore('-').toLongOrNull()?.toInt()?.coerceIn(0, payload.lastIndex) ?: 0
                    val end = spec.substringAfter('-', "").toLongOrNull()?.toInt()?.coerceIn(start, payload.lastIndex)
                        ?: payload.lastIndex
                    val len = end - start + 1
                    exchange.responseHeaders.add("Content-Range", "bytes $start-$end/$payloadSize")
                    exchange.sendResponseHeaders(206, len.toLong())
                    exchange.responseBody.use { out ->
                        out.write(payload, start, len)
                    }
                } else {
                    exchange.sendResponseHeaders(200, payloadSize.toLong())
                    exchange.responseBody.use { out ->
                        out.write(payload)
                    }
                }
            } finally {
                exchange.close()
            }
        }
        server.start()
        val url = "http://127.0.0.1:${server.address.port}/release/Cobo-test.apk"
        val dir = File(System.getProperty("java.io.tmpdir"), "cobo-download-${System.nanoTime()}")
        try {
            val progress = ArrayList<Float>()
            val file = PlatformUpdater.downloadApkToDir(dir, url, "9.9.9-test", force = true) { p, _, _ ->
                progress.add(p)
            }
            assertTrue("安装包没落盘", file.exists())
            assertEquals("安装包大小不匹配", payloadSize.toLong(), file.length())
            assertArrayEquals("分块合并后的文件内容不一致", payload, file.readBytes())
            assertEquals("进度没走到 1", 1f, progress.last())
            // 分块中间文件要清干净，否则下次会当成断点续传接着用。
            assertTrue(
                "分块没清掉：${dir.list()?.toList()}",
                dir.listFiles().orEmpty().none { it.name.contains(".part") },
            )
        } finally {
            server.stop(0)
            dir.deleteRecursively()
        }
    }
}
