package com.cobo.app.data

import com.cobo.app.json.JSONArray
import com.cobo.app.json.JSONObject
import com.cobo.app.platform.currentTimeMillis
import com.cobo.app.platform.formatEpochMillis

internal const val LocalBackupFormatId = "cobo-local-backup"
internal const val LocalBackupSchemaVersion = 1
internal const val MaxBackupFavoritesLimit = 500
internal const val MaxBackupDraftsLimit = 50
internal const val MaxBackupHistoryLimit = 100
internal const val MaxBackupSearchHistoryLimit = 10

/**
 * 显式白名单化的用户偏好设置快照。
 *
 * 所有字段均允许缺省（`null`），导入时仅覆盖备份中实际出现的键值，确保版本演进兼容性；
 * 严格排除任何 Cookie、Token、gsid、会话及设备标识字段。
 */
data class SettingsBackup(
    val darkMode: Int? = null,
    val pureBlackMode: Boolean? = null,
    val fontScale: Float? = null,
    val accentColor: Int? = null,
    val meIconStyleKey: String? = null,
    val blurEffects: Boolean? = null,
    val allowLandscape: Boolean? = null,
    val foldableMode: Boolean? = null,
    val landscapeLayoutModeKey: String? = null,
    val landscapeFeedColumns: Int? = null,
    val wideBottomBarAlwaysCentered: Boolean? = null,
    val waterfallSinglePaneOtherTabs: Boolean? = null,
    val pinchZoomEnabled: Boolean? = null,
    val pinchCardReflowEnabled: Boolean? = null,
    val pinchStepModeCode: Int? = null,
    val pinchZoomSensitivity: Int? = null,
    val animationSpeedKey: String? = null,
    val searchPanelAnimationKey: String? = null,
    val predictiveBack: Boolean? = null,
    val predictiveBackCardFling: Boolean? = null,
    val predictiveBackImageFling: Boolean? = null,
    val predictiveBackBlur: Boolean? = null,
    val predictiveBackScrim: Boolean? = null,
    val predictiveBackBackdropStyleKey: String? = null,
    val autoHideFloatingBars: Boolean? = null,
    val feedTabTapToTopAndReturn: Boolean? = null,
    val feedTabTapActionKey: String? = null,
    val bottomLeftActionKey: String? = null,
    val bottomBarOrderKeys: List<String>? = null,
    val alwaysShowBottomEndBall: Boolean? = null,
    val profileBottomLeftSearch: Boolean? = null,
    val showHomeBottomLeftBall: Boolean? = null,
    val showMessagesBottomLeftBall: Boolean? = null,
    val anywhereEnabled: Boolean? = null,
    val anywhereRulesJson: String? = null,
    val feedLeftTabKey: String? = null,
    val feedCenterTabKey: String? = null,
    val feedRightTabKey: String? = null,
    val centerMenuItemKeys: List<String>? = null,
    val collapseFollowGroups: Boolean? = null,
    val autoRefreshOnLaunch: Boolean? = null,
    val showFeedRefreshCountBanner: Boolean? = null,
    val autoRefreshOnGroupSwitch: Boolean? = null,
    val showFeedCenterArrow: Boolean? = null,
    val minimalTopBar: Boolean? = null,
    val feedTopBarStyleKey: String? = null,
    val feedTopBarAvatar: Boolean? = null,
    val hotBoardKeys: List<String>? = null,
    val addVerticalHotBoards: Boolean? = null,
    val searchAutoFocus: Boolean? = null,
    val searchHistoryEnabled: Boolean? = null,
    val foldSearchHistory: Boolean? = null,
    val showHotDetail: Boolean? = null,
    val showHotBadge: Boolean? = null,
    val reverseBrowse: Boolean? = null,
    val filterSeenRecommend: Boolean? = null,
    val showFollowFeedPromotedTop: Boolean? = null,
    val publishSuperTopicEnabled: Boolean? = null,
    val publishDeviceModeKey: String? = null,
    val publishDevicePresetKey: String? = null,
    val publishDeviceCustomValue: String? = null,
    val recommendSeenRetentionDays: Int? = null,
    val feedCardFrame: Boolean? = null,
    val detailCardFrame: Boolean? = null,
    val foldLongText: Boolean? = null,
    val hideRepostPreview: Boolean? = null,
    val statusLongPressMoreMenu: Boolean? = null,
    val linkLongPressCopy: Boolean? = null,
    val hiddenStatusMoreMenuKeys: List<String>? = null,
    val statusMoreMenuOrderKeys: List<String>? = null,
    val hiddenProfileMoreMenuKeys: List<String>? = null,
    val profileMoreMenuOrderKeys: List<String>? = null,
    val showVipLevel: Boolean? = null,
    val showFanLevel: Boolean? = null,
    val showVerifiedBadge: Boolean? = null,
    val showGenderBadge: Boolean? = null,
    val confirmLike: Boolean? = null,
    val autoPromptFollowGroup: Boolean? = null,
    val mergeTimeCommentReplies: Boolean? = null,
    val commentButtonOpensComposer: Boolean? = null,
    val inAppBrowser: Boolean? = null,
    val messagesShowNotifications: Boolean? = null,
    val messagesAggregatePage: Boolean? = null,
    val autoRefreshOnMessagesSwitch: Boolean? = null,
    val foregroundUnreadPolling: Boolean? = null,
    val unreadForegroundIntervalSec: Int? = null,
    val chatUnreadPromptThreshold: Int? = null,
    val backgroundNotifications: Boolean? = null,
    val notifyOnScreenOn: Boolean? = null,
    val backgroundKeepAlive: Boolean? = null,
    val notifyComment: Boolean? = null,
    val notifyMention: Boolean? = null,
    val notifyLike: Boolean? = null,
    val notifyDm: Boolean? = null,
    val specialFollowNotifyModeKey: String? = null,
    val quickSwitchAccount: Boolean? = null,
    val profileTabAvatar: Boolean? = null,
    val profileShowStatuses: Boolean? = null,
    val profileHeaderStyleKey: String? = null,
    val selfProfileHeaderStyleKey: String? = null,
    val showSelfEditProfileButton: Boolean? = null,
    val profileCoverCarousel: Boolean? = null,
    val profileFoldSearchToMore: Boolean? = null,
    val profileFoldFilterToMore: Boolean? = null,
    val profileTopBarAvatarCapsule: Boolean? = null,
    val profileMediaGroupByTime: Boolean? = null,
    val profileMediaWaterfallAggregate: Boolean? = null,
    val imageBrowseQualityKey: String? = null,
    val noImageMode: Boolean? = null,
    val retweetImageCompact: Boolean? = null,
    val singleImageSquareCrop: Boolean? = null,
    val overNineImageDisplayModeKey: String? = null,
    val livePhotoAutoPlay: Boolean? = null,
    val livePhotoSound: Boolean? = null,
    val videoDefaultQualityKey: String? = null,
    val feedVideoSeamlessHandoff: Boolean? = null,
    val feedVideoApplyDefaultQuality: Boolean? = null,
    val videoAutoFloatOnBack: Boolean? = null,
    val videoAutoCloseOnComplete: Boolean? = null,
    val videoCompleteActionKey: String? = null,
    val videoCenterSwipeActions: Boolean? = null,
    val videoDisableDoubleTapSeek: Boolean? = null,
    val videoHideSeekButtons: Boolean? = null,
    val videoDisableAutoRotate: Boolean? = null,
    val videoRotateControlsOnLandscape: Boolean? = null,
    val videoGestureHaptic: Boolean? = null,
    val mediaTopBarHideByDefault: Boolean? = null,
    val localMode: Boolean? = null,
    val localFollowUid: String? = null,
    val nearbyCustom: Boolean? = null,
    val nearbyPlaceName: String? = null,
    val nearbyPlaceLat: Float? = null,
    val nearbyPlaceLon: Float? = null,
    val autoCheckUpdate: Boolean? = null,
    val acceptPrerelease: Boolean? = null,
    val inAppUpdate: Boolean? = null,
)

