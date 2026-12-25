package com.xter.fcmxter.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.system.ShizukuShellHelper

/**
 * Periodic JobService that ensures FcmGuardService and enabled assistant/shield
 * services remain scheduled and active after OEM memory cleanup.
 */
class FcmGuardJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        val appCtx = applicationContext ?: this
        if (!WatchdogJobService.isUserUnlocked(appCtx)) {
            if (!PreferencesRepository.isAccessBlockedDirectBootSafe(appCtx) &&
                PreferencesRepository.isKeepAliveEnabledDirectBootSafe(appCtx)
            ) {
                FcmKeepAliveService.start(appCtx)
            }
            return false
        }

        if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
            ProtectionFreezeManager.freezeAll(appCtx)
            cancel(appCtx)
            return false
        }

        if (PreferencesRepository.isAnyBackgroundGuardNeededSync(appCtx) && !FcmGuardService.isRunning) {
            FcmGuardService.start(appCtx)
        }
        if (PreferencesRepository.isKeepAliveEnabledSync(appCtx) && !FcmKeepAliveService.isRunning) {
            FcmKeepAliveService.start(appCtx)
        }
        if (PreferencesRepository.isAssistantAutoRebindEnabledSync(appCtx)) {
            AssistantRebindJobService.scheduleImmediate(appCtx, 2_000L)
        }
        if ((PreferencesRepository.isUsbDebugShieldEnabledSync(appCtx) ||
                PreferencesRepository.isForceDarkPerAppEnabledSync(appCtx)) &&
            !AppHideWatchService.isRunning
        ) {
            AppHideWatchService.start(appCtx)
        }
        if (PreferencesRepository.isCornerOverlayBarEnabledSync(appCtx) &&
            ShizukuShellHelper.hasOverlayPermission(appCtx) &&
            !GeminiOverlayBarService.isRunning
        ) {
            GeminiOverlayBarService.start(appCtx)
        }
        if (PreferencesRepository.isPowerButtonGeminiEnabledSync(appCtx) &&
            ShizukuShellHelper.hasReadLogsPermission(appCtx) &&
            !GeminiEventLogService.isRunning
        ) {
            GeminiEventLogService.start(appCtx)
        }
        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    companion object {
        private const val JOB_ID_PERIODIC = 7811
        private const val JOB_ID_IMMEDIATE = 7812
        private const val PERIODIC_INTERVAL_MS = 15 * 60_000L

        fun schedule(context: Context) {
            val appCtx = context.applicationContext ?: context
            runCatching {
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                    ?: return
                if (scheduler.getPendingJob(JOB_ID_PERIODIC) != null) return
                val component = ComponentName(appCtx, FcmGuardJobService::class.java)
                val info = JobInfo.Builder(JOB_ID_PERIODIC, component)
                    .setPeriodic(PERIODIC_INTERVAL_MS)
                    .setPersisted(true)
                    .setRequiresCharging(false)
                    .setRequiresDeviceIdle(false)
                    .build()
                scheduler.schedule(info)
            }
        }

        fun scheduleImmediate(context: Context, delayMs: Long = 8_000L) {
            val appCtx = context.applicationContext ?: context
            runCatching {
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                    ?: return
                val component = ComponentName(appCtx, FcmGuardJobService::class.java)
                val info = JobInfo.Builder(JOB_ID_IMMEDIATE, component)
                    .setMinimumLatency(delayMs.coerceAtLeast(1_000L))
                    .setOverrideDeadline((delayMs + 30_000L).coerceAtLeast(30_000L))
                    .setRequiresCharging(false)
                    .setRequiresDeviceIdle(false)
                    .build()
                scheduler.schedule(info)
            }
        }

        fun cancel(context: Context) {
            val appCtx = context.applicationContext ?: context
            runCatching {
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                    ?: return
                scheduler.cancel(JOB_ID_PERIODIC)
                scheduler.cancel(JOB_ID_IMMEDIATE)
            }
        }
    }
}
