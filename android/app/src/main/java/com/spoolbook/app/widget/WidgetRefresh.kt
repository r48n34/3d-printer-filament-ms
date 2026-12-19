package com.spoolbook.app.widget

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.glance.appwidget.updateAll
import java.util.concurrent.TimeUnit

/**
 * Widgets are refreshed immediately after a successful write and also on a
 * 30-minute cadence as a safety net for system-managed widget updates.
 */
object WidgetRefresh {
    private const val PERIODIC_WORK = "spoolbook-widget-periodic"
    private const val IMMEDIATE_WORK = "spoolbook-widget-immediate"

    fun schedulePeriodic(context: Context) {
        val request = PeriodicWorkRequestBuilder<InventoryWidgetWorker>(30, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            PERIODIC_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun requestImmediate(context: Context) {
        val request = OneTimeWorkRequestBuilder<InventoryWidgetWorker>().build()
        WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
            IMMEDIATE_WORK,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}

class InventoryWidgetWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = try {
        InventoryWidget().updateAll(applicationContext)
        Result.success()
    } catch (error: Exception) {
        if (runAttemptCount < 2) Result.retry() else Result.failure()
    }
}
