package com.xter.fcmxter.cloud

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import androidx.work.WorkManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.receiver.BootAndProtectionReceiver
import com.xter.fcmxter.service.FcmKeepAliveService
import com.xter.fcmxter.service.FcmNetworkPulseVpnService
import com.xter.fcmxter.service.FloatingTranslateService
import com.xter.fcmxter.service.KeepAliveTileService
import com.xter.fcmxter.service.LiveSubtitleService
import com.xter.fcmxter.service.ScreenTranslateService
import com.xter.fcmxter.service.SubtitleTranslateTileService
import com.xter.fcmxter.worker.ProtectionSyncWorker

object ProtectionFreezeManager {

    private const val KEEPALIVE_RESTART_REQUEST_CODE = 2002

    fun freezeAll(context: Context) {
        val appCtx = context.applicationContext ?: context

        // Disable keep-alive & overlay flags BEFORE stopping services so onDestroy never restarts them
        PreferencesRepository.setKeepAliveEnabledSync(appCtx, false)
        PreferencesRepository.setFloatingTranslateEnabledSync(appCtx, false)
        PreferencesRepository.setScreenTranslateEnabledSync(appCtx, false)
        PreferencesRepository.setLiveSubtitleEnabledSync(appCtx, false)

        runCatching { FcmKeepAliveService.stop(appCtx) }
        runCatching { appCtx.stopService(Intent(appCtx, FcmKeepAliveService::class.java)) }
        runCatching { appCtx.stopService(Intent(appCtx, FcmNetworkPulseVpnService::class.java)) }

        runCatching {
            val nm = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.cancel(FcmKeepAliveService.NOTIFICATION_ID)
            nm?.cancel(FloatingTranslateService.NOTIFICATION_ID)
            nm?.cancel(ScreenTranslateService.NOTIFICATION_ID)
            nm?.cancel(LiveSubtitleService.NOTIFICATION_ID)
        }

        runCatching { com.xter.fcmxter.service.FcmGuardService.stop(appCtx) }
        runCatching { com.xter.fcmxter.service.GeminiOverlayBarService.stop(appCtx) }
        runCatching { FloatingTranslateService.stop(appCtx) }
        runCatching { ScreenTranslateService.stop(appCtx) }
        runCatching { LiveSubtitleService.stop(appCtx) }
        runCatching { com.xter.fcmxter.service.WatchdogJobService.cancel(appCtx) }
        runCatching { com.xter.fcmxter.service.FcmGuardJobService.cancel(appCtx) }
        runCatching { com.xter.fcmxter.service.AssistantRebindJobService.cancel(appCtx) }
        runCatching { ProtectionSyncWorker.cancel(appCtx) }
        runCatching { WorkManager.getInstance(appCtx).cancelAllWork() }

        refreshQuickSettingsTiles(appCtx)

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

    fun refreshQuickSettingsTiles(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        val appCtx = context.applicationContext ?: context
        runCatching {
            TileService.requestListeningState(
                appCtx,
                ComponentName(appCtx, SubtitleTranslateTileService::class.java)
            )
        }
        runCatching {
            TileService.requestListeningState(
                appCtx,
                ComponentName(appCtx, KeepAliveTileService::class.java)
            )
        }
    }
}
