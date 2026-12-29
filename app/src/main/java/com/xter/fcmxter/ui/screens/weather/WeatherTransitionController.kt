package com.xter.fcmxter.ui.screens.weather

import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.exp

/**
 * Smooth frame-by-frame atmospheric transition interpolator.
 * Transitions colors, cloud cover, haze, precipitation factors, and celestial position
 * exponentially (~1.2-1.6s settle) without ever resetting shader time or causing frame flashes.
 */
@Stable
class WeatherTransitionController(initialState: WeatherAtmosphericState) {

    var currentState: WeatherAtmosphericState = initialState
        private set

    fun snapTo(target: WeatherAtmosphericState) {
        currentState = target
    }

    fun stepTowards(
        target: WeatherAtmosphericState,
        dtSec: Float,
        ratePerSec: Float = 2.6f
    ): WeatherAtmosphericState {
        val dt = dtSec.coerceIn(0f, 0.10f)
        if (dt <= 0f) return currentState
        val alpha = (1f - exp(-ratePerSec * dt)).coerceIn(0f, 1f)
        if (alpha >= 0.995f) {
            currentState = target
            return currentState
        }
        val cur = currentState
        currentState = WeatherAtmosphericState(
            skyTop = lerpColorFast(cur.skyTop, target.skyTop, alpha),
            skyMid = lerpColorFast(cur.skyMid, target.skyMid, alpha),
            skyBot = lerpColorFast(cur.skyBot, target.skyBot, alpha),
            cloudCore = lerpColorFast(cur.cloudCore, target.cloudCore, alpha),
            cloudMid = lerpColorFast(cur.cloudMid, target.cloudMid, alpha),
            cloudRim = lerpColorFast(cur.cloudRim, target.cloudRim, alpha),
            glowColor = lerpColorFast(cur.glowColor, target.glowColor, alpha),
            hazeColor = lerpColorFast(cur.hazeColor, target.hazeColor, alpha),
            cloudDensity = lerpFloat(cur.cloudDensity, target.cloudDensity, alpha),
            hazeFactor = lerpFloat(cur.hazeFactor, target.hazeFactor, alpha),
            fogFactor = lerpFloat(cur.fogFactor, target.fogFactor, alpha),
            rainFactor = lerpFloat(cur.rainFactor, target.rainFactor, alpha),
            stormFactor = lerpFloat(cur.stormFactor, target.stormFactor, alpha),
            snowFactor = lerpFloat(cur.snowFactor, target.snowFactor, alpha),
            isNight = target.isNight,
            isGolden = target.isGolden,
            sunLightIntensity = lerpFloat(cur.sunLightIntensity, target.sunLightIntensity, alpha),
            silverLiningIntensity = lerpFloat(cur.silverLiningIntensity, target.silverLiningIntensity, alpha),
            rayIntensity = lerpFloat(cur.rayIntensity, target.rayIntensity, alpha),
            windFactor = lerpFloat(cur.windFactor, target.windFactor, alpha),
            celestialX = lerpFloat(cur.celestialX, target.celestialX, alpha),
            celestialY = lerpFloat(cur.celestialY, target.celestialY, alpha)
        )
        return currentState
    }

    private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun lerpColorFast(a: Color, b: Color, t: Float): Color = lerp(a, b, t)
}
