package com.xter.fcmxter.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import com.xter.fcmxter.MainActivity

/**
 * Provides 3 independent PendingIntents for every xTer Flow home screen widget:
 * 1. Clock area -> System Clock (DeskClock -> Google Clock -> ACTION_SHOW_ALARMS)
 * 2. Date / Lunar area -> Native Calendar (AOSP/Xiaomi -> Google Calendar -> CalendarContract.CONTENT_URI)
 * 3. Weather area -> xTer Flow Weather menu ("Thời tiết chung" tab)
 */
object WidgetClickIntents {
    private const val RC_CLOCK = 61001
    private const val RC_CALENDAR = 61002
    private const val RC_WEATHER = 61003

    fun clockPendingIntent(context: Context): PendingIntent {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage("com.android.deskclock")
            ?: pm.getLaunchIntentForPackage("com.google.android.deskclock")
            ?: Intent(AlarmClock.ACTION_SHOW_ALARMS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            RC_CLOCK,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun calendarPendingIntent(context: Context): PendingIntent {
        val pm = context.packageManager
        val intent = pm.getLaunchIntentForPackage("com.miui.calendar")
            ?: pm.getLaunchIntentForPackage("com.android.calendar")
            ?: pm.getLaunchIntentForPackage("com.google.android.calendar")
            ?: Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(
            context,
            RC_CALENDAR,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun weatherPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_TARGET_MENU, MainActivity.MENU_WEATHER)
            putExtra(MainActivity.EXTRA_WEATHER_TAB, MainActivity.WEATHER_TAB_GENERAL)
        }
        return PendingIntent.getActivity(
            context,
            RC_WEATHER,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
