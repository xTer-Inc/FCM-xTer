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
import com.xter.fcmxter.weather.WidgetLayoutType
import com.xter.fcmxter.weather.WidgetStylePreset
import kotlin.math.sqrt

/**
 * High-DPI offscreen ARGB_8888 Widget Atmospheric Compositor matching `Thời tiết -> Chung`:
 * - Procedural 4-octave FBM volumetric cloud banks (bilinear-upscaled for silky smooth edges)
 * - Anti-banding ordered dither grain shader
 * - Directly composited photorealistic Moon phase / glowing Sun / Eclipse disc
 * - Starfield, sunbeams, fog bands, angled rain streaks, and glass-rim water droplets
 * - Dual-frame atmospheric shimmer for RemoteViews ViewFlipper
 * - Strict Binder IPC byte budget enforcement (< 820 KB total) preventing TransactionTooLargeException
 */
object WidgetRenderEngine {

    const val MAX_SINGLE_FRAME_BYTES = 720_000
    const val MAX_FLIP_FRAME_BYTES = 370_000
    const val MAX_TOTAL_REMOTE_VIEWS_BITMAP_BYTES = 820_000

    private val cacheLock = Any()
    private val bitmapCache = object : LinkedHashMap<String, Bitmap>(20, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
            size > 16
    }

    @Volatile
    private var ditherTileShader: BitmapShader? = null

    fun estimateArgb8888Bytes(width: Int, height: Int): Int =
        width.coerceAtLeast(1) * height.coerceAtLeast(1) * 4

    fun computeTargetDimensions(
        isFlipFrame: Boolean,
        layoutType: WidgetLayoutType
    ): Pair<Int, Int> {
        return if (isFlipFrame) {
            when (layoutType) {
                WidgetLayoutType.SMALL -> 380 to 190
                WidgetLayoutType.COMPACT -> 460 to 140
                WidgetLayoutType.WEEK_COMPACT,
                WidgetLayoutType.WEEK_WEATHER,
                WidgetLayoutType.LARGE_4X3,
                WidgetLayoutType.LARGE_4X4 -> 440 to 204
                WidgetLayoutType.LARGE_4X2,
                WidgetLayoutType.FLIP_CLOCK -> 440 to 196
            }
        } else {
            when (layoutType) {
                WidgetLayoutType.SMALL -> 520 to 260
                WidgetLayoutType.COMPACT -> 640 to 190
                WidgetLayoutType.WEEK_COMPACT,
                WidgetLayoutType.WEEK_WEATHER,
                WidgetLayoutType.LARGE_4X3,
                WidgetLayoutType.LARGE_4X4 -> 600 to 290
                WidgetLayoutType.LARGE_4X2,
                WidgetLayoutType.FLIP_CLOCK -> 600 to 270
            }
        }
    }

