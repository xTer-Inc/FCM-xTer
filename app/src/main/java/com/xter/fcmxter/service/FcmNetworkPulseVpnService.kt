package com.xter.fcmxter.service

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import com.xter.fcmxter.data.PreferencesRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean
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
        private val pulseActive = AtomicBoolean(false)

        val isPulseActive: Boolean
            get() = pulseActive.get()

        /**
         * Returns true if another VPN (e.g. V2Ray, Xray, Cloudflare WARP, Tailscale) is currently
         * active on the device, excluding this service's own 600ms loopback pulse.
         */
        fun isExternalVpnActive(context: Context): Boolean {
            if (pulseActive.get()) return false
            return runCatching {
                val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                    ?: return@runCatching false
                val activeCaps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
                if (activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                    return@runCatching true
                }
                @Suppress("DEPRECATION")
                cm.allNetworks.any { net ->
                    cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                }
            }.getOrDefault(false)
        }

        fun isPrepared(context: Context): Boolean =
            runCatching { prepare(context) == null }.getOrDefault(false)

        fun prepareIntent(context: Context): Intent? {
            if (isExternalVpnActive(context)) return null
            return runCatching { prepare(context) }.getOrNull()
        }

        suspend fun triggerPulse(context: Context, timeoutMs: Long = 2200L): Boolean {
            if (PreferencesRepository.isAccessBlockedSync(context)) return false
            if (isExternalVpnActive(context)) return false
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
        if (PreferencesRepository.isAccessBlockedSync(applicationContext) ||
            isExternalVpnActive(applicationContext) ||
            !isPrepared(applicationContext)
        ) {
            completePending(false)
            stopSelf()
            return START_NOT_STICKY
        }

        serviceScope.launch {
            var success = false
            try {
                closeTunQuietly()
                pulseActive.set(true)
                val builder = Builder()
                    .setSession("xTer Flow Network Pulse")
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
                pulseActive.set(false)
                completePending(success)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    override fun onRevoke() {
        pulseActive.set(false)
        closeTunQuietly()
        completePending(false)
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        pulseActive.set(false)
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
