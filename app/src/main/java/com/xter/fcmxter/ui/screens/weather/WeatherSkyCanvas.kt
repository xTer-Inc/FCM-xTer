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
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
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
import com.xter.fcmxter.ui.screens.weather.WeatherCloudShader.toArgbInt
import com.xter.fcmxter.weather.MoonArcStatus
import com.xter.fcmxter.weather.MoonPhaseInfo
import com.xter.fcmxter.weather.RealisticCelestialRenderer
import com.xter.fcmxter.weather.RenderQuality
import com.xter.fcmxter.weather.SkyTimeOfDay
import com.xter.fcmxter.weather.SunStatus
import com.xter.fcmxter.weather.WeatherData
import com.xter.fcmxter.weather.WeatherRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Flagship Apple Weather / Xiaomi HyperOS Weather Hero Card:
 * - Persistent continuous frame clock (`accumulatedTimeSec` preserved across resume & data updates)
 *   for 100% flicker-free motion.
 * - Pre-compiled AGSL RuntimeShader (5-7 adaptive FBM octaves via [WeatherRenderingConfig])
 *   with smooth state transitions via [WeatherTransitionController].
 * - Realistic [WeatherSunRenderer] / [WeatherMoonRenderer] & zero-GC [WeatherParticleSystem].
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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember { mutableStateOf(true) }
    var isSystemBatterySaver by remember {
        mutableStateOf(WeatherRenderingConfig.isSystemBatterySaver(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_START
            if (event == Lifecycle.Event.ON_RESUME) {
                isSystemBatterySaver = WeatherRenderingConfig.isSystemBatterySaver(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val weatherCode = weather?.weatherCode ?: 1
    val windSpeed = weather?.windSpeedKmh ?: 8.0
    val precipProb = weather?.precipitationProbNow ?: 20
    val uvNow = weather?.uvIndexNow ?: 4.0
    val humidity = weather?.humidityPercent ?: 65

    val qualityProfile = remember(renderQuality, isSystemBatterySaver) {
        WeatherRenderingConfig.resolveQualityProfile(
            renderQuality = renderQuality,
            systemBatterySaver = isSystemBatterySaver
        )
    }

    val targetAtmosphere = remember(weatherCode, sunStatus, windSpeed, humidity) {
        WeatherAtmosphereRenderer.resolveTargetAtmosphere(
            weatherCode = weatherCode,
            sunStatus = sunStatus,
            windSpeedKmh = windSpeed,
            humidityPercent = humidity
        )
    }
    val transitionController = remember { WeatherTransitionController(targetAtmosphere) }
    var currentAtmosphere by remember { mutableStateOf(targetAtmosphere) }

    val rainPhysics = remember { RainPhysicsEngine() }
    val activeParticleCount = remember(qualityProfile, precipProb, weatherCode) {
        val base = when {
            weatherCode in listOf(95, 96, 99) -> 112
            weatherCode in listOf(51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82) ->
                (58 + (precipProb * 0.45f)).roundToInt()
            weatherCode in listOf(71, 73, 75, 77, 85, 86) -> 78
            else -> 32
        }
        (base * qualityProfile.particleMultiplier).roundToInt().coerceIn(14, rainPhysics.particleCapacity)
    }

    val isNight = sunStatus.skyTime == SkyTimeOfDay.NIGHT || sunStatus.skyTime == SkyTimeOfDay.DUSK
    val showGlassDroplets = enable3DEffects && qualityProfile != ShaderQualityProfile.LOW && (
        targetAtmosphere.rainFactor > 0.35f ||
            targetAtmosphere.stormFactor > 0.35f ||
            ((isNight || targetAtmosphere.fogFactor > 0.35f) && humidity >= 85)
        )

    var cardRootBounds by remember { mutableStateOf(Rect.Zero) }
    var heroTempBounds by remember { mutableStateOf<Rect?>(null) }
    var conditionBounds by remember { mutableStateOf<Rect?>(null) }
    var headerBounds by remember { mutableStateOf<Rect?>(null) }

    val tilt = rememberTiltParallax(
        enabled = enable3DEffects && isResumed && renderQuality == RenderQuality.ULTRA && !isSystemBatterySaver
    )

    // Use rememberUpdatedState so live Open-Meteo refreshes never restart the animation loop
    val latestTargetAtmos by rememberUpdatedState(targetAtmosphere)
    val latestWind by rememberUpdatedState(windSpeed)
    val latestParticleCount by rememberUpdatedState(activeParticleCount)
    val latestGlassDroplets by rememberUpdatedState(showGlassDroplets)

    // Continuous persistent clock — never reset to 0 on resume or data update (prevents flicker)
    var accumulatedTimeSec by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(enable3DEffects, isResumed, qualityProfile) {
        if (!enable3DEffects) {
            transitionController.snapTo(latestTargetAtmos)
            currentAtmosphere = transitionController.currentState
            return@LaunchedEffect
        }
        if (!isResumed) return@LaunchedEffect

        var lastTickNanos = -1L
        val minFrameNanos = 1_000_000_000L / qualityProfile.targetFps.coerceIn(24, 120)
        while (true) {
            withFrameNanos { nanos ->
                if (lastTickNanos < 0L) {
                    lastTickNanos = nanos
                    return@withFrameNanos
                }
                val elapsed = nanos - lastTickNanos
                if (elapsed >= minFrameNanos || qualityProfile == ShaderQualityProfile.ULTRA) {
                    val dt = (elapsed / 1_000_000_000.0).toFloat().coerceIn(0f, 0.05f)
                    lastTickNanos = nanos
                    accumulatedTimeSec += dt

                    val smoothAtmos = transitionController.stepTowards(latestTargetAtmos, dt)
                    currentAtmosphere = smoothAtmos

                    val cw = cardRootBounds.width.coerceAtLeast(1f)
                    val ch = cardRootBounds.height.coerceAtLeast(1f)
                    rainPhysics.step(
                        dtSec = dt,
                        activeCount = latestParticleCount,
                        windSpeedKmh = latestWind,
                        isRain = smoothAtmos.rainFactor > 0.35f,
                        isStorm = smoothAtmos.stormFactor > 0.35f,
                        isSnow = smoothAtmos.snowFactor > 0.35f,
                        showGlassDroplets = latestGlassDroplets,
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

    // Snap immediately when animations are off or on target change if disabled
    LaunchedEffect(targetAtmosphere, enable3DEffects) {
        if (!enable3DEffects) {
            transitionController.snapTo(targetAtmosphere)
            currentAtmosphere = targetAtmosphere
        }
    }

    val cloudShaderHolder = remember {
        if (Build.VERSION.SDK_INT >= 33) WeatherCloudShader.CloudShaderHolder() else null
    }

    // Seamless tileable domain-warped FBM fallback bitmaps generated off-UI-thread for API <= 32 / Low Power
    var fallbackFarTile by remember { mutableStateOf<ImageBitmap?>(null) }
    var fallbackMainTile by remember { mutableStateOf<ImageBitmap?>(null) }
    val needFallbackTiles = Build.VERSION.SDK_INT < 33 ||
        qualityProfile == ShaderQualityProfile.LOW ||
        cloudShaderHolder == null

    LaunchedEffect(needFallbackTiles, targetAtmosphere, qualityProfile) {
        if (!needFallbackTiles || targetAtmosphere.cloudDensity <= 0.02f) return@LaunchedEffect
        val (farBmp, mainBmp) = withContext(Dispatchers.Default) {
            val far = WeatherCloudShader.generateSeamlessCloudLayerBitmap(
                width = qualityProfile.fallbackTileWidth,
                height = qualityProfile.fallbackTileHeight,
                coreColor = targetAtmosphere.cloudCore.toArgbInt(),
                midColor = targetAtmosphere.cloudMid.toArgbInt(),
                rimColor = targetAtmosphere.cloudRim.toArgbInt(),
                cloudDensity = (targetAtmosphere.cloudDensity * 0.82f).coerceIn(0f, 1f),
                seedOffset = 2.7f,
                maxAlpha = 0.68f
            )
            val main = WeatherCloudShader.generateSeamlessCloudLayerBitmap(
                width = qualityProfile.fallbackTileWidth,
                height = qualityProfile.fallbackTileHeight,
                coreColor = targetAtmosphere.cloudCore.toArgbInt(),
                midColor = targetAtmosphere.cloudMid.toArgbInt(),
                rimColor = targetAtmosphere.cloudRim.toArgbInt(),
                cloudDensity = targetAtmosphere.cloudDensity,
                seedOffset = 0.4f,
                maxAlpha = 0.94f
            )
            far.asImageBitmap() to main.asImageBitmap()
        }
        fallbackFarTile = farBmp
        fallbackMainTile = mainBmp
    }

    val moonBitmap = remember(moonPhase.lunarDay, moonPhase.illuminationPercent) {
        RealisticCelestialRenderer.renderMoonBitmap(moonPhase, sizePx = 280, includeHalo = true).asImageBitmap()
    }
    val sunBitmap = remember(solarEclipseProgress) {
        RealisticCelestialRenderer.renderSunBitmap(sizePx = 240, eclipseFraction = solarEclipseProgress).asImageBitmap()
    }

    val skyColors = remember(currentAtmosphere.skyTop, currentAtmosphere.skyMid, currentAtmosphere.skyBot) {
        listOf(currentAtmosphere.skyTop, currentAtmosphere.skyMid, currentAtmosphere.skyBot)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(242.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(skyColors))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(28.dp))
            .onGloballyPositioned { coords ->
                cardRootBounds = coords.boundsInRoot()
            }
    ) {
        // LAYER 1: Real-time Atmospheric Shader / Fallback Sky + Moon/Sun + Stars
        Canvas(modifier = Modifier.fillMaxSize()) {
            val t = if (enable3DEffects) accumulatedTimeSec else 0f
            val backShiftX = -tilt.x * 14.dp.toPx()
            val backShiftY = -tilt.y * 9.dp.toPx()
            val atmos = currentAtmosphere
            val isStorm = atmos.stormFactor > 0.35f
            val flashIntensity = WeatherParticleSystem.computeStormFlashIntensity(t, isStorm, enable3DEffects)

            val holder = cloudShaderHolder
            val useAgsl = Build.VERSION.SDK_INT >= 33 &&
                qualityProfile != ShaderQualityProfile.LOW &&
                holder != null

            val shaderBrush = if (useAgsl) {
                holder.createBrush(
                    width = size.width,
                    height = size.height,
                    timeSec = t,
                    parallaxX = tilt.x,
                    parallaxY = tilt.y,
                    atmosphere = atmos,
                    quality = qualityProfile,
                    flashIntensity = flashIntensity
                )
            } else null

            if (shaderBrush != null) {
                drawRect(brush = shaderBrush)
            } else {
                drawRect(brush = Brush.verticalGradient(skyColors))
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            atmos.glowColor.copy(alpha = if (atmos.isNight) 0.22f else 0.36f),
                            Color.Transparent
                        ),
                        center = Offset(
                            size.width * atmos.celestialX + backShiftX,
                            size.height * atmos.celestialY + backShiftY
                        ),
                        radius = size.width * 0.60f
                    )
                )
                if (flashIntensity > 0.01f) {
                    drawRect(Color(0xFFE0F2FE).copy(alpha = flashIntensity * 0.30f))
                }
            }

            val celCenter = Offset(
                size.width * atmos.celestialX + backShiftX,
                size.height * atmos.celestialY + backShiftY
            )
            if (atmos.isNight) {
                with(WeatherMoonRenderer) {
                    drawMoonLayer(
                        moonBitmap = moonBitmap,
                        center = celCenter,
                        timeSec = t,
                        moonPhase = moonPhase,
                        atmosphere = atmos,
                        rainPhysics = rainPhysics,
                        parallaxShift = Offset(backShiftX, backShiftY)
                    )
                }
            } else {
                with(WeatherSunRenderer) {
                    drawSunLayer(
                        sunBitmap = sunBitmap,
                        center = celCenter,
                        timeSec = t,
                        uvIndex = uvNow,
                        atmosphere = atmos,
                        solarEclipseProgress = solarEclipseProgress,
                        rainPhysics = rainPhysics,
                        activeGlintCount = activeParticleCount.coerceAtMost(24),
                        parallaxShift = Offset(backShiftX, backShiftY)
                    )
                }
            }

            // Seamless tileable FBM cloud fallback for API <= 32 / Low Power mode
            val farTile = fallbackFarTile
            val mainTile = fallbackMainTile
            if (shaderBrush == null && farTile != null && mainTile != null) {
                with(WeatherCloudShader) {
                    drawSeamlessFbmFallbackClouds(
                        cloudTileFar = farTile,
                        cloudTileMain = mainTile,
                        timeSec = t,
                        windSpeedKmh = windSpeed,
                        shiftX = backShiftX * 0.72f,
                        shiftY = backShiftY * 0.72f,
                        density = atmos.cloudDensity
                    )
                }
            }

            if (atmos.fogFactor > 0.35f) {
                with(WeatherParticleSystem) {
                    drawMistBand(t, alpha = 0.19f * atmos.fogFactor, speedMult = 0.65f, shiftX = backShiftX)
                }
            }

            // Soft horizon scrim ensuring crisp white typography readability across all sky states
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color(0x52060B18)),
                    startY = size.height * 0.60f,
                    endY = size.height
                )
            )
        }

        // LAYER 2: Crisp Hero Typography (Location Header, Hero Temp Numeral, Weather Summary)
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
                    val tempText = weather?.let { "${it.currentTempC.toInt()}°" } ?: "--°"
                    val tempModifier = Modifier.onGloballyPositioned { coords ->
                        val b = coords.boundsInRoot()
                        heroTempBounds = if (!cardRootBounds.isEmpty) {
                            b.translate(-cardRootBounds.left, -cardRootBounds.top)
                        } else coords.boundsInParent()
                    }
                    Box {
                        Text(
                            text = tempText,
                            style = TextStyle(
                                fontSize = 78.sp,
                                fontWeight = FontWeight.ExtraLight,
                                letterSpacing = (-3.0).sp,
                                lineHeight = 76.sp,
                                color = Color.White.copy(alpha = 0.28f),
                                drawStyle = Stroke(width = 1.6f, join = StrokeJoin.Round)
                            )
                        )
                        Text(
                            text = tempText,
                            style = TextStyle(
                                fontSize = 78.sp,
                                fontWeight = FontWeight.ExtraLight,
                                letterSpacing = (-3.0).sp,
                                lineHeight = 76.sp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.96f),
                                        Color.White.copy(alpha = 0.90f),
                                        currentAtmosphere.cloudRim.copy(alpha = 0.80f)
                                    )
                                ),
                                shadow = Shadow(
                                    color = currentAtmosphere.skyTop.copy(alpha = 0.45f),
                                    offset = Offset(0f, 5f),
                                    blurRadius = 22f
                                )
                            ),
                            modifier = tempModifier
                        )
                    }
                    Text(
                        text = weather?.let {
                            val hi = it.daily.firstOrNull()?.tempMaxC?.toInt() ?: it.currentTempC.toInt()
                            val lo = it.daily.firstOrNull()?.tempMinC?.toInt() ?: it.currentTempC.toInt()
                            "${WeatherRepository.weatherConditionLabel(it.weatherCode)}  •  Cao ${hi}° / Thấp ${lo}°"
                        } ?: "Đang đồng bộ Open-Meteo…",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.95f),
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

        // LAYER 3: Touch-Transparent Foreground Particle Effects
        val atmos = currentAtmosphere
        if (enable3DEffects && (
                atmos.rainFactor > 0.25f ||
                    atmos.stormFactor > 0.25f ||
                    atmos.snowFactor > 0.25f ||
                    atmos.fogFactor > 0.25f ||
                    atmos.cloudDensity >= 0.45f ||
                    showGlassDroplets
                )
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frontShiftX = tilt.x * 16.dp.toPx()
                val frontShiftY = tilt.y * 10.dp.toPx()
                with(WeatherParticleSystem) {
                    drawForegroundEffects(
                        physics = rainPhysics,
                        atmosphere = currentAtmosphere,
                        timeSec = accumulatedTimeSec,
                        windSpeedKmh = windSpeed,
                        activeParticleCount = activeParticleCount,
                        showGlassDroplets = showGlassDroplets,
                        heroTempBounds = heroTempBounds,
                        shiftX = frontShiftX,
                        shiftY = frontShiftY
                    )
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
        RealisticCelestialRenderer.renderMoonBitmap(moonPhase, sizePx = 128, includeHalo = true).asImageBitmap()
    }
    val sunBitmap = remember(solarEclipseProgress) {
        RealisticCelestialRenderer.renderSunBitmap(sizePx = 112, eclipseFraction = solarEclipseProgress).asImageBitmap()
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
        RealisticCelestialRenderer.renderMoonBitmap(info, sizePx = 224, includeHalo = true).asImageBitmap()
    }
    Image(
        bitmap = moonBitmap,
        contentDescription = "${info.phaseNameVi} (${info.illuminationPercent}% sáng)",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(54.dp)
    )
}
