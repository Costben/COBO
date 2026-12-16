package com.cobo.app.data

import com.cobo.app.screen.SettingsGroup
import com.cobo.app.screen.SettingsSubPage
import com.cobo.app.ui.NavState
import com.cobo.app.ui.Route
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** C1 */
class AnywhereTest {
    @Test
    fun roundTripsAnywhereRulesAcrossAllTriggerAndActionTypes() {
        val rules = listOf(
            AnywhereRule(
                id = "r1",
                name = "融合球超话签到后进超话",
                enabled = true,
                trigger = AnywhereTrigger.FusionBall(
                    pageFilter = AnywherePageTarget.Favorites,
                ),
                actions = listOf(
                    AnywhereAction(AnywhereActionType.CheckInSuperTopic, target = "100808abc", label = "示例超话"),
                    AnywhereAction(AnywhereActionType.Delay, target = "400"),
                    AnywhereAction(AnywhereActionType.OpenSuperTopic, target = "100808abc", label = "示例超话"),
                ),
            ),
            AnywhereRule(
                id = "r2",
                name = "进入超话提示",
                enabled = false,
                trigger = AnywhereTrigger.EnterPage(
                    page = AnywherePageTarget.SuperTopic,
                    targetFilter = "100808fc439dedbb06ca5fd858848e521b8716",
                ),
                actions = listOf(
                    AnywhereAction(AnywhereActionType.ShowToast, target = "已进入目标超话"),
                    AnywhereAction(AnywhereActionType.NavigatePage, page = AnywherePageTarget.SettingsBars),
                ),
            ),
            AnywhereRule(
                id = "r3",
                name = "点击超话签到联动",
                enabled = true,
                trigger = AnywhereTrigger.ButtonClick(
                    button = AnywhereButtonTarget.SuperTopicCheckIn,
                    targetFilter = "100808xyz",
                ),
                actions = listOf(
                    AnywhereAction(AnywhereActionType.CheckInAllSuperTopics),
                    AnywhereAction(AnywhereActionType.ShowQuickMenu),
                ),
            ),
        )

        val encoded = encodeAnywhereRules(rules)
        val decoded = parseAnywhereRules(encoded)
        assertEquals(rules, decoded)
    }

    @Test
    fun matchesSecondaryAndTertiaryRoutesAndButtonsAccurately() {
        val superTopicRoute = Route.SuperTopic(
            containerId = "100808fc439dedbb06ca5fd858848e521b8716",
            fallbackUrl = "https://m.weibo.cn/p/index?containerid=100808fc439dedbb06ca5fd858848e521b8716",
        )
        assertTrue(AnywherePageTarget.SuperTopic.matches(superTopicRoute))
        assertTrue(AnywherePageTarget.SuperTopic.matches(superTopicRoute, "100808fc439dedbb06ca5fd858848e521b8716"))
        assertFalse(AnywherePageTarget.SuperTopic.matches(superTopicRoute, "100808000000"))

        assertTrue(AnywherePageTarget.SettingsDisplay.matches(Route.SettingsDetail(SettingsGroup.Display)))
        assertFalse(AnywherePageTarget.SettingsDisplay.matches(Route.SettingsDetail(SettingsGroup.Feed)))
        assertTrue(AnywherePageTarget.SettingsMedia.matches(Route.SettingsDetail(SettingsGroup.Media)))
        assertTrue(AnywherePageTarget.SettingsMedia.matches(Route.SettingsSubDetail(SettingsSubPage.MediaPlayback)))
        assertTrue(AnywherePageTarget.SettingsUpdate.matches(Route.SettingsDetail(SettingsGroup.Other)))
        assertTrue(AnywherePageTarget.SettingsBars.matches(Route.SettingsSubDetail(SettingsSubPage.BarsAndNavigation)))
        assertTrue(AnywherePageTarget.Favorites.matches(Route.Container("230267", "收藏")))

        val ctx = AnywhereContext(
            superTopicId = "100808abc123",
            superTopicTitle = "原神超话",
            superTopicUrl = "https://m.weibo.cn/p/index?containerid=100808abc123",
        )
        assertTrue(AnywhereButtonTarget.SuperTopicCheckIn.matches(ctx, ""))
        assertTrue(AnywhereButtonTarget.SuperTopicCheckIn.matches(ctx, "100808abc123"))
        assertTrue(AnywhereButtonTarget.SuperTopicCheckIn.matches(ctx, "原神"))
        assertFalse(AnywhereButtonTarget.SuperTopicCheckIn.matches(ctx, "星穹铁道"))
    }

