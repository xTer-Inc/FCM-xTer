package com.xter.fcmxter.service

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
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.xter.fcmxter.MainActivity
import com.xter.fcmxter.R
import com.xter.fcmxter.cloud.ProtectionFreezeManager
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.system.GeminiAssistantController
import com.xter.fcmxter.translate.MlKitTranslateEngine
import com.xter.fcmxter.ui.ScreenCapturePermissionActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Xiaomi-style dark frosted-glass floating translation bar (SYSTEM_ALERT_WINDOW).
 * Uses 100% free on-device Android SpeechRecognizer + Google ML Kit Translation.
 */
class FloatingTranslateService : Service() {

    companion object {
        const val CHANNEL_ID = "xter_flow_translate_channel"
        const val NOTIFICATION_ID = 2001
        const val ACTION_START = "com.xter.fcmxter.ACTION_START_FLOATING_TRANSLATE"
        const val ACTION_STOP = "com.xter.fcmxter.ACTION_STOP_FLOATING_TRANSLATE"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context) {
            val appCtx = context.applicationContext ?: context
            if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
                ProtectionFreezeManager.freezeAll(appCtx)
                return
            }
            if (!GeminiAssistantController.hasOverlayPermission(appCtx)) {
                return
            }
            PreferencesRepository.setFloatingTranslateEnabledSync(appCtx, true)
            val intent = Intent(appCtx, FloatingTranslateService::class.java).apply {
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
            PreferencesRepository.setFloatingTranslateEnabledSync(appCtx, false)
            runCatching {
                appCtx.stopService(Intent(appCtx, FloatingTranslateService::class.java))
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var inputField: EditText? = null
    private var outputText: TextView? = null
    private var detectedChip: TextView? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var isListening = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val appCtx = applicationContext ?: this
        if (intent?.action == ACTION_STOP || PreferencesRepository.isAccessBlockedSync(appCtx)) {
            PreferencesRepository.setFloatingTranslateEnabledSync(appCtx, false)
            cleanupOverlay()
            stopSelfClean()
            return START_NOT_STICKY
        }

        if (!GeminiAssistantController.hasOverlayPermission(appCtx)) {
            PreferencesRepository.setFloatingTranslateEnabledSync(appCtx, false)
            stopSelfClean()
            return START_NOT_STICKY
        }

        ensureChannel(appCtx)
        runCatching {
            val notif = buildNotification(appCtx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notif)
            }
            isRunning = true
            if (rootView == null) {
                mainHandler.post { attachOverlay(appCtx) }
            }
            return START_STICKY
        }.onFailure {
            isRunning = false
            stopSelfClean()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isRunning = false
        cleanupOverlay()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopSelfClean() {
        isRunning = false
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        runCatching { stopSelf() }
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    private fun roundedBg(color: Int, radiusDp: Int, strokeColor: Int = Color.TRANSPARENT, strokeDp: Int = 0): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeDp > 0) {
                setStroke(dp(strokeDp), strokeColor)
            }
        }
    }

