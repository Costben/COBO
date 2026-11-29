package com.cobo.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException

class UnreadSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            UnreadNotificationManager.checkAndNotify(applicationContext, isManualTrigger = false)
            Result.success()
        } catch (c: CancellationException) {
            throw c
        } catch (_: Throwable) {
            Result.retry()
        }
    }
}