data class LocalBackupBundle(
    val version: Int = LocalBackupSchemaVersion,
    val exportedAt: Long,
    val appVersion: String,
    val settings: SettingsBackup? = null,
    val searchHistory: List<String>? = null,
    val drafts: List<Draft>? = null,
    val history: List<HistoryItem>? = null,
    val favorites: List<Status>? = null,
    val followTags: Map<String, FollowTag>? = null,
)

data class LocalBackupSummary(
    val hasSettings: Boolean,
    val searchHistoryCount: Int,
    val draftCount: Int,
    val historyCount: Int,
    val favoriteCount: Int,
    val followTagCount: Int,
)

data class LocalBackupImportResult(
    val settingsRestored: Boolean,
    val searchHistoryCount: Int,
    val draftCount: Int,
    val historyCount: Int,
    val favoriteCount: Int,
    val followTagCount: Int,
)

internal fun LocalBackupBundle.summary(): LocalBackupSummary = LocalBackupSummary(
    hasSettings = settings != null,
    searchHistoryCount = searchHistory?.size ?: 0,
    draftCount = drafts?.size ?: 0,
    historyCount = history?.size ?: 0,
    favoriteCount = favorites?.size ?: 0,
    followTagCount = followTags?.size ?: 0,
)

internal fun formatBackupSummary(summary: LocalBackupSummary): String {
    val parts = buildList {
        if (summary.hasSettings) add("偏好设置")
        if (summary.favoriteCount > 0) add("${summary.favoriteCount} 条收藏")
        if (summary.draftCount > 0) add("${summary.draftCount} 条草稿")
        if (summary.historyCount > 0) add("${summary.historyCount} 条历史")
        if (summary.searchHistoryCount > 0) add("${summary.searchHistoryCount} 条搜索记录")
        if (summary.followTagCount > 0) add("${summary.followTagCount} 条关注标记")
    }
    return if (parts.isEmpty()) "空备份" else parts.joinToString("、")
}

internal fun defaultBackupFileName(nowMs: Long): String =
    "cobo-backup-${formatEpochMillis(nowMs, "yyyyMMdd-HHmm")}.json"

internal fun encodeLocalBackupJson(bundle: LocalBackupBundle): String {
    val root = JSONObject()
        .put("format", LocalBackupFormatId)
        .put("version", bundle.version)
        .put("exportedAt", bundle.exportedAt)
        .put("appVersion", bundle.appVersion)

    bundle.settings?.let { root.put("settings", encodeSettingsBackup(it)) }

    bundle.searchHistory?.let { items ->
        val arr = JSONArray()
        items.forEach(arr::put)
        root.put("searchHistory", arr)
    }

    bundle.drafts?.let { drafts ->
        val arr = JSONArray()
        drafts.forEach { d ->
            arr.put(JSONObject().put("text", d.text).put("time", d.time))
        }
        root.put("drafts", arr)
    }

    bundle.history?.let { history ->
        val arr = JSONArray()
        history.forEach { h ->
            arr.put(encodeHistoryItemJson(h, includeLocalImages = false))
        }
        root.put("history", arr)
    }

    bundle.favorites?.let { favs ->
        val arr = JSONArray()
        favs.forEach { arr.put(statusToSnapshot(it)) }
        root.put("favorites", arr)
    }

    bundle.followTags?.let { tags ->
        val obj = JSONObject()
        tags.forEach { (uid, tag) ->
            if (uid.isNotBlank()) obj.put(uid, tag.key)
        }
        root.put("followTags", obj)
    }

    return root.toString(2)
}

