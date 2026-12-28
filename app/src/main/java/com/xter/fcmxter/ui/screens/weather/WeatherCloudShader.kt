package com.xter.fcmxter.ui.screens.weather

import android.graphics.Bitmap
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.xter.fcmxter.weather.SkyTimeOfDay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Flagship Apple iOS Weather / Xiaomi HyperOS procedural volumetric cloud engine:
 * - Android 13+ (API 33+): genuine 2D value noise -> 5-octave FBM -> Domain Warping
 *   (`q = fbm(p + t)`, `r = fbm(p + 2*q + t2)`, `density = fbm(p + 2.2*r)`) with directional
 *   derivative pseudo-normal lighting (`density(p + lightDir*eps) - density(p)`) for sunlit/moonlit
 *   silver-blue rims, deep midnight slate/navy self-shadowing, crepuscular rays, storm anvil flashes,
 *   and anti-banding hash dithering.
 * - Seamless Tileable Bitmap Fallback (API <= 32 / Battery Saver / Home-Screen Widgets):
 *   pre-generates periodic tileable domain-warped FBM cloud textures once on a background thread
 *   and scrolls 3 parallax copies smoothly across the viewport — ZERO polygons, triangles, or flat ellipses.
 */
object WeatherCloudShader {

    private const val VOLUMETRIC_CLOUDS_AGSL = """
        uniform float2 uResolution;
        uniform float uTime;
        uniform float uWindSpeed;
        uniform float2 uParallax;
        uniform float4 uTopColor;
        uniform float4 uMidColor;
        uniform float4 uBotColor;
        uniform float4 uCloudCoreColor;
        uniform float4 uCloudMidColor;
        uniform float4 uCloudRimColor;
        uniform float4 uGlowColor;
        uniform float uCloudDensity;
        uniform float uIsNight;
        uniform float uIsStorm;
        uniform float uIsGolden;
        uniform float uFlash;
        uniform float2 uCelestialPos;

        float hash21(float2 p) {
            p = fract(p * float2(127.1, 311.7));
            p += dot(p, p + 34.23);
            return fract(p.x * p.y);
        }

        float valueNoise(float2 p) {
            float2 i = floor(p);
            float2 f = fract(p);
            float2 u = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + float2(1.0, 0.0));
            float c = hash21(i + float2(0.0, 1.0));
            float d = hash21(i + float2(1.0, 1.0));
            return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
        }

        // 4-octave rotated FBM (octave rotation eliminates grid/diagonal artifacts)
        float fbm4(float2 p) {
            float v = 0.0;
            float amp = 0.52;
            float2 shift = float2(37.2, 19.7);
            for (int i = 0; i < 4; i++) {
                v += amp * valueNoise(p);
                p = float2(p.x * 0.80 - p.y * 0.60, p.x * 0.60 + p.y * 0.80) * 2.03 + shift;
                amp *= 0.50;
            }
            return v;
        }

        // 5-octave rotated FBM for sculpted, billowy volumetric cloud formations
        float fbm5(float2 p) {
            float v = 0.0;
            float amp = 0.51;
            float2 shift = float2(19.3, 41.7);
            for (int i = 0; i < 5; i++) {
                v += amp * valueNoise(p);
                p = float2(p.x * 0.80 - p.y * 0.60, p.x * 0.60 + p.y * 0.80) * 2.04 + shift;
                amp *= 0.49;
            }
            return v;
        }

        // Domain-warped cloud density field (Inigo Quilez / HyperOS volumetric style)
        float warpedCloud(float2 p, float t) {
            float2 q = float2(
                fbm4(p + float2(t * 0.075, 0.0)),
                fbm4(p + float2(5.2, 1.3) - float2(t * 0.042, t * 0.018))
            );
            float2 r = float2(
                fbm4(p + 2.0 * q + float2(1.7, 9.2) + float2(t * 0.095, 0.0)),
                fbm4(p + 2.0 * q + float2(8.3, 2.8) - float2(t * 0.055, t * 0.012))
            );
            return fbm5(p + 2.2 * r);
        }

        half4 main(float2 fragCoord) {
            float2 res = max(uResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float aspect = res.x / res.y;

            // Rich 3-stop atmospheric sky gradient
            float3 sky = uv.y < 0.52
                ? mix(uTopColor.rgb, uMidColor.rgb, uv.y / 0.52)
                : mix(uMidColor.rgb, uBotColor.rgb, (uv.y - 0.52) / 0.48);

            // Celestial scattering & subtle crepuscular rays on clear / golden hour daylight
            float2 celUv = uCelestialPos + uParallax * 0.030;
            float2 cDelta = (uv - celUv) * float2(aspect, 1.0);
            float cDist = length(cDelta);
            float corona = exp(-cDist * (uIsNight > 0.5 ? 4.6 : 2.5));
            float wideGlow = exp(-cDist * 1.25) * (uIsNight > 0.5 ? 0.14 : 0.28);
            sky += uGlowColor.rgb * (corona * (uIsNight > 0.5 ? 0.30 : 0.44) + wideGlow);

            if (uIsNight < 0.5 && uIsStorm < 0.5) {
                float angle = atan(cDelta.y, cDelta.x);
                float rays = pow(max(0.0, 0.5 + 0.5 * sin(angle * 9.0 + uTime * 0.08) * cos(angle * 5.0 - 0.7)), 3.0);
                float rayFade = exp(-cDist * 1.65) * (1.0 - clamp(uCloudDensity * 0.65, 0.0, 0.65));
                sky += uGlowColor.rgb * rays * rayFade * (uIsGolden > 0.5 ? 0.24 : 0.15);
            }

            // Internal storm lightning sky scatter
            if (uFlash > 0.01) {
                sky = mix(sky, float3(0.84, 0.91, 1.0), clamp(uFlash * 0.48, 0.0, 0.48));
            }

            if (uCloudDensity > 0.02) {
                float wind = clamp(uWindSpeed, 0.04, 0.40);
                float2 lightDir = normalize(float2(celUv.x - uv.x, celUv.y - uv.y - 0.35) + float2(0.001, -0.25));
                float threshold = mix(0.66, 0.30, clamp(uCloudDensity, 0.0, 1.0));

                // Far soft stratus deck (subtle parallax depth)
                float2 pFar = float2(
                    uv.x * aspect * 1.35 - uTime * (wind * 0.14) + uParallax.x * 0.020,
                    uv.y * 1.95 + uParallax.y * 0.012
                );
                float dFar = fbm4(pFar + float2(3.1, 7.4));
                float farMask = smoothstep(threshold + 0.06, 0.94, dFar) * smoothstep(1.06, 0.16, uv.y);
                float3 farCol = mix(uCloudCoreColor.rgb, uCloudMidColor.rgb, smoothstep(0.32, 0.85, dFar));
                sky = mix(sky, farCol, farMask * clamp(uCloudDensity * 0.42, 0.0, 0.44));

                // Main sculpted domain-warped volumetric deck with directional derivative pseudo-normal lighting
                float2 pMain = float2(
                    uv.x * aspect * 1.48 - uTime * (wind * 0.28) + uParallax.x * 0.052,
                    uv.y * 2.15 + uParallax.y * 0.028
                );
                float density = warpedCloud(pMain, uTime * (0.28 + wind * 0.6));
                // Offset density sample toward light source for silver-blue sunlit/moonlit rim & self-shadow
                float dLit = warpedCloud(pMain + lightDir * 0.095, uTime * (0.28 + wind * 0.6));
                float lightDeriv = density - dLit;

                // Crisp billowy coverage envelope tapering gently near bottom edge
                float mainMask = smoothstep(threshold, threshold + 0.34, density);
                mainMask *= smoothstep(1.05, 0.12, uv.y);

                // Dramatic high-contrast self-shadowing core -> lit silver-blue upper rim
                float litShade = clamp(0.42 + lightDeriv * 4.4, 0.0, 1.0);
                float ridgeRim = smoothstep(0.06, 0.36, mainMask) * (1.0 - smoothstep(0.54, 0.94, mainMask));
                float silverRim = clamp(ridgeRim * (0.55 + exp(-cDist * 1.6) * 0.72), 0.0, 1.0);

                float3 cloudCol = mix(uCloudCoreColor.rgb, uCloudMidColor.rgb, litShade);
                cloudCol = mix(cloudCol, uCloudRimColor.rgb, clamp(silverRim * (uIsStorm > 0.5 ? 0.32 : 0.78) + max(0.0, lightDeriv * 2.2), 0.0, 0.92));

                if (uFlash > 0.01) {
                    // Internal storm anvil flash glowing through thin cloud ridges
                    float anvilGlow = (1.0 - smoothstep(0.25, 0.88, density)) * 0.72 + ridgeRim * 0.85;
                    cloudCol += float3(0.58, 0.76, 1.0) * uFlash * anvilGlow;
                }

                // Thick core opacity creates authentic Xiaomi / Apple night-cloud depth
                float mainAlpha = mainMask * clamp(uCloudDensity * (uIsNight > 0.5 ? 0.88 : 0.78), 0.0, 0.90);
                sky = mix(sky, cloudCol, mainAlpha);

                // Delicate near foreground mist wisp drifting faster for tactile parallax
                float2 pNear = float2(
                    uv.x * aspect * 2.05 - uTime * (wind * 0.50) + uParallax.x * 0.095,
                    uv.y * 2.85 + uParallax.y * 0.045
                );
                float dNear = fbm4(pNear + float2(11.4, 4.9));
                float nearMask = smoothstep(threshold + 0.14, threshold + 0.48, dNear);
                nearMask *= smoothstep(0.92, 0.28, uv.y) * smoothstep(-0.04, 0.38, uv.y);
                float3 nearCol = mix(uCloudMidColor.rgb, uCloudRimColor.rgb, smoothstep(0.40, 0.90, dNear) * 0.72);
                sky = mix(sky, nearCol, nearMask * clamp(uCloudDensity * 0.24, 0.0, 0.28));
            }

            // Soft midnight horizon vignette keeping lower hero temperature readable
            float horizonDepth = smoothstep(0.60, 1.0, uv.y);
            sky = mix(sky, uTopColor.rgb * 0.78, horizonDepth * 0.28);

            // Subtle per-pixel anti-banding dither (±0.5 / 255)
            float dither = (hash21(fragCoord + fract(uTime) * 11.3) - 0.5) * (1.0 / 255.0);
            return half4(clamp(sky + dither, 0.0, 1.0), 1.0);
        }
    """

