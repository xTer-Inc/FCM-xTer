package com.xter.fcmxter.ui.screens.weather

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders the realistic Sun (photosphere limb darkening, layered warm corona, subtle solar rays,
 * and Solar Eclipse totality/partiality state) plus atmospheric interaction with cloud cover.
 */
object WeatherSunRenderer {

    fun DrawScope.drawSunLayer(
        sunBitmap: ImageBitmap,
        center: Offset,
        timeSec: Float,
        uvIndex: Double,
        atmosphere: WeatherAtmosphericState,
        solarEclipseProgress: Float,
        rainPhysics: RainPhysicsEngine,
        activeGlintCount: Int,
        parallaxShift: Offset
    ) {
        val visibility = (1f - atmosphere.stormFactor * 0.72f - atmosphere.fogFactor * 0.45f)
            .coerceIn(0.20f, 1.0f)
        val cloudOcclusion = (1f - (atmosphere.cloudDensity - 0.35f).coerceAtLeast(0f) * 0.65f)
            .coerceIn(0.32f, 1.0f)
        val eclipseActive = solarEclipseProgress > 0.05f

        // Subtle animated crepuscular rays on clear / partial skies
        if (atmosphere.rayIntensity > 0.02f && atmosphere.stormFactor < 0.3f) {
            val rayRadius = size.minDimension * 0.38f
            val uvBoost = (uvIndex.toFloat() / 10f).coerceIn(0.65f, 1.35f)
            val pulse = 1f + 0.045f * sin(timeSec * 1.4f)
            val rayAlpha = ((if (eclipseActive) 0.28f else 0.22f) * cloudOcclusion * visibility)
                .coerceIn(0f, 0.32f)
            val rayColor = atmosphere.glowColor.copy(alpha = rayAlpha)
            val rayCount = 12
            for (i in 0 until rayCount) {
                val angle = (timeSec * 0.09f) + (i * (2f * PI.toFloat() / rayCount))
                val len = rayRadius * (2.10f + 0.25f * sin(timeSec * 1.05f + i)) * pulse * uvBoost
                val end = Offset(center.x + cos(angle) * len, center.y + sin(angle) * len)
                drawLine(
                    brush = Brush.linearGradient(listOf(rayColor, Color.Transparent), center, end),
                    start = center,
                    end = end,
                    strokeWidth = if (i % 2 == 0) 11f else 6f,
                    cap = StrokeCap.Round
                )
            }
        }

        // Soft outer atmospheric bloom matching sky tone (sunrise amber / noon gold)
        val bloomRadius = size.minDimension * 0.44f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    atmosphere.glowColor.copy(alpha = 0.28f * visibility * cloudOcclusion),
                    atmosphere.glowColor.copy(alpha = 0.09f * visibility),
                    Color.Transparent
                ),
                center = center,
                radius = bloomRadius
            ),
            radius = bloomRadius,
            center = center
        )

        // Realistic Sun / Solar Eclipse disc
        val sunDiameter = (size.minDimension * 0.54f).roundToInt().coerceAtLeast(36)
        drawImage(
            image = sunBitmap,
            dstOffset = IntOffset(
                (center.x - sunDiameter / 2f).roundToInt(),
                (center.y - sunDiameter / 2f).roundToInt()
            ),
            dstSize = IntSize(sunDiameter, sunDiameter),
            alpha = (0.98f * visibility).coerceIn(0.30f, 1.0f)
        )

        // Gentle warm sunlight glints when sky is mostly open
        if (atmosphere.cloudDensity < 0.55f && atmosphere.rainFactor < 0.2f && atmosphere.stormFactor < 0.2f) {
            val safe = activeGlintCount.coerceIn(0, rainPhysics.particleCapacity)
            for (i in 0 until safe) {
                drawCircle(
                    color = Color(0xFFFFFBEB).copy(alpha = rainPhysics.alpha[i] * 0.36f * cloudOcclusion),
                    radius = rainPhysics.size[i] * 0.60f,
                    center = Offset(
                        rainPhysics.x[i] * size.width + parallaxShift.x,
                        rainPhysics.y[i] * size.height * 0.85f + parallaxShift.y
                    )
                )
            }
        }
    }
}
