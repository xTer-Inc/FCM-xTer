package com.xter.fcmxter.ui.screens.weather

import android.graphics.Bitmap
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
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
 * Flagship Apple Weather / Xiaomi HyperOS Weather procedural atmospheric shader engine:
 * - Android 13+ (API 33+): Real-time AGSL RuntimeShader with 5-7 adaptive FBM octaves,
 *   domain-warped 3-layer volumetric clouds (cirrus veil, mid cumulus/stratocumulus deck,
 *   foreground scud/fog), 2-step directional self-shadowing, Henyey-Greenstein forward scattering
 *   silver-lining, crepuscular rays, horizon atmospheric haze, HDR soft tone-mapping, and
 *   anti-banding dithering.
 * - Seamless Tileable Bitmap Fallback (API <= 32 / Battery Saver / Home-Screen Widgets):
 *   horizontally periodic domain-warped FBM cloud bitmaps rendered off the UI thread and scrolled
 *   with parallax — zero polygons, triangles, or flat ellipses.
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
        uniform float4 uHazeColor;
        uniform float uCloudDensity;
        uniform float uHazeFactor;
        uniform float uFogFactor;
        uniform float uIsNight;
        uniform float uIsStorm;
        uniform float uIsGolden;
        uniform float uSunIntensity;
        uniform float uSilverLining;
        uniform float uRayIntensity;
        uniform float uFlash;
        uniform float uOctaves;
        uniform float uEnableDither;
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

        // 4-octave rotated FBM for domain warp basis vectors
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

        // Adaptive 5..7-octave rotated FBM with constant loop bound (safe across all GPUs)
        float fbmAdaptive(float2 p, float octaves) {
            float v = 0.0;
            float amp = 0.51;
            float norm = 0.0;
            float2 shift = float2(19.3, 41.7);
            for (int i = 0; i < 7; i++) {
                float active = step(float(i), octaves - 0.5);
                v += active * amp * valueNoise(p);
                norm += active * amp;
                p = float2(p.x * 0.80 - p.y * 0.60, p.x * 0.60 + p.y * 0.80) * 2.04 + shift;
                amp *= 0.49;
            }
            return v / max(norm, 0.001);
        }

        // Double domain-warped volumetric cloud density field
        float warpedCloud(float2 p, float t, float octaves) {
            float2 q = float2(
                fbm4(p + float2(t * 0.072, 0.0)),
                fbm4(p + float2(5.2, 1.3) - float2(t * 0.038, t * 0.016))
            );
            float2 r = float2(
                fbm4(p + 1.95 * q + float2(1.7, 9.2) + float2(t * 0.088, 0.0)),
                fbm4(p + 1.95 * q + float2(8.3, 2.8) - float2(t * 0.048, t * 0.012))
            );
            return fbmAdaptive(p + 2.15 * r, octaves);
        }

        // Henyey-Greenstein forward scattering phase function approximation
        float hgPhase(float cosTheta, float g) {
            float g2 = g * g;
            float denom = pow(max(0.05, 1.0 + g2 - 2.0 * g * cosTheta), 1.5);
            return (1.0 - g2) / (4.0 * 3.14159 * denom);
        }

        // Soft filmic shoulder compression preventing blown-out neon highlights
        float3 softHdrToneMap(float3 c) {
            return (c * (1.0 + c * 0.12)) / (1.0 + c * 0.24);
        }

        half4 main(float2 fragCoord) {
            float2 res = max(uResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float aspect = res.x / res.y;

            // Smooth 3-stop atmospheric sky dome
            float3 sky = uv.y < 0.52
                ? mix(uTopColor.rgb, uMidColor.rgb, smoothstep(0.0, 0.52, uv.y))
                : mix(uMidColor.rgb, uBotColor.rgb, smoothstep(0.52, 1.0, uv.y));

            // Celestial atmospheric scattering & corona
            float2 celUv = uCelestialPos + uParallax * 0.032;
            float2 cDelta = (uv - celUv) * float2(aspect, 1.0);
            float cDist = length(cDelta);
            float corona = exp(-cDist * (uIsNight > 0.5 ? 4.4 : 2.5));
            float wideScatter = exp(-cDist * 1.25) * (uIsNight > 0.5 ? 0.14 : 0.26);
            sky += uGlowColor.rgb * (corona * (uIsNight > 0.5 ? 0.28 : 0.42) + wideScatter) * uSunIntensity;

            // Subtle crepuscular sunbeams filtering through partial cloud openings
            if (uRayIntensity > 0.01 && uIsNight < 0.5 && uIsStorm < 0.5) {
                float angle = atan(cDelta.y, cDelta.x);
                float beams = pow(max(0.0, 0.5 + 0.5 * sin(angle * 9.0 + uTime * 0.07) * cos(angle * 5.0 - 0.7)), 2.8);
                float beamFade = exp(-cDist * 1.55) * (1.0 - clamp(uCloudDensity * 0.62, 0.0, 0.62));
                sky += uGlowColor.rgb * beams * beamFade * uRayIntensity * (uIsGolden > 0.5 ? 1.15 : 0.78);
            }

            // Soft internal storm sheet illumination in upper sky
            if (uFlash > 0.01) {
                float sheetGrad = smoothstep(0.95, 0.05, uv.y);
                sky = mix(sky, float3(0.76, 0.86, 1.0), clamp(uFlash * 0.34 * sheetGrad, 0.0, 0.38));
            }

            if (uCloudDensity > 0.02) {
                float wind = clamp(uWindSpeed, 0.05, 0.44);
                float2 lightDir = normalize(float2(celUv.x - uv.x, celUv.y - uv.y - 0.32) + float2(0.001, -0.25));
                float threshold = mix(0.67, 0.29, clamp(uCloudDensity, 0.0, 1.0));

                // Layer 1: High-altitude soft cirrus / stratus veil (slowest parallax)
                float2 pFar = float2(
                    uv.x * aspect * 1.32 - uTime * (wind * 0.13) + uParallax.x * 0.018,
                    uv.y * 1.90 + uParallax.y * 0.010
                );
                float dFar = fbm4(pFar + float2(3.1, 7.4));
                float farMask = smoothstep(threshold + 0.06, 0.94, dFar) * smoothstep(1.06, 0.14, uv.y);
                float3 farCol = mix(uCloudCoreColor.rgb, uCloudMidColor.rgb, smoothstep(0.32, 0.86, dFar));
                sky = mix(sky, farCol, farMask * clamp(uCloudDensity * 0.42, 0.0, 0.44));

                // Layer 2: Main sculpted volumetric cumulus/stratocumulus deck
                float2 pMain = float2(
                    uv.x * aspect * 1.46 - uTime * (wind * 0.27) + uParallax.x * 0.050,
                    uv.y * 2.12 + uParallax.y * 0.026
                );
                float warpTime = uTime * (0.26 + wind * 0.55);
                float density = warpedCloud(pMain, warpTime, uOctaves);

                // 2-step directional self-shadowing toward celestial light source
                float dLitNear = warpedCloud(pMain + lightDir * 0.075, warpTime, max(4.0, uOctaves - 1.0));
                float dLitFar = fbm4(pMain + lightDir * 0.165 + float2(warpTime * 0.04, 0.0));
                float lightDeriv = (density - dLitNear) * 0.72 + (density - dLitFar) * 0.28;

                float mainMask = smoothstep(threshold, threshold + 0.34, density);
                mainMask *= smoothstep(1.05, 0.10, uv.y);

                // Forward scattering silver-lining around celestial glow & lit upper ridges
                float cosAngle = clamp(1.0 - cDist * 1.35, -1.0, 1.0);
                float hgScatter = clamp(hgPhase(cosAngle, 0.52) * 0.65, 0.0, 1.2);
                float litShade = clamp(0.42 + lightDeriv * 4.2, 0.0, 1.0);
                float ridgeRim = smoothstep(0.05, 0.35, mainMask) * (1.0 - smoothstep(0.55, 0.94, mainMask));
                float silverRim = clamp(ridgeRim * (0.50 + hgScatter * uSilverLining), 0.0, 1.0);

                float3 cloudCol = mix(uCloudCoreColor.rgb, uCloudMidColor.rgb, litShade);
                float rimFactor = clamp(silverRim * (uIsStorm > 0.5 ? 0.34 : 0.80) + max(0.0, lightDeriv * 2.1), 0.0, 0.92);
                cloudCol = mix(cloudCol, uCloudRimColor.rgb, rimFactor);

                // Cloud-internal thunderstorm illumination along thin ridges
                if (uFlash > 0.01) {
                    float anvilGlow = (1.0 - smoothstep(0.24, 0.88, density)) * 0.68 + ridgeRim * 0.88;
                    cloudCol += float3(0.58, 0.76, 1.0) * uFlash * anvilGlow * 0.82;
                }

                float mainAlpha = mainMask * clamp(uCloudDensity * (uIsNight > 0.5 ? 0.88 : 0.78), 0.0, 0.90);
                sky = mix(sky, cloudCol, mainAlpha);

                // Layer 3: Near drifting scud/fog mist band (fastest parallax)
                float2 pNear = float2(
                    uv.x * aspect * 2.02 - uTime * (wind * 0.48) + uParallax.x * 0.090,
                    uv.y * 2.75 + uParallax.y * 0.042
                );
                float dNear = fbm4(pNear + float2(11.4, 4.9));
                float nearThreshold = mix(threshold + 0.14, 0.24, clamp(uFogFactor, 0.0, 1.0));
                float nearMask = smoothstep(nearThreshold, nearThreshold + 0.36, dNear);
                nearMask *= smoothstep(0.95, 0.24, uv.y) * smoothstep(-0.04, 0.34, uv.y);
                float3 nearCol = mix(uCloudMidColor.rgb, uCloudRimColor.rgb, smoothstep(0.38, 0.90, dNear) * 0.68);
                float nearAlpha = nearMask * clamp(uCloudDensity * 0.24 + uFogFactor * 0.32, 0.0, 0.48);
                sky = mix(sky, nearCol, nearAlpha);
            }

            // Atmospheric horizon scattering haze & lower typography scrim
            float horizonBand = smoothstep(0.48, 1.0, uv.y);
            sky = mix(sky, uHazeColor.rgb, horizonBand * clamp(uHazeFactor * 0.38, 0.0, 0.36));
            float legibilityScrim = smoothstep(0.64, 1.0, uv.y);
            sky = mix(sky, uTopColor.rgb * 0.76, legibilityScrim * 0.24);

            sky = softHdrToneMap(sky);

            // Subtle temporal-spatial anti-banding dither
            float dither = uEnableDither > 0.5
                ? (hash21(fragCoord + fract(uTime) * 7.3) - 0.5) * (1.0 / 255.0)
                : 0.0;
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
            parallaxX: Float,
            parallaxY: Float,
            atmosphere: WeatherAtmosphericState,
            quality: ShaderQualityProfile,
            flashIntensity: Float
        ): ShaderBrush? {
            val shader = runtimeShader ?: return null
            return runCatching {
                shader.setFloatUniform("uResolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
                shader.setFloatUniform("uTime", timeSec)
                shader.setFloatUniform("uWindSpeed", atmosphere.windFactor.coerceIn(0.05f, 0.44f))
                shader.setFloatUniform("uParallax", parallaxX, parallaxY)
                shader.setFloatUniform("uTopColor", atmosphere.skyTop.red, atmosphere.skyTop.green, atmosphere.skyTop.blue, 1f)
                shader.setFloatUniform("uMidColor", atmosphere.skyMid.red, atmosphere.skyMid.green, atmosphere.skyMid.blue, 1f)
                shader.setFloatUniform("uBotColor", atmosphere.skyBot.red, atmosphere.skyBot.green, atmosphere.skyBot.blue, 1f)
                shader.setFloatUniform("uCloudCoreColor", atmosphere.cloudCore.red, atmosphere.cloudCore.green, atmosphere.cloudCore.blue, 1f)
                shader.setFloatUniform("uCloudMidColor", atmosphere.cloudMid.red, atmosphere.cloudMid.green, atmosphere.cloudMid.blue, 1f)
                shader.setFloatUniform("uCloudRimColor", atmosphere.cloudRim.red, atmosphere.cloudRim.green, atmosphere.cloudRim.blue, 1f)
                shader.setFloatUniform("uGlowColor", atmosphere.glowColor.red, atmosphere.glowColor.green, atmosphere.glowColor.blue, 1f)
                shader.setFloatUniform("uHazeColor", atmosphere.hazeColor.red, atmosphere.hazeColor.green, atmosphere.hazeColor.blue, 1f)
                shader.setFloatUniform("uCloudDensity", atmosphere.cloudDensity.coerceIn(0f, 1f))
                shader.setFloatUniform("uHazeFactor", atmosphere.hazeFactor.coerceIn(0f, 1f))
                shader.setFloatUniform("uFogFactor", atmosphere.fogFactor.coerceIn(0f, 1f))
                shader.setFloatUniform("uIsNight", if (atmosphere.isNight) 1f else 0f)
                shader.setFloatUniform("uIsStorm", if (atmosphere.stormFactor > 0.35f) 1f else 0f)
                shader.setFloatUniform("uIsGolden", if (atmosphere.isGolden) 1f else 0f)
                shader.setFloatUniform("uSunIntensity", atmosphere.sunLightIntensity.coerceIn(0f, 1.5f))
                shader.setFloatUniform("uSilverLining", atmosphere.silverLiningIntensity.coerceIn(0f, 1.5f))
                shader.setFloatUniform("uRayIntensity", if (quality.enableCrepuscularRays) atmosphere.rayIntensity else 0f)
                shader.setFloatUniform("uFlash", flashIntensity.coerceIn(0f, 1f))
                shader.setFloatUniform("uOctaves", quality.fbmOctaves.toFloat().coerceIn(4f, 7f))
                shader.setFloatUniform("uEnableDither", if (quality.enableDither) 1f else 0f)
                shader.setFloatUniform("uCelestialPos", atmosphere.celestialX, atmosphere.celestialY)
                ShaderBrush(shader)
            }.getOrNull()
        }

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
            val state = WeatherAtmosphericState(
                skyTop = palette.skyTop,
                skyMid = palette.skyMid,
                skyBot = palette.skyBot,
                cloudCore = palette.cloudCore,
                cloudMid = palette.cloudMid,
                cloudRim = palette.cloudRim,
                glowColor = palette.glow,
                hazeColor = palette.skyBot,
                cloudDensity = cloudDensity,
                hazeFactor = 0.25f,
                fogFactor = 0f,
                rainFactor = 0f,
                stormFactor = if (isStorm) 1f else 0f,
                snowFactor = 0f,
                isNight = isNight,
                isGolden = isGolden,
                sunLightIntensity = if (isNight) 0.55f else 0.95f,
                silverLiningIntensity = 0.85f,
                rayIntensity = if (isGolden) 0.24f else 0.14f,
                windFactor = (windSpeedKmh.toFloat() / 38f).coerceIn(0.06f, 0.40f),
                celestialX = celestialX,
                celestialY = celestialY
            )
            return createBrush(
                width = width,
                height = height,
                timeSec = timeSec,
                parallaxX = parallaxX,
                parallaxY = parallaxY,
                atmosphere = state,
                quality = ShaderQualityProfile.HIGH,
                flashIntensity = flashIntensity
            )
        }
    }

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
            skyTop = Color(0xFF070C17),
            skyMid = Color(0xFF121C2F),
            skyBot = Color(0xFF1E2B44),
            cloudCore = Color(0xFF0B111F),
            cloudMid = Color(0xFF212E45),
            cloudRim = Color(0xFF6880A6),
            glow = Color(0xFF93C5FD)
        )
        isRain && skyTime != SkyTimeOfDay.NIGHT -> CloudPalette(
            skyTop = Color(0xFF14243A),
            skyMid = Color(0xFF233954),
            skyBot = Color(0xFF39526E),
            cloudCore = Color(0xFF1B2B40),
            cloudMid = Color(0xFF445A74),
            cloudRim = Color(0xFFB3C5DC),
            glow = Color(0xFFBAE6FD)
        )
        skyTime == SkyTimeOfDay.NIGHT -> CloudPalette(
            skyTop = Color(0xFF080D1C),
            skyMid = Color(0xFF10172C),
            skyBot = Color(0xFF17203A),
            cloudCore = Color(0xFF0C1224),
            cloudMid = Color(0xFF24304C),
            cloudRim = Color(0xFF64779C),
            glow = Color(0xFFA5BEE8)
        )
        skyTime == SkyTimeOfDay.DUSK -> CloudPalette(
            skyTop = Color(0xFF161A3E),
            skyMid = Color(0xFF392964),
            skyBot = Color(0xFF8C3E62),
            cloudCore = Color(0xFF1E1A3E),
            cloudMid = Color(0xFF6D4474),
            cloudRim = Color(0xFFFDA4AF),
            glow = Color(0xFFFB923C)
        )
        skyTime == SkyTimeOfDay.DAWN || skyTime == SkyTimeOfDay.GOLDEN_HOUR -> CloudPalette(
            skyTop = Color(0xFF183A73),
            skyMid = Color(0xFF5D4682),
            skyBot = Color(0xFFDC7244),
            cloudCore = Color(0xFF47355C),
            cloudMid = Color(0xFFE09F7D),
            cloudRim = Color(0xFFFFF1D6),
            glow = Color(0xFFFDE047)
        )
        else -> CloudPalette(
            skyTop = Color(0xFF0A4D9B),
            skyMid = Color(0xFF1A73CF),
            skyBot = Color(0xFF53A6EF),
            cloudCore = Color(0xFF5D92CB),
            cloudMid = Color(0xFFC8E2FA),
            cloudRim = Color(0xFFFFFFFF),
            glow = Color(0xFFFEF08A)
        )
    }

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
            skyTop = 0xFF070C17.toInt(),
            skyMid = 0xFF121C2F.toInt(),
            skyBot = 0xFF1E2B44.toInt(),
            cloudCore = 0xFF0B111F.toInt(),
            cloudMid = 0xFF212E45.toInt(),
            cloudRim = 0xFF6880A6.toInt()
        )
        isRain && skyTime != SkyTimeOfDay.NIGHT -> CloudArgbPalette(
            skyTop = 0xFF14243A.toInt(),
            skyMid = 0xFF233954.toInt(),
            skyBot = 0xFF39526E.toInt(),
            cloudCore = 0xFF1B2B40.toInt(),
            cloudMid = 0xFF445A74.toInt(),
            cloudRim = 0xFFB3C5DC.toInt()
        )
        skyTime == SkyTimeOfDay.NIGHT -> CloudArgbPalette(
            skyTop = 0xFF080D1C.toInt(),
            skyMid = 0xFF10172C.toInt(),
            skyBot = 0xFF17203A.toInt(),
            cloudCore = 0xFF0C1224.toInt(),
            cloudMid = 0xFF24304C.toInt(),
            cloudRim = 0xFF64779C.toInt()
        )
        skyTime == SkyTimeOfDay.DUSK -> CloudArgbPalette(
            skyTop = 0xFF161A3E.toInt(),
            skyMid = 0xFF392964.toInt(),
            skyBot = 0xFF8C3E62.toInt(),
            cloudCore = 0xFF1E1A3E.toInt(),
            cloudMid = 0xFF6D4474.toInt(),
            cloudRim = 0xFFFDA4AF.toInt()
        )
        skyTime == SkyTimeOfDay.DAWN || skyTime == SkyTimeOfDay.GOLDEN_HOUR -> CloudArgbPalette(
            skyTop = 0xFF183A73.toInt(),
            skyMid = 0xFF5D4682.toInt(),
            skyBot = 0xFFDC7244.toInt(),
            cloudCore = 0xFF47355C.toInt(),
            cloudMid = 0xFFE09F7D.toInt(),
            cloudRim = 0xFFFFF1D6.toInt()
        )
        else -> CloudArgbPalette(
            skyTop = 0xFF0A4D9B.toInt(),
            skyMid = 0xFF1A73CF.toInt(),
            skyBot = 0xFF53A6EF.toInt(),
            cloudCore = 0xFF5D92CB.toInt(),
            cloudMid = 0xFFC8E2FA.toInt(),
            cloudRim = 0xFFFFFFFF.toInt()
        )
    }

    /**
     * Horizontally tileable domain-warped FBM volumetric cloud bitmap with 2-step directional
     * self-shadowing. Used by API <= 32 fallback, Battery Saver, and WidgetRenderEngine.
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

                val dLight = sampleTileableWarpedDensity(px + epsX, py + epsY, basePeriodX, basePeriodY, seedOffset)
                val dLightFar = sampleTileableWarpedDensity(px + epsX * 2f, py + epsY * 2f, basePeriodX, basePeriodY, seedOffset)
                val lightDelta = (d - dLight) * 0.72f + (d - dLightFar) * 0.28f
                val slopeLit = (lightDelta * 4.5f + 0.44f).coerceIn(0f, 1f)
                val rimBand = smoothStep(0.05f, 0.34f, mask) * (1f - smoothStep(0.54f, 0.94f, mask))
                val rimMix = (rimBand * 0.72f + lightDelta.coerceAtLeast(0f) * 2.3f).coerceIn(0f, 0.92f)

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

        drawWrappedParallaxLayer(
            tile = cloudTileFar,
            scrollPx = timeSec * 10f * wind - shiftX * 0.35f,
            yOffsetPx = (shiftY * 0.25f).roundToInt(),
            drawWidth = (w * 1.15f).roundToInt(),
            drawHeight = (h * 0.86f).roundToInt(),
            alpha = (0.46f * density).coerceIn(0f, 0.52f)
        )
        drawWrappedParallaxLayer(
            tile = cloudTileMain,
            scrollPx = timeSec * 22f * wind - shiftX * 0.72f,
            yOffsetPx = (h * 0.02f + shiftY * 0.45f).roundToInt(),
            drawWidth = w,
            drawHeight = (h * 0.96f).roundToInt(),
            alpha = (0.90f * density).coerceIn(0f, 0.92f)
        )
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

    fun subtleWispAlpha(timeSec: Float, phase: Float): Float =
        (0.08f + 0.05f * sin(timeSec * 0.45f + phase * PI.toFloat())).coerceIn(0.04f, 0.16f)

    fun Color.toArgbInt(): Int =
        ((alpha * 255f).roundToInt().coerceIn(0, 255) shl 24) or
            ((red * 255f).roundToInt().coerceIn(0, 255) shl 16) or
            ((green * 255f).roundToInt().coerceIn(0, 255) shl 8) or
            (blue * 255f).roundToInt().coerceIn(0, 255)
}