    @RequiresApi(33)
    class CloudShaderHolder {
        private val runtimeShader: RuntimeShader? = runCatching {
            RuntimeShader(VOLUMETRIC_CLOUDS_AGSL)
        }.getOrNull()

        fun createBrush(
            width: Float,
            height: Float,
            timeSec: Float,
            windSpeedKmh: Double,
            parallaxX: Float,
            parallaxY: Float,
            palette: CloudPalette,
            cloudDensity: Float,
            isNight: Boolean,
            isStorm: Boolean,
            isGolden: Boolean,
            flashIntensity: Float,
            celestialX: Float,
            celestialY: Float
        ): ShaderBrush? {
            val shader = runtimeShader ?: return null
            return runCatching {
                val windFactor = (windSpeedKmh.toFloat() / 38f).coerceIn(0.06f, 0.38f)
                shader.setFloatUniform("uResolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
                shader.setFloatUniform("uTime", timeSec)
                shader.setFloatUniform("uWindSpeed", windFactor)
                shader.setFloatUniform("uParallax", parallaxX, parallaxY)
                shader.setFloatUniform("uTopColor", palette.skyTop.red, palette.skyTop.green, palette.skyTop.blue, 1f)
                shader.setFloatUniform("uMidColor", palette.skyMid.red, palette.skyMid.green, palette.skyMid.blue, 1f)
                shader.setFloatUniform("uBotColor", palette.skyBot.red, palette.skyBot.green, palette.skyBot.blue, 1f)
                shader.setFloatUniform("uCloudCoreColor", palette.cloudCore.red, palette.cloudCore.green, palette.cloudCore.blue, 1f)
                shader.setFloatUniform("uCloudMidColor", palette.cloudMid.red, palette.cloudMid.green, palette.cloudMid.blue, 1f)
                shader.setFloatUniform("uCloudRimColor", palette.cloudRim.red, palette.cloudRim.green, palette.cloudRim.blue, 1f)
                shader.setFloatUniform("uGlowColor", palette.glow.red, palette.glow.green, palette.glow.blue, 1f)
                shader.setFloatUniform("uCloudDensity", cloudDensity.coerceIn(0f, 1f))
                shader.setFloatUniform("uIsNight", if (isNight) 1f else 0f)
                shader.setFloatUniform("uIsStorm", if (isStorm) 1f else 0f)
                shader.setFloatUniform("uIsGolden", if (isGolden) 1f else 0f)
                shader.setFloatUniform("uFlash", flashIntensity.coerceIn(0f, 1f))
                shader.setFloatUniform("uCelestialPos", celestialX, celestialY)
                ShaderBrush(shader)
            }.getOrNull()
        }
    }

