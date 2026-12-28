package com.xter.fcmxter.weather

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.xter.fcmxter.calendar.LunarConverter
import com.xter.fcmxter.receiver.EventReminderReceiver
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

enum class SkyTimeOfDay {
    DAWN, MORNING, NOON, GOLDEN_HOUR, DUSK, NIGHT
}

data class SunStatus(
    val isDaytime: Boolean,
    val progress: Float, // 0f = sunrise, 1f = sunset
    val sunriseText: String,
    val sunsetText: String,
    val phaseLabel: String,
    val skyTime: SkyTimeOfDay
)

data class MoonPhaseInfo(
    val lunarDay: Int,
    val lunarAgeNormalized: Float, // 0f = new, 0.5f = full, 1f = new
    val illuminationPercent: Int,
    val phaseNameVi: String,
    val isWaxing: Boolean
)

enum class EclipseKind(val labelVi: String) {
    SOLAR_TOTAL("Nhật thực toàn phần"),
    SOLAR_PARTIAL("Nhật thực một phần"),
    LUNAR_TOTAL("Nguyệt thực toàn phần"),
    LUNAR_PARTIAL("Nguyệt thực một phần"),
    LUNAR_PENUMBRAL("Nguyệt thực nửa tối")
}

data class EclipseEvent(
    val id: String,
    val kind: EclipseKind,
    val day: Int,
    val month: Int,
    val year: Int,
    val peakTimeVi: String,
    val visibilityNote: String
)

data class UpcomingEclipseAlert(
    val event: EclipseEvent,
    val daysAway: Long,
    val badgeText: String
)

/**
 * Pure Kotlin, offline celestial engine calculating:
 * 1. Daytime Sun arc progress & sky time-of-day for the selected city's timezone.
 * 2. Exact synodic lunar phase & illumination from LunarConverter (UTC+7).
 * 3. Procedural Moon Phase Bitmap for RemoteViews widgets.
 * 4. Offline 2026–2030 Vietnam-visible Solar & Lunar Eclipse schedule with 7-day alerts.
 */
object CelestialTracker {

    // Verified Vietnam-visible Solar & Lunar Eclipses (2026–2030, UTC+7 peak local times)
    private val VIETNAM_ECLIPSES = listOf(
        EclipseEvent("ecl_2026_03_03", EclipseKind.LUNAR_TOTAL, 3, 3, 2026, "18:33", "Quan sát tốt khi trăng mọc tại Việt Nam"),
        EclipseEvent("ecl_2027_08_02", EclipseKind.SOLAR_PARTIAL, 2, 8, 2027, "17:07", "Nhật thực một phần chiều muộn (cần kính lọc)"),
        EclipseEvent("ecl_2028_01_12", EclipseKind.LUNAR_PARTIAL, 12, 1, 2028, "11:13", "Pha cuối có thể mờ tùy vùng"),
        EclipseEvent("ecl_2028_07_06", EclipseKind.LUNAR_PARTIAL, 6, 7, 2028, "01:19", "Quan sát tốt rạng sáng trên toàn Việt Nam"),
        EclipseEvent("ecl_2028_07_22", EclipseKind.SOLAR_PARTIAL, 22, 7, 2028, "09:56", "Nhật thực một phần rõ tại miền Nam & miền Trung"),
        EclipseEvent("ecl_2028_12_31", EclipseKind.LUNAR_TOTAL, 31, 12, 2028, "23:52", "Nguyệt thực toàn phần đón giao thừa Dương lịch 2029"),
        EclipseEvent("ecl_2029_06_26", EclipseKind.LUNAR_TOTAL, 26, 6, 2029, "10:22", "Quan sát một phần ở pha đầu rạng sáng"),
        EclipseEvent("ecl_2029_12_20", EclipseKind.LUNAR_TOTAL, 20, 12, 2029, "05:42", "Quan sát rõ trước bình minh trên toàn quốc"),
        EclipseEvent("ecl_2030_06_01", EclipseKind.SOLAR_PARTIAL, 1, 6, 2030, "13:29", "Nhật thực một phần buổi trưa (cần kính bảo vệ mắt)"),
        EclipseEvent("ecl_2030_06_15", EclipseKind.LUNAR_PARTIAL, 15, 6, 2030, "01:33", "Quan sát rõ nửa đêm trên toàn Việt Nam"),
        EclipseEvent("ecl_2030_12_09", EclipseKind.LUNAR_PENUMBRAL, 9, 12, 2030, "05:27", "Ánh trăng hơi sậm nhẹ trước bình minh")
    )

