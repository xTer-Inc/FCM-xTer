package com.xter.fcmxter.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.xter.fcmxter.MainActivity
import com.xter.fcmxter.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AdbDiscoveryState(
    val isDiscovering: Boolean = false,
    val pairingHost: String = "",
    val pairingPort: Int = 0,
    val connectPort: Int = 0,
    val statusMessage: String = ""
)

/**
 * Lightweight mDNS helper service (foregroundServiceType="connectedDevice")
 * that discovers local Android Wireless Debugging pairing & connect endpoints
 * via NsdManager so users can copy the exact host:port or pair with Shizuku/ADB.
 */
class AdbPairingService : Service() {

    companion object {
        const val NOTIFICATION_ID = 1007
        const val ACTION_START = "com.xter.fcmxter.ACTION_START_ADB_DISCOVERY"
        const val ACTION_STOP = "com.xter.fcmxter.ACTION_STOP_ADB_DISCOVERY"
        private const val TYPE_PAIRING = "_adb-tls-pairing._tcp."
        private const val TYPE_CONNECT = "_adb-tls-connect._tcp."

        private val _discoveryState = MutableStateFlow(AdbDiscoveryState())
        val discoveryState: StateFlow<AdbDiscoveryState> = _discoveryState.asStateFlow()

        fun startDiscovery(context: Context) {
            val appCtx = context.applicationContext ?: context
            val intent = Intent(appCtx, AdbPairingService::class.java).apply { action = ACTION_START }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ContextCompat.startForegroundService(appCtx, intent)
                } else {
                    appCtx.startService(intent)
                }
            }
        }

        fun stopDiscovery(context: Context) {
            val appCtx = context.applicationContext ?: context
            runCatching {
                appCtx.stopService(Intent(appCtx, AdbPairingService::class.java))
            }
        }
    }

    private var nsdManager: NsdManager? = null
    private var pairingListener: NsdManager.DiscoveryListener? = null
    private var connectListener: NsdManager.DiscoveryListener? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appCtx = applicationContext ?: this
        if (intent?.action == ACTION_STOP) {
            stopNsd()
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            runCatching { stopSelf() }
            return START_NOT_STICKY
        }

        ensureChannel(appCtx)
        runCatching {
            val n = buildNotification(appCtx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    n,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(NOTIFICATION_ID, n)
            }
            startNsd(appCtx)
        }.onFailure {
            _discoveryState.value = AdbDiscoveryState(
                isDiscovering = false,
                statusMessage = it.localizedMessage ?: "Discovery unavailable"
            )
            runCatching { stopSelf() }
        }
        return START_NOT_STICKY
    }

    private fun startNsd(appCtx: Context) {
        stopNsd()
        val mgr = appCtx.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
        nsdManager = mgr
        _discoveryState.value = AdbDiscoveryState(
            isDiscovering = true,
            statusMessage = "Listening for Wireless Debugging mDNS…"
        )

        val pListener = createListener(mgr, isPairing = true)
        val cListener = createListener(mgr, isPairing = false)
        pairingListener = pListener
        connectListener = cListener

        runCatching { mgr.discoverServices(TYPE_PAIRING, NsdManager.PROTOCOL_DNS_SD, pListener) }
        runCatching { mgr.discoverServices(TYPE_CONNECT, NsdManager.PROTOCOL_DNS_SD, cListener) }
    }

    private fun createListener(mgr: NsdManager, isPairing: Boolean): NsdManager.DiscoveryListener {
        return object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                runCatching {
                    @Suppress("DEPRECATION")
                    mgr.resolveService(service, object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                        override fun onServiceResolved(serviceInfo: NsdServiceInfo) {
                            @Suppress("DEPRECATION")
                            val host = serviceInfo.host?.hostAddress.orEmpty()
                            val port = serviceInfo.port
                            val cur = _discoveryState.value
                            _discoveryState.value = if (isPairing) {
                                cur.copy(
                                    isDiscovering = true,
                                    pairingHost = host.ifBlank { cur.pairingHost },
                                    pairingPort = port,
                                    statusMessage = "Found pairing endpoint $host:$port"
                                )
                            } else {
                                cur.copy(
                                    isDiscovering = true,
                                    pairingHost = cur.pairingHost.ifBlank { host },
                                    connectPort = port,
                                    statusMessage = "Found connect endpoint $host:$port"
                                )
                            }
                        }
                    })
                }
            }
            override fun onServiceLost(service: NsdServiceInfo) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _discoveryState.value = _discoveryState.value.copy(
                    isDiscovering = false,
                    statusMessage = "mDNS error ($errorCode)"
                )
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
    }

    private fun stopNsd() {
        val mgr = nsdManager
        pairingListener?.let { runCatching { mgr?.stopServiceDiscovery(it) } }
        connectListener?.let { runCatching { mgr?.stopServiceDiscovery(it) } }
        pairingListener = null
        connectListener = null
        _discoveryState.value = _discoveryState.value.copy(isDiscovering = false)
    }

    override fun onDestroy() {
        stopNsd()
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
            1007,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, FcmKeepAliveService.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bell)
            .setContentTitle(context.getString(R.string.notification_adb_pair_title))
            .setContentText(context.getString(R.string.notification_adb_pair_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pi)
            .build()
    }
}
