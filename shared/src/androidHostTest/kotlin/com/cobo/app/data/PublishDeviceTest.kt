package com.cobo.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** C36: 覆盖自定义发帖设备模式解析、标准微博格式、签名参数覆盖与桌面转发参数构建。 */
class PublishDeviceTest {

    @Test
    fun defaultAndWeiboWebModesDoNotOverrideClientUa() {
        val defaultCfg = PublishDeviceConfig()
        assertEquals(PublishDeviceMode.Default, defaultCfg.mode)
        assertFalse(defaultCfg.usesDesktopWebChannel)
        assertNull(defaultCfg.resolveClientUa(WeiboClientProtocol.V16))
        assertEquals("跟随当前设备（默认）", formatPublishDeviceSummary(defaultCfg))

        val webCfg = PublishDeviceConfig(mode = PublishDeviceMode.WeiboWeb)
        assertTrue(webCfg.usesDesktopWebChannel)
        assertNull(webCfg.resolveClientUa(WeiboClientProtocol.V16))
        assertEquals("微博网页版", formatPublishDeviceSummary(webCfg))
    }

    @Test
    fun genericAndroidAndPresetModesBuildProtocolMatchedClientUa() {
        val genericV16 = PublishDeviceConfig(mode = PublishDeviceMode.GenericAndroid)
            .resolveClientUa(WeiboClientProtocol.V16)!!
        assertEquals("Android-Android__weibo__16.12.2__android__android15", genericV16.uaParam)
        assertEquals("Android_15_weibo_16.12.2_android", genericV16.headerUa)

        val genericLegacy = PublishDeviceConfig(mode = PublishDeviceMode.GenericAndroid)
            .resolveClientUa(WeiboClientProtocol.LEGACY_V11)!!
        assertEquals("Android-Android__weibo__11.6.3__android__android13", genericLegacy.uaParam)
        assertEquals("Android_13_weibo_11.6.3_android", genericLegacy.headerUa)

        val presetCfg = PublishDeviceConfig(mode = PublishDeviceMode.Preset, presetKey = "oneplus_13")
        val presetUa = presetCfg.resolveClientUa(WeiboClientProtocol.V16)!!
        assertEquals("OnePlus-PJZ110__weibo__16.12.2__android__android15", presetUa.uaParam)
        assertEquals("PJZ110_15_weibo_16.12.2_android", presetUa.headerUa)
        assertEquals("一加 13", formatPublishDeviceSummary(presetCfg))
    }

    @Test
    fun customModeSupportsBrandModelPlainModelAndStandardWeiboFormat() {
        val brandModel = buildCustomPublishClientUa("Xiaomi-25010PN30C", WeiboClientProtocol.V16)!!
        assertEquals("Xiaomi-25010PN30C__weibo__16.12.2__android__android15", brandModel.uaParam)
        assertEquals("25010PN30C_15_weibo_16.12.2_android", brandModel.headerUa)

        val plainModel = buildCustomPublishClientUa("Pixel 9 Pro", WeiboClientProtocol.V16)!!
        assertEquals("Android-Pixel 9 Pro__weibo__16.12.2__android__android15", plainModel.uaParam)
        assertEquals("Pixel 9 Pro_15_weibo_16.12.2_android", plainModel.headerUa)

        val standardWeibo = buildCustomPublishClientUa(
            "HUAWEI-PLR-AL00__weibo__16.12.2__android__android15",
            WeiboClientProtocol.V16,
        )!!
        assertEquals("HUAWEI-PLR-AL00__weibo__16.12.2__android__android15", standardWeibo.uaParam)
        assertEquals("PLR-AL00_15_weibo_16.12.2_android", standardWeibo.headerUa)

        val iphoneStandard = buildCustomPublishClientUa(
            "Apple-iPhone17,2__weibo__16.12.2__iphone__os18.2",
            WeiboClientProtocol.V16,
        )!!
        assertEquals("Apple-iPhone17,2__weibo__16.12.2__iphone__os18.2", iphoneStandard.uaParam)
        assertEquals("iPhone17,2_18.2_weibo_16.12.2_iphone", iphoneStandard.headerUa)

        assertEquals(
            "自定义 · HUAWEI-PLR-AL00",
            formatPublishDeviceSummary(
                PublishDeviceConfig(
                    mode = PublishDeviceMode.Custom,
                    customValue = "HUAWEI-PLR-AL00__weibo__16.12.2__android__android15",
                ),
            ),
        )
    }

    @Test
    fun customInputValidationRejectsBlankMissingPrefixAndOversize() {
        assertNotNull(validateCustomPublishDeviceInput("   "))
        assertNotNull(validateCustomPublishDeviceInput("__weibo__16.12.2__android__android15"))
        assertNotNull(validateCustomPublishDeviceInput("a".repeat(MaxCustomPublishDeviceLength + 1)))
        assertNull(validateCustomPublishDeviceInput("OnePlus-PJZ110"))
        assertNull(validateCustomPublishDeviceInput("Android-Android__weibo__16.12.2__android__android15"))
    }

    @Test
    fun containerQueryAndBodyPartsApplyPublishUaOverrideBeforeSigning() {
        val override = PublishDeviceConfig(mode = PublishDeviceMode.GenericAndroid)
            .resolveClientUa(WeiboClientProtocol.V16)!!

        val query = ContainerApi.buildQuery(
            path = "statuses/send",
            uid = "123456",
            gsid = "_2A_test",
            aid = "aid_test",
            extra = emptyMap(),
            protocol = WeiboClientProtocol.V16,
            uaOverride = override,
        )
        assertEquals(override.uaParam, query["ua"])
        val unsigned = LinkedHashMap(query).apply { remove("cum") }
        val expectedCum = WeiboNative.cumFrom(
            Api.url("https://api.weibo.cn/2/statuses/send", unsigned).substringAfter("api.weibo.cn"),
        )
        assertEquals(expectedCum, query["cum"])

        val bodyParts = ContainerApi.buildBodyParts(
            uid = "123456",
            gsid = "_2A_test",
            extra = mapOf("content" to "测试"),
            protocol = WeiboClientProtocol.V16,
            uaOverride = override,
        )
        assertEquals(override.uaParam, bodyParts["ua"])
        assertEquals("测试", bodyParts["content"])
    }

    @Test
    fun desktopRepostFormMatchesWeiboWebContract() {
        val basic = buildDesktopRepostForm(
            id = "500123",
            comment = "",
            visible = 0,
            isComment = false,
        )
        assertEquals("500123", basic["id"])
        assertEquals("", basic["comment"])
        assertEquals("0", basic["is_repost"])
        assertEquals("0", basic["comment_ori"])
        assertEquals("0", basic["is_comment"])
        assertEquals("0", basic["visible"])
        assertFalse(basic.containsKey("list_id"))
        assertFalse(basic.containsKey("pic_id"))

        val withOptions = buildDesktopRepostForm(
            id = "500123",
            comment = "",
            visible = 3,
            picIds = listOf("pid_a", "pid_b"),
            listId = "88",
            isComment = true,
        )
        assertEquals("转发微博", withOptions["comment"])
        assertEquals("1", withOptions["is_comment"])
        assertEquals("3", withOptions["visible"])
        assertEquals("88", withOptions["list_id"])
        assertEquals("pid_a,pid_b", withOptions["pic_id"])
    }
}
