package com.cobo.app.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.cobo.app.App
import com.cobo.app.MainActivity
import com.cobo.app.R
import com.cobo.app.data.NotificationTab
import com.cobo.app.data.SpecialFollowDiff
import com.cobo.app.data.SpecialFollowNotifyMode
import com.cobo.app.data.UnreadNotificationAlert
import com.cobo.app.data.UnreadNotificationToggle
import com.cobo.app.data.UnreadNotifyKind
import com.cobo.app.data.buildSpecialFollowNotificationContent
import com.cobo.app.data.chatPlainText
import com.cobo.app.data.computeSpecialFollowAlerts
import com.cobo.app.data.computeUnreadNotificationAlerts
import com.cobo.app.data.resolveUnreadAlarmIntervalMs
import com.cobo.app.data.shouldCheckSpecialFollow
import com.cobo.app.data.stripHtml
import com.cobo.app.platform.AndroidPlatformHolder
import com.cobo.app.platform.PlatformContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

internal object UnreadNotificationManager {

    private const val PERIODIC_WORK_NAME = "cobo_unread_periodic_sync"
    private const val ONESHOT_WORK_NAME = "cobo_unread_oneshot_sync"
    const val ACTION_UNREAD_ALARM_SYNC = "com.cobo.app.action.UNREAD_ALARM_SYNC"
    private const val ALARM_REQUEST_CODE = 2001
    private const val SCREEN_ON_COOLDOWN_MS = 60_000L
    private const val SNIPPET_FETCH_TIMEOUT_MS = 4_000L
    private const val SPECIAL_FOLLOW_FETCH_TIMEOUT_MS = 6_000L

    private const val CHANNEL_COMMENT = "cobo_comment_v2"
    private const val CHANNEL_MENTION = "cobo_mention_v2"
    private const val CHANNEL_LIKE = "cobo_like_v2"
    private const val CHANNEL_DM = "cobo_dm"
    private const val CHANNEL_SPECIAL_FOLLOW = "cobo_special_follow"
    private val LEGACY_CHANNEL_IDS = listOf("cobo_comment", "cobo_mention", "cobo_like")

    private const val ID_COMMENT = 1001
    private const val ID_MENTION_STATUS = 1002
    private const val ID_MENTION_COMMENT = 1003
    private const val ID_LIKE = 1004
    private const val ID_DM = 1005
    private const val ID_SPECIAL_FOLLOW = 1006

    private val checkMutex = Mutex()
    private val receiverLock = Any()
    private var screenOnReceiver: ScreenOnSyncReceiver? = null
    private val screenOnScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var lastScreenOnCheckElapsedMs: Long = 0L

    @Volatile
    private var lastScheduledAlarmIntervalMs: Long = -1L

    @Volatile
    private var lastSpecialFollowCheckElapsedMs: Long = 0L

    @Volatile
    private var lastSpecialFollowCheckUid: String = ""

