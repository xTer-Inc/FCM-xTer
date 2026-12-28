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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.calendar.PersonalEvent
import com.xter.fcmxter.calendar.PersonalEventsRepository
import com.xter.fcmxter.weather.CityOption
import com.xter.fcmxter.weather.WeatherData
import com.xter.fcmxter.weather.WeatherRefreshWorker
import com.xter.fcmxter.weather.WeatherRepository
import com.xter.fcmxter.weather.WeatherWidgetConfig
import com.xter.fcmxter.widget.xTerWeatherWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.xter.fcmxter.ui.components.LiquidGlassCard
import com.xter.fcmxter.ui.components.LiquidGlassCircleBackButton
import com.xter.fcmxter.ui.components.LiquidMeshBackground
import com.xter.fcmxter.ui.theme.LocalLiquidPalette

enum class WeatherHubTab(val id: String, val label: String) {
    WIDGET("widget", "Widget"),
    APPEARANCE("appearance", "Giao diện"),
    GENERAL("general", "Thời tiết chung"),
    CALENDAR("calendar", "Lịch");

    companion object {
        fun fromId(id: String?): WeatherHubTab =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: WIDGET
    }
}

/**
 * Full-screen 4-tab "Thời tiết" hub designed to mirror the exact iOS Liquid Glass
 * colors, rounded 24.dp cards, padding, typography, section headers, switches, and
 * row layout of xTer Flow's Profile ("Hồ sơ") screen.
 */
@Composable
fun WeatherHubScreen(
    initialTab: WeatherHubTab = WeatherHubTab.WIDGET,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalLiquidPalette.current
    val scope = rememberCoroutineScope()

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }
    var config by remember { mutableStateOf(WeatherRepository.loadConfig(context)) }
    var weatherData by remember { mutableStateOf(WeatherRepository.loadCachedWeather(context)) }
    var isRefreshing by remember { mutableStateOf(false) }
    var weatherError by remember { mutableStateOf<String?>(null) }
    var personalEvents by remember {
        mutableStateOf(PersonalEventsRepository.sortByCountdown(PersonalEventsRepository.loadAll(context)))
    }

    BackHandler(onBack = onBack)

    fun updateConfig(transform: (WeatherWidgetConfig) -> WeatherWidgetConfig) {
        val next = transform(config)
        config = next
        WeatherRepository.saveConfig(context, next)
        WeatherRefreshWorker.schedule(context, next.refreshIntervalMinutes)
        xTerWeatherWidgetProvider.updateAllWidgets(context)
    }

    fun refreshWeather(
        useGps: Boolean = config.autoGpsSync,
        overrideCity: CityOption? = null
    ) {
        if (isRefreshing) return
        isRefreshing = true
        weatherError = null
        scope.launch {
            val overrideLoc = overrideCity?.let { Triple(it.latitude, it.longitude, it.name) }
            val result = withContext(Dispatchers.IO) {
                WeatherRepository.fetchWeather(context, useGpsIfEnabled = useGps, overrideLocation = overrideLoc)
            }
            isRefreshing = false
            result.onSuccess { data ->
                weatherData = data
                xTerWeatherWidgetProvider.updateAllWidgets(context)
            }.onFailure { err ->
                weatherError = err.message ?: "Không thể tải dữ liệu Open-Meteo"
            }
        }
    }

    LaunchedEffect(Unit) {
        if (weatherData == null) {
            refreshWeather()
        }
    }

    val safeTopInsets = WindowInsets.statusBars.union(WindowInsets.displayCutout)
    val navBottomInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)

    LiquidMeshBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(safeTopInsets)
                .windowInsetsPadding(navBottomInsets)
                .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
            ) {
                // Header synced with ProfileScreen sub-pages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassCircleBackButton(
                        onClick = onBack,
                        contentDescription = "Quay lại",
                        modifier = Modifier.testTag("weather_hub_back_button")
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Thời tiết & Lịch Việt",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Open-Meteo • Lịch Âm UTC+7 • Miễn phí 100%",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.accentCyan
                        )
                    }
                }

                // 4-Tab Segmented Switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.glassFill)
                        .border(1.dp, palette.glassBorderMid.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                        .padding(4.dp)
                        .testTag("weather_hub_tab_bar"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WeatherHubTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (selected) palette.accentCyan.copy(alpha = if (palette.isDark) 0.28f else 0.22f)
                                    else androidx.compose.ui.graphics.Color.Transparent
                                )
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) palette.accentCyan.copy(alpha = 0.72f)
                                    else androidx.compose.ui.graphics.Color.Transparent,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { activeTab = tab }
                                .padding(horizontal = 4.dp, vertical = 8.dp)
                                .testTag("weather_tab_${tab.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tab.label,
                                fontSize = if (tab == WeatherHubTab.GENERAL) 11.sp else 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) palette.accentCyan else palette.subtleText,
                                maxLines = 1,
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
                            onUpdateConfig = ::updateConfig
                        )
                        WeatherHubTab.GENERAL -> WeatherGeneralTab(
                            config = config,
                            weather = weatherData,
                            isRefreshing = isRefreshing,
                            errorMessage = weatherError,
                            onRefresh = { refreshWeather(useGps = config.autoGpsSync) },
                            onSelectCity = { city -> refreshWeather(useGps = false, overrideCity = city) },
                            onUseGps = {
                                updateConfig { it.copy(autoGpsSync = true) }
                                refreshWeather(useGps = true)
                            },
                            onUpdateConfig = ::updateConfig
                        )
                        WeatherHubTab.CALENDAR -> WeatherCalendarTab(
                            events = personalEvents,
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
}

@Composable
internal fun WeatherSectionCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalLiquidPalette.current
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
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.subtleText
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
    val palette = LocalLiquidPalette.current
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
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.subtleText
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
            )
        }
        if (showDivider) {
            HorizontalDivider(color = palette.glassBorderMid.copy(alpha = 0.25f))
        }
    }
}
