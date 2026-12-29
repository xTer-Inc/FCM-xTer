package com.xter.fcmxter.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.xter.fcmxter.ui.screens.weather.WeatherCloudShader
import com.xter.fcmxter.weather.MoonPhaseInfo
import com.xter.fcmxter.weather.RealisticCelestialRenderer
import com.xter.fcmxter.weather.SkyTimeOfDay
import com.xter.fcmxter.weather.WeatherWidgetConfig
import com.xter.fcmxter.weather.WidgetCelestialPosition
import com.xter.fcmxter.weather.WidgetLayoutType
import com.xter.fcmxter.weather.WidgetStylePreset
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Offscreen ARGB_8888 Widget Atmospheric Compositor matching `Thời tiết -> Chung`:
 * - Reuses the exact horizontally tileable domain-warped FBM volumetric cloud generator from
 *   [WeatherCloudShader] (deep midnight indigo/navy cores with silver-lavender rims at night,
 *   sunlit azure/white by day, charcoal-blue storm anvils).
 * - Produces 8 seamlessly horizontally scrolled cloud frames for zero-flicker `ViewFlipper`
 *   cross-dissolve animation while strictly staying below Android's Binder IPC ceiling
 *   (< 820 KB total across all 8 frames).
 * - Composites the sharpened photorealistic Moon (night) or Sun/Eclipse (day) with user-configurable
 *   visibility, independent night/day dp sizing (24..96 dp), and 3 quick positions.
 */
object WidgetRenderEngine {

    const val FLIP_FRAME_COUNT = 8
    const val MAX_SINGLE_FRAME_BYTES = 720_000
    const val MAX_FLIP_FRAME_BYTES = 98_000
    const val MAX_TOTAL_REMOTE_VIEWS_BITMAP_BYTES = 820_000

    private val cacheLock = Any()
    private val bitmapCache = object : LinkedHashMap<String, Bitmap>(48, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
            size > 44
    }

    private val cloudTileCache = object : LinkedHashMap<String, Bitmap>(12, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
            size > 8
    }

    @Volatile
    private var ditherTileShader: BitmapShader? = null

    fun estimateArgb8888Bytes(width: Int, height: Int): Int =
        width.coerceAtLeast(1) * height.coerceAtLeast(1) * 4

    fun computeTargetDimensions(
        isFlipFrame: Boolean,
        layoutType: WidgetLayoutType
    ): Pair<Int, Int> = computeTargetDimensions(isFlipFrame, layoutType, minWidthDp = 0, minHeightDp = 0)

    fun computeTargetDimensions(
        isFlipFrame: Boolean,
        layoutType: WidgetLayoutType,
        minWidthDp: Int,
        minHeightDp: Int
    ): Pair<Int, Int> {
        val base = if (isFlipFrame) {
            // Sized so all 8 ARGB_8888 frames total ~732-772 KB (< 820 KB Binder IPC safety ceiling)
            when (layoutType) {
                WidgetLayoutType.SMALL -> 216 to 110
                WidgetLayoutType.COMPACT -> 260 to 88
                WidgetLayoutType.WEEK_COMPACT,
                WidgetLayoutType.WEEK_WEATHER,
                WidgetLayoutType.LARGE_4X3 -> 208 to 116
                WidgetLayoutType.LARGE_4X4 -> 184 to 130
                WidgetLayoutType.LARGE_4X2,
                WidgetLayoutType.FLIP_CLOCK -> 220 to 108
            }
        } else {
            when (layoutType) {
                WidgetLayoutType.SMALL -> 520 to 260
                WidgetLayoutType.COMPACT -> 640 to 190
                WidgetLayoutType.WEEK_COMPACT,
                WidgetLayoutType.WEEK_WEATHER,
                WidgetLayoutType.LARGE_4X3 -> 560 to 300
                WidgetLayoutType.LARGE_4X4 -> 500 to 350
                WidgetLayoutType.LARGE_4X2,
                WidgetLayoutType.FLIP_CLOCK -> 600 to 270
            }
        }
        if (minWidthDp <= 0 || minHeightDp <= 0) return base

        val aspect = (minWidthDp.toFloat() / minHeightDp.toFloat()).coerceIn(0.65f, 3.8f)
        val areaPx = base.first * base.second
        val targetW = sqrt(areaPx * aspect).roundToInt().coerceAtLeast(64)
        val targetH = (targetW / aspect).roundToInt().coerceAtLeast(48)
        val maxBytes = if (isFlipFrame) MAX_FLIP_FRAME_BYTES else MAX_SINGLE_FRAME_BYTES
        val currentBytes = estimateArgb8888Bytes(targetW, targetH)
        return if (currentBytes <= maxBytes) {
            targetW to targetH
        } else {
            val scale = sqrt(maxBytes.toFloat() / currentBytes.toFloat()) * 0.96f
            (targetW * scale).toInt().coerceAtLeast(64) to (targetH * scale).toInt().coerceAtLeast(48)
        }
    }

