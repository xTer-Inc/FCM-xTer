package com.xter.fcmxter.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.rounded.Build
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.R
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.MainTab
import com.xter.fcmxter.ui.theme.LiquidGlassPalette
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import kotlin.math.abs
import kotlin.math.max

@Composable
fun LiquidMeshBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalLiquidPalette.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val bgBrush = Brush.verticalGradient(
                    colors = listOf(palette.backgroundTop, palette.backgroundBottom)
                )
                val indigoCenter = Offset(w * 0.20f, h * 0.14f)
                val indigoBrush = Brush.radialGradient(
                    colors = listOf(palette.meshOrbIndigo, Color.Transparent),
                    center = indigoCenter,
                    radius = w * 0.72f
                )
                val cyanCenter = Offset(w * 0.84f, h * 0.34f)
                val cyanBrush = Brush.radialGradient(
                    colors = listOf(palette.meshOrbCyan, Color.Transparent),
                    center = cyanCenter,
                    radius = w * 0.65f
                )
                val magentaCenter = Offset(w * 0.38f, h * 0.84f)
                val magentaBrush = Brush.radialGradient(
                    colors = listOf(palette.meshOrbMagenta, Color.Transparent),
                    center = magentaCenter,
                    radius = w * 0.75f
                )
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    drawCircle(brush = indigoBrush, center = indigoCenter, radius = w * 0.72f)
                    drawCircle(brush = cyanBrush, center = cyanCenter, radius = w * 0.65f)
                    drawCircle(brush = magentaBrush, center = magentaCenter, radius = w * 0.75f)
                }
            },
        content = content
    )
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    elevated: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalLiquidPalette.current
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val fill = if (elevated) palette.glassFillElevated else palette.glassFill
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            palette.glassBorderStart,
            palette.glassBorderMid,
            palette.glassBorderEnd
        )
    )

    val clickableModifier = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isDark) 0.09f else 0.35f),
                        Color.Transparent
                    )
                )
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickableModifier),
        content = content
    )
}

@Composable
fun LiquidGlassTopBar(
    strings: AppStrings,
    appLanguage: com.xter.fcmxter.ui.AppLanguage,
    isDarkTheme: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleTheme: () -> Unit,
    unreadNotificationsCount: Int = 0,
    onOpenNotifications: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(palette.glassBorderStart, palette.accentCyan, palette.accentMagenta)
                            ),
                            shape = RoundedCornerShape(13.dp)
                        )
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_fcm_zero_logo),
                        contentDescription = strings.appTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = strings.appTitle,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .wrapContentWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accentCyan.copy(alpha = 0.16f))
                            .border(
                                width = 1.dp,
                                color = palette.accentCyan.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accentCyan,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
            if (onOpenNotifications != null) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(palette.glassFillElevated)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (palette.isDark) 0.14f else 0.55f),
                                    Color.Transparent
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    palette.glassBorderStart,
                                    palette.glassBorderMid,
                                    palette.glassBorderEnd
                                )
                            ),
                            shape = CircleShape
                        )
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onOpenNotifications)
                        .testTag("notifications_bell_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Notifications,
                        contentDescription = strings.notificationsTitle,
                        tint = if (unreadNotificationsCount > 0) {
                            palette.accentCyan
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    if (unreadNotificationsCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 7.dp, end = 7.dp)
                                .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                                .clip(CircleShape)
                                .background(palette.statusRed)
                                .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unreadNotificationsCount > 9) "9+" else unreadNotificationsCount.toString(),
                                fontSize = 9.sp,
                                lineHeight = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.testTag("notifications_unread_badge")
                            )
                        }
                    }
                }
            }

            LiquidGlassCard(
                cornerRadius = 18.dp,
                elevated = true,
                onClick = onToggleLanguage,
                modifier = Modifier.testTag("language_toggle_button")
            ) {
                Text(
                    text = appLanguage.code.uppercase(java.util.Locale.ROOT),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                )
            }

            LiquidGlassCard(
                cornerRadius = 18.dp,
                elevated = true,
                onClick = onToggleTheme,
                modifier = Modifier.testTag("theme_toggle_button")
            ) {
                Box(
                    modifier = Modifier.padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Filled.LightMode else Icons.Filled.DarkMode,
                        contentDescription = if (isDarkTheme) "Switch to Liquid Light" else "Switch to Liquid Dark",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        }
        Text(
            text = strings.appSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = palette.subtleText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 2.dp)
        )
    }
}

