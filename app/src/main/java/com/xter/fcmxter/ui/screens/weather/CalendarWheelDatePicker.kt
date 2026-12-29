package com.xter.fcmxter.ui.screens.weather

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.calendar.LunarConverter
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Pure date-bounds helpers for Solar and Vietnamese Lunar 3-column scroll-wheel date pickers.
 */
object CalendarWheelMath {
    const val MIN_YEAR = 1900
    const val MAX_YEAR = 2100

    fun isGregorianLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun maxDaysInMonth(
        year: Int,
        month: Int,
        isLunar: Boolean,
        isLeapMonth: Boolean
    ): Int {
        val safeYear = year.coerceIn(MIN_YEAR, MAX_YEAR)
        val safeMonth = month.coerceIn(1, 12)
        return if (isLunar) {
            val validLeap = isLeapMonth && LunarConverter.getLeapMonthOfYear(safeYear) == safeMonth
            LunarConverter.getLunarMonthDays(safeMonth, safeYear, validLeap).coerceIn(29, 30)
        } else {
            when (safeMonth) {
                1, 3, 5, 7, 8, 10, 12 -> 31
                4, 6, 9, 11 -> 30
                2 -> if (isGregorianLeapYear(safeYear)) 29 else 28
                else -> 31
            }
        }
    }

    fun clampDay(
        day: Int,
        year: Int,
        month: Int,
        isLunar: Boolean,
        isLeapMonth: Boolean
    ): Int {
        val maxDay = maxDaysInMonth(year, month, isLunar, isLeapMonth)
        return day.coerceIn(1, maxDay)
    }
}

/**
 * 3-column vertical iOS/Xiaomi-style scroll-wheel date picker (`Ngày | Tháng | Năm`)
 * with snap fling, depth scaling/alpha, Liquid Glass center highlight pill, haptic ticks,
 * and automatic day clamping for leap years and Lunar 29/30-day months.
 */
@Composable
fun CalendarWheelDatePicker(
    day: Int,
    month: Int,
    year: Int,
    isLunar: Boolean,
    isLeapMonth: Boolean,
    onDateChanged: (day: Int, month: Int, year: Int) -> Unit,
    surfaceColor: Color,
    borderColor: Color,
    textColor: Color,
    mutedTextColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
    yearRange: IntRange = CalendarWheelMath.MIN_YEAR..CalendarWheelMath.MAX_YEAR,
    itemHeight: Dp = 48.dp
) {
    val wheelHeight = itemHeight * 3.5f // 168.dp -> centered 48.dp + 1 full neighbor + outer peek
    val verticalPadding = (wheelHeight - itemHeight) / 2f

    val clampedYear = year.coerceIn(yearRange.first, yearRange.last)
    val clampedMonth = month.coerceIn(1, 12)
    val maxDay = remember(clampedYear, clampedMonth, isLunar, isLeapMonth) {
        CalendarWheelMath.maxDaysInMonth(clampedYear, clampedMonth, isLunar, isLeapMonth)
    }
    val clampedDay = day.coerceIn(1, maxDay)

    val dayValues = remember(maxDay) { (1..maxDay).toList() }
    val monthValues = remember { (1..12).toList() }
    val yearValues = remember(yearRange) { yearRange.toList() }

    val latestDay by rememberUpdatedState(clampedDay)
    val latestMonth by rememberUpdatedState(clampedMonth)
    val latestYear by rememberUpdatedState(clampedYear)
    val latestIsLunar by rememberUpdatedState(isLunar)
    val latestIsLeap by rememberUpdatedState(isLeapMonth)
    val latestOnDateChanged by rememberUpdatedState(onDateChanged)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(surfaceColor)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("calendar_wheel_picker"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WheelColumnHeader("Ngày", mutedTextColor, Modifier.weight(1f))
            WheelColumnHeader("Tháng", mutedTextColor, Modifier.weight(1f))
            WheelColumnHeader("Năm", mutedTextColor, Modifier.weight(1.25f))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(wheelHeight),
            contentAlignment = Alignment.Center
        ) {
            // Center Liquid Glass selection highlight pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(1.dp, accentColor.copy(alpha = 0.48f), RoundedCornerShape(14.dp))
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WheelNumberColumn(
                    values = dayValues,
                    selectedValue = clampedDay,
                    formatValue = { it.toString().padStart(2, '0') },
                    textColor = textColor,
                    mutedTextColor = mutedTextColor,
                    accentColor = accentColor,
                    wheelHeight = wheelHeight,
                    itemHeight = itemHeight,
                    verticalPadding = verticalPadding,
                    onSelect = { newDay ->
                        val nextDay = CalendarWheelMath.clampDay(
                            newDay, latestYear, latestMonth, latestIsLunar, latestIsLeap
                        )
                        latestOnDateChanged(nextDay, latestMonth, latestYear)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wheel_day_column")
                )

                WheelNumberColumn(
                    values = monthValues,
                    selectedValue = clampedMonth,
                    formatValue = {
                        if (latestIsLunar && latestIsLeap && it == latestMonth) {
                            "${it.toString().padStart(2, '0')}N"
                        } else {
                            "Th ${it.toString().padStart(2, '0')}"
                        }
                    },
                    textColor = textColor,
                    mutedTextColor = mutedTextColor,
                    accentColor = accentColor,
                    wheelHeight = wheelHeight,
                    itemHeight = itemHeight,
                    verticalPadding = verticalPadding,
                    onSelect = { newMonth ->
                        val nextDay = CalendarWheelMath.clampDay(
                            latestDay, latestYear, newMonth, latestIsLunar, latestIsLeap
                        )
                        latestOnDateChanged(nextDay, newMonth, latestYear)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wheel_month_column")
                )

                WheelNumberColumn(
                    values = yearValues,
                    selectedValue = clampedYear,
                    formatValue = { it.toString() },
                    textColor = textColor,
                    mutedTextColor = mutedTextColor,
                    accentColor = accentColor,
                    wheelHeight = wheelHeight,
                    itemHeight = itemHeight,
                    verticalPadding = verticalPadding,
                    onSelect = { newYear ->
                        val nextDay = CalendarWheelMath.clampDay(
                            latestDay, newYear, latestMonth, latestIsLunar, latestIsLeap
                        )
                        latestOnDateChanged(nextDay, latestMonth, newYear)
                    },
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("wheel_year_column")
                )
            }
        }
    }
}

