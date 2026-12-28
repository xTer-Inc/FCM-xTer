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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
 * Features a 2-part segmented toggle ("Dương lịch" / "Âm lịch"), Leap Month checkbox,
 * Repeat Yearly toggle, live opposite-calendar preview, and Xác nhận / Hủy actions.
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

    var title by remember { mutableStateOf(initialEvent?.title.orEmpty()) }
    var note by remember { mutableStateOf(initialEvent?.note.orEmpty()) }
    var isLunar by remember { mutableStateOf(initialEvent?.isLunar ?: false) }
    var isLeap by remember { mutableStateOf(initialEvent?.isLeap ?: false) }
    var repeatYearly by remember { mutableStateOf(initialEvent?.repeatYearly ?: true) }
    var reminderEnabled by remember { mutableStateOf(initialEvent?.reminderEnabled ?: true) }

    var day by remember { mutableIntStateOf(initialEvent?.day ?: defaultSolarDate.first) }
    var month by remember { mutableIntStateOf(initialEvent?.month ?: defaultSolarDate.second) }
    var year by remember { mutableIntStateOf(initialEvent?.year ?: defaultSolarDate.third) }

    val maxDay = remember(isLunar, month, year, isLeap) {
        if (isLunar) {
            LunarConverter.getLunarMonthDays(month, year, isLeap).coerceIn(29, 30)
        } else {
            val cal = java.util.Calendar.getInstance()
            cal.set(year, month - 1, 1)
            cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
        }
    }
    val safeDay = day.coerceIn(1, maxDay)

    val oppositePreview = remember(isLunar, safeDay, month, year, isLeap) {
        if (isLunar) {
            val solar = LunarConverter.convertLunar2Solar(safeDay, month, year, isLeap)
            if (solar.third == 0) "Tháng $month nhuận không tồn tại trong năm $year"
            else "Dương lịch tương ứng: ${solar.first.toString().padStart(2, '0')}/${solar.second.toString().padStart(2, '0')}/${solar.third}"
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
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("personal_event_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 620.dp)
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
                        .background(LiquidModalDefaults.itemSurfaceColor(isDark))
                        .border(1.dp, LiquidModalDefaults.innerBorderColor(isDark), RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(false to "Dương lịch", true to "Âm lịch").forEach { (lunarMode, label) ->
                        val selected = isLunar == lunarMode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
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
                                            day = l.day; month = l.month; year = l.year; isLeap = l.isLeap
                                        } else {
                                            val s = LunarConverter.convertLunar2Solar(safeDay, month, year, isLeap)
                                            if (s.third != 0) {
                                                day = s.first; month = s.second; year = s.third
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
                                color = if (selected) accentColor else LiquidModalDefaults.itemTextColor(isDark)
                            )
                        }
                    }
                }

                // Date Stepper Picker (Ngày / Tháng / Năm)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactDateStepper(
                        label = "Ngày",
                        value = safeDay,
                        onDec = { day = if (safeDay <= 1) maxDay else safeDay - 1 },
                        onInc = { day = if (safeDay >= maxDay) 1 else safeDay + 1 },
                        modifier = Modifier.weight(1f)
                    )
                    CompactDateStepper(
                        label = "Tháng",
                        value = month,
                        onDec = { month = if (month <= 1) 12 else month - 1 },
                        onInc = { month = if (month >= 12) 1 else month + 1 },
                        modifier = Modifier.weight(1f)
                    )
                    CompactDateStepper(
                        label = "Năm",
                        value = year,
                        onDec = { year = (year - 1).coerceAtLeast(1900) },
                        onInc = { year = (year + 1).coerceAtMost(2100) },
                        modifier = Modifier.weight(1.15f)
                    )
                }

                if (isLunar) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isLeap = !isLeap }
                            .defaultMinSize(minHeight = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = isLeap, onCheckedChange = { isLeap = it })
                        Text(
                            text = "Tháng nhuận",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LiquidModalDefaults.itemTextColor(isDark)
                        )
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
                        .clickable { repeatYearly = !repeatYearly }
                        .defaultMinSize(minHeight = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Lặp lại hàng năm",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidModalDefaults.itemTextColor(isDark)
                    )
                    Switch(checked = repeatYearly, onCheckedChange = { repeatYearly = it })
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { reminderEnabled = !reminderEnabled }
                        .defaultMinSize(minHeight = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Nhắc thông báo lúc 08:00",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LiquidModalDefaults.itemTextColor(isDark)
                    )
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }

                Spacer(modifier = Modifier.height(4.dp))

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

@Composable
private fun CompactDateStepper(
    label: String,
    value: Int,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val isDark = palette.isDark
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(LiquidModalDefaults.itemSurfaceColor(isDark))
            .border(1.dp, LiquidModalDefaults.innerBorderColor(isDark), RoundedCornerShape(14.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LiquidModalDefaults.subtitleColor(isDark)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 32.dp, minHeight = 40.dp)
                    .clickable(onClick = onDec),
                contentAlignment = Alignment.Center
            ) {
                Text("−", fontWeight = FontWeight.Bold, color = LiquidModalDefaults.selectedAccentColor(isDark))
            }
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = LiquidModalDefaults.titleColor(isDark)
            )
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 32.dp, minHeight = 40.dp)
                    .clickable(onClick = onInc),
                contentAlignment = Alignment.Center
            ) {
                Text("+", fontWeight = FontWeight.Bold, color = LiquidModalDefaults.selectedAccentColor(isDark))
            }
        }
    }
}