    fun shouldCompositeCelestialInBackground(config: WeatherWidgetConfig): Boolean =
        config.showWidgetCelestial &&
            config.backgroundOpacity > 20 &&
            (config.preset == WidgetStylePreset.DYNAMIC_WEATHER ||
                config.preset == WidgetStylePreset.COSMIC_DARK ||
                config.preset == WidgetStylePreset.SOFT_GLASS ||
                config.preset == WidgetStylePreset.SUNSET_GRADIENT ||
                config.preset == WidgetStylePreset.HYPEROS_DARK)

    fun enforceIpcBudget(bitmap: Bitmap, maxBytes: Int): Bitmap {
        val currentBytes = bitmap.allocationByteCount
        if (currentBytes <= maxBytes || bitmap.width <= 64 || bitmap.height <= 48) {
            return bitmap
        }
        val scale = sqrt(maxBytes.toFloat() / currentBytes.toFloat()) * 0.96f
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(64)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(48)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    fun renderBackgroundBitmap(
        config: WeatherWidgetConfig,
        weatherCode: Int,
        skyTime: SkyTimeOfDay,
        locationKey: String = "default",
        humidityPercent: Int = 65,
        moonPhase: MoonPhaseInfo? = null,
        solarEclipseProgress: Float = 0f,
        isFlipFrame: Boolean = false,
        frameIndex: Int = 0,
        minWidthDp: Int = 0,
        minHeightDp: Int = 0
    ): Bitmap {
        val isNight = skyTime == SkyTimeOfDay.NIGHT || skyTime == SkyTimeOfDay.DUSK
        val moonBucket = moonPhase?.let { "${it.lunarDay}:${it.illuminationPercent / 5}" } ?: "none"
        val eclipseBucket = (solarEclipseProgress * 20f).toInt()
        val humidityBucket = if (humidityPercent >= 85) "wet" else "dry"
        val safeFrame = ((frameIndex % FLIP_FRAME_COUNT) + FLIP_FRAME_COUNT) % FLIP_FRAME_COUNT
        val dimBucket = if (minWidthDp > 0 && minHeightDp > 0) "${minWidthDp / 24}x${minHeightDp / 24}" else "std"
        val key = buildCacheKey(
            locationKey = locationKey,
            config = config,
            weatherCode = weatherCode,
            isNight = isNight,
            skyTime = skyTime,
            humidityBucket = humidityBucket,
            moonBucket = moonBucket,
            eclipseBucket = eclipseBucket,
            isFlipFrame = isFlipFrame,
            frameIndex = safeFrame,
            dimBucket = dimBucket
        )
        synchronized(cacheLock) {
            bitmapCache[key]?.takeIf { !it.isRecycled }?.let { return it }
        }

        val (w, h) = computeTargetDimensions(isFlipFrame, config.layoutType, minWidthDp, minHeightDp)
        val rawBmp = renderCompositedSurface(
            width = w,
            height = h,
            config = config,
            weatherCode = weatherCode,
            skyTime = skyTime,
            humidityPercent = humidityPercent,
            moonPhase = moonPhase,
            solarEclipseProgress = solarEclipseProgress,
            frameIndex = safeFrame
        )
        val budget = if (isFlipFrame) MAX_FLIP_FRAME_BYTES else MAX_SINGLE_FRAME_BYTES
        val safeBmp = enforceIpcBudget(rawBmp, budget)

        synchronized(cacheLock) {
            bitmapCache[key] = safeBmp
        }
        return safeBmp
    }

    fun clearCache() {
        synchronized(cacheLock) {
            bitmapCache.clear()
            cloudTileCache.clear()
        }
    }

    private fun buildCacheKey(
        locationKey: String,
        config: WeatherWidgetConfig,
        weatherCode: Int,
        isNight: Boolean,
        skyTime: SkyTimeOfDay,
        humidityBucket: String,
        moonBucket: String,
        eclipseBucket: Int,
        isFlipFrame: Boolean,
        frameIndex: Int,
        dimBucket: String
    ): String {
        val activeCelSize = if (isNight || config.preset == WidgetStylePreset.COSMIC_DARK) {
            config.widgetMoonSizeDp.coerceIn(24, 96)
        } else {
            config.widgetSunSizeDp.coerceIn(24, 96)
        }
        return listOf(
            locationKey.take(24),
            config.preset.id,
            config.layoutType.id,
            weatherCode.toString(),
            if (isNight) "N" else "D",
            skyTime.name,
            config.backgroundOpacity.toString(),
            config.cornerRadiusDp.toString(),
            config.backgroundColorHex,
            humidityBucket,
            moonBucket,
            eclipseBucket.toString(),
            config.showWidgetCelestial.toString(),
            activeCelSize.toString(),
            config.widgetCelestialPosition.id,
            isFlipFrame.toString(),
            frameIndex.toString(),
            dimBucket
        ).joinToString(":")
    }

    private fun getOrCreateDitherShader(): BitmapShader {
        ditherTileShader?.let { return it }
        val size = 64
        val tile = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        var seed = 0x517cc1b7
        for (i in pixels.indices) {
            seed = seed * 1664525 + 1013904223
            val luma = if ((seed ushr 31) == 0) 255 else 0
            val a = 3 + ((seed ushr 26) and 0x05)
            pixels[i] = Color.argb(a, luma, luma, luma)
        }
        tile.setPixels(pixels, 0, size, 0, 0, size, size)
        return BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also {
            ditherTileShader = it
        }
    }

    private fun getOrCreateSeamlessCloudTile(
        palette: WeatherCloudShader.CloudArgbPalette,
        cloudDensity: Float,
        seedOffset: Float
    ): Bitmap {
        val densityBucket = (cloudDensity * 20f).roundToInt()
        val key = "${palette.cloudCore}:${palette.cloudMid}:${palette.cloudRim}:$densityBucket:$seedOffset"
        synchronized(cacheLock) {
            cloudTileCache[key]?.takeIf { !it.isRecycled }?.let { return it }
        }
        val tile = WeatherCloudShader.generateSeamlessCloudLayerBitmap(
            width = 256,
            height = 128,
            coreColor = palette.cloudCore,
            midColor = palette.cloudMid,
            rimColor = palette.cloudRim,
            cloudDensity = cloudDensity,
            seedOffset = seedOffset,
            maxAlpha = 0.94f
        )
        synchronized(cacheLock) {
            cloudTileCache[key] = tile
        }
        return tile
    }

    private fun drawScrolledTileLayer(
        canvas: Canvas,
        tile: Bitmap,
        wf: Float,
        scrollFraction: Float,
        topY: Float,
        bottomY: Float,
        alpha: Int
    ) {
        if (alpha <= 2) return
        val wrapped = ((scrollFraction % 1f) + 1f) % 1f
        val startX = -wrapped * wf
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.alpha = alpha.coerceIn(0, 255)
        }
        canvas.drawBitmap(tile, null, RectF(startX, topY, startX + wf, bottomY), paint)
        canvas.drawBitmap(tile, null, RectF(startX + wf, topY, startX + wf * 2f, bottomY), paint)
    }

