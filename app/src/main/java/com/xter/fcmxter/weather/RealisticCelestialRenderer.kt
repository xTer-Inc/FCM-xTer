package com.xter.fcmxter.weather

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin photorealistic procedural renderer for Moon phases (with lunar maria,
 * crater relief, spherical 3D terminator penumbra, earthshine, and limb darkening)
 * and dynamic Sun / Solar Eclipse corona states.
 * Shared across both Jetpack Compose UI and home-screen RemoteViews widgets.
 */
object RealisticCelestialRenderer {

    private val moonBitmapCache = ConcurrentHashMap<String, Bitmap>()
    private val sunBitmapCache = ConcurrentHashMap<String, Bitmap>()

    private data class MareFeature(
        val cx: Float,
        val cy: Float,
        val rx: Float,
        val ry: Float,
        val depth: Float,
        val angleRad: Float
    )

    private data class CraterFeature(
        val cx: Float,
        val cy: Float,
        val radius: Float,
        val brightRays: Boolean = false
    )

    // Stylized realistic near-side lunar maria coordinates in [-1, 1] disc space
    private val LUNAR_MARIA = listOf(
        MareFeature(-0.36f, -0.10f, 0.34f, 0.44f, 0.42f, -0.2f), // Oceanus Procellarum
        MareFeature(-0.18f, -0.34f, 0.28f, 0.25f, 0.46f, 0.1f),  // Mare Imbrium
        MareFeature(0.14f, -0.28f, 0.20f, 0.19f, 0.43f, -0.1f),  // Mare Serenitatis
        MareFeature(0.28f, -0.02f, 0.23f, 0.20f, 0.45f, 0.25f),  // Mare Tranquillitatis
        MareFeature(0.56f, -0.22f, 0.13f, 0.11f, 0.44f, 0.15f),  // Mare Crisium
        MareFeature(0.46f, 0.14f, 0.17f, 0.20f, 0.40f, -0.15f),  // Mare Fecunditatis
        MareFeature(0.24f, 0.24f, 0.14f, 0.14f, 0.38f, 0.0f),    // Mare Nectaris
        MareFeature(-0.16f, 0.28f, 0.21f, 0.17f, 0.36f, 0.2f),   // Mare Nubium
        MareFeature(-0.42f, 0.28f, 0.14f, 0.13f, 0.37f, 0.0f),   // Mare Humorum
        MareFeature(-0.04f, -0.58f, 0.34f, 0.09f, 0.32f, 0.0f)   // Mare Frigoris
    )

    // Prominent lunar craters for realistic relief and ejecta rays
    private val LUNAR_CRATERS = listOf(
        CraterFeature(-0.12f, 0.64f, 0.085f, brightRays = true),  // Tycho (bright ray system)
        CraterFeature(-0.24f, -0.08f, 0.075f, brightRays = true), // Copernicus
        CraterFeature(-0.44f, -0.04f, 0.055f, brightRays = true), // Kepler
        CraterFeature(-0.14f, -0.52f, 0.052f),                    // Plato
        CraterFeature(-0.56f, -0.32f, 0.045f, brightRays = true), // Aristarchus
        CraterFeature(0.06f, 0.44f, 0.065f),                      // Clavius / Walter region
        CraterFeature(0.32f, 0.48f, 0.058f),                      // Southern highlands craters
        CraterFeature(-0.02f, 0.14f, 0.048f),                     // Ptolemaeus
        CraterFeature(0.18f, -0.50f, 0.045f),                     // Aristoteles
        CraterFeature(0.48f, -0.44f, 0.048f),                     // Geminus
        CraterFeature(-0.34f, 0.50f, 0.050f),                     // Schickard
        CraterFeature(0.50f, 0.42f, 0.052f)                       // Petavius
    )

