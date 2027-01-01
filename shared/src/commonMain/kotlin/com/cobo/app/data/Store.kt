package com.cobo.app.data

import com.cobo.app.platform.renameOver
import com.cobo.app.platform.DataLock
import com.cobo.app.platform.withLock
import com.cobo.app.platform.PlatformContext
import com.cobo.app.platform.PlatformFile
import com.cobo.app.platform.appFilesDir
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.formatEpochMillis
import com.cobo.app.platform.randomUuid
import kotlin.concurrent.Volatile
import kotlin.random.Random
import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject


private const val SECRET_MISSING = "\u0000MISSING"

class Store(
    @Suppress("UNUSED_PARAMETER") private val context: PlatformContext = PlatformContext(),
    private val baseDir: PlatformFile = appFilesDir(),
) {

    private fun file(name: String): PlatformFile = baseDir.child(name)

    fun historyImagesDir(): PlatformFile = baseDir.child(HistoryImagesDirName)

    @Volatile
    private var cachedSessionText: String? = null

    @Volatile
    private var cachedValidatorText: String? = null

    @Volatile
    private var cachedVisitorText: String? = null

    private fun cachedSecretSlot(name: String): String? = when (name) {
        "session.json" -> cachedSessionText
        "validator.json" -> cachedValidatorText
        "visitor.json" -> cachedVisitorText
        else -> null
    }

    private fun updateSecretSlot(name: String, value: String?) {
        val stored = value ?: SECRET_MISSING
        when (name) {
            "session.json" -> cachedSessionText = stored
            "validator.json" -> cachedValidatorText = stored
            "visitor.json" -> cachedVisitorText = stored
        }
    }

    /** 读文件。`secret` 的文件走 [SecretStore]，没有 `v1:` 前缀的旧明文照读。 */
    private fun readText(name: String, secret: Boolean = false): String? {
        if (secret) {
            val cached = cachedSecretSlot(name)
            if (cached != null) return if (cached == SECRET_MISSING) null else cached
        }
        val f = file(name)
        if (!f.exists()) {
            if (secret) updateSecretSlot(name, null)
            return null
        }
        val raw = f.readTextOrNull() ?: return null
        val opened = if (secret) SecretStore.open(raw) else raw
        if (secret) updateSecretSlot(name, opened)
        return opened
    }

    private fun readObject(name: String, secret: Boolean = false): JSONObject? =
        readText(name, secret)?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun readArray(name: String, secret: Boolean = false): JSONArray {
        val text = readText(name, secret) ?: return JSONArray()
        return runCatching { JSONArray(text) }.getOrDefault(JSONArray())
    }

    private fun write(name: String, value: Any, secret: Boolean = false) {
        runCatching {
            val text = value.toString()
            val payload = if (secret) SecretStore.seal(text) else text
            val f = file(name)
            f.writeTextAtomic(payload)
            if (secret) updateSecretSlot(name, text)
        }
    }

    fun session(): Session? {
        val text = readText("session.json", secret = true) ?: return null
        return runCatching {
            val o = JSONObject(text)
            val cookies = o.optJSONObject("cookies").toStringMap()
            val cookie = o.str("cookie").ifBlank { CookieVault.authHeader(cookies, "m.weibo.cn") }
            val gsid = o.optString("gsid")
            val loginType = o.optInt("loginType", if (gsid.isNotBlank()) 4 else 1)
            // 网页会话只有 SUB 在才算登录；客户端会话只要 gsid 还在，就可以靠续签换回新 SUB。
            if (!cookie.contains("SUB=") && !(loginType == 4 && gsid.isNotBlank())) null
            else Session(
                cookie = cookie,
                uid = o.str("uid"),
                savedAt = o.optLong("savedAt"),
                gsid = gsid,
                gsidAt = o.optLong("gsidAt"),
                accessToken = o.optString("accessToken"),
                expires = o.optLong("expires"),
                source = o.optString("source", "web"),
                loginType = loginType,
                cookies = cookies,
                clientFrom = o.optString("clientFrom"),
            )
        }.getOrNull()
    }

    fun saveSession(
        cookie: String,
        uid: String = "",
        cookies: Map<String, String> = CookieVault.seed(cookie),
    ) {
        val o = JSONObject()
            .put("source", "web")
            .put("cookie", cookie)
            .put("uid", uid)
            .put("savedAt", currentTimeMillis())
            .put("loginType", 1)
            .put("cookies", cookies.toJson())
        write("session.json", o, secret = true)
    }

    /** 客户端登录的完整会话：cookie 之外还有能换新 cookie 的 gsid 与对应协议渠道号。 */
    fun saveClientSession(
        uid: String,
        gsid: String,
        cookie: String,
        accessToken: String,
        expires: Long,
        cookies: Map<String, String> = CookieVault.seed(cookie),
        gsidAt: Long = currentTimeMillis(),
        clientFrom: String = "",
    ) {
        val now = currentTimeMillis()
        val o = JSONObject()
            .put("source", "client")
            .put("cookie", cookie)
            .put("uid", uid)
            .put("gsid", gsid)
            .put("gsidAt", gsidAt)
            .put("accessToken", accessToken)
            .put("expires", expires)
            .put("savedAt", now)
            .put("loginType", 4)
            .put("cookies", cookies.toJson())
        if (clientFrom.isNotBlank()) o.put("clientFrom", clientFrom)
        write("session.json", o, secret = true)
    }

    /** 续期只换 gsid 与 cookie，账号、昵称这些字段原样留着。 */
    fun updateClientSession(
        gsid: String,
        cookie: String,
        accessToken: String,
        expires: Long,
        cookies: Map<String, String> = CookieVault.seed(cookie),
        clientFrom: String = "",
    ) {
        val o = readObject("session.json", secret = true) ?: JSONObject()
        o.put("source", "client")
        o.put("cookie", cookie)
        o.put("cookies", cookies.toJson())
        o.put("loginType", 4)
        if (gsid.isNotBlank()) o.put("gsid", gsid)
        o.put("gsidAt", currentTimeMillis())
        if (accessToken.isNotBlank()) o.put("accessToken", accessToken)
        if (expires > 0) o.put("expires", expires)
        if (clientFrom.isNotBlank()) o.put("clientFrom", clientFrom)
        write("session.json", o, secret = true)
    }

    /**
     * 只更新 cookie 表。网页端每次响应都可能滚动 `SUB` / `ALF`，
     * 收下来就直接落盘，不必等下一次登录。
     */
    fun updateCookies(cookies: Map<String, String>) {
        val o = readObject("session.json", secret = true) ?: return
        if (o.length() == 0) return
        val merged = LinkedHashMap(o.optJSONObject("cookies").toStringMap())
        merged.putAll(cookies)
        o.put("cookies", merged.toJson())
        o.put("cookie", CookieVault.header(merged, "m.weibo.cn"))
        o.put("savedAt", currentTimeMillis())
        write("session.json", o, secret = true)
    }

    /**
     * 容器接口的 `i` 参数，15 位设备号。第一次生成后一直复用：
     * 每次登录都换一个值会被当成新设备，反而更容易触发验证。
     */
    fun deviceId(): String {
        val f = file("device.json")
        val obj = if (f.exists()) {
            runCatching { JSONObject(f.readTextOrNull() ?: "") }.getOrDefault(JSONObject())
        } else {
            JSONObject()
        }
        val saved = obj.optString("i")
        if (saved.isNotBlank()) return saved
        val id = "86" + (1_000_000_000_000L + (Random.nextDouble() * 8_999_999_999_999L).toLong())
        write("device.json", obj.put("i", id))
        return id
    }

    @Volatile
    private var cachedClientAid: String? = null

    @Volatile
    private var cachedV16ClientAid: String? = null

    /** 持久化客户端通路的 `aid`（16.12.2 与旧版 11.6.3 独立存放，互不覆盖），避免每次请求重领 `guest/login`。 */
    fun clientAid(from: String = WeiboClientProtocol.FROM_V16): String {
        val useV16 = WeiboClientProtocol.forFrom(from).signVersion >= 3
        if (useV16) {
            cachedV16ClientAid?.let { return it }
        } else {
            cachedClientAid?.let { return it }
        }
        val f = file("device.json")
        if (!f.exists()) return ""
        val aid = runCatching {
            val obj = JSONObject(f.readTextOrNull() ?: "")
            if (useV16) {
                obj.optString("aidV16")
            } else {
                if (obj.optInt("aidV", 1) < 2) "" else obj.optString("aid")
            }
        }.getOrDefault("")
        if (aid.isNotBlank()) {
            if (useV16) cachedV16ClientAid = aid else cachedClientAid = aid
        }
        return aid
    }

    fun saveClientAid(aid: String, from: String = WeiboClientProtocol.FROM_V16) {
        if (aid.isBlank()) return
        val useV16 = WeiboClientProtocol.forFrom(from).signVersion >= 3
        if (useV16) cachedV16ClientAid = aid else cachedClientAid = aid
        val f = file("device.json")
        val obj = if (f.exists()) {
            runCatching { JSONObject(f.readTextOrNull() ?: "") }.getOrDefault(JSONObject())
        } else {
            JSONObject()
        }
        if (useV16) {
            obj.put("aidV16", aid)
        } else {
            obj.put("aid", aid).put("aidV", 2)
        }
        write("device.json", obj)
    }

    fun clientDid(): String {
        val f = file("device.json")
        val obj = if (f.exists()) {
            runCatching { JSONObject(f.readTextOrNull() ?: "") }.getOrDefault(JSONObject())
        } else {
            JSONObject()
        }
        val saved = obj.optString("did")
        if (saved.isNotBlank()) return saved
        val did = randomUuid().replace("-", "")
        write("device.json", obj.put("did", did))
        return did
    }

    fun clientValidator(): String =
        readObject("validator.json", secret = true)?.str("validator").orEmpty()

    fun saveClientValidator(validator: String) {
        if (validator.isBlank()) return
        write("validator.json", JSONObject().put("validator", validator), secret = true)
    }

    fun clearSession() {
        file("session.json").delete()
        file("validator.json").delete()
        updateSecretSlot("session.json", null)
        updateSecretSlot("validator.json", null)
    }

    /** 纯本地模式用的访客 cookie（SUB / SUBP），不对应任何账号，单独存一份免得每次启动重领。 */
    fun visitorCookie(): String? =
        readObject("visitor.json", secret = true)?.str("cookie")?.ifBlank { null }

    fun saveVisitorCookie(cookie: String) {
        write(
            "visitor.json",
            JSONObject().put("cookie", cookie).put("savedAt", currentTimeMillis()),
            secret = true,
        )
    }

    @Volatile
    private var accountsCache: List<Account>? = null

    fun peekAccounts(): List<Account>? = accountsCache

    fun accounts(): List<Account> {
        accountsCache?.let { return it }
        val arr = readArray("accounts.json", secret = true)
        val out = ArrayList<Account>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val cookie = o.str("cookie")
            if (cookie.isBlank()) continue
            out.add(
                Account(
                    uid = o.str("uid"),
                    name = o.str("name"),
                    avatar = o.str("avatar"),
                    cookie = cookie,
                    gsid = o.optString("gsid"),
                    gsidAt = o.optLong("gsidAt"),
                    clientFrom = o.optString("clientFrom"),
                )
            )
        }
        val immutable = out.toList()
        accountsCache = immutable
        return immutable
    }

    fun saveAccount(account: Account) {
        val arr = readArray("accounts.json", secret = true)
        val out = JSONArray()
        val o = JSONObject()
            .put("uid", account.uid)
            .put("name", account.name)
            .put("avatar", account.avatar)
            .put("cookie", account.cookie)
            .put("gsid", account.gsid)
            .put("gsidAt", account.gsidAt)
        if (account.clientFrom.isNotBlank()) o.put("clientFrom", account.clientFrom)
        out.put(o)
        for (i in 0 until arr.length()) {
            val old = arr.optJSONObject(i) ?: continue
            if (old.str("uid") == account.uid) continue
            if (out.length() >= 10) break
            out.put(old)
        }
        write("accounts.json", out, secret = true)
        accountsCache = null
    }

    fun removeAccount(uid: String) {
        val arr = readArray("accounts.json", secret = true)
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.str("uid") == uid) continue
            out.put(o)
        }
        write("accounts.json", out, secret = true)
        accountsCache = null
    }

    @Volatile
    private var draftsCache: List<Draft>? = null

    fun peekDrafts(): List<Draft>? = draftsCache

    fun drafts(): List<Draft> {
        draftsCache?.let { return it }
        val arr = readArray("drafts.json")
        val out = ArrayList<Draft>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(Draft(o.str("text"), o.optLong("time")))
        }
        val immutable = out.toList()
        draftsCache = immutable
        return immutable
    }

    fun addDraft(text: String) {
        if (text.isBlank()) return
        val arr = readArray("drafts.json")
        val out = JSONArray()
        out.put(JSONObject().put("text", text).put("time", currentTimeMillis()))
        for (i in 0 until arr.length()) {
            if (out.length() >= 50) break
            val o = arr.optJSONObject(i) ?: continue
            if (o.str("text") == text) continue
            out.put(o)
        }
        write("drafts.json", out)
        draftsCache = null
    }

    fun removeDraft(time: Long) {
        val arr = readArray("drafts.json")
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optLong("time") == time) continue
            out.put(o)
        }
        write("drafts.json", out)
        draftsCache = null
    }

    fun mergeDrafts(incoming: List<Draft>): Int {
        val merged = mergeBackupDrafts(drafts(), incoming)
        val out = JSONArray()
        merged.forEach { d -> out.put(JSONObject().put("text", d.text).put("time", d.time)) }
        write("drafts.json", out)
        draftsCache = merged.toList()
        return merged.size
    }

    @Volatile
    private var historyCache: List<HistoryItem>? = null

    fun peekHistory(): List<HistoryItem>? = historyCache

    fun history(): List<HistoryItem> {
        historyCache?.let { return it }
        val arr = readArray("history.json")
        val out = ArrayList<HistoryItem>(arr.length().coerceAtMost(MaxHistoryItems))
        for (i in 0 until arr.length()) {
            decodeHistoryItemJson(arr.optJSONObject(i))?.let(out::add)
            if (out.size >= MaxHistoryItems) break
        }
        val immutable = out.toList()
        historyCache = immutable
        return immutable
    }

    fun findHistory(id: String, mid: String = ""): HistoryItem? {
        if (id.isBlank() && mid.isBlank()) return null
        return history().firstOrNull { item ->
            (id.isNotBlank() && (item.id == id || item.mid == id)) ||
                (mid.isNotBlank() && (item.id == mid || item.mid == mid))
        }
    }

    fun isHistoryImageReferenced(fileName: String): Boolean {
        if (fileName.isBlank()) return false
        return history().any { item ->
            fileName in item.localImages ||
                item.snapshot?.pics?.any { historyImageFileName(it) == fileName } == true
        }
    }

    fun addHistory(item: HistoryItem, preserveDeleted: Boolean = true) {
        if (item.id.isBlank()) return
        val existing = history()
        val prev = existing.firstOrNull { it.id == item.id }
        val normalized = HistoryItem(
            id = item.id,
            mid = item.mid.ifBlank { prev?.mid.orEmpty().ifBlank { item.id } },
            text = item.text.ifBlank { prev?.text.orEmpty() },
            user = item.user.ifBlank { prev?.user.orEmpty() },
            time = if (item.time > 0L) item.time else currentTimeMillis(),
            html = item.html.ifBlank { prev?.html.orEmpty() },
            snapshot = item.snapshot?.let(::sanitizeStatusForHistory) ?: prev?.snapshot,
            localImages = when {
                item.localImages.isNotEmpty() -> item.localImages
                item.snapshot != null -> sanitizeStatusForHistory(item.snapshot).pics.map(::historyImageFileName)
                else -> prev?.localImages.orEmpty()
            },
            deleted = if (preserveDeleted) (item.deleted || prev?.deleted == true) else item.deleted,
        )
        val retained = ArrayList<HistoryItem>(MaxHistoryItems)
        retained.add(normalized)
        for (old in existing) {
            if (retained.size >= MaxHistoryItems) break
            if (old.id == item.id) continue
            retained.add(old)
        }
        writeHistory(retained)
        HistoryImageArchiver.pruneOrphanFiles(historyImagesDir(), retained)
    }

    fun saveHistoryStatus(
        status: Status,
        nowMs: Long = currentTimeMillis(),
        deleted: Boolean = false,
    ): HistoryItem {
        val item = buildHistoryItem(status = status, nowMs = nowMs, deleted = deleted)
        addHistory(item, preserveDeleted = deleted)
        return item
    }

    /**
     * 在原位置把历史记录标记为已删除，不打乱历史排序，也不覆盖已保存的正文与图片快照。
     */
    fun markHistoryDeleted(id: String, mid: String = ""): Boolean {
        if (id.isBlank() && mid.isBlank()) return false
        val existing = history()
        var changed = false
        val updated = existing.map { item ->
            val matched = (id.isNotBlank() && (item.id == id || item.mid == id)) ||
                (mid.isNotBlank() && (item.id == mid || item.mid == mid))
            if (matched && !item.deleted) {
                changed = true
                item.copy(deleted = true)
            } else {
                item
            }
        }
        if (changed) {
            writeHistory(updated)
        }
        return changed
    }

    fun removeHistory(id: String) {
        val retained = history().filterNot { it.id == id }
        writeHistory(retained)
        HistoryImageArchiver.pruneOrphanFiles(historyImagesDir(), retained)
    }

    fun clearHistory() {
        historyCache = emptyList()
        write("history.json", JSONArray())
        HistoryImageArchiver.clearAllFiles(historyImagesDir())
    }

    fun mergeHistory(incoming: List<HistoryItem>): Int {
        val merged = mergeBackupHistory(history(), incoming)
        writeHistory(merged)
        HistoryImageArchiver.pruneOrphanFiles(historyImagesDir(), merged)
        return merged.size
    }

    private fun writeHistory(items: List<HistoryItem>) {
        val trimmed = items.take(MaxHistoryItems)
        historyCache = trimmed
        val out = JSONArray()
        trimmed.forEach { item ->
            out.put(encodeHistoryItemJson(item, includeLocalImages = true))
        }
        write("history.json", out)
    }

    /**
     * 本地收藏：全局共用一份 `favorites.json`，跨多账号和纯本地模式共享，切号与退出登录都不清空。
     */
    fun favorites(): List<Status> {
        val arr = readArray("favorites.json")
        val out = ArrayList<Status>(arr.length())
        for (i in 0 until arr.length()) {
            val status = statusFromSnapshot(arr.optJSONObject(i)) ?: continue
            out.add(if (status.favorited) status else status.copy(favorited = true))
        }
        return out
    }

    private var cachedFavoriteIds: Set<String>? = null

    fun isFavorite(id: String): Boolean {
        if (id.isBlank()) return false
        return favoriteLock.withLock {
            val ids = cachedFavoriteIds ?: readFavoritesForSync()?.let { favoriteIds(it) }
                ?.also { cachedFavoriteIds = it }
            ids?.contains(id) == true
        }
    }

    private val favoriteLock = DataLock()
    private var favoriteRevision = 0L
    private val activeSyncs = mutableSetOf<FavoriteSync>()

    // 写失败仍按旧行为在内存中保留收藏，直到该项落盘、手动移除或恢复备份。
    private val unwrittenFavorites = mutableSetOf<String>()

    internal class FavoriteSync {
        // 本轮只在第一页采样一次。容量淘汰不撤销已经计过的 ID。
        val counted = mutableSetOf<String>()
        var initialized = false
        val evicted = mutableSetOf<String>()
        val pending = mutableSetOf<String>()
        val overridden = mutableSetOf<String>()
        var reset = false
    }

    internal fun beginFavoriteSync(): FavoriteSync = favoriteLock.withLock {
        FavoriteSync().also { activeSyncs.add(it) }
    }

    internal fun endFavoriteSync(sync: FavoriteSync): Unit = favoriteLock.withLock {
        activeSyncs.remove(sync)
    }

    // 在主线程采样当前索引并登记本页，之后的手动操作优先于后台合并。
    internal fun prepareFavoritePage(sync: FavoriteSync, page: List<Status>, current: Set<String>): Int =
        favoriteLock.withLock {
            if (!sync.initialized) {
                sync.counted.addAll(current)
                sync.initialized = true
            }
            sync.pending.clear()
            page.count { status ->
                if (sync.reset || status.id in sync.overridden) return@count false
                sync.pending.add(status.id)
                status.id.isBlank() || sync.counted.add(status.id)
            }
        }

    private fun overrideFavorite(id: String, added: Boolean) {
        unwrittenFavorites.remove(id)
        for (sync in activeSyncs) {
            sync.overridden.add(id)
            sync.pending.remove(id)
            sync.evicted.remove(id)
            if (added) sync.counted.add(id) else sync.counted.remove(id)
        }
    }

    private fun resetFavoriteSyncs() {
        unwrittenFavorites.clear()
        for (sync in activeSyncs) {
            sync.pending.clear()
            sync.reset = true
            sync.evicted.clear()
            sync.counted.clear()
            sync.initialized = false
        }
    }

    // 仅成功落盘后登记实际淘汰。手动前插和分页提交都可能挤掉尾项。
    private fun recordFavoriteWrite(inserted: Collection<String>, removed: Set<String>) {
        unwrittenFavorites.removeAll(inserted)
        unwrittenFavorites.removeAll(removed)
        for (sync in activeSyncs) {
            sync.counted.addAll(inserted)
            sync.counted.addAll(removed)
            sync.evicted.removeAll(inserted)
            sync.evicted.addAll(removed)
        }
    }

    private fun recordFavoriteFailure(id: String) {
        unwrittenFavorites.add(id)
        for (sync in activeSyncs) sync.evicted.remove(id)
    }

    internal data class FavoriteIndex(val revision: Long, val ids: Set<String>)

    private fun favoriteIds(array: JSONArray): Set<String> = buildSet {
        for (i in 0 until array.length()) {
            val id = array.optJSONObject(i)?.str("id") ?: continue
            if (id.isNotBlank()) add(id)
        }
    }

    private fun readFavoritesForSync(): JSONArray? {
        val source = file("favorites.json")
        if (!source.exists()) return JSONArray()
        val text = source.readTextOrNull() ?: return null
        return runCatching { JSONArray(text) }.getOrNull()
    }

    internal fun publishFavorites(sync: FavoriteSync, index: FavoriteIndex?, current: MutableMap<String, Boolean>) {
        favoriteLock.withLock {
            if (index != null && index.revision == favoriteRevision) {
                current.keys.retainAll(index.ids)
                index.ids.forEach { current[it] = true }
            } else {
                // 未落盘或提交后有手动写入时，不用旧快照覆盖当前内存。
                sync.pending.forEach { current[it] = true }
                sync.evicted.forEach { current.remove(it) }
            }
            unwrittenFavorites.forEach { current[it] = true }
            sync.pending.clear()
        }
    }

    // 每次前插都截断，保留未替换对象中的未知字段和原有顺序。
    private fun prependFavorites(original: JSONArray, page: List<Status>): JSONArray {
        var current = original
        for (status in page) {
            if (status.id.isBlank()) continue
            val out = JSONArray()
            out.put(statusToSnapshot(if (status.favorited) status else status.copy(favorited = true)))
            for (i in 0 until current.length()) {
                if (out.length() >= 500) break
                val item = current.optJSONObject(i) ?: continue
                if (item.str("id") != status.id) out.put(item)
            }
            current = out
        }
        return current
    }

    private fun saveFavorites(array: JSONArray): Boolean {
        favoriteRevision++
        cachedFavoriteIds = null
        return runCatching { file("favorites.json").writeTextAtomic(array.toString()) }.getOrDefault(false)
    }

    fun addFavorite(status: Status): Unit = favoriteLock.withLock {
        if (status.id.isBlank()) return
        overrideFavorite(status.id, added = true)
        val original = readArray("favorites.json")
        val merged = prependFavorites(original, listOf(status))
        if (!saveFavorites(merged)) {
            recordFavoriteFailure(status.id)
        } else if (activeSyncs.isNotEmpty()) {
            recordFavoriteWrite(listOf(status.id), favoriteIds(original) - favoriteIds(merged))
        }
    }

    internal fun addFavoritePage(sync: FavoriteSync, page: List<Status>): FavoriteIndex? {
        commitFavoritePage(sync, page)?.let { return it }
        // 逐条回退也使用同一安全替换路径，任一失败则保留内存中的旧项。
        var last: FavoriteIndex? = null
        var failed = false
        for (status in page) {
            if (status.id.isBlank()) continue
            last = commitFavoritePage(sync, listOf(status))
            if (last == null) {
                failed = true
                favoriteLock.withLock {
                    if (status.id in sync.pending) recordFavoriteFailure(status.id)
                }
            }
        }
        return if (failed) null else last
    }

    private fun commitFavoritePage(sync: FavoriteSync, page: List<Status>): FavoriteIndex? {
        val target = file("favorites.json")
        while (true) {
            val (revision, items) = favoriteLock.withLock {
                favoriteRevision to page.filter { it.id.isNotBlank() && it.id in sync.pending }
            }
            if (items.isEmpty()) return null
            val original = readFavoritesForSync() ?: return null
            val merged = prependFavorites(original, items)
            val ids = favoriteIds(merged)
            val inserted = items.map { it.id }
            val removed = (favoriteIds(original) + inserted) - ids
            val staged = file(".favorites-${randomUuid()}.tmp")
            try {
                // 临时文件和目标在同一目录。禁止重命名失败后复制覆盖目标。
                if (!runCatching { staged.writeTextAtomic(merged.toString()) }.getOrDefault(false)) return null
                favoriteLock.withLock {
                    if (revision == favoriteRevision) {
                        if (!runCatching { staged.renameOver(target) }.getOrDefault(false)) return null
                        favoriteRevision++
                        cachedFavoriteIds = ids
                        recordFavoriteWrite(inserted, removed)
                        return FavoriteIndex(favoriteRevision, ids)
                    }
                }
            } finally {
                runCatching { staged.delete() }
            }
        }
    }

    fun removeFavorite(id: String): Unit = favoriteLock.withLock {
        if (id.isBlank()) return
        overrideFavorite(id, added = false)
        val arr = readArray("favorites.json")
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.str("id") == id) continue
            out.put(o)
        }
        saveFavorites(out)
    }

    fun toggleFavorite(status: Status): Boolean = favoriteLock.withLock {
        return if (isFavorite(status.id)) {
            removeFavorite(status.id)
            false
        } else {
            addFavorite(status)
            true
        }
    }

    fun mergeFavorites(incoming: List<Status>): Int = favoriteLock.withLock {
        resetFavoriteSyncs()
        val merged = mergeBackupFavorites(favorites(), incoming)
        val out = JSONArray()
        merged.forEach { out.put(statusToSnapshot(it)) }
        saveFavorites(out)
        return merged.size
    }

    /**
     * 批量合并云端同步收藏（[incoming] 按新→旧顺序），保留最新 500 条并维持新→旧顺序。
     * 返回实际新增到本地收藏的条目数。
     */
    fun mergeSyncedFavorites(incoming: List<Status>): Int = favoriteLock.withLock {
        if (incoming.isEmpty()) return 0
        val existing = favorites()
        val existingIds = existing.mapTo(HashSet(existing.size)) { it.id }
        val merged = mergeBackupFavorites(incoming, existing, limit = MaxBackupFavoritesLimit)
        val changed = merged.size != existing.size || merged.indices.any { merged[it].id != existing[it].id }
        if (changed) {
            val out = JSONArray()
            merged.forEach { out.put(statusToSnapshot(it)) }
            saveFavorites(out)
        }
        return merged.count { it.id !in existingIds }
    }

    /** uid -> 关注标记 key。存空串表示「明确清掉」，和「没记过」要分开，否则服务端值会一直补回来。 */
    private fun readFollowTags(): JSONObject {
        val f = file("follows.json")
        if (!f.exists()) return JSONObject()
        return runCatching { JSONObject(f.readTextOrNull() ?: "") }.getOrDefault(JSONObject())
    }

    fun hasFollowTag(uid: String): Boolean = readFollowTags().has(uid)

    fun followTag(uid: String): FollowTag? = FollowTag.of(readFollowTags().optString(uid))

    fun followTags(): Map<String, FollowTag> {
        val o = readFollowTags()
        val out = LinkedHashMap<String, FollowTag>()
        o.keys().forEach { uid -> FollowTag.of(o.optString(uid))?.let { out[uid] = it } }
        return out
    }

    fun setFollowTag(uid: String, tag: FollowTag?) {
        val o = readFollowTags()
        o.put(uid, tag?.key ?: "")
        write("follows.json", o)
    }

    fun mergeFollowTags(incoming: Map<String, FollowTag>): Int {
        val existingObj = readFollowTags()
        val existing = followTags()
        val merged = mergeBackupFollowTags(existing, incoming)
        merged.forEach { (uid, tag) -> existingObj.put(uid, tag.key) }
        write("follows.json", existingObj)
        return merged.size
    }

    /**
     * uid -> 读到过的最后一条私信 id。
     *
     * 微博的 H5 私信没有暴露「标记已读」的接口，`msglist` 的 unread 会一直是 1。
     * 这里只记本地已读：列表里的未读点只在「最新一条 id 变过」时重新亮起，
     * 和服务端语义一致，也不会因为刷新又把点顶回来。
     */
    @Volatile
    private var chatSeenCache: Map<String, String>? = null

    private fun readChatSeen(): JSONObject {
        val f = file("chat-seen.json")
        if (!f.exists()) return JSONObject()
        return runCatching { JSONObject(f.readTextOrNull() ?: "") }.getOrDefault(JSONObject())
    }

    private fun chatSeenMap(): Map<String, String> {
        chatSeenCache?.let { return it }
        val o = readChatSeen()
        val map = LinkedHashMap<String, String>()
        val keys = o.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = o.optString(k)
            if (v.isNotBlank()) map[k] = v
        }
        chatSeenCache = map
        return map
    }

    fun preloadChatSeen() {
        chatSeenMap()
    }

    fun chatSeen(uid: String): String = chatSeenMap()[uid].orEmpty()

    /** token 用会话列表里的预览文字：服务端没有已读接口，只能靠「预览是否变过」判断有没有新消息。 */
    fun markChatSeen(uid: String, token: String) {
        if (uid.isBlank() || token.isBlank()) return
        val current = chatSeenMap()
        if (current[uid] == token) return
        val next = LinkedHashMap(current)
        next[uid] = token
        chatSeenCache = next
        val o = JSONObject()
        next.forEach { (k, v) -> o.put(k, v) }
        write("chat-seen.json", o)
    }

    fun removeChatSeen(uid: String) {
        if (uid.isBlank()) return
        val current = chatSeenMap()
        if (!current.containsKey(uid)) return
        val next = LinkedHashMap(current)
        next.remove(uid)
        chatSeenCache = next
        val o = JSONObject()
        next.forEach { (k, v) -> o.put(k, v) }
        write("chat-seen.json", o)
    }

    private fun conversationAccountKey(accountUid: String? = null): String =
        (accountUid ?: session()?.uid).orEmpty().trim().ifBlank { "_default" }

    internal fun hiddenConversationKeys(accountUid: String? = null): Set<String> {
        val root = readObject("hidden-conversations.json") ?: return emptySet()
        val arr = root.optJSONObject("accounts")?.optJSONArray(conversationAccountKey(accountUid))
            ?: return emptySet()
        val out = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            val key = arr.optString(i).trim()
            if (key.isNotBlank()) out.add(key)
        }
        return out
    }

    internal fun hideConversation(item: MessageItem, accountUid: String? = null) {
        val key = conversationStorageKey(item)
        if (key.isBlank()) return
        val accountKey = conversationAccountKey(accountUid)
        val root = readObject("hidden-conversations.json") ?: JSONObject()
        val accounts = root.optJSONObject("accounts") ?: JSONObject()
        val existing = accounts.optJSONArray(accountKey) ?: JSONArray()
        val next = JSONArray()
        var exists = false
        for (i in 0 until existing.length()) {
            val v = existing.optString(i).trim()
            if (v.isBlank()) continue
            if (v == key) exists = true
            next.put(v)
        }
        if (exists) return
        next.put(key)
        accounts.put(accountKey, next)
        root.put("accounts", accounts)
        write("hidden-conversations.json", root)
    }

    private fun readProfileRenameMap(): JSONObject {
        val f = file("profile-rename.json")
        if (!f.exists()) return JSONObject()
        return runCatching { JSONObject(f.readTextOrNull() ?: "") }.getOrDefault(JSONObject())
    }

    fun profileRenameRecord(uid: String): ProfileRenameRecord {
        if (uid.isBlank()) return ProfileRenameRecord()
        val item = readProfileRenameMap().optJSONObject(uid) ?: return ProfileRenameRecord()
        return ProfileRenameRecord(
            lastRenamedAtMs = item.optLong("lastRenamedAtMs", 0L),
            lastBlockedAtMs = item.optLong("lastBlockedAtMs", 0L),
            lastBlockedReason = item.optString("lastBlockedReason", ""),
        )
    }

    fun recordProfileRenamed(uid: String, atMs: Long = currentTimeMillis()) {
        if (uid.isBlank()) return
        val map = readProfileRenameMap()
        map.put(
            uid,
            JSONObject()
                .put("lastRenamedAtMs", atMs)
                .put("lastBlockedAtMs", 0L)
                .put("lastBlockedReason", ""),
        )
        write("profile-rename.json", map)
    }

    fun recordProfileRenameBlocked(
        uid: String,
        reason: String,
        atMs: Long = currentTimeMillis(),
    ) {
        if (uid.isBlank()) return
        val prev = profileRenameRecord(uid)
        val map = readProfileRenameMap()
        map.put(
            uid,
            JSONObject()
                .put("lastRenamedAtMs", prev.lastRenamedAtMs)
                .put("lastBlockedAtMs", atMs)
                .put("lastBlockedReason", reason.take(80)),
        )
        write("profile-rename.json", map)
    }

    fun contentFilterRules(): ContentFilterRules =
        decodeContentFilterRules(readObject("content-filters.json"))

    fun saveContentFilterRules(rules: ContentFilterRules) {
        write("content-filters.json", encodeContentFilterRules(rules))
    }

    fun userRemarks(): Map<String, String> =
        decodeUserRemarks(readObject("user-remarks.json"))

    fun saveUserRemarks(remarks: Map<String, String>) {
        write("user-remarks.json", encodeUserRemarks(remarks))
    }

    fun readLaterEntries(): List<ReadLaterEntry> =
        decodeReadLaterEntries(readArray("read-later.json"))

    fun saveReadLaterEntries(entries: List<ReadLaterEntry>) {
        write("read-later.json", encodeReadLaterEntries(entries))
    }

    private fun readUnreadMap(): JSONObject =
        readObject("unread-state.json") ?: JSONObject()

    fun unreadBaseline(uid: String): UnreadState? {
        if (uid.isBlank()) return null
        return UnreadState.fromJson(readUnreadMap().optJSONObject(uid)?.optJSONObject("baseline"))
    }

    fun saveUnreadBaseline(uid: String, state: UnreadState) {
        if (uid.isBlank()) return
        val map = readUnreadMap()
        val entry = map.optJSONObject(uid) ?: JSONObject()
        entry.put("baseline", state.toJson())
        map.put(uid, entry)
        write("unread-state.json", map)
    }

    fun unreadNotifiedSnapshot(uid: String): UnreadState? {
        if (uid.isBlank()) return null
        return UnreadState.fromJson(readUnreadMap().optJSONObject(uid)?.optJSONObject("notified"))
    }

    fun saveUnreadNotifiedSnapshot(uid: String, state: UnreadState) {
        if (uid.isBlank()) return
        val map = readUnreadMap()
        val entry = map.optJSONObject(uid) ?: JSONObject()
        entry.put("notified", state.toJson())
        map.put(uid, entry)
        write("unread-state.json", map)
    }

    fun specialFollowCursor(uid: String): SpecialFollowCursor? {
        if (uid.isBlank()) return null
        return SpecialFollowCursor.fromJson(readUnreadMap().optJSONObject(uid)?.optJSONObject("specialFollow"))
    }

    fun saveSpecialFollowCursor(uid: String, cursor: SpecialFollowCursor) {
        if (uid.isBlank()) return
        val map = readUnreadMap()
        val entry = map.optJSONObject(uid) ?: JSONObject()
        entry.put("specialFollow", cursor.toJson())
        map.put(uid, entry)
        write("unread-state.json", map)
    }

    fun clearSpecialFollowCursor(uid: String) {
        if (uid.isBlank()) return
        val map = readUnreadMap()
        val entry = map.optJSONObject(uid) ?: return
        if (!entry.has("specialFollow")) return
        entry.remove("specialFollow")
        map.put(uid, entry)
        write("unread-state.json", map)
    }

    internal fun snapshotSession(): JSONObject? = readObject("session.json", secret = true)

    internal fun restoreSession(value: JSONObject?) {
        if (value == null) {
            file("session.json").delete()
            updateSecretSlot("session.json", null)
        } else {
            write("session.json", value, secret = true)
        }
    }

    internal fun snapshotAccounts(): JSONArray = readArray("accounts.json", secret = true)

    internal fun restoreAccounts(value: JSONArray) {
        write("accounts.json", value, secret = true)
        accountsCache = null
    }

    internal fun snapshotVisitor(): JSONObject? = readObject("visitor.json", secret = true)

    internal fun restoreVisitor(value: JSONObject?) {
        if (value == null) {
            file("visitor.json").delete()
            updateSecretSlot("visitor.json", null)
        } else {
            write("visitor.json", value, secret = true)
        }
    }

    internal fun snapshotValidator(): JSONObject? = readObject("validator.json", secret = true)

    internal fun restoreValidator(value: JSONObject?) {
        if (value == null) {
            file("validator.json").delete()
            updateSecretSlot("validator.json", null)
        } else {
            write("validator.json", value, secret = true)
        }
    }

    internal fun snapshotPlainObject(name: String): JSONObject? = readObject(name)

    internal fun snapshotPlainArray(name: String): JSONArray? {
        val f = file(name)
        if (!f.exists()) return null
        val text = f.readTextOrNull() ?: return null
        return runCatching { JSONArray(text) }.getOrNull()
    }

    internal fun restorePlainJson(name: String, value: Any?) {
        val f = file(name)
        if (value == null) f.delete() else write(name, value)
        if (name == "chat-seen.json") chatSeenCache = null
        when (name) {
            "drafts.json" -> draftsCache = null
            "history.json" -> historyCache = null
        }
    }

    internal fun replaceDrafts(items: List<Draft>) {
        val capped = items.take(MaxBackupDraftsLimit)
        val out = JSONArray()
        capped.forEach { d ->
            out.put(JSONObject().put("text", d.text).put("time", d.time))
        }
        write("drafts.json", out)
        draftsCache = capped
    }

    internal fun replaceHistory(items: List<HistoryItem>) {
        writeHistory(items)
        HistoryImageArchiver.pruneOrphanFiles(historyImagesDir(), items)
    }

    internal fun replaceFavorites(items: List<Status>): Unit = favoriteLock.withLock {
        resetFavoriteSyncs()
        val out = JSONArray()
        items.take(MaxBackupFavoritesLimit).forEach { out.put(statusToSnapshot(it)) }
        saveFavorites(out)
    }

    internal fun replaceFollowTags(tags: Map<String, FollowTag>) {
        val out = JSONObject()
        tags.forEach { (uid, tag) ->
            if (uid.isNotBlank()) out.put(uid, tag.key)
        }
        write("follows.json", out)
    }

    internal fun snapshotRecommendSeen(): Map<String, JSONObject> {
        val dir = baseDir.child("recommend-seen")
        if (!dir.exists()) return emptyMap()
        return dir.listFiles()
            .filter { it.name.endsWith(".json") }
            .mapNotNull { f ->
                runCatching { JSONObject(f.readTextOrNull().orEmpty()) }
                    .getOrNull()
                    ?.let { f.name to it }
            }
            .toMap()
    }

    internal fun superTopicCheckIns(accountKey: String, dateKey: String): Map<String, String> {
        if (accountKey.isBlank() || dateKey.isBlank()) return emptyMap()
        val root = readObject("supertopic_checkins.json") ?: return emptyMap()
        if (root.str("date") != dateKey) return emptyMap()
        val map = root.optJSONObject("accounts")?.optJSONObject(accountKey) ?: return emptyMap()
        val out = LinkedHashMap<String, String>()
        val keys = map.keys()
        while (keys.hasNext()) {
            val id = keys.next().trim()
            if (id.isNotBlank()) {
                out[id] = map.str(id).ifBlank { "今天已签到" }
            }
        }
        return out
    }

    internal fun saveSuperTopicCheckIns(
        accountKey: String,
        dateKey: String,
        entries: Map<String, String>,
    ) {
        if (accountKey.isBlank() || dateKey.isBlank()) return
        val existing = readObject("supertopic_checkins.json")
        val root = if (existing?.str("date") == dateKey) {
            existing
        } else {
            JSONObject().put("date", dateKey)
        }
        val accounts = root.optJSONObject("accounts") ?: JSONObject()
        val acctObj = JSONObject()
        entries.forEach { (id, msg) ->
            val key = id.trim()
            if (key.isNotBlank()) {
                acctObj.put(key, msg.ifBlank { "今天已签到" })
            }
        }
        accounts.put(accountKey, acctObj)
        root.put("accounts", accounts)
        write("supertopic_checkins.json", root)
    }

    internal fun clearSuperTopicCheckIns(accountKey: String) {
        if (accountKey.isBlank()) return
        val existing = readObject("supertopic_checkins.json") ?: return
        val accounts = existing.optJSONObject("accounts") ?: return
        if (accounts.has(accountKey)) {
            accounts.remove(accountKey)
            existing.put("accounts", accounts)
            write("supertopic_checkins.json", existing)
        }
    }

    internal fun restoreRecommendSeen(files: Map<String, JSONObject>) {
        val dir = baseDir.child("recommend-seen").apply { mkdirs() }
        dir.listFiles().forEach { it.delete() }
        files.forEach { (name, json) ->
            if (name.endsWith(".json") && name == name.substringAfterLast('/') && name != ".json") {
                dir.child(name).writeTextAtomic(json.toString())
            }
        }
    }
}

