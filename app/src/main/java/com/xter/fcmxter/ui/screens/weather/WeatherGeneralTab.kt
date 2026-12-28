package com.xter.fcmxter.ui.screens.weather

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.weather.CityOption
import com.xter.fcmxter.weather.WeatherData
import com.xter.fcmxter.weather.WeatherRepository
import com.xter.fcmxter.weather.WeatherWidgetConfig
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.ui.components.LiquidGlassModalCard
import com.xter.fcmxter.ui.components.LiquidGlassModalDialog
import com.xter.fcmxter.ui.components.LiquidModalDefaults
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Tab 3 — Thời tiết chung: Open-Meteo free weather overview, hourly horizontal strip,
 * 10-day forecast, GPS auto-detect + city search modal, and weather alert toggles.
 */
@Composable
fun WeatherGeneralTab(
    config: WeatherWidgetConfig,
    weather: WeatherData?,
    isRefreshing: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onSelectCity: (CityOption) -> Unit,
    onUseGps: () -> Unit,
    onUpdateConfig: ((WeatherWidgetConfig) -> WeatherWidgetConfig) -> Unit
) {
    val palette = LocalLiquidPalette.current
    var showCitySearch by remember { mutableStateOf(false) }
    val updatedLabel = remember(weather?.updatedAtMillis) {
        val ms = weather?.updatedAtMillis ?: 0L
        if (ms <= 0L) "Chưa đồng bộ"
        else "Cập nhật: " + SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(ms)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_general_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Overview Card
        item(key = "general_overview") {
            WeatherSectionCard(
                title = weather?.cityName ?: "Đang lấy dữ liệu thời tiết…",
                subtitle = updatedLabel
            ) {
                if (weather != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = WeatherRepository.weatherEmoji(weather.weatherCode),
                                fontSize = 46.sp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "${weather.currentTempC.toInt()}°C",
                                    fontSize = 38.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${WeatherRepository.weatherConditionLabel(weather.weatherCode)} • Cảm giác ${weather.apparentTempC.toInt()}°C",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.subtleText
                                )
                            }
                        }
                    }

                    // Key Metrics Grid
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WeatherMetricPill("Độ ẩm", "${weather.humidityPercent}%", Modifier.weight(1f))
                            WeatherMetricPill("Gió", "${weather.windSpeedKmh.toInt()} km/h", Modifier.weight(1f))
                            WeatherMetricPill("UV", "${weather.uvIndexNow.toInt()}", Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            WeatherMetricPill("Khả năng mưa", "${weather.precipitationProbNow}%", Modifier.weight(1f))
                            WeatherMetricPill("Bình minh", weather.sunriseToday, Modifier.weight(1f))
                            WeatherMetricPill("Hoàng hôn", weather.sunsetToday, Modifier.weight(1f))
                        }
                    }
                } else if (isRefreshing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = palette.accentCyan)
                        Text("Đang tải dữ liệu miễn phí từ Open-Meteo…", color = palette.subtleText)
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.statusAmber
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassButton(
                        text = if (isRefreshing) "Đang làm mới…" else "Làm mới ngay",
                        onClick = onRefresh,
                        leadingIcon = Icons.Rounded.Refresh,
                        enabled = !isRefreshing,
                        tintColor = palette.accentCyan,
                        cornerRadius = 16.dp,
                        minHeight = 48.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("weather_refresh_button")
                    )
                    LiquidGlassButton(
                        text = "Chọn thành phố",
                        onClick = { showCitySearch = true },
                        leadingIcon = Icons.Rounded.Search,
                        tintColor = palette.accentCyan,
                        cornerRadius = 16.dp,
                        minHeight = 48.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("weather_search_city_button")
                    )
                }

                LiquidGlassButton(
                    text = "Dùng vị trí GPS hiện tại",
                    onClick = onUseGps,
                    leadingIcon = Icons.Rounded.MyLocation,
                    tintColor = palette.statusGreen,
                    cornerRadius = 16.dp,
                    minHeight = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_use_gps_button")
                )
            }
        }

        // Horizontal Hourly Forecast
        if (!weather?.hourly.isNullOrEmpty()) {
            item(key = "general_hourly") {
                WeatherSectionCard(
                    title = "Dự báo theo giờ",
                    subtitle = "24 giờ tới • Open-Meteo"
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        weather!!.hourly.forEach { h ->
                            Column(
                                modifier = Modifier
                                    .width(68.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.glassFill)
                                    .border(1.dp, palette.glassBorderMid.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = h.timeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.subtleText,
                                    maxLines = 1
                                )
                                Text(
                                    text = WeatherRepository.weatherEmoji(h.weatherCode),
                                    fontSize = 20.sp
                                )
                                Text(
                                    text = "${h.tempC.toInt()}°",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "💧${h.precipitationProb}%",
                                    fontSize = 10.sp,
                                    color = palette.accentCyan
                                )
                            }
                        }
                    }
                }
            }
        }

        // 10-Day Forecast
        if (!weather?.daily.isNullOrEmpty()) {
            item(key = "general_daily_10") {
                WeatherSectionCard(
                    title = "Dự báo 10 ngày tới",
                    subtitle = "Nhiệt độ thấp/cao, khả năng mưa và UV cực đại"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        weather!!.daily.forEachIndexed { idx, d ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (idx == 0) "Hôm nay" else "${d.weekdayShort} ${d.dayLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.width(86.dp)
                                )
                                Text(
                                    text = WeatherRepository.weatherEmoji(d.weatherCode),
                                    fontSize = 20.sp,
                                    modifier = Modifier.width(34.dp)
                                )
                                Text(
                                    text = "💧${d.precipitationProbMax}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accentCyan,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "UV ${d.uvIndexMax.toInt()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.subtleText,
                                    modifier = Modifier.width(46.dp)
                                )
                                Text(
                                    text = "${d.tempMinC.toInt()}° / ${d.tempMaxC.toInt()}°",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (idx < weather.daily.lastIndex) {
                                HorizontalDivider(color = palette.glassBorderMid.copy(alpha = 0.22f))
                            }
                        }
                    }
                }
            }
        }

        // Alert Toggles
        item(key = "general_alerts") {
            WeatherSectionCard(
                title = "Cảnh báo thời tiết",
                subtitle = "Nhắc nhở thông báo cục bộ khi điều kiện thời tiết bất lợi"
            ) {
                WeatherToggleRow(
                    title = "Cảnh báo mưa lớn (≥ 75%)",
                    checked = config.alertRainEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(alertRainEnabled = v) } }
                )
                WeatherToggleRow(
                    title = "Cảnh báo chỉ số UV cao (≥ 8)",
                    checked = config.alertUvEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(alertUvEnabled = v) } }
                )
                WeatherToggleRow(
                    title = "Cảnh báo nhiệt độ cực đoan (≤12°C / ≥37°C)",
                    checked = config.alertExtremeTempEnabled,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(alertExtremeTempEnabled = v) } },
                    showDivider = false
                )
            }
        }
    }

    if (showCitySearch) {
        CitySearchModal(
            onSelect = { city ->
                showCitySearch = false
                onSelectCity(city)
            },
            onDismiss = { showCitySearch = false }
        )
    }
}

