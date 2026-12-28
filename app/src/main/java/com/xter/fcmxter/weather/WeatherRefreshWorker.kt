package com.xter.fcmxter.weather

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.widget.xTerWeatherWidgetProvider
import java.util.concurrent.TimeUnit

class WeatherRefreshWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        if (PreferencesRepository.isAccessBlockedSync(applicationContext)) {
            return Result.success()
        }
        val config = WeatherRepository.loadConfig(applicationContext)
        WeatherRepository.fetchWeather(
            applicationContext,
            useGpsIfEnabled = config.autoFollowLocation
        )
        xTerWeatherWidgetProvider.updateAllWidgets(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "xter_weather_periodic_refresh"

        fun schedule(context: Context, intervalMinutes: Int) {
            val wm = WorkManager.getInstance(context.applicationContext ?: context)
            if (intervalMinutes <= 0) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val safeInterval = intervalMinutes.coerceAtLeast(15).toLong()
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<WeatherRefreshWorker>(safeInterval, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }
    }
}