@Composable
private fun WheelColumnHeader(label: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = color,
        textAlign = TextAlign.Center,
        modifier = modifier
    )
}

@Composable
private fun WheelNumberColumn(
    values: List<Int>,
    selectedValue: Int,
    formatValue: (Int) -> String,
    textColor: Color,
    mutedTextColor: Color,
    accentColor: Color,
    wheelHeight: Dp,
    itemHeight: Dp,
    verticalPadding: Dp,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val initialIndex = remember { values.indexOf(selectedValue).coerceAtLeast(0) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val latestValues by rememberUpdatedState(values)
    val latestSelected by rememberUpdatedState(selectedValue)
    val latestOnSelect by rememberUpdatedState(onSelect)

    val centeredIndex by remember {
        derivedStateOf {
            val layout = listState.layoutInfo
            val visible = layout.visibleItemsInfo
            if (visible.isEmpty()) return@derivedStateOf listState.firstVisibleItemIndex
            val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            visible.minByOrNull { abs((it.offset + it.size / 2) - viewportCenter) }?.index
                ?: listState.firstVisibleItemIndex
        }
    }

    // Subtle haptic tick only while user actively scrolls across values
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to centeredIndex }
            .distinctUntilChanged()
            .filter { (scrolling, _) -> scrolling }
            .collect {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
    }

    // Commit snapped value once scroll settles
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }
            .distinctUntilChanged()
            .filter { scrolling -> !scrolling }
            .collect {
                val idx = centeredIndex.coerceIn(0, (latestValues.size - 1).coerceAtLeast(0))
                val picked = latestValues.getOrNull(idx) ?: return@collect
                if (picked != latestSelected) {
                    latestOnSelect(picked)
                }
            }
    }

    // Synchronize wheel position when parent programmatically updates date (e.g. Solar<->Lunar or clamping)
    LaunchedEffect(selectedValue, values.size) {
        val targetIdx = values.indexOf(selectedValue).coerceAtLeast(0)
        if (!listState.isScrollInProgress && centeredIndex != targetIdx) {
            if (abs(centeredIndex - targetIdx) > 12) {
                listState.scrollToItem(targetIdx)
            } else {
                listState.animateScrollToItem(targetIdx)
            }
        }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(vertical = verticalPadding),
        modifier = modifier.height(wheelHeight)
    ) {
        itemsIndexed(
            items = values,
            key = { _, v -> v }
        ) { index, value ->
            val distanceFromCenter by remember {
                derivedStateOf {
                    val layout = listState.layoutInfo
                    val info = layout.visibleItemsInfo.firstOrNull { it.index == index }
                        ?: return@derivedStateOf 2f
                    val viewportCenter = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                    val itemCenter = info.offset + info.size / 2f
                    val norm = abs(itemCenter - viewportCenter) / info.size.toFloat().coerceAtLeast(1f)
                    norm.coerceIn(0f, 2f)
                }
            }
            val isCentered = index == centeredIndex
            val itemAlpha = (1f - distanceFromCenter * 0.44f).coerceIn(0.24f, 1f)
            val itemScale = (1f - distanceFromCenter * 0.11f).coerceIn(0.82f, 1.03f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clickable {
                        scope.launch {
                            listState.animateScrollToItem(index)
                            latestOnSelect(value)
                        }
                    }
                    .graphicsLayer {
                        alpha = itemAlpha
                        scaleX = itemScale
                        scaleY = itemScale
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formatValue(value),
                    fontSize = if (isCentered) 18.sp else 15.sp,
                    fontWeight = if (isCentered) FontWeight.Bold else FontWeight.Medium,
                    color = when {
                        isCentered -> accentColor
                        distanceFromCenter < 0.9f -> textColor
                        else -> mutedTextColor
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}
