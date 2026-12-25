package com.xter.fcmxter.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.os.UserManager
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.system.UsbDebugShieldManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Lightweight periodic JobService watchdog that verifies FcmKeepAliveService stays alive
 * and restarts it cleanly if killed by HyperOS / OriginOS / ColorOS memory managers.
 */
class WatchdogJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean {
        val appCtx = applicationContext ?: this
        val isUnlocked = isUserUnlocked(appCtx)

        if (!isUnlocked) {
            // Direct Boot pre-unlock path: rely strictly on device-protected storage flags
            val dpKeepAlive = PreferencesRepository.isKeepAliveEnabledDirectBootSafe(appCtx)
            val dpBlocked = PreferencesRepository.isAccessBlockedDirectBootSafe(appCtx)
            if (dpKeepAlive && !dpBlocked && !FcmKeepAliveService.isRunning) {
                FcmKeepAliveService.start(appCtx)
            }
            return false
        }

        if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
            ProtectionFreezeManager.freezeAll(appCtx)
            cancel(appCtx)
            return false
        }

        val keepAliveEnabled = PreferencesRepository.isKeepAliveEnabledSync(appCtx)
        val shieldEnabled = PreferencesRepository.isUsbDebugShieldEnabledSync(appCtx)

        if ((keepAliveEnabled || shieldEnabled) && !FcmKeepAliveService.isRunning) {
            FcmKeepAliveService.start(appCtx)
        }

        if (shieldEnabled) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { UsbDebugShieldManager.checkAndApplyOnce(appCtx) }
                runCatching { jobFinished(params, false) }
            }
            return true
        }

        return false
    }

    override fun onStopJob(params: JobParameters?): Boolean = true

    companion object {
        private const val JOB_ID_PERIODIC = 7801
        private const val JOB_ID_IMMEDIATE = 7802
        private const val PERIODIC_INTERVAL_MS = 15 * 60_000L

        fun isUserUnlocked(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching {
                    val um = context.getSystemService(Context.USER_SERVICE) as? UserManager
                    um?.isUserUnlocked ?: true
                }.getOrDefault(true)
            } else {
                true
            }
        }

        fun schedule(context: Context) {
            val appCtx = context.applicationContext ?: context
            runCatching {
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                    ?: return
                val existing = scheduler.getPendingJob(JOB_ID_PERIODIC)
                if (existing != null) return

                val component = ComponentName(appCtx, WatchdogJobService::class.java)
                val builder = JobInfo.Builder(JOB_ID_PERIODIC, component)
                    .setPeriodic(PERIODIC_INTERVAL_MS)
                    .setPersisted(true)
                    .setRequiresCharging(false)
                    .setRequiresDeviceIdle(false)
                scheduler.schedule(builder.build())
            }
        }

        fun scheduleImmediate(context: Context, delayMs: Long = 10_000L) {
            val appCtx = context.applicationContext ?: context
            runCatching {
                val scheduler = appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                    ?: return
                val component = ComponentName(appCtx, WatchdogJobService::class.java)
                val builder = JobInfo.Builder(JOB_ID_IMMEDIATE, component)
                    .setMinimumLatency(delayMs.coerceAtLeast(1_000L))
                    .setOverrideDeadline((delayMs + 30_000L).coerceAtLeast(30_000L))
                    .setRequiresCharging(false)
                    .setRequiresDeviceIdle(false)
                scheduler.schedule(builder.build())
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
