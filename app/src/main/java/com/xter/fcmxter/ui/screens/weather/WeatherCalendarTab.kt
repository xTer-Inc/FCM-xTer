package com.xter.fcmxter.ui.screens.weather

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.calendar.LunarConverter
import com.xter.fcmxter.calendar.PersonalEvent
import com.xter.fcmxter.calendar.PersonalEventsRepository
import com.xter.fcmxter.calendar.VietnamHolidays
import com.xter.fcmxter.ui.components.LiquidGlassButton
import java.util.Calendar

private val HolidayDotRed = Color(0xFFEF4444)
private val PersonalDotBlue = Color(0xFF3B82F6)

/**
 * Tab 4 — Lịch:
 * - Modern horizontal swipe monthly calendar (`CalendarMonthPager`) with Solar + VN Lunar dates & Can Chi
 * - Rich Day Detail Card (Can Chi, Tiết khí, Vietnam holidays, Personal events)
 * - Chronological "Lịch của tôi" event cards with countdown badges, recurrence & reminder chips
 * - Quick Solar <-> Lunar Converter powered by the 3-column scroll-wheel date picker
 */
@Composable
fun WeatherCalendarTab(
    events: List<PersonalEvent>,
    isEmbeddedTab: Boolean = false,
    onSaveEvent: (PersonalEvent) -> Unit,
    onDeleteEvent: (String) -> Unit
) {
    val colors = rememberWeatherColors()
    val today = remember { PersonalEventsRepository.todayTriple() }
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isEmbeddedTab) 116.dp + navBottom else 36.dp

    var selectedDate by remember { mutableStateOf(today) }

    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<PersonalEvent?>(null) }

    // Quick converter state
    var convIsLunar by remember { mutableStateOf(false) }
    var convDay by remember { mutableIntStateOf(today.first) }
    var convMonth by remember { mutableIntStateOf(today.second) }
    var convYear by remember { mutableIntStateOf(today.third) }
    var convLeap by remember { mutableStateOf(false) }

    val safeConvDay = remember(convDay, convMonth, convYear, convIsLunar, convLeap) {
        CalendarWheelMath.clampDay(convDay, convYear, convMonth, convIsLunar, convLeap)
    }

    val selectedLunar = remember(selectedDate) {
        LunarConverter.convertSolar2Lunar(selectedDate.first, selectedDate.second, selectedDate.third)
    }
    val selectedWeekdayName = remember(selectedDate) {
        val cal = Calendar.getInstance().apply {
            set(selectedDate.third, selectedDate.second - 1, selectedDate.first, 12, 0, 0)
        }
        when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Thứ Hai"
            Calendar.TUESDAY -> "Thứ Ba"
            Calendar.WEDNESDAY -> "Thứ Tư"
            Calendar.THURSDAY -> "Thứ Năm"
            Calendar.FRIDAY -> "Thứ Sáu"
            Calendar.SATURDAY -> "Thứ Bảy"
            else -> "Chủ Nhật"
        }
    }
    val selectedHolidays = remember(selectedDate, selectedLunar) {
        VietnamHolidays.getHolidaysForDate(selectedDate.first, selectedDate.second, selectedDate.third, selectedLunar)
    }
    val selectedPersonalEvents = remember(selectedDate, selectedLunar, events) {
        events.filter { it.matchesSolarDate(selectedDate.first, selectedDate.second, selectedDate.third, selectedLunar) }
    }
    val sortedEvents = remember(events, today) {
        PersonalEventsRepository.sortByCountdown(events, today)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_calendar_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Horizontal Swipe Monthly Calendar Grid
        item(key = "cal_grid") {
            CalendarMonthPager(
                today = today,
                selectedDate = selectedDate,
                events = events,
                onSelectDate = { selectedDate = it }
            )
        }

        // 2. Day Detail Card
        item(key = "cal_day_detail") {
            val dStr = selectedDate.first.toString().padStart(2, '0')
            val mStr = selectedDate.second.toString().padStart(2, '0')
            val yStr = selectedDate.third
            val dayCanChi = LunarConverter.getDayCanChi(selectedLunar.jd)
            val monthCanChi = LunarConverter.getMonthCanChi(selectedLunar.month, selectedLunar.year)
            val yearCanChi = LunarConverter.getYearCanChi(selectedLunar.year)
            val tietKhi = LunarConverter.getTietKhi(selectedLunar.jd)

            WeatherSectionCard(
                title = "$selectedWeekdayName, $dStr/$mStr/$yStr",
                subtitle = "Âm lịch: ${selectedLunar.day}/${selectedLunar.month}${if (selectedLunar.isLeap) " nhuận" else ""}/${selectedLunar.year} (${selectedLunar.monthLengthLabel})"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InfoPill("Ngày", dayCanChi, Modifier.weight(1f))
                    InfoPill("Tháng", monthCanChi, Modifier.weight(1f))
                    InfoPill("Năm", yearCanChi, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tiết khí: $tietKhi",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent
                    )
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PersonalDotBlue.copy(alpha = 0.14f))
                            .border(1.dp, PersonalDotBlue.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .clickable {
                                editingEvent = null
                                showEventDialog = true
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Thêm vào ngày này",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PersonalDotBlue
                        )
                    }
                }

                if (selectedHolidays.isNotEmpty()) {
                    HorizontalDivider(color = colors.divider)
                    selectedHolidays.forEach { h ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (h.isMajorDotHoliday) HolidayDotRed else colors.accent)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = h.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.primaryText
                                )
                                if (h.note.isNotBlank()) {
                                    Text(
                                        text = if (h.isPublicHoliday) "${h.note} • Được nghỉ" else h.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedPersonalEvents.isNotEmpty()) {
                    HorizontalDivider(color = colors.divider)
                    selectedPersonalEvents.forEach { ev ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(PersonalDotBlue)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ev.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.primaryText
                                )
                                Text(
                                    text = buildString {
                                        append(ev.formatDisplayDate())
                                        if (ev.note.isNotBlank()) append(" • ${ev.note}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText
                                )
                            }
                        }
                    }
                }

                if (selectedHolidays.isEmpty() && selectedPersonalEvents.isEmpty()) {
                    Text(
                        text = "Không có ngày lễ hoặc sự kiện cá nhân trong ngày này.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedText
                    )
                }
            }
        }

        // 3. Lịch của tôi (Chronological Personal Events & Countdown Manager)
        item(key = "cal_my_events") {
            WeatherSectionCard(
                title = "Lịch của tôi",
                subtitle = "Sự kiện Dương/Âm lịch cá nhân & đếm ngược theo thứ tự thời gian"
            ) {
                LiquidGlassButton(
                    text = "+ Thêm sự kiện",
                    onClick = {
                        editingEvent = null
                        showEventDialog = true
                    },
                    leadingIcon = Icons.Rounded.Add,
                    tintColor = PersonalDotBlue,
                    cornerRadius = 16.dp,
                    minHeight = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_personal_event_button")
                )

                if (sortedEvents.isEmpty()) {
                    Text(
                        text = "Chưa có sự kiện nào. Nhấn \"+ Thêm sự kiện\" để lưu ngày giỗ, sinh nhật, mùng 1 hoặc ngày kỷ niệm theo Dương/Âm lịch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sortedEvents.forEach { ev ->
                            val badge = ev.formatCountdownBadge(today)
                            val daysLeft = ev.countdownDays(today) ?: -1L
                            val badgeColor = when {
                                daysLeft == 0L -> colors.danger
                                daysLeft == 1L -> colors.warning
                                daysLeft > 1L -> colors.accentAlt
                                else -> colors.mutedText
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.pillBg)
                                    .border(1.dp, colors.chipBorder, RoundedCornerShape(16.dp))
                                    .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (ev.isLunar) colors.accent else PersonalDotBlue)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ev.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ev.formatDisplayDate(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (ev.note.isNotBlank() || ev.reminderEnabled) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            if (ev.reminderEnabled) {
                                                Icon(
                                                    imageVector = Icons.Rounded.NotificationsActive,
                                                    contentDescription = "Nhắc thông báo",
                                                    tint = colors.accent,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = "${ev.reminderHour.toString().padStart(2, '0')}:${ev.reminderMinute.toString().padStart(2, '0')}",
                                                    fontSize = 10.sp,
                                                    color = colors.accent
                                                )
                                            }
                                            if (ev.note.isNotBlank()) {
                                                Text(
                                                    text = if (ev.reminderEnabled) "• ${ev.note}" else ev.note,
                                                    fontSize = 10.5.sp,
                                                    color = colors.mutedText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(badgeColor.copy(alpha = 0.16f))
                                        .border(1.dp, badgeColor.copy(alpha = 0.50f), RoundedCornerShape(10.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = badge,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeColor
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingEvent = ev
                                        showEventDialog = true
                                    }
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Sửa sự kiện", tint = colors.accent, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteEvent(ev.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Xóa sự kiện", tint = colors.danger, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Quick Solar <-> Lunar Converter with 3-Column Scroll-Wheel Picker
        item(key = "cal_converter") {
            val convOutput = remember(convIsLunar, safeConvDay, convMonth, convYear, convLeap) {
                if (!convIsLunar) {
                    val l = LunarConverter.convertSolar2Lunar(safeConvDay, convMonth, convYear)
                    "Âm lịch: ${l.day}/${l.month}${if (l.isLeap) " nhuận" else ""}/${l.year} (${l.monthLengthLabel})\n" +
                        "Can Chi: Ngày ${LunarConverter.getDayCanChi(l.jd)} • Tháng ${LunarConverter.getMonthCanChi(l.month, l.year)} • Năm ${LunarConverter.getYearCanChi(l.year)}\n" +
                        "Tiết khí: ${LunarConverter.getTietKhi(l.jd)}"
                } else {
                    val s = LunarConverter.convertLunar2Solar(safeConvDay, convMonth, convYear, convLeap)
                    if (s.third == 0) {
                        "Không có tháng $convMonth nhuận trong năm $convYear Âm lịch."
                    } else {
                        val jd = LunarConverter.jdFromDate(s.first, s.second, s.third)
                        "Dương lịch: ${s.first.toString().padStart(2, '0')}/${s.second.toString().padStart(2, '0')}/${s.third}\n" +
                            "Can Chi: Ngày ${LunarConverter.getDayCanChi(jd)} • Tháng ${LunarConverter.getMonthCanChi(convMonth, convYear)} • Năm ${LunarConverter.getYearCanChi(convYear)}\n" +
                            "Tiết khí: ${LunarConverter.getTietKhi(jd)}"
                    }
                }
            }
            WeatherSectionCard(
                title = "Chuyển đổi Dương ↔ Âm nhanh",
                subtitle = "Cuộn chọn Ngày / Tháng / Năm theo thuật toán thiên văn VN (UTC+7)"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(false to "Dương → Âm", true to "Âm → Dương").forEach { (lunarMode, label) ->
                        val selected = convIsLunar == lunarMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) colors.selectedChipBg else colors.chipBg)
                                .border(
                                    1.dp,
                                    if (selected) colors.selectedChipBorder else colors.chipBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    if (convIsLunar != lunarMode) {
                                        if (lunarMode) {
                                            val l = LunarConverter.convertSolar2Lunar(safeConvDay, convMonth, convYear)
                                            convDay = l.day
                                            convMonth = l.month
                                            convYear = l.year.coerceIn(CalendarWheelMath.MIN_YEAR, CalendarWheelMath.MAX_YEAR)
                                            convLeap = l.isLeap
                                        } else {
                                            val s = LunarConverter.convertLunar2Solar(safeConvDay, convMonth, convYear, convLeap)
                                            if (s.third != 0) {
                                                convDay = s.first
                                                convMonth = s.second
                                                convYear = s.third.coerceIn(CalendarWheelMath.MIN_YEAR, CalendarWheelMath.MAX_YEAR)
                                            }
                                            convLeap = false
                                        }
                                        convIsLunar = lunarMode
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.accent else colors.primaryText
                            )
                        }
                    }
                }

                CalendarWheelDatePicker(
                    day = safeConvDay,
                    month = convMonth,
                    year = convYear,
                    isLunar = convIsLunar,
                    isLeapMonth = convLeap,
                    onDateChanged = { d, m, y ->
                        convDay = d
                        convMonth = m
                        convYear = y
                    },
                    surfaceColor = colors.pillBg,
                    borderColor = colors.chipBorder,
                    textColor = colors.primaryText,
                    mutedTextColor = colors.mutedText,
                    accentColor = colors.accent
                )

                if (convIsLunar) {
                    val leapMonth = remember(convYear) { LunarConverter.getLeapMonthOfYear(convYear) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { convLeap = !convLeap },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = convLeap, onCheckedChange = { convLeap = it })
                            Text(
                                text = "Tháng nhuận",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.primaryText
                            )
                        }
                        if (leapMonth != null) {
                            Text(
                                text = "Năm $convYear nhuận T.$leapMonth",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.selectedChipBg.copy(alpha = 0.55f))
                        .border(1.dp, colors.selectedChipBorder.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = convOutput,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primaryText,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }

    if (showEventDialog) {
        PersonalEventDialog(
            initialEvent = editingEvent,
            defaultSolarDate = selectedDate,
            onSave = { ev ->
                onSaveEvent(ev)
                showEventDialog = false
                editingEvent = null
            },
            onDismiss = {
                showEventDialog = false
                editingEvent = null
            }
        )
    }
}

@Composable
private fun InfoPill(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = rememberWeatherColors()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.pillBg)
            .border(1.dp, colors.chipBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, fontSize = 10.sp, color = colors.mutedText)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = colors.primaryText,
            maxLines = 1
        )
    }
}