    fun renderMoonBitmap(
        info: MoonPhaseInfo,
        sizePx: Int = 160,
        includeHalo: Boolean = true
    ): Bitmap {
        val safeSize = sizePx.coerceIn(48, 320)
        val key = "${safeSize}_${info.lunarDay}_${info.illuminationPercent}_$includeHalo"
        moonBitmapCache[key]?.let { if (!it.isRecycled) return it }

        val bmp = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = safeSize / 2f
        val cy = safeSize / 2f
        val discRadius = if (includeHalo) safeSize * 0.365f else safeSize * 0.47f

        if (includeHalo) {
            val haloAlpha = (38 + (info.illuminationPercent * 0.55f)).roundToInt().coerceIn(32, 96)
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx, cy, discRadius * 1.48f,
                    intArrayOf(
                        Color.argb(haloAlpha, 219, 234, 254),
                        Color.argb(haloAlpha / 3, 148, 163, 184),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0.55f, 0.80f, 1.0f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(cx, cy, discRadius * 1.48f, haloPaint)
        }

        // Sun direction vector from synodic phase [0..1)
        // p=0: New Moon (sun behind -> z=-1); p=0.25: First Quarter (right lit -> x=+1);
        // p=0.5: Full Moon (front lit -> z=+1); p=0.75: Last Quarter (left lit -> x=-1)
        val phaseAngle = 2.0 * PI * info.lunarAgeNormalized
        val sunX = sin(phaseAngle).toFloat()
        val sunY = -0.10f
        val sunZ = -cos(phaseAngle).toFloat()
        val sunLen = sqrt(sunX * sunX + sunY * sunY + sunZ * sunZ).coerceAtLeast(0.001f)
        val sx = sunX / sunLen
        val sy = sunY / sunLen
        val sz = sunZ / sunLen

        val pixels = IntArray(safeSize * safeSize)
        bmp.getPixels(pixels, 0, safeSize, 0, 0, safeSize, safeSize)

        val invR = 1f / discRadius
        val pixelAa = (1.35f * invR).coerceAtMost(0.06f)

        for (py in 0 until safeSize) {
            val ny = (py - cy) * invR
            val ny2 = ny * ny
            if (ny2 > 1.05f) continue

            for (px in 0 until safeSize) {
                val nx = (px - cx) * invR
                val r2 = nx * nx + ny2
                if (r2 > 1.0f + pixelAa * 2f) continue

                val r = sqrt(r2)
                val edgeAlpha = if (r <= 1f - pixelAa) {
                    1f
                } else {
                    smoothStep(1f + pixelAa, 1f - pixelAa, r)
                }
                if (edgeAlpha <= 0.005f) continue

                val nz = sqrt((1f - r2).coerceAtLeast(0f))

                // 1. Base highland regolith albedo + multi-frequency procedural grain
                val n1 = valueNoise(nx * 4.5f + 1.3f, ny * 4.5f - 0.7f)
                val n2 = valueNoise(nx * 11.0f - 2.4f, ny * 11.0f + 3.1f)
                val n3 = valueNoise(nx * 24.0f + 5.1f, ny * 24.0f - 1.9f)
                val fbm = n1 * 0.52f + n2 * 0.32f + n3 * 0.16f

                var albedo = 0.76f + (fbm - 0.5f) * 0.20f
                var slopeX = (n2 - 0.5f) * 0.16f
                var slopeY = (n3 - 0.5f) * 0.16f

                // 2. Dark basalt Maria patches with organic wavy boundaries
                val warpX = (n1 - 0.5f) * 0.11f + (n2 - 0.5f) * 0.05f
                val warpY = (n2 - 0.5f) * 0.11f - (n1 - 0.5f) * 0.05f
                val wx = nx + warpX
                val wy = ny + warpY

                var mareShade = 0f
                for (m in LUNAR_MARIA) {
                    val dx = wx - m.cx
                    val dy = wy - m.cy
                    val cosA = cos(m.angleRad)
                    val sinA = sin(m.angleRad)
                    val rx = (dx * cosA - dy * sinA) / m.rx
                    val ry = (dx * sinA + dy * cosA) / m.ry
                    val d2 = rx * rx + ry * ry
                    if (d2 < 1.35f) {
                        val influence = smoothStep(1.25f, 0.22f, d2) * m.depth
                        mareShade = max(mareShade, influence)
                    }
                }
                albedo -= mareShade * (0.72f + 0.28f * n2)

                // 3. Impact craters with bright rim highlights, shadowed bowls, and ray systems
                for (c in LUNAR_CRATERS) {
                    val dx = nx - c.cx
                    val dy = ny - c.cy
                    val dist = sqrt(dx * dx + dy * dy)
                    if (dist < c.radius * 1.4f) {
                        val u = dist / c.radius
                        if (u < 0.78f) {
                            // Bowl interior
                            albedo -= 0.06f * (1f - u / 0.78f)
                            val invDist = if (dist > 0.0001f) 1f / dist else 0f
                            slopeX -= (dx * invDist) * 0.22f * u
                            slopeY -= (dy * invDist) * 0.22f * u
                        } else if (u < 1.15f) {
                            // Raised bright rim
                            val rim = 1f - kotlin.math.abs(u - 0.94f) / 0.21f
                            albedo += 0.11f * rim.coerceAtLeast(0f)
                        }
                    } else if (c.brightRays && dist < 0.58f) {
                        // Subtle bright ejecta rays radiating outward
                        val angle = kotlin.math.atan2(dy, dx)
                        val rayPattern = 0.5f + 0.5f * sin(angle * 7f + c.cx * 10f) * cos(angle * 11f)
                        val fade = (1f - dist / 0.58f).pow(1.8f)
                        albedo += 0.10f * rayPattern * fade
                    }
                }

                albedo = albedo.coerceIn(0.24f, 0.97f)

                // 4. Perturbed 3D surface normal for crater & ridge relief near terminator
                val pnx = nx + slopeX * 0.45f
                val pny = ny + slopeY * 0.45f
                val pnz = nz
                val normLen = sqrt(pnx * pnx + pny * pny + pnz * pnz).coerceAtLeast(0.001f)
                val dotLight = (pnx * sx + pny * sy + pnz * sz) / normLen

                // Soft penumbra shading across the spherical terminator + lunar Lommel-Seeliger feel
                val terminator = smoothStep(-0.15f, 0.26f, dotLight)
                val directShading = (0.58f + 0.42f * dotLight.coerceIn(0f, 1f)) * terminator
                val limbDarkening = (0.72f + 0.28f * nz.pow(0.45f))

                // Subtle cool blue-silver Earthshine on unlit side so dark hemisphere stays legible
                val earthshine = 0.145f * (1f - terminator * 0.85f) * (0.75f + 0.25f * nz)

                val litIntensity = (directShading * limbDarkening).coerceIn(0f, 1.05f)
                val totalRed = albedo * (litIntensity * 0.985f + earthshine * 0.78f)
                val totalGreen = albedo * (litIntensity * 0.978f + earthshine * 0.84f)
                val totalBlue = albedo * (litIntensity * 0.955f + earthshine * 1.05f)

                val finalR = (totalRed * 248f).roundToInt().coerceIn(0, 255)
                val finalG = (totalGreen * 246f).roundToInt().coerceIn(0, 255)
                val finalB = (totalBlue * 240f).roundToInt().coerceIn(0, 255)

                val idx = py * safeSize + px
                val bgPixel = pixels[idx]
                val outAlpha = (edgeAlpha * 255f).roundToInt().coerceIn(0, 255)
                pixels[idx] = compositeOverPixel(bgPixel, Color.argb(outAlpha, finalR, finalG, finalB))
            }
        }

        bmp.setPixels(pixels, 0, safeSize, 0, 0, safeSize, safeSize)
        if (moonBitmapCache.size > 48) moonBitmapCache.clear()
        moonBitmapCache[key] = bmp
        return bmp
    }

    /**
     * Render a realistic glowing Sun bitmap with layered solar corona and optional Solar Eclipse disc overlap.
     */
    fun renderSunBitmap(
        sizePx: Int = 140,
        eclipseFraction: Float = 0f
    ): Bitmap {
        val safeSize = sizePx.coerceIn(48, 300)
        val clampedEclipse = eclipseFraction.coerceIn(0f, 1f)
        val key = "${safeSize}_${(clampedEclipse * 100).roundToInt()}"
        sunBitmapCache[key]?.let { if (!it.isRecycled) return it }

        val bmp = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = safeSize / 2f
        val cy = safeSize / 2f
        val sunR = safeSize * 0.29f

        // Multi-layer solar corona halo
        val coronaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, sunR * 1.72f,
                intArrayOf(
                    Color.argb(210, 254, 240, 138),
                    Color.argb(115, 251, 146, 60),
                    Color.argb(28, 245, 158, 11),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0.45f, 0.68f, 0.88f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, sunR * 1.72f, coronaPaint)

        // Realistic limb-darkened photosphere
        val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - sunR * 0.12f, cy - sunR * 0.12f, sunR,
                intArrayOf(
                    Color.parseColor("#FFFBEB"),
                    Color.parseColor("#FEF08A"),
                    Color.parseColor("#FBBF24"),
                    Color.parseColor("#EA580C")
                ),
                floatArrayOf(0.0f, 0.45f, 0.82f, 1.0f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, sunR, discPaint)

        // Overlapping dark Moon silhouette + blazing corona rim during a Solar Eclipse
        if (clampedEclipse > 0.05f) {
            val offsetDist = sunR * (1.75f * (1f - clampedEclipse))
            val moonCx = cx + offsetDist * 0.82f
            val moonCy = cy - offsetDist * 0.35f
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0B0F1A")
            }
            canvas.drawCircle(moonCx, moonCy, sunR * 0.97f, shadowPaint)

            // Vivid diamond-ring / chromosphere glow on eclipse limb
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (safeSize * 0.025f).coerceAtLeast(1.8f)
                color = Color.argb(215, 254, 240, 138)
            }
            canvas.drawCircle(cx, cy, sunR * 1.01f, ringPaint)

            // Subtle clear-sky inner feather so widget background blends cleanly
            val clearFeather = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_OVER)
                shader = RadialGradient(
                    moonCx - sunR * 0.65f, moonCy + sunR * 0.35f, sunR * 0.32f,
                    intArrayOf(Color.argb(220, 255, 251, 235), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            if (clampedEclipse > 0.72f) {
                canvas.drawCircle(moonCx - sunR * 0.65f, moonCy + sunR * 0.35f, sunR * 0.32f, clearFeather)
            }
        }

        if (sunBitmapCache.size > 24) sunBitmapCache.clear()
        sunBitmapCache[key] = bmp
        return bmp
    }

