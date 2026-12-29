package com.xter.fcmxter.ui.screens.weather

import android.content.Context
import android.os.Build
import android.os.PowerManager
import com.xter.fcmxter.weather.RenderQuality

/**
 * Adaptive shader quality profile controlling FBM octave depth, fallback tile resolution,
 * atmospheric post-effects, particle density, and target frame cadence.
 */
enum class ShaderQualityProfile(
    val fbmOctaves: Int,
    val fallbackTileWidth: Int,
    val fallbackTileHeight: Int,
    val enableCrepuscularRays: Boolean,
    val enableDither: Boolean,
    val particleMultiplier: Float,
    val targetFps: Int
) {
    LOW(
        fbmOctaves = 5,
        fallbackTileWidth = 192,
        fallbackTileHeight = 96,
        enableCrepuscularRays = false,
        enableDither = false,
        particleMultiplier = 0.50f,
        targetFps = 30
    ),
    MEDIUM(
        fbmOctaves = 5,
        fallbackTileWidth = 256,
        fallbackTileHeight = 128,
        enableCrepuscularRays = true,
        enableDither = true,
        particleMultiplier = 0.80f,
        targetFps = 60
    ),
    HIGH(
        fbmOctaves = 6,
        fallbackTileWidth = 288,
        fallbackTileHeight = 144,
        enableCrepuscularRays = true,
        enableDither = true,
        particleMultiplier = 0.95f,
        targetFps = 60
    ),
    ULTRA(
        fbmOctaves = 7,
        fallbackTileWidth = 320,
        fallbackTileHeight = 160,
        enableCrepuscularRays = true,
        enableDither = true,
        particleMultiplier = 1.0f,
        targetFps = 120
    )
}

object WeatherRenderingConfig {

    fun isSystemBatterySaver(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return runCatching { pm.isPowerSaveMode }.getOrDefault(false)
    }

    fun resolveQualityProfile(
        renderQuality: RenderQuality,
        systemBatterySaver: Boolean = false,
        sdkInt: Int = Build.VERSION.SDK_INT
    ): ShaderQualityProfile {
        if (systemBatterySaver || renderQuality == RenderQuality.BATTERY_SAVER) {
            return ShaderQualityProfile.LOW
        }
        return when (renderQuality) {
            RenderQuality.BATTERY_SAVER -> ShaderQualityProfile.LOW
            RenderQuality.BALANCED -> if (sdkInt >= 33) ShaderQualityProfile.HIGH else ShaderQualityProfile.MEDIUM
            RenderQuality.ULTRA -> if (sdkInt >= 33) ShaderQualityProfile.ULTRA else ShaderQualityProfile.HIGH
        }
    }
}
