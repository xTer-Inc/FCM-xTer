package com.xter.fcmxter.ui.screens.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xter.fcmxter.weather.MoonPhaseInfo
import com.xter.fcmxter.weather.SkyTimeOfDay
import com.xter.fcmxter.weather.SunStatus
import com.xter.fcmxter.weather.WeatherData
import com.xter.fcmxter.weather.WeatherRepository
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class ParticleSeed(
    val x: Float,
    val y: Float,
    val speed: Float,
    val size: Float,
    val phase: Float
)

/**
 * 3-Layer Xiaomi-Weather-Style 3D Hero Card:
 * 1. Back Layer: Dynamic day/night sky gradient + twinkling stars + real Moon Phase / glowing Sun & volumetric rays.
 * 2. Middle Layer: Location header + giant bold temperature ("19°C") partially occluding the Sun/Moon behind it.
 * 3. Front Layer: Raindrops, splash ripples, storm streaks, snowflakes, and close-up mist drifting OVER the text (zero touch blocking).
 */
@Composable
fun WeatherHero3DCard(
    locationLabel: String,
    updatedLabel: String,
    weather: WeatherData?,
    sunStatus: SunStatus,
    moonPhase: MoonPhaseInfo,
    enable3DEffects: Boolean,
    modifier: Modifier = Modifier
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_START
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(enable3DEffects, isResumed) {
        if (!enable3DEffects || !isResumed) return@LaunchedEffect
        var startNanos = -1L
        while (true) {
            withFrameNanos { nanos ->
                if (startNanos < 0L) startNanos = nanos
                timeSec = ((nanos - startNanos) / 1_000_000_000.0).toFloat()
            }
        }
    }

    val weatherCode = weather?.weatherCode ?: 1
    val skyColors = remember(sunStatus.skyTime, weatherCode) {
        resolveSkyGradient(sunStatus.skyTime, weatherCode)
    }
    val seeds = remember {
        List(44) { idx ->
            ParticleSeed(
                x = ((idx * 73 % 100) / 100f),
                y = ((idx * 37 % 100) / 100f),
                speed = 0.25f + (idx % 7) * 0.14f,
                size = 1.5f + (idx % 4) * 1.1f,
                phase = idx * 0.9f
            )
        }
    }

    val isRain = weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82)
    val isStorm = weatherCode in listOf(95, 96, 99)
    val isSnow = weatherCode in listOf(71, 73, 75, 77, 85, 86)
    val isFog = weatherCode in listOf(45, 48)
    val isCloudy = weatherCode in listOf(1, 2, 3)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(216.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(skyColors))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(26.dp))
    ) {
        // LAYER 1: Back atmospheric sky, stars, Sun/rays or real Moon Phase, distant clouds
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = if (enable3DEffects) timeSec else 0f
            val isNight = sunStatus.skyTime == SkyTimeOfDay.NIGHT || sunStatus.skyTime == SkyTimeOfDay.DUSK

            // Ambient lightning atmospheric illumination pulse during thunderstorm
            if (isStorm && enable3DEffects) {
                val cycle = t % 4.6f
                if (cycle in 3.85f..4.02f || cycle in 4.08f..4.16f) {
                    drawRect(Color.White.copy(alpha = 0.22f))
                }
            }

            if (isNight) {
                drawStars(t, seeds)
                drawShootingStar(t)
                drawMoonOrb(
                    center = Offset(size.width * 0.78f, size.height * 0.34f),
                    radius = size.minDimension * 0.16f,
                    moonPhase = moonPhase,
                    pulse = t
                )
            } else {
                // Glowing Sun sitting BEHIND the giant temperature text for 3D depth!
                val sunCenter = Offset(
                    x = size.width * (0.26f + 0.18f * sunStatus.progress),
                    y = size.height * (0.44f - 0.12f * sin(sunStatus.progress * PI.toFloat()))
                )
                drawSunAndRays(sunCenter, size.minDimension * 0.22f, t)
                if (!isCloudy && !isRain && !isStorm) {
                    drawDustMotes(t, seeds)
                }
            }

            if (isCloudy || isRain || isStorm) {
                drawParallaxClouds(t, isStorm || isRain, alphaBoost = if (isStorm) 0.55f else 0.35f)
            }
            if (isFog) {
                drawMistBands(t, alpha = 0.24f)
            }
        }

        // LAYER 2: Middle Hero Content (Location, Giant Temperature partially occluding Sun/Moon, Hi/Lo)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = locationLabel,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = updatedLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = weather?.let { "${it.currentTempC.toInt()}°" } ?: "--°",
                        fontSize = 68.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        lineHeight = 68.sp
                    )
                    Text(
                        text = weather?.let {
                            val hi = it.daily.firstOrNull()?.tempMaxC?.toInt() ?: it.currentTempC.toInt()
                            val lo = it.daily.firstOrNull()?.tempMinC?.toInt() ?: it.currentTempC.toInt()
                            "${WeatherRepository.weatherConditionLabel(it.weatherCode)}  •  Cao ${hi}° / Thấp ${lo}°"
                        } ?: "Đang đồng bộ Open-Meteo…",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.90f)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (weather != null) {
                        Text(
                            text = "Cảm giác ${weather.apparentTempC.toInt()}°C",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Text(
                            text = if (sunStatus.isDaytime) sunStatus.phaseLabel else "${moonPhase.illuminationPercent}% sáng",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBAE6FD)
                        )
                    }
                }
            }
        }

        // LAYER 3: Front Foreground Weather Particles (drifting OVER the giant temperature text)
        if (enable3DEffects && (isRain || isStorm || isSnow || isFog)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when {
                    isStorm -> {
                        drawForegroundRain(timeSec, seeds, heavy = true)
                        drawLightningBolt(timeSec)
                    }
                    isRain -> drawForegroundRain(timeSec, seeds, heavy = false)
                    isSnow -> drawSnowflakes(timeSec, seeds)
                    isFog -> drawMistBands(timeSec * 1.4f, alpha = 0.16f)
                }
            }
        }
    }
}

