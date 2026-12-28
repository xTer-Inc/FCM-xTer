package com.xter.fcmxter

import com.xter.fcmxter.calendar.LunarConverter
import com.xter.fcmxter.calendar.VietnamHolidays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LunarCalendarUnitTest {

    @Test
    fun tet2026Is17FebBinhNgoUtcPlus7() {
        val lunar = LunarConverter.convertSolar2Lunar(17, 2, 2026)
        assertEquals(1, lunar.day)
        assertEquals(1, lunar.month)
        assertEquals(2026, lunar.year)
        assertFalse(lunar.isLeap)
        assertEquals("Bính Ngọ", LunarConverter.getYearCanChi(lunar.year))
    }

    @Test
    fun tet2027Is06FebDinhMuiUtcPlus7() {
        val lunar = LunarConverter.convertSolar2Lunar(6, 2, 2027)
        assertEquals(1, lunar.day)
        assertEquals(1, lunar.month)
        assertEquals(2027, lunar.year)
        assertFalse(lunar.isLeap)
        assertEquals("Đinh Mùi", LunarConverter.getYearCanChi(lunar.year))
    }

    @Test
    fun solarLunarRoundTripAcross2026And2027() {
        val dates = listOf(
            Triple(1, 1, 2026),
            Triple(16, 2, 2026),
            Triple(17, 2, 2026),
            Triple(30, 4, 2026),
            Triple(2, 9, 2026),
            Triple(25, 9, 2026),
            Triple(5, 2, 2027),
            Triple(6, 2, 2027)
        )
        for ((d, m, y) in dates) {
            val lunar = LunarConverter.convertSolar2Lunar(d, m, y)
            val back = LunarConverter.convertLunar2Solar(lunar.day, lunar.month, lunar.year, lunar.isLeap)
            assertEquals("Round-trip failed for $d/$m/$y", Triple(d, m, y), back)
        }
    }

    @Test
    fun vietnamHolidaysContainsKeyDatesAndGiaoThua() {
        val apr30 = VietnamHolidays.getHolidaysForDate(30, 4, 2026)
        assertTrue(apr30.any { it.isPublicHoliday && it.name.contains("Giải phóng miền Nam") })

        val sep2 = VietnamHolidays.getHolidaysForDate(2, 9, 2026)
        assertTrue(sep2.any { it.isPublicHoliday && it.name.contains("Quốc khánh") })

        // Day before Tết 2026 (16/02/2026) is Giao thừa (29 tháng Chạp, tháng thiếu)
        val giaoThua2026 = VietnamHolidays.getHolidaysForDate(16, 2, 2026)
        assertTrue(giaoThua2026.any { it.name.contains("Giao thừa") })

        // Giỗ Tổ Hùng Vương 2026 (10/3 ÂL)
        val hungVuongSolar = LunarConverter.convertLunar2Solar(10, 3, 2026, false)
        val hungVuong = VietnamHolidays.getHolidaysForDate(
            hungVuongSolar.first, hungVuongSolar.second, hungVuongSolar.third
        )
        assertTrue(hungVuong.any { it.isPublicHoliday && it.name.contains("Giỗ Tổ Hùng Vương") })
    }

    @Test
    fun vietnamLocationFormattingPostMerger() {
        assertEquals(
            "Phường Dương Nỗ, Huế",
            com.xter.fcmxter.weather.VietnamLocationResolver.normalizeDisplayLocation(
                "Phường Dương Nỗ, Tỉnh Thừa Thiên Huế"
            )
        )
        assertEquals(
            "Huế",
            com.xter.fcmxter.weather.VietnamLocationResolver.normalizeDisplayLocation("Thanh pho Hue")
        )
        assertTrue(com.xter.fcmxter.weather.VietnamLocationResolver.isCoarseOrUnaccented("Thanh pho Hue"))
        assertFalse(com.xter.fcmxter.weather.VietnamLocationResolver.isCoarseOrUnaccented("Phường Dương Nỗ, Huế"))
    }

    @Test
    fun celestialTrackerComputesMoonAndEclipseAlerts() {
        val calFull = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            set(2026, java.util.Calendar.MARCH, 3, 18, 33, 0)
        }
        val moon = com.xter.fcmxter.weather.CelestialTracker.computeMoonPhase(calFull.timeInMillis)
        assertTrue(moon.illuminationPercent >= 90)
        assertTrue(moon.phaseNameVi.contains("Trăng tròn"))

        val eclipseToday = com.xter.fcmxter.weather.CelestialTracker.getUpcomingEclipseAlert(calFull.timeInMillis)
        assertEquals(0L, eclipseToday?.daysAway)
        assertTrue(eclipseToday?.badgeText?.contains("Nguyệt thực toàn phần") == true)

        val calBefore = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            set(2026, java.util.Calendar.FEBRUARY, 28, 12, 0, 0)
        }
        val upcoming = com.xter.fcmxter.weather.CelestialTracker.getUpcomingEclipseAlert(calBefore.timeInMillis)
        assertEquals(3L, upcoming?.daysAway)
    }

    @Test
    fun globalGeocoderKeywordsAndFlags() {
        assertTrue(com.xter.fcmxter.weather.GlobalGeocoder.hasVietnamAdminKeyword("Phường Dương Nỗ"))
        assertTrue(com.xter.fcmxter.weather.GlobalGeocoder.hasVietnamAdminKeyword("xa phu my"))
        assertFalse(com.xter.fcmxter.weather.GlobalGeocoder.hasVietnamAdminKeyword("Tokyo"))
        assertEquals("🇯🇵", com.xter.fcmxter.weather.GlobalGeocoder.countryCodeToFlag("jp"))
        assertEquals("🇻🇳", com.xter.fcmxter.weather.GlobalGeocoder.countryCodeToFlag("VN"))
        assertEquals("", com.xter.fcmxter.weather.GlobalGeocoder.countryCodeToFlag("X"))
    }

    @Test
    fun moonArcStatusAndEightWidgetPresets() {
        val fullMoonCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            set(2026, java.util.Calendar.MARCH, 3, 21, 0, 0)
        }
        val moon = com.xter.fcmxter.weather.CelestialTracker.computeMoonPhase(fullMoonCal.timeInMillis)
        val arc = com.xter.fcmxter.weather.CelestialTracker.computeMoonArcStatus(
            moonPhase = moon,
            timezoneId = "Asia/Ho_Chi_Minh",
            nowMillis = fullMoonCal.timeInMillis
        )
        assertTrue(arc.isVisible)
        assertTrue(arc.altitudeDeg > 0)
        assertTrue(arc.moonriseText.contains(":"))
        assertTrue(arc.moonsetText.contains(":"))

        val solarEclipseCal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh")).apply {
            set(2027, java.util.Calendar.AUGUST, 2, 17, 0, 0)
        }
        val eclipseFrac = com.xter.fcmxter.weather.CelestialTracker.getActiveSolarEclipseProgress(solarEclipseCal.timeInMillis)
        assertTrue(eclipseFrac > 0.3f)

        assertEquals(8, com.xter.fcmxter.weather.WidgetStylePreset.entries.size)
        assertEquals(
            com.xter.fcmxter.weather.WidgetStylePreset.DYNAMIC_WEATHER,
            com.xter.fcmxter.weather.WidgetStylePreset.fromId("dynamic_weather")
        )
        assertEquals(
            com.xter.fcmxter.weather.WidgetStylePreset.CYBER_NEON,
            com.xter.fcmxter.weather.WidgetStylePreset.fromId("cyber_neon")
        )
    }
}

