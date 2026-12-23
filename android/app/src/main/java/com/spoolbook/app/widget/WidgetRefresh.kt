package com.spoolbook.app.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.cancellation.CancellationException

/**
 * Widgets are refreshed immediately after a successful write and also on a
 * 30-minute cadence as a safety net for system-managed widget updates.
 */
object WidgetRefresh {
    private const val PERIODIC_WORK = "spoolbook-widget-periodic"
    private const val IMMEDIATE_WORK = "spoolbook-widget-immediate"
    private val updateMutex = Mutex()
    private val latestRequest = AtomicLong()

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

    /**
     * Serializes RemoteViews publication and lets a newer committed refresh win
     * over a queued older one. Work that was replaced before it starts is skipped.
     */
    internal suspend fun refreshNow(context: Context) {
        val request = latestRequest.incrementAndGet()
        updateMutex.withLock {
            if (request != latestRequest.get()) return
            InventoryWidget().updateAll(context.applicationContext)
        }
    }
}

class InventoryWidgetWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result =
        try {
            WidgetRefresh.refreshNow(applicationContext)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
}