    /**
     * Three distinct high-contrast sky & cloud palettes matching Apple iOS / Xiaomi Weather:
     * - Night Cloudy: deep midnight indigo `#0B1020 -> #161E35`, dark billowing cores `#0E1324`,
     *   soft moonlit lavender-silver rims `#5B6B8C`.
     * - Clear / Golden Hour / Daylight: rich azure or warm coral-gold sky with crisp sunlit white clouds.
     * - Rain / Thunderstorm: dramatic charcoal-blue storm anvils with cool electric flash rim.
     */
    data class CloudPalette(
        val skyTop: Color,
        val skyMid: Color,
        val skyBot: Color,
        val cloudCore: Color,
        val cloudMid: Color,
        val cloudRim: Color,
        val glow: Color
    )

    fun resolveCloudPalette(
        skyTime: SkyTimeOfDay,
        isStorm: Boolean,
        isRain: Boolean
    ): CloudPalette = when {
        isStorm -> CloudPalette(
            skyTop = Color(0xFF0A0F1C),
            skyMid = Color(0xFF151E30),
            skyBot = Color(0xFF233047),
            cloudCore = Color(0xFF0D1422),
            cloudMid = Color(0xFF253248),
            cloudRim = Color(0xFF6B81A3),
            glow = Color(0xFF93C5FD)
        )
        isRain && skyTime != SkyTimeOfDay.NIGHT -> CloudPalette(
            skyTop = Color(0xFF132238),
            skyMid = Color(0xFF223752),
            skyBot = Color(0xFF39516C),
            cloudCore = Color(0xFF1A2A3E),
            cloudMid = Color(0xFF475C76),
            cloudRim = Color(0xFFBACAE0),
            glow = Color(0xFFBAE6FD)
        )
        skyTime == SkyTimeOfDay.NIGHT -> CloudPalette(
            skyTop = Color(0xFF0B1020),
            skyMid = Color(0xFF11172B),
            skyBot = Color(0xFF161E35),
            cloudCore = Color(0xFF0E1324),
            cloudMid = Color(0xFF28334E),
            cloudRim = Color(0xFF5B6B8C),
            glow = Color(0xFF9CB4DE)
        )
        skyTime == SkyTimeOfDay.DUSK -> CloudPalette(
            skyTop = Color(0xFF141838),
            skyMid = Color(0xFF2C265E),
            skyBot = Color(0xFF5B3266),
            cloudCore = Color(0xFF1A193B),
            cloudMid = Color(0xFF5E416E),
            cloudRim = Color(0xFFFDA4AF),
            glow = Color(0xFFFB923C)
        )
        skyTime == SkyTimeOfDay.DAWN || skyTime == SkyTimeOfDay.GOLDEN_HOUR -> CloudPalette(
            skyTop = Color(0xFF1D3E78),
            skyMid = Color(0xFF5C4480),
            skyBot = Color(0xFFDC7244),
            cloudCore = Color(0xFF473358),
            cloudMid = Color(0xFFE09F7D),
            cloudRim = Color(0xFFFFF1D6),
            glow = Color(0xFFFDE047)
        )
        else -> CloudPalette(
            skyTop = Color(0xFF0A4F9E),
            skyMid = Color(0xFF1C75D2),
            skyBot = Color(0xFF54A8F0),
            cloudCore = Color(0xFF6B9FD4),
            cloudMid = Color(0xFFCDE4FA),
            cloudRim = Color(0xFFFFFFFF),
            glow = Color(0xFFFEF08A)
        )
    }

