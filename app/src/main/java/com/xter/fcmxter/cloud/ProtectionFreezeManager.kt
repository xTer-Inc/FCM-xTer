package com.xter.fcmxter.cloud

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.receiver.BootAndProtectionReceiver
import com.xter.fcmxter.service.FcmKeepAliveService
import com.xter.fcmxter.service.FcmNetworkPulseVpnService
import com.xter.fcmxter.worker.ProtectionSyncWorker

object ProtectionFreezeManager {

    private const val KEEPALIVE_RESTART_REQUEST_CODE = 2002

    fun freezeAll(context: Context) {
        val appCtx = context.applicationContext ?: context

        // Disable keep-alive flag BEFORE stopping service so onDestroy never schedules a restart alarm
        PreferencesRepository.setKeepAliveEnabledSync(appCtx, false)

        runCatching { FcmKeepAliveService.stop(appCtx) }
        runCatching { appCtx.stopService(Intent(appCtx, FcmKeepAliveService::class.java)) }
        runCatching { appCtx.stopService(Intent(appCtx, FcmNetworkPulseVpnService::class.java)) }

        runCatching {
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(FcmKeepAliveService.NOTIFICATION_ID)
        }

        runCatching { com.xter.fcmxter.system.UsbDebugShieldManager.restoreIfShielded(appCtx) }
        runCatching { com.xter.fcmxter.service.FcmGuardService.stop(appCtx) }
        runCatching { com.xter.fcmxter.service.AppHideWatchService.stop(appCtx) }
        runCatching { com.xter.fcmxter.service.GeminiOverlayBarService.stop(appCtx) }
        runCatching { com.xter.fcmxter.service.GeminiEventLogService.stop(appCtx) }
        runCatching { com.xter.fcmxter.service.AdbPairingService.stopDiscovery(appCtx) }
        runCatching { com.xter.fcmxter.service.WatchdogJobService.cancel(appCtx) }
        runCatching { com.xter.fcmxter.service.FcmGuardJobService.cancel(appCtx) }
        runCatching { com.xter.fcmxter.service.AssistantRebindJobService.cancel(appCtx) }
        runCatching { ProtectionSyncWorker.cancel(appCtx) }
        runCatching { WorkManager.getInstance(appCtx).cancelAllWork() }

        runCatching {
            val restartIntent = Intent(appCtx, BootAndProtectionReceiver::class.java).apply {
                action = FcmKeepAliveService.ACTION_RESTART_KEEPALIVE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                appCtx,
                KEEPALIVE_RESTART_REQUEST_CODE,
                restartIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pendingIntent != null) {
                val alarmManager = appCtx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                alarmManager?.cancel(pendingIntent)
                pendingIntent.cancel()
            }
        }
    }
}
