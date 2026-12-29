package com.xter.fcmxter.ui.screens.weather

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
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
import com.xter.fcmxter.calendar.PersonalEvent
import com.xter.fcmxter.calendar.PersonalEventsRepository
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.LiquidGlassCircleBackButton
import com.xter.fcmxter.ui.components.LiquidMeshBackground
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import com.xter.fcmxter.weather.CityOption
import com.xter.fcmxter.weather.VietnamLocationResolver
import com.xter.fcmxter.weather.WeatherRefreshWorker
import com.xter.fcmxter.weather.WeatherRepository
import com.xter.fcmxter.weather.WeatherWidgetConfig
import com.xter.fcmxter.widget.xTerWeatherWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class WeatherHubTab(val id: String, val label: String) {
    WIDGET("widget", "Widget"),
    APPEARANCE("appearance", "Giao diện"),
    GENERAL("general", "Chung"),
    CALENDAR("calendar", "Lịch");

    companion object {
        fun fromId(id: String?): WeatherHubTab =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: WIDGET
    }
}

@Immutable
internal data class WeatherContrastColors(
    val isDark: Boolean,
    val primaryText: Color,
    val secondaryText: Color,
    val mutedText: Color,
    val accent: Color,
    val accentAlt: Color,
    val danger: Color,
    val success: Color,
    val warning: Color,
    val chipBg: Color,
    val chipBorder: Color,
    val selectedChipBg: Color,
    val selectedChipBorder: Color,
    val divider: Color,
    val sliderActive: Color,
    val sliderInactive: Color,
    val pillBg: Color,
    val tabTrackBg: Color
)

@Composable
internal fun rememberWeatherColors(): WeatherContrastColors {
    val isDark = LocalLiquidPalette.current.isDark
    return remember(isDark) {
        if (isDark) {
            WeatherContrastColors(
                isDark = true,
                primaryText = Color(0xFFFFFFFF),
                secondaryText = Color(0xFFD1D5DB),
                mutedText = Color(0xFF9CA3AF),
                accent = Color(0xFF38BDF8),
                accentAlt = Color(0xFF60A5FA),
                danger = Color(0xFFF87171),
                success = Color(0xFF34D399),
                warning = Color(0xFFFBBF24),
                chipBg = Color.White.copy(alpha = 0.08f),
                chipBorder = Color.White.copy(alpha = 0.20f),
                selectedChipBg = Color(0xFF38BDF8).copy(alpha = 0.24f),
                selectedChipBorder = Color(0xFF38BDF8).copy(alpha = 0.85f),
                divider = Color.White.copy(alpha = 0.14f),
                sliderActive = Color(0xFF38BDF8),
                sliderInactive = Color.White.copy(alpha = 0.22f),
                pillBg = Color.White.copy(alpha = 0.08f),
                tabTrackBg = Color(0xFF0F172A).copy(alpha = 0.56f)
            )
        } else {
            WeatherContrastColors(
                isDark = false,
                primaryText = Color(0xFF0F172A),
                secondaryText = Color(0xFF334155),
                mutedText = Color(0xFF64748B),
                accent = Color(0xFF0284C7),
                accentAlt = Color(0xFF2563EB),
                danger = Color(0xFFDC2626),
                success = Color(0xFF059669),
                warning = Color(0xFFD97706),
                chipBg = Color(0xFF0F172A).copy(alpha = 0.06f),
                chipBorder = Color(0xFF0F172A).copy(alpha = 0.18f),
                selectedChipBg = Color(0xFF0284C7).copy(alpha = 0.16f),
                selectedChipBorder = Color(0xFF0284C7).copy(alpha = 0.80f),
                divider = Color(0xFF0F172A).copy(alpha = 0.12f),
                sliderActive = Color(0xFF0284C7),
                sliderInactive = Color(0xFF0F172A).copy(alpha = 0.16f),
                pillBg = Color(0xFF0F172A).copy(alpha = 0.05f),
                tabTrackBg = Color(0xFFFFFFFF).copy(alpha = 0.72f)
            )
        }
    }
}

