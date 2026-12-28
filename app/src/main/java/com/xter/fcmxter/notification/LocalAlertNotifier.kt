package com.xter.fcmxter.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.MainActivity
import com.xter.fcmxter.R
import com.xter.fcmxter.cloud.AppAnnouncement
import com.xter.fcmxter.cloud.DeviceInboxMessage
import com.xter.fcmxter.cloud.RemoteForceUpdateConfig
import com.xter.fcmxter.data.PreferencesRepository

object LocalAlertNotifier {

    const val CHANNEL_ID_ALERTS = "fcm_xter_alerts"

    const val EXTRA_NOTIFICATION_ACTION = "com.xter.fcmxter.EXTRA_NOTIFICATION_ACTION"
    const val ACTION_OPEN_UPDATE = "open_update"
    const val ACTION_OPEN_ANNOUNCEMENTS = "open_announcements"
    const val ACTION_OPEN_INBOX = "open_inbox"

    private const val NOTIFICATION_ID_UPDATE = 41001
    private const val NOTIFICATION_ID_GEMINI_RESET = 41055
    private const val NOTIFICATION_ID_WEATHER_ALERT = 41088
    private const val NOTIFICATION_ID_ANNOUNCEMENT_BASE = 42000
    private const val NOTIFICATION_ID_ADMIN_MSG_BASE = 43000

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val nm = context.getSystemService(NotificationManager::class.java) ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID_ALERTS,
                    context.getString(R.string.notification_channel_alerts),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.notification_channel_alerts_desc)
                    enableVibration(true)
                    setShowBadge(true)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(false)
    }

    fun notifyNewAppUpdate(
        context: Context,
        config: RemoteForceUpdateConfig,
        isVietnamese: Boolean
    ): Boolean {
        if (config.latestVersionCode <= BuildConfig.VERSION_CODE.toLong()) return false
        val lastNotified = PreferencesRepository.getLastNotifiedUpdateVersionCodeSync(context)
        if (config.latestVersionCode <= lastNotified) return false

        ensureChannel(context)
        if (!canPostNotifications(context)) return false

        val cleanVersion = config.latestVersionName
            .trim()
            .removePrefix("v")
            .removePrefix("V")
            .ifBlank { config.latestVersionCode.toString() }

        val title = if (isVietnamese) {
            "xTer Flow — Có bản cập nhật mới"
        } else {
            "xTer Flow — New Update Available"
        }
        val body = if (isVietnamese) {
            "Đã có phiên bản mới (v$cleanVersion). Nhấn để cập nhật ngay."
        } else {
            "Version v$cleanVersion is now available. Tap to update."
        }

        val pendingIntent = buildOpenAppPendingIntent(
            context = context,
            requestCode = NOTIFICATION_ID_UPDATE,
            action = ACTION_OPEN_UPDATE
        )

        val posted = postNotification(
            context = context,
            notificationId = NOTIFICATION_ID_UPDATE,
            title = title,
            body = body,
            pendingIntent = pendingIntent
        )
        if (posted) {
            PreferencesRepository.setLastNotifiedUpdateVersionCodeSync(context, config.latestVersionCode)
        }
        return posted
    }

    fun notifyNewAnnouncement(
        context: Context,
        announcement: AppAnnouncement,
        isVietnamese: Boolean
    ): Boolean {
        if (announcement.id.isBlank()) return false
        ensureChannel(context)
        if (!canPostNotifications(context)) return false

        val title = announcement.title.ifBlank {
            if (isVietnamese) "Thông báo mới từ Admin" else "New Admin Announcement"
        }
        val body = announcement.body.ifBlank {
            if (isVietnamese) "Nhấn để xem chi tiết thông báo." else "Tap to view announcement details."
        }
        val notificationId = NOTIFICATION_ID_ANNOUNCEMENT_BASE + (announcement.id.hashCode() and 0x03FF)
        val pendingIntent = buildOpenAppPendingIntent(
            context = context,
            requestCode = notificationId,
            action = ACTION_OPEN_ANNOUNCEMENTS
        )
        return postNotification(
            context = context,
            notificationId = notificationId,
            title = title,
            body = body,
            pendingIntent = pendingIntent
        )
    }

    fun notifyNewAdminMessage(
        context: Context,
        message: DeviceInboxMessage,
        isVietnamese: Boolean
    ): Boolean {
        if (message.id.isBlank()) return false
        ensureChannel(context)
        if (!canPostNotifications(context)) return false

        val sender = message.senderName.ifBlank {
            if (isVietnamese) "Admin" else "Admin"
        }
        val title = if (isVietnamese) {
            "Tin nhắn mới từ $sender"
        } else {
            "New message from $sender"
        }
        val body = message.text.ifBlank {
            if (isVietnamese) "Nhấn để mở Hòm thư." else "Tap to open inbox."
        }
        val notificationId = NOTIFICATION_ID_ADMIN_MSG_BASE + (message.id.hashCode() and 0x03FF)
        val pendingIntent = buildOpenAppPendingIntent(
            context = context,
            requestCode = notificationId,
            action = ACTION_OPEN_INBOX
        )
        return postNotification(
            context = context,
            notificationId = notificationId,
            title = title,
            body = body,
            pendingIntent = pendingIntent
        )
    }

    /**
     * Alerts the user after reboot/update if the system reset the default assistant
     * binding away from Google / Gemini.
     */
    fun notifyGeminiContextReset(context: Context): Boolean {
        ensureChannel(context)
        if (!canPostNotifications(context)) return false

        val openToolIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TOOL_TAB, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_GEMINI_RESET,
            openToolIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val settingsIntent = Intent(android.provider.Settings.ACTION_VOICE_INPUT_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val settingsPendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_GEMINI_RESET + 1,
            settingsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "xTer Flow — Gemini bối cảnh màn hình đã bị tắt"
        val body = "Hệ thống vừa reset trợ lý sau khi khởi động lại. Nhấn để mở cài đặt và chuyển từ None về Google."

        return try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_bell)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setAutoCancel(true)
                .setContentIntent(contentPendingIntent)
                .addAction(0, "Mở cài đặt", settingsPendingIntent)
                .build()
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_GEMINI_RESET, notification)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    fun notifyWeatherAlert(context: Context, title: String, body: String): Boolean {
        ensureChannel(context)
        if (!canPostNotifications(context)) return false
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_TARGET_MENU, MainActivity.MENU_WEATHER)
            putExtra(MainActivity.EXTRA_WEATHER_TAB, MainActivity.WEATHER_TAB_GENERAL)
        }
        val pi = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_WEATHER_ALERT,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return postNotification(
            context = context,
            notificationId = NOTIFICATION_ID_WEATHER_ALERT,
            title = title,
            body = body,
            pendingIntent = pi
        )
    }

    private fun buildOpenAppPendingIntent(
        context: Context,
        requestCode: Int,
        action: String
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_ACTION, action)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun postNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        pendingIntent: PendingIntent
    ): Boolean {
        return try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
                .setSmallIcon(R.drawable.ic_stat_bell)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Throwable) {
            false
        }
    }
}
