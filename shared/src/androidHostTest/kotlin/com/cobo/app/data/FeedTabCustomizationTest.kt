package com.cobo.app.data

import com.cobo.app.screen.FeedFilter
import com.cobo.app.ui.FeedTabSpec
import com.cobo.app.ui.buildCenterMenuEntries
import com.cobo.app.ui.resolveFeedTabSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedTabCustomizationTest {

    @Test
    fun fromKey_resolvesKnownKeys() {
        assertEquals(FeedTabItem.None, FeedTabItem.fromKey("none", FeedTabItem.Circle))
        assertEquals(FeedTabItem.Follow, FeedTabItem.fromKey("follow", FeedTabItem.Circle))
        assertEquals(FeedTabItem.Circle, FeedTabItem.fromKey("circle", FeedTabItem.Recommend))
        assertEquals(FeedTabItem.Recommend, FeedTabItem.fromKey("recommend", FeedTabItem.Circle))
        assertEquals(FeedTabItem.Hot, FeedTabItem.fromKey("hot", FeedTabItem.Circle))
        assertEquals(FeedTabItem.Local, FeedTabItem.fromKey("local", FeedTabItem.Circle))
        assertEquals(FeedTabItem.Original, FeedTabItem.fromKey("original", FeedTabItem.Circle))
        assertEquals(FeedTabItem.Special, FeedTabItem.fromKey("special", FeedTabItem.Circle))
        assertEquals(FeedTabItem.Secret, FeedTabItem.fromKey("secret", FeedTabItem.Circle))
        assertEquals(FeedTabItem.Favorites, FeedTabItem.fromKey("favorites", FeedTabItem.Circle))
        assertEquals(FeedTabItem.Group, FeedTabItem.fromKey("group", FeedTabItem.Circle))
    }

    @Test
    fun fromKey_fallsBackOnUnknownOrNull() {
        assertEquals(FeedTabItem.Circle, FeedTabItem.fromKey(null, FeedTabItem.Circle))
        assertEquals(FeedTabItem.Recommend, FeedTabItem.fromKey("unknown_key", FeedTabItem.Recommend))
    }

    @Test
    fun defaultCombination_hasThreeTabs() {
        val left = FeedTabSelection(FeedTabItem.Circle)
        val right = FeedTabSelection(FeedTabItem.Recommend)
        val filter = FeedFilter.Following

        val tabs = buildTabs(left, right, filter)
        assertEquals(3, tabs.size)
        assertEquals("好友圈", tabs[0].label)
        assertEquals("feed_tab_circle", tabs[0].tag)
        assertFalse(tabs[0].isFollow)

        assertEquals("关注", tabs[1].label)
        assertEquals("feed_tab_follow", tabs[1].tag)
        assertTrue(tabs[1].isFollow)

        assertEquals("推荐", tabs[2].label)
        assertEquals("feed_tab_recommend", tabs[2].tag)
        assertFalse(tabs[2].isFollow)
    }

    @Test
    fun hideLeft_resultsInTwoTabs() {
        val left = FeedTabSelection(FeedTabItem.None)
        val right = FeedTabSelection(FeedTabItem.Recommend)
        val filter = FeedFilter.Following

        val tabs = buildTabs(left, right, filter)
        assertEquals(2, tabs.size)
        assertEquals("关注", tabs[0].label)
        assertTrue(tabs[0].isFollow)
        assertEquals("推荐", tabs[1].label)
        assertFalse(tabs[1].isFollow)
    }

    @Test
    fun hideRight_resultsInTwoTabs() {
        val left = FeedTabSelection(FeedTabItem.Circle)
        val right = FeedTabSelection(FeedTabItem.None)
        val filter = FeedFilter.Following

        val tabs = buildTabs(left, right, filter)
        assertEquals(2, tabs.size)
        assertEquals("好友圈", tabs[0].label)
        assertFalse(tabs[0].isFollow)
        assertEquals("关注", tabs[1].label)
        assertTrue(tabs[1].isFollow)
    }

    @Test
    fun hideBoth_resultsInSingleTabWithoutTabBar() {
        val left = FeedTabSelection(FeedTabItem.None)
        val right = FeedTabSelection(FeedTabItem.None)
        val filter = FeedFilter.Following

        val tabs = buildTabs(left, right, filter)
        assertEquals(1, tabs.size)
        assertEquals("关注", tabs[0].label)
        assertTrue(tabs[0].isFollow)
        // 左右都隐藏时，不渲染分段 Tab（feedHasTabs 为 false）
        val feedHasTabs = tabs.size > 1
        assertFalse("左右隐藏时不应显示顶部分段胶囊", feedHasTabs)
    }

    @Test
    fun sameTabsOnLeftAndRight_supported() {
        val left = FeedTabSelection(FeedTabItem.Local)
        val right = FeedTabSelection(FeedTabItem.Local)
        val filter = FeedFilter.Following

        val tabs = buildTabs(left, right, filter)
        assertEquals(3, tabs.size)
        assertEquals("left_local", tabs[0].key)
        assertEquals("本地关注", tabs[0].label)
        assertEquals("feed_tab_local", tabs[0].tag)

        assertEquals("follow", tabs[1].key)
        assertEquals("关注", tabs[1].label)

        assertEquals("right_local", tabs[2].key)
        assertEquals("本地关注", tabs[2].label)
        assertEquals("feed_tab_local", tabs[2].tag)
    }

    @Test
    fun customLeftAndRight_supported() {
        val left = FeedTabSelection(FeedTabItem.Local)
        val right = FeedTabSelection(FeedTabItem.Circle)
        val filter = FeedFilter.Following

        val tabs = buildTabs(left, right, filter)
        assertEquals(3, tabs.size)
        assertEquals("本地关注", tabs[0].label)
        assertEquals("关注", tabs[1].label)
        assertEquals("好友圈", tabs[2].label)
    }

    @Test
    fun customCenter_supported() {
        val left = FeedTabSelection(FeedTabItem.None)
        val center = FeedTabSelection(FeedTabItem.Recommend)
        val right = FeedTabSelection(FeedTabItem.None)
        val filter = FeedFilter.Following

        val tabs = buildTabs(left = left, center = center, right = right, filter = filter)
        assertEquals(1, tabs.size)
        assertEquals("推荐", tabs[0].label)
        assertFalse(tabs[0].isFollow)
    }

    @Test
    fun groupSelection_showsGroupNameAndOwnKey() {
        val left = FeedTabSelection(FeedTabItem.None)
        val center = FeedTabSelection(FeedTabItem.Group, FollowGroup("5012345", "同事"))
        val right = FeedTabSelection(FeedTabItem.None)
        val filter = FeedFilter.Following

        val tabs = buildTabs(left = left, center = center, right = right, filter = filter)
        assertEquals(1, tabs.size)
        assertEquals("center_group_5012345", tabs[0].key)
        assertEquals("同事", tabs[0].label)
        assertEquals("feed_tab_group_5012345", tabs[0].tag)
        assertEquals("「同事」还没有内容", tabs[0].emptyText)
    }

    @Test
    fun groupSelection_switchingGroupSwitchesTabKey() {
        val first = FeedTabSelection(FeedTabItem.Group, FollowGroup("a", "同事"))
        val second = FeedTabSelection(FeedTabItem.Group, FollowGroup("b", "朋友"))
        assertTrue("换一个分组就是换了一条流", first.key != second.key)
        assertEquals("关注分组", FeedTabSelection(FeedTabItem.Group).label)
    }

    @Test
    fun feedTabOptions_listsBuiltInsThenGroups() {
        val groups = listOf(FollowGroup("a", "同事"), FollowGroup("b", "朋友"))
        val options = feedTabOptions(groups, allowNone = true)

        assertEquals(FeedTabItem.None, options.first().item)
        assertEquals(
            FeedTabItem.entries.count { it != FeedTabItem.None && it != FeedTabItem.Group && it != FeedTabItem.Messages },
            options.count { !it.isGroup && it.item != FeedTabItem.None },
        )
        assertTrue(options.none { it.item == FeedTabItem.Messages })
        val sideOptions = feedTabOptions(groups, allowNone = true, allowMessages = true)
        assertTrue(sideOptions.any { it.item == FeedTabItem.Messages })
        assertTrue(FeedTabItem.Messages !in FeedTabItem.DefaultCenterMenuItems)
        assertEquals(listOf(FeedTabItem.Follow), FeedTabItem.normalizeCenterMenuItems(listOf(FeedTabItem.Messages)))
        val tabsWithMessages = resolveFeedTabSpecs(
            leftTab = FeedTabSelection(FeedTabItem.Messages),
            centerTab = FeedTabSelection(FeedTabItem.Follow),
            rightTab = FeedTabSelection(FeedTabItem.Recommend),
            filter = FeedFilter.All,
            guest = false,
        )
        assertEquals("聚合消息", FeedTabItem.Messages.label)
        assertEquals("left", tabsWithMessages[0].position)
        assertEquals("消息", tabsWithMessages[0].label)
        assertEquals(listOf("同事", "朋友"), options.filter { it.isGroup }.map { it.label })
        assertTrue(options.none { it.item == FeedTabItem.Group && it.group == null })
    }

    @Test
    fun feedTabOptions_keepsCurrentGroupWhenItIsMissing() {
        val current = FeedTabSelection(FeedTabItem.Group, FollowGroup("gone", "已删除的分组"))
        val options = feedTabOptions(emptyList(), allowNone = false, current = current)

        assertTrue(options.contains(current))
    }

    private fun buildTabs(
        left: FeedTabSelection,
        right: FeedTabSelection,
        filter: FeedFilter,
        guest: Boolean = false,
    ): List<FeedTabSpec> = buildTabs(left, FeedTabSelection(FeedTabItem.Follow), right, filter, guest)

    private fun buildTabs(
        left: FeedTabSelection,
        center: FeedTabSelection,
        right: FeedTabSelection,
        filter: FeedFilter,
        guest: Boolean = false,
    ): List<FeedTabSpec> = buildList {
        if (left.item != FeedTabItem.None) {
            if (left.item == FeedTabItem.Follow) {
                add(FeedTabSpec.Follow(filter, guest, "left"))
            } else {
                add(FeedTabSpec.Custom(left, "left", guest))
            }
        }
        if (center.item == FeedTabItem.Follow) {
            add(FeedTabSpec.Follow(filter, guest, "center"))
        } else {
            add(FeedTabSpec.Custom(center, "center", guest))
        }
        if (right.item != FeedTabItem.None) {
            if (right.item == FeedTabItem.Follow) {
                add(FeedTabSpec.Follow(filter, guest, "right"))
            } else {
                add(FeedTabSpec.Custom(right, "right", guest))
            }
        }
    }

    @Test
    fun centerMenuEntries_collapsedPutsGroupsInSubmenu() {
        val g1 = FollowGroup("101", "科技")
        val g2 = FollowGroup("102", "摄影")
        val options = feedTabOptions(listOf(g1, g2), allowNone = false)
        val selected = FeedTabSelection(FeedTabItem.Group, g2)

        val entries = buildCenterMenuEntries(
            centerOptions = options,
            centerTab = selected,
            collapseFollowGroups = true,
            onCenterSelected = {},
        )

        assertEquals(3, entries.size)
        val groupItems = entries[2].items
        assertEquals(1, groupItems.size)
        val parent = groupItems.single()
        assertEquals(FeedTabItem.Group.label, parent.text)
        assertTrue(parent.selected)
        assertEquals("摄影", parent.summary)
        val children = parent.children.orEmpty()
        assertEquals(2, children.size)
        assertFalse(children[0].selected)
        assertTrue(children[1].selected)
    }

    @Test
    fun centerMenuEntries_expandedFlattensGroupsIntoPrimaryList() {
        val g1 = FollowGroup("101", "科技")
        val g2 = FollowGroup("102", "摄影")
        val options = feedTabOptions(listOf(g1, g2), allowNone = false)
        val selected = FeedTabSelection(FeedTabItem.Group, g1)
        var picked: FeedTabSelection? = null

        val entries = buildCenterMenuEntries(
            centerOptions = options,
            centerTab = selected,
            collapseFollowGroups = false,
            onCenterSelected = { picked = it },
        )

        assertEquals(3, entries.size)
        val flatGroups = entries[2].items
        assertEquals(2, flatGroups.size)
        assertEquals("科技", flatGroups[0].text)
        assertEquals(FeedTabItem.Group.label, flatGroups[0].summary)
        assertTrue(flatGroups[0].selected)
        assertTrue(flatGroups[0].children.isNullOrEmpty())

        assertEquals("摄影", flatGroups[1].text)
        assertEquals(FeedTabItem.Group.label, flatGroups[1].summary)
        assertFalse(flatGroups[1].selected)
        assertTrue(flatGroups[1].children.isNullOrEmpty())

        flatGroups[1].onClick?.invoke()
        assertEquals("group_102", picked?.key)
    }

    @Test
    fun centerMenuEntries_noGroupsOmitsThirdSection() {
        val options = feedTabOptions(emptyList(), allowNone = false)
        val entries = buildCenterMenuEntries(
            centerOptions = options,
            centerTab = FeedTabSelection(FeedTabItem.Follow),
            collapseFollowGroups = false,
            onCenterSelected = {},
        )
        assertEquals(2, entries.size)
    }

    @Test
    fun resolveFeedTabSpecs_keepsThreeTabsIncludingLeftCenterRight() {
        val tabs = resolveFeedTabSpecs(
            leftTab = FeedTabSelection(FeedTabItem.Circle),
            centerTab = FeedTabSelection(FeedTabItem.Follow),
            rightTab = FeedTabSelection(FeedTabItem.Recommend),
            filter = FeedFilter.All,
            guest = false,
        )
        assertEquals(3, tabs.size)
        assertEquals("left", tabs[0].position)
        assertEquals("好友圈", tabs[0].label)
        assertEquals("center", tabs[1].position)
        assertTrue(tabs[1].isCenter)
        assertEquals("right", tabs[2].position)
        assertEquals("推荐", tabs[2].label)
    }

    @Test
    fun resolveFeedTabSpecs_withHiddenSides_keepsOnlyVisibleTabs() {
        val tabs = resolveFeedTabSpecs(
            leftTab = FeedTabSelection(FeedTabItem.None),
            centerTab = FeedTabSelection(FeedTabItem.Follow),
            rightTab = FeedTabSelection(FeedTabItem.None),
            filter = FeedFilter.All,
            guest = false,
        )
        assertEquals(1, tabs.size)
        assertTrue(tabs[0].isCenter)
    }

    /** C1: 顶栏样式支持双行（默认）、极简（迷你）与极简（标准）三种配置及旧开关迁移。 */
    @Test
    fun feedTopBarStyle_parsesKeysAndLegacyFlag() {
        assertEquals(FeedTopBarStyle.Default, FeedTopBarStyle.fromKey("default"))
        assertEquals(FeedTopBarStyle.MinimalTiny, FeedTopBarStyle.fromKey("minimal_tiny"))
        assertEquals(FeedTopBarStyle.MinimalFull, FeedTopBarStyle.fromKey("minimal_full"))
        assertEquals("双行（默认）", FeedTopBarStyle.Default.label)
        assertEquals("极简（迷你）", FeedTopBarStyle.MinimalTiny.label)
        assertEquals("极简（标准）", FeedTopBarStyle.MinimalFull.label)
        assertEquals(FeedTopBarStyle.MinimalFull, FeedTopBarStyle.fromKey(null, legacyMinimal = true))
        assertEquals(FeedTopBarStyle.Default, FeedTopBarStyle.fromKey(null, legacyMinimal = false))
        assertEquals(FeedTopBarStyle.Default, FeedTopBarStyle.fromKey("unknown", legacyMinimal = false))
    }

    /** C11: 中间栏下拉列表支持排序、移除不用内置分类与隐藏不用关注分组，且至少保留 1 项。 */
    @Test
    fun feedCenterMenuOptions_filtersAndReordersBuiltInsAndGroups() {
        val g1 = FollowGroup("101", "科技")
        val g2 = FollowGroup("102", "摄影")
        val options = feedCenterMenuOptions(
            groups = listOf(g1, g2),
            centerMenuItems = listOf(FeedTabItem.Recommend, FeedTabItem.Follow, FeedTabItem.Favorites),
            hiddenGroupIds = setOf("102"),
        )
        assertEquals(
            listOf("recommend", "follow", "favorites", "group_101"),
            options.map { it.key },
        )

        val entries = buildCenterMenuEntries(
            centerOptions = options,
            centerTab = FeedTabSelection(FeedTabItem.Follow),
            collapseFollowGroups = false,
            onCenterSelected = {},
        )
        assertEquals(2, entries.size)
        assertEquals(listOf("推荐", "全部", "收藏"), entries[0].items.map { it.text })
        assertTrue(entries[0].items[1].selected)
        assertEquals(listOf("科技"), entries[1].items.map { it.text })
    }

    /** C11: 空配置或全部移除时至少兜底保留关注（全部），解析非法 key 自动过滤。 */
    @Test
    fun parseCenterMenuItems_handlesNullEmptyAndCustomOrder() {
        assertEquals(FeedTabItem.DefaultCenterMenuItems, parseCenterMenuItems(null))
        assertEquals(listOf(FeedTabItem.Follow), parseCenterMenuItems(""))
        assertEquals(
            listOf(FeedTabItem.Circle, FeedTabItem.Follow),
            parseCenterMenuItems("circle,none,group,follow,circle,unknown"),
        )
    }

    @Test
    fun hotTab_selectableInLeftCenterRightAndCenterMenu() {
        val leftOptions = feedTabOptions(emptyList(), allowNone = true, allowMessages = true)
        val centerOptions = feedTabOptions(emptyList(), allowNone = false, allowMessages = false)
        assertTrue(leftOptions.any { it.item == FeedTabItem.Hot })
        assertTrue(centerOptions.any { it.item == FeedTabItem.Hot })
        assertTrue(FeedTabItem.Hot in FeedTabItem.DefaultCenterMenuItems)
        assertEquals(
            listOf(FeedTabItem.Follow, FeedTabItem.Hot, FeedTabItem.Recommend),
            parseCenterMenuItems("follow,hot,recommend"),
        )

        val tabs = resolveFeedTabSpecs(
            leftTab = FeedTabSelection(FeedTabItem.Hot),
            centerTab = FeedTabSelection(FeedTabItem.Hot),
            rightTab = FeedTabSelection(FeedTabItem.Hot),
            filter = FeedFilter.All,
            guest = false,
        )
        assertEquals(3, tabs.size)
        assertEquals(listOf("left_hot", "center_hot", "right_hot"), tabs.map { it.key })
        assertEquals(listOf("热点", "热点", "热点"), tabs.map { it.label })
        assertEquals(listOf("feed_tab_hot", "feed_tab_hot", "feed_tab_hot"), tabs.map { it.tag })
        assertTrue(tabs[1].isCenter)
    }
}
