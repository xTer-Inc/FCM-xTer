package com.xter.fcmxter.ui.screens.weather

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.xter.fcmxter.weather.SkyTimeOfDay
import com.xter.fcmxter.weather.SunStatus
import kotlin.math.PI
import kotlin.math.sin

/**
 * Full real-time atmospheric illumination & cloud lighting model inspired by Apple Weather and
 * Xiaomi HyperOS Weather. All fields support smooth continuous interpolation without shader resets.
 */
@Immutable
data class WeatherAtmosphericState(
    val skyTop: Color,
    val skyMid: Color,
    val skyBot: Color,
    val cloudCore: Color,
    val cloudMid: Color,
    val cloudRim: Color,
    val glowColor: Color,
    val hazeColor: Color,
    val cloudDensity: Float,
    val hazeFactor: Float,
    val fogFactor: Float,
    val rainFactor: Float,
    val stormFactor: Float,
    val snowFactor: Float,
    val isNight: Boolean,
    val isGolden: Boolean,
    val sunLightIntensity: Float,
    val silverLiningIntensity: Float,
    val rayIntensity: Float,
    val windFactor: Float,
    val celestialX: Float,
    val celestialY: Float
)

object WeatherAtmosphereRenderer {

    fun resolveTargetAtmosphere(
        weatherCode: Int,
        sunStatus: SunStatus,
        windSpeedKmh: Double,
        humidityPercent: Int
    ): WeatherAtmosphericState {
        val isStorm = weatherCode in listOf(95, 96, 99)
        val isRain = weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82)
        val isSnow = weatherCode in listOf(71, 73, 75, 77, 85, 86)
        val isFog = weatherCode in listOf(45, 48)
        val isOvercast = weatherCode == 3
        val isMostlyCloudy = weatherCode == 2
        val isPartlyCloudy = weatherCode == 1

        val skyTime = sunStatus.skyTime
        val isNight = skyTime == SkyTimeOfDay.NIGHT
        val isDusk = skyTime == SkyTimeOfDay.DUSK
        val isGolden = skyTime == SkyTimeOfDay.DAWN || skyTime == SkyTimeOfDay.GOLDEN_HOUR

        val cloudDensity = when {
            isStorm -> 0.96f
            isRain -> 0.88f
            isSnow -> 0.84f
            isOvercast -> 0.86f
            isFog -> 0.74f
            isMostlyCloudy -> 0.64f
            isPartlyCloudy -> 0.38f
            else -> 0.14f
        }

        val windFactor = (windSpeedKmh.toFloat() / 38f).coerceIn(0.06f, 0.42f)
        val humidityBoost = ((humidityPercent - 55).coerceAtLeast(0) / 100f) * 0.22f
        val hazeFactor = when {
            isFog -> 0.82f
            isStorm -> 0.44f
            isRain -> 0.40f
            isSnow -> 0.46f
            isGolden -> 0.34f
            isDusk -> 0.30f
            isNight -> (0.14f + humidityBoost * 0.5f).coerceIn(0.10f, 0.30f)
            else -> (0.20f + humidityBoost).coerceIn(0.16f, 0.42f)
        }

        val celX = if (isNight || isDusk) 0.77f else (0.24f + 0.18f * sunStatus.progress)
        val celY = if (isNight || isDusk) 0.30f else (0.45f - 0.11f * sin(sunStatus.progress * PI.toFloat()))

