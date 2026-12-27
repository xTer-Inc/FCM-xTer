package com.xter.fcmxter.service

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.xter.fcmxter.MainActivity
import com.xter.fcmxter.R
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.system.GeminiAssistantController
import com.xter.fcmxter.translate.MlKitTranslateEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Continuous low-latency Screen Translate Overlay using MediaProjection + ML Kit OCR +
 * ML Kit Language ID + offline ML Kit Translation. Draws sleek dark translated bubbles
 * aligned directly over/under original subtitle lines with zero API keys required.
 */
class ScreenTranslateService : Service() {

    companion object {
        const val CHANNEL_ID = "xter_flow_translate_channel"
        const val NOTIFICATION_ID = 2002
        const val ACTION_START = "com.xter.fcmxter.ACTION_START_SCREEN_TRANSLATE"
        const val ACTION_STOP = "com.xter.fcmxter.ACTION_STOP_SCREEN_TRANSLATE"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context, resultCode: Int, resultData: Intent) {
            val appCtx = context.applicationContext ?: context
            if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
                ProtectionFreezeManager.freezeAll(appCtx)
                return
            }
            val intent = Intent(appCtx, ScreenTranslateService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, resultData)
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
            PreferencesRepository.setScreenTranslateEnabledSync(appCtx, false)
            runCatching {
                appCtx.stopService(Intent(appCtx, ScreenTranslateService::class.java))
            }
        }
    }

    private data class SubtitleBubble(
        val rect: RectF,
        val text: String
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var overlayView: SubtitleOverlayView? = null
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureJob: Job? = null
    private var lastSignature: String = ""
    private var screenW = 1080
    private var screenH = 2400
    private var scaleFactor = 1.0f

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appCtx = applicationContext ?: this
        if (intent?.action == ACTION_STOP || PreferencesRepository.isAccessBlockedSync(appCtx)) {
            PreferencesRepository.setScreenTranslateEnabledSync(appCtx, false)
            releaseAll()
            stopSelfClean()
            return START_NOT_STICKY
        }

        if (!GeminiAssistantController.hasOverlayPermission(appCtx)) {
            PreferencesRepository.setScreenTranslateEnabledSync(appCtx, false)
            stopSelfClean()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            stopSelfClean()
            return START_NOT_STICKY
        }

        ensureChannel(appCtx)
        runCatching {
            val notif = buildNotification(appCtx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            } else {
                startForeground(NOTIFICATION_ID, notif)
            }
            isRunning = true
            PreferencesRepository.setScreenTranslateEnabledSync(appCtx, true)
            ProtectionFreezeManager.refreshQuickSettingsTiles(appCtx)
            startProjectionAndLoop(appCtx, resultCode, resultData)
            return START_NOT_STICKY
        }.onFailure {
            releaseAll()
            stopSelfClean()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        PreferencesRepository.setScreenTranslateEnabledSync(applicationContext ?: this, false)
        ProtectionFreezeManager.refreshQuickSettingsTiles(applicationContext ?: this)
        releaseAll()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopSelfClean() {
        isRunning = false
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching { stopSelf() }
    }

    private fun startProjectionAndLoop(appCtx: Context, resultCode: Int, resultData: Intent) {
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager ?: return
        val projection = mpm.getMediaProjection(resultCode, resultData) ?: return
        mediaProjection = projection
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                releaseAll()
                stopSelfClean()
            }
        }, mainHandler)

        val dm = DisplayMetrics()
        val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm
        @Suppress("DEPRECATION")
        wm.defaultDisplay?.getRealMetrics(dm)
        screenW = dm.widthPixels.coerceAtLeast(360)
        screenH = dm.heightPixels.coerceAtLeast(640)

        // Downscale capture width to <= 720px for low latency and low RAM usage
        scaleFactor = if (screenW > 720) 720f / screenW.toFloat() else 1f
        val capW = (screenW * scaleFactor).toInt().coerceAtLeast(240)
        val capH = (screenH * scaleFactor).toInt().coerceAtLeast(320)

        val reader = ImageReader.newInstance(capW, capH, PixelFormat.RGBA_8888, 2)
        imageReader = reader
        virtualDisplay = projection.createVirtualDisplay(
            "xTerFlowScreenTranslate",
            capW,
            capH,
            dm.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            mainHandler
        )

        mainHandler.post { attachOverlayView() }

        captureJob?.cancel()
        captureJob = scope.launch {
            while (isActive) {
                if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
                    ProtectionFreezeManager.freezeAll(appCtx)
                    stopSelfClean()
                    break
                }
                val targetLang = PreferencesRepository.getTranslateTargetLangSync(appCtx)
                val fontSizeSp = PreferencesRepository.getSubtitleFontSizeSpSync(appCtx)
                val opacity = PreferencesRepository.getSubtitleOpacitySync(appCtx)

                val bmp = captureBitmap(reader)
                if (bmp != null) {
                    val lines = MlKitTranslateEngine.recognizeLines(bmp)
                    bmp.recycle()

                    val signature = lines.joinToString("|") { it.text }
                    if (signature != lastSignature) {
                        lastSignature = signature
                        val bubbles = ArrayList<SubtitleBubble>(lines.size)
                        val invScale = if (scaleFactor > 0f) 1f / scaleFactor else 1f
                        for (line in lines.take(16)) {
                            val res = MlKitTranslateEngine.translateAuto(line.text, targetLang)
                            if (res.translatedText.isNotBlank() &&
                                !res.translatedText.equals(line.text, ignoreCase = true)
                            ) {
                                val r = RectF(
                                    line.boundingBox.left * invScale,
                                    line.boundingBox.top * invScale,
                                    line.boundingBox.right * invScale,
                                    line.boundingBox.bottom * invScale
                                )
                                bubbles.add(SubtitleBubble(r, res.translatedText))
                            }
                        }
                        mainHandler.post {
                            overlayView?.updateBubbles(bubbles, fontSizeSp, opacity)
                        }
                    }
                }
                delay(1_150L)
            }
        }
    }

    private fun captureBitmap(reader: ImageReader): Bitmap? {
        val image = runCatching { reader.acquireLatestImage() }.getOrNull() ?: return null
        return try {
            val plane = image.planes.firstOrNull() ?: return null
            val buffer = plane.buffer
            val pixelStride = plane.pixelStride
            val rowStride = plane.rowStride
            val rowPadding = rowStride - pixelStride * image.width
            val raw = Bitmap.createBitmap(
                image.width + rowPadding / pixelStride,
                image.height,
                Bitmap.Config.ARGB_8888
            )
            raw.copyPixelsFromBuffer(buffer)
            if (rowPadding == 0) {
                raw
            } else {
                val cropped = Bitmap.createBitmap(raw, 0, 0, image.width, image.height)
                raw.recycle()
                cropped
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { image.close() }
        }
    }

    private fun attachOverlayView() {
        val wm = windowManager ?: return
        if (overlayView != null) return
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }
        val view = SubtitleOverlayView(this)
        runCatching {
            wm.addView(view, params)
            overlayView = view
        }
    }

    private fun releaseAll() {
        captureJob?.cancel()
        captureJob = null
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.close() }
        imageReader = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        mainHandler.post {
            overlayView?.let { v ->
                runCatching { windowManager?.removeView(v) }
            }
            overlayView = null
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                    nm.createNotificationChannel(
                        NotificationChannel(
                            CHANNEL_ID,
                            "Dịch thuật xTer Flow",
                            NotificationManager.IMPORTANCE_LOW
                        ).apply { setShowBadge(false) }
                    )
                }
            }
        }
    }

    private fun buildNotification(context: Context): Notification {
        val openPi = PendingIntent.getActivity(
            context,
            2003,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_TOOL_TAB, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            context,
            2004,
            Intent(context, ScreenTranslateService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_translate)
            .setContentTitle(context.getString(R.string.notification_screen_translate_title))
            .setContentText(context.getString(R.string.notification_screen_translate_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPi)
            .addAction(0, "Dừng", stopPi)
            .build()
    }

    private class SubtitleOverlayView(context: Context) : View(context) {
        private var bubbles: List<SubtitleBubble> = emptyList()
        private var fontSizeSp: Float = 14f
        private var opacity: Float = 0.88f

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(224, 12, 18, 30)
            style = Paint.Style.FILL
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(95, 110, 231, 249)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            isFakeBoldText = true
        }

        fun updateBubbles(list: List<SubtitleBubble>, sizeSp: Float, alpha: Float) {
            bubbles = list
            fontSizeSp = sizeSp
            opacity = alpha
            bgPaint.alpha = (opacity.coerceIn(0.45f, 0.98f) * 255).toInt()
            textPaint.textSize = sizeSp * resources.displayMetrics.scaledDensity
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val padH = 14f * resources.displayMetrics.density
            val padV = 6f * resources.displayMetrics.density
            val corner = 10f * resources.displayMetrics.density
            val fm = textPaint.fontMetrics
            val lineH = fm.descent - fm.ascent

            for (bubble in bubbles) {
                val maxTextW = (width * 0.90f - padH * 2f).coerceAtLeast(100f)
                val measured = textPaint.measureText(bubble.text).coerceAtMost(maxTextW)
                val left = bubble.rect.left.coerceIn(12f, (width - measured - padH * 2f - 12f).coerceAtLeast(12f))
                val top = (bubble.rect.bottom + 4f).coerceIn(48f, (height - lineH - padV * 2f - 24f).coerceAtLeast(48f))
                val drawRect = RectF(left, top, left + measured + padH * 2f, top + lineH + padV * 2f)
                canvas.drawRoundRect(drawRect, corner, corner, bgPaint)
                canvas.drawRoundRect(drawRect, corner, corner, borderPaint)

                val ellipsized = android.text.TextUtils.ellipsize(
                    bubble.text,
                    android.text.TextPaint(textPaint),
                    maxTextW,
                    android.text.TextUtils.TruncateAt.END
                ).toString()
                canvas.drawText(ellipsized, drawRect.left + padH, drawRect.top + padV - fm.ascent, textPaint)
            }
        }
    }
}
