package com.xter.fcmxter.calendar

import kotlin.math.floor
import kotlin.math.sin

data class LunarDate(
    val day: Int,
    val month: Int,
    val year: Int,
    val isLeap: Boolean,
    val monthDays: Int,
    val jd: Long
) {
    val isFullMonth: Boolean get() = monthDays >= 30
    val monthLengthLabel: String get() = if (isFullMonth) "tháng đủ 30 ngày" else "tháng thiếu 29 ngày"
    fun formatShort(showMonthAlways: Boolean = false): String = when {
        showMonthAlways || day == 1 -> "$day/$month${if (isLeap) "N" else ""}"
        else -> day.toString()
    }
}

/**
 * Exact Hồ Ngọc Đức Vietnamese astronomical Lunar Calendar algorithm (default UTC+7.0).
 * Verified against Vietnam official dates:
 * - Tết 2026 = 17/02/2026 -> 1/1 Bính Ngọ
 * - Tết 2027 = 06/02/2027 -> 1/1 Đinh Mùi
 */
object LunarConverter {
    const val TIME_ZONE_VIETNAM = 7.0
    private const val PI = Math.PI

    private val CAN = arrayOf("Giáp", "Ất", "Bính", "Đinh", "Mậu", "Kỷ", "Canh", "Tân", "Nhâm", "Quý")
    private val CHI = arrayOf("Tý", "Sửu", "Dần", "Mão", "Thìn", "Tỵ", "Ngọ", "Mùi", "Thân", "Dậu", "Tuất", "Hợi")
    private val TIET_KHI = arrayOf(
        "Xuân phân", "Thanh minh", "Cốc vũ", "Lập hạ",
        "Tiểu mãn", "Mang chủng", "Hạ chí", "Tiểu thử",
        "Đại thử", "Lập thu", "Xử thử", "Bạch lộ",
        "Thu phân", "Hàn lộ", "Sương giáng", "Lập đông",
        "Tiểu tuyết", "Đại tuyết", "Đông chí", "Tiểu hàn",
        "Đại hàn", "Lập xuân", "Vũ thủy", "Kinh trập"
    )

    private fun intFloor(d: Double): Long = floor(d).toLong()

    /**
     * Compute Julian Day Number (JDN) from calendar date. Handles Gregorian (>= 15/10/1582)
     * and Julian calendar dates accurately.
     */
    fun jdFromDate(dd: Int, mm: Int, yy: Int): Long {
        val a = (14 - mm) / 12
        val y = yy + 4800 - a
        val m = mm + 12 * a - 3
        var jd = dd.toLong() + ((153 * m + 2) / 5) + 365L * y + y / 4 - y / 100 + y / 400 - 32045
        if (jd < 2299161L) {
            jd = dd.toLong() + ((153 * m + 2) / 5) + 365L * y + y / 4 - 32083
        }
        return jd
    }

    /**
     * Convert Julian Day Number (JDN) back to Triple(day, month, year).
     */
    fun jdToDate(jd: Long): Triple<Int, Int, Int> {
        val b: Long
        val c: Long
        if (jd > 2299160L) {
            val a = jd + 32044
            b = (4 * a + 3) / 146097
            c = a - (b * 146097) / 4
        } else {
            b = 0
            c = jd + 32082
        }
        val d = (4 * c + 3) / 1461
        val e = c - (1461 * d) / 4
        val m = (5 * e + 2) / 153
        val day = (e - (153 * m + 2) / 5 + 1).toInt()
        val month = (m + 3 - 12 * (m / 10)).toInt()
        val year = (b * 100 + d - 4800 + m / 10).toInt()
        return Triple(day, month, year)
    }

    /**
     * Compute the day of the k-th new moon after January 1, 1900 (Jean Meeus algorithm).
     */
    fun getNewMoonDay(k: Long, timeZone: Double = TIME_ZONE_VIETNAM): Long {
        val T = k / 1236.85
        val T2 = T * T
        val T3 = T2 * T
        val dr = PI / 180.0
        var jd1 = 2415020.75933 + 29.53058868 * k + 0.0001178 * T2 - 0.000000155 * T3
        jd1 += 0.00033 * sin((166.56 + 132.87 * T - 0.009173 * T2) * dr)
        val M = 359.2242 + 29.10535608 * k - 0.0000333 * T2 - 0.00000347 * T3
        val Mpr = 306.0253 + 385.81691806 * k + 0.0107306 * T2 + 0.00001236 * T3
        val F = 21.2964 + 390.67050646 * k - 0.0016528 * T2 - 0.00000239 * T3
        var C1 = (0.1734 - 0.000393 * T) * sin(M * dr) + 0.0021 * sin(2 * dr * M)
        C1 = C1 - 0.4068 * sin(Mpr * dr) + 0.0161 * sin(dr * 2 * Mpr)
        C1 -= 0.0004 * sin(dr * 3 * Mpr)
        C1 = C1 + 0.0104 * sin(dr * 2 * F) - 0.0051 * sin(dr * (M + Mpr))
        C1 = C1 - 0.0074 * sin(dr * (M - Mpr)) + 0.0004 * sin(dr * (2 * F + M))
        C1 = C1 - 0.0004 * sin(dr * (2 * F - M)) - 0.0006 * sin(dr * (2 * F + Mpr))
        C1 += 0.0010 * sin(dr * (2 * F - Mpr)) + 0.0005 * sin(dr * (2 * Mpr + M))
        val deltat = if (T < -11) {
            0.001 + 0.000839 * T + 0.0002261 * T2 - 0.00000845 * T3 - 0.000000081 * T * T3
        } else {
            -0.000278 + 0.000265 * T + 0.000262 * T2
        }
        val jdNew = jd1 + C1 - deltat
        return intFloor(jdNew + 0.5 + timeZone / 24.0)
    }

