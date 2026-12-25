package com.xter.fcmxter.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.system.ShizukuShellHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * JobService that automatically resets the system assistant from "none" back to
 * Google (Gemini) after reboot or OTA updates so screen context stays functional.
 */
class AssistantRebindJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        val appCtx = applicationContext ?: this
        if (!WatchdogJobService.isUserUnlocked(appCtx)) {
            if (PreferencesRepository.isAssistantAutoRebindDirectBootSafe(appCtx)) {
                scheduleImmediate(appCtx, 15_000L)
            }
            return false
        }
        if (PreferencesRepository.isAccessBlockedSync(appCtx) ||
            !PreferencesRepository.isAssistantAutoRebindEnabledSync(appCtx)
        ) {
            return false
        }

        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                ShizukuShellHelper.rebindGoogleAssistant(appCtx)
            }
            runCatching { jobFinished(params, false) }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    companion object {
        private const val JOB_ID_REBIND = 7821

        fun scheduleImmediate(context: Context, delayMs: Long = 5_000L) {
            val appCtx = context.applicationContext ?: context
            runCatching {
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                    ?: return
                val component = ComponentName(appCtx, AssistantRebindJobService::class.java)
                val info = JobInfo.Builder(JOB_ID_REBIND, component)
                    .setMinimumLatency(delayMs.coerceAtLeast(1_000L))
                    .setOverrideDeadline((delayMs + 30_000L).coerceAtLeast(30_000L))
                    .setPersisted(true)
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
                scheduler.cancel(JOB_ID_REBIND)
            }
        }
    }
}
