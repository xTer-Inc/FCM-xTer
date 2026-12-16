package com.xter.fcmxter.service

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicReference

/**
 * Lightweight, zero-traffic local loopback VpnService used solely to dispatch a genuine
 * system-wide ConnectivityManager network change event for 600ms without adding any routes,
 * so existing Wi-Fi/5G internet is never interrupted while Google Play Services resets
 * its stalled Reconnect Scheduler Alarm (PT-1H backoff).
 */
class FcmNetworkPulseVpnService : VpnService() {

    companion object {
        const val ACTION_PULSE = "com.xter.fcmxter.ACTION_VPN_NETWORK_PULSE"
        const val PULSE_DURATION_MS = 600L
        private const val LOCAL_TUN_IP = "10.255.255.1"
        private const val LOCAL_TUN_PREFIX = 32
        private const val LOCAL_TUN_MTU = 1500

        private val pendingPulse = AtomicReference<CompletableDeferred<Boolean>?>(null)

        fun isPrepared(context: Context): Boolean =
            runCatching { prepare(context) == null }.getOrDefault(false)

        fun prepareIntent(context: Context): Intent? =
            runCatching { prepare(context) }.getOrNull()

        suspend fun triggerPulse(context: Context, timeoutMs: Long = 2200L): Boolean {
            if (!isPrepared(context)) return false

            val deferred = CompletableDeferred<Boolean>()
            pendingPulse.getAndSet(deferred)?.complete(false)

            val intent = Intent(context, FcmNetworkPulseVpnService::class.java).apply {
                action = ACTION_PULSE
            }
            val started = runCatching {
                context.startService(intent) != null
            }.getOrDefault(false)

            if (!started) {
                pendingPulse.compareAndSet(deferred, null)
                deferred.complete(false)
                return false
            }

            val result = withTimeoutOrNull(timeoutMs) { deferred.await() } ?: false
            pendingPulse.compareAndSet(deferred, null)
            return result
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var tunInterface: ParcelFileDescriptor? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!isPrepared(applicationContext)) {
            completePending(false)
            stopSelf()
            return START_NOT_STICKY
        }

        serviceScope.launch {
            var success = false
            try {
                closeTunQuietly()
                val builder = Builder()
                    .setSession("FCM xTer Network Pulse")
                    .addAddress(LOCAL_TUN_IP, LOCAL_TUN_PREFIX)
                    .setMtu(LOCAL_TUN_MTU)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    builder.setMetered(false)
                }

                // Intentionally add NO routes so existing Wi-Fi / 5G internet is never interrupted.
                val established = builder.establish()
                if (established != null) {
                    tunInterface = established
                    delay(PULSE_DURATION_MS)
                    closeTunQuietly()
                    success = true
                }
            } catch (_: Throwable) {
                closeTunQuietly()
            } finally {
                completePending(success)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onRevoke() {
        closeTunQuietly()
        completePending(false)
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        closeTunQuietly()
        completePending(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun closeTunQuietly() {
        val current = tunInterface
        tunInterface = null
        if (current != null) {
            runCatching { current.close() }
        }
    }

    private fun completePending(success: Boolean) {
        pendingPulse.getAndSet(null)?.complete(success)
    }
}
