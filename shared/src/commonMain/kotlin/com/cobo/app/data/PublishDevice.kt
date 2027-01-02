package com.cobo.app.data

/**
 * C36: 自定义发帖设备模式（Issue #227）。
 * - [Default]：保持原有行为，跟随当前设备与登录通道（C27）；
 * - [GenericAndroid]：仅显示通用安卓手机，不暴露具体设备型号；
 * - [WeiboWeb]：发博与转发走桌面网页通道（`weibo.com`），显示「微博网页版」；
 * - [Preset]：从内置主流机型列表中选择；
 * - [Custom]：自定义机型（支持 `厂商-机型`、纯型号名，或标准微博客户端 UA 格式）。
 */
enum class PublishDeviceMode(val key: String, val label: String) {
    Default("default", "跟随当前设备"),
    GenericAndroid("generic_android", "安卓手机（不显示型号）"),
    WeiboWeb("weibo_web", "微博网页版"),
    Preset("preset", "预设机型"),
    Custom("custom", "自定义机型"),
    ;

    companion object {
        fun fromKey(key: String?): PublishDeviceMode =
            entries.firstOrNull { it.key == key } ?: Default
    }
}

data class PublishDevicePreset(
    val key: String,
    val label: String,
    val manufacturer: String,
    val model: String,
) {
    val deviceIdentifier: String get() = "$manufacturer-$model"
}

val PublishDevicePresets: List<PublishDevicePreset> = listOf(
    PublishDevicePreset("xiaomi_15_ultra", "Xiaomi 15 Ultra", "Xiaomi", "25010PN30C"),
    PublishDevicePreset("xiaomi_15", "Xiaomi 15", "Xiaomi", "24129PN74C"),
    PublishDevicePreset("huawei_mate_70_pro", "HUAWEI Mate 70 Pro", "HUAWEI", "PLR-AL00"),
    PublishDevicePreset("oppo_find_x8_pro", "OPPO Find X8 Pro", "OPPO", "PKC110"),
    PublishDevicePreset("oneplus_13", "一加 13", "OnePlus", "PJZ110"),
    PublishDevicePreset("vivo_x200_pro", "vivo X200 Pro", "vivo", "V2405A"),
    PublishDevicePreset("honor_magic7_pro", "荣耀 Magic7 Pro", "HONOR", "PTP-AN10"),
    PublishDevicePreset("samsung_s25_ultra", "三星 Galaxy S25 Ultra", "samsung", "SM-S9380"),
)

const val DefaultPublishDevicePresetKey: String = "xiaomi_15_ultra"
const val MaxCustomPublishDeviceLength: Int = 120
private const val WEIBO_UA_MARKER: String = "__weibo__"

data class PublishClientUa(
    val uaParam: String,
    val headerUa: String,
)

data class PublishDeviceConfig(
    val mode: PublishDeviceMode = PublishDeviceMode.Default,
    val presetKey: String = DefaultPublishDevicePresetKey,
    val customValue: String = "",
) {
    val usesDesktopWebChannel: Boolean
        get() = mode == PublishDeviceMode.WeiboWeb

    fun normalized(): PublishDeviceConfig {
        val validPresetKey = findPublishDevicePreset(presetKey).key
        val cleanedCustom = sanitizePublishDeviceInput(customValue)
        return copy(
            presetKey = validPresetKey,
            customValue = cleanedCustom,
        )
    }

    /** C36: 解析发布请求覆盖用的客户端 UA；返回 `null` 表示沿用默认设备标识或走网页通道。 */
    fun resolveClientUa(protocol: WeiboClientProtocol = WeiboClientProtocol.V16): PublishClientUa? = when (mode) {
        PublishDeviceMode.Default,
        PublishDeviceMode.WeiboWeb,
        -> null
        PublishDeviceMode.GenericAndroid -> PublishClientUa(
            uaParam = "Android-Android__weibo__${protocol.versionName}__android__android${protocol.uaAndroidRelease}",
            headerUa = "Android_${protocol.uaAndroidRelease}_weibo_${protocol.versionName}_android",
        )
        PublishDeviceMode.Preset -> {
            val preset = findPublishDevicePreset(presetKey)
            PublishClientUa(
                uaParam = "${preset.manufacturer}-${preset.model}__weibo__${protocol.versionName}__android__android${protocol.uaAndroidRelease}",
                headerUa = "${preset.model}_${protocol.uaAndroidRelease}_weibo_${protocol.versionName}_android",
            )
        }
        PublishDeviceMode.Custom -> buildCustomPublishClientUa(customValue, protocol)
    }
}

fun findPublishDevicePreset(key: String?): PublishDevicePreset =
    PublishDevicePresets.firstOrNull { it.key == key } ?: PublishDevicePresets.first()

