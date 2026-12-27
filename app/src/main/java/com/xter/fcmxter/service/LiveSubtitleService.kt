package com.xter.fcmxter.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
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
import kotlinx.coroutines.withContext

/**
 * Live AI Audio Subtitles service.
 * Attempts AudioPlaybackCapture (Android 10+ via MediaProjection) to detect live media audio
 * and pairs it with free on-device Android SpeechRecognizer (EXTRA_PREFER_OFFLINE) +
 * ML Kit Language ID & Translation rendered as a draggable frosted-glass subtitle pill.
 */
class LiveSubtitleService : Service() {

    companion object {
        const val CHANNEL_ID = "xter_flow_translate_channel"
        const val NOTIFICATION_ID = 2003
        const val ACTION_START = "com.xter.fcmxter.ACTION_START_LIVE_SUBTITLE"
        const val ACTION_STOP = "com.xter.fcmxter.ACTION_STOP_LIVE_SUBTITLE"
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
            val intent = Intent(appCtx, LiveSubtitleService::class.java).apply {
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

        fun startMicOnly(context: Context) {
            val appCtx = context.applicationContext ?: context
            if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
                ProtectionFreezeManager.freezeAll(appCtx)
                return
            }
            val intent = Intent(appCtx, LiveSubtitleService::class.java).apply {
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
            PreferencesRepository.setLiveSubtitleEnabledSync(appCtx, false)
            runCatching {
                appCtx.stopService(Intent(appCtx, LiveSubtitleService::class.java))
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var pillView: View? = null
    private var subtitleText: TextView? = null
    private var modeLabel: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var mediaProjection: MediaProjection? = null
    private var audioRecord: AudioRecord? = null
    private var audioMonitorJob: Job? = null
    private var keepListening = false
    private val translationCache = LinkedHashMap<String, String>(96, 0.75f, true)
    @Volatile
    private var lastPartialTranslated = ""
    @Volatile
    private var lastDisplayedCaption = ""

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appCtx = applicationContext ?: this
        if (intent?.action == ACTION_STOP || PreferencesRepository.isAccessBlockedSync(appCtx)) {
            PreferencesRepository.setLiveSubtitleEnabledSync(appCtx, false)
            releaseAll()
            stopSelfClean()
            return START_NOT_STICKY
        }

        val hasMic = ContextCompat.checkSelfPermission(
            appCtx,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
            ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        val hasProjection = resultCode == Activity.RESULT_OK && resultData != null

        ensureChannel(appCtx)
        runCatching {
            val notif = buildNotification(appCtx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                var fgType = 0
                if (hasProjection) fgType = fgType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                if (hasMic) fgType = fgType or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                if (fgType != 0) {
                    startForeground(NOTIFICATION_ID, notif, fgType)
                } else {
                    startForeground(NOTIFICATION_ID, notif)
                }
            } else {
                startForeground(NOTIFICATION_ID, notif)
            }
            isRunning = true
            PreferencesRepository.setLiveSubtitleEnabledSync(appCtx, true)

            if (GeminiAssistantController.hasOverlayPermission(appCtx)) {
                mainHandler.post { attachPill(appCtx, hasProjection) }
            }
            if (hasProjection && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startPlaybackCaptureProbe(resultCode, resultData!!)
            }
            if (hasMic) {
                keepListening = true
                mainHandler.post { restartSpeechListening() }
            }
            return START_NOT_STICKY
        }.onFailure {
            releaseAll()
            stopSelfClean()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        keepListening = false
        PreferencesRepository.setLiveSubtitleEnabledSync(applicationContext ?: this, false)
        releaseAll()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopSelfClean() {
        isRunning = false
        keepListening = false
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching { stopSelf() }
    }

    @SuppressLint("MissingPermission")
    private fun startPlaybackCaptureProbe(resultCode: Int, resultData: Intent) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager ?: return
        val projection = mpm.getMediaProjection(resultCode, resultData) ?: return
        mediaProjection = projection
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                runCatching { audioRecord?.stop(); audioRecord?.release() }
                audioRecord = null
            }
        }, mainHandler)

        runCatching {
            val config = AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .build()
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(16000)
                .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .build()
            val minBuf = AudioRecord.getMinBufferSize(
                16000,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(3200)
            val rec = AudioRecord.Builder()
                .setAudioFormat(format)
                .setBufferSizeInBytes(minBuf * 2)
                .setAudioPlaybackCaptureConfig(config)
                .build()
            audioRecord = rec
            rec.startRecording()

            audioMonitorJob = scope.launch {
                val buf = ShortArray(1024)
                while (isActive) {
                    if (PreferencesRepository.isAccessBlockedSync(applicationContext ?: this@LiveSubtitleService)) {
                        ProtectionFreezeManager.freezeAll(applicationContext ?: this@LiveSubtitleService)
                        stopSelfClean()
                        break
                    }
                    val read = runCatching { rec.read(buf, 0, buf.size) }.getOrDefault(0)
                    if (read > 0) {
                        var sum = 0L
                        for (i in 0 until read) sum += kotlin.math.abs(buf[i].toLong())
                        val avg = sum / read
                        mainHandler.post {
                            modeLabel?.text = if (avg > 120) {
                                "Phụ đề AI • Âm thanh phát lại"
                            } else {
                                "Phụ đề AI • Micro trực tiếp"
                            }
                        }
                    }
                    delay(450L)
                }
            }
        }
    }

    private fun restartSpeechListening() {
        if (!keepListening || !isRunning) return
        val appCtx = applicationContext ?: this
        if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
            ProtectionFreezeManager.freezeAll(appCtx)
            stopSelfClean()
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(appCtx)) return
        runCatching {
            speechRecognizer?.destroy()
            val sr = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer = sr
            sr.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) {
                    if (keepListening && isRunning) {
                        mainHandler.postDelayed({ restartSpeechListening() }, 900L)
                    }
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    val norm = spoken?.let(::normalizeCaption) ?: ""
                    if (norm.isNotEmpty()) {
                        lastPartialTranslated = norm
                        translateAndShow(spoken!!)
                    }
                    if (keepListening && isRunning) {
                        mainHandler.postDelayed({ restartSpeechListening() }, 250L)
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    val norm = partial?.let(::normalizeCaption) ?: ""
                    if (norm.length >= 2 && norm != lastPartialTranslated) {
                        lastPartialTranslated = norm
                        translateAndShow(partial!!)
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
            sr.startListening(intent)
        }
    }

    private fun normalizeCaption(raw: String): String =
        raw.trim().lowercase().replace(Regex("\\s+"), " ")

    private fun translateAndShow(rawText: String) {
        val appCtx = applicationContext ?: this
        val target = PreferencesRepository.getTranslateTargetLangSync(appCtx)
        val norm = normalizeCaption(rawText)
        if (norm.isEmpty()) return
        val cacheKey = "$target|$norm"
        scope.launch {
            val cached = synchronized(translationCache) { translationCache[cacheKey] }
            val translated = if (cached != null) {
                cached
            } else {
                val res = MlKitTranslateEngine.translateAuto(rawText, target)
                val out = res.translatedText.trim()
                synchronized(translationCache) {
                    if (translationCache.size > 120) {
                        val firstKey = translationCache.keys.firstOrNull()
                        if (firstKey != null) translationCache.remove(firstKey)
                    }
                    translationCache[cacheKey] = out
                }
                out
            }
            if (translated.isNotBlank() && translated != lastDisplayedCaption) {
                lastDisplayedCaption = translated
                withContext(Dispatchers.Main) {
                    subtitleText?.text = translated
                }
            }
        }
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        v.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun attachPill(appCtx: Context, hasPlaybackCapture: Boolean) {
        if (pillView != null) return
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.9f).toInt().coerceAtMost(dp(420)),
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            y = dp(110)
        }
        layoutParams = params

        val opacity = PreferencesRepository.getSubtitleOpacitySync(appCtx)
        val alphaByte = (opacity.coerceIn(0.45f, 0.98f) * 255).toInt()
        val fontSize = PreferencesRepository.getSubtitleFontSizeSpSync(appCtx)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.argb(alphaByte, 13, 19, 31))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.argb(95, 110, 231, 249))
            }
            setPadding(dp(14), dp(10), dp(14), dp(12))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val label = TextView(this).apply {
            text = if (hasPlaybackCapture) "Phụ đề AI • Đang nghe" else "Phụ đề AI • Micro"
            setTextColor(Color.parseColor("#6EE7F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        modeLabel = label

        val close = TextView(this).apply {
            text = "✕"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            layoutParams = LinearLayout.LayoutParams(dp(32), dp(32))
            setOnClickListener { stop(appCtx) }
        }
        topRow.addView(label)
        topRow.addView(close)

        val textView = TextView(this).apply {
            text = "Đang chờ giọng nói hoặc âm thanh video…"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, fontSize)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(4), 0, 0)
        }
        subtitleText = textView

        container.addView(topRow)
        container.addView(textView)

        container.setOnTouchListener(object : View.OnTouchListener {
            private var startY = 0
            private var touchY = 0f
            override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                val lp = layoutParams ?: return false
                when (event?.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startY = lp.y
                        touchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        lp.y = (startY - (event.rawY - touchY).toInt()).coerceAtLeast(dp(24))
                        runCatching { windowManager?.updateViewLayout(container, lp) }
                        return true
                    }
                }
                return false
            }
        })

        runCatching {
            wm.addView(container, params)
            pillView = container
        }
    }

    private fun releaseAll() {
        audioMonitorJob?.cancel()
        audioMonitorJob = null
        runCatching { audioRecord?.stop(); audioRecord?.release() }
        audioRecord = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            pillView?.let { v ->
                runCatching { windowManager?.removeView(v) }
            }
            pillView = null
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
            2005,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_TOOL_TAB, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            context,
            2006,
            Intent(context, LiveSubtitleService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_translate)
            .setContentTitle(context.getString(R.string.notification_live_subtitle_title))
            .setContentText(context.getString(R.string.notification_live_subtitle_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPi)
            .addAction(0, "Dừng", stopPi)
            .build()
    }
}