    private fun attachOverlay(appCtx: Context) {
        if (rootView != null || PreferencesRepository.isAccessBlockedSync(appCtx)) return
        val wm = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        windowManager = wm

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val widthPx = (resources.displayMetrics.widthPixels * 0.92f).toInt().coerceAtMost(dp(420))
        val params = WindowManager.LayoutParams(
            widthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(90)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        }
        layoutParams = params

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundedBg(
                color = Color.parseColor("#EB111622"),
                radiusDp = 24,
                strokeColor = Color.parseColor("#4DFFFFFF"),
                strokeDp = 1
            )
            setPadding(dp(14), dp(12), dp(14), dp(12))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                elevation = dp(12).toFloat()
            }
        }

        // --- Header Row (App Icon + "Dịch" + Settings + Close) ---
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }

        val iconView = ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher)
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply {
                marginEnd = dp(8)
            }
        }
        val titleView = TextView(this).apply {
            text = "Dịch"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val langBadge = TextView(this).apply {
            val target = PreferencesRepository.getTranslateTargetLangSync(appCtx)
            text = "Auto → ${target.uppercase()}"
            setTextColor(Color.parseColor("#6EE7F9"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.DEFAULT_BOLD
            background = roundedBg(Color.parseColor("#2A0EA5E9"), 10, Color.parseColor("#556EE7F9"), 1)
            setPadding(dp(8), dp(4), dp(8), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(6)
            }
        }
        detectedChip = langBadge

        val settingsBtn = TextView(this).apply {
            text = "⚙"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            background = roundedBg(Color.parseColor("#26FFFFFF"), 20)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                marginEnd = dp(6)
            }
            contentDescription = "Cài đặt dịch thuật"
            setOnClickListener {
                openAppToolTab(appCtx, action = null)
            }
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            background = roundedBg(Color.parseColor("#33EF4444"), 20)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            contentDescription = "Đóng thanh dịch"
            setOnClickListener {
                stop(appCtx)
            }
        }

        header.addView(iconView)
        header.addView(titleView)
        header.addView(langBadge)
        header.addView(settingsBtn)
        header.addView(closeBtn)

        // Allow dragging the entire bar by dragging the header
        header.setOnTouchListener(object : View.OnTouchListener {
            private var startX = 0
            private var startY = 0
            private var touchX = 0f
            private var touchY = 0f
            override fun onTouch(v: View?, event: MotionEvent?): Boolean {
                val lp = layoutParams ?: return false
                when (event?.action) {
                    MotionEvent.ACTION_DOWN -> {
                        startX = lp.x
                        startY = lp.y
                        touchX = event.rawX
                        touchY = event.rawY
                        return true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        lp.x = startX + (event.rawX - touchX).toInt()
                        lp.y = startY + (event.rawY - touchY).toInt()
                        runCatching { windowManager?.updateViewLayout(card, lp) }
                        return true
                    }
                }
                return false
            }
        })

        // --- Input Row ("Nhập từ hoặc câu" + Mic + Go) ---
        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundedBg(
                color = Color.parseColor("#24FFFFFF"),
                radiusDp = 16,
                strokeColor = Color.parseColor("#33FFFFFF"),
                strokeDp = 1
            )
            setPadding(dp(12), dp(4), dp(6), dp(4))
        }

        val editText = EditText(this).apply {
            hint = "Nhập từ hoặc câu"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            background = null
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_DONE
            maxLines = 2
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    runTranslation(text.toString())
                    true
                } else false
            }
        }
        inputField = editText

        val micBtn = TextView(this).apply {
            text = "🎤"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            background = roundedBg(Color.parseColor("#2B38BDF8"), 20)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                marginEnd = dp(4)
            }
            contentDescription = "Nhập giọng nói"
            setOnClickListener { startVoiceInput(appCtx) }
        }

        val goBtn = TextView(this).apply {
            text = "→"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.DEFAULT_BOLD
            background = roundedBg(Color.parseColor("#FF0284C7"), 20)
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            contentDescription = "Dịch ngay"
            setOnClickListener { runTranslation(editText.text?.toString().orEmpty()) }
        }

        inputRow.addView(editText)
        inputRow.addView(micBtn)
        inputRow.addView(goBtn)

        // --- Translation Result Area ---
        val outputCard = TextView(this).apply {
            text = "Kết quả dịch ML Kit (miễn phí, trên thiết bị) sẽ hiện tại đây."
            setTextColor(Color.parseColor("#CBD5E1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            background = roundedBg(Color.parseColor("#1A38BDF8"), 14)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
            visibility = View.VISIBLE
        }
        outputText = outputCard

        // --- 4 Quick-Action Buttons Row ---
        val actionsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }

        val quickActions = listOf(
            Triple("🎧", "Phụ đề AI") {
                startActivity(
                    ScreenCapturePermissionActivity.createIntent(
                        appCtx,
                        ScreenCapturePermissionActivity.MODE_LIVE_SUBTITLE
                    )
                )
            },
            Triple("📱", "Dịch màn\nhình") {
                startActivity(
                    ScreenCapturePermissionActivity.createIntent(
                        appCtx,
                        ScreenCapturePermissionActivity.MODE_SCREEN_TRANSLATE
                    )
                )
            },
            Triple("📷", "Dịch\ncamera") {
                openAppToolTab(appCtx, action = MainActivity.EXTRA_OPEN_CAMERA_TRANSLATE)
            },
            Triple("💬", "Hội thoại") {
                openAppToolTab(appCtx, action = MainActivity.EXTRA_OPEN_CONVERSATION_TRANSLATE)
            }
        )

        quickActions.forEachIndexed { idx, (emoji, label, onClick) ->
            val btn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = roundedBg(
                    color = Color.parseColor("#21FFFFFF"),
                    radiusDp = 14,
                    strokeColor = Color.parseColor("#26FFFFFF"),
                    strokeDp = 1
                )
                setPadding(dp(4), dp(8), dp(4), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = dp(6)
                }
                setOnClickListener {
                    if (PreferencesRepository.isAccessBlockedSync(appCtx)) {
                        Toast.makeText(appCtx, "Tài khoản đã bị khóa", Toast.LENGTH_SHORT).show()
                        ProtectionFreezeManager.freezeAll(appCtx)
                        return@setOnClickListener
                    }
                    onClick()
                }
            }
            val icon = TextView(this).apply {
                text = emoji
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            }
            val txt = TextView(this).apply {
                text = label
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#E2E8F0"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                maxLines = 2
            }
            btn.addView(icon)
            btn.addView(txt)
            actionsRow.addView(btn)
        }

        val wrapper = FrameLayout(this)
        card.addView(header)
        card.addView(inputRow)
        card.addView(outputCard)
        card.addView(actionsRow)
        wrapper.addView(card)

        runCatching {
            wm.addView(wrapper, params)
            rootView = wrapper
        }.onFailure {
            Toast.makeText(appCtx, "Không thể hiển thị thanh dịch nổi.", Toast.LENGTH_SHORT).show()
            stopSelfClean()
        }
    }

    private fun runTranslation(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        val appCtx = applicationContext ?: this
        val target = PreferencesRepository.getTranslateTargetLangSync(appCtx)
        mainHandler.post {
            outputText?.text = "Đang dịch…"
        }
        scope.launch {
            val res = MlKitTranslateEngine.translateAuto(text, target)
            withContext(Dispatchers.Main) {
                detectedChip?.text = "${res.detectedSourceCode.uppercase()} → ${res.targetCode.uppercase()}"
                outputText?.setTextColor(Color.WHITE)
                outputText?.text = res.translatedText
            }
        }
    }

    private fun startVoiceInput(appCtx: Context) {
        if (isListening) {
            runCatching { speechRecognizer?.stopListening() }
            isListening = false
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(appCtx)) {
            Toast.makeText(appCtx, "Thiết bị không hỗ trợ nhận dạng giọng nói.", Toast.LENGTH_SHORT).show()
            return
        }
        mainHandler.post {
            runCatching {
                speechRecognizer?.destroy()
                val sr = SpeechRecognizer.createSpeechRecognizer(this)
                speechRecognizer = sr
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        outputText?.text = "Đang lắng nghe giọng nói…"
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { isListening = false }
                    override fun onError(error: Int) {
                        isListening = false
                        outputText?.text = "Chưa nghe rõ, vui lòng thử lại."
                    }
                    override fun onResults(results: Bundle?) {
                        isListening = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spoken = matches?.firstOrNull().orEmpty()
                        if (spoken.isNotBlank()) {
                            inputField?.setText(spoken)
                            runTranslation(spoken)
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                        if (!partial.isNullOrBlank()) {
                            inputField?.setText(partial)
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
            }.onFailure {
                Toast.makeText(appCtx, "Cần cấp quyền Micro để dùng giọng nói.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openAppToolTab(appCtx: Context, action: String?) {
        val intent = Intent(appCtx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TOOL_TAB, true)
            if (action != null) putExtra(action, true)
        }
        runCatching { startActivity(intent) }
    }

    private fun cleanupOverlay() {
        mainHandler.post {
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
            rootView?.let { v ->
                runCatching { windowManager?.removeView(v) }
            }
            rootView = null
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
            2001,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_OPEN_TOOL_TAB, true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            context,
            2002,
            Intent(context, FloatingTranslateService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_translate)
            .setContentTitle(context.getString(R.string.notification_translate_bar_title))
            .setContentText(context.getString(R.string.notification_translate_bar_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openPi)
            .addAction(0, "Đóng", stopPi)
            .build()
    }
}