@Composable
fun SunArcIndicator(
    sunStatus: SunStatus,
    modifier: Modifier = Modifier
) {
    val colors = rememberWeatherColors()
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            val padX = 24.dp.toPx()
            val arcW = size.width - padX * 2f
            val baseY = size.height - 10.dp.toPx()
            val arcH = size.height - 20.dp.toPx()

            // Horizon line
            drawLine(
                color = colors.divider,
                start = Offset(padX - 8f, baseY),
                end = Offset(size.width - padX + 8f, baseY),
                strokeWidth = 2f
            )

            // Full track arc
            drawArc(
                color = colors.sliderInactive,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(padX, baseY - arcH),
                size = Size(arcW, arcH * 2f),
                style = Stroke(width = 4f, cap = StrokeCap.Round)
            )

            // Active sun progress arc
            if (sunStatus.isDaytime || sunStatus.progress > 0f) {
                drawArc(
                    color = Color(0xFFFBBF24),
                    startAngle = 180f,
                    sweepAngle = 180f * sunStatus.progress,
                    useCenter = false,
                    topLeft = Offset(padX, baseY - arcH),
                    size = Size(arcW, arcH * 2f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }

            // Sun dot along arc
            val angle = PI * (1.0 - sunStatus.progress)
            val sunX = padX + arcW / 2f + (arcW / 2f) * cos(angle).toFloat()
            val sunY = baseY - arcH * sin(angle).toFloat()
            if (sunStatus.isDaytime) {
                drawCircle(Color(0x55FBBF24), radius = 14.dp.toPx(), center = Offset(sunX, sunY))
                drawCircle(Color(0xFFFDE047), radius = 6.5.dp.toPx(), center = Offset(sunX, sunY))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Mọc ${sunStatus.sunriseText}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText
            )
            Text(
                text = sunStatus.phaseLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.accent
            )
            Text(
                text = "Lặn ${sunStatus.sunsetText}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText
            )
        }
    }
}

@Composable
fun MoonPhaseCanvas(
    info: MoonPhaseInfo,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(46.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = size.minDimension * 0.42f
        drawMoonOrb(Offset(cx, cy), r, info, pulse = 0f)
    }
}