    /**
     * Integer color tuple matching [CloudPalette] for fast offscreen Bitmap synthesis (zero Compose boxing).
     */
    data class CloudArgbPalette(
        val skyTop: Int,
        val skyMid: Int,
        val skyBot: Int,
        val cloudCore: Int,
        val cloudMid: Int,
        val cloudRim: Int
    )

    fun resolveArgbPalette(
        skyTime: SkyTimeOfDay,
        isStorm: Boolean,
        isRain: Boolean
    ): CloudArgbPalette = when {
        isStorm -> CloudArgbPalette(
            skyTop = 0xFF0A0F1C.toInt(),
            skyMid = 0xFF151E30.toInt(),
            skyBot = 0xFF233047.toInt(),
            cloudCore = 0xFF0D1422.toInt(),
            cloudMid = 0xFF253248.toInt(),
            cloudRim = 0xFF6B81A3.toInt()
        )
        isRain && skyTime != SkyTimeOfDay.NIGHT -> CloudArgbPalette(
            skyTop = 0xFF132238.toInt(),
            skyMid = 0xFF223752.toInt(),
            skyBot = 0xFF39516C.toInt(),
            cloudCore = 0xFF1A2A3E.toInt(),
            cloudMid = 0xFF475C76.toInt(),
            cloudRim = 0xFFBACAE0.toInt()
        )
        skyTime == SkyTimeOfDay.NIGHT -> CloudArgbPalette(
            skyTop = 0xFF0B1020.toInt(),
            skyMid = 0xFF11172B.toInt(),
            skyBot = 0xFF161E35.toInt(),
            cloudCore = 0xFF0E1324.toInt(),
            cloudMid = 0xFF28334E.toInt(),
            cloudRim = 0xFF5B6B8C.toInt()
        )
        skyTime == SkyTimeOfDay.DUSK -> CloudArgbPalette(
            skyTop = 0xFF141838.toInt(),
            skyMid = 0xFF2C265E.toInt(),
            skyBot = 0xFF5B3266.toInt(),
            cloudCore = 0xFF1A193B.toInt(),
            cloudMid = 0xFF5E416E.toInt(),
            cloudRim = 0xFFFDA4AF.toInt()
        )
        skyTime == SkyTimeOfDay.DAWN || skyTime == SkyTimeOfDay.GOLDEN_HOUR -> CloudArgbPalette(
            skyTop = 0xFF1D3E78.toInt(),
            skyMid = 0xFF5C4480.toInt(),
            skyBot = 0xFFDC7244.toInt(),
            cloudCore = 0xFF473358.toInt(),
            cloudMid = 0xFFE09F7D.toInt(),
            cloudRim = 0xFFFFF1D6.toInt()
        )
        else -> CloudArgbPalette(
            skyTop = 0xFF0A4F9E.toInt(),
            skyMid = 0xFF1C75D2.toInt(),
            skyBot = 0xFF54A8F0.toInt(),
            cloudCore = 0xFF6B9FD4.toInt(),
            cloudMid = 0xFFCDE4FA.toInt(),
            cloudRim = 0xFFFFFFFF.toInt()
        )
    }

