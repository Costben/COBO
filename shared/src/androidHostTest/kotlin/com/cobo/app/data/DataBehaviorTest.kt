package com.cobo.app.data

import com.cobo.app.App
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.PlatformContext
import com.cobo.app.platform.PlatformFile
import com.cobo.app.platform.parseWeiboDateMillis
import com.cobo.app.platform.sha256Hex
import com.cobo.app.platform.stripHtmlToPlainText
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataBehaviorTest {
    @get:Rule val temp = TemporaryFolder()

    private fun post(id: String) = Status(id, "mid-$id", "body", "", "", null)

    @Test fun writesRefreshPositionButReadsDoNot() {
        StatusMemory.remember(post(" "))
        assertNull(StatusMemory.find("mid- "))
        assertNull(StatusMemory.find(""))
        repeat(80) { StatusMemory.remember(post("pin-$it")) }
        StatusMemory.remember(post("pin-0"))
        assertEquals("pin-1", StatusMemory.find("mid-pin-1")?.id)
        StatusMemory.remember(post("pin-80"))
        assertNull(StatusMemory.find("pin-1"))
        assertNull(StatusMemory.find("mid-pin-1"))
        assertEquals("pin-0", StatusMemory.find("mid-pin-0")?.id)
    }

    @Test fun directIdWinsAndReassignedMidSurvivesEviction() {
        StatusMemory.remember(post("pin-old").copy(mid = "pin-alias"))
        StatusMemory.remember(post("pin-new").copy(mid = "pin-alias"))
        repeat(79) { StatusMemory.remember(post("filler-$it")) }
        assertEquals("pin-new", StatusMemory.find("pin-alias")?.id)
        StatusMemory.remember(post("pin-alias"))
        StatusMemory.remember(post("pin-other").copy(mid = "pin-alias"))
        assertEquals("pin-alias", StatusMemory.find("pin-alias")?.id)
    }

    @Test fun sameRevisionRetainsNestedMediaAndEditReplacesIt() {
        val pics = listOf(Pic("small", "large"))
        val plain = post("pin-edit").copy(retweeted = post("nested"))
        StatusMemory.remember(plain.copy(pics = pics, retweeted = post("nested").copy(pics = pics)))
        StatusMemory.remember(plain)
        val merged = StatusMemory.find(plain.mid)
        assertEquals(pics, merged?.pics)
        assertEquals(pics, merged?.retweeted?.pics)
        val edited = plain.copy(editCount = 1)
        StatusMemory.remember(edited)
        assertEquals(edited, StatusMemory.find(plain.id))
    }

    @Test fun htmlBreaksPrecedeTagRemovalAndEntityDecoding() {
        assertEquals("", stripHtmlToPlainText(""))
        assertEquals(" A\n\nB\n\n", stripHtmlToPlainText(" <p>A<BR /><br\t>B</P  >\n"))
        assertEquals("<br>&中", stripHtmlToPlainText("&lt;br&gt;&amp;&#x4e2d;"))
        assertEquals("xy<>z<open", stripHtmlToPlainText("x<br class='x'>y<>z<open"))
    }

    @Test fun explicitOffsetsDoNotLeakIntoLocalDates() {
        val original = TimeZone.getDefault()
        try {
            for (hours in listOf(0, 8, -5)) {
                TimeZone.setDefault(TimeZone.getTimeZone("GMT" + (if (hours >= 0) "+" else "") + hours))
                assertEquals(0L, parseWeiboDateMillis(" Thu Jan 01 08:00:00 +0800 1970 "))
                assertEquals(-hours * 3600000L, parseWeiboDateMillis("1970-01-01 00:00"))
                assertNull(parseWeiboDateMillis("bad"))
                assertNull(parseWeiboDateMillis("  "))
                assertEquals(0L, parseWeiboDateMillis("1969-12-31T19:00:00-0500"))
                assertEquals(1000L - hours * 3600000L, parseWeiboDateMillis("1970-01-01 00:00:01"))
            }
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            assertEquals(parseWeiboDateMillis("2024-03-10 03:30"), parseWeiboDateMillis("2024-03-10 02:30"))
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test fun favoritesPrependDeduplicateAndPreserveUnknownFields() {
        val store = Store(baseDir = PlatformFile(temp.root.path))
        val file = temp.newFile("favorites.json")
        file.writeText((1..500).joinToString(prefix = "[", postfix = "]") {
            statusToSnapshot(post("$it")).put("extra", "keep-$it").toString()
        })
        val before = file.readText()
        store.addFavorite(post(" "))
        assertEquals(before, file.readText())
        store.addFavorite(post("new"))
        store.addFavorite(post("2").copy(textHtml = "edited"))
        val saved = store.favorites()
        assertEquals(listOf("2", "new", "1") + (3..499).map { "$it" }, saved.map { it.id })
        assertEquals("edited", saved.first().textHtml)
        assertTrue(saved.first().favorited)
        assertTrue(file.readText().contains("keep-1\""))
        assertFalse(store.toggleFavorite(post("2")))
        assertFalse(store.isFavorite("2"))
    }

    @Test fun guestSyncFailsBeforeChangingLocalFavorites() {
        val store = Store(baseDir = PlatformFile(temp.root.path))
        store.addFavorite(post("local"))
        val repo = Repo(PlatformContext(), store)
        val error = assertThrows(ApiException::class.java) { runBlocking { repo.syncLocalFavorites() } }
        assertEquals("-100", error.errno)
        assertTrue(store.isFavorite("local"))
    }

    @Test fun seenThresholdsAndVersionSignals() {
        var now = 1000L
        val root = PlatformFile(temp.root.path)
        val seen = RecommendSeenStore(root) { now }
        assertNull(seen.countLoadedOrNull("", 60000))
        assertEquals(1, seen.markSeen(" ", listOf("a", "a", " "), 60000))
        now += 59999
        assertEquals(0, seen.markSeen("local", listOf("a"), 60000))
        assertEquals(1, seen.version)
        now++
        assertTrue(seen.isSeen("", "a", 60000))
        assertEquals(1, seen.markSeen("", listOf("a"), 60000))
        seen.invalidateCache()
        assertEquals(3, seen.version)
        assertEquals(0, seen.clearVersion)
        assertNull(seen.countLoadedOrNull("", 60000))
        now += 60000
        assertTrue(seen.isSeen("", "a", 60000))
        now++
        assertFalse(seen.isSeen("", "a", 60000))
        seen.clear("")
        assertEquals(4, seen.version)
        assertEquals(1, seen.clearVersion)
        assertEquals(0, RecommendSeenStore(root) { now }.count("", 200000))
    }

    @Test fun blockedDirectoryLeavesSeenInMemoryAndFavoritesUnwritten() {
        val root = PlatformFile(temp.newFile().path)
        val seen = RecommendSeenStore(root) { 123L }
        assertEquals(1, seen.markSeen("u", listOf("a"), 100))
        assertTrue(seen.isSeen("u", "a", 100))
        seen.invalidateCache()
        assertFalse(seen.isSeen("u", "a", 100))
        val store = Store(baseDir = root)
        store.addFavorite(post("a"))
        assertFalse(store.isFavorite("a"))
    }

    // Host appFilesDir resolves java.io.tmpdir at construction time.
    private fun cache(): CacheStore {
        val previous = System.setProperty("java.io.tmpdir", temp.root.path)
        return try {
            CacheStore()
        } finally {
            System.setProperty("java.io.tmpdir", previous)
        }
    }

    @Test fun cacheIsolatesCookiesAndTrimsOldestAfterOverwrite() {
        val cache = cache()
        val dir = temp.root.resolve("cobo-files/http-cache")
        fun file(cookie: String?) = dir.resolve(cache.key("url", cookie) + ".json")
        val json = JSONObject().put("n", 1)
        assertEquals(sha256Hex("a\nurl".encodeToByteArray()), cache.key("url", "a"))
        assertNull(cache.read("url", null))
        cache.write("url", "", json)
        assertEquals(1, cache.read("url", null)?.optInt("n"))
        file("a").writeText("{")
        assertNull(cache.read("url", "a"))
        cache.write("url", "a", json)
        cache.invalidate("url", null)
        assertNull(cache.read("url", ""))
        assertEquals(1, cache.read("url", "a")?.optInt("n"))
        java.io.RandomAccessFile(file("a"), "rw").use { it.setLength(16L * 1024 * 1024) }
        assertTrue(file("a").setLastModified(1000L))
        cache.write("url", "b", json)
        assertFalse(file("a").exists())
        cache.write("url", "b", JSONObject().put("n", 22))
        assertEquals(22, cache().read("url", "b")?.optInt("n"))
        cache.clear()
        assertNull(cache.read("url", "b"))
        cache.write("url", "b", json)
        assertEquals(1, cache.read("url", "b")?.optInt("n"))
    }

    @Test fun getCachesOnlySuccessAndPreservesLastGoodResponseOnErrors() {
        val field = App::class.java.getDeclaredField("cache").apply { isAccessible = true }
        val previous = field.get(App)
        val hits = AtomicInteger()
        val responses = listOf("""{"n":1}""", """{"n":2}""", """{"ok":0}""", """{"errno":0}""", "", "bad", "down")
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            val index = hits.getAndIncrement()
            val bytes = responses.getOrElse(index) { "unexpected" }.encodeToByteArray()
            exchange.sendResponseHeaders(if (index >= 6) 503 else 200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        try {
            field.set(App, cache())
            server.start()
            val url = "http://127.0.0.1:${server.address.port}/"
            fun fetch(force: Boolean = true) = runBlocking { Api.get(url, null, force) }
            repeat(2) { assertEquals(1, fetch(false).optInt("n")) }
            assertEquals(1, hits.get())
            assertEquals(2, fetch().optInt("n"))
            assertEquals(0, fetch().optInt("ok"))
            assertTrue(fetch().has("errno"))
            assertEquals("空响应", assertThrows(ApiException::class.java) { fetch() }.message)
            assertEquals("响应不是 JSON", assertThrows(ApiException::class.java) { fetch() }.message)
            assertEquals(503, assertThrows(ApiHttpException::class.java) { fetch() }.code)
            assertEquals(2, fetch(false).optInt("n"))
            assertEquals(7, hits.get())
        } finally {
            server.stop(0)
            field.set(App, previous)
        }
    }
}
