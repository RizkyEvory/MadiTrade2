package com.maditrade.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.maditrade.app.MadiApp
import com.maditrade.app.domain.model.Timeframe
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class RefreshWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val repo = (applicationContext as MadiApp).container.repository
        val demo = repo.prefs.preferences.first().demoMode
        if (demo) return Result.success()
        repo.loadCandles("BTCUSDT", Timeframe.M15, demoMode = false)
        repo.recordJob("refresh_worker", "OK")
        return Result.success()
    }
}

class CalendarWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val repo = (applicationContext as MadiApp).container.repository
        repo.refreshCalendar(force = false)
        return Result.success()
    }
}

class NewsWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val repo = (applicationContext as MadiApp).container.repository
        repo.refreshNews()
        return Result.success()
    }
}

object WorkScheduler {
    fun scheduleAll(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val wm = WorkManager.getInstance(context)

        wm.enqueueUniquePeriodicWork(
            "maditrade_refresh",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<RefreshWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
        )
        wm.enqueueUniquePeriodicWork(
            "maditrade_calendar",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<CalendarWorker>(30, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
        )
        wm.enqueueUniquePeriodicWork(
            "maditrade_news",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<NewsWorker>(30, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
        )
    }
}
