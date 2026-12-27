package com.xter.fcmxter.service

import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.Context

/**
 * Legacy JobService retained for safe cancellation during upgrades from older versions.
 * Automatic privileged assistant rewriting has been removed in xTer Flow v1.2.31.
 */
class AssistantRebindJobService : JobService() {

    override fun onStartJob(params: JobParameters?): Boolean = false

    override fun onStopJob(params: JobParameters?): Boolean = false

    companion object {
        private const val JOB_ID_REBIND = 7821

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
