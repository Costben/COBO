package com.cobo.app.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media.app.NotificationCompat as MediaNotificationCompat
import androidx.media3.common.Player
import com.cobo.app.platform.logWarn
import com.cobo.app.shared.R

/**
 * 后台播放时的媒体前台服务：持有 MediaSession，并把播放状态渲染成系统媒体通知。
 * 通知里的播放/暂停/快进快退直接转发给 [SystemMediaSession] 当前绑定的播放器。
 */
class VideoPlaybackService : Service() {

    companion object {
        const val ACTION_TOGGLE = "com.cobo.app.playback.TOGGLE"
        const val ACTION_REWIND = "com.cobo.app.playback.REWIND"
        const val ACTION_FORWARD = "com.cobo.app.playback.FORWARD"
        const val ACTION_DISMISS = "com.cobo.app.playback.DISMISS"

        private const val CHANNEL_ID = "cobo_video_playback"
        private const val CHANNEL_NAME = "视频播放"
        private const val NOTIFICATION_ID = 7941
        private const val SEEK_STEP_MS = 5_000L
        private const val BRAND_COLOR = 0xFFFF6D00.toInt()

        private const val REQUEST_TOGGLE = 1
        private const val REQUEST_REWIND = 2
        private const val REQUEST_FORWARD = 3
        private const val REQUEST_DISMISS = 4
        private const val REQUEST_CONTENT = 5
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var session: MediaSessionCompat? = null
    private var startedForeground = false

    override fun onCreate() {
        super.onCreate()
        createChannel()
        session = MediaSessionCompat(this, "CoboVideo").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = SystemMediaSession.play()
                override fun onPause() = SystemMediaSession.pause()
                override fun onSeekTo(pos: Long) = SystemMediaSession.seekTo(pos)
                override fun onFastForward() = SystemMediaSession.seekBy(SEEK_STEP_MS)
                override fun onRewind() = SystemMediaSession.seekBy(-SEEK_STEP_MS)
            })
            isActive = true
        }
        SystemMediaSession.attachService(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> SystemMediaSession.togglePlayPause()
            ACTION_REWIND -> SystemMediaSession.seekBy(-SEEK_STEP_MS)
            ACTION_FORWARD -> SystemMediaSession.seekBy(SEEK_STEP_MS)
            ACTION_DISMISS -> {
                if (!SystemMediaSession.isPlaying) {
                    if (!startedForeground) runCatching { promoteForegroundIfNeeded() }
                    stopPlayback()
                    return START_NOT_STICKY
                }
            }
        }
        // 若由 startForegroundService 拉起但到达时会话已释放，仍须先兑现一次 startForeground 再 stopSelf，
        // 避免 Android 抛出 ForegroundServiceDidNotStartInTimeException。
        if (shouldPromoteForegroundBeforeStop(startedForeground, SystemMediaSession.hasSession)) {
            runCatching { promoteForegroundIfNeeded() }
        }
        refresh()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        SystemMediaSession.detachService(this)
        if (startedForeground) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            startedForeground = false
        }
        session?.apply {
            isActive = false
            release()
        }
        session = null
        super.onDestroy()
    }

    /** 把播放器当前状态推到通知与 MediaSession。只允许在主线程调用。 */
    fun refresh() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { refresh() }
            return
        }
        if (!SystemMediaSession.hasSession) {
            stopPlayback()
            return
        }
        updateSessionState()
        runCatching { showNotification() }
            .onFailure { logWarn("CoboMedia", "show notification failed", it) }
    }

    internal fun stopPlayback() {
        startedForeground = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        session?.apply {
            isActive = false
            release()
        }
        session = null
        stopSelf()
    }

    private fun promoteForegroundIfNeeded(notification: Notification = buildNotification()) {
        if (startedForeground) return
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        startedForeground = true
    }

    private fun showNotification() {
        val notification = buildNotification()
        if (startedForeground) {
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .notify(NOTIFICATION_ID, notification)
        } else {
            promoteForegroundIfNeeded(notification)
        }
    }

    private fun updateSessionState() {
        val active = session ?: return
        val playing = SystemMediaSession.isPlaying
        val metadata = MediaMetadataCompat.Builder()
            .putString(
                MediaMetadataCompat.METADATA_KEY_TITLE,
                SystemMediaSession.title,
            )
            .putString(
                MediaMetadataCompat.METADATA_KEY_ARTIST,
                SystemMediaSession.artist.ifBlank { "微博视频" },
            )
            .putLong(
                MediaMetadataCompat.METADATA_KEY_DURATION,
                SystemMediaSession.durationMs,
            )
            .apply {
                SystemMediaSession.artwork?.let { putBitmap(MediaMetadataCompat.METADATA_KEY_ART, it) }
            }
            .build()
        active.setMetadata(metadata)

        var actions = (PlaybackStateCompat.ACTION_PLAY
            or PlaybackStateCompat.ACTION_PAUSE
            or PlaybackStateCompat.ACTION_PLAY_PAUSE
            or PlaybackStateCompat.ACTION_SEEK_TO)
        if (!SystemMediaSession.isLive) {
            actions = actions or PlaybackStateCompat.ACTION_FAST_FORWARD or PlaybackStateCompat.ACTION_REWIND
        }
        val state = when {
            SystemMediaSession.playbackState == Player.STATE_BUFFERING -> PlaybackStateCompat.STATE_BUFFERING
            SystemMediaSession.playbackState == Player.STATE_ENDED -> PlaybackStateCompat.STATE_STOPPED
            playing -> PlaybackStateCompat.STATE_PLAYING
            else -> PlaybackStateCompat.STATE_PAUSED
        }
        active.setPlaybackState(
            PlaybackStateCompat.Builder()
                .setActions(actions)
                .setState(
                    state,
                    SystemMediaSession.positionMs,
                    if (playing) 1f else 0f,
                )
                .build(),
        )
    }

    private fun buildNotification(): Notification {
        val playing = SystemMediaSession.isPlaying
        val live = SystemMediaSession.isLive
        val subtitle = when {
            live -> "直播中"
            SystemMediaSession.artist.isNotBlank() -> SystemMediaSession.artist
            else -> "微博视频"
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_media_notification)
            .setContentTitle(SystemMediaSession.title.ifBlank { "微博视频" })
            .setContentText(subtitle)
            .setColor(BRAND_COLOR)
            .setShowWhen(false)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setOngoing(playing)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(contentIntent())
            .setDeleteIntent(actionIntent(ACTION_DISMISS, REQUEST_DISMISS))

        if (!live) {
            builder.addAction(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_media_rewind,
                    "快退 5 秒",
                    actionIntent(ACTION_REWIND, REQUEST_REWIND),
                ).build(),
            )
        }
        builder.addAction(
            NotificationCompat.Action.Builder(
                if (playing) R.drawable.ic_media_pause else R.drawable.ic_media_play,
                if (playing) "暂停" else "播放",
                actionIntent(ACTION_TOGGLE, REQUEST_TOGGLE),
            ).build(),
        )
        var compactIndex = 0
        if (!live) {
            builder.addAction(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_media_forward,
                    "快进 5 秒",
                    actionIntent(ACTION_FORWARD, REQUEST_FORWARD),
                ).build(),
            )
            compactIndex = 1
        }
        builder.setStyle(
            MediaNotificationCompat.MediaStyle()
                .setMediaSession(session?.sessionToken)
                .setShowActionsInCompactView(compactIndex),
        )
        SystemMediaSession.artwork?.let { builder.setLargeIcon(it) }
        return builder.build()
    }

    private fun actionIntent(action: String, requestCode: Int): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, VideoPlaybackService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun contentIntent(): PendingIntent? {
        val launch = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        launch.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            this,
            REQUEST_CONTENT,
            launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun createChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "视频后台播放控制"
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }
}
