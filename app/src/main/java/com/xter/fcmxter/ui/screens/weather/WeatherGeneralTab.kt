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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.weather.CelestialTracker
import com.xter.fcmxter.weather.CityOption
import com.xter.fcmxter.weather.GlobalGeocoder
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
    savedLocations: List<CityOption> = emptyList(),
    isRefreshing: Boolean,
    errorMessage: String?,
    isEmbeddedTab: Boolean = false,
    onRefresh: () -> Unit,
    onSelectCity: (CityOption) -> Unit,
    onRemoveSavedLocation: (CityOption) -> Unit = {},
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
    var showGlobalPicker by remember { mutableStateOf(false) }

    val savedCountryCode = remember(weather?.countryCode) {
        weather?.countryCode?.takeIf { it.isNotBlank() }
            ?: WeatherRepository.loadSavedCountryCode(context)
    }
    val savedTimezone = remember(weather?.timezoneId) {
        weather?.timezoneId?.takeIf { it.isNotBlank() }
            ?: WeatherRepository.loadSavedTimezone(context)
    }
    val savedLocationLabel = remember(weather?.cityName, savedCountryCode) {
        val raw = weather?.cityName?.takeIf { it.isNotBlank() }
            ?: WeatherRepository.loadSavedLocation(context).third
        if (!savedCountryCode.equals("VN", true)) {
            val flag = GlobalGeocoder.countryCodeToFlag(savedCountryCode)
            if (flag.isNotBlank() && !raw.startsWith(flag)) "$flag $raw" else raw
        } else {
            raw
        }
    }
    val updatedLabel = remember(weather?.updatedAtMillis) {
        val ms = weather?.updatedAtMillis ?: 0L
        if (ms <= 0L) "Chưa đồng bộ"
        else "Cập nhật: " + SimpleDateFormat("HH:mm dd/MM", Locale.getDefault()).format(ms)
    }

    val sunStatus = remember(weather?.sunriseToday, weather?.sunsetToday, savedTimezone, weather?.updatedAtMillis) {
        CelestialTracker.computeSunStatus(
            sunrise = weather?.sunriseToday.orEmpty(),
            sunset = weather?.sunsetToday.orEmpty(),
            timezoneId = savedTimezone
        )
    }
    val moonPhase = remember(weather?.updatedAtMillis) { CelestialTracker.computeMoonPhase() }
    val moonArcStatus = remember(moonPhase, savedTimezone, weather?.updatedAtMillis) {
        CelestialTracker.computeMoonArcStatus(moonPhase, savedTimezone)
    }
    val solarEclipseProgress = remember(weather?.updatedAtMillis) {
        CelestialTracker.getActiveSolarEclipseProgress()
    }
    val eclipseAlert = remember(weather?.updatedAtMillis) { CelestialTracker.getUpcomingEclipseAlert(windowDays = 7) }
    val nextEclipse = remember(weather?.updatedAtMillis) { CelestialTracker.getNextEclipseAfter() }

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
        // 1. 3D Live Weather Hero Card + Key Metrics
        item(key = "general_overview") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                WeatherHero3DCard(
                    locationLabel = savedLocationLabel,
                    updatedLabel = updatedLabel,
                    weather = weather,
                    sunStatus = sunStatus,
                    moonPhase = moonPhase,
                    enable3DEffects = config.enable3DWeatherEffects,
                    renderQuality = config.renderQuality,
                    solarEclipseProgress = solarEclipseProgress
                )

                WeatherSectionCard(
                    title = "Chỉ số hiện tại",
                    subtitle = if (weather != null) {
                        "${WeatherRepository.weatherConditionLabel(weather.weatherCode)} • Múi giờ $savedTimezone"
                    } else "Đồng bộ dữ liệu Open-Meteo miễn phí 100%"
                ) {
                    if (weather != null) {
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
        }

        // 1b. Celestial Card (Real-time Sun/Moon Arc, Photorealistic Moon, Live Status Pill & 2026-2030 Eclipses)
        item(key = "general_celestial") {
            WeatherSectionCard(
                title = "Thiên văn & Pha trăng",
                subtitle = if (sunStatus.isDaytime) {
                    "Mặt trời trực tiếp • Mọc ${sunStatus.sunriseText} – Lặn ${sunStatus.sunsetText}"
                } else {
                    "Cung đường Mặt trăng • Mọc ${moonArcStatus.moonriseText} – Lặn ${moonArcStatus.moonsetText}"
                }
            ) {
                CelestialArcIndicator(
                    sunStatus = sunStatus,
                    moonArcStatus = moonArcStatus,
                    moonPhase = moonPhase,
                    solarEclipseProgress = solarEclipseProgress
                )

                // Live Celestial Status Pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.pillBg)
                        .border(1.dp, colors.chipBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = if (sunStatus.isDaytime) {
                                "${sunStatus.statusSummary} • Mặt trăng: ${moonPhase.phaseNameVi}"
                            } else {
                                "${moonArcStatus.statusLabel} • ${moonArcStatus.directionLabel}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.accent
                        )
                        Text(
                            text = if (sunStatus.isDaytime) {
                                "Bình minh ${sunStatus.sunriseText} • Hoàng hôn ${sunStatus.sunsetText} • Trăng sáng ${moonPhase.illuminationPercent}%"
                            } else {
                                "${moonPhase.phaseNameVi} • Chiếu sáng ${moonPhase.illuminationPercent}% • Ngày ${moonPhase.lunarDay} Âm lịch"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText
                        )
                    }
                }

                HorizontalDivider(color = colors.divider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MoonPhaseCanvas(info = moonPhase)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = moonPhase.phaseNameVi,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.primaryText
                        )
                        Text(
                            text = "Ngày ${moonPhase.lunarDay} ÂL • Sáng ${moonPhase.illuminationPercent}% • ${moonArcStatus.directionLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.secondaryText
                        )
                        Text(
                            text = "Trăng mọc ${moonArcStatus.moonriseText} • Trăng lặn ${moonArcStatus.moonsetText}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                    }
                }

                val shownEclipse = eclipseAlert ?: nextEclipse
                if (shownEclipse != null) {
                    val isImminent = eclipseAlert != null
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isImminent) colors.warning.copy(alpha = 0.16f) else colors.pillBg
                            )
                            .border(
                                1.dp,
                                if (isImminent) colors.warning.copy(alpha = 0.55f) else colors.chipBorder,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isImminent) "Sắp diễn ra • ${shownEclipse.badgeText}" else "Thiên thực kế tiếp: ${shownEclipse.badgeText}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isImminent) colors.warning else colors.accent
                            )
                            Text(
                                text = shownEclipse.event.visibilityNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.secondaryText
                            )
                        }
                        if (isImminent) {
                            LiquidGlassButton(
                                text = "Nhắc tôi",
                                onClick = {
                                    val ok = CelestialTracker.scheduleEclipseReminder(context, shownEclipse)
                                    Toast.makeText(
                                        context,
                                        if (ok) "Đã đặt nhắc trước 30 phút cực đại ${shownEclipse.event.kind.labelVi}."
                                        else "Không thể đặt lời nhắc trên thiết bị này.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                leadingIcon = Icons.Rounded.NotificationsActive,
                                tintColor = colors.warning,
                                cornerRadius = 12.dp,
                                minHeight = 48.dp,
                                modifier = Modifier.testTag("weather_eclipse_remind_btn")
                            )
                        }
                    }
                }
            }
        }

        // 2. Global & Post-Merger Ward/Commune Location Card
        item(key = "general_location_picker") {
            WeatherSectionCard(
                title = "Vị trí",
                subtitle = "Tìm xã/phường Việt Nam sau sáp nhập hoặc thành phố toàn cầu"
            ) {
                LiquidGlassButton(
                    text = "Chọn thành phố toàn cầu & đã lưu",
                    onClick = { showGlobalPicker = true },
                    leadingIcon = Icons.Rounded.Public,
                    tintColor = colors.accentAlt,
                    cornerRadius = 16.dp,
                    minHeight = 48.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_open_global_picker_button")
                )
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
                                        text = if (!city.countryCode.equals("VN", true) && city.flagEmoji.isNotBlank()) {
                                            "${city.flagEmoji} ${city.name}"
                                        } else city.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.primaryText
                                    )
                                    if (city.compactSubtitle.isNotBlank()) {
                                        Text(
                                            text = city.compactSubtitle,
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

        // 5. 10-Day Forecast with Xiaomi-style Gradient Temperature Range Bars
        if (!weather?.daily.isNullOrEmpty()) {
            item(key = "general_daily_10") {
                val dailyList = weather?.daily.orEmpty()
                val globalMin = remember(dailyList) { dailyList.minOfOrNull { it.tempMinC } ?: 0.0 }
                val globalMax = remember(dailyList) { dailyList.maxOfOrNull { it.tempMaxC } ?: 40.0 }
                val tempSpan = (globalMax - globalMin).coerceAtLeast(1.0)
                WeatherSectionCard(
                    title = "Dự báo 10 ngày tới",
                    subtitle = "Thanh biên độ nhiệt độ thấp/cao & khả năng mưa"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dailyList.forEachIndexed { idx, d ->
                            val startFrac = ((d.tempMinC - globalMin) / tempSpan).toFloat().coerceIn(0f, 0.92f)
                            val endFrac = ((d.tempMaxC - globalMin) / tempSpan).toFloat().coerceIn(startFrac + 0.08f, 1f)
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
                                    modifier = Modifier.width(76.dp)
                                )
                                Text(
                                    text = WeatherRepository.weatherEmoji(d.weatherCode),
                                    fontSize = 18.sp,
                                    modifier = Modifier.width(26.dp)
                                )
                                Text(
                                    text = "${d.precipitationProbMax}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.accent,
                                    modifier = Modifier.width(34.dp)
                                )
                                Text(
                                    text = "${d.tempMinC.toInt()}°",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.secondaryText,
                                    modifier = Modifier.width(30.dp)
                                )
                                // Sleek horizontal temperature range bar
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .padding(horizontal = 4.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(colors.sliderInactive)
                                ) {
                                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
                                        val x0 = size.width * startFrac
                                        val x1 = (size.width * endFrac).coerceAtLeast(x0 + 8f)
                                        drawRoundRect(
                                            brush = Brush.horizontalGradient(
                                                listOf(Color(0xFF38BDF8), Color(0xFFFBBF24), Color(0xFFF97316))
                                            ),
                                            topLeft = androidx.compose.ui.geometry.Offset(x0, 0f),
                                            size = androidx.compose.ui.geometry.Size(x1 - x0, size.height),
                                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                                        )
                                    }
                                }
                                Text(
                                    text = "${d.tempMaxC.toInt()}°",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primaryText,
                                    modifier = Modifier.padding(start = 6.dp)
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

    if (showGlobalPicker) {
        GlobalCityPickerModal(
            currentLocationLabel = savedLocationLabel,
            savedLocations = savedLocations,
            onDismiss = { showGlobalPicker = false },
            onSelectCity = { city -> onSelectCity(city) },
            onUseCurrentLocation = { triggerManualGps() },
            onRemoveSavedLocation = onRemoveSavedLocation
        )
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
