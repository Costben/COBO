package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.formatEpochMillis

internal const val FullBackupFormatId = "cobo-full-backup"
internal const val FullBackupSchemaVersion = 1
internal const val MaxFullBackupImportBytes = 64L * 1024L * 1024L

internal data class FullBackupCredentials(
    val session: JSONObject? = null,
    val accounts: JSONArray = JSONArray(),
    val visitor: JSONObject? = null,
    val validator: JSONObject? = null,
)

internal data class FullBackupExtra(
    val device: JSONObject? = null,
    val follows: JSONObject? = null,
    val chatSeen: JSONObject? = null,
    val profileRename: JSONObject? = null,
    val contentFilters: JSONObject? = null,
    val userRemarks: JSONObject? = null,
    val readLater: JSONArray? = null,
    val unreadState: JSONObject? = null,
    val recommendSeen: Map<String, JSONObject> = emptyMap(),
)

internal data class FullBackupBundle(
    val version: Int = FullBackupSchemaVersion,
    val exportedAt: Long,
    val appVersion: String,
    val local: LocalBackupBundle,
    val credentials: FullBackupCredentials,
    val extra: FullBackupExtra,
)

internal fun defaultFullBackupFileName(nowMs: Long): String =
    "cobo-full-backup-${formatEpochMillis(nowMs, "yyyyMMdd-HHmm")}.json"

internal fun formatFullBackupSummary(bundle: FullBackupBundle): String {
    val local = formatBackupSummary(bundle.local.summary())
    val accountCount = bundle.credentials.accounts.length()
    val accountPart = if (accountCount > 0) "$accountCount 个账号" else "登录凭据"
    return if (local == "空备份") accountPart else "$accountPart、$local"
}

internal fun createFullBackup(
    settings: Settings,
    store: Store,
    appVersion: String,
    nowMs: Long = currentTimeMillis(),
): FullBackupBundle = FullBackupBundle(
    version = FullBackupSchemaVersion,
    exportedAt = nowMs,
    appVersion = appVersion,
    local = createLocalBackup(settings, store, appVersion, nowMs),
    credentials = FullBackupCredentials(
        session = store.snapshotSession(),
        accounts = store.snapshotAccounts(),
        visitor = store.snapshotVisitor(),
        validator = store.snapshotValidator(),
    ),
    extra = FullBackupExtra(
        device = store.snapshotPlainObject("device.json"),
        follows = store.snapshotPlainObject("follows.json"),
        chatSeen = store.snapshotPlainObject("chat-seen.json"),
        profileRename = store.snapshotPlainObject("profile-rename.json"),
        contentFilters = store.snapshotPlainObject("content-filters.json"),
        userRemarks = store.snapshotPlainObject("user-remarks.json"),
        readLater = store.snapshotPlainArray("read-later.json"),
        unreadState = store.snapshotPlainObject("unread-state.json"),
        recommendSeen = store.snapshotRecommendSeen(),
    ),
)

internal fun encodeFullBackupJson(bundle: FullBackupBundle): String {
    val root = JSONObject()
        .put("format", FullBackupFormatId)
        .put("version", bundle.version)
        .put("exportedAt", bundle.exportedAt)
        .put("appVersion", bundle.appVersion)
        .put("local", JSONObject(encodeLocalBackupJson(bundle.local)))

    val credentials = JSONObject()
        .put("session", bundle.credentials.session ?: JSONObject.NULL)
        .put("accounts", bundle.credentials.accounts)
        .put("visitor", bundle.credentials.visitor ?: JSONObject.NULL)
        .put("validator", bundle.credentials.validator ?: JSONObject.NULL)
    root.put("credentials", credentials)

    val extra = JSONObject()
        .put("device", bundle.extra.device ?: JSONObject.NULL)
        .put("follows", bundle.extra.follows ?: JSONObject.NULL)
        .put("chatSeen", bundle.extra.chatSeen ?: JSONObject.NULL)
        .put("profileRename", bundle.extra.profileRename ?: JSONObject.NULL)
        .put("contentFilters", bundle.extra.contentFilters ?: JSONObject.NULL)
        .put("userRemarks", bundle.extra.userRemarks ?: JSONObject.NULL)
        .put("readLater", bundle.extra.readLater ?: JSONObject.NULL)
        .put("unreadState", bundle.extra.unreadState ?: JSONObject.NULL)
        .put("recommendSeen", bundle.extra.recommendSeen)
    root.put("extra", extra)

    return root.toString(2)
}