    /**
     * Generates a mathematically **horizontally tileable** domain-warped FBM volumetric cloud
     * bitmap with directional derivative pseudo-normal lighting. Because integer lattice X wraps
     * modulo `periodX`, scrolling copies side-by-side has ZERO seam and ZERO polygon artifacts.
     */
    fun generateSeamlessCloudLayerBitmap(
        width: Int = 256,
        height: Int = 128,
        coreColor: Int,
        midColor: Int,
        rimColor: Int,
        cloudDensity: Float,
        seedOffset: Float = 0f,
        maxAlpha: Float = 0.92f
    ): Bitmap {
        val safeW = width.coerceIn(64, 512)
        val safeH = height.coerceIn(32, 256)
        val pixels = IntArray(safeW * safeH)

        val cr = (coreColor shr 16) and 0xFF
        val cg = (coreColor shr 8) and 0xFF
        val cb = coreColor and 0xFF
        val mr = (midColor shr 16) and 0xFF
        val mg = (midColor shr 8) and 0xFF
        val mb = midColor and 0xFF
        val rr = (rimColor shr 16) and 0xFF
        val rg = (rimColor shr 8) and 0xFF
        val rb = rimColor and 0xFF

        val basePeriodX = 4
        val basePeriodY = 4
        val threshold = 0.64f - cloudDensity.coerceIn(0f, 1f) * 0.34f
        val feather = 0.32f
        val epsX = 0.08f
        val epsY = -0.11f

        for (y in 0 until safeH) {
            val v = y.toFloat() / safeH.toFloat()
            // Gentle vertical envelope keeping billowy tops clear and fading softly toward horizon
            val vEnv = smoothStep(0.0f, 0.16f, v) * smoothStep(1.0f, 0.18f, v)
            val py = v * 2.2f + seedOffset

            for (x in 0 until safeW) {
                val u = x.toFloat() / safeW.toFloat()
                val px = u * basePeriodX

                val d = sampleTileableWarpedDensity(px, py, basePeriodX, basePeriodY, seedOffset)
                val mask = smoothStep(threshold, threshold + feather, d) * vEnv
                if (mask <= 0.01f) {
                    pixels[y * safeW + x] = 0
                    continue
                }

                // Directional derivative pseudo-normal lighting (sun/moon above-right)
                val dLight = sampleTileableWarpedDensity(px + epsX, py + epsY, basePeriodX, basePeriodY, seedOffset)
                val slopeLit = ((d - dLight) * 4.5f + 0.44f).coerceIn(0f, 1f)
                val rimBand = smoothStep(0.05f, 0.34f, mask) * (1f - smoothStep(0.54f, 0.94f, mask))
                val rimMix = (rimBand * 0.72f + (d - dLight).coerceAtLeast(0f) * 2.4f).coerceIn(0f, 0.92f)

                val baseR = cr + (mr - cr) * slopeLit
                val baseG = cg + (mg - cg) * slopeLit
                val baseB = cb + (mb - cb) * slopeLit

                val outR = (baseR + (rr - baseR) * rimMix).roundToInt().coerceIn(0, 255)
                val outG = (baseG + (rg - baseG) * rimMix).roundToInt().coerceIn(0, 255)
                val outB = (baseB + (rb - baseB) * rimMix).roundToInt().coerceIn(0, 255)
                val outA = (mask * maxAlpha * 255f).roundToInt().coerceIn(0, 255)

                pixels[y * safeW + x] = (outA shl 24) or (outR shl 16) or (outG shl 8) or outB
            }
        }
        return Bitmap.createBitmap(pixels, safeW, safeH, Bitmap.Config.ARGB_8888)
    }

