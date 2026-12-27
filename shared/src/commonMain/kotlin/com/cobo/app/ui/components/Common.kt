package com.cobo.app.ui.components

import com.cobo.app.App
import com.cobo.app.platform.copyToClipboard
import com.cobo.app.platform.currentTimeMillis
import kotlinx.coroutines.delay
import com.cobo.app.platform.formatDecimal

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import com.cobo.app.ui.LocalCurrentNavEntry
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.compose.asPainter
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.size.Precision
import com.cobo.app.data.Membership
import com.cobo.app.data.VerifiedKind
import com.cobo.app.ui.LocalDualPaneBottomBarClearance
import com.cobo.app.ui.LocalFeedCardAlpha
import com.cobo.app.ui.isDarkTheme
import io.github.suqi8.coui.kmp.basic.ButtonDefaults
import io.github.suqi8.coui.kmp.basic.CardDefaults
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefresh
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshDefaults
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshState
import io.github.suqi8.coui.kmp.basic.PreciseClickState
import io.github.suqi8.coui.kmp.basic.preciseClickAnchor
import io.github.suqi8.coui.kmp.basic.FullPagePullToRefreshTexts
import io.github.suqi8.coui.kmp.basic.FullPageRefreshState
import io.github.suqi8.coui.kmp.basic.fullPagePullToRefreshColors
import io.github.suqi8.coui.kmp.basic.rememberFullPagePullToRefreshState
import io.github.suqi8.coui.kmp.basic.HighlightedIconButton
import io.github.suqi8.coui.kmp.basic.HighlightedIconButtonDefaults
import io.github.suqi8.coui.kmp.basic.Icon
import io.github.suqi8.coui.kmp.basic.SearchBarActionButton
import io.github.suqi8.coui.kmp.basic.SmallTitle
import io.github.suqi8.coui.kmp.basic.SwipeRevealDefaults
import io.github.suqi8.coui.kmp.basic.SwipeRevealStyle
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.basic.TextButton
import io.github.suqi8.coui.kmp.core.ExperimentalCOUIApi
import io.github.suqi8.coui.kmp.icon.COUIIcons
import io.github.suqi8.coui.kmp.icon.extended.Back
import io.github.suqi8.coui.kmp.squircle.SquircleShape
import io.github.suqi8.coui.kmp.squircle.isSquircleEnabled
import io.github.suqi8.coui.kmp.squircle.squircleBackground
import io.github.suqi8.coui.kmp.theme.COUITheme
import io.github.suqi8.coui.kmp.theme.LocalContentColor

/**
 * 轻量信息流 / 评论卡片容器：保持与 COUI [io.github.suqi8.coui.kmp.basic.Card] 完全一致的
 * `GroupCornerRadius`、`GroupWeight`（G2 连续圆角曲线）与 `surfaceContainer` 配色，
 * 但通过 `squircleBackground` 直接绘制圆角底色，省去整卡 `CompositingStrategy.Offscreen`
 * 离屏 `saveLayer` 与 `BlendMode.DstIn` 蒙版开销。
 */
@Composable
fun CoboFeedCardSurface(
    modifier: Modifier = Modifier,
    insideMargin: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    preciseClickState: PreciseClickState? = null,
    overlayColor: Color = Color.Transparent,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val interactive = onClick != null || onLongClick != null
    val interactionSource = if (interactive) remember { MutableInteractionSource() } else null
    val pressed by if (interactionSource != null) {
        interactionSource.collectIsPressedAsState()
    } else {
        remember { mutableStateOf(false) }
    }
    val baseColor = if (pressed) scheme.surfaceContainerHigh else scheme.surfaceContainer
    val cardAlpha = LocalFeedCardAlpha.current.coerceIn(0.1f, 1f)
    val bgColor = if (cardAlpha < 0.999f) {
        val effectiveAlpha = if (pressed) (cardAlpha + 0.08f).coerceAtMost(1f) else cardAlpha
        baseColor.copy(alpha = baseColor.alpha * effectiveAlpha)
    } else {
        baseColor
    }
    val effectiveBgColor = if (overlayColor.alpha > 0.001f) {
        overlayColor.compositeOver(bgColor)
    } else {
        bgColor
    }
    CompositionLocalProvider(LocalContentColor provides scheme.onSurfaceContainer) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .squircleBackground(
                    color = effectiveBgColor,
                    cornerRadius = CardDefaults.GroupCornerRadius,
                    weight = CardDefaults.GroupWeight,
                )
                .then(
                    if (preciseClickState != null) {
                        Modifier.preciseClickAnchor(preciseClickState)
                    } else {
                        Modifier
                    },
                )
                .then(
                    when {
                        onLongClick != null -> Modifier.combinedClickable(
                            interactionSource = interactionSource,
                            indication = null,
                            hapticFeedbackEnabled = false,
                            onClick = onClick ?: {},
                            onLongClick = onLongClick,
                        )
                        onClick != null -> Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            onClick = onClick,
                        )
                        else -> Modifier
                    },
                )
                .padding(insideMargin),
            content = content,
        )
    }
}

