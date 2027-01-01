package com.cobo.app.data

import com.cobo.app.json.JSONObject
import com.cobo.app.platform.DataLock
import com.cobo.app.platform.PlatformFile
import com.cobo.app.platform.withLock
import com.cobo.app.platform.PlatformContext
import com.cobo.app.platform.appFilesDir
import com.cobo.app.platform.sha256Hex

class CacheStore(@Suppress("UNUSED_PARAMETER") context: PlatformContext = PlatformContext()) {
    private val dir = appFilesDir().child("http-cache").apply { mkdirs() }
    private val maxBytes = 16L * 1024 * 1024

    fun key(url: String, cookie: String?): String =
        sha256Hex(((cookie ?: "") + "\n" + url).encodeToByteArray())

    fun read(url: String, cookie: String?): JSONObject? {
        val file = dir.child(key(url, cookie) + ".json")
        if (!file.exists()) return null
        val text = file.readTextOrNull() ?: return null
        return runCatching { JSONObject(text) }.getOrNull()
    }

    // 多个实例可能指向同一目录。切换目录或操作失败时丢弃统计，下次写入重建。
    private companion object {
        val lock = DataLock()
        var budget: Budget? = null
    }

    private class Budget(val path: String) {
        val sizes = mutableMapOf<String, Long>()
        var total = 0L

        fun record(file: PlatformFile) {
            val size = file.length()
            total += size - (sizes.put(file.name, size) ?: 0L)
        }
    }

    fun write(url: String, cookie: String?, json: JSONObject) {
        runCatching {
            val file = dir.child(key(url, cookie) + ".json")
            val text = json.toString()
            lock.withLock {
                val current = budget?.takeIf { it.path == dir.path }
                budget = null
                if (!file.writeTextAtomic(text)) return
                current?.record(file)
                budget = if (current == null || current.total > maxBytes) scanAndTrim() else current
            }
        }
    }

    fun invalidate(url: String, cookie: String?) {
        lock.withLock {
            budget = null
            runCatching { dir.child(key(url, cookie) + ".json").delete() }
        }
    }

    fun clear() {
        lock.withLock {
            budget = null
            runCatching { dir.listFiles().forEach { it.delete() } }
        }
    }

    private fun scanAndTrim(): Budget? {
        val files = dir.listFiles()
        if (files.isEmpty()) return null
        val current = Budget(dir.path)
        files.forEach(current::record)
        if (current.total <= maxBytes) return current

        var failed = false
        for (file in files.sortedBy { it.lastModified() }) {
            if (current.total <= maxBytes) break
            if (file.delete()) {
                current.total -= current.sizes.getValue(file.name)
                current.sizes.remove(file.name)
            } else {
                failed = true
            }
        }
        return if (failed) null else current
    }
}
