package com.xter.fcmxter.weather

enum class WidgetLayoutType(val id: String, val label: String, val shortLabel: String) {
    SMALL("small", "Nhỏ (2×1)", "Nhỏ"),
    COMPACT("compact", "Gọn (4×1)", "Gọn"),
    LARGE_4X2("large_4x2", "Lớn (4×2)", "4×2"),
    LARGE_4X3("large_4x3", "Lớn (4×3)", "4×3"),
    LARGE_4X4("large_4x4", "Lớn (4×4)", "4×4"),
    WEEK_COMPACT("week_compact", "Tuần gọn", "Tuần"),
    WEEK_WEATHER("week_weather", "Tuần + thời tiết", "Tuần+TT"),
    FLIP_CLOCK("flip_clock", "Thẻ lật đồng hồ (Flip Clock)", "Flip");

    companion object {
        fun fromId(id: String?): WidgetLayoutType =
            entries.firstOrNull { it.id == id } ?: LARGE_4X2
    }
}

enum class WidgetStylePreset(
    val id: String,
    val label: String,
    val bgColorHex: String,
    val opacityPercent: Int,
    val blurIntensity: Int,
    val cornerRadiusDp: Int,
    val primaryColorHex: String,
    val secondaryColorHex: String,
    val accentColorHex: String
) {
    SOFT_GLASS(
        id = "soft_glass",
        label = "Kính mờ Soft Glass",
        bgColorHex = "#141828",
        opacityPercent = 64,
        blurIntensity = 24,
        cornerRadiusDp = 24,
        primaryColorHex = "#FFFFFF",
        secondaryColorHex = "#CBD5E1",
        accentColorHex = "#38BDF8"
    ),
    DYNAMIC_WEATHER(
        id = "dynamic_weather",
        label = "Bầu trời động (Theo thời tiết)",
        bgColorHex = "#0F294A",
        opacityPercent = 82,
        blurIntensity = 22,
        cornerRadiusDp = 26,
        primaryColorHex = "#FFFFFF",
        secondaryColorHex = "#E0F2FE",
        accentColorHex = "#7DD3FC"
    ),
    COSMIC_DARK(
        id = "cosmic_dark",
        label = "Đêm Thiên văn (Cosmic Dark)",
        bgColorHex = "#090B1E",
        opacityPercent = 90,
        blurIntensity = 18,
        cornerRadiusDp = 26,
        primaryColorHex = "#F8FAFC",
        secondaryColorHex = "#C7D2FE",
        accentColorHex = "#93C5FD"
    ),
    MINIMAL_TRANSPARENT(
        id = "minimal_transparent",
        label = "Tối giản trong suốt",
        bgColorHex = "#0B0F1A",
        opacityPercent = 12,
        blurIntensity = 0,
        cornerRadiusDp = 20,
        primaryColorHex = "#FFFFFF",
        secondaryColorHex = "#E2E8F0",
        accentColorHex = "#67E8F9"
    ),
    HYPEROS_DARK(
        id = "hyperos_dark",
        label = "Nền tối HyperOS",
        bgColorHex = "#0E1016",
        opacityPercent = 88,
        blurIntensity = 18,
        cornerRadiusDp = 28,
        primaryColorHex = "#F8FAFC",
        secondaryColorHex = "#94A3B8",
        accentColorHex = "#60A5FA"
    ),
    CLEAN_LIGHT(
        id = "clean_light",
        label = "Sáng thanh lịch",
        bgColorHex = "#F8FAFC",
        opacityPercent = 90,
        blurIntensity = 16,
        cornerRadiusDp = 24,
        primaryColorHex = "#0F172A",
        secondaryColorHex = "#475569",
        accentColorHex = "#0284C7"
    ),
    SUNSET_GRADIENT(
        id = "sunset_gradient",
        label = "Hoàng hôn Gradient",
        bgColorHex = "#4A1942",
        opacityPercent = 84,
        blurIntensity = 20,
        cornerRadiusDp = 26,
        primaryColorHex = "#FFF7ED",
        secondaryColorHex = "#FED7AA",
        accentColorHex = "#FBBF24"
    ),
    CYBER_NEON(
        id = "cyber_neon",
        label = "Cyber Neon",
        bgColorHex = "#0B081B",
        opacityPercent = 92,
        blurIntensity = 20,
        cornerRadiusDp = 24,
        primaryColorHex = "#ECFEFF",
        secondaryColorHex = "#A5F3FC",
        accentColorHex = "#22D3EE"
    );

    companion object {
        fun fromId(id: String?): WidgetStylePreset =
            entries.firstOrNull { it.id == id } ?: SOFT_GLASS
    }
}

enum class WidgetAlignment(val id: String, val label: String) {
    LEFT("left", "Trái"),
    CENTER("center", "Giữa"),
    RIGHT("right", "Phải");

    companion object {
        fun fromId(id: String?): WidgetAlignment =
            entries.firstOrNull { it.id == id } ?: LEFT
    }
}

enum class WidgetIconStyle(val id: String, val label: String) {
    COLORFUL("colorful", "Màu sắc"),
    OUTLINE("outline", "Tối giản"),
    MONO("mono", "Đơn sắc");

