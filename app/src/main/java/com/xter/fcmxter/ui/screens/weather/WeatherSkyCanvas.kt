package com.xter.fcmxter.ui.screens.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xter.fcmxter.weather.MoonArcStatus
import com.xter.fcmxter.weather.MoonPhaseInfo
import com.xter.fcmxter.weather.RealisticCelestialRenderer
import com.xter.fcmxter.weather.SkyTimeOfDay
import com.xter.fcmxter.weather.SunStatus
import com.xter.fcmxter.weather.WeatherData
import com.xter.fcmxter.weather.WeatherRepository
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class ParticleSeed(
    val x: Float,
    val y: Float,
    val speed: Float,
    val size: Float,
    val phase: Float
)

/**
 * Cinema-grade 3-Layer Xiaomi-Weather-Style 3D Hero Card:
 * 1. Back Layer: Dynamic day/night sky gradient + twinkling stars / shooting star + photorealistic
 *    textured Moon (via RealisticCelestialRenderer) or glowing Sun/Eclipse corona + drifting volumetric cloud banks.
 * 2. Middle Layer: Location header + sleek light-weight glass-gradient temperature numeral ("19°")
 *    that naturally occludes part of the Sun/Moon halo behind it for 3D depth.
 * 3. Front Layer (touch-transparent): Angled rain streaks, splash ripples, drifting fog wisps,
 *    and snowflakes passing directly OVER the temperature numeral and card header.
 */