    fun computeSunStatus(
        sunrise: String,
        sunset: String,
        timezoneId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): SunStatus {
        val tz = runCatching { TimeZone.getTimeZone(timezoneId.ifBlank { "Asia/Ho_Chi_Minh" }) }
            .getOrDefault(TimeZone.getTimeZone("Asia/Ho_Chi_Minh"))
        val cal = Calendar.getInstance(tz).apply { timeInMillis = nowMillis }
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val srMin = parseHourMinute(sunrise, defaultMin = 6 * 60)
        val ssMin = parseHourMinute(sunset, defaultMin = 18 * 60)
        val span = (ssMin - srMin).coerceAtLeast(60)
        val rawProgress = (nowMin - srMin).toFloat() / span.toFloat()
        val isDay = nowMin in srMin..ssMin

        val skyTime = when {
            nowMin in (srMin - 35)..(srMin + 40) -> SkyTimeOfDay.DAWN
            nowMin in (srMin + 41)..(srMin + (span * 0.30f).toInt()) -> SkyTimeOfDay.MORNING
            nowMin in (srMin + (span * 0.30f).toInt() + 1)..(ssMin - 75) -> SkyTimeOfDay.NOON
            nowMin in (ssMin - 74)..(ssMin - 10) -> SkyTimeOfDay.GOLDEN_HOUR
            nowMin in (ssMin - 9)..(ssMin + 40) -> SkyTimeOfDay.DUSK
            else -> SkyTimeOfDay.NIGHT
        }

        val phaseLabel = when {
            !isDay -> "Ban đêm"
            rawProgress < 0.18f -> "Mặt trời mọc"
            rawProgress < 0.62f -> "Ngang đỉnh"
            rawProgress < 0.88f -> "Nắng xế"
            else -> "Hoàng hôn"
        }

        return SunStatus(
            isDaytime = isDay,
            progress = rawProgress.coerceIn(0f, 1f),
            sunriseText = sunrise.ifBlank { "06:00" },
            sunsetText = sunset.ifBlank { "18:00" },
            phaseLabel = phaseLabel,
            skyTime = skyTime
        )
    }

    fun computeMoonPhase(nowMillis: Long = System.currentTimeMillis()): MoonPhaseInfo {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            timeInMillis = nowMillis
        }
        val dd = cal.get(Calendar.DAY_OF_MONTH)
        val mm = cal.get(Calendar.MONTH) + 1
        val yy = cal.get(Calendar.YEAR)
        val lunar = LunarConverter.convertSolar2Lunar(dd, mm, yy)

        val monthLen = lunar.monthDays.coerceIn(29, 30).toFloat()
        val ageNorm = ((lunar.day - 1) / monthLen).coerceIn(0f, 0.999f)
        val illumination = (((1.0 - cos(2.0 * PI * ageNorm)) / 2.0) * 100.0).roundToInt().coerceIn(0, 100)
        val isWaxing = ageNorm <= 0.5f

        val name = when (lunar.day) {
            1, 29, 30 -> "Trăng non (đầu tháng)"
            in 2..6 -> "Trăng lưỡi liềm đầu tháng"
            7, 8 -> "Trăng bán nguyệt đầu tháng"
            in 9..13 -> "Trăng khuyết đầu tháng"
            14, 15, 16 -> "Trăng tròn (Rằm)"
            in 17..21 -> "Trăng khuyết cuối tháng"
            22, 23 -> "Trăng bán nguyệt cuối tháng"
            else -> "Trăng lưỡi liềm cuối tháng"
        }

