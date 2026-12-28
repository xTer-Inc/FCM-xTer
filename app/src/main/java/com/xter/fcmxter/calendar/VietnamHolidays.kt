package com.xter.fcmxter.calendar

import java.util.Calendar

enum class HolidayCategory {
    PUBLIC_HOLIDAY,
    TRADITIONAL_SOLAR,
    TRADITIONAL_LUNAR,
    FLOATING_OBSERVANCE,
    LUNAR_OBSERVANCE
}

data class VietnamHoliday(
    val name: String,
    val isPublicHoliday: Boolean,
    val category: HolidayCategory,
    val note: String = ""
) {
    /**
     * Major holidays show a bold red dot indicator (#EF4444) on calendar cells;
     * subtle Mùng 1 / Rằm observances are listed in day details without crowding every month.
     */
    val isMajorDotHoliday: Boolean
        get() = category != HolidayCategory.LUNAR_OBSERVANCE
}

/**
 * Complete offline Vietnamese holidays, traditional festivals, floating observances,
 * and lunar Mùng 1 / Rằm database. Uses [LunarConverter] (UTC+7) dynamically.
 */
object VietnamHolidays {

    private data class FixedRule(
        val day: Int,
        val month: Int,
        val name: String,
        val isPublicHoliday: Boolean = false,
        val note: String = ""
    )

    private val FIXED_SOLAR_HOLIDAYS = listOf(
        FixedRule(1, 1, "Tết Dương lịch", isPublicHoliday = true, note = "Nghỉ lễ chính thức"),
        FixedRule(3, 2, "Ngày thành lập Đảng Cộng sản Việt Nam"),
        FixedRule(14, 2, "Lễ Tình nhân (Valentine)"),
        FixedRule(27, 2, "Ngày Thầy thuốc Việt Nam"),
        FixedRule(8, 3, "Ngày Quốc tế Phụ nữ"),
        FixedRule(26, 3, "Ngày thành lập Đoàn TNCS Hồ Chí Minh"),
        FixedRule(30, 4, "Ngày Giải phóng miền Nam, thống nhất đất nước", isPublicHoliday = true, note = "Nghỉ lễ chính thức"),
        FixedRule(1, 5, "Ngày Quốc tế Lao động", isPublicHoliday = true, note = "Nghỉ lễ chính thức"),
        FixedRule(7, 5, "Ngày Chiến thắng Điện Biên Phủ"),
        FixedRule(19, 5, "Ngày sinh Chủ tịch Hồ Chí Minh"),
        FixedRule(1, 6, "Ngày Quốc tế Thiếu nhi"),
        FixedRule(21, 6, "Ngày Báo chí Cách mạng Việt Nam"),
        FixedRule(28, 6, "Ngày Gia đình Việt Nam"),
        FixedRule(27, 7, "Ngày Thương binh - Liệt sĩ"),
        FixedRule(19, 8, "Cách mạng Tháng Tám thành công"),
        FixedRule(2, 9, "Ngày Quốc khánh Việt Nam", isPublicHoliday = true, note = "Nghỉ lễ chính thức"),
        FixedRule(10, 10, "Ngày Giải phóng Thủ đô"),
        FixedRule(13, 10, "Ngày Doanh nhân Việt Nam"),
        FixedRule(20, 10, "Ngày Phụ nữ Việt Nam"),
        FixedRule(9, 11, "Ngày Pháp luật Việt Nam"),
        FixedRule(20, 11, "Ngày Nhà giáo Việt Nam"),
        FixedRule(22, 12, "Ngày thành lập Quân đội Nhân dân Việt Nam & Ngày hội Quốc phòng toàn dân"),
        FixedRule(24, 12, "Đêm Giáng sinh"),
        FixedRule(25, 12, "Lễ Giáng sinh (Noel)"),
        FixedRule(31, 12, "Giao thừa Dương lịch")
    )

    private val FIXED_LUNAR_HOLIDAYS = listOf(
        FixedRule(1, 1, "Mùng 1 Tết Nguyên Đán", isPublicHoliday = true, note = "Nghỉ lễ Tết cổ truyền"),
        FixedRule(2, 1, "Mùng 2 Tết Nguyên Đán", isPublicHoliday = true, note = "Nghỉ lễ Tết cổ truyền"),
        FixedRule(3, 1, "Mùng 3 Tết Nguyên Đán", isPublicHoliday = true, note = "Nghỉ lễ Tết cổ truyền"),
        FixedRule(15, 1, "Tết Nguyên Tiêu (Rằm tháng Giêng)"),
        FixedRule(3, 3, "Tết Hàn Thực"),
        FixedRule(10, 3, "Giỗ Tổ Hùng Vương", isPublicHoliday = true, note = "Nghỉ lễ chính thức"),
        FixedRule(15, 4, "Lễ Phật Đản"),
        FixedRule(5, 5, "Tết Đoan Ngọ"),
        FixedRule(15, 7, "Lễ Vu Lan (Rằm tháng Bảy)"),
        FixedRule(15, 8, "Tết Trung Thu"),
        FixedRule(9, 9, "Tết Trùng Cửu"),
        FixedRule(10, 10, "Tết Trùng Thập (Tết Cơm mới)"),
        FixedRule(23, 12, "Lễ tiễn ông Công ông Táo về trời")
    )