    @Test
    fun resolvesBottomLeftAnywhereAction() {
        assertEquals(BottomLeftAction.Anywhere, BottomLeftAction.fromKey("anywhere"))
    }

    @Test
    fun filtersActionsAndPagesByTriggerContextReachability() {
        val fusionTrigger = AnywhereTrigger.FusionBall()
        val fusionActions = AnywhereActionType.availableFor(fusionTrigger)
        assertFalse(fusionActions.contains(AnywhereActionType.LikeCurrentStatus))
        assertFalse(fusionActions.contains(AnywhereActionType.FavoriteCurrentStatus))
        assertFalse(fusionActions.contains(AnywhereActionType.RepostCurrentStatus))
        assertFalse(fusionActions.contains(AnywhereActionType.CommentCurrentStatus))
        assertFalse(fusionActions.contains(AnywhereActionType.CopyCurrentLink))
        assertTrue(fusionActions.contains(AnywhereActionType.NavigatePage))
        assertTrue(fusionActions.contains(AnywhereActionType.CheckInAllSuperTopics))

        val detailTrigger = AnywhereTrigger.EnterPage(AnywherePageTarget.Detail)
        val detailActions = AnywhereActionType.availableFor(detailTrigger)
        assertTrue(detailActions.contains(AnywhereActionType.LikeCurrentStatus))
        assertTrue(detailActions.contains(AnywhereActionType.CopyCurrentLink))

        val likeButtonTrigger = AnywhereTrigger.ButtonClick(AnywhereButtonTarget.LikeStatus)
        assertTrue(AnywhereActionType.availableFor(likeButtonTrigger).contains(AnywhereActionType.FavoriteCurrentStatus))

        val navigatablePages = AnywherePageTarget.navigatableEntries
        assertFalse(navigatablePages.contains(AnywherePageTarget.Images))
        assertFalse(navigatablePages.contains(AnywherePageTarget.Video))
        assertFalse(navigatablePages.contains(AnywherePageTarget.EditHistory))
        assertFalse(navigatablePages.contains(AnywherePageTarget.Vote))
        assertTrue(navigatablePages.contains(AnywherePageTarget.Favorites))
        assertTrue(navigatablePages.contains(AnywherePageTarget.SuperTopic))

        assertNotNull(AnywhereAction(AnywhereActionType.OpenUrl).missingTargetReason(fusionTrigger))
        assertNotNull(AnywhereAction(AnywhereActionType.OpenSuperTopic).missingTargetReason(fusionTrigger))
        assertNull(AnywhereAction(AnywhereActionType.NavigatePage, page = AnywherePageTarget.Favorites).missingTargetReason(fusionTrigger))
        assertNull(AnywhereAction(AnywhereActionType.OpenSuperTopic).missingTargetReason(AnywhereTrigger.EnterPage(AnywherePageTarget.SuperTopic)))
    }