@Composable
fun LiquidGlassCircleBackButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    testTag: String = "liquid_glass_back_button"
) {
    val palette = LocalLiquidPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "circle_back_press"
    )
    val scale = 1f - 0.06f * pressProgress

    Box(
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = 6.dp.toPx()
                shape = CircleShape
                clip = false
            }
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isDark) 0.16f else 0.85f),
                        palette.glassFillElevated
                    )
                )
            )
            .border(
                width = 1.1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (palette.isDark) 0.45f else 0.92f),
                        palette.accentCyan.copy(alpha = 0.42f),
                        Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.60f)
                    )
                ),
                shape = CircleShape
            )
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(21.dp)
        )
    }
}

private const val LIQUID_GLASS_LENS_AGSL = """
uniform shader composable;
uniform float2 resolution;
uniform float2 lensCenter;
uniform float2 lensHalfSize;
uniform float active;

half4 main(float2 fragCoord) {
    if (active <= 0.01) {
        return composable.eval(fragCoord);
    }
    float2 p = fragCoord - lensCenter;
    float cornerR = max(lensHalfSize.y, 1.0);
    float2 b = max(lensHalfSize - float2(cornerR), float2(0.0));
    float2 d = abs(p) - b;
    float sdf = length(max(d, 0.0)) + min(max(d.x, d.y), 0.0) - cornerR;

    if (sdf >= 0.0) {
        return composable.eval(fragCoord);
    }

    // Keep center crystal clear; curve refraction along the outer convex rim
    float rimWidth = max(cornerR * 0.60, 12.0);
    float edge = clamp(1.0 - (-sdf / rimWidth), 0.0, 1.0);
    float rimCurve = edge * edge;

    float2 safeMax = max(resolution - float2(1.0), float2(1.0));
    float2 dir = length(p) > 0.001 ? normalize(p) : float2(0.0);

    float2 sampleCoord = fragCoord - dir * (rimCurve * cornerR * 0.16 * active);
    float2 baseCoord = clamp(sampleCoord, float2(0.0), safeMax);

    float chromaPx = rimCurve * 1.35 * active;
    half4 r = composable.eval(clamp(baseCoord + dir * chromaPx, float2(0.0), safeMax));
    half4 g = composable.eval(baseCoord);
    half4 bCh = composable.eval(clamp(baseCoord - dir * chromaPx, float2(0.0), safeMax));
    return half4(r.r, g.g, bCh.b, g.a);
}
"""

