package com.cobo.app.mcp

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
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.cobo.app.MainActivity
import com.cobo.app.R

/**
 * 保持用户主动开启的本地 MCP 服务在后台持续监听，返回 [START_NOT_STICKY] 避免进程被杀后空起服务。
 */
class McpForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val port = intent?.getIntExtra(EXTRA_PORT, McpService.DEFAULT_PORT) ?: McpService.DEFAULT_PORT
        val lan = intent?.getBooleanExtra(EXTRA_LAN, false) ?: false
        ensureChannel()
        val notification = buildNotification(port, lan)
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }.onFailure {
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun ensureChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "MCP 服务",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(port: Int, lan: Boolean): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val scopeLabel = if (lan) "局域网 :$port" else "本机 :$port"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Cobo · MCP 服务运行中")
            .setContentText("监听 $scopeLabel，可在「设置 → 更新与关于 → MCP 服务」中关闭")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pi)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "cobo_mcp"
        private const val NOTIFICATION_ID = 18766
        private const val EXTRA_PORT = "port"
        private const val EXTRA_LAN = "lan"

        fun sync(context: Context, running: Boolean, port: Int, lan: Boolean) {
            val appContext = context.applicationContext
            val intent = Intent(appContext, McpForegroundService::class.java).apply {
                putExtra(EXTRA_PORT, port)
                putExtra(EXTRA_LAN, lan)
            }
            if (running) {
                runCatching { ContextCompat.startForegroundService(appContext, intent) }
            } else {
                runCatching { appContext.stopService(intent) }
            }
        }
    }
}
