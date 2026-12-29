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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.calendar.LunarConverter
import com.xter.fcmxter.calendar.PersonalEvent
import com.xter.fcmxter.calendar.VietnamHolidays
import com.xter.fcmxter.ui.components.LiquidGlassButton
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.Calendar

private val PagerHolidayDotRed = Color(0xFFEF4444)
private val PagerPersonalDotBlue = Color(0xFF3B82F6)

object CalendarPagerMath {
    const val MIN_YEAR = 1900
    const val MAX_YEAR = 2100
    const val TOTAL_PAGES = (MAX_YEAR - MIN_YEAR + 1) * 12

    fun pageFor(month: Int, year: Int): Int {
        val y = year.coerceIn(MIN_YEAR, MAX_YEAR)
        val m = month.coerceIn(1, 12)
        return (y - MIN_YEAR) * 12 + (m - 1)
    }

    fun yearMonthForPage(page: Int): Pair<Int, Int> {
        val p = page.coerceIn(0, TOTAL_PAGES - 1)
        val year = MIN_YEAR + p / 12
        val month = (p % 12) + 1
        return year to month
    }
}

/**
 * Modern Vietnamese Solar + Lunar monthly calendar with smooth horizontal swipe
 * (`HorizontalPager`), Can Chi month header, crisp Liquid Glass day cells,
 * "Hôm nay" jump pill, and subtle < / > buttons.
 */
@Composable
fun CalendarMonthPager(
    today: Triple<Int, Int, Int>,
    selectedDate: Triple<Int, Int, Int>,
    events: List<PersonalEvent>,
    onSelectDate: (Triple<Int, Int, Int>) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = rememberWeatherColors()
    val scope = rememberCoroutineScope()

    val initialPage = remember { CalendarPagerMath.pageFor(selectedDate.second, selectedDate.third) }
    val pagerState = rememberPagerState(
        initialPage = initialPage,
        pageCount = { CalendarPagerMath.TOTAL_PAGES }
    )

    val (shownYear, shownMonth) = remember(pagerState.currentPage) {
        CalendarPagerMath.yearMonthForPage(pagerState.currentPage)
    }
    val midMonthLunar = remember(shownYear, shownMonth) {
        LunarConverter.convertSolar2Lunar(15, shownMonth, shownYear)
    }
    val monthCanChi = remember(midMonthLunar) {
        LunarConverter.getMonthCanChi(midMonthLunar.month, midMonthLunar.year)
    }
    val yearCanChi = remember(midMonthLunar) {
        LunarConverter.getYearCanChi(midMonthLunar.year)
    }

    val latestOnSelectDate by rememberUpdatedState(onSelectDate)
    val latestSelectedDate by rememberUpdatedState(selectedDate)

    // Keep selected date inside the currently visible month when swiping horizontally,
    // without overriding explicit day selection in the same month.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                val (y, m) = CalendarPagerMath.yearMonthForPage(settled)
                val cur = latestSelectedDate
                if (cur.second != m || cur.third != y) {
                    val maxD = CalendarWheelMath.maxDaysInMonth(y, m, isLunar = false, isLeapMonth = false)
                    val targetDay = if (y == today.third && m == today.second) {
                        today.first
                    } else {
                        cur.first.coerceIn(1, maxD)
                    }
                    latestOnSelectDate(Triple(targetDay, m, y))
                }
            }
    }

    WeatherSectionCard(
        title = "Tháng $shownMonth / $shownYear",
        subtitle = "Tháng $monthCanChi • Năm $yearCanChi • Vuốt ngang đổi tháng",
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                    scope.launch { pagerState.animateScrollToPage(prev) }
                },
                enabled = pagerState.currentPage > 0
            ) {
                Icon(
                    Icons.Rounded.ChevronLeft,
                    contentDescription = "Tháng trước",
                    tint = colors.accent
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassButton(
                    text = "Hôm nay",
                    onClick = {
                        val todayPage = CalendarPagerMath.pageFor(today.second, today.third)
                        onSelectDate(today)
                        scope.launch { pagerState.animateScrollToPage(todayPage) }
                    },
                    tintColor = colors.accent,
                    cornerRadius = 14.dp,
                    minHeight = 48.dp,
                    modifier = Modifier.testTag("calendar_today_button")
                )
            }

            IconButton(
                onClick = {
                    val next = (pagerState.currentPage + 1).coerceAtMost(CalendarPagerMath.TOTAL_PAGES - 1)
                    scope.launch { pagerState.animateScrollToPage(next) }
                },
                enabled = pagerState.currentPage < CalendarPagerMath.TOTAL_PAGES - 1
            ) {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = "Tháng sau",
                    tint = colors.accent
                )
            }
        }

        // Legend row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDotItem(color = PagerHolidayDotRed, label = "Ngày lễ VN", textColor = colors.secondaryText)
            LegendDotItem(color = PagerPersonalDotBlue, label = "Lịch của tôi", textColor = colors.secondaryText)
        }

        // Weekday Header (T2 .. CN)
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").forEachIndexed { idx, wd ->
                Text(
                    text = wd,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (idx == 6) colors.danger else colors.secondaryText,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("calendar_month_pager")
        ) { page ->
            val (pageYear, pageMonth) = CalendarPagerMath.yearMonthForPage(page)
            CalendarMonthGridPage(
                year = pageYear,
                month = pageMonth,
                today = today,
                selectedDate = selectedDate,
                events = events,
                onSelectDate = onSelectDate
            )
        }
    }
}