@Composable
fun LiquidGlassBottomBar(
    currentTab: MainTab,
    showDonateTab: Boolean,
    strings: AppStrings,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val tabs = remember {
        listOf(
            MainTab.Home,
            MainTab.Weather,
            MainTab.Tool,
            MainTab.Device,
            MainTab.Profile
        )
    }

    val agslShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(LIQUID_GLASS_LENS_AGSL) }.getOrNull()
        } else {
            null
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        palette.backgroundBottom.copy(alpha = if (palette.isDark) 0.72f else 0.80f),
                        palette.backgroundBottom.copy(alpha = if (palette.isDark) 0.94f else 0.96f)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        val dockShape = RoundedCornerShape(50)

        Box(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
        ) {
            // 1. Floating Dock Backdrop (clipped to capsule so raised water-drop lens can swell above/beyond freely)
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        shadowElevation = with(density) { 10.dp.toPx() }
                        shape = dockShape
                        clip = true
                    }
                    .background(palette.pillBarFill)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(palette.glassBorderStart, palette.glassBorderMid, palette.glassBorderEnd)
                        ),
                        shape = dockShape
                    )
            )

            // 2. Interactive Tab Row + Magnifying Water-Drop Lens
            var containerWidthPx by remember { mutableFloatStateOf(0f) }
            val tabCount = tabs.size.coerceAtLeast(1)
            val slotWidthPx = (containerWidthPx / tabCount).coerceAtLeast(1f)
            val slotWidthDp = with(density) { slotWidthPx.toDp() }

            var isPressingOrDragging by remember { mutableStateOf(false) }
            var dragCenterPx by remember { mutableFloatStateOf(0f) }
            var hoveredTabIndex by remember { mutableIntStateOf(-1) }

            val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)
            val minCenterPx = slotWidthPx * 0.5f
            val maxCenterPx = (containerWidthPx - slotWidthPx * 0.5f).coerceAtLeast(minCenterPx)
            val restCenterPx = (selectedIndex + 0.5f) * slotWidthPx
            val targetCenterPx = if (isPressingOrDragging && containerWidthPx > 0f) {
                dragCenterPx.coerceIn(minCenterPx, maxCenterPx)
            } else {
                restCenterPx
            }

            // State objects read strictly inside GPU graphicsLayer/drawWithCache lambdas -> 0 recomposition on drag
            val animatedCenterPxState = animateFloatAsState(
                targetValue = targetCenterPx,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "liquid_glass_lens_center"
            )

            val lensActivationState = animateFloatAsState(
                targetValue = if (isPressingOrDragging) 1f else 0f,
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "liquid_glass_lens_activation"
            )

            val updatedTabs by rememberUpdatedState(tabs)
            val updatedSlotWidthPx by rememberUpdatedState(slotWidthPx)
            val updatedContainerWidthPx by rememberUpdatedState(containerWidthPx)
            val updatedOnSelectTab by rememberUpdatedState(onSelectTab)
            val slotWidthPxState = rememberUpdatedState(slotWidthPx)
            val pillShape = RoundedCornerShape(50)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
                    .onSizeChanged { size ->
                        val newWidth = size.width.toFloat()
                        if (newWidth > 0f && abs(newWidth - containerWidthPx) > 0.5f) {
                            containerWidthPx = newWidth
                        }
                    }
            ) {
                // Layer A: Translucent Liquid Glass Backdrop under the icons (crystal-clear center while dragging)
                if (containerWidthPx > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(slotWidthDp)
                            .height(54.dp)
                            .graphicsLayer {
                                val act = lensActivationState.value
                                val slotPx = slotWidthPxState.value.coerceAtLeast(1f)
                                translationX = animatedCenterPxState.value - slotPx * 0.5f
                                translationY = -2.5.dp.toPx() * act
                                scaleX = 1f + 0.15f * act
                                scaleY = 1f + 0.22f * act
                                shadowElevation = (4.dp + 12.dp * act).toPx()
                                shape = pillShape
                                clip = true
                                ambientShadowColor = palette.accentCyan.copy(alpha = 0.30f)
                                spotShadowColor = primaryColor.copy(alpha = 0.35f)
                            }
                            .drawWithCache {
                                val w = size.width.coerceAtLeast(1f)
                                val h = size.height.coerceAtLeast(1f)
                                val corner = CornerRadius(h * 0.5f, h * 0.5f)

                                val restFillBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (palette.isDark) 0.18f else 0.78f),
                                        primaryColor.copy(alpha = if (palette.isDark) 0.22f else 0.14f),
                                        palette.accentCyan.copy(alpha = if (palette.isDark) 0.15f else 0.10f)
                                    )
                                )
                                val activeClearLensBrush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0.0f to Color.White.copy(alpha = if (palette.isDark) 0.03f else 0.08f),
                                        0.62f to Color.White.copy(alpha = if (palette.isDark) 0.06f else 0.14f),
                                        0.86f to palette.accentCyan.copy(alpha = if (palette.isDark) 0.16f else 0.16f),
                                        1.0f to Color.White.copy(alpha = if (palette.isDark) 0.28f else 0.42f)
                                    ),
                                    center = Offset(w * 0.5f, h * 0.5f),
                                    radius = max(w, h) * 0.56f
                                )

                                onDrawBehind {
                                    val act = lensActivationState.value
                                    val restAlpha = (1f - act).coerceIn(0f, 1f)
                                    if (restAlpha > 0.01f) {
                                        drawRoundRect(
                                            brush = restFillBrush,
                                            cornerRadius = corner,
                                            alpha = restAlpha
                                        )
                                    }
                                    if (act > 0.01f) {
                                        drawRoundRect(
                                            brush = activeClearLensBrush,
                                            cornerRadius = corner,
                                            alpha = act
                                        )
                                    }
                                }
                            }
                    )
                }

                // Layer B: Tab Items with GPU Dynamic Magnification + Optional API 33+ AGSL Convex Refraction
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && agslShader != null) {
                                val act = lensActivationState.value
                                if (act > 0.02f && size.width > 1f && size.height > 1f) {
                                    renderEffect = runCatching {
                                        val slotPx = slotWidthPxState.value.coerceAtLeast(1f)
                                        val halfW = (slotPx * (1f + 0.15f * act)) * 0.5f
                                        val halfH = (size.height * (1f + 0.22f * act)) * 0.5f
                                        agslShader.setFloatUniform("resolution", size.width, size.height)
                                        agslShader.setFloatUniform(
                                            "lensCenter",
                                            animatedCenterPxState.value,
                                            size.height * 0.5f
                                        )
                                        agslShader.setFloatUniform("lensHalfSize", halfW, halfH)
                                        agslShader.setFloatUniform("active", act)
                                        RenderEffect
                                            .createRuntimeShaderEffect(agslShader, "composable")
                                            .asComposeRenderEffect()
                                    }.getOrNull()
                                } else {
                                    renderEffect = null
                                }
                            }
                        }
                        .pointerInput(tabs) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val list = updatedTabs
                                val widthPx = updatedContainerWidthPx.coerceAtLeast(1f)
                                val slotPx = updatedSlotWidthPx.coerceAtLeast(1f)
                                val minC = slotPx * 0.5f
                                val maxC = (widthPx - slotPx * 0.5f).coerceAtLeast(minC)
                                val startX = down.position.x
                                var lastX = startX
                                var lastIdx = (lastX / slotPx).toInt().coerceIn(0, list.lastIndex)

                                isPressingOrDragging = true
                                hoveredTabIndex = lastIdx
                                dragCenterPx = lastX.coerceIn(minC, maxC)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id }
                                            ?: event.changes.firstOrNull()
                                        if (change == null) {
                                            break
                                        }

                                        lastX = change.position.x
                                        val clampedIdx = (lastX / slotPx).toInt().coerceIn(0, list.lastIndex)
                                        dragCenterPx = lastX.coerceIn(minC, maxC)

                                        if (clampedIdx != lastIdx) {
                                            lastIdx = clampedIdx
                                            hoveredTabIndex = clampedIdx
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }

                                        if (abs(lastX - startX) > viewConfiguration.touchSlop) {
                                            change.consume()
                                        }

                                        if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                            change.consume()
                                            updatedOnSelectTab(list[clampedIdx])
                                            break
                                        }
                                    }
                                } finally {
                                    isPressingOrDragging = false
                                    hoveredTabIndex = -1
                                }
                            }
                        },
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEachIndexed { index, tab ->
                        val isSelected = tab == currentTab
                        val isPreviewHighlighted = if (isPressingOrDragging && hoveredTabIndex >= 0) {
                            index == hoveredTabIndex
                        } else {
                            isSelected
                        }
                        val contentColor = if (isPreviewHighlighted) {
                            primaryColor
                        } else {
                            palette.subtleText
                        }

                        val (icon, label, tag) = when (tab) {
                            MainTab.Home -> Triple(
                                if (isPreviewHighlighted) Icons.Filled.Home else Icons.Outlined.Home,
                                strings.tabHome,
                                "nav_tab_home"
                            )
                            MainTab.Weather -> Triple(
                                if (isPreviewHighlighted) Icons.Filled.WbSunny else Icons.Outlined.WbSunny,
                                "Thời tiết",
                                "nav_tab_weather"
                            )
                            MainTab.Tool -> Triple(
                                Icons.Rounded.Build,
                                strings.tabTool,
                                "nav_tab_tool"
                            )
                            MainTab.Device -> Triple(
                                if (isPreviewHighlighted) Icons.Filled.Security else Icons.Outlined.Security,
                                strings.tabDevice,
                                "nav_tab_device"
                            )
                            MainTab.Profile -> Triple(
                                if (isPreviewHighlighted) Icons.Filled.Person else Icons.Outlined.Person,
                                strings.tabProfile,
                                "nav_tab_profile"
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .graphicsLayer {
                                    val act = lensActivationState.value
                                    val slotPx = slotWidthPxState.value.coerceAtLeast(1f)
                                    val tabCenterPx = (index + 0.5f) * slotPx
                                    val distNorm = abs(tabCenterPx - animatedCenterPxState.value) / slotPx
                                    val rawProx = (1f - (distNorm / 0.88f)).coerceIn(0f, 1f)
                                    val proximity = rawProx * rawProx * (3f - 2f * rawProx)
                                    val magnify = 1f + 0.15f * proximity * act
                                    scaleX = magnify
                                    scaleY = magnify
                                    translationY = -2.5.dp.toPx() * proximity * act
                                }
                                .semantics {
                                    selected = isSelected
                                    role = Role.Tab
                                    onClick {
                                        onSelectTab(tab)
                                        true
                                    }
                                }
                                .padding(horizontal = 2.dp, vertical = 5.dp)
                                .testTag(tag),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (icon != null) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = label,
                                    tint = if (tab == MainTab.Tool && isPreviewHighlighted) palette.accentCyan else contentColor,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                fontWeight = if (isPreviewHighlighted) FontWeight.Bold else FontWeight.Medium,
                                color = if (tab == MainTab.Tool && isPreviewHighlighted) palette.accentCyan else contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Layer C: Refracted Convex EdgeLight + Concave Inner Depth Rim Overlay (crystal-clear center)
                if (containerWidthPx > 0f) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(slotWidthDp)
                            .height(54.dp)
                            .graphicsLayer {
                                val act = lensActivationState.value
                                val slotPx = slotWidthPxState.value.coerceAtLeast(1f)
                                translationX = animatedCenterPxState.value - slotPx * 0.5f
                                translationY = -2.5.dp.toPx() * act
                                scaleX = 1f + 0.15f * act
                                scaleY = 1f + 0.22f * act
                            }
                            .drawWithCache {
                                val w = size.width.coerceAtLeast(1f)
                                val h = size.height.coerceAtLeast(1f)
                                val corner = CornerRadius(h * 0.5f, h * 0.5f)
                                val innerInset = 1.6.dp.toPx()
                                val innerCorner = CornerRadius(
                                    (h * 0.5f - innerInset).coerceAtLeast(1f),
                                    (h * 0.5f - innerInset).coerceAtLeast(1f)
                                )

                                val concaveShadowColor = Color.Black.copy(
                                    alpha = if (palette.isDark) 0.34f else 0.11f
                                )
                                val chromaticRimBrush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF00E5FF).copy(alpha = 0.55f),
                                        palette.accentMagenta.copy(alpha = 0.38f),
                                        Color(0xFF70F3FF).copy(alpha = 0.52f)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(w, h)
                                )
                                val edgeLightRestBrush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (palette.isDark) 0.44f else 0.88f),
                                        palette.accentCyan.copy(alpha = 0.40f),
                                        Color.White.copy(alpha = if (palette.isDark) 0.22f else 0.60f)
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(w, h)
                                )
                                val edgeLightActiveBrush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.96f),
                                        Color(0xFF80F4FF).copy(alpha = 0.78f),
                                        palette.accentMagenta.copy(alpha = 0.52f),
                                        Color.White.copy(alpha = 0.82f)
                                    ),
                                    start = Offset(w * 0.1f, 0f),
                                    end = Offset(w * 0.9f, h)
                                )
                                val topGlintBrush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.White.copy(alpha = if (palette.isDark) 0.45f else 0.75f),
                                        Color.Transparent
                                    )
                                )

                                val restStroke = Stroke(width = 1.05.dp.toPx())
                                val activeStroke = Stroke(width = 1.65.dp.toPx())
                                val chromaStroke = Stroke(width = 2.6.dp.toPx())
                                val concaveStroke = Stroke(width = 2.2.dp.toPx())

                                onDrawBehind {
                                    val act = lensActivationState.value

                                    // 1. Subtle inner concave shadow for 3D glass rim thickness
                                    if (act > 0.02f) {
                                        drawRoundRect(
                                            color = concaveShadowColor,
                                            topLeft = Offset(innerInset, innerInset),
                                            size = Size(
                                                (w - innerInset * 2f).coerceAtLeast(1f),
                                                (h - innerInset * 2f).coerceAtLeast(1f)
                                            ),
                                            cornerRadius = innerCorner,
                                            style = concaveStroke,
                                            alpha = act
                                        )
                                        // 2. Chromatic/ice-blue outer rim refraction dispersion
                                        drawRoundRect(
                                            brush = chromaticRimBrush,
                                            cornerRadius = corner,
                                            style = chromaStroke,
                                            alpha = 0.65f * act
                                        )
                                    }

                                    // 3. Thin specular EdgeLight capsule border
                                    val restAlpha = (1f - act).coerceIn(0f, 1f)
                                    if (restAlpha > 0.01f) {
                                        drawRoundRect(
                                            brush = edgeLightRestBrush,
                                            cornerRadius = corner,
                                            style = restStroke,
                                            alpha = restAlpha
                                        )
                                    }
                                    if (act > 0.01f) {
                                        drawRoundRect(
                                            brush = edgeLightActiveBrush,
                                            cornerRadius = corner,
                                            style = activeStroke,
                                            alpha = act
                                        )
                                    }

                                    // 4. Delicate top-edge specular water-drop glint (leaves center untouched)
                                    drawRoundRect(
                                        brush = topGlintBrush,
                                        topLeft = Offset(w * 0.16f, 2.dp.toPx()),
                                        size = Size(w * 0.68f, 2.2.dp.toPx()),
                                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                        alpha = 0.28f + 0.52f * act
                                    )
                                }
                            }
                    )
                }
            }
        }
    }
}

