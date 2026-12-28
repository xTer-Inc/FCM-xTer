package com.xter.fcmxter.receiver

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.xter.fcmxter.MainActivity
import com.xter.fcmxter.R
import com.xter.fcmxter.calendar.PersonalEventsRepository
import com.xter.fcmxter.notification.LocalAlertNotifier

class EventReminderReceiver : BroadcastReceiver() {
    companion object {
        const val EXTRA_EVENT_ID = "extra_event_id"
        const val EXTRA_EVENT_TITLE = "extra_event_title"
        const val EXTRA_EVENT_NOTE = "extra_event_note"
        const val EXTRA_EVENT_DATE_LABEL = "extra_event_date_label"
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val appCtx = context.applicationContext ?: context
        val eventId = intent?.getStringExtra(EXTRA_EVENT_ID) ?: return
        val title = intent.getStringExtra(EXTRA_EVENT_TITLE)?.ifBlank { "Sự kiện Lịch của tôi" } ?: return
        val note = intent.getStringExtra(EXTRA_EVENT_NOTE).orEmpty()
        val dateLabel = intent.getStringExtra(EXTRA_EVENT_DATE_LABEL).orEmpty()

        LocalAlertNotifier.ensureChannel(appCtx)
        if (LocalAlertNotifier.canPostNotifications(appCtx)) {
            val openIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(MainActivity.EXTRA_TARGET_MENU, MainActivity.MENU_WEATHER)
                putExtra(MainActivity.EXTRA_WEATHER_TAB, MainActivity.WEATHER_TAB_CALENDAR)
            }
            val pi = PendingIntent.getActivity(
                appCtx,
                (eventId.hashCode() and 0x0FFFFFFF),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val body = listOfNotNull(dateLabel.takeIf { it.isNotBlank() }, note.takeIf { it.isNotBlank() })
                .joinToString(" • ")
                .ifBlank { "Hôm nay có sự kiện trong Lịch của tôi." }
            runCatching {
                val notification = NotificationCompat.Builder(appCtx, LocalAlertNotifier.CHANNEL_ID_ALERTS)
                    .setSmallIcon(R.drawable.ic_stat_bell)
                    .setContentTitle("xTer Flow • $title")
                    .setContentText(body)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_EVENT)
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .build()
                NotificationManagerCompat.from(appCtx).notify(45000 + (eventId.hashCode() and 0x03FF), notification)
            }
        }

        // If repeat yearly, schedule next year's reminder
        runCatching {
            val ev = PersonalEventsRepository.loadAll(appCtx).firstOrNull { it.id == eventId }
            if (ev != null && ev.repeatYearly && ev.reminderEnabled) {
                PersonalEventsRepository.scheduleReminder(appCtx, ev)
            }
        }
    }
}
