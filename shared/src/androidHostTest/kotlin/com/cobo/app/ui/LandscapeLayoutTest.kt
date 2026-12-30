package com.cobo.app.ui

import com.cobo.app.data.LandscapeLayoutMode
import com.cobo.app.data.MaxLandscapeFeedColumns
import com.cobo.app.data.MinLandscapeFeedColumns
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.PinchReflowStyle
import com.cobo.app.data.PinchStepMode
import com.cobo.app.data.SettingsBackup
import com.cobo.app.data.decodeLocalBackupJson
import com.cobo.app.data.encodeLocalBackupJson
import com.cobo.app.data.LocalBackupBundle
import com.cobo.app.data.LocalBackupSchemaVersion
import androidx.compose.ui.unit.dp
import com.cobo.app.platform.DuoWindowGeometry
import com.cobo.app.platform.PlatformOrientation
import com.cobo.app.platform.ReservedRectDp
import com.cobo.app.platform.SafeAreaInsetsDp
import com.cobo.app.platform.VerticalBarEdge
import com.cobo.app.platform.parseReservedRects
import com.cobo.app.platform.resolveActiveDivisionGap
import com.cobo.app.platform.resolveEffectiveVerticalBarEdge
import com.cobo.app.platform.resolveExpandedInlineHeader
import com.cobo.app.platform.resolveVerticalRailCenterOffsetX
import com.cobo.app.platform.resolveVerticalRailTopOffset
import com.cobo.app.platform.scopedToHorizontalPane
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

        // 「消息」「我」页默认保持双栏；开启「瀑布流模式消息与我单栏显示」后仅瀑布流模式切回单栏。
        assertTrue(resolveDualPane(isWide = true, mode = LandscapeLayoutMode.Waterfall, mainTab = 1))
        assertTrue(resolveDualPane(isWide = true, mode = LandscapeLayoutMode.Waterfall, mainTab = 2))
        assertFalse(
            resolveDualPane(
                isWide = true,
                mode = LandscapeLayoutMode.Waterfall,
                mainTab = 1,
                waterfallSinglePaneOtherTabs = true,
            ),
        )
        assertFalse(
            resolveDualPane(
                isWide = true,
                mode = LandscapeLayoutMode.Waterfall,
                mainTab = 2,
                waterfallSinglePaneOtherTabs = true,
            ),
        )
        assertTrue(
            resolveDualPane(
                isWide = true,
                mode = LandscapeLayoutMode.DualPane,
                mainTab = 1,
                waterfallSinglePaneOtherTabs = true,
            ),
        )
        assertTrue(
            resolveDualPane(
                isWide = true,
                mode = LandscapeLayoutMode.DualPane,
                mainTab = 2,
                waterfallSinglePaneOtherTabs = true,
            ),
        )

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

    @Test
    fun switchingFromDualPaneTabToSinglePaneWaterfallClearsRightPaneImmediately() {
        val nav = NavState(initialRoute = Route.Main, initialTab = 2).apply { wide = true }
        val settings = Route.Settings
        val appearance = Route.SettingsSubDetail(SettingsSubPage.AppearanceLayout)
        nav.push(settings)
        nav.push(appearance)
        assertEquals(listOf<Route>(settings, appearance), nav.paneEntries.map { it.route })

        // 瀑布流模式下切到「微博」单栏前必须立刻清掉旧分栏页，避免 wide 变 false 后被全屏最大化。
        nav.clearPaneOnTabSwitch(
            targetTab = WeiboMainTabIndex,
            mode = LandscapeLayoutMode.Waterfall,
            waterfallSinglePaneOtherTabs = false,
        )
        nav.wide = false
        assertTrue(nav.paneEntries.isEmpty())
        assertSame(Route.Main, nav.current)
        assertEquals(listOf<Route>(Route.Main), nav.stack.map { it.route })

        // 若目标页签仍为双栏，则交由 dismissPane 走常规退场动画，不在切换前硬删。
        val navDual = NavState(initialRoute = Route.Main, initialTab = 2).apply { wide = true }
        navDual.push(settings)
        navDual.clearPaneOnTabSwitch(
            targetTab = 1,
            mode = LandscapeLayoutMode.Waterfall,
            waterfallSinglePaneOtherTabs = false,
        )
        assertEquals(listOf<Route>(settings), navDual.paneEntries.map { it.route })
    }

    // C1: 瀑布流切到消息/我当帧 SideEffect 尚未同步 nav.wide 时，双栏根节点仍不得回落 index 0 叠画第二份全宽 MainShell。
    @Test
    fun firstFullscreenIndexForDualPaneIgnoresStaleWideFlag() {
        val nav = NavState(initialRoute = Route.Main, initialTab = 0).apply { wide = false }
        assertEquals(0, nav.firstFullscreenIndex)
        assertEquals(1, nav.firstFullscreenIndexFor(dualPane = true))
        assertEquals(0, nav.firstFullscreenIndexFor(dualPane = false))

        nav.push(Route.Settings)
        assertEquals(2, nav.firstFullscreenIndexFor(dualPane = true))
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

    // C1: iPhone Duo 折叠态（竖屏右侧垂直系统栏 84pt）在根节点避让侧边安全区；正常竖屏与横屏不触发。
    @Test
    fun portraitSideBarSafePaddingTriggersOnlyForAsymmetricPortrait() {
        assertEquals(0f to 84f, resolvePortraitSideBarSafePadding(isLandscape = false, safeLeftDp = 0f, safeRightDp = 84f))
        assertEquals(84f to 0f, resolvePortraitSideBarSafePadding(isLandscape = false, safeLeftDp = 84f, safeRightDp = 0f))
        assertEquals(0f to 0f, resolvePortraitSideBarSafePadding(isLandscape = false, safeLeftDp = 0f, safeRightDp = 0f))
        assertEquals(0f to 0f, resolvePortraitSideBarSafePadding(isLandscape = false, safeLeftDp = 59f, safeRightDp = 59f))
        assertEquals(0f to 0f, resolvePortraitSideBarSafePadding(isLandscape = true, safeLeftDp = 0f, safeRightDp = 84f))
    }

    // C1: 解析 iOS reservedRegions 编码字符串，忽略非法或非正面积矩形。
    @Test
    fun parseReservedRectsHandlesValidAndInvalidEntries() {
        assertTrue(parseReservedRects("").isEmpty())
        assertTrue(parseReservedRects("   ").isEmpty())
        val parsed = parseReservedRects("549,27,642,65,1;10,20,10,50,1;320,0,348,951,0;bad;1,2,3")
        assertEquals(2, parsed.size)
        assertEquals(ReservedRectDp(549.dp, 27.dp, 642.dp, 65.dp, true), parsed[0])
        assertEquals(ReservedRectDp(320.dp, 0.dp, 348.dp, 951.dp, false), parsed[1])
    }

    // C1: 垂直系统栏仅在竖屏且左右安全区不对称时生效，常规 iPhone/iPad/横屏恒为 None。
    @Test
    fun effectiveVerticalBarEdgeIsolatesRegularDevicesAndLandscape() {
        // Folded iPhone Duo trailing
        assertEquals(
            VerticalBarEdge.Trailing,
            resolveEffectiveVerticalBarEdge(
                isLandscape = false,
                geometry = DuoWindowGeometry(
                    safeArea = SafeAreaInsetsDp(left = 0.dp, top = 0.dp, right = 84.dp, bottom = 34.dp),
                    verticalBarEdge = VerticalBarEdge.Trailing,
                ),
            ),
        )
        // Folded iPhone Duo leading (RTL or flipped)
        assertEquals(
            VerticalBarEdge.Leading,
            resolveEffectiveVerticalBarEdge(
                isLandscape = false,
                geometry = DuoWindowGeometry(
                    safeArea = SafeAreaInsetsDp(left = 84.dp, top = 0.dp, right = 0.dp, bottom = 34.dp),
                    verticalBarEdge = VerticalBarEdge.Leading,
                ),
            ),
        )
        // Fallback when trait says None but safeArea is asymmetric portrait
        assertEquals(
            VerticalBarEdge.Trailing,
            resolveEffectiveVerticalBarEdge(
                isLandscape = false,
                geometry = DuoWindowGeometry(
                    safeArea = SafeAreaInsetsDp(left = 0.dp, top = 0.dp, right = 84.dp, bottom = 34.dp),
                    verticalBarEdge = VerticalBarEdge.None,
                ),
            ),
        )
        // Regular iPhone portrait
        assertEquals(
            VerticalBarEdge.None,
            resolveEffectiveVerticalBarEdge(
                isLandscape = false,
                geometry = DuoWindowGeometry(
                    safeArea = SafeAreaInsetsDp(left = 0.dp, top = 62.dp, right = 0.dp, bottom = 34.dp),
                    verticalBarEdge = VerticalBarEdge.None,
                ),
            ),
        )
        // iPad portrait
        assertEquals(
            VerticalBarEdge.None,
            resolveEffectiveVerticalBarEdge(
                isLandscape = false,
                geometry = DuoWindowGeometry(
                    safeArea = SafeAreaInsetsDp(left = 0.dp, top = 24.dp, right = 0.dp, bottom = 20.dp),
                    verticalBarEdge = VerticalBarEdge.None,
                ),
            ),
        )
        // Regular iPhone landscape (symmetric side insets, verticalBarEdge = None)
        assertEquals(
            VerticalBarEdge.None,
            resolveEffectiveVerticalBarEdge(
                isLandscape = true,
                geometry = DuoWindowGeometry(
                    safeArea = SafeAreaInsetsDp(left = 62.dp, top = 0.dp, right = 62.dp, bottom = 21.dp),
                    verticalBarEdge = VerticalBarEdge.None,
                ),
            ),
        )
        // Expanded iPhone Duo landscape (asymmetric 84pt vertical bar + trait Trailing)
        assertEquals(
            VerticalBarEdge.Trailing,
            resolveEffectiveVerticalBarEdge(
                isLandscape = true,
                geometry = DuoWindowGeometry(
                    safeArea = SafeAreaInsetsDp(left = 0.dp, top = 0.dp, right = 84.dp, bottom = 21.dp),
                    verticalBarEdge = VerticalBarEdge.Trailing,
                ),
            ),
        )
    }

    // C1: 展开态内联顶栏仅在竖屏且顶部存在单侧角落遮挡区时生效，不误伤居中灵动岛 iPhone 或 iPad。
    @Test
    fun expandedInlineHeaderMatchesOnlyCornerOcclusionOnTallTopInset() {
        // Expanded iPhone Duo: 669pt wide, top=82, top-right status ring occlusion
        val expanded = resolveExpandedInlineHeader(
            isLandscape = false,
            windowWidthDp = 669f,
            geometry = DuoWindowGeometry(
                safeArea = SafeAreaInsetsDp(top = 82.dp, bottom = 34.dp),
                occlusions = listOf(ReservedRectDp(549.dp, 27.dp, 642.dp, 65.dp, active = true)),
            ),
        )
        assertEquals(44.dp, expanded?.rowHeight)
        assertEquals(0.dp, expanded?.leftClearance)
        assertEquals((669f - 549f + 12f).dp, expanded?.rightClearance)

        // Regular iPhone: centered Dynamic Island, top=62
        assertNull(
            resolveExpandedInlineHeader(
                isLandscape = false,
                windowWidthDp = 402f,
                geometry = DuoWindowGeometry(
                    safeArea = SafeAreaInsetsDp(top = 62.dp, bottom = 34.dp),
                    occlusions = listOf(ReservedRectDp(138.dp, 14.dp, 264.dp, 51.dp, active = true)),
                ),
            ),
        )
        // Regular iPhone even if safeArea.top were >= 68: centered Dynamic Island is still rejected
        assertNull(
            resolveExpandedInlineHeader(
                isLandscape = false,
                windowWidthDp = 402f,
                geometry = DuoWindowGeometry(
                    safeArea = SafeAreaInsetsDp(top = 74.dp, bottom = 34.dp),
                    occlusions = listOf(ReservedRectDp(138.dp, 14.dp, 264.dp, 51.dp, active = true)),
                ),
            ),
        )
        // iPad: top=24, no corner occlusion
        assertNull(
            resolveExpandedInlineHeader(
                isLandscape = false,
                windowWidthDp = 834f,
                geometry = DuoWindowGeometry(
                    safeArea = SafeAreaInsetsDp(top = 24.dp, bottom = 20.dp),
                ),
            ),
        )
        // Landscape expanded Duo: returns null
        assertNull(
            resolveExpandedInlineHeader(
                isLandscape = true,
                windowWidthDp = 951f,
                geometry = DuoWindowGeometry(
                    safeArea = SafeAreaInsetsDp(top = 82.dp, bottom = 21.dp),
                    occlusions = listOf(ReservedRectDp(820.dp, 24.dp, 920.dp, 64.dp, active = true)),
                ),
            ),
        )
    }

    // C1: 仅活跃且位于屏幕中央区域的竖向折痕触发分栏/瀑布流对齐避让。
    @Test
    fun activeDivisionGapIgnoresInactiveAndEdgeDivisions() {
        assertEquals(
            320f to 349f,
            resolveActiveDivisionGap(
                windowWidthDp = 669f,
                geometry = DuoWindowGeometry(
                    divisions = listOf(ReservedRectDp(320.dp, 0.dp, 349.dp, 951.dp, active = true)),
                ),
            ),
        )
        assertNull(
            resolveActiveDivisionGap(
                windowWidthDp = 669f,
                geometry = DuoWindowGeometry(
                    divisions = listOf(ReservedRectDp(320.dp, 0.dp, 349.dp, 951.dp, active = false)),
                ),
            ),
        )
        assertNull(
            resolveActiveDivisionGap(
                windowWidthDp = 669f,
                geometry = DuoWindowGeometry(
                    divisions = listOf(ReservedRectDp(20.dp, 0.dp, 40.dp, 951.dp, active = true)),
                ),
            ),
        )
    }

    // C1: 垂直栏顶部避让跟随侧边活跃遮挡区底边（扣除系统透明留白以对齐按钮 10dp 间距），无遮挡时使用安全默认偏移。
    @Test
    fun verticalRailTopOffsetFollowsSideOcclusionOrFallsBack() {
        assertEquals(
            160.dp,
            resolveVerticalRailTopOffset(
                edge = VerticalBarEdge.Trailing,
                windowWidthDp = 466f,
                geometry = DuoWindowGeometry(),
            ),
        )
        assertEquals(
            108.dp,
            resolveVerticalRailTopOffset(
                edge = VerticalBarEdge.Trailing,
                windowWidthDp = 951f,
                geometry = DuoWindowGeometry(),
            ),
        )
        assertEquals(
            118.dp,
            resolveVerticalRailTopOffset(
                edge = VerticalBarEdge.Trailing,
                windowWidthDp = 466f,
                geometry = DuoWindowGeometry(
                    occlusions = listOf(ReservedRectDp(392.dp, 18.dp, 456.dp, 132.dp, active = true)),
                ),
            ),
        )
        assertEquals(
            116.dp,
            resolveVerticalRailTopOffset(
                edge = VerticalBarEdge.Leading,
                windowWidthDp = 466f,
                geometry = DuoWindowGeometry(
                    occlusions = listOf(ReservedRectDp(10.dp, 18.dp, 74.dp, 130.dp, active = true)),
                ),
            ),
        )
    }

    // C1: 垂直栏水平中线对齐侧边窄遮挡（相机/三合一信号环），而非死板居中在 84pt 栏宽里。
    @Test
    fun verticalRailCenterOffsetAlignsToInnerStatusOcclusion() {
        val duoTrailing = DuoWindowGeometry(
            safeArea = SafeAreaInsetsDp(right = 84.dp, bottom = 34.dp),
            verticalBarEdge = VerticalBarEdge.Trailing,
            occlusions = listOf(
                ReservedRectDp(399.67f.dp, 29.33f.dp, 436.67f.dp, 66.33f.dp, active = true),
                ReservedRectDp(382.dp, 0.dp, 466.dp, 174.dp, active = true),
            ),
        )
        val trailingOffset = resolveVerticalRailCenterOffsetX(
            edge = VerticalBarEdge.Trailing,
            windowWidthDp = 466f,
            railWidthDp = 84f,
            geometry = duoTrailing,
        )
        assertEquals((-5.83f).dp.value, trailingOffset.value, 0.02f)

        val duoLeading = DuoWindowGeometry(
            safeArea = SafeAreaInsetsDp(left = 84.dp, bottom = 34.dp),
            verticalBarEdge = VerticalBarEdge.Leading,
            occlusions = listOf(
                ReservedRectDp(29.33f.dp, 29.33f.dp, 66.33f.dp, 66.33f.dp, active = true),
                ReservedRectDp(0.dp, 0.dp, 84.dp, 174.dp, active = true),
            ),
        )
        val leadingOffset = resolveVerticalRailCenterOffsetX(
            edge = VerticalBarEdge.Leading,
            windowWidthDp = 466f,
            railWidthDp = 84f,
            geometry = duoLeading,
        )
        assertEquals(5.83f.dp.value, leadingOffset.value, 0.02f)

        // Without narrow inner punch-hole occlusion on 84pt rail (expanded Duo), align to 48pt from outer edge (-6dp).
        assertEquals(
            (-6f).dp.value,
            resolveVerticalRailCenterOffsetX(
                edge = VerticalBarEdge.Trailing,
                windowWidthDp = 951f,
                railWidthDp = 84f,
                geometry = DuoWindowGeometry(
                    occlusions = listOf(ReservedRectDp(867.dp, 0.dp, 951.dp, 118.dp, active = true)),
                ),
            ).value,
            0.02f,
        )
    }

    // C1: 双栏展开态仅将角落状态环留白应用到与遮挡重叠的分栏，避免左栏按钮被误挤到标题旁。
    @Test
    fun expandedInlineHeaderScopesClearanceToHorizontalPane() {
        val rightRing = resolveExpandedInlineHeader(
            isLandscape = false,
            windowWidthDp = 669f,
            geometry = DuoWindowGeometry(
                safeArea = SafeAreaInsetsDp(top = 82.dp, bottom = 34.dp),
                occlusions = listOf(ReservedRectDp(549.dp, 27.dp, 642.dp, 65.dp, active = true)),
            ),
        )!!
        val leftPane = rightRing.scopedToHorizontalPane(windowWidthDp = 669f, paneStartDp = 0f, paneEndDp = 280f)
        assertEquals(0.dp, leftPane.leftClearance)
        assertEquals(0.dp, leftPane.rightClearance)
        val rightPane = rightRing.scopedToHorizontalPane(windowWidthDp = 669f, paneStartDp = 280f, paneEndDp = 669f)
        assertEquals(0.dp, rightPane.leftClearance)
        assertEquals(132.dp, rightPane.rightClearance)

        val leftRing = resolveExpandedInlineHeader(
            isLandscape = false,
            windowWidthDp = 669f,
            geometry = DuoWindowGeometry(
                safeArea = SafeAreaInsetsDp(top = 82.dp, bottom = 34.dp),
                occlusions = listOf(ReservedRectDp(27.dp, 27.dp, 120.dp, 65.dp, active = true)),
            ),
        )!!
        val mirroredLeft = leftRing.scopedToHorizontalPane(windowWidthDp = 669f, paneStartDp = 0f, paneEndDp = 280f)
        assertEquals(132.dp, mirroredLeft.leftClearance)
        assertEquals(0.dp, mirroredLeft.rightClearance)
        val mirroredRight = leftRing.scopedToHorizontalPane(windowWidthDp = 669f, paneStartDp = 280f, paneEndDp = 669f)
        assertEquals(0.dp, mirroredRight.leftClearance)
        assertEquals(0.dp, mirroredRight.rightClearance)
    }

    // C1: 双栏模式下底栏默认全窗居中，仅右侧展示自带底部操作栏或输入框的页面时退回左侧栏居中。
    @Test
    fun dualPaneBottomBarCentersWindowUnlessDetailHasOwnBottomBar() {
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(dualPaneLayout = true, topRightPaneRoute = null),
        )
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(dualPaneLayout = true, topRightPaneRoute = Route.SettingsDetail(SettingsGroup.Display)),
        )
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(dualPaneLayout = true, topRightPaneRoute = Route.Favorites),
        )
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(dualPaneLayout = true, topRightPaneRoute = Route.Notifications()),
        )
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(dualPaneLayout = true, topRightPaneRoute = Route.Profile("1001")),
        )
        assertEquals(
            DualPaneBottomBarPlacement.LeftPaneCenter,
            resolveDualPaneBottomBarPlacement(dualPaneLayout = true, topRightPaneRoute = Route.Chat(uid = "1", name = "A")),
        )
        assertEquals(
            DualPaneBottomBarPlacement.LeftPaneCenter,
            resolveDualPaneBottomBarPlacement(dualPaneLayout = true, topRightPaneRoute = Route.Detail("1", "1")),
        )
        assertEquals(
            DualPaneBottomBarPlacement.LeftPaneCenter,
            resolveDualPaneBottomBarPlacement(dualPaneLayout = true, topRightPaneRoute = Route.Web("https://example.com", "Web")),
        )
        assertEquals(
            DualPaneBottomBarPlacement.LeftPaneCenter,
            resolveDualPaneBottomBarPlacement(dualPaneLayout = true, topRightPaneRoute = Route.Vote("1")),
        )
        assertEquals(
            DualPaneBottomBarPlacement.LeftPaneCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = null,
                alwaysCentered = false,
            ),
        )
        assertEquals(
            DualPaneBottomBarPlacement.LeftPaneCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = Route.SettingsDetail(SettingsGroup.Display),
                alwaysCentered = false,
            ),
        )
    }

    // C1: 宽屏常驻宿主切换至双栏页签时底栏须收窄到左栏；左栏过窄（如竖屏平板）且右栏无自有底栏时自动全窗居中。
    @Test
    fun dualPaneBottomBarScopesToLeftPaneAndAutoCentersWhenNarrow() {
        assertFalse(shouldScopeMainShellLayerToLeftPane(tab = WeiboMainTabIndex, hasDualPaneGeometry = true))
        assertTrue(shouldScopeMainShellLayerToLeftPane(tab = 1, hasDualPaneGeometry = true))
        assertTrue(shouldScopeMainShellLayerToLeftPane(tab = 2, hasDualPaneGeometry = true))
        assertFalse(shouldScopeMainShellLayerToLeftPane(tab = 1, hasDualPaneGeometry = false))

        assertTrue(shouldAutoCenterNarrowDualPaneBottomBar(leftPaneWidthDp = 251f))
        assertTrue(shouldAutoCenterNarrowDualPaneBottomBar(leftPaneWidthDp = 278f))
        assertFalse(shouldAutoCenterNarrowDualPaneBottomBar(leftPaneWidthDp = MinDualPaneBottomBarLeftPaneWidthDp))
        assertFalse(shouldAutoCenterNarrowDualPaneBottomBar(leftPaneWidthDp = 350f))
        assertFalse(shouldAutoCenterNarrowDualPaneBottomBar(leftPaneWidthDp = 429f))

        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = null,
                alwaysCentered = false,
                leftPaneWidthDp = 278f,
            ),
        )
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = Route.Settings,
                alwaysCentered = false,
                leftPaneWidthDp = 278f,
            ),
        )
        assertEquals(
            DualPaneBottomBarPlacement.WindowCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = Route.SettingsDetail(SettingsGroup.Display),
                alwaysCentered = false,
                leftPaneWidthDp = 251f,
            ),
        )
        assertEquals(
            DualPaneBottomBarPlacement.LeftPaneCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = Route.Chat(uid = "1", name = "A"),
                alwaysCentered = false,
                leftPaneWidthDp = 278f,
            ),
        )
        assertEquals(
            DualPaneBottomBarPlacement.LeftPaneCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = Route.Detail("1", "1"),
                alwaysCentered = false,
                leftPaneWidthDp = 278f,
            ),
        )
        assertEquals(
            DualPaneBottomBarPlacement.LeftPaneCenter,
            resolveDualPaneBottomBarPlacement(
                dualPaneLayout = true,
                topRightPaneRoute = null,
                alwaysCentered = false,
                leftPaneWidthDp = 350f,
            ),
        )
    }

    @Test
    fun pinchColumnSettingsModesAndBackupRoundTrip() {
        assertEquals(PinchStepMode.OneByOne, PinchStepMode.fromCode(0))
        assertEquals(PinchStepMode.Continuous, PinchStepMode.fromCode(1))
        assertEquals(PinchStepMode.OneByOne, PinchStepMode.fromCode(99))
        assertEquals(PinchReflowStyle.ColorOsGallery, PinchReflowStyle.fromCode(8))
        assertEquals(PinchReflowStyle.ColorOsGallery, PinchReflowStyle.fromCode(-1))
        assertFalse(PinchReflowStyle.ColorOsGallery.isContinuous)
        assertTrue(PinchReflowStyle.FocalContinuous.isContinuous)

        val bundle = LocalBackupBundle(
            version = LocalBackupSchemaVersion,
            exportedAt = 1_795_660_000_000L,
            appVersion = "1.4.0",
            settings = SettingsBackup(
                pinchZoomEnabled = true,
                pinchCardReflowEnabled = false,
                pinchStepModeCode = PinchStepMode.Continuous.code,
                pinchZoomSensitivity = 80,
            ),
        )
        val decoded = decodeLocalBackupJson(encodeLocalBackupJson(bundle))
        assertEquals(true, decoded.settings?.pinchZoomEnabled)
        assertEquals(false, decoded.settings?.pinchCardReflowEnabled)
        assertEquals(PinchStepMode.Continuous.code, decoded.settings?.pinchStepModeCode)
        assertEquals(80, decoded.settings?.pinchZoomSensitivity)
    }

    // C1: iPhone Duo 展开横屏瀑布流模式未开启单栏时，全宽常驻主壳仍须避让右侧垂直系统栏，纯双栏左栏保持不缩进。
    @Test
    fun verticalRailSidePaddingAppliesToWaterfallSplitHostMainShell() {
        assertTrue(
            shouldApplyRouteSideSafePadding(
                verticalRailActive = true,
                inPane = true,
                isRightPaneEntry = false,
                fullWidthInSplitHost = true,
                routeFullBleed = false,
                sideSafeLeftDp = 0f,
                sideSafeRightDp = 84f,
            ),
        )
        assertFalse(
            shouldApplyRouteSideSafePadding(
                verticalRailActive = true,
                inPane = true,
                isRightPaneEntry = false,
                fullWidthInSplitHost = false,
                routeFullBleed = false,
                sideSafeLeftDp = 0f,
                sideSafeRightDp = 84f,
            ),
        )
        assertTrue(
            shouldApplyRouteSideSafePadding(
                verticalRailActive = true,
                inPane = true,
                isRightPaneEntry = true,
                fullWidthInSplitHost = false,
                routeFullBleed = false,
                sideSafeLeftDp = 0f,
                sideSafeRightDp = 84f,
            ),
        )
        assertTrue(
            shouldApplyRouteSideSafePadding(
                verticalRailActive = true,
                inPane = false,
                isRightPaneEntry = false,
                fullWidthInSplitHost = false,
                routeFullBleed = false,
                sideSafeLeftDp = 0f,
                sideSafeRightDp = 84f,
            ),
        )
        assertFalse(
            shouldApplyRouteSideSafePadding(
                verticalRailActive = true,
                inPane = true,
                isRightPaneEntry = false,
                fullWidthInSplitHost = true,
                routeFullBleed = true,
                sideSafeLeftDp = 0f,
                sideSafeRightDp = 84f,
            ),
        )
        assertFalse(
            shouldApplyRouteSideSafePadding(
                verticalRailActive = false,
                inPane = true,
                isRightPaneEntry = false,
                fullWidthInSplitHost = true,
                routeFullBleed = false,
                sideSafeLeftDp = 0f,
                sideSafeRightDp = 84f,
            ),
        )

        assertEquals(398f, resolveMainShellLeftPaneWidthDp(398f, verticalRailActive = true, rootStartPadDp = 0f))
        assertEquals(314f, resolveMainShellLeftPaneWidthDp(398f, verticalRailActive = true, rootStartPadDp = 84f))
        assertEquals(398f, resolveMainShellLeftPaneWidthDp(398f, verticalRailActive = false, rootStartPadDp = 84f))
    }
}
