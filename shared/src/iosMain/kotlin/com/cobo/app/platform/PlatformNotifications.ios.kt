package com.cobo.app.platform

import androidx.compose.runtime.Composable

actual fun supportsBackgroundNotifications(): Boolean = false
actual fun hasNotificationPermission(): Boolean = false
actual fun syncNotificationSchedule(
    enabled: Boolean,
    screenOnEnabled: Boolean,
    keepAliveEnabled: Boolean,
    specialFollowHighFreq: Boolean,
    clearSpecialFollowBaseline: Boolean,
) = Unit
actual fun cancelSystemNotification(tagKey: String) = Unit
actual suspend fun triggerImmediateBackgroundNotificationCheck(): Int = 0
actual fun isIgnoringBatteryOptimizations(): Boolean = true
actual fun requestIgnoreBatteryOptimizations() = Unit

@Composable
actual fun rememberNotificationPermissionLauncher(
    onResult: (Boolean) -> Unit,
): () -> Unit = { onResult(false) }