    fun syncSchedule(
        context: Context,
        enabled: Boolean,
        screenOnEnabled: Boolean,
        keepAliveEnabled: Boolean = App.settings.backgroundKeepAlive,
        specialFollowHighFreq: Boolean = App.settings.specialFollowNotifyMode == SpecialFollowNotifyMode.HighFreq,
        clearSpecialFollowBaseline: Boolean = false,
        forceAlarmReschedule: Boolean = false,
        syncKeepAliveService: Boolean = true,
    ) {
        val appContext = context.applicationContext
        if (clearSpecialFollowBaseline) {
            val uid = if (App.isRepoReady() && !App.repo.guest) App.repo.currentUidOrNull().orEmpty() else ""
            if (uid.isNotBlank()) {
                App.store.clearSpecialFollowCursor(uid)
            }
            lastSpecialFollowCheckElapsedMs = 0L
            lastSpecialFollowCheckUid = ""
        }
        val wm = runCatching { WorkManager.getInstance(appContext) }.getOrNull()
        Log.i(
            "CoboUnread",
            "syncSchedule enabled=$enabled screenOnEnabled=$screenOnEnabled keepAlive=$keepAliveEnabled specialHighFreq=$specialFollowHighFreq forceAlarm=$forceAlarmReschedule",
        )
        if (!enabled) {
            wm?.cancelUniqueWork(PERIODIC_WORK_NAME)
            wm?.cancelUniqueWork(ONESHOT_WORK_NAME)
            cancelAlarm(appContext)
            unregisterScreenOnReceiver(appContext)
            if (syncKeepAliveService) {
                UnreadKeepAliveService.sync(appContext, shouldRun = false)
            }
            return
        }
        ensureChannels(appContext)
        if (wm != null) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<UnreadSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
        val mode = if (specialFollowHighFreq) SpecialFollowNotifyMode.HighFreq else SpecialFollowNotifyMode.Off
        scheduleNextAlarm(
            appContext,
            forceReschedule = forceAlarmReschedule,
            intervalMs = resolveUnreadAlarmIntervalMs(backgroundEnabled = enabled, mode = mode),
        )
        if (screenOnEnabled) {
            registerScreenOnReceiver(appContext)
        } else {
            unregisterScreenOnReceiver(appContext)
        }
        if (syncKeepAliveService) {
            val hasSession = App.isRepoReady() && App.repo.hasSession() && !App.repo.guest
            UnreadKeepAliveService.sync(appContext, shouldRun = keepAliveEnabled && hasSession)
        }
    }

    fun syncKeepAliveIfNeeded(context: Context) {
        val appContext = context.applicationContext
        val hasSession = App.isRepoReady() && App.repo.hasSession() && !App.repo.guest
        val shouldRun = App.settings.backgroundNotifications && App.settings.backgroundKeepAlive && hasSession
        UnreadKeepAliveService.sync(appContext, shouldRun = shouldRun)
    }