private fun resolveSkyGradient(skyTime: SkyTimeOfDay, weatherCode: Int): List<Color> {
    val stormy = weatherCode in listOf(95, 96, 99)
    val rainy = weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82)
    if (stormy) return listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF334155))
    if (rainy && skyTime != SkyTimeOfDay.NIGHT) return listOf(Color(0xFF1E3A5F), Color(0xFF334155), Color(0xFF475569))
    return when (skyTime) {
        SkyTimeOfDay.DAWN -> listOf(Color(0xFF1E3A8A), Color(0xFF9333EA), Color(0xFFFB923C))
        SkyTimeOfDay.MORNING -> listOf(Color(0xFF0369A1), Color(0xFF0EA5E9), Color(0xFF38BDF8))
        SkyTimeOfDay.NOON -> listOf(Color(0xFF0284C7), Color(0xFF2563EB), Color(0xFF38BDF8))
        SkyTimeOfDay.GOLDEN_HOUR -> listOf(Color(0xFF1E3A8A), Color(0xFF7C3AED), Color(0xFFEA580C))
        SkyTimeOfDay.DUSK -> listOf(Color(0xFF0F172A), Color(0xFF312E81), Color(0xFF6D28D9))
        SkyTimeOfDay.NIGHT -> listOf(Color(0xFF090B1A), Color(0xFF141835), Color(0xFF1E2952))
    }
}

private fun DrawScope.drawSunAndRays(center: Offset, radius: Float, t: Float) {
    val pulse = 1f + 0.05f * sin(t * 1.6f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0x88FDE047), Color(0x33F59E0B), Color.Transparent),
            center = center,
            radius = radius * 3.1f * pulse
        ),
        radius = radius * 3.1f * pulse,
        center = center
    )
    // Volumetric rotating light rays
    val rayCount = 8
    for (i in 0 until rayCount) {
        val angle = (t * 0.14f) + (i * (2f * PI.toFloat() / rayCount))
        val end = Offset(
            center.x + cos(angle) * radius * 2.5f,
            center.y + sin(angle) * radius * 2.5f
        )
        drawLine(
            color = Color(0x33FEF08A),
            start = center,
            end = end,
            strokeWidth = 6f,
            cap = StrokeCap.Round
        )
    }
    drawCircle(color = Color(0xFFFDE047), radius = radius, center = center)
    drawCircle(color = Color(0xFFFFFBEB), radius = radius * 0.65f, center = center)
}

private fun DrawScope.drawMoonOrb(center: Offset, radius: Float, moonPhase: MoonPhaseInfo, pulse: Float) {
    val glowAlpha = 0.24f + 0.05f * sin(pulse * 1.2f)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White.copy(alpha = glowAlpha), Color.Transparent),
            center = center,
            radius = radius * 2.4f
        ),
        radius = radius * 2.4f,
        center = center
    )
    // Dark side
    drawCircle(Color(0xAA1E293B), radius = radius, center = center)
    // Lit crescent/full disc path
    val p = moonPhase.lunarAgeNormalized
    val termX = (cos(2.0 * PI * p) * radius).toFloat()
    val steps = 28
    val path = Path()
    if (p <= 0.5f) {
        for (i in 0..steps) {
            val y = center.y - radius + (2f * radius * i / steps)
            val ny = ((y - center.y) / radius).coerceIn(-1f, 1f)
            val x = center.x + radius * sqrt((1f - ny * ny).coerceAtLeast(0f))
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        for (i in steps downTo 0) {
            val y = center.y - radius + (2f * radius * i / steps)
            val ny = ((y - center.y) / radius).coerceIn(-1f, 1f)
            val x = center.x + termX * sqrt((1f - ny * ny).coerceAtLeast(0f))
            path.lineTo(x, y)
        }
    } else {
        for (i in 0..steps) {
            val y = center.y - radius + (2f * radius * i / steps)
            val ny = ((y - center.y) / radius).coerceIn(-1f, 1f)
            val x = center.x - radius * sqrt((1f - ny * ny).coerceAtLeast(0f))
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        for (i in steps downTo 0) {
            val y = center.y - radius + (2f * radius * i / steps)
            val ny = ((y - center.y) / radius).coerceIn(-1f, 1f)
            val x = center.x - termX * sqrt((1f - ny * ny).coerceAtLeast(0f))
            path.lineTo(x, y)
        }
    }
    path.close()
    drawPath(path, Color(0xFFF8FAFC))
}

private fun DrawScope.drawStars(t: Float, seeds: List<ParticleSeed>) {
    seeds.take(26).forEach { s ->
        val twinkle = (0.35f + 0.65f * ((sin(t * 2.1f + s.phase) + 1f) * 0.5f))
        drawCircle(
            color = Color.White.copy(alpha = twinkle * 0.85f),
            radius = s.size * 0.7f,
            center = Offset(s.x * size.width, s.y * size.height * 0.68f)
        )
    }
}

private fun DrawScope.drawShootingStar(t: Float) {
    val cycle = t % 9f
    if (cycle in 1.2f..1.75f) {
        val p = (cycle - 1.2f) / 0.55f
        val start = Offset(size.width * (0.15f + p * 0.55f), size.height * (0.10f + p * 0.25f))
        val end = Offset(start.x - 42f, start.y - 18f)
        drawLine(
            brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f * (1f - p)), Color.Transparent), start, end),
            start = start,
            end = end,
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawDustMotes(t: Float, seeds: List<ParticleSeed>) {
    seeds.take(14).forEach { s ->
        val x = ((s.x + t * 0.015f * s.speed) % 1f) * size.width
        val y = (s.y * 0.8f + 0.06f * sin(t * 0.8f + s.phase)) * size.height
        drawCircle(Color.White.copy(alpha = 0.24f), radius = s.size * 0.9f, center = Offset(x, y))
    }
}

private fun DrawScope.drawParallaxClouds(t: Float, dark: Boolean, alphaBoost: Float) {
    val base = if (dark) Color(0xFF94A3B8) else Color(0xFFFFFFFF)
    for (i in 0 until 4) {
        val speed = 0.018f + i * 0.008f
        val cx = (((i * 0.31f + t * speed) % 1.35f) - 0.18f) * size.width
        val cy = size.height * (0.20f + (i % 2) * 0.16f)
        val w = size.width * (0.28f + (i % 3) * 0.06f)
        val h = size.height * 0.18f
        drawOval(
            color = base.copy(alpha = alphaBoost * (0.55f + (i % 2) * 0.2f)),
            topLeft = Offset(cx - w / 2f, cy - h / 2f),
            size = Size(w, h)
        )
    }
}

private fun DrawScope.drawMistBands(t: Float, alpha: Float) {
    for (i in 0 until 4) {
        val y = size.height * (0.25f + i * 0.2f) + sin(t * 0.5f + i) * 10f
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = alpha), Color.Transparent)
            ),
            topLeft = Offset(0f, y),
            size = Size(size.width, 28f)
        )
    }
}