@Composable
fun WeatherHero3DCard(
    locationLabel: String,
    updatedLabel: String,
    weather: WeatherData?,
    sunStatus: SunStatus,
    moonPhase: MoonPhaseInfo,
    enable3DEffects: Boolean,
    solarEclipseProgress: Float = 0f,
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
        List(52) { idx ->
            ParticleSeed(
                x = ((idx * 73 % 100) / 100f),
                y = ((idx * 37 % 100) / 100f),
                speed = 0.25f + (idx % 7) * 0.14f,
                size = 1.5f + (idx % 4) * 1.05f,
                phase = idx * 0.87f
            )
        }
    }

    val moonBitmap = remember(moonPhase.lunarDay, moonPhase.illuminationPercent) {
        RealisticCelestialRenderer.renderMoonBitmap(moonPhase, sizePx = 180, includeHalo = true).asImageBitmap()
    }
    val sunBitmap = remember(solarEclipseProgress) {
        RealisticCelestialRenderer.renderSunBitmap(sizePx = 180, eclipseFraction = solarEclipseProgress).asImageBitmap()
    }

    val isRain = weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82)
    val isStorm = weatherCode in listOf(95, 96, 99)
    val isSnow = weatherCode in listOf(71, 73, 75, 77, 85, 86)
    val isFog = weatherCode in listOf(45, 48)
    val isCloudy = weatherCode in listOf(1, 2, 3)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(232.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(skyColors))
            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(28.dp))
    ) {
        // LAYER 1: Back atmospheric sky, stars, photorealistic Moon / Sun+Corona, volumetric clouds
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = if (enable3DEffects) timeSec else 0f
            val isNight = sunStatus.skyTime == SkyTimeOfDay.NIGHT || sunStatus.skyTime == SkyTimeOfDay.DUSK

            // Subtle ambient sky depth glow
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (isNight) Color(0x2860A5FA) else Color(0x38FEF08A),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.28f, size.height * 0.56f),
                    radius = size.width * 0.65f
                )
            )

            // Ambient lightning atmospheric flash during thunderstorm
            if (isStorm && enable3DEffects) {
                val cycle = t % 4.6f
                if (cycle in 3.85f..4.02f || cycle in 4.08f..4.16f) {
                    drawRect(Color.White.copy(alpha = 0.24f))
                }
            }

            if (isNight) {
                drawStars(t, seeds)
                drawShootingStar(t)
                // Photorealistic Moon nestled slightly right-upper behind secondary info
                val moonDiameter = (size.minDimension * 0.42f).roundToInt()
                val moonCx = size.width * 0.77f
                val moonCy = size.height * 0.36f + sin(t * 0.35f) * 3f
                drawImage(
                    image = moonBitmap,
                    dstOffset = IntOffset(
                        (moonCx - moonDiameter / 2f).roundToInt(),
                        (moonCy - moonDiameter / 2f).roundToInt()
                    ),
                    dstSize = IntSize(moonDiameter, moonDiameter)
                )
            } else {
                // Realistic Sun + rotating volumetric light rays positioned so giant temp numeral overlaps!
                val sunCx = size.width * (0.24f + 0.14f * sunStatus.progress)
                val sunCy = size.height * (0.50f - 0.10f * sin(sunStatus.progress * PI.toFloat()))
                drawSolarRays(Offset(sunCx, sunCy), size.minDimension * 0.36f, t, eclipse = solarEclipseProgress > 0.05f)
                val sunDiameter = (size.minDimension * 0.52f).roundToInt()
                drawImage(
                    image = sunBitmap,
                    dstOffset = IntOffset(
                        (sunCx - sunDiameter / 2f).roundToInt(),
                        (sunCy - sunDiameter / 2f).roundToInt()
                    ),
                    dstSize = IntSize(sunDiameter, sunDiameter)
                )
                if (!isCloudy && !isRain && !isStorm) {
                    drawDustMotes(t, seeds)
                }
            }

            // Layered far-depth volumetric clouds
            if (isCloudy || isRain || isStorm || !isNight) {
                drawVolumetricCloudBanks(
                    t = t,
                    dark = isStorm || isRain,
                    isNight = isNight,
                    density = when {
                        isStorm -> 1.0f
                        isRain -> 0.85f
                        weatherCode == 3 -> 0.78f
                        isCloudy -> 0.52f
                        else -> 0.25f
                    }
                )
            }
            if (isFog) {
                drawVolumetricMistWisps(t, alpha = 0.26f, speedMult = 0.7f)
            }
        }

        // LAYER 2: Middle Hero Content (Location, Sleek Modern Glass Temperature occluding Sun/Moon)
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
                    color = Color.White.copy(alpha = 0.82f)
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
                        style = TextStyle(
                            fontSize = 74.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-2).sp,
                            lineHeight = 74.sp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFFFFFFF),
                                    Color(0xFFF1F5F9).copy(alpha = 0.82f)
                                )
                            ),
                            shadow = Shadow(
                                color = Color(0x55000000),
                                offset = Offset(0f, 4f),
                                blurRadius = 14f
                            )
                        )
                    )
                    Text(
                        text = weather?.let {
                            val hi = it.daily.firstOrNull()?.tempMaxC?.toInt() ?: it.currentTempC.toInt()
                            val lo = it.daily.firstOrNull()?.tempMinC?.toInt() ?: it.currentTempC.toInt()
                            "${WeatherRepository.weatherConditionLabel(it.weatherCode)}  •  Cao ${hi}° / Thấp ${lo}°"
                        } ?: "Đang đồng bộ Open-Meteo…",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.92f)
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (weather != null) {
                        Text(
                            text = "Cảm giác ${weather.apparentTempC.toInt()}°C",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f)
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

        // LAYER 3: Front Foreground Atmospheric Particles (drifting directly OVER temperature text)
        if (enable3DEffects && (isRain || isStorm || isSnow || isFog || isCloudy)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                when {
                    isStorm -> {
                        drawForegroundRain(timeSec, seeds, heavy = true)
                        drawVolumetricMistWisps(timeSec, alpha = 0.14f, speedMult = 1.4f)
                        drawLightningBolt(timeSec)
                    }
                    isRain -> {
                        drawForegroundRain(timeSec, seeds, heavy = false)
                        drawVolumetricMistWisps(timeSec, alpha = 0.10f, speedMult = 1.2f)
                    }
                    isSnow -> drawSnowflakes(timeSec, seeds)
                    isFog -> drawVolumetricMistWisps(timeSec, alpha = 0.24f, speedMult = 1.35f)
                    isCloudy -> drawVolumetricMistWisps(timeSec, alpha = 0.08f, speedMult = 0.9f)
                }
            }
        }
    }
}

