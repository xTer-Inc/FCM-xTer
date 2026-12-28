package com.xter.fcmxter.ui.screens.weather

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xter.fcmxter.weather.RenderQuality
import com.xter.fcmxter.weather.WeatherData
import com.xter.fcmxter.weather.WeatherWidgetConfig
import com.xter.fcmxter.weather.WidgetAlignment
import com.xter.fcmxter.weather.WidgetCelestialPosition
import com.xter.fcmxter.weather.WidgetIconStyle
import com.xter.fcmxter.weather.WidgetStylePreset

/**
 * Tab 2 — Giao diện: 4 quick style presets, granular dark-styled sliders (opacity, blur, corner radius),
 * text colors (primary/secondary/accent), separate font sizes & weights, icon style, and alignment.
 */
@Composable
fun WeatherAppearanceTab(
    config: WeatherWidgetConfig,
    weather: WeatherData?,
    isEmbeddedTab: Boolean = false,
    onUpdateConfig: ((WeatherWidgetConfig) -> WeatherWidgetConfig) -> Unit
) {
    val colors = rememberWeatherColors()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomPadding = if (isEmbeddedTab) 116.dp + navBottom else 36.dp

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_appearance_tab"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "appearance_preview") {
            WidgetLivePreviewCard(config = config, weather = weather)
        }

        // Quick Presets (8 themes)
        item(key = "appearance_presets") {
            WeatherSectionCard(
                title = "Bộ sưu tập 8 giao diện Widget",
                subtitle = "Chạm để áp dụng ngay — hỗ trợ đồng bộ bầu trời thời tiết trực tiếp"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    WidgetStylePreset.entries.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { preset ->
                                val selected = config.preset == preset
                                val chipBrush = when (preset) {
                                    WidgetStylePreset.DYNAMIC_WEATHER -> Brush.linearGradient(
                                        listOf(Color(0xFF0284C7), Color(0xFF1E3A8A))
                                    )
                                    WidgetStylePreset.COSMIC_DARK -> Brush.linearGradient(
                                        listOf(Color(0xFF060818), Color(0xFF312E81))
                                    )
                                    WidgetStylePreset.SUNSET_GRADIENT -> Brush.linearGradient(
                                        listOf(Color(0xFF4A1942), Color(0xFFC2410C))
                                    )
                                    WidgetStylePreset.CYBER_NEON -> Brush.linearGradient(
                                        listOf(Color(0xFF09061A), Color(0xFF2E1065))
                                    )
                                    else -> {
                                        val bg = runCatching { Color(android.graphics.Color.parseColor(preset.bgColorHex)) }
                                            .getOrDefault(Color(0xFF141828))
                                        Brush.linearGradient(listOf(bg.copy(alpha = 0.92f), bg.copy(alpha = 0.78f)))
                                    }
                                }
                                val chipFg = runCatching { Color(android.graphics.Color.parseColor(preset.primaryColorHex)) }
                                    .getOrDefault(Color.White)
                                val borderColor = when {
                                    selected -> colors.accent
                                    preset == WidgetStylePreset.CYBER_NEON -> Color(0xAA22D3EE)
                                    else -> colors.chipBorder
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 56.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(chipBrush)
                                        .border(
                                            width = if (selected) 2.dp else 1.dp,
                                            color = borderColor,
                                            shape = RoundedCornerShape(16.dp)
                                        )
                                        .clickable {
                                            onUpdateConfig {
                                                it.copy(
                                                    preset = preset,
                                                    backgroundColorHex = preset.bgColorHex,
                                                    backgroundOpacity = preset.opacityPercent,
                                                    blurIntensity = preset.blurIntensity,
                                                    cornerRadiusDp = preset.cornerRadiusDp,
                                                    primaryTextColorHex = preset.primaryColorHex,
                                                    secondaryTextColorHex = preset.secondaryColorHex,
                                                    accentTextColorHex = preset.accentColorHex
                                                )
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = chipFg,
                                        maxLines = 2
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Background Sliders
        item(key = "appearance_bg_sliders") {
            WeatherSectionCard(
                title = "Nền, Độ mờ & Bo góc",
                subtitle = "Tinh chỉnh thủ công theo hình nền màn hình chính"
            ) {
                LabeledSlider(
                    label = "Độ đậm nền: ${config.backgroundOpacity}%",
                    value = config.backgroundOpacity.toFloat(),
                    range = 0f..100f,
                    onChange = { v -> onUpdateConfig { it.copy(backgroundOpacity = v.toInt()) } }
                )
                LabeledSlider(
                    label = "Cường độ làm mờ (Blur): ${config.blurIntensity} px",
                    value = config.blurIntensity.toFloat(),
                    range = 0f..40f,
                    onChange = { v -> onUpdateConfig { it.copy(blurIntensity = v.toInt()) } }
                )
                LabeledSlider(
                    label = "Bo góc: ${config.cornerRadiusDp} dp",
                    value = config.cornerRadiusDp.toFloat(),
                    range = 0f..36f,
                    onChange = { v -> onUpdateConfig { it.copy(cornerRadiusDp = v.toInt()) } }
                )
                WeatherToggleRow(
                    title = "Hiệu ứng thời tiết động 3D",
                    subtitle = "Mây khối FBM 5 tầng, mưa bắn trên số nhiệt độ, giọt nước kính & chớp phân nhánh",
                    checked = config.enable3DWeatherEffects,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(enable3DWeatherEffects = v) } },
                    testTag = "weather_3d_effects_switch"
                )
                Text(
                    text = "Chất lượng hiệu ứng (Render)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primaryText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RenderQuality.entries.forEach { quality ->
                        val selected = config.renderQuality == quality
                        val subtitleTag = when (quality) {
                            RenderQuality.BATTERY_SAVER -> "30fps"
                            RenderQuality.BALANCED -> "60fps"
                            RenderQuality.ULTRA -> "120fps+Gyro"
                        }
                        Column(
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
                                .clickable { onUpdateConfig { it.copy(renderQuality = quality) } }
                                .padding(horizontal = 6.dp, vertical = 8.dp)
                                .testTag("render_quality_${quality.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = quality.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (selected) colors.accent else colors.primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitleTag,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                WeatherToggleRow(
                    title = "Hiệu ứng động trên Widget",
                    subtitle = "Mây khối FBM trôi 6 khung hình mượt mà trên màn hình chính (An toàn bộ nhớ)",
                    checked = config.enableWidgetDynamicEffects,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(enableWidgetDynamicEffects = v) } },
                    showDivider = false,
                    testTag = "weather_widget_dynamic_effects_switch"
                )
            }
        }

        // Dedicated Moon & Sun Widget Controls
        item(key = "appearance_widget_celestial") {
            WeatherSectionCard(
                title = "Mặt trăng & Mặt trời trên Widget",
                subtitle = "Tự động chuyển Mặt trăng (ban đêm) và Mặt trời / Nhật thực (ban ngày)"
            ) {
                WeatherToggleRow(
                    title = "Hiển thị Mặt trăng / Mặt trời",
                    subtitle = if (config.showWidgetCelestial) "Đang bật trên nền trời Widget & Xem trước" else "Đang ẩn khỏi Widget",
                    checked = config.showWidgetCelestial,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(showWidgetCelestial = v) } },
                    showDivider = config.showWidgetCelestial,
                    testTag = "widget_celestial_switch"
                )
                if (config.showWidgetCelestial) {
                    LabeledSlider(
                        label = "Kích thước Mặt trăng (ban đêm): ${config.widgetMoonSizeDp} dp",
                        value = config.widgetMoonSizeDp.toFloat(),
                        range = 24f..96f,
                        onChange = { v ->
                            onUpdateConfig { it.copy(widgetMoonSizeDp = v.toInt().coerceIn(24, 96)) }
                        },
                        testTag = "widget_moon_size_slider"
                    )
                    LabeledSlider(
                        label = "Kích thước Mặt trời (ban ngày): ${config.widgetSunSizeDp} dp",
                        value = config.widgetSunSizeDp.toFloat(),
                        range = 24f..96f,
                        onChange = { v ->
                            onUpdateConfig { it.copy(widgetSunSizeDp = v.toInt().coerceIn(24, 96)) }
                        },
                        testTag = "widget_sun_size_slider"
                    )
                    Text(
                        text = "Vị trí trên Widget",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primaryText
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WidgetCelestialPosition.entries.forEach { pos ->
                            val selected = config.widgetCelestialPosition == pos
                            val displayLabel = if (pos == WidgetCelestialPosition.BEHIND_TEXT) {
                                "Nền chìm"
                            } else pos.label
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
                                    .clickable {
                                        onUpdateConfig { it.copy(widgetCelestialPosition = pos) }
                                    }
                                    .padding(horizontal = 6.dp, vertical = 8.dp)
                                    .testTag("widget_celestial_pos_${pos.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = displayLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colors.accent else colors.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (config.widgetCelestialPosition == WidgetCelestialPosition.BEHIND_TEXT) {
                        Text(
                            text = "Hiển thị chìm sau chữ & đồng hồ với độ mờ dịu mắt.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedText
                        )
                    }
                }
            }
        }

        // Colors
        item(key = "appearance_colors") {
            WeatherSectionCard(
                title = "Màu chữ & Điểm nhấn",
                subtitle = "Tùy chỉnh độc lập cho Giờ, Âm lịch và Nhiệt độ"
            ) {
                ColorSwatchRow(
                    title = "Màu chính (Giờ / Nhiệt độ)",
                    selectedHex = config.primaryTextColorHex,
                    swatches = listOf("#FFFFFF", "#F8FAFC", "#FEF08A", "#BAE6FD", "#0F172A"),
                    onPick = { hex -> onUpdateConfig { it.copy(primaryTextColorHex = hex) } }
                )
                ColorSwatchRow(
                    title = "Màu phụ (Ngày DL / Vị trí)",
                    selectedHex = config.secondaryTextColorHex,
                    swatches = listOf("#CBD5E1", "#E2E8F0", "#94A3B8", "#475569", "#A7F3D0"),
                    onPick = { hex -> onUpdateConfig { it.copy(secondaryTextColorHex = hex) } }
                )
                ColorSwatchRow(
                    title = "Màu nhấn (Âm lịch / Can Chi)",
                    selectedHex = config.accentTextColorHex,
                    swatches = listOf("#38BDF8", "#67E8F9", "#F59E0B", "#FB7185", "#0284C7", "#34D399"),
                    onPick = { hex -> onUpdateConfig { it.copy(accentTextColorHex = hex) } }
                )
            }
        }

        // Typography sizes & weights
        item(key = "appearance_typography") {
            WeatherSectionCard(
                title = "Cỡ chữ & Độ đậm",
                subtitle = "Tách riêng Đồng hồ, Âm lịch và Thời tiết"
            ) {
                LabeledSlider(
                    label = "Cỡ chữ Đồng hồ: ${config.clockFontSizeSp} sp",
                    value = config.clockFontSizeSp.toFloat(),
                    range = 22f..60f,
                    onChange = { v -> onUpdateConfig { it.copy(clockFontSizeSp = v.toInt()) } }
                )
                WeatherToggleRow(
                    title = "In đậm Đồng hồ",
                    checked = config.clockBold,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(clockBold = v) } }
                )
                LabeledSlider(
                    label = "Cỡ chữ Âm lịch: ${config.lunarFontSizeSp} sp",
                    value = config.lunarFontSizeSp.toFloat(),
                    range = 10f..18f,
                    onChange = { v -> onUpdateConfig { it.copy(lunarFontSizeSp = v.toInt()) } }
                )
                WeatherToggleRow(
                    title = "In đậm Âm lịch",
                    checked = config.lunarBold,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(lunarBold = v) } }
                )
                LabeledSlider(
                    label = "Cỡ chữ Nhiệt độ: ${config.weatherFontSizeSp} sp",
                    value = config.weatherFontSizeSp.toFloat(),
                    range = 14f..30f,
                    onChange = { v -> onUpdateConfig { it.copy(weatherFontSizeSp = v.toInt()) } }
                )
                WeatherToggleRow(
                    title = "In đậm Nhiệt độ",
                    checked = config.weatherBold,
                    onCheckedChange = { v -> onUpdateConfig { it.copy(weatherBold = v) } },
                    showDivider = false
                )
            }
        }

        // Icon pack & Alignment
        item(key = "appearance_icon_align") {
            WeatherSectionCard(title = "Biểu tượng & Căn lề") {
                Text(
                    text = "Phong cách biểu tượng thời tiết",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primaryText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetIconStyle.entries.forEach { style ->
                        val selected = config.iconStyle == style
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
                                .clickable { onUpdateConfig { it.copy(iconStyle = style) } },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = style.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.accent else colors.primaryText
                            )
                        }
                    }
                }

                Text(
                    text = "Căn lề nội dung",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primaryText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetAlignment.entries.forEach { al ->
                        val selected = config.alignment == al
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
                                .clickable { onUpdateConfig { it.copy(alignment = al) } },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = al.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) colors.accent else colors.primaryText
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    testTag: String? = null
) {
    val colors = rememberWeatherColors()
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.primaryText
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = if (colors.isDark) Color(0xFFFFFFFF) else colors.accent,
                activeTrackColor = colors.sliderActive,
                inactiveTrackColor = colors.sliderInactive
            ),
            modifier = Modifier
                .fillMaxWidth()
                .let { mod -> if (testTag != null) mod.testTag(testTag) else mod }
        )
    }
}

@Composable
private fun ColorSwatchRow(
    title: String,
    selectedHex: String,
    swatches: List<String>,
    onPick: (String) -> Unit
) {
    val colors = rememberWeatherColors()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.primaryText
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            swatches.forEach { hex ->
                val color = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(Color.White)
                val selected = hex.equals(selectedHex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onPick(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) colors.accent else colors.chipBorder,
                                shape = CircleShape
                            )
                    )
                }
            }
        }
    }
}
