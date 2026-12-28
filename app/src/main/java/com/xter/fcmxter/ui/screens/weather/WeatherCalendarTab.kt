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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.calendar.LunarConverter
import com.xter.fcmxter.calendar.PersonalEvent
import com.xter.fcmxter.calendar.PersonalEventsRepository
import com.xter.fcmxter.calendar.VietnamHolidays
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import java.util.Calendar

private val HolidayDotRed = Color(0xFFEF4444)
private val PersonalDotBlue = Color(0xFF3B82F6)

/**
 * Tab 4 — Lịch: Monthly Solar/Lunar grid with RED (#EF4444) holiday dot & BLUE (#3B82F6)
 * personal event dot directly under each day cell, Day Detail Card (Can Chi, Tiết khí,
 * tháng đủ/thiếu), Quick Solar<->Lunar Converter, and "Lịch của tôi" countdown manager.
 */
@Composable
fun WeatherCalendarTab(
    events: List<PersonalEvent>,
    onSaveEvent: (PersonalEvent) -> Unit,
    onDeleteEvent: (String) -> Unit
) {
    val palette = LocalLiquidPalette.current
    val today = remember { PersonalEventsRepository.todayTriple() }

    var displayMonth by remember { mutableIntStateOf(today.second) }
    var displayYear by remember { mutableIntStateOf(today.third) }
    var selectedDate by remember { mutableStateOf(today) }

    var showEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<PersonalEvent?>(null) }

    // Quick converter state
    var convIsLunar by remember { mutableStateOf(false) }
    var convDay by remember { mutableIntStateOf(today.first) }
    var convMonth by remember { mutableIntStateOf(today.second) }
    var convYear by remember { mutableIntStateOf(today.third) }
    var convLeap by remember { mutableStateOf(false) }

    val selectedLunar = remember(selectedDate) {
        LunarConverter.convertSolar2Lunar(selectedDate.first, selectedDate.second, selectedDate.third)
    }
    val selectedHolidays = remember(selectedDate, selectedLunar) {
        VietnamHolidays.getHolidaysForDate(selectedDate.first, selectedDate.second, selectedDate.third, selectedLunar)
    }
    val selectedPersonalEvents = remember(selectedDate, selectedLunar, events) {
        events.filter { it.matchesSolarDate(selectedDate.first, selectedDate.second, selectedDate.third, selectedLunar) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_calendar_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Monthly Calendar Grid
        item(key = "cal_grid") {
            WeatherSectionCard(
                title = "Tháng $displayMonth / $displayYear",
                subtitle = "Chấm đỏ: Ngày lễ VN • Chấm xanh: Lịch của tôi"
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (displayMonth == 1) {
                            displayMonth = 12
                            displayYear -= 1
                        } else {
                            displayMonth -= 1
                        }
                    }) {
                        Icon(
                            Icons.Rounded.ChevronLeft,
                            contentDescription = "Tháng trước",
                            tint = palette.accentCyan
                        )
                    }

                    LiquidGlassButton(
                        text = "Hôm nay",
                        onClick = {
                            displayMonth = today.second
                            displayYear = today.third
                            selectedDate = today
                        },
                        tintColor = palette.accentCyan,
                        cornerRadius = 14.dp,
                        minHeight = 40.dp
                    )

                    IconButton(onClick = {
                        if (displayMonth == 12) {
                            displayMonth = 1
                            displayYear += 1
                        } else {
                            displayMonth += 1
                        }
                    }) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = "Tháng sau",
                            tint = palette.accentCyan
                        )
                    }
                }

                // Weekday Header (T2 .. CN)
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").forEachIndexed { idx, wd ->
                        Text(
                            text = wd,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (idx == 6) HolidayDotRed else palette.subtleText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val firstCal = Calendar.getInstance().apply {
                    set(displayYear, displayMonth - 1, 1, 12, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val daysInMonth = firstCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val firstDow = firstCal.get(Calendar.DAY_OF_WEEK)
                val leadingBlanks = if (firstDow == Calendar.SUNDAY) 6 else firstDow - Calendar.MONDAY
                val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (row in 0 until (totalCells / 7)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            for (col in 0 until 7) {
                                val cellIndex = row * 7 + col
                                val dayNum = cellIndex - leadingBlanks + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(modifier = Modifier.weight(1f).height(52.dp))
                                } else {
                                    val lunar = remember(displayYear, displayMonth, dayNum) {
                                        LunarConverter.convertSolar2Lunar(dayNum, displayMonth, displayYear)
                                    }
                                    val hasHolidayDot = remember(displayYear, displayMonth, dayNum, lunar) {
                                        VietnamHolidays.hasMajorHoliday(dayNum, displayMonth, displayYear, lunar)
                                    }
                                    val hasPersonalDot = remember(displayYear, displayMonth, dayNum, lunar, events) {
                                        events.any { it.matchesSolarDate(dayNum, displayMonth, displayYear, lunar) }
                                    }
                                    val isToday = dayNum == today.first && displayMonth == today.second && displayYear == today.third
                                    val isSelected = dayNum == selectedDate.first && displayMonth == selectedDate.second && displayYear == selectedDate.third
                                    val isSunday = col == 6

                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 52.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(
                                                when {
                                                    isSelected -> palette.accentCyan.copy(alpha = 0.28f)
                                                    isToday -> palette.accentCyan.copy(alpha = 0.14f)
                                                    else -> Color.Transparent
                                                }
                                            )
                                            .border(
                                                width = if (isSelected || isToday) 1.dp else 0.dp,
                                                color = when {
                                                    isSelected -> palette.accentCyan
                                                    isToday -> palette.accentCyan.copy(alpha = 0.55f)
                                                    else -> Color.Transparent
                                                },
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            .clickable { selectedDate = Triple(dayNum, displayMonth, displayYear) }
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = dayNum.toString(),
                                            fontSize = 14.sp,
                                            fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = when {
                                                hasHolidayDot || isSunday -> HolidayDotRed
                                                else -> MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                        Text(
                                            text = lunar.formatShort(showMonthAlways = lunar.day == 1),
                                            fontSize = 10.sp,
                                            fontWeight = if (lunar.day == 1 || lunar.day == 15) FontWeight.Bold else FontWeight.Normal,
                                            color = if (lunar.day == 1 || lunar.day == 15) palette.accentCyan else palette.subtleText
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            modifier = Modifier.height(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (hasHolidayDot) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(HolidayDotRed)
                                                )
                                            }
                                            if (hasPersonalDot) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(PersonalDotBlue)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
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
                title = "Ngày $dStr/$mStr/$yStr",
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
                Text(
                    text = "Tiết khí: $tietKhi",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.accentCyan
                )

                if (selectedHolidays.isNotEmpty()) {
                    HorizontalDivider(color = palette.glassBorderMid.copy(alpha = 0.25f))
                    selectedHolidays.forEach { h ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(if (h.isMajorDotHoliday) HolidayDotRed else palette.accentCyan)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = h.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (h.note.isNotBlank()) {
                                    Text(
                                        text = if (h.isPublicHoliday) "${h.note} • Được nghỉ" else h.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.subtleText
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedPersonalEvents.isNotEmpty()) {
                    HorizontalDivider(color = palette.glassBorderMid.copy(alpha = 0.25f))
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
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = buildString {
                                        append(ev.formatDisplayDate())
                                        if (ev.note.isNotBlank()) append(" • ${ev.note}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.subtleText
                                )
                            }
                        }
                    }
                }

                if (selectedHolidays.isEmpty() && selectedPersonalEvents.isEmpty()) {
                    Text(
                        text = "Không có ngày lễ hoặc sự kiện cá nhân trong ngày này.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.subtleText
                    )
                }
            }
        }

        // 3. Lịch của tôi (Personal Events & Countdown Manager)
        item(key = "cal_my_events") {
            WeatherSectionCard(
                title = "Lịch của tôi",
                subtitle = "Sự kiện Dương/Âm lịch cá nhân & đếm ngược tự động"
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

                if (events.isEmpty()) {
                    Text(
                        text = "Chưa có sự kiện nào. Nhấn \"+ Thêm sự kiện\" để lưu ngày giỗ, sinh nhật, mùng 1 hoặc ngày kỷ niệm theo Dương/Âm lịch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.subtleText
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        events.forEach { ev ->
                            val badge = ev.formatCountdownBadge(today)
                            val daysLeft = ev.countdownDays(today) ?: -1L
                            val badgeColor = when {
                                daysLeft == 0L -> HolidayDotRed
                                daysLeft == 1L -> palette.statusAmber
                                daysLeft > 1L -> PersonalDotBlue
                                else -> palette.subtleText
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.glassFill)
                                    .border(1.dp, palette.glassBorderMid.copy(alpha = 0.38f), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(PersonalDotBlue)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ev.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = ev.formatDisplayDate(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.subtleText
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(badgeColor.copy(alpha = 0.16f))
                                        .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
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
                                    Icon(Icons.Rounded.Edit, contentDescription = "Sửa", tint = palette.accentCyan, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteEvent(ev.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Xóa", tint = HolidayDotRed, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Quick Solar <-> Lunar Converter
        item(key = "cal_converter") {
            val convOutput = remember(convIsLunar, convDay, convMonth, convYear, convLeap) {
                if (!convIsLunar) {
                    val l = LunarConverter.convertSolar2Lunar(convDay.coerceIn(1, 31), convMonth, convYear)
                    "Âm lịch: ${l.day}/${l.month}${if (l.isLeap) " nhuận" else ""}/${l.year} (${l.monthLengthLabel})\n" +
                        "Can Chi: Ngày ${LunarConverter.getDayCanChi(l.jd)} • Tháng ${LunarConverter.getMonthCanChi(l.month, l.year)} • Năm ${LunarConverter.getYearCanChi(l.year)}\n" +
                        "Tiết khí: ${LunarConverter.getTietKhi(l.jd)}"
                } else {
                    val s = LunarConverter.convertLunar2Solar(convDay.coerceIn(1, 30), convMonth, convYear, convLeap)
                    if (s.third == 0) {
                        "Không có tháng $convMonth nhuận trong năm $convYear Âm lịch."
                    } else {
                        val jd = LunarConverter.jdFromDate(s.first, s.second, s.third)
                        "Dương lịch: ${s.first.toString().padStart(2, '0')}/${s.second.toString().padStart(2, '0')}/${s.third}\n" +
                            "Can Chi: Ngày ${LunarConverter.getDayCanChi(jd)} • Năm ${LunarConverter.getYearCanChi(convYear)}\n" +
                            "Tiết khí: ${LunarConverter.getTietKhi(jd)}"
                    }
                }
            }
            WeatherSectionCard(
                title = "Chuyển đổi Dương ↔ Âm nhanh",
                subtitle = "Thuật toán thiên văn Việt Nam (UTC+7)"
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
                                .defaultMinSize(minHeight = 44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) palette.accentCyan.copy(alpha = 0.24f) else palette.glassFill)
                                .border(
                                    1.dp,
                                    if (selected) palette.accentCyan.copy(alpha = 0.8f) else palette.glassBorderMid.copy(alpha = 0.4f),
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { convIsLunar = lunarMode },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.accentCyan else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ConverterStepper("Ngày", convDay, { convDay = if (convDay <= 1) 30 else convDay - 1 }, { convDay = if (convDay >= 31) 1 else convDay + 1 }, Modifier.weight(1f))
                    ConverterStepper("Tháng", convMonth, { convMonth = if (convMonth <= 1) 12 else convMonth - 1 }, { convMonth = if (convMonth >= 12) 1 else convMonth + 1 }, Modifier.weight(1f))
                    ConverterStepper("Năm", convYear, { convYear = (convYear - 1).coerceAtLeast(1900) }, { convYear = (convYear + 1).coerceAtMost(2100) }, Modifier.weight(1.1f))
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.accentCyan.copy(alpha = 0.12f))
                        .border(1.dp, palette.accentCyan.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = convOutput,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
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
    val palette = LocalLiquidPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.glassFill)
            .border(1.dp, palette.glassBorderMid.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, fontSize = 10.sp, color = palette.subtleText)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun ConverterStepper(
    label: String,
    value: Int,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.glassFill)
            .border(1.dp, palette.glassBorderMid.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 10.sp, color = palette.subtleText)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 30.dp, minHeight = 36.dp)
                    .clickable(onClick = onDec),
                contentAlignment = Alignment.Center
            ) {
                Text("−", fontWeight = FontWeight.Bold, color = palette.accentCyan)
            }
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 30.dp, minHeight = 36.dp)
                    .clickable(onClick = onInc),
                contentAlignment = Alignment.Center
            ) {
                Text("+", fontWeight = FontWeight.Bold, color = palette.accentCyan)
            }
        }
    }
}
