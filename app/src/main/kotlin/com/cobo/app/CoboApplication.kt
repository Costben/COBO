package com.cobo.app

import android.app.Application
import com.cobo.app.mcp.McpForegroundService
import com.cobo.app.notifications.UnreadNotificationManager
import com.cobo.app.platform.AndroidPlatformHolder
import com.cobo.app.platform.PlatformContext

class CoboApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AndroidPlatformHolder.initApplication(this)
        AndroidPlatformHolder.onSyncNotificationSchedule = { enabled, screenOnEnabled, keepAliveEnabled ->
            UnreadNotificationManager.syncSchedule(this, enabled, screenOnEnabled, keepAliveEnabled)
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
        )
    }
}
