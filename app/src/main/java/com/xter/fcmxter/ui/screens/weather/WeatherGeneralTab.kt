package com.xter.fcmxter.ui.screens.weather

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.weather.CityOption
import com.xter.fcmxter.weather.VietnamLocationResolver
import com.xter.fcmxter.weather.WeatherData
import com.xter.fcmxter.weather.WeatherRepository
import com.xter.fcmxter.weather.WeatherWidgetConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Tab 3 — Chung (Thời tiết chung): High-contrast Open-Meteo overview, accurate post-merger
 * Vietnam ward/commune search & GPS button, "TỰ ĐỘNG THEO VỊ TRÍ" auto-follow card with
 * Xiaomi/HyperOS battery shortcut, hourly horizontal strip, 10-day forecast, and alert toggles.
 */
@Composable
fun WeatherGeneralTab(
    config: WeatherWidgetConfig,
    weather: WeatherData?,
    isRefreshing: Boolean,
    errorMessage: String?,
    isEmbeddedTab: Boolean = false,
    onRefresh: () -> Unit,
    onSelectCity: (CityOption) -> Unit,
    onUseCurrentLocation: () -> Unit,
    onUpdateConfig: ((WeatherWidgetConfig) -> WeatherWidgetConfig) -> Unit
) {
    val context = LocalContext.current
    val colors = rememberWeatherColors()
    val scope = rememberCoroutineScope()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isEmbeddedTab) 116.dp + navBottom else 36.dp

    var searchQuery by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<CityOption>>(emptyList()) }
    var searchFeedback by remember { mutableStateOf<String?>(null) }

    val savedLocationLabel = remember(weather?.cityName) {
        weather?.cityName?.takeIf { it.isNotBlank() }
            ?: WeatherRepository.loadSavedLocation(context).third
    }
    val updatedLabel = remember(weather?.updatedAtMillis) {
        val ms = weather?.updatedAtMillis ?: 0L
        if (ms <= 0L) "Chưa đồng bộ"
        else "Cập nhật: " + SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(ms)
    }

    val fgLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onUseCurrentLocation()
        } else {
            Toast.makeText(
                context,
                "Cần quyền vị trí để xác định xã/phường hiện tại.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val bgLocationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(
                context,
                "Hãy chọn \"Luôn cho phép\" trong Cài đặt ứng dụng để tự đổi vị trí khi di chuyển.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun triggerManualGps() {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (fine || coarse) {
            onUseCurrentLocation()
        } else {
            fgLocationLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    fun runLocationSearch() {
        val q = searchQuery.trim()
        if (q.length < 2 || isSearching) {
            searchFeedback = "Nhập ít nhất 2 ký tự tên xã, phường, huyện..."
            return
        }
        isSearching = true
        searchFeedback = null
        scope.launch {
            val found = withContext(Dispatchers.IO) {
                VietnamLocationResolver.searchVietnamLocations(q)
            }
            isSearching = false
            searchResults = found
            searchFeedback = if (found.isEmpty()) "Không tìm thấy địa điểm phù hợp." else null
        }
    }

    fun openBatterySettings() {
        val appDetails = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            val ignoreIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true) ||
                Build.MANUFACTURER.equals("Redmi", ignoreCase = true) ||
                Build.MANUFACTURER.equals("POCO", ignoreCase = true)
            ) {
                context.startActivity(appDetails)
            } else {
                context.startActivity(ignoreIntent)
            }
        }.onFailure {
            runCatching { context.startActivity(appDetails) }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_general_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Overview Card
        item(key = "general_overview") {
            WeatherSectionCard(
                title = savedLocationLabel,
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
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "${WeatherRepository.weatherConditionLabel(weather.weatherCode)} • Cảm giác ${weather.apparentTempC.toInt()}°C",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText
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
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent
                        )
                        Text(
                            "Đang tải dữ liệu miễn phí từ Open-Meteo…",
                            color = colors.secondaryText
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.warning
                    )
                }

                LiquidGlassButton(
                    text = if (isRefreshing) "Đang làm mới…" else "Làm mới dữ liệu thời tiết",
                    onClick = onRefresh,
                    leadingIcon = Icons.Rounded.Refresh,
                    enabled = !isRefreshing,
                    tintColor = colors.accent,
                    cornerRadius = 16.dp,
                    minHeight = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_refresh_button")
                )
            }
        }

        // 2. Post-Merger Ward/Commune Location Card
        item(key = "general_location_picker") {
            WeatherSectionCard(
                title = "Vị trí",
                subtitle = "Chuẩn tên xã/phường Việt Nam sau sáp nhập (có dấu)"
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.pillBg)
                        .border(1.dp, colors.chipBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Đang hiển thị",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                        Text(
                            text = savedLocationLabel,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.primaryText
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            if (searchFeedback != null) searchFeedback = null
                        },
                        placeholder = {
                            Text(
                                text = "Tên xã, phường, huyện...",
                                color = colors.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = colors.primaryText,
                            unfocusedTextColor = colors.primaryText,
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.chipBorder,
                            focusedContainerColor = colors.pillBg,
                            unfocusedContainerColor = colors.pillBg,
                            cursorColor = colors.accent,
                            focusedPlaceholderColor = colors.mutedText,
                            unfocusedPlaceholderColor = colors.mutedText
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("weather_location_search_input")
                    )
                    LiquidGlassButton(
                        text = if (isSearching) "..." else "Tìm",
                        onClick = ::runLocationSearch,
                        leadingIcon = Icons.Rounded.Search,
                        enabled = !isSearching,
                        tintColor = colors.accent,
                        cornerRadius = 14.dp,
                        minHeight = 52.dp,
                        modifier = Modifier.testTag("weather_location_search_button")
                    )
                }

                if (!searchFeedback.isNullOrBlank()) {
                    Text(
                        text = searchFeedback.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.warning
                    )
                }

                if (searchResults.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        searchResults.forEach { city ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(colors.chipBg)
                                    .border(1.dp, colors.chipBorder, RoundedCornerShape(14.dp))
                                    .clickable {
                                        onSelectCity(city)
                                        searchResults = emptyList()
                                        searchQuery = ""
                                    }
                                    .defaultMinSize(minHeight = 48.dp)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = city.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.primaryText
                                    )
                                    if (city.region.isNotBlank() || city.country.isNotBlank()) {
                                        Text(
                                            text = listOf(city.region, city.country)
                                                .filter { it.isNotBlank() }
                                                .distinct()
                                                .joinToString(", "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.mutedText
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Chọn địa điểm",
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                LiquidGlassButton(
                    text = "Dùng vị trí hiện tại của máy",
                    onClick = ::triggerManualGps,
                    leadingIcon = Icons.Rounded.MyLocation,
                    tintColor = colors.success,
                    cornerRadius = 16.dp,
                    minHeight = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_use_gps_button")
                )
                Text(
                    text = "Chỉ lấy vị trí khi bạn bấm, không chạy nền.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedText
                )
            }
        }

        // 3. TỰ ĐỘNG THEO VỊ TRÍ Card
        item(key = "general_auto_location") {
            WeatherSectionCard(
                title = "TỰ ĐỘNG THEO VỊ TRÍ",
                subtitle = "Cập nhật xã/phường thông minh và tiết kiệm pin"
            ) {
                WeatherToggleRow(
                    title = "Tự đổi theo vị trí khi di chuyển",
                    subtitle = "Đổi xã/phường khi đi xa ~800 m. Cần quyền \"Chính xác\" + \"Luôn cho phép\".",
                    checked = config.autoFollowLocation,
                    onCheckedChange = { enabled ->
                        onUpdateConfig {
                            it.copy(
                                autoFollowLocation = enabled,
                                autoGpsSync = enabled
                            )
                        }
                        if (enabled) {
                            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                            if (!fine) {
                                fgLocationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) != PackageManager.PERMISSION_GRANTED
                            ) {
                                bgLocationLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                            }
                        }
                    },
                    testTag = "weather_auto_follow_switch"
                )
                WeatherToggleRow(
                    title = "Cập nhật vị trí mỗi 5 phút (tắt = mỗi ~30 phút, đỡ tốn pin)",
                    checked = config.fastLocationInterval,
                    onCheckedChange = { enabled ->
                        onUpdateConfig {
                            it.copy(
                                fastLocationInterval = enabled,
                                refreshIntervalMinutes = if (enabled) 15 else 30
                            )
                        }
                    },
                    testTag = "weather_fast_interval_switch"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.pillBg)
                        .border(1.dp, colors.chipBorder, RoundedCornerShape(14.dp))
                        .clickable { openBatterySettings() }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("weather_hyperos_battery_shortcut"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Xiaomi/HyperOS: đặt Tiết kiệm pin = Không hạn chế",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.accent,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Mở cài đặt pin",
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 4. Horizontal Hourly Forecast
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
                        weather?.hourly.orEmpty().forEach { h ->
                            Column(
                                modifier = Modifier
                                    .width(68.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(colors.pillBg)
                                    .border(1.dp, colors.chipBorder, RoundedCornerShape(16.dp))
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = h.timeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText,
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
                                    color = colors.primaryText
                                )
                                Text(
                                    text = "💧${h.precipitationProb}%",
                                    fontSize = 10.sp,
                                    color = colors.accent
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. 10-Day Forecast
        if (!weather?.daily.isNullOrEmpty()) {
            item(key = "general_daily_10") {
                val dailyList = weather?.daily.orEmpty()
                WeatherSectionCard(
                    title = "Dự báo 10 ngày tới",
                    subtitle = "Nhiệt độ thấp/cao, khả năng mưa và UV cực đại"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dailyList.forEachIndexed { idx, d ->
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
                                    color = colors.primaryText,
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
                                    color = colors.accent,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "UV ${d.uvIndexMax.toInt()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.secondaryText,
                                    modifier = Modifier.width(46.dp)
                                )
                                Text(
                                    text = "${d.tempMinC.toInt()}° / ${d.tempMaxC.toInt()}°",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primaryText
                                )
                            }
                            if (idx < dailyList.lastIndex) {
                                HorizontalDivider(color = colors.divider)
                            }
                        }
                    }
                }
            }
        }

        // 6. Alert Toggles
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
}

@Composable
private fun WeatherMetricPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = rememberWeatherColors()
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.pillBg)
            .border(1.dp, colors.chipBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            color = colors.mutedText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = colors.primaryText,
            maxLines = 1
        )
    }
}