@Composable
fun GlowingPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentBrush: Brush? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 24.dp, vertical = 0.dp),
    fontSize: TextUnit = TextUnit.Unspecified
) {
    val palette = LocalLiquidPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glowing_pill_press"
    )
    val scale = 1f - 0.03f * pressProgress

    val gradient = accentBrush ?: Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.tertiary,
            palette.accentCyan,
            palette.accentMagenta
        )
    )
    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = if (enabled) 0.45f + 0.45f * pressProgress else 0.15f),
            palette.accentCyan.copy(alpha = if (enabled) 0.55f + 0.40f * pressProgress else 0.12f),
            Color.White.copy(alpha = if (enabled) 0.35f + 0.45f * pressProgress else 0.12f)
        )
    )

    Box(
        modifier = modifier
            .height(54.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(28.dp))
            .background(
                if (enabled) gradient else Brush.horizontalGradient(
                    listOf(palette.glassFill, palette.glassFill)
                )
            )
            .drawWithCache {
                val center = Offset(size.width * 0.5f, size.height * 0.20f)
                val radius = size.width.coerceAtLeast(1f) * 0.85f
                val specular = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (enabled) 0.22f + 0.28f * pressProgress else 0f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                )
                onDrawBehind {
                    drawRect(brush = specular)
                }
            }
            .border(
                width = (1.0f + 0.6f * pressProgress).dp,
                brush = borderBrush,
                shape = RoundedCornerShape(28.dp)
            )
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.let { base ->
                if (fontSize != TextUnit.Unspecified) base.copy(fontSize = fontSize) else base
            },
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color.White else palette.subtleText,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun LiquidGlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    iconSize: Dp = 18.dp,
    tintColor: Color = LocalLiquidPalette.current.accentCyan,
    textColor: Color = tintColor,
    borderColor: Color? = null,
    cornerRadius: Dp = 18.dp,
    minHeight: Dp = 48.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    fontSize: TextUnit = 13.sp,
    maxLines: Int = 1
) {
    val palette = LocalLiquidPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "liquid_glass_btn_press"
    )
    val scale = 1f - 0.03f * pressProgress
    val shape = RoundedCornerShape(cornerRadius)
    val baseBorder = borderColor ?: palette.accentCyan.copy(alpha = if (palette.isDark) 0.42f else 0.50f)

    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = (if (palette.isDark) 0.10f else 0.58f) + 0.12f * pressProgress),
            tintColor.copy(alpha = (if (palette.isDark) 0.12f else 0.10f) + 0.14f * pressProgress)
        )
    )
    val luminousBorder = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = (if (palette.isDark) 0.35f else 0.85f) + 0.25f * pressProgress),
            baseBorder.copy(alpha = (baseBorder.alpha + 0.35f * pressProgress).coerceAtMost(1f)),
            palette.accentCyan.copy(alpha = 0.25f + 0.55f * pressProgress)
        )
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = minHeight)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(fillBrush)
            .drawWithCache {
                val center = Offset(size.width * 0.5f, size.height * 0.22f)
                val radius = size.width.coerceAtLeast(1f) * 0.80f
                val specular = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (enabled) 0.14f + 0.28f * pressProgress else 0f),
                        tintColor.copy(alpha = if (enabled) 0.16f * pressProgress else 0f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                )
                onDrawBehind {
                    drawRect(brush = specular)
                }
            }
            .border(
                width = (1.0f + 0.5f * pressProgress).dp,
                brush = luminousBorder,
                shape = shape
            )
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = if (enabled) tintColor else palette.subtleText,
                    modifier = Modifier.size(iconSize)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = fontSize),
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) textColor else palette.subtleText,
                textAlign = TextAlign.Center,
                maxLines = maxLines,
                softWrap = maxLines > 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

