package com.xter.fcmxter.ui.screens.weather

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.xter.fcmxter.weather.MoonPhaseInfo
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders the night sky celestial layer: twinkling starfield modulated by cloud density,
 * occasional shooting star, soft lunar halo scaled by phase illumination, photorealistic
 * textured Moon bitmap, and gentle atmospheric veil when clouds pass in front of the Moon.
 */
object WeatherMoonRenderer {

    fun DrawScope.drawMoonLayer(
        moonBitmap: ImageBitmap,
        center: Offset,
        timeSec: Float,
        moonPhase: MoonPhaseInfo,
        atmosphere: WeatherAtmosphericState,
        rainPhysics: RainPhysicsEngine,
        parallaxShift: Offset
    ) {
        // Stars fade naturally under heavy overcast, fog, or rain
        val starVisibility = (1f - atmosphere.cloudDensity * 0.86f - atmosphere.fogFactor * 0.70f)
            .coerceIn(0.06f, 1.0f)

        if (starVisibility > 0.08f) {
            val count = 36.coerceAtMost(rainPhysics.particleCapacity)
            for (i in 0 until count) {
                val twinkle = 0.24f + 0.76f * ((sin(timeSec * (1.7f + (i % 3) * 0.55f) + rainPhysics.phase[i]) + 1f) * 0.5f)
                drawCircle(
                    color = Color.White.copy(alpha = twinkle * 0.88f * rainPhysics.depth[i] * starVisibility),
                    radius = rainPhysics.size[i] * 0.44f,
                    center = Offset(
                        rainPhysics.x[i] * size.width + parallaxShift.x,
                        rainPhysics.y[i] * size.height * 0.68f + parallaxShift.y
                    )
                )
            }

            // Shooting star on clear/partly-cloudy nights
            if (atmosphere.cloudDensity < 0.65f) {
                val cycle = timeSec % 9.5f
                if (cycle in 1.2f..1.75f) {
                    val p = (cycle - 1.2f) / 0.55f
                    val start = Offset(
                        size.width * (0.14f + p * 0.56f) + parallaxShift.x,
                        size.height * (0.10f + p * 0.24f) + parallaxShift.y
                    )
                    val end = Offset(start.x - 48f, start.y - 22f)
                    drawLine(
                        brush = Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.86f * (1f - p) * starVisibility), Color.Transparent),
                            start,
                            end
                        ),
                        start = start,
                        end = end,
                        strokeWidth = 2.3f,
                        cap = StrokeCap.Round
                    )
                }
            }
        }

        val moonVisibility = (1f - atmosphere.stormFactor * 0.60f - atmosphere.fogFactor * 0.40f)
            .coerceIn(0.28f, 1.0f)

        // Atmospheric moonlight halo scaled by illumination percentage
        val illumFactor = (0.35f + moonPhase.illuminationPercent / 145f).coerceIn(0.35f, 1.05f)
        val haloRadius = size.minDimension * 0.38f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    atmosphere.glowColor.copy(alpha = 0.22f * illumFactor * moonVisibility),
                    atmosphere.glowColor.copy(alpha = 0.07f * illumFactor * moonVisibility),
                    Color.Transparent
                ),
                center = center,
                radius = haloRadius
            ),
            radius = haloRadius,
            center = center
        )

        // Photorealistic Moon disc
        val moonDiameter = (size.minDimension * 0.45f).roundToInt().coerceAtLeast(32)
        val floatingCy = center.y + sin(timeSec * 0.35f) * 2.2f
        drawImage(
            image = moonBitmap,
            dstOffset = IntOffset(
                (center.x - moonDiameter / 2f).roundToInt(),
                (floatingCy - moonDiameter / 2f).roundToInt()
            ),
            dstSize = IntSize(moonDiameter, moonDiameter),
            alpha = (0.98f * moonVisibility).coerceIn(0.35f, 1.0f)
        )

        // Subtle misty diffusion ring when thick night clouds drift past the Moon
        if (atmosphere.cloudDensity > 0.55f) {
            val veilRadius = moonDiameter * 0.72f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        atmosphere.cloudRim.copy(alpha = 0.14f * atmosphere.cloudDensity),
                        Color.Transparent
                    ),
                    center = Offset(center.x, floatingCy),
                    radius = veilRadius
                ),
                radius = veilRadius,
                center = Offset(center.x, floatingCy)
            )
        }
    }
}