/** C1: 卡片绒球侧滑样式，采用大号方圆按钮并与微博普通卡片圆角保持一致。 */
@OptIn(ExperimentalCOUIApi::class)
@Composable
fun coboCardSwipeRevealStyle(): SwipeRevealStyle = SwipeRevealDefaults.largeActionStyle(
    cornerRadius = CardDefaults.GroupCornerRadius,
    cornerWeight = CardDefaults.GroupWeight,
    containerColor = CardDefaults.defaultColors().color,
)

private val SinaAvatarHostRegex = Regex("""^(tvax|tva|wx)\d+\.sinaimg\.cn$""", RegexOption.IGNORE_CASE)

/**
 * 归一化微博头像缓存键：列表与详情接口会为同一张头像签发不同的 `Expires`/`ssig` 查询串或
 * `tvax1..4` CDN 子域，按路径归一化后打开详情页直接命中内存缓存，避免头像闪灰重载。
 */
internal fun canonicalAvatarCacheKey(url: String): String {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return ""
    val withoutFragment = trimmed.substringBefore('#')
    val schemeEnd = withoutFragment.indexOf("://")
    if (schemeEnd <= 0) return "avatar:$withoutFragment"
    val afterScheme = withoutFragment.substring(schemeEnd + 3)
    val pathStart = afterScheme.indexOf('/')
    if (pathStart <= 0) return "avatar:$withoutFragment"
    val host = afterScheme.substring(0, pathStart).lowercase()
    val pathWithQuery = afterScheme.substring(pathStart)
    val pathOnly = pathWithQuery.substringBefore('?')
    val hostMatch = SinaAvatarHostRegex.matchEntire(host)
    if (hostMatch != null && pathOnly.length > 1) {
        return "avatar:${hostMatch.groupValues[1].lowercase()}.sinaimg.cn$pathOnly"
    }
    return "avatar:$withoutFragment"
}

/**
 * 提取新浪头像末尾文件名作为同一用户的跨清晰度关联键，例如把列表页 `crop...180/006abc.jpg` 与
 * 详情页升级后的 `avatar_hd` 关联到同一视觉实体，切换分辨率期间继续沿用已加载位图避免闪灰。
 */
internal fun canonicalAvatarMediaId(url: String): String? {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return null
    val withoutFragment = trimmed.substringBefore('#')
    val schemeEnd = withoutFragment.indexOf("://")
    if (schemeEnd <= 0) return null
    val afterScheme = withoutFragment.substring(schemeEnd + 3)
    val pathStart = afterScheme.indexOf('/')
    if (pathStart <= 0) return null
    val host = afterScheme.substring(0, pathStart).lowercase()
    if (!SinaAvatarHostRegex.matches(host)) return null
    val pathOnly = afterScheme.substring(pathStart).substringBefore('?')
    val fileName = pathOnly.substringAfterLast('/').trim()
    if (fileName.isEmpty() || !fileName.contains('.')) return null
    if (fileName.startsWith("default_avatar_", ignoreCase = true)) return null
    return fileName
}

internal object AvatarMemoryKeyCache {
    private const val MaxEntries = 256
    private val entries = LinkedHashMap<String, MemoryCache.Key>()

    fun get(cacheKey: String): MemoryCache.Key? {
        val hit = entries.remove(cacheKey) ?: return null
        entries[cacheKey] = hit
        return hit
    }

