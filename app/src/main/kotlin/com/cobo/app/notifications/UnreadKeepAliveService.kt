package com.cobo.app.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.cobo.app.App
import com.cobo.app.MainActivity
import com.cobo.app.R
import com.cobo.app.data.SpecialFollowNotifyMode
import com.cobo.app.platform.AndroidPlatformHolder
import com.cobo.app.platform.PlatformContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class UnreadKeepAliveService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appContext = applicationContext
        AndroidPlatformHolder.initApplication(appContext)
        App.init(PlatformContext())

        val settings = App.settings
        val hasSession = App.isRepoReady() && App.repo.hasSession() && !App.repo.guest
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        if (!settings.backgroundNotifications || !settings.backgroundKeepAlive || !hasSession) {
            if (intent != null) {
                ensureKeepAliveChannel(appContext)
                runCatching {
                    ServiceCompat.startForeground(this, ID_KEEPALIVE, buildKeepAliveNotification(appContext), fgsType)
                }
            }
            Log.i("CoboUnread", "UnreadKeepAliveService stopSelf: bg=${settings.backgroundNotifications} keepAlive=${settings.backgroundKeepAlive} hasSession=$hasSession")
            stopSelf()
            return START_NOT_STICKY
        }

        ensureKeepAliveChannel(appContext)
        val notification = buildKeepAliveNotification(appContext)
        runCatching {
            ServiceCompat.startForeground(this, ID_KEEPALIVE, notification, fgsType)
        }.onFailure { err ->
            Log.w("CoboUnread", "UnreadKeepAliveService startForeground failed", err)
            stopSelf()
            return START_NOT_STICKY
        }

        UnreadNotificationManager.syncSchedule(
            context = appContext,
            enabled = true,
            screenOnEnabled = settings.notifyOnScreenOn,
            keepAliveEnabled = true,
            specialFollowHighFreq = settings.specialFollowNotifyMode == SpecialFollowNotifyMode.HighFreq,
            syncKeepAliveService = false,
        )

        if (pollingJob?.isActive != true) {
            Log.i("CoboUnread", "UnreadKeepAliveService started polling every ${POLL_INTERVAL_MS}ms")
            pollingJob = serviceScope.launch {
                while (isActive) {
                    delay(POLL_INTERVAL_MS)
                    val activeSession = App.isRepoReady() && App.repo.hasSession() && !App.repo.guest
                    if (!App.settings.backgroundNotifications || !App.settings.backgroundKeepAlive || !activeSession) {
                        stopSelf()
                        break
                    }
                    if (!AndroidPlatformHolder.isAppForeground) {
                        runCatching {
                            UnreadNotificationManager.checkAndNotify(appContext, isManualTrigger = false)
                        }.onFailure { err ->
                            Log.w("CoboUnread", "UnreadKeepAliveService poll failed", err)
                        }
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        pollingJob = null
        serviceScope.cancel()
        Log.i("CoboUnread", "UnreadKeepAliveService destroyed")
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureKeepAliveChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_KEEPALIVE,
            "后台消息保活",
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildKeepAliveNotification(context: Context): Notification {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            ID_KEEPALIVE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(context, CHANNEL_KEEPALIVE)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Cobo 后台消息监听中")
            .setContentText("保持后台连接以及时接收新评论、@ 与赞")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setSilent(true)
            .setOngoing(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pi)
            .build()
    }

    companion object {
        private const val CHANNEL_KEEPALIVE = "cobo_keepalive"
        private const val ID_KEEPALIVE = 1099
        private const val POLL_INTERVAL_MS = 60_000L

        fun sync(context: Context, shouldRun: Boolean) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, UnreadKeepAliveService::class.java)
            if (shouldRun) {
                runCatching {
                    ContextCompat.startForegroundService(appContext, intent)
                }.onFailure { err ->
                    Log.w("CoboUnread", "startKeepAliveService failed: ${err.message}")
                }
            } else {
                runCatching { appContext.stopService(intent) }
            }
        }
    }
}
