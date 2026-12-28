package com.xter.fcmxter.ui.screens.weather

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.xter.fcmxter.weather.SkyTimeOfDay
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Cinema-grade procedural volumetric cloud engine:
 * - Android 13+ (API 33+): 5-octave FBM AGSL RuntimeShader with 3 wind-scaled parallax depth layers,
 *   directional lighting (sunlit silver-white rims, warm golden/coral under-lighting, moonlit indigo,
 *   dark charcoal storm anvils), atmospheric horizon scattering, lightning flash illumination,
 *   and triangular anti-banding dither.
 * - Fallback (API <= 32 / Battery Saver / unsupported GPUs): silky multi-lobed volumetric clouds
 *   with soft radial alpha falloffs and subtle dither grain.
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
        uniform float4 uCloudLitColor;
        uniform float4 uCloudShadowColor;
        uniform float4 uRimGlowColor;
        uniform float uCloudDensity;
        uniform float uIsNight;
        uniform float uIsStorm;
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

        // 5-octave rotated FBM for billowy, non-grid iOS Weather style clouds
        float fbm5(float2 p) {
            float v = 0.0;
            float amp = 0.52;
            float freq = 1.0;
            for (int i = 0; i < 5; i++) {
                v += amp * valueNoise(p * freq);
                float2 q = float2(p.x * 0.80 - p.y * 0.60, p.x * 0.60 + p.y * 0.80);
                p = q + float2(19.3, 41.7);
                freq *= 2.04;
                amp *= 0.49;
            }
            return v;
        }

        float fbm4(float2 p) {
            float v = 0.0;
            float amp = 0.52;
            float freq = 1.0;
            for (int i = 0; i < 4; i++) {
                v += amp * valueNoise(p * freq);
                float2 q = float2(p.x * 0.80 - p.y * 0.60, p.x * 0.60 + p.y * 0.80);
                p = q + float2(13.7, 29.1);
                freq *= 2.06;
                amp *= 0.50;
            }
            return v;
        }

        half4 main(float2 fragCoord) {
            float2 res = max(uResolution, float2(1.0, 1.0));
            float2 uv = fragCoord / res;
            float aspect = res.x / res.y;

            // Smooth 3-stop atmospheric sky gradient
            float3 sky = uv.y < 0.52
                ? mix(uTopColor.rgb, uMidColor.rgb, uv.y / 0.52)
                : mix(uMidColor.rgb, uBotColor.rgb, (uv.y - 0.52) / 0.48);

            // Directional solar/lunar scattering & corona glow
            float2 sunUv = uCelestialPos + uParallax * 0.032;
            float2 cDelta = (uv - sunUv) * float2(aspect, 1.0);
            float cDist = length(cDelta);
            float corona = exp(-cDist * (uIsNight > 0.5 ? 4.4 : 2.35));
            float wideScatter = exp(-cDist * 1.15) * (uIsNight > 0.5 ? 0.14 : 0.24);
            sky += uRimGlowColor.rgb * (corona * (uIsNight > 0.5 ? 0.34 : 0.48) + wideScatter);

            // Atmospheric lightning illumination across storm sky
            if (uFlash > 0.01) {
                sky = mix(sky, float3(0.86, 0.93, 1.0), clamp(uFlash * 0.52, 0.0, 0.52));
            }

            if (uCloudDensity > 0.02) {
                float wind = clamp(uWindSpeed, 0.03, 0.42);
                float2 lightDir = normalize(float2(sunUv.x - 0.5, sunUv.y - 0.12) + float2(0.001, -0.45));
                float threshold = mix(0.64, 0.28, clamp(uCloudDensity, 0.0, 1.0));

                // Layer 1 (Far high-altitude cirrus/stratus depth layer)
                float2 uvFar = float2(
                    uv.x * aspect * 1.15 - uTime * (wind * 0.16) + uParallax.x * 0.022,
                    uv.y * 2.15 + uParallax.y * 0.014
                );
                float nFar = fbm4(uvFar + float2(3.4, 1.9));
                float farMask = smoothstep(threshold + 0.04, 0.92, nFar) * smoothstep(1.05, 0.10, uv.y);
                float3 farCol = mix(uCloudShadowColor.rgb, uCloudLitColor.rgb, smoothstep(0.35, 0.85, nFar));
                sky = mix(sky, farCol, farMask * clamp(uCloudDensity * 0.46, 0.0, 0.48));

                // Layer 2 (Mid billowy cumulus deck with directional top/under lighting)
                float2 uvMid = float2(
                    uv.x * aspect * 1.55 - uTime * (wind * 0.32) + uParallax.x * 0.052,
                    uv.y * 2.75 + uParallax.y * 0.030
                );
                float nMid = fbm5(uvMid + float2(8.1, 4.7));
                float nMidLit = fbm4(uvMid + float2(8.1, 4.7) + lightDir * 0.14);
                float midMask = smoothstep(threshold, threshold + 0.36, nMid);
                // Fade softly toward bottom so lower text stays ultra crisp
                midMask *= smoothstep(1.04, 0.16, uv.y);
                float selfLight = clamp((nMid - nMidLit) * 2.6 + 0.52, 0.0, 1.0);
                // Silver-white or coral sunlit rim glow near cloud edges facing celestial body
                float edgeRim = smoothstep(0.08, 0.42, midMask) * (1.0 - smoothstep(0.55, 0.95, midMask));
                float rimBoost = exp(-cDist * 1.8) * edgeRim * (uIsStorm > 0.5 ? 0.25 : 0.65);
                float3 midCol = mix(uCloudShadowColor.rgb, uCloudLitColor.rgb, selfLight);
                midCol += uRimGlowColor.rgb * rimBoost * (uIsNight > 0.5 ? 0.38 : 0.55);
                if (uFlash > 0.01) {
                    midCol += float3(0.55, 0.72, 1.0) * uFlash * (0.28 + edgeRim * 0.65);
                }
                sky = mix(sky, midCol, midMask * clamp(uCloudDensity * 0.72, 0.0, 0.76));

                // Layer 3 (Near atmospheric cloud wisps for rich depth)
                float2 uvNear = float2(
                    uv.x * aspect * 2.10 - uTime * (wind * 0.56) + uParallax.x * 0.095,
                    uv.y * 3.15 + uParallax.y * 0.048
                );
                float nNear = fbm4(uvNear + float2(14.6, 7.2));
                float nearMask = smoothstep(threshold + 0.08, threshold + 0.44, nNear);
                nearMask *= smoothstep(0.95, 0.25, uv.y) * smoothstep(-0.05, 0.48, uv.y);
                float3 nearCol = mix(uCloudShadowColor.rgb, uCloudLitColor.rgb, smoothstep(0.32, 0.88, nNear) * 0.88);
                sky = mix(sky, nearCol, nearMask * clamp(uCloudDensity * 0.34, 0.0, 0.38));
            }

            // Soft horizon depth veil + subtle legibility gradient near lower edge for crisp white typography
            float horizonHaze = smoothstep(0.54, 1.0, uv.y);
            sky = mix(sky, mix(uBotColor.rgb, float3(0.06, 0.10, 0.18), 0.28), horizonHaze * 0.36);

            // Triangular anti-banding dither (eliminates 8-bit gradient stripes)
            float dither = (hash21(fragCoord + fract(uTime) * 13.7) + hash21(fragCoord * 1.37 - fract(uTime) * 7.1) - 1.0) * (1.2 / 255.0);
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
            topColor: Color,
            midColor: Color,
            botColor: Color,
            cloudLitColor: Color,
            cloudShadowColor: Color,
            rimGlowColor: Color,
            cloudDensity: Float,
            isNight: Boolean,
            isStorm: Boolean,
            flashIntensity: Float,
            celestialX: Float,
            celestialY: Float
        ): ShaderBrush? {
            val shader = runtimeShader ?: return null
            return runCatching {
                val windFactor = (windSpeedKmh.toFloat() / 42f).coerceIn(0.05f, 0.40f)
                shader.setFloatUniform("uResolution", width.coerceAtLeast(1f), height.coerceAtLeast(1f))
                shader.setFloatUniform("uTime", timeSec)
                shader.setFloatUniform("uWindSpeed", windFactor)
                shader.setFloatUniform("uParallax", parallaxX, parallaxY)
                shader.setFloatUniform("uTopColor", topColor.red, topColor.green, topColor.blue, 1f)
                shader.setFloatUniform("uMidColor", midColor.red, midColor.green, midColor.blue, 1f)
                shader.setFloatUniform("uBotColor", botColor.red, botColor.green, botColor.blue, 1f)
                shader.setFloatUniform("uCloudLitColor", cloudLitColor.red, cloudLitColor.green, cloudLitColor.blue, 1f)
                shader.setFloatUniform("uCloudShadowColor", cloudShadowColor.red, cloudShadowColor.green, cloudShadowColor.blue, 1f)
                shader.setFloatUniform("uRimGlowColor", rimGlowColor.red, rimGlowColor.green, rimGlowColor.blue, 1f)
                shader.setFloatUniform("uCloudDensity", cloudDensity.coerceIn(0f, 1f))
                shader.setFloatUniform("uIsNight", if (isNight) 1f else 0f)
                shader.setFloatUniform("uIsStorm", if (isStorm) 1f else 0f)
                shader.setFloatUniform("uFlash", flashIntensity.coerceIn(0f, 1f))
                shader.setFloatUniform("uCelestialPos", celestialX, celestialY)
                ShaderBrush(shader)
            }.getOrNull()
        }
    }

    /**
     * Directional cloud lighting palette matching iOS Weather across time of day and storm states.
     */
    data class CloudPalette(
        val lit: Color,
        val shadow: Color,
        val rimGlow: Color
    )

    fun resolveCloudPalette(
        skyTime: SkyTimeOfDay,
        isStorm: Boolean,
        isRain: Boolean
    ): CloudPalette = when {
        isStorm -> CloudPalette(
            lit = Color(0xFF64748B),
            shadow = Color(0xFF1E293B),
            rimGlow = Color(0xFF93C5FD)
        )
        isRain && skyTime != SkyTimeOfDay.NIGHT -> CloudPalette(
            lit = Color(0xFFCBD5E1),
            shadow = Color(0xFF334155),
            rimGlow = Color(0xFFBAE6FD)
        )
        skyTime == SkyTimeOfDay.NIGHT -> CloudPalette(
            lit = Color(0xFF94A3B8),
            shadow = Color(0xFF1E293B),
            rimGlow = Color(0xFF93C5FD)
        )
        skyTime == SkyTimeOfDay.DUSK -> CloudPalette(
            lit = Color(0xFFFDA4AF),
            shadow = Color(0xFF312E81),
            rimGlow = Color(0xFFFB923C)
        )
        skyTime == SkyTimeOfDay.DAWN || skyTime == SkyTimeOfDay.GOLDEN_HOUR -> CloudPalette(
            lit = Color(0xFFFFEDD5),
            shadow = Color(0xFF7C2D12),
            rimGlow = Color(0xFFFDE047)
        )
        else -> CloudPalette(
            lit = Color(0xFFFFFFFF),
            shadow = Color(0xFF93C5FD),
            rimGlow = Color(0xFFFEF08A)
        )
    }

    /**
     * Fast CPU 4-octave FBM noise helper shared by offscreen Widget compositor for seamless parity
     * with the AGSL sky shader (zero banding, silky billowy edges).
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

    /**
     * Multi-lobed soft volumetric fallback cloud renderer for Android 12 or lower / Battery Saver.
     * Uses 3 parallax depth planes scaled by windSpeedKmh and directional rim/shadow coloring.
     */
    fun DrawScope.drawFallbackVolumetricClouds(
        timeSec: Float,
        windSpeedKmh: Double,
        palette: CloudPalette,
        density: Float,
        shiftX: Float,
        shiftY: Float
    ) {
        if (density <= 0.02f) return
        val windScale = (windSpeedKmh.toFloat() / 20f).coerceIn(0.35f, 2.2f)
        val w = size.width
        val h = size.height
        val minDim = size.minDimension

        // 3 distinct parallax depth layers (0 = far, 1 = mid, 2 = near)
        for (layer in 0 until 3) {
            val layerSpeed = (0.009f + layer * 0.011f) * windScale
            val parallaxMul = 0.35f + layer * 0.35f
            val baseAlpha = (when (layer) {
                0 -> 0.24f
                1 -> 0.36f
                else -> 0.22f
            }) * density
            val bankCount = if (layer == 1) 4 else 3
            for (b in 0 until bankCount) {
                val wrap = ((b * (1.38f / bankCount) + timeSec * layerSpeed + layer * 0.19f) % 1.48f) - 0.24f
                val cx = wrap * w + shiftX * parallaxMul
                val cy = h * (0.14f + layer * 0.13f + (b % 2) * 0.09f) +
                    sin(timeSec * 0.22f + b * 1.4f + layer) * 3.5f +
                    shiftY * parallaxMul
                val scale = minDim * (0.30f + layer * 0.08f + (b % 2) * 0.07f)

                val lobes = arrayOf(
                    Triple(-0.56f, 0.12f, 0.64f),
                    Triple(-0.28f, -0.10f, 0.84f),
                    Triple(0.02f, -0.18f, 0.96f),
                    Triple(0.30f, -0.06f, 0.82f),
                    Triple(0.56f, 0.13f, 0.62f),
                    Triple(0.00f, 0.18f, 0.92f)
                )
                for ((ox, oy, rMul) in lobes) {
                    val c = Offset(cx + ox * scale, cy + oy * scale)
                    val rad = scale * rMul * 0.66f
                    val col = if (oy > 0.08f) palette.shadow else palette.lit
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                col.copy(alpha = baseAlpha),
                                col.copy(alpha = baseAlpha * 0.42f),
                                Color.Transparent
                            ),
                            center = c,
                            radius = rad
                        ),
                        radius = rad,
                        center = c
                    )
                }
            }
        }
    }

    fun isAgslSupported(): Boolean = Build.VERSION.SDK_INT >= 33
}