        return MoonPhaseInfo(
            lunarDay = lunar.day,
            lunarAgeNormalized = ageNorm,
            illuminationPercent = illumination,
            phaseNameVi = name,
            isWaxing = isWaxing
        )
    }

    /**
     * Render a crisp translucent procedural Moon Phase Bitmap for RemoteViews widgets.
     */
    fun renderMoonPhaseBitmap(info: MoonPhaseInfo, sizePx: Int = 96): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val r = sizePx * 0.40f

        // Subtle outer moonlight halo
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 226, 232, 240)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, r * 1.20f, haloPaint)

        // Base dark side of moon
        val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(180, 30, 41, 59)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, r, darkPaint)

        // Lit portion using exact phase angle
        val phase = info.lunarAgeNormalized
        val litPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(245, 248, 250, 252)
            style = Paint.Style.FILL
        }
        val path = Path()
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        val termX = (cos(2.0 * PI * phase) * r).toFloat()

        if (phase <= 0.5f) {
            // Waxing: right semicircle lit
            path.arcTo(rect, -90f, 180f, true)
            val steps = 32
            for (i in steps downTo 0) {
                val y = cy - r + (2f * r * i / steps)
                val normY = ((y - cy) / r).coerceIn(-1f, 1f)
                val x = cx + termX * sqrt((1f - normY * normY).coerceAtLeast(0f))
                path.lineTo(x, y)
            }
            path.close()
        } else {
            // Waning: left semicircle lit
            path.arcTo(rect, 90f, 180f, true)
            val steps = 32
            for (i in 0..steps) {
                val y = cy - r + (2f * r * i / steps)
                val normY = ((y - cy) / r).coerceIn(-1f, 1f)
                val x = cx - termX * sqrt((1f - normY * normY).coerceAtLeast(0f))
                path.lineTo(x, y)
            }
            path.close()
        }
        canvas.drawPath(path, litPaint)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawCircle(cx, cy, r, ringPaint)
        return bmp
    }

    /**
     * Find any Solar or Lunar Eclipse visible in Vietnam occurring today or within the next 7 days.
     */
    fun getUpcomingEclipseAlert(
        nowMillis: Long = System.currentTimeMillis(),
        windowDays: Int = 7
    ): UpcomingEclipseAlert? {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            timeInMillis = nowMillis
        }
        val todayJd = LunarConverter.jdFromDate(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
        var closest: UpcomingEclipseAlert? = null
        for (ev in VIETNAM_ECLIPSES) {
            val evJd = LunarConverter.jdFromDate(ev.day, ev.month, ev.year)
            val diff = evJd - todayJd
            if (diff in 0..windowDays.toLong()) {
                val badge = if (diff == 0L) {
                    "${ev.kind.labelVi} • ${ev.peakTimeVi} hôm nay"
                } else {
                    "${ev.kind.labelVi} • Còn $diff ngày (${ev.day}/${ev.month})"
                }
                if (closest == null || diff < closest.daysAway) {
                    closest = UpcomingEclipseAlert(ev, diff, badge)
                }
            }
        }
        return closest
    }

    fun getNextEclipseAfter(nowMillis: Long = System.currentTimeMillis()): UpcomingEclipseAlert? {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            timeInMillis = nowMillis
        }
        val todayJd = LunarConverter.jdFromDate(
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.YEAR)
        )
        return VIETNAM_ECLIPSES
            .mapNotNull { ev ->
                val diff = LunarConverter.jdFromDate(ev.day, ev.month, ev.year) - todayJd
                if (diff >= 0L) {
                    val badge = if (diff == 0L) {
                        "${ev.kind.labelVi} • ${ev.peakTimeVi} hôm nay"
                    } else {
                        "${ev.kind.labelVi} • ${ev.day}/${ev.month}/${ev.year} (${ev.peakTimeVi})"
                    }
                    UpcomingEclipseAlert(ev, diff, badge)
                } else null
            }
            .minByOrNull { it.daysAway }
    }

    fun scheduleEclipseReminder(context: Context, alert: UpcomingEclipseAlert): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val parts = alert.event.peakTimeVi.split(":")
        val peakH = parts.getOrNull(0)?.toIntOrNull() ?: 12
        val peakM = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            set(alert.event.year, alert.event.month - 1, alert.event.day, peakH, peakM, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MINUTE, -30) // Remind 30 min before peak
        }
        val triggerAt = cal.timeInMillis.coerceAtLeast(System.currentTimeMillis() + 5_000L)
        val intent = Intent(context, EventReminderReceiver::class.java).apply {
            putExtra(EventReminderReceiver.EXTRA_EVENT_ID, alert.event.id)
            putExtra(EventReminderReceiver.EXTRA_EVENT_TITLE, alert.event.kind.labelVi)
            putExtra(EventReminderReceiver.EXTRA_EVENT_NOTE, alert.event.visibilityNote)
            putExtra(EventReminderReceiver.EXTRA_EVENT_DATE_LABEL, "Cực đại lúc ${alert.event.peakTimeVi} • ${alert.event.day}/${alert.event.month}/${alert.event.year}")
        }
        val pi = PendingIntent.getBroadcast(
            context,
            (alert.event.id.hashCode() and 0x0FFFFFFF),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            true
        }.getOrDefault(false)
    }

    private fun parseHourMinute(raw: String, defaultMin: Int): Int {
        val parts = raw.trim().split(":")
        if (parts.size < 2) return defaultMin
        val h = parts[0].toIntOrNull() ?: return defaultMin
        val m = parts[1].toIntOrNull() ?: return defaultMin
        return h * 60 + m
    }
}