object LiquidModalDefaults {
    fun scrimColor(isDark: Boolean): Color =
        if (isDark) Color.Black.copy(alpha = 0.78f) else Color.Black.copy(alpha = 0.48f)

    fun surfaceColor(isDark: Boolean): Color =
        if (isDark) Color(0xFF141326).copy(alpha = 0.96f) else Color(0xFFF6F7FB).copy(alpha = 0.98f)

    fun borderColor(isDark: Boolean): Color =
        if (isDark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.12f)

    fun innerSurfaceColor(isDark: Boolean): Color =
        if (isDark) Color(0xFF1F1E33).copy(alpha = 0.95f) else Color(0xFFEAEDF6).copy(alpha = 0.98f)

    fun innerBorderColor(isDark: Boolean): Color =
        if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)

    fun titleColor(isDark: Boolean): Color =
        if (isDark) Color.White else Color(0xFF111827)

    fun subtitleColor(isDark: Boolean): Color =
        if (isDark) Color(0xFFCBD5E1) else Color(0xFF4B5563)

    fun itemTextColor(isDark: Boolean): Color =
        if (isDark) Color(0xFFE5E7EB) else Color(0xFF1F2937)

    fun itemSurfaceColor(isDark: Boolean): Color =
        if (isDark) Color(0xFF1F1E33).copy(alpha = 0.95f) else Color(0xFFEAEDF6).copy(alpha = 0.98f)

    fun itemSelectedSurfaceColor(isDark: Boolean): Color =
        if (isDark) Color(0xFF163247).copy(alpha = 0.98f) else Color(0xFFDDF3FA).copy(alpha = 0.99f)

    fun selectedAccentColor(isDark: Boolean): Color =
        if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)

    fun selectedTextColor(isDark: Boolean): Color =
        if (isDark) Color.White else Color(0xFF0F172A)

    @Composable
    fun textFieldColors(palette: LiquidGlassPalette = LocalLiquidPalette.current): TextFieldColors {
        val innerBg = innerSurfaceColor(palette.isDark)
        val onSurface = MaterialTheme.colorScheme.onSurface
        return OutlinedTextFieldDefaults.colors(
            focusedContainerColor = innerBg,
            unfocusedContainerColor = innerBg,
            disabledContainerColor = innerBg.copy(alpha = 0.75f),
            focusedTextColor = onSurface,
            unfocusedTextColor = onSurface,
            focusedLabelColor = palette.accentCyan,
            unfocusedLabelColor = palette.subtleText,
            focusedPlaceholderColor = palette.subtleText.copy(alpha = 0.85f),
            unfocusedPlaceholderColor = palette.subtleText.copy(alpha = 0.75f),
            focusedBorderColor = palette.accentCyan,
            unfocusedBorderColor = borderColor(palette.isDark),
            cursorColor = palette.accentCyan,
            focusedLeadingIconColor = palette.accentCyan,
            unfocusedLeadingIconColor = palette.subtleText,
            focusedTrailingIconColor = palette.accentCyan,
            unfocusedTrailingIconColor = palette.subtleText
        )
    }
}