    private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
        val span = edge1 - edge0
        if (kotlin.math.abs(span) < 1e-6f) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / span).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun valueNoise(x: Float, y: Float): Float {
        val xi = kotlin.math.floor(x).toInt()
        val yi = kotlin.math.floor(y).toInt()
        val xf = x - xi
        val yf = y - yi
        val u = xf * xf * (3f - 2f * xf)
        val v = yf * yf * (3f - 2f * yf)

        val a = hash2(xi, yi)
        val b = hash2(xi + 1, yi)
        val c = hash2(xi, yi + 1)
        val d = hash2(xi + 1, yi + 1)

        return (a * (1f - u) + b * u) * (1f - v) + (c * (1f - u) + d * u) * v
    }

    private fun hash2(ix: Int, iy: Int): Float {
        var n = ix * 374761393 + iy * 668265263
        n = (n xor (n shr 13)) * 1274126177
        n = n xor (n shr 16)
        return ((n and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat())
    }

    private fun compositeOverPixel(dst: Int, src: Int): Int {
        val sa = Color.alpha(src) / 255f
        val da = Color.alpha(dst) / 255f
        val outA = sa + da * (1f - sa)
        if (outA <= 0.001f) return Color.TRANSPARENT
        val r = ((Color.red(src) * sa + Color.red(dst) * da * (1f - sa)) / outA).roundToInt().coerceIn(0, 255)
        val g = ((Color.green(src) * sa + Color.green(dst) * da * (1f - sa)) / outA).roundToInt().coerceIn(0, 255)
        val b = ((Color.blue(src) * sa + Color.blue(dst) * da * (1f - sa)) / outA).roundToInt().coerceIn(0, 255)
        return Color.argb((outA * 255f).roundToInt().coerceIn(0, 255), r, g, b)
    }
}