    fun put(cacheKey: String, key: MemoryCache.Key) {
        entries.remove(cacheKey)
        entries[cacheKey] = key
        while (entries.size > MaxEntries) {
            val oldest = entries.keys.firstOrNull() ?: break
            entries.remove(oldest)
        }
    }

    fun clear() {
        entries.clear()
    }
}

private const val AvatarDecodeSizePx = 256

@Composable
fun Avatar(
    url: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    verifiedKind: VerifiedKind = VerifiedKind.None,
) {
    val scheme = COUITheme.colorScheme
    val platformContext = LocalPlatformContext.current
    val cacheKey = remember(url) { url?.takeIf { it.isNotBlank() }?.let(::canonicalAvatarCacheKey) }
    val mediaId = remember(url) { url?.takeIf { it.isNotBlank() }?.let(::canonicalAvatarMediaId) }

    var lastLoadedCacheKey by remember { mutableStateOf<String?>(null) }
    var lastLoadedMediaId by remember { mutableStateOf<String?>(null) }
    var lastMemoryCacheKey by remember { mutableStateOf<MemoryCache.Key?>(null) }
    var lastPainter by remember { mutableStateOf<Painter?>(null) }
    var loadedUrlForCacheKey by remember { mutableStateOf<String?>(null) }

    SideEffect {
        if (url.isNullOrBlank() && (lastLoadedCacheKey != null || lastPainter != null)) {
            lastLoadedCacheKey = null
            lastLoadedMediaId = null
            lastMemoryCacheKey = null
            lastPainter = null
            loadedUrlForCacheKey = null
        }
    }

    val effectiveUrl = when {
        url.isNullOrBlank() -> null
        cacheKey != null && cacheKey == lastLoadedCacheKey && loadedUrlForCacheKey != null -> loadedUrlForCacheKey
        else -> url
    }

    // 展开详情页进场第 2 帧即会被 ExitSnapshotHost 冻结为静态纹理；同步先从内存缓存取 Painter
    // 并在首帧直接绘制，保证信息流已加载过的头像在详情页第 0 帧即就位，不出现短暂灰圈闪烁。
    val syncCachedPainter = remember(cacheKey, mediaId, platformContext) {
        if (cacheKey == null) {
            null
        } else {
            val memoryCache = SingletonImageLoader.get(platformContext).memoryCache
            val candidateKeys = buildList {
                AvatarMemoryKeyCache.get(cacheKey)?.let(::add)
                add(MemoryCache.Key(cacheKey))
                mediaId?.let { AvatarMemoryKeyCache.get("media:$it") }?.let(::add)
            }
            candidateKeys.firstNotNullOfOrNull { key ->
                memoryCache?.get(key)?.image?.asPainter(platformContext)
            }
        }
    }

    val request = remember(effectiveUrl, cacheKey, platformContext) {
        if (effectiveUrl.isNullOrBlank()) {
            null
        } else {
            val placeholderKey = if (cacheKey == null) {
                null
            } else {
                AvatarMemoryKeyCache.get(cacheKey)
                    ?: (if (mediaId != null && mediaId == lastLoadedMediaId) lastMemoryCacheKey else null)
                    ?: mediaId?.let { AvatarMemoryKeyCache.get("media:$it") }
                    ?: MemoryCache.Key(cacheKey)
            }
            ImageRequest.Builder(platformContext)
                .data(effectiveUrl)
                .size(AvatarDecodeSizePx, AvatarDecodeSizePx)
                .precision(Precision.INEXACT)
                .apply {
                    if (cacheKey != null) {
                        memoryCacheKey(cacheKey)
                        diskCacheKey(cacheKey)
                    }
                    placeholderKey?.let { placeholderMemoryCacheKey(it) }
                }
                .build()
        }
    }

    var asyncLoaded by remember(request) { mutableStateOf(false) }
    val isSameAvatarAsLast = cacheKey != null &&
        (cacheKey == lastLoadedCacheKey || (mediaId != null && mediaId == lastLoadedMediaId))
    val displayFallbackPainter: Painter? = syncCachedPainter ?: if (isSameAvatarAsLast) lastPainter else null

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(scheme.surfaceContainerHigh),
        ) {
            if (displayFallbackPainter != null && !asyncLoaded) {
                Image(
                    painter = displayFallbackPainter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (request != null) {
                AsyncImage(
                    model = request,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onSuccess = { state ->
                        val memoryKey = state.result.memoryCacheKey
                        if (memoryKey != null) {
                            lastMemoryCacheKey = memoryKey
                            if (cacheKey != null) {
                                AvatarMemoryKeyCache.put(cacheKey, memoryKey)
                            }
                            if (mediaId != null) {
                                AvatarMemoryKeyCache.put("media:$mediaId", memoryKey)
                            }
                        }
                        lastPainter = state.painter
                        lastLoadedCacheKey = cacheKey
                        lastLoadedMediaId = mediaId
                        loadedUrlForCacheKey = effectiveUrl
                        asyncLoaded = true
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (verifiedKind != VerifiedKind.None) {
            val badgeSize = (size.value * 0.36f).coerceIn(10f, 20f).dp
            VerifiedBadge(
                kind = verifiedKind,
                size = badgeSize,
                modifier = Modifier.align(Alignment.BottomEnd),
            )
        }
    }
}

private val VerifiedGoldBg = Color(0xFFFFA000)
private val VerifiedBlueBg = Color(0xFF2B90FF)
private val GenderMaleTint = Color(0xFF207EF0)
private val GenderFemaleTint = Color(0xFFE6427D)

/** 微博蓝V / 金V 圆形认证角标：外圈留一圈浅色描边与头像隔开，内绘白色居中 V 字。 */
@Composable
fun VerifiedBadge(
    modifier: Modifier = Modifier,
    size: Dp = 14.dp,
    kind: VerifiedKind = VerifiedKind.Gold,
    ringColor: Color = COUITheme.colorScheme.surfaceContainer,
) {
    val showVerified = runCatching { com.cobo.app.App.settings.showVerifiedBadge }.getOrDefault(true)
    if (kind == VerifiedKind.None || !showVerified) return
    val fill = if (kind == VerifiedKind.Blue) VerifiedBlueBg else VerifiedGoldBg
    Canvas(modifier = modifier.size(size)) {
        val radius = this.size.minDimension / 2f
        drawCircle(color = ringColor, radius = radius)
        val strokeRing = (this.size.minDimension * 0.08f).coerceAtLeast(1.dp.toPx())
        drawCircle(color = fill, radius = (radius - strokeRing).coerceAtLeast(1f))
        val w = this.size.width
        val h = this.size.height
        val vPath = Path().apply {
            moveTo(w * 0.31f, h * 0.34f)
            lineTo(w * 0.50f, h * 0.70f)
            lineTo(w * 0.69f, h * 0.34f)
        }
        drawPath(
            path = vPath,
            color = Color.White,
            style = Stroke(
                width = (this.size.minDimension * 0.145f).coerceAtLeast(1.3.dp.toPx()),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/** 认证文案行前的轻量圆形 V 图标，浅底高对比，兼容浅深色主题与蓝/黄 V。 */
@Composable
fun VerifiedMiniIcon(
    kind: VerifiedKind,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
) {
    val isBlue = kind == VerifiedKind.Blue
    val tint = if (isBlue) Color(0xFF207EF0) else Color(0xFFE5860D)
    val bg = if (isBlue) VerifiedBlueBg.copy(alpha = 0.15f) else VerifiedGoldBg.copy(alpha = 0.18f)
    Canvas(modifier = modifier.size(size)) {
        drawCircle(color = bg, radius = this.size.minDimension / 2f)
        val w = this.size.width
        val h = this.size.height
        val vPath = Path().apply {
            moveTo(w * 0.30f, h * 0.33f)
            lineTo(w * 0.50f, h * 0.71f)
            lineTo(w * 0.70f, h * 0.33f)
        }
        drawPath(
            path = vPath,
            color = tint,
            style = Stroke(
                width = (this.size.minDimension * 0.145f).coerceAtLeast(1.2.dp.toPx()),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
    }
}

/** 性别圆形微徽章：与 [VerifiedMiniIcon] 同一套纯色淡底 + 同色矢量符号，不用渐变与白底符号。 */
@Composable
fun GenderBadge(
    gender: String,
    modifier: Modifier = Modifier,
    size: Dp = 15.dp,
) {
    val showGender = runCatching { com.cobo.app.App.settings.showGenderBadge }.getOrDefault(true)
    if (!showGender) return
    val isMale = when (gender) {
        "m" -> true
        "f" -> false
        else -> return
    }
    val tint = if (isMale) GenderMaleTint else GenderFemaleTint
    val label = if (isMale) "男" else "女"
    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = label }
            .testTag(if (isMale) "profile_gender_male" else "profile_gender_female"),
    ) {
        val w = this.size.width
        val h = this.size.height
        val radius = this.size.minDimension / 2f
        drawCircle(color = tint.copy(alpha = 0.15f), radius = radius)
        val strokeWidth = (this.size.minDimension * 0.105f).coerceAtLeast(1.1.dp.toPx())
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        // 符号整体缩到圆内约 62%，留出足够的底色边距。
        val k = 0.78f
        fun px(v: Float) = w * (0.5f + (v - 0.5f) * k)
        fun py(v: Float) = h * (0.5f + (v - 0.5f) * k)
        if (isMale) {
            val cx = px(0.42f)
            val cy = py(0.58f)
            val r = w * 0.205f * k
            drawCircle(color = tint, radius = r, center = Offset(cx, cy), style = stroke)
            val diag = r * 0.7071f
            drawLine(
                color = tint,
                start = Offset(cx + diag, cy - diag),
                end = Offset(px(0.78f), py(0.22f)),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            val arrow = Path().apply {
                moveTo(px(0.58f), py(0.22f))
                lineTo(px(0.78f), py(0.22f))
                lineTo(px(0.78f), py(0.42f))
            }
            drawPath(path = arrow, color = tint, style = stroke)
        } else {
            val cx = px(0.50f)
            val cy = py(0.40f)
            val r = w * 0.205f * k
            drawCircle(color = tint, radius = r, center = Offset(cx, cy), style = stroke)
            drawLine(
                color = tint,
                start = Offset(cx, cy + r),
                end = Offset(cx, py(0.83f)),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset(px(0.35f), py(0.71f)),
                end = Offset(px(0.65f), py(0.71f)),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }
    }
}

internal val CompactBadgeHeight = 14.dp
internal val RegularBadgeHeight = 16.dp

/** VIP / 关注标记 / 粉丝兜底徽标共用的连续曲率圆角形状。 */
@Composable
internal fun badgeShape(compact: Boolean): Shape {
    val squircleEnabled = isSquircleEnabled()
    val radius = if (compact) 4.dp else 5.dp
    return remember(squircleEnabled, radius) {
        SquircleShape(
            cornerRadius = radius,
            squircleEnabled = squircleEnabled,
            capsuleCircleBlend = false,
        )
    }
}

private data class MemberBadgeStyle(
    val background: Color,
    val content: Color,
    val tag: String,
    val prefix: String,
)

/** 微博会员标识：VIP / SVIP / VVIP，并附上实际等级数字（如 SVIP10、VVIP2、VIP3）。 */
@Composable
fun MemberBadge(
    membership: Membership,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    rank: Int = 0,
    height: Dp = if (compact) CompactBadgeHeight else RegularBadgeHeight,
) {
    val showVip = runCatching { com.cobo.app.App.settings.showVipLevel }.getOrDefault(true)
    if (!showVip) return
    val style = when (membership) {
        Membership.None -> return
        Membership.Vip -> MemberBadgeStyle(MemberVipRed, Color.White, "vip_badge_vip", "VIP")
        Membership.Svip -> MemberBadgeStyle(MemberSvipRed, Color.White, "vip_badge_svip", "SVIP")
        Membership.Vvip -> MemberBadgeStyle(MemberVvipBg, MemberVvipGold, "vip_badge_vvip", "VVIP")
    }
    val text = if (rank > 0) "${style.prefix}$rank" else style.prefix
    val shape = badgeShape(compact)
    Box(
        modifier = modifier
            .height(height)
            .background(style.background, shape)
            .padding(horizontal = if (compact) 4.dp else 5.dp)
            .testTag(style.tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = if (compact) 8.sp else 9.sp,
            lineHeight = if (compact) 8.sp else 9.sp,
            fontWeight = FontWeight.Bold,
            color = style.content,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** 微博会员的品牌红；超级会员用更深的一档，VVIP 用黑金，三档并排一眼分开。 */
private val MemberVipRed = Color(0xFFE6162D)
private val MemberSvipRed = Color(0xFFC4000B)
private val MemberVvipBg = Color(0xFF231F20)
private val MemberVvipGold = Color(0xFFF5D17A)

/**
 * 复用 ColorOS 下拉刷新（`FullPagePullToRefresh`）的转圈进度条样式：
 * 无底环、270° 单段圆弧、两端圆角半球帽（[StrokeCap.Round]），按 1000ms 线性旋转一周。
 */
@Composable
fun CoboRefreshSpinner(
    modifier: Modifier = Modifier,
    color: Color = COUITheme.colorScheme.primary,
    size: Dp = 26.dp,
    strokeWidth: Dp = Dp.Unspecified,
) {
    val transition = rememberInfiniteTransition(label = "cobo_refresh_spinner")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cobo_refresh_spinner_angle",
    )
    Canvas(modifier = modifier.size(size)) {
        val widthPx = if (strokeWidth != Dp.Unspecified) {
            strokeWidth.toPx()
        } else {
            this.size.minDimension / 10f
        }
        drawArc(
            color = color,
            startAngle = -90f + rotation,
            sweepAngle = 270f,
            useCenter = false,
            topLeft = Offset(widthPx / 2f, widthPx / 2f),
            size = ComposeSize(this.size.width - widthPx, this.size.height - widthPx),
            style = Stroke(width = widthPx, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
        CoboRefreshSpinner()
    }
}

@Composable
fun rememberCoboShimmerProgress(): State<Float> {
    val navEntry = LocalCurrentNavEntry.current
    if (navEntry?.transitionBusy == true) {
        return remember { mutableFloatStateOf(0.35f) }
    }
    val transition = rememberInfiniteTransition(label = "cobo_skeleton_shimmer")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "cobo_skeleton_shimmer_progress",
    )
}

@Composable
fun rememberCoboShimmerColors(): Pair<Color, Color> {
    val scheme = COUITheme.colorScheme
    val dark = isDarkTheme()
    return remember(scheme.onSurface, dark) {
        val base = scheme.onSurface.copy(alpha = if (dark) 0.08f else 0.065f)
        val highlight = scheme.onSurface.copy(alpha = if (dark) 0.165f else 0.025f)
        base to highlight
    }
}

fun Modifier.shimmerPlaceholder(
    shape: Shape,
    progress: State<Float>,
    colors: Pair<Color, Color>,
): Modifier = clip(shape).drawBehind {
    val bandWidth = 140.dp.toPx()
    val travel = 480.dp.toPx()
    val startX = -bandWidth + progress.value * travel
    drawRect(
        brush = Brush.linearGradient(
            colors = listOf(colors.first, colors.second, colors.first),
            start = Offset(startX, 0f),
            end = Offset(startX + bandWidth, 54.dp.toPx()),
        ),
    )
}

@Composable
fun EmptyState(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val scheme = COUITheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 56.dp, horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(44.dp), tint = scheme.onSurfaceSecondary)
            Spacer(Modifier.height(12.dp))
        }
        Text(
            text = text,
            color = scheme.onSurfaceSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun ErrorState(
    message: String,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit,
) {
    val scheme = COUITheme.colorScheme
    val diagMarker = "\n诊断："
    val splitIdx = message.indexOf(diagMarker)
    val headline = if (splitIdx >= 0) message.substring(0, splitIdx).trim() else message
    val diagnostic = if (splitIdx >= 0) message.substring(splitIdx + 1).trim() else ""
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = 48.dp, horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = headline,
            color = scheme.onSurfaceSecondary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
        if (diagnostic.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = diagnostic,
                color = scheme.onSurfaceSecondary.copy(alpha = 0.72f),
                fontSize = 12.sp,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(12.dp))
        if (diagnostic.isNotBlank()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(text = "重试", onClick = onRetry)
                TextButton(
                    text = "复制报错",
                    onClick = {
                        copyToClipboard(message, "error")
                        App.toast("已复制报错信息")
                    },
                )
            }
        } else {
            TextButton(text = "重试", onClick = onRetry)
        }
    }
}

/**
 * 分组小标题，直接用 COUI [SmallTitle]。
 *
 * 它贴着下面那张卡片走，不站在两张卡片中间：在 8dp 项间距的列表里默认上留白 16dp、下留白 0dp，
 * 与上一组卡片的视觉距离是 24dp，与自己这一组只有 8dp。页面最顶上第一个分组传 `topPadding = 4.dp`，
 * 紧跟在页头卡片后面的传 `8.dp`。
 */
@Composable
fun SectionTitle(
    text: String,
    modifier: Modifier = Modifier,
    horizontalPadding: Dp = 16.dp,
    topPadding: Dp = 16.dp,
    bottomPadding: Dp = 0.dp,
) {
    SmallTitle(
        text = text,
        modifier = modifier,
        insideMargin = PaddingValues(
            start = horizontalPadding,
            top = topPadding,
            end = horizontalPadding,
            bottom = bottomPadding,
        ),
    )
}

@Composable
fun ActionIcon(
    icon: ImageVector,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = COUITheme.colorScheme.onSurfaceSecondary,
    /** 只读流里按钮留着给人看计数，但不响应点击。 */
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    val color = if (enabled) tint else tint.copy(alpha = 0.38f)
    val squircleEnabled = isSquircleEnabled()
    val shape = remember(squircleEnabled) { SquircleShape(8.dp, squircleEnabled = squircleEnabled) }
    Row(
        modifier = modifier
            .clip(shape)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, contentDescription ?: text.ifBlank { null }, Modifier.size(17.dp), tint = color)
        if (text.isNotBlank()) {
            Text(text, fontSize = 12.sp, color = color)
        }
    }
}

/** 开关/状态类操作统一触觉反馈：开启用 [HapticFeedbackType.ToggleOn]，取消用 [HapticFeedbackType.ToggleOff]。 */
internal fun HapticFeedback.performToggleFeedback(activeAfter: Boolean) {
    performHapticFeedback(if (activeAfter) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
}

/**
 * 顶栏文字按钮：高度与 [BackIconButton] 的正圆一致（40dp）。
 *
 * 复用搜索栏「取消」那个 [SearchBarActionButton] 的形状与光效——同一份胶囊、同一圈焦散外光
 * （裁在胶囊外侧，不会照亮内部）、同一套按下动效。底色换成 [HighlightedIconButton] 圆形材质的
 * 那份取样色：两者在顶栏左右并排时深度一致，不会一边深一边浅。
 */
@Composable
fun TopBarTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    SearchBarActionButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = toolbarMaterialFill(),
    )
}

/** 顶栏材质底色：和返回键的圆形底同一份材质，取它中心那一档。 */
@Composable
private fun toolbarMaterialFill(): Color =
    // 圆形底是中心深、边沿浅的径向渐变，眼睛读的是它中间那一片；胶囊铺平取中心色，并排时看着一样深。
    HighlightedIconButtonDefaults.fillCenter(COUITheme.colorScheme.background.luminance() < 0.5f)
        .copy(alpha = HighlightedIconButtonDefaults.FillAlpha)

@Composable
fun BackIconButton(onClick: () -> Unit) {
    HighlightedIconButton(onClick = onClick) {
        Icon(COUIIcons.Back, "返回", Modifier.size(24.dp))
    }
}

@Composable
fun ClickableRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        content()
    }
}

fun fmtCount(value: Int): String {
    if (value <= 0) return "0"
    if (value < 10000) return value.toString()
    if (value >= 100_000_000) {
        val yi = value / 100_000_000.0
        return if (yi >= 100) "${yi.toInt()}亿" else "${formatDecimal(yi, 1)}亿"
    }
    val wan = value / 10000.0
    return if (wan >= 100) "${wan.toInt()}万" else "${formatDecimal(wan, 1)}万"
}

val FullPageRefreshTexts = FullPagePullToRefreshTexts(
    pulling = "下拉刷新",
    thresholdReached = "松开刷新",
    refreshing = "刷新中…",
    complete = "刷新完成",
)

/** How long the success hint stays up before the page rebounds. */
const val FullPageRefreshHoldMillis = 150L

/** Keep the refreshing flag visible to COUI even if the request finishes within one frame. */
internal suspend fun withMinimumRefreshDuration(refresh: suspend () -> Unit) {
    val startedAt = currentTimeMillis()
    refresh()
    val remaining = 48L - (currentTimeMillis() - startedAt)
    if (remaining > 0) delay(remaining)
}

/**
 * 协调 COUI [FullPagePullToRefresh] 的「松手即刻发请求 + 等归位动画播完」生命周期：
 *
 * COUI 在手指越过阈值松手时会先播放最长 500ms 的归位动画（`ThresholdReached -> Refreshing`），
 * 之后才触发 `onRefresh`。本门控在观察到 `ThresholdReached -> Refreshing` 时立刻通知外部发起请求，
 * 同时通过 [effectiveRefreshing] 把刷新状态维持到归位回调到达，避免快网下错过状态跳变或重复请求。
 */
internal class ImmediatePullRefreshGate {
    private var prevState: FullPageRefreshState = FullPageRefreshState.Idle

    var awaitingReleaseCallback by mutableStateOf(false)
        private set

    fun effectiveRefreshing(externalRefreshing: Boolean): Boolean =
        externalRefreshing || awaitingReleaseCallback

    /** 返回是否应立即预触发一次刷新请求。 */
    fun onPullStateChanged(
        nextState: FullPageRefreshState,
        externalRefreshing: Boolean,
    ): Boolean {
        val wasThreshold = prevState == FullPageRefreshState.ThresholdReached
        prevState = nextState
        if (nextState == FullPageRefreshState.Refreshing) {
            if (wasThreshold && !externalRefreshing && !awaitingReleaseCallback) {
                awaitingReleaseCallback = true
                return true
            }
            return false
        }
        awaitingReleaseCallback = false
        return false
    }

    /** COUI 归位动画完成后回调：返回是否需要由该回调兜底发起刷新（未预触发时为 true）。 */
    fun onContainerReleaseCallback(): Boolean {
        if (awaitingReleaseCallback) {
            awaitingReleaseCallback = false
            return false
        }
        return true
    }

    fun reset() {
        awaitingReleaseCallback = false
        prevState = FullPageRefreshState.Idle
    }
}

@Composable
fun CoboFullPagePullToRefresh(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: FullPagePullToRefreshState = rememberFullPagePullToRefreshState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    completeHoldDurationMillis: Long = FullPageRefreshHoldMillis,
    colors: FullPagePullToRefreshColors = fullPagePullToRefreshColors(),
    refreshThreshold: Dp = FullPagePullToRefreshDefaults.refreshThreshold,
    refreshTexts: FullPagePullToRefreshTexts = FullPageRefreshTexts,
    onSettled: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val gate = remember(state) { ImmediatePullRefreshGate() }
    val currentIsRefreshing by rememberUpdatedState(isRefreshing)
    val currentOnRefresh by rememberUpdatedState(onRefresh)
    val currentOnSettled by rememberUpdatedState(onSettled)

    LaunchedEffect(state, state.refreshState) {
        val shouldStart = gate.onPullStateChanged(state.refreshState, currentIsRefreshing)
        if (shouldStart) {
            currentOnRefresh()
        } else if (state.refreshState != FullPageRefreshState.Refreshing) {
            currentOnSettled()
        }
    }

    DisposableEffect(state) {
        onDispose {
            gate.reset()
            currentOnSettled()
        }
    }

    FullPagePullToRefresh(
        isRefreshing = gate.effectiveRefreshing(isRefreshing),
        onRefresh = {
            if (gate.onContainerReleaseCallback()) {
                currentOnRefresh()
            }
            currentOnSettled()
        },
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
        completeHoldDurationMillis = completeHoldDurationMillis,
        colors = colors,
        refreshThreshold = refreshThreshold,
        refreshTexts = refreshTexts,
        content = content,
    )
}

@Composable
fun navBottomPadding(): Dp =
    androidx.compose.foundation.layout.WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding() + LocalDualPaneBottomBarClearance.current

@Composable
fun systemNavigationBarHeight(): Dp {
    val fallback = androidx.compose.foundation.layout.WindowInsets.navigationBars
        .asPaddingValues()
        .calculateBottomPadding()
    return maxOf(fallback, 20.dp)
}
