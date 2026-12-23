package com.cobo.app

import android.app.Application
import com.cobo.app.data.SpecialFollowNotifyMode
import com.cobo.app.mcp.McpForegroundService
import com.cobo.app.notifications.UnreadNotificationManager
import com.cobo.app.platform.AndroidPlatformHolder
import com.cobo.app.platform.PlatformContext

class CoboApplication : Application() {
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
        UnreadNotificationManager.syncSchedule(
            context = this,
            enabled = App.settings.backgroundNotifications,
            screenOnEnabled = App.settings.notifyOnScreenOn,
            keepAliveEnabled = App.settings.backgroundKeepAlive,
            specialFollowHighFreq = App.settings.specialFollowNotifyMode == SpecialFollowNotifyMode.HighFreq,
        )
    }
}
