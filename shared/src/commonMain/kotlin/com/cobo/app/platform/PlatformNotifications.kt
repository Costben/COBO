package com.cobo.app.platform

import androidx.compose.runtime.Composable

expect fun supportsBackgroundNotifications(): Boolean
expect fun hasNotificationPermission(): Boolean
expect fun syncNotificationSchedule(
    enabled: Boolean,
    screenOnEnabled: Boolean,
    keepAliveEnabled: Boolean,
    specialFollowHighFreq: Boolean = false,
    clearSpecialFollowBaseline: Boolean = false,
)
expect fun cancelSystemNotification(tagKey: String)
expect suspend fun triggerImmediateBackgroundNotificationCheck(): Int
expect fun isIgnoringBatteryOptimizations(): Boolean
expect fun requestIgnoreBatteryOptimizations()

@Composable
expect fun rememberNotificationPermissionLauncher(
    onResult: (Boolean) -> Unit,
): () -> Unit
