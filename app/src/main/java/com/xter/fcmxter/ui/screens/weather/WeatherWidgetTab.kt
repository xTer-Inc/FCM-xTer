package com.xter.fcmxter.ui.screens.weather

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.calendar.LunarConverter
import com.xter.fcmxter.ui.components.LiquidGlassButton
import com.xter.fcmxter.weather.CelestialTracker
import com.xter.fcmxter.weather.RealisticCelestialRenderer
import com.xter.fcmxter.weather.WeatherData
import com.xter.fcmxter.weather.WeatherRepository
import com.xter.fcmxter.weather.WeatherWidgetConfig
import com.xter.fcmxter.weather.WidgetAlignment
import com.xter.fcmxter.weather.WidgetLayoutType
import com.xter.fcmxter.weather.WidgetStylePreset
import com.xter.fcmxter.widget.WidgetRenderEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone

/**
 * Tab 1 — Widget: Live Preview across all 8 widget layouts & 8 synced themes with crisp
 * vector weather icons and photorealistic Moon Phase / Eclipse preview, one-tap pin button,
 * granular visibility toggles, refresh interval, and GPS sync toggle.
 */
@Composable
fun WeatherWidgetTab(
    config: WeatherWidgetConfig,
    weather: WeatherData?,
    isEmbeddedTab: Boolean = false,
    onUpdateConfig: ((WeatherWidgetConfig) -> WeatherWidgetConfig) -> Unit,
    onPinWidget: () -> Unit
) {
    val colors = rememberWeatherColors()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isEmbeddedTab) 116.dp + navBottom else 36.dp

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_widget_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Real-time Live Preview
        item(key = "widget_preview") {
            WeatherSectionCard(
                title = "Xem trước trực tiếp",
                subtitle = "Chạm giờ → Đồng hồ • Chạm ngày/âm → Lịch • Chạm thời tiết → Thời tiết"
            ) {
                WidgetLivePreviewCard(config = config, weather = weather)

                // Layout quick switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetLayoutType.entries.forEach { layout ->
                        val selected = config.layoutType == layout
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) colors.selectedChipBg else colors.chipBg)
                                .border(
                                    1.dp,
                                    if (selected) colors.selectedChipBorder else colors.chipBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable {
                                    onUpdateConfig {
                                        it.copy(
                                            layoutType = layout,
                                            useFlipClock = layout == WidgetLayoutType.FLIP_CLOCK
                                        )
                                    }
                                }
                                .padding(horizontal = 13.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = layout.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.accent else colors.primaryText
                            )
                        }
                    }
                }

                LiquidGlassButton(
                    text = "Ghim widget lên màn hình chính",
                    onClick = onPinWidget,
                    leadingIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    tintColor = colors.accent,
                    cornerRadius = 16.dp,
                    minHeight = 50.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_pin_widget_button")
                )
            }
        }

        // Visibility Toggles
        item(key = "widget_visibility") {
            WeatherSectionCard(
                title = "Thành phần hiển thị",
                subtitle = "Bật/tắt độc lập từng mục trên widget"
            ) {
                WeatherToggleRow(
                    title = "Đồng hồ số",
                    subtitle = "Chạm vùng giờ để mở Đồng hồ hệ thống",
                    checked = config.showClock,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(showClock = v) } }
                )
                WeatherToggleRow(
                    title = "Định dạng 24 giờ",
                    subtitle = if (config.is24Hour) "Đang dùng 24h (VD: 14:30)" else "Đang dùng 12h (VD: 02:30)",
                    checked = config.is24Hour,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(is24Hour = v) } }
                )
                WeatherToggleRow(
                    title = "Thẻ lật đồng hồ (Flip Clock)",
                    subtitle = "Hiển thị đồng hồ dạng thẻ lật cổ điển",
                    checked = config.useFlipClock,
                    onCheckedChange = { v ->
                        onUpdateConfig {
                            it.copy(
                                useFlipClock = v,
                                layoutType = if (v) WidgetLayoutType.FLIP_CLOCK else WidgetLayoutType.LARGE_4X2
                            )
                        }
                    }
                )
                WeatherToggleRow(
                    title = "Ngày Dương lịch & thứ tiếng Việt",
                    subtitle = "T2 .. CN theo múi giờ Việt Nam",
                    checked = config.showSolarDate,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(showSolarDate = v) } }
                )
                WeatherToggleRow(
                    title = "Ngày Âm lịch Việt Nam (UTC+7)",
                    subtitle = "Thuật toán thiên văn Hồ Ngọc Đức + đối chiếu Xiaomi",
                    checked = config.showLunarDate,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(showLunarDate = v) } }
                )
                WeatherToggleRow(
                    title = "Hiển thị Can Chi",
                    subtitle = "Ví dụ: Bính Ngọ khi đủ không gian",
                    checked = config.showCanChi,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(showCanChi = v) } }
                )
                WeatherToggleRow(
                    title = "Nhiệt độ hiện tại",
                    checked = config.showTemperature,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(showTemperature = v) } }
                )
                WeatherToggleRow(
                    title = "Biểu tượng thời tiết",
                    checked = config.showWeatherIcon,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(showWeatherIcon = v) } }
                )
                WeatherToggleRow(
                    title = "Tên vị trí / tình trạng",
                    checked = config.showLocation,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(showLocation = v) } },
                    showDivider = false
                )
            }
        }

        // Refresh Interval & GPS Sync
        item(key = "widget_sync") {
            WeatherSectionCard(
                title = "Đồng bộ & Cập nhật",
                subtitle = "Tối ưu pin và độ chính xác theo vị trí"
            ) {
                Text(
                    text = "Chu kỳ tự làm mới dữ liệu Open-Meteo",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primaryText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val options = listOf(15 to "15p", 30 to "30p", 60 to "60p", 0 to "Thủ công")
                    options.forEach { (mins, label) ->
                        val selected = config.refreshIntervalMinutes == mins
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) colors.selectedChipBg else colors.chipBg)
                                .border(
                                    1.dp,
                                    if (selected) colors.selectedChipBorder else colors.chipBorder,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { onUpdateConfig { it.copy(refreshIntervalMinutes = mins) } },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.accent else colors.primaryText
                            )
                        }
                    }
                }
                WeatherToggleRow(
                    title = "Tự động đồng bộ GPS",
                    subtitle = "Lấy vị trí mới nhất hoặc dùng tọa độ đã lưu",
                    checked = config.autoGpsSync,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(autoGpsSync = v) } },
                    showDivider = false
                )
            }
        }
    }
}