    /**
     * Smoothly scrolls 3 parallax copies of the pre-generated tileable domain-warped FBM cloud bitmap
     * for Android 12 or lower / Battery Saver — ZERO polygons, ZERO triangles, ZERO ellipses.
     */
    fun DrawScope.drawSeamlessFbmFallbackClouds(
        cloudTileFar: ImageBitmap,
        cloudTileMain: ImageBitmap,
        timeSec: Float,
        windSpeedKmh: Double,
        shiftX: Float,
        shiftY: Float,
        density: Float
    ) {
        if (density <= 0.02f) return
        val wind = (windSpeedKmh.toFloat() / 22f).coerceIn(0.35f, 2.2f)
        val w = size.width.roundToInt().coerceAtLeast(1)
        val h = size.height.roundToInt().coerceAtLeast(1)

        // Layer 1: Far slow high-altitude cirrus/stratus
        drawWrappedParallaxLayer(
            tile = cloudTileFar,
            scrollPx = timeSec * 10f * wind - shiftX * 0.35f,
            yOffsetPx = (shiftY * 0.25f).roundToInt(),
            drawWidth = (w * 1.15f).roundToInt(),
            drawHeight = (h * 0.86f).roundToInt(),
            alpha = (0.46f * density).coerceIn(0f, 0.52f)
        )
        // Layer 2: Main sculpted volumetric cloud deck
        drawWrappedParallaxLayer(
            tile = cloudTileMain,
            scrollPx = timeSec * 22f * wind - shiftX * 0.72f,
            yOffsetPx = (h * 0.02f + shiftY * 0.45f).roundToInt(),
            drawWidth = w,
            drawHeight = (h * 0.96f).roundToInt(),
            alpha = (0.90f * density).coerceIn(0f, 0.92f)
        )
        // Layer 3: Subtle near wisps for cinematic parallax depth
        drawWrappedParallaxLayer(
            tile = cloudTileFar,
            scrollPx = timeSec * 38f * wind + w * 0.42f - shiftX * 1.05f,
            yOffsetPx = (h * 0.14f + shiftY * 0.65f).roundToInt(),
            drawWidth = (w * 0.95f).roundToInt(),
            drawHeight = (h * 0.74f).roundToInt(),
            alpha = (0.28f * density).coerceIn(0f, 0.32f)
        )
    }

