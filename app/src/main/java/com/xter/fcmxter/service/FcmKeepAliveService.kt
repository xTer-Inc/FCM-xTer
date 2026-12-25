package com.xter.fcmxter.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.xter.fcmxter.MainActivity
import com.xter.fcmxter.R
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.receiver.BootAndProtectionReceiver
import com.xter.fcmxter.system.SystemProtectionHelper
import com.xter.fcmxter.system.UsbDebugShieldManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class FcmKeepAliveService : Service() {

    companion object {
        const val CHANNEL_ID = "fcm_xter_keepalive"
        const val NOTIFICATION_ID = 1001
        const val ACTION_START = "com.xter.fcmxter.ACTION_START_KEEPALIVE"
        const val ACTION_STOP = "com.xter.fcmxter.ACTION_STOP_KEEPALIVE"
        const val ACTION_RESTART_KEEPALIVE = "com.xter.fcmxter.ACTION_RESTART_KEEPALIVE"
        private const val HEARTBEAT_INTERVAL_MS = 4 * 60_000L
        private const val AUTO_VPN_RECOVERY_COOLDOWN_MS = 10 * 60_000L

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val appCtx = context.applicationContext ?: context
            if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
                ProtectionFreezeManager.freezeAll(appCtx)
                return
            }
            PreferencesRepository.setKeepAliveEnabledSync(appCtx, true)
            val intent = Intent(appCtx, FcmKeepAliveService::class.java).apply {
                action = ACTION_START
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(context, intent)
                } else {
                    context.startService(intent)
                }
            } catch (t: Throwable) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    t is android.app.ForegroundServiceStartNotAllowedException
                ) {
                    android.util.Log.w("FcmKeepAliveService", "FGS start not allowed in background", t)
                } else {
                    android.util.Log.w("FcmKeepAliveService", "Failed to start keep-alive service", t)
                }
            }
        }

        fun stop(context: Context) {
            PreferencesRepository.setKeepAliveEnabledSync(context, false)
            val intent = Intent(context, FcmKeepAliveService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Throwable) {
            }
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var preferencesRepository: PreferencesRepository
    private var milletObserver: ContentObserver? = null
    private var screenUnlockReceiver: BroadcastReceiver? = null
    private var heartbeatJob: Job? = null
    private var usbDebugShieldJob: Job? = null
    @Volatile
    private var lastAutoVpnPulseMs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = PreferencesRepository(applicationContext)
        ensureNotificationChannel()
        registerMilletObserver()
        registerScreenUnlockReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (PreferencesRepository.isAccessBlockedSync(applicationContext)) {
            PreferencesRepository.setKeepAliveEnabledSync(applicationContext, false)
            isRunning = false
            heartbeatJob?.cancel()
            heartbeatJob = null
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            runCatching { stopSelf() }
            ProtectionFreezeManager.freezeAll(applicationContext)
            return START_NOT_STICKY
        }

        if (intent?.action == ACTION_STOP) {
            PreferencesRepository.setKeepAliveEnabledSync(applicationContext, false)
            isRunning = false
            heartbeatJob?.cancel()
            heartbeatJob = null
            usbDebugShieldJob?.cancel()
            usbDebugShieldJob = null
            runCatching { UsbDebugShieldManager.restoreIfShielded(applicationContext) }
            runCatching { WatchdogJobService.cancel(applicationContext) }
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            runCatching { stopSelf() }
            return START_NOT_STICKY
        }

        try {
            val notification = buildNotification()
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
            PreferencesRepository.setKeepAliveEnabledSync(applicationContext, true)
            runCatching { WatchdogJobService.schedule(applicationContext) }
            startHeartbeatLoop()
            startUsbDebugShieldLoop()
            return START_STICKY
        } catch (t: Throwable) {
            android.util.Log.w("FcmKeepAliveService", "startForeground failed safely", t)
            isRunning = false
            runCatching { stopSelf() }
            return START_NOT_STICKY
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!PreferencesRepository.isAccessBlockedSync(applicationContext) &&
            PreferencesRepository.isKeepAliveEnabledSync(applicationContext)
        ) {
            scheduleImmediateRestart()
        }
    }

    override fun onDestroy() {
        val shouldRestart = !PreferencesRepository.isAccessBlockedSync(applicationContext) &&
            PreferencesRepository.isKeepAliveEnabledSync(applicationContext)
        isRunning = false
        heartbeatJob?.cancel()
        heartbeatJob = null
        usbDebugShieldJob?.cancel()
        usbDebugShieldJob = null
        milletObserver?.let {
            runCatching { contentResolver.unregisterContentObserver(it) }
        }
        milletObserver = null
        screenUnlockReceiver?.let {
            runCatching { unregisterReceiver(it) }
        }
        screenUnlockReceiver = null
        serviceScope.cancel()
        if (shouldRestart) {
            scheduleImmediateRestart()
            runCatching { WatchdogJobService.scheduleImmediate(applicationContext, 8_000L) }
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startHeartbeatLoop() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob = serviceScope.launch {
            while (isActive) {
                runCatching { enforceProtectionAndWake() }
                delay(HEARTBEAT_INTERVAL_MS)
            }
        }
    }

    private fun startUsbDebugShieldLoop() {
        if (usbDebugShieldJob?.isActive == true) return
        usbDebugShieldJob = serviceScope.launch {
            while (isActive) {
                if (WatchdogJobService.isUserUnlocked(applicationContext) &&
                    PreferencesRepository.isUsbDebugShieldEnabledSync(applicationContext)
                ) {
                    runCatching { UsbDebugShieldManager.checkAndApplyOnce(applicationContext) }
                    delay(2_500L)
                } else {
                    delay(5_000L)
                }
            }
        }
    }

    private fun scheduleImmediateRestart() {
        runCatching {
            val restartIntent = Intent(applicationContext, BootAndProtectionReceiver::class.java).apply {
                action = ACTION_RESTART_KEEPALIVE
            }
            val pendingIntent = PendingIntent.getBroadcast(
                applicationContext,
                2002,
                restartIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val alarmManager = getSystemService(Context.ALARM_SERVICE) as? AlarmManager
            alarmManager?.set(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                SystemClock.elapsedRealtime() + 800L,
                pendingIntent
            )
            sendBroadcast(restartIntent)
        }
    }

    private fun registerScreenUnlockReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (PreferencesRepository.isAccessBlockedSync(applicationContext)) {
                    ProtectionFreezeManager.freezeAll(applicationContext)
                    return
                }
                if (intent?.action == Intent.ACTION_USER_PRESENT) {
                    serviceScope.launch {
                        enforceProtectionAndWake()
                    }
                }
            }
        }
        screenUnlockReceiver = receiver
        runCatching {
            ContextCompat.registerReceiver(
                this,
                receiver,
                IntentFilter(Intent.ACTION_USER_PRESENT),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    private fun registerMilletObserver() {
        if (!com.xter.fcmxter.system.ChineseRomEngine.detectRomProfile().usesMilletTable) return
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                super.onChange(selfChange, uri)
                if (SystemProtectionHelper.isWritingMillet) return
                if (PreferencesRepository.isAccessBlockedSync(applicationContext)) {
                    ProtectionFreezeManager.freezeAll(applicationContext)
                    return
                }
                serviceScope.launch {
                    val prefs = preferencesRepository.preferencesFlow.first()
                    if (SystemProtectionHelper.hasWriteSettings(applicationContext) &&
                        !SystemProtectionHelper.hasAllMandatoryCorePackages(applicationContext)
                    ) {
                        SystemProtectionHelper.writeMilletWhitelist(
                            applicationContext,
                            prefs.selectedPackages
                        )
                    } else {
                        enforceProtectionAndWake()
                    }
                }
            }
        }
        milletObserver = observer
        val uris = listOfNotNull(
            runCatching { Settings.System.getUriFor(SystemProtectionHelper.MILLET_KEY) }.getOrNull(),
            runCatching { Settings.System.getUriFor("system_locales") }.getOrNull(),
            runCatching { Settings.Global.getUriFor(SystemProtectionHelper.LEGACY_MILLET_KEY) }.getOrNull(),
            runCatching { Settings.System.getUriFor(SystemProtectionHelper.LEGACY_MILLET_KEY) }.getOrNull()
        )
        uris.forEach { uri ->
            try {
                contentResolver.registerContentObserver(uri, false, observer)
            } catch (_: Throwable) {
            }
        }
    }

    private suspend fun enforceProtectionAndWake() {
        if (PreferencesRepository.isAccessBlockedSync(applicationContext)) {
            ProtectionFreezeManager.freezeAll(applicationContext)
            return
        }
        val prefs = preferencesRepository.preferencesFlow.first()
        if (com.xter.fcmxter.system.ChineseRomEngine.detectRomProfile().usesMilletTable) {
            SystemProtectionHelper.writeMilletWhitelist(
                applicationContext,
                prefs.selectedPackages
            )
        }
        val result = SystemProtectionHelper.wakeFcmAndProbeMtalk(applicationContext)
        val now = SystemClock.elapsedRealtime()
        if (!result.mtalkReachable &&
            result.networkConnected &&
            (now - lastAutoVpnPulseMs) >= AUTO_VPN_RECOVERY_COOLDOWN_MS
        ) {
            lastAutoVpnPulseMs = now
            // Never auto-start FcmNetworkPulseVpnService or call VpnService.prepare() in background
            // service so active external VPNs (V2Ray, WARP, Tailscale, etc.) are never disconnected.
            SystemProtectionHelper.runAggressiveFcmReconnectPipeline(
                context = applicationContext,
                selectedPackages = prefs.selectedPackages,
                allowVpnPulse = false
            )
        } else if (SystemProtectionHelper.isShizukuGranted() && !result.mtalkReachable) {
            SystemProtectionHelper.wakeGmsViaShizuku()
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val nm = getSystemService(NotificationManager::class.java) ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notification_channel_keepalive),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = getString(R.string.notification_channel_keepalive_desc)
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            } catch (_: Throwable) {
            }
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bell)
            .setContentTitle(getString(R.string.notification_keepalive_title))
            .setContentText(getString(R.string.notification_keepalive_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pendingIntent)
            .build()
    }
}