    fun getHolidaysForDate(
        dd: Int,
        mm: Int,
        yy: Int,
        lunar: LunarDate = LunarConverter.convertSolar2Lunar(dd, mm, yy)
    ): List<VietnamHoliday> {
        val result = ArrayList<VietnamHoliday>(3)

        // 1. Fixed Solar Holidays
        for (rule in FIXED_SOLAR_HOLIDAYS) {
            if (rule.day == dd && rule.month == mm) {
                result.add(
                    VietnamHoliday(
                        name = rule.name,
                        isPublicHoliday = rule.isPublicHoliday,
                        category = if (rule.isPublicHoliday) HolidayCategory.PUBLIC_HOLIDAY else HolidayCategory.TRADITIONAL_SOLAR,
                        note = rule.note
                    )
                )
            }
        }

        // 2. Floating Solar Observances (Mother's Day = 2nd Sunday of May, Father's Day = 3rd Sunday of June)
        if (isNthWeekdayOfMonth(yy, mm, dd, Calendar.SUNDAY, 2) && mm == 5) {
            result.add(
                VietnamHoliday(
                    name = "Ngày của Mẹ (Mother's Day)",
                    isPublicHoliday = false,
                    category = HolidayCategory.FLOATING_OBSERVANCE
                )
            )
        }
        if (isNthWeekdayOfMonth(yy, mm, dd, Calendar.SUNDAY, 3) && mm == 6) {
            result.add(
                VietnamHoliday(
                    name = "Ngày của Cha (Father's Day)",
                    isPublicHoliday = false,
                    category = HolidayCategory.FLOATING_OBSERVANCE
                )
            )
        }

        // 3. Dynamic Giao thừa Tết Nguyên Đán (29 or 30 tháng Chạp — last day of lunar year)
        if (!lunar.isLeap && lunar.month == 12 && lunar.day == lunar.monthDays) {
            result.add(
                VietnamHoliday(
                    name = "Giao thừa Tết Nguyên Đán",
                    isPublicHoliday = true,
                    category = HolidayCategory.PUBLIC_HOLIDAY,
                    note = "${lunar.day} tháng Chạp (${lunar.monthLengthLabel})"
                )
            )
        }

        // 4. Fixed Lunar Holidays (only on non-leap months)
        if (!lunar.isLeap) {
            for (rule in FIXED_LUNAR_HOLIDAYS) {
                if (rule.day == lunar.day && rule.month == lunar.month) {
                    result.add(
                        VietnamHoliday(
                            name = rule.name,
                            isPublicHoliday = rule.isPublicHoliday,
                            category = if (rule.isPublicHoliday) HolidayCategory.PUBLIC_HOLIDAY else HolidayCategory.TRADITIONAL_LUNAR,
                            note = rule.note.ifBlank { "${lunar.day}/${lunar.month} ÂL" }
                        )
                    )
                }
            }
        }

        // 5. Subtle Mùng 1 & Rằm lunar observances
        val hasSameDayMajor = result.any { it.category == HolidayCategory.TRADITIONAL_LUNAR || it.category == HolidayCategory.PUBLIC_HOLIDAY }
        if (!hasSameDayMajor) {
            if (lunar.day == 1) {
                result.add(
                    VietnamHoliday(
                        name = "Mùng 1 tháng ${lunar.month}${if (lunar.isLeap) " nhuận" else ""} ÂL",
                        isPublicHoliday = false,
                        category = HolidayCategory.LUNAR_OBSERVANCE
                    )
                )
            } else if (lunar.day == 15) {
                result.add(
                    VietnamHoliday(
                        name = "Rằm tháng ${lunar.month}${if (lunar.isLeap) " nhuận" else ""} ÂL",
                        isPublicHoliday = false,
                        category = HolidayCategory.LUNAR_OBSERVANCE
                    )
                )
            }
        }

        return result
    }

    fun hasMajorHoliday(
        dd: Int,
        mm: Int,
        yy: Int,
        lunar: LunarDate = LunarConverter.convertSolar2Lunar(dd, mm, yy)
    ): Boolean = getHolidaysForDate(dd, mm, yy, lunar).any { it.isMajorDotHoliday }

    private fun isNthWeekdayOfMonth(
        year: Int,
        month: Int,
        day: Int,
        targetDayOfWeek: Int,
        occurrence: Int
    ): Boolean {
        val cal = Calendar.getInstance().apply {
            set(year, month - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.get(Calendar.DAY_OF_WEEK) != targetDayOfWeek) return false
        return ((day - 1) / 7) + 1 == occurrence
    }
}
