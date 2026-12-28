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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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
 * Apple iOS Weather / HyperOS Ultra 3-Layer Hero Card:
 * - Layer 1 (Back): 5-octave FBM AGSL volumetric clouds (3 wind-scaled parallax depth layers,
 *   directional sunlit/amber/moonlit/storm lighting, anti-banding dither), golden solar rays &
 *   corona, shooting star, twinkling stars, photorealistic Moon/Sun, and soft API <= 32 fallback.
 * - Layer 2 (Middle): High-contrast location header & giant hero temperature numeral (`19°`)
 *   occluding the Sun/Moon with real-time layout bounds tracked for rain-splash collisions.
 * - Layer 3 (Front, strictly touch-transparent): Zero-GC `RainPhysicsEngine` angled rain streaks
 *   colliding with `19°` to trigger micro-crown splashes + wet edge ripples, clinging/sliding/merging
 *   refractive water droplets on glass, bokeh snowflakes, rolling mist, and forked lightning bolts.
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
    val humidity = weather?.humidityPercent ?: 65

    val isRain = weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82)
    val isStorm = weatherCode in listOf(95, 96, 99)
    val isSnow = weatherCode in listOf(71, 73, 75, 77, 85, 86)
    val isFog = weatherCode in listOf(45, 48)
    val isCloudy = weatherCode in listOf(1, 2, 3)
    val isNight = sunStatus.skyTime == SkyTimeOfDay.NIGHT || sunStatus.skyTime == SkyTimeOfDay.DUSK
    val showGlassDroplets = enable3DEffects && (
        isRain || isStorm || ((isNight || isFog) && humidity >= 85)
    )

    val rainPhysics = remember { RainPhysicsEngine() }
    val activeParticleCount = remember(renderQuality, precipProb, weatherCode) {
        val base = when {
            isStorm -> 112
            isRain -> (58 + (precipProb * 0.45f)).roundToInt()
            isSnow -> 78
            else -> 32
        }
        (base * renderQuality.particleScale).roundToInt().coerceIn(14, rainPhysics.particleCapacity)
    }

    // Track exact card-local layout bounds for rain-on-text crown splash collisions
    var cardRootBounds by remember { mutableStateOf(Rect.Zero) }
    var heroTempBounds by remember { mutableStateOf<Rect?>(null) }
    var conditionBounds by remember { mutableStateOf<Rect?>(null) }
    var headerBounds by remember { mutableStateOf<Rect?>(null) }

    val tilt = rememberTiltParallax(
        enabled = enable3DEffects && isResumed && renderQuality == RenderQuality.ULTRA
    )

    var timeSec by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(
        enable3DEffects, isResumed, renderQuality, windSpeed, weatherCode, showGlassDroplets
    ) {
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
                    val cw = cardRootBounds.width.coerceAtLeast(1f)
                    val ch = cardRootBounds.height.coerceAtLeast(1f)
                    rainPhysics.step(
                        dtSec = dt,
                        activeCount = activeParticleCount,
                        windSpeedKmh = windSpeed,
                        isRain = isRain,
                        isStorm = isStorm,
                        isSnow = isSnow,
                        showGlassDroplets = showGlassDroplets && renderQuality != RenderQuality.BATTERY_SAVER,
                        surfaceWidth = cw,
                        surfaceHeight = ch,
                        heroTempBounds = heroTempBounds,
                        conditionBounds = conditionBounds,
                        headerBounds = headerBounds
                    )
                }
            }
        }
    }

    val skyColors = remember(sunStatus.skyTime, weatherCode) {
        resolveSkyGradient(sunStatus.skyTime, weatherCode)
    }
    val cloudPalette = remember(sunStatus.skyTime, isStorm, isRain) {
        WeatherCloudShader.resolveCloudPalette(sunStatus.skyTime, isStorm, isRain)
    }
    val cloudShaderHolder = remember {
        if (Build.VERSION.SDK_INT >= 33) {
            WeatherCloudShader.CloudShaderHolder()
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
            .height(238.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(skyColors))
            .border(1.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(28.dp))
            .onGloballyPositioned { coords ->
                cardRootBounds = coords.boundsInRoot()
            }
    ) {
        // LAYER 1 (Back): 5-Octave FBM AGSL Volumetric Clouds + Stars / Moon / Sun / God-Rays
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = if (enable3DEffects) timeSec else 0f
            val backShiftX = -tilt.x * 14.dp.toPx()
            val backShiftY = -tilt.y * 9.dp.toPx()

            val flashIntensity = if (isStorm && enable3DEffects) {
                val cycle = t % 4.8f
                when {
                    cycle in 3.82f..3.96f -> 1f - ((cycle - 3.82f) / 0.14f) * 0.35f
                    cycle in 4.02f..4.12f -> 0.55f * (1f - (cycle - 4.02f) / 0.10f)
                    else -> 0f
                }
            } else 0f

            val cloudDensity = when {
                isStorm -> 0.96f
                isRain -> 0.88f
                weatherCode == 3 -> 0.80f
                isFog -> 0.72f
                isCloudy -> 0.54f
                else -> 0.20f
            }

            val celPosX = if (isNight) 0.78f else (0.24f + 0.16f * sunStatus.progress)
            val celPosY = if (isNight) 0.34f else (0.48f - 0.10f * sin(sunStatus.progress * PI.toFloat()))

            val useAgsl = Build.VERSION.SDK_INT >= 33 &&
                renderQuality != RenderQuality.BATTERY_SAVER &&
                cloudShaderHolder != null

            val shaderBrush = if (useAgsl) {
                cloudShaderHolder?.createBrush(
                    width = size.width,
                    height = size.height,
                    timeSec = t,
                    windSpeedKmh = windSpeed,
                    parallaxX = tilt.x,
                    parallaxY = tilt.y,
                    topColor = skyColors[0],
                    midColor = skyColors[1],
                    botColor = skyColors[2],
                    cloudLitColor = cloudPalette.lit,
                    cloudShadowColor = cloudPalette.shadow,
                    rimGlowColor = cloudPalette.rimGlow,
                    cloudDensity = cloudDensity,
                    isNight = isNight,
                    isStorm = isStorm,
                    flashIntensity = flashIntensity,
                    celestialX = celPosX,
                    celestialY = celPosY
                )
            } else null

            if (shaderBrush != null) {
                drawRect(brush = shaderBrush)
            } else {
                drawRect(brush = Brush.verticalGradient(skyColors))
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            cloudPalette.rimGlow.copy(alpha = if (isNight) 0.22f else 0.34f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * celPosX + backShiftX, size.height * celPosY + backShiftY),
                        radius = size.width * 0.64f
                    )
                )
                if (flashIntensity > 0.01f) {
                    drawRect(Color(0xFFE0F2FE).copy(alpha = flashIntensity * 0.32f))
                }
            }

            // Celestial body drawn between sky scattering and foreground clouds so clouds drift past naturally
            if (isNight) {
                drawStarsFromPhysics(t, rainPhysics, backShiftX, backShiftY)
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
                    radius = size.minDimension * 0.38f,
                    t = t,
                    eclipse = solarEclipseProgress > 0.05f,
                    uvBoost = (uvNow.toFloat() / 10f).coerceIn(0.65f, 1.35f)
                )
                val sunDiameter = (size.minDimension * 0.54f).roundToInt()
                drawImage(
                    image = sunBitmap,
                    dstOffset = IntOffset(
                        (sunCx - sunDiameter / 2f).roundToInt(),
                        (sunCy - sunDiameter / 2f).roundToInt()
                    ),
                    dstSize = IntSize(sunDiameter, sunDiameter)
                )
                if (!isCloudy && !isRain && !isStorm) {
                    drawSunGlintsFromPhysics(rainPhysics, activeParticleCount.coerceAtMost(24), backShiftX, backShiftY)
                }
            }

            // Seamless fallback multi-lobed volumetric cloud banks (only when AGSL shader is off)
            if (shaderBrush == null && (isCloudy || isRain || isStorm || isFog || !isNight)) {
                with(WeatherCloudShader) {
                    drawFallbackVolumetricClouds(
                        timeSec = t,
                        windSpeedKmh = windSpeed,
                        palette = cloudPalette,
                        density = cloudDensity,
                        shiftX = backShiftX * 0.72f,
                        shiftY = backShiftY * 0.72f
                    )
                }
            }

            if (isFog) {
                drawVolumetricMistWisps(t, alpha = 0.24f, speedMult = 0.65f, shiftX = backShiftX)
            }

            // Subtle bottom atmospheric scrim so hero temperature & labels maintain razor-sharp contrast
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x55060C18)),
                    startY = size.height * 0.58f,
                    endY = size.height
                )
            )
        }

        // LAYER 2 (Middle): Hero Location, Giant Temperature Numeral (`19°`) Occluding Sun/Moon
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.onGloballyPositioned { coords ->
                    val b = coords.boundsInRoot()
                    headerBounds = if (!cardRootBounds.isEmpty) {
                        b.translate(-cardRootBounds.left, -cardRootBounds.top)
                    } else coords.boundsInParent()
                }
            ) {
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
                    color = Color(0xFFE5E7EB)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = weather?.let { "${it.currentTempC.toInt()}°" } ?: "--°",
                        style = TextStyle(
                            fontSize = 76.sp,
                            fontWeight = FontWeight.Light,
                            letterSpacing = (-2.5).sp,
                            lineHeight = 76.sp,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xFFFFFFFF),
                                    Color(0xFFF1F5F9).copy(alpha = 0.88f)
                                )
                            ),
                            shadow = Shadow(
                                color = Color(0x66000000),
                                offset = Offset(0f, 4f),
                                blurRadius = 16f
                            )
                        ),
                        modifier = Modifier.onGloballyPositioned { coords ->
                            val b = coords.boundsInRoot()
                            heroTempBounds = if (!cardRootBounds.isEmpty) {
                                b.translate(-cardRootBounds.left, -cardRootBounds.top)
                            } else coords.boundsInParent()
                        }
                    )
                    Text(
                        text = weather?.let {
                            val hi = it.daily.firstOrNull()?.tempMaxC?.toInt() ?: it.currentTempC.toInt()
                            val lo = it.daily.firstOrNull()?.tempMinC?.toInt() ?: it.currentTempC.toInt()
                            "${WeatherRepository.weatherConditionLabel(it.weatherCode)}  •  Cao ${hi}° / Thấp ${lo}°"
                        } ?: "Đang đồng bộ Open-Meteo…",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.94f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            val b = coords.boundsInRoot()
                            conditionBounds = if (!cardRootBounds.isEmpty) {
                                b.translate(-cardRootBounds.left, -cardRootBounds.top)
                            } else coords.boundsInParent()
                        }
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (weather != null) {
                        Text(
                            text = "Cảm giác ${weather.apparentTempC.toInt()}°C",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE5E7EB),
                            maxLines = 1
                        )
                        Text(
                            text = if (sunStatus.isDaytime) sunStatus.phaseLabel else "${moonPhase.illuminationPercent}% sáng",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBAE6FD),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // LAYER 3 (Front, Touch-Transparent): Rain-on-Text Crown Splashes, Wet Glass Droplets, Forked Lightning, Snow, Mist
        if (enable3DEffects && (isRain || isStorm || isSnow || isFog || isCloudy || showGlassDroplets)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frontShiftX = tilt.x * 16.dp.toPx()
                val frontShiftY = tilt.y * 10.dp.toPx()
                val slantPx = (6f + (windSpeed.toFloat() * 0.36f)).coerceIn(6f, 24f)

                with(rainPhysics) {
                    when {
                        isStorm -> {
                            drawRainAndSplashes(activeParticleCount, heavy = true, slantPx = slantPx, shiftX = frontShiftX, shiftY = frontShiftY)
                            drawVolumetricMistWisps(timeSec, alpha = 0.14f, speedMult = 1.35f, shiftX = frontShiftX)
                            drawForkedLightning(timeSec)
                        }
                        isRain -> {
                            drawRainAndSplashes(activeParticleCount, heavy = false, slantPx = slantPx, shiftX = frontShiftX, shiftY = frontShiftY)
                            drawVolumetricMistWisps(timeSec, alpha = 0.10f, speedMult = 1.15f, shiftX = frontShiftX)
                        }
                        isSnow -> drawBokehSnow(activeParticleCount, shiftX = frontShiftX, shiftY = frontShiftY)
                        isFog -> drawVolumetricMistWisps(timeSec, alpha = 0.24f, speedMult = 1.30f, shiftX = frontShiftX)
                        isCloudy -> drawVolumetricMistWisps(timeSec, alpha = 0.08f, speedMult = 0.90f, shiftX = frontShiftX)
                    }

                    if (showGlassDroplets && renderQuality != RenderQuality.BATTERY_SAVER) {
                        drawGlassDroplets(isStorm = isStorm, isRain = isRain)
                    }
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
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (showDayArc) sunStatus.statusSummary else moonArcStatus.statusLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = colors.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            Text(
                text = if (showDayArc) "Lặn ${sunStatus.sunsetText}" else "Trăng lặn ${moonArcStatus.moonsetText}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
    val rayColor = if (eclipse) Color(0x4AFDE047) else Color(0x36FEF08A)
    val rayCount = 12
    for (i in 0 until rayCount) {
        val angle = (t * 0.10f) + (i * (2f * PI.toFloat() / rayCount))
        val len = radius * (2.15f + 0.28f * sin(t * 1.1f + i)) * pulse * uvBoost
        val end = Offset(center.x + cos(angle) * len, center.y + sin(angle) * len)
        drawLine(
            brush = Brush.linearGradient(listOf(rayColor, Color.Transparent), center, end),
            start = center,
            end = end,
            strokeWidth = if (i % 2 == 0) 11f else 6f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawStarsFromPhysics(
    t: Float,
    engine: RainPhysicsEngine,
    shiftX: Float,
    shiftY: Float
) {
    val count = 34.coerceAtMost(engine.particleCapacity)
    for (i in 0 until count) {
        val twinkle = 0.24f + 0.76f * ((sin(t * (1.8f + (i % 3) * 0.6f) + engine.phase[i]) + 1f) * 0.5f)
        drawCircle(
            color = Color.White.copy(alpha = twinkle * 0.90f * engine.depth[i]),
            radius = engine.size[i] * 0.45f,
            center = Offset(engine.x[i] * size.width + shiftX, engine.y[i] * size.height * 0.68f + shiftY)
        )
    }
}

private fun DrawScope.drawShootingStar(t: Float, shiftX: Float, shiftY: Float) {
    val cycle = t % 9f
    if (cycle in 1.2f..1.75f) {
        val p = (cycle - 1.2f) / 0.55f
        val start = Offset(size.width * (0.14f + p * 0.56f) + shiftX, size.height * (0.10f + p * 0.25f) + shiftY)
        val end = Offset(start.x - 48f, start.y - 22f)
        drawLine(
            brush = Brush.linearGradient(listOf(Color.White.copy(alpha = 0.90f * (1f - p)), Color.Transparent), start, end),
            start = start,
            end = end,
            strokeWidth = 2.4f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSunGlintsFromPhysics(
    engine: RainPhysicsEngine,
    count: Int,
    shiftX: Float,
    shiftY: Float
) {
    val safe = count.coerceIn(0, engine.particleCapacity)
    for (i in 0 until safe) {
        drawCircle(
            color = Color(0xFFFFFBEB).copy(alpha = engine.alpha[i] * 0.42f),
            radius = engine.size[i] * 0.62f,
            center = Offset(engine.x[i] * size.width + shiftX, engine.y[i] * size.height * 0.85f + shiftY)
        )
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
