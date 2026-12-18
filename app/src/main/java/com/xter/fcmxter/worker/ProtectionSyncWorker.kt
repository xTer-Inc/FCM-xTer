package com.xter.fcmxter.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.system.SystemProtectionHelper
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class ProtectionSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val WORK_NAME = "fcm_xter_12h_guard"

        fun schedule(context: Context) {
            if (PreferencesRepository.isAccessBlockedSync(context)) {
                cancel(context)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .build()
            val request = PeriodicWorkRequestBuilder<ProtectionSyncWorker>(
                12, TimeUnit.HOURS
            )
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }

    override suspend fun doWork(): Result {
        if (PreferencesRepository.isAccessBlockedSync(applicationContext)) {
            ProtectionFreezeManager.freezeAll(applicationContext)
            return Result.success()
        }
        val prefs = PreferencesRepository(applicationContext).preferencesFlow.first()
        val canAutoMaintain = SystemProtectionHelper.isBatteryOptimizationIgnored(applicationContext) &&
            SystemProtectionHelper.hasWriteSettings(applicationContext)
        if (prefs.autoProtectionEnabled || canAutoMaintain) {
            if (com.xter.fcmxter.system.ChineseRomEngine.detectRomProfile().usesMilletTable) {
                SystemProtectionHelper.writeMilletWhitelist(
                    applicationContext,
                    prefs.selectedPackages
                )
            }
            SystemProtectionHelper.wakeFcmAndProbeMtalk(applicationContext)
        }
        val keepAliveEnabled = PreferencesRepository.isKeepAliveEnabledSync(applicationContext) ||
            prefs.persistentNotificationEnabled
        if (keepAliveEnabled && !com.xter.fcmxter.service.FcmKeepAliveService.isRunning) {
            com.xter.fcmxter.service.FcmKeepAliveService.start(applicationContext)
        }
        return Result.success()
    }
}