internal fun decodeLocalBackupJson(raw: String): LocalBackupBundle {
    val root = runCatching { JSONObject(raw) }.getOrNull()
        ?: throw IllegalArgumentException("备份文件不是有效的 JSON 格式")
    val format = root.str("format")
    if (format != LocalBackupFormatId) {
        throw IllegalArgumentException("这不是有效的 COBO 备份文件")
    }
    val version = root.optInt("version", -1)
    if (version !in 1..LocalBackupSchemaVersion) {
        throw IllegalArgumentException("备份版本不受支持（v$version），请更新 COBO 后重试")
    }

    val exportedAt = root.optLong("exportedAt", 0L)
    val appVersion = root.str("appVersion")
    val settings = root.optJSONObject("settings")?.let(::decodeSettingsBackup)

    val searchHistory = root.optJSONArray("searchHistory")?.let { arr ->
        buildList<String>(arr.length()) {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).takeIf { arr.opt(i) != JSONObject.NULL }?.trim().orEmpty()
                if (item.isNotEmpty() && item !in this) add(item)
            }
        }
    }

    val drafts = root.optJSONArray("drafts")?.let { arr ->
        buildList<Draft>(arr.length()) {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val text = o.str("text")
                if (text.isBlank()) continue
                add(Draft(text = text, time = o.optLong("time", 0L)))
            }
        }
    }

    val history = root.optJSONArray("history")?.let { arr ->
        buildList<HistoryItem>(arr.length()) {
            for (i in 0 until arr.length()) {
                decodeHistoryItemJson(arr.optJSONObject(i))?.let(::add)
            }
        }
    }

    val favorites = root.optJSONArray("favorites")?.let { arr ->
        buildList<Status>(arr.length()) {
            for (i in 0 until arr.length()) {
                val parsed = statusFromSnapshot(arr.optJSONObject(i)) ?: continue
                add(if (parsed.favorited) parsed else parsed.copy(favorited = true))
            }
        }
    }

    val followTags = root.optJSONObject("followTags")?.let { obj ->
        val map = LinkedHashMap<String, FollowTag>()
        obj.keys().forEach { uid ->
            val tag = FollowTag.of(obj.str(uid))
            if (uid.isNotBlank() && tag != null) {
                map[uid] = tag
            }
        }
        map
    }

    return LocalBackupBundle(
        version = version,
        exportedAt = exportedAt,
        appVersion = appVersion,
        settings = settings,
        searchHistory = searchHistory,
        drafts = drafts,
        history = history,
        favorites = favorites,
        followTags = followTags,
    )
}

internal fun mergeBackupSearchHistory(
    existing: List<String>,
    incoming: List<String>,
    limit: Int = MaxBackupSearchHistoryLimit,
): List<String> {
    if (limit <= 0) return emptyList()
    val out = ArrayList<String>(limit)
    for (item in existing) {
        val cleaned = item.trim()
        if (cleaned.isNotEmpty() && cleaned !in out) {
            out.add(cleaned)
            if (out.size >= limit) return out
        }
    }
    for (item in incoming) {
        val cleaned = item.trim()
        if (cleaned.isNotEmpty() && cleaned !in out) {
            out.add(cleaned)
            if (out.size >= limit) return out
        }
    }
    return out
}

internal fun mergeBackupDrafts(
    existing: List<Draft>,
    incoming: List<Draft>,
    limit: Int = MaxBackupDraftsLimit,
): List<Draft> {
    if (limit <= 0) return emptyList()
    val byText = LinkedHashMap<String, Draft>()
    for (d in existing + incoming) {
        if (d.text.isBlank()) continue
        val prev = byText[d.text]
        if (prev == null || d.time > prev.time) {
            byText[d.text] = d
        }
    }
    return byText.values.sortedByDescending { it.time }.take(limit)
}

internal fun mergeBackupHistory(
    existing: List<HistoryItem>,
    incoming: List<HistoryItem>,
    limit: Int = MaxBackupHistoryLimit,
): List<HistoryItem> {
    if (limit <= 0) return emptyList()
    val byId = LinkedHashMap<String, HistoryItem>()
    for (h in existing + incoming) {
        if (h.id.isBlank()) continue
        val prev = byId[h.id]
        byId[h.id] = if (prev == null) {
            h
        } else {
            val primary = if (h.time > prev.time) h else prev
            val secondary = if (primary === h) prev else h
            val mergedSnapshot = primary.snapshot ?: secondary.snapshot
            val mergedLocalImages = when {
                primary.localImages.isNotEmpty() -> primary.localImages
                secondary.localImages.isNotEmpty() -> secondary.localImages
                mergedSnapshot != null -> mergedSnapshot.pics.map(::historyImageFileName)
                else -> emptyList()
            }
            primary.copy(
                mid = primary.mid.ifBlank { secondary.mid },
                text = primary.text.ifBlank { secondary.text },
                user = primary.user.ifBlank { secondary.user },
                html = primary.html.ifBlank { secondary.html },
                snapshot = mergedSnapshot,
                localImages = mergedLocalImages,
                deleted = primary.deleted || secondary.deleted,
            )
        }
    }
    return byId.values.sortedByDescending { it.time }.take(limit)
}

