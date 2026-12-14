package com.cobo.app.screen

import androidx.compose.ui.unit.dp
import com.cobo.app.data.HotItem
import com.cobo.app.data.HotLink
import com.cobo.app.data.HotLocationAction
import com.cobo.app.data.HotSection
import com.cobo.app.platform.parseUrlQueryParamFallback
import com.cobo.app.platform.parseUrlQueryParamsFallback
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HotListPresentationTest {
    @Test
    fun cachedCitySectionTracksCurrentPermissionAndKeepsOtherLinks() {
        val prompt = HotLink("开启定位，实时获取本地看点", HotLocationAction)
        val more = HotLink("查看更多同城热搜", "sinaweibo://pageinfo?containerid=city")
        val city = HotSection("同城热搜", "", more, listOf(HotItem("本地词条", "")), listOf(more, prompt))
        assertEquals(city.copy(links = listOf(more)), city.visibleForLocationPermission(true))
        assertEquals(city, city.visibleForLocationPermission(false))
        assertNull(HotSection("", "", prompt, emptyList(), listOf(prompt)).visibleForLocationPermission(true))
    }

    @Test
    fun formatsCountsAndPreservesNonNumericDetails() {
        assertEquals("2.6万次", formatHotDetail("同城热度 26010 | @时点视频"))
        assertEquals("6233次", formatHotDetail("同城热度 6233｜@都市快报"))
        assertEquals("5780次", formatHotDetail("同城热度 5780"))
        assertEquals("同城热度待更新 | @来源", formatHotDetail("同城热度待更新 | @来源"))
        assertEquals("综艺 39.2万次", formatHotDetail("综艺 391543"))
        assertEquals("5980次", formatHotDetail("5980"))
        assertEquals("热度飙升", formatHotDetail("热度飙升"))
        assertEquals("00:00登顶", formatHotDetail("00:00登顶"))
    }

    @Test
    fun usesServerFlagAndSupportsTextOnlyResponses() {
        fun badge(file: String, label: String = "") =
            hotBadgeLabel(HotItem("词条", "", label = label, badgeUrl = "https://simg.s.weibo.com/moter/flags/$file"))
        assertEquals("新", badge("1_0.png?v=1"))
        assertEquals("热", badge("2_0.png"))
        assertEquals("爆", badge("4_0.png"))
        assertEquals("↑", badge("32_0.png"))
        assertEquals("爆", badge("", "爆"))
        assertEquals("", badge(""))
    }

    @Test
    fun standardAndCroppedFlagsHaveTheSameVisibleSizeAcrossBoards() {
        for ((id, label) in mapOf(1 to "新", 2 to "热", 4 to "爆", 8 to "同城", 16 to "沸", 32 to "↑")) {
            val base = "https://simg.s.weibo.com/moter/flags/${id}_0"
            val standard = "$base.png?v=1"
            val cropped = "${base}_small.png#badge"
            assertEquals(0.dp, hotBadgeImageInset(standard))
            assertEquals(label, hotBadgeLabel(HotItem("", "", badgeUrl = standard)))
            assertEquals(14.dp, 24.dp - hotBadgeImageInset(cropped) * 2)
            assertEquals(label, hotBadgeLabel(HotItem("", "", badgeUrl = cropped)))
        }
        assertEquals(5.dp, hotBadgeImageInset("//simg.s.weibo.com/moter/flags/99_0_small.png?v=1"))
        assertEquals(0.dp, hotBadgeImageInset("https://example.com/icon.png?name=_small.png"))
    }

    @Test
    fun followsContainerDestinationWithItsOriginalParameters() {
        val link = HotLink("查看更多同城热搜", "sinaweibo://pageinfo?containerid=106003type%3D25%26filter_type%3Dregion&extparam=seat%3D1%26more%3D1")
        val page = requireNotNull(HotListPage.from(link))
        assertEquals("同城热搜", page.title)
        assertEquals("106003type=25&filter_type=region", page.cid)
        assertEquals("seat=1&more=1", page.extparam)
        val webPage = requireNotNull(HotListPage.from(link.copy(scheme = link.scheme.replace("sinaweibo://pageinfo", "https://m.weibo.cn/p/index"))))
        assertEquals(page.cid, webPage.cid)
        assertEquals(page.extparam, webPage.extparam)
        assertNull(HotListPage.from(HotLink("其他容器", "https://m.weibo.cn/p/index?containerid=100808abc")))
        assertNull(HotListPage.from(HotLink("规则", "https://m.s.weibo.com/vtopic/datadescription?tab=rank")))
    }

    @Test
    fun fallbackQueryParserHandlesUnencodedCustomSchemes() {
        val scheme = "sinaweibo://pageinfo?containerid=106003type%3D25%26filter_type%3Dregion&extparam=title=同城热搜|more=1#sec"
        assertEquals("106003type=25&filter_type=region", parseUrlQueryParamFallback(scheme, "containerid"))
        assertEquals("title=同城热搜|more=1", parseUrlQueryParamFallback(scheme, "extparam"))
        assertEquals(
            mapOf(
                "containerid" to "106003type=25&filter_type=region",
                "extparam" to "title=同城热搜|more=1",
            ),
            parseUrlQueryParamsFallback(scheme),
        )
    }
}
