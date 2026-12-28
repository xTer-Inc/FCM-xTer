package com.xter.fcmxter.ui.screens.weather

import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Zero-GC, fixed-pool physics engine for flagship weather foreground effects:
 * 1. Falling angled rain streaks colliding directly with hero temperature numeral (`19°`),
 *    condition text, and header bounds -> spawning outward micro-crown splash droplets
 *    with gravity and brief wet edge ripple glints.
 * 2. Refractive clinging & sliding water droplets on the foreground glass surface with
 *    subtle wobble, vanishing water trails, and droplet merging during rain/storm/fog/high humidity.
 * 3. Depth-layered swaying bokeh snowflakes, twinkling stars, and sun glints.
 */
@Stable
class RainPhysicsEngine(
    val particleCapacity: Int = 116,
    val splashCapacity: Int = 96,
    val rippleCapacity: Int = 28,
    val dropletCapacity: Int = 34
) {
    // Primary falling particles (rain / snow / stars / glints)
    val x = FloatArray(particleCapacity)
    val y = FloatArray(particleCapacity)
    val speed = FloatArray(particleCapacity)
    val size = FloatArray(particleCapacity)
    val phase = FloatArray(particleCapacity)
    val alpha = FloatArray(particleCapacity)
    val depth = FloatArray(particleCapacity) // 0.35 (far) .. 1.0 (near)

    // Micro-crown splash droplets (arcing outward with gravity on text collision)
    val spX = FloatArray(splashCapacity)
    val spY = FloatArray(splashCapacity)
    val spVx = FloatArray(splashCapacity)
    val spVy = FloatArray(splashCapacity)
    val spLife = FloatArray(splashCapacity) // 1.0 -> 0.0
    val spRadius = FloatArray(splashCapacity)
    private var splashCursor = 0

    // Brief wet ripple glints along impacted text/header top edges
    val rpX = FloatArray(rippleCapacity)
    val rpY = FloatArray(rippleCapacity)
    val rpLife = FloatArray(rippleCapacity)
    private var rippleCursor = 0

    // Condensation & sliding water droplets on glass overlay (normalized 0..1)
    val drX = FloatArray(dropletCapacity)
    val drY = FloatArray(dropletCapacity)
    val drR = FloatArray(dropletCapacity) // logical px radius (2.2..6.8)
    val drVy = FloatArray(dropletCapacity) // > 0 when actively sliding
    val drWobblePhase = FloatArray(dropletCapacity)
    val drWaitSec = FloatArray(dropletCapacity)
    val drTrailLen = FloatArray(dropletCapacity) // normalized trail length left behind
    val drTrailX = FloatArray(dropletCapacity) // tail X anchor
    val drActive = BooleanArray(dropletCapacity)

    private var frameRng = 0x2F6E2B1

    init {
        for (i in 0 until particleCapacity) {
            x[i] = nextUnit()
            y[i] = nextUnit()
            depth[i] = 0.35f + (i % 7) * 0.108f
            speed[i] = 0.34f + depth[i] * 0.72f
            size[i] = 1.2f + depth[i] * 2.4f
            phase[i] = nextUnit() * (2f * PI.toFloat())
            alpha[i] = 0.30f + depth[i] * 0.48f
        }
        for (i in 0 until dropletCapacity) {
            drX[i] = 0.04f + nextUnit() * 0.92f
            drY[i] = 0.05f + nextUnit() * 0.88f
            drR[i] = 2.0f + nextUnit() * 3.8f
            drVy[i] = 0f
            drWobblePhase[i] = nextUnit() * (2f * PI.toFloat())
            drWaitSec[i] = 0.6f + nextUnit() * 6.5f
            drTrailLen[i] = 0f
            drTrailX[i] = drX[i]
            drActive[i] = true
        }
    }

    private fun nextUnit(): Float {
        frameRng = frameRng * 1664525 + 1013904223
        return ((frameRng ushr 8) and 0x00FFFFFF) / 16777216f
    }

    private fun spawnCrownSplash(hitX: Float, hitY: Float, count: Int) {
        val safeCount = count.coerceIn(3, 6)
        for (k in 0 until safeCount) {
            val idx = splashCursor
            splashCursor = (splashCursor + 1) % splashCapacity
            val spread = (k.toFloat() / (safeCount - 1).coerceAtLeast(1)) * 2f - 1f // -1..1
            spX[idx] = hitX
            spY[idx] = hitY
            spVx[idx] = spread * (0.045f + nextUnit() * 0.055f)
            spVy[idx] = -(0.14f + nextUnit() * 0.14f) * (1f - 0.25f * kotlin.math.abs(spread))
            spLife[idx] = 1f
            spRadius[idx] = 1.2f + nextUnit() * 1.4f
        }
        val rIdx = rippleCursor
        rippleCursor = (rippleCursor + 1) % rippleCapacity
        rpX[rIdx] = hitX
        rpY[rIdx] = hitY
        rpLife[rIdx] = 1f
    }

    /**
     * Advances all particles, performs rain-to-text surface collision detection in normalized card space,
     * steps crown splash gravity arcs, and updates clinging/sliding/merging glass droplets.
     */
    fun step(
        dtSec: Float,
        activeCount: Int,
        windSpeedKmh: Double,
        isRain: Boolean,
        isStorm: Boolean,
        isSnow: Boolean,
        showGlassDroplets: Boolean,
        surfaceWidth: Float,
        surfaceHeight: Float,
        heroTempBounds: Rect?,
        conditionBounds: Rect?,
        headerBounds: Rect?
    ) {
        val dt = dtSec.coerceIn(0f, 0.05f)
        if (dt <= 0f) return
        val count = activeCount.coerceIn(0, particleCapacity)
        val windFactor = (windSpeedKmh.toFloat() / 32f).coerceIn(0.08f, 1.55f)

        val safeW = surfaceWidth.coerceAtLeast(1f)
        val safeH = surfaceHeight.coerceAtLeast(1f)

        // Normalize collision shelves (top strip of hero temp, condition line, and header)
        val tempL = if (heroTempBounds != null && heroTempBounds.width > 4f) heroTempBounds.left / safeW else -1f
        val tempR = if (heroTempBounds != null && heroTempBounds.width > 4f) heroTempBounds.right / safeW else -1f
        val tempTopY = if (heroTempBounds != null && heroTempBounds.height > 4f) (heroTempBounds.top + heroTempBounds.height * 0.14f) / safeH else -1f

        val condL = if (conditionBounds != null && conditionBounds.width > 4f) conditionBounds.left / safeW else -1f
        val condR = if (conditionBounds != null && conditionBounds.width > 4f) conditionBounds.right / safeW else -1f
        val condTopY = if (conditionBounds != null && conditionBounds.height > 4f) conditionBounds.top / safeH else -1f

        val hdrL = if (headerBounds != null && headerBounds.width > 4f) headerBounds.left / safeW else -1f
        val hdrR = if (headerBounds != null && headerBounds.width > 4f) headerBounds.right / safeW else -1f
        val hdrTopY = if (headerBounds != null && headerBounds.height > 4f) headerBounds.top / safeH else -1f

        for (i in 0 until count) {
            if (isRain || isStorm) {
                val prevY = y[i]
                val vy = speed[i] * (if (isStorm) 2.25f else 1.58f) * (0.85f + windFactor * 0.25f)
                val vx = vy * (0.14f + windFactor * 0.18f)
                val nextY = prevY + vy * dt
                var nextX = (x[i] + vx * dt) % 1f
                if (nextX < 0f) nextX += 1f

                var collided = false
                // Priority 1: Giant hero temperature numeral (e.g. "19°")
                if (tempTopY in 0.15f..0.95f && nextX in tempL..tempR && prevY <= tempTopY && nextY >= tempTopY) {
                    if (depth[i] >= 0.45f) {
                        val splashDrops = if (isStorm) 5 else 3 + (i % 3)
                        spawnCrownSplash(nextX, tempTopY, splashDrops)
                        collided = true
                    }
                } else if (hdrTopY in 0.02f..0.45f && nextX in hdrL..hdrR && prevY <= hdrTopY && nextY >= hdrTopY) {
                    if (i % 2 == 0) {
                        spawnCrownSplash(nextX, hdrTopY, 3)
                        collided = true
                    }
                } else if (condTopY in 0.35f..0.98f && nextX in condL..condR && prevY <= condTopY && nextY >= condTopY) {
                    if (i % 3 == 0) {
                        spawnCrownSplash(nextX, condTopY, 3)
                        collided = true
                    }
                }

                if (collided || nextY >= 0.96f) {
                    if (!collided && i % 4 == 0) {
                        spawnCrownSplash(nextX, 0.95f, 3)
                    }
                    y[i] = -0.06f - nextUnit() * 0.12f
                    x[i] = nextUnit()
                } else {
                    x[i] = nextX
                    y[i] = nextY
                }
            } else if (isSnow) {
                val vy = speed[i] * (0.16f + depth[i] * 0.12f)
                y[i] = (y[i] + vy * dt) % 1f
                val sway = sin(phase[i] + y[i] * 2f * PI.toFloat()) * 0.035f * depth[i]
                x[i] = (x[i] + (sway + windFactor * 0.035f) * dt) % 1f
                if (x[i] < 0f) x[i] += 1f
            } else {
                x[i] = (x[i] + speed[i] * 0.014f * dt) % 1f
                y[i] = (y[i] + cos(phase[i] + x[i] * 6.28f) * 0.010f * dt + 1f) % 1f
            }
        }

        // Step micro-crown splash droplets with gravity
        for (i in 0 until splashCapacity) {
            val l = spLife[i]
            if (l > 0f) {
                spX[i] += spVx[i] * dt
                spY[i] += spVy[i] * dt
                spVy[i] += 0.95f * dt // gravity arc
                spLife[i] = (l - dt * 3.1f).coerceAtLeast(0f)
            }
        }

        // Step wet edge ripples
        for (i in 0 until rippleCapacity) {
            val l = rpLife[i]
            if (l > 0f) {
                rpLife[i] = (l - dt * 2.6f).coerceAtLeast(0f)
            }
        }

        // Step condensation & sliding water droplets on glass overlay
        if (showGlassDroplets) {
            stepGlassDroplets(dt, isStorm, isRain, safeW, safeH)
        }
    }

    private fun stepGlassDroplets(
        dt: Float,
        isStorm: Boolean,
        isRain: Boolean,
        surfaceW: Float,
        surfaceH: Float
    ) {
        val activeDroplets = if (isStorm) dropletCapacity else if (isRain) 24 else 14
        val slideFreq = if (isStorm) 1.55f else if (isRain) 1.0f else 0.45f

        for (i in 0 until activeDroplets) {
            if (!drActive[i]) {
                drActive[i] = true
                drX[i] = 0.05f + nextUnit() * 0.90f
                drY[i] = 0.04f + nextUnit() * 0.36f
                drR[i] = 1.9f + nextUnit() * 2.4f
                drVy[i] = 0f
                drTrailLen[i] = 0f
                drWaitSec[i] = 1.4f + nextUnit() * 5.0f
                continue
            }

            if (drVy[i] <= 0.001f) {
                drWaitSec[i] -= dt * slideFreq
                drTrailLen[i] = (drTrailLen[i] - dt * 0.14f).coerceAtLeast(0f)
                // Gently grow clinging droplets over time from condensation / rain mist
                if (isRain || isStorm) {
                    drR[i] = (drR[i] + dt * 0.12f).coerceAtMost(6.6f)
                }
                if (drWaitSec[i] <= 0f && drR[i] >= 3.2f) {
                    drVy[i] = 0.055f + (drR[i] - 3.0f) * 0.022f
                    drTrailX[i] = drX[i]
                }
            } else {
                // Slide downward with subtle organic wobble
                val wobble = sin(drY[i] * 26f + drWobblePhase[i]) * 0.018f
                drX[i] = (drX[i] + wobble * dt).coerceIn(0.03f, 0.97f)
                val prevY = drY[i]
                drY[i] += drVy[i] * dt
                drTrailLen[i] = (drTrailLen[i] + (drY[i] - prevY) * 0.85f).coerceAtMost(0.28f)
                drVy[i] = (drVy[i] + dt * 0.028f).coerceAtMost(0.26f)

                // Check merging with smaller droplets in path
                for (j in 0 until activeDroplets) {
                    if (j == i || !drActive[j] || drR[j] > drR[i] * 1.15f) continue
                    val dxPx = (drX[i] - drX[j]) * surfaceW
                    val dyPx = (drY[i] - drY[j]) * surfaceH
                    val dist = hypot(dxPx, dyPx)
                    if (dist < (drR[i] + drR[j]) * 1.15f) {
                        val area = drR[i] * drR[i] + drR[j] * drR[j] * 0.65f
                        drR[i] = kotlin.math.sqrt(area).coerceAtMost(7.6f)
                        drVy[i] = (drVy[i] + 0.032f).coerceAtMost(0.30f)
                        // Respawn merged droplet higher up as fresh condensation
                        drX[j] = 0.05f + nextUnit() * 0.90f
                        drY[j] = 0.04f + nextUnit() * 0.42f
                        drR[j] = 1.9f + nextUnit() * 2.0f
                        drVy[j] = 0f
                        drTrailLen[j] = 0f
                        drWaitSec[j] = 1.8f + nextUnit() * 5.5f
                    }
                }

                // Exit bottom -> respawn near top edge
                if (drY[i] > 1.06f) {
                    drX[i] = 0.05f + nextUnit() * 0.90f
                    drY[i] = 0.03f + nextUnit() * 0.25f
                    drR[i] = 2.0f + nextUnit() * 2.6f
                    drVy[i] = 0f
                    drTrailLen[i] = 0f
                    drWaitSec[i] = 1.2f + nextUnit() * 4.8f
                }
            }
        }
    }

    /**
     * Draws angled foreground rain streaks, micro-crown splashes, and wet edge ripple glints.
     */
    fun DrawScope.drawRainAndSplashes(
        activeCount: Int,
        heavy: Boolean,
        slantPx: Float,
        shiftX: Float,
        shiftY: Float
    ) {
        val count = activeCount.coerceIn(0, particleCapacity)
        val w = size.width
        val h = size.height

        for (i in 0 until count) {
            val d = depth[i]
            val streakLen = (if (heavy) 32f else 20f) * (0.65f + d * 0.65f)
            val strokeW = (if (heavy) 2.1f else 1.45f) * (0.65f + d * 0.55f)
            val px = x[i] * w + shiftX * d
            val py = y[i] * h + shiftY * d
            val start = Offset(px, py)
            val end = Offset(px - slantPx * d, py + streakLen)
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0xFFE0F2FE).copy(alpha = (if (heavy) 0.58f else 0.42f) * d)
                    ),
                    start = start,
                    end = end
                ),
                start = start,
                end = end,
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
        }

        // Micro-crown arcing splash droplets bouncing off `19°`, header, or condition bounds
        for (i in 0 until splashCapacity) {
            val l = spLife[i]
            if (l <= 0f) continue
            val cx = spX[i] * w
            val cy = spY[i] * h
            drawCircle(
                color = Color(0xFFF0F9FF).copy(alpha = (0.76f * l).coerceIn(0f, 1f)),
                radius = spRadius[i] * (0.55f + 0.45f * l),
                center = Offset(cx, cy)
            )
        }

        // Brief wet ripple glints hugging impacted text top edges
        for (i in 0 until rippleCapacity) {
            val l = rpLife[i]
            if (l <= 0f) continue
            val rw = 9f + (1f - l) * 18f
            val rx = rpX[i] * w
            val ry = rpY[i] * h
            drawOval(
                color = Color(0xFFFFFFFF).copy(alpha = 0.42f * l),
                topLeft = Offset(rx - rw / 2f, ry - 2.2f),
                size = Size(rw, 4.4f),
                style = Stroke(width = 1.2f)
            )
        }
    }

    /**
     * Draws refractive condensation & sliding water droplets clinging to the foreground glass surface.
     * Completely touch-transparent (drawn inside a passive Canvas with zero pointer modifiers).
     */
    fun DrawScope.drawGlassDroplets(isStorm: Boolean, isRain: Boolean) {
        val w = size.width
        val h = size.height
        val count = if (isStorm) dropletCapacity else if (isRain) 24 else 14

        for (i in 0 until count) {
            if (!drActive[i]) continue
            val cx = drX[i] * w
            val cy = drY[i] * h
            val r = drR[i].dp.toPx() * 0.46f

            // Thin vanishing water trail behind sliding droplets
            if (drTrailLen[i] > 0.008f) {
                val tailTop = (drY[i] - drTrailLen[i]).coerceAtLeast(0f) * h
                drawLine(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.24f)),
                        startY = tailTop,
                        endY = cy - r * 0.4f
                    ),
                    start = Offset((drX[i] * 0.65f + drTrailX[i] * 0.35f) * w, tailTop),
                    end = Offset(cx, cy - r * 0.35f),
                    strokeWidth = (r * 0.42f).coerceAtLeast(1.2f),
                    cap = StrokeCap.Round
                )
            }

            // Soft bottom-right dark refraction shadow crescent
            drawCircle(
                color = Color(0xFF0F172A).copy(alpha = 0.24f),
                radius = r * 1.06f,
                center = Offset(cx + r * 0.20f, cy + r * 0.26f)
            )

            // Translucent glass body
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f),
                        Color(0xFFBAE6FD).copy(alpha = 0.22f),
                        Color.White.copy(alpha = 0.38f)
                    ),
                    center = Offset(cx - r * 0.25f, cy - r * 0.25f),
                    radius = r * 1.15f
                ),
                radius = r,
                center = Offset(cx, cy)
            )

            // Delicate lower rim highlight (caustic bounce)
            drawArc(
                color = Color.White.copy(alpha = 0.45f),
                startAngle = 15f,
                sweepAngle = 115f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.85f, cy - r * 0.85f),
                size = Size(r * 1.7f, r * 1.7f),
                style = Stroke(width = (r * 0.18f).coerceAtLeast(0.8f), cap = StrokeCap.Round)
            )

            // Crisp top-left specular pinpoint highlight
            drawCircle(
                color = Color.White.copy(alpha = 0.88f),
                radius = (r * 0.26f).coerceAtLeast(0.8f),
                center = Offset(cx - r * 0.34f, cy - r * 0.34f)
            )
        }
    }

    /**
     * Multi-depth soft bokeh snowflakes swaying gently with wind.
     */
    fun DrawScope.drawBokehSnow(
        activeCount: Int,
        shiftX: Float,
        shiftY: Float
    ) {
        val count = activeCount.coerceIn(0, particleCapacity)
        val w = size.width
        val h = size.height
        for (i in 0 until count) {
            val d = depth[i]
            val r = this@RainPhysicsEngine.size[i] * (0.75f + d * 0.95f)
            val c = Offset(x[i] * w + shiftX * d, y[i] * h + shiftY * d)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.88f * d),
                        Color.White.copy(alpha = 0.32f * d),
                        Color.Transparent
                    ),
                    center = c,
                    radius = r * 1.5f
                ),
                radius = r * 1.5f,
                center = c
            )
        }
    }

    /**
     * Multi-branch forked lightning bolt synced with atmospheric sky flash intensity.
     */
    fun DrawScope.drawForkedLightning(timeSec: Float): Float {
        val cycle = timeSec % 4.8f
        val flash = when {
            cycle in 3.82f..3.96f -> 1f - ((cycle - 3.82f) / 0.14f) * 0.35f
            cycle in 4.02f..4.12f -> 0.55f * (1f - (cycle - 4.02f) / 0.10f)
            else -> 0f
        }
        if (cycle !in 3.82f..3.96f) return flash

        val w = size.width
        val h = size.height
        val x0 = w * 0.62f

        val mainBolt = Path().apply {
            moveTo(x0, 0f)
            lineTo(x0 - 16f, h * 0.22f)
            lineTo(x0 + 10f, h * 0.34f)
            lineTo(x0 - 22f, h * 0.54f)
            lineTo(x0 + 4f, h * 0.66f)
            lineTo(x0 - 26f, h * 0.88f)
        }
        val branchA = Path().apply {
            moveTo(x0 + 10f, h * 0.34f)
            lineTo(x0 + 36f, h * 0.46f)
            lineTo(x0 + 50f, h * 0.62f)
        }
        val branchB = Path().apply {
            moveTo(x0 - 22f, h * 0.54f)
            lineTo(x0 - 48f, h * 0.68f)
            lineTo(x0 - 58f, h * 0.80f)
        }

        val glowCol = Color(0xFF93C5FD).copy(alpha = 0.55f * flash)
        val coreCol = Color(0xFFFFFFFF).copy(alpha = 0.96f * flash)

        drawPath(mainBolt, glowCol, style = Stroke(width = 7.5f, cap = StrokeCap.Round))
        drawPath(branchA, glowCol, style = Stroke(width = 4.5f, cap = StrokeCap.Round))
        drawPath(branchB, glowCol, style = Stroke(width = 4.0f, cap = StrokeCap.Round))

        drawPath(mainBolt, Color(0xFFFEF08A).copy(alpha = 0.78f * flash), style = Stroke(width = 3.2f, cap = StrokeCap.Round))
        drawPath(mainBolt, coreCol, style = Stroke(width = 1.8f, cap = StrokeCap.Round))
        drawPath(branchA, coreCol, style = Stroke(width = 1.3f, cap = StrokeCap.Round))
        drawPath(branchB, coreCol, style = Stroke(width = 1.1f, cap = StrokeCap.Round))
        return flash
    }
}
