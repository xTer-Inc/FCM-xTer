package com.xter.fcmxter.ui.components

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
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xter.fcmxter.BuildConfig
import com.xter.fcmxter.R
import com.xter.fcmxter.ui.AppStrings
import com.xter.fcmxter.ui.MainTab
import com.xter.fcmxter.ui.theme.LocalLiquidPalette
import kotlin.math.abs
import kotlin.math.roundToInt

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
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(palette.glassBorderStart, palette.accentCyan, palette.accentMagenta)
                        ),
                        shape = RoundedCornerShape(14.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_fcm_zero_logo),
                    contentDescription = strings.appTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = strings.appTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.accentCyan.copy(alpha = 0.16f))
                            .border(
                                width = 1.dp,
                                color = palette.accentCyan.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accentCyan,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = strings.appSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.subtleText,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
}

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
    val tabs = remember(showDonateTab) {
        buildList {
            add(MainTab.Home)
            add(MainTab.SetEdit)
            add(MainTab.Device)
            if (showDonateTab) add(MainTab.Donate)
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
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = palette.pillBarFill,
            shape = RoundedCornerShape(32.dp),
            tonalElevation = 12.dp,
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(palette.glassBorderStart, palette.glassBorderMid, palette.glassBorderEnd)
                    ),
                    shape = RoundedCornerShape(32.dp)
                )
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                val tabCount = tabs.size.coerceAtLeast(1)
                val slotWidth = maxWidth / tabCount
                val density = LocalDensity.current
                val slotWidthPx = with(density) { slotWidth.toPx() }.coerceAtLeast(1f)

                var isPressingOrDragging by remember { mutableStateOf(false) }
                var dragFraction by remember { mutableFloatStateOf(0f) }
                var hoveredTabIndex by remember { mutableIntStateOf(-1) }

                val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)
                val targetFraction = if (isPressingOrDragging) dragFraction else selectedIndex.toFloat()

                val animatedFraction by animateFloatAsState(
                    targetValue = targetFraction,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = if (isPressingOrDragging) Spring.StiffnessMedium else Spring.StiffnessMediumLow
                    ),
                    label = "liquid_glass_pill_offset"
                )

                val pillScale by animateFloatAsState(
                    targetValue = if (isPressingOrDragging) 1.06f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "liquid_glass_pill_scale"
                )

                val lensGlowAlpha by animateFloatAsState(
                    targetValue = if (isPressingOrDragging) 1.0f else 0.0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "liquid_glass_lens_glow"
                )

                val updatedTabs by rememberUpdatedState(tabs)
                val updatedSlotWidthPx by rememberUpdatedState(slotWidthPx)
                val updatedOnSelectTab by rememberUpdatedState(onSelectTab)

                // Apple iOS 27 Liquid Glass Press-and-Drag Refraction Lens Pill
                Box(
                    modifier = Modifier
                        .offset { IntOffset((animatedFraction * updatedSlotWidthPx).roundToInt(), 0) }
                        .width(slotWidth)
                        .height(54.dp)
                        .graphicsLayer {
                            scaleX = pillScale
                            scaleY = pillScale
                        }
                        .clip(RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(
                                        alpha = (if (palette.isDark) 0.16f else 0.68f) + 0.14f * lensGlowAlpha
                                    ),
                                    MaterialTheme.colorScheme.primary.copy(
                                        alpha = (if (palette.isDark) 0.24f else 0.16f) + 0.14f * lensGlowAlpha
                                    ),
                                    palette.accentCyan.copy(
                                        alpha = (if (palette.isDark) 0.18f else 0.12f) + 0.12f * lensGlowAlpha
                                    )
                                )
                            )
                        )
                        .drawWithCache {
                            val center = Offset(size.width * 0.5f, size.height * 0.30f)
                            val radius = size.width.coerceAtLeast(1f) * 0.75f
                            val specular = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = (0.28f + 0.26f * lensGlowAlpha)),
                                    palette.accentCyan.copy(alpha = 0.10f * lensGlowAlpha),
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
                            width = (1.0f + 0.5f * lensGlowAlpha).dp,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(
                                        alpha = (if (palette.isDark) 0.42f else 0.85f) + 0.15f * lensGlowAlpha
                                    ),
                                    palette.accentCyan.copy(alpha = 0.42f + 0.42f * lensGlowAlpha),
                                    palette.accentMagenta.copy(alpha = 0.22f + 0.38f * lensGlowAlpha)
                                )
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(tabs) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val list = updatedTabs
                                val slotPx = updatedSlotWidthPx
                                val startX = down.position.x
                                var lastX = startX
                                var lastIdx = (lastX / slotPx).toInt().coerceIn(0, list.lastIndex)

                                isPressingOrDragging = true
                                hoveredTabIndex = lastIdx
                                dragFraction = ((lastX / slotPx) - 0.5f).coerceIn(0f, list.lastIndex.toFloat())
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
                                        dragFraction = ((lastX / slotPx) - 0.5f)
                                            .coerceIn(0f, list.lastIndex.toFloat())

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
                            MaterialTheme.colorScheme.primary
                        } else {
                            palette.subtleText
                        }

                        val (icon, label, tag) = when (tab) {
                            MainTab.Home -> Triple(
                                if (isPreviewHighlighted) Icons.Filled.Home else Icons.Outlined.Home,
                                strings.tabHome,
                                "nav_tab_home"
                            )
                            MainTab.SetEdit -> Triple(
                                if (isPreviewHighlighted) Icons.Filled.Tune else Icons.Outlined.Tune,
                                strings.tabSetEdit,
                                "nav_tab_setedit"
                            )
                            MainTab.Device -> Triple(
                                if (isPreviewHighlighted) Icons.Filled.Security else Icons.Outlined.Security,
                                strings.tabDevice,
                                "nav_tab_device"
                            )
                            MainTab.Donate -> Triple(
                                if (isPreviewHighlighted) Icons.Filled.VolunteerActivism else Icons.Outlined.VolunteerActivism,
                                strings.tabDonate,
                                "nav_tab_donate"
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(24.dp))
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
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                lineHeight = 13.sp,
                                fontWeight = if (isPreviewHighlighted) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }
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
                maxLines = maxLines,
                softWrap = maxLines > 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