    fun shouldCompositeCelestialInBackground(config: WeatherWidgetConfig): Boolean =
        config.preset == WidgetStylePreset.DYNAMIC_WEATHER ||
            config.preset == WidgetStylePreset.COSMIC_DARK ||
            config.preset == WidgetStylePreset.SOFT_GLASS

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
        frameIndex: Int = 0
    ): Bitmap {
        val isNight = skyTime == SkyTimeOfDay.NIGHT || skyTime == SkyTimeOfDay.DUSK
        val moonBucket = moonPhase?.let { "${it.lunarDay}:${it.illuminationPercent / 5}" } ?: "none"
        val eclipseBucket = (solarEclipseProgress * 20f).toInt()
        val humidityBucket = if (humidityPercent >= 85) "wet" else "dry"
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
            frameIndex = frameIndex
        )
        synchronized(cacheLock) {
            bitmapCache[key]?.takeIf { !it.isRecycled }?.let { return it }
        }

        val (w, h) = computeTargetDimensions(isFlipFrame, config.layoutType)
        val rawBmp = renderCompositedSurface(
            width = w,
            height = h,
            config = config,
            weatherCode = weatherCode,
            skyTime = skyTime,
            humidityPercent = humidityPercent,
            moonPhase = moonPhase,
            solarEclipseProgress = solarEclipseProgress,
            frameIndex = frameIndex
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
        frameIndex: Int
    ): String = listOf(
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
        isFlipFrame.toString(),
        frameIndex.toString()
    ).joinToString(":")

    private fun getOrCreateDitherShader(): BitmapShader {
        ditherTileShader?.let { return it }
        val size = 64
        val tile = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        var seed = 0x517cc1b7
        for (i in pixels.indices) {
            seed = seed * 1664525 + 1013904223
            val luma = if ((seed ushr 31) == 0) 255 else 0
            val a = 4 + ((seed ushr 26) and 0x07)
            pixels[i] = Color.argb(a, luma, luma, luma)
        }
        tile.setPixels(pixels, 0, size, 0, 0, size, size)
        return BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also {
            ditherTileShader = it
        }
    }

    /**
     * Generates a silky procedural 4-octave FBM cloud overlay bitmap at compact resolution
     * and bilinearly stretches it onto the target widget canvas for ultra-smooth edges.
     */
    private fun createFbmCloudOverlay(
        litColor: Int,
        shadowColor: Int,
        cloudDensity: Float,
        offsetX: Float,
        alphaScale: Float
    ): Bitmap {
        val cw = 112
        val ch = 56
        val pixels = IntArray(cw * ch)
        val threshold = 0.60f - cloudDensity * 0.28f
        val range = (0.34f).coerceAtLeast(0.08f)

        val lr = Color.red(litColor)
        val lg = Color.green(litColor)
        val lb = Color.blue(litColor)
        val sr = Color.red(shadowColor)
        val sg = Color.green(shadowColor)
        val sb = Color.blue(shadowColor)

        for (y in 0 until ch) {
            val v = y.toFloat() / ch.toFloat()
            val vFade = (1f - ((v - 0.12f) / 0.88f).coerceIn(0f, 1f))
            for (x in 0 until cw) {
                val u = x.toFloat() / cw.toFloat()
                val n = WeatherCloudShader.sampleFbm4(u * 2.8f + offsetX, v * 2.1f + 1.4f)
                val mask = ((n - threshold) / range).coerceIn(0f, 1f)
                val smooth = mask * mask * (3f - 2f * mask)
                val a = (smooth * vFade * alphaScale * 255f).toInt().coerceIn(0, 255)
                if (a <= 2) {
                    pixels[y * cw + x] = Color.TRANSPARENT
                } else {
                    val lit = (1f - v * 0.65f + (n - 0.45f) * 0.8f).coerceIn(0f, 1f)
                    val r = (sr + (lr - sr) * lit).toInt().coerceIn(0, 255)
                    val g = (sg + (lg - sg) * lit).toInt().coerceIn(0, 255)
                    val b = (sb + (lb - sb) * lit).toInt().coerceIn(0, 255)
                    pixels[y * cw + x] = Color.argb(a, r, g, b)
                }
            }
        }
        return Bitmap.createBitmap(pixels, cw, ch, Bitmap.Config.ARGB_8888)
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
        isFrameB: Boolean
    ) {
        val count = if (isStorm) 14 else 9
        val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
        }
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(58, 15, 23, 42)
        }
        val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            strokeWidth = 1.4f * scaleRef
        }
        val seeds = floatArrayOf(
            0.08f, 0.19f, 0.31f, 0.44f, 0.58f, 0.69f, 0.81f,
            0.91f, 0.14f, 0.38f, 0.52f, 0.74f, 0.86f, 0.24f
        )
        for (i in 0 until count) {
            val sx = seeds[i % seeds.size]
            val slideShift = if (isFrameB && i % 3 == 0) 0.09f else 0f
            val sy = (0.09f + (i % 4) * 0.09f + slideShift).coerceAtMost(0.84f)
            val r = (2.6f + (i % 3) * 1.35f) * scaleRef
            val cx = wf * sx
            val cy = hf * sy

            if (isFrameB && i % 3 == 0) {
                trailPaint.shader = LinearGradient(
                    cx, cy - r * 5.2f, cx, cy - r * 0.5f,
                    Color.TRANSPARENT, Color.argb(72, 255, 255, 255),
                    Shader.TileMode.CLAMP
                )
                canvas.drawLine(cx, cy - r * 5.0f, cx, cy - r * 0.5f, trailPaint)
            }

            canvas.drawCircle(cx + r * 0.20f, cy + r * 0.24f, r * 1.04f, shadowPaint)
            dropPaint.shader = RadialGradient(
                cx - r * 0.25f, cy - r * 0.25f, r * 1.1f,
                intArrayOf(Color.argb(46, 255, 255, 255), Color.argb(72, 186, 230, 253), Color.argb(110, 255, 255, 255)),
                floatArrayOf(0f, 0.7f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r, dropPaint)
            canvas.drawCircle(cx - r * 0.34f, cy - r * 0.34f, (r * 0.27f).coerceAtLeast(0.9f), hlPaint)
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
        val isFrameB = frameIndex % 2 == 1

        val userBase = parseHexColor(config.backgroundColorHex, Color.parseColor("#141828"))
        val alpha = ((config.backgroundOpacity.coerceIn(0, 100) / 100f) * 255f).toInt()
        val radius = config.cornerRadiusDp.coerceIn(0, 36) * (1.85f * scaleRef)
        val inset = 1.6f * scaleRef
        val rect = RectF(inset, inset, wf - inset, hf - inset)

        val isStorm = weatherCode in listOf(95, 96, 99)
        val isRainOrStorm = isStorm || weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82)
        val isFog = weatherCode in listOf(45, 48)
        val isCloudy = weatherCode in listOf(2, 3)
        val isSunny = weatherCode in listOf(0, 1)
        val isNight = skyTime == SkyTimeOfDay.NIGHT || skyTime == SkyTimeOfDay.DUSK
        val showRimDroplets = isRainOrStorm || ((isNight || isFog) && humidityPercent >= 85)
        val lightTheme = config.preset == WidgetStylePreset.CLEAN_LIGHT ||
            (config.preset != WidgetStylePreset.DYNAMIC_WEATHER && isLightColor(userBase))

        val (topCol, botCol, glowCol) = when (config.preset) {
            WidgetStylePreset.DYNAMIC_WEATHER -> when {
                isStorm -> Triple(
                    Color.parseColor("#0B1120"),
                    Color.parseColor("#1E293B"),
                    Color.argb((alpha * 0.36f).toInt(), 129, 140, 248)
                )
                isRainOrStorm -> Triple(
                    Color.parseColor("#152944"),
                    Color.parseColor("#334155"),
                    Color.argb((alpha * 0.30f).toInt(), 56, 189, 248)
                )
                skyTime == SkyTimeOfDay.NIGHT -> Triple(
                    Color.parseColor("#050919"),
                    Color.parseColor("#1E2952"),
                    Color.argb((alpha * 0.30f).toInt(), 148, 163, 184)
                )
                skyTime == SkyTimeOfDay.DAWN || skyTime == SkyTimeOfDay.DUSK -> Triple(
                    Color.parseColor("#1E2952"),
                    Color.parseColor("#7E22CE"),
                    Color.argb((alpha * 0.40f).toInt(), 251, 146, 60)
                )
                skyTime == SkyTimeOfDay.GOLDEN_HOUR -> Triple(
                    Color.parseColor("#1E3A8A"),
                    Color.parseColor("#C2410C"),
                    Color.argb((alpha * 0.40f).toInt(), 253, 224, 71)
                )
                else -> Triple(
                    Color.parseColor("#0284C7"),
                    Color.parseColor("#1E40AF"),
                    Color.argb((alpha * 0.36f).toInt(), 125, 211, 252)
                )
            }
            WidgetStylePreset.COSMIC_DARK -> Triple(
                Color.parseColor("#050816"),
                Color.parseColor("#1E1B4B"),
                Color.argb((alpha * 0.32f).toInt(), 147, 197, 253)
            )
            WidgetStylePreset.SUNSET_GRADIENT -> Triple(
                Color.parseColor("#4A1942"),
                Color.parseColor("#C2410C"),
                Color.argb((alpha * 0.40f).toInt(), 251, 191, 36)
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
                blendColor(userBase, Color.parseColor("#0B0D14"), 0.42f),
                blendColor(userBase, Color.parseColor("#1E293B"), 0.42f),
                Color.argb((alpha * 0.18f).toInt(), 96, 165, 250)
            )
            WidgetStylePreset.MINIMAL_TRANSPARENT -> Triple(
                userBase,
                userBase,
                Color.TRANSPARENT
            )
            WidgetStylePreset.SOFT_GLASS -> {
                val tintTop = if (isNight) Color.parseColor("#0F172A") else Color.parseColor("#0C4A6E")
                val tintBot = if (isNight) Color.parseColor("#1E1B4B") else Color.parseColor("#1E3A8A")
                Triple(
                    blendColor(userBase, tintTop, 0.46f),
                    blendColor(userBase, tintBot, 0.48f),
                    Color.argb((alpha * 0.26f).toInt(), 56, 189, 248)
                )
            }
        }

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, wf, hf,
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
            // 1. Primary atmospheric glow
            if (Color.alpha(glowCol) > 0) {
                val gx = wf * (if (isFrameB) 0.72f else 0.78f)
                val gy = hf * (if (isFrameB) 0.28f else 0.22f)
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        gx, gy, wf * 0.52f,
                        glowCol,
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, glowPaint)
            }

            // 2. Cyber Neon secondary violet bloom
            if (config.preset == WidgetStylePreset.CYBER_NEON) {
                val neonLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wf * (if (isFrameB) 0.18f else 0.13f),
                        hf * 0.85f,
                        wf * 0.44f,
                        Color.argb((alpha * 0.34f).toInt(), 168, 85, 247),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, neonLeft)
            }

            // 3. Twinkling Starfield for Cosmic Dark or night skies
            val drawStars = config.preset == WidgetStylePreset.COSMIC_DARK ||
                ((config.preset == WidgetStylePreset.DYNAMIC_WEATHER || config.preset == WidgetStylePreset.SOFT_GLASS) &&
                    !lightTheme && isNight)
            if (drawStars) {
                val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                val coords = arrayOf(
                    Triple(0.08f, 0.16f, 1.8f), Triple(0.20f, 0.11f, 1.4f),
                    Triple(0.34f, 0.23f, 2.0f), Triple(0.48f, 0.13f, 1.5f),
                    Triple(0.60f, 0.22f, 1.9f), Triple(0.71f, 0.10f, 1.6f),
                    Triple(0.43f, 0.36f, 1.3f), Triple(0.27f, 0.42f, 1.7f),
                    Triple(0.56f, 0.47f, 1.5f), Triple(0.15f, 0.56f, 1.3f),
                    Triple(0.88f, 0.52f, 1.7f), Triple(0.92f, 0.19f, 1.4f)
                )
                coords.forEachIndexed { idx, (sx, sy, sr) ->
                    val twinkle = if ((idx % 2 == 0) xor isFrameB) 180 else 92
                    starPaint.color = Color.argb(twinkle, 241, 245, 249)
                    canvas.drawCircle(wf * sx, hf * sy, sr * scaleRef, starPaint)
                }
            }

            // 4. Directly composited Photorealistic Moon / Glowing Sun / Eclipse disc in sky canvas
            if (shouldCompositeCelestialInBackground(config)) {
                val discSize = (hf * 0.46f).toInt().coerceIn(52, 128)
                val celestialBmp = if (isNight || config.preset == WidgetStylePreset.COSMIC_DARK) {
                    moonPhase?.let { RealisticCelestialRenderer.renderMoonBitmap(it, sizePx = discSize, includeHalo = true) }
                } else if (solarEclipseProgress > 0.05f || isSunny || isCloudy) {
                    RealisticCelestialRenderer.renderSunBitmap(sizePx = discSize, eclipseFraction = solarEclipseProgress)
                } else null

                if (celestialBmp != null) {
                    val cx = wf * 0.63f - discSize / 2f
                    val cy = hf * 0.28f - discSize / 2f
                    val celPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        this.alpha = if (isRainOrStorm) 115 else 210
                    }
                    canvas.drawBitmap(celestialBmp, cx, cy, celPaint)
                }
            }

            // 5. Procedural 4-Octave FBM Volumetric Cloud Banks + Sunbeams + Fog + Rain + Droplets
            if (config.preset == WidgetStylePreset.DYNAMIC_WEATHER ||
                config.preset == WidgetStylePreset.SOFT_GLASS
            ) {
                val weatherScale = if (config.preset == WidgetStylePreset.DYNAMIC_WEATHER) 1f else 0.58f
                val drift = if (isFrameB) 0.34f else 0f

                if (isSunny && !isNight && !lightTheme) {
                    val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            wf * 0.68f, 0f, wf * 0.34f, hf,
                            Color.argb((42 * weatherScale).toInt(), 254, 240, 138),
                            Color.TRANSPARENT,
                            Shader.TileMode.CLAMP
                        )
                    }
                    val beam = Path().apply {
                        moveTo(wf * 0.58f + drift * 20f * scaleRef, 0f)
                        lineTo(wf * 0.78f + drift * 20f * scaleRef, 0f)
                        lineTo(wf * 0.46f, hf)
                        lineTo(wf * 0.22f, hf)
                        close()
                    }
                    canvas.drawPath(beam, beamPaint)
                }

                if (isCloudy || isFog || isRainOrStorm || !isNight) {
                    val cloudDensity = when {
                        isStorm -> 0.94f
                        isRainOrStorm -> 0.86f
                        isFog -> 0.72f
                        isCloudy -> 0.60f
                        else -> 0.28f
                    }
                    val litColor = when {
                        isStorm -> Color.rgb(100, 116, 139)
                        isRainOrStorm -> Color.rgb(203, 213, 225)
                        isNight -> Color.rgb(148, 163, 184)
                        skyTime == SkyTimeOfDay.DAWN || skyTime == SkyTimeOfDay.GOLDEN_HOUR -> Color.rgb(255, 237, 213)
                        skyTime == SkyTimeOfDay.DUSK -> Color.rgb(253, 164, 175)
                        else -> Color.WHITE
                    }
                    val shadowColor = when {
                        isStorm -> Color.rgb(30, 41, 59)
                        isRainOrStorm -> Color.rgb(51, 65, 85)
                        isNight -> Color.rgb(30, 41, 59)
                        skyTime == SkyTimeOfDay.DUSK -> Color.rgb(49, 46, 129)
                        else -> Color.rgb(147, 197, 253)
                    }
                    val fbmBmp = createFbmCloudOverlay(
                        litColor = litColor,
                        shadowColor = shadowColor,
                        cloudDensity = cloudDensity,
                        offsetX = drift,
                        alphaScale = (if (isRainOrStorm) 0.56f else 0.46f) * weatherScale
                    )
                    val cloudPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    canvas.drawBitmap(fbmBmp, null, RectF(0f, 0f, wf, hf * 0.84f), cloudPaint)
                }

                if (isFog) {
                    val fogPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                    for (band in 0..2) {
                        val by = hf * (0.42f + band * 0.20f)
                        fogPaint.shader = LinearGradient(
                            0f, by - 14f * scaleRef, 0f, by + 14f * scaleRef,
                            Color.TRANSPARENT,
                            Color.argb((42 * weatherScale).toInt(), 226, 232, 240),
                            Shader.TileMode.MIRROR
                        )
                        canvas.drawRect(0f, by - 14f * scaleRef, wf, by + 14f * scaleRef, fogPaint)
                    }
                }

                if (isRainOrStorm) {
                    val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((74 * weatherScale).toInt(), 224, 242, 254)
                        strokeWidth = 2.0f * scaleRef
                        strokeCap = Paint.Cap.ROUND
                    }
                    val yOffset = if (isFrameB) 16f * scaleRef else 0f
                    for (i in 0..17) {
                        val rx = ((i * 42f + 12f) * scaleRef) % wf
                        val ry = (((i * 31f + 8f) * scaleRef) + yOffset) % (hf * 0.82f)
                        canvas.drawLine(rx, ry, rx - 9f * scaleRef, ry + 26f * scaleRef, rainPaint)
                    }
                    if (isStorm && isFrameB) {
                        val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader = RadialGradient(
                                wf * 0.35f, hf * 0.20f, wf * 0.44f,
                                Color.argb(54, 224, 242, 254),
                                Color.TRANSPARENT,
                                Shader.TileMode.CLAMP
                            )
                        }
                        canvas.drawRect(rect, flashPaint)
                    }
                }

                if (showRimDroplets) {
                    drawGlassRimDroplets(canvas, wf, hf, scaleRef, isStorm, isFrameB)
                }
            }

            // 6. Subtle bottom scrim to guarantee razor-sharp text contrast across all skies
            if (!lightTheme) {
                val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        0f, hf * 0.56f, 0f, hf,
                        Color.TRANSPARENT,
                        Color.argb((alpha * 0.34f).toInt(), 6, 12, 24),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, scrimPaint)
            }

            // 7. Ordered anti-banding dither grain shader
            val ditherPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = getOrCreateDitherShader()
            }
            canvas.drawRect(rect, ditherPaint)

            // 8. iOS Liquid Glass top specular sheen
            val sheenAlpha = if (lightTheme) 56 else if (isFrameB) 44 else 34
            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, hf * 0.44f,
                    Color.argb(sheenAlpha, 255, 255, 255),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, sheenPaint)
        }
        canvas.restore()

        // Crisp Liquid Glass outer rim highlight
        if (!isMinimal) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when {
                    config.preset == WidgetStylePreset.CYBER_NEON -> Color.argb(156, 34, 211, 238)
                    lightTheme -> Color.argb(52, 15, 23, 42)
                    else -> Color.argb(82, 255, 255, 255)
                }
                style = Paint.Style.STROKE
                strokeWidth = (if (config.preset == WidgetStylePreset.CYBER_NEON) 2.5f else 2.2f) * scaleRef
            }
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        }
        return bmp
    }
}