/**
 * 4-tab "Thời tiết" hub designed for both top-level tab embedding (inside LiquidGlassBottomBar)
 * and standalone overlay usage, with strict high-contrast theme-aware colors across every text,
 * icon, chip, switch, slider, forecast row, and calendar cell.
 */
@Composable
fun WeatherHubScreen(
    initialTab: WeatherHubTab = WeatherHubTab.WIDGET,
    isEmbeddedTab: Boolean = false,
    onTabSelected: (WeatherHubTab) -> Unit = {},
    onBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val colors = rememberWeatherColors()
    val scope = rememberCoroutineScope()

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var config by remember { mutableStateOf(WeatherRepository.loadConfig(context)) }
    var weatherData by remember { mutableStateOf(WeatherRepository.loadCachedWeather(context)) }
    var isRefreshing by remember { mutableStateOf(false) }
    var weatherError by remember { mutableStateOf<String?>(null) }
    var personalEvents by remember {
        mutableStateOf(PersonalEventsRepository.sortByCountdown(PersonalEventsRepository.loadAll(context)))
    }
    var savedLocations by remember {
        mutableStateOf(WeatherRepository.loadSavedLocationsList(context))
    }

    if (!isEmbeddedTab && onBack != null) {
        BackHandler(onBack = onBack)
    }

    var widgetPushJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    fun updateConfig(transform: (WeatherWidgetConfig) -> WeatherWidgetConfig) {
        val next = transform(config)
        config = next
        WeatherRepository.saveConfig(context, next)
        WeatherRefreshWorker.schedule(context, next.refreshIntervalMinutes)
        widgetPushJob?.cancel()
        widgetPushJob = scope.launch {
            kotlinx.coroutines.delay(320L)
            withContext(Dispatchers.Default) {
                xTerWeatherWidgetProvider.updateAllWidgets(context)
            }
        }
    }

    fun refreshWeather(
        useGps: Boolean = config.autoFollowLocation,
        overrideCity: CityOption? = null
    ) {
        if (isRefreshing) return
        isRefreshing = true
        weatherError = null
        scope.launch {
            val overrideLoc = overrideCity?.let { Triple(it.latitude, it.longitude, it.name) }
            val result = withContext(Dispatchers.IO) {
                WeatherRepository.fetchWeather(
                    context,
                    useGpsIfEnabled = useGps,
                    overrideLocation = overrideLoc,
                    overrideCountryCode = overrideCity?.countryCode,
                    overrideTimezone = overrideCity?.timezoneId
                )
            }
            isRefreshing = false
            result.onSuccess { data ->
                weatherData = data
                if (overrideCity != null) {
                    savedLocations = WeatherRepository.addSavedLocation(
                        context,
                        overrideCity.copy(timezoneId = data.timezoneId)
                    )
                }
                xTerWeatherWidgetProvider.updateAllWidgets(context)
            }.onFailure { err ->
                weatherError = err.message ?: "Không thể tải dữ liệu Open-Meteo"
            }
        }
    }

    LaunchedEffect(Unit) {
        val cached = weatherData
        if (cached == null || VietnamLocationResolver.isCoarseOrUnaccented(cached.cityName)) {
            refreshWeather(useGps = config.autoFollowLocation)
        }
    }

    val bodyContent: @Composable () -> Unit = {
        val horizontalInsets = WindowInsets.statusBars.only(WindowInsetsSides.Horizontal)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (isEmbeddedTab) {
                        Modifier.windowInsetsPadding(horizontalInsets)
                    } else {
                        Modifier
                            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.displayCutout))
                            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom))
                    }
                ),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
            ) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = 16.dp,
                            top = if (isEmbeddedTab) 6.dp else 10.dp,
                            bottom = 10.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isEmbeddedTab && onBack != null) {
                        LiquidGlassCircleBackButton(
                            onClick = onBack,
                            contentDescription = "Quay lại",
                            modifier = Modifier.testTag("weather_hub_back_button")
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Thời tiết & Lịch Việt",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.primaryText
                        )
                        Text(
                            text = "Open-Meteo • Lịch Âm UTC+7 • Miễn phí 100%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.accent
                        )
                    }
                }

                // 4-Tab Segmented Switcher (Widget | Giao diện | Chung | Lịch)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(colors.tabTrackBg)
                        .border(1.dp, colors.chipBorder, RoundedCornerShape(18.dp))
                        .padding(4.dp)
                        .testTag("weather_hub_tab_bar"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WeatherHubTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) colors.selectedChipBg else Color.Transparent
                                )
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) colors.selectedChipBorder else Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    activeTab = tab
                                    onTabSelected(tab)
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                                .testTag("weather_tab_${tab.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.accent else colors.secondaryText,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Tab Body
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (activeTab) {
                        WeatherHubTab.WIDGET -> WeatherWidgetTab(
                            config = config,
                            weather = weatherData,
                            isEmbeddedTab = isEmbeddedTab,
                            onUpdateConfig = ::updateConfig,
                            onPinWidget = {
                                val pinned = xTerWeatherWidgetProvider.requestPinWidget(context)
                                Toast.makeText(
                                    context,
                                    if (pinned) "Đã gửi yêu cầu ghim widget lên màn hình chính."
                                    else "Launcher không hỗ trợ ghim tự động. Hãy nhấn giữ màn hình chính → Widget → xTer Flow.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        )
                        WeatherHubTab.APPEARANCE -> WeatherAppearanceTab(
                            config = config,
                            weather = weatherData,
                            isEmbeddedTab = isEmbeddedTab,
                            onUpdateConfig = ::updateConfig
                        )
                        WeatherHubTab.GENERAL -> WeatherGeneralTab(
                            config = config,
                            weather = weatherData,
                            savedLocations = savedLocations,
                            isRefreshing = isRefreshing,
                            errorMessage = weatherError,
                            isEmbeddedTab = isEmbeddedTab,
                            onRefresh = { refreshWeather(useGps = false) },
                            onSelectCity = { city -> refreshWeather(useGps = false, overrideCity = city) },
                            onRemoveSavedLocation = { city ->
                                savedLocations = WeatherRepository.removeSavedLocation(context, city)
                            },
                            onUseCurrentLocation = { refreshWeather(useGps = true) },
                            onUpdateConfig = ::updateConfig
                        )
                        WeatherHubTab.CALENDAR -> WeatherCalendarTab(
                            events = personalEvents,
                            isEmbeddedTab = isEmbeddedTab,
                            onSaveEvent = { ev: PersonalEvent ->
                                personalEvents = PersonalEventsRepository.upsert(context, ev)
                                Toast.makeText(context, "Đã lưu sự kiện \"${ev.title}\"", Toast.LENGTH_SHORT).show()
                            },
                            onDeleteEvent = { id: String ->
                                personalEvents = PersonalEventsRepository.delete(context, id)
                                Toast.makeText(context, "Đã xóa sự kiện", Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }

    if (isEmbeddedTab) {
        bodyContent()
    } else {
        LiquidMeshBackground {
            bodyContent()
        }
    }
}

@Composable
internal fun WeatherSectionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = rememberWeatherColors()
    LiquidGlassCard(
        cornerRadius = 24.dp,
        elevated = true,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.primaryText
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.secondaryText
                    )
                }
            }
            content()
        }
    }
}

@Composable
internal fun WeatherToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    showDivider: Boolean = true,
    testTag: String? = null
) {
    val colors = rememberWeatherColors()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primaryText
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedText
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = colors.accent,
                    uncheckedThumbColor = if (colors.isDark) Color(0xFFE2E8F0) else Color(0xFF475569),
                    uncheckedTrackColor = colors.sliderInactive,
                    uncheckedBorderColor = colors.chipBorder
                ),
                modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
            )
        }
        if (showDivider) {
            HorizontalDivider(color = colors.divider)
        }
    }
}