/**
 * Interactive real-time Celestial Arc:
 * - Daytime: glowing realistic Sun along golden Sunrise -> Sunset arc.
 * - Nighttime: realistic textured Moon along silver-blue Moonrise -> Moonset arc.
 */
@Composable
fun CelestialArcIndicator(
    sunStatus: SunStatus,
    moonArcStatus: MoonArcStatus,
    moonPhase: MoonPhaseInfo,
    solarEclipseProgress: Float = 0f,
    modifier: Modifier = Modifier
) {
    val colors = rememberWeatherColors()
    val showDayArc = sunStatus.isDaytime
    val progress = if (showDayArc) sunStatus.progress else moonArcStatus.progress
    val activeTrackColor = if (showDayArc) Color(0xFFFBBF24) else Color(0xFF7DD3FC)

    val moonBitmap = remember(moonPhase.lunarDay, moonPhase.illuminationPercent) {
        RealisticCelestialRenderer.renderMoonBitmap(moonPhase, sizePx = 88, includeHalo = true).asImageBitmap()
    }
    val sunBitmap = remember(solarEclipseProgress) {
        RealisticCelestialRenderer.renderSunBitmap(sizePx = 88, eclipseFraction = solarEclipseProgress).asImageBitmap()
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
        ) {
            val padX = 28.dp.toPx()
            val arcW = size.width - padX * 2f
            val baseY = size.height - 12.dp.toPx()
            val arcH = size.height - 26.dp.toPx()

            // Horizon line
            drawLine(
                color = colors.divider,
                start = Offset(padX - 10f, baseY),
                end = Offset(size.width - padX + 10f, baseY),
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
                style = Stroke(width = 4.5f, cap = StrokeCap.Round)
            )

            // Active celestial progress arc
            if (progress > 0f) {
                drawArc(
                    brush = Brush.horizontalGradient(
                        if (showDayArc) listOf(Color(0xFFF59E0B), Color(0xFFFDE047))
                        else listOf(Color(0xFF38BDF8), Color(0xFFE0F2FE))
                    ),
                    startAngle = 180f,
                    sweepAngle = 180f * progress,
                    useCenter = false,
                    topLeft = Offset(padX, baseY - arcH),
                    size = Size(arcW, arcH * 2f),
                    style = Stroke(width = 5.5f, cap = StrokeCap.Round)
                )
            }

            // Live Sun or realistic Moon bitmap positioned along the arc
            val angle = PI * (1.0 - progress)
            val bodyX = padX + arcW / 2f + (arcW / 2f) * cos(angle).toFloat()
            val bodyY = baseY - arcH * sin(angle).toFloat()
            val iconSizePx = 28.dp.toPx().roundToInt()

            if (showDayArc) {
                drawImage(
                    image = sunBitmap,
                    dstOffset = IntOffset(
                        (bodyX - iconSizePx / 2f).roundToInt(),
                        (bodyY - iconSizePx / 2f).roundToInt()
                    ),
                    dstSize = IntSize(iconSizePx, iconSizePx)
                )
            } else {
                drawCircle(
                    color = activeTrackColor.copy(alpha = 0.25f),
                    radius = iconSizePx * 0.52f,
                    center = Offset(bodyX, bodyY)
                )
                drawImage(
                    image = moonBitmap,
                    dstOffset = IntOffset(
                        (bodyX - iconSizePx / 2f).roundToInt(),
                        (bodyY - iconSizePx / 2f).roundToInt()
                    ),
                    dstSize = IntSize(iconSizePx, iconSizePx)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (showDayArc) "Mọc ${sunStatus.sunriseText}" else "Trăng mọc ${moonArcStatus.moonriseText}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText
            )
            Text(
                text = if (showDayArc) sunStatus.statusSummary else moonArcStatus.statusLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.accent
            )
            Text(
                text = if (showDayArc) "Lặn ${sunStatus.sunsetText}" else "Trăng lặn ${moonArcStatus.moonsetText}",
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
    val moonBitmap = remember(info.lunarDay, info.illuminationPercent) {
        RealisticCelestialRenderer.renderMoonBitmap(info, sizePx = 144, includeHalo = true).asImageBitmap()
    }
    Image(
        bitmap = moonBitmap,
        contentDescription = "${info.phaseNameVi} (${info.illuminationPercent}% sáng)",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(54.dp)
    )
}

private fun resolveSkyGradient(skyTime: SkyTimeOfDay, weatherCode: Int): List<Color> {
    val stormy = weatherCode in listOf(95, 96, 99)
    val rainy = weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82)
    if (stormy) return listOf(Color(0xFF0A0F1E), Color(0xFF1E293B), Color(0xFF334155))
    if (rainy && skyTime != SkyTimeOfDay.NIGHT) return listOf(Color(0xFF162C47), Color(0xFF28415C), Color(0xFF475569))
    return when (skyTime) {
        SkyTimeOfDay.DAWN -> listOf(Color(0xFF1E3A8A), Color(0xFF7E22CE), Color(0xFFFB923C))
        SkyTimeOfDay.MORNING -> listOf(Color(0xFF0369A1), Color(0xFF0EA5E9), Color(0xFF38BDF8))
        SkyTimeOfDay.NOON -> listOf(Color(0xFF0284C7), Color(0xFF1D4ED8), Color(0xFF38BDF8))
        SkyTimeOfDay.GOLDEN_HOUR -> listOf(Color(0xFF1E3A8A), Color(0xFF7C3AED), Color(0xFFEA580C))
        SkyTimeOfDay.DUSK -> listOf(Color(0xFF0F172A), Color(0xFF312E81), Color(0xFF6D28D9))
        SkyTimeOfDay.NIGHT -> listOf(Color(0xFF060919), Color(0xFF111836), Color(0xFF1E2952))
    }
}

private fun DrawScope.drawSolarRays(center: Offset, radius: Float, t: Float, eclipse: Boolean) {
    val pulse = 1f + 0.05f * sin(t * 1.5f)
    val rayColor = if (eclipse) Color(0x44FDE047) else Color(0x2EFEF08A)
    val rayCount = 10
    for (i in 0 until rayCount) {
        val angle = (t * 0.12f) + (i * (2f * PI.toFloat() / rayCount))
        val len = radius * (2.2f + 0.25f * sin(t * 1.1f + i)) * pulse
        val end = Offset(center.x + cos(angle) * len, center.y + sin(angle) * len)
        drawLine(
            brush = Brush.linearGradient(listOf(rayColor, Color.Transparent), center, end),
            start = center,
            end = end,
            strokeWidth = 9f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawStars(t: Float, seeds: List<ParticleSeed>) {
    seeds.take(30).forEach { s ->
        val twinkle = 0.30f + 0.70f * ((sin(t * 2.2f + s.phase) + 1f) * 0.5f)
        drawCircle(
            color = Color.White.copy(alpha = twinkle * 0.88f),
            radius = s.size * 0.65f,
            center = Offset(s.x * size.width, s.y * size.height * 0.68f)
        )
    }
}

private fun DrawScope.drawShootingStar(t: Float) {
    val cycle = t % 9f
    if (cycle in 1.2f..1.75f) {
        val p = (cycle - 1.2f) / 0.55f
        val start = Offset(size.width * (0.14f + p * 0.56f), size.height * (0.10f + p * 0.25f))
        val end = Offset(start.x - 46f, start.y - 20f)
        drawLine(
            brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.88f * (1f - p)), Color.Transparent), start, end),
            start = start,
            end = end,
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawDustMotes(t: Float, seeds: List<ParticleSeed>) {
    seeds.take(16).forEach { s ->
        val x = ((s.x + t * 0.015f * s.speed) % 1f) * size.width
        val y = (s.y * 0.82f + 0.06f * sin(t * 0.8f + s.phase)) * size.height
        drawCircle(Color.White.copy(alpha = 0.24f), radius = s.size * 0.85f, center = Offset(x, y))
    }
}

/**
 * Multi-layered soft volumetric cloud banks using overlapping soft radial gradients
 * with sunlit/moonlit tops and slate/indigo undersides.
 */
private fun DrawScope.drawVolumetricCloudBanks(
    t: Float,
    dark: Boolean,
    isNight: Boolean,
    density: Float
) {
    val topColor = when {
        dark && isNight -> Color(0xFF64748B)
        dark -> Color(0xFFCBD5E1)
        isNight -> Color(0xFF94A3B8)
        else -> Color(0xFFFFFFFF)
    }
    val shadowColor = when {
        dark -> Color(0xFF334155)
        isNight -> Color(0xFF475569)
        else -> Color(0xFFBAE6FD)
    }

    val bankCount = 4
    for (b in 0 until bankCount) {
        val speed = 0.012f + b * 0.006f
        val baseX = (((b * 0.34f + t * speed) % 1.45f) - 0.22f) * size.width
        val baseY = size.height * (0.16f + (b % 3) * 0.14f)
        val scale = size.minDimension * (0.34f + (b % 2) * 0.10f)
        val alpha = (0.34f + (b % 2) * 0.12f) * density

        val puffs = listOf(
            Triple(-0.48f, 0.10f, 0.72f),
            Triple(-0.18f, -0.14f, 0.96f),
            Triple(0.18f, -0.10f, 0.88f),
            Triple(0.46f, 0.12f, 0.68f),
            Triple(0.0f, 0.16f, 0.92f)
        )
        for ((ox, oy, rMul) in puffs) {
            val c = Offset(baseX + ox * scale, baseY + oy * scale)
            val rad = scale * rMul * 0.62f
            val col = if (oy > 0.11f) shadowColor else topColor
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        col.copy(alpha = alpha),
                        col.copy(alpha = alpha * 0.45f),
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

private fun DrawScope.drawVolumetricMistWisps(t: Float, alpha: Float, speedMult: Float) {
    for (i in 0 until 5) {
        val shift = ((t * 0.04f * speedMult + i * 0.22f) % 1.4f) - 0.2f
        val cx = shift * size.width
        val cy = size.height * (0.20f + i * 0.17f) + sin(t * 0.6f + i) * 8f
        val rx = size.width * 0.44f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = alpha),
                    Color.White.copy(alpha = alpha * 0.35f),
                    Color.Transparent
                ),
                center = Offset(cx, cy),
                radius = rx
            ),
            radius = rx,
            center = Offset(cx, cy)
        )
    }
}

private fun DrawScope.drawForegroundRain(t: Float, seeds: List<ParticleSeed>, heavy: Boolean) {
    val count = if (heavy) seeds.size else (seeds.size * 0.72f).toInt()
    val speedMult = if (heavy) 1.85f else 1.32f
    val streakLen = if (heavy) 38f else 24f
    for (i in 0 until count) {
        val s = seeds[i]
        val prog = (s.y + t * s.speed * speedMult) % 1f
        val x = ((s.x + prog * 0.14f) % 1f) * size.width
        val y = prog * size.height
        val start = Offset(x, y)
        val end = Offset(x - 7f, y + streakLen)
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color.Transparent, Color(0xFFBAE6FD).copy(alpha = if (heavy) 0.58f else 0.42f)),
                start,
                end
            ),
            start = start,
            end = end,
            strokeWidth = if (heavy) 2.2f else 1.6f,
            cap = StrokeCap.Round
        )
        // Micro splash ripple along bottom edge
        if (y > size.height * 0.89f && i % 3 == 0) {
            val rippleP = ((y - size.height * 0.89f) / (size.height * 0.11f)).coerceIn(0f, 1f)
            val rw = 10f + rippleP * 14f
            drawOval(
                color = Color.White.copy(alpha = 0.32f * (1f - rippleP * 0.7f)),
                topLeft = Offset(x - rw / 2f, size.height - 9f),
                size = Size(rw, 4.5f),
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
            color = Color.White.copy(alpha = 0.82f),
            radius = s.size * 1.1f,
            center = Offset(x, y)
        )
    }
}