    private fun parseHexColor(hex: String, fallback: Int): Int =
        runCatching { Color.parseColor(hex) }.getOrDefault(fallback)

    private fun blendColor(base: Int, tint: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(base) * inv + Color.red(tint) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(base) * inv + Color.green(tint) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(base) * inv + Color.blue(tint) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun isLightColor(color: Int): Boolean {
        val lum = 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)
        return lum > 175
    }

    private fun drawGlassRimDroplets(
        canvas: Canvas,
        wf: Float,
        hf: Float,
        scaleRef: Float,
        isStorm: Boolean,
        framePhase: Float
    ) {
        val count = if (isStorm) 12 else 8
        val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
        }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(58, 15, 23, 42)
        }
        val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeWidth = (1.3f * scaleRef).coerceAtLeast(0.8f)
        }
        val seeds = floatArrayOf(
            0.08f, 0.19f, 0.31f, 0.44f, 0.58f, 0.69f, 0.81f,
            0.91f, 0.14f, 0.38f, 0.52f, 0.74f
        )
        for (i in 0 until count) {
            val sx = seeds[i % seeds.size]
            val slideShift = if (i % 3 == 0) framePhase * 0.14f else 0f
            val sy = (0.10f + (i % 4) * 0.11f + slideShift) % 0.84f
            val r = ((2.4f + (i % 3) * 1.25f) * scaleRef).coerceAtLeast(1.3f)
            val cx = wf * sx
            val cy = hf * sy

            if (i % 3 == 0 && framePhase > 0.05f) {
                trailPaint.shader = LinearGradient(
                    cx, cy - r * 4.8f, cx, cy - r * 0.5f,
                    Color.TRANSPARENT, Color.argb(60, 255, 255, 255),
                    Shader.TileMode.CLAMP
                )
                canvas.drawLine(cx, cy - r * 4.6f, cx, cy - r * 0.5f, trailPaint)
            }

            canvas.drawCircle(cx + r * 0.20f, cy + r * 0.24f, r * 1.04f, shadowPaint)
            dropPaint.shader = RadialGradient(
                cx - r * 0.25f, cy - r * 0.25f, r * 1.1f,
                intArrayOf(
                    Color.argb(46, 255, 255, 255),
                    Color.argb(72, 186, 230, 253),
                    Color.argb(110, 255, 255, 255)
                ),
                floatArrayOf(0f, 0.7f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r, dropPaint)
            canvas.drawCircle(cx - r * 0.34f, cy - r * 0.34f, (r * 0.27f).coerceAtLeast(0.6f), hlPaint)
        }
    }

    private fun renderCompositedSurface(
        width: Int,
        height: Int,
        config: WeatherWidgetConfig,
        weatherCode: Int,
        skyTime: SkyTimeOfDay,
        humidityPercent: Int,
        moonPhase: MoonPhaseInfo?,
        solarEclipseProgress: Float,
        frameIndex: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val wf = width.toFloat()
        val hf = height.toFloat()
        val scaleRef = wf / 600f
        val framePhase = frameIndex.toFloat() / FLIP_FRAME_COUNT.toFloat()
        val cyclicWave = ((sin(framePhase * 2.0 * PI) + 1.0) * 0.5).toFloat()

        val userBase = parseHexColor(config.backgroundColorHex, Color.parseColor("#0B1020"))
        val alpha = ((config.backgroundOpacity.coerceIn(0, 100) / 100f) * 255f).toInt()
        val radius = config.cornerRadiusDp.coerceIn(0, 36) * (1.85f * scaleRef)
        val inset = (1.5f * scaleRef).coerceAtLeast(0.9f)
        val rect = RectF(inset, inset, wf - inset, hf - inset)

        val isStorm = weatherCode in listOf(95, 96, 99)
        val isRainOrStorm = isStorm || weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82)
        val isFog = weatherCode in listOf(45, 48)
        val isCloudy = weatherCode in listOf(1, 2, 3)
        val isSunny = weatherCode == 0
        val isNight = skyTime == SkyTimeOfDay.NIGHT || skyTime == SkyTimeOfDay.DUSK
        val showRimDroplets = isRainOrStorm || ((isNight || isFog) && humidityPercent >= 85)
        val lightTheme = config.preset == WidgetStylePreset.CLEAN_LIGHT ||
            (config.preset != WidgetStylePreset.DYNAMIC_WEATHER && isLightColor(userBase))

        val cloudPalette = WeatherCloudShader.resolveArgbPalette(skyTime, isStorm, isRainOrStorm)

        val (topCol, botCol, glowCol) = when (config.preset) {
            WidgetStylePreset.DYNAMIC_WEATHER -> Triple(
                cloudPalette.skyTop,
                cloudPalette.skyBot,
                Color.argb(
                    (alpha * 0.30f).toInt(),
                    Color.red(cloudPalette.cloudRim),
                    Color.green(cloudPalette.cloudRim),
                    Color.blue(cloudPalette.cloudRim)
                )
            )
            WidgetStylePreset.COSMIC_DARK -> Triple(
                Color.parseColor("#060916"),
                Color.parseColor("#161E35"),
                Color.argb((alpha * 0.30f).toInt(), 147, 197, 253)
            )
            WidgetStylePreset.SUNSET_GRADIENT -> Triple(
                Color.parseColor("#4A1942"),
                Color.parseColor("#C2410C"),
                Color.argb((alpha * 0.38f).toInt(), 251, 191, 36)
            )
            WidgetStylePreset.CYBER_NEON -> Triple(
                Color.parseColor("#08051A"),
                Color.parseColor("#1E103C"),
                Color.argb((alpha * 0.38f).toInt(), 34, 211, 238)
            )
            WidgetStylePreset.CLEAN_LIGHT -> Triple(
                blendColor(userBase, Color.parseColor("#FFFFFF"), 0.45f),
                blendColor(userBase, Color.parseColor("#E0F2FE"), 0.45f),
                Color.argb((alpha * 0.22f).toInt(), 56, 189, 248)
            )
            WidgetStylePreset.HYPEROS_DARK -> Triple(
                blendColor(userBase, Color.parseColor("#0B1020"), 0.56f),
                blendColor(userBase, Color.parseColor("#161E35"), 0.56f),
                Color.argb((alpha * 0.22f).toInt(), 91, 107, 140)
            )
            WidgetStylePreset.MINIMAL_TRANSPARENT -> Triple(
                userBase,
                userBase,
                Color.TRANSPARENT
            )
            WidgetStylePreset.SOFT_GLASS -> {
                val tintTop = if (isNight) cloudPalette.skyTop else Color.parseColor("#0A4F9E")
                val tintBot = if (isNight) cloudPalette.skyBot else Color.parseColor("#1C75D2")
                Triple(
                    blendColor(userBase, tintTop, 0.58f),
                    blendColor(userBase, tintBot, 0.58f),
                    Color.argb((alpha * 0.26f).toInt(), 91, 107, 140)
                )
            }
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, wf * 0.25f, hf,
                Color.argb(alpha, Color.red(topCol), Color.green(topCol), Color.blue(topCol)),
                Color.argb(alpha, Color.red(botCol), Color.green(botCol), Color.blue(botCol)),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, bgPaint)

        val clipPath = Path().apply {
            addRoundRect(rect, radius, radius, Path.Direction.CW)
        }
        canvas.save()
        canvas.clipPath(clipPath)

        val isMinimal = config.preset == WidgetStylePreset.MINIMAL_TRANSPARENT
        if (!isMinimal && alpha > 20) {
            val celCenterX = when (config.widgetCelestialPosition) {
                WidgetCelestialPosition.TOP_CENTER -> wf * 0.50f
                WidgetCelestialPosition.TOP_RIGHT -> wf * 0.65f
                WidgetCelestialPosition.BEHIND_TEXT -> wf * 0.29f
            }
            val celCenterY = when (config.widgetCelestialPosition) {
                WidgetCelestialPosition.TOP_CENTER -> hf * 0.27f
                WidgetCelestialPosition.TOP_RIGHT -> hf * 0.28f
                WidgetCelestialPosition.BEHIND_TEXT -> hf * 0.50f
            }

            if (Color.alpha(glowCol) > 0) {
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        celCenterX, celCenterY, wf * 0.48f,
                        glowCol,
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, glowPaint)
            }

            if (config.preset == WidgetStylePreset.CYBER_NEON) {
                val neonLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wf * (0.14f + 0.08f * sin(framePhase * PI * 2.0).toFloat()),
                        hf * 0.85f,
                        wf * 0.44f,
                        Color.argb((alpha * 0.34f).toInt(), 168, 85, 247),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, neonLeft)
            }

            // Gentle twinkling starfield for dark night skies
            val drawStars = config.preset == WidgetStylePreset.COSMIC_DARK ||
                ((config.preset == WidgetStylePreset.DYNAMIC_WEATHER ||
                    config.preset == WidgetStylePreset.SOFT_GLASS ||
                    config.preset == WidgetStylePreset.HYPEROS_DARK) &&
                    !lightTheme && isNight)
            if (drawStars) {
                val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                val coords = arrayOf(
                    Triple(0.08f, 0.16f, 1.6f), Triple(0.20f, 0.11f, 1.3f),
                    Triple(0.34f, 0.23f, 1.8f), Triple(0.48f, 0.13f, 1.4f),
                    Triple(0.60f, 0.22f, 1.7f), Triple(0.71f, 0.10f, 1.5f),
                    Triple(0.43f, 0.36f, 1.2f), Triple(0.27f, 0.42f, 1.6f),
                    Triple(0.56f, 0.47f, 1.4f), Triple(0.15f, 0.56f, 1.2f),
                    Triple(0.88f, 0.52f, 1.6f), Triple(0.92f, 0.19f, 1.3f)
                )
                coords.forEachIndexed { idx, (sx, sy, sr) ->
                    val wave = sin((framePhase * 2.0 * PI) + idx * 1.1).toFloat()
                    val twinkle = (130f + 50f * wave).toInt().coerceIn(65, 200)
                    starPaint.color = Color.argb(twinkle, 232, 240, 255)
                    canvas.drawCircle(wf * sx, hf * sy, (sr * scaleRef).coerceAtLeast(0.7f), starPaint)
                }
            }

            // Far cloud deck (scrolls cleanly 1 period over 8 frames -> zero jump between frame 7 and 0)
            val drawVolumetricClouds = (config.preset == WidgetStylePreset.DYNAMIC_WEATHER ||
                config.preset == WidgetStylePreset.SOFT_GLASS ||
                config.preset == WidgetStylePreset.HYPEROS_DARK ||
                config.preset == WidgetStylePreset.COSMIC_DARK) &&
                (isCloudy || isFog || isRainOrStorm || !isNight || config.preset == WidgetStylePreset.DYNAMIC_WEATHER)

            val cloudDensity = when {
                isStorm -> 0.96f
                isRainOrStorm -> 0.88f
                weatherCode == 3 -> 0.86f
                isFog -> 0.72f
                isCloudy -> 0.62f
                else -> 0.28f
            }
            val weatherScale = when (config.preset) {
                WidgetStylePreset.DYNAMIC_WEATHER -> 1.0f
                WidgetStylePreset.SOFT_GLASS -> 0.76f
                WidgetStylePreset.HYPEROS_DARK -> 0.62f
                else -> 0.44f
            }

            if (drawVolumetricClouds) {
                val farTile = getOrCreateSeamlessCloudTile(cloudPalette, (cloudDensity * 0.85f).coerceIn(0f, 1f), 2.1f)
                drawScrolledTileLayer(
                    canvas = canvas,
                    tile = farTile,
                    wf = wf,
                    scrollFraction = framePhase,
                    topY = -hf * 0.08f,
                    bottomY = hf * 0.92f,
                    alpha = (165f * weatherScale).roundToInt()
                )
            }

            // Photorealistic Moon (night) or Sun/Eclipse (day) sized cleanly for widget height
            if (shouldCompositeCelestialInBackground(config)) {
                val useMoon = isNight || config.preset == WidgetStylePreset.COSMIC_DARK
                val userSizeDp = (if (useMoon) config.widgetMoonSizeDp else config.widgetSunSizeDp)
                    .coerceIn(24, 96)
                val discPx = (userSizeDp * (hf / 128f)).roundToInt()
                    .coerceIn((hf * 0.16f).toInt().coerceAtLeast(16), (hf * 0.92f).toInt().coerceAtLeast(20))
                val renderRes = if (useMoon) 224 else 200
                val celestialBmp = if (useMoon) {
                    moonPhase?.let {
                        RealisticCelestialRenderer.renderMoonBitmap(it, sizePx = renderRes, includeHalo = true)
                    }
                } else {
                    RealisticCelestialRenderer.renderSunBitmap(sizePx = renderRes, eclipseFraction = solarEclipseProgress)
                }

                if (celestialBmp != null) {
                    val dstLeft = celCenterX - discPx / 2f
                    val dstTop = celCenterY - discPx / 2f
                    val celAlpha = when {
                        config.widgetCelestialPosition == WidgetCelestialPosition.BEHIND_TEXT ->
                            if (isRainOrStorm) 105 else 155
                        isRainOrStorm -> 145
                        else -> 238
                    }
                    val celPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        this.alpha = celAlpha
                    }
                    canvas.drawBitmap(celestialBmp, null, RectF(dstLeft, dstTop, dstLeft + discPx, dstTop + discPx), celPaint)
                }
            }

            // Near cloud deck (scrolls 2 full periods across 8 frames -> seamless loop with zero flicker)
            if (drawVolumetricClouds) {
                val nearTile = getOrCreateSeamlessCloudTile(cloudPalette, cloudDensity, 0.4f)
                drawScrolledTileLayer(
                    canvas = canvas,
                    tile = nearTile,
                    wf = wf,
                    scrollFraction = framePhase * 2f + 0.17f,
                    topY = hf * 0.04f,
                    bottomY = hf * 1.06f,
                    alpha = (195f * weatherScale * (if (config.widgetCelestialPosition == WidgetCelestialPosition.BEHIND_TEXT) 0.72f else 0.85f)).roundToInt()
                )
            }

            if (isSunny && !isNight && !lightTheme && config.preset == WidgetStylePreset.DYNAMIC_WEATHER) {
                val drift = sin(framePhase * PI * 2.0).toFloat() * 14f * scaleRef
                val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        celCenterX, 0f, wf * 0.34f, hf,
                        Color.argb(44, 254, 240, 138),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                val beam = Path().apply {
                    moveTo(celCenterX - 38f * scaleRef + drift, 0f)
                    lineTo(celCenterX + 42f * scaleRef + drift, 0f)
                    lineTo(wf * 0.46f, hf)
                    lineTo(wf * 0.22f, hf)
                    close()
                }
                canvas.drawPath(beam, beamPaint)
            }

            if (isFog && drawVolumetricClouds) {
                val fogPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (band in 0..2) {
                    val by = hf * (0.42f + band * 0.20f)
                    fogPaint.shader = LinearGradient(
                        0f, by - 14f * scaleRef, 0f, by + 14f * scaleRef,
                        Color.TRANSPARENT,
                        Color.argb((36 * weatherScale).toInt(), 210, 222, 238),
                        Shader.TileMode.MIRROR
                    )
                    canvas.drawRect(0f, by - 14f * scaleRef, wf, by + 14f * scaleRef, fogPaint)
                }
            }

            if (isRainOrStorm && drawVolumetricClouds) {
                val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb((74 * weatherScale).toInt(), 224, 242, 254)
                    strokeWidth = (1.8f * scaleRef).coerceAtLeast(1.0f)
                    strokeCap = Paint.Cap.ROUND
                }
                val yOffset = framePhase * hf * 0.85f
                for (i in 0..15) {
                    val rx = ((i * 44f + 10f) * scaleRef) % wf
                    val ry = (((i * 33f + 8f) * scaleRef) + yOffset) % (hf * 0.88f)
                    canvas.drawLine(rx, ry, rx - 8f * scaleRef, ry + 22f * scaleRef, rainPaint)
                }
                // Gentle smooth internal thundercloud shimmer (no abrupt 1-frame strobe flicker)
                if (isStorm) {
                    val glowAlpha = (14 + (cyclicWave * 28f).roundToInt()).coerceIn(10, 44)
                    val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = RadialGradient(
                            wf * 0.36f, hf * 0.22f, wf * 0.44f,
                            Color.argb(glowAlpha, 191, 219, 254),
                            Color.TRANSPARENT,
                            Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(rect, flashPaint)
                }
            }

            if (showRimDroplets && (config.preset == WidgetStylePreset.DYNAMIC_WEATHER || config.preset == WidgetStylePreset.SOFT_GLASS)) {
                drawGlassRimDroplets(canvas, wf, hf, scaleRef, isStorm, framePhase)
            }

            if (!lightTheme) {
                val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, hf * 0.54f, 0f, hf,
                        Color.TRANSPARENT,
                        Color.argb((alpha * 0.36f).toInt(), 6, 10, 22),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, scrimPaint)
            }

            val ditherPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = getOrCreateDitherShader()
            }
            canvas.drawRect(rect, ditherPaint)

            val sheenAlpha = if (lightTheme) 54 else 28
            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, hf * 0.38f,
                    Color.argb(sheenAlpha, 255, 255, 255),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, sheenPaint)
        }
        canvas.restore()

        if (!isMinimal) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when {
                    config.preset == WidgetStylePreset.CYBER_NEON -> Color.argb(156, 34, 211, 238)
                    lightTheme -> Color.argb(52, 15, 23, 42)
                    else -> Color.argb(72, 255, 255, 255)
                }
                style = Paint.Style.STROKE
                strokeWidth = (if (config.preset == WidgetStylePreset.CYBER_NEON) 2.4f else 2.0f) * scaleRef
            }
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        }
        return bmp
    }
}
