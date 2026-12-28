package com.xter.fcmxter

import android.content.Context
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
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
    fun `rendered single and flip widget bitmaps stay well below IPC binder ceiling`() {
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
                isFlipFrame = false,
                frameIndex = 0
            )
            assertTrue(single.allocationByteCount <= WidgetRenderEngine.MAX_SINGLE_FRAME_BYTES)

            // Verify cache hit returns identical instance
            val cached = WidgetRenderEngine.renderBackgroundBitmap(
                config = config,
                weatherCode = 95,
                skyTime = SkyTimeOfDay.NIGHT,
                isFlipFrame = false,
                frameIndex = 0
            )
            assertSame(single, cached)

            val frameA = WidgetRenderEngine.renderBackgroundBitmap(
                config = config,
                weatherCode = 63,
                skyTime = SkyTimeOfDay.GOLDEN_HOUR,
                isFlipFrame = true,
                frameIndex = 0
            )
            val frameB = WidgetRenderEngine.renderBackgroundBitmap(
                config = config,
                weatherCode = 63,
                skyTime = SkyTimeOfDay.GOLDEN_HOUR,
                isFlipFrame = true,
                frameIndex = 1
            )
            val totalBytes = frameA.allocationByteCount + frameB.allocationByteCount + (76 * 76 * 4)
            assertTrue(
                "Total RemoteViews bitmap bytes ($totalBytes) exceeded 820KB for ${preset.id}",
                totalBytes < WidgetRenderEngine.MAX_TOTAL_REMOTE_VIEWS_BITMAP_BYTES
            )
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