    companion object {
        fun fromId(id: String?): WidgetIconStyle =
            entries.firstOrNull { it.id == id } ?: COLORFUL
    }
}

enum class RenderQuality(
    val id: String,
    val label: String,
    val targetFps: Int,
    val particleScale: Float
) {
    BATTERY_SAVER("battery_saver", "Tiết kiệm pin", 30, 0.50f),
    BALANCED("balanced", "Cân bằng", 60, 0.85f),
    ULTRA("ultra", "Siêu mượt (Ultra)", 120, 1.0f);

    companion object {
        fun fromId(id: String?): RenderQuality =
            entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

enum class WidgetCelestialPosition(val id: String, val label: String) {
    TOP_CENTER("top_center", "Giữa trên"),
    TOP_RIGHT("top_right", "Phải trên"),
    BEHIND_TEXT("behind_text", "Nền chìm");

    companion object {
        fun fromId(id: String?): WidgetCelestialPosition =
            entries.firstOrNull { it.id == id } ?: TOP_RIGHT
    }
}

data class WeatherWidgetConfig(
    val layoutType: WidgetLayoutType = WidgetLayoutType.LARGE_4X2,
    val preset: WidgetStylePreset = WidgetStylePreset.SOFT_GLASS,
    val showClock: Boolean = true,
    val is24Hour: Boolean = true,
    val useFlipClock: Boolean = false,
    val showSolarDate: Boolean = true,
    val showLunarDate: Boolean = true,
    val showCanChi: Boolean = true,
    val showTemperature: Boolean = true,
    val showWeatherIcon: Boolean = true,
    val showLocation: Boolean = true,
    val refreshIntervalMinutes: Int = 30, // 0 = manual, 15, 30, 60
    val autoGpsSync: Boolean = true,
    val backgroundColorHex: String = "#141828",
    val backgroundOpacity: Int = 64,
    val blurIntensity: Int = 24,
    val cornerRadiusDp: Int = 24,
    val primaryTextColorHex: String = "#FFFFFF",
    val secondaryTextColorHex: String = "#CBD5E1",
    val accentTextColorHex: String = "#38BDF8",
    val clockFontSizeSp: Int = 42,
    val lunarFontSizeSp: Int = 13,
    val weatherFontSizeSp: Int = 18,
    val clockBold: Boolean = true,
    val lunarBold: Boolean = false,
    val weatherBold: Boolean = true,
    val iconStyle: WidgetIconStyle = WidgetIconStyle.COLORFUL,
    val alignment: WidgetAlignment = WidgetAlignment.LEFT,
    val alertRainEnabled: Boolean = true,
    val alertUvEnabled: Boolean = true,
    val alertExtremeTempEnabled: Boolean = true,
    val autoFollowLocation: Boolean = false,
    val fastLocationInterval: Boolean = false,
    val enable3DWeatherEffects: Boolean = true,
    val renderQuality: RenderQuality = RenderQuality.BALANCED,
    val enableWidgetDynamicEffects: Boolean = false,
    val showWidgetCelestial: Boolean = true,
    val widgetMoonSizeDp: Int = 52,
    val widgetSunSizeDp: Int = 52,
    val widgetCelestialPosition: WidgetCelestialPosition = WidgetCelestialPosition.TOP_RIGHT
)

data class HourlyForecast(
    val timeLabel: String,
    val tempC: Double,
    val weatherCode: Int,
    val precipitationProb: Int,
    val uvIndex: Double
)

data class DailyForecast(
    val dateIso: String,
    val dayLabel: String,
    val weekdayShort: String,
    val tempMaxC: Double,
    val tempMinC: Double,
    val weatherCode: Int,
    val precipitationProbMax: Int,
    val uvIndexMax: Double,
    val sunrise: String,
    val sunset: String
)

data class WeatherData(
    val cityName: String,
    val latitude: Double,
    val longitude: Double,
    val updatedAtMillis: Long,
    val currentTempC: Double,
    val apparentTempC: Double,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val weatherCode: Int,
    val uvIndexNow: Double,
    val precipitationProbNow: Int,
    val sunriseToday: String,
    val sunsetToday: String,
    val hourly: List<HourlyForecast>,
    val daily: List<DailyForecast>,
    val countryCode: String = "VN",
    val timezoneId: String = "Asia/Ho_Chi_Minh"
)

data class CityOption(
    val name: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val countryCode: String = "VN",
    val timezoneId: String = "auto"
) {
    val flagEmoji: String
        get() = GlobalGeocoder.countryCodeToFlag(countryCode)

    val displayLabel: String
        get() {
            val base = if (countryCode.equals("VN", ignoreCase = true)) {
                listOf(name, region, "Việt Nam")
            } else {
                listOf(name, region, country)
            }
            return base.filter { it.isNotBlank() }.distinct().joinToString(", ")
        }

    val compactSubtitle: String
        get() = listOf(region, country)
            .filter { it.isNotBlank() && !name.contains(it, ignoreCase = true) }
            .distinct()
            .joinToString(", ")
}