        return when {
            // 1. Thunderstorm (dark dramatic anvil clouds + deep slate/indigo sky)
            isStorm -> WeatherAtmosphericState(
                skyTop = Color(0xFF070C17),
                skyMid = Color(0xFF121C2F),
                skyBot = Color(0xFF1E2B44),
                cloudCore = Color(0xFF0B111F),
                cloudMid = Color(0xFF212E45),
                cloudRim = Color(0xFF6880A6),
                glowColor = Color(0xFF93C5FD),
                hazeColor = Color(0xFF1E2A40),
                cloudDensity = cloudDensity,
                hazeFactor = hazeFactor,
                fogFactor = 0.20f,
                rainFactor = 1.0f,
                stormFactor = 1.0f,
                snowFactor = 0f,
                isNight = isNight || isDusk,
                isGolden = false,
                sunLightIntensity = 0.25f,
                silverLiningIntensity = 0.34f,
                rayIntensity = 0f,
                windFactor = windFactor.coerceAtLeast(0.16f),
                celestialX = celX,
                celestialY = celY
            )

            // 2. Night Snow
            isSnow && (isNight || isDusk) -> WeatherAtmosphericState(
                skyTop = Color(0xFF0D1426),
                skyMid = Color(0xFF19243D),
                skyBot = Color(0xFF2A3958),
                cloudCore = Color(0xFF1A253B),
                cloudMid = Color(0xFF3E4F6E),
                cloudRim = Color(0xFFAEC2E0),
                glowColor = Color(0xFFBFD7FA),
                hazeColor = Color(0xFF31415E),
                cloudDensity = cloudDensity,
                hazeFactor = hazeFactor,
                fogFactor = 0.25f,
                rainFactor = 0f,
                stormFactor = 0f,
                snowFactor = 1.0f,
                isNight = true,
                isGolden = false,
                sunLightIntensity = 0.42f,
                silverLiningIntensity = 0.56f,
                rayIntensity = 0f,
                windFactor = windFactor,
                celestialX = celX,
                celestialY = celY
            )

            // 3. Day Snow (crisp pale slate sky & powdery snow clouds)
            isSnow -> WeatherAtmosphericState(
                skyTop = Color(0xFF364B66),
                skyMid = Color(0xFF566E8C),
                skyBot = Color(0xFF839AB5),
                cloudCore = Color(0xFF607792),
                cloudMid = Color(0xFF9EB3CA),
                cloudRim = Color(0xFFF1F5F9),
                glowColor = Color(0xFFE2E8F0),
                hazeColor = Color(0xFF9EB2C9),
                cloudDensity = cloudDensity,
                hazeFactor = hazeFactor,
                fogFactor = 0.30f,
                rainFactor = 0f,
                stormFactor = 0f,
                snowFactor = 1.0f,
                isNight = false,
                isGolden = false,
                sunLightIntensity = 0.55f,
                silverLiningIntensity = 0.62f,
                rayIntensity = 0.08f,
                windFactor = windFactor,
                celestialX = celX,
                celestialY = celY
            )

            // 4. Night Rain
            isRain && (isNight || isDusk) -> WeatherAtmosphericState(
                skyTop = Color(0xFF0A1020),
                skyMid = Color(0xFF131D34),
                skyBot = Color(0xFF1F2D49),
                cloudCore = Color(0xFF0E1627),
                cloudMid = Color(0xFF283652),
                cloudRim = Color(0xFF677B9F),
                glowColor = Color(0xFF93C5FD),
                hazeColor = Color(0xFF202F4A),
                cloudDensity = cloudDensity,
                hazeFactor = hazeFactor,
                fogFactor = 0.16f,
                rainFactor = 1.0f,
                stormFactor = 0f,
                snowFactor = 0f,
                isNight = true,
                isGolden = false,
                sunLightIntensity = 0.32f,
                silverLiningIntensity = 0.45f,
                rayIntensity = 0f,
                windFactor = windFactor,
                celestialX = celX,
                celestialY = celY
            )

            // 5. Day Rain / Showers
            isRain -> WeatherAtmosphericState(
                skyTop = Color(0xFF14243A),
                skyMid = Color(0xFF233954),
                skyBot = Color(0xFF39526E),
                cloudCore = Color(0xFF1B2B40),
                cloudMid = Color(0xFF445A74),
                cloudRim = Color(0xFFB3C5DC),
                glowColor = Color(0xFFBAE6FD),
                hazeColor = Color(0xFF4A627C),
                cloudDensity = cloudDensity,
                hazeFactor = hazeFactor,
                fogFactor = 0.18f,
                rainFactor = 1.0f,
                stormFactor = 0f,
                snowFactor = 0f,
                isNight = false,
                isGolden = false,
                sunLightIntensity = 0.42f,
                silverLiningIntensity = 0.54f,
                rayIntensity = 0f,
                windFactor = windFactor,
                celestialX = celX,
                celestialY = celY
            )

            // 6. Fog / Mist (night vs day)
            isFog -> WeatherAtmosphericState(
                skyTop = if (isNight) Color(0xFF111829) else Color(0xFF33475C),
                skyMid = if (isNight) Color(0xFF1E293D) else Color(0xFF53697E),
                skyBot = if (isNight) Color(0xFF2E3C54) else Color(0xFF7D92A6),
                cloudCore = if (isNight) Color(0xFF1E283B) else Color(0xFF596E83),
                cloudMid = if (isNight) Color(0xFF3E4C63) else Color(0xFF8EA1B4),
                cloudRim = if (isNight) Color(0xFF899AB3) else Color(0xFFE2E8F0),
                glowColor = if (isNight) Color(0xFFA5B9D9) else Color(0xFFFEF3C7),
                hazeColor = if (isNight) Color(0xFF334259) else Color(0xFF9CB0C4),
                cloudDensity = cloudDensity,
                hazeFactor = hazeFactor,
                fogFactor = 1.0f,
                rainFactor = 0f,
                stormFactor = 0f,
                snowFactor = 0f,
                isNight = isNight,
                isGolden = false,
                sunLightIntensity = if (isNight) 0.35f else 0.55f,
                silverLiningIntensity = 0.40f,
                rayIntensity = if (isNight) 0f else 0.14f,
                windFactor = windFactor * 0.7f,
                celestialX = celX,
                celestialY = celY
            )

            // 7. Night (Clear / Partly Cloudy / Mostly Cloudy / Overcast)
            isNight -> WeatherAtmosphericState(
                skyTop = Color(0xFF080D1C),
                skyMid = Color(0xFF10172C),
                skyBot = Color(0xFF17203A),
                cloudCore = Color(0xFF0C1224),
                cloudMid = Color(0xFF24304C),
                cloudRim = Color(0xFF64779C),
                glowColor = Color(0xFFA5BEE8),
                hazeColor = Color(0xFF1B2742),
                cloudDensity = cloudDensity,
                hazeFactor = hazeFactor,
                fogFactor = 0f,
                rainFactor = 0f,
                stormFactor = 0f,
                snowFactor = 0f,
                isNight = true,
                isGolden = false,
                sunLightIntensity = 0.52f,
                silverLiningIntensity = 0.78f,
                rayIntensity = 0f,
                windFactor = windFactor,
                celestialX = celX,
                celestialY = celY
            )

            // 8. Sunset / Dusk
            isDusk -> WeatherAtmosphericState(
                skyTop = Color(0xFF161A3E),
                skyMid = Color(0xFF392964),
                skyBot = Color(0xFF8C3E62),
                cloudCore = Color(0xFF1E1A3E),
                cloudMid = Color(0xFF6D4474),
                cloudRim = Color(0xFFFDA4AF),
                glowColor = Color(0xFFFB923C),
                hazeColor = Color(0xFF7B3C63),
                cloudDensity = cloudDensity,
                hazeFactor = hazeFactor,
                fogFactor = 0f,
                rainFactor = 0f,
                stormFactor = 0f,
                snowFactor = 0f,
                isNight = false,
                isGolden = true,
                sunLightIntensity = 0.85f,
                silverLiningIntensity = 0.88f,
                rayIntensity = 0.24f,
                windFactor = windFactor,
                celestialX = celX,
                celestialY = celY
            )

            // 9. Sunrise / Dawn / Golden Hour
            isGolden -> WeatherAtmosphericState(
                skyTop = Color(0xFF183A73),
                skyMid = Color(0xFF5D4682),
                skyBot = Color(0xFFDC7244),
                cloudCore = Color(0xFF47355C),
                cloudMid = Color(0xFFE09F7D),
                cloudRim = Color(0xFFFFF1D6),
                glowColor = Color(0xFFFDE047),
                hazeColor = Color(0xFFE28B5A),
                cloudDensity = cloudDensity,
                hazeFactor = hazeFactor,
                fogFactor = 0f,
                rainFactor = 0f,
                stormFactor = 0f,
                snowFactor = 0f,
                isNight = false,
                isGolden = true,
                sunLightIntensity = 0.94f,
                silverLiningIntensity = 0.92f,
                rayIntensity = 0.30f,
                windFactor = windFactor,
                celestialX = celX,
                celestialY = celY
            )

            // 10. Day Overcast (WMO 3)
            isOvercast -> WeatherAtmosphericState(
                skyTop = Color(0xFF2B415C),
                skyMid = Color(0xFF445D7B),
                skyBot = Color(0xFF6B84A0),
                cloudCore = Color(0xFF41556E),
                cloudMid = Color(0xFF839AB2),
                cloudRim = Color(0xFFE2ECF6),
                glowColor = Color(0xFFFEF3C7),
                hazeColor = Color(0xFF6F87A1),
                cloudDensity = cloudDensity,
                hazeFactor = hazeFactor,
                fogFactor = 0f,
                rainFactor = 0f,
                stormFactor = 0f,
                snowFactor = 0f,
                isNight = false,
                isGolden = false,
                sunLightIntensity = 0.60f,
                silverLiningIntensity = 0.68f,
                rayIntensity = 0.08f,
                windFactor = windFactor,
                celestialX = celX,
                celestialY = celY
            )

            // 11. Day Clear / Partly Cloudy / Mostly Cloudy (Rich Apple Weather azure sky)
            else -> WeatherAtmosphericState(
                skyTop = Color(0xFF0A4D9B),
                skyMid = Color(0xFF1A73CF),
                skyBot = Color(0xFF53A6EF),
                cloudCore = Color(0xFF5D92CB),
                cloudMid = Color(0xFFC8E2FA),
                cloudRim = Color(0xFFFFFFFF),
                glowColor = Color(0xFFFEF08A),
                hazeColor = Color(0xFF7BC0F7),
                cloudDensity = cloudDensity,
                hazeFactor = hazeFactor,
                fogFactor = 0f,
                rainFactor = 0f,
                stormFactor = 0f,
                snowFactor = 0f,
                isNight = false,
                isGolden = false,
                sunLightIntensity = 1.0f,
                silverLiningIntensity = 0.88f,
                rayIntensity = if (isMostlyCloudy) 0.14f else 0.22f,
                windFactor = windFactor,
                celestialX = celX,
                celestialY = celY
            )
        }
    }
}