data class ProfileRenameRecord(
    val lastRenamedAtMs: Long = 0L,
    val lastBlockedAtMs: Long = 0L,
    val lastBlockedReason: String = "",
)

data class ProfileRenameStatus(
    val summary: String,
    val limited: Boolean,
)

private const val ONE_DAY_MS = 86_400_000L

internal fun computeProfileRenameStatus(
    record: ProfileRenameRecord,
    membership: Membership,
    nowMs: Long = currentTimeMillis(),
): ProfileRenameStatus {
    val lastTimeText = if (record.lastRenamedAtMs > 0L) {
        formatEpochMillis(record.lastRenamedAtMs, "yyyy-MM-dd HH:mm")
    } else {
        "暂无本机记录"
    }
    val recentBlock = record.lastBlockedAtMs > 0L && record.lastBlockedAtMs >= record.lastRenamedAtMs
    if (recentBlock) {
        val reason = record.lastBlockedReason
            .removePrefix("修改失败：")
            .replace(Regex("\\s*（HTTP\\s*\\d+）"), "")
            .trim()
            .ifBlank { "未到改名间隔或次数已达上限" }
        return ProfileRenameStatus(
            summary = "上次改名：$lastTimeText · 当前暂不可改名（$reason）",
            limited = true,
        )
    }
    if (record.lastRenamedAtMs > 0L) {
        val elapsed = (nowMs - record.lastRenamedAtMs).coerceAtLeast(0L)
        return when (membership) {
            Membership.None -> {
                if (elapsed < 365L * ONE_DAY_MS) {
                    ProfileRenameStatus(
                        summary = "上次改名：$lastTimeText · 非会员每年限改 1 次，当前暂不可改",
                        limited = true,
                    )
                } else {
                    ProfileRenameStatus(
                        summary = "上次改名：$lastTimeText · 当前可尝试改名",
                        limited = false,
                    )
                }
            }
            Membership.Vip, Membership.Svip, Membership.Vvip -> {
                if (elapsed < 7L * ONE_DAY_MS) {
                    ProfileRenameStatus(
                        summary = "上次改名：$lastTimeText · 距上次不足 7 天，可能处于冷却期",
                        limited = true,
                    )
                } else {
                    ProfileRenameStatus(
                        summary = "上次改名：$lastTimeText · 当前可尝试改名（以年度次数为准）",
                        limited = false,
                    )
                }
            }
        }
    }
    return when (membership) {
        Membership.None -> ProfileRenameStatus(
            summary = "上次改名：暂无本机记录 · 非会员每年限改 1 次，可尝试提交",
            limited = false,
        )
        Membership.Vip, Membership.Svip, Membership.Vvip -> ProfileRenameStatus(
            summary = "上次改名：暂无本机记录 · 会员享年度多次改名（需满足间隔），可尝试提交",
            limited = false,
        )
    }
}
