package com.cobo.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.cobo.app.App
import com.cobo.app.data.SpecialFollowNotifyMode
import com.cobo.app.platform.AndroidPlatformHolder
import com.cobo.app.platform.PlatformContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class UnreadAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        AndroidPlatformHolder.initApplication(appContext)
        App.init(PlatformContext())

        when (action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            -> {
                Log.i("CoboUnread", "UnreadAlarmReceiver restore on $action")
                UnreadNotificationManager.syncSchedule(
                    context = appContext,
                    enabled = App.settings.backgroundNotifications,
                    screenOnEnabled = App.settings.notifyOnScreenOn,
                    keepAliveEnabled = App.settings.backgroundKeepAlive,
                    specialFollowHighFreq = App.settings.specialFollowNotifyMode == SpecialFollowNotifyMode.HighFreq,
                    forceAlarmReschedule = true,
                )
            }
            UnreadNotificationManager.ACTION_UNREAD_ALARM_SYNC -> {
                if (!App.settings.backgroundNotifications) {
                    Log.i("CoboUnread", "UnreadAlarmReceiver skipped: backgroundNotifications=false")
                    UnreadNotificationManager.cancelAlarm(appContext)
                    return
                }
                // 先续上一次 Alarm 再检查未读，保证链路不会因偶发失败或超时断开。
                UnreadNotificationManager.scheduleNextAlarm(appContext, forceReschedule = true)
                val pendingResult = goAsync()
                receiverScope.launch {
                    try {
                        withTimeoutOrNull(15_000L) {
                            runCatching {
                                UnreadNotificationManager.checkAndNotify(appContext, isManualTrigger = false)
                            }.onFailure { err ->
                                Log.w("CoboUnread", "UnreadAlarmReceiver check failed", err)
                            }
                        }
                    } finally {
                        runCatching { pendingResult.finish() }
                    }
                }
            }
        }
    }

    private companion object {
        val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