@Composable
fun LiquidGlassModalCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    borderBrush: Brush? = null,
    borderWidth: Dp = 1.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalLiquidPalette.current
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val modalFill = LiquidModalDefaults.surfaceColor(palette.isDark)
    val defaultBorderBrush = Brush.verticalGradient(
        colors = listOf(
            LiquidModalDefaults.borderColor(palette.isDark),
            LiquidModalDefaults.borderColor(palette.isDark).copy(alpha = if (palette.isDark) 0.10f else 0.08f)
        )
    )
    val topHighlight = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (palette.isDark) 0.06f else 0.35f),
            Color.Transparent
        )
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .graphicsLayer {
                shadowElevation = 24.dp.toPx()
                this.shape = shape
                clip = true
            }
            .clip(shape)
            .background(modalFill)
            .background(topHighlight)
            .border(
                width = borderWidth,
                brush = borderBrush ?: defaultBorderBrush,
                shape = shape
            )
            // Consume taps on the modal surface so they don't trigger backdrop dismiss
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {}
            ),
        content = content
    )
}

@Composable
fun LiquidGlassModalScrim(
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalLiquidPalette.current
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LiquidModalDefaults.scrimColor(palette.isDark))
            .then(
                if (onDismiss != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = onDismiss
                    )
                } else {
                    Modifier
                }
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun LiquidGlassModalDialog(
    onDismissRequest: () -> Unit,
    dismissOnBackPress: Boolean = true,
    dismissOnClickOutside: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = dismissOnBackPress,
            dismissOnClickOutside = dismissOnClickOutside
        )
    ) {
        LiquidGlassModalScrim(
            onDismiss = if (dismissOnClickOutside) onDismissRequest else null,
            content = content
        )
    }
}

