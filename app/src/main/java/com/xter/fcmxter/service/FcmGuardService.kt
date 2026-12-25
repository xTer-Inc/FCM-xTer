package com.xter.fcmxter.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.xter.fcmxter.MainActivity
import com.xter.fcmxter.R
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.system.ShizukuShellHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Lightweight multi-layer guard service keeping FCM Keep-Alive and enabled
 * Gemini/Assistant background fixes synchronized across HyperOS, OriginOS, and ColorOS.
 */
class FcmGuardService : Service() {

    companion object {
        const val NOTIFICATION_ID = 1003
        const val ACTION_START = "com.xter.fcmxter.ACTION_START_GUARD"
        const val ACTION_STOP = "com.xter.fcmxter.ACTION_STOP_GUARD"
        private const val CHECK_INTERVAL_MS = 3 * 60_000L

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val appCtx = context.applicationContext ?: context
            if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
                ProtectionFreezeManager.freezeAll(appCtx)
                return
            }
            val intent = Intent(appCtx, FcmGuardService::class.java).apply { action = ACTION_START }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(appCtx, intent)
                } else {
                    appCtx.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext ?: context
            runCatching {
                appCtx.stopService(Intent(appCtx, FcmGuardService::class.java))
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appCtx = applicationContext ?: this
        if (intent?.action == ACTION_STOP || PreferencesRepository.isAccessBlockedSync(appCtx)) {
            isRunning = false
            monitorJob?.cancel()
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            runCatching { stopSelf() }
            return START_NOT_STICKY
        }

        ensureChannel(appCtx)
        runCatching {
            val n = buildNotification(appCtx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, n)
            }
            isRunning = true
            startMonitorLoop(appCtx)
            return START_STICKY
        }.onFailure {
            isRunning = false
            runCatching { stopSelf() }
        }
        return START_NOT_STICKY
    }

    private fun startMonitorLoop(appCtx: Context) {
        if (monitorJob?.isActive == true) return
        monitorJob = scope.launch {
            while (isActive) {
                if (!WatchdogJobService.isUserUnlocked(appCtx)) {
                    delay(10_000L)
                    continue
                }
                if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
                    ProtectionFreezeManager.freezeAll(appCtx)
                    stopSelf()
                    break
                }
                if (PreferencesRepository.isKeepAliveEnabledSync(appCtx) && !FcmKeepAliveService.isRunning) {
                    FcmKeepAliveService.start(appCtx)
                }
                if (PreferencesRepository.isAssistantAutoRebindEnabledSync(appCtx)) {
                    val current = ShizukuShellHelper.getSetting(appCtx, "secure", "assistant")
                    if (current.isBlank() || current == "none") {
                        ShizukuShellHelper.rebindGoogleAssistant(appCtx)
                    }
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
                delay(CHECK_INTERVAL_MS)
            }
        }
    }

    override fun onDestroy() {
        isRunning = false
        monitorJob?.cancel()
        monitorJob = null
        scope.cancel()
        val appCtx = applicationContext ?: this
        if (!PreferencesRepository.isAccessBlockedSync(appCtx) &&
            PreferencesRepository.isAnyBackgroundGuardNeededSync(appCtx)
        ) {
            FcmGuardJobService.scheduleImmediate(appCtx, 8_000L)
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                if (nm.getNotificationChannel(FcmKeepAliveService.CHANNEL_ID) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(
                            FcmKeepAliveService.CHANNEL_ID,
                            context.getString(R.string.notification_channel_keepalive),
                            NotificationManager.IMPORTANCE_LOW
                        ).apply { setShowBadge(false) }
                    )
                }
            }
        }
    }

    private fun buildNotification(context: Context): Notification {
        val pi = PendingIntent.getActivity(
            context,
            1003,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, FcmKeepAliveService.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bell)
            .setContentTitle(context.getString(R.string.notification_guard_title))
            .setContentText(context.getString(R.string.notification_guard_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pi)
            .build()
    }
}