    private fun DrawScope.drawWrappedParallaxLayer(
        tile: ImageBitmap,
        scrollPx: Float,
        yOffsetPx: Int,
        drawWidth: Int,
        drawHeight: Int,
        alpha: Float
    ) {
        if (alpha <= 0.01f || drawWidth <= 0 || drawHeight <= 0) return
        val wrapped = ((scrollPx % drawWidth) + drawWidth) % drawWidth
        val startX = (-wrapped).roundToInt()
        drawImage(
            image = tile,
            dstOffset = IntOffset(startX, yOffsetPx),
            dstSize = IntSize(drawWidth, drawHeight),
            alpha = alpha
        )
        drawImage(
            image = tile,
            dstOffset = IntOffset(startX + drawWidth, yOffsetPx),
            dstSize = IntSize(drawWidth, drawHeight),
            alpha = alpha
        )
    }

    /**
     * Domain-warped tileable FBM cloud density in [0, 1] used by both Compose fallback
     * and WidgetRenderEngine so widget clouds match `Thời tiết -> Chung`.
     */
    fun sampleTileableWarpedDensity(
        px: Float,
        py: Float,
        periodX: Int,
        periodY: Int,
        seed: Float = 0f
    ): Float {
        val qx = sampleTileableFbm4(px + seed, py, periodX, periodY)
        val qy = sampleTileableFbm4(px + 1.3f, py + 2.7f + seed, periodX, periodY)
        val rx = sampleTileableFbm4(px + qx * 1.45f + 0.7f, py + qy * 1.45f + 1.9f, periodX, periodY)
        return sampleTileableFbm4(px + rx * 1.65f, py + qy * 1.25f + 0.4f, periodX, periodY)
    }