@Composable
private fun LegendDotItem(color: Color, label: String, textColor: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = textColor
        )
    }
}

@Composable
private fun CalendarMonthGridPage(
    year: Int,
    month: Int,
    today: Triple<Int, Int, Int>,
    selectedDate: Triple<Int, Int, Int>,
    events: List<PersonalEvent>,
    onSelectDate: (Triple<Int, Int, Int>) -> Unit
) {
    val colors = rememberWeatherColors()
    val (daysInMonth, leadingBlanks) = remember(year, month) {
        val cal = Calendar.getInstance().apply {
            set(year, month - 1, 1, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dim = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDow = cal.get(Calendar.DAY_OF_WEEK)
        val blanks = if (firstDow == Calendar.SUNDAY) 6 else firstDow - Calendar.MONDAY
        dim to blanks
    }

    // Keep 6-row fixed vertical cadence across all months so swiping horizontally never jumps height
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (row in 0 until 6) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                for (col in 0 until 7) {
                    val cellIndex = row * 7 + col
                    val dayNum = cellIndex - leadingBlanks + 1
                    if (dayNum !in 1..daysInMonth) {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                        )
                    } else {
                        val lunar = remember(year, month, dayNum) {
                            LunarConverter.convertSolar2Lunar(dayNum, month, year)
                        }
                        val hasHolidayDot = remember(year, month, dayNum, lunar) {
                            VietnamHolidays.hasMajorHoliday(dayNum, month, year, lunar)
                        }
                        val hasPersonalDot = remember(year, month, dayNum, lunar, events) {
                            events.any { it.matchesSolarDate(dayNum, month, year, lunar) }
                        }
                        val isToday = dayNum == today.first && month == today.second && year == today.third
                        val isSelected = dayNum == selectedDate.first && month == selectedDate.second && year == selectedDate.third
                        val isSunday = col == 6

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    when {
                                        isSelected -> colors.accent
                                        isToday -> colors.selectedChipBg
                                        else -> Color.Transparent
                                    }
                                )
                                .border(
                                    width = when {
                                        isSelected -> 1.dp
                                        isToday -> 1.25.dp
                                        else -> 0.dp
                                    },
                                    color = when {
                                        isSelected -> colors.accent
                                        isToday -> colors.selectedChipBorder
                                        else -> Color.Transparent
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectDate(Triple(dayNum, month, year)) }
                                .padding(vertical = 4.dp)
                                .testTag("cal_day_${year}_${month}_${dayNum}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = dayNum.toString(),
                                fontSize = 14.5.sp,
                                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = when {
                                    isSelected -> Color.White
                                    hasHolidayDot || isSunday -> colors.danger
                                    isToday -> colors.accent
                                    else -> colors.primaryText
                                }
                            )
                            Text(
                                text = lunar.formatShort(showMonthAlways = lunar.day == 1),
                                fontSize = 10.sp,
                                fontWeight = if (lunar.day == 1 || lunar.day == 15) FontWeight.Bold else FontWeight.Normal,
                                color = when {
                                    isSelected -> Color.White.copy(alpha = 0.92f)
                                    lunar.day == 1 || lunar.day == 15 -> colors.accent
                                    else -> colors.mutedText
                                }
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
                                            .background(if (isSelected) Color.White else PagerHolidayDotRed)
                                    )
                                }
                                if (hasPersonalDot) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) Color(0xFFDBEAFE) else PagerPersonalDotBlue)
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