    /**
     * Compute the sun longitude sector (0..11) at midnight local time for JDN.
     */
    fun getSunLongitude(jdn: Long, timeZone: Double = TIME_ZONE_VIETNAM): Int {
        val T = (jdn - 2451545.5 - timeZone / 24.0) / 36525.0
        val T2 = T * T
        val dr = PI / 180.0
        val M = 357.52910 + 35999.05030 * T - 0.0001559 * T2 - 0.00000048 * T * T2
        val L0 = 280.46645 + 36000.76983 * T + 0.0003032 * T2
        var DL = (1.914600 - 0.004817 * T - 0.000014 * T2) * sin(dr * M)
        DL += (0.019993 - 0.000101 * T) * sin(dr * 2 * M) + 0.000290 * sin(dr * 3 * M)
        var L = (L0 + DL) * dr
        L -= PI * 2 * intFloor(L / (PI * 2))
        return intFloor(L / PI * 6).toInt()
    }

    /**
     * Exact sun longitude in 24 solar-term sectors (0..23) for Tiết khí calculation.
     */
    fun getSunLongitude24(jdn: Long, timeZone: Double = TIME_ZONE_VIETNAM): Int {
        val T = (jdn - 2451545.0 - timeZone / 24.0) / 36525.0
        val T2 = T * T
        val dr = PI / 180.0
        val M = 357.52910 + 35999.05030 * T - 0.0001559 * T2 - 0.00000048 * T * T2
        val L0 = 280.46645 + 36000.76983 * T + 0.0003032 * T2
        var DL = (1.914600 - 0.004817 * T - 0.000014 * T2) * sin(dr * M)
        DL += (0.019993 - 0.000101 * T) * sin(dr * 2 * M) + 0.000290 * sin(dr * 3 * M)
        var L = (L0 + DL) * dr
        L -= PI * 2 * intFloor(L / (PI * 2))
        return intFloor(L / PI * 12).toInt().coerceIn(0, 23)
    }

    /**
     * Find the day that starts lunar month 11 of solar year `yy`.
     */
    fun getLunarMonth11(yy: Int, timeZone: Double = TIME_ZONE_VIETNAM): Long {
        val off = jdFromDate(31, 12, yy) - 2415021L
        val k = intFloor(off / 29.530588853)
        var nm = getNewMoonDay(k, timeZone)
        val sunLong = getSunLongitude(nm, timeZone)
        if (sunLong >= 9) {
            nm = getNewMoonDay(k - 1, timeZone)
        }
        return nm
    }

    /**
     * Find the index of the leap month after the month starting on `a11`.
     */
    fun getLeapMonthOffset(a11: Long, timeZone: Double = TIME_ZONE_VIETNAM): Int {
        val k = intFloor((a11 - 2415021.076998695) / 29.530588853 + 0.5)
        var last = 0
        var i = 1
        var arc = getSunLongitude(getNewMoonDay(k + i, timeZone), timeZone)
        do {
            last = arc
            i++
            arc = getSunLongitude(getNewMoonDay(k + i, timeZone), timeZone)
        } while (arc != last && i < 14)
        return i - 1
    }