private fun DrawScope.drawForegroundRain(t: Float, seeds: List<ParticleSeed>, heavy: Boolean) {
    val count = if (heavy) seeds.size else (seeds.size * 0.72f).toInt()
    val speedMult = if (heavy) 1.75f else 1.25f
    val streakLen = if (heavy) 34f else 22f
    for (i in 0 until count) {
        val s = seeds[i]
        val prog = (s.y + t * s.speed * speedMult) % 1f
        val x = ((s.x + prog * 0.12f) % 1f) * size.width
        val y = prog * size.height
        drawLine(
            color = Color(0xFFBAE6FD).copy(alpha = if (heavy) 0.52f else 0.38f),
            start = Offset(x, y),
            end = Offset(x - 6f, y + streakLen),
            strokeWidth = if (heavy) 2.2f else 1.6f,
            cap = StrokeCap.Round
        )
        // Micro splash ripple near bottom border
        if (y > size.height * 0.90f && i % 4 == 0) {
            drawOval(
                color = Color.White.copy(alpha = 0.26f),
                topLeft = Offset(x - 8f, size.height - 8f),
                size = Size(16f, 4f),
                style = Stroke(width = 1.2f)
            )
        }
    }
}

private fun DrawScope.drawLightningBolt(t: Float) {
    val cycle = t % 4.6f
    if (cycle !in 3.85f..4.02f) return
    val path = Path().apply {
        val x0 = size.width * 0.64f
        moveTo(x0, 0f)
        lineTo(x0 - 18f, size.height * 0.28f)
        lineTo(x0 + 8f, size.height * 0.36f)
        lineTo(x0 - 24f, size.height * 0.72f)
    }
    drawPath(path, Color(0xFFFEF08A).copy(alpha = 0.92f), style = Stroke(width = 4.5f, cap = StrokeCap.Round))
    drawPath(path, Color.White, style = Stroke(width = 2f, cap = StrokeCap.Round))
}

private fun DrawScope.drawSnowflakes(t: Float, seeds: List<ParticleSeed>) {
    seeds.forEach { s ->
        val prog = (s.y + t * s.speed * 0.26f) % 1f
        val x = (s.x * size.width) + sin(t * 1.4f + s.phase) * 14f
        val y = prog * size.height
        drawCircle(
            color = Color.White.copy(alpha = 0.80f),
            radius = s.size * 1.15f,
            center = Offset(x, y)
        )
    }
}