@Composable
internal fun WidgetLivePreviewCard(
    config: WeatherWidgetConfig,
    weather: WeatherData?
) {
    val primaryColor = remember(config.primaryTextColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(config.primaryTextColorHex)) }
            .getOrDefault(Color.White)
    }
    val secondaryColor = remember(config.secondaryTextColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(config.secondaryTextColorHex)) }
            .getOrDefault(Color(0xFFD1D5DB))
    }
    val accentColor = remember(config.accentTextColorHex) {
        runCatching { Color(android.graphics.Color.parseColor(config.accentTextColorHex)) }
            .getOrDefault(Color(0xFF38BDF8))
    }

    val cal = remember { Calendar.getInstance(TimeZone.getTimeZone("Asia/Ho_Chi_Minh")) }
    val dd = cal.get(Calendar.DAY_OF_MONTH)
    val mm = cal.get(Calendar.MONTH) + 1
    val yy = cal.get(Calendar.YEAR)
    val wd = WeatherRepository.vietnameseWeekdayShort(cal.get(Calendar.DAY_OF_WEEK))
    val lunar = remember(dd, mm, yy) { LunarConverter.convertSolar2Lunar(dd, mm, yy) }
    val yearCanChi = remember(lunar.year) { LunarConverter.getYearCanChi(lunar.year) }

    val tzId = weather?.timezoneId?.takeIf { it.isNotBlank() } ?: "Asia/Ho_Chi_Minh"
    val sunStatus = remember(weather?.sunriseToday, weather?.sunsetToday, tzId) {
        CelestialTracker.computeSunStatus(
            sunrise = weather?.sunriseToday.orEmpty(),
            sunset = weather?.sunsetToday.orEmpty(),
            timezoneId = tzId
        )
    }
    val moonInfo = remember(dd, mm, yy) { CelestialTracker.computeMoonPhase() }
    val solarEclipseProgress = remember(dd, mm, yy) { CelestialTracker.getActiveSolarEclipseProgress() }
    val isNight = !sunStatus.isDaytime
    val weatherCode = weather?.weatherCode ?: 1
    val humidity = weather?.humidityPercent ?: 65
    val locationKey = weather?.cityName?.takeIf { it.isNotBlank() } ?: "TP. Hồ Chí Minh"

    // True WYSIWYG base bitmap + live 8-frame crossfade playback when Widget dynamic effects are enabled
    val staticSkyBitmap = remember(
        config.preset,
        config.layoutType,
        config.backgroundOpacity,
        config.cornerRadiusDp,
        config.backgroundColorHex,
        config.showWidgetCelestial,
        config.widgetMoonSizeDp,
        config.widgetSunSizeDp,
        config.widgetCelestialPosition,
        weatherCode,
        sunStatus.skyTime,
        moonInfo.lunarDay,
        moonInfo.illuminationPercent,
        solarEclipseProgress,
        humidity,
        locationKey
    ) {
        WidgetRenderEngine.renderBackgroundBitmap(
            config = config,
            weatherCode = weatherCode,
            skyTime = sunStatus.skyTime,
            locationKey = locationKey,
            humidityPercent = humidity,
            moonPhase = moonInfo,
            solarEclipseProgress = solarEclipseProgress,
            isFlipFrame = false,
            frameIndex = 0
        ).asImageBitmap()
    }

    var animatedFrames by remember { mutableStateOf<List<androidx.compose.ui.graphics.ImageBitmap>>(emptyList()) }
    var activeFrameIdx by remember { mutableIntStateOf(0) }
    var nextFrameIdx by remember { mutableIntStateOf(1) }
    val frameBlend = remember { Animatable(0f) }

    LaunchedEffect(
        config.enableWidgetDynamicEffects,
        config.preset,
        config.layoutType,
        config.backgroundOpacity,
        config.cornerRadiusDp,
        config.backgroundColorHex,
        config.showWidgetCelestial,
        config.widgetMoonSizeDp,
        config.widgetSunSizeDp,
        config.widgetCelestialPosition,
        weatherCode,
        sunStatus.skyTime,
        moonInfo.lunarDay,
        moonInfo.illuminationPercent,
        solarEclipseProgress,
        humidity,
        locationKey
    ) {
        if (!config.enableWidgetDynamicEffects) {
            animatedFrames = emptyList()
            return@LaunchedEffect
        }
        val rendered = withContext(Dispatchers.Default) {
            (0 until WidgetRenderEngine.FLIP_FRAME_COUNT).map { idx ->
                WidgetRenderEngine.renderBackgroundBitmap(
                    config = config,
                    weatherCode = weatherCode,
                    skyTime = sunStatus.skyTime,
                    locationKey = locationKey,
                    humidityPercent = humidity,
                    moonPhase = moonInfo,
                    solarEclipseProgress = solarEclipseProgress,
                    isFlipFrame = true,
                    frameIndex = idx
                ).asImageBitmap()
            }
        }
        animatedFrames = rendered
    }

    LaunchedEffect(config.enableWidgetDynamicEffects, animatedFrames) {
        if (!config.enableWidgetDynamicEffects || animatedFrames.size < 2) return@LaunchedEffect
        while (true) {
            delay(150L)
            nextFrameIdx = (activeFrameIdx + 1) % animatedFrames.size
            frameBlend.snapTo(0f)
            frameBlend.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 950, easing = LinearEasing)
            )
            activeFrameIdx = nextFrameIdx
            frameBlend.snapTo(0f)
        }
    }

    val alreadyCompositedInSky = WidgetRenderEngine.shouldCompositeCelestialInBackground(config)
    val moonPreviewBitmap = remember(moonInfo.lunarDay, moonInfo.illuminationPercent) {
        RealisticCelestialRenderer.renderMoonBitmap(moonInfo, sizePx = 128, includeHalo = true).asImageBitmap()
    }

    val hour = if (config.is24Hour) {
        cal.get(Calendar.HOUR_OF_DAY)
    } else {
        cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
    }
    val minute = cal.get(Calendar.MINUTE)
    val hh = hour.toString().padStart(2, '0')
    val min = minute.toString().padStart(2, '0')

    val align = when (config.alignment) {
        WidgetAlignment.LEFT -> Alignment.Start
        WidgetAlignment.CENTER -> Alignment.CenterHorizontally
        WidgetAlignment.RIGHT -> Alignment.End
    }

    val corner = config.cornerRadiusDp.coerceIn(0, 36).dp
    val showFlip = config.useFlipClock || config.layoutType == WidgetLayoutType.FLIP_CLOCK
    val showWeek = config.layoutType == WidgetLayoutType.WEEK_COMPACT ||
        config.layoutType == WidgetLayoutType.WEEK_WEATHER
    val show4x3 = config.layoutType == WidgetLayoutType.LARGE_4X3
    val show4x4 = config.layoutType == WidgetLayoutType.LARGE_4X4
    val showExtended = show4x3 || show4x4 || showWeek || config.layoutType == WidgetLayoutType.LARGE_4X2

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1D4ED8), Color(0xFF7C3AED), Color(0xFF0F172A))
                )
            )
            .padding(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(corner))
        ) {
            if (config.enableWidgetDynamicEffects && animatedFrames.size >= 2) {
                val baseFrame = animatedFrames[activeFrameIdx % animatedFrames.size]
                val incomingFrame = animatedFrames[nextFrameIdx % animatedFrames.size]
                Image(
                    bitmap = baseFrame,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.matchParentSize()
                )
                Image(
                    bitmap = incomingFrame,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    alpha = frameBlend.value,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                Image(
                    bitmap = staticSkyBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.matchParentSize()
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showFlip && config.showClock) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlipPreviewTile(digits = hh, color = primaryColor)
                        Text(
                            text = ":",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            color = secondaryColor,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                        FlipPreviewTile(digits = min, color = primaryColor)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = align
                    ) {
                        if (!showFlip && config.showClock) {
                            val clockSp = when (config.layoutType) {
                                WidgetLayoutType.SMALL -> config.clockFontSizeSp.coerceIn(22, 30).sp
                                WidgetLayoutType.COMPACT -> config.clockFontSizeSp.coerceIn(26, 36).sp
                                else -> config.clockFontSizeSp.coerceIn(30, 46).sp
                            }
                            Text(
                                text = "$hh:$min",
                                fontSize = clockSp,
                                fontWeight = if (config.clockBold) FontWeight.Bold else FontWeight.Normal,
                                color = primaryColor,
                                lineHeight = (clockSp.value + 2f).sp
                            )
                        }
                        if (config.showSolarDate) {
                            Text(
                                text = if (config.layoutType == WidgetLayoutType.SMALL) "$wd, $dd/$mm" else "$wd, $dd tháng $mm",
                                fontSize = config.lunarFontSizeSp.coerceIn(10, 15).sp,
                                color = secondaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (config.showLunarDate) {
                            Text(
                                text = buildString {
                                    append(if (config.layoutType == WidgetLayoutType.SMALL) "ÂL " else "Âm lịch ")
                                    append("${lunar.day}/${lunar.month}${if (lunar.isLeap) "N" else ""}")
                                    if (config.showCanChi && config.layoutType != WidgetLayoutType.SMALL) {
                                        append(" • $yearCanChi")
                                    }
                                },
                                fontSize = config.lunarFontSizeSp.coerceIn(10, 15).sp,
                                lineHeight = (config.lunarFontSizeSp.coerceIn(10, 15) + 4).sp,
                                fontWeight = if (config.lunarBold) FontWeight.Bold else FontWeight.Medium,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(start = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (config.showWidgetCelestial && !alreadyCompositedInSky && config.showWeatherIcon &&
                                (isNight || config.preset == WidgetStylePreset.COSMIC_DARK)
                            ) {
                                Image(
                                    bitmap = moonPreviewBitmap,
                                    contentDescription = moonInfo.phaseNameVi,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            if (config.showWeatherIcon) {
                                Image(
                                    painter = painterResource(
                                        WeatherRepository.weatherDrawableRes(weatherCode, isNight = isNight)
                                    ),
                                    contentDescription = "Biểu tượng thời tiết",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(if (showExtended) 34.dp else 28.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            if (config.showTemperature) {
                                val heroTempSp = when (config.layoutType) {
                                    WidgetLayoutType.SMALL -> (config.weatherFontSizeSp + 4).coerceIn(20, 26).sp
                                    WidgetLayoutType.COMPACT -> (config.weatherFontSizeSp + 6).coerceIn(22, 30).sp
                                    WidgetLayoutType.LARGE_4X4 -> (config.weatherFontSizeSp + 14).coerceIn(30, 40).sp
                                    else -> (config.weatherFontSizeSp + 10).coerceIn(26, 36).sp
                                }
                                Text(
                                    text = weather?.let { "${it.currentTempC.toInt()}°" } ?: "25°",
                                    fontSize = heroTempSp,
                                    fontWeight = if (config.weatherBold) FontWeight.Bold else FontWeight.Medium,
                                    color = primaryColor
                                )
                            }
                        }
                        if (showExtended) {
                            Text(
                                text = weather?.let { WeatherRepository.weatherConditionLabel(it.weatherCode) } ?: "Ít mây",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = secondaryColor,
                                maxLines = 1
                            )
                        }
                        if (config.showLocation && config.layoutType != WidgetLayoutType.SMALL) {
                            Text(
                                text = locationKey,
                                fontSize = 10.5.sp,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }

                // Metrics + Hourly strip for 4x3 & 4x4 previews
                if (show4x3 || show4x4) {
                    val metricsStr = weather?.let {
                        val base = "Cảm giác ${it.apparentTempC.toInt()}° • Độ ẩm ${it.humidityPercent}% • Gió ${it.windSpeedKmh.toInt()} km/h"
                        if (show4x4) "$base • UV ${it.uvIndexNow.toInt()}" else base
                    } ?: "Cảm giác 27° • Độ ẩm 68% • Gió 10 km/h"
                    Text(
                        text = metricsStr,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (i in 0 until 5) {
                            val hSlot = weather?.hourly?.getOrNull(i)
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = hSlot?.timeLabel ?: "${((cal.get(Calendar.HOUR_OF_DAY) + i) % 24).toString().padStart(2, '0')}h",
                                    fontSize = 9.5.sp,
                                    color = if (i == 0) accentColor else secondaryColor
                                )
                                Image(
                                    painter = painterResource(
                                        WeatherRepository.weatherDrawableRes(hSlot?.weatherCode ?: weatherCode, isNight = isNight)
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = hSlot?.let { "${it.tempC.toInt()}°" } ?: "26°",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryColor
                                )
                            }
                        }
                    }
                }

                // 5-Day Forecast strip for 4x4 preview
                if (show4x4) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (i in 0 until 5) {
                            val dSlot = weather?.daily?.getOrNull(i)
                            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (i == 0) "Nay" else (dSlot?.weekdayShort ?: WeatherRepository.vietnameseWeekdayShort(c.get(Calendar.DAY_OF_WEEK))),
                                    fontSize = 9.5.sp,
                                    fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal,
                                    color = if (i == 0) accentColor else secondaryColor
                                )
                                Image(
                                    painter = painterResource(
                                        WeatherRepository.weatherDrawableRes(dSlot?.weatherCode ?: weatherCode, isNight = false)
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = dSlot?.let { "${it.tempMaxC.toInt()}°/${it.tempMinC.toInt()}°" } ?: "28°/21°",
                                    fontSize = 8.5.sp,
                                    color = if (i == 0) primaryColor else secondaryColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (showWeek) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (i in 0 until 7) {
                            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, i) }
                            val forecast = weather?.daily?.getOrNull(i)
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = if (i == 0) "Nay" else WeatherRepository.vietnameseWeekdayShort(c.get(Calendar.DAY_OF_WEEK)),
                                    fontSize = 10.sp,
                                    fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Normal,
                                    color = if (i == 0) accentColor else secondaryColor
                                )
                                if (config.layoutType == WidgetLayoutType.WEEK_WEATHER) {
                                    Image(
                                        painter = painterResource(
                                            WeatherRepository.weatherDrawableRes(forecast?.weatherCode ?: 1, isNight = false)
                                        ),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = forecast?.let { "${it.tempMaxC.toInt()}°/${it.tempMinC.toInt()}°" } ?: "28°/21°",
                                        fontSize = 8.5.sp,
                                        color = if (i == 0) primaryColor else secondaryColor,
                                        maxLines = 1
                                    )
                                } else {
                                    Text(
                                        text = c.get(Calendar.DAY_OF_MONTH).toString(),
                                        fontSize = 11.sp,
                                        fontWeight = if (i == 0) FontWeight.Bold else FontWeight.Medium,
                                        color = if (i == 0) accentColor else primaryColor,
                                        textAlign = TextAlign.Center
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

@Composable
private fun FlipPreviewTile(digits: String, color: Color) {
    val isDarkText = (0.299f * color.red + 0.587f * color.green + 0.114f * color.blue) < 0.45f
    val tileBg = if (isDarkText) Color(0xEAF1F5F9) else Color(0xCC0F172A)
    val tileBorder = if (isDarkText) Color(0x330F172A) else Color.White.copy(alpha = 0.24f)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(tileBg)
            .border(1.dp, tileBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = digits,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}
