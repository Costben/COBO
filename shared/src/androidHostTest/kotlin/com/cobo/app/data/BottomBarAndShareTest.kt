package com.cobo.app.data

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import com.cobo.app.App
import com.cobo.app.json.JSONObject
import com.cobo.app.screen.CachedProfileStatuses
import com.cobo.app.screen.ProfileStatusesCache
import com.cobo.app.ui.BottomBarAccessorySpec
import com.cobo.app.ui.BottomLeftBallMode
import com.cobo.app.ui.bottomBarItemIcon
import com.cobo.app.ui.components.ImageGridDisplaySpec
import com.cobo.app.ui.components.ImageGridLayout
import com.cobo.app.ui.components.ShareWidthMaxDp
import com.cobo.app.ui.components.ShareWidthMinDp
import com.cobo.app.ui.components.buildShareRichText
import com.cobo.app.ui.components.buildShareWeiboAnnotated
import com.cobo.app.ui.components.buildWeiboShareUrl
import com.cobo.app.ui.components.formatShareBodyText
import com.cobo.app.ui.components.formatShareDateTime
import com.cobo.app.ui.components.formatShareMastheadDate
import com.cobo.app.ui.components.resolveImageGridDisplay
import com.cobo.app.ui.components.resolveImageGridLayout
import com.cobo.app.ui.components.resolveShareImageAspectRatio
import com.cobo.app.ui.components.resolveSharePosterDensity
import com.cobo.app.ui.notificationTabIcon
import com.cobo.app.ui.resolveBottomBarAccessories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomBarAndShareTest {

    @Test
    fun bottomBarOrderNormalizesMissingAndDuplicateKeys() {
        assertEquals(
            listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile, BottomBarItem.Publish),
            BottomBarItem.parse(null),
        )
        // 少于 3 项时从默认顺序补满 3 项，并自动去重/忽略未知键
        assertEquals(
            listOf(BottomBarItem.Feed, BottomBarItem.Publish, BottomBarItem.Messages),
            BottomBarItem.parse("feed,publish,feed,unknown"),
        )
        // 恰好 3 项（例如移除「消息」后）应保持 3 项，不得强制补回第 4 项
        val threeItems = listOf(BottomBarItem.Feed, BottomBarItem.Profile, BottomBarItem.Publish)
        assertEquals(threeItems, BottomBarItem.parse(BottomBarItem.encode(threeItems)))
        assertEquals("微博 · 我 · 发微博", BottomBarItem.summary(threeItems))

        // 允许 4~10 项（前 3 项在主栏，后面最多 7 项收进右下角融合球长按菜单）
        val tenItems = listOf(
            BottomBarItem.Feed,
            BottomBarItem.Profile,
            BottomBarItem.Publish,
            BottomBarItem.Search,
            BottomBarItem.Favorites,
            BottomBarItem.ReadLater,
            BottomBarItem.History,
            BottomBarItem.MyLikes,
            BottomBarItem.Drafts,
            BottomBarItem.HotSearch,
        )
        assertEquals(tenItems, BottomBarItem.parse(BottomBarItem.encode(tenItems)))
        assertEquals(10, BottomBarItem.normalize(tenItems + BottomBarItem.Settings).size)
        assertEquals(tenItems, BottomBarItem.normalize(tenItems + BottomBarItem.Settings))

        val custom = listOf(BottomBarItem.Search, BottomBarItem.Favorites, BottomBarItem.ReadLater, BottomBarItem.Profile)
        assertEquals(custom, BottomBarItem.parse(BottomBarItem.encode(custom)))
        assertEquals("搜索 · 收藏夹 · 稍后再看 · 我", BottomBarItem.summary(custom))
    }

    @Test
    fun allBottomBarItemsHaveUniqueKeysAndValidIcons() {
        val keys = BottomBarItem.entries.map { it.key }
        assertEquals(BottomBarItem.entries.size, keys.distinct().size)
        BottomBarItem.entries.forEach { item ->
            assertTrue(item.label.isNotBlank())
            assertTrue(item.description.isNotBlank())
            assertTrue(bottomBarItemIcon(item, selected = false).name.isNotBlank())
            assertTrue(bottomBarItemIcon(item, selected = true).name.isNotBlank())
        }
    }

    @Test
    fun bottomLeftActionCoversAllBottomBarItemsAndPreservesLegacyKeys() {
        assertEquals(BottomLeftAction.Refresh, BottomLeftAction.fromKey(null))
        assertEquals(BottomLeftAction.Refresh, BottomLeftAction.fromKey(""))
        assertEquals(BottomLeftAction.Refresh, BottomLeftAction.fromKey("unknown"))

        assertEquals(BottomLeftAction.Refresh, BottomLeftAction.fromKey("refresh"))
        assertEquals("回到顶部刷新", BottomLeftAction.Refresh.label)
        assertEquals(BottomLeftAction.Search, BottomLeftAction.fromKey("search"))
        assertEquals("搜索", BottomLeftAction.Search.label)
        assertEquals(BottomLeftAction.Favorites, BottomLeftAction.fromKey("favorites"))
        assertEquals("打开收藏夹", BottomLeftAction.Favorites.label)
        assertEquals(BottomLeftAction.Anywhere, BottomLeftAction.fromKey("anywhere"))
        assertEquals("Anywhere", BottomLeftAction.Anywhere.label)
        assertEquals(BottomBarItem.AnywhereSettings, BottomLeftAction.Anywhere.bottomBarItem)
        assertEquals("执行已配置的 Anywhere 融合球规则", BottomLeftAction.Anywhere.description)

        val keys = BottomLeftAction.entries.map { it.key }
        assertEquals(BottomLeftAction.entries.size, keys.distinct().size)
        assertEquals(BottomBarItem.entries.size, BottomLeftAction.entries.size)

        BottomBarItem.entries.forEach { item ->
            val mapped = BottomLeftAction.fromBottomBarItem(item)
            assertEquals(item, mapped.bottomBarItem)
            assertEquals(item.key, mapped.key)
            assertEquals(item.category, mapped.category)
            assertEquals(mapped, BottomLeftAction.fromKey(item.key))
            assertTrue(mapped.label.isNotBlank())
            assertTrue(mapped.description.isNotBlank())
            assertTrue(bottomBarItemIcon(mapped.bottomBarItem).name.isNotBlank())
        }

        val groupedCategories = BottomLeftAction.groupedEntries.map { it.first }
        assertEquals(BottomBarCategory.entries, groupedCategories)
        BottomLeftAction.groupedEntries.forEach { (category, actions) ->
            assertTrue(actions.isNotEmpty())
            assertEquals(
                actions.sortedBy { it.bottomBarItem.ordinal },
                actions,
            )
            actions.forEach { action ->
                assertEquals(category, action.category)
            }
        }
        val ordered = BottomLeftAction.orderedEntries
        assertEquals(BottomLeftAction.entries.size, ordered.size)
        assertEquals(BottomLeftAction.entries.toSet(), ordered.toSet())
    }

    @Test
    fun profileStatusesCacheRespectsTtlAndLruEviction() {
        val cache = ProfileStatusesCache(maxEntries = 2, ttlMillis = 10_000L)
        val sample = CachedProfileStatuses(
            user = User(id = "u1", name = "测试", avatar = ""),
            items = listOf(Status(id = "s1", mid = "m1", textHtml = "hi", user = null, createdAt = "", source = "", reposts = 0, comments = 0, attitudes = 0)),
            sinceId = "cursor_1",
            end = false,
            cachedAtMs = 1_000L,
        )
        cache.put("v:u1", sample)
        cache.put("v:u2", sample.copy(sinceId = "cursor_2"))
        // Touch u1 so u2 becomes the eldest entry
        assertEquals("cursor_1", cache.get("v:u1", nowMs = 2_000L)?.sinceId)
        cache.put("v:u3", sample.copy(sinceId = "cursor_3"))

        assertNull(cache.get("v:u2", nowMs = 3_000L))
        assertEquals("cursor_1", cache.get("v:u1", nowMs = 3_000L)?.sinceId)
        assertEquals("cursor_3", cache.get("v:u3", nowMs = 3_000L)?.sinceId)
        // Expired after TTL
        assertNull(cache.get("v:u1", nowMs = 20_000L))
    }

    @Test
    fun shareHelpersFormatUrlAndParagraphBreaks() {
        val status = Status(
            id = "1001",
            mid = "5001",
            textHtml = "第一段<br/>第二段<p>第三段 <a href=\"https://weibo.com\">#话题#</a></p>",
            user = User(id = "u1", name = "作者", avatar = ""),
            createdAt = "",
            source = "",
            reposts = 0,
            comments = 0,
            attitudes = 0,
        )
        assertEquals("https://m.weibo.cn/detail/5001", buildWeiboShareUrl(status))
        assertEquals("https://m.weibo.cn/detail/1001", buildWeiboShareUrl(status.copy(mid = "")))
        assertEquals("第一段\n第二段\n第三段 #话题#", formatShareBodyText(status.textHtml))
    }

    @Test
    fun shareDateFormatterAlwaysEmitsAbsoluteDates() {
        // 2026-11-27 18:00:00 +0800
        val fixedNow = 1795687200000L
        val rfcDate = formatShareDateTime("Fri Nov 27 17:42:00 +0800 2026", fixedNow)
        assertTrue("Expected yyyy-MM-dd HH:mm, got $rfcDate", Regex("""^\d{4}-\d{2}-\d{2} \d{2}:\d{2}$""").matches(rfcDate))
        assertFalse(rfcDate.contains("今天"))
        assertFalse(rfcDate.contains("分钟前"))

        val todayRel = formatShareDateTime("今天 09:05", fixedNow)
        assertTrue("Expected absolute date for 今天, got $todayRel", todayRel.endsWith(" 09:05"))
        assertFalse(todayRel.contains("今天"))

        val yesterdayRel = formatShareDateTime("昨天 22:15", fixedNow)
        assertTrue("Expected absolute date for 昨天, got $yesterdayRel", yesterdayRel.endsWith(" 22:15"))
        assertFalse(yesterdayRel.contains("昨天"))

        val justNow = formatShareDateTime("刚刚", fixedNow)
        assertTrue("Expected yyyy-MM-dd HH:mm for 刚刚, got $justNow", Regex("""^\d{4}-\d{2}-\d{2} \d{2}:\d{2}$""").matches(justNow))

        val masthead = formatShareMastheadDate("2026-11-27 17:42:00", fixedNow)
        assertEquals("2026.11.27", masthead)

        val rich = buildShareRichText("晚霞很美 #秋日扫街# @Cobo客户端", Color.Blue)
        assertEquals(2, rich.spanStyles.size)
        assertEquals("#秋日扫街#", rich.text.substring(rich.spanStyles[0].start, rich.spanStyles[0].end))
        assertEquals("@Cobo客户端", rich.text.substring(rich.spanStyles[1].start, rich.spanStyles[1].end))

        val base = Density(density = 3.0f, fontScale = 1.1f)
        assertEquals(base, resolveSharePosterDensity(base, containerWidthPx = 960, targetWidthDp = null))
        val wider = resolveSharePosterDensity(base, containerWidthPx = 960, targetWidthDp = 480)
        assertEquals(2.0f, wider.density, 0.001f)
        assertEquals(1.1f, wider.fontScale, 0.001f)
        val clampedHigh = resolveSharePosterDensity(base, containerWidthPx = 960, targetWidthDp = 9999)
        assertEquals(960f / ShareWidthMaxDp, clampedHigh.density, 0.001f)
        val clampedLow = resolveSharePosterDensity(base, containerWidthPx = 960, targetWidthDp = 100)
        assertEquals(960f / ShareWidthMinDp, clampedLow.density, 0.001f)

        val html = """看这个 <a href="https://example.com/a">网页链接</a> 和 [微笑] <img alt="[可爱]" src="https://face.t.sinajs.cn/cute.png"/> 还有 https://cobo.app/docs #话题#"""
        val (shareAnnotated, inlineMap) = buildShareWeiboAnnotated(
            html = html,
            linkColor = Color.Blue,
            prefixAuthor = "原博主",
            emojiUrlOf = { if (it == "[微笑]") "https://face.t.sinajs.cn/smile.png" else null },
        )
        assertTrue("Expected 2 inline emojis, got ${inlineMap.keys}", inlineMap.size >= 2)
        val styledPieces = shareAnnotated.spanStyles.map {
            shareAnnotated.text.substring(it.start, it.end)
        }
        assertTrue("Expected @原博主 highlighted, got $styledPieces", "@原博主" in styledPieces)
        assertTrue("Expected 网页链接 highlighted, got $styledPieces", "网页链接" in styledPieces)
        assertTrue("Expected bare URL highlighted, got $styledPieces", "https://cobo.app/docs" in styledPieces)
        assertTrue("Expected #话题# highlighted, got $styledPieces", "#话题#" in styledPieces)
    }

    @Test
    fun retweetImageCompactUsesNineGridTileSizing() {
        assertEquals(ImageGridLayout(totalSlotsPerRow = 3, itemsPerRow = 3), resolveImageGridLayout(1, true))
        assertEquals(ImageGridLayout(totalSlotsPerRow = 3, itemsPerRow = 3), resolveImageGridLayout(2, true))
        assertEquals(ImageGridLayout(totalSlotsPerRow = 3, itemsPerRow = 3), resolveImageGridLayout(3, true))
        assertEquals(ImageGridLayout(totalSlotsPerRow = 3, itemsPerRow = 2), resolveImageGridLayout(4, true))
        assertEquals(ImageGridLayout(totalSlotsPerRow = 3, itemsPerRow = 3), resolveImageGridLayout(9, true))

        assertEquals(ImageGridLayout(totalSlotsPerRow = 2, itemsPerRow = 2), resolveImageGridLayout(1, false))
        assertEquals(ImageGridLayout(totalSlotsPerRow = 2, itemsPerRow = 2), resolveImageGridLayout(2, false))
        assertEquals(ImageGridLayout(totalSlotsPerRow = 2, itemsPerRow = 2), resolveImageGridLayout(4, false))
        assertEquals(ImageGridLayout(totalSlotsPerRow = 3, itemsPerRow = 3), resolveImageGridLayout(5, false))
    }

    @Test
    fun shareFullImageAspectRatioPreservesLongAndWideImages() {
        // 长图 (1080x5400 = 0.2) 在完整图像模式下保持 0.2，关闭时收紧到 0.65
        assertEquals(0.2f, resolveShareImageAspectRatio(1080f, 5400f, fullImage = true), 0.001f)
        assertEquals(0.65f, resolveShareImageAspectRatio(1080f, 5400f, fullImage = false), 0.001f)
        // 超宽图 (4000x1000 = 4.0) 在完整图像模式下保持 4.0，关闭时收紧到 1.9
        assertEquals(4.0f, resolveShareImageAspectRatio(4000f, 1000f, fullImage = true), 0.001f)
        assertEquals(1.9f, resolveShareImageAspectRatio(4000f, 1000f, fullImage = false), 0.001f)
        // 极端比例兜底与缺省尺寸回落
        assertEquals(0.08f, resolveShareImageAspectRatio(100f, 5000f, fullImage = true), 0.001f)
        assertEquals(6.0f, resolveShareImageAspectRatio(9000f, 1000f, fullImage = true), 0.001f)
        assertEquals(1.45f, resolveShareImageAspectRatio(0f, 0f, fullImage = true), 0.001f)
    }

    @Test
    fun overNineImageDisplayModeResolvesVisibleAndOverflowCounts() {
        assertEquals(ImageGridDisplaySpec(9, 0), resolveImageGridDisplay(9, OverNineImageDisplayMode.CollapseNine))
        assertEquals(ImageGridDisplaySpec(9, 0), resolveImageGridDisplay(9, OverNineImageDisplayMode.CollapseWithCount))
        assertEquals(ImageGridDisplaySpec(9, 0), resolveImageGridDisplay(9, OverNineImageDisplayMode.ExpandAll))

        assertEquals(ImageGridDisplaySpec(9, 0), resolveImageGridDisplay(14, OverNineImageDisplayMode.CollapseNine))
        assertEquals(ImageGridDisplaySpec(9, 5), resolveImageGridDisplay(14, OverNineImageDisplayMode.CollapseWithCount))
        assertEquals(ImageGridDisplaySpec(14, 0), resolveImageGridDisplay(14, OverNineImageDisplayMode.ExpandAll))

        // 列表接口把 pics 截断成 9 张但 pic_num=14 时，外层仍能算出 +5，且不会在全部展开模式下越界读取第 10~14 张
        assertEquals(ImageGridDisplaySpec(9, 0), resolveImageGridDisplay(9, OverNineImageDisplayMode.CollapseNine, totalCount = 14))
        assertEquals(ImageGridDisplaySpec(9, 5), resolveImageGridDisplay(9, OverNineImageDisplayMode.CollapseWithCount, totalCount = 14))
        assertEquals(ImageGridDisplaySpec(9, 5), resolveImageGridDisplay(9, OverNineImageDisplayMode.ExpandAll, totalCount = 14))
        assertEquals(ImageGridDisplaySpec(14, 0), resolveImageGridDisplay(14, OverNineImageDisplayMode.ExpandAll, totalCount = 14))
    }

    @Test
    fun statusParseRetainsPicNumWhenTimelineTruncatesPicsToNine() {
        val picsJson = (1..9).joinToString(",") { i ->
            """{"pid":"pid$i","url":"https://wx1.sinaimg.cn/orj360/pid$i.jpg"}"""
        }
        val idsJson = (1..9).joinToString(",") { i -> "\"pid$i\"" }
        val payload = JSONObject(
            """{"idstr":"5359504029128076","text":"多图","pic_num":14,"pics":[$picsJson],"pic_ids":[$idsJson]}""",
        )
        val status = Status.from(payload)!!
        assertEquals(9, status.pics.size)
        assertEquals(14, status.picNum)

        val textOnly = Status.from(JSONObject("""{"idstr":"5359504029128077","text":"纯文字","pic_num":0}"""))!!
        assertEquals(0, textOnly.pics.size)
        assertEquals(0, textOnly.picNum)

        val detail = status.copy(
            pics = (1..14).map { i -> Pic(thumb = "https://wx1.sinaimg.cn/orj360/pid$i.jpg", large = "https://wx1.sinaimg.cn/large/pid$i.jpg", pid = "pid$i") },
            picNum = 14,
        )
        val merged = mergeDetailStatusWithSeeded(detail, status)!!
        assertEquals(14, merged.pics.size)
        assertEquals(14, merged.picNum)

        val mergedReverse = mergeDetailStatusWithSeeded(status, detail)!!
        assertEquals(14, mergedReverse.pics.size)
        assertEquals(14, mergedReverse.picNum)
    }

    @Test
    fun picsOfAppendsRemainingPicIdsWhenPicsArrayIsCappedAtNine() {
        val picsJson = (1..9).joinToString(",") { i ->
            """{"pid":"pid$i","url":"https://wx1.sinaimg.cn/orj360/pid$i.jpg"}"""
        }
        val idsJson = (1..12).joinToString(",") { i -> "\"pid$i\"" }
        val payload = JSONObject("""{"pics":[$picsJson],"pic_ids":[$idsJson]}""")
        val parsed = picsOf(payload)
        assertEquals(12, parsed.size)
        assertEquals("pid10", parsed[9].pid)
        assertEquals("pid12", parsed[11].pid)
    }

    @Test
    fun picsOfAppendsPicInfosWhenPicsArrayIsCappedWithoutPicIds() {
        val picsJson = (1..9).joinToString(",") { i ->
            """{"pid":"pid$i","url":"https://wx1.sinaimg.cn/orj360/pid$i.jpg"}"""
        }
        val infosJson = (1..11).joinToString(",") { i ->
            """"pid$i":{"thumbnail":{"url":"https://wx1.sinaimg.cn/orj360/pid$i.jpg"}}"""
        }
        val payload = JSONObject("""{"pics":[$picsJson],"pic_infos":{$infosJson}}""")
        val parsed = picsOf(payload)
        assertEquals(11, parsed.size)
        assertEquals("pid10", parsed[9].pid)
        assertEquals("pid11", parsed[10].pid)
    }

    @Test
    fun localBackupRoundTripsRetweetImageCompact() {
        val bundle = LocalBackupBundle(
            exportedAt = 1234L,
            appVersion = "1.2.11",
            settings = SettingsBackup(
                retweetImageCompact = true,
                singleImageSquareCrop = true,
                overNineImageDisplayModeKey = OverNineImageDisplayMode.CollapseWithCount.key,
            ),
        )
        val decoded = decodeLocalBackupJson(encodeLocalBackupJson(bundle))
        assertEquals(true, decoded.settings?.retweetImageCompact)
        assertEquals(true, decoded.settings?.singleImageSquareCrop)
        assertEquals(OverNineImageDisplayMode.CollapseWithCount.key, decoded.settings?.overNineImageDisplayModeKey)
    }

    @Test
    fun resolveBottomBarAccessoriesMatchesEachTabMode() {
        val defaultOrder = BottomBarItem.DefaultOrder

        // 首页（tab = 0）：保留左右两个融合球，左下角为固定快捷操作
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.PinnedAction,
                showStartAccessory = true,
                showEndAccessory = true,
            ),
            resolveBottomBarAccessories(tab = 0, guest = false, messagesAsNotifications = false, itemOrder = defaultOrder),
        )

        // 访客态消息页（tab = 1, guest = true）：无通知能力，保留常规融合球
        assertEquals(
            BottomLeftBallMode.PinnedAction,
            resolveBottomBarAccessories(tab = 1, guest = true, messagesAsNotifications = false, itemOrder = defaultOrder).leftMode,
        )

        // 关闭「消息页左下角融合球」后：登录态消息页（含嵌入通知模式）隐藏左圆钮且去掉左侧占位，不影响首页与访客态
        val messagesHiddenSpec = resolveBottomBarAccessories(
            tab = 1,
            guest = false,
            messagesAsNotifications = false,
            itemOrder = defaultOrder,
            showMessagesBottomLeftBall = false,
        )
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.Hidden,
                showStartAccessory = false,
                showEndAccessory = true,
            ),
            messagesHiddenSpec,
        )
        assertEquals(false, messagesHiddenSpec.mountStartSlot)
        assertEquals(true, messagesHiddenSpec.mountEndSlot)

        val embeddedHiddenSpec = resolveBottomBarAccessories(
            tab = 1,
            guest = false,
            messagesAsNotifications = true,
            itemOrder = defaultOrder,
            showMessagesBottomLeftBall = false,
        )
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.Hidden,
                showStartAccessory = false,
                showEndAccessory = false,
            ),
            embeddedHiddenSpec,
        )
        assertEquals(true, embeddedHiddenSpec.mountStartSlot)
        assertEquals(true, embeddedHiddenSpec.mountEndSlot)

        // 「我」页默认两侧均隐藏时保持左右槽位挂载并收起，主胶囊维持紧凑居中不拉宽
        val profileDefaultSpec = resolveBottomBarAccessories(
            tab = 2,
            guest = false,
            messagesAsNotifications = false,
            itemOrder = defaultOrder,
            profileBottomLeftSearch = false,
        )
        assertEquals(false, profileDefaultSpec.showStartAccessory)
        assertEquals(false, profileDefaultSpec.showEndAccessory)
        assertEquals(true, profileDefaultSpec.mountStartSlot)
        assertEquals(true, profileDefaultSpec.mountEndSlot)

        assertEquals(
            BottomLeftBallMode.PinnedAction,
            resolveBottomBarAccessories(
                tab = 0,
                guest = false,
                messagesAsNotifications = false,
                itemOrder = defaultOrder,
                showMessagesBottomLeftBall = false,
            ).leftMode,
        )
        assertEquals(
            BottomLeftBallMode.PinnedAction,
            resolveBottomBarAccessories(
                tab = 1,
                guest = true,
                messagesAsNotifications = false,
                itemOrder = defaultOrder,
                showMessagesBottomLeftBall = false,
            ).leftMode,
        )

        // 左侧开启时保留原有槽位挂载策略（含右侧自动收起时保持主胶囊居中）
        val embeddedShownSpec = resolveBottomBarAccessories(
            tab = 1,
            guest = false,
            messagesAsNotifications = true,
            itemOrder = defaultOrder,
            showMessagesBottomLeftBall = true,
        )
        assertEquals(true, embeddedShownSpec.mountStartSlot)
        assertEquals(true, embeddedShownSpec.mountEndSlot)

        // 关闭「首页左下角融合球」后：首页与访客态消息页隐藏左圆钮且不影响右圆钮
        val homeHiddenSpec = resolveBottomBarAccessories(
            tab = 0,
            guest = false,
            messagesAsNotifications = false,
            itemOrder = defaultOrder,
            showHomeBottomLeftBall = false,
        )
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.Hidden,
                showStartAccessory = false,
                showEndAccessory = true,
            ),
            homeHiddenSpec,
        )
        assertEquals(false, homeHiddenSpec.mountStartSlot)
        assertEquals(true, homeHiddenSpec.mountEndSlot)
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.Hidden,
                showStartAccessory = false,
                showEndAccessory = true,
            ),
            resolveBottomBarAccessories(
                tab = 1,
                guest = true,
                messagesAsNotifications = false,
                itemOrder = defaultOrder,
                showHomeBottomLeftBall = false,
            ),
        )

        // 关闭「首页左下角融合球」不影响消息页「更多」圆钮与「我」页搜索球开关
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.NotificationsMoreMenu,
                showStartAccessory = true,
                showEndAccessory = true,
            ),
            resolveBottomBarAccessories(
                tab = 1,
                guest = false,
                messagesAsNotifications = false,
                itemOrder = defaultOrder,
                showHomeBottomLeftBall = false,
            ),
        )
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.NotificationsMoreMenu,
                showStartAccessory = true,
                showEndAccessory = false,
            ),
            resolveBottomBarAccessories(
                tab = 1,
                guest = false,
                messagesAsNotifications = true,
                itemOrder = defaultOrder,
                showHomeBottomLeftBall = false,
            ),
        )
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.SettingsSearch,
                showStartAccessory = true,
                showEndAccessory = false,
            ),
            resolveBottomBarAccessories(
                tab = 2,
                guest = false,
                messagesAsNotifications = false,
                itemOrder = defaultOrder,
                profileBottomLeftSearch = true,
                showHomeBottomLeftBall = false,
            ),
        )
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.Hidden,
                showStartAccessory = false,
                showEndAccessory = false,
            ),
            resolveBottomBarAccessories(
                tab = 2,
                guest = false,
                messagesAsNotifications = false,
                itemOrder = defaultOrder,
                profileBottomLeftSearch = false,
                showHomeBottomLeftBall = false,
            ),
        )

        // 消息页（私信模式）：左下角切换为通知更多菜单，右下角保留发微博融合球
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.NotificationsMoreMenu,
                showStartAccessory = true,
                showEndAccessory = true,
            ),
            resolveBottomBarAccessories(tab = 1, guest = false, messagesAsNotifications = false, itemOrder = defaultOrder),
        )

        // 通知页（嵌入通知模式）：左下角为更多菜单，右下角去掉发微博融合球
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.NotificationsMoreMenu,
                showStartAccessory = true,
                showEndAccessory = false,
            ),
            resolveBottomBarAccessories(tab = 1, guest = false, messagesAsNotifications = true, itemOrder = defaultOrder),
        )

        // 自定义底栏把导航标签放到第 4 位时，嵌入通知页不误隐该导航球
        val customOrder = listOf(BottomBarItem.Publish, BottomBarItem.Profile, BottomBarItem.Feed, BottomBarItem.Messages)
        assertTrue(
            resolveBottomBarAccessories(tab = 1, guest = false, messagesAsNotifications = true, itemOrder = customOrder).showEndAccessory,
        )

        // 我的页面（tab = 2）默认开关均为关闭：隐藏左下角快捷搜索球；右下角仅当为「发微博」时收起，自定义到导航项时不收起且不换位
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.Hidden,
                showStartAccessory = false,
                showEndAccessory = false,
            ),
            resolveBottomBarAccessories(tab = 2, guest = false, messagesAsNotifications = false, itemOrder = defaultOrder),
        )
        val profileTrailingOrder = listOf(
            BottomBarItem.Publish,
            BottomBarItem.Messages,
            BottomBarItem.Feed,
            BottomBarItem.Profile,
        )
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Publish, BottomBarItem.Messages, BottomBarItem.Feed),
                trailingItem = BottomBarItem.Profile,
                leftMode = BottomLeftBallMode.Hidden,
                showStartAccessory = false,
                showEndAccessory = true,
            ),
            resolveBottomBarAccessories(tab = 2, guest = false, messagesAsNotifications = false, itemOrder = profileTrailingOrder),
        )
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Publish, BottomBarItem.Profile, BottomBarItem.Feed),
                trailingItem = BottomBarItem.Messages,
                leftMode = BottomLeftBallMode.Hidden,
                showStartAccessory = false,
                showEndAccessory = true,
            ),
            resolveBottomBarAccessories(tab = 2, guest = false, messagesAsNotifications = false, itemOrder = customOrder),
        )

        // 开启「我页左下角快捷搜索融合球」后恢复设置搜索球
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                leftMode = BottomLeftBallMode.SettingsSearch,
                showStartAccessory = true,
                showEndAccessory = false,
            ),
            resolveBottomBarAccessories(
                tab = 2,
                guest = false,
                messagesAsNotifications = false,
                itemOrder = defaultOrder,
                profileBottomLeftSearch = true,
            ),
        )
        assertTrue(
            resolveBottomBarAccessories(
                tab = 2,
                guest = true,
                messagesAsNotifications = false,
                itemOrder = profileTrailingOrder,
                profileBottomLeftSearch = true,
            ).let { it.leftMode == BottomLeftBallMode.SettingsSearch && it.showStartAccessory && it.showEndAccessory },
        )

        // 开启「始终显示右下角融合球」后，「我」页和嵌入通知页即使右下角是「发微博」也不再收起
        assertTrue(
            resolveBottomBarAccessories(
                tab = 2,
                guest = false,
                messagesAsNotifications = false,
                itemOrder = defaultOrder,
                alwaysShowEndBall = true,
            ).showEndAccessory,
        )
        assertTrue(
            resolveBottomBarAccessories(
                tab = 1,
                guest = false,
                messagesAsNotifications = true,
                itemOrder = defaultOrder,
                alwaysShowEndBall = true,
            ).showEndAccessory,
        )

        // 移除「消息」后仅保留 3 项时：主栏展示 3 项，右侧独立圆钮自动隐藏（即使开启 alwaysShowEndBall）
        val threeWithoutMessages = listOf(BottomBarItem.Feed, BottomBarItem.Favorites, BottomBarItem.Profile)
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = threeWithoutMessages,
                trailingItem = null,
                trailingItems = emptyList(),
                leftMode = BottomLeftBallMode.PinnedAction,
                showStartAccessory = true,
                showEndAccessory = false,
            ),
            resolveBottomBarAccessories(
                tab = 0,
                guest = false,
                messagesAsNotifications = false,
                itemOrder = threeWithoutMessages,
                alwaysShowEndBall = true,
            ),
        )

        // 选择超过 4 项（最多 10 项）时：前 3 项在主栏，后面最多 7 项全部进入右下角融合球且即使在「我」页也不自动收起
        val sevenTrailingOrder = listOf(
            BottomBarItem.Feed,
            BottomBarItem.Favorites,
            BottomBarItem.Profile,
            BottomBarItem.Publish,
            BottomBarItem.Search,
            BottomBarItem.ReadLater,
            BottomBarItem.History,
            BottomBarItem.HotSearch,
            BottomBarItem.Topic,
            BottomBarItem.Settings,
        )
        assertEquals(
            BottomBarAccessorySpec(
                primaryItems = listOf(BottomBarItem.Feed, BottomBarItem.Favorites, BottomBarItem.Profile),
                trailingItem = BottomBarItem.Publish,
                trailingItems = listOf(
                    BottomBarItem.Publish,
                    BottomBarItem.Search,
                    BottomBarItem.ReadLater,
                    BottomBarItem.History,
                    BottomBarItem.HotSearch,
                    BottomBarItem.Topic,
                    BottomBarItem.Settings,
                ),
                leftMode = BottomLeftBallMode.Hidden,
                showStartAccessory = false,
                showEndAccessory = true,
            ),
            resolveBottomBarAccessories(
                tab = 2,
                guest = false,
                messagesAsNotifications = false,
                itemOrder = sevenTrailingOrder,
                alwaysShowEndBall = false,
            ),
        )
    }

    @Test
    fun notificationTabIconsProvideDistinctVectors() {
        val iconNames = NotificationTab.entries.map { notificationTabIcon(it).name }
        assertEquals(NotificationTab.entries.size, iconNames.distinct().size)
        assertEquals(
            listOf("提及微博", "提及评论", "收到的评论", "发出的评论", "收到的赞", "私信"),
            NotificationTab.entries.map { it.label },
        )
    }

    @Test
    fun settingsEntryGuardPreventsHidingLastReachableEntry() {
        val withoutSettings = listOf(BottomBarItem.Messages, BottomBarItem.Feed, BottomBarItem.Publish)
        assertFalse(hasAccessibleSettingsEntry(withoutSettings, showHomeBottomLeftBall = false))
        assertTrue(hasAccessibleSettingsEntry(withoutSettings, showHomeBottomLeftBall = true))

        // 「我」「设置」「设置搜索」任一保留时均可关闭首页左下角融合球
        assertTrue(hasAccessibleSettingsEntry(BottomBarItem.DefaultOrder, showHomeBottomLeftBall = false))
        assertTrue(hasAccessibleSettingsEntry(withoutSettings + BottomBarItem.Settings, showHomeBottomLeftBall = false))
        assertTrue(hasAccessibleSettingsEntry(withoutSettings + BottomBarItem.SettingsSearch, showHomeBottomLeftBall = false))

        // 保守判定：非直达设置页项不能作为唯一设置入口
        assertFalse(
            hasAccessibleSettingsEntry(
                withoutSettings + BottomBarItem.BottomBarOrderSettings,
                showHomeBottomLeftBall = false,
            ),
        )
        assertFalse(
            hasAccessibleSettingsEntry(
                withoutSettings + BottomBarItem.AnywhereSettings,
                showHomeBottomLeftBall = false,
            ),
        )

        // 超过上限裁切后第 11 项被忽略，不计为有效入口；少于 3 项时不自动补全「我」
        val tenWithoutSettings = listOf(
            BottomBarItem.Messages,
            BottomBarItem.Feed,
            BottomBarItem.Publish,
            BottomBarItem.Refresh,
            BottomBarItem.Search,
            BottomBarItem.Notifications,
            BottomBarItem.HotSearch,
            BottomBarItem.Topic,
            BottomBarItem.Nearby,
            BottomBarItem.Favorites,
        )
        assertFalse(hasAccessibleSettingsEntry(tenWithoutSettings + BottomBarItem.Profile, showHomeBottomLeftBall = false))
        assertFalse(hasAccessibleSettingsEntry(listOf(BottomBarItem.Messages, BottomBarItem.Feed), showHomeBottomLeftBall = false))

        // 底栏移出校验：关闭融合球时禁止移出最后一个设置入口
        assertFalse(
            canApplyBottomBarOrder(
                currentOrder = BottomBarItem.DefaultOrder,
                nextOrder = withoutSettings,
                showHomeBottomLeftBall = false,
            ),
        )
        // 仍保留另一个设置入口或首页左下角融合球开启时允许移出
        assertTrue(
            canApplyBottomBarOrder(
                currentOrder = BottomBarItem.DefaultOrder + BottomBarItem.Settings,
                nextOrder = withoutSettings + BottomBarItem.Settings,
                showHomeBottomLeftBall = false,
            ),
        )
        assertTrue(
            canApplyBottomBarOrder(
                currentOrder = BottomBarItem.DefaultOrder,
                nextOrder = withoutSettings,
                showHomeBottomLeftBall = true,
            ),
        )
        // 若历史配置已处于无入口状态，不阻止继续调整（方便用户腾出槽位加回入口）
        assertTrue(
            canApplyBottomBarOrder(
                currentOrder = withoutSettings + BottomBarItem.Search,
                nextOrder = withoutSettings,
                showHomeBottomLeftBall = false,
            ),
        )
    }

    @Test
    fun shortcutSettingsRequestIsMatchedAndConsumedOnce() {
        App.consumeOpenSettings()
        val initialVersion = App.openSettingsVersion
        assertFalse(App.handleShortcutAction(null))
        assertFalse(App.handleShortcutAction("com.cobo.app.shortcut.unknown"))
        assertEquals(initialVersion, App.openSettingsVersion)
        assertFalse(App.consumeOpenSettings())

        assertTrue(App.handleShortcutAction(App.SHORTCUT_TYPE_SETTINGS))
        assertEquals(initialVersion + 1, App.openSettingsVersion)
        assertTrue(App.consumeOpenSettings())
        assertFalse(App.consumeOpenSettings())
    }
}
