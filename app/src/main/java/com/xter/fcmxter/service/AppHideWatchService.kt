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
import com.xter.fcmxter.system.UsbDebugShieldManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Dedicated foreground watcher that reversibly hides USB Debug / Developer Options
 * and optionally toggles per-app Force Dark Mode while user-selected apps are in front.
 */
class AppHideWatchService : Service() {

    companion object {
        const val NOTIFICATION_ID = 1004
        const val ACTION_START = "com.xter.fcmxter.ACTION_START_APP_HIDE_WATCH"
        const val ACTION_STOP = "com.xter.fcmxter.ACTION_STOP_APP_HIDE_WATCH"
        private const val POLL_INTERVAL_MS = 1_800L

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val appCtx = context.applicationContext ?: context
            if (PreferencesRepository.isAccessBlockedSync(appCtx)) return
            val intent = Intent(appCtx, AppHideWatchService::class.java).apply { action = ACTION_START }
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
                appCtx.stopService(Intent(appCtx, AppHideWatchService::class.java))
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var watchJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appCtx = applicationContext ?: this
        if (intent?.action == ACTION_STOP || PreferencesRepository.isAccessBlockedSync(appCtx)) {
            isRunning = false
            watchJob?.cancel()
            runCatching { UsbDebugShieldManager.restoreIfShielded(appCtx) }
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            runCatching { stopSelf() }
            return START_NOT_STICKY
        }

        ensureChannel(appCtx)
        runCatching {
            val notification = buildNotification(appCtx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            isRunning = true
            startWatchLoop(appCtx)
            return START_STICKY
        }.onFailure {
            isRunning = false
            runCatching { stopSelf() }
        }
        return START_NOT_STICKY
    }

    private fun startWatchLoop(appCtx: Context) {
        if (watchJob?.isActive == true) return
        watchJob = scope.launch {
            while (isActive) {
                if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
                    ProtectionFreezeManager.freezeAll(appCtx)
                    stopSelf()
                    break
                }
                val needed = PreferencesRepository.isUsbDebugShieldEnabledSync(appCtx) ||
                    PreferencesRepository.isForceDarkPerAppEnabledSync(appCtx)
                if (!needed) {
                    UsbDebugShieldManager.restoreIfShielded(appCtx)
                    stopSelf()
                    break
                }
                if (WatchdogJobService.isUserUnlocked(appCtx)) {
                    runCatching { UsbDebugShieldManager.checkAndApplyOnce(appCtx) }
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    override fun onDestroy() {
        isRunning = false
        watchJob?.cancel()
        watchJob = null
        scope.cancel()
        runCatching { UsbDebugShieldManager.restoreIfShielded(applicationContext ?: this) }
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
            1004,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, FcmKeepAliveService.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bell)
            .setContentTitle(context.getString(R.string.notification_app_hide_title))
            .setContentText(context.getString(R.string.notification_app_hide_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pi)
            .build()
    }
}
