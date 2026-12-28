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
import com.xter.fcmxter.weather.SkyTimeOfDay
import com.xter.fcmxter.weather.WeatherWidgetConfig
import com.xter.fcmxter.weather.WidgetLayoutType
import com.xter.fcmxter.weather.WidgetStylePreset
import kotlin.math.sqrt

/**
 * High-DPI offscreen ARGB_8888 Widget Background Compositor with:
 * - Anti-banding ordered dither grain shader
 * - Volumetric layered clouds, sunbeams, fog bands, starfield, and rain streaks
 * - Dual-frame atmospheric shimmer support for RemoteViews ViewFlipper
 * - Hard Binder IPC byte budget enforcement (< 820 KB total) to prevent TransactionTooLargeException
 */
object WidgetRenderEngine {

    const val MAX_SINGLE_FRAME_BYTES = 720_000
    const val MAX_FLIP_FRAME_BYTES = 370_000
    const val MAX_TOTAL_REMOTE_VIEWS_BITMAP_BYTES = 820_000

    private val cacheLock = Any()
    private val bitmapCache = object : LinkedHashMap<String, Bitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
            size > 14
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
        isFlipFrame: Boolean = false,
        frameIndex: Int = 0
    ): Bitmap {
        val key = buildCacheKey(config, weatherCode, skyTime, isFlipFrame, frameIndex)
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
        config: WeatherWidgetConfig,
        weatherCode: Int,
        skyTime: SkyTimeOfDay,
        isFlipFrame: Boolean,
        frameIndex: Int
    ): String = listOf(
        config.preset.id,
        config.layoutType.id,
        weatherCode.toString(),
        skyTime.name,
        config.backgroundOpacity.toString(),
        config.cornerRadiusDp.toString(),
        config.backgroundColorHex,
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
            val a = 5 + ((seed ushr 26) and 0x07)
            pixels[i] = Color.argb(a, luma, luma, luma)
        }
        tile.setPixels(pixels, 0, size, 0, 0, size, size)
        return BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also {
            ditherTileShader = it
        }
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

    private fun renderCompositedSurface(
        width: Int,
        height: Int,
        config: WeatherWidgetConfig,
        weatherCode: Int,
        skyTime: SkyTimeOfDay,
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
        val lightTheme = config.preset == WidgetStylePreset.CLEAN_LIGHT ||
            (config.preset != WidgetStylePreset.DYNAMIC_WEATHER && isLightColor(userBase))

        val (topCol, botCol, glowCol) = when (config.preset) {
            WidgetStylePreset.DYNAMIC_WEATHER -> when {
                isStorm -> Triple(
                    Color.parseColor("#0F172A"),
                    Color.parseColor("#312E81"),
                    Color.argb((alpha * 0.34f).toInt(), 129, 140, 248)
                )
                isRainOrStorm -> Triple(
                    Color.parseColor("#152944"),
                    Color.parseColor("#334155"),
                    Color.argb((alpha * 0.30f).toInt(), 56, 189, 248)
                )
                skyTime == SkyTimeOfDay.NIGHT -> Triple(
                    Color.parseColor("#050919"),
                    Color.parseColor("#1E2952"),
                    Color.argb((alpha * 0.28f).toInt(), 148, 163, 184)
                )
                skyTime == SkyTimeOfDay.DAWN || skyTime == SkyTimeOfDay.DUSK -> Triple(
                    Color.parseColor("#1E2952"),
                    Color.parseColor("#7E22CE"),
                    Color.argb((alpha * 0.38f).toInt(), 251, 146, 60)
                )
                skyTime == SkyTimeOfDay.GOLDEN_HOUR -> Triple(
                    Color.parseColor("#1E3A8A"),
                    Color.parseColor("#C2410C"),
                    Color.argb((alpha * 0.38f).toInt(), 253, 224, 71)
                )
                else -> Triple(
                    Color.parseColor("#0284C7"),
                    Color.parseColor("#1E40AF"),
                    Color.argb((alpha * 0.34f).toInt(), 125, 211, 252)
                )
            }
            WidgetStylePreset.COSMIC_DARK -> Triple(
                Color.parseColor("#050816"),
                Color.parseColor("#1E1B4B"),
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
                Color.argb((alpha * 0.36f).toInt(), 34, 211, 238)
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
                val tintTop = if (skyTime == SkyTimeOfDay.NIGHT) Color.parseColor("#0F172A") else Color.parseColor("#0C4A6E")
                val tintBot = if (skyTime == SkyTimeOfDay.NIGHT) Color.parseColor("#1E1B4B") else Color.parseColor("#1E3A8A")
                Triple(
                    blendColor(userBase, tintTop, 0.46f),
                    blendColor(userBase, tintBot, 0.48f),
                    Color.argb((alpha * 0.24f).toInt(), 56, 189, 248)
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
            // 1. Subtle atmospheric anti-banding ordered grain
            val ditherPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = getOrCreateDitherShader()
            }
            canvas.drawRect(rect, ditherPaint)

            // 2. Primary atmospheric glow (drifts slightly in frame B)
            if (Color.alpha(glowCol) > 0) {
                val gx = wf * (if (isFrameB) 0.76f else 0.82f)
                val gy = hf * (if (isFrameB) 0.26f else 0.21f)
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        gx, gy, wf * 0.50f,
                        glowCol,
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, glowPaint)
            }

            // 3. Cyber Neon corner violet bloom
            if (config.preset == WidgetStylePreset.CYBER_NEON) {
                val neonLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        wf * (if (isFrameB) 0.18f else 0.13f),
                        hf * 0.85f,
                        wf * 0.44f,
                        Color.argb((alpha * 0.32f).toInt(), 168, 85, 247),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, neonLeft)
            }

            // 4. Crisp Starfield for Cosmic Dark or Night presets
            val drawStars = config.preset == WidgetStylePreset.COSMIC_DARK ||
                ((config.preset == WidgetStylePreset.DYNAMIC_WEATHER || config.preset == WidgetStylePreset.SOFT_GLASS) &&
                    !lightTheme && skyTime == SkyTimeOfDay.NIGHT)
            if (drawStars) {
                val starPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                val coords = arrayOf(
                    Triple(0.09f, 0.17f, 1.8f), Triple(0.21f, 0.11f, 1.4f),
                    Triple(0.35f, 0.24f, 2.0f), Triple(0.49f, 0.13f, 1.5f),
                    Triple(0.61f, 0.22f, 1.9f), Triple(0.71f, 0.10f, 1.6f),
                    Triple(0.43f, 0.36f, 1.3f), Triple(0.27f, 0.42f, 1.7f),
                    Triple(0.56f, 0.47f, 1.5f), Triple(0.15f, 0.56f, 1.3f),
                    Triple(0.88f, 0.51f, 1.7f), Triple(0.92f, 0.19f, 1.4f)
                )
                coords.forEachIndexed { idx, (sx, sy, sr) ->
                    val twinkle = if ((idx % 2 == 0) xor isFrameB) 165 else 95
                    starPaint.color = Color.argb(twinkle, 241, 245, 249)
                    canvas.drawCircle(wf * sx, hf * sy, sr * scaleRef, starPaint)
                }
            }

            // 5. Dynamic weather overlays (Volumetric clouds, Sunbeams, Fog bands, Rain/Storm)
            if (config.preset == WidgetStylePreset.DYNAMIC_WEATHER ||
                config.preset == WidgetStylePreset.SOFT_GLASS
            ) {
                val weatherScale = if (config.preset == WidgetStylePreset.DYNAMIC_WEATHER) 1f else 0.55f
                val drift = if (isFrameB) 16f * scaleRef else 0f

                if (isSunny && skyTime != SkyTimeOfDay.NIGHT && !lightTheme) {
                    val beamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = LinearGradient(
                            wf * 0.78f, 0f, wf * 0.38f, hf,
                            Color.argb((36 * weatherScale).toInt(), 254, 240, 138),
                            Color.TRANSPARENT,
                            Shader.TileMode.CLAMP
                        )
                    }
                    val beam = Path().apply {
                        moveTo(wf * 0.72f + drift * 0.3f, 0f)
                        lineTo(wf * 0.90f + drift * 0.3f, 0f)
                        lineTo(wf * 0.54f, hf)
                        lineTo(wf * 0.30f, hf)
                        close()
                    }
                    canvas.drawPath(beam, beamPaint)
                }

                if (isCloudy || isFog || isRainOrStorm) {
                    val cloudColor = if (isRainOrStorm) Color.rgb(148, 163, 184) else Color.WHITE
                    val cloudAlpha = ((if (isRainOrStorm) 54 else 44) * weatherScale).toInt()
                    val puffs = arrayOf(
                        Triple(0.24f, 0.22f, 108f),
                        Triple(0.37f, 0.17f, 128f),
                        Triple(0.51f, 0.24f, 100f),
                        Triple(0.75f, 0.29f, 118f)
                    )
                    val cPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                    for ((px, py, pr) in puffs) {
                        val cx = wf * px + drift
                        val cy = hf * py
                        val rad = pr * scaleRef
                        cPaint.shader = RadialGradient(
                            cx, cy, rad,
                            Color.argb(cloudAlpha, Color.red(cloudColor), Color.green(cloudColor), Color.blue(cloudColor)),
                            Color.TRANSPARENT,
                            Shader.TileMode.CLAMP
                        )
                        canvas.drawCircle(cx, cy, rad, cPaint)
                    }
                }

                if (isFog) {
                    val fogPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                    for (band in 0..2) {
                        val by = hf * (0.42f + band * 0.20f)
                        fogPaint.shader = LinearGradient(
                            0f, by - 14f * scaleRef, 0f, by + 14f * scaleRef,
                            Color.TRANSPARENT,
                            Color.argb((38 * weatherScale).toInt(), 226, 232, 240),
                            Shader.TileMode.MIRROR
                        )
                        canvas.drawRect(0f, by - 14f * scaleRef, wf, by + 14f * scaleRef, fogPaint)
                    }
                }

                if (isRainOrStorm) {
                    val rainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb((68 * weatherScale).toInt(), 186, 230, 253)
                        strokeWidth = 2.0f * scaleRef
                        strokeCap = Paint.Cap.ROUND
                    }
                    val yOffset = if (isFrameB) 14f * scaleRef else 0f
                    for (i in 0..15) {
                        val rx = ((i * 45f + 16f) * scaleRef) % wf
                        val ry = (((i * 33f + 10f) * scaleRef) + yOffset) % (hf * 0.78f)
                        canvas.drawLine(rx, ry, rx - 8f * scaleRef, ry + 26f * scaleRef, rainPaint)
                    }
                    if (isStorm && isFrameB) {
                        val flashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            shader = RadialGradient(
                                wf * 0.35f, hf * 0.20f, wf * 0.42f,
                                Color.argb(46, 224, 242, 254),
                                Color.TRANSPARENT,
                                Shader.TileMode.CLAMP
                            )
                        }
                        canvas.drawRect(rect, flashPaint)
                    }
                }
            }

            // 6. iOS Liquid Glass top specular highlight
            val sheenAlpha = if (lightTheme) 56 else if (isFrameB) 42 else 32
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

        // Crisp Liquid Glass outer rim stroke
        if (!isMinimal) {
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when {
                    config.preset == WidgetStylePreset.CYBER_NEON -> Color.argb(148, 34, 211, 238)
                    lightTheme -> Color.argb(48, 15, 23, 42)
                    else -> Color.argb(72, 255, 255, 255)
                }
                style = Paint.Style.STROKE
                strokeWidth = (if (config.preset == WidgetStylePreset.CYBER_NEON) 2.5f else 2.1f) * scaleRef
            }
            canvas.drawRoundRect(rect, radius, radius, strokePaint)
        }
        return bmp
    }
}
