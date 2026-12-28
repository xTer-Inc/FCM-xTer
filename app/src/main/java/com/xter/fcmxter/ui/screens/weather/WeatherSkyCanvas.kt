package com.xter.fcmxter.ui.screens.weather

import android.os.Build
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
import com.xter.fcmxter.weather.RenderQuality
import com.xter.fcmxter.weather.SkyTimeOfDay
import com.xter.fcmxter.weather.SunStatus
import com.xter.fcmxter.weather.WeatherData
import com.xter.fcmxter.weather.WeatherRepository
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Cinema-grade 3-Layer Xiaomi-Weather-Style 3D Hero Card backed by:
 * - Hardware-accelerated AGSL RuntimeShader (API 33+) with seamless Canvas gradient fallback
 * - Zero-GC pre-allocated WeatherParticlePool driven by Open-Meteo wind/rain/UV data
 * - Optional low-pass Gyroscope/Accelerometer 3D parallax in Ultra mode
 * - Lifecycle & RenderQuality FPS pacing (30fps / 60fps / 120fps)
 */
@Composable
fun WeatherHero3DCard(
    locationLabel: String,
    updatedLabel: String,
    weather: WeatherData?,
    sunStatus: SunStatus,
    moonPhase: MoonPhaseInfo,
    enable3DEffects: Boolean,
    renderQuality: RenderQuality = RenderQuality.BALANCED,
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

    val weatherCode = weather?.weatherCode ?: 1
    val windSpeed = weather?.windSpeedKmh ?: 8.0
    val precipProb = weather?.precipitationProbNow ?: 20
    val uvNow = weather?.uvIndexNow ?: 4.0

    val isRain = weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82)
    val isStorm = weatherCode in listOf(95, 96, 99)
    val isSnow = weatherCode in listOf(71, 73, 75, 77, 85, 86)
    val isFog = weatherCode in listOf(45, 48)
    val isCloudy = weatherCode in listOf(1, 2, 3)

    val particlePool = remember { WeatherParticlePool(capacity = 112) }
    val activeParticleCount = remember(renderQuality, precipProb, weatherCode) {
        val base = when {
            isStorm -> 108
            isRain -> (52 + (precipProb * 0.45f)).roundToInt()
            isSnow -> 72
            else -> 28
        }
        (base * renderQuality.particleScale).roundToInt().coerceIn(12, particlePool.capacity)
    }

    val tilt = rememberTiltParallax(
        enabled = enable3DEffects && isResumed && renderQuality == RenderQuality.ULTRA
    )

    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(enable3DEffects, isResumed, renderQuality, windSpeed, weatherCode) {
        if (!enable3DEffects || !isResumed) return@LaunchedEffect
        var startNanos = -1L
        var lastTickNanos = -1L
        val minFrameNanos = (1_000_000_000L / renderQuality.targetFps.coerceIn(24, 120))
        while (true) {
            withFrameNanos { nanos ->
                if (startNanos < 0L) {
                    startNanos = nanos
                    lastTickNanos = nanos
                }
                val elapsedSinceTick = nanos - lastTickNanos
                if (elapsedSinceTick >= minFrameNanos || renderQuality == RenderQuality.ULTRA) {
                    val dt = (elapsedSinceTick / 1_000_000_000.0).toFloat()
                    lastTickNanos = nanos
                    timeSec = ((nanos - startNanos) / 1_000_000_000.0).toFloat()
                    particlePool.step(
                        dtSec = dt,
                        activeCount = activeParticleCount,
                        windSpeedKmh = windSpeed,
                        isRain = isRain,
                        isStorm = isStorm,
                        isSnow = isSnow
                    )
                }
            }
        }
    }

    val skyColors = remember(sunStatus.skyTime, weatherCode) {
        resolveSkyGradient(sunStatus.skyTime, weatherCode)
    }
    val agslHolder = remember {
        if (Build.VERSION.SDK_INT >= 33 && renderQuality != RenderQuality.BATTERY_SAVER) {
            AgslWeatherShaders.SkyShaderHolder()
        } else null
    }

    val moonBitmap = remember(moonPhase.lunarDay, moonPhase.illuminationPercent) {
        RealisticCelestialRenderer.renderMoonBitmap(moonPhase, sizePx = 180, includeHalo = true).asImageBitmap()
    }
    val sunBitmap = remember(solarEclipseProgress) {
        RealisticCelestialRenderer.renderSunBitmap(sizePx = 180, eclipseFraction = solarEclipseProgress).asImageBitmap()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(234.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(skyColors))
            .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(28.dp))
    ) {
        // LAYER 1: AGSL Atmospheric Sky / Gradient Fallback, Stars, Realistic Moon/Sun, Volumetric Clouds
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = if (enable3DEffects) timeSec else 0f
            val isNight = sunStatus.skyTime == SkyTimeOfDay.NIGHT || sunStatus.skyTime == SkyTimeOfDay.DUSK
            val backShiftX = -tilt.x * 14.dp.toPx()
            val backShiftY = -tilt.y * 9.dp.toPx()

            val cloudDensity = when {
                isStorm -> 0.96f
                isRain -> 0.85f
                weatherCode == 3 -> 0.78f
                isCloudy -> 0.52f
                else -> 0.22f
            }

            val celPosX = if (isNight) 0.77f else (0.24f + 0.14f * sunStatus.progress)
            val celPosY = if (isNight) 0.36f else (0.50f - 0.10f * sin(sunStatus.progress * PI.toFloat()))

            val shaderBrush = if (Build.VERSION.SDK_INT >= 33 &&
                renderQuality != RenderQuality.BATTERY_SAVER &&
                agslHolder != null
            ) {
                agslHolder.createBrush(
                    width = size.width,
                    height = size.height,
                    timeSec = t,
                    parallaxX = tilt.x,
                    parallaxY = tilt.y,
                    topColor = skyColors[0],
                    midColor = skyColors[1],
                    botColor = skyColors[2],
                    cloudDensity = cloudDensity,
                    isNight = isNight,
                    celestialX = celPosX,
                    celestialY = celPosY,
                    isStormOrRain = isStorm || isRain
                )
            } else null

            if (shaderBrush != null) {
                drawRect(brush = shaderBrush)
            } else {
                drawRect(brush = Brush.verticalGradient(skyColors))
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            if (isNight) Color(0x2A60A5FA) else Color(0x3EFEF08A),
                            Color.Transparent
                        ),
                        center = Offset(size.width * celPosX + backShiftX, size.height * celPosY + backShiftY),
                        radius = size.width * 0.62f
                    )
                )
            }

            // Ambient lightning atmospheric illumination flash during thunderstorm
            if (isStorm && enable3DEffects) {
                val cycle = t % 4.6f
                if (cycle in 3.85f..4.02f || cycle in 4.08f..4.16f) {
                    drawRect(Color.White.copy(alpha = 0.24f))
                }
            }

            if (isNight) {
                drawStarsFromPool(t, particlePool, backShiftX, backShiftY)
                drawShootingStar(t, backShiftX, backShiftY)
                val moonDiameter = (size.minDimension * 0.42f).roundToInt()
                val moonCx = size.width * celPosX + backShiftX
                val moonCy = size.height * celPosY + sin(t * 0.35f) * 3f + backShiftY
                drawImage(
                    image = moonBitmap,
                    dstOffset = IntOffset(
                        (moonCx - moonDiameter / 2f).roundToInt(),
                        (moonCy - moonDiameter / 2f).roundToInt()
                    ),
                    dstSize = IntSize(moonDiameter, moonDiameter)
                )
            } else {
                val sunCx = size.width * celPosX + backShiftX
                val sunCy = size.height * celPosY + backShiftY
                drawSolarRays(
                    center = Offset(sunCx, sunCy),
                    radius = size.minDimension * 0.36f,
                    t = t,
                    eclipse = solarEclipseProgress > 0.05f,
                    uvBoost = (uvNow.toFloat() / 10f).coerceIn(0.6f, 1.35f)
                )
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
                    drawSunGlintsFromPool(particlePool, activeParticleCount.coerceAtMost(24), backShiftX, backShiftY)
                }
            }

            // Layered far-depth volumetric clouds (layered cleanly on top of AGSL noise for crisp silhouette)
            if (isCloudy || isRain || isStorm || !isNight) {
                drawVolumetricCloudBanks(
                    t = t,
                    dark = isStorm || isRain,
                    isNight = isNight,
                    density = cloudDensity,
                    shiftX = backShiftX * 0.7f,
                    shiftY = backShiftY * 0.7f
                )
            }
            if (isFog) {
                drawVolumetricMistWisps(t, alpha = 0.26f, speedMult = 0.7f, shiftX = backShiftX)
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

        // LAYER 3: Front Foreground Atmospheric Particles (drifting directly OVER temperature numeral)
        if (enable3DEffects && (isRain || isStorm || isSnow || isFog || isCloudy)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frontShiftX = tilt.x * 18.dp.toPx()
                val frontShiftY = tilt.y * 11.dp.toPx()
                val slantPx = (6f + (windSpeed.toFloat() * 0.35f)).coerceIn(6f, 22f)
                when {
                    isStorm -> {
                        drawForegroundRainPool(particlePool, activeParticleCount, heavy = true, slantPx = slantPx, shiftX = frontShiftX, shiftY = frontShiftY)
                        drawVolumetricMistWisps(timeSec, alpha = 0.14f, speedMult = 1.4f, shiftX = frontShiftX)
                        drawLightningBolt(timeSec)
                    }
                    isRain -> {
                        drawForegroundRainPool(particlePool, activeParticleCount, heavy = false, slantPx = slantPx, shiftX = frontShiftX, shiftY = frontShiftY)
                        drawVolumetricMistWisps(timeSec, alpha = 0.10f, speedMult = 1.2f, shiftX = frontShiftX)
                    }
                    isSnow -> drawSnowflakesPool(particlePool, activeParticleCount, shiftX = frontShiftX, shiftY = frontShiftY)
                    isFog -> drawVolumetricMistWisps(timeSec, alpha = 0.24f, speedMult = 1.35f, shiftX = frontShiftX)
                    isCloudy -> drawVolumetricMistWisps(timeSec, alpha = 0.08f, speedMult = 0.9f, shiftX = frontShiftX)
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

            drawLine(
                color = colors.divider,
                start = Offset(padX - 10f, baseY),
                end = Offset(size.width - padX + 10f, baseY),
                strokeWidth = 2f
            )

            drawArc(
                color = colors.sliderInactive,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(padX, baseY - arcH),
                size = Size(arcW, arcH * 2f),
                style = Stroke(width = 4.5f, cap = StrokeCap.Round)
            )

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

private fun DrawScope.drawSolarRays(
    center: Offset,
    radius: Float,
    t: Float,
    eclipse: Boolean,
    uvBoost: Float
) {
    val pulse = 1f + 0.05f * sin(t * 1.5f)
    val rayColor = if (eclipse) Color(0x44FDE047) else Color(0x32FEF08A)
    val rayCount = 10
    for (i in 0 until rayCount) {
        val angle = (t * 0.12f) + (i * (2f * PI.toFloat() / rayCount))
        val len = radius * (2.05f + 0.25f * sin(t * 1.1f + i)) * pulse * uvBoost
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

private fun DrawScope.drawStarsFromPool(
    t: Float,
    pool: WeatherParticlePool,
    shiftX: Float,
    shiftY: Float
) {
    val count = 32.coerceAtMost(pool.capacity)
    for (i in 0 until count) {
        val twinkle = 0.28f + 0.72f * ((sin(t * 2.2f + pool.phase[i]) + 1f) * 0.5f)
        drawCircle(
            color = Color.White.copy(alpha = twinkle * 0.88f),
            radius = pool.size[i] * 0.58f,
            center = Offset(pool.x[i] * size.width + shiftX, pool.y[i] * size.height * 0.68f + shiftY)
        )
    }
}

private fun DrawScope.drawShootingStar(t: Float, shiftX: Float, shiftY: Float) {
    val cycle = t % 9f
    if (cycle in 1.2f..1.75f) {
        val p = (cycle - 1.2f) / 0.55f
        val start = Offset(size.width * (0.14f + p * 0.56f) + shiftX, size.height * (0.10f + p * 0.25f) + shiftY)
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

private fun DrawScope.drawSunGlintsFromPool(
    pool: WeatherParticlePool,
    count: Int,
    shiftX: Float,
    shiftY: Float
) {
    for (i in 0 until count) {
        drawCircle(
            color = Color(0xFFFFFBEB).copy(alpha = pool.alpha[i] * 0.42f),
            radius = pool.size[i] * 0.80f,
            center = Offset(pool.x[i] * size.width + shiftX, pool.y[i] * size.height * 0.85f + shiftY)
        )
    }
}

private fun DrawScope.drawVolumetricCloudBanks(
    t: Float,
    dark: Boolean,
    isNight: Boolean,
    density: Float,
    shiftX: Float,
    shiftY: Float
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
        val baseX = (((b * 0.34f + t * speed) % 1.45f) - 0.22f) * size.width + shiftX
        val baseY = size.height * (0.16f + (b % 3) * 0.14f) + shiftY
        val scale = size.minDimension * (0.34f + (b % 2) * 0.10f)
        val alpha = (0.32f + (b % 2) * 0.12f) * density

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

private fun DrawScope.drawVolumetricMistWisps(t: Float, alpha: Float, speedMult: Float, shiftX: Float) {
    for (i in 0 until 5) {
        val shift = ((t * 0.04f * speedMult + i * 0.22f) % 1.4f) - 0.2f
        val cx = shift * size.width + shiftX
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

private fun DrawScope.drawForegroundRainPool(
    pool: WeatherParticlePool,
    activeCount: Int,
    heavy: Boolean,
    slantPx: Float,
    shiftX: Float,
    shiftY: Float
) {
    val streakLen = if (heavy) 38f else 24f
    val strokeW = if (heavy) 2.2f else 1.6f
    for (i in 0 until activeCount) {
        val px = pool.x[i] * size.width + shiftX
        val py = pool.y[i] * size.height + shiftY
        val start = Offset(px, py)
        val end = Offset(px - slantPx, py + streakLen)
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color.Transparent, Color(0xFFBAE6FD).copy(alpha = if (heavy) 0.62f else 0.44f)),
                start,
                end
            ),
            start = start,
            end = end,
            strokeWidth = strokeW,
            cap = StrokeCap.Round
        )

        val life = pool.splashLife[i]
        if (life > 0f) {
            val rippleW = 8f + (1f - life) * 16f
            val sx = pool.splashX[i] * size.width + shiftX
            val sy = pool.splashY[i] * size.height
            drawOval(
                color = Color.White.copy(alpha = 0.36f * life),
                topLeft = Offset(sx - rippleW / 2f, sy - 2f),
                size = Size(rippleW, 4.5f),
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

private fun DrawScope.drawSnowflakesPool(
    pool: WeatherParticlePool,
    activeCount: Int,
    shiftX: Float,
    shiftY: Float
) {
    for (i in 0 until activeCount) {
        drawCircle(
            color = Color.White.copy(alpha = 0.84f),
            radius = pool.size[i] * 1.05f,
            center = Offset(pool.x[i] * size.width + shiftX, pool.y[i] * size.height + shiftY)
        )
    }
}
