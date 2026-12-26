package com.cobo.app

import android.app.Application
import com.cobo.app.data.SpecialFollowNotifyMode
import com.cobo.app.mcp.McpForegroundService
import com.cobo.app.notifications.UnreadNotificationManager
import com.cobo.app.platform.AndroidPlatformHolder
import com.cobo.app.platform.PlatformContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CoboApplication : Application() {
    private val appInitScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        AndroidPlatformHolder.initApplication(this)
        AndroidPlatformHolder.onSyncNotificationSchedule = {
            enabled,
            screenOnEnabled,
            keepAliveEnabled,
            specialFollowHighFreq,
            clearSpecialFollowBaseline,
            ->
            UnreadNotificationManager.syncSchedule(
                context = this,
                enabled = enabled,
                screenOnEnabled = screenOnEnabled,
                keepAliveEnabled = keepAliveEnabled,
                specialFollowHighFreq = specialFollowHighFreq,
                clearSpecialFollowBaseline = clearSpecialFollowBaseline,
            )
        }
        AndroidPlatformHolder.onCancelSystemNotification = { tagKey ->
            UnreadNotificationManager.cancelByTagKey(this, tagKey)
        }
        AndroidPlatformHolder.onRunNotificationCheckNow = {
            UnreadNotificationManager.checkAndNotify(this, isManualTrigger = true)
        }
        AndroidPlatformHolder.onSyncMcpForegroundService = { running, port, lan ->
            McpForegroundService.sync(this, running, port, lan)
        }
        App.init(PlatformContext())
        val enabled = App.settings.backgroundNotifications
        val screenOnEnabled = App.settings.notifyOnScreenOn
        val keepAliveEnabled = App.settings.backgroundKeepAlive
        val specialFollowHighFreq = App.settings.specialFollowNotifyMode == SpecialFollowNotifyMode.HighFreq
        appInitScope.launch {
            UnreadNotificationManager.syncSchedule(
                context = this@CoboApplication,
                enabled = enabled,
                screenOnEnabled = screenOnEnabled,
                keepAliveEnabled = keepAliveEnabled,
                specialFollowHighFreq = specialFollowHighFreq,
            )
        }
    }
}