    @Test
    fun deduplicatesRulesAndKeepsSingleInstancePerLogicalRoute() {
        val dupRules = listOf(
            AnywhereRule(
                id = "a",
                enabled = false,
                trigger = AnywhereTrigger.FusionBall(),
                actions = listOf(
                    AnywhereAction(AnywhereActionType.NavigatePage, page = AnywherePageTarget.Favorites),
                    AnywhereAction(AnywhereActionType.NavigatePage, page = AnywherePageTarget.Favorites),
                ),
            ),
            AnywhereRule(
                id = "b",
                enabled = true,
                trigger = AnywhereTrigger.FusionBall(),
                actions = listOf(
                    AnywhereAction(AnywhereActionType.NavigatePage, page = AnywherePageTarget.Favorites),
                ),
            ),
            AnywhereRule(
                id = "c",
                enabled = true,
                trigger = AnywhereTrigger.EnterPage(AnywherePageTarget.SuperTopic, targetFilter = "原神"),
                actions = listOf(
                    AnywhereAction(AnywhereActionType.NavigatePage, page = AnywherePageTarget.Favorites),
                ),
            ),
        )
        val normalized = normalizeAnywhereRules(dupRules)
        assertEquals(2, normalized.size)
        assertTrue(normalized[0].enabled)
        assertEquals(1, normalized[0].actions.size)

        val nav = NavState(initialRoute = Route.Main, initialTab = 0)
        assertTrue(nav.pushUnique(Route.Favorites) { a, b -> isSameLogicalRoute(a, b, selfUid = "1001") })
        assertFalse(nav.pushUnique(Route.Container("230267", "收藏")) { a, b -> isSameLogicalRoute(a, b, selfUid = "1001") })
        assertEquals(listOf(Route.Main, Route.Favorites), nav.stack.map { it.route })

        assertTrue(nav.pushUnique(Route.Settings) { a, b -> isSameLogicalRoute(a, b, selfUid = "1001") })
        assertTrue(nav.pushUnique(Route.About) { a, b -> isSameLogicalRoute(a, b, selfUid = "1001") })
        assertEquals(4, nav.stack.size)

        assertFalse(nav.pushUnique(Route.Favorites) { a, b -> isSameLogicalRoute(a, b, selfUid = "1001") })
        assertEquals(listOf(Route.Main, Route.Favorites), nav.stack.map { it.route })

        assertTrue(isSameLogicalRoute(Route.Profile(null), Route.Profile("1001"), selfUid = "1001"))
        assertTrue(
            isSameLogicalRoute(
                Route.SuperTopic(
                    "100808fc439dedbb06ca5fd858848e521b8716",
                    "https://m.weibo.cn/p/index?containerid=100808fc439dedbb06ca5fd858848e521b8716",
                ),
                Route.SuperTopic(
                    "https://m.weibo.cn/p/index?containerid=100808fc439dedbb06ca5fd858848e521b8716",
                    "",
                ),
                selfUid = "1001",
            ),
        )
        assertTrue(isSameLogicalRoute(Route.Detail("42", "m42"), Route.Detail("42", "m42", fromHistory = true), selfUid = "1001"))

        val equivFusion = listOf(
            AnywhereRule(
                id = "eq1",
                enabled = true,
                trigger = AnywhereTrigger.FusionBall(),
                actions = listOf(
                    AnywhereAction(
                        AnywhereActionType.NavigatePage,
                        page = AnywherePageTarget.SuperTopic,
                        target = "100808fc439dedbb06ca5fd858848e521b8716",
                    ),
                ),
            ),
            AnywhereRule(
                id = "eq2",
                enabled = true,
                trigger = AnywhereTrigger.FusionBall(),
                actions = listOf(
                    AnywhereAction(
                        AnywhereActionType.OpenSuperTopic,
                        target = "https://m.weibo.cn/p/index?containerid=100808fc439dedbb06ca5fd858848e521b8716",
                    ),
                ),
            ),
            AnywhereRule(
                id = "eq3",
                enabled = true,
                trigger = AnywhereTrigger.FusionBall(),
                actions = listOf(AnywhereAction(AnywhereActionType.NavigatePage, page = AnywherePageTarget.HotSearch)),
            ),
        )
        val normalizedFusion = normalizeAnywhereRules(equivFusion)
        assertEquals(2, normalizedFusion.size)
        assertFalse(normalizedFusion[0].enabled)
        assertTrue(normalizedFusion[1].enabled)
    }
}