    /**
     * Periodic 4-octave FBM noise in [0, 1] that tiles seamlessly in X modulo [periodX].
     */
    fun sampleTileableFbm4(
        x: Float,
        y: Float,
        periodX: Int = 4,
        periodY: Int = 4
    ): Float {
        var v = 0f
        var amp = 0.52f
        var px = x
        var py = y
        var perX = periodX.coerceAtLeast(1)
        var perY = periodY.coerceAtLeast(1)
        for (i in 0 until 4) {
            v += amp * periodicValueNoise2D(px, py, perX, perY)
            px = px * 2f + 1.37f
            py = py * 2f + 2.91f
            perX *= 2
            perY *= 2
            amp *= 0.49f
        }
        return v.coerceIn(0f, 1f)
    }

    /**
     * Fast CPU 4-octave FBM noise helper preserved for unit tests & non-wrapping sampling.
     */
    fun sampleFbm4(x: Float, y: Float): Float {
        var v = 0f
        var amp = 0.52f
        var px = x
        var py = y
        for (i in 0 until 4) {
            v += amp * valueNoise2D(px, py)
            val rx = px * 0.80f - py * 0.60f + 13.7f
            val ry = px * 0.60f + py * 0.80f + 29.1f
            px = rx * 2.02f
            py = ry * 2.02f
            amp *= 0.49f
        }
        return v.coerceIn(0f, 1f)
    }

    private fun periodicValueNoise2D(x: Float, y: Float, periodX: Int, periodY: Int): Float {
        val fxFloor = floor(x)
        val fyFloor = floor(y)
        val ix0 = modPos(fxFloor.toInt(), periodX)
        val iy0 = modPos(fyFloor.toInt(), periodY)
        val ix1 = modPos(ix0 + 1, periodX)
        val iy1 = modPos(iy0 + 1, periodY)

        val fx = x - fxFloor
        val fy = y - fyFloor
        val ux = fx * fx * (3f - 2f * fx)
        val uy = fy * fy * (3f - 2f * fy)

        val a = hash2(ix0, iy0)
        val b = hash2(ix1, iy0)
        val c = hash2(ix0, iy1)
        val d = hash2(ix1, iy1)
        val ab = a + (b - a) * ux
        val cd = c + (d - c) * ux
        return ab + (cd - ab) * uy
    }

    private fun modPos(value: Int, modulus: Int): Int {
        val r = value % modulus
        return if (r < 0) r + modulus else r
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val span = edge1 - edge0
        if (abs(span) < 1e-6f) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / span).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun hash2(ix: Int, iy: Int): Float {
        var n = ix * 374761393 + iy * 668265263
        n = (n xor (n ushr 13)) * 1274126177
        return ((n xor (n ushr 16)) and 0x7fffffff) / 2147483647f
    }

    private fun valueNoise2D(x: Float, y: Float): Float {
        val ix = floor(x).toInt()
        val iy = floor(y).toInt()
        val fx = x - ix
        val fy = y - iy
        val ux = fx * fx * (3f - 2f * fx)
        val uy = fy * fy * (3f - 2f * fy)
        val a = hash2(ix, iy)
        val b = hash2(ix + 1, iy)
        val c = hash2(ix, iy + 1)
        val d = hash2(ix + 1, iy + 1)
        val ab = a + (b - a) * ux
        val cd = c + (d - c) * ux
        return ab + (cd - ab) * uy
    }

    fun isAgslSupported(): Boolean = Build.VERSION.SDK_INT >= 33

    /**
     * Convenience helper for rendering subtle sinusoidal edge wisps over the hero numeral.
     */
    fun subtleWispAlpha(timeSec: Float, phase: Float): Float =
        (0.08f + 0.05f * sin(timeSec * 0.45f + phase * PI.toFloat())).coerceIn(0.04f, 0.16f)

    /**
     * Convert Compose [Color] to packed ARGB int cleanly without allocating.
     */
    fun Color.toArgbInt(): Int =
        ((alpha * 255f).roundToInt().coerceIn(0, 255) shl 24) or
            ((red * 255f).roundToInt().coerceIn(0, 255) shl 16) or
            ((green * 255f).roundToInt().coerceIn(0, 255) shl 8) or
            (blue * 255f).roundToInt().coerceIn(0, 255)
}
