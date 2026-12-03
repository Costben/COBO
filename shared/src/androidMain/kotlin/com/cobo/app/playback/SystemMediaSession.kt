package com.cobo.app.playback

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import com.cobo.app.data.Api
import com.cobo.app.platform.AndroidPlatformHolder
import com.cobo.app.platform.logWarn
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

internal fun shouldSyncSystemMedia(systemMediaEnabled: Boolean, isBoundPlayer: Boolean): Boolean =
    systemMediaEnabled && isBoundPlayer

internal fun shouldEnsurePlaybackService(hasSession: Boolean, serviceAttached: Boolean): Boolean =
    hasSession && !serviceAttached

internal fun shouldPromoteForegroundBeforeStop(startedForeground: Boolean, hasSession: Boolean): Boolean =
    !startedForeground && !hasSession

/**
 * 当前播放器与系统媒体会话之间的唯一桥接点。
 *
 * 播放时把标题、封面、进度同步到 [VideoPlaybackService] 的前台通知与 MediaSession，
 * 让通知栏、锁屏、耳机线控与系统媒体输出都能看到并控制这段视频。
 */
internal object SystemMediaSession {

    private const val TAG = "CoboMedia"
    private const val MAX_ARTWORK_PX = 512
    private const val ARTWORK_CONNECT_TIMEOUT_MS = 8_000
    private const val ARTWORK_READ_TIMEOUT_MS = 10_000

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    var player: Player? = null
        private set

    private var service: VideoPlaybackService? = null

    var title: String = ""
        private set
    var artist: String = ""
        private set
    var isLive: Boolean = false
        private set
    var artwork: Bitmap? = null
        private set

    private var artworkUrl: String = ""
    private var artworkRequestKey: String = ""
    private var artworkInFlightKey: String = ""

    val hasSession: Boolean get() = player != null
    val isPlaying: Boolean get() = player?.isPlaying == true
    val positionMs: Long get() = (player?.currentPosition ?: 0L).coerceAtLeast(0L)
    val durationMs: Long
        get() {
            val raw = player?.duration ?: 0L
            return if (raw > 0L) raw else 0L
        }
    val playbackState: Int get() = player?.playbackState ?: Player.STATE_IDLE

    fun isBoundPlayer(target: Player): Boolean = player === target

    fun bindPlayer(newPlayer: Player) {
        player = newPlayer
    }

    fun updateMetadata(
        title: String,
        artist: String,
        isLive: Boolean,
        artworkUrl: String,
    ) {
        val changed = this.title != title ||
            this.artist != artist ||
            this.isLive != isLive ||
            this.artworkUrl != artworkUrl
        this.title = title
        this.artist = artist
        this.isLive = isLive
        if (this.artworkUrl != artworkUrl) {
            this.artworkUrl = artworkUrl
            artwork = null
            artworkRequestKey = ""
        }
        if (artworkUrl.isNotBlank()) {
            loadArtworkIfNeeded()
        }
        if (changed) notifyStateChanged()
    }

    fun attachService(target: VideoPlaybackService) {
        service = target
    }

    fun detachService(target: VideoPlaybackService) {
        if (service === target) service = null
    }

    fun ensureService() {
        if (!shouldEnsurePlaybackService(hasSession = hasSession, serviceAttached = service != null)) return
        val context = AndroidPlatformHolder.appContext ?: return
        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, VideoPlaybackService::class.java),
            )
        }.onFailure {
            logWarn(TAG, "startForegroundService failed", it)
        }
    }

    fun notifyStateChanged() {
        mainHandler.post { service?.refresh() }
    }

    fun play() {
        val target = player ?: return
        target.play()
        notifyStateChanged()
    }

    fun pause() {
        val target = player ?: return
        target.pause()
        notifyStateChanged()
    }

    fun togglePlayPause() {
        val target = player ?: return
        if (target.isPlaying) target.pause() else target.play()
        notifyStateChanged()
    }

    fun seekTo(positionMs: Long) {
        val target = player ?: return
        if (isLive) return
        val upper = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        target.seekTo(positionMs.coerceIn(0L, upper))
        notifyStateChanged()
    }

    fun seekBy(deltaMs: Long) {
        if (isLive) return
        seekTo(positionMs + deltaMs)
    }

    fun releasePlayer(target: Player) {
        if (player !== target) return
        player = null
        title = ""
        artist = ""
        isLive = false
        artwork = null
        artworkUrl = ""
        artworkRequestKey = ""
        artworkInFlightKey = ""
        val active = service
        if (active != null) {
            mainHandler.post { active.stopPlayback() }
        }
    }

    private fun loadArtworkIfNeeded() {
        val url = artworkUrl
        val key = title + "|" + url
        if (artworkRequestKey == key && artwork != null) return
        if (artworkInFlightKey == key) return
        artworkInFlightKey = key
        Thread({
            val bitmap = runCatching { downloadArtwork(url) }.getOrNull()
            mainHandler.post {
                if (artworkInFlightKey == key) artworkInFlightKey = ""
                if (artworkUrl != url) return@post
                artworkRequestKey = key
                artwork = bitmap
                service?.refresh()
            }
        }, "cobo-media-artwork").apply { isDaemon = true }.start()
    }

    private fun downloadArtwork(url: String): Bitmap? {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = ARTWORK_CONNECT_TIMEOUT_MS
            readTimeout = ARTWORK_READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", Api.WEB_UA)
            setRequestProperty("Referer", "https://weibo.com/")
        }
        return try {
            val bytes = connection.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_ARTWORK_PX) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        } finally {
            connection.disconnect()
        }
    }
}
