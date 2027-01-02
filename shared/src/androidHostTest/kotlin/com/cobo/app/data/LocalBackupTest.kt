package com.cobo.app.data

import com.cobo.app.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class LocalBackupTest {

    @Test
    fun encodeAndDecodeRoundTripsAllSectionsWithoutCredentials() {
        val status = Status(
            id = "5001234567",
            mid = "5001234567",
            textHtml = "收藏一条测试微博",
            createdAt = "Thu Nov 26 10:00:00 +0800 2026",
            source = "COBO",
            user = User(id = "1001", name = "Tester", avatar = "https://example.com/a.jpg"),
            favorited = true,
        )
        val settings = SettingsBackup(
            darkMode = 2,
            fontScale = 1.15f,
            accentColor = 0xFF1A73E8.toInt(),
            meIconStyleKey = MeIconStyle.Accent.key,
            blurEffects = false,
            allowLandscape = false,
            landscapeLayoutModeKey = LandscapeLayoutMode.DualPane.key,
            landscapeFeedColumns = 3,
            wideBottomBarAlwaysCentered = true,
            waterfallSinglePaneOtherTabs = true,
            pinchZoomEnabled = true,
            pinchCardReflowEnabled = false,
            pinchStepModeCode = PinchStepMode.Continuous.code,
            pinchZoomSensitivity = 95,
            animationSpeedKey = AnimationSpeed.Fast.key,
            searchPanelAnimationKey = SearchPanelAnimation.Vertical.key,
            predictiveBack = true,
            predictiveBackCardFling = true,
            predictiveBackImageFling = true,
            predictiveBackBlur = true,
            predictiveBackScrim = false,
            predictiveBackBackdropStyleKey = PredictiveBackBackdropStyle.Blur.key,
            autoHideFloatingBars = true,
            feedTabTapToTopAndReturn = true,
            feedTabTapActionKey = FeedTabTapAction.SingleTapRefresh.key,
            bottomLeftActionKey = BottomLeftAction.Favorites.key,
            alwaysShowBottomEndBall = true,
            profileBottomLeftSearch = true,
            showHomeBottomLeftBall = false,
            showMessagesBottomLeftBall = false,
            feedLeftTabKey = FeedTabItem.Recommend.key,
            feedCenterTabKey = FeedTabItem.Follow.key,
            feedRightTabKey = FeedTabItem.None.key,
            centerMenuItemKeys = listOf(FeedTabItem.Follow.key, FeedTabItem.Recommend.key),
            collapseFollowGroups = false,
            autoRefreshOnLaunch = true,
            showFeedRefreshCountBanner = true,
            autoRefreshOnGroupSwitch = true,
            showFeedCenterArrow = false,
            minimalTopBar = true,
            feedTopBarStyleKey = FeedTopBarStyle.MinimalTiny.key,
            feedTopBarAvatar = true,
            hotBoardKeys = listOf(
                HotBoard.Realtime.filterType,
                HotBoardTab.Vertical("movie").storageKey,
                HotBoard.Life.filterType,
            ),
            addVerticalHotBoards = true,
            searchAutoFocus = false,
            searchHistoryEnabled = false,
            foldSearchHistory = true,
            showHotDetail = false,
            showHotBadge = false,
            reverseBrowse = true,
            feedCardFrame = false,
            detailCardFrame = false,
            foldLongText = false,
            statusLongPressMoreMenu = false,
            linkLongPressCopy = false,
            hiddenStatusMoreMenuKeys = listOf(StatusMoreMenuItem.Report.key),
            statusMoreMenuOrderKeys = listOf(StatusMoreMenuItem.CopyLink.key, StatusMoreMenuItem.ShareCard.key),
            hiddenProfileMoreMenuKeys = listOf(ProfileMoreMenuItem.QrCode.key, ProfileMoreMenuItem.CopyDiagLog.key),
            profileMoreMenuOrderKeys = listOf(ProfileMoreMenuItem.CopyLink.key, ProfileMoreMenuItem.SpecialFollow.key),
            showVipLevel = false,
            showFanLevel = false,
            showVerifiedBadge = false,
            confirmLike = true,
            autoPromptFollowGroup = true,
            mergeTimeCommentReplies = false,
            commentButtonOpensComposer = true,
            publishSuperTopicEnabled = true,
            publishDeviceModeKey = PublishDeviceMode.Custom.key,
            publishDevicePresetKey = "oneplus_13",
            publishDeviceCustomValue = "Xiaomi-25010PN30C__weibo__16.12.2__android__android15",
            inAppBrowser = false,
            foregroundUnreadPolling = true,
            unreadForegroundIntervalSec = 60,
            chatUnreadPromptThreshold = 10,
            backgroundNotifications = true,
            notifyOnScreenOn = false,
            backgroundKeepAlive = true,
            notifyComment = true,
            notifyMention = false,
            notifyLike = true,
            notifyDm = true,
            messagesShowNotifications = true,
            quickSwitchAccount = false,
            profileTabAvatar = false,
            profileShowStatuses = true,
            profileCoverCarousel = false,
            profileFoldSearchToMore = true,
            profileFoldFilterToMore = true,
            profileTopBarAvatarCapsule = true,
            profileMediaGroupByTime = true,
            imageBrowseQualityKey = ImageBrowseQuality.Original.key,
            noImageMode = true,
            livePhotoAutoPlay = false,
            livePhotoSound = false,
            videoDefaultQualityKey = VideoDefaultQuality.High.key,
            videoAutoFloatOnBack = true,
            videoAutoCloseOnComplete = false,
            videoCompleteActionKey = VideoCompleteAction.Loop.key,
            videoCenterSwipeActions = false,
            videoDisableDoubleTapSeek = true,
            videoHideSeekButtons = true,
            videoDisableAutoRotate = true,
            videoRotateControlsOnLandscape = true,
            videoGestureHaptic = false,
            mediaTopBarHideByDefault = true,
            localMode = true,
            localFollowUid = "1001",
            nearbyCustom = true,
            nearbyPlaceName = "成都",
            nearbyPlaceLat = 30.67f,
            nearbyPlaceLon = 104.06f,
            autoCheckUpdate = false,
            acceptPrerelease = false,
            inAppUpdate = true,
        )
        val bundle = LocalBackupBundle(
            version = LocalBackupSchemaVersion,
            exportedAt = 1_795_660_000_000L,
            appVersion = "1.2.9-pre",
            settings = settings,
            searchHistory = listOf("Android", "Compose"),
            drafts = listOf(Draft("草稿内容", 1_795_650_000_000L)),
            history = listOf(HistoryItem("5001234567", "5001234567", "测试历史", "Tester", 1_795_655_000_000L, "<p>测试历史</p>")),
            favorites = listOf(status),
            followTags = mapOf("1001" to FollowTag.Special, "1002" to FollowTag.Local),
        )

        val json = encodeLocalBackupJson(bundle)
        val root = JSONObject(json)
        assertEquals(LocalBackupFormatId, root.getString("format"))
        listOf("cookie", "cookies", "gsid", "accessToken", "validator", "accounts", "session").forEach { forbidden ->
            assertFalse("Backup JSON must not expose $forbidden", root.has(forbidden))
            assertFalse("Backup settings must not expose $forbidden", root.getJSONObject("settings").has(forbidden))
        }

        val decoded = decodeLocalBackupJson(json)
        assertEquals(bundle.exportedAt, decoded.exportedAt)
        assertEquals(bundle.appVersion, decoded.appVersion)
        assertEquals(settings, decoded.settings)
        assertEquals(bundle.searchHistory, decoded.searchHistory)
        assertEquals(bundle.drafts, decoded.drafts)
        assertEquals(bundle.history, decoded.history)
        assertEquals(1, decoded.favorites?.size)
        assertEquals("5001234567", decoded.favorites?.first()?.id)
        assertTrue(decoded.favorites?.first()?.favorited == true)
        assertEquals(bundle.followTags, decoded.followTags)

        val summaryText = formatBackupSummary(decoded.summary())
        assertTrue(summaryText.contains("偏好设置"))
        assertTrue(summaryText.contains("1 条收藏"))
        assertFalse(summaryText.contains('\u00B7'))
    }

    @Test
    fun decodePreservesEmptyHotBoardsAndPartialSettings() {
        val raw = """
            {
              "format": "$LocalBackupFormatId",
              "version": 1,
              "exportedAt": 1000,
              "appVersion": "1.2.9-pre",
              "settings": {
                "darkMode": 2,
                "hotBoardKeys": []
              }
            }
        """.trimIndent()
        val decoded = decodeLocalBackupJson(raw)
        assertEquals(2, decoded.settings?.darkMode)
        assertEquals(emptyList<String>(), decoded.settings?.hotBoardKeys)
        assertNull(decoded.settings?.blurEffects)
        assertNull(decoded.settings?.chatUnreadPromptThreshold)
        assertNull(decoded.settings?.showFeedRefreshCountBanner)
        assertNull(decoded.settings?.showHomeBottomLeftBall)
        assertNull(decoded.settings?.showMessagesBottomLeftBall)
        assertNull(decoded.settings?.predictiveBackBackdropStyleKey)
        assertNull(decoded.settings?.linkLongPressCopy)
        assertNull(decoded.favorites)
    }

    @Test
    fun decodeRejectsInvalidJsonWrongFormatOrUnsupportedVersion() {
        for (bad in listOf(
            "not json",
            """{"format": "other-app", "version": 1}""",
            """{"format": "$LocalBackupFormatId", "version": 99}""",
            """{"format": "$LocalBackupFormatId", "version": 0}""",
        )) {
            try {
                decodeLocalBackupJson(bad)
                fail("Expected IllegalArgumentException for: $bad")
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    @Test
    fun mergeHelpersDeduplicateAndRespectLimits() {
        val mergedSearch = mergeBackupSearchHistory(
            existing = listOf("Compose", "Kotlin"),
            incoming = listOf("Kotlin", "COBO", "Android"),
            limit = 3,
        )
        assertEquals(listOf("Compose", "Kotlin", "COBO"), mergedSearch)

        val mergedDrafts = mergeBackupDrafts(
            existing = listOf(Draft("同一条草稿", 100L), Draft("本地草稿", 200L)),
            incoming = listOf(Draft("同一条草稿", 300L), Draft("导入草稿", 150L)),
            limit = 50,
        )
        assertEquals(
            listOf(Draft("同一条草稿", 300L), Draft("本地草稿", 200L), Draft("导入草稿", 150L)),
            mergedDrafts,
        )

        val mergedHistory = mergeBackupHistory(
            existing = listOf(HistoryItem("1", "1", "old", "u", 100L)),
            incoming = listOf(HistoryItem("1", "1", "newer", "u", 500L), HistoryItem("2", "2", "second", "u", 300L)),
            limit = 100,
        )
        assertEquals(listOf("1", "2"), mergedHistory.map { it.id })
        assertEquals("newer", mergedHistory.first().text)

        val favA = Status(id = "10", mid = "10", textHtml = "a", createdAt = "", source = "", user = null, favorited = false)
        val favB = Status(id = "20", mid = "20", textHtml = "b", createdAt = "", source = "", user = null, favorited = true)
        val mergedFavs = mergeBackupFavorites(existing = listOf(favA), incoming = listOf(favA, favB), limit = 500)
        assertEquals(listOf("10", "20"), mergedFavs.map { it.id })
        assertTrue(mergedFavs.all { it.favorited })

        val mergedTags = mergeBackupFollowTags(
            existing = mapOf("1" to FollowTag.Local, "2" to FollowTag.Special),
            incoming = mapOf("2" to FollowTag.Secret, "3" to FollowTag.Local),
        )
        assertEquals(
            mapOf("1" to FollowTag.Local, "2" to FollowTag.Secret, "3" to FollowTag.Local),
            mergedTags,
        )
    }

    @Test
    fun defaultBackupFileNameUsesExpectedPattern() {
        val name = defaultBackupFileName(1_795_660_000_000L)
        assertTrue("Unexpected backup filename: $name", name.matches(Regex("""cobo-backup-\d{8}-\d{4}\.json""")))
    }

    @Test
    fun feedRefreshCountBannerDefaultsFalseAndRoundTripsViaSettingsBackup() {
        val prefs = com.cobo.app.platform.PlatformPrefs("app")
        prefs.edit().remove("show_feed_refresh_count_banner").apply()
        try {
            val settings = Settings()
            assertFalse(settings.showFeedRefreshCountBanner)

            settings.applyShowFeedRefreshCountBanner(true)
            assertTrue(settings.showFeedRefreshCountBanner)

            val encoded = encodeLocalBackupJson(
                LocalBackupBundle(
                    version = LocalBackupSchemaVersion,
                    exportedAt = 1_795_660_000_000L,
                    appVersion = "1.2.10-pre",
                    settings = settings.exportBackup(),
                ),
            )
            val decoded = decodeLocalBackupJson(encoded)
            assertEquals(true, decoded.settings?.showFeedRefreshCountBanner)

            settings.applyShowFeedRefreshCountBanner(false)
            assertFalse(settings.showFeedRefreshCountBanner)

            settings.applyBackup(decoded.settings!!)
            assertTrue(settings.showFeedRefreshCountBanner)
        } finally {
            prefs.edit().remove("show_feed_refresh_count_banner").apply()
        }
    }

    @Test
    fun linkLongPressCopyDefaultsTrueAndRoundTripsViaSettingsBackup() {
        val prefs = com.cobo.app.platform.PlatformPrefs("app")
        prefs.edit().remove("link_long_press_copy").apply()
        try {
            val settings = Settings()
            assertTrue(settings.linkLongPressCopy)

            settings.applyLinkLongPressCopy(false)
            assertFalse(settings.linkLongPressCopy)

            val encoded = encodeLocalBackupJson(
                LocalBackupBundle(
                    version = LocalBackupSchemaVersion,
                    exportedAt = 1_795_660_000_000L,
                    appVersion = "1.2.10-pre",
                    settings = settings.exportBackup(),
                ),
            )
            val decoded = decodeLocalBackupJson(encoded)
            assertEquals(false, decoded.settings?.linkLongPressCopy)

            settings.applyLinkLongPressCopy(true)
            assertTrue(settings.linkLongPressCopy)

            settings.applyBackup(decoded.settings!!)
            assertFalse(settings.linkLongPressCopy)
        } finally {
            prefs.edit().remove("link_long_press_copy").apply()
        }
    }

    @Test
    fun commentButtonOpensComposerDefaultsFalseAndRoundTripsViaSettingsBackup() {
        val prefs = com.cobo.app.platform.PlatformPrefs("app")
        prefs.edit().remove("comment_button_opens_composer").apply()
        try {
            val settings = Settings()
            assertFalse(settings.commentButtonOpensComposer)

            settings.applyCommentButtonOpensComposer(true)
            assertTrue(settings.commentButtonOpensComposer)

            val encoded = encodeLocalBackupJson(
                LocalBackupBundle(
                    version = LocalBackupSchemaVersion,
                    exportedAt = 1_795_660_000_000L,
                    appVersion = "1.4.8",
                    settings = settings.exportBackup(),
                ),
            )
            val decoded = decodeLocalBackupJson(encoded)
            assertEquals(true, decoded.settings?.commentButtonOpensComposer)

            settings.applyCommentButtonOpensComposer(false)
            assertFalse(settings.commentButtonOpensComposer)

            settings.applyBackup(decoded.settings!!)
            assertTrue(settings.commentButtonOpensComposer)
        } finally {
            prefs.edit().remove("comment_button_opens_composer").apply()
        }
    }

    // C27: 打开时默认隐藏顶栏必须默认关闭，支持备份往返且重置媒体顶栏时恢复关闭。
    @Test
    fun mediaTopBarHideByDefaultDefaultsFalseAndRoundTripsAndResets() {
        val prefs = com.cobo.app.platform.PlatformPrefs("app")
        prefs.edit().remove("media_top_bar_hide_by_default").apply()
        try {
            val settings = Settings()
            assertFalse(settings.mediaTopBarHideByDefault)

            settings.applyMediaTopBarHideByDefault(true)
            assertTrue(settings.mediaTopBarHideByDefault)

            val encoded = encodeLocalBackupJson(
                LocalBackupBundle(
                    version = LocalBackupSchemaVersion,
                    exportedAt = 1_795_660_000_000L,
                    appVersion = "1.2.10-pre",
                    settings = settings.exportBackup(),
                ),
            )
            val decoded = decodeLocalBackupJson(encoded)
            assertEquals(true, decoded.settings?.mediaTopBarHideByDefault)

            settings.resetMediaTopBarSettings()
            assertFalse(settings.mediaTopBarHideByDefault)

            settings.applyBackup(decoded.settings!!)
            assertTrue(settings.mediaTopBarHideByDefault)
        } finally {
            prefs.edit()
                .remove("media_top_bar_hide_by_default")
                .remove("video_top_bar_buttons")
                .remove("image_top_bar_buttons")
                .remove("image_top_bar_show_counter")
                .apply()
        }
    }

    @Test
    fun bottomLeftActionDefaultsRefreshAndRoundTripsLegacyAndNewKeysViaSettingsBackup() {
        val prefs = com.cobo.app.platform.PlatformPrefs("app")
        prefs.edit().remove("bottom_left_action").apply()
        try {
            val settings = Settings()
            assertEquals(BottomLeftAction.Refresh, settings.bottomLeftAction)

            listOf(
                BottomLeftAction.HotSearch,
                BottomLeftAction.Anywhere,
                BottomLeftAction.Favorites,
                BottomLeftAction.SettingsSearch,
            ).forEach { expected ->
                settings.applyBottomLeftAction(expected)
                assertEquals(expected, settings.bottomLeftAction)
                assertEquals(expected, Settings().bottomLeftAction)

                val encoded = encodeLocalBackupJson(
                    LocalBackupBundle(
                        version = LocalBackupSchemaVersion,
                        exportedAt = 1_795_660_000_000L,
                        appVersion = "1.4.9",
                        settings = settings.exportBackup(),
                    ),
                )
                val decoded = decodeLocalBackupJson(encoded)
                assertEquals(expected.key, decoded.settings?.bottomLeftActionKey)

                settings.applyBottomLeftAction(BottomLeftAction.Refresh)
                settings.applyBackup(decoded.settings!!)
                assertEquals(expected, settings.bottomLeftAction)
            }

            // 备份包含未知 key 时不得覆盖现有合法配置
            settings.applyBottomLeftAction(BottomLeftAction.ReadLater)
            settings.applyBackup(SettingsBackup(bottomLeftActionKey = "unknown_future_action"))
            assertEquals(BottomLeftAction.ReadLater, settings.bottomLeftAction)
        } finally {
            prefs.edit().remove("bottom_left_action").apply()
        }
    }
}
