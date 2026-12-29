package com.xter.fcmxter.ui.screens.weather

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.unit.dp
import com.xter.fcmxter.calendar.LunarConverter
import com.xter.fcmxter.calendar.PersonalEvent
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.ui.components.LiquidGlassModalCard
import com.xter.fcmxter.ui.components.LiquidGlassModalDialog
import com.xter.fcmxter.ui.components.LiquidModalDefaults
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import java.util.UUID

/**
 * High-contrast Liquid Glass modal for adding or editing a personal event in "Lịch của tôi".
 * Features a 2-part segmented toggle ("Dương lịch" / "Âm lịch"), 3-column scroll-wheel
 * date picker (`Ngày | Tháng | Năm`), Leap Month selector, Repeat Yearly & Reminder toggles,
 * live Solar<->Lunar preview, and Xác nhận / Hủy actions.
 */
@Composable
fun PersonalEventDialog(
    initialEvent: PersonalEvent?,
    defaultSolarDate: Triple<Int, Int, Int>,
    onSave: (PersonalEvent) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val isDark = palette.isDark
    val titleColor = LiquidModalDefaults.titleColor(isDark)
    val subtitleColor = LiquidModalDefaults.subtitleColor(isDark)
    val accentColor = LiquidModalDefaults.selectedAccentColor(isDark)
    val itemBg = LiquidModalDefaults.itemSurfaceColor(isDark)
    val innerBorder = LiquidModalDefaults.innerBorderColor(isDark)
    val itemText = LiquidModalDefaults.itemTextColor(isDark)

    var title by remember { mutableStateOf(initialEvent?.title.orEmpty()) }
    var note by remember { mutableStateOf(initialEvent?.note.orEmpty()) }
    var isLunar by remember { mutableStateOf(initialEvent?.isLunar ?: false) }
    var isLeap by remember { mutableStateOf(initialEvent?.isLeap ?: false) }
    var repeatYearly by remember { mutableStateOf(initialEvent?.repeatYearly ?: true) }
    var reminderEnabled by remember { mutableStateOf(initialEvent?.reminderEnabled ?: true) }

    var day by remember { mutableIntStateOf(initialEvent?.day ?: defaultSolarDate.first) }
    var month by remember { mutableIntStateOf(initialEvent?.month ?: defaultSolarDate.second) }
    var year by remember { mutableIntStateOf(initialEvent?.year ?: defaultSolarDate.third) }

    val safeDay = remember(day, month, year, isLunar, isLeap) {
        CalendarWheelMath.clampDay(day, year, month, isLunar, isLeap)
    }

    val leapMonthOfYear = remember(isLunar, year) {
        if (isLunar) LunarConverter.getLeapMonthOfYear(year) else null
    }

    val oppositePreview = remember(isLunar, safeDay, month, year, isLeap) {
        if (isLunar) {
            val solar = LunarConverter.convertLunar2Solar(safeDay, month, year, isLeap)
            if (solar.third == 0) {
                "Tháng $month nhuận không tồn tại trong năm $year"
            } else {
                "Dương lịch tương ứng: ${solar.first.toString().padStart(2, '0')}/${solar.second.toString().padStart(2, '0')}/${solar.third}"
            }
        } else {
            val lunar = LunarConverter.convertSolar2Lunar(safeDay, month, year)
            "Âm lịch tương ứng: ${lunar.day}/${lunar.month}${if (lunar.isLeap) " nhuận" else ""}/${lunar.year} (${LunarConverter.getYearCanChi(lunar.year)})"
        }
    }

    LiquidGlassModalDialog(onDismissRequest = onDismiss) {
        LiquidGlassModalCard(
            cornerRadius = 24.dp,
            borderWidth = 1.dp,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp)
                .testTag("personal_event_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (initialEvent == null) "Thêm sự kiện" else "Chỉnh sửa sự kiện",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = titleColor
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = subtitleColor)
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tên sự kiện (VD: Sinh nhật, Ngày giỗ…)") },
                    singleLine = true,
                    colors = LiquidModalDefaults.textFieldColors(palette),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_title_input")
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Ghi chú (không bắt buộc)") },
                    singleLine = true,
                    colors = LiquidModalDefaults.textFieldColors(palette),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                // 2-part Segmented Toggle: Dương lịch vs Âm lịch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(itemBg)
                        .border(1.dp, innerBorder, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(false to "Dương lịch", true to "Âm lịch").forEach { (lunarMode, label) ->
                        val selected = isLunar == lunarMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    if (selected) accentColor.copy(alpha = 0.25f) else Color.Transparent
                                )
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) accentColor.copy(alpha = 0.85f) else Color.Transparent,
                                    shape = RoundedCornerShape(11.dp)
                                )
                                .clickable {
                                    if (isLunar != lunarMode) {
                                        if (lunarMode) {
                                            val l = LunarConverter.convertSolar2Lunar(safeDay, month, year)
                                            day = l.day
                                            month = l.month
                                            year = l.year.coerceIn(CalendarWheelMath.MIN_YEAR, CalendarWheelMath.MAX_YEAR)
                                            isLeap = l.isLeap
                                        } else {
                                            val s = LunarConverter.convertLunar2Solar(safeDay, month, year, isLeap)
                                            if (s.third != 0) {
                                                day = s.first
                                                month = s.second
                                                year = s.third.coerceIn(CalendarWheelMath.MIN_YEAR, CalendarWheelMath.MAX_YEAR)
                                            }
                                            isLeap = false
                                        }
                                        isLunar = lunarMode
                                    }
                                }
                                .testTag(if (lunarMode) "event_toggle_lunar" else "event_toggle_solar"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) accentColor else itemText
                            )
                        }
                    }
                }

                // 3-Column Scroll-Wheel Date Picker (Ngày / Tháng / Năm)
                CalendarWheelDatePicker(
                    day = safeDay,
                    month = month,
                    year = year,
                    isLunar = isLunar,
                    isLeapMonth = isLeap,
                    onDateChanged = { newDay, newMonth, newYear ->
                        day = newDay
                        month = newMonth
                        year = newYear
                    },
                    surfaceColor = itemBg,
                    borderColor = innerBorder,
                    textColor = itemText,
                    mutedTextColor = subtitleColor,
                    accentColor = accentColor
                )

                if (isLunar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { isLeap = !isLeap }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = isLeap, onCheckedChange = { isLeap = it })
                            Text(
                                text = "Tháng nhuận",
                                style = MaterialTheme.typography.bodyMedium,
                                color = itemText
                            )
                        }
                        if (leapMonthOfYear != null) {
                            Text(
                                text = "Năm $year nhuận T.$leapMonthOfYear",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor
                            )
                        }
                    }
                }

                // Live Opposite Calendar Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.14f))
                        .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = oppositePreview,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accentColor
                    )
                }

                // Repeat yearly & Reminder switches
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { repeatYearly = !repeatYearly },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Lặp lại hàng năm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = itemText
                    )
                    Switch(checked = repeatYearly, onCheckedChange = { repeatYearly = it })
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { reminderEnabled = !reminderEnabled },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Nhắc thông báo lúc 08:00",
                        style = MaterialTheme.typography.bodyMedium,
                        color = itemText
                    )
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassButton(
                        text = "Hủy",
                        onClick = onDismiss,
                        tintColor = subtitleColor,
                        cornerRadius = 14.dp,
                        minHeight = 48.dp,
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassButton(
                        text = "Xác nhận",
                        onClick = {
                            val cleanTitle = title.trim().ifBlank { "Sự kiện mới" }
                            onSave(
                                PersonalEvent(
                                    id = initialEvent?.id ?: UUID.randomUUID().toString(),
                                    title = cleanTitle,
                                    note = note.trim(),
                                    isLunar = isLunar,
                                    day = safeDay,
                                    month = month,
                                    year = year,
                                    isLeap = if (isLunar) isLeap else false,
                                    repeatYearly = repeatYearly,
                                    reminderEnabled = reminderEnabled
                                )
                            )
                        },
                        tintColor = accentColor,
                        cornerRadius = 14.dp,
                        minHeight = 48.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("event_confirm_button")
                    )
                }
            }
        }
    }
}