internal fun decodeFullBackupJson(raw: String): FullBackupBundle {
    val root = runCatching { JSONObject(raw) }.getOrNull()
        ?: throw IllegalArgumentException("备份文件不是有效的 JSON 格式")
    if (root.str("format") != FullBackupFormatId) {
        throw IllegalArgumentException("这不是有效的全量备份文件")
    }
    val version = root.optInt("version", -1)
    if (version !in 1..FullBackupSchemaVersion) {
        throw IllegalArgumentException("全量备份版本不受支持（v$version），请更新 COBO 后重试")
    }

    val localObject = root.optJSONObject("local")
        ?: throw IllegalArgumentException("全量备份缺少本地数据段")
    val local = decodeLocalBackupJson(localObject.toString())

    val credentialObject = root.optJSONObject("credentials")
        ?: throw IllegalArgumentException("全量备份缺少登录凭据段")
    val accounts = credentialObject.optJSONArray("accounts")
        ?: throw IllegalArgumentException("全量备份缺少账号列表")

    fun credentialObjectOrNull(name: String): JSONObject? =
        if (credentialObject.has(name) && !credentialObject.isNull(name)) {
            credentialObject.optJSONObject(name)
        } else {
            null
        }

    val credentials = FullBackupCredentials(
        session = credentialObjectOrNull("session"),
        accounts = accounts,
        visitor = credentialObjectOrNull("visitor"),
        validator = credentialObjectOrNull("validator"),
    )

    val extraObject = root.optJSONObject("extra")
        ?: throw IllegalArgumentException("全量备份缺少附加数据段")

    fun extraObjectOrNull(name: String): JSONObject? =
        if (extraObject.has(name) && !extraObject.isNull(name)) {
            extraObject.optJSONObject(name)
        } else {
            null
        }

    fun extraArrayOrNull(name: String): JSONArray? =
        if (extraObject.has(name) && !extraObject.isNull(name)) {
            extraObject.optJSONArray(name)
        } else {
            null
        }

    val recommendSeen = extraObject
        .optJSONObject("recommendSeen")
        ?.let { obj ->
            val out = LinkedHashMap<String, JSONObject>()
            obj.keys().forEach { name ->
                obj.optJSONObject(name)?.let { out[name] = it }
            }
            out
        }
        .orEmpty()

    return FullBackupBundle(
        version = version,
        exportedAt = root.optLong("exportedAt", 0L),
        appVersion = root.str("appVersion"),
        local = local,
        credentials = credentials,
        extra = FullBackupExtra(
            device = extraObjectOrNull("device"),
            follows = extraObjectOrNull("follows"),
            chatSeen = extraObjectOrNull("chatSeen"),
            profileRename = extraObjectOrNull("profileRename"),
            contentFilters = extraObjectOrNull("contentFilters"),
            userRemarks = extraObjectOrNull("userRemarks"),
            readLater = extraArrayOrNull("readLater"),
            unreadState = extraObjectOrNull("unreadState"),
            recommendSeen = recommendSeen,
        ),
    )
}

internal fun applyFullBackup(
    bundle: FullBackupBundle,
    settings: Settings,
    store: Store,
    repo: Repo,
    recommendSeen: RecommendSeenStore,
) {
    val local = bundle.local
    local.settings?.let(settings::applyBackup)
    local.searchHistory?.let(settings::replaceSearchHistory)
    local.drafts?.let(store::replaceDrafts)
    local.history?.let(store::replaceHistory)
    local.favorites?.let {
        store.replaceFavorites(it)
        repo.reloadLocalFavorites()
    }
    local.followTags?.let(store::replaceFollowTags)

    store.restoreSession(bundle.credentials.session)
    store.restoreAccounts(bundle.credentials.accounts)
    store.restoreVisitor(bundle.credentials.visitor)
    store.restoreValidator(bundle.credentials.validator)

    store.restorePlainJson("device.json", bundle.extra.device)
    store.restorePlainJson("follows.json", bundle.extra.follows)
    store.restorePlainJson("chat-seen.json", bundle.extra.chatSeen)
    store.restorePlainJson("profile-rename.json", bundle.extra.profileRename)
    store.restorePlainJson("content-filters.json", bundle.extra.contentFilters)
    store.restorePlainJson("user-remarks.json", bundle.extra.userRemarks)
    store.restorePlainJson("read-later.json", bundle.extra.readLater)
    store.restorePlainJson("unread-state.json", bundle.extra.unreadState)
    recommendSeen.restore {
        store.restoreRecommendSeen(bundle.extra.recommendSeen)
    }

    FollowTags.attach(store)
    ContentFilters.attach(store)
    UserRemarks.attach(store)
    ReadLater.attach(store)

    repo.reloadSessionFromStore()
}
