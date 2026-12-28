package com.xter.fcmxter.calendar

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import java.util.Locale

enum class LunarSource {
    XIAOMI_NATIVE,
    VIETNAM_UTC7_ALGORITHM
}

data class LunarSourceResult(
    val date: LunarDate,
    val source: LunarSource
)

/**
 * Safe reader for Xiaomi/Android native calendar provider with strict UTC+8/UTC+7
 * cross-checking against [LunarConverter] and daily caching to avoid repeated IPC queries.
 */
object XiaomiLunarReader {
    private const val PREFS_NAME = "xter_lunar_cache_prefs"
    private const val KEY_CACHE_DATE = "cache_solar_key"
    private const val KEY_CACHE_DAY = "cache_lunar_day"
    private const val KEY_CACHE_MONTH = "cache_lunar_month"
    private const val KEY_CACHE_YEAR = "cache_lunar_year"
    private const val KEY_CACHE_LEAP = "cache_lunar_leap"
    private const val KEY_CACHE_MONTH_DAYS = "cache_lunar_month_days"
    private const val KEY_CACHE_JD = "cache_lunar_jd"
    private const val KEY_CACHE_SOURCE = "cache_lunar_source"

    @Volatile
    private var memKey: String = ""

    @Volatile
    private var memResult: LunarSourceResult? = null

    fun getLunarForDate(
        context: Context,
        dd: Int,
        mm: Int,
        yy: Int
    ): LunarSourceResult {
        val dateKey = String.format(Locale.US, "%04d-%02d-%02d", yy, mm, dd)
        memResult?.let { cached ->
            if (memKey == dateKey) return cached
        }

        val prefs = context.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs != null && prefs.getString(KEY_CACHE_DATE, "") == dateKey) {
            val cached = LunarSourceResult(
                date = LunarDate(
                    day = prefs.getInt(KEY_CACHE_DAY, 1),
                    month = prefs.getInt(KEY_CACHE_MONTH, 1),
                    year = prefs.getInt(KEY_CACHE_YEAR, yy),
                    isLeap = prefs.getBoolean(KEY_CACHE_LEAP, false),
                    monthDays = prefs.getInt(KEY_CACHE_MONTH_DAYS, 30),
                    jd = prefs.getLong(KEY_CACHE_JD, LunarConverter.jdFromDate(dd, mm, yy))
                ),
                source = runCatching {
                    LunarSource.valueOf(
                        prefs.getString(KEY_CACHE_SOURCE, LunarSource.VIETNAM_UTC7_ALGORITHM.name)
                            ?: LunarSource.VIETNAM_UTC7_ALGORITHM.name
                    )
                }.getOrDefault(LunarSource.VIETNAM_UTC7_ALGORITHM)
            )
            memKey = dateKey
            memResult = cached
            return cached
        }

        // Always compute authoritative Vietnam UTC+7 astronomical result first
        val vnLunar = LunarConverter.convertSolar2Lunar(dd, mm, yy, LunarConverter.TIME_ZONE_VIETNAM)
        var resolvedSource = LunarSource.VIETNAM_UTC7_ALGORITHM

        val hasReadCalendar = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

        if (hasReadCalendar && hasNativeCalendarProvider(context)) {
            val nativeMatched = probeNativeCalendarMatchesVn(context, dd, mm, yy, vnLunar)
            if (nativeMatched) {
                resolvedSource = LunarSource.XIAOMI_NATIVE
            }
        }

        val result = LunarSourceResult(date = vnLunar, source = resolvedSource)
        memKey = dateKey
        memResult = result
        prefs?.edit()
            ?.putString(KEY_CACHE_DATE, dateKey)
            ?.putInt(KEY_CACHE_DAY, vnLunar.day)
            ?.putInt(KEY_CACHE_MONTH, vnLunar.month)
            ?.putInt(KEY_CACHE_YEAR, vnLunar.year)
            ?.putBoolean(KEY_CACHE_LEAP, vnLunar.isLeap)
            ?.putInt(KEY_CACHE_MONTH_DAYS, vnLunar.monthDays)
            ?.putLong(KEY_CACHE_JD, vnLunar.jd)
            ?.putString(KEY_CACHE_SOURCE, resolvedSource.name)
            ?.apply()
        return result
    }

    private fun hasNativeCalendarProvider(context: Context): Boolean {
        val pm = context.packageManager
        val packages = listOf("com.miui.calendar", "com.android.calendar")
        return packages.any { pkg ->
            try {
                pm.getPackageInfo(pkg, 0)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    /**
     * Safely queries the native calendar provider (Xiaomi HyperOS / AOSP) to verify whether
     * it exposes matching lunar metadata. If missing, throws, or diverges around midnight
     * due to UTC+8 Beijing vs UTC+7 Vietnam New Moon boundaries, Vietnam UTC+7 always wins.
     */
    private fun probeNativeCalendarMatchesVn(
        context: Context,
        dd: Int,
        mm: Int,
        yy: Int,
        vnLunar: LunarDate
    ): Boolean {
        return try {
            val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
                set(yy, mm - 1, dd, 0, 0, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val startMs = cal.timeInMillis
            val endMs = startMs + 86_400_000L
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
                .appendPath(startMs.toString())
                .appendPath(endMs.toString())
                .build()
            context.contentResolver.query(
                uri,
                arrayOf(CalendarContract.Instances.TITLE),
                null,
                null,
                null
            )?.use { cursor ->
                val expectedToken = "${vnLunar.day}/${vnLunar.month}"
                while (cursor.moveToNext()) {
                    val title = cursor.getString(0).orEmpty()
                    if (title.contains("ÂL", ignoreCase = true) || title.contains(expectedToken)) {
                        return true
                    }
                }
            }
            false
        } catch (_: SecurityException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: NullPointerException) {
            false
        } catch (_: Throwable) {
            false
        }
    }
}
