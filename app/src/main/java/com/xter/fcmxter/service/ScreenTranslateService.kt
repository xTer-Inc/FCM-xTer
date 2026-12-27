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
import android.graphics.Rect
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
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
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
        val text: String,
        val bgColor: Int,
        val isLightBg: Boolean
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val translationCache = LinkedHashMap<String, String>(128, 0.75f, true)
    private var windowManager: WindowManager? = null
    private var overlayView: SubtitleOverlayView? = null
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var captureJob: Job? = null
    private var lastSignature: String = ""
    private var lastRenderedTarget: String = ""
    private var lastRenderedFontSize: Float = -1f
    private var lastRenderedOpacity: Float = -1f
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
                    val sampledColors = lines.take(20).map { line ->
                        sampleBackgroundColor(bmp, line.boundingBox)
                    }
                    bmp.recycle()

                    val normalizedLines = lines.take(20).map { normalizeText(it.text) }
                    val signature = normalizedLines.joinToString("|") { it }
                    val styleChanged = targetLang != lastRenderedTarget ||
                        fontSizeSp != lastRenderedFontSize ||
                        opacity != lastRenderedOpacity

                    if (signature != lastSignature || styleChanged) {
                        lastSignature = signature
                        lastRenderedTarget = targetLang
                        lastRenderedFontSize = fontSizeSp
                        lastRenderedOpacity = opacity

                        val bubbles = ArrayList<SubtitleBubble>(lines.size)
                        val invScale = if (scaleFactor > 0f) 1f / scaleFactor else 1f
                        for (idx in lines.take(20).indices) {
                            val line = lines[idx]
                            val norm = normalizedLines[idx]
                            if (norm.length < 2) continue

                            val cacheKey = "$targetLang|$norm"
                            val cached = synchronized(translationCache) { translationCache[cacheKey] }
                            val translated = if (cached != null) {
                                cached
                            } else {
                                val res = MlKitTranslateEngine.translateAuto(line.text, targetLang)
                                val out = res.translatedText.trim()
                                synchronized(translationCache) {
                                    if (translationCache.size > 200) {
                                        val firstKey = translationCache.keys.firstOrNull()
                                        if (firstKey != null) translationCache.remove(firstKey)
                                    }
                                    translationCache[cacheKey] = out
                                }
                                out
                            }

                            if (translated.isNotBlank() &&
                                !normalizeText(translated).equals(norm, ignoreCase = true)
                            ) {
                                val padPx = 4f * resources.displayMetrics.density
                                val r = RectF(
                                    (line.boundingBox.left * invScale - padPx).coerceAtLeast(4f),
                                    (line.boundingBox.top * invScale - padPx * 0.6f).coerceAtLeast(4f),
                                    (line.boundingBox.right * invScale + padPx).coerceAtMost(screenW - 4f),
                                    (line.boundingBox.bottom * invScale + padPx * 0.6f).coerceAtMost(screenH - 4f)
                                )
                                val bg = sampledColors.getOrElse(idx) { Color.rgb(16, 20, 32) }
                                val isLight = computeLuminance(bg) > 0.56f
                                bubbles.add(SubtitleBubble(r, translated, bg, isLight))
                            }
                        }
                        mainHandler.post {
                            overlayView?.updateBubbles(bubbles, fontSizeSp, opacity)
                        }
                    }
                }
                delay(850L)
            }
        }
    }

    private fun normalizeText(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), " ")

    /**
     * Samples perimeter pixels around the text bounding box to approximate the
     * underlying surface color (Google Lens style patch) before recycling the bitmap.
     */
    private fun sampleBackgroundColor(bmp: Bitmap, box: Rect): Int {
        return try {
            val w = bmp.width
            val h = bmp.height
            if (w <= 2 || h <= 2) return Color.rgb(16, 20, 32)
            val l = (box.left - 2).coerceIn(0, w - 1)
            val r = (box.right + 2).coerceIn(0, w - 1)
            val t = (box.top - 2).coerceIn(0, h - 1)
            val b = (box.bottom + 2).coerceIn(0, h - 1)
            val stepX = ((r - l) / 5).coerceAtLeast(1)
            var sumR = 0L
            var sumG = 0L
            var sumB = 0L
            var count = 0
            var x = l
            while (x <= r) {
                val pTop = bmp.getPixel(x, t)
                val pBot = bmp.getPixel(x, b)
                sumR += Color.red(pTop) + Color.red(pBot)
                sumG += Color.green(pTop) + Color.green(pBot)
                sumB += Color.blue(pTop) + Color.blue(pBot)
                count += 2
                x += stepX
            }
            val midY = ((t + b) / 2).coerceIn(0, h - 1)
            val pLeft = bmp.getPixel(l, midY)
            val pRight = bmp.getPixel(r, midY)
            sumR += Color.red(pLeft) + Color.red(pRight)
            sumG += Color.green(pLeft) + Color.green(pRight)
            sumB += Color.blue(pLeft) + Color.blue(pRight)
            count += 2
            Color.rgb((sumR / count).toInt(), (sumG / count).toInt(), (sumB / count).toInt())
        } catch (_: Throwable) {
            Color.rgb(16, 20, 32)
        }
    }

    private fun computeLuminance(color: Int): Float {
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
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
        private var opacity: Float = 0.90f

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            isFakeBoldText = true
        }

        fun updateBubbles(list: List<SubtitleBubble>, sizeSp: Float, alpha: Float) {
            bubbles = list
            fontSizeSp = sizeSp
            opacity = alpha.coerceIn(0.45f, 0.99f)
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val density = resources.displayMetrics.density
            val scaledDensity = resources.displayMetrics.scaledDensity
            val corner = 8f * density
            val innerPadH = 5f * density
            val innerPadV = 2.5f * density
            val alphaByte = (opacity.coerceIn(0.75f, 0.99f) * 255).toInt()
            val minTextPx = 8f * scaledDensity

            for (bubble in bubbles) {
                val targetRect = RectF(
                    bubble.rect.left.coerceIn(4f, (width - 24f).coerceAtLeast(4f)),
                    bubble.rect.top.coerceIn(4f, (height - 20f).coerceAtLeast(4f)),
                    bubble.rect.right.coerceIn(28f, (width - 4f).coerceAtLeast(28f)),
                    bubble.rect.bottom.coerceIn(24f, (height - 4f).coerceAtLeast(24f))
                )
                val boxW = (targetRect.width()).coerceAtLeast(48f)
                val boxH = (targetRect.height()).coerceAtLeast(22f)

                // Draw clean patch directly over original text using sampled surface color
                val patchR = Color.red(bubble.bgColor)
                val patchG = Color.green(bubble.bgColor)
                val patchB = Color.blue(bubble.bgColor)
                bgPaint.color = Color.argb(alphaByte, patchR, patchG, patchB)
                borderPaint.color = if (bubble.isLightBg) {
                    Color.argb(55, 15, 23, 42)
                } else {
                    Color.argb(85, 110, 231, 249)
                }
                canvas.drawRoundRect(targetRect, corner, corner, bgPaint)
                canvas.drawRoundRect(targetRect, corner, corner, borderPaint)

                // Auto-fit text size inside the exact bounding box so long translations never overflow
                val maxTextW = (boxW - innerPadH * 2f).coerceAtLeast(24f).toInt()
                val maxTextH = (boxH - innerPadV * 2f).coerceAtLeast(16f)
                textPaint.color = if (bubble.isLightBg) Color.rgb(17, 24, 39) else Color.WHITE

                var candidatePx = (fontSizeSp * scaledDensity)
                    .coerceAtMost(maxTextH * 0.92f)
                    .coerceAtLeast(minTextPx)
                var layout = buildStaticLayout(bubble.text, maxTextW, candidatePx)
                while (candidatePx > minTextPx && layout.height > maxTextH * 1.15f) {
                    candidatePx = (candidatePx - 1f * scaledDensity).coerceAtLeast(minTextPx)
                    layout = buildStaticLayout(bubble.text, maxTextW, candidatePx)
                }

                // Expand patch slightly vertically if wrapped text still exceeds original line height
                val neededH = layout.height + innerPadV * 2f
                val drawTop = if (neededH > boxH) {
                    val extra = (neededH - boxH) / 2f
                    val expanded = RectF(
                        targetRect.left,
                        (targetRect.top - extra).coerceAtLeast(4f),
                        targetRect.right,
                        (targetRect.bottom + extra).coerceAtMost(height - 4f)
                    )
                    canvas.drawRoundRect(expanded, corner, corner, bgPaint)
                    canvas.drawRoundRect(expanded, corner, corner, borderPaint)
                    expanded.top + (expanded.height() - layout.height) / 2f
                } else {
                    targetRect.top + (boxH - layout.height) / 2f
                }

                canvas.save()
                canvas.translate(targetRect.left + innerPadH, drawTop)
                layout.draw(canvas)
                canvas.restore()
            }
        }

        private fun buildStaticLayout(text: String, widthPx: Int, textSizePx: Float): StaticLayout {
            textPaint.textSize = textSizePx
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                StaticLayout.Builder.obtain(text, 0, text.length, textPaint, widthPx)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setIncludePad(false)
                    .setLineSpacing(0f, 0.98f)
                    .setMaxLines(3)
                    .setEllipsize(android.text.TextUtils.TruncateAt.END)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                StaticLayout(
                    text,
                    textPaint,
                    widthPx,
                    Layout.Alignment.ALIGN_NORMAL,
                    0.98f,
                    0f,
                    false
                )
            }
        }
    }
}
