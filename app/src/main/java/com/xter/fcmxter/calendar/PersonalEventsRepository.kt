package com.xter.fcmxter.calendar

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.xter.fcmxter.receiver.EventReminderReceiver
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

data class PersonalEvent(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val note: String = "",
    val isLunar: Boolean = false,
    val day: Int,
    val month: Int,
    val year: Int,
    val isLeap: Boolean = false,
    val repeatYearly: Boolean = false,
    val reminderEnabled: Boolean = true,
    val reminderHour: Int = 8,
    val reminderMinute: Int = 0
) {
    /**
     * Resolves the next upcoming Solar occurrence date (dd, mm, yy) relative to `today`.
     */
    fun nextSolarOccurrence(today: Triple<Int, Int, Int>): Triple<Int, Int, Int>? {
        val todayJd = LunarConverter.jdFromDate(today.first, today.second, today.third)

        if (!repeatYearly) {
            return if (isLunar) {
                val res = LunarConverter.convertLunar2Solar(day, month, year, isLeap)
                if (res.third == 0) null else res
            } else {
                Triple(day, month, year)
            }
        }

        // Repeat yearly: search current year and next 5 years (handles leap months & 29/02)
        val baseYear = if (isLunar) {
            LunarConverter.convertSolar2Lunar(today.first, today.second, today.third).year
        } else {
            today.third
        }
        for (offset in 0..5) {
            val candidateYear = baseYear + offset
            val candidate = if (isLunar) {
                val useLeap = if (isLeap) {
                    LunarConverter.getLeapMonthOfYear(candidateYear) == month
                } else {
                    false
                }
                val maxDay = LunarConverter.getLunarMonthDays(month, candidateYear, useLeap)
                val safeDay = day.coerceAtMost(maxDay)
                LunarConverter.convertLunar2Solar(safeDay, month, candidateYear, useLeap)
            } else {
                val maxSolarDay = maxDaysInSolarMonth(candidateYear, month)
                Triple(day.coerceAtMost(maxSolarDay), month, candidateYear)
            }
            if (candidate.third != 0 && LunarConverter.jdFromDate(candidate.first, candidate.second, candidate.third) >= todayJd) {
                return candidate
            }
        }
        return null
    }

    /**
     * Returns true if this event occurs on the given Solar date (dd, mm, yy).
     */
    fun matchesSolarDate(
        dd: Int,
        mm: Int,
        yy: Int,
        lunar: LunarDate = LunarConverter.convertSolar2Lunar(dd, mm, yy)
    ): Boolean {
        return if (isLunar) {
            val monthMatches = lunar.month == month && lunar.isLeap == isLeap
            val dayMatches = lunar.day == day || (day == 30 && lunar.monthDays == 29 && lunar.day == 29)
            if (repeatYearly) {
                monthMatches && dayMatches
            } else {
                lunar.year == year && monthMatches && dayMatches
            }
        } else {
            val monthMatches = mm == month
            val dayMatches = dd == day || (mm == 2 && day == 29 && dd == 28 && !isLeapYear(yy))
            if (repeatYearly) {
                monthMatches && dayMatches
            } else {
                yy == year && monthMatches && dayMatches
            }
        }
    }

    fun countdownDays(today: Triple<Int, Int, Int>): Long? {
        val next = nextSolarOccurrence(today) ?: return null
        val todayJd = LunarConverter.jdFromDate(today.first, today.second, today.third)
        val nextJd = LunarConverter.jdFromDate(next.first, next.second, next.third)
        return nextJd - todayJd
    }

    fun formatCountdownBadge(today: Triple<Int, Int, Int>): String {
        val days = countdownDays(today) ?: return "Đã qua"
        return when {
            days == 0L -> "Hôm nay"
            days == 1L -> "Ngày mai"
            days > 1L -> "Còn $days ngày"
            else -> "Đã qua ${-days} ngày"
        }
    }

    fun formatDisplayDate(): String {
        return if (isLunar) {
            val leapSuffix = if (isLeap) " nhuận" else ""
            if (repeatYearly) "$day/$month$leapSuffix ÂL (hàng năm)"
            else "$day/$month/$year$leapSuffix ÂL"
        } else {
            val d = day.toString().padStart(2, '0')
            val m = month.toString().padStart(2, '0')
            if (repeatYearly) "$d/$m DL (hàng năm)"
            else "$d/$m/$year DL"
        }
    }

    private fun maxDaysInSolarMonth(y: Int, m: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(y, m - 1, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    private fun isLeapYear(y: Int): Boolean =
        (y % 4 == 0 && y % 100 != 0) || (y % 400 == 0)
}

/**
 * Local persistence (SharedPreferences JSON) and AlarmManager reminder scheduler
 * for "Lịch của tôi" personal Solar/Lunar events.
 */
object PersonalEventsRepository {
    private const val PREFS_NAME = "xter_personal_events_prefs"
    private const val KEY_EVENTS_JSON = "events_json"

    fun todayTriple(): Triple<Int, Int, Int> {
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        return Triple(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
    }

    fun loadAll(context: Context): List<PersonalEvent> {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return emptyList()
        val raw = prefs.getString(KEY_EVENTS_JSON, null) ?: return emptyList()
        return parseJson(raw)
    }

    fun saveAll(context: Context, events: List<PersonalEvent>) {
        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return
        prefs.edit().putString(KEY_EVENTS_JSON, toJson(events)).apply()
    }

    fun upsert(context: Context, event: PersonalEvent): List<PersonalEvent> {
        val current = loadAll(context).toMutableList()
        val idx = current.indexOfFirst { it.id == event.id }
        if (idx >= 0) {
            current[idx] = event
        } else {
            current.add(event)
        }
        saveAll(context, current)
        if (event.reminderEnabled) {
            scheduleReminder(context, event)
        } else {
            cancelReminder(context, event.id)
        }
        return sortByCountdown(current)
    }

    fun delete(context: Context, eventId: String): List<PersonalEvent> {
        cancelReminder(context, eventId)
        val next = loadAll(context).filterNot { it.id == eventId }
        saveAll(context, next)
        return sortByCountdown(next)
    }

    fun sortByCountdown(events: List<PersonalEvent>, today: Triple<Int, Int, Int> = todayTriple()): List<PersonalEvent> {
        return events.sortedWith(
            compareBy<PersonalEvent>(
                {
                    val d = it.countdownDays(today) ?: Long.MAX_VALUE
                    if (d >= 0L) 0 else 1
                },
                {
                    val d = it.countdownDays(today) ?: Long.MAX_VALUE
                    if (d >= 0L) d else -d
                },
                { it.title.lowercase() }
            )
        )
    }

    fun rescheduleAllReminders(context: Context) {
        loadAll(context).forEach { ev ->
            if (ev.reminderEnabled) scheduleReminder(context, ev)
        }
    }

    fun scheduleReminder(context: Context, event: PersonalEvent) {
        val today = todayTriple()
        val next = event.nextSolarOccurrence(today) ?: return
        val cal = Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            set(next.third, next.second - 1, next.first, event.reminderHour, event.reminderMinute, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= System.currentTimeMillis()) return

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, EventReminderReceiver::class.java).apply {
            putExtra(EventReminderReceiver.EXTRA_EVENT_ID, event.id)
            putExtra(EventReminderReceiver.EXTRA_EVENT_TITLE, event.title)
            putExtra(EventReminderReceiver.EXTRA_EVENT_NOTE, event.note)
            putExtra(EventReminderReceiver.EXTRA_EVENT_DATE_LABEL, event.formatDisplayDate())
        }
        val pi = PendingIntent.getBroadcast(
            context,
            (event.id.hashCode() and 0x0FFFFFFF),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        runCatching {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
            }
        }
    }

    fun cancelReminder(context: Context, eventId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, EventReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            context,
            (eventId.hashCode() and 0x0FFFFFFF),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            runCatching { alarmManager.cancel(pi) }
        }
    }

    internal fun parseJson(raw: String): List<PersonalEvent> {
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<PersonalEvent>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                list.add(
                    PersonalEvent(
                        id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                        title = obj.optString("title"),
                        note = obj.optString("note"),
                        isLunar = obj.optBoolean("isLunar", false),
                        day = obj.optInt("day", 1).coerceIn(1, 31),
                        month = obj.optInt("month", 1).coerceIn(1, 12),
                        year = obj.optInt("year", 2026),
                        isLeap = obj.optBoolean("isLeap", false),
                        repeatYearly = obj.optBoolean("repeatYearly", false),
                        reminderEnabled = obj.optBoolean("reminderEnabled", true),
                        reminderHour = obj.optInt("reminderHour", 8).coerceIn(0, 23),
                        reminderMinute = obj.optInt("reminderMinute", 0).coerceIn(0, 59)
                    )
                )
            }
            list
        } catch (_: Throwable) {
            emptyList()
        }
    }

    internal fun toJson(events: List<PersonalEvent>): String {
        val arr = JSONArray()
        for (ev in events) {
            val obj = JSONObject()
                .put("id", ev.id)
                .put("title", ev.title)
                .put("note", ev.note)
                .put("isLunar", ev.isLunar)
                .put("day", ev.day)
                .put("month", ev.month)
                .put("year", ev.year)
                .put("isLeap", ev.isLeap)
                .put("repeatYearly", ev.repeatYearly)
                .put("reminderEnabled", ev.reminderEnabled)
                .put("reminderHour", ev.reminderHour)
                .put("reminderMinute", ev.reminderMinute)
            arr.put(obj)
        }
        return arr.toString()
    }
}
