package com.cobo.app.platform

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.core.content.ContextCompat

actual fun supportsBackgroundNotifications(): Boolean = true

actual fun hasNotificationPermission(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    val ctx = AndroidPlatformHolder.currentActivity() ?: AndroidPlatformHolder.appContext ?: return false
    return ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
}

actual fun syncNotificationSchedule(
    enabled: Boolean,
    screenOnEnabled: Boolean,
    keepAliveEnabled: Boolean,
    specialFollowHighFreq: Boolean,
    clearSpecialFollowBaseline: Boolean,
) {
    AndroidPlatformHolder.onSyncNotificationSchedule?.invoke(
        enabled,
        screenOnEnabled,
        keepAliveEnabled,
        specialFollowHighFreq,
        clearSpecialFollowBaseline,
    )
}

actual fun cancelSystemNotification(tagKey: String) {
    AndroidPlatformHolder.onCancelSystemNotification?.invoke(tagKey)
}

actual suspend fun triggerImmediateBackgroundNotificationCheck(): Int =
    AndroidPlatformHolder.onRunNotificationCheckNow?.invoke() ?: 0

actual fun isIgnoringBatteryOptimizations(): Boolean {
    val ctx = AndroidPlatformHolder.currentActivity() ?: AndroidPlatformHolder.appContext ?: return true
    val pm = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
    return runCatching { pm.isIgnoringBatteryOptimizations(ctx.packageName) }.getOrDefault(true)
}

@SuppressLint("BatteryLife")
actual fun requestIgnoreBatteryOptimizations() {
    val activity = AndroidPlatformHolder.currentActivity()
    val ctx = activity ?: AndroidPlatformHolder.appContext ?: return
    val packageUri = Uri.parse("package:${ctx.packageName}")
    val candidates = if (isIgnoringBatteryOptimizations()) {
        listOf(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        )
    } else {
        listOf(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
        )
    }
    for (intent in candidates) {
        if (activity == null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            ctx.startActivity(intent)
            true
        }.getOrDefault(false)
        if (launched) return
    }
}

@Composable
actual fun rememberNotificationPermissionLauncher(
    onResult: (Boolean) -> Unit,
): () -> Unit {
    val currentOnResult by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        currentOnResult(granted)
    }
    return remember(launcher) {
        {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || hasNotificationPermission()) {
                currentOnResult(true)
            } else {
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