internal fun mergeBackupFavorites(
    existing: List<Status>,
    incoming: List<Status>,
    limit: Int = MaxBackupFavoritesLimit,
): List<Status> {
    if (limit <= 0) return emptyList()
    val byId = LinkedHashMap<String, Status>()
    for (s in existing) {
        if (s.id.isBlank() || byId.containsKey(s.id)) continue
        byId[s.id] = if (s.favorited) s else s.copy(favorited = true)
        if (byId.size >= limit) return byId.values.toList()
    }
    for (s in incoming) {
        if (s.id.isBlank() || byId.containsKey(s.id)) continue
        byId[s.id] = if (s.favorited) s else s.copy(favorited = true)
        if (byId.size >= limit) return byId.values.toList()
    }
    return byId.values.toList()
}

internal fun mergeBackupFollowTags(
    existing: Map<String, FollowTag>,
    incoming: Map<String, FollowTag>,
): Map<String, FollowTag> {
    val out = LinkedHashMap<String, FollowTag>(existing.size + incoming.size)
    out.putAll(existing)
    incoming.forEach { (uid, tag) ->
        if (uid.isNotBlank()) out[uid] = tag
    }
    return out
}

internal fun createLocalBackup(
    settings: Settings,
    store: Store,
    appVersion: String,
    nowMs: Long = currentTimeMillis(),
): LocalBackupBundle = LocalBackupBundle(
    version = LocalBackupSchemaVersion,
    exportedAt = nowMs,
    appVersion = appVersion,
    settings = settings.exportBackup(),
    searchHistory = settings.searchHistory.toList(),
    drafts = store.drafts(),
    history = store.history(),
    favorites = store.favorites(),
    followTags = store.followTags(),
)

internal fun applyLocalBackup(
    bundle: LocalBackupBundle,
    settings: Settings,
    store: Store,
    repo: Repo,
): LocalBackupImportResult {
    var settingsRestored = false
    bundle.settings?.let {
        settings.applyBackup(it)
        settingsRestored = true
    }
    val searchCount = bundle.searchHistory?.let { incoming ->
        val merged = mergeBackupSearchHistory(settings.searchHistory.toList(), incoming)
        settings.replaceSearchHistory(merged)
        merged.size
    } ?: 0
    val draftCount = bundle.drafts?.let { store.mergeDrafts(it) } ?: 0
    val historyCount = bundle.history?.let { store.mergeHistory(it) } ?: 0
    val favoriteCount = bundle.favorites?.let { incoming ->
        val count = store.mergeFavorites(incoming)
        repo.reloadLocalFavorites()
        count
    } ?: 0
    val followTagCount = bundle.followTags?.let { incoming ->
        val count = store.mergeFollowTags(incoming)
        FollowTags.attach(store)
        count
    } ?: 0

    return LocalBackupImportResult(
        settingsRestored = settingsRestored,
        searchHistoryCount = searchCount,
        draftCount = draftCount,
        historyCount = historyCount,
        favoriteCount = favoriteCount,
        followTagCount = followTagCount,
    )
}

