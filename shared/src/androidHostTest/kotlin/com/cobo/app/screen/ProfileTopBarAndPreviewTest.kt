package com.cobo.app.screen

import com.cobo.app.data.ProfileMoreMenuItem
import com.cobo.app.data.User
import com.cobo.app.data.clearUserPreviewCacheForTest
import com.cobo.app.data.mergeUserPreview
import com.cobo.app.data.parseHiddenProfileMoreMenuItems
import com.cobo.app.data.parseProfileMoreMenuOrder
import com.cobo.app.data.peekUserPreview
import com.cobo.app.data.recordUserPreview
import io.github.suqi8.coui.kmp.basic.DropdownItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** C1 / C27: 个人主页预览缓存合并、顶栏标题渐变与头像胶囊宽度门限验证。 */
class ProfileTopBarAndPreviewTest {

    @Test
    fun userPreviewCacheMergesRicherFieldsWithoutClobbering() {
        clearUserPreviewCacheForTest()
        val rich = User(
            id = "6395846936",
            name = "爱奇艺跨年晚会官方微博",
            avatar = "https://example.com/avatar.jpg",
            verified = true,
            verifiedType = 2,
            verifiedReason = "爱奇艺跨年晚会官方微博",
            description = "2026 跨年晚会",
            followers = 123456,
            friends = 12,
            statuses = 345,
            covers = listOf("https://example.com/cover.jpg"),
        )
        recordUserPreview(rich)
        val sparse = User(
            id = "6395846936",
            name = "爱奇艺跨年晚会官方微博",
            avatar = "",
            following = true,
        )
        recordUserPreview(sparse)

        val merged = peekUserPreview("6395846936")
        assertNotNull(merged)
        assertEquals("https://example.com/avatar.jpg", merged!!.avatar)
        assertEquals(listOf("https://example.com/cover.jpg"), merged.covers)
        assertEquals(123456, merged.followers)
        assertEquals(345, merged.statuses)
        assertTrue(merged.verified)
        assertTrue(merged.following)

        val direct = mergeUserPreview(rich, sparse)
        assertEquals(merged, direct)
        clearUserPreviewCacheForTest()
    }

    @Test
    fun topBarTitleMorphAndArchFlattenStayWithinUnitBounds() {
        assertEquals(0f, resolveProfileTopBarTitleMorph(0f, 68f, 124f), 0.0001f)
        assertEquals(0f, resolveProfileTopBarTitleMorph(68f, 68f, 124f), 0.0001f)
        assertEquals(0.5f, resolveProfileTopBarTitleMorph(96f, 68f, 124f), 0.0001f)
        assertEquals(1f, resolveProfileTopBarTitleMorph(124f, 68f, 124f), 0.0001f)
        assertEquals(1f, resolveProfileTopBarTitleMorph(500f, 68f, 124f), 0.0001f)

        assertEquals(22f, resolveProfileCoverArchRadiusDp(22f, 0f, 76f), 0.0001f)
        assertEquals(11f, resolveProfileCoverArchRadiusDp(22f, 38f, 76f), 0.0001f)
        assertEquals(0f, resolveProfileCoverArchRadiusDp(22f, 76f, 76f), 0.0001f)
        assertEquals(0f, resolveProfileCoverArchRadiusDp(22f, 200f, 76f), 0.0001f)
    }

    @Test
    fun topBarAvatarCapsuleRespectsSettingAndSlotWidthThreshold() {
        // C27: 开关关闭时始终显示纯昵称跑马灯。
        assertFalse(shouldShowProfileTopBarAvatarCapsule(settingEnabled = false, availableSlotWidthDp = 220f, hasNickname = true))
        // 高缩放小屏 3 按钮时槽宽不足 145dp，自动回退纯昵称跑马灯。
        assertFalse(shouldShowProfileTopBarAvatarCapsule(settingEnabled = true, availableSlotWidthDp = 102f, hasNickname = true))
        assertFalse(shouldShowProfileTopBarAvatarCapsule(settingEnabled = true, availableSlotWidthDp = 128f, hasNickname = true))
        // 折叠按钮后槽宽 >= 145dp，显示等高头像胶囊。
        assertTrue(shouldShowProfileTopBarAvatarCapsule(settingEnabled = true, availableSlotWidthDp = 152f, hasNickname = true))
        assertTrue(shouldShowProfileTopBarAvatarCapsule(settingEnabled = true, availableSlotWidthDp = 202f, hasNickname = true))
        assertFalse(shouldShowProfileTopBarAvatarCapsule(settingEnabled = true, availableSlotWidthDp = 202f, hasNickname = false))
    }

    @Test
    fun topBarNicknamePrefersRemarkOverUserName() {
        val user = User(id = "1", name = "爱奇艺跨年晚会官方微博", avatar = "")
        assertEquals("爱奇艺跨年晚会官方微博", resolveProfileTopBarNickname(user, null))
        assertEquals("爱奇艺跨年晚会官方微博", resolveProfileTopBarNickname(user, "   "))
        assertEquals("跨年晚会", resolveProfileTopBarNickname(user, "跨年晚会"))
        assertEquals("", resolveProfileTopBarNickname(null, null))
    }

    @Test
    fun profileMoreMenuOrderAndVisibilityRespectDefaultGroupingAndCustomOrder() {
        // C31: 解析空串返回默认顺序；自定义顺序去重并补齐其余枚举项。
        assertEquals(ProfileMoreMenuItem.DefaultOrder, parseProfileMoreMenuOrder(null))
        assertEquals(emptySet<ProfileMoreMenuItem>(), parseHiddenProfileMoreMenuItems(null))
        val parsed = parseProfileMoreMenuOrder("copy_link,special_follow,copy_link,unknown")
        assertEquals(ProfileMoreMenuItem.CopyLink, parsed[0])
        assertEquals(ProfileMoreMenuItem.SpecialFollow, parsed[1])
        assertEquals(ProfileMoreMenuItem.entries.size, parsed.size)

        val available = mapOf(
            ProfileMoreMenuItem.SpecialFollow to DropdownItem(text = "特别关注"),
            ProfileMoreMenuItem.BasicInfo to DropdownItem(text = "基本资料"),
            ProfileMoreMenuItem.CopyLink to DropdownItem(text = "复制链接"),
            ProfileMoreMenuItem.Report to DropdownItem(text = "举报"),
        )
        // 默认顺序下保持经典分段（关注标记 / 资料操作 / 举报拉黑）。
        val defaultGroups = resolveProfileMoreMenuGroups(
            availableItems = available,
            order = ProfileMoreMenuItem.DefaultOrder,
            hidden = setOf(ProfileMoreMenuItem.BasicInfo),
        )
        assertEquals(3, defaultGroups.size)
        assertEquals(listOf("特别关注"), defaultGroups[0].map { it.text })
        assertEquals(listOf("复制链接"), defaultGroups[1].map { it.text })
        assertEquals(listOf("举报"), defaultGroups[2].map { it.text })

        // 自定义顺序下按用户拖拽顺序平铺显示。
        val customGroups = resolveProfileMoreMenuGroups(
            availableItems = available,
            order = listOf(ProfileMoreMenuItem.CopyLink, ProfileMoreMenuItem.Report, ProfileMoreMenuItem.SpecialFollow),
            hidden = setOf(ProfileMoreMenuItem.BasicInfo),
        )
        assertEquals(1, customGroups.size)
        assertEquals(listOf("复制链接", "举报", "特别关注"), customGroups[0].map { it.text })
    }
}
