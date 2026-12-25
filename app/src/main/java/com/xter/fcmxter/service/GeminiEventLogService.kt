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
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.xter.fcmxter.MainActivity
import com.xter.fcmxter.R
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.system.GeminiAssistantController
import com.xter.fcmxter.system.ShizukuShellHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Watches system event logs (requires READ_LOGS) to intercept domestic Xiaomi
 * HyperAI / XiaoAi power-button wake triggers and redirect directly to Gemini.
 */
class GeminiEventLogService : Service() {

    companion object {
        const val NOTIFICATION_ID = 1006
        const val ACTION_START = "com.xter.fcmxter.ACTION_START_EVENT_LOG"
        const val ACTION_STOP = "com.xter.fcmxter.ACTION_STOP_EVENT_LOG"
        private const val TRIGGER_COOLDOWN_MS = 2_000L

        @Volatile
        var isRunning: Boolean = false
            private set

        private val ASSISTANT_WAKE_TOKENS = listOf(
            "com.miui.voiceassist",
            "power_long_press_voice_assist",
            "XiaoAi",
            "HyperAI",
            "START_VOICE_ASSIST"
        )

        fun start(context: Context) {
            val appCtx = context.applicationContext ?: context
            if (PreferencesRepository.isAccessBlockedSync(appCtx)) return
            if (!ShizukuShellHelper.hasReadLogsPermission(appCtx)) return
            val intent = Intent(appCtx, GeminiEventLogService::class.java).apply {
                action = ACTION_START
            }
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
                appCtx.stopService(Intent(appCtx, GeminiEventLogService::class.java))
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var logJob: Job? = null
    @Volatile
    private var logProcess: Process? = null
    @Volatile
    private var lastRedirectMs: Long = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appCtx = applicationContext ?: this
        if (intent?.action == ACTION_STOP ||
            PreferencesRepository.isAccessBlockedSync(appCtx) ||
            !ShizukuShellHelper.hasReadLogsPermission(appCtx)
        ) {
            stopWatching()
            isRunning = false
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
            startLogWatcher(appCtx)
            return START_STICKY
        }.onFailure {
            isRunning = false
            runCatching { stopSelf() }
        }
        return START_NOT_STICKY
    }

    private fun startLogWatcher(appCtx: Context) {
        if (logJob?.isActive == true) return
        logJob = scope.launch {
            while (isActive && PreferencesRepository.isPowerButtonGeminiEnabledSync(appCtx)) {
                try {
                    runCatching {
                        Runtime.getRuntime().exec(arrayOf("logcat", "-c")).waitFor()
                    }
                    val process = Runtime.getRuntime().exec(
                        arrayOf("logcat", "-v", "brief", "-b", "events", "-b", "main", "*:I")
                    )
                    logProcess = process
                    val reader = BufferedReader(InputStreamReader(process.inputStream))
                    while (isActive && PreferencesRepository.isPowerButtonGeminiEnabledSync(appCtx)) {
                        val line = reader.readLine() ?: break
                        val matched = ASSISTANT_WAKE_TOKENS.any { token ->
                            line.contains(token, ignoreCase = true)
                        }
                        if (matched &&
                            !line.contains("com.xter.fcmxter", ignoreCase = true) &&
                            !line.contains("com.google.android.apps.bard", ignoreCase = true)
                        ) {
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastRedirectMs > TRIGGER_COOLDOWN_MS) {
                                lastRedirectMs = now
                                GeminiAssistantController.launchGemini(appCtx)
                            }
                        }
                    }
                } catch (_: Throwable) {
                } finally {
                    runCatching { logProcess?.destroy() }
                    logProcess = null
                }
                delay(2_000L)
            }
        }
    }

    private fun stopWatching() {
        logJob?.cancel()
        logJob = null
        runCatching { logProcess?.destroy() }
        logProcess = null
    }

    override fun onDestroy() {
        stopWatching()
        isRunning = false
        scope.cancel()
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
            1006,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, FcmKeepAliveService.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_gemini)
            .setContentTitle(context.getString(R.string.notification_event_log_title))
            .setContentText(context.getString(R.string.notification_event_log_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pi)
            .build()
    }
}