private fun encodeSettingsBackup(s: SettingsBackup): JSONObject = JSONObject().apply {
    s.darkMode?.let { put("darkMode", it) }
    s.pureBlackMode?.let { put("pureBlackMode", it) }
    s.fontScale?.let { put("fontScale", it.toDouble()) }
    s.accentColor?.let { put("accentColor", it) }
    s.meIconStyleKey?.let { put("meIconStyleKey", it) }
    s.blurEffects?.let { put("blurEffects", it) }
    s.allowLandscape?.let { put("allowLandscape", it) }
    s.foldableMode?.let { put("foldableMode", it) }
    s.landscapeLayoutModeKey?.let { put("landscapeLayoutModeKey", it) }
    s.landscapeFeedColumns?.let { put("landscapeFeedColumns", it) }
    s.wideBottomBarAlwaysCentered?.let { put("wideBottomBarAlwaysCentered", it) }
    s.waterfallSinglePaneOtherTabs?.let { put("waterfallSinglePaneOtherTabs", it) }
    s.pinchZoomEnabled?.let { put("pinchZoomEnabled", it) }
    s.pinchCardReflowEnabled?.let { put("pinchCardReflowEnabled", it) }
    s.pinchStepModeCode?.let { put("pinchStepModeCode", it) }
    s.pinchZoomSensitivity?.let { put("pinchZoomSensitivity", it) }
    s.animationSpeedKey?.let { put("animationSpeedKey", it) }
    s.searchPanelAnimationKey?.let { put("searchPanelAnimationKey", it) }
    s.predictiveBack?.let { put("predictiveBack", it) }
    s.predictiveBackCardFling?.let { put("predictiveBackCardFling", it) }
    s.predictiveBackImageFling?.let { put("predictiveBackImageFling", it) }
    s.predictiveBackBlur?.let { put("predictiveBackBlur", it) }
    s.predictiveBackScrim?.let { put("predictiveBackScrim", it) }
    s.predictiveBackBackdropStyleKey?.let { put("predictiveBackBackdropStyleKey", it) }
    s.autoHideFloatingBars?.let { put("autoHideFloatingBars", it) }
    s.feedTabTapToTopAndReturn?.let { put("feedTabTapToTopAndReturn", it) }
    s.feedTabTapActionKey?.let { put("feedTabTapActionKey", it) }
    s.bottomLeftActionKey?.let { put("bottomLeftActionKey", it) }
    s.bottomBarOrderKeys?.let { keys ->
        put("bottomBarOrderKeys", JSONArray().apply { keys.forEach { put(it) } })
    }
    s.alwaysShowBottomEndBall?.let { put("alwaysShowBottomEndBall", it) }
    s.profileBottomLeftSearch?.let { put("profileBottomLeftSearch", it) }
    s.showHomeBottomLeftBall?.let { put("showHomeBottomLeftBall", it) }
    s.showMessagesBottomLeftBall?.let { put("showMessagesBottomLeftBall", it) }
    s.anywhereEnabled?.let { put("anywhereEnabled", it) }
    s.anywhereRulesJson?.let { put("anywhereRulesJson", it) }
    s.feedLeftTabKey?.let { put("feedLeftTabKey", it) }
    s.feedCenterTabKey?.let { put("feedCenterTabKey", it) }
    s.feedRightTabKey?.let { put("feedRightTabKey", it) }
    s.centerMenuItemKeys?.let { keys ->
        put("centerMenuItemKeys", JSONArray().apply { keys.forEach(::put) })
    }
    s.collapseFollowGroups?.let { put("collapseFollowGroups", it) }
    s.autoRefreshOnLaunch?.let { put("autoRefreshOnLaunch", it) }
    s.showFeedRefreshCountBanner?.let { put("showFeedRefreshCountBanner", it) }
    s.autoRefreshOnGroupSwitch?.let { put("autoRefreshOnGroupSwitch", it) }
    s.showFeedCenterArrow?.let { put("showFeedCenterArrow", it) }
    s.minimalTopBar?.let { put("minimalTopBar", it) }
    s.feedTopBarStyleKey?.let { put("feedTopBarStyleKey", it) }
    s.feedTopBarAvatar?.let { put("feedTopBarAvatar", it) }
    s.hotBoardKeys?.let { keys ->
        val arr = JSONArray()
        keys.forEach(arr::put)
        put("hotBoardKeys", arr)
    }
    s.addVerticalHotBoards?.let { put("addVerticalHotBoards", it) }
    s.searchAutoFocus?.let { put("searchAutoFocus", it) }
    s.searchHistoryEnabled?.let { put("searchHistoryEnabled", it) }
    s.foldSearchHistory?.let { put("foldSearchHistory", it) }
    s.showHotDetail?.let { put("showHotDetail", it) }
    s.showHotBadge?.let { put("showHotBadge", it) }
    s.reverseBrowse?.let { put("reverseBrowse", it) }
    s.filterSeenRecommend?.let { put("filterSeenRecommend", it) }
    s.showFollowFeedPromotedTop?.let { put("showFollowFeedPromotedTop", it) }
    s.publishSuperTopicEnabled?.let { put("publishSuperTopicEnabled", it) }
    s.publishDeviceModeKey?.let { put("publishDeviceModeKey", it) }
    s.publishDevicePresetKey?.let { put("publishDevicePresetKey", it) }
    s.publishDeviceCustomValue?.let { put("publishDeviceCustomValue", it) }
    s.recommendSeenRetentionDays?.let { put("recommendSeenRetentionDays", it) }
    s.feedCardFrame?.let { put("feedCardFrame", it) }
    s.detailCardFrame?.let { put("detailCardFrame", it) }
    s.foldLongText?.let { put("foldLongText", it) }
    s.hideRepostPreview?.let { put("hideRepostPreview", it) }
    s.statusLongPressMoreMenu?.let { put("statusLongPressMoreMenu", it) }
    s.linkLongPressCopy?.let { put("linkLongPressCopy", it) }
    s.hiddenStatusMoreMenuKeys?.let { keys ->
        put("hiddenStatusMoreMenuKeys", JSONArray().apply { keys.forEach(::put) })
    }
    s.statusMoreMenuOrderKeys?.let { keys ->
        put("statusMoreMenuOrderKeys", JSONArray().apply { keys.forEach(::put) })
    }
    s.hiddenProfileMoreMenuKeys?.let { keys ->
        put("hiddenProfileMoreMenuKeys", JSONArray().apply { keys.forEach(::put) })
    }
    s.profileMoreMenuOrderKeys?.let { keys ->
        put("profileMoreMenuOrderKeys", JSONArray().apply { keys.forEach(::put) })
    }
    s.showVipLevel?.let { put("showVipLevel", it) }
    s.showFanLevel?.let { put("showFanLevel", it) }
    s.showVerifiedBadge?.let { put("showVerifiedBadge", it) }
    s.showGenderBadge?.let { put("showGenderBadge", it) }
    s.confirmLike?.let { put("confirmLike", it) }
    s.autoPromptFollowGroup?.let { put("autoPromptFollowGroup", it) }
    s.mergeTimeCommentReplies?.let { put("mergeTimeCommentReplies", it) }
    s.commentButtonOpensComposer?.let { put("commentButtonOpensComposer", it) }
    s.inAppBrowser?.let { put("inAppBrowser", it) }
    s.messagesShowNotifications?.let { put("messagesShowNotifications", it) }
    s.messagesAggregatePage?.let { put("messagesAggregatePage", it) }
    s.autoRefreshOnMessagesSwitch?.let { put("autoRefreshOnMessagesSwitch", it) }
    s.foregroundUnreadPolling?.let { put("foregroundUnreadPolling", it) }
    s.unreadForegroundIntervalSec?.let { put("unreadForegroundIntervalSec", it) }
    s.chatUnreadPromptThreshold?.let { put("chatUnreadPromptThreshold", it) }
    s.backgroundNotifications?.let { put("backgroundNotifications", it) }
    s.notifyOnScreenOn?.let { put("notifyOnScreenOn", it) }
    s.backgroundKeepAlive?.let { put("backgroundKeepAlive", it) }
    s.notifyComment?.let { put("notifyComment", it) }
    s.notifyMention?.let { put("notifyMention", it) }
    s.notifyLike?.let { put("notifyLike", it) }
    s.notifyDm?.let { put("notifyDm", it) }
    s.specialFollowNotifyModeKey?.let { put("specialFollowNotifyModeKey", it) }
    s.quickSwitchAccount?.let { put("quickSwitchAccount", it) }
    s.profileTabAvatar?.let { put("profileTabAvatar", it) }
    s.profileShowStatuses?.let { put("profileShowStatuses", it) }
    s.profileHeaderStyleKey?.let { put("profileHeaderStyleKey", it) }
    s.selfProfileHeaderStyleKey?.let { put("selfProfileHeaderStyleKey", it) }
    s.showSelfEditProfileButton?.let { put("showSelfEditProfileButton", it) }
    s.profileCoverCarousel?.let { put("profileCoverCarousel", it) }
    s.profileFoldSearchToMore?.let { put("profileFoldSearchToMore", it) }
    s.profileFoldFilterToMore?.let { put("profileFoldFilterToMore", it) }
    s.profileTopBarAvatarCapsule?.let { put("profileTopBarAvatarCapsule", it) }
    s.profileMediaGroupByTime?.let { put("profileMediaGroupByTime", it) }
    s.profileMediaWaterfallAggregate?.let { put("profileMediaWaterfallAggregate", it) }
    s.imageBrowseQualityKey?.let { put("imageBrowseQualityKey", it) }
    s.noImageMode?.let { put("noImageMode", it) }
    s.retweetImageCompact?.let { put("retweetImageCompact", it) }
    s.singleImageSquareCrop?.let { put("singleImageSquareCrop", it) }
    s.overNineImageDisplayModeKey?.let { put("overNineImageDisplayModeKey", it) }
    s.livePhotoAutoPlay?.let { put("livePhotoAutoPlay", it) }
    s.livePhotoSound?.let { put("livePhotoSound", it) }
    s.videoDefaultQualityKey?.let { put("videoDefaultQualityKey", it) }
    s.feedVideoSeamlessHandoff?.let { put("feedVideoSeamlessHandoff", it) }
    s.feedVideoApplyDefaultQuality?.let { put("feedVideoApplyDefaultQuality", it) }
    s.videoAutoFloatOnBack?.let { put("videoAutoFloatOnBack", it) }
    s.videoAutoCloseOnComplete?.let { put("videoAutoCloseOnComplete", it) }
    s.videoCompleteActionKey?.let { put("videoCompleteActionKey", it) }
    s.videoCenterSwipeActions?.let { put("videoCenterSwipeActions", it) }
    s.videoDisableDoubleTapSeek?.let { put("videoDisableDoubleTapSeek", it) }
    s.videoHideSeekButtons?.let { put("videoHideSeekButtons", it) }
    s.videoDisableAutoRotate?.let { put("videoDisableAutoRotate", it) }
    s.videoRotateControlsOnLandscape?.let { put("videoRotateControlsOnLandscape", it) }
    s.videoGestureHaptic?.let { put("videoGestureHaptic", it) }
    s.mediaTopBarHideByDefault?.let { put("mediaTopBarHideByDefault", it) }
    s.localMode?.let { put("localMode", it) }
    s.localFollowUid?.let { put("localFollowUid", it) }
    s.nearbyCustom?.let { put("nearbyCustom", it) }
    s.nearbyPlaceName?.let { put("nearbyPlaceName", it) }
    s.nearbyPlaceLat?.let { put("nearbyPlaceLat", it.toDouble()) }
    s.nearbyPlaceLon?.let { put("nearbyPlaceLon", it.toDouble()) }
    s.autoCheckUpdate?.let { put("autoCheckUpdate", it) }
    s.acceptPrerelease?.let { put("acceptPrerelease", it) }
    s.inAppUpdate?.let { put("inAppUpdate", it) }
}