    fun scheduleNextAlarm(
        context: Context,
        forceReschedule: Boolean,
        intervalMs: Long = resolveUnreadAlarmIntervalMs(
            backgroundEnabled = App.settings.backgroundNotifications,
            mode = App.settings.specialFollowNotifyMode,
        ),
    ) {
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appContext, UnreadAlarmReceiver::class.java).apply {
            action = ACTION_UNREAD_ALARM_SYNC
        }
        val baseFlags = PendingIntent.FLAG_IMMUTABLE
        val intervalChanged = lastScheduledAlarmIntervalMs != intervalMs
        if (!forceReschedule && !intervalChanged &&
            PendingIntent.getBroadcast(appContext, ALARM_REQUEST_CODE, intent, PendingIntent.FLAG_NO_CREATE or baseFlags) != null
        ) {
            return
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or baseFlags,
        )
        val triggerAt = SystemClock.elapsedRealtime() + intervalMs
        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, triggerAt, pi)
        }.onSuccess {
            lastScheduledAlarmIntervalMs = intervalMs
            Log.i("CoboUnread", "scheduleNextAlarm in=${intervalMs}ms force=$forceReschedule changed=$intervalChanged")
        }.onFailure { err ->
            Log.w("CoboUnread", "scheduleNextAlarm failed", err)
        }
    }

    fun cancelAlarm(context: Context) {
        lastScheduledAlarmIntervalMs = -1L
        val appContext = context.applicationContext
        val am = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(appContext, UnreadAlarmReceiver::class.java).apply {
            action = ACTION_UNREAD_ALARM_SYNC
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        am.cancel(pi)
        pi.cancel()
        Log.i("CoboUnread", "cancelAlarm done")
    }

    fun cancelByTagKey(context: Context, tagKey: String) {
        val id = when (tagKey) {
            "tab_${NotificationTab.Comment.name}" -> ID_COMMENT
            "tab_${NotificationTab.AtWeibo.name}" -> ID_MENTION_STATUS
            "tab_${NotificationTab.AtComment.name}" -> ID_MENTION_COMMENT
            "tab_${NotificationTab.Like.name}" -> ID_LIKE
            "dm" -> ID_DM
            "special_follow" -> ID_SPECIAL_FOLLOW
            else -> return
        }
        val nm = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(id)
    }

    suspend fun checkAndNotify(
        context: Context,
        isManualTrigger: Boolean,
        isScreenOnTrigger: Boolean = false,
    ): Int = checkMutex.withLock {
        val appContext = context.applicationContext
        AndroidPlatformHolder.initApplication(appContext)
        App.init(PlatformContext())

        val settings = App.settings
        if (!settings.backgroundNotifications && !isManualTrigger) {
            Log.i("CoboUnread", "checkAndNotify skipped: backgroundNotifications=false")
            return@withLock 0
        }
        if (!App.repo.hasSession() || App.repo.guest) {
            Log.i("CoboUnread", "checkAndNotify skipped: hasSession=${App.repo.hasSession()} guest=${App.repo.guest}")
            return@withLock 0
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            Log.i("CoboUnread", "checkAndNotify skipped: missing POST_NOTIFICATIONS")
            return@withLock 0
        }

        val uid = App.repo.currentUidOrNull() ?: return@withLock 0
        val latest = App.repo.unreadCount()
        withContext(Dispatchers.Main) {
            App.unread.syncFromBackground(uid, latest)
        }

        val previous = App.store.unreadNotifiedSnapshot(uid)
        if (!isManualTrigger && AndroidPlatformHolder.isAppForeground) {
            Log.i("CoboUnread", "checkAndNotify foreground: synced badge only, skipped OS banner")
            val tightened = if (previous == null) {
                latest
            } else {
                previous.copy(
                    comment = minOf(previous.comment, latest.comment),
                    mentionStatus = minOf(previous.mentionStatus, latest.mentionStatus),
                    mentionComment = minOf(previous.mentionComment, latest.mentionComment),
                    attitude = minOf(previous.attitude, latest.attitude),
                    dmSingle = minOf(previous.dmSingle, latest.dmSingle),
                    follower = minOf(previous.follower, latest.follower),
                    msgBox = minOf(previous.msgBox, latest.msgBox),
                    statusHome = latest.statusHome,
                    updatedAtMs = latest.updatedAtMs,
                )
            }
            if (tightened != previous) {
                App.store.saveUnreadNotifiedSnapshot(uid, tightened)
            }
            return@withLock 0
        }

        val toggle = UnreadNotificationToggle(
            comment = settings.notifyComment,
            mention = settings.notifyMention,
            like = settings.notifyLike,
            dm = settings.notifyDm,
        )
        val alerts = computeUnreadNotificationAlerts(
            previous = previous,
            current = latest,
            toggle = toggle,
            notifyOnMissingBaseline = isManualTrigger,
        )
        Log.i("CoboUnread", "checkAndNotify manual=$isManualTrigger screenOn=$isScreenOnTrigger prev=$previous latest=$latest alerts=$alerts")
        App.store.saveUnreadNotifiedSnapshot(uid, latest)
        var postedCount = 0
        if (alerts.isNotEmpty()) {
            ensureChannels(appContext)
            alerts.forEach { alert ->
                val preview = fetchPreview(alert)
                postNotification(appContext, alert, preview)
            }
            postedCount += alerts.size
        }
        postedCount += checkAndNotifySpecialFollow(
            appContext = appContext,
            uid = uid,
            mode = settings.specialFollowNotifyMode,
            isManualTrigger = isManualTrigger,
            isScreenOnTrigger = isScreenOnTrigger,
        )
        return@withLock postedCount
    }

    private suspend fun checkAndNotifySpecialFollow(
        appContext: Context,
        uid: String,
        mode: SpecialFollowNotifyMode,
        isManualTrigger: Boolean,
        isScreenOnTrigger: Boolean,
    ): Int {
        val nowElapsed = SystemClock.elapsedRealtime()
        if (!shouldCheckSpecialFollow(
                mode = mode,
                nowElapsedMs = nowElapsed,
                lastCheckElapsedMs = lastSpecialFollowCheckElapsedMs,
                lastCheckUid = lastSpecialFollowCheckUid,
                currentUid = uid,
                isManualTrigger = isManualTrigger,
                isScreenOnTrigger = isScreenOnTrigger,
            )
        ) {
            return 0
        }
        lastSpecialFollowCheckUid = uid
        lastSpecialFollowCheckElapsedMs = nowElapsed

        val page = try {
            withTimeoutOrNull(SPECIAL_FOLLOW_FETCH_TIMEOUT_MS) {
                App.repo.special(maxId = null, force = false)
            }
        } catch (c: CancellationException) {
            throw c
        } catch (err: Throwable) {
            Log.w("CoboUnread", "checkSpecialFollow fetch failed", err)
            return 0
        } ?: return 0

        if (App.repo.currentUidOrNull() != uid) {
            Log.i("CoboUnread", "checkSpecialFollow skipped: account changed mid-flight")
            return 0
        }

        val previousCursor = App.store.specialFollowCursor(uid)
        val diff = computeSpecialFollowAlerts(
            previous = previousCursor,
            items = page.items,
            selfUid = uid,
            nowMs = System.currentTimeMillis(),
        )
        val nextCursor = diff.nextCursor
        if (nextCursor != null && nextCursor != previousCursor) {
            App.store.saveSpecialFollowCursor(uid, nextCursor)
        }
        if (diff.totalNewCount <= 0) {
            Log.i("CoboUnread", "checkSpecialFollow uid=$uid mode=$mode prev=${previousCursor?.lastSeenId} next=${diff.nextCursor?.lastSeenId} new=0")
            return 0
        }
        ensureChannels(appContext)
        return postSpecialFollowNotification(appContext, diff)
    }

    private fun postSpecialFollowNotification(
        context: Context,
        diff: SpecialFollowDiff,
    ): Int {
        val payload = buildSpecialFollowNotificationContent(diff) ?: return 0
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return 0
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(payload.deepLinkUri)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            ID_SPECIAL_FOLLOW,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_SPECIAL_FOLLOW)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(0xFFFF6D00.toInt())
            .setContentTitle(payload.title)
            .setContentText(payload.body)
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (payload.lines.isNotEmpty()) {
            val inbox = NotificationCompat.InboxStyle()
                .setBigContentTitle(payload.title)
            payload.lines.forEach(inbox::addLine)
            payload.summaryText?.let(inbox::setSummaryText)
            builder.setStyle(inbox)
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(payload.body))
        }

        return runCatching {
            nm.notify(ID_SPECIAL_FOLLOW, builder.build())
            Log.i("CoboUnread", "postSpecialFollowNotification ok new=${diff.totalNewCount} link=${payload.deepLinkUri}")
            1
        }.getOrElse { err ->
            Log.w("CoboUnread", "postSpecialFollowNotification failed", err)
            0
        }
    }

    private suspend fun fetchPreview(alert: UnreadNotificationAlert): NotificationPreview {
        val fallback = defaultPreview(alert)
        val fetched = withTimeoutOrNull(SNIPPET_FETCH_TIMEOUT_MS) {
            runCatching {
                when (alert.kind) {
                    UnreadNotifyKind.Comment -> {
                        val first = App.repo.notifications(NotificationTab.Comment).notifications.firstOrNull()
                            ?: return@runCatching fallback
                        val who = first.user?.name?.takeIf { it.isNotBlank() } ?: "有人"
                        val title = if (alert.newCount > 1) {
                            "$who 等评论了你（共 ${alert.newCount} 条未读）"
                        } else {
                            "$who 评论了你"
                        }
                        val body = stripHtml(first.textHtml).trim().ifBlank { fallback.body }
                        NotificationPreview(title, body)
                    }
                    UnreadNotifyKind.MentionStatus -> {
                        val first = App.repo.notifications(NotificationTab.AtWeibo).statuses.firstOrNull()
                            ?: return@runCatching fallback
                        val who = first.user?.name?.takeIf { it.isNotBlank() } ?: "有人"
                        val title = if (alert.newCount > 1) {
                            "$who 等在微博中 @了你（共 ${alert.newCount} 条）"
                        } else {
                            "$who 在微博中 @了你"
                        }
                        val body = stripHtml(first.textHtml).trim().ifBlank { fallback.body }
                        NotificationPreview(title, body)
                    }
                    UnreadNotifyKind.MentionComment -> {
                        val first = App.repo.notifications(NotificationTab.AtComment).notifications.firstOrNull()
                            ?: return@runCatching fallback
                        val who = first.user?.name?.takeIf { it.isNotBlank() } ?: "有人"
                        val title = if (alert.newCount > 1) {
                            "$who 等在评论中 @了你（共 ${alert.newCount} 条）"
                        } else {
                            "$who 在评论中 @了你"
                        }
                        val body = stripHtml(first.textHtml).trim().ifBlank { fallback.body }
                        NotificationPreview(title, body)
                    }
                    UnreadNotifyKind.Like -> {
                        val first = App.repo.notifications(NotificationTab.Like).notifications.firstOrNull()
                            ?: return@runCatching fallback
                        val who = first.user?.name?.takeIf { it.isNotBlank() } ?: "有人"
                        val title = if (alert.newCount > 1) {
                            "$who 等赞了你（共 ${alert.newCount} 个赞）"
                        } else {
                            "$who 赞了你"
                        }
                        val body = stripHtml(first.targetStatus?.textHtml ?: first.textHtml)
                            .trim()
                            .ifBlank { fallback.body }
                        NotificationPreview(title, body)
                    }
                    UnreadNotifyKind.Dm -> {
                        val first = App.repo.messages(page = 1, force = true).firstOrNull()
                            ?: return@runCatching fallback
                        val who = first.user?.name?.takeIf { it.isNotBlank() } ?: "私信"
                        val title = if (alert.newCount > 1) {
                            "$who 发来新私信（共 ${alert.newCount} 条未读）"
                        } else {
                            "$who 发来私信"
                        }
                        val body = chatPlainText(first.text).trim().ifBlank { fallback.body }
                        NotificationPreview(title, body)
                    }
                }
            }.getOrDefault(fallback)
        }
        return fetched ?: fallback
    }

    private fun defaultPreview(alert: UnreadNotificationAlert): NotificationPreview = when (alert.kind) {
        UnreadNotifyKind.Comment -> NotificationPreview(
            title = "收到新评论",
            body = "你有 ${alert.newCount} 条未读评论，点击查看",
        )
        UnreadNotifyKind.MentionStatus -> NotificationPreview(
            title = "有人在微博中 @了你",
            body = "你有 ${alert.newCount} 条新的 @微博提醒",
        )
        UnreadNotifyKind.MentionComment -> NotificationPreview(
            title = "有人在评论中 @了你",
            body = "你有 ${alert.newCount} 条新的 @评论提醒",
        )
        UnreadNotifyKind.Like -> NotificationPreview(
            title = "收到新的赞",
            body = "你有 ${alert.newCount} 个新点赞，点击查看",
        )
        UnreadNotifyKind.Dm -> NotificationPreview(
            title = "收到新私信",
            body = "你有 ${alert.newCount} 条未读私信，点击查看",
        )
    }

    private fun postNotification(
        context: Context,
        alert: UnreadNotificationAlert,
        preview: NotificationPreview,
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val (channelId, notificationId, deepLinkUri, priority) = when (alert.kind) {
            UnreadNotifyKind.Comment -> Quad(
                CHANNEL_COMMENT,
                ID_COMMENT,
                "cobo://notifications?tab=${NotificationTab.Comment.name}",
                NotificationCompat.PRIORITY_HIGH,
            )
            UnreadNotifyKind.MentionStatus -> Quad(
                CHANNEL_MENTION,
                ID_MENTION_STATUS,
                "cobo://notifications?tab=${NotificationTab.AtWeibo.name}",
                NotificationCompat.PRIORITY_HIGH,
            )
            UnreadNotifyKind.MentionComment -> Quad(
                CHANNEL_MENTION,
                ID_MENTION_COMMENT,
                "cobo://notifications?tab=${NotificationTab.AtComment.name}",
                NotificationCompat.PRIORITY_HIGH,
            )
            UnreadNotifyKind.Like -> Quad(
                CHANNEL_LIKE,
                ID_LIKE,
                "cobo://notifications?tab=${NotificationTab.Like.name}",
                NotificationCompat.PRIORITY_DEFAULT,
            )
            UnreadNotifyKind.Dm -> Quad(
                CHANNEL_DM,
                ID_DM,
                "cobo://messages",
                NotificationCompat.PRIORITY_HIGH,
            )
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(deepLinkUri)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setColor(0xFFFF6D00.toInt())
            .setContentTitle(preview.title)
            .setContentText(preview.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(preview.body))
            .setCategory(NotificationCompat.CATEGORY_SOCIAL)
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching { nm.notify(notificationId, notification) }
            .onSuccess { Log.i("CoboUnread", "postNotification ok kind=${alert.kind} channel=$channelId id=$notificationId") }
            .onFailure { Log.w("CoboUnread", "postNotification failed kind=${alert.kind}", it) }
    }

    private fun ensureChannels(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        LEGACY_CHANNEL_IDS.forEach { oldId ->
            runCatching { nm.deleteNotificationChannel(oldId) }
        }
        val desired = listOf(
            NotificationChannel(CHANNEL_COMMENT, "收到的评论", NotificationManager.IMPORTANCE_HIGH).apply {
                setShowBadge(true)
            },
            NotificationChannel(CHANNEL_MENTION, "@我的消息", NotificationManager.IMPORTANCE_HIGH).apply {
                setShowBadge(true)
            },
            NotificationChannel(CHANNEL_LIKE, "收到的赞", NotificationManager.IMPORTANCE_DEFAULT).apply {
                setShowBadge(true)
            },
            NotificationChannel(CHANNEL_DM, "私信消息", NotificationManager.IMPORTANCE_HIGH).apply {
                setShowBadge(true)
            },
            NotificationChannel(CHANNEL_SPECIAL_FOLLOW, "特别关注新微博", NotificationManager.IMPORTANCE_HIGH).apply {
                setShowBadge(true)
            },
        )
        nm.createNotificationChannels(desired)
    }

    private fun registerScreenOnReceiver(appContext: Context) {
        synchronized(receiverLock) {
            if (screenOnReceiver != null) return
            val receiver = ScreenOnSyncReceiver()
            val filter = IntentFilter(Intent.ACTION_SCREEN_ON)
            ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            screenOnReceiver = receiver
        }
    }

    private fun unregisterScreenOnReceiver(appContext: Context) {
        synchronized(receiverLock) {
            val receiver = screenOnReceiver ?: return
            runCatching { appContext.unregisterReceiver(receiver) }
            screenOnReceiver = null
        }
    }

    private class ScreenOnSyncReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent?) {
            if (intent?.action != Intent.ACTION_SCREEN_ON) return
            Log.i("CoboUnread", "ScreenOnSyncReceiver fired")
            val appContext = context.applicationContext
            AndroidPlatformHolder.initApplication(appContext)
            App.init(PlatformContext())
            if (!App.isRepoReady()) return
            if (!App.settings.backgroundNotifications || !App.settings.notifyOnScreenOn) return
            if (!App.repo.hasSession() || App.repo.guest) return

            val now = SystemClock.elapsedRealtime()
            if (now - lastScreenOnCheckElapsedMs < SCREEN_ON_COOLDOWN_MS) {
                Log.i("CoboUnread", "ScreenOnSyncReceiver skipped by cooldown")
                return
            }
            lastScreenOnCheckElapsedMs = now

            // 亮屏直接走 goAsync() 执行检查，避免被 ColorOS unknown:104 拦截普通后台 Job。
            val pendingResult = goAsync()
            screenOnScope.launch {
                try {
                    withTimeoutOrNull(12_000L) {
                        runCatching {
                            checkAndNotify(appContext, isManualTrigger = false, isScreenOnTrigger = true)
                        }.onFailure { err ->
                            Log.w("CoboUnread", "ScreenOnSyncReceiver check failed", err)
                        }
                    }
                } finally {
                    runCatching { pendingResult.finish() }
                }
            }
        }
    }

    private data class NotificationPreview(
        val title: String,
        val body: String,
    )

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D,
    )
}
