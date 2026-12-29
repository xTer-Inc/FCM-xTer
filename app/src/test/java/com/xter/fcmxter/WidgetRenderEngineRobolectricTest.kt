package com.xter.fcmxter

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import androidx.compose.ui.geometry.Rect
import androidx.test.core.app.ApplicationProvider
import com.xter.fcmxter.ui.screens.weather.RainPhysicsEngine
import com.xter.fcmxter.ui.screens.weather.WeatherCloudShader
import com.xter.fcmxter.weather.CelestialTracker
import com.xter.fcmxter.weather.SkyTimeOfDay
import com.xter.fcmxter.weather.WeatherWidgetConfig
import com.xter.fcmxter.weather.WidgetCelestialPosition
import com.xter.fcmxter.weather.WidgetLayoutType
import com.xter.fcmxter.weather.WidgetStylePreset
import com.xter.fcmxter.widget.WidgetRenderEngine
import com.xter.fcmxter.widget.xTerWeatherWidgetProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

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
    fun `all 8 animated ViewFlipper cloud frames stay strictly below IPC binder ceiling across presets and layouts`() {
        assertEquals(8, WidgetRenderEngine.FLIP_FRAME_COUNT)
        val moon = CelestialTracker.computeMoonPhase()
        WidgetStylePreset.entries.forEach { preset ->
            WidgetLayoutType.entries.forEach { layout ->
                val config = WeatherWidgetConfig(
                    layoutType = layout,
                    preset = preset,
                    backgroundOpacity = preset.opacityPercent,
                    cornerRadiusDp = preset.cornerRadiusDp,
                    enableWidgetDynamicEffects = true,
                    showWidgetCelestial = true,
                    widgetMoonSizeDp = 64,
                    widgetSunSizeDp = 58,
                    widgetCelestialPosition = WidgetCelestialPosition.TOP_RIGHT
                )

                var totalBytes = 0
                for (frameIdx in 0 until WidgetRenderEngine.FLIP_FRAME_COUNT) {
                    val frame = WidgetRenderEngine.renderBackgroundBitmap(
                        config = config,
                        weatherCode = 3,
                        skyTime = SkyTimeOfDay.NIGHT,
                        locationKey = "Phường Dương Nỗ, Huế",
                        humidityPercent = 88,
                        moonPhase = moon,
                        solarEclipseProgress = 0f,
                        isFlipFrame = true,
                        frameIndex = frameIdx
                    )
                    assertTrue(
                        "Single flip frame exceeded ${WidgetRenderEngine.MAX_FLIP_FRAME_BYTES}B for ${preset.id}/${layout.id}",
                        frame.allocationByteCount <= WidgetRenderEngine.MAX_FLIP_FRAME_BYTES
                    )
                    totalBytes += frame.allocationByteCount
                }

                assertTrue(
                    "Total 8-frame RemoteViews bitmap bytes ($totalBytes) exceeded 820KB for ${preset.id}/${layout.id}",
                    totalBytes < WidgetRenderEngine.MAX_TOTAL_REMOTE_VIEWS_BITMAP_BYTES
                )
            }
        }
    }

    @Test
    fun `celestial size, toggle, and position cache keys produce distinct rendered widget bitmaps`() {
        val moon = CelestialTracker.computeMoonPhase()
        val base = WeatherWidgetConfig(
            layoutType = WidgetLayoutType.LARGE_4X2,
            preset = WidgetStylePreset.DYNAMIC_WEATHER,
            showWidgetCelestial = true,
            widgetMoonSizeDp = 36,
            widgetCelestialPosition = WidgetCelestialPosition.TOP_RIGHT
        )
        val bmpSmall = WidgetRenderEngine.renderBackgroundBitmap(base, 3, SkyTimeOfDay.NIGHT, "Huế", moonPhase = moon)
        val bmpSmallCached = WidgetRenderEngine.renderBackgroundBitmap(base, 3, SkyTimeOfDay.NIGHT, "Huế", moonPhase = moon)
        assertSame(bmpSmall, bmpSmallCached)

        val bmpLarge = WidgetRenderEngine.renderBackgroundBitmap(
            base.copy(widgetMoonSizeDp = 84), 3, SkyTimeOfDay.NIGHT, "Huế", moonPhase = moon
        )
        assertNotSame(bmpSmall, bmpLarge)

        val bmpCenter = WidgetRenderEngine.renderBackgroundBitmap(
            base.copy(widgetCelestialPosition = WidgetCelestialPosition.TOP_CENTER), 3, SkyTimeOfDay.NIGHT, "Huế", moonPhase = moon
        )
        assertNotSame(bmpSmall, bmpCenter)

        val bmpHidden = WidgetRenderEngine.renderBackgroundBitmap(
            base.copy(showWidgetCelestial = false), 3, SkyTimeOfDay.NIGHT, "Huế", moonPhase = moon
        )
        assertNotSame(bmpSmall, bmpHidden)

        // Daytime Sun size test
        val bmpSunSmall = WidgetRenderEngine.renderBackgroundBitmap(
            base.copy(widgetSunSizeDp = 28), 1, SkyTimeOfDay.NOON, "Huế", moonPhase = moon
        )
        val bmpSunLarge = WidgetRenderEngine.renderBackgroundBitmap(
            base.copy(widgetSunSizeDp = 88), 1, SkyTimeOfDay.NOON, "Huế", moonPhase = moon
        )
        assertNotSame(bmpSunSmall, bmpSunLarge)
    }

    @Test
    fun `tileable domain-warped FBM noise wraps seamlessly across X edge and stays bounded`() {
        val periodX = 4
        val periodY = 4
        for (yStep in 0 until 12) {
            val py = yStep * 0.25f
            val left = WeatherCloudShader.sampleTileableFbm4(0f, py, periodX, periodY)
            val right = WeatherCloudShader.sampleTileableFbm4(periodX.toFloat(), py, periodX, periodY)
            assertTrue("Tileable FBM out of [0,1]: $left", left in 0f..1f)
            assertTrue("X seam discontinuity: left=$left right=$right", abs(left - right) < 1e-4f)
        }

        val tile = WeatherCloudShader.generateSeamlessCloudLayerBitmap(
            width = 128,
            height = 64,
            coreColor = 0xFF0E1324.toInt(),
            midColor = 0xFF28334E.toInt(),
            rimColor = 0xFF5B6B8C.toInt(),
            cloudDensity = 0.80f
        )
        assertTrue(tile.width == 128 && tile.height == 64)
    }

    @Test
    fun `rain physics engine spawns crown splashes on hero text collision and steps glass droplets`() {
        val engine = RainPhysicsEngine()
        val heroBounds = Rect(left = 20f, top = 120f, right = 180f, bottom = 200f)
        val condBounds = Rect(left = 20f, top = 204f, right = 260f, bottom = 224f)
        val hdrBounds = Rect(left = 20f, top = 16f, right = 240f, bottom = 52f)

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
    fun `buildRemoteViews succeeds for static, 8-frame ViewFlipper, 4x3, 4x4, and launcher resize options`() {
        val resizeOptions = Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 320)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 240)
        }
        WidgetLayoutType.entries.forEach { layout ->
            val staticConfig = WeatherWidgetConfig(
                layoutType = layout,
                preset = WidgetStylePreset.DYNAMIC_WEATHER,
                enableWidgetDynamicEffects = false,
                showWidgetCelestial = true,
                widgetMoonSizeDp = 64,
                widgetSunSizeDp = 48,
                widgetCelestialPosition = WidgetCelestialPosition.TOP_CENTER
            )
            val flipConfig = staticConfig.copy(enableWidgetDynamicEffects = true)
            assertNotNull(xTerWeatherWidgetProvider.buildRemoteViews(context, staticConfig, null))
            assertNotNull(xTerWeatherWidgetProvider.buildRemoteViews(context, flipConfig, null))
            assertNotNull(xTerWeatherWidgetProvider.buildRemoteViews(context, flipConfig, null, resizeOptions))
        }
    }
}
