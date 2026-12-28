package com.xter.fcmxter

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.test.core.app.ApplicationProvider
import com.xter.fcmxter.ui.screens.weather.RainPhysicsEngine
import com.xter.fcmxter.ui.screens.weather.WeatherCloudShader
import com.xter.fcmxter.weather.CelestialTracker
import com.xter.fcmxter.weather.SkyTimeOfDay
import com.xter.fcmxter.weather.WeatherWidgetConfig
import com.xter.fcmxter.weather.WidgetLayoutType
import com.xter.fcmxter.weather.WidgetStylePreset
import com.xter.fcmxter.widget.WidgetRenderEngine
import com.xter.fcmxter.widget.xTerWeatherWidgetProvider
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], application = FcmXterApplication::class)
class WidgetRenderEngineRobolectricTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WidgetRenderEngine.clearCache()
    }

    @Test
    fun `rendered single and flip widget bitmaps with moon and rain droplets stay below IPC binder ceiling`() {
        val moon = CelestialTracker.computeMoonPhase()
        WidgetStylePreset.entries.forEach { preset ->
            val config = WeatherWidgetConfig(
                layoutType = WidgetLayoutType.WEEK_WEATHER,
                preset = preset,
                backgroundOpacity = preset.opacityPercent,
                cornerRadiusDp = preset.cornerRadiusDp
            )
            val single = WidgetRenderEngine.renderBackgroundBitmap(
                config = config,
                weatherCode = 95,
                skyTime = SkyTimeOfDay.NIGHT,
                locationKey = "Phường Dương Nỗ, Huế",
                humidityPercent = 92,
                moonPhase = moon,
                solarEclipseProgress = 0f,
                isFlipFrame = false,
                frameIndex = 0
            )
            assertTrue(single.allocationByteCount <= WidgetRenderEngine.MAX_SINGLE_FRAME_BYTES)

            // Verify cache hit returns identical instance
            val cached = WidgetRenderEngine.renderBackgroundBitmap(
                config = config,
                weatherCode = 95,
                skyTime = SkyTimeOfDay.NIGHT,
                locationKey = "Phường Dương Nỗ, Huế",
                humidityPercent = 92,
                moonPhase = moon,
                solarEclipseProgress = 0f,
                isFlipFrame = false,
                frameIndex = 0
            )
            assertSame(single, cached)

            val frameA = WidgetRenderEngine.renderBackgroundBitmap(
                config = config,
                weatherCode = 63,
                skyTime = SkyTimeOfDay.GOLDEN_HOUR,
                locationKey = "Phường Dương Nỗ, Huế",
                humidityPercent = 88,
                moonPhase = moon,
                solarEclipseProgress = 0f,
                isFlipFrame = true,
                frameIndex = 0
            )
            val frameB = WidgetRenderEngine.renderBackgroundBitmap(
                config = config,
                weatherCode = 63,
                skyTime = SkyTimeOfDay.GOLDEN_HOUR,
                locationKey = "Phường Dương Nỗ, Huế",
                humidityPercent = 88,
                moonPhase = moon,
                solarEclipseProgress = 0f,
                isFlipFrame = true,
                frameIndex = 1
            )
            val totalBytes = frameA.allocationByteCount + frameB.allocationByteCount
            assertTrue(
                "Total RemoteViews bitmap bytes ($totalBytes) exceeded 820KB for ${preset.id}",
                totalBytes < WidgetRenderEngine.MAX_TOTAL_REMOTE_VIEWS_BITMAP_BYTES
            )
        }
    }

    @Test
    fun `rain physics engine spawns crown splashes on hero text collision and steps glass droplets`() {
        val engine = RainPhysicsEngine()
        val heroBounds = Rect(left = 20f, top = 120f, right = 180f, bottom = 200f)
        val condBounds = Rect(left = 20f, top = 204f, right = 260f, bottom = 224f)
        val hdrBounds = Rect(left = 20f, top = 16f, right = 240f, bottom = 52f)

        // Force particle 0 right above heroTemp top edge so collision is deterministic
        engine.x[0] = 0.25f
        engine.y[0] = 0.56f
        engine.depth[0] = 0.90f
        engine.speed[0] = 1.0f

        repeat(4) {
            engine.step(
                dtSec = 0.032f,
                activeCount = 80,
                windSpeedKmh = 20.0,
                isRain = true,
                isStorm = false,
                isSnow = false,
                showGlassDroplets = true,
                surfaceWidth = 400f,
                surfaceHeight = 238f,
                heroTempBounds = heroBounds,
                conditionBounds = condBounds,
                headerBounds = hdrBounds
            )
        }

        val activeSplashes = engine.spLife.count { it > 0f }
        val activeRipples = engine.rpLife.count { it > 0f }
        assertTrue("Expected crown splash droplets after rain-to-text impact", activeSplashes > 0)
        assertTrue("Expected wet edge ripple after rain-to-text impact", activeRipples > 0)

        // Verify CPU FBM noise stays bounded in [0, 1]
        for (i in 0 until 20) {
            val v = WeatherCloudShader.sampleFbm4(i * 0.37f, i * 0.23f)
            assertTrue("FBM value $v out of [0,1]", v in 0f..1f)
        }
    }

    @Test
    fun `enforceIpcBudget downscales oversized bitmap safely`() {
        val oversized = Bitmap.createBitmap(1200, 600, Bitmap.Config.ARGB_8888)
        assertTrue(oversized.allocationByteCount > WidgetRenderEngine.MAX_SINGLE_FRAME_BYTES)
        val scaled = WidgetRenderEngine.enforceIpcBudget(oversized, WidgetRenderEngine.MAX_SINGLE_FRAME_BYTES)
        assertTrue(scaled.allocationByteCount <= WidgetRenderEngine.MAX_SINGLE_FRAME_BYTES)
    }

    @Test
    fun `buildRemoteViews succeeds for both static and ViewFlipper modes across layouts`() {
        WidgetLayoutType.entries.forEach { layout ->
            val staticConfig = WeatherWidgetConfig(
                layoutType = layout,
                preset = WidgetStylePreset.DYNAMIC_WEATHER,
                enableWidgetDynamicEffects = false
            )
            val flipConfig = staticConfig.copy(enableWidgetDynamicEffects = true)
            assertNotNull(xTerWeatherWidgetProvider.buildRemoteViews(context, staticConfig, null))
            assertNotNull(xTerWeatherWidgetProvider.buildRemoteViews(context, flipConfig, null))
        }
    }
}
