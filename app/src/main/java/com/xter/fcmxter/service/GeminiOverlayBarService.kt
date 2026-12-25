package com.xter.fcmxter.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.xter.fcmxter.MainActivity
import com.xter.fcmxter.R
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.system.GeminiAssistantController
import kotlin.math.hypot

/**
 * Optional lightweight invisible corner/bottom overlay trigger that lets users
 * swipe inward from the bottom corners to launch Gemini on ROMs that hide the
 * native corner swipe gesture.
 */
class GeminiOverlayBarService : Service() {

    companion object {
        const val NOTIFICATION_ID = 1005
        const val ACTION_START = "com.xter.fcmxter.ACTION_START_OVERLAY_BAR"
        const val ACTION_STOP = "com.xter.fcmxter.ACTION_STOP_OVERLAY_BAR"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val appCtx = context.applicationContext ?: context
            if (PreferencesRepository.isAccessBlockedSync(appCtx)) return
            if (!runCatching { Settings.canDrawOverlays(appCtx) }.getOrDefault(false)) return
            val intent = Intent(appCtx, GeminiOverlayBarService::class.java).apply {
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
                appCtx.stopService(Intent(appCtx, GeminiOverlayBarService::class.java))
            }
        }
    }

    private var windowManager: WindowManager? = null
    private val overlayViews = mutableListOf<View>()

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appCtx = applicationContext ?: this
        if (intent?.action == ACTION_STOP ||
            PreferencesRepository.isAccessBlockedSync(appCtx) ||
            !runCatching { Settings.canDrawOverlays(appCtx) }.getOrDefault(false)
        ) {
            removeOverlays()
            isRunning = false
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
            attachCornerOverlays(appCtx)
            isRunning = true
            return START_STICKY
        }.onFailure {
            removeOverlays()
            isRunning = false
            runCatching { stopSelf() }
        }
        return START_NOT_STICKY
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachCornerOverlays(appCtx: Context) {
        if (overlayViews.isNotEmpty()) return
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val density = resources.displayMetrics.density
        val widthPx = (44f * density).toInt()
        val heightPx = (64f * density).toInt()
        val thresholdPx = 38f * density
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        listOf(Gravity.BOTTOM or Gravity.START, Gravity.BOTTOM or Gravity.END).forEach { gravity ->
            val view = View(appCtx).apply {
                setBackgroundColor(Color.TRANSPARENT)
                var downX = 0f
                var downY = 0f
                var triggered = false
                setOnTouchListener { _, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = event.rawX
                            downY = event.rawY
                            triggered = false
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            if (!triggered) {
                                val dist = hypot(
                                    (event.rawX - downX).toDouble(),
                                    (event.rawY - downY).toDouble()
                                )
                                val movedUp = (downY - event.rawY) > (thresholdPx * 0.45f)
                                if (dist >= thresholdPx && movedUp) {
                                    triggered = true
                                    GeminiAssistantController.launchGemini(appCtx)
                                }
                            }
                            true
                        }
                        else -> false
                    }
                }
            }

            val params = WindowManager.LayoutParams(
                widthPx,
                heightPx,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                this.gravity = gravity
            }

            if (runCatching { wm.addView(view, params) }.isSuccess) {
                overlayViews.add(view)
            }
        }
    }

    private fun removeOverlays() {
        val wm = windowManager ?: return
        overlayViews.forEach { view ->
            runCatching { wm.removeView(view) }
        }
        overlayViews.clear()
    }

    override fun onDestroy() {
        removeOverlays()
        isRunning = false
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
            1005,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, FcmKeepAliveService.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_gemini)
            .setContentTitle(context.getString(R.string.notification_overlay_bar_title))
            .setContentText(context.getString(R.string.notification_overlay_bar_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(pi)
            .build()
    }
}