fun sanitizePublishDeviceInput(raw: String): String =
    raw
        .replace('\r', ' ')
        .replace('\n', ' ')
        .replace('\t', ' ')
        .trim()
        .replace(Regex(" {2,}"), " ")

fun validateCustomPublishDeviceInput(raw: String): String? {
    val cleaned = sanitizePublishDeviceInput(raw)
    if (cleaned.isEmpty()) {
        return "请输入机型（如 Xiaomi-25010PN30C）或标准微博格式"
    }
    if (cleaned.length > MaxCustomPublishDeviceLength) {
        return "内容过长，请控制在 $MaxCustomPublishDeviceLength 个字符以内"
    }
    if (cleaned.any { it.code < 0x20 || it.code == 0x7F }) {
        return "包含无效控制字符，请重新输入"
    }
    val markerIdx = cleaned.indexOf(WEIBO_UA_MARKER, ignoreCase = true)
    if (markerIdx >= 0) {
        val prefix = cleaned.substring(0, markerIdx).trim().trim('-')
        if (prefix.isEmpty()) {
            return "标准微博格式缺少前缀机型（如 Xiaomi-25010PN30C__weibo__16.12.2__android__android15）"
        }
    } else if (cleaned.trim('-').isEmpty()) {
        return "请输入有效的机型名称"
    }
    return null
}

/**
 * C36: 将用户输入转换为发帖请求 `ua` 与 HTTP `User-Agent`：
 * - 若已包含 `__weibo__`（标准微博客户端格式，如 `Xiaomi-25010PN30C__weibo__16.12.2__android__android15`），
 *   则原样作为 `ua` 参数发送，并自动推导对应 `User-Agent` 请求头；
 * - 若为 `厂商-机型`（如 `OnePlus-PJZ110`）或纯型号名（如 `Pixel 9 Pro`、`Android`），
 *   自动拼接为当前协议版本的标准微博客户端 UA 格式。
 */
fun buildCustomPublishClientUa(
    raw: String,
    protocol: WeiboClientProtocol = WeiboClientProtocol.V16,
): PublishClientUa? {
    if (validateCustomPublishDeviceInput(raw) != null) return null
    val cleaned = sanitizePublishDeviceInput(raw)
    val markerIdx = cleaned.indexOf(WEIBO_UA_MARKER, ignoreCase = true)
    if (markerIdx >= 0) {
        val prefix = cleaned.substring(0, markerIdx).trim().trim('-')
        val suffixParts = cleaned.substring(markerIdx + WEIBO_UA_MARKER.length).split("__")
        val ver = suffixParts.getOrNull(0)?.trim()?.takeIf { it.isNotEmpty() } ?: protocol.versionName
        val platform = suffixParts.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() } ?: "android"
        val osSegment = suffixParts.getOrNull(2)?.trim()?.takeIf { it.isNotEmpty() }
        val osVersion = osSegment
            ?.replace(Regex("^(android|os)", RegexOption.IGNORE_CASE), "")
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: protocol.uaAndroidRelease
        val model = prefix.substringAfter('-', prefix).trim().ifBlank { prefix }
        return PublishClientUa(
            uaParam = cleaned,
            headerUa = "${model}_${osVersion}_weibo_${ver}_${platform}",
        )
    }

    val (brandModel, model) = when {
        cleaned.equals("Android", ignoreCase = true) -> "Android-Android" to "Android"
        cleaned.contains('-') -> {
            val brand = cleaned.substringBefore('-').trim()
            val mdl = cleaned.substringAfter('-').trim()
            if (brand.isNotEmpty() && mdl.isNotEmpty()) {
                "$brand-$mdl" to mdl
            } else {
                val fallback = cleaned.trim('-')
                "Android-$fallback" to fallback
            }
        }
        else -> "Android-$cleaned" to cleaned
    }
    return PublishClientUa(
        uaParam = "${brandModel}__weibo__${protocol.versionName}__android__android${protocol.uaAndroidRelease}",
        headerUa = "${model}_${protocol.uaAndroidRelease}_weibo_${protocol.versionName}_android",
    )
}

fun formatPublishDeviceSummary(config: PublishDeviceConfig): String = when (config.mode) {
    PublishDeviceMode.Default -> "跟随当前设备（默认）"
    PublishDeviceMode.GenericAndroid -> "安卓手机（不显示型号）"
    PublishDeviceMode.WeiboWeb -> "微博网页版"
    PublishDeviceMode.Preset -> findPublishDevicePreset(config.presetKey).label
    PublishDeviceMode.Custom -> {
        val cleaned = sanitizePublishDeviceInput(config.customValue)
        if (cleaned.isEmpty()) {
            "自定义机型"
        } else {
            val markerIdx = cleaned.indexOf(WEIBO_UA_MARKER, ignoreCase = true)
            val display = if (markerIdx > 0) cleaned.substring(0, markerIdx).trim() else cleaned
            "自定义 · $display"
        }
    }
}
