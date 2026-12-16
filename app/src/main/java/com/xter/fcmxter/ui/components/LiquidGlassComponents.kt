package com.xter.fcmxter.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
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
                    overflow = TextOverflow.Ellipsis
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
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = palette.pillBarFill,
            shape = RoundedCornerShape(32.dp),
            tonalElevation = 10.dp,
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

                var isDragging by remember { mutableStateOf(false) }
                var dragFraction by remember { mutableFloatStateOf(0f) }
                var dragPointerX by remember { mutableFloatStateOf(0f) }
                var lastHoveredIdx by remember { mutableIntStateOf(-1) }

                val selectedIndex = tabs.indexOf(currentTab).coerceAtLeast(0)
                val targetFraction = if (isDragging) dragFraction else selectedIndex.toFloat()

                val animatedFraction by animateFloatAsState(
                    targetValue = targetFraction,
                    animationSpec = if (isDragging) {
                        spring(stiffness = Spring.StiffnessHigh, dampingRatio = Spring.DampingRatioNoBouncy)
                    } else {
                        spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.82f)
                    },
                    label = "liquid_glass_pill_offset"
                )

                val pillScale by animateFloatAsState(
                    targetValue = if (isDragging) 1.05f else 1.0f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "liquid_glass_pill_scale"
                )

                val updatedTabs by rememberUpdatedState(tabs)
                val updatedSlotWidthPx by rememberUpdatedState(slotWidthPx)
                val updatedOnSelectTab by rememberUpdatedState(onSelectTab)

                // Floating Apple-style Liquid Glass Sliding Indicator Pill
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
                                    MaterialTheme.colorScheme.primary.copy(
                                        alpha = if (palette.isDark) 0.28f else 0.19f
                                    ),
                                    palette.accentCyan.copy(
                                        alpha = if (palette.isDark) 0.16f else 0.10f
                                    )
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (palette.isDark) 0.34f else 0.72f),
                                    palette.accentCyan.copy(alpha = 0.35f)
                                )
                            ),
                            shape = RoundedCornerShape(24.dp)
                        )
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val list = updatedTabs
                                val slotPx = updatedSlotWidthPx
                                val idx = (offset.x / slotPx).toInt().coerceIn(0, list.lastIndex)
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                updatedOnSelectTab(list[idx])
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures(
                                onDragStart = { startOffset ->
                                    isDragging = true
                                    dragPointerX = startOffset.x
                                    val list = updatedTabs
                                    val slotPx = updatedSlotWidthPx
                                    dragFraction = ((dragPointerX / slotPx) - 0.5f)
                                        .coerceIn(0f, list.lastIndex.toFloat())
                                    val idx = (dragPointerX / slotPx).toInt().coerceIn(0, list.lastIndex)
                                    lastHoveredIdx = idx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    updatedOnSelectTab(list[idx])
                                },
                                onDragEnd = {
                                    isDragging = false
                                    lastHoveredIdx = -1
                                },
                                onDragCancel = {
                                    isDragging = false
                                    lastHoveredIdx = -1
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    dragPointerX = change.position.x
                                    val list = updatedTabs
                                    val slotPx = updatedSlotWidthPx
                                    dragFraction = ((dragPointerX / slotPx) - 0.5f)
                                        .coerceIn(0f, list.lastIndex.toFloat())
                                    val idx = (dragPointerX / slotPx).toInt().coerceIn(0, list.lastIndex)
                                    if (idx != lastHoveredIdx) {
                                        lastHoveredIdx = idx
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        updatedOnSelectTab(list[idx])
                                    }
                                }
                            )
                        },
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    tabs.forEach { tab ->
                        val isSelected = tab == currentTab
                        val contentColor = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            palette.subtleText
                        }

                        val (icon, label, tag) = when (tab) {
                            MainTab.Home -> Triple(
                                if (isSelected) Icons.Filled.Home else Icons.Outlined.Home,
                                strings.tabHome,
                                "nav_tab_home"
                            )
                            MainTab.SetEdit -> Triple(
                                if (isSelected) Icons.Filled.Tune else Icons.Outlined.Tune,
                                strings.tabSetEdit,
                                "nav_tab_setedit"
                            )
                            MainTab.Device -> Triple(
                                if (isSelected) Icons.Filled.Security else Icons.Outlined.Security,
                                strings.tabDevice,
                                "nav_tab_device"
                            )
                            MainTab.Donate -> Triple(
                                if (isSelected) Icons.Filled.VolunteerActivism else Icons.Outlined.VolunteerActivism,
                                strings.tabDonate,
                                "nav_tab_donate"
                            )
                        }

                        val interactionSource = remember { MutableInteractionSource() }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .semantics { selected = isSelected }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    role = Role.Tab,
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectTab(tab)
                                    }
                                )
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
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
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
    val gradient = accentBrush ?: Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.tertiary,
            palette.accentCyan,
            palette.accentMagenta
        )
    )

    Box(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(
                if (enabled) gradient else Brush.horizontalGradient(
                    listOf(palette.glassFill, palette.glassFill)
                )
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (enabled) 0.45f else 0.15f),
                shape = RoundedCornerShape(28.dp)
            )
            .minimumInteractiveComponentSize()
            .clickable(enabled = enabled, onClick = onClick)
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
