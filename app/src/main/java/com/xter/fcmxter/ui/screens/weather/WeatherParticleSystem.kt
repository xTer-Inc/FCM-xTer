package com.xter.fcmxter.ui.screens.weather

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sin

/**
 * Modular particle & foreground atmosphere coordinator wrapping [RainPhysicsEngine].
 * Handles multi-depth rain with hero-numeral crown splashes, clinging/sliding water droplets,
 * bokeh snowfall, volumetric fog wisps, hero numeral soft wisp veil, and internal storm lightning.
 */
object WeatherParticleSystem {

    fun DrawScope.drawForegroundEffects(
        physics: RainPhysicsEngine,
        atmosphere: WeatherAtmosphericState,
        timeSec: Float,
        windSpeedKmh: Double,
        activeParticleCount: Int,
        showGlassDroplets: Boolean,
        heroTempBounds: androidx.compose.ui.geometry.Rect?,
        shiftX: Float,
        shiftY: Float
    ) {
        val isStorm = atmosphere.stormFactor > 0.35f
        val isRain = atmosphere.rainFactor > 0.35f
        val isSnow = atmosphere.snowFactor > 0.35f
        val isFog = atmosphere.fogFactor > 0.45f
        val isCloudy = atmosphere.cloudDensity >= 0.45f
        val slantPx = (6f + (windSpeedKmh.toFloat() * 0.36f)).coerceIn(6f, 24f)

        with(physics) {
            when {
                isStorm -> {
                    drawRainAndSplashes(
                        activeCount = activeParticleCount,
                        heavy = true,
                        slantPx = slantPx,
                        shiftX = shiftX,
                        shiftY = shiftY
                    )
                    drawMistBand(timeSec, alpha = 0.13f, speedMult = 1.30f, shiftX = shiftX)
                    drawForkedLightning(timeSec)
                }
                isRain -> {
                    drawRainAndSplashes(
                        activeCount = activeParticleCount,
                        heavy = false,
                        slantPx = slantPx,
                        shiftX = shiftX,
                        shiftY = shiftY
                    )
                    drawMistBand(timeSec, alpha = 0.10f, speedMult = 1.10f, shiftX = shiftX)
                }
                isSnow -> {
                    drawBokehSnow(activeParticleCount, shiftX = shiftX, shiftY = shiftY)
                }
                isFog -> {
                    drawMistBand(timeSec, alpha = 0.22f, speedMult = 1.20f, shiftX = shiftX)
                }
                isCloudy -> {
                    drawMistBand(
                        t = timeSec,
                        alpha = WeatherCloudShader.subtleWispAlpha(timeSec, 0.3f),
                        speedMult = 0.85f,
                        shiftX = shiftX
                    )
                }
            }

            if (isCloudy || atmosphere.isNight) {
                val target = heroTempBounds
                if (target != null) {
                    val veilAlpha = WeatherCloudShader.subtleWispAlpha(timeSec, 1.1f)
                    val drift = ((timeSec * 0.052f) % 1.6f) - 0.3f
                    val cx = target.left + drift * target.width * 1.4f + shiftX * 0.45f
                    val cy = target.bottom - target.height * 0.20f
                    val rad = (target.width * 0.85f).coerceAtLeast(48f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                atmosphere.cloudRim.copy(alpha = veilAlpha * 0.80f),
                                atmosphere.cloudRim.copy(alpha = veilAlpha * 0.25f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = rad
                        ),
                        radius = rad,
                        center = Offset(cx, cy)
                    )
                }
            }

            if (showGlassDroplets) {
                drawGlassDroplets(isStorm = isStorm, isRain = isRain)
            }
        }
    }

    fun DrawScope.drawMistBand(
        t: Float,
        alpha: Float,
        speedMult: Float,
        shiftX: Float
    ) {
        for (i in 0 until 5) {
            val shift = ((t * 0.038f * speedMult + i * 0.22f) % 1.4f) - 0.2f
            val cx = shift * size.width + shiftX
            val cy = size.height * (0.20f + i * 0.17f) + sin(t * 0.6f + i) * 8f
            val rx = size.width * 0.44f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = alpha),
                        Color.White.copy(alpha = alpha * 0.32f),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = rx
                ),
                radius = rx,
                center = Offset(cx, cy)
            )
        }
    }

    fun computeStormFlashIntensity(timeSec: Float, isStorm: Boolean, enabled: Boolean): Float {
        if (!isStorm || !enabled) return 0f
        val cycle = timeSec % 4.8f
        return when {
            cycle in 3.82f..3.96f -> 1f - ((cycle - 3.82f) / 0.14f) * 0.35f
            cycle in 4.02f..4.12f -> 0.55f * (1f - (cycle - 4.02f) / 0.10f)
            else -> 0f
        }
    }
}