@Composable
private fun WeatherMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.glassFill)
            .border(1.dp, palette.glassBorderMid.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = palette.subtleText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1
        )
    }
}

@Composable
private fun CitySearchModal(
    onSelect: (CityOption) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val isDark = palette.isDark
    val titleColor = LiquidModalDefaults.titleColor(isDark)
    val subtitleColor = LiquidModalDefaults.subtitleColor(isDark)
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember {
        mutableStateOf(
            listOf(
                CityOption("TP. Hồ Chí Minh", "Hồ Chí Minh", "Việt Nam", 10.8231, 106.6297),
                CityOption("Hà Nội", "Hà Nội", "Việt Nam", 21.0285, 105.8542),
                CityOption("Đà Nẵng", "Đà Nẵng", "Việt Nam", 16.0544, 108.2022),
                CityOption("Cần Thơ", "Cần Thơ", "Việt Nam", 10.0452, 105.7469),
                CityOption("Hải Phòng", "Hải Phòng", "Việt Nam", 20.8449, 106.6881),
                CityOption("Đà Lạt", "Lâm Đồng", "Việt Nam", 11.9404, 108.4583)
            )
        )
    }

    LiquidGlassModalDialog(onDismissRequest = onDismiss) {
        LiquidGlassModalCard(
            cornerRadius = 24.dp,
            borderWidth = 1.dp,
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 540.dp)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Chọn thành phố",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = titleColor
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", tint = subtitleColor)
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Nhập tên thành phố (VD: Huế, Nha Trang…)") },
                    singleLine = true,
                    colors = LiquidModalDefaults.textFieldColors(palette),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                LiquidGlassButton(
                    text = if (searching) "Đang tìm…" else "Tìm kiếm",
                    onClick = {
                        if (query.trim().length < 2) return@LiquidGlassButton
                        searching = true
                        scope.launch {
                            val found = withContext(Dispatchers.IO) { WeatherRepository.searchCities(query) }
                            searching = false
                            if (found.isNotEmpty()) results = found
                        }
                    },
                    leadingIcon = Icons.Rounded.Search,
                    enabled = !searching,
                    tintColor = LiquidModalDefaults.selectedAccentColor(isDark),
                    cornerRadius = 14.dp,
                    minHeight = 48.dp,
                    modifier = Modifier.fillMaxWidth()
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    results.forEach { city ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(LiquidModalDefaults.itemSurfaceColor(isDark))
                                .border(1.dp, LiquidModalDefaults.innerBorderColor(isDark), RoundedCornerShape(14.dp))
                                .clickable { onSelect(city) }
                                .defaultMinSize(minHeight = 48.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = city.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LiquidModalDefaults.itemTextColor(isDark)
                                )
                                Text(
                                    text = city.displayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = subtitleColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