private fun decodeSettingsBackup(o: JSONObject): SettingsBackup {
    fun optIntOrNull(key: String): Int? =
        if (o.has(key) && !o.isNull(key)) o.optInt(key) else null

    fun optBoolOrNull(key: String): Boolean? =
        if (o.has(key) && !o.isNull(key)) o.optBoolean(key) else null

    fun optFloatOrNull(key: String): Float? {
        if (!o.has(key) || o.isNull(key)) return null
        val d = o.optDouble(key, Double.NaN)
        return if (d.isFinite()) d.toFloat() else null
    }

    fun optStrOrNull(key: String): String? =
        if (o.has(key) && !o.isNull(key)) o.str(key) else null

    fun optStringListOrNull(key: String): List<String>? =
        if (o.has(key) && !o.isNull(key)) {
            o.optJSONArray(key)?.let { arr ->
                buildList<String>(arr.length()) {
                    for (i in 0 until arr.length()) {
                        val v = arr.optString(i).takeIf { arr.opt(i) != JSONObject.NULL }?.trim().orEmpty()
                        if (v.isNotEmpty()) add(v)
                    }
                }
            }
        } else {
            null
        }

    val hotBoardKeys = optStringListOrNull("hotBoardKeys")
    val bottomBarOrderKeys = optStringListOrNull("bottomBarOrderKeys")

    return SettingsBackup(
        darkMode = optIntOrNull("darkMode"),
        pureBlackMode = optBoolOrNull("pureBlackMode"),
        fontScale = optFloatOrNull("fontScale"),
        accentColor = optIntOrNull("accentColor"),
        meIconStyleKey = optStrOrNull("meIconStyleKey"),
        blurEffects = optBoolOrNull("blurEffects"),
        allowLandscape = optBoolOrNull("allowLandscape"),
        foldableMode = optBoolOrNull("foldableMode"),
        landscapeLayoutModeKey = optStrOrNull("landscapeLayoutModeKey"),
        landscapeFeedColumns = optIntOrNull("landscapeFeedColumns"),
        wideBottomBarAlwaysCentered = optBoolOrNull("wideBottomBarAlwaysCentered"),
        waterfallSinglePaneOtherTabs = optBoolOrNull("waterfallSinglePaneOtherTabs"),
        pinchZoomEnabled = optBoolOrNull("pinchZoomEnabled"),
        pinchCardReflowEnabled = optBoolOrNull("pinchCardReflowEnabled"),
        pinchStepModeCode = optIntOrNull("pinchStepModeCode"),
        pinchZoomSensitivity = optIntOrNull("pinchZoomSensitivity"),
        animationSpeedKey = optStrOrNull("animationSpeedKey"),
        searchPanelAnimationKey = optStrOrNull("searchPanelAnimationKey"),
        predictiveBack = optBoolOrNull("predictiveBack"),
        predictiveBackCardFling = optBoolOrNull("predictiveBackCardFling"),
        predictiveBackImageFling = optBoolOrNull("predictiveBackImageFling"),
        predictiveBackBlur = optBoolOrNull("predictiveBackBlur"),
        predictiveBackScrim = optBoolOrNull("predictiveBackScrim"),
        predictiveBackBackdropStyleKey = optStrOrNull("predictiveBackBackdropStyleKey"),
        autoHideFloatingBars = optBoolOrNull("autoHideFloatingBars"),
        feedTabTapToTopAndReturn = optBoolOrNull("feedTabTapToTopAndReturn"),
        feedTabTapActionKey = optStrOrNull("feedTabTapActionKey"),
        bottomLeftActionKey = optStrOrNull("bottomLeftActionKey"),
        bottomBarOrderKeys = bottomBarOrderKeys,
        alwaysShowBottomEndBall = optBoolOrNull("alwaysShowBottomEndBall"),
        profileBottomLeftSearch = optBoolOrNull("profileBottomLeftSearch"),
        showHomeBottomLeftBall = optBoolOrNull("showHomeBottomLeftBall"),
        showMessagesBottomLeftBall = optBoolOrNull("showMessagesBottomLeftBall"),
        anywhereEnabled = optBoolOrNull("anywhereEnabled"),
        anywhereRulesJson = optStrOrNull("anywhereRulesJson"),
        feedLeftTabKey = optStrOrNull("feedLeftTabKey"),
        feedCenterTabKey = optStrOrNull("feedCenterTabKey"),
        feedRightTabKey = optStrOrNull("feedRightTabKey"),
        centerMenuItemKeys = optStringListOrNull("centerMenuItemKeys"),
        collapseFollowGroups = optBoolOrNull("collapseFollowGroups"),
        autoRefreshOnLaunch = optBoolOrNull("autoRefreshOnLaunch"),
        showFeedRefreshCountBanner = optBoolOrNull("showFeedRefreshCountBanner"),
        autoRefreshOnGroupSwitch = optBoolOrNull("autoRefreshOnGroupSwitch"),
        showFeedCenterArrow = optBoolOrNull("showFeedCenterArrow"),
        minimalTopBar = optBoolOrNull("minimalTopBar"),
        feedTopBarStyleKey = optStrOrNull("feedTopBarStyleKey"),
        feedTopBarAvatar = optBoolOrNull("feedTopBarAvatar"),
        hotBoardKeys = hotBoardKeys,
        addVerticalHotBoards = optBoolOrNull("addVerticalHotBoards"),
        searchAutoFocus = optBoolOrNull("searchAutoFocus"),
        searchHistoryEnabled = optBoolOrNull("searchHistoryEnabled"),
        foldSearchHistory = optBoolOrNull("foldSearchHistory"),
        showHotDetail = optBoolOrNull("showHotDetail"),
        showHotBadge = optBoolOrNull("showHotBadge"),
        reverseBrowse = optBoolOrNull("reverseBrowse"),
        filterSeenRecommend = optBoolOrNull("filterSeenRecommend"),
        showFollowFeedPromotedTop = optBoolOrNull("showFollowFeedPromotedTop"),
        publishSuperTopicEnabled = optBoolOrNull("publishSuperTopicEnabled"),
        publishDeviceModeKey = optStrOrNull("publishDeviceModeKey"),
        publishDevicePresetKey = optStrOrNull("publishDevicePresetKey"),
        publishDeviceCustomValue = optStrOrNull("publishDeviceCustomValue"),
        recommendSeenRetentionDays = optIntOrNull("recommendSeenRetentionDays"),
        feedCardFrame = optBoolOrNull("feedCardFrame"),
        detailCardFrame = optBoolOrNull("detailCardFrame"),
        foldLongText = optBoolOrNull("foldLongText"),
        hideRepostPreview = optBoolOrNull("hideRepostPreview"),
        statusLongPressMoreMenu = optBoolOrNull("statusLongPressMoreMenu"),
        linkLongPressCopy = optBoolOrNull("linkLongPressCopy"),
        hiddenStatusMoreMenuKeys = optStringListOrNull("hiddenStatusMoreMenuKeys"),
        statusMoreMenuOrderKeys = optStringListOrNull("statusMoreMenuOrderKeys"),
        hiddenProfileMoreMenuKeys = optStringListOrNull("hiddenProfileMoreMenuKeys"),
        profileMoreMenuOrderKeys = optStringListOrNull("profileMoreMenuOrderKeys"),
        showVipLevel = optBoolOrNull("showVipLevel"),
        showFanLevel = optBoolOrNull("showFanLevel"),
        showVerifiedBadge = optBoolOrNull("showVerifiedBadge"),
        showGenderBadge = optBoolOrNull("showGenderBadge"),
        confirmLike = optBoolOrNull("confirmLike"),
        autoPromptFollowGroup = optBoolOrNull("autoPromptFollowGroup"),
        mergeTimeCommentReplies = optBoolOrNull("mergeTimeCommentReplies"),
        commentButtonOpensComposer = optBoolOrNull("commentButtonOpensComposer"),
        inAppBrowser = optBoolOrNull("inAppBrowser"),
        messagesShowNotifications = optBoolOrNull("messagesShowNotifications"),
        messagesAggregatePage = optBoolOrNull("messagesAggregatePage"),
        autoRefreshOnMessagesSwitch = optBoolOrNull("autoRefreshOnMessagesSwitch"),
        foregroundUnreadPolling = optBoolOrNull("foregroundUnreadPolling"),
        unreadForegroundIntervalSec = optIntOrNull("unreadForegroundIntervalSec"),
        chatUnreadPromptThreshold = optIntOrNull("chatUnreadPromptThreshold"),
        backgroundNotifications = optBoolOrNull("backgroundNotifications"),
        notifyOnScreenOn = optBoolOrNull("notifyOnScreenOn"),
        backgroundKeepAlive = optBoolOrNull("backgroundKeepAlive"),
        notifyComment = optBoolOrNull("notifyComment"),
        notifyMention = optBoolOrNull("notifyMention"),
        notifyLike = optBoolOrNull("notifyLike"),
        notifyDm = optBoolOrNull("notifyDm"),
        specialFollowNotifyModeKey = optStrOrNull("specialFollowNotifyModeKey"),
        quickSwitchAccount = optBoolOrNull("quickSwitchAccount"),
        profileTabAvatar = optBoolOrNull("profileTabAvatar"),
        profileShowStatuses = optBoolOrNull("profileShowStatuses"),
        profileHeaderStyleKey = optStrOrNull("profileHeaderStyleKey"),
        selfProfileHeaderStyleKey = optStrOrNull("selfProfileHeaderStyleKey"),
        showSelfEditProfileButton = optBoolOrNull("showSelfEditProfileButton"),
        profileCoverCarousel = optBoolOrNull("profileCoverCarousel"),
        profileFoldSearchToMore = optBoolOrNull("profileFoldSearchToMore"),
        profileFoldFilterToMore = optBoolOrNull("profileFoldFilterToMore"),
        profileTopBarAvatarCapsule = optBoolOrNull("profileTopBarAvatarCapsule"),
        profileMediaGroupByTime = optBoolOrNull("profileMediaGroupByTime"),
        profileMediaWaterfallAggregate = optBoolOrNull("profileMediaWaterfallAggregate"),
        imageBrowseQualityKey = optStrOrNull("imageBrowseQualityKey"),
        noImageMode = optBoolOrNull("noImageMode"),
        retweetImageCompact = optBoolOrNull("retweetImageCompact"),
        singleImageSquareCrop = optBoolOrNull("singleImageSquareCrop"),
        overNineImageDisplayModeKey = optStrOrNull("overNineImageDisplayModeKey"),
        livePhotoAutoPlay = optBoolOrNull("livePhotoAutoPlay"),
        livePhotoSound = optBoolOrNull("livePhotoSound"),
        videoDefaultQualityKey = optStrOrNull("videoDefaultQualityKey"),
        feedVideoSeamlessHandoff = optBoolOrNull("feedVideoSeamlessHandoff"),
        feedVideoApplyDefaultQuality = optBoolOrNull("feedVideoApplyDefaultQuality"),
        videoAutoFloatOnBack = optBoolOrNull("videoAutoFloatOnBack"),
        videoAutoCloseOnComplete = optBoolOrNull("videoAutoCloseOnComplete"),
        videoCompleteActionKey = optStrOrNull("videoCompleteActionKey"),
        videoCenterSwipeActions = optBoolOrNull("videoCenterSwipeActions"),
        videoDisableDoubleTapSeek = optBoolOrNull("videoDisableDoubleTapSeek"),
        videoHideSeekButtons = optBoolOrNull("videoHideSeekButtons"),
        videoDisableAutoRotate = optBoolOrNull("videoDisableAutoRotate"),
        videoRotateControlsOnLandscape = optBoolOrNull("videoRotateControlsOnLandscape"),
        videoGestureHaptic = optBoolOrNull("videoGestureHaptic"),
        mediaTopBarHideByDefault = optBoolOrNull("mediaTopBarHideByDefault"),
        localMode = optBoolOrNull("localMode"),
        localFollowUid = optStrOrNull("localFollowUid"),
        nearbyCustom = optBoolOrNull("nearbyCustom"),
        nearbyPlaceName = optStrOrNull("nearbyPlaceName"),
        nearbyPlaceLat = optFloatOrNull("nearbyPlaceLat"),
        nearbyPlaceLon = optFloatOrNull("nearbyPlaceLon"),
        autoCheckUpdate = optBoolOrNull("autoCheckUpdate"),
        acceptPrerelease = optBoolOrNull("acceptPrerelease"),
        inAppUpdate = optBoolOrNull("inAppUpdate"),
    )
}
