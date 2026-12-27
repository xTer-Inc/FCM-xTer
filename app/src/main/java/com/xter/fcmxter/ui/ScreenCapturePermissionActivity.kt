package com.xter.fcmxter.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.widget.Toast
import com.xter.fcmxter.data.PreferencesRepository
import com.xter.fcmxter.service.LiveSubtitleService
import com.xter.fcmxter.service.ScreenTranslateService
import com.xter.fcmxter.system.GeminiAssistantController

/**
 * Tiny translucent trampoline Activity to request MediaProjection consent when starting
 * Screen Translate or Live Audio Subtitles from the Quick Settings Tile or Floating Bar.
 */
class ScreenCapturePermissionActivity : Activity() {

    companion object {
        const val EXTRA_MODE = "extra_capture_mode"
        const val MODE_SCREEN_TRANSLATE = "screen_translate"
        const val MODE_LIVE_SUBTITLE = "live_subtitle"
        private const val REQ_MEDIA_PROJECTION = 9104

        fun createIntent(context: Context, mode: String): Intent {
            return Intent(context, ScreenCapturePermissionActivity::class.java).apply {
                putExtra(EXTRA_MODE, mode)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
            }
        }
    }

    private var requestedMode: String = MODE_SCREEN_TRANSLATE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (PreferencesRepository.isAccessBlockedSync(this)) {
            Toast.makeText(this, "Tài khoản đã bị khóa", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        requestedMode = intent?.getStringExtra(EXTRA_MODE) ?: MODE_SCREEN_TRANSLATE

        if (requestedMode == MODE_SCREEN_TRANSLATE && !GeminiAssistantController.hasOverlayPermission(this)) {
            Toast.makeText(
                this,
                "Vui lòng cấp quyền Hiển thị trên ứng dụng khác trước.",
                Toast.LENGTH_LONG
            ).show()
            GeminiAssistantController.openOverlaySettings(this)
            finish()
            return
        }

        val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mpm == null) {
            Toast.makeText(this, "Thiết bị không hỗ trợ ghi màn hình.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        @Suppress("DEPRECATION")
        runCatching {
            startActivityForResult(mpm.createScreenCaptureIntent(), REQ_MEDIA_PROJECTION)
        }.onFailure {
            Toast.makeText(this, "Không thể mở hộp thoại chia sẻ màn hình.", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_MEDIA_PROJECTION && resultCode == RESULT_OK && data != null) {
            when (requestedMode) {
                MODE_SCREEN_TRANSLATE -> {
                    ScreenTranslateService.start(this, resultCode, data)
                }
                MODE_LIVE_SUBTITLE -> {
                    LiveSubtitleService.start(this, resultCode, data)
                }
            }
        } else if (requestCode == REQ_MEDIA_PROJECTION && requestedMode == MODE_LIVE_SUBTITLE) {
            // Fall back cleanly to mic-based live subtitle capture if user declined screen audio
            LiveSubtitleService.startMicOnly(this)
        }
        finish()
    }
}
