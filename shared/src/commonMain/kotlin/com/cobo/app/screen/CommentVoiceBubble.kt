package com.cobo.app.screen

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cobo.app.App
import com.cobo.app.data.CommentAudio
import com.cobo.app.platform.PlatformVideoPlayer
import io.github.suqi8.coui.kmp.basic.Text
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlinx.coroutines.delay

/** 评论区语音单例播放器：同一时刻只播一条，复用平台 ExoPlayer / AVPlayer。 */
internal object CommentVoicePlayer {
    private var player: PlatformVideoPlayer? = null
    var activeCommentId by mutableStateOf<String?>(null)
        private set

    fun toggle(commentId: String, audio: CommentAudio) {
        if (activeCommentId == commentId) {
            stop()
            return
        }
        stop()
        val p = PlatformVideoPlayer()
        player = p
        activeCommentId = commentId
        p.setMedia(
            url = audio.url,
            headers = mapOf("Referer" to "https://weibo.com/"),
            looping = false,
            muted = false,
            autoPlay = true,
        )
    }

    fun checkState(commentId: String) {
        if (activeCommentId != commentId) return
        val p = player ?: return
        val err = p.errorMessage
        if (err != null) {
            App.toast("语音播放失败")
            stop()
            return
        }
        if (p.isEnded) {
            stop()
        }
    }

    fun stop() {
        activeCommentId = null
        player?.let {
            it.stop()
            it.release()
        }
        player = null
    }
}

@Composable
internal fun CommentVoiceBubble(
    commentId: String,
    audio: CommentAudio,
    modifier: Modifier = Modifier,
) {
    val scheme = COUITheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val playing = CommentVoicePlayer.activeCommentId == commentId
    val durationSec = ((audio.durationMs + 999L) / 1000L).coerceAtLeast(1L)

    LaunchedEffect(playing, commentId) {
        if (!playing) return@LaunchedEffect
        while (CommentVoicePlayer.activeCommentId == commentId) {
            CommentVoicePlayer.checkState(commentId)
            delay(180L)
        }
    }

    val phase = if (playing) {
        val transition = rememberInfiniteTransition(label = "voice_wave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "voice_wave_phase",
        ).value
    } else {
        3f
    }

    val tint = if (playing) scheme.primary else scheme.onSurface
    val bg = if (playing) scheme.primary.copy(alpha = 0.12f) else scheme.surfaceContainerHigh
    val borderColor = if (playing) scheme.primary.copy(alpha = 0.45f) else scheme.onSurface.copy(alpha = 0.12f)
    val bubbleWidth = (88 + (durationSec.coerceAtMost(30L).toInt() * 4)).dp

    Row(
        modifier = modifier
            .height(34.dp)
            .width(bubbleWidth)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(0.75.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                CommentVoicePlayer.toggle(commentId, audio)
            }
            .padding(horizontal = 12.dp)
            .testTag("comment_voice_$commentId"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        VoiceWaveGlyph(color = tint, level = phase)
        Spacer(Modifier.width(8.dp))
        Text(
            text = "${durationSec}\"",
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = tint,
        )
    }
}

@Composable
private fun VoiceWaveGlyph(color: Color, level: Float) {
    Canvas(modifier = Modifier.size(16.dp)) {
        val cx = size.width * 0.22f
        val cy = size.height / 2f
        val stroke = 1.6.dp.toPx()
        // 内核圆点
        drawCircle(color = color, radius = 1.6.dp.toPx(), center = Offset(cx, cy))
        val active = level.toInt()
        for (i in 1..2) {
            val alpha = if (active >= i) 1f else 0.25f
            val r = (i * 4.2f).dp.toPx()
            drawArc(
                color = color.copy(alpha = alpha),
                startAngle = -42f,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
    }
}