    fun convertSolar2Lunar(
        dd: Int,
        mm: Int,
        yy: Int,
        timeZone: Double = TIME_ZONE_VIETNAM
    ): LunarDate {
        val dayNumber = jdFromDate(dd, mm, yy)
        val k = intFloor((dayNumber - 2415021.076998695) / 29.530588853)
        var monthStart = getNewMoonDay(k + 1, timeZone)
        val nextMonthStart: Long
        if (monthStart > dayNumber) {
            nextMonthStart = monthStart
            monthStart = getNewMoonDay(k, timeZone)
        } else {
            nextMonthStart = getNewMoonDay(k + 2, timeZone)
        }
        val monthDays = (nextMonthStart - monthStart).toInt().coerceIn(29, 30)

        var a11 = getLunarMonth11(yy, timeZone)
        var b11 = a11
        var lunarYear: Int
        if (a11 >= monthStart) {
            lunarYear = yy
            a11 = getLunarMonth11(yy - 1, timeZone)
        } else {
            lunarYear = yy + 1
            b11 = getLunarMonth11(yy + 1, timeZone)
        }
        val lunarDay = (dayNumber - monthStart + 1).toInt()
        val diff = ((monthStart - a11) / 29L).toInt()
        var lunarLeap = false
        var lunarMonth = diff + 11
        if (b11 - a11 > 365L) {
            val leapMonthDiff = getLeapMonthOffset(a11, timeZone)
            if (diff >= leapMonthDiff) {
                lunarMonth = diff + 10
                if (diff == leapMonthDiff) {
                    lunarLeap = true
                }
            }
        }
        if (lunarMonth > 12) {
            lunarMonth -= 12
        }
        if (lunarMonth >= 11 && diff < 4) {
            lunarYear -= 1
        }
        return LunarDate(
            day = lunarDay,
            month = lunarMonth,
            year = lunarYear,
            isLeap = lunarLeap,
            monthDays = monthDays,
            jd = dayNumber
        )
    }

    fun convertLunar2Solar(
        lunarDay: Int,
        lunarMonth: Int,
        lunarYear: Int,
        lunarLeap: Boolean,
        timeZone: Double = TIME_ZONE_VIETNAM
    ): Triple<Int, Int, Int> {
        val a11: Long
        val b11: Long
        if (lunarMonth < 11) {
            a11 = getLunarMonth11(lunarYear - 1, timeZone)
            b11 = getLunarMonth11(lunarYear, timeZone)
        } else {
            a11 = getLunarMonth11(lunarYear, timeZone)
            b11 = getLunarMonth11(lunarYear + 1, timeZone)
        }
        val k = intFloor(0.5 + (a11 - 2415021.076998695) / 29.530588853)
        var off = lunarMonth - 11
        if (off < 0) off += 12
        if (b11 - a11 > 365L) {
            val leapOff = getLeapMonthOffset(a11, timeZone)
            var leapMonth = leapOff - 2
            if (leapMonth < 0) leapMonth += 12
            if (lunarLeap && lunarMonth != leapMonth) {
                return Triple(0, 0, 0)
            } else if (lunarLeap || off >= leapOff) {
                off += 1
            }
        }
        val monthStart = getNewMoonDay(k + off, timeZone)
        return jdToDate(monthStart + lunarDay - 1)
    }

    fun getLeapMonthOfYear(lunarYear: Int, timeZone: Double = TIME_ZONE_VIETNAM): Int? {
        val a11 = getLunarMonth11(lunarYear - 1, timeZone)
        val b11 = getLunarMonth11(lunarYear, timeZone)
        if (b11 - a11 <= 365L) return null
        val leapOff = getLeapMonthOffset(a11, timeZone)
        var leapMonth = leapOff - 2
        if (leapMonth <= 0) leapMonth += 12
        return leapMonth
    }

    fun getLunarMonthDays(
        lunarMonth: Int,
        lunarYear: Int,
        lunarLeap: Boolean,
        timeZone: Double = TIME_ZONE_VIETNAM
    ): Int {
        val solar = convertLunar2Solar(1, lunarMonth, lunarYear, lunarLeap, timeZone)
        if (solar.third == 0) return 29
        return convertSolar2Lunar(solar.first, solar.second, solar.third, timeZone).monthDays
    }

    fun getYearCanChi(lunarYear: Int): String {
        val canIdx = ((lunarYear + 6) % 10 + 10) % 10
        val chiIdx = ((lunarYear + 8) % 12 + 12) % 12
        return "${CAN[canIdx]} ${CHI[chiIdx]}"
    }

    fun getDayCanChi(jd: Long): String {
        val canIdx = (((jd + 9) % 10) + 10).toInt() % 10
        val chiIdx = (((jd + 1) % 12) + 12).toInt() % 12
        return "${CAN[canIdx]} ${CHI[chiIdx]}"
    }

    fun getMonthCanChi(lunarMonth: Int, lunarYear: Int): String {
        val canIdx = (((lunarYear * 12 + lunarMonth + 3) % 10) + 10) % 10
        val chiIdx = ((lunarMonth + 1) % 12 + 12) % 12
        return "${CAN[canIdx]} ${CHI[chiIdx]}"
    }

    fun getTietKhi(jd: Long, timeZone: Double = TIME_ZONE_VIETNAM): String {
        val sector = getSunLongitude24(jd, timeZone)
        return TIET_KHI[sector]
    }
}
