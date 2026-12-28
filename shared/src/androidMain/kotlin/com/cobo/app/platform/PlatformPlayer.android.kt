@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.cobo.app.platform

import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media.AudioAttributesCompat
import androidx.media.AudioFocusRequestCompat
import androidx.media.AudioManagerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil3.Image
import com.cobo.app.playback.SystemMediaSession
import com.cobo.app.playback.shouldSyncSystemMedia
import com.cobo.app.shared.R
import java.io.File

internal val movieAudioAttributes: AudioAttributes = AudioAttributes.Builder()
    .setUsage(C.USAGE_MEDIA)
    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
    .build()

@Stable
actual class PlatformVideoPlayer private constructor(
    internal val exoPlayer: ExoPlayer,
    adopted: Boolean,
) {
    actual constructor() : this(
        exoPlayer = ExoPlayer.Builder(AndroidPlatformHolder.requireContext())
            .setAudioAttributes(movieAudioAttributes, false)
            .setWakeMode(C.WAKE_MODE_NONE)
            .build(),
        adopted = false,
    )

    internal companion object {
        /** 接管信息流预览已在播放的 ExoPlayer 实例，全屏打开时直接复用缓冲与进度。 */
        fun adopt(exoPlayer: ExoPlayer): PlatformVideoPlayer =
            PlatformVideoPlayer(exoPlayer = exoPlayer, adopted = true)
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    private var _isPlaying by mutableStateOf(false)
    private var _isBuffering by mutableStateOf(false)
    private var _isEnded by mutableStateOf(false)
    private var _hasRenderedFirstFrame by mutableStateOf(false)
    private var _isPosterReady by mutableStateOf(false)
    private var _isLayerReady by mutableStateOf(false)
    private var surfaceAttached = false
    private var _currentPositionMs by mutableLongStateOf(0L)
    private var _durationMs by mutableLongStateOf(0L)
    private var _bufferedPositionMs by mutableLongStateOf(0L)
    private var _videoWidth by mutableIntStateOf(0)
    private var _videoHeight by mutableIntStateOf(0)
    private var _errorMessage by mutableStateOf<String?>(null)
    private var _isSystemPipActive by mutableStateOf(false)
    internal var lastErrorCode by mutableIntStateOf(0)
        private set

    private var pipListener: ((Boolean) -> Unit)? = null
    private var systemMediaEnabled = false
    private var released = false

    private val ticker = object : Runnable {
        override fun run() {
            if (released) return
            syncPositions()
            mainHandler.postDelayed(this, 200L)
        }
    }

    private val pipStateObserver: (Boolean) -> Unit = { active ->
        _isSystemPipActive = active
        pipListener?.invoke(active)
    }

    private val audioManager: AudioManager? =
        AndroidPlatformHolder.requireContext().getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var focusRequest: AudioFocusRequestCompat? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        mainHandler.post {
            if (released) return@post
            if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
                exoPlayer.pause()
            }
        }
    }

    private fun requestTransientFocus() {
        if (focusRequest != null) return
        val manager = audioManager ?: return
        val request = AudioFocusRequestCompat.Builder(AudioManagerCompat.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributesCompat.Builder()
                    .setUsage(AudioAttributesCompat.USAGE_MEDIA)
                    .setContentType(AudioAttributesCompat.CONTENT_TYPE_MOVIE)
                    .build(),
            )
            .setOnAudioFocusChangeListener(focusListener, mainHandler)
            .build()
        if (AudioManagerCompat.requestAudioFocus(manager, request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focusRequest = request
        }
    }

    private fun abandonFocus() {
        val request = focusRequest ?: return
        focusRequest = null
        audioManager?.let { AudioManagerCompat.abandonAudioFocusRequest(it, request) }
    }

    private fun isSystemMediaActive(): Boolean =
        !released && shouldSyncSystemMedia(systemMediaEnabled, SystemMediaSession.isBoundPlayer(exoPlayer))

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying = isPlaying
            if (isPlaying && systemMediaEnabled && exoPlayer.volume > 0f) requestTransientFocus()
            syncPositions()
            if (isSystemMediaActive()) {
                if (isPlaying) SystemMediaSession.ensureService()
                SystemMediaSession.notifyStateChanged()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _isBuffering = playbackState == Player.STATE_BUFFERING
            _isEnded = playbackState == Player.STATE_ENDED
            syncPositions()
            if (isSystemMediaActive()) {
                SystemMediaSession.notifyStateChanged()
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            syncPositions()
            if (isSystemMediaActive()) {
                SystemMediaSession.notifyStateChanged()
            }
        }

        override fun onRenderedFirstFrame() {
            _hasRenderedFirstFrame = true
            if (surfaceAttached) {
                _isLayerReady = true
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _videoWidth = videoSize.width
                _videoHeight = videoSize.height
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            lastErrorCode = error.errorCode
            _errorMessage = error.localizedMessage ?: "播放失败（${error.errorCodeName}）"
            _isBuffering = false
            _isPlaying = false
        }
    }

    init {
        if (adopted) {
            _isPlaying = exoPlayer.isPlaying
            _isBuffering = exoPlayer.playbackState == Player.STATE_BUFFERING
            _isEnded = exoPlayer.playbackState == Player.STATE_ENDED
            val size = exoPlayer.videoSize
            if (size.width > 0 && size.height > 0) {
                _videoWidth = size.width
                _videoHeight = size.height
            }
            _hasRenderedFirstFrame = _videoWidth > 0 && _videoHeight > 0
            syncPositions()
        }
        exoPlayer.addListener(playerListener)
        AndroidPlatformHolder.addPipListener(pipStateObserver)
        mainHandler.post(ticker)
    }

    private fun syncPositions() {
        runCatching {
            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration.let { if (it > 0L) it else 0L }
            val buf = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            _currentPositionMs = pos
            _durationMs = dur
            _bufferedPositionMs = buf
        }
    }

    actual val isPlaying: Boolean get() = _isPlaying
    actual val isBuffering: Boolean get() = _isBuffering
    actual val isEnded: Boolean get() = _isEnded
    actual val hasRenderedFirstFrame: Boolean get() = _hasRenderedFirstFrame
    actual val isPosterReady: Boolean get() = _isPosterReady
    actual val isLayerReady: Boolean get() = _isLayerReady
    actual val currentPositionMs: Long get() = _currentPositionMs
    actual val durationMs: Long get() = _durationMs
    actual val bufferedPositionMs: Long get() = _bufferedPositionMs
    actual val videoWidth: Int get() = _videoWidth
    actual val videoHeight: Int get() = _videoHeight
    actual val errorMessage: String? get() = _errorMessage
    actual val isSystemPipActive: Boolean get() = _isSystemPipActive

    internal fun attachSurface() {
        surfaceAttached = true
        _isLayerReady = false
    }

    internal fun detachSurface() {
        surfaceAttached = false
        _isLayerReady = false
    }

    actual fun setStillImage(image: Image?) {
        _isPosterReady = image != null
    }

    actual fun configureSystemMedia(
        title: String,
        isLive: Boolean,
        enabled: Boolean,
        artist: String,
        artworkUrl: String,
    ) {
        if (released) return
        systemMediaEnabled = enabled
        exoPlayer.setWakeMode(if (enabled) C.WAKE_MODE_LOCAL else C.WAKE_MODE_NONE)
        if (!enabled) {
            abandonFocus()
            SystemMediaSession.releasePlayer(exoPlayer)
            return
        }
        if (exoPlayer.isPlaying && exoPlayer.volume > 0f) requestTransientFocus()
        SystemMediaSession.bindPlayer(exoPlayer)
        SystemMediaSession.updateMetadata(
            title = title,
            artist = artist,
            isLive = isLive,
            artworkUrl = artworkUrl,
        )
        if (exoPlayer.isPlaying) {
            SystemMediaSession.ensureService()
            SystemMediaSession.notifyStateChanged()
        }
    }

    actual fun setSystemPipStateListener(listener: ((Boolean) -> Unit)?) {
        pipListener = listener
    }

    actual fun startSystemPictureInPicture(): Boolean {
        val ratio = if (_videoWidth > 0 && _videoHeight > 0) {
            _videoWidth.toFloat() / _videoHeight.toFloat()
        } else {
            16f / 9f
        }
        return AndroidPlatformHolder.onRequestSystemPip?.invoke(ratio) ?: false
    }

    actual fun stopSystemPictureInPicture() {
        // Android exits PiP via system UI or Activity transition.
    }

    actual fun setMedia(
        url: String,
        headers: Map<String, String>,
        looping: Boolean,
        muted: Boolean,
        autoPlay: Boolean,
        mimeTypeHint: String,
        startPositionMs: Long,
    ) {
        if (released) return
        val safeStartMs = startPositionMs.coerceAtLeast(0L)
        _errorMessage = null
        lastErrorCode = 0
        _hasRenderedFirstFrame = false
        _isLayerReady = false
        _isEnded = false
        _isBuffering = true
        _currentPositionMs = safeStartMs
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setDefaultRequestProperties(headers)
        val dsFactory = DefaultDataSource.Factory(AndroidPlatformHolder.requireContext(), httpFactory)
        val effectiveMime = mimeTypeHint.ifBlank {
            if (com.cobo.app.screen.isM3u8Stream(url)) MimeTypes.APPLICATION_M3U8 else ""
        }
        val mediaItem = MediaItem.Builder()
            .setUri(url)
            .apply {
                if (effectiveMime.isNotBlank()) {
                    setMimeType(effectiveMime)
                }
            }
            .build()
        val mediaSource = DefaultMediaSourceFactory(dsFactory).createMediaSource(mediaItem)
        exoPlayer.repeatMode = if (looping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        exoPlayer.volume = if (muted) 0f else 1f
        if (safeStartMs > 0L) {
            exoPlayer.setMediaSource(mediaSource, safeStartMs)
        } else {
            exoPlayer.setMediaSource(mediaSource)
        }
        exoPlayer.playWhenReady = autoPlay
        exoPlayer.prepare()
    }

    actual fun setLocalMedia(
        filePath: String,
        looping: Boolean,
        muted: Boolean,
        autoPlay: Boolean,
    ) {
        if (released) return
        _errorMessage = null
        lastErrorCode = 0
        _hasRenderedFirstFrame = false
        _isLayerReady = false
        _isEnded = false
        _isBuffering = true
        val uri = if (filePath.startsWith("file://") || filePath.startsWith("content://")) {
            Uri.parse(filePath)
        } else {
            Uri.fromFile(File(filePath))
        }
        exoPlayer.repeatMode = if (looping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        exoPlayer.volume = if (muted) 0f else 1f
        exoPlayer.setMediaItem(MediaItem.fromUri(uri))
        exoPlayer.playWhenReady = autoPlay
        exoPlayer.prepare()
    }

    actual fun play() {
        if (released) return
        if (exoPlayer.playbackState == Player.STATE_ENDED) {
            exoPlayer.seekTo(0L)
        }
        exoPlayer.playWhenReady = true
        exoPlayer.play()
    }

    actual fun pause() {
        if (released) return
        exoPlayer.playWhenReady = false
        exoPlayer.pause()
    }

    actual fun seekTo(positionMs: Long) {
        if (released) return
        exoPlayer.seekTo(positionMs.coerceAtLeast(0L))
        _isEnded = false
        syncPositions()
    }

    actual fun setSpeed(speed: Float) {
        if (released) return
        exoPlayer.playbackParameters = PlaybackParameters(speed.coerceIn(0.25f, 4f))
    }

    actual fun setMuted(muted: Boolean) {
        if (released) return
        exoPlayer.volume = if (muted) 0f else 1f
        if (!muted && systemMediaEnabled && exoPlayer.isPlaying) requestTransientFocus()
    }

    actual fun setVolume(volume: Float) {
        if (released) return
        exoPlayer.volume = volume.coerceIn(0f, 1f)
    }

    actual fun setLooping(looping: Boolean) {
        if (released) return
        exoPlayer.repeatMode = if (looping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    actual fun stop() {
        if (released) return
        exoPlayer.stop()
        abandonFocus()
        _isPlaying = false
        _isBuffering = false
        _hasRenderedFirstFrame = false
        _isLayerReady = false
    }

    actual fun release() {
        if (released) return
        released = true
        systemMediaEnabled = false
        abandonFocus()
        mainHandler.removeCallbacks(ticker)
        AndroidPlatformHolder.removePipListener(pipStateObserver)
        SystemMediaSession.releasePlayer(exoPlayer)
        exoPlayer.removeListener(playerListener)
        exoPlayer.release()
    }
}

@Composable
actual fun PlatformVideoSurface(
    player: PlatformVideoPlayer,
    fillCrop: Boolean,
    modifier: Modifier,
    transparentBackground: Boolean,
    alpha: Float,
    @Suppress("UNUSED_PARAMETER") fullscreenTransitionHost: Boolean,
) {
    val layerReady = player.isLayerReady
    val clamped = alpha.coerceIn(0f, 1f)
    // TextureView 在 alpha=0 时会被 ViewGroup 跳过绘制而延迟创建 SurfaceTexture，首帧未就绪前保持 0.01f 促使其立刻出帧。
    val targetAlpha = if (transparentBackground && !layerReady && clamped <= 0.005f) {
        0.01f
    } else {
        clamped
    }
    DisposableEffect(player) {
        onDispose {
            player.detachSurface()
        }
    }
    AndroidView(
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.live_player_view, null) as PlayerView).apply {
                useController = false
                setKeepContentOnPlayerReset(true)
                resizeMode = if (fillCrop) {
                    AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                } else {
                    AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
                val bg = if (transparentBackground) android.graphics.Color.TRANSPARENT else android.graphics.Color.BLACK
                setBackgroundColor(bg)
                setShutterBackgroundColor(bg)
                this.alpha = targetAlpha
                player.attachSurface()
                this.player = player.exoPlayer
            }
        },
        modifier = modifier,
        update = { view ->
            view.resizeMode = if (fillCrop) {
                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            } else {
                AspectRatioFrameLayout.RESIZE_MODE_FIT
            }
            val bg = if (transparentBackground) android.graphics.Color.TRANSPARENT else android.graphics.Color.BLACK
            view.setBackgroundColor(bg)
            view.setShutterBackgroundColor(bg)
            view.alpha = targetAlpha
            if (view.player !== player.exoPlayer) {
                player.attachSurface()
                view.player = player.exoPlayer
            }
        },
        onRelease = { view ->
            view.player = null
            player.detachSurface()
        },
    )
}
