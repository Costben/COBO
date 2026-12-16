package com.cobo.app.ui

import com.cobo.app.data.LandscapeLayoutMode
import com.cobo.app.data.MaxLandscapeFeedColumns
import com.cobo.app.data.MinLandscapeFeedColumns
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.SettingsBackup
import com.cobo.app.data.decodeLocalBackupJson
import com.cobo.app.data.encodeLocalBackupJson
import com.cobo.app.data.LocalBackupBundle
import com.cobo.app.data.LocalBackupSchemaVersion
import com.cobo.app.platform.PlatformOrientation
import com.cobo.app.screen.SettingsGroup
import com.cobo.app.screen.SettingsSubPage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LandscapeLayoutTest {

    @Test
    fun landscapeLayoutModeParsesKnownAndUnknownKeys() {
        assertEquals(LandscapeLayoutMode.Waterfall, LandscapeLayoutMode.fromKey(null))
        assertEquals(LandscapeLayoutMode.Waterfall, LandscapeLayoutMode.fromKey("unknown"))
        assertEquals(LandscapeLayoutMode.Waterfall, LandscapeLayoutMode.fromKey("waterfall"))
        assertEquals(LandscapeLayoutMode.DualPane, LandscapeLayoutMode.fromKey("dual_pane"))
    }

    @Test
    fun layoutResolversRespectModeAndOrientation() {
        assertEquals(MinLandscapeFeedColumns, resolveWaterfallColumns(0))
        assertEquals(3, resolveWaterfallColumns(3))
        assertEquals(MaxLandscapeFeedColumns, resolveWaterfallColumns(99))

        assertTrue(shouldUseWaterfallFeed(isLandscape = true, mode = LandscapeLayoutMode.Waterfall))
        assertFalse(shouldUseWaterfallFeed(isLandscape = false, mode = LandscapeLayoutMode.Waterfall))
        assertFalse(shouldUseWaterfallFeed(isLandscape = true, mode = LandscapeLayoutMode.DualPane))

        assertTrue(shouldUseDualPane(isWide = true, mode = LandscapeLayoutMode.DualPane))
        assertFalse(shouldUseDualPane(isWide = false, mode = LandscapeLayoutMode.DualPane))
        assertFalse(shouldUseDualPane(isWide = true, mode = LandscapeLayoutMode.Waterfall))

        assertTrue(
            shouldSplitDetailScreen(
                isLandscape = true,
                inDetailPane = false,
                mode = LandscapeLayoutMode.Waterfall,
            ),
        )
        assertFalse(
            shouldSplitDetailScreen(
                isLandscape = true,
                inDetailPane = true,
                mode = LandscapeLayoutMode.Waterfall,
            ),
        )
        assertFalse(
            shouldSplitDetailScreen(
                isLandscape = false,
                inDetailPane = false,
                mode = LandscapeLayoutMode.Waterfall,
            ),
        )
        assertFalse(
            shouldSplitDetailScreen(
                isLandscape = true,
                inDetailPane = false,
                mode = LandscapeLayoutMode.DualPane,
            ),
        )
    }

    @Test
    fun dualPaneOnlyHonoursModeOnWeiboPage() {
        // 微博页（下标 0）由用户选择的横屏布局模式决定。
        assertFalse(resolveDualPane(isWide = true, mode = LandscapeLayoutMode.Waterfall, mainTab = WeiboMainTabIndex))
        assertTrue(resolveDualPane(isWide = true, mode = LandscapeLayoutMode.DualPane, mainTab = WeiboMainTabIndex))

        // 「消息」「我」页无论选哪种模式都保持双栏。
        assertTrue(resolveDualPane(isWide = true, mode = LandscapeLayoutMode.Waterfall, mainTab = 1))
        assertTrue(resolveDualPane(isWide = true, mode = LandscapeLayoutMode.Waterfall, mainTab = 2))

        // 竖屏窄屏永远是单栏。
        assertFalse(resolveDualPane(isWide = false, mode = LandscapeLayoutMode.DualPane, mainTab = 1))
        assertFalse(resolveDualPane(isWide = false, mode = LandscapeLayoutMode.DualPane, mainTab = WeiboMainTabIndex))
    }

    @Test
    fun backupRoundTripsLandscapeLayoutSettings() {
        val bundle = LocalBackupBundle(
            version = LocalBackupSchemaVersion,
            exportedAt = 1_795_660_000_000L,
            appVersion = "1.2.10-pre",
            settings = SettingsBackup(
                foldableMode = true,
                landscapeLayoutModeKey = LandscapeLayoutMode.DualPane.key,
                landscapeFeedColumns = 4,
            ),
        )
        val decoded = decodeLocalBackupJson(encodeLocalBackupJson(bundle))
        assertEquals(true, decoded.settings?.foldableMode)
        assertEquals(LandscapeLayoutMode.DualPane.key, decoded.settings?.landscapeLayoutModeKey)
        assertEquals(4, decoded.settings?.landscapeFeedColumns)
    }

    // C1: 宽屏布局与折叠屏模式在窄屏外屏禁用横屏、展开大屏恢复宽屏显示。
    @Test
    fun foldableModeLocksPortraitOnOuterScreenAndAllowsWideWhenUnfolded() {
        assertEquals(
            PlatformOrientation.Portrait,
            resolveAppOrientation(allowLandscape = false, foldableMode = false, isLargeDisplay = true),
        )
        assertEquals(
            PlatformOrientation.Portrait,
            resolveAppOrientation(allowLandscape = true, foldableMode = true, isLargeDisplay = false),
        )
        assertEquals(
            PlatformOrientation.Unspecified,
            resolveAppOrientation(allowLandscape = true, foldableMode = true, isLargeDisplay = true),
        )
        assertEquals(
            PlatformOrientation.Unspecified,
            resolveAppOrientation(allowLandscape = true, foldableMode = false, isLargeDisplay = false),
        )

        assertFalse(resolveEffectiveWide(844f, allowLandscape = false, foldableMode = false, isLargeDisplay = true))
        assertFalse(resolveEffectiveWide(844f, allowLandscape = true, foldableMode = true, isLargeDisplay = false))
        assertTrue(resolveEffectiveWide(710f, allowLandscape = true, foldableMode = true, isLargeDisplay = true))
        assertTrue(resolveEffectiveWide(844f, allowLandscape = true, foldableMode = false, isLargeDisplay = false))
        assertFalse(resolveEffectiveWide(390f, allowLandscape = true, foldableMode = false, isLargeDisplay = false))
    }

    @Test
    fun navStateUsesPaneOnlyWhenDualPaneWideIsEnabled() {
        val nav = NavState(initialRoute = Route.Main, initialTab = 0)

        // 瀑布流模式下 wide = false，点击微博直接进入全屏详情页（不进右侧分栏）。
        nav.wide = false
        nav.push(Route.Detail("100", "100"))
        assertNull(nav.paneEntry)
        assertEquals(2, nav.stack.size)

        nav.pop()
        assertEquals(1, nav.stack.size)

        // 双栏模式下 wide = true，点击微博进入右侧分栏并可切换/关闭。
        nav.wide = true
        val firstDetail = Route.Detail("200", "200")
        nav.push(firstDetail)
        assertEquals(firstDetail, nav.paneEntry?.route)

        val secondDetail = Route.Detail("300", "300")
        nav.push(secondDetail)
        assertEquals(secondDetail, nav.paneEntry?.route)

        nav.dismissPane()
        assertNull(nav.paneEntry)
        assertSame(Route.Main, nav.current)
    }

    @Test
    fun dualPaneHostsAllSecondaryPagesAndNestsRightPaneNavigation() {
        val nav = NavState(initialRoute = Route.Main, initialTab = 2).apply { wide = true }
        val mainNav = nav.mainPaneHost()

        // 左侧「我」选择设置分组、我的微博/收藏/赞过时，均在右侧分栏展示，并由左侧点选相互替换。
        val settingsDisplay = Route.SettingsDetail(SettingsGroup.Display)
        mainNav.push(settingsDisplay)
        assertEquals(settingsDisplay, nav.paneEntry?.route)
        assertEquals(1, nav.paneEntries.size)
        assertEquals(2, nav.stack.size)

        // 右侧内部继续点进设置子页时，只在右侧分栏内部压栈，不退出双栏。
        val subPage = Route.SettingsSubDetail(SettingsSubPage.AppearanceLayout)
        nav.push(subPage)
        assertEquals(subPage, nav.paneEntry?.route)
        assertEquals(listOf(settingsDisplay, subPage), nav.paneEntries.map { it.route })
        assertEquals(3, nav.firstFullscreenIndex)

        // 返回一步回到设置分组页，仍保持在右侧分栏。
        nav.pop()
        assertEquals(settingsDisplay, nav.paneEntry?.route)
        assertEquals(1, nav.paneEntries.size)

        // 从左侧切换「我的收藏」「我赞过的」「我的微博」，整体替换右侧页面栈。
        mainNav.push(Route.Favorites)
        assertEquals(listOf<Route>(Route.Favorites), nav.paneEntries.map { it.route })

        mainNav.push(Route.MyLikes)
        assertEquals(listOf<Route>(Route.MyLikes), nav.paneEntries.map { it.route })

        mainNav.push(Route.Profile("12345"))
        assertEquals(listOf<Route>(Route.Profile("12345")), nav.paneEntries.map { it.route })

        // 右侧内继续打开一条微博并点开大图：大图作为全屏覆盖层叠在上方，底层双栏不受影响。
        val post = Route.Detail("900", "900")
        nav.push(post)
        assertEquals(2, nav.paneEntries.size)

        nav.push(Route.Images(emptyList(), 0))
        assertEquals(3, nav.firstFullscreenIndex)
        assertEquals(2, nav.paneEntries.size)
        assertTrue(nav.current is Route.Images)

        nav.pop()
        assertEquals(post, nav.paneEntry?.route)
        assertEquals(post, nav.current)

        // 消息页打开会话、通知，同样在右侧分栏中展示；切底栏调用 dismissPane 时清空整条右侧栈。
        val chat = Route.Chat(uid = "42", name = "Test")
        mainNav.push(chat)
        assertEquals(listOf<Route>(chat), nav.paneEntries.map { it.route })

        mainNav.push(Route.Notifications(NotificationTab.Comment))
        assertEquals(
            listOf<Route>(Route.Notifications(NotificationTab.Comment)),
            nav.paneEntries.map { it.route },
        )

        nav.dismissPane()
        assertTrue(nav.paneEntries.isEmpty())
        assertNull(nav.paneEntry)
        assertSame(Route.Main, nav.current)
    }

    // C1, C2: 双栏单边滚动时仅冻结对侧静止的顶层分栏；双侧同时滚动或处于转场态时不触发。
    @Test
    fun dualPaneFreezeTargetsOppositeIdlePaneOnly() {
        // 左侧滚动 -> 冻结右侧顶层，不冻结左侧本身与右侧下层。
        assertTrue(
            shouldFreezeDualPane(
                inPane = true,
                isRightPaneEntry = true,
                isTop = true,
                animating = false,
                exiting = false,
                previewing = false,
                leftScrolling = true,
                rightScrolling = false,
            ),
        )
        assertFalse(
            shouldFreezeDualPane(
                inPane = true,
                isRightPaneEntry = true,
                isTop = false,
                animating = false,
                exiting = false,
                previewing = false,
                leftScrolling = true,
                rightScrolling = false,
            ),
        )
        assertFalse(
            shouldFreezeDualPane(
                inPane = true,
                isRightPaneEntry = false,
                isTop = true,
                animating = false,
                exiting = false,
                previewing = false,
                leftScrolling = true,
                rightScrolling = false,
            ),
        )

        // 右侧滚动 -> 冻结左侧，不冻结右侧。
        assertTrue(
            shouldFreezeDualPane(
                inPane = true,
                isRightPaneEntry = false,
                isTop = false,
                animating = false,
                exiting = false,
                previewing = false,
                leftScrolling = false,
                rightScrolling = true,
            ),
        )
        assertFalse(
            shouldFreezeDualPane(
                inPane = true,
                isRightPaneEntry = true,
                isTop = true,
                animating = false,
                exiting = false,
                previewing = false,
                leftScrolling = false,
                rightScrolling = true,
            ),
        )

        // 两侧同时滚动、非双栏、或正在进退场/侧滑动画时均不冻结。
        assertFalse(
            shouldFreezeDualPane(
                inPane = true,
                isRightPaneEntry = false,
                isTop = false,
                animating = false,
                exiting = false,
                previewing = false,
                leftScrolling = true,
                rightScrolling = true,
            ),
        )
        assertFalse(
            shouldFreezeDualPane(
                inPane = false,
                isRightPaneEntry = false,
                isTop = true,
                animating = false,
                exiting = false,
                previewing = false,
                leftScrolling = false,
                rightScrolling = true,
            ),
        )
        assertFalse(
            shouldFreezeDualPane(
                inPane = true,
                isRightPaneEntry = true,
                isTop = true,
                animating = true,
                exiting = false,
                previewing = false,
                leftScrolling = true,
                rightScrolling = false,
            ),
        )
        // 右侧换页动画期间且左侧静止时冻结左侧；触碰抑制后当帧解除冻结。
        assertTrue(
            shouldFreezeDualPane(
                inPane = true,
                isRightPaneEntry = false,
                isTop = true,
                animating = false,
                exiting = false,
                previewing = false,
                leftScrolling = false,
                rightScrolling = false,
                rightPaneAnimating = true,
            ),
        )
        assertFalse(
            shouldFreezeDualPane(
                inPane = true,
                isRightPaneEntry = true,
                isTop = true,
                animating = false,
                exiting = false,
                previewing = false,
                leftScrolling = true,
                rightScrolling = false,
                suppressFreeze = true,
            ),
        )
    }
}
